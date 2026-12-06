"""African Savanna Elephant (Loxodonta africana) — Model & Workshop Builder (tools/african_elephant_models.py).

Savanna titan (antcolonies:african_elephant, savanna, 'upright_four_legs' family).
Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 real block, px = 0.0625 b/px):
  - Adult Bull (`bull` / african_elephant.geo.json):
      * Shoulder height:   ~4.80 blocks (~76.8 px, towering ~2.67x Steve's 1.80b!)
      * Ear-crest apex:    ~5.25 blocks (~84.0 px)
      * Belly clearance:   ~1.92 blocks (~30.8 px — Steve nearly fits under the belly!)
      * Barrel width:      ~2.48 blocks (~39.6 px)
      * Ear span (rest):   ~5.00+ blocks (~80+ px; flares past 5.5b!)
      * Total length:      ~7.30 blocks (~117 px, tusk tip to tail tuft)
  - Adult Cow / Matriarch (`cow` / african_elephant_cow.geo.json):
      * ~89% sleeker matriarch build (~4.28b shoulder), more angular sloped forehead ridge,
        slenderer straighter-curved tusks, slightly narrower shoulders.
  - Baby Calf (`calf` / african_elephant_calf.geo.json):
      * ~1.90b shoulder height (~30.4 px, eye-to-eye with 1.80b Steve!), rounder domed baby
        cranium, proportionally larger floppy Africa-shaped ears, shorter stubby 7-seg trunk,
        no tusks, stocky adorable legs.
  - Rare Old Tusker (`tusker` / african_elephant_tusker.geo.json):
      * Colossal elder bull (~5.00b shoulder), sweeping ground-grazing Super-Tusker ivory arcs,
        weathered notched ear margins, heavier brow & slightly deeper temporal hollows.

All four variants share the EXACT same 44-bone rig so every animation clip plays seamlessly across
Bull, Cow, Calf, and Old Tusker.

Stage 1 (v1): Head & Face Sculpt Focus (Hybrid Sculpted Voxel) + full-body scale silhouette context.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, paint_faces, png, geo, animations, write_assets,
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
WORKSHOP_LOOK = "plain"  # "plain" (Stage 1 clay/color-coded) | "clay"
VARIANT       = "bull"   # "bull" | "cow" | "calf" | "tusker"

TEXELS = 1.0

WORKSHOP_SHAPE = [
    ("CROWN_DOME",  "African crown dome",      0.85, 1.20, 0.02),
    ("BROW_WIDTH",  "Brow & cheek width",      0.86, 1.16, 0.02),
    ("CHEEK_DEPTH", "Tusk sheath & cheek",     0.85, 1.18, 0.02),
    ("TRUNK_LEN",   "Trunk length",            0.85, 1.15, 0.02),
    ("EAR_SIZE",    "Africa ear size",         0.85, 1.18, 0.02),
    ("TUSK_SCALE",  "Tusk size",               0.75, 1.35, 0.05),
]

WORKSHOP_PARTS = {
    "cranium":    ["neck", "head", "lid_l", "lid_r", "pupil_l", "pupil_r"],
    "jaw":        ["jaw", "tongue"],
    "trunk":      ["trunk_1", "trunk_2", "trunk_3", "trunk_4", "trunk_5", "trunk_6", "trunk_7"],
    "tusks":      ["tusk_l", "tusk_r"],
    "ears":       ["ear_l", "ear_l_outer", "ear_r", "ear_r_outer"],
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
        "forehead_angle": 0.0,   # smooth rounded bull forehead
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
    },
    "cow": {
        "title": "Adult Cow (Matriarch)",
        "scale": 0.89,
        "head_s": 0.96,
        "crown_h": 0.94,
        "brow_w": 0.93,
        "forehead_angle": 5.5,   # slightly more angular feminine African cow forehead
        "ear_s": 1.02,
        "ear_notch": False,
        "trunk_s": 0.98,
        "has_tusks": True,
        "tusk_len": 0.72,
        "tusk_girth": 0.70,
        "tusk_droop": -2.0,
        "body_w": 0.94,
        "body_l": 0.98,
        "leg_h": 1.00,
    },
    "calf": {
        "title": "Baby Calf",
        "scale": 0.42,
        "head_s": 1.24,          # big cute baby head relative to body!
        "crown_h": 1.14,         # rounder high-domed baby cranium
        "brow_w": 0.96,
        "forehead_angle": -4.0,  # softer baby profile
        "ear_s": 1.18,           # proportionally huge adorable ears
        "ear_notch": False,
        "trunk_s": 0.78,         # shorter stubby baby trunk
        "has_tusks": False,
        "tusk_len": 0.0,
        "tusk_girth": 0.0,
        "tusk_droop": 0.0,
        "body_w": 1.06,          # compact chubby baby barrel
        "body_l": 0.90,
        "leg_h": 0.96,
    },
    "tusker": {
        "title": "Rare Old Tusker",
        "scale": 1.04,
        "head_s": 1.03,
        "crown_h": 1.04,
        "brow_w": 1.06,          # heavier elder brow & cheekbones
        "forehead_angle": -1.5,
        "ear_s": 1.05,
        "ear_notch": True,       # weathered battle/brush notches in outer ear rim!
        "trunk_s": 1.02,
        "has_tusks": True,
        "tusk_len": 1.68,        # colossal sweeping Super-Tusker ivory arcs!
        "tusk_girth": 1.24,
        "tusk_droop": -2.5,      # majestic low swoop hovering ~0.6b above grass, curving proudly up!
        "body_w": 1.03,
        "body_l": 1.01,
        "leg_h": 1.00,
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


def _seg_box(pa, pb, hw, hd, part, up_hint=(0.0, 1.0, 0.0), pad_start=0.0, pad_end=0.0):
    """Creates a clean rotated box bridging 3D point pa -> pb with half-width hw and half-depth hd."""
    d = vsub(pb, pa)
    L = vlen(d)
    if L < 1e-4:
        return None
    z_ax = unit(d)  # local +Z runs pa -> pb
    uh = up_hint
    if abs(z_ax[0] * uh[0] + z_ax[1] * uh[1] + z_ax[2] * uh[2]) > 0.95:
        uh = (1.0, 0.0, 0.0)
    x_ax = unit(cross(uh, z_ax))
    y_ax = unit(cross(z_ax, x_ax))
    mid = [(pa[k] + pb[k]) * 0.5 for k in range(3)]
    # Shift midpoint if pad_start != pad_end
    shift = (pad_end - pad_start) * 0.5
    mid = [mid[k] + z_ax[k] * shift for k in range(3)]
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
# Build African Elephant Model (Stage 1: Sculpted Head & Face + Body Context)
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

    # --- Key World Heights (Bull S=1.0: shoulder=76.8 px = 4.80b, belly=30.8 px = 1.92b) ---
    belly_y    = 30.8 * leg_h
    shoulder_y = 76.8 * S
    saddle_y   = 73.4 * S   # iconic African savanna concave back dip!
    croup_y    = 75.2 * S   # rounded pelvic crest slightly lower than shoulder hump
    rump_y     = 64.0 * S

    # --- Torso Z Landmarks (-Z forward) ---
    chest_z0 = -28.0 * body_l
    shld_z   = -17.5 * body_l
    mid_z    =   4.0 * body_l
    hip_z    =  20.5 * body_l
    rump_z1  =  33.0 * body_l

    chest_hw = 18.8 * body_w
    barrel_hw = 19.8 * body_w
    hip_hw   = 18.4 * body_w

    # =========================================================================
    # 1. TORSO & PILLAR LEGS (Clean Stage 1 Silhouette Context)
    # =========================================================================
    body_piv = [0.0, belly_y + 22.0 * S, mid_z]
    body_cubes = [
        # Main mid-belly barrel (concave saddle top -> rounded flanks -> deep belly)
        _c(-barrel_hw * 0.72, barrel_hw * 0.72, saddle_y - 3.8 * S, saddle_y, -10.5 * body_l, 15.5 * body_l, "back_ridge"),
        _c(-barrel_hw * 0.90, barrel_hw * 0.90, saddle_y - 9.8 * S, saddle_y - 2.6 * S, -11.0 * body_l, 16.0 * body_l, "body_upper"),
        _c(-barrel_hw,        barrel_hw,        belly_y + 9.0 * S,  saddle_y - 8.5 * S, -11.4 * body_l, 16.2 * body_l, "body_flank"),
        _c(-barrel_hw * 0.89, barrel_hw * 0.89, belly_y + 2.4 * S,  belly_y + 10.2 * S, -10.8 * body_l, 15.4 * body_l, "body_lower"),
        _c(-barrel_hw * 0.68, barrel_hw * 0.68, belly_y,            belly_y + 3.4 * S,  -9.8 * body_l,  14.2 * body_l, "belly"),
    ]

    chest_piv = [0.0, belly_y + 24.0 * S, -11.0 * body_l]
    chest_cubes = [
        # Tall iconic African shoulder hump / withers!
        _c(-chest_hw * 0.64, chest_hw * 0.64, shoulder_y - 5.2 * S, shoulder_y, -23.5 * body_l, -8.5 * body_l,
           "back_ridge", rot_deg=[-5.0, 0.0, 0.0], piv=[0.0, shoulder_y - 2.0 * S, -16.0 * body_l]),
        _c(-chest_hw * 0.86, chest_hw * 0.86, shoulder_y - 11.5 * S, shoulder_y - 3.6 * S, -25.2 * body_l, -9.2 * body_l, "body_upper"),
        _c(-chest_hw,        chest_hw,        belly_y + 9.5 * S,    shoulder_y - 9.8 * S, -26.4 * body_l, -9.5 * body_l, "body_flank"),
        _c(-chest_hw * 0.88, chest_hw * 0.88, belly_y + 3.2 * S,    belly_y + 11.0 * S,   -25.8 * body_l, -9.6 * body_l, "body_lower"),
        _c(-chest_hw * 0.68, chest_hw * 0.68, belly_y + 1.2 * S,    belly_y + 4.4 * S,    -24.0 * body_l, -9.0 * body_l, "belly"),
        # Rounded chest brisket prow sloping up into thick muscular neck
        _c(-chest_hw * 0.80, chest_hw * 0.80, belly_y + 6.5 * S,    shoulder_y - 11.0 * S, chest_z0 - 1.2 * body_l, -23.0 * body_l,
           "body_lower", rot_deg=[-11.0, 0.0, 0.0], piv=[0.0, belly_y + 20.0 * S, -25.5 * body_l]),
    ]

    hips_piv = [0.0, belly_y + 21.0 * S, 15.0 * body_l]
    hips_cubes = [
        # Rounded hip/croup crest
        _c(-hip_hw * 0.66, hip_hw * 0.66, croup_y - 4.8 * S,  croup_y,           14.0 * body_l, 26.8 * body_l, "back_ridge"),
        _c(-hip_hw * 0.88, hip_hw * 0.88, croup_y - 11.2 * S, croup_y - 3.4 * S, 14.2 * body_l, 28.8 * body_l, "body_upper"),
        _c(-hip_hw,        hip_hw,        belly_y + 9.15 * S, croup_y - 9.8 * S, 14.5 * body_l, 30.2 * body_l, "body_flank"),
        _c(-hip_hw * 0.86, hip_hw * 0.86, belly_y + 3.0 * S,  belly_y + 10.6 * S, 14.4 * body_l, 29.2 * body_l, "body_lower"),
        # Sloping rear African croup & haunch ramp
        _c(-hip_hw * 0.78, hip_hw * 0.78, belly_y + 11.5 * S, croup_y - 4.0 * S, 26.5 * body_l, rump_z1 + 0.5 * body_l,
           "body_upper", rot_deg=[-22.0, 0.0, 0.0], piv=[0.0, croup_y - 7.0 * S, 28.5 * body_l]),
        _c(-hip_hw * 0.72, hip_hw * 0.72, belly_y + 4.5 * S,  rump_y - 3.5 * S,  27.2 * body_l, rump_z1 + 0.2 * body_l,
           "body_lower", rot_deg=[-8.0, 0.0, 0.0], piv=[0.0, belly_y + 16.0 * S, 29.5 * body_l]),
    ]

    # Slender hanging tail with flat coarse splayed hair tuft
    tail_p0 = [0.0, rump_y - 4.5 * S, rump_z1 - 0.6 * body_l]
    tail_p1 = [0.0, tail_p0[1] - 14.0 * S, tail_p0[2] + 3.2 * S]
    tail_p2 = [0.0, tail_p1[1] - 13.5 * S, tail_p1[2] + 1.8 * S]
    tail_p3 = [0.0, tail_p2[1] - 9.5 * S,  tail_p2[2] + 0.8 * S]
    tail_1_cubes = [_seg_box(tail_p0, tail_p1, 2.0 * S, 2.0 * S, "tail", pad_start=1.4 * S, pad_end=0.8 * S)]
    tail_2_cubes = [_seg_box(tail_p1, tail_p2, 1.45 * S, 1.45 * S, "tail", pad_start=0.8 * S, pad_end=0.8 * S)]
    tail_3_cubes = [
        _seg_box(tail_p2, tail_p3, 1.15 * S, 2.1 * S, "tail_tuft", pad_start=0.6 * S, pad_end=0.4 * S),
        _seg_box(
            [0.0, tail_p2[1] - 2.5 * S, tail_p2[2] + 0.3 * S],
            [0.0, tail_p3[1] - 1.5 * S, tail_p3[2] + 1.4 * S],
            0.7 * S, 2.9 * S, "tail_tuft", pad_start=0.3 * S, pad_end=0.3 * S
        ),
    ]

    # Pillar Legs (3 bones per leg: upper -> lower -> foot, strictly grounded minY = 0.000)
    def _pillar_leg(sx, z_ctr, is_front):
        hip_x = sx * (12.6 * body_w if is_front else 12.2 * body_w)
        top_y = belly_y + (22.0 if is_front else 20.0) * S
        knee_y = belly_y * 0.56
        ankle_y = 6.2 * S
        z_knee = z_ctr + (0.6 if is_front else 1.8) * S
        z_foot = z_ctr + (-0.4 if is_front else 0.8) * S
        p_top   = [hip_x, top_y, z_ctr]
        p_knee  = [hip_x, knee_y, z_knee]
        p_ankle = [hip_x, ankle_y, z_foot]

        r_top  = (7.6 if is_front else 8.0) * body_w
        r_mid  = (6.2 if is_front else 6.0) * body_w
        r_low  = (5.6 if is_front else 5.5) * body_w
        r_foot = (6.3 if is_front else 6.1) * body_w

        u_cubes = [
            _c(hip_x - r_top, hip_x + r_top, knee_y + 4.0 * S, top_y, z_ctr - r_top * 1.05, z_ctr + r_top * 1.05, "leg_upper"),
            _c(hip_x - r_mid, hip_x + r_mid, knee_y - 1.5 * S, knee_y + 8.5 * S, z_knee - r_mid * 1.02, z_knee + r_mid * 1.02, "leg_upper"),
        ]
        l_cubes = [
            _c(hip_x - r_low, hip_x + r_low, ankle_y - 0.8 * S, knee_y + 1.2 * S, z_foot - r_low * 1.02, z_foot + r_low * 1.02, "leg_lower"),
            # Subtle knee/elbow cap contour
            _c(hip_x - r_low * 0.86, hip_x + r_low * 0.86, knee_y - 2.6 * S, knee_y + 2.4 * S,
               z_foot - r_low * 1.12, z_foot - r_low * 0.45, "leg_crease"),
        ]
        f_cubes = [
            # Broad circular cushion foot strictly resting at y = 0.000!
            _c(hip_x - r_foot, hip_x + r_foot, 0.0, ankle_y + 0.6 * S, z_foot - r_foot * 1.04, z_foot + r_foot * 1.00, "foot"),
            _c(hip_x - r_foot * 0.82, hip_x + r_foot * 0.82, 0.04 * S, ankle_y * 0.85, z_foot - r_foot * 1.12, z_foot + r_foot * 1.06, "foot"),
        ]
        # 3-4 pale elephant toenails around the front cushion rim!
        nail_offsets = (-0.56, 0.0, 0.56) if is_front else (-0.48, 0.0, 0.48)
        for noff in nail_offsets:
            nx = hip_x + noff * r_foot
            nz = z_foot - r_foot * (1.14 if abs(noff) < 0.1 else 1.04)
            _add(f_cubes, _c(nx - 1.35 * S, nx + 1.35 * S, 0.05 * S, 2.35 * S, nz - 0.65 * S, nz + 0.9 * S, "toenail"))
        return p_top, p_knee, p_ankle, u_cubes, l_cubes, f_cubes

    fl_p0, fl_p1, fl_p2, fl_u, fl_l, fl_f = _pillar_leg(+1, -20.0 * body_l, True)
    fr_p0, fr_p1, fr_p2, fr_u, fr_l, fr_f = _pillar_leg(-1, -20.0 * body_l, True)
    bl_p0, bl_p1, bl_p2, bl_u, bl_l, bl_f = _pillar_leg(+1,  21.5 * body_l, False)
    br_p0, br_p1, br_p2, br_u, br_l, br_f = _pillar_leg(-1,  21.5 * body_l, False)

    # =========================================================================
    # 2. NECK (Short, massive muscular column joining shoulders cleanly to skull)
    # =========================================================================
    neck_piv = [0.0, shoulder_y - 18.5 * S, -25.0 * body_l]
    hp = [0.0, shoulder_y - 15.2 * S + (1.4 * S if vname == "calf" else 0.0), -31.0 * body_l]

    neck_cubes = [
        # Upper nape muscle sloping smoothly from shoulder hump forward into occiput (top back, bottom fwd -> rx > 0? No: top at rear +Z, bottom at front -Z -> rx = -14 deg? Wait: top goes back +Z with rx < 0; we want rear higher than front -> slope down forward = top back +Z -> rx = -14!)
        _c(-11.8 * body_w, 11.8 * body_w, hp[1] + 2.5 * hs, shoulder_y - 0.8 * S,
           hp[2] - 0.5 * hs, -18.5 * body_l, "neck",
           rot_deg=[-10.0, 0.0, 0.0], piv=[0.0, shoulder_y - 6.0 * S, -25.0 * body_l]),
        # Main muscular neck core (massive, zero gap behind cheek/ear!)
        _c(-13.4 * body_w, 13.4 * body_w, hp[1] - 14.5 * hs, hp[1] + 10.5 * hs,
           hp[2] - 3.0 * hs, -19.5 * body_l, "neck"),
        # Deep lower throat / chest brisket bridge (eliminates any under-throat notch!)
        _c(-10.8 * body_w, 10.8 * body_w, belly_y + 4.5 * S, hp[1] - 6.0 * hs,
           hp[2] - 5.2 * hs, -20.0 * body_l, "neck_throat",
           rot_deg=[14.0, 0.0, 0.0], piv=[0.0, belly_y + 15.0 * S, -25.5 * body_l]),
    ]

    # =========================================================================
    # 3. STAGE 1 HERO FOCUS (v2): HYBRID SCULPTED AFRICAN ELEPHANT HEAD & FACE!
    #    Verified GeckoLib rotation signs:
    #      * rx < 0 -> top (+Y) leans BACK (+Z), bottom (-Y) projects FORWARD (-Z)  [forehead slope!]
    #      * rx > 0 -> top (+Y) leans FORWARD (-Z), bottom (-Y) leans BACK (+Z)     [occiput rear slope!]
    #      * ry = -sx * deg -> outward side (+sx X) sweeps BACK (+Z) over shoulders [ear sweep!]
    #      * rz = -sx * deg -> top (+Y) tilts INWARD toward midline                 [rounded brow/crown bevel!]
    # =========================================================================
    def Hx(x): return x * bw_head * hs
    def Hy(y): return hp[1] + y * hs
    def Hz(z): return hp[2] + z * hs

    head_cubes = []

    # --- A. Cranium Core & Single Smoothly Domed African Crown ---
    # Main rear cranial mass / occiput
    _add(head_cubes, _c(Hx(-12.0), Hx(12.0), Hy(-9.5), Hy(10.8 * ch), Hz(-8.5), Hz(6.2), "head_cranium"))
    # Upper cranium bevel (smooth stepped taper toward dome)
    _add(head_cubes, _c(Hx(-10.2), Hx(10.2), Hy(8.6 * ch), Hy(14.8 * ch), Hz(-8.0), Hz(5.0), "head_crown"))
    # Single rounded African dome apex (peaking right between ear roots, sloping smoothly fore & aft!)
    _add(head_cubes, _c(Hx(-8.0), Hx(8.0), Hy(13.4 * ch), Hy(17.8 * ch), Hz(-6.2), Hz(3.4), "head_crown"))
    # Soft crown top cap
    _add(head_cubes, _c(Hx(-5.6), Hx(5.6), Hy(16.6 * ch), Hy(19.0 * ch), Hz(-4.6), Hz(2.0), "head_crown"))
    # Sloping rear nape cap tying crown smoothly back into shoulders (rx > 0: top forward, bottom back!)
    _add(head_cubes, _c(Hx(-9.4), Hx(9.4), Hy(7.0 * ch), Hy(16.2 * ch), Hz(1.8), Hz(8.2), "head_cranium",
                        rot_deg=[18.0, 0.0, 0.0], piv=[0.0, Hy(11.8 * ch), Hz(4.8)]))

    # --- B. Continuous Convex Sloping Forehead -> Brow Glabella -> Arched Trunk Bridge ---
    # All rx < 0 so the profile curves smoothly FORWARD as it descends from crown -> brow -> trunk root!
    # Generous seamless front-plane alignment eliminates horizontal overhang crevices in Front view.
    # 1) Upper sloping African forehead plane (smoothly bridges crown cap down to brow!)
    _add(head_cubes, _c(Hx(-9.4), Hx(9.4), Hy(5.2 * ch), Hy(17.0 * ch), Hz(-12.6), Hz(-3.8), "head_forehead",
                        rot_deg=[-(24.0 + fh_ang), 0.0, 0.0], piv=[0.0, Hy(11.4 * ch), Hz(-8.2)]))
    # 2) Central convex forehead fullness (gentle rounded boss between crown and brow)
    _add(head_cubes, _c(Hx(-7.0), Hx(7.0), Hy(3.8 * ch), Hy(15.6 * ch), Hz(-13.6), Hz(-6.0), "head_forehead",
                        rot_deg=[-(22.0 + fh_ang), 0.0, 0.0], piv=[0.0, Hy(10.0 * ch), Hz(-9.8)]))
    # 3) Glabellar brow bridge (broad plane between the two overhanging eye brows, flush with forehead!)
    _add(head_cubes, _c(Hx(-8.4), Hx(8.4), Hy(-2.4), Hy(8.2 * ch), Hz(-15.5), Hz(-7.4), "head_brow",
                        rot_deg=[-(17.0 + fh_ang * 0.5), 0.0, 0.0], piv=[0.0, Hy(3.0), Hz(-11.4)]))
    # 4) Broad muscular arched NASAL / TRUNK BRIDGE (swells smoothly forward-down directly into trunk_1!)
    _add(head_cubes, _c(Hx(-7.0), Hx(7.0), Hy(-10.8), Hy(1.6), Hz(-18.0), Hz(-9.2), "trunk_bridge",
                        rot_deg=[-13.5, 0.0, 0.0], piv=[0.0, Hy(-4.6), Hz(-13.6)]))
    # 5) Rounded central trunk-root dorsal arch (seamless rounded cushion flowing straight into trunk_1!)
    _add(head_cubes, _c(Hx(-5.4), Hx(5.4), Hy(-11.6), Hy(0.6), Hz(-18.9), Hz(-12.0), "trunk_bridge",
                        rot_deg=[-12.0, 0.0, 0.0], piv=[0.0, Hy(-5.6), Hz(-15.4)]))
    # 6) Solid central facial core behind trunk bridge & above mouth (completely seals skull)
    _add(head_cubes, _c(Hx(-9.2), Hx(9.2), Hy(-12.8), Hy(-0.5), Hz(-14.6), Hz(-3.8), "head_cheek"))
    # Upper throat/palate roof (dark interior ceiling of mouth above tongue)
    _add(head_cubes, _c(Hx(-6.0), Hx(6.0), Hy(-14.2), Hy(-10.8), Hz(-13.4), Hz(-4.2), "mouth_dark"))

    # --- C. Sculpted Bilateral Brow Ridges, Cheekbones, Temporal Hollows & Deep 3D Eye Pockets ---
    eye_y_rel = -1.6   # eye center in head-local units (y ≈ 60.0 px = 0.71 H)
    eye_z_rel = -10.8  # positioned so eyes read crisply in Front, 3/4, AND Side views!

    lid_l_cubes, lid_r_cubes = [], []
    pupil_l_cubes, pupil_r_cubes = [], []

    for sx in (+1, -1):
        # 1) Recessed dark 3D eye socket pocket (angled slightly outward-forward so visible from Front too!)
        _add(head_cubes, _c(Hx(sx * 9.0), Hx(sx * 11.5), Hy(eye_y_rel - 2.6), Hy(eye_y_rel + 2.6),
                            Hz(eye_z_rel - 2.9), Hz(eye_z_rel + 2.5), "eye_socket",
                            rot_deg=[0.0, sx * 12.0, 0.0],
                            piv=[Hx(sx * 10.6), Hy(eye_y_rel), Hz(eye_z_rel)]))

        # 2) Heavy Overhanging Supraorbital Brow Ridge (projects proudly out & forward above eye!)
        #    rz = -sx * 14 tilts top INWARD toward forehead dome; ry = sx * 16 angles front edge inward toward bridge!
        _add(head_cubes, _c(Hx(sx * 7.2), Hx(sx * 13.6), Hy(eye_y_rel + 2.3), Hy(eye_y_rel + 6.4 * ch),
                            Hz(eye_z_rel - 3.6), Hz(eye_z_rel + 3.4), "head_brow",
                            rot_deg=[-12.0, sx * 15.0, -sx * 14.0],
                            piv=[Hx(sx * 10.6), Hy(eye_y_rel + 4.2), Hz(eye_z_rel - 0.2)]))
        # Upper brow-to-crown bevel (smoothly blends brow ridge up into the single African dome!)
        _add(head_cubes, _c(Hx(sx * 7.6), Hx(sx * 12.6), Hy(eye_y_rel + 5.2 * ch), Hy(12.2 * ch),
                            Hz(eye_z_rel - 0.8), Hz(-3.4), "head_forehead",
                            rot_deg=[-18.0, sx * 12.0, -sx * 20.0],
                            piv=[Hx(sx * 10.0), Hy(8.6 * ch), Hz(-7.2)]))

        # 3) Prominent Zygomatic Cheekbone Shelf (sweeps cleanly under the eye back into the temple & down to sheath!)
        _add(head_cubes, _c(Hx(sx * 8.2), Hx(sx * 13.5 * cd), Hy(eye_y_rel - 6.8), Hy(eye_y_rel - 2.2),
                            Hz(eye_z_rel - 3.4), Hz(-3.4), "head_cheek",
                            rot_deg=[-6.0, sx * 14.0, sx * 10.0],
                            piv=[Hx(sx * 10.8), Hy(eye_y_rel - 4.4), Hz(-8.4)]))

        # 4) Forward Nasal-Orbit Pillar (tucked inboard of the eye so Front view shows both eyes clearly!)
        _add(head_cubes, _c(Hx(sx * 6.2), Hx(sx * 10.4), Hy(eye_y_rel - 3.8), Hy(eye_y_rel + 3.4),
                            Hz(eye_z_rel - 5.2), Hz(eye_z_rel - 2.0), "head_brow",
                            rot_deg=[-10.0, sx * 22.0, 0.0],
                            piv=[Hx(sx * 8.4), Hy(eye_y_rel), Hz(eye_z_rel - 3.5)]))

        # 5) Posterior Orbital Rim & Subtle Temporal Hollow (frames back of eye pocket cleanly!)
        _add(head_cubes, _c(Hx(sx * 9.8), Hx(sx * 13.0), Hy(eye_y_rel - 3.8), Hy(eye_y_rel + 3.8),
                            Hz(eye_z_rel + 1.8), Hz(-4.8), "head_cheek",
                            rot_deg=[0.0, -sx * 8.0, 0.0],
                            piv=[Hx(sx * 11.4), Hy(eye_y_rel), Hz(-6.8)]))
        # Temporal hollow cheek panel (gentle inward dip right in front of the ear attachment)
        _add(head_cubes, _c(Hx(sx * 9.4), Hx(sx * 12.1), Hy(-9.8), Hy(7.8 * ch),
                            Hz(-6.2), Hz(2.4), "head_temple"))

        # 6) Smooth Rounded Lower Cheek / Masseter Jaw Wall (tapers smoothly downward into throat/jaw!)
        _add(head_cubes, _c(Hx(sx * 7.2), Hx(sx * 12.4 * cd), Hy(-13.4), Hy(-5.2),
                            Hz(-10.8), Hz(-1.2), "head_cheek",
                            rot_deg=[6.0, sx * 10.0, sx * 16.0],
                            piv=[Hx(sx * 9.8), Hy(-9.2), Hz(-6.2)]))

        # 7) Deep Recessed Eyeball, Glossy Dark Pupil + Corner Gleam, & Upper Blinking Eyelid
        #    Slight ry = sx * 12 deg angles eye gently forward-and-out so it catches light in Front, 3/4 & Side!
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
        _add(l_target, _c(Hx(sx * 10.6), Hx(sx * 12.40), Hy(eye_y_rel + 1.40), Hy(eye_y_rel + 2.60),
                          Hz(eye_z_rel - 2.50), Hz(eye_z_rel + 1.85), "eye_lid",
                          rot_deg=[0.0, sx * 12.0, 0.0], piv=eye_piv))

        # --- D. Flanking Beveled Premaxillary Tusk Sheaths (THE Signature Elephant Lower Face!) ---
        # rx < 0 -> top back at cheekbone, bottom sweeps cleanly FORWARD & DOWN flanking trunk_1 & trunk_2!
        if cfg["has_tusks"]:
            # Upper maxillary buttress (smooth bridge from cheekbone down into tusk sheath)
            _add(head_cubes, _c(Hx(sx * 5.8), Hx(sx * 12.0 * cd), Hy(-14.2), Hy(-4.6),
                                Hz(-16.2), Hz(-8.4), "tusk_sheath",
                                rot_deg=[-16.0, sx * 12.0, sx * 10.0],
                                piv=[Hx(sx * 8.9), Hy(-9.4), Hz(-12.4)]))
            # Cylindrical-beveled lower tusk socket sleeve (wraps emerging downward-sweeping ivory tusk!)
            _add(head_cubes, _c(Hx(sx * 6.5), Hx(sx * 11.4 * cd), Hy(-21.2), Hy(-11.8),
                                Hz(-18.4), Hz(-11.0), "tusk_sheath",
                                rot_deg=[-18.0, sx * 8.0, sx * 8.0],
                                piv=[Hx(sx * 9.0), Hy(-16.5), Hz(-14.7)]))
            # Subtle dark socket collar lip right where the ivory tusk emerges
            _add(head_cubes, _c(Hx(sx * 6.8), Hx(sx * 11.1 * cd), Hy(-22.2), Hy(-19.5),
                                Hz(-19.2), Hz(-12.8), "tusk_lip",
                                rot_deg=[-20.0, sx * 8.0, sx * 8.0],
                                piv=[Hx(sx * 9.0), Hy(-20.8), Hz(-16.0)]))
        else:
            # Baby Calf: soft compact rounded premaxillary cheeks flanking the cute stubby trunk!
            _add(head_cubes, _c(Hx(sx * 5.4), Hx(sx * 10.8 * cd), Hy(-15.0), Hy(-5.0),
                                Hz(-15.4), Hz(-8.4), "tusk_sheath",
                                rot_deg=[-14.0, sx * 14.0, sx * 12.0],
                                piv=[Hx(sx * 8.1), Hy(-10.0), Hz(-11.8)]))

    # --- E. Tucked Narrow Triangular Lower Jaw & Chin (`jaw` + `tongue`) ---
    jaw_piv = [0.0, Hy(-13.6), Hz(-6.2)]
    jaw_cubes = [
        _c(Hx(-6.2), Hx(6.2), Hy(-18.8), Hy(-13.0), Hz(-11.6), Hz(-4.4), "jaw",
           rot_deg=[-12.0, 0.0, 0.0], piv=jaw_piv),
        # Pointed triangular African elephant lower lip & chin tucked cleanly behind trunk!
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
    # 4. NATURAL DOWNWARD-SWEEPING CURVED IVORY TUSKS (`tusk_l`, `tusk_r`)
    #    Emerge steeply down-and-forward flanking the trunk (iconic in Front & Side!),
    #    then curve smoothly forward and UPWARD in the lower third!
    # =========================================================================
    tusk_l_cubes, tusk_r_cubes = [], []
    tusk_l_piv = [Hx(9.0),  Hy(-19.5), Hz(-15.8)]
    tusk_r_piv = [Hx(-9.0), Hy(-19.5), Hz(-15.8)]

    if cfg["has_tusks"]:
        tl = cfg["tusk_len"] * TUSK_SCALE * hs
        tg = cfg["tusk_girth"] * (0.75 + 0.25 * TUSK_SCALE) * hs
        droop = cfg["tusk_droop"] * hs
        for sx in (+1, -1):
            asym = 1.0 + (0.04 if (vname == "tusker" and sx > 0) else 0.0)
            p0 = [Hx(sx * 9.0), Hy(-18.0), Hz(-15.2)]
            pts = []
            n_seg = 7
            for i in range(n_seg + 1):
                t = i / n_seg
                # Gentle outward bow in mid-tusk, slight graceful inward converge toward ivory tip!
                out_x = sx * (9.0 * bw_head * hs + (3.8 * math.sin(t * math.pi * 0.78) + 1.0 * t) * (tl / hs) * hs)
                # Steep downward plunge along trunk flanks first, then smooth upward curve near tip!
                up_boost = 19.5 if vname == "tusker" else 13.0
                y_drop = (-30.0 * t - droop * (t ** 1.15) + up_boost * (t ** 2.45)) * (tl / hs) * asym * hs
                z_fwd  = (-12.5 * (t ** 1.08) - 12.0 * (t ** 2.05)) * (tl / hs) * asym * hs
                pts.append([out_x, p0[1] + y_drop, p0[2] + z_fwd])

            tgt = tusk_l_cubes if sx > 0 else tusk_r_cubes
            for i in range(n_seg):
                tm = (i + 0.5) / n_seg
                r = (2.20 * (1.0 - 0.66 * (tm ** 1.28))) * tg
                part_name = "tusk_base" if i == 0 else ("tusk_tip" if i >= n_seg - 2 else "tusk_ivory")
                _add(tgt, _seg_box(pts[i], pts[i + 1], r, r * 1.04, part_name,
                                   up_hint=(0.0, 1.0, 0.0), pad_start=0.55 * tg, pad_end=0.45 * tg))

    # =========================================================================
    # 5. THIN FOLDED-RIM "AFRICA-SHAPED" EARS (`ear_l/ear_l_outer`, `ear_r/ear_r_outer`)
    #    - Sweeps back gracefully at 44 deg over neck/shoulders (broad shield in Side view,
    #      iconic curved Africa-continent mantle in Front view — ZERO boxy flat top corners!)
    #    - Seamless overlap between inner and outer ear bones + backward-folded upper rim!
    # =========================================================================
    ear_l_piv = [Hx(12.0), Hy(5.5 * ch), Hz(-1.2)]
    ear_r_piv = [Hx(-12.0), Hy(5.5 * ch), Hz(-1.2)]
    eyaw_mag = 44.0
    erad_m = math.radians(eyaw_mag)
    ear_lo_piv = [ear_l_piv[0] + 15.0 * math.cos(erad_m) * ear_s, ear_l_piv[1] + 1.0 * ear_s, ear_l_piv[2] + 15.0 * math.sin(erad_m) * ear_s]
    ear_ro_piv = [ear_r_piv[0] - 15.0 * math.cos(erad_m) * ear_s, ear_r_piv[1] + 1.0 * ear_s, ear_r_piv[2] + 15.0 * math.sin(erad_m) * ear_s]

    ear_l_cubes, ear_lo_cubes = [], []
    ear_r_cubes, ear_ro_cubes = [], []

    for sx in (+1, -1):
        in_tgt  = ear_l_cubes  if sx > 0 else ear_r_cubes
        out_tgt = ear_lo_cubes if sx > 0 else ear_ro_cubes
        ep = ear_l_piv if sx > 0 else ear_r_piv
        # ry = -sx * 44 deg sweeps (+sx X) cleanly BACK (+Z) over shoulders!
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

        # --- Inner Ear Root & Central Pinna (`ear_l` / `ear_r`) ---
        # Muscular ear root attachment collar (extends snugly up beside crown to close the top notch!)
        _ear_slab(in_tgt, -2.0, 5.8, -11.5, 13.8, -1.45, 1.75, "ear_root")
        # High arched inner-upper crest (flows right out from crown dome, peaking smoothly above!)
        _ear_slab(in_tgt,  0.6, 16.5,  4.5, 17.0, -1.05, 1.25, "ear_mid")
        # Iconic backward-FOLDED upper ear margin (rx = -26 tilts top BACKWARD!)
        _ear_slab(in_tgt,  0.2, 16.2, 15.0, 18.2,  0.0,  2.2,  "ear_rim", extra_rx=-26.0)
        # Main broad mid-inner ear plate (seamless overlap into outer pinna!)
        _ear_slab(in_tgt,  2.8, 16.6, -12.0,  5.5, -1.05, 1.25, "ear_mid")
        # Lower inner ear taper (sweeps cleanly below cheek & jawline!)
        _ear_slab(in_tgt, 3.2, 16.0, -21.8, -11.2, -0.95, 1.15, "ear_mid")
        # Lower pointed tip ("Southern Africa cape" corner!)
        _ear_slab(in_tgt, 4.8, 13.6, -27.4, -20.8, -0.88, 1.02, "ear_rim")
        _ear_slab(in_tgt, 6.4, 11.4, -30.8, -26.4, -0.78, 0.90, "ear_rim")
        # Subtle radiating inner ear cartilage/vein ridges (front face, matching Detail Inset #2!)
        _ear_slab(in_tgt, 4.2, 16.2,  3.0,  4.8, -1.36, -0.75, "ear_vein")
        _ear_slab(in_tgt, 4.2, 16.0, -5.2, -3.5, -1.34, -0.74, "ear_vein")
        _ear_slab(in_tgt, 4.6, 14.8, -13.6, -12.0, -1.28, -0.70, "ear_vein")

        # --- Outer Flexible Thin Pinna (`ear_l_outer` / `ear_r_outer`) ---
        # Rounded stepped Africa-continent arch: slopes cleanly DOWN as u increases (zero square upper corner!)
        _ear_slab(out_tgt, 14.8, 24.4,  2.5, 15.2, -1.02, 1.02, "ear_outer")
        _ear_slab(out_tgt, 14.6, 23.6, 13.4, 16.4, 0.0, 2.0, "ear_rim", extra_rx=-24.0)
        # Upper-outer rounded shoulder lobe ("West Africa bulge") — lower than inner crest for organic curve!
        _ear_slab(out_tgt, 23.2, 29.8,  1.2, 12.2, -0.90, 0.90, "ear_outer")
        # Outermost scalloped rim tip (with authentic battle/thorn notch on Rare Old Tusker!)
        if cfg["ear_notch"]:
            _ear_slab(out_tgt, 28.6, 33.4,  3.2,  9.2, -0.80, 0.80, "ear_rim")
            # Weathered notch gap around v = -0.5..+3.0!
            _ear_slab(out_tgt, 28.6, 33.6, -6.4, -0.4, -0.80, 0.80, "ear_rim")
        else:
            _ear_slab(out_tgt, 28.6, 33.6, -5.2,  9.2, -0.80, 0.80, "ear_rim")
        # Mid-outer plate curving inward ("Gulf of Guinea" waist!)
        _ear_slab(out_tgt, 15.0, 29.2, -9.2,  3.2, -0.94, 0.94, "ear_outer")
        # Lower-outer sweeping taper edge down toward southern point!
        _ear_slab(out_tgt, 14.6, 25.0, -16.8, -8.4, -0.86, 0.86, "ear_rim")
        _ear_slab(out_tgt, 12.4, 19.8, -22.8, -15.8, -0.80, 0.80, "ear_rim")

    # =========================================================================
    # 6. 7-SEGMENT FLEXIBLE RINGED TRUNK + 3D HOLLOW NOSTRIL TIP (`trunk_1..7`)
    #    - Seamless broad muscular flow from nasal bridge down into classic J-curl
    # =========================================================================
    t_root = [0.0, Hy(-7.8), Hz(-15.0)]
    ts = trunk_ls / max(hs, 1e-6)
    seg_deltas = [
        (-7.6 * ts,  -3.2 * ts),   # trunk_1: broad muscular root flowing seamlessly out of bridge
        (-7.4 * ts,  -1.8 * ts),   # trunk_2: upper mid trunk
        (-7.2 * ts,  -0.8 * ts),   # trunk_3: mid trunk
        (-7.0 * ts,  +0.0 * ts),   # trunk_4: lower-mid trunk
        (-6.4 * ts,  +0.9 * ts),   # trunk_5: begins gentle back-curl
        (-5.2 * ts,  +2.4 * ts),   # trunk_6: J-hook curve
        (-2.2 * ts,  +4.6 * ts),   # trunk_7: curled prehensile hollow nostril tip!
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
            # Main tapered muscular trunk core (generous pad overlap prevents bending cracks!)
            _add(cubes_i, _seg_box(pa, pb, hw, hd, "trunk_main", pad_start=1.6 * hs, pad_end=1.4 * hs))
            # Rounded front-back & side chamfer (gives rounded-voxel elephant trunk mass!)
            _add(cubes_i, _seg_box(pa, pb, hw * 0.78, hd * 1.12, "trunk_front", pad_start=1.2 * hs, pad_end=1.1 * hs))
            # Crisp stepped horizontal wrinkle ring ridge (matches Detail Inset #3!)
            mid_a = [pa[k] + (pb[k] - pa[k]) * 0.28 for k in range(3)]
            mid_b = [pa[k] + (pb[k] - pa[k]) * 0.62 for k in range(3)]
            _add(cubes_i, _seg_box(mid_a, mid_b, hw * 1.06, hd * 1.08, "trunk_ring", pad_start=0.1 * hs, pad_end=0.1 * hs))
        else:
            # --- trunk_7: TRUE 3D HOLLOW NOSTRIL CAVITY + DUAL PREHENSILE FINGER LIPS! ---
            d = vsub(pb, pa)
            z_ax = unit(d)
            x_ax = unit(cross((0.0, 1.0, 0.0), z_ax))
            y_ax = unit(cross(z_ax, x_ax))
            R = from_axes(x_ax, y_ax, z_ax)
            deg = rot(R)
            # Base collar connecting seamlessly from trunk_6
            mid_base = [pa[k] + (pb[k] - pa[k]) * 0.36 for k in range(3)]
            _add(cubes_i, _seg_box(pa, mid_base, hw * 1.04, hd * 1.04, "trunk_main", pad_start=1.2 * hs, pad_end=0.6 * hs))
            # Dark recessed dual-nostril inner wall (sits back from the rim!)
            cav_ctr = [pa[k] + (pb[k] - pa[k]) * 0.68 for k in range(3)]
            _add(cubes_i, rot_cube(
                [cav_ctr[0] - hw * 0.64, cav_ctr[1] - hd * 0.62, cav_ctr[2] - 0.65 * hs],
                [cav_ctr[0] + hw * 0.64, cav_ctr[1] + hd * 0.62, cav_ctr[2] + 0.65 * hs],
                "nostril_dark", rotation=deg, pivot=cav_ctr
            ))
            # 4 sculpted rim walls forming the hollow square-rounded nostril opening!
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

            # Top rim + upper African prehensile finger projection
            _rim_piece(0.0,  hd - wall_t * 0.5, 0.0, hw * 0.98, wall_t * 0.55, rim_len * 0.5, "trunk_ring")
            _rim_piece(0.0,  hd - wall_t * 0.35, rim_len * 0.56, hw * 0.52, wall_t * 0.45, 0.75 * hs, "trunk_tip_lip")
            # Bottom rim + lower African prehensile finger projection
            _rim_piece(0.0, -(hd - wall_t * 0.5), 0.0, hw * 0.96, wall_t * 0.55, rim_len * 0.5, "trunk_ring")
            _rim_piece(0.0, -(hd - wall_t * 0.38), rim_len * 0.50, hw * 0.46, wall_t * 0.42, 0.62 * hs, "trunk_tip_lip")
            # Left & Right nostril rim walls
            _rim_piece( (hw - wall_t * 0.5), 0.0, 0.0, wall_t * 0.55, hd - wall_t * 0.75, rim_len * 0.48, "trunk_main")
            _rim_piece(-(hw - wall_t * 0.5), 0.0, 0.0, wall_t * 0.55, hd - wall_t * 0.75, rim_len * 0.48, "trunk_main")
            # Subtle central nostril septum inside cavity
            _rim_piece(0.0, 0.0, -0.15 * hs, 0.32 * hs, hd * 0.55, 0.45 * hs, "trunk_main")

        trunk_bones_data.append((f"trunk_{i+1}", "head" if i == 0 else f"trunk_{i}", pa, cubes_i))

    # =========================================================================
    # ASSEMBLE 44-BONE HIERARCHY (100% shared across Bull, Cow, Calf & Tusker!)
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
        _bone("ear_r",       "head",  ear_r_piv,  ear_r_cubes),
        _bone("ear_r_outer", "ear_r", ear_ro_piv, ear_ro_cubes),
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
        "shoulder_y": shoulder_y,
        "belly_y": belly_y,
        "box_count": sum(len(b["cubes"]) for b in bones),
        "bone_count": len(bones),
        "head_box_count": sum(
            len(b["cubes"]) for b in bones
            if b["name"] in (
                "neck", "head", "jaw", "tongue", "lid_l", "lid_r", "pupil_l", "pupil_r",
                "tusk_l", "tusk_r", "ear_l", "ear_l_outer", "ear_r", "ear_r_outer",
                "trunk_1", "trunk_2", "trunk_3", "trunk_4", "trunk_5", "trunk_6", "trunk_7",
            )
        ),
    }
    return bones, meta


# ---------------------------------------------------------------------------
# Stage 1 Plain Sculpt Palette (clean readable anatomical part shading)
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    # Warm earthy savanna elephant clay/grey-taupe with gentle part contrast so every face plane reads cleanly!
    "body_upper":    (124, 114, 105),
    "body_flank":    (114, 105,  97),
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
    "tail_tuft":     ( 54,  49,  45),

    # Face & Head planes (subtle tonal separation so brow, crown, cheek, sheath & bridge read clearly in Stage 1!)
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

    # Deep recessed eye socket + dark warm eye + crisp gleam
    "eye_socket":    ( 58,  52,  48),
    "eye_sclera":    ( 42,  36,  32),
    "eye_pupil":     ( 18,  16,  16),
    "eye_gleam":     (242, 240, 234),
    "eye_lid":       (108,  98,  90),

    # Tusks (ivory gradient)
    "tusk_base":     (198, 184, 152),
    "tusk_ivory":    (228, 218, 194),
    "tusk_tip":      (240, 233, 216),

    # Thin Africa-shaped ears
    "ear_root":      (108,  99,  91),
    "ear_mid":       (118, 108,  99),
    "ear_outer":     (126, 115, 105),
    "ear_rim":       (134, 122, 111),
    "ear_vein":      (138, 126, 114),

    # 7-Segment flexible ringed trunk + hollow nostril tip
    "trunk_main":    (112, 103,  95),
    "trunk_front":   (120, 110, 101),
    "trunk_ring":    (128, 118, 108),
    "trunk_tip_lip": (118, 108,  99),
    "nostril_dark":  ( 36,  31,  29),
}


def measure_bounds(bones):
    """Exact world-space bounding box of all cubes in rest pose."""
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


def workshop_look():
    """Hook for tools/workshop.py snapshot/versions."""
    bones, _ = build_elephant(VARIANT)
    def painter(c, face, x, y, z):
        rgb = PLAIN_COLORS.get(c.get("_part", "body_flank"), (116, 107, 98))
        return (rgb[0], rgb[1], rgb[2], 255)
    pbones, rows, tw, th = paint_faces(bones, TEXELS, painter)
    return pbones, png(rows), tw, th


def main():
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
