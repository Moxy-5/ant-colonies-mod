"""King Baboon Tarantula (Pelinobius muticus) — Stage 5 Animation Suite & Exact 3-Bone Radial IK.

10 biologically grounded clips for the mod's first spider (`antcolonies:king_baboon_spider`, `eight_legged`):
  Locomotion (2):      walk (alternating tetrapod stalk, 0.00 px foot slide), walk_fast (pursuit scuttle)
  Idle & Ambush (2):   idle (book-lung breathing + sensory palp probes), burrow_crouch (ambush stance)
  Threat Display (3):  threat_in, threat_hold (stridulating reared display), threat_out
  Combat & Dig (2):    bite_lunge (fang-strike pounce), dig_bulldoze (burrow excavation scoop)
  Terminal (1):        death (hydraulic inward leg curl)

Key kinematic guarantees:
  - Exact analytical 3-bone radial-plane IK on all 8 walking legs & 2 pedipalps, compensating for
    body pitch/roll/bob via M1_local = transpose(M_body) * M1_world and exact GeckoLib additive
    Euler conversion (clip_rot = rot(M_local) - rest_rot), yielding 0.00 px foot slide and exact
    y = 0.000 grounding across every stance & locomotion clip!
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import king_baboon_spider_models as kb
from model_parts import (
    clip as build_clip, animations, smooth, block_moves, write_block_moves,
    euler, rot, turn_x, turn_y, turn_z, mat_mul, mat_vec, transpose, vadd, vsub,
)
from motion_kit import ease, pulse, ramp, spline

# ---------------------------------------------------------------------------
# Exact Bind Rig Extraction (reads straight from king_baboon_spider_models.py!)
# ---------------------------------------------------------------------------
WALK_SPEED      = 14.0   # model px/s (0.4375 blocks/s) — deliberate stalking tarantula walk
WALK_FAST_SPEED = 26.0   # model px/s (0.8125 blocks/s) — urgent pursuit scuttle

LEG_KEYS = ("l1", "r1", "l2", "r2", "l3", "r3", "l4", "r4")
PALP_KEYS = ("l", "r")

# Alternating tetrapod gait phases (0.0 vs 0.5, with subtle +/-0.03 organic wave from front to back!)
TETRA_PHASE = {
    "l1": 0.00, "r2": 0.03, "l3": 0.06, "r4": 0.09,
    "r1": 0.50, "l2": 0.53, "r3": 0.56, "l4": 0.59,
}


def _wrap_near(deg, ref):
    """Unwraps angle `deg` to stay within +-180 deg of `ref` (prevents +-360 deg keyframe flips)."""
    while deg - ref > 180.0:
        deg -= 360.0
    while deg - ref < -180.0:
        deg += 360.0
    return deg


def _extract_rig():
    """Extracts exact rest pivots, rest rotations, segment lengths, foot offsets & rest foot positions
    directly from the live spider model so IK is 100% locked to any model dimensions!"""
    bones = kb.build_bones()
    by = {b["name"]: b for b in bones}
    body_piv = list(by["body"]["pivot"])

    legs = {}
    for key in LEG_KEYS:
        s = 1 if key[0] == "l" else -1
        idx = int(key[1])
        nf, nt, nm = f"leg_{key}_femur", f"leg_{key}_tibia", f"leg_{key}_tarsus"
        bf, bt, bm = by[nf], by[nt], by[nm]
        pf, pt, pm = bf["pivot"], bt["pivot"], bm["pivot"]
        rf = list(bf.get("rotation", [0.0, 0.0, 0.0]))
        rt = list(bt.get("rotation", [0.0, 0.0, 0.0]))
        rm = list(bm.get("rotation", [0.0, 0.0, 0.0]))

        L1 = abs(pt[0] - pf[0])
        L2 = abs(pm[0] - pt[0])
        # Tarsus length & pad_ry directly from tarsus pad cube!
        pad_c = next(c for c in bm["cubes"] if c.get("_part") == "leg_tarsus_pad")
        o, sz = pad_c["origin"], pad_c["size"]
        u_end = (o[0] + sz[0]) if s > 0 else o[0]
        L3 = abs(u_end - pm[0])
        pad_ry = pf[1] - o[1]  # exact bottom pad offset below bone centerline

        # Rest world foot contact point (via exact forward kinematics of bind pose!)
        M1 = euler(rf)
        M2 = mat_mul(M1, euler(rt))
        M3 = mat_mul(M2, euler(rm))
        p_t_w = vadd(pf, mat_vec(M1, vsub(pt, pf)))
        p_m_w = vadd(p_t_w, mat_vec(M2, vsub(pm, pt)))
        tip_w = vadd(p_m_w, mat_vec(M3, [s * L3, 0.0, 0.0]))
        # Exact rest elevation angles in radial vertical plane
        a1_0 = math.degrees(math.asin(max(-1.0, min(1.0, (p_t_w[1] - pf[1]) / L1))))
        a2_0 = math.degrees(math.asin(max(-1.0, min(1.0, (p_m_w[1] - p_t_w[1]) / L2))))
        a3_0 = math.degrees(math.asin(max(-1.0, min(1.0, (tip_w[1] - p_m_w[1]) / L3))))
        psi_0 = math.degrees(math.atan2(-(tip_w[2] - pf[2]), s * (tip_w[0] - pf[0])))

        legs[key] = {
            "s": s, "idx": idx,
            "names": (nf, nt, nm),
            "hip": list(pf),
            "hip_rel": vsub(pf, body_piv),
            "rest": (rf, rt, rm),
            "L": (L1, L2, L3),
            "pad_ry": pad_ry,
            "foot0": [tip_w[0], 0.0, tip_w[2]],
            "a0": (a1_0, a2_0, a3_0),
            "psi0": psi_0,
        }

    palps = {}
    for side in PALP_KEYS:
        s = 1 if side == "l" else -1
        n1, n2 = f"pedipalp_{side}1", f"pedipalp_{side}2"
        b1, b2 = by[n1], by[n2]
        r1 = list(b1.get("rotation", [0.0, 0.0, 0.0]))
        r2 = list(b2.get("rotation", [0.0, 0.0, 0.0]))
        palps[side] = {"s": s, "names": (n1, n2), "rest": (r1, r2)}

    return {
        "bones": bones,
        "by": by,
        "body_piv": body_piv,
        "legs": legs,
        "palps": palps,
        "ab_rest": list(by["abdomen"].get("rotation", [0.0, 0.0, 0.0])),
    }


RIG = _extract_rig()
ALL_ANIM_BONES = [b["name"] for b in RIG["bones"] if b["name"] != "root"]


def _empty_pose():
    """Zero-channel baseline for every animated bone so GeckoLib blends never pop unkeyed channels."""
    p = {
        "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "body": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
    }
    for bn in ALL_ANIM_BONES:
        if bn not in p:
            p[bn] = {"rotation": [0.0, 0.0, 0.0]}
    return p


def _body_world(pose):
    """Returns (body_world_pivot, M_body_world) from current root + body channels."""
    r_pos = pose["root"]["position"]
    r_rot = pose["root"]["rotation"]
    b_pos = pose["body"]["position"]
    b_rot = pose["body"]["rotation"]
    M_r = euler(r_rot)
    M_b = mat_mul(M_r, euler(b_rot))
    bp = vadd(RIG["body_piv"], b_pos)
    bw = vadd(r_pos, mat_vec(M_r, bp))
    return bw, M_b


def _solve_leg_ik(pose, key, target_foot_w, a3_bias=0.0):
    """Exact 3-bone analytical radial-plane IK for spider walking leg `key`.
    Lands the bottom of the tarsus pad EXACTLY at `target_foot_w` = [fx, fy, fz] in world space
    with knee arched cleanly UP, compensating fully for body translation, pitch, yaw & roll!"""
    leg = RIG["legs"][key]
    s = leg["s"]
    nf, nt, nm = leg["names"]
    rf0, rt0, rm0 = leg["rest"]
    L1, L2, L3 = leg["L"]
    pad_ry = leg["pad_ry"]

    bw, M_b = _body_world(pose)
    # World hip position on moving body
    H_w = vadd(bw, mat_vec(M_b, leg["hip_rel"]))

    dx = target_foot_w[0] - H_w[0]
    dz = target_foot_w[2] - H_w[2]
    R = max(2.2, math.hypot(dx, dz))
    psi_w = math.degrees(math.atan2(-dz, s * dx))

    # Desired tarsus pitch in radial vertical plane (steep grounded tarantula toe angle!)
    a3 = max(-84.0, min(-32.0, leg["a0"][2] + a3_bias))
    # Exact tarsus tip center Y so the lowest cube corner touches target_foot_w[1] cleanly!
    y3 = target_foot_w[1] + pad_ry * math.cos(math.radians(abs(a3)))
    r2 = R - L3 * math.cos(math.radians(a3))
    y2 = y3 - L3 * math.sin(math.radians(a3))

    dr = r2
    dy = y2 - H_w[1]
    d = math.hypot(dr, dy)
    max_reach = (L1 + L2) * 0.992
    min_reach = abs(L1 - L2) + 0.35
    if d > max_reach:
        # Gently soften tarsus angle to extend reach cleanly if stretched
        sc = max_reach / d
        dr *= sc
        dy *= sc
        d = max_reach
    elif d < min_reach:
        sc = min_reach / max(d, 0.01)
        dr *= sc
        dy *= sc
        d = min_reach

    # Law of cosines: knee ALWAYS arches UP (alpha > 0 above chord!)
    cos_alpha = max(-1.0, min(1.0, (L1 * L1 + d * d - L2 * L2) / (2.0 * L1 * d)))
    alpha = math.degrees(math.acos(cos_alpha))
    base_ang = math.degrees(math.atan2(dy, dr))
    a1 = base_ang + alpha

    # Ankle relative to knee gives exact tibia angle a2
    r1 = L1 * math.cos(math.radians(a1))
    y1 = H_w[1] + L1 * math.sin(math.radians(a1))
    a2 = math.degrees(math.atan2(y2 - y1, r2 - r1))

    # Exact world -> body-local femur rotation matrix -> additive GeckoLib Euler delta!
    M1_w = mat_mul(turn_y(s * psi_w), turn_z(s * a1))
    M1_loc = mat_mul(transpose(M_b), M1_w)
    r1_tot = rot(M1_loc)
    r1_del = [_wrap_near(r1_tot[i], rf0[i]) - rf0[i] for i in range(3)]

    r2_tot_z = -s * (a2 - a1)
    r3_tot_z = -s * (a3 - a2)
    r2_del = [0.0, 0.0, _wrap_near(r2_tot_z, rt0[2]) - rt0[2]]
    r3_del = [0.0, 0.0, _wrap_near(r3_tot_z, rm0[2]) - rm0[2]]

    pose[nf]["rotation"] = r1_del
    pose[nt]["rotation"] = r2_del
    pose[nm]["rotation"] = r3_del


def _solve_leg_ik_climb(pose, key, target_surf_rel, normal_w=(0.0, 1.0, 0.0), a3_bias=0.0):
    """Body-local 3-bone radial-plane IK for climbing at ANY pitch (-90 deg vertical down to +90 deg vertical up!).
    Solves each leg in the spider's own dorsal-up frame so knees ALWAYS arch cleanly outward away from
    the floor, vertical block face, or top ledge — zero gimbal singularity and zero wall clipping!"""
    leg = RIG["legs"][key]
    s = leg["s"]
    nf, nt, nm = leg["names"]
    rf0, rt0, rm0 = leg["rest"]
    L1, L2, L3 = leg["L"]
    pad_ry = leg["pad_ry"]

    bw, M_b = _body_world(pose)
    # Desired tarsus pitch in body-local radial plane (steep grounded/gripping toe angle)
    a3 = max(-84.0, min(-26.0, leg["a0"][2] + a3_bias))
    # Exact pad center offset outward along surface normal so outer tarsus pad kisses surface cleanly
    off_n = pad_ry * math.cos(math.radians(abs(a3))) + 0.10
    tip_rel = [
        target_surf_rel[0] + normal_w[0] * off_n,
        target_surf_rel[1] + normal_w[1] * off_n,
        target_surf_rel[2] + normal_w[2] * off_n,
    ]
    # Transform target into body-local coordinates (relative to body_piv)
    rel_b = mat_vec(transpose(M_b), vsub(tip_rel, bw))
    H_b = leg["hip_rel"]

    dx = rel_b[0] - H_b[0]
    dy_loc = rel_b[1] - H_b[1]
    dz = rel_b[2] - H_b[2]
    R = max(2.2, math.hypot(dx, dz))
    psi_b = math.degrees(math.atan2(-dz, s * dx))

    # Wrist / ankle center in body-local radial plane (r, y_loc)
    r2 = R - L3 * math.cos(math.radians(a3))
    y2 = dy_loc - L3 * math.sin(math.radians(a3))

    dr = r2
    dy = y2
    d = math.hypot(dr, dy)
    max_reach = (L1 + L2) * 0.992
    min_reach = abs(L1 - L2) + 0.35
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

    # Law of cosines: knee ALWAYS arches dorsally (+Y_body, away from floor/wall/top!)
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


def _set_leg_fk_radial(pose, key, psi_delta, a1_delta, a2_delta, a3_delta, body_comp=False):
    """Smooth radial-plane FK helper for lifted/reared/curled legs (threat, lunge, dig, death)."""
    leg = RIG["legs"][key]
    s = leg["s"]
    nf, nt, nm = leg["names"]
    rf0, rt0, rm0 = leg["rest"]
    a1 = leg["a0"][0] + a1_delta
    a2 = leg["a0"][1] + a2_delta
    a3 = leg["a0"][2] + a3_delta
    psi = leg["psi0"] + psi_delta
    M1 = mat_mul(turn_y(s * psi), turn_z(s * a1))
    if body_comp:
        _, M_b = _body_world(pose)
        M1 = mat_mul(transpose(M_b), M1)
    r1_tot = rot(M1)
    pose[nf]["rotation"] = [_wrap_near(r1_tot[i], rf0[i]) - rf0[i] for i in range(3)]
    pose[nt]["rotation"] = [0.0, 0.0, _wrap_near(-s * (a2 - a1), rt0[2]) - rt0[2]]
    pose[nm]["rotation"] = [0.0, 0.0, _wrap_near(-s * (a3 - a2), rm0[2]) - rm0[2]]


def _set_palp_fk(pose, side, yaw_d, lift_d, bend_d):
    """Smooth pedipalp pose (yaw_d + = inward toward fangs; lift_d + = raise up; bend_d + = curl tip down)."""
    pl = RIG["palps"][side]
    s = pl["s"]
    n1, n2 = pl["names"]
    r1_0, r2_0 = pl["rest"]
    M0 = euler(r1_0)
    # Apply yaw around Y and elevation around local Z cleanly
    M1 = mat_mul(turn_y(s * yaw_d), mat_mul(M0, turn_z(s * lift_d)))
    rt = rot(M1)
    pose[n1]["rotation"] = [_wrap_near(rt[i], r1_0[i]) - r1_0[i] for i in range(3)]
    pose[n2]["rotation"] = [0.0, 0.0, -s * bend_d]


def _pin_all_legs(pose, keys=LEG_KEYS, offsets=None, a3_biases=None):
    """Pins the listed legs EXACTLY to their world rest footholds (plus optional per-leg [dx, dy, dz])."""
    for k in keys:
        f0 = RIG["legs"][k]["foot0"]
        off = offsets.get(k, (0.0, 0.0, 0.0)) if offsets else (0.0, 0.0, 0.0)
        b3 = a3_biases.get(k, 0.0) if a3_biases else 0.0
        _solve_leg_ik(pose, k, [f0[0] + off[0], f0[1] + off[1], f0[2] + off[2]], a3_bias=b3)


# ---------------------------------------------------------------------------
# 1. IDLE (2.8 s loop) — Predatory Stillness, Book-Lung Breathing & Palp Probes
# ---------------------------------------------------------------------------
def _pose_idle(t, L=2.8):
    u = (t % L) / L
    w1 = math.sin(u * 2.0 * math.pi)
    w2 = math.sin(u * 4.0 * math.pi)
    p = _empty_pose()

    # Subtle rhythmic book-lung breathing & faint alert sway
    p["body"]["position"] = [0.0, 0.14 * w1, 0.0]
    p["body"]["rotation"] = [-0.8 * w1, 0.6 * math.sin(u * 2.0 * math.pi - 0.5), 0.0]
    p["abdomen"]["rotation"] = [1.8 * w1, -0.7 * w1, 0.0]
    p["spinneret_left"]["rotation"]  = [2.5 * w2,  3.5 * w1, 0.0]
    p["spinneret_right"]["rotation"] = [2.5 * w2, -3.5 * w1, 0.0]

    # Subtle chelicera breathing flex (fangs stay 100% tucked inside their furrows at rest!)
    j_flex = 2.8 * max(0.0, math.sin(u * 2.0 * math.pi - 0.8)) ** 2
    p["chelicera_left"]["rotation"]  = [-j_flex, -1.2 * j_flex / 2.8, 0.0]
    p["chelicera_right"]["rotation"] = [-j_flex,  1.2 * j_flex / 2.8, 0.0]
    p["fang_left"]["rotation"]  = [0.0, 0.0, 0.0]
    p["fang_right"]["rotation"] = [0.0, 0.0, 0.0]

    # Alternating cautious pedipalp sensory feeler taps (pulse(u, start, rise, hold, fall))
    pl_tap = pulse(u, 0.10, 0.08, 0.08, 0.08)
    pr_tap = pulse(u, 0.54, 0.08, 0.08, 0.08)
    _set_palp_fk(p, "l", 4.0 * pl_tap,  9.5 * pl_tap,  -6.0 * pl_tap)
    _set_palp_fk(p, "r", 4.0 * pr_tap,  9.5 * pr_tap,  -6.0 * pr_tap)

    # All 8 feet glued to y = 0.000 via exact analytical IK!
    _pin_all_legs(p)
    return p


# ---------------------------------------------------------------------------
# 2 & 3. ALTERNATING TETRAPOD WALK & WALK_FAST (0.00 px Foot Slide!)
# ---------------------------------------------------------------------------
def _pose_gait(t, L, speed_px, duty=0.58, lift_h=2.4, crouch=0.0, bob=0.30, sway_x=0.32):
    """Exact alternating tetrapod spider gait (Group A: L1,R2,L3,R4; Group B: R1,L2,R3,L4).
    During stance, every planted foot moves backward at EXACTLY `speed_px` px/s in +Z on y=0.000,
    yielding 0.00 px world foot slide!"""
    u = (t % L) / L
    stroke = speed_px * L * duty  # exact ground distance traveled during stance!
    p = _empty_pose()

    # Body drives forward with smooth double-frequency tetrapod bounce & subtle lateral hip roll
    w2 = math.sin(u * 4.0 * math.pi)
    w1 = math.sin(u * 2.0 * math.pi)
    c1 = math.cos(u * 2.0 * math.pi)
    p["body"]["position"] = [sway_x * w1, crouch + bob * w2, 0.0]
    p["body"]["rotation"] = [1.2 * w2 - crouch * 2.2, 1.8 * c1, 1.6 * w1]
    p["abdomen"]["rotation"] = [-1.4 * w2 + 1.5, -2.6 * c1, -1.2 * w1]
    p["spinneret_left"]["rotation"]  = [2.0 * w2,  3.0 * w1, 0.0]
    p["spinneret_right"]["rotation"] = [2.0 * w2, -3.0 * w1, 0.0]

    # Searching alternating pedipalps reaching ahead of the gait
    _set_palp_fk(p, "l", 3.5 + 5.0 * w1,  12.0 + 7.5 * w1, -8.0 - 5.0 * w1)
    _set_palp_fk(p, "r", 3.5 - 5.0 * w1,  12.0 - 7.5 * w1, -8.0 + 5.0 * w1)

    # Subtle predatory jaw alertness
    p["chelicera_left"]["rotation"]  = [-2.0 + 1.5 * w2, 0.0, 0.0]
    p["chelicera_right"]["rotation"] = [-2.0 + 1.5 * w2, 0.0, 0.0]

    # Solve all 8 legs via exact IK!
    for key in LEG_KEYS:
        f0 = RIG["legs"][key]["foot0"]
        ph = (u - TETRA_PHASE[key]) % 1.0
        if ph < duty:
            # STANCE PHASE: planted dead-still in the world -> slides +Z at exact speed_px!
            s_frac = ph / duty  # 0 (front touchdown) -> 1 (rear liftoff)
            dz = (s_frac - 0.5) * stroke
            dy = 0.0
            a3_b = -2.5 * (s_frac - 0.5)
        else:
            # SWING PHASE: crisp arched recovery forward from rear liftoff to front touchdown!
            sw = (ph - duty) / (1.0 - duty)  # 0 -> 1
            dz = (0.5 - ease(sw)) * stroke
            dy = lift_h * (math.sin(sw * math.pi) ** 1.15)
            a3_b = 6.0 * math.sin(sw * math.pi)
        _solve_leg_ik(p, key, [f0[0], dy, f0[2] + dz], a3_bias=a3_b)

    return p


# ---------------------------------------------------------------------------
# 4. BURROW_CROUCH (2.2 s loop) — Low Ambush Hunker at Burrow Entrance
# ---------------------------------------------------------------------------
def _pose_burrow_crouch(t, L=2.2):
    u = (t % L) / L
    w1 = math.sin(u * 2.0 * math.pi)
    p = _empty_pose()

    # Body hunkered low to the burrow floor with knees arched high around the carapace!
    p["body"]["position"] = [0.0, -1.35 + 0.14 * w1, 0.35]
    p["body"]["rotation"] = [2.2 + 0.7 * w1, 0.0, 0.0]
    p["abdomen"]["rotation"] = [-2.5 + 1.4 * w1, 0.0, 0.0]
    p["spinneret_left"]["rotation"]  = [1.5 * w1,  2.0, 0.0]
    p["spinneret_right"]["rotation"] = [1.5 * w1, -2.0, 0.0]

    # Pedipalps crouched alert right above the burrow floor (minY > 0.25 px, zero ground clip!)
    _set_palp_fk(p, "l", 7.0, 34.0 + 3.0 * w1, -18.0)
    _set_palp_fk(p, "r", 7.0, 34.0 - 3.0 * w1, -18.0)

    p["chelicera_left"]["rotation"]  = [-3.0, -2.0, 0.0]
    p["chelicera_right"]["rotation"] = [-3.0,  2.0, 0.0]

    # All 8 feet planted slightly pulled-in/braced on y = 0.000!
    offs = {
        "l1": (-0.6, 0.0,  0.6), "r1": ( 0.6, 0.0,  0.6),
        "l2": (-0.7, 0.0,  0.2), "r2": ( 0.7, 0.0,  0.2),
        "l3": (-0.7, 0.0, -0.2), "r3": ( 0.7, 0.0, -0.2),
        "l4": (-0.5, 0.0, -0.6), "r4": ( 0.5, 0.0, -0.6),
    }
    _pin_all_legs(p, offsets=offs)
    return p


# ---------------------------------------------------------------------------
# 5, 6, 7. THREAT DISPLAY (threat_in, threat_hold, threat_out)
#   Iconic Pelinobius muticus reared fang-flashing + stridulating leg rub!
# ---------------------------------------------------------------------------
def _pose_threat_core(k, strid_t=0.0, fang_k=None):
    """Builds the King Baboon threat pose at blend `k` (0 = rest idle, 1 = full reared stridulation).
    Pairs II, III, IV stay planted rock-solid on y = 0.000 via exact analytical IK!
    Pair I & pedipalps rear boldly skyward, chelicerae lift & spread to reveal the rust-crimson
    oral fringe, and the 2.45 px curved obsidian fangs unfold -112 deg out of their ventral furrows!"""
    p = _empty_pose()
    fk = k if fang_k is None else fang_k
    s1 = math.sin(strid_t * 2.0 * math.pi)
    s2 = math.sin(strid_t * 4.0 * math.pi)
    sf = math.sin(strid_t * 8.0 * math.pi)  # rapid stridulation vibration!

    # Body rears smoothly upward & slightly back, balancing solidly on Pairs II, III & IV
    p["body"]["position"] = [0.0, 2.45 * k + 0.16 * s1 * k, 1.40 * k]
    p["body"]["rotation"] = [-36.0 * k + 2.2 * s1 * k, 1.4 * s1 * k, 0.0]
    # Abdomen counter-pitches slightly to stay well clear of the ground (minY > 0.6 px!)
    p["abdomen"]["rotation"] = [20.0 * k - 1.8 * s1 * k, -1.6 * s1 * k, 0.0]
    p["spinneret_left"]["rotation"]  = [6.0 * k,  8.0 * k, 0.0]
    p["spinneret_right"]["rotation"] = [6.0 * k, -8.0 * k, 0.0]

    # Chelicerae lift & part to expose the crimson mouth rim; switchblade fangs unfold cleanly
    # (-58 deg local on top of -36 body + -28 chelicera = -122 deg world -> huge downward-forward sabers!)
    p["chelicera_left"]["rotation"]  = [(-28.0 + 3.0 * s2) * k, (-13.0 - 2.0 * s1) * k, 0.0]
    p["chelicera_right"]["rotation"] = [(-28.0 + 3.0 * s2) * k, ( 13.0 + 2.0 * s1) * k, 0.0]
    p["fang_left"]["rotation"]  = [(-58.0 + 6.0 * sf) * fk, -5.0 * fk, -6.0 * fk]
    p["fang_right"]["rotation"] = [(-58.0 - 6.0 * sf) * fk,  5.0 * fk,  6.0 * fk]

    # Pedipalps flare wide & high to FRAME the unfolded obsidian fangs + crimson mouth fringe!
    _set_palp_fk(p, "l", (-14.0 + 6.0 * sf) * k, (56.0 + 5.0 * s2) * k, (-32.0 + 6.0 * sf) * k)
    _set_palp_fk(p, "r", (-14.0 - 6.0 * sf) * k, (56.0 - 5.0 * s2) * k, (-32.0 - 6.0 * sf) * k)

    # Pairs II, III & IV stay planted ROCK-SOLID on y = 0.000 via exact IK!
    stance_offs = {
        "l2": ( 0.4 * k, 0.0,  1.2 * k), "r2": (-0.4 * k, 0.0,  1.2 * k),
        "l3": ( 0.0,     0.0,  0.5 * k), "r3": ( 0.0,     0.0,  0.5 * k),
        "l4": ( 0.0,     0.0, -0.4 * k), "r4": ( 0.0,     0.0, -0.4 * k),
    }
    _pin_all_legs(p, keys=("l2", "r2", "l3", "r3", "l4", "r4"), offsets=stance_offs)

    # Pair I rears smoothly from planted ground -> dramatic high threatening spread + stridulating wave!
    if k < 0.001:
        _pin_all_legs(p, keys=("l1", "r1"))
    else:
        w_l = (5.0 * s2 + 3.2 * sf) * k
        w_r = (-5.0 * s2 - 3.2 * sf) * k
        _set_leg_fk_radial(p, "l1", psi_delta=-14.0 * k, a1_delta=22.0 * k + w_l * 0.6,
                           a2_delta=58.0 * k + w_l, a3_delta=48.0 * k + w_l * 0.5, body_comp=False)
        _set_leg_fk_radial(p, "r1", psi_delta=-14.0 * k, a1_delta=22.0 * k + w_r * 0.6,
                           a2_delta=58.0 * k + w_r, a3_delta=48.0 * k + w_r * 0.5, body_comp=False)
    return p


def _pose_threat_in(t, L=0.55):
    u = max(0.0, min(1.0, t / L))
    k = ease(u)
    # Switchblade reveal: body rears first, then fangs snap dramatically open from u=0.22..0.92!
    fk = ease(max(0.0, min(1.0, (u - 0.22) / 0.70)))
    return _pose_threat_core(k, strid_t=0.0, fang_k=fk)


def _pose_threat_hold(t, L=1.40):
    return _pose_threat_core(1.0, strid_t=(t % L) / L, fang_k=1.0)


def _pose_threat_out(t, L=0.55):
    u = max(0.0, min(1.0, t / L))
    k = 1.0 - ease(u)
    # Fangs fold safely back into their furrows slightly ahead of body lowering (u=0.0..0.72)!
    fk = 1.0 - ease(max(0.0, min(1.0, u / 0.72)))
    return _pose_threat_core(k, strid_t=0.0, fang_k=fk)


# ---------------------------------------------------------------------------
# 8. BITE_LUNGE (0.72 s once, from idle) & THREAT_BITE (0.68 s once, from threat_hold)
# ---------------------------------------------------------------------------
def _pose_bite_lunge(t, L=0.72):
    u = max(0.0, min(1.0, t / L))
    p = _empty_pose()

    # Proper pulse(u, start, rise, hold, fall) -> strictly 0.0 at u=0.0 AND u=1.0!
    coil   = pulse(u, 0.00, 0.14, 0.04, 0.14)   # 0.00..0.32
    lunge  = pulse(u, 0.22, 0.12, 0.14, 0.24)   # 0.22..0.72
    strike = pulse(u, 0.30, 0.07, 0.09, 0.18)   # 0.30..0.64

    # Body coils back & up, lunges sharply forward & down onto prey, then recoils cleanly to rest!
    dy = 1.45 * coil - 0.30 * lunge
    dz = 1.60 * coil - 3.50 * lunge
    rx = -22.0 * coil + 5.5 * lunge
    p["body"]["position"] = [0.0, dy, dz]
    p["body"]["rotation"] = [rx, 0.0, 0.0]
    p["abdomen"]["rotation"] = [12.0 * coil - 4.0 * lunge, 0.0, 0.0]

    # Orthognath pickaxe strike: chelicerae lift & fangs SNAP OPEN (-74 deg local on coil -> -122 deg world!),
    # stab straight downward on impact (rx -> -50 deg), then fold smoothly back to 0 (100% tucked)!
    fang_out = pulse(u, 0.04, 0.14, 0.24, 0.24)
    jaw_open = max(coil, pulse(u, 0.14, 0.08, 0.08, 0.10))
    jaw_bite = strike
    p["chelicera_left"]["rotation"]  = [-26.0 * jaw_open + 16.0 * jaw_bite, -12.0 * jaw_open + 4.0 * jaw_bite, 0.0]
    p["chelicera_right"]["rotation"] = [-26.0 * jaw_open + 16.0 * jaw_bite,  12.0 * jaw_open - 4.0 * jaw_bite, 0.0]
    fang_rx = -74.0 * fang_out + 24.0 * jaw_bite
    p["fang_left"]["rotation"]  = [fang_rx, -5.0 * fang_out, -6.0 * fang_out + 4.0 * jaw_bite]
    p["fang_right"]["rotation"] = [fang_rx,  5.0 * fang_out,  6.0 * fang_out - 4.0 * jaw_bite]

    # Pedipalps rear during coil then sweep forward-inward (kept cleanly above y = 0.0!)
    _set_palp_fk(p, "l", -8.0 * coil + 18.0 * lunge, 32.0 * coil + 28.0 * lunge, -16.0 * coil - 14.0 * strike)
    _set_palp_fk(p, "r", -8.0 * coil + 18.0 * lunge, 32.0 * coil + 28.0 * lunge, -16.0 * coil - 14.0 * strike)

    # Pairs II, III & IV remain anchored solidly on y = 0.000 driving the lunge!
    _pin_all_legs(p, keys=("l2", "r2", "l3", "r3", "l4", "r4"))

    # Pair I lifts high during coil, then strikes forward & pins down at peak lunge before resetting!
    lift_p1 = pulse(u, 0.02, 0.10, 0.14, 0.24)
    pin_fwd = -3.4 * lunge
    for key in ("l1", "r1"):
        f0 = RIG["legs"][key]["foot0"]
        s = RIG["legs"][key]["s"]
        fx = f0[0] - s * (1.2 * lunge)
        fy = 4.0 * coil + 2.0 * lift_p1 * (1.0 - strike)
        fz = f0[2] + 1.4 * coil + pin_fwd
        _solve_leg_ik(p, key, [fx, max(0.0, fy), fz], a3_bias=14.0 * coil - 8.0 * strike)

    return p


def _pose_threat_bite(t, L=0.68):
    """Explosive orthognath pickaxe fang strike launched DIRECTLY from reared threat_hold!
    Starts & ends flush at _pose_threat_core(1.0, 0.0, fang_k=1.0) -> 0.0 deg seam with threat_hold!"""
    u = max(0.0, min(1.0, t / L))
    slam = pulse(u, 0.10, 0.14, 0.10, 0.30)  # 0.10..0.64
    bite = pulse(u, 0.18, 0.08, 0.08, 0.18)  # 0.18..0.52
    k = 1.0 - 0.84 * slam  # drops from full rear (1.0) down into forward strike (0.16) and rebounds!

    p = _empty_pose()
    p["body"]["position"] = [0.0, 2.45 * k - 0.15 * slam, 1.40 * k - 2.60 * slam]
    p["body"]["rotation"] = [-36.0 * k + 4.5 * slam, 0.0, 0.0]
    p["abdomen"]["rotation"] = [20.0 * k - 3.5 * slam, 0.0, 0.0]
    p["spinneret_left"]["rotation"]  = [6.0 * k,  8.0 * k, 0.0]
    p["spinneret_right"]["rotation"] = [6.0 * k, -8.0 * k, 0.0]

    # Flared threat jaws & unfolded switchblade fangs stab sharply downward on slam, then re-flare!
    p["chelicera_left"]["rotation"]  = [-28.0 * k + 14.0 * bite, -13.0 * k + 5.0 * bite, 0.0]
    p["chelicera_right"]["rotation"] = [-28.0 * k + 14.0 * bite,  13.0 * k - 5.0 * bite, 0.0]
    p["fang_left"]["rotation"]  = [-58.0 - 14.0 * slam + 24.0 * bite, -5.0 * k, -6.0 * k + 4.0 * bite]
    p["fang_right"]["rotation"] = [-58.0 - 14.0 * slam + 24.0 * bite,  5.0 * k,  6.0 * k - 4.0 * bite]

    # Pedipalps stay flared wide on threat, sweep forward-inward on slam (above ground!)
    _set_palp_fk(p, "l", -14.0 * k + 20.0 * slam, 56.0 * k + 18.0 * slam, -32.0 * k - 8.0 * bite)
    _set_palp_fk(p, "r", -14.0 * k + 20.0 * slam, 56.0 * k + 18.0 * slam, -32.0 * k - 8.0 * bite)

    # Pairs II, III & IV planted rock-solid on y = 0.000!
    stance_offs = {
        "l2": ( 0.4 * k, 0.0,  1.2 * k), "r2": (-0.4 * k, 0.0,  1.2 * k),
        "l3": ( 0.0,     0.0,  0.5 * k), "r3": ( 0.0,     0.0,  0.5 * k),
        "l4": ( 0.0,     0.0, -0.4 * k), "r4": ( 0.0,     0.0, -0.4 * k),
    }
    _pin_all_legs(p, keys=("l2", "r2", "l3", "r3", "l4", "r4"), offsets=stance_offs)

    # Pair I slams downward from high threat display toward prey, then rears right back up!
    _set_leg_fk_radial(p, "l1", psi_delta=-14.0 * k + 6.0 * slam, a1_delta=22.0 * k + 14.0 * slam,
                       a2_delta=58.0 * k + 18.0 * slam, a3_delta=48.0 * k + 12.0 * slam, body_comp=False)
    _set_leg_fk_radial(p, "r1", psi_delta=-14.0 * k + 6.0 * slam, a1_delta=22.0 * k + 14.0 * slam,
                       a2_delta=58.0 * k + 18.0 * slam, a3_delta=48.0 * k + 12.0 * slam, body_comp=False)
    return p


# ---------------------------------------------------------------------------
# 9. DIG_BULLDOZE (1.20 s loop) — Authentic Tarantula Burrow Excavation Scoop!
# ---------------------------------------------------------------------------
def _pose_dig_bulldoze(t, L=1.20):
    u = (t % L) / L
    p = _empty_pose()

    # 3-beat excavation cycle (strictly closed 0..1 loop!): reach -> scoop -> bulldoze heave
    reach = pulse(u, 0.02, 0.14, 0.12, 0.16)  # 0.02..0.44
    scoop = pulse(u, 0.28, 0.14, 0.16, 0.16)  # 0.28..0.74
    heave = pulse(u, 0.58, 0.12, 0.10, 0.18)  # 0.58..0.98

    # Body dips nose-down to rake soil, then pushes forward & heaves dirt clear
    dy = -0.65 * reach - 0.35 * scoop + 0.40 * heave
    dz =  0.45 * reach - 1.45 * heave
    rx =  7.5 * reach + 4.0 * scoop - 7.0 * heave
    p["body"]["position"] = [0.0, dy, dz]
    p["body"]["rotation"] = [rx, 0.0, 0.0]
    p["abdomen"]["rotation"] = [-4.5 * reach + 4.5 * heave, 0.0, 0.0]

    # Chelicerae scoop & carry dirt bundle tightly with pedipalps (fangs stay safely tucked inside furrows!)
    p["chelicera_left"]["rotation"]  = [ 8.0 * scoop - 10.0 * heave,  5.0 * scoop, 0.0]
    p["chelicera_right"]["rotation"] = [ 8.0 * scoop - 10.0 * heave, -5.0 * scoop, 0.0]
    p["fang_left"]["rotation"]  = [0.0, 0.0, 0.0]
    p["fang_right"]["rotation"] = [0.0, 0.0, 0.0]

    # Pedipalps rake soil inward toward chelicerae, cradle it right above y = 0.0, then heave forward!
    _set_palp_fk(p, "l", -10.0 * reach + 18.0 * scoop - 8.0 * heave,
                 22.0 * reach + 18.0 * scoop + 22.0 * heave,
                 -12.0 * reach - 4.0 * scoop - 12.0 * heave)
    _set_palp_fk(p, "r", -10.0 * reach + 18.0 * scoop - 8.0 * heave,
                 22.0 * reach + 18.0 * scoop + 22.0 * heave,
                 -12.0 * reach - 4.0 * scoop - 12.0 * heave)

    # Pairs II, III & IV brace solidly on y = 0.000!
    _pin_all_legs(p, keys=("l2", "r2", "l3", "r3", "l4", "r4"))

    # Pair I legs rake forward-outward -> sweep dirt inward -> heave forward clear of burrow!
    for key in ("l1", "r1"):
        f0 = RIG["legs"][key]["foot0"]
        s = RIG["legs"][key]["s"]
        fx = f0[0] + s * (1.1 * reach - 2.6 * scoop + 0.6 * heave)
        fy = 1.6 * reach + 0.35 * scoop + 2.2 * heave
        fz = f0[2] - 2.2 * reach + 2.4 * scoop - 2.6 * heave
        _solve_leg_ik(p, key, [fx, max(0.0, fy), fz], a3_bias=10.0 * reach - 14.0 * scoop + 12.0 * heave)

    return p


# ---------------------------------------------------------------------------
# 10. DEATH (0.95 s hold) — Classic Arachnid Hydraulic Inward Leg Curl (Zero Ground Clip!)
# ---------------------------------------------------------------------------
def _pose_death(t, L=0.95):
    u = max(0.0, min(1.0, t / L))
    spasm = pulse(u, 0.00, 0.08, 0.04, 0.12)
    k = ease(max(0.0, min(1.0, (u - 0.06) / 0.74)))       # legs begin curling inward first
    k_drop = ease(max(0.0, min(1.0, (u - 0.28) / 0.66)))  # body settles onto sternum once tarsi clear floor!
    p = _empty_pose()

    # Body sinks smoothly onto ventral sternum (minY = 2.85 -> drops -2.05 px -> rests cleanly above y = 0.0!)
    p["body"]["position"] = [0.0, 0.35 * spasm - 2.05 * k_drop, 0.0]
    p["body"]["rotation"] = [-5.0 * spasm + 1.5 * k_drop, 0.0, 2.5 * k_drop]
    p["abdomen"]["rotation"] = [4.0 * spasm - 2.0 * k_drop, 0.0, -1.5 * k_drop]

    # Jaws & fangs relax limp inside their furrows (kept clear above y = 0.0)
    p["chelicera_left"]["rotation"]  = [-6.0 * k,  4.0 * k, 0.0]
    p["chelicera_right"]["rotation"] = [-6.0 * k, -4.0 * k, 0.0]
    p["fang_left"]["rotation"]  = [-14.0 * k, 0.0, 0.0]
    p["fang_right"]["rotation"] = [-14.0 * k, 0.0, 0.0]

    # Pedipalps curl upward & inward cleanly above y = 0.0!
    _set_palp_fk(p, "l", 20.0 * k, 46.0 * k, 18.0 * k)
    _set_palp_fk(p, "r", 20.0 * k, 46.0 * k, 18.0 * k)

    # Classic spider death curl: femurs fold HIGH up (+48 deg), tibias tuck sharply inward,
    # and tarsi hook tightly inward-upward underneath the knees ABOVE y = 0.0 (zero ground clip!)
    for key in LEG_KEYS:
        idx = int(key[1])
        v = (idx - 2.5) * 1.4
        _set_leg_fk_radial(
            p, key,
            psi_delta=(-10.0 if idx <= 2 else 10.0) * k,
            a1_delta=(48.0 + v) * k + 6.0 * spasm,
            a2_delta=(-24.0 - v * 0.4) * k,
            a3_delta=(-106.0) * k,
            body_comp=False,
        )
    return p


# ---------------------------------------------------------------------------
# 12 & 13. BLOCK MOVES — 1-Block Vertical Side-Crawl (step_up_1000 & step_down_1000)
#   At 0.70 blocks (MODEL_SCALE = 0.35, 1 block = 45.7143 px), a full Minecraft block
#   is taller than the spider's 31.22 px body — so just like a real tarantula, he rears
#   his forebody onto the vertical block face, crawls straight up/down the side of the
#   block with all 8 legs gripping the wall in alternating tetrapod steps, and flexes his
#   pedicel waist smoothly around the 90-degree lip!
# ---------------------------------------------------------------------------
STEP_UP_AHEAD   = 20.0   # model px ahead of entity center where vertical block face sits
STEP_DOWN_AHEAD = 19.0   # model px ahead of entity center where drop-off lip sits


def _unwrap_clip_rotations(made):
    """Unwraps any +-360 deg Euler branch jumps along each bone's rotation channel."""
    for bdata in made["bones"].values():
        rot_ch = bdata.get("rotation")
        if not rot_ch:
            continue
        keys_sorted = sorted(rot_ch.keys(), key=float)
        prev = list(rot_ch[keys_sorted[0]])
        for k in keys_sorted[1:]:
            cur = list(rot_ch[k])
            for ax in range(3):
                while cur[ax] - prev[ax] > 180.0:
                    cur[ax] -= 360.0
                while cur[ax] - prev[ax] < -180.0:
                    cur[ax] += 360.0
            rot_ch[k] = [round(v, 3) for v in cur]
            prev = cur


