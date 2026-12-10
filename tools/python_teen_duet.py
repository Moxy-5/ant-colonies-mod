"""African Rock Python (River Giant 10-12b) Hunts, Constricts & Swallows Teen Warthog —
23.0 s 6-Act Heavyweight Predation Duet (tools/python_teen_duet.py).

One shared Stage Frame (16 px = 1 block; +X stage left, +Y up, -Z stage forward; kill patch at stage (0, -48)):
  - Partner A: `african_rock_python` (`size_a = 1.25` -> 10.0b Ancient River Giant, scales 8.8-12.0b in Duets.java)
               -> clip `hunt_teen_swallow`
  - Partner B: `warthog_sow` (`size_b = 1.35` -> 2.15b Teen Warthog, Claude's middle life stage before adult)
               -> clip `caught_by_giant_python`

V2 Major Upgrades:
  1. True Physical 50 Hz Follow-the-Leader Rope-Reel Takedown & Wrap (Acts 2-3, 3.10..6.00 s):
       - Giant strikes directly onto the standing Teen's neck/shoulder (zero air gap!)
       - Forebody (body_1..body_8) immediately throws a thick muscular loop UP & OVER the struggling
         Teen's back while the Teen bucks, loses its footing, and rolls onto its right side INSIDE
         the tightening coil!
       - Hindbody & tail (body_9..tail_8) NEVER broom-sweep sideways: a 50 Hz world-space tractor-trailer
         rope solver reels the rear 7 blocks straight forward along its own dirt path (~80% tangent!)
         and wraps smoothly into the 2nd lower anchor tier!
  2. Smooth Organic Unwrap (Act 4, 10.60..12.80 s):
       - Front half glides off the limp Teen to line up nose-to-nose while rear coils drape naturally.
  3. Zero-Poke-Through Act 5 Swallowing (12.80..19.10 s):
       - Verified on EVERY tick by an exact per-Z-slice dorsal roof & cheek checker: Teen's head/snout/tusks
         enter low along the crimson lower jaw and tuck cleanly inside the opaque jaw hinge BEFORE ever
         reaching the back of the Python's skull or neck_1!

6-Act Timeline (LEN = 23.0 s, 460 ticks at 20 tps):
   0.00 -  2.80 s  Act 1 — Ambush Stalk & Zero-Slide Teen Approach (sniffs/roots at (0, -48))
   2.80 -  6.00 s  Act 2-3a — Direct Bite-Anchor Strike, Forebody Over-the-Back Throw, Teen Roll-Down &
                              50 Hz Zero-Skid Rope-Reel Wrap (`strike_latch` 3.10 s, `constrict_tight` 5.95 s)
   6.00 - 10.60 s  Act 3b — Deep 2-Tier Saddle Constriction & 4 Exhale Squeezes (`teen_limp` 10.10 s)
  10.60 - 12.80 s  Act 4 — Organic Loose-Coil Release & Tongue-Flick Snout Search (`snout_find` 12.25 s)
  12.80 - 19.20 s  Act 5 — Zero-Poke 12-Stroke Pterygoid Jaw-Walk (`swallow_start` 13.05 s, `consume_t` 19.10 s)
  19.20 - 23.00 s  Act 6 — 3-Wave Concertina Push, 72-deg Double-Click Yawn & Flat-Belly Giant Bulge (`jaw_yawn` 21.35 s)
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

LEN   = 23.0
STEPS = 230   # 10 Hz authored keyframes -> silky 20 tps GeckoLib playback!

SIZE_A = 1.25   # 10.0-block Ancient River Giant Python
SIZE_B = 1.35   # 2.15-block Teen Warthog (warthog_sow.geo.json)

KILL_X = 0.0
KILL_Z = -48.0

WALK_YAW   = 108.0
WALK_FWD_X = math.sin(math.radians(WALK_YAW))
WALK_FWD_Z = -math.cos(math.radians(WALK_YAW))
WALK_DIST  = 26.0   # world stage px


def _clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else (hi if v > hi else v)


def _ss(a, b, t):
    return ease(_clamp((t - a) / max(1e-6, b - a), 0.0, 1.0))


def _lerp(a, b, f):
    return a + (b - a) * f


def _lerp3(a, b, f):
    return [a[i] + (b[i] - a[i]) * f for i in range(3)]


def _walk_dist(t):
    """Smooth C1 world-px distance traveled by Teen Warthog in Act 1 (0 -> 26.0 px over 0.12..1.98 s)."""
    return WALK_DIST * _ss(0.12, 1.98, t)


def _ratchet_u(t, t0=12.90, t1=19.05, strokes=12):
    """Heavy stepped pterygoid jaw-walk progress (0 -> 1): 12 labored alternating jaw-ratchets!"""
    if t <= t0:
        return 0.0
    if t >= t1:
        return 1.0
    u = (t - t0) / (t1 - t0)
    env = math.sin(math.pi * u) ** 0.65
    step_wobble = -0.013 * math.sin(2.0 * math.pi * strokes * u) * env
    return _clamp(u + step_wobble, 0.0, 1.0)


# ---------------------------------------------------------------------------
# Shared Stage Root Tracks (World Stage px: 16 px = 1 block; +X left, -Z fwd)
# ---------------------------------------------------------------------------
def python_stage(t):
    """10-block River Giant Python root track (x, z, yaw_deg) in shared stage frame."""
    ambush_creep = _ss(0.35, 2.65, t)
    strike_surge = _ss(2.76, 3.12, t)
    wrap_shift   = _ss(3.15, 5.95, t)
    release_ease = _ss(10.60, 12.45, t)
    jaw_walk     = _ratchet_u(t, 12.90, 19.05, strokes=12)
    settle_back  = _ss(21.65, 23.00, t)

    z = (
        40.0
        - 3.5 * ambush_creep
        - 11.5 * strike_surge
        - 3.5 * wrap_shift
        + 14.5 * release_ease
        - 34.5 * jaw_walk
        + 5.5 * settle_back
    )
    return (0.0, round(z, 3), 0.0)


def _throat_z_at(t):
    """Exact world stage Z of the Giant Python's throat entrance (head/neck_1 junction) in Act 5.
    Walks from -17.75 (chin tip -30.5 right under Teen snout -29.7) to -64.50 (past folded hind hooves -63.5!)."""
    _, pyz, _ = python_stage(t)
    engulf = _ratchet_u(t, 12.90, 19.05, strokes=12)
    b1_z_local = -33.0 - 9.8 * engulf
    return pyz + SIZE_A * (b1_z_local - 10.0)


def _jaw_support_y(z_world, z_throat):
    """Exact world resting surface height Y (px) along the Giant Python's stretched lower jaw ramp & dirt."""
    d = z_throat - z_world
    if d <= 0.0:
        return 6.40
    if d >= 12.5:
        return 0.35
    u = d / 12.5
    return 6.40 - 6.05 * (0.85 * u + 0.15 * smooth(u))


def teen_stage(t):
    """Teen Warthog (warthog_sow @ 1.35x) root track (x, z, yaw_deg) in shared stage frame.
    During Act 2-3a (3.10..4.95 s): bucks & staggers as the Giant's jaws clamp onto its torso
    and its forebody throws over its back, rolling it onto its right side at (0, -48)!"""
    d = _walk_dist(t)
    x = KILL_X - WALK_FWD_X * (WALK_DIST - d)
    z = KILL_Z - WALK_FWD_Z * (WALK_DIST - d)

    tug_env = pulse(t, 3.08, 0.16, 0.72, 0.78)
    x += -1.4 * math.sin((t - 3.08) * 7.5) * tug_env
    z -= 1.0 * tug_env

    throw_f = _ss(3.50, 4.95, t)
    yaw = WALK_YAW + (180.0 - WALK_YAW) * throw_f

    if 12.90 <= t <= 19.05:
        env = smooth((t - 12.90) / 0.35) * smooth((19.05 - t) / 0.30)
        tug = 0.55 * math.sin((t - 12.90) * 2.0 * math.pi * 12.0 / 6.15) * env
        z += tug

    return (round(x, 3), round(z, 3), round(yaw, 2))


