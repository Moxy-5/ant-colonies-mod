"""African Bark Cicada (Platypleura / Brevisana savanna bark cicada) — Stage 2-4 Sculpted Detail & Pixel-Art Paint.

Singing Insects Savanna Ambience (docs/plans/singing-insects.md, docs/handoff/singing_insects_request.md).
Inspiration Reference: references/inspiration/cicada.jpg
Entity ID: antcolonies:cicada (savanna, 'six_legged' family).

Design & Budget:
  - MODEL_SCALE = 0.145 (110.345 model px = 1.0 real block; 1 px = 0.0090625 b)
  - Folded length (brow to folded wing tips): ~33.2 px = 0.301 blocks
  - Open 4-wing span: ~56.0 px = 0.508 blocks
  - Lightweight 64-67 boxes across 34 bones (0 face clashes, exact y = 0.000 bark plane)
  - Render with RenderType.entityTranslucent for alpha-carved almond-teardrop lacy glass wings!
  - Shared 256x256 RGBA atlas across BOTH Male (cicada.geo.json w/ ventral tymbal opercula)
    and Female (cicada_female.geo.json w/ slim rear ovipositor spike)!
  - 2 Shared-Geo Coats:
      1. bark_camo  (cicada.png)       — Mottled grey-brown African bark camo, amber-garnet eyes,
                                         parchment-veined mottled smoky-clear glass wings
      2. sun_amber  (cicada_amber.png) — Reference-inspired charcoal-espresso thorax, warm amber-ochre
                                         banded abdomen, glowing ruby-vermilion faceted eyes & golden-veined wings

Run:
    python tools/cicada_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, mix, shade, hash3, smooth, paint_faces, png, face_clashes,
    euler, rot, turn_y, turn_z, mat_mul, mat_vec, vadd, vsub,
)
from insect_prey_common import box_along_x, world_bounds, clamp_rgb  # noqa: E402

MODEL_SCALE = 0.145  # 110.345 px = 1.0 block -> ~0.30b folded, ~0.51b open span
TEXELS = 4.0         # crisp 256x256 RGBA atlas (5.0 on wings via per-part sizing if needed)

CICADA_VARIANTS = [
    ("bark_camo", "Savanna Bark Camo",
     "Default (~65%) · Mottled grey-brown tree-bark camouflage, subtle W-shield, warm garnet eyes & smoky parchment-veined glass wings"),
    ("sun_amber", "Sun-Amber Bushveld",
     "Reference Morph (~35%) · Charcoal-espresso thorax, warm ochre-amber striped abdomen, ruby-vermilion faceted eyes & golden-veined wings"),
]

PALETTES = {
    "bark_camo": {
        "thorax_hi":    (144, 130, 110),  # sunlit weathered lichen-taupe bark ridge
        "thorax_mid":   (104, 92, 78),    # mottled savanna bark grey-brown
        "thorax_dark":  (58, 50, 44),     # deep bark furrow & classic thoracic W-mark
        "scutellum":    (152, 134, 106),  # pale bark-buff cruciform X-crest
        "head_mid":     (112, 98, 84),    # blunt mottled head dome
        "clypeus_hi":   (146, 128, 102),  # pale striated nose ridge
        "clypeus_dark": (72, 60, 50),     # transverse postclypeus grooves
        "eye_hi":       (206, 98, 58),    # warm sunlit amber-garnet eye crown
        "eye_mid":      (158, 66, 38),    # deep garnet-russet bulging eye
        "eye_dark":     (94, 38, 24),     # shaded eye underside
        "eye_glint":    (252, 228, 198),  # crisp specular catchlight pixel
        "ocellus":      (236, 152, 46),   # glowing amber-ruby crown ocelli
        "antenna":      (64, 52, 44),
        "rostrum":      (78, 62, 50),
        "ab_band_hi":   (156, 132, 96),   # warm bark-ochre tergite stripe
        "ab_band_mid":  (118, 98, 74),    # mottled warm umber tergite
        "ab_dark":      (56, 46, 38),     # dark inter-segment bark band
        "belly_hi":     (176, 158, 128),  # pale dusty-cream ventral sternites
        "belly_mid":    (138, 122, 98),
        "operculum_hi": (184, 162, 126),  # pale resonating male ventral sound plates
        "operculum_lo": (132, 112, 86),
        "ovipositor":   (62, 48, 40),
        "wing_root_hi": (178, 144, 92),   # warm lichen-ochre triangular wing root
        "wing_root_lo": (118, 92, 62),
        "wing_costal":  (124, 106, 82),   # stout mottled bark-ochre leading costal vein
        "wing_vein":    (168, 150, 118),  # crisp parchment-buff branching veins
        "wing_vein_dk": (86, 74, 60),     # dark mottled cross-vein knots
        "wing_cell_a":  (188, 196, 194),  # clear pale glass cell
        "wing_cell_b":  (116, 112, 106),  # smoky bark-mottled glass cell
        "leg_hi":       (118, 96, 76),
        "leg_mid":      (86, 68, 54),
        "leg_dark":     (52, 40, 34),
        "leg_cuff":     (146, 120, 92),
    },
    "sun_amber": {
        "thorax_hi":    (76, 68, 68),     # crisp charcoal-slate bevel highlight (from reference!)
        "thorax_mid":   (48, 42, 44),     # deep velvety charcoal-obsidian thorax
        "thorax_dark":  (28, 24, 26),     # rich dark furrow
        "scutellum":    (194, 118, 42),   # warm burnt-amber X-crest accent
        "head_mid":     (54, 46, 48),     # dark charcoal blunt head
        "clypeus_hi":   (112, 74, 46),    # warm bronze-brown striated nose
        "clypeus_dark": (42, 32, 28),
        "eye_hi":       (242, 74, 44),    # iconic glowing ruby-vermilion faceted eye!
        "eye_mid":      (206, 44, 28),    # vibrant crimson-red compound eye
        "eye_dark":     (132, 24, 18),    # deep ruby eye shadow
        "eye_glint":    (255, 224, 204),  # crisp specular glint
        "ocellus":      (252, 112, 48),   # glowing ruby-orange crown ocelli
        "antenna":      (94, 60, 38),     # warm chestnut whisker antennae
        "rostrum":      (72, 46, 32),
        "ab_band_hi":   (224, 134, 38),   # glowing burnt-orange/ochre abdomen stripe!
        "ab_band_mid":  (178, 96, 26),    # warm honey-amber tergite
        "ab_dark":      (40, 30, 26),     # crisp jet-umber alternating stripe!
        "belly_hi":     (208, 134, 52),   # warm amber ventral plates
        "belly_mid":    (148, 86, 34),
        "operculum_hi": (222, 148, 56),   # golden-amber male sound plates!
        "operculum_lo": (152, 92, 36),
        "ovipositor":   (52, 34, 26),
        "wing_root_hi": (236, 148, 36),   # signature bright golden-orange triangular wing root!
        "wing_root_lo": (166, 86, 22),
        "wing_costal":  (214, 148, 62),   # golden-amber arched costal vein!
        "wing_vein":    (216, 178, 114),  # crisp warm gold-parchment lacy veins!
        "wing_vein_dk": (128, 96, 56),
        "wing_cell_a":  (178, 186, 198),  # clear silvery-glass pane
        "wing_cell_b":  (88, 92, 102),    # smoky translucent glass mottling
        "leg_hi":       (136, 78, 48),    # warm mahogany-russet leg highlight!
        "leg_mid":      (98, 54, 34),     # rich chestnut-brown insect legs
        "leg_dark":     (54, 30, 22),     # dark tarsal tips
        "leg_cuff":     (168, 102, 54),   # warm amber knee/joint accent
    },
}


def _lean_leg_3(
    prefix, s, parent, hip, foot_xz,
    knee_frac, knee_y, ankle_frac, ankle_y,
    r_femur, r_tibia, r_tarsus,
    thick_front=False,
    part_femur="leg_femur", part_tibia="leg_tibia", part_tarsus="leg_tarsus",
    foot_y=0.0,
):
    """Compact Minecraft-native 3-bone articulated cicada leg (3-4 cubes/leg) with exact y=0 grounding."""
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    r3 = R
    pad_ry = r_tarsus * 0.85

    y3 = foot_y + pad_ry * 0.85
    for _ in range(4):
        a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))
        y3 = foot_y + pad_ry * math.cos(math.radians(abs(a3)))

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
    fem_cubes = [
        box_along_x(
            s, ux0 - r_femur * 0.28, ux0 + L1 + r_femur * 0.30,
            hy - r_femur * 0.96, hy + r_femur * 1.00,
            hz - r_femur * 0.92, hz + r_femur * 0.92,
            part_femur,
        ),
    ]
    if thick_front:
        fem_cubes.append(box_along_x(
            s, ux0 + L1 * 0.14, ux0 + L1 * 0.78,
            hy - r_femur * 1.48, hy + r_femur * 0.72,
            hz - r_femur * 1.12, hz + r_femur * 1.12,
            part_femur,
        ))

    tx0 = (hx + s * L1) / s
    tib_cubes = [
        box_along_x(
            s, tx0 - r_tibia * 0.30, tx0 + L2 + r_tibia * 0.28,
            hy - r_tibia * 0.92, hy + r_tibia * 0.92,
            hz - r_tibia * 0.88, hz + r_tibia * 0.88,
            part_tibia,
        ),
    ]

    mx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        box_along_x(
            s, mx0 - r_tarsus * 0.30, mx0 + L3,
            hy - pad_ry, hy + pad_ry * 0.88,
            hz - r_tarsus * 0.92, hz + r_tarsus * 0.92,
            part_tarsus,
        ),
    ]

    return [
        {"name": f"{prefix}_femur",  "parent": parent,            "pivot": p_femur,  "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia",  "parent": f"{prefix}_femur", "pivot": p_tibia,  "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia", "pivot": p_tarsus, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def build_bones(sex="male"):
    """Builds the Stage 2-4 African Bark Cicada skeleton.
    sex='both' includes BOTH male opercula AND female ovipositor so paint_faces packs ONE
    unified shared UV atlas usable identically by both cicada.geo.json and cicada_female.geo.json!
    """
    bones = []
    bones.append({"name": "root", "parent": None, "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # =========================================================================
    # CHUNKY ROUNDED-BARREL THORAX (blends seamlessly into broad blunt head!)
    # =========================================================================
    body_cubes = [
        # Broad collared pronotum flush behind head (zero pinched neck!)
        cube([-4.75, 3.60, -10.35], [4.75, 8.40, -7.05], "pronotum"),
        cube([-3.95, 8.20, -10.15], [3.95, 9.15, -7.25], "pronotum"),
        # Stout domed mesonotum barrel (classic chunky cicada flight muscles!)
        cube([-4.95, 3.35, -7.15], [4.95, 8.75, -2.00], "mesonotum"),
        cube([-4.05, 8.55, -6.95], [4.05, 9.85, -2.25], "mesonotum"),
        cube([-2.80, 9.65, -6.55], [2.80, 10.35, -2.75], "mesonotum"),
        # Raised cruciform scutellum X-crest at rear dorsal thorax
        cube([-2.05, 8.65, -2.15], [2.05, 9.88, -0.35], "scutellum"),
        # Tapered metathorax waist into abdomen
        cube([-4.35, 3.55, -2.10], [4.35, 8.38, -0.30], "mesonotum"),
        # Ventral sternum chest plate
        cube([-3.65, 2.75, -9.90], [3.65, 3.68, -0.75], "sternum"),
    ]
    bones.append({
        "name": "body", "parent": "root",
        "pivot": [0.0, 5.8, -5.2],
        "cubes": body_cubes,
    })

    # =========================================================================
    # BROAD BLUNT HEAD + BOLD 2-TIER FACETED BULGING EYES + 3 CROWN OCELLI
    # =========================================================================
    head_cubes = [
        # Broad rounded cranium flush with pronotum width (matches Front view!)
        cube([-4.15, 4.05, -13.25], [4.15, 8.25, -10.10], "head_core"),
        cube([-3.35, 8.05, -12.95], [3.35, 8.85, -10.35], "head_core"),
        # Rounded striated postclypeus ("striped cicada nose")
        cube([-2.45, 3.45, -14.55], [2.45, 7.25, -13.05], "clypeus"),
        cube([-1.72, 3.15, -15.10], [1.72, 6.35, -14.35], "clypeus"),
        # Bold 2-tier faceted bulging compound eyes on upper outer temples (Hero & Front views!)
        cube([3.75, 4.65, -13.20], [5.45, 8.05, -10.45], "eye"),
        cube([5.25, 5.20, -12.75], [6.00, 7.50, -10.90], "eye"),
        cube([-5.45, 4.65, -13.20], [-3.75, 8.05, -10.45], "eye"),
        cube([-6.00, 5.20, -12.75], [-5.25, 7.50, -10.90], "eye"),
        # 3 tiny jewel ocelli in a triangle on the forehead crown
        cube([-0.42, 8.68, -12.60], [0.42, 9.15, -11.95], "ocellus"),
        cube([0.92, 8.68, -11.65], [1.68, 9.13, -11.02], "ocellus"),
        cube([-1.68, 8.68, -11.65], [-0.92, 9.13, -11.02], "ocellus"),
    ]
    bones.append({
        "name": "head", "parent": "body",
        "pivot": [0.0, 5.9, -10.2],
        "cubes": head_cubes,
    })

    # Short crisp slightly elbowed whisker-antennae (matches Hero & Front views!)
    for s, tag in ((1, "l"), (-1, "r")):
        ax = s * 2.25
        bones.append({
            "name": f"antenna_{tag}", "parent": "head",
            "pivot": [ax, 7.25, -14.05],
            "rotation": [-18.0, -s * 28.0, 0.0],
            "cubes": [
                cube([ax - 0.28, 6.98, -16.20], [ax + 0.28, 7.52, -13.95], "antenna"),
                cube([ax - 0.20, 7.26, -17.55], [ax + 0.20, 7.68, -16.05], "antenna"),
            ],
        })

    # Hinged piercing-sucking sap rostrum tucked along ventral chest
    bones.append({
        "name": "rostrum", "parent": "head",
        "pivot": [0.0, 3.55, -13.35],
        "rotation": [0.0, 0.0, 0.0],
        "cubes": [
            cube([-0.55, 2.50, -13.75], [0.55, 3.60, -11.70], "rostrum"),
            cube([-0.36, 2.34, -11.80], [0.36, 3.12, -7.25], "rostrum"),
        ],
    })

    # =========================================================================
    # PLUMP STEPPED-TAPER BANDED ABDOMEN (2 articulated bones for `sing`!)
    # =========================================================================
    ab1_cubes = [
        cube([-4.26, 3.40, -0.50], [4.26, 8.26, 3.25], "ab_seg"),
        cube([-3.40, 8.08, -0.32], [3.40, 9.02, 3.05], "ab_seg"),
        cube([-3.82, 3.60, 3.15], [3.82, 7.88, 6.50], "ab_seg"),
        cube([-3.00, 7.70, 3.30], [3.00, 8.52, 6.30], "ab_seg"),
        cube([-3.12, 2.90, -0.28], [3.12, 3.68, 6.20], "ab_belly"),
    ]
    bones.append({
        "name": "abdomen_1", "parent": "body",
        "pivot": [0.0, 5.75, -0.45],
        "cubes": ab1_cubes,
    })

    # Male paired oval ventral tymbal opercula (kept on 'male' & 'both', empty on 'female')
    for s, tag in ((1, "l"), (-1, "r")):
        op_cubes = []
        if sex in ("male", "both"):
            x0, x1 = (0.28, 3.70) if s > 0 else (-3.70, -0.28)
            op_cubes.append(cube([x0, 2.26, -0.72], [x1, 3.10, 2.98], "operculum"))
        bones.append({
            "name": f"operculum_{tag}", "parent": "abdomen_1",
            "pivot": [s * 1.8, 3.05, -0.55],
            "cubes": op_cubes,
        })

    # Rear tapered bullet tip + Female slim ovipositor spike
    ab2_cubes = [
        cube([-3.05, 3.95, 6.35], [3.05, 7.35, 8.95], "ab_seg"),
        cube([-2.10, 4.42, 8.80], [2.10, 6.72, 10.80], "ab_seg"),
        cube([-1.15, 4.82, 10.65], [1.15, 6.10, 12.05], "ab_seg"),
    ]
    if sex in ("female", "both"):
        ab2_cubes.append(cube([-0.40, 4.22, 10.35], [0.40, 4.98, 13.85], "ovipositor"))
    bones.append({
        "name": "abdomen_2", "parent": "abdomen_1",
        "pivot": [0.0, 5.65, 6.35],
        "cubes": ab2_cubes,
    })

    # =========================================================================
    # SCULPTED ALMOND-TEARDROP LACY GLASS WINGS (Alpha-carved in RGBA painter!)
    # One crisp thin pane per segment -> zero Z-fighting, true curved teardrop silhouette,
    # glowing triangular basal root hinge + branching reticulated veins over clear glass!
    # Open span: 2 * 28.0 = 56.0 px (0.508b); Folded length brow->tip: 33.4 px (0.303b)!
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        # Inner forewing (x = 3.75 -> 16.95, full chord z = -6.75..+1.35)
        fw_in_piv = [s * 3.75, 8.55, -5.50]
        fw_in_cubes = [
            box_along_x(s, 3.75, 16.95, 8.38, 8.68, -6.75, 1.35, "forewing_in",
                        _side=s, _u0=3.75, _u1=16.95),
        ]
        bones.append({
            "name": f"forewing_{tag}", "parent": "body",
            "pivot": fw_in_piv,
            "cubes": fw_in_cubes,
        })

        # Outer forewing tip (x = 16.95 -> 28.00, tapering gracefully via alpha mask to almond tip!)
        fw_tip_piv = [s * 16.95, 8.55, -5.50]
        fw_tip_cubes = [
            box_along_x(s, 16.97, 28.00, 8.40, 8.66, -6.68, 1.15, "forewing_tip",
                        _side=s, _u0=16.97, _u1=28.00),
        ]
        bones.append({
            "name": f"forewing_{tag}_tip", "parent": f"forewing_{tag}",
            "pivot": fw_tip_piv,
            "cubes": fw_tip_cubes,
        })

        # Shorter broad curved lacy hindwing lobe (tucks neatly inside forewing roof-tent!)
        hw_piv = [s * 3.50, 7.85, -2.55]
        hw_cubes = [
            box_along_x(s, 3.50, 17.60, 7.72, 7.96, -3.45, 3.15, "hindwing",
                        _side=s, _u0=3.50, _u1=17.60),
        ]
        bones.append({
            "name": f"hindwing_{tag}", "parent": "body",
            "pivot": hw_piv,
            "cubes": hw_cubes,
        })

    # =========================================================================
    # 6 COMPACT BARK-HUGGING LEGS (tightened Minecraft-native stance from reference!)
    # Exact y = 0.000 contact plane; thickened gripping fore-femora!
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        # Pair 1: Thickened front bark-hugging legs reaching forward beside eyes
        bones.extend(_lean_leg_3(
            f"leg_{tag}1", s, "body",
            hip=(s * 3.25, 3.80, -8.85),
            foot_xz=(s * 6.95, -13.65),
            knee_frac=0.45, knee_y=5.15,
            ankle_frac=0.78, ankle_y=1.75,
            r_femur=0.95, r_tibia=0.60, r_tarsus=0.46,
            thick_front=True,
            part_femur="leg_femur_f",
        ))
        # Pair 2: Sturdy compact mid legs
        bones.extend(_lean_leg_3(
            f"leg_{tag}2", s, "body",
            hip=(s * 3.55, 3.65, -5.05),
            foot_xz=(s * 8.15, -4.45),
            knee_frac=0.44, knee_y=5.20,
            ankle_frac=0.78, ankle_y=1.75,
            r_femur=0.76, r_tibia=0.56, r_tarsus=0.44,
        ))
        # Pair 3: Strong rear climbing legs braced behind waist
        bones.extend(_lean_leg_3(
            f"leg_{tag}3", s, "body",
            hip=(s * 3.35, 3.70, -1.55),
            foot_xz=(s * 8.05, 4.35),
            knee_frac=0.45, knee_y=5.30,
            ankle_frac=0.79, ankle_y=1.80,
            r_femur=0.80, r_tibia=0.58, r_tarsus=0.45,
        ))

    return bones


def _wing_rgba(P, is_bark, part, s, x, y, z, face):
    """Procedural pixel-art alpha-carved almond-teardrop lacy cicada wing!
    Matches references/inspiration/cicada.jpg: arched costal spar, glowing triangular root,
    branching reticulated gold/parchment veins, and translucent smoky-clear glass cells.
    """
    # Thin side edges are invisible so only clean top/bottom glass surfaces & leading edge show
    if part in ("forewing_in", "forewing_tip"):
        # Global span u in [0..1] from shoulder (3.75) to wingtip (28.00)
        ux = abs(x)
        u = max(0.0, min(1.0, (ux - 3.75) / (28.00 - 3.75)))
        # Chord v in [0..1] from leading edge (-6.75) to trailing edge (+1.35)
        v = max(0.0, min(1.0, (z - (-6.75)) / (1.35 - (-6.75))))

        # Sculpted cicada almond-teardrop outline:
        # Leading edge arches gently forward near mid-span then curves back to rounded apex
        lead = 0.04 + 0.14 * ((u - 0.38) ** 2) + (0.28 * ((u - 0.72) / 0.28) ** 2 if u > 0.72 else 0.0)
        # Trailing edge swells generously from narrow wing-root to broad mid-cell, then tapers cleanly
        if u < 0.20:
            trail = 0.34 + 0.56 * (u / 0.20) ** 0.72
        elif u < 0.62:
            trail = 0.90 + 0.06 * math.sin(((u - 0.20) / 0.42) * math.pi)
        else:
            t_out = (u - 0.62) / 0.38
            trail = 0.90 * (1.0 - t_out ** 1.65) + 0.38 * (t_out ** 1.65)

        if v < lead or v > trail or u > 0.992:
            return (0, 0, 0, 0)

        # Normalized chord coordinate within the sculpted teardrop silhouette
        vn = (v - lead) / max(0.08, trail - lead)

        # 1. Iconic glowing amber/ochre triangular wing root hinge (u < 0.17)
        if u < 0.175 and vn < 0.68:
            edge_root = abs(u / 0.175 + vn / 0.72 - 1.0) < 0.16 or vn < 0.18
            col = P["wing_root_hi"] if edge_root else P["wing_root_lo"]
            return (*col, 250)

        # 2. Stout arched leading costal spar vein + subtle trailing rim vein
        if vn < 0.105 or (u < 0.60 and vn < 0.13):
            c = mix(P["wing_costal"], P["wing_root_hi"], max(0.0, 1.0 - u * 1.4) * 0.45)
            return (*c, 246)
        if vn > 0.925 or u > 0.955:
            return (*P["wing_vein"], 212)

        # 3. Reticulated longitudinal + branching cross-vein lattice (super crisp pixel lace!)
        # 4 sweeping longitudinal veins fanning from wing root toward outer margin
        v_rad1 = 0.24 + 0.06 * math.sin(u * 3.2)
        v_rad2 = 0.44 + 0.08 * math.sin(u * 2.8 - 0.4)
        v_rad3 = 0.64 + 0.07 * math.sin(u * 2.5 - 0.8)
        v_rad4 = 0.80 - 0.06 * u
        on_long = (
            abs(vn - v_rad1) < 0.036
            or abs(vn - v_rad2) < 0.036
            or abs(vn - v_rad3) < 0.034
            or (u > 0.22 and u < 0.86 and abs(vn - v_rad4) < 0.032)
        )
        # Stepped diagonal & apical cross-veins creating classic cicada polygonal glass cells!
        cross_u = (0.28, 0.45, 0.62, 0.76, 0.88)
        on_cross = False
        for idx, cu in enumerate(cross_u):
            skew = (vn - 0.5) * (0.09 if idx % 2 == 0 else -0.07)
            if abs((u - cu) - skew) < 0.020:
                on_cross = True
                break

        if on_long or on_cross:
            # Bark camo gets subtle dark mottled knots on outer cross-veins (real Platypleura!)
            if is_bark and on_cross and u > 0.40 and hash3(int(u * 14), int(vn * 10), 7) > 0.45:
                return (*P["wing_vein_dk"], 232)
            return (*P["wing_vein"], 228)

        # 4. Translucent glass membrane cells (smoky-clear dappled mosaic matching reference!)
        cell_h = hash3(int(u * 13), int(vn * 9), 23)
        cell_m = hash3(int(u * 6), int(vn * 5), 51)
        if is_bark:
            # Subtle dappled bark-lichen mottling inside clear glass panes
            col = mix(P["wing_cell_b"], P["wing_cell_a"], 0.35 + 0.65 * cell_h)
            alpha = int(112 + 64 * (1.0 - cell_m))
        else:
            # Reference smoky-clear iridescent glass cells with subtle charcoal-mottle depth
            col = mix(P["wing_cell_b"], P["wing_cell_a"], 0.28 + 0.72 * cell_h)
            alpha = int(106 + 68 * (0.5 * cell_h + 0.5 * (1.0 - cell_m)))
        return (*col, alpha)

    # Hindwing lobe (x = 3.50..17.60, z = -3.45..+3.15)
    ux = abs(x)
    u = max(0.0, min(1.0, (ux - 3.50) / (17.60 - 3.50)))
    v = max(0.0, min(1.0, (z - (-3.45)) / (3.15 - (-3.45))))
    lead = 0.06 + 0.22 * (u ** 1.9)
    trail = 0.92 * (1.0 - 0.58 * (u ** 1.6))
    if v < lead or v > trail or u > 0.985:
        return (0, 0, 0, 0)
    vn = (v - lead) / max(0.08, trail - lead)
    if vn < 0.11:
        return (*P["wing_costal"], 236)
    if vn > 0.91 or u > 0.94:
        return (*P["wing_vein"], 196)
    # Radiating hindwing fan veins
    on_fan = abs(vn - 0.34) < 0.042 or abs(vn - 0.62) < 0.042 or (abs(u - 0.56) < 0.026 and 0.15 < vn < 0.85)
    if on_fan:
        return (*P["wing_vein"], 214)
    ch = hash3(int(u * 10), int(vn * 7), 73)
    col = mix(P["wing_cell_b"], P["wing_cell_a"], 0.40 + 0.60 * ch)
    return (*col, int(98 + 54 * (1.0 - ch)))


def make_painter(variant="bark_camo"):
    P = PALETTES[variant]
    is_bark = (variant == "bark_camo")
    FACE_BIAS = {"up": 1.07, "down": 0.78, "north": 0.98, "south": 0.92, "east": 0.95, "west": 0.95}

    def paint(box, face, x, y, z):
        part = box.get("_part", "")
        if part in ("forewing_in", "forewing_tip", "hindwing"):
            return _wing_rgba(P, is_bark, part, box.get("_side", 1), x, y, z, face)

        o, sz = box["origin"], box["size"]
        u = (x - o[0]) / max(sz[0], 1e-4)
        v = (y - o[1]) / max(sz[1], 1e-4)
        w = (z - o[2]) / max(sz[2], 1e-4)
        bias = FACE_BIAS.get(face, 1.0)
        g = hash3(int(math.floor(x * 1.8)), int(math.floor(y * 1.8)), int(math.floor(z * 1.8)))
        g2 = hash3(int(math.floor(x * 0.9)), int(math.floor(y * 0.9)), int(math.floor(z * 0.9)))

        # 1. THORAX (pronotum, mesonotum, scutellum, sternum)
        if part in ("pronotum", "mesonotum"):
            col = mix(P["thorax_mid"], P["thorax_hi"], 0.35 * v + 0.40 * g2)
            # Classic African cicada dorsal W-shield / bark-furrow patterning on top of mesonotum
            if part == "mesonotum" and face == "up":
                ax = abs(x)
                w_mark = (abs(ax - 1.5) < 0.75 and -6.6 < z < -3.6) or (abs(ax - 3.1) < 0.65 and -6.2 < z < -4.2)
                if w_mark:
                    col = mix(col, P["thorax_dark"], 0.68 if is_bark else 0.45)
                elif is_bark and g > 0.66:
                    col = mix(col, P["scutellum"], 0.35)
            elif part == "pronotum" and face == "up":
                # Subtle pronotal collar crease & pale margin
                if w > 0.80:
                    col = mix(col, P["scutellum"], 0.35 if is_bark else 0.22)
                elif abs(x) < 0.65:
                    col = mix(col, P["thorax_dark"], 0.45)
            elif face in ("east", "west") and v < 0.28:
                # Warm amber/buff lower flank seam (matches reference Hero view!)
                col = mix(col, P["ab_band_hi"], 0.55 if not is_bark else 0.35)
            col = shade(col, bias * (0.93 + 0.14 * g))
            return (*clamp_rgb(col), 255)

        if part == "scutellum":
            col = mix(P["scutellum"], P["thorax_mid"], 0.25 * (1.0 - v) + 0.18 * g)
            return (*clamp_rgb(shade(col, bias)), 255)

        if part == "sternum":
            col = mix(P["belly_mid"], P["belly_hi"], 0.35 + 0.35 * g)
            return (*clamp_rgb(shade(col, bias)), 255)

        # 2. HEAD, STRIATED POSTCLYPEUS, FACETED BULGING EYES & 3 JEWEL OCELLI
        if part == "head_core":
            col = mix(P["head_mid"], P["thorax_hi"], 0.28 * v + 0.22 * g2)
            if face == "up" and abs(x) < 1.2:
                col = mix(col, P["thorax_dark"], 0.35)
            return (*clamp_rgb(shade(col, bias * (0.94 + 0.12 * g))), 255)

        if part == "clypeus":
            # Real cicada transverse acoustic muscle ribs across the blunt nose!
            rib = (int(math.floor(y * 2.2)) % 2 == 0)
            col = P["clypeus_hi"] if rib else P["clypeus_dark"]
            if abs(x) < 0.55:
                col = mix(col, P["clypeus_hi"], 0.45)
            return (*clamp_rgb(shade(col, bias)), 255)

        if part == "eye":
            # Bold faceted jewel compound eye with bright sunlit crown & crisp specular glint!
            col = mix(P["eye_dark"], P["eye_mid"], smooth(0.15 + 0.85 * v))
            if v > 0.62:
                col = mix(col, P["eye_hi"], smooth((v - 0.62) / 0.38) * 0.78)
            # Subtle ommatidia micro-facet sparkle
            col = shade(col, 0.94 + 0.12 * g)
            # Crisp upper-front specular catchlight (super alive on both coats!)
            if face in ("north", "east", "west", "up") and 0.64 <= v <= 0.86 and w < 0.42:
                if (face == "north" and 0.32 <= u <= 0.68) or (face in ("east", "west") and 0.20 <= w <= 0.44):
                    col = mix(col, P["eye_glint"], 0.82)
            return (*clamp_rgb(col), 255)

        if part == "ocellus":
            col = mix(P["ocellus"], P["eye_glint"], 0.35 if face == "up" else 0.0)
            return (*clamp_rgb(col), 255)

        if part == "antenna":
            return (*clamp_rgb(shade(P["antenna"], bias * (0.92 + 0.16 * g))), 255)

        if part == "rostrum":
            return (*clamp_rgb(shade(P["rostrum"], bias)), 255)

        # 3. BANDED ABDOMEN, MALE VENTRAL TYMBAL OPERCULA & FEMALE OVIPOSITOR
        if part == "ab_seg":
            # Crisp alternating dark & warm ochre/amber tergite bands (Top & Back views!)
            band_idx = int(math.floor((z + 0.6) / 1.45))
            is_dark = (band_idx % 2 == 0)
            if is_dark:
                col = mix(P["ab_dark"], P["ab_band_mid"], 0.18 * g)
            else:
                col = mix(P["ab_band_mid"], P["ab_band_hi"], 0.45 + 0.40 * v + 0.15 * g)
            # Subtle dark dorsal center stripe on bark camo
            if is_bark and face == "up" and abs(x) < 0.85:
                col = mix(col, P["ab_dark"], 0.42)
            return (*clamp_rgb(shade(col, bias)), 255)

        if part == "ab_belly":
            band_idx = int(math.floor((z + 0.5) / 1.6))
            col = P["belly_hi"] if band_idx % 2 == 0 else P["belly_mid"]
            return (*clamp_rgb(shade(col, bias * (0.95 + 0.10 * g))), 255)

        if part == "operculum":
            # Pale oval resonating sound-plate cover with warm rim highlight
            rim = (u < 0.18 or u > 0.82 or w < 0.16 or w > 0.84)
            col = P["operculum_lo"] if rim else P["operculum_hi"]
            return (*clamp_rgb(shade(col, bias)), 255)

        if part == "ovipositor":
            return (*clamp_rgb(shade(P["ovipositor"], bias)), 255)

        # 4. BARK-HUGGING LEGS (rich mahogany/bark umber w/ subtle pale joint cuffs)
        if part in ("leg_femur_f", "leg_femur", "leg_tibia", "leg_tarsus"):
            if part == "leg_tarsus":
                col = mix(P["leg_dark"], P["leg_mid"], 0.25 * v)
            elif part == "leg_tibia":
                col = P["leg_cuff"] if (u < 0.18 or u > 0.84) else mix(P["leg_mid"], P["leg_hi"], 0.35 * v + 0.20 * g)
            else:
                col = P["leg_cuff"] if u > 0.82 else mix(P["leg_mid"], P["leg_hi"], 0.40 * v + 0.25 * g)
            return (*clamp_rgb(shade(col, bias)), 255)

        return (*clamp_rgb(P["thorax_mid"]), 255)

    return paint


def build_painted_pair(variant="bark_camo"):
    """Packs ONE shared 256x256 RGBA atlas for BOTH Male & Female geos so both share the exact same PNG!"""
    master_bones = build_bones("both")
    clashes_m = face_clashes(build_bones("male"))
    clashes_f = face_clashes(build_bones("female"))
    uv_bones, rows, tw, th = paint_faces(master_bones, TEXELS, make_painter(variant))

    def strip_for(sex):
        out = []
        for mb, ub in zip(master_bones, uv_bones):
            nb = dict(ub)
            kept = []
            for mc, uc in zip(mb.get("cubes", []), ub.get("cubes", [])):
                p = mc.get("_part", "")
                if sex == "male" and p == "ovipositor":
                    continue
                if sex == "female" and p == "operculum":
                    continue
                kept.append(uc)
            nb["cubes"] = kept
            out.append(nb)
        return out

    return {
        "variant": variant,
        "male": strip_for("male"),
        "female": strip_for("female"),
        "rows": rows,
        "tex_w": tw,
        "tex_h": th,
        "clashes_male": clashes_m,
        "clashes_female": clashes_f,
    }


# Exact pitched roof-tent wing fold used in `perch`, `climb`, `sidle`, `feed`
FOLDED_WINGS = {
    "forewing_l":     {"position": [ 1.10, -2.55, 0.55], "rotation": [54.0, -92.0, -5.0]},
    "forewing_r":     {"position": [-1.10, -2.55, 0.55], "rotation": [54.0,  92.0,  5.0]},
    "forewing_l_tip": {"rotation": [0.0, -4.0,  2.0]},
    "forewing_r_tip": {"rotation": [0.0,  4.0, -2.0]},
    "hindwing_l":     {"position": [ 0.72, -1.75, -0.20], "rotation": [52.0, -93.0, -4.0], "scale": [0.88, 1.0, 0.54]},
    "hindwing_r":     {"position": [-0.72, -1.75, -0.20], "rotation": [52.0,  93.0,  4.0], "scale": [0.88, 1.0, 0.54]},
}

STAGE2_POSTURES = {
    "perch": {
        "label": "Bark Perch (Roof-Tent)",
        "desc": "Camouflaged head-up bark perch: sculpted translucent lacy wings pitched in a 54° roof-tent overhanging the tail, compact legs hugging bark",
        "bones": dict(FOLDED_WINGS),
    },
    "sing": {
        "label": "Calling (Wing Vibrate)",
        "desc": "Male lifts abdomen slightly off the bark to resonate, raises roof wings ~16° off the flanks in a rapid buzz, and pumps ventral tymbal plates",
        "bones": {
            "body":           {"position": [0.0, 0.80, 0.0], "rotation": [-4.0, 0.0, 0.0]},
            "abdomen_1":      {"rotation": [12.0, 0.0, 0.0]},
            "abdomen_2":      {"rotation": [6.0, 0.0, 0.0]},
            "operculum_l":    {"rotation": [-14.0, 0.0, -6.0]},
            "operculum_r":    {"rotation": [-14.0, 0.0,  6.0]},
            "forewing_l":     {"position": [ 1.35, -1.55, 0.50], "rotation": [36.0, -78.0, -2.0]},
            "forewing_r":     {"position": [-1.35, -1.55, 0.50], "rotation": [36.0,  78.0,  2.0]},
            "forewing_l_tip": {"rotation": [0.0, -2.0,  2.0]},
            "forewing_r_tip": {"rotation": [0.0,  2.0, -2.0]},
            "hindwing_l":     {"position": [ 0.90, -1.10, -0.20], "rotation": [38.0, -84.0, -2.0], "scale": [0.88, 1.0, 0.58]},
            "hindwing_r":     {"position": [-0.90, -1.10, -0.20], "rotation": [38.0,  84.0,  2.0], "scale": [0.88, 1.0, 0.58]},
            "leg_l1_femur":   {"rotation": [0.0, 0.0,  6.0]},
            "leg_r1_femur":   {"rotation": [0.0, 0.0, -6.0]},
            "leg_l2_femur":   {"rotation": [0.0, 0.0,  7.0]},
            "leg_r2_femur":   {"rotation": [0.0, 0.0, -7.0]},
            "leg_l3_femur":   {"rotation": [0.0, 0.0,  8.0]},
            "leg_r3_femur":   {"rotation": [0.0, 0.0, -8.0]},
        },
    },
    "feed": {
        "label": "Sap Feed (Rostrum)",
        "desc": "Head dips close to the bark while the hinged piercing-sucking rostrum swings down to tap living tree sap",
        "bones": {
            **FOLDED_WINGS,
            "body":    {"position": [0.0, -0.45, 0.0], "rotation": [3.0, 0.0, 0.0]},
            "head":    {"rotation": [6.0, 0.0, 0.0]},
            "rostrum": {"rotation": [-22.0, 0.0, 0.0]},
        },
    },
    "open_flight": {
        "label": "Flying (0.51b Span)",
        "desc": "Bursting off the trunk in fast V-dihedral buzz flight: full almond-teardrop lacy glass wings swept high, compact legs tucked underneath",
        "bones": {
            "body":           {"position": [0.0, 3.4, 0.0], "rotation": [-12.0, 0.0, 0.0]},
            "forewing_l":     {"rotation": [-10.0,  8.0, -34.0]},
            "forewing_r":     {"rotation": [-10.0, -8.0,  34.0]},
            "forewing_l_tip": {"rotation": [ -2.0,  4.0,  -8.0]},
            "forewing_r_tip": {"rotation": [ -2.0, -4.0,   8.0]},
            "hindwing_l":     {"rotation": [ -8.0, -4.0, -24.0]},
            "hindwing_r":     {"rotation": [ -8.0,  4.0,  24.0]},
            "leg_l1_femur":   {"rotation": [ 12.0, -14.0,  28.0]},
            "leg_r1_femur":   {"rotation": [ 12.0,  14.0, -28.0]},
            "leg_l1_tibia":   {"rotation": [  0.0,   0.0,  32.0]},
            "leg_r1_tibia":   {"rotation": [  0.0,   0.0, -32.0]},
            "leg_l2_femur":   {"rotation": [  8.0, -12.0,  30.0]},
            "leg_r2_femur":   {"rotation": [  8.0,  12.0, -30.0]},
            "leg_l2_tibia":   {"rotation": [  0.0,   0.0,  32.0]},
            "leg_r2_tibia":   {"rotation": [  0.0,   0.0, -32.0]},
            "leg_l3_femur":   {"rotation": [  4.0, -16.0,  28.0]},
            "leg_r3_femur":   {"rotation": [  4.0,  16.0, -28.0]},
            "leg_l3_tibia":   {"rotation": [  0.0,   0.0,  28.0]},
            "leg_r3_tibia":   {"rotation": [  0.0,   0.0, -28.0]},
        },
    },
}


def summarize():
    for vkey, vname, _ in CICADA_VARIANTS:
        res = build_painted_pair(vkey)
        nm = sum(len(b["cubes"]) for b in res["male"])
        nf = sum(len(b["cubes"]) for b in res["female"])
        mn, mx, _ = world_bounds(res["male"])
        px = MODEL_SCALE / 16.0
        print(
            f"Cicada [{vkey:9s}]: tex={res['tex_w']}x{res['tex_h']} RGBA | "
            f"Male={nm}c (clashes={len(res['clashes_male'])}), "
            f"Female={nf}c (clashes={len(res['clashes_female'])}) | "
            f"minY={mn[1]:.4f} px | OpenSpan={(mx[0]-mn[0])*px:.3f}b"
        )
        for cl in res["clashes_male"] + res["clashes_female"]:
            print("  CLASH:", cl)


if __name__ == "__main__":
    summarize()
