"""Martial Eagle (Polemaetus bellicosus) animation suite, body plan, and game-asset exporter (Stage 5, 2026-11-25).

Exports all game assets for antcolonies:martial_eagle (savanna mod, flier family):
  - savanna/src/main/resources/assets/antcolonies/geo/entity/martial_eagle.geo.json  (349/400 boxes, faces=True)
  - savanna/src/main/resources/assets/antcolonies/textures/entity/martial_eagle.png  (512x512 crisp pixel-art)
  - savanna/src/main/resources/assets/antcolonies/animations/entity/martial_eagle.animation.json  (18 clips)
  - savanna/src/main/resources/assets/antcolonies/body_plans/martial_eagle.json  (flier + Motion Studio Phase 2 gaits)
  - savanna/src/main/resources/assets/antcolonies/body_plans/index.json

Dual-Wing Scale-Switching Architecture:
  - Perched / ground clips show sculpted folded wing capes (wing_fold_* scale 1) and hide spread wings (scale 0).
  - Flight clips show 3.32-block spread airfoil wings (wing_upper_* scale 1) and hide folded capes (scale 0).
  - takeoff and land_flare smoothly cross-scale wings mid-beat so every clip-to-clip blend is 100% seamless.

Run from C:\\Ant Mod\\neon-studio:
    python tools/martial_eagle_anims.py
    python tools/body_plan.py check
    python tools/clip_check.py martial_eagle --gait-changes --write
    python tools/clip_check.py martial_eagle --switches
"""
import json
import math
import os
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import body_plan  # noqa: E402
import martial_eagle_models as me  # noqa: E402
from model_parts import clip, animations, geo, write_assets  # noqa: E402
from motion_kit import (  # noqa: E402
    ease, wing_cycle, soar_bank, head_stabilize, bird_look, biped_bird_gait,
)

# --- Exact skeleton rest constants (matching martial_eagle_models.py mode='game') -------------------------------------
HIP_Y, HIP_Z = 17.6, -1.2
KNEE_Y, KNEE_Z = 9.4, -0.6
ANKLE_Y, ANKLE_Z = 2.3, -2.9

L1 = math.hypot(KNEE_Y - HIP_Y, KNEE_Z - HIP_Z)       # 8.2219 px (hip -> knee)
L2 = math.hypot(ANKLE_Y - KNEE_Y, ANKLE_Z - KNEE_Z)   # 7.4632 px (knee -> ankle)
TH1_REST = math.degrees(math.atan2(KNEE_Z - HIP_Z, -(KNEE_Y - HIP_Y)))      # +4.184 deg
TH2_REST = math.degrees(math.atan2(ANKLE_Z - KNEE_Z, -(ANKLE_Y - KNEE_Y)))  # -17.949 deg

# Base rest pitch of body/neck/head in perched mode='game'
PERCH_BODY_PITCH = me.BODY_PITCH  # 48.0 deg

FOLD_WING_BONES = ('wing_fold_left', 'wing_fold_right')
SPREAD_WING_BONES = ('wing_upper_left', 'wing_upper_right')


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def _lerp(a, b, t):
    return a + (b - a) * t


def _smoothstep(a, b, x):
    if x <= a:
        return 0.0
    if x >= b:
        return 1.0
    return ease((x - a) / (b - a))


def bell(u, a, peak, b):
    """Smooth 0 -> 1 -> 0 envelope rising from a to peak and falling from peak to b."""
    if u <= a or u >= b:
        return 0.0
    if u <= peak:
        return ease((u - a) / max(1e-6, peak - a))
    return 1.0 - ease((u - peak) / max(1e-6, b - peak))


def _solve_bird_leg(dy_ankle, dz_ankle, hip_y_shift=0.0):
    """Exact 2-link avian leg IK returning (d_hip_x, d_knee_x, d_foot_x) degrees so ankle lands at
    (ANKLE_Y + dy_ankle, ANKLE_Z + dz_ankle) while foot stays level with ground (0 deg world pitch).
    hip_y_shift accounts for vertical root position shift."""
    ty = (ANKLE_Y + dy_ankle) - (HIP_Y + hip_y_shift)
    tz = (ANKLE_Z + dz_ankle) - HIP_Z
    r = math.hypot(ty, tz)
    max_r = (L1 + L2) - 0.12
    min_r = abs(L1 - L2) + 0.5
    if r > max_r:
        scale = max_r / r
        ty *= scale
        tz *= scale
        r = max_r
    elif r < min_r:
        scale = min_r / max(1e-4, r)
        ty *= scale
        tz *= scale
        r = min_r
    phi = math.atan2(tz, -ty)
    cos_a = _clamp((L1 * L1 + r * r - L2 * L2) / (2.0 * L1 * r), -1.0, 1.0)
    # Bird intertarsal joint bends BACKWARD (+Z -> +alpha)
    th1 = phi + math.acos(cos_a)
    dy2 = ty + L1 * math.cos(th1)
    dz2 = tz - L1 * math.sin(th1)
    th2 = math.atan2(dz2, -dy2)
    d_hip = math.degrees(th1) - TH1_REST
    d_knee = (math.degrees(th2) - math.degrees(th1)) - (TH2_REST - TH1_REST)
    d_foot = -(d_hip + d_knee)
    return d_hip, d_knee, d_foot


def _set(pose, bone, rot=None, pos=None, scale=None):
    ent = pose.setdefault(bone, {})
    if rot is not None:
        ent['rotation'] = [float(rot[0]), float(rot[1]), float(rot[2])]
    if pos is not None:
        ent['position'] = [float(pos[0]), float(pos[1]), float(pos[2])]
    if scale is not None:
        ent['scale'] = [float(scale[0]), float(scale[1]), float(scale[2])]


def _wings_visibility(pose, fold_s=1.0, spread_s=0.0):
    """Explicitly sets folded vs spread wing scale channels on every keyframe."""
    for b in FOLD_WING_BONES:
        _set(pose, b, scale=[fold_s, fold_s, fold_s])
    for b in SPREAD_WING_BONES:
        _set(pose, b, scale=[spread_s, spread_s, spread_s])


def _blink_at(pose, amt):
    """Natural smooth avian blink/squint on aligned eyelids (amt in 0..1)."""
    if amt <= 1e-4:
        for side in ('left', 'right'):
            _set(pose, f'ulid_{side}', pos=[0.0, 0.0, 0.0], scale=[1.0, 1.0, 1.0])
            _set(pose, f'lid_{side}', pos=[0.0, 0.0, 0.0], scale=[1.0, 1.0, 1.0])
        return
    for side in ('left', 'right'):
        _set(pose, f'ulid_{side}', pos=[0.0, -amt * 0.42, 0.0], scale=[1.0, 1.0 + amt * 2.0, 1.0])
        _set(pose, f'lid_{side}', pos=[0.0, amt * 0.36, 0.0], scale=[1.0, 1.0 + amt * 1.7, 1.0])


def _blink_pulse(t, times, dur=0.18):
    best = 0.0
    for tc in times:
        dt = abs(t - tc)
        if dt < dur * 0.5:
            best = max(best, math.cos(math.pi * dt / dur) ** 1.6)
    return best


def _set_eyes(pose, brow_deg=0.0, pupil_z=0.0, blink=0.0):
    """Expressive raptor brow glare (+deg lowers fierce brow) + pupil scan + blink."""
    _blink_at(pose, blink)
    for s, side in ((1, 'left'), (-1, 'right')):
        _set(pose, f'brow_{side}', rot=[brow_deg * 0.45, 0.0, -s * brow_deg * 0.65])
        _set(pose, f'pupil_{side}', pos=[0.0, 0.0, -pupil_z * 0.30])


def _set_crest(pose, raise_delta=0.0):
    """Raises (+deg -> negative pitch) or sleekly flattens (-deg -> positive pitch) the 2-tier occipital crest."""
    _set(pose, 'crest_c', rot=[-raise_delta, 0.0, 0.0])
    for side in ('left', 'right'):
        _set(pose, f'crest_{side}', rot=[-raise_delta * 0.85, 0.0, 0.0])


def _set_tail(pose, pitch=0.0, yaw=0.0, roll=0.0, spread=0.0):
    """Articulates the 7-feather graduated tail fan (spread in -0.2..+1.0 -> delta fan yaw)."""
    _set(pose, 'tail_base', rot=[pitch, yaw, roll])
    _set(pose, 'tail_left', rot=[0.0, spread * 22.0, -spread * 4.0])
    _set(pose, 'tail_right', rot=[0.0, -spread * 22.0, spread * 4.0])


def _set_perch_grip(pose, curl=14.0):
    """Subtle curved perch grip wrapping talons gently around a horizontal branch bar."""
    for side in ('left', 'right'):
        for idx in (1, 2, 3):
            _set(pose, f'leg_toe{idx}_{side}', rot=[curl * 0.45, 0.0, 0.0])
            _set(pose, f'leg_talon{idx}_{side}', rot=[curl * 0.55, 0.0, 0.0])
        _set(pose, f'leg_hallux_{side}', rot=[-curl * 0.45, 0.0, 0.0])
        _set(pose, f'leg_hallux_talon_{side}', rot=[-curl * 0.55, 0.0, 0.0])


def _set_flight_base(pose, body_pitch_extra=0.0, body_roll=0.0, body_yaw=0.0, body_y=0.0,
                     head_yaw=0.0, head_pitch=0.0, leg_tuck=1.0, toe_clench=1.0,
                     tail_pitch=0.0, tail_yaw=0.0, tail_roll=0.0, tail_spread=0.45):
    """Sets horizontal flight torso (+48 deg delta from upright perch rest), tucked feathered legs,
    gimbal-stabilized neck/head, and tail trim. Spread wings visible, folded capes hidden."""
    _wings_visibility(pose, fold_s=0.0, spread_s=1.0)
    _set(pose, 'root', pos=[0.0, body_y, 0.0])
    _set(pose, 'body', rot=[PERCH_BODY_PITCH + body_pitch_extra, body_yaw, body_roll])

    # Cancel perched neck/head rest counter-pitch (-48 deg total) + apply gimbal head stabilization!
    stab = head_stabilize(body_pitch_extra, body_yaw, body_roll, neck_weights=(0.24, 0.34, 0.42), gain=0.88)
    _set(pose, 'neck_1', rot=[-PERCH_BODY_PITCH * 0.04 + stab[0][0] + head_pitch * 0.20,
                              stab[0][1] + head_yaw * 0.25, stab[0][2]])
    _set(pose, 'neck_2', rot=[-PERCH_BODY_PITCH * 0.24 + stab[1][0] + head_pitch * 0.32,
                              stab[1][1] + head_yaw * 0.35, stab[1][2]])
    _set(pose, 'head',   rot=[-PERCH_BODY_PITCH * 0.72 + stab[2][0] + head_pitch * 0.48,
                              stab[2][1] + head_yaw * 0.40, stab[2][2]])

    # Tucked aerodynamic eagle legs swinging cleanly BACKWARD (+78 deg!) under the tail
    for s, side in ((1, 'left'), (-1, 'right')):
        _set(pose, f'leg_upper_{side}', rot=[78.0 * leg_tuck, 0.0, s * 3.5 * leg_tuck])
        _set(pose, f'leg_lower_{side}', rot=[-10.0 * leg_tuck, 0.0, 0.0])
        _set(pose, f'leg_foot_{side}',  rot=[12.0 * leg_tuck, 0.0, 0.0])
        for idx in (1, 2, 3):
            _set(pose, f'leg_toe{idx}_{side}', rot=[48.0 * toe_clench, 0.0, 0.0])
            _set(pose, f'leg_talon{idx}_{side}', rot=[18.0 * toe_clench, 0.0, 0.0])
        _set(pose, f'leg_hallux_{side}', rot=[-44.0 * toe_clench, 0.0, 0.0])
        _set(pose, f'leg_hallux_talon_{side}', rot=[-16.0 * toe_clench, 0.0, 0.0])

    _set_tail(pose, pitch=-3.5 + tail_pitch, yaw=tail_yaw, roll=tail_roll, spread=tail_spread)


def _apply_spread_wing(pose, s, side, sh_roll=0.0, sh_yaw=0.0, sh_pitch=0.0,
                       el_roll=0.0, el_yaw=0.0, ha_roll=0.0, ha_yaw=0.0, ha_pitch=0.0,
                       tip_roll=0.0, tip_yaw=0.0, alula_pitch=0.0, alula_roll=0.0):
    """Applies anatomically consistent left (+1) / right (-1) spread-wing joint angles.
    Sign convention verified for GeckoLib ZYX:
      - Positive sh_roll raises wing UP (+Y on both sides via -s * roll on Z!).
      - Positive sh_yaw sweeps wing FORWARD (-Z on both sides via +s * yaw on Y!).
      - Positive sh_pitch tilts leading edge UP (supination/brake via -pitch on X!)."""
    _set(pose, f'wing_upper_{side}', rot=[-sh_pitch, s * sh_yaw, -s * sh_roll])
    _set(pose, f'wing_fore_{side}',  rot=[-sh_pitch * 0.25, s * el_yaw, -s * el_roll])
    _set(pose, f'wing_hand_{side}',  rot=[-ha_pitch, s * ha_yaw, -s * ha_roll])
    _set(pose, f'wing_tips_{side}',  rot=[-ha_pitch * 0.35, s * tip_yaw, -s * tip_roll])
    _set(pose, f'alula_{side}',      rot=[-alula_pitch, s * (alula_pitch * 0.35), -s * alula_roll])


# The spread wing laid back along the body (BUGS 513, 2026-11-29): the arm dropped and swept back, the hand folded a
# little, the tip turned in, so it lies along the flank and back where the folded wing cape lies. The model's spread
# wing cannot fold as small as the cape (its feather boxes are long), so the swap between the two sets is spread over
# about 4 ticks with both lying along the back: the open wing draws in as the cape settles, the wing tucking into place.
# Landing, the spread wings fold into this before and through the swap; taking off, the swap comes first and they open
# from this into the first beat.
TUCK = dict(sh_roll=-38.0, sh_yaw=-62.0, sh_pitch=-8.0, el_roll=-10.0, el_yaw=-40.0,
            ha_roll=20.0, ha_yaw=-36.0, ha_pitch=-6.0, tip_roll=14.0, tip_yaw=-20.0, alula_pitch=0.0, alula_roll=0.0)


def _tuck_blend(open_pose, k):
    """A spread wing's joint angles k of the way (0 to 1) from an open pose (a dict of _apply_spread_wing's keys) to TUCK."""
    return {key: _lerp(open_pose.get(key, 0.0), TUCK[key], k) for key in TUCK}


# ======================================================================================================================
# 1. PERCHED / INTELLIGENT SENTINEL CLIPS
# ======================================================================================================================
def make_perch_idle():
    """4.8 s sentinel loop: crisp avian saccadic gaze holds, curious head-tilts, natural blinks, breathing."""
    L = 4.8
    waypoints = [
        (0.0,   0.0,   0.0,   0.0, 0.20,  2.0),
        (0.75, 24.0,   4.0,  -8.0, 0.35,  4.0),  # crisp left horizon scan
        (1.65, 22.0,  10.0, -13.0, 0.48,  6.0),  # curious tilt peeking down at savanna grass
        (2.45, -26.0,  2.0,   7.0, 0.30,  3.0),  # rapid saccade right!
        (3.45, -18.0, -6.0,   4.0, 0.42,  2.0),  # brief sky check
        (4.25,  0.0,   0.0,   0.0, 0.20,  2.0),  # return to regal center lock
        (4.80,  0.0,   0.0,   0.0, 0.20,  2.0),
    ]

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        _set_perch_grip(p, curl=14.0)
        br = math.sin(2.0 * math.pi * t / 2.4)
        yaw, pit, roll, cr, brow = bird_look(t, waypoints, snap_s=0.18)
        _set(p, 'root', pos=[0.0, 0.0, 0.0])
        _set(p, 'body', rot=[br * 1.1, yaw * 0.08, roll * 0.08])
        _set(p, 'neck_1', rot=[-br * 0.4 + pit * 0.22, yaw * 0.28, roll * 0.15])
        _set(p, 'neck_2', rot=[-br * 0.4 + pit * 0.33, yaw * 0.34, roll * 0.30])
        _set(p, 'head',   rot=[-br * 0.3 + pit * 0.45, yaw * 0.38, roll * 0.55])
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=(cr - 0.20) * 26.0)
        _set_eyes(p, brow_deg=brow, pupil_z=yaw / 30.0, blink=_blink_pulse(t, (1.15, 3.15, 4.45)))
        _set_tail(p, pitch=-br * 1.4, yaw=-yaw * 0.12, spread=0.0)
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'wing_fold_{side}', rot=[0.0, 0.0, -s * br * 0.8])
        return p

    return clip(L, pose, steps=48, loop=True)


