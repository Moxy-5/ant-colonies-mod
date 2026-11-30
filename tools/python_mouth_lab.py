"""African Rock Python — 6-Variant Mouth B Creative Lab (tools/python_mouth_lab.py).

Evolves the user's favorite Mouth B direction into 6 genuinely distinct Minecraft-native
artistic explorations — all fang-free, anatomically grounded (plump pink gums, 6 dental rows,
vaulted palate, glottis breathing tube, organic gape cheeks), 100% solid opaque RGB
(BoneMeshTexturesTest-safe), 0 face clashes, and 0 closed-mouth leaks:

  - B1 · Minecraft-Native Crisp Voxel (4x texels matching head scales + chunkier voxel teeth)
  - B2 · Deep Crimson Vault (high-contrast dark wine-crimson interior + glowing coral gum arches)
  - B3 · Plush Fleshy Gum Sheaths (ultra-plump real-python gum pillows with barely-peeking glinting tips)
  - B4 · Smooth Double-Row Velcro Jaw (clean un-striped gums + bold iconic 4-row upper needle comb)
  - B5 · Integrated Voxel Gum-Comb (chunky tapered voxel tooth wedges fused into thick gums — Mojang feel!)
  - B6 · Warm Dusty-Rose Apex Hybrid (earthy terracotta-rose & plum throat harmonizing with savanna scales)

Run:
    python tools/python_mouth_lab.py
"""
import base64
import copy
import io
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (
    cube, rot_cube, paint_faces, png, face_clashes, mix, shade, smooth,
)
import african_rock_python_models as py_mod

Z_SHIFT = -55.32
Y_SHIFT = -0.16
HS = py_mod.HEAD_SCALE  # 0.85


def _hx(v):
    return v * HS


def _hy(v):
    return v + Y_SHIFT


def _hz(v):
    return v + Z_SHIFT


# ---------------------------------------------------------------------------
# Per-Variant Organic Mouth Palettes (100% Solid Opaque RGB!)
# ---------------------------------------------------------------------------
PALETTES = {
    # Standard lush salmon-pink python mucosa (used by B1, B3, B4, B5)
    "classic": {
        "palate":       (206, 132, 128),
        "palate_hi":    (226, 160, 154),
        "palate_deep":  (156, 80, 86),
        "gum":          (218, 138, 136),
        "gum_hi":       (232, 164, 158),
        "gum_pocket":   (174, 92, 96),
        "gum_valley":   (144, 68, 74),
        "throat_mid":   (126, 48, 56),
        "throat_deep":  (68, 22, 30),
        "gullet":       (34, 11, 16),
        "gape":         (192, 108, 110),
        "gape_fold":    (144, 68, 74),
        "glottis":      (220, 144, 142),
        "glottis_slit": (30, 12, 16),
        "tooth_tip":    (248, 243, 232),
        "tooth_mid":    (234, 224, 206),
        "tooth_root":   (218, 168, 162),
    },
    # B2: Deep dramatic wine-crimson vaulted interior + glowing pale-coral gum arches!
    "crimson_vault": {
        "palate":       (162, 74, 82),
        "palate_hi":    (186, 98, 104),
        "palate_deep":  (108, 36, 46),
        "gum":          (224, 154, 148),
        "gum_hi":       (238, 178, 170),
        "gum_pocket":   (168, 86, 92),
        "gum_valley":   (118, 44, 52),
        "throat_mid":   (96, 30, 40),
        "throat_deep":  (48, 14, 22),
        "gullet":       (24, 7, 12),
        "gape":         (168, 78, 86),
        "gape_fold":    (116, 44, 52),
        "glottis":      (214, 134, 130),
        "glottis_slit": (24, 8, 12),
        "tooth_tip":    (252, 248, 238),
        "tooth_mid":    (238, 228, 212),
        "tooth_root":   (222, 176, 168),
    },
    # B6: Warm earthy dusty-terracotta rose & plum-burgundy harmonizing with savanna gold/espresso scales!
    "warm_apex": {
        "palate":       (184, 114, 106),
        "palate_hi":    (204, 138, 128),
        "palate_deep":  (132, 66, 66),
        "gum":          (198, 128, 118),
        "gum_hi":       (214, 150, 138),
        "gum_pocket":   (148, 78, 76),
        "gum_valley":   (112, 50, 54),
        "throat_mid":   (104, 42, 48),
        "throat_deep":  (54, 18, 24),
        "gullet":       (28, 10, 14),
        "gape":         (172, 96, 92),
        "gape_fold":    (124, 58, 60),
        "glottis":      (198, 126, 118),
        "glottis_slit": (28, 12, 14),
        "tooth_tip":    (246, 238, 218),
        "tooth_mid":    (228, 214, 190),
        "tooth_root":   (204, 154, 142),
    },
}


# ---------------------------------------------------------------------------
# Smooth Continuous U-Arch Curves + Geometry Helpers
# ---------------------------------------------------------------------------
def _upper_outer_x(z):
    t = max(0.0, min(1.0, (z + 7.85) / 5.25))
    return 1.06 + 1.04 * (1.0 - (1.0 - t) ** 1.55)


def _lower_outer_x(z):
    t = max(0.0, min(1.0, (z + 7.65) / 5.10))
    return 0.96 + 0.94 * (1.0 - (1.0 - t) ** 1.55)


def _palatal_x(z):
    t = max(0.0, min(1.0, (z + 6.85) / 4.30))
    return 0.66 + 0.30 * t


def _arch_seg_cube(p0, p1, y0, y1, thick, part, texels=5.0, arch_tag="outer", side=1, extra_len=0.14):
    x0, z0 = p0
    x1, z1 = p1
    xm = (x0 + x1) * 0.5
    zm = (z0 + z1) * 0.5
    dx_w = _hx(x1 - x0)
    dz_w = z1 - z0
    length = math.hypot(dx_w, dz_w) + extra_len
    yaw_deg = math.degrees(math.atan2(dx_w, dz_w))
    hw = _hx(thick * 0.5)
    c = rot_cube(
        [_hx(xm) - hw, _hy(y0), _hz(zm) - length * 0.5],
        [_hx(xm) + hw, _hy(y1), _hz(zm) + length * 0.5],
        part,
        rotation=[0.0, round(yaw_deg, 2), 0.0],
        pivot=[_hx(xm), _hy((y0 + y1) * 0.5), _hz(zm)],
    )
    c["_texels"] = texels
    c["_arch"] = arch_tag
    c["_side"] = side
    c["_y0"] = y0
    c["_y1"] = y1
    return c


