"""Savanna Rhinoceros Beetle (Oryctes boas) — Stage 3 Sculpted Detail & Variant Builder.

Prey Insects Batch 2 (#4 of 4) — antcolonies:rhinoceros_beetle (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.160 (100.0 model px = 1.0 real block, 1 px = 0.0100 blocks).
Target drawn size (1.0x adult):
  - Male total length:    ~0.404 blocks (~40.4 px sweeping horn tip to rear elytron)
  - Female total length:  ~0.351 blocks (~35.1 px brow to rear elytron)
  - Shell dome width:     ~0.204 blocks (~20.4 px); Stance width: ~0.333 blocks (~33.3 px)
  - Elytra dome height:   ~0.210 blocks (~21.0 px); Male horn tip: ~0.256 blocks (~25.6 px)
  - Open-wing flight span:~0.680 blocks (~68.0 px broad curved veined almond-leaf wings)

Stage 3 Sculpted Detail additions:
  - 2-tier layered alpha-cutout jagged golden-straw ventral setae bristle fringe cards (Detail #4)
  - Sculpted 3D costal leading spars + curved alpha-cutout veined almond-leaf hindwings (Take Off/Flying)
  - Beveled cephalic horn keel ridge, armored horn collar & sharpened inner basal horn spur (Detail #1)
  - 4-wall recessed eye sockets + 1-px glint + 3-bead sculpted antennae w/ fanned amber clubs (Detail #2)
  - 5-ring sculpted dorsal abdominal tergites revealed beneath open dome-V elytra + dark epipleural rims
  - 3-tooth digging fore-tibiae, fortified knee/ankle collars & exact y = 0.000 3-prong claw feet

Run:
    python tools/rhinoceros_beetle_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube as _mp_rot_cube, mix, shade, hash3, smooth, paint_faces, png, face_clashes,
    euler, rot, turn_y, turn_z, mat_mul,
)
from insect_prey_common import (  # noqa: E402
    box_along_x, dome_ring_z, oval_slab_y, world_bounds, clamp_rgb,
)

MODEL_SCALE = 0.160  # 100.0 model px = 1.0 real block (1 px = 0.0100 b -> ~0.40b Male!)
TEXELS = 3.5         # crisp 512x512 RGBA Minecraft pixel-art mosaic + setae fringe + veined wings!
WORKSHOP_LOOK = "painted"
COAT = "mahogany"

COAT_VARIANTS = [
    ("mahogany", "Classic Savanna Mahogany", "Glossy burnished cherry-mahogany shell w/ crisp specular glaze, roasted espresso-plum armor, golden-straw setae fringe & honey-parchment wings"),
    ("obsidian", "Rare Midnight Obsidian",   "Lacquered volcanic ebony-obsidian shell w/ cool violet-slate glaze, charcoal-steel horn, antique amber-gold setae fringe & smoky parchment wings"),
]

COAT_PALETTES = {
    "mahogany": {
        # Sleek lacquered cherry-mahogany elytra (clean, cohesive gradient — zero harsh speckles!)
        "shell_deep":      (68, 20, 15),     # deep oxblood-chocolate flank & suture shadow
        "shell_dark":      (102, 31, 20),    # rich dark mahogany base
        "shell_mid":       (136, 44, 26),    # warm burnished cherry-mahogany core
        "shell_bright":    (160, 58, 34),    # sunlit chestnut-mahogany crown
        "shell_halo":      (196, 108, 78),   # soft warm glossy sheen halo
        "shell_spec":      (240, 214, 194),  # tidy lacquered peach-white specular glint
        "shell_stria":     (60, 18, 14),     # clean subtle longitudinal scarab groove
        "shell_under":     (58, 24, 18),     # inner shell underside lining
        "shell_rim":       (42, 18, 15),     # dark epipleural lower lip
        "shell_seam":      (28, 13, 13),     # recessed midline suture
        "scutellum":       (48, 23, 19),
        "dorsal_ab":       (56, 28, 21),     # dark intersegmental dorsal groove
        "tergite_hi":      (104, 54, 32),    # burnished copper-bronze tergite rib
        "belly":           (38, 22, 18),
        # Clean, unified roasted espresso-chocolate armor, head & horn (matching Stage 3 harmony!)
        "armor_deep":      (40, 25, 23),     # subtle crevice shadow
        "armor_mid":       (54, 34, 30),     # clean roasted espresso main chitin
        "armor_hi":        (70, 46, 39),     # gentle warm umber crown & ridge
        "armor_bevel":     (84, 56, 46),     # crisp subtle beveled edge highlight
        "horn_base":       (48, 30, 27),
        "horn_mid":        (64, 41, 35),
        "horn_hi":         (88, 58, 46),     # smooth burnished horn curve & hooked tip
        "eye_dark":        (15, 13, 18),
        "eye_rim":         (42, 36, 40),
        "eye_glint":       (252, 252, 255),
        "ant_dark":        (56, 33, 27),
        "ant_joint":       (96, 52, 34),
        "ant_club_a":      (178, 90, 42),    # warm terracotta-amber club
        "ant_club_b":      (144, 66, 30),    # subtle lamella stripe
        # Shaggy golden-straw setae fringe
        "setae_o_root":    (118, 82, 38),
        "setae_o_mid":     (194, 152, 80),
        "setae_o_tip":     (228, 192, 114),
        "setae_i_root":    (90, 60, 28),
        "setae_i_mid":     (154, 114, 54),
        "setae_i_tip":     (184, 144, 76),
        # Curved veined honey-parchment wings
        "wing_spar":       (92, 58, 28),
        "wing_vein":       (124, 84, 42),
        "wing_memb":       (232, 210, 150),
        "wing_smoke":      (192, 162, 106),
        "wing_glow":       (246, 230, 182),
        # Clean cohesive dark espresso legs w/ subtle burnished joints
        "leg_dark":        (42, 25, 22),
        "leg_mid":         (58, 35, 29),
        "leg_joint_lo":    (74, 42, 30),
        "leg_joint_hi":    (92, 54, 38),
        "leg_spur":        (74, 43, 32),
        "leg_claw":        (28, 16, 16),
    },
    "obsidian": {
        # Sleek lacquered volcanic ebony-obsidian elytra (clean charcoal-slate sheen, zero camo spots!)
        "shell_deep":      (22, 22, 30),
        "shell_dark":      (32, 32, 44),
        "shell_mid":       (44, 45, 62),
        "shell_bright":    (62, 64, 86),
        "shell_halo":      (108, 114, 148),  # clean cool slate sheen halo
        "shell_spec":      (214, 222, 242),  # tidy moonlight-silver glossy glint
        "shell_stria":     (18, 18, 26),
        "shell_under":     (28, 26, 36),
        "shell_rim":       (18, 18, 25),
        "shell_seam":      (12, 12, 18),
        "scutellum":       (26, 26, 36),
        "dorsal_ab":       (28, 26, 34),
        "tergite_hi":      (68, 62, 82),     # sleek gunmetal tergite rib
        "belly":           (22, 22, 28),
        # Clean sleek charcoal-steel pronotum, head & horn
        "armor_deep":      (24, 25, 32),
        "armor_mid":       (36, 37, 47),
        "armor_hi":        (52, 54, 68),
        "armor_bevel":     (70, 73, 90),     # crisp steel-slate ridge bevel
        "horn_base":       (30, 31, 40),
        "horn_mid":        (46, 48, 60),
        "horn_hi":         (74, 78, 96),
        "eye_dark":        (12, 11, 16),
        "eye_rim":         (44, 46, 58),
        "eye_glint":       (244, 250, 255),
        "ant_dark":        (36, 34, 42),
        "ant_joint":       (82, 56, 42),
        "ant_club_a":      (184, 104, 44),   # warm burnt-copper antenna club
        "ant_club_b":      (138, 70, 30),
        # Antique amber-gold setae fringe
        "setae_o_root":    (98, 62, 26),
        "setae_o_mid":     (176, 126, 54),
        "setae_o_tip":     (214, 166, 82),
        "setae_i_root":    (74, 46, 20),
        "setae_i_mid":     (136, 94, 40),
        "setae_i_tip":     (168, 120, 56),
        # Smoky amber-parchment veined wings
        "wing_spar":       (54, 42, 36),
        "wing_vein":       (94, 72, 48),
        "wing_memb":       (214, 192, 144),
        "wing_smoke":      (152, 132, 98),
        "wing_glow":       (236, 218, 178),
        # Sleek charcoal-obsidian legs w/ subtle dark bronze joints
        "leg_dark":        (24, 24, 32),
        "leg_mid":         (36, 37, 48),
        "leg_joint_lo":    (52, 48, 58),
        "leg_joint_hi":    (70, 64, 74),
        "leg_spur":        (52, 52, 64),
        "leg_claw":        (16, 16, 22),
    },
}

DETAIL_PALETTE = {
    "elytron_top":     (142, 46, 28),    # glossy burnished mahogany crown
    "elytron_side":    (110, 34, 22),    # deeper oxblood-chestnut flank
    "elytron_rim":     (44, 20, 16),     # dark epipleural underside shell lip
    "elytron_seam":    (30, 15, 14),     # crisp dark recessed midline suture
    "scutellum":       (50, 26, 22),     # dark triangular scutellum wedge
    "dorsal_abdomen":  (60, 32, 24),     # glossy dark dorsal abdomen base
    "tergite_rib":     (88, 48, 30),     # raised bronze-mahogany tergite ridge
    "belly":           (40, 22, 18),     # dark armored sternum & underside
    "setae_outer":     (194, 150, 78),   # bright warm sandy-gold outer bristle fringe
    "setae_inner":     (154, 114, 56),   # deeper ochre inner under-fringe layer
    "pronotum":        (52, 33, 30),     # roasted espresso-plum pronotum armor
    "pronotum_crest":  (70, 44, 38),     # raised thoracic prow ridge & cheek bevels
    "head":            (44, 27, 25),     # dark armored head capsule
    "horn":            (58, 35, 31),     # sweeping curved cephalic horn
    "horn_keel":       (78, 48, 40),     # beveled front dorsal horn keel & hooked tip
    "eye":             (16, 14, 18),     # glossy black recessed eye block
    "eye_glint":       (250, 250, 255),  # crisp 1-px white specular catchlight
    "antenna":         (72, 42, 32),     # 3-bead segmented dark antenna stalk
    "antenna_club":    (178, 92, 44),    # warm terracotta-amber fanned lamellate club
    "wing_spar":       (96, 62, 32),     # dark umber 3D costal leading-edge spar
    "wing_vein":       (128, 88, 44),    # crisp branching structural veins
    "wing_memb":       (228, 206, 148),  # sunlit warm honey-parchment membrane
    "wing_smoke":      (192, 164, 108),  # warm smoky-amber outer tip gradient
    "leg_coxa":        (48, 28, 24),     # dark espresso hip socket
    "leg_femur":       (60, 35, 30),     # muscular armored thigh
    "leg_joint":       (110, 56, 38),    # warm mahogany-umber knee & ankle collar
    "leg_tibia":       (50, 29, 26),     # heavy fossorial digging shin
    "leg_spur":        (82, 46, 34),     # outer tibial digging teeth
    "leg_tarsus":      (40, 24, 20),     # flared 3-pronged gripping foot
}


def rot_cube(lo, hi, rot_deg, piv, part, **extra):
    return _mp_rot_cube(lo, hi, part, rotation=rot_deg, pivot=piv, **extra)


def _seg_yz(y0, z0, y1, z1, half_w, thick, part, pad=0.35):
    """Tangent-aligned curved segment in the YZ plane (zero stair-stepping along curved horns)."""
    dy = y1 - y0
    dz = z1 - z0
    length = math.hypot(dy, dz) + pad
    cy = 0.5 * (y0 + y1)
    cz = 0.5 * (z0 + z1)
    ang_x = math.degrees(math.atan2(-dz, dy))
    lo = [-half_w, cy - 0.5 * length, cz - 0.5 * thick]
    hi = [ half_w, cy + 0.5 * length, cz + 0.5 * thick]
    return rot_cube(lo, hi, [round(ang_x, 2), 0.0, 0.0], [0.0, round(cy, 3), round(cz, 3)], part)


def _fringe_card(lo, hi, rot_deg, piv, part, axis="x"):
    """Creates a thin double-sided alpha-cutout golden setae bristle-fringe card (Detail #4!)."""
    c = rot_cube(lo, hi, rot_deg, piv, part)
    c["_doubleSide"] = True
    c["_texels"] = 4.5
    c["_fringe_axis"] = axis
    c["_fringe_bounds"] = (lo[0], hi[0], lo[1], hi[1], lo[2], hi[2])
    return c


def _scarab_leg_3(
    prefix, s, parent, hip, foot_xz,
    knee_frac, knee_y, ankle_frac, ankle_y,
    r_femur, r_tibia, r_tarsus,
    tibia_spurs=2,
):
    """Heavy armored fossorial scarab leg in a radial vertical plane, grounded to exact y = 0.000."""
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    r3 = R
    pad_ry = r_tarsus * 0.72
    tip_ext = r_tarsus * 0.90

    y3 = pad_ry * 0.85
    for _ in range(6):
        a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))
        rad = math.radians(a3)
        L3_cur = math.hypot(r3 - r2, y3 - y2)
        low_y = y2 + (L3_cur + tip_ext) * math.sin(rad) - pad_ry * math.cos(rad)
        y3 -= low_y

    L1 = math.hypot(r1 - r0, y1 - y0)
    L2 = math.hypot(r2 - r1, y2 - y1)
    L3 = math.hypot(r3 - r2, y3 - y2)
    a1 = math.degrees(math.atan2(y1 - y0, r1 - r0))
    a2 = math.degrees(math.atan2(y2 - y1, r2 - r1))
    a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))

    M1 = mat_mul(turn_y(s * psi), turn_z(s * a1))
    r1_deg = rot(M1)
    r2_deg = [0.0, 0.0, round(-s * (a2 - a1), 3)]
    r3_deg = [0.0, 0.0, round(-s * (a3 - a2), 3)]

    p_femur = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tibia = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tarsus = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    ux0 = hx / s

    # --- Femur (armored thigh + dorsal ridge plate + warm knee collar) ---
    rf = r_femur
    fem_cubes = [
        box_along_x(s, ux0 - rf * 0.45, ux0 + rf * 0.75,
                    hy - rf * 0.85, hy + rf * 0.85, hz - rf * 0.88, hz + rf * 0.88, "leg_coxa"),
        box_along_x(s, ux0 + rf * 0.42, ux0 + L1 * 0.86,
                    hy - rf * 0.96, hy + rf * 1.04, hz - rf * 0.94, hz + rf * 0.94, "leg_femur"),
        # Fortified warm-mahogany knee joint band
        box_along_x(s, ux0 + L1 * 0.76, ux0 + L1 + rf * 0.48,
                    hy - rf * 0.82, hy + rf * 0.92, hz - rf * 0.84, hz + rf * 0.84, "leg_joint"),
    ]

    # --- Tibia (heavy digging shin + warm ankle collar + sculpted outer digging teeth) ---
    rt = r_tibia
    ux1 = ux0 + L1
    tib_cubes = [
        box_along_x(s, ux1 + rt * 0.08, ux1 + L2 * 0.90,
                    hy - rt * 0.94, hy + rt * 1.00, hz - rt * 0.92, hz + rt * 0.92, "leg_tibia"),
        box_along_x(s, ux1 + L2 * 0.74, ux1 + L2 + rt * 0.36,
                    hy - rt * 0.78, hy + rt * 0.86, hz - rt * 0.80, hz + rt * 0.80, "leg_joint"),
    ]
    for i in range(tibia_spurs):
        frac = (0.26 + i * 0.24) if tibia_spurs >= 3 else (0.36 + i * 0.30)
        sp_u = ux1 + L2 * frac
        tib_cubes.append(box_along_x(
            s, sp_u - rt * 0.30, sp_u + rt * 0.34,
            hy + rt * 0.72, hy + rt * (1.52 if i == tibia_spurs - 1 else 1.40),
            hz - rt * 0.42, hz + rt * 0.42, "leg_spur",
        ))

    # --- Tarsus (flared 3-prong scarab gripping foot, exact y = 0.000, 0 clashes) ---
    rta = r_tarsus
    ux2 = ux1 + L2
    tar_cubes = [
        box_along_x(s, ux2 + rta * 0.06, ux2 + L3 * 0.82,
                    hy - rta * 0.54, hy + rta * 0.70, hz - rta * 0.72, hz + rta * 0.72, "leg_tarsus"),
        box_along_x(s, ux2 + L3 * 0.54, ux2 + L3 + tip_ext,
                    hy - pad_ry, hy + rta * 0.46, hz - rta * 0.54, hz + rta * 0.54, "leg_tarsus"),
        box_along_x(s, ux2 + L3 * 0.58, ux2 + L3 + rta * 0.54,
                    hy - pad_ry * 0.88, hy + rta * 0.34, hz - rta * 1.44, hz - rta * 0.58, "leg_spur"),
        box_along_x(s, ux2 + L3 * 0.58, ux2 + L3 + rta * 0.54,
                    hy - pad_ry * 0.88, hy + rta * 0.34, hz + rta * 0.58, hz + rta * 1.44, "leg_spur"),
    ]

    return [
        {"name": f"{prefix}_femur",  "parent": parent,            "pivot": p_femur,  "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia",  "parent": f"{prefix}_femur", "pivot": p_tibia,  "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia", "pivot": p_tarsus, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def build_bones(form="male"):
    """Build the 33-bone Stage 3 Sculpted Detail Rhinoceros Beetle rig ('male' or 'female')."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0]}]

    # =========================================================================
    # 1. BODY: STERNUM, 5-RING RIBBED DORSAL ABDOMEN, SCUTELLUM & 2-TIER GOLDEN SETAE FRINGE
    # =========================================================================
    body_cubes = []

    # Heavy dark armored ventral sternum & belly
    oval_slab_y(body_cubes, 7.6, 11.4, +6.4, 8.0, 11.0, "belly", jitter=0.1)
    body_cubes.append(cube([-6.3, 7.8, -6.0], [6.3, 11.9, +0.4], "belly"))
    # Rounded rear pygidium hull sealing underside cleanly under curved elytra
    dome_ring_z(body_cubes, +14.8, +18.3, 8.0, 6.0, 5.2, "belly", detail=3, jitter=0.45)

    # Sculpted 5-RING RIBBED DORSAL ABDOMEN (hidden when closed, gleams in flight!)
    oval_slab_y(body_cubes, 11.2, 14.3, +7.6, 7.0, 9.0, "dorsal_abdomen", jitter=0.2)
    oval_slab_y(body_cubes, 14.0, 16.0, +7.2, 5.2, 7.2, "dorsal_abdomen", jitter=0.35)
    # 5 distinct sculpted curved abdominal tergite ribs (zero clashes!)
    tergite_specs = [
        ( 1.6,  3.6, 5.8, 16.35),
        ( 4.1,  6.1, 6.2, 16.55),
        ( 6.6,  8.6, 6.0, 16.50),
        ( 9.1, 11.1, 5.5, 16.25),
        (11.6, 13.5, 4.7, 15.80),
    ]
    for z0, z1, hw, yt in tergite_specs:
        body_cubes.append(cube([-hw, 14.9, z0], [hw, yt, z1], "tergite_rib"))

    # Signature triangular SCUTELLUM wedged flush at top front seam between elytra
    body_cubes.append(cube([-2.7, 17.5, -1.9], [2.7, 19.32, +0.2], "scutellum"))
    body_cubes.append(cube([-1.7, 17.6, +0.1], [1.7, 19.37, +1.9], "scutellum"))
    body_cubes.append(cube([-0.8, 17.7, +1.8], [0.8, 19.27, +3.2], "scutellum"))

    # SIGNATURE 2-TIER LAYERED ALPHA-CUTOUT GOLDEN-STRAW VENTRAL SETAE FRINGE (Detail #4!)
    # Outer longer jagged straw-gold fringe + inner staggered warm-ochre under-fringe!
    for s in (1, -1):
        # Outer flank bristle curtain hanging from under mahogany elytra rim (z = +0.4 .. +15.8)
        body_cubes.append(_fringe_card(
            [min(s * 8.95, s * 9.12), 5.8, +0.4],
            [max(s * 8.95, s * 9.12), 10.9, +15.8],
            [0.0, 0.0, s * 16.0], [s * 9.0, 10.6, +8.1], "setae_outer", axis="x",
        ))
        # Inner flank bristle layer staggered 0.75 px inward & slightly steeper for lush 3D fur volume!
        body_cubes.append(_fringe_card(
            [min(s * 8.15, s * 8.32), 6.1, +0.9],
            [max(s * 8.15, s * 8.32), 10.5, +15.2],
            [0.0, 0.0, s * 26.0], [s * 8.2, 10.2, +8.0], "setae_inner", axis="x",
        ))
        # Front-waist thoracic flank bristle tuft under pronotum-elytra junction
        body_cubes.append(_fringe_card(
            [min(s * 7.85, s * 8.02), 6.0, -6.5],
            [max(s * 7.85, s * 8.02), 10.4, +1.0],
            [0.0, s * -12.0, s * 18.0], [s * 7.9, 10.1, -2.8], "setae_outer", axis="x",
        ))
        # Angled rear-quarter rump fringe tucked snugly under back shell corner!
        body_cubes.append(_fringe_card(
            [min(s * 4.2, s * 8.1), 6.2, +15.6],
            [max(s * 4.2, s * 8.1), 10.9, +15.78],
            [18.0, s * 32.0, s * 10.0], [s * 6.1, 10.5, +15.7], "setae_outer", axis="z",
        ))
    # Rear-center curved golden rump fringe (2 layered rows — exact Back & Side view silhouette!)
    body_cubes.append(_fringe_card(
        [-5.4, 6.1, +17.45], [5.4, 10.9, +17.63],
        [20.0, 0.0, 0.0], [0.0, 10.5, +17.54], "setae_outer", axis="z",
    ))
    body_cubes.append(_fringe_card(
        [-5.0, 6.4, +16.85], [5.0, 10.4, +17.03],
        [30.0, 0.0, 0.0], [0.0, 10.1, +16.94], "setae_inner", axis="z",
    ))
    # Front chest / sternum shaggy golden chin fringe (visible in Front & Hero 3/4 views!)
    body_cubes.append(_fringe_card(
        [-5.2, 6.1, -8.35], [5.2, 9.8, -8.17],
        [-22.0, 0.0, 0.0], [0.0, 9.5, -8.26], "setae_outer", axis="z",
    ))
    body_cubes.append(_fringe_card(
        [-4.6, 6.4, -7.55], [4.6, 9.5, -7.37],
        [-30.0, 0.0, 0.0], [0.0, 9.2, -7.46], "setae_inner", axis="z",
    ))

    bones.append({"name": "body", "parent": "root", "pivot": [0.0, 10.2, +2.0], "cubes": body_cubes})

    # =========================================================================
    # 2. PAIRED VAULTED MAHOGANY ELYTRA (outer-shoulder hinge + dark epipleural rim!)
    # =========================================================================
    for side, s in (("l", 1), ("r", -1)):
        epiv = [round(s * 4.4, 3), 18.2, -1.3]
        ec = []

        def _ecube(u0, u1, y0, y1, z0, z1, rot_deg, piv_xyz, part):
            a, b = s * u0, s * u1
            ec.append(rot_cube(
                [min(a, b), y0, z0], [max(a, b), y1, z1],
                rot_deg, [s * piv_xyz[0], piv_xyz[1], piv_xyz[2]], part,
            ))

        # Zone A: Front shoulder arch
        _ecube(1.85, 6.75, 17.55, 20.45, -1.65, +3.10,
               [+8.0, 0.0, s * 15.0], (4.2, 20.2, +2.8), "elytron_top")
        _ecube(5.65, 9.25, 14.20, 18.40, -1.70, +3.15,
               [+5.0, s * -6.0, s * 40.0], (7.5, 18.0, +2.8), "elytron_top")
        _ecube(8.10, 10.05, 10.25, 15.05, -1.60, +3.20,
               [0.0, s * -8.0, s * 10.0], (9.1, 12.6, +0.8), "elytron_side")

        # Zone B: High Mid-Dome
        _ecube(0.45, 5.45, 18.25, 20.80, +2.55, +11.65,
               [0.0, 0.0, s * 13.0], (2.8, 19.6, +7.1), "elytron_top")
        _ecube(4.70, 8.95, 15.20, 19.25, +2.65, +11.55,
               [0.0, 0.0, s * 39.0], (6.9, 17.3, +7.1), "elytron_top")
        _ecube(7.90, 10.25, 10.05, 15.95, +2.75, +11.45,
               [0.0, 0.0, s * 11.0], (9.1, 13.0, +7.1), "elytron_side")
        # Thick dark epipleural lower edge lip (gives solid armored thickness when elytra open!)
        _ecube(8.20, 10.18, 9.75, 10.55, -1.10, +15.80,
               [0.0, 0.0, 0.0], (9.2, 10.15, +7.3), "elytron_rim")
        # Flush dark recessed center suture strip
        _ecube(0.08, 0.65, 18.10, 20.30, +2.00, +11.75,
               [0.0, 0.0, 0.0], (0.36, 19.2, +6.9), "elytron_seam")

        # Zone C: Rear Dorsal Slope
        _ecube(0.45, 5.05, 18.10, 20.70, +11.15, +16.85,
               [-19.0, 0.0, s * 13.0], (2.7, 20.6, +11.3), "elytron_top")
        _ecube(4.30, 8.45, 15.10, 19.05, +11.25, +16.75,
               [-17.0, s * 9.0, s * 38.0], (6.4, 18.8, +11.4), "elytron_top")
        _ecube(7.25, 9.65, 10.15, 15.25, +11.35, +16.45,
               [-10.0, s * 14.0, s * 11.0], (8.5, 14.8, +11.5), "elytron_side")
        _ecube(0.08, 0.62, 18.00, 20.22, +11.25, +16.70,
               [-19.0, 0.0, 0.0], (0.35, 20.1, +11.3), "elytron_seam")

        # Zone D: Tucked Rounded Rear Rump Cap
        _ecube(0.40, 4.55, 16.05, 18.75, +16.15, +21.15,
               [-54.0, s * 6.0, s * 11.0], (2.4, 18.6, +16.3), "elytron_top")
        _ecube(3.65, 7.65, 13.80, 17.20, +15.85, +20.55,
               [-48.0, s * 22.0, s * 26.0], (5.6, 17.0, +16.0), "elytron_side")
        _ecube(0.08, 0.58, 16.00, 18.30, +16.25, +20.95,
               [-54.0, 0.0, 0.0], (0.33, 18.2, +16.3), "elytron_seam")

        bones.append({"name": f"elytron_{side}", "parent": "body", "pivot": epiv, "cubes": ec})

    # =========================================================================
    # 3. BROAD CURVED ALPHA-CUTOUT ALMOND-LEAF HINDWINGS (3D Spar + Veined Membrane!)
    # =========================================================================
    # Ultra-clean 2-bone origami-pleat wings (~68 px / 0.68b span x ~13.4 px curved chord!).
    # Sculpted 3D dark costal leading spar + double-sided alpha-cutout curved membrane cards
    # matching the exact notched almond-leaf golden-parchment silhouette from Take Off & Flying!
    for side, s in (("l", 1), ("r", -1)):
        wx0 = round(s * 5.0, 3)
        wy0 = 15.2
        wz0 = +0.6
        L_in, L_out = 14.3, 14.7

        x1_lo, x1_hi = (5.0, 5.0 + L_in) if s > 0 else (-(5.0 + L_in), -5.0)
        z1_lo, z1_hi = wz0 - 2.0, wz0 + 11.8  # 13.8 px broad curved chord!
        w_in_memb = cube([x1_lo, wy0 - 0.08, z1_lo], [x1_hi, wy0 + 0.08, z1_hi], "wing_inner")
        w_in_memb["_doubleSide"] = True
        w_in_memb["_texels"] = 4.5
        w_in_memb["_wing_side"] = s
        w_in_memb["_wing_bounds"] = (x1_lo, x1_hi, z1_lo, z1_hi)

        # 3D sculpted leading-edge costal spar giving real mechanical thickness to the wing frame
        w_in_spar = rot_cube(
            [min(s * 4.7, s * 19.3), wy0 - 0.22, wz0 - 1.65],
            [max(s * 4.7, s * 19.3), wy0 + 0.22, wz0 - 0.65],
            [0.0, s * -3.5, 0.0], [s * 12.0, wy0, wz0 - 1.15], "wing_spar",
        )

        wx1 = round(s * (5.0 + L_in - 0.2), 3)
        x2_lo, x2_hi = (abs(wx1), abs(wx1) + L_out) if s > 0 else (-(abs(wx1) + L_out), -abs(wx1))
        z2_lo, z2_hi = wz0 - 1.8, wz0 + 11.2
        w_out_memb = cube([x2_lo, wy0 - 0.11, z2_lo], [x2_hi, wy0 + 0.05, z2_hi], "wing_outer")
        w_out_memb["_doubleSide"] = True
        w_out_memb["_texels"] = 4.5
        w_out_memb["_wing_side"] = s
        w_out_memb["_wing_bounds"] = (x2_lo, x2_hi, z2_lo, z2_hi)

        w_out_spar = rot_cube(
            [min(s * 19.0, s * 31.8), wy0 - 0.18, wz0 - 1.15],
            [max(s * 19.0, s * 31.8), wy0 + 0.18, wz0 - 0.25],
            [0.0, s * -13.5, 0.0], [s * 25.4, wy0, wz0 - 0.70], "wing_spar",
        )

        bones.append({"name": f"wing_{side}_inner", "parent": "body",           "pivot": [wx0, wy0, wz0], "cubes": [w_in_spar, w_in_memb]})
        bones.append({"name": f"wing_{side}_outer", "parent": f"wing_{side}_inner", "pivot": [wx1, round(wy0 - 0.03, 3), round(wz0 - 0.6, 3)], "cubes": [w_out_spar, w_out_memb]})

    # =========================================================================
    # 4. ARTICULATED ARMORED PRONOTUM (Sculpted Cheek Bevels + Concave Scoop / Female Dome)
    # =========================================================================
    pro_cubes = []
    pro_cubes.append(cube([-8.7, 9.4, -5.6], [8.7, 15.4, -1.5], "pronotum"))
    pro_cubes.append(cube([-7.4, 9.6, -8.8], [7.4, 14.0, -5.4], "pronotum"))
    pro_cubes.append(cube([-5.6, 9.4, -10.2], [5.6, 13.0, -8.4], "pronotum"))

    # Sloping faceted armored cheek shields + subtle lower lateral pronotum rim flange
    for s in (1, -1):
        pro_cubes.append(rot_cube(
            [min(s * 5.2, s * 9.1), 10.2, -8.8],
            [max(s * 5.2, s * 9.1), 16.0, -1.7],
            [0.0, s * -16.0, s * 22.0], [s * 7.2, 13.1, -5.2], "pronotum",
        ))
        # Sculpted flared lower pronotum armor lip (Hero 3/4 & Front detail!)
        pro_cubes.append(rot_cube(
            [min(s * 7.6, s * 9.4), 9.6, -8.2],
            [max(s * 7.6, s * 9.4), 11.4, -1.9],
            [0.0, s * -18.0, s * 10.0], [s * 8.5, 10.5, -5.0], "pronotum_crest",
        ))

    if form == "male":
        # Solid inner pronotum core (seals entire cavity under brow hood & behind horn base!)
        pro_cubes.append(cube([-5.9, 13.5, -7.9], [5.9, 17.8, -2.6], "pronotum"))
        pro_cubes.append(rot_cube(
            [-6.6, 14.8, -6.2], [6.6, 19.6, -1.6],
            [-14.0, 0.0, 0.0], [0.0, 17.2, -3.9], "pronotum",
        ))
        pro_cubes.append(rot_cube(
            [-4.6, 17.2, -7.8], [4.6, 21.2, -3.2],
            [-22.0, 0.0, 0.0], [0.0, 19.2, -5.5], "pronotum_crest",
        ))
        # Sculpted notched crown prow cap
        pro_cubes.append(rot_cube(
            [-3.0, 19.4, -8.5], [3.0, 21.6, -5.4],
            [-28.0, 0.0, 0.0], [0.0, 20.5, -6.9], "pronotum_crest",
        ))
        for s in (1, -1):
            pro_cubes.append(rot_cube(
                [min(s * 3.2, s * 6.8), 13.6, -9.2],
                [max(s * 3.2, s * 6.8), 19.0, -4.4],
                [-20.0, s * -18.0, s * 20.0], [s * 5.0, 16.3, -6.8], "pronotum_crest",
            ))
        # Thick solid armored concave scoop wall rising cleanly from head top into upper crest
        pro_cubes.append(rot_cube(
            [-4.35, 12.6, -9.85], [4.35, 17.4, -5.65],
            [-30.0, 0.0, 0.0], [0.0, 15.0, -7.75], "pronotum",
        ))
    else:
        pro_cubes.append(cube([-5.9, 13.5, -7.9], [5.9, 16.6, -2.6], "pronotum"))
        pro_cubes.append(rot_cube(
            [-6.8, 14.6, -6.6], [6.8, 18.8, -1.6],
            [-8.0, 0.0, 0.0], [0.0, 16.7, -4.1], "pronotum",
        ))
        pro_cubes.append(rot_cube(
            [-5.2, 13.4, -9.2], [5.2, 16.8, -5.6],
            [-22.0, 0.0, 0.0], [0.0, 15.1, -7.4], "pronotum_crest",
        ))
        pro_cubes.append(rot_cube(
            [-4.2, 16.6, -7.0], [4.2, 19.2, -2.0],
            [-10.0, 0.0, 0.0], [0.0, 17.9, -4.5], "pronotum_crest",
        ))

    bones.append({"name": "pronotum", "parent": "body", "pivot": [0.0, 12.4, -2.0], "cubes": pro_cubes})

    # =========================================================================
    # 5. ARMORED HEAD, 4-WALL EYE SOCKETS, 3-BEAD CLUBBED ANTENNAE & KEEL HORN
    # =========================================================================
    head_cubes = [
        cube([-4.3, 8.0, -13.6], [4.3, 12.8, -8.8], "head"),
        # Solid armored occiput / nape bridge sealing head cleanly into pronotum!
        cube([-4.05, 11.2, -11.9], [4.05, 13.3, -8.2], "head"),
        rot_cube([-3.3, 7.8, -15.0], [3.3, 11.2, -12.6], [-12.0, 0.0, 0.0], [0.0, 9.5, -13.8], "head"),
        # Armored ventral labrum / digging clypeus lip + twin dark mandibles
        cube([-2.4, 7.3, -14.4], [2.4, 8.6, -11.4], "belly"),
        cube([-2.1, 7.4, -15.4], [-0.5, 8.7, -14.1], "pronotum_crest"),
        cube([ 0.5, 7.4, -15.4], [ 2.1, 8.7, -14.1], "pronotum_crest"),
    ]
    # Detail #2: 4-wall sculpted eye sockets + glossy eye + crisp 1-px white specular glint!
    for s in (1, -1):
        # Upper orbital brow overhang
        head_cubes.append(cube([min(s * 3.4, s * 4.80), 10.85, -12.85], [max(s * 3.4, s * 4.80), 12.15, -10.15], "pronotum"))
        # Lower cheek orbital ledge
        head_cubes.append(cube([min(s * 3.5, s * 4.65), 8.45, -12.75], [max(s * 3.5, s * 4.65), 9.25, -10.45], "pronotum"))
        # Recessed glossy dark eye block
        head_cubes.append(cube([min(s * 3.9, s * 4.72), 9.22, -12.40], [max(s * 3.9, s * 4.72), 10.86, -10.80], "eye"))
        # Crisp bright white 1-px specular catchlight square
        head_cubes.append(cube([min(s * 4.64, s * 4.82), 10.05, -12.15], [max(s * 4.64, s * 4.82), 10.70, -11.45], "eye_glint"))

    bones.append({"name": "head", "parent": "pronotum", "pivot": [0.0, 10.4, -9.2], "cubes": head_cubes})

    # Detail #2: Sculpted 3-Bead Segmented Antenna Stalk -> 2-Part Fanned Terracotta-Amber Club!
    for side, s in (("l", 1), ("r", -1)):
        ap1 = [round(s * 3.5, 3), 8.6, -12.4]
        a1_cubes = [
            # Bead 1 (scape)
            rot_cube(
                [min(s * 3.2, s * 4.7), 8.0, -13.05],
                [max(s * 3.2, s * 4.7), 9.0, -12.00],
                [0.0, s * 20.0, s * -16.0], [s * 3.95, 8.50, -12.52], "antenna",
            ),
            # Bead 2 (pedicel — slightly warmer joint highlight!)
            rot_cube(
                [min(s * 4.4, s * 5.8), 7.45, -13.35],
                [max(s * 4.4, s * 5.8), 8.45, -12.30],
                [0.0, s * 24.0, s * -22.0], [s * 5.10, 7.95, -12.82], "leg_joint",
            ),
            # Bead 3 (funicle)
            rot_cube(
                [min(s * 5.5, s * 6.9), 6.90, -13.65],
                [max(s * 5.5, s * 6.9), 7.85, -12.60],
                [0.0, s * 28.0, s * -26.0], [s * 6.20, 7.38, -13.12], "antenna",
            ),
        ]
        ap2 = [round(s * 6.5, 3), 7.2, -13.2]
        a2_cubes = [
            # Primary warm terracotta-amber club body
            rot_cube(
                [min(s * 6.2, s * 8.1), 5.8, -14.35],
                [max(s * 6.2, s * 8.1), 7.5, -12.70],
                [-10.0, s * 20.0, s * -28.0], [s * 7.15, 6.65, -13.52], "antenna_club",
            ),
            # Secondary fanned lamella plate (authentic scarab lamellate club!)
            rot_cube(
                [min(s * 6.8, s * 8.4), 5.4, -14.65],
                [max(s * 6.8, s * 8.4), 6.8, -13.35],
                [-14.0, s * 28.0, s * -32.0], [s * 7.60, 6.10, -14.00], "antenna_club",
            ),
        ]
        bones.append({"name": f"antenna_{side}1", "parent": "head", "pivot": ap1, "cubes": a1_cubes})
        bones.append({"name": f"antenna_{side}2", "parent": f"antenna_{side}1", "pivot": ap2, "cubes": a2_cubes})

    # Detail #1: Sweeping Curved Cephalic Horn w/ Armored Base Collar, Front Keel & Sharpened Basal Spur!
    horn_cubes = []
    if form == "male":
        # Broad armored horn-base collar fusing horn cleanly into brow
        horn_cubes.append(rot_cube(
            [-2.45, 10.1, -14.6], [2.45, 13.0, -11.4],
            [24.0, 0.0, 0.0], [0.0, 11.55, -13.0], "pronotum",
        ))
        spine = [
            (10.8, -12.4),
            (12.2, -15.4),
            (14.5, -17.8),
            (17.8, -19.2),
            (21.4, -19.6),
            (24.2, -18.7),
        ]
        widths = [1.85, 1.55, 1.32, 1.12, 0.88]
        thicks = [3.10, 2.70, 2.35, 1.95, 1.45]
        parts  = ["horn", "horn", "horn", "horn_keel", "horn_keel"]
        for i in range(len(spine) - 1):
            y0, z0 = spine[i]
            y1, z1 = spine[i + 1]
            horn_cubes.append(_seg_yz(y0, z0, y1, z1, widths[i], thicks[i], parts[i], pad=0.75))

        # Sculpted beveled front keel rib catching light up the curve of the horn!
        horn_cubes.append(_seg_yz(13.2, -16.8, 17.6, -19.7, 0.62, 0.95, "horn_keel", pad=0.45))
        horn_cubes.append(_seg_yz(17.4, -19.7, 22.0, -20.1, 0.48, 0.80, "horn_keel", pad=0.40))

        # Iconic backward-hooked beveled apex tip (Detail #1!)
        horn_cubes.append(_seg_yz(23.8, -19.1, 25.1, -17.5, 0.68, 1.05, "horn_keel", pad=0.35))

        # Sharpened INNER BASAL HORN SPUR rising cleanly behind main sweep (Detail #1!)
        horn_cubes.append(_seg_yz(12.2, -14.0, 15.2, -13.6, 1.02, 1.65, "horn", pad=0.55))
        horn_cubes.append(_seg_yz(14.9, -13.7, 17.5, -12.4, 0.68, 1.18, "horn_keel", pad=0.45))
    else:
        # Hornless Female: stout little Oryctes boas brow tubercle w/ collar
        horn_cubes.append(rot_cube(
            [-2.0, 10.4, -14.0], [2.0, 12.6, -11.6],
            [20.0, 0.0, 0.0], [0.0, 11.5, -12.8], "pronotum",
        ))
        horn_cubes.append(_seg_yz(11.0, -12.4, 13.6, -13.8, 1.25, 2.05, "horn", pad=0.40))

    bones.append({"name": "horn", "parent": "head", "pivot": [0.0, 11.2, -12.2], "cubes": horn_cubes})

    # =========================================================================
    # 6. SIX HEAVY ARMORED FOSSORIAL LEGS (3-tooth digging fore-tibiae, exact y = 0.000!)
    # =========================================================================
    leg_specs = [
        # (idx, hip_x, hip_y, hip_z, foot_x, foot_z, k_frac, k_y, a_frac, a_y, rf, rt, rta, spurs)
        (1, 5.6, 8.4, -5.8, 13.4, -12.6, 0.48, 9.0, 0.84, 1.45, 1.38, 1.15, 0.84, 3),
        (2, 6.8, 8.4, +1.8, 15.8,  +2.4, 0.50, 9.2, 0.84, 1.45, 1.42, 1.15, 0.84, 2),
        (3, 6.4, 8.4, +9.4, 15.0, +17.6, 0.52, 9.2, 0.85, 1.45, 1.48, 1.20, 0.88, 2),
    ]
    for side, s in (("l", 1), ("r", -1)):
        for idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rta, sp in leg_specs:
            bones.extend(_scarab_leg_3(
                f"leg_{side}{idx}", s, "body",
                (s * hx, hy, hz), (s * fx, fz),
                kf, ky, af, ay,
                rf, rt, rta, tibia_spurs=sp,
            ))

    return bones


# =============================================================================
# STAGE 4 RICH PIXEL-ART PAINTER (Mahogany Mosaic + Specular Glaze & Obsidian Coat!)
# =============================================================================
def _cube_world_pt(box, x, y, z):
    """Transforms a cube-local sample point through its cube rotation into seamless rest world space."""
    rot_deg = box.get("rotation")
    if not rot_deg:
        return x, y, z
    piv = box["pivot"]
    R = euler(rot_deg)
    dx, dy, dz = x - piv[0], y - piv[1], z - piv[2]
    wx = piv[0] + R[0][0] * dx + R[0][1] * dy + R[0][2] * dz
    wy = piv[1] + R[1][0] * dx + R[1][1] * dy + R[1][2] * dz
    wz = piv[2] + R[2][0] * dx + R[2][1] * dy + R[2][2] * dz
    return wx, wy, wz


def _paint_setae_fringe(box, face, x, y, z, pal):
    """Paints crisp, jagged, shaggy Minecraft-pixel golden-straw bristle tufts (Detail #4!)."""
    axis = box.get("_fringe_axis", "x")
    if axis == "x" and face not in ("east", "west"):
        return (0, 0, 0, 0)
    if axis == "z" and face not in ("north", "south"):
        return (0, 0, 0, 0)

    x0, x1, y0, y1, z0, z1 = box["_fringe_bounds"]
    v_down = max(0.0, min(1.0, (y1 - y) / max(0.01, y1 - y0)))
    along = z if axis == "x" else x
    strand_i = int(math.floor(along * 2.6))
    sub_u = (along * 2.6) - strand_i

    h1 = hash3(strand_i + 17, int(y0 * 10), 41 if axis == "x" else 83)
    h2 = hash3(strand_i * 3 + 7, int(z0 * 10), 19)

    tuft_len = 0.52 + 0.46 * h1
    if v_down > tuft_len:
        return (0, 0, 0, 0)
    if v_down > 0.38:
        gap_prob = (v_down - 0.38) / max(0.08, tuft_len - 0.38)
        if abs(sub_u - 0.5) > 0.50 - 0.22 * gap_prob:
            return (0, 0, 0, 0)
        if h2 < 0.14 and v_down > 0.60:
            return (0, 0, 0, 0)

    is_outer = (box.get("_part") == "setae_outer")
    c_root = pal["setae_o_root"] if is_outer else pal["setae_i_root"]
    c_mid  = pal["setae_o_mid"]  if is_outer else pal["setae_i_mid"]
    c_tip  = pal["setae_o_tip"]  if is_outer else pal["setae_i_tip"]

    col = mix(c_root, c_mid, smooth(v_down * 1.45))
    col = mix(col, c_tip, smooth((v_down - 0.44) * 1.85))
    strand_sh = 0.84 + 0.30 * h2
    return clamp_rgb(shade(col, strand_sh)) + (255,)


def _paint_rhino_wing(box, face, x, y, z, seg_idx, pal):
    """Paints broad curved notched almond-leaf golden-parchment rhino beetle wings (Take Off & Flying!)."""
    if face not in ("up", "down"):
        return (0, 0, 0, 0)
    s = box.get("_wing_side", 1)
    x0, x1, z0, z1 = box["_wing_bounds"]
    if s > 0:
        u_loc = max(0.0, min(1.0, (x - x0) / max(0.01, x1 - x0)))
    else:
        u_loc = max(0.0, min(1.0, (x1 - x) / max(0.01, x1 - x0)))
    u_all = (u_loc * 0.495) if seg_idx == 0 else (0.490 + u_loc * 0.510)
    v_chord = max(0.0, min(1.0, (z - z0) / max(0.01, z1 - z0)))

    lead_min = 0.06 + 0.14 * max(0.0, 1.0 - u_all * 3.5) ** 2 + 0.28 * max(0.0, (u_all - 0.52) / 0.48) ** 2.0
    trail_max = 0.52 + 0.44 * math.sin(min(1.0, u_all * 1.15) * math.pi * 0.78) - 0.46 * max(0.0, (u_all - 0.56) / 0.44) ** 1.55
    trail_max -= 0.08 * math.exp(-((u_all - 0.46) / 0.042) ** 2)
    trail_max -= 0.05 * math.exp(-((u_all - 0.76) / 0.032) ** 2)

    if u_all > 0.78:
        dtip = math.hypot((u_all - 0.76) / 0.24, (v_chord - 0.41) / 0.24)
        if dtip > 1.0:
            return (0, 0, 0, 0)
    if v_chord < lead_min or v_chord > trail_max:
        return (0, 0, 0, 0)

    c_spar  = pal["wing_spar"]
    c_vein  = pal["wing_vein"]
    c_memb  = pal["wing_memb"]
    c_smoke = pal["wing_smoke"]
    c_glow  = pal["wing_glow"]

    if v_chord < lead_min + 0.085 * (1.0 - 0.45 * u_all):
        return c_spar + (255,)
    if 0.45 < u_all < 0.56 and v_chord < lead_min + 0.20:
        return mix(c_spar, c_vein, 0.35) + (255,)

    vein = False
    for slope, off in ((0.14, 0.15), (0.36, 0.18), (0.60, 0.22), (0.86, 0.26)):
        lv = off + slope * min(u_all, 0.52) + (0.14 * (u_all - 0.52) if u_all > 0.52 else 0.0)
        if abs(v_chord - lv) < 0.024 and u_all < 0.90:
            vein = True
    if abs(u_all - 0.49) < 0.018 and v_chord < trail_max - 0.06:
        vein = True
    if abs(u_all - 0.72) < 0.015 and lead_min + 0.10 < v_chord < trail_max - 0.12:
        vein = True
    if vein:
        return c_vein + (255,)

    tint = smooth(u_all * 0.72 + v_chord * 0.26)
    col = mix(c_memb, c_smoke, tint * 0.58)
    # Subtle painterly pixel-art cell shimmer across parchment wing membrane
    hn = hash3(int(math.floor(u_all * 26)), int(math.floor(v_chord * 14)), 33)
    col = shade(col, 0.94 + 0.12 * hn)
    if 0.62 < u_all < 0.92 and v_chord < 0.52:
        col = mix(col, c_glow, 0.36)
    if trail_max - v_chord < 0.045:
        col = mix(col, c_vein, 0.42)
    if face == "down":
        col = shade(col, 0.90)
    return clamp_rgb(col) + (255,)


def make_paint_rhino(coat="mahogany", look="painted"):
    """Creates the crisp Minecraft pixel-art mosaic painter for either coat ('mahogany' or 'obsidian')."""
    pal = COAT_PALETTES[coat]
    f_bias = {"up": 1.09, "north": 1.00, "south": 0.94, "east": 0.96, "west": 0.96, "down": 0.78}

    def paint(box, face, x, y, z):
        part = box.get("_part", "body")
        if part in ("setae_outer", "setae_inner"):
            return _paint_setae_fringe(box, face, x, y, z, pal)
        if part == "wing_inner":
            return _paint_rhino_wing(box, face, x, y, z, seg_idx=0, pal=pal)
        if part == "wing_outer":
            return _paint_rhino_wing(box, face, x, y, z, seg_idx=1, pal=pal)

        if look == "detail":
            # Stage 3 flat sculptural detail fallback
            o, sz = box["origin"], box["size"]
            base = DETAIL_PALETTE.get(part, (140, 120, 110))
            fb = f_bias.get(face, 1.0)
            ux = (x - o[0]) / max(sz[0], 0.01)
            uy = (y - o[1]) / max(sz[1], 0.01)
            uz = (z - o[2]) / max(sz[2], 0.01)
            a, b = (ux, uz) if face in ("up", "down") else ((ux, uy) if face in ("north", "south") else (uz, uy))
            edge = 0.93 if (a < 0.06 or a > 0.94 or b < 0.06 or b > 0.94) else 1.0
            return clamp_rgb(tuple(c * fb * edge for c in base)) + (255,)

        # Clean cube-local coordinates for tidy bevel shading + ultra-subtle aligned Minecraft pixel grain!
        o, sz = box["origin"], box["size"]
        ux = max(0.0, min(1.0, (x - o[0]) / max(sz[0], 0.01)))
        uy = max(0.0, min(1.0, (y - o[1]) / max(sz[1], 0.01)))
        uz = max(0.0, min(1.0, (z - o[2]) / max(sz[2], 0.01)))
        fa, fb_uv = (ux, uz) if face in ("up", "down") else ((ux, uy) if face in ("north", "south") else (uz, uy))
        # Subtle crisp sculptural edge bevel (like Stage 3, keeping every plate razor-clean!)
        is_edge = (fa < 0.07 or fa > 0.93 or fb_uv < 0.07 or fb_uv > 0.93)
        bevel = 0.94 if is_edge else 1.0
        # Ultra-subtle aligned local pixel-art grain (±4% max — ZERO random blotches or camo spots!)
        lx = int(math.floor((x - o[0]) * 1.4))
        ly = int(math.floor((y - o[1]) * 1.4))
        lz = int(math.floor((z - o[2]) * 1.4))
        grain = 0.96 + 0.08 * hash3(lx + 19, ly + 47, lz + 73)

        # Smooth world-space position ONLY for smooth continuous anatomical gradients (never random noise!)
        wx, wy, wz = _cube_world_pt(box, x, y, z)
        ax = abs(wx)
        fb = f_bias.get(face, 1.0)

        # --- 1. SLEEK LACQUERED ELYTRA DOME (Smooth Gradient + Subtle Ribs + Clean Glossy Sheen!) ---
        if part in ("elytron_top", "elytron_side"):
            if face == "down":
                return clamp_rgb(shade(pal["shell_under"], 0.96 * grain)) + (255,)
            # Smooth continuous height gradient: deep oxblood flank -> burnished cherry-mahogany crown!
            h_u = smooth((wy - 10.2) / 9.8)
            col = mix(pal["shell_deep"], pal["shell_dark"], smooth(h_u * 1.45))
            col = mix(col, pal["shell_mid"], smooth((h_u - 0.16) * 1.35))
            col = mix(col, pal["shell_bright"], smooth((h_u - 0.56) * 1.75) * 0.72)

            # Smooth anatomical edge darkening along midline suture, front collar, and rear taper
            if ax < 1.25:
                col = mix(col, pal["shell_deep"], 0.48 * smooth(1.0 - ax / 1.25))
            if wz < 0.4:
                col = mix(col, pal["shell_deep"], 0.36 * smooth((0.4 - wz) / 2.4))
            if wz > 16.8:
                col = mix(col, pal["shell_deep"], 0.38 * smooth((wz - 16.8) / 3.4))

            # Subtle orderly longitudinal scarab striae grooves (clean & architectural!)
            stria = math.sin(ax * 3.8)
            if ax > 1.3 and stria > 0.78 and wy > 12.2:
                col = mix(col, pal["shell_stria"], 0.18)

            # CLEAN, TIDY GLOSSY SPECULAR SHEEN on upper-front convex dome bevel (zero jagged noise!)
            if wy > 16.4 and face in ("up", "east", "west", "north"):
                d_sheen = math.hypot((ax - 4.9) / 2.6, (wz - 4.8) / 3.4)
                if d_sheen < 1.0:
                    col = mix(col, pal["shell_halo"], 0.34 * smooth(1.0 - d_sheen))
                # Small tidy smooth specular catchlight highlight along the curved shoulder
                d_glint = math.hypot((ax - 4.8) / 0.95, (wz - 4.5) / 1.35)
                if d_glint < 0.78 and wy > 17.6:
                    col = mix(col, pal["shell_spec"], 0.78 * smooth(1.0 - d_glint / 0.78))

            # Very gentle clean tile warmth (±5%) + subtle panel bevel
            tile = 0.95 + 0.10 * hash3(int(math.floor((x - o[0]) * 0.9)), int(math.floor((y - o[1]) * 0.9)), int(math.floor((z - o[2]) * 0.9)))
            return clamp_rgb(shade(col, fb * bevel * tile)) + (255,)

        if part == "elytron_rim":
            return clamp_rgb(shade(pal["shell_rim"], fb * bevel * grain)) + (255,)
        if part == "elytron_seam":
            return clamp_rgb(shade(pal["shell_seam"], fb * grain)) + (255,)
        if part == "scutellum":
            sheen = smooth(1.0 - math.hypot(wx / 2.2, (wz - 0.5) / 2.6))
            col = mix(pal["scutellum"], pal["shell_dark"], 0.25 * sheen)
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        # --- 2. GLEAMING 5-RING RIBBED DORSAL ABDOMEN (exposed when elytra pop open!) ---
        if part == "dorsal_abdomen":
            return clamp_rgb(shade(pal["dorsal_ab"], fb * grain)) + (255,)
        if part == "tergite_rib":
            sheen = smooth(1.0 - ax / 6.2)
            col = mix(pal["dorsal_ab"], pal["tergite_hi"], 0.45 + 0.45 * sheen)
            if face == "up" and ax < 2.2:
                col = mix(col, pal["shell_halo"], 0.18)
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        # --- 3. CLEAN SLEEK ARMORED PRONOTUM & HEAD (Zero Camo Blotches!) ---
        if part in ("pronotum", "pronotum_crest", "head"):
            h_p = smooth((wy - 8.2) / 12.8)
            col = mix(pal["armor_deep"], pal["armor_mid"], 0.35 + 0.65 * h_p)
            if part == "pronotum_crest":
                col = mix(col, pal["armor_hi"], 0.45 + 0.35 * smooth((wy - 14.0) / 7.5))
                if face == "up" and wy > 18.0:
                    col = mix(col, pal["armor_bevel"], 0.32)
            elif part == "pronotum" and face == "up" and wy > 15.0:
                col = mix(col, pal["armor_hi"], 0.28)
            # Subtle upper-edge highlight / lower-edge crevice depth on each armor plate
            edge_mod = (1.05 if (face != "down" and uy > 0.88) else (0.94 if is_edge else 1.0))
            return clamp_rgb(shade(col, fb * edge_mod * grain)) + (255,)

        # --- 4. SWEEPING CURVED HORN & BASAL SPUR (Smooth Sculpted Chitin!) ---
        if part in ("horn", "horn_keel"):
            h_u = smooth((wy - 10.8) / 14.2)
            col = mix(pal["horn_base"], pal["horn_mid"], 0.25 + 0.75 * h_u)
            if part == "horn_keel":
                col = mix(col, pal["horn_hi"], 0.30 + 0.50 * h_u)
            if face in ("north", "up") and wy > 16.0:
                col = mix(col, pal["armor_bevel"], 0.28 * smooth((wy - 16.0) / 9.0))
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        # --- 5. RECESSED GLOSSY EYES & 3-BEAD CLUBBED ANTENNAE ---
        if part == "eye_glint":
            return pal["eye_glint"] + (255,)
        if part == "eye":
            col = pal["eye_rim"] if uy < 0.18 else pal["eye_dark"]
            return clamp_rgb(shade(col, fb)) + (255,)
        if part == "antenna":
            return clamp_rgb(shade(pal["ant_dark"], fb * bevel * grain)) + (255,)
        if part == "antenna_club":
            col = pal["ant_club_b"] if (int(ux * 4.2) % 2 == 1) else pal["ant_club_a"]
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        if part == "wing_spar":
            return clamp_rgb(shade(pal["wing_spar"], fb * grain)) + (255,)

        # --- 6. CLEAN COHESIVE ARMORED LEGS (Subtle Burnished Joints + Glossy Claws!) ---
        if part in ("leg_coxa", "leg_femur", "leg_tibia"):
            col = mix(pal["leg_dark"], pal["leg_mid"], 0.45 + 0.45 * uy)
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)
        if part == "leg_joint":
            col = mix(pal["leg_joint_lo"], pal["leg_joint_hi"], 0.35 + 0.45 * uy)
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)
        if part == "leg_spur":
            return clamp_rgb(shade(pal["leg_spur"], fb * bevel * grain)) + (255,)
        if part == "leg_tarsus":
            return clamp_rgb(shade(pal["leg_claw"], fb * bevel * grain)) + (255,)
        if part == "belly":
            return clamp_rgb(shade(pal["belly"], fb * grain)) + (255,)

        return clamp_rgb(shade(pal["armor_mid"], fb * grain)) + (255,)

    return paint


def build_model(form="male", coat=COAT, look=WORKSHOP_LOOK):
    bones = build_bones(form=form)
    clashes = face_clashes(bones)
    uv_bones, rows, tw, th = paint_faces(bones, TEXELS, make_paint_rhino(coat=coat, look=look), world_coords=False)
    mn, mx, bone_min_y = world_bounds(bones)
    px_to_b = MODEL_SCALE / 16.0
    stats = {
        "form": form,
        "coat": coat,
        "look": look,
        "bones": len(bones),
        "boxes": sum(len(b.get("cubes", [])) for b in bones),
        "clashes": len(clashes),
        "clash_list": clashes,
        "min_px": mn,
        "max_px": mx,
        "span_x_b": (mx[0] - mn[0]) * px_to_b,
        "height_y_b": (mx[1] - mn[1]) * px_to_b,
        "length_z_b": (mx[2] - mn[2]) * px_to_b,
        "min_y_px": mn[1],
        "tex_size": (tw, th),
    }
    return uv_bones, rows, tw, th, stats


def main():
    for form in ("male", "female"):
        for coat in ("mahogany", "obsidian"):
            uv_bones, rows, tw, th, st = build_model(form=form, coat=coat, look="painted")
            mn, mx = st["min_px"], st["max_px"]
            print(
                f"[{form:6s}/{coat:8s}] bones={st['bones']} boxes={st['boxes']} clashes={st['clashes']} "
                f"tex={tw}x{th} minY={st['min_y_px']:.4f}px | "
                f"L={st['length_z_b']:.3f}b Span={st['span_x_b']:.3f}b H={st['height_y_b']:.3f}b"
            )
            if st["clashes"]:
                for cl in st["clash_list"][:8]:
                    print("  CLASH:", cl)


if __name__ == "__main__":
    main()
