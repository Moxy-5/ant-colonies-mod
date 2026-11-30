"""Stage 1 — African Rock Python Snake Eye Lab (tools/python_eye_lab.py).

Builds a sculpted test African Rock Python (Python sebae) head + pinched neck stub with
three distinct lidless reptilian eye constructions (A, B, C), all using real model_parts.py
paint_faces() textures with per-cube high-res eye texels (_texels) and live dilating/tracking
vertical cat-slit pupil bones.

Run:
    python tools/python_eye_lab.py
"""
import base64
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (
    cube, rot_cube, paint_faces, png, face_clashes, mix, shade, smooth,
    world_point, euler, mat_vec,
)

# ---------------------------------------------------------------------------
# Palette (sampled & tuned from references/inspiration/african_rock_python.png)
# ---------------------------------------------------------------------------
COL_DARK_CROWN  = (46, 33, 22)    # deep espresso-chocolate spearhead crown & eye stripe
COL_DARK_EDGE   = (30, 21, 14)    # deepest blotch border / orbital shadow
COL_MID_BROWN   = (92, 65, 38)    # warm umber mid-scale tone
COL_GOLD_STRIPE = (196, 146, 72)  # warm golden-ochre supraorbital & saddle outline
COL_GOLD_LIGHT  = (218, 174, 98)  # highlight brow / snout ridge
COL_CREAM_LIP   = (219, 203, 172) # warm ivory labial lip & chin scales
COL_CREAM_SHADE = (182, 162, 128) # shaded throat / jaw crease
COL_NOSTRIL     = (22, 16, 12)    # recessed dark nostril pit
COL_MOUTH_PINK  = (176, 98, 96)   # dusty-pink python palate & gums
COL_MOUTH_DEEP  = (124, 58, 62)   # deep throat interior
COL_TONGUE      = (194, 88, 92)   # forked dusty-rose python tongue
COL_TOOTH       = (238, 232, 218) # recurved ivory python teeth

# Eye palette (vivid golden-amber python iris)
COL_EYE_SOCKET  = (24, 17, 12)    # deep shadowed orbital cup
COL_EYE_BEZEL   = (42, 30, 19)    # circumocular scale bezel
COL_EYE_LIMBAL  = (52, 32, 10)    # dark bronze-umber limbal rim
COL_EYE_AMBER   = (198, 134, 24)  # rich amber outer iris
COL_EYE_GOLD    = (244, 194, 58)  # luminous honey-gold mid iris
COL_EYE_CORE    = (254, 226, 114) # bright inner golden highlight
COL_EYE_GLINT   = (255, 252, 236) # crisp wet-spectacle catchlight
COL_PUPIL       = (12, 10, 10)    # jet-black vertical cat-slit pupil


def _hash(x, y, z):
    v = math.sin(x * 12.9898 + y * 78.233 + z * 37.719) * 43758.5453
    return v - math.floor(v)


def _scale_tile(px, py, pz, scale=0.85):
    """Subtle Minecraft-crisp hexagonal/blocky reptile scale variation."""
    ix = math.floor(px / scale)
    iy = math.floor(py / scale)
    iz = math.floor(pz / scale)
    return (_hash(ix, iy, iz) - 0.5) * 0.14


# ---------------------------------------------------------------------------
# Three Distinct Sculpted Lidless Snake Eye Builders (A / B / C)
# ---------------------------------------------------------------------------
# Socket center inside the carved orbital alcove on the test python head:
#   head pivot = [0.0, 2.50, 1.80]
#   socket center = (s * 2.86, 3.08, -3.45)
EYE_POS = (2.86, 3.08, -3.45)