def _build_curved_rail(curve_fn, z_knots, y0, y1, thick, part, texels=5.0, arch_tag="outer", inset=0.0):
    out = []
    for s in (1, -1):
        for i in range(len(z_knots) - 1):
            za, zb = z_knots[i], z_knots[i + 1]
            xa = s * (curve_fn(za) - inset)
            xb = s * (curve_fn(zb) - inset)
            yn = 0.018 * (i % 2)
            out.append(_arch_seg_cube((xa, za), (xb, zb), y0 + yn, y1 + yn, thick, part,
                                      texels=texels, arch_tag=arch_tag, side=s))
    return out


def _premax_bridge(part, y0, y1, z0, z1, hw, texels=5.0):
    fp = cube([_hx(-hw), _hy(y0), _hz(z0)], [_hx(hw), _hy(y1), _hz(z1)], part)
    fp["_texels"] = texels
    fp["_arch"] = "premax"
    fp["_y0"] = y0
    fp["_y1"] = y1
    return fp


def _tooth_cube(x_loc, y_gum, z_loc, length, width_x, width_z, is_upper=True, angle_deg=30.0, part="tooth_voxel"):
    """Backward-curving ivory python tooth with configurable Minecraft-voxel chunkiness!"""
    hwx = width_x * 0.5
    hwz = width_z * 0.5
    if is_upper:
        y0, y1 = y_gum - length, y_gum + 0.09
        rot = [-angle_deg, 0.0, 0.0]
        piv = [_hx(x_loc), _hy(y_gum), _hz(z_loc)]
    else:
        y0, y1 = y_gum - 0.09, y_gum + length
        rot = [angle_deg, 0.0, 0.0]
        piv = [_hx(x_loc), _hy(y_gum), _hz(z_loc)]
    c = rot_cube(
        [_hx(x_loc - hwx), _hy(y0), _hz(z_loc - hwz)],
        [_hx(x_loc + hwx), _hy(y1), _hz(z_loc + hwz)],
        part, rotation=rot, pivot=piv,
    )
    c["_is_upper"] = is_upper
    c["_y_gum"] = _hy(y_gum)
    c["_tlen"] = length
    return c


# ---------------------------------------------------------------------------
# Upgraded Shared Interior (Full Pink Palate/Floor + Sculpted Tapered Gape Cheeks + Glottis)
# ---------------------------------------------------------------------------
def _shared_mouth_upper(organic_gape=True, deep_vault=False):
    c = []
    # Full tapered fleshy palate sitting cleanly below head_skin bottom (ZERO beige bleed!)
    p_front = cube([_hx(-1.72), _hy(1.64), _hz(-8.02)], [_hx(1.72), _hy(1.94), _hz(-6.60)], "mouth_palate")
    p_front["_texels"] = 4.0
    c.append(p_front)

    p_mid = cube([_hx(-2.14), _hy(1.62), _hz(-6.71)], [_hx(2.14), _hy(1.99), _hz(-4.55)], "mouth_palate")
    p_mid["_texels"] = 4.0
    c.append(p_mid)

    p_rear = cube([_hx(-2.34), _hy(1.61), _hz(-4.70)], [_hx(2.34), _hy(2.02), _hz(-1.35)], "mouth_palate")
    p_rear["_texels"] = 4.0
    c.append(p_rear)

    # Median palatal vault groove (wider & deeper on B2 for bold contrast!)
    gw = 0.62 if deep_vault else 0.49
    p_groove = cube([_hx(-gw), _hy(1.58), _hz(-7.20)], [_hx(gw), _hy(1.74), _hz(-1.75)], "mouth_palate_deep")
    p_groove["_texels"] = 4.5
    c.append(p_groove)

    # Deep recessed rear throat + darkest gullet core
    c.append(cube([_hx(-2.22), _hy(1.56), _hz(-2.15)], [_hx(2.22), _hy(2.94), _hz(0.72)], "mouth_throat"))
    c.append(cube([_hx(-1.56), _hy(1.69), _hz(-1.55)], [_hx(1.56), _hy(2.74), _hz(0.42)], "mouth_gullet"))

    # Upper jaw-corner gape folds (tapered inward slightly so it reads as soft curved cheek skin, not a wall!)
    for s in (1, -1):
        if organic_gape:
            ux0, ux1 = sorted((_hx(s * 1.94), _hx(s * 2.34)))
            g1 = rot_cube(
                [ux0, _hy(1.42), _hz(-2.32)], [ux1, _hy(2.38), _hz(-0.42)], "mouth_gape",
                rotation=[0.0, s * -6.0, s * 8.0], pivot=[_hx(s * 2.14), _hy(1.90), _hz(-1.35)],
            )
            g1["_texels"] = 4.0
            c.append(g1)
        else:
            ux0, ux1 = sorted((_hx(s * 1.92), _hx(s * 2.40)))
            g = cube([ux0, _hy(1.36), _hz(-2.38)], [ux1, _hy(2.44), _hz(-0.18)], "mouth_gape")
            g["_texels"] = 4.5
            c.append(g)
    return c


