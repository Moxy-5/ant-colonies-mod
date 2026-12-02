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
    cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png, geo, write_assets,
    face_clashes, euler, mat_mul, mat_vec, vadd, vsub, vlen, world_point,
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
WORKSHOP_LOOK  = "rich" # "plain" = Stage 3 sculpted clay; "rich" = Stage 4 pixel art

TEXELS = 2.5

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


_VOX_SEQ = [0]


def _vstrip_sym(cubes, x0, x1, y0, y1, z0, z1, part, tilt_x=0.0, yaw_y=0.0):
    """Axis-aligned (or cleanly uniform-angled) thin symmetric voxel fur strip with micro-stagger for 0 clashes."""
    _VOX_SEQ[0] += 1
    e = (_VOX_SEQ[0] * 0.0023) + 0.004
    for s in (1, -1):
        ax0 = x0 + e
        ax1 = x1 + e * 1.3
        lo_x = min(s * ax0, s * ax1)
        hi_x = max(s * ax0, s * ax1)
        lo = [lo_x, y0 + e * 0.9, z0 - e * 0.7]
        hi = [hi_x, y1 - e * 0.6, z1 + e * 1.1]
        if abs(tilt_x) < 1e-4 and abs(yaw_y) < 1e-4:
            cubes.append(cube(lo, hi, part))
        else:
            piv = [s * 0.5 * (ax0 + ax1), 0.5 * (y0 + y1), 0.5 * (z0 + z1)]
            cubes.append(rot_cube(lo, hi, part, rotation=[tilt_x, s * yaw_y, 0.0], pivot=piv))


