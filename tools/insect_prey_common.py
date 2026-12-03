"""Shared small-prey insect modeling helpers (tools/insect_prey_common.py).

Used by Prey Insects Batch 1:
  - tools/armored_ground_cricket_models.py  (Acanthoplus discoidalis)
  - tools/picasso_shield_bug_models.py      (Sphaerocoris annulus)
  - tools/sun_beetle_models.py              (Pachnoda marginata peregrina)

Design rules:
  - Exact y = 0.000 grounding via radial vertical-plane 3-bone legs (pure single-axis Z hinges).
  - Zero coplanar face clashes (tiny per-slab/per-ring insets prevent Z-fighting).
  - Clean bone hierarchy matching GeckoLib + Animal Maker Engine body plans.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png,
    face_clashes, euler, rot, turn_x, turn_y, turn_z, mat_mul, mat_vec, vadd, vsub, vlen,
)


def clamp_rgb(col):
    return tuple(max(0, min(255, int(round(v)))) for v in col)


def box_along_x(s, u0, u1, y0, y1, z0, z1, part, **extra):
    """Creates a cube in bone-local space where outward direction is +s*X (s=+1 left, s=-1 right)."""
    a, b = s * u0, s * u1
    c = cube([min(a, b), y0, z0], [max(a, b), y1, z1], part)
    if extra:
        c.update(extra)
    return c


def smooth_ring_z(cubes, z0, z1, cy, rx, ry, part, detail=3, jitter=0.0, top_flat=1.0, bot_flat=1.0):
    """Smooth rounded elliptical cross-section along Z with zero coplanar face clashes.
    top_flat/bot_flat scale the upper/lower vertical extent asymmetrically (great for domed bugs!).
    """
    y_lo = cy - ry * bot_flat
    y_hi = cy + ry * top_flat
    if min(rx, ry) < 0.85 or detail <= 1:
        cubes.append(cube([-rx, y_lo, z0], [rx, y_hi, z1], part))
        return
    if detail == 2:
        slabs = (
            (0.68, 1.00, 0.00),
            (1.00, 0.66, 0.015),
        )
    elif detail == 3 or min(rx, ry) < 1.8:
        slabs = (
            (0.58, 1.00, 0.00),
            (0.86, 0.85, 0.014),
            (1.00, 0.56, 0.028),
        )
    else:
        slabs = (
            (0.46, 1.00, 0.00),
            (0.74, 0.93, 0.012),
            (0.92, 0.77, 0.024),
            (1.00, 0.48, 0.036),
        )
    for fx, fy, dz in slabs:
        ins = dz + jitter * 0.003
        if z1 - z0 <= 2.4 * ins:
            ins = 0.0
        cubes.append(cube(
            [-rx * fx, cy - ry * bot_flat * fy, z0 + ins],
            [rx * fx, cy + ry * top_flat * fy, z1 - ins],
            part,
        ))


def dome_ring_z(cubes, z0, z1, y_base, rx, h_dome, part, detail=4, jitter=0.0):
    """Flat-bottomed high-arched convex dome slice along Z (ideal for shield bugs & beetle carapaces)."""
    if min(rx, h_dome) < 0.7 or detail <= 1:
        cubes.append(cube([-rx, y_base, z0], [rx, y_base + h_dome, z1], part))
        return
    if detail == 3:
        slabs = (
            (1.00, 0.34, 0.00),
            (0.84, 0.76, 0.014),
            (0.54, 1.00, 0.028),
        )
    else:
        slabs = (
            (1.00, 0.28, 0.000),
            (0.92, 0.58, 0.012),
            (0.74, 0.84, 0.024),
            (0.46, 1.00, 0.036),
        )
    for k, (fx, fy, dz) in enumerate(slabs):
        ins = dz + jitter * 0.003
        if z1 - z0 <= 2.4 * ins:
            ins = 0.0
        # Slight upward base step on inner upper tiers + per-ring jitter avoids any coplanar bottom clash!
        yb = y_base + k * 0.028 + jitter * 0.013
        yt = y_base + h_dome * fy
        if yt <= yb + 0.08:
            continue
        cubes.append(cube([-rx * fx, yb, z0 + ins], [rx * fx, yt, z1 - ins], part))


def oval_slab_y(cubes, y0, y1, cz, rx, rz, part, jitter=0.0):
    """Horizontal rounded oval slab in XZ with zero coplanar face clashes."""
    slabs = (
        (0.66, 1.00, 0.000),
        (1.00, 0.64, 0.014),
        (0.87, 0.86, 0.028),
    )
    for fx, fz, dy in slabs:
        ins = dy + jitter * 0.003
        if y1 - y0 <= 2.4 * ins:
            ins = 0.0
        cubes.append(cube([-rx * fx, y0 + ins, cz - rz * fz], [rx * fx, y1 - ins, cz + rz * fz], part))


def radial_leg_3(
    prefix, s, parent, hip, foot_xz,
    knee_frac, knee_y, ankle_frac, ankle_y,
    r_femur, r_tibia, r_tarsus, r_tip=None,
    femur_swell=1.0, tibia_broad=1.0, tibia_spines=0,
    part_coxa="leg_coxa", part_femur="leg_femur", part_tibia="leg_tibia",
    part_tarsus="leg_tarsus", part_accent="leg_joint",
    foot_y=0.0,
):
    """Builds an exact y=foot_y-grounded 3-bone articulated insect leg in a pure radial vertical plane.

    Returns [femur_bone, tibia_bone, tarsus_bone].
    """
    if r_tip is None:
        r_tip = r_tarsus * 0.85
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    r3 = R
    pad_ry = r_tip * 0.90

    # Two-pass refinement guarantees exact foot min-Y == foot_y!
    y3 = foot_y + pad_ry * 0.85
    for _ in range(3):
        a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))
        y3 = foot_y + pad_ry * math.cos(math.radians(abs(a3)))

    L1 = math.hypot(r1 - r0, y1 - y0)
    L2 = math.hypot(r2 - r1, y2 - y1)
    L3 = math.hypot(r3 - r2, y3 - y2)
    a1 = math.degrees(math.atan2(y1 - y0, r1 - r0))
    a2 = math.degrees(math.atan2(y2 - y1, r2 - r1))
    a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))

    M1 = mat_mul(turn_y(s * psi), turn_z(s * a1))
    r1_deg = rot(M1)
    r2_deg = [0.0, 0.0, round(-s * (a2 - a1), 3)]
    r3_deg = [0.0, 0.0, round(-s * (a3 - a2), 3)]

    p_femur = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tibia = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tarsus = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    # --- Femur ---
    rf = r_femur
    ux0 = hx / s
    fem_cubes = [
        # Coxa/trochanter socket cuff
        box_along_x(s, ux0 - rf * 0.35, ux0 + rf * 0.85,
                    hy - rf * 0.86, hy + rf * 0.86, hz - rf * 0.84, hz + rf * 0.84, part_coxa),
        # Main femur shaft
        box_along_x(s, ux0 + rf * 0.45, ux0 + L1 * 0.88,
                    hy - rf * 0.94, hy + rf * 1.00, hz - rf * 0.90, hz + rf * 0.90, part_femur),
        # Knee joint cap
        box_along_x(s, ux0 + L1 * 0.80, ux0 + L1 + rf * 0.46,
                    hy - rf * 0.82, hy + rf * 0.90, hz - rf * 0.82, hz + rf * 0.82, part_accent),
    ]
    if femur_swell > 1.05:
        # Muscular jumping/striding hind femur bulge (e.g. Armored Ground Cricket Pair III)
        fem_cubes.append(box_along_x(
            s, ux0 + L1 * 0.14, ux0 + L1 * 0.68,
            hy - rf * 0.84, hy + rf * (0.95 * femur_swell),
            hz - rf * (0.82 * (0.7 + 0.3 * femur_swell)), hz + rf * (0.82 * (0.7 + 0.3 * femur_swell)),
            part_femur,
        ))

    # --- Tibia ---
    rt = r_tibia
    tx0 = (hx + s * L1) / s
    tib_cubes = [
        box_along_x(s, tx0 - rt * 0.42, tx0 + L2 * 0.86,
                    hy - rt * 0.95, hy + rt * 0.95,
                    hz - rt * 0.88 * tibia_broad, hz + rt * 0.88 * tibia_broad, part_tibia),
        box_along_x(s, tx0 + L2 * 0.78, tx0 + L2 + rt * 0.38,
                    hy - rt * 0.80, hy + rt * 0.80,
                    hz - rt * 0.78, hz + rt * 0.78, part_accent),
    ]
    if tibia_spines > 0:
        for i in range(tibia_spines):
            f = 0.24 + 0.50 * (i / max(1, tibia_spines - 1)) if tibia_spines > 1 else 0.48
            sp_u = tx0 + L2 * f
            sp_w = rt * 0.62
            sp_h = rt * 1.15
            tib_cubes.append(box_along_x(
                s, sp_u - sp_w * 0.5, sp_u + sp_w * 0.5,
                hy + rt * 0.82, hy + rt * 0.82 + sp_h,
                hz - sp_w * 0.45, hz + sp_w * 0.45, part_accent,
            ))

    # --- Tarsus / Foot ---
    rm = r_tarsus
    mx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        box_along_x(s, mx0 - rm * 0.38, mx0 + L3 * 0.62,
                    hy - rm * 0.88, hy + rm * 0.88, hz - rm * 0.86, hz + rm * 0.86, part_tarsus),
        box_along_x(s, mx0 + L3 * 0.54, mx0 + L3,
                    hy - pad_ry, hy + pad_ry * 0.85, hz - r_tip * 0.95, hz + r_tip * 0.95, part_tarsus),
    ]

    return [
        {"name": f"{prefix}_femur",  "parent": parent,            "pivot": p_femur,  "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia",  "parent": f"{prefix}_femur", "pivot": p_tibia,  "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia", "pivot": p_tarsus, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def radial_antenna_2(prefix, s, parent, root_pt, mid_pt, tip_pt, r1, r2, part="antenna", club_tip=False):
    """Builds a clean 2-bone articulated insect antenna in 3D space (straight X-axis bones rotated into place)."""
    def _seg_rot(p0, p1):
        dv = vsub(p1, p0)
        L = vlen(dv)
        if L < 1e-6:
            return 0.0, [0.0, 0.0, 0.0], [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        horiz = math.hypot(dv[0], dv[2])
        # Build bone along -Z locally (forward) so yaw & pitch are super intuitive!
        yaw = math.degrees(math.atan2(-dv[0], -dv[2]))
        pitch = math.degrees(math.atan2(dv[1], horiz))
        M = mat_mul(turn_y(yaw), turn_x(pitch))
        return L, rot(M), M

    L1, r1_deg, M1 = _seg_rot(root_pt, mid_pt)
    # Second segment direction in parent's local frame
    dv2_w = vsub(tip_pt, mid_pt)
    L2 = vlen(dv2_w)
    # Transpose M1 to transform world delta into bone 1 local space
    M1T = [[M1[j][i] for j in range(3)] for i in range(3)]
    dv2_l = mat_vec(M1T, dv2_w)
    horiz2 = math.hypot(dv2_l[0], dv2_l[2])
    yaw2 = math.degrees(math.atan2(-dv2_l[0], -dv2_l[2]))
    pitch2 = math.degrees(math.atan2(dv2_l[1], horiz2))
    r2_deg = rot(mat_mul(turn_y(yaw2), turn_x(pitch2)))

    x0, y0, z0 = root_pt
    p1 = [round(x0, 3), round(y0, 3), round(z0, 3)]
    p2 = [round(x0, 3), round(y0, 3), round(z0 - L1, 3)]

    c1 = [cube([x0 - r1, y0 - r1, z0 - L1 - r1 * 0.25], [x0 + r1, y0 + r1, z0 + r1 * 0.3], part)]
    c2 = [cube([x0 - r2, y0 - r2, z0 - L1 - L2], [x0 + r2, y0 + r2, z0 - L1 + r2 * 0.3], part)]
    if club_tip:
        # Adorable scarab lamellate fan-club tip (for Sun Beetle!)
        cw = r2 * 2.15
        ch = r2 * 1.45
        cl = max(r2 * 2.4, L2 * 0.36)
        c2.append(cube([x0 - cw * 0.35 + s * cw * 0.55, y0 - ch * 0.7, z0 - L1 - L2 - cl * 0.2],
                       [x0 + cw * 0.35 + s * cw * 0.55, y0 + ch * 0.7, z0 - L1 - L2 + cl * 0.8], "antenna_club"))
    return [
        {"name": f"{prefix}1", "parent": parent,       "pivot": p1, "rotation": r1_deg, "cubes": c1},
        {"name": f"{prefix}2", "parent": f"{prefix}1", "pivot": p2, "rotation": r2_deg, "cubes": c2},
    ]


def world_bounds(bones):
    """Exact world-space bounding box and per-bone min-Y in model pixels."""
    by_name = {b["name"]: b for b in bones}
    world_pos, world_mat = {}, {}

    def solve(name):
        if name in world_mat:
            return world_pos[name], world_mat[name]
        b = by_name[name]
        p_name = b.get("parent")
        piv = b["pivot"]
        lm = euler(b["rotation"]) if b.get("rotation") else [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        if p_name:
            pp, pm = solve(p_name)
            wp = vadd(pp, mat_vec(pm, vsub(piv, by_name[p_name]["pivot"])))
            wm = mat_mul(pm, lm)
        else:
            wp, wm = list(piv), lm
        world_pos[name], world_mat[name] = wp, wm
        return wp, wm

    mn, mx = [1e9, 1e9, 1e9], [-1e9, -1e9, -1e9]
    bone_min_y = {}
    for b in bones:
        wp, wm = solve(b["name"])
        bpiv = b["pivot"]
        bmin = 1e9
        for c in b.get("cubes", []):
            o, sz = c["origin"], c["size"]
            crot = c.get("rotation")
            cm = euler(crot) if crot else None
            cpiv = c.get("pivot", [o[i] + sz[i] * 0.5 for i in range(3)])
            for ix in (0, 1):
                for iy in (0, 1):
                    for iz in (0, 1):
                        pt = [o[0] + ix * sz[0], o[1] + iy * sz[1], o[2] + iz * sz[2]]
                        if cm is not None:
                            pt = vadd(cpiv, mat_vec(cm, vsub(pt, cpiv)))
                        wpt = vadd(wp, mat_vec(wm, vsub(pt, bpiv)))
                        for k in range(3):
                            mn[k] = min(mn[k], wpt[k])
                            mx[k] = max(mx[k], wpt[k])
                        bmin = min(bmin, wpt[1])
        if bmin < 1e8:
            bone_min_y[b["name"]] = round(bmin, 3)
    return mn, mx, bone_min_y


def make_plain_painter(palette, default_col=(150, 140, 130)):
    """Returns a Stage 1/2 clean Studio Clay painter with crisp directional face bias & subtle grain."""
    FACE_BIAS = {"up": 1.07, "down": 0.78, "north": 0.99, "south": 0.92, "east": 0.96, "west": 0.96}

    def paint(box, face, x, y, z):
        part = box.get("_part", "")
        base = palette.get(part, default_col)
        bias = FACE_BIAS.get(face, 1.0)
        # Subtle micro-value variation so individual planes read cleanly without looking painted yet
        n = hash3(int(round(x * 2.0)), int(round(y * 2.0)), int(round(z * 2.0)))
        return clamp_rgb(shade(base, bias * (0.97 + 0.06 * n)))

    return paint
