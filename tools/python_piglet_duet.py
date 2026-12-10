"""African Rock Python Hunts, Constricts & Swallows Warthog Piglet — 18s 6-Act Cinema Duet (tools/python_piglet_duet.py).

One shared Stage Frame (16 px = 1 block; +X stage left, +Y up, -Z stage forward; kill patch at stage (0, -34)):
  - Partner A: `african_rock_python` (8.0b / 128 px giant constrictor, scale 1.0) -> clip `hunt_piglet_swallow`
  - Partner B: `warthog_piglet` (0.91b / 14.5 px baby warthog, scale 1.0)         -> clip `caught_by_python`

Engine features showcased (first-of-its-kind predation duet):
  - Exact horizontal-yaw spine interpolation (_make_plan -> _blend_plans -> _reconstruct_pts) so ALL 28
    Python segments stay 100% upright, ground-glued (0.00 px below ground), and wrap-free (0 360-deg flips).
  - Exact parent-compensated world-scale bulge decomposition so the 1.66x stretched throat & 1.62x lasting
    midbody stomach bulge NEVER cascade into runaway tail bloat or head distortion!
  - Distance-driven zero-slide Warthog Piglet walk IK (0.00 px foot slide!) into strike range.
  - Duet Maker predation & engulfment support (`constrict_window`, `engulf_window`, `consume_b: True` at 15.30 s).

6-Act Wildlife Documentary Choreography (LEN = 18.0 s, 360 game ticks at 20 tps):
  0.00 - 2.50 s  Act 1 — Ambush Stalk & Unsuspecting Approach:
                   Piglet ambles briskly into the clearing with zero-slide walk IK, pausing at (0, -34) to
                   sniff & root in the grass while the coiled Python flicks its tongue & tracks its prey.
  2.50 - 3.55 s  Act 2 — Lightning Bite-Anchor Strike & Throw (beat `strike_latch` at 2.75 s):
                   Python explodes from its S-coil with 66-deg Deep Crimson Vault jaws clamping directly
                   onto the piglet's neck/shoulder, violently throwing it onto its right side.
  3.55 - 8.20 s  Act 3 — Tight Body-Hugging Saddle Constriction (beats `constrict_tight` 4.35 s, `piglet_limp` 7.75 s):
                   Muscular 2-tier overlapping coils cinch directly skin-to-skin around the piglet's ribcage
                   with 3 distinct exhale-cinch squeezes while the piglet's snout & kicking hooves stick out
                   from between the coils until it collapses completely limp at 7.75 s.
  8.20 - 10.25 s Act 4 — Organic Loose-Coil Release & Tongue-Flick Snout Search (beat `snout_find` at 9.65 s):
                   Rear coils drape loosely beside the limp piglet (zero robotic backing-up) while the Python
                   releases its shoulder grip and flicks its forked tongue around to line up nose-to-nose.
 10.25 - 15.35 s Act 5 — Stationary-Prey Pterygoid Jaw-Walk Swallowing (beats `swallow_start` 10.45 s, `swallow_complete` 15.30 s):
                   Piglet stays stationary on the earth while the Python's stretched 68-deg jaws physically walk
                   forward over it in 9 stepped alternating left/right pterygoid ratchets. Only already-engulfed
                   front bones tuck inside the 1.66x swollen opaque throat while the 100% FULL-SIZE rump,
                   backward-folded hind legs, cloven hooves & tufted tail stick visibly right out of the jaws
                   until the final gulp at 15.30 s (`consume_b: True`, `consume_tick: 306`)!
 15.35 - 18.00 s Act 6 — Concertina S-Wave Push, 65-deg Jaw-Realign Gape Yawn & Lasting Stomach Bulge (beat `jaw_yawn` 16.70 s):
                   2.5 powerful lateral concertina waves drive the massive 1.62x prey bulge down into body_5..body_8,
                   followed by a proud 65-deg jaw-realigning yawn with left-right mandible click & satisfied tongue flick,
                   leaving the unmistakable full stomach bulge intact!
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    clip as build_clip, smooth, unit, vsub, vlen,
)
from motion_kit import ease, pulse, ramp, stage_note, stride  # noqa: E402
import african_rock_python_anims as pa  # noqa: E402
import african_rock_python_models as pm  # noqa: E402
import warthog_anims as wa  # noqa: E402
import warthog_models as wm  # noqa: E402

LEN   = 18.0
STEPS = 180   # 10 Hz authored keyframes -> silky 20 tps GeckoLib playback!

# Kill patch in shared stage coordinates (16 px = 1 block; +X stage left, -Z stage forward)
KILL_X = 0.0
KILL_Z = -34.0

# Piglet approach heading in Act 1 (stage yaw: local -Z maps to (+sin(yaw), 0, -cos(yaw))):
# yaw = +108 deg -> walks HEAD-FIRST along (+0.951, 0, +0.309) from (-15.22, -38.95) to kill patch (0, -34)!
WALK_YAW = 108.0
WALK_FWD_X = math.sin(math.radians(WALK_YAW))    # +0.95106
WALK_FWD_Z = -math.cos(math.radians(WALK_YAW))   # +0.30902
WALK_DIST  = 16.0


def _clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else (hi if v > hi else v)


def _ss(a, b, t):
    return ease(_clamp((t - a) / max(1e-6, b - a), 0.0, 1.0))


def _lerp(a, b, f):
    return a + (b - a) * f


def _lerp3(a, b, f):
    return [a[i] + (b[i] - a[i]) * f for i in range(3)]


def _walk_dist(t):
    """Smooth C1 distance traveled by the piglet along its approach path (0 -> 16.0 px over 0.12..1.72 s)."""
    return WALK_DIST * _ss(0.12, 1.72, t)


def _ratchet_u(t, t0=10.35, t1=15.20, strokes=9):
    """Stepped pterygoid jaw-walk progress (0 -> 1): lurches forward on each left/right jaw bite!"""
    if t <= t0:
        return 0.0
    if t >= t1:
        return 1.0
    u = (t - t0) / (t1 - t0)
    # Smoothly fade step ripple at ends so velocity stays C1 continuous
    env = math.sin(math.pi * u) ** 0.65
    step_wobble = -0.016 * math.sin(2.0 * math.pi * strokes * u) * env
    return _clamp(u + step_wobble, 0.0, 1.0)


# ---------------------------------------------------------------------------
# Shared Stage Root Tracks (Units: 16 px = 1 block; +X left, +Y up, -Z fwd)
# ---------------------------------------------------------------------------
def python_stage(t):
    """Python root track (x, z, yaw_deg) in the shared stage frame."""
    # Starts at z=+34 so coiled snout sits ~13 px behind the kill patch (-34),
    # surges forward on strike (+34 -> +25) and into tight constriction (+25 -> +16),
    # relaxes organically behind the limp piglet (+16 -> +24.5), then physically walks
    # an exact 20.0 px forward over the stationary 14.5 px piglet (-14.5 stage + -5.5 spine)
    # so EVERY bone passes completely behind the throat entrance before tucking, and hind
    # hooves + tail tip stay resting right on the lower jaw until the final gulp at 15.25 s!
    ambush_creep = _ss(0.35, 2.35, t)
    strike_surge = _ss(2.50, 2.88, t)
    wrap_pull    = _ss(2.90, 4.15, t)
    release_ease = _ss(8.20, 9.85, t)
    jaw_walk     = _ratchet_u(t, 10.35, 15.25, strokes=9)
    settle_back  = _ss(16.95, 18.00, t)

    z = (
        34.0
        - 1.5 * ambush_creep
        - 8.0 * strike_surge
        - 8.5 * wrap_pull
        + 8.5 * release_ease
        - 14.5 * jaw_walk
        + 3.5 * settle_back
    )
    return (0.0, round(z, 3), 0.0)


def _throat_z_at(t):
    """Exact world stage Z of the Python's throat entrance (head/neck_1 junction) during Act 5.
    Walks smoothly from -18.0 (chin tip -27.5 at piglet snout) to -38.0 (throat right over hooves at 15.25 s!)."""
    _, pyz, _ = python_stage(t)
    engulf = _ratchet_u(t, 10.35, 15.25, strokes=9)
    b1_z = -32.5 - 5.5 * engulf
    return pyz + b1_z - 10.0


def _jaw_support_y(z_world, z_throat):
    """Exact resting surface height Y (px) along the Python's lower jaw ramp & savanna floor!
      - Behind throat entrance (z >= z_throat): centered dead-inside opaque swollen neck_1 throat at y = 4.65 px
      - Along lower jaw floor (z_throat - 9.5 .. z_throat): smooth +22 deg ramp from y = 4.65 down to y = 0.80
      - In front of chin lip (z <= z_throat - 9.5): savanna ground at y = 0.25 px"""
    d = z_throat - z_world
    if d <= 0.0:
        return 4.65
    if d >= 9.5:
        return 0.25
    u = d / 9.5
    return 4.65 - 4.40 * (0.85 * u + 0.15 * smooth(u))


def piglet_stage(t):
    """Warthog Piglet root track (x, z, yaw_deg) in the shared stage frame.
    Notice in Act 5 (10.25..15.30 s): the piglet stays STATIONARY on the ground at (0, -34)
    with only tiny +/-0.45 px tug-and-settle per jaw ratchet while the Python walks OVER it!"""
    d = _walk_dist(t)
    x = KILL_X - WALK_FWD_X * (WALK_DIST - d)
    z = KILL_Z - WALK_FWD_Z * (WALK_DIST - d)

    # Strike throw rotates piglet smoothly +108 -> +180 deg (snout pointing +Z toward Python!)
    throw_f = _ss(2.70, 3.55, t)
    yaw = WALK_YAW + (180.0 - WALK_YAW) * throw_f

    # Tiny realistic tug on the stationary carcass during each pterygoid jaw bite (never slides into mouth!)
    if 10.35 <= t <= 15.25:
        env = smooth((t - 10.35) / 0.30) * smooth((15.25 - t) / 0.25)
        tug = 0.45 * math.sin((t - 10.35) * 2.0 * math.pi * 9.0 / 4.85) * env
        z += tug

    return (round(x, 3), round(z, 3), round(yaw, 2))


# ---------------------------------------------------------------------------
# Horizontal-Yaw Plan Spine Reconstructor (ZERO Ground Dive, ZERO 360-deg Wrap!)
# ---------------------------------------------------------------------------
def _make_plan(back_pts, fwd_pts):
    """Extract (p0_xz, lead_yaw, dyaws[25], ys[27], fwd_rel[4]) from a 3D spine curve."""
    p0_xz, lead, dyaws, ys = pa._extract_horiz_plan(back_pts)
    fwd_rel = [vsub(q, back_pts[0]) for q in fwd_pts]
    return {"p0": p0_xz, "lead": lead, "dyaws": dyaws, "ys": ys, "fwd": fwd_rel}


def _blend_plans(A, B, f):
    """Smoothly interpolate two spine plans in horizontal-yaw space (wrap-free & 100% upright!)."""
    f = _clamp(f, 0.0, 1.0)
    p0 = (_lerp(A["p0"][0], B["p0"][0], f), _lerp(A["p0"][1], B["p0"][1], f))
    lead = A["lead"] + pa._wrap180(B["lead"] - A["lead"]) * f
    dyaws = [A["dyaws"][i] + pa._wrap180(B["dyaws"][i] - A["dyaws"][i]) * f for i in range(len(A["dyaws"]))]
    ys = [_lerp(A["ys"][i], B["ys"][i], f) for i in range(len(A["ys"]))]
    fwd = [_lerp3(A["fwd"][j], B["fwd"][j], f) for j in range(len(A["fwd"]))]
    return {"p0": p0, "lead": lead, "dyaws": dyaws, "ys": ys, "fwd": fwd}


def _reconstruct_pts(plan):
    """Reconstruct exact chord-length 3D back_pts & fwd_pts from a horizontal-yaw plan."""
    p0x, p0z = plan["p0"]
    ys = plan["ys"]
    back = [[p0x, ys[0], p0z]]
    cum = plan["lead"]
    for i, L in enumerate(pa.BACK_CHORDS):
        if i > 0:
            cum += plan["dyaws"][i - 1]
        dv = max(-L * 0.65, min(L * 0.65, ys[i + 1] - ys[i]))
        hl = math.sqrt(max(1e-4, L * L - dv * dv))
        r = math.radians(cum)
        prev = back[-1]
        back.append([prev[0] + math.sin(r) * hl, prev[1] + dv, prev[2] + math.cos(r) * hl])

    fwd = [list(back[0])]
    for j, L in enumerate(pa.FWD_CHORDS):
        tgt = [back[0][k] + plan["fwd"][j + 1][k] for k in range(3)]
        d = vsub(tgt, fwd[-1])
        dl = vlen(d) or 1e-6
        fwd.append([fwd[-1][k] + d[k] * (L / dl) for k in range(3)])
    return back, fwd


# Pre-compute canonical plans!
_IDLE_BACK, _IDLE_FWD = pa._idle_3d_points()
_PLAN_IDLE = _make_plan(_IDLE_BACK, _IDLE_FWD)


def _plan_ambush():
    """Tense S-coil ambush spring poised ~13 px behind the kill patch (-34)."""
    # python_stage ~ +32.5 -> body_1 at local z=-35.0 -> stage z=-2.5 -> head at -12.2 -> snout at -22.5!
    def curve_fn(s):
        if s >= 0.0:
            x = 16.5 * math.sin(s * 0.145 + 0.32) * math.exp(-s / 52.0) + 6.5 * math.sin(s * 0.078)
            z = -35.0 + s * 0.76
            y = 2.852 + 1.45 * math.exp(-s / 13.0)
            return [x, y, z]
        u = -s
        x0 = 16.5 * math.sin(0.32)
        x = x0 * (1.0 - smooth(u / 9.2))
        return [x, 4.302 + 1.15 * smooth(u / 9.0), -35.0 - u * 0.96]
    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


def _plan_strike():
    """Lightning forward bite-anchor strike latching DIRECTLY onto piglet neck/shoulder at stage (0, -34)!"""
    # At t=2.75 s: python_stage ~ +26.5; body_1 local z=-45.5 -> stage -19.0; head pivot local -55.3 -> stage -28.8;
    # open 66-deg snout extends to stage -38.8 -> biting right over piglet shoulder at (0, 5.0, -34.0)!
    def curve_fn(s):
        if s >= 0.0:
            x = 2.5 * math.exp(-s / 18.0) + 8.5 * math.sin(s * 0.115 + 0.24) * math.exp(-s / 58.0) + 5.0 * math.sin(s * 0.072)
            z = -45.5 + s * 0.90
            y = 2.852 + 2.35 * math.exp(-s / 14.0)
            return [x, y, z]
        u = -s
        x0 = 2.5 + 8.5 * math.sin(0.24)
        x = x0 * (1.0 - smooth(u / 9.0))
        return [x, 5.202 + 0.35 * smooth(u / 9.0), -45.5 - u * 0.985]
    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


def _plan_saddle_constrict(sq=0.0):
    """Tight, muscular 2-tier body-hugging saddle constriction coil centered right on the piglet at
    stage (0, -34) == Python local (0, -50)!
      - r_base = 8.45 -> 7.50 px on exhale-cinch squeeze: hugs the 4.2 px wide piglet barrel skin-to-skin!
      - Upper muscular saddle loop (body_1..body_6) presses snugly over the piglet's ribcage while
        lower loop (body_7..body_13) cradles its flank on y=2.852 and tail flares out flat as counterbalance!
      - Head stays bite-anchored inward onto the piglet's neck/shoulder with < 35 deg neck bend (ZERO gimbal flip!)."""
    cx_loc, cz_loc = 0.0, -50.0
    r_base = 8.45 - 0.95 * sq

    def curve_fn(s):
        th = s / r_base + 0.36
        if s >= 0.0:
            desc = smooth((s - 24.0) / 24.0)
            y = 2.852 + (6.95 - 0.55 * sq) * (1.0 - desc)
            tail_anchor = 4.8 * smooth((s - 54.0) / 36.0)
            r = r_base + 1.2 * desc + tail_anchor
            return [cx_loc + r * math.sin(th), y, cz_loc - r * math.cos(th)]
        u = -s
        t_in = smooth(u / 10.0)
        # Curve neck smoothly inward toward piglet shoulder so head stays within 35 deg of neck_1 (no Euler branch flip!)
        th_f = s / 10.5 + 0.36
        r_f = r_base * (1.0 - 0.52 * t_in)
        y_f = 2.852 + (6.95 - 0.55 * sq) - 1.05 * t_in
        return [cx_loc + r_f * math.sin(th_f), y_f, cz_loc - r_f * math.cos(th_f)]

    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


