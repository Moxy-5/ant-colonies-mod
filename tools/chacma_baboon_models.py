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
    animations, cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png, geo, write_assets,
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
    "head":       ["neck", "head", "mouth_anchor", "jaw", "tongue", "brow_l", "brow_r",
                   "lid_l", "lid_r", "pupil_l", "pupil_r", "ear_l", "ear_r"],
    "mantle":     ["chest"],
    "torso":      ["waist", "hips"],
    "tail":       ["tail_1", "tail_2", "tail_3", "tail_4", "tail_5"],
    "front_arms": ["clavicle_l", "arm_l_upper", "arm_l_fore", "arm_l_wrist_roll",
                   "arm_l_hand", "arm_l_thumb", "arm_l_fingers", "food_socket_l",
                   "clavicle_r", "arm_r_upper", "arm_r_fore", "arm_r_wrist_roll",
                   "arm_r_hand", "arm_r_thumb", "arm_r_fingers", "food_socket_r"],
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


def _build_curved_baboon_fang(
    s, root_pt, axis_dir, n_segs, total_len,
    r_x_base, r_z_base, r_x_tip, r_z_tip,
    th0_deg, th1_deg, roll0_deg=0.0, roll1_deg=0.0,
    curve_pow=1.25, taper_pow=0.72, overlap=0.64, texels=5.0,
):
    """Tangent-continuous multi-segment curved baboon saber canine (tarantula-style organic spline!).
    axis_dir = -1 for upper downward saber fang, +1 for lower upward interlocking fang.
    """
    ds = total_len / n_segs
    pts = [list(root_pt)]
    rots = []
    base_dir = [0.0, float(axis_dir), 0.0]
    for i in range(n_segs):
        u_mid = (i + 0.5) / n_segs
        th = th0_deg + (th1_deg - th0_deg) * (u_mid ** curve_pow)
        rl = roll0_deg + (roll1_deg - roll0_deg) * (u_mid ** 1.35)
        rot = [round(th, 2), 0.0, round(s * rl, 2)]
        rots.append((rot, u_mid))
        step_v = mat_vec(euler(rot), base_dir)
        prev = pts[-1]
        pts.append([prev[k] + ds * step_v[k] for k in range(3)])

    cubes = []
    for i in range(n_segs):
        p0, p1 = pts[i], pts[i + 1]
        pm = [(p0[k] + p1[k]) * 0.5 for k in range(3)]
        rot, u_mid = rots[i]
        taper = (1.0 - u_mid) ** taper_pow
        rx = r_x_tip + (r_x_base - r_x_tip) * taper
        rz = r_z_tip + (r_z_base - r_z_tip) * (taper ** 0.92)
        hl = ds * overlap
        seg = rot_cube(
            [pm[0] - rx, pm[1] - hl, pm[2] - rz],
            [pm[0] + rx, pm[1] + hl, pm[2] + rz],
            "tooth_fang", rotation=rot,
            pivot=[round(pm[0], 3), round(pm[1], 3), round(pm[2], 3)],
        )
        seg["_texels"] = texels
        seg["_fang_u"] = u_mid
        cubes.append(seg)
    return cubes


_VOX_SEQ = [0]


def _vstrip_sym(cubes, x0, x1, y0, y1, z0, z1, part, tilt_x=0.0, yaw_y=0.0, roll_z=0.0):
    """Symmetric voxel strip with micro-stagger for 0 face clashes."""
    _VOX_SEQ[0] += 1
    e = (_VOX_SEQ[0] * 0.0021) + 0.004
    for s in (1, -1):
        ax0 = x0 + e
        ax1 = x1 + e * 1.3
        lo_x = min(s * ax0, s * ax1)
        hi_x = max(s * ax0, s * ax1)
        lo = [lo_x, y0 + e * 0.9, z0 - e * 0.7]
        hi = [hi_x, y1 - e * 0.6, z1 + e * 1.1]
        if abs(tilt_x) < 1e-4 and abs(yaw_y) < 1e-4 and abs(roll_z) < 1e-4:
            cubes.append(cube(lo, hi, part))
        else:
            piv = [s * 0.5 * (ax0 + ax1), 0.5 * (y0 + y1), 0.5 * (z0 + z1)]
            cubes.append(rot_cube(lo, hi, part, rotation=[tilt_x, s * yaw_y, s * roll_z], pivot=piv))


def _shingle_sym(cubes, cx, cy, cz, wx, hy, dz, part, pitch_x=14.0, yaw_y=-14.0, roll_z=-18.0):
    """Shingled shaggy fur lock pivoted near its upper-inner root so the lower tip flares outward & downward.

    For left side (s = +1, +X outward):
      - Negative roll_z tilts the bottom (-Y) outward toward +X!
      - Positive pitch_x tilts the bottom (-Y) backward (+Z) or forward (-Z) depending on sign:
        in Bedrock euler X (+rx rotates +Y->+Z, -Y->-Z):
        +pitch_x swings the bottom (-Y) FORWARD (-Z); -pitch_x swings the bottom (-Y) BACKWARD (+Z).
    """
    _VOX_SEQ[0] += 1
    e = (_VOX_SEQ[0] * 0.0021) + 0.004
    for s in (1, -1):
        px = s * (cx + e * 0.7)
        py = cy + e * 0.5
        pz = cz + e * 0.6
        lo = [px - wx * 0.5, py - hy * 0.62, pz - dz * 0.5]
        hi = [px + wx * 0.5, py + hy * 0.38, pz + dz * 0.5]
        piv = [px, py + hy * 0.30, pz]
        c = rot_cube(lo, hi, part, rotation=[pitch_x, s * yaw_y, s * roll_z], pivot=piv)
        c["_shingle"] = True
        cubes.append(c)


def _shingle_mid(cubes, cy, cz, wx, hy, dz, part, pitch_x=-24.0):
    """Centerline dorsal or chest-beard shingled fur lock with micro-stagger for 0 face clashes."""
    _VOX_SEQ[0] += 1
    e = (_VOX_SEQ[0] * 0.0021) + 0.004
    py = cy + e * 0.5
    pz = cz + e * 0.6
    hw = wx * 0.5 + e * 0.4
    lo = [-hw, py - hy * 0.55, pz - dz * 0.5]
    hi = [ hw, py + hy * 0.45, pz + dz * 0.5]
    piv = [0.0, py + hy * 0.25, pz]
    c = rot_cube(lo, hi, part, rotation=[pitch_x, 0.0, 0.0], pivot=piv)
    c["_shingle"] = True
    cubes.append(c)


