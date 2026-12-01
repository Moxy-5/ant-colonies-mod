"""King Baboon Tarantula (Pelinobius muticus) — Model & Workshop Builder (tools/king_baboon_spider_models.py).

First Spider & First Eight-Legged Animal (antcolonies:king_baboon_spider, savanna, 'eight_legged' family).
Working model grid at MODEL_SCALE = 0.50 in-game (32 model px = 1.0 real block, px = 0.03125 blocks/px):
  - Overall legspan width: ~1.00 block (32.0 px, Pair III left-to-right tip — wide open tarantula stance!)
  - Overall length:        ~0.94 blocks (30.1 px, Pair I tip to Pair IV tip)
  - Overall height:        ~0.41 blocks (13.1 px, smooth ovoid abdomen dome & arched knees)

Stage 3 (High-Detail Solid Sculpture — v5, Setae disabled while sculpting):
  - Wide, open-spaced 1.0-block tarantula stance matching the reference Top View: sleek rounded oval carapace
    (~21% of span), clean air gaps between all 8 legs & 2 pedipalps, and wide daylight framing the plump abdomen
  - Ultra-smooth 12-ring 12-sided rounded ovoid abdomen (~50 boxes, zero face clashes) + ventral sternites +
    3-segment articulated rear spinnerets
  - Multi-segment forward-projecting, downward-curving arched chelicerae + sharp curved obsidian fangs
    matching the reference Chelicerae close-up
  - 8 articulated 3-bone arched walking legs in pure radial vertical planes (exact y=0.000 grounding, pure
    single-axis Z hinges), with +22% King Baboon muscular Pair IV drumstick hind legs

Run:
    python tools/king_baboon_spider_models.py
    python tools/workshop.py snapshot king_baboon_spider --note "Stage 3 v5: 1.0b wide spacing, 12-ring smooth abdomen, curved fangs"
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png, geo, write_assets,
    face_clashes, euler, rot, turn_x, turn_y, turn_z, mat_mul, mat_vec, vadd, vsub, vlen,
)

# ---------------------------------------------------------------------------
# Scale & Workshop Shape Sliders
# ---------------------------------------------------------------------------
MODEL_SCALE   = 0.50   # 32 model px = 1.0 real block (px = 0.03125)
ABDOMEN_PLUMP = 1.00   # abdomen width/height plumpness (1.00 = lush smooth ovoid dome)
ABDOMEN_TILT  = 4.0    # gentle rear abdomen pitch from pedicel waist (deg)
HIND_BULK     = 1.22   # King Baboon signature chunky Pair IV hind legs (+22%)
LEG_SPLAY     = 1.00   # overall legspan width scale (1.00 = 32.0 px = 1.00 block)
KNEE_ARCH     = 1.00   # leg knee arch height scale (1.00 = bold arched tarantula stance)
BODY_LIFT     = 0.00   # vertical body clearance offset (px)
SHOW_SETAE    = 0      # 0 = clean solid sculpture (user ask while finalizing Stage 3); 1 = setae hair combs
WORKSHOP_LOOK = "plain"

TEXELS = 2.0

WORKSHOP_SHAPE = [
    ("ABDOMEN_PLUMP", "Abdomen plumpness",           0.84, 1.18, 0.02),
    ("ABDOMEN_TILT",  "Abdomen rear tilt (deg)",      0.0, 20.0, 1.0),
    ("HIND_BULK",     "Pair IV hind leg bulk",       1.00, 1.38, 0.02),
    ("LEG_SPLAY",     "Legspan width scale",         0.85, 1.15, 0.02),
    ("KNEE_ARCH",     "Knee arch height scale",      0.80, 1.20, 0.02),
    ("BODY_LIFT",     "Body ground clearance (px)", -0.80, 1.20, 0.10),
    ("SHOW_SETAE",    "Setae hair combs (0/1)",         0,    1,    1),
]

WORKSHOP_PARTS = {
    "carapace":  ["body"],
    "jaws":      ["chelicera_left", "chelicera_right", "fang_left", "fang_right"],
    "pedipalps": ["pedipalp_l1", "pedipalp_l2", "pedipalp_r1", "pedipalp_r2"],
    "abdomen":   ["abdomen", "spinneret_left", "spinneret_right"],
    "legs_1":    ["leg_l1_femur", "leg_l1_tibia", "leg_l1_tarsus",
                  "leg_r1_femur", "leg_r1_tibia", "leg_r1_tarsus"],
    "legs_2":    ["leg_l2_femur", "leg_l2_tibia", "leg_l2_tarsus",
                  "leg_r2_femur", "leg_r2_tibia", "leg_r2_tarsus"],
    "legs_3":    ["leg_l3_femur", "leg_l3_tibia", "leg_l3_tarsus",
                  "leg_r3_femur", "leg_r3_tibia", "leg_r3_tarsus"],
    "legs_4":    ["leg_l4_femur", "leg_l4_tibia", "leg_l4_tarsus",
                  "leg_r4_femur", "leg_r4_tibia", "leg_r4_tarsus"],
}


# ---------------------------------------------------------------------------
# Smooth Sculpted Geometry Helpers
# ---------------------------------------------------------------------------
def _smooth_ring_z(cubes, z0, z1, cy, rx, ry, part, detail=5, jitter=0.0):
    """Smooth multi-faceted rounded elliptical cross-section along Z (zero face clashes!).
    detail=5 builds a silky 12-sided rounded oval (5 nested aspect-ratio slabs with tiny Z insets).
    detail=3 builds an 8-sided chamfered oval for smaller end rings.
    """
    if min(rx, ry) < 1.35 or detail <= 1:
        cubes.append(cube([-rx, cy - ry, z0], [rx, cy + ry, z1], part))
        return
    if detail == 3 or min(rx, ry) < 2.2:
        slabs = (
            (0.60, 1.00, 0.00),
            (1.00, 0.60, 0.02),
            (0.86, 0.86, 0.04),
        )
    else:
        # Silky 5-slab 12-sided elliptical cross-section (super smooth rounded tarantula dome!)
        slabs = (
            (0.46, 1.00, 0.00),   # crown & belly apex
            (0.74, 0.94, 0.015),  # upper-mid bevel
            (0.91, 0.80, 0.030),  # diagonal shoulder
            (0.98, 0.60, 0.045),  # wide mid flank
            (1.00, 0.36, 0.060),  # equatorial widest rim
        )
    for k, (fx, fy, dz) in enumerate(slabs):
        # Tiny unique per-ring Z inset prevents any coplanar end-cap Z-fighting with neighboring rings
        ins = dz + jitter * 0.004
        if z1 - z0 <= 2.4 * ins:
            ins = 0.0
        cubes.append(cube([-rx * fx, cy - ry * fy, z0 + ins], [rx * fx, cy + ry * fy, z1 - ins], part))


def _oval_slab_y(cubes, y0, y1, cz, rx, rz, part, jitter=0.0):
    """Horizontal rounded oval shield slab (for sleek rounded carapace instead of a square block!)."""
    slabs = (
        (0.68, 1.00, 0.00),
        (1.00, 0.66, 0.015),
        (0.88, 0.87, 0.030),
    )
    for fx, fz, dy in slabs:
        ins = dy + jitter * 0.004
        cubes.append(cube([-rx * fx, y0 + ins, cz - rz * fz], [rx * fx, y1 - ins, cz + rz * fz], part))


def _box_along_x(s, u0, u1, y0, y1, z0, z1, part, **extra):
    """Creates a cube in bone-local space where outward direction is +s*X (s=+1 left, s=-1 right)."""
    a, b = s * u0, s * u1
    c = cube([min(a, b), y0, z0], [max(a, b), y1, z1], part)
    if extra:
        c.update(extra)
    return c


def _hair_comb_x(s, u0, u1, y0, y1, zc, part="hair_leg", tilt_x=0.0, root_side="down", seed=1):
    a, b = s * u0, s * u1
    lo = [min(a, b), y0, zc - 0.02]
    hi = [max(a, b), y1, zc + 0.02]
    piv = [(lo[0] + hi[0]) * 0.5, y0 if root_side == "down" else y1, zc]
    c = rot_cube(lo, hi, part, rotation=[tilt_x, 0.0, 0.0], pivot=piv) if abs(tilt_x) > 1e-4 else cube(lo, hi, part)
    c["_texels"] = 6.0
    c["_doubleSide"] = True
    c["_hair_axis"] = "y"
    c["_hair_dir"] = 1 if root_side == "down" else -1
    c["_hair_faces"] = ("north", "south")
    c["_hair_seed"] = seed
    c["_hair_s"] = s
    return c


def _hair_comb_z(xc, y0, y1, z0, z1, part="hair_abdomen", tilt_z=0.0, pitch_x=0.0, seed=1):
    lo = [xc - 0.02, y0, z0]
    hi = [xc + 0.02, y1, z1]
    piv = [xc, y0, (z0 + z1) * 0.5]
    c = rot_cube(lo, hi, part, rotation=[pitch_x, 0.0, tilt_z], pivot=piv) if (abs(tilt_z) > 1e-4 or abs(pitch_x) > 1e-4) else cube(lo, hi, part)
    c["_texels"] = 6.0
    c["_doubleSide"] = True
    c["_hair_axis"] = "y"
    c["_hair_dir"] = 1
    c["_hair_faces"] = ("east", "west")
    c["_hair_seed"] = seed
    c["_hair_s"] = 1
    return c


def _eye_cube(lo, hi, part):
    c = cube(lo, hi, part)
    c["_texels"] = 6.0
    return c


def _coxa_socket(s, root_xyz, troc_xyz, r_coxa, part="leg_coxa"):
    """Low-slung horizontal coxa cylinder emerging from the ventral sternum underneath the carapace roof
    out to the outer trochanter joint (clear of the carapace overhang!)."""
    rx0, ry0, rz0 = root_xyz
    tx, ty, tz = troc_xyz
    dx, dy, dz = tx - rx0, ty - ry0, tz - rz0
    L = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))
    elev = math.degrees(math.atan2(dy, max(0.01, L)))
    M = mat_mul(turn_y(s * psi), turn_z(s * elev))
    r_deg = rot(M)
    # Build box along +s*X from root_xyz out to troc_xyz (+0.32 overlap into trochanter pivot)
    a, b = rx0 - s * 0.30, rx0 + s * (L + 0.32)
    return rot_cube(
        [min(a, b), ry0 - r_coxa * 0.90, rz0 - r_coxa * 0.92],
        [max(a, b), ry0 + r_coxa * 0.90, rz0 + r_coxa * 0.92],
        part, rotation=r_deg, pivot=[round(rx0, 3), round(ry0, 3), round(rz0, 3)],
    )


# ---------------------------------------------------------------------------
# Articulated Radial-Plane Limb & Pedipalp Builders
# ---------------------------------------------------------------------------
def _radial_limb_3(prefix, s, parent, hip, foot_xz, knee_frac, knee_y, ankle_frac, ankle_y,
                   r_femur, r_tibia, r_tarsus, foot_y=0.0, leg_idx=1, drumstick=False):
    """Builds a sculpted 3-bone spider walking leg (femur -> tibia -> tarsus) pivoting at the outer trochanter joint."""
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r_tip = max(0.38, r_tarsus * 0.78)
    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    r3 = R

    pad_ry = r_tip * 1.04
    a3_est = math.degrees(math.atan2(foot_y - y2, max(0.2, r3 - r2)))
    y3 = foot_y + pad_ry * math.cos(math.radians(abs(a3_est)))
    L1 = math.hypot(r1 - r0, y1 - y0)
    L2 = math.hypot(r2 - r1, y2 - y1)
    L3 = math.hypot(r3 - r2, y3 - y2)
    a1 = math.degrees(math.atan2(y1 - y0, r1 - r0))
    a2 = math.degrees(math.atan2(y2 - y1, r2 - r1))
    a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))
    # Exact refinement pass -> guarantees foot min-Y == 0.000 px!
    y3 = foot_y + pad_ry * math.cos(math.radians(abs(a3)))
    L3 = math.hypot(r3 - r2, y3 - y2)
    a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))

    M1 = mat_mul(turn_y(s * psi), turn_z(s * a1))
    r1_deg = rot(M1)
    r2_deg = [0.0, 0.0, round(-s * (a2 - a1), 3)]
    r3_deg = [0.0, 0.0, round(-s * (a3 - a2), 3)]

    p_femur  = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tibia  = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tarsus = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    # --- Femur (trochanter joint collar -> sculpted muscular femur -> dorsal bevel -> pale knee band) ---
    rf = r_femur
    fx0 = hx / s
    fem_cubes = [
        # Trochanter ball-joint cuff right at the outer tip of the horizontal coxa (seals the upward hinge!)
        _box_along_x(s, fx0 - 0.36, fx0 + 0.72, hy - rf * 0.80, hy + rf * 0.82, hz - rf * 0.78, hz + rf * 0.78, "leg_coxa"),
        # Main muscular femur shaft vaulting cleanly UP & OUT from outside the carapace!
        _box_along_x(s, fx0 + 0.42, fx0 + L1 * 0.84, hy - rf * 0.94, hy + rf * 1.02, hz - rf * 0.90, hz + rf * 0.90, "leg_femur"),
        # Sculpted rounded dorsal ridge bevel
        _box_along_x(s, fx0 + 0.85, fx0 + L1 * 0.78, hy + rf * 0.86, hy + rf * 1.15, hz - rf * 0.56, hz + rf * 0.56, "leg_femur_top"),
        # Distal pale-tan knee/patella joint collar (seals knee cleanly on bend!)
        _box_along_x(s, fx0 + L1 * 0.78, fx0 + L1 + rf * 0.58, hy - rf * 0.86, hy + rf * 0.94, hz - rf * 0.84, hz + rf * 0.84, "leg_band"),
    ]
    if SHOW_SETAE:
        fem_cubes.append(_hair_comb_x(s, fx0 + 1.20, fx0 + L1 * 0.95, hy + rf * 0.96, hy + rf * 1.90, hz,
                                      part="hair_leg", seed=leg_idx * 17 + (3 if s > 0 else 9)))

    # --- Tibia (strong arching shaft + muscular Pair IV drumstick swell + pale ankle band) ---
    rt = r_tibia
    tx0 = (hx + s * L1) / s
    tib_cubes = [
        _box_along_x(s, tx0 - rt * 0.48, tx0 + L2 * 0.82, hy - rt * 0.94, hy + rt * 1.00, hz - rt * 0.88, hz + rt * 0.88, "leg_tibia"),
        _box_along_x(s, tx0 + L2 * 0.76, tx0 + L2 + rt * 0.44, hy - rt * 0.82, hy + rt * 0.86, hz - rt * 0.80, hz + rt * 0.80, "leg_band"),
    ]
    if drumstick:
        # Signature Pelinobius muticus swollen muscular Pair IV tibia drumstick!
        tib_cubes.append(_box_along_x(s, tx0 + L2 * 0.14, tx0 + L2 * 0.72, hy - rt * 0.74, hy + rt * 1.24,
                                      hz - rt * 1.06, hz + rt * 1.06, "leg_drumstick"))
    else:
        tib_cubes.append(_box_along_x(s, tx0 + L2 * 0.12, tx0 + L2 * 0.72, hy + rt * 0.84, hy + rt * 1.10,
                                      hz - rt * 0.55, hz + rt * 0.55, "leg_femur_top"))
    if SHOW_SETAE:
        h_top = rt * (1.16 if drumstick else 0.96)
        tib_cubes.append(_hair_comb_x(s, tx0 + 0.25, tx0 + L2 * 0.96, hy + h_top, hy + h_top + 0.90, hz,
                                      part="hair_leg", seed=leg_idx * 31 + (5 if s > 0 else 11)))

    # --- Tarsus / Metatarsus (upper rust metatarsus -> dark velvety tarsus -> grounded scopula pad) ---
    rm = r_tarsus
    mx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        _box_along_x(s, mx0 - rm * 0.46, mx0 + L3 * 0.55, hy - rm * 0.92, hy + rm * 0.92, hz - rm * 0.88, hz + rm * 0.88, "leg_meta"),
        _box_along_x(s, mx0 + L3 * 0.49, mx0 + L3 * 0.86, hy - r_tip * 0.92, hy + r_tip * 0.92, hz - r_tip * 0.90, hz + r_tip * 0.90, "leg_tarsus"),
        _box_along_x(s, mx0 + L3 * 0.78, mx0 + L3, hy - pad_ry, hy + pad_ry * 0.86, hz - r_tip * 1.00, hz + r_tip * 1.00, "leg_tarsus_pad"),
    ]
    if SHOW_SETAE:
        tar_cubes.append(_hair_comb_x(s, mx0 + 0.15, mx0 + L3 * 0.82, hy + rm * 0.82, hy + rm * 0.82 + 0.76, hz,
                                      part="hair_leg", seed=leg_idx * 43 + (1 if s > 0 else 8)))

    return [
        {"name": f"{prefix}_femur",  "parent": parent,             "pivot": p_femur,  "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia",  "parent": f"{prefix}_femur",  "pivot": p_tibia,  "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia",  "pivot": p_tarsus, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def _radial_pedipalp_2(prefix, s, parent, hip, tip_xz, knee_frac, knee_y, tip_y, r1, r2):
    """Builds a sculpted 2-bone front pedipalp cleanly flanking the curved chelicerae."""
    hx, hy, hz = hip
    tx, tz = tip_xz
    dx, dz = tx - hx, tz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r0, y0 = 0.0, hy
    rk, yk = R * knee_frac, knee_y
    rt_end, yt_end = R, tip_y

    L1 = math.hypot(rk - r0, yk - y0)
    L2 = math.hypot(rt_end - rk, yt_end - yk)
    a1 = math.degrees(math.atan2(yk - y0, rk - r0))
    a2 = math.degrees(math.atan2(yt_end - yk, rt_end - rk))

    M1 = mat_mul(turn_y(s * psi), turn_z(s * a1))
    r1_deg = rot(M1)
    r2_deg = [0.0, 0.0, round(-s * (a2 - a1), 3)]

    p1 = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p2 = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]

    ux1 = hx / s
    c1 = [
        _box_along_x(s, ux1 - 0.30, ux1 + L1 * 0.80, hy - r1, hy + r1, hz - r1 * 0.90, hz + r1 * 0.90, "palp_upper"),
        _box_along_x(s, ux1 + L1 * 0.72, ux1 + L1 + r1 * 0.48, hy - r1 * 0.88, hy + r1 * 0.90, hz - r1 * 0.84, hz + r1 * 0.84, "leg_band"),
    ]
    ux2 = (hx + s * L1) / s
    c2 = [
        _box_along_x(s, ux2 - r2 * 0.44, ux2 + L2 * 0.56, hy - r2, hy + r2, hz - r2 * 0.90, hz + r2 * 0.90, "palp_lower"),
        _box_along_x(s, ux2 + L2 * 0.50, ux2 + L2, hy - r2 * 0.84, hy + r2 * 0.84, hz - r2 * 0.82, hz + r2 * 0.82, "leg_tarsus_pad"),
    ]
    return [
        {"name": f"{prefix}1", "parent": parent,       "pivot": p1, "rotation": r1_deg, "cubes": c1},
        {"name": f"{prefix}2", "parent": f"{prefix}1", "pivot": p2, "rotation": r2_deg, "cubes": c2},
    ]


# ---------------------------------------------------------------------------
# Full Spider Builder (Stage 3 v7: Low-Slung Coxa-Under-Carapace Connection + 1.0b Open Stance)
# ---------------------------------------------------------------------------
def build_bones():
    by = 4.65 + BODY_LIFT
    bones = [
        {"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []},
    ]

    # 1. PROSOMA / CARAPACE (`body` bone) — Overhanging Dorsal Armored Shield Over Narrow Ventral Sternum!
    # Ventral sternum & coxal base are NARROWER (rx ~ 2.2-2.4) and LOW (y = 2.95..4.35), while the
    # carapace shield flares WIDE OVER TOP (rx = 3.65, y = 4.42..5.85), creating a true shadowed overhang
    # so all 8 legs & 2 pedipalps emerge LOW & HORIZONTAL from underneath the carapace before vaulting up!
    body_cubes = []
    # Narrow ventral dark sternum plate (clean Bottom View)
    _oval_slab_y(body_cubes, by - 1.72, by - 0.92, -2.15, 2.15, 3.35, "sternum", jitter=1)
    # Recessed narrow coxal waist channel (intentionally inset under the carapace roof overhang!)
    _oval_slab_y(body_cubes, by - 1.12, by - 0.12, -2.15, 2.48, 3.65, "sternum_rim", jitter=2)
    # Flared overhanging carapace shield roof (sits cleanly ABOVE the horizontal coxae!)
    _oval_slab_y(body_cubes, by - 0.18, by + 1.18, -2.25, 3.62, 4.05, "carapace", jitter=3)
    # Upper rounded carapace crown bevel
    _oval_slab_y(body_cubes, by + 1.02, by + 1.92, -2.35, 2.92, 3.45, "carapace_top", jitter=4)
    # Sculpted anterior cephalic dome leading smoothly into eye brow
    body_cubes.append(cube([-1.90, by + 1.76, -5.35], [1.90, by + 2.32, -2.30], "carapace_top"))
    # Sculpted posterior thoracic lobe behind the fovea pit
    body_cubes.append(cube([-1.72, by + 1.72, -1.05], [1.72, by + 2.20,  0.55], "carapace_top"))
    # Recessed dark thoracic fovea dimple in the center of the carapace crown
    body_cubes.append(cube([-0.92, by + 1.80, -2.35], [0.92, by + 2.00, -1.02], "fovea"))
    # Lateral sculpted muscle lobes flanking the fovea
    body_cubes.append(cube([ 0.96, by + 1.74, -2.48], [ 2.22, by + 2.18, -0.80], "carapace_top"))
    body_cubes.append(cube([-2.22, by + 1.74, -2.48], [-0.96, by + 2.18, -0.80], "carapace_top"))
    # Front tapered cephalic forehead (brow roof overhanging chelicerae & pedipalp coxae)
    body_cubes.append(cube([-2.32, by - 0.15, -6.52], [2.32, by + 1.52, -5.10], "carapace"))
    # Narrow sculpted pedicel waist bridge connecting prosoma to abdomen
    body_cubes.append(cube([-1.70, by - 0.42,  1.25], [1.70, by + 1.10,  2.42], "carapace_side"))

    # Raised beveled dark ocular tubercle / brow ridge across the front forehead
    body_cubes.append(cube([-1.88, by + 1.04, -6.72], [1.88, by + 1.82, -5.58], "eye_ridge"))
    body_cubes.append(cube([-1.52, by + 1.78, -6.56], [1.52, by + 2.08, -5.50], "carapace_top"))

    # 8 Glossy Black 3D Eyes in 2 Neat Rows
    for sx in (-1, 1):
        body_cubes.append(_eye_cube([sx * 0.48 - 0.28, by + 1.10, -6.98], [sx * 0.48 + 0.28, by + 1.62, -6.62], "eye_main"))
        body_cubes.append(_eye_cube([sx * 1.26 - 0.22, by + 1.13, -6.90], [sx * 1.26 + 0.22, by + 1.56, -6.56], "eye_side"))
        body_cubes.append(_eye_cube([sx * 0.78 - 0.20, by + 1.58, -6.80], [sx * 0.78 + 0.20, by + 1.96, -6.38], "eye_side"))
        body_cubes.append(_eye_cube([sx * 1.52 - 0.20, by + 1.52, -6.62], [sx * 1.52 + 0.20, by + 1.90, -6.22], "eye_side"))

    # LOW-SLUNG HORIZONTAL COXA SOCKETS (tucked cleanly UNDERNEATH the carapace roof overhang!)
    # Spread gracefully along 5.8 px of sternum flank -> real daylight between every single leg socket!
    hb = HIND_BULK
    sp = LEG_SPLAY
    ka = KNEE_ARCH
    coxa_y = by - 1.05  # y = 3.60 -> sits cleanly BELOW the y = 4.47 carapace shield overhang!

    # (idx, sternum_root_xz, outer_trochanter_xz, foot_xz, knee_frac, knee_y, ankle_frac, ankle_y, r_coxa, r_femur, r_tibia, r_tarsus, drumstick)
    leg_specs = [
        (1, (1.85, -4.55), (3.40, -5.95), ( 9.85 * sp, -14.85), 0.38,  9.55 * ka, 0.74, 4.75, 0.66, 0.90, 0.80, 0.65, False),
        (2, (2.10, -2.95), (4.15, -3.55), (14.95 * sp,  -7.25), 0.37, 10.05 * ka, 0.73, 4.95, 0.68, 0.94, 0.83, 0.67, False),
        (3, (2.10, -1.15), (4.20, -0.65), (15.45 * sp,   2.55), 0.37,  9.85 * ka, 0.73, 4.85, 0.66, 0.90, 0.80, 0.65, False),
        (4, (1.90,  0.60), (3.55,  2.25), (11.65 * sp,  14.85), 0.38, 10.65 * ka, 0.73, 5.45,
            0.76 * (0.6 + 0.4 * hb), 0.92 * hb, 0.90 * hb, 0.67 * (0.5 + 0.5 * hb), True),
    ]
    # Add the 8 low horizontal coxae + 2 low pedipalp coxae right onto `body` under the carapace roof!
    for idx, (rx, rz), (tx, tz), _fxz, _kf, _ky, _af, _ay, rc, _rf, _rt, _rm, _dr in leg_specs:
        for s in (1, -1):
            body_cubes.append(_coxa_socket(s, (s * rx, coxa_y, rz), (s * tx, coxa_y + 0.05, tz), rc, "leg_coxa"))
    for s in (1, -1):
        body_cubes.append(_coxa_socket(s, (s * 1.45, coxa_y - 0.05, -5.45), (s * 2.40, coxa_y, -6.70), 0.54, "leg_coxa"))

    bones.append({"name": "body", "parent": "root", "pivot": [0.0, round(by, 3), -2.2], "cubes": body_cubes})

    # 2. CURVED ARCHING CHELICERAE & FANGS (True Circular-Arc Tarantula Jaws Matching Reference Close-Up!)
    for s, side in ((1, "left"), (-1, "right")):
        cx = s * 0.96
        cpiv = [round(cx, 3), round(by + 0.45, 3), -6.10]
        arc_cy, arc_cz, arc_r = by - 1.25, -5.95, 2.05
        chel_cubes = []
        arc_segs = [
            (16.0, 0.72, 0.66, 0.85, "chelicera"),
            (40.0, 0.70, 0.64, 0.78, "chelicera"),
            (42.0, 0.48, 0.72, 0.64, "chelicera_hi"),
            (65.0, 0.64, 0.58, 0.76, "chelicera"),
            (86.0, 0.54, 0.48, 0.68, "chelicera_tip"),
        ]
        for th, hw, hr, hl, part in arc_segs:
            rad = math.radians(th)
            py = arc_cy + arc_r * math.cos(rad)
            pz = arc_cz - arc_r * math.sin(rad)
            chel_cubes.append(rot_cube(
                [cx - hw, py - hr, pz - hl], [cx + hw, py + hr, pz + hl],
                part, rotation=[round(th, 1), s * -4.0, 0.0], pivot=[cx, py, pz],
            ))
        bones.append({
            "name": f"chelicera_{side}", "parent": "body",
            "pivot": cpiv, "rotation": [0.0, 0.0, 0.0], "cubes": chel_cubes,
        })

        f_th0 = math.radians(96.0)
        fy0 = arc_cy + arc_r * math.cos(f_th0)
        fz0 = arc_cz - arc_r * math.sin(f_th0)
        fpiv = [round(cx, 3), round(fy0 + 0.15, 3), round(fz0, 3)]
        fang_cubes = [
            rot_cube([cx - 0.34, fy0 - 0.42, fz0 - 0.34], [cx + 0.34, fy0 + 0.25, fz0 + 0.34],
                     "fang_base", rotation=[10.0, 0.0, s * -6.0], pivot=[cx, fy0, fz0]),
            rot_cube([cx - 0.24 - s * 0.04, fy0 - 0.96, fz0 - 0.22], [cx + 0.24 - s * 0.04, fy0 - 0.30, fz0 + 0.26],
                     "fang", rotation=[-18.0, 0.0, s * -12.0], pivot=[cx, fy0 - 0.55, fz0 + 0.02]),
            rot_cube([cx - 0.15 - s * 0.12, fy0 - 1.38, fz0 - 0.02], [cx + 0.15 - s * 0.12, fy0 - 0.84, fz0 + 0.30],
                     "fang", rotation=[-36.0, 0.0, s * -20.0], pivot=[cx - s * 0.10, fy0 - 1.05, fz0 + 0.14]),
        ]
        bones.append({
            "name": f"fang_{side}", "parent": f"chelicera_{side}",
            "pivot": fpiv, "rotation": [0.0, 0.0, 0.0], "cubes": fang_cubes,
        })

    # 3. ULTRA-SMOOTH 12-RING ROUNDED OVOID ABDOMEN (`abdomen` + 3-part `spinneret_*`) ------------
    ab_piv = [0.0, round(by + 0.25, 3), 2.00]
    ab_y = by + 1.55
    p = ABDOMEN_PLUMP
    ab_cubes = []
    z_sh = 0.55  # shifted back cleanly to match the slightly longer sternum/coxa flank!

    ab_rings = [
        ( 1.25 + z_sh,  2.25 + z_sh, -1.15, 1.85, 1.65, 3, "abdomen_base"),
        ( 2.05 + z_sh,  3.15 + z_sh, -0.58, 2.85, 2.52, 3, "abdomen"),
        ( 2.95 + z_sh,  4.20 + z_sh, -0.05, 3.68, 3.25, 5, "abdomen"),
        ( 3.98 + z_sh,  5.35 + z_sh,  0.34, 4.26, 3.74, 5, "abdomen"),
        ( 5.12 + z_sh,  6.60 + z_sh,  0.56, 4.62, 4.04, 5, "abdomen_top"),
        ( 6.36 + z_sh,  7.90 + z_sh,  0.62, 4.72, 4.14, 5, "abdomen_top"),
        ( 7.66 + z_sh,  9.15 + z_sh,  0.50, 4.54, 3.98, 5, "abdomen_top"),
        ( 8.92 + z_sh, 10.32 + z_sh,  0.24, 4.12, 3.62, 5, "abdomen"),
        (10.10 + z_sh, 11.40 + z_sh, -0.14, 3.50, 3.08, 5, "abdomen"),
        (11.20 + z_sh, 12.38 + z_sh, -0.56, 2.72, 2.40, 3, "abdomen"),
        (12.20 + z_sh, 13.22 + z_sh, -0.92, 1.92, 1.72, 3, "abdomen_base"),
        (13.08 + z_sh, 13.85 + z_sh, -1.18, 1.18, 1.08, 1, "abdomen_base"),
    ]
    for ri, (z0, z1, dy, rx, ry, det, part) in enumerate(ab_rings):
        _smooth_ring_z(ab_cubes, z0, z1, ab_y + dy + ri * 0.004, rx * p, ry * p, part, detail=det, jitter=ri)

    ab_cubes.append(cube([-2.30 * p, ab_y - 3.40 * p,  3.15 + z_sh], [2.30 * p, ab_y - 2.95 * p,  5.65 + z_sh], "sternum"))
    ab_cubes.append(cube([-2.62 * p, ab_y - 3.62 * p,  5.75 + z_sh], [2.62 * p, ab_y - 3.12 * p,  8.55 + z_sh], "sternum_rim"))
    ab_cubes.append(cube([-2.05 * p, ab_y - 3.30 * p,  8.65 + z_sh], [2.05 * p, ab_y - 2.85 * p, 10.85 + z_sh], "sternum"))

    bones.append({
        "name": "abdomen", "parent": "body",
        "pivot": ab_piv, "rotation": [round(ABDOMEN_TILT, 3), 0.0, 0.0], "cubes": ab_cubes,
    })

    # 2 Articulated 3-Segment Rear Spinnerets
    for s, side in ((1, "left"), (-1, "right")):
        sp_x = s * 0.90 * p
        sp_y = ab_y - 1.55
        sp_z = 13.35 + z_sh
        sp_cubes = [
            cube([sp_x - 0.36, sp_y - 0.36, sp_z - 0.20], [sp_x + 0.36, sp_y + 0.36, sp_z + 0.72], "spinneret"),
            cube([sp_x - 0.26, sp_y - 0.26, sp_z + 0.64], [sp_x + 0.26, sp_y + 0.26, sp_z + 1.38], "spinneret"),
            cube([sp_x - 0.16, sp_y - 0.16, sp_z + 1.30], [sp_x + 0.16, sp_y + 0.16, sp_z + 1.92], "spinneret_tip"),
        ]
        bones.append({
            "name": f"spinneret_{side}", "parent": "abdomen",
            "pivot": [round(sp_x, 3), round(sp_y, 3), round(sp_z, 3)],
            "rotation": [6.0, s * 18.0, 0.0], "cubes": sp_cubes,
        })

    # 4. 2 FRONT PEDIPALPS — Exiting Low Underneath the Front Brow at their Outer Trochanter!
    for s, side in ((1, "l"), (-1, "r")):
        bones.extend(_radial_pedipalp_2(
            f"pedipalp_{side}", s, "body",
            hip=[s * 2.40, coxa_y, -6.70],
            tip_xz=[s * 4.45 * LEG_SPLAY, -11.05],
            knee_frac=0.45,
            knee_y=by + 1.30 * KNEE_ARCH,
            tip_y=0.55,
            r1=0.68, r2=0.58,
        ))

    # 5. 8 WALKING LEGS — Pivoting OUTSIDE & BELOW the Carapace Roof at Their Trochanter Joints!
    for idx, _rxz, (tx, tz), (fx, fz), kf, ky, af, ay, _rc, rf, rt, rm, drum in leg_specs:
        for s, side in ((1, "l"), (-1, "r")):
            bones.extend(_radial_limb_3(
                f"leg_{side}{idx}", s, "body",
                hip=[s * tx, coxa_y + 0.05, tz],
                foot_xz=[s * fx, fz],
                knee_frac=kf, knee_y=ky,
                ankle_frac=af, ankle_y=ay,
                r_femur=rf, r_tibia=rt, r_tarsus=rm,
                foot_y=0.0, leg_idx=idx, drumstick=drum,
            ))

    return bones


# ---------------------------------------------------------------------------
# Stage 3 Plain Clay Painter (Clean Region Contrast for Sculpture Review)
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "carapace":      (166,  92,  55),  # warm golden cinnamon (#a65c37)
    "carapace_top":  (184, 110,  68),  # sunlit terracotta crown
    "carapace_side": (122,  62,  36),  # deeper carapace flank
    "fovea":         ( 56,  28,  18),  # recessed thoracic fovea pit
    "sternum":       ( 62,  36,  26),  # dark umber underside
    "sternum_rim":   ( 82,  46,  32),  # layered ventral plate edge
    "eye_ridge":     ( 58,  30,  20),  # dark brow tubercle
    "eye_main":      ( 20,  14,  13),  # glossy obsidian eye
    "eye_side":      ( 24,  16,  15),  # glossy obsidian eye
    "chelicera":     ( 78,  38,  24),  # deep dark reddish-brown arching jaws
    "chelicera_hi":  ( 98,  48,  30),  # rounded dorsal jaw ridge highlight
    "chelicera_tip": ( 56,  26,  16),  # dark lower fang cuff
    "fang_base":     ( 44,  22,  16),  # dark fang socket
    "fang":          ( 20,  13,  11),  # obsidian curved scythe fangs
    "abdomen":       (148,  68,  34),  # rich burnt rust-orange
    "abdomen_top":   (164,  80,  42),  # sunlit rust-orange crown
    "abdomen_base":  (108,  48,  26),  # darker waist & rear dome
    "spinneret":     (118,  60,  36),  # warm brown spinnerets
    "spinneret_tip": ( 84,  42,  24),  # darker tips
    "palp_upper":    (152,  82,  46),  # cinnamon pedipalp upper
    "palp_lower":    (132,  66,  34),  # rust pedipalp lower
    "leg_coxa":      (118,  56,  30),  # darker coxa root (adds visual breathing space at carapace!)
    "leg_femur":     (160,  82,  42),  # warm burnt cinnamon femur
    "leg_femur_top": (176,  96,  52),  # sunlit dorsal muscle bevel
    "leg_tibia":     (146,  72,  36),  # rich rust tibia
    "leg_drumstick": (154,  74,  36),  # chunky Pair IV hind tibia drumstick
    "leg_meta":      (124,  58,  28),  # deeper terracotta metatarsus
    "leg_band":      (208, 146,  92),  # iconic pale sand/tan joint band
    "leg_tarsus":    ( 56,  30,  20),  # dark umber tarsus shaft
    "leg_tarsus_pad":( 42,  22,  15),  # dark velvety scopula foot pad
}


def _paint_hair_comb(box, face, x, y, z):
    allowed = box.get("_hair_faces", ("north", "south"))
    if face not in allowed:
        return (0, 0, 0, 0)
    o, sz = box["origin"], box["size"]
    ct = box.get("_texels", 6.0)
    len_px = sz[0] if face in ("north", "south") else sz[2]
    u_len = ((x - o[0]) if face in ("north", "south") else (z - o[2])) / max(len_px, 1e-4)
    v_raw = (y - o[1]) / max(sz[1], 1e-4)
    v_out = v_raw if box.get("_hair_dir", 1) > 0 else (1.0 - v_raw)
    w_tex = max(1, round(len_px * ct))
    h_tex = max(1, round(sz[1] * ct))
    ix = max(0, min(w_tex - 1, int(u_len * w_tex)))
    iy = max(0, min(h_tex - 1, int(v_out * h_tex)))
    seed = box.get("_hair_seed", 1)
    s_dir = box.get("_hair_s", 1)
    step = (1 if s_dir > 0 else -1) if iy >= max(2, h_tex // 2) else 0
    root_ix = ix - step
    if root_ix < 0 or root_ix >= w_tex:
        return (0, 0, 0, 0)
    grp, sub = root_ix // 3, root_ix % 3
    h1 = hash3(grp * 11 + seed, seed * 7, 19)
    h2 = hash3(grp * 17 + seed, seed * 5, 37)
    if h1 < 0.12 or sub != (0 if h2 < 0.55 else 1):
        return (0, 0, 0, 0)
    max_iy = max(1, int(round((0.55 + 0.45 * ((h1 - 0.12) / 0.88)) * (h_tex - 1))))
    if iy > max_iy:
        return (0, 0, 0, 0)
    t = iy / max(max_iy, 1)
    col = mix((145, 64, 30), (232, 174, 114), t ** 0.85)
    k = 0.92 + 0.16 * h2
    return (max(0, min(255, int(col[0] * k))), max(0, min(255, int(col[1] * k))), max(0, min(255, int(col[2] * k))), 255)


def paint_spider(box, face, x, y, z):
    part = box.get("_part", "carapace")
    if part.startswith("hair_"):
        return _paint_hair_comb(box, face, x, y, z)
    base = PLAIN_COLORS.get(part, (150, 80, 45))
    if part in ("eye_main", "eye_side") and face == "north":
        o, sz = box["origin"], box["size"]
        u = (x - o[0]) / max(sz[0], 1e-4)
        v = (o[1] + sz[1] - y) / max(sz[1], 1e-4)
        if 0.16 <= u <= 0.46 and 0.14 <= v <= 0.46:
            return (244, 248, 255)
        if 0.56 <= u <= 0.72 and 0.62 <= v <= 0.78:
            return (110, 122, 138)
        return base
    n = (hash3(int(x * 3.0), int(y * 3.0), int(z * 3.0)) - 0.5) * 0.07
    face_k = {"up": 1.07, "down": 0.78, "north": 1.02, "south": 0.94, "east": 0.97, "west": 0.97}.get(face, 1.0)
    k = max(0.65, min(1.18, face_k + n))
    return tuple(max(0, min(255, round(c * k))) for c in base)


def world_bounds(bones, include_hair=False):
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
            if not include_hair and c.get("_part", "").startswith("hair_"):
                continue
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


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_spider)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones, include_hair=False)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    ab_boxes = len(next(b["cubes"] for b in bones if b["name"] == "abdomen"))
    w_px, h_px, l_px = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    print("King Baboon Tarantula — Stage 3 v5 Solid Sculpture (Fur Off):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes} (Abdomen alone: {ab_boxes} boxes), Face clashes: {len(clashes)}")
    if clashes:
        for cl in clashes[:12]:
            print("  CLASH:", cl)
    print(f"  Bounds (model px): X=[{mn[0]:.2f}, {mx[0]:.2f}] W={w_px:.2f}px ({w_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Y=[{mn[1]:.2f}, {mx[1]:.2f}] H={h_px:.2f}px ({h_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Z=[{mn[2]:.2f}, {mx[2]:.2f}] L={l_px:.2f}px ({l_px * MODEL_SCALE / 16:.3f}b)")
    print("  Foot tarsus min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k or "pedipalp" in k})
    print("  Abdomen & jaws min-Y:", {k: bmin[k] for k in ("body", "abdomen", "fang_left", "chelicera_left") if k in bmin})


if __name__ == "__main__":
    main()
