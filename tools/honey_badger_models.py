"""African Honey Badger / Ratel (Mellivora capensis) — Real-Anatomy Sculpt & 4 Coat Variants.

Clean-slate rebuild informed directly by real wildlife photographs of Mellivora capensis
(antcolonies:honey_badger, savanna, 'upright_four_legs' family):
  - Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 block)
  - Total length (nose to tail tip):  28.83 px (1.802 blocks) [Z = -14.68 .. +14.15]
  - Peak back height (mid-back/loin): 10.06 px (0.629 blocks) [Y =   0.000 .. +10.06] -> L/H = 2.87
  - Max width (rounded barrel):        7.56 px (0.472 blocks) [X =  -3.78 ..  +3.78] -> W/H = 0.75
  - Real-Anatomy Highlights:
      * Streamlined bullet-wedge skull & snout (continuous forehead->nasal slope, ZERO 90 deg step,
        smooth cheek V-taper, small fierce dark eyes, tiny flush dermal C-ridge ears, compact blunt
        wet nose tip with carved nostrils, 100%-sealed snarl mouth with ivory canines & rosy palate)
      * Longer, lower forward-reaching armored neck flowing smoothly into a broad, barrel-rounded
        mid-back & muscular rump (NO bear/hyena shoulder hump; NO boxy overhanging side shelves)
      * Distinctly bow-legged digging forelimbs with broad subtly pigeon-toed paws & 4 long slender
        curved digging claws; long flat semi-plantigrade hind feet with shorter dark traction claws
      * Nimble proportionate shaggy black 3-bone tail (~24% of length, soft silver frost on tail_1 root)
  - Four Real-World Mellivora capensis Coat Variants (256x256 @ 4 texels/px, 100% opaque RGB):
      * 'cape'     (Default): Snow-white forehead + grizzled salt-and-pepper cool silver saddle +
                              gleaming pure-white arching lateral stripe + lustrous raven-black coat
      * 'savanna'           : Warm sun-bleached parchment-ash mantle + creamy-ivory stripe +
                              warm espresso-charcoal coat + savanna-dusted paws
      * 'kalahari'          : Golden-buff / sandy-cream Kalahari mantle + warm dark-umber coat
      * 'smoky'             : Forest-edge dark/smoky morph (M. c. cottoni inspired) — heavily
                              grizzled charcoal-pewter saddle + frost brow & crisp pale border
  - 28 bones, 190/250 boxes, 0 face clashes, minY = 0.000 exact.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, shade, mix, paint_faces, face_clashes  # noqa: E402

MODEL_SCALE = 1.00
TEXELS      = 4.0
VARIANTS    = ("cape", "savanna", "kalahari", "smoky")

WORKSHOP_PARTS = {
    "head":       ["neck", "head", "brow_l", "brow_r", "ear_l", "ear_r", "jaw", "tongue"],
    "torso":      ["body", "waist", "chest", "hips"],
    "tail":       ["tail_1", "tail_2", "tail_3"],
    "front_legs": ["leg_fl_upper", "leg_fl_lower", "leg_fl_paw",
                   "leg_fr_upper", "leg_fr_lower", "leg_fr_paw"],
    "hind_legs":  ["leg_hl_upper", "leg_hl_lower", "leg_hl_paw",
                   "leg_hr_upper", "leg_hr_lower", "leg_hr_paw"],
}


def _box(x0, x1, y0, y1, z0, z1, part, rot_deg=None, piv=None):
    lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
    hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
    if rot_deg is None:
        return cube(lo, hi, part)
    return rot_cube(lo, hi, part, rotation=rot_deg, pivot=piv)


def build_head_and_neck():
    """Build Streamlined Real-Ratel Bullet-Wedge Head + Extended Low Neck (68 boxes, 0 clashes)."""
    neck_piv = [0.0, 6.45, -6.10]
    neck_cubes = [
        _box(-2.72, 2.72, 4.90, 7.42, -9.55, -5.65, "body_dark"),
        _box(-2.18, 2.18, 4.72, 5.76, -9.20, -5.75, "belly_dark", [-6.0, 0.0, 0.0], [0.0, 5.24, -7.45]),
        _box(-2.96, 2.96, 6.72, 8.10, -9.45, -5.70, "barrel_side", [12.0, 0.0, 0.0], [0.0, 8.10, -5.95]),
        _box(-2.46, 2.46, 7.82, 8.76, -9.40, -5.75, "mantle_mid",  [12.0, 0.0, 0.0], [0.0, 8.76, -5.95]),
        _box(-1.74, 1.74, 8.50, 9.26, -9.35, -5.80, "mantle_mid",  [11.5, 0.0, 0.0], [0.0, 9.26, -5.95]),
        _box(-0.98, 0.98, 9.02, 9.54, -9.30, -5.85, "mantle_top",  [11.0, 0.0, 0.0], [0.0, 9.54, -5.95]),
    ]

    head_piv = [0.0, 6.22, -9.25]
    head_cubes = [
        _box(-2.26, 2.26, 4.94, 7.56, -11.35, -8.80, "face_dark"),
        _box(-1.84, 1.84, 4.98, 6.46, -12.22, -11.02, "face_dark"),
        _box(-0.84, 0.84, 6.42, 7.52, -12.68, -11.05, "brow_dark", [19.0, 0.0, 0.0], [0.0, 6.98, -11.86]),

        # Continuous aerodynamic silver-white forehead cap
        _box(-2.30, 2.30, 7.36, 8.14, -11.42, -8.82, "mantle_side", [11.5, 0.0, 0.0], [0.0, 7.75, -10.12]),
        _box(-1.86, 1.86, 7.98, 8.68, -11.36, -8.82, "mantle_mid",  [11.5, 0.0, 0.0], [0.0, 8.33, -10.12]),
        _box(-1.18, 1.18, 8.48, 9.00, -11.26, -8.82, "mantle_top",  [11.0, 0.0, 0.0], [0.0, 8.74, -10.12]),
        _box(-2.00, 2.00, 7.34, 8.06, -12.42, -10.92, "mantle_side", [21.0, 0.0, 0.0], [0.0, 7.70, -11.25]),
        _box(-1.54, 1.54, 7.86, 8.48, -12.24, -10.82, "mantle_mid",  [22.0, 0.0, 0.0], [0.0, 8.17, -11.15]),
        _box(-0.94, 0.94, 8.26, 8.78, -11.96, -10.72, "mantle_top",  [20.5, 0.0, 0.0], [0.0, 8.52, -11.05]),

        # Streamlined continuous bullet-wedge snout (ZERO 90 deg dog-snout step!)
        _box(-0.80, 0.80, 6.12, 6.84, -13.52, -11.78, "snout_top", [16.5, 0.0, 0.0], [0.0, 6.48, -12.65]),
        _box(-0.72, 0.72, 5.84, 6.32, -14.52, -12.96, "snout_top", [10.0, 0.0, 0.0], [0.0, 6.08, -13.74]),
        _box(-0.75, 0.75, 5.42, 6.20, -14.48, -11.90, "snout_dark"),
        _box(-0.68, 0.68, 5.38, 5.60, -14.56, -14.08, "lip_dark"),

        # Compact blunt rounded wet nose button & carved nostrils
        _box(-0.62, 0.62, 5.98, 6.22, -14.62, -14.20, "nose_pad", [14.0, 0.0, 0.0], [0.0, 6.10, -14.40]),
        _box(-0.68, 0.68, 5.86, 6.16, -14.66, -14.22, "nose_pad"),
        _box(-0.14, 0.14, 5.50, 5.90, -14.68, -14.24, "nose_pad"),

        # 100%-sealed snarl mouth cavity & upper incisors
        _box(-0.52, 0.52, 5.44, 5.70, -14.00, -11.76, "mouth_palate"),
        _box(-0.50, 0.50, 5.10, 5.78, -11.98, -11.30, "mouth_throat"),
        _box(-0.30, 0.30, 5.32, 5.50, -14.12, -13.92, "tooth_ivory"),
    ]

    brow_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        head_cubes.append(_box(
            s * 1.72, s * 2.26, 7.00, 7.92, -11.82, -8.90, "mantle_side",
            [12.0, 0.0, s * 17.0], [s * 2.00, 7.46, -10.36],
        ))
        head_cubes.append(_box(
            s * 1.82, s * 2.24, 6.08, 7.44, -12.14, -10.88, "face_dark",
            [0.0, s * 15.0, 0.0], [s * 2.04, 6.76, -11.30],
        ))
        head_cubes.append(_box(s * 0.84, s * 1.82, 6.26, 6.96, -12.06, -11.24, "eye_socket"))
        head_cubes.append(_box(
            s * 1.04, s * 1.64, 6.34, 6.86, -12.26, -11.74, "eye_dark",
            [0.0, s * -17.0, 0.0], [s * 1.34, 6.60, -12.00],
        ))
        head_cubes.append(_box(
            s * 1.24, s * 1.46, 6.56, 6.76, -12.30, -12.08, "eye_glint",
            [0.0, s * -17.0, 0.0], [s * 1.34, 6.60, -12.00],
        ))
        brow_piv = [s * 1.38, 7.10, -11.95]
        brow_bones.append({
            "name": f"brow_{tag}",
            "parent": "head",
            "pivot": brow_piv,
            "cubes": [
                _box(s * 0.72, s * 2.08, 6.88, 7.36, -12.48, -11.10, "brow_dark",
                     [14.0, s * -13.0, s * -8.0], brow_piv),
            ],
        })
        head_cubes.append(_box(
            s * 1.02, s * 1.90, 4.98, 6.32, -13.12, -11.22, "snout_side",
            [4.0, s * 31.0, 0.0], [s * 1.90, 5.65, -11.22],
        ))
        head_cubes.append(_box(s * 0.44, s * 0.66, 5.56, 5.92, -14.64, -14.26, "nose_pad"))
        head_cubes.append(_box(s * 0.16, s * 0.42, 5.60, 5.88, -14.54, -14.20, "nostril_pit"))
        head_cubes.append(_box(s * 0.48, s * 0.60, 5.14, 5.62, -12.82, -11.54, "mouth_throat"))

        fx, fz = s * 0.44, -13.86
        head_cubes.append(_box(fx - 0.10, fx + 0.10, 5.16, 5.54, fz - 0.10, fz + 0.10, "tooth_ivory", [-5.0, 0.0, s * 4.0], [fx, 5.48, fz]))
        head_cubes.append(_box(fx - 0.06, fx + 0.06, 4.94, 5.20, fz - 0.06, fz + 0.06, "tooth_tip", [-11.0, 0.0, s * 6.0], [fx, 5.18, fz]))
        head_cubes.append(_box(s * 0.40, s * 0.50, 5.28, 5.48, -13.48, -12.30, "tooth_ivory"))

    jaw_piv = [0.0, 5.32, -11.62]
    jaw_cubes = [
        _box(-0.66, 0.66, 4.84, 5.42, -14.16, -10.98, "jaw_dark"),
        _box(-1.38, 1.38, 4.80, 5.50, -12.18, -10.18, "jaw_dark"),
        _box(-0.56, 0.56, 4.76, 5.02, -13.86, -11.12, "belly_dark", [-3.0, 0.0, 0.0], [0.0, 4.88, -12.48]),
        _box(-0.48, 0.48, 5.22, 5.40, -13.92, -11.60, "mouth_floor"),
        _box(-0.29, 0.29, 5.30, 5.62, -14.02, -13.82, "tooth_ivory"),
    ]
    for s in (1, -1):
        lx, lz = s * 0.40, -13.80
        jaw_cubes.append(_box(lx - 0.09, lx + 0.09, 5.34, 5.72, lz - 0.09, lz + 0.09, "tooth_ivory", [10.0, 0.0, s * -5.0], [lx, 5.40, lz]))
        jaw_cubes.append(_box(lx - 0.06, lx + 0.06, 5.66, 5.90, lz - 0.06, lz + 0.06, "tooth_tip", [15.0, 0.0, s * -7.0], [lx, 5.68, lz]))
        jaw_cubes.append(_box(s * 0.36, s * 0.46, 5.32, 5.52, -13.40, -12.24, "tooth_ivory"))

    tongue_piv = [0.0, 5.36, -11.80]
    tongue_cubes = [
        _box(-0.36, 0.36, 5.26, 5.44, -13.30, -11.70, "tongue_pink"),
        _box(-0.26, 0.26, 5.28, 5.42, -13.74, -13.14, "tongue_pink", [8.0, 0.0, 0.0], [0.0, 5.36, -13.18]),
    ]

    # Tiny virtually-earless flush dermal C-ridges
    ear_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        ep = [s * 2.24, 6.46, -9.90]
        ear_bones.append({
            "name": f"ear_{tag}",
            "parent": "head",
            "pivot": ep,
            "cubes": [
                _box(s * 2.18, s * 2.44, 6.06, 6.86, -10.22, -9.58, "ear_dark", [0.0, s * -12.0, 0.0], ep),
                _box(s * 2.28, s * 2.46, 6.18, 6.72, -10.24, -9.84, "ear_inner", [0.0, s * -12.0, 0.0], ep),
            ],
        })

    return [
        {"name": "neck",   "parent": "chest", "pivot": neck_piv,   "cubes": neck_cubes},
        {"name": "head",   "parent": "neck",  "pivot": head_piv,   "cubes": head_cubes},
        *brow_bones,
        *ear_bones,
        {"name": "jaw",    "parent": "head",  "pivot": jaw_piv,    "cubes": jaw_cubes},
        {"name": "tongue", "parent": "jaw",   "pivot": tongue_piv, "cubes": tongue_cubes},
    ]


def _build_real_paw(cx, z_front, z_back, width, height, is_front, s_side):
    """Broad semi-plantigrade badger paw flush on Y = 0.000 with long slender curved digging claws."""
    hw = width * 0.5
    toe_turn = (s_side * 4.5) if is_front else 0.0
    cubes = [
        _box(cx - hw * 0.86, cx + hw * 0.86, 0.00, 0.28, z_front + 0.18, z_back - 0.12, "paw_pad"),
        _box(cx - hw, cx + hw, 0.22, height, z_front + 0.04, z_back, "paw_dark"),
        _box(cx - hw * 0.84, cx + hw * 0.84, height * 0.52, height + 0.30, z_front + 0.55, z_back + 0.06,
             "paw_dark", [15.0, 0.0, 0.0], [cx, height * 0.78, (z_front + z_back) * 0.5]),
    ]

    toe_hw = (width / 4.0) * 0.38
    claw_scale = 1.0 if is_front else 0.44
    for frac, l_mul, fan_y in ((-0.70, 0.90, 6.0), (-0.24, 1.08, 2.0), (0.24, 1.08, -2.0), (0.70, 0.90, -6.0)):
        tx = cx + frac * (hw * 0.96)
        fy = fan_y + toe_turn
        cubes.append(_box(
            tx - toe_hw, tx + toe_hw, 0.20, height * 0.92, z_front - 0.22, z_front + 0.40,
            "paw_toe", [6.0, fy, 0.0], [tx, height * 0.54, z_front + 0.08],
        ))
        r1 = (0.92 if is_front else 0.72) * claw_scale * l_mul
        cw1 = 0.115 if is_front else 0.105
        ch1 = 0.29 if is_front else 0.23
        root_y = (height * 0.70) if is_front else (height * 0.54)
        root_z = z_front - 0.14
        cubes.append(_box(
            tx - cw1, tx + cw1, root_y - ch1 * 0.42, root_y + ch1 * 0.50, root_z - r1, root_z + 0.16,
            "claw_base", [27.0, fy, 0.0], [tx, root_y, root_z],
        ))
        a1 = math.radians(27.0)
        mid_z = root_z - math.cos(a1) * (r1 * 0.88)
        mid_y = max(0.30, root_y - math.sin(a1) * (r1 * 0.88))
        a2 = math.radians(54.0)
        max_r2 = max(0.22, (mid_y - 0.10) / math.sin(a2))
        r2 = min((0.70 if is_front else 0.48) * claw_scale * l_mul, max_r2)
        cw2, ch2 = cw1 * 0.72, ch1 * 0.72
        cubes.append(_box(
            tx - cw2, tx + cw2, mid_y - ch2 * 0.44, mid_y + ch2 * 0.44, mid_z - r2, mid_z + 0.18,
            "claw_tip", [54.0, fy, 0.0], [tx, mid_y, mid_z],
        ))
    return cubes


def build_bones():
    """Build the full 28-bone Real-Anatomy Honey Badger model (190/250 boxes, 0 clashes)."""
    # A. WAIST / MID-BACK (Broad barrel-rounded peak at Y = 9.96!)
    waist_cubes = [
        _box(-3.46, 3.46, 4.46, 6.72, -2.35, 4.25, "body_dark"),
        _box(-2.76, 2.76, 4.06, 4.66, -2.15, 3.85, "belly_dark", [2.5, 0.0, 0.0], [0.0, 4.36, 0.85]),
        _box(-2.32, 2.32, 4.32, 5.06, 1.75, 4.35, "belly_dark", [10.0, 0.0, 0.0], [0.0, 4.68, 3.05]),
        _box(-3.76, 3.76, 5.88, 7.82, -2.45, 4.32, "barrel_side", [-1.8, 0.0, 0.0], [0.0, 6.85, 0.90]),
        _box(-3.24, 3.24, 7.66, 8.80, -2.40, 4.28, "mantle_mid",  [-1.8, 0.0, 0.0], [0.0, 8.23, 0.90]),
        _box(-2.30, 2.30, 8.66, 9.48, -2.35, 4.24, "mantle_mid",  [-1.8, 0.0, 0.0], [0.0, 9.07, 0.90]),
        _box(-1.24, 1.24, 9.36, 9.96, -2.30, 4.20, "mantle_top",  [-1.8, 0.0, 0.0], [0.0, 9.66, 0.90]),
    ]
    for s in (1, -1):
        waist_cubes.append(_box(
            s * 3.16, s * 3.60, 4.68, 5.76, -2.20, 0.15, "flank_fold",
            [-5.0, 0.0, s * 5.0], [s * 3.40, 5.22, -1.00],
        ))

    # B. CHEST & LOW-SLUNG DIGGING SHOULDERS (Slopes smoothly up from neck -> mid-back!)
    chest_cubes = [
        _box(-3.52, 3.52, 4.38, 6.86, -6.15, -1.75, "body_dark"),
        _box(-2.84, 2.84, 4.02, 4.62, -5.75, -1.85, "belly_dark"),
        _box(-2.72, 2.72, 4.64, 6.72, -7.10, -5.20, "body_dark", [-12.0, 0.0, 0.0], [0.0, 5.68, -6.15]),
        _box(-3.78, 3.78, 6.12, 7.80, -4.95, -1.70, "barrel_side", [3.5, 0.0, 0.0], [0.0, 6.96, -3.30]),
        _box(-3.26, 3.26, 7.64, 8.72, -4.90, -1.75, "mantle_mid",  [3.5, 0.0, 0.0], [0.0, 8.18, -3.30]),
        _box(-2.32, 2.32, 8.58, 9.38, -4.85, -1.80, "mantle_mid",  [3.5, 0.0, 0.0], [0.0, 8.98, -3.30]),
        _box(-1.24, 1.24, 9.24, 9.82, -4.80, -1.85, "mantle_top",  [3.5, 0.0, 0.0], [0.0, 9.53, -3.30]),
        _box(-3.48, 3.48, 6.38, 7.82, -7.05, -4.40, "barrel_side", [9.5, 0.0, 0.0], [0.0, 7.82, -4.65]),
        _box(-2.96, 2.96, 7.64, 8.68, -7.00, -4.45, "mantle_mid",  [9.5, 0.0, 0.0], [0.0, 8.68, -4.65]),
        _box(-2.08, 2.08, 8.52, 9.32, -6.95, -4.50, "mantle_mid",  [9.5, 0.0, 0.0], [0.0, 9.32, -4.65]),
        _box(-1.12, 1.12, 9.18, 9.72, -6.90, -4.55, "mantle_top",  [9.0, 0.0, 0.0], [0.0, 9.72, -4.65]),
    ]

    # C. HIPS, FULL ROUNDED RUMP & POWERFUL HAUNCHES
    hips_cubes = [
        _box(-3.44, 3.44, 4.66, 6.96, 3.60, 8.15, "body_dark"),
        _box(-2.74, 2.74, 4.44, 5.12, 3.65, 7.45, "belly_dark", [8.0, 0.0, 0.0], [0.0, 4.78, 5.55]),
        _box(-2.68, 2.68, 4.92, 6.98, 7.25, 9.15, "body_dark", [-20.0, 0.0, 0.0], [0.0, 5.95, 8.20]),
        _box(-3.72, 3.72, 6.08, 7.88, 3.55, 6.50, "barrel_side", [-5.0, 0.0, 0.0], [0.0, 6.98, 5.02]),
        _box(-3.16, 3.16, 7.72, 8.84, 3.60, 6.45, "mantle_mid",  [-5.0, 0.0, 0.0], [0.0, 8.28, 5.02]),
        _box(-2.22, 2.22, 8.66, 9.50, 3.65, 6.40, "mantle_mid",  [-5.0, 0.0, 0.0], [0.0, 9.08, 5.02]),
        _box(-1.18, 1.18, 9.34, 9.94, 3.70, 6.35, "mantle_top",  [-4.5, 0.0, 0.0], [0.0, 9.64, 5.02]),
        _box(-3.26, 3.26, 6.18, 7.72, 5.95, 9.15, "barrel_side", [-26.0, 0.0, 0.0], [0.0, 7.72, 6.20]),
        _box(-2.68, 2.68, 7.48, 8.62, 5.95, 8.95, "mantle_mid",  [-26.0, 0.0, 0.0], [0.0, 8.62, 6.20]),
        _box(-1.82, 1.82, 8.38, 9.22, 5.95, 8.72, "mantle_mid",  [-26.0, 0.0, 0.0], [0.0, 9.22, 6.20]),
        _box(-0.98, 0.98, 9.02, 9.60, 5.95, 8.45, "mantle_top",  [-25.0, 0.0, 0.0], [0.0, 9.60, 6.20]),
    ]

    # D. NIMBLE, PROPORTIONATE SHAGGY BLACK 3-BONE TAIL
    t1_piv = [0.0, 6.42, 8.65]
    t2_piv = [0.0, 5.26, 10.45]
    t3_piv = [0.0, 4.10, 12.05]

    tail_1_cubes = [
        _box(-1.68, 1.68, 4.86, 6.96, 7.35, 10.72, "tail_dark",  [-30.0, 0.0, 0.0], t1_piv),
        _box(-1.54, 1.54, 6.46, 7.30, 7.38, 10.32, "tail_frost", [-30.0, 0.0, 0.0], t1_piv),
        _box(-0.94, 0.94, 7.06, 7.56, 7.50, 10.02, "tail_frost", [-30.0, 0.0, 0.0], t1_piv),
        _box(-1.38, 1.38, 4.24, 5.38, 8.00, 10.65, "tail_plume", [-38.0, 0.0, 0.0], [0.0, 5.10, 9.25]),
    ]
    tail_2_cubes = [
        _box(-1.34, 1.34, 3.92, 5.84, 10.05, 12.42, "tail_dark",  [-33.0, 0.0, 0.0], t2_piv),
        _box(-1.14, 1.14, 3.32, 4.54, 10.22, 12.32, "tail_plume", [-40.0, 0.0, 0.0], [0.0, 4.24, 11.10]),
        _box(-0.92, 0.92, 3.04, 4.14, 11.10, 12.78, "tail_plume", [-42.0, 0.0, 0.0], [0.0, 3.74, 11.80]),
    ]
    tail_3_cubes = [
        _box(-0.96, 0.96, 3.16, 4.72, 11.75, 13.48, "tail_dark",  [-30.0, 0.0, 0.0], t3_piv),
        _box(-0.70, 0.70, 3.76, 4.54, 12.35, 13.90, "tail_dark",  [-28.0, 0.0, 0.0], [0.0, 4.15, 12.95]),
        _box(-0.58, 0.58, 3.16, 3.98, 12.55, 14.08, "tail_plume", [-31.0, 0.0, 0.0], [0.0, 3.58, 13.15]),
        _box(-0.74, 0.74, 2.66, 3.56, 12.00, 13.65, "tail_plume", [-38.0, 0.0, 0.0], [0.0, 3.12, 12.65]),
    ]

    # E. BOW-LEGGED DIGGING FORELIMBS & PLANTIGRADE HIND LEGS
    leg_bones = []
    for s, tag in ((1, "fl"), (-1, "fr")):
        cx = s * 2.40
        sh_piv  = [cx, 6.08, -3.55]
        elb_piv = [cx + s * 0.24, 3.24, -3.40]
        wr_piv  = [cx - s * 0.04, 1.08, -3.65]
        u_cubes = [
            _box(cx - 1.14, cx + 1.14, 3.02, 6.56, -4.85, -2.25, "leg_dark", [-5.0, 0.0, s * 6.5], sh_piv),
            _box(cx + s * 0.22, cx + s * 1.28, 4.15, 6.38, -4.65, -2.50, "leg_muscle", [-4.0, 0.0, s * 7.5], sh_piv),
            _box(cx - 0.86, cx + 0.86, 2.96, 4.46, -2.85, -1.85, "leg_tuft", [-16.0, 0.0, s * 4.5], elb_piv),
        ]
        l_cubes = [
            _box(cx - 0.98, cx + 0.98, 0.98, 3.46, -4.55, -2.62, "leg_dark", [3.0, 0.0, s * -5.5], wr_piv),
            _box(cx - 0.78, cx + 0.78, 1.20, 3.18, -4.72, -3.02, "leg_muscle", [4.0, 0.0, s * -4.5], wr_piv),
        ]
        p_cubes = _build_real_paw(cx - s * 0.04, -5.55, -2.82, 2.30, 1.06, True, s)
        leg_bones.extend([
            {"name": f"leg_{tag}_upper", "parent": "chest",            "pivot": sh_piv,  "cubes": u_cubes},
            {"name": f"leg_{tag}_lower", "parent": f"leg_{tag}_upper", "pivot": elb_piv, "cubes": l_cubes},
            {"name": f"leg_{tag}_paw",   "parent": f"leg_{tag}_lower", "pivot": wr_piv,  "cubes": p_cubes},
        ])

    for s, tag in ((1, "hl"), (-1, "hr")):
        cx = s * 2.32
        hip_piv, hock_piv, ank_piv = [cx, 6.12, 5.85], [cx, 3.10, 7.05], [cx, 1.02, 6.08]
        u_cubes = [
            _box(cx - 1.16, cx + 1.16, 2.94, 6.62, 4.20, 7.56, "leg_dark", [-14.0, 0.0, s * 3.5], hip_piv),
            _box(cx + s * 0.22, cx + s * 1.26, 4.05, 6.40, 4.55, 7.22, "leg_muscle", [-12.0, 0.0, s * 4.5], hip_piv),
            _box(cx - 0.86, cx + 0.86, 2.82, 4.42, 6.72, 7.78, "leg_tuft", [13.0, 0.0, 0.0], hock_piv),
        ]
        l_cubes = [
            _box(cx - 0.94, cx + 0.94, 0.92, 3.48, 5.42, 7.36, "leg_dark", [17.0, 0.0, s * -2.0], ank_piv),
            _box(cx - 0.72, cx + 0.72, 1.44, 3.26, 6.48, 7.56, "leg_tuft", [18.0, 0.0, 0.0], hock_piv),
        ]
        p_cubes = _build_real_paw(cx, 4.22, 7.22, 2.10, 0.98, False, s)
        leg_bones.extend([
            {"name": f"leg_{tag}_upper", "parent": "hips",             "pivot": hip_piv,  "cubes": u_cubes},
            {"name": f"leg_{tag}_lower", "parent": f"leg_{tag}_upper", "pivot": hock_piv, "cubes": l_cubes},
            {"name": f"leg_{tag}_paw",   "parent": f"leg_{tag}_lower", "pivot": ank_piv,  "cubes": p_cubes},
        ])

    return [
        {"name": "root",   "pivot": [0.0, 0.0, 0.0],  "cubes": []},
        {"name": "body",   "parent": "root",   "pivot": [0.0, 6.6, 0.8],  "cubes": []},
        {"name": "waist",  "parent": "body",   "pivot": [0.0, 6.6, 0.8],  "cubes": waist_cubes},
        {"name": "chest",  "parent": "waist",  "pivot": [0.0, 6.6, -2.1], "cubes": chest_cubes},
        *build_head_and_neck(),
        {"name": "hips",   "parent": "waist",  "pivot": [0.0, 6.6, 3.9],  "cubes": hips_cubes},
        {"name": "tail_1", "parent": "hips",   "pivot": t1_piv,           "cubes": tail_1_cubes},
        {"name": "tail_2", "parent": "tail_1", "pivot": t2_piv,           "cubes": tail_2_cubes},
        {"name": "tail_3", "parent": "tail_2", "pivot": t3_piv,           "cubes": tail_3_cubes},
        *leg_bones,
    ]


# ============================================================================
# Stage 4: Four Real-World Mellivora capensis Coat Variants (256x256 @ 4 tx/px)
# ============================================================================
VARIANT_PALETTES = {
    "cape": {
        "saddle": ((110, 112, 116), (140, 143, 147), (172, 175, 179), (202, 205, 208), (228, 230, 233)),
        "stripe": ((212, 215, 218), (230, 232, 235), (244, 245, 247)),
        "brow":   ((210, 213, 216), (228, 230, 233), (242, 244, 246)),
        "coat":   ((18, 18, 21), (27, 27, 31), (37, 37, 42), (48, 48, 54), (60, 60, 67)),
        "dust":   (58, 55, 54),
        "claw_root": (92, 82, 74),
        "claw_mid":  (148, 136, 122),
        "claw_tip":  (222, 212, 194),
        "hind_claw_mul": 0.72,
        "stripe_width":  1.05,
        "grizzle_mix":   0.24,
    },
    "savanna": {
        "saddle": ((138, 126, 116), (164, 151, 139), (190, 177, 164), (212, 200, 186), (230, 220, 206)),
        "stripe": ((206, 194, 180), (224, 214, 200), (238, 230, 218)),
        "brow":   ((204, 192, 178), (222, 212, 198), (236, 228, 214)),
        "coat":   ((26, 22, 24), (36, 31, 34), (47, 41, 44), (58, 50, 53), (69, 60, 62)),
        "dust":   (72, 60, 54),
        "claw_root": (148, 120, 92),
        "claw_mid":  (196, 168, 136),
        "claw_tip":  (244, 230, 202),
        "hind_claw_mul": 0.78,
        "stripe_width":  0.92,
        "grizzle_mix":   0.14,
    },
    "kalahari": {
        "saddle": ((154, 136, 114), (180, 162, 138), (204, 186, 160), (222, 206, 182), (238, 224, 202)),
        "stripe": ((220, 204, 180), (234, 220, 198), (246, 236, 216)),
        "brow":   ((218, 202, 178), (234, 220, 196), (244, 234, 214)),
        "coat":   ((28, 23, 21), (39, 32, 29), (50, 41, 37), (62, 51, 46), (74, 62, 55)),
        "dust":   (98, 74, 58),
        "claw_root": (142, 114, 86),
        "claw_mid":  (192, 164, 130),
        "claw_tip":  (242, 226, 196),
        "hind_claw_mul": 0.78,
        "stripe_width":  0.95,
        "grizzle_mix":   0.12,
    },
    "smoky": {
        "saddle": ((64, 65, 70), (84, 86, 92), (106, 108, 115), (130, 133, 140), (156, 159, 166)),
        "stripe": ((148, 151, 158), (176, 180, 186), (204, 208, 214)),
        "brow":   ((152, 155, 162), (180, 184, 190), (208, 212, 218)),
        "coat":   ((16, 16, 19), (23, 23, 27), (32, 32, 37), (42, 42, 48), (52, 52, 59)),
        "dust":   (48, 46, 48),
        "claw_root": (78, 72, 68),
        "claw_mid":  (130, 122, 114),
        "claw_tip":  (198, 190, 178),
        "hind_claw_mul": 0.70,
        "stripe_width":  0.72,
        "grizzle_mix":   0.34,
    },
}

_BORDER_PTS = (
    (-13.0, 7.10),
    (-10.2, 7.16),
    ( -7.8, 7.32),
    ( -4.3, 7.38),
    ( -1.4, 6.42),
    (  2.2, 6.08),
    (  5.4, 6.32),
    (  8.4, 6.76),
    ( 11.0, 6.95),
)


def _mantle_border_y(wz):
    if wz <= _BORDER_PTS[0][0]:
        return _BORDER_PTS[0][1]
    for (z0, y0), (z1, y1) in zip(_BORDER_PTS, _BORDER_PTS[1:]):
        if wz <= z1:
            t = (wz - z0) / (z1 - z0)
            st = t * t * (3.0 - 2.0 * t)
            return y0 + (y1 - y0) * st
    return _BORDER_PTS[-1][1]


def _hash3(ix, iy, iz, seed=0):
    n = (ix * 374761393 + iy * 668265263 + iz * 2147483647 + seed * 1274126177) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def _vnoise(wx, wy, wz, cx, cy, cz, seed=0):
    return _hash3(math.floor(wx / cx), math.floor(wy / cy), math.floor(wz / cz), seed)


def _face_shade(col, face):
    if face == "up":
        return shade(col, 1.07)
    if face == "down":
        return shade(col, 0.78)
    if face == "north":
        return shade(col, 1.02)
    if face == "south":
        return shade(col, 0.92)
    return shade(col, 0.95)


def make_painter(variant="cape"):
    """Create a crisp 4-texel/px opaque pixel-art painter for one of VARIANTS."""
    p = VARIANT_PALETTES[variant]

    def dark_fur(wx, wy, wz, part, face, bone, bright_bias=0.0):
        is_face = bone in ("head", "jaw", "brow_l", "brow_r")
        is_leg = bone.startswith("leg_")
        cx = 0.48 if is_face else 0.62
        cy = 0.78 if is_leg else (0.50 if is_face else 0.66)
        cz = 0.54 if is_face else (0.62 if is_leg else 0.80)

        h1 = _vnoise(wx, wy, wz, cx, cy, cz, 101)
        h2 = _vnoise(wx, wy, wz, cx * 2.0, cy * 2.0, cz * 2.0, 131)
        bias = bright_bias

        if part == "belly_dark":
            bias -= 0.16
        elif part in ("flank_fold", "leg_muscle"):
            bias += 0.07
        elif part in ("leg_tuft", "tail_plume"):
            bias += 0.05
        elif part == "brow_dark":
            bias -= 0.10
        elif part == "snout_top":
            bias += 0.22
        elif part == "snout_side":
            bias += 0.08
        elif part == "snout_dark":
            bias += 0.06
        elif part == "lip_dark":
            bias -= 0.12
        elif part == "jaw_dark":
            bias -= 0.05
        elif part in ("paw_dark", "paw_toe"):
            bias += 0.05

        if is_leg and wy < 1.25 and face != "down" and _vnoise(wx, wy, wz, 0.42, 0.42, 0.42, 199) > 0.72:
            return mix(p["coat"][3], p["dust"], 0.55)
        if part == "snout_dark" and face in ("east", "west") and wy < 5.88 and wz < -13.0 and h1 < 0.22:
            return p["coat"][0]

        v = h1 * 0.64 + h2 * 0.36 + bias
        coat = p["coat"]
        col = coat[0] if v < 0.20 else (coat[1] if v < 0.44 else (coat[2] if v < 0.72 else (coat[3] if v < 0.90 else coat[4])))
        micro = (_vnoise(wx, wy, wz, cx * 0.5, cy * 0.5, cz * 0.5, 167) - 0.5) * 0.06
        return shade(col, 1.0 + micro)

    def mantle_fur(wx, wy, wz, part, face, bone):
        is_head = bone in ("head", "neck")
        cx = 0.50 if is_head else 0.58
        cy = 0.52 if is_head else 0.60
        cz = 0.68 if is_head else 0.92

        jitter = (_vnoise(wx, wy, wz, 0.42, 0.42, 0.75, 89) - 0.5) * 0.42
        by = _mantle_border_y(wz) + jitter

        if part == "barrel_side" and wy < by:
            return dark_fur(wx, wy, wz, "body_dark", face, bone, 0.02)

        if part == "tail_frost":
            t_fade = max(0.0, min(1.0, (wz - 8.4) / 2.2))
            hair = _vnoise(wx, wy, wz, 0.38, 0.38, 1.65, 61)
            if hair < t_fade * 0.68:
                return dark_fur(wx, wy, wz, "tail_dark", face, bone, 0.04)
            return shade(p["saddle"][3] if hair > 0.65 else p["saddle"][1], 0.95)

        h1 = _vnoise(wx, wy, wz, cx, cy, cz, 11)
        h2 = _vnoise(wx, wy, wz, cx * 2.1, cy * 1.9, cz * 2.2, 29)
        streak = _vnoise(wx, wy, wz, cx * 0.72, cy * 0.72, cz * 2.8, 47)

        # 1. Iconic gleaming bright lateral border stripe sweeping seamlessly neck -> shoulder -> flank -> rump
        dist_above = wy - by
        min_stripe_x = 1.75 if bone == "neck" else (1.55 if bone == "head" else 2.30)
        if 0.0 <= dist_above < p["stripe_width"] and abs(wx) > min_stripe_x:
            sv = h1 * 0.55 + streak * 0.45
            st = p["stripe"]
            col = st[0] if sv < 0.28 else (st[1] if sv < 0.68 else st[2])
            return shade(col, 1.0 + (_vnoise(wx, wy, wz, 0.35, 0.35, 0.55, 73) - 0.5) * 0.05)

        # 2. Snowy forehead crown feathering organically back across the neck
        brow_t = max(0.0, min(1.0, (-5.8 - wz) / 5.4))
        if brow_t + (streak - 0.5) * 0.45 + (h1 - 0.5) * 0.25 > 0.66:
            bv = h1 * 0.55 + h2 * 0.45
            br = p["brow"]
            col = br[0] if bv < 0.25 else (br[1] if bv < 0.66 else br[2])
            return shade(col, 1.0 + (_vnoise(wx, wy, wz, 0.32, 0.32, 0.42, 73) - 0.5) * 0.05)

        # 3. Grizzled salt-and-pepper dorsal saddle
        g_hair = _vnoise(wx, wy, wz, 0.42, 0.42, 1.25, 173)
        v = h1 * 0.45 + h2 * 0.25 + streak * 0.30 + brow_t * 0.22
        v -= max(0.0, 1.0 - abs(wx) / 3.4) * p["grizzle_mix"] * (1.0 - brow_t * 0.65)
        if g_hair < p["grizzle_mix"] * 0.75 * (1.0 - brow_t * 0.7) and abs(wx) < 2.6:
            v -= 0.24
        sd = p["saddle"]
        col = sd[0] if v < 0.22 else (sd[1] if v < 0.44 else (sd[2] if v < 0.68 else (sd[3] if v < 0.86 else sd[4])))
        micro = (_vnoise(wx, wy, wz, cx * 0.5, cy * 0.5, cz * 0.5, 73) - 0.5) * 0.06
        return shade(col, 1.0 + micro)

    def colour(box, face, wx, wy, wz):
        part = box.get("_part", "body_dark")
        bone = box.get("_bone", "")

        if part == "eye_glint":
            return (252, 253, 255)
        if part == "eye_dark":
            if face == "north" and wy < 6.56 and abs(wx) > 1.38:
                return (36, 25, 21)
            if face == "up":
                return (22, 20, 24)
            return (11, 10, 13)
        if part == "eye_socket":
            return (13, 11, 14)

        if part == "nostril_pit":
            return (7, 6, 8)
        if part == "nose_pad":
            n = _vnoise(wx, wy, wz, 0.28, 0.28, 0.28, 211)
            if face == "up":
                return (40, 37, 42) if n > 0.48 else (30, 27, 32)
            if face == "north":
                return (28, 25, 29) if n > 0.65 else (19, 17, 20)
            return (23, 21, 24)

        if part == "ear_inner":
            return (22, 16, 18)
        if part == "ear_dark":
            return _face_shade(dark_fur(wx, wy, wz, "ear_dark", face, bone, -0.06), face)

        if part == "mouth_throat":
            return (68, 24, 28)
        if part == "mouth_palate":
            return shade((156, 66, 72), 1.0 + math.sin(wz * 8.5) * 0.08)
        if part == "mouth_floor":
            return (142, 58, 64)
        if part == "tongue_pink":
            return shade((194, 96, 102), 0.86 if abs(wx) < 0.08 else 1.04)
        if part == "tooth_ivory":
            return shade((234, 220, 188), 1.02 if face in ("north", "east", "west") else 0.94)
        if part == "tooth_tip":
            return (250, 244, 224)

        if part in ("claw_base", "claw_tip"):
            is_hind = bone.startswith("leg_h")
            is_tip = (part == "claw_tip")
            t_tip = max(0.0, min(1.0, ((0.50 - wy) / 0.42) if is_tip else ((0.78 - wy) / 0.50)))
            grain = (_vnoise(wx, wy, wz, 0.22, 0.36, 0.36, 307) - 0.5) * 0.10
            col = mix(p["claw_mid"], p["claw_tip"], t_tip) if is_tip else mix(p["claw_root"], p["claw_mid"], t_tip * 0.90)
            if is_hind:
                col = shade(col, p["hind_claw_mul"])
            if face == "up":
                col = shade(col, 1.10)
            elif face == "down":
                col = shade(col, 0.72)
            elif face in ("east", "west"):
                col = shade(col, 0.90)
            return shade(col, 1.0 + grain)

        if part == "paw_pad":
            return (40, 35, 36) if _vnoise(wx, wy, wz, 0.40, 0.40, 0.40, 331) > 0.5 else (30, 26, 27)

        if part in ("mantle_top", "mantle_mid", "mantle_side", "barrel_side", "tail_frost"):
            return _face_shade(mantle_fur(wx, wy, wz, part, face, bone), face)

        return _face_shade(dark_fur(wx, wy, wz, part, face, bone, 0.0), face)

    return colour


def build_model(variant="cape"):
    raw_bones = build_bones()
    clashes = face_clashes(raw_bones)
    bones, rows, w, h = paint_faces(raw_bones, TEXELS, make_painter(variant), world_coords=True)
    return {"bones": bones, "tex_w": w, "tex_h": h, "rows": rows, "clashes": clashes, "variant": variant}


if __name__ == "__main__":
    v = sys.argv[1] if len(sys.argv) > 1 and sys.argv[1] in VARIANTS else "cape"
    m = build_model(v)
    boxes = sum(len(b["cubes"]) for b in m["bones"])
    print(f"Honey Badger ({v}): {len(m['bones'])} bones, {boxes}/250 boxes, "
          f"tex={m['tex_w']}x{m['tex_h']}, face_clashes={len(m['clashes'])}")