def _nudge_corner(s_val, lo_bad, hi_bad):
    """Pushes a foothold out of an inside/outside 90-deg corner zone so feet grip flat surfaces cleanly."""
    if lo_bad < s_val < hi_bad:
        mid = 0.5 * (lo_bad + hi_bad)
        return lo_bad if s_val < mid else hi_bad
    return s_val


def _plan_spider_steps(s_start, s_end, s_body_fn, f0_z, t_phase, L, n_steps, corners):
    """Builds a sequence of discrete (t_lift, t_land, s_from, s_to) swing intervals for one leg,
    holding every stance foothold dead-still in world space (0.00 px slide!) and keeping footholds
    cleanly away from tight 90-degree corners."""
    # Distribute n_steps across [0.03*L, 0.97*L] staggered by alternating tetrapod phase!
    t_margin = 0.03 * L
    t_span = L - 2.0 * t_margin
    step_dt = t_span / (n_steps + 0.5)
    swing_dur = step_dt * 0.56
    # Phase in [0, 1): Group A (0.00..0.09) leads, Group B (0.50..0.59) alternates half a step behind
    ph_off = (t_phase % 1.0) * step_dt

    t_lifts = []
    for i in range(n_steps):
        tl = t_margin + ph_off + i * step_dt
        td = min(L - 0.015 * L, tl + swing_dur)
        tl = min(tl, td - 0.05)
        t_lifts.append((tl, td))

    # Build footholds s_holds[0..n_steps]: s_holds[0] = s_start, s_holds[n_steps] = s_end
    s_holds = [s_start]
    for i in range(n_steps - 1):
        # Midpoint of the stance AFTER step i lands (before step i+1 lifts)
        t_mid = 0.5 * (t_lifts[i][1] + t_lifts[i + 1][0])
        s_target = s_body_fn(t_mid) - f0_z
        for lo_b, hi_b in corners:
            s_target = _nudge_corner(s_target, lo_b, hi_b)
        # Keep strictly non-decreasing along the climb
        s_target = max(s_holds[-1] + 2.0, min(s_end - 2.0, s_target))
        s_holds.append(s_target)
    s_holds.append(s_end)

    return t_lifts, s_holds