def make_perch_alert():
    """2.0 s locked-on hunting posture: leaned forward, high spiked crest, fierce glare, subtle ready shrug."""
    L = 2.0

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        _set_perch_grip(p, curl=18.0)
        th = 2.0 * math.pi * t / L
        pulse = math.sin(th)
        scan = math.sin(th * 2.0) * 5.0
        # Slight athletic crouch leaning forward over the branch
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=-0.85)
        _set(p, 'root', pos=[0.0, -0.85, 0.0])
        for side in ('left', 'right'):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
        _set(p, 'body', rot=[11.0 + pulse * 1.2, scan * 0.2, 0.0])
        _set(p, 'neck_1', rot=[-2.5, scan * 0.3, 0.0])
        _set(p, 'neck_2', rot=[-3.5, scan * 0.3, 0.0])
        _set(p, 'head',   rot=[-4.0 + pulse * 1.0, scan * 0.4, math.sin(th) * 4.0])
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=20.0 + pulse * 3.0)
        _set_eyes(p, brow_deg=11.0, pupil_z=0.45 + 0.25 * math.sin(th * 2.0), blink=_blink_pulse(t, (1.45,)))
        _set_tail(p, pitch=-6.0 - pulse * 1.5, spread=0.18)
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'wing_fold_{side}', rot=[-4.0, s * 2.5, -s * (3.5 + pulse * 1.2)])
        return p

    return clip(L, pose, steps=24, loop=True)


def make_perch_call():
    """1.8 s piercing territorial eagle whistle: throws head skyward, beak opens wide showing tongue, crest spikes!"""
    L = 1.8

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        _set_perch_grip(p, curl=16.0)
        u = t / L
        # Crisp anticipation -> high proud cry -> resonant hold -> smooth return to perch_idle!
        cry = bell(u, 0.14, 0.42, 0.84)
        trem = math.sin(t * 28.0) * 1.6 * bell(u, 0.22, 0.48, 0.78)
        _set(p, 'root', pos=[0.0, 0.0, 0.0])
        _set(p, 'body', rot=[-6.0 * cry, 0.0, 0.0])
        _set(p, 'neck_1', rot=[-5.0 * cry, 0.0, 0.0])
        _set(p, 'neck_2', rot=[-9.0 * cry, 0.0, 0.0])
        _set(p, 'head',   rot=[-16.0 * cry + trem, 0.0, 0.0])
        _set(p, 'jaw',    rot=[30.0 * cry + abs(trem) * 1.2, 0.0, 0.0])
        _set(p, 'tongue', rot=[-6.0 * cry, 0.0, 0.0])
        _set_crest(p, raise_delta=26.0 * cry)
        _set_eyes(p, brow_deg=7.0 * cry, pupil_z=0.25 * cry, blink=_blink_pulse(t, (0.12, 1.52)))
        _set_tail(p, pitch=-9.0 * cry, spread=0.35 * cry)
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'wing_fold_{side}', rot=[-3.0 * cry, s * 3.0 * cry, -s * (6.5 * cry)])
        return p

    return clip(L, pose, steps=36, loop=False)


def make_perch_preen():
    """3.2 s intelligent feather care: bends neck cleanly to left shoulder coverts, nibbles 3x, returns to rest."""
    L = 3.2

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        _set_perch_grip(p, curl=14.0)
        u = t / L
        reach = bell(u, 0.08, 0.28, 0.88)
        nibble = max(0.0, math.sin((u - 0.24) * 3.0 * 2.0 * math.pi)) * bell(u, 0.24, 0.55, 0.80)
        _set(p, 'root', pos=[0.0, 0.0, 0.0])
        _set(p, 'body', rot=[4.0 * reach, 8.0 * reach, 3.0 * reach])
        _set(p, 'neck_1', rot=[12.0 * reach, 24.0 * reach, 4.0 * reach])
        _set(p, 'neck_2', rot=[18.0 * reach, 30.0 * reach, 6.0 * reach])
        _set(p, 'head',   rot=[22.0 * reach + nibble * 5.0, 26.0 * reach, -14.0 * reach])
        _set(p, 'jaw',    rot=[12.0 * nibble, 0.0, 0.0])
        _set_crest(p, raise_delta=-6.0 * reach)
        _set_eyes(p, brow_deg=-4.0 * reach, blink=0.45 * reach + _blink_pulse(t, (2.85,)))
        _set_tail(p, pitch=2.0 * reach, yaw=-6.0 * reach, spread=0.05 * reach)
        _set(p, 'wing_fold_left', rot=[-4.0 * reach, 6.0 * reach, -8.0 * reach])
        _set(p, 'wing_fold_right', rot=[0.0, 0.0, 0.0])
        return p

    return clip(L, pose, steps=48, loop=False)


def make_perch_rouse():
    """2.2 s iconic eagle feather-rouse: fluffs crest, briskly shakes folded wings & tail fan, settles sleek."""
    L = 2.2

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        _set_perch_grip(p, curl=16.0)
        u = t / L
        puff = bell(u, 0.10, 0.42, 0.86)
        shake = math.sin(t * 28.0) * bell(u, 0.22, 0.50, 0.76)
        _set(p, 'root', pos=[0.0, 0.0, 0.0])
        _set(p, 'body', rot=[3.0 * puff, shake * 4.0, shake * 7.5])
        _set(p, 'neck_1', rot=[-2.0 * puff, -shake * 3.0, -shake * 4.0])
        _set(p, 'neck_2', rot=[-2.0 * puff, -shake * 2.0, -shake * 3.0])
        _set(p, 'head',   rot=[2.0 * puff, shake * 6.0, -shake * 5.0])
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=24.0 * puff)
        _set_eyes(p, brow_deg=-2.0 * puff, blink=0.75 * bell(u, 0.26, 0.50, 0.72))
        _set_tail(p, pitch=-4.0 * puff, yaw=shake * 10.0, roll=shake * 8.0, spread=0.45 * puff)
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'wing_fold_{side}', rot=[-4.0 * puff, s * (5.0 * puff), -s * (11.0 * puff + shake * 6.0)])
            _set(p, f'wing_fold_tip_{side}', rot=[0.0, s * (4.0 * puff), -s * (shake * 5.0)])
        return p

    return clip(L, pose, steps=44, loop=False)


# ======================================================================================================================
# 2. GROUND SENTINEL, BIPEDAL WALK, BOUNDING HOP, CARCASS TEAR & DEATH
# ======================================================================================================================
def make_idle():
    """3.6 s flat-ground standing idle: feet planted flat at y=0.00 px, crisp avian gaze scans & blinks."""
    L = 3.6
    waypoints = [
        (0.0,   0.0,  0.0,  0.0, 0.15, 2.0),
        (0.85, 20.0,  3.0, -6.0, 0.25, 3.0),
        (1.90, -22.0, 4.0,  7.0, 0.30, 4.0),
        (2.90,  0.0,  0.0,  0.0, 0.15, 2.0),
        (3.60,  0.0,  0.0,  0.0, 0.15, 2.0),
    ]

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        br = math.sin(2.0 * math.pi * t / 1.8)
        yaw, pit, roll, cr, brow = bird_look(t, waypoints, snap_s=0.16)
        _set(p, 'root', pos=[0.0, 0.0, 0.0])
        _set(p, 'body', rot=[br * 0.9, yaw * 0.06, roll * 0.06])
        _set(p, 'neck_1', rot=[-br * 0.3 + pit * 0.22, yaw * 0.28, roll * 0.15])
        _set(p, 'neck_2', rot=[-br * 0.3 + pit * 0.33, yaw * 0.34, roll * 0.30])
        _set(p, 'head',   rot=[-br * 0.3 + pit * 0.45, yaw * 0.38, roll * 0.55])
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=(cr - 0.15) * 20.0)
        _set_eyes(p, brow_deg=brow, pupil_z=yaw / 28.0, blink=_blink_pulse(t, (1.25, 3.05)))
        _set_tail(p, pitch=-br * 1.1, yaw=-yaw * 0.10, spread=0.0)
        return p

    return clip(L, pose, steps=36, loop=True)


WALK_CYCLE_S = 1.0
WALK_DUTY = 0.64
WALK_STRIDE = 11.0
WALK_SPEED_PX_S = WALK_STRIDE / (WALK_DUTY * WALK_CYCLE_S)  # 17.1875 px/s


def make_walk():
    """1.0 s proud bipedal eagle ground strut: exact 2-link IK keeps planted talons dead flat at y=0.00 px,
    sliding smoothly backward at WALK_SPEED_PX_S with ZERO ground clip, subtle raptor waddle & avian head-bob!"""
    L = WALK_CYCLE_S

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        ph = (t / L) % 1.0
        g = biped_bird_gait(ph, duty=WALK_DUTY, stride_len=WALK_STRIDE, lift_h=3.0,
                            waddle_roll=4.5, body_pitch_amp=2.6, head_bob_amp=2.0, cycle_s=L)
        hip_drop = -0.65 + g['body_y'] * 0.55
        _set(p, 'root', pos=[0.0, hip_drop, 0.0])
        _set(p, 'body', rot=[4.0 + g['body_pitch'], 0.0, g['body_roll']])

        # Classic eagle ground head-bob + counter-roll stabilization
        bob_pit = g['head_dz'] * 2.2
        _set(p, 'neck_1', rot=[-2.0 - g['body_pitch'] * 0.3 + bob_pit * 0.35, 0.0, -g['body_roll'] * 0.35])
        _set(p, 'neck_2', rot=[-1.0 - g['body_pitch'] * 0.3 + bob_pit * 0.45, 0.0, -g['body_roll'] * 0.35])
        _set(p, 'head',   rot=[-1.0 - g['body_pitch'] * 0.4 - bob_pit * 0.80, 0.0, -g['body_roll'] * 0.30])
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=3.0)
        _set_eyes(p, brow_deg=3.0, blink=_blink_pulse(t, (0.72,)))
        _set_tail(p, pitch=-3.0 - g['body_pitch'] * 0.5, yaw=-g['body_roll'] * 0.7, spread=0.05)

        for key, s, side in (('l', 1, 'left'), ('r', -1, 'right')):
            ft = g['feet'][key]
            d_hip, d_knee, d_foot = _solve_bird_leg(ft['dy'], ft['dz'], hip_y_shift=hip_drop)
            # Subtle toe curl during swing lift, 100% flat splayed pad when planted!
            lift = ft['lift']
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, -s * g['body_roll'] * 0.35])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot + lift * 14.0, 0.0, s * g['body_roll'] * 0.35])
            for idx in (1, 2, 3):
                _set(p, f'leg_toe{idx}_{side}', rot=[lift * 16.0, 0.0, 0.0])
            _set(p, f'leg_hallux_{side}', rot=[-lift * 14.0, 0.0, 0.0])
            # Hitch folded wingtips cleanly UPWARD (+X on +Z trailing wing!) so flight feathers clear the ground!
            _set(p, f'wing_fold_{side}', rot=[6.0, 0.0, -s * (2.6 + abs(g['body_roll']) * 0.35)])
            _set(p, f'wing_fold_tip_{side}', rot=[4.0, 0.0, 0.0])
        return p

    return clip(L, pose, steps=32, loop=True)


HOP_CYCLE_S = 0.65
HOP_STRIDE = 16.5
HOP_SPEED_PX_S = HOP_STRIDE / HOP_CYCLE_S  # 25.38 px/s


def make_hop():
    """0.65 s bounding ground eagle hop-run: crisp two-footed spring with folded wings flared slightly for balance."""
    L = HOP_CYCLE_S

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = (t / L) % 1.0
        # 0.00..0.32 crouch/push planted; 0.32..0.82 airborne arc; 0.82..1.00 cushioned land!
        if u < 0.32:
            c = math.sin(math.pi * (u / 0.32))
            hip_y = -2.2 * c
            foot_dy = 0.0
            foot_dz = _lerp(-3.5, 4.2, u / 0.32)
            air = 0.0
        elif u < 0.82:
            f = (u - 0.32) / 0.50
            air = math.sin(math.pi * f)
            hip_y = 4.6 * air
            foot_dy = 4.2 * air
            foot_dz = _lerp(4.2, -3.5, ease(f))
        else:
            f = (u - 0.82) / 0.18
            hip_y = -1.6 * math.sin(math.pi * f)
            foot_dy = 0.0
            foot_dz = -3.5
            air = 0.0

        _set(p, 'root', pos=[0.0, hip_y, 0.0])
        bp = 10.0 - 7.0 * air
        _set(p, 'body', rot=[bp, 0.0, 0.0])
        _set(p, 'neck_1', rot=[-bp * 0.30, 0.0, 0.0])
        _set(p, 'neck_2', rot=[-bp * 0.35, 0.0, 0.0])
        _set(p, 'head',   rot=[-bp * 0.35, 0.0, 0.0])
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=8.0 * air)
        _set_eyes(p, brow_deg=6.0)
        _set_tail(p, pitch=-8.0 - 6.0 * air, spread=0.35 * air)

        d_hip, d_knee, d_foot = _solve_bird_leg(foot_dy, foot_dz, hip_y_shift=hip_y)
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot + air * 18.0, 0.0, 0.0])
            for idx in (1, 2, 3):
                _set(p, f'leg_toe{idx}_{side}', rot=[air * 18.0, 0.0, 0.0])
            _set(p, f'wing_fold_{side}', rot=[-6.0 * air, s * (4.0 * air), -s * (14.0 * air + 3.0)])
        return p

    return clip(L, pose, steps=26, loop=True)


def make_eat_tear():
    """2.2 s powerful raptor feeding cycle (ends cleanly upright so eat_tear -> idle has 0.0 px blend jump!)."""
    L = 2.2

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = _clamp(t / L, 0.0, 1.0)
        # 0.00..0.34 plunge beak down to talons; 0.34..0.52 bite & clamp; 0.52..0.76 powerful upward tear pull; 0.76..1.00 gulp & settle!
        if u < 0.34:
            f = ease(u / 0.34)
            lean = 26.0 * f
            neck_d = 32.0 * f
            jaw = 18.0 * math.sin(math.pi * f)
            pull = 0.0
        elif u < 0.52:
            f = (u - 0.34) / 0.18
            lean = 26.0 + 3.0 * math.sin(math.pi * f)
            neck_d = 32.0 + 4.0 * math.sin(math.pi * f)
            jaw = 4.0 * (1.0 - f)
            pull = 0.0
        elif u < 0.76:
            f = ease((u - 0.52) / 0.24)
            lean = _lerp(26.0, 2.0, f)
            neck_d = _lerp(32.0, -14.0, f)
            jaw = 2.0
            pull = math.sin(math.pi * f)
        else:
            f = ease((u - 0.76) / 0.24)
            lean = _lerp(2.0, 0.0, f)
            neck_d = _lerp(-14.0, 0.0, f)
            jaw = 8.0 * math.sin(math.pi * f)
            pull = 0.0

        hip_drop = -1.6 * (lean / 26.0)
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_drop)
        _set(p, 'root', pos=[0.0, hip_drop, 0.0])
        _set(p, 'body', rot=[lean, 0.0, 0.0])
        _set(p, 'neck_1', rot=[neck_d * 0.28, 0.0, 0.0])
        _set(p, 'neck_2', rot=[neck_d * 0.34, 0.0, 0.0])
        _set(p, 'head',   rot=[neck_d * 0.38, pull * 8.0, pull * -6.0])
        _set(p, 'jaw',    rot=[jaw, 0.0, 0.0])
        _set_crest(p, raise_delta=6.0 * math.sin(math.pi * u) + 10.0 * pull)
        _set_eyes(p, brow_deg=8.0 * math.sin(math.pi * u), blink=_blink_pulse(t, (0.45, 1.85)))
        _set_tail(p, pitch=-lean * 0.45, spread=0.22 * pull)
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
            _set(p, f'wing_fold_{side}', rot=[-4.0 * pull, 0.0, -s * (5.0 * math.sin(math.pi * u) + 7.0 * pull)])
        return p

    return clip(L, pose, steps=44, loop=False)