def _shared_mouth_lower(organic_gape=True):
    c = []
    # Continuous fleshy pink floor all the way into the throat (ZERO beige gap!)
    f_front = cube([_hx(-1.42), _hy(1.45), _hz(-7.96)], [_hx(1.42), _hy(1.68), _hz(-5.18)], "mouth_floor")
    f_front["_texels"] = 4.0
    c.append(f_front)

    f_mid = cube([_hx(-1.98), _hy(1.46), _hz(-5.30)], [_hx(1.98), _hy(1.70), _hz(-2.01)], "mouth_floor")
    f_mid["_texels"] = 4.0
    c.append(f_mid)

    f_back = cube([_hx(-2.26), _hy(1.44), _hz(-2.17)], [_hx(2.26), _hy(1.72), _hz(0.88)], "mouth_floor_rear")
    f_back["_texels"] = 4.0
    c.append(f_back)

    # Signature Python Glottis Breathing Tube with crisp dark vertical slit
    g_body = cube([_hx(-0.45), _hy(1.65), _hz(-5.25)], [_hx(0.45), _hy(1.95), _hz(-1.20)], "glottis")
    g_body["_texels"] = 5.5
    c.append(g_body)
    g_tip = rot_cube(
        [_hx(-0.34), _hy(1.74), _hz(-5.74)], [_hx(0.34), _hy(2.12), _hz(-4.52)], "glottis_tip",
        rotation=[6.0, 0.0, 0.0], pivot=[0.0, _hy(1.92), _hz(-5.08)],
    )
    g_tip["_texels"] = 7.0
    c.append(g_tip)

    # Lower stretched fleshy jaw-corner gape cheek membranes
    for s in (1, -1):
        if organic_gape:
            # Sleeker two-step organic stretched cheek web curving cleanly into the hinge!
            mx0, mx1 = sorted((_hx(s * 1.84), _hx(s * 2.22)))
            gm1 = rot_cube(
                [mx0, _hy(1.50), _hz(-2.05)], [mx1, _hy(3.16), _hz(0.18)], "mouth_gape",
                rotation=[-33.0, s * -5.0, s * -5.0], pivot=[_hx(s * 2.03), _hy(1.56), _hz(0.20)],
            )
            gm1["_texels"] = 4.0
            c.append(gm1)
            nx0, nx1 = sorted((_hx(s * 1.66), _hx(s * 2.02)))
            gm2 = rot_cube(
                [nx0, _hy(1.54), _hz(-1.45)], [nx1, _hy(2.84), _hz(0.42)], "mouth_gape_inner",
                rotation=[-28.0, s * -3.0, 0.0], pivot=[_hx(s * 1.84), _hy(1.58), _hz(0.30)],
            )
            gm2["_texels"] = 4.0
            c.append(gm2)
        else:
            mx0, mx1 = sorted((_hx(s * 1.82), _hx(s * 2.28)))
            gm = rot_cube(
                [mx0, _hy(1.48), _hz(-2.12)], [mx1, _hy(3.26), _hz(0.50)], "mouth_gape",
                rotation=[-33.0, 0.0, 0.0], pivot=[_hx(s * 2.05), _hy(1.56), _hz(0.25)],
            )
            gm["_texels"] = 4.5
            c.append(gm)
    return c


# ---------------------------------------------------------------------------
# 6 CREATIVE VARIATIONS OF MOUTH B (B1 .. B6)
# ---------------------------------------------------------------------------

def build_mouth_B1():
    """B1 · Minecraft-Native Crisp Voxel (4.5x matching head pixel scale + chunkier readable teeth!)
    Solves the 'HD micro-static noise' clash by matching pixel resolution to the skull and making
    plump rounded pink gum cushions + bolder, unmistakable Minecraft-scale backward-hooked teeth."""
    upper = _shared_mouth_upper(organic_gape=True)
    lower = _shared_mouth_lower(organic_gape=True)

    # Plump wide salmon-pink gum cushions painted at crisp 4.5x Minecraft-native pixel scale!
    upper.append(_premax_bridge("b1_gum_upper", 1.38, 1.72, -7.90, -7.46, hw=1.10, texels=4.5))
    upper.extend(_build_curved_rail(_upper_outer_x, (-7.75, -5.85, -4.10, -2.55),
                                    1.36, 1.70, thick=0.46, part="b1_gum_upper", texels=4.5))
    upper.extend(_build_curved_rail(_palatal_x, (-6.70, -4.60, -2.58),
                                    1.44, 1.71, thick=0.34, part="b1_gum_palatal", texels=4.5, arch_tag="palatal"))
    lower.extend(_build_curved_rail(_lower_outer_x, (-7.62, -5.75, -4.05, -2.50),
                                    1.64, 1.98, thick=0.42, part="b1_gum_lower", texels=4.5))

    # Chunkier, crisp Minecraft-scale backward-curved ivory teeth (0.21 px wide, zero hair-splinters!)
    for s in (1, -1):
        upper.append(_tooth_cube(s * 0.56, 1.44, -7.68, length=0.30, width_x=0.20, width_z=0.19, is_upper=True, angle_deg=30.0))
    for i, z in enumerate((-7.12, -6.22, -5.32, -4.42, -3.52)):
        tlen = 0.32 - 0.014 * i
        for s in (1, -1):
            upper.append(_tooth_cube(s * _upper_outer_x(z), 1.42, z, length=tlen, width_x=0.21, width_z=0.19,
                                     is_upper=True, angle_deg=32.0))
    # 3 crisp palatal accent hooks per side
    for z in (-6.05, -4.75, -3.45):
        for s in (1, -1):
            upper.append(_tooth_cube(s * _palatal_x(z), 1.49, z, length=0.24, width_x=0.18, width_z=0.17,
                                     is_upper=True, angle_deg=35.0))
    # 4 crisp lower jaw teeth per side
    for i, z in enumerate((-6.92, -5.82, -4.72, -3.62)):
        tlen = 0.28 - 0.010 * i
        for s in (1, -1):
            lower.append(_tooth_cube(s * _lower_outer_x(z), 1.92, z, length=tlen, width_x=0.20, width_z=0.18,
                                     is_upper=False, angle_deg=29.0))
    return upper, lower


def build_mouth_B2():
    """B2 · Deep Crimson Vault (Dramatic dark-wine vaulted palate + glowing coral gum arches!)
    Solves flat pastel-pink washout by deepening the roof & throat into rich wine-crimson so the
    plump pale-coral gum arches & crisp gleaming ivory teeth POP dramatically in-game."""
    upper = _shared_mouth_upper(organic_gape=True, deep_vault=True)
    lower = _shared_mouth_lower(organic_gape=True)

    # Plump glowing pale-coral gum arches framing the dark crimson vaulted palate!
    upper.append(_premax_bridge("b2_gum_upper", 1.38, 1.72, -7.90, -7.48, hw=1.10, texels=5.5))
    upper.extend(_build_curved_rail(_upper_outer_x, (-7.75, -5.85, -4.10, -2.55),
                                    1.36, 1.70, thick=0.44, part="b2_gum_upper", texels=5.5))
    # Subtle flush sculpted palatal ridge cushions (clean, low-profile so the dark vaulted dome shines!)
    upper.extend(_build_curved_rail(_palatal_x, (-6.65, -4.60, -2.60),
                                    1.49, 1.71, thick=0.30, part="b2_gum_palatal", texels=5.5, arch_tag="palatal"))
    lower.extend(_build_curved_rail(_lower_outer_x, (-7.62, -5.75, -4.05, -2.50),
                                    1.64, 1.97, thick=0.40, part="b2_gum_lower", texels=5.5))

    # Crisp bright-ivory outer rim teeth (6/side upper + 2 front + 5/side lower) popping off crimson throat!
    for s in (1, -1):
        upper.append(_tooth_cube(s * 0.54, 1.43, -7.68, length=0.31, width_x=0.18, width_z=0.18, is_upper=True, angle_deg=31.0))
    for i, z in enumerate((-7.15, -6.35, -5.55, -4.75, -3.95, -3.15)):
        tlen = 0.33 - 0.012 * i
        for s in (1, -1):
            upper.append(_tooth_cube(s * _upper_outer_x(z), 1.42, z, length=tlen, width_x=0.18, width_z=0.18,
                                     is_upper=True, angle_deg=33.0))
    for i, z in enumerate((-7.05, -6.12, -5.18, -4.24, -3.30)):
        tlen = 0.28 - 0.010 * i
        for s in (1, -1):
            lower.append(_tooth_cube(s * _lower_outer_x(z), 1.91, z, length=tlen, width_x=0.175, width_z=0.175,
                                     is_upper=False, angle_deg=30.0))
    return upper, lower