def _shingle_one(cubes, s, px, py, pz, wx, hy, dz, part, pitch_x=0.0, yaw_y=0.0, roll_z=0.0):
    """Single-side shingled fur lock (for limb bones) pivoted near its upper root so tips flare outward."""
    _VOX_SEQ[0] += 1
    e = (_VOX_SEQ[0] * 0.0021) + 0.004
    cx = px + s * e * 0.7
    cy = py + e * 0.5
    cz = pz + e * 0.6
    lo = [cx - wx * 0.5, cy - hy * 0.64, cz - dz * 0.5]
    hi = [cx + wx * 0.5, cy + hy * 0.36, cz + dz * 0.5]
    piv = [cx, cy + hy * 0.28, cz]
    c = rot_cube(lo, hi, part, rotation=[pitch_x, s * yaw_y, s * roll_z], pivot=piv)
    c["_shingle"] = True
    cubes.append(c)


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
# Skeleton & v13 Final Plush Vanilla+ Chacma Baboon Builder (~210 boxes, 0 clashes)
#   - Built on user's chosen V7 clean sculptural Vanilla+ Minecraft silhouette
#   - Full-body plush fur coverage across shoulders, chest, flanks, haunches, thighs & tail
#   - Preserves exact 35-bone primate rig & user-approved face core
# ---------------------------------------------------------------------------
def build_bones():
    _VOX_SEQ[0] = 0
    mb = MANE_BULK
    ml = MUZZLE_LEN
    mp = MUZZLE_PITCH
    bs = BACK_SLOPE
    ll = LEG_LEN
    ta = TAIL_ARCH

    hip_y   = 23.8 * ll
    waist_y = 25.0 * ll
    chest_y = 26.2 * ll + (bs - 1.0) * 2.2
    neck_y  = 30.2 * ll + (bs - 1.0) * 3.0
    head_y  = 32.0 * ll + (bs - 1.0) * 3.5
    bs_off  = (bs - 1.0) * 2.4

    bones = []
    bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # -----------------------------------------------------------------------
    # 1. HIPS / PELVIS + TRIM ATHLETIC HAUNCHES + BOLD ROUNDED ROSE CALLOSITIES
    # -----------------------------------------------------------------------
    hips_piv = [0.0, hip_y, 10.6]
    hips_cubes = []
    # Rounded athletic hindquarters core
    _chamfer_z(hips_cubes, 7.2, 13.0, hip_y + 1.0, 4.7, 4.2, "coat_mid", jitter=1.0)
    _chamfer_z(hips_cubes, 12.8, 15.6, hip_y + 0.6, 4.5, 4.0, "coat_rear", jitter=2.0)

    # Trimmer upper-rump fur cap flowing smoothly from lower back into tail root
    _hstep(hips_cubes, 4.1, hip_y + 3.8, hip_y + 6.0, 7.4, 15.4, "coat_upper")
    _hstep(hips_cubes, 3.0, hip_y + 5.0, hip_y + 6.4, 8.0, 14.0, "mantle_hi")
    _hstep(hips_cubes, 4.0, hip_y + 3.2, hip_y + 4.7, 12.6, 15.8, "coat_mid")

    # Sleeker sculpted haunch fur panels wrapping smoothly to pink rump
    _vstrip_sym(hips_cubes, 4.0, 5.5, hip_y - 1.2, hip_y + 5.0,  7.4, 11.4, "coat_upper", tilt_x=5.0, yaw_y=-5.0)
    _vstrip_sym(hips_cubes, 4.0, 5.6, hip_y - 1.5, hip_y + 4.6, 10.6, 13.6, "coat_mid",   tilt_x=6.0, yaw_y=-7.0)
    _vstrip_sym(hips_cubes, 3.4, 5.0, hip_y + 1.6, hip_y + 4.8, 12.8, 15.4, "coat_upper", tilt_x=5.0, yaw_y=-9.0)
    _vstrip_sym(hips_cubes, 2.2, 4.6, hip_y - 3.6, hip_y - 1.0, 12.8, 15.6, "coat_rear",  tilt_x=4.0, yaw_y=-5.0)

    # BOLD ROUNDED TWIN DUSTY-ROSE ISCHIAL CALLOSITIES (kept exact bottom Y/Z for flush upright sit!)
    _vstrip_sym(hips_cubes, 3.0, 5.15, hip_y - 1.7, hip_y + 3.3, 13.5, 16.9, "callosity")
    _vstrip_sym(hips_cubes, 0.30, 4.95, hip_y - 2.0, hip_y + 3.9, 14.3, 17.55, "callosity")
    _vstrip_sym(hips_cubes, 0.65, 4.45, hip_y - 1.3, hip_y + 3.5, 15.5, 18.15, "callosity_hi")
    _vstrip_sym(hips_cubes, 0.85, 4.65, hip_y + 1.9, hip_y + 4.2, 14.5, 17.35, "callosity_hi")
    _vstrip_sym(hips_cubes, 0.60, 3.95, hip_y - 2.8, hip_y - 1.0, 14.2, 16.95, "callosity")
    hips_cubes.append(cube([-0.34, hip_y - 2.24, 14.8], [0.34, hip_y + 3.7, 17.15], "callosity_cleft"))

    bones.append({"name": "hips", "parent": "root", "pivot": hips_piv, "cubes": hips_cubes})

    # -----------------------------------------------------------------------
    # 2. WAIST (Lean Athletic Tucked Loin + Trimmer Dorsal & Flank Fur)
    # -----------------------------------------------------------------------
    waist_piv = [0.0, waist_y, 7.0]
    waist_cubes = []
    # Diagonal tucked-up muscular core (deep front chest -> high athletic groin!)
    waist_cubes.append(rot_cube(
        [-4.7, waist_y - 4.4, -2.0], [4.7, waist_y + 4.5, 8.4],
        "coat_mid", rotation=[-14.0, 0.0, 0.0], pivot=[0.0, waist_y, 3.2]
    ))
    waist_cubes.append(cube([-3.9, waist_y - 5.0, -1.6], [3.9, waist_y + 3.1, 3.2], "coat_rear"))

    # Trimmer dorsal fur saddle stepping smoothly down from shoulder cape to rump
    _hstep(waist_cubes, 4.6 * mb, waist_y + 4.4, waist_y + 6.8, -2.4, 2.0, "mantle_hi")
    _hstep(waist_cubes, 4.3,      waist_y + 4.0, waist_y + 6.2,  1.2, 5.4, "coat_upper")
    _hstep(waist_cubes, 4.0,      waist_y + 3.7, waist_y + 5.7,  4.4, 8.2, "coat_upper")

    # Trimmer sculpted flank fur layers
    _vstrip_sym(waist_cubes, 4.1, 5.9, waist_y - 1.4, waist_y + 5.4, -2.2, 2.2, "mantle_hi",  tilt_x=7.0, yaw_y=-7.0)
    _vstrip_sym(waist_cubes, 4.0, 5.6, waist_y - 0.7, waist_y + 4.9,  1.6, 5.6, "coat_upper", tilt_x=6.0, yaw_y=-6.0)
    _vstrip_sym(waist_cubes, 3.9, 5.4, waist_y - 0.3, waist_y + 4.6,  4.8, 8.2, "coat_mid",   tilt_x=5.0, yaw_y=-5.0)
    # Soft tapered lower-flank fur panels following the diagonal rising belly line
    _vstrip_sym(waist_cubes, 3.6, 5.1, waist_y - 4.1, waist_y + 0.3, -1.6, 2.6, "coat_mid",   tilt_x=5.0, yaw_y=-5.0)
    _vstrip_sym(waist_cubes, 3.5, 4.8, waist_y - 2.9, waist_y + 0.6,  2.0, 6.6, "coat_rear",  tilt_x=4.0, yaw_y=-4.0)

    bones.append({"name": "waist", "parent": "hips", "pivot": waist_piv, "cubes": waist_cubes})

    # -----------------------------------------------------------------------
    # 3. CHEST & TRIMMER ATHLETIC SHOULDER MANTLE (Sleeker Body, Face Fur Kept Full!)
    # -----------------------------------------------------------------------
    chest_piv = [0.0, chest_y, -1.2]
    chest_cubes = []

    # Broad athletic chest barrel + trimmer brisket
    _chamfer_z(chest_cubes, -13.4, -0.4, chest_y + 0.8, 7.4 * mb, 7.2, "mantle_mid", jitter=4.0)
    chest_cubes.append(cube([-4.4 * mb, chest_y - 8.6, -11.9], [4.4 * mb, chest_y - 5.6, -1.8], "coat_rear"))

    # Trimmer sunlit shoulder crest flowing smoothly backward into waist saddle
    _hstep(chest_cubes, 4.3 * mb, chest_y + 8.4 + bs_off, chest_y + 10.8 + bs_off, -13.2, -7.8, "mantle_tip")
    _hstep(chest_cubes, 5.4 * mb, chest_y + 6.4 + bs_off, chest_y +  9.2 + bs_off, -13.2, -4.4, "mantle_hi")
    _hstep(chest_cubes, 5.1 * mb, chest_y + 4.8 + bs_off, chest_y +  7.4 + bs_off,  -5.6,  0.4, "mantle_mid")

    # Trimmer layered shoulder cape & front chest mantle
    _vstrip_sym(chest_cubes, 5.8 * mb, 8.3 * mb, chest_y - 2.2, chest_y + 5.6 + bs_off, -12.8, -5.6, "mantle_hi",  tilt_x=8.0, yaw_y=-8.0)
    _vstrip_sym(chest_cubes, 4.8 * mb, 7.0 * mb, chest_y - 3.6, chest_y + 4.2 + bs_off,  -6.2, -0.8, "coat_upper", tilt_x=7.0, yaw_y=-7.0)
    _vstrip_sym(chest_cubes, 4.7 * mb, 6.9 * mb, chest_y - 5.4, chest_y - 0.6,           -11.6, -5.4, "mantle_mid", tilt_x=7.0, yaw_y=-7.0)

    # Trimmer sculpted front chest beard
    chest_cubes.append(rot_cube(
        [-4.3 * mb, chest_y - 7.6, -14.2], [4.3 * mb, chest_y + 1.8, -11.2],
        "mantle_hi", rotation=[-9.0, 0.0, 0.0], pivot=[0.0, chest_y - 2.0, -12.7]
    ))
    chest_cubes.append(rot_cube(
        [-3.0 * mb, chest_y - 8.5, -13.9], [3.0 * mb, chest_y - 3.4, -11.6],
        "mantle_tip", rotation=[-7.0, 0.0, 0.0], pivot=[0.0, chest_y - 5.2, -12.8]
    ))

    bones.append({"name": "chest", "parent": "waist", "pivot": chest_piv, "cubes": chest_cubes})

    # -----------------------------------------------------------------------
    # 4. NECK (Clean Tapered Hood Bridging Full Face Ruff -> Trimmer Shoulders!)
    # -----------------------------------------------------------------------
    neck_piv = [0.0, neck_y, -12.4]
    neck_cubes = []
    _chamfer_z(neck_cubes, -17.6, -11.0, neck_y + 1.4, 6.1 * mb, 5.5, "mantle_hi", jitter=5.0)
    _hstep(neck_cubes, 4.5 * mb, neck_y + 5.8, neck_y + 8.3, -17.2, -11.2, "mantle_tip")
    _vstrip_sym(neck_cubes, 5.0 * mb, 7.2 * mb, neck_y - 2.4, neck_y + 4.2, -16.8, -11.2, "mantle_mid", tilt_x=7.0, yaw_y=-9.0)

    bones.append({"name": "neck", "parent": "chest", "pivot": neck_piv, "cubes": neck_cubes})

    # -----------------------------------------------------------------------
    # 5. ALPHA-MALE BABOON HEAD:
    #    CLEAN SCULPTURAL V7/V11 FACE RUFF + APPROVED FACE CORE & CANINE JAW!
    # -----------------------------------------------------------------------
    head_piv = [0.0, head_y, -16.6]
    head_cubes = []

    # Cranium core (tucked cleanly inside golden cheek ruff & below neck top -> 0 pokes, 0 clashes!)
    head_cubes.append(cube([-5.10 * mb, head_y - 3.2, -22.1], [5.10 * mb, head_y + 3.85, -14.6], "coat_dark"))

    # Clean sculpted sloped crown hood (seals temple cleanly behind brow visor!)
    head_cubes.append(rot_cube(
        [-5.7 * mb, head_y + 2.8, -24.1], [5.7 * mb, head_y + 4.8, -19.2],
        "mantle_hi", rotation=[-22.0, 0.0, 0.0], pivot=[0.0, head_y + 3.8, -21.6]
    ))
    head_cubes.append(rot_cube(
        [-5.1 * mb, head_y + 4.2, -20.8], [5.1 * mb, head_y + 6.4, -15.2],
        "mantle_tip", rotation=[-20.0, 0.0, 0.0], pivot=[0.0, head_y + 5.2, -18.0]
    ))
    # Inner dark-umber cheek frame + warm golden-khaki outer cheek ruff (tucked cleanly behind brow visor!)
    _vstrip_sym(head_cubes, 3.0 * mb, 4.6 * mb, head_y - 5.4, head_y + 1.8, -23.8, -21.4, "mantle_base", tilt_x=16.0, yaw_y=-14.0)
    _vstrip_sym(head_cubes, 4.2 * mb, 6.5 * mb, head_y - 6.0, head_y + 2.8, -22.9, -19.4, "mantle_hi",   tilt_x=16.0, yaw_y=-16.0)
    _vstrip_sym(head_cubes, 5.2 * mb, 7.5 * mb, head_y - 5.4, head_y + 3.2, -20.0, -15.6, "mantle_mid",  tilt_x=12.0, yaw_y=-12.0)

    # --- INTENSE BROODING ALMOND PRIMATE EYE SOCKETS (User-approved v11 face core!) ---
    head_cubes.append(cube([-3.95, head_y + 0.05, -23.15], [3.95, head_y + 2.15, -21.2], "eye_trough"))
    head_cubes.append(cube([-3.88, head_y - 0.04, -24.98], [3.88, head_y + 0.74, -23.17], "dark_skin"))
    head_cubes.append(cube([-3.98, head_y + 1.88, -25.12], [3.98, head_y + 2.24, -23.17], "eye_trough"))
    head_cubes.append(cube([-0.68, head_y + 0.75, -24.94], [0.68, head_y + 1.87, -23.19], "dark_skin"))
    _box_sym(head_cubes, 3.06, 3.92, head_y - 0.35, head_y + 2.08, -24.84, -22.6, "dark_skin")

    _eye_start = len(head_cubes)
    _box_sym(head_cubes, 0.72, 3.04, head_y + 0.76, head_y + 1.86, -24.22, -23.17, "eye_iris_dark")
    _box_sym(head_cubes, 0.86, 2.90, head_y + 0.80, head_y + 1.78, -24.34, -23.50, "eye_amber")
    _box_sym(head_cubes, 1.00, 2.74, head_y + 0.82, head_y + 1.20, -24.40, -23.70, "eye_amber_hi")
    for _ec in head_cubes[_eye_start:]:
        _ec["_texels"] = 4.0

    # --- POWERFUL, COMPACT 48-DEG CHACMA BABOON SNOUT (User-approved v11 face core!) ---
    m_len = 6.8 * ml
    m_piv = [0.0, head_y - 0.14, -23.6]
    ramp_pitch = mp + 4.5
    rad_rp = math.radians(ramp_pitch)

    head_cubes.append(rot_cube(
        [-2.56, m_piv[1] - 2.25, m_piv[2] - m_len * 0.86], [2.56, m_piv[1] + 1.18, m_piv[2] + 1.25],
        "muzzle", rotation=[ramp_pitch, 0.0, 0.0], pivot=m_piv
    ))
    head_cubes.append(rot_cube(
        [-2.14, m_piv[1] + 0.28, m_piv[2] - m_len * 0.88], [2.14, m_piv[1] + 1.44, m_piv[2] + 1.18],
        "muzzle_bridge", rotation=[ramp_pitch, 0.0, 0.0], pivot=m_piv
    ))
    head_cubes.append(rot_cube(
        [-0.68, m_piv[1] + 1.04, m_piv[2] - m_len * 0.80], [0.68, m_piv[1] + 1.62, m_piv[2] + 1.38],
        "muzzle_bridge", rotation=[ramp_pitch, 0.0, 0.0], pivot=m_piv
    ))
    _box_sym(head_cubes, 2.10, 2.74, m_piv[1] - 0.65, m_piv[1] + 1.04, m_piv[2] - m_len * 0.78, m_piv[2] + 0.85,
             "dark_skin", rot_deg=[ramp_pitch, 0.0, 0.0], piv=[0.0, m_piv[1], m_piv[2]])

    nose_y = m_piv[1] - (m_len * 0.72) * math.sin(rad_rp) - 0.58
    nose_z = m_piv[2] - (m_len * 0.72) * math.cos(rad_rp) - 0.12
    nose_piv = [0.0, nose_y, nose_z]
    nose_pitch = 13.0

    head_cubes.append(rot_cube(
        [-2.28, nose_y + 0.30, nose_z - 2.88], [2.28, nose_y + 1.32, nose_z + 1.15],
        "muzzle_bridge", rotation=[nose_pitch, 0.0, 0.0], pivot=nose_piv
    ))
    head_cubes.append(rot_cube(
        [-2.28, nose_y - 1.68, nose_z - 2.85], [2.28, nose_y - 0.72, nose_z + 1.12],
        "muzzle_tip", rotation=[nose_pitch, 0.0, 0.0], pivot=nose_piv
    ))
    head_cubes.append(rot_cube(
        [-0.44, nose_y - 0.70, nose_z - 2.83], [0.44, nose_y + 0.28, nose_z + 1.10],
        "muzzle_tip", rotation=[nose_pitch, 0.0, 0.0], pivot=nose_piv
    ))
    _box_sym(head_cubes, 1.40, 2.26, nose_y - 0.70, nose_y + 0.28, nose_z - 2.83, nose_z + 1.10,
             "muzzle_tip", rot_deg=[nose_pitch, 0.0, 0.0], piv=nose_piv)
    _box_sym(head_cubes, 0.46, 1.38, nose_y - 0.68, nose_y + 0.26, nose_z - 2.34, nose_z + 1.06,
             "nostril_void", rot_deg=[nose_pitch, 0.0, 0.0], piv=nose_piv)
    # HOLLOW U-SHAPED UPPER LIP ARCH (airtight closed seal + 100% open vaulted oral cavity when yawning!)
    # Front upper-lip rim (overlaps lower lip by +0.35 px at rest -> ZERO tooth slit when closed!)
    head_cubes.append(rot_cube(
        [-2.26, nose_y - 2.38, nose_z - 2.48], [2.26, nose_y - 1.24, nose_z - 1.78],
        "dark_skin", rotation=[nose_pitch + 12.0, 0.0, 0.0], pivot=nose_piv
    ))
    # Left & right outer upper-lip sidewalls framing the massive fangs & molars (staggered -> 0 clashes!)
    _box_sym(head_cubes, 1.62, 2.22, nose_y - 2.28, nose_y - 1.26, nose_z - 1.76, nose_z + 3.65,
             "dark_skin", rot_deg=[nose_pitch + 12.0, 0.0, 0.0], piv=nose_piv)
    # Stretched muscular upper cheek-gape flaps sealing rear mouth corner cleanly during 62-deg yawn!
    _box_sym(head_cubes, 1.56, 2.08, nose_y - 2.86, nose_y - 1.08, nose_z + 2.05, nose_z + 4.18,
             "dark_skin", rot_deg=[nose_pitch + 12.0, 0.0, 0.0], piv=nose_piv)

    # --- HOLLOW VAULTED UPPER ORAL CAVITY, RIBBED WINE PALATE, ROSE GUMS & LEOPARD-LENGTH FANGS ---
    # Deep shadowy maroon upper pharynx / throat cavern behind open jaws
    head_cubes.append(rot_cube(
        [-1.58, m_piv[1] - 2.55, m_piv[2] - m_len * 0.65], [1.58, m_piv[1] - 0.90, m_piv[2] + 1.05],
        "mouth_dark", rotation=[ramp_pitch, 0.0, 0.0], pivot=m_piv
    ))
    # Ribbed wine-crimson hard palate ceiling (rich dark contrast vs bright pink tongue!)
    head_cubes.append(rot_cube(
        [-1.50, nose_y - 1.48, nose_z - 1.74], [1.50, nose_y - 0.94, nose_z + 2.95],
        "palate_ribbed", rotation=[nose_pitch + 12.0, 0.0, 0.0], pivot=nose_piv
    ))
    # Sculpted fleshy crimson-rose upper horseshoe gumline wrapping around every tooth root!
    head_cubes.append(rot_cube(
        [-1.54, nose_y - 2.04, nose_z - 1.82], [1.54, nose_y - 1.38, nose_z - 1.18],
        "gum_rose", rotation=[nose_pitch + 10.0, 0.0, 0.0], pivot=nose_piv
    ))
    _box_sym(head_cubes, 0.98, 1.52, nose_y - 2.08, nose_y - 1.40, nose_z - 1.16, nose_z + 2.85,
             "gum_rose", rot_deg=[nose_pitch + 12.0, 0.0, 0.0], piv=nose_piv)
    # Recessed inner wine-crimson buccal cheek curtains (strictly inside outer dark_skin walls -> 0 clashes!)
    _box_sym(head_cubes, 1.36, 1.54, nose_y - 2.62, nose_y - 1.12, nose_z + 1.55, nose_z + 3.50,
             "mouth_dark", rot_deg=[nose_pitch + 12.0, 0.0, 0.0], piv=nose_piv)

    # 4 INDIVIDUALLY SCULPTED UPPER INCISORS (100% hidden behind lips closed; gleaming between fangs open!)
    for ix0, ix1 in ((0.08, 0.42), (0.50, 0.84)):
        _box_sym(head_cubes, ix0, ix1, nose_y - 2.94, nose_y - 2.02, nose_z - 1.66, nose_z - 1.28,
                 "tooth_ivory", rot_deg=[nose_pitch + 8.0, 0.0, 0.0], piv=nose_piv)

    # MASSIVE 10-SEGMENT TANGENT-CONTINUOUS CURVED UPPER SABER CANINES (tarantula-style organic spline!)
    # Raised fleshy crimson canine gum socket gripping the thick fluted fang root
    _box_sym(head_cubes, 0.90, 1.58, nose_y - 2.50, nose_y - 1.54, nose_z - 1.38, nose_z - 0.64,
             "gum_rose", rot_deg=[nose_pitch + 10.0, 0.0, 0.0], piv=nose_piv)
    for s in (1, -1):
        head_cubes.extend(_build_curved_baboon_fang(
            s,
            root_pt=[s * 1.24, nose_y - 1.66, nose_z - 0.94],
            axis_dir=-1,
            n_segs=10,
            total_len=3.55,
            r_x_base=0.31, r_z_base=0.41,
            r_x_tip=0.042, r_z_tip=0.052,
            th0_deg=2.0, th1_deg=46.0,
            roll0_deg=-4.0, roll1_deg=8.0,
            curve_pow=1.30, taper_pow=0.70, overlap=0.65, texels=5.0,
        ))

    # UPPER CHEEK TEETH: 2 Sharp Premolars + 2 Chunky Molars per side!
    for (mz0, mz1, my_bot) in (
        (nose_z + 0.02, nose_z + 0.56, nose_y - 2.90),
        (nose_z + 0.68, nose_z + 1.24, nose_y - 2.82),
        (nose_z + 1.38, nose_z + 2.02, nose_y - 2.72),
        (nose_z + 2.16, nose_z + 2.84, nose_y - 2.64),
    ):
        _box_sym(head_cubes, 1.04, 1.46, my_bot, nose_y - 1.84, mz0, mz1,
                 "tooth_ivory", rot_deg=[nose_pitch + 12.0, 0.0, 0.0], piv=nose_piv)

    bones.append({"name": "head", "parent": "neck", "pivot": head_piv, "cubes": head_cubes})
    # Empty mouth-opening locator for live hand-to-mouth IK targeting (0 cubes, 0 visual change)
    bones.append({
        "name": "mouth_anchor",
        "parent": "head",
        "pivot": [0.0, round(nose_y - 2.20, 3), round(nose_z - 2.25, 3)],
        "cubes": [],
    })

    # -----------------------------------------------------------------------
    # 5B. ARTICULATED FACIAL RIG: CLEAN SUNLIT BROW VISOR, LIDS, PUPILS, EARS
    # -----------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        bpiv = [s * 2.50, head_y + 2.58, -23.0]
        bcubes = [
            rot_cube(
                [min(s * 0.02, s * 4.40 * mb), head_y + 1.96, -25.74],
                [max(s * 0.02, s * 4.40 * mb), head_y + 3.20, -21.80],
                "brow_visor", rotation=[-4.0, 0.0, 0.0], pivot=bpiv
            ),
            rot_cube(
                [min(s * 4.10 * mb, s * 5.70 * mb), head_y + 1.88, -25.10],
                [max(s * 4.10 * mb, s * 5.70 * mb), head_y + 3.12, -21.40],
                "brow_visor", rotation=[-5.0, s * -10.0, s * -4.0], pivot=[s * 4.75 * mb, head_y + 2.50, -23.2]
            ),
        ]
        bones.append({"name": f"brow_{side}", "parent": "head", "pivot": bpiv, "cubes": bcubes})

        lpiv = [s * 1.88, head_y + 1.86, -24.30]
        bones.append({"name": f"lid_{side}", "parent": "head", "pivot": lpiv, "cubes": [
            cube([min(s * 0.70, s * 3.06), head_y + 1.66, -24.60],
                 [max(s * 0.70, s * 3.06), head_y + 2.02, -23.18], "eyelid_skin"),
        ]})

        ppiv = [s * 1.88, head_y + 1.32, -24.40]
        bones.append({"name": f"pupil_{side}", "parent": "head", "pivot": ppiv, "cubes": [
            cube([min(s * 1.44, s * 2.34), head_y + 1.06, -24.48],
                 [max(s * 1.44, s * 2.34), head_y + 1.72, -23.95], "pupil_black"),
            cube([min(s * 2.04, s * 2.42), head_y + 1.44, -24.53],
                 [max(s * 2.04, s * 2.42), head_y + 1.74, -24.10], "eye_glint"),
        ]})

        epiv = [s * 6.4 * mb, head_y + 2.2, -17.4]
        bones.append({"name": f"ear_{side}", "parent": "head", "pivot": epiv, "cubes": [
            rot_cube(
                [min(s * 5.9 * mb, s * 7.25 * mb), head_y + 1.1, -18.2],
                [max(s * 5.9 * mb, s * 7.25 * mb), head_y + 3.4, -16.6],
                "dark_skin", rotation=[0.0, s * 16.0, 0.0], pivot=epiv
            ),
            rot_cube(
                [min(s * 6.3 * mb, s * 7.1 * mb), head_y + 1.5, -18.35],
                [max(s * 6.3 * mb, s * 7.1 * mb), head_y + 3.0, -17.55],
                "eye_trough", rotation=[0.0, s * 16.0, 0.0], pivot=epiv
            ),
        ]})

    # -----------------------------------------------------------------------
    # 6. MASSIVE HOLLOW 3D U-TROUGH BABOON MANDIBLE, INTERLOCKING CURVED FANGS, MOLARS & ARCHED TONGUE
    # -----------------------------------------------------------------------
    jaw_piv = [0.0, nose_y - 0.50, -22.2]
    jaw_front_z = nose_z - 2.34
    jp = nose_pitch + 10.0
    jaw_cubes = [
        # 1. Deep heavy muscular mandible FLOOR slab (creates bone-crushing jaw depth + hides 3px upper fangs!)
        rot_cube(
            [-2.10, jaw_piv[1] - 2.42, jaw_front_z + 0.04],
            [ 2.10, jaw_piv[1] - 1.02, jaw_piv[2] + 1.25],
            "dark_skin", rotation=[jp, 0.0, 0.0], pivot=jaw_piv
        ),
        # 2. Heavy front lower-lip & chin wall (tucks snugly behind upper lip -> ZERO closed tooth slit!)
        rot_cube(
            [-2.02, jaw_piv[1] - 2.30, jaw_front_z + 0.02],
            [ 2.02, jaw_piv[1] + 0.36, jaw_front_z + 0.56],
            "dark_skin", rotation=[jp, 0.0, 0.0], pivot=jaw_piv
        ),
        # 3. Heavy left & right outer mandible sidewalls framing hollow U-trough (staggered -> 0 clashes!)
        _box_sym_one(1, 1.54, 2.06, jaw_piv[1] - 2.32, jaw_piv[1] + 0.34, jaw_front_z + 0.54, jaw_piv[2] + 1.18,
                     "dark_skin", [jp, 0.0, 0.0], jaw_piv),
        _box_sym_one(-1, 1.54, 2.06, jaw_piv[1] - 2.32, jaw_piv[1] + 0.34, jaw_front_z + 0.54, jaw_piv[2] + 1.18,
                     "dark_skin", [jp, 0.0, 0.0], jaw_piv),
        # 4. Massive muscular masseter jaw hinges rising high into cheeks (seals 62-deg yawn side gape!)
        _box_sym_one(1, 1.56, 2.04, jaw_piv[1] - 1.25, jaw_piv[1] + 1.25, jaw_piv[2] - 3.2, jaw_piv[2] + 1.05,
                     "muzzle", [jp, 0.0, 0.0], jaw_piv),
        _box_sym_one(-1, 1.56, 2.04, jaw_piv[1] - 1.25, jaw_piv[1] + 1.25, jaw_piv[2] - 3.2, jaw_piv[2] + 1.05,
                     "muzzle", [jp, 0.0, 0.0], jaw_piv),
        # 5. Recessed inner wine-crimson buccal gape folds (strictly inside outer walls -> 0 clashes!)
        _box_sym_one(1, 1.36, 1.52, jaw_piv[1] - 0.72, jaw_piv[1] + 0.96, jaw_piv[2] - 2.5, jaw_piv[2] + 0.65,
                     "mouth_dark", [jp, 0.0, 0.0], jaw_piv),
        _box_sym_one(-1, 1.36, 1.52, jaw_piv[1] - 0.72, jaw_piv[1] + 0.96, jaw_piv[2] - 2.5, jaw_piv[2] + 0.65,
                     "mouth_dark", [jp, 0.0, 0.0], jaw_piv),
        # 6. Compact dark chin under-fur blending smoothly into throat
        rot_cube(
            [-1.82, jaw_piv[1] - 2.54, jaw_piv[2] - 4.2],
            [ 1.82, jaw_piv[1] - 1.72, jaw_piv[2] + 0.92],
            "coat_dark", rotation=[jp - 2.0, 0.0, 0.0], pivot=jaw_piv
        ),
        # 7. Deep wine-crimson EXPOSED lower mouth floor inside the hollow U-trough!
        rot_cube(
            [-1.50, jaw_piv[1] - 1.00, jaw_front_z + 0.58],
            [ 1.50, jaw_piv[1] - 0.44, jaw_piv[2] + 0.45],
            "mouth_dark", rotation=[jp, 0.0, 0.0], pivot=jaw_piv
        ),
        # 8. Sculpted fleshy rose-crimson lower horseshoe gumline (staggered cleanly -> 0 clashes!)
        rot_cube(
            [-1.44, jaw_piv[1] - 0.50, jaw_front_z + 0.54],
            [ 1.44, jaw_piv[1] + 0.16, jaw_front_z + 1.22],
            "gum_rose", rotation=[jp, 0.0, 0.0], pivot=jaw_piv
        ),
        _box_sym_one(1, 0.96, 1.48, jaw_piv[1] - 0.54, jaw_piv[1] + 0.20, jaw_front_z + 1.24, jaw_piv[2] + 0.25,
                     "gum_rose", [jp, 0.0, 0.0], jaw_piv),
        _box_sym_one(-1, 0.96, 1.48, jaw_piv[1] - 0.54, jaw_piv[1] + 0.20, jaw_front_z + 1.24, jaw_piv[2] + 0.25,
                     "gum_rose", [jp, 0.0, 0.0], jaw_piv),
    ]

    # 4 INDIVIDUALLY SCULPTED LOWER INCISORS (tucked cleanly behind front lower lip!)
    for ix0, ix1 in ((0.08, 0.38), (0.46, 0.78)):
        for s in (1, -1):
            jaw_cubes.append(_box_sym_one(
                s, ix0, ix1, jaw_piv[1] + 0.08, jaw_piv[1] + 0.68,
                jaw_front_z + 0.62, jaw_front_z + 1.00,
                "tooth_ivory", [jp, 0.0, 0.0], jaw_piv
            ))

    # FIERCE 8-SEGMENT TANGENT-CONTINUOUS CURVED LOWER SABER TUSKS (interlocking anterior to upper fangs!)
    _jp_mat = euler([jp, 0.0, 0.0])
    for s in (1, -1):
        _lroot = vadd(jaw_piv, mat_vec(_jp_mat, vsub([s * 1.10, jaw_piv[1] + 0.02, jaw_front_z + 1.00], jaw_piv)))
        jaw_cubes.extend(_build_curved_baboon_fang(
            s,
            root_pt=_lroot,
            axis_dir=1,
            n_segs=8,
            total_len=2.45,
            r_x_base=0.25, r_z_base=0.32,
            r_x_tip=0.040, r_z_tip=0.048,
            th0_deg=20.0, th1_deg=-32.0,
            roll0_deg=1.0, roll1_deg=9.0,
            curve_pow=1.24, taper_pow=0.70, overlap=0.65, texels=5.0,
        ))
        # Tall sharp sectorial P3 honing premolar + P4 + 2 chunky back molars per side!
        for (mz0, mz1, my_top) in (
            (jaw_front_z + 1.56, jaw_front_z + 2.16, jaw_piv[1] + 1.02),
            (jaw_front_z + 2.30, jaw_front_z + 2.94, jaw_piv[1] + 0.80),
            (jaw_front_z + 3.08, jaw_front_z + 3.76, jaw_piv[1] + 0.72),
            (jaw_front_z + 3.90, jaw_front_z + 4.58, jaw_piv[1] + 0.66),
        ):
            jaw_cubes.append(_box_sym_one(
                s, 1.00, 1.42, jaw_piv[1] + 0.08, my_top, mz0, mz1,
                "tooth_ivory", [jp, 0.0, 0.0], jaw_piv
            ))

    bones.append({"name": "jaw", "parent": "head", "pivot": jaw_piv, "cubes": jaw_cubes})

    # SCULPTED 3-SEGMENT ARCHED MUSCULAR GROOVED PRIMATE TONGUE (0 clashes with jaw gums!)
    t_piv = [0.0, jaw_piv[1] - 0.34, jaw_piv[2] - 0.8]
    bones.append({"name": "tongue", "parent": "jaw", "pivot": t_piv, "cubes": [
        # Muscular tongue root arching gently toward throat
        rot_cube(
            [-0.94, jaw_piv[1] - 0.48, jaw_front_z + 3.05],
            [ 0.94, jaw_piv[1] + 0.34, jaw_piv[2] + 0.15],
            "mouth_pink", rotation=[jp, 0.0, 0.0], pivot=jaw_piv
        ),
        # Mid tongue body with central groove
        rot_cube(
            [-0.86, jaw_piv[1] - 0.50, jaw_front_z + 1.85],
            [ 0.86, jaw_piv[1] + 0.24, jaw_front_z + 3.12],
            "mouth_pink", rotation=[jp, 0.0, 0.0], pivot=jaw_piv
        ),
        # Rounded fleshy tongue tip resting inside lower U-trough
        rot_cube(
            [-0.68, jaw_piv[1] - 0.46, jaw_front_z + 0.98],
            [ 0.68, jaw_piv[1] + 0.10, jaw_front_z + 1.94],
            "mouth_pink", rotation=[jp, 0.0, 0.0], pivot=jaw_piv
        ),
    ]})

    # -----------------------------------------------------------------------
    # 7. PLUSH FURRY 5-BONE "BROKEN-STICK" BABOON TAIL
    # -----------------------------------------------------------------------
    tail_pts = [
        [0.0, hip_y + 4.4,            14.4],
        [0.0, hip_y + 11.4 * ta,      16.2 + 0.4 * ta],
        [0.0, hip_y + 14.0 * ta,      20.6 + 0.8 * ta],
        [0.0, hip_y + 11.4 * ta,      24.4 + 1.2 * ta],
        [0.0, hip_y +  4.2 * ta,      25.4 + 1.4 * ta],
        [0.0, hip_y -  4.2 * ta,      24.6 + 1.2 * ta],
    ]
    tail_r = [2.30, 2.08, 1.90, 1.72, 1.56, 1.38]
    for i in range(5):
        p0 = tail_pts[i]
        p1 = tail_pts[i + 1]
        dx, dy, dz = p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]
        L = math.sqrt(dx * dx + dy * dy + dz * dz)
        rm = 0.5 * (tail_r[i] + tail_r[i + 1])
        pitch = math.degrees(math.atan2(dy, dz))
        tcubes = [
            rot_cube(
                [-rm, p0[1] - rm, p0[2] - 0.90],
                [ rm, p0[1] + rm, p0[2] + L + 0.90],
                "tail_fur" if i < 4 else "coat_rear",
                rotation=[pitch, 0.0, 0.0], pivot=p0
            ),
            # Clean trimmer upper-arch fur layer along each segment
            rot_cube(
                [-(rm * 0.78), p0[1] + rm * 0.22, p0[2] + L * 0.08],
                [ (rm * 0.78), p0[1] + rm + 0.36, p0[2] + L * 0.84],
                "coat_upper" if i < 3 else "coat_mid",
                rotation=[pitch - 4.0, 0.0, 0.0], pivot=p0
            ),
        ]
        if i == 4:
            tcubes.append(rot_cube(
                [-1.72, p0[1] - 1.72, p0[2] + L * 0.46], [1.72, p0[1] + 1.72, p0[2] + L + 1.60],
                "coat_dark", rotation=[pitch, 0.0, 0.0], pivot=p0
            ))
        bones.append({
            "name": f"tail_{i + 1}",
            "parent": "hips" if i == 0 else f"tail_{i}",
            "pivot": p0,
            "cubes": tcubes,
        })

    # -----------------------------------------------------------------------
    # 8. PRIMATE CLAVICLES + PLUSH UPPER ARMS + SUPINATING FOREARMS + 5-DIGIT PINCHING HANDS
    #    (+clavicle, +wrist_roll, +thumb, +food_socket: 100% identical rest look, 0 extra boxes!)
    # -----------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        cl_p = [s * 2.8,  chest_y + 1.0,                 -11.4]
        sh_p = [s * 7.6,  25.0 * ll + (bs - 1.0) * 1.8,  -10.4]
        el_p = [s * 6.9,  14.2 * ll,                     -11.4]
        wr_p = [s * 6.4,   2.6,                          -13.2]
        mr_p = [round(0.5 * (el_p[k] + wr_p[k]), 3) for k in range(3)]

        # Articulated inner clavicle for forward/inward shoulder protraction & relaxed sitting droop
        bones.append({"name": f"clavicle_{side}", "parent": "chest", "pivot": cl_p, "cubes": []})

        ua_cubes = []
        _seg_limb(ua_cubes, sh_p, el_p, 2.55 * mb, 2.85 * mb, 2.10, 2.30, "coat_upper", steps=2, pad_start=1.2, pad_end=0.8)
        # Trimmer upper-arm fur wraps tapering smoothly into elbow
        _shingle_one(ua_cubes, s, sh_p[0] + s * 0.9, sh_p[1] - 2.2, sh_p[2] - 0.5, 2.0, 7.2, 3.4, "mantle_hi",  -3.0, 7.0, -5.0)
        _shingle_one(ua_cubes, s, sh_p[0] + s * 0.6, el_p[1] + 3.6, sh_p[2] + 0.5, 1.9, 6.0, 3.2, "coat_upper",  4.0, 5.0, -4.0)
        bones.append({"name": f"arm_{side}_upper", "parent": f"clavicle_{side}", "pivot": sh_p, "cubes": ua_cubes})

        # Split forearm cleanly at midpoint so shaggy elbow fur stays on arm_*_fore while
        # sleek dark lower forearm supinates 90-120 deg on arm_*_wrist_roll with zero fur twist!
        fa_segs = []
        _seg_limb(fa_segs, el_p, wr_p, 2.15, 2.28, 1.75, 1.88, "limb_lower", steps=2, pad_start=0.9, pad_end=0.7)
        fa_cubes = [fa_segs[0]]
        _shingle_one(fa_cubes, s, el_p[0] + s * 0.4, el_p[1] - 1.2, el_p[2] + 0.3, 1.9, 4.2, 2.8, "coat_mid", 4.0, 4.0, -3.0)
        bones.append({"name": f"arm_{side}_fore", "parent": f"arm_{side}_upper", "pivot": el_p, "cubes": fa_cubes})

        bones.append({"name": f"arm_{side}_wrist_roll", "parent": f"arm_{side}_fore", "pivot": mr_p, "cubes": [fa_segs[1]]})

        # Grasping Dark Hand Palm (grounded strictly at y = 0.000)
        hd_cubes = [
            cube([wr_p[0] - 2.25, 0.0, wr_p[2] - 2.30], [wr_p[0] + 2.25, 2.60, wr_p[2] + 1.65], "dark_skin"),
        ]
        bones.append({"name": f"arm_{side}_hand", "parent": f"arm_{side}_wrist_roll", "pivot": wr_p, "cubes": hd_cubes})

        # Articulated Opposable Primate Thumb (exact same rest cube moved onto its own pinch pivot!)
        th_piv = [wr_p[0] - s * 2.30, 0.76, wr_p[2] - 1.80]
        th_cubes = [
            rot_cube(
                [min(wr_p[0] - s * 2.28, wr_p[0] - s * 3.85), 0.02, wr_p[2] - 3.45],
                [max(wr_p[0] - s * 2.28, wr_p[0] - s * 3.85), 1.52, wr_p[2] - 1.20],
                "hand_digit", rotation=[0.0, s * 28.0, 0.0],
                pivot=th_piv,
            ),
        ]
        bones.append({"name": f"arm_{side}_thumb", "parent": f"arm_{side}_hand", "pivot": th_piv, "cubes": th_cubes})

        fpiv = [wr_p[0], 1.55, wr_p[2] - 2.32]
        f_cubes = []
        for fx_off, fw, flen in ((-1.68, 0.84, 2.85), (-0.56, 0.88, 3.25), (0.56, 0.88, 3.30), (1.68, 0.84, 2.95)):
            fx = wr_p[0] + s * fx_off
            z_end = wr_p[2] - 2.34 - flen
            f_cubes.append(cube([fx - fw * 0.5, 0.0, z_end], [fx + fw * 0.5, 1.82, wr_p[2] - 2.34], "hand_digit"))
        bones.append({"name": f"arm_{side}_fingers", "parent": f"arm_{side}_hand", "pivot": fpiv, "cubes": f_cubes})

        # Empty pinch-point food socket for mouth-target IK & future held food items (0 cubes)
        bones.append({
            "name": f"food_socket_{side}",
            "parent": f"arm_{side}_hand",
            "pivot": [round(wr_p[0] - s * 1.15, 3), 0.72, round(wr_p[2] - 3.35, 3)],
            "cubes": [],
        })

    # -----------------------------------------------------------------------
    # 9. PLUSH FURRY HIND LEGS (Sculpted Furry Thighs + Tapered Knee Fur -> Sleek Shins!)
    # -----------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        hp_p = [s * 5.6,  22.8 * ll,  12.0]
        kn_p = [s * 5.9,  12.8 * ll,  10.4]
        an_p = [s * 5.8,   2.6,       15.0]

        th_cubes = []
        _seg_limb(th_cubes, hp_p, kn_p, 2.85, 3.70, 2.35, 2.85, "coat_mid", steps=2, pad_start=1.2, pad_end=0.9)
        # Trimmer sculpted thigh fur wraps
        _shingle_one(th_cubes, s, hp_p[0] + s * 1.0, hp_p[1] - 2.0, hp_p[2] - 0.5, 2.0, 7.2, 3.7, "coat_upper", -3.0, 6.0, -5.0)
        _shingle_one(th_cubes, s, hp_p[0] + s * 0.8, kn_p[1] + 3.6, hp_p[2] + 0.4, 1.9, 6.0, 3.3, "coat_mid",    5.0, 5.0, -4.0)
        bones.append({"name": f"leg_{side}_thigh", "parent": "hips", "pivot": hp_p, "cubes": th_cubes})

        # Sleek backward-angled dark primate shin with trimmer upper-calf fur cuff
        shn_cubes = []
        _seg_limb(shn_cubes, kn_p, an_p, 2.18, 2.48, 1.72, 1.94, "limb_lower", steps=2, pad_start=0.9, pad_end=0.7)
        _shingle_one(shn_cubes, s, kn_p[0] + s * 0.4, kn_p[1] - 1.2, kn_p[2] + 0.7, 1.9, 4.4, 2.9, "coat_rear", 8.0, 4.0, -3.0)
        bones.append({"name": f"leg_{side}_shin", "parent": f"leg_{side}_thigh", "pivot": kn_p, "cubes": shn_cubes})

        # Broad Plantigrade 5-Toe Grasping Hind Foot (grounded strictly at y = 0.000)
        ft_cubes = [
            cube([an_p[0] - 2.15, 0.0, an_p[2] - 3.30], [an_p[0] + 2.15, 2.55, an_p[2] + 1.85], "dark_skin"),
            rot_cube(
                [min(an_p[0] - s * 2.18, an_p[0] - s * 3.70), 0.02, an_p[2] - 4.30],
                [max(an_p[0] - s * 2.18, an_p[0] - s * 3.70), 1.48, an_p[2] - 2.05],
                "hand_digit", rotation=[0.0, s * 28.0, 0.0],
                pivot=[an_p[0] - s * 2.20, 0.74, an_p[2] - 2.65]
            ),
        ]
        for tx_off, tw, tlen in ((-1.64, 0.82, 2.75), (-0.55, 0.86, 3.10), (0.55, 0.86, 3.15), (1.64, 0.82, 2.85)):
            tx = an_p[0] + s * tx_off
            z_end = an_p[2] - 3.34 - tlen
            ft_cubes.append(cube([tx - tw * 0.5, 0.0, z_end], [tx + tw * 0.5, 1.76, an_p[2] - 3.34], "hand_digit"))
        bones.append({"name": f"leg_{side}_foot", "parent": f"leg_{side}_shin", "pivot": an_p, "cubes": ft_cubes})

    return bones