def make_death():
    """1.4 s natural collapse onto the savanna ground (hold_on_last_frame, 0.00 px ground clip, eyelids shut!)."""
    L = 1.4

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = ease(_clamp(t / L, 0.0, 1.0))
        # Phase 1 (0..0.55): Legs buckle smoothly keeping feet on y=0.0; Phase 2 (0.55..1.0): slumps cleanly onto ground!
        sink = _smoothstep(0.0, 0.55, u)
        slump = _smoothstep(0.45, 1.0, u)
        hip_y = -6.2 * sink - 2.6 * slump  # -8.8 px total: breast & folded wings rest flush on savanna ground!
        d_hip, d_knee, d_foot = _solve_bird_leg(1.4 * slump, 2.2 * sink, hip_y_shift=hip_y)
        _set(p, 'root', pos=[0.0, hip_y, 0.0])
        _set(p, 'body', rot=[42.0 * u, 0.0, 26.0 * slump])
        _set(p, 'neck_1', rot=[4.0 * u, -10.0 * u, 6.0 * slump])
        _set(p, 'neck_2', rot=[6.0 * u, -12.0 * u, 8.0 * slump])
        _set(p, 'head',   rot=[-26.0 * u, -12.0 * u, 14.0 * slump])
        _set(p, 'jaw',    rot=[10.0 * u, 0.0, 0.0])
        _set_crest(p, raise_delta=-14.0 * u)
        _set_eyes(p, brow_deg=-4.0 * u, blink=u)
        _set_tail(p, pitch=12.0 * u, spread=0.18 * u)
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, s * (10.0 * slump)])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot - 6.0 * slump, 0.0, 0.0])
            for idx in (1, 2, 3):
                _set(p, f'leg_toe{idx}_{side}', rot=[-6.0 * slump, 0.0, 0.0])
            _set(p, f'leg_hallux_{side}', rot=[6.0 * slump, 0.0, 0.0])
            _set(p, f'wing_fold_{side}', rot=[10.0 * u, s * 10.0 * u, -s * (16.0 * u)])
            _set(p, f'wing_fold_tip_{side}', rot=[6.0 * u, 0.0, 0.0])
        return p

    return clip(L, pose, steps=28, loop='hold')


# ======================================================================================================================
# 3. FLIGHT, SOARING, THERMAL BANKING, HUNTING STOOP & LANDING SUITE
# ======================================================================================================================
def _fly_flap_pose(ph, amp=36.0, heave=2.4):
    """Shared majestic slow-cadence Martial Eagle flapping pose at phase ph in [0, 1)."""
    p = {}
    wc = wing_cycle(ph, flap_amp=amp, up_fold=30.0, wrist_lead=0.14, feather_twist=18.0,
                    asymmetry=0.44, body_heave=heave, tip_flex=16.0)
    _set_flight_base(
        p, body_pitch_extra=wc['body_pitch'] * 0.65, body_y=wc['body_y'],
        leg_tuck=1.0, toe_clench=1.0,
        tail_pitch=-wc['body_pitch'] * 0.55 - 2.0,
        tail_spread=0.35 + wc['power'] * 0.20,
    )
    _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
    _set_crest(p, raise_delta=-10.0)
    _set_eyes(p, brow_deg=6.0)

    for s, side in ((1, 'left'), (-1, 'right')):
        _apply_spread_wing(
            p, s, side,
            sh_roll=wc['shoulder_roll'],
            sh_yaw=wc['shoulder_yaw'],
            sh_pitch=wc['shoulder_pitch'],
            el_roll=wc['elbow_roll'],
            el_yaw=-wc['elbow_fold'] * 0.85,
            ha_roll=wc['wrist_flex'],
            ha_yaw=wc['elbow_fold'] * 0.30,
            ha_pitch=wc['wrist_twist'],
            tip_roll=wc['wrist_flex'] * 0.55 + wc['power'] * 8.0,
            tip_yaw=wc['primary_splay'] * 6.0,
            alula_pitch=wc['power'] * 8.0,
            alula_roll=wc['power'] * 5.0,
        )
    return p


def make_fly_flap():
    """1.0 s deep, authoritative Martial Eagle powered wingbeat (passes wing_wave with clean outer-tip lag!)."""
    L = 1.0
    return clip(L, lambda t: _fly_flap_pose((t / L) % 1.0), steps=32, loop=True)


def make_fly_climb():
    """1.05 s steep nose-up climbing wingbeats after takeoff: heavy forward-swept power strokes & wide lift tail!"""
    L = 1.05

    def pose(t):
        p = {}
        ph = (t / L) % 1.0
        wc = wing_cycle(ph, flap_amp=42.0, up_fold=34.0, wrist_lead=0.15, feather_twist=20.0,
                        asymmetry=0.42, body_heave=3.4, tip_flex=18.0)
        # Negative body_pitch_extra pitches torso UP toward the sky (~21 deg climb angle!)
        _set_flight_base(
            p,
            body_pitch_extra=-21.0 + wc['body_pitch'] * 1.05,
            body_y=wc['body_y'] + 0.8,
            head_pitch=5.0,
            leg_tuck=1.0, toe_clench=1.0,
            tail_pitch=7.5 - wc['body_pitch'] * 0.65,
            tail_spread=0.68 + wc['power'] * 0.22,
        )
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-8.0)
        _set_eyes(p, brow_deg=8.0)
        for s, side in ((1, 'left'), (-1, 'right')):
            _apply_spread_wing(
                p, s, side,
                sh_roll=wc['shoulder_roll'] + 4.0,
                sh_yaw=wc['shoulder_yaw'] + 6.5,
                sh_pitch=wc['shoulder_pitch'] + 5.5,
                el_roll=wc['elbow_roll'],
                el_yaw=-wc['elbow_fold'] * 0.85,
                ha_roll=wc['wrist_flex'],
                ha_yaw=wc['elbow_fold'] * 0.30,
                ha_pitch=wc['wrist_twist'] + 3.0,
                tip_roll=wc['wrist_flex'] * 0.58 + wc['power'] * 10.0,
                tip_yaw=wc['primary_splay'] * 7.5,
                alula_pitch=wc['power'] * 13.0 + 3.0,
                alula_roll=wc['power'] * 7.0,
            )
        return p

    return clip(L, pose, steps=34, loop=True)


# Base thermal-soar wing/body anchor shared by soar_glide(0) and all 5 mid-glide life one-shots!
SOAR_BASE_WING = dict(
    sh_roll=9.5, sh_yaw=-2.5, sh_pitch=3.5,
    el_roll=3.2, el_yaw=-3.0,
    ha_roll=6.5, ha_yaw=0.0, ha_pitch=2.5,
    tip_roll=12.5, tip_yaw=4.5,
    alula_pitch=5.0, alula_roll=3.5,
)


def make_soar_glide():
    """4.0 s visibly alive thermal soaring on 3.32-block wings: buoyant dihedral breathing, upturned slotted tips,
    active twisting/fanning tail rudder, and crisp ground-scanning head! Exact symmetric anchor at t=0 == t=L."""
    L = 4.0
    waypoints = [
        (0.0,   0.0,  8.0,  0.0, 0.0, 6.0),
        (0.95, 24.0, 16.0, -7.0, 0.0, 8.0),   # crisp scan left & down
        (2.15,-24.0, 17.0,  7.0, 0.0, 9.0),   # crisp scan right & down
        (3.30,  0.0,  8.0,  0.0, 0.0, 6.0),
        (4.00,  0.0,  8.0,  0.0, 0.0, 6.0),
    ]

    def pose(t):
        p = {}
        th = 2.0 * math.pi * (t / L)
        # Asymmetric left/right thermal harmonics that BOTH vanish at t=0 and t=L for a 0.0 px anchor seam!
        g1 = math.sin(th) * 0.65 + math.sin(th * 2.0) * 0.35
        g2 = math.sin(th) * 0.65 - math.sin(th * 2.0) * 0.35
        lift = math.sin(th)
        hyaw, hpit, hroll, _, brow = bird_look(t, waypoints, snap_s=0.22)
        _set_flight_base(
            p,
            body_pitch_extra=-2.0 + math.sin(th) * 3.4,
            body_roll=(g1 - g2) * 3.5 + math.sin(th) * 2.2,
            body_y=lift * 2.2,
            head_yaw=hyaw, head_pitch=hpit,
            tail_pitch=-4.5 + lift * 4.5,
            tail_yaw=g1 * 8.5,
            tail_roll=-g1 * 10.5 + math.sin(th * 2.0) * 4.0,
            tail_spread=0.62 + 0.20 * lift,
        )
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-12.0)
        _set_eyes(p, brow_deg=brow, pupil_z=hyaw / 25.0, blink=_blink_pulse(t, (1.70, 3.45)))
        for s, side in ((1, 'left'), (-1, 'right')):
            g = g1 if s > 0 else g2
            _apply_spread_wing(
                p, s, side,
                sh_roll=SOAR_BASE_WING['sh_roll'] + g * 5.0,
                sh_yaw=SOAR_BASE_WING['sh_yaw'] - abs(g) * 1.5,
                sh_pitch=SOAR_BASE_WING['sh_pitch'] + g * 2.0,
                el_roll=SOAR_BASE_WING['el_roll'] + g * 2.8,
                el_yaw=SOAR_BASE_WING['el_yaw'] - max(0.0, -g) * 2.5,
                ha_roll=SOAR_BASE_WING['ha_roll'] + g * 4.2,
                ha_pitch=SOAR_BASE_WING['ha_pitch'] + g * 1.6,
                tip_roll=SOAR_BASE_WING['tip_roll'] + g * 6.0,
                tip_yaw=SOAR_BASE_WING['tip_yaw'] + max(0.0, g) * 2.5,
                alula_pitch=SOAR_BASE_WING['alula_pitch'] + max(0.0, g) * 4.0,
                alula_roll=SOAR_BASE_WING['alula_roll'] + max(0.0, g) * 2.5,
            )
        return p

    return clip(L, pose, steps=48, loop=True)


def make_glide_fast():
    """2.4 s sleek swept gull-wing / tucked M-shape cruise glide with narrowed blade tail (straight cruising & going home)."""
    L = 2.4

    def pose(t):
        p = {}
        th = 2.0 * math.pi * (t / L)
        g1 = math.sin(th) * 0.70 + math.sin(th * 2.0) * 0.30
        g2 = math.sin(th) * 0.70 - math.sin(th * 2.0) * 0.30
        _set_flight_base(
            p,
            body_pitch_extra=8.0 + math.sin(th) * 1.4,
            body_roll=math.sin(th) * 1.4,
            body_y=math.sin(th) * 1.0,
            head_yaw=math.sin(th) * 6.0, head_pitch=2.5,
            tail_pitch=-2.0 + math.sin(th) * 1.8,
            tail_yaw=math.sin(th) * 3.5,
            tail_roll=-math.sin(th) * 4.5,
            tail_spread=0.04 + 0.06 * math.sin(th),
        )
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-18.0)
        _set_eyes(p, brow_deg=11.0, pupil_z=0.35)
        for s, side in ((1, 'left'), (-1, 'right')):
            g = g1 if s > 0 else g2
            _apply_spread_wing(
                p, s, side,
                sh_roll=12.0 + g * 2.0,
                sh_yaw=-14.5,
                sh_pitch=-2.8,
                el_roll=-11.8 + g * 1.4,
                el_yaw=-13.2,
                ha_roll=-6.5 + g * 1.6,
                ha_yaw=-8.5,
                ha_pitch=-2.2,
                tip_roll=1.5 + g * 2.2,
                tip_yaw=-6.0,
                alula_pitch=0.5, alula_roll=0.5,
            )
        return p

    return clip(L, pose, steps=32, loop=True)


def make_bank(direction):
    """2.0 s graceful thermal banking turn ('left' = -19 deg, 'right' = +19 deg) with asymmetric inside-wing tuck,
    active counter-rolled rudder tail, and gimbal-leveled head scanning down into the turn!"""
    L = 2.0
    bank_deg = -19.0 if direction == 'left' else 19.0

    def pose(t):
        p = {}
        th = 2.0 * math.pi * (t / L)
        g1 = math.sin(th) * 0.70 + math.sin(th * 2.0) * 0.30
        g2 = math.sin(th) * 0.70 - math.sin(th * 2.0) * 0.30
        b_norm = bank_deg / 35.0
        look_into = 18.0 if direction == 'left' else -18.0
        _set_flight_base(
            p,
            body_pitch_extra=0.5 + math.sin(th) * 1.5,
            body_roll=bank_deg + g1 * 1.8,
            body_y=math.sin(th) * 1.2,
            head_yaw=look_into + math.sin(th) * 3.5,
            head_pitch=12.0,
            tail_pitch=-6.0 + math.sin(th) * 2.2,
            tail_yaw=b_norm * 13.0 + g1 * 2.8,
            tail_roll=-bank_deg * 0.54 - g1 * 3.5,
            tail_spread=0.78 + 0.12 * math.sin(th),
        )
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-14.0)
        _set_eyes(p, brow_deg=9.0, pupil_z=0.45 if direction == 'left' else -0.45)
        for s, side in ((1, 'left'), (-1, 'right')):
            g = g1 if s > 0 else g2
            # Inside wing (left when bank_deg < 0 -> s*b_norm < 0) tucks slightly; outside wing stretches wider for lift!
            inside = 1.0 if (s * bank_deg < 0.0) else 0.0
            outside = 1.0 - inside
            _apply_spread_wing(
                p, s, side,
                sh_roll=9.0 + g * 2.4 + outside * 3.0 - inside * 1.8,
                sh_yaw=-3.5 - inside * 3.0 + outside * 1.5,
                sh_pitch=3.5 + outside * 1.5,
                el_roll=2.5 + g * 1.6 - inside * 2.8,
                el_yaw=-3.0 - inside * 4.5,
                ha_roll=5.5 + g * 2.4 + outside * 2.0,
                ha_yaw=-inside * 3.0,
                ha_pitch=2.5,
                tip_roll=10.5 + g * 3.4 + outside * 2.5,
                tip_yaw=5.0 + outside * 2.0 - inside * 2.0,
                alula_pitch=7.0 + outside * 3.0,
                alula_roll=4.5,
            )
        return p

    return clip(L, pose, steps=28, loop=True)


def make_glide_flap_burst():
    """2.1 s mid-glide life one-shot: smoothly throws 2 lazy cruise maintenance flaps and settles right back into
    soar_glide(0)! Sound hooks (wingBeat): tick 10 (0.50 s) and tick 26 (1.30 s)."""
    L = 2.1

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        # Smooth bell envelope ramping wingbeat onto SOAR_BASE_WING (exact 0 at u=0 and u=1!)
        env = bell(u, 0.05, 0.44, 0.95)
        # Second beat is slightly lazier (~78% power) as the eagle coasts back into a glide
        decay = _lerp(1.0, 0.78, _smoothstep(0.45, 0.85, u))
        ph = ((u - 0.05) / 0.90) * 2.0 if 0.05 < u < 0.95 else 0.0
        wc = wing_cycle(ph, flap_amp=30.0 * decay, up_fold=24.0 * decay, wrist_lead=0.14,
                        feather_twist=14.0 * decay, asymmetry=0.45, body_heave=2.2 * decay, tip_flex=14.0 * decay)
        e = env
        _set_flight_base(
            p,
            body_pitch_extra=_lerp(-2.0, wc['body_pitch'] * 0.65 - 1.5, e),
            body_roll=0.0,
            body_y=wc['body_y'] * e,
            head_yaw=0.0, head_pitch=_lerp(8.0, 4.0, e),
            tail_pitch=_lerp(-4.5, -wc['body_pitch'] * 0.55 - 2.0, e),
            tail_yaw=0.0, tail_roll=0.0,
            tail_spread=_lerp(0.62, 0.44 + wc['power'] * 0.24, e),
        )
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-12.0)
        _set_eyes(p, brow_deg=6.0)
        for s, side in ((1, 'left'), (-1, 'right')):
            _apply_spread_wing(
                p, s, side,
                sh_roll=_lerp(SOAR_BASE_WING['sh_roll'], wc['shoulder_roll'] + 4.0, e),
                sh_yaw=_lerp(SOAR_BASE_WING['sh_yaw'], wc['shoulder_yaw'], e),
                sh_pitch=_lerp(SOAR_BASE_WING['sh_pitch'], wc['shoulder_pitch'], e),
                el_roll=_lerp(SOAR_BASE_WING['el_roll'], wc['elbow_roll'], e),
                el_yaw=_lerp(SOAR_BASE_WING['el_yaw'], -wc['elbow_fold'] * 0.80, e),
                ha_roll=_lerp(SOAR_BASE_WING['ha_roll'], wc['wrist_flex'] + 2.0, e),
                ha_yaw=_lerp(SOAR_BASE_WING['ha_yaw'], wc['elbow_fold'] * 0.28, e),
                ha_pitch=_lerp(SOAR_BASE_WING['ha_pitch'], wc['wrist_twist'], e),
                tip_roll=_lerp(SOAR_BASE_WING['tip_roll'], wc['wrist_flex'] * 0.55 + wc['power'] * 8.0 + 4.0, e),
                tip_yaw=_lerp(SOAR_BASE_WING['tip_yaw'], wc['primary_splay'] * 6.0, e),
                alula_pitch=_lerp(SOAR_BASE_WING['alula_pitch'], wc['power'] * 9.0 + 2.0, e),
                alula_roll=_lerp(SOAR_BASE_WING['alula_roll'], wc['power'] * 5.0 + 2.0, e),
            )
        return p

    return clip(L, pose, steps=42, loop=False)


