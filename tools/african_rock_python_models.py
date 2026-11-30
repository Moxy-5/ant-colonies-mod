"""African Rock Python (Python sebae) — Model & Workshop Builder (tools/african_rock_python_models.py).

First Snake & First Legless Animal (savanna, 'legless' family).
Base 1.0x model = 8.0 blocks (128.0 model px, 16 px = 1 block), Hero Heavy (~14.5:1) constrictor build,
scaling cleanly in-game from 4.0b (0.50x juvenile) through 6-9b (adults) up to 12.0b (1.50x ancient giant).

Stage 2 (Plain 3D Shape):
  - 18 overlapping sculpted body/neck/tail segments (neck_1..2, body_1..10, tail_1..6) + hero head
  - Approved 'Crisp Voxel Classic' lidless snake eyes via model_parts.snake_eye() (5 boxes/side,
    dedicated high-res iris UV density, dilating vertical cat-slit pupils, zero eyelids)
  - Wide-gape articulated jaw, recurved ivory teeth, vaulted pink palate/mouth, 2-bone forked tongue

Run:
    python tools/african_rock_python_models.py
"""
import base64
import io
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (
    cube, rot_cube, snake_eye, paint_snake_eye, paint_faces, png,
    face_clashes, mix, shade, smooth, geo, animations, write_assets,
)

# ---------------------------------------------------------------------------
# Workshop Shape Sliders & Part Groups (workshop.py list-of-tuples format)
# ---------------------------------------------------------------------------
GIRTH_SCALE = 1.00   # 1.00 = Hero Heavy (14.5:1), 0.85 = Sleek Ortho (17:1)
HEAD_SCALE  = 1.00   # head breadth & length trim
NECK_PINCH  = 1.00   # 1.00 = iconic python neck pinch behind triangular temples
TAIL_TAPER  = 1.00   # tail tip slenderness
WORKSHOP_LOOK = "adult"    # Stage 4: 'adult' (Savanna Adult), 'giant' (Ancient River Giant), or 'plain'

WORKSHOP_SHAPE = [
    ("GIRTH_SCALE", "Body girth (1.0=Hero 14.5:1)", 0.80, 1.15, 0.01),
    ("HEAD_SCALE",  "Head breadth & presence",      0.85, 1.15, 0.01),
    ("NECK_PINCH",  "Neck pinch behind skull",      0.80, 1.15, 0.01),
    ("TAIL_TAPER",  "Tail taper fullness",          0.80, 1.20, 0.02),
]

WORKSHOP_PARTS = {
    "head":     ["head", "jaw", "tongue_base", "tongue_fork",
                 "brow_left", "brow_right", "eye_left", "eye_right", "pupil_left", "pupil_right"],
    "neck":     ["neck_1", "neck_2"],
    "forebody": [f"body_{i}" for i in range(1, 7)],
    "midbody":  [f"body_{i}" for i in range(7, 13)],
    "hindbody": [f"body_{i}" for i in range(13, 19)],
    "tail":     [f"tail_{i}" for i in range(1, 9)],
}

# ---------------------------------------------------------------------------
# Exact 8.0-Block (128.0 px) High-Articulation 28-Segment Heavy Constrictor Spine
# Snout tip = z -64.0, Tail tip = z +64.0, Belly flat on y = 0.0
# 28 segments (~4.15 px / 0.26b per segment) -> silky-smooth S-curves & tight coils with ZERO kinks!
# Lead bone is body_1 under root:
#   Forward chain:  body_1 -> neck_2 -> neck_1 -> head
#   Backward chain: body_1 -> body_2 -> ... -> body_18 -> tail_1 -> ... -> tail_8
# ---------------------------------------------------------------------------
def _make_spine_segments():
    """Generates exact 28-segment Hero Heavy (~14.5:1) girth & height curve from z=-54.0 to z=+64.0."""
    # Anchor profile (z, half_width, height)
    profile = [
        (-54.0, 2.50, 4.35),   # crisp neck pinch right behind triangular skull
        (-48.0, 3.05, 5.15),   # rear neck flare
        (-41.0, 3.68, 6.20),   # forebody shoulder
        (-28.0, 4.32, 7.25),   # upper muscular barrel
        (-13.0, 4.52, 7.60),   # peak mid-body constrictor girth (9.04 wide x 7.60 tall!)
        (  2.0, 4.28, 7.20),   # rear mid-body
        ( 16.0, 3.64, 6.15),   # hindbody taper
        ( 28.0, 2.86, 4.88),   # tail base
        ( 42.0, 1.98, 3.46),   # mid tail
        ( 55.0, 1.12, 2.02),   # slender outer tail
        ( 64.0, 0.42, 0.90),   # fine whip tail tip
    ]

    def sample(z):
        if z <= profile[0][0]:
            return profile[0][1], profile[0][2]
        for (za, wa, ha), (zb, wb, hb) in zip(profile, profile[1:]):
            if z <= zb:
                f = smooth((z - za) / (zb - za))
                return wa + (wb - wa) * f, ha + (hb - ha) * f
        return profile[-1][1], profile[-1][2]

    names = (
        ["neck_1", "neck_2"]
        + [f"body_{i}" for i in range(1, 19)]
        + [f"tail_{i}" for i in range(1, 9)]
    )
    # Exact z boundaries: neck_1..2 cover -54.0..-45.6 (4.2 px each),
    # body_1..18 cover -45.6..+30.0 (4.2 px each), tail_1..8 cover +30.0..+64.0 (4.25 px each)
    zs = [-54.0]
    for _ in range(2):
        zs.append(round(zs[-1] + 4.2, 3))
    for _ in range(18):
        zs.append(round(zs[-1] + 4.2, 3))
    for i in range(8):
        zs.append(round(30.0 + (i + 1) * (34.0 / 8.0), 3))

    out = []
    for name, z0, z1 in zip(names, zs[:-1], zs[1:]):
        zm = (z0 + z1) * 0.5
        hw, h = sample(zm)
        out.append((name, z0, z1, round(hw, 3), round(h, 3)))
    return out


SPINE_SEGMENTS = _make_spine_segments()


