"""African Savanna Warthog (Phacochoerus africanus) — Model & Workshop Builder (tools/warthog_models.py).

Savanna sounder grazer, rooter & mud wallower (antcolonies:warthog, savanna, 'upright_four_legs' family).
Piglets are primary prey for the African Rock Python (antcolonies:african_rock_python).

Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 real block, px = 0.0625 b/px):
  - Adult Boar (Male):
      * Nose-to-rump length: ~1.50 blocks (~24.0 px; ~1.72b tusks-to-tail)
      * Shoulder height:     ~0.83 blocks (~13.2 px; ~1.05b at swept bristly mane peak)
      * Barrel width:        ~0.52 blocks (~8.3 px; ~0.66b across sweeping upper tusks)
      * Charismatic flat-browed downward-sloping shovel head, geometric cheek & snout warts,
        bold sweeping ivory upper tusks + sharp lower tusks, sturdy athletic kneeling legs,
        heroic backward-swept layered bristle mane, and lively arched/upright antenna tail.
  - Adult Sow (Female):
      * ~90% slimmer build (~1.35b length, ~0.75b shoulder, ~0.46b barrel)
      * Compact single pair of cheek warts, shorter curved tusks (~60% span), trimmer mane.
  - Warthog Piglet (Baby — Python's Prey):
      * ~0.68 blocks nose-to-rump (~10.9 px), ~0.44b shoulder (~7.0 px), ~0.29b wide (~4.6 px)
      * Zero tusks, zero warts, big cute shovel head & perky upright ears, soft tiny dorsal fuzz.
      * Fits cleanly inside our 8.0b African Rock Python's constrict coils & 7.9 px wide-gape jaws!

All three variants share the exact same 38-bone rig (incl. carpal kneeling front joints, articulated mane_neck /
mane_back bristle bones, and 3-bone upright antenna tail) so every clip plays cleanly across Boar, Sow, and Piglet.

GeckoLib rotation convention reminder (-Z forward, +Y up, +X left):
  * setRot applies (-rx, +ry, -rz) in ZYX order.
  * Therefore POSITIVE +rx pitches the -Z front DOWNWARD and tilts +Y top FORWARD;
  * NEGATIVE -rx pitches the -Z front UPWARD and sweeps +Y top BACKWARD (+Z)!

Stage 2 (v6): Shape Detail + AI-Style 4-Tier Layered Bristle Mane (~290 boxes Boar / ~225 Sow / ~155 Piglet).
  - Carved 3D orbital eye sockets (approved in v5) preserved cleanly.
  - 4-tier staggered spiky bristle mane flowing seamlessly from forehead crown to mid-back,
    plus a splayed feathery tail tassel broom.
  - Sculpted 3D nostrils + outer alae rims, sealed 3D suid mouth interior (100% hidden when closed),
    8-segment sweeping upper tusks + 3-segment lower whetting tusks, 3-tier faceted cheek warts,
    fanned pale cheek sideburns, cupped ear rims + inner ear tufts, and cloven two-toed hooves
    with paired rear dewclaws.

Run:
    python tools/warthog_models.py
    python tools/workshop.py snapshot warthog --note "Stage 2 v6: Layered Bristle Mane & Shape Detail"
    python tools/workshop.py versions warthog
    python tools/workshop.py angles warthog
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, paint_faces, png, geo, animations, write_assets,
    face_clashes, euler, mat_mul, mat_vec, vadd, vsub, vlen, unit, cross, from_axes, rot,
    block_moves, write_block_moves,
)

# ---------------------------------------------------------------------------
# Scale & Workshop Shape Sliders (16 model px = 1.0 block)
# ---------------------------------------------------------------------------
MODEL_SCALE   = 1.00     # 16 model px = 1.0 real block (1:1 with African Rock Python!)
LEG_SHARE     = 1.00     # leg length / belly clearance multiplier
TORSO_LEN     = 1.00     # trunk length multiplier
BODY_WIDTH    = 1.00     # barrel width multiplier
HEAD_SCALE    = 1.00     # oversized shovel-head presence multiplier
TUSK_SPAN     = 1.00     # adult sweeping tusk size multiplier
MANE_HEIGHT   = 1.00     # dorsal bristly mane height multiplier
TAIL_FLAG     = 0.00     # preview-only antenna tail lift (0.0 = lively arch, 1.0 = straight 90-deg up!)
WORKSHOP_LOOK = "boar"   # "boar" | "sow" | "piglet"

TEXELS = 4.0             # Stage 3/4 crisp 4-texel/px Minecraft pixel-art textures (100% opaque RGB!)
PAINT_VARIANT = "dry"    # "dry" (natural weathered savanna hide) | "mud" (fresh savanna wallow mud coat!)

WORKSHOP_SHAPE = [
    ("LEG_SHARE",   "Leg height / clearance",    0.85, 1.15, 0.02),
    ("TORSO_LEN",   "Torso length",              0.88, 1.15, 0.02),
    ("BODY_WIDTH",  "Barrel width",              0.85, 1.18, 0.02),
    ("HEAD_SCALE",  "Head scale",                0.88, 1.15, 0.02),
    ("TUSK_SPAN",   "Tusk sweep span",           0.75, 1.25, 0.05),
    ("MANE_HEIGHT", "Dorsal mane height",        0.75, 1.30, 0.05),
    ("TAIL_FLAG",   "Preview antenna tail",      0.00, 1.00, 0.25),
]

WORKSHOP_PARTS = {
    "head":       ["neck", "head", "jaw", "tongue",
                   "ear_l", "ear_r", "brow_l", "brow_r", "lid_l", "lid_r", "pupil_l", "pupil_r"],
    "tusks":      ["tusks"],
    "mane":       ["mane_neck", "mane_back"],
    "torso":      ["chest", "waist", "hips"],
    "tail":       ["tail_1", "tail_2", "tail_3"],
    "front_legs": ["leg_fl_upper", "leg_fl_fore", "leg_fl_cannon", "leg_fl_hoof",
                   "leg_fr_upper", "leg_fr_fore", "leg_fr_cannon", "leg_fr_hoof"],
    "hind_legs":  ["leg_hl_thigh", "leg_hl_gaskin", "leg_hl_cannon", "leg_hl_hoof",
                   "leg_hr_thigh", "leg_hr_gaskin", "leg_hr_cannon", "leg_hr_hoof"],
}

# Variant presets (all share exact same 38-bone rig!)
VARIANTS = {
    "boar": {
        "title": "Adult Boar",
        "leg_h": 1.00,
        "torso_l": 1.00,
        "body_w": 1.00,
        "body_d": 1.00,
        "head_s": 1.00,
        "snout_l": 1.00,
        "ear_s": 1.00,
        "wart_s": 1.00,       # sculptural geometric cheek + lower snout warts
        "snout_warts": True,
        "tusk_s": 1.00,       # bold sweeping upper tusks + sharp lower tusks
        "mane_s": 1.00,       # heroic backward-swept bristly mane crest
        "tail_s": 1.00,
    },
    "sow": {
        "title": "Adult Sow",
        "leg_h": 0.91,
        "torso_l": 0.90,
        "body_w": 0.88,
        "body_d": 0.90,
        "head_s": 0.91,
        "snout_l": 0.92,
        "ear_s": 0.96,
        "wart_s": 0.46,       # compact single suborbital cheek pad only
        "snout_warts": False,
        "tusk_s": 0.58,       # shorter sleeker curved tusks
        "mane_s": 0.70,       # trimmer lighter mane
        "tail_s": 0.92,
    },
    "piglet": {
        "title": "Warthog Piglet",
        "leg_h": 0.52,        # ~7.0 px (0.44b) agile baby height
        "torso_l": 0.45,      # ~10.9 px (0.68b) nose-to-rump — ideal Python prey!
        "body_w": 0.54,       # ~4.5 px (0.28b) barrel width — fits Python's 7.9 px jaws!
        "body_d": 0.53,       # plump cute baby barrel
        "head_s": 0.62,       # proportionally big adorable baby head!
        "snout_l": 0.47,      # shorter cute snub shovel snout
        "ear_s": 0.74,        # oversized perky baby ears!
        "wart_s": 0.00,       # zero warts on babies
        "snout_warts": False,
        "tusk_s": 0.00,       # zero tusks on babies
        "mane_s": 0.28,       # soft tiny baby dorsal fuzz ridge
        "tail_s": 0.58,       # cute little tufted antenna tail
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
    return [
        0.5 * (
            (2.0 * p1[k])
            + (-p0[k] + p2[k]) * f
            + (2.0 * p0[k] - 5.0 * p1[k] + 4.0 * p2[k] - p3[k]) * f2
            + (-p0[k] + 3.0 * p1[k] - 3.0 * p2[k] + p3[k]) * f3
        )
        for k in range(3)
    ]


def _limb_segment(p0, p1, r0x, r0z, r1x, r1z, part, slices=2, pad=0.10, up_hint=(0.0, 0.0, 1.0)):
    """Build a smoothly tapering 3D limb segment between p0 and p1 in `slices` steps."""
    out = []
    for i in range(slices):
        t0 = i / slices
        t1 = (i + 1) / slices
        tm = 0.5 * (t0 + t1)
        a = [p0[k] + (p1[k] - p0[k]) * t0 for k in range(3)]
        b = [p0[k] + (p1[k] - p0[k]) * t1 for k in range(3)]
        eps = 0.025 * (i % 2)
        rx = max(0.32, r0x + (r1x - r0x) * tm - eps)
        rz = max(0.32, r0z + (r1z - r0z) * tm - eps)
        ps = pad if i == 0 else 0.05
        pe = pad if i == slices - 1 else 0.05
        out.append(_seg_box(a, b, rx, rz, part, up_hint=up_hint, pad_start=ps, pad_end=pe))
    return out


def _jit(seed):
    """Deterministic organic jitter in [-0.5, +0.5] for natural mane/tail bristle variation."""
    v = math.sin(seed * 12.9898 + 78.233) * 43758.5453
    return (v - math.floor(v)) - 0.5


def _bristle(rx0, ry0, rz0, length, thick_x, thick_z, rot_deg, part, embed=0.45):
    """Build a slender organic hair/bristle strand rooted inside the hide at (rx0, ry0, rz0).

    GeckoLib convention reminder:
      - NEGATIVE rx sweeps the strand (+Y) BACKWARD (+Z).
      - POSITIVE rz splays the strand (+Y) OUTWARD to the LEFT (+X, s = +1).
      - NEGATIVE rz splays the strand (+Y) OUTWARD to the RIGHT (-X, s = -1).
    """
    hw = thick_x * 0.5
    hd = thick_z * 0.5
    return _c(
        rx0 - hw, rx0 + hw,
        ry0 - embed, ry0 + length,
        rz0 - hd, rz0 + hd,
        part, rot_deg=rot_deg, piv=[rx0, ry0, rz0],
    )


# ---------------------------------------------------------------------------
# Sweeping Curved Ivory Warthog Tusks (Upper Crescent + Lower Whetting Tusks)
# ---------------------------------------------------------------------------
def _build_tusks(anchor_x, anchor_y, anchor_z, tusk_s, head_s):
    """Build bold sculptural Minecraft-first upper & lower warthog tusks (Stage 2 refined).

    - 8-segment smoothly curving upper crescent tusks with stained basal root collar
      emerging seamlessly from the lower snout's fleshy tusk flange.
    - 3-segment razor-sharp lower whetting tusks tucked cleanly underneath the upper curve.
    """
    if tusk_s <= 0.05:
        return []
    cubes = []
    ts = tusk_s * TUSK_SPAN

    # Local offsets from tusk sheath center (anchor_x, anchor_y, anchor_z):
    # +X = outward, +Y = up, -Z = forward toward snout tip
    upper_ctrl = [
        (-0.56,  0.10,  0.34),  # rooted deep inside snout tusk-flange sheath (zero gap!)
        ( 0.56, -0.10, -0.22),  # emerges boldly outward & slightly forward
        ( 1.72,  0.24, -0.68),  # crisp wide muscular crescent curve
        ( 2.46,  1.26, -0.72),  # sweeps boldly upward
        ( 2.48,  2.42, -0.36),  # curling upward & gently back toward cheek wart
        ( 2.12,  3.32,  0.14),  # sharp honed ivory tip!
    ]
    n_upper = 8

    lower_ctrl = [
        (-0.36, -0.58,  0.52),  # rooted inside lower jaw side
        ( 0.42, -0.50,  0.26),  # emerges cleanly underneath upper tusk
        ( 1.00, -0.12,  0.04),  # upward whetting bevel curve
        ( 1.32,  0.34, -0.12),  # razor whetting chisel tip
    ]
    n_lower = 3

    for s in (1, -1):
        pts = [
            [
                s * (anchor_x + dx * ts),
                anchor_y + dy * ts,
                anchor_z + dz * ts,
            ]
            for dx, dy, dz in upper_ctrl
        ]
        sampled = [_catmull_point(pts, i / n_upper) for i in range(n_upper + 1)]
        for i in range(n_upper):
            tm = (i + 0.5) / n_upper
            # Subtle basal collar bulge at i==0 tapering cleanly to a sharp chisel point!
            r = (0.78 + (0.22 - 0.78) * (tm ** 0.88)) * (0.78 + 0.22 * ts) * head_s
            eps = 0.018 * (i % 2)
            if i == 0:
                part = "tusk_root"
            elif i == 1:
                part = "tusk_base"
            elif i >= n_upper - 2:
                part = "tusk_tip"
            else:
                part = "tusk_ivory"
            cubes.append(_seg_box(
                sampled[i], sampled[i + 1],
                max(0.20, r - eps), max(0.20, r * 1.08 - eps),
                part, up_hint=(0.0, 0.0, 1.0), pad_start=0.12, pad_end=0.10,
            ))

        lpts = [
            [
                s * (anchor_x * 0.90 + dx * ts),
                anchor_y + dy * ts,
                anchor_z + dz * ts,
            ]
            for dx, dy, dz in lower_ctrl
        ]
        lsamp = [_catmull_point(lpts, i / n_lower) for i in range(n_lower + 1)]
        for i in range(n_lower):
            tm = (i + 0.5) / n_lower
            r = (0.42 + (0.16 - 0.42) * tm) * (0.78 + 0.22 * ts) * head_s
            eps = 0.014 * (i % 2)
            part = "tusk_root" if i == 0 else ("tusk_tip" if i == n_lower - 1 else "tusk_ivory")
            cubes.append(_seg_box(
                lsamp[i], lsamp[i + 1],
                max(0.16, r - eps), max(0.16, r * 1.06 - eps),
                part, up_hint=(0.0, 0.0, 1.0), pad_start=0.09, pad_end=0.07,
            ))
    return cubes


# ---------------------------------------------------------------------------
# Main 38-Bone Builder (Shared Rig Across Boar / Sow / Piglet)
# ---------------------------------------------------------------------------
def build_bones(look=None):
    vname = look if look is not None else WORKSHOP_LOOK
    if vname not in VARIANTS:
        vname = "boar"
    v = VARIANTS[vname]

    leg_s   = LEG_SHARE * v["leg_h"]
    tlen_s  = TORSO_LEN * v["torso_l"]
    bw_s    = BODY_WIDTH * v["body_w"]
    bd_s    = v["body_d"]
    head_s  = HEAD_SCALE * v["head_s"]
    snout_s = HEAD_SCALE * v["snout_l"]
    ear_s   = v["ear_s"]
    wart_s  = v["wart_s"]
    tusk_s  = v["tusk_s"]
    mane_s  = MANE_HEIGHT * v["mane_s"]
    tail_s  = v["tail_s"]

    # --- Key Vertical Heights (16 px = 1.0 block; Y=0.0 is ground) ---
    # Balanced sturdy-yet-agile savanna warthog clearance (~46% of shoulder height!)
    hoof_h        = 1.45 * (0.65 + 0.35 * leg_s)     # ~1.45 px sturdy dark cloven hooves
    knee_y        = hoof_h + 3.45 * leg_s            # ~4.90 px front carpal kneeling joint!
    hock_y        = hoof_h + 4.00 * leg_s            # ~5.45 px athletic rear hock
    belly_y       = 6.20 * leg_s                     # ~6.20 px (0.39b) sturdy agile leg clearance!
    chest_belly_y = belly_y - 0.32 * bd_s            # ~5.88 px deep muscular brisket
    flank_y       = belly_y + 0.55 * bd_s            # ~6.75 px athletic tucked rear flank
    shoulder_y    = belly_y + 7.10 * bd_s            # ~13.30 px (0.83b) strong muscular shoulders
    back_y        = belly_y + 6.72 * bd_s            # ~12.92 px clean athletic dorsal line
    rump_y        = belly_y + 6.35 * bd_s            # ~12.55 px gently sloping croup
    torso_mid_y   = (belly_y + back_y) * 0.5         # ~9.56 px spine pivot height

    # --- Key Longitudinal Z Positions (-Z forward snout, +Z rump) ---
    # Punchy, compact athletic savanna warthog stance!
    chest_front_z = -6.20 * tlen_s
    shoulder_z    = -4.15 * tlen_s
    waist_z       =  0.40 * tlen_s
    hip_z         =  5.05 * tlen_s
    rump_back_z   =  7.95 * tlen_s

    # --- Balanced Front-Heavy Wedge Half-Widths (Boar: 8.1 px chest -> 7.6 px waist -> 7.0 px hips) ---
    chest_hw = 4.05 * bw_s
    waist_hw = 3.80 * bw_s
    hip_hw   = 3.50 * bw_s

    # =========================================================================
    # 1. STURDY ATHLETIC FRONT-HEAVY TORSO: root -> waist -> chest & hips
    # =========================================================================
    waist_cubes = [
        # Chamfered dorsal spine crown (subtle downward slope from shoulders -> hips via -2 deg!)
        _c(-waist_hw * 0.62, waist_hw * 0.62, back_y - 0.80 * bd_s, back_y + 0.08 * bd_s,
           -2.05 * tlen_s, 3.25 * tlen_s, "back_hide",
           rot_deg=[-2.5, 0.0, 0.0], piv=[0.0, back_y - 0.32 * bd_s, 0.60 * tlen_s]),
        # Chamfered upper flank bevel
        _c(-waist_hw * 0.88, waist_hw * 0.88, back_y - 1.65 * bd_s, back_y - 0.48 * bd_s,
           -2.12 * tlen_s, 3.32 * tlen_s, "body_hide"),
        # Sturdy athletic mid-barrel
        _c(-waist_hw, waist_hw, belly_y + 1.40 * bd_s, back_y - 1.32 * bd_s,
           -2.18 * tlen_s, 3.38 * tlen_s, "body_hide"),
        # Rounded lower flank bevel tapering cleanly into belly
        _c(-waist_hw * 0.85, waist_hw * 0.85, belly_y + 0.24 * bd_s, belly_y + 1.68 * bd_s,
           -2.08 * tlen_s, 3.14 * tlen_s, "belly_hide",
           rot_deg=[-3.0, 0.0, 0.0], piv=[0.0, belly_y + 0.92 * bd_s, 0.52 * tlen_s]),
        # Smooth ventral belly keel
        _c(-waist_hw * 0.60, waist_hw * 0.60, belly_y - 0.04 * bd_s, belly_y + 0.64 * bd_s,
           -1.94 * tlen_s, 2.86 * tlen_s, "belly_hide",
           rot_deg=[-3.8, 0.0, 0.0], piv=[0.0, belly_y + 0.30 * bd_s, 0.46 * tlen_s]),
    ]

    chest_cubes = [
        # Proud withers ridge rising smoothly forward into muscular neck
        _c(-chest_hw * 0.60, chest_hw * 0.60, back_y - 0.70 * bd_s, shoulder_y + 0.04 * bd_s,
           chest_front_z + 0.55 * tlen_s, -1.78 * tlen_s, "back_hide",
           rot_deg=[-4.5, 0.0, 0.0], piv=[0.0, back_y - 0.08 * bd_s, -1.78 * tlen_s]),
        # Chamfered upper shoulder plate (0.08 px lower than waist to guarantee 0 clashes!)
        _c(-chest_hw * 0.88, chest_hw * 0.88, back_y - 1.73 * bd_s, shoulder_y - 0.60 * bd_s,
           chest_front_z + 0.28 * tlen_s, -1.74 * tlen_s, "body_hide"),
        # Muscular broad barrel shoulders (widest torso section)
        _c(-chest_hw, chest_hw, chest_belly_y + 1.42 * bd_s, shoulder_y - 1.38 * bd_s,
           chest_front_z + 0.12 * tlen_s, -1.70 * tlen_s, "body_hide"),
        # Deep sturdy brisket lower chest
        _c(-chest_hw * 0.83, chest_hw * 0.83, chest_belly_y + 0.16 * bd_s, chest_belly_y + 1.72 * bd_s,
           chest_front_z + 0.26 * tlen_s, -1.76 * tlen_s, "belly_hide"),
        # Ventral sternum keel between front legs
        _c(-chest_hw * 0.56, chest_hw * 0.56, chest_belly_y - 0.12 * bd_s, chest_belly_y + 0.58 * bd_s,
           chest_front_z + 0.62 * tlen_s, -1.82 * tlen_s, "belly_hide"),
        # Rounded forward chest/brisket prow (clean Front & 3/4 chest contour!)
        _c(-chest_hw * 0.75, chest_hw * 0.75, chest_belly_y + 0.50 * bd_s, shoulder_y - 1.42 * bd_s,
           chest_front_z - 0.52 * tlen_s, chest_front_z + 1.35 * tlen_s, "body_hide",
           rot_deg=[-12.0, 0.0, 0.0], piv=[0.0, torso_mid_y - 0.35 * bd_s, chest_front_z + 0.42 * tlen_s]),
        # Subtle muscular scapula shoulder caps on left & right sides
        _c( chest_hw * 0.72,  chest_hw * 1.04, belly_y + 1.45 * bd_s, shoulder_y - 1.48 * bd_s,
            shoulder_z - 1.35 * tlen_s, shoulder_z + 1.50 * tlen_s, "body_hide",
            rot_deg=[3.0, -4.0, -3.0], piv=[chest_hw * 0.88, torso_mid_y, shoulder_z]),
        _c(-chest_hw * 1.04, -chest_hw * 0.72, belly_y + 1.45 * bd_s, shoulder_y - 1.48 * bd_s,
            shoulder_z - 1.35 * tlen_s, shoulder_z + 1.50 * tlen_s, "body_hide",
            rot_deg=[3.0,  4.0,  3.0], piv=[-chest_hw * 0.88, torso_mid_y, shoulder_z]),
    ]

    hips_cubes = [
        # Gently sloping croup spine crown (+6 deg pitches rear down smoothly!)
        _c(-hip_hw * 0.62, hip_hw * 0.62, rump_y - 0.76 * bd_s, rump_y + 0.24 * bd_s,
           2.75 * tlen_s, rump_back_z - 1.15 * tlen_s, "back_hide",
           rot_deg=[6.0, 0.0, 0.0], piv=[0.0, rump_y - 0.08 * bd_s, 2.75 * tlen_s]),
        # Chamfered upper pelvis bevel
        _c(-hip_hw * 0.86, hip_hw * 0.86, rump_y - 1.62 * bd_s, rump_y - 0.40 * bd_s,
           2.70 * tlen_s, rump_back_z - 0.82 * tlen_s, "body_hide"),
        # Muscular hindquarters
        _c(-hip_hw, hip_hw, flank_y + 1.00 * bd_s, rump_y - 1.18 * bd_s,
           2.65 * tlen_s, rump_back_z - 0.58 * tlen_s, "body_hide"),
        # Tucked lower flank / groin bevel
        _c(-hip_hw * 0.81, hip_hw * 0.81, flank_y + 0.02 * bd_s, flank_y + 1.38 * bd_s,
           2.72 * tlen_s, rump_back_z - 0.98 * tlen_s, "belly_hide",
           rot_deg=[-6.5, 0.0, 0.0], piv=[0.0, flank_y + 0.62 * bd_s, 4.7 * tlen_s]),
        # Curved rear rump / haunch planes (clean rounded Back silhouette!)
        _c(-hip_hw * 0.78, hip_hw * 0.78, flank_y + 1.05 * bd_s, rump_y - 0.92 * bd_s,
           rump_back_z - 1.65 * tlen_s, rump_back_z - 0.02 * tlen_s, "body_hide",
           rot_deg=[15.0, 0.0, 0.0], piv=[0.0, torso_mid_y + 0.45 * bd_s, rump_back_z - 0.82 * tlen_s]),
        _c(-hip_hw * 0.56, hip_hw * 0.56, flank_y + 0.62 * bd_s, rump_y - 1.65 * bd_s,
           rump_back_z - 1.18 * tlen_s, rump_back_z + 0.14 * tlen_s, "body_hide",
           rot_deg=[-10.0, 0.0, 0.0], piv=[0.0, flank_y + 2.1 * bd_s, rump_back_z - 0.52 * tlen_s]),
        # Subtle sculpted lateral haunch muscle bevels blending hips cleanly into hind thighs
        _c( hip_hw * 0.72,  hip_hw * 1.02, flank_y + 1.10 * bd_s, rump_y - 1.45 * bd_s,
            hip_z - 1.20 * tlen_s, hip_z + 1.35 * tlen_s, "body_hide",
            rot_deg=[-4.0, 5.0, 4.0], piv=[hip_hw * 0.86, torso_mid_y, hip_z]),
        _c(-hip_hw * 1.02, -hip_hw * 0.72, flank_y + 1.10 * bd_s, rump_y - 1.45 * bd_s,
            hip_z - 1.20 * tlen_s, hip_z + 1.35 * tlen_s, "body_hide",
            rot_deg=[-4.0, -5.0, -4.0], piv=[-hip_hw * 0.86, torso_mid_y, hip_z]),
    ]

    # =========================================================================
    # 2. SHORT POWERFUL NECK & AI-STYLE 4-TIER LAYERED BRISTLE MANE (Stage 2)
    #    - NEGATIVE rx sweeps strands (+Y) BACKWARD (+Z).
    #    - POSITIVE +s*rz splays strands (+Y) OUTWARD on side s (+1=L, -1=R)!
    #    - 4 staggered cascading tiers of slender voxel-bristles peaking over the
    #      nape & shoulders and tapering cleanly into mid-back (bare croup behind!).
    # =========================================================================
    neck_piv_y = torso_mid_y + 1.05 * bd_s
    neck_piv_z = chest_front_z + 0.55 * tlen_s
    neck_hw    = chest_hw * 0.74
    neck_len   = 2.35 * (0.45 * tlen_s + 0.55 * head_s)
    head_piv_z = neck_piv_z - neck_len * 0.80
    head_piv_y = neck_piv_y + 0.90 * bd_s

    neck_cubes = [
        # Muscular upper neck crest
        _c(-neck_hw * 0.74, neck_hw * 0.74, neck_piv_y + 0.45 * bd_s, shoulder_y + 0.12 * bd_s,
           head_piv_z - 0.35 * head_s, neck_piv_z + 1.25 * tlen_s, "back_hide",
           rot_deg=[4.0, 0.0, 0.0], piv=[0.0, shoulder_y - 0.75 * bd_s, neck_piv_z - 0.35 * tlen_s]),
        # Thick sturdy neck core (bottom offset +0.18 above chest_belly_y+1.42 so ZERO face clash!)
        _c(-neck_hw, neck_hw, chest_belly_y + 1.62 * bd_s, shoulder_y - 0.86 * bd_s,
           head_piv_z - 0.20 * head_s, neck_piv_z + 1.35 * tlen_s, "body_hide"),
        # Sloped throat connecting cleanly into brisket
        _c(-neck_hw * 0.74, neck_hw * 0.74, chest_belly_y + 0.65 * bd_s, neck_piv_y - 0.20 * bd_s,
           head_piv_z + 0.15 * head_s, neck_piv_z + 1.20 * tlen_s, "belly_hide",
           rot_deg=[-16.0, 0.0, 0.0], piv=[0.0, chest_belly_y + 1.35 * bd_s, neck_piv_z - 0.15 * tlen_s]),
    ]

    # Layered 4-Tier Bristle Mane Builder (Boar: ~102 + 5 crown; Sow: ~58 + 3; Piglet: ~23 + 3)
    mane_neck_piv = [0.0, shoulder_y - 0.25 * bd_s, neck_piv_z - 0.30 * tlen_s]
    mane_back_piv = [0.0, shoulder_y - 0.35 * bd_s, shoulder_z + 1.50 * tlen_s]
    mane_neck_cubes = []
    mane_back_cubes = []

    if mane_s > 0.15:
        mh = 4.35 * mane_s
        mw = 1.52 * bw_s * (0.68 + 0.32 * min(1.0, mane_s))
        is_boar = (vname == "boar")
        is_sow  = (vname == "sow")

        # --- NECK MANE ZONE (z: head_piv_z - 0.35 -> shoulder_z + 0.65) ---
        nz0 = head_piv_z - 0.35 * head_s
        nz1 = shoulder_z + 0.65 * tlen_s
        ny0 = shoulder_y + 0.04 * bd_s

        def _neck_profile(u):
            """Sweeping height envelope peaking majestically over nape & withers."""
            return 0.78 + 0.28 * math.sin(u * math.pi * 0.88 + 0.20)

        # Tier 1: Tall Swept Center Spine Crest (sleek spikes with sunlit tips & sky gaps!)
        n_nc = 12 if is_boar else (8 if is_sow else 5)
        for i in range(n_nc):
            u = i / max(1, n_nc - 1)
            j1, j2, j3 = _jit(101 + i * 7), _jit(203 + i * 11), _jit(307 + i * 13)
            zc = nz0 + (nz1 - nz0) * u + j1 * 0.13 * tlen_s
            yc = ny0 + 0.04 * bd_s - 0.12 * u * bd_s
            ln = mh * _neck_profile(u) * (0.98 + 0.18 * j2)
            th = (0.43 if is_boar else (0.40 if is_sow else 0.40)) * (0.86 + 0.14 * bw_s)
            rx = -(28.0 + 22.0 * u) + j3 * 5.5
            rz = (5.0 if (i % 2 == 0) else -5.0) + j1 * 5.0
            ry = j2 * 8.0
            part = "mane_tip" if (i % 3 == 1 and not is_sow) else ("mane_warm" if i % 2 == 0 else "mane_mid")
            if vname == "piglet":
                part = "mane_tip" if i % 2 == 1 else "mane_mid"
            mane_neck_cubes.append(_bristle(
                j1 * 0.16 * mw, yc, zc, ln, th, th * 1.12, [rx, ry, rz], part, embed=0.55 * bd_s,
            ))

        # Tier 2: Inner Upper Flank Rows (staggered outward-sweeping spikes!)
        n_ni = 11 if is_boar else (7 if is_sow else 4)
        for s in (1, -1):
            for i in range(n_ni):
                u = (i + 0.35) / max(1, n_ni)
                j1, j2, j3 = _jit(401 + i * 9 + s * 17), _jit(503 + i * 13 + s * 19), _jit(607 + i * 5 + s * 23)
                zc = nz0 + (nz1 - nz0) * u + j1 * 0.13 * tlen_s
                xc = s * (0.50 + 0.26 * math.sin(u * math.pi) + 0.08 * j2) * mw
                yc = ny0 - 0.18 * bd_s - 0.14 * u * bd_s
                ln = mh * _neck_profile(u) * (0.86 + 0.18 * j2)
                th = (0.42 if is_boar else (0.39 if is_sow else 0.37)) * (0.86 + 0.14 * bw_s)
                rx = -(34.0 + 20.0 * u) + j3 * 6.0
                rz = s * (21.0 + 10.0 * u + j1 * 6.0)      # POSITIVE +s*rz splays cleanly OUTWARD!
                ry = s * -(8.0 + 6.0 * u + j2 * 6.0)
                part = "mane_warm" if (i % 3 == 0) else ("mane_mid" if i % 2 == 1 else "mane_dark")
                mane_neck_cubes.append(_bristle(
                    xc, yc, zc, ln, th, th * 1.08, [rx, ry, rz], part, embed=0.55 * bd_s,
                ))

        # Tier 3: Lush Shoulder-Drape Side Rows (Boar & Sow — cascading wild neck & shoulder collar!)
        if not (vname == "piglet"):
            n_no = 11 if is_boar else 6
            for s in (1, -1):
                for i in range(n_no):
                    u = (i + 0.25) / max(1, n_no)
                    j1, j2, j3 = _jit(701 + i * 11 + s * 29), _jit(809 + i * 7 + s * 31), _jit(907 + i * 13 + s * 37)
                    zc = nz0 + 0.20 * tlen_s + (nz1 - nz0 - 0.15 * tlen_s) * u + j1 * 0.14 * tlen_s
                    xc = s * (1.02 + 0.42 * math.sin(u * math.pi * 0.9) + 0.08 * j2) * mw
                    yc = ny0 - 0.52 * bd_s - 0.20 * u * bd_s
                    ln = mh * _neck_profile(u) * (0.70 + 0.16 * j2)
                    th = (0.41 if is_boar else 0.38) * (0.86 + 0.14 * bw_s)
                    rx = -(40.0 + 20.0 * u) + j3 * 6.5
                    rz = s * (42.0 + 14.0 * u + j1 * 7.0)
                    ry = s * -(14.0 + 8.0 * u + j2 * 6.0)
                    part = "mane_mid" if (i % 3 == 1) else "mane_dark"
                    mane_neck_cubes.append(_bristle(
                        xc, yc, zc, ln, th, th * 1.08, [rx, ry, rz], part, embed=0.55 * bd_s,
                    ))

        # Tier 4: Sunlit Flyaway Over-Crest Needles (Boar hero wild silhouette!)
        if is_boar:
            for s in (1, -1):
                for i in range(7):
                    u = (i + 0.35) / 7.0
                    j1, j2, j3 = _jit(1009 + i * 17 + s * 41), _jit(1103 + i * 19 + s * 43), _jit(1201 + i * 23 + s * 47)
                    zc = nz0 + (nz1 - nz0) * u + j1 * 0.18 * tlen_s
                    xc = s * (0.28 + 0.18 * u) * mw
                    yc = ny0 + 0.10 * bd_s - 0.10 * u * bd_s
                    ln = mh * _neck_profile(u) * (1.10 + 0.16 * j2)
                    th = 0.34 * (0.86 + 0.14 * bw_s)
                    rx = -(34.0 + 22.0 * u) + j3 * 7.0
                    rz = s * (12.0 + 14.0 * u + j1 * 6.0)
                    ry = s * -(6.0 + j2 * 6.0)
                    part = "mane_tip" if (i % 2 == 0) else "mane_warm"
                    mane_neck_cubes.append(_bristle(
                        xc, yc, zc, ln, th, th * 1.04, [rx, ry, rz], part, embed=0.45 * bd_s,
                    ))

        # --- BACK MANE ZONE (z: shoulder_z + 0.70 -> mid-back +3.10, bare croup behind!) ---
        bz0 = shoulder_z + 0.70 * tlen_s
        bz1 = 3.05 * tlen_s
        by0 = shoulder_y - 0.10 * bd_s

        def _back_profile(u):
            """Graceful windswept taper from proud withers peak down into smooth bare croup."""
            return max(0.22, (1.0 - 0.74 * (u ** 1.08)) * 0.96)

        # Tier 1: Tapering Center Spine Ridge
        n_bc = 12 if is_boar else (8 if is_sow else 4)
        for i in range(n_bc):
            u = i / max(1, n_bc - 1)
            j1, j2, j3 = _jit(1301 + i * 7), _jit(1409 + i * 11), _jit(1511 + i * 13)
            zc = bz0 + (bz1 - bz0) * u + j1 * 0.14 * tlen_s
            yc = by0 - 0.68 * u * bd_s
            ln = mh * _back_profile(u) * (0.96 + 0.18 * j2)
            th = (0.42 if is_boar else (0.39 if is_sow else 0.38)) * (1.0 - 0.24 * u) * (0.86 + 0.14 * bw_s)
            rx = -(46.0 + 24.0 * u) + j3 * 5.0
            rz = (4.5 if (i % 2 == 0) else -4.5) + j1 * 5.0
            ry = j2 * 7.0
            part = "mane_tip" if (i % 3 == 0 and u < 0.78) else ("mane_warm" if i % 2 == 1 else "mane_mid")
            if vname == "piglet":
                part = "mane_tip" if i % 2 == 0 else "mane_mid"
            mane_back_cubes.append(_bristle(
                j1 * 0.14 * mw, yc, zc, ln, th, th * 1.12, [rx, ry, rz], part, embed=0.50 * bd_s,
            ))

        # Tier 2: Tapering Upper Flank Rows
        n_bi = 11 if is_boar else (6 if is_sow else 3)
        for s in (1, -1):
            for i in range(n_bi):
                u = (i + 0.30) / max(1, n_bi)
                j1, j2, j3 = _jit(1601 + i * 9 + s * 17), _jit(1709 + i * 13 + s * 19), _jit(1801 + i * 5 + s * 23)
                zc = bz0 + (bz1 - bz0) * (u * 0.94) + j1 * 0.14 * tlen_s
                xc = s * (0.60 - 0.30 * u + 0.06 * j2) * mw
                yc = by0 - 0.24 * bd_s - 0.68 * u * bd_s
                ln = mh * _back_profile(u) * (0.82 + 0.16 * j2)
                th = (0.40 if is_boar else (0.37 if is_sow else 0.35)) * (1.0 - 0.24 * u) * (0.86 + 0.14 * bw_s)
                rx = -(50.0 + 22.0 * u) + j3 * 5.0
                rz = s * (22.0 + 9.0 * (1.0 - u) + j1 * 6.0)
                ry = s * -(9.0 + j2 * 6.0)
                part = "mane_warm" if (i % 3 == 1 and u < 0.68) else ("mane_mid" if i % 2 == 0 else "mane_dark")
                mane_back_cubes.append(_bristle(
                    xc, yc, zc, ln, th, th * 1.08, [rx, ry, rz], part, embed=0.50 * bd_s,
                ))

        # Tier 3: Lower Withers-to-Flank Shaggy Drape (front 65% of back!)
        if not (vname == "piglet"):
            n_bo = 7 if is_boar else 2
            for s in (1, -1):
                for i in range(n_bo):
                    u = (i + 0.25) / max(1, n_bo)
                    j1, j2, j3 = _jit(1901 + i * 11 + s * 29), _jit(2003 + i * 7 + s * 31), _jit(2111 + i * 13 + s * 37)
                    zc = bz0 + (bz1 - bz0) * (u * 0.64) + j1 * 0.14 * tlen_s
                    xc = s * (1.16 - 0.38 * u + 0.06 * j2) * mw
                    yc = by0 - 0.58 * bd_s - 0.48 * u * bd_s
                    ln = mh * _back_profile(u * 0.65) * (0.64 + 0.16 * j2)
                    th = (0.39 if is_boar else 0.36) * (0.86 + 0.14 * bw_s)
                    rx = -(52.0 + 18.0 * u) + j3 * 6.0
                    rz = s * (44.0 + 10.0 * (1.0 - u) + j1 * 6.0)
                    ry = s * -(13.0 + j2 * 6.0)
                    part = "mane_mid" if (i % 2 == 0) else "mane_dark"
                    mane_back_cubes.append(_bristle(
                        xc, yc, zc, ln, th, th * 1.08, [rx, ry, rz], part, embed=0.50 * bd_s,
                    ))

        # Tier 4: Sunlit Withers Flyaway Needles (Boar only!)
        if is_boar:
            for s in (1, -1):
                for i in range(5):
                    u = (i + 0.25) / 5.2
                    j1, j2, j3 = _jit(2203 + i * 17 + s * 41), _jit(2309 + i * 19 + s * 43), _jit(2411 + i * 23 + s * 47)
                    zc = bz0 + (bz1 - bz0) * (u * 0.78) + j1 * 0.16 * tlen_s
                    xc = s * (0.28 + 0.16 * (1.0 - u)) * mw
                    yc = by0 + 0.02 * bd_s - 0.50 * u * bd_s
                    ln = mh * _back_profile(u * 0.75) * (1.06 + 0.16 * j2)
                    th = 0.33 * (0.86 + 0.14 * bw_s)
                    rx = -(50.0 + 18.0 * u) + j3 * 6.0
                    rz = s * (14.0 + 9.0 * (1.0 - u) + j1 * 5.0)
                    ry = s * -(7.0 + j2 * 5.0)
                    part = "mane_tip"
                    mane_back_cubes.append(_bristle(
                        xc, yc, zc, ln, th, th * 1.04, [rx, ry, rz], part, embed=0.42 * bd_s,
                    ))

    # =========================================================================
    # 3. SCULPTED SHOVEL HEAD WITH CARVED 3D ORBITAL EYE SOCKETS (v5)
    #    - Rear cranium + narrowed inter-orbital bridge physically CARVE deep
    #      recessed eye alcoves directly into the upper skull!
    #    - Continuous flat-browed forehead canopy overhangs both sockets seamlessly
    #      (ZERO floating brow blocks, ZERO bug-eye side bulges from Front!)
    #    - Single-plane 30-deg angled recessed eyes ([DARK inner pupil][WHITE outer
    #      sclera corner] + dark outer temple rim) read as ONE crisp expressive eye
    #      from dead-on Front, Hero 3/4, AND Side!
    # =========================================================================
    head_hw  = 3.16 * head_s
    snout_hw = 2.06 * head_s
    disc_hw  = 2.34 * head_s
    head_top = head_piv_y + 2.92 * head_s

    # Smooth continuous downward shovel snout axis (+32 deg in GeckoLib!)
    snout_slope = 32.0
    snout_len   = 5.85 * snout_s
    rad_s       = math.radians(snout_slope)
    snout_base_z = head_piv_z - 1.55 * head_s
    snout_base_y = head_piv_y + 0.85 * head_s
    snout_tip_z  = snout_base_z - math.cos(rad_s) * snout_len   # ~ -14.7 px
    snout_tip_y  = snout_base_y - math.sin(rad_s) * snout_len   # ~  7.5 px

    mid_z = (snout_base_z + snout_tip_z) * 0.5
    mid_y = (snout_base_y + snout_tip_y) * 0.5

    # Carved eye socket vertical & longitudinal envelope
    is_baby = (vname == "piglet")
    eye_h   = (1.26 if is_baby else 1.08) * head_s
    eye_y1  = head_top - (0.56 if is_baby else 0.62) * head_s
    eye_y0  = eye_y1 - eye_h
    eye_yc  = (eye_y0 + eye_y1) * 0.5
    eye_z_back  = head_piv_z - 1.30 * head_s   # rear orbital wall of cranium
    eye_z_front = head_piv_z - 2.92 * head_s   # forward-set carved eye socket (clear of snout bridge at 3/4!)
    bridge_hw   = head_hw * 0.52               # sleek inter-orbital bridge carving deep left & right alcoves!

    head_cubes = [
        # 1. Rear cranium behind the eyes (full width; encloses back of both eye sockets solidly!)
        _c(-head_hw * 0.96, head_hw * 0.96, head_piv_y - 1.55 * head_s, head_top - 0.12 * head_s,
           eye_z_back, head_piv_z + 1.55 * head_s, "head_hide"),
        # 2. Lower cranium / cheek block beneath the carved eye sockets (offset +0.05 on y0 -> ZERO clash!)
        _c(-head_hw * 0.95, head_hw * 0.95, head_piv_y - 1.50 * head_s, eye_y0 + 0.04 * head_s,
           eye_z_front - 0.12 * head_s, eye_z_back + 0.10 * head_s, "head_hide"),
        # 3. Narrowed forehead bridge BETWEEN left & right carved eye alcoves (real 3D socket depth!)
        _c(-bridge_hw, bridge_hw, eye_y0 - 0.06 * head_s, eye_y1 + 0.14 * head_s,
           eye_z_front - 0.30 * head_s, eye_z_back + 0.12 * head_s, "head_hide"),
        # 4. Heavy continuous flat-browed forehead canopy overhanging BOTH carved eye sockets!
        _c(-head_hw * 0.98, head_hw * 0.98, eye_y1 - 0.02 * head_s, head_top + 0.04 * head_s,
           eye_z_front - 0.38 * head_s, head_piv_z + 1.25 * head_s, "back_hide",
           rot_deg=[8.0, 0.0, 0.0], piv=[0.0, head_top - 0.25 * head_s, head_piv_z - 0.75 * head_s]),

        # 6. Continuous Smooth Sloped Shovel Snout Bridge (+32 deg downward plane, strictly clear of eye sockets!)
        _c(-snout_hw * 1.00, snout_hw * 1.00, mid_y - 1.18 * head_s, mid_y + 1.14 * head_s,
           mid_z - snout_len * 0.52, mid_z + snout_len * 0.38, "head_hide",
           rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, mid_y + 0.05 * head_s, mid_z]),
        # Tapered upper nose-bridge glabella ridge flowing seamlessly out of inter-orbital bridge!
        _c(-bridge_hw * 0.90, bridge_hw * 0.90, mid_y + 0.84 * head_s, mid_y + 1.46 * head_s,
           mid_z - snout_len * 0.48, mid_z + snout_len * 0.50, "back_hide",
           rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, mid_y + 0.05 * head_s, mid_z]),
        # Lower forward snout taper seamlessly backing the broad flat dark snout disc
        _c(-snout_hw * 0.98, snout_hw * 0.98, snout_tip_y - 1.05 * head_s, snout_tip_y + 1.32 * head_s,
           snout_tip_z + 0.05 * snout_s, snout_tip_z + 3.15 * snout_s, "head_hide",
           rot_deg=[24.0, 0.0, 0.0], piv=[0.0, snout_tip_y + 0.14 * head_s, snout_tip_z + 1.55 * snout_s]),

        # 7. Broad Flat Dark Rectangular Snout Disc with Sculpted 3D Nostrils & Alae Rims!
        _c(-disc_hw * 1.00, disc_hw * 1.00, snout_tip_y - 1.25 * head_s, snout_tip_y + 1.18 * head_s,
           snout_tip_z - 0.58 * snout_s, snout_tip_z + 0.55 * snout_s, "snout_disc",
           rot_deg=[18.0, 0.0, 0.0], piv=[0.0, snout_tip_y - 0.02 * head_s, snout_tip_z]),
        # Slightly inset dark snout front plate
        _c(-disc_hw * 0.82, disc_hw * 0.82, snout_tip_y - 0.96 * head_s, snout_tip_y + 0.90 * head_s,
           snout_tip_z - 0.72 * snout_s, snout_tip_z - 0.36 * snout_s, "snout_dark",
           rot_deg=[18.0, 0.0, 0.0], piv=[0.0, snout_tip_y - 0.02 * head_s, snout_tip_z]),
        # Subtle upper rooting-disc rim bevel (bold Minecraft pig-disc contour!)
        _c(-disc_hw * 0.88, disc_hw * 0.88, snout_tip_y + 0.92 * head_s, snout_tip_y + 1.28 * head_s,
           snout_tip_z - 0.66 * snout_s, snout_tip_z + 0.22 * snout_s, "snout_rim",
           rot_deg=[18.0, 0.0, 0.0], piv=[0.0, snout_tip_y - 0.02 * head_s, snout_tip_z]),
        # Central philtrum ridge separating the two recessed dark nostrils
        _c(-disc_hw * 0.14, disc_hw * 0.14, snout_tip_y - 0.86 * head_s, snout_tip_y + 0.78 * head_s,
           snout_tip_z - 0.82 * snout_s, snout_tip_z - 0.42 * snout_s, "snout_disc",
           rot_deg=[18.0, 0.0, 0.0], piv=[0.0, snout_tip_y - 0.02 * head_s, snout_tip_z]),

        # 8. Sealed 3D Upper Mouth Interior (Vaulted Palate + Cheek Molars — 100% hidden when jaw=0!)
        _c(-snout_hw * 0.46, snout_hw * 0.46, mid_y - 0.96 * head_s, mid_y - 0.56 * head_s,
           mid_z - snout_len * 0.32, mid_z + snout_len * 0.18, "mouth_roof",
           rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, mid_y + 0.05 * head_s, mid_z]),
    ]

    # Sculpted 3D Deep Nostrils + Outer Alae Rims on Snout Disc & Sealed Upper Gum/Molar Strips
    disc_piv = [0.0, snout_tip_y - 0.02 * head_s, snout_tip_z]
    for s in (1, -1):
        # Deep dark recessed nostril pit
        head_cubes.append(_c(
            s * disc_hw * 0.20, s * disc_hw * 0.62,
            snout_tip_y - 0.46 * head_s, snout_tip_y + 0.46 * head_s,
            snout_tip_z - 0.86 * snout_s, snout_tip_z - 0.54 * snout_s,
            "nostril_pit", rot_deg=[18.0, 0.0, 0.0], piv=disc_piv,
        ))
        # Subtle outer nostril wing (ala) bevel framing each nostril cleanly
        head_cubes.append(_c(
            s * disc_hw * 0.62, s * disc_hw * 0.86,
            snout_tip_y - 0.62 * head_s, snout_tip_y + 0.62 * head_s,
            snout_tip_z - 0.80 * snout_s, snout_tip_z - 0.46 * snout_s,
            "snout_rim", rot_deg=[18.0, 0.0, 0.0], piv=disc_piv,
        ))
        # Sealed upper cheek molar row tucked strictly inside closed snout cavity
        head_cubes.append(_c(
            s * snout_hw * 0.32, s * snout_hw * 0.54,
            mid_y - 1.04 * head_s, mid_y - 0.72 * head_s,
            mid_z - snout_len * 0.24, mid_z + snout_len * 0.14,
            "tooth_molar", rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, mid_y + 0.05 * head_s, mid_z],
        ))

    # Forehead Crown Bristle Fringe between ears (seamlessly links head into mane_neck!)
    if mane_s > 0.15:
        cr_mh = (2.15 if vname == "boar" else (1.55 if vname == "sow" else 0.88)) * head_s
        cr_specs = (
            [(0.0, -0.35, 1.04, -18.0, 0.0, "mane_warm"),
             (0.54, -0.05, 0.94, -22.0,  11.0, "mane_mid"),
             (-0.54, -0.05, 0.94, -22.0, -11.0, "mane_mid"),
             (1.02,  0.30, 0.82, -26.0,  22.0, "mane_dark"),
             (-1.02,  0.30, 0.82, -26.0, -22.0, "mane_dark")]
            if vname == "boar" else
            [(0.0, -0.25, 1.00, -19.0, 0.0, "mane_warm"),
             (0.62,  0.10, 0.86, -24.0,  14.0, "mane_mid"),
             (-0.62,  0.10, 0.86, -24.0, -14.0, "mane_mid")]
        )
        for idx, (cx, cz_off, lmul, rx, rz, pt) in enumerate(cr_specs):
            th = (0.48 if vname == "boar" else 0.42) * head_s
            head_cubes.append(_bristle(
                cx * head_s, head_top - 0.04 * head_s, head_piv_z + cz_off * head_s,
                cr_mh * lmul, th, th * 1.10, [rx, _jit(3100 + idx) * 6.0, rz], pt, embed=0.40 * head_s,
            ))

    # Cheekbones, Lower Orbital Rims, Fleshy Tusk Sheaths & Sculpted Geometric Warts
    tusk_anchor_x = snout_hw * 0.94
    tusk_anchor_y = snout_tip_y + 0.05 * head_s
    tusk_anchor_z = snout_tip_z + 1.65 * snout_s

    for s in (1, -1):
        # Broad flared cheekbone & zygomatic lower-eye shelf cradling the carved socket from below!
        head_cubes.append(_c(
            s * head_hw * 0.62, s * head_hw * 1.04,
            head_piv_y - 1.85 * head_s, eye_y0 + 0.06 * head_s,
            head_piv_z - 2.65 * head_s, head_piv_z + 0.45 * head_s,
            "head_hide", rot_deg=[14.0, s * -10.0, s * 6.0],
            piv=[s * head_hw * 0.84, head_piv_y - 0.55 * head_s, head_piv_z - 1.10 * head_s],
        ))
        # Dark recessed back-wall shadow inside each carved eye alcove (adds clean depth!)
        head_cubes.append(_c(
            s * (bridge_hw - 0.04 * head_s), s * (head_hw * 0.94),
            eye_y0 - 0.02 * head_s, eye_y1 + 0.02 * head_s,
            eye_z_front + 0.55 * head_s, eye_z_back + 0.08 * head_s,
            "back_hide",
        ))
        # Fleshy upper-lip tusk flange / sheath along lower snout (clean socket for sweeping tusks!)
        if tusk_s > 0.05:
            head_cubes.append(_c(
                s * snout_hw * 0.62, s * (snout_hw * 1.18 + 0.28 * tusk_s),
                tusk_anchor_y - 0.80 * head_s, tusk_anchor_y + 0.78 * head_s,
                tusk_anchor_z - 0.98 * snout_s, tusk_anchor_z + 1.08 * snout_s,
                "wart_hide", rot_deg=[18.0, s * -14.0, s * 10.0],
                piv=[s * snout_hw * 0.90, tusk_anchor_y, tusk_anchor_z],
            ))
            # Sculpted outer lip collar rim hugging the upper tusk root cleanly!
            head_cubes.append(_c(
                s * (snout_hw * 1.06), s * (snout_hw * 1.28 + 0.34 * tusk_s),
                tusk_anchor_y - 0.56 * head_s, tusk_anchor_y + 0.58 * head_s,
                tusk_anchor_z - 0.64 * snout_s, tusk_anchor_z + 0.76 * snout_s,
                "snout_disc", rot_deg=[18.0, s * -14.0, s * 10.0],
                piv=[s * snout_hw * 0.90, tusk_anchor_y, tusk_anchor_z],
            ))
        # Sculpted 3-Tier Geometric Suborbital Cheek Warts (bold, charismatic faceted pads below eyes!)
        if wart_s > 0.15:
            ww = 1.08 * wart_s * head_s
            wh = 0.86 * wart_s * head_s
            wz = 1.10 * wart_s * head_s
            wx0 = head_hw * 0.86
            wy0 = head_piv_y - 0.58 * head_s
            wz0 = head_piv_z - 2.35 * head_s
            head_cubes.append(_c(
                s * (wx0 - 0.18 * head_s), s * (wx0 + ww),
                wy0 - wh, wy0 + wh * 0.88,
                wz0 - wz, wz0 + wz * 0.85,
                "wart_hide", rot_deg=[16.0, s * -14.0, s * 14.0],
                piv=[s * wx0, wy0, wz0],
            ))
            # Mid faceted chamfered bevel
            head_cubes.append(_c(
                s * (wx0 + ww * 0.38), s * (wx0 + ww * 1.16),
                wy0 - wh * 0.72, wy0 + wh * 0.62,
                wz0 - wz * 0.72, wz0 + wz * 0.60,
                "wart_tip", rot_deg=[16.0, s * -14.0, s * 14.0],
                piv=[s * wx0, wy0, wz0],
            ))
            # Crisp outer sculptural crown cap (Boar hero cheek-guard prominence!)
            if vname == "boar":
                head_cubes.append(_c(
                    s * (wx0 + ww * 0.84), s * (wx0 + ww * 1.38),
                    wy0 - wh * 0.44, wy0 + wh * 0.36,
                    wz0 - wz * 0.44, wz0 + wz * 0.36,
                    "wart_tip", rot_deg=[16.0, s * -14.0, s * 14.0],
                    piv=[s * wx0, wy0, wz0],
                ))
        # Secondary smaller 2-tier lower snout-side wart (Boar only!)
        if v["snout_warts"] and wart_s > 0.5:
            sw_x = snout_hw * 0.96
            sw_y = mid_y - 0.35 * head_s
            sw_z = mid_z - 0.45 * snout_s
            head_cubes.append(_c(
                s * (sw_x - 0.15 * head_s), s * (sw_x + 0.64 * wart_s * head_s),
                sw_y - 0.50 * head_s, sw_y + 0.46 * head_s,
                sw_z - 0.56 * snout_s, sw_z + 0.56 * snout_s,
                "wart_hide", rot_deg=[22.0, s * -14.0, s * 8.0],
                piv=[s * sw_x, sw_y, sw_z],
            ))
            head_cubes.append(_c(
                s * (sw_x + 0.28 * wart_s * head_s), s * (sw_x + 0.86 * wart_s * head_s),
                sw_y - 0.30 * head_s, sw_y + 0.28 * head_s,
                sw_z - 0.34 * snout_s, sw_z + 0.34 * snout_s,
                "wart_tip", rot_deg=[22.0, s * -14.0, s * 8.0],
                piv=[s * sw_x, sw_y, sw_z],
            ))

    # --- RECESSED SINGLE-PLANE 34-DEG ORBITAL EYES (Cape Buffalo Approved Pattern!) ---
    # Sits CLEANLY INSIDE the carved alcove (between bridge_hw and head_hw*0.95) on ONE flat 34-deg
    # angled plane: [DARK inner pupil (68%)][BRIGHT white sclera corner (32%)] + dark outer temple rim!
    # Clear of the tapered snout bridge from Front, Front-3/4, Hero 3/4, Side, AND Top-Front!
    eye_yaw = 34.0
    ex_in   = bridge_hw - 0.04 * head_s                          # tucked seamlessly against inter-orbital bridge
    ex_mid  = ex_in + (0.96 if is_baby else 0.94) * head_s       # bold crisp dark pupil/iris width
    ex_out  = ex_mid + (0.38 if is_baby else 0.42) * head_s      # crisp bright outer sclera highlight
    ex_rim  = ex_out + 0.24 * head_s                             # dark temple rim capping outer corner cleanly!
    ep_x    = (ex_in + ex_out) * 0.5
    ep_z    = eye_z_front + 0.24 * head_s

    for s in (1, -1):
        epiv = [s * ep_x, eye_yc, ep_z]
        erot = [0.0, s * -eye_yaw, 0.0]
        # Crisp bright white outer sclera corner (flush on the exact 34-deg orbital plane!)
        head_cubes.append(_c(
            s * ex_mid, s * ex_out,
            eye_y0 + 0.03 * head_s, eye_y1 - 0.03 * head_s,
            ep_z - 0.22 * head_s, ep_z + 0.28 * head_s,
            "eye_white", rot_deg=erot, piv=epiv,
        ))
        # Dark outer temple/eyelid rim capping the rear-outer edge so ZERO white sticks out sideways!
        head_cubes.append(_c(
            s * ex_out, s * ex_rim,
            eye_y0 - 0.04 * head_s, eye_y1 + 0.04 * head_s,
            ep_z - 0.24 * head_s, ep_z + 0.44 * head_s,
            "back_hide", rot_deg=erot, piv=epiv,
        ))

    def _make_eye_parts(s):
        epiv = [s * ep_x, eye_yc, ep_z]
        erot = [0.0, s * -eye_yaw, 0.0]
        # Articulated brow shelf sitting FLUSH along the forehead canopy overhang (zero gap!)
        brow_roll = -2.0 if is_baby else -8.0
        brow_c = [_c(
            s * (ex_in - 0.14 * head_s), s * (ex_rim + 0.08 * head_s),
            eye_y1 - 0.04 * head_s, eye_y1 + 0.50 * head_s,
            ep_z - 0.40 * head_s, ep_z + 0.44 * head_s,
            "back_hide", rot_deg=[10.0, s * -eye_yaw, s * brow_roll],
            piv=[s * ep_x, eye_y1 + 0.12 * head_s, ep_z],
        )]
        # Inner bold dark pupil/iris sitting flush beside sclera on the EXACT same 34-deg orbital plane!
        pupil_c = [_c(
            s * ex_in, s * ex_mid,
            eye_y0 + 0.02 * head_s, eye_y1 - 0.02 * head_s,
            ep_z - 0.26 * head_s, ep_z + 0.26 * head_s,
            "eye_pupil", rot_deg=erot, piv=epiv,
        )]
        # Flush upper eyelid tucked cleanly inside top rim of socket (scales down cleanly to blink!)
        lid_c = [_c(
            s * (ex_in - 0.04 * head_s), s * (ex_out + 0.04 * head_s),
            eye_y1 - 0.10 * head_s, eye_y1 + 0.06 * head_s,
            ep_z - 0.28 * head_s, ep_z + 0.28 * head_s,
            "head_hide", rot_deg=erot, piv=[s * ep_x, eye_y1, ep_z],
        )]
        return brow_c, pupil_c, lid_c

    brow_l_c, pupil_l_c, lid_l_c = _make_eye_parts(1)
    brow_r_c, pupil_r_c, lid_r_c = _make_eye_parts(-1)
    eye_x, eye_y, eye_z = ep_x, eye_yc, ep_z

    # --- Perky Pointed Upright Cupped Ears (Outward Flare + Sculpted Rims & Inner Ear Fur!) ---
    ear_piv_y = head_top - 0.22 * head_s
    ear_piv_z = head_piv_z - 0.22 * head_s
    ear_piv_x = head_hw * 0.78

    def _make_ear(s):
        ec = []
        eh = 2.85 * ear_s
        ew = 1.06 * ear_s
        ed = 0.44 * ear_s
        # Positive +s*rz flares ear tips subtly OUTWARD & perky (positive +rx tilts slightly forward!)
        erot = [11.0, s * -18.0, s * 11.0]
        epiv = [s * ear_piv_x, ear_piv_y, ear_piv_z]
        # Outer ear cup shell
        ec.append(_c(
            s * (ear_piv_x - 0.22 * ear_s), s * (ear_piv_x + ew * 1.14),
            ear_piv_y - 0.18 * ear_s, ear_piv_y + eh * 0.76,
            ear_piv_z - ed, ear_piv_z + ed * 1.10,
            "ear_outer", rot_deg=erot, piv=epiv,
        ))
        # Tapered pointed dark-rimmed ear tip
        ec.append(_c(
            s * (ear_piv_x + ew * 0.08), s * (ear_piv_x + ew * 0.90),
            ear_piv_y + eh * 0.60, ear_piv_y + eh * 1.10,
            ear_piv_z - ed * 0.70, ear_piv_z + ed * 0.80,
            "ear_tip", rot_deg=[13.0, s * -18.0, s * 10.0], piv=epiv,
        ))
        # Warm inner ear scoop facing forward
        ec.append(_c(
            s * (ear_piv_x + ew * 0.06), s * (ear_piv_x + ew * 0.88),
            ear_piv_y + 0.10 * ear_s, ear_piv_y + eh * 0.70,
            ear_piv_z - ed * 1.14, ear_piv_z - ed * 0.28,
            "ear_inner", rot_deg=erot, piv=epiv,
        ))
        # Sculpted outer ear helix rim (tucked flush into ear cup wall for crisp 3D depth!)
        ec.append(_c(
            s * (ear_piv_x + ew * 0.80), s * (ear_piv_x + ew * 1.18),
            ear_piv_y + 0.02 * ear_s, ear_piv_y + eh * 0.72,
            ear_piv_z - ed * 1.12, ear_piv_z - ed * 0.16,
            "ear_outer", rot_deg=erot, piv=epiv,
        ))
        # Soft pale-ochre inner ear fur tuft peeking gently from the lower ear cup
        ec.append(_c(
            s * (ear_piv_x + ew * 0.12), s * (ear_piv_x + ew * 0.64),
            ear_piv_y + 0.06 * ear_s, ear_piv_y + eh * 0.28,
            ear_piv_z - ed * 1.24, ear_piv_z - ed * 0.56,
            "ear_fur", rot_deg=erot, piv=epiv,
        ))
        return ec

    ear_l_c = _make_ear(1)
    ear_r_c = _make_ear(-1)

    # --- Articulated Lower Jaw + Sealed Lower Mouth + Fanned Pale Cheek Sideburns + 2-Part Tongue ---
    jaw_piv_y = head_piv_y - 1.30 * head_s
    jaw_piv_z = head_piv_z - 1.35 * head_s
    jaw_hw    = snout_hw * 0.80
    jaw_len   = snout_len * 0.82
    jaw_mid_z = jaw_piv_z - math.cos(rad_s) * (jaw_len * 0.48)
    jaw_mid_y = jaw_piv_y - math.sin(rad_s) * (jaw_len * 0.48) - 0.25 * head_s
    jaw_cubes = [
        # Lower jaw slopes cleanly parallel (+32 deg!) underneath the snout bridge!
        _c(-jaw_hw, jaw_hw, jaw_mid_y - 0.62 * head_s, jaw_mid_y + 0.56 * head_s,
           jaw_mid_z - jaw_len * 0.48, jaw_mid_z + jaw_len * 0.50, "jaw_hide",
           rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, jaw_mid_y, jaw_mid_z]),
        # Sealed lower mouth gum floor (tucked strictly inside closed jaw cavity!)
        _c(-jaw_hw * 0.54, jaw_hw * 0.54, jaw_mid_y + 0.04 * head_s, jaw_mid_y + 0.36 * head_s,
           jaw_mid_z - jaw_len * 0.30, jaw_mid_z + jaw_len * 0.28, "mouth_gum",
           rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, jaw_mid_y, jaw_mid_z]),
        # Sealed lower front incisor tooth bar (tucked strictly inside front chin!)
        _c(-jaw_hw * 0.42, jaw_hw * 0.42, jaw_mid_y + 0.14 * head_s, jaw_mid_y + 0.40 * head_s,
           jaw_mid_z - jaw_len * 0.36, jaw_mid_z - jaw_len * 0.18, "tooth_molar",
           rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, jaw_mid_y, jaw_mid_z]),
    ]
    # Charming Fanned Pale Cream Cheek "Sideburns" peeking below the warts along the adult jawline!
    if vname != "piglet":
        for s in (1, -1):
            sb_specs = [
                # (z_off, y_off, w_len, thick, rx, ry, rz, part)
                (-0.25, -0.52, 1.32, 0.34, 20.0, -16.0,  26.0, "cheek_whisker"),
                (-0.92, -0.82, 1.44, 0.32, 24.0, -18.0,  32.0, "cheek_whisker_tip"),
                (-1.58, -1.08, 1.18, 0.30, 28.0, -20.0,  36.0, "cheek_whisker"),
            ]
            for zoff, yoff, wlen, thk, rx, ry, rz, pt in sb_specs:
                jaw_cubes.append(_c(
                    s * (jaw_hw * 0.76), s * (jaw_hw * 0.76 + wlen * head_s),
                    jaw_piv_y + (yoff - thk) * head_s, jaw_piv_y + (yoff + thk) * head_s,
                    jaw_piv_z + (zoff - 0.42) * snout_s, jaw_piv_z + (zoff + 0.42) * snout_s,
                    pt, rot_deg=[rx, s * ry, s * rz],
                    piv=[s * jaw_hw * 0.85, jaw_piv_y + yoff * head_s, jaw_piv_z + zoff * snout_s],
                ))
    # Hidden 2-Segment 3D Articulated Tongue tucked 100% inside closed jaw (strictly 0 clashes!)
    tongue_piv = [0.0, jaw_mid_y + 0.22 * head_s, jaw_mid_z + 0.35 * snout_s]
    tongue_cubes = [
        # Broad tongue body
        _c(-jaw_hw * 0.40, jaw_hw * 0.40, jaw_mid_y + 0.14 * head_s, jaw_mid_y + 0.45 * head_s,
           jaw_mid_z - jaw_len * 0.15, jaw_mid_z + jaw_len * 0.23, "tongue",
           rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, jaw_mid_y, jaw_mid_z]),
        # Tapered rounded tongue tip
        _c(-jaw_hw * 0.26, jaw_hw * 0.26, jaw_mid_y + 0.18 * head_s, jaw_mid_y + 0.42 * head_s,
           jaw_mid_z - jaw_len * 0.32, jaw_mid_z - jaw_len * 0.06, "tongue",
           rot_deg=[snout_slope, 0.0, 0.0], piv=[0.0, jaw_mid_y, jaw_mid_z]),
    ]

    # --- Tusks Bone (dedicated child of head; empty on Piglets!) ---
    tusks_piv = [0.0, tusk_anchor_y, tusk_anchor_z]
    tusks_cubes = _build_tusks(tusk_anchor_x, tusk_anchor_y, tusk_anchor_z, tusk_s, head_s)

    # =========================================================================
    # 4. STURDY ATHLETIC 4-BONE UPRIGHT LEGS WITH FRONT CARPAL KNEELING PADS
    #    - Balanced Minecraft-strong ungulate legs (kneels cleanly on front pads!)
    #    - Strict minY = 0.000 px on ALL 4 hooves across Boar, Sow & Piglet!
    # =========================================================================
    fl_x = chest_hw * 0.62
    hl_x = hip_hw * 0.63
    leg_thick = (0.48 * bw_s + 0.52 * leg_s) * 1.18

    def _build_cloven_hoof(p_ft, hw_h, hd_h):
        """Build a sculpted even-toed ungulate cloven hoof with visible center cleft & paired dewclaws!
        Strictly grounded at minY = 0.000 px on both main toes; dewclaws sit clear of flat ground."""
        gap = max(0.06, hw_h * 0.10)
        return [
            # Coronary band / pastern collar seamlessly bridging cannon bone into split toes
            _c(p_ft[0] - hw_h * 0.90, p_ft[0] + hw_h * 0.90, hoof_h * 0.72, hoof_h + 0.14,
               p_ft[2] - hd_h * 0.88, p_ft[2] + hd_h * 0.86, "hoof_band"),
            # Left cloven main hoof toe (grounded strictly at Y = 0.000!)
            _c(p_ft[0] + gap, p_ft[0] + hw_h * 1.04, 0.0, hoof_h * 0.86,
               p_ft[2] - hd_h * 1.14, p_ft[2] + hd_h * 0.78, "hoof"),
            # Right cloven main hoof toe (grounded strictly at Y = 0.000!)
            _c(p_ft[0] - hw_h * 1.04, p_ft[0] - gap, 0.0, hoof_h * 0.86,
               p_ft[2] - hd_h * 1.14, p_ft[2] + hd_h * 0.78, "hoof"),
            # Paired rear dewclaws (left & right behind fetlock, perched cleanly above ground!)
            _c(p_ft[0] + hw_h * 0.16, p_ft[0] + hw_h * 0.74, hoof_h * 0.44, hoof_h + 0.34,
               p_ft[2] + hd_h * 0.54, p_ft[2] + hd_h * 1.16, "hoof"),
            _c(p_ft[0] - hw_h * 0.74, p_ft[0] - hw_h * 0.16, hoof_h * 0.44, hoof_h + 0.34,
               p_ft[2] + hd_h * 0.54, p_ft[2] + hd_h * 1.16, "hoof"),
        ]

    def _build_front_leg(s):
        x = s * fl_x
        p_sh = [x, torso_mid_y - 0.25 * bd_s, shoulder_z - 0.35 * tlen_s]
        p_el = [x * 0.96, belly_y + 0.30 * bd_s, shoulder_z + 0.42 * tlen_s]
        p_kn = [x * 0.94, knee_y, shoulder_z - 0.28 * tlen_s]
        p_ft = [x * 0.94, hoof_h, shoulder_z - 0.42 * tlen_s]

        u_cubes = _limb_segment(
            p_sh, p_el,
            1.30 * leg_thick, 1.56 * leg_thick,
            0.98 * leg_thick, 1.18 * leg_thick,
            "body_hide", slices=2, pad=0.14,
        )
        f_cubes = _limb_segment(
            p_el, p_kn,
            0.96 * leg_thick, 1.06 * leg_thick,
            0.78 * leg_thick, 0.86 * leg_thick,
            "leg_hide", slices=2, pad=0.12,
        )
        # Front Calloused Carpal Kneeling Pad (clearly readable on front of knee!)
        f_cubes.append(_c(
            p_kn[0] - 0.72 * leg_thick, p_kn[0] + 0.72 * leg_thick,
            p_kn[1] - 0.38 * leg_s, p_kn[1] + 0.76 * leg_s,
            p_kn[2] - 0.98 * leg_thick, p_kn[2] - 0.18 * leg_thick,
            "knee_pad",
        ))
        c_cubes = _limb_segment(
            p_kn, p_ft,
            0.72 * leg_thick, 0.76 * leg_thick,
            0.64 * leg_thick, 0.70 * leg_thick,
            "leg_lower", slices=2, pad=0.10,
        )
        hw_h = 0.78 * leg_thick
        hd_h = 0.88 * leg_thick
        h_cubes = _build_cloven_hoof(p_ft, hw_h, hd_h)
        return (p_sh, u_cubes), (p_el, f_cubes), (p_kn, c_cubes), (p_ft, h_cubes)

    def _build_hind_leg(s):
        x = s * hl_x
        p_hp = [x, torso_mid_y - 0.20 * bd_s, hip_z + 0.15 * tlen_s]
        p_st = [x * 0.96, belly_y + 0.85 * bd_s, hip_z - 0.60 * tlen_s]
        p_hk = [x * 0.94, hock_y, hip_z + 1.10 * tlen_s]
        p_ft = [x * 0.94, hoof_h, hip_z + 0.45 * tlen_s]

        t_cubes = _limb_segment(
            p_hp, p_st,
            1.32 * leg_thick, 1.72 * leg_thick,
            1.00 * leg_thick, 1.28 * leg_thick,
            "body_hide", slices=2, pad=0.14,
        )
        g_cubes = _limb_segment(
            p_st, p_hk,
            0.94 * leg_thick, 1.12 * leg_thick,
            0.72 * leg_thick, 0.84 * leg_thick,
            "leg_hide", slices=2, pad=0.12,
        )
        c_cubes = _limb_segment(
            p_hk, p_ft,
            0.68 * leg_thick, 0.76 * leg_thick,
            0.62 * leg_thick, 0.70 * leg_thick,
            "leg_lower", slices=2, pad=0.10,
        )
        hw_h = 0.76 * leg_thick
        hd_h = 0.86 * leg_thick
        h_cubes = _build_cloven_hoof(p_ft, hw_h, hd_h)
        return (p_hp, t_cubes), (p_st, g_cubes), (p_hk, c_cubes), (p_ft, h_cubes)

    fl_u, fl_f, fl_c, fl_h = _build_front_leg(1)
    fr_u, fr_f, fr_c, fr_h = _build_front_leg(-1)
    hl_t, hl_g, hl_c, hl_h = _build_hind_leg(1)
    hr_t, hr_g, hr_c, hr_h = _build_hind_leg(-1)

    # =========================================================================
    # 5. LIVELY ARCHED WHIP TAIL WITH FEATHERED SPLAYED TASSEL BROOM (Stage 2)
    #    - Spirited high arch matching hero render & AI tail-tuft closeup!
    #    - TAIL_FLAG=1.0 snaps straight 90-deg vertical UP like a running antenna!
    # =========================================================================
    tail_piv_1 = [0.0, rump_y - 0.60 * bd_s, rump_back_z - 0.45 * tlen_s]
    t_len1 = 2.00 * tail_s
    t_len2 = 2.05 * tail_s
    t_len3 = 2.35 * tail_s
    t_r    = max(0.28, 0.40 * tail_s)

    flag = max(0.0, min(1.0, TAIL_FLAG))
    ang1 = math.radians(46.0 * (1.0 - flag) + 84.0 * flag)
    ang2 = math.radians(16.0 * (1.0 - flag) + 88.0 * flag)
    ang3 = math.radians(-38.0 * (1.0 - flag) + 82.0 * flag)

    tail_piv_2 = [0.0, tail_piv_1[1] + math.sin(ang1) * t_len1, tail_piv_1[2] + math.cos(ang1) * t_len1]
    tail_piv_3 = [0.0, tail_piv_2[1] + math.sin(ang2) * t_len2, tail_piv_2[2] + math.cos(ang2) * t_len2]
    tail_tip   = [0.0, tail_piv_3[1] + math.sin(ang3) * t_len3, tail_piv_3[2] + math.cos(ang3) * t_len3]

    tail_1_cubes = [_seg_box(tail_piv_1, tail_piv_2, t_r, t_r, "tail_hide", up_hint=(1.0, 0.0, 0.0), pad_start=0.16, pad_end=0.10)]
    tail_2_cubes = [_seg_box(tail_piv_2, tail_piv_3, t_r * 0.84, t_r * 0.84, "tail_hide", up_hint=(1.0, 0.0, 0.0), pad_start=0.10, pad_end=0.10)]

    # Feathered Splayed Tail Tassel Plume (slender stem + curved staggered feather-bristles!)
    tuft_base = [tail_piv_3[k] + (tail_tip[k] - tail_piv_3[k]) * 0.28 for k in range(3)]
    t_dir = unit(vsub(tail_tip, tail_piv_3))
    t_side = (1.0, 0.0, 0.0)
    t_perp = unit(cross(t_side, t_dir))
    tail_3_cubes = [
        _seg_box(tail_piv_3, tuft_base, t_r * 0.72, t_r * 0.72, "mane_dark", up_hint=(1.0, 0.0, 0.0), pad_start=0.10, pad_end=0.12),
        _seg_box(tuft_base, tail_tip, t_r * 0.50, t_r * 0.50, "mane_dark", up_hint=(1.0, 0.0, 0.0), pad_start=0.06, pad_end=0.14),
    ]
    n_tstrands = 10 if vname == "boar" else (7 if vname == "sow" else 5)
    for k in range(n_tstrands):
        # Stagger roots along the tassel spine so the tuft fans like a real feathery horse/warthog plume!
        root_t = 0.08 + 0.44 * (k / max(1, n_tstrands - 1))
        phi = (2.0 * math.pi * k / n_tstrands) * 1.618 + 0.25
        j1, j2 = _jit(4100 + k * 13), _jit(4200 + k * 17)
        splay = (0.78 + 0.34 * j1) * tail_s
        reach = (1.45 + 0.65 * (1.0 - root_t * 0.4) + 0.30 * j2) * tail_s
        ox = math.cos(phi) * splay
        op = math.sin(phi) * splay
        r_pt = [tuft_base[m] + (tail_tip[m] - tuft_base[m]) * root_t for m in range(3)]
        p_start = [
            r_pt[0] + t_side[0] * ox * 0.14 + t_perp[0] * op * 0.14,
            r_pt[1] + t_side[1] * ox * 0.14 + t_perp[1] * op * 0.14,
            r_pt[2] + t_side[2] * ox * 0.14 + t_perp[2] * op * 0.14,
        ]
        p_end = [
            r_pt[0] + t_dir[0] * reach + t_side[0] * ox + t_perp[0] * op,
            r_pt[1] + t_dir[1] * reach + t_side[1] * ox + t_perp[1] * op - (0.36 + 0.18 * j2) * tail_s * (1.0 - flag),
            r_pt[2] + t_dir[2] * reach + t_side[2] * ox + t_perp[2] * op,
        ]
        sr = max(0.14, t_r * (0.38 + 0.08 * j1))
        part = ("mane_tip" if k % 3 == 0 else ("mane_warm" if k % 2 == 0 else "mane_mid"))
        tail_3_cubes.append(_seg_box(p_start, p_end, sr, sr * 1.06, part, up_hint=(1.0, 0.0, 0.0), pad_start=0.04, pad_end=0.06))

    # =========================================================================
    # Assemble 38-Bone Hierarchy (Strict Parent-Before-Child Order!)
    # =========================================================================
    bones = [
        {"name": "root",      "pivot": [0.0, 0.0, 0.0], "cubes": []},
        {"name": "waist",     "parent": "root",  "pivot": [0.0, torso_mid_y, waist_z], "cubes": waist_cubes},
        {"name": "chest",     "parent": "waist", "pivot": [0.0, torso_mid_y, -1.75 * tlen_s], "cubes": chest_cubes},
        {"name": "mane_back", "parent": "chest", "pivot": mane_back_piv, "cubes": mane_back_cubes},
        {"name": "neck",      "parent": "chest", "pivot": [0.0, neck_piv_y, neck_piv_z], "cubes": neck_cubes},
        {"name": "mane_neck", "parent": "neck",  "pivot": mane_neck_piv, "cubes": mane_neck_cubes},
        {"name": "head",      "parent": "neck",  "pivot": [0.0, head_piv_y, head_piv_z], "cubes": head_cubes},
        {"name": "tusks",     "parent": "head",  "pivot": tusks_piv, "cubes": tusks_cubes},
        {"name": "jaw",       "parent": "head",  "pivot": [0.0, jaw_piv_y, jaw_piv_z], "cubes": jaw_cubes},
        {"name": "tongue",    "parent": "jaw",   "pivot": tongue_piv, "cubes": tongue_cubes},
        {"name": "ear_l",     "parent": "head",  "pivot": [ ear_piv_x, ear_piv_y, ear_piv_z], "cubes": ear_l_c},
        {"name": "ear_r",     "parent": "head",  "pivot": [-ear_piv_x, ear_piv_y, ear_piv_z], "cubes": ear_r_c},
        {"name": "brow_l",    "parent": "head",  "pivot": [ eye_x, eye_y + 0.68 * head_s, eye_z], "cubes": brow_l_c},
        {"name": "brow_r",    "parent": "head",  "pivot": [-eye_x, eye_y + 0.68 * head_s, eye_z], "cubes": brow_r_c},
        {"name": "lid_l",     "parent": "head",  "pivot": [ eye_x, eye_y + 0.52 * head_s, eye_z], "cubes": lid_l_c},
        {"name": "lid_r",     "parent": "head",  "pivot": [-eye_x, eye_y + 0.52 * head_s, eye_z], "cubes": lid_r_c},
        {"name": "pupil_l",   "parent": "head",  "pivot": [ eye_x, eye_y, eye_z], "cubes": pupil_l_c},
        {"name": "pupil_r",   "parent": "head",  "pivot": [-eye_x, eye_y, eye_z], "cubes": pupil_r_c},

        {"name": "leg_fl_upper",  "parent": "chest",        "pivot": fl_u[0], "cubes": fl_u[1]},
        {"name": "leg_fl_fore",   "parent": "leg_fl_upper", "pivot": fl_f[0], "cubes": fl_f[1]},
        {"name": "leg_fl_cannon", "parent": "leg_fl_fore",  "pivot": fl_c[0], "cubes": fl_c[1]},
        {"name": "leg_fl_hoof",   "parent": "leg_fl_cannon","pivot": fl_h[0], "cubes": fl_h[1]},

        {"name": "leg_fr_upper",  "parent": "chest",        "pivot": fr_u[0], "cubes": fr_u[1]},
        {"name": "leg_fr_fore",   "parent": "leg_fr_upper", "pivot": fr_f[0], "cubes": fr_f[1]},
        {"name": "leg_fr_cannon", "parent": "leg_fr_fore",  "pivot": fr_c[0], "cubes": fr_c[1]},
        {"name": "leg_fr_hoof",   "parent": "leg_fr_cannon","pivot": fr_h[0], "cubes": fr_h[1]},

        {"name": "hips",   "parent": "waist", "pivot": [0.0, torso_mid_y, 2.70 * tlen_s], "cubes": hips_cubes},
        {"name": "tail_1", "parent": "hips",  "pivot": tail_piv_1, "cubes": tail_1_cubes},
        {"name": "tail_2", "parent": "tail_1","pivot": tail_piv_2, "cubes": tail_2_cubes},
        {"name": "tail_3", "parent": "tail_2","pivot": tail_piv_3, "cubes": tail_3_cubes},

        {"name": "leg_hl_thigh",  "parent": "hips",          "pivot": hl_t[0], "cubes": hl_t[1]},
        {"name": "leg_hl_gaskin", "parent": "leg_hl_thigh",  "pivot": hl_g[0], "cubes": hl_g[1]},
        {"name": "leg_hl_cannon", "parent": "leg_hl_gaskin", "pivot": hl_c[0], "cubes": hl_c[1]},
        {"name": "leg_hl_hoof",   "parent": "leg_hl_cannon", "pivot": hl_h[0], "cubes": hl_h[1]},

        {"name": "leg_hr_thigh",  "parent": "hips",          "pivot": hr_t[0], "cubes": hr_t[1]},
        {"name": "leg_hr_gaskin", "parent": "leg_hr_thigh",  "pivot": hr_g[0], "cubes": hr_g[1]},
        {"name": "leg_hr_cannon", "parent": "leg_hr_gaskin", "pivot": hr_c[0], "cubes": hr_c[1]},
        {"name": "leg_hr_hoof",   "parent": "leg_hr_cannon", "pivot": hr_h[0], "cubes": hr_h[1]},
    ]
    return bones


# ---------------------------------------------------------------------------
# Stage 1 Clean Plain-Color Blocking Painter (Silhouette-First Readability!)
# ---------------------------------------------------------------------------
PLAIN_PALETTES = {
    "boar": {
        "body_hide":         (118,  88,  70),   # warm weathered dusty savanna slate-brown hide
        "back_hide":         ( 98,  72,  58),   # deeper dorsal back tone
        "belly_hide":        (136, 106,  86),   # lighter warm dusty underbelly
        "head_hide":         (114,  84,  68),   # cohesive head tone
        "jaw_hide":          ( 98,  74,  60),   # subtle shadow under snout
        "wart_hide":         (132, 100,  80),   # readable sculpted cheek pads
        "wart_tip":          (148, 116,  94),   # crisp outer wart bevel highlight
        "cheek_whisker":     (210, 194, 168),   # charming pale cream sideburns!
        "cheek_whisker_tip": (232, 220, 196),   # sunlit outer whisker tips
        "snout_disc":        ( 64,  52,  48),   # dark charcoal-slate snout disc
        "snout_rim":         ( 76,  62,  56),   # sculpted rooting-disc & nostril alae rim
        "snout_dark":        ( 42,  34,  32),   # recessed snout front face
        "nostril_pit":       ( 16,  12,  12),   # deep dark sculpted nostrils!
        "mane_dark":         ( 48,  30,  20),   # deep espresso-umber mane base strands
        "mane_mid":          ( 94,  56,  34),   # warm roasted chestnut mid bristles
        "mane_warm":         (132,  80,  44),   # sunlit sienna-ochre upper bristles
        "mane_tip":          (166, 110,  58),   # sun-bleached savanna straw flyaway tips!
        "tusk_root":         (142, 114,  84),   # amber-brown stained basal tusk collar
        "tusk_base":         (196, 170, 132),   # amber-stained lower shaft
        "tusk_ivory":        (240, 230, 204),   # bright bone-ivory tusk sweep
        "tusk_tip":          (250, 244, 228),   # crisp honed ivory tusk tips
        "ear_outer":         (102,  76,  60),
        "ear_tip":           ( 58,  42,  34),
        "ear_inner":         (162, 126, 110),
        "ear_fur":           (204, 184, 158),   # soft pale inner ear fur tuft
        "eye_white":         (238, 230, 218),
        "eye_pupil":         ( 18,  14,  12),
        "mouth_roof":        (124,  62,  66),   # sealed vaulted palate roof
        "mouth_gum":         (144,  76,  80),   # sealed lower gum floor
        "tooth_molar":       (236, 228, 208),   # sealed cheek molars & lower incisors
        "tongue":            (182,  98, 102),
        "leg_hide":          ( 98,  74,  60),
        "leg_lower":         ( 74,  56,  46),
        "knee_pad":          ( 44,  36,  34),   # dark calloused kneeling pads
        "hoof_band":         ( 56,  44,  38),   # coronary band / pastern collar
        "hoof":              ( 30,  24,  22),   # dark cloven hooves & paired dewclaws
        "tail_hide":         ( 98,  74,  60),
    },
    "sow": {
        "body_hide":         (124,  94,  76),
        "back_hide":         (104,  78,  64),
        "belly_hide":        (142, 112,  92),
        "head_hide":         (120,  90,  74),
        "jaw_hide":          (104,  80,  66),
        "wart_hide":         (134, 104,  86),
        "wart_tip":          (148, 118,  98),
        "cheek_whisker":     (216, 200, 174),
        "cheek_whisker_tip": (236, 224, 200),
        "snout_disc":        ( 66,  54,  50),
        "snout_rim":         ( 78,  64,  58),
        "snout_dark":        ( 44,  36,  34),
        "nostril_pit":       ( 18,  14,  14),
        "mane_dark":         ( 54,  34,  24),
        "mane_mid":          ( 98,  60,  38),
        "mane_warm":         (136,  86,  48),
        "mane_tip":          (168, 114,  64),
        "tusk_root":         (148, 120,  90),
        "tusk_base":         (198, 174, 138),
        "tusk_ivory":        (242, 232, 206),
        "tusk_tip":          (250, 244, 228),
        "ear_outer":         (108,  82,  66),
        "ear_tip":           ( 60,  46,  38),
        "ear_inner":         (166, 130, 114),
        "ear_fur":           (210, 190, 164),
        "eye_white":         (238, 230, 218),
        "eye_pupil":         ( 18,  14,  12),
        "mouth_roof":        (128,  66,  70),
        "mouth_gum":         (148,  80,  84),
        "tooth_molar":       (238, 230, 212),
        "tongue":            (184, 100, 104),
        "leg_hide":          (104,  80,  66),
        "leg_lower":         ( 80,  62,  52),
        "knee_pad":          ( 48,  40,  38),
        "hoof_band":         ( 62,  50,  44),
        "hoof":              ( 32,  26,  24),
        "tail_hide":         (104,  80,  66),
    },
    "piglet": {
        "body_hide":         (160, 116,  92),   # warm dusty russet-tan baby skin!
        "back_hide":         (140,  98,  76),
        "belly_hide":        (180, 140, 118),   # soft warm pinkish-tan belly
        "head_hide":         (156, 112,  88),
        "jaw_hide":          (144, 104,  84),
        "wart_hide":         (160, 116,  92),
        "wart_tip":          (160, 116,  92),
        "cheek_whisker":     (210, 192, 170),
        "cheek_whisker_tip": (226, 210, 188),
        "snout_disc":        (114,  82,  76),   # softer dusty-rose/slate baby snout!
        "snout_rim":         (128,  94,  86),
        "snout_dark":        ( 74,  52,  50),
        "nostril_pit":       ( 30,  20,  20),
        "mane_dark":         ( 92,  58,  38),   # soft warm baby fuzz crest
        "mane_mid":          (124,  80,  52),
        "mane_warm":         (152, 104,  66),
        "mane_tip":          (176, 128,  84),
        "tusk_root":         (234, 224, 200),
        "tusk_base":         (234, 224, 200),
        "tusk_ivory":        (234, 224, 200),
        "tusk_tip":          (234, 224, 200),
        "ear_outer":         (148, 106,  84),
        "ear_tip":           (104,  70,  54),
        "ear_inner":         (200, 150, 134),   # cute warm rosy baby inner ears!
        "ear_fur":           (224, 198, 178),
        "eye_white":         (240, 234, 224),
        "eye_pupil":         ( 16,  12,  12),
        "mouth_roof":        (150,  82,  86),
        "mouth_gum":         (170,  96, 100),
        "tooth_molar":       (242, 236, 224),
        "tongue":            (196, 112, 116),
        "leg_hide":          (142, 102,  82),
        "leg_lower":         (120,  84,  68),
        "knee_pad":          ( 92,  66,  58),
        "hoof_band":         ( 86,  66,  58),
        "hoof":              ( 46,  38,  36),
        "tail_hide":         (140,  98,  76),
    },
}


def make_plain_painter(vname="boar"):
    pal = PLAIN_PALETTES.get(vname, PLAIN_PALETTES["boar"])
    face_shade = {"up": 1.07, "down": 0.78, "north": 0.96, "south": 0.92, "east": 0.98, "west": 0.94}

    def paint(c, face, wx, wy, wz):
        base = pal.get(c.get("_part", "body_hide"), pal["body_hide"])
        k = face_shade.get(face, 1.0)
        return tuple(max(0, min(255, int(round(ch * k)))) for ch in base)

    return paint


# ---------------------------------------------------------------------------
# Stage 3/4: Minecraft-First Procedural Pixel-Art Painter (TEXELS = 4.0)
#   - 100% solid opaque RGB (BoneMeshTexturesTest-safe!)
#   - Crisp chunky Minecraft voxel-pixel hide mottling + anatomical skin folds
#   - Root-to-tip dark-espresso -> chestnut -> sunlit-straw bristle mane shading
#   - Soulful amber-rimmed eyes with crisp sky specular catchlight
#   - Two UV-identical variants per form: "dry" (natural savanna) & "mud" (wallow coat!)
# ---------------------------------------------------------------------------
def _clamp_rgb(col):
    return (
        max(0, min(255, int(round(col[0])))),
        max(0, min(255, int(round(col[1])))),
        max(0, min(255, int(round(col[2])))),
    )


def _h3(ix, iy, iz, seed=0):
    """Deterministic integer voxel hash in [0.0 .. 1.0] for crisp Minecraft pixel tiles."""
    n = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 1597334677) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n & 0xFFFFFF) / 16777215.0


def _voxel_noise(wx, wy, wz, cell=0.75, seed=0):
    """Quantized crisp Minecraft voxel-pixel noise in [-1.0 .. +1.0] (never muddy/blurry!)."""
    ix = int(math.floor(wx / cell))
    iy = int(math.floor(wy / cell))
    iz = int(math.floor(wz / cell))
    return _h3(ix, iy, iz, seed) * 2.0 - 1.0


def make_stage3_painter(vname="boar", variant="dry"):
    """Rich Minecraft-first Stage 3/4 procedural pixel-art painter for Boar, Sow & Piglet.

    variant:
      - "dry": Natural weathered dusty savanna hide, warm terracotta-ochre dust accents,
               root-to-tip sunlit straw bristle mane, stained ivory tusks, lively eyes.
      - "mud": Fresh savanna mud-wallow coat (thick wet dark-brown & sun-crusted red-clay
               mud splashed across belly, legs, lower snout, cheeks & flanks!).
    """
    v = VARIANTS.get(vname, VARIANTS["boar"])
    is_piglet = (vname == "piglet")
    is_sow    = (vname == "sow")
    is_mud    = (variant == "mud")

    leg_s   = LEG_SHARE * v["leg_h"]
    tlen_s  = TORSO_LEN * v["torso_l"]
    bd_s    = v["body_d"]
    head_s  = HEAD_SCALE * v["head_s"]

    belly_y    = 6.20 * leg_s
    shoulder_y = belly_y + 7.10 * bd_s
    back_y     = belly_y + 6.72 * bd_s

    # Base hide & material palettes tailored per variant (sunlit warm savanna showcase tones!)
    if is_piglet:
        hide_mid   = (176, 128, 100)   # warm rosy-russet fuzzy baby hide!
        hide_dark  = (142,  98,  74)   # warm cinnamon dorsal ridge
        hide_light = (204, 158, 132)   # soft rosy-tan baby belly
        dust_warm  = (196, 142, 102)   # sunny savanna warmth
        slate_cool = (146, 110,  92)
        snout_base = (132,  94,  86)   # soft rosy-slate baby rooting disc (nostrils pop!)
        snout_edge = (150, 108,  98)
        snout_in   = ( 86,  60,  56)
        mane_root  = ( 74,  44,  28)
        mane_chest = (134,  82,  48)
        mane_straw = (192, 136,  80)
        ear_in_c   = (216, 160, 142)
        iris_col   = (104,  62,  32)
    elif is_sow:
        hide_mid   = (138, 104,  82)   # warm weathered dusty savanna cinnamon-brown
        hide_dark  = (104,  76,  60)
        hide_light = (164, 132, 106)
        dust_warm  = (172, 122,  84)   # golden-terracotta savanna dust
        slate_cool = (106,  88,  78)
        snout_base = ( 86,  70,  64)   # lifted slate snout so dark nostrils read crisply!
        snout_edge = (102,  84,  76)
        snout_in   = ( 56,  46,  42)
        mane_root  = ( 48,  28,  18)
        mane_chest = (116,  68,  38)
        mane_straw = (186, 122,  66)
        ear_in_c   = (182, 140, 122)
        iris_col   = ( 98,  58,  28)
    else:  # boar
        hide_mid   = (132,  98,  76)   # rich warm weathered savanna umber-chestnut hide!
        hide_dark  = ( 96,  70,  54)   # sun-baked dorsal ridge
        hide_light = (160, 126, 100)   # warm dusty savanna underbelly
        dust_warm  = (168, 116,  78)   # sun-warmed ochre-terracotta savanna dust!
        slate_cool = ( 98,  82,  74)   # authentic P. africanus weathered grey-slate
        snout_base = ( 82,  66,  60)   # lifted leathery charcoal-slate so pitch-dark nostrils POP!
        snout_edge = ( 98,  80,  72)
        snout_in   = ( 52,  42,  38)
        mane_root  = ( 42,  24,  15)   # deep espresso roots
        mane_chest = (114,  66,  36)   # rich mahogany-chestnut mid shaft
        mane_straw = (186, 118,  60)   # warm sunlit burnt-amber/sienna bristle tips!
        ear_in_c   = (176, 134, 116)
        iris_col   = ( 94,  54,  24)

    mud_wet   = ( 72,  46,  32)   # dark glistening wallow mud
    mud_clay  = (132,  76,  46)   # warm red-earth dried savanna clay crust
    mud_crust = (152,  96,  62)   # sun-baked ochre mud edge

    face_k = {"up": 1.08, "down": 0.78, "north": 0.97, "south": 0.93, "east": 0.99, "west": 0.94}

    def _apply_mud(col, wx, wy, wz, part):
        if not is_mud:
            return col
        # Keep eyes, inner mouth, nostril pits & upper tusks crisp & readable even when muddy!
        if part in ("eye_pupil", "eye_white", "nostril_pit", "mouth_roof", "mouth_gum", "tooth_molar", "tongue", "tusk_tip"):
            return col
        # Irregular blocky savanna wallow waterline (highest on belly, legs, lower flanks & snout!)
        n_big  = _voxel_noise(wx, wy, wz, cell=1.15, seed=77)
        n_med  = _voxel_noise(wx, wy, wz, cell=0.55, seed=89)
        n_fine = _voxel_noise(wx, wy, wz, cell=0.32, seed=97)
        # Mud rides high up legs, belly, flanks & snout; sparse dried splatters higher up
        mud_top = (belly_y + 3.4 * bd_s) + 1.9 * bd_s * n_big + 0.8 * bd_s * n_med
        # Extra mud caked on rooting snout & cheek warts!
        if wz < -8.0 * tlen_s and wy < (belly_y + 5.2 * bd_s):
            mud_top += 2.2 * head_s
        if part.startswith("mane"):
            # Only sparse low root splatters on the mane — keeps straw tips readable!
            if wy > shoulder_y + 1.0 * bd_s or n_big < 0.32:
                return col
        if wy < mud_top:
            depth = min(1.0, max(0.0, (mud_top - wy) / (2.4 * bd_s)))
            # Wet darker mud near hooves/belly, dried reddish savanna clay crust near upper edge!
            clay_mix = max(0.0, min(1.0, 0.55 - 0.35 * depth + 0.35 * n_med))
            mc = mix(mud_wet, mud_clay, clay_mix)
            if depth < 0.25 and n_fine > 0.15:
                mc = mix(mc, mud_crust, 0.55)
            # Chunky voxel grain on mud crust
            mc = shade(mc, 0.92 + 0.14 * n_fine)
            return mix(col, mc, 0.88 if depth > 0.2 else 0.72)
        elif wy < mud_top + 2.2 * bd_s and n_big > 0.35 and n_med > 0.18:
            # Isolated dried red-clay mud flecks splashed onto upper flanks!
            return mix(col, mud_clay, 0.70)
        return col

    def paint(c, face, wx, wy, wz):
        part = c.get("_part", "body_hide")
        # Crisp multi-scale voxel pixel-art grain (chunky 0.85px Minecraft tiles + 0.40px fine pores)
        n1 = _voxel_noise(wx, wy, wz, cell=0.88, seed=11)
        n2 = _voxel_noise(wx, wy, wz, cell=0.44, seed=29)
        n3 = _voxel_noise(wx, wy, wz, cell=1.75, seed=53)
        fk = face_k.get(face, 1.0)

        # -----------------------------------------------------------------
        # 1. CARVED 3D ORBITAL EYES (Amber Iris Rim + Bright Sky Catchlight!)
        # -----------------------------------------------------------------
        if part == "eye_pupil":
            # Compute normalized local height & horizontal position within this pupil cube
            o, s = c["origin"], c["size"]
            cy_loc = (wy - o[1]) / max(1e-4, s[1])
            # Approximate horizontal u across pupil (inner -> outer)
            cx_mid = o[0] + s[0] * 0.5
            side = 1.0 if cx_mid >= 0 else -1.0
            u_out = ((wx - o[0]) / max(1e-4, s[0])) if side > 0 else (1.0 - (wx - o[0]) / max(1e-4, s[0]))
            # Crisp single bright sky specular catchlight in upper-front inner corner!
            catch_hi = (0.64 <= cy_loc <= 0.90) and (0.14 <= u_out <= (0.44 if is_piglet else 0.38))
            if catch_hi and face in ("north", "east", "west"):
                return (246, 248, 252)
            # Subtle warm chestnut-amber iris ring around outer/lower edge of deep obsidian pupil
            if cy_loc < 0.24 or u_out > 0.76 or u_out < 0.12:
                return _clamp_rgb(shade(iris_col, 0.90 + 0.14 * n2))
            # Deep glossy obsidian pupil
            return (16, 12, 11)

        if part == "eye_white":
            o, s = c["origin"], c["size"]
            cy_loc = (wy - o[1]) / max(1e-4, s[1])
            # Subtle warm upper-eyelid shadow under brow canopy
            scl = (242, 236, 224) if cy_loc < 0.74 else (206, 196, 182)
            return _clamp_rgb(shade(scl, 0.96 + 0.05 * n2))

        # -----------------------------------------------------------------
        # 2. 4-TIER AI BRISTLE MANE & SPLAYED TAIL PLUME (Root -> Tip Gradient!)
        # -----------------------------------------------------------------
        if part in ("mane_dark", "mane_mid", "mane_warm", "mane_tip"):
            is_tail_tuft = (wz > 6.5 * tlen_s)
            if is_tail_tuft:
                # Tail plume: dark espresso stem -> warm chestnut -> glowing golden-straw outer wisps!
                base_bias = {"mane_dark": 0.10, "mane_mid": 0.42, "mane_warm": 0.68, "mane_tip": 0.92}[part]
                streak = _voxel_noise(wx * 2.2, wy * 0.6, wz * 0.6, cell=0.38, seed=141)
                t_tip = max(0.0, min(1.0, base_bias + 0.20 * streak + 0.10 * n2))
            else:
                # Dorsal mane: compute exact vertical rise above the sloping neck/back spine!
                z_norm = max(0.0, min(1.0, (wz + 8.5 * tlen_s) / max(1.0, 11.5 * tlen_s)))
                spine_y = (shoulder_y - 0.10 * bd_s) - 0.85 * bd_s * z_norm
                h_above = max(0.0, wy - spine_y)
                h_norm  = max(0.0, min(1.0, h_above / max(0.8, 3.6 * bd_s * max(0.35, v["mane_s"]))))
                tier_bias = {"mane_dark": -0.22, "mane_mid": 0.02, "mane_warm": 0.22, "mane_tip": 0.42}[part]
                # Longitudinal bristle-hair streak along strand length
                streak = _voxel_noise(wx * 2.4, wy * 0.5, wz * 1.4, cell=0.40, seed=131)
                t_tip = max(0.0, min(1.0, h_norm * 0.95 + tier_bias + 0.16 * streak))

            if t_tip < 0.48:
                col = mix(mane_root, mane_chest, t_tip / 0.48)
            else:
                col = mix(mane_chest, mane_straw, (t_tip - 0.48) / 0.52)
            # Crisp sunlit highlight on top/outer bristle faces
            col = shade(col, (0.94 + 0.12 * n2) * (1.06 if face == "up" else fk))
            return _clamp_rgb(_apply_mud(col, wx, wy, wz, part))

        # -----------------------------------------------------------------
        # 3. SWEEPING CURVED IVORY TUSKS (Stained Root -> Fluted Ivory -> Tip)
        # -----------------------------------------------------------------
        if part in ("tusk_root", "tusk_base", "tusk_ivory", "tusk_tip"):
            flute = _voxel_noise(wx * 0.9, wy * 0.4, wz * 1.8, cell=0.35, seed=211)
            ring  = math.sin(wy * 4.5 + abs(wx) * 3.0) * 0.5 + 0.5
            if part == "tusk_root":
                col = mix((126, 98, 68), (168, 138, 102), 0.45 + 0.35 * ring + 0.20 * flute)
            elif part == "tusk_base":
                col = mix((186, 158, 118), (222, 204, 168), 0.50 + 0.30 * ring + 0.20 * flute)
            elif part == "tusk_ivory":
                col = mix((226, 214, 184), (246, 238, 214), 0.55 + 0.25 * flute + 0.15 * ring)
            else:
                col = mix((242, 236, 218), (254, 250, 238), 0.60 + 0.30 * flute)
            col = shade(col, fk)
            return _clamp_rgb(_apply_mud(col, wx, wy, wz, part))

        # -----------------------------------------------------------------
        # 4. BROAD FLAT SNOUT DISC & SCULPTED 3D NOSTRILS
        # -----------------------------------------------------------------
        if part == "nostril_pit":
            return _clamp_rgb(shade((16, 12, 12), 0.85 + 0.15 * n2))
        if part in ("snout_disc", "snout_rim", "snout_dark"):
            base = snout_edge if part == "snout_rim" else (snout_in if part == "snout_dark" else snout_base)
            # Subtle damp pebble texture + dusty savanna earth flecks along lower rooting edge!
            col = shade(base, 0.92 + 0.14 * n2 + 0.06 * n1)
            if wy < (belly_y + 2.4 * bd_s) and n1 > 0.10:
                col = mix(col, dust_warm, 0.28)
            if face == "up" and part == "snout_rim":
                col = shade(col, 1.12)
            col = shade(col, fk)
            return _clamp_rgb(_apply_mud(col, wx, wy, wz, part))

        # -----------------------------------------------------------------
        # 5. SCULPTED FACETED WARTS & PALE CHEEK SIDEBURNS
        # -----------------------------------------------------------------
        if part in ("wart_hide", "wart_tip"):
            # Tough weathered leathery pad with lighter sun-calloused outer ridges!
            w_base = mix(hide_mid, dust_warm, 0.32) if part == "wart_hide" else mix(hide_light, dust_warm, 0.36)
            crack = 0.88 if n2 < -0.58 else (1.08 if n1 > 0.35 else 1.0)
            col = shade(w_base, crack * (0.94 + 0.10 * n1) * fk)
            return _clamp_rgb(_apply_mud(col, wx, wy, wz, part))

        if part in ("cheek_whisker", "cheek_whisker_tip"):
            streak = _voxel_noise(wx * 0.7, wy * 2.2, wz * 1.8, cell=0.34, seed=241)
            base = (212, 196, 170) if part == "cheek_whisker" else (234, 222, 198)
            col = shade(base, (0.92 + 0.14 * streak) * fk)
            return _clamp_rgb(_apply_mud(col, wx, wy, wz, part))

        # -----------------------------------------------------------------
        # 6. EARS, INNER EAR FUR & SEALED 3D MOUTH INTERIOR
        # -----------------------------------------------------------------
        if part == "ear_outer":
            col = mix(hide_dark, hide_mid, 0.45 + 0.25 * n1)
            return _clamp_rgb(_apply_mud(shade(col, (0.94 + 0.10 * n2) * fk), wx, wy, wz, part))
        if part == "ear_tip":
            col = shade(mix(mane_root, hide_dark, 0.35), (0.92 + 0.12 * n2) * fk)
            return _clamp_rgb(col)
        if part == "ear_inner":
            col = mix(ear_in_c, hide_light, 0.18 + 0.16 * n1)
            return _clamp_rgb(shade(col, (0.95 + 0.08 * n2) * fk))
        if part == "ear_fur":
            col = (216, 198, 174) if not is_piglet else (230, 206, 186)
            return _clamp_rgb(shade(col, (0.94 + 0.10 * n2) * fk))

        if part == "mouth_roof":
            ridge = 0.90 + 0.16 * (math.sin(wz * 5.2) * 0.5 + 0.5)
            return _clamp_rgb(shade((132, 64, 68), ridge * fk))
        if part == "mouth_gum":
            return _clamp_rgb(shade((154, 80, 84), (0.94 + 0.10 * n2) * fk))
        if part == "tooth_molar":
            return _clamp_rgb(shade((238, 230, 210), (0.95 + 0.08 * n2) * fk))
        if part == "tongue":
            furrow = 0.88 if abs(wx) < 0.18 * head_s else 1.04
            return _clamp_rgb(shade((192, 102, 108), furrow * (0.94 + 0.08 * n2) * fk))

        # -----------------------------------------------------------------
        # 7. CARPAL KNEELING PADS & CLOVEN TWO-TOED HOOVES + DEWCLAWS
        # -----------------------------------------------------------------
        if part == "knee_pad":
            # Thick rough calloused dark slate-charcoal kneeling pad with dusty ochre scrapes!
            kp = (44, 36, 34) if not is_piglet else (94, 68, 60)
            col = shade(kp, 0.88 + 0.20 * n2)
            if n1 > 0.38:
                col = mix(col, dust_warm, 0.30)
            return _clamp_rgb(_apply_mud(shade(col, fk), wx, wy, wz, part))

        if part == "hoof_band":
            hb = (62, 48, 42) if not is_piglet else (92, 70, 62)
            col = shade(hb, (0.92 + 0.12 * n2) * fk)
            return _clamp_rgb(_apply_mud(col, wx, wy, wz, part))

        if part == "hoof":
            hb = (28, 23, 22) if not is_piglet else (46, 38, 36)
            # Subtle vertical keratin highlight + dusty savanna earth rim near sole (wy < 0.38)
            keratin = _voxel_noise(wx * 2.5, wy * 0.4, wz * 2.5, cell=0.35, seed=307)
            col = shade(hb, 0.90 + 0.22 * (keratin * 0.5 + 0.5))
            if wy < 0.38 and n2 > 0.0:
                col = mix(col, dust_warm, 0.32)
            return _clamp_rgb(_apply_mud(shade(col, fk), wx, wy, wz, part))

        # -----------------------------------------------------------------
        # 8. WEATHERED SAVANNA HIDE (Body, Back, Belly, Head, Jaw, Legs, Tail)
        #    - Chunky Minecraft voxel-pixel mottling (inspired by showcase art!)
        #    - Natural biological countershading + dusty ochre savanna warmth
        #    - Subtle anatomical skin-fold creases on neck, shoulder & haunch!
        # -----------------------------------------------------------------
        if part == "back_hide":
            base = mix(hide_dark, hide_mid, 0.35)
        elif part == "belly_hide":
            base = mix(hide_mid, hide_light, 0.65)
        elif part == "head_hide":
            base = mix(hide_mid, hide_dark, 0.14)
        elif part == "jaw_hide":
            base = mix(hide_dark, hide_mid, 0.45)
        elif part == "leg_hide":
            base = mix(hide_dark, hide_mid, 0.55)
        elif part == "leg_lower":
            # Dust-warmed lower cannons darkening subtly toward fetlocks!
            leg_t = max(0.0, min(1.0, (wy - 1.4) / max(1.0, 3.6 * leg_s)))
            base = mix(shade(hide_dark, 0.80), hide_mid, leg_t * 0.65)
            base = mix(base, dust_warm, 0.18 * (1.0 - leg_t))
        elif part == "tail_hide":
            base = mix(hide_dark, hide_mid, 0.42)
        else:
            base = hide_mid

        # Natural vertical dorsal-to-ventral biological gradient
        y_frac = max(0.0, min(1.0, (wy - belly_y) / max(1.0, back_y - belly_y)))
        if part in ("body_hide", "back_hide", "belly_hide"):
            if y_frac > 0.65:
                base = mix(base, hide_dark, (y_frac - 0.65) * 0.72)
            elif y_frac < 0.28:
                base = mix(base, hide_light, (0.28 - y_frac) * 0.85)

        # Warm dusty savanna earth mottling + cool slate undertones (authentic African warthog!)
        if n3 > 0.18:
            base = mix(base, dust_warm, (n3 - 0.18) * 0.38)
        elif n3 < -0.22:
            base = mix(base, slate_cool, (-0.22 - n3) * 0.32)

        # Subtle anatomical skin-fold creases behind neck, shoulder & haunch (authentic tough hide!)
        fold_k = 1.0
        if part in ("body_hide", "back_hide", "head_hide"):
            # Neck/shoulder collar crease & haunch crease
            if abs(wz - (-5.1 * tlen_s)) < 0.35 or abs(wz - (-2.3 * tlen_s)) < 0.32 or abs(wz - (3.6 * tlen_s)) < 0.34:
                if abs(wx) > 1.8 * v["body_w"] and (belly_y + 1.4 * bd_s) < wy < (back_y - 0.8 * bd_s):
                    fold_k = 0.88
            # Subtle snout bridge highlight & transverse snout wrinkles!
            if part == "head_hide" and wz < -9.5 * tlen_s:
                if abs(wx) < 0.85 * head_s and face == "up":
                    base = mix(base, hide_light, 0.22)
                if math.sin(wz * 4.2) > 0.78 and abs(wx) < 1.5 * head_s:
                    fold_k = 0.90

        # Signature crisp Minecraft voxel pixel-block variation (distinct 1-px tiles + fine grain!)
        voxel_k = 1.0 + 0.11 * n1 + 0.045 * n2
        col = shade(base, voxel_k * fold_k * fk)
        return _clamp_rgb(_apply_mud(col, wx, wy, wz, part))

    return paint


def world_bounds(bones):
    mn = [1e9, 1e9, 1e9]
    mx = [-1e9, -1e9, -1e9]
    bmin = {}
    for b in bones:
        lo_y = 1e9
        for c in b.get("cubes", []):
            o = c["origin"]
            s = c["size"]
            r = c.get("rotation")
            p = c.get("pivot", [o[0] + s[0] * 0.5, o[1] + s[1] * 0.5, o[2] + s[2] * 0.5])
            m = euler(r) if r else None
            for dx in (0.0, s[0]):
                for dy in (0.0, s[1]):
                    for dz in (0.0, s[2]):
                        pt = [o[0] + dx, o[1] + dy, o[2] + dz]
                        if m is not None:
                            rel = [pt[i] - p[i] for i in range(3)]
                            rotp = mat_vec(m, rel)
                            pt = [p[i] + rotp[i] for i in range(3)]
                        for i in range(3):
                            if pt[i] < mn[i]:
                                mn[i] = pt[i]
                            if pt[i] > mx[i]:
                                mx[i] = pt[i]
                        if pt[1] < lo_y:
                            lo_y = pt[1]
        if lo_y < 1e8:
            bmin[b["name"]] = round(lo_y, 3)
    return mn, mx, bmin


def workshop_look():
    bones = build_bones(WORKSHOP_LOOK)
    bones, rows, tw, th = paint_faces(
        bones, TEXELS, make_stage3_painter(WORKSHOP_LOOK, PAINT_VARIANT), world_coords=True
    )
    return bones, png(rows), tw, th


def export_geo_and_textures():
    """Export game-ready .geo.json (Boar, Sow, Piglet with game_faces=True) and UV-identical
    Dry Savanna + Savanna Mud Coat .png textures (6 PNGs total, 100% solid opaque RGB!)."""
    files = {}
    summary = []
    for vname, stem, bounds in (
        ("boar",   "warthog",        (2.4, 1.6, [0.0, 0.7, 0.0])),
        ("sow",    "warthog_sow",    (2.2, 1.5, [0.0, 0.65, 0.0])),
        ("piglet", "warthog_piglet", (1.4, 1.0, [0.0, 0.4, 0.0])),
    ):
        raw = build_bones(vname)
        clashes = face_clashes(raw)
        assert len(clashes) == 0, f"Face clashes on {vname}: {clashes[:5]}"
        # Look A: Natural Dry Savanna Hide (default)
        painted_dry, rows_dry, tw, th = paint_faces(
            raw, TEXELS, make_stage3_painter(vname, "dry"), world_coords=True
        )
        # Look B: Fresh Savanna Mud-Wallow Coat (identical UV atlas!)
        _, rows_mud, tw_m, th_m = paint_faces(
            raw, TEXELS, make_stage3_painter(vname, "mud"), world_coords=True
        )
        assert (tw, th) == (tw_m, th_m), f"UV atlas mismatch between dry & mud on {vname}"
        files[f"geo/entity/{stem}.geo.json"] = geo(f"geometry.{stem}", painted_dry, tw, th, bounds)
        files[f"textures/entity/{stem}.png"] = png(rows_dry)
        files[f"textures/entity/{stem}_mud.png"] = png(rows_mud)
        summary.append(f"{stem}: {sum(len(b['cubes']) for b in raw)} boxes ({tw}x{th})")
    write_assets(files, mod="savanna", faces=True)
    print("Exported Warthog geo & Dry/Mud textures:", " | ".join(summary))


def build_body_plan(raw_bones, meta):
    """Build the Animal Maker Engine body plan (assets/antcolonies/body_plans/warthog.json)."""
    bone_map = {b["name"]: b["name"] for b in raw_bones}
    switches = [
        ["idle", "walk"], ["walk", "idle"],
        ["walk", "trot"], ["trot", "walk"],
        ["trot", "run_flee"], ["run_flee", "trot"],
        ["idle", "run_flee"], ["run_flee", "idle"],
        ["idle", "mood_alert"], ["mood_alert", "idle"],
        ["mood_alert", "trot"], ["mood_alert", "run_flee"],
        ["idle", "sniff_grunt"], ["sniff_grunt", "idle"],
        ["idle", "ear_flick"], ["ear_flick", "idle"],
        ["idle", "graze_stand"], ["graze_stand", "idle"],
        ["idle", "kneel_down"], ["kneel_down", "kneel_graze"],
        ["kneel_graze", "kneel_up"], ["kneel_up", "idle"],
        ["idle", "wallow_down"], ["wallow_down", "wallow_roll"],
        ["wallow_roll", "wallow_up"], ["wallow_up", "idle"],
        ["idle", "drink"], ["drink", "idle"],
        ["drink", "mood_alert"],
        ["idle", "rest_down"], ["rest_down", "rest"],
        ["rest", "rest_up"], ["rest_up", "idle"],
        ["idle", "tusk_gore"], ["tusk_gore", "idle"],
        ["idle", "threat_charge"], ["threat_charge", "idle"],
        ["threat_charge", "tusk_gore"],
        ["idle", "death"], ["rest", "death_down"], ["rest_down", "death_down"],
        ["walk", "step_up_1000"], ["step_up_1000", "walk"],
        ["idle", "step_up_1000"], ["step_up_1000", "idle"],
        ["walk", "step_down_1000"], ["step_down_1000", "walk"],
        ["idle", "step_down_1000"], ["step_down_1000", "idle"],
        ["trot", "step_up_fast_1000"], ["step_up_fast_1000", "trot"],
        ["run_flee", "step_up_fast_1000"], ["step_up_fast_1000", "run_flee"],
        ["trot", "step_down_fast_1000"], ["step_down_fast_1000", "trot"],
        ["run_flee", "step_down_fast_1000"], ["step_down_fast_1000", "run_flee"],
    ]
    return {
        "model": "warthog",
        "about": "African Savanna Warthog (Phacochoerus africanus) body plan (Upright Four Legs family): 1.82 L x 1.09 H x 0.61 W blocks at scale 1.0 (16 px = 1 block). Shared 38-bone rig across Adult Boar, Adult Sow, and Warthog Piglet (African Rock Python prey) with Dry Savanna & Mud Wallow Coat textures.",
        "family": "upright_four_legs",
        "root": "root",
        "forebody": "chest",
        "head": {
            "bone": "head",
            "jaws": ["jaw"],
        },
        "chain": ["head", "neck", "chest", "waist", "hips", "tail_1", "tail_2", "tail_3"],
        "legs": {
            "l1": ["leg_fl_upper", "leg_fl_fore", "leg_fl_cannon", "leg_fl_hoof"],
            "r1": ["leg_fr_upper", "leg_fr_fore", "leg_fr_cannon", "leg_fr_hoof"],
            "l2": ["leg_hl_thigh", "leg_hl_gaskin", "leg_hl_cannon", "leg_hl_hoof"],
            "r2": ["leg_hr_thigh", "leg_hr_gaskin", "leg_hr_cannon", "leg_hr_hoof"],
        },
        "gaits": {
            "about": "Three signature Warthog gaits: sturdy amble walk, diagonal antenna-tail trot, and explosive antenna-tail flee sprint.",
            "order": ["walk", "trot", "run_flee"],
            "walk":     {"min": 0.4, "max": 1.8},
            "trot":     {"from": 28.0, "min": 0.6, "max": 1.8},
            "run_flee": {"from": 56.0, "min": 0.5, "max": 2.0},
        },
        "postures": {
            "standing": {
                "hold": "idle",
            },
            "kneeling": {
                "hold": "kneel_graze",
                "down": "kneel_down",
                "up": ["kneel_up"],
            },
            "wallowing": {
                "hold": "wallow_roll",
                "down": "wallow_down",
                "up": ["wallow_up"],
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
                "walk", "trot", "run_flee",
                "kneel_down", "kneel_graze", "kneel_up",
                "wallow_down", "wallow_roll", "wallow_up",
                "drink", "rest_down", "rest", "rest_up",
                "tusk_gore", "threat_charge", "death", "death_down",
                "step_up_1000", "step_down_1000", "step_up_fast_1000", "step_down_fast_1000",
            ],
            "tuck_ok": [
                "kneel_down", "kneel_graze", "kneel_up",
                "wallow_down", "wallow_roll", "wallow_up",
                "rest_down", "rest", "rest_up", "death", "death_down",
                "step_up_1000", "step_down_1000", "step_up_fast_1000", "step_down_fast_1000",
            ],
            "feet_up_ok": {
                "kneel_down": ["l1", "r1"],
                "kneel_graze": ["l1", "r1"],
                "kneel_up": ["l1", "r1"],
                "wallow_down": "*",
                "wallow_roll": "*",
                "wallow_up": "*",
                "rest_down": "*",
                "rest": "*",
                "rest_up": "*",
                "death": "*",
                "death_down": "*",
                "threat_charge": ["l1"],
            },
            "body_bones": ["hips", "waist", "chest"],
            "walks": meta["walks"],
            "switches": switches,
        },
        "verify": {
            "models": ["warthog_sow", "warthog_piglet"],
        },
    }


def export_game():
    """Export full game-ready Warthog package: 3 geos, 6 Dry/Mud PNGs, 26 clips + carcass, body_plan & block_moves."""
    import json
    import mod_paths
    import warthog_anims

    files = {}
    summary = []
    boar_raw = None
    for vname, stem, bounds in (
        ("boar",   "warthog",        (2.4, 1.6, [0.0, 0.7, 0.0])),
        ("sow",    "warthog_sow",    (2.2, 1.5, [0.0, 0.65, 0.0])),
        ("piglet", "warthog_piglet", (1.4, 1.0, [0.0, 0.4, 0.0])),
    ):
        raw = build_bones(vname)
        if vname == "boar":
            boar_raw = raw
        clashes = face_clashes(raw)
        assert len(clashes) == 0, f"Face clashes on {vname}: {clashes[:5]}"
        painted_dry, rows_dry, tw, th = paint_faces(
            raw, TEXELS, make_stage3_painter(vname, "dry"), world_coords=True
        )
        _, rows_mud, tw_m, th_m = paint_faces(
            raw, TEXELS, make_stage3_painter(vname, "mud"), world_coords=True
        )
        assert (tw, th) == (tw_m, th_m)
        files[f"geo/entity/{stem}.geo.json"] = geo(f"geometry.{stem}", painted_dry, tw, th, bounds)
        files[f"textures/entity/{stem}.png"] = png(rows_dry)
        files[f"textures/entity/{stem}_mud.png"] = png(rows_mud)
        summary.append(f"{stem}: {sum(len(b['cubes']) for b in raw)} boxes ({tw}x{th})")

    all_clips, meta = warthog_anims.build_clips(boar_raw)
    files["animations/entity/warthog.animation.json"] = animations(all_clips)
    files["animations/entity/warthog_carcass.animation.json"] = animations(warthog_anims.carcass_clip(all_clips))
    write_assets(files, mod="savanna", faces=True)

    plan = build_body_plan(boar_raw, meta)
    plan_path = mod_paths.assets("savanna") / "body_plans" / "warthog.json"
    plan_path.write_text(json.dumps(plan, indent=1) + "\n", encoding="utf-8")
    print("wrote", plan_path.relative_to(mod_paths.PROJECT))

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
    write_block_moves("warthog", block_moves(all_clips, [1.0], lambda s: 16.0 / s, move_specs, lead=5, rest=2),
                      "tools/warthog_models.py game")
    print(f"Exported Warthog full game package: {' | '.join(summary)} | {len(all_clips)} clips + carcass + body_plan + block_moves.")


def main():
    args = sys.argv[1:]
    if "game" in args:
        export_game()
        return
    if "export" in args or "geo" in args:
        export_geo_and_textures()
        return

    for vname in ("boar", "sow", "piglet"):
        bones = build_bones(vname)
        clashes = face_clashes(bones)
        mn, mx, bmin = world_bounds(bones)
        n_boxes = sum(len(b.get("cubes", [])) for b in bones)
        w_px, h_px, l_px = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
        px = MODEL_SCALE / 16.0
        _, _, tw, th = paint_faces(bones, TEXELS, make_stage3_painter(vname, "dry"), world_coords=True)
        hooves = {k: v for k, v in bmin.items() if k.endswith("_hoof")}
        budget = 350 if vname == "boar" else 250
        print(f"=== Warthog [{vname.upper()}] — Stage 3/4 Minecraft-First Paint (TEXELS={TEXELS}) ===")
        print(f"  Bones: {len(bones)}  |  Boxes: {n_boxes} / {budget}  |  Face clashes: {len(clashes)}  |  Atlas: {tw}x{th}")
        print(f"  Width  (X): {w_px:5.2f} px ({w_px * px:.3f} b)  [{mn[0]:.2f} .. {mx[0]:.2f}]")
        print(f"  Height (Y): {h_px:5.2f} px ({h_px * px:.3f} b)  [{mn[1]:.2f} .. {mx[1]:.2f}]")
        print(f"  Length (Z): {l_px:5.2f} px ({l_px * px:.3f} b)  [{mn[2]:.2f} .. {mx[2]:.2f}]")
        print(f"  Hooves minY: {hooves}")
        if clashes:
            for cl in clashes[:10]:
                print("  CLASH:", cl)


if __name__ == "__main__":
    main()
