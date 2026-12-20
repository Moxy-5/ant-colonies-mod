"""African Savanna Vulture (antcolonies:vulture) — Full Flier Animation Suite & Body Plan (Stage 5).

Exports all animation & body-plan assets for antcolonies:vulture (savanna / Bleached Deadwood Flats, 'flier' family):
  - savanna/src/main/resources/assets/antcolonies/animations/entity/vulture.animation.json         (17 clips)
  - savanna/src/main/resources/assets/antcolonies/animations/entity/vulture_carcass.animation.json (carcass hold)
  - savanna/src/main/resources/assets/antcolonies/body_plans/vulture.json                          (flier + gaits)
  - savanna/src/main/resources/assets/antcolonies/body_plans/index.json                            (registers vulture)

Dual-Wing Scale-Switching Architecture (BUGS 513 compliant):
  - Ground / perch clips show chunky folded wing capes (wing_fold_* scale 1) and hide spread wings (scale 0).
  - Soaring / flapping / threaten / sun_bask clips show broad 3.10-block spread wings (wing_upper_* scale 1)
    and hide folded capes (scale 0).
  - takeoff, land, threaten_in, threaten_out, and sun_bask tuck spread wings tightly along the flanks during the
    4-tick cross-scale swap so every clip-to-clip blend passes clip_check.py --switches with 0 flags!

Run from C:\\Ant Mod\\neon-studio:
    python tools/vulture_anims.py
    python tools/body_plan.py check
    python tools/clip_check.py vulture --gait-changes --write
    python tools/clip_check.py vulture "*" --switches --fresh
"""
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import body_plan  # noqa: E402
import vulture_models as vm  # noqa: E402
from model_parts import clip, animations, write_assets  # noqa: E402
from motion_kit import (  # noqa: E402
    ease, wing_cycle, head_stabilize, bird_look, biped_bird_gait,
)

# --- Exact skeleton rest constants (matching tools/vulture_models.py) ------------------------------------------------
HIP_Y, HIP_Z = 10.6, 0.1
KNEE_Y, KNEE_Z = 6.2, 0.9
ANKLE_Y, ANKLE_Z = 1.40, -0.45

L1 = math.hypot(KNEE_Y - HIP_Y, KNEE_Z - HIP_Z)         # 4.4721 px (hip -> knee)
L2 = math.hypot(ANKLE_Y - KNEE_Y, ANKLE_Z - KNEE_Z)     # 4.9862 px (knee -> ankle)
TH1_REST = math.degrees(math.atan2(KNEE_Z - HIP_Z, -(KNEE_Y - HIP_Y)))      # +10.305 deg
TH2_REST = math.degrees(math.atan2(ANKLE_Z - KNEE_Z, -(ANKLE_Y - KNEE_Y)))  # -15.709 deg

PERCH_BODY_PITCH = vm.BODY_PITCH  # 40.0 deg

FOLD_WING_BONES = ("wing_fold_left", "wing_fold_right")
SPREAD_WING_BONES = ("wing_upper_left", "wing_upper_right")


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


def _solve_vulture_leg(dy_ankle, dz_ankle, hip_y_shift=0.0):
    """Exact 2-link avian leg IK returning (d_hip_x, d_knee_x, d_foot_x) degrees so ankle lands at
    (ANKLE_Y + dy_ankle, ANKLE_Z + dz_ankle) while foot sole stays dead flat at y=0.000 (0 deg world pitch)."""
    ty = (ANKLE_Y + dy_ankle) - (HIP_Y + hip_y_shift)
    tz = (ANKLE_Z + dz_ankle) - HIP_Z
    r = math.hypot(ty, tz)
    max_r = (L1 + L2) - 0.08
    min_r = abs(L1 - L2) + 0.45
    if r > max_r:
        sc = max_r / r
        ty *= sc
        tz *= sc
        r = max_r
    elif r < min_r:
        sc = min_r / max(1e-4, r)
        ty *= sc
        tz *= sc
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
        ent["rotation"] = [float(rot[0]), float(rot[1]), float(rot[2])]
    if pos is not None:
        ent["position"] = [float(pos[0]), float(pos[1]), float(pos[2])]
    if scale is not None:
        ent["scale"] = [float(scale[0]), float(scale[1]), float(scale[2])]


def _wings_visibility(pose, fold_s=1.0, spread_s=0.0):
    """Explicitly sets folded vs spread wing scale channels on every keyframe."""
    for b in FOLD_WING_BONES:
        _set(pose, b, scale=[fold_s, fold_s, fold_s])
    for b in SPREAD_WING_BONES:
        _set(pose, b, scale=[spread_s, spread_s, spread_s])


def _blink_at(pose, amt):
    """Natural smooth avian blink on lid_left/lid_right (amt in 0..1; covers 0.88 px eye cleanly under brow)."""
    if amt <= 1e-4:
        for side in ("left", "right"):
            _set(pose, f"lid_{side}", pos=[0.0, 0.0, 0.0], scale=[1.0, 1.0, 1.0])
        return
    for side in ("left", "right"):
        _set(pose, f"lid_{side}", pos=[0.0, -amt * 0.40, 0.0], scale=[1.0, 1.0 + amt * 4.6, 1.0])


def _blink_pulse(t, times, dur=0.18):
    best = 0.0
    for tc in times:
        dt = abs(t - tc)
        if dt < dur * 0.5:
            best = max(best, math.cos(math.pi * dt / dur) ** 1.6)
    return best


def _set_tail(pose, pitch=0.0, yaw=0.0, roll=0.0, spread=0.0):
    """Articulates the blocky wedge tail fan (spread in -0.15..+1.0 -> delta fan yaw)."""
    _set(pose, "tail_base", rot=[pitch, yaw, roll])
    _set(pose, "tail_left", rot=[0.0, spread * 20.0, -spread * 3.5])
    _set(pose, "tail_right", rot=[0.0, -spread * 20.0, spread * 3.5])


def _set_ruff(pose, pitch=0.0, yaw=0.0, puff=1.0):
    """Articulates & puffs the shaggy creamy-ivory neck ruff (scales cleanly to ~1.18x during threaten!)."""
    _set(pose, "ruff", rot=[pitch, yaw, 0.0], scale=[puff, 1.0 + (puff - 1.0) * 0.72, puff])


def _apply_spread_wing(pose, s, side, sh_roll=0.0, sh_yaw=0.0, sh_pitch=0.0,
                       el_roll=0.0, el_yaw=0.0, ha_roll=0.0, ha_yaw=0.0, ha_pitch=0.0,
                       tip_roll=0.0, tip_yaw=0.0, alula_pitch=0.0, alula_roll=0.0):
    """Applies anatomically consistent left (+1) / right (-1) spread-wing joint angles (GeckoLib ZYX):
      - Positive sh_roll raises wing UP (+Y on both sides via -s * roll on Z).
      - Positive sh_yaw sweeps wing FORWARD (-Z on both sides via +s * yaw on Y).
      - Positive sh_pitch tilts leading edge UP (supination/brake via -pitch on X)."""
    _set(pose, f"wing_upper_{side}", rot=[-sh_pitch, s * sh_yaw, -s * sh_roll])
    _set(pose, f"wing_fore_{side}",  rot=[-sh_pitch * 0.25, s * el_yaw, -s * el_roll])
    _set(pose, f"wing_hand_{side}",  rot=[-ha_pitch, s * ha_yaw, -s * ha_roll])
    _set(pose, f"wing_tips_{side}",  rot=[-ha_pitch * 0.35, s * tip_yaw, -s * tip_roll])
    _set(pose, f"alula_{side}",      rot=[-alula_pitch, s * (alula_pitch * 0.35), -s * alula_roll])


# BUGS 513 tucked spread-wing poses:
# - TUCK (flight takeoff/land): arm swept back along horizontal torso flanks.
# - TUCK_GROUND (upright threaten_in/out & sun_bask): arm swept back HIGHER along upright torso so long
#   39 px wingtips clear the ground with 0.00 px clipping throughout the 4-tick cape swap!
TUCK = dict(
    sh_roll=-36.0, sh_yaw=-64.0, sh_pitch=-6.0,
    el_roll=-10.0, el_yaw=-38.0,
    ha_roll=18.0, ha_yaw=-34.0, ha_pitch=-4.0,
    tip_roll=12.0, tip_yaw=-18.0,
    alula_pitch=0.0, alula_roll=0.0,
)

TUCK_GROUND = dict(
    sh_roll=46.0, sh_yaw=-44.0, sh_pitch=18.0,
    el_roll=28.0, el_yaw=-40.0,
    ha_roll=26.0, ha_yaw=-34.0, ha_pitch=10.0,
    tip_roll=20.0, tip_yaw=-22.0,
    alula_pitch=0.0, alula_roll=0.0,
)