def _hstep(cubes, hw, y0, y1, z0, z1, part):
    """Axis-aligned horizontal voxel fur terrace spanning [-hw, +hw] with micro-stagger for 0 clashes."""
    _VOX_SEQ[0] += 1
    e = (_VOX_SEQ[0] * 0.0023) + 0.004
    cubes.append(cube([-hw - e * 0.8, y0 + e * 0.7, z0 - e * 0.6],
                      [ hw + e * 0.8, y1 - e * 0.5, z1 + e * 0.9], part))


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
    _VOX_SEQ[0] = 0
    mb = MANE_BULK
    ml = MUZZLE_LEN
    mp = MUZZLE_PITCH
    bs = BACK_SLOPE
    ll = LEG_LEN
    ta = TAIL_ARCH

    # Measured Reference Side View heights (40.0 px crown peak):
    # - Crown & upper nape peak: 40.0 px -> crisp 6-step horizontal terrace slope -> 31.5 px flat back
    # - Lean athletic high belly: 16.0 - 17.2 px off ground
    hip_y   = 23.4 * ll
    waist_y = 24.2 * ll
    chest_y = 25.8 * ll + (bs - 1.0) * 2.2
    neck_y  = 29.8 * ll + (bs - 1.0) * 3.0
    head_y  = 31.8 * ll + (bs - 1.0) * 3.5

    bones = []
    bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # -----------------------------------------------------------------------
    # 1. HIPS / PELVIS + FLUSH INTEGRATED TWIN ISCHIAL CALLOSITIES (Actual Rump Anatomy!)
    # -----------------------------------------------------------------------
    hips_piv = [0.0, hip_y, 10.6]
    hips_cubes = []
    _chamfer_z(hips_cubes, 6.4, 12.8, hip_y + 1.0, 5.5, 5.1, "coat_rear", jitter=1.0)
    # Rear pelvis core stops cleanly at z=15.6 so the callosities ARE the rear contour of the rump (not glued on!)
    _chamfer_z(hips_cubes, 12.6, 15.6, hip_y + 0.55, 5.0, 4.7, "coat_rear", jitter=2.0)
    # Crisp level upper rump terrace overhanging cleanly over the top of the callosities into tail base!
    _hstep(hips_cubes, 4.6, hip_y + 5.2, hip_y + 7.9, 7.8, 16.5, "coat_upper")
    _hstep(hips_cubes, 3.6, hip_y + 6.5, hip_y + 8.1, 8.6, 15.0, "mantle_hi")
    # Stepped upper-rear fur shelf framing the top edge of the pink callosity pads
    _hstep(hips_cubes, 4.9, hip_y + 4.1, hip_y + 5.7, 12.6, 16.7, "coat_rear")

    # Vertical orthogonal haunch & thigh-junction fur strips wrapping seamlessly AROUND the pink rump skin!
    for (x0, x1, y0, y1, z0, z1, pt) in (
        (4.2, 5.9, hip_y - 3.6, hip_y + 6.2,  7.4, 10.4, "coat_upper"),
        (4.4, 6.3, hip_y - 4.4, hip_y + 5.8, 10.0, 12.8, "coat_rear"),
        (4.3, 6.1, hip_y - 4.8, hip_y + 5.4, 12.4, 14.3, "coat_rear"),
        # Lower rear haunch fur directly beneath the callosities blending flush into upper thigh!
        (2.4, 5.7, hip_y - 5.2, hip_y - 1.8, 13.4, 16.4, "coat_rear"),
        (0.6, 3.2, hip_y - 4.6, hip_y - 2.4, 13.8, 16.0, "coat_dark"),
        # Upper-outer haunch fur overhanging the upper-side corner of the pink skin
        (4.8, 6.5, hip_y + 1.2, hip_y + 6.8,  8.8, 12.2, "mantle_mid"),
        (4.6, 6.4, hip_y + 2.4, hip_y + 6.2, 11.8, 14.6, "coat_upper"),
        (4.0, 5.8, hip_y + 3.6, hip_y + 5.8, 14.0, 16.2, "coat_rear"),
    ):
        _vstrip_sym(hips_cubes, x0, x1, y0, y1, z0, z1, pt)

    # FLUSH INTEGRATED TWIN DUSTY-ROSE ISCHIAL CALLOSITIES (Part of the actual rump, flush with thighs!)
    # 1. Outer-corner pink wrap (visible cleanly from Side & Hero 3/4, completely flush inside haunch line!)
    _vstrip_sym(hips_cubes, 3.6, 5.55, hip_y - 1.7, hip_y + 4.1, 13.8, 16.6, "callosity")
    # 2. Main twin buttocks forming the actual rear face of the pelvis (z = 14.4..17.1)
    _vstrip_sym(hips_cubes, 0.34, 4.95, hip_y - 2.2, hip_y + 4.3, 14.4, 17.1, "callosity")
    # 3. Gentle rounded central cushion pad (+0.45 px proud only — organic fullness, zero "backpack" look!)
    _vstrip_sym(hips_cubes, 0.72, 4.30, hip_y - 1.4, hip_y + 3.6, 15.6, 17.55, "callosity_hi")
    # 4. Smooth lower ischial sitting-curve tucking naturally into the back of the thighs
    _vstrip_sym(hips_cubes, 0.65, 4.05, hip_y - 3.0, hip_y - 1.2, 14.2, 16.65, "callosity")
    # Subtle shadowed inner gluteal cleft (warm deep rose-charcoal, recessed flush between the twin pads)
    hips_cubes.append(cube([-0.36, hip_y - 2.3, 14.8], [0.36, hip_y + 4.0, 16.72], "callosity_cleft"))

    bones.append({"name": "hips", "parent": "root", "pivot": hips_piv, "cubes": hips_cubes})

    # -----------------------------------------------------------------------
    # 2. WAIST (Sleek, athletic, FLAT 31.5 px level back + high belly + vertical flank strips!)
    # -----------------------------------------------------------------------
    waist_piv = [0.0, waist_y, 7.0]
    waist_cubes = []
    # Core lean level primate torso (top ~30.6 px, belly cleanly high at ~17.6 px!)
    waist_cubes.append(cube([-5.1, waist_y - 6.6, -1.6], [5.1, waist_y + 6.4, 8.2], "coat_mid"))
    # Deep shadowed warm-umber underbelly tuck
    waist_cubes.append(cube([-4.3, waist_y - 7.4, -1.2], [4.3, waist_y - 5.2, 7.6], "coat_dark"))
    # Crisp flat horizontal level back terraces (exact measured 31.5 px flat dorsal line!)
    _hstep(waist_cubes, 4.7, waist_y + 5.4, waist_y + 7.2, -1.4, 8.0, "coat_upper")
    _hstep(waist_cubes, 3.9, waist_y + 6.4, waist_y + 7.4, -0.6, 7.8, "mantle_hi")
    # Rear step of shoulder nape fading smoothly onto the front of the flat back
    _hstep(waist_cubes, 5.2 * mb, waist_y + 5.8, waist_y + 8.3, -2.6, 1.4, "mantle_hi")
    _hstep(waist_cubes, 4.4 * mb, waist_y + 7.0, waist_y + 8.6, -2.8, 0.2, "mantle_tip")

    # Orthogonal vertical staggered flank fur strips along waist (matching neck/shoulder voxel density!)
    for (x0, x1, y0, y1, z0, z1, pt) in (
        # Upper-mid flank row
        (4.5, 6.4, waist_y - 2.4, waist_y + 6.6, -2.0, 0.6, "mantle_mid"),
        (4.4, 6.1, waist_y - 3.6, waist_y + 6.3,  0.2, 2.8, "coat_upper"),
        (4.4, 6.0, waist_y - 3.0, waist_y + 6.1,  2.4, 5.0, "coat_upper"),
        (4.4, 5.9, waist_y - 3.8, waist_y + 5.9,  4.6, 7.4, "coat_mid"),
        # Lower flank / belly-fringe row (clean staggered vertical hem at ~17-19 px!)
        (4.3, 5.8, waist_y - 6.8, waist_y + 1.4, -1.6, 1.0, "coat_mid"),
        (4.2, 5.6, waist_y - 6.4, waist_y + 1.0,  0.8, 3.4, "coat_dark"),
        (4.2, 5.6, waist_y - 6.9, waist_y + 0.8,  3.0, 5.6, "coat_mid"),
        (4.2, 5.5, waist_y - 6.2, waist_y + 0.6,  5.2, 7.8, "coat_rear"),
        # Outer upper-flank sunlit highlight locks
        (5.2, 6.6, waist_y + 1.0, waist_y + 6.8, -1.8, 0.2, "mantle_hi"),
        (5.0, 6.3, waist_y + 0.6, waist_y + 6.0,  1.4, 3.8, "mantle_mid"),
    ):
        _vstrip_sym(waist_cubes, x0, x1, y0, y1, z0, z1, pt)

    bones.append({"name": "waist", "parent": "hips", "pivot": waist_piv, "cubes": waist_cubes})

    # -----------------------------------------------------------------------
    # 3. CHEST & DENSE ORTHOGONAL SHAGGY SHOULDER CAPE
    #    Measured horizontal nape stair-steps: 38.3 -> 36.5 -> 34.2 -> 32.6 -> 31.5 px!
    #    Dense strictly-vertical thin staggered fur strips draping down neck/shoulders/flank!
    # -----------------------------------------------------------------------
    chest_piv = [0.0, chest_y, -1.2]
    chest_cubes = []
    # Core solid ribcage & lean shadowed sternum (belly high at ~16.6 px, clean throat undercut!)
    chest_cubes.append(cube([-6.2 * mb, chest_y - 7.0, -13.2], [6.2 * mb, chest_y + 6.2, -0.4], "mantle_base"))
    chest_cubes.append(cube([-4.8 * mb, chest_y - 9.05, -11.6], [4.8 * mb, chest_y - 6.22, -0.8], "coat_dark"))

    # --- 6 CRISP HORIZONTAL NAPE-TO-BACK STAIR-STEP TERRACES (0 deg! Measured Reference Profile!) ---
    # S1..S6 step cleanly from 38.4 px behind neck peak down to 31.5 px flat back!
    bs_off = (bs - 1.0) * 2.4
    for (hw, y0, y1, z0, z1, pt) in (
        (4.9 * mb, chest_y + 10.6 + bs_off, chest_y + 12.6 + bs_off, -13.8, -8.2, "mantle_tip"),  # ~38.4 px
        (5.5 * mb, chest_y +  9.2 + bs_off, chest_y + 11.0 + bs_off, -13.6, -6.2, "mantle_tip"),  # ~36.8 px
        (5.9 * mb, chest_y +  7.8 + bs_off, chest_y +  9.6 + bs_off, -13.2, -4.0, "mantle_hi"),   # ~35.4 px
        (6.2 * mb, chest_y +  6.4 + bs_off, chest_y +  8.2 + bs_off, -12.6, -1.8, "mantle_hi"),   # ~34.0 px
        (6.0 * mb, chest_y +  5.2 + bs_off, chest_y +  6.8 + bs_off, -11.8,  0.2, "mantle_mid"),  # ~32.6 px
    ):
        _hstep(chest_cubes, hw, y0, y1, z0, z1, pt)

    # Fine horizontal side-feather nape locks stepping outward along the upper shoulder slope!
    for (x0, x1, y0, y1, z0, z1, pt) in (
        (4.4 * mb, 6.2 * mb, chest_y + 9.4 + bs_off, chest_y + 11.3 + bs_off, -13.2, -7.6, "mantle_tip"),
        (4.8 * mb, 6.9 * mb, chest_y + 7.9 + bs_off, chest_y +  9.8 + bs_off, -13.0, -5.6, "mantle_hi"),
        (5.2 * mb, 7.5 * mb, chest_y + 6.4 + bs_off, chest_y +  8.3 + bs_off, -12.8, -3.4, "mantle_tip"),
        (5.2 * mb, 7.3 * mb, chest_y + 5.0 + bs_off, chest_y +  6.8 + bs_off, -12.0, -1.2, "mantle_hi"),
        (4.8 * mb, 6.8 * mb, chest_y + 3.8 + bs_off, chest_y +  5.6 + bs_off, -10.4,  0.4, "mantle_mid"),
    ):
        _vstrip_sym(chest_cubes, x0, x1, y0, y1, z0, z1, pt)

    # --- DENSE VERTICAL SHAGGY SHOULDER CAPE CURTAIN (Strictly 0-deg vertical staggered mini-voxels!) ---
    # Tier 1: High shoulder-crest vertical locks cascading smoothly from the nape terraces down over shoulders
    for (x0, x1, y0, y1, z0, z1, pt) in (
        (5.8 * mb, 8.0 * mb, chest_y + 1.2, chest_y + 8.6 + bs_off, -13.4, -11.4, "mantle_tip"),
        (6.0 * mb, 8.6 * mb, chest_y - 0.6, chest_y + 7.8 + bs_off, -11.6,  -9.4, "mantle_hi"),
        (6.0 * mb, 8.4 * mb, chest_y - 1.4, chest_y + 6.8 + bs_off,  -9.6,  -7.4, "mantle_tip"),
        (5.8 * mb, 8.0 * mb, chest_y - 2.0, chest_y + 5.8 + bs_off,  -7.6,  -5.4, "mantle_hi"),
        (5.5 * mb, 7.5 * mb, chest_y - 2.4, chest_y + 5.0 + bs_off,  -5.6,  -3.4, "mantle_mid"),
        (5.2 * mb, 6.9 * mb, chest_y - 2.0, chest_y + 4.4 + bs_off,  -3.6,  -1.4, "mantle_mid"),
    ):
        _vstrip_sym(chest_cubes, x0, x1, y0, y1, z0, z1, pt)

    # Tier 2: Outer mid-mantle vertical fur strips (broad masculine shoulders matching Front W/H=0.63!)
    for (x0, x1, y0, y1, z0, z1, pt) in (
        (7.4 * mb, 10.6 * mb, chest_y - 3.6, chest_y + 5.4, -12.8, -10.6, "mantle_hi"),
        (7.8 * mb, 11.0 * mb, chest_y - 4.8, chest_y + 4.8, -10.8,  -8.6, "mantle_tip"),
        (7.2 * mb, 10.2 * mb, chest_y - 5.4, chest_y + 4.0,  -8.8,  -6.6, "mantle_hi"),
        (6.4 * mb,  9.0 * mb, chest_y - 6.0, chest_y + 3.4,  -6.8,  -4.6, "mantle_mid"),
        (5.8 * mb,  8.0 * mb, chest_y - 5.6, chest_y + 2.8,  -4.8,  -2.6, "mantle_mid"),
        (5.2 * mb,  7.0 * mb, chest_y - 5.2, chest_y + 2.2,  -2.8,  -0.6, "coat_upper"),
    ):
        _vstrip_sym(chest_cubes, x0, x1, y0, y1, z0, z1, pt)

    # Tier 2B: Proud outer-shoulder sunlit fur locks giving full plush male baboon silhouette!
    for (x0, x1, y0, y1, z0, z1, pt) in (
        (9.2 * mb, 11.8 * mb, chest_y - 2.6, chest_y + 4.0, -11.8, -9.6, "mantle_tip"),
        (8.8 * mb, 11.4 * mb, chest_y - 4.2, chest_y + 2.8,  -9.8, -7.6, "mantle_hi"),
        (8.0 * mb, 10.4 * mb, chest_y - 4.8, chest_y + 1.8,  -7.8, -5.6, "mantle_tip"),
        (7.0 * mb,  9.2 * mb, chest_y - 5.2, chest_y + 1.4,  -5.8, -3.6, "mantle_hi"),
    ):
        _vstrip_sym(chest_cubes, x0, x1, y0, y1, z0, z1, pt)

    # Tier 3: Lower flank curtain & clean shadowed hem stepping down to belly line (~17-19 px)
    for (x0, x1, y0, y1, z0, z1, pt) in (
        (5.2 * mb, 7.0 * mb, chest_y - 7.8, chest_y - 1.2, -11.4, -9.2, "mantle_mid"),
        (5.0 * mb, 6.8 * mb, chest_y - 8.4, chest_y - 1.8,  -9.4, -7.0, "coat_mid"),
        (4.8 * mb, 6.5 * mb, chest_y - 8.0, chest_y - 2.0,  -7.2, -4.8, "coat_dark"),
        (4.6 * mb, 6.2 * mb, chest_y - 8.2, chest_y - 2.2,  -5.0, -2.6, "coat_mid"),
        (4.4 * mb, 5.9 * mb, chest_y - 7.6, chest_y - 2.4,  -2.8, -0.6, "coat_dark"),
    ):
        _vstrip_sym(chest_cubes, x0, x1, y0, y1, z0, z1, pt)

    # Front chest vertical fur ruff tucked cleanly between the two front arms (strictly vertical 0-deg!)
    _vstrip_sym(chest_cubes, 2.2 * mb, 4.4 * mb, chest_y - 6.8, chest_y + 1.8, -14.2, -11.8, "mantle_hi")
    _vstrip_sym(chest_cubes, 0.2 * mb, 2.4 * mb, chest_y - 7.6, chest_y + 0.8, -14.6, -12.2, "mantle_tip")
    _vstrip_sym(chest_cubes, 3.8 * mb, 5.8 * mb, chest_y - 5.8, chest_y + 2.4, -13.8, -11.4, "mantle_mid")

    bones.append({"name": "chest", "parent": "waist", "pivot": chest_piv, "cubes": chest_cubes})

    # -----------------------------------------------------------------------
    # 4. NECK (Measured 40.0 px horizontal nape crown + crisp vertical neck curtain!)
    # -----------------------------------------------------------------------
    neck_piv = [0.0, neck_y, -12.4]
    neck_cubes = []
    # Core solid axis-aligned neck column (welds cranium seamlessly into shoulder dome!)
    neck_cubes.append(cube([-5.84 * mb, neck_y - 4.44, -17.64], [5.84 * mb, neck_y + 6.44, -11.04], "mantle_mid"))

    # Crisp horizontal nape crown terraces peaking at 40.0 px (matches Reference Side View 1:1!)
    _hstep(neck_cubes, 4.0 * mb, neck_y + 8.4, neck_y + 10.2, -16.8, -11.4, "mantle_tip")  # 40.0 px crown peak!
    _hstep(neck_cubes, 4.9 * mb, neck_y + 6.8, neck_y +  8.8, -17.4, -10.4, "mantle_tip")  # 38.6 px terrace
    _hstep(neck_cubes, 5.6 * mb, neck_y + 5.2, neck_y +  7.2, -17.6,  -9.6, "mantle_hi")   # 37.0 px terrace
    # Horizontal nape side-feather locks blending smoothly into chest terraces
    _vstrip_sym(neck_cubes, 4.2 * mb, 6.2 * mb, neck_y + 5.6, neck_y + 7.6, -16.8, -11.0, "mantle_tip")
    _vstrip_sym(neck_cubes, 4.8 * mb, 6.8 * mb, neck_y + 4.0, neck_y + 6.0, -17.0, -10.2, "mantle_hi")

    # Dense strictly-vertical thin staggered neck-ruff strips (NO flying diagonal slabs!)
    for (x0, x1, y0, y1, z0, z1, pt) in (
        # Inner depth tier
        (5.0 * mb, 6.8 * mb, neck_y - 4.4, neck_y + 5.0, -17.4, -15.4, "mantle_hi"),
        (5.2 * mb, 7.2 * mb, neck_y - 5.2, neck_y + 5.4, -15.6, -13.6, "mantle_tip"),
        (5.4 * mb, 7.6 * mb, neck_y - 5.8, neck_y + 5.6, -13.8, -11.6, "mantle_hi"),
        (5.6 * mb, 7.8 * mb, neck_y - 6.0, neck_y + 4.8, -11.8,  -9.8, "mantle_mid"),
        # Outer proud shaggy lock tier (staggered heights for crisp organic cascade!)
        (6.2 * mb, 7.8 * mb, neck_y - 3.0, neck_y + 4.2, -16.6, -14.6, "mantle_tip"),
        (6.6 * mb, 8.3 * mb, neck_y - 4.4, neck_y + 3.8, -14.8, -12.8, "mantle_hi"),
        (6.8 * mb, 8.6 * mb, neck_y - 5.0, neck_y + 3.4, -13.0, -11.0, "mantle_tip"),
        # Lower throat-side framing locks (clean shadow step under cheek ruff)
        (4.6 * mb, 6.4 * mb, neck_y - 6.6, neck_y - 1.2, -15.4, -13.2, "mantle_mid"),
        (5.0 * mb, 6.8 * mb, neck_y - 7.2, neck_y - 1.6, -13.4, -11.2, "mantle_mid"),
    ):
        _vstrip_sym(neck_cubes, x0, x1, y0, y1, z0, z1, pt)

    bones.append({"name": "neck", "parent": "chest", "pivot": neck_piv, "cubes": neck_cubes})

    # -----------------------------------------------------------------------
    # 5. PRIMATE HEAD: CRISP HORIZONTAL CROWN, SLEEK 3-TIER CHEEK CASCADE,
    #    APPROVED RECESSED AMBER EYES & TWO-STAGE DOWN-THEN-OUT SNOUT!
    # -----------------------------------------------------------------------
    head_piv = [0.0, head_y, -16.6]
    head_cubes = []

    # Core rounded primate cranium (axis-aligned, cleanly tucked under the horizontal crown steps!)
    head_cubes.append(cube([-5.8 * mb, head_y - 3.6, -22.6], [5.8 * mb, head_y + 5.0, -14.8], "mantle_hi"))
    # Crisp horizontal crown terraces stepping smoothly from brow visor (~36 px) up to 40.0 px nape peak!
    _hstep(head_cubes, 5.2 * mb, head_y + 4.6, head_y + 6.4, -23.0, -15.0, "mantle_hi")
    _hstep(head_cubes, 4.3 * mb, head_y + 6.0, head_y + 7.5, -22.0, -14.6, "mantle_tip")
    _hstep(head_cubes, 3.2 * mb, head_y + 7.2, head_y + 8.2, -20.4, -14.4, "mantle_tip")
    # Stepped side temple ledges rounding the crown cleanly from Front & 3/4
    _vstrip_sym(head_cubes, 4.4 * mb, 6.0 * mb, head_y + 3.6, head_y + 5.8, -22.4, -19.2, "mantle_tip")
    _vstrip_sym(head_cubes, 4.6 * mb, 6.3 * mb, head_y + 3.8, head_y + 6.2, -19.4, -15.6, "mantle_hi")

    # SLEEK 3-TIER CHEEK-WHISKER CASCADE (Hugs tight behind dark slate face, clean throat undercut!)
    # Tier A: Brightest sunlit cheekbone lock directly beside the outer eye wall (matches Reference Side!)
    _vstrip_sym(head_cubes, 4.1 * mb, 5.5 * mb, head_y - 2.0, head_y + 2.6, -23.4, -21.2, "mantle_tip", tilt_x=15.0, yaw_y=-12.0)
    # Tier B: Tight parallel cheek-ruff cascade stepping cleanly down-and-back behind the jaw
    _vstrip_sym(head_cubes, 3.8 * mb, 5.4 * mb, head_y - 4.8, head_y - 0.6, -23.0, -21.0, "mantle_hi",  tilt_x=16.0, yaw_y=-14.0)
    _vstrip_sym(head_cubes, 4.4 * mb, 6.1 * mb, head_y - 4.4, head_y + 1.8, -21.4, -19.2, "mantle_tip", tilt_x=15.0, yaw_y=-12.0)
    _vstrip_sym(head_cubes, 4.8 * mb, 6.6 * mb, head_y - 3.8, head_y + 3.2, -19.4, -17.2, "mantle_hi",  tilt_x=12.0, yaw_y=-10.0)
    # Tier C: Rear cheek-to-neck blend strips (strictly vertical 0-deg, merging straight into neck curtain!)
    _vstrip_sym(head_cubes, 5.0 * mb, 6.8 * mb, head_y - 4.8, head_y + 3.6, -17.6, -15.2, "mantle_hi")
    _vstrip_sym(head_cubes, 3.6 * mb, 5.4 * mb, head_y - 6.0, head_y - 2.4, -20.8, -17.6, "mantle_mid", tilt_x=14.0, yaw_y=-14.0)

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
    _eye_start = len(head_cubes)
    _box_sym(head_cubes, 0.78, 3.34, head_y + 0.48, head_y + 2.12, -24.60, -23.17, "eye_iris_dark")
    _box_sym(head_cubes, 0.96, 3.16, head_y + 0.54, head_y + 2.00, -24.73, -23.60, "eye_amber")
    # Warm golden lower-amber glow crescent inside the eye socket
    _box_sym(head_cubes, 1.12, 3.00, head_y + 0.56, head_y + 1.12, -24.80, -23.80, "eye_amber_hi")
    for _ec in head_cubes[_eye_start:]:
        _ec["_texels"] = 4.0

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

        # Small rounded dark primate ear tucked naturally into the upper temple hood
        epiv = [s * 5.85 * mb, head_y + 2.6, -17.6]
        ecubes = [
            rot_cube(
                [min(s * 5.4 * mb, s * 6.75 * mb), head_y + 1.5, -18.4],
                [max(s * 5.4 * mb, s * 6.75 * mb), head_y + 3.8, -16.8],
                "dark_skin", rotation=[0.0, s * 16.0, 0.0], pivot=epiv
            ),
            rot_cube(
                [min(s * 5.8 * mb, s * 6.6 * mb), head_y + 1.9, -18.55],
                [max(s * 5.8 * mb, s * 6.6 * mb), head_y + 3.4, -17.75],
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
        # Compact chin fur tucked cleanly beneath jaw
        rot_cube(
            [-2.36, jaw_piv[1] - 2.75, jaw_piv[2] - 4.4],
            [ 2.36, jaw_piv[1] - 1.15, jaw_piv[2] + 0.8],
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
            ),
            # Stepped chunky voxel fur ridge along top/outer edge of each tail segment
            rot_cube(
                [-(rm * 0.72), p0[1] + rm * 0.35, p0[2] + L * 0.12],
                [ (rm * 0.72), p0[1] + rm + 0.55, p0[2] + L * 0.82],
                "coat_upper" if i < 3 else "coat_mid",
                rotation=[pitch, 0.0, 0.0], pivot=p0
            ),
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
        _seg_limb(ua_cubes, sh_p, el_p, 2.95 * mb, 3.25 * mb, 2.45, 2.65, "mantle_mid", steps=2, pad_start=1.4, pad_end=0.8)
        # Signature strictly-vertical pale sunlit-khaki upper-arm shaggy sleeve (matches Reference Side 1:1!)
        # 6 thin staggered vertical voxel strips ending crisply at mid-arm (y ~ 13.5..16.2 px) above dark forearm!
        arm_strips = (
            # (x_off_in, x_off_out, y_bot, y_top, z_off0, z_off1, part)
            (-2.6,  0.4, el_p[1] + 0.4, sh_p[1] + 2.8, -3.8, -1.6, "mantle_tip"),  # bright front-outer lock!
            ( 0.2,  3.2, el_p[1] - 0.8, sh_p[1] + 3.2, -3.4, -1.2, "mantle_tip"),  # outer-front sunlit sleeve
            ( 1.0,  3.7, el_p[1] + 1.2, sh_p[1] + 3.6, -1.5,  0.8, "mantle_hi"),   # outer-mid sleeve
            ( 0.8,  3.3, el_p[1] - 0.4, sh_p[1] + 2.4,  0.5,  2.7, "mantle_hi"),   # outer-rear sleeve
            (-1.6,  1.4, el_p[1] + 1.6, sh_p[1] + 1.8,  1.2,  3.4, "mantle_mid"),  # rear upper-arm fringe
            (-2.4,  0.2, el_p[1] + 2.2, sh_p[1] + 1.4, -2.8, -0.4, "mantle_hi"),   # inner-front sleeve
        )
        for idx_a, (xi, xo, yb, yt, z0, z1, pt) in enumerate(arm_strips):
            e = (idx_a + 1) * 0.011
            ax0 = sh_p[0] + s * (xi + e)
            ax1 = sh_p[0] + s * (xo + e)
            ua_cubes.append(cube(
                [min(ax0, ax1), yb + e, sh_p[2] + z0 - e],
                [max(ax0, ax1), yt - e, sh_p[2] + z1 + e],
                pt
            ))
        bones.append({"name": f"arm_{side}_upper", "parent": "chest", "pivot": sh_p, "cubes": ua_cubes})

        fa_cubes = []
        _seg_limb(fa_cubes, el_p, wr_p, 2.55, 2.72, 2.12, 2.26, "limb_lower", steps=2, pad_start=1.0, pad_end=0.8)
        # Subtle vertical shaggy elbow transition strips tapering cleanly into the sleek dark forearm
        for idx_f, (xi, xo, yb, yt, z0, z1, pt) in enumerate((
            ( 0.4,  2.8, el_p[1] - 3.6, el_p[1] + 1.4, -2.1,  0.4, "mantle_hi"),
            ( 0.2,  2.5, el_p[1] - 5.4, el_p[1] + 0.6,  0.2,  2.4, "coat_mid"),
            (-2.0,  0.4, el_p[1] - 2.6, el_p[1] + 1.2, -2.5, -0.4, "mantle_mid"),
            (-1.8,  1.6, el_p[1] - 6.2, el_p[1] + 0.8,  0.8,  2.9, "limb_lower"),
        )):
            e = (idx_f + 1) * 0.013
            ax0 = el_p[0] + s * (xi + e)
            ax1 = el_p[0] + s * (xo + e)
            fa_cubes.append(cube(
                [min(ax0, ax1), yb + e, el_p[2] + z0 - e],
                [max(ax0, ax1), yt - e, el_p[2] + z1 + e],
                pt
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
        _seg_limb(th_cubes, hp_p, kn_p, 3.25, 4.35, 2.80, 3.55, "coat_rear", steps=2, pad_start=1.4, pad_end=1.0)
        # Clean vertical orthogonal thigh fur strips matching upper-arm & torso voxel density!
        for idx_t, (xi, xo, yb, yt, z0, z1, pt) in enumerate((
            ( 0.6,  3.2, kn_p[1] + 0.6, hp_p[1] + 3.2, -3.8, -1.2, "coat_upper"),
            ( 0.9,  3.5, kn_p[1] - 0.6, hp_p[1] + 2.8, -1.4,  1.2, "coat_rear"),
            ( 0.5,  3.0, kn_p[1] + 1.0, hp_p[1] + 2.2,  1.0,  3.6, "coat_rear"),
            (-1.8,  1.2, kn_p[1] + 0.2, hp_p[1] + 1.8, -4.4, -2.0, "coat_mid"),
        )):
            e = (idx_t + 1) * 0.012
            ax0 = hp_p[0] + s * (xi + e)
            ax1 = hp_p[0] + s * (xo + e)
            th_cubes.append(cube(
                [min(ax0, ax1), yb + e, hp_p[2] + z0 - e],
                [max(ax0, ax1), yt - e, hp_p[2] + z1 + e],
                pt
            ))
        bones.append({"name": f"leg_{side}_thigh", "parent": "hips", "pivot": hp_p, "cubes": th_cubes})

        # Strong muscular primate shin dropping solidly down onto grounded foot
        shn_cubes = []
        _seg_limb(shn_cubes, kn_p, an_p, 2.75, 3.18, 2.22, 2.52, "limb_lower", steps=2, pad_start=1.0, pad_end=0.8)
        for idx_s, (xi, xo, yb, yt, z0, z1, pt) in enumerate((
            ( 0.5,  2.6, an_p[1] + 4.8, kn_p[1] + 1.0, -1.2,  1.4, "coat_rear"),
            ( 0.2,  2.3, an_p[1] + 3.6, kn_p[1] + 0.2,  1.2,  3.4, "limb_lower"),
        )):
            e = (idx_s + 1) * 0.014
            ax0 = kn_p[0] + s * (xi + e)
            ax1 = kn_p[0] + s * (xo + e)
            shn_cubes.append(cube(
                [min(ax0, ax1), yb + e, kn_p[2] + z0 - e],
                [max(ax0, ax1), yt - e, kn_p[2] + z1 + e],
                pt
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
    "mantle_tip":    (204, 178, 138),  # warm sunlit pale sand-khaki tips & cheek cascade
    "brow_visor":    (206, 180, 140),  # wide sunlit pale-sand supraorbital brow bar
    "mantle_hi":     (178, 150, 112),  # warm golden-khaki shoulder mantle & nape
    "mantle_mid":      (166, 138, 102),  # warm golden-ochre mid-mantle
    "mantle_base":     (146, 118,  84),  # warm recessed shoulder under-mass
    "coat_upper":      (172, 144, 106),  # sunlit golden-khaki level back fur
    "coat_mid":        (158, 130,  94),  # warm golden-taupe waist & flank fur
    "coat_rear":       (148, 120,  86),  # warm sunlit hindquarters & upper thighs
    "coat_dark":       (102,  78,  52),  # warm chestnut-umber belly / tail tip
    "tail_fur":        (152, 124,  88),  # broken-stick tail
    "limb_lower":    ( 88,  86,  90),  # sleek cool charcoal-slate forearms & shins
    "muzzle":        ( 76,  78,  86),  # cool dark blue-slate hairless primate muzzle
    "muzzle_bridge": (102, 104, 112),  # crisp cool weathered slate nasal bridge
    "muzzle_tip":    ( 66,  68,  74),  # squared forward-facing nostril tip pad
    "nostril_void":  ( 24,  24,  28),  # deep recessed dark nostril cavities
    "dark_skin":     ( 58,  60,  66),  # cool charcoal-slate face skin, hands, feet
    "nail_slate":    ( 98, 100, 108),  # subtle cool-slate primate fingernails
    "eye_trough":    ( 32,  31,  34),  # deep shadowed orbital recess under brow visor
    "eyelid_skin":   ( 88,  82,  78),  # hooded upper eyelid rim
    "eye_iris_dark": (148,  84,  24),  # rich deep chestnut-amber outer iris ring
    "eye_amber":     (198, 122,  36),  # warm glowing burnt-amber primate iris
    "eye_amber_hi":  (228, 154,  54),  # lower-iris warm golden glow
    "pupil_black":   ( 20,  14,  11),  # deep espresso-black primate pupil
    "eye_glint":     (252, 240, 222),  # crisp bright specular eye catchlight!
    "callosity":       (186, 120, 124),  # warm dusty rose-mauve callosity base
    "callosity_hi":    (214, 148, 146),  # bright warm dusty-coral pink cushion highlight
    "callosity_cleft": (118,  70,  76),  # soft recessed gluteal cleft shadow
    "mouth_dark":    ( 94,  30,  38),  # deep wine-crimson oral vault
    "mouth_pink":    (176,  88,  98),  # fleshy rose-pink tongue & gums
    "tooth_ivory":   (240, 234, 222),  # gleaming ivory dagger canines & incisors
}

# ---------------------------------------------------------------------------
# Stage 4 Rich Pixel-Art Paint Pass (Calm Creamy Voxel Strips + Reference Colors)
# ---------------------------------------------------------------------------
C_CHARCOAL   = ( 46,  47,  52)   # cool deep charcoal-slate crevices, palms, orbital AO
C_DARK_SKIN  = ( 62,  64,  70)   # sleek cool charcoal-slate face, jaw, hands, feet
C_SLATE_BRN  = ( 96,  98, 106)   # cool weathered dusty-slate snout bridge & lower limbs
C_SLATE_HI   = (120, 122, 130)   # crisp weathered slate highlight on nasal ridge & nails
C_DEEP_UMBER = ( 94,  70,  46)   # warm chestnut-umber belly, crevices & tail tip
C_WARM_UMBER = (142, 114,  80)   # warm golden-taupe lower flanks & hindquarters
C_OLIVE_MID  = (166, 138, 100)   # rich warm golden-ochre back & mid-mantle
C_KHAKI_BUFF = (186, 158, 118)   # sunlit golden-khaki shoulder cape & upper back
C_SUNLIT_SND = (206, 180, 140)   # warm sunlit pale sand-khaki nape steps & upper-arm front
C_CREAM_TIP  = (224, 200, 162)   # brightest sunlit crown & brow crest tips
C_CALLO_DARK = (154,  92,  98)   # muted rose-mauve callosity cleft shadow
C_CALLO_MID  = (186, 120, 124)   # warm rose-mauve callosity body
C_CALLO_PINK = (214, 148, 146)   # warm dusty-coral pink sunlit cushion
C_CALLO_HI   = (232, 172, 166)   # soft warm pink highlight on upper callosity pads
C_EYE_RIM    = ( 92,  44,  12)   # dark chestnut-mahogany limbal rim
C_EYE_AMBER  = (196, 118,  30)   # glowing burnt-amber primate iris
C_EYE_GOLD   = (238, 166,  54)   # warm golden lower-iris glow
C_PUPIL      = ( 18,  12,  10)   # deep glossy espresso-black pupil
C_GLINT      = (254, 246, 232)   # crisp bright specular eye catchlight
C_EYELID     = (104,  94,  86)   # dusty-taupe hooded upper eyelid (flashes pale in threat!)
C_MOUTH_DARK = ( 84,  24,  34)   # deep wine-crimson oral vault
C_MOUTH_PINK = (178,  84,  96)   # fleshy rose-pink tongue & gums
C_TOOTH_BASE = (224, 214, 194)   # warm ivory gumline
C_TOOTH_TIP  = (250, 246, 236)   # gleaming dagger-canine ivory tip

FACE_SHADE = {
    "up": 1.07, "down": 0.78, "north": 1.00, "south": 0.92, "east": 0.95, "west": 0.95,
}


def _clamp_rgb(c):
    return (max(0, min(255, int(round(c[0])))),
            max(0, min(255, int(round(c[1])))),
            max(0, min(255, int(round(c[2])))))


def _pix_noise(x, y, z, scale=2.0, seed=0):
    return hash3(
        int(math.floor(x * scale)) + seed * 31,
        int(math.floor(y * scale)) + seed * 57,
        int(math.floor(z * scale)) + seed * 83,
    )


def paint_baboon_plain(box, face, x, y, z):
    part = box.get("_part", "coat_mid")
    base = PLAIN_COLORS.get(part, (132, 102, 74))
    if part in ("eye_glint", "pupil_black", "eye_amber", "eye_amber_hi", "eye_iris_dark", "tooth_ivory", "nostril_void"):
        return base
    f = FACE_SHADE.get(face, 0.95)
    n = 0.97 + 0.06 * hash3(int(x * 2), int(y * 2), int(z * 2))
    return tuple(max(0, min(255, int(c * f * n))) for c in base)


def paint_baboon_rich(box, face, x, y, z):
    """Stage 4 rich hand-crafted Minecraft voxel pixel-art paint matching Papio ursinus showcase."""
    part = box.get("_part", "coat_mid")
    bone = box.get("_bone", "")
    o, sz = box["origin"], box["size"]
    sx, sy, szz = max(sz[0], 1e-4), max(sz[1], 1e-4), max(sz[2], 1e-4)

    # Exact cube-local normalized coordinates (0..1) for crisp per-block bevels & directional grain
    ux = max(0.0, min(1.0, (x - o[0]) / sx))
    uy = max(0.0, min(1.0, (y - o[1]) / sy))
    uz = max(0.0, min(1.0, (z - o[2]) / szz))
    # Exact world/model coordinates (transformed through cube rotation) for global anatomy & AO!
    wx, wy, wz = world_point(box, x, y, z)

    # Cohesive multi-scale pixel grain (clustered Minecraft pixels, zero noisy static!)
    nf = _pix_noise(x, y, z, scale=TEXELS, seed=1)
    nc = _pix_noise(x, y, z, scale=TEXELS * 0.45, seed=2)
    mottle = 0.40 * nf + 0.60 * nc
    f_bias = FACE_SHADE.get(face, 0.95)

    # Subtle per-voxel face edge bevel (signature chunky Minecraft showcase look!)
    if face in ("north", "south"):
        fu, fv = ux, uy
    elif face in ("east", "west"):
        fu, fv = uz, uy
    else:
        fu, fv = ux, uz
    edge_d = min(fu, 1.0 - fu, fv, 1.0 - fv)
    bevel = 0.93 if edge_d < 0.09 else (1.03 if fv > 0.84 and face != "down" else 1.0)

    # ------------------------------------------------------------------
    # 1. DEEP-SET BROODING AMBER EYES, PUPILS, GLINTS & HOODED EYELIDS
    # ------------------------------------------------------------------
    if part == "eye_glint":
        return C_GLINT if (uy > 0.28 or face == "north") else mix(C_GLINT, C_EYE_GOLD, 0.25)

    if part == "pupil_black":
        if face == "north":
            d = math.hypot((ux - 0.5) * 2.0, (uy - 0.5) * 2.0)
            if d > 0.85:
                return _clamp_rgb(mix(C_PUPIL, C_EYE_RIM, 0.40))
        return C_PUPIL

    if part in ("eye_iris_dark", "eye_amber", "eye_amber_hi"):
        if face == "north":
            # Rich radial burnt-amber iris with dark overhanging brow shadow at top & golden glow below
            r_d = math.hypot((ux - 0.5) * 2.0, (uy - 0.48) * 2.0)
            if part == "eye_iris_dark":
                col = mix(C_EYE_RIM, C_EYE_AMBER, 0.35 * (1.0 - uy * 0.6))
                if uy > 0.78:
                    col = mix(col, C_CHARCOAL, 0.55)
                return _clamp_rgb(col)
            if part == "eye_amber_hi":
                col = mix(C_EYE_AMBER, C_EYE_GOLD, 0.68 + 0.22 * (1.0 - abs(ux - 0.5) * 2.0))
                return _clamp_rgb(col)
            # Main eye_amber iris
            col = mix(C_EYE_GOLD, C_EYE_AMBER, smooth(uy * 0.85 + r_d * 0.35))
            if uy > 0.72:
                col = mix(col, C_EYE_RIM, 0.65)  # cast shadow under eyelid & brow visor!
            elif r_d > 0.82:
                col = mix(col, C_EYE_RIM, 0.55)  # dark chestnut limbal ring
            col = shade(col, 0.94 + 0.12 * nf)
            return _clamp_rgb(col)
        return C_EYE_RIM

    if part == "eye_trough":
        # Deep velvety dark orbital cavity wall
        return _clamp_rgb(shade(C_CHARCOAL, 0.68 + 0.14 * nc))

    if part == "eyelid_skin":
        # Hooded primate upper eyelid — subtly lighter dusty-taupe on outer rim for threat flash!
        col = mix(C_DARK_SKIN, C_EYELID, 0.55 if uy < 0.55 else 0.25)
        return _clamp_rgb(shade(col, f_bias * (0.94 + 0.10 * nf)))

    if part == "nostril_void":
        return _clamp_rgb(shade((24, 19, 18), 0.85 + 0.20 * nf))

    # ------------------------------------------------------------------
    # 2. INTERIOR THREAT MOUTH: CRIMSON VAULT, FLESHY TONGUE & IVORY CANINES
    # ------------------------------------------------------------------
    if part == "tooth_ivory":
        # Gleaming dagger canines: warm cream near gumline -> crisp bright ivory at tip
        tip_t = (1.0 - uy) if bone == "head" else uy
        col = mix(C_TOOTH_BASE, C_TOOTH_TIP, smooth(tip_t))
        return _clamp_rgb(shade(col, 0.96 + 0.06 * nf))

    if part == "mouth_dark":
        # Ribbed crimson oral palate darkening deeper toward throat
        palate_rib = 0.08 if (int(math.floor(z * 1.8)) % 2 == 0 and face in ("down", "up")) else 0.0
        col = mix(C_MOUTH_DARK, C_MOUTH_PINK, palate_rib + 0.10 * nc)
        return _clamp_rgb(shade(col, f_bias * (0.88 + 0.14 * nf)))

    if part == "mouth_pink":
        # Fleshy pink tongue with subtle dark centerline groove
        groove = abs(wx) < 0.22 and bone == "tongue"
        col = mix(C_MOUTH_PINK, C_MOUTH_DARK, 0.38 if groove else 0.0)
        return _clamp_rgb(shade(col, f_bias * (0.93 + 0.12 * mottle)))

    # ------------------------------------------------------------------
    # 3. ORGANIC FLUSH DUSTY-ROSE ISCHIAL CALLOSITIES (Detail #3!)
    # ------------------------------------------------------------------
    if part == "callosity_cleft":
        return _clamp_rgb(shade(mix(C_CALLO_DARK, C_CHARCOAL, 0.42), 0.88 + 0.08 * nf))

    if part in ("callosity", "callosity_hi"):
        # Calm, smooth dusty-rose rump skin (zero picture-frame box borders!)
        cleft_d = smooth(abs(wx) / 2.2)
        upper_t = smooth((wy - 20.6) / 6.6)
        hi_bias = 0.22 if part == "callosity_hi" else 0.0
        base_t = max(0.0, min(1.0, 0.42 * upper_t + 0.28 * cleft_d + 0.14 * nc + hi_bias))
        if base_t < 0.35:
            col = mix(C_CALLO_DARK, C_CALLO_MID, base_t / 0.35)
        elif base_t < 0.78:
            col = mix(C_CALLO_MID, C_CALLO_PINK, (base_t - 0.35) / 0.43)
        else:
            col = mix(C_CALLO_PINK, C_CALLO_HI, (base_t - 0.78) / 0.22)
        # Soft dark-mauve shadow ONLY right along the deep inner cleft (not around outer boxes!)
        if abs(wx) < 0.85:
            col = mix(col, C_CALLO_DARK, (1.0 - abs(wx) / 0.85) * 0.42)
        return _clamp_rgb(shade(col, f_bias * (0.96 + 0.07 * nc)))

    # ------------------------------------------------------------------
    # 4. LEATHERY NAKED PRIMATE FACE, TWO-STAGE SNOUT & GRASPING HANDS/FEET
    # ------------------------------------------------------------------
    if part == "nail_slate":
        # Crisp glossy slate-brown primate fingernails (lighter near nail tip)
        tip_t = 1.0 - uz
        col = mix(C_SLATE_BRN, C_SLATE_HI, 0.45 + 0.45 * tip_t)
        return _clamp_rgb(shade(col, f_bias * (0.96 + 0.08 * nf)))

    if part in ("muzzle_bridge", "muzzle", "muzzle_tip", "dark_skin"):
        # Distinguish grasping hands/feet vs naked face/snout vs rump cleft
        is_hand_foot = any(k in bone for k in ("hand", "fingers", "foot"))
        if is_hand_foot:
            # Dark leathery primate fingers/toes with subtle slate-brown knuckle creases on top!
            if face == "up":
                knuckle = (0.35 < uz < 0.62) and ("fingers" in bone or "foot" in bone)
                col = mix(C_DARK_SKIN, C_SLATE_BRN, 0.42 if knuckle else (0.18 + 0.22 * mottle))
            elif face == "down":
                col = mix(C_CHARCOAL, C_DARK_SKIN, 0.35 * nc)  # matte dark palm/sole
            else:
                col = mix(C_CHARCOAL, C_DARK_SKIN, 0.45 + 0.35 * mottle)
            return _clamp_rgb(shade(col, f_bias * bevel * (0.94 + 0.10 * nf)))

        if part == "muzzle_bridge":
            # Signature dusty slate-brown sloped nasal ramp & flat nose top shelf (matches Close-Up 1:1!)
            # Subtle horizontal weathered leather micro-creases running across the bridge
            crease = 1.0 if (int(math.floor(z * 1.45)) % 3 == 0 and face == "up" and nc < 0.55) else 0.0
            center_hi = max(0.0, 1.0 - abs(wx) / 2.6)
            col = mix(C_DARK_SKIN, C_SLATE_BRN, 0.58 + 0.28 * center_hi)
            if face == "up":
                col = mix(col, C_SLATE_HI, 0.28 * mottle + 0.18 * center_hi)
                if crease > 0.5:
                    col = mix(col, C_DARK_SKIN, 0.26)
            elif face in ("east", "west"):
                col = mix(col, C_DARK_SKIN, 0.32)
            # Crisp subtle pixel block texture along the flat nose shelf
            return _clamp_rgb(shade(col, f_bias * bevel * (0.93 + 0.13 * mottle)))

        if part == "muzzle_tip":
            # Bold squared forward-jutting nostril pad: rich charcoal-slate with subtle lighter upper-lip rim
            col = mix(C_CHARCOAL, C_SLATE_BRN, 0.36 + 0.26 * mottle)
            if face == "north":
                # Subtle warm slate rim around nostril edges & upper lip
                if uy < 0.22:
                    col = mix(col, C_SLATE_BRN, 0.30)
            elif face == "up":
                col = mix(col, C_SLATE_BRN, 0.45)
            return _clamp_rgb(shade(col, f_bias * bevel * (0.93 + 0.12 * nf)))

        if part == "muzzle":
            # Maxillary muzzle sides & jaw folds: dark matte slate-charcoal leather
            col = mix(C_CHARCOAL, C_SLATE_BRN, 0.28 + 0.28 * mottle)
            return _clamp_rgb(shade(col, f_bias * bevel * (0.92 + 0.12 * nf)))

        # dark_skin on face/cheeks/orbital walls/ears/jaw/cleft
        col = mix(C_CHARCOAL, C_DARK_SKIN, 0.45 + 0.40 * mottle)
        # Extra deep orbital ambient occlusion right around the recessed eye sockets
        if bone == "head" and wy > 31.6 and wz < -23.0:
            col = mix(col, C_CHARCOAL, 0.42 if wz > -25.15 else 0.16)
        elif bone == "jaw" and face == "north":
            col = mix(col, C_SLATE_BRN, 0.18 * mottle)  # subtle dry chin skin highlight
        return _clamp_rgb(shade(col, f_bias * bevel * (0.93 + 0.12 * nf)))

    # ------------------------------------------------------------------
    # 5. LOWER LIMBS (SLEEK COOL CHARCOAL-SLATE FOREARMS & SHINS GRADIENT)
    # ------------------------------------------------------------------
    if part == "limb_lower":
        # Smooth calm transition: warm taupe near elbow/knee -> cool dark charcoal-slate down to wrists/ankles!
        grad_h = smooth((wy - 3.6) / 10.6)
        soft_grain = 0.50 * nc + 0.50 * nf
        low_col = mix(C_DARK_SKIN, C_SLATE_BRN, 0.34 + 0.22 * soft_grain)
        hi_col  = mix(C_SLATE_BRN, C_WARM_UMBER, 0.55)
        col = mix(low_col, hi_col, grad_h * 0.62)
        if wy < 4.6:
            col = mix(col, C_CHARCOAL, smooth((4.6 - wy) / 2.4) * 0.42)
        return _clamp_rgb(shade(col, f_bias * (0.96 + 0.07 * nf)))

    # ------------------------------------------------------------------
    # 6. WIDE SUNLIT SUPRAORBITAL BROW VISOR (Signature Close-Up Detail!)
    # ------------------------------------------------------------------
    if part == "brow_visor":
        # Calm sunlit pale-sand brow bar with gentle vertical hair ticks & central glabella fleck
        v_streak = _pix_noise(x * 1.15, y * 0.40, z * 1.0, scale=TEXELS, seed=7)
        t = 0.50 * v_streak + 0.50 * nc
        col = mix(C_KHAKI_BUFF, C_SUNLIT_SND, 0.52 + 0.36 * t)
        if face == "up" or uy > 0.74:
            col = mix(col, C_CREAM_TIP, 0.32 + 0.16 * nf)
        elif face == "down":
            col = mix(C_WARM_UMBER, C_OLIVE_MID, 0.45)  # deep underside overhang shadow!
        elif face == "north":
            if uy < 0.20 and v_streak < 0.36:
                col = mix(col, C_WARM_UMBER, 0.35)
            if abs(wx) < 0.40 and 0.38 < uy < 0.66:
                col = mix(col, C_DARK_SKIN, 0.40)
        return _clamp_rgb(shade(col, f_bias * bevel * (0.96 + 0.06 * nf)))

    # ------------------------------------------------------------------
    # 7. CALM, COHESIVE VOXEL-FUR COAT (3D Strips Carry the Shaggy Look!)
    # ------------------------------------------------------------------
    # Per-box subtle strip identity so adjacent orthogonal fur locks differ naturally (ZERO splotchy bark noise!)
    box_tint = hash3(int(round(o[0] * 3.1)), int(round(o[1] * 2.7)), int(round(o[2] * 3.3)))
    # Very gentle, calm directional pixel grain (+/- 5% only!)
    if face in ("up", "down"):
        soft_s = _pix_noise(x * 0.75, y * 0.60, z * 0.30, scale=TEXELS, seed=11)
    else:
        soft_s = _pix_noise(x * 0.75, y * 0.22, z * 0.75, scale=TEXELS, seed=11)
    calm = 0.55 * soft_s + 0.45 * nc  # smooth clustered variation

    # Gentle natural lock gradient: slightly darker tucked at top root -> brighter sunlit body & tips!
    if face == "up":
        lock_k = 1.04
    elif face == "down":
        lock_k = 0.84
    else:
        # Smooth vertical shading along each hanging voxel strip (matches Reference Side View!)
        lock_k = 0.93 + 0.11 * (1.0 - abs(uy - 0.42))

    # Global sunlight height gradient (crown/nape/upper-arm brightest -> high belly deepest warm umber!)
    sun_h = smooth((wy - 16.0) / 23.0)

    # Cohesive warm sunlit golden-khaki coat (gentle natural gradient from shoulder to back — NO harsh dark jump!)
    if part == "mantle_tip":
        col = mix(C_KHAKI_BUFF, C_SUNLIT_SND, 0.56 + 0.28 * box_tint)
        if face == "up" or (sun_h > 0.65 and calm > 0.60):
            col = mix(col, C_CREAM_TIP, 0.24)
    elif part == "mantle_hi":
        col = mix(C_OLIVE_MID, C_KHAKI_BUFF, 0.56 + 0.28 * box_tint)
        if face == "up" or sun_h > 0.72:
            col = mix(col, C_SUNLIT_SND, 0.22)
    elif part in ("mantle_mid", "coat_upper"):
        col = mix(C_OLIVE_MID, C_KHAKI_BUFF, 0.28 + 0.32 * box_tint)
        if face == "up" or sun_h > 0.55:
            col = mix(col, C_SUNLIT_SND, 0.22)
    elif part in ("mantle_base", "coat_mid", "tail_fur"):
        col = mix(C_WARM_UMBER, C_OLIVE_MID, 0.45 + 0.34 * box_tint)
        if sun_h > 0.52:
            col = mix(col, C_KHAKI_BUFF, 0.20)
        if part == "tail_fur" and bone in ("tail_4", "tail_5"):
            col = mix(col, C_DEEP_UMBER, 0.28)
    elif part == "coat_rear":
        col = mix(C_WARM_UMBER, C_OLIVE_MID, 0.40 + 0.34 * box_tint)
        if sun_h > 0.48:
            col = mix(col, C_KHAKI_BUFF, 0.22)
        if wz > 14.8 and abs(wx) < 5.5:
            col = mix(col, C_DEEP_UMBER, 0.14)
    else:
        # coat_dark: warm chestnut-umber belly shadow, undercoat & tail tip
        col = mix(C_DEEP_UMBER, C_WARM_UMBER, 0.34 + 0.24 * box_tint)

    # Gentle warm belly ambient occlusion ONLY underneath (y < 19.2) so flanks & back stay bright and pop!
    if wy < 19.2 and bone in ("waist", "chest", "hips"):
        belly_ao = smooth((19.2 - wy) / 4.2)
        col = mix(col, C_DEEP_UMBER, belly_ao * 0.42)
    if face not in ("up", "down") and uy > 0.88:
        col = mix(col, C_DEEP_UMBER, 0.12)  # subtle clean shadow under upper strip overlap
    elif face not in ("up", "down") and uy < 0.12:
        col = mix(col, C_SUNLIT_SND, 0.10)  # subtle warm sunlit tip catch

    # Crisp calm Minecraft shading (+/- 4.5% subtle grain — ZERO splotchy speckle!)
    k = f_bias * (0.96 if edge_d < 0.08 else 1.01) * lock_k * (0.955 + 0.09 * calm)
    return _clamp_rgb(shade(col, k))


def paint_baboon(box, face, x, y, z):
    if WORKSHOP_LOOK == "plain":
        return paint_baboon_plain(box, face, x, y, z)
    return paint_baboon_rich(box, face, x, y, z)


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
    print(f"Chacma Baboon — Stage 4 Rich Pixel-Art Paint ({WORKSHOP_LOOK}, TEXELS={TEXELS}):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes} / 400, Face clashes: {len(clashes)}, Mouth pokes: {len(pokes)}")
    if clashes:
        for cl in clashes[:12]:
            print("  CLASH:", cl)
    if pokes:
        for pk in pokes[:8]:
            print("  MOUTH POKE:", pk)
    _, _, tw, th = paint_faces(bones, TEXELS, paint_baboon)
    print(f"  Texture atlas: {tw}x{th}")
    print(f"  Bounds (model px): X=[{mn[0]:.2f}, {mx[0]:.2f}] W={w_px:.2f}px ({w_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Y=[{mn[1]:.2f}, {mx[1]:.2f}] H={h_px:.2f}px ({h_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Z=[{mn[2]:.2f}, {mx[2]:.2f}] L={l_px:.2f}px ({l_px * MODEL_SCALE / 16:.3f}b)")
    print(f"  Side W/H ratio: {l_px / h_px:.3f} (ref 1.538)  |  Front W/H: {w_px / h_px:.3f} (ref 0.636)")
    print("  Hands & feet min-Y:", {k: v for k, v in bmin.items() if any(t in k for t in ("hand", "fingers", "foot"))})


if __name__ == "__main__":
    main()
