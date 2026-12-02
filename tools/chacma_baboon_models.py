"""Chacma Baboon (Papio ursinus) — Model & Workshop Builder (tools/chacma_baboon_models.py).

First Monkey & First Primate (antcolonies:chacma_baboon, savanna, 'upright_four_legs' family).
Working model grid at MODEL_SCALE = 0.50 in-game (32.0 model px = 1.0 real block, px = 0.03125 blocks/px):
  - Crest height:        ~1.22 blocks (~39.0 px, matching Size chart's 0.69 x Steve ratio)
  - Body length:         ~1.54 blocks (~49.2 px snout to rump)
  - Total length:        ~1.88 blocks (~60.0 px snout to broken-stick tail arch)
  - Front mantle width:  ~0.77 blocks (~24.6 px across shaggy shoulders)
  - Rear width:          ~0.64 blocks (~20.4 px across thighs/hips)

Stage 2 (Plain 3D Shape — v3):
  - Pelvis-anchored primate spine (root -> hips -> waist -> chest -> neck -> head) ready for
    horizontal quadruped walk/run, upright seated sit/threat_display, and hunched forage.
  - Steep sloping front-heavy silhouette: rounded shaggy head/shoulder mantle (~39.2 px) sloping
    cleanly down to lean hindquarters (~30 px) with high athletic belly clearance (~16.5 px).
  - Long steeply-pitched dog-like dark muzzle, overhanging shaggy brow shelf, deep-set eye
    recesses, sealed jaw placeholder ready for Stage 3 canines/mouth interior.
  - Long, bold, muscular primate arms & sweeping athletic hind legs grounded at y = 0.000.
  - Plump twin rounded dusty-rose ischial callosity cushions under the thick continuous 5-bone
    "broken-stick" tail.

Run:
    python tools/chacma_baboon_models.py
    python tools/workshop.py snapshot chacma_baboon --note "Stage 2 v3: Plain 3D Shape"
    python tools/workshop.py angles chacma_baboon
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
MANE_BULK      = 1.00   # shaggy shoulder & head mantle fullness
MUZZLE_LEN     = 1.00   # dog-like muzzle length multiplier
MUZZLE_PITCH   = 26.0   # downward muzzle tilt (deg)
BACK_SLOPE     = 1.00   # shoulder-over-hip height dominance
LEG_LEN        = 1.00   # limb length / belly clearance multiplier
TAIL_ARCH      = 1.00   # iconic broken-stick tail arch height/reach
WORKSHOP_LOOK  = "plain"  # "plain" = Stage 2 clay; "rich" = Stage 4 pixel art

TEXELS = 2.0

WORKSHOP_SHAPE = [
    ("MANE_BULK",    "Shaggy mantle bulk",         0.82, 1.20, 0.02),
    ("MUZZLE_LEN",   "Dog-like muzzle length",     0.85, 1.20, 0.02),
    ("MUZZLE_PITCH", "Muzzle downward angle (deg)", 18.0, 34.0, 1.0),
    ("BACK_SLOPE",   "Shoulder-to-hip slope",      0.85, 1.15, 0.02),
    ("LEG_LEN",      "Limb length / stance height", 0.88, 1.14, 0.02),
    ("TAIL_ARCH",    "Broken-stick tail arch",     0.82, 1.18, 0.02),
]

WORKSHOP_PARTS = {
    "head":       ["neck", "head", "jaw"],
    "mantle":     ["chest"],
    "torso":      ["waist", "hips"],
    "tail":       ["tail_1", "tail_2", "tail_3", "tail_4", "tail_5"],
    "front_arms": ["arm_l_upper", "arm_l_fore", "arm_l_hand",
                   "arm_r_upper", "arm_r_fore", "arm_r_hand"],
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
# Skeleton & Plain 3D Shape Builder (Stage 2 v3)
# ---------------------------------------------------------------------------
def build_bones():
    mb = MANE_BULK
    ml = MUZZLE_LEN
    mp = MUZZLE_PITCH
    bs = BACK_SLOPE
    ll = LEG_LEN
    ta = TAIL_ARCH

    # Core heights (y=0 ground; ~39.4 px crest, athletic ~16.5-18.5 px belly clearance)
    hip_y   = 23.0 * ll
    waist_y = 24.4 * ll
    chest_y = 26.2 * ll + (bs - 1.0) * 2.5
    neck_y  = 29.8 * ll + (bs - 1.0) * 3.5
    head_y  = 31.4 * ll + (bs - 1.0) * 4.0

    bones = []
    bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # -----------------------------------------------------------------------
    # 1. HIPS / PELVIS (Lean hindquarters, rump dome, plump twin rose callosities)
    # -----------------------------------------------------------------------
    hips_piv = [0.0, hip_y, 11.4]
    hips_cubes = []
    # Main pelvis barrel (separated slightly in Y/Z so zero coplanar down-face clash!)
    _chamfer_z(hips_cubes, 7.2, 13.6, hip_y + 1.15, 5.7, 5.15, "coat_rear", jitter=1.0)
    _chamfer_z(hips_cubes, 13.4, 17.6, hip_y + 0.70, 5.2, 4.75, "coat_rear", jitter=2.0)
    # Upper rump crest sloping gently downward toward tail base
    hips_cubes.append(rot_cube(
        [-4.5, hip_y + 3.8, 9.2], [4.5, hip_y + 7.0, 17.4],
        "coat_upper", rotation=[-8.0, 0.0, 0.0], pivot=[0.0, hip_y + 5.4, 13.3]
    ))
    # Rear shaggy haunch fur framing outer sides of the callosities
    _box_sym(hips_cubes, 4.0, 6.2, hip_y - 3.8, hip_y + 4.4, 12.8, 17.4, "coat_rear",
             rot_deg=[8.0, 6.0, 0.0], piv=[5.1, hip_y + 0.3, 15.1])
    # Twin plump rounded dusty-rose ischial callosity cushions
    _box_sym(hips_cubes, 0.45, 5.10, hip_y - 2.2, hip_y + 4.7, 16.0, 19.2, "callosity",
             rot_deg=[10.0, 8.0, 0.0], piv=[2.75, hip_y + 1.25, 17.6])
    # Rounded outer cushion bevel on each callosity pad
    _box_sym(hips_cubes, 1.05, 4.40, hip_y - 1.3, hip_y + 3.8, 18.4, 20.0, "callosity_hi",
             rot_deg=[10.0, 8.0, 0.0], piv=[2.75, hip_y + 1.25, 19.2])
    # Narrow dark medial cleft between the twin pads
    hips_cubes.append(cube([-0.60, hip_y - 1.8, 16.4], [0.60, hip_y + 4.0, 18.6], "dark_skin"))

    bones.append({"name": "hips", "parent": "root", "pivot": hips_piv, "cubes": hips_cubes})

    # -----------------------------------------------------------------------
    # 2. WAIST (High tucked athletic loin sloping UP from hips to chest!)
    # -----------------------------------------------------------------------
    waist_piv = [0.0, waist_y, 7.6]
    waist_cubes = []
    waist_cubes.append(rot_cube(
        [-5.5, waist_y - 5.2, -1.6], [5.5, waist_y + 5.6, 8.8],
        "coat_mid", rotation=[-12.0 * bs, 0.0, 0.0], pivot=[0.0, waist_y + 0.2, 3.6]
    ))
    waist_cubes.append(rot_cube(
        [-4.4, waist_y + 4.0, -2.0], [4.4, waist_y + 7.2, 8.4],
        "coat_upper", rotation=[-13.0 * bs, 0.0, 0.0], pivot=[0.0, waist_y + 5.6, 3.2]
    ))
    waist_cubes.append(rot_cube(
        [-6.5 * mb, waist_y - 2.8, -2.4], [6.5 * mb, waist_y + 6.4, 4.2],
        "mantle_mid", rotation=[-14.0 * bs, 0.0, 0.0], pivot=[0.0, waist_y + 1.8, 0.9]
    ))
    _box_sym(waist_cubes, 4.5, 6.2, waist_y - 4.0, waist_y + 3.8, -1.0, 8.0, "coat_mid",
             rot_deg=[-11.0 * bs, -4.0, 0.0], piv=[5.35, waist_y, 3.5])

    bones.append({"name": "waist", "parent": "hips", "pivot": waist_piv, "cubes": waist_cubes})

    # -----------------------------------------------------------------------
    # 3. CHEST & SHAGGY SHOULDER MANTLE (Rounded sloping dome — no boxy square shoulders!)
    # -----------------------------------------------------------------------
    chest_piv = [0.0, chest_y, -1.0]
    chest_cubes = []
    # Core deep muscular ribcage sloping upward toward shoulders
    chest_cubes.append(rot_cube(
        [-7.2 * mb, chest_y - 6.8, -14.8], [7.2 * mb, chest_y + 7.4, 0.8],
        "mantle_base", rotation=[-13.0 * bs, 0.0, 0.0], pivot=[0.0, chest_y + 0.4, -7.0]
    ))
    # Rounded upper shoulder dome (tapers inward cleanly in X so Front view arches naturally!)
    chest_cubes.append(rot_cube(
        [-6.6 * mb, chest_y + 4.8, -16.2], [6.6 * mb, chest_y + 11.4, -3.2],
        "mantle_hi", rotation=[-15.0 * bs, 0.0, 0.0], pivot=[0.0, chest_y + 8.1, -9.7]
    ))
    # Mid-mantle shingled fur jacket wrapping upper ribcage
    chest_cubes.append(rot_cube(
        [-8.6 * mb, chest_y - 2.2, -15.0], [8.6 * mb, chest_y + 7.6, -4.4],
        "mantle_mid", rotation=[-11.0 * bs, 0.0, 0.0], pivot=[0.0, chest_y + 2.7, -9.7]
    ))
    # Broad shaggy shoulder cape drapes — pitched INWARD at top (-rz tilts +Y inward) & flared down over arms!
    _box_sym(chest_cubes, 6.4 * mb, 10.6 * mb, chest_y - 5.4, chest_y + 5.8, -15.4, -6.2, "mantle_hi",
             rot_deg=[-10.0, -8.0, -14.0], piv=[8.5 * mb, chest_y + 0.2, -10.8])
    # Secondary cascading flank cape overlapping behind shoulder
    _box_sym(chest_cubes, 5.4 * mb, 9.0 * mb, chest_y - 5.4, chest_y + 4.8, -7.6, -0.4, "mantle_mid",
             rot_deg=[-12.0, -10.0, -10.0], piv=[7.2 * mb, chest_y - 0.3, -4.0])
    # Sculpted shaggy chest ruff tucked cleanly between upper arms (leaves smooth inverted-U arch open!)
    chest_cubes.append(rot_cube(
        [-5.2 * mb, chest_y - 7.4, -15.8], [5.2 * mb, chest_y + 2.8, -10.0],
        "mantle_hi", rotation=[14.0, 0.0, 0.0], pivot=[0.0, chest_y - 2.4, -13.0]
    ))
    # Lower sternum taper into waist
    chest_cubes.append(rot_cube(
        [-5.4, chest_y - 7.6, -12.4], [5.4, chest_y - 3.8, -1.6],
        "coat_dark", rotation=[-12.0, 0.0, 0.0], pivot=[0.0, chest_y - 5.7, -7.0]
    ))

    bones.append({"name": "chest", "parent": "waist", "pivot": chest_piv, "cubes": chest_cubes})

    # -----------------------------------------------------------------------
    # 4. NECK (Thick high rounded shaggy hood bridging shoulders to head crown)
    # -----------------------------------------------------------------------
    neck_piv = [0.0, neck_y, -13.6]
    neck_cubes = []
    neck_cubes.append(rot_cube(
        [-6.8 * mb, neck_y - 4.8, -20.2], [6.8 * mb, neck_y + 7.4, -12.2],
        "mantle_hi", rotation=[-12.0, 0.0, 0.0], pivot=[0.0, neck_y + 1.3, -16.2]
    ))
    _box_sym(neck_cubes, 5.2 * mb, 8.8 * mb, neck_y - 6.0, neck_y + 4.8, -19.8, -12.8, "mantle_mid",
             rot_deg=[-8.0, -12.0, -10.0], piv=[7.0 * mb, neck_y - 0.6, -16.3])
    # High rounded nape crest peak (connects smoothly to head crown at ~39.2 px!)
    neck_cubes.append(rot_cube(
        [-5.0 * mb, neck_y + 5.6, -20.0], [5.0 * mb, neck_y + 9.0, -12.4],
        "mantle_hi", rotation=[-10.0, 0.0, 0.0], pivot=[0.0, neck_y + 7.3, -16.2]
    ))

    bones.append({"name": "neck", "parent": "chest", "pivot": neck_piv, "cubes": neck_cubes})

    # -----------------------------------------------------------------------
    # 5. HEAD & DOG-LIKE MUZZLE (High rounded crown, heavy brow shelf, amber eyes)
    # -----------------------------------------------------------------------
    head_piv = [0.0, head_y, -18.4]
    head_cubes = []

    # Shaggy cranium core
    head_cubes.append(cube([-6.2 * mb, head_y - 4.0, -24.8], [6.2 * mb, head_y + 5.6, -16.8], "mantle_hi"))
    # High rounded shaggy crown cap (domed center -> ~39.3 px crest!)
    head_cubes.append(rot_cube(
        [-4.8 * mb, head_y + 4.8, -24.0], [4.8 * mb, head_y + 7.8, -17.2],
        "mantle_hi", rotation=[-6.0, 0.0, 0.0], pivot=[0.0, head_y + 6.3, -20.6]
    ))
    # Heavy overhanging shaggy brow ridge / supraorbital shelf (lifted cleanly over amber eyes!)
    head_cubes.append(rot_cube(
        [-5.4 * mb, head_y + 2.3, -26.8], [5.4 * mb, head_y + 5.5, -22.2],
        "mantle_hi", rotation=[-6.0, 0.0, 0.0], pivot=[0.0, head_y + 3.9, -24.5]
    ))
    # Shaggy sideburn / cheek ruff curtains framing the dark face (tapered inward at temples!)
    _box_sym(head_cubes, 4.2 * mb, 8.6 * mb, head_y - 7.4, head_y + 4.4, -24.4, -17.4, "mantle_mid",
             rot_deg=[-4.0, -10.0, -10.0], piv=[6.4 * mb, head_y - 1.5, -20.9])
    _box_sym(head_cubes, 3.4 * mb, 6.8 * mb, head_y - 8.2, head_y - 2.6, -25.0, -19.6, "mantle_hi",
             rot_deg=[-4.0, -14.0, -6.0], piv=[5.1 * mb, head_y - 5.4, -22.3])

    # Dark recessed orbital socket mask under brow shelf
    head_cubes.append(cube([-4.5, head_y - 1.0, -26.1], [4.5, head_y + 2.4, -22.8], "dark_skin"))
    # Deep-set warm amber eye blocks (clearly readable from Front and 3/4 under brow shadow!)
    _box_sym(head_cubes, 1.30, 3.70, head_y + 0.15, head_y + 1.95, -26.35, -24.8, "eye_amber")
    # Dark inner bridge between eyes
    head_cubes.append(cube([-1.35, head_y - 0.1, -26.45], [1.35, head_y + 2.1, -24.9], "dark_skin"))

    # Long, steeply pitched dark dog-like UPPER MUZZLE (+mp tilts -Z downward!)
    m_len = 8.0 * ml
    m_piv = [0.0, head_y - 0.8, -24.4]
    head_cubes.append(rot_cube(
        [-3.30, m_piv[1] - 2.8, m_piv[2] - m_len], [3.30, m_piv[1] + 1.6, m_piv[2] + 1.0],
        "muzzle", rotation=[mp, 0.0, 0.0], pivot=m_piv
    ))
    # Raised dorsal maxillary nasal bridge ridge
    head_cubes.append(rot_cube(
        [-2.10, m_piv[1] + 0.7, m_piv[2] - m_len - 0.2], [2.10, m_piv[1] + 2.3, m_piv[2] + 0.8],
        "muzzle_bridge", rotation=[mp, 0.0, 0.0], pivot=m_piv
    ))
    # Squared-off dark snout tip / nostril pad
    head_cubes.append(rot_cube(
        [-2.70, m_piv[1] - 2.6, m_piv[2] - m_len - 1.0], [2.70, m_piv[1] + 1.4, m_piv[2] - m_len + 0.8],
        "dark_skin", rotation=[mp, 0.0, 0.0], pivot=m_piv
    ))
    # Subtle dark rounded primate ears partially tucked into shaggy cheek ruff
    _box_sym(head_cubes, 6.0 * mb, 7.8 * mb, head_y + 0.2, head_y + 3.4, -21.6, -19.6, "dark_skin",
             rot_deg=[0.0, 18.0, 0.0], piv=[6.9 * mb, head_y + 1.8, -20.6])

    bones.append({"name": "head", "parent": "neck", "pivot": head_piv, "cubes": head_cubes})

    # -----------------------------------------------------------------------
    # 6. ARTICULATED LOWER JAW (Flush at rest, ready for 60 deg Threat Yawn!)
    # -----------------------------------------------------------------------
    jaw_piv = [0.0, head_y - 3.2, -23.4]
    jaw_cubes = [
        rot_cube(
            [-2.60, jaw_piv[1] - 2.1, jaw_piv[2] - m_len * 0.88],
            [ 2.60, jaw_piv[1] + 0.3, jaw_piv[2] + 1.4],
            "dark_skin", rotation=[mp * 0.94, 0.0, 0.0], pivot=jaw_piv
        ),
        rot_cube(
            [-2.85, jaw_piv[1] - 2.7, jaw_piv[2] - 3.4],
            [ 2.85, jaw_piv[1] - 0.9, jaw_piv[2] + 1.0],
            "coat_dark", rotation=[mp * 0.65, 0.0, 0.0], pivot=jaw_piv
        ),
    ]
    bones.append({"name": "jaw", "parent": "head", "pivot": jaw_piv, "cubes": jaw_cubes})

    # -----------------------------------------------------------------------
    # 7. SIGNATURE THICK CONTINUOUS 5-BONE "BROKEN-STICK" BABOON TAIL
    #    Rises steeply from rump, arches boldly over back, drops straight down!
    # -----------------------------------------------------------------------
    tail_pts = [
        [0.0, hip_y + 5.0,            14.8],
        [0.0, hip_y + 11.4 * ta,      16.2 + 0.4 * ta],
        [0.0, hip_y + 14.8 * ta,      20.6 + 0.8 * ta],
        [0.0, hip_y + 13.0 * ta,      24.8 + 1.2 * ta],
        [0.0, hip_y +  6.0 * ta,      26.0 + 1.4 * ta],
        [0.0, hip_y -  2.4 * ta,      25.6 + 1.2 * ta],
    ]
    tail_r = [2.25, 2.05, 1.90, 1.75, 1.60, 1.42]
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
        bones.append({
            "name": f"tail_{i + 1}",
            "parent": "hips" if i == 0 else f"tail_{i}",
            "pivot": p0,
            "cubes": tcubes,
        })

    # -----------------------------------------------------------------------
    # 8. FRONT ARMS (Strong, thick, bold slightly forward-slanted primate columns!)
    # -----------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        sh_p = [s * 7.6,  24.6 * ll + (bs - 1.0) * 2.0, -11.4]
        el_p = [s * 7.4,  13.8 * ll,                    -12.4]
        wr_p = [s * 7.0,   2.6,                         -14.6]

        # Upper arm (thick shaggy primate humerus sleeve)
        ua_cubes = []
        _seg_limb(ua_cubes, sh_p, el_p, 3.35 * mb, 3.75 * mb, 2.85, 3.15, "mantle_mid", steps=2, pad_start=1.6, pad_end=1.0)
        # Shaggy outer upper-arm mantle cape flare (tapered inward at top!)
        ua_cubes.append(rot_cube(
            [min(s * 6.8, s * 10.8 * mb), el_p[1] + 0.6, sh_p[2] - 3.8],
            [max(s * 6.8, s * 10.8 * mb), sh_p[1] + 2.0, sh_p[2] + 3.4],
            "mantle_hi", rotation=[6.0, 0.0, s * -8.0], pivot=[s * 8.8, 0.5 * (sh_p[1] + el_p[1]) + 1.0, sh_p[2]]
        ))
        bones.append({"name": f"arm_{side}_upper", "parent": "chest", "pivot": sh_p, "cubes": ua_cubes})

        # Forearm (strong bold primate column down to wrist)
        fa_cubes = []
        _seg_limb(fa_cubes, el_p, wr_p, 2.80, 3.00, 2.25, 2.40, "limb_lower", steps=2, pad_start=1.0, pad_end=0.8)
        # Shaggy outer-rear forearm tuft fringe
        fa_cubes.append(rot_cube(
            [el_p[0] - 2.35, wr_p[1] + 3.0, el_p[2] + 0.4],
            [el_p[0] + 2.35, el_p[1] + 1.2, el_p[2] + 3.1],
            "coat_mid", rotation=[-10.0, 0.0, 0.0], pivot=[el_p[0], 0.5 * (el_p[1] + wr_p[1]) + 1.6, el_p[2] + 1.7]
        ))
        bones.append({"name": f"arm_{side}_fore", "parent": f"arm_{side}_upper", "pivot": el_p, "cubes": fa_cubes})

        # Grasping Dark Hand (grounded strictly at y = 0.000, zero face clashes!)
        hd_cubes = [
            cube([wr_p[0] - 2.40, 0.0, wr_p[2] - 2.4], [wr_p[0] + 2.40, 2.80, wr_p[2] + 1.8], "dark_skin"),
            cube([wr_p[0] - 2.50, 0.0, wr_p[2] - 5.5], [wr_p[0] + 2.50, 1.90, wr_p[2] - 2.42], "dark_skin"),
            rot_cube(
                [min(wr_p[0] - s * 2.48, wr_p[0] - s * 4.00), 0.02, wr_p[2] - 3.7],
                [max(wr_p[0] - s * 2.48, wr_p[0] - s * 4.00), 1.55, wr_p[2] - 1.2],
                "dark_skin", rotation=[0.0, s * 24.0, 0.0],
                pivot=[wr_p[0] - s * 2.50, 0.78, wr_p[2] - 1.8]
            ),
        ]
        bones.append({"name": f"arm_{side}_hand", "parent": f"arm_{side}_fore", "pivot": wr_p, "cubes": hd_cubes})

    # -----------------------------------------------------------------------
    # 9. HIND LEGS (Muscular forward-angled thigh + bold sweeping athletic shin!)
    # -----------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        hp_p = [s * 5.8,  22.2 * ll,  12.2]
        kn_p = [s * 6.2,  12.4 * ll,  11.2]
        an_p = [s * 6.2,   2.6,       18.6]

        # Muscular thigh
        th_cubes = []
        _seg_limb(th_cubes, hp_p, kn_p, 3.25, 4.45, 2.75, 3.45, "coat_rear", steps=2, pad_start=1.6, pad_end=1.0)
        # Outer muscular haunch cap (Back width ~19.8 px matching ref!)
        th_cubes.append(rot_cube(
            [min(s * 5.2, s * 9.0), kn_p[1] + 1.2, hp_p[2] - 4.2],
            [max(s * 5.2, s * 9.0), hp_p[1] + 3.0, hp_p[2] + 3.8],
            "coat_rear", rotation=[-8.0, 0.0, s * 4.0], pivot=[s * 7.1, 0.5 * (hp_p[1] + kn_p[1]) + 1.6, hp_p[2] - 0.2]
        ))
        bones.append({"name": f"leg_{side}_thigh", "parent": "hips", "pivot": hp_p, "cubes": th_cubes})

        # Bold athletic shin sweeping back to grounded ankle
        shn_cubes = []
        _seg_limb(shn_cubes, kn_p, an_p, 2.60, 3.00, 2.15, 2.40, "limb_lower", steps=2, pad_start=1.0, pad_end=0.8)
        bones.append({"name": f"leg_{side}_shin", "parent": f"leg_{side}_thigh", "pivot": kn_p, "cubes": shn_cubes})

        # Grasping Dark Hind Foot (grounded strictly at y = 0.000, zero face clashes!)
        ft_cubes = [
            cube([an_p[0] - 2.30, 0.0, an_p[2] - 3.3], [an_p[0] + 2.30, 2.70, an_p[2] + 1.8], "dark_skin"),
            cube([an_p[0] - 2.40, 0.0, an_p[2] - 6.2], [an_p[0] + 2.40, 1.80, an_p[2] - 3.32], "dark_skin"),
            rot_cube(
                [min(an_p[0] - s * 2.38, an_p[0] - s * 3.80), 0.02, an_p[2] - 4.3],
                [max(an_p[0] - s * 2.38, an_p[0] - s * 3.80), 1.48, an_p[2] - 1.8],
                "dark_skin", rotation=[0.0, s * 26.0, 0.0],
                pivot=[an_p[0] - s * 2.40, 0.72, an_p[2] - 2.4]
            ),
        ]
        bones.append({"name": f"leg_{side}_foot", "parent": f"leg_{side}_shin", "pivot": an_p, "cubes": ft_cubes})

    return bones


# ---------------------------------------------------------------------------
# Stage 2 Plain Studio Clay Palette (Color-Coded Anatomical Regions)
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "mantle_hi":     (178, 152, 118),  # warm grizzled sand clay (shaggy shoulder & head cape)
    "mantle_mid":    (150, 122,  92),  # earthy olive-brown clay
    "mantle_base":   (132, 105,  78),  # deeper shoulder under-mass
    "coat_upper":    (156, 128,  96),  # sloping back fur
    "coat_mid":      (134, 108,  80),  # torso/waist fur
    "coat_rear":     (122,  98,  74),  # lean hindquarters
    "coat_dark":     ( 96,  78,  64),  # underside / beard / tail tip
    "tail_fur":      (126, 102,  78),  # broken-stick tail
    "limb_lower":    (106,  88,  76),  # dusty slate-brown forearms & shins
    "muzzle":        ( 86,  72,  66),  # dark dog-like snout
    "muzzle_bridge": (102,  86,  78),  # maxillary nasal bridge highlight
    "dark_skin":     ( 66,  55,  53),  # hands, feet, nose tip, brow shadow, ears
    "callosity":     (168, 112, 118),  # dusty rose ischial callosity pads
    "callosity_hi":  (186, 128, 132),  # lighter rose cushion center
    "eye_amber":     (202, 128,  44),  # warm glowing amber eyes
}

FACE_SHADE = {
    "up": 1.08, "down": 0.78, "north": 0.98, "south": 0.90, "east": 0.94, "west": 0.94,
}


def paint_baboon_plain(box, face, x, y, z):
    part = box.get("_part", "coat_mid")
    base = PLAIN_COLORS.get(part, (134, 108, 80))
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


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_baboon)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w_px, h_px, l_px = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    print(f"Chacma Baboon — Stage 2 v3 ({WORKSHOP_LOOK}):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes}, Face clashes: {len(clashes)}")
    if clashes:
        for cl in clashes[:12]:
            print("  CLASH:", cl)
    print(f"  Bounds (model px): X=[{mn[0]:.2f}, {mx[0]:.2f}] W={w_px:.2f}px ({w_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Y=[{mn[1]:.2f}, {mx[1]:.2f}] H={h_px:.2f}px ({h_px * MODEL_SCALE / 16:.3f}b)")
    print(f"                     Z=[{mn[2]:.2f}, {mx[2]:.2f}] L={l_px:.2f}px ({l_px * MODEL_SCALE / 16:.3f}b)")
    print(f"  Side W/H ratio: {l_px / h_px:.3f} (ref 1.538)  |  Front W/H: {w_px / h_px:.3f} (ref 0.636)")
    print("  Hands & feet min-Y:", {k: v for k, v in bmin.items() if "hand" in k or "foot" in k})
    print("  Torso belly min-Y: ", {k: bmin[k] for k in ("hips", "waist", "chest") if k in bmin})


if __name__ == "__main__":
    main()