def _seg_cubes(z0, z1, hw, h, collar_side="front", is_tip=False, seg_idx=0):
    """Stage 3 Sculpted 6-box rounded octagonal constrictor cross-section:
      1. Flat broad ventral belly scutes (flush on y = 0.0)
      2. Rounded ventrolateral lower-flank bevel (eliminates boxy lower edges!)
      3. Fullest muscular mid-flank barrel
      4. Chamfered upper dorsal shoulder
      5. Softly arched dorsal spine crest
      6. Inset rounded ball-joint overlap collar (or 3-tier sculpted tapered tail tip!)
    Zero coplanar overlaps between neighbouring segments (0.005 px Z seam clearance)."""
    eps = 0.005
    ze0 = z0 + eps
    ze1 = z1 - eps
    cubes = []

    # 1. Broad flat ventral belly scute plate (flush on y = 0.0)
    belly_h = max(0.20, h * 0.14)
    cubes.append(cube([-hw * 0.72, 0.0, ze0 + 0.018], [hw * 0.72, belly_h, ze1 - 0.018], "belly"))

    # 2. Rounded ventrolateral lower-flank curve (smoothly rounds the belly into the muscular sides!)
    low_y0 = max(0.08, belly_h * 0.65)
    low_y1 = h * 0.30
    cubes.append(cube([-hw * 0.91, low_y0, ze0 + 0.009], [hw * 0.91, low_y1, ze1 - 0.009], "body_lower"))

    # 3. Fullest muscular mid-flank barrel
    mid_y0 = h * 0.24
    mid_y1 = h * 0.70
    cubes.append(cube([-hw, mid_y0, ze0], [hw, mid_y1, ze1], "body_flank"))

    # 4. Chamfered upper dorsal shoulder bevel
    up_y0 = h * 0.65
    up_y1 = h * 0.88
    cubes.append(cube([-hw * 0.80, up_y0, ze0 + 0.007], [hw * 0.80, up_y1, ze1 - 0.007], "body_upper"))

    # 5. Softly arched dorsal spine ridge
    cr_y0 = h * 0.83
    cr_y1 = h
    cubes.append(cube([-hw * 0.50, cr_y0, ze0 + 0.015], [hw * 0.50, cr_y1, ze1 - 0.015], "body_dorsal"))

    if is_tip:
        # Sculpted 3-tier tapered python tail spire ending cleanly at z = +64.0
        cubes.append(cube([-hw * 0.70, 0.03, z1 - 2.2], [hw * 0.70, h * 0.78, z1 - 0.9], "body_flank"))
        cubes.append(cube([-hw * 0.48, 0.04, z1 - 1.1], [hw * 0.48, h * 0.54, z1 - 0.25], "body_upper"))
        cubes.append(cube([-hw * 0.28, 0.06, z1 - 0.45], [hw * 0.28, h * 0.34, z1 + 0.0], "body_dorsal"))
    else:
        # 6. Inset rounded ball-joint overlap collar bridging seamlessly into the parent segment!
        ov = min(1.85, (z1 - z0) * 0.44)
        ins = min(0.11, hw * 0.055)
        if collar_side == "front":
            cz0, cz1 = z0 - ov, z0 + 0.45
        else:
            cz0, cz1 = z1 - 0.45, z1 + ov
        y_off = 0.02 * ((seg_idx % 2) + 1)
        cubes.append(cube([-(hw - ins), max(0.06, belly_h * 0.60) + y_off, cz0],
                          [hw - ins, h * 0.87 - y_off, cz1], "body_collar"))
    return cubes