def _tuck_blend(open_pose, k, tuck_ref=TUCK):
    return {key: _lerp(open_pose.get(key, 0.0), tuck_ref[key], k) for key in tuck_ref}


def _set_flight_base(pose, body_pitch_extra=0.0, body_roll=0.0, body_yaw=0.0, body_y=0.0,
                     head_yaw=0.0, head_pitch=0.0, leg_tuck=1.0,
                     tail_pitch=0.0, tail_yaw=0.0, tail_roll=0.0, tail_spread=0.50,
                     ruff_pitch=-9.6):
    """Horizontal vulture flight posture: torso pitched +40 deg from perch to horizontal, bare pink S-neck
    tucked sleekly forward out of the cream ruff (total neck+head delta = -40 deg!), stout ash-grey legs
    swept cleanly backward under the tail, and gimbal-stabilized scanning head!"""
    _wings_visibility(pose, fold_s=0.0, spread_s=1.0)
    _set(pose, "root", pos=[0.0, body_y, 0.0])
    _set(pose, "body", rot=[PERCH_BODY_PITCH + body_pitch_extra, body_yaw, body_roll])
    _set_ruff(pose, pitch=ruff_pitch, yaw=head_yaw * 0.12, puff=0.96)

    # Pull bare muscular vulture neck SHORT & HUNCHED into shoulders (+14 - 32 - 22 = -40 deg! Zero flamingo neck!)
    stab = head_stabilize(body_pitch_extra, body_yaw, body_roll, neck_weights=(0.24, 0.34, 0.42), gain=0.88)
    _set(pose, "neck_1", rot=[14.0 + stab[0][0] + head_pitch * 0.22,
                              stab[0][1] + head_yaw * 0.25, stab[0][2]])
    _set(pose, "neck_2", rot=[-32.0 + stab[1][0] + head_pitch * 0.33,
                              stab[1][1] + head_yaw * 0.35, stab[1][2]])
    _set(pose, "head",   rot=[-22.0 + stab[2][0] + head_pitch * 0.45,
                              stab[2][1] + head_yaw * 0.40, stab[2][2]])

    # Aerodynamically tucked ash-grey vulture legs trailing sleekly BACKWARD beneath the tail
    # (leg_upper +80, leg_tarsus -10 -> +70 deg along belly; leg_foot +84 -> +154 deg toes streamlined aft!)
    for s, side in ((1, "left"), (-1, "right")):
        _set(pose, f"leg_upper_{side}",  rot=[80.0 * leg_tuck, 0.0, s * 3.0 * leg_tuck])
        _set(pose, f"leg_tarsus_{side}", rot=[-10.0 * leg_tuck, 0.0, 0.0])
        _set(pose, f"leg_foot_{side}",   rot=[84.0 * max(0.0, leg_tuck), 0.0, 0.0])

    # Cancel rest tail_base +8 deg so tail sits horizontal in flight
    _set_tail(pose, pitch=-8.0 + tail_pitch, yaw=tail_yaw, roll=tail_roll, spread=tail_spread)


# ======================================================================================================================
# 1. GROUND & PERCH SENTINEL CLIPS (Folded Capes Active)
# ======================================================================================================================
def make_idle():
    """4.0 s hunched ground lookout: crisp avian neck-craning saccades, curious head-tilts, blinks & breathing.
    Exact rest anchor at t=0 == t=L so every ground transition joins with a 0.00 px seam!"""
    L = 4.0
    # (time_s, yaw_deg, pitch_deg, roll_deg, extra_cr, extra_br)
    waypoints = [
        (0.00,   0.0,  0.0,   0.0, 0.0, 0.0),
        (0.80,  22.0,  4.0,  -7.0, 0.0, 0.0),  # sharp look left toward rival / hyena
        (1.65,  18.0, 10.0, -11.0, 0.0, 0.0),  # curious downward tilt inspecting ground
        (2.45, -24.0,  2.0,   8.0, 0.0, 0.0),  # brisk saccade right!
        (3.30,   0.0,  0.0,   0.0, 0.0, 0.0),  # settle back to watchful center
        (4.00,   0.0,  0.0,   0.0, 0.0, 0.0),
    ]

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        br = math.sin(2.0 * math.pi * t / 2.0)
        yaw, pit, roll, _, _ = bird_look(t, waypoints, snap_s=0.16)
        _set(p, "root", pos=[0.0, 0.0, 0.0])
        _set(p, "body", rot=[br * 0.9, yaw * 0.06, roll * 0.05])
        _set_ruff(p, pitch=-br * 0.7, yaw=yaw * 0.14, puff=1.0 + 0.015 * br)
        _set(p, "neck_1", rot=[-br * 0.35 + pit * 0.24, yaw * 0.28, roll * 0.16])
        _set(p, "neck_2", rot=[-br * 0.30 + pit * 0.34, yaw * 0.34, roll * 0.30])
        _set(p, "head",   rot=[-br * 0.25 + pit * 0.42, yaw * 0.38, roll * 0.54])
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, _blink_pulse(t, (1.35, 3.15)))
        _set_tail(p, pitch=-br * 1.1, yaw=-yaw * 0.08, spread=0.0)
        for s, side in ((1, "left"), (-1, "right")):
            _set(p, f"leg_upper_{side}", rot=[0.0, 0.0, 0.0])
            _set(p, f"leg_tarsus_{side}", rot=[0.0, 0.0, 0.0])
            _set(p, f"leg_foot_{side}", rot=[0.0, 0.0, 0.0])
            _set(p, f"wing_fold_{side}", rot=[br * 0.6, 0.0, -s * (br * 0.5)])
            _set(p, f"wing_fold_tip_{side}", rot=[0.0, 0.0, 0.0])
        return p

    return clip(L, pose, steps=40, loop=True)


def make_perch_idle():
    """4.4 s boulder / deadwood-snag sentinel: calm sky & savanna-flat scanning for carcasses & hyena kills!"""
    L = 4.4
    waypoints = [
        (0.00,   0.0,  0.0,   0.0, 0.0, 0.0),
        (0.75, -24.0,  8.0,   8.0, 0.0, 0.0),  # peers down-right across the flats
        (1.75,  26.0,  6.0,  -9.0, 0.0, 0.0),  # saccades left scanning horizon
        (2.75,  14.0, -8.0,  -5.0, 0.0, 0.0),  # quick glance skyward for circling flockmates!
        (3.65,   0.0,  0.0,   0.0, 0.0, 0.0),
        (4.40,   0.0,  0.0,   0.0, 0.0, 0.0),
    ]

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        br = math.sin(2.0 * math.pi * t / 2.2)
        yaw, pit, roll, _, _ = bird_look(t, waypoints, snap_s=0.18)
        _set(p, "root", pos=[0.0, 0.0, 0.0])
        _set(p, "body", rot=[br * 1.0, yaw * 0.07, roll * 0.06])
        _set_ruff(p, pitch=-br * 0.8, yaw=yaw * 0.16, puff=1.0 + 0.02 * br)
        _set(p, "neck_1", rot=[-br * 0.35 + pit * 0.24, yaw * 0.28, roll * 0.18])
        _set(p, "neck_2", rot=[-br * 0.35 + pit * 0.34, yaw * 0.34, roll * 0.30])
        _set(p, "head",   rot=[-br * 0.30 + pit * 0.42, yaw * 0.38, roll * 0.52])
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, _blink_pulse(t, (1.45, 3.40)))
        _set_tail(p, pitch=-br * 1.3, yaw=-yaw * 0.10, spread=0.04 * max(0.0, br))
        for s, side in ((1, "left"), (-1, "right")):
            _set(p, f"leg_upper_{side}", rot=[0.0, 0.0, 0.0])
            _set(p, f"leg_tarsus_{side}", rot=[0.0, 0.0, 0.0])
            _set(p, f"leg_foot_{side}", rot=[0.0, 0.0, 0.0])
            _set(p, f"wing_fold_{side}", rot=[br * 0.7, 0.0, -s * (br * 0.6)])
            _set(p, f"wing_fold_tip_{side}", rot=[0.0, 0.0, 0.0])
        return p

    return clip(L, pose, steps=44, loop=True)


# ======================================================================================================================
# 2. GROUND LOCOMOTION GAITS (Walk Strut + Bounding Hop-Run)
# ======================================================================================================================
WALK_CYCLE_S = 1.05
WALK_DUTY = 0.64
WALK_STRIDE = 6.6
WALK_SPEED_PX_S = WALK_STRIDE / (WALK_DUTY * WALK_CYCLE_S)  # 9.821 px/s (~0.38 b/s deliberate hunched strut)