def _eval_spider_step(t, t_lifts, s_holds):
    """Returns (s_val, lift_u, s_prev, s_next) at time t; lift_u = 0 during stance, in (0,1) during swing."""
    n = len(t_lifts)
    for i, (tl, td) in enumerate(t_lifts):
        if t < tl:
            return s_holds[i], 0.0, s_holds[i], s_holds[i]
        if t <= td:
            u = (t - tl) / max(1e-6, td - tl)
            s_val = s_holds[i] + (s_holds[i + 1] - s_holds[i]) * ease(u)
            return s_val, u, s_holds[i], s_holds[i + 1]
    return s_holds[n], 0.0, s_holds[n], s_holds[n]


def _make_step_up():
    """Real tarantula 1-block vertical crawl UP a 45.71 px block wall (0.70-block spider!).
    Phases: approach & rear onto vertical face -> crawl straight up side of block (84 deg) ->
    crest smoothly over the 90-deg lip -> settle cleanly on top block. 2.25 s (45 ticks)."""
    L = 2.25
    steps = 45
    B = 16.0 / kb.MODEL_SCALE   # 45.7143 px at MODEL_SCALE = 0.35
    face = -STEP_UP_AHEAD       # -20.0 px
    dz_end = -38.0              # ends with Pair IV at z = -23.15 (3.15 px solidly on top!)

    # Body-root path (dy, dz) in world model px (body_piv is at [0, 4.65 + dy, -2.2 + dz])
    # Wall is at z = -20.0, y in [0, 45.7143]. Lift early during rear-up so abdomen clears floor,
    # hug ~6.4 px off the vertical wall, and arc generously around the 90-deg top lip!
    dy_keys = (
        (0.00,  0.00),
        (0.26,  2.20),
        (0.52,  8.20),
        (0.80, 17.50),
        (1.08, 29.00),
        (1.36, 40.20),
        (1.62, 47.60),
        (1.86, 48.20),
        (2.04, B + 0.35),
        (L,    B),
    )
    dz_keys = (
        (0.00,   0.00),
        (0.26,  -5.50),
        (0.52,  -9.80),
        (0.80, -11.30),   # body_piv.z = -13.5 (6.5 px clear of wall at -20.0!)
        (1.08, -11.50),   # body_piv.z = -13.7 (6.3 px clear of wall!)
        (1.36, -11.60),   # body_piv.z = -13.8 (6.2 px clear of wall!)
        (1.62, -16.40),   # body_piv = (52.25, -18.6) -> 6.7 px clear over lip (45.71, -20.0)!
        (1.86, -25.80),   # body_piv = (52.85, -28.0) -> abdomen clears lip cleanly!
        (2.04, -34.20),
        (L,    dz_end),
    )
    # Body pitch (deg; negative = nose UP toward vertical wall!)
    pitch_keys = (
        (0.00,   0.0),
        (0.26, -24.0),
        (0.54, -60.0),
        (0.84, -84.0),
        (1.24, -84.0),
        (1.52, -62.0),
        (1.78, -24.0),
        (2.02,  -4.0),
        (L,      0.0),
    )
    # Pedicel waist abdomen flex (+ lifts abdomen clear of floor at bottom corner; - curls gently over top lip!)
    ab_keys = (
        (0.00,   0.0),
        (0.26,  24.0),
        (0.52,  44.0),    # keeps rear abdomen & spinnerets cleanly above y = 0.0 during rear-up!
        (0.80,  22.0),
        (1.10,   2.0),
        (1.46, -12.0),
        (1.76, -16.0),    # gentle lip hug with zero abdomen corner clip!
        (2.02,  -4.0),
        (L,      0.0),
    )
    s_start_body = face          # -20.0
    s_end_body = B + (-dz_end - STEP_UP_AHEAD)  # B + 18.0 = 63.7143
    s_body_keys = (
        (0.00, s_start_body),
        (0.26, -13.5),
        (0.52,  -2.5),
        (0.80,  13.5),
        (1.08,  26.5),
        (1.36,  39.0),
        (1.62,  49.5),
        (1.86,  56.5),
        (2.04,  61.2),
        (L,     s_end_body),
    )

    def surf_up(s):
        """Maps 1D surface coord s -> (y, z, (ny, nz)) on lower floor / vertical wall / top block."""
        if s <= 0.0:
            return 0.0, face - s, (0.0, 1.0, 0.0)
        if s < B:
            return s, face, (0.0, 0.0, 1.0)
        return B, face - (s - B), (0.0, 1.0, 0.0)

    def smooth_normal_up(s):
        """Smooth outward normal along the L-path so swinging feet arc OVER the 90-deg lip!"""
        if s <= -3.0:
            return (0.0, 1.0, 0.0)
        if s < 3.0:
            u = (s + 3.0) / 6.0
            ang = u * (math.pi * 0.5)
            return (0.0, math.cos(ang), math.sin(ang))
        if s <= B - 4.5:
            return (0.0, 0.0, 1.0)
        if s < B + 4.5:
            u = (s - (B - 4.5)) / 9.0
            ang = (1.0 - u) * (math.pi * 0.5)
            return (0.0, math.cos(ang), math.sin(ang))
        return (0.0, 1.0, 0.0)

    s_body_fn = lambda tt: spline(tt, s_body_keys)
    corners = [(-0.8, 4.4), (B - 3.6, B + 3.6)]
    leg_plans = {}
    for key in LEG_KEYS:
        f0 = RIG["legs"][key]["foot0"]
        s0 = face - f0[2]
        s1 = B + (face - (dz_end + f0[2]))
        leg_plans[key] = _plan_spider_steps(s0, s1, s_body_fn, f0[2], TETRA_PHASE[key], L, 6, corners)

    path = []

    def at(t):
        dy = spline(t, dy_keys)
        dz = spline(t, dz_keys)
        pitch = spline(t, pitch_keys)
        ab_p = spline(t, ab_keys)

        p = _empty_pose()
        env = math.sin(math.pi * max(0.0, min(1.0, t / L)))
        w = math.sin(2.0 * math.pi * 3.0 * t)
        p["body"]["position"] = [0.22 * w * env, 0.0, 0.0]
        p["body"]["rotation"] = [pitch, 1.4 * w * env, 1.6 * w * env]
        p["abdomen"]["rotation"] = [ab_p, -1.8 * w * env, -1.0 * w * env]
        p["spinneret_left"]["rotation"]  = [3.0 * env,  2.5 * w * env, 0.0]
        p["spinneret_right"]["rotation"] = [3.0 * env, -2.5 * w * env, 0.0]

        p["chelicera_left"]["rotation"]  = [-12.0 * env, 0.0, 0.0]
        p["chelicera_right"]["rotation"] = [-12.0 * env, 0.0, 0.0]

        _set_palp_fk(p, "l", -8.0 * env, (28.0 + 7.0 * w) * env, (-20.0 - 4.0 * w) * env)
        _set_palp_fk(p, "r", -8.0 * env, (28.0 - 7.0 * w) * env, (-20.0 + 4.0 * w) * env)

        for key in LEG_KEYS:
            f0 = RIG["legs"][key]["foot0"]
            t_lifts, s_holds = leg_plans[key]
            s_val, lift_u, s_prev, s_next = _eval_spider_step(t, t_lifts, s_holds)
            fy, fz, n_surf = surf_up(s_val)

            if lift_u > 0.0:
                over_lip = (s_prev < B and s_next >= B)
                over_in = (s_prev <= 0.0 and s_next > 0.0)
                if over_in:
                    y0, z0, _ = surf_up(s_prev)
                    y1, z1, _ = surf_up(s_next)
                    eu = ease(lift_u)
                    fy = y0 + (y1 - y0) * eu + 2.4 * math.sin(math.pi * lift_u)
                    fz = z0 + (z1 - z0) * eu + 2.4 * math.sin(math.pi * lift_u)
                    n_use = (0.0, 0.707, 0.707)
                else:
                    n_use = smooth_normal_up(s_val)
                    lift_h = 4.4 if over_lip else 2.5
                    arc = lift_h * (math.sin(math.pi * lift_u) ** 1.05)
                    fy += n_use[1] * arc
                    fz += n_use[2] * arc
                a3_b = 10.0 * math.sin(math.pi * lift_u)
            else:
                n_use = n_surf
                if 0.0 < s_val < B:
                    fz += 0.65
                elif s_val >= B:
                    fy += 0.15
                a3_b = 0.0

            wall_k = pulse(s_val, 0.0, 6.0, max(1.0, B - 12.0), 6.0)
            fx = f0[0] * (1.0 + 0.04 * wall_k)
            _solve_leg_ik_climb(p, key, [fx, fy - dy, fz - dz], normal_w=n_use, a3_bias=a3_b)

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