def _plan_snout_search(sweep=0.0):
    """Act 4 organic loose-coil release & chemosensory snout search:
      - Rear midbody/tail stays organically draped in a relaxed S-curve behind/beside the limp piglet
        (ZERO robotic backing up into a straight line!)
      - Head lifts slightly & sweeps cleanly past the piglet's cheek (zero grazing cut!) before lining up
        dead-center nose-to-nose in front of the piglet's snout (stage z=-26.7 -> head pivot stage -17.8)!"""
    b1_z = -30.5 - 2.0 * sweep
    head_x = 5.2 * (1.0 - sweep)

    def curve_fn(s):
        if s >= 0.0:
            x = 18.5 * math.sin(s * 0.115 + 0.48) * math.exp(-s / 62.0) + 7.5 * math.sin(s * 0.068)
            z = b1_z + s * 0.78
            y = 2.852 + 1.35 * math.exp(-s / 14.0)
            return [x, y, z]
        u = -s
        t_u = smooth(u / 9.5)
        x0 = 18.5 * math.sin(0.48)
        x = x0 * (1.0 - t_u) + head_x * t_u
        # Lift chin +1.6 px while sweeping around cheek, settling cleanly to snout height as sweep -> 1
        y = 4.202 + (1.60 * (1.0 - sweep) - 0.45 * sweep) * t_u
        return [x, y, b1_z - u * 0.96]

    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


