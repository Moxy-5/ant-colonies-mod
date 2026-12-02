"""Chacma Baboon (Papio ursinus) — Model & Workshop Builder (tools/chacma_baboon_models.py).

First Monkey & First Primate (antcolonies:chacma_baboon, savanna, 'upright_four_legs' family).
Working model grid at MODEL_SCALE = 0.50 in-game (32.0 model px = 1.0 real block, px = 0.03125 blocks/px):
  - Crest height:        ~1.24 blocks (~39.6 px, matching Size chart's 0.69 x Steve ratio)
  - Body length:         ~1.50 blocks (~48.0 px snout to rump)
  - Total length:        ~1.88 blocks (~60.2 px snout to broken-stick tail arch)
  - Front mantle width:  ~0.77 blocks (~24.6 px across shaggy shoulders)
  - Rear width:          ~0.63 blocks (~20.2 px across thighs/hips)

Stage 3 v4 (Primate Reshape — Real Papio ursinus + Reference Grid Proportions):
  1. Steep ~44 deg downward-sloping primate muzzle with tucked chin & nearly vertical squared
     nostril face (eliminates horizontal "dog snout" look) while keeping sealed crimson palate,
     pink tongue, and gleaming ivory upper/lower dagger canines for Threat Display (Yawn).
  2. Continuous rounded shaggy primate hood & tight swept-back cheek ruff (eliminates floppy
     "spaniel/hound ear" cheek flaps), nestled tightly into the high domed shoulders.
  3. True plantigrade/semi-digitigrade primate hind legs (~19 deg muscular shin under thick
     straight thigh — eliminates 37 deg backward wolf/dog hock).
  4. Compact rounded primate dome (head + nape + high shoulders) flowing into a nearly level
     mid-back behind the shaggy mantle.
  5. Close-set forward-facing binocular amber eyes beneath one wide, flat sunlit horizontal
     brow visor (`brow_l/r`), articulated `lid_l/r` eyelids, tracking `pupil_l/r` + specular
     catchlights, and seamless dark hairless primate cheek skin into the muzzle.
  6. Straight proud primate arms (~7 deg stride) with shaggy upper sleeves tapering cleanly
     into sleek dark forearms and 5-digit curlable grasping hands (`arm_*_fingers`).

Run:
    python tools/chacma_baboon_models.py
    python tools/workshop.py snapshot chacma_baboon --note "Stage 3 v4: Primate Reshape"
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, hash3, paint_faces, png, geo, write_assets,
    face_clashes, euler, mat_mul, mat_vec, vadd, vsub, vlen,
)

# ---------------------------------------------------------------------------
# Scale & Workshop Shape Sliders
# ---------------------------------------------------------------------------
MODEL_SCALE    = 0.50   # 32 model px = 1.0 real block (px = 0.03125)
MANE_BULK      = 1.00   # shaggy shoulder & head hood fullness
MUZZLE_LEN     = 1.00   # steep primate muzzle length multiplier
MUZZLE_PITCH   = 44.0   # authentic steep downward primate snout slope (deg!)
BACK_SLOPE     = 1.00   # shoulder dome dominance over level lower back
LEG_LEN        = 1.00   # primate limb length / stance height
TAIL_ARCH      = 1.00   # iconic broken-stick tail arch height/reach
WORKSHOP_LOOK  = "plain"  # "plain" = Stage 3 sculpted clay; "rich" = Stage 4 pixel art

TEXELS = 2.0

WORKSHOP_SHAPE = [
    ("MANE_BULK",    "Shaggy hood & mantle bulk",   0.82, 1.20, 0.02),
    ("MUZZLE_LEN",   "Primate muzzle length",       0.85, 1.18, 0.02),
    ("MUZZLE_PITCH", "Steep muzzle angle (deg)",    36.0, 52.0, 1.0),
    ("BACK_SLOPE",   "Shoulder dome height",        0.85, 1.15, 0.02),
    ("LEG_LEN",      "Limb length / stance height", 0.88, 1.14, 0.02),
    ("TAIL_ARCH",    "Broken-stick tail arch",      0.82, 1.18, 0.02),
]

WORKSHOP_PARTS = {
    "head":       ["neck", "head", "jaw", "tongue", "brow_l", "brow_r",
                   "lid_l", "lid_r", "pupil_l", "pupil_r", "ear_l", "ear_r"],
    "mantle":     ["chest"],
    "torso":      ["waist", "hips"],
    "tail":       ["tail_1", "tail_2", "tail_3", "tail_4", "tail_5"],
    "front_arms": ["arm_l_upper", "arm_l_fore", "arm_l_hand", "arm_l_fingers",
                   "arm_r_upper", "arm_r_fore", "arm_r_hand", "arm_r_fingers"],
    "hind_legs":  ["leg_l_thigh", "leg_l_shin", "leg_l_foot",
                   "leg_r_thigh", "leg_r_shin", "leg_r_foot"],
}


# ---------------------------------------------------------------------------
# Geometry Helpers (Verified Euler Signs, Zero Face Clashes)
# ---------------------------------------------------------------------------
def _box_sym(cubes, x0, x1, y0, y1, z0, z1, part, rot_deg=None, piv=None):
    """Add symmetric left (+X) and right (-X) boxes (0 <= x0 <= x1)."""
    for s in (1, -1):
        lo_x = min(s * x0, s * x1)
        hi_x = max(s * x0, s * x1)
        if rot_deg is None:
            cubes.append(cube([lo_x, y0, z0], [hi_x, y1, z1], part))
        else:
            p = [s * piv[0], piv[1], piv[2]] if piv else [s * (x0 + x1) * 0.5, (y0 + y1) * 0.5, (z0 + z1) * 0.5]
            r = [rot_deg[0], s * rot_deg[1], s * rot_deg[2]]
            cubes.append(rot_cube([lo_x, y0, z0], [hi_x, y1, z1], part, rotation=r, pivot=p))


def _box_sym_one(s, x0, x1, y0, y1, z0, z1, part, rot_deg, piv):
    lo_x = min(s * x0, s * x1)
    hi_x = max(s * x0, s * x1)
    return rot_cube([lo_x, y0, z0], [hi_x, y1, z1], part, rotation=rot_deg, pivot=piv)


def _tuft_sym(cubes, cx, cy, cz, wx, hy, dz, part, pitch_x=14.0, yaw_y=-10.0, roll_z=-12.0):
    """Add a symmetric shingled solid shaggy fur tuft pitched cleanly outward & downward."""
    for s in (1, -1):
        px = s * cx
        lo = [px - wx * 0.5, cy - hy * 0.5, cz - dz * 0.5]
        hi = [px + wx * 0.5, cy + hy * 0.5, cz + dz * 0.5]
        cubes.append(rot_cube(lo, hi, part, rotation=[pitch_x, s * yaw_y, s * roll_z], pivot=[px, cy + hy * 0.35, cz]))


def _seg_limb(cubes, p0, p1, r0x, r0z, r1x, r1z, part, steps=2, pad_start=0.8, pad_end=0.7):
    """Build a continuous tapering limb segment cleanly along p0 -> p1 (mostly -Y)."""
    dx, dy, dz = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
    L = math.sqrt(dx * dx + dy * dy + dz * dz)
    if L < 1e-4:
        return
    pitch_x =  math.degrees(math.atan2(dz, -dy))
    roll_z  = -math.degrees(math.atan2(dx, math.hypot(-dy, dz)))
    for i in range(steps):
        t0 = i / steps
        t1 = (i + 1) / steps
        tm = 0.5 * (t0 + t1)
        a = pad_start if i == 0 else 0.35
        b = pad_end if i == steps - 1 else 0.35
        seg_len = L / steps
        rx = r0x + (r1x - r0x) * tm
        rz = r0z + (r1z - r0z) * tm
        mx = p0[0] + dx * tm
        my = p0[1] + dy * tm
        mz = p0[2] + dz * tm
        half = seg_len * 0.5
        lo = [mx - rx, my - half - b, mz - rz]
        hi = [mx + rx, my + half + a, mz + rz]
        cubes.append(rot_cube(lo, hi, part, rotation=[pitch_x, 0.0, roll_z], pivot=[mx, my, mz]))


def _chamfer_z(cubes, z0, z1, cy, rx, ry, part, jitter=0.0):
    """3-slab chamfered octagonal cross-section along Z (zero face clashes)."""
    if min(rx, ry) < 1.6:
        cubes.append(cube([-rx, cy - ry, z0], [rx, cy + ry, z1], part))
        return
    slabs = (
        (0.70, 1.00, 0.00),
        (1.00, 0.70, 0.02),
        (0.88, 0.88, 0.04),
    )
    for fx, fy, dz in slabs:
        ins = dz + jitter * 0.004
        if z1 - z0 <= 2.4 * ins:
            ins = 0.0
        cubes.append(cube([-rx * fx, cy - ry * fy, z0 + ins], [rx * fx, cy + ry * fy, z1 - ins], part))


# ---------------------------------------------------------------------------
# Skeleton & Stage 3 v4 Primate Reshape Builder
# ---------------------------------------------------------------------------
def build_bones():
    mb = MANE_BULK
    ml = MUZZLE_LEN
    mp = MUZZLE_PITCH
    bs = BACK_SLOPE
    ll = LEG_LEN
    ta = TAIL_ARCH

    # Compact primate heights matching ref_anatomy_grid.png:
    # - Rounded head/shoulder hood peaks at ~39.4 px
    # - Level sleek mid-back sits cleanly at ~30.0-31.2 px
    # - High athletic belly clearance at ~17.5-18.8 px
    hip_y   = 23.4 * ll
    waist_y = 24.2 * ll
    chest_y = 25.8 * ll + (bs - 1.0) * 2.2
    neck_y  = 29.8 * ll + (bs - 1.0) * 3.0
    head_y  = 31.8 * ll + (bs - 1.0) * 3.5

    bones = []
    bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # -----------------------------------------------------------------------
    # 1. HIPS / PELVIS + STEPPED ROUNDED TWIN ISCHIAL CALLOSITIES
    # -----------------------------------------------------------------------
    hips_piv = [0.0, hip_y, 10.6]
    hips_cubes = []
    _chamfer_z(hips_cubes, 6.4, 12.8, hip_y + 1.0, 5.6, 5.1, "coat_rear", jitter=1.0)
    _chamfer_z(hips_cubes, 12.6, 16.8, hip_y + 0.55, 5.1, 4.7, "coat_rear", jitter=2.0)
    # Rounded upper rump dome (nearly level transition into waist!)
    hips_cubes.append(rot_cube(
        [-4.5, hip_y + 3.6, 8.2], [4.5, hip_y + 6.8, 16.6],
        "coat_upper", rotation=[-4.0, 0.0, 0.0], pivot=[0.0, hip_y + 5.2, 12.4]
    ))
    # Rear haunch fur framing the callosities
    _box_sym(hips_cubes, 3.8, 6.1, hip_y - 3.8, hip_y + 4.4, 12.0, 16.6, "coat_rear",
             rot_deg=[8.0, 6.0, 0.0], piv=[5.0, hip_y + 0.3, 14.3])
    _tuft_sym(hips_cubes, 5.3, hip_y + 3.4, 12.4, 2.0, 4.4, 3.6, "coat_upper", pitch_x=14.0, yaw_y=8.0, roll_z=-12.0)
    _tuft_sym(hips_cubes, 5.4, hip_y - 1.6, 13.8, 1.9, 4.2, 3.2, "coat_rear",  pitch_x=18.0, yaw_y=10.0, roll_z=-8.0)

    # Multi-stepped organic twin dusty-rose ischial callosity cushions (Detail #3!)
    _box_sym(hips_cubes, 0.25, 5.05, hip_y - 2.4, hip_y + 4.7, 15.2, 18.3, "callosity",
             rot_deg=[10.0, 8.0, 0.0], piv=[2.65, hip_y + 1.15, 16.7])
    _box_sym(hips_cubes, 0.55, 4.50, hip_y - 1.8, hip_y + 4.1, 17.4, 19.15, "callosity_hi",
             rot_deg=[10.0, 8.0, 0.0], piv=[2.60, hip_y + 1.15, 18.2])
    _box_sym(hips_cubes, 1.05, 3.95, hip_y - 0.9, hip_y + 3.3, 18.4, 19.8, "callosity_hi",
             rot_deg=[10.0, 8.0, 0.0], piv=[2.55, hip_y + 1.15, 19.0])
    _box_sym(hips_cubes, 0.85, 4.00, hip_y - 3.1, hip_y - 1.3, 15.8, 18.4, "callosity",
             rot_deg=[16.0, 6.0, 0.0], piv=[2.45, hip_y - 2.1, 17.0])
    hips_cubes.append(cube([-0.40, hip_y - 2.3, 15.6], [0.40, hip_y + 4.1, 17.55], "dark_skin"))

    bones.append({"name": "hips", "parent": "root", "pivot": hips_piv, "cubes": hips_cubes})

    # -----------------------------------------------------------------------
    # 2. WAIST (Compact, sleek, NEARLY LEVEL mid-back behind the shaggy mantle!)
    # -----------------------------------------------------------------------
    waist_piv = [0.0, waist_y, 7.0]
    waist_cubes = []
    # Level athletic primate loin (-3.5 deg gentle slope instead of dog/hyena steep slant!)
    waist_cubes.append(rot_cube(
        [-5.3, waist_y - 5.2, -1.6], [5.3, waist_y + 5.6, 8.2],
        "coat_mid", rotation=[-3.5 * bs, 0.0, 0.0], pivot=[0.0, waist_y + 0.2, 3.3]
    ))
    waist_cubes.append(rot_cube(
        [-4.4, waist_y + 4.2, -2.0], [4.4, waist_y + 6.9, 7.8],
        "coat_upper", rotation=[-4.0 * bs, 0.0, 0.0], pivot=[0.0, waist_y + 5.5, 2.9]
    ))
    # Cascading rear edge of the shaggy shoulder cape overlapping the front of the waist
    waist_cubes.append(rot_cube(
        [-6.4 * mb, waist_y - 2.6, -2.6], [6.4 * mb, waist_y + 6.6, 3.2],
        "mantle_mid", rotation=[-12.0 * bs, 0.0, 0.0], pivot=[0.0, waist_y + 2.0, 0.3]
    ))
    _box_sym(waist_cubes, 4.4, 6.0, waist_y - 4.0, waist_y + 3.8, -1.0, 7.4, "coat_mid",
             rot_deg=[-3.0 * bs, -4.0, 0.0], piv=[5.2, waist_y, 3.2])

    # Shingled dorsal & flank fur tufts along the sleek level back
    for idx, (tz, ty, tw) in enumerate(((0.4, 5.8, 3.6), (3.8, 5.4, 3.3), (7.0, 5.0, 3.0))):
        waist_cubes.append(rot_cube(
            [-tw, waist_y + ty - 1.1, tz - 1.7], [tw, waist_y + ty + 1.25, tz + 1.8],
            "mantle_hi" if idx == 0 else "coat_upper",
            rotation=[-12.0 * bs, 0.0, 0.0], pivot=[0.0, waist_y + ty, tz]
        ))
    _tuft_sym(waist_cubes, 5.9, waist_y + 1.8, 0.8, 1.9, 5.0, 3.6, "mantle_hi",  pitch_x=18.0, yaw_y=-10.0, roll_z=-14.0)
    _tuft_sym(waist_cubes, 5.6, waist_y + 1.0, 4.4, 1.8, 4.4, 3.4, "coat_upper", pitch_x=16.0, yaw_y=-8.0,  roll_z=-12.0)
    _tuft_sym(waist_cubes, 5.2, waist_y - 2.0, 2.0, 1.6, 3.6, 3.2, "coat_mid",   pitch_x=22.0, yaw_y=-6.0,  roll_z=-10.0)

    bones.append({"name": "waist", "parent": "hips", "pivot": waist_piv, "cubes": waist_cubes})

    # -----------------------------------------------------------------------
    # 3. CHEST & ROUNDED PRIMATE SHOULDER DOME (Continuous high shaggy mantle!)
    # -----------------------------------------------------------------------
    chest_piv = [0.0, chest_y, -1.2]
    chest_cubes = []
    # Core deep muscular primate ribcage
    chest_cubes.append(rot_cube(
        [-7.0 * mb, chest_y - 6.6, -13.8], [7.0 * mb, chest_y + 7.6, 0.4],
        "mantle_base", rotation=[-10.0 * bs, 0.0, 0.0], pivot=[0.0, chest_y + 0.5, -6.7]
    ))
    # High rounded primate shoulder dome (arcs smoothly into neck & head hood!)
    chest_cubes.append(rot_cube(
        [-6.5 * mb, chest_y + 5.2, -14.8], [6.5 * mb, chest_y + 12.2, -2.6],
        "mantle_hi", rotation=[-18.0 * bs, 0.0, 0.0], pivot=[0.0, chest_y + 8.7, -8.7]
    ))
    # Mid-mantle jacket wrapping upper ribcage
    chest_cubes.append(rot_cube(
        [-8.4 * mb, chest_y - 2.0, -13.8], [8.4 * mb, chest_y + 8.0, -3.8],
        "mantle_mid", rotation=[-11.0 * bs, 0.0, 0.0], pivot=[0.0, chest_y + 3.0, -8.8]
    ))
    # Broad rounded shoulder cape drapes (tapered inward at top, cascading over upper arms!)
    _box_sym(chest_cubes, 6.2 * mb, 10.4 * mb, chest_y - 5.2, chest_y + 6.2, -14.2, -5.4, "mantle_hi",
             rot_deg=[-10.0, -8.0, -14.0], piv=[8.3 * mb, chest_y + 0.5, -9.8])
    _box_sym(chest_cubes, 5.2 * mb, 8.8 * mb, chest_y - 5.2, chest_y + 5.0, -6.8, -0.2, "mantle_mid",
             rot_deg=[-12.0, -10.0, -10.0], piv=[7.0 * mb, chest_y - 0.1, -3.5])
    # Sculpted shaggy chest ruff tucked cleanly between upper arms
    chest_cubes.append(rot_cube(
        [-5.0 * mb, chest_y - 7.0, -14.8], [5.0 * mb, chest_y + 2.8, -9.0],
        "mantle_hi", rotation=[14.0, 0.0, 0.0], pivot=[0.0, chest_y - 2.1, -11.9]
    ))
    # Lower sternum taper
    chest_cubes.append(rot_cube(
        [-5.2, chest_y - 7.4, -11.6], [5.2, chest_y - 3.6, -1.4],
        "coat_dark", rotation=[-8.0, 0.0, 0.0], pivot=[0.0, chest_y - 5.5, -6.5]
    ))

    # --- 3-Tier Cascading Shingled Shaggy Mantle Tufts ---
    for idx, (tz, ty, tw, col_p) in enumerate((
        (-12.2, 12.2, 4.4, "mantle_tip"),
        ( -8.8, 10.9, 4.8, "mantle_hi"),
        ( -5.4,  9.2, 4.5, "mantle_hi"),
        ( -2.2,  7.5, 4.0, "mantle_mid"),
    )):
        chest_cubes.append(rot_cube(
            [-tw * mb, chest_y + ty - 1.4, tz - 1.8], [tw * mb, chest_y + ty + 1.2, tz + 1.9],
            col_p, rotation=[-24.0 * bs, 0.0, 0.0], pivot=[0.0, chest_y + ty, tz]
        ))
    # Tier 1: High rounded shoulder crest tufts
    _tuft_sym(chest_cubes, 7.2 * mb, chest_y + 7.4, -11.8, 2.4, 4.8, 3.8, "mantle_tip", pitch_x=16.0, yaw_y=-14.0, roll_z=-20.0)
    _tuft_sym(chest_cubes, 7.4 * mb, chest_y + 6.0,  -8.0, 2.3, 5.0, 4.0, "mantle_hi",  pitch_x=18.0, yaw_y=-12.0, roll_z=-18.0)
    _tuft_sym(chest_cubes, 6.6 * mb, chest_y + 4.8,  -4.0, 2.2, 4.6, 3.8, "mantle_mid", pitch_x=20.0, yaw_y=-10.0, roll_z=-16.0)
    # Tier 2: Mid-flank shaggy cape overhang
    _tuft_sym(chest_cubes, 9.2 * mb, chest_y + 1.8, -11.4, 2.3, 5.6, 4.0, "mantle_hi",  pitch_x=14.0, yaw_y=-12.0, roll_z=-15.0)
    _tuft_sym(chest_cubes, 8.8 * mb, chest_y + 0.8,  -7.2, 2.2, 5.4, 4.0, "mantle_tip", pitch_x=16.0, yaw_y=-14.0, roll_z=-14.0)
    _tuft_sym(chest_cubes, 7.6 * mb, chest_y - 0.2,  -3.0, 2.1, 5.0, 3.8, "mantle_mid", pitch_x=18.0, yaw_y=-12.0, roll_z=-13.0)
    # Tier 3: Lower cape fringe & chest beard
    _tuft_sym(chest_cubes, 8.0 * mb, chest_y - 3.6,  -8.8, 2.0, 4.6, 3.6, "mantle_mid", pitch_x=20.0, yaw_y=-10.0, roll_z=-10.0)
    _tuft_sym(chest_cubes, 6.8 * mb, chest_y - 3.8,  -4.6, 1.9, 4.4, 3.4, "coat_upper", pitch_x=22.0, yaw_y=-8.0,  roll_z=-10.0)
    _tuft_sym(chest_cubes, 3.2 * mb, chest_y - 4.8, -13.6, 2.5, 4.6, 2.6, "mantle_tip", pitch_x=22.0, yaw_y=-8.0,  roll_z=-6.0)
    chest_cubes.append(rot_cube(
        [-2.1 * mb, chest_y - 7.8, -15.0], [2.1 * mb, chest_y - 3.0, -12.4],
        "mantle_hi", rotation=[20.0, 0.0, 0.0], pivot=[0.0, chest_y - 3.8, -13.6]
    ))

    bones.append({"name": "chest", "parent": "waist", "pivot": chest_piv, "cubes": chest_cubes})

    # -----------------------------------------------------------------------
    # 4. NECK (Short, thick, tightly nestled — welds head dome straight into shoulders!)
    # -----------------------------------------------------------------------
    neck_piv = [0.0, neck_y, -12.4]
    neck_cubes = []
    neck_cubes.append(rot_cube(
        [-7.0 * mb, neck_y - 5.2, -18.4], [7.0 * mb, neck_y + 7.6, -10.8],
        "mantle_hi", rotation=[-10.0, 0.0, 0.0], pivot=[0.0, neck_y + 1.2, -14.6]
    ))
    # Continuous rounded collar/ruff flowing smoothly from cheeks into shoulders (NO dog-ear gap!)
    _box_sym(neck_cubes, 5.2 * mb, 9.2 * mb, neck_y - 6.4, neck_y + 5.2, -18.2, -11.4, "mantle_mid",
             rot_deg=[-6.0, -14.0, -12.0], piv=[7.2 * mb, neck_y - 0.6, -14.8])
    # High continuous rounded nape dome peaking smoothly at ~39.3 px
    neck_cubes.append(rot_cube(
        [-5.4 * mb, neck_y + 5.6, -18.4], [5.4 * mb, neck_y + 9.2, -11.0],
        "mantle_hi", rotation=[-8.0, 0.0, 0.0], pivot=[0.0, neck_y + 7.4, -14.7]
    ))
    neck_cubes.append(rot_cube(
        [-4.2 * mb, neck_y + 7.6, -17.4], [4.2 * mb, neck_y + 9.6, -11.8],
        "mantle_tip", rotation=[-12.0, 0.0, 0.0], pivot=[0.0, neck_y + 8.6, -14.6]
    ))
    _tuft_sym(neck_cubes, 7.6 * mb, neck_y + 2.6, -15.0, 2.3, 5.4, 3.8, "mantle_tip", pitch_x=14.0, yaw_y=-16.0, roll_z=-16.0)
    _tuft_sym(neck_cubes, 7.2 * mb, neck_y - 2.8, -14.8, 2.2, 5.0, 3.8, "mantle_hi",  pitch_x=16.0, yaw_y=-14.0, roll_z=-12.0)

    bones.append({"name": "neck", "parent": "chest", "pivot": neck_piv, "cubes": neck_cubes})

    # -----------------------------------------------------------------------
    # 5. PRIMATE HEAD: ROUNDED HOOD, CLOSE-SET BINOCULAR EYES, STEEP 44-DEG MUZZLE!
    # -----------------------------------------------------------------------
    head_piv = [0.0, head_y, -16.6]
    head_cubes = []

    # Rounded primate cranium dome (nestled tightly into neck hood!)
    head_cubes.append(cube([-6.3 * mb, head_y - 4.4, -22.8], [6.3 * mb, head_y + 5.6, -14.6], "mantle_hi"))
    head_cubes.append(rot_cube(
        [-5.1 * mb, head_y + 4.8, -22.4], [5.1 * mb, head_y + 7.6, -15.0],
        "mantle_hi", rotation=[-4.0, 0.0, 0.0], pivot=[0.0, head_y + 6.2, -18.7]
    ))
    # Rounded shaggy crown top (peaks smoothly at ~39.5 px matching Side grid!)
    head_cubes.append(rot_cube(
        [-3.8 * mb, head_y + 6.6, -21.8], [3.8 * mb, head_y + 8.1, -15.6],
        "mantle_tip", rotation=[-8.0, 0.0, 0.0], pivot=[0.0, head_y + 7.3, -18.7]
    ))
    # Rounded upper temple mane tufts blending seamlessly back into nape (NO floppy ear flaps!)
    _tuft_sym(head_cubes, 5.6 * mb, head_y + 4.2, -19.2, 2.2, 3.4, 4.6, "mantle_tip", pitch_x=10.0, yaw_y=-10.0, roll_z=-20.0)

    # TIGHT, SWEPT-BACK PRIMATE CHEEK RUFF (wraps smoothly around cheekbones & back into hood!)
    # Upper-mid rounded cheek hood hugging tightly behind the dark face mask
    _box_sym(head_cubes, 4.3 * mb, 7.6 * mb, head_y - 4.8, head_y + 4.2, -22.2, -15.2, "mantle_hi",
             rot_deg=[-2.0, -22.0, -14.0], piv=[5.9 * mb, head_y - 0.3, -18.7])
    # Swept-back lower jowl ruff curving INWARD under the jaw & BACK into neck (kills dog-ear read!)
    _box_sym(head_cubes, 3.4 * mb, 6.8 * mb, head_y - 7.8, head_y - 2.6, -21.8, -15.6, "mantle_mid",
             rot_deg=[8.0, -26.0, 14.0], piv=[5.1 * mb, head_y - 5.2, -18.7])
    # Iconic small pale cheekbone highlight tuft right beside the dark orbital skin (Hero Face!)
    _box_sym(head_cubes, 4.3 * mb, 6.2 * mb, head_y - 1.6, head_y + 1.6, -23.4, -20.8, "mantle_tip",
             rot_deg=[0.0, -20.0, -8.0], piv=[5.2 * mb, head_y, -22.1])
    # Subtle rear-swept cheek shingle blending head into neck cape
    _tuft_sym(head_cubes, 6.6 * mb, head_y - 1.4, -18.6, 2.0, 4.4, 3.8, "mantle_tip", pitch_x=16.0, yaw_y=-22.0, roll_z=-12.0)

    # --- TRUE 3D RECESSED PRIMATE EYE SOCKETS (~0.68 px deep behind orbital walls & ~1.52 px under brow!) ---
    # Compact brooding primate eye height (~1.65 px tall) right beneath the overhanging brow visor!
    head_cubes.append(cube([-4.45, head_y - 0.55, -23.15], [4.45, head_y + 2.55, -21.2], "eye_trough"))
    # Deep socket floor & ceiling shadow strips (0 clashes!)
    head_cubes.append(cube([-4.40, head_y - 0.53, -25.35], [4.40, head_y + 0.45, -23.17], "dark_skin"))
    head_cubes.append(cube([-4.40, head_y + 2.15, -25.43], [4.40, head_y + 2.68, -23.17], "eye_trough"))
    # Proud forward-jutting dark nasal glabella pillar separating the two deep-set eye cubbies (front at z = -25.46!)
    head_cubes.append(cube([-0.74, head_y + 0.46, -25.46], [0.74, head_y + 2.14, -23.19], "dark_skin"))
    # Proud forward-jutting dark outer orbital walls framing each deep socket (front at z = -25.30!)
    _box_sym(head_cubes, 3.38, 4.55, head_y - 1.35, head_y + 2.50, -25.30, -22.6, "dark_skin")
    # Dark lower cheek ledge sitting boldly IN FRONT OF the eyeballs (front at z = -25.48!)
    _box_sym(head_cubes, 0.74, 3.38, head_y - 0.85, head_y + 0.47, -25.48, -23.5, "dark_skin")

    # RECESSED glowing burnt-amber primate eyeballs tucked ~0.68 px INSIDE the dark orbital cubbies (z = -24.73)!
    _box_sym(head_cubes, 0.78, 3.34, head_y + 0.48, head_y + 2.12, -24.60, -23.17, "eye_iris_dark")
    _box_sym(head_cubes, 0.96, 3.16, head_y + 0.54, head_y + 2.00, -24.73, -23.60, "eye_amber")
    # Warm golden lower-amber glow crescent inside the eye socket
    _box_sym(head_cubes, 1.12, 3.00, head_y + 0.56, head_y + 1.12, -24.80, -23.80, "eye_amber_hi")

    # --- TWO-STAGE "DOWN THEN OUT" CHACMA BABOON SNOUT (Matches user's close-up 1:1!) ---
    # Stage A ("COMING DOWN"): Starts IMMEDIATELY beneath the dark lower eye rim (compact primate face!),
    #   sweeping steeply downward at ~46 deg with central spine ridge & flanking cheek walls.
    # Stage B ("JUTTING OUT"): Squared-off horizontal nose block jutting boldly FORWARD (~3.4 px)
    #   with flat top shelf, vertical front nostril face, crisp lip seam, and tight sealed chin!
    m_len = 7.2 * ml
    m_piv = [0.0, head_y - 0.72, -23.8]
    ramp_pitch = mp + 2.0  # ~46 deg crisp downward ramp starting right under the eyes!
    rad_rp = math.radians(ramp_pitch)

    # Core dark tapered muzzle body along the downward ramp
    head_cubes.append(rot_cube(
        [-3.05, m_piv[1] - 2.65, m_piv[2] - m_len * 0.86], [3.05, m_piv[1] + 1.35, m_piv[2] + 1.35],
        "muzzle", rotation=[ramp_pitch, 0.0, 0.0], pivot=m_piv
    ))
    # Stage A: Crisp wide flat-sloped upper nasal ramp starting right beneath the dark eye rim!
    head_cubes.append(rot_cube(
        [-2.35, m_piv[1] + 0.35, m_piv[2] - m_len * 0.88], [2.35, m_piv[1] + 1.65, m_piv[2] + 1.25],
        "muzzle_bridge", rotation=[ramp_pitch, 0.0, 0.0], pivot=m_piv
    ))
    # Subtle raised central nasal spine ridge down the middle of the 46-deg ramp (visible in close-up!)
    head_cubes.append(rot_cube(
        [-0.78, m_piv[1] + 1.18, m_piv[2] - m_len * 0.80], [0.78, m_piv[1] + 1.88, m_piv[2] + 1.44],
        "muzzle_bridge", rotation=[ramp_pitch, 0.0, 0.0], pivot=m_piv
    ))
    # Dark maxillary side walls flanking the sloped ramp down into cheeks
    _box_sym(head_cubes, 2.38, 3.22, m_piv[1] - 0.70, m_piv[1] + 1.20, m_piv[2] - m_len * 0.78, m_piv[2] + 0.9,
             "dark_skin", rot_deg=[ramp_pitch, 0.0, 0.0], piv=[0.0, m_piv[1], m_piv[2]])
    # Dark hairless cheek gussets bridging smoothly from under eye ledge down onto muzzle sides
    _box_sym(head_cubes, 2.65, 4.10, head_y - 4.2, head_y - 0.35, -25.1, -21.8, "dark_skin",
             rot_deg=[10.0, -8.0, 0.0], piv=[3.35, head_y - 2.3, -23.4])

    # Stage B ("JUTTING OUT"): Bold squared-off nose block protruding cleanly FORWARD from ramp bottom!
    nose_y = m_piv[1] - (m_len * 0.70) * math.sin(rad_rp) - 0.80
    nose_z = m_piv[2] - (m_len * 0.70) * math.cos(rad_rp) - 0.25
    nose_piv = [0.0, nose_y, nose_z]
    nose_pitch = 10.0  # nearly horizontal top shelf + bold vertical forward nostril face!

    # Upper nose shelf (top flat plane jutting OUT in front of the steep ramp — signature baboon L-step!)
    head_cubes.append(rot_cube(
        [-2.78, nose_y + 0.42, nose_z - 3.45], [2.78, nose_y + 1.62, nose_z + 1.15],
        "muzzle_bridge", rotation=[nose_pitch, 0.0, 0.0], pivot=nose_piv
    ))
    # Lower nose / upper-lip shelf below nostrils (bold forward-jutting muzzle rim!)
    head_cubes.append(rot_cube(
        [-2.78, nose_y - 2.15, nose_z - 3.42], [2.78, nose_y - 0.90, nose_z + 1.12],
        "muzzle_tip", rotation=[nose_pitch, 0.0, 0.0], pivot=nose_piv
    ))
    # Central nasal septum between the two deep square nostrils
    head_cubes.append(rot_cube(
        [-0.50, nose_y - 0.88, nose_z - 3.40], [0.50, nose_y + 0.40, nose_z + 1.10],
        "muzzle_tip", rotation=[nose_pitch, 0.0, 0.0], pivot=nose_piv
    ))
    # Outer nostril side walls (frame the two deep dark square nostrils on the vertical front face!)
    _box_sym(head_cubes, 1.72, 2.76, nose_y - 0.88, nose_y + 0.40, nose_z - 3.40, nose_z + 1.10,
             "muzzle_tip", rot_deg=[nose_pitch, 0.0, 0.0], piv=nose_piv)
    # Deep charcoal-black recessed square nostril cavities (inset 0.55 px back from front face!)
    _box_sym(head_cubes, 0.52, 1.70, nose_y - 0.86, nose_y + 0.38, nose_z - 2.82, nose_z + 1.06,
             "nostril_void", rot_deg=[nose_pitch, 0.0, 0.0], piv=nose_piv)
    # Crisp dark upper-lip seal bridging snout underside tightly into closed lower jaw!
    head_cubes.append(rot_cube(
        [-2.80, nose_y - 2.65, nose_z - 2.95], [2.80, nose_y - 1.55, nose_z + 3.40],
        "dark_skin", rotation=[nose_pitch + 12.0, 0.0, 0.0], pivot=nose_piv
    ))

    # --- SEALED INTERIOR MOUTH VAULT & GLEAMING UPPER DAGGER CANINES (100% Hidden at Rest!) ---
    head_cubes.append(rot_cube(
        [-1.92, m_piv[1] - 2.05, m_piv[2] - m_len * 0.82], [1.92, m_piv[1] - 1.10, m_piv[2] + 0.40],
        "mouth_dark", rotation=[ramp_pitch, 0.0, 0.0], pivot=m_piv
    ))
    head_cubes.append(rot_cube(
        [-1.72, nose_y - 2.05, nose_z - 2.25], [1.72, nose_y - 1.58, nose_z + 2.30],
        "mouth_pink", rotation=[nose_pitch + 12.0, 0.0, 0.0], pivot=nose_piv
    ))
    # Upper ivory dagger canines (100% enclosed inside closed mandible & behind jutting upper lip!)
    _box_sym(head_cubes, 0.94, 1.44, nose_y - 2.98, nose_y - 1.92, nose_z - 1.95, nose_z - 1.25,
             "tooth_ivory", rot_deg=[nose_pitch + 10.0, 0.0, 0.0], piv=nose_piv)
    head_cubes.append(rot_cube(
        [-0.86, nose_y - 2.48, nose_z - 2.35], [0.86, nose_y - 1.94, nose_z - 1.80],
        "tooth_ivory", rotation=[nose_pitch + 10.0, 0.0, 0.0], pivot=nose_piv
    ))
    _box_sym(head_cubes, 1.04, 1.50, nose_y - 2.46, nose_y - 1.92, nose_z - 0.95, nose_z + 2.10,
             "tooth_ivory", rot_deg=[nose_pitch + 14.0, 0.0, 0.0], piv=nose_piv)

    bones.append({"name": "head", "parent": "neck", "pivot": head_piv, "cubes": head_cubes})

    # -----------------------------------------------------------------------
    # 5B. ARTICULATED FACIAL RIG: DEEP-OVERHANGING BROW VISOR, DEEP EYELIDS & PUPILS, EARS
    # -----------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        # WIDE, FLAT, SUNLIT SUPRAORBITAL BROW BAR jutting 2.2 px IN FRONT OF the deep-set eyes!
        bpiv = [s * 2.90, head_y + 3.28, -23.2]
        bcubes = [
            rot_cube(
                [min(s * 0.02, s * 5.95 * mb), head_y + 2.45, -26.25],
                [max(s * 0.02, s * 5.95 * mb), head_y + 4.25, -20.80],
                "brow_visor", rotation=[-2.0, 0.0, 0.0], pivot=bpiv
            ),
            rot_cube(
                [min(s * 0.05, s * 5.40 * mb), head_y + 4.10, -25.25],
                [max(s * 0.05, s * 5.40 * mb), head_y + 5.70, -20.20],
                "mantle_hi", rotation=[-8.0, 0.0, s * -3.0], pivot=bpiv
            ),
        ]
        bones.append({"name": f"brow_{side}", "parent": "head", "pivot": bpiv, "cubes": bcubes})

        # Articulated upper eyelid recessed inside the eye socket (z = -24.90, flush over eyeball!)
        lpiv = [s * 2.06, head_y + 2.14, -24.70]
        lcubes = [
            cube([min(s * 0.76, s * 3.36), head_y + 1.98, -24.90],
                 [max(s * 0.76, s * 3.36), head_y + 2.46, -23.18], "eyelid_skin"),
        ]
        bones.append({"name": f"lid_{side}", "parent": "head", "pivot": lpiv, "cubes": lcubes})

        # Recessed close binocular dark primate pupil + crisp specular catchlight glint (z = -24.89 / -24.95!)
        ppiv = [s * 2.06, head_y + 1.32, -24.83]
        pcubes = [
            cube([min(s * 1.50, s * 2.56), head_y + 0.90, -24.89],
                 [max(s * 1.50, s * 2.56), head_y + 1.88, -24.20], "pupil_black"),
            cube([min(s * 2.24, s * 2.78), head_y + 1.54, -24.95],
                 [max(s * 2.24, s * 2.78), head_y + 1.96, -24.40], "eye_glint"),
        ]
        bones.append({"name": f"pupil_{side}", "parent": "head", "pivot": ppiv, "cubes": pcubes})

        # Small rounded dark primate ear peeking subtly at the upper temple (Front view!)
        epiv = [s * 6.1 * mb, head_y + 2.8, -17.6]
        ecubes = [
            rot_cube(
                [min(s * 5.6 * mb, s * 7.2 * mb), head_y + 1.4, -18.5],
                [max(s * 5.6 * mb, s * 7.2 * mb), head_y + 4.2, -16.7],
                "dark_skin", rotation=[0.0, s * 16.0, 0.0], pivot=epiv
            ),
            rot_cube(
                [min(s * 6.0 * mb, s * 7.0 * mb), head_y + 1.9, -18.7],
                [max(s * 6.0 * mb, s * 7.0 * mb), head_y + 3.7, -17.7],
                "eye_trough", rotation=[0.0, s * 16.0, 0.0], pivot=epiv
            ),
        ]
        bones.append({"name": f"ear_{side}", "parent": "head", "pivot": epiv, "cubes": ecubes})

    # -----------------------------------------------------------------------
    # 6. TIGHTLY SEALED STEPPED LOWER JAW, LOWER CANINES & FLESHY TONGUE (0-gap closed mouth!)
    # -----------------------------------------------------------------------
    jaw_piv = [0.0, nose_y - 0.50, -22.4]
    jaw_front_z = nose_z - 2.65  # tucked cleanly 0.80 px behind the bold jutting nose tip!
    jaw_cubes = [
        # Main dark lower mandible closing FLUSH against upper lip (0 gap, 0 tooth peek at rest!)
        rot_cube(
            [-2.42, jaw_piv[1] - 2.25, jaw_front_z],
            [ 2.42, jaw_piv[1] + 0.75, jaw_piv[2] + 1.2],
            "dark_skin", rotation=[nose_pitch + 10.0, 0.0, 0.0], pivot=jaw_piv
        ),
        # Lower cheek skin folds for organic wide threat gape
        _box_sym_one(1, 1.85, 2.48, jaw_piv[1] - 0.9, jaw_piv[1] + 1.05, jaw_piv[2] - 4.2, jaw_piv[2] + 0.9,
                     "muzzle", [nose_pitch + 10.0, 0.0, 0.0], jaw_piv),
        _box_sym_one(-1, 1.85, 2.48, jaw_piv[1] - 0.9, jaw_piv[1] + 1.05, jaw_piv[2] - 4.2, jaw_piv[2] + 0.9,
                     "muzzle", [nose_pitch + 10.0, 0.0, 0.0], jaw_piv),
        # Compact chin fur tucked beneath jaw
        rot_cube(
            [-2.65, jaw_piv[1] - 2.75, jaw_piv[2] - 4.5],
            [ 2.65, jaw_piv[1] - 1.05, jaw_piv[2] + 0.8],
            "coat_dark", rotation=[nose_pitch + 8.0, 0.0, 0.0], pivot=jaw_piv
        ),
        # Lower crimson mouth floor (tucked cleanly inside closed jaw)
        rot_cube(
            [-1.78, jaw_piv[1] - 0.85, jaw_front_z + 0.95],
            [ 1.78, jaw_piv[1] - 0.05, jaw_piv[2] + 0.3],
            "mouth_dark", rotation=[nose_pitch + 10.0, 0.0, 0.0], pivot=jaw_piv
        ),
        # Lower ivory front incisors (100% hidden when mouth is shut!)
        rot_cube(
            [-0.84, jaw_piv[1] - 0.35, jaw_front_z + 0.45],
            [ 0.84, jaw_piv[1] + 0.25, jaw_front_z + 0.98],
            "tooth_ivory", rotation=[nose_pitch + 10.0, 0.0, 0.0], pivot=jaw_piv
        ),
        # Lower ivory dagger canines (100% hidden when mouth is shut, gleaming in 64-deg Threat Yawn!)
        _box_sym_one(1, 0.90, 1.38, jaw_piv[1] - 0.32, jaw_piv[1] + 0.88,
                     jaw_front_z + 0.82, jaw_front_z + 1.56,
                     "tooth_ivory", [nose_pitch + 10.0, 0.0, 0.0], jaw_piv),
        _box_sym_one(-1, 0.90, 1.38, jaw_piv[1] - 0.32, jaw_piv[1] + 0.88,
                     jaw_front_z + 0.82, jaw_front_z + 1.56,
                     "tooth_ivory", [nose_pitch + 10.0, 0.0, 0.0], jaw_piv),
    ]
    bones.append({"name": "jaw", "parent": "head", "pivot": jaw_piv, "cubes": jaw_cubes})

    t_piv = [0.0, jaw_piv[1] - 0.45, jaw_piv[2] - 0.8]
    tongue_cubes = [
        rot_cube(
            [-1.22, t_piv[1] - 0.25, jaw_front_z + 1.55],
            [ 1.22, t_piv[1] + 0.48, jaw_piv[2] - 0.2],
            "mouth_pink", rotation=[nose_pitch + 10.0, 0.0, 0.0], pivot=jaw_piv
        ),
    ]
    bones.append({"name": "tongue", "parent": "jaw", "pivot": t_piv, "cubes": tongue_cubes})

    # -----------------------------------------------------------------------
    # 7. SIGNATURE THICK CONTINUOUS 5-BONE "BROKEN-STICK" BABOON TAIL
    # -----------------------------------------------------------------------
    tail_pts = [
        [0.0, hip_y + 4.8,            14.0],
        [0.0, hip_y + 11.2 * ta,      15.4 + 0.4 * ta],
        [0.0, hip_y + 14.6 * ta,      19.8 + 0.8 * ta],
        [0.0, hip_y + 12.8 * ta,      24.0 + 1.2 * ta],
        [0.0, hip_y +  5.8 * ta,      25.2 + 1.4 * ta],
        [0.0, hip_y -  2.6 * ta,      24.8 + 1.2 * ta],
    ]
    tail_r = [2.20, 2.02, 1.88, 1.72, 1.58, 1.40]
    for i in range(5):
        p0 = tail_pts[i]
        p1 = tail_pts[i + 1]
        dx, dy, dz = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
        L = math.sqrt(dx * dx + dy * dy + dz * dz)
        rm = 0.5 * (tail_r[i] + tail_r[i + 1])
        pitch = math.degrees(math.atan2(dy, dz))
        tcubes = [
            rot_cube(
                [-rm, p0[1] - rm, p0[2] - 0.85],
                [ rm, p0[1] + rm, p0[2] + L + 0.85],
                "tail_fur" if i < 4 else "coat_dark",
                rotation=[pitch, 0.0, 0.0], pivot=p0
            )
        ]
        if i == 0:
            tcubes.append(rot_cube(
                [-1.60, p0[1] + 0.6, p0[2] + 0.2], [1.60, p0[1] + 2.60, p0[2] + L * 0.85],
                "coat_upper", rotation=[pitch, 0.0, 0.0], pivot=p0
            ))
        elif i == 4:
            tcubes.append(rot_cube(
                [-1.68, p0[1] - 1.68, p0[2] + L * 0.55], [1.68, p0[1] + 1.68, p0[2] + L + 1.35],
                "coat_dark", rotation=[pitch, 0.0, 0.0], pivot=p0
            ))
        bones.append({
            "name": f"tail_{i + 1}",
            "parent": "hips" if i == 0 else f"tail_{i}",
            "pivot": p0,
            "cubes": tcubes,
        })

    # -----------------------------------------------------------------------
    # 8. STRAIGHT, PROUD PRIMATE ARMS + SHAGGY SLEEVES + 5-DIGIT GRASPING HANDS
    # -----------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        # Straight gentle forward primate arm column (~7 deg slant, NO dog elbow kink!)
        sh_p = [s * 7.4,  24.8 * ll + (bs - 1.0) * 1.8, -10.4]
        el_p = [s * 7.0,  14.0 * ll,                    -11.6]
        wr_p = [s * 6.6,   2.6,                         -13.2]

        ua_cubes = []
        _seg_limb(ua_cubes, sh_p, el_p, 3.25 * mb, 3.60 * mb, 2.70, 2.95, "mantle_mid", steps=2, pad_start=1.6, pad_end=1.0)
        ua_cubes.append(rot_cube(
            [min(s * 6.6, s * 10.6 * mb), el_p[1] + 0.6, sh_p[2] - 3.6],
            [max(s * 6.6, s * 10.6 * mb), sh_p[1] + 2.0, sh_p[2] + 3.2],
            "mantle_hi", rotation=[6.0, 0.0, s * -8.0], pivot=[s * 8.6, 0.5 * (sh_p[1] + el_p[1]) + 1.0, sh_p[2]]
        ))
        ua_cubes.append(rot_cube(
            [min(s * 8.2, s * 11.2 * mb), el_p[1] + 4.4, sh_p[2] - 3.0],
            [max(s * 8.2, s * 11.2 * mb), sh_p[1] + 0.6, sh_p[2] + 1.8],
            "mantle_tip", rotation=[10.0, s * -10.0, s * -14.0], pivot=[s * 9.7 * mb, sh_p[1] - 1.2, sh_p[2] - 0.6]
        ))
        ua_cubes.append(rot_cube(
            [min(s * 7.4, s * 10.2 * mb), el_p[1] - 0.6, el_p[2] - 2.5],
            [max(s * 7.4, s * 10.2 * mb), el_p[1] + 5.4, el_p[2] + 2.5],
            "mantle_mid", rotation=[8.0, s * -8.0, s * -10.0], pivot=[s * 8.8 * mb, el_p[1] + 3.0, el_p[2]]
        ))
        bones.append({"name": f"arm_{side}_upper", "parent": "chest", "pivot": sh_p, "cubes": ua_cubes})

        fa_cubes = []
        _seg_limb(fa_cubes, el_p, wr_p, 2.65, 2.80, 2.15, 2.28, "limb_lower", steps=2, pad_start=1.0, pad_end=0.8)
        fa_cubes.append(rot_cube(
            [el_p[0] - 2.20, wr_p[1] + 3.2, el_p[2] + 0.4],
            [el_p[0] + 2.20, el_p[1] + 1.2, el_p[2] + 2.9],
            "coat_mid", rotation=[-8.0, 0.0, 0.0], pivot=[el_p[0], 0.5 * (el_p[1] + wr_p[1]) + 1.6, el_p[2] + 1.6]
        ))
        fa_cubes.append(rot_cube(
            [min(el_p[0] + s * 1.0, el_p[0] + s * 2.9), wr_p[1] + 5.2, el_p[2] - 2.2],
            [max(el_p[0] + s * 1.0, el_p[0] + s * 2.9), el_p[1] + 0.6, el_p[2] + 2.1],
            "coat_upper", rotation=[-8.0, 0.0, s * -8.0], pivot=[el_p[0] + s * 2.0, el_p[1] - 2.2, el_p[2]]
        ))
        bones.append({"name": f"arm_{side}_fore", "parent": f"arm_{side}_upper", "pivot": el_p, "cubes": fa_cubes})

        # Grasping Dark Hand Palm + Opposable Thumb (grounded strictly at y = 0.000!)
        hd_cubes = [
            cube([wr_p[0] - 2.40, 0.0, wr_p[2] - 2.35], [wr_p[0] + 2.40, 2.80, wr_p[2] + 1.75], "dark_skin"),
            cube([wr_p[0] - 2.30, 1.92, wr_p[2] - 2.60], [wr_p[0] + 2.30, 2.90, wr_p[2] - 0.80], "muzzle"),
            rot_cube(
                [min(wr_p[0] - s * 2.42, wr_p[0] - s * 4.05), 0.02, wr_p[2] - 3.55],
                [max(wr_p[0] - s * 2.42, wr_p[0] - s * 4.05), 1.58, wr_p[2] - 1.25],
                "dark_skin", rotation=[0.0, s * 28.0, 0.0],
                pivot=[wr_p[0] - s * 2.44, 0.80, wr_p[2] - 1.85]
            ),
            rot_cube(
                [min(wr_p[0] - s * 3.38, wr_p[0] - s * 4.00), 1.36, wr_p[2] - 3.48],
                [max(wr_p[0] - s * 3.38, wr_p[0] - s * 4.00), 1.64, wr_p[2] - 2.65],
                "nail_slate", rotation=[0.0, s * 28.0, 0.0],
                pivot=[wr_p[0] - s * 2.44, 0.80, wr_p[2] - 1.85]
            ),
        ]
        bones.append({"name": f"arm_{side}_hand", "parent": f"arm_{side}_fore", "pivot": wr_p, "cubes": hd_cubes})

        # 4 Individually Sculpted Curlable Fingers (`arm_*_fingers`)
        fpiv = [wr_p[0], 1.65, wr_p[2] - 2.38]
        f_cubes = []
        for fx_off, fw, flen in ((-1.78, 0.86, 2.85), (-0.60, 0.90, 3.25), (0.58, 0.90, 3.30), (1.78, 0.86, 2.95)):
            fx = wr_p[0] + s * fx_off
            z_end = wr_p[2] - 2.40 - flen
            f_cubes.append(cube([fx - fw * 0.5, 0.0, z_end], [fx + fw * 0.5, 1.90, wr_p[2] - 2.40], "dark_skin"))
            f_cubes.append(cube([fx - fw * 0.44, 1.70, z_end + flen * 0.35], [fx + fw * 0.44, 2.20, wr_p[2] - 2.42], "muzzle"))
            f_cubes.append(cube([fx - fw * 0.38, 1.70, z_end + 0.06], [fx + fw * 0.38, 1.98, z_end + 0.88], "nail_slate"))
        bones.append({"name": f"arm_{side}_fingers", "parent": f"arm_{side}_hand", "pivot": fpiv, "cubes": f_cubes})

    # -----------------------------------------------------------------------
    # 9. TRUE PRIMATE HIND LEGS (Thick vertical-ish thigh + ~19 deg muscular monkey shin!)
    #    Eliminates the 37 deg backward-kicked wolf/dog hock completely!
    # -----------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        hp_p = [s * 5.7,  22.6 * ll,  11.8]
        kn_p = [s * 6.0,  12.6 * ll,  11.4]
        an_p = [s * 6.0,   2.6,       15.0]  # ~19.8 deg muscular primate calf (vs old 37 deg dog hock!)

        th_cubes = []
        _seg_limb(th_cubes, hp_p, kn_p, 3.35, 4.55, 2.90, 3.65, "coat_rear", steps=2, pad_start=1.6, pad_end=1.1)
        th_cubes.append(rot_cube(
            [min(s * 5.0, s * 8.9), kn_p[1] + 1.0, hp_p[2] - 4.3],
            [max(s * 5.0, s * 8.9), hp_p[1] + 3.0, hp_p[2] + 3.8],
            "coat_rear", rotation=[-6.0, 0.0, s * 4.0], pivot=[s * 7.0, 0.5 * (hp_p[1] + kn_p[1]) + 1.5, hp_p[2] - 0.2]
        ))
        th_cubes.append(rot_cube(
            [min(s * 6.2, s * 9.2), kn_p[1] + 2.6, hp_p[2] - 3.6],
            [max(s * 6.2, s * 9.2), hp_p[1] + 1.4, hp_p[2] + 1.6],
            "coat_upper", rotation=[-10.0, s * -6.0, s * -8.0], pivot=[s * 7.7, hp_p[1] - 2.4, hp_p[2] - 1.0]
        ))
        bones.append({"name": f"leg_{side}_thigh", "parent": "hips", "pivot": hp_p, "cubes": th_cubes})

        # Strong muscular primate shin dropping solidly down onto grounded foot
        shn_cubes = []
        _seg_limb(shn_cubes, kn_p, an_p, 2.80, 3.25, 2.25, 2.55, "limb_lower", steps=2, pad_start=1.1, pad_end=0.8)
        shn_cubes.append(rot_cube(
            [min(kn_p[0] + s * 0.8, kn_p[0] + s * 2.8), an_p[1] + 5.0, kn_p[2] - 1.0],
            [max(kn_p[0] + s * 0.8, kn_p[0] + s * 2.8), kn_p[1] + 0.8, kn_p[2] + 3.2],
            "coat_rear", rotation=[18.0, 0.0, s * -6.0], pivot=[kn_p[0] + s * 1.8, kn_p[1] - 2.2, kn_p[2] + 1.0]
        ))
        bones.append({"name": f"leg_{side}_shin", "parent": f"leg_{side}_thigh", "pivot": kn_p, "cubes": shn_cubes})

        # Broad Plantigrade 5-Toe Grasping Hind Foot (grounded strictly at y = 0.000!)
        ft_cubes = [
            cube([an_p[0] - 2.35, 0.0, an_p[2] - 3.30], [an_p[0] + 2.35, 2.75, an_p[2] + 1.90], "dark_skin"),
            cube([an_p[0] - 2.20, 1.85, an_p[2] - 3.50], [an_p[0] + 2.20, 2.85, an_p[2] - 1.35], "muzzle"),
            rot_cube(
                [min(an_p[0] - s * 2.38, an_p[0] - s * 3.95), 0.02, an_p[2] - 4.35],
                [max(an_p[0] - s * 2.38, an_p[0] - s * 3.95), 1.52, an_p[2] - 2.05],
                "dark_skin", rotation=[0.0, s * 28.0, 0.0],
                pivot=[an_p[0] - s * 2.40, 0.76, an_p[2] - 2.65]
            ),
        ]
        for tx_off, tw, tlen in ((-1.74, 0.84, 2.65), (-0.58, 0.88, 3.00), (0.58, 0.88, 3.05), (1.74, 0.84, 2.75)):
            tx = an_p[0] + s * tx_off
            z_end = an_p[2] - 3.34 - tlen
            ft_cubes.append(cube([tx - tw * 0.5, 0.0, z_end], [tx + tw * 0.5, 1.82, an_p[2] - 3.34], "dark_skin"))
            ft_cubes.append(cube([tx - tw * 0.36, 1.62, z_end + 0.06], [tx + tw * 0.36, 1.90, z_end + 0.82], "nail_slate"))
        bones.append({"name": f"leg_{side}_foot", "parent": f"leg_{side}_shin", "pivot": an_p, "cubes": ft_cubes})

    return bones


# ---------------------------------------------------------------------------
# Stage 3 Sculpted Studio Clay Palette (Accurate Reference Tones)
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "mantle_tip":    (206, 174, 136),  # #ceae88 pale sunlit sand/cream shaggy tips
    "brow_visor":    (198, 166, 130),  # wide sunlit pale-buff supraorbital brow bar
    "mantle_hi":     (172, 146, 112),  # #a78f6d grizzled khaki-buff mantle
    "mantle_mid":    (144, 116,  86),  # earthy olive-brown coat
    "mantle_base":   (128, 100,  72),  # deeper shoulder under-mass
    "coat_upper":    (150, 122,  92),  # back fur
    "coat_mid":      (132, 102,  74),  # #846344 torso/waist fur
    "coat_rear":     (116,  90,  68),  # lean hindquarters
    "coat_dark":     ( 94,  74,  60),  # #694f40 undercoat / chin / tail tip
    "tail_fur":      (124,  98,  74),  # broken-stick tail
    "limb_lower":    (101,  84,  77),  # #65544d dusty slate-brown forearms & shins
    "muzzle":        ( 86,  72,  66),  # dark hairless primate muzzle
    "muzzle_bridge": (106,  92,  84),  # crisp sloped maxillary nasal bridge
    "muzzle_tip":    ( 74,  62,  58),  # squared forward-facing nostril tip pad
    "nostril_void":  ( 28,  23,  22),  # deep recessed dark nostril cavities
    "dark_skin":     ( 66,  55,  53),  # #423735 dark primate face skin, hands, feet
    "nail_slate":    ( 96,  84,  78),  # subtle dark-slate primate fingernails
    "eye_trough":    ( 36,  30,  28),  # deep shadowed orbital recess under brow visor
    "eyelid_skin":   ( 88,  74,  64),  # hooded upper eyelid rim
    "eye_iris_dark": (148,  84,  24),  # rich deep chestnut-amber outer iris ring
    "eye_amber":     (198, 122,  36),  # warm glowing burnt-amber primate iris
    "eye_amber_hi":  (228, 154,  54),  # lower-iris warm golden glow
    "pupil_black":   ( 20,  14,  11),  # deep espresso-black primate pupil
    "eye_glint":     (252, 240, 222),  # crisp bright specular eye catchlight!
    "callosity":     (160, 104, 110),  # #9b6469 muted rose-mauve callosity base
    "callosity_hi":  (186, 124, 128),  # #b77b7d dusty rose pink cushion highlight
    "mouth_dark":    ( 94,  30,  38),  # deep wine-crimson oral vault
    "mouth_pink":    (176,  88,  98),  # fleshy rose-pink tongue & gums
    "tooth_ivory":   (240, 234, 222),  # gleaming ivory dagger canines & incisors
}

FACE_SHADE = {
    "up": 1.08, "down": 0.78, "north": 0.98, "south": 0.90, "east": 0.94, "west": 0.94,
}


def paint_baboon_plain(box, face, x, y, z):
    part = box.get("_part", "coat_mid")
    base = PLAIN_COLORS.get(part, (132, 102, 74))
    if part in ("eye_glint", "pupil_black", "eye_amber", "eye_amber_hi", "eye_iris_dark", "tooth_ivory", "nostril_void"):
        return base
    f = FACE_SHADE.get(face, 0.95)
    n = 0.97 + 0.06 * hash3(int(x * 2), int(y * 2), int(z * 2))
    return tuple(max(0, min(255, int(c * f * n))) for c in base)


def paint_baboon(box, face, x, y, z):
    return paint_baboon_plain(box, face, x, y, z)


# ---------------------------------------------------------------------------
# Diagnostics & Workshop Hooks
# ---------------------------------------------------------------------------
def world_bounds(bones):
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


def check_mouth_sealed(bones):
    outer_mn, outer_mx = [1e9, 1e9, 1e9], [-1e9, -1e9, -1e9]
    inner_pts = []
    for b in bones:
        if b["name"] not in ("head", "jaw", "tongue"):
            continue
        for c in b.get("cubes", []):
            part = c.get("_part", "")
            o, sz = c["origin"], c["size"]
            crot = c.get("rotation")
            cm = euler(crot) if crot else None
            cpiv = c.get("pivot", [o[i] + sz[i] * 0.5 for i in range(3)])
            pts = []
            for ix in (0, 1):
                for iy in (0, 1):
                    for iz in (0, 1):
                        pt = [o[0] + ix * sz[0], o[1] + iy * sz[1], o[2] + iz * sz[2]]
                        if cm is not None:
                            pt = vadd(cpiv, mat_vec(cm, vsub(pt, cpiv)))
                        pts.append(pt)
            if part in ("muzzle", "muzzle_tip", "dark_skin") and min(p[2] for p in pts) < -22.5:
                for p in pts:
                    for k in range(3):
                        outer_mn[k] = min(outer_mn[k], p[k])
                        outer_mx[k] = max(outer_mx[k], p[k])
            elif part in ("mouth_dark", "mouth_pink", "tooth_ivory"):
                for p in pts:
                    inner_pts.append((b["name"], part, p))
    pokes = []
    for bn, part, p in inner_pts:
        if (p[0] < outer_mn[0] + 0.05 or p[0] > outer_mx[0] - 0.05 or
                p[1] < outer_mn[1] + 0.05 or p[2] < outer_mn[2] + 0.05):
            pokes.append((bn, part, [round(v, 2) for v in p]))
    return pokes


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_baboon)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    pokes = check_mouth_sealed(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w_px, h_px, l_px = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    print(f"Chacma Baboon — Stage 3 v4 Primate Reshape ({WORKSHOP_LOOK}):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes} / 400, Face clashes: {len(clashes)}, Mouth pokes: {len(pokes)}")
    if clashes:
        for cl in clashes[:12]:
            print("  CLASH:", cl)
    if pokes:
        for pk in pokes[:8]:
            print("  MOUTH POKE:", pk)
    print(f"  Bounds (model px): X=[{mn[0]:.2f}, {mx[0]:.2f}] W={w_px:.2f}px ({w_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Y=[{mn[1]:.2f}, {mx[1]:.2f}] H={h_px:.2f}px ({h_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Z=[{mn[2]:.2f}, {mx[2]:.2f}] L={l_px:.2f}px ({l_px * MODEL_SCALE / 16:.3f}b)")
    print(f"  Side W/H ratio: {l_px / h_px:.3f} (ref 1.538)  |  Front W/H: {w_px / h_px:.3f} (ref 0.636)")
    print("  Hands & feet min-Y:", {k: v for k, v in bmin.items() if any(t in k for t in ("hand", "fingers", "foot"))})


if __name__ == "__main__":
    main()