def build_snake_eye_A(s, side, parent="head"):
    """Design A — Sculpted Convex Orb (3-Tier Terraced Glass Dome + Shadowed Cup).
    Closest match to the hero & Head Detail renders: a true 3-tier bulging convex golden
    orb nestled inside a deep dark orbital socket under a stepped golden brow shelf, with
    a 3-segment curved vertical slit pupil that hugs the convex dome cleanly."""
    ex, ey, ez = s * EYE_POS[0], EYE_POS[1], EYE_POS[2]
    ry, rz = 0.80, 0.90
    yaw = s * 11.0  # slight forward binocular cant

    # 1. Sleek flush overhanging golden-tan supraocular brow shelf (integrates seamlessly into snout ridge!)
    bx0, bx1 = sorted((ex - s * 0.56, ex + s * 0.58))
    ax0, ax1 = sorted((ex - s * 0.64, ex + s * 0.26))
    brow_cubes = [
        cube([bx0, ey + ry * 0.88, ez - rz * 1.24],
             [bx1, ey + ry * 1.44, ez + rz * 1.20], "brow_gold"),
        # Smooth tapered front brow transition tucked cleanly into the snout ridge (zero sticking-out corner!)
        cube([ax0, ey + ry * 0.80, ez - rz * 1.72],
             [ax1, ey + ry * 1.32, ez - rz * 1.12], "brow_gold"),
    ]

    # 2. Recessed dark orbital cup + 3-tier convex golden glass dome
    eye_cubes = []
    meta = {"_eye_center": (ex, ey, ez), "_eye_r": (ry, rz), "_eye_side": s, "_eye_style": "A"}

    # Shadowed dark orbital cup lining the carved socket
    sx0, sx1 = sorted((ex - s * 0.44, ex + s * 0.06))
    eye_cubes.append(cube([sx0, ey - ry * 1.08, ez - rz * 1.14],
                          [sx1, ey + ry * 1.04, ez + rz * 1.14], "eye_socket"))
    # Preocular & postocular dark scale corner hoods framing the round orb (stepped +0.02 past tier 1)
    cx0, cx1 = sorted((ex - s * 0.22, ex + s * 0.24))
    eye_cubes.append(cube([cx0, ey - ry * 0.88, ez - rz * 1.20],
                          [cx1, ey + ry * 0.84, ez - rz * 0.84], "eye_bezel"))
    eye_cubes.append(cube([cx0, ey - ry * 0.88, ez + rz * 0.84],
                          [cx1, ey + ry * 0.84, ez + rz * 1.20], "eye_bezel"))

    # Tier 1: Outer limbal dome (dark rim -> deep amber)
    t1x0, t1x1 = sorted((ex - s * 0.14, ex + s * 0.21))
    c1 = cube([t1x0, ey - ry * 0.96, ez - rz * 0.94],
              [t1x1, ey + ry * 0.96, ez + rz * 0.94], "eye_iris")
    c1.update(meta, _texels=8.0, _tier=1)
    eye_cubes.append(c1)

    # Tier 2: Mid convex golden-amber iris dome (bulges out +0.15 px)
    t2x0, t2x1 = sorted((ex + s * 0.04, ex + s * 0.36))
    c2 = cube([t2x0, ey - ry * 0.80, ez - rz * 0.78],
              [t2x1, ey + ry * 0.80, ez + rz * 0.78], "eye_iris")
    c2.update(meta, _texels=9.0, _tier=2)
    eye_cubes.append(c2)

    # Tier 3: Front convex cornea apex (bulges out another +0.10 px, bright gold + crisp catchlight!)
    t3x0, t3x1 = sorted((ex + s * 0.22, ex + s * 0.46))
    c3 = cube([t3x0, ey - ry * 0.58, ez - rz * 0.54],
              [t3x1, ey + ry * 0.58, ez + rz * 0.54], "eye_iris")
    c3.update(meta, _texels=10.0, _tier=3)
    eye_cubes.append(c3)

    # 3. 3-Segment Curved Vertical Cat-Slit Pupil (hugs all 3 convex dome tiers with zero coplanar overlap!)
    pup_cubes = []
    # Central core slit hugging Tier 3 apex
    pc0, pc1 = sorted((ex + s * 0.43, ex + s * 0.51))
    pup_cubes.append(cube([pc0, ey - ry * 0.54, ez - 0.14],
                          [pc1, ey + ry * 0.54, ez + 0.14], "pupil"))
    # Upper & lower tapered spindle tips hugging Tier 2 shoulder (clears Tier 2 edge by 0.03 px!)
    pt0, pt1 = sorted((ex + s * 0.33, ex + s * 0.42))
    pup_cubes.append(cube([pt0, ey + ry * 0.51, ez - 0.09],
                          [pt1, ey + ry * 0.77, ez + 0.09], "pupil"))
    pup_cubes.append(cube([pt0, ey - ry * 0.77, ez - 0.09],
                          [pt1, ey - ry * 0.51, ez + 0.09], "pupil"))

    return [
        {"name": f"brow_{side}", "parent": parent,
         "pivot": [ex, ey + ry * 1.12, ez], "rotation": [4.0, round(s * 8.0, 3), round(s * -8.0, 3)],
         "cubes": brow_cubes},
        {"name": f"eye_{side}", "parent": parent,
         "pivot": [ex, ey, ez], "rotation": [0.0, round(yaw, 3), 0.0],
         "cubes": eye_cubes},
        {"name": f"pupil_{side}", "parent": f"eye_{side}",
         "pivot": [ex + s * 0.46, ey, ez], "rotation": [0.0, 0.0, 0.0],
         "cubes": pup_cubes},
    ]


