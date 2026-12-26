"""African Impala (Aepyceros melampus) Bespoke Animation & BlockMoves Engine (tools/impala_anims.py).

Built directly on the exact 34-bone sculpted rig from tools/impala_models.py (100% compatible across
Male Ram `impala.geo.json`, hornless Female Ewe `impala_female.geo.json`, and Baby Fawn `impala_fawn.geo.json`):
  - Exact analytical 4-bone antelope leg IK: anatomical shoulder/hip swing + exact 2-bone IK on
    `fore+cannon` (carpal knee bends forward -Z, cannon tucks cleanly back under chest!) and
    `gaskin+cannon` (hock bends backward +Z!), plus level-grounded cloven hoof counter-rotation.
  - 21 bespoke clips capturing unmistakable African Impala grace & personality:
      * Core & Alert:   idle, mood_alert, ear_flick, snort_alarm (hoof stamp + alarm snort!)
      * 4 Gaits:        walk (1.25 b/s), trot (2.75 b/s dancer trot), gallop (5.75 b/s rotary sprint),
                        pronk (5.00 b/s SIGNATURE high-arc stotting bound with tucked knees & flared tail!)
      * Graze & Drink:  graze_down, graze_loop (nibbling jaw + backward predator radar ears), graze_up, drink
      * Rest Posture:   rest_down (true ungulate knee-first fold), rest (cud-chew + blinks), rest_up
      * Ram Sparring:   horn_butt (hit tick 8), spar_lock (rutting horn-wrestle loop)
      * Death:          death, death_down (from rest) + auto-baked carcass pose
      * Block Moves:    step_up_1000, step_down_1000, step_up_fast_1000, step_down_fast_1000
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
    toe = 20.0 * lf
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
    """Smooth singularity-free GeckoLib [rx, 0, rz] (deg) mapping (0, -1, 0) onto unit vector d = (dx, dy, dz).
    Never flips +/-180 deg on small lateral sway!"""
    dx, dy, dz = d
    rx = math.degrees(math.atan2(dz, -dy))
    rz = math.degrees(math.atan2(-dx, math.hypot(dy, dz)))
    return [rx, 0.0, rz]


class ImpalaRig:
    """Exact measured pivots & analytical 4-bone FK/IK solver for the 34-bone African Impala rig."""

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

        self.head_piv = self.piv["head"]
        self.neck0_piv = self.piv["neck_base"]
        self.neck1_piv = self.piv["neck_mid"]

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

    def set_face(self, pose, blink=0.0, ear_l=(0.0, 0.0, 0.0), ear_r=None, jaw=0.0, tongue=0.0):
        """Apply facial micro-animations (blinking tucked eyelids, independent radar ears, grazing jaw/tongue)."""
        if ear_r is None:
            ear_r = (ear_l[0], -ear_l[1], -ear_l[2])
        pose["ear_l"] = {"rotation": [round(ear_l[0], 3), round(ear_l[1], 3), round(ear_l[2], 3)]}
        pose["ear_r"] = {"rotation": [round(ear_r[0], 3), round(ear_r[1], 3), round(ear_r[2], 3)]}
        b = _clamp(blink, 0.0, 1.0)
        pose["lid_l"] = {"position": [0.0, round(-0.92 * b, 3), 0.0]}
        pose["lid_r"] = {"position": [0.0, round(-0.92 * b, 3), 0.0]}
        pose["jaw"] = {"rotation": [round(jaw, 3), 0.0, 0.0]}
        pose["tongue"] = {"rotation": [round(tongue, 3), 0.0, 0.0]}

    def solve_leg(self, pose, tag, target_world, upper_rx=None, toe_pitch=0.0, fk=None):
        """Solve exact 4-bone antelope leg IK:
           - `upper` (shoulder/thigh) swings naturally (`upper_rx` auto-derived from target Z reach if omitted)
           - `mid` (`fore`/`gaskin`) + `low` (`cannon`) solved with exact analytical 2-bone IK to hit `target_world`!
           - `foot` (`hoof`) counter-rotates cleanly so cloven hooves stay flush at Y=0 during stance!
        """
        leg = self.legs[tag]
        u_n, m_n, l_n, f_n = leg["names"]
        if fk is not None:
            u_r, m_r, l_r, f_r = fk
            pose[u_n] = {"rotation": list(u_r)}
            pose[m_n] = {"rotation": list(m_r)}
            pose[l_n] = {"rotation": list(l_r)}
            pose[f_n] = {"rotation": list(f_r)}
            return

        # Auto-compute natural anatomical upper-arm / thigh swing RELATIVE TO REST OFFSET!
        if upper_rx is None:
            P_par, R_par = self.bone_world(pose, leg["parent"])
            p0_w = vadd(P_par, mat_vec(R_par, vsub(leg["p0"], self.piv[leg["parent"]])))
            rest_dz = leg["p3"][2] - leg["p0"][2]
            dz_shift = (target_world[2] - p0_w[2]) - rest_dz
            dy_lift = max(0.0, target_world[1] - leg["rest_y"])
            if tag[0] == "f":
                # Front shoulder leads forward on reach & lifts cleanly on knee tuck (0.0 deg at rest!)
                upper_rx = _clamp(dz_shift * 2.4 - dy_lift * 1.4, -26.0, 22.0)
            else:
                # Hind thigh drives the stride so stifle carries forward cleanly & hock NEVER jack-knifes!
                upper_rx = _clamp(dz_shift * 4.0 - dy_lift * 3.2, -48.0, 32.0)

        pose[u_n] = {"rotation": [round(upper_rx, 3), 0.0, 0.0]}
        # Reset m_n before reading its parent world transform
        pose.pop(m_n, None)
        P_mid, R_mid_par = self.bone_world(pose, m_n)

        # Express foot target in `upper`'s local frame centered at `m_n` pivot
        R_inv = transpose(R_mid_par)
        rel_w = vsub(target_world, P_mid)
        rel_loc = mat_vec(R_inv, rel_w)

        # Pole direction in local frame (front carpus bends -Z forward; hind hock bends +Z backward)
        pole_loc = mat_vec(R_inv, leg["pole"])
        # Clamp reach strictly inside 97.5% of l1+l2 so knee/hock NEVER hits straight-line flip singularity!
        max_r = (leg["l1"] + leg["l2"]) * 0.975
        min_r = abs(leg["l1"] - leg["l2"]) + 0.85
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

        # Smooth sagittal + lateral alignment relative to rest segment angles
        rx1_abs, _, rz1_abs = _dir_to_rx_rz(d1)
        m_rx = rx1_abs - leg["a1_rest"]
        m_rz = rz1_abs

        # Transform d2 into mid's rotated local frame to compute exact cannon rotation
        R_m = euler([m_rx, 0.0, m_rz])
        d2_in_m = mat_vec(transpose(R_m), d2)
        rx2_abs, _, rz2_abs = _dir_to_rx_rz(d2_in_m)
        l_rx = rx2_abs - leg["a2_rest"]
        l_rz = rz2_abs

        pose[m_n] = {"rotation": [round(m_rx, 3), 0.0, round(m_rz, 3)]}
        pose[l_n] = {"rotation": [round(l_rx, 3), 0.0, round(l_rz, 3)]}

        # Smooth, flip-free hoof counter-rotation so cloven hooves stay dead-level at Y=0 during stance!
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


def _bake_clip(rig, length, steps, frame_fn, loop=True, tail_lag=0.08, name=""):
    """Sample `frame_fn(t) -> (pose, tail_pitch, tail_wag)` across steps + apply organic secondary tail wave."""
    times = [length * k / steps for k in range(steps + 1)]
    raw_frames = []
    tail_p_raw = []
    tail_w_raw = []
    for t in times:
        p, tp, tw = frame_fn(t)
        raw_frames.append(p)
        tail_p_raw.append(tp)
        tail_w_raw.append(tw)

    # Secondary wave lag on tail_base -> tail_tip
    dt = length / steps
    lag_steps = max(1, round(tail_lag / max(1e-4, dt)))

    def _sample(arr, idx):
        if loop is True:
            return arr[idx % steps]
        return arr[max(0, min(steps, idx))]

    for i, p in enumerate(raw_frames):
        tp0 = tail_p_raw[i]
        tw0 = tail_w_raw[i]
        tp1 = _sample(tail_p_raw, i - lag_steps)
        tw1 = _sample(tail_w_raw, i - lag_steps)
        p["tail_base"] = {"rotation": [round(tp0, 3), 0.0, round(tw0, 3)]}
        p["tail_tip"]  = {"rotation": [round((tp1 - tp0) * 0.65 + tp1 * 0.25, 3), 0.0, round(tw1 * 1.15, 3)]}

    # Ensure strict loop seam parity at t=0 and t=length
    if loop is True:
        raw_frames[-1] = {b: {ch: list(v) for ch, v in chans.items()} for b, chans in raw_frames[0].items()}

    # Build clip dict directly
    idx_map = {round(t, 5): raw_frames[i] for i, t in enumerate(times)}
    made = clip(length, lambda t: idx_map[round(t, 5)], steps, loop=loop)
    _unwrap(made)
    return made


def build_clips(raw_bones):
    """Build the complete 21-clip African Impala animation suite + BlockMoves metadata."""
    rig = ImpalaRig(raw_bones)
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

    def standing_base(bob=0.0, pitch=0.0, yaw=0.0, roll=0.0, neck0=(0, 0, 0), neck1=(0, 0, 0), head=(0, 0, 0),
                      chest=(0, 0, 0), hips=(0, 0, 0)):
        return {
            "root":      {"position": [0.0, round(bob, 3), 0.0], "rotation": [0.0, 0.0, 0.0]},
            "waist":     {"rotation": [round(pitch, 3), round(yaw, 3), round(roll, 3)]},
            "chest":     {"rotation": [round(chest[0], 3), round(chest[1], 3), round(chest[2], 3)]},
            "hips":      {"rotation": [round(hips[0], 3), round(hips[1], 3), round(hips[2], 3)]},
            "neck_base": {"rotation": [round(neck0[0], 3), round(neck0[1], 3), round(neck0[2], 3)]},
            "neck_mid":  {"rotation": [round(neck1[0], 3), round(neck1[1], 3), round(neck1[2], 3)]},
            "head":      {"rotation": [round(head[0], 3), round(head[1], 3), round(head[2], 3)]},
        }

    # -------------------------------------------------------------------------
    # 1. CORE IDLE & ALERT MOODS
    # -------------------------------------------------------------------------
    def make_idle():
        L = 4.0
        steps = 80
        def frame(t):
            u = t / L
            # Gentle poised savanna breathing
            br = math.sin(2.0 * math.pi * u)
            br2 = math.sin(4.0 * math.pi * u)
            # Subtle curious lookout turn + double-blink + independent radar ear swivels!
            look_yaw = 10.0 * math.sin(2.0 * math.pi * u) * (0.6 + 0.4 * math.cos(2.0 * math.pi * u))
            look_p = -2.2 * br
            blink = pulse(t, 1.35, 0.22) + 0.85 * pulse(t, 1.72, 0.20)
            # Radar ears scan independently!
            el_y = 14.0 * pulse(t, 0.45, 0.85) - 10.0 * pulse(t, 2.40, 0.90)
            er_y = -12.0 * pulse(t, 0.95, 0.85) + 12.0 * pulse(t, 2.75, 0.90)
            el_x = 4.0 * math.sin(2.0 * math.pi * u)
            p = standing_base(
                bob=0.14 * br,
                pitch=0.6 * br,
                chest=(0.7 * br, look_yaw * 0.12, 0.0),
                hips=(-0.5 * br, 0.0, 0.0),
                neck0=(look_p * 0.5, look_yaw * 0.35, 0.0),
                neck1=(look_p * 0.5, look_yaw * 0.35, 0.0),
                head=(-look_p * 0.6 + 1.2 * br2, look_yaw * 0.55, 1.5 * math.sin(2.0 * math.pi * u)),
            )
            rig.set_face(p, blink=blink, ear_l=(el_x, el_y, 0.0), ear_r=(el_x, er_y, 0.0))
            rig.solve_legs(p, rest_feet)
            # Crisp little impala fly-flick on tail around t=2.8s!
            tw = 22.0 * math.sin(16.0 * math.pi * (t - 2.65)) * pulse(t, 2.65, 0.50) + 3.5 * br
            tp = 4.0 + 3.0 * pulse(t, 2.65, 0.50)
            return p, tp, tw
        return _bake_clip(rig, L, steps, frame, loop=True, tail_lag=0.07)

    def make_mood_alert():
        """High proud savanna sentry stance: tall swan neck, ears locked forward on predator, taut poise."""
        L = 2.4
        steps = 48
        def frame(t):
            u = t / L
            s = math.sin(2.0 * math.pi * u)
            scan = 14.0 * math.sin(2.0 * math.pi * u)
            p = standing_base(
                bob=0.02 + 0.08 * s,
                pitch=-2.2 + 0.5 * s,
                chest=(-1.0, scan * 0.15, 0.0),
                neck0=(-12.0 + 0.8 * s, scan * 0.35, 0.0),
                neck1=(-8.0 + 0.6 * s, scan * 0.35, 0.0),
                head=(14.0 - 0.8 * s, scan * 0.55, 0.0),
            )
            # Ears pricked sharply forward & wide listening!
            rig.set_face(p, blink=pulse(t, 1.80, 0.18),
                         ear_l=(8.0, 22.0 + 5.0 * s, -6.0),
                         ear_r=(8.0, -22.0 - 5.0 * s, 6.0))
            rig.solve_legs(p, rest_feet)
            return p, 14.0 + 3.0 * s, 4.0 * math.sin(4.0 * math.pi * u)
        return _bake_clip(rig, L, steps, frame, loop=True, tail_lag=0.06)

    def make_ear_flick():
        """Quick alert ear-swivel & double-flick one-shot (flush with idle(0) at both ends)."""
        L = 0.90
        steps = 18
        def frame(t):
            env = math.sin(math.pi * (t / L))
            w = math.sin(6.0 * math.pi * (t / L)) * env
            p = standing_base(
                bob=0.08 * env,
                neck0=(-3.0 * env, 4.0 * env, 0.0),
                head=(2.0 * env, 7.0 * env, 4.0 * w),
            )
            rig.set_face(p, blink=pulse(t, 0.30, 0.22),
                         ear_l=(12.0 * w, 28.0 * w, -10.0 * env),
                         ear_r=(-10.0 * w, -26.0 * w, 10.0 * env))
            rig.solve_legs(p, rest_feet)
            return p, 4.0 + 8.0 * env, 16.0 * w
        return _bake_clip(rig, L, steps, frame, loop=False, tail_lag=0.06)

    def make_snort_alarm():
        """Signature African Impala predator alarm: sharp head toss, alarm snort, right forehoof stamp & flared M-tail!"""
        L = 1.15
        steps = 23
        def frame(t):
            u = t / L
            env = math.sin(math.pi * u)
            # Quick forehoof stamp peaking at t=0.45s, slamming cleanly at t=0.68s!
            stomp = pulse(t, 0.18, 0.50)
            snort = pulse(t, 0.42, 0.44)
            p = standing_base(
                bob=-0.30 * stomp - 0.35 * pulse(t, 0.62, 0.24),
                pitch=-2.2 * stomp + 2.0 * pulse(t, 0.62, 0.24),
                chest=(-1.2 * stomp, -4.0 * stomp, -1.8 * stomp),
                neck0=(-14.0 * env + 10.0 * snort, 0.0, 0.0),
                neck1=(-8.0 * env + 8.0 * snort, 0.0, 0.0),
                head=(12.0 * env - 16.0 * snort, 0.0, 0.0),
            )
            rig.set_face(p, blink=pulse(t, 0.58, 0.18),
                         ear_l=(10.0 * env, 24.0 * env, -8.0 * env),
                         jaw=18.0 * snort)
            targs = {k: {"pos": list(v["pos"])} for k, v in rest_feet.items()}
            # Right foreleg stamps sharply up & forward then slams down!
            targs["fr"] = {
                "pos": [fr0[0], fr0[1] + 5.2 * stomp, fr0[2] - 2.6 * stomp],
                "toe": 22.0 * stomp,
            }
            rig.solve_legs(p, targs)
            return p, 4.0 + 52.0 * env, 12.0 * math.sin(4.0 * math.pi * u) * env
        return _bake_clip(rig, L, steps, frame, loop=False, tail_lag=0.06)

    # -------------------------------------------------------------------------
    # 2. FOUR SIGNATURE ANTELOPE GAITS (ZERO-SLIDE ANALYTICAL IK!)
    # -------------------------------------------------------------------------
    def make_walk():
        """Poised, dainty 4-beat savanna walk (1.00 s, stride 20.0 px = 1.25 b/s, 0.00 px/tick slide!)."""
        L = 1.00
        steps = 20
        speed_px = 20.0
        # hl -> fl -> hr -> fr, the fore foot 0.19 of a stride after its side's hind one, as filmed (tools/real_strides.py)
        after = 0.19
        phases = walk_feet(after)
        duty = 0.64
        def frame(t):
            u = t / L
            bob = 0.45 * math.cos(4.0 * math.pi * u) - 0.42
            pitch = 1.8 * math.sin(4.0 * math.pi * u)
            fore, hind = walk_sway(u, after, yaw=(2.8, 1.8), roll=(1.0, 2.0), down=duty)
            yaw, roll = 0.5 * (fore[0] + hind[0]), 0.5 * (fore[1] + hind[1])
            # Graceful antelope head-nod counter-balancing the stride (it keeps its time to the front feet)
            nod = 3.8 * math.sin(4.0 * math.pi * (u - (after - 0.25)) - 0.55)
            p = standing_base(
                bob=bob, pitch=pitch, yaw=yaw, roll=roll,
                chest=(pitch * 0.3, fore[0] - yaw, fore[1] - roll),
                hips=(-pitch * 0.3, hind[0] - yaw, hind[1] - roll),
                neck0=(4.0 + nod * 0.7, -fore[0] * 0.4, -fore[1] * 0.4),
                neck1=(2.0 + nod * 0.5, -fore[0] * 0.3, -fore[1] * 0.3),
                head=(-5.0 - nod * 0.9, -fore[0] * 0.2, -fore[1] * 0.2),
            )
            rig.set_face(p, blink=pulse(t, 0.40, 0.16),
                         ear_l=(2.0 * math.sin(2.0 * math.pi * u), 4.0 * math.cos(2.0 * math.pi * u), 0.0))
            targs = {}
            for tag, home in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                ph = (u + phases[tag]) % 1.0
                dz, dy, toe = _step_arc(ph, duty, speed_px, L, 3.2 if tag[0] == "f" else 3.0)
                targs[tag] = {"pos": [home[0], home[1] + dy, home[2] + dz], "toe": toe}
            rig.solve_legs(p, targs)
            return p, 9.0 + 4.0 * math.sin(4.0 * math.pi * u), 7.5 * math.sin(2.0 * math.pi * u)
        made = _bake_clip(rig, L, steps, frame, loop=True, tail_lag=0.07)
        return made, speed_px

    def make_trot():
        """Springy, buoyant diagonal antelope dancer-trot (0.65 s, stride 26.0 px = 2.50 b/s, lifted knees!)."""
        L = 0.65
        steps = 26
        speed_px = 40.0   # 40 px/s = 2.50 b/s, crisp grounded diagonal stance + buoyant lift!
        phases = {"fl": 0.00, "hr": 0.02, "fr": 0.50, "hl": 0.52}
        duty = 0.48
        def frame(t):
            u = t / L
            # Grounded stance compression & airy suspension bounce (all 4 hooves kiss Y=0 cleanly!)
            bob = 0.80 * math.sin(4.0 * math.pi * u - 0.85) - 0.85
            pitch = 2.6 * math.sin(4.0 * math.pi * u)
            roll = 2.0 * math.sin(2.0 * math.pi * u)
            yaw = 2.2 * math.cos(2.0 * math.pi * u)
            p = standing_base(
                bob=bob, pitch=pitch, yaw=yaw * 0.3, roll=roll * 0.4,
                chest=(-1.8 + pitch * 0.3, yaw * 0.5, -roll * 0.35),
                hips=(1.2 - pitch * 0.3, -yaw * 0.5, roll * 0.4),
                neck0=(-7.0 - pitch * 0.4, -yaw * 0.3, -roll * 0.25),
                neck1=(-4.0 - pitch * 0.3, -yaw * 0.2, 0.0),
                head=(9.5 + pitch * 0.5, -yaw * 0.2, 0.0),
            )
            rig.set_face(p, ear_l=(-6.0 + 3.0 * math.sin(4.0 * math.pi * u), 10.0, 0.0))
            targs = {}
            for tag, home in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                ph = (u + phases[tag]) % 1.0
                dz, dy, toe = _step_arc(ph, duty, speed_px, L, 4.2 if tag[0] == "f" else 3.2)
                targs[tag] = {"pos": [home[0], home[1] + dy, home[2] + dz], "toe": toe * 1.1}
            rig.solve_legs(p, targs)
            return p, 18.0 + 7.0 * math.sin(4.0 * math.pi * u), 9.0 * math.sin(2.0 * math.pi * u)
        made = _bake_clip(rig, L, steps, frame, loop=True, tail_lag=0.05)
        return made, speed_px

    def make_gallop():
        """Sleek full-stretch rotary savanna sprint (0.60 s, 64 px/s = 4.00 b/s, streamlined spine & pinned ears!)."""
        L = 0.60
        steps = 24
        speed_px = 64.0   # 4.00 b/s -> 38.4 px per bound, planted hooves & silky joint turns < 85 deg/tick!
        phases = {"hr": 0.00, "hl": 0.14, "fl": 0.50, "fr": 0.62}
        duty = 0.38
        def frame(t):
            u = t / L
            ang = 2.0 * math.pi * u
            # Lift cleanly during hind drive/flight (u=0.05..0.38), compress during front touchdown (u=0.45..0.85)!
            bob = 1.10 * math.sin(ang + 0.55) - 0.68
            spine_flex = 7.5 * math.cos(ang - 0.35)
            pitch = -5.8 * math.sin(ang - 0.30)
            p = standing_base(
                bob=bob, pitch=pitch,
                chest=(spine_flex * 0.45, 0.0, 0.0),
                hips=(-spine_flex * 0.55, 0.0, 0.0),
                neck0=(22.0 - pitch * 0.35, 0.0, 0.0),
                neck1=(11.0 - pitch * 0.20, 0.0, 0.0),
                head=(-26.0 + pitch * 0.35, 0.0, 0.0),
            )
            rig.set_face(p, ear_l=(-22.0, -16.0, 10.0))
            targs = {}
            for tag, home in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                ph = (u + phases[tag]) % 1.0
                dz, dy, toe = _step_arc(ph, duty, speed_px, L, 4.4 if tag[0] == "f" else 3.6)
                targs[tag] = {"pos": [home[0], home[1] + dy, home[2] + dz], "toe": toe * 1.1}
            rig.solve_legs(p, targs)
            return p, 32.0 + 14.0 * math.sin(ang), 6.0 * math.sin(ang)
        made = _bake_clip(rig, L, steps, frame, loop=True, tail_lag=0.05)
        return made, speed_px

    def make_pronk():
        """SIGNATURE African Impala Stotting / Pronking Bound (0.80 s, 56 px/s = 3.50 b/s):
           Explosive high-loft vertical leap (+6.5 px!) with front carpal knees tucked gracefully under chest,
           hind legs trailing cleanly back & arched in mid-air, proud swan neck, & flared snowy M-rump tail!"""
        L = 0.80
        steps = 32
        speed_px = 56.0
        phases = {"fl": 0.00, "fr": 0.03, "hl": 0.02, "hr": 0.05}
        duty = 0.24
        def frame(t):
            u = t / L
            air = math.sin(math.pi * _clamp((u - 0.22) / 0.66, 0.0, 1.0)) ** 1.2
            crouch = pulse(u, 0.00, 0.24) + pulse(u, 0.86, 0.16)
            bob = 6.6 * air - 0.95 * crouch
            launch = math.sin(math.pi * _clamp((u - 0.14) / 0.42, 0.0, 1.0))
            land   = math.sin(math.pi * _clamp((u - 0.56) / 0.36, 0.0, 1.0))
            pitch = -14.0 * launch + 10.0 * land
            arch = 8.5 * air
            p = standing_base(
                bob=bob, pitch=pitch,
                chest=(arch * 0.45, 0.0, 0.0),
                hips=(-arch * 0.55, 0.0, 0.0),
                neck0=(-10.0 * air + 6.0 * crouch, 0.0, 0.0),
                neck1=(-6.0 * air + 3.5 * crouch, 0.0, 0.0),
                head=(11.0 * air - 4.5 * crouch, 0.0, 0.0),
            )
            rig.set_face(p, ear_l=(-14.0 * air, -10.0 * air, 6.0 * air))
            targs = {}
            for tag, home in (("fl", fl0), ("fr", fr0), ("hl", hl0), ("hr", hr0)):
                ph = (u + phases[tag]) % 1.0
                dz, dy, toe = _step_arc(ph, duty, speed_px, L, 6.8 if tag[0] == "f" else 6.0)
                if tag[0] == "f":
                    targs[tag] = {
                        "pos": [home[0], home[1] + dy, home[2] + dz + 1.2 * air],
                        "upper_rx": -16.0 * air + 6.0 * land,
                        "toe": toe * 1.1 + 18.0 * air,
                    }
                else:
                    # Keep hind legs sleek & trailing gracefully back during flight — NEVER collapsed forward under belly!
                    targs[tag] = {
                        "pos": [home[0], home[1] + dy, home[2] + dz * 0.72 + 2.6 * air],
                        "upper_rx": _clamp((dz * 0.72) * 3.4 + 20.0 * air - 12.0 * land, -34.0, 30.0),
                        "toe": toe * 0.9 + 18.0 * air,
                    }
            rig.solve_legs(p, targs)
            return p, 14.0 + 56.0 * air, 8.0 * math.sin(2.0 * math.pi * u) * air
        made = _bake_clip(rig, L, steps, frame, loop=True, tail_lag=0.05)
        return made, speed_px

    # -------------------------------------------------------------------------
    # 3. GRAZING & DRINKING (Graceful Swan-Neck Reach to Grass & Water!)
    # -------------------------------------------------------------------------
    def _graze_pose(k, nibble=0.0, sway=0.0, ear_watch=0.0, blink=0.0):
        # Smoothly dips chest & swan neck so the petite white muzzle grazes grass (~Y = 0.8..1.6 px)
        # while spreading forelegs slightly for balanced antelope grazing stance!
        p = standing_base(
            bob=-1.35 * k,
            pitch=13.5 * k,
            chest=(5.5 * k, sway * 0.25 * k, 0.0),
            hips=(-4.5 * k, 0.0, 0.0),
            neck0=(56.0 * k + 2.2 * nibble, sway * 0.45 * k, 0.0),
            neck1=(34.0 * k + 1.8 * nibble, sway * 0.45 * k, 0.0),
            head=(-22.0 * k + 3.5 * nibble, sway * 0.35 * k, 0.0),
        )
        # While grazing, impala swivels its radar ears BACKWARD to listen for stalking lions!
        rig.set_face(
            p, blink=blink,
            ear_l=(-10.0 * k + 4.0 * ear_watch, -28.0 * k + 14.0 * ear_watch, 6.0 * k),
            ear_r=(-10.0 * k - 4.0 * ear_watch,  28.0 * k + 14.0 * ear_watch, -6.0 * k),
            jaw=max(0.0, 14.0 * nibble) * k,
            tongue=max(0.0, 10.0 * nibble) * k,
        )
        targs = {
            "fl": {"pos": [fl0[0] + 0.45 * k, fl0[1], fl0[2] - 1.45 * k]},
            "fr": {"pos": [fr0[0] - 0.45 * k, fr0[1], fr0[2] + 0.55 * k]},
            "hl": {"pos": list(hl0)},
            "hr": {"pos": list(hr0)},
        }
        rig.solve_legs(p, targs)
        return p

    def make_graze_down():
        L = 0.75
        steps = 15
        def frame(t):
            k = ease(t / L)
            p = _graze_pose(k)
            return p, 4.0 + 4.0 * k, 3.0 * math.sin(math.pi * k)
        return _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.07)

    def make_graze_loop():
        L = 2.60
        steps = 52
        def frame(t):
            u = t / L
            nibble = 0.5 + 0.5 * math.sin(6.0 * math.pi * u)
            sway = 14.0 * math.sin(2.0 * math.pi * u)
            ear_w = math.sin(4.0 * math.pi * u)
            p = _graze_pose(1.0, nibble=nibble, sway=sway, ear_watch=ear_w, blink=pulse(t, 1.25, 0.18))
            tw = 18.0 * math.sin(14.0 * math.pi * (t - 1.70)) * pulse(t, 1.70, 0.45) + 4.0 * math.sin(2.0 * math.pi * u)
            return p, 8.0 + 3.0 * math.sin(2.0 * math.pi * u), tw
        return _bake_clip(rig, L, steps, frame, loop=True, tail_lag=0.07)

    def make_graze_up():
        L = 0.75
        steps = 15
        def frame(t):
            k = 1.0 - ease(t / L)
            p = _graze_pose(k)
            return p, 4.0 + 4.0 * k, -3.0 * math.sin(math.pi * k)
        return _bake_clip(rig, L, steps, frame, loop=False, tail_lag=0.07)

    def make_drink():
        """Cautious savanna watering-hole drink (3.20 s): glides smoothly from standing into splayed drinking stance,
           takes gentle tongue laps with a wary mid-drink predator ear-perk, then rises smoothly back to standing!"""
        L = 3.20
        steps = 64
        def frame(t):
            u = t / L
            k_in = ease(_clamp(t / 0.68, 0.0, 1.0))
            k_out = 1.0 - ease(_clamp((t - 2.52) / 0.68, 0.0, 1.0))
            env = k_in * k_out
            # Cautious pause & micro-lift listening for crocodiles/lions mid-drink!
            caution = pulse(t, 1.48, 0.56) * env
            k = env * (1.0 - 0.14 * caution)
            lap = (0.5 + 0.5 * math.sin(10.0 * math.pi * u)) * env * (1.0 - caution)
            p = standing_base(
                bob=-1.75 * k,
                pitch=14.5 * k,
                chest=(6.0 * k, 0.0, 0.0),
                hips=(-4.5 * k, 0.0, 0.0),
                neck0=(58.0 * k - 8.0 * caution, 0.0, 0.0),
                neck1=(34.0 * k - 5.0 * caution, 0.0, 0.0),
                head=(-24.0 * k + 6.0 * caution + 2.0 * lap, 0.0, 0.0),
            )
            rig.set_face(
                p, blink=pulse(t, 2.20, 0.18),
                ear_l=(-8.0 * env + 18.0 * caution, -26.0 * env + 48.0 * caution, 0.0),
                ear_r=(-8.0 * env + 18.0 * caution,  26.0 * env - 48.0 * caution, 0.0),
                jaw=10.0 * lap,
                tongue=16.0 * lap,
            )
            targs = {
                "fl": {"pos": [fl0[0] + 0.95 * env, fl0[1], fl0[2] - 1.75 * env]},
                "fr": {"pos": [fr0[0] - 0.95 * env, fr0[1], fr0[2] - 1.75 * env]},
                "hl": {"pos": list(hl0)},
                "hr": {"pos": list(hr0)},
            }
            rig.solve_legs(p, targs)
            return p, 4.0 + 4.0 * env + 4.0 * caution, 4.5 * math.sin(2.0 * math.pi * u) * env
        return _bake_clip(rig, L, steps, frame, loop=False, tail_lag=0.07)

    # -------------------------------------------------------------------------
    # 4. RESTING POSTURE (True Ungulate Knee-First Fold onto Grass!)
    # -------------------------------------------------------------------------
    def _rest_pose(k_front, k_hind, breathe=0.0, chew=0.0, blink=0.0, look_y=0.0):
        # Belly settles cleanly onto grass (true ungulate flat-tucked legs — NO vertical stilt hooves!)
        k = 0.5 * (k_front + k_hind)
        bob = -10.4 * k - 0.65 * k_front * (1.0 - k_hind) + 0.12 * breathe * k
        pitch = 6.5 * (k_front - k_hind)
        p = standing_base(
            bob=bob,
            pitch=pitch + 0.5 * breathe,
            chest=(-1.0 * k + 0.6 * breathe, look_y * 0.10, 0.0),
            hips=(2.0 * k, 0.0, 0.0),
            neck0=(-4.0 * k + 0.8 * breathe, look_y * 0.35, 0.0),
            neck1=(-3.0 * k + 0.6 * breathe, look_y * 0.35, 0.0),
            head=(6.0 * k - 0.8 * breathe, look_y * 0.50, 0.0),
        )
        rig.set_face(
            p, blink=blink,
            ear_l=(-4.0 * k, -10.0 * k + 8.0 * math.sin(look_y * 0.1), 8.0 * k),
            jaw=max(0.0, 8.0 * chew) * k,
        )
        # True ungulate folded-leg FK: front knee bends forward & cannon + hoof tuck FLAT back under chest!
        fl_fk = ([ 28.0 * k_front, 0.0,  10.0 * k_front], [-92.0 * k_front, 0.0, 0.0], [150.0 * k_front, 0.0, 0.0], [10.0 * k_front, 0.0, 0.0])
        fr_fk = ([ 28.0 * k_front, 0.0, -10.0 * k_front], [-92.0 * k_front, 0.0, 0.0], [150.0 * k_front, 0.0, 0.0], [10.0 * k_front, 0.0, 0.0])
        # Hind thigh sweeps cleanly forward alongside flank, gaskin folds back & cannon + hoof tuck FLAT forward under belly!
        hl_fk = ([-68.0 * k_hind, 0.0,   8.0 * k_hind], [108.0 * k_hind, 0.0, 0.0], [-126.0 * k_hind, 0.0, 0.0], [-8.0 * k_hind, 0.0, 0.0])
        hr_fk = ([-68.0 * k_hind, 0.0,  -8.0 * k_hind], [108.0 * k_hind, 0.0, 0.0], [-126.0 * k_hind, 0.0, 0.0], [-8.0 * k_hind, 0.0, 0.0])
        rig.solve_legs(p, {
            "fl": {"fk": fl_fk}, "fr": {"fk": fr_fk},
            "hl": {"fk": hl_fk}, "hr": {"fk": hr_fk},
        })
        return p

    def make_rest_down():
        L = 1.20
        steps = 24
        def frame(t):
            u = t / L
            # Front carpal knees kneel first (0.0..0.68), hind legs fold up smoothly (0.14..0.96) so hooves stay clean!
            kf = ease(_clamp(u / 0.68, 0.0, 1.0))
            kh = ease(_clamp((u - 0.14) / 0.82, 0.0, 1.0))
            p = _rest_pose(kf, kh)
            return p, 4.0 - 8.0 * kh, 0.0
        return _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.08)

    def make_rest():
        L = 3.60
        steps = 72
        def frame(t):
            u = t / L
            br = math.sin(2.0 * math.pi * u)
            chew = max(0.0, math.sin(10.0 * math.pi * u)) * pulse(t, 0.60, 1.40)
            blink = pulse(t, 1.85, 0.34) + 0.9 * pulse(t, 2.35, 0.30)
            look_y = 8.0 * math.sin(2.0 * math.pi * u)
            p = _rest_pose(1.0, 1.0, breathe=br, chew=chew, blink=blink, look_y=look_y)
            return p, -4.0 + 2.0 * br, 2.5 * br
        return _bake_clip(rig, L, steps, frame, loop=True, tail_lag=0.08)

    def make_rest_up():
        L = 1.15
        steps = 23
        def frame(t):
            u = t / L
            # True ungulate stand-up: hind haunches push up first (0.04..0.82), then front legs straighten (0.28..1.0)!
            kh = 1.0 - ease(_clamp((u - 0.04) / 0.78, 0.0, 1.0))
            kf = 1.0 - ease(_clamp((u - 0.28) / 0.72, 0.0, 1.0))
            p = _rest_pose(kf, kh)
            return p, 4.0 - 8.0 * kh, 0.0
        return _bake_clip(rig, L, steps, frame, loop=False, tail_lag=0.08)

    # -------------------------------------------------------------------------
    # 5. MALE RAM SPARRING & DEFENSE (`horn_butt`, `spar_lock`)
    # -------------------------------------------------------------------------
    def make_horn_butt():
        """Fast ram lyre-horn sweep strike (0.85 s, hit tick 8 = 0.40 s) with braced driving hooves!"""
        L = 0.85
        steps = 17
        def frame(t):
            u = t / L
            coil = pulse(t, 0.02, 0.30)
            strike = pulse(t, 0.28, 0.28)
            follow = pulse(t, 0.44, 0.36)
            p = standing_base(
                bob=-1.05 * coil - 0.65 * strike,
                pitch=8.5 * strike - 4.0 * coil,
                chest=(4.0 * strike, -8.0 * coil + 12.0 * strike, 0.0),
                hips=(-3.0 * strike, 4.0 * coil - 6.0 * strike, 0.0),
                neck0=(46.0 * coil + 28.0 * strike - 14.0 * follow, -6.0 * coil + 10.0 * strike, 0.0),
                neck1=(28.0 * coil + 12.0 * strike - 8.0 * follow, -6.0 * coil + 10.0 * strike, 0.0),
                head=(34.0 * coil - 26.0 * strike - 18.0 * follow, -8.0 * coil + 14.0 * strike, 10.0 * strike),
            )
            rig.set_face(p, ear_l=(-22.0 * (coil + strike), -16.0 * (coil + strike), 8.0 * strike))
            targs = {
                "fl": {"pos": [fl0[0] + 0.55 * strike, fl0[1], fl0[2] - 1.65 * strike + 0.85 * coil]},
                "fr": {"pos": [fr0[0] - 0.55 * strike, fr0[1], fr0[2] - 0.85 * strike + 0.55 * coil]},
                "hl": {"pos": [hl0[0], hl0[1], hl0[2] + 1.15 * strike]},
                "hr": {"pos": [hr0[0], hr0[1], hr0[2] + 1.15 * strike]},
            }
            rig.solve_legs(p, targs)
            return p, 12.0 + 22.0 * strike, 10.0 * strike
        return _bake_clip(rig, L, steps, frame, loop=False, tail_lag=0.05)

    def make_spar_lock():
        """Rutting ram horn-wrestle bout (2.40 s): smoothly drops into low locked lyre horns, twists & shoves twice,
           then springs cleanly back upright (flush with idle & horn_butt at both ends!)."""
        L = 2.40
        steps = 48
        def frame(t):
            u = t / L
            k_in = ease(_clamp(t / 0.45, 0.0, 1.0))
            k_out = 1.0 - ease(_clamp((t - 1.95) / 0.45, 0.0, 1.0))
            env = k_in * k_out
            tw = math.sin(4.0 * math.pi * u) * env
            shove = math.sin(6.0 * math.pi * u) * env
            p = standing_base(
                bob=(-1.30 - 0.30 * shove) * env,
                pitch=(10.5 + 2.5 * shove) * env,
                chest=(4.5 * env, 6.0 * tw, 4.5 * tw),
                hips=(-4.0 * env, -5.0 * tw, -3.5 * tw),
                neck0=(46.0 * env + 4.0 * shove, 8.0 * tw, 6.0 * tw),
                neck1=(24.0 * env + 3.0 * shove, 8.0 * tw, 6.0 * tw),
                head=(24.0 * env - 4.0 * shove, 12.0 * tw, 18.0 * tw),
            )
            rig.set_face(p, ear_l=(-24.0 * env, -18.0 * env, 12.0 * env))
            targs = {
                "fl": {"pos": [fl0[0] + 0.90 * env, fl0[1], fl0[2] - 1.30 * env + 0.45 * tw]},
                "fr": {"pos": [fr0[0] - 0.90 * env, fr0[1], fr0[2] - 1.30 * env - 0.45 * tw]},
                "hl": {"pos": [hl0[0] + 0.50 * env, hl0[1], hl0[2] + 1.35 * env]},
                "hr": {"pos": [hr0[0] - 0.50 * env, hr0[1], hr0[2] + 1.35 * env]},
            }
            rig.solve_legs(p, targs)
            return p, 4.0 + 14.0 * env + 6.0 * shove, 14.0 * tw
        return _bake_clip(rig, L, steps, frame, loop=False, tail_lag=0.06)

    # -------------------------------------------------------------------------
    # 6. DEATH & CARCASS (`death`, `death_down`)
    # -------------------------------------------------------------------------
    def _death_pose(k):
        # Natural collapse onto left flank: roll around WAIST (pivot Y=16.3) so flank & head rest FLUSH on grass (minY >= 0.0)!
        p = {
            "root":      {"position": [0.0, round(-9.4 * k, 3), 0.0], "rotation": [0.0, 0.0, 0.0]},
            "waist":     {"rotation": [round(4.0 * k, 3), round(-8.0 * k, 3), round(86.0 * k, 3)]},
            "chest":     {"rotation": [round(3.0 * k, 3), round(-6.0 * k, 3), 0.0]},
            "hips":      {"rotation": [round(-4.0 * k, 3), round(6.0 * k, 3), 0.0]},
            "neck_base": {"rotation": [round(20.0 * k, 3), round(-10.0 * k, 3), round(-10.0 * k, 3)]},
            "neck_mid":  {"rotation": [round(14.0 * k, 3), round(-8.0 * k, 3), round(-8.0 * k, 3)]},
            "head":      {"rotation": [round(-10.0 * k, 3), round(-6.0 * k, 3), round(-10.0 * k, 3)]},
        }
        rig.set_face(p, blink=k, ear_l=(-26.0 * k, -18.0 * k, 22.0 * k), jaw=10.0 * k, tongue=12.0 * k)
        # Relaxed sprawled side-lying legs cleanly resting at Y >= 0.2!
        fl_fk = ([ 16.0 * k, 0.0, -14.0 * k], [-24.0 * k, 0.0, 0.0], [52.0 * k, 0.0, 0.0], [18.0 * k, 0.0, 0.0])
        fr_fk = ([-12.0 * k, 0.0,  18.0 * k], [-32.0 * k, 0.0, 0.0], [64.0 * k, 0.0, 0.0], [22.0 * k, 0.0, 0.0])
        hl_fk = ([ 14.0 * k, 0.0, -14.0 * k], [ 28.0 * k, 0.0, 0.0], [-36.0 * k, 0.0, 0.0], [16.0 * k, 0.0, 0.0])
        hr_fk = ([-16.0 * k, 0.0,  18.0 * k], [ 42.0 * k, 0.0, 0.0], [-48.0 * k, 0.0, 0.0], [20.0 * k, 0.0, 0.0])
        rig.solve_legs(p, {"fl": {"fk": fl_fk}, "fr": {"fk": fr_fk}, "hl": {"fk": hl_fk}, "hr": {"fk": hr_fk}})
        return p

    def make_death():
        L = 1.15
        steps = 23
        def frame(t):
            k = ease(t / L)
            p = _death_pose(k)
            return p, -10.0 * k, -14.0 * k
        return _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.06)

    def make_death_down():
        L = 0.90
        steps = 18
        def frame(t):
            u = ease(t / L)
            p0 = _rest_pose(1.0, 1.0)
            p1 = _death_pose(1.0)
            p = {}
            all_b = set(p0.keys()) | set(p1.keys())
            for b in all_b:
                p[b] = {}
                for ch in ("position", "rotation"):
                    v0 = p0.get(b, {}).get(ch, [0.0, 0.0, 0.0])
                    v1 = p1.get(b, {}).get(ch, [0.0, 0.0, 0.0])
                    if ch in p0.get(b, {}) or ch in p1.get(b, {}):
                        p[b][ch] = [round(v0[i] + (v1[i] - v0[i]) * u, 3) for i in range(3)]
            return p, -4.0 - 6.0 * u, -14.0 * u
        return _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.06)

    # -------------------------------------------------------------------------
    # 7. ATHLETIC ANTELOPE BLOCK MOVES (step_up_1000, step_down_1000, fast!)
    #    Real-weight biomechanics: hooves plant solidly on BOTH ledges with zero
    #    crane-floating, crisp anticipation crouch & springy antelope vault on fast!
    # -------------------------------------------------------------------------
    def make_step_up(scale=1.0, fast=False):
        B = 16.0 / scale
        L = 0.80 if fast else 1.25
        steps = round(L * 20)
        ahead_px = 14.5     # snout is at -13.8 px -> crisp clean clearance ahead of the 1-block wall!
        face_z = -ahead_px
        front_z = fl0[2]
        hind_z  = hl0[2]
        travel = round(hind_z - (face_z - 5.8), 2)

        fl_mid_z = face_z - 3.6
        fr_mid_z = face_z - 5.0
        hl_mid_z = face_z + 6.4
        hr_mid_z = face_z + 7.4

        if fast:
            # SIGNATURE AGILE IMPALA 1-BLOCK SPRING-VAULT:
            # 0.00..0.16s: coiled hind gather; 0.14..0.50s: crisp springy vault with tucked front knees;
            # 0.50..0.80s: light staggered dancer landing + cushion absorption on upper block!
            plans = {
                "fl": [
                    (fl0[0], fl0[1], front_z, 0.0),
                    (0.12, 0.44, (fl0[0], fl0[1] + B, fl_mid_z - 1.2, 0.0)),
                    (0.54, 0.76, (fl0[0], fl0[1] + B, front_z - travel, 0.0)),
                ],
                "fr": [
                    (fr0[0], fr0[1], front_z, 0.0),
                    (0.16, 0.48, (fr0[0], fr0[1] + B, fr_mid_z - 1.6, 0.0)),
                    (0.58, 0.78, (fr0[0], fr0[1] + B, front_z - travel, 0.0)),
                ],
                "hl": [
                    (hl0[0], hl0[1], hind_z, 0.0),
                    (0.04, 0.24, (hl0[0], hl0[1], hl_mid_z + 0.6, 0.0)),
                    (0.34, 0.68, (hl0[0], hl0[1] + B, hind_z - travel, 0.0)),
                ],
                "hr": [
                    (hr0[0], hr0[1], hind_z, 0.0),
                    (0.08, 0.28, (hr0[0], hr0[1], hr_mid_z + 0.4, 0.0)),
                    (0.38, 0.72, (hr0[0], hr0[1] + B, hind_z - travel, 0.0)),
                ],
            }
            m0 = m1 = 0.72 * travel
        else:
            # POISED WALKING STEP-UP:
            # Hind hooves stay SOLIDLY planted on Y=0 while front hooves climb & plant onto Y=16,
            # then hind legs push off smoothly and vault cleanly onto the upper block!
            plans = {
                "fl": [
                    (fl0[0], fl0[1], front_z, 0.0),
                    (0.10, 0.46, (fl0[0], fl0[1] + B, fl_mid_z, 0.0)),
                    (0.76, 1.12, (fl0[0], fl0[1] + B, front_z - travel, 0.0)),
                ],
                "fr": [
                    (fr0[0], fr0[1], front_z, 0.0),
                    (0.26, 0.60, (fr0[0], fr0[1] + B, fr_mid_z, 0.0)),
                    (0.88, 1.22, (fr0[0], fr0[1] + B, front_z - travel, 0.0)),
                ],
                "hl": [
                    (hl0[0], hl0[1], hind_z, 0.0),
                    (0.06, 0.36, (hl0[0], hl0[1], hl_mid_z, 0.0)),
                    (0.62, 1.02, (hl0[0], hl0[1] + B, hind_z - travel, 0.0)),
                ],
                "hr": [
                    (hr0[0], hr0[1], hind_z, 0.0),
                    (0.20, 0.52, (hr0[0], hr0[1], hr_mid_z, 0.0)),
                    (0.74, 1.14, (hr0[0], hr0[1] + B, hind_z - travel, 0.0)),
                ],
            }
            m0 = m1 = 0.58 * travel

        path_rows = []
        raw_dy = []
        for ii in range(steps + 1):
            tt = L * ii / steps
            if fast:
                # Coiled gather (-1.1 px) -> explosive springy vault (+2.6 px arc) -> dancer landing cushion (-0.8 px)!
                crouch = pulse(tt, 0.00, 0.18)
                uf = ease(_clamp((tt - 0.08) / 0.32, 0.0, 1.0))
                ub = ease(_clamp((tt - 0.34) / 0.36, 0.0, 1.0))
                vault_arc = (2.6 / scale) * math.sin(math.pi * _clamp((tt - 0.14) / 0.46, 0.0, 1.0))
                cushion = pulse(tt, 0.54, 0.22)
                dy_v = (0.46 * uf + 0.54 * ub) * B + vault_arc - 1.10 * crouch - 0.80 * cushion
            else:
                # Exact geometric sweet spot: hind hooves stay planted on Y=0 while shoulders clear Y=16 smoothly!
                crouch = pulse(tt, 0.00, 0.20)
                uf = ease(_clamp((tt - 0.05) / 0.38, 0.0, 1.0))
                ub = ease(_clamp((tt - 0.56) / 0.52, 0.0, 1.0))
                lift_arc = (1.9 / scale) * math.sin(math.pi * _clamp((tt - 0.12) / 0.78, 0.0, 1.0))
                dy_v = (0.48 * uf + 0.52 * ub) * B + lift_arc - 0.55 * crouch
            raw_dy.append(dy_v)

        def frame(t):
            u = t / L
            idx = min(steps, max(0, round(u * steps)))
            dz = -_hermite(u, travel, m0, m1)
            dy_tot = raw_dy[idx]
            if fast:
                crouch = pulse(t, 0.00, 0.18)
                uf = ease(_clamp((t - 0.08) / 0.32, 0.0, 1.0))
                ub = ease(_clamp((t - 0.34) / 0.36, 0.0, 1.0))
                air_vault = pulse(t, 0.14, 0.44)
                cushion = pulse(t, 0.54, 0.22)
                pitch_deg = _clamp(-30.0 * (uf - ub) - 8.0 * air_vault + 6.0 * cushion + 4.0 * crouch, -35.0, 10.0)
                spine_arch = 7.0 * air_vault - 4.0 * cushion
                neck_reach = -10.0 * air_vault + 12.0 * crouch + 8.0 * cushion
            else:
                crouch = pulse(t, 0.00, 0.20)
                uf = ease(_clamp((t - 0.05) / 0.38, 0.0, 1.0))
                ub = ease(_clamp((t - 0.56) / 0.52, 0.0, 1.0))
                pitch_deg = _clamp(-math.degrees(math.atan2((uf - ub) * B, 15.5)), -34.0, 6.0)
                spine_arch = 4.5 * math.sin(math.pi * _clamp((t - 0.15) / 0.75, 0.0, 1.0))
                neck_reach = 8.0 * crouch + 6.0 * math.sin(math.pi * _clamp((t - 0.10) / 0.70, 0.0, 1.0))
            roll_deg = (1.8 if fast else 2.6) * math.sin(2.0 * math.pi * u)
            p = {
                "root":      {"position": [0.0, round(dy_tot, 3), round(dz, 3)], "rotation": [0.0, 0.0, 0.0]},
                "waist":     {"rotation": [round(pitch_deg, 3), 0.0, round(roll_deg * 0.5, 3)]},
                "chest":     {"rotation": [round(-pitch_deg * 0.18 + spine_arch * 0.5, 3), 0.0, round(-roll_deg * 0.35, 3)]},
                "hips":      {"rotation": [round(pitch_deg * 0.14 - spine_arch * 0.6, 3), 0.0, round(roll_deg * 0.35, 3)]},
                "neck_base": {"rotation": [round(-pitch_deg * 0.48 + neck_reach * 0.6, 3), 0.0, 0.0]},
                "neck_mid":  {"rotation": [round(-pitch_deg * 0.30 + neck_reach * 0.4, 3), 0.0, 0.0]},
                "head":      {"rotation": [round(-pitch_deg * 0.25 - neck_reach * 0.5, 3), 0.0, 0.0]},
            }
            rig.set_face(p, ear_l=((-14.0 if fast else -5.0) * math.sin(math.pi * u), (-8.0 if fast else 6.0) * math.sin(math.pi * u), 0.0))
            targs = {}
            flift = 3.2 if fast else 2.4
            hlift = 3.2 if fast else 2.6
            for tag in ("fl", "fr", "hl", "hr"):
                pos_w, _, toe = foot_at(t, plans[tag], lift=flift if tag[0] == "f" else hlift, reach=(tag[0] == "f"))
                targs[tag] = {"pos": pos_w, "toe": toe}
            rig.solve_legs(p, targs)
            p["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
            path_rows.append((t, dy_tot, dz))
            tail_flare = (36.0 if fast else 14.0) + (28.0 if fast else 16.0) * math.sin(math.pi * u)
            return p, tail_flare, 6.0 * math.sin(2.0 * math.pi * u)

        tag = f"step_up{'_fast' if fast else ''}_{round(scale * 1000):04d}"
        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.05 if fast else 0.06, name=tag)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    def make_step_down(scale=1.0, fast=False):
        B = 16.0 / scale
        L = 0.85 if fast else 1.25
        steps = round(L * 20)
        ahead_px = 13.5
        face_z = -ahead_px
        front_z = fl0[2]
        hind_z  = hl0[2]
        travel = round(hind_z - (face_z - 7.5), 2)

        fl_mid_z = face_z - 4.4
        fr_mid_z = face_z - 5.8
        hl_mid_z = face_z + 5.6
        hr_mid_z = face_z + 6.6

        if fast:
            # AGILE IMPALA DROP-BOUND:
            # Crisp edge spring -> athletic downward drop -> solid front hoof catch on Y=-16 + cushion -> rebound!
            plans = {
                "fl": [
                    (fl0[0], fl0[1], front_z, 0.0),
                    (0.08, 0.42, (fl0[0], fl0[1] - B, fl_mid_z - 1.4, 0.0)),
                    (0.54, 0.80, (fl0[0], fl0[1] - B, front_z - travel, 0.0)),
                ],
                "fr": [
                    (fr0[0], fr0[1], front_z, 0.0),
                    (0.14, 0.46, (fr0[0], fr0[1] - B, fr_mid_z - 1.8, 0.0)),
                    (0.58, 0.83, (fr0[0], fr0[1] - B, front_z - travel, 0.0)),
                ],
                "hl": [
                    (hl0[0], hl0[1], hind_z, 0.0),
                    (0.04, 0.26, (hl0[0], hl0[1], hl_mid_z, 0.0)),
                    (0.38, 0.68, (hl0[0], hl0[1] - B, hind_z - travel, 0.0)),
                ],
                "hr": [
                    (hr0[0], hr0[1], hind_z, 0.0),
                    (0.08, 0.30, (hr0[0], hr0[1], hr_mid_z, 0.0)),
                    (0.42, 0.72, (hr0[0], hr0[1] - B, hind_z - travel, 0.0)),
                ],
            }
            m0 = m1 = 0.72 * travel
        else:
            # GRACEFUL WALK STEP-DOWN:
            # Front hooves descend & plant cleanly on Y=-16 while hind hips stay +5 px above Y=0 (zero hock flip!),
            # then hind legs step smoothly down off the edge!
            plans = {
                "fl": [
                    (fl0[0], fl0[1], front_z, 0.0),
                    (0.08, 0.46, (fl0[0], fl0[1] - B, fl_mid_z, 0.0)),
                    (0.74, 1.12, (fl0[0], fl0[1] - B, front_z - travel, 0.0)),
                ],
                "fr": [
                    (fr0[0], fr0[1], front_z, 0.0),
                    (0.22, 0.60, (fr0[0], fr0[1] - B, fr_mid_z, 0.0)),
                    (0.86, 1.22, (fr0[0], fr0[1] - B, front_z - travel, 0.0)),
                ],
                "hl": [
                    (hl0[0], hl0[1], hind_z, 0.0),
                    (0.06, 0.36, (hl0[0], hl0[1], hl_mid_z, 0.0)),
                    (0.56, 0.96, (hl0[0], hl0[1] - B, hind_z - travel, 0.0)),
                ],
                "hr": [
                    (hr0[0], hr0[1], hind_z, 0.0),
                    (0.14, 0.44, (hr0[0], hr0[1], hr_mid_z, 0.0)),
                    (0.64, 1.04, (hr0[0], hr0[1] - B, hind_z - travel, 0.0)),
                ],
            }
            m0 = m1 = 0.58 * travel

        path_rows = []
        raw_dy = []
        for ii in range(steps + 1):
            tt = L * ii / steps
            if fast:
                # Edge spring (+1.8 px) -> agile arc drop synced with hind step-off -> clean 4-hoof landing cushion!
                hop = (1.8 / scale) * math.sin(math.pi * _clamp((tt - 0.06) / 0.62, 0.0, 1.0))
                uf = ease(_clamp((tt - 0.12) / 0.34, 0.0, 1.0))
                ub = ease(_clamp((tt - 0.44) / 0.34, 0.0, 1.0))
                cushion = pulse(tt, 0.60, 0.24)
                dy_v = -(0.50 * uf + 0.50 * ub) * B + hop - 0.70 * cushion
            else:
                # Balanced descent: front reaches Y=-16 cleanly while hind hips clear Y=0 with zero flip!
                uf = ease(_clamp((tt - 0.12) / 0.46, 0.0, 1.0))
                ub = ease(_clamp((tt - 0.58) / 0.50, 0.0, 1.0))
                arc = (1.4 / scale) * math.sin(math.pi * _clamp((tt - 0.14) / 0.86, 0.0, 1.0))
                cushion = pulse(tt, 0.50, 0.28)
                dy_v = -(0.52 * uf + 0.48 * ub) * B + arc - 0.55 * cushion
            raw_dy.append(dy_v)

        def frame(t):
            u = t / L
            idx = min(steps, max(0, round(u * steps)))
            dz = -_hermite(u, travel, m0, m1)
            dy_tot = raw_dy[idx]
            if fast:
                uf = ease(_clamp((t - 0.12) / 0.34, 0.0, 1.0))
                ub = ease(_clamp((t - 0.44) / 0.34, 0.0, 1.0))
                cushion = pulse(t, 0.60, 0.24)
                pitch_deg = _clamp(30.0 * (uf - ub) + 4.0 * cushion, -6.0, 32.0)
                neck_look = 14.0 * pulse(t, 0.06, 0.38) - 10.0 * cushion
            else:
                uf = ease(_clamp((t - 0.12) / 0.46, 0.0, 1.0))
                ub = ease(_clamp((t - 0.58) / 0.50, 0.0, 1.0))
                cushion = pulse(t, 0.50, 0.28)
                pitch_deg = _clamp(math.degrees(math.atan2((uf - ub) * B, 15.5)), -6.0, 32.0)
                neck_look = 12.0 * pulse(t, 0.06, 0.44) - 6.0 * cushion
            roll_deg = (1.8 if fast else 2.4) * math.sin(2.0 * math.pi * u)
            p = {
                "root":      {"position": [0.0, round(dy_tot, 3), round(dz, 3)], "rotation": [0.0, 0.0, 0.0]},
                "waist":     {"rotation": [round(pitch_deg, 3), 0.0, round(roll_deg * 0.5, 3)]},
                "chest":     {"rotation": [round(-pitch_deg * 0.16, 3), 0.0, round(-roll_deg * 0.35, 3)]},
                "hips":      {"rotation": [round(pitch_deg * 0.14, 3), 0.0, round(roll_deg * 0.35, 3)]},
                "neck_base": {"rotation": [round(-pitch_deg * 0.46 + neck_look * 0.55, 3), 0.0, 0.0]},
                "neck_mid":  {"rotation": [round(-pitch_deg * 0.28 + neck_look * 0.45, 3), 0.0, 0.0]},
                "head":      {"rotation": [round(-pitch_deg * 0.24 - neck_look * 0.45, 3), 0.0, 0.0]},
            }
            rig.set_face(p, ear_l=((-12.0 if fast else -4.0) * math.sin(math.pi * u), (10.0 if fast else 6.0) * math.sin(math.pi * u), 0.0))
            targs = {}
            flift = 2.0 if fast else 1.8
            hlift = 2.0 if fast else 1.8
            for tag in ("fl", "fr", "hl", "hr"):
                pos_w, _, toe = foot_at(t, plans[tag], lift=flift if tag[0] == "f" else hlift, reach=False)
                targs[tag] = {"pos": pos_w, "toe": toe}
            rig.solve_legs(p, targs)
            p["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
            path_rows.append((t, dy_tot, dz))
            tail_flare = (36.0 if fast else 32.0) + (28.0 if fast else 24.0) * math.sin(math.pi * u)
            return p, tail_flare, 5.0 * math.sin(2.0 * math.pi * u)

        tag = f"step_down{'_fast' if fast else ''}_{round(scale * 1000):04d}"
        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.05 if fast else 0.06, name=tag)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {-B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    # Assemble all 21 clips!
    walk_c, walk_v = make_walk()
    trot_c, trot_v = make_trot()
    gal_c, gal_v = make_gallop()
    prk_c, prk_v = make_pronk()
    su_c, su_ahead = make_step_up(1.0, fast=False)
    sd_c, sd_ahead = make_step_down(1.0, fast=False)
    suf_c, suf_ahead = make_step_up(1.0, fast=True)
    sdf_c, sdf_ahead = make_step_down(1.0, fast=True)

    all_clips = {
        "idle":               make_idle(),
        "mood_alert":         make_mood_alert(),
        "ear_flick":          make_ear_flick(),
        "snort_alarm":        make_snort_alarm(),
        "walk":               walk_c,
        "trot":               trot_c,
        "gallop":             gal_c,
        "pronk":              prk_c,
        "graze_down":         make_graze_down(),
        "graze_loop":         make_graze_loop(),
        "graze_up":           make_graze_up(),
        "drink":              make_drink(),
        "rest_down":          make_rest_down(),
        "rest":               make_rest(),
        "rest_up":            make_rest_up(),
        "horn_butt":          make_horn_butt(),
        "spar_lock":          make_spar_lock(),
        "death":              make_death(),
        "death_down":         make_death_down(),
        "step_up_1000":       su_c,
        "step_down_1000":     sd_c,
        "step_up_fast_1000":  suf_c,
        "step_down_fast_1000": sdf_c,
    }
    meta = {
        "walks": {
            "walk": walk_v, "trot": trot_v, "gallop": gal_v, "pronk": prk_v,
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
    import impala_models as m
    clips, meta = build_clips(m.build_bones("male"))
    print(f"Built {len(clips)} African Impala clips! Walk speeds (px/s):", meta["walks"])
    for k, c in clips.items():
        print(f"  - {k:20s}  len={c['animation_length']:4.2f}s  loop={str(c.get('loop', False)):16s}  bones={len(c['bones'])}")