def make_walk():
    """1.05 s hunched heavy-shouldered vulture ground strut matching reference Walk pose:
    exact 2-link IK keeps planted grey feet dead flat at y=0.000 sliding back at WALK_SPEED_PX_S with 0.00 px slide!"""
    L = WALK_CYCLE_S

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        ph = (t / L) % 1.0
        g = biped_bird_gait(
            ph, duty=WALK_DUTY, stride_len=WALK_STRIDE, lift_h=1.65,
            waddle_roll=3.2, body_pitch_amp=1.8, head_bob_amp=2.0, cycle_s=L,
        )
        hip_drop = -0.35 + g["body_y"] * 0.25
        _set(p, "root", pos=[0.0, hip_drop, 0.0])
        # Authentic hunched-forward vulture Walk lean (+15 deg matches reference Walk & lifts rear belly clear of knees!)
        bp = 15.0 + g["body_pitch"]
        _set(p, "body", rot=[bp, 0.0, g["body_roll"]])
        _set_ruff(p, pitch=-bp * 0.25, yaw=-g["body_roll"] * 0.25, puff=1.0)

        # Classic avian forward-back head bob + counter-roll stabilization
        bob_pit = g["head_dz"] * 2.4
        _set(p, "neck_1", rot=[-bp * 0.28 + bob_pit * 0.35, 0.0, -g["body_roll"] * 0.34])
        _set(p, "neck_2", rot=[-bp * 0.36 + bob_pit * 0.45, 0.0, -g["body_roll"] * 0.34])
        _set(p, "head",   rot=[-bp * 0.36 - bob_pit * 0.80, 0.0, -g["body_roll"] * 0.32])
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, _blink_pulse(t, (0.76,)))
        _set_tail(p, pitch=-4.0 - g["body_pitch"] * 0.5, yaw=-g["body_roll"] * 0.70, spread=0.06)

        for key, s, side in (("l", 1, "left"), ("r", -1, "right")):
            ft = g["feet"][key]
            d_hip, d_knee, d_foot = _solve_vulture_leg(ft["dy"], ft["dz"], hip_y_shift=hip_drop)
            lift = ft["lift"]
            _set(p, f"leg_upper_{side}",  rot=[d_hip, 0.0, 0.0])
            _set(p, f"leg_tarsus_{side}", rot=[d_knee, 0.0, 0.0])
            _set(p, f"leg_foot_{side}",   rot=[d_foot + lift * 14.0, 0.0, 0.0])
            # Hitch folded wing capes slightly upward & out for clearance and weight-shift balance
            _set(p, f"wing_fold_{side}", rot=[5.0, 0.0, -s * (3.5 + abs(g["body_roll"]) * 0.42)])
            _set(p, f"wing_fold_tip_{side}", rot=[4.0, 0.0, 0.0])
        return p

    return clip(L, pose, steps=34, loop=True)


HOP_CYCLE_S = 0.65
HOP_STRIDE = 12.5
HOP_SPEED_PX_S = HOP_STRIDE / HOP_CYCLE_S  # 19.231 px/s (~0.75 b/s signature vulture bounding hop-charge!)


def make_hop_run():
    """0.65 s signature vulture awkward bounding hop-charge: two-footed spring with folded wings flared/pumping
    outward for balance (rushing an Oryx carcass opening or hopping back from a Spotted Hyena!).
    Starts smoothly from neutral planted mid-stance at u=0 so idle->hop_run and walk->hop_run blend cleanly!"""
    L = HOP_CYCLE_S

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = (t / L) % 1.0
        # 0.00..0.30 smooth crouch/push planted (starts at neutral foot_dz=0, hip_y=-0.50 -> 0 tick-9 jump!)
        # 0.30..0.78 airborne hop arc; 0.78..1.00 cushioned land rolling back to neutral foot_dz=0!
        if u < 0.30:
            f = u / 0.30
            c = math.sin(math.pi * f)
            hip_y = -0.50 - 1.15 * c
            foot_dy = 0.0
            foot_dz = 2.1 * ease(f)
            air = 0.0
        elif u < 0.78:
            f = (u - 0.30) / 0.48
            air = math.sin(math.pi * f)
            hip_y = -0.50 + 4.0 * air
            foot_dy = 3.2 * air
            foot_dz = _lerp(2.1, -1.7, ease(f))
        else:
            f = (u - 0.78) / 0.22
            hip_y = -0.50 - 0.85 * math.sin(math.pi * f)
            foot_dy = 0.0
            foot_dz = _lerp(-1.7, 0.0, ease(f))
            air = 0.0

        _set(p, "root", pos=[0.0, hip_y, 0.0])
        bp = 8.0 + 4.0 * (1.0 - air) - 5.0 * air
        _set(p, "body", rot=[bp, 0.0, 0.0])
        _set_ruff(p, pitch=-bp * 0.22, puff=1.0 + 0.06 * air)
        _set(p, "neck_1", rot=[-bp * 0.25, 0.0, 0.0])
        _set(p, "neck_2", rot=[-bp * 0.35, 0.0, 0.0])
        _set(p, "head",   rot=[-bp * 0.40, 0.0, 0.0])
        _set(p, "jaw", rot=[5.0 * air, 0.0, 0.0])
        _blink_at(p, 0.0)
        _set_tail(p, pitch=-5.0 - 8.0 * air, spread=0.38 * air)

        d_hip, d_knee, d_foot = _solve_vulture_leg(foot_dy, foot_dz, hip_y_shift=hip_y)
        for s, side in ((1, "left"), (-1, "right")):
            _set(p, f"leg_upper_{side}",  rot=[d_hip, 0.0, 0.0])
            _set(p, f"leg_tarsus_{side}", rot=[d_knee, 0.0, 0.0])
            _set(p, f"leg_foot_{side}",   rot=[d_foot + air * 15.0, 0.0, 0.0])
            # Flared balancing folded wings pumping outward on the hop!
            _set(p, f"wing_fold_{side}", rot=[-3.0 * air + 4.0, s * (5.0 * air), -s * (18.0 * air + 4.0)])
            _set(p, f"wing_fold_tip_{side}", rot=[4.0, 0.0, -s * (6.0 * air)])
        return p

    return clip(L, pose, steps=28, loop=True)


# ======================================================================================================================
# 3. CARCASS FEEDING, THREATEN STANDOFF, HORALTIC SUN-BASK & DEATH
# ======================================================================================================================
def make_peck_feed():
    """2.4 s carcass scavenging cycle matching reference Peck/Feed pose & carcass inset:
    braces feet -> plunges bare pink S-neck deep into carcass -> clamps hooked beak -> brisk head-shake & tug
    -> chin-up swallow gulp & wing hitch -> returns flush to idle(0)!"""
    L = 2.4

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = _clamp(t / L, 0.0, 1.0)

        # Phase 1 (0.00..0.30): Hunch down & plunge bare S-neck deep toward carcass
        # Phase 2 (0.30..0.52): Bite clamp + brisk sideways tearing head-shake!
        # Phase 3 (0.52..0.74): Strong upward tear-tug lifting morsel free
        # Phase 4 (0.74..1.00): Chin-up swallow gulp & settle flush to idle(0)
        if u < 0.30:
            f = ease(u / 0.30)
            lean = 32.0 * f
            n1_p = 36.0 * f
            n2_p = 20.0 * f
            hd_p = 14.0 * f
            jaw = 24.0 * math.sin(math.pi * f)
            shake = 0.0
            pull = 0.0
            gulp = 0.0
        elif u < 0.52:
            f = (u - 0.30) / 0.22
            lean = 32.0 + 3.0 * math.sin(math.pi * f)
            n1_p = 36.0 + 4.0 * math.sin(math.pi * f)
            n2_p = 20.0
            hd_p = 14.0
            jaw = 4.0 * (1.0 - f)
            shake = math.sin(f * 2.0 * math.pi * 1.5) * math.sin(math.pi * f)
            pull = 0.0
            gulp = 0.0
        elif u < 0.74:
            f = ease((u - 0.52) / 0.22)
            lean = _lerp(32.0, 4.0, f)
            n1_p = _lerp(36.0, -8.0, f)
            n2_p = _lerp(20.0, -10.0, f)
            hd_p = _lerp(14.0, -12.0, f)
            jaw = 2.0 * (1.0 - f)
            shake = 0.0
            pull = math.sin(math.pi * f)
            gulp = 0.0
        else:
            f = ease((u - 0.74) / 0.26)
            lean = _lerp(4.0, 0.0, f)
            n1_p = _lerp(-8.0, 0.0, f)
            n2_p = _lerp(-10.0, 0.0, f)
            hd_p = _lerp(-12.0, 0.0, f)
            gulp = math.sin(math.pi * f)
            jaw = 9.0 * gulp
            shake = 0.0
            pull = 0.0

        hip_drop = -1.25 * (lean / 32.0)
        d_hip, d_knee, d_foot = _solve_vulture_leg(0.05 * (lean / 32.0), 0.0, hip_y_shift=hip_drop)
        _set(p, "root", pos=[0.0, hip_drop, 0.0])
        _set(p, "body", rot=[lean, shake * 3.5, shake * 4.5])
        _set_ruff(p, pitch=-lean * 0.25, yaw=shake * 6.0, puff=1.0 + 0.05 * pull)
        _set(p, "neck_1", rot=[n1_p, shake * 8.0, shake * 4.0])
        _set(p, "neck_2", rot=[n2_p, shake * 10.0, shake * 6.0])
        _set(p, "head",   rot=[hd_p - 6.0 * gulp, shake * 14.0 + pull * 6.0, -shake * 14.0 - pull * 5.0])
        _set(p, "jaw",    rot=[max(0.0, jaw), 0.0, 0.0])
        _blink_at(p, _blink_pulse(t, (0.85, 2.02)))
        _set_tail(p, pitch=-lean * 0.42, yaw=-shake * 6.0, spread=0.22 * pull)

        for s, side in ((1, "left"), (-1, "right")):
            _set(p, f"leg_upper_{side}",  rot=[d_hip, 0.0, 0.0])
            _set(p, f"leg_tarsus_{side}", rot=[d_knee, 0.0, 0.0])
            _set(p, f"leg_foot_{side}",   rot=[d_foot, 0.0, 0.0])
            _set(p, f"wing_fold_{side}",
                 rot=[4.0 * (lean / 28.0) - 4.0 * pull, 0.0,
                      -s * (6.0 * math.sin(math.pi * u) + 8.0 * pull + 4.0 * gulp)])
            _set(p, f"wing_fold_tip_{side}", rot=[4.0 * (lean / 28.0), 0.0, 0.0])
        return p

    return clip(L, pose, steps=48, loop=False)


