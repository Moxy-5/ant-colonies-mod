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

    # 4. Approved Mouth B2 · Deep Crimson Vault (fang-free 6-row Python sebae anatomy:
    #    deep wine-crimson vaulted palate & throat, glowing pale-coral gum arches painted at 5.5x,
    #    organic 2-step gape cheek folds, glottis breathing tube, and uniform recurved ivory rim teeth!)
    def _upper_outer_x(z):
        t = max(0.0, min(1.0, (z + 7.85) / 5.25))
        return 1.06 + 1.04 * (1.0 - (1.0 - t) ** 1.55)

    def _lower_outer_x(z):
        t = max(0.0, min(1.0, (z + 7.65) / 5.10))
        return 0.96 + 0.94 * (1.0 - (1.0 - t) ** 1.55)

    def _palatal_x(z):
        t = max(0.0, min(1.0, (z + 6.85) / 4.30))
        return 0.66 + 0.30 * t

    def _curved_rail(curve_fn, z_knots, y0, y1, thick, part, texels=5.5, arch_tag="outer"):
        rails = []
        for s in (1, -1):
            for i in range(len(z_knots) - 1):
                za, zb = z_knots[i], z_knots[i + 1]
                xa, xb = s * curve_fn(za), s * curve_fn(zb)
                xm, zm = (xa + xb) * 0.5, (za + zb) * 0.5
                dx_w, dz_w = hx(xb - xa), zb - za
                length = math.hypot(dx_w, dz_w) + 0.14
                yaw_deg = math.degrees(math.atan2(dx_w, dz_w))
                hw = hx(thick * 0.5)
                yn = 0.018 * (i % 2)
                rc = rot_cube(
                    [hx(xm) - hw, hy(y0 + yn), hz(zm) - length * 0.5],
                    [hx(xm) + hw, hy(y1 + yn), hz(zm) + length * 0.5],
                    part, rotation=[0.0, round(yaw_deg, 2), 0.0],
                    pivot=[hx(xm), hy((y0 + y1) * 0.5 + yn), hz(zm)],
                )
                rc["_texels"] = texels
                rc["_arch"] = arch_tag
                rc["_y0"] = y0 + yn
                rc["_y1"] = y1 + yn
                rails.append(rc)
        return rails

    def _b2_tooth(x_loc, y_gum, z_loc, length, width, is_upper=True, angle_deg=31.0):
        hw = width * 0.5
        if is_upper:
            y0, y1 = y_gum - length, y_gum + 0.09
            rot = [-angle_deg, 0.0, 0.0]
        else:
            y0, y1 = y_gum - 0.09, y_gum + length
            rot = [angle_deg, 0.0, 0.0]
        tc = rot_cube(
            [hx(x_loc - hw), hy(y0), hz(z_loc - hw)],
            [hx(x_loc + hw), hy(y1), hz(z_loc + hw)],
            "tooth", rotation=rot, pivot=[hx(x_loc), hy(y_gum), hz(z_loc)],
        )
        tc["_is_upper"] = is_upper
        tc["_y_gum"] = hy(y_gum)
        tc["_tlen"] = length
        return tc

    # Full vaulted wine-crimson upper palate covering skull underside cleanly (ZERO beige bleed!)
    for xw, y0, y1, z0, z1, pt, tx in (
        (1.72, 1.64, 1.94, -8.02, -6.60, "mouth_palate", 4.0),
        (2.14, 1.62, 1.99, -6.71, -4.55, "mouth_palate", 4.0),
        (2.34, 1.61, 2.02, -4.70, -1.35, "mouth_palate", 4.0),
        (0.62, 1.58, 1.74, -7.20, -1.75, "mouth_palate_deep", 4.5),
    ):
        pc = cube([hx(-xw), hy(y0), hz(z0)], [hx(xw), hy(y1), hz(z1)], pt)
        pc["_texels"] = tx
        head_cubes.append(pc)
    # Deep crimson-burgundy throat cavity + darkest esophagus core
    head_cubes.append(cube([hx(-2.22), hy(1.56), hz(-2.15)], [hx(2.22), hy(2.94), hz(0.72)], "mouth_throat"))
    head_cubes.append(cube([hx(-1.56), hy(1.69), hz(-1.55)], [hx(1.56), hy(2.74), hz(0.42)], "mouth_gullet"))
    # Organic tapered upper jaw-corner gape folds
    for s in (1, -1):
        ux0, ux1 = sorted((hx(s * 1.94), hx(s * 2.34)))
        ug = rot_cube(
            [ux0, hy(1.42), hz(-2.32)], [ux1, hy(2.38), hz(-0.42)], "mouth_gape",
            rotation=[0.0, s * -6.0, s * 8.0], pivot=[hx(s * 2.14), hy(1.90), hz(-1.35)],
        )
        ug["_texels"] = 4.0
        head_cubes.append(ug)
    # Glowing pale-coral upper gum arches (outer U-arch + flush sculpted twin palatal ridges!)
    fp = cube([hx(-1.10), hy(1.38), hz(-7.90)], [hx(1.10), hy(1.72), hz(-7.48)], "gum_upper")
    fp["_texels"] = 5.5
    fp["_arch"] = "premax"
    fp["_y0"] = 1.38
    fp["_y1"] = 1.72
    head_cubes.append(fp)
    head_cubes.extend(_curved_rail(_upper_outer_x, (-7.75, -5.85, -4.10, -2.55), 1.36, 1.70, 0.44, "gum_upper", 5.5))
    head_cubes.extend(_curved_rail(_palatal_x, (-6.65, -4.60, -2.60), 1.49, 1.71, 0.30, "gum_palatal", 5.5, "palatal"))
    # Crisp bright-ivory fang-free outer upper rim teeth (2 front premaxillary + 6/side maxillary!)
    for s in (1, -1):
        head_cubes.append(_b2_tooth(s * 0.54, 1.43, -7.68, length=0.31, width=0.18, is_upper=True, angle_deg=31.0))
    for i, tz in enumerate((-7.15, -6.35, -5.55, -4.75, -3.95, -3.15)):
        tlen = 0.33 - 0.012 * i
        for s in (1, -1):
            head_cubes.append(_b2_tooth(s * _upper_outer_x(tz), 1.42, tz, length=tlen, width=0.18,
                                        is_upper=True, angle_deg=33.0))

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

    # 6. Wide-gape articulated lower jaw + Approved Mouth B2 lower vault, glottis tube, organic gape & rim teeth!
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
    ]
    # Continuous wine-crimson lower jaw floor bridging seamlessly into rear throat (ZERO beige gap!)
    for xw, y0, y1, z0, z1, pt in (
        (1.42, 1.45, 1.68, -7.96, -5.18, "mouth_floor"),
        (1.98, 1.46, 1.70, -5.30, -2.01, "mouth_floor"),
        (2.26, 1.44, 1.72, -2.17,  0.88, "mouth_floor_rear"),
    ):
        fc = cube([hx(-xw), hy(y0), hz(z0)], [hx(xw), hy(y1), hz(z1)], pt)
        fc["_texels"] = 4.0
        jaw_cubes.append(fc)
    # Signature Python Glottis Breathing Tube with crisp dark vertical slit on front tip!
    gb = cube([hx(-0.45), hy(1.65), hz(-5.25)], [hx(0.45), hy(1.95), hz(-1.20)], "glottis")
    gb["_texels"] = 5.5
    jaw_cubes.append(gb)
    gt = rot_cube(
        [hx(-0.34), hy(1.74), hz(-5.74)], [hx(0.34), hy(2.12), hz(-4.52)], "glottis_tip",
        rotation=[6.0, 0.0, 0.0], pivot=[0.0, hy(1.92), hz(-5.08)],
    )
    gt["_texels"] = 7.0
    jaw_cubes.append(gt)
    # 2-step organic stretched fleshy jaw-corner gape cheek webs
    for s in (1, -1):
        mx0, mx1 = sorted((hx(s * 1.84), hx(s * 2.22)))
        gm1 = rot_cube(
            [mx0, hy(1.50), hz(-2.05)], [mx1, hy(3.16), hz(0.18)], "mouth_gape",
            rotation=[-33.0, s * -5.0, s * -5.0], pivot=[hx(s * 2.03), hy(1.56), hz(0.20)],
        )
        gm1["_texels"] = 4.0
        jaw_cubes.append(gm1)
        nx0, nx1 = sorted((hx(s * 1.66), hx(s * 2.02)))
        gm2 = rot_cube(
            [nx0, hy(1.54), hz(-1.45)], [nx1, hy(2.84), hz(0.42)], "mouth_gape_inner",
            rotation=[-28.0, s * -3.0, 0.0], pivot=[hx(s * 1.84), hy(1.58), hz(0.30)],
        )
        gm2["_texels"] = 4.0
        jaw_cubes.append(gm2)
    # Glowing pale-coral lower gum arches + 5 crisp recurved ivory rim teeth per side!
    jaw_cubes.extend(_curved_rail(_lower_outer_x, (-7.62, -5.75, -4.05, -2.50), 1.64, 1.97, 0.40, "gum_lower", 5.5))
    for i, tz in enumerate((-7.05, -6.12, -5.18, -4.24, -3.30)):
        tlen = 0.28 - 0.010 * i
        for s in (1, -1):
            jaw_cubes.append(_b2_tooth(s * _lower_outer_x(tz), 1.91, tz, length=tlen, width=0.175,
                                       is_upper=False, angle_deg=30.0))
    out.append({"name": "jaw", "parent": "head", "pivot": jaw_piv, "cubes": jaw_cubes})

    # 7. Upgraded 4-Bone Sleek Forked Tongue (100% tucked inside closed mouth at rest; slides smoothly through rostral
    #    notch with fluid phase-lagged S-whip & actively splaying dark plum-to-obsidian forked tips!)
    tb_cubes = [cube([-0.14, hy(1.72), hz(-5.36)], [0.14, hy(1.84), hz(-2.36)], "tongue")]
    out.append({"name": "tongue_base", "parent": "jaw", "pivot": [0.0, hy(1.77), hz(-2.35)], "cubes": tb_cubes})

    tf_cubes = [cube([-0.10, hy(1.73), hz(-6.76)], [0.10, hy(1.83), hz(-5.30)], "tongue")]
    out.append({"name": "tongue_fork", "parent": "tongue_base", "pivot": [0.0, hy(1.78), hz(-5.32)], "cubes": tf_cubes})

    for s, side in ((1, "left"), (-1, "right")):
        x0_a, x1_a = sorted((0.00, s * 0.09))
        x0_b, x1_b = sorted((s * 0.015, s * 0.075))
        tip_cubes = [
            cube([x0_a, hy(1.74), hz(-7.52)], [x1_a, hy(1.82), hz(-6.70)], "tongue_tip"),
            cube([x0_b, hy(1.75), hz(-8.12)], [x1_b, hy(1.81), hz(-7.48)], "tongue_tip"),
        ]
        out.append({
            "name": f"tongue_tip_{side}",
            "parent": "tongue_fork",
            "pivot": [s * 0.035, hy(1.78), hz(-6.72)],
            "rotation": [0.0, s * 9.0, 0.0],
            "cubes": tip_cubes,
        })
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
    "nostril":          (22, 16, 12),     # recessed dark nostril / labial pit
    "mouth_pink":       (176, 98, 96),    # dusty-pink python palate & gums
    "mouth_deep":       (124, 58, 62),    # deep throat interior
    "mouth_palate":     (162, 74, 82),    # B2 wine-crimson vaulted palate
    "mouth_palate_deep":(108, 36, 46),    # B2 deep median palatal vault
    "mouth_throat":     (96, 30, 40),     # B2 deep burgundy throat
    "mouth_gullet":     (24, 7, 12),      # B2 deepest esophagus core
    "mouth_gape":       (168, 78, 86),    # B2 stretched jaw-corner cheek web
    "mouth_gape_inner": (132, 54, 62),    # B2 inner cheek fold
    "mouth_floor":      (162, 74, 82),    # B2 lower jaw floor
    "mouth_floor_rear": (76, 24, 32),     # B2 pharyngeal floor ramp
    "glottis":          (214, 134, 130),  # B2 raised glottis breathing tube
    "glottis_tip":      (214, 134, 130),  # B2 glottis tip nozzle
    "gum_upper":        (224, 154, 148),  # B2 glowing pale-coral gum arches
    "gum_palatal":      (224, 154, 148),  # B2 palatal gum ridges
    "gum_lower":        (224, 154, 148),  # B2 lower coral gum arches
    "tongue":           (68, 24, 34),     # authentic dark velvet plum-wine python tongue shaft
    "tongue_tip":       (20, 12, 17),     # glossy obsidian-black forked tips
    "tooth":            (252, 248, 238),  # bright recurved ivory python teeth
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

        # 1b. Approved Mouth B2 · Deep Crimson Vault (100% solid opaque RGB high-res interior shader!)
        if part in (
            "mouth_palate", "mouth_palate_deep", "mouth_throat", "mouth_gullet",
            "mouth_gape", "mouth_gape_inner", "mouth_floor", "mouth_floor_rear",
            "glottis", "glottis_tip", "gum_upper", "gum_palatal", "gum_lower", "tooth",
        ):
            hz_m = pz + 55.32
            hy_m = py + 0.16
            hx_m = px / HEAD_SCALE
            ax_m = abs(hx_m)
            # Slightly deeper weathered wine-crimson tone for the Ancient River Giant!
            dk = 0.90 if look == "giant" else 1.0
            mp = {
                "palate":       shade((162, 74, 82), dk),
                "palate_hi":    shade((186, 98, 104), dk),
                "palate_deep":  shade((108, 36, 46), dk),
                "gum":          shade((224, 154, 148), 0.94 if look == "giant" else 1.0),
                "gum_hi":       shade((238, 178, 170), 0.94 if look == "giant" else 1.0),
                "gum_pocket":   shade((168, 86, 92), dk),
                "gum_valley":   shade((118, 44, 52), dk),
                "throat_mid":   shade((96, 30, 40), dk),
                "throat_deep":  (48, 14, 22),
                "gullet":       (24, 7, 12),
                "gape":         shade((168, 78, 86), dk),
                "gape_fold":    shade((116, 44, 52), dk),
                "glottis":      shade((214, 134, 130), 0.95 if look == "giant" else 1.0),
                "glottis_slit": (24, 8, 12),
                "tooth_tip":    (246, 238, 220) if look == "giant" else (252, 248, 238),
                "tooth_mid":    (230, 218, 196) if look == "giant" else (238, 228, 212),
                "tooth_root":   (214, 166, 158) if look == "giant" else (222, 176, 168),
            }
            mg = (_hash3(math.floor(px * 2.6), math.floor(py * 2.6), math.floor(pz * 2.6)) - 0.5) * 0.06

            if part == "mouth_palate":
                depth = smooth((hz_m + 7.9) / 6.6)
                fold = 0.5 + 0.5 * math.sin(ax_m * 5.2)
                col = mix(mp["palate"], mp["palate_hi"], fold * 0.22 * (1.0 - depth * 0.45))
                return shade(mix(col, mp["palate_deep"], depth * 0.44), 1.0 + mg)
            if part == "mouth_palate_deep":
                depth = smooth((hz_m + 7.2) / 5.5)
                center = 1.0 - smooth(ax_m / 0.58)
                return shade(mix(mp["palate"], mp["palate_deep"], 0.48 + center * 0.36 + depth * 0.22), 1.0 + mg)
            if part == "mouth_throat":
                return shade(mix(mp["throat_mid"], mp["throat_deep"], smooth((hz_m + 2.2) / 2.8)), 1.0 + mg * 0.6)
            if part == "mouth_gullet":
                return mix(mp["throat_deep"], mp["gullet"], smooth((hz_m + 1.6) / 2.0) * 0.88)
            if part in ("mouth_gape", "mouth_gape_inner"):
                rib = 0.5 + 0.5 * math.sin(hz_m * 5.5)
                depth = smooth((hz_m + 2.2) / 2.6)
                bg = mp["gape"] if part == "mouth_gape" else mix(mp["gape"], mp["gape_fold"], 0.35)
                return shade(mix(bg, mp["gape_fold"], rib * 0.26 + depth * 0.38), 1.0 + mg)
            if part == "mouth_floor":
                depth = smooth((hz_m + 7.8) / 6.8)
                mid_s = 1.0 - smooth(ax_m / 0.95)
                return shade(mix(mp["palate"], mp["palate_deep"], mid_s * 0.28 + depth * 0.34), 1.0 + mg)
            if part == "mouth_floor_rear":
                return shade(mix(mp["palate_deep"], mp["throat_deep"], smooth((hz_m + 2.2) / 2.9) * 0.86), 1.0 + mg * 0.7)
            if part == "glottis":
                crest = 1.0 - smooth(ax_m / 0.45)
                col = mix(mp["palate_deep"], mp["glottis"], 0.35 + crest * 0.65)
                if face == "up" and ax_m < 0.14:
                    col = mix(col, mp["palate_hi"], 0.35)
                return shade(col, 1.0 + mg * 0.5)
            if part == "glottis_tip":
                if face in ("north", "up"):
                    slit_w = 0.085 if face == "north" else 0.075
                    in_z = (hz_m < -5.14) if face == "up" else True
                    in_y = (1.78 < hy_m < 2.06) if face == "north" else True
                    if ax_m < slit_w and in_z and in_y:
                        return mp["glottis_slit"]
                    if ax_m < slit_w + 0.11 and in_z and in_y:
                        return mp["palate_hi"]
                return shade(mp["glottis"], 1.0 + mg * 0.5)
            if part == "tooth":
                y_gum = box.get("_y_gum", py)
                tlen = max(0.05, box.get("_tlen", 0.30))
                dist = (y_gum - py) if box.get("_is_upper", True) else (py - y_gum)
                u = max(0.0, min(1.0, dist / tlen))
                return shade(mix(mp["tooth_root"], mp["tooth_tip"], smooth(u * 1.55)), 0.96 + 0.06 * u)

            # Glowing pale-coral gum arches painted with dense embedded backward-hooked ivory micro-teeth!
            is_upper = (part != "gum_lower")
            arch = box.get("_arch", "outer")
            coord = hx_m if arch == "premax" else hz_m
            y0, y1 = box.get("_y0", 1.38), box.get("_y1", 1.72)
            y_gum, y_tip = (y1, y0) if is_upper else (y0, y1)
            span = y_tip - y_gum
            t_tip = max(0.0, min(1.0, (hy_m - y_gum) / span)) if abs(span) > 1e-5 else 0.5
            c_sh = coord - t_tip * (abs(span) * 0.62)
            phase = (c_sh / 0.48) % 1.0
            d_cen = abs(phase - 0.5) * 2.0
            if arch == "premax":
                lat_d = abs(hz_m - (-7.68)) / 0.22
            elif arch == "palatal":
                t_p = max(0.0, min(1.0, (hz_m + 6.85) / 4.30))
                lat_d = abs(ax_m - (0.66 + 0.30 * t_p)) / 0.16
            elif is_upper:
                t_u = max(0.0, min(1.0, (hz_m + 7.85) / 5.25))
                lat_d = abs(ax_m - (1.06 + 1.04 * (1.0 - (1.0 - t_u) ** 1.55))) / 0.22
            else:
                t_l = max(0.0, min(1.0, (hz_m + 7.65) / 5.10))
                lat_d = abs(ax_m - (0.96 + 0.94 * (1.0 - (1.0 - t_l) ** 1.55))) / 0.21
            if face in ("down", "up"):
                cb = 0.42 if part == "gum_palatal" else 0.46
                if lat_d < cb and d_cen < 0.48:
                    return mix(mp["tooth_tip"], mp["tooth_mid"], d_cen * 0.55)
                if lat_d < cb + 0.22:
                    return mix(mp["gum"], mp["gum_pocket"], 0.34 if d_cen > 0.48 else 0.14)
                return mix(mp["gum"], mp["gum_hi"], 0.18)
            scallop = 0.54 + 0.06 * math.cos(phase * math.pi * 2.0)
            if t_tip < scallop:
                f_sc = 0.5 + 0.5 * math.cos(phase * math.pi * 2.0)
                col = mix(mp["gum"], mp["gum_hi"], (1.0 - t_tip / max(0.01, scallop)) * 0.28 + f_sc * 0.10)
                if t_tip > scallop - 0.12:
                    col = mix(col, mp["gum_pocket"], 0.34)
                return col
            u = (t_tip - scallop) / max(0.01, 1.0 - scallop)
            if d_cen < max(0.20, 0.62 * (1.0 - u * 0.48)):
                return mix(mp["tooth_root"], mp["tooth_tip"], smooth(u * 1.5))
            return mix(mp["gum_pocket"], mp["gum_valley"], smooth(u * 0.72))

        if part == "mouth_pink":
            return shade(PLAIN_COLORS["mouth_pink"], 1.0 + _scale_noise(px, py, pz, 0.7) * 0.5)
        if part == "mouth_deep":
            return PLAIN_COLORS["mouth_deep"]
        if part == "tongue":
            # Authentic Python sebae tongue: warm dark mulberry-crimson inside mouth -> dark velvet plum toward fork!
            hz_t = pz + 55.32
            f_fwd = smooth((-hz_t - 3.0) / 3.8)
            col = mix((122, 38, 48), (42, 18, 28), f_fwd)
            if face == "up":
                col = shade(col, 1.12)
            return col
        if part == "tongue_tip":
            # Sleek glossy obsidian-plum fading to jet-black forked tips!
            hz_t = pz + 55.32
            f_tip = smooth((-hz_t - 6.7) / 1.4)
            col = mix((34, 16, 24), (14, 10, 14), f_tip)
            if face == "up":
                col = shade(col, 1.16)
            return col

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