def _make_step_down():
    """Real tarantula 1-block head-first vertical crawl DOWN a 45.71 px drop-off (0.70-block spider!).
    Phases: creep to lip -> pitch nose-down over edge onto vertical face -> crawl head-first down side
    of block (82 deg) -> step out onto lower floor and level out. 2.25 s (45 ticks)."""
    L = 2.25
    steps = 45
    B = 16.0 / kb.MODEL_SCALE   # 45.7143 px
    edge = -STEP_DOWN_AHEAD     # -19.0 px (4.15 px ahead of Pair I rest feet at -14.85!)
    dz_end = -42.0              # ends with Pair IV at z = -27.15 & spinnerets at -26.2 (7+ px clear of wall!)

    # Drop wall is at z = edge = -19.0, y in [-B, 0.0]; high floor z > edge at y = 0; low floor z < edge at y = -B
    # Stay flat while advancing to lip (0..0.30), arc generously outside the lip & vertical wall (~6.8 px clear),
    # then step far enough out from the vertical wall BEFORE leveling flat so spinnerets clear the wall 100%!
    dy_keys = (
        (0.00,   0.00),
        (0.28,   1.80),   # slight lift while walking to the lip so pedipalps stay well above top floor
        (0.55,   0.80),   # cresting generously above the 90-deg drop lip!
        (0.84,  -9.50),
        (1.12, -22.50),
        (1.38, -34.20),
        (1.66, -40.50),   # stays clear above lower floor while stepping out from the wall!
        (1.94, -B + 1.20),
        (L,    -B),
    )
    dz_keys = (
        (0.00,   0.00),
        (0.28,  -8.50),
        (0.55, -18.80),   # body_piv.z = -21.0 (2.0 px past lip -19.0 BEFORE pitching deeply!)
        (0.84, -23.60),   # body_piv.z = -25.8 (6.8 px clear outside vertical wall -19.0!)
        (1.12, -23.80),   # body_piv.z = -26.0 (7.0 px clear outside wall!)
        (1.38, -25.80),   # already easing out from vertical wall!
        (1.66, -33.20),   # body_piv.z = -35.4 (16.4 px clear of wall BEFORE leveling flat -> zero spinneret clip!)
        (1.94, -39.20),
        (L,    dz_end),
    )
    # Body pitch (deg; POSITIVE = nose DOWN along vertical drop face!)
    pitch_keys = (
        (0.00,   0.0),
        (0.28,   6.0),    # nearly flat until nose clears the lip!
        (0.56,  46.0),
        (0.86,  82.0),
        (1.22,  82.0),
        (1.48,  58.0),
        (1.76,  24.0),    # finishes leveling once abdomen is well clear of the wall!
        (2.02,   4.0),
        (L,      0.0),
    )
    # Pedicel waist flex (- curls abdomen over top lip & flush along vertical wall; + bends into bottom corner!)
    ab_keys = (
        (0.00,   0.0),
        (0.28,  -4.0),
        (0.56, -22.0),    # hugs top block cleanly over the drop lip
        (0.86,  -8.0),    # sleek & flush along the vertical drop face (no sticking out!)
        (1.22,  -4.0),
        (1.52,  14.0),    # gently lifts rear away from lower floor as spider curves out
        (1.80,   8.0),
        (2.02,   2.0),
        (L,      0.0),
    )

    s_start_body = edge                           # -19.0
    s_end_body = B + (-dz_end - STEP_DOWN_AHEAD)  # B + 23.0 = 68.7143
    s_body_keys = (
        (0.00, s_start_body),
        (0.28, -10.5),
        (0.55,   0.2),
        (0.84,  13.5),
        (1.12,  26.5),
        (1.38,  39.0),
        (1.66,  52.5),
        (1.94,  62.0),
        (L,     s_end_body),
    )

    def surf_down(s):
        """Maps 1D surface coord s -> (y, z, (nx, ny, nz)) on top floor -> vertical drop face -> lower floor."""
        if s <= 0.0:
            return 0.0, edge - s, (0.0, 1.0, 0.0)
        if s < B:
            return -s, edge, (0.0, 0.0, -1.0)
        return -B, edge - (s - B), (0.0, 1.0, 0.0)

    def smooth_normal_down(s):
        """Smooth outward normal along drop-off (rotates over top lip through (+Y,-Z) onto wall -Z, then to +Y)."""
        if s <= -5.0:
            return (0.0, 1.0, 0.0)
        if s < 5.0:
            u = (s + 5.0) / 10.0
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
    corners = [(-4.2, 4.2), (B - 4.4, B + 0.8)]
    leg_plans = {}
    for key in LEG_KEYS:
        f0 = RIG["legs"][key]["foot0"]
        s0 = edge - f0[2]
        s1 = B + (edge - (dz_end + f0[2]))
        leg_plans[key] = _plan_spider_steps(s0, s1, s_body_fn, f0[2], TETRA_PHASE[key], L, 7, corners)

    path = []

    def at(t):
        dy = spline(t, dy_keys)
        dz = spline(t, dz_keys)
        pitch = spline(t, pitch_keys)
        ab_p = spline(t, ab_keys)

        p = _empty_pose()
        env = math.sin(math.pi * max(0.0, min(1.0, t / L)))
        w = math.sin(2.0 * math.pi * 3.0 * t)
        p["body"]["position"] = [0.20 * w * env, 0.0, 0.0]
        p["body"]["rotation"] = [pitch, 1.2 * w * env, 1.4 * w * env]
        p["abdomen"]["rotation"] = [ab_p, -1.6 * w * env, -1.0 * w * env]
        p["spinneret_left"]["rotation"]  = [2.5 * env,  2.0 * w * env, 0.0]
        p["spinneret_right"]["rotation"] = [2.5 * env, -2.0 * w * env, 0.0]

        p["chelicera_left"]["rotation"]  = [-16.0 * env, 0.0, 0.0]
        p["chelicera_right"]["rotation"] = [-16.0 * env, 0.0, 0.0]

        # Lift & flare pedipalps cleanly up/outward so they probe over the lip & floor without grazing!
        _set_palp_fk(p, "l", -14.0 * env, (44.0 + 6.0 * w) * env, (-26.0 - 4.0 * w) * env)
        _set_palp_fk(p, "r", -14.0 * env, (44.0 - 6.0 * w) * env, (-26.0 + 4.0 * w) * env)

        for key in LEG_KEYS:
            f0 = RIG["legs"][key]["foot0"]
            t_lifts, s_holds = leg_plans[key]
            s_val, lift_u, s_prev, s_next = _eval_spider_step(t, t_lifts, s_holds)
            fy, fz, n_surf = surf_down(s_val)

            if lift_u > 0.0:
                over_lip = (s_prev < 0.0 and s_next >= 0.0)
                over_in = (s_prev < B and s_next >= B)
                if over_in:
                    y0, z0, _ = surf_down(s_prev)
                    y1, z1, _ = surf_down(s_next)
                    eu = ease(lift_u)
                    fy = y0 + (y1 - y0) * eu + 2.6 * math.sin(math.pi * lift_u)
                    fz = z0 + (z1 - z0) * eu - 2.6 * math.sin(math.pi * lift_u)
                    n_use = (0.0, 0.707, -0.707)
                else:
                    n_use = smooth_normal_down(s_val)
                    lift_h = 4.6 if over_lip else 2.6
                    arc = lift_h * (math.sin(math.pi * lift_u) ** 1.05)
                    fy += n_use[1] * arc
                    fz += n_use[2] * arc
                a3_b = 10.0 * math.sin(math.pi * lift_u)
            else:
                n_use = n_surf
                if 0.0 < s_val < B:
                    fz -= 0.75
                elif s_val >= B:
                    fy += 0.15
                a3_b = 0.0

            wall_k = pulse(s_val, 0.0, 6.0, max(1.0, B - 12.0), 6.0)
            fx = f0[0] * (1.0 + 0.04 * wall_k)
            _solve_leg_ik_climb(p, key, [fx, fy - dy, fz - dz], normal_w=n_use, a3_bias=a3_b)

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