# Shared Threaten spread-wing anchor so threaten_in(end) == threaten(0) == threaten(L) == threaten_out(0)!
# Notice body is upright (~-6 deg delta -> ~46 deg tall intimidating posture!), wings spread WIDE & angled forward!
THREAT_BASE_WING = dict(
    sh_roll=12.0, sh_yaw=14.0, sh_pitch=24.0,
    el_roll=-4.0, el_yaw=4.0,
    ha_roll=6.0, ha_yaw=2.0, ha_pitch=16.0,
    tip_roll=12.0, tip_yaw=10.0,
    alula_pitch=14.0, alula_roll=8.0,
)

THREAT_SWAP_IN = (0.08, 0.36)
THREAT_OPEN_IN = (0.20, 0.92)
THREAT_FOLD_OUT = (0.08, 0.78)
THREAT_SWAP_OUT = (0.62, 0.92)


def _threat_base_pose(p, env=1.0, pulse=0.0, lunge=0.0, hiss_jaw=18.0,
                      fold_s=0.0, spread_s=1.0, tuck_k=0.0, blink=0.0):
    """Shared intimidating carcass-defense pose matching reference Threaten silhouette."""
    _wings_visibility(p, fold_s=fold_s, spread_s=spread_s)
    hip_drop = -0.42 * env - 0.22 * lunge
    d_hip, d_knee, d_foot = _solve_vulture_leg(0.0, 0.0, hip_y_shift=hip_drop)
    _set(p, "root", pos=[0.0, hip_drop, 0.0])
    # Tall intimidating chest-up display (-4 deg), lunging forward slightly (+10 deg) on hiss beats!
    bp = -4.0 * env + 10.0 * lunge
    _set(p, "body", rot=[bp, 0.0, 0.0])
    # Signature puffed creamy-ivory ruff collar (~1.18x flare!)
    _set_ruff(p, pitch=-6.0 * env, puff=1.0 + 0.18 * env + 0.04 * lunge)
    # Crane bare pink S-neck tall & proud, then dart forward on hiss!
    _set(p, "neck_1", rot=[-6.0 * env + 14.0 * lunge, 0.0, 0.0])
    _set(p, "neck_2", rot=[4.0 * env - 12.0 * lunge, 0.0, 0.0])
    _set(p, "head",   rot=[6.0 * env - 6.0 * lunge, 0.0, 0.0])
    _set(p, "jaw",    rot=[max(0.0, hiss_jaw * env), 0.0, 0.0])
    _blink_at(p, blink)
    _set_tail(p, pitch=4.0 * env - 5.0 * lunge, spread=0.55 * env + 0.15 * lunge)

    for s, side in ((1, "left"), (-1, "right")):
        _set(p, f"leg_upper_{side}",  rot=[d_hip, 0.0, s * (3.5 * env)])
        _set(p, f"leg_tarsus_{side}", rot=[d_knee, 0.0, 0.0])
        _set(p, f"leg_foot_{side}",   rot=[d_foot, 0.0, -s * (2.5 * env)])
        _set(p, f"wing_fold_{side}",  rot=[-4.0 * env, s * (6.0 * env), -s * (14.0 * env)])
        _set(p, f"wing_fold_tip_{side}", rot=[0.0, 0.0, 0.0])

        open_w = dict(
            sh_roll=THREAT_BASE_WING["sh_roll"] + 6.0 * pulse + 4.0 * lunge,
            sh_yaw=THREAT_BASE_WING["sh_yaw"] + 6.0 * lunge,
            sh_pitch=THREAT_BASE_WING["sh_pitch"] + 4.0 * pulse,
            el_roll=THREAT_BASE_WING["el_roll"] + 3.0 * pulse,
            el_yaw=THREAT_BASE_WING["el_yaw"] + 3.0 * lunge,
            ha_roll=THREAT_BASE_WING["ha_roll"] + 5.0 * pulse,
            ha_yaw=THREAT_BASE_WING["ha_yaw"],
            ha_pitch=THREAT_BASE_WING["ha_pitch"] + 4.0 * pulse,
            tip_roll=THREAT_BASE_WING["tip_roll"] + 6.0 * pulse,
            tip_yaw=THREAT_BASE_WING["tip_yaw"] + 4.0 * lunge,
            alula_pitch=THREAT_BASE_WING["alula_pitch"] + 6.0 * lunge,
            alula_roll=THREAT_BASE_WING["alula_roll"] + 4.0 * lunge,
        )
        _apply_spread_wing(p, s, side, **_tuck_blend(open_w, tuck_k, TUCK_GROUND))


def make_threaten_in():
    """0.80 s smooth BUGS-513 unfold from idle(0) into full wide-winged carcass standoff threaten(0)!"""
    L = 0.80

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        env = ease(u)
        swap = _smoothstep(*THREAT_SWAP_IN, u)
        tuck_k = 1.0 - _smoothstep(*THREAT_OPEN_IN, u)
        _threat_base_pose(
            p, env=env, pulse=0.0, lunge=0.0, hiss_jaw=14.0,
            fold_s=1.0 - swap, spread_s=swap, tuck_k=tuck_k,
        )
        return p

    return clip(L, pose, steps=24, loop=False)


def make_threaten():
    """2.0 s dramatic carcass-standoff loop (matches reference Threaten!): wide pulsing 3.10b wings,
    1.18x puffed cream ruff, menacing forward hiss-lunge against Hyenas & rival vultures!"""
    L = 2.0

    def pose(t):
        p = {}
        u = (t / L) % 1.0
        th = 2.0 * math.pi * u
        pulse = math.sin(th)
        lunge = bell(u, 0.14, 0.38, 0.72)
        hiss_jaw = 14.0 + 16.0 * lunge + 2.0 * abs(math.sin(th * 2.0)) * lunge
        _threat_base_pose(
            p, env=1.0, pulse=pulse, lunge=lunge, hiss_jaw=hiss_jaw,
            fold_s=0.0, spread_s=1.0, tuck_k=0.0,
            blink=_blink_pulse(t, (1.62,)),
        )
        return p

    return clip(L, pose, steps=36, loop=True)


def make_threaten_out():
    """0.80 s smooth BUGS-513 wing fold from threaten(0) back down to idle(0)!"""
    L = 0.80

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        env = 1.0 - ease(u)
        tuck_k = _smoothstep(*THREAT_FOLD_OUT, u)
        swap = _smoothstep(*THREAT_SWAP_OUT, u)
        _threat_base_pose(
            p, env=env, pulse=0.0, lunge=0.0, hiss_jaw=14.0,
            fold_s=swap, spread_s=1.0 - swap, tuck_k=tuck_k,
        )
        return p

    return clip(L, pose, steps=24, loop=False)


