"""African Savanna Elephant (Loxodonta africana) Bespoke Animation & BlockMoves Engine (tools/african_elephant_anims.py).

Built directly on the exact 40-bone sculpted rig from tools/african_elephant_models.py
(100% shared-rig compatible across Adult Bull, Cow/Matriarch, Baby Calf, and Rare Old Tusker):
  - Exact analytical 2-bone elephant pillar-leg IK keeping every planted cushion foot flush at y = 0.000
    (zero foot hover, zero foot slide!).
  - Zero-clipping neck & rethought 3-phase Elbow-Fold feeding kinematics.
  - 20 verified heavyweight savanna clips + carcass + 1-block moves (0 clips flagged, 0 switches flagged):
      * Core & Alert:    idle, ear_fan, mood_alert
      * 2 Gaits:         walk (1.50 b/s heavy 4-beat amble), charge (4.25 b/s ear-flared pounding charge)
      * Reference Poses: feed_ground (3-phase elbow-fold grass grab), browse_high (high acacia reach),
                         drink (scoop & pour to open mouth), trumpet (regal zero-kink S-curl, peak tick 14),
                         dust_bath (scoop & over-shoulder toss, burst tick 34)
      * Rest Posture:    rest_down (sternal kneel-down), rest (drowsy breathing + blinks), rest_up
      * Defense / Trees: threat_flare (mock-charge ear-slap + stomp tick 14), tusk_gore (hit tick 12),
                         tree_shove (forehead acacia heave, impact tick 16)
      * Death:           death, death_down + auto-baked african_elephant_carcass
      * Block Moves:     step_up_1000, step_down_1000 (block_moves/african_elephant.json)
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import (  # noqa: E402
    clip, cross, euler, from_axes, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub,
)
from motion_kit import (  # noqa: E402
    ease, foot_at, stride, two_bone,
)


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def _sm(x):
    x = _clamp(x, 0.0, 1.0)
    return x * x * (3.0 - 2.0 * x)


def _pulse(t, t0, dur):
    if dur <= 1e-6 or t <= t0 or t >= t0 + dur:
        return 0.0
    s = math.sin(math.pi * (t - t0) / dur)
    return s * s


def _step_arc(ph, duty, speed_px, L, lift_px):
    sw, lf = stride(ph, duty)
    stance_span = speed_px * L * duty
    dz = -0.5 * sw * stance_span
    dy = lf * lift_px
    # Natural elephant heel-to-toe foot roll during swing:
    # gentle toe-down drag (+9 deg) at heel lift-off, smoothly leveling to slight heel-first (-3 deg) before landing!
    if ph > duty and lf > 1e-4:
        su = (ph - duty) / max(1e-6, 1.0 - duty)
        toe = 10.5 * math.sin(math.pi * su) * math.cos(0.72 * math.pi * su)
    else:
        toe = 0.0
    return dz, dy, toe


def _unwrap(made):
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
    dx, dy, dz = d
    rx = math.degrees(math.atan2(dz, -dy))
    rz = math.degrees(math.atan2(-dx, math.hypot(dy, dz)))
    return [rx, 0.0, rz]


class ElephantRig:
    """Measured pivots & analytical 2-bone FK/IK solver for the 40-bone African Elephant rig."""

    def __init__(self, raw_bones):
        self.by_name = {b["name"]: b for b in raw_bones}
        self.piv = {b["name"]: list(b["pivot"]) for b in raw_bones}
        self.parent = {b["name"]: b.get("parent") for b in raw_bones}

        self.legs = {}
        for tag, parent_bone, side, u_n, l_n, f_n in (
            ("fl", "chest",  1, "leg_fl_1", "leg_fl_2", "leg_fl_foot"),
            ("fr", "chest", -1, "leg_fr_1", "leg_fr_2", "leg_fr_foot"),
            ("bl", "hips",   1, "leg_bl_1", "leg_bl_2", "leg_bl_foot"),
            ("br", "hips",  -1, "leg_br_1", "leg_br_2", "leg_br_foot"),
        ):
            p0 = self.piv[u_n]
            p1 = self.piv[l_n]
            p2 = self.piv[f_n]
            v0 = vsub(p1, p0)
            v1 = vsub(p2, p1)
            self.legs[tag] = {
                "parent": parent_bone, "side": side,
                "names": (u_n, l_n, f_n),
                "p0": p0, "p1": p1, "p2": p2,
                "l0": vlen(v0), "l1": vlen(v1),
                "a0_rest": math.degrees(math.atan2(v0[2], -v0[1])),
                "a1_rest": math.degrees(math.atan2(v1[2], -v1[1])),
                "rest_y": p2[1],
            }

    def body_world(self, pose):
        mats = {}

        def _solve(name):
            if name in mats:
                return mats[name]
            ch = pose.get(name, {})
            R = euler(ch.get("rotation", [0.0, 0.0, 0.0]))
            tr = ch.get("position", [0.0, 0.0, 0.0])
            pv = self.piv[name]
            Rp = mat_vec(R, pv)
            M = R
            T = [pv[i] + tr[i] - Rp[i] for i in range(3)]
            par = self.parent.get(name)
            if par is not None:
                PM, PT = _solve(par)
                M = mat_mul(PM, R)
                pmT = mat_vec(PM, T)
                T = [PT[i] + pmT[i] for i in range(3)]
            mats[name] = (M, T)
            return mats[name]

        for nm in ("root", "body", "chest", "hips"):
            _solve(nm)
        return mats

    def solve_leg(self, pose, tag, foot_target, toe_deg=0.0, mats=None):
        """Analytical 2-bone elephant pillar-leg IK (pole forward -Z for both front carpal & hind low knee)."""
        if mats is None:
            mats = self.body_world(pose)
        lg = self.legs[tag]
        u_n, l_n, f_n = lg["names"]
        PM, PT = mats[lg["parent"]]
        PM_inv = transpose(PM)

        hip_w = vadd(mat_vec(PM, lg["p0"]), PT)
        tgt_local = mat_vec(PM_inv, vsub(foot_target, hip_w))

        l0, l1 = lg["l0"], lg["l1"]
        dist = vlen(tgt_local)
        max_r = (l0 + l1) * 0.9985
        min_r = abs(l0 - l1) + 1.5
        if dist > max_r:
            tgt_local = [c * (max_r / dist) for c in tgt_local]
        elif dist < min_r and dist > 1e-4:
            tgt_local = [c * (min_r / dist) for c in tgt_local]

        knee_local, end_local, _ = two_bone([0.0, 0.0, 0.0], l0, l1, tgt_local, [0.0, 0.0, -1.0], reach=0.9985)
        u_dir = unit(knee_local)
        l_dir = unit(vsub(end_local, knee_local))

        u_ang = _dir_to_rx_rz(u_dir)
        u_rx = u_ang[0] - lg["a0_rest"]
        u_rz = u_ang[2]

        Ru_inv = transpose(euler([u_rx, 0.0, u_rz]))
        l_in_u = mat_vec(Ru_inv, l_dir)
        l_ang = _dir_to_rx_rz(l_in_u)
        l_rx = l_ang[0] - lg["a1_rest"]
        l_rz = l_ang[2]

        parent_pitch = math.degrees(math.atan2(PM[1][2], PM[1][1]))
        f_rx = -(parent_pitch + u_rx + l_rx) + toe_deg
        f_rz = -(u_rz + l_rz) * 0.7

        pose[u_n] = {"rotation": [round(u_rx, 3), 0.0, round(u_rz, 3)]}
        pose[l_n] = {"rotation": [round(l_rx, 3), 0.0, round(l_rz, 3)]}
        pose[f_n] = {"rotation": [round(f_rx, 3), 0.0, round(f_rz, 3)]}


def _set_trunk(p, rx_list, rz_list=None, ry_list=None):
    for i in range(7):
        rx = rx_list[i]
        ry = ry_list[i] if ry_list else 0.0
        rz = rz_list[i] if rz_list else 0.0
        p[f"trunk_{i+1}"] = {"rotation": [round(rx, 3), round(ry, 3), round(rz, 3)]}


def _set_ears(p, l_ry, r_ry=None, l_out=0.0, r_out=None, l_rx=0.0, r_rx=None, l_rz=0.0, r_rz=None):
    if r_ry is None:
        r_ry = -l_ry
    if r_out is None:
        r_out = -l_out
    if r_rx is None:
        r_rx = l_rx
    if r_rz is None:
        r_rz = -l_rz
    p["ear_l"] = {"rotation": [round(l_rx, 3), round(l_ry, 3), round(l_rz, 3)]}
    p["ear_l_outer"] = {"rotation": [0.0, round(l_out, 3), 0.0]}
    p["ear_r"] = {"rotation": [round(r_rx, 3), round(r_ry, 3), round(r_rz, 3)]}
    p["ear_r_outer"] = {"rotation": [0.0, round(r_out, 3), 0.0]}


def _set_blink(p, amount, scale=1.0):
    dy = round(-3.1 * scale * _clamp(amount, 0.0, 1.0), 3)
    p["lid_l"] = {"position": [0.0, dy, 0.0]}
    p["lid_r"] = {"position": [0.0, dy, 0.0]}


def _set_tail(p, rx1, rz1, rx2=0.0, rz2=0.0, rx3=0.0, rz3=0.0):
    p["tail_1"] = {"rotation": [round(rx1, 3), 0.0, round(rz1, 3)]}
    p["tail_2"] = {"rotation": [round(rx2, 3), 0.0, round(rz2, 3)]}
    p["tail_3"] = {"rotation": [round(rx3, 3), 0.0, round(rz3, 3)]}


def build_clips(raw_bones, scale=1.0, lid_scale=None):
    """Build all 20 verified African Elephant clips + metadata for body_plan & block_moves.

    `scale=1.0` exports the shared Adult Bull / Cow / Old Tusker suite (`african_elephant.animation.json`).
    `scale=0.42` exports the exact calf-proportioned Baby Calf suite (`african_elephant_calf.animation.json`)
    so the 2.02-block calf never sinks underground during rest/death/walk/charge and blinks cleanly inside its eye sockets.
    """
    S = float(scale)
    LS = float(lid_scale if lid_scale is not None else S)
    is_calf = S < 0.70
    rig = ElephantRig(raw_bones)
    fl0 = rig.legs["fl"]["p2"]
    fr0 = rig.legs["fr"]["p2"]
    bl0 = rig.legs["bl"]["p2"]
    br0 = rig.legs["br"]["p2"]

    def _stand_legs(p):
        mats = rig.body_world(p)
        rig.solve_leg(p, "fl", fl0, 0.0, mats)
        rig.solve_leg(p, "fr", fr0, 0.0, mats)
        rig.solve_leg(p, "bl", bl0, 0.0, mats)
        rig.solve_leg(p, "br", br0, 0.0, mats)

    # =========================================================================
    # 1. IDLE (4.80 s loop) — Heavy breathing, lazy savanna ear fan, swaying trunk, blinks
    # =========================================================================
    def _idle_pose(t):
        L = 4.80
        w = 2.0 * math.pi * t / L
        p = {}
        breath = math.sin(w)
        # Keep body.y <= 0.0 so all 4 pillar legs stay strictly inside reach (0.00 px hover!)
        p["body"]  = {"position": [0.0, round((-0.45 + 0.25 * breath) * S, 3), 0.0], "rotation": [round(0.35 * breath, 3), 0.0, round(0.30 * math.sin(w * 0.5), 3)]}
        p["chest"] = {"rotation": [round(0.75 * breath, 3), 0.0, 0.0]}
        p["hips"]  = {"rotation": [round(-0.40 * breath, 3), 0.0, 0.0]}
        p["neck"]  = {"rotation": [round(-0.5 * breath, 3), round(1.5 * math.sin(w), 3), 0.0]}
        p["head"]  = {"rotation": [round(1.5 * math.sin(w + 0.4), 3), round(3.8 * math.sin(w), 3), round(1.1 * math.sin(w + 1.0), 3)]}
        p["jaw"]   = {"rotation": [round(0.8 * (0.5 + 0.5 * breath), 3), 0.0, 0.0]}
        p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}

        # (how far it holds each ear out; their weight, lag and slaps come from tools/ear_kit.py) two lazy flaps, then one ear alone at a fly
        ef_l = 34.0 * _pulse(t, 0.55, 0.85) + 27.0 * _pulse(t, 1.30, 0.85) + 4.0 * (0.5 + 0.5 * math.sin(w))
        ef_r = 32.0 * _pulse(t, 0.61, 0.85) + 25.0 * _pulse(t, 1.38, 0.85) + 24.0 * _pulse(t, 3.30, 0.55) + 4.0 * (0.5 + 0.5 * math.sin(w + 0.3))
        _set_ears(p, ef_l, -ef_r)

        trx = [1.8 * math.sin(w - i * 0.45) for i in range(7)]
        trz = [(1.4 + i * 0.45) * math.sin(w - i * 0.50) for i in range(7)]
        _set_trunk(p, trx, trz)
        _set_blink(p, _pulse(t, 3.10, 0.36), LS)

        tsw = 11.0 * _pulse(t, 1.90, 0.85) * math.sin((t - 1.90) * 7.5)
        _set_tail(p, 2.5 + 1.2 * breath, 3.5 * math.sin(w) + tsw, 1.0, 5.0 * math.sin(w - 0.6) + tsw * 1.25, 0.0, 7.0 * math.sin(w - 1.2) + tsw * 1.45)
        _stand_legs(p)
        return p

    def make_idle():
        made = clip(4.80, _idle_pose, 48, loop=True)
        _unwrap(made)
        return made

    idle0 = _idle_pose(0.0)

    def _blend_from_idle(p, k):
        if k >= 0.9999:
            return p
        out = {}
        keys = set(idle0.keys()) | set(p.keys())
        for bn in keys:
            a = idle0.get(bn, {})
            b = p.get(bn, {})
            ch = {}
            for cname in ("rotation", "position"):
                if cname in a or cname in b:
                    va = a.get(cname, [0.0, 0.0, 0.0])
                    vb = b.get(cname, [0.0, 0.0, 0.0])
                    ch[cname] = [round(va[i] + (vb[i] - va[i]) * k, 3) for i in range(3)]
            if ch:
                out[bn] = ch
        return out

    # =========================================================================
    # 2. EAR FAN (1.80 s one-shot, seamless idle(0) start & end)
    # =========================================================================
    def make_ear_fan():
        L = 1.80
        def pose_at(t):
            w1 = _pulse(t, 0.15, 0.72)
            w2 = _pulse(t, 0.85, 0.78)
            k = _sm(min(t / 0.25, (L - t) / 0.25))
            p = {}
            p["body"]  = {"position": [0.0, round(-0.5 * S, 3), 0.0], "rotation": [0.0, 0.0, round(0.8 * (w1 - w2), 3)]}
            p["chest"] = {"rotation": [round(0.8 * (w1 + w2), 3), 0.0, 0.0]}
            p["hips"]  = {"rotation": [0.0, 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(-1.5 * (w1 + w2), 3), round(2.5 * (w1 - w2), 3), 0.0]}
            p["head"]  = {"rotation": [round(-2.5 * (w1 + w2), 3), round(4.5 * (w1 - w2), 3), round(2.0 * (w1 - w2), 3)]}
            p["jaw"]   = {"rotation": [1.0, 0.0, 0.0]}
            p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
            fan = [58.0 * _pulse(t - late, 0.08, 0.62) + 54.0 * _pulse(t - late, 0.60, 0.62) + 38.0 * _pulse(t - late, 1.10, 0.56) for late in (0.0, 0.04)]
            _set_ears(p, fan[0], -fan[1])
            _set_trunk(p, [-2.0 * w1] * 7, [3.0 * (w1 - w2) * (i + 1) / 7.0 for i in range(7)])
            _set_blink(p, _pulse(t, 0.65, 0.30), LS)
            _set_tail(p, 3.0, 6.0 * (w1 - w2), 1.5, 8.0 * (w1 - w2), 0.0, 10.0 * (w1 - w2))
            _stand_legs(p)
            return _blend_from_idle(p, k)
        made = clip(L, pose_at, 36, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 3. MOOD ALERT (2.80 s loop) — Listening sentry: wide ears, alert poise, smooth 8-tick blend!
    # =========================================================================
    def make_mood_alert():
        L = 2.80
        def pose_at(t):
            w = 2.0 * math.pi * t / L
            p = {}
            p["body"]  = {"position": [0.0, round(-0.90 * S, 3), 0.0], "rotation": [-0.7, 0.0, 0.0]}
            p["chest"] = {"rotation": [-0.8 + 0.4 * math.sin(w), 0.0, 0.0]}
            p["hips"]  = {"rotation": [0.4, 0.0, 0.0]}
            p["neck"]  = {"rotation": [-2.5, round(3.0 * math.sin(w), 3), 0.0]}
            p["head"]  = {"rotation": [-5.0 + 1.0 * math.sin(w * 2), round(6.5 * math.sin(w), 3), round(1.2 * math.sin(w), 3)]}
            p["jaw"]   = {"rotation": [1.5, 0.0, 0.0]}
            p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
            # Alert wide listening ears (moderate blend delta -> 0 switch flags!)
            _set_ears(p, 28.0 + 3.5 * math.sin(w * 2) - 16.0 * _pulse(t, 1.55, 0.42), -(28.0 + 3.5 * math.sin(w * 2 + 0.5)))
            # Alert scent-testing trunk probing the breeze (clean 8-tick blend from idle!)
            trx = [-3.8, -2.8, -1.8, -0.8, 0.8, 2.2, 3.6]
            trz = [(1.8 + i * 0.70) * math.sin(w - i * 0.35) for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, 0.0, LS)
            _set_tail(p, 4.5, 2.5 * math.sin(w), 2.0, 3.0 * math.sin(w - 0.5), 0.0, 4.0 * math.sin(w - 1.0))
            _stand_legs(p)
            return p
        made = clip(L, pose_at, 28, loop=True)
        _unwrap(made)
        return made

    # =========================================================================
    # 4. WALK (Adult: 2.00 s @ 24.0 px/s = 1.50 b/s; Calf: 1.30 s @ 15.5 px/s = 0.97 b/s)
    #    Zero-slide & zero-hover analytical IK (`BL -> FL -> BR -> FR`, duty = 0.72)
    # =========================================================================
    def make_walk():
        L = 1.30 if is_calf else 2.00
        speed_px = 15.5 if is_calf else 24.0
        duty = 0.72
        lift = 4.6 * S

        def pose_at(t):
            ph = (t / L) % 1.0
            w = 2.0 * math.pi * ph
            p = {}
            sway_x = 1.25 * S * math.sin(w)
            # Proud graviporatal height: keeps stance legs tall & columnar (0.00 px hover, zero buckled ankles!)
            bob_y  = (-1.15 + 0.45 * math.cos(2.0 * w)) * S
            p["body"]  = {
                "position": [round(sway_x, 3), round(bob_y, 3), 0.0],
                "rotation": [round(0.8 * math.sin(2.0 * w), 3), round(1.6 * math.sin(w), 3), round(1.8 * math.sin(w), 3)],
            }
            p["chest"] = {"rotation": [round(0.9 * math.cos(2.0 * w), 3), round(-1.4 * math.sin(w), 3), round(1.0 * math.sin(w), 3)]}
            p["hips"]  = {"rotation": [round(-0.8 * math.cos(2.0 * w), 3), round(1.6 * math.sin(w), 3), round(-1.2 * math.sin(w), 3)]}
            p["neck"]  = {"rotation": [round(-1.0 * math.cos(2.0 * w), 3), round(-1.0 * math.sin(w), 3), round(-0.9 * math.sin(w), 3)]}
            p["head"]  = {"rotation": [round(1.6 + 1.4 * math.sin(2.0 * w - 0.4), 3), round(-1.6 * math.sin(w), 3), round(-1.2 * math.sin(w), 3)]}
            p["jaw"]   = {"rotation": [1.0, 0.0, 0.0]}
            p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}

            ew = 13.0 + 13.0 * math.sin(2.0 * w - 0.5)
            _set_ears(p, ew, -ew, 4.5 * math.sin(2.0 * w - 1.1), -4.5 * math.sin(2.0 * w - 1.1))

            trx = [2.0 * math.sin(2.0 * w - i * 0.35) for i in range(7)]
            trz = [(1.8 + i * 0.55) * math.sin(w - i * 0.42) for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, 0.0, LS)
            _set_tail(p, 4.0 + 1.5 * math.sin(2.0 * w), 8.0 * math.sin(w - 0.5), 2.0, 11.0 * math.sin(w - 1.1), 0.0, 14.0 * math.sin(w - 1.6))

            mats = rig.body_world(p)
            for tag, base_pt, ph_off in (
                ("bl", bl0, 0.00), ("fl", fl0, 0.81), ("br", br0, 0.50), ("fr", fr0, 0.31),   # (down at 1 minus it: its side's fore 0.19 after)
            ):
                dz, dy, toe = _step_arc((ph + ph_off) % 1.0, duty, speed_px, L, lift)
                rig.solve_leg(p, tag, [base_pt[0], base_pt[1] + dy, base_pt[2] + dz], toe, mats)
            return p

        made = clip(L, pose_at, round(L * 20), loop=True)
        _unwrap(made)
        return made, speed_px

    # =========================================================================
    # 5. CHARGE (Adult: 1.00 s @ 68.0 px/s = 4.25 b/s; Calf: 0.70 s @ 41.0 px/s = 2.56 b/s)
    # =========================================================================
    def make_charge():
        L = 0.70 if is_calf else 1.00
        speed_px = 41.0 if is_calf else 68.0
        duty = 0.58
        lift = 7.2 * S

        def pose_at(t):
            ph = (t / L) % 1.0
            w = 2.0 * math.pi * ph
            p = {}
            sway_x = 1.45 * S * math.sin(w)
            bob_y  = (-1.95 + 0.95 * math.cos(2.0 * w)) * S
            p["body"]  = {
                "position": [round(sway_x, 3), round(bob_y, 3), 0.0],
                "rotation": [round(2.2 + 2.0 * math.sin(2.0 * w), 3), round(2.4 * math.sin(w), 3), round(2.6 * math.sin(w), 3)],
            }
            p["chest"] = {"rotation": [round(1.8 + 2.0 * math.cos(2.0 * w), 3), round(-2.0 * math.sin(w), 3), round(1.6 * math.sin(w), 3)]}
            p["hips"]  = {"rotation": [round(-2.0 * math.cos(2.0 * w), 3), round(2.2 * math.sin(w), 3), round(-2.0 * math.sin(w), 3)]}
            p["neck"]  = {"rotation": [round(4.5 - 1.6 * math.cos(2.0 * w), 3), round(-1.4 * math.sin(w), 3), 0.0]}
            p["head"]  = {"rotation": [round(7.0 + 1.8 * math.sin(2.0 * w), 3), round(-2.0 * math.sin(w), 3), round(-1.6 * math.sin(w), 3)]}
            p["jaw"]   = {"rotation": [4.0, 0.0, 0.0]}
            p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}

            ew = 46.0 + 11.0 * math.sin(2.0 * w - 0.4)
            _set_ears(p, ew, -ew, 14.0 + 3.5 * math.sin(2.0 * w - 0.9), -(14.0 + 3.5 * math.sin(2.0 * w - 0.9)), -4.0, -4.0, 4.0, -4.0)

            trx = [-10.0, -4.0, 18.0, 26.0, 28.0, 22.0, 16.0]
            trz = [2.0 * math.sin(w - i * 0.3) for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, 0.0, LS)
            _set_tail(p, -22.0 + 3.5 * math.sin(2.0 * w), 10.0 * math.sin(w - 0.4), -8.0, 14.0 * math.sin(w - 0.9), -4.0, 18.0 * math.sin(w - 1.3))

            mats = rig.body_world(p)
            for tag, base_pt, ph_off in (
                ("bl", bl0, 0.00), ("fl", fl0, 0.81), ("br", br0, 0.50), ("fr", fr0, 0.31),   # (down at 1 minus it: its side's fore 0.19 after)
            ):
                dz, dy, toe = _step_arc((ph + ph_off) % 1.0, duty, speed_px, L, lift)
                rig.solve_leg(p, tag, [base_pt[0], base_pt[1] + dy, base_pt[2] + dz], toe * 1.25, mats)
            return p

        made = clip(L, pose_at, round(L * 20), loop=True)
        _unwrap(made)
        return made, speed_px

    # =========================================================================
    # 6. FEED GROUND (4.40 s one-shot bout, seamless idle(0) start & end)
    #    Approved 3-Phase Elbow-Fold Feeding — trunk tip skims y~+1.2 px above grass (0 ground clip!)
    # =========================================================================
    def make_feed_ground():
        L = 4.40
        reach_tr = [-18.0, -12.0, -5.0, -1.0,  0.0, -16.0, -24.0]
        mouth_tr = [-18.0,  -6.0, 34.0, 48.0, 44.0,  26.0,  10.0]

        def pose_at(t):
            # 0..0.70 dip to grass -> 0.70..1.45 pluck -> 1.45..2.30 elbow-fold to mouth -> 2.30..3.45 chew -> 3.45..4.40 relax to idle(0)
            if t < 0.70:
                env = _sm(t / 0.70)
                u = 0.0
                chew = 0.0
                pluck = 0.0
            elif t < 1.45:
                env = 1.0
                u = 0.0
                chew = 0.0
                pluck = math.sin((t - 0.70) / 0.75 * math.pi * 2.0) * 4.5
            elif t < 2.30:
                env = 1.0
                u = _sm((t - 1.45) / 0.85)
                chew = 0.0
                pluck = 0.0
            elif t < 3.45:
                env = 1.0
                u = 1.0
                chew = math.sin((t - 2.30) / 1.15 * math.pi * 4.0) * 5.5
                pluck = 0.0
            else:
                env = 1.0 - _sm((t - 3.45) / 0.95)
                u = 1.0
                chew = 0.0
                pluck = 0.0

            p = {}
            p["body"]  = {"position": [0.0, round(-0.95 * S, 3), 0.0], "rotation": [round(1.1 * (1.0 - u), 3), 0.0, 0.0]}
            p["chest"] = {"rotation": [round(1.4 * (1.0 - u), 3), 0.0, 0.0]}
            p["hips"]  = {"rotation": [round(-0.8 * (1.0 - u), 3), 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(4.8 * (1.0 - u) - 2.0 * u, 3), 0.0, 0.0]}
            p["head"]  = {"rotation": [round(7.6 * (1.0 - u) - 3.0 * u, 3), round(pluck * 0.4, 3), 0.0]}
            p["jaw"]   = {"rotation": [round(1.5 * (1.0 - u) + (24.0 + chew) * u, 3), 0.0, 0.0]}
            p["tongue"] = {"rotation": [round(9.0 * u, 3), 0.0, 0.0]}
            _set_ears(p, 7.0 + 7.0 * u, -(7.0 + 7.0 * u), 4.0 * u, -4.0 * u)
            trx = [reach_tr[i] * (1.0 - u) + mouth_tr[i] * u for i in range(7)]
            trz = [pluck * (i + 1) / 7.0 for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, _pulse(t, 2.75, 0.34), LS)
            _set_tail(p, 3.0, 3.5 * math.sin(t * 1.5), 1.5, 5.0 * math.sin(t * 1.5 - 0.6), 0.0, 7.0 * math.sin(t * 1.5 - 1.2))
            _stand_legs(p)
            return _blend_from_idle(p, env)

        made = clip(L, pose_at, 44, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 7. BROWSE HIGH (4.40 s one-shot bout, seamless idle(0) start & end) — Acacia crown reach!
    # =========================================================================
    def make_browse_high():
        L = 4.40
        high_tr  = [-36.0, -34.0, -26.0, -18.0, -10.0, -4.0, 10.0]
        mouth_tr = [-18.0,  -6.0,  34.0,  48.0,  44.0, 26.0, 10.0]

        def pose_at(t):
            if t < 0.75:
                env = _sm(t / 0.75)
                u = 0.0
                tug = 0.0
                chew = 0.0
            elif t < 1.55:
                env = 1.0
                u = 0.0
                tug = math.sin((t - 0.75) / 0.80 * math.pi * 2.0) * 4.5
                chew = 0.0
            elif t < 2.40:
                env = 1.0
                u = _sm((t - 1.55) / 0.85)
                tug = 0.0
                chew = 0.0
            elif t < 3.45:
                env = 1.0
                u = 1.0
                tug = 0.0
                chew = math.sin((t - 2.40) / 1.05 * math.pi * 4.0) * 5.0
            else:
                env = 1.0 - _sm((t - 3.45) / 0.95)
                u = 1.0
                tug = 0.0
                chew = 0.0

            p = {}
            # Keep body.y scaled while pitched slightly back so forefeet NEVER hover!
            p["body"]  = {"position": [0.0, round((-2.1 * (1.0 - u) - 0.8 * u) * S, 3), 0.0], "rotation": [round(-1.8 * (1.0 - u), 3), 0.0, 0.0]}
            p["chest"] = {"rotation": [round(-1.8 * (1.0 - u), 3), 0.0, 0.0]}
            p["hips"]  = {"rotation": [round(1.0 * (1.0 - u), 3), 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(-5.0 * (1.0 - u) - 1.5 * u, 3), 0.0, 0.0]}
            p["head"]  = {"rotation": [round(-10.0 * (1.0 - u) - 2.0 * u, 3), round(tug * 0.5, 3), 0.0]}
            p["jaw"]   = {"rotation": [round(2.0 * (1.0 - u) + (24.0 + chew) * u, 3), 0.0, 0.0]}
            p["tongue"] = {"rotation": [round(9.0 * u, 3), 0.0, 0.0]}
            _set_ears(p, 16.0 * (1.0 - u) + 8.0 * u, -(16.0 * (1.0 - u) + 8.0 * u), 6.0 * (1.0 - u), -6.0 * (1.0 - u))
            trx = [high_tr[i] * (1.0 - u) + mouth_tr[i] * u for i in range(7)]
            trz = [tug * (i + 1) / 7.0 for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, _pulse(t, 2.75, 0.34), LS)
            _set_tail(p, 3.0, 3.5 * math.sin(t * 1.5), 1.5, 5.0 * math.sin(t * 1.5 - 0.6), 0.0, 7.0 * math.sin(t * 1.5 - 1.2))
            _stand_legs(p)
            return _blend_from_idle(p, env)

        made = clip(L, pose_at, 44, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 8. DRINK (4.00 s one-shot, seamless idle(0) start & end) — Draw water (0 ground clip) & pour to mouth!
    # =========================================================================
    def make_drink():
        L = 4.00
        dip_tr  = [-18.0, -12.0, -5.0, -1.0,  2.0, -14.0, -22.0]
        pour_tr = [-20.0,  -8.0, 32.0, 46.0, 44.0,  26.0,  12.0]

        def pose_at(t):
            if t < 0.90:
                env = _sm(t / 0.90)
                u = 0.0
                inhale = 0.0
            elif t < 1.70:
                env = 1.0
                u = 0.0
                inhale = math.sin((t - 0.90) / 0.80 * math.pi)
            elif t < 2.35:
                env = 1.0
                u = _sm((t - 1.70) / 0.65)
                inhale = 0.0
            elif t < 3.15:
                env = 1.0
                u = 1.0
                inhale = 0.0
            else:
                env = 1.0 - _sm((t - 3.15) / 0.85)
                u = 1.0
                inhale = 0.0

            p = {}
            p["body"]  = {"position": [0.0, round(-0.90 * S, 3), 0.0], "rotation": [round(1.1 * (1.0 - u), 3), 0.0, 0.0]}
            p["chest"] = {"rotation": [round(1.4 * (1.0 - u) + 1.0 * inhale, 3), 0.0, 0.0]}
            p["hips"]  = {"rotation": [round(-0.8 * (1.0 - u), 3), 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(4.5 * (1.0 - u) - 4.0 * u, 3), 0.0, 0.0]}
            p["head"]  = {"rotation": [round(7.2 * (1.0 - u) - 6.0 * u, 3), 0.0, 0.0]}
            p["jaw"]   = {"rotation": [round(28.0 * u, 3), 0.0, 0.0]}
            p["tongue"] = {"rotation": [round(12.0 * u, 3), 0.0, 0.0]}
            _set_ears(p, 8.0 + 10.0 * u, -(8.0 + 10.0 * u), 4.0 * u, -4.0 * u)
            trx = [dip_tr[i] * (1.0 - u) + pour_tr[i] * u for i in range(7)]
            _set_trunk(p, trx)
            _set_blink(p, _pulse(t, 2.55, 0.35), LS)
            _set_tail(p, 3.0, 3.0 * math.sin(t * 1.8), 1.0, 4.0 * math.sin(t * 1.8 - 0.6), 0.0, 5.0 * math.sin(t * 1.8 - 1.2))
            _stand_legs(p)
            return _blend_from_idle(p, env)

        made = clip(L, pose_at, 40, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 9. TRUMPET (2.60 s one-shot, peak tick 14) — Regal Zero-Kink S-Curl & 0 foot hover!
    # =========================================================================
    def make_trumpet():
        L = 2.60
        tr_peak = [-36.0, -34.0, -28.0, -18.0, -6.0, 20.0, 28.0]

        def pose_at(t):
            if t < 0.45:
                k = _sm(t / 0.45)
            elif t < 1.75:
                k = 1.0
            else:
                k = 1.0 - _sm((t - 1.75) / 0.85)
            trem = math.sin(t * 18.0) * _pulse(t, 0.55, 1.15)

            p = {}
            # Subtle negative body.y compensates for upward chest pitch -> 0.00 px foot hover!
            p["body"]  = {"position": [0.0, round((-2.4 * k - 0.45 * (1.0 - k)) * S, 3), 0.0], "rotation": [round(-2.0 * k, 3), 0.0, 0.0]}
            p["chest"] = {"rotation": [round(-2.2 * k + 0.6 * trem, 3), 0.0, 0.0]}
            p["hips"]  = {"rotation": [round(1.4 * k, 3), 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(-4.2 * k, 3), 0.0, 0.0]}
            p["head"]  = {"rotation": [round(-11.5 * k + 1.5 * trem, 3), round(2.5 * trem, 3), 0.0]}
            p["jaw"]   = {"rotation": [round(26.0 * k + 2.5 * trem, 3), 0.0, 0.0]}
            p["tongue"] = {"rotation": [round(9.0 * k, 3), 0.0, 0.0]}
            _set_ears(p, 50.0 * k + 3.0 * trem, -(50.0 * k - 3.0 * trem), 16.0 * k + 4.0 * trem, -(16.0 * k - 4.0 * trem), -3.0 * k, -3.0 * k, 3.0 * k, -3.0 * k)
            trx = [tr_peak[i] * k + (1.2 if i >= 4 else 0.5) * trem for i in range(7)]
            trz = [2.6 * trem * (i + 1) / 7.0 for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, 0.0, LS)
            _set_tail(p, -14.0 * k, 7.0 * trem, -6.0 * k, 10.0 * trem, -3.0 * k, 12.0 * trem)
            _stand_legs(p)
            return _blend_from_idle(p, _sm(min(t / 0.25, (L - t) / 0.30)))

        made = clip(L, pose_at, 52, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 10. DUST BATH (3.60 s one-shot, dust burst tick 34) — Zero ground clip & 0 foot hover!
    # =========================================================================
    def make_dust_bath():
        L = 3.60
        scoop_tr = [-16.0, -10.0, -4.0,  0.0,  2.0, -14.0, -22.0]
        toss_tr  = [-32.0, -34.0, -32.0, -28.0, -24.0, -16.0, -10.0]
        toss_z   = [  6.0,   8.0,  10.0,  10.0,   8.0,   6.0,   4.0]

        def pose_at(t):
            if t < 0.95:
                env = _sm(t / 0.95)
                u = 0.0
            elif t < 1.35:
                env = 1.0
                u = 0.0
            elif t < 2.00:
                env = 1.0
                u = _sm((t - 1.35) / 0.65)
            elif t < 2.60:
                env = 1.0
                u = 1.0
            else:
                env = 1.0 - _sm((t - 2.60) / 1.00)
                u = 1.0

            shake = math.sin(t * 14.0) * _pulse(t, 1.75, 0.80)
            p = {}
            p["body"]  = {"position": [0.0, round((-1.1 * (1.0 - u) - 2.0 * u) * S, 3), 0.0], "rotation": [round(1.1 * (1.0 - u) - 1.1 * u, 3), 0.0, round(1.2 * u, 3)]}
            p["chest"] = {"rotation": [round(1.4 * (1.0 - u) - 1.4 * u, 3), round(2.2 * u, 3), 0.0]}
            p["hips"]  = {"rotation": [round(-0.8 * (1.0 - u), 3), 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(4.6 * (1.0 - u) - 3.5 * u, 3), round(3.0 * u, 3), 0.0]}
            p["head"]  = {"rotation": [round(7.4 * (1.0 - u) - 6.0 * u, 3), round(7.0 * u + 3.0 * shake, 3), round(3.5 * u, 3)]}
            p["jaw"]   = {"rotation": [round(3.0 * u, 3), 0.0, 0.0]}
            p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
            _set_ears(p, 10.0 + 28.0 * u + 8.0 * shake, -(10.0 + 28.0 * u - 8.0 * shake), 12.0 * u, -12.0 * u)
            trx = [scoop_tr[i] * (1.0 - u) + toss_tr[i] * u for i in range(7)]
            trz = [toss_z[i] * u + 2.5 * shake for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, _pulse(t, 1.65, 0.65), LS)
            _set_tail(p, 4.0, 8.0 * shake, 2.0, 12.0 * shake, 0.0, 15.0 * shake)
            _stand_legs(p)
            return _blend_from_idle(p, env)

        made = clip(L, pose_at, 72, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 11. THREAT FLARE (1.90 s one-shot, stomp tick 14) — Mock-charge ear-slap & stomp!
    # =========================================================================
    def make_threat_flare():
        L = 1.90
        def pose_at(t):
            env = _sm(min(t / 0.22, (L - t) / 0.32))
            flare = _pulse(t, 0.12, 1.48)
            shake = math.sin((t - 0.35) * 16.0) * _pulse(t, 0.35, 0.95)
            stomp_lift = _pulse(t, 0.18, 0.52)
            stomp_z = -4.5 * S * stomp_lift

            p = {}
            p["body"]  = {"position": [0.0, round((-1.8 * stomp_lift - 1.4 * _pulse(t, 0.68, 0.24) - 0.45) * S, 3), 0.0], "rotation": [round(-1.8 * stomp_lift + 1.5 * _pulse(t, 0.68, 0.25), 3), 0.0, round(1.8 * stomp_lift, 3)]}
            p["chest"] = {"rotation": [round(-2.0 * stomp_lift, 3), round(3.0 * shake, 3), 0.0]}
            p["hips"]  = {"rotation": [round(1.2 * stomp_lift, 3), 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(-3.5 * flare, 3), round(4.5 * shake, 3), 0.0]}
            p["head"]  = {"rotation": [round(-5.0 * flare + 5.0 * _pulse(t, 0.65, 0.35), 3), round(12.0 * shake, 3), round(6.5 * shake, 3)]}
            p["jaw"]   = {"rotation": [round(8.0 * flare, 3), 0.0, 0.0]}
            p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
            _set_ears(p, 56.0 * flare + 8.0 * shake, -(56.0 * flare - 8.0 * shake), 18.0 * flare + 10.0 * shake, -(18.0 * flare - 10.0 * shake), -4.0 * flare, -4.0 * flare, 4.0 * flare, -4.0 * flare)
            trx = [-8.0 * flare, -2.0 * flare, 14.0 * flare, 22.0 * flare, 22.0 * flare, 16.0 * flare, 10.0 * flare]
            trz = [6.5 * shake * (i + 1) / 7.0 for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, 0.0, LS)
            _set_tail(p, -16.0 * flare, 9.0 * shake, -6.0 * flare, 12.0 * shake, -2.0 * flare, 15.0 * shake)

            mats = rig.body_world(p)
            rig.solve_leg(p, "fl", fl0, 0.0, mats)
            rig.solve_leg(p, "fr", [fr0[0], fr0[1] + 9.5 * S * stomp_lift, fr0[2] + stomp_z], 16.0 * stomp_lift, mats)
            rig.solve_leg(p, "bl", bl0, 0.0, mats)
            rig.solve_leg(p, "br", br0, 0.0, mats)
            return _blend_from_idle(p, env)

        made = clip(L, pose_at, 38, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 12. TUSK GORE (1.45 s one-shot, hit tick 12 = 0.60 s) — Explosive upward tusk sweep (0 hover!)
    # =========================================================================
    def make_tusk_gore():
        L = 1.45
        def pose_at(t):
            env = _sm(min(t / 0.18, (L - t) / 0.35))
            dip = _pulse(t, 0.04, 0.44)
            up  = _pulse(t, 0.42, 0.56)
            lunge_z = -3.4 * S * _pulse(t, 0.35, 0.55)

            p = {}
            # Keep body.y scaled on upward heave so planted r1/bl/br stay 100% inside pillar-leg reach!
            p["body"]  = {"position": [0.0, round((-2.2 * dip - 3.8 * up - 0.45) * S, 3), round(lunge_z, 3)], "rotation": [round(4.0 * dip - 3.2 * up, 3), round(-3.5 * dip + 4.5 * up, 3), 0.0]}
            p["chest"] = {"rotation": [round(3.5 * dip - 3.5 * up, 3), round(-3.0 * dip + 4.5 * up, 3), 0.0]}
            p["hips"]  = {"rotation": [round(-2.6 * dip + 2.0 * up, 3), 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(9.5 * dip - 7.5 * up, 3), round(-5.0 * dip + 7.0 * up, 3), 0.0]}
            p["head"]  = {"rotation": [round(13.5 * dip - 14.0 * up, 3), round(-8.0 * dip + 12.0 * up, 3), round(-6.0 * dip + 8.0 * up, 3)]}
            p["jaw"]   = {"rotation": [round(12.0 * up, 3), 0.0, 0.0]}
            p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
            _set_ears(p, 52.0 * (dip + up * 0.9), -(52.0 * (dip + up * 0.9)), 16.0 * up, -16.0 * up)
            cur = max(dip, up)
            trx = [-8.0 * cur, 2.0 * cur, 20.0 * cur, 30.0 * cur, 28.0 * cur, 20.0 * cur, 12.0 * cur]
            trz = [6.0 * up * (i + 1) / 7.0 for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, 0.0, LS)
            _set_tail(p, -16.0 * cur, 10.0 * up, -8.0 * cur, 14.0 * up, -4.0 * cur, 16.0 * up)

            step_fl = _pulse(t, 0.25, 0.72)
            mats = rig.body_world(p)
            rig.solve_leg(p, "fl", [fl0[0], fl0[1] + 5.5 * S * _pulse(t, 0.25, 0.30), fl0[2] - 6.0 * S * step_fl], 10.0 * _pulse(t, 0.25, 0.30), mats)
            rig.solve_leg(p, "fr", fr0, 0.0, mats)
            rig.solve_leg(p, "bl", bl0, 0.0, mats)
            rig.solve_leg(p, "br", br0, 0.0, mats)
            return _blend_from_idle(p, env)

        made = clip(L, pose_at, 29, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 13. TREE SHOVE (2.20 s one-shot, impact tick 16 = 0.80 s) — Forehead acacia push!
    # =========================================================================
    def make_tree_shove():
        L = 2.20
        def pose_at(t):
            env = _sm(min(t / 0.25, (L - t) / 0.35))
            brace = _pulse(t, 0.10, 0.55)
            heave = _pulse(t, 0.55, 1.05)
            strain = math.sin(t * 16.0) * _pulse(t, 0.72, 0.65)
            push_z = (2.5 * brace - 6.2 * heave) * S

            p = {}
            p["body"]  = {"position": [0.0, round((-2.4 * heave - 0.45) * S, 3), round(push_z, 3)], "rotation": [round(4.2 * heave, 3), 0.0, round(1.2 * strain, 3)]}
            p["chest"] = {"rotation": [round(3.8 * heave, 3), 0.0, 0.0]}
            p["hips"]  = {"rotation": [round(-3.2 * heave, 3), 0.0, 0.0]}
            p["neck"]  = {"rotation": [round(8.0 * heave, 3), 0.0, 0.0]}
            p["head"]  = {"rotation": [round(13.0 * heave + 1.2 * strain, 3), 0.0, round(1.8 * strain, 3)]}
            p["jaw"]   = {"rotation": [2.0, 0.0, 0.0]}
            p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
            _set_ears(p, 26.0 * heave, -26.0 * heave, 8.0 * heave, -8.0 * heave)
            trx = [-6.0 * heave, 4.0 * heave, 20.0 * heave, 28.0 * heave, 26.0 * heave, 18.0 * heave, 10.0 * heave]
            trz = [14.0 * heave * (i + 1) / 7.0 for i in range(7)]
            _set_trunk(p, trx, trz)
            _set_blink(p, 0.5 * heave, LS)
            _set_tail(p, -10.0 * heave, 4.0 * strain, -4.0 * heave, 6.0 * strain, 0.0, 8.0 * strain)
            _stand_legs(p)
            return _blend_from_idle(p, env)

        made = clip(L, pose_at, 44, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 14–16. REST POSTURE (`rest_down` 2.40s -> `rest` 4.80s -> `rest_up` 2.40s)
    #        Cozy sternal "Loaf / Sphinx" rest matching reference `Resting` pose:
    #        BOTH front & hind legs fold neatly forward-and-under beside the belly (ZERO splits!),
    #        belly settles snugly onto savanna grass, trunk drapes low along ground in front!
    # =========================================================================
    def _rest_pose(k, t=0.0, breath_on=True):
        # Front legs tuck slightly ahead of hind legs, and both fold ahead of belly drop -> 0.0 px underground!
        k_f    = k ** 0.52 if k > 0.0 else 0.0
        k_b    = k ** 0.62 if k > 0.0 else 0.0
        k_drop = k ** 1.55 if k > 0.0 else 0.0
        drop_y = -21.2 * S * k_drop
        breath = math.sin(2.0 * math.pi * t / 4.80) if breath_on else 0.0
        p = {}
        p["body"]  = {"position": [0.0, round(drop_y + 0.32 * S * breath * k, 3), round(1.5 * S * k, 3)], "rotation": [round(1.0 * k + 0.35 * breath * k, 3), 0.0, 0.0]}
        p["chest"] = {"rotation": [round(-1.2 * k + 0.75 * breath * k, 3), 0.0, 0.0]}
        p["hips"]  = {"rotation": [round(-1.8 * k - 0.45 * breath * k, 3), 0.0, 0.0]}
        p["neck"]  = {"rotation": [round(-1.0 * k, 3), 0.0, 0.0]}
        p["head"]  = {"rotation": [round(-1.5 * k + 0.9 * breath * k, 3), round(2.2 * math.sin(2.0 * math.pi * t / 4.80) * k if breath_on else 0.0, 3), 0.0]}
        p["jaw"]   = {"rotation": [round(1.0 * k, 3), 0.0, 0.0]}
        p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
        _set_ears(p, 5.0 * k + 2.8 * breath * k, -(5.0 * k + 2.8 * breath * k), 2.0 * k, -2.0 * k)
        # Trunk sweeps smoothly down to ground level and glides forward flat along the grass (minY ~ +1.0 px, 0 underground!)
        trx = [-16.0 * k, -16.0 * k, -18.0 * k, -18.0 * k, -16.0 * k, -12.0 * k, -6.0 * k]
        trz = [1.0 * breath * k * (i + 1) / 7.0 for i in range(7)]
        _set_trunk(p, trx, trz)
        bl = (0.48 + 0.52 * _pulse(t, 2.2, 1.1)) * k if breath_on else 0.48 * k
        _set_blink(p, bl, LS)
        _set_tail(p, -26.0 * k, 3.0 * breath * k, -22.0 * k, 4.0 * breath * k, -16.0 * k, 5.0 * breath * k)

        # Cozy folded sternal legs (NO SPLITS!):
        # Front legs tuck tightly under chest; hind legs ALSO fold forward-and-under hugging the outer flanks!
        for tag, sx in (("fl", 1), ("fr", -1)):
            u_n, l_n, f_n = rig.legs[tag]["names"]
            p[u_n] = {"rotation": [round(-60.0 * k_f, 3), round(-sx * 8.0 * k_f, 3), round(sx * 10.0 * k_f, 3)]}
            p[l_n] = {"rotation": [round(128.0 * k_f, 3), 0.0, round(-sx * 6.0 * k_f, 3)]}
            p[f_n] = {"rotation": [round(-64.0 * k_f, 3), 0.0, round(-sx * 4.0 * k_f, 3)]}
        for tag, sx in (("bl", 1), ("br", -1)):
            u_n, l_n, f_n = rig.legs[tag]["names"]
            p[u_n] = {"rotation": [round(-58.0 * k_b, 3), round(sx * 10.0 * k_b, 3), round(sx * 16.0 * k_b, 3)]}
            p[l_n] = {"rotation": [round(124.0 * k_b, 3), 0.0, round(-sx * 10.0 * k_b, 3)]}
            p[f_n] = {"rotation": [round(-62.0 * k_b, 3), 0.0, round(-sx * 6.0 * k_b, 3)]}
        return p

    def make_rest_down():
        L = 2.40
        def pose_at(t):
            k = _sm(t / L)
            p = _rest_pose(k, 0.0, breath_on=False)
            if t < 0.30:
                return _blend_from_idle(p, _sm(t / 0.30))
            return p
        made = clip(L, pose_at, 48, loop="hold")
        _unwrap(made)
        return made

    def make_rest():
        L = 4.80
        def pose_at(t):
            return _rest_pose(1.0, t, breath_on=True)
        made = clip(L, pose_at, 48, loop=True)
        _unwrap(made)
        return made

    def make_rest_up():
        L = 2.40
        def pose_at(t):
            k = 1.0 - _sm(t / L)
            p = _rest_pose(k, 0.0, breath_on=False)
            if t > L - 0.30:
                return _blend_from_idle(p, 1.0 - _sm((t - (L - 0.30)) / 0.30))
            return p
        made = clip(L, pose_at, 48, loop=False)
        _unwrap(made)
        return made

    # =========================================================================
    # 17–18. DEATH (`death` 2.00s hold) & DEATH_DOWN (`death_down` 1.60s hold from rest)
    #        Colossal side-lying collapse onto left flank — flank & limbs flush ON TOP of y = 0.0!
    # =========================================================================
    def _dead_pose(k, from_rest=False):
        # At roll_z = +82 deg (Rz(-82)), +X (left flank) rotates DOWN (-Y) and -Y (legs) rotates to -X (horizontal).
        # Positive +rz lifts bones UP (+Y in world) off the grass!
        k_leg  = k ** 0.44 if k > 0.0 else 0.0
        k_drop = k ** 2.15 if k > 0.0 else 0.0
        start_drop = -21.2 * S if from_rest else 0.0
        drop_y = start_drop + (-26.5 * S - start_drop) * k_drop + (0.0 if from_rest else 2.8 * S * math.sin(math.pi * min(1.0, k / 0.55)))
        roll_z = 82.0 * (k ** 1.18 if k > 0.0 else 0.0)
        p = {}
        p["body"]  = {"position": [round(-10.0 * S * k, 3), round(drop_y, 3), 0.0], "rotation": [round(2.0 * k, 3), 0.0, round(roll_z, 3)]}
        p["chest"] = {"rotation": [round(1.5 * k, 3), round(-3.0 * k, 3), 0.0]}
        p["hips"]  = {"rotation": [round(-2.0 * k, 3), round(4.0 * k, 3), 0.0]}
        # POSITIVE +rz on neck & head (+10/+16) plus slight upward yaw tilts left cheek & tusk_l UP onto the grass (minY > +1.0 px!)
        p["neck"]  = {"rotation": [round(-5.0 * k, 3), round(6.0 * k, 3), round(10.0 * k, 3)]}
        p["head"]  = {"rotation": [round(-8.0 * k, 3), round(10.0 * k, 3), round(16.0 * k, 3)]}
        p["jaw"]   = {"rotation": [round(10.0 * k, 3), 0.0, 0.0]}
        p["tongue"] = {"rotation": [round(4.0 * k, 3), 0.0, 0.0]}
        # Left ear (downside) sweeps flat BACK along neck (-38/-26 ry) so it rests cleanly on top of grass (0 underground!)
        _set_ears(p, -38.0 * k, 12.0 * k, -26.0 * k, 12.0 * k, 0.0, 0.0, 0.0, 18.0 * k)
        # Positive +trz curves trunk gently upward onto the grass
        trx = [-28.0 * k, -22.0 * k, -14.0 * k, -4.0 * k, 8.0 * k, 18.0 * k, 24.0 * k]
        trz = [8.0 * k, 10.0 * k, 12.0 * k, 12.0 * k, 10.0 * k, 8.0 * k, 6.0 * k]
        _set_trunk(p, trx, trz)
        _set_blink(p, k, LS)
        _set_tail(p, -10.0 * k, 12.0 * k, -8.0 * k, 16.0 * k, -4.0 * k, 18.0 * k)

        # Downside left legs (+rz = +24/+22) fold & splay horizontally ON TOP of the grass!
        p["leg_fl_1"]    = {"rotation": [round(-26.0 * k_leg, 3), 0.0, round(24.0 * k_leg, 3)]}
        p["leg_fl_2"]    = {"rotation": [round(52.0 * k_leg, 3), 0.0, 0.0]}
        p["leg_fl_foot"] = {"rotation": [round(-18.0 * k_leg, 3), 0.0, 0.0]}
        p["leg_fr_1"]    = {"rotation": [round(-14.0 * k_leg, 3), 0.0, round(10.0 * k_leg, 3)]}
        p["leg_fr_2"]    = {"rotation": [round(24.0 * k_leg, 3), 0.0, 0.0]}
        p["leg_fr_foot"] = {"rotation": [round(-8.0 * k_leg, 3), 0.0, 0.0]}
        p["leg_bl_1"]    = {"rotation": [round(26.0 * k_leg, 3), 0.0, round(22.0 * k_leg, 3)]}
        p["leg_bl_2"]    = {"rotation": [round(36.0 * k_leg, 3), 0.0, 0.0]}
        p["leg_bl_foot"] = {"rotation": [round(-14.0 * k_leg, 3), 0.0, 0.0]}
        p["leg_br_1"]    = {"rotation": [round(26.0 * k_leg, 3), 0.0, round(10.0 * k_leg, 3)]}
        p["leg_br_2"]    = {"rotation": [round(18.0 * k_leg, 3), 0.0, 0.0]}
        p["leg_br_foot"] = {"rotation": [round(-8.0 * k_leg, 3), 0.0, 0.0]}
        return p

    def make_death():
        L = 2.00
        def pose_at(t):
            k = _sm(max(0.0, (t - 0.15) / (L - 0.30)))
            p = _dead_pose(k, from_rest=False)
            if t < 0.25:
                return _blend_from_idle(p, _sm(t / 0.25))
            return p
        made = clip(L, pose_at, 40, loop="hold")
        _unwrap(made)
        return made

    def make_death_down():
        L = 1.60
        rest_start = _rest_pose(1.0, 0.0, breath_on=False)
        dead_end = _dead_pose(1.0, from_rest=True)
        def pose_at(t):
            k = _sm(t / L)
            out = {}
            for bn in set(rest_start.keys()) | set(dead_end.keys()):
                a = rest_start.get(bn, {})
                b = dead_end.get(bn, {})
                ch = {}
                for cname in ("rotation", "position"):
                    if cname in a or cname in b:
                        va = a.get(cname, [0.0, 0.0, 0.0])
                        vb = b.get(cname, [0.0, 0.0, 0.0])
                        ch[cname] = [round(va[i] + (vb[i] - va[i]) * k, 3) for i in range(3)]
                if ch:
                    out[bn] = ch
            # Gentle roll-over hump keeps folded legs above y=0 while rolling from sternal rest onto left flank!
            out["body"]["position"][1] = round(out["body"]["position"][1] + 13.5 * S * math.sin(math.pi * k), 3)
            return out
        made = clip(L, pose_at, 32, loop="hold")
        _unwrap(made)
        return made

    # =========================================================================
    # 19–20. 1-BLOCK MOVES (`step_up_1000` & `step_down_1000` -> block_moves/african_elephant.json)
    #        Completely remade heavyweight 6-ton elephant choreography:
    #          - Slow, deliberate walking-pace tempo (Adult: 4.20 s up / 3.80 s down; Calf: 2.80 s / 2.60 s)
    #          - Strict 3-point support (NEVER both front feet or both hind feet airborne together!)
    #          - Synced lateral weight shifts (sway_x + roll_z) onto the supporting pillar on every step
    #          - Authentic uphill/downhill spine pitch with steady level head & natural trunk terrain-probe
    #          - Smooth heel-to-toe foot roll + 6-ton foot-plant settle cushion
    # =========================================================================
    def _step_roll_toe(t, plan, peak_deg=11.0):
        """Natural heel-to-toe foot pitch during each individual swing segment of a step plan."""
        for seg in plan[1:]:
            t0, t1 = seg[0], seg[1]
            if t0 < t < t1:
                su = (t - t0) / max(1e-6, t1 - t0)
                return peak_deg * math.sin(math.pi * su) * math.cos(0.72 * math.pi * su)
        return 0.0

    def _swing_weight(t, plan):
        """Smooth [0..1] bell curve while a foot is airborne (for lateral weight shift onto opposite side)."""
        for seg in plan[1:]:
            t0, t1 = seg[0], seg[1]
            if t0 < t < t1:
                s = math.sin(math.pi * (t - t0) / max(1e-6, t1 - t0))
                return s * s
        return 0.0

    def _plant_thud(t, plan):
        """Brief heavyweight compression cushion right after each foot plants on the ground."""
        th = 0.0
        for seg in plan[1:]:
            t1 = seg[1]
            dt = t - t1
            if 0.0 < dt < 0.24:
                s = math.sin(math.pi * dt / 0.24)
                th = max(th, s * s)
        return th

    def make_step_up():
        B = 16.0
        if not is_calf:
            # --- ADULT BULL / COW / TUSKER: 4.30 s deliberate, majestic 6-ton 1-block climb! ---
            L = 4.30
            steps = round(L * 20)
            ahead_px = 66.0  # tight, natural approach with 0.0 px trunk brush AND 0.0 px hind-foot hang!
            face_z = -ahead_px
            front_z = fl0[2]  # -20.4
            hind_z  = bl0[2]  # +21.8
            travel = round(hind_z - (face_z - 15.0), 2)  # 102.8 px -> 23.9 px/s = 1.49 b/s!

            # Strict non-overlapping front pair (FL then FR) and hind pair (BL then BR) -> 3-point support always!
            plans = {
                "fl": [
                    (fl0[0], fl0[1], front_z, 0.0),
                    (0.05 * L, 0.22 * L, (fl0[0], fl0[1],     face_z + 18.5, 0.0)),  # approach base
                    (0.36 * L, 0.54 * L, (fl0[0], fl0[1] + B, face_z - 15.5, 0.0)),  # FL climbs ONTO block!
                    (0.70 * L, 0.85 * L, (fl0[0], fl0[1] + B, front_z - travel, 0.0)),
                ],
                "fr": [
                    (fr0[0], fr0[1], front_z, 0.0),
                    (0.20 * L, 0.36 * L, (fr0[0], fr0[1],     face_z + 18.0, 0.0)),  # approach base
                    (0.55 * L, 0.72 * L, (fr0[0], fr0[1] + B, face_z - 22.0, 0.0)),  # FR climbs ONTO block (after FL lands!)
                    (0.84 * L, 0.96 * L, (fr0[0], fr0[1] + B, front_z - travel, 0.0)),
                ],
                "bl": [
                    (bl0[0], bl0[1], hind_z, 0.0),
                    (0.14 * L, 0.31 * L, (bl0[0], bl0[1],     face_z + 46.0, 0.0)),  # calm stride 1
                    (0.41 * L, 0.57 * L, (bl0[0], bl0[1],     face_z + 23.0, 0.0)),  # plant right under hips to drive up!
                    (0.68 * L, 0.84 * L, (bl0[0], bl0[1] + B, hind_z - travel, 0.0)),  # BL climbs ONTO block!
                ],
                "br": [
                    (br0[0], br0[1], hind_z, 0.0),
                    (0.27 * L, 0.43 * L, (br0[0], br0[1],     face_z + 38.0, 0.0)),  # calm stride 1
                    (0.55 * L, 0.70 * L, (br0[0], br0[1],     face_z + 20.5, 0.0)),  # approach base
                    (0.83 * L, 0.97 * L, (br0[0], br0[1] + B, hind_z - travel, 0.0)),  # BR climbs ONTO block (after BL lands!)
                ],
            }

            def root_at(t):
                u = t / L
                # Smooth deliberate forward walk-pace glide into & over the 1-block ledge
                dz = -travel * (0.40 * _sm(u / 0.46) + 0.60 * _sm((u - 0.37) / 0.63))
                # Two-stage realistic vertical heave: chest climbs onto planted FL/FR (0..+8.2), then hips drive up (+8.2..+16)
                dy = 8.2 * _sm((u - 0.44) / 0.28) + 7.8 * _sm((u - 0.68) / 0.28)
                return dy, dz

            def pose_at(t):
                u = t / L
                ry, rz = root_at(t)
                # Uphill spine slope matches front-on-top / hind-on-bottom geometry (peaks -10.5 deg around u=0.64!)
                slope_env = _sm((u - 0.34) / 0.24) * (1.0 - _sm((u - 0.72) / 0.24))
                pitch_up = -10.5 * slope_env

                # Authentic lateral weight shift onto opposite supporting leg whenever any foot lifts!
                w_left_air  = max(_swing_weight(t, plans["fl"]), _swing_weight(t, plans["bl"]) * 0.75)
                w_right_air = max(_swing_weight(t, plans["fr"]), _swing_weight(t, plans["br"]) * 0.75)
                sway_x = 1.65 * (w_right_air - w_left_air)
                roll_z = 1.55 * (w_right_air - w_left_air)

                # Subtle 6-ton foot-plant settle cushion + slight uphill crouch so all 3 planted feet stay solidly grounded
                thud = max(_plant_thud(t, plans[k]) for k in ("fl", "fr", "bl", "br"))
                body_y = -1.45 - 0.65 * thud - 0.85 * slope_env

                p = {}
                p["body"]  = {"position": [round(sway_x, 3), round(body_y, 3), 0.0], "rotation": [round(pitch_up, 3), round(1.2 * (w_left_air - w_right_air), 3), round(roll_z, 3)]}
                p["chest"] = {"rotation": [round(pitch_up * 0.22, 3), round(-1.0 * (w_left_air - w_right_air), 3), round(roll_z * 0.4, 3)]}
                p["hips"]  = {"rotation": [round(-pitch_up * 0.25, 3), round(1.0 * (w_left_air - w_right_air), 3), round(-roll_z * 0.5, 3)]}
                # Neck & head counter-level cleanly so eyes stay calm and look ahead over the grass ledge!
                p["neck"]  = {"rotation": [round(-pitch_up * 0.48 - 2.0 * _pulse(u, 0.02, 0.35), 3), 0.0, round(-roll_z * 0.45, 3)]}
                p["head"]  = {"rotation": [round(-pitch_up * 0.52 + 1.5 * _pulse(u, 0.06, 0.36), 3), round(2.5 * math.sin(u * math.pi * 2.0) * _pulse(u, 0.05, 0.45), 3), round(-roll_z * 0.45, 3)]}
                p["jaw"]   = {"rotation": [1.0, 0.0, 0.0]}
                p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}

                # Natural balance ear flare peaking during the heavy uphill heave!
                ef = 16.0 * slope_env + 7.0 * _pulse(u, 0.12, 0.78)
                _set_ears(p, ef, -ef, 6.0 * slope_env, -6.0 * slope_env)

                # Graceful forward-reaching trunk terrain-probe: tip tucks gently first while base rises -> 0.0 px step brush!
                curl_k  = _sm(min(t / 0.16, (L - t) / 0.65)) if t < L - 0.02 else 0.0
                probe_k = _sm(min(max(0.0, t - 0.04) / 0.34, (L - t) / 0.72)) if t < L - 0.02 else 0.0
                reach_extra = _pulse(u, 0.08, 0.36)
                trx = [
                    (-28.0 - 6.0 * reach_extra) * probe_k,
                    (-24.0 - 4.0 * reach_extra) * probe_k,
                    (-15.0 - 2.0 * reach_extra) * probe_k,
                    (-2.0) * probe_k + 12.0 * (curl_k - probe_k),
                    (8.0) * probe_k + 24.0 * (curl_k - probe_k),
                    (16.0) * probe_k + 28.0 * (curl_k - probe_k),
                    (20.0) * probe_k + 28.0 * (curl_k - probe_k),
                ]
                trz = [2.2 * (w_right_air - w_left_air) * (i + 1) / 7.0 for i in range(7)]
                _set_trunk(p, trx, trz)
                _set_blink(p, _pulse(t, 2.35, 0.32), LS)
                _set_tail(p, 5.0 * probe_k, 6.5 * (w_left_air - w_right_air), 2.5 * probe_k, 9.0 * (w_left_air - w_right_air), 0.0, 11.0 * (w_left_air - w_right_air))

                mats = rig.body_world(p)
                for tag, plan in plans.items():
                    (wx, wy, wz), lift_f, _ = foot_at(t, plan, lift=13.5, reach=(tag in ("fl", "fr")))
                    toe = _step_roll_toe(t, plan, peak_deg=11.0)
                    rig.solve_leg(p, tag, [wx, wy - ry, wz - rz], toe, mats)
                return p
        else:
            # --- BABY CALF (0.42x): 2.90 s deliberate, eager 1-foot-at-a-time 1-block climb! ---
            L = 2.90
            steps = round(L * 20)
            ahead_px = 40.0  # full natural swing room for calf's trunk to rise above the 16 px ledge with 0.0 px brush!
            face_z = -ahead_px
            front_z = fl0[2]
            hind_z  = bl0[2]
            travel = round(hind_z - (face_z - 9.0), 2)

            plans = {
                "fl": [
                    (fl0[0], fl0[1], front_z, 0.0),
                    (0.06 * L, 0.25 * L, (fl0[0], fl0[1],     face_z + 8.5, 0.0)),
                    (0.32 * L, 0.54 * L, (fl0[0], fl0[1] + B, face_z - 7.0, 0.0)),
                    (0.68 * L, 0.86 * L, (fl0[0], fl0[1] + B, front_z - travel, 0.0)),
                ],
                "fr": [
                    (fr0[0], fr0[1], front_z, 0.0),
                    (0.19 * L, 0.37 * L, (fr0[0], fr0[1],     face_z + 8.0, 0.0)),
                    (0.48 * L, 0.68 * L, (fr0[0], fr0[1] + B, face_z - 9.5, 0.0)),
                    (0.80 * L, 0.95 * L, (fr0[0], fr0[1] + B, front_z - travel, 0.0)),
                ],
                "bl": [
                    (bl0[0], bl0[1], hind_z, 0.0),
                    (0.24 * L, 0.46 * L, (bl0[0], bl0[1],     face_z + 8.0, 0.0)),
                    (0.66 * L, 0.85 * L, (bl0[0], bl0[1] + B, hind_z - travel, 0.0)),
                ],
                "br": [
                    (br0[0], br0[1], hind_z, 0.0),
                    (0.38 * L, 0.58 * L, (br0[0], br0[1],     face_z + 8.5, 0.0)),
                    (0.78 * L, 0.96 * L, (br0[0], br0[1] + B, hind_z - travel, 0.0)),
                ],
            }

            def root_at(t):
                u = t / L
                dz = -travel * _sm(u)
                dy = B * _sm((u - 0.24) / 0.56)
                return dy, dz

            def pose_at(t):
                u = t / L
                ry, rz = root_at(t)
                slope_env = _sm((u - 0.24) / 0.24) * (1.0 - _sm((u - 0.72) / 0.24))
                pitch_up = -16.0 * slope_env
                w_l = max(_swing_weight(t, plans["fl"]), _swing_weight(t, plans["bl"]) * 0.7)
                w_r = max(_swing_weight(t, plans["fr"]), _swing_weight(t, plans["br"]) * 0.7)
                sway_x = 0.7 * (w_r - w_l)
                roll_z = 1.6 * (w_r - w_l)

                lift_k = _sm(min(t / 0.30, (L - t) / 0.45)) if t < L - 0.02 else 0.0
                # Calf tilts head & trunk up playfully to look over the 1-block ledge!
                head_up = -10.0 * _pulse(u, 0.02, 0.50)

                p = {}
                p["body"]  = {"position": [round(sway_x, 3), round(-0.75, 3), 0.0], "rotation": [round(pitch_up, 3), 0.0, round(roll_z, 3)]}
                p["chest"] = {"rotation": [round(pitch_up * 0.22, 3), 0.0, 0.0]}
                p["hips"]  = {"rotation": [round(-pitch_up * 0.20, 3), 0.0, 0.0]}
                p["neck"]  = {"rotation": [round(-pitch_up * 0.35 + head_up * 0.5, 3), 0.0, 0.0]}
                p["head"]  = {"rotation": [round(-pitch_up * 0.35 + head_up * 0.5, 3), 0.0, 0.0]}
                p["jaw"]   = {"rotation": [1.0, 0.0, 0.0]}
                p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
                ef = 22.0 * slope_env + 8.0 * _pulse(u, 0.10, 0.80)
                _set_ears(p, ef, -ef, 8.0 * slope_env, -8.0 * slope_env)
                trx = [
                    -36.0 * lift_k,
                    -30.0 * lift_k,
                    -22.0 * lift_k,
                    -10.0 * lift_k,
                    4.0 * lift_k,
                    14.0 * lift_k,
                    20.0 * lift_k,
                ]
                _set_trunk(p, trx)
                _set_blink(p, 0.0, LS)
                _set_tail(p, 8.0 * lift_k, 7.0 * (w_l - w_r), 4.0 * lift_k, 9.0 * (w_l - w_r), 0.0, 11.0 * (w_l - w_r))

                mats = rig.body_world(p)
                for tag, plan in plans.items():
                    (wx, wy, wz), lift_f, _ = foot_at(t, plan, lift=8.5, reach=(tag in ("fl", "fr")))
                    toe = _step_roll_toe(t, plan, peak_deg=10.0)
                    rig.solve_leg(p, tag, [wx, wy - ry, wz - rz], toe, mats)
                return p

        made = clip(L, pose_at, steps, loop="hold")
        _unwrap(made)
        rows = [(k / 20.0, *root_at(k / 20.0)) for k in range(steps + 1)]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    def make_step_down():
        B = 16.0
        if not is_calf:
            # --- ADULT BULL / COW / TUSKER: 3.80 s cautious, braced 1-foot-at-a-time descent! ---
            L = 3.80
            steps = round(L * 20)
            ahead_px = 38.0
            face_z = -ahead_px
            front_z = fl0[2]  # -20.4
            hind_z  = bl0[2]  # +21.8
            travel = round(hind_z - (face_z - 18.0), 2)  # 77.8 px -> 20.5 px/s = 1.28 b/s (deliberate downhill!)

            # STRICT 3-point support: FL steps down -> FR steps down -> BL steps down -> BR steps down!
            # NEVER both front feet or both hind feet airborne at the same time!
            plans = {
                "fl": [
                    (fl0[0], fl0[1], front_z, 0.0),
                    (0.06 * L, 0.25 * L, (fl0[0], fl0[1] - B, face_z - 14.0, 0.0)),  # FL reaches carefully DOWN!
                    (0.55 * L, 0.72 * L, (fl0[0], fl0[1] - B, front_z - travel, 0.0)),
                ],
                "fr": [
                    (fr0[0], fr0[1], front_z, 0.0),
                    (0.27 * L, 0.46 * L, (fr0[0], fr0[1] - B, face_z - 17.5, 0.0)),  # FR steps down AFTER FL plants!
                    (0.74 * L, 0.91 * L, (fr0[0], fr0[1] - B, front_z - travel, 0.0)),
                ],
                "bl": [
                    (bl0[0], bl0[1], hind_z, 0.0),
                    (0.14 * L, 0.32 * L, (bl0[0], bl0[1],     face_z + 19.0, 0.0)),  # BL steps up to upper ledge edge
                    (0.54 * L, 0.73 * L, (bl0[0], bl0[1] - B, hind_z - travel, 0.0)),  # BL steps down (while FR & BR planted!)
                ],
                "br": [
                    (br0[0], br0[1], hind_z, 0.0),
                    (0.35 * L, 0.52 * L, (br0[0], br0[1],     face_z + 20.0, 0.0)),  # BR braces at upper ledge edge
                    (0.75 * L, 0.95 * L, (br0[0], br0[1] - B, hind_z - travel, 0.0)),  # BR steps down AFTER BL lands!
                ],
            }

            def root_at(t):
                u = t / L
                dz = -travel * _sm(u)
                # Two-stage braced descent: front lowers cleanly onto FL/FR (0..-10.2), then hips lower smoothly (-10.2..-16)
                dy = -10.2 * _sm((u - 0.14) / 0.34) - 5.8 * _sm((u - 0.50) / 0.40)
                return dy, dz

            def pose_at(t):
                u = t / L
                ry, rz = root_at(t)
                # Smooth downhill spine slope (+11.2 deg peak while front is on -16 and hind is bracing on 0!)
                slope_env = _sm((u - 0.08) / 0.24) * (1.0 - _sm((u - 0.64) / 0.30))
                pitch_dn = 11.2 * slope_env

                w_left_air  = max(_swing_weight(t, plans["fl"]), _swing_weight(t, plans["bl"]) * 0.75)
                w_right_air = max(_swing_weight(t, plans["fr"]), _swing_weight(t, plans["br"]) * 0.75)
                sway_x = 1.60 * (w_right_air - w_left_air)
                roll_z = 1.50 * (w_right_air - w_left_air)

                thud = max(_plant_thud(t, plans[k]) for k in ("fl", "fr", "bl", "br"))
                body_y = -1.65 - 0.65 * thud - 1.15 * slope_env

                p = {}
                p["body"]  = {"position": [round(sway_x, 3), round(body_y, 3), 0.0], "rotation": [round(pitch_dn, 3), round(1.2 * (w_left_air - w_right_air), 3), round(roll_z, 3)]}
                p["chest"] = {"rotation": [round(pitch_dn * 0.20, 3), round(-1.0 * (w_left_air - w_right_air), 3), round(roll_z * 0.4, 3)]}
                p["hips"]  = {"rotation": [round(-pitch_dn * 0.24, 3), round(1.0 * (w_left_air - w_right_air), 3), round(-roll_z * 0.5, 3)]}
                # Elephant looks calmly down toward the lower ground as it tests the drop!
                p["neck"]  = {"rotation": [round(-pitch_dn * 0.42, 3), 0.0, round(-roll_z * 0.45, 3)]}
                p["head"]  = {"rotation": [round(-pitch_dn * 0.34 + 3.0 * _pulse(u, 0.04, 0.42), 3), round(2.0 * math.sin(u * math.pi * 2.0) * slope_env, 3), round(-roll_z * 0.45, 3)]}
                p["jaw"]   = {"rotation": [1.0, 0.0, 0.0]}
                p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}

                ef = 15.0 * slope_env + 6.0 * _pulse(u, 0.08, 0.80)
                _set_ears(p, ef, -ef, 5.5 * slope_env, -5.5 * slope_env)

                # Trunk reaches gently forward-down for balance & depth-checking (clears lower block safely!)
                bal_k = _sm(min(t / 0.45, (L - t) / 0.65)) if t < L - 0.02 else 0.0
                trx = [-16.0 * bal_k, -12.0 * bal_k, -6.0 * bal_k, 0.0, 6.0 * bal_k, 12.0 * bal_k, 16.0 * bal_k]
                trz = [2.2 * (w_right_air - w_left_air) * (i + 1) / 7.0 for i in range(7)]
                _set_trunk(p, trx, trz)
                _set_blink(p, _pulse(t, 2.10, 0.32), LS)
                _set_tail(p, -7.0 * bal_k, 6.0 * (w_left_air - w_right_air), -4.0 * bal_k, 8.5 * (w_left_air - w_right_air), 0.0, 10.5 * (w_left_air - w_right_air))

                mats = rig.body_world(p)
                for tag, plan in plans.items():
                    (wx, wy, wz), lift_f, _ = foot_at(t, plan, lift=11.0, reach=(tag in ("bl", "br")))
                    toe = _step_roll_toe(t, plan, peak_deg=10.0)
                    rig.solve_leg(p, tag, [wx, wy - ry, wz - rz], toe, mats)
                return p
        else:
            # --- BABY CALF (0.42x): 2.60 s cautious 1-foot-at-a-time 1-block descent! ---
            # Exact reach window: dy = -10.5 + body_y = -2.0 + pitch_dn = +18 deg puts front shoulders at -15.5 (0 px hang on -16)
            # and rear hips at -9.5 (clean 9 px crouch on 0, 0 flip), with compact lift=2.0 so swinging knees never over-fold!
            L = 2.60
            steps = round(L * 20)
            ahead_px = 17.5
            face_z = -ahead_px
            front_z = fl0[2]
            hind_z  = bl0[2]
            travel = round(hind_z - (face_z - 9.5), 2)

            plans = {
                "fl": [
                    (fl0[0], fl0[1], front_z, 0.0),
                    (0.04 * L, 0.22 * L, (fl0[0], fl0[1] - B, face_z - 7.5, 0.0)),
                    (0.51 * L, 0.71 * L, (fl0[0], fl0[1] - B, front_z - travel, 0.0)),
                ],
                "fr": [
                    (fr0[0], fr0[1], front_z, 0.0),
                    (0.20 * L, 0.42 * L, (fr0[0], fr0[1] - B, face_z - 9.0, 0.0)),
                    (0.73 * L, 0.92 * L, (fr0[0], fr0[1] - B, front_z - travel, 0.0)),
                ],
                "bl": [
                    (bl0[0], bl0[1], hind_z, 0.0),
                    (0.14 * L, 0.34 * L, (bl0[0], bl0[1],     face_z + 6.0, 0.0)),
                    (0.47 * L, 0.68 * L, (bl0[0], bl0[1] - B, hind_z - travel, 0.0)),
                ],
                "br": [
                    (br0[0], br0[1], hind_z, 0.0),
                    (0.32 * L, 0.48 * L, (br0[0], br0[1],     face_z + 6.5, 0.0)),
                    (0.64 * L, 0.86 * L, (br0[0], br0[1] - B, hind_z - travel, 0.0)),
                ],
            }

            def root_at(t):
                u = t / L
                dz = -travel * _sm(u)
                # Two-stage drop synced to FR lift (u=0.20) so FR descends smoothly with front shoulders (no crunch!):
                dy = -10.5 * _sm((u - 0.16) / 0.30) - 5.5 * _sm((u - 0.56) / 0.34)
                return dy, dz

            def pose_at(t):
                u = t / L
                ry, rz = root_at(t)
                slope_env = _sm((u - 0.06) / 0.24) * (1.0 - _sm((u - 0.58) / 0.32))
                pitch_dn = 18.0 * slope_env
                w_l = max(_swing_weight(t, plans["fl"]), _swing_weight(t, plans["bl"]) * 0.7)
                w_r = max(_swing_weight(t, plans["fr"]), _swing_weight(t, plans["br"]) * 0.7)
                sway_x = 0.60 * (w_r - w_l)
                roll_z = 1.40 * (w_r - w_l)

                p = {}
                p["body"]  = {"position": [round(sway_x, 3), round(-1.10 - 1.05 * slope_env, 3), 0.0], "rotation": [round(pitch_dn, 3), 0.0, round(roll_z, 3)]}
                p["chest"] = {"rotation": [round(pitch_dn * 0.18, 3), 0.0, 0.0]}
                p["hips"]  = {"rotation": [round(-pitch_dn * 0.16, 3), 0.0, 0.0]}
                p["neck"]  = {"rotation": [round(-pitch_dn * 0.40, 3), 0.0, 0.0]}
                p["head"]  = {"rotation": [round(-pitch_dn * 0.42, 3), 0.0, 0.0]}
                p["jaw"]   = {"rotation": [1.0, 0.0, 0.0]}
                p["tongue"] = {"rotation": [0.0, 0.0, 0.0]}
                ef = 20.0 * slope_env + 6.0 * _pulse(u, 0.08, 0.80)
                _set_ears(p, ef, -ef, 6.0 * slope_env, -6.0 * slope_env)
                bal_k = _sm(min(t / 0.30, (L - t) / 0.45)) if t < L - 0.02 else 0.0
                trx = [-24.0 * bal_k, -20.0 * bal_k, -12.0 * bal_k, -4.0 * bal_k, 6.0 * bal_k, 12.0 * bal_k, 16.0 * bal_k]
                _set_trunk(p, trx)
                _set_blink(p, 0.0, LS)
                _set_tail(p, -34.0 * bal_k, 6.0 * (w_l - w_r), -18.0 * bal_k, 8.0 * (w_l - w_r), -6.0 * bal_k, 10.0 * (w_l - w_r))

                mats = rig.body_world(p)
                for tag, plan in plans.items():
                    (wx, wy, wz), lift_f, _ = foot_at(t, plan, lift=2.0, reach=False)
                    toe = _step_roll_toe(t, plan, peak_deg=8.0)
                    rig.solve_leg(p, tag, [wx, wy - ry, wz - rz], toe, mats)
                return p

        made = clip(L, pose_at, steps, loop="hold")
        _unwrap(made)
        rows = [(k / 20.0, *root_at(k / 20.0)) for k in range(steps + 1)]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {-B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    # Assemble all 20 clips!
    walk_c, walk_v = make_walk()
    chg_c, chg_v   = make_charge()
    su_c, su_ahead = make_step_up()
    sd_c, sd_ahead = make_step_down()

    all_clips = {
        "idle":           make_idle(),
        "ear_fan":        make_ear_fan(),
        "mood_alert":     make_mood_alert(),
        "walk":           walk_c,
        "charge":         chg_c,
        "feed_ground":    make_feed_ground(),
        "browse_high":    make_browse_high(),
        "drink":          make_drink(),
        "trumpet":        make_trumpet(),
        "dust_bath":      make_dust_bath(),
        "threat_flare":   make_threat_flare(),
        "tusk_gore":      make_tusk_gore(),
        "tree_shove":     make_tree_shove(),
        "rest_down":      make_rest_down(),
        "rest":           make_rest(),
        "rest_up":        make_rest_up(),
        "death":          make_death(),
        "death_down":     make_death_down(),
        "step_up_1000":   su_c,
        "step_down_1000": sd_c,
    }
    meta = {
        "walks": {
            "walk": round(walk_v, 3),
            "charge": round(chg_v, 3),
        },
        "step_up_ahead": su_ahead,
        "step_down_ahead": sd_ahead,
    }
    return all_clips, meta


def carcass_clip(all_clips):
    """Static grounded carcass pose from the final frame of `death`."""
    death = all_clips["death"]
    out_bones = {}
    for bn, chans in death["bones"].items():
        bc = {}
        for cname, keys in chans.items():
            last_k = max(keys.keys(), key=float)
            bc[cname] = {"0": list(keys[last_k])}
        out_bones[bn] = bc
    return {"carcass": {"animation_length": 1.0, "loop": True, "bones": out_bones}}