def make_glide_gust():
    """1.8 s wind-gust balance check: savanna crosswind bumps one wing down while the opposite tip flexes up,
    alula thumbs pop, and the tail snaps wide and twisted to counter-correct — head stays gimbal-locked steady!"""
    L = 1.8

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        hit = bell(u, 0.06, 0.34, 0.72)
        rebound = bell(u, 0.48, 0.68, 0.94)
        roll = 16.0 * hit - 6.0 * rebound
        flare = max(hit, rebound * 0.65)
        _set_flight_base(
            p,
            body_pitch_extra=-2.0 - 4.0 * hit + 2.0 * rebound,
            body_roll=roll,
            body_y=2.4 * hit - 0.8 * rebound,
            head_yaw=-6.0 * hit, head_pitch=8.0 + 3.0 * hit,
            tail_pitch=-4.5 + 8.0 * hit - 3.0 * rebound,
            tail_yaw=14.0 * hit - 5.0 * rebound,
            tail_roll=-18.0 * hit + 7.0 * rebound,
            tail_spread=_clamp(0.62 + 0.34 * flare, 0.0, 0.98),
        )
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-12.0 + 8.0 * hit)
        _set_eyes(p, brow_deg=6.0 + 5.0 * hit)
        # Left wing (s=+1) catches the gust and bends upward/spills air; right wing (s=-1) dips & flexes wrist to steady!
        for s, side in ((1, 'left'), (-1, 'right')):
            if s > 0:
                _apply_spread_wing(
                    p, s, side,
                    sh_roll=SOAR_BASE_WING['sh_roll'] + 12.0 * hit - 4.0 * rebound,
                    sh_yaw=SOAR_BASE_WING['sh_yaw'] - 4.0 * hit,
                    sh_pitch=SOAR_BASE_WING['sh_pitch'] + 10.0 * hit,
                    el_roll=SOAR_BASE_WING['el_roll'] + 8.0 * hit - 3.0 * rebound,
                    el_yaw=SOAR_BASE_WING['el_yaw'] - 6.0 * hit,
                    ha_roll=SOAR_BASE_WING['ha_roll'] + 11.0 * hit - 3.0 * rebound,
                    ha_pitch=SOAR_BASE_WING['ha_pitch'] + 8.0 * hit,
                    tip_roll=SOAR_BASE_WING['tip_roll'] + 14.0 * hit - 4.0 * rebound,
                    tip_yaw=SOAR_BASE_WING['tip_yaw'] + 6.0 * hit,
                    alula_pitch=SOAR_BASE_WING['alula_pitch'] + 16.0 * hit,
                    alula_roll=SOAR_BASE_WING['alula_roll'] + 9.0 * hit,
                )
            else:
                _apply_spread_wing(
                    p, s, side,
                    sh_roll=SOAR_BASE_WING['sh_roll'] - 13.0 * hit + 6.0 * rebound,
                    sh_yaw=SOAR_BASE_WING['sh_yaw'] + 5.0 * hit,
                    sh_pitch=SOAR_BASE_WING['sh_pitch'] - 4.0 * hit + 5.0 * rebound,
                    el_roll=SOAR_BASE_WING['el_roll'] - 10.0 * hit + 5.0 * rebound,
                    el_yaw=SOAR_BASE_WING['el_yaw'] - 10.0 * hit,
                    ha_roll=SOAR_BASE_WING['ha_roll'] - 8.0 * hit + 6.0 * rebound,
                    ha_pitch=SOAR_BASE_WING['ha_pitch'] + 6.0 * hit,
                    tip_roll=SOAR_BASE_WING['tip_roll'] - 6.0 * hit + 8.0 * rebound,
                    tip_yaw=SOAR_BASE_WING['tip_yaw'] + 5.0 * hit,
                    alula_pitch=SOAR_BASE_WING['alula_pitch'] + 14.0 * hit,
                    alula_roll=SOAR_BASE_WING['alula_roll'] + 8.0 * hit,
                )
        return p

    return clip(L, pose, steps=36, loop=False)


def make_glide_scan():
    """4.4 s rich two-sided hunting scan while gliding: slows slightly with fanned tail & raised alula, rocks left to
    peer steeply down below its left wing with crisp avian saccades & head-tilt, holds a keen center downward check,
    rocks right to scan the opposite flank of the savanna, then levels serenely back into soar_glide(0)!"""
    L = 4.4
    # (time_s, yaw_deg, pitch_deg, head_roll_tilt_deg, crest_01, brow_deg)
    # Exact match to soar_glide(0) at t=0 and t=L: yaw=0, pitch=8, roll=0, crest=0, brow=6
    waypoints = [
        (0.00,   0.0,  8.0,   0.0, 0.00,  6.0),
        (0.65,  26.0, 36.0, -11.0, 0.72, 12.0),  # crisp saccade down-left peering past dropped left wing
        (1.45,  20.0, 40.0, -14.0, 0.85, 13.0),  # curious deeper head-tilt locking onto grass below
        (2.15,   0.0, 38.0,   0.0, 0.65, 11.0),  # checks straight below belly during rock-over
        (2.90, -26.0, 36.0,  11.0, 0.80, 12.0),  # sharp saccade down-right past dipped right wing
        (3.60, -18.0, 38.0,  13.0, 0.90, 13.0),  # keen fixation hold — checking for movement!
        (4.15,   0.0,  8.0,   0.0, 0.00,  6.0),  # smooth return to cruising gaze
        (4.40,   0.0,  8.0,   0.0, 0.00,  6.0),
    ]

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        # Overall hunting-attention envelope (slows slightly with fanned tail & lifted alula)
        attn = bell(u, 0.05, 0.48, 0.95)
        # Two distinct wing-rocking peeks: left wing dips first (0.06..0.52), then right wing dips (0.48..0.94)!
        peek_l = bell(u, 0.06, 0.28, 0.54)
        peek_r = bell(u, 0.46, 0.72, 0.94)
        rock = peek_r - peek_l  # -1 rocking left, +1 rocking right
        hyaw, hpit, hroll, hcr, brow = bird_look(t, waypoints, snap_s=0.22)

        body_roll = 13.5 * rock
        _set_flight_base(
            p,
            body_pitch_extra=-2.0 + 6.0 * attn - 1.5 * abs(rock),
            body_roll=body_roll,
            body_y=1.6 * attn + 0.8 * math.sin(2.0 * math.pi * u),
            head_yaw=hyaw,
            head_pitch=hpit,
            tail_pitch=-4.5 + 8.5 * attn,
            tail_yaw=10.5 * rock,
            tail_roll=-12.5 * rock,
            tail_spread=_clamp(0.62 + 0.28 * attn, 0.0, 0.94),
        )
        # Add expressive curious raptor head-tilt on top of gimbal-stabilized head!
        if abs(hroll) > 1e-4:
            p['head']['rotation'][2] += hroll * 0.70
            p['neck_2']['rotation'][2] += hroll * 0.30
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-12.0 + 22.0 * hcr)
        _set_eyes(p, brow_deg=brow, pupil_z=_clamp(hyaw / 26.0, -0.75, 0.75), blink=_blink_pulse(t, (1.85, 3.90)))
        for s, side in ((1, 'left'), (-1, 'right')):
            # When rocking left (rock < 0), left wing (s=+1) drops slightly & sweeps slightly forward-open to look under;
            # opposite wing lifts higher with upturned primary tips to stay buoyant!
            dip = s * rock  # negative on the lower/peeking side, positive on the upper/lifting side
            _apply_spread_wing(
                p, s, side,
                sh_roll=SOAR_BASE_WING['sh_roll'] + 6.5 * dip + 2.5 * attn,
                sh_yaw=SOAR_BASE_WING['sh_yaw'] + 2.5 * attn - 2.0 * max(0.0, -dip),
                sh_pitch=SOAR_BASE_WING['sh_pitch'] + 5.5 * attn + 2.5 * max(0.0, dip),
                el_roll=SOAR_BASE_WING['el_roll'] + 3.2 * dip + 1.5 * attn,
                el_yaw=SOAR_BASE_WING['el_yaw'] - 3.5 * max(0.0, -dip),
                ha_roll=SOAR_BASE_WING['ha_roll'] + 4.0 * dip + 3.0 * attn,
                ha_pitch=SOAR_BASE_WING['ha_pitch'] + 4.0 * attn,
                tip_roll=SOAR_BASE_WING['tip_roll'] + 5.5 * dip + 4.5 * attn,
                tip_yaw=SOAR_BASE_WING['tip_yaw'] + 3.5 * attn,
                alula_pitch=SOAR_BASE_WING['alula_pitch'] + 11.0 * attn,
                alula_roll=SOAR_BASE_WING['alula_roll'] + 6.5 * attn,
            )
        return p

    return clip(L, pose, steps=64, loop=False)


def make_glide_call():
    """1.8 s piercing mid-air sky whistle: throws head skyward, opens beak wide showing tongue, flares crest & tail
    while riding a thermal, then settles back into soar_glide(0). Sound hook at tick 7 (0.35 s, same as perch_call)."""
    L = 1.8

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        cry = bell(u, 0.10, 0.42, 0.88)
        trem = math.sin(t * 28.0) * 1.4 * bell(u, 0.20, 0.48, 0.78)
        _set_flight_base(
            p,
            body_pitch_extra=-2.0 - 5.5 * cry,
            body_roll=0.0,
            body_y=1.4 * cry,
            head_yaw=0.0,
            head_pitch=8.0 - 26.0 * cry + trem,
            tail_pitch=-4.5 - 6.0 * cry,
            tail_yaw=0.0, tail_roll=0.0,
            tail_spread=_clamp(0.62 + 0.24 * cry, 0.0, 0.90),
        )
        _set(p, 'jaw', rot=[28.0 * cry + abs(trem) * 1.1, 0.0, 0.0])
        _set(p, 'tongue', rot=[-6.0 * cry, 0.0, 0.0])
        _set_crest(p, raise_delta=-12.0 + 26.0 * cry)
        _set_eyes(p, brow_deg=6.0 + 4.0 * cry, pupil_z=0.25 * cry, blink=_blink_pulse(t, (0.12, 1.55)))
        for s, side in ((1, 'left'), (-1, 'right')):
            _apply_spread_wing(
                p, s, side,
                sh_roll=SOAR_BASE_WING['sh_roll'] - 4.5 * cry,
                sh_yaw=SOAR_BASE_WING['sh_yaw'] + 2.5 * cry,
                sh_pitch=SOAR_BASE_WING['sh_pitch'] + 3.0 * cry,
                el_roll=SOAR_BASE_WING['el_roll'] - 2.0 * cry,
                el_yaw=SOAR_BASE_WING['el_yaw'],
                ha_roll=SOAR_BASE_WING['ha_roll'] + 3.0 * cry,
                ha_pitch=SOAR_BASE_WING['ha_pitch'] + 2.0 * cry,
                tip_roll=SOAR_BASE_WING['tip_roll'] + 4.0 * cry,
                tip_yaw=SOAR_BASE_WING['tip_yaw'] + 3.0 * cry,
                alula_pitch=SOAR_BASE_WING['alula_pitch'] + 5.0 * cry,
                alula_roll=SOAR_BASE_WING['alula_roll'] + 3.0 * cry,
            )
        return p

    return clip(L, pose, steps=36, loop=False)


def make_stoop_dive():
    """1.4 s high-speed hunting stoop: nose-down +20 deg, wings swept into crisp M-delta (ZERO midline crossing!)."""
    L = 1.4

    def pose(t):
        p = {}
        th = 2.0 * math.pi * (t / L)
        trem = math.sin(th * 2.0) * 1.2
        _set_flight_base(
            p, body_pitch_extra=20.0 + trem * 0.4, body_roll=math.sin(th) * 2.0,
            head_pitch=-6.0, leg_tuck=1.02, toe_clench=1.0,
            tail_pitch=-2.0, tail_spread=-0.08,
        )
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-20.0)
        _set_eyes(p, brow_deg=14.0, pupil_z=0.55)
        for s, side in ((1, 'left'), (-1, 'right')):
            _apply_spread_wing(
                p, s, side,
                sh_roll=12.0 + trem, sh_yaw=-18.0, sh_pitch=-6.0,
                el_roll=-6.0, el_yaw=-14.0,
                ha_roll=-6.0 + trem * 0.6, ha_yaw=-10.0, ha_pitch=-4.0,
                tip_roll=-4.0 + trem, tip_yaw=-6.0,
                alula_pitch=0.0, alula_roll=0.0,
            )
        return p

    return clip(L, pose, steps=24, loop=True)


def make_stoop_strike():
    """1.1 s terminal prey snatch: starts flush from stoop_dive, flares wings & shoots talons wide forward to snatch!"""
    L = 1.1

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        # Starts cleanly from exact stoop_dive angles (0.0 px switch jump!) -> flares & snatches -> pulls into fly_flap!
        thrust = bell(u, 0.06, 0.46, 0.84)
        clench = _smoothstep(0.46, 0.58, u) * (1.0 - _smoothstep(0.75, 0.98, u))
        flare = bell(u, 0.08, 0.50, 0.88)
        f_out = _smoothstep(0.0, 0.35, u)
        pitch_ex = _lerp(20.0, -22.0, _smoothstep(0.0, 0.48, u)) + _lerp(0.0, 22.0, _smoothstep(0.55, 1.0, u))
        leg_tuck = _lerp(1.02, 1.0, f_out) - thrust * 1.48  # +78 deg tucked -> -37 deg shot forward!
        toe_open = 1.0 - thrust * 1.15 + clench * 1.35

        _set_flight_base(
            p, body_pitch_extra=pitch_ex, body_y=2.2 * flare,
            head_pitch=_lerp(-6.0, 14.0, thrust), leg_tuck=leg_tuck, toe_clench=_clamp(toe_open, -0.35, 1.15),
            tail_pitch=_lerp(-2.0, 22.0, flare), tail_spread=_lerp(-0.08, 0.88, flare),
        )
        _set(p, 'jaw', rot=[18.0 * bell(u, 0.25, 0.48, 0.72), 0.0, 0.0])
        _set_crest(p, raise_delta=_lerp(-20.0, 16.0, flare))
        _set_eyes(p, brow_deg=14.0, pupil_z=0.55)
        for s, side in ((1, 'left'), (-1, 'right')):
            _apply_spread_wing(
                p, s, side,
                sh_roll=_lerp(12.0, 32.0, flare), sh_yaw=_lerp(-18.0, 14.0, flare), sh_pitch=_lerp(-6.0, 20.0, flare),
                el_roll=_lerp(-6.0, -4.0, flare), el_yaw=_lerp(-14.0, 0.0, flare),
                ha_roll=_lerp(-6.0, 12.0, flare), ha_yaw=_lerp(-10.0, 0.0, flare), ha_pitch=_lerp(-4.0, 16.0, flare),
                tip_roll=_lerp(-4.0, 14.0, flare), tip_yaw=_lerp(-6.0, 10.0, flare),
                alula_pitch=22.0 * flare, alula_roll=12.0 * flare,
            )
        return p

    return clip(L, pose, steps=30, loop=False)