# ---------------------------------------------------------------------------
# Stage 3 Sculpted Studio Clay Palette (Accurate Reference Tones)
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "mantle_tip":    (208, 180, 138),  # sunlit warm sand-khaki outer tips & cheek flare
    "brow_visor":    (204, 174, 132),  # sunlit sand-khaki curved supraorbital brow bar
    "mantle_hi":     (180, 148, 106),  # warm golden-khaki shoulder mantle & nape
    "mantle_mid":    (154, 122,  84),  # earthy olive-ochre mid-mantle & cheek locks
    "mantle_base":   (112,  86,  58),  # deep warm umber inner cheek & under-mantle shadow
    "coat_upper":    (168, 138,  98),  # sunlit warm golden-olive upper back fur
    "coat_mid":      (148, 118,  82),  # rich warm earthy-taupe waist & flank fur
    "coat_rear":     (138, 108,  74),  # warm earthy-brown hindquarters & thighs
    "coat_dark":     ( 84,  62,  42),  # deep dark-umber undercoat, inner cheek fur & tail tip
    "tail_fur":      (144, 114,  78),  # broken-stick tail
    "limb_lower":    ( 82,  70,  64),  # warm charcoal-taupe lower forearms & shins
    "muzzle":        ( 76,  64,  59),  # warm earthy charcoal-umber hairless primate muzzle
    "muzzle_bridge": (114,  98,  90),  # weathered warm cocoa-taupe nasal bridge
    "muzzle_tip":    ( 70,  59,  54),  # squared forward-facing nostril tip pad
    "nostril_void":  ( 24,  19,  17),  # deep recessed dark nostril cavities
    "dark_skin":     ( 60,  50,  46),  # warm dark charcoal-umber face skin, hands, feet
    "nail_slate":    (104,  92,  86),  # subtle warm-taupe primate fingernails
    "eye_trough":    ( 28,  22,  20),  # deep shadowed orbital recess under brow visor
    "eyelid_skin":   ( 94,  80,  72),  # warm dusty-taupe hooded upper eyelid rim
    "eye_iris_dark": (114,  54,  12),  # deep chestnut-mahogany outer iris ring
    "eye_amber":     (184, 100,  22),  # fierce burnt-chestnut amber primate iris
    "eye_amber_hi":  (214, 130,  36),  # lower-iris warm golden glow
    "pupil_black":   ( 18,  12,   9),  # deep espresso-black primate pupil
    "eye_glint":     (226, 198, 162),  # natural warm-cream eye catchlight (not neon white!)
    "callosity":       (186, 120, 124),  # warm dusty rose-mauve callosity base
    "callosity_hi":    (214, 148, 146),  # bright warm dusty-coral pink cushion highlight
    "callosity_cleft": (118,  70,  76),  # soft recessed gluteal cleft shadow
    "mouth_dark":    ( 80,  24,  30),  # deep wine-crimson oral vault
    "palate_ribbed": (118,  38,  48),  # ribbed crimson hard palate
    "gum_rose":      (148,  52,  64),  # glossy crimson-rose gumline
    "mouth_pink":    (184,  92, 102),  # fleshy rose-pink tongue
    "tooth_ivory":   (240, 234, 222),  # gleaming ivory incisors & molars
    "tooth_fang":    (246, 240, 228),  # gleaming leopard-length fluted saber fangs
}

