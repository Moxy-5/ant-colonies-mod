"""King Baboon Tarantula (Pelinobius muticus) — Model & Workshop Builder (tools/king_baboon_spider_models.py).

First Spider & First Eight-Legged Animal (antcolonies:king_baboon_spider, savanna, 'eight_legged' family).
Working model grid at MODEL_SCALE = 0.50 in-game (32 model px = 1.0 real block, px = 0.03125 blocks/px):
  - Overall legspan width: ~0.80 blocks (25.6 px, Pair III left-to-right tip)
  - Overall length:        ~0.76 blocks (24.3 px, Pair I tip to Pair IV tip)
  - Overall height:        ~0.37 blocks (11.8 px, plump abdomen dome & high arched knees)

Stage 2 (Plain 3D Shape):
  - Broad low-shield carapace (prosoma) + ventral sternum + raised front ocular turret with 8 3D eyes in 2 rows
  - 2 separately articulated chunky chelicerae + curved obsidian fangs (fang_left/right)
  - 2 articulated 2-segment front pedipalps flanking the chelicerae
  - Plump rounded 7-ring chamfered ovoid abdomen pivoting at the pedicel waist (+14 deg tilt) + 2 rear spinnerets
  - 8 articulated 3-bone arched walking legs in pure radial vertical planes (exact y=0.000 foot grounding, pure
    single-axis Z knee & ankle hinges, zero gimbal twist), with +24% chunky King Baboon hind legs (Pair IV)

Run:
    python tools/king_baboon_spider_models.py
    python tools/workshop.py snapshot king_baboon_spider --note "Stage 2 plain 3D shape"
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
ABDOMEN_PLUMP = 1.02   # abdomen width/height plumpness (1.02 = lush reference ovoid dome)
ABDOMEN_TILT  = 4.0    # gentle rear abdomen pitch from pedicel waist (deg; dome curves naturally down at rear!)
HIND_BULK     = 1.24   # King Baboon signature chunky Pair IV hind legs (+24%)
LEG_SPLAY     = 1.00   # overall legspan width scale (1.00 = 25.6 px = 0.80 blocks)
KNEE_ARCH     = 1.00   # leg knee arch height scale (1.00 = powerful crouching tarantula arch)
BODY_LIFT     = 0.00   # vertical body clearance offset (px)
WORKSHOP_LOOK = "plain"  # Stage 2: "plain" (warm clay region colors); Stage 4: "painted"

TEXELS = 2.0

WORKSHOP_SHAPE = [
    ("ABDOMEN_PLUMP", "Abdomen plumpness",           0.82, 1.18, 0.02),
    ("ABDOMEN_TILT",  "Abdomen rear tilt (deg)",      4.0, 22.0, 1.0),
    ("HIND_BULK",     "Pair IV hind leg bulk",       1.00, 1.40, 0.02),
    ("LEG_SPLAY",     "Legspan width scale",         0.85, 1.15, 0.02),
    ("KNEE_ARCH",     "Knee arch height scale",      0.80, 1.20, 0.02),
    ("BODY_LIFT",     "Body ground clearance (px)", -0.80, 1.20, 0.10),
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
# Geometry Helpers
# ---------------------------------------------------------------------------
def _oct_ring_z(cubes, z0, z1, cy, rx, ry, part, cz_off=0.0):
    """3-box chamfered octagonal ring along Z (zero coplanar faces when neighbors have distinct rx/ry)."""
    if min(rx, ry) < 1.8:
        cubes.append(cube([-rx, cy - ry, z0 + cz_off], [rx, cy + ry, z1 + cz_off], part))
        return
    # Tall-narrow core, wide-flat core, and mid-diagonal bevel (slightly inset along Z by 0.03 to avoid end-cap clash)
    cubes.append(cube([-rx * 0.66, cy - ry,        z0 + cz_off],        [rx * 0.66, cy + ry,        z1 + cz_off],        part))
    cubes.append(cube([-rx,        cy - ry * 0.62, z0 + cz_off + 0.03], [rx,        cy + ry * 0.62, z1 + cz_off - 0.03], part))
    cubes.append(cube([-rx * 0.87, cy - ry * 0.85, z0 + cz_off + 0.06], [rx * 0.87, cy + ry * 0.85, z1 + cz_off - 0.06], part))


def _box_along_x(s, x0, x1, y0, y1, z0, z1, part):
    """Creates a cube in bone-local space where outward direction is +s*X (s=+1 left, s=-1 right)."""
    a, b = s * x0, s * x1
    return cube([min(a, b), y0, z0], [max(a, b), y1, z1], part)


def _radial_limb_3(prefix, s, parent, hip, foot_xz, knee_frac, knee_y, ankle_frac, ankle_y,
                   r_femur, r_tibia, r_tarsus, foot_y=0.0):
    """Builds a 3-bone spider walking leg (femur -> tibia -> tarsus) lying strictly in its radial vertical plane.

    All cubes are axis-aligned along +s*X in their own bone frame:
      - femur bone uses world rotation M1 = turn_y(s*psi) * turn_z(s*a1)
      - tibia bone uses pure single-axis Z hinge [0, 0, -s*(a2 - a1)]
      - tarsus bone uses pure single-axis Z hinge [0, 0, -s*(a3 - a2)]
    Guarantees exact mathematical foot grounding at foot_y (0.000 px) and zero joint gimbal skew.
    """
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    # psi = horizontal angle from outward axis (+s*X) toward forward (-Z):
    # left (s=+1): (cos psi, -sin psi) = (dx/R, dz/R) -> psi = atan2(-dz, dx)
    # right (s=-1): (-cos psi, -sin psi) = (dx/R, dz/R) -> psi = atan2(-dz, -dx)
    psi = math.degrees(math.atan2(-dz, s * dx))

    # Radial coordinates (r, y) of hip, knee, ankle, and ground tip (adjusting tip center slightly for tarsus radius)
    r_tip = max(0.35, r_tarsus * 0.72)
    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    # Tarsus end center lands so its lowest corner touches y = foot_y cleanly
    r3 = R
    # First estimate steep angle a3 to compute exact center offset above foot_y
    a3_est = math.degrees(math.atan2(foot_y - y2, max(0.2, r3 - r2)))
    # A box of half-height r_tip tilted at angle a3 extends down by r_tip * cos(a3) below its centerline at the end
    y_end_center = foot_y + r_tip * math.cos(math.radians(abs(a3_est))) * 0.92
    # Also the end face extends horizontally/vertically: compute exact corner drop
    # Actually at end x = L3, local corners are (L3, ±r_tip, ±r_tip). Under turn_z(s*a3), y = y_end + (±r_tip)*cos(a3).
    # So exact bottom y of the end cap = y_end - r_tip * cos(a3)!
    y3 = foot_y + r_tip * math.cos(math.radians(abs(a3_est)))

    L1 = math.hypot(r1 - r0, y1 - y0)
    L2 = math.hypot(r2 - r1, y2 - y1)
    L3 = math.hypot(r3 - r2, y3 - y2)

    a1 = math.degrees(math.atan2(y1 - y0, r1 - r0))
    a2 = math.degrees(math.atan2(y2 - y1, r2 - r1))
    a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))
    # One refinement pass so bottom corner hits foot_y within 0.001 px
    y3 = foot_y + r_tip * math.cos(math.radians(abs(a3)))
    L3 = math.hypot(r3 - r2, y3 - y2)
    a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))

    # World matrix for femur: turn_y(s*psi) * turn_z(s*a1)
    # Wait: verify turn_z(s*a1) on [+s, 0, 0]:
    # turn_z(d) * [x, y, 0] = [x*cos(d) - y*sin(d), x*sin(d) + y*cos(d), 0]
    # For x = +s: y_out = s * sin(d). We want y_out = +sin(a1), so d = s * a1!
    # Check: s * sin(s * a1) = s^2 * sin(a1) = +sin(a1). Exact for both left & right!
    M1 = mat_mul(turn_y(s * psi), turn_z(s * a1))
    r1_deg = rot(M1)

    # Local hinge rotations for tibia & tarsus (pure Z axis in femur's local frame!):
    # euler([0, 0, rz]) = turn_z(-rz). We want turn_z(s * delta_a), so rz = -s * delta_a!
    r2_deg = [0.0, 0.0, round(-s * (a2 - a1), 3)]
    r3_deg = [0.0, 0.0, round(-s * (a3 - a2), 3)]

    # Pre-rotation rest pivots along +s*X
    p_femur  = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tibia  = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tarsus = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    # --- Femur cubes (coxa base overlap -> chunky muscular shaft -> pale knee band collar) ---
    rf = r_femur
    fx0 = hx / s
    fem_cubes = [
        # Main muscular femur shaft (overlaps slightly into coxa socket & knee pivot)
        _box_along_x(s, fx0 - 0.55, fx0 + L1 * 0.84, hy - rf * 0.96, hy + rf * 1.04, hz - rf * 0.92, hz + rf * 0.92, "leg_femur"),
        # Distal pale-tan knee/patella joint collar (seals knee cleanly on bend!)
        _box_along_x(s, fx0 + L1 * 0.78, fx0 + L1 + rf * 0.62, hy - rf * 0.88, hy + rf * 0.96, hz - rf * 0.86, hz + rf * 0.86, "leg_band"),
    ]

    # --- Tibia cubes (knee overlap -> strong arching tibia -> pale ankle band collar) ---
    rt = r_tibia
    tib_x0 = hx + s * L1
    tib_cubes = [
        # Main tibia shaft (starts slightly behind knee pivot for solid bend)
        _box_along_x(s, tib_x0 / s - rt * 0.52, tib_x0 / s + L2 * 0.82, hy - rt * 0.95, hy + rt * 1.00, hz - rt * 0.90, hz + rt * 0.90, "leg_tibia"),
        # Distal pale-tan ankle band collar
        _box_along_x(s, tib_x0 / s + L2 * 0.76, tib_x0 / s + L2 + rt * 0.45, hy - rt * 0.84, hy + rt * 0.88, hz - rt * 0.82, hz + rt * 0.82, "leg_band"),
    ]

    # --- Tarsus / Metatarsus cubes (upper rust-brown metatarsus -> dark velvety tarsus foot tip!) ---
    rm = r_tarsus
    tar_x0 = hx + s * (L1 + L2)
    tar_cubes = [
        # Upper metatarsus (rust-orange/brown, overlaps ankle joint)
        _box_along_x(s, tar_x0 / s - rm * 0.48, tar_x0 / s + L3 * 0.54, hy - rm * 0.94, hy + rm * 0.94, hz - rm * 0.90, hz + rm * 0.90, "leg_meta"),
        # Lower dark velvety tarsus foot tip (tapers slightly to grounded foot pad)
        _box_along_x(s, tar_x0 / s + L3 * 0.48, tar_x0 / s + L3, hy - r_tip, hy + r_tip, hz - r_tip * 0.95, hz + r_tip * 0.95, "leg_tarsus"),
    ]

    return [
        {"name": f"{prefix}_femur",  "parent": parent,             "pivot": p_femur,  "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia",  "parent": f"{prefix}_femur",  "pivot": p_tibia,  "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia",  "pivot": p_tarsus, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def _radial_pedipalp_2(prefix, s, parent, hip, tip_xz, knee_frac, knee_y, tip_y, r1, r2):
    """Builds a 2-bone front pedipalp (feeler leg) flanking the chelicerae in its radial vertical plane."""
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

    c1 = [
        _box_along_x(s, hx / s - 0.35, hx / s + L1 * 0.80, hy - r1, hy + r1, hz - r1 * 0.92, hz + r1 * 0.92, "palp_upper"),
        _box_along_x(s, hx / s + L1 * 0.72, hx / s + L1 + r1 * 0.50, hy - r1 * 0.90, hy + r1 * 0.92, hz - r1 * 0.86, hz + r1 * 0.86, "leg_band"),
    ]
    x2 = hx + s * L1
    c2 = [
        _box_along_x(s, x2 / s - r2 * 0.45, x2 / s + L2 * 0.58, hy - r2, hy + r2, hz - r2 * 0.92, hz + r2 * 0.92, "palp_lower"),
        _box_along_x(s, x2 / s + L2 * 0.52, x2 / s + L2, hy - r2 * 0.84, hy + r2 * 0.84, hz - r2 * 0.82, hz + r2 * 0.82, "leg_tarsus"),
    ]
    return [
        {"name": f"{prefix}1", "parent": parent,        "pivot": p1, "rotation": r1_deg, "cubes": c1},
        {"name": f"{prefix}2", "parent": f"{prefix}1",  "pivot": p2, "rotation": r2_deg, "cubes": c2},
    ]


# ---------------------------------------------------------------------------
# Full Spider Builder
# ---------------------------------------------------------------------------
def build_bones():
    by = 4.15 + BODY_LIFT
    bones = [
        {"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []},
    ]

    # 1. PROSOMA / CARAPACE (`body` bone) ---------------------------------------------------------
    # Broad low-shield cephalothorax from z=-6.0 (eye brow) to z=+1.0 (pedicel waist)
    body_cubes = [
        # Ventral dark sternum plate (underside of prosoma, clean clearance above ground)
        cube([-2.75, by - 1.55, -5.05], [2.75, by - 0.55,  0.55], "sternum"),
        # Lower coxal side belt (solid base where all 8 legs + 2 pedipalps plug in)
        cube([-3.35, by - 1.10, -5.35], [3.35, by + 0.55,  0.35], "carapace_side"),
        # Mid broad shield carapace
        cube([-3.55, by - 0.45, -5.60], [3.55, by + 1.15,  0.65], "carapace"),
        # Upper rounded carapace crown (chamfered narrower top)
        cube([-2.85, by + 0.95, -5.30], [2.85, by + 1.95,  0.55], "carapace_top"),
        # Top central dorsal cap (subtle dome peak + thoracic fovea depression area)
        cube([-1.95, by + 1.80, -4.65], [1.95, by + 2.28, -0.05], "carapace_top"),
        # Front tapered cephalic forehead (leads smoothly into eye ridge & chelicerae)
        cube([-2.45, by - 0.30, -6.25], [2.45, by + 1.40, -5.10], "carapace"),
        # Rear narrowed pedicel collar (seamless join into abdomen waist!)
        cube([-2.15, by - 0.52,  0.25], [2.15, by + 1.08,  1.25], "carapace_side"),

        # Raised dark ocular tubercle / brow ridge across the front forehead
        cube([-1.85, by + 0.98, -6.46], [1.85, by + 1.72, -5.45], "eye_ridge"),
    ]

    # 8 Glossy Black 3D Eyes in 2 Neat Rows (matching the reference close-up!)
    # Front lower row (4 eyes: 2 larger central AME + 2 outer ALE)
    for sx in (-1, 1):
        # Central AME (slightly bigger & prominent!)
        body_cubes.append(_eye_cube([sx * 0.48 - 0.28, by + 1.05, -6.72], [sx * 0.48 + 0.28, by + 1.58, -6.38], "eye_main"))
        # Outer ALE
        body_cubes.append(_eye_cube([sx * 1.26 - 0.22, by + 1.08, -6.64], [sx * 1.26 + 0.22, by + 1.52, -6.32], "eye_side"))
        # Upper rear row: inner PME (slightly higher & set slightly back)
        body_cubes.append(_eye_cube([sx * 0.78 - 0.20, by + 1.54, -6.54], [sx * 0.78 + 0.20, by + 1.92, -6.14], "eye_side"))
        # Upper rear row: outer PLE (corner watch-eyes)
        body_cubes.append(_eye_cube([sx * 1.52 - 0.20, by + 1.48, -6.36], [sx * 1.52 + 0.20, by + 1.86, -5.98], "eye_side"))

    bones.append({"name": "body", "parent": "root", "pivot": [0.0, round(by, 3), -2.5], "cubes": body_cubes})

    # 2. CHELICERAE & FANGS (`chelicera_left/right` -> `fang_left/right`) -------------------------
    # Chunky dark-umber vertical jaws tucked right under the front eye ridge
    for s, side in ((1, "left"), (-1, "right")):
        cx = s * 1.02
        cpiv = [round(cx, 3), round(by + 0.50, 3), -5.85]
        chel_cubes = [
            # Upper rounded chelicera bulge (protruding forward under the eyes)
            cube([cx - 0.80, by - 0.90, -7.25], [cx + 0.80, by + 0.75, -5.55], "chelicera"),
            # Mid chunky vertical chelicera column
            cube([cx - 0.74, by - 1.95, -7.12], [cx + 0.74, by - 0.65, -5.65], "chelicera"),
            # Lower slightly tapered fang socket base
            cube([cx - 0.60, by - 2.38, -6.92], [cx + 0.60, by - 1.70, -5.78], "chelicera_tip"),
        ]
        # Slight natural forward-down curve
        bones.append({
            "name": f"chelicera_{side}", "parent": "body",
            "pivot": cpiv, "rotation": [10.0, s * -4.0, 0.0], "cubes": chel_cubes,
        })
        # Curved dark obsidian fang underneath each chelicera!
        fpiv = [round(cx, 3), round(by - 2.15, 3), -6.35]
        fang_cubes = [
            # Upper fang base
            cube([cx - 0.28, by - 2.85, -6.60], [cx + 0.28, by - 2.05, -6.08], "fang"),
            # Sharp inward-curving fang tip
            rot_cube([cx - 0.19 - s * 0.13, by - 3.30, -6.46], [cx + 0.19 - s * 0.13, by - 2.72, -6.12],
                     "fang", rotation=[-14.0, 0.0, s * 22.0]),
        ]
        bones.append({
            "name": f"fang_{side}", "parent": f"chelicera_{side}",
            "pivot": fpiv, "rotation": [-12.0, 0.0, s * -6.0], "cubes": fang_cubes,
        })

    # 3. PLUMP ROUNDED ABDOMEN (`abdomen` bone + 2 rear `spinneret_*`) ----------------------------
    # Pivots at the pedicel waist [0, by + 0.45, 0.80] with a lush arched dome peaking in mid-rear and curving
    # smoothly DOWN at the rear cap so spinnerets sit naturally at lower-mid back (matching Side & Rear views!)
    ab_piv = [0.0, round(by + 0.45, 3), 0.80]
    ab_y = by + 1.85
    p = ABDOMEN_PLUMP
    # 7 smooth longitudinal ovoid slices along +Z from pedicel (0.45) to rear dome (11.55)
    ab_cubes = []
    # Ring 0: pedicel waist collar (nested solidly into rear carapace)
    _oct_ring_z(ab_cubes, 0.45, 1.85, ab_y - 0.85, 2.05 * p, 1.80 * p, "abdomen_base")
    # Ring 1: anterior shoulder swell (rises boldly right behind the carapace!)
    _oct_ring_z(ab_cubes, 1.65, 3.55, ab_y + 0.05, 3.55 * p, 3.10 * p, "abdomen")
    # Ring 2: broad front-mid dome (high arched crest)
    _oct_ring_z(ab_cubes, 3.35, 5.60, ab_y + 0.58, 4.42 * p, 3.85 * p, "abdomen_top")
    # Ring 3: peak plump tarantula belly & crown (9.2 px wide x 8.0 px tall!)
    _oct_ring_z(ab_cubes, 5.40, 7.75, ab_y + 0.55, 4.55 * p, 3.92 * p, "abdomen_top")
    # Ring 4: rounded rear slope (gently curving downward toward the rear!)
    _oct_ring_z(ab_cubes, 7.55, 9.65, ab_y + 0.08, 3.95 * p, 3.45 * p, "abdomen")
    # Ring 5: posterior rounded cap (2-box cross, tucked cleanly down)
    ab_cubes.append(cube([-2.82 * p, ab_y - 0.45 - 2.05 * p, 9.45], [2.82 * p, ab_y - 0.45 + 2.05 * p, 10.90], "abdomen"))
    ab_cubes.append(cube([-2.14 * p, ab_y - 0.45 - 2.55 * p, 9.49], [2.14 * p, ab_y - 0.45 + 2.55 * p, 10.86], "abdomen"))
    # Ring 6: rear dome boss
    ab_cubes.append(cube([-1.52 * p, ab_y - 0.78 - 1.38 * p, 10.70], [1.52 * p, ab_y - 0.78 + 1.38 * p, 11.55], "abdomen_base"))

    bones.append({
        "name": "abdomen", "parent": "body",
        "pivot": ab_piv, "rotation": [round(ABDOMEN_TILT, 3), 0.0, 0.0], "cubes": ab_cubes,
    })

    # 2 Articulated Rear Spinnerets (lower-mid rear curve, visible in Side, Top, Bottom & Rear views!)
    for s, side in ((1, "left"), (-1, "right")):
        sp_x = s * 0.92 * p
        sp_y = ab_y - 1.35
        sp_z = 11.10
        sp_cubes = [
            cube([sp_x - 0.36, sp_y - 0.36, sp_z - 0.20], [sp_x + 0.36, sp_y + 0.36, sp_z + 0.95], "spinneret"),
            cube([sp_x - 0.24, sp_y - 0.24, sp_z + 0.85], [sp_x + 0.24, sp_y + 0.24, sp_z + 1.72], "spinneret_tip"),
        ]
        bones.append({
            "name": f"spinneret_{side}", "parent": "abdomen",
            "pivot": [round(sp_x, 3), round(sp_y, 3), round(sp_z, 3)],
            "rotation": [6.0, s * 18.0, 0.0], "cubes": sp_cubes,
        })

    # 4. 2 FRONT PEDIPALPS (`pedipalp_l1/l2`, `pedipalp_r1/r2`) -----------------------------------
    # Clearly flanking the chelicerae in Front, Hero 3/4 & Top views!
    for s, side in ((1, "l"), (-1, "r")):
        bones.extend(_radial_pedipalp_2(
            f"pedipalp_{side}", s, "body",
            hip=[s * 2.25, by - 0.20, -5.20],
            tip_xz=[s * 3.85 * LEG_SPLAY, -8.85],
            knee_frac=0.54,
            knee_y=by + 1.15 * KNEE_ARCH,
            tip_y=0.60,
            r1=0.76, r2=0.64,
        ))

    # 5. 8 ARTICULATED WALKING LEGS (`leg_l1..l4`, `leg_r1..r4`) ----------------------------------
    # Exact stance footprints calibrated to 25.6 px (0.80 blocks) wide x 24.5 px (0.77 blocks) long
    # Powerful crouching tarantula knee arches (knee_frac 0.45-0.48) so legs sprawl boldly out from the body!
    # Pair IV gets HIND_BULK (+24%) for the iconic King Baboon chunky drumstick hind legs!
    hb = HIND_BULK
    sp = LEG_SPLAY
    ka = KNEE_ARCH
    leg_specs = [
        # (idx, hip_xyz, foot_xz, knee_frac, knee_y, ankle_frac, ankle_y, r_femur, r_tibia, r_tarsus)
        (1, (2.55, by - 0.35, -4.55), ( 7.75 * sp, -11.55), 0.47, 8.35 * ka, 0.79, 4.15, 0.96, 0.86, 0.70),
        (2, (2.95, by - 0.35, -3.10), (11.50 * sp,  -5.85), 0.46, 8.75 * ka, 0.78, 4.30, 1.00, 0.88, 0.72),
        (3, (2.91, by - 0.35, -1.55), (12.25 * sp,   1.85), 0.45, 8.55 * ka, 0.77, 4.20, 0.96, 0.86, 0.70),
        (4, (2.55, by - 0.25, -0.10), ( 8.45 * sp,  11.65), 0.47, 9.25 * ka, 0.78, 4.75, 0.96 * hb, 0.95 * hb, 0.72 * (0.5 + 0.5 * hb)),
    ]
    for idx, (hx, hy, hz), (fx, fz), kf, ky, af, ay, rf, rt, rm in leg_specs:
        for s, side in ((1, "l"), (-1, "r")):
            bones.extend(_radial_limb_3(
                f"leg_{side}{idx}", s, "body",
                hip=[s * hx, hy, hz],
                foot_xz=[s * fx, fz],
                knee_frac=kf, knee_y=ky,
                ankle_frac=af, ankle_y=ay,
                r_femur=rf, r_tibia=rt, r_tarsus=rm,
                foot_y=0.0,
            ))

    return bones


# ---------------------------------------------------------------------------
# Stage 2 Plain-Color Clay/Region Painter (sampled directly from the artwork palette!)
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "carapace":      (166,  92,  55),  # warm golden cinnamon (#a65c37)
    "carapace_top":  (182, 108,  66),  # lighter sunlit terracotta crown
    "carapace_side": (122,  62,  36),  # deeper carapace flank
    "sternum":       ( 72,  42,  30),  # dark umber underside (#482a1e)
    "eye_ridge":     ( 64,  34,  22),  # dark brow tubercle
    "eye_main":      ( 22,  16,  14),  # glossy obsidian eye
    "eye_side":      ( 26,  18,  16),  # glossy obsidian eye
    "chelicera":     ( 84,  42,  26),  # deep dark reddish-brown jaws
    "chelicera_tip": ( 62,  30,  18),  # darker lower chelicera
    "fang":          ( 24,  15,  12),  # obsidian curved fangs
    "abdomen":       (148,  68,  34),  # rich burnt rust-orange (#944422)
    "abdomen_top":   (162,  78,  40),  # sunlit rust-orange crown
    "abdomen_base":  (108,  48,  26),  # darker waist & rear dome
    "spinneret":     (118,  60,  36),  # warm brown spinnerets
    "spinneret_tip": ( 84,  42,  24),  # darker tips
    "palp_upper":    (152,  82,  46),  # cinnamon pedipalp upper
    "palp_lower":    (132,  66,  34),  # rust pedipalp lower
    "leg_femur":     (160,  82,  42),  # warm burnt cinnamon femur
    "leg_tibia":     (146,  72,  36),  # rich rust tibia
    "leg_meta":      (124,  58,  28),  # deeper terracotta metatarsus
    "leg_band":      (205, 144,  90),  # iconic pale sand/tan joint band (#cd905a)
    "leg_tarsus":    ( 52,  28,  18),  # dark umber-black grounded tarsus tip
}


def _eye_cube(lo, hi, part):
    c = cube(lo, hi, part)
    c["_texels"] = 6.0
    return c


def paint_spider(box, face, x, y, z):
    part = box.get("_part", "carapace")
    base = PLAIN_COLORS.get(part, (150, 80, 45))
    # Crisp glossy white specular glint on front face of the 8 3D eyes!
    if part in ("eye_main", "eye_side") and face == "north":
        o, sz = box["origin"], box["size"]
        u = (x - o[0]) / max(sz[0], 1e-4)
        v = (o[1] + sz[1] - y) / max(sz[1], 1e-4)
        if 0.16 <= u <= 0.46 and 0.14 <= v <= 0.46:
            return (244, 248, 255)
        if 0.56 <= u <= 0.72 and 0.62 <= v <= 0.78:
            return (110, 122, 138)
        return base
    # Subtle Minecraft directional shading + very gentle block-grain (Stage 2 stays clean & plain!)
    n = (hash3(int(x * 3.0), int(y * 3.0), int(z * 3.0)) - 0.5) * 0.08
    face_k = {"up": 1.07, "down": 0.78, "north": 1.02, "south": 0.94, "east": 0.97, "west": 0.97}.get(face, 1.0)
    k = max(0.65, min(1.18, face_k + n))
    return tuple(max(0, min(255, round(c * k))) for c in base)


def world_bounds(bones):
    """Exact transformed world-space bounding box + per-foot-tip min-Y audit."""
    by_name = {b["name"]: b for b in bones}
    world_pos = {}
    world_mat = {}

    def solve(name):
        if name in world_mat:
            return world_pos[name], world_mat[name]
        b = by_name[name]
        p_name = b.get("parent")
        piv = b["pivot"]
        if p_name:
            pp, pm = solve(p_name)
            rel = vsub(piv, by_name[p_name]["pivot"])
            wp = vadd(pp, mat_vec(pm, rel))
            lm = euler(b["rotation"]) if b.get("rotation") else [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
            wm = mat_mul(pm, lm)
        else:
            wp = list(piv)
            wm = euler(b["rotation"]) if b.get("rotation") else [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        world_pos[name], world_mat[name] = wp, wm
        return wp, wm

    mn = [1e9, 1e9, 1e9]
    mx = [-1e9, -1e9, -1e9]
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
        if b.get("cubes"):
            bone_min_y[b["name"]] = round(bmin, 3)
    return mn, mx, bone_min_y


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_spider)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w_px = mx[0] - mn[0]
    h_px = mx[1] - mn[1]
    l_px = mx[2] - mn[2]
    print(f"King Baboon Tarantula — Stage 2 Plain 3D Shape:")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes} / 250 budget, Face clashes: {len(clashes)}")
    if clashes:
        for cl in clashes[:10]:
            print("  CLASH:", cl)
    print(f"  Bounds (model px): X=[{mn[0]:.2f}, {mx[0]:.2f}] W={w_px:.2f}px ({w_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Y=[{mn[1]:.2f}, {mx[1]:.2f}] H={h_px:.2f}px ({h_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Z=[{mn[2]:.2f}, {mx[2]:.2f}] L={l_px:.2f}px ({l_px * MODEL_SCALE / 16:.3f}b)")
    print("  Foot tarsus min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k or "pedipalp" in k})
    print("  Abdomen & body min-Y:", {k: bmin[k] for k in ("body", "abdomen", "fang_left", "chelicera_left") if k in bmin})


if __name__ == "__main__":
    main()