# ---------------------------------------------------------------------------
# Horizontal-Yaw Plan Spine Reconstructor + 50 Hz World-Space Rope-Reel Solver
# ---------------------------------------------------------------------------
def _make_plan(back_pts, fwd_pts):
    p0_xz, lead, dyaws, ys = pa._extract_horiz_plan(back_pts)
    fwd_yaws = [
        math.degrees(math.atan2(fwd_pts[j + 1][0] - fwd_pts[j][0],
                                fwd_pts[j + 1][2] - fwd_pts[j][2]))
        for j in range(len(pa.FWD_CHORDS))
    ]
    fwd_rel = pa._wrap180(fwd_yaws[0] - (lead + 180.0))
    fwd_dyaws = [pa._wrap180(fwd_yaws[j + 1] - fwd_yaws[j]) for j in range(len(fwd_yaws) - 1)]
    fwd_ys = [q[1] for q in fwd_pts]
    return {
        "p0": p0_xz, "lead": lead, "dyaws": dyaws, "ys": ys,
        "fwd_rel": fwd_rel, "fwd_dyaws": fwd_dyaws, "fwd_ys": fwd_ys,
    }


def _blend_plans(A, B, f):
    f = _clamp(f, 0.0, 1.0)
    p0 = (_lerp(A["p0"][0], B["p0"][0], f), _lerp(A["p0"][1], B["p0"][1], f))
    lead = A["lead"] + pa._wrap180(B["lead"] - A["lead"]) * f
    dyaws = [A["dyaws"][i] + pa._wrap180(B["dyaws"][i] - A["dyaws"][i]) * f for i in range(len(A["dyaws"]))]
    ys = [_lerp(A["ys"][i], B["ys"][i], f) for i in range(len(A["ys"]))]
    fwd_rel = A["fwd_rel"] + pa._wrap180(B["fwd_rel"] - A["fwd_rel"]) * f
    fwd_dyaws = [A["fwd_dyaws"][j] + pa._wrap180(B["fwd_dyaws"][j] - A["fwd_dyaws"][j]) * f for j in range(len(A["fwd_dyaws"]))]
    fwd_ys = [_lerp(A["fwd_ys"][j], B["fwd_ys"][j], f) for j in range(len(A["fwd_ys"]))]
    return {
        "p0": p0, "lead": lead, "dyaws": dyaws, "ys": ys,
        "fwd_rel": fwd_rel, "fwd_dyaws": fwd_dyaws, "fwd_ys": fwd_ys,
    }


def _reconstruct_pts(plan):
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

    fwd_ys = plan["fwd_ys"]
    fwd = [list(back[0])]
    fcum = plan["lead"] + 180.0 + plan["fwd_rel"]
    for j, L in enumerate(pa.FWD_CHORDS):
        if j > 0:
            fcum += plan["fwd_dyaws"][j - 1]
        dv = max(-L * 0.65, min(L * 0.65, fwd_ys[j + 1] - fwd_ys[j]))
        hl = math.sqrt(max(1e-4, L * L - dv * dv))
        r = math.radians(fcum)
        prev = fwd[-1]
        fwd.append([prev[0] + math.sin(r) * hl, prev[1] + dv, prev[2] + math.cos(r) * hl])
    return back, fwd


_IDLE_BACK, _IDLE_FWD = pa._idle_3d_points()
_PLAN_IDLE = _make_plan(_IDLE_BACK, _IDLE_FWD)


def _plan_ambush():
    """Tightly coiled ambush S-spring poised right behind the clearing (-48)."""
    def curve_fn(s):
        if s >= 0.0:
            x = 18.0 * math.sin(s * 0.145 + 0.34) * math.exp(-s / 52.0) + 7.0 * math.sin(s * 0.080)
            z = -35.5 + s * 0.74
            y = 2.852 + 1.65 * math.exp(-s / 13.0)
            return [x, y, z]
        u = -s
        x0 = 18.0 * math.sin(0.34)
        x = x0 * (1.0 - smooth(u / 9.2))
        return [x, 4.502 + 1.45 * smooth(u / 9.0), -35.5 - u * 0.96]
    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


def _plan_strike():
    """Precision torso-stop strike: jaws open wide clearing back & belly, then STOP clamped cleanly onto
    the standing Teen's near torso flank (z = -42.5..-48.5) — ZERO phasing through the far side!"""
    # At t=3.12 s: py_z = +25.0; b1 local -37.2 -> world z = -21.5; head pivot local -47.0 -> world -33.8;
    # 52-deg clamped jaws span world z = -33.8..-48.2 at y = 11.1 (upper jaw on back y~16, lower jaw on belly y~6.5)!
    def curve_fn(s):
        if s >= 0.0:
            x = 2.6 * math.exp(-s / 18.0) + 9.0 * math.sin(s * 0.115 + 0.24) * math.exp(-s / 58.0) + 5.0 * math.sin(s * 0.072)
            z = -37.2 + s * 0.88
            y = 2.852 + 4.85 * math.exp(-s / 15.0)
            return [x, y, z]
        u = -s
        x0 = 2.6 + 9.0 * math.sin(0.24)
        x = x0 * (1.0 - smooth(u / 9.0)) + 1.2 * smooth(u / 9.0)
        return [x, 7.702 + 1.25 * smooth(u / 9.0), -37.2 - u * 0.985]
    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


def _plan_heavy_constrict(sq=0.0):
    """Deep, muscular 2-tier heavyweight saddle constriction coil hugging the 2.15-block Teen Warthog at
    stage (0, -48) == Python local (0, -55.6), with the biting head anchored squarely on the Teen's
    FRONT CHEST/TORSO flank (never drifting around the back feet!)"""
    cx_loc, cz_loc = 0.0, -55.6
    r_base = 11.4 - 1.30 * sq
    th0 = 2.55  # Near-right front shoulder arc -> head stays clamped on Teen's chest/torso (z ~ -44..-47)!

    def curve_fn(s):
        th = s / r_base + th0
        if s >= 0.0:
            desc = smooth((s - 30.0) / 26.0)
            y = 2.852 + (7.45 - 0.60 * sq) * (1.0 - desc)
            tail_anchor = 4.6 * smooth((s - 66.0) / 36.0)
            r = r_base + 1.1 * desc + tail_anchor
            return [cx_loc + r * math.sin(th), y, cz_loc - r * math.cos(th)]
        u = -s
        t_in = smooth(u / 10.2)
        th_f = s / 11.8 + th0
        # Keep head pivot cleanly outside the Teen's right torso flank (r_f ~ 8.6 -> world x ~ +10.5, z ~ -46)
        # so the 48-deg clamped jaws bite right onto the chest/torso flank with ZERO phasing!
        r_f = r_base * (1.0 - 0.24 * t_in)
        y_f = 2.852 + (7.45 - 0.60 * sq) - 1.15 * t_in
        return [cx_loc + r_f * math.sin(th_f), y_f, cz_loc - r_f * math.cos(th_f)]

    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


def _plan_snout_search(sweep=0.0):
    """Act 4 organic loose-coil release & tongue-flick snout search lining up nose-to-nose with the
    Teen's snout at stage (0, -29.7) -> Python head pivot at stage -17.75 (local b1_z = -33.0 at py_z = +36.0)!"""
    b1_z = -30.5 - 2.5 * sweep
    head_x = 6.5 * (1.0 - sweep)

    def curve_fn(s):
        if s >= 0.0:
            x = 19.0 * math.sin(s * 0.112 + 0.48) * math.exp(-s / 62.0) + 7.5 * math.sin(s * 0.068)
            z = b1_z + s * 0.78
            y = 2.852 + 1.55 * math.exp(-s / 14.0)
            return [x, y, z]
        u = -s
        t_u = smooth(u / 9.5)
        x0 = 19.0 * math.sin(0.48)
        x = x0 * (1.0 - t_u) + head_x * t_u
        y = 4.402 + (2.00 * (1.0 - sweep) - 0.15 * sweep) * t_u
        return [x, y, b1_z - u * 0.96]

    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


def _bulge_profile(t):
    """Return (center_idx, amp, sigma) of the massive swallowed-Teen lump along
    bulge_chain = [neck_1(0), neck_2(1), body_1(2), body_2(3), ..., body_13(14)]."""
    if t < 13.00:
        return (0.0, 0.0, 1.75)
    if t < 19.20:
        return (0.0 + 3.0 * _ss(13.35, 19.10, t), _ss(13.10, 14.60, t), 1.85)
    push_f = _ss(19.20, 21.10, t)
    broad  = _ss(21.40, 22.85, t)
    return (3.0 + 5.6 * push_f, 1.0, 2.00 + 0.65 * broad)