def make_sun_bask():
    """5.0 s iconic vulture Horaltic Pose: perched tall on a Deadwood Flats boulder/snag, smoothly unfolds both
    wings wide in the morning sun with calm breathing, subtle wing-warming shimmers & relaxed blinks, then folds
    back seamlessly to perch_idle(0)!"""
    L = 5.0

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        # 0.00..0.18 unfold (BUGS 513 swap 0.03..0.09, open 0.06..0.20)
        # 0.20..0.80 serene Horaltic sun-bask hold
        # 0.80..1.00 fold back (fold 0.80..0.94, swap 0.90..0.97)
        if u < 0.22:
            swap = _smoothstep(0.03, 0.09, u)
            fold_s = 1.0 - swap
            spread_s = swap
            tuck_k = 1.0 - _smoothstep(0.06, 0.20, u)
            env = _smoothstep(0.00, 0.20, u)
        elif u <= 0.78:
            fold_s = 0.0
            spread_s = 1.0
            tuck_k = 0.0
            env = 1.0
        else:
            tuck_k = _smoothstep(0.80, 0.94, u)
            swap = _smoothstep(0.90, 0.97, u)
            fold_s = swap
            spread_s = 1.0 - swap
            env = 1.0 - _smoothstep(0.80, 1.00, u)

        _wings_visibility(p, fold_s=fold_s, spread_s=spread_s)
        br = math.sin(2.0 * math.pi * t / 2.5) * env
        # Gentle slow neck look warming both sides of its bare pink neck!
        yaw = 16.0 * math.sin(2.0 * math.pi * (u - 0.20) / 0.60) * bell(u, 0.20, 0.50, 0.80)

        _set(p, "root", pos=[0.0, 0.0, 0.0])
        _set(p, "body", rot=[-6.0 * env + br * 1.1, yaw * 0.06, 0.0])
        _set_ruff(p, pitch=4.0 * env - br * 0.8, yaw=yaw * 0.14, puff=1.0 + 0.06 * env)
        _set(p, "neck_1", rot=[2.0 * env, yaw * 0.28, 0.0])
        _set(p, "neck_2", rot=[2.0 * env, yaw * 0.34, 0.0])
        _set(p, "head",   rot=[2.0 * env - 3.0 * env, yaw * 0.38, yaw * 0.18])
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, _blink_pulse(t, (1.65, 3.55)))
        _set_tail(p, pitch=4.0 * env - br * 1.2, yaw=-yaw * 0.08, spread=0.28 * env)

        for s, side in ((1, "left"), (-1, "right")):
            _set(p, f"leg_upper_{side}",  rot=[0.0, 0.0, 0.0])
            _set(p, f"leg_tarsus_{side}", rot=[0.0, 0.0, 0.0])
            _set(p, f"leg_foot_{side}",   rot=[0.0, 0.0, 0.0])
            _set(p, f"wing_fold_{side}",  rot=[0.0, 0.0, -s * (6.0 * env)])
            _set(p, f"wing_fold_tip_{side}", rot=[0.0, 0.0, 0.0])

            # Broad, slightly drooped Horaltic sun-basking wings catching morning savanna warmth
            bask_w = dict(
                sh_roll=4.0 + br * 2.2, sh_yaw=8.0, sh_pitch=34.0,
                el_roll=-6.0 + br * 1.5, el_yaw=2.0,
                ha_roll=2.0 + br * 2.0, ha_yaw=0.0, ha_pitch=14.0,
                tip_roll=6.0 + br * 2.8, tip_yaw=6.0,
                alula_pitch=4.0, alula_roll=2.0,
            )
            _apply_spread_wing(p, s, side, **_tuck_blend(bask_w, tuck_k, TUCK_GROUND))
        return p

    return clip(L, pose, steps=64, loop=False)


def make_death():
    """1.35 s grounded collapse (hold_on_last_frame, 0.00 px ground clip, eyelids shut!).
    Also exported as vulture_carcass.animation.json holding the exact final frame."""
    L = 1.35

    def pose(t):
        p = {}
        _wings_visibility(p, 1.0, 0.0)
        u = ease(_clamp(t / L, 0.0, 1.0))
        sink = _smoothstep(0.0, 0.56, u)
        slump = _smoothstep(0.42, 1.0, u)
        # Keep hip drop calibrated so breast & folded wings rest flush right above y=0.000 (0 ground clip!)
        hip_y = -4.2 * sink - 1.6 * slump
        d_hip, d_knee, d_foot = _solve_vulture_leg(1.0 * slump, 1.8 * sink, hip_y_shift=hip_y)
        _set(p, "root", pos=[0.0, hip_y, 0.0])
        _set(p, "body", rot=[34.0 * u, 0.0, 18.0 * slump])
        _set_ruff(p, pitch=-10.0 * u, puff=1.0)
        _set(p, "neck_1", rot=[26.0 * u, -10.0 * u, 8.0 * slump])
        _set(p, "neck_2", rot=[-32.0 * u, -12.0 * u, 10.0 * slump])
        _set(p, "head",   rot=[-12.0 * u, -12.0 * u, 12.0 * slump])
        _set(p, "jaw",    rot=[12.0 * u, 0.0, 0.0])
        _blink_at(p, u)
        _set_tail(p, pitch=6.0 * u, spread=0.16 * u)
        for s, side in ((1, "left"), (-1, "right")):
            _set(p, f"leg_upper_{side}",  rot=[d_hip, 0.0, s * (12.0 * slump)])
            _set(p, f"leg_tarsus_{side}", rot=[d_knee, 0.0, 0.0])
            _set(p, f"leg_foot_{side}",   rot=[d_foot - 6.0 * slump, 0.0, 0.0])
            _set(p, f"wing_fold_{side}",  rot=[12.0 * u, s * (8.0 * u), -s * (14.0 * u)])
            _set(p, f"wing_fold_tip_{side}", rot=[8.0 * u, 0.0, 0.0])
        return p

    return clip(L, pose, steps=28, loop="hold")


def make_death_air():
    """1.15 s aerial knockdown collapse (hold_on_last_frame, air category): starts cleanly from soaring/flapping
    spread wings and crumples them limply inward without any mid-air scale pop!"""
    L = 1.15

    def pose(t):
        p = {}
        u = ease(_clamp(t / L, 0.0, 1.0))
        _set_flight_base(
            p,
            body_pitch_extra=18.0 * u,
            body_roll=28.0 * u,
            body_y=-2.5 * u,
            head_yaw=-14.0 * u,
            head_pitch=24.0 * u,
            leg_tuck=1.0 - 0.55 * u,
            tail_pitch=14.0 * u,
            tail_roll=-18.0 * u,
            tail_spread=_lerp(0.55, 0.12, u),
        )
        _set(p, "jaw", rot=[16.0 * u, 0.0, 0.0])
        _blink_at(p, u)
        limp_w = dict(
            sh_roll=-22.0, sh_yaw=-34.0, sh_pitch=-16.0,
            el_roll=-18.0, el_yaw=-26.0,
            ha_roll=-12.0, ha_yaw=-22.0, ha_pitch=-12.0,
            tip_roll=-8.0, tip_yaw=-14.0,
            alula_pitch=0.0, alula_roll=0.0,
        )
        for s, side in ((1, "left"), (-1, "right")):
            bl = {k: _lerp(SOAR_BASE_WING[k], limp_w[k], u) for k in SOAR_BASE_WING}
            _apply_spread_wing(p, s, side, **bl)
        return p

    return clip(L, pose, steps=24, loop="hold")


# ======================================================================================================================
# 4. HEAVY VULTURE FLIGHT, THERMAL SOARING, BANKING, TAKEOFF & LANDING SUITE
# ======================================================================================================================
def _fly_flap_pose(ph, amp=34.0, heave=2.2):
    """Broad, deep, heavy vulture wingbeat (slower, heavier cadence than Martial Eagle!)."""
    p = {}
    wc = wing_cycle(
        ph, flap_amp=amp, up_fold=28.0, wrist_lead=0.15, feather_twist=17.0,
        asymmetry=0.45, body_heave=heave, tip_flex=15.0,
    )
    _set_flight_base(
        p,
        body_pitch_extra=wc["body_pitch"] * 0.65,
        body_y=wc["body_y"],
        head_pitch=6.0,
        leg_tuck=1.0,
        tail_pitch=-wc["body_pitch"] * 0.50 - 2.0,
        tail_spread=0.42 + wc["power"] * 0.22,
    )
    _set(p, "jaw", rot=[0.0, 0.0, 0.0])
    _blink_at(p, 0.0)

    for s, side in ((1, "left"), (-1, "right")):
        _apply_spread_wing(
            p, s, side,
            sh_roll=wc["shoulder_roll"],
            sh_yaw=wc["shoulder_yaw"],
            sh_pitch=wc["shoulder_pitch"],
            el_roll=wc["elbow_roll"],
            el_yaw=-wc["elbow_fold"] * 0.85,
            ha_roll=wc["wrist_flex"],
            ha_yaw=wc["elbow_fold"] * 0.30,
            ha_pitch=wc["wrist_twist"],
            tip_roll=wc["wrist_flex"] * 0.58 + wc["power"] * 9.0,
            tip_yaw=wc["primary_splay"] * 6.5,
            alula_pitch=wc["power"] * 9.0,
            alula_roll=wc["power"] * 5.0,
        )
    return p