def build_mouth_B3():
    """B3 · Plush Fleshy Gum Sheaths + Glinting Buried Tips (Closest to real live Python sebae!)
    Extra-plump, seamless salmon-pink gum pillows covering ~80% of the teeth so only a subtle,
    organic serrated glint of curved ivory tips peeks from fleshy pink gum pockets."""
    upper = _shared_mouth_upper(organic_gape=True)
    lower = _shared_mouth_lower(organic_gape=True)

    # Extra-plump, soft pillowy salmon-pink gingival sheaths hugging the lip edge seamlessly!
    upper.append(_premax_bridge("b3_plush_gum", 1.32, 1.72, -7.92, -7.42, hw=1.14, texels=5.5))
    upper.extend(_build_curved_rail(_upper_outer_x, (-7.76, -5.85, -4.10, -2.52),
                                    1.30, 1.70, thick=0.52, part="b3_plush_gum", texels=5.5))
    upper.extend(_build_curved_rail(_palatal_x, (-6.72, -4.60, -2.55),
                                    1.40, 1.71, thick=0.38, part="b3_plush_palatal", texels=5.5, arch_tag="palatal"))
    lower.extend(_build_curved_rail(_lower_outer_x, (-7.64, -5.75, -4.05, -2.48),
                                    1.64, 2.02, thick=0.48, part="b3_plush_gum_low", texels=5.5))

    # Barely-peeking tiny curved ivory tips (only ~0.16 px protruding out of the plush pink pillows!)
    for s in (1, -1):
        upper.append(_tooth_cube(s * 0.56, 1.37, -7.68, length=0.22, width_x=0.16, width_z=0.15, is_upper=True, angle_deg=34.0))
    for i, z in enumerate((-7.12, -6.28, -5.44, -4.60, -3.76, -2.96)):
        tlen = 0.23 - 0.008 * i
        for s in (1, -1):
            upper.append(_tooth_cube(s * _upper_outer_x(z), 1.35, z, length=tlen, width_x=0.16, width_z=0.15,
                                     is_upper=True, angle_deg=35.0))
    for z in (-6.15, -4.95, -3.75):
        for s in (1, -1):
            upper.append(_tooth_cube(s * _palatal_x(z), 1.44, z, length=0.18, width_x=0.145, width_z=0.14,
                                     is_upper=True, angle_deg=38.0))
    for i, z in enumerate((-6.98, -6.02, -5.06, -4.10, -3.14)):
        tlen = 0.20 - 0.007 * i
        for s in (1, -1):
            lower.append(_tooth_cube(s * _lower_outer_x(z), 1.97, z, length=tlen, width_x=0.155, width_z=0.145,
                                     is_upper=False, angle_deg=32.0))
    return upper, lower


def build_mouth_B4():
    """B4 · Smooth Double-Row 'Velcro Jaw' (Zero stripe clutter on gums + iconic 4-row upper comb!)
    Keeps the pink gum arches 100% smooth, glossy, and softly shaded (no busy painted stripes!)
    so the signature double upper rows of uniform, bold backward-swept 3D voxel teeth shine cleanly."""
    upper = _shared_mouth_upper(organic_gape=True)
    lower = _shared_mouth_lower(organic_gape=True)

    # Clean, smooth sculpted fleshy pink gum cushions (ZERO painted stripe noise!)
    upper.append(_premax_bridge("b4_smooth_gum", 1.42, 1.72, -7.90, -7.46, hw=1.10, texels=4.0))
    upper.extend(_build_curved_rail(_upper_outer_x, (-7.75, -5.85, -4.10, -2.55),
                                    1.40, 1.70, thick=0.44, part="b4_smooth_gum", texels=4.0))
    upper.extend(_build_curved_rail(_palatal_x, (-6.70, -4.60, -2.55),
                                    1.46, 1.71, thick=0.34, part="b4_smooth_gum", texels=4.0, arch_tag="palatal"))
    lower.extend(_build_curved_rail(_lower_outer_x, (-7.62, -5.75, -4.05, -2.50),
                                    1.64, 1.94, thick=0.40, part="b4_smooth_gum", texels=4.0))

    # Bold, clean, sculptural Minecraft-voxel double upper comb (zero fangs — uniform predatory Velcro!)
    for s in (1, -1):
        upper.append(_tooth_cube(s * 0.48, 1.48, -7.70, length=0.36, width_x=0.19, width_z=0.18, is_upper=True, angle_deg=34.0))
        upper.append(_tooth_cube(s * 0.96, 1.48, -7.54, length=0.37, width_x=0.19, width_z=0.18, is_upper=True, angle_deg=35.0))
    for i, z in enumerate((-7.05, -6.28, -5.50, -4.72, -3.94, -3.16)):
        tlen = 0.38 - 0.015 * i
        for s in (1, -1):
            upper.append(_tooth_cube(s * _upper_outer_x(z), 1.46, z, length=tlen, width_x=0.19, width_z=0.18,
                                     is_upper=True, angle_deg=36.0))
    # Signature Twin Inner Palatal Row: 5 bold backward-swept hooks per side!
    for i, z in enumerate((-6.35, -5.52, -4.68, -3.85, -3.02)):
        tlen = 0.30 - 0.010 * i
        for s in (1, -1):
            upper.append(_tooth_cube(s * _palatal_x(z), 1.52, z, length=tlen, width_x=0.175, width_z=0.165,
                                     is_upper=True, angle_deg=40.0))
    # Lower dentary comb: 6 crisp backward-swept teeth per side!
    for i, z in enumerate((-7.12, -6.32, -5.52, -4.72, -3.92, -3.12)):
        tlen = 0.33 - 0.012 * i
        for s in (1, -1):
            lower.append(_tooth_cube(s * _lower_outer_x(z), 1.88, z, length=tlen, width_x=0.185, width_z=0.175,
                                     is_upper=False, angle_deg=32.0))
    return upper, lower


