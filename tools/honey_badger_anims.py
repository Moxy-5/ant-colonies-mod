"""African Honey Badger / Ratel (Mellivora capensis) Bespoke Animation & Physics Engine.

Built directly on the exact 28-bone real-anatomy rig from tools/honey_badger_models.py:
  - Analytical 3-bone mammalian leg IK (`upper` -> `lower` -> `paw`) with backward-bending
    elbow (+Z) and hock (+Z) plus dead-level planted paws (`0.00 px` foot slide!).
  - Spring-damped secondary tail physics (`tail_1` -> `tail_2` -> `tail_3`) with travelling
    wave lag: relaxed trail in idle/walk, brisk flagged carriage in jog-trot, high defensive
    over-back curl in `snarl_threat` and `mood_alert`!
  - 22 bespoke clips capturing unmistakable real *Mellivora capensis* behavior:
      * Core & Foraging:   idle, mood_alert, sniff_ground, drink, eat_honey, shake_off
      * 3 Real Gaits:      walk (rolling prowl), trot (iconic flagged-tail jog-trot),
                           run (fearless low-slung bounding charge)
      * Defense & Raids:   snarl_threat (rattle-snarl + tail curl), bite_lunge (hit tick 7),
                           dig_burrow (rapid 4cm claw excavation), hive_raid_swipe (hit tick 9)
      * Rest & Sleep:      rest_down, rest, rest_up
      * Death & Carcass:   death, death_down + auto-baked carcass pose
      * 1-Block Moves:     step_up_1000, step_down_1000, step_up_fast_1000, step_down_fast_1000
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import (  # noqa: E402
    clip, cross, euler, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub,
)
from motion_kit import (  # noqa: E402
    walk_feet, walk_sway,
    ease, stride, two_bone,
)


def _aim_safe(a, b):
    """Singularity-safe 3x3 rotation matrix mapping unit vector a onto unit vector b."""
    au, bu = unit(a), unit(b)
    c = au[0] * bu[0] + au[1] * bu[1] + au[2] * bu[2]
    if c > 0.999999:
        return [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]
    if c < -0.999999:
        ax = [1.0, 0.0, 0.0] if abs(au[0]) < 0.9 else [0.0, 1.0, 0.0]
        u = unit(cross(au, ax))
        return [
            [2.0 * u[0] * u[0] - 1.0, 2.0 * u[0] * u[1],       2.0 * u[0] * u[2]],
            [2.0 * u[1] * u[0],       2.0 * u[1] * u[1] - 1.0, 2.0 * u[1] * u[2]],
            [2.0 * u[2] * u[0],       2.0 * u[2] * u[1],       2.0 * u[2] * u[2] - 1.0],
        ]
    v = cross(au, bu)
    k = [[0.0, -v[2], v[1]], [v[2], 0.0, -v[0]], [-v[1], v[0], 0.0]]
    k2 = mat_mul(k, k)
    s = 1.0 / (1.0 + c)
    return [[(1.0 if i == j else 0.0) + k[i][j] + k2[i][j] * s for j in range(3)] for i in range(3)]


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def pulse(t, t0, dur):
    """Smooth C1 bell-curve pulse (0 -> 1 -> 0) over [t0, t0 + dur]."""
    if dur <= 1e-6 or t <= t0 or t >= t0 + dur:
        return 0.0
    s = math.sin(math.pi * (t - t0) / dur)
    return s * s


def _step_arc(ph, duty, speed_px, length, lift_px):
    """Zero-slide foot arc from motion_kit.stride(ph, duty): returns (dz_world, dy_world, toe_deg)."""
    sw, lf = stride(ph, duty)
    stance_span = speed_px * length * duty
    dz = -0.5 * sw * stance_span
    dy = lf * lift_px
    toe = 16.0 * lf
    return dz, dy, toe


def _unwrap(made):
    """Keep consecutive rotation keyframes within 180 deg so GeckoLib never spins the long way."""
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
    """Singularity-free GeckoLib [rx, 0, rz] (deg) mapping local (0, -1, 0) onto unit vector d."""
    dx, dy, dz = d
    rx = math.degrees(math.atan2(dz, -dy))
    rz = math.degrees(math.atan2(-dx, math.hypot(dy, dz)))
    return [rx, 0.0, rz]


class HoneyBadgerRig:
    """Exact measured pivots & analytical 3-bone FK/IK solver for the 28-bone Honey Badger rig."""

    def __init__(self, raw_bones):
        self.by_name = {b["name"]: b for b in raw_bones}
        self.piv = {b["name"]: list(b["pivot"]) for b in raw_bones}
        self.parent = {b["name"]: b.get("parent") for b in raw_bones}

        self.legs = {}
        for tag, parent_bone, side, upper_n, lower_n, paw_n, pole in (
            ("fl", "chest",  1, "leg_fl_upper", "leg_fl_lower", "leg_fl_paw", [ 0.28, 0.0, 1.0]),
            ("fr", "chest", -1, "leg_fr_upper", "leg_fr_lower", "leg_fr_paw", [-0.28, 0.0, 1.0]),
            ("hl", "hips",   1, "leg_hl_upper", "leg_hl_lower", "leg_hl_paw", [ 0.22, 0.0, 1.0]),
            ("hr", "hips",  -1, "leg_hr_upper", "leg_hr_lower", "leg_hr_paw", [-0.22, 0.0, 1.0]),
        ):
            p0 = self.piv[upper_n]
            p1 = self.piv[lower_n]
            p2 = self.piv[paw_n]
            v0 = vsub(p1, p0)
            v1 = vsub(p2, p1)
            a0_rx, _, a0_rz = _dir_to_rx_rz(unit(v0))
            a1_rx, _, a1_rz = _dir_to_rx_rz(unit(v1))
            self.legs[tag] = {
                "parent": parent_bone,
                "side": side,
                "pole": pole,
                "names": (upper_n, lower_n, paw_n),
                "p0": p0, "p1": p1, "p2": p2,
                "v0u": unit(v0), "v1u": unit(v1),
                "l0": vlen(v0), "l1": vlen(v1),
                "a0_rx": a0_rx, "a0_rz": a0_rz,
                "a1_rx": a1_rx, "a1_rz": a1_rz,
                "rest_y": p2[1],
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
            P = vadd(P, mat_vec(R, vsub(piv, prev_piv)))
            tf = pose.get(b, {})
            pos = tf.get("position")
            if pos:
                P = vadd(P, mat_vec(R, pos))
            rdeg = tf.get("rotation")
            if rdeg and any(abs(x) > 1e-6 for x in rdeg):
                R = mat_mul(R, euler(rdeg))
            prev_piv = piv
        return P, R

    def set_face(self, pose, brow_rx=0.0, brow_rz=0.0, ear_l=(0.0, 0.0, 0.0), ear_r=None,
                 jaw=0.0, tongue=0.0, blink=0.0, gaze_x=0.0, gaze_y=0.0):
        """Apply fierce scowl brows, flush ear twitches, crushing jaw open, tongue pitch,
        position-driven blinking/squinting lids (`lid_l/r`) & glancing pupils (`pupil_l/r`)."""
        if ear_r is None:
            ear_r = (ear_l[0], -ear_l[1], -ear_l[2])
        pose["ear_l"] = {"rotation": [round(ear_l[0], 3), round(ear_l[1], 3), round(ear_l[2], 3)]}
        pose["ear_r"] = {"rotation": [round(ear_r[0], 3), round(ear_r[1], 3), round(ear_r[2], 3)]}
        pose["brow_l"] = {"rotation": [round(brow_rx, 3), 0.0, round(-brow_rz, 3)]}
        pose["brow_r"] = {"rotation": [round(brow_rx, 3), 0.0, round(brow_rz, 3)]}
        pose["jaw"] = {"rotation": [round(jaw, 3), 0.0, 0.0]}
        pose["tongue"] = {"rotation": [round(tongue, 3), 0.0, 0.0]}
        lid_y = round(-0.54 * _clamp(blink, 0.0, 1.0), 3)
        px = round(0.13 * _clamp(gaze_x, -1.0, 1.0), 3)
        py = round(0.065 * _clamp(gaze_y, -1.0, 1.0), 3)
        pose["lid_l"] = {"position": [0.0, lid_y, 0.0], "rotation": [0.0, 0.0, 0.0]}
        pose["lid_r"] = {"position": [0.0, lid_y, 0.0], "rotation": [0.0, 0.0, 0.0]}
        pose["pupil_l"] = {"position": [px, py, 0.0], "rotation": [0.0, 0.0, 0.0]}
        pose["pupil_r"] = {"position": [px, py, 0.0], "rotation": [0.0, 0.0, 0.0]}

    def solve_leg(self, pose, tag, target_world=None, toe_pitch=0.0, fk=None):
        """Exact analytical 3-bone IK (`upper` -> `lower` -> `paw`) with dead-level planted paws."""
        leg = self.legs[tag]
        u_n, l_n, f_n = leg["names"]
        if fk is not None:
            u_r, l_r, f_r = fk
            pose[u_n] = {"rotation": [round(x, 3) for x in u_r]}
            pose[l_n] = {"rotation": [round(x, 3) for x in l_r]}
            pose[f_n] = {"rotation": [round(x, 3) for x in f_r]}
            return

        pose.pop(u_n, None)
        pose.pop(l_n, None)
        P_sh, R_sh_par = self.bone_world(pose, u_n)
        R_inv = transpose(R_sh_par)
        rel_loc = mat_vec(R_inv, vsub(target_world, P_sh))
        pole_loc = mat_vec(R_inv, leg["pole"])

        max_r = (leg["l0"] + leg["l1"]) * 0.985
        min_r = abs(leg["l0"] - leg["l1"]) + 0.45
        d_cur = vlen(rel_loc)
        if d_cur > max_r and d_cur > 1e-5:
            s = max_r / d_cur
            rel_loc = [rel_loc[0] * s, rel_loc[1] * s, rel_loc[2] * s]
        elif d_cur < min_r and d_cur > 1e-5:
            s = min_r / d_cur
            rel_loc = [rel_loc[0] * s, rel_loc[1] * s, rel_loc[2] * s]

        knee_loc, end_loc, _ = two_bone([0.0, 0.0, 0.0], leg["l0"], leg["l1"], rel_loc, pole_loc, reach=0.985)
        d0 = unit(knee_loc)
        d1 = unit(vsub(end_loc, knee_loc))

        rx0, _, rz0 = _dir_to_rx_rz(d0)
        u_rx = rx0 - leg["a0_rx"]
        u_rz = rz0 - leg["a0_rz"]

        R_u = euler([u_rx, 0.0, u_rz])
        d1_in_u = mat_vec(transpose(R_u), d1)
        rx1, _, rz1 = _dir_to_rx_rz(d1_in_u)
        l_rx = rx1 - leg["a1_rx"]
        l_rz = rz1 - leg["a1_rz"]

        pose[u_n] = {"rotation": [round(u_rx, 3), 0.0, round(u_rz, 3)]}
        pose[l_n] = {"rotation": [round(l_rx, 3), 0.0, round(l_rz, 3)]}

        # Keep paw strictly level on ground (or pitched by `toe_pitch` during swing lift!)
        _, R_foot_par = self.bone_world(pose, f_n)
        down_world = mat_vec(R_foot_par, [0.0, -1.0, 0.0])
        cur_rx, _, cur_rz = _dir_to_rx_rz(down_world)
        f_rx = _clamp(toe_pitch - cur_rx, -85.0, 85.0)
        f_rz = _clamp(-cur_rz, -45.0, 45.0)
        pose[f_n] = {"rotation": [round(f_rx, 3), 0.0, round(f_rz, 3)]}

    def solve_leg_exact(self, pose, tag, target_world, pole=None, toe_pitch=0.0, paw_yaw=0.0, paw_roll=0.0):
        """Exact 3D analytical IK (`aim` + `rot`) placing the wrist/ankle at `target_world` with
        exact world-space paw orientation `[toe_pitch (+ = claws down), paw_yaw, paw_roll]`."""
        leg = self.legs[tag]
        u_n, l_n, f_n = leg["names"]
        pose.pop(u_n, None)
        pose.pop(l_n, None)
        pose.pop(f_n, None)

        P_sh, R_sh_par = self.bone_world(pose, u_n)
        R_inv = transpose(R_sh_par)
        rel_loc = mat_vec(R_inv, vsub(target_world, P_sh))
        pole_loc = mat_vec(R_inv, pole if pole is not None else leg["pole"])

        max_r = (leg["l0"] + leg["l1"]) * 0.985
        min_r = abs(leg["l0"] - leg["l1"]) + 0.30
        d_cur = vlen(rel_loc)
        if d_cur > max_r and d_cur > 1e-5:
            s = max_r / d_cur
            rel_loc = [rel_loc[0] * s, rel_loc[1] * s, rel_loc[2] * s]
        elif d_cur < min_r and d_cur > 1e-5:
            s = min_r / d_cur
            rel_loc = [rel_loc[0] * s, rel_loc[1] * s, rel_loc[2] * s]

        knee_loc, end_loc, _ = two_bone([0.0, 0.0, 0.0], leg["l0"], leg["l1"], rel_loc, pole_loc, reach=0.985)
        d0 = unit(knee_loc)
        d1 = unit(vsub(end_loc, knee_loc))

        R_u = _aim_safe(leg["v0u"], d0)
        d1_in_u = mat_vec(transpose(R_u), d1)
        R_l = _aim_safe(leg["v1u"], d1_in_u)

        pose[u_n] = {"rotation": rot(R_u)}
        pose[l_n] = {"rotation": rot(R_l)}

        _, R_foot_par = self.bone_world(pose, f_n)
        R_des = euler([toe_pitch, paw_yaw, paw_roll])
        pose[f_n] = {"rotation": rot(mat_mul(transpose(R_foot_par), R_des))}

    def solve_legs(self, pose, targs):
        for tag in ("fl", "fr", "hl", "hr"):
            t = targs[tag]
            self.solve_leg(pose, tag, t.get("pos"), toe_pitch=t.get("toe", 0.0), fk=t.get("fk"))


def _spring_track(targets, dt, omega=15.0, zeta=0.60, loop=True):
    """Damped spring-inertia tracker for lively organic tail wave & secondary settle."""
    n = len(targets)
    if n <= 1 or dt <= 1e-6:
        return list(targets)
    k = omega * omega
    c = 2.0 * zeta * omega
    sub = 4
    h = dt / sub
    x = targets[0]
    v = 0.0
    cycles = 3 if loop else 1
    out = [0.0] * n
    for cyc in range(cycles):
        for i in range(n):
            if cyc == cycles - 1:
                out[i] = x
            tgt0 = targets[i]
            tgt1 = targets[(i + 1) % n] if loop else targets[min(n - 1, i + 1)]
            for s in range(sub):
                f = s / sub
                tgt = tgt0 + (tgt1 - tgt0) * f
                a = k * (tgt - x) - c * v
                v += a * h
                x += v * h
    if loop:
        out[-1] = out[0]
    return out


def _bake_clip(rig, length, steps, frame_fn, loop=True, tail_lag=0.075, physics=1.0, name=""):
    """Sample `frame_fn(t) -> (pose, tail_spec)` and bake damped 3-bone tail wave physics."""
    dt = length / steps
    ts = [length * k / steps for k in range(steps + 1)]
    samples = [frame_fn(t) for t in ts]
    poses = [s[0] for s in samples]
    tails = [s[1] for s in samples]

    if physics > 0.0:
        t1x_t = [t[0] for t in tails]
        t2x_t = [t[1] for t in tails]
        t3x_t = [t[2] for t in tails]
        ty_t  = [t[3] for t in tails]
        t1x = _spring_track(t1x_t, dt, omega=16.0, zeta=0.62, loop=(loop is True))
        t2x = _spring_track(t2x_t, dt, omega=13.5, zeta=0.56, loop=(loop is True))
        t3x = _spring_track(t3x_t, dt, omega=11.0, zeta=0.50, loop=(loop is True))
        ty  = _spring_track(ty_t,  dt, omega=12.5, zeta=0.52, loop=(loop is True))

        lag_i = max(1, round(tail_lag / max(1e-5, dt)))
        def _at(arr, idx):
            if loop is True:
                return arr[idx % steps]
            return arr[_clamp(idx, 0, steps)]

        for k, p in enumerate(poses):
            p["tail_1"] = {"rotation": [round(t1x[k], 3), round(_at(ty, k) * 0.48, 3), 0.0]}
            p["tail_2"] = {"rotation": [round(_at(t2x, k - lag_i), 3), round(_at(ty, k - lag_i) * 0.72, 3), 0.0]}
            p["tail_3"] = {"rotation": [round(_at(t3x, k - 2 * lag_i), 3), round(_at(ty, k - 2 * lag_i) * 1.05, 3), 0.0]}
    else:
        for k, p in enumerate(poses):
            t1, t2, t3, ty0 = tails[k]
            p["tail_1"] = {"rotation": [round(t1, 3), round(ty0 * 0.48, 3), 0.0]}
            p["tail_2"] = {"rotation": [round(t2, 3), round(ty0 * 0.72, 3), 0.0]}
            p["tail_3"] = {"rotation": [round(t3, 3), round(ty0 * 1.05, 3), 0.0]}

    if loop is True:
        poses[-1] = poses[0]

    idx_map = {round(t, 6): poses[k] for k, t in enumerate(ts)}
    made = clip(length, lambda t: idx_map[round(t, 6)], steps, loop=loop)
    _unwrap(made)
    return made


def build_clips(raw_bones):
    """Build all 22 bespoke African Honey Badger clips + metadata for body_plan & block_moves."""
    rig = HoneyBadgerRig(raw_bones)
    fl_rest = list(rig.legs["fl"]["p2"])
    fr_rest = list(rig.legs["fr"]["p2"])
    hl_rest = list(rig.legs["hl"]["p2"])
    hr_rest = list(rig.legs["hr"]["p2"])

    def foot_pos(base, dx=0.0, dy=0.0, dz=0.0):
        return [base[0] + dx, base[1] + dy, base[2] + dz]

    def standing_base(bob=0.0, pitch=0.0, yaw=0.0, roll=0.0, shift_z=0.0,
                      chest=(0.0, 0.0, 0.0), hips=(0.0, 0.0, 0.0),
                      neck=(0.0, 0.0, 0.0), head=(0.0, 0.0, 0.0)):
        return {
            "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body":  {"position": [0.0, round(bob, 3), round(shift_z, 3)],
                      "rotation": [round(pitch, 3), round(yaw, 3), round(roll, 3)]},
            "waist": {"rotation": [0.0, 0.0, 0.0]},
            "chest": {"rotation": [round(c, 3) for c in chest]},
            "hips":  {"rotation": [round(c, 3) for c in hips]},
            "neck":  {"rotation": [round(c, 3) for c in neck]},
            "head":  {"rotation": [round(c, 3) for c in head]},
        }

    # =========================================================================
    # 1. IDLE (3.2s loop): Restless scent-sniffing, low breathing, nimble tail sway
    # =========================================================================
    def make_idle():
        L = 3.20
        def frame(t):
            w = 2.0 * math.pi * t / L
            breath = math.sin(w)
            sniff = pulse(t, 0.55, 0.55) * math.sin(2.0 * math.pi * (t - 0.55) / 0.22)
            look = 7.5 * math.sin(w * 0.5 - 0.4) * (0.65 + 0.35 * math.cos(w))
            p = standing_base(
                bob=0.14 * breath,
                pitch=-0.8 * breath,
                chest=(0.9 * breath, look * 0.16, 0.0),
                hips=(-0.5 * breath, -look * 0.10, 0.0),
                neck=(2.5 * breath + 2.2 * sniff, look * 0.42, 0.0),
                head=(-1.6 * breath - 2.6 * sniff, look * 0.48, 1.2 * math.sin(w)),
            )
            # Living eye saccades (lead head look slightly!) + natural crisp blink
            eye_blink = max(pulse(t, 1.15, 0.22), pulse(t, 2.65, 0.20))
            eye_gx = _clamp(-math.sin(w - 0.10) * 0.85, -1.0, 1.0)
            eye_gy = 0.20 * math.sin(w * 2.0) - 0.35 * abs(sniff)
            rig.set_face(
                p,
                brow_rx=1.2 * abs(math.sin(w * 0.5)),
                brow_rz=1.5 * abs(math.sin(w * 0.5)),
                ear_l=(2.0 * pulse(t, 1.85, 0.25), -3.5 * pulse(t, 1.85, 0.25), 0.0),
                ear_r=(1.8 * pulse(t, 2.35, 0.22), 3.0 * pulse(t, 2.35, 0.22), 0.0),
                blink=eye_blink,
                gaze_x=eye_gx,
                gaze_y=eye_gy,
            )
            rig.solve_legs(p, {
                "fl": {"pos": fl_rest}, "fr": {"pos": fr_rest},
                "hl": {"pos": hl_rest}, "hr": {"pos": hr_rest},
            })
            tail = (4.0 + 3.5 * math.sin(w), 2.5 + 3.0 * math.sin(w), 1.5 + 3.0 * math.sin(w), 8.5 * math.sin(w))
            return p, tail
        return _bake_clip(rig, L, 64, frame, loop=True, name="idle")

    # =========================================================================
    # 2. MOOD_ALERT (1.8s loop): Head raised scanning, fierce brows, tail flagged UP!
    # =========================================================================
    def make_mood_alert():
        L = 1.80
        def frame(t):
            w = 2.0 * math.pi * t / L
            scan = 14.0 * math.sin(w)
            p = standing_base(
                bob=0.18 + 0.10 * math.sin(2.0 * w),
                pitch=-3.2,
                chest=(-2.0, scan * 0.18, 0.0),
                hips=(1.8, -scan * 0.10, 0.0),
                neck=(-9.5, scan * 0.46, 0.0),
                head=(5.5, scan * 0.52, -scan * 0.10),
            )
            rig.set_face(
                p, brow_rx=4.5, brow_rz=4.5, ear_l=(-4.0, -5.0, 0.0),
                jaw=4.0 + 3.0 * math.sin(2.0 * w),
                blink=max(0.12, pulse(t, 1.42, 0.16)),
                gaze_x=-math.sin(w + 0.35),
                gaze_y=0.35,
            )
            rig.solve_legs(p, {
                "fl": {"pos": fl_rest}, "fr": {"pos": fr_rest},
                "hl": {"pos": hl_rest}, "hr": {"pos": hr_rest},
            })
            tail = (38.0 + 4.0 * math.sin(2.0 * w), 18.0 + 3.0 * math.sin(2.0 * w), 10.0, 6.0 * math.sin(w))
            return p, tail
        return _bake_clip(rig, L, 36, frame, loop=True, name="mood_alert")

    # =========================================================================
    # 3. SNIFF_GROUND (2.0s loop): Restless ratel scent-foraging low to the dirt!
    # =========================================================================
    def make_sniff_ground():
        L = 2.00
        def frame(t):
            w = 2.0 * math.pi * t / L
            sweep = 15.0 * math.sin(w)
            dab = 2.2 * math.sin(4.0 * w)
            p = standing_base(
                bob=-0.16 + 0.06 * math.sin(2.0 * w),
                pitch=3.6,
                chest=(2.4, sweep * 0.20, 0.0),
                hips=(-2.2, -sweep * 0.12, 0.0),
                neck=(10.2 + dab * 0.40, sweep * 0.46, 0.0),
                head=(4.4 + dab * 0.45, sweep * 0.42, sweep * 0.10),
            )
            rig.set_face(
                p, brow_rx=1.5, brow_rz=1.5, jaw=2.0 * max(0.0, math.sin(4.0 * w)),
                blink=pulse(t, 1.35, 0.20),
                gaze_x=-0.75 * math.sin(w + 0.25),
                gaze_y=-0.80,
            )
            rig.solve_legs(p, {
                "fl": {"pos": foot_pos(fl_rest, dx=0.16, dz=0.08)},
                "fr": {"pos": foot_pos(fr_rest, dx=-0.16, dz=0.08)},
                "hl": {"pos": hl_rest},
                "hr": {"pos": hr_rest},
            })
            tail = (16.0 + 5.0 * math.sin(2.0 * w), 9.0, 5.0, 12.0 * math.sin(w))
            return p, tail
        return _bake_clip(rig, L, 40, frame, loop=True, name="sniff_ground")

    # =========================================================================
    # 4. WALK (0.56s loop, 16 px/s = 1.0 b/s): Rolling low-slung mustelid prowl!
    # =========================================================================
    def make_walk():
        L = 0.56
        speed_px = 16.0
        duty = 0.64
        lift_f, lift_h = 1.15, 1.05
        after = 0.22                    # the fore foot after its side's hind one: a pick, nobody measured a ratel
        phases = walk_feet(after)

        def frame(t):
            ph = (t / L) % 1.0
            w = 2.0 * math.pi * ph
            bob = -0.22 + 0.14 * math.cos(2.0 * w)
            fore, hind = walk_sway(ph, after, yaw=(2.8, 2.2), roll=(2.4, 2.2), down=duty)
            yaw, roll = 0.5 * (fore[0] + hind[0]), 0.5 * (fore[1] + hind[1])
            pitch = 1.0 + 0.9 * math.sin(2.0 * w)
            p = standing_base(
                bob=bob, pitch=pitch, yaw=yaw, roll=roll,
                chest=(0.8 * math.sin(2.0 * w), fore[0] - yaw, fore[1] - roll),
                hips=(-0.8 * math.sin(2.0 * w), hind[0] - yaw, hind[1] - roll),
                neck=(3.2 - 1.0 * math.sin(2.0 * w), -fore[0] * 0.50, -fore[1] * 0.45),
                head=(-1.8 + 0.6 * math.sin(2.0 * w), -fore[0] * 0.40, -fore[1] * 0.40),
            )
            rig.set_face(p, brow_rx=1.5, brow_rz=2.0, gaze_x=0.15 * math.sin(w), gaze_y=-0.10)
            targs = {}
            for tag, base, lf in (("fl", fl_rest, lift_f), ("fr", fr_rest, lift_f),
                                  ("hl", hl_rest, lift_h), ("hr", hr_rest, lift_h)):
                dz, dy, toe = _step_arc((ph + phases[tag]) % 1.0, duty, speed_px, L, lf)
                targs[tag] = {"pos": foot_pos(base, dy=dy, dz=dz), "toe": toe}
            rig.solve_legs(p, targs)
            tail = (14.0 + 4.0 * math.sin(2.0 * w), 8.0 + 3.0 * math.sin(2.0 * w), 4.0, 10.0 * math.sin(w))
            return p, tail
        return _bake_clip(rig, L, 20, frame, loop=True, name="walk"), speed_px

    # =========================================================================
    # 5. TROT (0.48s loop, 24 px/s = 1.50 b/s): Iconic flagged-tail ratel jog-trot!
    # =========================================================================
    def make_trot():
        L = 0.48
        speed_px = 24.0
        duty = 0.56
        lift_f, lift_h = 1.05, 1.00
        phases = {"fl": 0.00, "hr": 0.04, "fr": 0.50, "hl": 0.54}

        def frame(t):
            ph = (t / L) % 1.0
            w = 2.0 * math.pi * ph
            bob = -0.28 + 0.18 * math.cos(2.0 * w)
            roll = 2.0 * math.sin(w)
            yaw = 2.8 * math.cos(w)
            pitch = 0.8 + 1.2 * math.sin(2.0 * w)
            p = standing_base(
                bob=bob, pitch=pitch, yaw=yaw * 0.22, roll=roll,
                chest=(1.1 * math.sin(2.0 * w), yaw * 0.38, roll * 0.35),
                hips=(-1.1 * math.sin(2.0 * w), -yaw * 0.40, -roll * 0.28),
                neck=(2.0 - 1.4 * math.sin(2.0 * w), -yaw * 0.34, -roll * 0.38),
                head=(-2.2 + 1.0 * math.sin(2.0 * w), -yaw * 0.28, -roll * 0.38),
            )
            rig.set_face(p, brow_rx=2.8, brow_rz=3.0, blink=0.12, gaze_y=0.05)
            targs = {}
            for tag, base, lf in (("fl", fl_rest, lift_f), ("fr", fr_rest, lift_f),
                                  ("hl", hl_rest, lift_h), ("hr", hr_rest, lift_h)):
                dz, dy, toe = _step_arc((ph + phases[tag]) % 1.0, duty, speed_px, L, lf)
                targs[tag] = {"pos": foot_pos(base, dy=dy, dz=dz), "toe": toe}
            rig.solve_legs(p, targs)
            # Signature briskly flagged tail during jog-trot!
            tail = (34.0 + 6.5 * math.sin(2.0 * w), 16.0 + 4.5 * math.sin(2.0 * w), 8.0 + 3.5 * math.sin(2.0 * w), 9.0 * math.sin(w))
            return p, tail
        return _bake_clip(rig, L, 24, frame, loop=True, name="trot"), speed_px

    # =========================================================================
    # 6. RUN (0.44s loop, 32 px/s = 2.00 b/s): Fearless low-slung bounding charge!
    # =========================================================================
    def make_run():
        L = 0.44
        speed_px = 32.0
        duty = 0.48
        lift_f, lift_h = 1.20, 1.15
        phases = {"fl": 0.00, "fr": 0.14, "hl": 0.50, "hr": 0.64}

        def frame(t):
            ph = (t / L) % 1.0
            w = 2.0 * math.pi * ph
            flex = math.sin(w)
            bob = -0.34 + 0.18 * math.cos(w)
            pitch = -3.0 * flex
            p = standing_base(
                bob=bob, pitch=pitch, roll=1.6 * math.sin(w),
                chest=(2.4 * flex, 1.8 * math.cos(w), 1.4 * math.sin(w)),
                hips=(-2.8 * flex, -1.8 * math.cos(w), -1.2 * math.sin(w)),
                neck=(-2.6 + 2.0 * flex, -1.5 * math.cos(w), 0.0),
                head=(1.8 - 1.4 * flex, -1.3 * math.cos(w), 0.0),
            )
            rig.set_face(p, brow_rx=5.5, brow_rz=5.5, ear_l=(-6.0, -8.0, 0.0),
                         jaw=12.0 + 5.0 * max(0.0, flex), blink=0.22, gaze_y=0.15)
            targs = {}
            for tag, base, lf in (("fl", fl_rest, lift_f), ("fr", fr_rest, lift_f),
                                  ("hl", hl_rest, lift_h), ("hr", hr_rest, lift_h)):
                dz, dy, toe = _step_arc((ph + phases[tag]) % 1.0, duty, speed_px, L, lf)
                targs[tag] = {"pos": foot_pos(base, dy=dy, dz=dz), "toe": toe}
            rig.solve_legs(p, targs)
            tail = (24.0 + 8.0 * flex, 12.0 + 6.0 * flex, 6.0 + 4.0 * flex, 6.0 * math.cos(w))
            return p, tail
        return _bake_clip(rig, L, 22, frame, loop=True, name="run"), speed_px

    # =========================================================================
    # 7. SNARL_THREAT (1.4s loop): Iconic cobra/lion defensive rattle-snarl + high tail curl!
    # =========================================================================
    def make_snarl_threat():
        L = 1.40
        def frame(t):
            w = 2.0 * math.pi * t / L
            rattle = 2.4 * math.sin(6.0 * w)
            sway = 5.5 * math.sin(w)
            p = standing_base(
                bob=-0.62 + 0.14 * math.sin(2.0 * w),
                pitch=-4.5,
                shift_z=0.35,
                chest=(-4.0, sway * 0.30, sway * 0.25),
                hips=(4.5, -sway * 0.22, -sway * 0.18),
                neck=(-7.5 + rattle * 0.35, sway * 0.45, 0.0),
                head=(6.5 + rattle * 0.45, sway * 0.40, -sway * 0.18),
            )
            jaw_open = 34.0 + 5.5 * math.sin(3.0 * w)
            rig.set_face(
                p, brow_rx=6.5, brow_rz=6.5,
                ear_l=(-8.0, -10.0, 0.0),
                jaw=jaw_open,
                tongue=-7.0 + 3.0 * math.sin(4.0 * w),
                blink=0.24,
                gaze_x=-0.25 * math.sin(w),
                gaze_y=0.20,
            )
            rig.solve_legs(p, {
                "fl": {"pos": foot_pos(fl_rest, dx=0.45, dz=-0.35)},
                "fr": {"pos": foot_pos(fr_rest, dx=-0.45, dz=-0.35)},
                "hl": {"pos": foot_pos(hl_rest, dx=0.20, dz=0.25)},
                "hr": {"pos": foot_pos(hr_rest, dx=-0.20, dz=0.25)},
            })
            # Tail curled high over the back like real Kruger defensive photo!
            tail = (52.0 + 5.0 * math.sin(2.0 * w), 24.0 + 4.0 * math.sin(2.0 * w), 14.0, 9.0 * math.sin(w))
            return p, tail
        return _bake_clip(rig, L, 28, frame, loop=True, name="snarl_threat")

    # =========================================================================
    # 8. BITE_LUNGE (0.75s, one-shot, hit tick 7): Explosive cobra/predator crushing snap!
    # =========================================================================
    def make_bite_lunge():
        L = 0.75
        def frame(t):
            u = t / L
            coil = pulse(u, 0.00, 0.32)
            strike = pulse(u, 0.24, 0.44)
            snap = pulse(u, 0.32, 0.18)
            p = standing_base(
                bob=-0.65 * coil + 0.35 * strike,
                pitch=-8.0 * coil + 5.5 * strike,
                shift_z=1.35 * coil - 2.10 * strike,
                chest=(-4.0 * coil + 5.0 * strike, 0.0, 0.0),
                hips=(5.0 * coil - 4.0 * strike, 0.0, 0.0),
                neck=(-10.0 * coil + 12.0 * strike, 0.0, 0.0),
                head=(-4.0 * coil + 7.0 * strike, 0.0, 0.0),
            )
            jaw_open = 38.0 * pulse(u, 0.14, 0.30) - 2.0 * snap
            rig.set_face(
                p, brow_rx=6.5 * (coil + strike), brow_rz=6.5 * (coil + strike),
                ear_l=(-9.0 * strike, -10.0 * strike, 0.0),
                jaw=max(0.0, jaw_open),
                tongue=-6.0 * pulse(u, 0.16, 0.26),
                blink=0.28 * coil + 0.72 * snap,
                gaze_y=0.18 * (coil + strike),
            )
            rig.solve_legs(p, {
                "fl": {"pos": foot_pos(fl_rest, dx=0.25 * strike, dy=0.55 * strike, dz=-0.95 * strike), "toe": 10.0 * strike},
                "fr": {"pos": foot_pos(fr_rest, dx=-0.25 * strike, dy=0.55 * strike, dz=-0.95 * strike), "toe": 10.0 * strike},
                "hl": {"pos": foot_pos(hl_rest, dz=0.30 * coil)},
                "hr": {"pos": foot_pos(hr_rest, dz=0.30 * coil)},
            })
            tail = (44.0 * (coil + strike), 20.0 * (coil + strike), 10.0 * strike, 0.0)
            return p, tail
        made = _bake_clip(rig, L, 15, frame, loop=False, name="bite_lunge")
        made["timeline"] = {"0.35": "hit"}
        return made

    # =========================================================================
    # 9. DIG_BURROW (0.72s loop) & DIG_BURROW_RHYTHM (1.60s loop):
    #    True 4-phase bow-legged pickaxe-plunge, inward scoop & dirt-flick excavation!
    # =========================================================================
    def _lerp(a, b, f):
        return a + (b - a) * f

    def _dig_arm_ik(pose, tag, ph, side, amp=1.0):
        """4-phase Honey Badger excavation orbit:
        reach (claws angled down) -> steep pickaxe plunge -> inward pigeon-toed rake -> dirt-flick kickback."""
        base = rig.legs[tag]["p2"]
        kp = (
            # (ph, dx_from_rest, y_wrist, dz_from_rest, claw_down_deg, paw_yaw_deg)
            (0.00,  side * 0.48, 2.95, -2.05 * amp, 32.0, side *  6.0),
            (0.18,  side * 0.36, 2.65, -2.70 * amp, 42.0, side * 12.0),
            (0.32,  side * 0.14, 2.52, -2.00 * amp, 46.0, side * 15.0),
            (0.52, -side * 0.06, 2.75, -0.25 * amp, 54.0, side * 18.0),
            (0.70,  side * 0.16, 3.05,  1.25 * amp, 60.0, side * 12.0),
            (0.82,  side * 0.56, 3.45,  1.45 * amp, 50.0, side *  4.0),
            (0.92,  side * 0.62, 3.45, -0.35 * amp, 34.0, side *  4.0),
            (1.00,  side * 0.48, 2.95, -2.05 * amp, 32.0, side *  6.0),
        )
        k = 0
        while k < len(kp) - 2 and ph > kp[k + 1][0]:
            k += 1
        f = ease((ph - kp[k][0]) / max(1e-6, kp[k + 1][0] - kp[k][0]))
        dx = _lerp(kp[k][1], kp[k + 1][1], f)
        wy = _lerp(kp[k][2], kp[k + 1][2], f)
        dz = _lerp(kp[k][3], kp[k + 1][3], f)
        claw_down = _lerp(kp[k][4], kp[k + 1][4], f)
        paw_yaw = _lerp(kp[k][5], kp[k + 1][5], f)
        rig.solve_leg_exact(
            pose, tag, [base[0] + dx, wy, base[2] + dz],
            pole=[side * 0.50, 0.18, 1.0],
            toe_pitch=claw_down, paw_yaw=paw_yaw, paw_roll=side * 6.0,
        )

    def _eval_dig_rapid(ph):
        w = 2.0 * math.pi * ph
        sway = math.sin(w - 0.55)
        p = standing_base(
            bob=-0.24 + 0.10 * math.cos(2.0 * w),
            pitch=5.8 + 1.1 * math.cos(2.0 * w),
            roll=3.4 * sway,
            chest=(2.8 + 0.8 * math.cos(2.0 * w), 5.6 * sway, 4.6 * sway),
            hips=(-3.8, -2.8 * sway, -2.2 * sway),
            neck=(8.2 + 1.2 * math.cos(2.0 * w), -4.0 * sway, -2.4 * sway),
            head=(4.8 - 0.8 * math.cos(2.0 * w), -3.0 * sway, -1.6 * sway),
        )
        p["waist"] = {"rotation": [0.8, round(2.6 * sway, 3), round(1.5 * sway, 3)]}
        rig.set_face(
            p, brow_rx=4.5, brow_rz=4.5, ear_l=(-7.0, -8.0, 0.0), jaw=3.5,
            blink=0.52 + 0.10 * max(0.0, math.cos(2.0 * w)),  # protective squint against flying dirt!
            gaze_x=0.30 * sway,
            gaze_y=-0.85,
        )
        _dig_arm_ik(p, "fl", ph, 1, 1.0)
        _dig_arm_ik(p, "fr", (ph + 0.5) % 1.0, -1, 1.0)
        rig.solve_leg_exact(p, "hl", foot_pos(hl_rest, dx=0.45, dz=0.55))
        rig.solve_leg_exact(p, "hr", foot_pos(hr_rest, dx=-0.45, dz=0.55))
        tail = (18.0 + 4.0 * math.cos(2.0 * w), 9.0, 5.0, 12.0 * sway)
        return p, tail

    def make_dig_burrow():
        L = 0.72
        return _bake_clip(rig, L, 24, lambda t: _eval_dig_rapid((t / L) % 1.0), loop=True, name="dig_burrow")

    def _blend_poses(p_a, p_b, f):
        out = {}
        for bn in set(p_a) | set(p_b):
            a = p_a.get(bn, {})
            b = p_b.get(bn, {})
            ch = {}
            if "position" in a or "position" in b:
                pa = a.get("position", [0.0, 0.0, 0.0])
                pb = b.get("position", [0.0, 0.0, 0.0])
                ch["position"] = [round(_lerp(pa[i], pb[i], f), 3) for i in range(3)]
            if "rotation" in a or "rotation" in b:
                ra = a.get("rotation", [0.0, 0.0, 0.0])
                rb = b.get("rotation", [0.0, 0.0, 0.0])
                ch["rotation"] = [round(_lerp(ra[i], rb[i], f), 3) for i in range(3)]
            out[bn] = ch
        return out

    def make_dig_burrow_rhythm():
        """Style B (1.60s loop): 2 rapid alternating claw tears -> synchronized double-paw bulldoze shove -> nose-dip hole check."""
        L = 1.60

        def _ready_pose():
            p = standing_base(
                bob=-0.24, pitch=5.5,
                chest=(2.6, 0.0, 0.0), hips=(-3.5, 0.0, 0.0),
                neck=(7.8, 0.0, 0.0), head=(4.2, 0.0, 0.0),
            )
            rig.set_face(p, brow_rx=3.5, brow_rz=3.5, ear_l=(-5.0, -6.0, 0.0), jaw=2.0,
                         blink=0.18, gaze_y=-0.70)
            rig.solve_leg_exact(p, "fl", foot_pos(fl_rest, dx=0.45, dz=-0.30))
            rig.solve_leg_exact(p, "fr", foot_pos(fr_rest, dx=-0.45, dz=-0.30))
            rig.solve_leg_exact(p, "hl", foot_pos(hl_rest, dx=0.45, dz=0.55))
            rig.solve_leg_exact(p, "hr", foot_pos(hr_rest, dx=-0.45, dz=0.55))
            return p, (18.0, 9.0, 5.0, 0.0)

        p_ready, t_ready = _ready_pose()

        def frame(t):
            u = (t / L) % 1.0
            if u < 0.52:
                f = u / 0.52
                p_rap, t_rap = _eval_dig_rapid((f * 2.0) % 1.0)
                env = _win(u, 0.00, 0.07) * (1.0 - _win(u, 0.45, 0.52))
                tail = tuple(_lerp(t_ready[i], t_rap[i], env) for i in range(4))
                return _blend_poses(p_ready, p_rap, env), tail
            if u < 0.76:
                f = (u - 0.52) / 0.24
                shove = math.sin(math.pi * f)
                p = standing_base(
                    bob=-0.26 - 0.14 * shove,
                    pitch=6.0 + 1.8 * shove,
                    chest=(3.0 + 1.5 * shove, 0.0, 0.0),
                    hips=(-4.2 - 1.2 * shove, 0.0, 0.0),
                    neck=(7.0 + 1.2 * shove, 0.0, 0.0),
                    head=(3.6 + 0.8 * shove, 0.0, 0.0),
                )
                p["waist"] = {"rotation": [round(1.4 * shove, 3), 0.0, 0.0]}
                rig.set_face(p, brow_rx=5.5, brow_rz=5.5, ear_l=(-9.0, -10.0, 0.0), jaw=5.5 * shove,
                             blink=0.45 + 0.45 * shove, gaze_y=-0.85)
                sync_ph = 0.04 + 0.80 * f
                _dig_arm_ik(p, "fl", sync_ph, 1, 1.06)
                _dig_arm_ik(p, "fr", sync_ph, -1, 1.06)
                rig.solve_leg_exact(p, "hl", foot_pos(hl_rest, dx=0.55, dz=0.65))
                rig.solve_leg_exact(p, "hr", foot_pos(hr_rest, dx=-0.55, dz=0.65))
                t_sh = (20.0 + 14.0 * shove, 11.0 + 8.0 * shove, 6.0 + 5.0 * shove, 0.0)
                env = _win(u, 0.52, 0.58) * (1.0 - _win(u, 0.70, 0.76))
                tail = tuple(_lerp(t_ready[i], t_sh[i], env) for i in range(4))
                return _blend_poses(p_ready, p, env), tail
            # 0.76..1.00: Wide stance + quick nose-dip hole-check & double-sniff!
            f = (u - 0.76) / 0.24
            dip = math.sin(math.pi * f)
            sniff = math.sin(4.0 * math.pi * f) * dip
            p = standing_base(
                bob=-0.24 - 0.14 * dip,
                pitch=5.5 + 1.8 * dip,
                chest=(2.6 + 1.4 * dip, 2.5 * sniff, 0.0),
                hips=(-3.5 - 1.0 * dip, 0.0, 0.0),
                neck=(7.8 + 4.0 * dip + 1.8 * sniff, 4.5 * sniff, 0.0),
                head=(4.2 + 1.8 * dip - 1.4 * sniff, 3.5 * sniff, 0.0),
            )
            rig.set_face(p, brow_rx=2.2, brow_rz=2.2, ear_l=(-3.0, -4.0, 0.0), jaw=2.0 * max(0.0, sniff),
                         blink=pulse(f, 0.58, 0.26), gaze_x=-0.55 * sniff, gaze_y=-0.85)
            rig.solve_leg_exact(p, "fl", foot_pos(fl_rest, dx=0.45 + 0.15 * dip, dz=-0.30))
            rig.solve_leg_exact(p, "fr", foot_pos(fr_rest, dx=-0.45 - 0.15 * dip, dz=-0.30))
            rig.solve_leg_exact(p, "hl", foot_pos(hl_rest, dx=0.45, dz=0.55))
            rig.solve_leg_exact(p, "hr", foot_pos(hr_rest, dx=-0.45, dz=0.55))
            return p, (18.0 + 4.0 * dip, 9.0, 5.0, 10.0 * sniff)

        return _bake_clip(rig, L, 48, frame, loop=True, name="dig_burrow_rhythm")

    # =========================================================================
    # 10. HIVE_RAID_SWIPE (0.95s, one-shot, hit tick 9): Full-body coiled horizontal claw side-swipe!
    # =========================================================================
    def make_hive_raid_swipe():
        L = 0.95
        def frame(t):
            u = t / L
            # 4 crisp biomechanical phases:
            # 1) Windup (0.00-0.26s): coil torso RIGHT, abduct right arm WIDE OUT to right (-X, +rz!), paw turned sideways
            # 2) Strike (0.26-0.52s, HIT @ 0.45s): violently whip torso LEFT & slash right arm horizontally ACROSS front (+X, -rz!)
            # 3) Follow-through (0.52-0.68s): carry slash across left shoulder, tail counter-whips
            # 4) Recover (0.68-0.95s): drop paw smoothly back to fr_rest & untwist cleanly to neutral
            wind  = pulse(u, 0.00, 0.34)
            swipe = pulse(u, 0.24, 0.44)
            lift  = pulse(u, 0.02, 0.84)
            sweep_t = ease(_clamp((u - 0.20) / 0.30, 0.0, 1.0))
            recov_t = ease(_clamp((u - 0.60) / 0.34, 0.0, 1.0))
            arm_env = ease(_clamp(u / 0.16, 0.0, 1.0)) * (1.0 - recov_t)
            swing = (-1.0 + 2.0 * sweep_t) * arm_env  # -1 = coiled wide right -> +1 = slashed across left

            # In GeckoLib: turnY(+ry) rotates nose (-Z) toward -X (RIGHT); turnY(-ry) rotates nose (-Z) toward +X (LEFT)!
            # So windup = +torso_yaw (coil RIGHT, pulling right shoulder back!), strike = -torso_yaw (whip violently LEFT!).
            # And turnZ(-rz) rolls top (+Y) toward +X (LEFT) when rz > 0, toward -X (RIGHT) when rz < 0.
            torso_yaw = 18.0 * wind - 26.0 * swipe
            body_roll = 4.5 * wind - 11.0 * swipe
            p = standing_base(
                bob=-0.22 * wind + 0.26 * swipe,
                pitch=2.5 * wind - 8.0 * swipe,
                yaw=torso_yaw * 0.22,
                roll=body_roll * 0.40,
                shift_z=0.95 * wind - 1.75 * swipe,
                chest=(1.5 * wind - 5.0 * swipe, torso_yaw * 0.80, body_roll * 0.65),
                hips=(-1.5 * wind + 3.5 * swipe, -torso_yaw * 0.30, -body_roll * 0.32),
                neck=(-1.5 * wind + 3.5 * swipe, -torso_yaw * 0.58, -body_roll * 0.45),
                head=(-2.0 * wind + 3.5 * swipe, -torso_yaw * 0.42, -body_roll * 0.40),
            )
            p["waist"] = {"rotation": [round(1.0 * wind - 2.2 * swipe, 3), round(torso_yaw * 0.36, 3), round(body_roll * 0.25, 3)]}

            jaw_open = 36.0 * pulse(u, 0.14, 0.56)
            rig.set_face(
                p,
                brow_rx=6.5 * (wind + swipe),
                brow_rz=6.5 * (wind + swipe),
                ear_l=(-8.0 * swipe, -10.0 * swipe, 0.0),
                jaw=jaw_open,
                tongue=-6.5 * swipe,
                blink=0.25 * wind + 0.45 * swipe,
                gaze_x=-0.55 * wind + 0.35 * swipe,
                gaze_y=0.15 * swipe,
            )

            # Right foreleg (`fr`, on -X side) — TRUE HORIZONTAL SIDE-SWIPE:
            # Because torso (body+waist+chest) already whips -36 deg LEFT at strike, sweeping fr_u_ry from
            # +76 (WIDE OUT RIGHT!) -> +14 (world yaw ~ -22 deg LEFT!) drives the 4cm claws in a huge,
            # 100% visible horizontal arc RIGHT ACROSS THE FRONT OF THE SNARLING SNOUT (never clipping into chest!).
            sweep_t = ease(_clamp((u - 0.18) / 0.32, 0.0, 1.0))
            recov_t = ease(_clamp((u - 0.62) / 0.32, 0.0, 1.0))
            arm_env = ease(_clamp(u / 0.16, 0.0, 1.0)) * (1.0 - recov_t)
            swing = (-1.0 + 2.0 * sweep_t) * arm_env

            fr_u_rx = (-52.0 - 10.0 * sweep_t) * arm_env           # shoulder/jaw height (y ~ 4.6-5.2 px) — clears below neck/cheek!
            fr_u_ry = ( 86.0 - 52.0 * sweep_t) * arm_env           # +86 (WIDE OUT RIGHT!) -> +34 (with -36 torso twist = dead-ahead slash!)
            fr_u_rz = (  8.0 - 10.0 * sweep_t) * arm_env           # natural slight high-to-low slash angle
            fr_l_rx = ( 18.0 - 12.0 * sweep_t) * arm_env           # cocked elbow -> snaps long & extended through hit!
            fr_l_ry = (  0.0)                                      # extended outward cleanly past cheek/snout!
            fr_l_rz = (-34.0 * arm_env)                            # begins rolling forearm sideways
            fr_p_rx = ( 52.0 + 10.0 * sweep_t) * arm_env           # EXTENDS paw & 4cm claws straight out along the arm!
            fr_p_ry = ( -8.0 * swipe * arm_env)
            fr_p_rz = (-48.0 * arm_env)                            # rolls paw ON ITS SIDE (~-82 deg total) so claws rake horizontally!

            fr_fk = (
                [fr_u_rx, fr_u_ry, fr_u_rz],
                [fr_l_rx, fr_l_ry, fr_l_rz],
                [fr_p_rx, fr_p_ry, fr_p_rz],
            )
            # Left foreleg (`fl`) & both hind legs stay firmly planted (3-point anchored tripod bracing the swipe!)
            rig.solve_legs(p, {
                "fl": {"pos": foot_pos(fl_rest, dx=0.55 * (wind + swipe), dz=-0.35 * swipe)},
                "fr": {"fk": fr_fk} if arm_env > 0.02 else {"pos": fr_rest},
                "hl": {"pos": foot_pos(hl_rest, dx=0.35 * (wind + swipe), dz=0.25 * wind)},
                "hr": {"pos": foot_pos(hr_rest, dx=-0.35 * (wind + swipe), dz=0.35 * wind)},
            })
            # Tail whips high & counter-balances the violent torso twist!
            tail = (34.0 * lift + 12.0 * swipe, 18.0 * lift + 6.0 * swipe, 10.0 * lift, 32.0 * swing)
            return p, tail
        made = _bake_clip(rig, L, 19, frame, loop=False, name="hive_raid_swipe")
        made["timeline"] = {"0.45": "hit"}
        return made

    # =========================================================================
    # 11. EAT_HONEY (1.4s loop): Head dipped chewing comb, happy tongue licks & wag!
    # =========================================================================
    def make_eat_honey():
        L = 1.40
        def frame(t):
            w = 2.0 * math.pi * t / L
            chomp = max(0.0, math.sin(3.0 * w))
            p = standing_base(
                bob=-0.16 + 0.06 * chomp,
                pitch=3.5,
                chest=(2.4, 2.2 * math.sin(w), 0.0),
                hips=(-2.2, -1.6 * math.sin(w), 0.0),
                neck=(9.0 + 1.8 * chomp, 3.6 * math.sin(w), 0.0),
                head=(3.5 + 2.2 * chomp, 2.8 * math.sin(w), 2.0 * math.sin(w)),
            )
            rig.set_face(p, brow_rx=1.0, brow_rz=1.0, jaw=14.0 * chomp, tongue=-7.0 * chomp,
                         blink=max(0.28 * chomp, pulse(t, 0.88, 0.22)), gaze_y=-0.75)
            rig.solve_legs(p, {
                "fl": {"pos": foot_pos(fl_rest, dx=0.18)},
                "fr": {"pos": foot_pos(fr_rest, dx=-0.18)},
                "hl": {"pos": hl_rest},
                "hr": {"pos": hr_rest},
            })
            tail = (16.0, 9.0, 5.0, 16.0 * math.sin(2.0 * w))
            return p, tail
        return _bake_clip(rig, L, 28, frame, loop=True, name="eat_honey")

    # =========================================================================
    # 12. DRINK (1.8s loop): Stretched neck lapping water cleanly
    # =========================================================================
    def make_drink():
        L = 1.80
        def frame(t):
            w = 2.0 * math.pi * t / L
            lap = max(0.0, math.sin(4.0 * w))
            p = standing_base(
                bob=-0.20,
                pitch=4.2,
                chest=(2.4, 0.0, 0.0),
                hips=(-2.4, 0.0, 0.0),
                neck=(9.8 + 1.4 * lap, 0.0, 0.0),
                head=(3.6 + 1.6 * lap, 0.0, 0.0),
            )
            rig.set_face(p, jaw=9.0 * lap, tongue=-9.0 * lap,
                         blink=max(0.15, pulse(t, 1.10, 0.22)), gaze_y=-0.80)
            rig.solve_legs(p, {
                "fl": {"pos": foot_pos(fl_rest, dx=0.30, dz=-0.12)},
                "fr": {"pos": foot_pos(fr_rest, dx=-0.30, dz=-0.12)},
                "hl": {"pos": hl_rest},
                "hr": {"pos": hr_rest},
            })
            tail = (10.0 + 3.0 * math.sin(w), 6.0, 3.0, 6.0 * math.sin(w))
            return p, tail
        return _bake_clip(rig, L, 36, frame, loop=True, name="drink")

    # =========================================================================
    # 13. SHAKE_OFF (0.90s, one-shot): Vigorous bee-sting & savanna-dust shudder!
    # =========================================================================
    def make_shake_off():
        L = 0.90
        def frame(t):
            u = t / L
            env = pulse(u, 0.05, 0.85)
            w_h = 2.0 * math.pi * 6.5 * u
            w_b = 2.0 * math.pi * 6.5 * (u - 0.05)
            w_r = 2.0 * math.pi * 6.5 * (u - 0.11)
            p = standing_base(
                bob=-0.22 * env,
                roll=11.0 * env * math.sin(w_b),
                chest=(0.0, 4.0 * env * math.cos(w_b), 12.0 * env * math.sin(w_b)),
                hips=(0.0, -4.0 * env * math.cos(w_r), 14.0 * env * math.sin(w_r)),
                neck=(3.0 * env, 5.0 * env * math.cos(w_h), 18.0 * env * math.sin(w_h)),
                head=(2.0 * env, 6.0 * env * math.cos(w_h), 24.0 * env * math.sin(w_h)),
            )
            rig.set_face(p, brow_rx=3.0 * env, brow_rz=3.0 * env, ear_l=(0.0, 0.0, 14.0 * env * math.sin(w_h)),
                         blink=0.95 * env)
            rig.solve_legs(p, {
                "fl": {"pos": foot_pos(fl_rest, dx=0.22 * env)},
                "fr": {"pos": foot_pos(fr_rest, dx=-0.22 * env)},
                "hl": {"pos": foot_pos(hl_rest, dx=0.20 * env)},
                "hr": {"pos": foot_pos(hr_rest, dx=-0.20 * env)},
            })
            tail = (16.0 * env, 10.0 * env, 6.0 * env, 24.0 * env * math.sin(w_r))
            return p, tail
        return _bake_clip(rig, L, 22, frame, loop=False, name="shake_off")

    # =========================================================================
    # 14. REST_DOWN / REST / REST_UP (Grounded C-Curl Burrow Nap — 0.00 px paw float!)
    # =========================================================================
    def _win(u, a, b):
        return ease(_clamp((u - a) / max(1e-6, b - a), 0.0, 1.0))

    def _eval_rest(f_drop, f_curl, f_head, f_step_f, f_step_h,
                   pitch_extra=0.0, step_lift_f=0.0, step_lift_h=0.0, breath=0.0, ear_tw=0.0, eye_close=None):
        # Belly settles all the way flush onto dirt (bob = -3.65 -> belly minY ~ +0.16 px, ZERO floating!)
        bob = -3.65 * f_drop + 0.08 * breath * f_drop
        pitch = -0.3 * f_drop + pitch_extra
        roll = -1.6 * f_curl
        p = standing_base(
            bob=bob,
            pitch=pitch,
            roll=roll,
            chest=(0.3 * f_drop + 1.0 * breath * f_drop, 16.0 * f_curl, -0.5 * f_curl),
            hips=(-0.5 * f_drop, -12.0 * f_curl, 0.5 * f_curl),
            neck=(5.2 * f_head + 0.5 * breath * f_head, 16.0 * f_curl, 1.4 * f_curl),
            head=(-1.8 * f_head - 0.7 * breath * f_head, 15.0 * f_curl, 3.8 * f_curl),
        )
        p["waist"] = {"rotation": [0.0, round(14.0 * f_curl, 3), round(-0.5 * f_curl, 3)]}
        lid_amt = f_head if eye_close is None else eye_close
        rig.set_face(
            p,
            brow_rx=-2.5 * f_head,
            brow_rz=-2.5 * f_head,
            ear_l=(-3.5 * f_head, 0.0, 5.0 * f_head + 7.5 * ear_tw),
            ear_r=(-3.5 * f_head, 0.0, -5.0 * f_head),
            blink=lid_amt,
            gaze_y=-0.35 * f_head,
        )

        # Solve all 4 legs via exact 3D IK so all 4 paws stay DEAD-FLAT on Y = 0.00 through crouch & C-curl!
        sh_fl, _ = rig.bone_world(p, "leg_fl_upper")
        sh_fr, _ = rig.bone_world(p, "leg_fr_upper")
        hp_hl, _ = rig.bone_world(p, "leg_hl_upper")
        hp_hr, _ = rig.bone_world(p, "leg_hr_upper")

        # Front elbows fold BACK & slightly outward beside barrel; paws slide smoothly forward along Y=0 framing chin!
        fl_end = [sh_fl[0] + 0.25, fl_rest[1], sh_fl[2] - 3.45]
        fr_end = [sh_fr[0] - 1.65, fr_rest[1], sh_fr[2] - 2.65]
        # Hind hocks fold BACK & outward into rounded haunches; hind paws tuck cleanly beside flanks on Y=0!
        hl_end = [hp_hl[0] + 1.15, hl_rest[1], hp_hl[2] - 2.55]
        hr_end = [hp_hr[0] - 1.15, hr_rest[1], hp_hr[2] - 2.65]

        fl_pos = [_lerp(fl_rest[0], fl_end[0], f_step_f), _lerp(fl_rest[1], fl_end[1], f_step_f) + step_lift_f,       _lerp(fl_rest[2], fl_end[2], f_step_f)]
        fr_pos = [_lerp(fr_rest[0], fr_end[0], f_step_f), _lerp(fr_rest[1], fr_end[1], f_step_f) + step_lift_f * 0.7, _lerp(fr_rest[2], fr_end[2], f_step_f)]
        hl_pos = [_lerp(hl_rest[0], hl_end[0], f_step_h), _lerp(hl_rest[1], hl_end[1], f_step_h) + step_lift_h,       _lerp(hl_rest[2], hl_end[2], f_step_h)]
        hr_pos = [_lerp(hr_rest[0], hr_end[0], f_step_h), _lerp(hr_rest[1], hr_end[1], f_step_h) + step_lift_h * 0.7, _lerp(hr_rest[2], hr_end[2], f_step_h)]

        rig.solve_leg_exact(p, "fl", fl_pos, pole=[ 0.80 * f_drop + 0.28 * (1.0 - f_drop), 0.92 * f_drop, 1.0], paw_yaw= 28.0 * f_curl)
        rig.solve_leg_exact(p, "fr", fr_pos, pole=[-0.80 * f_drop - 0.28 * (1.0 - f_drop), 0.85 * f_drop, 1.0], paw_yaw= 24.0 * f_curl)
        rig.solve_leg_exact(p, "hl", hl_pos, pole=[ 0.85 * f_drop + 0.22 * (1.0 - f_drop), 0.88 * f_drop, 1.0], paw_yaw=-18.0 * f_curl)
        rig.solve_leg_exact(p, "hr", hr_pos, pole=[-0.85 * f_drop - 0.22 * (1.0 - f_drop), 0.88 * f_drop, 1.0], paw_yaw= 18.0 * f_curl)

        # Grounded bushy tail drops smoothly onto dirt (Y ~ +0.08..0.30) and curls snugly around right haunch!
        tail = (18.0 * f_drop, 10.0 * f_drop, 6.5 * f_drop, -46.0 * f_curl)
        return p, tail

    def _rest_pose(k, breath=0.0):
        e = ease(_clamp(k, 0.0, 1.0))
        return _eval_rest(e, e, e, e, e, breath=breath)

    def make_rest_down():
        # Grounded 2.40s burrow lie-down: crouch with paws planted -> settle belly to Y=0 -> C-curl & tail wrap -> nestle chin!
        L = 2.40
        def frame(t):
            u = t / L
            f_step_f = _win(u, 0.04, 0.56)
            f_step_h = _win(u, 0.08, 0.64)
            f_drop   = _win(u, 0.06, 0.76)
            f_curl   = _win(u, 0.28, 0.88)
            f_head   = _win(u, 0.48, 1.00)
            pitch_extra = 2.4 * pulse(u, 0.05, 0.42)
            step_lift_f = 0.26 * pulse(u, 0.06, 0.36)
            step_lift_h = 0.18 * pulse(u, 0.14, 0.36)
            # Peaceful wake-up: eyes open early + one crisp wake-up blink!
            wake_blink = max(1.0 - _win(u, 0.00, 0.28), pulse(u, 0.42, 0.14))
            return _eval_rest(f_drop, f_curl, f_head, f_step_f, f_step_h,
                              pitch_extra=pitch_extra, step_lift_f=step_lift_f, step_lift_h=step_lift_h,
                              eye_close=wake_blink)
        return _bake_clip(rig, L, 48, frame, loop="hold", physics=0.0, name="rest_down")

    def make_rest():
        # Slow, peaceful 4.60s curled burrow nap with deep rib-cage breathing & sleepy ear flick!
        L = 4.60
        def frame(t):
            u = t / L
            breath = math.sin(2.0 * math.pi * u)
            ear_tw = pulse(u, 0.52, 0.14)
            return _eval_rest(1.0, 1.0, 1.0, 1.0, 1.0, breath=breath, ear_tw=ear_tw)
        return _bake_clip(rig, L, 46, frame, loop=True, physics=0.0, name="rest")

    def make_rest_up():
        # Grounded 1.80s wake-up: head perks up -> spine uncurls -> chest pushes off planted paws -> gather into idle!
        L = 1.80
        def frame(t):
            u = t / L
            f_head   = 1.0 - _win(u, 0.00, 0.36)
            f_curl   = 1.0 - _win(u, 0.10, 0.62)
            f_drop   = 1.0 - _win(u, 0.18, 0.86)
            f_step_f = 1.0 - _win(u, 0.24, 0.92)
            f_step_h = 1.0 - _win(u, 0.20, 0.96)
            pitch_extra = -2.8 * pulse(u, 0.18, 0.52)
            step_lift_f = 0.26 * pulse(u, 0.28, 0.44)
            step_lift_h = 0.18 * pulse(u, 0.30, 0.44)
            # Peaceful wake-up: eyes open early + one crisp wake-up blink!
            wake_blink = max(1.0 - _win(u, 0.00, 0.28), pulse(u, 0.42, 0.14))
            return _eval_rest(f_drop, f_curl, f_head, f_step_f, f_step_h,
                              pitch_extra=pitch_extra, step_lift_f=step_lift_f, step_lift_h=step_lift_h,
                              eye_close=wake_blink)
        return _bake_clip(rig, L, 36, frame, loop=False, physics=0.0, name="rest_up")

    # =========================================================================
    # 15. DEATH & DEATH_DOWN
    # =========================================================================
    def _dead_pose(k):
        e = ease(_clamp(k, 0.0, 1.0))
        mid = math.sin(math.pi * e)
        p = {
            "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body":  {"position": [round(1.6 * e, 3), round(-2.60 * e + 1.15 * mid, 3), 0.0],
                      "rotation": [0.0, 0.0, round(86.0 * e, 3)]},
            "waist": {"rotation": [round(3.0 * e, 3), 0.0, 0.0]},
            "chest": {"rotation": [round(2.5 * e, 3), round(5.0 * e, 3), 0.0]},
            "hips":  {"rotation": [round(-2.5 * e, 3), round(-4.0 * e, 3), 0.0]},
            "neck":  {"rotation": [round(10.0 * e, 3), round(8.0 * e, 3), 0.0]},
            "head":  {"rotation": [round(6.0 * e, 3), round(7.0 * e, 3), 0.0]},
        }
        rig.set_face(p, jaw=14.0 * e, tongue=-6.0 * e, blink=e)
        fl_fk = ([-28.0 * e - 26.0 * mid, 0.0, 14.0 * e + 18.0 * mid], [34.0 * e + 30.0 * mid, 0.0, 0.0], [18.0 * e, 0.0, 0.0])
        fr_fk = ([12.0 * e, 0.0, -8.0 * e], [18.0 * e, 0.0, 0.0], [12.0 * e, 0.0, 0.0])
        hl_fk = ([24.0 * e + 24.0 * mid, 0.0, 12.0 * e + 16.0 * mid], [-32.0 * e - 28.0 * mid, 0.0, 0.0], [14.0 * e, 0.0, 0.0])
        hr_fk = ([-10.0 * e, 0.0, -8.0 * e], [-16.0 * e, 0.0, 0.0], [10.0 * e, 0.0, 0.0])
        rig.solve_legs(p, {"fl": {"fk": fl_fk}, "fr": {"fk": fr_fk}, "hl": {"fk": hl_fk}, "hr": {"fk": hr_fk}})
        return p, (6.0 * e, 4.0 * e, 2.0 * e, 10.0 * e)

    def make_death():
        L = 1.10
        return _bake_clip(rig, L, 22, lambda t: _dead_pose(t / L), loop="hold", physics=0.4, name="death")

    def make_death_down():
        L = 0.85
        def frame(t):
            u = ease(t / L)
            mid = math.sin(math.pi * u)
            p_rest, t_rest = _rest_pose(1.0)
            p_dead, t_dead = _dead_pose(1.0)
            out = {}
            for b in set(p_rest) | set(p_dead):
                r0 = p_rest.get(b, {}).get("rotation", [0.0, 0.0, 0.0])
                r1 = p_dead.get(b, {}).get("rotation", [0.0, 0.0, 0.0])
                p0 = p_rest.get(b, {}).get("position")
                p1 = p_dead.get(b, {}).get("position")
                ch = {"rotation": [round(r0[i] + (r1[i] - r0[i]) * u, 3) for i in range(3)]}
                if p0 or p1:
                    p0 = p0 or [0.0, 0.0, 0.0]
                    p1 = p1 or [0.0, 0.0, 0.0]
                    pos = [p0[i] + (p1[i] - p0[i]) * u for i in range(3)]
                    if b == "body":
                        pos[1] += 3.15 * mid
                    ch["position"] = [round(x, 3) for x in pos]
                out[b] = ch
            tail = tuple(t_rest[i] + (t_dead[i] - t_rest[i]) * u for i in range(4))
            return out, tail
        return _bake_clip(rig, L, 17, frame, loop="hold", physics=0.4, name="death_down")

    # =========================================================================
    # 16. 1-BLOCK MOVES (step_up_1000, step_down_1000, + fast variants!)
    # =========================================================================
    def make_step_up(scale=1.0, fast=False):
        B = 16.0 / scale
        L = 0.75 if fast else 1.05
        steps = round(L * 20)
        ahead_px = 16.0
        face_z = -ahead_px
        travel = 27.5
        path_rows = []

        def frame(t):
            u = t / L
            u_z = ease(_clamp((u - 0.16) / 0.72, 0.0, 1.0))
            dz = -travel * u_z

            u_y = ease(_clamp((u - 0.08) / 0.62, 0.0, 1.0))
            arc = (6.6 if fast else 5.8) * math.sin(math.pi * _clamp((u - 0.08) / 0.68, 0.0, 1.0))
            dy_tot = u_y * B + arc

            air = math.sin(math.pi * _clamp((u - 0.06) / 0.72, 0.0, 1.0))
            air_f = math.sin(math.pi * _clamp((u - 0.04) / 0.66, 0.0, 1.0))
            air_h = math.sin(math.pi * _clamp((u - 0.16) / 0.66, 0.0, 1.0))
            pitch = -18.0 * math.sin(math.pi * _clamp((u - 0.08) / 0.40, 0.0, 1.0)) + 8.0 * math.sin(math.pi * _clamp((u - 0.50) / 0.36, 0.0, 1.0))

            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body":  {"position": [0.0, 0.0, 0.0], "rotation": [round(pitch, 3), 0.0, 0.0]},
                "waist": {"rotation": [0.0, 0.0, 0.0]},
                "chest": {"rotation": [round(-pitch * 0.18, 3), 0.0, 0.0]},
                "hips":  {"rotation": [round(pitch * 0.18, 3), 0.0, 0.0]},
                "neck":  {"rotation": [round(-pitch * 0.42 - 8.0 * air, 3), 0.0, 0.0]},
                "head":  {"rotation": [round(-pitch * 0.34 - 6.0 * air, 3), 0.0, 0.0]},
            }
            rig.set_face(p, brow_rx=3.5 * air, brow_rz=3.5 * air, gaze_y=0.65 * air)
            fl_fk = ([-62.0 * air_f, 0.0, 0.0], [74.0 * air_f, 0.0, 0.0], [20.0 * air_f, 0.0, 0.0])
            hl_fk = ([52.0 * air_h, 0.0, 0.0], [-66.0 * air_h, 0.0, 0.0], [-16.0 * air_h, 0.0, 0.0])
            rig.solve_legs(p, {"fl": {"fk": fl_fk}, "fr": {"fk": fl_fk}, "hl": {"fk": hl_fk}, "hr": {"fk": hl_fk}})
            path_rows.append((t, dy_tot, dz))
            tf = (42.0 if fast else 34.0) * math.sin(math.pi * u)
            return p, (tf, tf * 0.52, tf * 0.35, 5.0 * math.sin(2.0 * math.pi * u))

        tag = f"step_up{'_fast' if fast else ''}_{round(scale * 1000):04d}"
        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.05, physics=0.85, name=tag)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    def make_step_down(scale=1.0, fast=False):
        B = 16.0 / scale
        L = 0.75 if fast else 1.05
        steps = round(L * 20)
        ahead_px = 14.5
        face_z = -ahead_px
        travel = 31.0
        path_rows = []

        def frame(t):
            u = t / L
            u_z = ease(_clamp(u / 0.76, 0.0, 1.0))
            dz = -travel * u_z

            u_y = ease(_clamp((u - 0.34) / 0.54, 0.0, 1.0))
            hop = (4.8 if fast else 4.2) * math.sin(math.pi * _clamp((u - 0.06) / 0.68, 0.0, 1.0))
            dy_tot = -u_y * B + hop

            air = math.sin(math.pi * _clamp((u - 0.08) / 0.72, 0.0, 1.0))
            air_f = math.sin(math.pi * _clamp((u - 0.06) / 0.68, 0.0, 1.0))
            air_h = math.sin(math.pi * _clamp((u - 0.14) / 0.68, 0.0, 1.0))
            pitch = 16.0 * math.sin(math.pi * _clamp((u - 0.24) / 0.52, 0.0, 1.0))

            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body":  {"position": [0.0, 0.0, 0.0], "rotation": [round(pitch, 3), 0.0, 0.0]},
                "waist": {"rotation": [0.0, 0.0, 0.0]},
                "chest": {"rotation": [round(-pitch * 0.16, 3), 0.0, 0.0]},
                "hips":  {"rotation": [round(pitch * 0.16, 3), 0.0, 0.0]},
                "neck":  {"rotation": [round(-pitch * 0.45, 3), 0.0, 0.0]},
                "head":  {"rotation": [round(-pitch * 0.30, 3), 0.0, 0.0]},
            }
            rig.set_face(p, brow_rx=3.0 * air, brow_rz=3.0 * air, gaze_y=-0.75 * air)
            fl_fk = ([-40.0 * air_f, 0.0, 0.0], [52.0 * air_f, 0.0, 0.0], [16.0 * air_f, 0.0, 0.0])
            hl_fk = ([48.0 * air_h, 0.0, 0.0], [-62.0 * air_h, 0.0, 0.0], [-14.0 * air_h, 0.0, 0.0])
            rig.solve_legs(p, {"fl": {"fk": fl_fk}, "fr": {"fk": fl_fk}, "hl": {"fk": hl_fk}, "hr": {"fk": hl_fk}})
            path_rows.append((t, dy_tot, dz))
            tf = 64.0 * math.sin(math.pi * _clamp((u - 0.06) / 0.88, 0.0, 1.0))
            return p, (tf, tf * 0.58, tf * 0.40, 5.0 * math.sin(2.0 * math.pi * u))

        tag = f"step_down{'_fast' if fast else ''}_{round(scale * 1000):04d}"
        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.05, physics=0.85, name=tag)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {-B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    # Assemble all 22 Honey Badger clips!
    walk_c, walk_v = make_walk()
    trot_c, trot_v = make_trot()
    run_c, run_v = make_run()
    su, su_a = make_step_up(1.0, fast=False)
    sd, sd_a = make_step_down(1.0, fast=False)
    suf, suf_a = make_step_up(1.0, fast=True)
    sdf, sdf_a = make_step_down(1.0, fast=True)

    all_clips = {
        "idle":                make_idle(),
        "mood_alert":          make_mood_alert(),
        "sniff_ground":        make_sniff_ground(),
        "walk":                walk_c,
        "trot":                trot_c,
        "run":                 run_c,
        "snarl_threat":        make_snarl_threat(),
        "bite_lunge":          make_bite_lunge(),
        "dig_burrow":          make_dig_burrow(),
        "dig_burrow_rhythm":   make_dig_burrow_rhythm(),
        "hive_raid_swipe":     make_hive_raid_swipe(),
        "eat_honey":           make_eat_honey(),
        "drink":               make_drink(),
        "shake_off":           make_shake_off(),
        "rest_down":           make_rest_down(),
        "rest":                make_rest(),
        "rest_up":             make_rest_up(),
        "death":               make_death(),
        "death_down":          make_death_down(),
        "step_up_1000":        su,
        "step_down_1000":      sd,
        "step_up_fast_1000":   suf,
        "step_down_fast_1000": sdf,
    }
    meta = {
        "walk_speed": walk_v,
        "trot_speed": trot_v,
        "run_speed":  run_v,
        "step_up_ahead":        su_a,
        "step_down_ahead":      sd_a,
        "step_up_fast_ahead":   suf_a,
        "step_down_fast_ahead": sdf_a,
    }
    return all_clips, meta


def carcass_clip(all_clips):
    """Freeze final frame of `death` as static carcass pose."""
    death = all_clips["death"]
    bones = {}
    for b, chans in death["bones"].items():
        out = {}
        for ch, keys in chans.items():
            last_k = max(keys, key=float)
            out[ch] = {"0": keys[last_k]}
        bones[b] = out
    return {"carcass": {"loop": True, "animation_length": 0.1, "bones": bones}}