def build_snake_eye_B(s, side, parent="head"):
    """Design B — Beveled Jewel Socket (Octagonal Circumocular Bezel + Deep Parallax Iris + 3D Glint).
    Angled circumocular scale ring framing an almond-round recessed fiery-amber core with a
    separate forward specular catchlight glint for genuine optical parallax when orbiting."""
    ex, ey, ez = s * (EYE_POS[0] + 0.04), EYE_POS[1], EYE_POS[2] - 0.06
    ry, rz = 0.82, 0.94
    yaw = s * 16.0  # stronger forward binocular hunter gaze

    # 1. Sleeker, sharper angled supraocular brow ridge (tucked seamlessly into snout ridge!)
    bx0, bx1 = sorted((ex - s * 0.54, ex + s * 0.54))
    ax0, ax1 = sorted((ex - s * 0.62, ex + s * 0.22))
    brow_cubes = [
        cube([bx0, ey + ry * 0.86, ez - rz * 1.26],
             [bx1, ey + ry * 1.38, ez + rz * 1.18], "brow_gold"),
        cube([ax0, ey + ry * 0.76, ez - rz * 1.72],
             [ax1, ey + ry * 1.26, ez - rz * 1.14], "brow_gold"),
    ]

    # 2. Recessed fiery-gold iris core + 8-piece angled circumocular scale bezel + 3D parallax glint
    eye_cubes = []
    meta = {"_eye_center": (ex, ey, ez), "_eye_r": (ry, rz), "_eye_side": s, "_eye_style": "B"}

    # Recessed luminous golden-amber iris plane (high-res radial gradient)
    ix0, ix1 = sorted((ex - s * 0.34, ex + s * 0.16))
    c_iris = cube([ix0, ey - ry * 0.96, ez - rz * 0.96],
                  [ix1, ey + ry * 0.96, ez + rz * 0.96], "eye_iris")
    c_iris.update(meta, _texels=10.0, _tier=2)
    eye_cubes.append(c_iris)

    # Subtle curved inner highlight lens layer
    lx0, lx1 = sorted((ex + s * 0.12, ex + s * 0.24))
    c_lens = cube([lx0, ey - ry * 0.72, ez - rz * 0.68],
                  [lx1, ey + ry * 0.72, ez + rz * 0.68], "eye_iris")
    c_lens.update(meta, _texels=10.0, _tier=3)
    eye_cubes.append(c_lens)

    # Octagonal dark circumocular scale bezel (staggered 0.02 px in X for zero Z-fighting!)
    rx0, rx1 = sorted((ex - s * 0.12, ex + s * 0.38))
    ux0, ux1 = sorted((ex - s * 0.10, ex + s * 0.40))
    # Front & rear canthus scales
    eye_cubes.append(cube([rx0, ey - ry * 0.84, ez - rz * 1.20],
                          [rx1, ey + ry * 0.84, ez - rz * 0.78], "eye_bezel"))
    eye_cubes.append(cube([rx0, ey - ry * 0.84, ez + rz * 0.78],
                          [rx1, ey + ry * 0.84, ez + rz * 1.20], "eye_bezel"))
    # Upper & lower slim rim scales (stepped +0.02 out cleanly)
    eye_cubes.append(cube([ux0, ey + ry * 0.78, ez - rz * 0.98],
                          [ux1, ey + ry * 1.12, ez + rz * 0.98], "eye_bezel"))
    eye_cubes.append(cube([ux0, ey - ry * 1.12, ez - rz * 0.98],
                          [ux1, ey - ry * 0.78, ez + rz * 0.98], "eye_bezel"))
    # 4 diagonal corner scale bevels cropping the corners cleanly into an octagon!
    bx_d0, bx_d1 = sorted((ex - s * 0.14, ex + s * 0.36))
    for sy in (-1, 1):
        for sz in (-1, 1):
            cy = ey + sy * ry * 0.74
            cz = ez + sz * rz * 0.74
            eye_cubes.append(rot_cube(
                [bx_d0, cy - ry * 0.26, cz - rz * 0.30],
                [bx_d1, cy + ry * 0.26, cz + rz * 0.30],
                "eye_bezel", rotation=[sy * sz * 40.0, 0.0, 0.0],
                pivot=[ex, cy, cz],
            ))

    # Separate outer 3D specular catchlight glint sitting over upper-front golden iris (clears the black slit!)
    gx0, gx1 = sorted((ex + s * 0.37, ex + s * 0.44))
    eye_cubes.append(cube([gx0, ey + ry * 0.20, ez - rz * 0.56],
                          [gx1, ey + ry * 0.46, ez - rz * 0.30], "eye_glint"))

    # 3. Razor-sharp tapered diamond/spindle vertical slit pupil sitting behind the outer glint!
    pup_cubes = []
    px0, px1 = sorted((ex + s * 0.24, ex + s * 0.32))
    pxt0, pxt1 = sorted((ex + s * 0.22, ex + s * 0.30))
    # Core spindle
    pup_cubes.append(cube([px0, ey - ry * 0.46, ez - 0.14],
                          [px1, ey + ry * 0.46, ez + 0.14], "pupil"))
    # Upper & lower razor points (offset 0.02 px in X so zero coplanar faces!)
    pup_cubes.append(cube([pxt0, ey + ry * 0.44, ez - 0.08],
                          [pxt1, ey + ry * 0.78, ez + 0.08], "pupil"))
    pup_cubes.append(cube([pxt0, ey - ry * 0.78, ez - 0.08],
                          [pxt1, ey - ry * 0.44, ez + 0.08], "pupil"))

    return [
        {"name": f"brow_{side}", "parent": parent,
         "pivot": [ex, ey + ry * 1.12, ez], "rotation": [7.0, round(s * 12.0, 3), round(s * -11.0, 3)],
         "cubes": brow_cubes},
        {"name": f"eye_{side}", "parent": parent,
         "pivot": [ex, ey, ez], "rotation": [0.0, round(yaw, 3), 0.0],
         "cubes": eye_cubes},
        {"name": f"pupil_{side}", "parent": f"eye_{side}",
         "pivot": [ex + s * 0.28, ey, ez], "rotation": [0.0, 0.0, 0.0],
         "cubes": pup_cubes},
    ]


def build_snake_eye_C(s, side, parent="head"):
    """Design C — Crisp Voxel Classic (Low-Box Authentic Minecraft Orb + Pixel-Art Iris Stamp).
    Tightest box count (only 6 boxes/eye!), clean stepped Minecraft voxel silhouette aligned
    with the snout blocks, and a bold custom 10x10 pixel-art reptile iris stamp that reads
    cleanly both up close and from 10 blocks away."""
    ex, ey, ez = s * EYE_POS[0], EYE_POS[1], EYE_POS[2]
    ry, rz = 0.78, 0.88
    yaw = s * 8.0

    # 1. Clean 2-piece stepped Minecraft supraocular brow ridge
    bx0, bx1 = sorted((ex - s * 0.50, ex + s * 0.58))
    brow_cubes = [
        cube([bx0, ey + ry * 0.90, ez - rz * 1.32],
             [bx1, ey + ry * 1.44, ez + rz * 1.24], "brow_gold"),
    ]

    # 2. Clean 2-tier chunky voxel orb (dark socket rim + protruding high-res pixel-art iris block!)
    eye_cubes = []
    meta = {"_eye_center": (ex, ey, ez), "_eye_r": (ry, rz), "_eye_side": s, "_eye_style": "C"}

    # Dark orbital base rim
    sx0, sx1 = sorted((ex - s * 0.36, ex + s * 0.14))
    eye_cubes.append(cube([sx0, ey - ry * 1.06, ez - rz * 1.08],
                          [sx1, ey + ry * 1.02, ez + rz * 1.08], "eye_socket"))

    # Protruding chunky golden iris orb (painted with crisp 10x10 reptile pixel-art stamp!)
    ix0, ix1 = sorted((ex + s * 0.06, ex + s * 0.38))
    c_orb = cube([ix0, ey - ry * 0.90, ez - rz * 0.90],
                 [ix1, ey + ry * 0.90, ez + rz * 0.90], "eye_iris")
    c_orb.update(meta, _texels=7.0, _tier=3)
    eye_cubes.append(c_orb)

    # 3. Crisp 2-box stepped vertical slit pupil (zero coplanar faces!)
    pup_cubes = []
    px0, px1 = sorted((ex + s * 0.36, ex + s * 0.44))
    pxt0, pxt1 = sorted((ex + s * 0.34, ex + s * 0.42))
    pup_cubes.append(cube([px0, ey - ry * 0.58, ez - 0.14],
                          [px1, ey + ry * 0.58, ez + 0.14], "pupil"))
    pup_cubes.append(cube([pxt0, ey - ry * 0.82, ez - 0.08],
                          [pxt1, ey + ry * 0.82, ez + 0.08], "pupil"))

    return [
        {"name": f"brow_{side}", "parent": parent,
         "pivot": [ex, ey + ry * 1.12, ez], "rotation": [3.0, round(s * 6.0, 3), round(s * -6.0, 3)],
         "cubes": brow_cubes},
        {"name": f"eye_{side}", "parent": parent,
         "pivot": [ex, ey, ez], "rotation": [0.0, round(yaw, 3), 0.0],
         "cubes": eye_cubes},
        {"name": f"pupil_{side}", "parent": f"eye_{side}",
         "pivot": [ex + s * 0.40, ey, ez], "rotation": [0.0, 0.0, 0.0],
         "cubes": pup_cubes},
    ]