def build_mouth_B5():
    """B5 · Integrated Voxel 'Gum-Comb' (Chunky Minecraft/Alex's Mobs Sculpted Tooth Clusters!)
    Instead of thin floating sticks, fuses broad, overlapping stepped voxel tooth clusters directly
    into thick pink gums + subtly painted twin palatal tooth cushions. Pure Mojang-grade silhouette!"""
    upper = _shared_mouth_upper(organic_gape=True)
    lower = _shared_mouth_lower(organic_gape=True)

    # Thick sculpted pink gum arches
    upper.append(_premax_bridge("b5_gum_upper", 1.40, 1.72, -7.90, -7.44, hw=1.12, texels=4.5))
    upper.extend(_build_curved_rail(_upper_outer_x, (-7.75, -5.85, -4.10, -2.55),
                                    1.38, 1.70, thick=0.46, part="b5_gum_upper", texels=4.5))
    # Soft sculpted twin palatal cushions painted with subtle ivory palatal tooth-dots at 5x!
    upper.extend(_build_curved_rail(_palatal_x, (-6.68, -4.60, -2.58),
                                    1.44, 1.71, thick=0.34, part="b5_palatal_cushion", texels=5.0, arch_tag="palatal"))
    lower.extend(_build_curved_rail(_lower_outer_x, (-7.62, -5.75, -4.05, -2.50),
                                    1.64, 1.96, thick=0.44, part="b5_gum_lower", texels=4.5))

    # Broad, chunky, overlapping backward-raked Minecraft voxel tooth wedges (textured with twin micro-cusps
    # on each wedge so 5 chunky Minecraft boxes read like 15+ razor-crisp python teeth with ZERO thin sticks!)
    for s in (1, -1):
        c = _tooth_cube(s * 0.56, 1.46, -7.68, length=0.30, width_x=0.34, width_z=0.22,
                        is_upper=True, angle_deg=26.0, part="tooth_cluster")
        c["_texels"] = 5.5
        upper.append(c)
    for i, z in enumerate((-7.00, -5.98, -4.96, -3.94, -2.96)):
        tlen = 0.32 - 0.014 * i
        for s in (1, -1):
            c = _tooth_cube(s * _upper_outer_x(z), 1.44, z, length=tlen, width_x=0.22, width_z=0.46,
                            is_upper=True, angle_deg=28.0, part="tooth_cluster")
            c["_texels"] = 5.5
            upper.append(c)
    for i, z in enumerate((-6.85, -5.72, -4.60, -3.48)):
        tlen = 0.27 - 0.010 * i
        for s in (1, -1):
            c = _tooth_cube(s * _lower_outer_x(z), 1.90, z, length=tlen, width_x=0.21, width_z=0.44,
                            is_upper=False, angle_deg=26.0, part="tooth_cluster")
            c["_texels"] = 5.5
            lower.append(c)
    return upper, lower


def build_mouth_B6():
    """B6 · Warm Dusty-Rose Apex Hybrid (Richer earthy mouth palette harmonizing with savanna gold/brown!)
    Replaces bright bubblegum-pink with natural dusty-terracotta rose + deep plum throat, keeps the
    twin palatal rows subtly recessed in sculpted vaulted cushions, and uses sleek rhythmic outer teeth."""
    upper = _shared_mouth_upper(organic_gape=True, deep_vault=True)
    lower = _shared_mouth_lower(organic_gape=True)

    # Lush warm-rose sculpted gum arches painted at 5.5x (organic, zero candy-cane striping!)
    upper.append(_premax_bridge("b6_gum_upper", 1.38, 1.72, -7.90, -7.46, hw=1.10, texels=5.5))
    upper.extend(_build_curved_rail(_upper_outer_x, (-7.75, -5.85, -4.10, -2.55),
                                    1.36, 1.70, thick=0.45, part="b6_gum_upper", texels=5.5))
    upper.extend(_build_curved_rail(_palatal_x, (-6.70, -4.60, -2.58),
                                    1.45, 1.71, thick=0.33, part="b6_gum_palatal", texels=5.5, arch_tag="palatal"))
    lower.extend(_build_curved_rail(_lower_outer_x, (-7.62, -5.75, -4.05, -2.50),
                                    1.64, 1.97, thick=0.42, part="b6_gum_lower", texels=5.5))

    # Sleek rhythmic ivory outer teeth (subtle natural arch: slightly longer mid-front, zero fangs!)
    for s in (1, -1):
        upper.append(_tooth_cube(s * 0.56, 1.44, -7.68, length=0.29, width_x=0.185, width_z=0.18, is_upper=True, angle_deg=32.0))
    for i, z in enumerate((-7.12, -6.28, -5.44, -4.60, -3.76, -2.96)):
        tlen = 0.34 - 0.015 * i
        for s in (1, -1):
            upper.append(_tooth_cube(s * _upper_outer_x(z), 1.42, z, length=tlen, width_x=0.185, width_z=0.18,
                                     is_upper=True, angle_deg=34.0))
    # Delicate palatal 3D glints (3/side recessed softly along the vaulted roof)
    for z in (-6.05, -4.75, -3.45):
        for s in (1, -1):
            upper.append(_tooth_cube(s * _palatal_x(z), 1.50, z, length=0.21, width_x=0.16, width_z=0.15,
                                     is_upper=True, angle_deg=38.0))
    for i, z in enumerate((-7.00, -6.04, -5.08, -4.12, -3.16)):
        tlen = 0.28 - 0.010 * i
        for s in (1, -1):
            lower.append(_tooth_cube(s * _lower_outer_x(z), 1.91, z, length=tlen, width_x=0.18, width_z=0.175,
                                     is_upper=False, angle_deg=30.0))
    return upper, lower


