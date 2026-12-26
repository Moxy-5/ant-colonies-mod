"""African Savanna Elephant (Loxodonta africana) — Model & Workshop Builder (tools/african_elephant_models.py).

Savanna titan (antcolonies:african_elephant, savanna, 'upright_four_legs' family).
Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 real block, px = 0.0625 b/px):
  - Adult Bull (`bull` / african_elephant.geo.json):
      * Shoulder height:   ~4.80 blocks (~76.8 px, towering ~2.67x Steve's 1.80b!)
      * Ear-crest apex:    ~5.35 blocks (~85.6 px)
      * Belly clearance:   ~1.92 blocks (~30.8 px — Steve nearly walks under the belly!)
      * Barrel width:      ~2.55 blocks (~40.8 px across sculpted ribcage/shoulders)
      * Total length:      ~6.98 blocks (~112 px, tusk tip to tail tuft)
  - Adult Cow / Matriarch (`cow` / african_elephant_cow.geo.json):
      * ~89% sleeker matriarch build (~4.27b shoulder), slightly angular feminine forehead ridge,
        slenderer straighter-curved tusks, softer rounded hips.
  - Baby Calf (`calf` / african_elephant_calf.geo.json):
      * ~2.02b shoulder height (eye-level with Steve!), rounder high-domed baby cranium,
        proportionally huge floppy Africa-shaped ears, shorter stubby trunk, no tusks, chubby stocky build.
  - Rare Old Tusker (`tusker` / african_elephant_tusker.geo.json):
      * Colossal elder bull (~4.99b shoulder), sweeping Super-Tusker ivory arcs hovering above grass,
        weathered notched ear margins, prominent ancient shoulder & hip bone contours.

All four variants share the EXACT same 40-bone rig so every animation clip plays seamlessly across
Bull, Cow, Calf, and Old Tusker.

Stage 1 (v1): Approved hybrid sculpted voxel head & face (2026-12-05).
Stage 2 (v2): Full sculpted body, concave saddle back, shoulder scapula plates, curved croup & haunches,
              articulated neck-head clearance (zero clipping on Trumpet / Feed), muscular pillar legs with
              knee/elbow skin folds, octagonal cushion feet (4 front / 3 hind pale toenails), and fanned tail tuft.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, paint_faces, png, geo, animations, write_assets,
    block_moves, write_block_moves,
    face_clashes, euler, mat_mul, mat_vec, vadd, vsub, vlen, unit, cross, from_axes, rot,
)

# ---------------------------------------------------------------------------
# Scale & Workshop Shape Sliders (16 model px = 1.0 real block)
# ---------------------------------------------------------------------------
MODEL_SCALE   = 1.00   # 16 model px = 1.0 block (px = 0.0625)
CROWN_DOME    = 1.00   # African single-dome crown height multiplier
BROW_WIDTH    = 1.00   # supraorbital brow & cheekbone half-width multiplier
CHEEK_DEPTH   = 1.00   # cheekbone & tusk-sheath mass multiplier
TRUNK_LEN     = 1.00   # 7-segment trunk length multiplier
EAR_SIZE      = 1.00   # Africa-continent ear scale multiplier
TUSK_SCALE    = 1.00   # ivory tusk arc length & girth multiplier
BODY_DEPTH    = 1.00   # torso barrel depth / belly drop multiplier
WORKSHOP_LOOK = "painted"  # "painted" (Stage 3 pixel-art hide) | "plain" (Stage 2 clay)
VARIANT       = "bull"     # "bull" | "cow" | "calf" | "tusker"

TEXELS = 1.0  # Exact 1:1 Minecraft pixel density (16 texels = 1 block; fits cleanly in 512x512!)

WORKSHOP_SHAPE = [
    ("CROWN_DOME",  "African crown dome",      0.85, 1.20, 0.02),
    ("BROW_WIDTH",  "Brow & cheek width",      0.86, 1.16, 0.02),
    ("CHEEK_DEPTH", "Tusk sheath & cheek",     0.85, 1.18, 0.02),
    ("TRUNK_LEN",   "Trunk length",            0.85, 1.15, 0.02),
    ("EAR_SIZE",    "Africa ear size",         0.85, 1.18, 0.02),
    ("TUSK_SCALE",  "Tusk size",               0.75, 1.35, 0.05),
    ("BODY_DEPTH",  "Barrel depth",            0.88, 1.12, 0.02),
]

WORKSHOP_PARTS = {
    "cranium":    ["neck", "head", "lid_l", "lid_r", "pupil_l", "pupil_r"],
    "jaw":        ["jaw", "tongue"],
    "trunk":      ["trunk_1", "trunk_2", "trunk_3", "trunk_4", "trunk_5", "trunk_6", "trunk_7"],
    "tusks":      ["tusk_l", "tusk_r"],
    "ears":       ["ear_l", "ear_l_outer", "ear_l_edge", "ear_l_low", "ear_r", "ear_r_outer", "ear_r_edge", "ear_r_low"],
    "torso":      ["body", "chest", "hips", "tail_1", "tail_2", "tail_3"],
    "front_legs": ["leg_fl_1", "leg_fl_2", "leg_fl_foot", "leg_fr_1", "leg_fr_2", "leg_fr_foot"],
    "hind_legs":  ["leg_bl_1", "leg_bl_2", "leg_bl_foot", "leg_br_1", "leg_br_2", "leg_br_foot"],
}

VARIANTS = {
    "bull": {
        "title": "Adult Bull",
        "scale": 1.00,
        "head_s": 1.00,
        "crown_h": 1.00,
        "brow_w": 1.00,
        "forehead_angle": 0.0,
        "ear_s": 1.00,
        "ear_notch": False,
        "trunk_s": 1.00,
        "has_tusks": True,
        "tusk_len": 1.00,
        "tusk_girth": 1.00,
        "tusk_droop": 0.0,
        "body_w": 1.00,
        "body_l": 1.00,
        "leg_h": 1.00,
        "saddle_dip": 3.8,
        "elder_ridge": False,
    },
    "cow": {
        "title": "Adult Cow (Matriarch)",
        "scale": 0.89,
        "head_s": 0.96,
        "crown_h": 0.94,
        "brow_w": 0.93,
        "forehead_angle": 5.5,
        "ear_s": 1.02,
        "ear_notch": False,
        "trunk_s": 0.98,
        "has_tusks": True,
        "tusk_len": 0.72,
        "tusk_girth": 0.64,
        "tusk_droop": -2.0,
        "body_w": 0.93,
        "body_l": 0.98,
        "leg_h": 1.01,
        "saddle_dip": 3.4,
        "elder_ridge": False,
    },
    "calf": {
        "title": "Baby Calf",
        "scale": 0.42,
        "head_s": 1.24,
        "crown_h": 1.14,
        "brow_w": 0.96,
        "forehead_angle": -4.0,
        "ear_s": 1.18,
        "ear_notch": False,
        "trunk_s": 0.78,
        "has_tusks": False,
        "tusk_len": 0.0,
        "tusk_girth": 0.0,
        "tusk_droop": 0.0,
        "body_w": 1.06,
        "body_l": 0.88,
        "leg_h": 0.96,
        "saddle_dip": 1.8,   # rounder, gentler baby back curve
        "elder_ridge": False,
    },
    "tusker": {
        "title": "Rare Old Tusker",
        "scale": 1.04,
        "head_s": 1.03,
        "crown_h": 1.04,
        "brow_w": 1.06,
        "forehead_angle": -1.5,
        "ear_s": 1.05,
        "ear_notch": True,
        "trunk_s": 1.02,
        "has_tusks": True,
        "tusk_len": 1.68,
        "tusk_girth": 1.24,
        "tusk_droop": -2.5,
        "body_w": 1.03,
        "body_l": 1.01,
        "leg_h": 1.00,
        "saddle_dip": 4.3,   # proud elder withers & bony hip crest
        "elder_ridge": True,
    },
}


# ---------------------------------------------------------------------------
# Geometry Helpers (zero-clash precision)
# ---------------------------------------------------------------------------
def _c(x0, x1, y0, y1, z0, z1, part, rot_deg=None, piv=None, **extra):
    lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
    hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
    if hi[0] - lo[0] < 0.03 or hi[1] - lo[1] < 0.03 or hi[2] - lo[2] < 0.03:
        return None
    if rot_deg is not None and any(abs(r) > 1e-4 for r in rot_deg):
        return rot_cube(lo, hi, part, rotation=rot_deg, pivot=piv, **extra)
    c = cube(lo, hi, part)
    if extra:
        c.update(extra)
    return c


def _add(lst, c):
    if c is not None:
        lst.append(c)


def _seg_box(pa, pb, hw, hd, part, up_hint=(0.0, 1.0, 0.0), pad_start=0.0, pad_end=0.0, side_hint=None):
    """Creates a clean rotated box bridging 3D point pa -> pb with half-width hw and half-depth hd.

    When `side_hint` is given (e.g. `(1, 0, 0)` for tusks curving in Y-Z), the lateral axis stays
    locked to `side_hint` so the cross-section NEVER twists/rolls into a diamond along the curve!
    """
    d = vsub(pb, pa)
    L = vlen(d)
    if L < 1e-4:
        return None
    z_ax = unit(d)
    if side_hint is not None:
        sh = side_hint
        if abs(z_ax[0] * sh[0] + z_ax[1] * sh[1] + z_ax[2] * sh[2]) > 0.95:
            sh = (0.0, 1.0, 0.0)
        y_ax = unit(cross(z_ax, sh))
        x_ax = unit(cross(y_ax, z_ax))
    else:
        uh = up_hint
        if abs(z_ax[0] * uh[0] + z_ax[1] * uh[1] + z_ax[2] * uh[2]) > 0.95:
            uh = (1.0, 0.0, 0.0)
        x_ax = unit(cross(uh, z_ax))
        y_ax = unit(cross(z_ax, x_ax))
    shift = (pad_end - pad_start) * 0.5
    mid = [(pa[k] + pb[k]) * 0.5 + z_ax[k] * shift for k in range(3)]
    hl = L * 0.5 + (pad_start + pad_end) * 0.5
    R = from_axes(x_ax, y_ax, z_ax)
    deg = rot(R)
    lo = [mid[0] - hw, mid[1] - hd, mid[2] - hl]
    hi = [mid[0] + hw, mid[1] + hd, mid[2] + hl]
    return rot_cube(lo, hi, part, rotation=deg, pivot=mid)


def _bone(name, parent, pivot, cubes=None, rotation=None):
    b = {
        "name": name,
        "pivot": [round(v, 3) for v in pivot],
        "cubes": [c for c in (cubes or []) if c is not None],
    }
    if parent is not None:
        b["parent"] = parent
    if rotation is not None and any(abs(r) > 1e-4 for r in rotation):
        b["rotation"] = [round(r, 3) for r in rotation]
    return b


# ---------------------------------------------------------------------------
# Build African Elephant Model (Stage 2: Approved Head + Full Sculpted Body)
# ---------------------------------------------------------------------------
def build_elephant(variant=None):
    vname = variant or VARIANT
    cfg = VARIANTS[vname]
    S = cfg["scale"] * MODEL_SCALE

    hs = cfg["head_s"] * S
    ch = cfg["crown_h"] * CROWN_DOME
    bw_head = cfg["brow_w"] * BROW_WIDTH
    cd = CHEEK_DEPTH
    ear_s = cfg["ear_s"] * EAR_SIZE * S
    trunk_ls = cfg["trunk_s"] * TRUNK_LEN * hs
    fh_ang = cfg["forehead_angle"]

    body_w = cfg["body_w"] * S
    body_l = cfg["body_l"] * S
    leg_h = cfg["leg_h"] * S
    bd = BODY_DEPTH

    # --- Key World Heights (Bull S=1.0: shoulder=76.8 px = 4.80b, belly=30.8 px = 1.92b) ---
    belly_y    = 30.8 * leg_h - (bd - 1.0) * 6.0 * S
    shoulder_y = 76.8 * S
    saddle_y   = (76.8 - cfg["saddle_dip"]) * S
    croup_y    = (75.4 if not cfg["elder_ridge"] else 75.8) * S
    rump_y     = 64.2 * S

    # --- Torso Z Landmarks (-Z forward) ---
    chest_z0 = -28.0 * body_l
    mid_z    =   3.5 * body_l
    rump_z1  =  33.2 * body_l

    chest_hw  = 19.2 * body_w
    barrel_hw = 20.4 * body_w
    hip_hw    = 18.8 * body_w

    # =========================================================================
    # 1. STAGE 2 SCULPTED TORSO: Smooth Multi-Tiered Rounded Barrel, Concave Saddle,
    #    High Shoulder Withers, Gently Sloping Curved Croup & Rounded Haunches
    #    (Reminder: rx > 0 tilts TOP forward -Z / BOTTOM back +Z -> rear croup slope!)
    # =========================================================================
    body_piv = [0.0, belly_y + 22.0 * S, mid_z]
    body_cubes = [
        # Narrow spinal crest ridge along the concave African saddle back
        _c(-barrel_hw * 0.50, barrel_hw * 0.50, saddle_y - 2.6 * S, saddle_y + 0.05 * S, -10.2 * body_l, 15.6 * body_l, "back_ridge"),
        # Upper dorsal chamfer bevel (smoothly rounds off top edges of barrel!)
        _c(-barrel_hw * 0.76, barrel_hw * 0.76, saddle_y - 6.4 * S, saddle_y - 1.6 * S, -10.8 * body_l, 16.0 * body_l, "body_upper"),
        # Upper ribcage flank
        _c(-barrel_hw * 0.93, barrel_hw * 0.93, saddle_y - 13.0 * S, saddle_y - 5.4 * S, -11.4 * body_l, 16.4 * body_l, "body_upper"),
        # Broad rounded mid-barrel ribcage (widest point of torso!)
        _c(-barrel_hw,        barrel_hw,        belly_y + 11.4 * S, saddle_y - 11.6 * S, -11.8 * body_l, 16.6 * body_l, "body_flank"),
        # Lower flank gentle inward curve
        _c(-barrel_hw * 0.90, barrel_hw * 0.90, belly_y + 5.2 * S,  belly_y + 12.6 * S, -11.2 * body_l, 15.8 * body_l, "body_lower"),
        # Rounded ventral belly sling (subtle organic convex elephant gut!)
        _c(-barrel_hw * 0.74, barrel_hw * 0.74, belly_y + 1.4 * S,  belly_y + 6.4 * S,  -10.2 * body_l, 14.8 * body_l, "belly"),
        _c(-barrel_hw * 0.52, barrel_hw * 0.52, belly_y,            belly_y + 2.4 * S,   -8.6 * body_l, 12.6 * body_l, "belly"),
    ]

    chest_piv = [0.0, belly_y + 24.0 * S, -11.0 * body_l]
    chest_cubes = [
        # Proud rounded African shoulder hump / withers crest sloping smoothly into saddle back
        _c(-chest_hw * 0.48, chest_hw * 0.48, shoulder_y - 3.6 * S, shoulder_y, -22.0 * body_l, -8.2 * body_l,
           "back_ridge", rot_deg=[-5.0, 0.0, 0.0], piv=[0.0, shoulder_y - 1.6 * S, -15.5 * body_l]),
        # Upper withers dome chamfer
        _c(-chest_hw * 0.75, chest_hw * 0.75, shoulder_y - 7.8 * S, shoulder_y - 2.1 * S, -24.2 * body_l, -8.8 * body_l, "body_upper"),
        # Upper shoulder ribcage
        _c(-chest_hw * 0.93, chest_hw * 0.93, shoulder_y - 14.5 * S, shoulder_y - 6.6 * S, -25.6 * body_l, -9.2 * body_l, "body_upper"),
        # Broad muscular chest barrel (subtle wider scapula contour built seamlessly into flank!)
        _c(-chest_hw * 1.02, chest_hw * 1.02, belly_y + 11.6 * S, shoulder_y - 13.0 * S, -26.2 * body_l, -9.4 * body_l, "body_flank"),
        # Lower chest ribcage & deep sternum
        _c(-chest_hw * 0.88, chest_hw * 0.88, belly_y + 4.8 * S,  belly_y + 13.0 * S,    -25.8 * body_l, -9.5 * body_l, "body_lower"),
        _c(-chest_hw * 0.68, chest_hw * 0.68, belly_y + 1.8 * S,  belly_y + 5.8 * S,     -24.2 * body_l, -9.0 * body_l, "belly"),
        # Sculpted rounded front chest brisket prow (rx < 0 -> top back toward neck, bottom fwd into chest!)
        _c(-chest_hw * 0.76, chest_hw * 0.76, belly_y + 6.8 * S,  shoulder_y - 12.2 * S, chest_z0 - 1.2 * body_l, -22.8 * body_l,
           "body_lower", rot_deg=[-11.0, 0.0, 0.0], piv=[0.0, belly_y + 19.5 * S, -25.4 * body_l]),
        # Central narrow brisket keel between forelegs
        _c(-chest_hw * 0.48, chest_hw * 0.48, belly_y + 2.8 * S,  belly_y + 12.5 * S,    chest_z0 - 0.4 * body_l, -20.5 * body_l,
           "belly", rot_deg=[-14.0, 0.0, 0.0], piv=[0.0, belly_y + 7.5 * S, -23.8 * body_l]),
    ]

    hips_piv = [0.0, belly_y + 21.0 * S, 15.0 * body_l]
    hips_cubes = [
        # Pelvic spine crest (offset bottom vs body spine to guarantee 0 clashes across all 4 forms!)
        _c(-hip_hw * 0.50, hip_hw * 0.50, croup_y - 3.25 * S, croup_y + 0.05 * S, 13.8 * body_l, 24.4 * body_l, "back_ridge"),
        # Upper croup chamfer
        _c(-hip_hw * 0.75, hip_hw * 0.75, croup_y - 7.35 * S, croup_y - 1.8 * S,  14.0 * body_l, 26.2 * body_l, "body_upper"),
        # Upper hip flank
        _c(-hip_hw * 0.92, hip_hw * 0.92, croup_y - 13.8 * S, croup_y - 6.0 * S,  14.2 * body_l, 27.6 * body_l, "body_upper"),
        # Broad muscular pelvic flank
        _c(-hip_hw,        hip_hw,        belly_y + 11.65 * S, croup_y - 12.2 * S, 14.4 * body_l, 28.8 * body_l, "body_flank"),
        # Lower flank / groin tuck
        _c(-hip_hw * 0.87, hip_hw * 0.87, belly_y + 4.4 * S,   belly_y + 12.8 * S, 14.3 * body_l, 28.2 * body_l, "body_lower"),
        _c(-hip_hw * 0.66, hip_hw * 0.66, belly_y + 2.4 * S,   belly_y + 5.6 * S,  14.0 * body_l, 25.0 * body_l,
           "belly", rot_deg=[10.0, 0.0, 0.0], piv=[0.0, belly_y + 4.0 * S, 19.5 * body_l]),

        # 3-Step Smoothly Curved Rear African Croup & Rounded Buttocks (rx > 0: top FORWARD, bottom BACK!)
        # 1) Upper croup arch sweeping gracefully down from pelvic crest
        _c(-hip_hw * 0.68, hip_hw * 0.68, croup_y - 10.8 * S, croup_y - 1.4 * S,  23.4 * body_l, 30.2 * body_l,
           "body_upper", rot_deg=[26.0, 0.0, 0.0], piv=[0.0, croup_y - 6.0 * S, 26.8 * body_l]),
        # 2) Mid-rump rounded cushion curving seamlessly down to tail dock (clean in Side & Back!)
        _c(-hip_hw * 0.82, hip_hw * 0.82, belly_y + 13.2 * S, rump_y + 3.0 * S,   25.6 * body_l, rump_z1 + 0.4 * body_l,
           "body_flank", rot_deg=[15.0, 0.0, 0.0], piv=[0.0, belly_y + 24.0 * S, 29.0 * body_l]),
        # 3) Lower rounded buttock/haunch cushion curving cleanly into hind thighs (zero back-view crease!)
        _c(-hip_hw * 0.78, hip_hw * 0.78, belly_y + 3.6 * S,  belly_y + 16.8 * S, 24.8 * body_l, rump_z1 - 0.2 * body_l,
           "body_lower", rot_deg=[-8.0, 0.0, 0.0], piv=[0.0, belly_y + 10.2 * S, 28.4 * body_l]),
        # Subtle narrow rounded central rump cap framing tail root
        _c(-hip_hw * 0.56, hip_hw * 0.56, belly_y + 8.5 * S,  rump_y - 0.8 * S,   27.5 * body_l, rump_z1 + 1.1 * body_l,
           "body_lower", rot_deg=[10.0, 0.0, 0.0], piv=[0.0, belly_y + 19.0 * S, 29.6 * body_l]),
    ]

    # =========================================================================
    # 2. SLENDER MUSCULAR TAIL & LAYERED SPLAYED FLY-SWATTER TUFT (`tail_1..3`)
    # =========================================================================
    tail_p0 = [0.0, rump_y - 5.2 * S, rump_z1 + 1.2 * body_l]
    tail_p1 = [0.0, tail_p0[1] - 13.8 * S, tail_p0[2] + 2.4 * S]
    tail_p2 = [0.0, tail_p1[1] - 13.2 * S, tail_p1[2] + 1.4 * S]
    tail_p3 = [0.0, tail_p2[1] - 9.2 * S,  tail_p2[2] + 0.6 * S]
    tail_1_cubes = [
        # Muscular tail dock emerging cleanly from rear rump cleft
        _seg_box(tail_p0, tail_p1, 2.25 * S, 2.25 * S, "tail", pad_start=1.8 * S, pad_end=0.9 * S),
        _c(-2.6 * S, 2.6 * S, tail_p0[1] - 2.4 * S, tail_p0[1] + 2.4 * S, tail_p0[2] - 2.0 * S, tail_p0[2] + 1.6 * S, "tail"),
    ]
    tail_2_cubes = [
        _seg_box(tail_p1, tail_p2, 1.55 * S, 1.65 * S, "tail", pad_start=0.9 * S, pad_end=0.9 * S),
    ]
    tail_3_cubes = [
        # Core flat-sided tail tip + 4 splayed coarse savanna fly-swatter hair strands!
        _seg_box(tail_p2, tail_p3, 1.15 * S, 1.95 * S, "tail_tuft", pad_start=0.7 * S, pad_end=0.4 * S),
        _seg_box([0.0, tail_p2[1] - 1.8 * S, tail_p2[2] + 0.4 * S],
                 [0.0, tail_p3[1] - 1.6 * S, tail_p3[2] + 2.6 * S],
                 0.68 * S, 1.35 * S, "tail_tuft", pad_start=0.3 * S, pad_end=0.3 * S),
        _seg_box([0.0, tail_p2[1] - 2.2 * S, tail_p2[2] - 0.1 * S],
                 [0.0, tail_p3[1] - 1.2 * S, tail_p3[2] - 1.8 * S],
                 0.68 * S, 1.25 * S, "tail_tuft", pad_start=0.3 * S, pad_end=0.3 * S),
        _seg_box([0.0, tail_p2[1] - 3.0 * S, tail_p2[2] + 0.2 * S],
                 [0.0, tail_p3[1] - 2.8 * S, tail_p3[2] + 0.6 * S],
                 0.85 * S, 1.45 * S, "tail_tuft", pad_start=0.2 * S, pad_end=0.2 * S),
    ]

    # =========================================================================
    # 3. MUSCULAR COLUMNAR PILLAR LEGS & OCTAGONAL CUSHION FEET (4 front / 3 hind nails!)
    #    - Fuller rounded upper shoulder/thigh massing (zero hip-to-leg step!)
    #    - Sculpted knee/elbow wrinkle folds + rounded joint overlap cuffs for Stage 4 animations
    #    - Wide octagonal cushion feet strictly grounded at minY = 0.000
    # =========================================================================
    def _pillar_leg(sx, z_ctr, is_front):
        # Balanced anatomical mid-leg joint placement (`l0 ~ 23 px, l1 ~ 20-21 px`) so walk & charge
        # bend naturally at the middle of the column (never buckling horizontally at the ankle!).
        hip_x   = sx * (12.8 * body_w if is_front else 12.2 * body_w)
        top_y   = belly_y + (18.5 if is_front else 17.0) * S
        knee_y  = belly_y * (0.86 if is_front else 0.80)
        ankle_y = 6.2 * S
        z_knee  = z_ctr + (0.2 if is_front else 0.6) * S
        z_foot  = z_ctr + (-0.2 if is_front else 0.4) * S
        p_top   = [hip_x, top_y, z_ctr]
        p_knee  = [hip_x, knee_y, z_knee]
        p_ankle = [hip_x, ankle_y, z_foot]

        r_top  = (8.0 if is_front else 8.8) * body_w
        r_mid  = (6.25 if is_front else 6.35) * body_w
        r_low  = (5.75 if is_front else 5.65) * body_w
        r_foot = (6.6 if is_front else 6.3) * body_w
        # Strictly inscribed 45-deg knee radius (`r / sqrt(2) = 0.707 * r`) so the rounded joint NEVER pokes past the leg surface!
        rk_in = r_low * 0.695

        u_cubes = [
            # Heavy upper limb core merging seamlessly into chest/hips (full shoulder/haunch mass preserved!)
            _c(hip_x - r_top, hip_x + r_top, knee_y + 4.4 * S, top_y + 8.5 * S,
               z_ctr - r_top * 1.04, z_ctr + r_top * 1.06, "leg_upper"),
            # Chamfered outer muscle contour (rounds off boxy leg corners!)
            _c(hip_x - r_top * 0.82, hip_x + r_top * 0.82, knee_y + 5.2 * S, top_y + 7.6 * S,
               z_ctr - r_top * 1.14, z_ctr + r_top * 1.14, "leg_upper"),
            # Clean smooth mid-thigh / upper-arm column tapering right down to the knee hinge
            _c(hip_x - r_mid, hip_x + r_mid, knee_y - 0.6 * S, knee_y + 11.2 * S,
               z_knee - r_mid * 0.98, z_knee + r_mid * 0.98, "leg_upper"),
            # Strictly inscribed smooth rounded knee drum (diagonal = 0.983*r_low -> ZERO protrusion, ZERO colliding bars!)
            _c(hip_x - r_low * 0.95, hip_x + r_low * 0.95, knee_y - r_low * 0.84, knee_y + r_low * 0.84,
               z_knee - r_low * 0.95, z_knee + r_low * 0.95, "leg_upper"),
            _c(hip_x - r_low * 0.93, hip_x + r_low * 0.93, knee_y - rk_in, knee_y + rk_in,
               z_knee - rk_in, z_knee + rk_in, "leg_upper",
               rot_deg=[45.0, 0.0, 0.0], piv=[hip_x, knee_y, z_knee]),
        ]
        if not is_front:
            # Rear hamstring muscle sweeping cleanly up into the curved buttock (rx > 0: top forward, bottom back!)
            _add(u_cubes, _c(
                hip_x - r_top * 0.84, hip_x + r_top * 0.84,
                knee_y + 6.2 * S, top_y + 5.2 * S,
                z_ctr + r_top * 0.15, z_ctr + r_top * 1.18, "leg_upper",
                rot_deg=[8.0, 0.0, 0.0], piv=[hip_x, belly_y + 8.0 * S, z_ctr + r_top * 0.7]
            ))

        rk_lo = r_low * 0.665
        l_cubes = [
            # Strictly inscribed upper-shin joint ball (tucks cleanly inside upper knee drum with ZERO Z-fighting or cut gap!)
            _c(hip_x - r_low * 0.89, hip_x + r_low * 0.89, knee_y - rk_lo, knee_y + rk_lo,
               z_knee - rk_lo, z_knee + rk_lo, "leg_lower",
               rot_deg=[45.0, 0.0, 0.0], piv=[hip_x, knee_y, z_knee]),
            # Clean uncluttered tall columnar forearm / lower shin (zero clunky protruding front knee bars!)
            _c(hip_x - r_low, hip_x + r_low, ankle_y - 1.8 * S, knee_y + 0.4 * S,
               z_foot - r_low * 0.99, z_foot + r_low * 1.01, "leg_lower"),
            # Subtle front-back column bevel rounding the voxel pillar cleanly
            _c(hip_x - r_low * 0.80, hip_x + r_low * 0.80, ankle_y - 1.4 * S, knee_y - 0.8 * S,
               z_foot - r_low * 1.05, z_foot + r_low * 1.05, "leg_lower"),
            # Solid inset lower ankle plug tucked into cushion foot (ZERO ankle gap during stride!)
            _c(hip_x - r_low * 0.85, hip_x + r_low * 0.85, ankle_y - 3.8 * S, ankle_y + 0.8 * S,
               z_foot - r_low * 0.85, z_foot + r_low * 0.85, "leg_lower"),
            # Subtle ankle flare cuff stepping cleanly onto cushion foot
            _c(hip_x - r_low * 1.03, hip_x + r_low * 1.03, ankle_y - 0.8 * S, ankle_y + 2.4 * S,
               z_foot - r_low * 1.04, z_foot + r_low * 1.03, "leg_crease"),
        ]

        f_cubes = [
            # Wide octagonal cushion foot strictly resting at y = 0.000!
            _c(hip_x - r_foot, hip_x + r_foot, 0.0, ankle_y + 0.5 * S,
               z_foot - r_foot * 0.96, z_foot + r_foot * 0.98, "foot"),
            _c(hip_x - r_foot * 0.80, hip_x + r_foot * 0.80, 0.04 * S, ankle_y * 0.92,
               z_foot - r_foot * 1.12, z_foot + r_foot * 1.08, "foot"),
            # Inset upper ankle socket dome so foot flexion never cracks open at the ankle!
            _c(hip_x - r_low * 0.76, hip_x + r_low * 0.76, ankle_y - 0.2 * S, ankle_y + 3.2 * S,
               z_foot - r_low * 0.76, z_foot + r_low * 0.76, "foot"),
            # Soft rear heel cushion pad
            _c(hip_x - r_foot * 0.66, hip_x + r_foot * 0.66, 0.08 * S, ankle_y * 0.72,
               z_foot + r_foot * 0.48, z_foot + r_foot * 1.15, "leg_crease"),
        ]
        # Authentic African elephant toenails: 4 on forefeet (3 front + 1 outer side), 3 on hind feet!
        front_nails = [(-0.56, -1.04, 0.0), (0.0, -1.14, 0.0), (0.56, -1.04, 0.0)]
        for noff, zmul, _ in front_nails:
            nx = hip_x + noff * r_foot
            nz = z_foot + zmul * r_foot
            _add(f_cubes, _c(nx - 1.32 * S, nx + 1.32 * S, 0.06 * S, 2.55 * S, nz - 0.62 * S, nz + 0.95 * S, "toenail"))
        if is_front:
            # 4th outer-lateral toenail on forefeet!
            ox_n = hip_x + sx * r_foot * 0.98
            oz_n = z_foot - r_foot * 0.52
            _add(f_cubes, _c(ox_n - 0.75 * S, ox_n + 0.75 * S, 0.06 * S, 2.35 * S, oz_n - 1.15 * S, oz_n + 1.15 * S, "toenail"))

        return p_top, p_knee, p_ankle, u_cubes, l_cubes, f_cubes

    fl_p0, fl_p1, fl_p2, fl_u, fl_l, fl_f = _pillar_leg(+1, -20.2 * body_l, True)
    fr_p0, fr_p1, fr_p2, fr_u, fr_l, fr_f = _pillar_leg(-1, -20.2 * body_l, True)
    bl_p0, bl_p1, bl_p2, bl_u, bl_l, bl_f = _pillar_leg(+1,  21.4 * body_l, False)
    br_p0, br_p1, br_p2, br_u, br_l, br_f = _pillar_leg(-1,  21.4 * body_l, False)

    # =========================================================================
    # 4. ARTICULATED MUSCULAR NECK (True Image-2 spacing: ~20 px eye-to-foreleg gap!)
    #    Smooth rounded neck bridge gives generous throat/jaw clearance for Feeding,
    #    Drinking, Trumpeting & Dust Bathing with ZERO neck/chest clipping!
    # =========================================================================
    neck_piv = [0.0, shoulder_y - 16.5 * S, -25.5 * body_l]
    hp = [0.0, shoulder_y - 14.8 * S + (1.4 * S if vname == "calf" else 0.0), -37.2 * body_l]

    neck_cubes = [
        # Smooth upper nape bridge flowing seamlessly from shoulder withers to rear crown dome
        _c(-9.8 * body_w, 9.8 * body_w, hp[1] + 4.0 * hs, shoulder_y - 1.6 * S,
           hp[2] + 3.2 * hs, -18.8 * body_l, "neck",
           rot_deg=[-8.0, 0.0, 0.0], piv=[0.0, shoulder_y - 5.5 * S, -27.2 * body_l]),
        # Upper-mid rounded neck column (tucks inside occiput so pitch-up/down never shows a step!)
        _c(-11.4 * body_w, 11.4 * body_w, hp[1] - 8.5 * hs, hp[1] + 9.2 * hs,
           hp[2] + 0.5 * hs, -20.5 * body_l, "neck"),
        # Recessed lower throat sloping cleanly BACK into chest brisket (leaves huge open space under jaw!)
        _c(-9.2 * body_w, 9.2 * body_w, belly_y + 5.8 * S, hp[1] - 5.5 * hs,
           hp[2] + 2.8 * hs, -20.2 * body_l, "neck_throat",
           rot_deg=[-18.0, 0.0, 0.0], piv=[0.0, belly_y + 16.5 * S, -27.5 * body_l]),
    ]

    # =========================================================================
    # 5. APPROVED STAGE 1 HYBRID SCULPTED AFRICAN ELEPHANT HEAD & FACE (PRESERVED!)
    # =========================================================================
    def Hx(x): return x * bw_head * hs
    def Hy(y): return hp[1] + y * hs
    def Hz(z): return hp[2] + z * hs

    head_cubes = []

    # --- A. Cranium Core & Single Smoothly Domed African Crown ---
    _add(head_cubes, _c(Hx(-12.0), Hx(12.0), Hy(-9.5), Hy(10.8 * ch), Hz(-8.5), Hz(6.2), "head_cranium"))
    _add(head_cubes, _c(Hx(-10.2), Hx(10.2), Hy(8.6 * ch), Hy(14.8 * ch), Hz(-8.0), Hz(5.0), "head_crown"))
    _add(head_cubes, _c(Hx(-8.0), Hx(8.0), Hy(13.4 * ch), Hy(17.8 * ch), Hz(-6.2), Hz(3.4), "head_crown"))
    _add(head_cubes, _c(Hx(-5.6), Hx(5.6), Hy(16.6 * ch), Hy(19.0 * ch), Hz(-4.6), Hz(2.0), "head_crown"))
    _add(head_cubes, _c(Hx(-9.4), Hx(9.4), Hy(7.0 * ch), Hy(16.2 * ch), Hz(1.8), Hz(8.2), "head_cranium",
                        rot_deg=[18.0, 0.0, 0.0], piv=[0.0, Hy(11.8 * ch), Hz(4.8)]))

    # --- B. Continuous Convex Sloping Forehead -> Brow Glabella -> Arched Trunk Bridge ---
    _add(head_cubes, _c(Hx(-9.4), Hx(9.4), Hy(5.2 * ch), Hy(17.0 * ch), Hz(-12.6), Hz(-3.8), "head_forehead",
                        rot_deg=[-(24.0 + fh_ang), 0.0, 0.0], piv=[0.0, Hy(11.4 * ch), Hz(-8.2)]))
    _add(head_cubes, _c(Hx(-7.0), Hx(7.0), Hy(3.8 * ch), Hy(15.6 * ch), Hz(-13.6), Hz(-6.0), "head_forehead",
                        rot_deg=[-(22.0 + fh_ang), 0.0, 0.0], piv=[0.0, Hy(10.0 * ch), Hz(-9.8)]))
    _add(head_cubes, _c(Hx(-8.4), Hx(8.4), Hy(-2.4), Hy(8.2 * ch), Hz(-15.5), Hz(-7.4), "head_brow",
                        rot_deg=[-(17.0 + fh_ang * 0.5), 0.0, 0.0], piv=[0.0, Hy(3.0), Hz(-11.4)]))
    _add(head_cubes, _c(Hx(-7.0), Hx(7.0), Hy(-10.8), Hy(1.6), Hz(-18.0), Hz(-9.2), "trunk_bridge",
                        rot_deg=[-13.5, 0.0, 0.0], piv=[0.0, Hy(-4.6), Hz(-13.6)]))
    _add(head_cubes, _c(Hx(-5.4), Hx(5.4), Hy(-11.6), Hy(0.6), Hz(-18.9), Hz(-12.0), "trunk_bridge",
                        rot_deg=[-12.0, 0.0, 0.0], piv=[0.0, Hy(-5.6), Hz(-15.4)]))
    _add(head_cubes, _c(Hx(-9.2), Hx(9.2), Hy(-12.8), Hy(-0.5), Hz(-14.6), Hz(-3.8), "head_cheek"))
    _add(head_cubes, _c(Hx(-6.0), Hx(6.0), Hy(-14.2), Hy(-10.8), Hz(-13.4), Hz(-4.45), "mouth_dark"))

    # --- C. Sculpted Bilateral Brow Ridges, Cheekbones, Temporal Hollows & Deep 3D Eye Pockets ---
    eye_y_rel = -1.6
    eye_z_rel = -10.8

    lid_l_cubes, lid_r_cubes = [], []
    pupil_l_cubes, pupil_r_cubes = [], []

    for sx in (+1, -1):
        _add(head_cubes, _c(Hx(sx * 9.0), Hx(sx * 11.5), Hy(eye_y_rel - 2.6), Hy(eye_y_rel + 2.6),
                            Hz(eye_z_rel - 2.9), Hz(eye_z_rel + 2.5), "eye_socket",
                            rot_deg=[0.0, sx * 12.0, 0.0],
                            piv=[Hx(sx * 10.6), Hy(eye_y_rel), Hz(eye_z_rel)]))
        _add(head_cubes, _c(Hx(sx * 7.2), Hx(sx * 13.6), Hy(eye_y_rel + 2.3), Hy(eye_y_rel + 6.4 * ch),
                            Hz(eye_z_rel - 3.6), Hz(eye_z_rel + 3.4), "head_brow",
                            rot_deg=[-12.0, sx * 15.0, -sx * 14.0],
                            piv=[Hx(sx * 10.6), Hy(eye_y_rel + 4.2), Hz(eye_z_rel - 0.2)]))
        _add(head_cubes, _c(Hx(sx * 7.6), Hx(sx * 12.6), Hy(eye_y_rel + 5.2 * ch), Hy(12.2 * ch),
                            Hz(eye_z_rel - 0.8), Hz(-3.4), "head_forehead",
                            rot_deg=[-18.0, sx * 12.0, -sx * 20.0],
                            piv=[Hx(sx * 10.0), Hy(8.6 * ch), Hz(-7.2)]))
        _add(head_cubes, _c(Hx(sx * 8.2), Hx(sx * 13.5 * cd), Hy(eye_y_rel - 6.8), Hy(eye_y_rel - 2.2),
                            Hz(eye_z_rel - 3.4), Hz(-3.4), "head_cheek",
                            rot_deg=[-6.0, sx * 14.0, sx * 10.0],
                            piv=[Hx(sx * 10.8), Hy(eye_y_rel - 4.4), Hz(-8.4)]))
        _add(head_cubes, _c(Hx(sx * 6.2), Hx(sx * 10.4), Hy(eye_y_rel - 3.8), Hy(eye_y_rel + 3.4),
                            Hz(eye_z_rel - 5.2), Hz(eye_z_rel - 2.0), "head_brow",
                            rot_deg=[-10.0, sx * 22.0, 0.0],
                            piv=[Hx(sx * 8.4), Hy(eye_y_rel), Hz(eye_z_rel - 3.5)]))
        _add(head_cubes, _c(Hx(sx * 9.8), Hx(sx * 13.0), Hy(eye_y_rel - 3.8), Hy(eye_y_rel + 3.8),
                            Hz(eye_z_rel + 1.8), Hz(-4.8), "head_cheek",
                            rot_deg=[0.0, -sx * 8.0, 0.0],
                            piv=[Hx(sx * 11.4), Hy(eye_y_rel), Hz(-6.8)]))
        _add(head_cubes, _c(Hx(sx * 9.4), Hx(sx * 12.1), Hy(-9.8), Hy(7.8 * ch),
                            Hz(-6.2), Hz(2.4), "head_temple"))
        _add(head_cubes, _c(Hx(sx * 7.2), Hx(sx * 12.4 * cd), Hy(-13.4), Hy(-5.2),
                            Hz(-10.8), Hz(-1.2), "head_cheek",
                            rot_deg=[6.0, sx * 10.0, sx * 16.0],
                            piv=[Hx(sx * 9.8), Hy(-9.2), Hz(-6.2)]))

        eye_piv = [Hx(sx * 11.2), Hy(eye_y_rel), Hz(eye_z_rel)]
        _add(head_cubes, _c(Hx(sx * 10.5), Hx(sx * 11.95), Hy(eye_y_rel - 1.9), Hy(eye_y_rel + 1.9),
                            Hz(eye_z_rel - 2.3), Hz(eye_z_rel + 1.6), "eye_sclera",
                            rot_deg=[0.0, sx * 12.0, 0.0], piv=eye_piv))
        p_target = pupil_l_cubes if sx > 0 else pupil_r_cubes
        _add(p_target, _c(Hx(sx * 11.25), Hx(sx * 12.18), Hy(eye_y_rel - 1.25), Hy(eye_y_rel + 1.25),
                          Hz(eye_z_rel - 1.95), Hz(eye_z_rel + 0.85), "eye_pupil",
                          rot_deg=[0.0, sx * 12.0, 0.0], piv=eye_piv))
        _add(p_target, _c(Hx(sx * 11.55), Hx(sx * 12.26), Hy(eye_y_rel + 0.35), Hy(eye_y_rel + 1.12),
                          Hz(eye_z_rel - 1.75), Hz(eye_z_rel - 0.85), "eye_gleam",
                          rot_deg=[0.0, sx * 12.0, 0.0], piv=eye_piv))
        l_target = lid_l_cubes if sx > 0 else lid_r_cubes
        _add(l_target, _c(Hx(sx * 10.6), Hx(sx * 12.40), Hy(eye_y_rel + 1.10), Hy(eye_y_rel + 5.80),   # tall: shut, it covers the whole eye; open, it is up behind the brow
                          Hz(eye_z_rel - 2.50), Hz(eye_z_rel + 1.85), "eye_lid",
                          rot_deg=[0.0, sx * 12.0, 0.0], piv=eye_piv))

        if cfg["has_tusks"]:
            # Upper maxillary cheek bulge flowing smoothly into the coaxial tubular tusk sheath
            _add(head_cubes, _c(Hx(sx * 5.6), Hx(sx * 12.0 * cd), Hy(-14.6), Hy(-4.6),
                                Hz(-16.0), Hz(-8.4), "tusk_sheath",
                                rot_deg=[-16.0, sx * 8.0, 0.0],
                                piv=[Hx(sx * 8.8), Hy(-9.6), Hz(-12.2)]))
            # Coaxial fleshy tubular sheath + tight snug lip collar built directly around the exact tusk root axis!
            tg_s = cfg["tusk_girth"] * (0.75 + 0.25 * TUSK_SCALE) * hs
            r_iv0 = 2.18 * tg_s
            p_sh0 = [Hx(sx * 8.5), Hy(-11.2), Hz(-12.2)]
            p_sh1 = [Hx(sx * 8.9), Hy(-20.2), Hz(-16.0)]
            sh_dir = unit(vsub(p_sh1, p_sh0))
            p_lip0 = [p_sh1[k] - sh_dir[k] * (1.8 * hs) for k in range(3)]
            p_lip1 = [p_sh1[k] + sh_dir[k] * (0.5 * hs) for k in range(3)]
            # Outer muscular leather sheath sleeve (snugly wraps tusk root on all 4 sides, zero empty cave!)
            _add(head_cubes, _seg_box(p_sh0, p_sh1, r_iv0 + 1.30 * hs, r_iv0 + 1.35 * hs, "tusk_sheath",
                                      side_hint=(1.0, 0.0, 0.0), pad_start=1.2 * hs, pad_end=-0.3 * hs))
            # Tight skin-lip crease collar hugging the exiting ivory symmetrically (+0.52*hs around all 4 sides!)
            _add(head_cubes, _seg_box(p_lip0, p_lip1, r_iv0 + 0.52 * hs, r_iv0 + 0.54 * hs, "tusk_lip",
                                      side_hint=(1.0, 0.0, 0.0), pad_start=0.0, pad_end=0.0))
        else:
            _add(head_cubes, _c(Hx(sx * 5.4), Hx(sx * 10.8 * cd), Hy(-15.0), Hy(-5.0),
                                Hz(-15.4), Hz(-8.4), "tusk_sheath",
                                rot_deg=[-14.0, sx * 14.0, sx * 12.0],
                                piv=[Hx(sx * 8.1), Hy(-10.0), Hz(-11.8)]))

    # --- E. Tucked Narrow Triangular Lower Jaw & Chin (`jaw` + `tongue`) ---
    jaw_piv = [0.0, Hy(-13.6), Hz(-6.2)]
    jaw_cubes = [
        _c(Hx(-6.2), Hx(6.2), Hy(-18.8), Hy(-13.0), Hz(-11.6), Hz(-4.4), "jaw",
           rot_deg=[-12.0, 0.0, 0.0], piv=jaw_piv),
        _c(Hx(-4.2), Hx(4.2), Hy(-20.6), Hy(-15.8), Hz(-14.4), Hz(-9.2), "jaw",
           rot_deg=[-16.0, 0.0, 0.0], piv=[0.0, Hy(-18.2), Hz(-11.6)]),
        _c(Hx(-2.4), Hx(2.4), Hy(-21.6), Hy(-18.0), Hz(-16.2), Hz(-12.2), "jaw_lip",
           rot_deg=[-18.0, 0.0, 0.0], piv=[0.0, Hy(-19.8), Hz(-14.2)]),
    ]
    tongue_piv = [0.0, Hy(-15.4), Hz(-7.8)]
    tongue_cubes = [
        _c(Hx(-3.0), Hx(3.0), Hy(-16.4), Hy(-14.0), Hz(-13.8), Hz(-6.6), "tongue",
           rot_deg=[-14.0, 0.0, 0.0], piv=tongue_piv),
    ]

    # =========================================================================
    # 6. TWIST-FREE C1 CUBIC-BEZIER IVORY TUSKS (`tusk_l`, `tusk_r`)
    #    - Built with locked lateral `side_hint=(1,0,0)` -> 0.0 deg axial twist!
    #    - Root starts deep inside coaxial `tusk_sheath`, exits straight through
    #      `tusk_lip` with exact C1 tangent continuity, then sweeps gracefully
    #      down, forward, gently outward, and upward to a clean tapered ivory tip!
    # =========================================================================
    tusk_l_cubes, tusk_r_cubes = [], []
    tusk_path, tusk_run = {}, 1.0                              # where the middle of each tusk runs, for the painter
    tusk_l_piv = [Hx(8.9),  Hy(-20.2), Hz(-16.0)]
    tusk_r_piv = [Hx(-8.9), Hy(-20.2), Hz(-16.0)]

    if cfg["has_tusks"]:
        tl = cfg["tusk_len"] * TUSK_SCALE * hs
        tg = cfg["tusk_girth"] * (0.75 + 0.25 * TUSK_SCALE) * hs
        for sx in (+1, -1):
            asym = 1.0 + (0.04 if (vname == "tusker" and sx > 0) else 0.0)
            L_scale = (tl / hs) * asym * hs
            p_root = [Hx(sx * 8.5), Hy(-11.2), Hz(-12.2)]
            p_exit = [Hx(sx * 8.9), Hy(-20.2), Hz(-16.0)]
            sh_dir = unit(vsub(p_exit, p_root))

            # One long sweep: straight on out of the lip, down and out to the side, forward, and up into a point turned a little in
            # (2026-12-23, the user: "sharper, more beautiful"). The numbers: out, up, back from the lip.
            B0 = p_exit
            first, second, end = {
                "tusker": (6.5, (9.5, -14.0, -20.0), (5.5, 5.0, -29.0)),       # (ahead and up, not down: his points stay off the ground in every clip)
                "cow":    (9.0,  (3.6, -19.5, -10.5), (4.2, -24.0, -21.5)),        # (2026-12-24, the user's pick, "A is perfect": a gentle curve, no hook)
            }.get(vname, (11.0, (6.2, -24.5, -14.0), (4.6, -13.2, -28.0)))
            B1 = [B0[k] + sh_dir[k] * (first * L_scale) for k in range(3)]
            B2, B3 = ([B0[0] + sx * (o * L_scale), B0[1] + u * L_scale, B0[2] + f * L_scale] for o, u, f in (second, end))

            def _bez(t):
                u = 1.0 - t
                return [
                    u*u*u*B0[k] + 3*u*u*t*B1[k] + 3*u*t*t*B2[k] + t*t*t*B3[k]
                    for k in range(3)
                ]

            # pieces of even length, shorter toward the point; full and round for half the way, then thinner and thinner to nothing
            # (short pieces, eight-sided while they are thick: it looks like one polished curve; the user, 2026-12-23: "smooth out the whole tusk")
            n_seg = {"tusker": 40, "cow": 24}.get(vname, 32)
            taper = 3.4 if vname == "cow" else 1.8              # (a real cow's tusk keeps its thickness till near the point; a bull's is a cone)
            fine = [_bez(i / 1000) for i in range(1001)]
            run = [0.0]
            for q0, q1 in zip(fine, fine[1:]):
                run.append(run[-1] + vlen(vsub(q1, q0)))
            spots = [1.0 - (1.0 - i / n_seg) ** 1.25 for i in range(n_seg + 1)]
            pts = [fine[min(range(1001), key=lambda j: abs(run[j] - f * run[-1]))] for f in spots]
            tgt = tusk_l_cubes if sx > 0 else tusk_r_cubes
            tusk_path[sx], tusk_run = [(-vlen(vsub(p_exit, p_root)) / run[-1], p_root), *zip(spots, pts)], run[-1]
            # Deep coaxial root plug seated 100% inside the leather tusk sheath!
            _add(tgt, _seg_box(p_root, p_exit, 2.18 * tg, 2.22 * tg, "tusk_base", side_hint=(1.0, 0.0, 0.0), pad_start=0.2 * tg, pad_end=0.6 * tg))
            for i in range(n_seg):
                r = 2.16 * (1.0 - (0.5 * (spots[i] + spots[i + 1])) ** taper) ** 0.85 * tg
                part_name = "tusk_base" if spots[i] < 0.12 else ("tusk_tip" if spots[i] > 0.72 else "tusk_ivory")
                along = unit(vsub(pts[i + 1], pts[i]))
                side_a = unit(cross(along, (1.0, 0.0, 0.0)))
                side_b = cross(along, side_a)
                pad = 0.12 * r + 0.04
                if r < 0.28:
                    _add(tgt, _seg_box(pts[i], pts[i + 1], r, r, part_name, side_hint=(1.0, 0.0, 0.0), pad_start=pad, pad_end=pad if i < n_seg - 1 else 0.0))
                    continue
                for turn in range(4):                          # four flat slabs through the middle make the eight sides
                    q = math.radians(45 * turn)
                    way = [side_a[k] * math.cos(q) + side_b[k] * math.sin(q) for k in range(3)]
                    _add(tgt, _seg_box(pts[i], pts[i + 1], r, r * 0.4142, part_name, side_hint=way, pad_start=pad + 0.004 * turn, pad_end=pad + 0.004 * turn))

    for c in tusk_l_cubes + tusk_r_cubes:
        c["_texels"] = 2.0 * TEXELS                               # (fine enough for hairline cracks)

    # =========================================================================
    # 7. THIN "AFRICA-SHAPED" EARS, each a sheet of four pieces that bend at their seams (2026-12-23; tools/ear_kit.py moves them):
    #    `ear_l` at the head, `ear_l_low` its hanging lobe, `ear_l_outer` the wide half, `ear_l_edge` the thin hind edge
    # =========================================================================
    ear_l_piv = [Hx(12.0), Hy(5.5 * ch), Hz(-1.2)]
    ear_r_piv = [Hx(-12.0), Hy(5.5 * ch), Hz(-1.2)]
    eyaw_mag = 44.0
    erad_m = math.radians(eyaw_mag)
    ear_lo_piv = [ear_l_piv[0] + 15.0 * math.cos(erad_m) * ear_s, ear_l_piv[1] + 1.0 * ear_s, ear_l_piv[2] + 15.0 * math.sin(erad_m) * ear_s]
    ear_ro_piv = [ear_r_piv[0] - 15.0 * math.cos(erad_m) * ear_s, ear_r_piv[1] + 1.0 * ear_s, ear_r_piv[2] + 15.0 * math.sin(erad_m) * ear_s]

    ear_l_cubes, ear_lo_cubes, ear_ll_cubes, ear_le_cubes = [], [], [], []
    ear_r_cubes, ear_ro_cubes, ear_rl_cubes, ear_re_cubes = [], [], [], []

    def _ear_at(sx, u, v):
        ep = ear_l_piv if sx > 0 else ear_r_piv
        return [ep[0] + sx * u * math.cos(erad_m) * ear_s, ep[1] + v * ear_s, ep[2] + u * math.sin(erad_m) * ear_s]

    for sx in (+1, -1):
        in_tgt  = ear_l_cubes  if sx > 0 else ear_r_cubes
        out_tgt = ear_lo_cubes if sx > 0 else ear_ro_cubes
        low_tgt = ear_ll_cubes if sx > 0 else ear_rl_cubes
        edge_tgt = ear_le_cubes if sx > 0 else ear_re_cubes
        ep = ear_l_piv if sx > 0 else ear_r_piv
        eyaw = -sx * eyaw_mag
        rad = math.radians(eyaw)
        ca, sa = math.cos(rad), math.sin(rad)

        def _ear_slab(target, u0, u1, v0, v1, w0, w1, part, extra_rx=0.0):
            um = 0.5 * (u0 + u1) * ear_s
            vm = 0.5 * (v0 + v1) * ear_s
            wm = 0.5 * (w0 + w1) * ear_s
            du = abs(u1 - u0) * 0.5 * ear_s
            dv = abs(v1 - v0) * 0.5 * ear_s
            dw = abs(w1 - w0) * 0.5 * ear_s
            wx = ep[0] + (sx * um) * ca + wm * sa
            wy = ep[1] + vm
            wz = ep[2] - (sx * um) * sa + wm * ca
            lo = [wx - du, wy - dv, wz - dw]
            hi = [wx + du, wy + dv, wz + dw]
            _add(target, rot_cube(lo, hi, part, rotation=[extra_rx, eyaw, 0.0], pivot=[wx, wy, wz]))

        _ear_slab(in_tgt, -2.0,  5.8, -11.5, 13.8, -1.25, 1.35, "ear_root")
        _ear_slab(in_tgt,  0.6, 16.0,  4.5, 17.0, -0.78, 0.86, "ear_mid")
        _ear_slab(in_tgt,  0.2, 15.6, 15.0, 18.2,  0.0,  1.7,  "ear_rim", extra_rx=-26.0)
        _ear_slab(in_tgt,  2.8, 16.2, -12.0,  5.5, -0.74, 0.82, "ear_mid")
        _ear_slab(in_tgt,  4.2, 15.6,  3.0,  4.8, -1.08, -0.50, "ear_vein")
        _ear_slab(in_tgt,  4.2, 15.4, -5.2, -3.5, -1.06, -0.49, "ear_vein")

        _ear_slab(low_tgt, 3.2, 15.8, -21.8, -10.6, -0.68, 0.76, "ear_mid")
        _ear_slab(low_tgt, 4.8, 13.6, -27.4, -20.8, -0.60, 0.68, "ear_rim")
        _ear_slab(low_tgt, 6.4, 11.4, -30.8, -26.4, -0.52, 0.60, "ear_rim")
        _ear_slab(low_tgt, 4.6, 14.6, -13.9, -12.3, -1.00, -0.46, "ear_vein")

        _ear_slab(out_tgt, 14.6, 24.4,  2.5, 15.2, -0.70, 0.70, "ear_outer")
        _ear_slab(out_tgt, 14.4, 23.6, 13.4, 16.4,  0.0,  1.5,  "ear_rim", extra_rx=-24.0)
        _ear_slab(out_tgt, 14.8, 24.2, -9.2,  3.2, -0.64, 0.64, "ear_outer")
        _ear_slab(out_tgt, 14.4, 23.2, -16.8, -8.4, -0.58, 0.58, "ear_rim")
        _ear_slab(out_tgt, 13.4, 19.8, -22.8, -15.8, -0.52, 0.52, "ear_rim")

        _ear_slab(edge_tgt, 23.4, 29.8,  1.2, 12.2, -0.54, 0.54, "ear_outer")
        _ear_slab(edge_tgt, 23.2, 29.2, -9.4,  2.0, -0.50, 0.50, "ear_outer")
        _ear_slab(edge_tgt, 22.4, 25.6, -14.6, -8.6, -0.44, 0.44, "ear_rim")
        if cfg["ear_notch"]:
            _ear_slab(edge_tgt, 28.6, 33.4,  3.2,  9.2, -0.42, 0.42, "ear_rim")
            _ear_slab(edge_tgt, 28.6, 33.6, -6.4, -0.4, -0.42, 0.42, "ear_rim")
        else:
            _ear_slab(edge_tgt, 28.6, 33.6, -5.2,  9.2, -0.42, 0.42, "ear_rim")

    # =========================================================================
    # 8. 7-SEGMENT FLEXIBLE RINGED TRUNK + 3D HOLLOW NOSTRIL TIP (`trunk_1..7`)
    # =========================================================================
    t_root = [0.0, Hy(-7.8), Hz(-15.0)]
    ts = trunk_ls / max(hs, 1e-6)
    seg_deltas = [
        (-7.6 * ts,  -3.2 * ts),
        (-7.4 * ts,  -1.8 * ts),
        (-7.2 * ts,  -0.8 * ts),
        (-7.0 * ts,  +0.0 * ts),
        (-6.4 * ts,  +0.9 * ts),
        (-5.2 * ts,  +2.4 * ts),
        (-2.2 * ts,  +4.6 * ts),
    ]
    seg_radii = [
        (6.7 * bw_head, 6.2),
        (5.7 * bw_head, 5.4),
        (4.9 * bw_head, 4.7),
        (4.35 * bw_head, 4.15),
        (3.85 * bw_head, 3.65),
        (3.45 * bw_head, 3.30),
        (3.20 * bw_head, 3.10),
    ]

    trunk_pts = [t_root]
    for dy, dz in seg_deltas:
        prev = trunk_pts[-1]
        trunk_pts.append([0.0, prev[1] + dy * hs, prev[2] + dz * hs])

    trunk_bones_data = []
    for i in range(7):
        pa, pb = trunk_pts[i], trunk_pts[i + 1]
        hw, hd = seg_radii[i][0] * hs, seg_radii[i][1] * hs
        cubes_i = []
        if i < 6:
            _add(cubes_i, _seg_box(pa, pb, hw, hd, "trunk_main", pad_start=1.6 * hs, pad_end=1.4 * hs))
            _add(cubes_i, _seg_box(pa, pb, hw * 0.78, hd * 1.12, "trunk_front", pad_start=1.2 * hs, pad_end=1.1 * hs))
            mid_a = [pa[k] + (pb[k] - pa[k]) * 0.28 for k in range(3)]
            mid_b = [pa[k] + (pb[k] - pa[k]) * 0.62 for k in range(3)]
            _add(cubes_i, _seg_box(mid_a, mid_b, hw * 1.06, hd * 1.08, "trunk_ring", pad_start=0.1 * hs, pad_end=0.1 * hs))
        else:
            d = vsub(pb, pa)
            z_ax = unit(d)
            x_ax = unit(cross((0.0, 1.0, 0.0), z_ax))
            y_ax = unit(cross(z_ax, x_ax))
            R = from_axes(x_ax, y_ax, z_ax)
            deg = rot(R)
            mid_base = [pa[k] + (pb[k] - pa[k]) * 0.36 for k in range(3)]
            _add(cubes_i, _seg_box(pa, mid_base, hw * 1.04, hd * 1.04, "trunk_main", pad_start=1.2 * hs, pad_end=1.15 * hs))      # (into the rim: a slit showed between them)
            cav_ctr = [pa[k] + (pb[k] - pa[k]) * 0.68 for k in range(3)]
            _add(cubes_i, rot_cube(
                [cav_ctr[0] - hw * 0.64, cav_ctr[1] - hd * 0.62, cav_ctr[2] - 0.65 * hs],
                [cav_ctr[0] + hw * 0.64, cav_ctr[1] + hd * 0.62, cav_ctr[2] + 0.65 * hs],
                "nostril_dark", rotation=deg, pivot=cav_ctr
            ))
            wall_t = 0.85 * hs
            rim_len = 2.45 * hs
            rim_ctr = [pa[k] + (pb[k] - pa[k]) * 0.78 for k in range(3)]

            def _rim_piece(ox, oy, oz, sx_r, sy_r, sz_r, part_r):
                pc = [rim_ctr[k] + x_ax[k] * ox + y_ax[k] * oy + z_ax[k] * oz for k in range(3)]
                _add(cubes_i, rot_cube(
                    [pc[0] - sx_r, pc[1] - sy_r, pc[2] - sz_r],
                    [pc[0] + sx_r, pc[1] + sy_r, pc[2] + sz_r],
                    part_r, rotation=deg, pivot=pc
                ))

            _rim_piece(0.0,  hd - wall_t * 0.5, 0.0, hw * 0.98, wall_t * 0.55, rim_len * 0.5, "trunk_ring")
            _rim_piece(0.0,  hd - wall_t * 0.35, rim_len * 0.56, hw * 0.52, wall_t * 0.45, 0.75 * hs, "trunk_tip_lip")
            _rim_piece(0.0, -(hd - wall_t * 0.5), 0.0, hw * 0.96, wall_t * 0.55, rim_len * 0.5, "trunk_ring")
            _rim_piece(0.0, -(hd - wall_t * 0.38), rim_len * 0.50, hw * 0.46, wall_t * 0.42, 0.62 * hs, "trunk_tip_lip")
            _rim_piece( (hw - wall_t * 0.5), 0.0, 0.0, wall_t * 0.55, hd - wall_t * 0.75, rim_len * 0.48, "trunk_main")
            _rim_piece(-(hw - wall_t * 0.5), 0.0, 0.0, wall_t * 0.55, hd - wall_t * 0.75, rim_len * 0.48, "trunk_main")
            _rim_piece(0.0, 0.0, -0.15 * hs, 0.32 * hs, hd * 0.55, 0.45 * hs, "trunk_main")

        trunk_bones_data.append((f"trunk_{i+1}", "head" if i == 0 else f"trunk_{i}", pa, cubes_i))

    # =========================================================================
    # ASSEMBLE 40-BONE SHARED HIERARCHY
    # =========================================================================
    bones = [
        _bone("root",  None,   [0.0, 0.0, 0.0], []),
        _bone("body",  "root", body_piv, body_cubes),
        _bone("chest", "body", chest_piv, chest_cubes),
        _bone("hips",  "body", hips_piv, hips_cubes),

        _bone("tail_1", "hips",   tail_p0, tail_1_cubes),
        _bone("tail_2", "tail_1", tail_p1, tail_2_cubes),
        _bone("tail_3", "tail_2", tail_p2, tail_3_cubes),

        _bone("neck", "chest", neck_piv, neck_cubes),
        _bone("head", "neck",  hp,       head_cubes),

        _bone("jaw",    "head", jaw_piv,    jaw_cubes),
        _bone("tongue", "jaw",  tongue_piv, tongue_cubes),

        _bone("lid_l",   "head", [Hx(11.4),  Hy(eye_y_rel + 2.0), Hz(eye_z_rel)], lid_l_cubes),
        _bone("lid_r",   "head", [Hx(-11.4), Hy(eye_y_rel + 2.0), Hz(eye_z_rel)], lid_r_cubes),
        _bone("pupil_l", "head", [Hx(11.7),  Hy(eye_y_rel),       Hz(eye_z_rel)], pupil_l_cubes),
        _bone("pupil_r", "head", [Hx(-11.7), Hy(eye_y_rel),       Hz(eye_z_rel)], pupil_r_cubes),

        _bone("tusk_l", "head", tusk_l_piv, tusk_l_cubes),
        _bone("tusk_r", "head", tusk_r_piv, tusk_r_cubes),

        _bone("ear_l",       "head",  ear_l_piv,  ear_l_cubes),
        _bone("ear_l_outer", "ear_l", ear_lo_piv, ear_lo_cubes),
        _bone("ear_l_edge",  "ear_l_outer", _ear_at(+1, 23.6, 1.0), ear_le_cubes),
        _bone("ear_l_low",   "ear_l", _ear_at(+1, 9.0, -11.0), ear_ll_cubes),
        _bone("ear_r",       "head",  ear_r_piv,  ear_r_cubes),
        _bone("ear_r_outer", "ear_r", ear_ro_piv, ear_ro_cubes),
        _bone("ear_r_edge",  "ear_r_outer", _ear_at(-1, 23.6, 1.0), ear_re_cubes),
        _bone("ear_r_low",   "ear_r", _ear_at(-1, 9.0, -11.0), ear_rl_cubes),
    ]
    for bname, bpar, bpiv, bcubes in trunk_bones_data:
        bones.append(_bone(bname, bpar, bpiv, bcubes))

    bones.extend([
        _bone("leg_fl_1",    "chest",    fl_p0, fl_u),
        _bone("leg_fl_2",    "leg_fl_1", fl_p1, fl_l),
        _bone("leg_fl_foot", "leg_fl_2", fl_p2, fl_f),

        _bone("leg_fr_1",    "chest",    fr_p0, fr_u),
        _bone("leg_fr_2",    "leg_fr_1", fr_p1, fr_l),
        _bone("leg_fr_foot", "leg_fr_2", fr_p2, fr_f),

        _bone("leg_bl_1",    "hips",     bl_p0, bl_u),
        _bone("leg_bl_2",    "leg_bl_1", bl_p1, bl_l),
        _bone("leg_bl_foot", "leg_bl_2", bl_p2, bl_f),

        _bone("leg_br_1",    "hips",     br_p0, br_u),
        _bone("leg_br_2",    "leg_br_1", br_p1, br_l),
        _bone("leg_br_foot", "leg_br_2", br_p2, br_f),
    ])

    meta = {
        "variant": vname,
        "title": cfg["title"],
        "head_pivot": hp,
        "tusk_path": tusk_path,
        "tusk_run": tusk_run,
        "shoulder_y": shoulder_y,
        "belly_y": belly_y,
        "box_count": sum(len(b["cubes"]) for b in bones),
        "bone_count": len(bones),
        "head_box_count": sum(
            len(b["cubes"]) for b in bones
            if b["name"] in (
                "neck", "head", "jaw", "tongue", "lid_l", "lid_r", "pupil_l", "pupil_r",
                "tusk_l", "tusk_r", "ear_l", "ear_l_outer", "ear_l_edge", "ear_l_low", "ear_r", "ear_r_outer", "ear_r_edge", "ear_r_low",
                "trunk_1", "trunk_2", "trunk_3", "trunk_4", "trunk_5", "trunk_6", "trunk_7",
            )
        ),
    }
    return bones, meta


# ---------------------------------------------------------------------------
# Stage 2 Plain Sculpt Palette
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "body_upper":    (124, 114, 105),
    "body_flank":    (114, 105,  97),
    "body_fold":     (108,  99,  91),
    "body_lower":    (102,  94,  87),
    "back_ridge":    (132, 121, 111),
    "belly":         ( 92,  85,  79),
    "neck":          (116, 107,  98),
    "neck_throat":   (100,  92,  85),
    "leg_upper":     (108,  99,  92),
    "leg_lower":     ( 98,  90,  84),
    "leg_crease":    ( 88,  81,  75),
    "foot":          ( 92,  84,  78),
    "toenail":       (196, 186, 168),
    "tail":          (102,  94,  86),
    "tail_tuft":     ( 50,  45,  41),

    "head_cranium":  (118, 109, 101),
    "head_crown":    (130, 119, 109),
    "head_forehead": (126, 116, 107),
    "head_brow":     (134, 123, 113),
    "head_cheek":    (112, 103,  95),
    "head_temple":   (104,  95,  88),
    "trunk_bridge":  (124, 114, 105),
    "tusk_sheath":   (118, 108,  99),
    "tusk_lip":      ( 90,  81,  74),
    "jaw":           (100,  91,  84),
    "jaw_lip":       ( 94,  84,  78),
    "mouth_dark":    ( 52,  34,  34),
    "tongue":        (158,  92,  92),

    "eye_socket":    ( 58,  52,  48),
    "eye_sclera":    ( 42,  36,  32),
    "eye_pupil":     ( 18,  16,  16),
    "eye_gleam":     (242, 240, 234),
    "eye_lid":       (108,  98,  90),

    "tusk_base":     (198, 184, 152),
    "tusk_ivory":    (228, 218, 194),
    "tusk_tip":      (240, 233, 216),

    "ear_root":      (108,  99,  91),
    "ear_mid":       (118, 108,  99),
    "ear_outer":     (126, 115, 105),
    "ear_rim":       (134, 122, 111),
    "ear_vein":      (138, 126, 114),

    "trunk_main":    (112, 103,  95),
    "trunk_front":   (120, 110, 101),
    "trunk_ring":    (128, 118, 108),
    "trunk_tip_lip": (118, 108,  99),
    "nostril_dark":  ( 36,  31,  29),
}


def measure_bounds(bones):
    mn = [1e9, 1e9, 1e9]
    mx = [-1e9, -1e9, -1e9]
    for b in bones:
        for c in b["cubes"]:
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            rot_deg = c.get("rotation")
            piv = c.get("pivot", [0.0, 0.0, 0.0])
            R = euler(rot_deg) if rot_deg else None
            for dx in (0.0, sx):
                for dy in (0.0, sy):
                    for dz in (0.0, sz):
                        px, py, pz = ox + dx, oy + dy, oz + dz
                        if R is not None:
                            tr = mat_vec(R, [px - piv[0], py - piv[1], pz - piv[2]])
                            px, py, pz = piv[0] + tr[0], piv[1] + tr[1], piv[2] + tr[2]
                        if px < mn[0]: mn[0] = px
                        if py < mn[1]: mn[1] = py
                        if pz < mn[2]: mn[2] = pz
                        if px > mx[0]: mx[0] = px
                        if py > mx[1]: mx[1] = py
                        if pz > mx[2]: mx[2] = pz
    return mn, mx


# ---------------------------------------------------------------------------
# Stage 3 Minecraft-First Wrinkled Savanna Hide Paint Engine (4 Variant Coats!)
# ---------------------------------------------------------------------------
def _h3(ix, iy, iz, seed=0):
    """Deterministic integer hash -> [0.0 .. 1.0]."""
    n = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 1597334677) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def _sm01(x):
    x = max(0.0, min(1.0, x))
    return x * x * (3.0 - 2.0 * x)


def _vnoise(x, y, z, cell=2.5, seed=0):
    """Smooth 3D value noise for organic savanna hide mottling without noisy static."""
    fx, fy, fz = x / cell, y / cell, z / cell
    ix, iy, iz = math.floor(fx), math.floor(fy), math.floor(fz)
    ux, uy, uz = fx - ix, fy - iy, fz - iz
    ux = ux * ux * (3.0 - 2.0 * ux)
    uy = uy * uy * (3.0 - 2.0 * uy)
    uz = uz * uz * (3.0 - 2.0 * uz)
    c000 = _h3(ix,     iy,     iz,     seed)
    c100 = _h3(ix + 1, iy,     iz,     seed)
    c010 = _h3(ix,     iy + 1, iz,     seed)
    c110 = _h3(ix + 1, iy + 1, iz,     seed)
    c001 = _h3(ix,     iy,     iz + 1, seed)
    c101 = _h3(ix + 1, iy,     iz + 1, seed)
    c011 = _h3(ix,     iy + 1, iz + 1, seed)
    c111 = _h3(ix + 1, iy + 1, iz + 1, seed)
    x00 = c000 + (c100 - c000) * ux
    x10 = c010 + (c110 - c010) * ux
    x01 = c001 + (c101 - c001) * ux
    x11 = c011 + (c111 - c011) * ux
    y0 = x00 + (x10 - x00) * uy
    y1 = x01 + (x11 - x01) * uy
    return y0 + (y1 - y0) * uz


COAT_PALETTES = {
    # Sampled directly from user's inspiration turnaround sheets: warm dusty savanna umber-taupe!
    "bull": {
        "base":      (103,  89,  80),   # classic warm savanna grey-taupe hide
        "sun":       (132, 114, 102),   # sun-dusted back, crown & brow highlight
        "shadow":    ( 74,  63,  57),   # deep belly, inner leg & wrinkle shadow
        "dust":      (124, 103,  89),   # subtle earthy red-ochre savanna dust patches
        "ear_in":    ( 95,  79,  71),   # softer warm inner ear concavity
        "ear_vein":  (129, 110,  97),   # pale radiating cartilage/vein ridges
        "tusk_root": (132, 104, 68),
        "tusk_mid":  (203, 184, 146),
        "tusk_tip":  (216, 200, 166),
        "tusk_stain": (104, 78, 50),
        "wrinkle":   1.00,
        "fuzz":      0.00,
        "elder":     0.00,
        "seed":      101,
    },
    "cow": {
        "base":      (108,  93,  83),   # slightly warmer golden-taupe matriarch coat
        "sun":       (136, 117, 104),
        "shadow":    ( 78,  66,  59),
        "dust":      (132, 109,  92),
        "ear_in":    (102,  84,  75),
        "ear_vein":  (134, 114, 100),
        "tusk_root": (140, 113, 78),
        "tusk_mid":  (208, 190, 154),
        "tusk_tip":  (220, 205, 173),
        "tusk_stain": (112, 86, 57),
        "wrinkle":   0.86,              # slightly finer/smoother hide creases
        "fuzz":      0.00,
        "elder":     0.00,
        "seed":      207,
    },
    "calf": {
        "base":      ( 99,  87,  80),   # soft velvety slate-taupe calf hide
        "sun":       (124, 107,  97),
        "shadow":    ( 72,  62,  57),
        "dust":      (118,  92,  76),   # subtle warm rust-brown baby down fuzz along crown & spine!
        "ear_in":    (112,  88,  80),   # subtle warm rosy inner baby ear tint
        "ear_vein":  (128, 109,  98),
        "tusk_root": (140, 113, 78),
        "tusk_mid":  (208, 190, 154),
        "tusk_tip":  (220, 205, 173),
        "tusk_stain": (112, 86, 57),
        "wrinkle":   0.62,              # softer, plumper baby skin
        "fuzz":      1.00,
        "elder":     0.00,
        "seed":      313,
    },
    "tusker": {
        "base":      ( 96,  85,  79),   # weathered ancient ash-slate hide
        "sun":       (134, 122, 114),   # silvered/weathered pale crown, brow & spine crest!
        "shadow":    ( 66,  57,  52),   # deep craggy elder fissures
        "dust":      (130,  96,  78),   # richer Kenyan red-earth savanna dust patina
        "ear_in":    ( 92,  77,  71),
        "ear_vein":  (132, 117, 108),
        "tusk_root": (112, 86, 54),
        "tusk_mid":  (190, 168, 126),
        "tusk_tip":  (208, 189, 150),
        "tusk_stain": (86, 63, 40),
        "wrinkle":   1.28,              # bold deep elder hide cracks & folds
        "fuzz":      0.00,
        "elder":     1.00,              # pale pink-grey elder depigmentation spots on ear rims & trunk base!
        "seed":      419,
    },
}


def make_elephant_painter(variant, meta):
    """Returns a world-space Minecraft pixel-art painter for the given elephant variant."""
    pal = COAT_PALETTES[variant]
    S = VARIANTS[variant]["scale"] * MODEL_SCALE
    hs = VARIANTS[variant]["head_s"] * S
    hp = meta["head_pivot"]
    sh_y = meta["shoulder_y"]
    bel_y = meta["belly_y"]
    sd = pal["seed"]
    wk = pal["wrinkle"]

    def _clamp(col):
        return (
            max(0, min(255, int(round(col[0])))),
            max(0, min(255, int(round(col[1])))),
            max(0, min(255, int(round(col[2])))),
            255,
        )

    def painter(c, face, x, y, z):
        part = c.get("_part", "body_flank")
        # Scale world coords into normalized bull-px space so noise & wrinkle frequency stays
        # consistent across Bull, Cow, Calf & Old Tusker!
        nx, ny, nz = x / max(S, 0.2), y / max(S, 0.2), z / max(S, 0.2)
        h_frac = max(0.0, min(1.0, ny / 80.0))

        # --- Special non-hide materials (eyes, mouth, tusks, toenails, tail tuft) ---
        if part == "eye_socket":
            n = _vnoise(nx, ny, nz, 2.0, sd + 1)
            return _clamp(shade((46, 38, 34), 0.88 + 0.22 * n))
        if part == "eye_sclera":
            return (34, 27, 23, 255)
        if part == "eye_pupil":
            # Glossy deep obsidian-espresso eye with subtle rich lower warm iris sheen
            iy = (y - (hp[1] - 1.6 * hs)) / max(1.25 * hs, 0.2)
            col = (14, 12, 12) if iy > -0.35 else (34, 24, 18)
            return _clamp(col)
        if part == "eye_gleam":
            return (248, 246, 240, 255)
        if part == "mouth_dark":
            return (46, 28, 28, 255)
        if part == "tongue":
            n = _vnoise(nx, ny, nz, 1.8, sd + 2)
            groove = 0.90 if abs(nx) < 0.7 else 1.0
            return _clamp(shade((166, 94, 94), (0.92 + 0.16 * n) * groove))
        if part == "nostril_dark":
            return (28, 23, 21, 255)

        if part in ("tusk_base", "tusk_ivory", "tusk_tip"):
            # Old ivory, not white (the user, 2026-12-23). Everything runs along the tusk, never round it: rings would break its smooth line.
            path = meta["tusk_path"][1 if x > 0 else -1]
            at, middle = min(path, key=lambda k: vlen(vsub(k[1], (x, y, z))))
            i = [k[0] for k in path].index(at)
            along = unit(vsub(path[min(len(path) - 1, i + 1)][1], path[max(0, i - 1)][1]))
            off = vsub((x, y, z), middle)
            at = max(0.0, min(1.0, at + sum(p * q for p, q in zip(off, along)) / meta["tusk_run"]))
            across = unit(cross(along, (1.0, 0.0, 0.0)))
            turn = math.atan2(off[0], sum(p * q for p, q in zip(off, across)))
            rx, ry = 2.6 * math.cos(turn) + (20.0 if x > 0 else 0.0), 2.6 * math.sin(turn)      # (round the tusk without a seam)
            run = at * meta["tusk_run"] / max(hs, 0.2)

            col = mix(mix(pal["tusk_root"], pal["tusk_mid"], _sm01(at / 0.42)), pal["tusk_tip"], _sm01((at - 0.5) / 0.5))
            grain = _vnoise(rx * 2.4, ry * 2.4, run * 0.16, 1.5, sd + 3)                       # long pale and dark streaks
            col = shade(col, 0.90 + 0.17 * grain)
            stain = _vnoise(rx, ry, run * 0.42, 2.2, sd + 31)                                  # sap and earth: most at the lip, some all along
            col = mix(col, pal["tusk_stain"], max(0.0, min(0.62, (stain - 0.60 + 0.42 * (1.0 - at) ** 2.2) * 1.5)))
            for k in range(7):                                 # a few long hairline cracks, each at its own side and stretch of the tusk
                h = [_h3(k, 5 if x > 0 else 9, j, sd + 47) for j in range(3)]
                start, far = 0.08 + 0.52 * h[1], 0.10 + 0.20 * h[2]
                if start < at < start + far:
                    away = (turn - 2.0 * math.pi * h[0] - 0.5 * (at - start) + math.pi) % (2.0 * math.pi) - math.pi
                    if abs(away) * vlen(off) < 0.27:
                        col = mix(col, pal["tusk_stain"], 0.45 * min(1.0, min(at - start, start + far - at) / 0.03))
            rub = _sm01((at - 0.70) / 0.22) * _vnoise(rx * 1.4, ry * 1.4, run * 0.35, 1.6, sd + 59)   # the point: scuffed by bark and soil
            return _clamp(mix(col, pal["tusk_stain"], 0.38 * rub))

        if part == "toenail":
            # Pale warm bone/ivory toenails with darker cuticle shadow at upper rim!
            ny_nail = max(0.0, min(1.0, ny / 2.55))
            cuticle = 0.76 + 0.24 * min(1.0, (1.0 - ny_nail) * 2.2 + 0.35)
            n = _vnoise(nx, ny, nz, 1.5, sd + 4)
            base = mix((186, 174, 152), (218, 208, 186), 1.0 - ny_nail * 0.6)
            return _clamp(shade(base, cuticle * (0.94 + 0.12 * n)))

        if part == "tail_tuft":
            # Coarse vertical-streaked umber-charcoal savanna fly-swatter bristles!
            streak = _vnoise(nx * 2.5, ny * 0.35, nz * 2.5, 1.3, sd + 5)
            col = mix((34, 29, 26), (66, 56, 48), streak)
            return _clamp(col)

        # --- Main Weathered Savanna Hide (Coherent 3D Macro Mottling + Anatomical Wrinkles!) ---
        # Macro patchy savanna hide variation (2-4 px blocky Minecraft texture patches)
        m_big = _vnoise(nx, ny, nz, 6.5, sd + 10)
        m_med = _vnoise(nx, ny, nz, 2.8, sd + 11)
        # Subtle crisp Minecraft pixel-grid step (quantized 1-px micro texture!)
        m_pix = _h3(int(math.floor(nx)), int(math.floor(ny)), int(math.floor(nz)), sd + 12)

        # Base vertical sun-to-belly tone ramp
        top_bias = 0.20 if face == "up" else (-0.18 if face == "down" else 0.0)
        sun_t = max(0.0, min(1.0, (h_frac - 0.35) * 1.45 + top_bias))
        col = mix(pal["shadow"], pal["base"], min(1.0, h_frac * 1.35 + 0.22))
        col = mix(col, pal["sun"], sun_t * 0.58)

        # Savanna dust mottling (subtle warm red-ochre dusty patches on back, shoulders & flanks!)
        dust_mask = max(0.0, (m_big - 0.54) * 2.2) * (0.45 + 0.55 * h_frac)
        col = mix(col, pal["dust"], min(0.45, dust_mask * 0.55))

        # Baby Calf downy rust-brown fuzz on crown dome, forehead & spine!
        if pal["fuzz"] > 0.0 and (part in ("head_crown", "back_ridge", "head_forehead", "ear_rim") or face == "up"):
            if m_pix > 0.62 and h_frac > 0.62:
                col = mix(col, pal["dust"], 0.42 * pal["fuzz"])

        # --- Part-Specific Anatomical Wrinkles & Shading ---
        wrinkle_k = 1.0

        if part in ("trunk_main", "trunk_front", "trunk_ring", "trunk_tip_lip", "trunk_bridge"):
            # Crisp rhythmic HORIZONTAL accordion wrinkle rings down the entire 7-segment trunk!
            # Phase follows distance down from brow bridge so rings wrap cleanly around every segment!
            t_dist = math.hypot((hp[1] - y) / max(hs, 0.2), ((hp[2] - 12.0 * hs) - z) / max(hs, 0.2))
            ring_wave = math.sin(t_dist * 2.35 + m_med * 0.9)
            if part == "trunk_ring":
                # Raised collar band catches sunlit highlight on top edge, dark crease underneath
                wrinkle_k = 1.07 + 0.08 * ring_wave * wk
            else:
                # Deep horizontal skin fold crease every ~2.7 px
                crease = -0.17 * wk if ring_wave < -0.58 else (0.06 * wk if ring_wave > 0.55 else 0.0)
                wrinkle_k = 1.0 + crease
            if part == "trunk_tip_lip":
                col = shade(col, 0.90)
            # Rare Old Tusker: subtle pale mottled speckle near upper trunk base
            if pal["elder"] > 0.0 and t_dist < 14.0 and m_med > 0.72:
                col = mix(col, (162, 142, 134), 0.38)

        elif part in ("ear_root", "ear_mid", "ear_outer", "ear_rim", "ear_vein"):
            # Thin Africa-shaped ears: warm concave inner shadow, radiating pale veins, weathered rim!
            if part == "ear_vein":
                col = mix(col, pal["ear_vein"], 0.62)
                wrinkle_k = 1.06
            elif part == "ear_rim":
                col = mix(col, pal["sun"], 0.26)
                # Subtle worn edge & Old Tusker authentic pale pink-grey ear-margin freckles!
                if pal["elder"] > 0.0 and ny < 66.0 and m_med > 0.64:
                    col = mix(col, (176, 150, 142), 0.48)
            elif part == "ear_root":
                col = mix(col, pal["shadow"], 0.25)
            else:
                # Radiating subtle vein streaks fanning outward from ear root!
                dx_e = abs(nx) - 12.0
                dy_e = ny - (hp[1] / max(S, 0.2) + 5.0)
                ang = math.atan2(dy_e, max(dx_e, 1.0))
                rad_v = math.sin(ang * 14.0 + m_med * 1.4)
                if face == "north":  # front concave face of ear
                    col = mix(col, pal["ear_in"], 0.42)
                    if rad_v > 0.68:
                        col = mix(col, pal["ear_vein"], 0.32)
                else:  # sunlit back of ear
                    if rad_v < -0.65:
                        wrinkle_k = 0.92

        elif part in ("head_crown", "head_forehead", "head_brow", "head_cranium", "head_cheek", "head_temple", "tusk_sheath", "tusk_lip", "jaw", "jaw_lip", "eye_lid"):
            # Sculpted facial hide: curved brow creases, dusty forehead crown, deep cheek folds!
            if part in ("head_crown", "head_forehead", "head_brow"):
                col = mix(col, pal["sun"], 0.28)
                # Subtle arched brow wrinkle creases
                brow_w = math.sin((ny - 58.0) * 1.6 + abs(nx) * 0.22 + m_med * 1.2)
                if brow_w < -0.68:
                    wrinkle_k = 1.0 - 0.13 * wk
            elif part in ("head_temple", "jaw", "jaw_lip"):
                col = mix(col, pal["shadow"], 0.28)
            elif part == "tusk_lip":
                col = shade(pal["shadow"], 0.82)
            elif part == "eye_lid":
                col = mix(pal["base"], pal["shadow"], 0.30)
            # Rare Old Tusker: subtle silvered weathered brow & crown patina!
            if pal["elder"] > 0.0 and part in ("head_crown", "head_brow") and m_big > 0.52:
                col = mix(col, (148, 138, 130), 0.34)

        elif part in ("leg_upper", "leg_lower", "leg_crease", "foot"):
            # Natural patchy hide + localized joint wrinkle folds ONLY around knee/wrist & ankle (no uniform zebra rings!)
            if part == "leg_crease":
                col = mix(col, pal["shadow"], 0.34)
                wrinkle_k = 0.91
            else:
                # Subtle broken horizontal skin folds localized near knee (~26 px) and ankle (~7 px)
                near_knee = math.exp(-((ny - 26.5) ** 2) / 14.0)
                near_ankle = math.exp(-((ny - 7.5) ** 2) / 10.0)
                fold_zone = max(near_knee, near_ankle)
                if fold_zone > 0.25:
                    w_leg = math.sin(ny * 1.9 + m_big * 4.5 + m_med * 2.2)
                    if w_leg < -0.55:
                        wrinkle_k = 1.0 - 0.16 * wk * fold_zone
            # Organic patchy leather grain on legs
            if m_big > 0.62:
                col = mix(col, pal["dust"], 0.22)
            # Earthy lower-foot dust patina near ground
            if ny < 13.0:
                foot_t = max(0.0, (13.0 - ny) / 13.0)
                col = mix(col, shade(pal["shadow"], 0.88), foot_t * 0.40)

        else:
            # Main torso, shoulders, croup & neck: organic mottled savanna leather patches +
            # irregular warped hide fissures (domain-warped noise so there is ZERO waffle/plaid grid!)
            wx = nx + (m_big - 0.5) * 9.0
            wy = ny + (m_med - 0.5) * 6.5
            wz = nz + (m_big - 0.5) * 10.0
            crack = _vnoise(wx * 0.75, wy * 0.55, wz * 1.35, 3.6, sd + 21)
            patch = _vnoise(nx * 0.65, ny * 0.65, nz * 0.65, 5.2, sd + 22)
            # Organic darker leather-fold pockets & subtle shoulder/hip drape creases (broken, non-periodic!)
            if crack < 0.27:
                wrinkle_k = 1.0 - 0.14 * wk
            elif crack > 0.76:
                wrinkle_k = 1.0 + 0.06 * wk
            # Rich warm/cool mottled hide patches (matches Image 1 & 2's organic pixelated savanna skin!)
            if patch > 0.58:
                col = mix(col, pal["sun"], 0.24)
            elif patch < 0.36:
                col = mix(col, pal["shadow"], 0.22)
            if part == "back_ridge":
                col = mix(col, pal["sun"], 0.28)
                if pal["elder"] > 0.0 and m_big > 0.45:
                    col = mix(col, (152, 142, 134), 0.30)
            elif part in ("belly", "neck_throat"):
                col = mix(col, pal["shadow"], 0.42)
            elif part == "tail":
                col = mix(col, pal["shadow"], 0.20)

        # Apply crisp Minecraft 1-pixel texture contrast + wrinkle depth (keeps every voxel readable!)
        pix_k = 0.92 + 0.16 * (0.55 * m_med + 0.45 * m_pix)
        return _clamp(shade(col, pix_k * wrinkle_k))

    return painter


def paint_elephant(variant=None, look=None):
    """Builds and paints the chosen elephant variant, returning (bones, rows, tw, th, meta)."""
    vname = variant or VARIANT
    lmode = look or WORKSHOP_LOOK
    bones, meta = build_elephant(vname)
    if lmode == "plain":
        def painter(c, face, x, y, z):
            rgb = PLAIN_COLORS.get(c.get("_part", "body_flank"), (116, 107, 98))
            return (rgb[0], rgb[1], rgb[2], 255)
    else:
        painter = make_elephant_painter(vname, meta)
    pbones, rows, tw, th = paint_faces(bones, TEXELS, painter, world_coords=True)
    return pbones, rows, tw, th, meta


def workshop_look():
    pbones, rows, tw, th, _ = paint_elephant(VARIANT, WORKSHOP_LOOK)
    return pbones, png(rows), tw, th


def build_body_plan(raw_bones, meta, model_name="african_elephant"):
    """Build body_plans/<model_name>.json for Adult (`african_elephant`) or Baby Calf (`african_elephant_calf`)."""
    is_calf = model_name == "african_elephant_calf"
    bone_map = {b["name"]: b["name"] for b in raw_bones}
    switches = [
        ["idle", "walk"], ["walk", "idle"],
        ["walk", "charge"], ["charge", "walk"],
        ["idle", "charge"], ["charge", "idle"],
        ["idle", "ear_fan"], ["ear_fan", "idle"],
        ["idle", "mood_alert"], ["mood_alert", "idle"],
        ["mood_alert", "trumpet"], ["trumpet", "mood_alert"],
        ["mood_alert", "threat_flare"], ["threat_flare", "mood_alert"],
        ["mood_alert", "charge"], ["threat_flare", "charge"],
        ["idle", "trumpet"], ["trumpet", "idle"],
        ["idle", "threat_flare"], ["threat_flare", "idle"],
        ["idle", "feed_ground"], ["feed_ground", "idle"],
        ["idle", "browse_high"], ["browse_high", "idle"],
        ["idle", "drink"], ["drink", "idle"],
        ["idle", "dust_bath"], ["dust_bath", "idle"],
        ["idle", "tusk_gore"], ["tusk_gore", "idle"],
        ["charge", "tusk_gore"], ["tusk_gore", "charge"],
        ["idle", "tree_shove"], ["tree_shove", "idle"],
        ["idle", "rest_down"], ["rest_down", "rest"],
        ["rest", "rest_up"], ["rest_up", "idle"],
        ["idle", "death"], ["rest", "death_down"], ["rest_down", "death_down"],
        ["walk", "step_up_1000"], ["step_up_1000", "walk"],
        ["idle", "step_up_1000"], ["step_up_1000", "idle"],
        ["walk", "step_down_1000"], ["step_down_1000", "walk"],
        ["idle", "step_down_1000"], ["step_down_1000", "idle"],
    ]
    return {
        "model": model_name,
        "about": (
            "African Savanna Elephant Baby Calf body plan (~2.02b shoulder height at scale 1.0, exact calf-scaled translations & 1-block moves)."
            if is_calf else
            "African Savanna Elephant (Loxodonta africana) body plan (Upright Four Legs family): "
            "Colossal ~4.80b shoulder height Bull at scale 1.0 (16 px = 1 block). Shared 40-bone rig across "
            "Bull (african_elephant), Cow/Matriarch (african_elephant_cow), and Rare Old Tusker (african_elephant_tusker)."
        ),
        "family": "upright_four_legs",
        "root": "root",
        "forebody": "chest",
        "head": {
            "bone": "head",
            "jaws": ["jaw"],
        },
        "chain": ["head", "neck", "chest", "body", "hips", "tail_1", "tail_2", "tail_3"],
        "legs": {
            "l1": ["leg_fl_1", "leg_fl_2", "leg_fl_foot"],
            "r1": ["leg_fr_1", "leg_fr_2", "leg_fr_foot"],
            "l2": ["leg_bl_1", "leg_bl_2", "leg_bl_foot"],
            "r2": ["leg_br_1", "leg_br_2", "leg_br_foot"],
        },
        "gaits": {
            "about": "Two authentic African Elephant gaits: heavy 4-beat lateral amble (walk) and ear-flared pounding charge (charge).",
            "order": ["walk", "charge"],
            "walk":   {"min": 0.45, "max": 1.85},
            "charge": {"from": 26.0 if is_calf else 44.0, "min": 0.55, "max": 1.75},
        },
        "postures": {
            "standing": {"hold": "idle"},
            "lying": {
                "hold": "rest",
                "down": "rest_down",
                "up": ["rest_up"],
            },
        },
        "bones": bone_map,
        "checks": {
            "about": f"Offline checks for tools/clip_check.py ({model_name} scale 1.0: 1 px = 0.0625 blocks).",
            "px": 0.0625,
            "blend": 8,
            "feet_parts": ["foot"],
            "feet_free": [
                "walk", "charge", "threat_flare", "tusk_gore",
                "rest_down", "rest", "rest_up", "death", "death_down",
                "step_up_1000", "step_down_1000",
            ],
            "tuck_ok": [
                "rest_down", "rest", "rest_up", "death", "death_down",
                "step_up_1000", "step_down_1000",
            ],
            "feet_up_ok": {
                "death": "*",
                "death_down": "*",
                "rest": "*",
                "rest_down": "*",
                "rest_up": "*",
                "threat_flare": ["r1"],
                "tusk_gore": ["l1"],
            },
            "body_bones": ["hips", "body", "chest"],
            "walks": meta["walks"],
            "switches": switches,
        },
        "verify": {
            "models": [] if is_calf else ["african_elephant_cow", "african_elephant_tusker"],
        },
    }


def export_anims_only():
    """Fast re-export of Adult & Calf animations, carcass, body plans & BlockMoves (skips repainting 4 PNG atlases)."""
    import african_elephant_anims
    import body_plan
    import ear_kit

    for vname, stem, sc, lsc in (
        ("bull", "african_elephant",      1.00, 1.00),
        ("calf", "african_elephant_calf", 0.42, 0.545),
    ):
        raw, _ = build_elephant(vname)
        all_clips, anim_meta = african_elephant_anims.build_clips(raw, scale=sc, lid_scale=lsc)
        ear_kit.clips(stem if vname == "calf" else "all", all_clips)               # the ears' own weight, slaps and lag
        write_assets({
            f"animations/entity/{stem}.animation.json": animations(all_clips),
            f"animations/entity/{stem}_carcass.animation.json": animations(
                african_elephant_anims.carcass_clip(all_clips)
            ),
        }, mod="savanna", faces=True)

        plan = build_body_plan(raw, anim_meta, model_name=stem)
        body_plan.write_plan(stem, plan)

        move_specs = [
            {"name": "up", "clip": lambda s: "step_up_1000", "ahead_px": anim_meta["step_up_ahead"],
             "starts_afloat": False, "ends_afloat": False, "goes_down": False, "end_level": 1, "wades": False},
            {"name": "down", "clip": lambda s: "step_down_1000", "ahead_px": anim_meta["step_down_ahead"],
             "starts_afloat": False, "ends_afloat": False, "goes_down": True, "end_level": -1, "wades": False},
        ]
        write_block_moves(
            stem,
            block_moves(all_clips, [1.0], lambda s: 16.0 / s, move_specs, lead=6, rest=4),
            "tools/african_elephant_models.py game",
        )
        print(f"Exported {len(all_clips)} {stem} clips + carcass + body_plan + block_moves.")


def export_game():
    """Export all 4 geos, 4 painted PNG textures, 20 clips, carcass, body plan & 1-block moves."""
    files = {}
    summary = []
    for vname, stem, bounds in (
        ("bull",   "african_elephant",        (10.4, 5.6, [0.0, 2.8, 0.0])),
        ("cow",    "african_elephant_cow",    (8.0, 5.0, [0.0, 2.5, 0.0])),
        ("calf",   "african_elephant_calf",   (3.6, 2.6, [0.0, 1.3, 0.0])),
        ("tusker", "african_elephant_tusker", (15.4, 5.9, [0.0, 2.95, 0.0])),
    ):
        raw, meta_v = build_elephant(vname)
        assert len(face_clashes(raw)) == 0, f"Face clashes on {vname}!"
        pbones, rows, tw, th = paint_faces(raw, TEXELS, make_elephant_painter(vname, meta_v), world_coords=True)
        files[f"geo/entity/{stem}.geo.json"] = geo(stem, pbones, tw, th, bounds)
        files[f"textures/entity/{stem}.png"] = png(rows)
        summary.append(f"{stem}: {meta_v['box_count']} boxes ({tw}x{th})")

    write_assets(files, mod="savanna", faces=True)
    export_anims_only()
    print(f"Full African Savanna Elephant package: {' | '.join(summary)}")


def main():
    if "anims" in sys.argv[1:]:
        export_anims_only()
        return
    if "game" in sys.argv[1:]:
        export_game()
        return
    for v in ("bull", "cow", "calf", "tusker"):
        bones, meta = build_elephant(v)
        clashes = face_clashes(bones)
        mn, mx = measure_bounds(bones)
        w_b = (mx[0] - mn[0]) / 16.0
        h_b = (mx[1] - mn[1]) / 16.0
        l_b = (mx[2] - mn[2]) / 16.0
        print(
            f"[{v:6s}] {meta['title']:22s} | bones={meta['bone_count']:2d} "
            f"| boxes={meta['box_count']:3d} (head={meta['head_box_count']:3d}) "
            f"| clashes={len(clashes)} | minY={mn[1]:.3f} "
            f"| W={w_b:.2f}b H={h_b:.2f}b L={l_b:.2f}b | shoulder={meta['shoulder_y']/16:.2f}b"
        )
        if clashes:
            for cl in clashes[:6]:
                print("   CLASH:", cl)


if __name__ == "__main__":
    main()