EYE_BUILDERS = {
    "A": ("Sculpted Convex Orb", "3-tier convex glass dome inside a deep dark orbital cup + curved 3-part slit pupil hugging the dome.", build_snake_eye_A),
    "B": ("Beveled Jewel Socket", "8-piece octagonal scale bezel framing a recessed fiery iris + outer 3D parallax catchlight glint.", build_snake_eye_B),
    "C": ("Crisp Voxel Classic", "Tight low-box Minecraft voxel orb + custom pixel-art reptile iris stamp that pops from any distance.", build_snake_eye_C),
}


# ---------------------------------------------------------------------------
# Sculpted Test African Rock Python Head + Pinched Neck Stub
# ---------------------------------------------------------------------------
def build_python_head_test(eye_style="A"):
    """Builds the sculpted Python sebae head, carved 3D orbital alcoves, wide-gape articulated jaw,
    recurved ivory teeth, 2-bone forked tongue, pinched neck stub, and the chosen Eye Lab variant."""
    bones = []
    bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # --- 1. Pinched muscular neck stub (shows iconic triangular python skull silhouette!) ---
    n2_cubes = [
        # Fore-body swell behind neck
        cube([-3.05, 0.45, 5.4], [3.05, 4.75, 10.2], "neck_skin"),
        cube([-2.45, 4.55, 5.5], [2.45, 5.20, 10.1], "neck_skin"),
        cube([-2.58, 0.15, 5.5], [2.58, 0.65, 10.1], "belly"),
    ]
    bones.append({"name": "neck_2", "parent": "root", "pivot": [0.0, 2.55, 5.8], "cubes": n2_cubes})

    n1_cubes = [
        # Pinched neck right behind broad jaw hinges
        cube([-2.52, 0.50, 1.3], [2.52, 4.45, 6.0], "neck_skin"),
        cube([-2.00, 4.25, 1.4], [2.00, 4.82, 5.9], "neck_skin"),
        cube([-2.10, 0.22, 1.4], [2.10, 0.68, 5.9], "belly"),
    ]
    bones.append({"name": "neck_1", "parent": "neck_2", "pivot": [0.0, 2.50, 1.8], "cubes": n1_cubes})

    # --- 2. Sculpted Lance-Shaped Python Skull with CARVED 3D Eye Alcoves ---
    head_cubes = []

    # 2a. Broad muscular rear skull & temples (z = -2.2 .. +2.1) — wide triangular python silhouette!
    head_cubes.append(cube([-3.70, 1.66, -2.20], [3.70, 4.18, 1.95], "head_skin"))
    head_cubes.append(cube([-2.95, 4.02, -2.15], [2.95, 4.66, 1.80], "head_crown"))
    # Tapered rear occipital fairing into neck
    head_cubes.append(cube([-3.10, 1.80, 1.65], [3.10, 4.22, 2.55], "head_skin"))
    # Sculpted bulging muscular jaw-adductor cheeks behind eyes
    for s in (1, -1):
        cx0, cx1 = sorted((s * 3.10, s * 3.92))
        head_cubes.append(rot_cube(
            [cx0, 1.72, -2.10], [cx1, 3.85, 1.55], "head_cheek",
            rotation=[0.0, s * 9.0, s * -6.0], pivot=[s * 3.50, 2.80, -0.30],
        ))

    # 2b. Mid-orbital skull bridge (z = -5.1 .. -2.0) — NARROWED CORE CARVING REAL 3D EYE ALCOVES!
    # Core between eyes is hw=2.56 so the sculpted 3D orbs at x=±2.86 sit recessed INSIDE the head!
    head_cubes.append(cube([-2.56, 2.02, -5.05], [2.56, 4.12, -1.92], "head_skin"))
    # Crown roof over orbital zone (bridges neatly between the two overhanging brow shelves)
    head_cubes.append(cube([-2.46, 3.96, -5.00], [2.46, 4.54, -1.98], "head_crown"))
    # Flared subocular upper lip / cheek ledge directly below each eye socket!
    for s in (1, -1):
        lx0, lx1 = sorted((s * 2.10, s * 3.28))
        head_cubes.append(rot_cube(
            [lx0, 1.66, -5.05], [lx1, 2.30, -1.95], "head_lip",
            rotation=[0.0, s * -8.0, 0.0], pivot=[s * 2.75, 1.98, -3.50],
        ))

    # 2c. Tapered blunt python snout (z = -8.45 .. -4.85)
    # Mid snout
    head_cubes.append(cube([-2.82, 1.69, -6.95], [2.82, 3.82, -4.76], "head_skin"))
    head_cubes.append(cube([-2.18, 3.66, -6.85], [2.18, 4.26, -4.82], "head_crown"))
    # Front blunt snout block
    head_cubes.append(cube([-2.38, 1.71, -8.30], [2.38, 3.48, -6.75], "head_skin"))
    head_cubes.append(cube([-1.78, 3.30, -8.15], [1.78, 3.92, -6.70], "head_crown"))
    # Rounded rostral nose tip (with slight central lower notch for forked tongue flick!)
    head_cubes.append(cube([-1.85, 1.98, -8.68], [1.85, 3.22, -8.18], "head_lip"))
    for s in (1, -1):
        nx0, nx1 = sorted((s * 0.44, s * 1.82))
        head_cubes.append(cube([nx0, 1.67, -8.64], [nx1, 2.04, -8.15], "head_lip"))

    # Recessed dark nostrils + dark loreal cheek grooves ahead of eye
    for s in (1, -1):
        nx0, nx1 = sorted((s * 1.78, s * 2.44))
        head_cubes.append(cube([nx0, 2.78, -7.88], [nx1, 3.24, -7.24], "nostril"))
        # Subtle heat-sensing labial pit dimples along the upper lip edge (iconic python detail!)
        for pz_pit in (-7.95, -7.15, -6.30):
            px0, px1 = sorted((s * 2.28 if pz_pit < -7.0 else s * 2.72,
                               s * 2.42 if pz_pit < -7.0 else s * 2.86))
            head_cubes.append(cube([px0, 1.74, pz_pit - 0.18], [px1, 2.02, pz_pit + 0.18], "nostril"))

    # 2d. Upper mouth interior (vaulted dusty-pink palate & recurved ivory python teeth — 100% hidden when closed!)
    head_cubes.append(cube([-1.95, 1.73, -7.95], [1.95, 2.12, -1.20], "mouth_pink"))
    head_cubes.append(cube([-2.20, 1.76, -2.80], [2.20, 2.80, 0.65], "mouth_deep"))
    # Recurved ivory upper python teeth (4 pairs along upper jaw — clearly visible on gape!)
    for tz, tw, tl in ((-7.55, 1.68, 0.72), (-6.35, 2.05, 0.62), (-5.05, 2.18, 0.52), (-3.85, 2.24, 0.44)):
        for s in (1, -1):
            tx0, tx1 = sorted((s * (tw - 0.24), s * tw))
            head_cubes.append(rot_cube(
                [tx0, 1.74 - tl, tz - 0.13], [tx1, 1.78, tz + 0.13], "tooth",
                rotation=[-14.0, 0.0, 0.0], pivot=[s * (tw - 0.12), 1.76, tz],
            ))

    bones.append({"name": "head", "parent": "neck_1", "pivot": [0.0, 2.50, 1.80], "cubes": head_cubes})

    # --- 3. Sculpted Lidless Snake Eyes (A, B, or C!) ---
    _, _, eye_fn = EYE_BUILDERS[eye_style]
    for s, side in ((1, "left"), (-1, "right")):
        bones.extend(eye_fn(s, side, parent="head"))

    # --- 4. Wide-Gape Articulated Lower Jaw + Teeth + Mouth Floor ---
    jaw_piv = [0.0, 1.56, 1.15]
    jaw_cubes = [
        # Rear broad mandible
        cube([-3.38, 0.42, -2.20], [3.38, 1.65, 1.70], "jaw_cream"),
        # Mid mandible tapering cleanly inside upper lip line
        cube([-2.72, 0.46, -5.20], [2.72, 1.63, -2.05], "jaw_cream"),
        # Front mandible & chin
        cube([-2.22, 0.52, -7.25], [2.22, 1.61, -5.05], "jaw_cream"),
        cube([-1.66, 0.60, -8.35], [1.66, 1.59, -7.10], "jaw_cream"),
        # Rounded cream chin underside
        cube([-2.55, 0.26, -4.60], [2.55, 0.54, 1.25], "belly"),
        cube([-1.75, 0.36, -7.50], [1.75, 0.62, -4.50], "belly"),
        # Fleshy dusty-pink inner mouth floor & jaw hinge membrane
        cube([-1.78, 1.42, -7.85], [1.78, 1.69, -1.00], "mouth_pink"),
        # Lower recurved ivory teeth (nest inside upper palate when closed!)
    ]
    for tz, tw, tl in ((-7.25, 1.38, 0.52), (-5.85, 1.78, 0.46), (-4.45, 1.96, 0.40)):
        for s in (1, -1):
            tx0, tx1 = sorted((s * (tw - 0.20), s * tw))
            jaw_cubes.append(rot_cube(
                [tx0, 1.60, tz - 0.11], [tx1, 1.64 + tl, tz + 0.11], "tooth",
                rotation=[14.0, 0.0, 0.0], pivot=[s * (tw - 0.10), 1.62, tz],
            ))
    bones.append({"name": "jaw", "parent": "head", "pivot": jaw_piv, "cubes": jaw_cubes})

    # --- 5. 2-Bone Forked Dusty-Rose Python Tongue (tucks cleanly inside mouth, flicks through rostral notch!) ---
    tb_piv = [0.0, 1.74, -4.80]
    tb_cubes = [
        cube([-0.26, 1.66, -8.25], [0.26, 1.90, -4.75], "tongue"),
    ]
    bones.append({"name": "tongue_base", "parent": "jaw", "pivot": tb_piv, "cubes": tb_cubes})

    tf_piv = [0.0, 1.76, -8.20]
    tf_cubes = [
        cube([-0.20, 1.68, -9.55], [0.20, 1.88, -8.15], "tongue"),
        # Forked tines!
        rot_cube([0.02, 1.69, -11.05], [0.28, 1.86, -9.45], "tongue",
                 rotation=[0.0, 22.0, 0.0], pivot=[0.10, 1.77, -9.48]),
        rot_cube([-0.28, 1.69, -11.05], [-0.02, 1.86, -9.45], "tongue",
                 rotation=[0.0, -22.0, 0.0], pivot=[-0.10, 1.77, -9.48]),
    ]
    bones.append({"name": "tongue_fork", "parent": "tongue_base", "pivot": tf_piv, "cubes": tf_cubes})

    return bones