def make_takeoff():
    """1.2 s explosive launch: crouched perch coil -> upward leap & wing pop (fold 1->0, spread 0->1) -> power beats!"""
    L = 1.2

    def pose(t):
        p = {}
        u = t / L
        if u < 0.26:
            # Phase 1: Athletic crouch coil on perch/ground (folded wings active, feet planted cleanly!)
            c = ease(u / 0.26)
            hip_y = -2.8 * c
            d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_y)
            _wings_visibility(p, fold_s=1.0, spread_s=0.0)
            _set(p, 'root', pos=[0.0, hip_y, 0.0])
            _set(p, 'body', rot=[22.0 * c, 0.0, 0.0])
            _set(p, 'neck_1', rot=[-6.0 * c, 0.0, 0.0])
            _set(p, 'neck_2', rot=[-8.0 * c, 0.0, 0.0])
            _set(p, 'head',   rot=[-8.0 * c, 0.0, 0.0])
            _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
            _set_crest(p, raise_delta=-8.0 * c)
            _set_eyes(p, brow_deg=10.0 * c)
            _set_tail(p, pitch=-8.0 * c, spread=0.25 * c)
            for s, side in ((1, 'left'), (-1, 'right')):
                _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
                _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
                _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
                _set(p, f'wing_fold_{side}', rot=[-8.0 * c, s * 6.0 * c, -s * (18.0 * c)])
            return p

        # Phase 2 & 3 (u >= 0.26): the launch downstrokes -> seamless into fly_flap(0)! The capes swap for spread wings
        # folded as they lie (TAKEOFF_SWAP), which then open into the first beat (TAKEOFF_OPEN; BUGS 513)
        f_air = _smoothstep(0.26, 0.44, u)
        pop = _smoothstep(*TAKEOFF_SWAP, u)
        fold_s = 1.0 - pop
        spread_s = pop
        tucked = 1.0 - _smoothstep(*TAKEOFF_OPEN, u)

        # Blend smoothly from launch stroke into exact _fly_flap_pose(0.0) at u=1.0!
        f_end = _smoothstep(0.42, 1.0, u)
        ph_beat = (u - 0.30) / 0.70  # 1 full powerful launch cycle ending at ph=1.0 == fly_flap(0.0)!
        wc = wing_cycle(ph_beat, flap_amp=42.0 - 6.0 * f_end, up_fold=28.0, wrist_lead=0.14,
                        feather_twist=20.0, asymmetry=0.44, body_heave=2.8, tip_flex=16.0)

        tuck = _smoothstep(0.32, 0.88, u)
        _set_flight_base(
            p,
            body_pitch_extra=_lerp(-24.0, wc['body_pitch'] * 0.65, f_air),
            body_y=_lerp(-1.2, wc['body_y'], f_air),
            leg_tuck=tuck, toe_clench=tuck,
            tail_pitch=-wc['body_pitch'] * 0.55 - 2.0,
            tail_spread=_lerp(0.60, 0.35 + wc['power'] * 0.20, f_end),
        )
        _wings_visibility(p, fold_s=fold_s, spread_s=spread_s)
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-10.0)
        _set_eyes(p, brow_deg=8.0)
        for s, side in ((1, 'left'), (-1, 'right')):
            beat = dict(
                sh_roll=wc['shoulder_roll'], sh_yaw=wc['shoulder_yaw'], sh_pitch=wc['shoulder_pitch'],
                el_roll=wc['elbow_roll'], el_yaw=-wc['elbow_fold'] * 0.85,
                ha_roll=wc['wrist_flex'], ha_yaw=wc['elbow_fold'] * 0.30, ha_pitch=wc['wrist_twist'],
                tip_roll=wc['wrist_flex'] * 0.55 + wc['power'] * 8.0, tip_yaw=wc['primary_splay'] * 6.0,
                alula_pitch=wc['power'] * 14.0, alula_roll=wc['power'] * 8.0,
            )
            _apply_spread_wing(p, s, side, **_tuck_blend(beat, tucked))
            _set(p, f'wing_fold_{side}', rot=[-8.0, s * 6.0, -s * 18.0])
        return p

    return clip(L, pose, steps=36, loop=False)


TAKEOFF_SWAP = (0.26, 0.37)  # the takeoff's swap of the capes for spread wings laid back (clip fraction)
TAKEOFF_OPEN = (0.30, 0.50)  # ... which then open into the first beat


def make_land_flare():
    """1.2 s dramatic aerodynamic braking flare -> cushioned touchdown -> clean wing fold -> regal perched settle!"""
    L = 1.2

    def pose(t):
        p = {}
        u = t / L
        if u < 0.60:
            # Phase 1: Full aerodynamic braking flare (body upright, alula raised, wide tail fan, talons thrust forward!)
            f = ease(u / 0.60)
            flare = math.sin(math.pi * min(1.0, u / 0.56))
            # Transition smoothly from horizontal flight (+48 delta) -> upright perch (0 delta)
            body_ex = _lerp(0.0, -PERCH_BODY_PITCH + 4.0, f)
            leg_tuck = _lerp(1.0, -0.42, f)
            toe_cl = _lerp(1.0, -0.22, f)
            _set_flight_base(
                p, body_pitch_extra=body_ex, body_y=_lerp(2.4, 0.0, f),
                head_pitch=6.0 * flare, leg_tuck=leg_tuck, toe_clench=toe_cl,
                tail_pitch=24.0 * flare, tail_spread=0.85 * flare + 0.15,
            )
            # From touchdown the spread wings fold in against the flanks (LAND_FOLD); they swap for the capes only once
            # folded (LAND_SWAP), where both sets lie alike (BUGS 513)
            _land_wings(p, u, flare)
            _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
            _set_crest(p, raise_delta=12.0 * flare)
            _set_eyes(p, brow_deg=8.0 * flare)
            return p

        # Phase 2 (u >= 0.60): Cushioned knee absorb on touchdown -> regal perched settle matching perch_idle(0)!
        f2 = (u - 0.60) / 0.40
        absorb = math.sin(math.pi * min(1.0, f2 * 1.35)) * (1.0 - f2)
        hip_y = -2.2 * absorb
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_y)
        _set_perch_grip(p, curl=14.0 * ease(f2))
        _set(p, 'root', pos=[0.0, hip_y, 0.0])
        _set(p, 'body', rot=[6.0 * absorb, 0.0, 0.0])
        _set(p, 'neck_1', rot=[-2.0 * absorb, 0.0, 0.0])
        _set(p, 'neck_2', rot=[-2.0 * absorb, 0.0, 0.0])
        _set(p, 'head',   rot=[-2.0 * absorb, 0.0, 0.0])
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=10.0 * absorb)
        _set_eyes(p, brow_deg=2.0, blink=_blink_pulse(t, (1.02,)))
        _set_tail(p, pitch=-8.0 * absorb, spread=0.35 * (1.0 - ease(f2)))
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
        _land_wings(p, u, 0.0, absorb)
        return p

    return clip(L, pose, steps=36, loop=False)


LAND_FOLD = (0.48, 0.74)     # the landing's fold of the spread wings (clip fraction)
LAND_SWAP = (0.64, 0.82)     # ... and their swap for the capes as they fold (about 4 ticks)


def _land_wings(p, u, flare, absorb=0.0):
    """The landing's wings: the flare's spread wings folding in from touchdown, swapped for the capes once folded."""
    k = _smoothstep(*LAND_FOLD, u)
    swap = _smoothstep(*LAND_SWAP, u)
    _wings_visibility(p, fold_s=swap, spread_s=1.0 - swap)
    for s, side in ((1, 'left'), (-1, 'right')):
        open_pose = dict(sh_roll=34.0 * flare, sh_yaw=16.0 * flare, sh_pitch=28.0 * flare, el_roll=-8.0 * flare,
                         ha_roll=14.0 * flare, ha_pitch=20.0 * flare, tip_roll=16.0 * flare, tip_yaw=10.0 * flare,
                         alula_pitch=24.0 * flare, alula_roll=12.0 * flare)
        _apply_spread_wing(p, s, side, **_tuck_blend(open_pose, k))
        _set(p, f'wing_fold_{side}', rot=[-4.0 * absorb, 0.0, -s * (10.0 * absorb)])


# ======================================================================================================================
# 4. PARENT NESTING, EGG INCUBATION, PREY-CARRY, CHICK FEEDING & STICK-BUILDING SUITE (2026-11-30)
# ======================================================================================================================
INCUBATE_HIP_Y = -9.2        # Deep cozy brooding squat inside straw cup (belly cradles egg ~2.5 px off straw, feet at y=0!)
INCUBATE_BODY_PITCH = 40.0   # +40 deg delta from 48 deg perch -> 88 deg horizontal warm pancake over Style A egg!
INCUBATE_FOOT_DZ = 2.0       # Feet tucked gently back beside the egg clutch


def _incubate_base_pose(pose, hip_y=INCUBATE_HIP_Y, body_pitch=INCUBATE_BODY_PITCH,
                        body_yaw=0.0, body_roll=0.0, head_yaw=0.0, head_pitch=0.0, head_roll=0.0,
                        wing_fluff=1.0, tail_lift=-18.0, foot_dz=INCUBATE_FOOT_DZ,
                        crest_delta=-4.0, brow_deg=1.5, blink=0.0, jaw_deg=0.0):
    """Shared cozy egg-brooding posture so nest_sit_down / nest_incubate / nest_egg_turn / nest_stand_up
    join with 0.0 deg seams and 0.00 px ground clipping!"""
    _wings_visibility(pose, fold_s=1.0, spread_s=0.0)
    d_hip, d_knee, d_foot = _solve_bird_leg(0.0, foot_dz, hip_y_shift=hip_y)
    _set(pose, 'root', pos=[0.0, hip_y, 0.0])
    _set(pose, 'body', rot=[body_pitch, body_yaw, body_roll])

    # Counter-pitch neck & head smoothly so parent keeps a level watchful gaze over the eyrie rim!
    cp = -body_pitch
    _set(pose, 'neck_1', rot=[cp * 0.24 + head_pitch * 0.28, head_yaw * 0.28, head_roll * 0.16 - body_roll * 0.30])
    _set(pose, 'neck_2', rot=[cp * 0.34 + head_pitch * 0.34, head_yaw * 0.34, head_roll * 0.30 - body_roll * 0.35])
    _set(pose, 'head',   rot=[cp * 0.42 + head_pitch * 0.38, head_yaw * 0.38, head_roll * 0.54 - body_roll * 0.35])
    _set(pose, 'jaw', rot=[jaw_deg, 0.0, 0.0])
    _set_crest(pose, raise_delta=crest_delta)
    _set_eyes(pose, brow_deg=brow_deg, pupil_z=head_yaw / 30.0, blink=blink)
    # Lift tail fan gently UP over the rear stick rim (-X pitches tail up in body-local space!)
    _set_tail(pose, pitch=tail_lift, yaw=-head_yaw * 0.08, spread=0.14 * wing_fluff)

    for s, side in ((1, 'left'), (-1, 'right')):
        _set(pose, f'leg_upper_{side}', rot=[d_hip, 0.0, s * (4.5 * wing_fluff)])
        _set(pose, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
        _set(pose, f'leg_foot_{side}',  rot=[d_foot, 0.0, -s * (3.0 * wing_fluff)])
        # Relaxed toes tucked softly in straw beside the egg
        for idx in (1, 2, 3):
            _set(pose, f'leg_toe{idx}_{side}', rot=[4.0 * wing_fluff, 0.0, 0.0])
        _set(pose, f'leg_hallux_{side}', rot=[-4.0 * wing_fluff, 0.0, 0.0])
        # Fluffed folded wing capes draping warmly around the egg while tips clear the nest floor!
        _set(pose, f'wing_fold_{side}', rot=[10.0 * wing_fluff, s * (6.0 * wing_fluff), -s * (12.0 * wing_fluff)])
        _set(pose, f'wing_fold_tip_{side}', rot=[8.0 * wing_fluff, 0.0, 0.0])


def make_nest_sit_down():
    """1.4 s cozy settle onto the egg: lowers into straw cup, shuffles brood patch side-to-side, fluffs wings -> nest_incubate(0)."""
    L = 1.4

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        f_down = _smoothstep(0.0, 0.62, u)
        shimmy_env = bell(u, 0.42, 0.68, 0.94)
        shimmy = math.sin((u - 0.42) * 2.0 * 2.0 * math.pi / 0.52) * shimmy_env
        fluff = _smoothstep(0.32, 0.92, u) + 0.25 * shimmy_env

        _incubate_base_pose(
            p,
            hip_y=INCUBATE_HIP_Y * f_down - 0.45 * abs(shimmy),
            body_pitch=INCUBATE_BODY_PITCH * f_down + 2.0 * shimmy_env,
            body_yaw=shimmy * 4.5,
            body_roll=shimmy * 8.5,
            head_yaw=0.0,
            head_pitch=14.0 * bell(u, 0.06, 0.28, 0.55),  # glances down at the egg before sitting!
            head_roll=0.0,
            wing_fluff=_clamp(fluff, 0.0, 1.25),
            tail_lift=-18.0 * f_down,
            foot_dz=INCUBATE_FOOT_DZ * f_down,
            crest_delta=_lerp(0.0, -4.0, f_down) + 4.0 * shimmy_env,
            brow_deg=_lerp(2.0, 1.5, f_down),
            blink=_blink_pulse(t, (0.95,)),
        )
        return p

    return clip(L, pose, steps=28, loop=False)


def make_nest_incubate():
    """4.8 s watchful egg-brooding loop: deep cozy squat, fluffed warm wing capes, breathing, avian horizon watch & soft blinks."""
    L = 4.8
    waypoints = [
        (0.0,   0.0,   0.0,  0.0, 0.12, 1.5),
        (0.95, 22.0,  -3.0, -5.0, 0.22, 2.5),
        (2.15,  6.0,   4.0,  3.0, 0.10, 0.5),
        (3.15, -24.0, -2.0,  6.0, 0.24, 3.0),
        (4.15,  0.0,   0.0,  0.0, 0.12, 1.5),
        (4.80,  0.0,   0.0,  0.0, 0.12, 1.5),
    ]

    def pose(t):
        p = {}
        br = math.sin(2.0 * math.pi * t / 2.4)
        cozy = math.sin((t - 2.0) * 14.0) * bell(t / L, 0.40, 0.48, 0.56)
        yaw, pit, roll, cr, brow = bird_look(t, waypoints, snap_s=0.20)
        _incubate_base_pose(
            p,
            hip_y=INCUBATE_HIP_Y + br * 0.22,
            body_pitch=INCUBATE_BODY_PITCH + br * 1.1,
            body_yaw=yaw * 0.06,
            body_roll=cozy * 3.5,
            head_yaw=yaw,
            head_pitch=pit,
            head_roll=roll,
            wing_fluff=1.0 + br * 0.05 + abs(cozy) * 0.12,
            tail_lift=-18.0 - br * 1.2,
            foot_dz=INCUBATE_FOOT_DZ,
            crest_delta=-4.0 + (cr - 0.12) * 18.0,
            brow_deg=brow,
            blink=_blink_pulse(t, (1.45, 2.35, 4.35), dur=0.26),
        )
        return p

    return clip(L, pose, steps=48, loop=True)


def make_nest_egg_turn():
    """2.8 s tender egg-turning care (starts & ends flush at nest_incubate(0)!): rises slightly, hooks/rolls egg beneath
    breast twice with beak tip (ticks 20 & 29), then wiggles warmly back down over the clutch."""
    L = 2.8

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        rise = bell(u, 0.05, 0.34, 0.78)
        tuck = bell(u, 0.18, 0.48, 0.72)
        nudge1 = bell(u, 0.26, 0.37, 0.47)
        nudge2 = bell(u, 0.47, 0.57, 0.68)
        nudge = nudge1 + nudge2
        shimmy_env = bell(u, 0.70, 0.83, 0.97)
        shimmy = math.sin((u - 0.70) * 2.0 * 2.0 * math.pi / 0.27) * shimmy_env

        _incubate_base_pose(
            p,
            hip_y=INCUBATE_HIP_Y + 3.2 * rise - 0.4 * abs(shimmy),
            body_pitch=INCUBATE_BODY_PITCH + 6.0 * tuck - 5.0 * rise,
            body_yaw=shimmy * 4.0,
            body_roll=shimmy * 7.0,
            head_yaw=(nudge1 * 8.0 - nudge2 * 9.0),
            head_pitch=72.0 * tuck + 16.0 * nudge,  # dips beak right down to ~6 px to hook & roll Style A egg!
            head_roll=(nudge1 * -10.0 + nudge2 * 10.0),
            wing_fluff=1.0 - 0.25 * rise + 0.18 * shimmy_env,
            tail_lift=-18.0 + 4.0 * rise,
            foot_dz=INCUBATE_FOOT_DZ * (1.0 - 0.35 * rise),
            crest_delta=-4.0 + 5.0 * tuck,
            brow_deg=1.5 - 2.0 * tuck,
            blink=_blink_pulse(t, (0.55, 2.35), dur=0.22),
            jaw_deg=5.0 * nudge,
        )
        return p

    return clip(L, pose, steps=42, loop=False)


def make_nest_stand_up():
    """1.3 s graceful stand-up from nest_incubate(0) -> idle(0): slight wing balance lift, legs straighten smoothly, blink."""
    L = 1.3

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        f_up = _smoothstep(0.0, 0.78, u)
        k = 1.0 - f_up
        bal = bell(u, 0.10, 0.42, 0.80)
        shake = math.sin(t * 24.0) * bell(u, 0.68, 0.82, 0.96)

        _incubate_base_pose(
            p,
            hip_y=INCUBATE_HIP_Y * k,
            body_pitch=INCUBATE_BODY_PITCH * k - 3.0 * bal,
            body_yaw=shake * 2.5,
            body_roll=shake * 3.5,
            head_yaw=0.0,
            head_pitch=-4.0 * bal,
            head_roll=0.0,
            wing_fluff=k + 0.22 * bal,
            tail_lift=-18.0 * k + 10.0 * bal,
            foot_dz=INCUBATE_FOOT_DZ * k,
            crest_delta=_lerp(-4.0, 0.0, f_up) + 8.0 * bal,
            brow_deg=_lerp(1.5, 2.0, f_up),
            blink=_blink_pulse(t, (1.02,)),
        )
        return p

    return clip(L, pose, steps=26, loop=False)


def _set_carry_talons(pose, swing_x=0.0, spread_z=2.5):
    """Lowers & braces both legs cleanly below the belly with tightly clenched talons carrying a scrub hare / food!
    Ankles hang ~11-13 px below belly and well forward of tail so carried prey never clips tail or wings."""
    for s, side in ((1, 'left'), (-1, 'right')):
        _set(pose, f'leg_upper_{side}', rot=[24.0 + swing_x, 0.0, s * spread_z])
        _set(pose, f'leg_lower_{side}', rot=[10.0 - swing_x * 0.35, 0.0, 0.0])
        _set(pose, f'leg_foot_{side}',  rot=[14.0, 0.0, 0.0])
        for idx in (1, 2, 3):
            _set(pose, f'leg_toe{idx}_{side}', rot=[56.0, 0.0, 0.0])
            _set(pose, f'leg_talon{idx}_{side}', rot=[22.0, 0.0, 0.0])
        _set(pose, f'leg_hallux_{side}', rot=[-50.0, 0.0, 0.0])
        _set(pose, f'leg_hallux_talon_{side}', rot=[-18.0, 0.0, 0.0])


def make_fly_carry_flap():
    """1.10 s heavy laboring flight carrying food in lowered clenched talons (wing_wave verified!):
    deeper power downstrokes, slight nose-up load pitch, legs hanging cleanly beneath belly with subtle weight sway!"""
    L = 1.10

    def pose(t):
        p = {}
        ph = (t / L) % 1.0
        wc = wing_cycle(ph, flap_amp=40.0, up_fold=32.0, wrist_lead=0.14, feather_twist=20.0,
                        asymmetry=0.46, body_heave=2.8, tip_flex=17.0)
        _set_flight_base(
            p, body_pitch_extra=-5.5 + wc['body_pitch'] * 0.72, body_y=wc['body_y'] * 1.05,
            head_pitch=3.5, leg_tuck=0.30, toe_clench=1.15,
            tail_pitch=-wc['body_pitch'] * 0.50 + 3.0,
            tail_spread=0.46 + wc['power'] * 0.24,
        )
        # Override legs with loaded downward-hanging gripping talons + subtle physical pendulum sway!
        _set_carry_talons(p, swing_x=wc['body_y'] * 1.4, spread_z=2.0)
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-6.0)
        _set_eyes(p, brow_deg=8.0, pupil_z=0.25)

        for s, side in ((1, 'left'), (-1, 'right')):
            _apply_spread_wing(
                p, s, side,
                sh_roll=wc['shoulder_roll'] - 2.0,
                sh_yaw=wc['shoulder_yaw'] + 3.0,
                sh_pitch=wc['shoulder_pitch'] + 3.0,
                el_roll=wc['elbow_roll'],
                el_yaw=-wc['elbow_fold'] * 0.85,
                ha_roll=wc['wrist_flex'],
                ha_yaw=wc['elbow_fold'] * 0.28,
                ha_pitch=wc['wrist_twist'],
                tip_roll=wc['wrist_flex'] * 0.58 + wc['power'] * 9.0,
                tip_yaw=wc['primary_splay'] * 6.5,
                alula_pitch=wc['power'] * 12.0 + 3.0,
                alula_roll=wc['power'] * 6.0,
            )
        return p

    return clip(L, pose, steps=34, loop=True)