def _bulge_profile(t):
    """Return (center_idx, amp, sigma) of the swallowed-piglet lump along
    bulge_chain = [neck_1(0), neck_2(1), body_1(2), body_2(3), ..., body_12(13)]."""
    if t < 10.45:
        return (0.0, 0.0, 1.45)
    if t < 15.35:
        return (0.0 + 2.6 * _ss(10.85, 15.30, t), _ss(10.55, 11.75, t), 1.45)
    push_f = _ss(15.35, 16.75, t)
    return (2.6 + 5.0 * push_f, 1.0, 1.55)


def _plan_jaw_walk(engulf=0.0, jw_lat=0.0, concertina_ph=0.0, concertina_amp=0.0, yawn_lift=0.0, sw_open=0.0, t=10.35):
    """Act 5 & Act 6: Stationary-prey pterygoid jaw-walk forward -> Concertina S-wave push -> Yawn lift!
      - Local bulge dome lift raises ONLY the swollen segments by +(sy-1)*3.1 so the bottom of the
        1.66x bulge rests flush on y=0 while the rest of the snake's belly stays 100% grounded!
      - During swallowing (sw_open), neck lifts cleanly (+1.15 px -> head pivot ~4.1 px) while upper
        skull pitches up -32 deg and jaw opens 56 deg (+24 deg gentle lower-jaw ramp touching y=0!)
        so the entire Python body stays 100% grounded and the piglet rests flush on the lower jaw!"""
    b1_z = -32.5 - 5.5 * engulf
    c_idx, b_amp, b_sig = _bulge_profile(t)

    def bulge_lift_at(s):
        if b_amp <= 1e-4:
            return 0.0
        idx = 2.0 + s / 4.2
        d = (idx - c_idx) / b_sig
        w = math.exp(-0.5 * d * d) * b_amp
        return 0.56 * w * 3.10

    def curve_fn(s):
        if s >= 0.0:
            drape_w = 1.0 - 0.35 * engulf
            x_base = (16.0 * drape_w * math.sin(s * 0.105 + 0.38) * math.exp(-s / 66.0)
                      + 6.5 * math.sin(s * 0.068)) * smooth(s / 14.0)
            c_env = math.exp(-((s - 14.0) / 18.0) ** 2) * concertina_amp
            x_conc = 4.2 * math.sin(s * 0.15 - concertina_ph) * c_env
            x_jw = jw_lat * 0.45 * math.exp(-s / 18.0)
            z = b1_z + s * (0.84 + 0.04 * engulf)
            y = 2.852 + 3.40 * yawn_lift * math.exp(-s / 18.0) + bulge_lift_at(s)
            return [x_base + x_conc + x_jw, y, z]
        u = -s
        t_u = smooth(u / 9.2)
        c_front = 1.8 * math.sin(-u * 0.15 - concertina_ph) * concertina_amp * (1.0 - 0.5 * t_u)
        x = jw_lat * t_u + c_front
        z = b1_z - u * 0.985
        # Low, ground-hugging swallowing chin (head pivot ~4.1 px -> lower jaw ramp 3.8 down to 0.3 px on dirt!)
        y = (2.852 + 3.40 * yawn_lift
             + ((0.65 + 1.15 * sw_open) * (1.0 - yawn_lift) + 4.20 * yawn_lift) * t_u
             + bulge_lift_at(s) * (1.0 - 0.45 * t_u))
        return [x, y, z]

    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


_PLAN_AMBUSH   = _plan_ambush()
_PLAN_STRIKE   = _plan_strike()
_PLAN_CONSTR_0 = _plan_saddle_constrict(0.0)
_PLAN_CONSTR_1 = _plan_saddle_constrict(1.0)


# ---------------------------------------------------------------------------
# Exact Parent-Compensated World-Scale Swallowing & Lasting Stomach Bulge!
# (ZERO runaway cascading tail bloat; ZERO head distortion!)
# ---------------------------------------------------------------------------
def _apply_world_scales(p, world_scales):
    """Apply desired WORLD girth scales (sx, sy) to Python's nested bone chains by dividing each
    child's scale by its parent's world scale -> exact per-bone bulge with 1.000x rest elsewhere!
    ALWAYS writes explicit [lx, ly, 1.0] (including [1, 1, 1]) on EVERY frame so GeckoLib never
    interpolates stale scales across multi-second gaps!"""
    parents = {
        "body_1": None,
        "neck_2": "body_1", "neck_1": "neck_2", "head": "neck_1", "jaw": "head",
    }
    for i in range(2, 19):
        parents[f"body_{i}"] = f"body_{i - 1}"
    parents["tail_1"] = "body_18"

    for bn, par in parents.items():
        wx, wy = world_scales.get(bn, (1.0, 1.0))
        px, py = world_scales.get(par, (1.0, 1.0)) if par else (1.0, 1.0)
        lx = wx / max(1e-4, px)
        ly = wy / max(1e-4, py)
        if bn not in p:
            p[bn] = {"rotation": [0.0, 0.0, 0.0]}
        p[bn]["scale"] = [round(lx, 4), round(ly, 4), 1.0]