MOUTH_VARIANTS = {
    "B1": (
        "B1 · Crisp Minecraft-Native Voxel",
        "Matches pixel density (4.5x) to the head scales so there's zero HD static, with plump pink gum cushions and chunkier, readable Minecraft-scale curved teeth.",
        build_mouth_B1,
        "classic",
    ),
    "B2": (
        "B2 · Deep Crimson Vault",
        "Darkens the vaulted palate & throat into rich wine-crimson so the glowing pale-coral gum arches and bright ivory tooth rows POP with dramatic contrast.",
        build_mouth_B2,
        "crimson_vault",
    ),
    "B3": (
        "B3 · Plush Fleshy Gum Sheaths",
        "Closest to a real live python: extra-plump seamless salmon-pink gum pillows burying ~80% of the teeth so only subtle glittering ivory tips peek from soft gum folds.",
        build_mouth_B3,
        "classic",
    ),
    "B4": (
        "B4 · Smooth Double-Row Velcro Jaw",
        "Zero painted stripe noise on the gums — clean glossy pink arches letting the iconic 4-row upper double-comb (outer + twin palatal hooks) read like crisp 3D geometry.",
        build_mouth_B4,
        "classic",
    ),
    "B5": (
        "B5 · Integrated Voxel Gum-Comb",
        "Replaces tiny thin tooth pegs with broader, sculpted Minecraft tooth-cluster wedges fused right into thick gums + painted palatal cushions — official Mojang/Alex's Mobs vibe!",
        build_mouth_B5,
        "classic",
    ),
    "B6": (
        "B6 · Warm Dusty-Rose Apex Hybrid",
        "Shifts from bubblegum-pink to earthy dusty-terracotta rose & deep plum throat that harmonizes with the golden-espresso savanna scales, with sleek rhythmic teeth & organic cheek folds.",
        build_mouth_B6,
        "warm_apex",
    ),
}


# ---------------------------------------------------------------------------
# Unified Organic Mouth Shader (100% Solid Opaque RGB!)
# ---------------------------------------------------------------------------
def _mouth_hash(x, y, z):
    v = math.sin(x * 19.19 + y * 47.73 + z * 31.41) * 43758.5453
    return v - math.floor(v)


def _paint_soft_gum_comb(box, coord, hy_loc, hx_loc, hz_loc, face, pal,
                         pitch=0.52, slant=0.65, is_upper=True, gum_cover=0.58,
                         subtle_palatal=False, dot_only=False):
    """Paints organic plush pink gums with delicate embedded ivory teeth (NO harsh candy-cane stripes!)."""
    y0 = box.get("_y0", 1.38)
    y1 = box.get("_y1", 1.72)
    y_gum = y1 if is_upper else y0
    y_tip = y0 if is_upper else y1
    span = y_tip - y_gum
    t_tip = max(0.0, min(1.0, (hy_loc - y_gum) / span)) if abs(span) > 1e-5 else 0.5

    c_shifted = coord - t_tip * (abs(span) * slant)
    phase = (c_shifted / pitch) % 1.0
    d_center = abs(phase - 0.5) * 2.0

    arch = box.get("_arch", "outer")
    if arch == "premax":
        lat_dist = abs(hz_loc - (-7.68)) / 0.22
    elif arch == "palatal":
        lat_dist = abs(abs(hx_loc) - _palatal_x(hz_loc)) / 0.16
    elif is_upper:
        lat_dist = abs(abs(hx_loc) - _upper_outer_x(hz_loc)) / 0.22
    else:
        lat_dist = abs(abs(hx_loc) - _lower_outer_x(hz_loc)) / 0.21

    # Biting edge (down on upper, up on lower): plump pink gum borders with a centered glittering line of ivory tips!
    if face in ("down", "up"):
        center_band = 0.42 if subtle_palatal else 0.46
        tooth_cut = 0.40 if dot_only else 0.48
        if lat_dist < center_band and d_center < tooth_cut:
            return mix(pal["tooth_tip"], pal["tooth_mid"], d_center * 0.55)
        if lat_dist < center_band + 0.22:
            return mix(pal["gum"], pal["gum_pocket"], 0.34 if d_center > tooth_cut else 0.14)
        return mix(pal["gum"], pal["gum_hi"], 0.18)

    # Side walls: soft scalloped plush pink gum cushion covering gum_cover of height!
    scallop = gum_cover + 0.06 * math.cos(phase * math.pi * 2.0)
    if t_tip < scallop:
        f_sc = 0.5 + 0.5 * math.cos(phase * math.pi * 2.0)
        col = mix(pal["gum"], pal["gum_hi"], (1.0 - t_tip / max(0.01, scallop)) * 0.28 + f_sc * 0.10)
        if t_tip > scallop - 0.12:
            col = mix(col, pal["gum_pocket"], 0.34)
        return col

    if dot_only:
        # B3 plush style: mostly soft pink gum edge with delicate tiny ivory tips glinting!
        u = (t_tip - scallop) / max(0.01, 1.0 - scallop)
        if d_center < 0.44 * (1.0 - u * 0.35):
            return mix(pal["tooth_root"], pal["tooth_tip"], smooth(u * 1.4))
        return mix(pal["gum"], pal["gum_pocket"], 0.45 + 0.25 * u)

    u = (t_tip - scallop) / max(0.01, 1.0 - scallop)
    tooth_hw = max(0.20, 0.62 * (1.0 - u * 0.48))
    if d_center < tooth_hw:
        return mix(pal["tooth_root"], pal["tooth_tip"], smooth(u * 1.5))
    return mix(pal["gum_pocket"], pal["gum_valley"], smooth(u * 0.72))