# ---------------------------------------------------------------------------
# Painter (Real Python sebae head pattern + High-Res Sculpted Reptile Iris!)
# ---------------------------------------------------------------------------
def colour_python_head(box, face, px, py, pz):
    part = box["_part"]

    # --- 1. HIGH-RES LIDLESS REPTILE IRIS PAINTER ---
    if part == "eye_iris":
        ex, ey, ez = box["_eye_center"]
        ry, rz = box["_eye_r"]
        s = box["_eye_side"]
        style = box.get("_eye_style", "A")
        tier = box.get("_tier", 2)

        # Normalized local eye coordinates: ny in [-1..+1] (up), nz in [-1..+1] (back; -1 is toward snout!)
        ny = (py - ey) / max(0.01, ry)
        nz = (pz - ez) / max(0.01, rz)
        r = math.hypot(ny * 1.04, nz * 0.96)
        ang = math.atan2(ny, nz)

        if style == "C":
            # Crisp 10x10 Minecraft pixel-art reptile iris stamp!
            # Dark limbal outline cropping corners into a clean oval jewel
            if r > 0.88:
                return COL_EYE_LIMBAL
            # Crisp 2x2 warm-white specular catchlight pixel in upper-front quadrant!
            if 0.16 <= ny <= 0.56 and -0.58 <= nz <= -0.18:
                return COL_EYE_GLINT
            # Subtle brow shadow across upper 28% of iris
            if ny > 0.52:
                return mix(COL_EYE_AMBER, COL_EYE_LIMBAL, 0.42)
            # Vivid golden-honey central crescent
            if r < 0.52:
                return COL_EYE_CORE if ny < 0.25 else COL_EYE_GOLD
            return COL_EYE_GOLD if ny < 0.30 else COL_EYE_AMBER

        # Styles A & B: rich radial golden-amber iris fibers + dark limbal rim + brow cast shadow + glossy catchlight!
        # Radial iris striations (subtle organic reptile iris weave)
        fibers = 0.5 + 0.5 * math.sin(ang * 14.0 + r * 4.5)
        grain = (_hash(round(ny * 12), round(nz * 12), tier) - 0.5) * 0.08

        # Radial colour curve: bright honey core -> vivid amber -> deep burnt-sienna limbal ring
        if style == "B":
            # Fiery jewel iris with stronger core glow
            col = mix(COL_EYE_CORE, COL_EYE_GOLD, smooth(r / 0.58))
            col = mix(col, COL_EYE_AMBER, smooth((r - 0.38) / 0.42))
            col = mix(col, COL_EYE_LIMBAL, smooth((r - 0.72) / 0.26))
        else:
            # Tiered convex orb (tier 1 = darker limbal shoulder, tier 2 = rich amber, tier 3 = luminous golden apex)
            col = mix(COL_EYE_CORE, COL_EYE_GOLD, smooth(r / 0.52))
            col = mix(col, COL_EYE_AMBER, smooth((r - 0.32) / 0.46))
            col = mix(col, COL_EYE_LIMBAL, smooth((r - 0.68) / 0.30))
            if tier == 1:
                col = mix(col, COL_EYE_LIMBAL, 0.48)

        # Apply subtle radial fiber warmth
        col = shade(col, 0.92 + fibers * 0.13 + grain)

        # Realistic brow cast shadow across top 28% of the convex iris
        if ny > 0.32:
            sh = smooth((ny - 0.32) / 0.65)
            col = mix(col, COL_EYE_LIMBAL, sh * 0.52)

        # Style A painted glossy cornea catchlight on the upper-front apex (Style B has a separate 3D glint cube!)
        if style == "A" and tier >= 2:
            # Main sharp curved specular highlight upper-front
            d_glint = math.hypot((ny - 0.32) * 1.15, (nz + 0.34) * 1.25)
            if d_glint < 0.22:
                return COL_EYE_GLINT
            if d_glint < 0.32:
                col = mix(col, COL_EYE_GLINT, 0.55)
            # Tiny subtle lower-rear bounce light for wet glass volume!
            d_bounce = math.hypot((ny + 0.44) * 1.4, (nz - 0.32) * 1.4)
            if d_bounce < 0.16:
                col = mix(col, COL_EYE_CORE, 0.45)

        return col

    if part == "eye_socket":
        return shade(COL_EYE_SOCKET, 1.0 + _scale_tile(px, py, pz, 0.5))
    if part == "eye_bezel":
        # Subtle dark bronze/espresso circumocular scale ring
        return shade(COL_EYE_BEZEL, 1.0 + _scale_tile(px, py, pz, 0.45))
    if part == "eye_glint":
        return COL_EYE_GLINT
    if part == "pupil":
        return COL_PUPIL

    # --- 2. MOUTH / FANGS / TONGUE / NOSTRILS ---
    if part == "nostril":
        return COL_NOSTRIL
    if part == "tooth":
        return shade(COL_TOOTH, 0.96 + 0.04 * smooth((py - 1.1) / 0.8))
    if part == "mouth_pink":
        return shade(COL_MOUTH_PINK, 1.0 + _scale_tile(px, py, pz, 0.7) * 0.6)
    if part == "mouth_deep":
        return COL_MOUTH_DEEP
    if part == "tongue":
        return shade(COL_TONGUE, 0.92 + 0.10 * smooth((-pz - 6.0) / 5.0))

    # --- 3. ICONIC AFRICAN ROCK PYTHON HEAD PATTERN (Spearhead Crown + Dark Eye Stripe + Cream Lips) ---
    ax = abs(px)
    tile = _scale_tile(px, py, pz, 0.72)

    if part == "brow_gold":
        # Bright golden-ochre supraorbital stripe over the eye, darkening at inner edge toward crown
        f = smooth((ax - 2.35) / 0.85)
        col = mix(COL_GOLD_STRIPE, COL_GOLD_LIGHT, f * 0.65)
        if face == "down":
            col = mix(col, COL_EYE_SOCKET, 0.55)
        return shade(col, 1.0 + tile)

    if part == "belly":
        # Crisp transverse ventral scute plates (subtle alternating ivory bands)
        band = 0.95 if (math.floor(pz / 1.05) % 2 == 0) else 1.03
        return shade(COL_CREAM_LIP, band + tile * 0.45)

    if part == "jaw_cream":
        # Warm cream lower lip with subtle dark vertical labial barring accents under eye/temple!
        col = COL_CREAM_LIP if py > 0.85 else mix(COL_CREAM_LIP, COL_CREAM_SHADE, 0.45)
        # Signature African rock python subocular dark triangular cheek mark spilling slightly onto rear jaw
        if -4.1 < pz < -2.6 and ax > 2.35 and py > 1.05:
            col = mix(col, COL_DARK_CROWN, 0.65)
        if -1.0 < pz < 0.6 and ax > 2.85 and py > 1.15:
            col = mix(col, COL_MID_BROWN, 0.55)
        return shade(col, 1.0 + tile * 0.7)

    if part == "head_lip":
        # Cream upper lip scales with dark vertical subocular teardrop bar + sculpted rostral front nose pattern!
        if pz < -8.16:
            # Front blunt rostral tip (matches Front ortho: dark dorsal tip, golden cheek corners, cream lower lip!)
            if py > 2.62 and ax < 1.10:
                col = COL_DARK_CROWN
            elif py > 2.48:
                col = COL_GOLD_STRIPE if ax > 0.95 else COL_DARK_CROWN
            elif py > 2.08:
                col = mix(COL_GOLD_STRIPE, COL_CREAM_LIP, 0.45)
            else:
                col = COL_CREAM_LIP
        elif py < 2.02:
            col = COL_CREAM_LIP
            if -4.15 < pz < -2.95 and ax > 2.45:
                col = COL_DARK_CROWN
            elif -6.4 < pz < -5.7 and ax > 2.35:
                col = COL_MID_BROWN
        else:
            # Upper edge transitions straight into the dark loreal/postocular stripe
            col = COL_DARK_CROWN if ax > 2.45 else COL_GOLD_STRIPE
        return shade(col, 1.0 + tile * 0.8)

    if part == "head_crown":
        # Iconic dark-chocolate Python sebae SPEARHEAD / ARROWHEAD crown bordered by golden-ochre stripes!
        # Spearhead widens toward the back of the skull (z = -8 -> 0.55 wide, z = +1.5 -> 2.15 wide)
        spear_hw = 0.62 + smooth((pz + 8.0) / 9.2) * 1.55
        if ax < spear_hw:
            # Small golden pineal/crown chevron accent near the rear of the spearhead (signature sebae mark!)
            if -0.8 < pz < 0.7 and ax < 0.48:
                col = COL_GOLD_STRIPE
            else:
                col = COL_DARK_CROWN if ax < spear_hw - 0.35 else COL_DARK_EDGE
        elif ax < spear_hw + 0.92:
            col = COL_GOLD_LIGHT if pz < -2.0 else COL_GOLD_STRIPE
        else:
            col = COL_DARK_CROWN
        return shade(col, 1.0 + tile)

    if part in ("head_skin", "head_cheek"):
        # Bold dark-chocolate loreal & postocular mask stripe running from nostril through eye across temple!
        stripe_y_center = 2.98 - smooth((pz + 7.5) / 9.5) * 0.42
        dist_stripe = abs(py - stripe_y_center)
        if dist_stripe < 0.72 and pz > -8.1:
            col = COL_DARK_EDGE if dist_stripe < 0.45 else COL_DARK_CROWN
        elif py >= stripe_y_center + 0.72:
            # Golden supraorbital / temporal stripe above the dark mask
            col = COL_GOLD_STRIPE if dist_stripe < 1.38 else COL_DARK_CROWN
        else:
            # Lower cheek: warm cream-tan with bold dark subocular / rear-jaw blotch
            if -4.15 < pz < -2.85:
                col = COL_DARK_CROWN
            elif -0.8 < pz < 1.3 and py > 2.05:
                col = COL_MID_BROWN
            else:
                col = mix(COL_CREAM_LIP, COL_GOLD_STRIPE, 0.30)
        return shade(col, 1.0 + tile)

    if part == "neck_skin":
        # First dorsal chocolate saddle + golden border flowing off the back of the head!
        # Saddle wave along z
        saddle = math.sin((pz - 2.2) * 1.15)
        if py > 2.1:
            if ax < 1.45 + saddle * 0.55 and saddle > -0.25:
                col = COL_DARK_CROWN if ax < 1.15 else COL_DARK_EDGE
            elif ax < 2.25 + saddle * 0.45:
                col = COL_GOLD_STRIPE
            else:
                col = COL_MID_BROWN if saddle < 0.2 else COL_DARK_CROWN
        else:
            # Lateral blotch fading down to cream belly
            if py < 1.15:
                col = COL_CREAM_LIP
            elif (math.sin(pz * 1.35 + 1.0) > 0.15):
                col = COL_DARK_CROWN
            else:
                col = COL_GOLD_STRIPE
        return shade(col, 1.0 + tile)

    return COL_MID_BROWN