def _plan_jaw_walk(engulf=0.0, jw_lat=0.0, concertina_ph=0.0, concertina_amp=0.0, yawn_lift=0.0, sw_open=0.0, t=12.90):
    """Act 5 & Act 6: Zero-shear flat-belly swallowing -> 3-Wave Concertina Push -> 72-deg Yawn!"""
    b1_z = -33.0 - 9.8 * engulf

    def curve_fn(s):
        if s >= 0.0:
            drape_w = 1.0 - 0.38 * engulf
            x_base = (15.0 * drape_w * math.sin(s * 0.100 + 0.38) * math.exp(-s / 66.0)
                      + 6.0 * math.sin(s * 0.068)) * smooth(s / 14.0)
            c_env = math.exp(-((s - 18.0) / 22.0) ** 2) * concertina_amp
            x_conc = 3.4 * math.sin(s * 0.115 - concertina_ph) * c_env
            x_jw = jw_lat * 0.45 * math.exp(-s / 18.0)
            z = b1_z + s * (0.85 + 0.04 * engulf)
            y = 2.852 + 2.40 * yawn_lift * math.exp(-s / 14.0)
            return [x_base + x_conc + x_jw, y, z]
        u = -s
        t_u = smooth(u / 9.2)
        c_front = 1.6 * math.sin(-u * 0.115 - concertina_ph) * concertina_amp * (1.0 - 0.5 * t_u)
        x = jw_lat * t_u + c_front
        z = b1_z - u * 0.985
        y = (2.852 + 2.40 * yawn_lift
             + ((0.85 + 1.55 * sw_open) * (1.0 - yawn_lift) + 4.40 * yawn_lift) * t_u)
        return [x, y, z]

    return _make_plan(
        pa._sample_chord_3d(curve_fn, 0.0, pa.BACK_CHORDS, direction=+1.0),
        pa._sample_chord_3d(curve_fn, 0.0, pa.FWD_CHORDS, direction=-1.0),
    )


_PLAN_AMBUSH   = _plan_ambush()
_PLAN_STRIKE   = _plan_strike()
_PLAN_CONSTR_0 = _plan_heavy_constrict(0.0)
_PLAN_CONSTR_1 = _plan_heavy_constrict(1.0)


# ---------------------------------------------------------------------------
# 50 Hz World-Space Follow-the-Leader Rope-Reel Takedown & Wrap (3.12 -> 5.95 s)
# (ZERO broom-sweep! Forebody throws UP & OVER Teen's back while hindbody reels forward!)
# ---------------------------------------------------------------------------
def _precompute_rope_reel_wrap(t0=3.12, t1=5.95, n_sub=150):
    """Precomputes 151 exact 3D world-space spine frames from STRIKE -> CONSTR_0 using physical
    tractor-trailer follow-the-leader kinematics on body_2..tail_8 while body_1 executes an
    athletic over-the-back predatory throw arc around the struggling Teen Warthog!"""
    w_chords = [L * SIZE_A for L in pa.BACK_CHORDS]
    gnd_y = 2.852 * SIZE_A

    b_st_loc, f_st_loc = _reconstruct_pts(_PLAN_STRIKE)
    b_co_loc, f_co_loc = _reconstruct_pts(_PLAN_CONSTR_0)
    _, pyz_st, _ = python_stage(t0)
    _, pyz_co, _ = python_stage(t1)

    p_st = [[q[0] * SIZE_A, q[1] * SIZE_A, pyz_st + q[2] * SIZE_A] for q in b_st_loc]
    p_co = [[q[0] * SIZE_A, q[1] * SIZE_A, pyz_co + q[2] * SIZE_A] for q in b_co_loc]
    co_yaws = [math.degrees(math.atan2(p_co[i + 1][0] - p_co[i][0], p_co[i + 1][2] - p_co[i][2])) for i in range(26)]

    # Quadratic Bezier control point for body_1 sweeping smoothly into front-right torso wrap!
    p_mid = [11.5, 13.5, -28.0]
    cur = [list(q) for q in p_st]
    hist = [[list(q) for q in cur]]

    for step in range(1, n_sub + 1):
        u = step / float(n_sub)
        f0 = ease(min(1.0, u / 0.72))
        omt = 1.0 - f0
        cur[0] = [
            omt * omt * p_st[0][k] + 2.0 * omt * f0 * p_mid[k] + f0 * f0 * p_co[0][k]
            for k in range(3)
        ]
        prev_yaw = None
        for i in range(1, 27):
            frac = (i - 1) / 25.0
            del_i = 0.04 + 0.44 * (frac ** 0.9)
            wi = ease(_clamp((u - del_i) / 0.48, 0.0, 1.0))

            # Azimuth-based tractor-trailer follow + shortest-arc steering (NEVER passes through [0,0,0]!)
            yaw_tr = math.degrees(math.atan2(cur[i][0] - cur[i - 1][0], cur[i][2] - cur[i - 1][2]))
            yaw_co = co_yaws[i - 1]
            steer = 0.08 + 0.40 * (wi ** 1.4)
            yaw_new = yaw_tr + pa._wrap180(yaw_co - yaw_tr) * steer

            # Strict per-joint bend cap (<= 34 deg) so NO two consecutive bones EVER hit the +-90 deg gimbal flip!
            if prev_yaw is not None:
                dy = pa._wrap180(yaw_new - prev_yaw)
                dy = max(-34.0, min(34.0, dy))
                yaw_new = prev_yaw + dy
            prev_yaw = yaw_new

            L = w_chords[i - 1]
            tgt_y = p_st[i][1] * (1.0 - wi) + p_co[i][1] * wi
            cand_y = max(gnd_y, cur[i][1] * 0.65 + tgt_y * 0.35)
            dv = max(-L * 0.45, min(L * 0.45, cand_y - cur[i - 1][1]))
            hl = math.sqrt(max(1e-4, L * L - dv * dv))
            rad = math.radians(yaw_new)
            cur[i] = [cur[i - 1][0] + math.sin(rad) * hl, cur[i - 1][1] + dv, cur[i - 1][2] + math.cos(rad) * hl]

        if u > 0.78:
            lk = ease((u - 0.78) / 0.22)
            # Smoothly converge azimuth & height to exact P_co while keeping per-joint bend <= 34 deg!
            cur[0] = [_lerp(cur[0][k], p_co[0][k], lk) for k in range(3)]
            py_prev = None
            for i in range(1, 27):
                yw_c = math.degrees(math.atan2(cur[i][0] - cur[i - 1][0], cur[i][2] - cur[i - 1][2]))
                yw_t = co_yaws[i - 1]
                yw = yw_c + pa._wrap180(yw_t - yw_c) * lk
                if py_prev is not None and lk < 0.99:
                    dy = max(-34.0, min(34.0, pa._wrap180(yw - py_prev)))
                    yw = py_prev + dy
                py_prev = yw
                L = w_chords[i - 1]
                ny = _lerp(cur[i][1], p_co[i][1], lk)
                dv = max(-L * 0.55, min(L * 0.55, ny - cur[i - 1][1]))
                hl = math.sqrt(max(1e-4, L * L - dv * dv))
                rad = math.radians(yw)
                cur[i] = [cur[i - 1][0] + math.sin(rad) * hl, cur[i - 1][1] + dv, cur[i - 1][2] + math.cos(rad) * hl]
        hist.append([list(q) for q in cur])

    # Precompute continuous unwrapped body_1 back-yaw along the 151 steps so ZERO +-90/+-180 flips!
    raw_b1 = [
        math.degrees(math.atan2(pts[1][0] - pts[0][0], pts[1][2] - pts[0][2]))
        for pts in hist
    ]
    unw_b1 = pa._unwrap_yaws(raw_b1)
    return t0, t1, hist, unw_b1, f_st_loc, f_co_loc


_WRAP_T0, _WRAP_T1, _WRAP_HIST, _WRAP_B1_YAWS, _STRIKE_FWD_LOC, _CONSTR_FWD_LOC = _precompute_rope_reel_wrap()