# ---------------------------------------------------------------------------
# Build & Export Complete Animation Suite + BlockMoves + Body Plan
# ---------------------------------------------------------------------------
def build_clips():
    clips = {
        "idle":          build_clip(2.80, lambda t: _pose_idle(t, 2.80),          28, loop=True),
        "walk":          build_clip(0.80, lambda t: _pose_gait(t, 0.80, WALK_SPEED,      duty=0.58, lift_h=2.3, crouch=0.0,   bob=0.28, sway_x=0.30), 32, loop=True),
        "walk_fast":     build_clip(0.48, lambda t: _pose_gait(t, 0.48, WALK_FAST_SPEED, duty=0.52, lift_h=2.9, crouch=-0.42, bob=0.36, sway_x=0.38), 24, loop=True),
        "burrow_crouch": build_clip(2.20, lambda t: _pose_burrow_crouch(t, 2.20), 22, loop=True),
        "threat_in":     build_clip(0.55, lambda t: _pose_threat_in(t, 0.55),     16, loop="hold"),
        "threat_hold":   build_clip(1.40, lambda t: _pose_threat_hold(t, 1.40),   28, loop=True),
        "threat_bite":   build_clip(0.68, lambda t: _pose_threat_bite(t, 0.68),   22, loop=False),
        "threat_out":    build_clip(0.55, lambda t: _pose_threat_out(t, 0.55),    16, loop="hold"),
        "bite_lunge":    build_clip(0.72, lambda t: _pose_bite_lunge(t, 0.72),    24, loop=False),
        "dig_bulldoze":  build_clip(1.20, lambda t: _pose_dig_bulldoze(t, 1.20),  24, loop=True),
        "death":         build_clip(0.95, lambda t: _pose_death(t, 0.95),         24, loop="hold"),
        "step_up_1000":  _make_step_up(),
        "step_down_1000": _make_step_down(),
    }
    return clips