# ---------------------------------------------------------------------------
# Stage 4/5 Golden Savanna Chacma (P. u. griseipes) Pixel-Art Paint Pass
#   - Overlapping V-tip scalloped fur locks with hue-shifted espresso creases
#   - Luminous honey-ochre sunlit cape & cheek whiskers over rich cocoa-brown body
#   - Jagged pixel-art fur-to-skin forearm/shin fades & fluted ivory dagger fangs
# ---------------------------------------------------------------------------
C_CHARCOAL   = ( 40,  32,  30)   # deep espresso-charcoal crevices, palms, orbital AO
C_DARK_SKIN  = ( 62,  52,  47)   # warm earthy charcoal-umber face, jaw, hands, feet
C_SLATE_BRN  = (104,  89,  82)   # weathered dusty slate-brown snout bridge & nails
C_SLATE_HI   = (132, 116, 108)   # warm slate highlight on nasal ridge & nails
C_SHADOW     = ( 56,  38,  24)   # hue-shifted deep espresso-chocolate lock creases
C_DEEP_UMBER = ( 78,  52,  32)   # rich dark cocoa-umber undercoat, inner cheek & belly
C_WARM_UMBER = (118,  82,  48)   # rich warm cinnamon-cocoa lower flanks & hindquarters
C_OLIVE_MID  = (154, 114,  68)   # warm golden-cocoa primary mid-coat
C_KHAKI_BUFF = (192, 152,  98)   # luminous honey-ochre shoulder cape & cheek whiskers
C_SUNLIT_SND = (220, 184, 128)   # sunlit warm golden-sand brow, crown & shoulder crest
C_CREAM_TIP  = (236, 206, 156)   # brightest sunlit crest & whisker highlights
C_CALLO_DARK = (144,  80,  86)   # muted rose-mauve callosity shadow & outer rim
C_CALLO_MID  = (188, 118, 120)   # warm dusty-rose callosity body
C_CALLO_PINK = (216, 146, 144)   # warm sunlit coral-rose cushion
C_CALLO_HI   = (232, 170, 164)   # soft highlight on upper callosity pads
C_EYE_RIM    = ( 74,  34,  10)   # dark chestnut-mahogany limbal rim
C_EYE_AMBER  = (178,  96,  20)   # fierce burnt-chestnut amber primate iris
C_EYE_GOLD   = (216, 134,  36)   # warm golden lower-iris glow
C_PUPIL      = ( 16,  11,   9)   # deep glossy espresso-black pupil
C_GLINT      = (226, 198, 162)   # natural warm-cream eye catchlight
C_EYELID     = (108,  92,  82)   # warm dusty-taupe hooded upper eyelid
C_MOUTH_DARK = ( 82,  22,  32)   # deep wine-crimson oral vault & buccal cheeks
C_GUM_ROSE   = (154,  54,  66)   # fleshy moist crimson-rose dental gumlines
C_MOUTH_PINK = (186,  86,  98)   # fleshy rose-pink ribbed palate & grooved tongue
C_TOOTH_BASE = (214, 202, 176)   # warm enamel-ochre gumline root
C_TOOTH_TIP  = (252, 248, 238)   # razor-sharp gleaming ivory fang tip