def make_glide_carry():
    """2.8 s homeward glide carrying prey beneath belly in lowered clenched talons: broad lifting wing camber,
    wide rudder tail, gentle pendulum sway on held food, watchful scan toward eyrie!"""
    L = 2.8

    def pose(t):
        p = {}
        u = (t / L) % 1.0
        th = 2.0 * math.pi * u
        g1 = math.sin(th) * 0.65 + math.sin(th * 2.0) * 0.35
        g2 = math.sin(th) * 0.65 - math.sin(th * 2.0) * 0.35
        sway = math.sin(th) * 3.5
        head_y = math.sin(th) * 10.0
        _set_flight_base(
            p, body_pitch_extra=-2.5 + math.sin(th) * 1.4,
            body_roll=(g1 - g2) * 2.6,
            body_y=1.0 + math.sin(th) * 0.85,
            head_yaw=head_y, head_pitch=4.5,
            leg_tuck=0.30, toe_clench=1.15,
            tail_pitch=1.5 + math.sin(th) * 1.8,
            tail_yaw=g1 * 5.0,
            tail_roll=-g1 * 6.0,
            tail_spread=0.58 + 0.10 * math.sin(th),
        )
        _set_carry_talons(p, swing_x=sway, spread_z=2.0)
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-5.0)
        _set_eyes(p, brow_deg=7.0, pupil_z=head_y / 24.0, blink=_blink_pulse(t, (1.65,)))
        for s, side in ((1, 'left'), (-1, 'right')):
            g = g1 if s > 0 else g2
            _apply_spread_wing(
                p, s, side,
                sh_roll=SOAR_BASE_WING['sh_roll'] + g * 3.5,
                sh_yaw=SOAR_BASE_WING['sh_yaw'] + 2.0,
                sh_pitch=SOAR_BASE_WING['sh_pitch'] + 2.0 + g * 1.2,
                el_roll=SOAR_BASE_WING['el_roll'] + g * 2.0,
                el_yaw=SOAR_BASE_WING['el_yaw'],
                ha_roll=SOAR_BASE_WING['ha_roll'] + g * 2.8,
                ha_yaw=0.0,
                ha_pitch=SOAR_BASE_WING['ha_pitch'] + 1.0,
                tip_roll=SOAR_BASE_WING['tip_roll'] + g * 4.2,
                tip_yaw=SOAR_BASE_WING['tip_yaw'] + 1.5,
                alula_pitch=SOAR_BASE_WING['alula_pitch'] + 2.0,
                alula_roll=SOAR_BASE_WING['alula_roll'] + 1.0,
            )
        return p

    return clip(L, pose, steps=36, loop=True)


def make_land_carry():
    """1.3 s heavy eyrie landing with food in talons: braking flare swinging prey forward onto nest -> drop_tick=15 (0.75s)
    releases prey onto eyrie floor while wings fold cleanly (TUCK -> cape swap, BUGS 513) -> settles to idle(0)!"""
    L = 1.3

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        if u < 0.58:
            f = ease(u / 0.58)
            flare = math.sin(math.pi * min(1.0, u / 0.54))
            body_ex = _lerp(-4.0, -PERCH_BODY_PITCH + 6.0, f)
            _set_flight_base(
                p, body_pitch_extra=body_ex, body_y=_lerp(2.4, 0.0, f),
                head_pitch=8.0 * flare, leg_tuck=0.30, toe_clench=1.15,
                tail_pitch=24.0 * flare, tail_spread=0.88 * flare + 0.15,
            )
            # Swing loaded legs smoothly forward from downward carry (+24 deg) to landing touchdown (-18 deg), keeping prey clenched!
            swing = _lerp(24.0, -18.0, f)
            clench = _lerp(1.15, 0.85, _smoothstep(0.42, 0.58, u))
            for s, side in ((1, 'left'), (-1, 'right')):
                _set(p, f'leg_upper_{side}', rot=[swing, 0.0, s * 2.0])
                _set(p, f'leg_lower_{side}', rot=[_lerp(10.0, 2.0, f), 0.0, 0.0])
                _set(p, f'leg_foot_{side}',  rot=[_lerp(14.0, 6.0, f), 0.0, 0.0])
                for idx in (1, 2, 3):
                    _set(p, f'leg_toe{idx}_{side}', rot=[48.0 * clench, 0.0, 0.0])
                    _set(p, f'leg_talon{idx}_{side}', rot=[18.0 * clench, 0.0, 0.0])
                _set(p, f'leg_hallux_{side}', rot=[-44.0 * clench, 0.0, 0.0])
                _set(p, f'leg_hallux_talon_{side}', rot=[-16.0 * clench, 0.0, 0.0])
            _land_wings(p, u, flare)
            _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
            _set_crest(p, raise_delta=12.0 * flare)
            _set_eyes(p, brow_deg=8.0 * flare)
            return p

        # Phase 2 (u >= 0.58): Cushioned touchdown releasing prey onto eyrie floor (drop_tick = 15 @ 0.75s) -> idle(0)!
        f2 = (u - 0.58) / 0.42
        absorb = math.sin(math.pi * min(1.0, f2 * 1.35)) * (1.0 - f2)
        rel = 1.0 - _smoothstep(0.58, 0.74, u)
        hip_y = -2.6 * absorb
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_y)
        _set(p, 'root', pos=[0.0, hip_y, 0.0])
        _set(p, 'body', rot=[8.0 * absorb, 0.0, 0.0])
        _set(p, 'neck_1', rot=[-2.5 * absorb, 0.0, 0.0])
        _set(p, 'neck_2', rot=[-2.5 * absorb, 0.0, 0.0])
        _set(p, 'head',   rot=[4.0 * absorb, 0.0, 0.0])  # glances down at delivered food!
        _set(p, 'jaw', rot=[0.0, 0.0, 0.0])
        _set_crest(p, raise_delta=10.0 * absorb)
        _set_eyes(p, brow_deg=2.0, blink=_blink_pulse(t, (1.08,)))
        _set_tail(p, pitch=-8.0 * absorb, spread=0.35 * (1.0 - ease(f2)))
        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
            for idx in (1, 2, 3):
                _set(p, f'leg_toe{idx}_{side}', rot=[14.0 * rel, 0.0, 0.0])
                _set(p, f'leg_talon{idx}_{side}', rot=[6.0 * rel, 0.0, 0.0])
            _set(p, f'leg_hallux_{side}', rot=[-12.0 * rel, 0.0, 0.0])
            _set(p, f'leg_hallux_talon_{side}', rot=[-5.0 * rel, 0.0, 0.0])
        _land_wings(p, u, 0.0, absorb)
        return p

    return clip(L, pose, steps=38, loop=False)


def make_nest_feed_chick():
    """3.0 s parent feeding chick in the eyrie (starts & ends flush at idle(0)!):
    - 0.00..0.95s: bends down over prey pinned at feet, clamps (tear_tick=11 @ 0.55s) & rips a bite upward.
    - 0.95..2.35s: tenderly leans forward to the begging chick (~11-14 px up), TILTS HEAD SIDEWAYS (+26 deg roll!)
      so the chick plucks the morsel safely from the side of the hooked beak, opens jaw (transfer_tick=36 @ 1.80s),
      watches chick gulp softly!
    - 2.35..3.00s: rises smoothly back to idle(0)."""
    L = 3.0

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = _clamp(t / L, 0.0, 1.0)

        # Phase envelopes (all smooth C1 transitions, exact 0 at u=0 and u=1!)
        tear_dip = bell(u, 0.02, 0.18, 0.34)
        tear_pull = bell(u, 0.20, 0.29, 0.38)
        offer = bell(u, 0.34, 0.60, 0.88)
        # Head tilts gently sideways while offering morsel to chick's upturned pink mouth!
        head_tilt = bell(u, 0.38, 0.58, 0.80)
        # Gentle forward-downward offering dip right at transfer_tick=36 (u=0.60, t=1.80s)
        give = bell(u, 0.50, 0.60, 0.72)

        body_lean = 40.0 * tear_dip - 1.5 * tear_pull + 30.0 * offer + 6.0 * give
        neck_pitch = 46.0 * tear_dip - 8.0 * tear_pull + 32.0 * offer + 8.0 * give
        head_yaw = 4.0 * tear_pull + 8.0 * offer
        head_roll = -5.0 * tear_pull + 28.0 * head_tilt

        # Jaw: opens to grab meat (u~0.14), holds morsel clamped (5 deg, u=0.20..0.55), opens gently to pass to chick (u~0.60)!
        jaw_grab = 16.0 * bell(u, 0.06, 0.14, 0.21)
        jaw_hold = 5.0 * _smoothstep(0.18, 0.24, u) * (1.0 - _smoothstep(0.62, 0.72, u))
        jaw_give = 16.0 * give
        jaw_deg = jaw_grab + jaw_hold + jaw_give

        hip_drop = -3.8 * tear_dip - 2.6 * offer - 0.5 * give
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_drop)
        _set(p, 'root', pos=[0.0, hip_drop, 0.0])
        _set(p, 'body', rot=[body_lean, head_yaw * 0.25, head_roll * 0.08])
        _set(p, 'neck_1', rot=[neck_pitch * 0.28, head_yaw * 0.25, head_roll * 0.14])
        _set(p, 'neck_2', rot=[neck_pitch * 0.34, head_yaw * 0.30, head_roll * 0.28])
        _set(p, 'head',   rot=[neck_pitch * 0.38, head_yaw * 0.45, head_roll * 0.58])
        _set(p, 'jaw',    rot=[jaw_deg, 0.0, 0.0])
        _set(p, 'tongue', rot=[-4.0 * give, 0.0, 0.0])
        _set_crest(p, raise_delta=6.0 * tear_pull - 4.0 * offer)
        _set_eyes(p, brow_deg=6.0 * tear_dip - 4.0 * offer, pupil_z=0.35 * offer,
                  blink=_blink_pulse(t, (2.20, 2.72)))
        _set_tail(p, pitch=-max(0.0, body_lean) * 0.42, yaw=-head_yaw * 0.2, spread=0.14 * tear_pull + 0.06 * offer)

        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
            _set(p, f'wing_fold_{side}', rot=[-3.0 * tear_pull, 0.0, -s * (4.0 * tear_pull + 2.5 * offer)])
        return p

    return clip(L, pose, steps=60, loop=False)


def make_stick_gather():
    """2.2 s gathering an acacia stick from the savanna floor (starts & ends flush at idle(0)!):
    curious head-tilt -> crouches & reaches beak right down to ground stick (~5 px!) -> clamps (grab_tick=20 @ 1.00s) ->
    brisk weight-test lift & dust-shake -> rises upright holding stick cleanly in beak!"""
    L = 2.2

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = _clamp(t / L, 0.0, 1.0)

        inspect = bell(u, 0.02, 0.14, 0.26)
        reach = bell(u, 0.16, 0.45, 0.72)
        lift = bell(u, 0.56, 0.72, 0.92)
        tug = math.sin((u - 0.54) * 2.0 * 2.0 * math.pi / 0.28) * bell(u, 0.54, 0.66, 0.80)

        body_lean = 5.0 * inspect + 44.0 * reach - 1.0 * lift
        neck_pitch = 12.0 * inspect + 52.0 * reach - 8.0 * lift
        head_yaw = 14.0 * inspect + 10.0 * tug
        head_roll = -12.0 * inspect + 8.0 * tug

        jaw_open = 22.0 * bell(u, 0.24, 0.39, 0.48)
        jaw_grip = 7.0 * _smoothstep(0.44, 0.49, u) * (1.0 - _smoothstep(0.88, 0.99, u))

        hip_drop = -5.2 * reach - 0.5 * inspect
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_drop)
        _set(p, 'root', pos=[0.0, hip_drop, 0.0])
        _set(p, 'body', rot=[body_lean, head_yaw * 0.15, tug * 3.0])
        _set(p, 'neck_1', rot=[neck_pitch * 0.28, head_yaw * 0.28, head_roll * 0.16])
        _set(p, 'neck_2', rot=[neck_pitch * 0.34, head_yaw * 0.32, head_roll * 0.28])
        _set(p, 'head',   rot=[neck_pitch * 0.38, head_yaw * 0.40, head_roll * 0.56])
        _set(p, 'jaw',    rot=[jaw_open + jaw_grip, 0.0, 0.0])
        _set_crest(p, raise_delta=10.0 * inspect + 8.0 * lift)
        _set_eyes(p, brow_deg=5.0 * inspect + 6.0 * reach, pupil_z=0.35 * inspect,
                  blink=_blink_pulse(t, (1.88,)))
        _set_tail(p, pitch=-max(0.0, body_lean) * 0.45 - 2.0 * lift, yaw=-tug * 6.0, spread=0.18 * lift)

        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
            _set(p, f'wing_fold_{side}', rot=[-4.0 * lift, 0.0, -s * (5.0 * reach + 7.0 * lift)])
        return p

    return clip(L, pose, steps=44, loop=False)