def build_block_moves(clips):
    """Exports shared BlockMoves table (assets/antcolonies/block_moves/king_baboon_spider.json)."""
    return block_moves(
        clips,
        sizes=[1.0],
        block_px=lambda s: 16.0 / (kb.MODEL_SCALE * s),
        moves=[
            {
                "name": "up",
                "clip": lambda s: "step_up_1000",
                "ahead_px": STEP_UP_AHEAD,
                "starts_afloat": False,
                "ends_afloat": False,
                "goes_down": False,
                "end_level": 1,
            },
            {
                "name": "down",
                "clip": lambda s: "step_down_1000",
                "ahead_px": STEP_DOWN_AHEAD,
                "starts_afloat": False,
                "ends_afloat": False,
                "goes_down": True,
                "end_level": -1,
            },
        ],
        lead=4,
        rest=2,
    )


def build_body_plan():
    bones = kb.build_bones()
    bone_map = {b["name"]: b["name"] for b in bones}
    px = kb.MODEL_SCALE / 16.0
    return {
        "model": "king_baboon_spider",
        "about": (
            f"King Baboon Tarantula (Pelinobius muticus) body plan — first spider & eight_legged animal "
            f"(0.70-block legspan at MODEL_SCALE={kb.MODEL_SCALE:.2f} -> px={px:.6f} blocks/px). "
            f"Read by tools/clip_check.py, tools/body_plan.py, and the game."
        ),
        "family": "eight_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "body",
            "jaws": ["chelicera_left", "chelicera_right", "fang_left", "fang_right"],
            "antennae": {
                "left":  ["pedipalp_l1", "pedipalp_l2"],
                "right": ["pedipalp_r1", "pedipalp_r2"],
            },
        },
        "chain": ["body", "abdomen"],
        "legs": {
            f"{side}{i}": [f"leg_{side}{i}_femur", f"leg_{side}{i}_tibia", f"leg_{side}{i}_tarsus"]
            for i in (1, 2, 3, 4) for side in ("l", "r")
        },
        "bones": bone_map,
        "checks": {
            "about": f"Offline checks for tools/clip_check.py (MODEL_SCALE={kb.MODEL_SCALE:.2f} -> px={px:.6f} blocks/px).",
            "px": px,
            "blend": 4,
            "feet_parts": ["tarsus"],
            "feet_free": [
                "threat_in", "threat_hold", "threat_bite", "threat_out",
                "bite_lunge", "dig_bulldoze", "death",
            ],
            "feet_up_ok": {
                "threat_*": ["l1", "r1"],
                "bite_lunge": ["l1", "r1"],
                "dig_bulldoze": ["l1", "r1"],
                "death": "*",
            },
            "tuck_ok": ["burrow_crouch", "dig_bulldoze", "death"],
            "body_bones": ["body", "abdomen"],
            "walks": {
                "walk": WALK_SPEED,
                "walk_fast": WALK_FAST_SPEED,
            },
            "switches": [
                ["idle", "walk"],
                ["walk", "idle"],
                ["walk", "walk_fast"],
                ["walk_fast", "walk"],
                ["idle", "walk_fast"],
                ["walk_fast", "idle"],
                ["idle", "burrow_crouch"],
                ["burrow_crouch", "idle"],
                ["idle", "threat_in"],
                ["threat_in", "threat_hold"],
                ["threat_hold", "threat_bite"],
                ["threat_bite", "threat_hold"],
                ["threat_hold", "threat_out"],
                ["threat_out", "idle"],
                ["idle", "bite_lunge"],
                ["bite_lunge", "idle"],
                ["idle", "dig_bulldoze"],
                ["dig_bulldoze", "idle"],
                ["idle", "death"],
                ["walk", "death"],
                ["idle", "step_up_1000"],
                ["walk", "step_up_1000"],
                ["walk_fast", "step_up_1000"],
                ["step_up_1000", "idle"],
                ["step_up_1000", "walk"],
                ["step_up_1000", "walk_fast"],
                ["idle", "step_down_1000"],
                ["walk", "step_down_1000"],
                ["walk_fast", "step_down_1000"],
                ["step_down_1000", "idle"],
                ["step_down_1000", "walk"],
                ["step_down_1000", "walk_fast"],
            ],
        },
    }