def build_variant_payload(style):
    raw_bones = build_python_head_test(style)
    clashes = face_clashes(raw_bones)
    eye_boxes = sum(len(b["cubes"]) for b in raw_bones
                    if b["name"].startswith(("brow_left", "eye_left", "pupil_left")))
    total_boxes = sum(len(b["cubes"]) for b in raw_bones)

    painted_bones, rows, w, h = paint_faces(raw_bones, texels=2.5, colour=colour_python_head, world_coords=True)
    png_bytes = png(rows)
    uri = "data:image/png;base64," + base64.b64encode(png_bytes).decode("ascii")
    title, desc, _ = EYE_BUILDERS[style]
    return {
        "key": style,
        "title": title,
        "desc": desc,
        "eyeBoxesPerSide": eye_boxes,
        "totalBoxes": total_boxes,
        "clashes": len(clashes),
        "texW": w,
        "texH": h,
        "texture": uri,
        "bones": painted_bones,
    }, clashes, png_bytes


def build_shared_lab_bundle():
    """Packs shared head/neck/jaw/tongue + all 3 Eye Lab rigs (A, B, C) onto one crisp lossless PNG atlas."""
    from PIL import Image
    import io

    base_all = build_python_head_test("A")
    shared = [b for b in base_all if not b["name"].startswith(("brow_", "eye_", "pupil_"))]
    combined = list(shared)
    eye_meta = {}
    for st in ("A", "B", "C"):
        title, desc, fn = EYE_BUILDERS[st]
        eb = []
        for s, side in ((1, "left"), (-1, "right")):
            for b in fn(s, side, parent="head"):
                b2 = dict(b)
                b2["name"] = st + "_" + b["name"]
                if b2.get("parent", "").startswith("eye_"):
                    b2["parent"] = st + "_" + b2["parent"]
                eb.append(b2)
        combined.extend(eb)
        eye_meta[st] = {
            "key": st, "title": title, "desc": desc,
            "eyeBoxes": sum(len(b["cubes"]) for b in eb) // 2,
        }

    painted, rows, w, h = paint_faces(combined, texels=2.5, colour=colour_python_head, world_coords=True)
    raw_png = png(rows)
    im = Image.open(io.BytesIO(raw_png)).convert("RGB")
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True, compress_level=9)
    uri = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode("ascii")

    faces_order = ("east", "west", "up", "down", "south", "north")

    def pack_bone(b):
        cc = []
        for c in b.get("cubes", []):
            uvs = []
            for f in faces_order:
                fd = c["uv"].get(f)
                uvs.extend(fd["uv"] + fd["uv_size"] if fd else [0, 0, 0, 0])
            entry = [c["origin"], c["size"], uvs]
            if c.get("rotation"):
                entry.append(c["rotation"])
                entry.append(c.get("pivot", [0, 0, 0]))
            cc.append(entry)
        return [b["name"], b.get("parent"), b.get("pivot", [0, 0, 0]), b.get("rotation"), cc]

    shared_packed = [pack_bone(b) for b in painted if not b["name"].startswith(("A_", "B_", "C_"))]
    shared_box_count = sum(len(x[4]) for x in shared_packed)
    variants = {}
    for st in ("A", "B", "C"):
        vb = []
        for b in painted:
            if b["name"].startswith(st + "_"):
                b2 = dict(b)
                b2["name"] = b["name"][2:]
                if b2.get("parent", "").startswith(st + "_"):
                    b2["parent"] = b2["parent"][2:]
                vb.append(pack_bone(b2))
        variants[st] = {
            **eye_meta[st],
            "totalBoxes": shared_box_count + sum(len(x[4]) for x in vb),
            "bones": vb,
        }
    return {"texW": w, "texH": h, "tex": uri, "shared": shared_packed, "variants": variants}


