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

Stage 1 (v3): Balanced Plain 3D Shape — continuous downward shovel snout (+32 deg), heroic backward-swept
layered mane (-26..-42 deg), sturdy athletic kneeling legs, balanced barrel width & lively arched tail.

Run:
    python tools/warthog_models.py
    python tools/workshop.py snapshot warthog --note "Stage 1 v3: Balanced Plain 3D Shape"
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

TEXELS = 2.0             # Stage 1 crisp plain-color blocking (bumped to 4.0 in Stage 3/4!)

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


# ---------------------------------------------------------------------------
# Sweeping Curved Ivory Warthog Tusks (Upper Crescent + Lower Whetting Tusks)
# ---------------------------------------------------------------------------
def _build_tusks(anchor_x, anchor_y, anchor_z, tusk_s, head_s):
    """Build bold sculptural Minecraft-first upper & lower warthog tusks.

    - Upper tusks emerge cleanly from the lower snout's fleshy tusk flange right behind
      the dark snout disc, flare boldly outward & slightly forward, then curl crisply UP
      and gently back toward the cheek warts (heroic crescent framing the snout!).
    - Shorter razor-sharp lower tusks sit cleanly tucked right underneath/behind the curve.
    """
    if tusk_s <= 0.05:
        return []
    cubes = []
    ts = tusk_s * TUSK_SPAN

    # Local offsets from tusk sheath center (anchor_x, anchor_y, anchor_z):
    # +X = outward, +Y = up, -Z = forward toward snout tip
    upper_ctrl = [
        (-0.55,  0.10,  0.35),  # rooted deep inside snout tusk-flange sheath (zero gap!)
        ( 0.58, -0.10, -0.22),  # emerges boldly outward & slightly forward
        ( 1.72,  0.25, -0.68),  # crisp wide muscular crescent curve
        ( 2.45,  1.28, -0.72),  # sweeps boldly upward
        ( 2.48,  2.42, -0.35),  # curling upward & gently back toward cheek wart
        ( 2.12,  3.25,  0.12),  # tapered clean ivory tip!
    ]
    n_upper = 6

    lower_ctrl = [
        (-0.34, -0.58,  0.52),  # rooted inside lower jaw side
        ( 0.62, -0.42,  0.18),  # emerges cleanly underneath upper tusk
        ( 1.24,  0.18, -0.08),  # razor whetting chisel tip
    ]
    n_lower = 2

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
            r = (0.76 + (0.28 - 0.76) * (tm ** 0.85)) * (0.78 + 0.22 * ts) * head_s
            eps = 0.02 * (i % 2)
            part = "tusk_base" if i == 0 else ("tusk_tip" if i >= n_upper - 2 else "tusk_ivory")
            cubes.append(_seg_box(
                sampled[i], sampled[i + 1],
                max(0.24, r - eps), max(0.24, r * 1.06 - eps),
                part, up_hint=(0.0, 0.0, 1.0), pad_start=0.14, pad_end=0.12,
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
            r = (0.40 + (0.18 - 0.40) * tm) * (0.78 + 0.22 * ts) * head_s
            part = "tusk_base" if i == 0 else "tusk_tip"
            cubes.append(_seg_box(
                lsamp[i], lsamp[i + 1],
                max(0.18, r), max(0.18, r * 1.04),
                part, up_hint=(0.0, 0.0, 1.0), pad_start=0.10, pad_end=0.08,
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
    ]

    # =========================================================================
    # 2. SHORT POWERFUL NECK & HEROIC BACKWARD-SWEPT LAYERED BRISTLE MANE
    #    - NEGATIVE rx (-26..-42 deg) sweeps top (+Y) cleanly BACKWARD (+Z)!
    #    - Peaking majestically between ears & shoulders, flowing down to mid-back,
    #      leaving the rear croup cleanly bare just like real warthogs!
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

    # Heroic Backward-Swept Layered Bristle Mane (-rx sweeps tufts BACKWARD!)
    mane_neck_piv = [0.0, shoulder_y - 0.25 * bd_s, neck_piv_z - 0.30 * tlen_s]
    mane_back_piv = [0.0, shoulder_y - 0.35 * bd_s, shoulder_z + 1.50 * tlen_s]
    mane_neck_cubes = []
    mane_back_cubes = []

    if mane_s > 0.15:
        mh = 3.55 * mane_s
        mw = 1.40 * bw_s * (0.68 + 0.32 * min(1.0, mane_s))
        # Cohesive dark espresso-umber mane body + tapered sunlit-ochre swept bristle tips on top
        # (ZERO zebra stripes! Smooth feathered silhouette flowing cleanly from crown to mid-back!)
        neck_tufts = [
            # (z_off, y_off, z_thick, height, half_w, sweep_back_rx)
            (-1.85,  0.22, 1.55, mh * 0.74, mw * 0.78, -22.0),
            (-0.85,  0.28, 1.70, mh * 0.96, mw * 0.94, -27.0),
            ( 0.25,  0.24, 1.75, mh * 1.04, mw * 1.00, -32.0),
            ( 1.35,  0.10, 1.65, mh * 0.92, mw * 0.90, -36.0),
        ]
        for zoff, yoff, zt, ht, hw, rx in neck_tufts:
            zc = mane_neck_piv[2] + zoff * (0.55 * tlen_s + 0.45 * head_s)
            yb = mane_neck_piv[1] + yoff * bd_s
            # Main deep dark-umber mane body
            mane_neck_cubes.append(_c(
                -hw, hw, yb - 0.55 * bd_s, yb + ht * 0.78,
                zc - zt * 0.5 * tlen_s, zc + zt * 0.5 * tlen_s,
                "mane_dark", rot_deg=[rx, 0.0, 0.0], piv=[0.0, yb, zc],
            ))
            # Tapered sunlit-amber upper bristle crest tips (gives natural hair highlights!)
            mane_neck_cubes.append(_c(
                -hw * 0.66, hw * 0.66, yb + ht * 0.52, yb + ht * 1.12,
                zc - zt * 0.34 * tlen_s, zc + zt * 0.34 * tlen_s,
                "mane_tip", rot_deg=[rx - 4.0, 0.0, 0.0], piv=[0.0, yb, zc],
            ))
        # Flanking side-ruff swept bristle layers (lush volume from Front, Back & 3/4!)
        if mane_s >= 0.55:
            for s in (1, -1):
                mane_neck_cubes.append(_c(
                    s * mw * 0.48, s * mw * 1.48,
                    mane_neck_piv[1] - 0.60 * bd_s, mane_neck_piv[1] + mh * 0.72,
                    mane_neck_piv[2] - 1.50 * tlen_s, mane_neck_piv[2] + 2.15 * tlen_s,
                    "mane_dark", rot_deg=[-32.0, s * -10.0, s * -26.0],
                    piv=[s * mw * 0.72, mane_neck_piv[1], mane_neck_piv[2] + 0.30 * tlen_s],
                ))

        # Swept mane_back crest tapering smoothly down to mid-back (bare croup behind!)
        back_tufts = [
            (0.05, -0.02, 1.65, mh * 0.84, mw * 0.84, -38.0),
            (1.25, -0.20, 1.55, mh * 0.68, mw * 0.72, -41.0),
            (2.45, -0.38, 1.45, mh * 0.50, mw * 0.58, -44.0),
            (3.55, -0.54, 1.30, mh * 0.34, mw * 0.42, -46.0),
        ]
        for zoff, yoff, zt, ht, hw, rx in back_tufts:
            zc = mane_back_piv[2] + zoff * tlen_s
            yb = mane_back_piv[1] + yoff * bd_s
            mane_back_cubes.append(_c(
                -hw, hw, yb - 0.45 * bd_s, yb + ht * 0.80,
                zc - zt * 0.5 * tlen_s, zc + zt * 0.5 * tlen_s,
                "mane_dark", rot_deg=[rx, 0.0, 0.0], piv=[0.0, yb, zc],
            ))
            mane_back_cubes.append(_c(
                -hw * 0.62, hw * 0.62, yb + ht * 0.48, yb + ht * 1.10,
                zc - zt * 0.32 * tlen_s, zc + zt * 0.32 * tlen_s,
                "mane_tip", rot_deg=[rx - 4.0, 0.0, 0.0], piv=[0.0, yb, zc],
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
        # 5. Swept crown nape crest bridging between ears straight into mane_neck (-22 deg sweeps BACK!)
        _c(-head_hw * 0.54, head_hw * 0.54, head_top - 0.15 * head_s, head_top + (0.72 + 0.72 * mane_s) * head_s,
           head_piv_z - 0.95 * head_s, head_piv_z + 1.45 * head_s, "mane_dark",
           rot_deg=[-22.0, 0.0, 0.0], piv=[0.0, head_top, head_piv_z + 0.25 * head_s]),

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

        # 7. Broad Flat Dark Rectangular Snout Disc (faces boldly forward & slightly down!)
        _c(-disc_hw * 1.00, disc_hw * 1.00, snout_tip_y - 1.25 * head_s, snout_tip_y + 1.18 * head_s,
           snout_tip_z - 0.58 * snout_s, snout_tip_z + 0.55 * snout_s, "snout_disc",
           rot_deg=[18.0, 0.0, 0.0], piv=[0.0, snout_tip_y - 0.02 * head_s, snout_tip_z]),
        # Slightly inset dark nostril plate on front of snout disc
        _c(-disc_hw * 0.82, disc_hw * 0.82, snout_tip_y - 0.96 * head_s, snout_tip_y + 0.90 * head_s,
           snout_tip_z - 0.76 * snout_s, snout_tip_z - 0.36 * snout_s, "snout_dark",
           rot_deg=[18.0, 0.0, 0.0], piv=[0.0, snout_tip_y - 0.02 * head_s, snout_tip_z]),
    ]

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
        # Sculpted Geometric Suborbital Cheek Warts (bold, charismatic faceted pads below the eyes!)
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
            # Outer faceted bevel cap of suborbital wart
            head_cubes.append(_c(
                s * (wx0 + ww * 0.42), s * (wx0 + ww * 1.22),
                wy0 - wh * 0.64, wy0 + wh * 0.58,
                wz0 - wz * 0.64, wz0 + wz * 0.56,
                "wart_tip", rot_deg=[16.0, s * -14.0, s * 14.0],
                piv=[s * wx0, wy0, wz0],
            ))
        # Secondary smaller lower snout-side wart (Boar only!)
        if v["snout_warts"] and wart_s > 0.5:
            sw_x = snout_hw * 0.96
            sw_y = mid_y - 0.35 * head_s
            sw_z = mid_z - 0.45 * snout_s
            head_cubes.append(_c(
                s * (sw_x - 0.15 * head_s), s * (sw_x + 0.64 * wart_s * head_s),
                sw_y - 0.50 * head_s, sw_y + 0.46 * head_s,
                sw_z - 0.56 * snout_s, sw_z + 0.56 * snout_s,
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

    # --- Perky Pointed Upright Ears (High on Outer Crown — Tilted Slightly Forward!) ---
    ear_piv_y = head_top - 0.22 * head_s
    ear_piv_z = head_piv_z - 0.22 * head_s
    ear_piv_x = head_hw * 0.78

    def _make_ear(s):
        ec = []
        eh = 2.85 * ear_s
        ew = 1.06 * ear_s
        ed = 0.44 * ear_s
        # Outer ear cup base (positive +rx tilts tip slightly FORWARD toward viewer!)
        ec.append(_c(
            s * (ear_piv_x - 0.22 * ear_s), s * (ear_piv_x + ew * 1.14),
            ear_piv_y - 0.18 * ear_s, ear_piv_y + eh * 0.76,
            ear_piv_z - ed, ear_piv_z + ed * 1.10,
            "ear_outer", rot_deg=[12.0, s * -18.0, s * -18.0],
            piv=[s * ear_piv_x, ear_piv_y, ear_piv_z],
        ))
        # Tapered pointed ear tip
        ec.append(_c(
            s * (ear_piv_x + ew * 0.08), s * (ear_piv_x + ew * 0.90),
            ear_piv_y + eh * 0.60, ear_piv_y + eh * 1.08,
            ear_piv_z - ed * 0.70, ear_piv_z + ed * 0.80,
            "ear_tip", rot_deg=[14.0, s * -18.0, s * -16.0],
            piv=[s * ear_piv_x, ear_piv_y, ear_piv_z],
        ))
        # Warm inner ear scoop facing forward
        ec.append(_c(
            s * (ear_piv_x + ew * 0.06), s * (ear_piv_x + ew * 0.88),
            ear_piv_y + 0.10 * ear_s, ear_piv_y + eh * 0.70,
            ear_piv_z - ed * 1.14, ear_piv_z - ed * 0.28,
            "ear_inner", rot_deg=[12.0, s * -18.0, s * -18.0],
            piv=[s * ear_piv_x, ear_piv_y, ear_piv_z],
        ))
        return ec

    ear_l_c = _make_ear(1)
    ear_r_c = _make_ear(-1)

    # --- Articulated Lower Jaw + Pale Cheek "Sideburns" + Hidden Tongue ---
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
    ]
    # Charming pale cream cheek "sideburn" bristles framing the adult lower jaw!
    if vname != "piglet":
        for s in (1, -1):
            jaw_cubes.append(_c(
                s * (jaw_hw * 0.78), s * (jaw_hw * 1.28),
                jaw_piv_y - 1.10 * head_s, jaw_piv_y + 0.12 * head_s,
                jaw_piv_z - 2.15 * snout_s, jaw_piv_z + 0.45 * head_s,
                "cheek_whisker", rot_deg=[22.0, s * -14.0, s * 14.0],
                piv=[s * jaw_hw, jaw_piv_y - 0.48 * head_s, jaw_piv_z - 0.85 * snout_s],
            ))
    # Hidden 3D tongue tucked 100% inside closed jaw
    tongue_piv = [0.0, jaw_mid_y + 0.22 * head_s, jaw_mid_z + 0.35 * snout_s]
    tongue_cubes = [
        _c(-jaw_hw * 0.42, jaw_hw * 0.42, jaw_mid_y + 0.04 * head_s, jaw_mid_y + 0.38 * head_s,
           jaw_mid_z - jaw_len * 0.28, jaw_mid_z + jaw_len * 0.28, "tongue",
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
        h_cubes = [
            _c(p_ft[0] - hw_h, p_ft[0] + hw_h, 0.0, hoof_h + 0.08,
               p_ft[2] - hd_h * 1.10, p_ft[2] + hd_h * 0.82, "hoof"),
            _c(p_ft[0] - hw_h * 0.62, p_ft[0] + hw_h * 0.62, hoof_h * 0.48, hoof_h + 0.38,
               p_ft[2] + hd_h * 0.56, p_ft[2] + hd_h * 1.14, "hoof"),
        ]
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
        h_cubes = [
            _c(p_ft[0] - hw_h, p_ft[0] + hw_h, 0.0, hoof_h + 0.08,
               p_ft[2] - hd_h * 1.08, p_ft[2] + hd_h * 0.82, "hoof"),
            _c(p_ft[0] - hw_h * 0.62, p_ft[0] + hw_h * 0.62, hoof_h * 0.48, hoof_h + 0.38,
               p_ft[2] + hd_h * 0.54, p_ft[2] + hd_h * 1.10, "hoof"),
        ]
        return (p_hp, t_cubes), (p_st, g_cubes), (p_hk, c_cubes), (p_ft, h_cubes)

    fl_u, fl_f, fl_c, fl_h = _build_front_leg(1)
    fr_u, fr_f, fr_c, fr_h = _build_front_leg(-1)
    hl_t, hl_g, hl_c, hl_h = _build_hind_leg(1)
    hr_t, hr_g, hr_c, hr_h = _build_hind_leg(-1)

    # =========================================================================
    # 5. LIVELY ARCHED WHIP TAIL WITH FULL TUFTED "ANTENNA" FLAG
    #    - Spirited high arch matching hero render & turnaround!
    #    - TAIL_FLAG=1.0 snaps straight 90-deg vertical UP like a running antenna!
    # =========================================================================
    tail_piv_1 = [0.0, rump_y - 0.60 * bd_s, rump_back_z - 0.45 * tlen_s]
    t_len1 = 2.00 * tail_s
    t_len2 = 2.05 * tail_s
    t_len3 = 2.25 * tail_s
    t_r    = max(0.30, 0.42 * tail_s)

    flag = max(0.0, min(1.0, TAIL_FLAG))
    ang1 = math.radians(46.0 * (1.0 - flag) + 84.0 * flag)
    ang2 = math.radians(16.0 * (1.0 - flag) + 88.0 * flag)
    ang3 = math.radians(-38.0 * (1.0 - flag) + 82.0 * flag)

    tail_piv_2 = [0.0, tail_piv_1[1] + math.sin(ang1) * t_len1, tail_piv_1[2] + math.cos(ang1) * t_len1]
    tail_piv_3 = [0.0, tail_piv_2[1] + math.sin(ang2) * t_len2, tail_piv_2[2] + math.cos(ang2) * t_len2]
    tail_tip   = [0.0, tail_piv_3[1] + math.sin(ang3) * t_len3, tail_piv_3[2] + math.cos(ang3) * t_len3]

    tail_1_cubes = [_seg_box(tail_piv_1, tail_piv_2, t_r, t_r, "tail_hide", up_hint=(1.0, 0.0, 0.0), pad_start=0.16, pad_end=0.10)]
    tail_2_cubes = [_seg_box(tail_piv_2, tail_piv_3, t_r * 0.84, t_r * 0.84, "tail_hide", up_hint=(1.0, 0.0, 0.0), pad_start=0.10, pad_end=0.10)]
    tuft_mid = [(tail_piv_3[k] + tail_tip[k]) * 0.5 for k in range(3)]
    tail_3_cubes = [
        _seg_box(tail_piv_3, tuft_mid, t_r * 0.88, t_r * 0.88, "mane_dark", up_hint=(1.0, 0.0, 0.0), pad_start=0.10, pad_end=0.14),
        _seg_box(tuft_mid, tail_tip, t_r * 1.78, t_r * 1.62, "mane_dark", up_hint=(1.0, 0.0, 0.0), pad_start=0.12, pad_end=0.20),
        # Feathered outer bristle flares giving that unmistakable savanna warthog tail pom-pom!
        _seg_box(
            tuft_mid,
            [tail_tip[0] + t_r * 1.25, tail_tip[1] - 0.15 * tail_s, tail_tip[2] + 0.18 * tail_s],
            t_r * 0.92, t_r * 0.86, "mane_tip", up_hint=(1.0, 0.0, 0.0), pad_start=0.04, pad_end=0.10,
        ),
        _seg_box(
            tuft_mid,
            [tail_tip[0] - t_r * 1.25, tail_tip[1] - 0.15 * tail_s, tail_tip[2] + 0.18 * tail_s],
            t_r * 0.92, t_r * 0.86, "mane_tip", up_hint=(1.0, 0.0, 0.0), pad_start=0.04, pad_end=0.10,
        ),
    ]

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
        "body_hide":     (118,  88,  70),   # warm weathered dusty savanna slate-brown hide
        "back_hide":     ( 98,  72,  58),   # deeper dorsal back tone
        "belly_hide":    (136, 106,  86),   # lighter warm dusty underbelly
        "head_hide":     (114,  84,  68),   # cohesive head tone
        "jaw_hide":      ( 98,  74,  60),   # subtle shadow under snout
        "wart_hide":     (132, 100,  80),   # readable sculpted cheek pads
        "wart_tip":      (148, 116,  94),   # crisp outer wart bevel highlight
        "cheek_whisker": (216, 202, 178),   # charming pale cream sideburns!
        "snout_disc":    ( 64,  52,  48),   # dark charcoal-slate snout disc
        "snout_dark":    ( 38,  30,  28),   # recessed nostril face
        "mane_dark":     ( 56,  36,  24),   # deep espresso-umber mane base
        "mane_tip":      (152,  98,  52),   # sunlit warm ochre-amber mane tips
        "tusk_base":     (190, 164, 126),   # amber-stained tusk root
        "tusk_ivory":    (240, 230, 204),   # bright bone-ivory tusk sweep
        "tusk_tip":      (250, 244, 228),   # crisp ivory tusk tips
        "ear_outer":     (102,  76,  60),
        "ear_tip":       ( 62,  46,  38),
        "ear_inner":     (162, 126, 110),
        "eye_white":     (238, 230, 218),
        "eye_pupil":     ( 18,  14,  12),
        "tongue":        (182,  98, 102),
        "leg_hide":      ( 98,  74,  60),
        "leg_lower":     ( 74,  56,  46),
        "knee_pad":      ( 44,  36,  34),   # dark calloused kneeling pads
        "hoof":          ( 32,  26,  24),   # dark cloven hooves
        "tail_hide":     ( 98,  74,  60),
    },
    "sow": {
        "body_hide":     (124,  94,  76),
        "back_hide":     (104,  78,  64),
        "belly_hide":    (142, 112,  92),
        "head_hide":     (120,  90,  74),
        "jaw_hide":      (104,  80,  66),
        "wart_hide":     (134, 104,  86),
        "wart_tip":      (148, 118,  98),
        "cheek_whisker": (220, 206, 182),
        "snout_disc":    ( 66,  54,  50),
        "snout_dark":    ( 40,  32,  30),
        "mane_dark":     ( 62,  40,  28),
        "mane_tip":      (156, 104,  58),
        "tusk_base":     (194, 170, 134),
        "tusk_ivory":    (242, 232, 206),
        "tusk_tip":      (250, 244, 228),
        "ear_outer":     (108,  82,  66),
        "ear_tip":       ( 64,  50,  42),
        "ear_inner":     (166, 130, 114),
        "eye_white":     (238, 230, 218),
        "eye_pupil":     ( 18,  14,  12),
        "tongue":        (184, 100, 104),
        "leg_hide":      (104,  80,  66),
        "leg_lower":     ( 80,  62,  52),
        "knee_pad":      ( 48,  40,  38),
        "hoof":          ( 34,  28,  26),
        "tail_hide":     (104,  80,  66),
    },
    "piglet": {
        "body_hide":     (160, 116,  92),   # warm dusty russet-tan baby skin!
        "back_hide":     (140,  98,  76),
        "belly_hide":    (180, 140, 118),   # soft warm pinkish-tan belly
        "head_hide":     (156, 112,  88),
        "jaw_hide":      (144, 104,  84),
        "wart_hide":     (160, 116,  92),
        "wart_tip":      (160, 116,  92),
        "cheek_whisker": (210, 192, 170),
        "snout_disc":    (112,  80,  74),   # softer dusty-rose/slate baby snout!
        "snout_dark":    ( 68,  48,  46),
        "mane_dark":     (100,  66,  44),   # soft warm baby fuzz crest
        "mane_tip":      (168, 122,  78),
        "tusk_base":     (234, 224, 200),
        "tusk_ivory":    (234, 224, 200),
        "tusk_tip":      (234, 224, 200),
        "ear_outer":     (148, 106,  84),
        "ear_tip":       (108,  74,  58),
        "ear_inner":     (200, 150, 134),   # cute warm rosy baby inner ears!
        "eye_white":     (240, 234, 224),
        "eye_pupil":     ( 16,  12,  12),
        "tongue":        (196, 112, 116),
        "leg_hide":      (142, 102,  82),
        "leg_lower":     (120,  84,  68),
        "knee_pad":      ( 92,  66,  58),
        "hoof":          ( 48,  40,  38),
        "tail_hide":     (140,  98,  76),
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
    bones, rows, tw, th = paint_faces(bones, TEXELS, make_plain_painter(WORKSHOP_LOOK), world_coords=True)
    return bones, png(rows), tw, th


def main():
    for vname in ("boar", "sow", "piglet"):
        bones = build_bones(vname)
        clashes = face_clashes(bones)
        mn, mx, bmin = world_bounds(bones)
        n_boxes = sum(len(b.get("cubes", [])) for b in bones)
        w_px, h_px, l_px = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
        px = MODEL_SCALE / 16.0
        _, _, tw, th = paint_faces(bones, TEXELS, make_plain_painter(vname), world_coords=True)
        hooves = {k: v for k, v in bmin.items() if k.endswith("_hoof")}
        print(f"=== Warthog [{vname.upper()}] — Stage 1 v3 Plain 3D Shape ===")
        print(f"  Bones: {len(bones)}  |  Boxes: {n_boxes} / 250  |  Face clashes: {len(clashes)}  |  Atlas: {tw}x{th}")
        print(f"  Width  (X): {w_px:5.2f} px ({w_px * px:.3f} b)  [{mn[0]:.2f} .. {mx[0]:.2f}]")
        print(f"  Height (Y): {h_px:5.2f} px ({h_px * px:.3f} b)  [{mn[1]:.2f} .. {mx[1]:.2f}]")
        print(f"  Length (Z): {l_px:5.2f} px ({l_px * px:.3f} b)  [{mn[2]:.2f} .. {mx[2]:.2f}]")
        print(f"  Hooves minY: {hooves}")
        if clashes:
            for cl in clashes[:10]:
                print("  CLASH:", cl)


if __name__ == "__main__":
    main()