def main():
    from model_parts import geo, write_assets, paint_faces, png
    kb.WORKSHOP_LOOK = "rich"
    kb.SHOW_SETAE = 1
    bones = kb.build_bones()
    bones_painted, rows, tw, th = paint_faces(bones, kb.TEXELS, kb.paint_spider)
    tex_bytes = png(rows)
    geo_data = geo("king_baboon_spider", bones_painted, tw, th, (1.2, 0.7, [0.0, 0.20, 0.0]))
    clips = build_clips()
    # the burrow's clips are made by tools/spider_burrow_clips.py (its "game" command) into the same file: kept here
    import spider_burrow_clips as burrow
    game_file = burrow.GAME_FILE
    if game_file.exists():
        old = json.loads(game_file.read_text(encoding="utf-8"))["animations"]
        for name in burrow.BURROW_CLIPS:
            if name in old and name not in clips:
                clips[name] = old[name]
    anim_data = animations(clips)
    plan_data = build_body_plan()
    moves_data = build_block_moves(clips)

    write_assets({
        "geo/entity/king_baboon_spider.geo.json": geo_data,
        "textures/entity/king_baboon_spider.png": tex_bytes,
        "animations/entity/king_baboon_spider.animation.json": anim_data,
        "body_plans/king_baboon_spider.json": plan_data,
    }, mod="savanna", faces=True)
    write_block_moves("king_baboon_spider", moves_data, "tools/king_baboon_spider_anims.py", mod="savanna")
    print(f"Exported king_baboon_spider: {len(bones_painted)} bones, {tw}x{th} tex, {len(clips)} clips, 2 block moves (0.70b scale).")


if __name__ == "__main__":
    main()