def make_fly_carry_stick():
    """1.05 s steady homeward flight carrying a nesting acacia stick clamped across the beak (wing_wave verified!):
    streamlined tucked legs (instantly distinct silhouette from talon prey-carry!), braced steady head & clamped jaw."""
    L = 1.05

    def pose(t):
        p = {}
        ph = (t / L) % 1.0
        wc = wing_cycle(ph, flap_amp=37.0, up_fold=30.0, wrist_lead=0.14, feather_twist=18.5,
                        asymmetry=0.44, body_heave=2.4, tip_flex=16.0)
        _set_flight_base(
            p, body_pitch_extra=-2.0 + wc['body_pitch'] * 0.62, body_y=wc['body_y'],
            head_pitch=-2.0, leg_tuck=1.0, toe_clench=1.0,
            tail_pitch=-wc['body_pitch'] * 0.55 - 1.5,
            tail_spread=0.38 + wc['power'] * 0.20,
        )
        # Jaw clamped firmly around the acacia branch held horizontally across the beak!
        _set(p, 'jaw', rot=[8.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-8.0)
        _set_eyes(p, brow_deg=7.0, pupil_z=0.35)

        for s, side in ((1, 'left'), (-1, 'right')):
            _apply_spread_wing(
                p, s, side,
                sh_roll=wc['shoulder_roll'],
                sh_yaw=wc['shoulder_yaw'],
                sh_pitch=wc['shoulder_pitch'],
                el_roll=wc['elbow_roll'],
                el_yaw=-wc['elbow_fold'] * 0.85,
                ha_roll=wc['wrist_flex'],
                ha_yaw=wc['elbow_fold'] * 0.30,
                ha_pitch=wc['wrist_twist'],
                tip_roll=wc['wrist_flex'] * 0.55 + wc['power'] * 8.0,
                tip_yaw=wc['primary_splay'] * 6.0,
                alula_pitch=wc['power'] * 9.0,
                alula_roll=wc['power'] * 5.0,
            )
        return p

    return clip(L, pose, steps=34, loop=True)


def make_nest_place_stick():
    """2.8 s stick-by-stick nest weaving at the eyrie rim (starts & ends flush at idle(0)!):
    - 0.00..0.60s: bows deeply down over nest wall holding stick in beak (~8 px off rim).
    - 0.60..1.85s: stays LOW performing 2 rhythmic push-twist-wedge tucking motions jamming the stick tightly!
    - 1.85..2.30s: opens jaw at place_tick=38 (1.90s) WHILE STILL BOWED LOW ON THE RIM -> STICK LOCKS INTO EYRIE (build+1!),
      followed by a quick firm tap-nudge checking it's seated tight (t=2.12s).
    - 2.30..2.80s: rises proudly back to idle(0) with satisfied crest lift & blink!"""
    L = 2.8

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = _clamp(t / L, 0.0, 1.0)

        # Plateau bow envelope: bows down by u=0.22, STAYS LOW through shoves + release (u=0.68) + tap (u=0.77), rises 0.78..0.98!
        lean_env = _smoothstep(0.02, 0.22, u) * (1.0 - _smoothstep(0.78, 0.97, u))
        shove1 = bell(u, 0.22, 0.33, 0.44)
        shove2 = bell(u, 0.44, 0.54, 0.64)
        shove = shove1 + shove2
        tap = bell(u, 0.71, 0.76, 0.82)
        proud = bell(u, 0.82, 0.91, 0.99)

        body_lean = 36.0 * lean_env + 4.5 * shove + 3.0 * tap - 1.5 * proud
        neck_pitch = 42.0 * lean_env + 8.0 * shove + 8.0 * tap - 5.0 * proud
        head_yaw = -16.0 * shove1 + 14.0 * shove2
        head_roll = -14.0 * shove1 + 14.0 * shove2

        # Clamped around stick (8 deg) until place_tick=38 (u=0.679, t=1.90s), then opens cleanly (18 deg) to release!
        jaw_hold = 8.0 * _smoothstep(0.0, 0.08, u) * (1.0 - _smoothstep(0.65, 0.70, u))
        jaw_release = 18.0 * bell(u, 0.62, 0.68, 0.75)

        hip_drop = -3.8 * lean_env - 0.6 * shove
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_drop)
        _set(p, 'root', pos=[0.0, hip_drop, 0.0])
        _set(p, 'body', rot=[body_lean, head_yaw * 0.18, head_roll * 0.12])
        _set(p, 'neck_1', rot=[neck_pitch * 0.28, head_yaw * 0.26, head_roll * 0.16])
        _set(p, 'neck_2', rot=[neck_pitch * 0.34, head_yaw * 0.32, head_roll * 0.28])
        _set(p, 'head',   rot=[neck_pitch * 0.38, head_yaw * 0.42, head_roll * 0.56])
        _set(p, 'jaw',    rot=[jaw_hold + jaw_release, 0.0, 0.0])
        _set_crest(p, raise_delta=6.0 * shove + 10.0 * proud)
        _set_eyes(p, brow_deg=6.0 * lean_env - 2.0 * proud, pupil_z=head_yaw / 30.0,
                  blink=_blink_pulse(t, (2.45,)))
        _set_tail(p, pitch=-max(0.0, body_lean) * 0.44 - 2.0 * proud, yaw=-head_yaw * 0.22, spread=0.16 * shove + 0.08 * proud)

        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
            _set(p, f'wing_fold_{side}', rot=[-4.0 * shove, s * (2.5 * shove), -s * (4.0 * lean_env + 7.5 * shove)])
        return p

    return clip(L, pose, steps=56, loop=False)


def make_grass_gather():
    """2.4 s plucking golden dead savanna grass for eyrie lining (starts & ends flush at idle(0)!):
    bows deep into dry grass clump -> clamps (bite_tick=14 @ 0.70s) -> TWO snappy upward-sideways yanks pulling
    blades free from the roots (pluck_tick=26 @ 1.30s) -> brisk dust-shake & rises upright holding golden tuft in beak!"""
    L = 2.4

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = _clamp(t / L, 0.0, 1.0)

        bow = _smoothstep(0.03, 0.24, u) * (1.0 - _smoothstep(0.60, 0.86, u))
        yank1 = bell(u, 0.30, 0.38, 0.48)
        yank2 = bell(u, 0.46, 0.54, 0.65)
        yank = yank1 + yank2
        shake = math.sin((u - 0.66) * 2.0 * 2.0 * math.pi / 0.22) * bell(u, 0.66, 0.77, 0.88)

        body_lean = 44.0 * bow - 7.0 * yank
        neck_pitch = 52.0 * bow - 15.0 * yank1 - 22.0 * yank2
        head_yaw = 16.0 * yank1 - 16.0 * yank2 + 10.0 * shake
        head_roll = -14.0 * yank1 + 14.0 * yank2 + 7.0 * shake

        jaw_open = 20.0 * bell(u, 0.14, 0.25, 0.32)
        jaw_hold = 6.0 * _smoothstep(0.28, 0.33, u) * (1.0 - _smoothstep(0.90, 0.99, u))

        hip_drop = -5.2 * bow + 1.0 * yank
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_drop)
        _set(p, 'root', pos=[0.0, hip_drop, 0.0])
        _set(p, 'body', rot=[body_lean, head_yaw * 0.16, head_roll * 0.12])
        _set(p, 'neck_1', rot=[neck_pitch * 0.28, head_yaw * 0.26, head_roll * 0.16])
        _set(p, 'neck_2', rot=[neck_pitch * 0.34, head_yaw * 0.32, head_roll * 0.28])
        _set(p, 'head',   rot=[neck_pitch * 0.38, head_yaw * 0.42, head_roll * 0.56])
        _set(p, 'jaw',    rot=[jaw_open + jaw_hold, 0.0, 0.0])
        _set_crest(p, raise_delta=12.0 * yank + 5.0 * abs(shake))
        _set_eyes(p, brow_deg=7.0 * bow + 5.0 * yank, pupil_z=head_yaw / 28.0,
                  blink=_blink_pulse(t, (2.05,)))
        _set_tail(p, pitch=-max(0.0, body_lean) * 0.45 - 2.0 * yank, yaw=-head_yaw * 0.22, spread=0.22 * yank)

        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
            _set(p, f'wing_fold_{side}', rot=[-4.0 * yank, s * (3.0 * yank), -s * (4.5 * bow + 8.5 * yank)])
        return p

    return clip(L, pose, steps=48, loop=False)


def make_fly_carry_grass():
    """1.05 s brisk buoyant flight carrying a light golden tuft of dead savanna grass clamped in the beak (wing_wave verified!):
    streamlined tucked legs, gentle downward streamlined head carriage as grass streams back in the breeze."""
    L = 1.05

    def pose(t):
        p = {}
        ph = (t / L) % 1.0
        wc = wing_cycle(ph, flap_amp=35.0, up_fold=30.0, wrist_lead=0.14, feather_twist=18.0,
                        asymmetry=0.44, body_heave=2.3, tip_flex=16.0)
        _set_flight_base(
            p, body_pitch_extra=-1.5 + wc['body_pitch'] * 0.60, body_y=wc['body_y'],
            head_pitch=-3.5, leg_tuck=1.0, toe_clench=1.0,
            tail_pitch=-wc['body_pitch'] * 0.55 - 1.5,
            tail_spread=0.36 + wc['power'] * 0.18,
        )
        _set(p, 'jaw', rot=[6.0, 0.0, 0.0])
        _set_crest(p, raise_delta=-9.0)
        _set_eyes(p, brow_deg=6.0, pupil_z=0.30)

        for s, side in ((1, 'left'), (-1, 'right')):
            _apply_spread_wing(
                p, s, side,
                sh_roll=wc['shoulder_roll'],
                sh_yaw=wc['shoulder_yaw'],
                sh_pitch=wc['shoulder_pitch'],
                el_roll=wc['elbow_roll'],
                el_yaw=-wc['elbow_fold'] * 0.85,
                ha_roll=wc['wrist_flex'],
                ha_yaw=wc['elbow_fold'] * 0.30,
                ha_pitch=wc['wrist_twist'],
                tip_roll=wc['wrist_flex'] * 0.55 + wc['power'] * 8.0,
                tip_yaw=wc['primary_splay'] * 6.0,
                alula_pitch=wc['power'] * 8.0,
                alula_roll=wc['power'] * 5.0,
            )
        return p

    return clip(L, pose, steps=34, loop=True)


def make_nest_place_grass():
    """2.8 s cozy cup-lining with dead savanna grass (starts & ends flush at idle(0)!):
    - 0.00..0.95s: bows gently into the eyrie center bowl holding the golden grass tuft in beak.
    - 0.95..1.35s: opens beak cleanly at place_tick=24 (1.20s) -> GOLDEN STRAW CUSHION/BOLSTER LOCKS INTO NEST!
    - 1.35..2.25s: two gentle left/right beak-tucking dabs patting the dry grass snug + tiny cozy body wiggle!
    - 2.25..2.80s: rises smoothly back to idle(0) with soft blink."""
    L = 2.8

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = _clamp(t / L, 0.0, 1.0)

        lean_env = _smoothstep(0.03, 0.24, u) * (1.0 - _smoothstep(0.78, 0.97, u))
        drop = bell(u, 0.34, 0.43, 0.52)
        pat1 = bell(u, 0.50, 0.58, 0.66)
        pat2 = bell(u, 0.64, 0.72, 0.80)
        pat = pat1 + pat2
        wiggle = math.sin((u - 0.54) * 2.0 * 2.0 * math.pi / 0.28) * bell(u, 0.54, 0.68, 0.82)

        body_lean = 37.0 * lean_env + 3.0 * drop + 3.5 * pat
        neck_pitch = 44.0 * lean_env + 6.0 * drop + 10.0 * pat
        head_yaw = -15.0 * pat1 + 15.0 * pat2
        head_roll = -10.0 * pat1 + 10.0 * pat2

        jaw_hold = 6.0 * _smoothstep(0.0, 0.08, u) * (1.0 - _smoothstep(0.40, 0.45, u))
        jaw_drop = 16.0 * drop

        hip_drop = -4.0 * lean_env - 0.4 * pat
        d_hip, d_knee, d_foot = _solve_bird_leg(0.0, 0.0, hip_y_shift=hip_drop)
        _set(p, 'root', pos=[0.0, hip_drop, 0.0])
        _set(p, 'body', rot=[body_lean, head_yaw * 0.16, wiggle * 5.0])
        _set(p, 'neck_1', rot=[neck_pitch * 0.28, head_yaw * 0.26, head_roll * 0.16 - wiggle * 2.0])
        _set(p, 'neck_2', rot=[neck_pitch * 0.34, head_yaw * 0.32, head_roll * 0.28 - wiggle * 2.0])
        _set(p, 'head',   rot=[neck_pitch * 0.38, head_yaw * 0.42, head_roll * 0.56])
        _set(p, 'jaw',    rot=[jaw_hold + jaw_drop, 0.0, 0.0])
        _set_crest(p, raise_delta=-3.0 * lean_env + 5.0 * pat)
        _set_eyes(p, brow_deg=2.0 - 3.0 * lean_env, pupil_z=head_yaw / 30.0,
                  blink=_blink_pulse(t, (1.40, 2.48)))
        _set_tail(p, pitch=-max(0.0, body_lean) * 0.44, yaw=-head_yaw * 0.18, spread=0.10 * lean_env + 0.08 * pat)

        for s, side in ((1, 'left'), (-1, 'right')):
            _set(p, f'leg_upper_{side}', rot=[d_hip, 0.0, 0.0])
            _set(p, f'leg_lower_{side}', rot=[d_knee, 0.0, 0.0])
            _set(p, f'leg_foot_{side}',  rot=[d_foot, 0.0, 0.0])
            _set(p, f'wing_fold_{side}', rot=[2.0 * lean_env, s * (2.0 * lean_env), -s * (5.5 * lean_env + abs(wiggle) * 3.0)])
        return p

    return clip(L, pose, steps=56, loop=False)


