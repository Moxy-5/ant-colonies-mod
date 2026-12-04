"""Picasso Shield Bug (Sphaerocoris annulus) — Model & 8-Variant Paint Builder.

Prey Insects Batch 1 (#2 of 3) — antcolonies:picasso_shield_bug (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.20 (80 model px = 1.0 real block, px = 0.0125 blocks/px).
Target drawn size:
  - Body length:   ~0.26 blocks (~21 px head to dome apex)
  - Dome width:    ~0.22 blocks (~17.5 px dome; ~0.32b across compact feet)
  - Height:        ~0.16 blocks (~13 px high-domed Easter-egg silhouette)

Shared-Geo 8 Polymorphic Pattern & Color Variants (all use ONE exact 102-box, 24-bone geo!):
  1. classic    — Classic Savanna Picasso (Chartreuse-lime, 11-ring 5-4-2 coral/turquoise ocelli)
  2. saffron    — Sunset Saffron (Sunflower-gold, linked crimson-ruby twin-ring totem & ink bridges)
  3. turquoise  — Turquoise Jewel (Electric teal-cerulean, central sunburst compass + radial jewel halo)
  4. ivory      — Ivory & Terracotta (Porcelain-cream, Ndebele geometric diamonds & stepped chevrons)
  5. crimson    — Crimson Hibiscus (Coral-scarlet, mirrored eclipse crescents + golden center rings)
  6. orchid     — Orchid Mosaic (Amethyst-lavender, Picasso stained-glass lead-lines w/ lime & aqua)
  7. mint       — Desert Mint (Pastel seafoam-mint, airy apricot/gold target constellation)
  8. obsidian   — Royal Obsidian Gold (Glossy jet-black pebble inlaid w/ glowing gold, coral & jade mask!)

Run:
    python tools/picasso_shield_bug_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png, face_clashes  # noqa: E402
from insect_prey_common import (  # noqa: E402
    dome_ring_z, oval_slab_y, radial_leg_3, radial_antenna_2,
    world_bounds, make_plain_painter, clamp_rgb,
)

MODEL_SCALE = 0.125  # 128.0 model px = 1.0 real block (~0.17b body — approved jewel-pebble prey scale!)
TEXELS = 4.0        # crisp high-density canvas (512x512) for razor-sharp geometric art!
WORKSHOP_LOOK = "rich"
VARIANT = "classic"

PLAIN_PALETTE = {
    "scutellum":    (118, 190, 74),
    "pronotum":     (146, 204, 78),
    "seam_collar":  (42, 46, 42),
    "rim":          (214, 198, 122),
    "belly":        (46, 52, 48),
    "head":         (104, 174, 68),
    "eye":          (22, 22, 26),
    "rostrum":      (72, 58, 48),
    "antenna":      (42, 44, 48),
    "leg_coxa":     (128, 76, 54),
    "leg_femur":    (178, 104, 66),
    "leg_tibia":    (84, 58, 46),
    "leg_tarsus":   (44, 38, 36),
    "leg_joint":    (132, 82, 54),
}

PICASSO_VARIANTS = [
    ("classic",   "1. Classic Savanna",   "Chartreuse-lime · 11-ring 5-4-2 coral & turquoise ocelli"),
    ("saffron",   "2. Sunset Saffron",    "Marigold-gold · Linked ruby-crimson bullseye totem"),
    ("turquoise", "3. Turquoise Jewel",   "Cerulean-teal · Central sunburst compass & jewel halo"),
    ("ivory",     "4. Ivory Terracotta",  "Porcelain-cream · Ndebele geometric diamonds & chevrons"),
    ("crimson",   "5. Crimson Hibiscus",  "Coral-scarlet · Mirrored eclipse crescents & gold rings"),
    ("orchid",    "6. Orchid Mosaic",     "Amethyst-plum · Stained-glass Picasso lead-line panes"),
    ("mint",      "7. Desert Mint",       "Seafoam-mint · Apricot & gold target constellation"),
    ("obsidian",  "8. Royal Obsidian",    "Glossy jet-black · Rare inlaid molten-gold & jade mask"),
]


def build_bones():
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0]}]
    y_belly = 2.8

    body_cubes = []
    oval_slab_y(body_cubes, y_belly, y_belly + 1.42, +0.4, 7.65, 8.95, "belly", jitter=0.1)
    oval_slab_y(body_cubes, y_belly + 1.26, y_belly + 2.38, +0.4, 8.55, 9.75, "rim", jitter=0.3)

    dome_ring_z(body_cubes, -8.6, -7.0, y_belly + 1.85, 4.85, 3.25, "pronotum", detail=3, jitter=0.1)
    dome_ring_z(body_cubes, -7.2, -5.2, y_belly + 1.92, 6.45, 4.95, "pronotum", detail=4, jitter=0.2)
    dome_ring_z(body_cubes, -5.4, -3.4, y_belly + 1.98, 7.75, 6.35, "pronotum", detail=4, jitter=0.3)
    dome_ring_z(body_cubes, -3.6, -1.9, y_belly + 2.02, 8.50, 7.25, "pronotum", detail=4, jitter=0.4)

    dome_ring_z(body_cubes, -2.1, -1.60, y_belly + 2.15, 8.40, 7.22, "seam_collar", detail=4, jitter=0.5)

    dome_ring_z(body_cubes, -1.8, +0.2, y_belly + 2.04, 8.68, 7.80, "scutellum", detail=4, jitter=0.6)
    dome_ring_z(body_cubes, +0.0, +2.4, y_belly + 2.04, 8.80, 8.22, "scutellum", detail=4, jitter=0.7)
    dome_ring_z(body_cubes, +2.2, +4.4, y_belly + 2.04, 8.60, 8.05, "scutellum", detail=4, jitter=0.8)
    dome_ring_z(body_cubes, +4.2, +6.2, y_belly + 2.04, 7.95, 7.40, "scutellum", detail=4, jitter=0.9)
    dome_ring_z(body_cubes, +6.0, +7.8, y_belly + 2.04, 6.85, 6.25, "scutellum", detail=4, jitter=1.0)
    dome_ring_z(body_cubes, +7.6, +9.2, y_belly + 2.04, 5.25, 4.65, "scutellum", detail=3, jitter=1.1)
    dome_ring_z(body_cubes, +9.0, +10.4, y_belly + 2.04, 3.15, 2.85, "scutellum", detail=3, jitter=1.2)

    bones.append({"name": "body", "parent": "root", "pivot": [0.0, y_belly + 3.2, +0.5], "cubes": body_cubes})

    head_piv = [0.0, y_belly + 3.4, -8.3]
    head_cubes = [
        rot_cube([-3.15, y_belly + 2.05, -10.35], [3.15, y_belly + 4.45, -8.05],
                 "head", rotation=[-18.0, 0.0, 0.0], pivot=head_piv),
        rot_cube([-1.95, y_belly + 2.15, -11.55], [1.95, y_belly + 3.85, -9.85],
                 "head", rotation=[-22.0, 0.0, 0.0], pivot=head_piv),
        rot_cube([-0.42, y_belly + 0.55, -10.35], [0.42, y_belly + 2.25, -9.35],
                 "rostrum", rotation=[38.0, 0.0, 0.0], pivot=[0.0, y_belly + 2.1, -9.8]),
    ]
    for s in (-1, 1):
        head_cubes.append(cube(
            [s * 3.05 - 0.68, y_belly + 2.85, -9.75],
            [s * 3.05 + 0.68, y_belly + 4.25, -8.40],
            "eye",
        ))
    bones.append({"name": "head", "parent": "body", "pivot": head_piv, "cubes": head_cubes})

    for side, s in (("l", 1), ("r", -1)):
        bones.extend(radial_antenna_2(
            f"antenna_{side}", s, "head",
            root_pt=[s * 1.90, y_belly + 2.60, -10.75],
            mid_pt=[s * 4.55, y_belly + 3.85, -13.65],
            tip_pt=[s * 6.40, y_belly + 2.95, -16.40],
            r1=0.34, r2=0.26, part="antenna",
        ))

    leg_specs = [
        (1, 3.80, y_belly + 0.85, -4.60, 10.90, -9.80, 0.48, 3.95, 0.80, 1.35, 0.68, 0.50, 0.40),
        (2, 4.60, y_belly + 0.85, +0.20, 12.60, +0.30, 0.50, 4.15, 0.80, 1.40, 0.72, 0.52, 0.40),
        (3, 4.30, y_belly + 0.85, +4.80, 11.70, +10.40, 0.50, 4.35, 0.82, 1.45, 0.76, 0.54, 0.42),
    ]
    for side, s in (("l", 1), ("r", -1)):
        for idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rm in leg_specs:
            bones.extend(radial_leg_3(
                f"leg_{side}{idx}", s, "body",
                hip=[s * hx, hy, hz],
                foot_xz=[s * fx, fz],
                knee_frac=kf, knee_y=ky,
                ankle_frac=af, ankle_y=ay,
                r_femur=rf, r_tibia=rt, r_tarsus=rm,
            ))

    return bones


# =============================================================================
# 8 POLYMORPHIC PATTERN & COLOR PAINTERS (All true 3D dome-mapped!)
# =============================================================================
_PLAIN_PAINTER = make_plain_painter(PLAIN_PALETTE)
_FACE_BIAS = {"up": 1.07, "down": 0.76, "north": 0.99, "south": 0.92, "east": 0.96, "west": 0.96}

C_INK = (22, 24, 28)

# 1. Classic Savanna 5-4-2 ring layout (exact approved coordinates!)
CLASSIC_RINGS = [
    ( 0.00, 10.6, +0.65, 1.55, 2.40, 1.48, "a"),
    (-3.75, 10.1, +0.60, 1.55, 2.40, 1.48, "b"),
    (+3.75, 10.1, +0.60, 1.55, 2.40, 1.48, "b"),
    (-7.35,  8.1, +0.95, 1.85, 1.55, 1.48, "a"),
    (+7.35,  8.1, +0.95, 1.85, 1.55, 1.48, "a"),
    (-2.25, 10.6, +4.10, 1.65, 2.50, 1.58, "a"),
    (+2.25, 10.6, +4.10, 1.65, 2.50, 1.58, "a"),
    (-6.45,  8.2, +4.45, 1.85, 1.55, 1.50, "b"),
    (+6.45,  8.2, +4.45, 1.85, 1.55, 1.50, "b"),
    (-2.45,  9.2, +7.55, 1.55, 2.10, 1.48, "b"),
    (+2.45,  9.2, +7.55, 1.55, 2.10, 1.48, "b"),
]

# 2. Sunset Saffron — Linked twin-ring totem layout
SAFFRON_RINGS = [
    ( 0.00, 10.8, +2.90, 2.15, 2.60, 2.05, "a"),  # big central sun medallion
    ( 0.00,  9.6, +7.25, 1.75, 2.10, 1.65, "b"),  # rear spine jewel
    (-4.55,  9.7, +0.75, 1.75, 2.20, 1.65, "b"),  # front-left/right twin
    (+4.55,  9.7, +0.75, 1.75, 2.20, 1.65, "b"),
    (-6.90,  8.1, +3.75, 1.85, 1.55, 1.55, "a"),  # mid-flank round bullseyes
    (+6.90,  8.1, +3.75, 1.85, 1.55, 1.55, "a"),
    (-4.25,  9.0, +6.95, 1.55, 1.90, 1.48, "a"),  # rear-flank twins
    (+4.25,  9.0, +6.95, 1.55, 1.90, 1.48, "a"),
]

# 3. Turquoise Jewel — Radial sunburst halo drops around central compass
TURQ_HALO = [
    (-4.45, 10.0, +0.25, 1.35, 2.00, 1.30, "a"),
    (+4.45, 10.0, +0.25, 1.35, 2.00, 1.30, "a"),
    (-7.05,  8.2, +2.65, 1.65, 1.50, 1.35, "b"),
    (+7.05,  8.2, +2.65, 1.65, 1.50, 1.35, "b"),
    (-6.00,  8.3, +5.95, 1.65, 1.55, 1.35, "a"),
    (+6.00,  8.3, +5.95, 1.65, 1.55, 1.35, "a"),
    (-2.25,  9.2, +7.95, 1.35, 1.85, 1.30, "b"),
    (+2.25,  9.2, +7.95, 1.35, 1.85, 1.30, "b"),
]

# 7. Desert Mint — Airy constellation (big + tiny nested target dots)
MINT_DOTS = [
    (-2.80, 10.7, +1.55, 1.85, 2.40, 1.78, "big"),
    (+2.80, 10.7, +1.55, 1.85, 2.40, 1.78, "big"),
    ( 0.00, 10.5, +4.95, 2.05, 2.50, 1.95, "big"),
    (-6.75,  8.2, +1.25, 1.45, 1.35, 1.25, "small"),
    (+6.75,  8.2, +1.25, 1.45, 1.35, 1.25, "small"),
    (-6.25,  8.2, +4.90, 1.55, 1.40, 1.35, "big"),
    (+6.25,  8.2, +4.90, 1.55, 1.40, 1.35, "big"),
    (-3.35,  9.1, +7.75, 1.25, 1.65, 1.20, "small"),
    (+3.35,  9.1, +7.75, 1.25, 1.65, 1.20, "small"),
    ( 0.00, 10.4, -0.45, 0.95, 1.60, 0.92, "tiny"),
    (-4.55,  9.8, +3.75, 0.95, 1.60, 0.92, "tiny"),
    (+4.55,  9.8, +3.75, 0.95, 1.60, 0.92, "tiny"),
]


def _nearest_ring(rings, x, y, z, face):
    best_d = 99.0
    best_tag = "a"
    for cx, cy_r, cz, rx, ry, rz, tag in rings:
        dy_t = (y - cy_r) / ry if (abs(cx) > 4.8 or face in ("east", "west", "north", "south")) else 0.0
        d = math.sqrt(((x - cx) / rx) ** 2 + ((z - cz) / rz) ** 2 + dy_t ** 2)
        if d < best_d:
            best_d = d
            best_tag = tag
    return best_d, best_tag


def _paint_common_parts(part, face, x, y, z, fb, n_fine, theme):
    """Shared crisp head, eye, notched rim, belly, antennae & leg painter parameterized by variant theme."""
    ink = theme["ink"]
    if part == "eye":
        if face in ("north", "east", "west", "up") and y > 6.45 and z < -9.15:
            return (244, 248, 244)
        return clamp_rgb(shade(theme.get("eye", (20, 22, 26)), fb))

    if part == "seam_collar":
        return clamp_rgb(shade(theme.get("seam", ink), fb))

    if part == "rim":
        ang = math.atan2(x, z - 0.5)
        tick = math.sin(ang * theme.get("rim_freq", 9.0))
        col = theme["rim_tick"] if tick > 0.42 else theme["rim_base"]
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "head":
        col = theme["head_base"]
        ax = abs(x)
        if 0.42 < ax < 1.12 and face in ("up", "north"):
            col = theme["head_stripe"]
        elif ax <= 0.42 and z < -9.4:
            col = theme["head_nose"]
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "belly":
        col = mix(theme["belly"], (70, 74, 72), 0.18 * n_fine)
        return clamp_rgb(shade(col, fb))

    if part in ("antenna", "rostrum"):
        return clamp_rgb(shade(mix(ink, theme["leg_femur"], 0.22), fb))

    if part in ("leg_coxa", "leg_femur"):
        col = mix(theme["leg_femur"], theme["accent1"], 0.16 * n_fine)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))
    if part == "leg_joint":
        return clamp_rgb(shade(theme["leg_joint"], fb))
    if part == "leg_tibia":
        return clamp_rgb(shade(mix(theme["leg_dark"], theme["leg_femur"], 0.28), fb * (0.95 + 0.10 * n_fine)))
    if part == "leg_tarsus":
        return clamp_rgb(shade(theme["leg_dark"], fb))
    return None


def _spec_gloss(col, x, y, z, highlight=(240, 250, 226), strength=0.24):
    spec = math.hypot((x + 1.8) / 3.0, (z - 0.6) / 2.8)
    if spec < 1.0 and y > 11.3:
        return mix(col, highlight, (1.0 - spec) * strength)
    return col


# Variant Theme Tables
THEMES = {
    "classic": dict(
        ink=C_INK, seam=C_INK,
        base_lo=(74, 152, 66), base_mid=(112, 194, 68), base_hi=(136, 214, 72),
        pron_lo=(112, 194, 68), pron_hi=(186, 224, 78),
        accent1=(226, 86, 52), accent2=(72, 214, 178), accent3=(186, 224, 78),
        rim_base=(232, 218, 134), rim_tick=C_INK,
        head_base=(136, 204, 72), head_stripe=C_INK, head_nose=(226, 86, 52),
        belly=(36, 42, 40), leg_femur=(194, 102, 62), leg_joint=(156, 72, 46), leg_dark=(42, 34, 32),
    ),
    "saffron": dict(
        ink=C_INK, seam=C_INK,
        base_lo=(206, 128, 32), base_mid=(240, 176, 46), base_hi=(252, 206, 72),
        pron_lo=(234, 162, 40), pron_hi=(252, 212, 86),
        accent1=(198, 42, 38), accent2=(252, 240, 196), accent3=(234, 114, 34),
        rim_base=(252, 226, 136), rim_tick=(156, 34, 28),
        head_base=(238, 172, 48), head_stripe=C_INK, head_nose=(198, 42, 38),
        belly=(44, 30, 24), leg_femur=(184, 76, 36), leg_joint=(134, 48, 24), leg_dark=(46, 26, 20),
    ),
    "turquoise": dict(
        ink=(16, 24, 34), seam=(16, 24, 34),
        base_lo=(24, 126, 152), base_mid=(48, 186, 196), base_hi=(96, 224, 222),
        pron_lo=(38, 168, 184), pron_hi=(116, 232, 224),
        accent1=(218, 234, 74), accent2=(236, 84, 114), accent3=(250, 246, 186),
        rim_base=(186, 242, 226), rim_tick=(16, 24, 34),
        head_base=(56, 192, 196), head_stripe=(16, 24, 34), head_nose=(218, 234, 74),
        belly=(22, 34, 42), leg_femur=(46, 118, 134), leg_joint=(30, 86, 102), leg_dark=(22, 34, 44),
    ),
    "ivory": dict(
        ink=(30, 32, 42), seam=(30, 32, 42),
        base_lo=(196, 178, 146), base_mid=(232, 218, 188), base_hi=(246, 238, 214),
        pron_lo=(224, 206, 174), pron_hi=(246, 236, 210),
        accent1=(194, 78, 42), accent2=(216, 154, 48), accent3=(72, 146, 134),
        rim_base=(216, 154, 48), rim_tick=(30, 32, 42),
        head_base=(232, 218, 188), head_stripe=(30, 32, 42), head_nose=(194, 78, 42),
        belly=(48, 40, 36), leg_femur=(164, 74, 42), leg_joint=(120, 52, 30), leg_dark=(42, 34, 34),
    ),
    "crimson": dict(
        ink=C_INK, seam=C_INK,
        base_lo=(172, 42, 48), base_mid=(224, 72, 64), base_hi=(244, 108, 86),
        pron_lo=(214, 68, 60), pron_hi=(246, 128, 92),
        accent1=(248, 204, 66), accent2=(74, 214, 182), accent3=(252, 236, 176),
        rim_base=(248, 204, 66), rim_tick=C_INK,
        head_base=(224, 78, 66), head_stripe=C_INK, head_nose=(248, 204, 66),
        belly=(46, 24, 28), leg_femur=(146, 48, 44), leg_joint=(108, 32, 30), leg_dark=(38, 22, 24),
    ),
    "orchid": dict(
        ink=(24, 18, 38), seam=(24, 18, 38),
        base_lo=(104, 58, 148), base_mid=(152, 92, 198), base_hi=(192, 136, 230),
        pron_lo=(142, 84, 188), pron_hi=(198, 148, 236),
        accent1=(194, 234, 78), accent2=(82, 222, 210), accent3=(246, 166, 98),
        rim_base=(226, 198, 246), rim_tick=(24, 18, 38),
        head_base=(164, 108, 208), head_stripe=(24, 18, 38), head_nose=(194, 234, 78),
        belly=(34, 24, 46), leg_femur=(126, 72, 158), leg_joint=(86, 46, 114), leg_dark=(32, 22, 44),
    ),
    "mint": dict(
        ink=(34, 40, 38), seam=(34, 40, 38),
        base_lo=(112, 186, 156), base_mid=(154, 224, 192), base_hi=(192, 242, 216),
        pron_lo=(146, 218, 184), pron_hi=(198, 244, 218),
        accent1=(242, 132, 86), accent2=(244, 198, 72), accent3=(252, 244, 212),
        rim_base=(244, 218, 156), rim_tick=(34, 40, 38),
        head_base=(162, 226, 194), head_stripe=(34, 40, 38), head_nose=(242, 132, 86),
        belly=(44, 54, 50), leg_femur=(204, 124, 82), leg_joint=(162, 90, 56), leg_dark=(48, 42, 38),
    ),
    "obsidian": dict(
        ink=(246, 196, 62), seam=(246, 196, 62),  # INVERTED! Molten gold ink on glossy jet-black pebble!
        base_lo=(20, 24, 30), base_mid=(30, 36, 44), base_hi=(46, 60, 70),
        pron_lo=(24, 30, 38), pron_hi=(44, 58, 68),
        accent1=(246, 196, 62), accent2=(64, 216, 156), accent3=(234, 84, 56),
        rim_base=(246, 196, 62), rim_tick=(26, 30, 36),
        head_base=(32, 38, 46), head_stripe=(246, 196, 62), head_nose=(64, 216, 156),
        belly=(22, 24, 28), leg_femur=(188, 134, 42), leg_joint=(234, 182, 58), leg_dark=(32, 30, 28),
    ),
}


def make_picasso_painter(variant="classic"):
    """Returns a pixel-art painter function for any of the 8 Picasso Shield Bug variants."""
    T = THEMES[variant]

    def paint(box, face, x, y, z):
        part = box.get("_part", "")
        fb = _FACE_BIAS.get(face, 1.0)
        gx, gy, gz = int(math.floor(x * 3.0)), int(math.floor(y * 3.0)), int(math.floor(z * 3.0))
        n_fine = hash3(gx, gy, gz)

        common = _paint_common_parts(part, face, x, y, z, fb, n_fine, T)
        if common is not None:
            return common

        ax = abs(x)
        crown = smooth((y - 6.0) / 6.8)
        ink = T["ink"]

        # =====================================================================
        # UNIFIED SCUTELLUM DOME (Each variant has its own signature pattern!)
        # =====================================================================
        if part == "scutellum":
            col = mix(T["base_lo"], mix(T["base_mid"], T["base_hi"], crown), 0.35 + 0.65 * crown)

            # --- 1. CLASSIC SAVANNA: 5-4-2 Eleven Black-Ringed Picasso Ocelli ---
            if variant == "classic":
                d, tag = _nearest_ring(CLASSIC_RINGS, x, y, z, face)
                if d <= 1.06:
                    if d >= 0.66:
                        col = ink
                    elif d >= 0.40:
                        col = T["accent1"] if tag == "a" else T["accent3"]
                    else:
                        col = T["accent2"] if tag == "b" else mix(T["accent3"], T["accent1"], 0.25)
                else:
                    if 2.1 < z < 2.55 and ax < 0.42 and y > 9.5:
                        col = ink
                    elif 5.65 < z < 6.05 and ax < 0.42 and y > 9.2:
                        col = ink
                    elif z > 9.35 and ax < 1.35 and y > 6.2:
                        col = mix(T["accent3"], T["accent1"], 0.55)
                if d > 0.66:
                    col = _spec_gloss(col, x, y, z)

            # --- 2. SUNSET SAFFRON: Linked Twin-Ring Totem w/ Tribal Spine Bridges ---
            elif variant == "saffron":
                d, tag = _nearest_ring(SAFFRON_RINGS, x, y, z, face)
                if d <= 1.06:
                    if d >= 0.70:
                        col = ink
                    elif d >= 0.38:
                        col = T["accent1"] if tag == "a" else T["accent3"]
                    else:
                        col = T["accent2"]
                else:
                    # Sleek black tribal ink bridges linking the totem spine & cross-bars!
                    if ax < 0.45 and -1.5 < z < 8.8 and y > 8.2:
                        col = ink
                    elif abs(z - 2.90) < 0.44 and ax < 5.2 and y > 8.4:
                        col = ink
                    elif z > 9.1 and ax < 1.8 and y > 6.0:
                        col = T["accent1"]
                if d > 0.70:
                    col = _spec_gloss(col, x, y, z, (255, 246, 206), 0.22)

            # --- 3. TURQUOISE JEWEL: Central Sunburst Compass + Radial Jewel Halo ---
            elif variant == "turquoise":
                # Large central sunburst medallion at (0, 10.7, +3.45)
                dc = math.hypot(x / 3.10, (z - 3.45) / 2.95)
                ang = math.atan2(x, z - 3.45)
                ray = abs(math.cos(ang * 4.0))
                if dc <= 1.05 and y > 8.8:
                    if dc > 0.76:
                        col = ink
                    elif dc > 0.46:
                        col = T["accent1"] if ray > 0.55 else T["accent2"]
                    elif dc > 0.24:
                        col = ink
                    else:
                        col = T["accent3"]
                else:
                    d, tag = _nearest_ring(TURQ_HALO, x, y, z, face)
                    if d <= 1.04:
                        if d >= 0.62:
                            col = ink
                        else:
                            col = T["accent1"] if tag == "a" else T["accent2"]
                    elif dc < 1.38 and ray > 0.90 and y > 9.0:
                        col = ink  # delicate sunburst compass rays!
                col = _spec_gloss(col, x, y, z, (220, 252, 250), 0.25)

            # --- 4. IVORY TERRACOTTA: Ndebele Geometric Diamonds & Stepped Chevrons ---
            elif variant == "ivory":
                # Center twin bold geometric diamonds (L1 Manhattan distance!) at z=+1.6 & z=+6.0
                d1 = abs(x) / 3.6 + abs(z - 1.65) / 3.1
                d2 = abs(x) / 3.2 + abs(z - 6.25) / 2.7
                # Flank diamonds at (±6.6, 8.2, +3.85)
                df = abs(ax - 6.65) / 2.3 + abs(z - 3.85) / 2.2 + (abs(y - 8.2) / 2.0 if face in ("east", "west") else 0.0)
                dm = min(d1, d2, df)
                if dm <= 1.04:
                    if dm >= 0.76:
                        col = ink
                    elif dm >= 0.46:
                        col = T["accent1"] if dm == d1 or dm == df else T["accent2"]
                    elif dm >= 0.24:
                        col = ink
                    else:
                        col = T["accent3"]
                else:
                    # Crisp stepped African chevron framing front & rear borders!
                    chev = abs((z - 0.55 * ax) - (-1.45))
                    if chev < 0.45 and y > 7.5:
                        col = ink
                    elif z > 8.95 and y > 6.0:
                        col = T["accent1"] if int(math.floor(ax * 1.1)) % 2 == 0 else ink
                col = _spec_gloss(col, x, y, z, (255, 252, 240), 0.20)

            # --- 5. CRIMSON HIBISCUS: Mirrored Eclipse Crescents & Golden Center Rings ---
            elif variant == "crimson":
                # Two center golden eclipse rings along spine
                r1 = math.hypot(x / 1.95, (z - 1.25) / 1.85)
                r2 = math.hypot(x / 1.95, (z - 5.95) / 1.85)
                rc = min(r1, r2)
                # Mirrored dramatic crescent moons on left & right domes!
                m_out = math.hypot((ax - 4.75) / 2.65, (z - 3.65) / 3.55)
                m_in  = math.hypot((ax - 3.65) / 2.10, (z - 3.65) / 2.75)
                flank_ok = (y > 6.8)
                if rc <= 1.04 and y > 8.6:
                    if rc >= 0.68:
                        col = ink
                    elif rc >= 0.36:
                        col = T["accent1"]
                    else:
                        col = T["accent2"]
                elif m_out <= 1.04 and m_in >= 0.88 and flank_ok:
                    # Bold black-bordered golden crescent moon!
                    edge = min(1.04 - m_out, m_in - 0.88)
                    col = ink if edge < 0.20 else T["accent1"]
                elif math.hypot((ax - 5.95) / 1.45, (z - 0.45) / 1.25) < 0.95 and y > 7.4:
                    dd = math.hypot((ax - 5.95) / 1.45, (z - 0.45) / 1.25)
                    col = ink if dd > 0.56 else T["accent2"]
                elif math.hypot((ax - 5.15) / 1.35, (z - 7.45) / 1.25) < 0.95 and y > 7.2:
                    dd = math.hypot((ax - 5.15) / 1.35, (z - 7.45) / 1.25)
                    col = ink if dd > 0.56 else T["accent2"]
                col = _spec_gloss(col, x, y, z, (255, 224, 210), 0.24)

            # --- 6. ORCHID MOSAIC: Bold Picasso Stained-Glass Lead-Line Panes ---
            elif variant == "orchid":
                # Curved stained-glass lead lines dividing the dome into vibrant geometric facets!
                # Concentric arcs + radial spokes -> clean symmetric modern art!
                rr = math.hypot(x * 0.92, (z - 3.35) * 0.95)
                ang = math.atan2(ax, z - 3.35)
                on_arc = (abs(rr - 2.45) < 0.44 or abs(rr - 5.35) < 0.44) and y > 6.6
                on_spoke = (abs(ang - 0.72) < 0.12 or abs(ang - 1.57) < 0.11 or abs(ang - 2.38) < 0.12) and rr > 2.35 and y > 6.6
                on_spine = (ax < 0.38 and rr > 2.35 and y > 7.2)
                if on_arc or on_spoke or on_spine:
                    col = ink
                elif rr < 2.15 and y > 9.0:
                    col = T["accent1"] if rr > 0.95 else T["accent2"]
                elif rr < 5.10 and y > 7.0:
                    # Alternating stained-glass panes!
                    sec = int(math.floor(ang / 0.78))
                    col = T["accent2"] if sec % 3 == 0 else (T["accent3"] if sec % 3 == 1 else mix(T["base_mid"], T["base_hi"], 0.6))
                else:
                    sec = int(math.floor(ang / 0.78))
                    if sec % 2 == 0 and y > 6.6:
                        col = (218, 78, 176)  # vibrant orchid-magenta stained glass (no muddy purple+lime gray!)
                col = _spec_gloss(col, x, y, z, (242, 224, 255), 0.24)

            # --- 7. DESERT MINT: Airy Apricot & Gold Target Constellation ---
            elif variant == "mint":
                d, tag = _nearest_ring(MINT_DOTS, x, y, z, face)
                if d <= 1.05:
                    if tag == "big":
                        if d >= 0.72:
                            col = ink
                        elif d >= 0.44:
                            col = T["accent1"]
                        elif d >= 0.24:
                            col = T["accent3"]
                        else:
                            col = T["accent2"]
                    elif tag == "small":
                        col = ink if d >= 0.58 else T["accent2"]
                    else:
                        col = ink if d >= 0.48 else T["accent1"]
                col = _spec_gloss(col, x, y, z, (236, 255, 246), 0.26)

            # --- 8. ROYAL OBSIDIAN GOLD: Rare Inverted Molten-Gold & Jade Mask on Black! ---
            elif variant == "obsidian":
                # Glossy peacock-black sheen on the obsidian dome
                col = mix(T["base_lo"], T["base_hi"], crown * 0.85)
                d, tag = _nearest_ring(CLASSIC_RINGS, x, y, z, face)
                if d <= 1.06:
                    if d >= 0.66:
                        col = T["accent1"]  # glowing molten-gold ring border!
                    elif d >= 0.36:
                        col = T["accent3"] if tag == "a" else T["accent2"]
                    else:
                        col = (18, 22, 28)  # deep obsidian pupil inside the golden ring!
                else:
                    # Delicate inlaid golden Picasso spine filigree
                    if ax < 0.36 and 1.8 < z < 6.4 and y > 9.4:
                        col = T["accent1"]
                    elif z > 9.25 and ax < 1.65 and y > 6.0:
                        col = T["accent1"]
                # High-gloss obsidian lacquer highlight!
                col = _spec_gloss(col, x, y, z, (148, 214, 224), 0.34)

            return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

        # =====================================================================
        # BROAD TRAPEZOID PRONOTUM COLLAR (Coordinated signature collar per variant!)
        # =====================================================================
        if part == "pronotum":
            p_crown = smooth((y - 5.4) / 6.2)
            col = mix(T["pron_lo"], T["pron_hi"], 0.40 + 0.50 * p_crown)

            # Distinct collar motifs matched to each variant's art style!
            if variant in ("classic", "obsidian"):
                chev_z = -3.35 - 1.55 * math.cos(min(math.pi, ax * 0.52)) - 0.22 * ax
                d_chev = abs(z - chev_z)
                if d_chev < 0.58 and ax < 7.4:
                    col = ink
                elif d_chev < 1.05 and z < chev_z and ax < 5.6:
                    col = T["accent1"] if variant == "classic" else T["accent3"]
                elif ax < 1.35 and -6.6 < z < -4.9:
                    col = T["accent2"]
                elif abs(ax - 5.25) < 1.05 and abs(z + 4.35) < 0.95:
                    dr = math.hypot((ax - 5.25) / 1.05, (z + 4.35) / 0.95)
                    col = ink if 0.55 <= dr <= 1.0 else (T["accent2"] if dr < 0.55 else col)

            elif variant in ("saffron", "crimson"):
                # Sweeping twin arched brow-band + center jewel crown!
                brow_z = -4.25 - 1.15 * math.sin(min(math.pi, ax * 0.45))
                if abs(z - brow_z) < 0.58 and ax < 7.4:
                    col = ink
                elif z > brow_z and z < -2.35 and ax < 5.8:
                    col = T["accent1"]
                elif math.hypot(x / 1.45, (z + 6.15) / 1.15) < 1.0:
                    dr = math.hypot(x / 1.45, (z + 6.15) / 1.15)
                    col = ink if dr > 0.62 else T["accent2"]

            elif variant in ("turquoise", "orchid"):
                # Scalloped stained-glass collar arc + twin shoulder gems
                if abs(z + 4.45 + 0.25 * ax) < 0.52 and ax < 7.5:
                    col = ink
                elif ax < 0.40 and -7.6 < z < -2.1:
                    col = ink
                elif abs(ax - 3.35) < 1.35 and -6.3 < z < -3.6:
                    col = T["accent1"] if int(math.floor(ax)) % 2 == 0 else T["accent2"]

            elif variant == "ivory":
                # Crisp Ndebele zigzag teeth across pronotum collar!
                zz = -4.45 + 0.95 * (1.0 - abs(((ax * 0.55) % 2.0) - 1.0))
                if abs(z - zz) < 0.50 and ax < 7.5:
                    col = ink
                elif z < zz and z > -7.2 and ax < 6.4:
                    col = T["accent1"] if int(math.floor(ax * 0.55)) % 2 == 0 else T["accent2"]

            elif variant == "mint":
                # Airy twin floating collar rings + delicate dotted front brow
                d_pr = math.hypot((ax - 3.65) / 1.55, (z + 4.45) / 1.35)
                if d_pr < 1.02:
                    col = ink if d_pr > 0.62 else T["accent1"]
                elif math.hypot(x / 1.25, (z + 4.65) / 1.15) < 1.0:
                    dr = math.hypot(x / 1.25, (z + 4.65) / 1.15)
                    col = ink if dr > 0.58 else T["accent2"]

            return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

        base = PLAIN_PALETTE.get(part, T["base_mid"])
        return clamp_rgb(shade(base, fb))

    return paint


# Pre-build cached painter functions for all 8 variants
VARIANT_PAINTERS = {k: make_picasso_painter(k) for k, _, _ in PICASSO_VARIANTS}
paint_picasso_rich = VARIANT_PAINTERS["classic"]


def paint_picasso(box, face, x, y, z):
    if WORKSHOP_LOOK == "plain":
        return _PLAIN_PAINTER(box, face, x, y, z)
    return VARIANT_PAINTERS[VARIANT](box, face, x, y, z)


def workshop_look(variant=None):
    v = variant or VARIANT
    bones = build_bones()
    fn = _PLAIN_PAINTER if WORKSHOP_LOOK == "plain" else VARIANT_PAINTERS[v]
    bones, rows, tw, th = paint_faces(bones, TEXELS, fn, world_coords=True)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w, h, l = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    print(f"Picasso Shield Bug — 8 Shared-Geo Variants ({len(PICASSO_VARIANTS)} looks):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes}, Face clashes: {len(clashes)}")
    print(f"  Bounds (px): W={w:.2f} ({w*MODEL_SCALE/16:.3f}b) H={h:.2f} ({h*MODEL_SCALE/16:.3f}b) L={l:.2f} ({l*MODEL_SCALE/16:.3f}b)")
    for k, label, desc in PICASSO_VARIANTS:
        print(f"    - {k:10s}: {label} — {desc}")


if __name__ == "__main__":
    main()
