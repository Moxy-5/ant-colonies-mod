"""African Honey Badger / Ratel (Mellivora capensis) — Stage 3.2 Sleek Narrow Snout & Full Sculpt.

Clean-slate rebuild (antcolonies:honey_badger, savanna, 'upright_four_legs' family):
  - Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 block)
  - Total length (nose to tail tip):  28.73 px (1.796 blocks) [Z = -13.80 .. +14.93]
  - Peak back height:                 10.12 px (0.633 blocks) [Y =   0.000 .. +10.12] -> L/H = 2.84
  - Max width (shoulder mantle):       8.00 px (0.500 blocks) [X =  -4.00 ..  +4.00] -> W/H = 0.79
  - Precision Narrow Mustelid Head & Snout (67 boxes):
      * Sleek 1.60 px-wide narrow snout (+/-0.80, 0.84 px upper height, 1.50 px closed muzzle)
      * Crisp cheek-to-snout bevel stopping cleanly at Z = -11.95 so the projecting snout stays narrow
      * Tall rounded silver forehead hood wrapping down behind outer eye corners, crisp V-scowl brows,
        deep 4-walled sockets (eyes at X = +/-1.40), carved 3D nostrils, and 100%-sealed snarl mouth
  - Stage 3 Body, Tail, Limbs & Claws (141 boxes):
      * Sleek mustelid torso with loose-skin flank folds & subtle 3D staggered shaggy mantle hem
      * Feathered layered 3-bone bottle-brush tail (flush silver waterfall cascade + staggered
        angled dark bristle plumes + 3-tuft feathered tip)
      * Muscular digging limbs (shoulder deltoids, shaggy elbow triceps tufts, muscular haunch
        swells, rear hock feathering)
      * Broad semi-plantigrade paws with 4 sculpted toe knuckles, 2-segment curved bone-ivory
        digging claws on forepaws (~40mm ratel rakes) & shorter traction claws on hind paws
  - 28 bones, 208/250 boxes, 0 face clashes, minY = 0.000 exact.
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, shade, paint_faces, face_clashes  # noqa: E402

MODEL_SCALE = 1.00
TEXELS      = 4.0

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
    """Build Precision Sleek Narrow Mustelid Head + Neck (67 boxes, 0 clashes)."""
    neck_piv = [0.0, 6.75, -6.30]
    neck_cubes = [
        _box(-2.80, 2.80, 5.08, 7.62, -8.85, -5.85, "body_dark"),
        _box(-2.30, 2.30, 4.88, 5.88, -8.55, -5.85, "belly_dark", [-7.0, 0.0, 0.0], [0.0, 5.38, -7.15]),
        _box(-3.02, 3.02, 7.16, 8.32, -8.80, -5.95, "mantle_side", [9.5, 0.0, 0.0], [0.0, 8.32, -6.20]),
        _box(-2.52, 2.52, 8.12, 9.06, -8.75, -6.00, "mantle_mid",  [9.5, 0.0, 0.0], [0.0, 9.06, -6.20]),
        _box(-1.80, 1.80, 8.86, 9.64, -8.70, -6.05, "mantle_mid",  [9.0, 0.0, 0.0], [0.0, 9.64, -6.20]),
        _box(-1.02, 1.02, 9.42, 9.98, -8.65, -6.10, "mantle_top",  [8.5, 0.0, 0.0], [0.0, 9.98, -6.20]),
    ]

    head_piv = [0.0, 6.65, -8.40]
    head_cubes = [
        _box(-2.28, 2.28, 5.02, 7.98, -10.54, -7.98, "face_dark"),
        _box(-1.90, 1.90, 5.06, 6.62, -11.38, -10.22, "face_dark"),
        _box(-0.88, 0.88, 6.84, 8.12, -11.68, -10.28, "brow_dark", [16.0, 0.0, 0.0], [0.0, 7.48, -10.98]),

        _box(-2.34, 2.34, 7.82, 8.64, -10.68, -8.00, "mantle_side", [9.0, 0.0, 0.0], [0.0, 8.24, -9.35]),
        _box(-1.92, 1.92, 8.52, 9.30, -10.62, -8.00, "mantle_mid",  [9.0, 0.0, 0.0], [0.0, 8.90, -9.35]),
        _box(-1.26, 1.26, 9.12, 9.72, -10.52, -8.00, "mantle_top",  [8.5, 0.0, 0.0], [0.0, 9.42, -9.35]),
        _box(-2.12, 2.12, 7.96, 8.70, -11.54, -10.12, "mantle_side", [24.0, 0.0, 0.0], [0.0, 8.34, -10.42]),
        _box(-1.68, 1.68, 8.54, 9.22, -11.34, -10.02, "mantle_mid",  [25.0, 0.0, 0.0], [0.0, 8.88, -10.32]),
        _box(-1.08, 1.08, 9.02, 9.58, -11.04, -9.92,  "mantle_top",  [23.0, 0.0, 0.0], [0.0, 9.30, -10.22]),

        # Precision sleek narrow mustelid snout (+/-0.80 = 1.60 px wide, 0.84 px upper height)
        _box(-0.82, 0.82, 6.46, 7.18, -12.50, -10.98, "snout_top", [18.5, 0.0, 0.0], [0.0, 6.82, -11.74]),
        _box(-0.78, 0.78, 6.18, 6.64, -13.64, -11.88, "snout_top", [ 5.0, 0.0, 0.0], [0.0, 6.42, -12.76]),
        _box(-0.80, 0.80, 5.68, 6.48, -13.62, -11.12, "snout_dark"),
        _box(-0.72, 0.72, 5.64, 5.86, -13.70, -13.22, "lip_dark"),

        # Compact 3D nose tip & carved nostrils (+/-0.76 = 1.52 px wide)
        _box(-0.76, 0.76, 6.18, 6.54, -13.78, -13.34, "nose_pad"),
        _box(-0.15, 0.15, 5.76, 6.22, -13.80, -13.36, "nose_pad"),

        # Sealed snarl mouth cavity & upper incisors
        _box(-0.56, 0.56, 5.70, 5.96, -13.14, -10.94, "mouth_palate"),
        _box(-0.54, 0.54, 5.34, 6.04, -11.16, -10.46, "mouth_throat"),
        _box(-0.32, 0.32, 5.56, 5.76, -13.26, -13.06, "tooth_ivory"),
    ]

    brow_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        head_cubes.append(_box(
            s * 1.76, s * 2.30, 7.46, 8.42, -10.95, -8.10, "mantle_side",
            [11.0, 0.0, s * 17.0], [s * 2.04, 7.94, -9.52],
        ))
        head_cubes.append(_box(
            s * 1.88, s * 2.28, 6.42, 7.96, -11.24, -10.08, "face_dark",
            [0.0, s * 13.0, 0.0], [s * 2.10, 7.18, -10.48],
        ))
        head_cubes.append(_box(s * 0.88, s * 1.90, 6.62, 7.44, -11.22, -10.42, "eye_socket"))
        head_cubes.append(_box(
            s * 1.06, s * 1.76, 6.72, 7.34, -11.44, -10.86, "eye_dark",
            [0.0, s * -14.0, 0.0], [s * 1.40, 7.02, -11.14],
        ))
        head_cubes.append(_box(
            s * 1.28, s * 1.54, 6.98, 7.22, -11.49, -11.26, "eye_glint",
            [0.0, s * -14.0, 0.0], [s * 1.40, 7.02, -11.14],
        ))
        brow_piv = [s * 1.44, 7.62, -11.08]
        brow_bones.append({
            "name": f"brow_{tag}",
            "parent": "head",
            "pivot": brow_piv,
            "cubes": [
                _box(s * 0.74, s * 2.16, 7.36, 7.96, -11.64, -10.26, "brow_dark", [11.0, s * -10.0, s * -11.0], brow_piv),
            ],
        })
        # Crisp cheek-to-snout bevel stopping cleanly at Z ~= -11.90
        head_cubes.append(_box(
            s * 1.12, s * 1.96, 5.10, 6.56, -12.16, -10.42, "snout_side",
            [0.0, s * 34.0, 0.0], [s * 1.96, 5.84, -10.42],
        ))
        head_cubes.append(_box(s * 0.50, s * 0.74, 5.82, 6.22, -13.76, -13.38, "nose_pad"))
        head_cubes.append(_box(s * 0.17, s * 0.48, 5.86, 6.16, -13.66, -13.32, "nostril_pit"))
        head_cubes.append(_box(s * 0.50, s * 0.64, 5.38, 5.88, -12.00, -10.72, "mouth_throat"))

        fx, fz = s * 0.47, -13.02
        head_cubes.append(_box(fx - 0.11, fx + 0.11, 5.40, 5.78, fz - 0.11, fz + 0.11, "tooth_ivory", [-5.0, 0.0, s * 4.0], [fx, 5.72, fz]))
        head_cubes.append(_box(fx - 0.07, fx + 0.07, 5.14, 5.44, fz - 0.07, fz + 0.07, "tooth_tip", [-11.0, 0.0, s * 6.0], [fx, 5.42, fz]))
        head_cubes.append(_box(s * 0.42, s * 0.54, 5.52, 5.74, -12.64, -11.48, "tooth_ivory"))

    jaw_piv = [0.0, 5.56, -10.78]
    jaw_cubes = [
        _box(-0.70, 0.70, 5.04, 5.66, -13.32, -10.14, "jaw_dark"),
        _box(-1.46, 1.46, 4.98, 5.74, -11.34, -9.36, "jaw_dark"),
        _box(-0.60, 0.60, 4.94, 5.20, -13.02, -10.30, "belly_dark", [-3.0, 0.0, 0.0], [0.0, 5.06, -11.65]),
        _box(-0.52, 0.52, 5.44, 5.64, -13.08, -10.78, "mouth_floor"),
        _box(-0.31, 0.31, 5.54, 5.88, -13.16, -12.96, "tooth_ivory"),
    ]
    for s in (1, -1):
        lx, lz = s * 0.43, -12.96
        jaw_cubes.append(_box(lx - 0.10, lx + 0.10, 5.58, 5.98, lz - 0.10, lz + 0.10, "tooth_ivory", [10.0, 0.0, s * -5.0], [lx, 5.64, lz]))
        jaw_cubes.append(_box(lx - 0.06, lx + 0.06, 5.92, 6.18, lz - 0.06, lz + 0.06, "tooth_tip", [15.0, 0.0, s * -7.0], [lx, 5.94, lz]))
        jaw_cubes.append(_box(s * 0.38, s * 0.50, 5.56, 5.78, -12.56, -11.42, "tooth_ivory"))

    tongue_piv = [0.0, 5.60, -10.95]
    tongue_cubes = [
        _box(-0.40, 0.40, 5.50, 5.68, -12.46, -10.86, "tongue_pink"),
        _box(-0.30, 0.30, 5.52, 5.66, -12.90, -12.30, "tongue_pink", [8.0, 0.0, 0.0], [0.0, 5.60, -12.34]),
    ]

    ear_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        ep = [s * 2.26, 6.86, -9.02]
        ear_bones.append({
            "name": f"ear_{tag}",
            "parent": "head",
            "pivot": ep,
            "cubes": [
                _box(s * 2.20, s * 2.52, 6.38, 7.40, -9.40, -8.60, "ear_dark", [0.0, s * -14.0, 0.0], ep),
                _box(s * 2.32, s * 2.54, 6.54, 7.20, -9.42, -8.96, "ear_inner", [0.0, s * -14.0, 0.0], ep),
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


def _build_sculpted_paw(cx, z_front, z_back, width, height, is_front):
    """Broad semi-plantigrade badger paw flush on Y = 0.000 with 4 sculpted toes & curved ivory claws."""
    hw = width * 0.5
    cubes = [
        _box(cx - hw * 0.86, cx + hw * 0.86, 0.00, 0.30, z_front + 0.22, z_back - 0.14, "paw_pad"),
        _box(cx - hw, cx + hw, 0.24, height, z_front + 0.04, z_back, "paw_dark"),
        _box(cx - hw * 0.88, cx + hw * 0.88, height * 0.56, height + 0.34, z_front + 0.56, z_back + 0.08, "paw_dark",
             [15.0, 0.0, 0.0], [cx, height * 0.82, (z_front + z_back) * 0.5]),
    ]

    toe_specs = (
        (-0.68, 0.92,  4.5),
        (-0.23, 1.06,  1.4),
        ( 0.23, 1.06, -1.4),
        ( 0.68, 0.92, -4.5),
    )
    toe_hw = (width / 4.0) * 0.42
    claw_scale = 1.0 if is_front else 0.56

    for frac, l_mul, fan_y in toe_specs:
        tx = cx + frac * (hw * 0.96)
        cubes.append(_box(
            tx - toe_hw, tx + toe_hw, 0.22, height * 0.96, z_front - 0.24, z_front + 0.42, "paw_toe",
            [6.0, fan_y, 0.0], [tx, height * 0.56, z_front + 0.08],
        ))

        r1 = 0.72 * claw_scale * l_mul
        cw1 = 0.135 if is_front else 0.115
        ch1 = 0.34 if is_front else 0.26
        root_y = (height * 0.72) if is_front else (height * 0.58)
        root_z = z_front - 0.14
        cubes.append(_box(
            tx - cw1, tx + cw1, root_y - ch1 * 0.42, root_y + ch1 * 0.52, root_z - r1, root_z + 0.18, "claw_base",
            [34.0, fan_y, 0.0], [tx, root_y, root_z],
        ))

        a1 = math.radians(34.0)
        mid_z = root_z - math.cos(a1) * (r1 * 0.86)
        mid_y = max(0.34, root_y - math.sin(a1) * (r1 * 0.86))
        a2 = math.radians(60.0)
        max_r2 = max(0.24, (mid_y - 0.12) / math.sin(a2))
        r2 = min(0.62 * claw_scale * l_mul, max_r2)
        cw2 = cw1 * 0.58
        ch2 = ch1 * 0.60
        cubes.append(_box(
            tx - cw2, tx + cw2, mid_y - ch2 * 0.44, mid_y + ch2 * 0.44, mid_z - r2, mid_z + 0.14, "claw_tip",
            [60.0, fan_y, 0.0], [tx, mid_y, mid_z],
        ))

    return cubes


def build_bones():
    """Build the full 28-bone Stage 3.2 Honey Badger model (208/250 boxes, 0 clashes)."""
    # A. WAIST / MID-TORSO
    waist_cubes = [
        _box(-3.44, 3.44, 4.54, 7.02, -2.55, 3.85, "body_dark"),
        _box(-2.82, 2.82, 4.08, 4.74, -2.35, 3.55, "belly_dark", [3.0, 0.0, 0.0], [0.0, 4.40, 0.60]),
        _box(-2.42, 2.42, 4.30, 5.10, 1.40, 3.95, "belly_dark", [10.0, 0.0, 0.0], [0.0, 4.70, 2.70]),
        _box(-3.76, 3.76, 6.18, 7.84, -2.65, 3.92, "mantle_side", [-1.4, 0.0, 0.0], [0.0, 7.01, 0.60]),
        _box(-3.20, 3.20, 7.70, 8.78, -2.60, 3.88, "mantle_mid",  [-1.4, 0.0, 0.0], [0.0, 8.24, 0.60]),
        _box(-2.26, 2.26, 8.64, 9.46, -2.55, 3.84, "mantle_mid",  [-1.4, 0.0, 0.0], [0.0, 9.05, 0.60]),
        _box(-1.22, 1.22, 9.34, 9.92, -2.50, 3.80, "mantle_top",  [-1.4, 0.0, 0.0], [0.0, 9.63, 0.60]),
    ]
    for s in (1, -1):
        for zc, y0, y1, lz, rx in (
            (-1.70, 6.08, 7.06, 1.72,  3.0),
            (-0.08, 5.84, 6.88, 1.88,  1.5),
            ( 1.62, 5.96, 6.96, 1.80, -1.5),
            ( 3.15, 6.18, 7.14, 1.56, -3.5),
        ):
            waist_cubes.append(_box(
                s * 3.34, s * 3.88, y0, y1, zc - lz * 0.5, zc + lz * 0.5, "mantle_hem",
                [rx, 0.0, s * 4.0], [s * 3.63, (y0 + y1) * 0.5, zc],
            ))
        waist_cubes.append(_box(
            s * 3.10, s * 3.56, 4.72, 5.75, -2.45, -0.45, "flank_fold",
            [-6.0, 0.0, s * 5.0], [s * 3.38, 5.22, -1.45],
        ))

    # B. CHEST & DIGGING SHOULDERS
    chest_cubes = [
        _box(-3.58, 3.58, 4.38, 7.20, -6.25, -1.85, "body_dark"),
        _box(-2.96, 2.96, 3.98, 4.64, -5.85, -1.95, "belly_dark"),
        _box(-2.82, 2.82, 4.62, 6.90, -7.15, -5.30, "body_dark", [-13.0, 0.0, 0.0], [0.0, 5.74, -6.20]),
        _box(-3.88, 3.88, 6.38, 8.00, -4.95, -1.80, "mantle_side", [-1.0, 0.0, 0.0], [0.0, 7.19, -3.40]),
        _box(-3.32, 3.32, 7.86, 8.96, -4.90, -1.85, "mantle_mid",  [-1.0, 0.0, 0.0], [0.0, 8.41, -3.40]),
        _box(-2.36, 2.36, 8.82, 9.66, -4.85, -1.90, "mantle_mid",  [-1.0, 0.0, 0.0], [0.0, 9.24, -3.40]),
        _box(-1.26, 1.26, 9.52, 10.10, -4.80, -1.95, "mantle_top", [-1.0, 0.0, 0.0], [0.0, 9.81, -3.40]),
        _box(-3.66, 3.66, 6.64, 8.00, -7.05, -4.45, "mantle_side", [8.0, 0.0, 0.0], [0.0, 8.00, -4.65]),
        _box(-3.12, 3.12, 7.84, 8.94, -7.00, -4.50, "mantle_mid",  [8.0, 0.0, 0.0], [0.0, 8.94, -4.65]),
        _box(-2.22, 2.22, 8.78, 9.64, -6.95, -4.55, "mantle_mid",  [8.0, 0.0, 0.0], [0.0, 9.64, -4.65]),
        _box(-1.18, 1.18, 9.48, 10.06, -6.90, -4.60, "mantle_top", [7.5, 0.0, 0.0], [0.0, 10.06, -4.65]),
    ]
    for s in (1, -1):
        chest_cubes.append(_box(
            s * 3.42, s * 3.96, 6.22, 7.20, -4.45, -2.35, "mantle_hem",
            [5.0, 0.0, s * 4.0], [s * 3.70, 6.72, -3.40],
        ))
        chest_cubes.append(_box(
            s * 3.18, s * 3.72, 6.62, 7.52, -6.45, -4.35, "mantle_hem",
            [9.0, 0.0, s * 4.0], [s * 3.46, 7.06, -5.40],
        ))

    # C. HIPS & SMOOTH SLOPING CROUP
    hips_cubes = [
        _box(-3.42, 3.42, 4.62, 7.08, 3.15, 7.80, "body_dark"),
        _box(-2.78, 2.78, 4.38, 5.08, 3.20, 7.00, "belly_dark", [7.0, 0.0, 0.0], [0.0, 4.72, 5.10]),
        _box(-2.76, 2.76, 4.82, 6.95, 6.85, 8.75, "body_dark", [-18.0, 0.0, 0.0], [0.0, 5.90, 7.75]),
        _box(-3.68, 3.68, 6.26, 7.86, 3.10, 6.05, "mantle_side", [-6.0, 0.0, 0.0], [0.0, 7.06, 4.55]),
        _box(-3.12, 3.12, 7.72, 8.78, 3.15, 6.00, "mantle_mid",  [-6.0, 0.0, 0.0], [0.0, 8.25, 4.55]),
        _box(-2.18, 2.18, 8.62, 9.42, 3.20, 5.95, "mantle_mid",  [-6.0, 0.0, 0.0], [0.0, 9.02, 4.55]),
        _box(-1.18, 1.18, 9.28, 9.84, 3.25, 5.90, "mantle_top",  [-5.5, 0.0, 0.0], [0.0, 9.56, 4.55]),
        _box(-3.30, 3.30, 6.26, 7.68, 5.50, 8.85, "mantle_side", [-24.0, 0.0, 0.0], [0.0, 7.68, 5.75]),
        _box(-2.74, 2.74, 7.46, 8.56, 5.50, 8.70, "mantle_mid",  [-24.0, 0.0, 0.0], [0.0, 8.56, 5.75]),
        _box(-1.88, 1.88, 8.34, 9.16, 5.50, 8.50, "mantle_mid",  [-24.0, 0.0, 0.0], [0.0, 9.16, 5.75]),
        _box(-1.02, 1.02, 8.98, 9.54, 5.50, 8.25, "mantle_top",  [-23.0, 0.0, 0.0], [0.0, 9.54, 5.75]),
    ]
    for s in (1, -1):
        hips_cubes.append(_box(
            s * 3.24, s * 3.78, 6.24, 7.22, 3.85, 6.05, "mantle_hem",
            [-7.0, 0.0, s * 4.0], [s * 3.52, 6.74, 4.95],
        ))
        hips_cubes.append(_box(
            s * 2.56, s * 3.22, 5.98, 6.96, 5.85, 8.05, "mantle_hem",
            [-23.0, 0.0, s * 5.0], [s * 2.90, 6.46, 6.95],
        ))

    # D. FEATHERED LAYERED 3-BONE BOTTLE-BRUSH TAIL
    t1_piv = [0.0, 6.26, 8.25]
    t2_piv = [0.0, 5.06, 10.35]
    t3_piv = [0.0, 3.84, 12.25]

    tail_1_cubes = [
        _box(-2.12, 2.12, 4.55, 6.98, 7.00, 10.78, "tail_dark",   [-26.0, 0.0, 0.0], t1_piv),
        _box(-2.16, 2.16, 6.24, 7.42, 6.95, 10.65, "mantle_side", [-26.0, 0.0, 0.0], t1_piv),
        _box(-1.60, 1.60, 7.18, 7.86, 7.05, 10.50, "mantle_mid",  [-26.0, 0.0, 0.0], t1_piv),
        _box(-0.94, 0.94, 7.68, 8.12, 7.20, 10.30, "mantle_top",  [-26.0, 0.0, 0.0], t1_piv),
        _box(-1.74, 1.74, 3.82, 5.18, 7.65, 10.70, "tail_plume",  [-35.0, 0.0, 0.0], [0.0, 4.95, 8.85]),
    ]
    tail_2_cubes = [
        _box(-1.74, 1.74, 3.60, 5.84, 9.80, 12.75, "tail_dark",   [-29.0, 0.0, 0.0], t2_piv),
        _box(-1.42, 1.42, 5.48, 6.22, 9.65, 12.08, "mantle_side", [-29.0, 0.0, 0.0], t2_piv),
        _box(-0.86, 0.86, 6.00, 6.46, 9.75, 11.72, "mantle_top",  [-29.0, 0.0, 0.0], t2_piv),
        _box(-1.48, 1.48, 2.92, 4.34, 9.90, 12.45, "tail_plume",  [-36.0, 0.0, 0.0], [0.0, 3.98, 10.85]),
        _box(-1.18, 1.18, 2.60, 3.88, 10.90, 13.05, "tail_plume", [-38.0, 0.0, 0.0], [0.0, 3.42, 11.75]),
    ]
    tail_3_cubes = [
        _box(-1.26, 1.26, 2.86, 4.70, 11.85, 13.95, "tail_dark",  [-27.0, 0.0, 0.0], t3_piv),
        _box(-0.90, 0.90, 3.66, 4.58, 12.60, 14.52, "tail_dark",  [-25.0, 0.0, 0.0], [0.0, 4.12, 13.20]),
        _box(-0.76, 0.76, 2.98, 3.96, 12.92, 14.88, "tail_plume", [-28.0, 0.0, 0.0], [0.0, 3.50, 13.50]),
        _box(-0.98, 0.98, 2.26, 3.36, 12.10, 14.22, "tail_plume", [-35.0, 0.0, 0.0], [0.0, 2.84, 12.90]),
    ]

    # E. MUSCULAR DIGGING LIMBS + SCULPTED PAWS & CURVED CLAWS
    leg_bones = []
    for s, tag in ((1, "fl"), (-1, "fr")):
        cx, dz = s * 2.38, 0.30
        sh_piv  = [cx, 6.18, -3.72 + dz]
        elb_piv = [cx, 3.28, -3.56 + dz]
        wr_piv  = [cx, 1.15, -3.88 + dz]
        u_cubes = [
            _box(cx - 1.18, cx + 1.18, 3.06, 6.68, -5.04 + dz, -2.38 + dz, "leg_dark", [-4.0, 0.0, s * 3.5], sh_piv),
            _box(cx + s * 0.25, cx + s * 1.32, 4.25, 6.50, -4.85 + dz, -2.62 + dz, "leg_muscle", [-3.0, 0.0, s * 4.5], sh_piv),
            _box(cx - 0.92, cx + 0.92, 3.02, 4.58, -3.00 + dz, -1.96 + dz, "leg_tuft", [-16.0, 0.0, s * 2.5], elb_piv),
        ]
        l_cubes = [
            _box(cx - 1.08, cx + 1.08, 1.02, 3.52, -4.82 + dz, -2.72 + dz, "leg_dark", [2.5, 0.0, s * -3.0], wr_piv),
            _box(cx - 0.86, cx + 0.86, 1.24, 3.22, -4.98 + dz, -3.15 + dz, "leg_muscle", [3.5, 0.0, s * -2.5], wr_piv),
        ]
        p_cubes = _build_sculpted_paw(cx, -5.82 + dz, -3.00 + dz, 2.34, 1.14, True)
        leg_bones.extend([
            {"name": f"leg_{tag}_upper", "parent": "chest",            "pivot": sh_piv,  "cubes": u_cubes},
            {"name": f"leg_{tag}_lower", "parent": f"leg_{tag}_upper", "pivot": elb_piv, "cubes": l_cubes},
            {"name": f"leg_{tag}_paw",   "parent": f"leg_{tag}_lower", "pivot": wr_piv,  "cubes": p_cubes},
        ])

    for s, tag in ((1, "hl"), (-1, "hr")):
        cx = s * 2.34
        hip_piv, hock_piv, ank_piv = [cx, 6.18, 5.65], [cx, 3.15, 6.72], [cx, 1.10, 5.80]
        u_cubes = [
            _box(cx - 1.18, cx + 1.18, 2.98, 6.68, 3.98, 7.36, "leg_dark", [-12.0, 0.0, s * 3.0], hip_piv),
            _box(cx + s * 0.24, cx + s * 1.28, 4.10, 6.45, 4.35, 7.05, "leg_muscle", [-10.0, 0.0, s * 4.0], hip_piv),
            _box(cx - 0.90, cx + 0.90, 2.86, 4.45, 6.48, 7.56, "leg_tuft", [12.0, 0.0, 0.0], hock_piv),
        ]
        l_cubes = [
            _box(cx - 1.00, cx + 1.00, 0.98, 3.55, 5.15, 7.18, "leg_dark", [14.0, 0.0, s * -2.0], ank_piv),
            _box(cx - 0.78, cx + 0.78, 1.50, 3.32, 6.20, 7.35, "leg_tuft", [16.0, 0.0, 0.0], hock_piv),
        ]
        p_cubes = _build_sculpted_paw(cx, 4.28, 6.84, 2.20, 1.08, False)
        leg_bones.extend([
            {"name": f"leg_{tag}_upper", "parent": "hips",             "pivot": hip_piv,  "cubes": u_cubes},
            {"name": f"leg_{tag}_lower", "parent": f"leg_{tag}_upper", "pivot": hock_piv, "cubes": l_cubes},
            {"name": f"leg_{tag}_paw",   "parent": f"leg_{tag}_lower", "pivot": ank_piv,  "cubes": p_cubes},
        ])

    return [
        {"name": "root",   "pivot": [0.0, 0.0, 0.0],  "cubes": []},
        {"name": "body",   "parent": "root",   "pivot": [0.0, 6.8, 0.6],  "cubes": []},
        {"name": "waist",  "parent": "body",   "pivot": [0.0, 6.8, 0.6],  "cubes": waist_cubes},
        {"name": "chest",  "parent": "waist",  "pivot": [0.0, 6.8, -2.3], "cubes": chest_cubes},
        *build_head_and_neck(),
        {"name": "hips",   "parent": "waist",  "pivot": [0.0, 6.8, 3.6],  "cubes": hips_cubes},
        {"name": "tail_1", "parent": "hips",   "pivot": t1_piv,           "cubes": tail_1_cubes},
        {"name": "tail_2", "parent": "tail_1", "pivot": t2_piv,           "cubes": tail_2_cubes},
        {"name": "tail_3", "parent": "tail_2", "pivot": t3_piv,           "cubes": tail_3_cubes},
        *leg_bones,
    ]


SCULPT_COLORS = {
    "body_dark":    (48, 46, 50),
    "belly_dark":   (38, 37, 40),
    "flank_fold":   (42, 40, 44),
    "leg_dark":     (45, 43, 47),
    "leg_muscle":   (50, 48, 52),
    "leg_tuft":     (39, 37, 41),
    "paw_dark":     (40, 38, 42),
    "paw_toe":      (36, 34, 38),
    "paw_pad":      (48, 42, 40),
    "tail_dark":    (44, 42, 46),
    "tail_plume":   (36, 35, 39),
    "face_dark":    (52, 50, 54),
    "brow_dark":    (40, 39, 43),
    "snout_top":    (58, 56, 60),
    "snout_side":   (54, 52, 56),
    "snout_dark":   (50, 48, 52),
    "lip_dark":     (44, 42, 46),
    "nose_pad":     (34, 33, 36),
    "nostril_pit":  (10, 10, 12),
    "jaw_dark":     (46, 44, 48),
    "ear_dark":     (38, 37, 40),
    "ear_inner":    (20, 19, 22),
    "eye_socket":   (14, 14, 17),
    "eye_dark":     (12, 12, 15),
    "eye_glint":    (252, 253, 255),
    "mantle_hem":   (216, 208, 196),
    "mantle_side":  (208, 200, 188),
    "mantle_mid":   (196, 188, 176),
    "mantle_top":   (184, 176, 165),
    "claw_base":    (204, 182, 146),
    "claw_tip":     (238, 222, 192),
    "mouth_palate": (164, 72, 78),
    "mouth_floor":  (152, 66, 72),
    "mouth_throat": (68, 24, 28),
    "tongue_pink":  (196, 94, 100),
    "tooth_ivory":  (238, 226, 196),
    "tooth_tip":    (250, 244, 226),
}


def make_painter():
    def colour(box, face, wx, wy, wz):
        part = box.get("_part", "body_dark")
        base = SCULPT_COLORS.get(part, (140, 140, 140))
        if part == "eye_glint":
            return base
        fm = {"up": 1.07, "down": 0.82, "north": 1.00, "south": 0.94, "east": 0.95, "west": 0.95}.get(face, 1.0)
        return shade(base, fm)
    return colour


def build_model():
    raw_bones = build_bones()
    clashes = face_clashes(raw_bones)
    bones, rows, w, h = paint_faces(raw_bones, TEXELS, make_painter(), world_coords=True)
    return {"bones": bones, "tex_w": w, "tex_h": h, "rows": rows, "clashes": clashes}


if __name__ == "__main__":
    m = build_model()
    boxes = sum(len(b["cubes"]) for b in m["bones"])
    print(f"Honey Badger Stage 3 Sculpt: {len(m['bones'])} bones, {boxes}/250 boxes, "
          f"tex={m['tex_w']}x{m['tex_h']}, face_clashes={len(m['clashes'])}")