def build_head_bones(z_shift=-55.32, y_shift=-0.16):
    """Stage 3 Sculpted African Rock Python skull (z = -64.0..-53.4):
      - Broad triangular temples with stepped parietal crown plates & muscular jaw-adductor cheeks
      - Stepped canthus rostralis snout ridges sweeping cleanly from the golden brow to raised nostril hoods
      - Carved 3D orbital alcoves + approved 'Crisp Voxel Classic' lidless eyes via model_parts.snake_eye()
      - Sculpted cream labial lip scales framing recessed heat-sensing labial pits & rostral tongue notch
      - Wide-gape articulated jaw with fleshy pink jaw-corner gape membranes, ridged palate, glottis ridge,
        recurved ivory python teeth (100% hidden when closed), and 2-bone forked tongue."""
    hs = HEAD_SCALE

    def hx(v):
        return v * hs

    def hy(v):
        return v + y_shift

    def hz(v):
        return v + z_shift

    head_cubes = []

    # 1. Broad muscular rear skull, parietal crown dome & occipital bevels (triangular python silhouette!)
    head_cubes.append(cube([hx(-3.68), hy(1.66), hz(-2.20)], [hx(3.68), hy(4.16), hz(1.92)], "head_skin"))
    head_cubes.append(cube([hx(-2.98), hy(4.00), hz(-2.15)], [hx(2.98), hy(4.62), hz(1.78)], "head_crown"))
    # Stage 3: Sculpted parietal top crown plate + subtle median skull sulcus bevel
    head_cubes.append(cube([hx(-2.12), hy(4.46), hz(-1.85)], [hx(2.12), hy(4.84), hz(1.42)], "head_crown"))
    # Rear occipital collar tucking cleanly into pinched neck_1
    head_cubes.append(cube([hx(-2.82), hy(1.78), hz(1.65)], [hx(2.82), hy(4.18), hz(2.85)], "head_skin"))
    head_cubes.append(cube([hx(-2.24), hy(3.92), hz(1.55)], [hx(2.24), hy(4.50), hz(2.58)], "head_crown"))
    # Bulging muscular jaw-adductor cheeks & angled temporal scales behind the eyes
    for s in (1, -1):
        cx0, cx1 = sorted((hx(s * 3.08), hx(s * 3.94)))
        head_cubes.append(rot_cube(
            [cx0, hy(1.72), hz(-2.10)], [cx1, hy(3.84), hz(1.55)], "head_cheek",
            rotation=[0.0, s * 9.0, s * -6.0], pivot=[hx(s * 3.50), hy(2.80), hz(-0.30)],
        ))
        # Stage 3: Stepped temporal corner bevel rounding rear cheek cleanly into the neck!
        tx0, tx1 = sorted((hx(s * 2.55), hx(s * 3.68)))
        head_cubes.append(rot_cube(
            [tx0, hy(1.88), hz(0.85)], [tx1, hy(3.76), hz(2.32)], "head_cheek",
            rotation=[0.0, s * -22.0, s * -5.0], pivot=[hx(s * 3.10), hy(2.80), hz(1.55)],
        ))
        # Stage 3: Upper temporal ridge plate sweeping back from supraocular brow!
        rx0, rx1 = sorted((hx(s * 2.25), hx(s * 3.42)))
        head_cubes.append(rot_cube(
            [rx0, hy(3.74), hz(-2.15)], [rx1, hy(4.36), hz(1.25)], "brow_gold",
            rotation=[3.0, s * 6.0, s * -12.0], pivot=[hx(s * 2.85), hy(4.05), hz(-0.50)],
        ))

    # 2. Mid-orbital skull bridge (narrowed core carving real 3D eye alcoves!)
    head_cubes.append(cube([hx(-2.56), hy(2.02), hz(-5.05)], [hx(2.56), hy(4.12), hz(-1.92)], "head_skin"))
    head_cubes.append(cube([hx(-2.46), hy(3.96), hz(-5.00)], [hx(2.46), hy(4.56), hz(-1.98)], "head_crown"))
    # Flared subocular upper lip / cheek ledge directly beneath each eye socket
    for s in (1, -1):
        lx0, lx1 = sorted((hx(s * 2.10), hx(s * 3.28)))
        head_cubes.append(rot_cube(
            [lx0, hy(1.66), hz(-5.05)], [lx1, hy(2.30), hz(-1.95)], "head_lip",
            rotation=[0.0, s * -8.0, 0.0], pivot=[hx(s * 2.75), hy(1.98), hz(-3.50)],
        ))
        # Stage 3: Sculpted preocular cheek wall deepening the front edge of the eye socket!
        px0, px1 = sorted((hx(s * 2.38), hx(s * 2.94)))
        head_cubes.append(cube([px0, hy(2.14), hz(-5.18)], [px1, hy(3.76), hz(-4.52)], "head_skin"))

    # 3. Tapered blunt python snout ending cleanly at z = -64.0
    head_cubes.append(cube([hx(-2.82), hy(1.69), hz(-6.95)], [hx(2.82), hy(3.82), hz(-4.76)], "head_skin"))
    head_cubes.append(cube([hx(-2.18), hy(3.66), hz(-6.85)], [hx(2.18), hy(4.28), hz(-4.82)], "head_crown"))
    head_cubes.append(cube([hx(-2.36), hy(1.71), hz(-8.30)], [hx(2.36), hy(3.48), hz(-6.75)], "head_skin"))
    head_cubes.append(cube([hx(-1.78), hy(3.30), hz(-8.15)], [hx(1.78), hy(3.94), hz(-6.70)], "head_crown"))
    # Stage 3: Stepped canthus rostralis snout ridges sweeping forward from the golden brows to the nose!
    for s in (1, -1):
        sx0, sx1 = sorted((hx(s * 1.84), hx(s * 2.74)))
        head_cubes.append(rot_cube(
            [sx0, hy(3.52), hz(-6.98)], [sx1, hy(4.06), hz(-4.65)], "brow_gold",
            rotation=[6.0, s * -10.0, s * -8.0], pivot=[hx(s * 2.28), hy(3.80), hz(-5.80)],
        ))
        # Raised nostril hood ridge framing the dark recessed nostril!
        nh0, nh1 = sorted((hx(s * 1.48), hx(s * 2.38)))
        head_cubes.append(rot_cube(
            [nh0, hy(3.16), hz(-8.08)], [nh1, hy(3.66), hz(-6.86)], "brow_gold",
            rotation=[9.0, s * -12.0, s * -6.0], pivot=[hx(s * 1.92), hy(3.42), hz(-7.45)],
        ))
    # Rounded blunt rostral tip with central lower notch for forked tongue flick
    head_cubes.append(cube([hx(-1.85), hy(1.98), hz(-8.68)], [hx(1.85), hy(3.22), hz(-8.18)], "head_lip"))
    head_cubes.append(cube([hx(-1.38), hy(3.10), hz(-8.52)], [hx(1.38), hy(3.62), hz(-8.02)], "head_crown"))
    for s in (1, -1):
        nx0, nx1 = sorted((hx(s * 0.44), hx(s * 1.82)))
        head_cubes.append(cube([nx0, hy(1.67), hz(-8.64)], [nx1, hy(2.04), hz(-8.15)], "head_lip"))

    # Recessed dark nostrils + Stage 3 sculpted subtle labial lip scales & recessed heat-sensing pits!
    for s in (1, -1):
        nx0, nx1 = sorted((hx(s * 1.78), hx(s * 2.46)))
        head_cubes.append(cube([nx0, hy(2.74), hz(-7.88)], [nx1, hy(3.22), hz(-7.22)], "nostril"))
        # Subtle sculpted cream labial lip ridge running smoothly along the front snout edge
        for lz0, lz1, lw in ((-8.28, -6.78, 2.42), (-6.82, -5.08, 2.86)):
            lx0, lx1 = sorted((hx(s * (lw - 0.28)), hx(s * lw)))
            head_cubes.append(cube([lx0, hy(1.68), hz(lz0)], [lx1, hy(2.14), hz(lz1)], "head_lip"))
        # Crisp recessed heat-sensing labial pit dimples along the cream lip (clean subtle python detail!)
        for pz_pit in (-7.88, -7.22, -6.36, -5.66):
            lw_p = 2.45 if pz_pit < -6.8 else 2.89
            px0, px1 = sorted((hx(s * (lw_p - 0.10)), hx(s * lw_p)))
            head_cubes.append(cube([px0, hy(1.75), hz(pz_pit - 0.13)], [px1, hy(1.94), hz(pz_pit + 0.13)], "nostril"))

    # 4. Upper mouth interior (vaulted pink palate, upper gape-corner cheek walls & bold recurved ivory fangs!)
    head_cubes.append(cube([hx(-1.95), hy(1.73), hz(-7.95)], [hx(1.95), hy(2.12), hz(-1.20)], "mouth_pink"))
    head_cubes.append(cube([hx(-1.10), hy(1.92), hz(-7.50)], [hx(1.10), hy(2.26), hz(-2.00)], "mouth_deep"))
    head_cubes.append(cube([hx(-2.20), hy(1.76), hz(-2.80)], [hx(2.20), hy(2.86), hz(0.65)], "mouth_deep"))
    # Upper fleshy pink mouth-corner walls (tucked cleanly inside closed jaw, meet lower gape cheek at 60 deg!)
    for s in (1, -1):
        ux0, ux1 = sorted((hx(s * 1.92), hx(s * 2.38)))
        head_cubes.append(cube([ux0, hy(1.32), hz(-2.25)], [ux1, hy(2.40), hz(-0.20)], "mouth_pink"))
    for tz, tw, tl in ((-7.40, 1.46, 0.72), (-6.25, 1.82, 0.58), (-5.00, 1.98, 0.48), (-3.80, 2.06, 0.40)):
        for s in (1, -1):
            tx0, tx1 = sorted((hx(s * (tw - 0.24)), hx(s * tw)))
            head_cubes.append(rot_cube(
                [tx0, hy(2.04 - tl), hz(tz - 0.13)], [tx1, hy(2.08), hz(tz + 0.13)], "tooth",
                rotation=[-14.0, 0.0, 0.0], pivot=[hx(s * (tw - 0.12)), hy(2.06), hz(tz)],
            ))

    out = [{"name": "head", "parent": "neck_1", "pivot": [0.0, hy(2.50), hz(1.80)], "cubes": head_cubes}]

    # 5. Approved 'Crisp Voxel Classic' Lidless Snake Eyes (5 boxes/side via model_parts.snake_eye!)
    for s, side in ((1, "left"), (-1, "right")):
        out.extend(snake_eye(
            s, side, parent="head",
            pos=(hx(s * 2.86), hy(3.08), hz(-3.45)),
            radius_y=0.78, radius_z=0.88, yaw_deg=8.0,
            brow_pitch=3.0, brow_roll=-6.0, brow_overhang=0.58 * hs,
            iris_texels=7.0,
        ))

    # 6. Wide-gape articulated lower jaw + Stage 3 fleshy jaw-corner gape membranes + glottis ridge + teeth!
    jaw_piv = [0.0, hy(1.56), hz(1.15)]
    jaw_cubes = [
        cube([hx(-3.38), hy(0.42), hz(-2.20)], [hx(3.38), hy(1.65), hz(1.70)], "jaw_cream"),
        cube([hx(-2.72), hy(0.46), hz(-5.20)], [hx(2.72), hy(1.63), hz(-2.05)], "jaw_cream"),
        cube([hx(-2.22), hy(0.52), hz(-7.25)], [hx(2.22), hy(1.61), hz(-5.05)], "jaw_cream"),
        cube([hx(-1.66), hy(0.60), hz(-8.35)], [hx(1.66), hy(1.59), hz(-7.10)], "jaw_cream"),
        # Rounded cream chin underside & subtle chin mental rim
        cube([hx(-2.55), hy(0.24), hz(-4.60)], [hx(2.55), hy(0.54), hz(1.25)], "belly"),
        cube([hx(-1.75), hy(0.36), hz(-7.50)], [hx(1.75), hy(0.62), hz(-4.50)], "belly"),
        cube([hx(-1.26), hy(0.48), hz(-8.46)], [hx(1.26), hy(1.22), hz(-7.95)], "jaw_cream"),
        # Fleshy dusty-pink inner mouth floor + raised central glottis / tongue sheath!
        cube([hx(-1.78), hy(1.42), hz(-7.85)], [hx(1.78), hy(1.69), hz(-1.00)], "mouth_pink"),
        cube([hx(-0.62), hy(1.60), hz(-5.80)], [hx(0.62), hy(1.94), hz(-1.45)], "mouth_deep"),
    ]
    # Stage 3: Lower fleshy pink jaw-corner gape cheek walls (angled BACK toward the hinge so when jaw
    # opens 60 deg they bridge seamlessly into the upper mouth-corner walls like the Open Mouth panel!)
    for s in (1, -1):
        mx0, mx1 = sorted((hx(s * 1.82), hx(s * 2.28)))
        jaw_cubes.append(rot_cube(
            [mx0, hy(1.48), hz(-1.95)], [mx1, hy(3.25), hz(0.45)], "mouth_pink",
            rotation=[-32.0, 0.0, 0.0], pivot=[hx(s * 2.05), hy(1.56), hz(0.25)],
        ))
    for tz, tw, tl in ((-7.25, 1.38, 0.52), (-5.85, 1.78, 0.46), (-4.45, 1.96, 0.40)):
        for s in (1, -1):
            tx0, tx1 = sorted((hx(s * (tw - 0.20)), hx(s * tw)))
            jaw_cubes.append(rot_cube(
                [tx0, hy(1.60), hz(tz - 0.11)], [tx1, hy(1.64 + tl), hz(tz + 0.11)], "tooth",
                rotation=[14.0, 0.0, 0.0], pivot=[hx(s * (tw - 0.10)), hy(1.62), hz(tz)],
            ))
    out.append({"name": "jaw", "parent": "head", "pivot": jaw_piv, "cubes": jaw_cubes})

    # 7. 2-Bone Forked Tongue (100% tucked inside closed mouth at rest; slides forward cleanly through rostral notch!)
    tb_cubes = [cube([-0.24, hy(1.66), hz(-5.60)], [0.24, hy(1.88), hz(-2.30)], "tongue")]
    out.append({"name": "tongue_base", "parent": "jaw", "pivot": [0.0, hy(1.76), hz(-2.35)], "cubes": tb_cubes})

    tf_cubes = [
        cube([-0.18, hy(1.68), hz(-6.75)], [0.18, hy(1.86), hz(-5.50)], "tongue"),
        rot_cube([0.02, hy(1.69), hz(-7.88)], [0.24, hy(1.85), hz(-6.68)], "tongue",
                 rotation=[0.0, 22.0, 0.0], pivot=[0.10, hy(1.77), hz(-6.70)]),
        rot_cube([-0.24, hy(1.69), hz(-7.88)], [-0.02, hy(1.85), hz(-6.68)], "tongue",
                 rotation=[0.0, -22.0, 0.0], pivot=[-0.10, hy(1.77), hz(-6.70)]),
    ]
    out.append({"name": "tongue_fork", "parent": "tongue_base", "pivot": [0.0, hy(1.76), hz(-5.55)], "cubes": tf_cubes})
    return out