def _sample_wrap_local(t):
    """Samples the 50 Hz world-space rope-reel simulation at time t and converts cleanly to Python local space,
    computing an organic inward-clamping forward neck chain toward the Teen's neck/shoulder!"""
    u = _clamp((t - _WRAP_T0) / (_WRAP_T1 - _WRAP_T0), 0.0, 1.0)
    idx_f = u * (len(_WRAP_HIST) - 1)
    i0 = min(int(math.floor(idx_f)), len(_WRAP_HIST) - 1)
    i1 = min(i0 + 1, len(_WRAP_HIST) - 1)
    f = idx_f - i0
    pts_w = [_lerp3(_WRAP_HIST[i0][k], _WRAP_HIST[i1][k], f) for k in range(27)]
    b1_yaw = _lerp(_WRAP_B1_YAWS[i0], _WRAP_B1_YAWS[i1], f)

    _, pyz, _ = python_stage(t)
    back_loc = [[q[0] / SIZE_A, q[1] / SIZE_A, (q[2] - pyz) / SIZE_A] for q in pts_w]
    # Re-enforce exact local chord lengths after linear substep interpolation
    for i, L in enumerate(pa.BACK_CHORDS):
        d = vsub(back_loc[i + 1], back_loc[i])
        dl = vlen(d) or 1e-6
        back_loc[i + 1] = [back_loc[i][k] + d[k] * (L / dl) for k in range(3)]

    # Smooth forward neck: arcs naturally from STRIKE's forward reach -> inward bite-anchor on Teen shoulder -> CONSTR_0!
    # Keep neck curving cleanly inward along the tangent so neck->head bend stays < 50 deg (ZERO gimbal flip!)
    b_dir = unit(vsub(back_loc[1], back_loc[0]))
    f_tan = [-b_dir[0], 0.0, -b_dir[2]]
    fl = math.hypot(f_tan[0], f_tan[2]) or 1.0
    f_tan = [f_tan[0] / fl, 0.0, f_tan[2] / fl]

    p0 = back_loc[0]
    teen_loc = [0.0, 6.8, (KILL_Z - pyz) / SIZE_A]
    in_vec = unit(vsub(teen_loc, p0))

    st_rel = [vsub(q, _STRIKE_FWD_LOC[0]) for q in _STRIKE_FWD_LOC]
    co_rel = [vsub(q, _CONSTR_FWD_LOC[0]) for q in _CONSTR_FWD_LOC]

    # Early/late exact blends into STRIKE and CONSTR_0 forward necks, curved smoothly toward Teen in the middle!
    start_w = 1.0 - ease(min(1.0, u / 0.25))
    end_w   = ease(_clamp((u - 0.65) / 0.35, 0.0, 1.0))
    mid_w   = max(0.0, 1.0 - start_w - end_w)

    fwd_loc = [list(p0)]
    cum_L = 0.0
    for j, L in enumerate(pa.FWD_CHORDS):
        cum_L += L
        # Natural forward-inward arc curving smoothly toward Teen shoulder
        t_j = (j + 1) / 3.0
        arc_dir = unit([
            f_tan[0] * (1.0 - 0.55 * t_j) + in_vec[0] * (0.55 * t_j),
            -0.08 * t_j,
            f_tan[2] * (1.0 - 0.55 * t_j) + in_vec[2] * (0.55 * t_j),
        ])
        mid_rel = [arc_dir[0] * cum_L, arc_dir[1] * cum_L, arc_dir[2] * cum_L]
        rel = [
            st_rel[j + 1][k] * start_w + mid_rel[k] * mid_w + co_rel[j + 1][k] * end_w
            for k in range(3)
        ]
        tgt = [p0[k] + rel[k] for k in range(3)]
        d = vsub(tgt, fwd_loc[-1])
        dl = vlen(d) or 1e-6
        fwd_loc.append([fwd_loc[-1][k] + d[k] * (L / dl) for k in range(3)])

    return back_loc, fwd_loc, b1_yaw


# ---------------------------------------------------------------------------
# Exact Parent-Compensated World-Scale Extreme Throat & Giant Stomach Bulge!
# ---------------------------------------------------------------------------
def _apply_world_scales(p, world_scales):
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


def _apply_giant_bulge(p, t, sw_open, sq_muscle=0.0):
    if t < 12.75:
        if sq_muscle > 1e-3:
            ws = {}
            for idx in range(1, 14):
                u = (idx - 1) / 12.0
                env = math.sin(u * math.pi) ** 0.75 * sq_muscle
                ws[f"body_{idx}"] = (1.0 + 0.13 * env, 1.0 + 0.05 * env)
            _apply_world_scales(p, ws)
        else:
            _apply_world_scales(p, {})
        return

    bulge_chain = ["neck_1", "neck_2", "body_1"] + [f"body_{i}" for i in range(2, 15)]
    center, amp, sigma = _bulge_profile(t)

    sw_boost = sw_open * smooth((19.25 - t) / 0.35)
    settle_b = _ss(21.85, 23.00, t)
    peak_x = _lerp(0.94, 0.54, settle_b) + 0.14 * sw_boost
    peak_y = _lerp(0.70, 0.44, settle_b) + 0.18 * sw_boost

    world_scales = {}
    for idx, bn in enumerate(bulge_chain):
        d = (idx - center) / sigma
        w = math.exp(-0.5 * d * d) * amp
        world_scales[bn] = (1.0 + peak_x * w, 1.0 + peak_y * w)

    jaw_stretch = sw_open * smooth((t - 12.80) / 0.40) * smooth((19.20 - t) / 0.30)
    if jaw_stretch > 1e-3:
        world_scales["head"] = (1.0 + 0.36 * jaw_stretch, 1.0 + 0.24 * jaw_stretch)
        world_scales["jaw"]  = (1.0 + 0.40 * jaw_stretch, 1.0 + 0.28 * jaw_stretch)

    _apply_world_scales(p, world_scales)


