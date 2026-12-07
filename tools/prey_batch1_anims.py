"""Prey Insects Batch 1 — Stage 4 Animation Suites, Exact 6-Leg Radial IK, BlockMoves & Game Export.

Builds & exports all 3 Batch 1 small savanna prey insects (antcolonies, savanna mod, 'six_legged'):
  1. Armored Ground Cricket (antcolonies:armored_ground_cricket, MODEL_SCALE=0.160, 8 clips + 2 BlockMoves)
  2. Picasso Shield Bug     (antcolonies:picasso_shield_bug,     MODEL_SCALE=0.125, 8 clips + 2 BlockMoves + 8 Shared-Geo Coats!)
  3. African Sun Beetle     (antcolonies:sun_beetle,             MODEL_SCALE=0.145, 10 clips + 2 BlockMoves, incl. Cetoniid Buzz Flight!)

Kinematic guarantees (verified offline by tools/clip_check.py --switches --fresh):
  - Exact analytical 3-bone radial-plane IK on all 6 walking legs (0.00 px foot slide, y=0.000 grounding)
  - Body-local climbing IK for true 1-block vertical wall climbs (`step_up_1000` & `step_down_1000`)
  - Continuous Euler angle unwrapping -> 0 blend flips / 0 switch flags across every state transition!
  - All geo exported through model_parts.write_assets(..., faces=True) -> exact GeckoLib game_faces!

Run:
    python tools/prey_batch1_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import armored_ground_cricket_models as cricket_mod
import picasso_shield_bug_models as picasso_mod
import sun_beetle_models as sun_mod
from model_parts import (
    clip as build_clip, animations, geo, write_assets, paint_faces, png,
    block_moves, write_block_moves,
    euler, rot, turn_x, turn_y, turn_z, mat_mul, mat_vec, transpose, vadd, vsub,
)
from motion_kit import ease, pulse, spline

LEG_KEYS = ("l1", "r1", "l2", "r2", "l3", "r3")

# Authentic insect alternating tripod gait phases (L1+R2+L3 vs R1+L2+R3, tiny organic wave!)
TRIPOD_PHASE = {
    "l1": 0.00, "r2": 0.03, "l3": 0.06,
    "r1": 0.50, "l2": 0.53, "r3": 0.56,
}


def _wrap_near(deg, ref):
    while deg - ref > 180.0:
        deg -= 360.0
    while deg - ref < -180.0:
        deg += 360.0
    return deg


def _unwrap_clip_rotations(clip_data):
    """Ensures sequential keyframes on every bone never wrap across +-180 deg."""
    for bdata in clip_data.get("bones", {}).values():
        rmap = bdata.get("rotation")
        if not rmap:
            continue
        ts = sorted(rmap.keys(), key=float)
        prev = None
        for tk in ts:
            cur = rmap[tk]
            if prev is not None:
                cur = [round(_wrap_near(cur[i], prev[i]), 3) for i in range(3)]
                rmap[tk] = cur
            prev = cur


# =============================================================================
# SHARED 6-LEG INSECT RIG EXTRACTOR & ANALYTICAL IK SOLVER
# =============================================================================
class SixLegRig:
    """Extracts exact rest pivots, rotations, segment lengths & grounded foot positions from any 6-leg model."""

    def __init__(self, bones):
        self.bones = bones
        self.by = {b["name"]: b for b in bones}
        self.body_piv = list(self.by["body"]["pivot"])
        self.all_anim_bones = [b["name"] for b in bones if b["name"] != "root"]
        self.legs = {}

        for key in LEG_KEYS:
            s = 1 if key[0] == "l" else -1
            idx = int(key[1])
            nf, nt, nm = f"leg_{key}_femur", f"leg_{key}_tibia", f"leg_{key}_tarsus"
            bf, bt, bm = self.by[nf], self.by[nt], self.by[nm]
            pf, pt, pm = bf["pivot"], bt["pivot"], bm["pivot"]
            rf = list(bf.get("rotation", [0.0, 0.0, 0.0]))
            rt = list(bt.get("rotation", [0.0, 0.0, 0.0]))
            rm = list(bm.get("rotation", [0.0, 0.0, 0.0]))

            L1 = abs(pt[0] - pf[0])
            L2 = abs(pm[0] - pt[0])
            # Final tarsus pad cube is the last cube in leg_*_tarsus
            pad_c = bm["cubes"][-1]
            o, sz = pad_c["origin"], pad_c["size"]
            u_end = (o[0] + sz[0]) if s > 0 else o[0]
            L3 = abs(u_end - pm[0])
            pad_ry = pf[1] - o[1]

            M1 = euler(rf)
            M2 = mat_mul(M1, euler(rt))
            M3 = mat_mul(M2, euler(rm))
            p_t_w = vadd(pf, mat_vec(M1, vsub(pt, pf)))
            p_m_w = vadd(p_t_w, mat_vec(M2, vsub(pm, pt)))
            tip_w = vadd(p_m_w, mat_vec(M3, [s * L3, 0.0, 0.0]))

            a1_0 = math.degrees(math.asin(max(-1.0, min(1.0, (p_t_w[1] - pf[1]) / L1))))
            a2_0 = math.degrees(math.asin(max(-1.0, min(1.0, (p_m_w[1] - p_t_w[1]) / L2))))
            a3_0 = math.degrees(math.asin(max(-1.0, min(1.0, (tip_w[1] - p_m_w[1]) / L3))))
            psi_0 = math.degrees(math.atan2(-(tip_w[2] - pf[2]), s * (tip_w[0] - pf[0])))

            self.legs[key] = {
                "s": s, "idx": idx,
                "names": (nf, nt, nm),
                "hip": list(pf),
                "hip_rel": vsub(pf, self.body_piv),
                "rest": (rf, rt, rm),
                "L": (L1, L2, L3),
                "pad_ry": pad_ry,
                "foot0": [tip_w[0], 0.0, tip_w[2]],
                "a0": (a1_0, a2_0, a3_0),
                "psi0": psi_0,
            }

    def empty_pose(self):
        p = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        }
        for bn in self.all_anim_bones:
            if bn not in p:
                p[bn] = {"rotation": [0.0, 0.0, 0.0]}
        return p

    def body_world(self, pose):
        r_pos = pose["root"]["position"]
        r_rot = pose["root"]["rotation"]
        b_pos = pose["body"]["position"]
        b_rot = pose["body"]["rotation"]
        M_r = euler(r_rot)
        M_b = mat_mul(M_r, euler(b_rot))
        bp = vadd(self.body_piv, b_pos)
        bw = vadd(r_pos, mat_vec(M_r, bp))
        return bw, M_b

    def solve_leg_ik(self, pose, key, target_foot_w, a3_bias=0.0):
        """Exact 3-bone analytical radial-plane IK landing tarsus bottom at target_foot_w."""
        leg = self.legs[key]
        s = leg["s"]
        nf, nt, nm = leg["names"]
        rf0, rt0, rm0 = leg["rest"]
        L1, L2, L3 = leg["L"]
        pad_ry = leg["pad_ry"]

        bw, M_b = self.body_world(pose)
        H_w = vadd(bw, mat_vec(M_b, leg["hip_rel"]))

        dx = target_foot_w[0] - H_w[0]
        dz = target_foot_w[2] - H_w[2]
        R = max(1.8, math.hypot(dx, dz))
        psi_w = math.degrees(math.atan2(-dz, s * dx))

        a3 = max(-84.0, min(-28.0, leg["a0"][2] + a3_bias))
        y3 = target_foot_w[1] + pad_ry * math.cos(math.radians(abs(a3)))
        r2 = R - L3 * math.cos(math.radians(a3))
        y2 = y3 - L3 * math.sin(math.radians(a3))

        dr = r2
        dy = y2 - H_w[1]
        d = math.hypot(dr, dy)
        max_reach = (L1 + L2) * 0.992
        min_reach = abs(L1 - L2) + 0.30
        if d > max_reach:
            sc = max_reach / d
            dr *= sc
            dy *= sc
            d = max_reach
        elif d < min_reach:
            sc = min_reach / max(d, 0.01)
            dr *= sc
            dy *= sc
            d = min_reach

        cos_alpha = max(-1.0, min(1.0, (L1 * L1 + d * d - L2 * L2) / (2.0 * L1 * d)))
        alpha = math.degrees(math.acos(cos_alpha))
        base_ang = math.degrees(math.atan2(dy, dr))
        a1 = base_ang + alpha

        r1 = L1 * math.cos(math.radians(a1))
        y1 = H_w[1] + L1 * math.sin(math.radians(a1))
        a2 = math.degrees(math.atan2(y2 - y1, r2 - r1))

        M1_w = mat_mul(turn_y(s * psi_w), turn_z(s * a1))
        M1_loc = mat_mul(transpose(M_b), M1_w)
        r1_tot = rot(M1_loc)
        r1_del = [_wrap_near(r1_tot[i], rf0[i]) - rf0[i] for i in range(3)]
        r2_del = [0.0, 0.0, _wrap_near(-s * (a2 - a1), rt0[2]) - rt0[2]]
        r3_del = [0.0, 0.0, _wrap_near(-s * (a3 - a2), rm0[2]) - rm0[2]]

        pose[nf]["rotation"] = r1_del
        pose[nt]["rotation"] = r2_del
        pose[nm]["rotation"] = r3_del

    def solve_leg_ik_climb(self, pose, key, target_surf_rel, normal_w=(0.0, 1.0, 0.0), a3_bias=0.0):
        """Body-local 3-bone IK for vertical wall climbing at any pitch (-90 to +90 deg)."""
        leg = self.legs[key]
        s = leg["s"]
        nf, nt, nm = leg["names"]
        rf0, rt0, rm0 = leg["rest"]
        L1, L2, L3 = leg["L"]
        pad_ry = leg["pad_ry"]

        bw, M_b = self.body_world(pose)
        a3 = max(-84.0, min(-24.0, leg["a0"][2] + a3_bias))
        off_n = pad_ry * math.cos(math.radians(abs(a3))) + 0.08
        tip_rel = [
            target_surf_rel[0] + normal_w[0] * off_n,
            target_surf_rel[1] + normal_w[1] * off_n,
            target_surf_rel[2] + normal_w[2] * off_n,
        ]
        rel_b = mat_vec(transpose(M_b), vsub(tip_rel, bw))
        H_b = leg["hip_rel"]

        dx = rel_b[0] - H_b[0]
        dy_loc = rel_b[1] - H_b[1]
        dz = rel_b[2] - H_b[2]
        R = max(1.8, math.hypot(dx, dz))
        psi_b = math.degrees(math.atan2(-dz, s * dx))

        r2 = R - L3 * math.cos(math.radians(a3))
        y2 = dy_loc - L3 * math.sin(math.radians(a3))

        dr, dy = r2, y2
        d = math.hypot(dr, dy)
        max_reach = (L1 + L2) * 0.992
        min_reach = abs(L1 - L2) + 0.30
        if d > max_reach:
            sc = max_reach / d
            dr *= sc
            dy *= sc
            d = max_reach
        elif d < min_reach:
            sc = min_reach / max(d, 0.01)
            dr *= sc
            dy *= sc
            d = min_reach

        cos_alpha = max(-1.0, min(1.0, (L1 * L1 + d * d - L2 * L2) / (2.0 * L1 * d)))
        alpha = math.degrees(math.acos(cos_alpha))
        base_ang = math.degrees(math.atan2(dy, dr))
        a1 = base_ang + alpha

        r1 = L1 * math.cos(math.radians(a1))
        y1 = L1 * math.sin(math.radians(a1))
        a2 = math.degrees(math.atan2(y2 - y1, r2 - r1))

        M1_loc = mat_mul(turn_y(s * psi_b), turn_z(s * a1))
        r1_tot = rot(M1_loc)
        pose[nf]["rotation"] = [_wrap_near(r1_tot[i], rf0[i]) - rf0[i] for i in range(3)]
        pose[nt]["rotation"] = [0.0, 0.0, _wrap_near(-s * (a2 - a1), rt0[2]) - rt0[2]]
        pose[nm]["rotation"] = [0.0, 0.0, _wrap_near(-s * (a3 - a2), rm0[2]) - rm0[2]]

    def set_leg_fk(self, pose, key, psi_delta, a1_delta, a2_delta, a3_delta, body_comp=False):
        leg = self.legs[key]
        s = leg["s"]
        nf, nt, nm = leg["names"]
        rf0, rt0, rm0 = leg["rest"]
        a1 = leg["a0"][0] + a1_delta
        a2 = leg["a0"][1] + a2_delta
        a3 = leg["a0"][2] + a3_delta
        psi = leg["psi0"] + psi_delta
        M1 = mat_mul(turn_y(s * psi), turn_z(s * a1))
        if body_comp:
            _, M_b = self.body_world(pose)
            M1 = mat_mul(transpose(M_b), M1)
        r1_tot = rot(M1)
        pose[nf]["rotation"] = [_wrap_near(r1_tot[i], rf0[i]) - rf0[i] for i in range(3)]
        pose[nt]["rotation"] = [0.0, 0.0, _wrap_near(-s * (a2 - a1), rt0[2]) - rt0[2]]
        pose[nm]["rotation"] = [0.0, 0.0, _wrap_near(-s * (a3 - a2), rm0[2]) - rm0[2]]

    def pin_all_legs(self, pose, offsets=None, a3_biases=None):
        for key in LEG_KEYS:
            f0 = list(self.legs[key]["foot0"])
            if offsets and key in offsets:
                off = offsets[key]
                f0 = [f0[0] + off[0], f0[1] + off[1], f0[2] + off[2]]
            ab = a3_biases.get(key, 0.0) if a3_biases else 0.0
            self.solve_leg_ik(pose, key, f0, a3_bias=ab)

    def solve_tripod_gait(self, pose, t, L, speed_px, duty=0.58, lift_h=2.0, x_flare=0.0):
        """Zero-slide alternating tripod gait (planted feet translate at exact +speed_px px/s)."""
        stride_z = speed_px * L * duty
        for key in LEG_KEYS:
            f0 = self.legs[key]["foot0"]
            s = self.legs[key]["s"]
            u = ((t / L) + TRIPOD_PHASE[key]) % 1.0
            if u < duty:
                st = u / duty
                dz = -0.5 * stride_z + stride_z * st
                dy = 0.0
                dx = 0.0
                a3_b = 0.0
            else:
                sw = (u - duty) / (1.0 - duty)
                dz = 0.5 * stride_z - stride_z * ease(sw)
                arc = math.sin(math.pi * sw)
                dy = lift_h * (arc ** 1.05)
                dx = s * x_flare * arc
                a3_b = 12.0 * arc
            self.solve_leg_ik(pose, key, [f0[0] + dx, dy, f0[2] + dz], a3_bias=a3_b)


# =============================================================================
# SHARED VERTICAL 1-BLOCK INSECT WALL CLIMB BUILDER (step_up_1000 / step_down_1000)
# =============================================================================
def _plan_insect_steps(s_start, s_end, s_body_fn, foot_z0, phase, L, n_steps, corners):
    """Schedules n_steps discrete tripod footholds along a 1D surface path s, avoiding sharp block corners."""
    t_margin = 0.08
    usable = L - 2.0 * t_margin
    step_dt = usable / n_steps
    swing_dur = step_dt * 0.56
    t_lifts = []
    for k in range(n_steps):
        tc = t_margin + (k + 0.5 + (phase - 0.25) * 0.58) * step_dt
        tl = max(0.04, tc - 0.5 * swing_dur)
        td = min(L - 0.04, tl + swing_dur)
        if t_lifts and tl < t_lifts[-1][1] + 0.025:
            tl = t_lifts[-1][1] + 0.025
            td = min(L - 0.04, tl + swing_dur)
        if td > tl + 0.03:
            t_lifts.append((tl, td))

    s_holds = [s_start]
    n = len(t_lifts)
    for i in range(n - 1):
        t_mid = 0.5 * (t_lifts[i][1] + t_lifts[i + 1][0])
        s_target = s_body_fn(t_mid) - foot_z0
        for c_lo, c_hi in corners:
            if c_lo < s_target < c_hi:
                s_target = c_lo if (s_target - c_lo) < (c_hi - s_target) else c_hi
        s_target = max(s_holds[-1] + 1.5, min(s_end - 1.5, s_target))
        s_holds.append(s_target)
    s_holds.append(s_end)
    return t_lifts, s_holds


def _eval_insect_step(t, t_lifts, s_holds):
    n = len(t_lifts)
    for i, (tl, td) in enumerate(t_lifts):
        if t < tl:
            return s_holds[i], 0.0, s_holds[i], s_holds[i]
        if t <= td:
            u = (t - tl) / max(1e-6, td - tl)
            s_val = s_holds[i] + (s_holds[i + 1] - s_holds[i]) * ease(u)
            return s_val, u, s_holds[i], s_holds[i + 1]
    return s_holds[n], 0.0, s_holds[n], s_holds[n]


def make_insect_step_up(rig, model_scale, ahead_px, dz_end, L, steps, n_leg_steps, wall_clear, lip_clear, extra_pose_fn=None, x_wide=1.19):
    """Generic 1-block vertical crawl UP a 16/model_scale px block wall for any small 6-legged insect!"""
    B = 16.0 / model_scale
    face = -ahead_px
    bpz = rig.body_piv[2]
    # Wall is at z = face, y in [0, B]. Keep body_piv cleanly wall_clear px off the wall!
    dz_wall = (face + wall_clear) - bpz

    dy_keys = (
        (0.00,       0.0),
        (L * 0.10,   2.2),
        (L * 0.20,   B * 0.14),
        (L * 0.36,   B * 0.36),
        (L * 0.56,   B * 0.64),
        (L * 0.74,   B * 0.88),
        (L * 0.84,   B + lip_clear * 0.45),
        (L * 0.92,   B + 0.5),
        (L,          B),
    )
    dz_keys = (
        (0.00,       0.0),
        (L * 0.10,   dz_wall * 0.45),
        (L * 0.20,   dz_wall * 0.92),
        (L * 0.36,   dz_wall),
        (L * 0.56,   dz_wall),
        (L * 0.74,   dz_wall - 0.5),
        (L * 0.84,   (face - lip_clear * 0.25) - bpz),
        (L * 0.92,   dz_end * 0.85),
        (L,          dz_end),
    )
    pitch_keys = (
        (0.00,       0.0),
        (L * 0.10, -28.0),
        (L * 0.20, -66.0),
        (L * 0.32, -84.0),
        (L * 0.70, -84.0),
        (L * 0.80, -56.0),
        (L * 0.90, -16.0),
        (L,          0.0),
    )

    s_start_body = face
    s_end_body = B + (-dz_end - ahead_px)
    s_body_keys = (
        (0.00,       s_start_body),
        (L * 0.10,   s_start_body * 0.55),
        (L * 0.20,   B * 0.10),
        (L * 0.36,   B * 0.34),
        (L * 0.56,   B * 0.62),
        (L * 0.74,   B * 0.88),
        (L * 0.84,   B + 3.5),
        (L * 0.92,   B + (s_end_body - B) * 0.72),
        (L,          s_end_body),
    )

    def surf_up(s):
        if s <= 0.0:
            return 0.0, face - s, (0.0, 1.0, 0.0)
        if s < B:
            return s, face, (0.0, 0.0, 1.0)
        return B, face - (s - B), (0.0, 1.0, 0.0)

    def smooth_normal_up(s):
        if s <= -3.0:
            return (0.0, 1.0, 0.0)
        if s < 3.0:
            u = (s + 3.0) / 6.0
            ang = u * (math.pi * 0.5)
            return (0.0, math.cos(ang), math.sin(ang))
        if s <= B - 4.0:
            return (0.0, 0.0, 1.0)
        if s < B + 4.0:
            u = (s - (B - 4.0)) / 8.0
            ang = (1.0 - u) * (math.pi * 0.5)
            return (0.0, math.cos(ang), math.sin(ang))
        return (0.0, 1.0, 0.0)

    s_body_fn = lambda tt: spline(tt, s_body_keys)
    corners = [(-1.0, 3.8), (B - 3.2, B + 3.2)]
    leg_plans = {}
    for key in LEG_KEYS:
        f0 = rig.legs[key]["foot0"]
        s0 = face - f0[2]
        s1 = B + (face - (dz_end + f0[2]))
        leg_plans[key] = _plan_insect_steps(s0, s1, s_body_fn, f0[2], TRIPOD_PHASE[key], L, n_leg_steps, corners)

    path = []

    def at(t):
        dy = spline(t, dy_keys)
        dz = spline(t, dz_keys)
        pitch = spline(t, pitch_keys)
        env = math.sin(math.pi * max(0.0, min(1.0, t / L)))
        w = math.sin(2.0 * math.pi * (n_leg_steps * 0.5) * (t / L))

        p = rig.empty_pose()
        p["body"]["position"] = [0.16 * w * env, 0.0, 0.0]
        p["body"]["rotation"] = [pitch, 1.0 * w * env, 1.2 * w * env]
        if extra_pose_fn:
            extra_pose_fn(p, t, L, env, w, is_up=True)

        for key in LEG_KEYS:
            f0 = rig.legs[key]["foot0"]
            t_lifts, s_holds = leg_plans[key]
            s_val, lift_u, s_prev, s_next = _eval_insect_step(t, t_lifts, s_holds)
            fy, fz, n_surf = surf_up(s_val)

            if lift_u > 0.0:
                over_lip = (s_prev < B and s_next >= B)
                over_in = (s_prev <= 0.0 and s_next > 0.0)
                if over_in:
                    y0, z0, _ = surf_up(s_prev)
                    y1, z1, _ = surf_up(s_next)
                    eu = ease(lift_u)
                    fy = y0 + (y1 - y0) * eu + 2.2 * math.sin(math.pi * lift_u)
                    fz = z0 + (z1 - z0) * eu + 2.2 * math.sin(math.pi * lift_u)
                    n_use = (0.0, 0.707, 0.707)
                else:
                    n_use = smooth_normal_up(s_val)
                    lift_h = 2.6 if over_lip else 1.8
                    arc = lift_h * (math.sin(math.pi * lift_u) ** 1.05)
                    fy += n_use[1] * arc
                    fz += n_use[2] * arc
                a3_b = 10.0 * math.sin(math.pi * lift_u)
            else:
                n_use = n_surf
                if 0.0 < s_val < B:
                    fz += 0.55
                elif s_val >= B:
                    fy += 0.12
                a3_b = 0.0

            wide_env = pulse(t / L, 0.02, 0.05, 0.86, 0.05)
            fx = f0[0] * (1.0 + (x_wide - 1.0) * wide_env)
            rig.solve_leg_ik_climb(p, key, [fx, fy - dy, fz - dz], normal_w=n_use, a3_bias=a3_b)

        path.append((t, dy, dz))
        return p

    made = build_clip(L, at, steps, loop="hold")
    _unwrap_clip_rotations(made)
    path = path[-(steps + 1):]
    made["timeline"] = {
        "0": f"step {face:g} {B:.4f}",
        "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in path),
    }
    return made


def make_insect_step_down(rig, model_scale, ahead_px, dz_end, L, steps, n_leg_steps, wall_clear, lip_clear, extra_pose_fn=None, x_wide=1.19):
    """Generic 1-block head-first vertical crawl DOWN a 16/model_scale px drop wall for any small 6-legged insect!"""
    B = 16.0 / model_scale
    edge = -ahead_px
    bpz = rig.body_piv[2]
    dz_wall = (edge - wall_clear) - bpz

    dy_keys = (
        (0.00,       0.0),
        (L * 0.10,   0.4),
        (L * 0.22,  -B * 0.10),
        (L * 0.40,  -B * 0.36),
        (L * 0.60,  -B * 0.66),
        (L * 0.78,  -B * 0.90),
        (L * 0.88,  -B + 1.8),
        (L * 0.95,  -B + 0.3),
        (L,         -B),
    )
    dz_keys = (
        (0.00,       0.0),
        (L * 0.10,   (edge + lip_clear * 0.35) - bpz),
        (L * 0.22,   dz_wall + 1.2),
        (L * 0.40,   dz_wall),
        (L * 0.60,   dz_wall),
        (L * 0.78,   dz_wall - 1.2),
        (L * 0.88,   dz_end * 0.80),
        (L * 0.95,   dz_end * 0.94),
        (L,          dz_end),
    )
    pitch_keys = (
        (0.00,       0.0),
        (L * 0.12,  26.0),
        (L * 0.24,  66.0),
        (L * 0.36,  82.0),
        (L * 0.72,  82.0),
        (L * 0.84,  48.0),
        (L * 0.93,  12.0),
        (L,          0.0),
    )

    s_start_body = edge
    s_end_body = B + (-dz_end - ahead_px)
    s_body_keys = (
        (0.00,       s_start_body),
        (L * 0.10,   s_start_body * 0.45),
        (L * 0.22,   B * 0.10),
        (L * 0.40,   B * 0.36),
        (L * 0.60,   B * 0.66),
        (L * 0.78,   B * 0.90),
        (L * 0.88,   B + (s_end_body - B) * 0.55),
        (L * 0.95,   B + (s_end_body - B) * 0.85),
        (L,          s_end_body),
    )

    def surf_down(s):
        if s <= 0.0:
            return 0.0, edge - s, (0.0, 1.0, 0.0)
        if s < B:
            return -s, edge, (0.0, 0.0, -1.0)
        return -B, edge - (s - B), (0.0, 1.0, 0.0)

    def smooth_normal_down(s):
        if s <= -3.5:
            return (0.0, 1.0, 0.0)
        if s < 3.5:
            u = (s + 3.5) / 7.0
            ang = u * (math.pi * 0.5)
            return (0.0, math.cos(ang), -math.sin(ang))
        if s <= B - 3.5:
            return (0.0, 0.0, -1.0)
        if s < B + 3.5:
            u = (s - (B - 3.5)) / 7.0
            ang = (1.0 - u) * (math.pi * 0.5)
            return (0.0, math.cos(ang), -math.sin(ang))
        return (0.0, 1.0, 0.0)

    s_body_fn = lambda tt: spline(tt, s_body_keys)
    corners = [(-3.0, 3.0), (B - 3.2, B + 1.2)]
    leg_plans = {}
    for key in LEG_KEYS:
        f0 = rig.legs[key]["foot0"]
        s0 = edge - f0[2]
        s1 = B + (edge - (dz_end + f0[2]))
        leg_plans[key] = _plan_insect_steps(s0, s1, s_body_fn, f0[2], TRIPOD_PHASE[key], L, n_leg_steps, corners)

    path = []

    def at(t):
        dy = spline(t, dy_keys)
        dz = spline(t, dz_keys)
        pitch = spline(t, pitch_keys)
        env = math.sin(math.pi * max(0.0, min(1.0, t / L)))
        w = math.sin(2.0 * math.pi * (n_leg_steps * 0.5) * (t / L))

        p = rig.empty_pose()
        p["body"]["position"] = [0.16 * w * env, 0.0, 0.0]
        p["body"]["rotation"] = [pitch, 1.0 * w * env, 1.2 * w * env]
        if extra_pose_fn:
            extra_pose_fn(p, t, L, env, w, is_up=False)

        for key in LEG_KEYS:
            f0 = rig.legs[key]["foot0"]
            t_lifts, s_holds = leg_plans[key]
            s_val, lift_u, s_prev, s_next = _eval_insect_step(t, t_lifts, s_holds)
            fy, fz, n_surf = surf_down(s_val)

            if lift_u > 0.0:
                over_lip = (s_prev <= 0.0 and s_next > 0.0)
                over_in = (s_prev < B and s_next >= B)
                if over_in:
                    y0, z0, _ = surf_down(s_prev)
                    y1, z1, _ = surf_down(s_next)
                    eu = ease(lift_u)
                    fy = y0 + (y1 - y0) * eu + 2.2 * math.sin(math.pi * lift_u)
                    fz = z0 + (z1 - z0) * eu - 2.2 * math.sin(math.pi * lift_u)
                    n_use = (0.0, 0.707, -0.707)
                else:
                    n_use = smooth_normal_down(s_val)
                    lift_h = 3.8 if over_lip else 2.1
                    arc = lift_h * (math.sin(math.pi * lift_u) ** 1.05)
                    fy += n_use[1] * arc
                    fz += n_use[2] * arc
                a3_b = 10.0 * math.sin(math.pi * lift_u)
            else:
                n_use = n_surf
                if 0.0 < s_val < B:
                    fz -= 0.55
                elif s_val >= B:
                    fy += 0.12
                a3_b = 0.0

            wide_env = pulse(t / L, 0.02, 0.05, 0.86, 0.05)
            fx = f0[0] * (1.0 + (x_wide - 1.0) * wide_env)
            rig.solve_leg_ik_climb(p, key, [fx, fy - dy, fz - dz], normal_w=n_use, a3_bias=a3_b)

        path.append((t, dy, dz))
        return p

    made = build_clip(L, at, steps, loop="hold")
    _unwrap_clip_rotations(made)
    path = path[-(steps + 1):]
    made["timeline"] = {
        "0": f"step {edge:g} {-B:.4f}",
        "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in path),
    }
    return made


# =============================================================================
# 1. ARMORED GROUND CRICKET — CHOREOGRAPHY & EXPORT
# =============================================================================
def build_cricket_clips(rig):
    WALK_SPEED = 22.0       # 0.220 b/s — deliberate heavy armored tank walk
    WALK_FAST_SPEED = 42.0  # 0.420 b/s — startled desert scuttle

    def _idle(t, L):
        ph = 2.0 * math.pi * t / L
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, 0.14 * math.sin(ph), 0.0]
        p["body"]["rotation"] = [0.8 * math.sin(ph), 0.0, 0.0]
        p["abdomen"]["rotation"] = [2.6 * math.sin(ph - 0.5), 0.0, 0.0]  # deep breathing pulse
        p["head"]["rotation"] = [1.8 * math.sin(ph * 0.5), 3.2 * math.sin(ph), 0.0]
        p["mandible_left"]["rotation"]  = [0.0, 0.0, -3.5 * max(0.0, math.sin(ph * 2.0))]
        p["mandible_right"]["rotation"] = [0.0, 0.0,  3.5 * max(0.0, math.sin(ph * 2.0))]
        # Long graceful katydid antenna waves!
        p["antenna_l1"]["rotation"] = [7.0 * math.sin(ph),       8.5 * math.sin(ph + 0.6), 0.0]
        p["antenna_l2"]["rotation"] = [9.0 * math.sin(ph - 0.7), 6.0 * math.sin(ph),       0.0]
        p["antenna_r1"]["rotation"] = [7.0 * math.sin(ph + 1.9), -8.5 * math.sin(ph + 1.2), 0.0]
        p["antenna_r2"]["rotation"] = [9.0 * math.sin(ph + 1.2), -6.0 * math.sin(ph + 0.5), 0.0]
        rig.pin_all_legs(p)
        return p

    def _gait(t, L, speed, duty, lift_h, crouch, bob, sway):
        ph = 2.0 * math.pi * t / L
        p = rig.empty_pose()
        p["body"]["position"] = [sway * math.sin(ph), crouch + bob * math.sin(2.0 * ph), 0.0]
        p["body"]["rotation"] = [1.2 * math.sin(2.0 * ph), 2.2 * math.sin(ph), 1.8 * math.sin(ph)]
        p["abdomen"]["rotation"] = [-1.8 * math.sin(2.0 * ph), -3.2 * math.sin(ph), 0.0]
        p["head"]["rotation"] = [-1.4 * math.sin(2.0 * ph), -2.0 * math.sin(ph), 0.0]
        sweep = -10.0 if speed > 30.0 else -3.0
        p["antenna_l1"]["rotation"] = [sweep + 5.0 * math.sin(ph),  5.0 * math.cos(ph), 0.0]
        p["antenna_l2"]["rotation"] = [6.0 * math.sin(ph - 0.8),    4.0 * math.sin(ph), 0.0]
        p["antenna_r1"]["rotation"] = [sweep + 5.0 * math.cos(ph), -5.0 * math.sin(ph), 0.0]
        p["antenna_r2"]["rotation"] = [6.0 * math.cos(ph - 0.8),   -4.0 * math.cos(ph), 0.0]
        rig.solve_tripod_gait(p, t, L, speed, duty=duty, lift_h=lift_h, x_flare=0.45)
        return p

    def _graze_chomp(t, L):
        ph = 2.0 * math.pi * t / L
        chomp = max(0.0, math.sin(ph * 3.0))
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, -0.85 + 0.25 * math.sin(ph), -0.45]
        p["body"]["rotation"] = [8.5 + 1.8 * math.sin(ph), 1.5 * math.sin(ph), 0.0]
        p["head"]["rotation"] = [12.0 + 3.5 * math.sin(ph * 3.0), 3.0 * math.sin(ph), 0.0]
        p["abdomen"]["rotation"] = [-5.0 + 2.0 * math.sin(ph), 0.0, 0.0]
        # Crushing mandible chomp cycle!
        p["mandible_left"]["rotation"]  = [0.0, 0.0,  16.0 * chomp - 4.0]
        p["mandible_right"]["rotation"] = [0.0, 0.0, -16.0 * chomp + 4.0]
        p["antenna_l1"]["rotation"] = [-14.0 + 6.0 * math.sin(ph * 2.0),  12.0, 0.0]
        p["antenna_l2"]["rotation"] = [-10.0 + 6.0 * math.cos(ph * 2.0),   5.0, 0.0]
        p["antenna_r1"]["rotation"] = [-14.0 + 6.0 * math.cos(ph * 2.0), -12.0, 0.0]
        p["antenna_r2"]["rotation"] = [-10.0 + 6.0 * math.sin(ph * 2.0),  -5.0, 0.0]
        rig.pin_all_legs(p)
        return p

    def _threat_hunker(t, L):
        ph = 2.0 * math.pi * t / L
        snap = pulse(t / L, 0.18, 0.08, 0.10, 0.12) + pulse(t / L, 0.62, 0.08, 0.10, 0.12)
        p = rig.empty_pose()
        # Hunkers armored spiked saddle low & pitches slightly up to flash jaws + thorn crown!
        p["body"]["position"] = [0.0, -1.10 + 0.20 * snap, 0.40]
        p["body"]["rotation"] = [-8.0 - 4.0 * snap, 3.0 * math.sin(ph), 0.0]
        p["head"]["rotation"] = [-10.0 - 4.0 * snap, 0.0, 0.0]
        p["abdomen"]["rotation"] = [6.0 + 2.0 * math.sin(ph), 0.0, 0.0]
        p["mandible_left"]["rotation"]  = [0.0, 0.0,  22.0 * snap + 6.0]
        p["mandible_right"]["rotation"] = [0.0, 0.0, -22.0 * snap - 6.0]
        p["antenna_l1"]["rotation"] = [18.0 + 8.0 * snap,  14.0, 0.0]
        p["antenna_l2"]["rotation"] = [12.0,                6.0, 0.0]
        p["antenna_r1"]["rotation"] = [18.0 + 8.0 * snap, -14.0, 0.0]
        p["antenna_r2"]["rotation"] = [12.0,               -6.0, 0.0]
        rig.pin_all_legs(p)
        return p

    def _death(t, L):
        u = ease(t / L)
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, -2.35 * u, 0.0]
        p["body"]["rotation"] = [-2.0 * u, 0.0, 0.0]
        p["head"]["rotation"] = [-4.0 * u, 0.0, 0.0]
        p["abdomen"]["rotation"] = [-6.0 * u, 0.0, 0.0]
        p["antenna_l1"]["rotation"] = [22.0 * u,  14.0 * u, 0.0]
        p["antenna_l2"]["rotation"] = [16.0 * u,   0.0,     0.0]
        p["antenna_r1"]["rotation"] = [22.0 * u, -14.0 * u, 0.0]
        p["antenna_r2"]["rotation"] = [16.0 * u,   0.0,     0.0]
        # Clean upward insect death curl strictly above y = 0.000!
        for key in LEG_KEYS:
            rig.set_leg_fk(p, key, 0.0, 44.0 * u, 28.0 * u, 52.0 * u, body_comp=False)
        return p

    def _climb_extra(p, t, L, env, w, is_up=True):
        p["abdomen"]["rotation"] = [(18.0 if is_up else -12.0) * env, -1.5 * w * env, 0.0]
        p["head"]["rotation"] = [(-14.0 if is_up else -18.0) * env, 1.5 * w * env, 0.0]
        p["antenna_l1"]["rotation"] = [34.0 * env,  18.0 * env, 0.0]
        p["antenna_l2"]["rotation"] = [20.0 * env,   8.0 * env, 0.0]
        p["antenna_r1"]["rotation"] = [34.0 * env, -18.0 * env, 0.0]
        p["antenna_r2"]["rotation"] = [20.0 * env,  -8.0 * env, 0.0]

    step_up = make_insect_step_up(
        rig, cricket_mod.MODEL_SCALE,
        ahead_px=23.0, dz_end=-39.0, L=3.70, steps=74, n_leg_steps=9,
        wall_clear=7.6, lip_clear=6.4, extra_pose_fn=_climb_extra,
    )
    step_down = make_insect_step_down(
        rig, cricket_mod.MODEL_SCALE,
        ahead_px=19.0, dz_end=-36.0, L=4.20, steps=84, n_leg_steps=11,
        wall_clear=7.8, lip_clear=6.6, extra_pose_fn=_climb_extra,
    )

    return {
        "idle":          build_clip(2.60, lambda t: _idle(t, 2.60), 26, loop=True),
        "walk":          build_clip(0.72, lambda t: _gait(t, 0.72, WALK_SPEED,      0.58, 2.3,  0.00, 0.24, 0.22), 28, loop=True),
        "walk_fast":     build_clip(0.42, lambda t: _gait(t, 0.42, WALK_FAST_SPEED, 0.52, 2.8, -0.35, 0.30, 0.28), 20, loop=True),
        "graze_chomp":   build_clip(1.60, lambda t: _graze_chomp(t, 1.60), 24, loop=True),
        "threat_hunker": build_clip(1.40, lambda t: _threat_hunker(t, 1.40), 24, loop=True),
        "death":         build_clip(0.85, lambda t: _death(t, 0.85), 18, loop="hold"),
        "step_up_1000":  step_up,
        "step_down_1000": step_down,
    }, WALK_SPEED, WALK_FAST_SPEED, 23.0, 19.0


# =============================================================================
# 2. PICASSO SHIELD BUG — CHOREOGRAPHY & EXPORT (ALL 8 SHARED-GEO COATS!)
# =============================================================================
def build_picasso_clips(rig):
    WALK_SPEED = 24.0       # 0.188 b/s — dainty gliding shield-bug patter
    WALK_FAST_SPEED = 46.0  # 0.359 b/s — startled quick dart

    def _idle(t, L):
        ph = 2.0 * math.pi * t / L
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, 0.10 * math.sin(ph), 0.0]
        p["body"]["rotation"] = [0.6 * math.sin(ph), 0.0, 0.0]
        p["head"]["rotation"] = [2.2 * math.sin(ph * 0.5), 4.0 * math.sin(ph), 0.0]
        # Crisp alternating hemipteran antenna taps!
        p["antenna_l1"]["rotation"] = [8.0 * math.sin(ph * 2.0),  6.0 * math.cos(ph), 0.0]
        p["antenna_l2"]["rotation"] = [10.0 * math.sin(ph * 2.0 - 0.6), 4.0, 0.0]
        p["antenna_r1"]["rotation"] = [8.0 * math.cos(ph * 2.0), -6.0 * math.sin(ph), 0.0]
        p["antenna_r2"]["rotation"] = [10.0 * math.cos(ph * 2.0 - 0.6), -4.0, 0.0]
        rig.pin_all_legs(p)
        return p

    def _gait(t, L, speed, duty, lift_h, crouch, bob, sway):
        ph = 2.0 * math.pi * t / L
        p = rig.empty_pose()
        p["body"]["position"] = [sway * math.sin(ph), crouch + bob * math.sin(2.0 * ph), 0.0]
        p["body"]["rotation"] = [0.8 * math.sin(2.0 * ph), 1.4 * math.sin(ph), 1.0 * math.sin(ph)]
        p["head"]["rotation"] = [0.0, -1.6 * math.sin(ph), 0.0]
        p["antenna_l1"]["rotation"] = [5.0 * math.sin(ph),  5.0 * math.cos(ph), 0.0]
        p["antenna_l2"]["rotation"] = [6.0 * math.cos(ph),  3.0, 0.0]
        p["antenna_r1"]["rotation"] = [5.0 * math.cos(ph), -5.0 * math.sin(ph), 0.0]
        p["antenna_r2"]["rotation"] = [6.0 * math.sin(ph), -3.0, 0.0]
        rig.solve_tripod_gait(p, t, L, speed, duty=duty, lift_h=lift_h, x_flare=1.05)
        return p

    def _sap_sip(t, L):
        ph = 2.0 * math.pi * t / L
        sip = 0.5 + 0.5 * math.sin(ph * 2.0)
        p = rig.empty_pose()
        # Gently pitches dome forward to tap stem/ground with its tucked rostrum!
        p["body"]["position"] = [0.0, -0.55 - 0.22 * sip, -0.35]
        p["body"]["rotation"] = [7.5 + 2.2 * sip, 0.0, 0.0]
        p["head"]["rotation"] = [10.0 + 3.0 * sip, 0.0, 0.0]
        p["antenna_l1"]["rotation"] = [-12.0,  18.0 + 4.0 * math.sin(ph), 0.0]
        p["antenna_l2"]["rotation"] = [-10.0,  10.0, 0.0]
        p["antenna_r1"]["rotation"] = [-12.0, -18.0 - 4.0 * math.sin(ph), 0.0]
        p["antenna_r2"]["rotation"] = [-10.0, -10.0, 0.0]
        rig.pin_all_legs(p)
        return p

    def _stink_hunker(t, L):
        ph = 2.0 * math.pi * t / L
        p = rig.empty_pose()
        # Defensive jewel-pebble turtle tuck: dome drops low over tucked feet!
        p["body"]["position"] = [0.0, -1.35 + 0.08 * math.sin(ph), 0.0]
        p["body"]["rotation"] = [1.5, 0.0, 1.2 * math.sin(ph * 2.0)]
        p["head"]["rotation"] = [14.0, 0.0, 0.0]
        p["antenna_l1"]["rotation"] = [-18.0,  26.0, 0.0]
        p["antenna_l2"]["rotation"] = [-16.0,  18.0, 0.0]
        p["antenna_r1"]["rotation"] = [-18.0, -26.0, 0.0]
        p["antenna_r2"]["rotation"] = [-16.0, -18.0, 0.0]
        rig.pin_all_legs(p)
        return p

    def _death(t, L):
        u = ease(t / L)
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, -1.75 * u, 0.0]
        p["body"]["rotation"] = [-2.0 * u, 0.0, 0.0]
        p["head"]["rotation"] = [-6.0 * u, 0.0, 0.0]
        p["antenna_l1"]["rotation"] = [24.0 * u,  18.0 * u, 0.0]
        p["antenna_r1"]["rotation"] = [24.0 * u, -18.0 * u, 0.0]
        for key in LEG_KEYS:
            rig.set_leg_fk(p, key, 0.0, 40.0 * u, 26.0 * u, 50.0 * u, body_comp=False)
        return p

    def _climb_extra(p, t, L, env, w, is_up=True):
        p["head"]["rotation"] = [(-12.0 if is_up else -16.0) * env, 1.2 * w * env, 0.0]
        p["antenna_l1"]["rotation"] = [34.0 * env,  16.0 * env, 0.0]
        p["antenna_l2"]["rotation"] = [18.0 * env,   8.0 * env, 0.0]
        p["antenna_r1"]["rotation"] = [34.0 * env, -16.0 * env, 0.0]
        p["antenna_r2"]["rotation"] = [18.0 * env,  -8.0 * env, 0.0]

    step_up = make_insect_step_up(
        rig, picasso_mod.MODEL_SCALE,
        ahead_px=17.5, dz_end=-32.0, L=3.80, steps=76, n_leg_steps=11,
        wall_clear=6.8, lip_clear=6.0, extra_pose_fn=_climb_extra, x_wide=1.26,
    )
    step_down = make_insect_step_down(
        rig, picasso_mod.MODEL_SCALE,
        ahead_px=16.0, dz_end=-31.0, L=3.80, steps=76, n_leg_steps=11,
        wall_clear=7.2, lip_clear=6.4, extra_pose_fn=_climb_extra, x_wide=1.26,
    )

    return {
        "idle":           build_clip(2.40, lambda t: _idle(t, 2.40), 24, loop=True),
        "walk":           build_clip(0.60, lambda t: _gait(t, 0.60, WALK_SPEED,      0.58, 1.35,  0.00, 0.12, 0.12), 24, loop=True),
        "walk_fast":      build_clip(0.38, lambda t: _gait(t, 0.38, WALK_FAST_SPEED, 0.54, 1.65,  0.00, 0.14, 0.16), 20, loop=True),
        "sap_sip":        build_clip(2.00, lambda t: _sap_sip(t, 2.00), 24, loop=True),
        "stink_hunker":   build_clip(1.40, lambda t: _stink_hunker(t, 1.40), 20, loop=True),
        "death":          build_clip(0.75, lambda t: _death(t, 0.75), 16, loop="hold"),
        "step_up_1000":   step_up,
        "step_down_1000": step_down,
    }, WALK_SPEED, WALK_FAST_SPEED, 17.5, 16.0


# =============================================================================
# 3. AFRICAN SUN BEETLE — CHOREOGRAPHY & CETONIID BUZZ FLIGHT + EXPORT
# =============================================================================
def build_sun_beetle_clips(rig):
    WALK_SPEED = 22.0       # 0.199 b/s — sturdy purposeful scarab trundle
    WALK_FAST_SPEED = 40.0  # 0.362 b/s — hurried sunlit scuttle

    def _stowed_sun_wings(p):
        """Accordion-pleats broad curved scarab hind wings 100% invisibly inside the closed elytra."""
        for side, s in (("l", 1), ("r", -1)):
            p[f"wing_{side}_inner"]["position"] = [round(s * -1.4, 3), -0.35, 1.2]
            p[f"wing_{side}_inner"]["rotation"] = [0.0, s * -86.0, 0.0]
            p[f"wing_{side}_inner"]["scale"]    = [0.36, 1.0, 0.24]
            p[f"wing_{side}_outer"]["rotation"] = [0.0, s * -168.0, 0.0]
            p[f"wing_{side}_outer"]["scale"]    = [0.22, 1.0, 0.22]

    def _idle(t, L):
        ph = 2.0 * math.pi * t / L
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, 0.12 * math.sin(ph), 0.0]
        p["body"]["rotation"] = [0.8 * math.sin(ph), 0.0, 0.0]
        p["head"]["rotation"] = [-3.0 + 3.5 * math.sin(ph * 0.5), 4.5 * math.sin(ph), 0.0]
        # Adorable scarab fan-club antenna sniffing!
        p["antenna_l1"]["rotation"] = [7.0 * math.sin(ph * 2.0),  8.0 * math.sin(ph), 0.0]
        p["antenna_l2"]["rotation"] = [9.0 * math.sin(ph * 3.0),  6.0, 0.0]
        p["antenna_r1"]["rotation"] = [7.0 * math.cos(ph * 2.0), -8.0 * math.sin(ph), 0.0]
        p["antenna_r2"]["rotation"] = [9.0 * math.cos(ph * 3.0), -6.0, 0.0]
        _stowed_sun_wings(p)
        rig.pin_all_legs(p)
        return p

    def _gait(t, L, speed, duty, lift_h, crouch, bob, sway):
        ph = 2.0 * math.pi * t / L
        p = rig.empty_pose()
        p["body"]["position"] = [sway * math.sin(ph), crouch + bob * math.sin(2.0 * ph), 0.0]
        p["body"]["rotation"] = [1.0 * math.sin(2.0 * ph), 2.0 * math.sin(ph), 1.6 * math.sin(ph)]
        p["head"]["rotation"] = [-1.5, -2.0 * math.sin(ph), 0.0]
        p["antenna_l1"]["rotation"] = [5.0 * math.sin(ph),  5.0, 0.0]
        p["antenna_r1"]["rotation"] = [5.0 * math.cos(ph), -5.0, 0.0]
        _stowed_sun_wings(p)
        rig.solve_tripod_gait(p, t, L, speed, duty=duty, lift_h=lift_h, x_flare=0.45)
        return p

    def _fruit_nibble(t, L):
        ph = 2.0 * math.pi * t / L
        scoop = 0.5 - 0.5 * math.cos(ph * 2.0)
        p = rig.empty_pose()
        # Dips upturned shovel-lip clypeus forward into fallen sycamore fig!
        p["body"]["position"] = [0.0, -0.55 - 0.25 * scoop, -0.45]
        p["body"]["rotation"] = [8.0 + 3.0 * scoop, 2.0 * math.sin(ph), 0.0]
        p["head"]["rotation"] = [14.0 - 8.0 * scoop, 4.0 * math.sin(ph), 0.0]
        p["antenna_l1"]["rotation"] = [10.0 * math.sin(ph * 3.0),  12.0, 0.0]
        p["antenna_l2"]["rotation"] = [12.0 * math.cos(ph * 3.0),   6.0, 0.0]
        p["antenna_r1"]["rotation"] = [10.0 * math.cos(ph * 3.0), -12.0, 0.0]
        p["antenna_r2"]["rotation"] = [12.0 * math.sin(ph * 3.0),  -6.0, 0.0]
        _stowed_sun_wings(p)
        rig.pin_all_legs(p)
        return p

    # --- Redesigned Zero-Clip Scarab Flight: Arched Twin-Shield Elytra + Broad Origami-Pleat Wings! ---
    def _scarab_flight_wings(p, ely_u, wing_u, out_u, flap_z, sweep_y, pitch_x, tip_lag, beat_env):
        """Strictly sequenced zero-clipping origami-pleat scarab wing kinematics."""
        vib = 1.4 * math.sin(flap_z * 0.08) * beat_env
        # 1. Golden-mahogany elytra lift HIGH & flare wide into arched twin dome shields FIRST!
        p["elytron_left"]["position"]  = [ 1.15 * ely_u, 2.10 * ely_u, -0.55 * ely_u]
        p["elytron_right"]["position"] = [-1.15 * ely_u, 2.10 * ely_u, -0.55 * ely_u]
        p["elytron_left"]["rotation"]  = [36.0 * ely_u + vib,  58.0 * ely_u,  12.0 * ely_u + 0.8 * vib]
        p["elytron_right"]["rotation"] = [36.0 * ely_u + vib, -58.0 * ely_u, -12.0 * ely_u - 0.8 * vib]

        # 2. Broad curved veined hindwings sweep out cleanly in open air BELOW the raised canopy!
        for side, s in (("l", 1), ("r", -1)):
            px_in = s * (-1.4 * (1.0 - wing_u))
            py_in = -0.35 * (1.0 - wing_u) - 0.45 * wing_u
            pz_in = 1.2 * (1.0 - wing_u) + 0.4 * wing_u
            ry_in = s * (-86.0 * (1.0 - wing_u) + (-18.0 + sweep_y * beat_env) * wing_u)
            rx_in = (20.0 + pitch_x * beat_env) * wing_u
            rz_in = s * (8.0 + flap_z * beat_env) * wing_u
            p[f"wing_{side}_inner"]["position"] = [round(px_in, 3), round(py_in, 3), round(pz_in, 3)]
            p[f"wing_{side}_inner"]["rotation"] = [round(rx_in, 3), round(ry_in, 3), round(rz_in, 3)]
            p[f"wing_{side}_inner"]["scale"]    = [round(0.36 + 0.64 * wing_u, 4), 1.0, round(0.24 + 0.76 * wing_u, 4)]

            ry_out = s * (-168.0 * (1.0 - out_u) - 4.0 * out_u)
            rx_out = (5.0 * (pitch_x / 14.0) * beat_env) * out_u
            rz_out = s * (tip_lag * beat_env) * out_u
            p[f"wing_{side}_outer"]["rotation"] = [round(rx_out, 3), round(ry_out, 3), round(rz_out, 3)]
            p[f"wing_{side}_outer"]["scale"]    = [round(0.22 + 0.78 * out_u, 4), 1.0, round(0.22 + 0.78 * out_u, 4)]

    def _buzz_takeoff(t, L):
        u = t / L
        # Strictly sequenced: Phase 1 (0.02-0.34) Elytra open FIRST -> Phase 2 (0.32-0.62) Wings unfurl in open air!
        ely_u    = ease(min(1.0, max(0.0, (u - 0.02) / 0.32)))
        wing_u   = ease(min(1.0, max(0.0, (u - 0.31) / 0.31)))
        out_u    = ease(min(1.0, max(0.0, (u - 0.40) / 0.26)))
        # Phase 3 (0.55-1.00 = last 0.36 s): 1 full power wingbeat cycle -> exact 0.0 deg seam into buzz_fly(0)!
        air_u    = ease(min(1.0, max(0.0, (u - 0.55) / 0.45)))
        beat_env = ease(min(1.0, max(0.0, (u - 0.55) / 0.22)))
        bph = 2.0 * math.pi * (t - (L - 0.36)) / 0.36
        # Flapping cone stays strictly BELOW arched dome-V canopy (flap_z: -8 deg level-high .. +28 deg downstroke!)
        flap_z  = 10.0 + 18.0 * math.sin(bph)
        sweep_y = 14.0 * math.cos(bph)
        pitch_x = 14.0 * math.cos(bph)
        tip_lag = -10.0 * math.cos(bph)

        p = rig.empty_pose()
        brace = pulse(u, 0.04, 0.16, 0.22, 0.18)
        p["body"]["position"] = [0.0, -0.45 * brace + 5.8 * air_u + 0.50 * math.sin(bph - 0.4) * beat_env, 0.0]
        p["body"]["rotation"] = [-5.0 * brace - 18.0 * air_u - 1.8 * math.sin(bph) * beat_env, 0.0, -1.4 * math.sin(bph) * beat_env]
        p["head"]["rotation"] = [10.0 * air_u - 1.5 * math.cos(bph) * beat_env, 0.0, 0.0]
        p["antenna_l1"]["rotation"] = [18.0 * ely_u + 4.0 * math.sin(bph) * beat_env,  14.0 * ely_u, 0.0]
        p["antenna_r1"]["rotation"] = [18.0 * ely_u + 4.0 * math.cos(bph) * beat_env, -14.0 * ely_u, 0.0]
        _scarab_flight_wings(p, ely_u, wing_u, out_u, flap_z, sweep_y, pitch_x, tip_lag, beat_env)

        p_gnd = rig.empty_pose()
        p_gnd["body"]["position"] = [0.0, -0.45 * brace, 0.0]
        p_gnd["body"]["rotation"] = [-5.0 * brace, 0.0, 0.0]
        rig.pin_all_legs(p_gnd)

        p_air = rig.empty_pose()
        for key in LEG_KEYS:
            idx = int(key[1])
            wob = 3.5 * math.sin(bph + idx) * beat_env
            psi_d = -22.0 if idx == 1 else (16.0 if idx == 3 else 0.0)
            a1_d = (12.0 if idx == 1 else -24.0) + wob
            a2_d = (-18.0 if idx == 1 else -16.0) - wob * 0.6
            rig.set_leg_fk(p_air, key, psi_d, a1_d, a2_d, -10.0, body_comp=False)

        for key in LEG_KEYS:
            for seg in ("femur", "tibia", "tarsus"):
                bn = f"leg_{key}_{seg}"
                rg = p_gnd[bn]["rotation"]
                ra = p_air[bn]["rotation"]
                p[bn]["rotation"] = [rg[k] * (1.0 - air_u) + ra[k] * air_u for k in range(3)]
        return p

    def _buzz_fly(t, L):
        ph = 2.0 * math.pi * t / L
        flap_z  = 10.0 + 18.0 * math.sin(ph)
        sweep_y = 14.0 * math.cos(ph)
        pitch_x = 14.0 * math.cos(ph)
        tip_lag = -10.0 * math.cos(ph)

        p = rig.empty_pose()
        p["body"]["position"] = [0.0, 5.8 + 0.50 * math.sin(ph - 0.4), 0.0]
        p["body"]["rotation"] = [-18.0 - 1.8 * math.sin(ph), 0.0, -1.4 * math.sin(ph)]
        p["head"]["rotation"] = [10.0 - 1.5 * math.cos(ph), 0.0, 0.0]
        p["antenna_l1"]["rotation"] = [18.0 + 4.0 * math.sin(ph),  14.0, 0.0]
        p["antenna_r1"]["rotation"] = [18.0 + 4.0 * math.cos(ph), -14.0, 0.0]
        _scarab_flight_wings(p, 1.0, 1.0, 1.0, flap_z, sweep_y, pitch_x, tip_lag, 1.0)

        for key in LEG_KEYS:
            idx = int(key[1])
            wob = 3.5 * math.sin(ph + idx)
            psi_d = -22.0 if idx == 1 else (16.0 if idx == 3 else 0.0)
            a1_d = (12.0 if idx == 1 else -24.0) + wob
            a2_d = (-18.0 if idx == 1 else -16.0) - wob * 0.6
            rig.set_leg_fk(p, key, psi_d, a1_d, a2_d, -10.0, body_comp=False)
        return p

    def _buzz_land(t, L):
        # Exact smooth reverse: touchdown -> fold broad wings cleanly in open air -> close elytra flush!
        return _buzz_takeoff(L - t, L)

    def _death(t, L):
        u = ease(t / L)
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, -2.15 * u, 0.0]
        p["body"]["rotation"] = [2.5 * u, 0.0, 0.0]
        p["head"]["rotation"] = [8.0 * u, 0.0, 0.0]
        p["antenna_l1"]["rotation"] = [18.0 * u,  14.0 * u, 0.0]
        p["antenna_r1"]["rotation"] = [18.0 * u, -14.0 * u, 0.0]
        _stowed_sun_wings(p)
        for key in LEG_KEYS:
            rig.set_leg_fk(p, key, 0.0, 42.0 * u, 26.0 * u, 50.0 * u, body_comp=False)
        return p

    def _climb_extra(p, t, L, env, w, is_up=True):
        p["head"]["rotation"] = [(-12.0 if is_up else -16.0) * env, 1.5 * w * env, 0.0]
        p["antenna_l1"]["rotation"] = [30.0 * env,  14.0 * env, 0.0]
        p["antenna_r1"]["rotation"] = [30.0 * env, -14.0 * env, 0.0]
        _stowed_sun_wings(p)

    step_up = make_insect_step_up(
        rig, sun_mod.MODEL_SCALE,
        ahead_px=17.5, dz_end=-32.5, L=3.70, steps=74, n_leg_steps=10,
        wall_clear=7.0, lip_clear=6.2, extra_pose_fn=_climb_extra,
    )
    step_down = make_insect_step_down(
        rig, sun_mod.MODEL_SCALE,
        ahead_px=16.5, dz_end=-32.5, L=3.70, steps=74, n_leg_steps=10,
        wall_clear=7.2, lip_clear=6.4, extra_pose_fn=_climb_extra,
    )

    buzz_takeoff = build_clip(0.80, lambda t: _buzz_takeoff(t, 0.80), 24, loop="hold")
    buzz_fly     = build_clip(0.36, lambda t: _buzz_fly(t, 0.36),     18, loop=True)
    buzz_land    = build_clip(0.80, lambda t: _buzz_land(t, 0.80),    24, loop="hold")
    _unwrap_clip_rotations(buzz_takeoff)
    _unwrap_clip_rotations(buzz_fly)
    _unwrap_clip_rotations(buzz_land)

    return {
        "idle":           build_clip(2.40, lambda t: _idle(t, 2.40), 24, loop=True),
        "walk":           build_clip(0.68, lambda t: _gait(t, 0.68, WALK_SPEED,      0.58, 1.85,  0.00, 0.16, 0.16), 26, loop=True),
        "walk_fast":      build_clip(0.46, lambda t: _gait(t, 0.46, WALK_FAST_SPEED, 0.54, 2.05, -0.15, 0.20, 0.20), 22, loop=True),
        "fruit_nibble":   build_clip(1.80, lambda t: _fruit_nibble(t, 1.80), 24, loop=True),
        "buzz_takeoff":   buzz_takeoff,
        "buzz_fly":       buzz_fly,
        "buzz_land":      buzz_land,
        "death":          build_clip(0.80, lambda t: _death(t, 0.80), 18, loop="hold"),
        "step_up_1000":   step_up,
        "step_down_1000": step_down,
    }, WALK_SPEED, WALK_FAST_SPEED, 17.5, 16.5


# =============================================================================
# BODY PLANS, BLOCK MOVES & FULL GAME ASSET EXPORT
# =============================================================================
def _make_body_plan(name, about, bones, model_scale, chain, jaws, walks, switches,
                    feet_free=None, feet_up_ok=None, tuck_ok=None, air_clips=None, body_bones=None):
    px = model_scale / 16.0
    plan = {
        "model": name,
        "about": about,
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": jaws,
            "antennae": {
                "left":  ["antenna_l1", "antenna_l2"],
                "right": ["antenna_r1", "antenna_r2"],
            },
        },
        "chain": chain,
        "legs": {
            f"{side}{i}": [f"leg_{side}{i}_femur", f"leg_{side}{i}_tibia", f"leg_{side}{i}_tarsus"]
            for i in (1, 2, 3) for side in ("l", "r")
        },
        "bones": {b["name"]: b["name"] for b in bones},
        "checks": {
            "about": f"Offline checks for tools/clip_check.py (MODEL_SCALE={model_scale:.3f} -> px={px:.6f} blocks/px).",
            "px": px,
            "blend": 4,
            "feet_parts": ["tarsus"],
            "feet_free": feet_free or ["death"],
            "feet_up_ok": feet_up_ok or {"death": "*"},
            "tuck_ok": tuck_ok or ["death"],
            "body_bones": body_bones or ["body"],
            "walks": walks,
            "switches": switches,
        },
    }
    if air_clips:
        plan["checks"]["air"] = air_clips
    return plan


def _make_block_moves_table(clips, model_scale, ahead_up, ahead_down):
    return block_moves(
        clips,
        sizes=[1.0],
        block_px=lambda s: 16.0 / (model_scale * s),
        moves=[
            {
                "name": "up", "clip": lambda s: "step_up_1000", "ahead_px": ahead_up,
                "starts_afloat": False, "ends_afloat": False, "goes_down": False, "end_level": 1,
            },
            {
                "name": "down", "clip": lambda s: "step_down_1000", "ahead_px": ahead_down,
                "starts_afloat": False, "ends_afloat": False, "goes_down": True, "end_level": -1,
            },
        ],
        lead=4, rest=2,
    )


def _register_plans_in_index(names):
    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    data = json.loads(idx_path.read_text(encoding="utf-8"))
    plans = data["plans"]
    changed = False
    for n in names:
        if n not in plans:
            plans.append(n)
            changed = True
    if changed:
        idx_path.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")


def export_all(only=None):
    # --- 1. Armored Ground Cricket ---
    if only in (None, "armored_ground_cricket", "cricket"):
        cricket_mod.WORKSHOP_LOOK = "rich"
        c_raw = cricket_mod.build_bones()
        c_rig = SixLegRig(c_raw)
        c_uv, c_rows, c_tw, c_th = paint_faces(c_raw, cricket_mod.TEXELS, cricket_mod.paint_cricket_rich, world_coords=True)
        c_clips, c_ws, c_wfs, c_up, c_dn = build_cricket_clips(c_rig)
        c_plan = _make_body_plan(
            "armored_ground_cricket",
            "Armored Ground Cricket (Acanthoplus discoidalis) — Prey Batch 1 (0.30b body at MODEL_SCALE=0.160).",
            c_raw, cricket_mod.MODEL_SCALE,
            chain=["head", "body", "abdomen"],
            jaws=["mandible_left", "mandible_right"],
            walks={"walk": c_ws, "walk_fast": c_wfs},
            switches=[
                ["idle", "walk"], ["walk", "idle"], ["walk", "walk_fast"], ["walk_fast", "walk"],
                ["idle", "walk_fast"], ["walk_fast", "idle"],
                ["idle", "graze_chomp"], ["graze_chomp", "idle"],
                ["idle", "threat_hunker"], ["threat_hunker", "idle"],
                ["idle", "death"], ["walk", "death"],
                ["idle", "step_up_1000"], ["walk", "step_up_1000"], ["step_up_1000", "idle"], ["step_up_1000", "walk"],
                ["idle", "step_down_1000"], ["walk", "step_down_1000"], ["step_down_1000", "idle"], ["step_down_1000", "walk"],
            ],
            feet_free=["death"],
            feet_up_ok={"death": "*"},
            tuck_ok=["threat_hunker", "graze_chomp", "death"],
            body_bones=["body", "abdomen"],
        )
        write_assets({
            "geo/entity/armored_ground_cricket.geo.json": geo("armored_ground_cricket", c_uv, c_tw, c_th, (0.5, 0.35, [0.0, 0.12, 0.0])),
            "textures/entity/armored_ground_cricket.png": png(c_rows),
            # the spider's catch made into the cricket's file by tools/spider_cricket_duet.py: kept
            "animations/entity/armored_ground_cricket.animation.json":
                animations(__import__("spider_hunt_clips").keep_made_elsewhere("armored_ground_cricket", c_clips)),
            "body_plans/armored_ground_cricket.json": c_plan,
        }, mod="savanna", faces=True)
        write_block_moves("armored_ground_cricket", _make_block_moves_table(c_clips, cricket_mod.MODEL_SCALE, c_up, c_dn), "tools/prey_batch1_anims.py", mod="savanna")
        print(f"Exported armored_ground_cricket: {len(c_uv)} bones, {c_tw}x{c_th}, {len(c_clips)} clips, 2 block moves.")

    # --- 2. Picasso Shield Bug (+ ALL 8 Shared-Geo Texture Coats!) ---
    if only in (None, "picasso_shield_bug", "picasso"):
        picasso_mod.WORKSHOP_LOOK = "rich"
        p_raw = picasso_mod.build_bones()
        p_rig = SixLegRig(p_raw)
        p_uv, p_rows, p_tw, p_th = paint_faces(p_raw, picasso_mod.TEXELS, picasso_mod.VARIANT_PAINTERS["classic"], world_coords=True)
        p_clips, p_ws, p_wfs, p_up, p_dn = build_picasso_clips(p_rig)
        p_plan = _make_body_plan(
            "picasso_shield_bug",
            "Picasso Shield Bug (Sphaerocoris annulus) — Prey Batch 1 (0.17b body at MODEL_SCALE=0.125, 8 shared-geo coats).",
            p_raw, picasso_mod.MODEL_SCALE,
            chain=["head", "body"],
            jaws=[],
            walks={"walk": p_ws, "walk_fast": p_wfs},
            switches=[
                ["idle", "walk"], ["walk", "idle"], ["walk", "walk_fast"], ["walk_fast", "walk"],
                ["idle", "walk_fast"], ["walk_fast", "idle"],
                ["idle", "sap_sip"], ["sap_sip", "idle"],
                ["idle", "stink_hunker"], ["stink_hunker", "idle"],
                ["idle", "death"], ["walk", "death"],
                ["idle", "step_up_1000"], ["walk", "step_up_1000"], ["step_up_1000", "idle"], ["step_up_1000", "walk"],
                ["idle", "step_down_1000"], ["walk", "step_down_1000"], ["step_down_1000", "idle"], ["step_down_1000", "walk"],
            ],
            feet_free=["death"],
            feet_up_ok={"death": "*"},
            tuck_ok=["sap_sip", "stink_hunker", "death"],
            body_bones=["body"],
        )
        p_assets = {
            "geo/entity/picasso_shield_bug.geo.json": geo("picasso_shield_bug", p_uv, p_tw, p_th, (0.35, 0.25, [0.0, 0.08, 0.0])),
            "textures/entity/picasso_shield_bug.png": png(p_rows),
            "animations/entity/picasso_shield_bug.animation.json": animations(p_clips),
            "body_plans/picasso_shield_bug.json": p_plan,
        }
        # Export all 7 additional shared-geo polymorphic Picasso texture coats!
        for vkey, _, _ in picasso_mod.PICASSO_VARIANTS:
            if vkey == "classic":
                continue
            _, vr, _, _ = paint_faces(p_raw, picasso_mod.TEXELS, picasso_mod.VARIANT_PAINTERS[vkey], world_coords=True)
            p_assets[f"textures/entity/picasso_shield_bug_{vkey}.png"] = png(vr)

        write_assets(p_assets, mod="savanna", faces=True)
        write_block_moves("picasso_shield_bug", _make_block_moves_table(p_clips, picasso_mod.MODEL_SCALE, p_up, p_dn), "tools/prey_batch1_anims.py", mod="savanna")
        print(f"Exported picasso_shield_bug: {len(p_uv)} bones, 8 coats ({p_tw}x{p_th}), {len(p_clips)} clips, 2 block moves.")

    # --- 3. African Sun Beetle (+ Open-Elytra 2-Segment Folding Wings Flight!) ---
    if only in (None, "sun_beetle", "sun"):
        sun_mod.WORKSHOP_LOOK = "rich"
        s_raw = sun_mod.build_bones()
        s_rig = SixLegRig(s_raw)
        s_uv, s_rows, s_tw, s_th = paint_faces(s_raw, sun_mod.TEXELS, sun_mod.paint_sun_beetle_rich, world_coords=True)
        s_clips, s_ws, s_wfs, s_up, s_dn = build_sun_beetle_clips(s_rig)
        s_plan = _make_body_plan(
            "sun_beetle",
            "African Sun Beetle (Pachnoda marginata peregrina) — Prey Batch 1 (0.23b body at MODEL_SCALE=0.145, open-elytra 2-segment folding veined wings).",
            s_raw, sun_mod.MODEL_SCALE,
            chain=["head", "body"],
            jaws=[],
            walks={"walk": s_ws, "walk_fast": s_wfs},
            switches=[
                ["idle", "walk"], ["walk", "idle"], ["walk", "walk_fast"], ["walk_fast", "walk"],
                ["idle", "walk_fast"], ["walk_fast", "idle"],
                ["idle", "fruit_nibble"], ["fruit_nibble", "idle"],
                ["idle", "buzz_takeoff"], ["buzz_takeoff", "buzz_fly"], ["buzz_fly", "buzz_land"], ["buzz_land", "idle"],
                ["idle", "death"], ["walk", "death"],
                ["idle", "step_up_1000"], ["walk", "step_up_1000"], ["step_up_1000", "idle"], ["step_up_1000", "walk"],
                ["idle", "step_down_1000"], ["walk", "step_down_1000"], ["step_down_1000", "idle"], ["step_down_1000", "walk"],
            ],
            feet_free=["buzz_takeoff", "buzz_fly", "buzz_land", "death"],
            feet_up_ok={"buzz_*": "*", "death": "*"},
            tuck_ok=["fruit_nibble", "buzz_takeoff", "buzz_fly", "buzz_land", "death"],
            air_clips=["buzz_fly"],
            body_bones=["body"],
        )
        write_assets({
            "geo/entity/sun_beetle.geo.json": geo("sun_beetle", s_uv, s_tw, s_th, (0.4, 0.25, [0.0, 0.10, 0.0])),
            "textures/entity/sun_beetle.png": png(s_rows),
            "animations/entity/sun_beetle.animation.json": animations(s_clips),
            "body_plans/sun_beetle.json": s_plan,
        }, mod="savanna", faces=True)
        write_block_moves("sun_beetle", _make_block_moves_table(s_clips, sun_mod.MODEL_SCALE, s_up, s_dn), "tools/prey_batch1_anims.py", mod="savanna")
        print(f"Exported sun_beetle: {len(s_uv)} bones, {s_tw}x{s_th}, {len(s_clips)} clips, 2 block moves.")

    _register_plans_in_index(["armored_ground_cricket", "picasso_shield_bug", "sun_beetle"])
    print("Registered all 3 plans in body_plans/index.json!")


if __name__ == "__main__":
    only_arg = None
    if "--only" in sys.argv:
        i = sys.argv.index("--only")
        if i + 1 < len(sys.argv):
            only_arg = sys.argv[i + 1]
    export_all(only=only_arg)