# ======================================================================================================================
# BODY PLAN (Flier Family + Motion Studio Phase 2 Gaits)
# ======================================================================================================================
def build_body_plan(bones):
    """Builds the authoritative body_plans/martial_eagle.json matching body_plan.py + Motion Studio Phase 2."""
    bone_map = {b['name']: b['name'] for b in bones}
    return {
        '_note': 'Martial Eagle (Polemaetus bellicosus) — flier family + Motion Studio Phase 2 gaits, exported by tools/martial_eagle_anims.py',
        'model': 'martial_eagle',
        'family': 'flier',
        'root': 'root',
        'forebody': 'body',
        'chain': ['head', 'neck_2', 'neck_1', 'body', 'tail_base', 'tail_c'],
        'legs': {
            'l1': ['leg_upper_left', 'leg_lower_left', 'leg_tarsus_left', 'leg_foot_left'],
            'r1': ['leg_upper_right', 'leg_lower_right', 'leg_tarsus_right', 'leg_foot_right'],
        },
        'wings': {
            'l': ['wing_upper_left', 'wing_fore_left', 'wing_hand_left', 'wing_tips_left'],
            'r': ['wing_upper_right', 'wing_fore_right', 'wing_hand_right', 'wing_tips_right'],
        },
        'head': {
            'bone': 'head',
            'jaws': ['jaw'],
            'eyes': ['eye_left', 'eye_right'],
            'pupils': ['pupil_left', 'pupil_right'],
            'lids': ['ulid_left', 'lid_left', 'ulid_right', 'lid_right'],
            'brows': ['brow_left', 'brow_right'],
            'crest': ['crest_c', 'crest_left', 'crest_right'],
        },
        'head_player': [
            'head', 'jaw', 'tongue', 'crest_c', 'crest_left', 'crest_right',
            'brow_left', 'brow_right', 'eye_left', 'eye_right',
            'pupil_left', 'pupil_right', 'ulid_left', 'ulid_right', 'lid_left', 'lid_right',
        ],
        # Motion Studio Phase 2 single source of truth for ground locomotion gaits
        # (clip_check.py martial_eagle --gait-changes --write populates exact `change` moments!)
        'gaits': {
            'order': ['walk', 'hop'],
            'walk': {'from': 0.0, 'min': 0.5, 'max': 1.6},
            'hop':  {'from': 21.0, 'min': 0.6, 'max': 1.8},
        },
        'bones': bone_map,
        'checks': {
            'px': round(me.MODEL_SCALE / 16.0, 6),  # 0.03125 blocks/px (MODEL_SCALE = 0.50)
            'blend': 8,  # Smooth 0.40s large-raptor SteadyController blend for graceful 3.32b wing transitions!
            'air': [
                'takeoff', 'fly_flap', 'fly_climb', 'soar_glide', 'glide_fast',
                'bank_left', 'bank_right',
                'glide_flap_burst', 'glide_gust', 'glide_scan', 'glide_call',
                'stoop_dive', 'stoop_strike', 'land_flare',
                'duet_snatch',  # (in the air, then stood on the hare: judged with it, clip_check --duet)
                'mantle_takeoff',
                'fly_carry_flap', 'glide_carry', 'land_carry', 'fly_carry_stick', 'fly_carry_grass',
            ],
            'perch': ['perch_*'],
            'perch_bar': {'y': 0.0, 'r': 1.8, 'z': -1.6},
            'wing_wave': ['fly_flap', 'fly_climb', 'fly_carry_flap', 'fly_carry_stick', 'fly_carry_grass'],
            'wing_tuck_ok': [
                'perch_*', 'idle', 'walk', 'hop', 'eat_tear', 'death', 'takeoff', 'land_flare', 'land_carry',
                'nest_sit_down', 'nest_incubate', 'nest_egg_turn', 'nest_stand_up',
                'nest_feed_chick', 'stick_gather', 'nest_place_stick',
                'grass_gather', 'nest_place_grass',
            ],
            'tuck_ok': [
                'fly_flap', 'fly_climb', 'soar_glide', 'glide_fast',
                'bank_left', 'bank_right',
                'glide_flap_burst', 'glide_gust', 'glide_scan', 'glide_call',
                'stoop_dive', 'stoop_strike', 'takeoff', 'land_flare', 'death', 'duet_snatch', 'mantle_takeoff',
                'fly_carry_flap', 'glide_carry', 'land_carry', 'fly_carry_stick', 'fly_carry_grass',
            ],
            'feet_free': ['hop', 'death', 'duet_snatch', 'mantle', 'mantle_feed', 'mantle_takeoff'],  # (on the hare)
            'feet_up_ok': {'duet_snatch': '*', 'mantle': '*', 'mantle_feed': '*', 'mantle_takeoff': '*'},
            'feet_parts': ['foot', 'toe', 'talon', 'hallux'],
            'body_bones': ['body', 'neck_1', 'neck_2'],
            'hide_in': ['head', 'jaw'],
            'hidden_at_rest': ['tongue'],
            'jaw': {'bone': 'jaw', 'flag_below': -0.5},
            'walks': {
                'walk': round(WALK_SPEED_PX_S, 3),
                'hop':  round(HOP_SPEED_PX_S, 3),
            },
            'switches': [
                ['perch_idle', 'perch_alert'],
                ['perch_alert', 'perch_idle'],
                ['perch_idle', 'perch_call'],
                ['perch_call', 'perch_idle'],
                ['perch_idle', 'perch_preen'],
                ['perch_preen', 'perch_idle'],
                ['perch_idle', 'perch_rouse'],
                ['perch_rouse', 'perch_idle'],
                ['perch_idle', 'takeoff'],
                ['perch_alert', 'takeoff'],
                ['idle', 'takeoff'],
                ['takeoff', 'fly_flap'],
                ['fly_flap', 'soar_glide'],
                ['soar_glide', 'fly_flap'],
                ['soar_glide', 'bank_left'],
                ['bank_left', 'soar_glide'],
                ['soar_glide', 'bank_right'],
                ['bank_right', 'soar_glide'],
                ['soar_glide', 'stoop_dive'],
                ['stoop_dive', 'stoop_strike'],
                ['stoop_strike', 'fly_flap'],
                ['soar_glide', 'land_flare'],
                ['fly_flap', 'land_flare'],
                ['land_flare', 'perch_idle'],
                ['land_flare', 'idle'],
                ['idle', 'walk'],
                ['walk', 'idle'],
                ['idle', 'hop'],
                ['hop', 'idle'],
                ['idle', 'eat_tear'],
                ['eat_tear', 'idle'],
                ['idle', 'death'],
                # the game's own changes (2026-11-29, docs/plans/martial-eagle-game.md)
                # (a stoop starts only from a straight glide or a flap: the game picks the bank, bank -> stoop_dive
                # flagged; the mantle's spread wings go only into the clips made from it: mantle -> idle flagged)
                ['fly_flap', 'stoop_dive'],
                ['bank_left', 'land_flare'],
                ['bank_right', 'land_flare'],
                ['mantle', 'mantle_feed'],
                ['mantle_feed', 'mantle'],
                ['mantle_feed', 'mantle_feed'],
                ['mantle', 'mantle_takeoff'],
                ['mantle_feed', 'mantle_takeoff'],
                ['mantle_takeoff', 'fly_flap'],
                ['eat_tear', 'takeoff'],
                ['eat_tear', 'eat_tear'],
                ['perch_idle', 'death'],
                ['fly_flap', 'death'],
                ['soar_glide', 'death'],
                ['land_flare', 'perch_alert'],
                # alive flight suite switches (2026-11-29: climb, fast gull-wing cruise, and 5 mid-glide life one-shots)
                ['takeoff', 'fly_climb'],
                ['mantle_takeoff', 'fly_climb'],
                ['stoop_strike', 'fly_climb'],
                ['fly_climb', 'soar_glide'],
                ['soar_glide', 'fly_climb'],
                ['fly_climb', 'fly_flap'],
                ['fly_flap', 'fly_climb'],
                ['fly_climb', 'glide_fast'],
                ['fly_climb', 'bank_left'],
                ['fly_climb', 'bank_right'],
                ['fly_climb', 'stoop_dive'],
                ['fly_climb', 'land_flare'],
                ['fly_climb', 'death'],
                ['soar_glide', 'glide_fast'],
                ['glide_fast', 'soar_glide'],
                ['glide_fast', 'fly_flap'],
                ['fly_flap', 'glide_fast'],
                ['glide_fast', 'bank_left'],
                ['bank_left', 'glide_fast'],
                ['glide_fast', 'bank_right'],
                ['bank_right', 'glide_fast'],
                ['glide_fast', 'stoop_dive'],
                ['glide_fast', 'land_flare'],
                ['glide_fast', 'death'],
                ['soar_glide', 'glide_flap_burst'],
                ['glide_flap_burst', 'soar_glide'],
                ['glide_flap_burst', 'bank_left'],
                ['glide_flap_burst', 'bank_right'],
                ['glide_flap_burst', 'stoop_dive'],
                ['glide_flap_burst', 'land_flare'],
                ['soar_glide', 'glide_gust'],
                ['glide_gust', 'soar_glide'],
                ['glide_gust', 'bank_left'],
                ['glide_gust', 'bank_right'],
                ['glide_gust', 'stoop_dive'],
                ['glide_gust', 'land_flare'],
                ['soar_glide', 'glide_scan'],
                ['glide_scan', 'soar_glide'],
                ['glide_scan', 'bank_left'],
                ['glide_scan', 'bank_right'],
                ['glide_scan', 'stoop_dive'],
                ['glide_scan', 'land_flare'],
                ['soar_glide', 'glide_call'],
                ['glide_call', 'soar_glide'],
                ['glide_call', 'bank_left'],
                ['glide_call', 'bank_right'],
                ['glide_call', 'stoop_dive'],
                ['glide_call', 'land_flare'],
                # the game's own (Claude, 2026-11-29, EagleMind): a broken-off stoop climbs away; going home or a far
                # thermal cuts a glide one-shot into the fast glide
                ['stoop_dive', 'fly_climb'],
                ['glide_scan', 'glide_fast'],
                ['glide_flap_burst', 'glide_fast'],
                ['glide_gust', 'glide_fast'],
                ['glide_call', 'glide_fast'],
                # ... and soaring banked in its thermal it levels for a glide one-shot
                ['bank_left', 'glide_scan'],
                ['bank_left', 'glide_flap_burst'],
                ['bank_left', 'glide_gust'],
                ['bank_left', 'glide_call'],
                ['bank_right', 'glide_scan'],
                ['bank_right', 'glide_flap_burst'],
                ['bank_right', 'glide_gust'],
                ['bank_right', 'glide_call'],
                # on its perch, each clip played for its reason (Claude, 2026-11-29): a call owed, a preen due, the
                # rouse after a preen and before it leaves, a flee from any of them
                ['perch_alert', 'perch_call'],
                ['perch_alert', 'perch_preen'],
                ['perch_alert', 'perch_rouse'],
                ['perch_call', 'perch_preen'],
                ['perch_call', 'perch_rouse'],
                ['perch_call', 'takeoff'],
                ['perch_call', 'perch_alert'],
                ['perch_preen', 'perch_call'],
                ['perch_preen', 'perch_rouse'],
                ['perch_preen', 'takeoff'],
                ['perch_preen', 'perch_alert'],
                ['perch_rouse', 'perch_call'],
                ['perch_rouse', 'perch_preen'],
                ['perch_rouse', 'takeoff'],
                ['perch_rouse', 'perch_alert'],
                # parent nesting, egg brooding, prey-carry, chick feeding & stick-building switches (2026-11-30)
                ['idle', 'nest_sit_down'],
                ['perch_idle', 'nest_sit_down'],
                ['nest_sit_down', 'nest_incubate'],
                ['nest_incubate', 'nest_egg_turn'],
                ['nest_egg_turn', 'nest_incubate'],
                ['nest_incubate', 'nest_stand_up'],
                ['nest_stand_up', 'idle'],
                ['nest_stand_up', 'perch_idle'],
                ['nest_incubate', 'death'],
                ['mantle_takeoff', 'fly_carry_flap'],
                ['takeoff', 'fly_carry_flap'],
                ['fly_carry_flap', 'glide_carry'],
                ['glide_carry', 'fly_carry_flap'],
                ['fly_carry_flap', 'land_carry'],
                ['glide_carry', 'land_carry'],
                ['land_carry', 'idle'],
                ['idle', 'nest_feed_chick'],
                ['nest_feed_chick', 'idle'],
                ['nest_feed_chick', 'nest_feed_chick'],
                ['idle', 'stick_gather'],
                ['stick_gather', 'idle'],
                ['stick_gather', 'takeoff'],
                ['takeoff', 'fly_carry_stick'],
                ['fly_carry_stick', 'soar_glide'],
                ['soar_glide', 'fly_carry_stick'],
                ['fly_carry_stick', 'land_flare'],
                ['idle', 'nest_place_stick'],
                ['nest_place_stick', 'idle'],
                ['nest_place_stick', 'nest_place_stick'],
                ['nest_place_stick', 'takeoff'],
                # dead-grass lining gather, carry & cozy cup-patting switches (2026-11-30)
                ['idle', 'grass_gather'],
                ['grass_gather', 'idle'],
                ['grass_gather', 'takeoff'],
                ['takeoff', 'fly_carry_grass'],
                ['fly_carry_grass', 'soar_glide'],
                ['soar_glide', 'fly_carry_grass'],
                ['fly_carry_grass', 'land_flare'],
                ['idle', 'nest_place_grass'],
                ['nest_place_grass', 'idle'],
                ['nest_place_grass', 'nest_place_grass'],
                ['nest_place_grass', 'takeoff'],
                ['nest_place_grass', 'nest_sit_down'],
                # sitting on her egg as the game plays it (Claude, 2026-11-30 evening, EagleMind.sitOnEgg): up off it to
                # take off, down onto it after a perched one-shot, up off it mid-sit when it pips
                ['nest_stand_up', 'takeoff'],
                ['perch_alert', 'nest_sit_down'],
                ['perch_call', 'nest_sit_down'],
                ['perch_preen', 'nest_sit_down'],
                ['perch_rouse', 'nest_sit_down'],
                ['nest_sit_down', 'nest_stand_up'],
                ['nest_egg_turn', 'nest_stand_up'],
                # building as the game plays it (Claude, 2026-11-30 night, EagleMind.gather / placeLoad): down by its
                # load straight into the gather, and perched on the nest into and out of the place clips
                ['land_flare', 'stick_gather'],
                ['land_flare', 'grass_gather'],
                ['perch_idle', 'nest_place_stick'],
                ['perch_idle', 'nest_place_grass'],
                ['nest_place_stick', 'perch_idle'],
                ['nest_place_grass', 'perch_idle'],
            ],
        },
        'verify': {
            'compare': {
                'version': 'v9',
            },
        },
        'duets': _catch_duets(),
    }


def _catch_duets():
    import eagle_hare_duet as duet
    return duet.plan_duets()


def build_all_clips():
    """Builds all 38 intelligent Martial Eagle clips (flight, perch/ground, hare-hunt duet & parent nesting suite)."""
    return {
        'perch_idle':       make_perch_idle(),
        'perch_alert':      make_perch_alert(),
        'perch_call':       make_perch_call(),
        'perch_preen':      make_perch_preen(),
        'perch_rouse':      make_perch_rouse(),
        'idle':             make_idle(),
        'walk':             make_walk(),
        'hop':              make_hop(),
        'eat_tear':         make_eat_tear(),
        'takeoff':          make_takeoff(),
        'fly_flap':         make_fly_flap(),
        'fly_climb':        make_fly_climb(),
        'soar_glide':       make_soar_glide(),
        'glide_fast':       make_glide_fast(),
        'bank_left':        make_bank('left'),
        'bank_right':       make_bank('right'),
        'glide_flap_burst': make_glide_flap_burst(),
        'glide_gust':       make_glide_gust(),
        'glide_scan':       make_glide_scan(),
        'glide_call':       make_glide_call(),
        'stoop_dive':       make_stoop_dive(),
        'stoop_strike':     make_stoop_strike(),
        'land_flare':       make_land_flare(),
        'death':            make_death(),
        # Parent nesting, egg brooding, carrying food/sticks & chick feeding suite (2026-11-30)
        'nest_sit_down':    make_nest_sit_down(),
        'nest_incubate':    make_nest_incubate(),
        'nest_egg_turn':    make_nest_egg_turn(),
        'nest_stand_up':    make_nest_stand_up(),
        'fly_carry_flap':   make_fly_carry_flap(),
        'glide_carry':      make_glide_carry(),
        'land_carry':       make_land_carry(),
        'nest_feed_chick':  make_nest_feed_chick(),
        'stick_gather':     make_stick_gather(),
        'fly_carry_stick':  make_fly_carry_stick(),
        'nest_place_stick': make_nest_place_stick(),
        'grass_gather':     make_grass_gather(),
        'fly_carry_grass':  make_fly_carry_grass(),
        'nest_place_grass': make_nest_place_grass(),
        **_catch_clips(),
    }


def _catch_clips():
    """The swoop on the scrub hare (the eagle's part of the duet, made with the hare's in tools/eagle_hare_duet.py; its
    feet are solved onto the hare on the game's own eagle model file) and the mantle over the kill it ends in."""
    import eagle_hare_duet as duet
    return {'duet_snatch': duet.eagle_clip(), 'mantle': duet.eagle_mantle_clip(),
            # (the game's own, 2026-11-29: feeding on the kill and leaving it, both from the mantle's first frame)
            'mantle_feed': duet.eagle_feed_clip(), 'mantle_takeoff': duet.eagle_lift_off_clip()}


def register_plan_index(name='martial_eagle', mod='savanna'):
    idx_path = Path(body_plan.index_path(mod))
    data = json.loads(idx_path.read_text(encoding='utf-8'))
    if name not in data['plans']:
        data['plans'].append(name)
        idx_path.write_text(json.dumps(data, indent=1) + '\n', encoding='utf-8', newline='\n')
        print(f'registered {name} in {idx_path.relative_to(HERE.parent)}')


def export_all():
    """Exports painted game geo (faces=True), Adult + Stage 3 Pale Juvenile 512x512 PNGs, 39-clip animation JSON, and body plan."""
    bones, png_bytes, tw, th = me.make_look('painted', mode='game', head_style='C', beak_style='1')
    _, juv_png_bytes, jw, jh = me.make_look('juvenile', mode='game', head_style='C', beak_style='1')
    assert (jw, jh) == (tw, th), f'Juvenile texture size {(jw, jh)} != Adult {(tw, th)}'
    clips = build_all_clips()

    # Visible bounds: generous soaring wingspan (3.4 blocks wide, 2.0 tall) so frustum culling never pops wings!
    geo_data = geo('martial_eagle', bones, tw, th, (4.0, 2.4, [0.0, 0.9, 0.0]))
    anim_data = animations(clips)

    write_assets({
        'geo/entity/martial_eagle.geo.json': geo_data,
        'textures/entity/martial_eagle.png': png_bytes,
        'textures/entity/martial_eagle_juvenile.png': juv_png_bytes,
        'animations/entity/martial_eagle.animation.json': anim_data,
    }, mod='savanna', faces=True)

    plan = build_body_plan(bones)
    body_plan.write_plan('martial_eagle', plan)
    register_plan_index('martial_eagle', mod='savanna')
    register_plan_index('martial_eagle_hatchling', mod='savanna')
    register_plan_index('martial_eagle_brancher', mod='savanna')
    print(f'Exported martial_eagle: {len(bones)} bones, {sum(len(b.get("cubes", [])) for b in bones)}/400 boxes, '
          f'{tw}x{th} textures (adult + stage 3 juvenile), {len(clips)} clips')


if __name__ == '__main__':
    export_all()