FACE_SHADE = {
    "up": 1.07, "down": 0.70, "north": 1.00, "south": 0.91, "east": 0.95, "west": 0.95,
}


def _fur_tuft_sample(u_across, u_down, seed_plane):
    """Hand-crafted organic staggered overlapping Minecraft V-tip fur-lock evaluator (zero wood grain!)."""
    gx = u_across * 0.44
    gy = u_down * 0.34
    row = int(math.floor(gy))
    row_shift = (0.5 if (row & 1) else 0.0) + (hash3(row, seed_plane, 13) - 0.5) * 0.28
    col = int(math.floor(gx + row_shift))

    h_id  = hash3(col, row, seed_plane + 41)
    h_len = hash3(col, row, seed_plane + 73)
    h_cx  = (hash3(col, row, seed_plane + 97) - 0.5) * 0.26

    lx = ((gx + row_shift) - col) - 0.5 - h_cx
    ly = gy - row
    tip_y = 0.06 + 0.14 * h_len + 0.68 * (lx * lx * 2.2)
    d_above = ly - tip_y
    if abs(d_above) < 0.13:
        return (0.18, True, False, h_id)
    elif 0.13 <= d_above < 0.42:
        center_glow = max(0.0, 1.0 - abs(lx) * 2.2)
        return (0.72 + 0.28 * center_glow, False, True, h_id)
    elif d_above < 0.0:
        return (0.42, False, False, hash3(col, row - 1, seed_plane + 41))
    else:
        root_fade = max(0.0, (ly - 0.55) / 0.45)
        return (0.58 - 0.22 * root_fade, False, False, h_id)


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
    # 2. INTERIOR THREAT MOUTH: CRIMSON VAULT, GUMS, FLUTED FANGS & TONGUE
    # ------------------------------------------------------------------
    if part in ("tooth_ivory", "tooth_fang"):
        # Gleaming sculpted baboon dagger canines: ochre enamel root -> bright pearl-ivory razor saber!
        if part == "tooth_fang" and "_fang_u" in box:
            u_f = box["_fang_u"]
            if u_f < 0.24:
                col = mix((182, 162, 128), C_TOOTH_BASE, u_f / 0.24)
            else:
                col = mix(C_TOOTH_BASE, (254, 251, 245), smooth((u_f - 0.24) / 0.76))
            # Iconic Chacma baboon anterior longitudinal canine groove + glossy enamel ridge!
            if face == "north":
                if 0.36 <= ux <= 0.64:
                    col = mix(col, (162, 146, 120), 0.44 * (1.0 - 0.45 * u_f))
                elif ux < 0.28 or ux > 0.72:
                    col = mix(col, (255, 253, 248), 0.35)
            elif face == "south":
                # Subtle razor-honed posterior cutting keel shadow
                col = mix(col, (188, 178, 158), 0.26)
            elif face in ("east", "west") and u_f > 0.18:
                # Wet enamel side sheen running along the swept saber blade
                if 0.22 <= uz <= 0.46:
                    col = mix(col, (255, 253, 248), 0.28)
            return _clamp_rgb(shade(col, f_bias * (0.97 + 0.05 * nf)))
        tip_t = (1.0 - uy) if bone == "head" else uy
        col = mix(C_TOOTH_BASE, C_TOOTH_TIP, smooth(tip_t * 0.92 + 0.08))
        if face in ("east", "west") and tip_t < 0.25:
            col = mix(col, C_TOOTH_BASE, 0.35)
        return _clamp_rgb(shade(col, f_bias * (0.97 + 0.05 * nf)))

    if part == "gum_rose":
        # Moist fleshy crimson-rose dental gumline with subtle root-ridge modulation
        col = mix(C_MOUTH_DARK, C_GUM_ROSE, 0.65 + 0.25 * mottle)
        if face in ("north", "east", "west") and (uy < 0.35 if bone == "head" else uy > 0.65):
            col = mix(col, C_MOUTH_PINK, 0.34)
        return _clamp_rgb(shade(col, f_bias * (0.93 + 0.12 * nf)))

    if part == "mouth_dark":
        # Deep shadowy maroon pharynx & buccal walls (dramatic cavern contrast behind ivory fangs!)
        col = mix((52, 16, 22), C_MOUTH_DARK, 0.45 + 0.35 * nc)
        return _clamp_rgb(shade(col, f_bias * (0.84 + 0.14 * nf)))

    if part == "palate_ribbed":
        # Deep ribbed wine-crimson vaulted hard palate (distinct from brighter pink tongue!)
        rib = 0.36 if (int(math.floor(z * 2.1)) % 2 == 0 and face == "down") else 0.0
        col = mix(C_MOUTH_DARK, C_GUM_ROSE, 0.28 + rib + 0.10 * nc)
        if abs(wx) < 0.18:
            col = mix(col, (56, 18, 24), 0.32)  # median palatine raphe ridge
        return _clamp_rgb(shade(col, f_bias * (0.88 + 0.12 * nf)))

    if part == "mouth_pink":
        # Fleshy arched muscular primate tongue with crisp central groove & moist top sheen!
        groove = abs(wx) < 0.22 and bone == "tongue"
        col = mix(C_MOUTH_PINK, C_GUM_ROSE, 0.48 if groove else 0.08)
        if bone == "tongue" and face == "up" and not groove and 0.18 < uz < 0.82:
            col = mix(col, (218, 122, 132), 0.28)
        return _clamp_rgb(shade(col, f_bias * (0.93 + 0.12 * mottle)))

    # ------------------------------------------------------------------
    # 3. ORGANIC BLENDED DUSTY-ROSE ISCHIAL CALLOSITIES
    # ------------------------------------------------------------------
    if part == "callosity_cleft":
        return _clamp_rgb(shade(mix(C_CALLO_DARK, C_CHARCOAL, 0.45), 0.86))

    if part in ("callosity", "callosity_hi"):
        cleft_d = smooth(abs(wx) / 2.4)
        upper_t = smooth((wy - 20.4) / 6.8)
        rim_d = smooth((abs(wx) - 4.1) / 1.4) if abs(wx) > 4.1 else 0.0
        hi_bias = 0.20 if part == "callosity_hi" else 0.0
        base_t = max(0.0, min(1.0, 0.36 * upper_t + 0.28 * cleft_d + 0.18 * mottle + hi_bias))
        if base_t < 0.35:
            col = mix(C_CALLO_DARK, C_CALLO_MID, base_t / 0.35)
        elif base_t < 0.78:
            col = mix(C_CALLO_MID, C_CALLO_PINK, (base_t - 0.35) / 0.43)
        else:
            col = mix(C_CALLO_PINK, C_CALLO_HI, (base_t - 0.78) / 0.22)
        if abs(wx) < 0.90:
            col = mix(col, C_CALLO_DARK, (1.0 - abs(wx) / 0.90) * 0.48)
        if rim_d > 0.0:
            col = mix(col, C_CALLO_DARK, rim_d * 0.42)
        return _clamp_rgb(shade(col, f_bias * (0.94 + 0.11 * nf)))

    # ------------------------------------------------------------------
    # 4. LEATHERY NAKED PRIMATE FACE, TWO-STAGE SNOUT & GRASPING HANDS/FEET
    # ------------------------------------------------------------------
    if part == "hand_digit":
        # Individually sculpted finger/toe/thumb with painted slate fingernail & knuckle crease!
        if face == "up":
            if uz < 0.26:
                # Glossy slate-brown primate fingernail on tip of digit
                col = mix(C_SLATE_BRN, C_SLATE_HI, 0.45 + 0.35 * (1.0 - uz / 0.26))
                return _clamp_rgb(shade(col, f_bias * (0.95 + 0.08 * nf)))
            knuckle = 0.46 < uz < 0.68
            col = mix(C_DARK_SKIN, C_SLATE_BRN, 0.42 if knuckle else (0.14 + 0.20 * mottle))
            return _clamp_rgb(shade(col, f_bias * bevel * (0.92 + 0.12 * nf)))
        elif face == "down":
            return _clamp_rgb(shade(mix(C_CHARCOAL, C_DARK_SKIN, 0.30 * nc), f_bias))
        else:
            col = mix(C_CHARCOAL, C_DARK_SKIN, 0.40 + 0.34 * mottle)
            return _clamp_rgb(shade(col, f_bias * bevel * (0.92 + 0.12 * nf)))

    if part == "nail_slate":
        # Crisp glossy slate-brown primate fingernails (lighter near nail tip)
        tip_t = 1.0 - uz
        col = mix(C_SLATE_BRN, C_SLATE_HI, 0.45 + 0.45 * tip_t)
        return _clamp_rgb(shade(col, f_bias * (0.96 + 0.08 * nf)))

    if part in ("muzzle_bridge", "muzzle", "muzzle_tip", "dark_skin"):
        # Distinguish grasping hands/feet vs naked face/snout vs rump cleft
        is_hand_foot = any(k in bone for k in ("hand", "fingers", "thumb", "foot"))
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
    # 5. LOWER LIMBS WITH JAGGED PIXEL-ART FUR-TO-SKIN FADE!
    # ------------------------------------------------------------------
    if part == "limb_lower":
        jagged_edge = 10.6 + 1.6 * (_pix_noise(wx * 1.4, 0.0, wz * 1.4, scale=1.5, seed=61) - 0.5)
        if wy > jagged_edge:
            tv, is_cr, is_tp, tid = _fur_tuft_sample(wx + wz, wy, 7)
            col = mix(C_DEEP_UMBER, C_WARM_UMBER, 0.40 + 0.40 * tid)
            if is_cr:
                col = mix(col, C_SHADOW, 0.42)
            elif is_tp:
                col = mix(col, C_OLIVE_MID, 0.30)
            return _clamp_rgb(shade(col, f_bias * (0.92 + 0.14 * tv)))
        grad_h = smooth((wy - 3.2) / 7.8)
        col = mix(C_CHARCOAL, mix(C_DARK_SKIN, C_SLATE_BRN, 0.32 + 0.18 * mottle), 0.38 + 0.54 * grad_h)
        return _clamp_rgb(shade(col, f_bias * (0.94 + 0.10 * nf)))

    # ------------------------------------------------------------------
    # 6. SUNLIT SCALLOPED SUPRAORBITAL BROW VISOR
    # ------------------------------------------------------------------
    if part == "brow_visor":
        tv, is_cr, is_tp, tid = _fur_tuft_sample(wx * 1.25, wy * 1.15, 3)
        col = mix(C_KHAKI_BUFF, C_SUNLIT_SND, 0.46 + 0.38 * tid)
        if is_cr and face == "north":
            col = mix(col, C_WARM_UMBER, 0.42)
        elif face == "up" or is_tp:
            col = mix(col, C_CREAM_TIP, 0.30)
        elif face == "down":
            col = mix(C_SHADOW, C_DEEP_UMBER, 0.45)
        if face == "north" and abs(wx) < 0.40 and 0.36 < uy < 0.66:
            col = mix(col, C_DARK_SKIN, 0.42)
        return _clamp_rgb(shade(col, f_bias * bevel * (0.94 + 0.10 * tv)))

    # ------------------------------------------------------------------
    # 7. GOLDEN SAVANNA CHACMA SCALLOPED PIXEL-ART FUR COAT
    # ------------------------------------------------------------------
    if face in ("up", "down"):
        u_ac, u_dn, sp = wx, -wz, 11
    elif face in ("north", "south"):
        u_ac, u_dn, sp = wx, wy, 23
    else:
        u_ac, u_dn, sp = wz, wy, 37

    tv, is_cr, is_tp, tid = _fur_tuft_sample(u_ac, u_dn, sp)

    sun_h = smooth((wy - 16.5) / 23.0)
    cape_z = smooth((-wz + 2.0) / 20.0)
    cheek_w = 1.0 if (bone == "head" and part in ("mantle_hi", "mantle_mid") and abs(wx) > 4.2) else 0.0
    rear_d = smooth((wz - 8.0) / 16.0)

    part_base = {
        "mantle_tip":  0.84,
        "mantle_hi":   0.70,
        "mantle_mid":  0.54,
        "coat_upper":  0.58,
        "coat_mid":    0.45,
        "tail_fur":    0.44,
        "coat_rear":   0.36,
        "mantle_base": 0.24,
        "coat_dark":   0.14,
    }.get(part, 0.46)

    v = part_base
    v += (sun_h - 0.50) * 0.24
    v += cape_z * 0.44 * 0.30
    v += cheek_w * 0.14
    v -= rear_d * 0.14
    v += (tid - 0.50) * 0.16
    if face == "up":
        v += 0.12
    elif face == "down":
        v -= 0.24
    if bone in ("tail_4", "tail_5"):
        v -= 0.22
    if wy < 20.5 and bone in ("waist", "chest", "hips"):
        v -= smooth((20.5 - wy) / 4.8) * 0.26

    if is_cr:
        v -= 0.20
    elif is_tp:
        v += 0.11
    else:
        v += (tv - 0.50) * 0.12

    # Subtle golden agouti sunlit shimmer
    if sun_h > 0.45 and nf > 0.80 and not is_cr:
        v += 0.18 * 0.32

    if face not in ("up", "down") and uy > 0.86:
        v -= 0.10

    v = max(0.0, min(1.0, v))
    stops = (
        (0.00, C_SHADOW),
        (0.18, C_DEEP_UMBER),
        (0.38, C_WARM_UMBER),
        (0.58, C_OLIVE_MID),
        (0.78, C_KHAKI_BUFF),
        (0.92, C_SUNLIT_SND),
        (1.00, C_CREAM_TIP),
    )
    col = stops[-1][1]
    for i in range(len(stops) - 1):
        t0, c0 = stops[i]
        t1, c1 = stops[i + 1]
        if v <= t1:
            col = mix(c0, c1, (v - t0) / max(t1 - t0, 1e-5))
            break

    k = f_bias * (0.95 if edge_d < 0.07 else 1.01) * (0.96 + 0.08 * nf)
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
            elif part in ("mouth_dark", "palate_ribbed", "mouth_pink", "gum_rose", "tooth_ivory", "tooth_fang"):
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