def build_bones():
    """Builds the full 8.0-block (128.0 px) African Rock Python skeleton & Stage 2 plain 3D geometry."""
    gs = GIRTH_SCALE
    np_ = NECK_PINCH
    tt = TAIL_TAPER

    seg_by_name = {}
    for idx, (name, z0, z1, hw, h) in enumerate(SPINE_SEGMENTS):
        if name.startswith("neck"):
            hw_s = hw * gs * np_
            h_s  = h * (0.85 + 0.15 * gs)
        elif name.startswith("tail"):
            t_frac = int(name.split("_")[1]) / 8.0
            hw_s = hw * gs * (1.0 - (1.0 - tt) * t_frac * 0.45)
            h_s  = h * (0.88 + 0.12 * gs) * (1.0 - (1.0 - tt) * t_frac * 0.35)
        else:
            hw_s = hw * gs
            h_s  = h * (0.86 + 0.14 * gs)
        seg_by_name[name] = (idx, z0, z1, hw_s, h_s)

    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []}]

    # Lead body bone: body_1 under root (anchor near front shoulders for natural head-led path following!)
    idx, z0, z1, hw, h = seg_by_name["body_1"]
    b1_piv = [0.0, round(h * 0.46, 3), round((z0 + z1) * 0.5, 3)]
    bones.append({
        "name": "body_1", "parent": "root", "pivot": b1_piv,
        "cubes": _seg_cubes(z0, z1, hw, h, collar_side="back", seg_idx=idx),
    })

    # Forward chain: body_1 -> neck_2 -> neck_1 -> head
    for name, parent in (("neck_2", "body_1"), ("neck_1", "neck_2")):
        idx, z0, z1, hw, h = seg_by_name[name]
        piv = [0.0, round(h * 0.46, 3), round(z1, 3)]
        bones.append({
            "name": name, "parent": parent, "pivot": piv,
            "cubes": _seg_cubes(z0, z1, hw, h, collar_side="back", seg_idx=idx),
        })

    bones.extend(build_head_bones())

    # Backward chain: body_1 -> body_2 -> ... -> body_18 -> tail_1 -> ... -> tail_8
    chain_back = [f"body_{i}" for i in range(2, 19)] + [f"tail_{i}" for i in range(1, 9)]
    prev = "body_1"
    for name in chain_back:
        idx, z0, z1, hw, h = seg_by_name[name]
        piv = [0.0, round(h * 0.46, 3), round(z0, 3)]
        bones.append({
            "name": name, "parent": prev, "pivot": piv,
            "cubes": _seg_cubes(z0, z1, hw, h, collar_side="front", is_tip=(name == "tail_8"), seg_idx=idx),
        })
        prev = name

    return bones


