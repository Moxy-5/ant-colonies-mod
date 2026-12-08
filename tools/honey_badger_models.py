"""African Honey Badger / Ratel (Mellivora capensis) — Option 1 Hybrid Sculpted Voxel-Wedge Head + Sleek Body.

Clean-slate rebuild (antcolonies:honey_badger, savanna, 'upright_four_legs' family):
  - Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 block)
  - Total length (nose to tail tip):  29.00 px (1.813 blocks) [Z = -14.38 .. +14.62]
  - Peak back height:                 10.10 px (0.632 blocks) [Y =   0.000 .. +10.10] -> L/H = 2.87
  - Max width (shoulder mantle):       7.96 px (0.497 blocks) [X =  -3.98 ..  +3.98] -> W/H = 0.788
  - Option 1 Hybrid Sculpted Voxel-Wedge Head:
      * Curved stepped silver forehead dome sitting flush above dark V-scowl brows (zero visor brim!)
      * True 4-walled deep carved eye sockets with upper-front white glints
      * Continuous ~17 deg sloped nasal bridge + seamless inward-tapered cheek-to-snout walls
      * 3D sculpted nose pad with recessed dark nostrils & central philtrum ridge
      * 100% sealed muscular lower jaw opening cleanly to reveal curved ivory canines,
        lower incisors, rosy vaulted palate, and 2-segment tongue
  - 28 bones, 131 total boxes (68 head/neck), 0 face clashes, minY = 0.000 exact.
"""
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
    """Build Option 1 Hybrid Sculpted Voxel-Wedge Head + Neck (68 boxes, 0 clashes)."""
    neck_piv = [0.0, 6.95, -6.50]
    neck_cubes = [
        _box(-3.08, 3.08, 5.18, 7.66, -9.05, -5.95, "body_dark"),
        _box(-2.58, 2.58, 4.74, 5.95, -8.65, -5.95, "belly_dark", [-11.0, 0.0, 0.0], [0.0, 5.34, -7.25]),
        _box(-3.26, 3.26, 7.22, 8.32, -9.05, -6.15, "mantle_side", [9.0, 0.0, 0.0], [0.0, 8.32, -6.40]),
        _box(-2.76, 2.76, 8.12, 8.98, -9.00, -6.20, "mantle_mid",  [9.0, 0.0, 0.0], [0.0, 8.98, -6.40]),
        _box(-1.98, 1.98, 8.76, 9.48, -8.95, -6.25, "mantle_mid",  [8.5, 0.0, 0.0], [0.0, 9.48, -6.40]),
        _box(-1.12, 1.12, 9.26, 9.78, -8.90, -6.30, "mantle_top",  [8.0, 0.0, 0.0], [0.0, 9.78, -6.40]),
    ]

    head_piv = [0.0, 6.82, -8.75]
    head_cubes = [
        # 1. Structured predator cranium & glabella bridge
        _box(-2.64, 2.64, 5.12, 8.06, -10.82, -8.15, "face_dark"),
        _box(-2.26, 2.26, 5.22, 6.80, -11.78, -10.58, "face_dark"),
        _box(-1.02, 1.02, 7.14, 8.16, -12.02, -10.62, "brow_dark", [14.0, 0.0, 0.0], [0.0, 7.68, -11.35]),

        # 2. Curved stepped silver crown dome (flush over forehead, zero flat visor brim!)
        _box(-2.66, 2.66, 7.90, 8.62, -11.00, -8.25, "mantle_side", [8.5, 0.0, 0.0], [0.0, 8.26, -9.60]),
        _box(-2.22, 2.22, 8.50, 9.22, -10.95, -8.25, "mantle_mid",  [8.5, 0.0, 0.0], [0.0, 8.86, -9.60]),
        _box(-1.46, 1.46, 9.04, 9.60, -10.80, -8.25, "mantle_top",  [8.0, 0.0, 0.0], [0.0, 9.32, -9.60]),
        _box(-2.46, 2.46, 7.96, 8.70, -11.98, -10.48, "mantle_side", [23.0, 0.0, 0.0], [0.0, 8.36, -10.75]),
        _box(-1.98, 1.98, 8.48, 9.16, -11.74, -10.38, "mantle_mid",  [25.0, 0.0, 0.0], [0.0, 8.86, -10.65]),
        _box(-1.26, 1.26, 8.94, 9.48, -11.36, -10.28, "mantle_top",  [23.0, 0.0, 0.0], [0.0, 9.24, -10.55]),

        # 3. Continuous ~17 deg downward-sloping nasal bridge + upper muzzle & lip
        _box(-1.12, 1.12, 6.76, 7.56, -14.18, -11.40, "snout_top", [17.0, 0.0, 0.0], [0.0, 7.22, -12.65]),
        _box(-1.12, 1.12, 5.92, 6.94, -14.12, -11.50, "snout_dark"),
        _box(-1.04, 1.04, 5.94, 6.32, -14.26, -13.80, "lip_dark"),

        # 4. 3D sculpted nose pad top & central septum ridge
        _box(-1.08, 1.08, 6.68, 7.06, -14.34, -13.84, "nose_pad"),
        _box(-0.26, 0.26, 6.14, 6.72, -14.38, -13.86, "nose_pad"),

        # 5. Sealed 3D upper mouth vault & upper incisors
        _box(-0.80, 0.80, 6.00, 6.32, -13.52, -11.20, "mouth_palate"),
        _box(-0.74, 0.74, 5.56, 6.36, -11.42, -10.75, "mouth_throat"),
        _box(-0.48, 0.48, 5.86, 6.08, -13.66, -13.44, "tooth_ivory"),
    ]

    brow_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        head_cubes.append(_box(
            s * 1.98, s * 2.52, 7.86, 8.46, -11.50, -8.35, "mantle_side",
            [11.0, 0.0, s * 16.0], [s * 2.26, 8.16, -9.90],
        ))
        # 4-walled deep carved eye socket
        head_cubes.append(_box(
            s * 2.22, s * 2.64, 6.56, 8.04, -11.58, -10.42, "face_dark",
            [0.0, s * 11.0, 0.0], [s * 2.44, 7.30, -10.80],
        ))
        head_cubes.append(_box(
            s * 1.00, s * 2.24, 6.84, 7.76, -11.42, -10.68, "eye_socket",
        ))
        head_cubes.append(_box(
            s * 1.24, s * 2.12, 6.96, 7.64, -11.78, -11.12, "eye_dark",
            [0.0, s * -16.0, 0.0], [s * 1.68, 7.30, -11.44],
        ))
        head_cubes.append(_box(
            s * 1.50, s * 1.82, 7.22, 7.50, -11.84, -11.56, "eye_glint",
            [0.0, s * -16.0, 0.0], [s * 1.68, 7.30, -11.44],
        ))
        # Articulated V-scowl brow ridge nested flush under silver forehead dome
        brow_piv = [s * 1.66, 7.78, -11.45]
        brow_bones.append({
            "name": f"brow_{tag}",
            "parent": "head",
            "pivot": brow_piv,
            "cubes": [
                _box(
                    s * 0.86, s * 2.44, 7.56, 8.02, -11.98, -10.62, "brow_dark",
                    [12.0, s * -12.0, s * -11.0], brow_piv,
                ),
            ],
        })
        # Continuous inward-tapered cheek-to-snout side wedge + lower cheek swell
        head_cubes.append(_box(
            s * 1.10, s * 2.56, 5.82, 6.94, -13.90, -10.70, "snout_side",
            [6.0, s * 23.0, 0.0], [s * 2.52, 6.38, -10.80],
        ))
        head_cubes.append(_box(
            s * 1.18, s * 2.60, 5.20, 6.22, -12.95, -10.60, "face_dark",
            [0.0, s * 23.0, 0.0], [s * 2.56, 5.72, -10.70],
        ))
        # Sculpted nostril wing + recessed dark nostril pit
        head_cubes.append(_box(s * 0.76, s * 1.06, 6.22, 6.72, -14.32, -13.88, "nose_pad"))
        head_cubes.append(_box(s * 0.28, s * 0.74, 6.28, 6.66, -14.16, -13.82, "nostril_pit"))
        # Sealed inner mouth cheek wall
        head_cubes.append(_box(s * 0.72, s * 0.86, 5.62, 6.20, -12.25, -11.00, "mouth_throat"))
        # Curved ivory upper canines (100% hidden when jaw closed) + upper premolars
        fx, fz = s * 0.70, -13.42
        head_cubes.append(_box(
            fx - 0.14, fx + 0.14, 5.68, 6.12, fz - 0.14, fz + 0.14, "tooth_ivory",
            [-6.0, 0.0, s * 4.0], [fx, 6.06, fz],
        ))
        head_cubes.append(_box(
            fx - 0.09, fx + 0.09, 5.42, 5.74, fz - 0.09, fz + 0.09, "tooth_tip",
            [-12.0, 0.0, s * 6.0], [fx, 5.70, fz],
        ))
        head_cubes.append(_box(s * 0.60, s * 0.76, 5.80, 6.04, -13.05, -11.70, "tooth_ivory"))

    # Sealed muscular lower jaw + lower incisors/canines + tongue
    jaw_piv = [0.0, 5.74, -10.65]
    jaw_cubes = [
        _box(-1.00, 1.00, 5.10, 5.94, -13.72, -10.30, "jaw_dark"),
        _box(-1.90, 1.90, 5.04, 5.98, -11.62, -9.50, "jaw_dark"),
        _box(-0.84, 0.84, 4.94, 5.32, -13.42, -10.50, "belly_dark", [-5.0, 0.0, 0.0], [0.0, 5.12, -12.0]),
        _box(-0.72, 0.72, 5.64, 5.92, -13.40, -10.98, "mouth_floor"),
        _box(-0.44, 0.44, 5.82, 6.20, -13.50, -13.28, "tooth_ivory"),
    ]
    for s in (1, -1):
        lx, lz = s * 0.64, -13.34
        jaw_cubes.append(_box(
            lx - 0.13, lx + 0.13, 5.84, 6.28, lz - 0.13, lz + 0.13, "tooth_ivory",
            [10.0, 0.0, s * -5.0], [lx, 5.92, lz],
        ))
        jaw_cubes.append(_box(
            lx - 0.08, lx + 0.08, 6.22, 6.48, lz - 0.08, lz + 0.08, "tooth_tip",
            [15.0, 0.0, s * -7.0], [lx, 6.24, lz],
        ))
        jaw_cubes.append(_box(s * 0.54, s * 0.70, 5.82, 6.08, -12.92, -11.58, "tooth_ivory"))

    tongue_piv = [0.0, 5.84, -11.20]
    tongue_cubes = [
        _box(-0.54, 0.54, 5.76, 5.95, -12.72, -11.08, "tongue_pink"),
        _box(-0.40, 0.40, 5.78, 5.94, -13.20, -12.52, "tongue_pink", [8.0, 0.0, 0.0], [0.0, 5.86, -12.56]),
    ]

    ear_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        ep = [s * 2.62, 7.06, -9.25]
        ear_bones.append({
            "name": f"ear_{tag}",
            "parent": "head",
            "pivot": ep,
            "cubes": [
                _box(s * 2.56, s * 2.92, 6.56, 7.62, -9.62, -8.78, "ear_dark", [0.0, s * -14.0, 0.0], ep),
                _box(s * 2.70, s * 2.94, 6.74, 7.42, -9.64, -9.16, "ear_inner", [0.0, s * -14.0, 0.0], ep),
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


def build_bones():
    """Build the full 28-bone Honey Badger model (131 boxes, 0 face clashes)."""
    waist_cubes = [
        _box(-3.48, 3.48, 4.52, 7.02, -2.55, 3.85, "body_dark"),
        _box(-2.84, 2.84, 4.06, 4.72, -2.35, 3.55, "belly_dark", [2.5, 0.0, 0.0], [0.0, 4.38, 0.60]),
        _box(-3.82, 3.82, 6.18, 7.82, -2.65, 3.92, "mantle_side", [-1.4, 0.0, 0.0], [0.0, 7.00, 0.60]),
        _box(-3.30, 3.30, 7.68, 8.74, -2.60, 3.88, "mantle_mid",  [-1.4, 0.0, 0.0], [0.0, 8.20, 0.60]),
        _box(-2.40, 2.40, 8.60, 9.40, -2.55, 3.84, "mantle_mid",  [-1.4, 0.0, 0.0], [0.0, 9.00, 0.60]),
        _box(-1.30, 1.30, 9.28, 9.84, -2.50, 3.80, "mantle_top",  [-1.4, 0.0, 0.0], [0.0, 9.56, 0.60]),
    ]

    chest_cubes = [
        _box(-3.66, 3.66, 4.38, 7.20, -6.35, -1.85, "body_dark"),
        _box(-3.02, 3.02, 3.98, 4.64, -5.95, -1.95, "belly_dark"),
        _box(-2.96, 2.96, 4.55, 6.90, -7.35, -5.40, "body_dark", [-15.0, 0.0, 0.0], [0.0, 5.70, -6.35]),
        _box(-3.98, 3.98, 6.36, 8.00, -4.95, -1.80, "mantle_side", [-1.0, 0.0, 0.0], [0.0, 7.18, -3.40]),
        _box(-3.44, 3.44, 7.86, 8.94, -4.90, -1.85, "mantle_mid",  [-1.0, 0.0, 0.0], [0.0, 8.40, -3.40]),
        _box(-2.50, 2.50, 8.80, 9.64, -4.85, -1.90, "mantle_mid",  [-1.0, 0.0, 0.0], [0.0, 9.22, -3.40]),
        _box(-1.36, 1.36, 9.50, 10.08, -4.80, -1.95, "mantle_top", [-1.0, 0.0, 0.0], [0.0, 9.79, -3.40]),
        _box(-3.76, 3.76, 6.62, 8.00, -7.15, -4.45, "mantle_side", [8.0, 0.0, 0.0], [0.0, 8.00, -4.65]),
        _box(-3.24, 3.24, 7.84, 8.92, -7.10, -4.50, "mantle_mid",  [8.0, 0.0, 0.0], [0.0, 8.92, -4.65]),
        _box(-2.34, 2.34, 8.76, 9.62, -7.05, -4.55, "mantle_mid",  [8.0, 0.0, 0.0], [0.0, 9.62, -4.65]),
        _box(-1.26, 1.26, 9.46, 10.04, -7.00, -4.60, "mantle_top", [7.5, 0.0, 0.0], [0.0, 10.04, -4.65]),
    ]

    hips_cubes = [
        _box(-3.46, 3.46, 4.62, 7.08, 3.15, 7.80, "body_dark"),
        _box(-2.80, 2.80, 4.35, 5.05, 3.20, 7.00, "belly_dark", [6.0, 0.0, 0.0], [0.0, 4.70, 5.10]),
        _box(-2.80, 2.80, 4.80, 6.95, 6.85, 8.75, "body_dark", [-18.0, 0.0, 0.0], [0.0, 5.90, 7.75]),
        _box(-3.74, 3.74, 6.26, 7.86, 3.10, 6.05, "mantle_side", [-6.0, 0.0, 0.0], [0.0, 7.06, 4.55]),
        _box(-3.22, 3.22, 7.70, 8.76, 3.15, 6.00, "mantle_mid",  [-6.0, 0.0, 0.0], [0.0, 8.23, 4.55]),
        _box(-2.32, 2.32, 8.58, 9.38, 3.20, 5.95, "mantle_mid",  [-6.0, 0.0, 0.0], [0.0, 8.98, 4.55]),
        _box(-1.26, 1.26, 9.22, 9.78, 3.25, 5.90, "mantle_top",  [-5.5, 0.0, 0.0], [0.0, 9.50, 4.55]),
        _box(-3.36, 3.36, 6.32, 7.72, 5.50, 8.75, "mantle_side", [-22.0, 0.0, 0.0], [0.0, 7.72, 5.75]),
        _box(-2.82, 2.82, 7.52, 8.56, 5.50, 8.60, "mantle_mid",  [-22.0, 0.0, 0.0], [0.0, 8.56, 5.75]),
        _box(-1.98, 1.98, 8.36, 9.14, 5.50, 8.40, "mantle_mid",  [-22.0, 0.0, 0.0], [0.0, 9.14, 5.75]),
        _box(-1.06, 1.06, 8.98, 9.52, 5.50, 8.15, "mantle_top",  [-21.0, 0.0, 0.0], [0.0, 9.52, 5.75]),
    ]

    t1_piv = [0.0, 6.28, 8.35]
    t2_piv = [0.0, 5.02, 10.40]
    t3_piv = [0.0, 3.82, 12.35]
    tail_1_cubes = [
        _box(-2.08, 2.08, 4.18, 7.12, 7.10, 10.85, "body_dark",   [-29.0, 0.0, 0.0], t1_piv),
        _box(-1.94, 1.94, 6.82, 7.66, 7.05, 10.75, "mantle_side", [-29.0, 0.0, 0.0], t1_piv),
        _box(-1.28, 1.28, 7.46, 7.96, 7.20, 10.55, "mantle_top",  [-29.0, 0.0, 0.0], t1_piv),
    ]
    tail_2_cubes = [
        _box(-1.76, 1.76, 3.12, 5.95, 9.90, 12.88, "body_dark",   [-30.0, 0.0, 0.0], t2_piv),
        _box(-1.40, 1.40, 5.68, 6.32, 9.85, 12.22, "mantle_side", [-30.0, 0.0, 0.0], t2_piv),
    ]
    tail_3_cubes = [
        _box(-1.36, 1.36, 2.38, 4.72, 11.98, 14.35, "body_dark",  [-29.0, 0.0, 0.0], t3_piv),
        _box(-0.94, 0.94, 2.60, 4.20, 13.48, 14.74, "belly_dark", [-29.0, 0.0, 0.0], t3_piv),
    ]

    leg_bones = []
    for s, tag in ((1, "fl"), (-1, "fr")):
        cx = s * 2.38
        sh_piv, elb_piv, wr_piv = [cx, 6.15, -3.72], [cx, 3.25, -3.58], [cx, 1.12, -3.88]
        u_cubes = [_box(cx - 1.18, cx + 1.18, 3.05, 6.65, -5.02, -2.38, "leg_dark", [-4.0, 0.0, 0.0], sh_piv)]
        l_cubes = [_box(cx - 1.08, cx + 1.08, 1.00, 3.48, -4.80, -2.70, "leg_dark", [2.5, 0.0, 0.0], wr_piv)]
        p_cubes = [_box(cx - 1.14, cx + 1.14, 0.00, 1.12, -5.80, -3.00, "paw_dark")]
        for frac in (-0.66, -0.22, 0.22, 0.66):
            tx = cx + frac * 1.04
            p_cubes.append(_box(tx - 0.14, tx + 0.14, 0.18, 0.64, -6.42, -5.70, "claw_ivory", [14.0, 0.0, 0.0], [tx, 0.42, -5.74]))
        leg_bones.extend([
            {"name": f"leg_{tag}_upper", "parent": "chest",            "pivot": sh_piv,  "cubes": u_cubes},
            {"name": f"leg_{tag}_lower", "parent": f"leg_{tag}_upper", "pivot": elb_piv, "cubes": l_cubes},
            {"name": f"leg_{tag}_paw",   "parent": f"leg_{tag}_lower", "pivot": wr_piv,  "cubes": p_cubes},
        ])

    for s, tag in ((1, "hl"), (-1, "hr")):
        cx = s * 2.34
        hip_piv, hock_piv, ank_piv = [cx, 6.15, 5.65], [cx, 3.15, 6.70], [cx, 1.08, 5.80]
        u_cubes = [_box(cx - 1.17, cx + 1.17, 2.95, 6.65, 4.00, 7.38, "leg_dark", [-12.0, 0.0, 0.0], hip_piv)]
        l_cubes = [_box(cx - 1.02, cx + 1.02, 0.96, 3.52, 5.15, 7.20, "leg_dark", [14.0, 0.0, 0.0], ank_piv)]
        p_cubes = [_box(cx - 1.08, cx + 1.08, 0.00, 1.08, 4.30, 6.86, "paw_dark")]
        for frac in (-0.64, -0.21, 0.21, 0.64):
            tx = cx + frac * 0.98
            p_cubes.append(_box(tx - 0.12, tx + 0.12, 0.14, 0.52, 3.84, 4.38, "claw_ivory", [12.0, 0.0, 0.0], [tx, 0.34, 4.34]))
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
    "leg_dark":     (44, 43, 46),
    "paw_dark":     (36, 35, 38),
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
    "mantle_side":  (208, 200, 188),
    "mantle_mid":   (196, 188, 176),
    "mantle_top":   (184, 176, 165),
    "claw_ivory":   (222, 204, 172),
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
    print(f"Honey Badger Option 1 Head Sculpt: {len(m['bones'])} bones, {boxes} boxes, "
          f"tex={m['tex_w']}x{m['tex_h']}, face_clashes={len(m['clashes'])}")