def _build_body_plan(raw_bones, meta, clip_names):
    bnames = [b["name"] for b in raw_bones]
    have = set(clip_names)
    all_switches = [
        ["idle", "walk"], ["walk", "idle"],
        ["walk", "run"], ["run", "walk"],
        ["idle", "sit_down"], ["sit_down", "sit"], ["sit", "sit_up"], ["sit_up", "idle"],
        ["sit", "eat_hand"], ["eat_hand", "sit"],
        ["sit", "sit_groom"], ["sit_groom", "sit"],
        ["sit", "sleep"], ["sleep", "sit"],
        ["idle", "forage"], ["forage", "idle"],
        ["idle", "threat_display"], ["threat_display", "idle"],
        ["idle", "alert_bark"], ["alert_bark", "idle"],
        ["idle", "lip_smack"], ["lip_smack", "idle"],
        ["idle", "mood_curious"], ["mood_curious", "idle"],
        ["idle", "mood_angry"], ["mood_angry", "idle"],
        ["idle", "bite_swipe"], ["bite_swipe", "idle"],
        ["run", "bite_swipe"],
        ["idle", "hit_recoil"], ["hit_recoil", "idle"],
        ["idle", "drink"], ["drink", "idle"],
        ["idle", "death"],
        ["walk", "step_up_1000"], ["step_up_1000", "walk"],
        ["idle", "step_up_1000"], ["step_up_1000", "idle"],
        ["walk", "step_down_1000"], ["step_down_1000", "walk"],
        ["idle", "step_down_1000"], ["step_down_1000", "idle"],
    ]
    switches = [s for s in all_switches if s[0] in have and s[1] in have]

    feet_free = [c for c in (
        "walk", "run", "sit_down", "sit", "sit_up", "eat_hand", "sit_groom", "sleep",
        "forage", "mood_curious", "mood_angry", "bite_swipe", "hit_recoil", "death",
        "step_up_1000", "step_down_1000",
    ) if c in have]

    tuck_ok = [c for c in (
        "run", "sit_down", "sit", "sit_up", "eat_hand", "sit_groom", "sleep",
        "forage", "threat_display", "drink", "bite_swipe", "hit_recoil", "death",
        "step_up_1000", "step_down_1000",
    ) if c in have]

    feet_up_ok = {
        "sit_down": ["l1", "r1"],
        "sit": ["l1", "r1"],
        "sit_up": ["l1", "r1"],
        "forage": ["r1"],
        "eat_hand": ["l1", "r1"],
        "sit_groom": ["l1", "r1"],
        "sleep": ["l1", "r1"],
        "mood_curious": ["r1"],
        "mood_angry": ["l1"],
        "bite_swipe": ["r1"],
        "hit_recoil": ["l1", "r1"],
        "death": "*",
    }
    feet_up_ok = {k: v for k, v in feet_up_ok.items() if k in have}

    return {
        "model": "chacma_baboon",
        "about": (
            "Chacma Baboon (Papio ursinus) adult male body plan — first monkey & first primate "
            "(1.25b tall x 1.87b long at MODEL_SCALE=0.50 -> px=0.03125 blocks/px). "
            "Read by tools/clip_check.py, tools/body_plan.py, and the game."
        ),
        "family": "upright_four_legs",
        "root": "root",
        "forebody": "chest",
        "head": {
            "bone": "head",
            "jaws": ["jaw"],
        },
        "chain": ["head", "neck", "chest", "waist", "hips", "tail_1", "tail_2", "tail_3", "tail_4", "tail_5"],
        "legs": {
            "l1": ["arm_l_upper", "arm_l_fore", "arm_l_hand"],
            "r1": ["arm_r_upper", "arm_r_fore", "arm_r_hand"],
            "l2": ["leg_l_thigh", "leg_l_shin", "leg_l_foot"],
            "r2": ["leg_r_thigh", "leg_r_shin", "leg_r_foot"],
        },
        "bones": {n: n for n in bnames},
        "checks": {
            "px": round(MODEL_SCALE / 16.0, 6),
            "blend": 4,
            "feet_parts": ["hand", "fingers", "thumb", "foot"],
            "feet_free": feet_free,
            "tuck_ok": tuck_ok,
            "feet_up_ok": feet_up_ok,
            "body_bones": ["chest", "waist", "hips"],
            "jaw": {"bone": "jaw", "flag_below": -2.0},
            "walks": {k: round(v, 3) for k, v in meta["walks"].items()},
            "switches": switches,
        },
    }