# ---------------------------------------------------------------------------
# Stage 2 Plain 3D Shape Painter (Clean structural zone colours + Crisp Voxel Classic Eyes!)
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "body_dorsal": (66, 50, 34),     # dark warm umber dorsal crest
    "body_upper":  (140, 108, 63),   # warm savanna ochre upper shoulder
    "body_flank":  (114, 86, 52),    # medium olive-brown muscular flank
    "body_lower":  (148, 120, 82),   # warm ventrolateral curve into belly
    "body_collar": (96, 72, 44),     # recessed joint collar
    "belly":       (220, 204, 174),  # pale creamy ventral scutes
    "head_crown":  (54, 40, 27),     # clean dark crown silhouette
    "head_skin":   (108, 82, 49),    # warm bronze skull sides
    "head_cheek":  (94, 70, 42),     # muscular jaw cheeks
    "head_lip":    (208, 192, 160),  # crisp ivory-tan upper lip
    "jaw_cream":   (214, 198, 168),  # pale lower mandible
    "brow_gold":   (194, 148, 76),   # golden overhanging supraocular brow
    "eye_socket":  (24, 17, 12),     # deep orbital shadow cup
    "pupil":       (12, 10, 10),     # jet-black vertical slit pupil
    "nostril":     (22, 16, 12),     # recessed dark nostril / labial pit
    "mouth_pink":  (176, 98, 96),    # dusty-pink python palate & gums
    "mouth_deep":  (124, 58, 62),    # deep throat interior
    "tongue":      (194, 88, 92),    # forked dusty-rose tongue
    "tooth":       (238, 232, 218),  # recurved ivory fangs
}


def colour_plain(box, face, px, py, pz):
    part = box["_part"]
    if part == "eye_iris":
        return paint_snake_eye(box, px, py, pz)
    if part == "head_skin":
        # Subtle dark loreal/postocular eye-band cue even in plain shape so eye framing reads cleanly!
        if 2.15 <= py <= 3.45 and -63.0 <= pz <= -54.0 and abs(px) > 2.2:
            return (48, 35, 24)
    if part == "belly":
        # Very subtle transverse ventral scute crease cue (Stage 2 clean form)
        band = 0.96 if (math.floor(pz / 1.4) % 2 == 0) else 1.02
        return shade(PLAIN_COLORS["belly"], band)
    col = PLAIN_COLORS.get(part, (128, 100, 68))
    # Subtle soft dorsal-to-ventral form shading so silhouette reads clearly in flat light
    if face == "down":
        col = shade(col, 0.86)
    elif face == "up":
        col = shade(col, 1.05)
    return col


# ---------------------------------------------------------------------------
# Stage 4 Painted Python sebae Skins (Look A: Savanna Adult & Look B: Ancient River Giant)
# ---------------------------------------------------------------------------
def _hash3(x, y, z):
    v = math.sin(x * 12.9898 + y * 78.233 + z * 37.719) * 43758.5453
    return v - math.floor(v)


def _scale_noise(px, py, pz, cell=0.62):
    ix = math.floor(px / cell)
    iy = math.floor(py / cell)
    iz = math.floor(pz / cell)
    return (_hash3(ix, iy, iz) - 0.5) * 0.14


# Smooth spine width/height lookup for wrap-around cylindrical pattern mapping
_PROFILE_PTS = [
    (-54.0, 2.50, 4.35), (-48.0, 3.05, 5.15), (-41.0, 3.68, 6.20),
    (-28.0, 4.32, 7.25), (-13.0, 4.52, 7.60), (  2.0, 4.28, 7.20),
    ( 16.0, 3.64, 6.15), ( 28.0, 2.86, 4.88), ( 42.0, 1.98, 3.46),
    ( 55.0, 1.12, 2.02), ( 64.0, 0.42, 0.90),
]


def _profile_at(z):
    if z <= _PROFILE_PTS[0][0]:
        return _PROFILE_PTS[0][1], _PROFILE_PTS[0][2]
    for (za, wa, ha), (zb, wb, hb) in zip(_PROFILE_PTS, _PROFILE_PTS[1:]):
        if z <= zb:
            f = smooth((z - za) / (zb - za))
            return wa + (wb - wa) * f, ha + (hb - ha) * f
    return _PROFILE_PTS[-1][1], _PROFILE_PTS[-1][2]


LOOK_PALETTES = {
    "adult": {
        "dark_rim":    (28, 19, 12),     # deepest espresso-black blotch border
        "dark_core":   (52, 36, 22),     # rich dark chocolate saddle interior
        "umber_eye":   (108, 76, 38),    # warm umber center speckle inside flank ocelli
        "ground":      (142, 106, 54),   # warm olive-khaki savanna scale ground
        "gold_halo":   (214, 160, 72),   # luminous golden-ochre saddle halo outline
        "gold_bright": (232, 184, 96),   # bright brow & crown stripe highlight
        "cream_belly": (228, 213, 180),  # crisp ivory-cream ventral belly scutes
        "cream_shade": (202, 184, 148),  # alternate belly scute & throat shadow
        "eye_core":    (254, 226, 114),
        "eye_gold":    (244, 194, 58),
        "eye_amber":   (198, 134, 24),
        "eye_limbal":  (52, 32, 10),
        "scar_chance": 0.0,
    },
    "giant": {
        "dark_rim":    (18, 15, 12),     # deep peat-black weathered blotch border
        "dark_core":   (38, 32, 24),     # smoky dark olive-slate ancient saddle
        "umber_eye":   (78, 66, 40),     # muted river-moss flank ocellus center
        "ground":      (94, 82, 50),     # deeper olive-bronze river-bank ground
        "gold_halo":   (158, 124, 60),   # burnished antique-bronze halo outline
        "gold_bright": (182, 146, 76),   # weathered ochre brow highlight
        "cream_belly": (198, 186, 156),  # river-stained aged parchment scutes
        "cream_shade": (162, 148, 118),  # heavier shaded ventral bands
        "eye_core":    (252, 188, 68),   # intense fiery-copper ancient predator iris
        "eye_gold":    (226, 138, 28),
        "eye_amber":   (162, 82, 14),
        "eye_limbal":  (38, 18, 6),
        "scar_chance": 1.0,
    },
}