def make_mouth_lab_painter(pal_key="classic", look="adult"):
    base_painter = py_mod.make_python_painter(look)
    pal = PALETTES[pal_key]

    def colour(box, face, px, py, pz):
        part = box.get("_part", "")
        hz_loc = pz - Z_SHIFT
        hy_loc = py - Y_SHIFT
        hx_loc = px / HS
        ax = abs(hx_loc)
        grain = (_mouth_hash(math.floor(px * 2.6), math.floor(py * 2.6), math.floor(pz * 2.6)) - 0.5) * 0.06

        if part == "mouth_palate":
            depth = smooth((hz_loc + 7.9) / 6.6)
            fold = 0.5 + 0.5 * math.sin(ax * 5.2)
            col = mix(pal["palate"], pal["palate_hi"], fold * 0.22 * (1.0 - depth * 0.45))
            col = mix(col, pal["palate_deep"], depth * 0.44)
            return shade(col, 1.0 + grain)

        if part == "mouth_palate_deep":
            depth = smooth((hz_loc + 7.2) / 5.5)
            center = 1.0 - smooth(ax / 0.58)
            col = mix(pal["palate"], pal["palate_deep"], 0.48 + center * 0.36 + depth * 0.22)
            return shade(col, 1.0 + grain)

        if part == "mouth_throat":
            depth = smooth((hz_loc + 2.2) / 2.8)
            return shade(mix(pal["throat_mid"], pal["throat_deep"], depth), 1.0 + grain * 0.6)

        if part == "mouth_gullet":
            depth = smooth((hz_loc + 1.6) / 2.0)
            return mix(pal["throat_deep"], pal["gullet"], depth * 0.88)

        if part in ("mouth_gape", "mouth_gape_inner"):
            rib = 0.5 + 0.5 * math.sin(hz_loc * 5.5)
            depth = smooth((hz_loc + 2.2) / 2.6)
            base_g = pal["gape"] if part == "mouth_gape" else mix(pal["gape"], pal["gape_fold"], 0.35)
            col = mix(base_g, pal["gape_fold"], rib * 0.26 + depth * 0.38)
            return shade(col, 1.0 + grain)

        if part == "mouth_floor":
            depth = smooth((hz_loc + 7.8) / 6.8)
            mid_shadow = 1.0 - smooth(ax / 0.95)
            col = mix(pal["palate"], pal["palate_deep"], mid_shadow * 0.28 + depth * 0.34)
            return shade(col, 1.0 + grain)

        if part == "mouth_floor_rear":
            depth = smooth((hz_loc + 2.2) / 2.9)
            return shade(mix(pal["palate_deep"], pal["throat_deep"], depth * 0.86), 1.0 + grain * 0.7)

        if part == "glottis":
            crest = 1.0 - smooth(ax / 0.45)
            col = mix(pal["palate_deep"], pal["glottis"], 0.35 + crest * 0.65)
            if face == "up" and ax < 0.14:
                col = mix(col, pal["palate_hi"], 0.35)
            return shade(col, 1.0 + grain * 0.5)

        if part == "glottis_tip":
            if face in ("north", "up"):
                slit_w = 0.085 if face == "north" else 0.075
                in_z = (hz_loc < -5.14) if face == "up" else True
                in_y = (1.78 < hy_loc < 2.06) if face == "north" else True
                if ax < slit_w and in_z and in_y:
                    return pal["glottis_slit"]
                if ax < slit_w + 0.11 and in_z and in_y:
                    return pal["palate_hi"]
            return shade(pal["glottis"], 1.0 + grain * 0.5)

        if part == "tooth_voxel":
            y_gum = box.get("_y_gum", py)
            tlen = max(0.05, box.get("_tlen", 0.30))
            dist = (y_gum - py) if box.get("_is_upper", True) else (py - y_gum)
            u = max(0.0, min(1.0, dist / tlen))
            col = mix(pal["tooth_root"], pal["tooth_tip"], smooth(u * 1.55))
            return shade(col, 0.96 + 0.06 * u)

        if part == "tooth_cluster":
            # B5 sculpted Minecraft tooth cluster wedge: shades 2 clean twin ivory cusps separated by a soft gum groove!
            y_gum = box.get("_y_gum", py)
            tlen = max(0.05, box.get("_tlen", 0.30))
            dist = (y_gum - py) if box.get("_is_upper", True) else (py - y_gum)
            u = max(0.0, min(1.0, dist / tlen))
            # Subtle twin-tooth ridge shading along Z (or X on front)
            phase = ((hz_loc if abs(hx_loc) > 0.85 else hx_loc) / 0.24) % 1.0
            ridge = abs(phase - 0.5) * 2.0
            if u < 0.25:
                return mix(pal["gum"], pal["tooth_root"], u / 0.25)
            if ridge > 0.72 and u > 0.38:
                return mix(pal["tooth_mid"], pal["gum_pocket"], 0.48)
            return mix(pal["tooth_root"], pal["tooth_tip"], smooth(u * 1.35))

        if part == "b4_smooth_gum":
            # B4: 100% smooth, glossy sculpted pink gums with gentle scalloped warmth — ZERO stripe noise!
            sc = 0.5 + 0.5 * math.sin(hz_loc * 7.5)
            col = mix(pal["gum"], pal["gum_hi"], 0.20 + sc * 0.14)
            if face in ("down", "up"):
                col = mix(col, pal["gum_pocket"], 0.16)
            return shade(col, 1.0 + grain * 0.5)

        if part in ("b1_gum_upper", "b1_gum_lower", "b1_gum_palatal"):
            arch = box.get("_arch", "outer")
            coord = hx_loc if arch == "premax" else hz_loc
            return _paint_soft_gum_comb(box, coord, hy_loc, hx_loc, hz_loc, face, pal,
                                        pitch=0.56, slant=0.55, is_upper=(part != "b1_gum_lower"),
                                        gum_cover=0.56, subtle_palatal=(part == "b1_gum_palatal"))

        if part in ("b2_gum_upper", "b2_gum_lower", "b2_gum_palatal"):
            arch = box.get("_arch", "outer")
            coord = hx_loc if arch == "premax" else hz_loc
            return _paint_soft_gum_comb(box, coord, hy_loc, hx_loc, hz_loc, face, pal,
                                        pitch=0.48, slant=0.62, is_upper=(part != "b2_gum_lower"),
                                        gum_cover=0.54, subtle_palatal=(part == "b2_gum_palatal"))

        if part in ("b3_plush_gum", "b3_plush_gum_low", "b3_plush_palatal"):
            arch = box.get("_arch", "outer")
            coord = hx_loc if arch == "premax" else hz_loc
            return _paint_soft_gum_comb(box, coord, hy_loc, hx_loc, hz_loc, face, pal,
                                        pitch=0.46, slant=0.50, is_upper=(part != "b3_plush_gum_low"),
                                        gum_cover=0.68, subtle_palatal=(part == "b3_plush_palatal"),
                                        dot_only=True)

        if part in ("b5_gum_upper", "b5_gum_lower"):
            sc = 0.5 + 0.5 * math.sin(hz_loc * 6.5)
            col = mix(pal["gum"], pal["gum_hi"], 0.22 + sc * 0.14)
            if face in ("down", "up"):
                col = mix(col, pal["gum_pocket"], 0.22)
            return shade(col, 1.0 + grain * 0.5)

        if part == "b5_palatal_cushion":
            return _paint_soft_gum_comb(box, hz_loc, hy_loc, hx_loc, hz_loc, face, pal,
                                        pitch=0.48, slant=0.60, is_upper=True,
                                        gum_cover=0.62, subtle_palatal=True, dot_only=True)

        if part in ("b6_gum_upper", "b6_gum_lower", "b6_gum_palatal"):
            arch = box.get("_arch", "outer")
            coord = hx_loc if arch == "premax" else hz_loc
            return _paint_soft_gum_comb(box, coord, hy_loc, hx_loc, hz_loc, face, pal,
                                        pitch=0.48, slant=0.62, is_upper=(part != "b6_gum_lower"),
                                        gum_cover=0.60, subtle_palatal=(part == "b6_gum_palatal"),
                                        dot_only=(part == "b6_gum_palatal"))

        return base_painter(box, face, px, py, pz)

    return colour