def main():
    scratch = Path(r"C:/Users/jfena/.gemini/antigravity/brain/81388cbd-f1fc-4c51-87d4-b89e1f18556e/scratch")
    scratch.mkdir(parents=True, exist_ok=True)
    bundle = {}
    for style in ("A", "B", "C"):
        payload, clashes, png_bytes = build_variant_payload(style)
        bundle[style] = payload
        (scratch / f"python_eye_{style}_tex.png").write_bytes(png_bytes)
        print(f"Eye {style} ({payload['title']}): "
              f"{payload['eyeBoxesPerSide']} boxes/eye, {payload['totalBoxes']} total boxes, "
              f"tex={payload['texW']}x{payload['texH']}, clashes={payload['clashes']}")
        for cl in clashes[:5]:
            print("   CLASH:", cl)

    out_json = scratch / "python_eye_lab_data.json"
    out_json.write_text(json.dumps(bundle), encoding="utf-8")

    shared = build_shared_lab_bundle()
    shared_str = json.dumps(shared, separators=(",", ":"))
    shared_path = scratch / "shared_eye_lab.json"
    shared_path.write_text(shared_str, encoding="utf-8")
    print(f"Shared atlas: {shared['texW']}x{shared['texH']}, png_b64={len(shared['tex'])}, total={len(shared_str)} bytes -> {shared_path}")


if __name__ == "__main__":
    main()