def export_game():
    """Export Chacma Baboon geo (with game_faces=True), texture, animations, BlockMoves & body plan."""
    import chacma_baboon_anims

    raw_bones = build_bones()
    clashes = face_clashes(raw_bones)
    pokes = check_mouth_sealed(raw_bones)
    assert len(clashes) == 0, f"Cannot export with {len(clashes)} face clashes!"
    assert len(pokes) == 0, f"Cannot export with {len(pokes)} closed-mouth pokes!"

    painted_bones, rows, tw, th = paint_faces(raw_bones, TEXELS, paint_baboon_rich)
    clips, meta = chacma_baboon_anims.build_all_clips(raw_bones)

    geo_data = geo("chacma_baboon", painted_bones, tw, th, (2.4, 2.2, [0, 0.8, 0]))
    plan_data = _build_body_plan(raw_bones, meta, list(clips.keys()))

    write_assets({
        "geo/entity/chacma_baboon.geo.json": geo_data,
        "textures/entity/chacma_baboon.png": png(rows),
        "animations/entity/chacma_baboon.animation.json": animations(clips),
        "block_moves/chacma_baboon.json": meta["block_moves"],
        "body_plans/chacma_baboon.json": plan_data,
    }, mod="savanna", faces=True)
    print(f"Exported Chacma Baboon ({len(raw_bones)} bones, {sum(len(b['cubes']) for b in raw_bones)} boxes, "
          f"{tw}x{th} texture, {len(clips)} clips + BlockMoves + body_plan).")


def main():
    if "--export" in sys.argv:
        export_game()
        return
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