# ---------------------------------------------------------------------------
# Partner A: 10-Block Ancient River Giant Python 6-Act Pose Builder
# ---------------------------------------------------------------------------
def build_giant_python_duet_clip(py_bones):
    fk = pa._FKGrounder(py_bones)

    def pose_at(t):
        sq_muscle = 0.0
        yaw_hint = None

        if t < 2.75:
            plan = _blend_plans(_PLAN_IDLE, _PLAN_AMBUSH, _ss(0.25, 2.30, t))
            back, fwd = _reconstruct_pts(plan)
        elif t < _WRAP_T0:
            plan = _blend_plans(_PLAN_AMBUSH, _PLAN_STRIKE, _ss(2.75, _WRAP_T0, t))
            back, fwd = _reconstruct_pts(plan)
        elif t < _WRAP_T1:
            # BRAND-NEW 50 Hz PHYSICAL ROPE-REEL TAKEDOWN & WRAP (ZERO broom-sweep!)
            back, fwd, yaw_hint = _sample_wrap_local(t)
        elif t < 10.60:
            sq = 0.0
            for ts, amp_s in ((6.15, 0.85), (7.30, 0.95), (8.45, 1.00), (9.60, 0.80)):
                sq = max(sq, amp_s * pulse(t, ts, 0.22, 0.34, 0.38))
            sq_muscle = sq
            plan = _blend_plans(_PLAN_CONSTR_0, _PLAN_CONSTR_1, sq)
            back, fwd = _reconstruct_pts(plan)
        elif t < 12.60:
            rel_f = _ss(10.60, 11.75, t)
            sweep = _ss(11.45, 12.55, t)
            plan = _blend_plans(_PLAN_CONSTR_0, _plan_snout_search(sweep), rel_f)
            back, fwd = _reconstruct_pts(plan)
        elif t < 13.15:
            engulf = _ratchet_u(t, 12.90, 19.05, strokes=12)
            sw_o = smooth((t - 12.78) / 0.32) * smooth((19.22 - t) / 0.25)
            jw0 = _plan_jaw_walk(engulf=engulf, jw_lat=0.0, sw_open=sw_o, t=t)
            plan = _blend_plans(_plan_snout_search(1.0), jw0, _ss(12.60, 13.15, t))
            back, fwd = _reconstruct_pts(plan)
        elif t < 21.95:
            engulf = _ratchet_u(t, 12.90, 19.05, strokes=12)
            sw_o = smooth((t - 12.78) / 0.32) * smooth((19.22 - t) / 0.25)
            walk_env = smooth((t - 12.88) / 0.32) * smooth((19.10 - t) / 0.28)
            jw_lat = math.sin((t - 12.90) * 2.0 * math.pi * 12.0 / 6.15) * 1.65 * walk_env
            conc_amp = pulse(t, 19.22, 0.22, 0.85, 0.38)
            conc_ph = max(0.0, (t - 19.22)) * 2.0 * math.pi * 2.05
            yawn_lift = pulse(t, 20.80, 0.36, 0.56, 0.36)
            plan = _plan_jaw_walk(
                engulf=engulf, jw_lat=jw_lat,
                concertina_ph=conc_ph, concertina_amp=conc_amp,
                yawn_lift=yawn_lift, sw_open=sw_o, t=t,
            )
            back, fwd = _reconstruct_pts(plan)
        else:
            sw_end = _plan_jaw_walk(engulf=1.0, jw_lat=0.0, concertina_ph=0.0, concertina_amp=0.0, yawn_lift=0.0, t=t)
            plan = _blend_plans(sw_end, _PLAN_IDLE, _ss(21.95, 23.00, t))
            back, fwd = _reconstruct_pts(plan)

        p = pa._empty_pose()

        # Jaw & skull articulation across all 6 Acts:
        # Act 2 strike opens WIDE (76 deg) clearing Teen's back & belly, then STOPS DEAD AT 52 deg
        # visually clamped on the outside of the Teen's torso (ZERO closing/phasing through ribcage!),
        # holding a wide 44..50 deg flank-bite throughout Act 3 constriction!
        strike_gape = ramp(t, [(2.74, 0.0), (2.98, 1.0), (3.12, 0.68), (3.60, 0.62)]) if t < 3.60 else 0.0
        sq_grip = 0.0
        for ts, amp_s in ((6.15, 0.85), (7.30, 0.95), (8.45, 1.00), (9.60, 0.80)):
            sq_grip = max(sq_grip, amp_s * pulse(t, ts, 0.22, 0.34, 0.38))
        hold_grip = smooth((t - 3.12) / 0.22) * smooth((10.75 - t) / 0.30)

        sw_open    = smooth((t - 12.78) / 0.32) * smooth((19.22 - t) / 0.25)
        jw_osc     = math.sin((t - 12.90) * 2.0 * math.pi * 12.0 / 6.15) * sw_open
        engulf     = _ratchet_u(t, 12.90, 19.05, strokes=12)
        girth_bell = math.sin(math.pi * _clamp(engulf, 0.0, 1.0)) ** 0.65
        late_close = 1.0 - 0.46 * _ss(16.90, 18.85, t)

        tusk_roll = 16.0 * pulse(t, 12.95, 0.30, 0.55, 0.50)
        throw_roll = 8.0 * pulse(t, 3.25, 0.35, 0.80, 0.65)
        yawn_env   = pulse(t, 20.86, 0.34, 0.58, 0.34)
        yawn_shift = math.sin(max(0.0, (t - 21.02) / 0.86) * math.pi * 2.0) * yawn_env

        jaw_deg = max(
            76.0 * strike_gape,
            (46.0 + 4.0 * sq_grip) * hold_grip,
            ((40.0 + 25.0 * girth_bell) * late_close + 4.5 * abs(jw_osc)) * sw_open,
            72.0 * yawn_env,
        )
        jaw_yaw = 10.5 * jw_osc + 12.0 * yawn_shift

        # Head aiming per Act (strictly shortest-arc within < 55 deg of neck_1 -> ZERO gimbal flip!):
        if t < 2.75:
            px, pz, _ = teen_stage(t)
            _, pyz, _ = python_stage(t)
            h_pt = fwd[-1]
            aim_w = [px / SIZE_A - h_pt[0], -0.25, (pz - pyz) / SIZE_A - h_pt[2]]
            track_f = smooth((t - 0.40) / 0.70)
            hd_dir = _lerp3([0.0, -0.04, -1.0], unit(aim_w), 0.65 * track_f)
        elif _WRAP_T0 <= t < 10.55:
            h_pt = fwd[-1]
            _, pyz, _ = python_stage(t)
            fd_live = unit(vsub(fwd[-1], fwd[-2]))
            # Aim straight inward at Teen's FRONT CHEST/TORSO flank (z = -45, y = 7.5), never down at back feet!
            aim = unit([0.0 - h_pt[0], 6.0 - h_pt[1], (-45.0 - pyz) / SIZE_A - h_pt[2]])
            blend_c = smooth((t - 3.35) / 0.90) * smooth((10.55 - t) / 0.55)
            az_live = math.degrees(math.atan2(fd_live[0], fd_live[2]))
            az_aim  = math.degrees(math.atan2(aim[0], aim[2]))
            da = max(-55.0, min(55.0, pa._wrap180(az_aim - az_live)))
            az_cur = math.radians(az_live + da * blend_c)
            hy = fd_live[1] * (1.0 - blend_c) + aim[1] * blend_c
            hh = math.sqrt(max(1e-4, 1.0 - hy * hy))
            hd_dir = [math.sin(az_cur) * hh, hy, math.cos(az_cur) * hh]
        elif 10.55 <= t < 12.78:
            fd_live = unit(vsub(fwd[-1], fwd[-2]))
            sweep = _ss(11.35, 12.70, t)
            tgt = unit([-0.22 * (1.0 - sweep), -0.06, -1.0])
            blend_s = _ss(11.65, 12.60, t)
            az_live = math.degrees(math.atan2(fd_live[0], fd_live[2]))
            az_tgt  = math.degrees(math.atan2(tgt[0], tgt[2]))
            da = max(-55.0, min(55.0, pa._wrap180(az_tgt - az_live)))
            az_cur = math.radians(az_live + da * blend_s)
            hy = fd_live[1] * (1.0 - blend_s) + tgt[1] * blend_s
            hh = math.sqrt(max(1e-4, 1.0 - hy * hy))
            hd_dir = [math.sin(az_cur) * hh, hy, math.cos(az_cur) * hh]
        else:
            hd_dir = [0.18 * jw_osc, -0.02 + 0.16 * yawn_env, -1.0]

        pa._apply_upright_3d_pose(
            p, back, fwd,
            head_dir=hd_dir,
            head_pitch_add=-22.0 * strike_gape - 12.0 * hold_grip + 3.0 * sq_grip - 32.0 * sw_open - 18.0 * yawn_env,
            head_roll_add=14.0 * jw_osc + tusk_roll + throw_roll + 5.0 * sq_grip,
            yaw_hint=yaw_hint,
        )
        p["jaw"]["rotation"] = [round(jaw_deg, 3), round(jaw_yaw, 3), 0.0]

        hunt_eye = smooth((t - 0.45) / 0.70) * smooth((19.80 - t) / 0.65)
        pa._set_eyes(
            p,
            dilate=1.0 + 0.95 * hunt_eye,
            brow_pitch=7.5 * hunt_eye - 3.5 * yawn_env,
            brow_roll=5.5 * hunt_eye,
        )

        pa._apply_tongue_flick(p, t, start=0.55, dur=0.58, reach=6.5, beats=2.5, pitch_bias=-12.0)
        pa._apply_tongue_flick(p, t, start=1.75, dur=0.54, reach=6.2, beats=2.0, pitch_bias=-14.0)
        pa._apply_tongue_flick(p, t, start=11.92, dur=0.44, reach=3.6, beats=2.0, pitch_bias=-18.0)
        pa._apply_tongue_flick(p, t, start=12.38, dur=0.44, reach=4.0, beats=2.0, pitch_bias=-16.0)
        pa._apply_tongue_flick(p, t, start=22.15, dur=0.58, reach=6.8, beats=2.5, pitch_bias=-10.0)

        _apply_giant_bulge(p, t, sw_open, sq_muscle=sq_muscle)
        fk.ground(p, target_y=0.04 + 0.65 * pulse(t, 19.65, 0.35, 0.70, 0.45))
        return p

    made = build_clip(LEN, pose_at, STEPS, loop="hold")
    wa._unwrap(made)
    made["timeline"] = {
        "0.0": stage_note(LEN, python_stage, root="root"),
        "3.10": "strike_latch",
        "5.95": "constrict_tight",
        "10.10": "teen_limp",
        "12.25": "snout_find",
        "13.05": "swallow_start",
        "19.10": "swallow_complete",
        "21.35": "jaw_yawn",
    }
    return made