def make_python_painter(look="adult"):
    """Returns a colour(box, face, px, py, pz) painter for 'adult', 'giant', or 'plain'."""
    if look == "plain":
        return colour_plain
    pal = LOOK_PALETTES.get(look, LOOK_PALETTES["adult"])

    def colour_painted(box, face, px, py, pz):
        part = box["_part"]

        # 1. Approved Crisp Voxel Classic Lidless Snake Eyes!
        if part == "eye_iris":
            return paint_snake_eye(
                box, px, py, pz,
                core=pal["eye_core"], gold=pal["eye_gold"],
                amber=pal["eye_amber"], limbal=pal["eye_limbal"],
            )
        if part == "eye_socket":
            return shade(PLAIN_COLORS["eye_socket"], 1.0 + _scale_noise(px, py, pz, 0.45) * 0.5)
        if part == "pupil":
            return PLAIN_COLORS["pupil"]
        if part == "nostril":
            return PLAIN_COLORS["nostril"]
        if part == "tooth":
            return shade(PLAIN_COLORS["tooth"], 0.96 + 0.04 * smooth((py - 1.0) / 0.9))
        if part == "mouth_pink":
            return shade(PLAIN_COLORS["mouth_pink"], 1.0 + _scale_noise(px, py, pz, 0.7) * 0.5)
        if part == "mouth_deep":
            return PLAIN_COLORS["mouth_deep"]
        if part == "tongue":
            return shade(PLAIN_COLORS["tongue"], 0.92 + 0.10 * smooth((-pz - 61.0) / 5.0))

        # Crisp Minecraft pixel-scale grain (quantized cleanly so edges look handcrafted voxel-art!)
        tile = _scale_noise(px, py, pz, 0.58)
        ax = abs(px)

        # 2. ICONIC PYTHON SEBAE HEAD ARTWORK (z in -64.0 .. -52.5; local hz = pz + 55.32)
        if part in ("head_crown", "head_skin", "head_cheek", "head_lip", "jaw_cream", "brow_gold"):
            hz = pz + 55.32
            hy = py + 0.16

            if part == "brow_gold":
                # Bright golden-ochre supraorbital & snout-ridge stripe framing the dark crown!
                f = smooth((ax - 1.90) / 1.10)
                col = mix(pal["gold_halo"], pal["gold_bright"], f * 0.72)
                if face == "down":
                    col = mix(col, pal["dark_rim"], 0.58)
                return shade(col, 1.0 + tile)

            if part == "jaw_cream":
                # Warm ivory-cream lower mandible with iconic dark subocular cheek bar & rear jaw mark
                col = pal["cream_belly"] if hy > 0.85 else mix(pal["cream_belly"], pal["cream_shade"], 0.48)
                # Dark subocular triangular drop onto rear lower lip (hallmark of Python sebae!)
                if -4.15 < hz < -2.75 and ax > 2.25 and hy > 1.02:
                    col = mix(col, pal["dark_core"], 0.78)
                elif -0.95 < hz < 0.75 and ax > 2.85 and hy > 1.10:
                    col = mix(col, pal["dark_core"], 0.62)
                # Subtle labial scale seam ticks along jaw edge
                elif math.floor(hz / 1.15) % 2 == 0 and ax > 2.0 and hy > 1.32:
                    col = shade(col, 0.92)
                return shade(col, 1.0 + tile * 0.65)

            if part == "head_lip":
                # Front blunt rostral tip + sculpted cream upper lips with dark subocular teardrop!
                if hz < -8.14:
                    if hy > 2.64 and ax < 1.05:
                        col = pal["dark_core"]
                    elif hy > 2.46:
                        col = pal["gold_halo"] if ax > 0.92 else pal["dark_core"]
                    elif hy > 2.08:
                        col = mix(pal["gold_halo"], pal["cream_belly"], 0.52)
                    else:
                        col = pal["cream_belly"]
                elif hy < 2.06:
                    col = pal["cream_belly"]
                    if -4.18 < hz < -2.85 and ax > 2.38:
                        col = pal["dark_core"]
                    elif -6.35 < hz < -5.75 and ax > 2.42:
                        col = pal["umber_eye"]
                else:
                    col = pal["dark_rim"] if ax > 2.35 else pal["gold_halo"]
                return shade(col, 1.0 + tile * 0.75)

            if part == "head_crown":
                # Iconic Python sebae DARK SPEARHEAD CROWN with pale golden pineal streak!
                spear_hw = 0.58 + smooth((hz + 8.1) / 9.2) * 1.62
                if ax < spear_hw:
                    # Iconic pale golden pineal chevron/streak near the rear of the spearhead!
                    if -1.10 < hz < 0.95 and ax < 0.44:
                        col = pal["gold_bright"] if ax < 0.25 else pal["gold_halo"]
                    elif ax > spear_hw - 0.34:
                        col = pal["dark_rim"]
                    else:
                        col = pal["dark_core"]
                elif ax < spear_hw + 0.92:
                    col = pal["gold_bright"] if hz < -1.8 else pal["gold_halo"]
                else:
                    col = pal["dark_core"]
                return shade(col, 1.0 + tile)

            # head_skin / head_cheek: Bold dark loreal-postocular eye-mask stripe sweeping back across cheek!
            stripe_y = 2.98 - smooth((hz + 7.5) / 9.8) * 0.52
            dist_st = abs(hy - stripe_y)
            if dist_st < 0.74 and hz > -8.15:
                col = pal["dark_rim"] if dist_st < 0.44 else pal["dark_core"]
            elif hy >= stripe_y + 0.74:
                col = pal["gold_halo"] if dist_st < 1.42 else pal["dark_core"]
            else:
                # Lower cheek below mask stripe: warm cream-tan with bold dark subocular teardrop & temple blotch
                if -4.18 < hz < -2.82:
                    col = pal["dark_core"]
                elif -0.65 < hz < 1.55 and hy > 2.02:
                    col = pal["dark_core"] if hy > 2.38 else pal["umber_eye"]
                else:
                    col = mix(pal["cream_belly"], pal["gold_halo"], 0.32)
            return shade(col, 1.0 + tile)

        # 3. CRISP VENTRAL BELLY SCUTE PLATES (transverse cream plates + subtle lateral dusky flecks!)
        hw, h = _profile_at(pz)
        nx = ax / max(0.35, hw)
        ny = py / max(0.45, h)

        if part == "belly":
            # Crisp alternating transverse ventral scute plates (matching Bottom ortho & Texture strip!)
            scute_idx = math.floor(pz / 1.15)
            col = pal["cream_belly"] if (scute_idx % 2 == 0) else pal["cream_shade"]
            # Subtle dark scale-seam hairline & dusky outer edge flecks (stronger on Ancient River Giant!)
            fleck_thresh = 0.52 if look == "giant" else 0.64
            if nx > fleck_thresh:
                f_hash = _hash3(math.floor(px * 1.4), 3, scute_idx)
                if f_hash > (0.62 if look == "giant" else 0.72):
                    col = mix(col, pal["dark_core"], 0.55 if look == "giant" else 0.40)
            if face == "down":
                col = shade(col, 0.96)
            return shade(col, 1.0 + tile * 0.45)

        # 4. SIGNATURE PYTHON SEBAE BODY & TAIL SADDLE + FLANK OCELLUS PATTERN!
        # Map point cleanly into wrap-around surface coords:
        #   phi = 0.0 at dorsal spine top, 1.0 at mid-flank, 1.65 at belly edge
        phi = (1.0 - ny) * 1.15 + nx * 0.55
        # Quantize pattern lookup onto crisp 0.55 px Minecraft voxel-scale steps!
        qz = round(pz / 0.58) * 0.58
        qphi = round(phi / 0.09) * 0.09
        side_sign = 1.0 if px >= 0 else -1.0

        # Organic gentle warp so saddles look natural & rocky (not mechanical rectangles!)
        warp_z = math.sin(qz * 0.31 + qphi * 2.4) * 0.85 + math.cos(qz * 0.71 - side_sign * 1.1) * 0.42
        warp_p = math.sin(qz * 0.47 + side_sign * 0.8) * 0.10

        # Tail transition factor (z > 30 -> saddles tighten smoothly into dark/gold bands & stripes!)
        tail_t = smooth((pz - 30.0) / 28.0)

        # Saddle frequency tightens naturally on neck & tail (bigger bold saddles on thick mid-body!)
        pitch_z = 7.4 - smooth((pz - 22.0) / 38.0) * 2.8 - smooth((-38.0 - pz) / 16.0) * 1.8
        u_d = (qz + warp_z) / max(3.6, pitch_z)
        cell_d = abs((u_d - math.floor(u_d)) - 0.5) * 2.0  # 0 at saddle center, 1 at gap
        phi_d = max(0.0, qphi + warp_p)

        # Dorsal irregular diamond/ladder blotch distance field (broad across back, pinching neatly!)
        d_dorsal = math.hypot(cell_d * 1.06, (phi_d / 0.74) * 1.08)
        # Subtle vertebral pinch-link connecting saddles slightly along dorsal crest (authentic Python sebae!)
        if phi_d < 0.24 and cell_d > 0.62 and tail_t < 0.7:
            d_dorsal = min(d_dorsal, 0.56 + (phi_d / 0.24) * 0.14)

        # Alternating lateral flank ocelli / oval blotches offset by half a pitch along z!
        u_f = u_d + 0.5 + (0.12 if side_sign < 0 else 0.0)
        cell_f = abs((u_f - math.floor(u_f)) - 0.5) * 2.0
        d_flank = math.hypot(cell_f * 1.12, ((phi_d - 0.96) / 0.40))

        # Lower-flank dark speckling right above the pale belly scutes
        u_l = u_d * 1.65 + (0.35 if side_sign < 0 else 0.0)
        cell_l = abs((u_l - math.floor(u_l)) - 0.5) * 2.0
        d_low = math.hypot(cell_l * 1.25, ((phi_d - 1.38) / 0.22))

        # Combine pattern fields -> rich chocolate blotches, dark rims, golden halos, umber ocellus eyes!
        if tail_t > 0.45:
            # Outer tail: crisp dark-and-gold dorsal saddles & bright golden lateral stripes!
            if phi_d < 0.58:
                if cell_d < 0.48:
                    col = pal["dark_rim"] if cell_d > 0.36 else pal["dark_core"]
                elif cell_d < 0.74:
                    col = pal["gold_halo"]
                else:
                    col = pal["ground"]
            elif phi_d < 1.15:
                col = pal["gold_bright"] if (cell_f > 0.45) else pal["dark_core"]
            else:
                col = mix(pal["cream_belly"], pal["gold_halo"], 0.35)
        else:
            # Main muscular trunk & neck pattern: bold high-contrast dark-chocolate blotches
            # framed by glowing golden-ochre halo channels (direct Hero Render & Texture strip match!)
            if d_dorsal < 0.62:
                # Bold dark chocolate dorsal saddle with crisp espresso rim & subtle warm core
                if d_dorsal > 0.47:
                    col = pal["dark_rim"]
                elif d_dorsal < 0.17 and _hash3(math.floor(u_d), 11, 2) > 0.45:
                    col = mix(pal["dark_core"], pal["umber_eye"], 0.36)
                else:
                    col = pal["dark_core"]
            elif d_dorsal < 0.80:
                # Luminous golden-ochre halo border weaving cleanly between bold dark saddles!
                col = pal["gold_bright"] if d_dorsal < 0.69 else pal["gold_halo"]
            elif d_flank < 0.66:
                # Bold dark lateral flank ocellus with warm umber-gold center eye!
                if d_flank < 0.22:
                    col = pal["umber_eye"]
                elif d_flank > 0.50:
                    col = pal["dark_rim"]
                else:
                    col = pal["dark_core"]
            elif d_flank < 0.84:
                # Golden-ochre ring framing each flank ocellus!
                col = pal["gold_halo"]
            elif d_low < 0.58 and ny < 0.38:
                # Lower-flank dark chocolate border spots right above the belly!
                col = pal["dark_core"] if d_low < 0.43 else pal["dark_rim"]
            elif ny < 0.24:
                # Warm creamy-ochre transition band meeting the ivory belly scutes!
                col = mix(pal["cream_belly"], pal["gold_halo"], smooth((ny - 0.10) / 0.16) * 0.72)
            else:
                col = pal["ground"]

        # Ancient River Giant subtle pale weathered scale flecks / battle scars along mid-body flanks
        if pal["scar_chance"] > 0.5 and -28.0 < pz < 18.0 and 0.35 < ny < 0.78:
            if _hash3(math.floor(qz * 0.45), math.floor(py * 1.2), int(side_sign + 2)) > 0.955:
                col = mix(col, pal["cream_belly"], 0.48)

        # Recessed joint collar sits slightly darker for natural shadow depth inside bends
        if part == "body_collar":
            col = shade(col, 0.80)
        elif face == "down":
            col = shade(col, 0.86)
        elif face == "up":
            col = shade(col, 1.04)

        return shade(col, 1.0 + tile)

    return colour_painted