def make_fly_flap():
    """1.10 s deep, heavy savanna vulture powered wingbeat (matches reference Fly (Flap); passes wing_wave!)."""
    L = 1.10
    return clip(L, lambda t: _fly_flap_pose((t / L) % 1.0), steps=34, loop=True)


def make_fly_climb():
    """1.15 s laboring nose-up climb lifting a heavy vulture off an Oryx carcass into a Deadwood Flats thermal!"""
    L = 1.15

    def pose(t):
        p = {}
        ph = (t / L) % 1.0
        wc = wing_cycle(
            ph, flap_amp=40.0, up_fold=32.0, wrist_lead=0.16, feather_twist=19.0,
            asymmetry=0.43, body_heave=3.0, tip_flex=17.0,
        )
        _set_flight_base(
            p,
            body_pitch_extra=-19.0 + wc["body_pitch"] * 1.0,
            body_y=wc["body_y"] + 0.6,
            head_pitch=8.0,
            leg_tuck=1.0,
            tail_pitch=8.0 - wc["body_pitch"] * 0.60,
            tail_spread=0.72 + wc["power"] * 0.22,
        )
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, 0.0)
        for s, side in ((1, "left"), (-1, "right")):
            _apply_spread_wing(
                p, s, side,
                sh_roll=wc["shoulder_roll"] + 4.0,
                sh_yaw=wc["shoulder_yaw"] + 6.0,
                sh_pitch=wc["shoulder_pitch"] + 5.0,
                el_roll=wc["elbow_roll"],
                el_yaw=-wc["elbow_fold"] * 0.85,
                ha_roll=wc["wrist_flex"],
                ha_yaw=wc["elbow_fold"] * 0.30,
                ha_pitch=wc["wrist_twist"] + 3.0,
                tip_roll=wc["wrist_flex"] * 0.60 + wc["power"] * 10.0,
                tip_yaw=wc["primary_splay"] * 7.5,
                alula_pitch=wc["power"] * 13.0 + 3.0,
                alula_roll=wc["power"] * 7.0,
            )
        return p

    return clip(L, pose, steps=34, loop=True)


# Iconic vulture soaring V-dihedral anchor (slightly steeper dihedral V & upturned slotted tips than eagle!)
SOAR_BASE_WING = dict(
    sh_roll=13.5, sh_yaw=-1.5, sh_pitch=3.5,
    el_roll=4.5, el_yaw=-2.5,
    ha_roll=7.5, ha_yaw=0.0, ha_pitch=2.5,
    tip_roll=14.0, tip_yaw=5.5,
    alula_pitch=5.0, alula_roll=3.5,
)


def make_soar_glide():
    """4.0 s effortless Deadwood Flats thermal soaring (matches reference Fly (Glide)!):
    pronounced shallow-V dihedral on 3.10b plank wings, upturned 6 slotted primary fingers, active tail rudder,
    and bare pink head scanning downward for Oryx carcasses and Spotted Hyena hunts!"""
    L = 4.0
    waypoints = [
        (0.00,   0.0, 14.0,  0.0, 0.0, 0.0),
        (0.95,  24.0, 22.0, -7.0, 0.0, 0.0),  # peers down-left across the flats
        (2.15, -24.0, 24.0,  7.0, 0.0, 0.0),  # peers down-right checking for kills
        (3.30,   0.0, 14.0,  0.0, 0.0, 0.0),
        (4.00,   0.0, 14.0,  0.0, 0.0, 0.0),
    ]

    def pose(t):
        p = {}
        th = 2.0 * math.pi * (t / L)
        g1 = math.sin(th) * 0.65 + math.sin(th * 2.0) * 0.35
        g2 = math.sin(th) * 0.65 - math.sin(th * 2.0) * 0.35
        lift = math.sin(th)
        hyaw, hpit, _, _, _ = bird_look(t, waypoints, snap_s=0.22)
        _set_flight_base(
            p,
            body_pitch_extra=-1.5 + math.sin(th) * 3.0,
            body_roll=(g1 - g2) * 3.2 + math.sin(th) * 2.0,
            body_y=lift * 2.0,
            head_yaw=hyaw, head_pitch=hpit,
            tail_pitch=-3.5 + lift * 4.0,
            tail_yaw=g1 * 8.0,
            tail_roll=-g1 * 9.5 + math.sin(th * 2.0) * 3.5,
            tail_spread=0.66 + 0.18 * lift,
        )
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, _blink_pulse(t, (1.75, 3.50)))
        for s, side in ((1, "left"), (-1, "right")):
            g = g1 if s > 0 else g2
            _apply_spread_wing(
                p, s, side,
                sh_roll=SOAR_BASE_WING["sh_roll"] + g * 4.8,
                sh_yaw=SOAR_BASE_WING["sh_yaw"] - abs(g) * 1.4,
                sh_pitch=SOAR_BASE_WING["sh_pitch"] + g * 2.0,
                el_roll=SOAR_BASE_WING["el_roll"] + g * 2.6,
                el_yaw=SOAR_BASE_WING["el_yaw"] - max(0.0, -g) * 2.2,
                ha_roll=SOAR_BASE_WING["ha_roll"] + g * 4.0,
                ha_pitch=SOAR_BASE_WING["ha_pitch"] + g * 1.6,
                tip_roll=SOAR_BASE_WING["tip_roll"] + g * 5.8,
                tip_yaw=SOAR_BASE_WING["tip_yaw"] + max(0.0, g) * 2.5,
                alula_pitch=SOAR_BASE_WING["alula_pitch"] + max(0.0, g) * 4.0,
                alula_roll=SOAR_BASE_WING["alula_roll"] + max(0.0, g) * 2.5,
            )
        return p

    return clip(L, pose, steps=48, loop=True)


def make_bank(direction):
    """2.0 s circling thermal bank ('left' = -18 deg, 'right' = +18 deg): classic vulture kettle circling!
    Inside wing tucks gently, outside plank wing stretches for lift, tail twists as rudder, head stays level scanning down."""
    L = 2.0
    bank_deg = -18.0 if direction == "left" else 18.0

    def pose(t):
        p = {}
        th = 2.0 * math.pi * (t / L)
        g1 = math.sin(th) * 0.70 + math.sin(th * 2.0) * 0.30
        g2 = math.sin(th) * 0.70 - math.sin(th * 2.0) * 0.30
        b_norm = bank_deg / 35.0
        look_into = 18.0 if direction == "left" else -18.0
        _set_flight_base(
            p,
            body_pitch_extra=0.5 + math.sin(th) * 1.4,
            body_roll=bank_deg + g1 * 1.6,
            body_y=math.sin(th) * 1.1,
            head_yaw=look_into + math.sin(th) * 3.5,
            head_pitch=16.0,
            tail_pitch=-5.0 + math.sin(th) * 2.0,
            tail_yaw=b_norm * 13.0 + g1 * 2.8,
            tail_roll=-bank_deg * 0.54 - g1 * 3.5,
            tail_spread=0.78 + 0.12 * math.sin(th),
        )
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, _blink_pulse(t, (1.15,)))
        for s, side in ((1, "left"), (-1, "right")):
            g = g1 if s > 0 else g2
            inside = 1.0 if (s * bank_deg < 0.0) else 0.0
            outside = 1.0 - inside
            _apply_spread_wing(
                p, s, side,
                sh_roll=12.5 + g * 2.2 + outside * 3.0 - inside * 2.0,
                sh_yaw=-2.5 - inside * 3.0 + outside * 1.5,
                sh_pitch=3.5 + outside * 1.5,
                el_roll=3.5 + g * 1.6 - inside * 2.8,
                el_yaw=-2.5 - inside * 4.5,
                ha_roll=6.5 + g * 2.2 + outside * 2.0,
                ha_yaw=-inside * 3.0,
                ha_pitch=2.5,
                tip_roll=12.5 + g * 3.2 + outside * 2.5,
                tip_yaw=5.5 + outside * 2.0 - inside * 2.0,
                alula_pitch=7.0 + outside * 3.0,
                alula_roll=4.5,
            )
        return p

    return clip(L, pose, steps=28, loop=True)


TAKEOFF_SWAP = (0.26, 0.37)
TAKEOFF_OPEN = (0.30, 0.52)