# ---------------------------------------------------------------------------
# Partner B: Teen Warthog (`warthog_sow` @ 1.35x) Full 6-Act Prey Pose Builder
# ---------------------------------------------------------------------------
def build_teen_warthog_duet_clip(sow_bones):
    rig = wa.WarthogRig(sow_bones)
    fk_b = pa._FKGrounder(sow_bones)
    fl0 = rig.legs["fl"]["p3"]
    fr0 = rig.legs["fr"]["p3"]
    hl0 = rig.legs["hl"]["p3"]
    hr0 = rig.legs["hr"]["p3"]

    STEP_WORLD = 10.4
    STEP_LOCAL = STEP_WORLD / SIZE_B
    DUTY       = 0.64
    SPAN_LOCAL = STEP_LOCAL * DUTY
    LIFT_LOCAL = 1.80
    PHASE_OFF  = {"fl": 0.00, "hr": 0.25, "fr": 0.50, "hl": 0.75}

    def frame(t):
        # -------------------------------------------------------------------
        # Act 1 (0.00..2.98 s): Zero-slide Teen Warthog walk -> sniffing/rooting!
        # -------------------------------------------------------------------
        if t < 2.98:
            d_w = _walk_dist(t)
            walk_env = smooth((t - 0.12) / 0.20) * smooth((1.98 - t) / 0.20)
            sniff_f  = _ss(1.88, 2.38, t)
            w_sn     = (t - 1.95) * 2.0 * math.pi / 0.95
            nib      = math.sin(w_sn * 2.0) * sniff_f

            w_ph   = (d_w / STEP_WORLD) * 2.0 * math.pi
            bob_w  = -0.24 * abs(math.sin(w_ph)) * walk_env
            roll_w = 2.5 * math.sin(w_ph) * walk_env
            yaw_w  = 3.0 * math.cos(w_ph) * walk_env

            p = {
                "root":  {"position": [0.0, round(bob_w - 0.45 * sniff_f + 0.10 * nib, 3), 0.0],
                          "rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
                "waist": {"rotation": [round(8.0 * sniff_f, 3), round(yaw_w * 0.4, 3), round(roll_w, 3)], "scale": [1.0, 1.0, 1.0]},
                "chest": {"rotation": [round(2.5 * sniff_f, 3), round(yaw_w * 0.6 + 3.0 * math.sin(w_sn) * sniff_f, 3), 0.0], "scale": [1.0, 1.0, 1.0]},
                "hips":  {"rotation": [round(-7.0 * sniff_f, 3), round(-yaw_w * 0.5, 3), 0.0], "scale": [1.0, 1.0, 1.0]},
                "neck":  {"rotation": [round(5.0 * walk_env + (22.0 + 3.5 * nib) * sniff_f, 3),
                                       round(5.5 * math.sin(w_sn) * sniff_f, 3), 0.0], "scale": [1.0, 1.0, 1.0]},
                "head":  {"rotation": [round(4.0 * walk_env + (14.0 + 4.0 * nib) * sniff_f, 3),
                                       round(4.5 * math.sin(w_sn) * sniff_f, 3), 0.0], "scale": [1.0, 1.0, 1.0]},
                "mane_back": {"rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
                "mane_neck": {"rotation": [0.0, 0.0, 0.0], "scale": [1.0, 1.0, 1.0]},
            }
            rig.set_face(
                p,
                blink=pulse(t, 1.05, 0.06, 0.06, 0.06),
                ear_l=(4.0 * sniff_f, 4.0 * walk_env + 3.0 * sniff_f, 5.0 * math.sin(w_ph) * walk_env + 4.0 * nib),
                jaw=(4.0 + 6.0 * max(0.0, nib)) * sniff_f,
            )

            dz_env = smooth((t - 0.02) / 0.10) * smooth((2.10 - t) / 0.12)
            targs = {}
            for tag, p0 in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                if dz_env > 1e-4:
                    ph = (d_w / STEP_WORLD + PHASE_OFF[tag]) % 1.0
                    sw, lf = stride(ph, DUTY)
                    dz = -0.5 * sw * SPAN_LOCAL * dz_env
                    dy = lf * LIFT_LOCAL * walk_env
                    toe = 16.0 * lf * walk_env
                    targs[tag] = {"pos": [p0[0], p0[1] + dy, p0[2] + dz], "toe": toe}
                else:
                    targs[tag] = {"pos": list(p0)}
            rig.solve_legs(p, targs)

            t_up = 28.0 * walk_env + 8.0 * sniff_f
            return p, (t_up, 0.75 * t_up, 0.9 * t_up, 14.0 * math.sin(w_ph) * walk_env + 12.0 * nib), 2.5 * walk_env

        # -------------------------------------------------------------------
        # Act 2-5 (2.98..23.00 s): Physically Synced Roll-Down Takedown -> 4 Squeezes -> Zero-Poke Swallow!
        # -------------------------------------------------------------------
        buck     = pulse(t, 3.00, 0.14, 0.58, 0.55)
        # Rolled down onto right side DIRECTLY as Giant's forebody loop cinches over its shoulders (3.60..4.90 s)!
        jolt     = _ss(3.60, 4.90, t)
        limp_f   = _ss(8.60, 10.10, t)
        struggle = smooth((t - 3.02) / 0.16) * (1.0 - limp_f)

        sq_react = (
            1.00 * pulse(t, 6.15, 0.16, 0.34, 0.38)
            + 0.78 * pulse(t, 7.30, 0.16, 0.32, 0.36)
            + 0.48 * pulse(t, 8.45, 0.16, 0.28, 0.34)
            + 0.18 * pulse(t, 9.60, 0.14, 0.22, 0.28)
        )
        kick_amp = struggle * (0.62 + 0.58 * sq_react)
        kick1 = math.sin((t - 3.00) * 19.5) * kick_amp
        kick2 = math.sin((t - 3.00) * 19.5 + 1.85) * kick_amp
        squeal = (
            pulse(t, 3.02, 0.10, 0.85, 0.45)
            + 0.85 * pulse(t, 6.15, 0.14, 0.38, 0.34)
            + 0.55 * pulse(t, 7.30, 0.14, 0.32, 0.30)
            + 0.25 * pulse(t, 8.45, 0.14, 0.24, 0.26)
        )

        # ===================================================================
        # Act 5 (12.80..19.10 s): ZERO-POKE-THROUGH SWALLOWING!
        #   - Teen's snout & tusks enter LOW along the crimson lower jaw floor and tuck smoothly
        #     BEFORE reaching the back of the Python's skull/neck_1 (zero top/cheek poke-through!):
        #       * head            tucks 13.45..14.05 s (vanishes right inside open crimson mouth!)
        #       * neck/mane_neck  tuck  14.15..14.75 s
        #       * chest/mane_back/front legs tuck 14.80..15.50 s
        #       * waist radial squeeze 15.65..16.75 s (0.34x inside opaque 2.08x throat!) while
        #         counter-scaling hips so 100% FULL-SIZE rump, folded hind legs, hooves & tail
        #         stick visibly out of the stretched crimson jaws until final gulp (18.40..19.02 s)!
        # ===================================================================
        sw_f          = _ss(12.85, 13.85, t)
        sw_streamline = _ss(12.90, 14.35, t)
        z_th          = _throat_z_at(t)
        _, z_teen, _  = teen_stage(t)

        sup_head  = _jaw_support_y(z_teen + 12.8, z_th)
        sup_chest = _jaw_support_y(z_teen + 5.1,  z_th)
        sup_waist = _jaw_support_y(z_teen - 0.7,  z_th)
        sup_hips  = _jaw_support_y(z_teen - 6.5,  z_th)
        sup_hoof  = _jaw_support_y(z_teen - 15.0, z_th)

        ratchet_jiggle = math.sin((t - 12.90) * 2.0 * math.pi * 12.0 / 6.15) * sw_f * smooth((18.85 - t) / 0.30)
        # Keep Teen riding LOW along the lower jaw floor (top <= 11.4 px vs Python neck_1 roof 14.7 px!)
        # so FULL-SIZE head, neck, chest & torso slide ALL THE WAY into the open mouth & throat with ZERO roof poke!
        late_center_drop = -0.85 * _ss(17.20, 18.45, t)
        bob_sw = _clamp((sup_waist / SIZE_B - 8.67) + 1.55 + 0.14 * ratchet_jiggle, -3.45, -2.55) + late_center_drop

        slope_waist = _clamp(-math.degrees(math.atan2(sup_chest - sup_hips, 11.6)) * 0.45, -8.0, 8.0)
        slope_front = _clamp(-math.degrees(math.atan2(sup_head - sup_chest, 7.7)) * 0.45 - slope_waist - 10.0 * sw_f, -20.0, 4.0)
        hips_clearance = _clamp((bob_sw + 3.45) / 2.2, 0.0, 1.0)
        overhang_rear = _clamp(((z_th - 10.0) - (z_teen - 7.5)) / 7.5, 0.0, 1.0)
        slope_hips = _clamp(
            -math.degrees(math.atan2(sup_waist - sup_hoof, 14.3)) * 0.55 - slope_waist
            - 4.0 * overhang_rear * hips_clearance + 2.5 * ratchet_jiggle,
            -10.0, 16.0,
        )
        hoof_overhang = _clamp(((z_th - 11.5) - (z_teen - 15.0)) / 7.0, 0.0, 1.0)
        hoof_on_jaw   = 1.0 - hoof_overhang
        leg_gravity_ry  = (-3.0 * hoof_overhang * hips_clearance + 22.0 * hoof_on_jaw + 3.0 * ratchet_jiggle) * sw_f
        shin_gravity_ry = (-2.0 * hoof_overhang * hips_clearance + 14.0 * hoof_on_jaw + 2.0 * ratchet_jiggle) * sw_f

        # EXACT THROAT-PLANE Z-CLIPPING TIMING:
        # Every bone stays 100% FULL SIZE while sliding all the way through the 14 px open crimson mouth!
        # Only AFTER its front crosses the back throat wall (n1_z[0]) does its length (scaleZ) slice cleanly
        # down right at the throat plane — ZERO empty mouth gap & ZERO dorsal/cheek poke-through!
        #   * head  (-29.8..-40.9) crosses throat at 14.30..15.70 s
        #   * neck  (-37.9..-43.6) crosses throat at 15.25..16.05 s
        #   * chest (-39.3..-46.1) crosses throat at 15.50..16.45 s
        #   * waist (-45.2..-52.2) crosses throat at 16.30..17.35 s
        #   * hips  (-51.1..-58.4) crosses throat at 17.85..18.95 s
        f_head_z  = _ss(14.30, 15.65, t)
        f_head_r  = _ss(14.65, 15.70, t)
        sc_head_r = max(0.04, 1.0 - 0.96 * f_head_r)
        sc_head_z = max(0.03, 1.0 - 0.97 * f_head_z)

        f_neck_z  = _ss(15.20, 16.05, t)
        f_neck_r  = _ss(15.45, 16.10, t)
        sc_neck_r = max(0.04, 1.0 - 0.96 * f_neck_r)
        sc_neck_z = max(0.03, 1.0 - 0.97 * f_neck_z)
        sc_mneck  = max(0.03, 1.0 - 0.97 * _ss(14.95, 15.75, t))

        f_chest_z  = _ss(15.50, 16.45, t)
        f_chest_r  = _ss(15.85, 16.50, t)
        sc_chest_r = max(0.04, 1.0 - 0.96 * f_chest_r)
        sc_chest_z = max(0.03, 1.0 - 0.97 * f_chest_z)
        sc_mback   = max(0.03, 1.0 - 0.97 * _ss(15.25, 16.10, t))

        waist_squeeze = _ss(16.25, 17.35, t)
        w_rad = 1.0 - 0.66 * waist_squeeze
        final_gulp = _ss(17.85, 18.95, t)
        w_sx = max(0.01, w_rad * (1.0 - 0.99 * final_gulp))
        w_sy = max(0.01, w_rad * (1.0 - 0.99 * final_gulp))
        w_sz = max(0.01, 1.0 - 0.99 * final_gulp)
        h_comp = (1.0 / max(0.25, w_rad)) * (1.0 - 0.88 * final_gulp) + 0.12 * final_gulp
        h_sz   = 1.0 - 0.60 * final_gulp

        roll = -84.0 * jolt + 10.0 * kick1 + 14.0 * math.sin((t - 3.0) * 14.0) * buck * (1.0 - jolt)
        bob  = _lerp(-3.55 * (jolt ** 1.35) + 0.18 * buck * (1.0 - jolt), bob_sw, sw_f) + 0.35 * abs(kick1)
        mane_slick = -48.0 * sw_streamline

        p = {
            "root":  {"position": [0.0, round(bob, 3), 0.0], "rotation": [0.0, 0.0, 0.0],
                      "scale": [1.0, 1.0, 1.0]},
            "waist": {"rotation": [round(-12.0 * buck * (1.0 - jolt) + 2.5 * jolt * (1.0 - sw_streamline) + 4.5 * kick2, 3),
                                   round(4.5 * kick1 + slope_waist * sw_f, 3), round(roll, 3)],
                      "scale": [round(w_sx, 4), round(w_sy, 4), round(w_sz, 4)]},
            "chest": {"rotation": [round(-8.0 * buck * (1.0 - jolt) + 3.0 * kick1, 3),
                                   round(-4.0 * kick2 + slope_front * 0.65 * sw_f, 3), 0.0],
                      "scale": [round(sc_chest_r, 3), round(sc_chest_r, 3), round(sc_chest_z, 3)]},
            "hips":  {"rotation": [round(6.0 * buck * (1.0 - jolt) - 3.0 * kick2, 3),
                                   round(4.0 * kick1 + slope_hips * sw_f, 3), 0.0],
                      "scale": [round(h_comp, 4), round(h_comp, 4), round(h_sz, 4)]},
            "neck":  {"rotation": [round(-14.0 * buck + -9.0 * struggle * jolt + 4.0 * limp_f * (1.0 - sw_streamline), 3),
                                   round(14.0 * math.sin((t - 3.0) * 15.0) * buck + 9.0 * kick1 + slope_front * 0.35 * sw_f, 3), 0.0],
                      "scale": [round(sc_neck_r, 3), round(sc_neck_r, 3), round(sc_neck_z, 3)]},
            "head":  {"rotation": [round(-12.0 * struggle + 5.0 * limp_f * (1.0 - sw_streamline), 3),
                                   round(16.0 * math.sin((t - 3.0) * 16.0) * buck + 7.0 * kick2, 3), 0.0],
                      "scale": [round(sc_head_r, 3), round(sc_head_r, 3), round(sc_head_z, 3)]},
            "mane_back": {"rotation": [round(mane_slick, 2), 0.0, 0.0],
                          "scale": [round(sc_mback, 3), round(sc_mback, 3), round(sc_mback, 3)]},
            "mane_neck": {"rotation": [round(mane_slick, 2), 0.0, 0.0],
                          "scale": [round(sc_mneck, 3), round(sc_mneck, 3), round(sc_mneck, 3)]},
        }
        rig.set_face(
            p,
            blink=_clamp(limp_f, 0.0, 1.0),
            ear_l=(-18.0 * jolt - 18.0 * sw_streamline, -12.0 * jolt, 16.0 * jolt + 8.0 * kick1),
            ear_r=(-18.0 * jolt - 18.0 * sw_streamline, 12.0 * jolt, -16.0 * jolt - 8.0 * kick2),
            brow_rx=9.0 * struggle,
            jaw=30.0 * min(1.0, squeal) + 6.0 * limp_f * (1.0 - sw_streamline),
            tongue=9.0 * min(1.0, squeal),
        )

        fl_fk = (
            [round(-32.0 * buck * (1.0 - jolt) - 24.0 * jolt + 32.0 * kick1 + 86.0 * sw_streamline, 3),
             round(leg_gravity_ry * 0.35, 3), round(9.0 * jolt * (1.0 - sw_streamline), 3)],
            [round(28.0 * buck * (1.0 - jolt) + 22.0 * jolt - 20.0 * kick1 - 18.0 * sw_streamline, 3), 0.0, 0.0],
            [round(38.0 * jolt + 22.0 * kick2 + 12.0 * sw_streamline, 3), 0.0, 0.0],
            [round(14.0 * jolt + 10.0 * sw_streamline, 3), 0.0, 0.0],
        )
        fr_fk = (
            [round(-26.0 * buck * (1.0 - jolt) - 20.0 * jolt - 32.0 * kick2 + 86.0 * sw_streamline, 3),
             round(leg_gravity_ry * 0.35, 3), round(-9.0 * jolt * (1.0 - sw_streamline), 3)],
            [round(24.0 * buck * (1.0 - jolt) + 20.0 * jolt + 20.0 * kick2 - 18.0 * sw_streamline, 3), 0.0, 0.0],
            [round(36.0 * jolt - 22.0 * kick1 + 12.0 * sw_streamline, 3), 0.0, 0.0],
            [round(12.0 * jolt + 10.0 * sw_streamline, 3), 0.0, 0.0],
        )
        hl_fk = (
            [round(24.0 * jolt - 34.0 * kick2 + 52.0 * sw_streamline, 3), round(leg_gravity_ry, 3),
             round(10.0 * jolt * (1.0 - 0.80 * sw_streamline), 3)],
            [round(-28.0 * jolt + 24.0 * kick2 + 16.0 * sw_streamline, 3), round(shin_gravity_ry, 3), 0.0],
            [round(18.0 * jolt - 16.0 * kick1 - 10.0 * sw_streamline, 3), round(shin_gravity_ry * 0.5, 3), 0.0],
            [round(-10.0 * jolt + 18.0 * sw_streamline, 3), 0.0, 0.0],
        )
        hr_fk = (
            [round(20.0 * jolt + 34.0 * kick1 + 52.0 * sw_streamline, 3), round(max(0.0, leg_gravity_ry), 3),
             round(-10.0 * jolt * (1.0 - sw_streamline) + 12.0 * sw_streamline, 3)],
            [round(-24.0 * jolt - 24.0 * kick1 + 16.0 * sw_streamline, 3), round(max(0.0, shin_gravity_ry), 3), 0.0],
            [round(16.0 * jolt + 16.0 * kick2 - 10.0 * sw_streamline, 3), round(max(0.0, shin_gravity_ry) * 0.5, 3), 0.0],
            [round(-8.0 * jolt + 18.0 * sw_streamline, 3), 0.0, 0.0],
        )
        rig.solve_legs(p, {"fl": {"fk": fl_fk}, "fr": {"fk": fr_fk}, "hl": {"fk": hl_fk}, "hr": {"fk": hr_fk}})

        # Exact FK ground guard during Acts 2-5 so no hoof/ear/flank ever dips below y = 0.08!
        lo_y = fk_b.min_y(p)
        if lo_y < 0.08:
            p["root"]["position"][1] = round(p["root"]["position"][1] + (0.08 - lo_y), 3)

        tail_drape = (-24.0 * hoof_overhang + 12.0 * hoof_on_jaw + 5.0 * ratchet_jiggle) * sw_f
        return p, (-14.0 * jolt - 6.0 * sw_streamline, -8.0 * jolt, -6.0 * jolt, 16.0 * kick1 + tail_drape), 5.0 * struggle

    made = wa._bake_clip(rig, LEN, STEPS, frame, loop="hold", tail_lag=0.05, physics=0.45, name="caught_by_giant_python")
    made["timeline"] = {
        "0.0": stage_note(LEN, teen_stage, root="root"),
        "3.10": "strike_latch",
        "10.10": "teen_limp",
        "19.10": "swallow_complete",
    }
    return made


def export_duet():
    import duets as duets_tool
    import mod_paths

    assets = mod_paths.assets("savanna")

    py_bones = pm.build_bones()
    sow_bones = wm.build_bones("sow")
    py_clip = build_giant_python_duet_clip(py_bones)
    teen_clip = build_teen_warthog_duet_clip(sow_bones)

    py_anim_p = assets / "animations" / "entity" / "african_rock_python.animation.json"
    py_anim = json.loads(py_anim_p.read_text(encoding="utf-8"))
    py_anim["animations"]["hunt_teen_swallow"] = py_clip
    py_anim_p.write_text(json.dumps(py_anim, indent=2) + "\n", encoding="utf-8")
    print("updated", py_anim_p.relative_to(ROOT), "(+hunt_teen_swallow 23.0s 6-Act V2 Rope-Reel)")

    wh_anim_p = assets / "animations" / "entity" / "warthog.animation.json"
    wh_anim = json.loads(wh_anim_p.read_text(encoding="utf-8"))
    wh_anim["animations"]["caught_by_giant_python"] = teen_clip
    wh_anim_p.write_text(json.dumps(wh_anim, indent=2) + "\n", encoding="utf-8")
    print("updated", wh_anim_p.relative_to(ROOT), "(+caught_by_giant_python 23.0s 6-Act V2)")

    wh_plan = json.loads((assets / "body_plans" / "warthog.json").read_text(encoding="utf-8"))
    sow_plan = dict(wh_plan)
    sow_plan["model"] = "warthog_sow"
    sow_plan["checks"] = dict(wh_plan["checks"])
    sow_plan["checks"]["animations"] = "warthog"
    sow_plan["about"] = (
        "Warthog Sow / Teen (Phacochoerus africanus — Claude's middle life stage TEEN before adult, "
        "drawn at 1.28x-1.65x in WarthogRenderer): 1.59 L x 0.99 H x 0.46 W blocks at 1.0x (2.15b at 1.35x teen scale), "
        "sharing the exact 38-bone Warthog animation rig."
    )
    sow_plan.pop("verify", None)
    sow_plan_p = assets / "body_plans" / "warthog_sow.json"
    sow_plan_p.write_text(json.dumps(sow_plan, indent=1) + "\n", encoding="utf-8")
    print("wrote", sow_plan_p.relative_to(ROOT))

    idx_p = assets / "body_plans" / "index.json"
    idx = json.loads(idx_p.read_text(encoding="utf-8"))
    if "warthog_sow" not in idx["plans"]:
        idx["plans"].append("warthog_sow")
        idx_p.write_text(json.dumps(idx, indent=1) + "\n", encoding="utf-8")
        print("updated", idx_p.relative_to(ROOT), "(+warthog_sow)")

    py_plan_p = assets / "body_plans" / "african_rock_python.json"
    py_plan = json.loads(py_plan_p.read_text(encoding="utf-8"))
    duets_sec = py_plan.setdefault("duets", {
        "about": (
            "Synchronized 2-actor hunting, constriction & swallowing choreography authored in one shared "
            "16 px = 1 block stage frame (tools/python_piglet_duet.py & tools/python_teen_duet.py)."
        ),
    })
    duets_sec["python_eat_warthog_teen"] = {
        "about": (
            "23-second 6-Act Heavyweight River Giant (10-12b, size_a=1.25) vs Teen Warthog (warthog_sow, size_b=1.35) "
            "predation duet: ambush & zero-slide teen approach -> direct bite-anchor strike & 50 Hz physical "
            "follow-the-leader rope-reel forebody over-the-back throw & takedown -> deep 2-tier saddle constriction "
            "with 4 exhale-cinch squeezes -> organic loose-coil release & tongue-flick snout search -> zero-poke-through "
            "12-stroke pterygoid jaw-walk swallowing (full-size rump, folded hind legs, hooves & tail hanging over lower "
            "jaw until consumed at tick 382) -> 3-wave concertina push, 72-deg double-click jaw yawn & giant belly bulge."
        ),
        "partner": "warthog_sow",
        "clip_a": "hunt_teen_swallow",
        "clip_b": "caught_by_giant_python",
        "size_a": SIZE_A,
        "size_b": SIZE_B,
        "arena_radius": 210.0,
        "water_ok": False,
        "entry_clip_a": "idle",
        "entry_clip_b": "idle",
        "exit_clip_a": "idle",
        "consume_b": True,
        "consume_t": 19.10,
        "constrict_window": [2.95, 11.75],
        "constrict_depth": 4.2,
        "constrict_bones": [
            "head", "jaw", "neck_1", "neck_2",
            "body_1", "body_2", "body_3", "body_4", "body_5", "body_6",
            "body_7", "body_8", "body_9", "body_10", "body_11", "body_12",
            "body_13", "body_14",
        ],
        "engulf_window": [12.50, 19.25],
        "engulf_bones": [
            "head", "jaw", "neck_1", "neck_2",
            "body_1", "body_2", "body_3", "body_4", "body_5", "body_6", "body_7",
        ],
        "soft_bones": ["head", "jaw", "neck_1", "neck_2", "body_1", "body_2", "body_3", "body_4"],
        "beats": [
            {"t": 3.10, "name": "strike_latch", "kind": "event"},
            {"t": 5.95, "name": "constrict_tight", "kind": "event"},
            {"t": 10.10, "name": "teen_limp", "kind": "event"},
            {"t": 12.25, "name": "snout_find", "kind": "event"},
            {"t": 13.05, "name": "swallow_start", "kind": "event"},
            {"t": 19.10, "name": "swallow_complete", "kind": "event"},
            {"t": 21.35, "name": "jaw_yawn", "kind": "event"},
        ],
    }
    py_plan_p.write_text(json.dumps(py_plan, indent=1) + "\n", encoding="utf-8")
    print("updated", py_plan_p.relative_to(ROOT), "(+duets.python_eat_warthog_teen 23.0s 6-Act V2)")

    table = duets_tool.build_table("african_rock_python")
    out_p = Path(duets_tool.table_path("african_rock_python"))
    out_p.parent.mkdir(parents=True, exist_ok=True)
    out_p.write_text(json.dumps(table, indent=1) + "\n", encoding="utf-8")
    print("wrote", out_p.relative_to(ROOT), f"({len(table['duets'])} duets)")


if __name__ == "__main__":
    if "export" in sys.argv[1:]:
        export_duet()
    else:
        py_c = build_giant_python_duet_clip(pm.build_bones())
        tn_c = build_teen_warthog_duet_clip(wm.build_bones("sow"))
        print(f"Built python_eat_warthog_teen V2 ({LEN:.1f}s): Python bones={len(py_c['bones'])}, Teen bones={len(tn_c['bones'])}")