# ---------------------------------------------------------------------------
# Assemble Head + Neck Stub with Swapped Mouth Variant (B1 .. B6)
# ---------------------------------------------------------------------------
OLD_MOUTH_PARTS = {"mouth_pink", "mouth_deep", "tooth"}


def build_head_with_mouth(style):
    full_bones = py_mod.build_bones()
    keep_names = {"neck_2", "neck_1", "head",
                  "brow_left", "eye_left", "pupil_left",
                  "brow_right", "eye_right", "pupil_right",
                  "jaw", "tongue_base", "tongue_fork"}
    bones = []
    for b in full_bones:
        if b["name"] in keep_names:
            b2 = copy.deepcopy(b)
            if b2["name"] == "neck_2":
                b2["parent"] = None
            bones.append(b2)

    upper_mouth, lower_mouth = MOUTH_VARIANTS[style][2]()
    for b in bones:
        if b["name"] == "head":
            b["cubes"] = [c for c in b["cubes"] if c.get("_part") not in OLD_MOUTH_PARTS]
            b["cubes"].extend(upper_mouth)
        elif b["name"] == "jaw":
            b["cubes"] = [c for c in b["cubes"] if c.get("_part") not in OLD_MOUTH_PARTS]
            b["cubes"].extend(lower_mouth)
    return bones, len(upper_mouth) + len(lower_mouth)


def check_closed_containment(bones):
    keep_ext = {"head_skin", "head_crown", "head_cheek", "head_lip", "brow_gold", "nostril",
                "jaw_cream", "belly", "eye_socket", "eye_iris", "pupil", "tongue"}
    leaks = []
    for b in bones:
        if b["name"] not in ("head", "jaw"):
            continue
        for c in b["cubes"]:
            part = c.get("_part", "")
            if part in keep_ext:
                continue
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            y_min = oy - Y_SHIFT
            y_max = oy + sy - Y_SHIFT
            z_min = oz - Z_SHIFT
            x_abs = max(abs(ox), abs(ox + sx)) / HS
            if y_min < 0.94:
                leaks.append(f"{b['name']}.{part}: y_min={y_min:.2f}")
            if y_max > 3.35:
                leaks.append(f"{b['name']}.{part}: y_max={y_max:.2f}")
            if z_min < -8.08:
                leaks.append(f"{b['name']}.{part}: z_min={z_min:.2f}")
            z_mid = (oz + sz * 0.5) - Z_SHIFT
            max_x = 1.74 if z_mid < -7.0 else (2.26 if z_mid < -5.0 else (2.68 if z_mid < -2.2 else 3.20))
            if x_abs > max_x:
                leaks.append(f"{b['name']}.{part}: |x|={x_abs:.2f} > {max_x:.2f} at z={z_mid:.2f}")
    return leaks


def build_lab_bundle():
    from PIL import Image

    full_body_count = sum(len(b["cubes"]) for b in py_mod.build_bones())
    old_mouth_count = sum(
        1 for b in py_mod.build_bones() if b["name"] in ("head", "jaw")
        for c in b["cubes"] if c.get("_part") in OLD_MOUTH_PARTS
    )
    body_minus_old_mouth = full_body_count - old_mouth_count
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

    variants = {}
    for st in ("B1", "B2", "B3", "B4", "B5", "B6"):
        title, desc, _, pal_key = MOUTH_VARIANTS[st]
        raw_bones, mouth_boxes = build_head_with_mouth(st)
        clashes = face_clashes(raw_bones)
        leaks = check_closed_containment(raw_bones)

        painted, rows, w, h = paint_faces(
            raw_bones, texels=2.5, colour=make_mouth_lab_painter(pal_key, "adult"), world_coords=True,
        )
        raw_png = png(rows)
        im = Image.open(io.BytesIO(raw_png)).convert("RGB")
        buf = io.BytesIO()
        im.save(buf, "PNG", optimize=True, compress_level=9)
        png_opt = buf.getvalue()
        uri = "data:image/png;base64," + base64.b64encode(png_opt).decode("ascii")

        proj_full = body_minus_old_mouth + mouth_boxes
        print(
            f"{st} ({title}): {mouth_boxes} mouth boxes "
            f"(proj full: {proj_full}/400), tex={w}x{h} ({len(png_opt)//1024} KB), "
            f"clashes={len(clashes)}, leaks={len(leaks)}"
        )
        for cl in clashes[:5]:
            print("   CLASH:", cl)
        for lk in leaks[:5]:
            print("   LEAK:", lk)

        variants[st] = {
            "key": st,
            "title": title,
            "desc": desc,
            "mouthBoxes": mouth_boxes,
            "projFullBoxes": proj_full,
            "clashes": len(clashes),
            "leaks": len(leaks),
            "texW": w,
            "texH": h,
            "tex": uri,
            "bones": [pack_bone(b) for b in painted],
        }

    return {"order": ["B1", "B2", "B3", "B4", "B5", "B6"], "variants": variants, "headCenter": [0.0, 2.1, -59.2]}


def main():
    scratch = Path(r"C:/Users/jfena/.gemini/antigravity/brain/81388cbd-f1fc-4c51-87d4-b89e1f18556e/scratch")
    scratch.mkdir(parents=True, exist_ok=True)
    bundle = build_lab_bundle()
    out_json = scratch / "python_mouth_lab_6_data.json"
    out_str = json.dumps(bundle, separators=(",", ":"))
    out_json.write_text(out_str, encoding="utf-8")
    print(f"Wrote 6-Variant Mouth Lab bundle: {len(out_str)//1024} KB -> {out_json}")


if __name__ == "__main__":
    main()
