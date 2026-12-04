"""African Impala (Aepyceros melampus) — Model & Workshop Builder (tools/impala_models.py).

Savanna antelope (antcolonies:impala, savanna, 'upright_four_legs' family).
Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 real block, px = 0.0625 b/px, TEXELS = 4.0):
  - Male (Ram):
      * Withers height:      ~1.25 blocks (~20.0 px, ~90% of Lioness's 1.39b shoulder)
      * Nose-to-rump length: ~1.65 blocks (~26.4 px)
      * Body width:          ~0.50 blocks (~8.0 px, slender athletic antelope build)
      * Alert ear tips:      ~1.85 blocks (~29.6 px, eye-level with 1.80b Steve)
      * Lyre horn tips:      ~2.40 blocks (~38.4 px, sweeping S-curved annulated lyre horns)
  - Female (Ewe):
      * ~93% slimmer hornless build (~1.17b withers, ~1.54b length, ~1.76b ear tips)
      * Daintier neck, refined muzzle, clean smooth crown (empty `horns` bone)
  - Baby Fawn (Calf):
      * ~60% gangly-legged calf (~0.76b withers, ~0.94b length, oversized radar ears, compact baby muzzle)

All three variants share the exact same 34-bone rig so every animation clip plays cleanly across Ram, Ewe, and Fawn.

Stage 1 (v1): Plain 3D Shape — clean sculpted silhouette & turned-box proportions for Male, Female & Fawn.

Run:
    python tools/impala_models.py
    python tools/workshop.py snapshot impala --note "Stage 1 v1: Plain 3D Shape (Male Ram)"
    python tools/workshop.py angles impala
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, paint_faces, png, geo, animations, write_assets,
    block_moves, write_block_moves, loft_head, _orient_prism,
    face_clashes, euler, mat_mul, mat_vec, vadd, vsub, vlen, unit, cross, from_axes, rot,
)

# ---------------------------------------------------------------------------
# Scale & Workshop Shape Sliders (16 model px = 1.0 block, TEXELS = 4.0)
# ---------------------------------------------------------------------------
MODEL_SCALE   = 1.00     # 16 model px = 1.0 real block (px = 0.0625)
LEG_SHARE     = 1.00     # leg length / belly clearance multiplier
TORSO_LEN     = 1.00     # trunk length multiplier
BODY_WIDTH    = 1.00     # slender athletic ribcage width multiplier
NECK_PITCH    = 75.0     # proud steep antelope swan-neck angle from horizontal (deg)
EAR_SPREAD    = 52.0     # adorable broad radar ear outward V-angle (deg)
HORN_SPAN     = 1.00     # male lyre horn outward elbow width multiplier
HORN_HEIGHT   = 1.00     # male lyre horn height multiplier
WORKSHOP_LOOK = "male"   # "male" | "female" | "fawn"

TEXELS = 4.0

WORKSHOP_SHAPE = [
    ("LEG_SHARE",   "Leg length / clearance",    0.88, 1.14, 0.02),
    ("TORSO_LEN",   "Torso length",              0.88, 1.14, 0.02),
    ("BODY_WIDTH",  "Slender body width",        0.84, 1.18, 0.02),
    ("NECK_PITCH",  "Swan neck angle (deg)",     64.0, 82.0, 1.0),
    ("EAR_SPREAD",  "Ear outward flare (deg)",   38.0, 62.0, 1.0),
    ("HORN_SPAN",   "Male lyre horn span",       0.80, 1.25, 0.02),
    ("HORN_HEIGHT", "Male lyre horn height",     0.80, 1.20, 0.02),
]

WORKSHOP_PARTS = {
    "head":       ["neck_base", "neck_mid", "head", "jaw", "tongue",
                   "ear_l", "ear_r", "lid_l", "lid_r", "pupil_l", "pupil_r"],
    "horns":      ["horns"],
    "torso":      ["chest", "waist", "hips"],
    "tail":       ["tail_base", "tail_tip"],
    "front_legs": ["leg_fl_upper", "leg_fl_fore", "leg_fl_cannon", "leg_fl_hoof",
                   "leg_fr_upper", "leg_fr_fore", "leg_fr_cannon", "leg_fr_hoof"],
    "hind_legs":  ["leg_hl_thigh", "leg_hl_gaskin", "leg_hl_cannon", "leg_hl_hoof",
                   "leg_hr_thigh", "leg_hr_gaskin", "leg_hr_cannon", "leg_hr_hoof"],
}

# Variant presets (all share exact same 34-bone rig!)
VARIANTS = {
    "male": {
        "title": "Male (Ram)",
        "leg_h": 1.00,
        "torso_l": 1.00,
        "body_w": 1.00,
        "body_d": 1.00,
        "neck_l": 1.00,
        "neck_w": 1.00,
        "head_s": 1.00,
        "muzzle_l": 1.00,
        "ear_s": 1.00,
        "has_horns": True,
    },
    "female": {
        "title": "Female (Ewe)",
        "leg_h": 0.945,
        "torso_l": 0.945,
        "body_w": 0.915,
        "body_d": 0.935,
        "neck_l": 0.95,
        "neck_w": 0.87,
        "head_s": 0.94,
        "muzzle_l": 0.96,
        "ear_s": 0.98,
        "has_horns": False,
    },
    "fawn": {
        "title": "Baby Fawn",
        "leg_h": 0.655,   # gangly tall baby legs (~68% of withers!)
        "torso_l": 0.565, # short compact baby body
        "body_w": 0.60,
        "body_d": 0.58,
        "neck_l": 0.60,
        "neck_w": 0.56,
        "head_s": 0.72,   # big cute baby head & luminous eyes
        "muzzle_l": 0.62, # shorter dainty baby snout
        "ear_s": 0.88,    # oversized radar baby ears!
        "has_horns": False,
    },
}


# ---------------------------------------------------------------------------
# Geometry Helpers (Strict Zero-Clash Turned-Box Primitives)
# ---------------------------------------------------------------------------
def _c(x0, x1, y0, y1, z0, z1, part, rot_deg=None, piv=None):
    lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
    hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
    if rot_deg is None:
        return cube(lo, hi, part)
    p = piv if piv is not None else [(lo[i] + hi[i]) * 0.5 for i in range(3)]
    return rot_cube(lo, hi, part, rotation=list(rot_deg), pivot=list(p))


def _seg_box(p0, p1, half_w, half_d, part, up_hint=(0.0, 1.0, 0.0), pad_start=0.0, pad_end=0.0):
    """Build a cleanly oriented box spanning from 3D point p0 to p1 (length along local +Y)."""
    dv = vsub(p1, p0)
    L = vlen(dv)
    if L < 1e-4:
        L = 0.05
    y_ax = unit(dv)
    uh = up_hint
    if abs(y_ax[0] * uh[0] + y_ax[1] * uh[1] + y_ax[2] * uh[2]) > 0.96:
        uh = (0.0, 0.0, 1.0)
    x_ax = unit(cross(uh, y_ax))
    z_ax = unit(cross(x_ax, y_ax))
    x_ax = unit(cross(y_ax, z_ax))
    rot_deg = rot(from_axes(x_ax, y_ax, z_ax))
    mid = [(p0[i] + p1[i]) * 0.5 for i in range(3)]
    half_L = L * 0.5
    lo = [mid[0] - half_w, mid[1] - half_L - pad_start, mid[2] - half_d]
    hi = [mid[0] + half_w, mid[1] + half_L + pad_end,   mid[2] + half_d]
    return rot_cube(lo, hi, part, rotation=rot_deg, pivot=mid)


def _limb_segment(p0, p1, r0x, r0z, r1x, r1z, part, slices=2, pad=0.12, up_hint=(0.0, 0.0, 1.0)):
    """Build a smoothly tapering 3D limb segment between p0 and p1 in `slices` steps."""
    out = []
    for i in range(slices):
        t0 = i / slices
        t1 = (i + 1) / slices
        tm = 0.5 * (t0 + t1)
        a = [p0[k] + (p1[k] - p0[k]) * t0 for k in range(3)]
        b = [p0[k] + (p1[k] - p0[k]) * t1 for k in range(3)]
        eps = 0.02 * (i % 2)
        rx = r0x + (r1x - r0x) * tm - eps
        rz = r0z + (r1z - r0z) * tm - eps
        ps = pad if i == 0 else 0.04
        pe = pad if i == slices - 1 else 0.04
        out.append(_seg_box(a, b, max(0.25, rx), max(0.25, rz), part, up_hint=up_hint, pad_start=ps, pad_end=pe))
    return out


# ---------------------------------------------------------------------------
# Male Sweeping Annulated Lyre Horns (True Impala S-Curve in Front + Side!)
# ---------------------------------------------------------------------------
def _catmull_point(pts, t):
    """Evaluate smooth piecewise cubic Catmull-Rom spline through control points for t in [0..1]."""
    n = len(pts) - 1
    u = max(0.0, min(1.0, t)) * n
    i = min(n - 1, int(u))
    f = u - i
    p0 = pts[max(0, i - 1)]
    p1 = pts[i]
    p2 = pts[min(n, i + 1)]
    p3 = pts[min(n, i + 2)]
    f2, f3 = f * f, f * f * f
    out = []
    for k in range(3):
        v = 0.5 * (
            (2.0 * p1[k])
            + (-p0[k] + p2[k]) * f
            + (2.0 * p0[k] - 5.0 * p1[k] + 4.0 * p2[k] - p3[k]) * f2
            + (-p0[k] + 3.0 * p1[k] - 3.0 * p2[k] + p3[k]) * f3
        )
        out.append(v)
    return out


def _build_lyre_horns(base_y, base_z, head_s):
    """Build both left (+X) and right (-X) classic African Impala lyre horns.

    Matched directly to the reference Male Front, Side, Back, and Hero views:
      - Front/Back: narrow base -> strong outward lyre belly (~±6.0 px) -> graceful inward pinch
        (~±4.0 px) -> crisp vertical/slightly-flared parallel tips pointing straight UP!
      - Side: sweeps cleanly backward-upward at ~42 deg, then arches smoothly vertical & slightly
        forward at the tips right above the shoulders/neck.
    """
    cubes = []
    n_segs = 11
    sx = HORN_SPAN * head_s
    sy = HORN_HEIGHT * head_s

    # Local offsets (dx, dy, dz) from forehead crown pivot for left horn (s = +1):
    # - Root (dy = -0.62) anchors SOLIDLY DEEP inside the sculpted skull crown (zero floating gap from any 360 deg angle!)
    # - Lower stem rises STEEPLY & CLOSELY between the ears first, clearing the ear upper rims cleanly BEFORE flaring
    #   outward into the wide sweeping African impala lyre elbow!
    ctrl_local = [
        (0.66, -0.58, -0.06),  # rooted deep inside the sculpted forehead pedicel (100% solid join!)
        (0.88,  1.45,  0.42),  # rises steeply up & slightly back CLEAR between the ears (zero ear clip!)
        (2.35,  3.35,  2.05),  # begins flaring cleanly outward well above ear tops
        (5.40,  5.25,  4.65),  # wide graceful lyre elbow!
        (5.15,  7.50,  6.55),  # curves upward & starts pinching inward
        (3.85,  9.25,  7.40),  # classic lyre inward waist
        (4.15, 10.90,  7.00),  # vertical parallel tips pointing straight UP (slight forward hook!)
    ]

    for s in (1, -1):
        ctrl = [[s * dx * sx, base_y + dy * sy, base_z + dz * sy] for dx, dy, dz in ctrl_local]
        pts = [_catmull_point(ctrl, i / n_segs) for i in range(n_segs + 1)]
        for i in range(n_segs):
            tm = (i + 0.5) / n_segs
            # Bold voxel-readable base (0.70 px half-w) tapering cleanly to slender 0.34 px tip
            r = (0.70 + (0.34 - 0.70) * (tm ** 0.88)) * head_s
            # Crisp stepped annuli growth rings on lower 80% of horn!
            if i < n_segs - 2:
                ring = 0.07 * head_s if (i % 2 == 0) else -0.04 * head_s
            else:
                ring = 0.0
            rx = max(0.30, r + ring)
            rz = max(0.30, r * 1.04 + ring)
            part = "horn_ridge" if (i % 2 == 0 and i < n_segs - 2) else ("horn_tip" if i >= n_segs - 2 else "horn_groove")
            cubes.append(_seg_box(pts[i], pts[i + 1], rx, rz, part, up_hint=(0.0, 0.0, 1.0), pad_start=0.16, pad_end=0.14))
    return cubes


# ---------------------------------------------------------------------------
# Main Bone Tree Builder (Shared 34-Bone Rig Across Male / Female / Fawn)
# ---------------------------------------------------------------------------
def build_bones(look=None):
    vname = look if look is not None else WORKSHOP_LOOK
    if vname not in VARIANTS:
        vname = "male"
    v = VARIANTS[vname]

    leg_s   = LEG_SHARE * v["leg_h"]
    tlen_s  = TORSO_LEN * v["torso_l"]
    bw_s    = BODY_WIDTH * v["body_w"]
    bd_s    = v["body_d"]
    neck_ls = v["neck_l"]
    neck_ws = v["neck_w"] * BODY_WIDTH
    head_s  = v["head_s"]
    muz_s   = v["muzzle_l"]
    ear_s   = v["ear_s"]

    # --- Key vertical heights (16 px = 1.0 block; Y=0.0 is ground) ---
    hoof_h    = 1.70 * (0.75 + 0.25 * leg_s)   # ~1.70 px sleek dainty cloven hooves
    sock_top  = hoof_h + 2.55 * leg_s          # ~4.25 px crisp tall white ankle socks!
    knee_y    = sock_top + 4.45 * leg_s        # ~8.70 px crisp foreleg carpal knee
    hock_y    = sock_top + 5.20 * leg_s        # ~9.45 px athletic backward hind hock
    belly_y   = 12.60 * leg_s                  # ~12.6 px (0.79b) high graceful sprinter leg clearance
    flank_y   = belly_y + 1.15 * bd_s          # ~13.75 px athletic tucked rear flank
    back_y    = belly_y + 7.45 * bd_s          # ~20.05 px trim athletic antelope torso depth
    withers_y = back_y + 0.52 * bd_s           # ~20.57 px (~1.29b) proud sculpted withers rise
    croup_y   = back_y + 0.28 * bd_s           # ~20.33 px gracefully rounded croup
    torso_mid_y = (belly_y + back_y) * 0.5     # ~16.32 px spine pivot height

    # --- Key longitudinal Z positions (-Z snout, +Z rump; total Male length ~26.4 px = 1.65b) ---
    chest_front_z = -7.6 * tlen_s
    shoulder_z    = -4.4 * tlen_s
    waist_z       = 1.2 * tlen_s
    hip_z         = 6.4 * tlen_s
    rump_back_z   = 11.4 * tlen_s

    # --- Half-widths (Stage 2 slender athletic sprinter build: ~7.8 px = 0.49b wide!) ---
    chest_hw = 3.92 * bw_s
    waist_hw = 3.82 * bw_s
    hip_hw   = 3.88 * bw_s

    # =========================================================================
    # 1. SCULPTED CHAMFERED TORSO: root -> waist -> chest & hips -> tail
    #    Stage 2 Detail Pass: chamfered dorsal spine, proud withers, tucked athletic
    #    flank, rounded brisket prow, curved 2-step croup & contoured M-rump shield!
    # =========================================================================
    # Waist (5 sculpted chamfered tiers — ZERO harsh 90-deg shoebox corners!)
    waist_cubes = [
        # Rounded central dorsal spine ridge
        _c(-waist_hw * 0.62, waist_hw * 0.62, back_y - 0.66 * bd_s, back_y + 0.04 * bd_s, -1.50 * tlen_s, 4.44 * tlen_s, "dorsal_chestnut"),
        # Chamfered upper-back shoulder bevel
        _c(-waist_hw * 0.85, waist_hw * 0.85, back_y - 1.24 * bd_s, back_y - 0.36 * bd_s, -1.54 * tlen_s, 4.48 * tlen_s, "dorsal_chestnut"),
        # Upper dorsal rufous-chestnut saddle
        _c(-waist_hw * 0.96, waist_hw * 0.96, belly_y + 3.95 * bd_s, back_y - 0.92 * bd_s, -1.58 * tlen_s, 4.52 * tlen_s, "dorsal_chestnut"),
        # Golden-tan athletic mid-flank band (widest barrel curve)
        _c(-waist_hw, waist_hw, belly_y + 2.15 * bd_s, belly_y + 4.08 * bd_s, -1.60 * tlen_s, 4.54 * tlen_s, "flank_tan"),
        # Gracefully rising tucked cream-white lower belly & flank curve!
        _c(-waist_hw * 0.88, waist_hw * 0.88, belly_y + 0.35 * bd_s, belly_y + 2.38 * bd_s, -1.56 * tlen_s, 4.38 * tlen_s,
           "belly_cream", rot_deg=[-5.8, 0.0, 0.0], piv=[0.0, belly_y + 1.35 * bd_s, 1.4 * tlen_s]),
        # Slim beveled cream belly keel underneath (rounds off underside cleanly!)
        _c(-waist_hw * 0.66, waist_hw * 0.66, belly_y + 0.05 * bd_s, belly_y + 0.88 * bd_s, -1.48 * tlen_s, 4.05 * tlen_s,
           "belly_cream", rot_deg=[-6.5, 0.0, 0.0], piv=[0.0, belly_y + 0.45 * bd_s, 1.3 * tlen_s]),
    ]

    # Chest (8 sculpted pieces: smooth withers rise + chamfered shoulders + seamless brisket prow!)
    chest_cubes = [
        # Proud sculpted withers ridge rising smoothly toward swan-neck base & flowing FLUSH into waist!
        _c(-chest_hw * 0.60, chest_hw * 0.60, back_y - 0.56 * bd_s, withers_y - 0.08 * bd_s, chest_front_z + 1.15 * tlen_s, -1.18 * tlen_s,
           "dorsal_chestnut", rot_deg=[-5.0, 0.0, 0.0], piv=[0.0, back_y - 0.10 * bd_s, -1.18 * tlen_s]),
        # Chamfered upper shoulder bevel
        _c(-chest_hw * 0.84, chest_hw * 0.84, back_y - 1.20 * bd_s, back_y - 0.34 * bd_s, chest_front_z + 0.82 * tlen_s, -1.08 * tlen_s, "dorsal_chestnut"),
        # Upper dorsal chestnut rib-shoulder saddle
        _c(-chest_hw * 0.95, chest_hw * 0.95, belly_y + 3.98 * bd_s, back_y - 0.88 * bd_s, chest_front_z + 0.66 * tlen_s, -1.12 * tlen_s, "dorsal_chestnut"),
        # Golden-tan athletic mid-ribcage flank
        _c(-chest_hw, chest_hw, belly_y + 2.05 * bd_s, belly_y + 4.12 * bd_s, chest_front_z + 0.56 * tlen_s, -1.14 * tlen_s, "flank_tan"),
        # Cream-white lower chest side & tucked sternum
        _c(-chest_hw * 0.86, chest_hw * 0.86, belly_y + 0.12 * bd_s, belly_y + 2.22 * bd_s, chest_front_z + 0.62 * tlen_s, -1.18 * tlen_s, "belly_cream"),
        # Beveled cream sternum keel curving cleanly under brisket between forelegs
        _c(-chest_hw * 0.64, chest_hw * 0.64, belly_y - 0.22 * bd_s, belly_y + 0.68 * bd_s, chest_front_z + 0.92 * tlen_s, -1.16 * tlen_s,
           "belly_cream", rot_deg=[4.0, 0.0, 0.0], piv=[0.0, belly_y + 0.2 * bd_s, shoulder_z]),
        # Sculpted rounded front shoulder/brisket prow (flows organically down from swan neck!)
        _c(-chest_hw * 0.78, chest_hw * 0.78, belly_y + 0.42 * bd_s, back_y - 1.05 * bd_s, chest_front_z - 0.04 * tlen_s, chest_front_z + 2.45 * tlen_s,
           "chest_tan", rot_deg=[-14.5, 0.0, 0.0], piv=[0.0, belly_y + 3.3 * bd_s, chest_front_z + 1.1 * tlen_s]),
        # Sleek sculpted cream brisket throat ribbon (seamless width match to swan-neck cream stripe!)
        _c(-chest_hw * 0.44, chest_hw * 0.44, belly_y + 0.30 * bd_s, back_y - 0.72 * bd_s, chest_front_z - 0.34 * tlen_s, chest_front_z + 1.25 * tlen_s,
           "throat_cream", rot_deg=[-15.0, 0.0, 0.0], piv=[0.0, belly_y + 3.3 * bd_s, chest_front_z + 0.45 * tlen_s]),
    ]

    # Hips / Pelvis (10 sculpted pieces: chamfered croup, 2-step curved rear slope & contoured M-rump shield!)
    hips_cubes = [
        # Rounded central croup spine crown (flows smoothly from waist back_y!)
        _c(-hip_hw * 0.62, hip_hw * 0.62, croup_y - 0.72 * bd_s, croup_y - 0.14 * bd_s, 3.84 * tlen_s, rump_back_z - 1.55 * tlen_s, "dorsal_chestnut"),
        # Chamfered upper croup bevel
        _c(-hip_hw * 0.85, hip_hw * 0.85, croup_y - 1.32 * bd_s, croup_y - 0.46 * bd_s, 3.80 * tlen_s, rump_back_z - 1.28 * tlen_s, "dorsal_chestnut"),
        # Upper dorsal chestnut pelvis/hip saddle
        _c(-hip_hw * 0.95, hip_hw * 0.95, belly_y + 4.02 * bd_s, croup_y - 0.98 * bd_s, 3.78 * tlen_s, rump_back_z - 1.18 * tlen_s, "dorsal_chestnut"),
        # Golden-tan athletic mid-hip/haunch flank
        _c(-hip_hw, hip_hw, flank_y + 0.72 * bd_s, belly_y + 4.18 * bd_s, 3.76 * tlen_s, rump_back_z - 1.30 * tlen_s, "flank_tan"),
        # 2-Step Smoothly Curved Rear Croup Slope (upper croup arch + steeper rear bevel into white rump!)
        _c(-hip_hw * 0.80, hip_hw * 0.80, flank_y + 2.85 * bd_s, croup_y - 0.34 * bd_s, rump_back_z - 2.35 * tlen_s, rump_back_z - 0.22 * tlen_s,
           "dorsal_chestnut", rot_deg=[-18.0, 0.0, 0.0], piv=[0.0, croup_y - 1.1 * bd_s, rump_back_z - 1.2 * tlen_s]),
        _c(-hip_hw * 0.74, hip_hw * 0.74, flank_y + 1.95 * bd_s, croup_y - 1.15 * bd_s, rump_back_z - 1.70 * tlen_s, rump_back_z + 0.04 * tlen_s,
           "dorsal_chestnut", rot_deg=[-36.0, 0.0, 0.0], piv=[0.0, croup_y - 1.8 * bd_s, rump_back_z - 0.8 * tlen_s]),
        # Contoured snow-white rear rump shield (tucked cleanly flush with rear haunch — ZERO hanging flap!)
        _c(-hip_hw * 0.78, hip_hw * 0.78, flank_y - 0.56 * bd_s, croup_y - 1.66 * bd_s, rump_back_z - 2.25 * tlen_s, rump_back_z - 0.16 * tlen_s,
           "rump_white", rot_deg=[-7.0, 0.0, 0.0], piv=[0.0, flank_y + 1.4 * bd_s, rump_back_z - 1.1 * tlen_s]),
        # Flush curved Left & Right bold vertical jet-black M-pattern rump stripes (match exact -7 deg contour!)
        _c(hip_hw * 0.42, hip_hw * 0.75, flank_y - 0.44 * bd_s, croup_y - 1.80 * bd_s, rump_back_z - 1.10 * tlen_s, rump_back_z - 0.08 * tlen_s,
           "rump_stripe_black", rot_deg=[-7.0, 0.0, 0.0], piv=[0.0, flank_y + 1.4 * bd_s, rump_back_z - 1.1 * tlen_s]),
        _c(-hip_hw * 0.75, -hip_hw * 0.42, flank_y - 0.44 * bd_s, croup_y - 1.80 * bd_s, rump_back_z - 1.10 * tlen_s, rump_back_z - 0.08 * tlen_s,
           "rump_stripe_black", rot_deg=[-7.0, 0.0, 0.0], piv=[0.0, flank_y + 1.4 * bd_s, rump_back_z - 1.1 * tlen_s]),
        # Tucked cream groin underside flowing smoothly into rear flank
        _c(-hip_hw * 0.76, hip_hw * 0.76, flank_y - 0.25 * bd_s, flank_y + 1.22 * bd_s, 3.80 * tlen_s, rump_back_z - 2.15 * tlen_s, "belly_cream"),
    ]

    # Sculpted Fluffy Tapered Impala Tail (carries the crisp center black stripe of the "M" + snowy white tip!)
    tail_piv = [0.0, croup_y - 1.78 * bd_s, rump_back_z - 0.14 * tlen_s]
    tail_len1 = 2.75 * bd_s
    tail_len2 = 2.30 * bd_s
    tail_base_cubes = [
        # Upper fluffy tail root
        _c(-0.80 * bw_s, 0.80 * bw_s, tail_piv[1] - tail_len1 * 0.56, tail_piv[1] + 0.26, tail_piv[2] - 0.26, tail_piv[2] + 0.56,
           "tail_white", rot_deg=[8.0, 0.0, 0.0], piv=tail_piv),
        # Mid-tail white plume
        _c(-0.88 * bw_s, 0.88 * bw_s, tail_piv[1] - tail_len1 - 0.04, tail_piv[1] - tail_len1 * 0.40, tail_piv[2] - 0.24, tail_piv[2] + 0.62,
           "tail_white", rot_deg=[6.0, 0.0, 0.0], piv=tail_piv),
        # Crisp center jet-black dorsal M-stripe
        _c(-0.42 * bw_s, 0.42 * bw_s, tail_piv[1] - tail_len1, tail_piv[1] + 0.20, tail_piv[2] + 0.16, tail_piv[2] + 0.68,
           "rump_stripe_black", rot_deg=[6.5, 0.0, 0.0], piv=tail_piv),
    ]
    tail_tip_piv = [0.0, tail_piv[1] - tail_len1, tail_piv[2] + 0.32]
    tail_tip_cubes = [
        # Tapering lower white feather plume
        _c(-0.72 * bw_s, 0.72 * bw_s, tail_tip_piv[1] - tail_len2 * 0.68, tail_tip_piv[1] + 0.18, tail_tip_piv[2] - 0.26, tail_tip_piv[2] + 0.44,
           "tail_white", rot_deg=[2.5, 0.0, 0.0], piv=tail_tip_piv),
        # Tapering jet-black dorsal stripe stopping cleanly above snowy tip
        _c(-0.30 * bw_s, 0.30 * bw_s, tail_tip_piv[1] - tail_len2 * 0.58, tail_tip_piv[1] + 0.14, tail_tip_piv[2] + 0.06, tail_tip_piv[2] + 0.50,
           "rump_stripe_black", rot_deg=[2.5, 0.0, 0.0], piv=tail_tip_piv),
        # Delicate pointed pure-white tail tip tuft!
        _c(-0.46 * bw_s, 0.46 * bw_s, tail_tip_piv[1] - tail_len2, tail_tip_piv[1] - tail_len2 * 0.56, tail_tip_piv[2] - 0.16, tail_tip_piv[2] + 0.34,
           "tail_white", rot_deg=[1.0, 0.0, 0.0], piv=tail_tip_piv),
    ]

    # =========================================================================
    # 2. SILKY TAPERING SWAN NECK: neck_base -> neck_mid (3 smooth slices/bone — ZERO collar step!)
    # =========================================================================
    neck_rad = math.radians(NECK_PITCH)
    neck_total_l = 8.4 * neck_ls
    neck_p0 = [0.0, belly_y + 4.35 * bd_s, chest_front_z + 1.55 * tlen_s]
    neck_dir = [0.0, math.sin(neck_rad), -math.cos(neck_rad)]
    neck_p1 = [neck_p0[k] + neck_dir[k] * (neck_total_l * 0.52) for k in range(3)]
    neck_p2 = [neck_p0[k] + neck_dir[k] * neck_total_l for k in range(3)]

    n_hw0 = 2.38 * neck_ws; n_hd0 = 2.56 * neck_ws
    n_hw1 = 1.88 * neck_ws; n_hd1 = 2.02 * neck_ws
    n_hw2 = 1.50 * neck_ws; n_hd2 = 1.62 * neck_ws

    fwd_n = [0.0, -math.cos(neck_rad), -math.sin(neck_rad)]
    bck_n = [0.0,  math.cos(neck_rad),  math.sin(neck_rad)]

    def _neck_segment_cubes(pa, pb, hwa, hda, hwb, hdb, is_base=False):
        out = []
        # 3 smoothly tapering golden-tan neck core slices (eliminates the abrupt mid-neck collar!)
        for i, (t0, t1) in enumerate(((0.00, 0.38), (0.34, 0.70), (0.66, 1.00))):
            tm = 0.5 * (t0 + t1)
            a = [pa[k] + (pb[k] - pa[k]) * t0 for k in range(3)]
            b = [pa[k] + (pb[k] - pa[k]) * t1 for k in range(3)]
            eps = 0.015 * (i % 2)
            hwm = hwa + (hwb - hwa) * tm - eps
            hdm = hda + (hdb - hda) * tm - eps
            ps = (0.95 if is_base else 0.42) if i == 0 else 0.10
            pe = (0.45 if is_base else 0.55) if i == 2 else 0.10
            out.append(_seg_box(a, b, hwm, hdm, "neck_tan", up_hint=(0.0, 0.0, 1.0), pad_start=ps, pad_end=pe))
        # 2 smoothly tapering cream-white front throat stripe slices + rufous dorsal nape slices
        for i, (t0, t1) in enumerate(((0.00, 0.54), (0.48, 1.00))):
            tm = 0.5 * (t0 + t1)
            a = [pa[k] + (pb[k] - pa[k]) * t0 for k in range(3)]
            b = [pa[k] + (pb[k] - pa[k]) * t1 for k in range(3)]
            hwm = hwa + (hwb - hwa) * tm
            hdm = hda + (hdb - hda) * tm
            hda_i = hda + (hdb - hda) * t0
            hdb_i = hda + (hdb - hda) * t1
            ps = (1.08 if is_base else 0.35) if i == 0 else 0.08
            pe = (0.35 if is_base else 0.48) if i == 1 else 0.08
            out.append(_seg_box(
                [a[k] + fwd_n[k] * (hda_i * 0.62) for k in range(3)],
                [b[k] + fwd_n[k] * (hdb_i * 0.62) for k in range(3)],
                hwm * 0.62 - 0.01 * i, hdm * 0.44 - 0.01 * i, "throat_cream",
                up_hint=(0.0, 0.0, 1.0), pad_start=ps, pad_end=pe
            ))
            out.append(_seg_box(
                [a[k] + bck_n[k] * (hda_i * 0.54) for k in range(3)],
                [b[k] + bck_n[k] * (hdb_i * 0.54) for k in range(3)],
                hwm * 0.72 - 0.01 * i, hdm * 0.50 - 0.01 * i, "dorsal_chestnut",
                up_hint=(0.0, 0.0, 1.0), pad_start=ps, pad_end=pe
            ))
        return out

    neck_base_cubes = _neck_segment_cubes(neck_p0, neck_p1, n_hw0, n_hd0, n_hw1, n_hd1, is_base=True)
    neck_mid_cubes  = _neck_segment_cubes(neck_p1, neck_p2, n_hw1, n_hd1, n_hw2, n_hd2, is_base=False)

    # =========================================================================
    # 3. HYBRID SCULPTED ANTELOPE HEAD (v8 Pass 2: Gently Stepped Forehead Dome,
    #    Lush Hollow-Cupped Almond Ears, Exact Inward-Tapered Snout & 0-deg Eyes!)
    # =========================================================================
    hp = [0.0, neck_p2[1] + 0.36 * head_s, neck_p2[2] + 0.08 * head_s]
    cr_z0 = hp[2] - 1.85 * head_s    # orbital front plane where eyes sit
    cr_z1 = hp[2] + 1.48 * head_s    # rounded occiput behind neck

    def _hz(dz):
        if dz < -1.85:
            return hp[2] + (-1.85 + (dz + 1.85) * muz_s) * head_s
        return hp[2] + dz * head_s

    eye_z       = cr_z0
    eye_y       = hp[1] + 1.16 * head_s
    brow_y0     = eye_y + 0.44 * head_s     # +1.60 underside of overhanging white brow
    brow_y1     = eye_y + 0.96 * head_s     # +2.12 sleek white brow top (NOT thick goggles!)
    crown_top_y = hp[1] + 3.04 * head_s     # apex of gently stepped sculpted forehead dome
    cr_y1       = crown_top_y

    orbit_hw      = 2.12 * head_s   # sleek skull width at eye sockets
    brow_hw       = 2.24 * head_s   # 3D overhanging white brow juts crisply over eye
    snout_base_hw = 1.38 * head_s   # snout width between inner edges of eyes
    muz_hw        = 0.96 * head_s   # dainty petite white muzzle half-width

    muz_z_back  = _hz(-4.52)
    snout_z     = _hz(-5.56)
    snout_y_top = hp[1] + 0.06 * head_s
    snout_y_bot = hp[1] - 1.06 * head_s
    snout_y     = 0.5 * (snout_y_top + snout_y_bot)

    face_meta = {
        "eye_y": eye_y, "eye_z": eye_z, "cr_hw": orbit_hw,
        "cr_z0": cr_z0, "snout_z": snout_z, "snout_y": snout_y,
        "snout_y_top": snout_y_top, "snout_y_bot": snout_y_bot,
        "head_s": head_s, "muz_s": muz_s,
    }
    head_extra = {"_face": face_meta, "_texels": 6.0}

    def _hf(c_dict):
        c_dict.update(head_extra)
        return c_dict

    head_cubes = []

    # -------------------------------------------------------------------------
    # ZONE 1: Sleek Tapered Cranium Core + Gently Stepped Forehead-to-Horn Dome
    # -------------------------------------------------------------------------
    # 1A. Tapered Cranium Core (widest at eye orbits, tapering cleanly into slender neck!)
    head_cubes.append(_hf(_c(
        -2.04 * head_s, 2.04 * head_s,
        eye_y - 0.62 * head_s, brow_y0 + 0.34 * head_s,
        cr_z0 + 0.06 * head_s, _hz(+1.02),
        "head_cranium"
    )))
    # Mid-cheek tier (steps cleanly inward below eyes — sleek antelope diamond face!)
    head_cubes.append(_hf(_c(
        -1.84 * head_s, 1.84 * head_s,
        hp[1] - 0.56 * head_s, eye_y - 0.46 * head_s,
        cr_z0 + 0.02 * head_s, _hz(+1.10),
        "head_cranium"
    )))
    # Lower cheek-to-throat join (matches slender 1.56 px neck cleanly!)
    head_cubes.append(_hf(_c(
        -1.60 * head_s, 1.60 * head_s,
        hp[1] - 1.44 * head_s, hp[1] - 0.42 * head_s,
        _hz(-1.56), _hz(+0.98),
        "head_cranium"
    )))
    # Rounded rear occiput & sloped upper-back nape bevel
    head_cubes.append(_hf(_c(
        -1.76 * head_s, 1.76 * head_s,
        hp[1] - 0.90 * head_s, brow_y1 + 0.24 * head_s,
        _hz(+0.88), cr_z1,
        "head_cranium"
    )))
    head_cubes.append(_hf(_c(
        -1.36 * head_s, 1.36 * head_s,
        brow_y0 + 0.20 * head_s, crown_top_y - 0.16 * head_s,
        _hz(+0.78), cr_z1 - 0.08 * head_s,
        "forehead_crown", rot_deg=[-14.0, 0.0, 0.0], piv=[0.0, brow_y1 + 0.16 * head_s, _hz(+1.06)]
    )))

    # 1B. Gently Sculpted Multi-Row Stepped Forehead Dome Leading Smoothly into the Horns!
    # Row 1 (Lower Forehead between brows): warm arched voxel bridge between the 3D white brows
    head_cubes.append(_hf(_c(
        -1.34 * head_s, 1.34 * head_s,
        brow_y0 - 0.10 * head_s, brow_y1 + 0.10 * head_s,
        _hz(-1.78), _hz(+0.92),
        "forehead_step"
    )))
    head_cubes.append(_hf(_c(
        -0.78 * head_s, 0.78 * head_s,
        brow_y0 + 0.04 * head_s, brow_y1 + 0.30 * head_s,
        _hz(-1.72), _hz(+0.96),
        "forehead_step"
    )))
    # Row 2 (Mid-Forehead Sculpted Arch — visible stepped voxel dome rising gently toward horns!)
    for s in (1, -1):
        # Warm tan temple cradling behind each white brow & into the ear base
        head_cubes.append(_hf(_c(
            s * 1.42 * head_s, s * 1.98 * head_s,
            brow_y0 + 0.02 * head_s, brow_y1 + 0.20 * head_s,
            _hz(-0.90), _hz(+0.90),
            "head_cranium"
        )))
        # Outer sculpted forehead shoulder stepping up & back behind white brow
        head_cubes.append(_hf(_c(
            s * 1.06 * head_s, s * 1.60 * head_s,
            brow_y1 - 0.08 * head_s, brow_y1 + 0.38 * head_s,
            _hz(-1.34), _hz(+0.98),
            "forehead_step"
        )))
        # Mid-inner sculpted forehead rib stepping up again
        head_cubes.append(_hf(_c(
            s * 0.54 * head_s, s * 1.12 * head_s,
            brow_y1 + 0.08 * head_s, brow_y1 + 0.58 * head_s,
            _hz(-1.38), _hz(+1.00),
            "forehead_step"
        )))
    # Central proud forehead crest rib arching gracefully up toward the horn pedicels!
    head_cubes.append(_hf(_c(
        -0.58 * head_s, 0.58 * head_s,
        brow_y1 + 0.14 * head_s, brow_y1 + 0.74 * head_s,
        _hz(-1.42), _hz(+0.98),
        "forehead_crown"
    )))
    # Row 3 (Upper Crown Terrace & Horn Root Pedicels right behind the sculpted forehead arch!)
    head_cubes.append(_hf(_c(
        -1.26 * head_s, 1.26 * head_s,
        brow_y1 + 0.38 * head_s, crown_top_y - 0.06 * head_s,
        _hz(-0.82), _hz(+1.08),
        "forehead_crown"
    )))
    head_cubes.append(_hf(_c(
        -0.62 * head_s, 0.62 * head_s,
        brow_y1 + 0.56 * head_s, crown_top_y + 0.12 * head_s,
        _hz(-0.88), _hz(+0.94),
        "forehead_crown"
    )))
    # Left & Right Horn Pedicel Fur Pads (solidly cradle & seal ALL 4 corners of the horn roots from 360 deg!)
    for s in (1, -1):
        head_cubes.append(_hf(_c(
            s * 0.14 * head_s, s * 1.44 * head_s,
            crown_top_y - 0.72 * head_s, crown_top_y + 0.08 * head_s,
            _hz(-0.72), _hz(+1.12),
            "forehead_crown"
        )))

    # -------------------------------------------------------------------------
    # ZONE 2: Sleek 3D Overhanging Snowy-White Brows + Exact 0-deg Corner Eyes
    # -------------------------------------------------------------------------
    for s in (1, -1):
        # Sleek 3D overhanging snowy-white brow ledge directly above each eye!
        head_cubes.append(_hf(_c(
            s * 1.32 * head_s, s * brow_hw,
            brow_y0, brow_y1 - 0.04 * head_s,
            cr_z0 - 0.22 * head_s, _hz(-0.92),
            "brow_hood"
        )))
        # Subtle beveled upper-inner white brow step (soft sculpted top edge!)
        head_cubes.append(_hf(_c(
            s * 1.30 * head_s, s * 1.98 * head_s,
            brow_y1 - 0.12 * head_s, brow_y1 + 0.06 * head_s,
            cr_z0 - 0.10 * head_s, _hz(-0.96),
            "brow_hood"
        )))
        # Compact 3D snowy-white under-eye cheek accent tucked right beneath the glossy eye!
        head_cubes.append(_hf(_c(
            s * 1.54 * head_s, s * (orbit_hw - 0.04 * head_s),
            eye_y - 0.78 * head_s, eye_y - 0.42 * head_s,
            cr_z0 - 0.02 * head_s, cr_z0 + 0.68 * head_s,
            "brow_hood"
        )))
        # Crisp velvety-black rear lash accent tucked behind the eye under the white brow
        head_cubes.append(_hf(_c(
            s * 1.92 * head_s, s * (orbit_hw + 0.01 * head_s),
            eye_y + 0.08 * head_s, eye_y + 0.42 * head_s,
            cr_z0 + 0.72 * head_s, cr_z0 + 1.24 * head_s,
            "eye_liner"
        )))

    # Normal 0-deg Corner-Set Glossy Eyes (`pupil_l`/`pupil_r`) + Hidden Blink Lids (`lid_l`/`lid_r`)
    eye_hw = orbit_hw
    lid_l_cubes, lid_r_cubes = [], []
    pup_l_cubes, pup_r_cubes = [], []
    for s, l_list, p_list in ((1, lid_l_cubes, pup_l_cubes), (-1, lid_r_cubes, pup_r_cubes)):
        # Glossy jet-black corner eye tucked naturally beneath the overhanging 3D white brow!
        p_list.append(_hf(_c(
            s * (snout_base_hw - 0.02 * head_s), s * (orbit_hw + 0.02 * head_s),
            eye_y - 0.44 * head_s, eye_y + 0.44 * head_s,
            cr_z0 - 0.09 * head_s, cr_z0 + 0.76 * head_s,
            "eye_dark"
        )))
        # Flush axis-aligned blink eyelid hidden 100% inside the white brow block at rest!
        l_list.append(_hf(_c(
            s * (snout_base_hw + 0.04 * head_s), s * (orbit_hw - 0.04 * head_s),
            brow_y0 + 0.04 * head_s, brow_y1 - 0.08 * head_s,
            cr_z0 - 0.02 * head_s, cr_z0 + 0.72 * head_s,
            "eye_lid"
        )))

    # -------------------------------------------------------------------------
    # ZONE 3: Hybrid Smooth-Sloped Tapered Snout + Petite Muzzle + 3D V-Nose
    # -------------------------------------------------------------------------
    # 3A. Solid tapered inner snout core (stays strictly BELOW the sloped nasal bridge — zero bumps!)
    head_cubes.append(_hf(_c(
        -0.88 * head_s, 0.88 * head_s,
        snout_y_bot + 0.08 * head_s, hp[1] + 0.24 * head_s,
        muz_z_back - 0.04 * head_s, cr_z0 + 0.42 * head_s,
        "head_cheek", rot_deg=[-11.0, 0.0, 0.0], piv=[0.0, hp[1] - 0.40 * head_s, _hz(-3.18)]
    )))

    # 3B. Ultra-Smooth Continuous ~36-deg Sloped Nasal Bridge (3 aligned slices along ONE straight ray!)
    br_a = [0.0, brow_y1 - 0.08 * head_s, _hz(-1.62)]
    br_b = [0.0, snout_y_top + 0.06 * head_s, muz_z_back - 0.04 * head_s]
    bridge_slices = [
        (0.00, 0.38, 1.22 * head_s, 0.42 * head_s),
        (0.34, 0.70, 1.07 * head_s, 0.40 * head_s),
        (0.66, 1.00, 0.93 * head_s, 0.38 * head_s),
    ]
    for i_br, (t0, t1, bhw, bhd) in enumerate(bridge_slices):
        pa = [br_a[k] + (br_b[k] - br_a[k]) * t0 for k in range(3)]
        pb = [br_a[k] + (br_b[k] - br_a[k]) * t1 for k in range(3)]
        pa[1] -= bhd * 0.20 + i_br * 0.008 * head_s
        pb[1] -= bhd * 0.20 + i_br * 0.008 * head_s
        head_cubes.append(_orient_prism(
            pa, pb, bhw, bhd, "snout_bridge",
            up_hint=(0.0, 1.0, 0.0), pad_start=0.14 if i_br == 0 else 0.06, pad_end=0.10, extra=head_extra
        ))

    # 3C. Exact Mathematically Inward-Tapered Snout Cheek Walls (flush below nasal bridge — ZERO bumps!)
    #     Both lower & upper cheek slabs share the EXACT outer taper plane from (±1.56, cr_z0) to (±0.95, muz_z_back)
    #     while staying strictly below the straight nasal bridge line in Side Profile!
    for s in (1, -1):
        # Lower cheek wall: pitched smoothly along sleek lower jawline (top stays safely below snout_y_top!)
        p_back  = [s * 1.56 * head_s, hp[1] - 0.34 * head_s, cr_z0 + 0.16 * head_s]
        p_front = [s * 0.95 * head_s, snout_y - 0.02 * head_s, muz_z_back - 0.04 * head_s]
        z_neg = unit([p_front[k] - p_back[k] for k in range(3)])
        z_ax  = [-z_neg[0], -z_neg[1], -z_neg[2]]
        x_ax  = unit(cross([0.0, 1.0, 0.0], z_ax))
        y_ax  = unit(cross(z_ax, x_ax))
        chk_rot = rot(from_axes(x_ax, y_ax, z_ax))
        chk_len = vlen(vsub(p_front, p_back))
        chk_thick = 0.56 * head_s
        out_dir = [s * x_ax[k] for k in range(3)]
        if out_dir[0] * s < 0.0:
            out_dir = [-out_dir[0], -out_dir[1], -out_dir[2]]
        mid_outer = [0.5 * (p_back[k] + p_front[k]) for k in range(3)]
        chk_mid = [mid_outer[k] - out_dir[k] * (chk_thick * 0.5) for k in range(3)]
        chk_hh = 0.62 * head_s
        lo = [chk_mid[0] - chk_thick * 0.5, chk_mid[1] - chk_hh, chk_mid[2] - chk_len * 0.52]
        hi = [chk_mid[0] + chk_thick * 0.5, chk_mid[1] + chk_hh, chk_mid[2] + chk_len * 0.52]
        head_cubes.append(_hf(rot_cube(lo, hi, "head_cheek", rotation=list(chk_rot), pivot=chk_mid)))

        # Upper sloped cheek shoulder: runs PARALLEL to the 36-deg nasal bridge directly beneath it!
        # Holds BOTH the unbroken diagonal white brow chevron & the full ~45-deg velvety-black tear-stripe!
        p_ub = [s * 1.56 * head_s, eye_y + 0.16 * head_s, cr_z0 + 0.10 * head_s]
        p_uf = [s * 0.96 * head_s, snout_y_top - 0.34 * head_s, muz_z_back + 0.02 * head_s]
        zu_neg = unit([p_uf[k] - p_ub[k] for k in range(3)])
        zu_ax  = [-zu_neg[0], -zu_neg[1], -zu_neg[2]]
        xu_ax  = unit(cross([0.0, 1.0, 0.0], zu_ax))
        yu_ax  = unit(cross(zu_ax, xu_ax))
        uch_rot = rot(from_axes(xu_ax, yu_ax, zu_ax))
        uch_len = vlen(vsub(p_uf, p_ub))
        uch_thick = 0.52 * head_s
        uout = [s * xu_ax[k] for k in range(3)]
        if uout[0] * s < 0.0:
            uout = [-uout[0], -uout[1], -uout[2]]
        umid_out = [0.5 * (p_ub[k] + p_uf[k]) for k in range(3)]
        uch_mid = [umid_out[k] - uout[k] * (uch_thick * 0.485) for k in range(3)]
        uch_hh = 0.52 * head_s
        ulo = [uch_mid[0] - uch_thick * 0.5, uch_mid[1] - uch_hh, uch_mid[2] - uch_len * 0.52]
        uhi = [uch_mid[0] + uch_thick * 0.5, uch_mid[1] + uch_hh, uch_mid[2] + uch_len * 0.52]
        head_cubes.append(_hf(rot_cube(ulo, uhi, "head_cheek", rotation=list(uch_rot), pivot=uch_mid)))

    # 3D. Petite Dainty Snowy-White Muzzle Cap + Flush Top-Muzzle Slope Bevel
    head_cubes.append(_hf(_c(
        -muz_hw, muz_hw,
        snout_y_bot, snout_y_top + 0.08 * head_s,
        snout_z, muz_z_back + 0.22 * head_s,
        "snout_tip"
    )))
    # Sloped white nasal bevel connecting the rufous bridge smoothly onto the white muzzle top
    head_cubes.append(_hf(_c(
        -(muz_hw - 0.04 * head_s), (muz_hw - 0.04 * head_s),
        snout_y_top - 0.18 * head_s, snout_y_top + 0.16 * head_s,
        snout_z + 0.08 * head_s, muz_z_back + 0.34 * head_s,
        "snout_tip", rot_deg=[30.0, 0.0, 0.0], piv=[0.0, snout_y_top + 0.04 * head_s, snout_z + 0.20 * head_s]
    )))

    # 3E. Crisp High-Set 4-Tier Sculpted 3D Velvety-Black V-Nose Rhinarium (hugs top-front muzzle corner!)
    head_cubes.append(_hf(_c(
        -0.78 * head_s, 0.78 * head_s,
        snout_y + 0.12 * head_s, snout_y_top + 0.12 * head_s,
        snout_z - 0.11 * head_s, snout_z + 0.20 * head_s,
        "nose_black"
    )))
    head_cubes.append(_hf(_c(
        -0.56 * head_s, 0.56 * head_s,
        snout_y - 0.10 * head_s, snout_y + 0.14 * head_s,
        snout_z - 0.10 * head_s, snout_z + 0.16 * head_s,
        "nose_black"
    )))
    head_cubes.append(_hf(_c(
        -0.32 * head_s, 0.32 * head_s,
        snout_y - 0.28 * head_s, snout_y - 0.06 * head_s,
        snout_z - 0.09 * head_s, snout_z + 0.14 * head_s,
        "nose_black"
    )))
    head_cubes.append(_hf(_c(
        -0.14 * head_s, 0.14 * head_s,
        snout_y - 0.42 * head_s, snout_y - 0.24 * head_s,
        snout_z - 0.08 * head_s, snout_z + 0.12 * head_s,
        "nose_black"
    )))

    # 3F. Sleek Tucked Lower Jaw & Petite Cream Chin (zero bulky side-profile jaw box!)
    jaw_piv = [0.0, hp[1] - 1.20 * head_s, _hz(-1.58)]
    jaw_z_tip = snout_z + 0.38 * head_s
    jaw_cubes = [
        _hf(_seg_box(
            [0.0, hp[1] - 1.36 * head_s, _hz(-1.26)],
            [0.0, snout_y_bot - 0.16 * head_s, jaw_z_tip + 0.44 * head_s],
            0.80 * head_s, 0.32 * head_s, "head_cheek", up_hint=(0.0, 1.0, 0.0), pad_start=0.22, pad_end=0.08
        )),
        _hf(_c(-0.74 * head_s, 0.74 * head_s,
               snout_y_bot - 0.38 * head_s, snout_y_bot + 0.02 * head_s,
               jaw_z_tip, jaw_z_tip + 1.24 * head_s, "muzzle_cream")),
    ]
    tongue_piv = [0.0, jaw_piv[1] + 0.08 * head_s, _hz(-2.00)]
    tongue_cubes = [
        _c(-0.36 * head_s, 0.36 * head_s,
           snout_y_bot + 0.02 * head_s, snout_y_bot + 0.28 * head_s,
           jaw_z_tip + 0.56 * head_s, _hz(-1.95), "tongue_pink"),
    ]

    # -------------------------------------------------------------------------
    # ZONE 4: LUSH COMPACT SCULPTED HOLLOW-CUPPED ALMOND EARS (~19 cubes/ear!)
    #   Pass 2 polish:
    #     - Balanced 4.35 px almond leaf (~24% taller vertically than Pass 1, zero mouse-ear look!)
    #     - Sweeps gracefully at ~33 deg beside the lower horn rings
    #     - Solid flush back-shell + deeply overlapping stepped lower rim (ZERO sawtooth gaps!)
    #     - Golden-tan outer rim + warm buff-cream inner lip + deeply recessed dusty-peach-to-cream bowl!
    # -------------------------------------------------------------------------
    ear_piv_l = [ 1.94 * head_s, hp[1] + 1.82 * head_s, _hz(+0.58)]
    ear_piv_r = [-1.94 * head_s, hp[1] + 1.82 * head_s, _hz(+0.58)]
    ear_l_cubes, ear_r_cubes = [], []
    ear_len = 4.35 * ear_s
    for s, piv, elist in ((1, ear_piv_l, ear_l_cubes), (-1, ear_piv_r, ear_r_cubes)):
        # Orthonormal ear frame (U = outward-up ~28 deg, sweeping cleanly BELOW & OUTSIDE the rising horn stems!)
        u_ax = unit([s * 0.870, 0.472, 0.140])
        w_hint = unit([-s * 0.22, 0.05, 0.974])  # inner face (-W) cups ~13 deg forward toward viewer!
        v_ax = unit(cross(w_hint, u_ax)) if s > 0 else unit(cross(u_ax, w_hint))
        if v_ax[1] < 0.0:
            v_ax = [-v_ax[0], -v_ax[1], -v_ax[2]]
        w_ax = unit(cross(u_ax, v_ax)) if s > 0 else unit(cross(v_ax, u_ax))
        if w_ax[2] < 0.0:
            w_ax = [-w_ax[0], -w_ax[1], -w_ax[2]]
        ex = [s * u_ax[k] for k in range(3)]
        ey = v_ax
        ez = unit(cross(ex, ey))
        if ez[2] < 0.0:
            ez = [-ez[0], -ez[1], -ez[2]]
            ey = unit(cross(ez, ex))
        ear_rot = rot(from_axes(ex, ey, ez))

        em_meta = {
            "base": piv, "u_ax": u_ax, "v_ax": v_ax, "w_ax": w_ax,
            "len": ear_len, "s": s,
        }

        def _ebox(u0, u1, v0, v1, w0, w1, part):
            um = 0.5 * (u0 + u1) * ear_s
            vm = 0.5 * (v0 + v1) * ear_s
            wm = 0.5 * (w0 + w1) * ear_s
            hu = 0.5 * abs(u1 - u0) * ear_s
            hv = 0.5 * abs(v1 - v0) * ear_s
            hw = 0.5 * abs(w1 - w0) * ear_s
            mid = [
                piv[k] + u_ax[k] * um + v_ax[k] * vm + w_ax[k] * wm
                for k in range(3)
            ]
            lo = [mid[0] - hu, mid[1] - hv, mid[2] - hw]
            hi = [mid[0] + hu, mid[1] + hv, mid[2] + hw]
            cb = rot_cube(lo, hi, part, rotation=list(ear_rot), pivot=mid)
            cb["_ear"] = em_meta
            cb["_texels"] = 6.0
            return cb

        # 1. Snug golden-tan ear base collar tucked right onto outer temple wall (100% clear of horn roots!)
        elist.append(_ebox(-0.02, 0.76, -0.80, 0.78, -0.26, 0.44, "ear_tan"))

        # 2. Lush Solid Convex Back Shell (4 smoothly stepped overlapping almond slices, ZERO side gaps!)
        elist.append(_ebox(0.40, 1.60, -1.18, 1.24, -0.02, 0.46, "ear_tan"))
        elist.append(_ebox(1.34, 2.60, -1.16, 1.36,  0.02, 0.48, "ear_tan"))
        elist.append(_ebox(2.34, 3.42, -0.78, 1.34, -0.02, 0.44, "ear_tan"))
        elist.append(_ebox(3.16, 4.02, -0.16, 1.24, -0.10, 0.38, "ear_tip_leaf"))

        # 3. Genuinely RECESSED Concave Inner Ear Bowl (tucked DEEP behind the -0.46 front rims!)
        elist.append(_ebox(0.40, 1.58, -0.80, 0.82, -0.02, 0.18, "ear_inner_deep"))
        elist.append(_ebox(1.38, 2.68, -0.78, 0.90, -0.06, 0.16, "ear_inner"))
        elist.append(_ebox(2.48, 3.54, -0.42, 0.88, -0.10, 0.14, "ear_inner_bright"))

        # 4. Thick Sculpted Golden-Tan UPPER RIM (protrudes forward to w = -0.46, seals cleanly to back!)
        elist.append(_ebox(0.30, 1.34,  0.74, 1.24, -0.42, 0.34, "ear_tan"))
        elist.append(_ebox(1.18, 2.40,  0.86, 1.38, -0.48, 0.34, "ear_tan"))
        elist.append(_ebox(2.24, 3.38,  0.88, 1.38, -0.46, 0.30, "ear_tan"))
        elist.append(_ebox(3.22, 4.06,  0.78, 1.28, -0.40, 0.28, "ear_tip_black"))

        # 5. Tightly Overlapping Stepped-Voxel Curved LOWER RIM (warm golden-tan outer + soft buff inner lip!)
        elist.append(_ebox(0.34, 1.24, -1.20, -0.70, -0.38, 0.30, "ear_rim_cream"))
        elist.append(_ebox(1.06, 2.00, -1.26, -0.74, -0.42, 0.30, "ear_rim_cream"))
        elist.append(_ebox(1.82, 2.70, -1.08, -0.56, -0.40, 0.30, "ear_rim_cream"))
        elist.append(_ebox(2.52, 3.30, -0.74, -0.20, -0.38, 0.28, "ear_rim_cream"))
        elist.append(_ebox(3.12, 3.82, -0.28,  0.28, -0.34, 0.26, "ear_rim_cream"))

        # 6. Crisp Corner-Dipped Pointed Black Leaf Apex (outer-upper ~20% corner ONLY!)
        elist.append(_ebox(3.66, 4.18,  0.22,  0.84, -0.34, 0.22, "ear_tip_black"))
        elist.append(_ebox(3.98, 4.38,  0.66,  1.20, -0.26, 0.18, "ear_tip_black"))

    # Male Sweeping Lyre Horns (rooted SOLIDLY inside the sculpted forehead crown, rising cleanly clear of ears!)
    horns_piv = [0.0, crown_top_y - 0.02 * head_s, _hz(+0.18)]
    horns_cubes = _build_lyre_horns(horns_piv[1], horns_piv[2], head_s) if v["has_horns"] else []

    # =========================================================================
    # 4. FOUR SCULPTED ANTELOPE DANCER LEGS (Stage 2: sleek haunches, sculpted
    #    knees & hock points, pencil-slim cannons, tapered socks & cloven hooves!)
    # =========================================================================
    fx = 2.40 * bw_s
    hx = 2.44 * bw_s

    bones = [
        {"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []},
        {"name": "waist", "parent": "root", "pivot": [0.0, torso_mid_y, waist_z], "cubes": waist_cubes},
        {"name": "chest", "parent": "waist", "pivot": [0.0, torso_mid_y, -1.2 * tlen_s], "cubes": chest_cubes},
        {"name": "hips", "parent": "waist", "pivot": [0.0, torso_mid_y, 4.0 * tlen_s], "cubes": hips_cubes},
        {"name": "tail_base", "parent": "hips", "pivot": tail_piv, "cubes": tail_base_cubes},
        {"name": "tail_tip", "parent": "tail_base", "pivot": tail_tip_piv, "cubes": tail_tip_cubes},

        {"name": "neck_base", "parent": "chest", "pivot": neck_p0, "cubes": neck_base_cubes},
        {"name": "neck_mid", "parent": "neck_base", "pivot": neck_p1, "cubes": neck_mid_cubes},
        {"name": "head", "parent": "neck_mid", "pivot": hp, "cubes": head_cubes},
        {"name": "horns", "parent": "head", "pivot": horns_piv, "cubes": horns_cubes},
        {"name": "jaw", "parent": "head", "pivot": jaw_piv, "cubes": jaw_cubes},
        {"name": "tongue", "parent": "jaw", "pivot": tongue_piv, "cubes": tongue_cubes},
        {"name": "ear_l", "parent": "head", "pivot": ear_piv_l, "cubes": ear_l_cubes},
        {"name": "ear_r", "parent": "head", "pivot": ear_piv_r, "cubes": ear_r_cubes},
        {"name": "lid_l", "parent": "head", "pivot": [ eye_hw, eye_y, eye_z], "cubes": lid_l_cubes},
        {"name": "lid_r", "parent": "head", "pivot": [-eye_hw, eye_y, eye_z], "cubes": lid_r_cubes},
        {"name": "pupil_l", "parent": "head", "pivot": [ eye_hw, eye_y, eye_z], "cubes": pup_l_cubes},
        {"name": "pupil_r", "parent": "head", "pivot": [-eye_hw, eye_y, eye_z], "cubes": pup_r_cubes},
    ]

    def _build_hoof_cubes(hx_c, hz_c, hw_s, hd_s, is_hind=False):
        """Sculpted antelope lower ankle: tapering white sock, black rear fetlock tuft & angled cloven hoof (minY=0.0)."""
        tuft_top = hoof_h + (1.52 if is_hind else 1.24) * leg_s
        return [
            # Upper tapering crisp cream-white ankle sock
            _c(hx_c - hw_s * 0.96, hx_c + hw_s * 0.96, hoof_h + 1.05 * leg_s, sock_top + 0.18, hz_c - hd_s * 0.98, hz_c + hd_s * 0.98, "sock_white"),
            # Slender lower white pastern cuff narrowing gracefully into the cloven hoof!
            _c(hx_c - hw_s * 0.88, hx_c + hw_s * 0.88, hoof_h - 0.10, hoof_h + 1.15 * leg_s, hz_c - hd_s * 0.92, hz_c + hd_s * 0.90, "sock_white"),
            # Signature impala black rear fetlock tuft ("melampus" black-heeled gland brush!)
            _c(hx_c - hw_s * 0.56, hx_c + hw_s * 0.56, hoof_h + 0.30, tuft_top, hz_c + hd_s * 0.48, hz_c + hd_s * 1.16,
               "hoof_black", rot_deg=[12.0, 0.0, 0.0], piv=[hx_c, hoof_h + 0.85, hz_c + hd_s * 0.85]),
            # Sleek charcoal cloven hoof heel core (strict minY = 0.000!)
            _c(hx_c - hw_s * 0.94, hx_c + hw_s * 0.94, 0.0, hoof_h, hz_c - hd_s * 0.96, hz_c + hd_s * 0.86, "hoof_black"),
            # Dainty forward-angled cloven hoof toe bevel (strict minY = 0.000!)
            _c(hx_c - hw_s * 0.86, hx_c + hw_s * 0.86, 0.0, hoof_h * 0.82, hz_c - hd_s * 1.24, hz_c - hd_s * 0.52,
               "hoof_black", rot_deg=[16.0, 0.0, 0.0], piv=[hx_c, 0.0, hz_c - hd_s * 1.24]),
        ]

    # --- Forelegs (Left +1, Right -1): sculpted tapering shoulder -> elbow -> carpal knee -> pencil cannon ---
    for tag, s in (("fl", 1), ("fr", -1)):
        p_sh   = [s * (fx + 0.14 * bw_s), belly_y + 2.65 * bd_s, shoulder_z - 0.10 * tlen_s]
        p_elb  = [s * (fx + 0.06 * bw_s), belly_y + 0.05 * bd_s, shoulder_z + 0.18 * tlen_s]
        p_knee = [s * fx,                 knee_y,                shoulder_z - 0.04 * tlen_s]
        p_fet  = [s * (fx - 0.04 * bw_s), sock_top,              shoulder_z - 0.12 * tlen_s]
        p_hof  = [s * (fx - 0.04 * bw_s), hoof_h,                shoulder_z - 0.14 * tlen_s]

        # Cleanly seated inside chest flank socket (|X| <= 3.66 vs chest 3.92) -> ZERO flank phasing in motion!
        upper_c = _limb_segment(p_sh, p_elb, 1.10 * bw_s, 1.54 * bw_s, 0.98 * bw_s, 1.24 * bw_s, "leg_tan", slices=3, pad=0.24)
        fore_c  = _limb_segment(p_elb, p_knee, 0.94 * bw_s, 1.14 * bw_s, 0.78 * bw_s, 0.86 * bw_s, "leg_tan", slices=2, pad=0.20)
        # Subtle sculpted front carpal knee cap
        fore_c.append(_c(
            p_knee[0] - 0.76 * bw_s, p_knee[0] + 0.76 * bw_s,
            p_knee[1] - 0.44 * leg_s, p_knee[1] + 0.48 * leg_s,
            p_knee[2] - 0.94 * bw_s, p_knee[2] + 0.72 * bw_s,
            "leg_tan"
        ))
        can_c   = _limb_segment(p_knee, p_fet, 0.75 * bw_s, 0.82 * bw_s, 0.68 * bw_s, 0.74 * bw_s, "leg_tan", slices=2, pad=0.16)

        hw_s = max(0.42, 0.76 * bw_s)
        hd_s = max(0.45, 0.82 * bw_s)
        hoof_c = _build_hoof_cubes(p_hof[0], p_hof[2], hw_s, hd_s, is_hind=False)

        bones.append({"name": f"leg_{tag}_upper",  "parent": "chest",             "pivot": p_sh,   "cubes": upper_c})
        bones.append({"name": f"leg_{tag}_fore",   "parent": f"leg_{tag}_upper",  "pivot": p_elb,  "cubes": fore_c})
        bones.append({"name": f"leg_{tag}_cannon", "parent": f"leg_{tag}_fore",   "pivot": p_knee, "cubes": can_c})
        bones.append({"name": f"leg_{tag}_hoof",   "parent": f"leg_{tag}_cannon", "pivot": p_fet,  "cubes": hoof_c})

    # --- Hindlegs (Left +1, Right -1): cleanly seated haunch socket -> smooth stifle -> sleek ~29 deg hock -> vertical cannon! ---
    for tag, s in (("hl", 1), ("hr", -1)):
        p_hip  = [s * (hx + 0.08 * bw_s), belly_y + 2.40 * bd_s, hip_z + 1.10 * tlen_s]       # seated cleanly INSIDE hips flank!
        p_stif = [s * (hx + 0.06 * bw_s), belly_y - 0.05 * bd_s, hip_z + 0.82 * tlen_s]       # emerges cleanly below hips flank!
        p_hock = [s * (hx + 0.02 * bw_s), hock_y - 0.60 * leg_s, rump_back_z - 1.80 * tlen_s] # sleek ~29 deg hock right under rump!
        p_fet  = [s * (hx - 0.04 * bw_s), sock_top,              rump_back_z - 2.30 * tlen_s] # slender near-vertical cannon!
        p_hof  = [s * (hx - 0.04 * bw_s), hoof_h,                rump_back_z - 2.40 * tlen_s]

        # Trimmed athletic thigh seated strictly inside hips' X=3.88 flank wall (|X| <= 3.58) so it NEVER phases through hips!
        thigh_c = _limb_segment(p_hip, p_stif, 1.06 * bw_s, 1.56 * bw_s, 0.98 * bw_s, 1.32 * bw_s, "leg_tan", slices=3, pad=0.22)
        # Sculpted 3-slice tapered gaskin sweeping cleanly back to the angular hock joint
        gask_c  = _limb_segment(p_stif, p_hock, 0.96 * bw_s, 1.24 * bw_s, 0.75 * bw_s, 0.90 * bw_s, "leg_tan", slices=3, pad=0.24)
        # Crisp sculpted calcaneal hock point jutting cleanly back at the hock corner!
        gask_c.append(_c(
            p_hock[0] - 0.72 * bw_s, p_hock[0] + 0.72 * bw_s,
            p_hock[1] - 0.48 * leg_s, p_hock[1] + 0.52 * leg_s,
            p_hock[2] - 0.64 * bw_s, p_hock[2] + 0.98 * bw_s,
            "leg_tan", rot_deg=[12.0, 0.0, 0.0], piv=p_hock
        ))
        # Pencil-slim lower cannon bone
        can_c   = _limb_segment(p_hock, p_fet, 0.74 * bw_s, 0.82 * bw_s, 0.68 * bw_s, 0.74 * bw_s, "leg_tan", slices=2, pad=0.18)

        hw_s = max(0.42, 0.76 * bw_s)
        hd_s = max(0.45, 0.82 * bw_s)
        hoof_c = _build_hoof_cubes(p_hof[0], p_hof[2], hw_s, hd_s, is_hind=True)

        bones.append({"name": f"leg_{tag}_thigh",  "parent": "hips",              "pivot": p_hip,  "cubes": thigh_c})
        bones.append({"name": f"leg_{tag}_gaskin", "parent": f"leg_{tag}_thigh",  "pivot": p_stif, "cubes": gask_c})
        bones.append({"name": f"leg_{tag}_cannon", "parent": f"leg_{tag}_gaskin", "pivot": p_hock, "cubes": can_c})
        bones.append({"name": f"leg_{tag}_hoof",   "parent": f"leg_{tag}_cannon", "pivot": p_fet,  "cubes": hoof_c})

    return bones


# ---------------------------------------------------------------------------
# Stage 1 Painter: Clean Matte Plain-3D-Shape Colour Blocking
# ---------------------------------------------------------------------------
STAGE1_COLORS = {
    "dorsal_chestnut":   (152, 86, 42),   # warm rufous-chestnut dorsal saddle
    "flank_tan":         (192, 126, 70),  # golden-tan athletic flank
    "chest_tan":         (186, 120, 66),  # chest prow
    "neck_tan":          (184, 118, 64),  # graceful neck sides
    "head_tan":          (190, 122, 68),  # refined face & bridge
    "head_cranium":      (190, 122, 68),  # sleek tapered cranium & cheeks
    "head_cheek":        (190, 122, 68),  # sculpted angled snout cheeks
    "head_orbit":        (190, 122, 68),  # orbital eye-and-brow cheek wall
    "cheek_bevel":       (190, 122, 68),  # angled cheek-to-muzzle bevel plane
    "forehead_step":     (188, 118, 64),  # warm sunlit sculpted forehead tier
    "forehead_crown":    (174, 104, 52),  # rich warm russet-ochre crown into horn roots
    "snout_bridge":      (172, 102, 50),  # sleek sloped warm russet nasal bridge
    "snout_tip":         (244, 236, 224), # cream-white dainty 3D muzzle cap
    "snout_lip":         (240, 230, 214), # cream upper-lip wrap
    "brow_hood":         (246, 240, 230), # snowy-white 3D overhanging brow block
    "leg_tan":           (188, 122, 68),  # dancer legs
    "belly_cream":       (238, 226, 208), # bright cream underbelly
    "throat_cream":      (240, 228, 210), # crisp vertical throat stripe
    "muzzle_cream":      (240, 230, 214), # dainty cream muzzle & chin
    "face_white":        (246, 240, 230), # diagonal eyebrow stripe
    "rump_white":        (244, 238, 228), # iconic white rump shield
    "tail_white":        (244, 238, 228), # white tail feathering
    "sock_white":        (238, 230, 216), # clean white ankle cuffs
    "ear_tan":           (188, 120, 68),  # tawny ear back & sculpted upper rim
    "ear_leaf_upper":    (188, 120, 68),  # tapering upper outer leaf
    "ear_rim_cream":     (238, 216, 190), # stepped lower ear rim (cream front, tan outer!)
    "ear_inner_deep":    (208, 170, 142), # deep cozy recessed inner ear hollow shadow
    "ear_inner":         (232, 202, 174), # warm mid recessed inner ear bowl
    "ear_inner_bright":  (246, 228, 204), # bright pale cream outer inner ear rim fur
    "ear_tip_leaf":      (188, 120, 68),  # outer tip shell (dips black at corner!)
    "ear_tip_black":     (24, 20, 18),    # crisp corner-dipped jet-black ear tips
    "rump_stripe_black": (28, 24, 22),    # bold vertical "M" stripes
    "eye_liner":         (20, 16, 14),    # velvety black tear-stripe eyeliner
    "eye_dark":          (14, 11, 10),    # glossy liquid-black eye
    "eye_lid":           (246, 240, 230), # flush snowy lid tucked in brow
    "nose_black":        (20, 17, 15),    # velvety black 3D rhinarium V-nose
    "hoof_black":        (36, 32, 30),    # sleek charcoal cloven hooves
    "horn_ridge":        (116, 98, 88),   # smoky grey-brown annuli ridges
    "horn_groove":       (78, 66, 60),    # darker horn grooves
    "horn_tip":          (46, 40, 38),    # dark slender horn tips
    "tongue_pink":       (204, 116, 120), # tucked grazing tongue
}


def paint_impala_stage1(c, face, px, py, pz):
    part = c.get("_part", "flank_tan")
    base = STAGE1_COLORS.get(part, (188, 122, 68))
    fm = c.get("_face")
    em = c.get("_ear")

    # Sculpted Compact Hollow-Cupped Almond Ears — real 3D recessed cream bowl + stepped tan/cream rim + black tip!
    if em is not None:
        eb = em["base"]
        ua = em["u_ax"]
        va = em["v_ax"]
        wa = em["w_ax"]
        el = max(1e-4, em["len"])
        dxp, dyp, dzp = px - eb[0], py - eb[1], pz - eb[2]
        t_u = (dxp * ua[0] + dyp * ua[1] + dzp * ua[2]) / el
        t_v = (dxp * va[0] + dyp * va[1] + dzp * va[2]) / max(1e-4, 1.15 * (el / 3.95))
        t_w = (dxp * wa[0] + dyp * wa[1] + dzp * wa[2])
        tip_diag = t_u + 0.24 * t_v

        if part == "ear_tip_black":
            base = STAGE1_COLORS["ear_tip_black"]
        elif part in ("ear_inner_deep", "ear_inner", "ear_inner_bright"):
            # Smooth recessed hollow shading: warm dusty peach deep inside -> bright pale cream near outer rim!
            t_grad = max(0.0, min(1.0, (t_u - 0.14) / 0.62))
            base = mix((204, 166, 138), (246, 228, 206), t_grad)
            # Subtle upper-rim shadow cast inside top of recessed hollow!
            if t_v > 0.42:
                base = shade(base, 0.90)
        elif part == "ear_rim_cream":
            # Soft warm buff-cream ONLY on the front inner lip; outer/bottom rim blends warmly into golden-tan!
            if face == "north" and t_w < -0.10:
                t_rim = max(0.0, min(1.0, (t_u - 0.14) / 0.68))
                base = mix((218, 184, 152), (238, 214, 188), t_rim)
            elif face == "up" and t_w < -0.04:
                base = (228, 198, 168)
            else:
                base = STAGE1_COLORS["ear_tan"]
            if tip_diag > 0.94 and t_u > 0.80:
                base = STAGE1_COLORS["ear_tip_black"]
        elif part in ("ear_tan", "ear_tip_leaf"):
            base = STAGE1_COLORS["ear_tan"]
            if (tip_diag > 0.90 and t_u > 0.76 and t_v > -0.18) or t_u > 0.93:
                base = STAGE1_COLORS["ear_tip_black"]
            elif face == "down" and t_w < 0.0:
                # Underside of overhanging upper golden rim gets cozy warm shadow
                base = shade(base, 0.88)

    if fm is not None:
        hs = fm["head_s"]
        ms = fm["muz_s"]
        eye_y = fm["eye_y"]
        eye_z = fm["eye_z"]
        sn_y = fm["snout_y"]
        sn_z = fm["snout_z"]
        sn_yt = fm["snout_y_top"]
        sn_yb = fm["snout_y_bot"]
        cr_hw = fm["cr_hw"]
        ax = abs(px)
        # Forward distance from eye center (+dz toward nose, -dz behind eye)
        dz = (eye_z - pz) / hs
        dy = (py - eye_y) / hs

        fur_russet = STAGE1_COLORS["dorsal_chestnut"]
        fur_tan    = STAGE1_COLORS["head_tan"]
        fur_white  = STAGE1_COLORS["face_white"]
        fur_cream  = STAGE1_COLORS["muzzle_cream"]
        liner_blk  = STAGE1_COLORS["eye_liner"]

        # 1A. Tapered Cranium & Sculpted Forehead Steps
        if part == "head_cranium":
            base = fur_tan
            if face == "up" and dy > 0.75:
                base = STAGE1_COLORS["forehead_step"]
            # Clean cream throat transition along bottom front edge of cheek/throat
            if dy < -2.10 and ax < 1.05 * hs and dz > -0.60:
                base = STAGE1_COLORS["throat_cream"]

        elif part in ("forehead_step", "forehead_crown"):
            base = STAGE1_COLORS[part]
            if face == "up":
                base = mix(base, (196, 130, 74), 0.25)

        elif part == "brow_hood":
            base = fur_white
            if face == "down":
                base = shade(fur_white, 0.88)

        # 1B. Hybrid Smooth-Sloped Snout — Warm Rufous Bridge + Unbroken Diagonal Stripes on Angled Cheeks!
        elif part in ("head_cheek", "snout_bridge"):
            if part == "snout_bridge":
                base = fur_russet if face == "up" else mix(fur_russet, fur_tan, 0.35)
            else:
                base = fur_tan

            # Unbroken diagonal snowy-white chevron + velvety-black tear-stripe CONNECTED FLUSH directly underneath!
            slope_dz = dz / max(0.72, ms)
            if part == "head_cheek" and face in ("east", "west") and pz >= sn_z + 1.02 * hs and slope_dz >= -0.22:
                diag_y = 0.44 - 0.74 * max(0.0, slope_dz)
                seam_y = diag_y - 0.24
                # A) Diagonal snowy-white chevron flowing cleanly down from overhanging white brow beside rufous bridge!
                if -0.22 <= slope_dz <= 1.92:
                    band_hi = diag_y + max(0.24, 0.56 - 0.14 * max(0.0, slope_dz))
                    if seam_y <= dy <= band_hi:
                        base = fur_white

                # B) Crisp ~45 deg diagonal velvety-black pre-orbital tear-stripe hugging FLUSH under the white line!
                if -0.10 <= slope_dz <= 1.50:
                    tear_w = 0.46 if slope_dz < 1.08 else max(0.24, 0.46 - 0.52 * (slope_dz - 1.08))
                    if seam_y - tear_w <= dy < seam_y + 0.01:
                        base = liner_blk

        # 3. Petite Snowy-White Muzzle Cap + Smooth Painted V-Edge + Philtrum Cleft!
        elif part == "snout_tip":
            base = STAGE1_COLORS["snout_tip"]
            nx = ax / hs
            ny = (py - sn_y) / hs
            nz = (pz - sn_z) / hs
            if ny < -0.36:
                base = fur_cream
            # Smooth black V-outline backing right behind the 4-tier 3D V-nose!
            if nz <= 0.18 and -0.44 <= ny <= 0.54:
                vt = max(0.0, min(1.0, (ny + 0.44) / 0.94))
                if nx <= 0.08 + 0.68 * (vt ** 0.78):
                    base = (18, 15, 14)
            # Crisp dark vertical philtrum cleft splitting the white upper lip below the V-nose point!
            if nz <= 0.20 and ny <= -0.42 and py >= sn_yb - 0.04 * hs and nx <= 0.07:
                base = (24, 20, 18)

        # 4. Sculpted 4-Tier 3D Velvety-Black V-Nose Rhinarium
        elif part == "nose_black":
            nx = ax / hs
            ny = (py - sn_y) / hs
            nz = (pz - sn_z) / hs
            if 0.24 <= nx <= 0.58 and 0.02 <= ny <= 0.34 and nz <= 0.16:
                base = (8, 7, 7)
            elif ny > 0.34:
                base = (30, 26, 24)
            else:
                base = (18, 15, 14)

        # 5. Normal 0-Deg Corner-Set Glossy Eye (Front -Z catchlight + clean ±X side wrap!)
        elif part == "eye_dark":
            ey = (py - eye_y) / max(1e-4, 0.44 * hs)
            base = (12, 10, 9)
            if face == "north" and 0.12 <= ey <= 0.60 and 1.44 * hs <= ax <= 1.84 * hs:
                return (248, 250, 255)

        # 6. Flush Articulated Eyelid tucked inside white brow
        elif part == "eye_lid":
            if dy < 0.50:
                base = liner_blk
            else:
                base = fur_white

    fac = {"up": 1.06, "down": 0.86, "north": 1.02, "south": 0.94, "east": 0.98, "west": 0.98}.get(face, 1.0)
    return shade(base, fac)


# ---------------------------------------------------------------------------
# Stage 3 Painter: Crisp Savanna Pixel-Art Coat, Annulated Horns & Baked AO
#   Distinct, cohesive savanna looks for Male (Ram), Female (Ewe) & Baby Fawn!
# ---------------------------------------------------------------------------
def _pix_hash(ix, iy, iz, seed=17):
    """Deterministic integer pixel hash in [-1.0 .. +1.0] for crisp Minecraft fur grain."""
    n = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 1274126177) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n / 2147483647.5) - 1.0


def _coat_grain(px, py, pz, sx=4.0, sy=4.0, sz=4.0, amp=0.045, seed=17):
    """Directional pixel-art fur grain multiplier (stretched along hair flow axis)."""
    ix = int(math.floor(px * sx + 0.5))
    iy = int(math.floor(py * sy + 0.5))
    iz = int(math.floor(pz * sz + 0.5))
    return 1.0 + _pix_hash(ix, iy, iz, seed) * amp


# Approved Stage 3 Savanna Palettes:
#   - Look A ("natural", default): Sunlit Natural Tan-Cinnamon three-tone impala coat
#   - Look B ("golden", random herd variant): Uniform Warm Sunlit Golden-Tan coat (shared geo!)
STAGE3_PALETTES = {
    "male": {
        "dorsal":      (184, 112,  56),  # natural sunlit golden-cinnamon buck saddle (Look A)
        "dorsal_deep": (166,  96,  46),  # subtle warm dorsal spine line
        "flank":       (214, 148,  84),  # luminous savanna golden-ochre lateral band
        "chest":       (198, 128,  68),  # warm golden-chestnut chest prow
        "neck":        (196, 126,  66),  # sleek golden-cinnamon swan neck
        "head":        (198, 128,  68),  # sunlit warm antelope face
        "forehead":    (188, 118,  62),  # sculpted golden-russet forehead tiers
        "crown":       (182, 112,  58),  # warm cinnamon crown & horn pedicels
        "bridge":      (178, 108,  54),  # sleek warm rufous dorsal nasal bridge
        "leg":         (198, 130,  72),  # athletic golden-tan dancer legs
        "leg_inner":   (228, 190, 148),  # pale warm buff-cream inner leg coat
        "belly":       (244, 234, 218),  # bright ivory-cream belly & brisket
        "white":       (248, 242, 232),  # snowy-white brow, chevron, muzzle & rump
        "ear_tan":     (194, 124,  70),  # warm golden-tawny ear back & upper rim
        "ear_deep":    (196, 154, 128),  # cozy dusty-rose/taupe recessed ear hollow
        "ear_bright":  (248, 234, 214),  # bright creamy inner ear fur tufts
    },
    "female": {
        "dorsal":      (192, 122,  66),  # warm sunlit honey-cinnamon ewe saddle (Look A)
        "dorsal_deep": (176, 108,  56),  # gentle warm spine line
        "flank":       (218, 154,  92),  # soft luminous savanna-honey flank
        "chest":       (206, 138,  78),  # warm honey chest prow
        "neck":        (206, 136,  78),  # dainty warm tawny neck
        "head":        (206, 138,  80),  # soft sunlit doe face
        "forehead":    (196, 128,  72),  # warm sculpted forehead dome
        "crown":       (190, 120,  66),  # gentle honey-cinnamon hornless crown
        "bridge":      (186, 116,  62),  # sleek warm nasal bridge
        "leg":         (206, 140,  82),  # graceful sandy-tan dancer legs
        "leg_inner":   (234, 198, 160),  # soft pale cream-buff inner legs
        "belly":       (246, 238, 224),  # bright soft cream underbelly
        "white":       (249, 244, 236),  # luminous snowy face & rump markings
        "ear_tan":     (202, 134,  78),  # warm honey-tan ear back
        "ear_deep":    (202, 160, 136),  # soft dusty-rose ear hollow
        "ear_bright":  (250, 236, 218),  # bright creamy inner ear fur
    },
    "fawn": {
        "dorsal":      (202, 134,  78),  # plush warm honey-apricot baby back (Look A)
        "dorsal_deep": (186, 118,  66),  # soft baby spine shading
        "flank":       (224, 164, 108),  # soft velvety apricot-fawn flanks
        "chest":       (218, 154,  98),  # plush baby chest
        "neck":        (216, 152,  96),  # soft warm fawn neck
        "head":        (216, 152,  96),  # sweet warm baby face
        "forehead":    (206, 140,  84),  # soft sculpted baby forehead
        "crown":       (198, 132,  78),  # fluffy baby crown
        "bridge":      (192, 124,  70),  # warm fawn nasal bridge
        "leg":         (214, 152,  96),  # cute gangly sandy-apricot baby legs
        "leg_inner":   (238, 208, 174),  # soft creamy inner baby legs
        "belly":       (248, 240, 226),  # fluffy cream baby belly
        "white":       (250, 246, 238),  # bright baby brow & muzzle
        "ear_tan":     (210, 144,  88),  # soft fawn outer radar ears
        "ear_deep":    (216, 166, 146),  # rosy-warm cozy baby inner ear hollow
        "ear_bright":  (252, 238, 222),  # fluffy cream inner ear tufts
    },
}

# Look B ("golden") overrides — random herd coat variant sharing exact same geo!
GOLDEN_COAT_OVERRIDES = {
    "male": {
        "dorsal":      (198, 128,  70),
        "dorsal_deep": (184, 114,  60),
        "flank":       (216, 152,  90),
        "crown":       (192, 122,  66),
        "bridge":      (188, 118,  62),
    },
    "female": {
        "dorsal":      (206, 138,  80),
        "dorsal_deep": (192, 124,  70),
        "flank":       (222, 160,  98),
        "crown":       (202, 134,  78),
        "bridge":      (196, 128,  72),
    },
    "fawn": {
        "dorsal":      (214, 148,  92),
        "dorsal_deep": (200, 134,  80),
        "flank":       (228, 170, 114),
        "crown":       (208, 144,  88),
        "bridge":      (202, 136,  82),
    },
}


def make_stage3_painter(vname="male", coat="natural"):
    """Return a crisp pixel-art Stage 3 painter tailored to Male/Female/Fawn and coat ('natural' Look A | 'golden' Look B)."""
    vkey = vname if vname in STAGE3_PALETTES else "male"
    pal = dict(STAGE3_PALETTES[vkey])
    if coat == "golden" and vkey in GOLDEN_COAT_OVERRIDES:
        pal.update(GOLDEN_COAT_OVERRIDES[vkey])
    v = VARIANTS[vkey]
    bw_s = BODY_WIDTH * v["body_w"]
    leg_s = LEG_SHARE * v["leg_h"]
    bd_s = v["body_d"]
    belly_y = 12.60 * leg_s
    back_y = belly_y + 7.45 * bd_s
    hoof_h = 1.70 * (0.75 + 0.25 * leg_s)
    sock_top = hoof_h + 2.55 * leg_s
    is_fawn = (vkey == "fawn")

    def paint_impala_stage3(c, face, px, py, pz):
        part = c.get("_part", "flank_tan")
        bone = c.get("_bone", "")
        fm = c.get("_face")
        em = c.get("_ear")
        ax = abs(px)

        # Default directional grain (longitudinal along torso, vertical along neck/legs)
        grain = 1.0
        base = pal["flank"]

        # -----------------------------------------------------------------
        # 1. HOLLOW-CUPPED ALMOND EARS (Baked Concave AO + Inner Hair Tufts!)
        # -----------------------------------------------------------------
        if em is not None:
            eb = em["base"]
            ua, va, wa = em["u_ax"], em["v_ax"], em["w_ax"]
            el = max(1e-4, em["len"])
            dxp, dyp, dzp = px - eb[0], py - eb[1], pz - eb[2]
            t_u = (dxp * ua[0] + dyp * ua[1] + dzp * ua[2]) / el
            t_v = (dxp * va[0] + dyp * va[1] + dzp * va[2]) / max(1e-4, 1.15 * (el / 3.95))
            t_w = (dxp * wa[0] + dyp * wa[1] + dzp * wa[2])
            tip_diag = t_u + 0.24 * t_v
            eg = _coat_grain(px, py, pz, 5.0, 5.0, 5.0, 0.045, seed=31)

            if part == "ear_tip_black":
                base = shade((22, 18, 17), _coat_grain(px, py, pz, 6.0, 6.0, 6.0, 0.08, seed=41))
            elif part in ("ear_inner_deep", "ear_inner", "ear_inner_bright"):
                # Deeply shaded concave hollow: warm dusty-rose/taupe deep pocket -> fluffy pale cream tufts!
                t_grad = max(0.0, min(1.0, (t_u - 0.14) / 0.62))
                base = mix(pal["ear_deep"], pal["ear_bright"], t_grad)
                # Real baked cavity AO under overhanging golden upper rim & near inner skull stalk!
                ao = 1.0
                if t_v > 0.36:
                    ao *= max(0.80, 1.0 - (t_v - 0.36) * 0.34)
                if t_u < 0.32:
                    ao *= 0.88 + 0.12 * max(0.0, t_u / 0.32)
                # Delicate pale creamy ear-hair tuft flecks near outer mid-bowl
                tuft = _pix_hash(int(round(t_u * 14)), int(round(t_v * 10)), int(em["s"] + 2), 53)
                if t_u > 0.28 and tuft > 0.45:
                    base = mix(base, (254, 246, 234), 0.28)
                base = shade(base, ao * _coat_grain(px, py, pz, 6.0, 6.0, 6.0, 0.03, seed=37))
            elif part == "ear_rim_cream":
                if face == "north" and t_w < -0.10:
                    t_rim = max(0.0, min(1.0, (t_u - 0.14) / 0.68))
                    base = mix(mix(pal["ear_deep"], pal["ear_bright"], 0.45), pal["ear_bright"], t_rim)
                    base = shade(base, _coat_grain(px, py, pz, 5.0, 5.0, 5.0, 0.035, seed=43))
                elif face == "up" and t_w < -0.04:
                    base = mix(pal["ear_tan"], pal["ear_bright"], 0.55)
                else:
                    base = shade(pal["ear_tan"], eg)
                if tip_diag > 0.94 and t_u > 0.80:
                    base = (22, 18, 17)
            elif part in ("ear_tan", "ear_tip_leaf"):
                base = shade(pal["ear_tan"], eg)
                # Subtle richer rufous shading on the rear center of ear back
                if face == "south" and 0.20 < t_u < 0.72:
                    base = mix(base, pal["dorsal"], 0.20)
                if (tip_diag > 0.90 and t_u > 0.76 and t_v > -0.18) or t_u > 0.93:
                    base = (22, 18, 17)
                elif face == "down" and t_w < 0.0:
                    base = shade(base, 0.84)

            fac = {"up": 1.06, "down": 0.86, "north": 1.03, "south": 0.94, "east": 0.98, "west": 0.98}.get(face, 1.0)
            return shade(base, fac)

        # -----------------------------------------------------------------
        # 2. SCULPTED HEAD, BROWS, EYES, CONNECTED STRIPES & V-NOSE
        # -----------------------------------------------------------------
        if fm is not None:
            hs = fm["head_s"]
            ms = fm["muz_s"]
            eye_y = fm["eye_y"]
            eye_z = fm["eye_z"]
            sn_y = fm["snout_y"]
            sn_z = fm["snout_z"]
            sn_yb = fm["snout_y_bot"]
            dz = (eye_z - pz) / hs
            dy = (py - eye_y) / hs

            fur_russet = pal["bridge"]
            fur_tan    = pal["head"]
            fur_white  = pal["white"]
            fur_cream  = pal["belly"]
            liner_blk  = (18, 15, 13)
            fg = _coat_grain(px, py, pz, 5.5, 5.5, 4.5, 0.038, seed=61)

            if part == "head_cranium":
                base = shade(fur_tan, fg)
                if face == "up" and dy > 0.75:
                    base = shade(pal["forehead"], fg)
                # Soft warm shadow right under jaw/throat transition
                if dy < -1.85 and face == "down":
                    base = shade(base, 0.90)
                if dy < -2.10 and ax < 1.05 * hs and dz > -0.60:
                    base = shade(fur_cream, _coat_grain(px, py, pz, 5.0, 5.0, 5.0, 0.025, seed=67))

            elif part in ("forehead_step", "forehead_crown"):
                col_key = "forehead" if part == "forehead_step" else "crown"
                base = pal[col_key]
                # Subtle warm sunlit highlight on upper sculpted forehead steps & richer center blaze!
                if ax < 0.58 * hs:
                    base = mix(base, pal["dorsal"], 0.22)
                if face == "up":
                    base = mix(base, (214, 146, 86), 0.22)
                elif face == "north":
                    # Crisp gentle step-rise shading so each sculpted forehead voxel pops cleanly!
                    base = shade(base, 1.03)
                base = shade(base, fg)

            elif part == "brow_hood":
                base = fur_white
                if face == "up":
                    base = mix(fur_white, (255, 252, 246), 0.35)
                elif face == "down":
                    # Warm brow-ledge shadow right above the glossy eye socket!
                    base = shade(fur_white, 0.84)
                else:
                    base = shade(fur_white, _coat_grain(px, py, pz, 6.0, 6.0, 6.0, 0.02, seed=71))

            elif part in ("head_cheek", "snout_bridge"):
                if part == "snout_bridge":
                    base = fur_russet if face == "up" else mix(fur_russet, fur_tan, 0.34)
                    # Signature subtle deeper rufous center blaze running down the nasal ridge!
                    if face == "up" and ax < 0.44 * hs:
                        base = mix(base, pal["dorsal_deep"], 0.28)
                    base = shade(base, fg)
                else:
                    base = shade(fur_tan, fg)
                    # Subtle softer warm-buff lower cheek highlight near jawline
                    if dy < -1.15:
                        base = mix(base, fur_cream, 0.14)

                # Unbroken diagonal snowy-white chevron + velvety-black tear-stripe CONNECTED FLUSH!
                slope_dz = dz / max(0.72, ms)
                if part == "head_cheek" and face in ("east", "west") and pz >= sn_z + 1.02 * hs and slope_dz >= -0.22:
                    diag_y = 0.44 - 0.74 * max(0.0, slope_dz)
                    seam_y = diag_y - 0.24
                    if -0.22 <= slope_dz <= 1.92:
                        band_hi = diag_y + max(0.24, 0.56 - 0.14 * max(0.0, slope_dz))
                        if seam_y <= dy <= band_hi:
                            base = shade(fur_white, _coat_grain(px, py, pz, 6.0, 6.0, 6.0, 0.018, seed=73))
                    if -0.10 <= slope_dz <= 1.50:
                        tear_w = 0.46 if slope_dz < 1.08 else max(0.24, 0.46 - 0.52 * (slope_dz - 1.08))
                        if seam_y - tear_w <= dy < seam_y + 0.01:
                            base = shade(liner_blk, _coat_grain(px, py, pz, 6.0, 6.0, 6.0, 0.06, seed=79))

            elif part == "snout_tip":
                base = shade(fur_white, _coat_grain(px, py, pz, 6.0, 6.0, 6.0, 0.02, seed=83))
                nx = ax / hs
                ny = (py - sn_y) / hs
                nz = (pz - sn_z) / hs
                if ny < -0.34:
                    base = shade(fur_cream, 0.96)
                # Subtle warm pink-buff whisker-pad tint on lower muzzle corners
                if face in ("east", "west") and ny < -0.10 and nz < 0.55:
                    base = mix(base, (228, 206, 186), 0.26)
                # Smooth velvety-black V-outline backing behind 4-tier 3D V-nose
                if nz <= 0.18 and -0.44 <= ny <= 0.54:
                    vt = max(0.0, min(1.0, (ny + 0.44) / 0.94))
                    if nx <= 0.08 + 0.68 * (vt ** 0.78):
                        base = (18, 15, 14)
                # Crisp dark philtrum cleft below V-nose point
                if nz <= 0.20 and ny <= -0.42 and py >= sn_yb - 0.04 * hs and nx <= 0.07:
                    base = (22, 18, 17)

            elif part == "nose_black":
                nx = ax / hs
                ny = (py - sn_y) / hs
                nz = (pz - sn_z) / hs
                if 0.22 <= nx <= 0.58 and 0.04 <= ny <= 0.34 and nz <= 0.16:
                    # Deep velvety teardrop nostril slits!
                    base = (7, 6, 6)
                elif face == "up" or ny > 0.36:
                    # Subtle cool velvety nose-bridge top sheen
                    base = (38, 34, 33)
                else:
                    base = (18, 16, 15)

            elif part == "eye_dark":
                ey = (py - eye_y) / max(1e-4, 0.44 * hs)
                base = (11, 9, 9)
                # Subtle warm dark-amber lower iris gleam for living depth!
                if face == "north" and -0.78 <= ey <= -0.32 and 1.46 * hs <= ax <= 2.02 * hs:
                    base = (38, 24, 14)
                # Razor-crisp bright pale specular catchlight on upper-inner corner!
                if face == "north" and 0.12 <= ey <= 0.60 and 1.44 * hs <= ax <= 1.84 * hs:
                    return (250, 252, 255)

            elif part == "eye_lid":
                base = liner_blk if dy < 0.50 else fur_white

            elif part == "eye_liner":
                base = liner_blk

            elif part == "muzzle_cream":
                base = shade(fur_cream, _coat_grain(px, py, pz, 5.5, 5.5, 5.5, 0.025, seed=89))
                if face == "up":
                    base = shade(base, 0.88)  # subtle mouth-line shadow right under white upper lip!

            fac = {"up": 1.06, "down": 0.86, "north": 1.02, "south": 0.94, "east": 0.98, "west": 0.98}.get(face, 1.0)
            return shade(base, fac)

        # -----------------------------------------------------------------
        # 3. MALE ANNULATED LYRE HORNS (Crisp Ribbed Growth Rings -> Obsidian Tips!)
        # -----------------------------------------------------------------
        if part in ("horn_ridge", "horn_groove", "horn_tip"):
            if part == "horn_tip":
                # Sleek polished obsidian-charcoal horn tips with slight sunlit sheen
                hg = _coat_grain(px, py, pz, 5.0, 5.0, 5.0, 0.05, seed=101)
                base = shade((44, 39, 37) if face in ("north", "up") else (34, 30, 29), hg)
            else:
                # Real horizontal ribbed annuli growth rings wrapping perpendicular around the curved lyre shaft!
                ring_wave = math.sin(py * 6.4 + pz * 2.1 + ax * 1.5)
                ring_t = 0.5 + 0.5 * ring_wave
                ridge_col = (128, 110, 96) if part == "horn_ridge" else (108, 92, 80)
                groove_col = (74, 62, 55) if part == "horn_ridge" else (62, 52, 46)
                base = mix(groove_col, ridge_col, ring_t ** 0.85)
                # Subtle sunlit front-ridge highlight + fine keratin longitudinal striation
                if face == "north" and ring_t > 0.62:
                    base = mix(base, (152, 134, 118), 0.22)
                base = shade(base, _coat_grain(px, py, pz, 5.0, 3.0, 5.0, 0.045, seed=103))
            fac = {"up": 1.08, "down": 0.82, "north": 1.05, "south": 0.90, "east": 0.96, "west": 0.96}.get(face, 1.0)
            return shade(base, fac)

        # -----------------------------------------------------------------
        # 4. TORSO, SWAN NECK, M-RUMP, TAIL, DANCER LEGS & CLOVEN HOOVES
        # -----------------------------------------------------------------
        if part == "dorsal_chestnut":
            # Longitudinal coat grain along back, vertical along neck nape!
            if "neck" in bone:
                grain = _coat_grain(px, py, pz, 4.5, 2.6, 4.5, 0.048, seed=11)
            else:
                grain = _coat_grain(px, py, pz, 4.5, 4.5, 2.4, 0.052, seed=11)
            base = pal["dorsal"]
            # Signature subtle deeper spine-ridge dorsal stripe along top midline!
            if ax < 1.35 * bw_s and py > back_y - 1.25 * bd_s:
                t_sp = 1.0 - min(1.0, ax / max(0.2, 1.35 * bw_s))
                base = mix(base, pal["dorsal_deep"], 0.42 * t_sp)
            # Subtle warm sunlit saddle sheen on upper chamfered shoulder bevels
            if face == "up" and ax >= 1.10 * bw_s:
                base = mix(base, pal["flank"], 0.22)
            # Soft plush baby fawn subtle warm highlight dapples on upper back
            if is_fawn and "neck" not in bone and py > belly_y + 4.4 * bd_s:
                dap = _pix_hash(int(round(px * 1.4)), int(round(py * 1.4)), int(round(pz * 1.1)), 149)
                if dap > 0.62:
                    base = mix(base, pal["flank"], 0.28)
            base = shade(base, grain)

        elif part == "flank_tan":
            grain = _coat_grain(px, py, pz, 4.5, 4.5, 2.4, 0.048, seed=19)
            # Crisp warm sunlit savanna-ochre lateral flank with subtle vertical blend!
            t_v = max(0.0, min(1.0, (py - (belly_y + 2.1 * bd_s)) / max(0.5, 2.2 * bd_s)))
            base = mix(mix(pal["flank"], pal["belly"], 0.12), pal["flank"], t_v)
            # Slight crisp dorsal-border warmth right at the top of the flank band
            if t_v > 0.82:
                base = mix(base, pal["dorsal"], 0.16)
            base = shade(base, grain)

        elif part == "chest_tan":
            grain = _coat_grain(px, py, pz, 4.5, 3.0, 4.5, 0.045, seed=23)
            base = shade(pal["chest"], grain)

        elif part == "neck_tan":
            grain = _coat_grain(px, py, pz, 4.5, 2.4, 4.5, 0.048, seed=29)
            base = pal["neck"]
            # Gentle warm gradient: slightly richer near chest base -> brighter golden-tan near throat!
            t_n = max(0.0, min(1.0, (py - (belly_y + 4.0 * bd_s)) / max(1.0, 8.2 * v["neck_l"])))
            base = mix(mix(pal["neck"], pal["dorsal"], 0.15), pal["head"], t_n * 0.65)
            base = shade(base, grain)

        elif part in ("belly_cream", "throat_cream"):
            grain = _coat_grain(px, py, pz, 4.5, 3.2 if part == "throat_cream" else 4.5, 2.8, 0.028, seed=37)
            base = shade(pal["belly"], grain)
            # Soft warm belly underside AO so underbelly reads naturally sculpted in Minecraft light!
            if face == "down":
                base = shade(base, 0.88)
            elif part == "belly_cream" and py < belly_y + 0.9 * bd_s:
                base = mix(base, (226, 212, 192), 0.25)

        elif part == "rump_white":
            grain = _coat_grain(px, py, pz, 4.5, 3.5, 4.5, 0.022, seed=47)
            base = shade(pal["white"], grain)
            # Cozy baked shadow right beneath the curved croup overhang!
            if py > back_y - 2.35 * bd_s:
                base = shade(base, 0.90)

        elif part == "tail_white":
            # Soft vertical fluffy tail hair streaks!
            grain = _coat_grain(px, py, pz, 5.5, 2.2, 5.5, 0.032, seed=53)
            base = shade(pal["white"], grain)

        elif part == "rump_stripe_black":
            grain = _coat_grain(px, py, pz, 5.0, 3.0, 5.0, 0.08, seed=59)
            base = shade((24, 20, 19), grain)

        elif part == "leg_tan":
            grain = _coat_grain(px, py, pz, 4.8, 2.4, 4.8, 0.048, seed=67)
            # Anatomical leg gradient: richer chestnut-golden upper haunch/shoulder -> sleek sandy cannon!
            t_h = max(0.0, min(1.0, (py - sock_top) / max(1.0, (belly_y + 3.6 * bd_s) - sock_top)))
            base = mix(mix(pal["leg"], (216, 158, 100), 0.22), mix(pal["leg"], pal["dorsal"], 0.22), t_h ** 1.25)
            # Realistic lighter creamy-buff inner thigh & inner foreleg shading!
            is_inner = (px > 0 and face == "west") or (px < 0 and face == "east")
            if is_inner and py > sock_top + 1.5 * leg_s:
                base = mix(base, pal["leg_inner"], 0.42)
            # Subtle muscular depth on upper rear thigh/shoulder edge & soft sock blend
            if py < sock_top + 0.55 * leg_s:
                base = mix(base, pal["belly"], 0.16)
            elif py > belly_y + 1.6 * bd_s and face == "south":
                base = shade(base, 0.94)
            base = shade(base, grain)

        elif part == "sock_white":
            grain = _coat_grain(px, py, pz, 5.5, 3.5, 5.5, 0.025, seed=71)
            base = shade(pal["white"], grain)
            # Soft warm fur-feathering pixel row right at the top border of the ankle sock!
            if py > sock_top - 0.18 * leg_s:
                if _pix_hash(int(round(px * 6)), int(round(py * 6)), int(round(pz * 6)), 77) > -0.15:
                    base = mix(base, pal["leg"], 0.34)
            # Subtle warm cream shadow right above the charcoal hoof coronet
            elif py < hoof_h + 0.35 * leg_s:
                base = shade(base, 0.93)

        elif part == "hoof_black":
            if py > hoof_h + 0.15:
                # Velvety textured "melampus" black-heeled rear fetlock brush!
                grain = _coat_grain(px, py, pz, 5.5, 3.0, 5.5, 0.09, seed=83)
                base = shade((28, 24, 22), grain)
            else:
                # Sculpted charcoal cloven hooves: dark coronet, glossy wall, central front cloven cleft!
                base = (38, 34, 33)
                if py < 0.35:
                    base = (22, 20, 19)  # grounded dark hoof sole edge
                elif py > hoof_h - 0.28:
                    base = (52, 46, 44)  # subtle lighter coronet band under white sock
                elif face == "north":
                    # Crisp vertical cloven cleft splitting the front of each antelope hoof!
                    cx_leg = 0.5 * (c["origin"][0] + c["origin"][0] + c["size"][0])
                    if abs(px - cx_leg) < 0.14 * max(0.6, bw_s):
                        base = (14, 12, 12)
                    else:
                        base = (48, 43, 42)  # subtle front hoof gloss!
                base = shade(base, _coat_grain(px, py, pz, 6.0, 4.0, 6.0, 0.04, seed=89))

        elif part == "tongue_pink":
            base = (206, 114, 120)

        else:
            base = STAGE1_COLORS.get(part, pal["flank"])

        fac = {"up": 1.06, "down": 0.85, "north": 1.02, "south": 0.94, "east": 0.98, "west": 0.98}.get(face, 1.0)
        return shade(base, fac)

    return paint_impala_stage3


# Default painter for Stage 3+
paint_impala = make_stage3_painter("male")


# ---------------------------------------------------------------------------
# Diagnostics & Workshop Hook
# ---------------------------------------------------------------------------
def world_bounds(bones):
    by = {b["name"]: b for b in bones}
    cache = {}

    def solve(name):
        if name in cache:
            return cache[name]
        b = by[name]
        piv = b["pivot"]
        rm = euler(b.get("rotation", [0.0, 0.0, 0.0]))
        p = b.get("parent")
        if p is None:
            wp, wm = piv, rm
        else:
            pp, pm = solve(p)
            wp = vadd(pp, mat_vec(pm, vsub(piv, by[p]["pivot"])))
            wm = mat_mul(pm, rm)
        cache[name] = (wp, wm)
        return wp, wm

    mn, mx = [1e9, 1e9, 1e9], [-1e9, -1e9, -1e9]
    bmin = {}
    for b in bones:
        wp, wm = solve(b["name"])
        bpiv = b["pivot"]
        lo_y = 1e9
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
                        lo_y = min(lo_y, wpt[1])
        if lo_y < 1e8:
            bmin[b["name"]] = round(lo_y, 3)
    return mn, mx, bmin


def workshop_look():
    bones = build_bones(WORKSHOP_LOOK)
    bones, rows, tw, th = paint_faces(bones, TEXELS, make_stage3_painter(WORKSHOP_LOOK), world_coords=True)
    return bones, png(rows), tw, th


def export_geo_and_textures():
    """Write game-ready .geo.json (3 forms) + Look A (natural) & Look B (golden) .png textures (6 PNGs) with game_faces=True."""
    files = {}
    summary = []
    for vname, stem, bounds in (
        ("male",   "impala",        (1.9, 2.8, [0, 1.3, 0])),   # blocks, the offset a list (BUGS 562: GeckoLib refused a number)
        ("female", "impala_female", (1.8, 2.2, [0, 1.0, 0])),
        ("fawn",   "impala_fawn",   (1.3, 1.5, [0, 0.7, 0])),
    ):
        raw = build_bones(vname)
        assert len(face_clashes(raw)) == 0, f"Face clashes on {vname}!"
        # Look A (Natural Tan-Cinnamon — default)
        painted_a, rows_a, tw, th = paint_faces(raw, TEXELS, make_stage3_painter(vname, "natural"), world_coords=True)
        # Look B (Sunlit Golden-Tan — random herd variant, IDENTICAL UV atlas layout!)
        _, rows_b, tw_b, th_b = paint_faces(raw, TEXELS, make_stage3_painter(vname, "golden"), world_coords=True)
        assert (tw, th) == (tw_b, th_b), f"UV atlas mismatch between Look A and Look B on {vname}"
        files[f"geo/entity/{stem}.geo.json"] = geo(f"geometry.{stem}", painted_a, tw, th, bounds)
        files[f"textures/entity/{stem}.png"] = png(rows_a)
        files[f"textures/entity/{stem}_golden.png"] = png(rows_b)
        summary.append(f"{stem}: {sum(len(b['cubes']) for b in raw)} boxes ({tw}x{th})")
    write_assets(files, mod="savanna", faces=True)
    print("Exported Impala geo & Look A/B textures:", " | ".join(summary))


def build_body_plan(raw_bones, meta):
    """Build the Animal Maker Engine body plan (assets/antcolonies/body_plans/impala.json)."""
    bone_map = {b["name"]: b["name"] for b in raw_bones}
    switches = [
        ["idle", "walk"], ["walk", "idle"],
        ["walk", "trot"], ["trot", "walk"],
        ["trot", "gallop"], ["gallop", "trot"],
        ["trot", "pronk"], ["pronk", "trot"],
        ["gallop", "pronk"], ["pronk", "gallop"],
        ["idle", "pronk"], ["pronk", "idle"],
        ["idle", "mood_alert"], ["mood_alert", "idle"],
        ["mood_alert", "snort_alarm"], ["snort_alarm", "mood_alert"],
        ["idle", "snort_alarm"], ["snort_alarm", "idle"],
        ["snort_alarm", "pronk"], ["snort_alarm", "gallop"],
        ["idle", "ear_flick"], ["ear_flick", "idle"],
        ["idle", "graze_down"], ["graze_down", "graze_loop"],
        ["graze_loop", "graze_up"], ["graze_up", "idle"],
        ["idle", "drink"], ["drink", "idle"],
        ["drink", "mood_alert"],
        ["idle", "rest_down"], ["rest_down", "rest"],
        ["rest", "rest_up"], ["rest_up", "idle"],
        ["idle", "horn_butt"], ["horn_butt", "idle"],
        ["idle", "spar_lock"], ["spar_lock", "idle"],
        ["spar_lock", "horn_butt"], ["horn_butt", "spar_lock"],
        ["idle", "death"], ["rest", "death_down"], ["rest_down", "death_down"],
        ["walk", "step_up_1000"], ["step_up_1000", "walk"],
        ["idle", "step_up_1000"], ["step_up_1000", "idle"],
        ["walk", "step_down_1000"], ["step_down_1000", "walk"],
        ["idle", "step_down_1000"], ["step_down_1000", "idle"],
        ["trot", "step_up_fast_1000"], ["step_up_fast_1000", "trot"],
        ["gallop", "step_up_fast_1000"], ["step_up_fast_1000", "gallop"],
        ["trot", "step_down_fast_1000"], ["step_down_fast_1000", "trot"],
        ["gallop", "step_down_fast_1000"], ["step_down_fast_1000", "gallop"],
    ]
    return {
        "model": "impala",
        "about": "African Impala (Aepyceros melampus) body plan (Upright Four Legs family): 1.63 x 2.48 x 0.78 blocks at scale 1.0 (16 px = 1 block). Shared 34-bone rig across Male Ram, Female Ewe, and Baby Fawn with Look A (natural) & Look B (golden) random savanna coats.",
        "family": "upright_four_legs",
        "root": "root",
        "forebody": "chest",
        "head": {
            "bone": "head",
            "jaws": ["jaw"],
        },
        "chain": ["head", "neck_mid", "neck_base", "chest", "waist", "hips", "tail_base", "tail_tip"],
        "legs": {
            "l1": ["leg_fl_upper", "leg_fl_fore", "leg_fl_cannon", "leg_fl_hoof"],
            "r1": ["leg_fr_upper", "leg_fr_fore", "leg_fr_cannon", "leg_fr_hoof"],
            "l2": ["leg_hl_thigh", "leg_hl_gaskin", "leg_hl_cannon", "leg_hl_hoof"],
            "r2": ["leg_hr_thigh", "leg_hr_gaskin", "leg_hr_cannon", "leg_hr_hoof"],
        },
        "gaits": {
            "about": "Four distinct African Impala gaits: poised walk, springy dancer trot, rotary savanna gallop, and signature high-arc stotting pronk.",
            "order": ["walk", "trot", "gallop"],
            "walk":   {"min": 0.4, "max": 1.8},
            "trot":   {"from": 28.0, "min": 0.6, "max": 1.8},
            "gallop": {"from": 60.0, "min": 0.5, "max": 2.0},
            "pronk":  {"min": 0.6, "max": 1.6},
        },
        "postures": {
            "standing": {
                "hold": "idle",
            },
            "grazing": {
                "hold": "graze_loop",
                "down": "graze_down",
                "up": ["graze_up"],
            },
            "lying": {
                "hold": "rest",
                "down": "rest_down",
                "up": ["rest_up"],
            },
        },
        "bones": bone_map,
        "checks": {
            "about": "Offline checks for tools/clip_check.py (canonical adult scale 1.0: 1 px = 0.0625 blocks).",
            "px": 0.0625,
            "blend": 5,
            "feet_parts": ["hoof"],
            "feet_free": [
                "walk", "trot", "gallop", "pronk", "snort_alarm",
                "graze_down", "graze_up", "drink", "rest_down", "rest", "rest_up",
                "horn_butt", "spar_lock", "death", "death_down",
                "step_up_1000", "step_down_1000", "step_up_fast_1000", "step_down_fast_1000",
            ],
            "tuck_ok": [
                "pronk", "rest_down", "rest", "rest_up", "death", "death_down",
                "step_up_1000", "step_down_1000", "step_up_fast_1000", "step_down_fast_1000",
            ],
            "feet_up_ok": {
                "death": "*",
                "death_down": "*",
                "pronk": "*",
                "rest": "*",
                "rest_down": "*",
                "rest_up": "*",
                "snort_alarm": ["r1"],
            },
            "body_bones": ["hips", "waist", "chest"],
            "walks": meta["walks"],
            "switches": switches,
        },
        "verify": {
            "models": ["impala_female", "impala_fawn"],
        },
    }


def export_game():
    """Write all game-ready African Impala assets: 3 geos, 6 Look A/B PNGs, 23 clips, carcass, body plan & block moves."""
    import json
    import impala_anims
    import mod_paths

    files = {}
    summary = []
    male_raw = None
    for vname, stem, bounds in (
        ("male",   "impala",        (1.9, 2.8, [0, 1.3, 0])),   # blocks, the offset a list (BUGS 562: GeckoLib refused a number)
        ("female", "impala_female", (1.8, 2.2, [0, 1.0, 0])),
        ("fawn",   "impala_fawn",   (1.3, 1.5, [0, 0.7, 0])),
    ):
        raw = build_bones(vname)
        if vname == "male":
            male_raw = raw
        assert len(face_clashes(raw)) == 0, f"Face clashes on {vname}!"
        painted_a, rows_a, tw, th = paint_faces(raw, TEXELS, make_stage3_painter(vname, "natural"), world_coords=True)
        _, rows_b, tw_b, th_b = paint_faces(raw, TEXELS, make_stage3_painter(vname, "golden"), world_coords=True)
        assert (tw, th) == (tw_b, th_b)
        files[f"geo/entity/{stem}.geo.json"] = geo(f"geometry.{stem}", painted_a, tw, th, bounds)
        files[f"textures/entity/{stem}.png"] = png(rows_a)
        files[f"textures/entity/{stem}_golden.png"] = png(rows_b)
        summary.append(f"{stem}: {sum(len(b['cubes']) for b in raw)} boxes ({tw}x{th})")

    all_clips, meta = impala_anims.build_clips(male_raw)
    files["animations/entity/impala.animation.json"] = animations(all_clips)
    files["animations/entity/impala_carcass.animation.json"] = animations(impala_anims.carcass_clip(all_clips))
    write_assets(files, mod="savanna", faces=True)

    # Body plan
    plan = build_body_plan(male_raw, meta)
    plan_path = mod_paths.assets("savanna") / "body_plans" / "impala.json"
    plan_path.write_text(json.dumps(plan, indent=1) + "\n", encoding="utf-8")
    print("wrote", plan_path.relative_to(mod_paths.PROJECT))

    # BlockMoves
    move_specs = [
        {"name": "up", "clip": lambda s: "step_up_1000", "ahead_px": meta["step_up_ahead"],
         "starts_afloat": False, "ends_afloat": False, "goes_down": False, "end_level": 1, "wades": False},
        {"name": "down", "clip": lambda s: "step_down_1000", "ahead_px": meta["step_down_ahead"],
         "starts_afloat": False, "ends_afloat": False, "goes_down": True, "end_level": -1, "wades": False},
        {"name": "up_fast", "clip": lambda s: "step_up_fast_1000", "ahead_px": meta["step_up_fast_ahead"],
         "starts_afloat": False, "ends_afloat": False, "goes_down": False, "end_level": 1, "wades": False},
        {"name": "down_fast", "clip": lambda s: "step_down_fast_1000", "ahead_px": meta["step_down_fast_ahead"],
         "starts_afloat": False, "ends_afloat": False, "goes_down": True, "end_level": -1, "wades": False},
    ]
    write_block_moves("impala", block_moves(all_clips, [1.0], lambda s: 16.0 / s, move_specs, lead=5, rest=2),
                      "tools/impala_models.py game")
    print(f"Exported African Impala full package: {' | '.join(summary)} | {len(all_clips)} clips + carcass + body_plan + block_moves.")


def main():
    if "game" in sys.argv[1:]:
        export_game()
        return
    if "geo" in sys.argv[1:]:
        export_geo_and_textures()
        return
    for vname in ("male", "female", "fawn"):
        bones = build_bones(vname)
        clashes = face_clashes(bones)
        mn, mx, bmin = world_bounds(bones)
        n_boxes = sum(len(b.get("cubes", [])) for b in bones)
        w_px, h_px, l_px = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
        px = MODEL_SCALE / 16.0
        _, _, tw, th = paint_faces(bones, TEXELS, make_stage3_painter(vname, "natural"), world_coords=True)
        hooves = {k: v for k, v in bmin.items() if k.endswith("_hoof")}
        print(f"=== Impala [{vname.upper()}] — Stage 3 Painted (Look A & B) ===")
        print(f"  Bones: {len(bones)}  |  Boxes: {n_boxes} / 250  |  Face clashes: {len(clashes)}  |  Atlas: {tw}x{th}")
        print(f"  Width  (X): {w_px:5.2f} px ({w_px * px:.3f} b)  [{mn[0]:.2f} .. {mx[0]:.2f}]")
        print(f"  Height (Y): {h_px:5.2f} px ({h_px * px:.3f} b)  [{mn[1]:.2f} .. {mx[1]:.2f}]")
        print(f"  Length (Z): {l_px:5.2f} px ({l_px * px:.3f} b)  [{mn[2]:.2f} .. {mx[2]:.2f}]")
        print(f"  Hooves minY: {hooves}")
        if clashes:
            for cl in clashes[:8]:
                print("  CLASH:", cl)


if __name__ == "__main__":
    main()
