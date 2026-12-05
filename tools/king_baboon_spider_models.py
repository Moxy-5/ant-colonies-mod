"""King Baboon Tarantula (Pelinobius muticus) — Model & Workshop Builder (tools/king_baboon_spider_models.py).

First Spider & First Eight-Legged Animal (antcolonies:king_baboon_spider, savanna, 'eight_legged' family).
Working model grid at MODEL_SCALE = 0.35 in-game (45.7143 model px = 1.0 real block, px = 0.021875 blocks/px):
  - Overall legspan width: ~0.70 blocks (31.89 px, Pair III left-to-right tip — wide open tarantula stance!)
  - Overall length:        ~0.68 blocks (31.22 px, Pair I tip to Pair IV tip)
  - Overall height:        ~0.26 blocks (11.82 px, smooth ovoid abdomen dome & arched knees)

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
MODEL_SCALE   = 0.35   # 45.7143 model px = 1.0 real block (px = 0.021875 -> 0.70-block legspan)
ABDOMEN_PLUMP = 1.00   # abdomen width/height plumpness (1.00 = lush smooth ovoid dome)
ABDOMEN_TILT  = 4.0    # gentle rear abdomen pitch from pedicel waist (deg)
HIND_BULK     = 1.22   # King Baboon signature chunky Pair IV hind legs (+22%)
LEG_SPLAY     = 1.00   # overall legspan width scale (1.00 = 32.0 px = 1.00 block)
KNEE_ARCH     = 1.00   # leg knee arch height scale (1.00 = bold arched tarantula stance)
BODY_LIFT     = 0.00   # vertical body clearance offset (px)
SHOW_SETAE    = 1      # 1 = approved Crossed-V Spikes setae hair combs (+69 boxes); 0 = clean solid sculpture
FANG_SCALE    = 1.5    # the fangs 1.5 times Neon's v12 size (the user, 2026-12-03; _build_macro_fang_a)
WORKSHOP_LOOK = "rich" # "rich" = Stage 4 mottled King Baboon pixel art; "plain" = Stage 3 clay

TEXELS = 2.5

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

    # --- Tarsus / Metatarsus (upper rust metatarsus -> dark velvety tarsus -> grounded scopula pad) ---
    rm = r_tarsus
    mx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        _box_along_x(s, mx0 - rm * 0.46, mx0 + L3 * 0.55, hy - rm * 0.92, hy + rm * 0.92, hz - rm * 0.88, hz + rm * 0.88, "leg_meta"),
        _box_along_x(s, mx0 + L3 * 0.49, mx0 + L3 * 0.86, hy - r_tip * 0.92, hy + r_tip * 0.92, hz - r_tip * 0.90, hz + r_tip * 0.90, "leg_tarsus"),
        _box_along_x(s, mx0 + L3 * 0.78, mx0 + L3, hy - pad_ry, hy + pad_ry * 0.86, hz - r_tip * 1.00, hz + r_tip * 1.00, "leg_tarsus_pad"),
    ]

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
def _add_crossed_v_setae(bones):
    """Adds the user-approved Crossed-V Spikes (+69 boxes): paired +-40 deg angled hair combs on all
    walking legs & pedipalps + 7 curved radial abdomen combs + chelicera whisker fringes (360-deg silhouette!)."""
    seed = 10
    for b in bones:
        bn = b["name"]
        if bn.startswith("leg_") or bn.startswith("pedipalp_"):
            s = 1 if ("_l" in bn) else -1
            extra = []
            for c in b["cubes"]:
                pt = c.get("_part", "")
                if pt not in ("leg_femur", "leg_tibia", "leg_drumstick", "leg_meta", "palp_upper", "palp_lower"):
                    continue
                o, sz = c["origin"], c["size"]
                x0, x1 = o[0], o[0] + sz[0]
                y1 = o[1] + sz[1]
                z0, z1 = o[2], o[2] + sz[2]
                zc = (z0 + z1) * 0.5
                h = 0.88 if pt in ("leg_femur", "leg_drumstick") else (0.76 if pt == "leg_tibia" else 0.62)
                ins = 0.14
                for side_z, tilt in ((-1, -40.0), (1, 40.0)):
                    seed += 7
                    zz = zc + side_z * (sz[2] * 0.34)
                    lo = [x0 + 0.12, y1 - ins, zz - 0.02]
                    hi = [x1 - 0.12, y1 + h,   zz + 0.02]
                    piv = [(x0 + x1) * 0.5, y1 - ins, zz]
                    hc = rot_cube(lo, hi, "hair_leg", rotation=[tilt, 0.0, 0.0], pivot=piv)
                    hc["_texels"] = 6.0
                    hc["_doubleSide"] = True
                    hc["_hair_axis"] = "y"
                    hc["_hair_dir"] = 1
                    hc["_hair_faces"] = ("north", "south")
                    hc["_hair_seed"] = seed
                    hc["_hair_s"] = s
                    extra.append(hc)
            b["cubes"].extend(extra)
        elif bn == "abdomen":
            ab_arcs = (
                ( 0.00, 10.15, 4.0, 11.6, 0.92,   0.0),
                ( 2.35,  9.60, 3.8, 11.8, 0.90, -28.0),
                (-2.35,  9.60, 3.8, 11.8, 0.90,  28.0),
                ( 4.10,  8.00, 4.2, 11.4, 0.88, -56.0),
                (-4.10,  8.00, 4.2, 11.4, 0.88,  56.0),
                ( 4.60,  6.20, 4.8, 10.8, 0.84, -84.0),
                (-4.60,  6.20, 4.8, 10.8, 0.84,  84.0),
            )
            for xc, yr, z0, z1, h, tz in ab_arcs:
                seed += 11
                lo = [xc - 0.02, yr - 0.15, z0]
                hi = [xc + 0.02, yr + h,    z1]
                piv = [xc, yr - 0.15, (z0 + z1) * 0.5]
                hc = rot_cube(lo, hi, "hair_abdomen", rotation=[0.0, 0.0, tz], pivot=piv) if abs(tz) > 1e-4 else cube(lo, hi, "hair_abdomen")
                hc["_texels"] = 6.0
                hc["_doubleSide"] = True
                hc["_hair_axis"] = "y"
                hc["_hair_dir"] = 1
                hc["_hair_faces"] = ("east", "west")
                hc["_hair_seed"] = seed
                hc["_hair_s"] = 1
                b["cubes"].append(hc)
        elif bn.startswith("chelicera_"):
            s = 1 if "left" in bn else -1
            cx = s * 0.96
            seed += 5
            hc = rot_cube([cx - 0.02, 3.05, -8.85], [cx + 0.02, 4.95, -8.15], "hair_jaw",
                          rotation=[28.0, 0.0, 0.0], pivot=[cx, 4.2, -8.2])
            hc["_texels"] = 6.0
            hc["_doubleSide"] = True
            hc["_hair_axis"] = "z"
            hc["_hair_dir"] = -1
            hc["_hair_faces"] = ("east", "west")
            hc["_hair_seed"] = seed
            hc["_hair_s"] = s
            b["cubes"].append(hc)


def _build_macro_fang_a(s, fpiv):
    """Variant A (Approved) — Macro Razor Scythe Fang: 10-segment tangent-continuous curved hypodermic
    obsidian scythe (100% tucked backward +Z into the chelicera ventral furrow at rest!) + crimson
    articular membrane socket."""
    cx, fy0, fz0 = fpiv
    # FANG_SCALE (the user, 2026-12-03, after the fang compare page, tools/fang_compare.py: first 1.6, then "1.5x is
    # perfect its the biggest that also looks natural"): the whole fang, length and thickness, 1.5 times Neon's approved
    # v12 size about its hinge, so it reads in the game (2.47 px long was 0.86 of a Minecraft pixel; now 1.3)
    n_segs, total_len = 10, 2.55 * FANG_SCALE
    r_base, r_tip = 0.27 * FANG_SCALE, 0.055 * FANG_SCALE
    th0_deg, th1_deg, inward_deg = 5.0, 52.0, 11.0
    cubes = []

    # Soft crimson-amber articular membrane hinge collar right at the chelicera socket
    rc = r_base * 1.18
    mc = rot_cube(
        [cx - rc * 0.95, fy0 - rc * 0.78, fz0 - rc * 0.55],
        [cx + rc * 0.95, fy0 + rc * 0.92, fz0 + rc * 0.72],
        "fang_membrane", rotation=[th0_deg, 0.0, 0.0], pivot=[cx, fy0, fz0],
    )
    mc["_texels"] = 6.0
    cubes.append(mc)

    ds = total_len / n_segs
    pts = [[cx, fy0, fz0]]
    thetas, yaws = [], []
    for i in range(n_segs):
        u_mid = (i + 0.5) / n_segs
        th = th0_deg + (th1_deg - th0_deg) * (u_mid ** 1.22)
        yw = inward_deg * (u_mid ** 1.35)
        thetas.append(th)
        yaws.append(yw)
        tr, yr = math.radians(th), math.radians(yw)
        prev = pts[-1]
        pts.append([
            prev[0] - s * ds * math.cos(tr) * math.sin(yr),
            prev[1] + ds * math.sin(tr),
            prev[2] + ds * math.cos(tr) * math.cos(yr),
        ])

    for i in range(n_segs):
        u_mid = (i + 0.5) / n_segs
        p0, p1 = pts[i], pts[i + 1]
        pm = [(p0[k] + p1[k]) * 0.5 for k in range(3)]
        th, yw = thetas[i], yaws[i]
        taper = (1.0 - u_mid) ** 0.78
        if i == 0:
            r_y, r_x = r_base * 1.06, r_base * 0.96
        else:
            r_y = r_tip + (r_base - r_tip) * taper
            r_x = r_tip * 0.92 + (r_base * 0.78 - r_tip * 0.92) * ((1.0 - u_mid) ** 0.88)
        hl = ds * 0.63
        part = "fang_condyle" if i == 0 else ("fang_needle" if i >= n_segs - 2 else "fang_blade")
        seg = rot_cube(
            [pm[0] - r_x, pm[1] - r_y, pm[2] - hl],
            [pm[0] + r_x, pm[1] + r_y, pm[2] + hl],
            part, rotation=[round(th, 2), round(-s * yw, 2), 0.0],
            pivot=[round(pm[0], 3), round(pm[1], 3), round(pm[2], 3)],
        )
        seg["_texels"] = 6.0
        seg["_fang_u"] = u_mid
        cubes.append(seg)
    return cubes


def _build_chelicera_furrow_a(s, fpiv):
    """Recessed ventral fang furrow trough, glossy dark-amber cheliceral denticles (teeth), and
    fiery red-orange oral scopula bristle cushions on the underside of each chelicera."""
    cx, fy0, fz0 = fpiv
    cubes = []
    tr_c = rot_cube(
        [cx - 0.44, fy0 + 0.24, fz0 + 0.05],
        [cx + 0.44, fy0 + 0.62, fz0 + 2.05],
        "furrow_trough", rotation=[24.0, 0.0, 0.0], pivot=[cx, fy0 + 0.42, fz0 + 1.05],
    )
    tr_c["_texels"] = 4.0
    cubes.append(tr_c)

    x_off = -s * 0.32
    for ti in range(5):
        u = (ti + 0.6) / 5.4
        tz = fz0 + 0.35 + u * 1.65
        ty = fy0 + 0.26 + u * 0.72
        tw = 0.095
        th = 0.14 if (ti % 2 == 0) else 0.11
        tc = rot_cube(
            [cx + x_off - tw, ty - th, tz - tw],
            [cx + x_off + tw, ty + th * 0.5, tz + tw],
            "furrow_tooth", rotation=[22.0, 0.0, 0.0], pivot=[cx + x_off, ty, tz],
        )
        tc["_texels"] = 6.0
        cubes.append(tc)

    for dz, dy, sz_y in ((0.45, 0.45, 0.32), (1.25, 0.78, 0.36)):
        bc = rot_cube(
            [cx - s * 0.56 - 0.12, fy0 + dy - sz_y * 0.5, fz0 + dz - 0.38],
            [cx - s * 0.56 + 0.12, fy0 + dy + sz_y * 0.5, fz0 + dz + 0.38],
            "oral_scopula", rotation=[24.0, 0.0, 0.0], pivot=[cx - s * 0.56, fy0 + dy, fz0 + dz],
        )
        bc["_texels"] = 5.0
        cubes.append(bc)
    return cubes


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
    # Smooth unbroken domed carapace cap (eliminates the Stage 3 hollow fovea "bald spot";
    # delicate thoracic fovea & radiating starburst grooves are painted cleanly onto the crown!)
    _oval_slab_y(body_cubes, by + 1.68, by + 2.26, -2.55, 2.26, 2.92, "carapace_crown", jitter=5)
    # Gentle sculpted anterior cephalic dome ridge flowing smoothly into the eye brow
    body_cubes.append(cube([-1.46, by + 2.06, -5.22], [1.46, by + 2.38, -2.62], "carapace_crown"))
    # Front tapered cephalic forehead (brow roof overhanging chelicerae & pedipalp coxae)
    body_cubes.append(cube([-2.32, by - 0.15, -6.52], [2.32, by + 1.52, -5.10], "carapace"))
    # Hidden dark rust-crimson oral bristle fringe / labium tucked behind the chelicerae
    # (invisible at rest; suddenly revealed between the unfolded fangs when the spider rears in threat!)
    body_cubes.append(cube([-1.12, by - 1.12, -6.48], [1.12, by - 0.34, -5.42], "oral_fringe"))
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
        f_th0 = math.radians(92.0)
        fy0 = arc_cy + arc_r * math.cos(f_th0) - 0.10   # ~3.23 (right at lower chelicera tip)
        fz0 = arc_cz - arc_r * math.sin(f_th0) + 0.12   # ~-7.88 (tucked flush under lower lip)
        fpiv = [round(cx, 3), round(fy0, 3), round(fz0, 3)]
        # Add realistic ventral fang furrow trough, cheliceral teeth & fiery oral scopula to chelicera
        chel_cubes.extend(_build_chelicera_furrow_a(s, fpiv))
        bones.append({
            "name": f"chelicera_{side}", "parent": "body",
            "pivot": cpiv, "rotation": [0.0, 0.0, 0.0], "cubes": chel_cubes,
        })

        # Approved Variant A: 10-segment Macro Razor Scythe Fang (100% tucked into furrow at rest!)
        fang_cubes = _build_macro_fang_a(s, fpiv)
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

    ab_cubes.append(cube([-2.30 * p, ab_y - 3.40 * p,  3.15 + z_sh], [2.30 * p, ab_y - 2.95 * p,  5.65 + z_sh], "abdomen_sternum"))
    ab_cubes.append(cube([-2.62 * p, ab_y - 3.62 * p,  5.75 + z_sh], [2.62 * p, ab_y - 3.12 * p,  8.55 + z_sh], "abdomen_sternum_rim"))
    ab_cubes.append(cube([-2.05 * p, ab_y - 3.30 * p,  8.65 + z_sh], [2.05 * p, ab_y - 2.85 * p, 10.85 + z_sh], "abdomen_sternum"))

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

    if SHOW_SETAE:
        _add_crossed_v_setae(bones)

    return bones


# ---------------------------------------------------------------------------
# Palettes & Painters (Stage 3 Plain Clay + Stage 4 Rich Pixel-Art Coat)
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "carapace":            (166,  92,  55),  # warm golden cinnamon (#a65c37)
    "carapace_top":        (184, 110,  68),  # sunlit terracotta crown
    "carapace_crown":      (188, 114,  72),  # smooth unbroken carapace dome
    "carapace_side":       (122,  62,  36),  # deeper carapace flank / pedicel
    "sternum":             ( 62,  36,  26),  # dark umber underside
    "sternum_rim":         ( 82,  46,  32),  # layered ventral plate edge
    "abdomen_sternum":     ( 64,  34,  24),  # dark umber ventral abdomen plate
    "abdomen_sternum_rim": ( 76,  42,  28),  # ventral abdomen sternite rib
    "eye_ridge":           ( 58,  30,  20),  # dark brow tubercle
    "eye_main":            ( 20,  14,  13),  # glossy obsidian eye
    "eye_side":            ( 24,  16,  15),  # glossy obsidian eye
    "chelicera":           ( 78,  38,  24),  # deep dark reddish-brown arching jaws
    "chelicera_hi":        ( 98,  48,  30),  # rounded dorsal jaw ridge highlight
    "chelicera_tip":       ( 56,  26,  16),  # dark lower fang cuff
    "oral_fringe":         (132,  42,  24),  # deep rust-crimson hidden mouth fringe
    "oral_scopula":        (172,  54,  24),  # fiery red-orange inner oral bristle cushion
    "furrow_trough":       ( 38,  18,  14),  # dark shadowed ventral fang furrow
    "furrow_tooth":        (108,  46,  26),  # glossy amber cheliceral denticle
    "fang_membrane":       (118,  38,  28),  # crimson articular hinge collar
    "fang_condyle":        ( 46,  16,  15),  # dark oxblood fang base
    "fang_blade":          ( 16,  10,  11),  # mirror-obsidian curved scythe blade
    "fang_needle":         ( 12,   9,  10),  # razor obsidian fang needle tip
    "abdomen":             (148,  68,  34),  # rich burnt rust-orange
    "abdomen_top":         (164,  80,  42),  # sunlit rust-orange crown
    "abdomen_base":        (108,  48,  26),  # darker waist & rear dome
    "spinneret":           (118,  60,  36),  # warm brown spinnerets
    "spinneret_tip":       ( 84,  42,  24),  # darker tips
    "palp_upper":          (152,  82,  46),  # cinnamon pedipalp upper
    "palp_lower":          (132,  66,  34),  # rust pedipalp lower
    "leg_coxa":            (118,  56,  30),  # darker coxa root
    "leg_femur":           (160,  82,  42),  # warm burnt cinnamon femur
    "leg_femur_top":       (176,  96,  52),  # sunlit dorsal muscle bevel
    "leg_tibia":           (146,  72,  36),  # rich rust tibia
    "leg_drumstick":       (154,  74,  36),  # chunky Pair IV hind tibia drumstick
    "leg_meta":            (124,  58,  28),  # deeper terracotta metatarsus
    "leg_band":            (208, 146,  92),  # iconic pale sand/tan joint band
    "leg_tarsus":          ( 56,  30,  20),  # dark umber tarsus shaft
    "leg_tarsus_pad":      ( 42,  22,  15),  # dark velvety scopula foot pad
}

# Reference Palette Swatches (King Baboon Tarantula — Pelinobius muticus)
C_SAND_HI  = (228, 170, 114)  # bright pale sand/tan highlight & joint flecks
C_TAN_BAND = (202, 134,  80)  # iconic pale-tan knee/ankle band
C_CINNAMON = (176,  98,  52)  # sunlit golden-cinnamon carapace & leg ridges
C_RUST_HI  = (168,  76,  34)  # bright burnt rust-orange dapple
C_RUST     = (146,  62,  28)  # rich King Baboon rust-orange coat
C_TERRACOT = (112,  44,  22)  # deep warm terracotta mid-dark mottling
C_UMBER    = ( 74,  34,  21)  # dark umber chevron striping, striae & jaws
C_ESPRESSO = ( 44,  21,  15)  # deep crevice shadow, tarsal boots & sternum
C_OBSIDIAN = ( 19,  12,  11)  # glossy black eyes & curved scythe fangs


def _clamp_rgb(col):
    return (
        max(0, min(255, int(round(col[0])))),
        max(0, min(255, int(round(col[1])))),
        max(0, min(255, int(round(col[2])))),
    )


def _pix_noise(x, y, z, scale=2.5, seed=0):
    """Crisp blocky pixel-art hash on a discrete texel grid."""
    ix = math.floor(x * scale) + seed * 31
    iy = math.floor(y * scale) + seed * 17
    iz = math.floor(z * scale) + seed * 13
    return hash3(ix, iy, iz)


def _paint_hair_comb(box, face, x, y, z):
    allowed = box.get("_hair_faces", ("north", "south"))
    if face not in allowed:
        return (0, 0, 0, 0)
    o, sz = box["origin"], box["size"]
    ct = box.get("_texels", 6.0)
    axis = box.get("_hair_axis", "y")
    hdir = box.get("_hair_dir", 1)
    s_dir = box.get("_hair_s", 1)
    if axis == "y":
        len_px = sz[0] if face in ("north", "south") else sz[2]
        out_px = sz[1]
        u_raw = ((x - o[0]) if face in ("north", "south") else (z - o[2])) / max(len_px, 1e-4)
        v_raw = (y - o[1]) / max(out_px, 1e-4)
    else:  # axis == "z" (chelicera whiskers)
        len_px = sz[1]
        out_px = sz[2]
        u_raw = (y - o[1]) / max(len_px, 1e-4)
        v_raw = (z - o[2]) / max(out_px, 1e-4)
    v_out = v_raw if hdir > 0 else (1.0 - v_raw)
    w_tex = max(2, round(len_px * ct))
    h_tex = max(2, round(out_px * ct))
    ix = max(0, min(w_tex - 1, int(u_raw * w_tex)))
    iy = max(0, min(h_tex - 1, int(v_out * h_tex)))
    seed = box.get("_hair_seed", 1)
    lean_sign = s_dir if face in ("north", "south") else 1
    step = (1 if lean_sign > 0 else -1) if iy >= max(2, h_tex // 2) else 0
    root_ix = ix - step
    if root_ix < 0 or root_ix >= w_tex:
        return (0, 0, 0, 0)
    grp, sub = root_ix // 3, root_ix % 3
    h1 = hash3(grp * 11 + seed, seed * 7, 19)
    h2 = hash3(grp * 17 + seed, seed * 5, 37)
    if h1 < 0.10 or sub != (0 if h2 < 0.50 else 1):
        return (0, 0, 0, 0)
    max_iy = max(1, int(round((0.50 + 0.50 * ((h1 - 0.10) / 0.90)) * (h_tex - 1))))
    if iy > max_iy:
        return (0, 0, 0, 0)
    t = iy / max(max_iy, 1)
    col = mix(C_RUST, C_SAND_HI, t ** 0.85)
    k = 0.92 + 0.15 * h2
    return (max(0, min(255, int(col[0] * k))), max(0, min(255, int(col[1] * k))), max(0, min(255, int(col[2] * k))), 255)


def _paint_eye(box, face, x, y, z, part):
    base = (16, 11, 11) if part == "eye_main" else (21, 14, 14)
    if face == "north":
        o, sz = box["origin"], box["size"]
        u = (x - o[0]) / max(sz[0], 1e-4)
        v = (o[1] + sz[1] - y) / max(sz[1], 1e-4)
        # Crisp upper-left glossy white specular catchlight
        if 0.14 <= u <= 0.46 and 0.12 <= v <= 0.44:
            return (248, 251, 255)
        # Subtle secondary cool slate bounce glint on lower-right
        if 0.56 <= u <= 0.78 and 0.62 <= v <= 0.82:
            return (96, 108, 126)
        # Glossy obsidian rim gradient
        if (u - 0.5) ** 2 + (v - 0.5) ** 2 > 0.20:
            return (36, 26, 26)
        return base
    if face == "up":
        return (44, 34, 34)
    return (28, 20, 20)


def paint_spider_plain(box, face, x, y, z):
    part = box.get("_part", "carapace")
    if part.startswith("hair_"):
        return _paint_hair_comb(box, face, x, y, z)
    if part in ("eye_main", "eye_side"):
        return _paint_eye(box, face, x, y, z, part)
    base = PLAIN_COLORS.get(part, (150, 80, 45))
    n = (hash3(int(x * 3.0), int(y * 3.0), int(z * 3.0)) - 0.5) * 0.07
    face_k = {"up": 1.07, "down": 0.78, "north": 1.02, "south": 0.94, "east": 0.97, "west": 0.97}.get(face, 1.0)
    k = max(0.65, min(1.18, face_k + n))
    return tuple(max(0, min(255, round(c * k))) for c in base)


def paint_spider_rich(box, face, x, y, z):
    """Stage 4 rich hand-crafted Minecraft pixel-art paint matching Pelinobius muticus reference sheet."""
    part = box.get("_part", "carapace")
    if part.startswith("hair_"):
        return _paint_hair_comb(box, face, x, y, z)
    if part in ("eye_main", "eye_side"):
        return _paint_eye(box, face, x, y, z, part)

    o, sz = box["origin"], box["size"]
    cx = o[0] + sz[0] * 0.5
    # Proximal-to-distal 0..1 coordinate along X for symmetric left (+X) & right (-X) limbs
    u_along = ((x - o[0]) / max(sz[0], 1e-4)) if cx >= 0 else ((o[0] + sz[0] - x) / max(sz[0], 1e-4))
    v_y = (y - o[1]) / max(sz[1], 1e-4)
    w_z = (z - o[2]) / max(sz[2], 1e-4)

    # Calmer, cohesive hand-painted Minecraft pixel grain (rich clustered patches, zero noisy TV static!)
    nf = _pix_noise(x, y, z, scale=TEXELS, seed=1)
    nc = _pix_noise(x, y, z, scale=TEXELS * 0.48, seed=2)
    mottle = 0.42 * nf + 0.58 * nc

    # Directional shading bias (gentle — WebGL/Minecraft also shade normals)
    f_bias = {"up": 1.06, "down": 0.82, "north": 1.01, "south": 0.95, "east": 0.97, "west": 0.97}.get(face, 1.0)

    # ------------------------------------------------------------------
    # 1. ABDOMEN: Bold Dark-Umber Herringbone Chevrons + Cohesive Terracotta Mosaic
    # ------------------------------------------------------------------
    if part in ("abdomen", "abdomen_top", "abdomen_base"):
        gx = math.floor(x * TEXELS) / TEXELS
        gy = math.floor(y * TEXELS) / TEXELS
        gz = math.floor(z * TEXELS) / TEXELS
        ax = abs(gx)

        # Normalized vertical dome height (abdomen spans roughly y=2.7..11.0)
        h_norm = max(0.0, min(1.0, (gy - 2.9) / 7.8))

        # Bold dark-umber dorsal centerline stripe widening organically at each chevron node
        center_w = 0.88 + 0.40 * math.sin((gz - 2.2) * 2.55)
        is_spine = (ax < center_w) and (h_norm > 0.30) and (2.6 <= gz <= 13.0)

        # 5-6 sweeping dark-umber herringbone chevron stripes curving backward across dome & flanks
        chev_phase = (gz - 2.10 - 0.38 * ax) * 2.55
        chev_wave = math.sin(chev_phase)
        band_thresh = 0.32 + (nc - 0.5) * 0.24
        is_chevron = (chev_wave > band_thresh) and (h_norm > 0.18) and (2.5 <= gz <= 13.4)

        # Cohesive rich terracotta / burnt-rust mosaic base (matches Abdomen Texture Close-Up!)
        if mottle < 0.28:
            col = C_TERRACOT
        elif mottle < 0.68:
            col = C_RUST
        elif mottle < 0.90:
            col = C_RUST_HI
        else:
            col = C_CINNAMON

        # Apply bold dark-umber herringbone chevrons & dorsal spine stripe
        if is_spine or is_chevron:
            dark_t = 0.82 if (is_spine and is_chevron) else 0.70
            col = mix(col, C_ESPRESSO if nc < 0.42 else C_UMBER, dark_t)
            if nf > 0.92:
                col = mix(col, C_TERRACOT, 0.35)
        else:
            # Subtle sunlit warm-cinnamon flecks along the upper crown between stripes
            if h_norm > 0.68 and mottle > 0.72:
                col = mix(col, C_CINNAMON, 0.48)

        # Smooth ventral shading toward warm dark chocolate-umber belly
        if h_norm < 0.34:
            belly_t = (0.34 - h_norm) / 0.34
            col = mix(col, C_UMBER if nc > 0.35 else C_ESPRESSO, belly_t * 0.78)
        if part == "abdomen_base":
            col = mix(col, C_UMBER, 0.26)

        return _clamp_rgb(shade(col, f_bias * (0.95 + 0.10 * nf)))

    # Ventral abdomen segmented sternite plates (warm readable dark-brown plates matching Bottom View!)
    if part in ("abdomen_sternum", "abdomen_sternum_rim"):
        gz = math.floor(z * TEXELS) / TEXELS
        ax = abs(math.floor(x * TEXELS) / TEXELS)
        seg_crease = abs(((gz - 2.6) * 0.68) % 1.0 - 0.5) > 0.40
        center_seam = ax < 0.35
        if seg_crease:
            col = C_ESPRESSO
        elif part == "abdomen_sternum_rim" or not center_seam:
            col = mix(C_UMBER, C_TERRACOT, 0.24 if mottle > 0.45 else 0.08)
        else:
            col = C_UMBER
        return _clamp_rgb(shade(col, 0.94 + 0.12 * nf))

    # ------------------------------------------------------------------
    # 2. CARAPACE: Warm Golden-Rust Shield + Crisp Radiating Starburst Striae & Subtle Fovea
    # ------------------------------------------------------------------
    if part in ("carapace", "carapace_top", "carapace_crown", "carapace_side"):
        gx = math.floor(x * TEXELS) / TEXELS
        gz = math.floor(z * TEXELS) / TEXELS
        ax = abs(gx)

        # Cohesive warm golden-cinnamon & burnt-rust armored carapace (smooth, not speckled!)
        if part == "carapace_crown":
            col = C_CINNAMON if mottle > 0.38 else C_RUST_HI
            if mottle > 0.84:
                col = mix(col, C_TAN_BAND, 0.45)
        elif part == "carapace_top":
            col = C_CINNAMON if mottle > 0.58 else (C_RUST_HI if mottle > 0.22 else C_RUST)
        elif part == "carapace_side":
            col = C_TERRACOT if mottle > 0.42 else C_UMBER
        else:
            col = C_RUST_HI if mottle > 0.56 else (C_RUST if mottle > 0.24 else C_TERRACOT)

        # Crisp painted thoracic fovea dimple + bold radiating starburst striae on top of carapace!
        if part in ("carapace", "carapace_top", "carapace_crown") and face == "up":
            fx_c, fz_c = 0.0, -2.05
            dx_f = gx - fx_c
            dz_f = gz - fz_c
            # Tight organic dark-umber fovea dimple (natural tarantula pit, NO hollow hole!)
            fovea_d = math.hypot(dx_f / 0.62, dz_f / 0.42)
            if fovea_d < 1.0:
                col = mix(col, C_ESPRESSO if fovea_d < 0.60 else C_UMBER, 0.84 * (1.0 - fovea_d * 0.32))

            # 8 bold radiating dark-umber starburst grooves fanning cleanly toward the 4 leg pairs + brow V!
            r_f = math.hypot(dx_f, dz_f)
            if 0.58 < r_f < 3.60:
                ang = math.degrees(math.atan2(dz_f, max(0.01, abs(dx_f))))
                ray_angles = (-66.0, -40.0, -12.0, 20.0, 52.0)
                min_diff = min(abs(ang - ra) for ra in ray_angles)
                ray_width = max(5.2, 10.5 - r_f * 1.2)
                if min_diff < ray_width:
                    ray_t = (1.0 - min_diff / ray_width) * (0.76 if r_f < 2.8 else 0.52)
                    col = mix(col, C_UMBER if r_f > 1.4 else C_ESPRESSO, ray_t)

            # Subtle dark-terracotta sculpted rim shadow on outer shield perimeter + warm forehead crown
            edge_r = math.hypot(gx / 3.50, (gz + 2.25) / 3.95)
            if edge_r > 0.86:
                col = mix(col, C_TERRACOT, 0.42)
            if gz < -5.30 and ax < 2.0:
                col = mix(col, C_CINNAMON, 0.35)

        # Shadowed underside of the overhanging carapace lip (enhances coxa depth!)
        if face == "down" and part == "carapace":
            col = mix(col, C_ESPRESSO, 0.65)

        return _clamp_rgb(shade(col, f_bias * (0.95 + 0.10 * nf)))

    # Ventral sternum & recessed coxal channel (readable warm dark-umber with radiating coxal grooves)
    if part in ("sternum", "sternum_rim"):
        gz = math.floor(z * TEXELS) / TEXELS
        ax = abs(math.floor(x * TEXELS) / TEXELS)
        rib = abs(((gz + 5.2) * 0.58) % 1.0 - 0.5) > 0.40
        if rib:
            col = C_ESPRESSO
        else:
            col = mix(C_UMBER, C_TERRACOT, 0.20 if mottle > 0.50 else 0.04)
        if ax < 0.42 and face == "down":
            col = mix(col, C_ESPRESSO, 0.32)
        return _clamp_rgb(shade(col, 0.94 + 0.12 * nf))

    # ------------------------------------------------------------------
    # 3. EYE BROW, CHELICERAE & OBSIDIAN FANGS
    # ------------------------------------------------------------------
    if part == "eye_ridge":
        col = C_ESPRESSO if mottle < 0.55 else C_UMBER
        if face == "up" and mottle > 0.74:
            col = mix(col, C_TERRACOT, 0.30)
        return _clamp_rgb(shade(col, f_bias * (0.94 + 0.12 * nf)))

    if part in ("chelicera", "chelicera_hi", "chelicera_tip"):
        # Vertical dark chitinous fluting/ribs matching the Chelicerae Close-Up!
        gx = math.floor(x * TEXELS * 1.2)
        flute = (gx % 2 == 0)
        if part == "chelicera_hi":
            col = mix(C_UMBER, C_TERRACOT, 0.55 if flute else 0.20)
        elif part == "chelicera_tip":
            col = C_ESPRESSO if mottle < 0.62 else C_UMBER
        else:
            col = C_UMBER if (flute or mottle > 0.48) else C_ESPRESSO
            if face in ("north", "up") and mottle > 0.80:
                col = mix(col, C_TERRACOT, 0.30)
        if abs(x) < 0.38:
            col = mix(col, C_ESPRESSO, 0.48)
        return _clamp_rgb(shade(col, f_bias * (0.94 + 0.12 * nf)))

    if part == "oral_fringe":
        col = (146, 46, 26) if mottle > 0.45 else (106, 28, 18)
        if face == "down" and mottle > 0.65:
            col = (176, 62, 32)
        return _clamp_rgb(shade(col, f_bias * (0.92 + 0.16 * nf)))

    if part in ("fang_membrane", "furrow_trough", "furrow_tooth", "oral_scopula",
                "fang_condyle", "fang_blade", "fang_needle"):
        u_x = (x - o[0]) / max(sz[0], 1e-4)
        n8 = hash3(math.floor(x * 8), math.floor(y * 8), math.floor(z * 8))
        if part == "fang_membrane":
            col = mix((96, 28, 22), (146, 52, 34), 0.35 + 0.55 * n8)
            if face in ("north", "down"):
                col = mix(col, (172, 72, 46), 0.32)
            return _clamp_rgb(col)
        if part == "furrow_trough":
            return (34, 16, 13) if n8 < 0.6 else (48, 22, 17)
        if part == "furrow_tooth":
            col = (108, 46, 26) if v_y < 0.5 else (66, 26, 16)
            if face in ("north", "down") and n8 > 0.55:
                col = (158, 86, 52)
            return col
        if part == "oral_scopula":
            col = (176, 56, 24) if n8 > 0.45 else (134, 36, 18)
            if n8 > 0.82:
                col = (212, 88, 38)
            return col
        # Main 10-segment macro scythe chitin (oxblood base -> mirror-obsidian blade + wet specular spine!)
        u_f = box.get("_fang_u", 0.5)
        if part == "fang_condyle" or u_f < 0.22:
            base = mix((64, 20, 17), (22, 11, 12), min(1.0, u_f / 0.22))
        else:
            base = mix((20, 11, 12), (10, 8, 10), min(1.0, (u_f - 0.22) / 0.78))
        if face == "down" and (0.36 <= u_x <= 0.64):
            core = 0.44 <= u_x <= 0.56
            if part == "fang_needle":
                spec = (128, 126, 138) if core else (34, 30, 36)
                t_s = 0.62 if core else 0.30
            else:
                spec = (176, 174, 188) if core else (62, 56, 66)
                t_s = 0.84 if u_f > 0.14 else 0.42
            base = mix(base, spec, t_s)
        elif face in ("east", "west") and v_y < 0.24 and part != "fang_needle":
            base = mix(base, (58, 52, 62), 0.45)
        return _clamp_rgb(shade(base, 0.96 + 0.08 * n8))

    # ------------------------------------------------------------------
    # 4. SPINNERETS
    # ------------------------------------------------------------------
    if part in ("spinneret", "spinneret_tip"):
        col = C_UMBER if part == "spinneret_tip" else (C_RUST if mottle > 0.45 else C_TERRACOT)
        return _clamp_rgb(shade(col, f_bias * (0.94 + 0.10 * nf)))

    # ------------------------------------------------------------------
    # 5. WALKING LEGS & PEDIPALPS (Cohesive Burnt-Rust + Crisp Pale Joint Bands + AO Coxae!)
    # ------------------------------------------------------------------
    if part == "leg_coxa":
        # Ambient occlusion: deeper shadowed dark-umber tucked under carapace, warming outward to terracotta!
        ao_t = max(0.0, min(1.0, u_along))
        base = mix(C_ESPRESSO, C_TERRACOT, ao_t * 0.88)
        col = mix(base, C_UMBER, 0.30 if mottle < 0.45 else 0.08)
        if face == "up" and ao_t > 0.55 and mottle > 0.60:
            col = mix(col, C_RUST, 0.32)
        return _clamp_rgb(shade(col, f_bias * (0.94 + 0.10 * nf)))

    if part == "leg_band":
        # Iconic King Baboon pale golden-sand knee & ankle ring bands!
        if u_along > 0.82:
            col = C_UMBER if nf < 0.78 else C_TERRACOT
        elif u_along < 0.14:
            col = mix(C_CINNAMON, C_TAN_BAND, 0.60)
        else:
            col = C_SAND_HI if (mottle > 0.66 or (face == "up" and mottle > 0.42)) else C_TAN_BAND
            if mottle < 0.18:
                col = mix(col, C_CINNAMON, 0.35)
        return _clamp_rgb(shade(col, f_bias * (0.95 + 0.10 * nf)))

    if part in ("leg_femur", "leg_femur_top", "leg_tibia", "leg_drumstick", "palp_upper", "palp_lower"):
        # Calmer cohesive burnt-rust & terracotta coat so pale knee/ankle bands & dark creases POP!
        if part == "leg_femur_top":
            col = C_CINNAMON if mottle > 0.36 else C_RUST_HI
            if mottle > 0.82:
                col = mix(col, C_TAN_BAND, 0.42)
        elif part == "leg_drumstick":
            col = C_RUST_HI if mottle > 0.72 else (C_RUST if mottle > 0.34 else C_TERRACOT)
            if face in ("north", "south") and (0.26 < v_y < 0.74) and nc < 0.46:
                col = mix(col, C_UMBER, 0.48)
        elif part in ("leg_femur", "palp_upper"):
            col = C_RUST_HI if mottle > 0.46 else (C_RUST if mottle > 0.20 else C_TERRACOT)
            if mottle > 0.84:
                col = mix(col, C_CINNAMON, 0.55)
        else:
            col = C_RUST_HI if mottle > 0.62 else (C_RUST if mottle > 0.28 else C_TERRACOT)

        # Cohesive sunlit longitudinal dorsal highlight stripe along top of leg segments
        if face == "up" and 0.30 <= w_z <= 0.70:
            col = mix(col, C_CINNAMON, 0.45)

        # Subtle dark-umber organic flank mottling
        if face in ("north", "south") and nc < 0.20:
            col = mix(col, C_UMBER, 0.42)

        # Crisp dark-umber proximal & distal joint crease rings
        if u_along < 0.13:
            col = mix(col, C_UMBER, 0.52)
        elif u_along > 0.88:
            col = mix(col, C_UMBER, 0.36)

        if face == "down":
            col = mix(col, C_ESPRESSO, 0.38)

        return _clamp_rgb(shade(col, f_bias * (0.95 + 0.10 * nf)))

    if part == "leg_meta":
        col = C_RUST if mottle > 0.58 else (C_TERRACOT if mottle > 0.22 else C_UMBER)
        if u_along > 0.65:
            col = mix(col, C_UMBER, (u_along - 0.65) / 0.35 * 0.68)
        if face == "up" and u_along < 0.52 and mottle > 0.65:
            col = mix(col, C_CINNAMON, 0.32)
        if face == "down":
            col = mix(col, C_ESPRESSO, 0.40)
        return _clamp_rgb(shade(col, f_bias * (0.95 + 0.10 * nf)))

    if part in ("leg_tarsus", "leg_tarsus_pad"):
        col = C_ESPRESSO if part == "leg_tarsus_pad" else (C_UMBER if (u_along < 0.36 and mottle > 0.50) else C_ESPRESSO)
        if part == "leg_tarsus_pad" and (u_along > 0.62 or face == "down"):
            col = mix(col, C_OBSIDIAN, 0.55)
        return _clamp_rgb(shade(col, f_bias * (0.94 + 0.10 * nf)))

    # Fallback
    base = PLAIN_COLORS.get(part, C_RUST)
    return _clamp_rgb(shade(base, f_bias * (0.95 + 0.10 * nf)))


def paint_spider(box, face, x, y, z):
    if WORKSHOP_LOOK == "plain":
        return paint_spider_plain(box, face, x, y, z)
    return paint_spider_rich(box, face, x, y, z)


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
    print(f"King Baboon Tarantula — Stage 5 v11 ({WORKSHOP_LOOK}, setae={'on' if SHOW_SETAE else 'off'}):")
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