def make_takeoff():
    """1.20 s heavy scavenger launch: athletic crouch coil on perch/ground -> spring leap & BUGS-513 tucked
    folded-to-spread wing unfold -> powerful driving wingbeat ending flush at fly_flap(0)!"""
    L = 1.20

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        if u < 0.26:
            c = ease(u / 0.26)
            hip_y = -2.2 * c
            d_hip, d_knee, d_foot = _solve_vulture_leg(0.0, 0.0, hip_y_shift=hip_y)
            _wings_visibility(p, fold_s=1.0, spread_s=0.0)
            _set(p, "root", pos=[0.0, hip_y, 0.0])
            _set(p, "body", rot=[20.0 * c, 0.0, 0.0])
            _set_ruff(p, pitch=-4.0 * c, puff=1.0)
            _set(p, "neck_1", rot=[6.0 * c, 0.0, 0.0])
            _set(p, "neck_2", rot=[-14.0 * c, 0.0, 0.0])
            _set(p, "head",   rot=[-10.0 * c, 0.0, 0.0])
            _set(p, "jaw", rot=[0.0, 0.0, 0.0])
            _blink_at(p, 0.0)
            _set_tail(p, pitch=-6.0 * c, spread=0.25 * c)
            for s, side in ((1, "left"), (-1, "right")):
                _set(p, f"leg_upper_{side}",  rot=[d_hip, 0.0, 0.0])
                _set(p, f"leg_tarsus_{side}", rot=[d_knee, 0.0, 0.0])
                _set(p, f"leg_foot_{side}",   rot=[d_foot, 0.0, 0.0])
                _set(p, f"wing_fold_{side}",  rot=[-6.0 * c, s * (5.0 * c), -s * (16.0 * c)])
                _set(p, f"wing_fold_tip_{side}", rot=[0.0, 0.0, 0.0])
            return p

        f_air = _smoothstep(0.26, 0.44, u)
        pop = _smoothstep(*TAKEOFF_SWAP, u)
        tucked = 1.0 - _smoothstep(*TAKEOFF_OPEN, u)
        f_end = _smoothstep(0.42, 1.0, u)
        ph_beat = (u - 0.30) / 0.70  # ends at ph=1.0 == fly_flap(0.0)!
        wc = wing_cycle(
            ph_beat, flap_amp=40.0 - 6.0 * f_end, up_fold=28.0, wrist_lead=0.15,
            feather_twist=19.0 - 2.0 * f_end, asymmetry=0.45, body_heave=2.6 - 0.4 * f_end, tip_flex=15.0,
        )
        tuck = _smoothstep(0.32, 0.88, u)
        _set_flight_base(
            p,
            body_pitch_extra=_lerp(-20.0, wc["body_pitch"] * 0.65, f_air),
            body_y=_lerp(-1.0, wc["body_y"], f_air),
            head_pitch=_lerp(2.0, 6.0, f_air),
            leg_tuck=tuck,
            tail_pitch=-wc["body_pitch"] * 0.50 - 2.0,
            tail_spread=_lerp(0.60, 0.42 + wc["power"] * 0.22, f_end),
        )
        _wings_visibility(p, fold_s=1.0 - pop, spread_s=pop)
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, 0.0)
        for s, side in ((1, "left"), (-1, "right")):
            beat = dict(
                sh_roll=wc["shoulder_roll"], sh_yaw=wc["shoulder_yaw"], sh_pitch=wc["shoulder_pitch"],
                el_roll=wc["elbow_roll"], el_yaw=-wc["elbow_fold"] * 0.85,
                ha_roll=wc["wrist_flex"], ha_yaw=wc["elbow_fold"] * 0.30, ha_pitch=wc["wrist_twist"],
                tip_roll=wc["wrist_flex"] * 0.58 + wc["power"] * 9.0, tip_yaw=wc["primary_splay"] * 6.5,
                alula_pitch=wc["power"] * 13.0, alula_roll=wc["power"] * 7.0,
            )
            _apply_spread_wing(p, s, side, **_tuck_blend(beat, tucked))
            _set(p, f"wing_fold_{side}", rot=[-6.0, s * 5.0, -s * 16.0])
            _set(p, f"wing_fold_tip_{side}", rot=[0.0, 0.0, 0.0])
        return p

    return clip(L, pose, steps=36, loop=False)


LAND_FOLD = (0.48, 0.74)
LAND_SWAP = (0.64, 0.82)


def _land_wings(p, u, flare, absorb=0.0):
    k = _smoothstep(*LAND_FOLD, u)
    swap = _smoothstep(*LAND_SWAP, u)
    _wings_visibility(p, fold_s=swap, spread_s=1.0 - swap)
    for s, side in ((1, "left"), (-1, "right")):
        open_pose = dict(
            sh_roll=34.0 * flare, sh_yaw=16.0 * flare, sh_pitch=28.0 * flare,
            el_roll=-8.0 * flare, el_yaw=0.0,
            ha_roll=14.0 * flare, ha_yaw=0.0, ha_pitch=20.0 * flare,
            tip_roll=16.0 * flare, tip_yaw=10.0 * flare,
            alula_pitch=22.0 * flare, alula_roll=12.0 * flare,
        )
        _apply_spread_wing(p, s, side, **_tuck_blend(open_pose, k))
        _set(p, f"wing_fold_{side}", rot=[-4.0 * absorb, 0.0, -s * (10.0 * absorb)])
        _set(p, f"wing_fold_tip_{side}", rot=[0.0, 0.0, 0.0])


def make_land():
    """1.25 s heavy aerodynamic braking flare (matches reference Land!) -> stout grey feet swing forward to
    touch y=0.000 -> cushioned knee absorb & BUGS-513 spread-to-cape fold settling flush to idle(0) / perch_idle(0)!"""
    L = 1.25

    def pose(t):
        p = {}
        u = _clamp(t / L, 0.0, 1.0)
        if u < 0.60:
            f = ease(u / 0.60)
            flare = math.sin(math.pi * min(1.0, u / 0.56))
            # Transition smoothly from horizontal flight (+40 delta) -> upright perched stance (0 delta)
            body_ex = _lerp(0.0, -PERCH_BODY_PITCH + 4.0, f)
            leg_tuck = _lerp(1.0, -0.35, f)
            # Interpolate neck/head smoothly from flight forward tuck -> upright S-neck perch!
            _wings_visibility(p, fold_s=0.0, spread_s=1.0)
            _set(p, "root", pos=[0.0, _lerp(2.0, 0.0, f), 0.0])
            _set(p, "body", rot=[PERCH_BODY_PITCH + body_ex, 0.0, 0.0])
            _set_ruff(p, pitch=_lerp(-9.6, 0.0, f), puff=1.0 + 0.06 * flare)
            _set(p, "neck_1", rot=[_lerp(14.0, 0.0, f), 0.0, 0.0])
            _set(p, "neck_2", rot=[_lerp(-32.0, 0.0, f), 0.0, 0.0])
            _set(p, "head",   rot=[_lerp(-22.0, 0.0, f) + 6.0 * flare, 0.0, 0.0])
            _set(p, "jaw", rot=[0.0, 0.0, 0.0])
            _blink_at(p, 0.0)
            _set_tail(p, pitch=_lerp(-8.0, 0.0, f) + 22.0 * flare, spread=0.82 * flare + 0.15)
            for s, side in ((1, "left"), (-1, "right")):
                _set(p, f"leg_upper_{side}",  rot=[80.0 * leg_tuck, 0.0, s * 3.0 * max(0.0, leg_tuck)])
                _set(p, f"leg_tarsus_{side}", rot=[-10.0 * leg_tuck, 0.0, 0.0])
                _set(p, f"leg_foot_{side}",   rot=[84.0 * max(0.0, leg_tuck), 0.0, 0.0])
            _land_wings(p, u, flare)
            return p

        # Phase 2 (u >= 0.60): Cushioned knee absorb on touchdown -> flush idle(0) / perch_idle(0) settle!
        f2 = (u - 0.60) / 0.40
        absorb = math.sin(math.pi * min(1.0, f2 * 1.35)) * (1.0 - f2)
        hip_y = -1.9 * absorb
        d_hip, d_knee, d_foot = _solve_vulture_leg(0.0, 0.0, hip_y_shift=hip_y)
        _set(p, "root", pos=[0.0, hip_y, 0.0])
        _set(p, "body", rot=[6.0 * absorb, 0.0, 0.0])
        _set_ruff(p, pitch=-2.0 * absorb, puff=1.0 + 0.05 * absorb)
        _set(p, "neck_1", rot=[-2.0 * absorb, 0.0, 0.0])
        _set(p, "neck_2", rot=[-2.0 * absorb, 0.0, 0.0])
        _set(p, "head",   rot=[-2.0 * absorb, 0.0, 0.0])
        _set(p, "jaw", rot=[0.0, 0.0, 0.0])
        _blink_at(p, _blink_pulse(t, (1.08,)))
        _set_tail(p, pitch=-7.0 * absorb, spread=0.35 * (1.0 - ease(f2)))
        for s, side in ((1, "left"), (-1, "right")):
            _set(p, f"leg_upper_{side}",  rot=[d_hip, 0.0, 0.0])
            _set(p, f"leg_tarsus_{side}", rot=[d_knee, 0.0, 0.0])
            _set(p, f"leg_foot_{side}",   rot=[d_foot, 0.0, 0.0])
        _land_wings(p, u, 0.0, absorb)
        return p

    return clip(L, pose, steps=38, loop=False)