def workshop_look():
    """Workshop integration hook (tools/workshop.py snapshot / versions / angles) -> (bones, png_bytes, w, h)."""
    raw = build_bones()
    painter = make_python_painter(WORKSHOP_LOOK)
    painted, rows, w, h = paint_faces(raw, texels=2.0, colour=painter, world_coords=True)
    from PIL import Image
    im = Image.open(io.BytesIO(png(rows))).convert("RGB")
    buf = io.BytesIO()
    im.save(buf, "PNG", optimize=True, compress_level=9)
    return painted, buf.getvalue(), w, h


def export_viewer_bundle(out_path):
    """Exports Stage 4 JSON bundle with BOTH painted looks ('adult' + 'giant') + 'plain' on one shared geo!"""
    from PIL import Image

    raw = build_bones()
    clashes = face_clashes(raw)
    total_boxes = sum(len(b["cubes"]) for b in raw)

    # Paint all 3 looks on exact same UV layout (deterministic paint_faces order!)
    textures = {}
    painted_ref = None
    w = h = 0
    for look_key in ("adult", "giant", "plain"):
        painted, rows, lw, lh = paint_faces(raw, texels=2.0, colour=make_python_painter(look_key), world_coords=True)
        if painted_ref is None:
            painted_ref, w, h = painted, lw, lh
        im = Image.open(io.BytesIO(png(rows))).convert("RGB")
        buf = io.BytesIO()
        im.save(buf, "PNG", optimize=True, compress_level=9)
        textures[look_key] = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode("ascii")

    faces_order = ("east", "west", "up", "down", "south", "north")
    packed_bones = []
    for b in painted_ref:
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
        packed_bones.append([b["name"], b.get("parent"), b.get("pivot", [0, 0, 0]), b.get("rotation"), cc])

    payload = {
        "stage": "Stage 4 · Paint (Savanna Adult & Ancient River Giant)",
        "lengthBlocks": 8.0,
        "bonesCount": len(painted_ref),
        "totalBoxes": total_boxes,
        "clashes": len(clashes),
        "texW": w, "texH": h,
        "tex": textures["adult"],
        "textures": textures,
        "bones": packed_bones,
    }
    Path(out_path).write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    print(f"African Rock Python Stage 4: {len(painted_ref)} bones, {total_boxes}/400 boxes, "
          f"tex={w}x{h}, clashes={len(clashes)}, bundle={Path(out_path).stat().st_size} bytes")
    for k, uri in textures.items():
        print(f"   look '{k}': png_b64={len(uri)} chars")
    for cl in clashes[:10]:
        print("   CLASH:", cl)
    return payload


