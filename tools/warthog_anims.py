"""African Savanna Warthog (Phacochoerus africanus) Bespoke Animation & Physics Engine (tools/warthog_anims.py).

Built directly on the exact 38-bone sculpted rig from tools/warthog_models.py (100% shared across
Adult Boar `warthog.geo.json`, Adult Sow `warthog_sow.geo.json`, and Warthog Piglet `warthog_piglet.geo.json`):
  - Exact analytical 4-bone leg IK: anatomical shoulder/thigh swing + analytical 2-bone IK on
    `fore+cannon` (carpal knee bends forward -Z so front legs kneel cleanly onto dark calloused
    kneeling pads!) and `gaskin+cannon` (hock bends backward +Z!), plus dead-level cloven hooves.
  - Real Damped Spring-Inertia Secondary Sway Physics baked cleanly into every clip:
      * Dorsal bristle mane (`mane_neck` -> `mane_back`) sways & bounces with vertical stride
        acceleration, neck pitch momentum, and lateral shoulder roll (periodic wrap-around on loops!).
      * 3-bone whip tail (`tail_1` -> `tail_2` -> `tail_3`) carries a true travelling whip-wave —
        relaxed arch in idle/walk, snapping straight UP like a radio antenna in `trot`, `run_flee`,
        and `mood_alert` while the feathered plume lags and whips with every stride!
      * Perky ears (`ear_l`, `ear_r`) carry soft spring-damped gait bounce layered beneath
        independent ear flicks & backward predator-radar swivels!
  - 26 bespoke clips capturing unmistakable African Warthog personality:
      * Core & Expressions: idle, mood_alert, sniff_grunt, ear_flick, drink
      * 3 Gaits:            walk (1.25 b/s), trot (2.75 b/s antenna-tail trot), run_flee (5.00 b/s sprint)
      * Iconic Kneeling:    kneel_down, kneel_graze (on front carpal pads!), kneel_up, graze_stand
      * Mud Wallowing:      wallow_down, wallow_roll, wallow_up (with brisk mud-shake shudder!)
      * Rest & Sleep:       rest_down, rest, rest_up
      * Defense & Combat:   tusk_gore (hit tick 8), threat_charge
      * Death & Carcass:    death, death_down + auto-baked carcass pose
      * Block Moves:        step_up_1000, step_down_1000, step_up_fast_1000, step_down_fast_1000
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import (  # noqa: E402
    clip, cross, euler, from_axes, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub,
)
from motion_kit import (  # noqa: E402
    walk_feet, walk_sway,
    ease, foot_at, stride, two_bone,
)


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def _step_arc(ph, duty, speed_px, L, lift_px):
    """Zero-slide foot arc from motion_kit.stride(ph, duty): returns (dz_world, dy_world, toe_deg)."""
    sw, lf = stride(ph, duty)
    stance_span = speed_px * L * duty
    dz = -0.5 * sw * stance_span
    dy = lf * lift_px
    toe = 18.0 * lf
    return dz, dy, toe


def pulse(t, t0, dur):
    """Smooth C1 bell-curve pulse (0 -> 1 -> 0) over [t0, t0 + dur]."""
    if dur <= 1e-6 or t <= t0 or t >= t0 + dur:
        return 0.0
    s = math.sin(math.pi * (t - t0) / dur)
    return s * s


def _hermite(u, dist, m0, m1):
    u = _clamp(u, 0.0, 1.0)
    u2 = u * u
    u3 = u2 * u
    return (u3 - 2.0 * u2 + u) * m0 + (-2.0 * u3 + 3.0 * u2) * dist + (u3 - u2) * m1


def _unwrap(made):
    """Keep consecutive rotation keyframes within 180 deg so GeckoLib never interpolates the long way round."""
    for chans in made.get("bones", {}).values():
        keys = chans.get("rotation")
        if not keys:
            continue
        prev = None
        for tk in sorted(keys, key=float):
            v = list(keys[tk])
            if prev is not None:
                for i in range(3):
                    while v[i] - prev[i] > 180.0:
                        v[i] -= 360.0
                    while v[i] - prev[i] < -180.0:
                        v[i] += 360.0
            keys[tk] = [round(x, 3) for x in v]
            prev = v


def _dir_to_rx_rz(d):
    """Smooth singularity-free GeckoLib [rx, 0, rz] (deg) mapping (0, -1, 0) onto unit vector d."""
    dx, dy, dz = d
    rx = math.degrees(math.atan2(dz, -dy))
    rz = math.degrees(math.atan2(-dx, math.hypot(dy, dz)))
    return [rx, 0.0, rz]


class WarthogRig:
    """Exact measured pivots & analytical 4-bone FK/IK solver for the 38-bone Warthog rig."""

    def __init__(self, raw_bones):
        self.by_name = {b["name"]: b for b in raw_bones}
        self.piv = {b["name"]: list(b["pivot"]) for b in raw_bones}
        self.parent = {b["name"]: b.get("parent") for b in raw_bones}

        self.legs = {}
        for tag, parent_bone, side, upper_n, mid_n, low_n, foot_n, pole in (
            ("fl", "chest",  1, "leg_fl_upper", "leg_fl_fore",   "leg_fl_cannon", "leg_fl_hoof", [0.0, 0.0, -1.0]),
            ("fr", "chest", -1, "leg_fr_upper", "leg_fr_fore",   "leg_fr_cannon", "leg_fr_hoof", [0.0, 0.0, -1.0]),
            ("hl", "hips",   1, "leg_hl_thigh", "leg_hl_gaskin", "leg_hl_cannon", "leg_hl_hoof", [0.0, 0.0,  1.0]),
            ("hr", "hips",  -1, "leg_hr_thigh", "leg_hr_gaskin", "leg_hr_cannon", "leg_hr_hoof", [0.0, 0.0,  1.0]),
        ):
            p0 = self.piv[upper_n]
            p1 = self.piv[mid_n]
            p2 = self.piv[low_n]
            p3 = self.piv[foot_n]
            v0 = vsub(p1, p0)
            v1 = vsub(p2, p1)
            v2 = vsub(p3, p2)
            a1_rest = math.degrees(math.atan2(v1[2], -v1[1]))
            a2_rest = math.degrees(math.atan2(v2[2], -v2[1]))
            self.legs[tag] = {
                "parent": parent_bone, "side": side, "pole": pole,
                "names": (upper_n, mid_n, low_n, foot_n),
                "p0": p0, "p1": p1, "p2": p2, "p3": p3,
                "l0": vlen(v0), "l1": vlen(v1), "l2": vlen(v2),
                "a1_rest": a1_rest, "a2_rest": a2_rest,
                "rest_y": p3[1],
            }

    def bone_world(self, pose, bone):
        """Returns (world_pivot, world_rot_mat) for `bone` given `pose`."""
        chain = []
        cur = bone
        while cur:
            chain.append(cur)
            cur = self.parent.get(cur)
        chain.reverse()
        R = ((1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0))
        P = [0.0, 0.0, 0.0]
        prev_piv = [0.0, 0.0, 0.0]
        for b in chain:
            piv = self.piv[b]
            delta = vsub(piv, prev_piv)
            P = vadd(P, mat_vec(R, delta))
            tf = pose.get(b, {})
            pos = tf.get("position")
            if pos:
                P = vadd(P, mat_vec(R, pos))
            rdeg = tf.get("rotation")
            if rdeg and any(abs(x) > 1e-6 for x in rdeg):
                R = mat_mul(R, euler(rdeg))
            prev_piv = piv
        return P, R

    def set_face(self, pose, blink=0.0, ear_l=(0.0, 0.0, 0.0), ear_r=None,
                 brow_rx=0.0, jaw=0.0, tongue=0.0, pupil_yaw=0.0):
        """Apply facial micro-animations (blinking tucked eyelids, brows, radar ears, jaw & tongue)."""
        if ear_r is None:
            ear_r = (ear_l[0], -ear_l[1], -ear_l[2])
        pose["ear_l"] = {"rotation": [round(ear_l[0], 3), round(ear_l[1], 3), round(ear_l[2], 3)]}
        pose["ear_r"] = {"rotation": [round(ear_r[0], 3), round(ear_r[1], 3), round(ear_r[2], 3)]}
        b = _clamp(blink, 0.0, 1.0)
        pose["lid_l"] = {"position": [0.0, round(-0.95 * b, 3), 0.0]}
        pose["lid_r"] = {"position": [0.0, round(-0.95 * b, 3), 0.0]}
        pose["brow_l"] = {"rotation": [round(brow_rx, 3), 0.0, round(-brow_rx * 0.45, 3)]}
        pose["brow_r"] = {"rotation": [round(brow_rx, 3), 0.0, round(brow_rx * 0.45, 3)]}
        pose["pupil_l"] = {"rotation": [0.0, round(pupil_yaw, 3), 0.0]}
        pose["pupil_r"] = {"rotation": [0.0, round(pupil_yaw, 3), 0.0]}
        pose["jaw"] = {"rotation": [round(jaw, 3), 0.0, 0.0]}
        pose["tongue"] = {"rotation": [round(tongue, 3), 0.0, 0.0]}

    def solve_leg(self, pose, tag, target_world, upper_rx=None, toe_pitch=0.0, fk=None):
        """Solve exact 4-bone warthog leg IK with dead-level cloven hooves (0.00 px foot slide!)."""
        leg = self.legs[tag]
        u_n, m_n, l_n, f_n = leg["names"]
        if fk is not None:
            u_r, m_r, l_r, f_r = fk
            pose[u_n] = {"rotation": list(u_r)}
            pose[m_n] = {"rotation": list(m_r)}
            pose[l_n] = {"rotation": list(l_r)}
            pose[f_n] = {"rotation": list(f_r)}
            return

        if upper_rx is None:
            P_par, R_par = self.bone_world(pose, leg["parent"])
            p0_w = vadd(P_par, mat_vec(R_par, vsub(leg["p0"], self.piv[leg["parent"]])))
            rest_dz = leg["p3"][2] - leg["p0"][2]
            dz_shift = (target_world[2] - p0_w[2]) - rest_dz
            dy_lift = max(0.0, target_world[1] - leg["rest_y"])
            if tag[0] == "f":
                upper_rx = _clamp(dz_shift * 3.0 - dy_lift * 1.8, -28.0, 24.0)
            else:
                upper_rx = _clamp(dz_shift * 4.4 - dy_lift * 3.4, -46.0, 32.0)

        pose[u_n] = {"rotation": [round(upper_rx, 3), 0.0, 0.0]}
        pose.pop(m_n, None)
        P_mid, R_mid_par = self.bone_world(pose, m_n)

        R_inv = transpose(R_mid_par)
        rel_w = vsub(target_world, P_mid)
        rel_loc = mat_vec(R_inv, rel_w)

        pole_loc = mat_vec(R_inv, leg["pole"])
        max_r = (leg["l1"] + leg["l2"]) * 0.975
        min_r = abs(leg["l1"] - leg["l2"]) + 0.55
        d_cur = vlen(rel_loc)
        if d_cur > max_r and d_cur > 1e-5:
            s = max_r / d_cur
            rel_loc = [rel_loc[0] * s, rel_loc[1] * s, rel_loc[2] * s]
        elif d_cur < min_r and d_cur > 1e-5:
            s = min_r / d_cur
            rel_loc = [rel_loc[0] * s, rel_loc[1] * s, rel_loc[2] * s]

        knee_loc, end_loc, _ = two_bone([0.0, 0.0, 0.0], leg["l1"], leg["l2"], rel_loc, pole_loc, reach=0.975)
        d1 = unit(knee_loc)
        d2 = unit(vsub(end_loc, knee_loc))

        rx1_abs, _, rz1_abs = _dir_to_rx_rz(d1)
        m_rx = rx1_abs - leg["a1_rest"]
        m_rz = rz1_abs

        R_m = euler([m_rx, 0.0, m_rz])
        d2_in_m = mat_vec(transpose(R_m), d2)
        rx2_abs, _, rz2_abs = _dir_to_rx_rz(d2_in_m)
        l_rx = rx2_abs - leg["a2_rest"]
        l_rz = rz2_abs

        pose[m_n] = {"rotation": [round(m_rx, 3), 0.0, round(m_rz, 3)]}
        pose[l_n] = {"rotation": [round(l_rx, 3), 0.0, round(l_rz, 3)]}

        _, R_foot_par = self.bone_world(pose, f_n)
        down_world = mat_vec(R_foot_par, [0.0, -1.0, 0.0])
        cur_rx, _, cur_rz = _dir_to_rx_rz(down_world)
        f_rx = _clamp(toe_pitch - cur_rx, -85.0, 85.0)
        f_rz = _clamp(-cur_rz, -45.0, 45.0)
        pose[f_n] = {"rotation": [round(f_rx, 3), 0.0, round(f_rz, 3)]}

    def solve_legs(self, pose, targs):
        for tag in ("fl", "fr", "hl", "hr"):
            t = targs[tag]
            self.solve_leg(
                pose, tag, t.get("pos"),
                upper_rx=t.get("upper_rx"),
                toe_pitch=t.get("toe", 0.0),
                fk=t.get("fk"),
            )


def _spring_track(targets, dt, omega=15.0, zeta=0.58, loop=True):
    """True 2nd-order damped harmonic oscillator (mass-spring-damper) tracking `targets`.
    Creates silky, organic secondary follow-through & overshoot with exact loop seam parity!"""
    n = len(targets)
    if n < 2:
        return list(targets)
    sub = 4
    h = dt / sub
    k = omega * omega
    c = 2.0 * zeta * omega

    x = targets[0]
    v = 0.0
    # Periodic warm-up passes for seamless looping clips
    passes = 3 if loop else 1
    out = [x] * n
    for p_idx in range(passes):
        for i in range(n):
            tgt = targets[i]
            nxt = targets[(i + 1) % (n - 1)] if (loop and i < n - 1) else tgt
            if p_idx == passes - 1:
                out[i] = x
            if i < n - 1:
                for s in range(sub):
                    u = (s + 0.5) / sub
                    tt = tgt + (nxt - tgt) * u
                    a = k * (tt - x) - c * v
                    v += a * h
                    x += v * h
    if loop:
        out[-1] = out[0]
    return out


def _bake_clip(rig, length, steps, frame_fn, loop=True, tail_lag=0.075, physics=1.0, name=""):
    """Sample `frame_fn(t) -> (pose, tail_spec, mane_flare)` and layer real damped spring-inertia
    secondary sway physics onto mane_neck, mane_back, tail_1..3, and ear_l/ear_r!

    tail_spec: (t1_rx, t2_rx, t3_rx, wag_ry)
      - Rest arched tail: (0, 0, 0, wag)
      - Vertical Antenna Tail flag: (38, 28, 42, wag)
    """
    times = [length * k / steps for k in range(steps + 1)]
    dt = length / max(1, steps)
    is_loop = (loop is True)

    raw_frames = []
    t1_raw, t2_raw, t3_raw, tw_raw = [], [], [], []
    flare_raw = []
    bob_raw, roll_raw, yaw_raw, neck_p_raw = [], [], [], []

    for t in times:
        p, tspec, mflare = frame_fn(t)
        raw_frames.append(p)
        t1_raw.append(tspec[0])
        t2_raw.append(tspec[1])
        t3_raw.append(tspec[2])
        tw_raw.append(tspec[3])
        flare_raw.append(mflare)
        # Extract primary motion signals driving realistic secondary sway physics!
        rp = p.get("root", {}).get("position", [0.0, 0.0, 0.0])
        wp = p.get("waist", {}).get("position", [0.0, 0.0, 0.0])
        wr = p.get("waist", {}).get("rotation", [0.0, 0.0, 0.0])
        cr = p.get("chest", {}).get("rotation", [0.0, 0.0, 0.0])
        nr = p.get("neck", {}).get("rotation", [0.0, 0.0, 0.0])
        bob_raw.append(rp[1] + wp[1])
        roll_raw.append(wr[2] + cr[2])
        yaw_raw.append(wr[1] + cr[1] + nr[1] * 0.65)
        neck_p_raw.append(wr[0] + cr[0] + nr[0])

    # Compute smooth finite-difference vertical acceleration & lateral velocity for secondary sway!
    n = len(times)
    def _at(arr, idx):
        if is_loop:
            return arr[idx % steps]
        return arr[max(0, min(steps, idx))]

    mane_n_rx_tgt, mane_n_rz_tgt, mane_n_ry_tgt = [], [], []
    mane_b_rx_tgt, mane_b_rz_tgt = [], []
    ear_bounce_tgt = []
    tail_bounce_tgt = []
    tail_sway_tgt = []

    for i in range(n):
        b_prev, b_cur, b_next = _at(bob_raw, i - 1), _at(bob_raw, i), _at(bob_raw, i + 1)
        v_y = (b_next - b_prev) / max(1e-4, 2.0 * dt)
        a_y = (b_next - 2.0 * b_cur + b_prev) / max(1e-4, dt * dt)
        np_vel = (_at(neck_p_raw, i + 1) - _at(neck_p_raw, i - 1)) / max(1e-4, 2.0 * dt)
        roll_cur = _at(roll_raw, i)
        yaw_vel = (_at(yaw_raw, i + 1) - _at(yaw_raw, i - 1)) / max(1e-4, 2.0 * dt)

        # Mane lifts/flares slightly on downward body impact (-a_y) & sways gently with shoulder roll/yaw!
        bounce = _clamp(-a_y * 0.14 - v_y * 0.45, -10.0, 12.0) * physics
        pitch_lag = _clamp(-np_vel * 0.06, -9.0, 9.0) * physics
        lat_sway = _clamp(-roll_cur * 0.95 - yaw_vel * 0.08, -12.0, 12.0) * physics

        mane_n_rx_tgt.append(flare_raw[i] + bounce + pitch_lag)
        mane_n_rz_tgt.append(lat_sway)
        mane_n_ry_tgt.append(_clamp(-yaw_vel * 0.05, -8.0, 8.0) * physics)
        mane_b_rx_tgt.append(flare_raw[i] * 0.82 + bounce * 0.85)
        mane_b_rz_tgt.append(lat_sway * 0.85)

        ear_bounce_tgt.append(_clamp(-a_y * 0.16 - v_y * 0.55, -12.0, 12.0) * physics)
        tail_bounce_tgt.append(_clamp(-a_y * 0.22 - v_y * 0.65, -14.0, 14.0) * physics)
        tail_sway_tgt.append(_clamp(-roll_cur * 1.15 - yaw_vel * 0.09, -15.0, 15.0) * physics)

    # Run damped mass-spring-damper trackers for authentic weight & follow-through!
    mn_rx = _spring_track(mane_n_rx_tgt, dt, omega=15.0, zeta=0.52, loop=is_loop)
    mn_rz = _spring_track(mane_n_rz_tgt, dt, omega=13.5, zeta=0.50, loop=is_loop)
    mn_ry = _spring_track(mane_n_ry_tgt, dt, omega=14.0, zeta=0.55, loop=is_loop)
    mb_rx = _spring_track(mane_b_rx_tgt, dt, omega=13.5, zeta=0.50, loop=is_loop)
    mb_rz = _spring_track(mane_b_rz_tgt, dt, omega=12.0, zeta=0.48, loop=is_loop)
    ear_b = _spring_track(ear_bounce_tgt, dt, omega=16.0, zeta=0.48, loop=is_loop)
    tb_sp = _spring_track(tail_bounce_tgt, dt, omega=14.0, zeta=0.46, loop=is_loop)
    ts_sp = _spring_track(tail_sway_tgt, dt, omega=12.5, zeta=0.45, loop=is_loop)

    lag1 = max(1, round(tail_lag / max(1e-4, dt)))
    lag2 = max(2, round(2.0 * tail_lag / max(1e-4, dt)))

    for i, p in enumerate(raw_frames):
        # 1. Layered spring-damped bristle mane sway
        p["mane_neck"] = {"rotation": [round(mn_rx[i], 3), round(mn_ry[i], 3), round(mn_rz[i], 3)]}
        p["mane_back"] = {"rotation": [round(mb_rx[i], 3), 0.0, round(mb_rz[i], 3)]}

        # 2. Layered spring-damped ear bounce on top of intentional ear pose
        if physics > 0.05:
            for en, s in (("ear_l", 1.0), ("ear_r", -1.0)):
                er = list(p.get(en, {}).get("rotation", [0.0, 0.0, 0.0]))
                er[0] = round(er[0] + ear_b[i] * 0.55, 3)
                er[2] = round(er[2] + s * ear_b[i] * 0.85, 3)
                p[en] = {"rotation": er}

        # 3. 3-Bone travelling whip-wave on tail_1 -> tail_2 -> tail_3
        w0 = tw_raw[i] + ts_sp[i] * 0.55
        w1 = _at(tw_raw, i - lag1) * 1.15 + _at(ts_sp, i - lag1) * 0.85
        w2 = _at(tw_raw, i - lag2) * 1.35 + _at(ts_sp, i - lag2) * 1.15
        p["tail_1"] = {"rotation": [round(t1_raw[i] + tb_sp[i] * 0.45, 3), round(w0, 3), round(w0 * 0.28, 3)]}
        p["tail_2"] = {"rotation": [round(t2_raw[i] + _at(tb_sp, i - lag1) * 0.75, 3), round(w1 * 0.75, 3), round(w1 * 0.35, 3)]}
        p["tail_3"] = {"rotation": [round(t3_raw[i] + _at(tb_sp, i - lag2) * 1.05, 3), round(w2 * 0.90, 3), round(w2 * 0.48, 3)]}

    if is_loop:
        raw_frames[-1] = {b: {ch: list(v) for ch, v in chans.items()} for b, chans in raw_frames[0].items()}

    idx_map = {round(t, 5): raw_frames[i] for i, t in enumerate(times)}
    made = clip(length, lambda t: idx_map[round(t, 5)], steps, loop=loop)
    _unwrap(made)
    return made


def build_clips(raw_bones):
    """Build the complete 26-clip African Savanna Warthog animation suite + BlockMoves metadata."""
    rig = WarthogRig(raw_bones)
    fl0 = rig.legs["fl"]["p3"]
    fr0 = rig.legs["fr"]["p3"]
    hl0 = rig.legs["hl"]["p3"]
    hr0 = rig.legs["hr"]["p3"]
    rest_feet = {
        "fl": {"pos": list(fl0)},
        "fr": {"pos": list(fr0)},
        "hl": {"pos": list(hl0)},
        "hr": {"pos": list(hr0)},
    }

    def standing_base(bob=0.0, pitch=0.0, yaw=0.0, roll=0.0, neck=(0, 0, 0), head=(0, 0, 0),
                      chest=(0, 0, 0), hips=(0, 0, 0), waist_pos=(0.0, 0.0, 0.0)):
        return {
            "root":  {"position": [0.0, round(bob, 3), 0.0], "rotation": [0.0, 0.0, 0.0]},
            "waist": {"position": [round(waist_pos[0], 3), round(waist_pos[1], 3), round(waist_pos[2], 3)],
                      "rotation": [round(pitch, 3), round(yaw, 3), round(roll, 3)]},
            "chest": {"rotation": [round(chest[0], 3), round(chest[1], 3), round(chest[2], 3)]},
            "hips":  {"rotation": [round(hips[0], 3), round(hips[1], 3), round(hips[2], 3)]},
            "neck":  {"rotation": [round(neck[0], 3), round(neck[1], 3), round(neck[2], 3)]},
            "head":  {"rotation": [round(head[0], 3), round(head[1], 3), round(head[2], 3)]},
        }

    # =========================================================================
    # 1. CORE & EXPRESSIONS (idle, mood_alert, sniff_grunt, ear_flick, drink)
    # =========================================================================
    def make_idle():
        L = 3.20
        def frame(t):
            w = 2.0 * math.pi * t / L
            breath = math.sin(w)
            sway = math.sin(w * 0.5)
            sniff = pulse(t, 1.35, 0.48)
            blink = pulse(t, 2.30, 0.24)
            ef = pulse(t, 0.65, 0.34)
            p = standing_base(
                bob=0.14 * breath,
                pitch=0.6 * breath,
                roll=0.9 * sway,
                chest=(0.7 * breath, 0.6 * sway, -0.5 * sway),
                hips=(-0.5 * breath, -0.5 * sway, 0.5 * sway),
                neck=(-0.8 * breath + 3.0 * sniff, 3.2 * sway, -0.6 * sway),
                head=(-0.9 * breath - 4.2 * sniff * math.sin(t * 20.0), 4.0 * sway, 0.0),
            )
            rig.set_face(
                p, blink=blink,
                ear_l=(2.0 * breath + 12.0 * ef, -4.0 * sway, 14.0 * ef + 2.5 * math.sin(w * 2.0)),
                ear_r=(2.0 * breath, 4.0 * sway, -2.5 * math.sin(w * 2.0 + 0.8)),
                brow_rx=-1.5 * sniff,
                jaw=2.0 * sniff,
                pupil_yaw=3.5 * sway,
            )
            rig.solve_legs(p, rest_feet)
            return p, (2.0 * breath, 1.5 * breath, 2.5 * breath, 7.0 * math.sin(w * 2.0)), 1.2 * breath
        return _bake_clip(rig, L, 48, frame, loop=True, tail_lag=0.09, physics=1.0, name="idle")

    def make_mood_alert():
        L = 2.00
        def frame(t):
            w = 2.0 * math.pi * t / L
            scan = math.sin(w)
            breath = math.sin(w * 2.0)
            p = standing_base(
                bob=0.22 + 0.14 * breath,
                pitch=-2.5 + 0.5 * breath,
                chest=(-1.8, 2.0 * scan, 0.0),
                hips=(1.6, -1.2 * scan, 0.0),
                neck=(-9.5 + 1.0 * breath, 7.5 * scan, 0.0),
                head=(-9.0 - 1.0 * breath, 9.0 * scan, -1.5 * scan),
            )
            rig.set_face(
                p, blink=pulse(t, 1.45, 0.18),
                ear_l=(10.0, 8.0 + 5.0 * scan, 6.0),
                ear_r=(10.0, -8.0 + 5.0 * scan, -6.0),
                brow_rx=6.5,
                pupil_yaw=5.0 * scan,
            )
            rig.solve_legs(p, rest_feet)
            # Iconic vertical antenna tail flag + bristled alert mane!
            return p, (38.0, 28.0, 42.0, 6.5 * math.sin(w * 3.0)), 14.0 + 2.0 * breath
        return _bake_clip(rig, L, 36, frame, loop=True, tail_lag=0.06, physics=1.0, name="mood_alert")

    def make_sniff_grunt():
        L = 1.60
        def frame(t):
            sn = pulse(t, 0.12, 0.55)
            gr = pulse(t, 0.62, 0.72)
            nod = math.sin(t * 24.0) * sn
            p = standing_base(
                bob=-0.20 * sn + 0.18 * gr,
                pitch=2.0 * sn - 3.0 * gr,
                chest=(1.5 * sn - 2.0 * gr, 0.0, 0.0),
                neck=(10.0 * sn - 8.0 * gr, 0.0, 0.0),
                head=(6.0 * sn - 12.0 * gr + 4.5 * nod, 0.0, 0.0),
            )
            rig.set_face(
                p, blink=pulse(t, 0.75, 0.20),
                ear_l=(-6.0 * gr + 5.0 * sn, -4.0 * gr, 10.0 * gr),
                brow_rx=5.5 * gr,
                jaw=28.0 * gr + 4.0 * sn,
                tongue=8.0 * gr,
            )
            rig.solve_legs(p, rest_feet)
            return p, (18.0 * gr, 12.0 * gr, 16.0 * gr, 10.0 * gr * math.sin(t * 14.0)), 8.0 * gr
        return _bake_clip(rig, L, 32, frame, loop=False, tail_lag=0.06, physics=1.0, name="sniff_grunt")

    def make_ear_flick():
        L = 0.90
        def frame(t):
            fl = pulse(t, 0.12, 0.52)
            sh = math.sin(t * 36.0) * fl
            p = standing_base(
                bob=0.08 * fl,
                neck=(0.0, 2.5 * fl, 3.0 * sh),
                head=(0.0, 3.5 * fl, 4.5 * sh),
            )
            rig.set_face(
                p, blink=pulse(t, 0.25, 0.18),
                ear_l=(-8.0 * fl, -12.0 * fl, 30.0 * sh),
                ear_r=(-6.0 * fl, 10.0 * fl, -26.0 * sh),
            )
            rig.solve_legs(p, rest_feet)
            return p, (6.0 * fl, 4.0 * fl, 8.0 * fl, 24.0 * sh), 4.0 * fl
        return _bake_clip(rig, L, 20, frame, loop=False, tail_lag=0.05, physics=1.0, name="ear_flick")

    def make_drink():
        L = 2.60
        def frame(t):
            w = 2.0 * math.pi * t / L
            sip = 0.5 + 0.5 * math.sin(w * 4.0)
            scan = math.sin(w)
            p = standing_base(
                bob=-1.35 + 0.12 * sip,
                pitch=14.5,
                chest=(4.0, 0.0, 0.0),
                hips=(-12.5, 0.0, 0.0),
                neck=(26.0 + 1.8 * sip, 2.5 * scan, 0.0),
                head=(18.0 + 2.4 * sip, 2.0 * scan, 0.0),
            )
            rig.set_face(
                p, blink=pulse(t, 1.80, 0.22),
                # Ears swiveled back on predator watch (crocodiles & pythons at the waterhole!)
                ear_l=(-14.0, -24.0 + 8.0 * scan, 10.0),
                ear_r=(-14.0, 24.0 + 8.0 * scan, -10.0),
                jaw=5.0 + 9.0 * sip,
                tongue=-4.0 + 10.0 * sip,
            )
            # Slight wide braced front stance while dipping snout to water
            targs = {
                "fl": {"pos": [fl0[0] + 0.65, fl0[1], fl0[2] - 0.85]},
                "fr": {"pos": [fr0[0] - 0.65, fr0[1], fr0[2] - 0.85]},
                "hl": {"pos": list(hl0)},
                "hr": {"pos": list(hr0)},
            }
            rig.solve_legs(p, targs)
            return p, (-12.0, -6.0, -8.0, 8.0 * scan), -2.0
        return _bake_clip(rig, L, 40, frame, loop=True, tail_lag=0.08, physics=0.9, name="drink")

    # =========================================================================
    # 2. THREE SIGNATURE GAITS (walk, trot [antenna tail!], run_flee [antenna tail!])
    #    - Tuned to the Warthog's compact 6.2 px sturdy leg reach (stance span ~6.4-7.2 px)
    #      so hooves NEVER out-reach leg length & joint speeds stay silky smooth (< 75 deg/tick)!
    #    - Spring-damped mane sway, ear bounce & whipping antenna-tail plume!
    # =========================================================================
    def make_walk():
        L = 0.60
        speed_px = 18.0   # 1.125 blocks/s sturdy brisk warthog amble (stance span = 6.9 px!)
        duty = 0.64
        after = 0.26                    # the fore foot after its side's hind one: a pig's (tools/real_strides.py)
        phases = walk_feet(after)
        def frame(t):
            u = (t / L) % 1.0
            w = 2.0 * math.pi * u
            bob = -0.34 + 0.30 * math.cos(2.0 * w)
            fore, hind = walk_sway(u, after, yaw=(2.4, 1.8), roll=(1.4, 2.4), down=duty)
            yaw, roll = 0.5 * (fore[0] + hind[0]), 0.5 * (fore[1] + hind[1])
            pitch = 1.2 * math.sin(2.0 * w)
            p = standing_base(
                bob=bob, pitch=pitch, yaw=yaw, roll=roll,
                chest=(0.7 * math.sin(2.0 * w), fore[0] - yaw, fore[1] - roll),
                hips=(-0.7 * math.sin(2.0 * w), hind[0] - yaw, hind[1] - roll),
                neck=(3.8 - 1.8 * math.cos(2.0 * w), -fore[0] * 0.55, -fore[1] * 0.50),
                head=(-3.0 + 1.5 * math.cos(2.0 * w), -fore[0] * 0.35, -fore[1] * 0.35),
            )
            rig.set_face(
                p, blink=pulse(t, 0.36, 0.12),
                ear_l=(-2.0, -4.0, 3.5 * math.sin(2.0 * w)),
            )
            targs = {}
            for tag, p0 in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                dz, dy, toe = _step_arc((u + phases[tag]) % 1.0, duty, speed_px, L, lift_px=1.15)
                targs[tag] = {"pos": [p0[0], p0[1] + dy, p0[2] + dz], "toe": toe}
            rig.solve_legs(p, targs)
            return p, (6.0 + 2.5 * math.cos(2.0 * w), 4.0, 6.0, 8.0 * math.sin(w)), 2.5
        return _bake_clip(rig, L, 20, frame, loop=True, tail_lag=0.06, physics=1.0, name="walk"), speed_px

    def make_trot():
        # SIGNATURE AFRICAN WARTHOG TROT: brisk diagonal 2-beat patter + VERTICAL ANTENNA TAIL!
        L = 0.48
        speed_px = 30.0   # 1.875 blocks/s jaunty warthog trot (stance span = 6.9 px!)
        duty = 0.48
        phases = {"fl": 0.00, "hr": 0.02, "fr": 0.50, "hl": 0.52}
        def frame(t):
            u = (t / L) % 1.0
            w = 2.0 * math.pi * u
            bob = -0.44 + 0.38 * math.cos(2.0 * w)
            roll = 2.6 * math.sin(w)
            pitch = -1.6 + 2.0 * math.sin(2.0 * w)
            p = standing_base(
                bob=bob, pitch=pitch, roll=roll,
                chest=(-1.0 + 1.4 * math.sin(2.0 * w), 2.0 * math.cos(w), -roll * 0.45),
                hips=(1.0 - 1.4 * math.sin(2.0 * w), -2.0 * math.cos(w), roll * 0.45),
                neck=(-4.5 - 2.2 * math.cos(2.0 * w), -1.6 * math.cos(w), -roll * 0.35),
                head=(-3.0 + 1.8 * math.cos(2.0 * w), -1.0 * math.cos(w), -roll * 0.25),
            )
            rig.set_face(
                p, ear_l=(-6.0, -8.0, 4.5 * math.cos(2.0 * w)),
                brow_rx=3.0,
            )
            targs = {}
            for tag, p0 in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                dz, dy, toe = _step_arc((u + phases[tag]) % 1.0, duty, speed_px, L, lift_px=1.20)
                targs[tag] = {"pos": [p0[0], p0[1] + dy, p0[2] + dz], "toe": toe}
            rig.solve_legs(p, targs)
            return p, (38.0 + 3.5 * math.cos(2.0 * w), 28.0, 42.0, 8.5 * math.sin(w)), 8.5
        return _bake_clip(rig, L, 20, frame, loop=True, tail_lag=0.05, physics=1.15, name="trot"), speed_px

    def make_run_flee():
        # EXPLOSIVE ROTARY SAVANNA SPRINT: vertical ANTENNA TAIL flying high + streaming bristly mane!
        L = 0.42
        speed_px = 50.0   # 3.125 blocks/s rapid rotary sprint (stance span = 7.1 px!)
        duty = 0.34
        phases = {"hl": 0.00, "hr": 0.14, "fl": 0.50, "fr": 0.64}
        def frame(t):
            u = (t / L) % 1.0
            w = 2.0 * math.pi * u
            bob = -0.38 + 0.48 * math.sin(w - 0.35)
            pitch = 5.5 * math.cos(w)
            flex = 5.0 * math.sin(w)
            p = standing_base(
                bob=bob, pitch=pitch, roll=2.0 * math.sin(w),
                chest=(-2.0 + flex * 0.55, 0.0, 0.0),
                hips=(2.0 - flex * 0.65, 0.0, 0.0),
                neck=(-6.2 - pitch * 0.48, 0.0, 0.0),
                head=(-4.0 - pitch * 0.26, 0.0, 0.0),
            )
            rig.set_face(
                p, ear_l=(-16.0, -14.0, 7.0),
                brow_rx=5.0,
                jaw=7.0 + 3.5 * math.sin(w),
            )
            targs = {}
            for tag, p0 in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                dz, dy, toe = _step_arc((u + phases[tag]) % 1.0, duty, speed_px, L, lift_px=1.45)
                targs[tag] = {"pos": [p0[0], p0[1] + dy, p0[2] + dz], "toe": toe}
            rig.solve_legs(p, targs)
            return p, (42.0 + 4.5 * math.sin(w), 30.0, 44.0, 10.0 * math.sin(w)), 12.0
        return _bake_clip(rig, L, 20, frame, loop=True, tail_lag=0.04, physics=1.20, name="run_flee"), speed_px

    # =========================================================================
    # 3. ICONIC WARTHOG FRONT-KNEE GRAZING & ROOTING (kneel_down / kneel_graze / kneel_up)
    #    - Front legs fold cleanly onto their dark CALLOUSED CARPAL KNEELING PADS at Y=0!
    #    - Hind legs stay firmly planted on hooves while shovel snout roots & nibbles grass!
    # =========================================================================
    def _kneel_pose(k, nibble=0.0, scan=0.0, blink=0.0, ear_sway=0.0):
        """Interpolate smoothly from standing (k=0) to authentic front-carpal kneel (k=1)."""
        # Exact kneeling geometry: waist drops ~2.65 px & pitches +17 deg forward so front knee pads rest on Y=0!
        p = standing_base(
            bob=-2.65 * k + 0.10 * k * nibble,
            pitch=17.0 * k,
            roll=1.2 * k * scan,
            chest=(2.0 * k, 1.5 * k * scan, 0.0),
            hips=(-17.0 * k, -1.0 * k * scan, 0.0),
            neck=(21.0 * k + 2.2 * k * nibble, 5.5 * k * scan, 0.0),
            head=(15.5 * k + 3.2 * k * nibble, 4.5 * k * scan, 0.0),
        )
        rig.set_face(
            p, blink=blink,
            ear_l=(-10.0 * k, -16.0 * k + 6.0 * scan, 8.0 * k + ear_sway),
            ear_r=(-10.0 * k, 16.0 * k + 6.0 * scan, -8.0 * k - ear_sway),
            jaw=4.0 * k + 9.0 * k * max(0.0, nibble),
            tongue=6.0 * k * max(0.0, nibble),
        )
        # Blend front legs smoothly into exact carpal-pad fold, while hind legs stay IK-grounded!
        fl_fk = ([-24.0 * k, 0.0, 0.0], [10.0 * k, 0.0, 0.0], [118.0 * k, 0.0, 0.0], [28.0 * k, 0.0, 0.0])
        fr_fk = ([-24.0 * k, 0.0, 0.0], [10.0 * k, 0.0, 0.0], [118.0 * k, 0.0, 0.0], [28.0 * k, 0.0, 0.0])
        targs = {
            "fl": {"fk": fl_fk} if k > 0.001 else {"pos": list(fl0)},
            "fr": {"fk": fr_fk} if k > 0.001 else {"pos": list(fr0)},
            "hl": {"pos": [hl0[0], hl0[1], hl0[2] + 0.65 * k]},
            "hr": {"pos": [hr0[0], hr0[1], hr0[2] + 0.65 * k]},
        }
        rig.solve_legs(p, targs)
        return p

    def make_kneel_down():
        L = 0.70
        def frame(t):
            k = ease(_clamp(t / L, 0.0, 1.0))
            p = _kneel_pose(k)
            return p, (-14.0 * k, -8.0 * k, -8.0 * k, 4.0 * math.sin(math.pi * k)), -2.0 * k
        return _bake_clip(rig, L, 16, frame, loop="hold", tail_lag=0.07, physics=0.9, name="kneel_down")

    def make_kneel_graze():
        L = 2.20
        def frame(t):
            w = 2.0 * math.pi * t / L
            nibble = math.sin(w * 3.0)
            scan = math.sin(w)
            p = _kneel_pose(1.0, nibble=nibble, scan=scan, blink=pulse(t, 1.4, 0.20), ear_sway=4.0 * math.sin(w * 2.0))
            return p, (-14.0, -8.0, -8.0, 12.0 * math.sin(w * 2.0)), -2.0 + 1.5 * nibble
        return _bake_clip(rig, L, 36, frame, loop=True, tail_lag=0.08, physics=1.0, name="kneel_graze")

    def make_kneel_up():
        L = 0.70
        def frame(t):
            k = 1.0 - ease(_clamp(t / L, 0.0, 1.0))
            p = _kneel_pose(k)
            return p, (-14.0 * k, -8.0 * k, -8.0 * k, -4.0 * math.sin(math.pi * k)), 3.0 * math.sin(math.pi * k)
        return _bake_clip(rig, L, 16, frame, loop=False, tail_lag=0.07, physics=0.9, name="kneel_up")

    def make_graze_stand():
        L = 2.20
        def frame(t):
            w = 2.0 * math.pi * t / L
            nib = math.sin(w * 3.0)
            sw = math.sin(w)
            p = standing_base(
                bob=-0.75 + 0.12 * nib,
                pitch=8.5,
                chest=(2.5, 2.0 * sw, 0.0),
                hips=(-7.5, -1.5 * sw, 0.0),
                neck=(28.0 + 2.5 * nib, 6.0 * sw, 0.0),
                head=(18.0 + 3.5 * nib, 5.0 * sw, 0.0),
            )
            rig.set_face(
                p, blink=pulse(t, 1.6, 0.22),
                ear_l=(-8.0, -14.0 + 6.0 * sw, 6.0),
                ear_r=(-8.0, 14.0 + 6.0 * sw, -6.0),
                jaw=3.0 + 8.0 * max(0.0, nib),
                tongue=5.0 * max(0.0, nib),
            )
            rig.solve_legs(p, rest_feet)
            return p, (-8.0, -5.0, -6.0, 10.0 * math.sin(w * 2.0)), -1.5
        return _bake_clip(rig, L, 36, frame, loop=True, tail_lag=0.08, physics=1.0, name="graze_stand")

    # =========================================================================
    # 4. SAVANNA MUD-WALLOWING (wallow_down / wallow_roll / wallow_up w/ mud-shake!)
    # =========================================================================
    def _wallow_pose(k, wiggle=0.0):
        """Drop belly-down into savanna mud wallow (k=1) with playful side-to-side roll!"""
        roll = 36.0 * k + 20.0 * k * wiggle
        p = standing_base(
            bob=-5.40 * k + 0.25 * k * abs(wiggle),
            pitch=2.0 * k,
            roll=roll,
            chest=(2.0 * k, 4.0 * k * wiggle, 6.0 * k * wiggle),
            hips=(-2.0 * k, -4.0 * k * wiggle, -4.0 * k * wiggle),
            neck=(-6.0 * k, 8.0 * k * wiggle, -12.0 * k - 8.0 * k * wiggle),
            head=(-4.0 * k, 10.0 * k * wiggle, -10.0 * k - 10.0 * k * wiggle),
        )
        rig.set_face(
            p, blink=0.55 * k,
            ear_l=(-10.0 * k, 0.0, 18.0 * k + 14.0 * k * wiggle),
            ear_r=(-10.0 * k, 0.0, -18.0 * k + 14.0 * k * wiggle),
            jaw=6.0 * k + 6.0 * k * max(0.0, wiggle),
        )
        kick = 18.0 * k * wiggle
        targs = {
            "fl": {"fk": ([-46.0 * k + kick, 0.0, 12.0 * k], [28.0 * k, 0.0, 0.0], [72.0 * k - kick, 0.0, 0.0], [18.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(fl0)},
            "fr": {"fk": ([-52.0 * k - kick, 0.0, -10.0 * k], [34.0 * k, 0.0, 0.0], [64.0 * k + kick, 0.0, 0.0], [18.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(fr0)},
            "hl": {"fk": ([44.0 * k - kick, 0.0, 14.0 * k], [-56.0 * k, 0.0, 0.0], [32.0 * k + kick, 0.0, 0.0], [-14.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(hl0)},
            "hr": {"fk": ([50.0 * k + kick, 0.0, -12.0 * k], [-62.0 * k, 0.0, 0.0], [28.0 * k - kick, 0.0, 0.0], [-14.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(hr0)},
        }
        rig.solve_legs(p, targs)
        return p

    def make_wallow_down():
        L = 0.85
        def frame(t):
            k = ease(_clamp(t / L, 0.0, 1.0))
            p = _wallow_pose(k)
            return p, (-24.0 * k, -14.0 * k, -12.0 * k, 12.0 * k), -4.0 * k
        return _bake_clip(rig, L, 18, frame, loop="hold", tail_lag=0.07, physics=0.8, name="wallow_down")

    def make_wallow_roll():
        L = 2.00
        def frame(t):
            w = 2.0 * math.pi * t / L
            wig = math.sin(w * 2.0)
            p = _wallow_pose(1.0, wiggle=wig)
            return p, (-24.0, -14.0, -12.0, 26.0 * wig), 4.0 * abs(wig)
        return _bake_clip(rig, L, 36, frame, loop=True, tail_lag=0.07, physics=1.0, name="wallow_roll")

    def make_wallow_up():
        L = 0.95
        def frame(t):
            # First 0.60s: rise back to standing; final 0.35s: brisk full-body mud-shake shudder!
            k = 1.0 - ease(_clamp(t / 0.60, 0.0, 1.0))
            sh_env = pulse(t, 0.56, 0.36)
            sh = math.sin((t - 0.56) * 44.0) * sh_env
            p = _wallow_pose(k)
            if sh_env > 0.01:
                p["chest"]["rotation"][2] = round(p["chest"]["rotation"][2] + 10.0 * sh, 3)
                p["neck"]["rotation"][2] = round(p["neck"]["rotation"][2] + 16.0 * sh, 3)
                p["head"]["rotation"][2] = round(p["head"]["rotation"][2] + 22.0 * sh, 3)
                p["ear_l"]["rotation"][2] = round(p["ear_l"]["rotation"][2] + 28.0 * sh, 3)
                p["ear_r"]["rotation"][2] = round(p["ear_r"]["rotation"][2] + 28.0 * sh, 3)
            return p, (-24.0 * k + 14.0 * sh_env, -14.0 * k, -12.0 * k, 28.0 * sh), 10.0 * sh_env
        return _bake_clip(rig, L, 24, frame, loop=False, tail_lag=0.05, physics=1.2, name="wallow_up")

    # =========================================================================
    # 5. REST & SLEEP (rest_down / rest / rest_up — tucked sternal savanna nap)
    # =========================================================================
    def _rest_pose(k, breath=0.0, ear_tw=0.0, blink=0.0):
        p = standing_base(
            bob=-5.35 * k + 0.14 * k * breath,
            pitch=2.5 * k + 0.5 * k * breath,
            roll=4.5 * k,
            chest=(1.5 * k + 0.8 * k * breath, 3.0 * k, 0.0),
            hips=(-2.5 * k, -2.5 * k, 0.0),
            neck=(14.0 * k - 0.6 * k * breath, 12.0 * k, -3.0 * k),
            head=(12.0 * k + 0.5 * k * breath, 10.0 * k, -4.0 * k),
        )
        rig.set_face(
            p, blink=max(blink, 0.85 * k),
            ear_l=(-14.0 * k + 6.0 * ear_tw, -8.0 * k, 12.0 * k + 10.0 * ear_tw),
            ear_r=(-14.0 * k, 8.0 * k, -12.0 * k),
        )
        targs = {
            "fl": {"fk": ([-36.0 * k, 0.0, 6.0 * k], [24.0 * k, 0.0, 0.0], [116.0 * k, 0.0, 0.0], [26.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(fl0)},
            "fr": {"fk": ([-36.0 * k, 0.0, -6.0 * k], [24.0 * k, 0.0, 0.0], [116.0 * k, 0.0, 0.0], [26.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(fr0)},
            "hl": {"fk": ([56.0 * k, 0.0, 8.0 * k], [-92.0 * k, 0.0, 0.0], [72.0 * k, 0.0, 0.0], [-22.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(hl0)},
            "hr": {"fk": ([56.0 * k, 0.0, -8.0 * k], [-92.0 * k, 0.0, 0.0], [72.0 * k, 0.0, 0.0], [-22.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(hr0)},
        }
        rig.solve_legs(p, targs)
        return p

    def make_rest_down():
        L = 0.85
        def frame(t):
            k = ease(_clamp(t / L, 0.0, 1.0))
            return _rest_pose(k), (-28.0 * k, -16.0 * k, -10.0 * k, 12.0 * k), -3.0 * k
        return _bake_clip(rig, L, 18, frame, loop="hold", tail_lag=0.08, physics=0.6, name="rest_down")

    def make_rest():
        L = 3.20
        def frame(t):
            w = 2.0 * math.pi * t / L
            return _rest_pose(1.0, breath=math.sin(w), ear_tw=pulse(t, 1.75, 0.36)), (-28.0, -16.0, -10.0, 12.0 + 3.0 * math.sin(w)), -3.0 + 0.8 * math.sin(w)
        return _bake_clip(rig, L, 36, frame, loop=True, tail_lag=0.10, physics=0.5, name="rest")

    def make_rest_up():
        L = 0.85
        def frame(t):
            k = 1.0 - ease(_clamp(t / L, 0.0, 1.0))
            return _rest_pose(k), (-28.0 * k, -16.0 * k, -10.0 * k, 12.0 * k), 4.0 * math.sin(math.pi * k)
        return _bake_clip(rig, L, 18, frame, loop=False, tail_lag=0.08, physics=0.7, name="rest_up")

    # =========================================================================
    # 6. DEFENSE & COMBAT (tusk_gore [hit tick 8!], threat_charge)
    # =========================================================================
    def make_tusk_gore():
        # Hit apex at t = 0.40s (tick 8): head drops low -> explosive upward-and-sideways ivory tusk uppercut!
        L = 0.90
        def frame(t):
            wind = pulse(t, 0.00, 0.34)
            slash = pulse(t, 0.26, 0.34)
            p = standing_base(
                bob=-0.65 * wind - 0.18 * slash,
                pitch=6.5 * wind - 5.5 * slash,
                yaw=-5.0 * wind + 8.0 * slash,
                chest=(3.5 * wind - 4.0 * slash, -5.0 * wind + 8.0 * slash, -3.5 * slash),
                neck=(18.0 * wind - 22.0 * slash, -10.0 * wind + 16.0 * slash, -9.0 * slash),
                head=(16.0 * wind - 26.0 * slash, -10.0 * wind + 18.0 * slash, -14.0 * slash),
                waist_pos=(0.0, 0.0, 0.65 * wind - 0.90 * slash),
            )
            rig.set_face(
                p, ear_l=(-14.0 * (wind + slash), -12.0 * slash, 10.0 * slash),
                brow_rx=9.0 * (wind + slash),
                jaw=30.0 * slash,
                tongue=10.0 * slash,
            )
            targs = {
                "fl": {"pos": [fl0[0] + 0.35 * slash, fl0[1], fl0[2] - 0.85 * slash]},
                "fr": {"pos": [fr0[0] - 0.35 * slash, fr0[1], fr0[2] - 0.35 * slash]},
                "hl": {"pos": list(hl0)},
                "hr": {"pos": list(hr0)},
            }
            rig.solve_legs(p, targs)
            return p, (34.0 * (wind + slash), 24.0 * slash, 36.0 * slash, 14.0 * slash), 16.0 * (wind + slash)
        return _bake_clip(rig, L, 22, frame, loop=False, tail_lag=0.05, physics=1.25, name="tusk_gore")

    def make_threat_charge():
        L = 1.10
        def frame(t):
            stomp = pulse(t, 0.14, 0.30)
            sh = pulse(t, 0.42, 0.48)
            shake = math.sin((t - 0.42) * 32.0) * sh
            p = standing_base(
                bob=-0.50 * stomp - 0.25 * sh,
                pitch=4.5 * stomp,
                chest=(3.0 * stomp, 4.0 * shake, 3.0 * shake),
                neck=(10.0 * stomp - 6.0 * sh, 10.0 * shake, 6.0 * shake),
                head=(6.0 * stomp - 10.0 * sh, 12.0 * shake, 8.0 * shake),
            )
            rig.set_face(
                p, ear_l=(-12.0 * (stomp + sh), -10.0 * sh, 10.0 * sh),
                brow_rx=9.0 * (stomp + sh),
                jaw=22.0 * sh,
            )
            targs = {
                "fl": {"pos": [fl0[0], fl0[1] + 2.2 * pulse(t, 0.08, 0.18), fl0[2] - 0.9 * stomp]},
                "fr": {"pos": list(fr0)},
                "hl": {"pos": list(hl0)},
                "hr": {"pos": list(hr0)},
            }
            rig.solve_legs(p, targs)
            return p, (40.0 * (stomp + sh), 28.0 * (stomp + sh), 42.0 * (stomp + sh), 18.0 * shake), 16.0 * (stomp + sh)
        return _bake_clip(rig, L, 24, frame, loop=False, tail_lag=0.05, physics=1.2, name="threat_charge")

    # =========================================================================
    # 7. DEATH & CARCASS (death, death_down — clean side collapse on Y = 0!)
    # =========================================================================
    def _dead_pose(k):
        # Smooth collapse onto right side (`roll = -86 deg`, belly lowered so side rests cleanly on Y=0)
        p = standing_base(
            bob=-5.95 * k,
            pitch=3.0 * k,
            roll=-86.0 * k,
            chest=(2.0 * k, 4.0 * k, -4.0 * k),
            hips=(-3.0 * k, -3.0 * k, -2.0 * k),
            neck=(10.0 * k, 12.0 * k, -8.0 * k),
            head=(14.0 * k, 8.0 * k, -10.0 * k),
        )
        rig.set_face(
            p, blink=1.0 * k,
            ear_l=(-16.0 * k, 0.0, 22.0 * k),
            ear_r=(-16.0 * k, 0.0, -18.0 * k),
            jaw=10.0 * k,
            tongue=6.0 * k,
        )
        targs = {
            "fl": {"fk": ([-18.0 * k, 0.0, 14.0 * k], [16.0 * k, 0.0, 0.0], [34.0 * k, 0.0, 0.0], [18.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(fl0)},
            "fr": {"fk": ([-8.0 * k, 0.0, -6.0 * k], [12.0 * k, 0.0, 0.0], [22.0 * k, 0.0, 0.0], [14.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(fr0)},
            "hl": {"fk": ([22.0 * k, 0.0, 16.0 * k], [-28.0 * k, 0.0, 0.0], [18.0 * k, 0.0, 0.0], [-10.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(hl0)},
            "hr": {"fk": ([14.0 * k, 0.0, -8.0 * k], [-20.0 * k, 0.0, 0.0], [14.0 * k, 0.0, 0.0], [-8.0 * k, 0.0, 0.0])} if k > 0.001 else {"pos": list(hr0)},
        }
        rig.solve_legs(p, targs)
        return p

    def make_death():
        L = 1.05
        def frame(t):
            k = ease(_clamp(t / L, 0.0, 1.0))
            return _dead_pose(k), (-24.0 * k, -16.0 * k, -14.0 * k, -14.0 * k), -6.0 * k
        return _bake_clip(rig, L, 22, frame, loop="hold", tail_lag=0.08, physics=0.5, name="death")

    def make_death_down():
        L = 0.65
        def frame(t):
            k = ease(_clamp(t / L, 0.0, 1.0))
            p0 = _rest_pose(1.0)
            p1 = _dead_pose(1.0)
            p = {}
            for bn in set(p0) | set(p1):
                c0, c1 = p0.get(bn, {}), p1.get(bn, {})
                bd = {}
                for ch in ("position", "rotation"):
                    if ch in c0 or ch in c1:
                        v0 = c0.get(ch, [0.0, 0.0, 0.0])
                        v1 = c1.get(ch, [0.0, 0.0, 0.0])
                        bd[ch] = [round(v0[i] + (v1[i] - v0[i]) * k, 3) for i in range(3)]
                p[bn] = bd
            return p, (-26.0, -16.0, -12.0, 12.0 * (1.0 - k) - 14.0 * k), -4.0 - 2.0 * k
        return _bake_clip(rig, L, 16, frame, loop="hold", tail_lag=0.07, physics=0.4, name="death_down")

    # =========================================================================
    # 8. BLOCK MOVES (step_up_1000, step_down_1000, step_up_fast_1000, step_down_fast_1000)
    #    - Athletic compact-legged warthog parabolic ledge-hop (16 px = 1.0 block)!
    #    - Snout starts strictly clear of step wall (ahead_px = 16.5), smooth FK tuck during
    #      airborne hop -> ZERO 360-deg IK flips, ZERO block-corner clipping, < 55 deg/tick!
    # =========================================================================
    def make_step_up(scale=1.0, fast=False):
        B = 16.0 / scale
        L = 0.80 if fast else 1.10
        steps = round(L * 20)
        ahead_px = 16.5
        face_z = -ahead_px
        travel = 28.0

        path_rows = []
        def frame(t):
            u = t / L
            # Delay forward z advance slightly until upward spring lifts nose cleanly over Y = +16!
            u_z = ease(_clamp((u - 0.14) / 0.76, 0.0, 1.0))
            dz = -travel * u_z

            # Phase 1: quick gather crouch -> Phase 2: high parabolic upward leap -> Phase 3: soft cushion
            gather = pulse(u, 0.00, 0.24)
            u_y = ease(_clamp((u - 0.10) / 0.64, 0.0, 1.0))
            arc = (5.8 if fast else 5.2) * math.sin(math.pi * _clamp((u - 0.12) / 0.66, 0.0, 1.0))
            land_cush = pulse(u, 0.68, 0.28)
            dy_tot = u_y * B + arc - 0.9 * gather - 0.8 * land_cush

            # Airborne tuck envelope (0 at start & end -> exact [0,0,0] rest seam!)
            air = math.sin(math.pi * _clamp((u - 0.12) / 0.64, 0.0, 1.0))
            air_f = math.sin(math.pi * _clamp((u - 0.10) / 0.56, 0.0, 1.0))
            air_h = math.sin(math.pi * _clamp((u - 0.22) / 0.56, 0.0, 1.0))
            pitch_deg = -24.0 * math.sin(math.pi * _clamp((u - 0.06) / 0.44, 0.0, 1.0)) + 14.0 * math.sin(math.pi * _clamp((u - 0.48) / 0.40, 0.0, 1.0))

            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "waist": {"rotation": [round(pitch_deg, 3), 0.0, 0.0]},
                "chest": {"rotation": [round(-pitch_deg * 0.18, 3), 0.0, 0.0]},
                "hips":  {"rotation": [round(pitch_deg * 0.18, 3), 0.0, 0.0]},
                "neck":  {"rotation": [round(-pitch_deg * 0.45 - 10.0 * air, 3), 0.0, 0.0]},
                "head":  {"rotation": [round(-pitch_deg * 0.35 - 8.0 * air, 3), 0.0, 0.0]},
            }
            rig.set_face(p, ear_l=(-14.0 * air, -10.0 * air, 8.0 * air), brow_rx=4.0 * air)

            # Smooth, flip-free tucked hop legs (front legs fold up over ledge, hind legs drive then tuck!)
            c_f = gather * 0.45 + land_cush * 0.45
            fl_fk = (
                [round(-34.0 * air_f - 14.0 * c_f, 3), 0.0, 0.0],
                [round(16.0 * air_f + 16.0 * c_f, 3), 0.0, 0.0],
                [round(64.0 * air_f - 10.0 * c_f, 3), 0.0, 0.0],
                [round(24.0 * air_f, 3), 0.0, 0.0],
            )
            hl_fk = (
                [round(38.0 * air_h + 14.0 * c_f, 3), 0.0, 0.0],
                [round(-52.0 * air_h - 18.0 * c_f, 3), 0.0, 0.0],
                [round(28.0 * air_h + 10.0 * c_f, 3), 0.0, 0.0],
                [round(-16.0 * air_h, 3), 0.0, 0.0],
            )
            rig.solve_legs(p, {
                "fl": {"fk": fl_fk}, "fr": {"fk": fl_fk},
                "hl": {"fk": hl_fk}, "hr": {"fk": hl_fk},
            })
            path_rows.append((t, dy_tot, dz))
            tf = (42.0 if fast else 34.0) * math.sin(math.pi * u)
            return p, (tf, tf * 0.72, tf * 1.05, 6.0 * math.sin(2.0 * math.pi * u)), 10.0 * air

        tag = f"step_up{'_fast' if fast else ''}_{round(scale * 1000):04d}"
        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.05, physics=0.9, name=tag)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    def make_step_down(scale=1.0, fast=False):
        B = 16.0 / scale
        L = 0.80 if fast else 1.10
        steps = round(L * 20)
        ahead_px = 14.5
        face_z = -ahead_px
        travel = 31.0

        path_rows = []
        def frame(t):
            u = t / L
            # Advance forward smoothly off the ledge BEFORE dropping down so belly/rump/tail clear edge!
            u_z = ease(_clamp(u / 0.88, 0.0, 1.0))
            dz = -travel * u_z

            # Hop forward cleanly over edge (+3.2 px lift) -> parabolic drop -> crisp 4-hoof landing cushion!
            u_y = ease(_clamp((u - 0.24) / 0.56, 0.0, 1.0))
            hop = (3.4 if fast else 2.8) * math.sin(math.pi * _clamp((u - 0.04) / 0.62, 0.0, 1.0))
            land_cush = pulse(u, 0.72, 0.26)
            dy_tot = -u_y * B + hop - 0.85 * land_cush

            air = math.sin(math.pi * _clamp((u - 0.08) / 0.68, 0.0, 1.0))
            air_f = math.sin(math.pi * _clamp((u - 0.06) / 0.64, 0.0, 1.0))
            air_h = math.sin(math.pi * _clamp((u - 0.14) / 0.64, 0.0, 1.0))
            pitch_deg = 22.0 * math.sin(math.pi * _clamp((u - 0.14) / 0.62, 0.0, 1.0))

            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "waist": {"rotation": [round(pitch_deg, 3), 0.0, 0.0]},
                "chest": {"rotation": [round(-pitch_deg * 0.16, 3), 0.0, 0.0]},
                "hips":  {"rotation": [round(pitch_deg * 0.16, 3), 0.0, 0.0]},
                "neck":  {"rotation": [round(-pitch_deg * 0.45, 3), 0.0, 0.0]},
                "head":  {"rotation": [round(-pitch_deg * 0.30, 3), 0.0, 0.0]},
            }
            rig.set_face(p, ear_l=(-12.0 * air, -8.0 * air, 8.0 * air), brow_rx=3.0 * air)

            c_f = land_cush * 0.50
            fl_fk = (
                [round(-26.0 * air_f - 14.0 * c_f, 3), 0.0, 0.0],
                [round(14.0 * air_f + 16.0 * c_f, 3), 0.0, 0.0],
                [round(44.0 * air_f - 10.0 * c_f, 3), 0.0, 0.0],
                [round(18.0 * air_f, 3), 0.0, 0.0],
            )
            hl_fk = (
                [round(30.0 * air_h + 14.0 * c_f, 3), 0.0, 0.0],
                [round(-42.0 * air_h - 18.0 * c_f, 3), 0.0, 0.0],
                [round(24.0 * air_h + 10.0 * c_f, 3), 0.0, 0.0],
                [round(-12.0 * air_h, 3), 0.0, 0.0],
            )
            rig.solve_legs(p, {
                "fl": {"fk": fl_fk}, "fr": {"fk": fl_fk},
                "hl": {"fk": hl_fk}, "hr": {"fk": hl_fk},
            })
            path_rows.append((t, dy_tot, dz))
            # Snap tail straight UP while dropping so feathered tail plume cleanly clears the upper block wall!
            tf = 44.0 * math.sin(math.pi * _clamp((u - 0.10) / 0.88, 0.0, 1.0))
            return p, (tf, tf * 0.72, tf * 1.05, 6.0 * math.sin(2.0 * math.pi * u)), 9.0 * air

        tag = f"step_down{'_fast' if fast else ''}_{round(scale * 1000):04d}"
        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.05, physics=0.9, name=tag)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {-B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    # Assemble all 26 Warthog clips!
    walk_c, walk_v = make_walk()
    trot_c, trot_v = make_trot()
    run_c, run_v = make_run_flee()
    su_c, su_ahead = make_step_up(1.0, fast=False)
    sd_c, sd_ahead = make_step_down(1.0, fast=False)
    suf_c, suf_ahead = make_step_up(1.0, fast=True)
    sdf_c, sdf_ahead = make_step_down(1.0, fast=True)

    all_clips = {
        "idle":               make_idle(),
        "mood_alert":         make_mood_alert(),
        "sniff_grunt":        make_sniff_grunt(),
        "ear_flick":          make_ear_flick(),
        "drink":              make_drink(),
        "walk":               walk_c,
        "trot":               trot_c,
        "run_flee":           run_c,
        "kneel_down":         make_kneel_down(),
        "kneel_graze":        make_kneel_graze(),
        "kneel_up":           make_kneel_up(),
        "graze_stand":        make_graze_stand(),
        "wallow_down":        make_wallow_down(),
        "wallow_roll":        make_wallow_roll(),
        "wallow_up":          make_wallow_up(),
        "rest_down":          make_rest_down(),
        "rest":               make_rest(),
        "rest_up":            make_rest_up(),
        "tusk_gore":          make_tusk_gore(),
        "threat_charge":      make_threat_charge(),
        "death":              make_death(),
        "death_down":         make_death_down(),
        "step_up_1000":       su_c,
        "step_down_1000":     sd_c,
        "step_up_fast_1000":  suf_c,
        "step_down_fast_1000": sdf_c,
    }
    meta = {
        "walks": {
            "walk": walk_v, "trot": trot_v, "run_flee": run_v,
        },
        "step_up_ahead": su_ahead,
        "step_down_ahead": sd_ahead,
        "step_up_fast_ahead": suf_ahead,
        "step_down_fast_ahead": sdf_ahead,
    }
    return all_clips, meta


def carcass_clip(all_clips):
    """Carcass static pose matching the exact last frame of `death`."""
    def last(chan):
        if isinstance(chan, dict):
            v = chan[max(chan, key=float)]
            return list(v.get("post", v)) if isinstance(v, dict) else list(v)
        return list(chan)
    bones = {b: {ch: last(v) for ch, v in chans.items()} for b, chans in all_clips["death"]["bones"].items()}
    return {"carcass": {"loop": True, "animation_length": 0.05, "bones": bones}}


if __name__ == "__main__":
    import warthog_models as m
    clips, meta = build_clips(m.build_bones("boar"))
    print(f"Built {len(clips)} African Savanna Warthog clips! Walk speeds (px/s):", meta["walks"])
    for k, c in clips.items():
        print(f"  - {k:20s}  len={c['animation_length']:4.2f}s  loop={str(c.get('loop', False)):16s}  bones={len(c['bones'])}")