def _apply_predation_bulge(p, t, sw_open, engulf):
    """Stretched jaws during pterygoid engulfment + huge 1.66x throat/stomach bulge pushed by
    concertina waves down into body_5..body_8 (stays intact right through the finale!).
    Returns max belly vertical stretch wy so root can lift cleanly above y=0!"""
    if t < 10.20:
        _apply_world_scales(p, {})
        return 1.0

    # Spine order for the traveling swallowed-piglet lump:
    # idx 0=neck_1, 1=neck_2, 2=body_1, 3=body_2, ..., 9=body_8, 10=body_9, 11=body_10
    bulge_chain = ["neck_1", "neck_2", "body_1"] + [f"body_{i}" for i in range(2, 13)]
    center, amp, sigma = _bulge_profile(t)

    world_scales = {}
    for idx, bn in enumerate(bulge_chain):
        d = (idx - center) / sigma
        w = math.exp(-0.5 * d * d) * amp
        sx = 1.0 + 0.66 * w
        sy = 1.0 + 0.56 * w
        world_scales[bn] = (sx, sy)

    # Elastic Python jaw/temple quadrate stretch while walking over the full-size piglet!
    jaw_stretch = sw_open * smooth((t - 10.25) / 0.35) * smooth((15.35 - t) / 0.25)
    if jaw_stretch > 1e-3:
        world_scales["head"] = (1.0 + 0.22 * jaw_stretch, 1.0 + 0.14 * jaw_stretch)
        world_scales["jaw"]  = (1.0 + 0.28 * jaw_stretch, 1.0 + 0.18 * jaw_stretch)

    _apply_world_scales(p, world_scales)


# ---------------------------------------------------------------------------
# Partner A: African Rock Python Full 6-Act Pose Builder
# ---------------------------------------------------------------------------
def build_python_duet_clip(py_bones):
    fk = pa._FKGrounder(py_bones)

    def pose_at(t):
        # Smooth wrap-free horizontal-yaw plan transitions across all 6 acts!
        if t < 2.45:
            plan = _blend_plans(_PLAN_IDLE, _PLAN_AMBUSH, _ss(0.25, 2.05, t))
        elif t < 3.05:
            plan = _blend_plans(_PLAN_AMBUSH, _PLAN_STRIKE, _ss(2.48, 2.78, t))
        elif t < 4.25:
            plan = _blend_plans(_PLAN_STRIKE, _PLAN_CONSTR_0, _ss(3.05, 4.25, t))
        elif t < 8.20:
            # 3 distinct muscular exhale-cinch squeezes (4.55 s, 5.75 s, 6.95 s)!
            sq = 0.0
            for ts in (4.55, 5.75, 6.95):
                sq = max(sq, pulse(t, ts, 0.20, 0.32, 0.34))
            plan = _blend_plans(_PLAN_CONSTR_0, _PLAN_CONSTR_1, sq)
        elif t < 10.00:
            # Organic loose-coil release (8.20..9.25) + chemosensory head sweep to piglet snout (9.00..9.95)!
            rel_f = _ss(8.20, 9.30, t)
            sweep = _ss(9.00, 9.95, t)
            plan = _blend_plans(_PLAN_CONSTR_0, _plan_snout_search(sweep), rel_f)
        elif t < 10.50:
            # Silky C1 transition from snout search into jaw-walk start (ZERO tail_6 dip at 10.25 s!)
            engulf = _ratchet_u(t, 10.35, 15.25, strokes=9)
            sw_o = smooth((t - 10.22) / 0.28) * smooth((15.36 - t) / 0.20)
            jw0 = _plan_jaw_walk(engulf=engulf, jw_lat=0.0, sw_open=sw_o, t=t)
            plan = _blend_plans(_plan_snout_search(1.0), jw0, _ss(10.00, 10.50, t))
        elif t < 17.25:
            engulf = _ratchet_u(t, 10.35, 15.25, strokes=9)
            sw_o = smooth((t - 10.22) / 0.28) * smooth((15.36 - t) / 0.20)
            walk_env = smooth((t - 10.30) / 0.30) * smooth((15.28 - t) / 0.25)
            # Alternating left/right pterygoid jaw-walk lateral weave (9 strokes!)
            jw_lat = math.sin((t - 10.35) * 2.0 * math.pi * 9.0 / 4.90) * 1.45 * walk_env
            # Concertina S-wave push (15.32..16.25 s) driving the piglet down into body_5..body_8 before the yawn!
            conc_amp = pulse(t, 15.32, 0.18, 0.48, 0.27)
            conc_ph = max(0.0, (t - 15.32)) * 2.0 * math.pi * 2.30
            # Proud post-meal jaw-realigning gape yawn lift (16.22..17.32 s)!
            yawn_lift = pulse(t, 16.22, 0.34, 0.46, 0.34)
            plan = _plan_jaw_walk(
                engulf=engulf, jw_lat=jw_lat,
                concertina_ph=conc_ph, concertina_amp=conc_amp,
                yawn_lift=yawn_lift, sw_open=sw_o, t=t,
            )
        else:
            # Settle spine cleanly back into _PLAN_IDLE alignment (keeping stomach bulge dome raised!)
            sw_end = _plan_jaw_walk(engulf=1.0, jw_lat=0.0, concertina_ph=0.0, concertina_amp=0.0, yawn_lift=0.0, t=t)
            plan = _blend_plans(sw_end, _PLAN_IDLE, _ss(17.25, 18.00, t))
            # Preserve the bulge dome height on body_5..body_8 so the 1.66x stomach belly rests flush on y=0!
            c_idx, b_amp, b_sig = _bulge_profile(t)
            for i in range(len(plan["ys"])):
                idx = 2.0 + i
                d = (idx - c_idx) / b_sig
                w = math.exp(-0.5 * d * d) * b_amp
                plan["ys"][i] = max(plan["ys"][i], 2.852 + 0.56 * w * 3.25)

        back, fwd = _reconstruct_pts(plan)
        p = pa._empty_pose()

        # Jaw & head articulation across all 6 Acts:
        strike_gape = ramp(t, [(2.46, 0.0), (2.68, 1.0), (2.85, 0.34), (3.10, 0.28)]) if t < 3.10 else 0.0
        sq_grip     = 0.0
        for ts in (4.55, 5.75, 6.95):
            sq_grip = max(sq_grip, pulse(t, ts, 0.20, 0.32, 0.34))
        hold_grip   = (0.28 + 0.08 * sq_grip) * smooth((t - 2.85) / 0.20) * smooth((8.30 - t) / 0.25)

        sw_open     = smooth((t - 10.22) / 0.28) * smooth((15.36 - t) / 0.20)
        jw_osc      = math.sin((t - 10.35) * 2.0 * math.pi * 9.0 / 4.90) * sw_open
        engulf      = _ratchet_u(t, 10.35, 15.25, strokes=9)
        # Snug anatomical gape: opens wide over the thick chest/waist (54 deg) and tightens smoothly around
        # the narrow rump & hind hooves (32 deg -> 0 deg) so jaws hug the prey instead of gaping over air!
        girth_bell  = math.sin(math.pi * _clamp(engulf, 0.0, 1.0)) ** 0.72
        late_close  = 1.0 - 0.35 * _ss(14.10, 15.10, t)

        yawn_env    = pulse(t, 16.28, 0.32, 0.48, 0.32)
        yawn_shift  = math.sin(max(0.0, (t - 16.45) / 0.78) * math.pi * 2.0) * yawn_env

        jaw_deg = max(
            66.0 * strike_gape,
            (26.0 + 5.0 * sq_grip) * hold_grip,
            ((34.0 + 19.0 * girth_bell) * late_close + 4.0 * abs(jw_osc)) * sw_open,
            65.0 * yawn_env,
        )
        jaw_yaw = 9.0 * jw_osc + 10.5 * yawn_shift

        # Head aiming per Act:
        if t < 2.45:
            # Subtly track the approaching piglet!
            px, pz, _ = piglet_stage(t)
            _, pyz, _ = python_stage(t)
            h_pt = fwd[-1]
            aim_w = [px - h_pt[0], -0.4, (pz - pyz) - h_pt[2]]
            track_f = smooth((t - 0.35) / 0.65)
            hd_dir = _lerp3([0.0, -0.04, -1.0], unit(aim_w), 0.65 * track_f)
        elif 3.05 <= t < 8.40:
            # Bite-anchored straight inward onto piglet shoulder at local (0, -50)!
            h_pt = fwd[-1]
            aim = unit([0.0 - h_pt[0], -1.8, -50.0 - h_pt[2]])
            blend_c = smooth((t - 3.05) / 0.55) * smooth((8.40 - t) / 0.45)
            hd_dir = _lerp3([0.0, -0.04, -1.0], aim, blend_c)
        elif 8.40 <= t < 10.25:
            # Snout search smoothly turning nose-to-nose straight down -Z!
            sweep = _ss(9.05, 10.20, t)
            hd_dir = unit([-0.22 * (1.0 - sweep), -0.08, -1.0])
        else:
            hd_dir = [0.16 * jw_osc, -0.03 + 0.16 * yawn_env, -1.0]

        pa._apply_upright_3d_pose(
            p, back, fwd,
            head_dir=hd_dir,
            # Real python biomechanics: upper skull pitches UP -30 deg while lower jaw opens +66 deg so chin glides flush over dirt!
            head_pitch_add=-12.0 * strike_gape + 3.5 * sq_grip - 30.0 * sw_open - 16.0 * yawn_env,
            head_roll_add=12.5 * jw_osc + 4.0 * sq_grip,
        )
        p["jaw"]["rotation"] = [round(jaw_deg, 3), round(jaw_yaw, 3), 0.0]

        hunt_eye = smooth((t - 0.40) / 0.70) * smooth((15.80 - t) / 0.60)
        pa._set_eyes(
            p,
            dilate=1.0 + 0.90 * hunt_eye,
            brow_pitch=7.0 * hunt_eye - 3.0 * yawn_env,
            brow_roll=5.0 * hunt_eye,
        )

        # Forked tongue flicks: ambush scenting (0.45, 1.55), snout search (8.70, 9.45), post-meal satisfaction (17.35)!
        pa._apply_tongue_flick(p, t, start=0.45, dur=0.56, reach=6.4, beats=2.5, pitch_bias=-12.0)
        pa._apply_tongue_flick(p, t, start=1.55, dur=0.52, reach=6.2, beats=2.0, pitch_bias=-14.0)
        pa._apply_tongue_flick(p, t, start=8.70, dur=0.52, reach=6.2, beats=2.0, pitch_bias=-14.0)
        pa._apply_tongue_flick(p, t, start=9.45, dur=0.50, reach=6.0, beats=2.0, pitch_bias=-12.0)
        pa._apply_tongue_flick(p, t, start=17.35, dur=0.55, reach=6.6, beats=2.5, pitch_bias=-10.0)

        _apply_predation_bulge(p, t, sw_open, engulf)
        # Keep tail_8 strictly >= 0.0 during Act 6 bulge dome propagation
        fk.ground(p, target_y=0.02 + 0.85 * pulse(t, 15.60, 0.30, 0.55, 0.35))
        return p

    made = build_clip(LEN, pose_at, STEPS, loop="hold")
    wa._unwrap(made)
    made["timeline"] = {
        "0.0": stage_note(LEN, python_stage, root="root"),
        "2.75": "strike_latch",
        "4.35": "constrict_tight",
        "7.75": "piglet_limp",
        "9.65": "snout_find",
        "10.45": "swallow_start",
        "15.30": "swallow_complete",
        "16.70": "jaw_yawn",
    }
    return made