def export_game_assets():
    """Exports Stage 5 game assets into savanna/src/main/resources/assets/antcolonies/ via write_assets():
      - geo/entity/african_rock_python.geo.json (auto-converted via game_faces!)
      - textures/entity/african_rock_python.png (Look A: Savanna Adult)
      - textures/entity/african_rock_python_giant.png (Look B: Ancient River Giant)
      - animations/entity/african_rock_python.animation.json (12 Stage 5 clips)
      - body_plans/african_rock_python.json (legless family body plan)
    """
    from PIL import Image
    import african_rock_python_anims as py_anims

    raw = build_bones()
    clashes = face_clashes(raw)
    assert not clashes, f"Face clashes must be 0 before export: {clashes[:5]}"

    painted_adult, rows_adult, w, h = paint_faces(
        raw, texels=2.0, colour=make_python_painter("adult"), world_coords=True
    )
    _, rows_giant, _, _ = paint_faces(
        raw, texels=2.0, colour=make_python_painter("giant"), world_coords=True
    )

    def _opt_png(rows):
        im = Image.open(io.BytesIO(png(rows))).convert("RGB")
        buf = io.BytesIO()
        im.save(buf, "PNG", optimize=True, compress_level=9)
        return buf.getvalue()

    clips, speeds = py_anims.build_all_clips(raw)
    plan = py_anims.build_body_plan(raw, speeds)

    geo_data = geo(
        "african_rock_python", painted_adult, w, h,
        bounds=(9.0, 2.5, [0.0, 0.8, 0.0]),
    )
    anim_data = animations(clips)

    write_assets({
        "geo/entity/african_rock_python.geo.json": geo_data,
        "textures/entity/african_rock_python.png": _opt_png(rows_adult),
        "textures/entity/african_rock_python_giant.png": _opt_png(rows_giant),
        "animations/entity/african_rock_python.animation.json": anim_data,
        "body_plans/african_rock_python.json": plan,
    }, mod="savanna", faces=True)

    print(f"Exported african_rock_python: {len(painted_adult)} bones, "
          f"{sum(len(b['cubes']) for b in raw)}/400 boxes, tex={w}x{h}, "
          f"{len(clips)} clips, speeds={ {k: round(v, 2) for k, v in speeds.items()} }")
    return clips, speeds


def export_stage5_viewer_bundle(out_path):
    """Exports Stage 5 JSON bundle with BOTH painted looks ('adult' + 'giant') + 'plain'
    AND all 12 real exported Stage 5 clips (plus gait speeds) for the interactive 3D sidebar viewer!"""
    import african_rock_python_anims as py_anims
    payload = export_viewer_bundle(out_path)
    raw = build_bones()
    clips, speeds = py_anims.build_all_clips(raw)

    # Compact clip encoding: { name: { len, loop, stride, bones: { bname: { r: [[t,x,y,z],...], p: ..., s: ... } } } }
    packed_clips = {}
    for cname, cdata in clips.items():
        bones_out = {}
        for bname, chans in cdata.get("bones", {}).items():
            bo = {}
            for ch_full, ch_short in (("rotation", "r"), ("position", "p"), ("scale", "s")):
                if ch_full in chans:
                    keys = sorted(((float(k), v) for k, v in chans[ch_full].items()), key=lambda kv: kv[0])
                    # Trim unchanged constant channels only if equal to default ([0,0,0] or [1,1,1])
                    dflt = [1.0, 1.0, 1.0] if ch_short == "s" else [0.0, 0.0, 0.0]
                    if any(any(abs(a - b) > 1e-4 for a, b in zip(v, dflt)) for _, v in keys):
                        bo[ch_short] = [[round(t, 3), round(v[0], 2), round(v[1], 2), round(v[2], 2)] for t, v in keys]
            if bo:
                bones_out[bname] = bo
        loop_val = cdata.get("loop", False)
        packed_clips[cname] = {
            "len": round(float(cdata["animation_length"]), 3),
            "loop": "hold" if loop_val == "hold_on_last_frame" else bool(loop_val),
            "speed": round(speeds[cname], 3) if cname in speeds else 0.0,
            "bones": bones_out,
        }

    payload["stage"] = "Stage 5 · Animations & Game Assets (12 Clips · Legless Family)"
    payload["clips"] = packed_clips
    Path(out_path).write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    print(f"Stage 5 viewer bundle: {len(packed_clips)} clips packed -> {Path(out_path).stat().st_size} bytes")
    return payload


if __name__ == "__main__":
    if "--export" in sys.argv:
        export_game_assets()
    elif "--stage5-bundle" in sys.argv:
        scratch = Path(r"C:/Users/jfena/.gemini/antigravity/brain/81388cbd-f1fc-4c51-87d4-b89e1f18556e/scratch")
        scratch.mkdir(parents=True, exist_ok=True)
        export_stage5_viewer_bundle(scratch / "python_stage5_bundle.json")
    else:
        scratch = Path(r"C:/Users/jfena/.gemini/antigravity/brain/81388cbd-f1fc-4c51-87d4-b89e1f18556e/scratch")
        scratch.mkdir(parents=True, exist_ok=True)
        export_viewer_bundle(scratch / "python_stage4_bundle.json")