# ======================================================================================================================
# BODY PLAN & CARCASS EXPORT
# ======================================================================================================================
def build_body_plan(bones):
    """Builds authoritative body_plans/vulture.json (flier family + Motion Studio Phase 2 gaits)."""
    bone_map = {b["name"]: b["name"] for b in bones}
    return {
        "_note": "African Savanna Vulture (antcolonies:vulture) — flier family + gaits, exported by tools/vulture_anims.py",
        "model": "vulture",
        "family": "flier",
        "root": "root",
        "forebody": "body",
        "chain": ["head", "neck_2", "neck_1", "body", "tail_base", "tail_c"],
        "legs": {
            "l1": ["leg_upper_left", "leg_tarsus_left", "leg_foot_left"],
            "r1": ["leg_upper_right", "leg_tarsus_right", "leg_foot_right"],
        },
        "wings": {
            "l": ["wing_upper_left", "wing_fore_left", "wing_hand_left", "wing_tips_left"],
            "r": ["wing_upper_right", "wing_fore_right", "wing_hand_right", "wing_tips_right"],
        },
        "head": {
            "bone": "head",
            "jaws": ["jaw"],
            "lids": ["lid_left", "lid_right"],
        },
        "head_player": ["head", "jaw", "lid_left", "lid_right"],
        # Motion Studio Phase 2 ground locomotion gaits (clip_check.py vulture --gait-changes --write fills `change`!)
        "gaits": {
            "order": ["walk", "hop_run"],
            "walk":    {"from": 0.0,  "min": 0.5, "max": 1.6},
            "hop_run": {"from": 15.0, "min": 0.6, "max": 1.8},
        },
        "bones": bone_map,
        "checks": {
            "px": round(vm.MODEL_SCALE / 16.0, 7),  # 0.0390625 blocks/px (MODEL_SCALE = 0.625)
            "blend": 8,  # Smooth 0.40s SteadyController blend for 3.10b plank-wing transitions!
            "air": [
                "takeoff", "fly_climb", "fly_flap", "soar_glide",
                "bank_left", "bank_right", "land", "death_air",
            ],
            "perch": ["perch_*", "sun_bask"],
            "perch_bar": {"y": 0.0, "r": 1.8, "z": -0.45},
            "wing_wave": ["fly_flap", "fly_climb"],
            "wing_tuck_ok": [
                "perch_*", "idle", "walk", "hop_run", "peck_feed",
                "threaten_in", "threaten", "threaten_out", "sun_bask",
                "takeoff", "land", "death", "death_air",
            ],
            "tuck_ok": [
                "takeoff", "fly_climb", "fly_flap", "soar_glide",
                "bank_left", "bank_right", "land", "death", "death_air",
            ],
            "feet_free": ["hop_run", "death"],
            "feet_parts": ["foot"],
            "body_bones": ["body", "neck_1", "neck_2"],
            "jaw": {"bone": "jaw", "flag_below": -0.5},
            "walks": {
                "walk":    round(WALK_SPEED_PX_S, 3),
                "hop_run": round(HOP_SPEED_PX_S, 3),
            },
            "switches": [
                # Ground & perch ambient / carcass transitions
                ["idle", "walk"], ["walk", "idle"],
                ["idle", "hop_run"], ["hop_run", "idle"],
                ["idle", "peck_feed"], ["peck_feed", "idle"], ["peck_feed", "peck_feed"],
                ["idle", "perch_idle"], ["perch_idle", "idle"],
                ["perch_idle", "sun_bask"], ["sun_bask", "perch_idle"],
                # Spread-wing carcass standoff (pop-free BUGS-513 unfold/fold!)
                ["idle", "threaten_in"], ["threaten_in", "threaten"],
                ["threaten", "threaten_out"], ["threaten_out", "idle"],
                ["peck_feed", "threaten_in"], ["threaten_out", "peck_feed"],
                ["threaten_out", "hop_run"], ["threaten_out", "takeoff"],
                # Launch, thermal soaring, circling banks & landing
                ["idle", "takeoff"], ["perch_idle", "takeoff"], ["peck_feed", "takeoff"],
                ["takeoff", "fly_flap"], ["takeoff", "fly_climb"],
                ["fly_climb", "fly_flap"], ["fly_flap", "fly_climb"],
                ["fly_climb", "soar_glide"], ["soar_glide", "fly_climb"],
                ["fly_flap", "soar_glide"], ["soar_glide", "fly_flap"],
                ["soar_glide", "bank_left"], ["bank_left", "soar_glide"],
                ["soar_glide", "bank_right"], ["bank_right", "soar_glide"],
                ["fly_flap", "bank_left"], ["fly_flap", "bank_right"],
                ["fly_climb", "bank_left"], ["fly_climb", "bank_right"],
                ["soar_glide", "land"], ["fly_flap", "land"], ["fly_climb", "land"],
                ["bank_left", "land"], ["bank_right", "land"],
                ["land", "idle"], ["land", "perch_idle"],
                # Death from ground/perch (folded) or mid-air (spread limp tumble!)
                ["idle", "death"], ["perch_idle", "death"], ["peck_feed", "death"],
                ["fly_flap", "death_air"], ["fly_climb", "death_air"], ["soar_glide", "death_air"],
            ],
        },
    }


def _carcass_clip(death_clip):
    bones_out = {}
    for bn, chs in death_clip.get("bones", {}).items():
        b_out = {}
        for ch, ks in chs.items():
            last_k = max(ks.keys(), key=float)
            b_out[ch] = list(ks[last_k])
        if b_out:
            bones_out[bn] = b_out
    return {
        "format_version": "1.8.0",
        "animations": {
            "carcass": {
                "loop": True,
                "animation_length": 0.05,
                "bones": bones_out,
            }
        },
    }


def build_all_clips():
    return {
        "idle":         make_idle(),
        "perch_idle":   make_perch_idle(),
        "walk":         make_walk(),
        "hop_run":      make_hop_run(),
        "peck_feed":    make_peck_feed(),
        "threaten_in":  make_threaten_in(),
        "threaten":     make_threaten(),
        "threaten_out": make_threaten_out(),
        "sun_bask":     make_sun_bask(),
        "takeoff":      make_takeoff(),
        "fly_climb":    make_fly_climb(),
        "fly_flap":     make_fly_flap(),
        "soar_glide":   make_soar_glide(),
        "bank_left":    make_bank("left"),
        "bank_right":   make_bank("right"),
        "land":         make_land(),
        "death":        make_death(),
        "death_air":    make_death_air(),
    }


def register_plan_index(name="vulture", mod="savanna"):
    idx_path = Path(body_plan.index_path(mod))
    data = json.loads(idx_path.read_text(encoding="utf-8"))
    if name not in data["plans"]:
        data["plans"].append(name)
        idx_path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8", newline="\n")
        print(f"Registered {name} in {idx_path.relative_to(HERE.parent)}")


def export_all():
    bones = vm.build_bones()
    clips = build_all_clips()
    plan = build_body_plan(bones)
    anim_data = animations(clips)
    carcass_data = _carcass_clip(clips["death"])

    write_assets({
        "animations/entity/vulture.animation.json": anim_data,
        "animations/entity/vulture_carcass.animation.json": carcass_data,
    }, mod="savanna", faces=True)

    # Preserve any gait `change` timings if body_plans/vulture.json already exists
    existing_path = Path(body_plan.plan_path("vulture"))
    if existing_path.exists():
        old = json.loads(existing_path.read_text(encoding="utf-8"))
        for gname in plan["gaits"]["order"]:
            old_ch = old.get("gaits", {}).get(gname, {}).get("change")
            if old_ch:
                plan["gaits"][gname]["change"] = old_ch

    body_plan.write_plan("vulture", plan)
    register_plan_index("vulture", mod="savanna")

    print(f"\n--- African Savanna Vulture Game Clip Suite ({len(clips)} clips + carcass) ---")
    for name, c in clips.items():
        loop_s = str(c.get("loop", False))
        spd = ""
        if name == "walk":
            spd = f"  v={WALK_SPEED_PX_S:6.2f} px/s ({WALK_SPEED_PX_S * vm.MODEL_SCALE / 16.0:.2f} b/s)"
        elif name == "hop_run":
            spd = f"  v={HOP_SPEED_PX_S:6.2f} px/s ({HOP_SPEED_PX_S * vm.MODEL_SCALE / 16.0:.2f} b/s)"
        print(f"  {name:14s}  len={c['animation_length']:4.2f}s  loop={loop_s:18s}{spd}")


if __name__ == "__main__":
    export_all()