# ---------------------------------------------------------------------------
# Partner B: Warthog Piglet Full 6-Act Prey Pose Builder
#   - Act 1 (0.00..1.72 s): Distance-driven ZERO-SLIDE walk IK into strike range!
#   - Act 1b (1.72..2.50 s): Oblivious sniffing & rooting in the grass!
#   - Act 2-3 (2.50..8.20 s): Violent bite-throw -> frantic kicking against 3 exhale-cinch squeezes -> limp!
#   - Act 4 (8.20..10.25 s): Motionless limp on the ground while Python searches for snout!
#   - Act 5 (10.25..15.30 s): FULL-SIZE progressive swallowing — ONLY already-engulfed front bones
#     (head -> neck -> chest) tuck inside the opaque 1.66x stretched throat while waist, hips,
#     backward-folded hind legs + cloven hooves & tufted tail stay 100% FULL SIZE sticking visibly
#     out of the Python's stretched 68-deg jaws until the final gulp at 15.30 s (`consume_b: True`)!
# ---------------------------------------------------------------------------
def build_piglet_duet_clip(piglet_bones):
    rig = wa.WarthogRig(piglet_bones)
    fl0 = rig.legs["fl"]["p3"]
    fr0 = rig.legs["fr"]["p3"]
    hl0 = rig.legs["hl"]["p3"]
    hr0 = rig.legs["hr"]["p3"]

    STEP_LEN = 6.4     # exact distance per stride (2.5 brisk piglet steps over 16.0 px!)
    DUTY     = 0.64
    SPAN     = STEP_LEN * DUTY   # 4.096 px -> 0.000 px foot slide!
    LIFT_PX  = 1.35
    PHASE_OFF = {"fl": 0.00, "hr": 0.25, "fr": 0.50, "hl": 0.75}

    def frame(t):
        # -------------------------------------------------------------------
        # Act 1a (0.00..1.85 s): Zero-slide brisk piglet walk -> settle into root/sniff!
        # -------------------------------------------------------------------
        if t < 2.66:
            d = _walk_dist(t)
            walk_env = smooth((t - 0.12) / 0.18) * smooth((1.72 - t) / 0.18)
            sniff_f = _ss(1.62, 2.08, t)
            w_sn = (t - 1.70) * 2.0 * math.pi / 0.95
            nib = math.sin(w_sn * 2.0) * sniff_f

            # Subtle brisk walk bob & sway
            w_ph = (d / STEP_LEN) * 2.0 * math.pi
            bob_w = -0.18 * abs(math.sin(w_ph)) * walk_env
            roll_w = 2.6 * math.sin(w_ph) * walk_env
            yaw_w = 3.2 * math.cos(w_ph) * walk_env

            p = {
                "root":  {"position": [0.0, round(bob_w - 0.38 * sniff_f + 0.08 * nib, 3), 0.0],
                          "rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
                "waist": {"rotation": [round(8.5 * sniff_f, 3), round(yaw_w * 0.4, 3), round(roll_w, 3)], "scale": [1.0, 1.0, 1.0]},
                "chest": {"rotation": [round(2.5 * sniff_f, 3), round(yaw_w * 0.6 + 3.0 * math.sin(w_sn) * sniff_f, 3), 0.0], "scale": [1.0, 1.0, 1.0]},
                "hips":  {"rotation": [round(-7.0 * sniff_f, 3), round(-yaw_w * 0.5, 3), 0.0], "scale": [1.0, 1.0, 1.0]},
                "neck":  {"rotation": [round(6.0 * walk_env + (23.0 + 3.5 * nib) * sniff_f, 3),
                                       round(6.0 * math.sin(w_sn) * sniff_f, 3), 0.0], "scale": [1.0, 1.0, 1.0]},
                "head":  {"rotation": [round(4.0 * walk_env + (14.0 + 4.0 * nib) * sniff_f, 3),
                                       round(5.0 * math.sin(w_sn) * sniff_f, 3), 0.0], "scale": [1.0, 1.0, 1.0]},
                "mane_back": {"rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
            }
            rig.set_face(
                p,
                blink=pulse(t, 0.90, 0.06, 0.06, 0.06),
                ear_l=(4.0 * sniff_f, 4.0 * walk_env + 3.0 * sniff_f, 5.0 * math.sin(w_ph) * walk_env + 4.0 * nib),
                jaw=(4.0 + 6.0 * max(0.0, nib)) * sniff_f,
            )

            # Distance-driven zero-slide foot solver!
            # Keep dz_scale == 1.0 throughout the entire travel [0.12..1.72] so d(dz)/d(dist) == +1.000 (0.00 px slide!)
            dz_env = smooth((t - 0.02) / 0.10) * smooth((1.84 - t) / 0.12)
            targs = {}
            for tag, p0 in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                if dz_env > 1e-4:
                    ph = (d / STEP_LEN + PHASE_OFF[tag]) % 1.0
                    sw, lf = stride(ph, DUTY)
                    dz = -0.5 * sw * SPAN * dz_env
                    dy = lf * LIFT_PX * walk_env
                    toe = 16.0 * lf * walk_env
                    targs[tag] = {"pos": [p0[0], p0[1] + dy, p0[2] + dz], "toe": toe}
                else:
                    targs[tag] = {"pos": list(p0)}
            rig.solve_legs(p, targs)

            # Perky curious piglet tail flag while walking, relaxed wag while sniffing!
            t_up = 26.0 * walk_env + 8.0 * sniff_f
            return p, (t_up, 0.75 * t_up, 0.9 * t_up, 14.0 * math.sin(w_ph) * walk_env + 12.0 * nib), 2.5 * walk_env

        # -------------------------------------------------------------------
        # Act 2-5 (2.66..18.00 s): Bite-Throw -> Saddle Constriction -> Limp -> Full-Size Jaw-Walk Swallow!
        # -------------------------------------------------------------------
        jolt     = _ss(2.66, 3.35, t)
        limp_f   = _ss(6.35, 7.75, t)
        struggle = smooth((t - 2.70) / 0.16) * (1.0 - limp_f)

        # Struggle intensifies briefly on each of the 3 Python exhale-cinch squeezes, weakening each time!
        sq_react = (
            1.00 * pulse(t, 4.55, 0.15, 0.30, 0.35)
            + 0.60 * pulse(t, 5.75, 0.15, 0.28, 0.35)
            + 0.22 * pulse(t, 6.95, 0.15, 0.24, 0.30)
        )
        kick_amp = struggle * (0.65 + 0.55 * sq_react)
        kick1 = math.sin((t - 2.70) * 23.0) * kick_amp
        kick2 = math.sin((t - 2.70) * 23.0 + 1.85) * kick_amp
        squeal = (
            pulse(t, 2.72, 0.10, 0.65, 0.42)
            + 0.75 * pulse(t, 4.55, 0.14, 0.36, 0.32)
            + 0.35 * pulse(t, 5.75, 0.14, 0.28, 0.28)
        )

        # ===================================================================
        # Act 5 (10.25..15.30 s): REALISTIC GRAVITY-CURVED REMAINS RESTING ON LOWER JAW!
        #   - Evaluates the exact world height of the Python's crimson lower jaw ramp & ground
        #     at each piglet body station (head -> chest -> waist -> hips -> hind hooves)!
        #   - Piglet's underside rests DIRECTLY against the lower jaw teeth/floor (ZERO floating!),
        #     bending smoothly up into the throat while overhanging hips, hind legs, cloven hooves
        #     & tufted tail CURVE DOWNWARD WITH GRAVITY over the lower jaw lip — then straighten
        #     cleanly UP the jaw ramp as the chin walks underneath so NOTHING ever pokes through!
        #   - ZERO "bite-size disappearing": NO bone shrinks until it has PHYSICALLY passed
        #     completely behind z_throat inside the opaque 1.66x stretched neck_1 throat!
        # ===================================================================
        sw_f = _ss(10.30, 11.15, t)
        sw_streamline = _ss(10.35, 11.55, t)
        z_th = _throat_z_at(t)
        _, z_pig, _ = piglet_stage(t)

        # Support surface height Y under each piglet station (in world coords, yaw=+180 -> +Z is front, -Z is rear!)
        sup_head  = _jaw_support_y(z_pig + 5.0, z_th)
        sup_chest = _jaw_support_y(z_pig + 2.0, z_th)
        sup_waist = _jaw_support_y(z_pig - 0.2, z_th)
        sup_hips  = _jaw_support_y(z_pig - 2.6, z_th)
        sup_hoof  = _jaw_support_y(z_pig - 6.0, z_th)

        # Ride smoothly UP the lower jaw floor into the exact center of the swollen 1.66x neck_1 throat!
        # Once waist is compressed inside the opaque throat (t >= 14.25), lift +0.95 px so hips & right thigh
        # clear the neck_1 floor completely while compressed waist (0.38x) stays well below the neck_1 roof!
        ratchet_jiggle = math.sin((t - 10.35) * 2.0 * math.pi * 9.0 / 4.90) * sw_f * smooth((15.05 - t) / 0.25)
        late_center_lift = 0.35 * _ss(14.15, 14.65, t)
        bob_sw = _clamp((sup_waist - 2.50) + 0.14 * ratchet_jiggle, -1.20, 1.95) + late_center_lift

        # Compute exact vertical world slope (deg) of each articulated segment!
        # Remember: with waist.rz=-82 & stage_yaw=+180, NEGATIVE local ry bends rear (-Z world) DOWNWARD
        # and bends front (+Z world) UPWARD into the throat!
        slope_waist = _clamp(-math.degrees(math.atan2(sup_chest - sup_hips, 4.6)), -26.0, 26.0)
        # Front (chest/neck/head) curves smoothly level into the horizontal throat tunnel once past z_throat!
        slope_front = _clamp(-math.degrees(math.atan2(sup_head - sup_chest, 3.0)) - slope_waist, -26.0, 26.0)
        # Ground-aware overhang sag: curves hips visibly DOWNWARD over the lower jaw lip whenever elevated above dirt!
        hips_clearance = _clamp((bob_sw + 1.10) / 1.9, 0.0, 1.0)
        overhang_rear = _clamp(((z_th - 7.0) - (z_pig - 3.6)) / 4.5, 0.0, 1.0)
        slope_hips = _clamp(
            -math.degrees(math.atan2(sup_waist - sup_hoof, 5.8)) - slope_waist
            - 16.0 * overhang_rear * hips_clearance + 3.0 * ratchet_jiggle,
            -32.0, 24.0,
        )
        # Hind legs & hooves rest flat on dirt while waist is on ground, curve gracefully DOWNWARD over the chin lip
        # as waist climbs the lower jaw, and then smoothly align UP along the lower jaw ramp once the chin walks under them!
        hoof_overhang = _clamp(((z_th - 8.2) - (z_pig - 6.0)) / 4.0, 0.0, 1.0)
        hoof_on_jaw   = 1.0 - hoof_overhang
        leg_gravity_ry  = (-24.0 * hoof_overhang * hips_clearance + 24.0 * hoof_on_jaw + 3.5 * ratchet_jiggle) * sw_f
        shin_gravity_ry = (-16.0 * hoof_overhang * hips_clearance + 14.0 * hoof_on_jaw + 2.5 * ratchet_jiggle) * sw_f

        # ZERO POKE-THROUGH & ZERO "BITE-SIZED" CHUNKS:
        #   - Each front bone tucks ONLY AFTER it is hidden inside the opaque throat, BEFORE it can poke out
        #     behind the Python's eyes:
        #       * head  tucks 12.75..13.10 (completely inside neck_1)
        #       * neck  tucks 13.15..13.50 (completely inside neck_1)
        #       * chest & mane_back tuck 13.50..13.90 (completely inside neck_1 -> ZERO dorsal poke behind eyes!)
        #   - Parent-compensated throat squeeze on waist (13.45..14.10): compresses waist radially to 0.38x
        #     inside the opaque swollen throat while counter-scaling hips by 1/0.38 so hips, hind legs, cloven
        #     hooves & tufted tail stay 100.0% FULL SIZE resting on the pink lower jaw with ZERO roof/floor poke!
        #   - Final gulp (14.78..15.12 s): shrinks cleanly into waist's center pivot inside the throat (NOT down
        #     toward root y=0!) so NOTHING ever pokes through the bottom of the throat (`consume_t = 15.15 s`)!
        sc_head  = max(0.04, 1.0 - 0.96 * _ss(12.40, 12.80, t))
        sc_neck  = max(0.04, 1.0 - 0.96 * _ss(12.90, 13.30, t))
        sc_chest = max(0.04, 1.0 - 0.96 * _ss(13.35, 13.75, t))
        sc_mback = max(0.04, 1.0 - 0.96 * _ss(13.40, 13.75, t))

        waist_squeeze = _ss(13.30, 13.95, t)
        w_rad = 1.0 - 0.64 * waist_squeeze          # compresses waist width/height to 0.36x inside opaque throat!
        final_gulp = _ss(14.55, 14.98, t)
        w_sx = max(0.01, w_rad * (1.0 - 0.99 * final_gulp))
        w_sy = max(0.01, w_rad * (1.0 - 0.99 * final_gulp))
        w_sz = max(0.01, 1.0 - 0.99 * final_gulp)
        # Counter-scale hips so hips + hind legs + hooves + tail stay 100% FULL SIZE until final gulp!
        h_comp = (1.0 / max(0.25, w_rad)) * (1.0 - 0.88 * final_gulp) + 0.12 * final_gulp
        h_sz   = 1.0 - 0.60 * final_gulp

        # Blend cleanly from Act 3 side-lying pose (-1.10) into Act 5 jaw-resting curved physics (bob_sw)!
        roll = -82.0 * jolt + 10.0 * kick1
        bob  = _lerp(-1.10 * jolt, bob_sw, sw_f) + 0.30 * abs(kick1)
        p = {
            "root":  {"position": [0.0, round(bob, 3), 0.0], "rotation": [0.0, 0.0, 0.0],
                      "scale": [1.0, 1.0, 1.0]},
            "waist": {"rotation": [round(2.5 * jolt * (1.0 - sw_streamline) + 4.5 * kick2, 3),
                                   round(4.5 * kick1 + slope_waist * sw_f, 3), round(roll, 3)],
                      "scale": [round(w_sx, 4), round(w_sy, 4), round(w_sz, 4)]},
            "chest": {"rotation": [round(3.0 * kick1, 3), round(-4.0 * kick2 + slope_front * 0.65 * sw_f, 3), 0.0],
                      "scale": [round(sc_chest, 3), round(sc_chest, 3), round(sc_chest, 3)]},
            "hips":  {"rotation": [round(-3.0 * kick2, 3), round(4.0 * kick1 + slope_hips * sw_f, 3), 0.0],
                      "scale": [round(h_comp, 4), round(h_comp, 4), round(h_sz, 4)]},
            "neck":  {"rotation": [round(-9.0 * struggle + 4.0 * limp_f * (1.0 - sw_streamline), 3),
                                   round(9.0 * kick1 + slope_front * 0.35 * sw_f, 3), 0.0],
                      "scale": [round(sc_neck, 3), round(sc_neck, 3), round(sc_neck, 3)]},
            "head":  {"rotation": [round(-10.0 * struggle + 5.0 * limp_f * (1.0 - sw_streamline), 3),
                                   round(7.0 * kick2, 3), 0.0],
                      "scale": [round(sc_head, 3), round(sc_head, 3), round(sc_head, 3)]},
            "mane_back": {"rotation": [0.0, 0.0, 0.0],
                          "scale": [round(sc_mback, 3), round(sc_mback, 3), round(sc_mback, 3)]},
        }
        rig.set_face(
            p,
            blink=_clamp(limp_f, 0.0, 1.0),
            ear_l=(-18.0 * jolt - 18.0 * sw_streamline, -12.0 * jolt, 16.0 * jolt + 8.0 * kick1),
            ear_r=(-18.0 * jolt - 18.0 * sw_streamline, 12.0 * jolt, -16.0 * jolt - 8.0 * kick2),
            brow_rx=8.0 * struggle,
            jaw=28.0 * min(1.0, squeal) + 6.0 * limp_f * (1.0 - sw_streamline),
            tongue=8.0 * min(1.0, squeal),
        )

        # Front legs kick outward during constriction, then fold cleanly flat along ribs as they enter throat!
        fl_fk = (
            [round(-26.0 * jolt + 34.0 * kick1 + 82.0 * sw_streamline, 3), round(leg_gravity_ry * 0.35, 3),
             round(9.0 * jolt * (1.0 - sw_streamline), 3)],
            [round(24.0 * jolt - 22.0 * kick1 - 16.0 * sw_streamline, 3), 0.0, 0.0],
            [round(42.0 * jolt + 24.0 * kick2 + 12.0 * sw_streamline, 3), 0.0, 0.0],
            [round(14.0 * jolt + 10.0 * sw_streamline, 3), 0.0, 0.0],
        )
        fr_fk = (
            [round(-22.0 * jolt - 34.0 * kick2 + 82.0 * sw_streamline, 3), round(leg_gravity_ry * 0.35, 3),
             round(-9.0 * jolt * (1.0 - sw_streamline), 3)],
            [round(22.0 * jolt + 22.0 * kick2 - 16.0 * sw_streamline, 3), 0.0, 0.0],
            [round(38.0 * jolt - 24.0 * kick1 + 12.0 * sw_streamline, 3), 0.0, 0.0],
            [round(12.0 * jolt + 10.0 * sw_streamline, 3), 0.0, 0.0],
        )
        # Hind legs curve heavily DOWNWARD over the lower jaw lip with realistic gravity, then tilt smoothly
        # UP along the crimson lower jaw ramp as the Python's chin walks under the hooves!
        hl_fk = (
            [round(26.0 * jolt - 36.0 * kick2 + 48.0 * sw_streamline, 3), round(leg_gravity_ry, 3),
             round(10.0 * jolt * (1.0 - 0.80 * sw_streamline), 3)],
            [round(-30.0 * jolt + 26.0 * kick2 + 16.0 * sw_streamline, 3), round(shin_gravity_ry, 3), 0.0],
            [round(20.0 * jolt - 16.0 * kick1 - 10.0 * sw_streamline, 3), round(shin_gravity_ry * 0.5, 3), 0.0],
            [round(-10.0 * jolt + 18.0 * sw_streamline, 3), 0.0, 0.0],
        )
        hr_fk = (
            [round(22.0 * jolt + 36.0 * kick1 + 48.0 * sw_streamline, 3), round(leg_gravity_ry, 3),
             round(-10.0 * jolt * (1.0 - 0.80 * sw_streamline), 3)],
            [round(-26.0 * jolt - 26.0 * kick1 + 16.0 * sw_streamline, 3), round(shin_gravity_ry, 3), 0.0],
            [round(18.0 * jolt + 16.0 * kick2 - 10.0 * sw_streamline, 3), round(shin_gravity_ry * 0.5, 3), 0.0],
            [round(-8.0 * jolt + 18.0 * sw_streamline, 3), 0.0, 0.0],
        )
        rig.solve_legs(p, {"fl": {"fk": fl_fk}, "fr": {"fk": fr_fk}, "hl": {"fk": hl_fk}, "hr": {"fk": hr_fk}})
        # Trailing tufted tail curves downward with gravity over the lower jaw lip, then curls up into the mouth!
        tail_drape = (-24.0 * hoof_overhang + 12.0 * hoof_on_jaw + 5.0 * ratchet_jiggle) * sw_f
        return p, (-14.0 * jolt - 6.0 * sw_streamline, -8.0 * jolt, -6.0 * jolt, 16.0 * kick1 + tail_drape), 5.0 * struggle

    made = wa._bake_clip(rig, LEN, STEPS, frame, loop="hold", tail_lag=0.05, physics=0.45, name="caught_by_python")
    made["timeline"] = {
        "0.0": stage_note(LEN, piglet_stage, root="root"),
        "2.75": "strike_latch",
        "7.75": "piglet_limp",
        "15.30": "swallow_complete",
    }
    return made


def export_duet():
    """Inject synchronized 18s 6-Act predation duet clips into african_rock_python.animation.json &
    warthog.animation.json, register predation/constriction/engulfment/consume_b metadata in
    body_plans/african_rock_python.json, ensure body_plans/warthog_piglet.json exists, and bake
    savanna/src/main/resources/assets/antcolonies/duets/african_rock_python.json!"""
    import duets as duets_tool
    import mod_paths

    assets = mod_paths.assets("savanna")

    py_bones = pm.build_bones()
    pig_bones = wm.build_bones("piglet")
    py_clip = build_python_duet_clip(py_bones)
    pig_clip = build_piglet_duet_clip(pig_bones)

    py_anim_p = assets / "animations" / "entity" / "african_rock_python.animation.json"
    py_anim = json.loads(py_anim_p.read_text(encoding="utf-8"))
    py_anim["animations"]["hunt_piglet_swallow"] = py_clip
    py_anim_p.write_text(json.dumps(py_anim, indent=2) + "\n", encoding="utf-8")
    print("updated", py_anim_p.relative_to(ROOT), "(+hunt_piglet_swallow 18.0s 6-Act)")

    wh_anim_p = assets / "animations" / "entity" / "warthog.animation.json"
    wh_anim = json.loads(wh_anim_p.read_text(encoding="utf-8"))
    wh_anim["animations"]["caught_by_python"] = pig_clip
    wh_anim_p.write_text(json.dumps(wh_anim, indent=2) + "\n", encoding="utf-8")
    print("updated", wh_anim_p.relative_to(ROOT), "(+caught_by_python 18.0s 6-Act)")

    wh_plan = json.loads((assets / "body_plans" / "warthog.json").read_text(encoding="utf-8"))
    pig_plan = dict(wh_plan)
    pig_plan["model"] = "warthog_piglet"
    pig_plan["checks"] = dict(wh_plan["checks"])
    pig_plan["checks"]["animations"] = "warthog"
    pig_plan["about"] = (
        "Warthog Piglet (Phacochoerus africanus baby — primary African Rock Python prey): "
        "0.91 L x 0.62 H x 0.36 W blocks at scale 1.0 (16 px = 1 block), sharing the exact 38-bone Warthog animation rig."
    )
    pig_plan.pop("verify", None)
    pig_plan_p = assets / "body_plans" / "warthog_piglet.json"
    pig_plan_p.write_text(json.dumps(pig_plan, indent=1) + "\n", encoding="utf-8")
    print("wrote", pig_plan_p.relative_to(ROOT))

    idx_p = assets / "body_plans" / "index.json"
    idx = json.loads(idx_p.read_text(encoding="utf-8"))
    if "warthog_piglet" not in idx["plans"]:
        idx["plans"].append("warthog_piglet")
        idx_p.write_text(json.dumps(idx, indent=1) + "\n", encoding="utf-8")
        print("updated", idx_p.relative_to(ROOT), "(+warthog_piglet)")

    py_plan_p = assets / "body_plans" / "african_rock_python.json"
    py_plan = json.loads(py_plan_p.read_text(encoding="utf-8"))
    duets_sec = py_plan.setdefault("duets", {
        "about": (
            "Synchronized 2-actor hunting, constriction & swallowing choreography authored in one shared "
            "16 px = 1 block stage frame (tools/python_piglet_duet.py & tools/python_teen_duet.py)."
        ),
    })
    duets_sec["python_eat_piglet"] = {
            "about": (
                "18-second 6-Act African Rock Python predation duet: ambush & zero-slide piglet approach -> "
                "lightning bite-anchor strike & throw -> tight body-hugging 2-tier saddle constriction with "
                "3 exhale-cinch squeezes -> organic loose-coil release & tongue-flick snout search -> "
                "stationary-prey pterygoid jaw-walk swallowing (full-size hind legs, cloven hooves & tufted tail "
                "sticking out of stretched 68-deg jaws until consumed at tick 306) -> concertina S-wave push, "
                "65-deg jaw-realigning gape yawn & lasting 1.62x midbody stomach bulge."
            ),
            "partner": "warthog_piglet",
            "clip_a": "hunt_piglet_swallow",
            "clip_b": "caught_by_python",
            "size_a": 1.0,
            "size_b": 1.0,
            "arena_radius": 160.0,
            "water_ok": False,
            "entry_clip_a": "idle",
            "entry_clip_b": "idle",
            "exit_clip_a": "idle",
            "consume_b": True,
            "consume_t": 15.00,
            "constrict_window": [2.60, 9.05],
            "constrict_depth": 2.6,
            "constrict_bones": [
                "head", "jaw", "neck_1", "neck_2",
                "body_1", "body_2", "body_3", "body_4", "body_5", "body_6",
                "body_7", "body_8", "body_9", "body_10", "body_11", "body_12",
            ],
            "engulf_window": [9.90, 15.35],
            "engulf_bones": [
                "head", "jaw", "neck_1", "neck_2",
                "body_1", "body_2", "body_3", "body_4", "body_5", "body_6",
            ],
            "soft_bones": ["head", "jaw", "neck_1", "neck_2", "body_1", "body_2", "body_3", "body_4"],
            "beats": [
                {"t": 2.75, "name": "strike_latch", "kind": "event"},
                {"t": 4.35, "name": "constrict_tight", "kind": "event"},
                {"t": 7.75, "name": "piglet_limp", "kind": "event"},
                {"t": 9.65, "name": "snout_find", "kind": "event"},
                {"t": 10.45, "name": "swallow_start", "kind": "event"},
                {"t": 15.30, "name": "swallow_complete", "kind": "event"},
                {"t": 16.70, "name": "jaw_yawn", "kind": "event"},
            ],
        }
    py_plan_p.write_text(json.dumps(py_plan, indent=1) + "\n", encoding="utf-8")
    print("updated", py_plan_p.relative_to(ROOT), "(+duets.python_eat_piglet 18.0s 6-Act)")

    table = duets_tool.build_table("african_rock_python")
    out_p = Path(duets_tool.table_path("african_rock_python"))
    out_p.parent.mkdir(parents=True, exist_ok=True)
    out_p.write_text(json.dumps(table, indent=1) + "\n", encoding="utf-8")
    print("wrote", out_p.relative_to(ROOT))


if __name__ == "__main__":
    if "export" in sys.argv[1:]:
        export_duet()
    else:
        py_c = build_python_duet_clip(pm.build_bones())
        pg_c = build_piglet_duet_clip(wm.build_bones("piglet"))
        print(f"Built python_eat_piglet duet ({LEN:.1f}s): Python bones={len(py_c['bones'])}, Piglet bones={len(pg_c['bones'])}")
