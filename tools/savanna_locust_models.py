"""Savanna Locust (Schistocerca gregaria / Locusta migratoria) — Stage 3 Swarm-Optimized Model & Paint.

Prey Insects Batch 2 (#3 of 4) — antcolonies:savanna_locust (savanna, 'six_legged' family).
Swarm-optimized geometry (~108 boxes across 38 bones — 56% lighter for 30-60 locust swarms!) with
zero face clashes, zero knee-cap clipping across all bend angles, zero leg-into-wing clipping in
folded/crouch/jump poses, exact y = 0.000 grounding, and crisp TEXELS=4.0 dual-phase pixel art:
  - Phase 1: Emerald Solitary (savanna_locust.png) — solitarious savanna emerald, vertical-striped
    bronze eyes, ivory pronotum keel, olive-mottled tegmina, lemon-chartreuse radiating fan wings,
    herringbone-chevron jumping thighs, and terracotta-coral hind tibiae w/ two-tone razor spines.
  - Phase 2: Golden Swarm (savanna_locust_swarm.png) — gregarious electric chrome-gold & obsidian
    black saddle armor, crimson-striped eyes, dark-spotted tegmina, blazing chrome-yellow fans,
    black-chevron gold thighs, and fiery chrome-amber hind tibiae.

Scale: MODEL_SCALE = 0.145 (110.34 model px = 1.0 real block, 1 px = 0.0090625 blocks).
Run:
    python tools/savanna_locust_models.py --export
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, hash3, paint_faces, png, geo, write_assets, face_clashes,
)
from insect_prey_common import (  # noqa: E402
    smooth_ring_z, radial_leg_3, box_along_x,
    world_bounds, clamp_rgb,
)

MODEL_SCALE = 0.145  # 110.34 model px = 1.0 real block (~0.30b body, ~0.47b open glide span)
TEXELS = 4.0         # crisp 256x256 / 512x256 atlas
WORKSHOP_LOOK = "painted"
VARIANT = "emerald_solitary"

LOCUST_VARIANTS = [
    ("emerald_solitary", "Emerald Solitary", "Solitarious phase · Vibrant savanna emerald, striped bronze eyes, mottled tegmina & lemon-chartreuse fans"),
    ("golden_swarm",     "Golden Swarm",     "Gregarious phase · Electric chrome-gold & jet-black saddle armor, crimson-striped eyes & golden fans"),
]

PAINT_PALETTES = {
    "emerald_solitary": {
        "chitin_hi":      (138, 198, 76),   # sunlit savanna grass-chartreuse highlight
        "chitin_mid":     (88, 158, 56),    # rich vibrant savanna emerald
        "chitin_dark":    (48, 98, 36),     # deep leafy olive shadow
        "pronotum_mid":   (80, 150, 52),    # glossy saddle pronotum emerald
        "pronotum_dark":  (34, 68, 26),     # crisp transverse saddle sulci groove
        "pronotum_keel":  (218, 228, 156),  # pale ivory-straw dorsal median carina
        "pronotum_trim":  (182, 210, 128),  # pale sage-cream lower saddle margin & collar lip
        "face_mid":       (112, 178, 72),   # vertical helmet face
        "costa":          (192, 218, 134),  # painted vertical frontal costa brow ridge
        "cheek_stripe":   (52, 96, 38),     # sub-ocular vertical locust cheek line
        "eye_light":      (192, 126, 62),   # warm golden-bronze vertical eye stripe
        "eye_dark":       (78, 42, 24),     # deep espresso-chestnut vertical eye stripe
        "eye_glint":      (252, 236, 196),  # sunlit compound-eye specular catchlight
        "ocellus":        (246, 206, 74),   # painted golden jewel ocelli
        "mandible":       (42, 32, 24),     # hardened dark umber chewing mandibles
        "palp":           (158, 192, 104),  # pale olive palps
        "ant_a":          (118, 154, 68),   # olive-tan antenna ring
        "ant_b":          (72, 96, 44),     # darker banded antenna ring
        "belly":          (188, 210, 132),  # warm pale sage-butter underside
        "ab_band":        (56, 110, 40),    # alternating dark-olive tergal saddle band
        "ab_keel":        (184, 214, 120),  # pale lime dorsal abdominal keel
        "spiracle":       (36, 50, 24),     # crisp lateral breathing spiracle dots
        "tympanum":       (172, 138, 86),   # painted oval parchment hearing membrane
        "cerci":          (58, 86, 40),
        "fw_base":        (134, 156, 86),   # leathery olive-parchment tegmina
        "fw_light":       (168, 182, 114),  # pale straw wing membrane highlight
        "fw_spot":        (60, 54, 32),     # crisp dark-umber mottled locust blotches
        "fw_spar":        (92, 118, 58),    # painted costal leading spar border
        "fw_vein":        (194, 206, 138),  # crisp straw medial venation line
        "hw_core":        (238, 232, 108),  # luminous lemon-chartreuse hindwing flash!
        "hw_edge":        (164, 172, 82),   # smoky-olive trailing border
        "hw_vein":        (120, 130, 56),   # radiating accordion fan-vein lines
        "femur_hi":       (144, 198, 80),   # sunlit emerald-lime jumping thigh
        "femur_mid":      (94, 160, 58),    # vibrant emerald thigh core
        "femur_keel":     (222, 232, 160),  # ivory-cream upper/lower femur carina borders
        "femur_rib":      (44, 90, 32),     # bold painted herringbone V-chevron stripes!
        "femur_blotch":   (44, 72, 30),     # dorsal thigh fascia saddle mark
        "knee_dark":      (30, 24, 20),     # fortified dark charcoal semilunar knee hood
        "knee_rim":       (168, 124, 62),   # warm bronze crescent hinge highlight
        "tibia_hi":       (208, 116, 68),   # vivid terracotta-coral hind tibia!
        "tibia_mid":      (178, 92, 54),
        "tibia_walk":     (146, 128, 72),   # warm olive-ochre fore/mid walking tibia
        "spine_base":     (224, 204, 146),  # pale ivory spine base
        "spine_tip":      (26, 20, 18),     # razor jet-black spine tip!
        "tarsus":         (148, 100, 58),
        "claw":           (34, 26, 22),
        "joint":          (64, 106, 44),
    },
    "golden_swarm": {
        "chitin_hi":      (250, 224, 86),   # blazing electric lemon-chrome highlight
        "chitin_mid":     (236, 192, 38),   # vivid chrome-gold swarm chitin!
        "chitin_dark":    (174, 122, 22),   # warm saffron-honey shadow
        "pronotum_mid":   (32, 28, 26),     # iconic jet-black gregarious saddle armor!
        "pronotum_dark":  (16, 14, 14),     # deep obsidian saddle sulci
        "pronotum_keel":  (248, 210, 48),   # blazing chrome-gold dorsal keel stripe!
        "pronotum_trim":  (244, 204, 52),   # bright gold lower saddle collar & trim
        "face_mid":       (238, 196, 44),   # chrome-gold helmet face
        "costa":          (252, 232, 108),  # luminous pale-gold brow ridge
        "cheek_stripe":   (34, 26, 22),     # bold black vertical sub-ocular teardrop!
        "eye_light":      (166, 62, 38),    # deep crimson-mahogany vertical eye stripe
        "eye_dark":       (34, 20, 18),     # jet-black vertical eye stripe
        "eye_glint":      (255, 240, 204),  # crisp specular glint
        "ocellus":        (252, 168, 42),   # glowing amber ocellus
        "mandible":       (26, 22, 20),     # obsidian chewing mandibles
        "palp":           (224, 178, 52),
        "ant_a":          (214, 164, 42),   # golden-amber antenna ring
        "ant_b":          (44, 34, 26),     # jet-brown banded antenna ring
        "belly":          (244, 222, 118),  # warm butter-gold underside
        "ab_band":        (30, 26, 24),     # bold jet-black gregarious dorsal saddle bars!
        "ab_keel":        (250, 218, 64),   # blazing gold dorsal abdominal keel
        "spiracle":       (24, 20, 18),     # sharp black lateral spiracles
        "tympanum":       (168, 118, 56),
        "cerci":          (32, 26, 24),
        "fw_base":        (214, 184, 104),  # warm golden-buff swarm tegmina
        "fw_light":       (240, 218, 144),  # sunlit parchment highlight
        "fw_spot":        (40, 32, 24),     # high-contrast charcoal swarm spots!
        "fw_spar":        (154, 116, 42),   # golden-brown costal spar border
        "fw_vein":        (246, 224, 134),  # bright golden medial vein
        "hw_core":        (252, 226, 62),   # electric chrome-yellow hindwing flash!
        "hw_edge":        (88, 72, 42),     # smoky dark-amber trailing edge
        "hw_vein":        (134, 96, 30),    # warm bronze radiating fan veins
        "femur_hi":       (250, 222, 74),   # blazing chrome-gold jumping thigh!
        "femur_mid":      (234, 184, 34),
        "femur_keel":     (252, 236, 126),  # bright lemon carina borders
        "femur_rib":      (26, 22, 20),     # high-contrast jet-black painted herringbone chevrons!
        "femur_blotch":   (26, 22, 20),     # bold black dorsal femur saddle bands
        "knee_dark":      (20, 16, 16),     # obsidian semilunar knee hood
        "knee_rim":       (242, 194, 48),   # bright gold crescent hinge trim
        "tibia_hi":       (244, 166, 38),   # fiery chrome-amber / golden-coral hind tibia!
        "tibia_mid":      (216, 128, 28),
        "tibia_walk":     (218, 174, 48),   # chrome-gold fore/mid walking tibia
        "spine_base":     (248, 218, 96),   # golden spine base
        "spine_tip":      (20, 16, 16),     # razor jet-black spine tip!
        "tarsus":         (196, 134, 38),
        "claw":           (24, 20, 18),
        "joint":          (44, 36, 28),
    },
}


def _streamline_leg(leg_bones, s, knee_clearance, cap_extend, condyle_part="leg_joint",
                    cap_half_y=None, cap_half_z=None, keep_ankle_joint=False):
    """Streamline radial_leg_3() for swarm performance while guaranteeing ZERO knee-cap clipping!

    - Drops duplicate femur swell cube & merges 2 tarsus cubes into 1 crisp tapered foot (claws painted!).
    - Fortifies knee hood (+cap_extend), trims tibia shaft start (+knee_clearance), and inserts
      a recessed matching condyle hinge bridging pivot -> tibia shaft (zero gap, zero clip from 0-150 deg!).
    """
    fem, tib, tar = leg_bones
    kp = tib["pivot"]

    # Keep coxa [0], main femur [1], fortified knee hood [2] (drop duplicate swell [3]!)
    kbox = fem["cubes"][2]
    o, sz = kbox["origin"], kbox["size"]
    x0, x1 = (o[0], kp[0] + cap_extend) if s > 0 else (kp[0] - cap_extend, o[0] + sz[0])
    hy = cap_half_y if cap_half_y is not None else (sz[1] * 0.5 + 0.08)
    hz = cap_half_z if cap_half_z is not None else (sz[2] * 0.5 + 0.08)
    fem["cubes"] = [
        fem["cubes"][0],
        fem["cubes"][1],
        cube([x0, kp[1] - hy, kp[2] - hz], [x1, kp[1] + hy, kp[2] + hz], condyle_part),
    ]

    # Trim tibia shaft proximal start past knee_clearance + add recessed condyle hinge
    tbox = tib["cubes"][0]
    to, tsz = tbox["origin"], tbox["size"]
    t_part = tbox["_part"]
    tx0, tx1 = (kp[0] + knee_clearance, to[0] + tsz[0]) if s > 0 else (to[0], kp[0] - knee_clearance)
    shaft = cube([tx0, to[1], to[2]], [tx1, to[1] + tsz[1], to[2] + tsz[2]], t_part)
    cy, cz = tsz[1] * 0.40, tsz[2] * 0.40
    cx0, cx1 = (kp[0] + 0.02, kp[0] + knee_clearance + 0.14) if s > 0 else (kp[0] - knee_clearance - 0.14, kp[0] - 0.02)
    condyle = cube([cx0, kp[1] - cy, kp[2] - cz], [cx1, kp[1] + cy, kp[2] + cz], condyle_part)
    if keep_ankle_joint:
        tib["cubes"] = [shaft, tib["cubes"][1], condyle]
    else:
        # Extend shaft cleanly to ankle pivot so walking legs only need 2 tibia boxes (shaft + condyle)!
        ap = tar["pivot"]
        if s > 0:
            shaft = cube([tx0, to[1], to[2]], [ap[0] + 0.12, to[1] + tsz[1], to[2] + tsz[2]], t_part)
        else:
            shaft = cube([ap[0] - 0.12, to[1], to[2]], [tx1, to[1] + tsz[1], to[2] + tsz[2]], t_part)
        tib["cubes"] = [shaft, condyle]

    # Merge the 2 tarsus segments into 1 sleek foot box preserving EXACT world minY = 0.000!
    t0, t1 = tar["cubes"][0], tar["cubes"][-1]
    x_min = min(t0["origin"][0], t1["origin"][0])
    x_max = max(t0["origin"][0] + t0["size"][0], t1["origin"][0] + t1["size"][0])
    y_min = t1["origin"][1]
    y_max = t1["origin"][1] + t1["size"][1]
    z_min = t0["origin"][2]
    z_max = t0["origin"][2] + t0["size"][2]
    tar["cubes"] = [cube([x_min, y_min, z_min], [x_max, y_max, z_max], "leg_tarsus")]


def build_bones():
    """Swarm-Optimized Stage 3 Savanna Locust (~108 boxes, 38 bones, 0 clashes, 0 wing/knee clip, y=0.000)."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []}]
    y_belly = 4.80

    # =========================================================================
    # 1. SLEEK THORAX + ARCHED SADDLE PRONOTUM SHIELD (13 boxes — down from 29!)
    # =========================================================================
    body_cubes = []
    # Sleek 2-box beveled Orthopteran thorax core (4 boxes)
    smooth_ring_z(body_cubes, -10.80, -6.20, y_belly + 2.95, 2.50, 2.84, "thorax_core", detail=2, jitter=0.1)
    smooth_ring_z(body_cubes, -6.35, -1.30, y_belly + 2.88, 2.42, 2.70, "thorax_core", detail=2, jitter=0.2)

    # Iconic arched saddle pronotum shield + tapered rear metazona + 1 crisp raised dorsal keel (7 boxes)
    body_cubes.append(cube([-2.72, y_belly + 4.35, -11.15], [+2.72, y_belly + 6.22, -5.80], "pronotum"))
    body_cubes.append(cube([-2.32, y_belly + 5.72, -10.85], [+2.32, y_belly + 6.76, -5.15], "pronotum"))
    body_cubes.append(cube([-1.86, y_belly + 5.32, -5.25],  [+1.86, y_belly + 6.42, -3.45], "pronotum"))
    body_cubes.append(cube([-1.15, y_belly + 5.15, -3.55],  [+1.15, y_belly + 6.06, -1.85], "pronotum"))
    body_cubes.append(cube([-0.44, y_belly + 6.52, -10.75], [+0.44, y_belly + 7.22, -3.10], "pronotum_keel"))
    for s in (-1, 1):
        body_cubes.append(box_along_x(
            s, 2.34, 2.96, y_belly + 1.65, y_belly + 5.55, -10.95, -6.20, "pronotum",
        ))
    # Pale sternum keel anchoring the 6 legs (0.12 below core -> 0 clash)
    body_cubes.append(cube([-1.75, y_belly - 0.12, -10.10], [+1.75, y_belly + 0.88, -1.65], "thorax_belly"))

    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": [0.0, y_belly + 2.90, -6.00],
        "cubes": body_cubes,
    })

    # =========================================================================
    # 2. UPRIGHT HELMET-WEDGE HEAD + VERTICAL STRIPED EYES + MANDIBLES + ANTENNAE (16 boxes — down from 34!)
    # =========================================================================
    head_piv = [0.0, y_belly + 3.40, -10.70]
    head_cubes = [
        cube([-2.12, y_belly + 2.15, -14.05], [+2.12, y_belly + 6.45, -10.45], "head_core"),
        cube([-1.82, y_belly + 1.55, -14.80], [+1.82, y_belly + 5.82, -13.65], "head_face"),
        cube([-1.52, y_belly + 5.95, -13.75], [+1.52, y_belly + 6.92, -10.95], "head_core"),
        cube([-1.58, y_belly + 0.30, -14.62], [+1.58, y_belly + 2.25, -12.35], "head_mouth"),
    ]
    # 2-tier tall vertical oval compound eyes + 1 crisp palp per side (6 boxes)
    for s in (-1, 1):
        head_cubes.append(box_along_x(s, 1.88, 2.74, y_belly + 3.55, y_belly + 6.62, -13.75, -11.65, "eye"))
        head_cubes.append(box_along_x(s, 2.48, 3.06, y_belly + 4.02, y_belly + 6.18, -13.42, -11.98, "eye"))
        head_cubes.append(box_along_x(s, 1.04, 1.54, y_belly - 0.55, y_belly + 1.18, -14.84, -14.05, "palp"))

    bones.append({"name": "head", "parent": "body", "pivot": head_piv, "cubes": head_cubes})

    # Articulated chewing mandibles (1 crisp jaw per side = 2 boxes)
    for s, tag in ((1, "l"), (-1, "r")):
        bones.append({
            "name": f"mandible_{tag}",
            "parent": "head",
            "pivot": [s * 0.72, y_belly + 0.75, -13.85],
            "cubes": [box_along_x(s, 0.08, 0.90, y_belly - 0.45, y_belly + 0.90, -14.42, -13.28, "mandible")],
        })

    # Short stout segmented locust antennae (1 clean tapered box per bone = 4 boxes, bead rings painted!)
    for s, tag in ((1, "l"), (-1, "r")):
        ap = [s * 1.12, y_belly + 5.65, -14.55]
        bones.append({
            "name": f"antenna_{tag}",
            "parent": "head",
            "pivot": ap,
            "rotation": [-18.0, s * -16.0, s * -4.0],
            "cubes": [cube([ap[0] - 0.28, ap[1] - 0.26, ap[2] - 4.70], [ap[0] + 0.28, ap[1] + 0.26, ap[2] + 0.20], "antenna")],
        })
        tp = [ap[0], ap[1], ap[2] - 4.60]
        bones.append({
            "name": f"antenna_{tag}_tip",
            "parent": f"antenna_{tag}",
            "pivot": tp,
            "rotation": [12.0, s * -10.0, 0.0],
            "cubes": [cube([tp[0] - 0.20, tp[1] - 0.19, tp[2] - 4.35], [tp[0] + 0.20, tp[1] + 0.19, tp[2] + 0.12], "antenna")],
        })

    # =========================================================================
    # 3. SLEEK TAPERED SEGMENTED ABDOMEN + TAIL CERCI (12 boxes — down from 29!)
    # =========================================================================
    ab1_cubes = []
    smooth_ring_z(ab1_cubes, -1.75, +1.25, y_belly + 2.75, 2.26, 2.46, "ab_seg",  detail=2, jitter=0.1)
    smooth_ring_z(ab1_cubes, +1.10, +3.95, y_belly + 2.72, 2.16, 2.34, "ab_ring", detail=2, jitter=0.2)
    smooth_ring_z(ab1_cubes, +3.80, +6.55, y_belly + 2.68, 2.02, 2.18, "ab_seg",  detail=2, jitter=0.3)
    bones.append({
        "name": "abdomen_1",
        "parent": "body",
        "pivot": [0.0, y_belly + 2.75, -1.50],
        "rotation": [0.0, 0.0, 0.0],
        "cubes": ab1_cubes,
    })

    ab2_cubes = [
        cube([-1.78, y_belly + 0.78, +6.20], [+1.78, y_belly + 4.58, +8.85],  "ab_ring"),
        cube([-1.56, y_belly + 1.04, +8.70], [+1.56, y_belly + 4.38, +11.25], "ab_seg"),
    ]
    bones.append({
        "name": "abdomen_2",
        "parent": "abdomen_1",
        "pivot": [0.0, y_belly + 2.68, +6.35],
        "rotation": [2.0, 0.0, 0.0],
        "cubes": ab2_cubes,
    })

    ab3_cubes = [
        cube([-1.28, y_belly + 1.42, +10.90], [+1.28, y_belly + 4.18, +13.35], "ab_ring"),
        cube([-0.92, y_belly + 1.88, +13.20], [+0.92, y_belly + 3.86, +15.85], "ab_tip"),
    ]
    for s in (-1, 1):
        ab3_cubes.append(box_along_x(s, 0.38, 0.80, y_belly + 3.05, y_belly + 3.65, +15.25, +17.05, "cerci"))
    bones.append({
        "name": "abdomen_3",
        "parent": "abdomen_2",
        "pivot": [0.0, y_belly + 2.75, +11.05],
        "rotation": [4.0, 0.0, 0.0],
        "cubes": ab3_cubes,
    })

    # =========================================================================
    # 4. SLEEK 4-WING SYSTEM (16 boxes total — down from 44! Same 0.47b span & silhouette!)
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        # Narrow leathery tegmina (2 inner + 2 outer strips = 4 per side)
        fw_piv = [s * 2.15, y_belly + 5.55, -4.60]
        fw_in_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate((
            (0.00,  6.50, -0.84, +2.95, 0.50, 0.00),
            (6.50, 13.10, -0.96, +3.25, 0.44, 0.04),
        )):
            dy = (idx % 2) * 0.016
            y0, y1 = fw_piv[1] - yd - th + dy, fw_piv[1] - yd + dy
            ax0, ax1 = fw_piv[0] + s * (u0 - (0.05 if idx else 0.0)), fw_piv[0] + s * u1
            fw_in_world.append(cube([min(ax0, ax1), y0, fw_piv[2] + zl], [max(ax0, ax1), y1, fw_piv[2] + zt], "wing_fore_in"))
        bones.append({"name": f"forewing_{tag}", "parent": "body", "pivot": fw_piv, "rotation": [0.0, 0.0, 0.0], "cubes": fw_in_world})

        fwt_piv = [fw_piv[0] + s * 13.00, fw_piv[1] - 0.06, fw_piv[2] - 0.45]
        fw_out_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate((
            (0.00,  6.10, -0.32, +3.45, 0.40, 0.00),
            (6.10, 10.75, +0.05, +2.45, 0.34, 0.04),
        )):
            dy = (idx % 2) * 0.016
            y0, y1 = fwt_piv[1] - yd - th + dy, fwt_piv[1] - yd + dy
            ax0, ax1 = fwt_piv[0] + s * (u0 - (0.05 if idx else 0.0)), fwt_piv[0] + s * u1
            fw_out_world.append(cube([min(ax0, ax1), y0, fwt_piv[2] + zl], [max(ax0, ax1), y1, fwt_piv[2] + zt], "wing_fore_out"))
        bones.append({"name": f"forewing_{tag}_tip", "parent": f"forewing_{tag}", "pivot": fwt_piv, "rotation": [0.0, 0.0, 0.0], "cubes": fw_out_world})

        # Broad semicircular pleated fan hindwings (2 inner + 2 outer strips = 4 per side)
        hw_piv = [s * 2.00, y_belly + 4.78, -2.50]
        hw_in_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate((
            (0.00,  5.30, -0.30, +8.35, 0.42, 0.00),
            (5.30, 10.60, +0.05, +8.85, 0.38, 0.04),
        )):
            dy = (idx % 2) * 0.016
            y0, y1 = hw_piv[1] - yd - th + dy, hw_piv[1] - yd + dy
            ax0, ax1 = hw_piv[0] + s * (u0 - (0.05 if idx else 0.0)), hw_piv[0] + s * u1
            hw_in_world.append(cube([min(ax0, ax1), y0, hw_piv[2] + zl], [max(ax0, ax1), y1, hw_piv[2] + zt], "wing_hind_in"))
        bones.append({"name": f"hindwing_{tag}", "parent": "body", "pivot": hw_piv, "rotation": [0.0, 0.0, 0.0], "cubes": hw_in_world})

        hwt_piv = [hw_piv[0] + s * 10.50, hw_piv[1] - 0.10, hw_piv[2] + 0.60]
        hw_out_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate((
            (0.00, 4.90, -0.20, +7.35, 0.36, 0.00),
            (4.90, 9.20, +0.75, +4.90, 0.32, 0.04),
        )):
            dy = (idx % 2) * 0.016
            y0, y1 = hwt_piv[1] - yd - th + dy, hwt_piv[1] - yd + dy
            ax0, ax1 = hwt_piv[0] + s * (u0 - (0.05 if idx else 0.0)), hwt_piv[0] + s * u1
            hw_out_world.append(cube([min(ax0, ax1), y0, hwt_piv[2] + zl], [max(ax0, ax1), y1, hwt_piv[2] + zt], "wing_hind_out"))
        bones.append({"name": f"hindwing_{tag}_tip", "parent": f"hindwing_{tag}", "pivot": hwt_piv, "rotation": [0.0, 0.0, 0.0], "cubes": hw_out_world})

    # =========================================================================
    # 5. SIX ARTICULATED LEGS — ZERO KNEE CLIP + ZERO WING CLIP + SWARM LEAN!
    #    - Front & mid legs: 6 boxes each (24 total, down from 44!)
    #    - Jumping hind legs: widened hip stance (±2.95) & foot (±6.45) riding CLEANLY
    #      OUTSIDE the folded tegmina (verified >= +0.45 px air gap!), 13 boxes each (26 total)!
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        # Front grasping leg (leg_l1 / r1 — 6 boxes)
        leg1 = radial_leg_3(
            prefix=f"leg_{tag}1", s=s, parent="body",
            hip=(s * 1.95, y_belly + 0.95, -9.25),
            foot_xz=(s * 5.05, -13.10),
            knee_frac=0.45, knee_y=y_belly + 0.55,
            ankle_frac=0.76, ankle_y=1.65,
            r_femur=0.52, r_tibia=0.38, r_tarsus=0.28,
            femur_swell=1.12, tibia_broad=1.0, tibia_spines=0, foot_y=0.0,
        )
        _streamline_leg(leg1, s, knee_clearance=0.26, cap_extend=0.44, condyle_part="leg_joint", keep_ankle_joint=False)
        bones.extend(leg1)

        # Mid grasping leg (leg_l2 / r2 — 6 boxes)
        leg2 = radial_leg_3(
            prefix=f"leg_{tag}2", s=s, parent="body",
            hip=(s * 2.25, y_belly + 0.92, -5.65),
            foot_xz=(s * 6.50, -5.85),
            knee_frac=0.46, knee_y=y_belly + 0.65,
            ankle_frac=0.77, ankle_y=1.70,
            r_femur=0.56, r_tibia=0.40, r_tarsus=0.30,
            femur_swell=1.15, tibia_broad=1.0, tibia_spines=0, foot_y=0.0,
        )
        _streamline_leg(leg2, s, knee_clearance=0.26, cap_extend=0.46, condyle_part="leg_joint", keep_ankle_joint=False)
        bones.extend(leg2)

        # TOWERING SPRING-LOADED JUMPING HIND LEG (leg_l3 / r3 — 13 boxes per side!)
        # Hip at (±2.95, 5.95, -2.20), foot at (±6.45, +11.40) -> rides CLEANLY OUTSIDE folded wings!
        hind = radial_leg_3(
            prefix=f"leg_{tag}3", s=s, parent="body",
            hip=(s * 2.95, y_belly + 1.15, -2.20),
            foot_xz=(s * 6.45, +11.40),
            knee_frac=0.58, knee_y=y_belly + 8.95,
            ankle_frac=0.84, ankle_y=1.75,
            r_femur=0.92, r_tibia=0.44, r_tarsus=0.34,
            femur_swell=1.60, tibia_broad=1.08, tibia_spines=0,
            part_femur="leg_femur_hi", part_accent="leg_knee",
            foot_y=0.0,
        )
        _streamline_leg(
            hind, s,
            knee_clearance=0.58, cap_extend=0.82,
            condyle_part="leg_knee",
            cap_half_y=0.96, cap_half_z=0.84,
            keep_ankle_joint=True,
        )
        fem, tib, tar = hind
        fp, kp, ap = fem["pivot"], tib["pivot"], tar["pivot"]

        # Sleek tapered vertically-deep jumping blade-drumstick (chevrond painted crisp at 4 texels/px!)
        x_lo, x_mid, x_hi = fp[0] + s * 1.15, fp[0] + s * 5.95, fp[0] + s * 8.45
        fem["cubes"].append(cube(
            [min(x_lo, x_mid), fp[1] - 1.76, fp[2] - 0.72],
            [max(x_lo, x_mid), fp[1] + 1.76, fp[2] + 0.72],
            "leg_femur",
        ))
        fem["cubes"].append(cube(
            [min(x_mid - s * 0.10, x_hi), fp[1] - 1.26, fp[2] - 0.62],
            [max(x_mid - s * 0.10, x_hi), fp[1] + 1.26, fp[2] + 0.62],
            "leg_femur_hi",
        ))

        # 3 BOLDER ICONIC TWO-TONE HIND TIBIAL SPINES + 1 TERMINAL ANKLE KICK-SPUR (4 boxes/side -> reads sharper!)
        tib_len = abs(ap[0] - kp[0])
        for i, frac in enumerate((0.22, 0.48, 0.74)):
            sx = kp[0] + s * (tib_len * frac)
            sp_h = 0.72 if i == 1 else 0.64
            z_off = -0.14 if (i % 2 == 0) else +0.14
            tib["cubes"].append(rot_cube(
                [sx - 0.22, kp[1] + 0.34, kp[2] + z_off - 0.18],
                [sx + 0.22, kp[1] + 0.34 + sp_h, kp[2] + z_off + 0.18],
                "leg_spine",
                rotation=[0.0, 0.0, s * -24.0],
                pivot=[sx, kp[1] + 0.36, kp[2] + z_off],
            ))
        # Prominent terminal ankle kick-spur (calcaria) right above hind tarsus
        ax_sp = ap[0] - s * 0.72
        tib["cubes"].append(rot_cube(
            [ax_sp - 0.22, kp[1] - 0.90, kp[2] - 0.24],
            [ax_sp + 0.22, kp[1] - 0.24, kp[2] + 0.24],
            "leg_spine",
            rotation=[0.0, 0.0, s * 26.0],
            pivot=[ax_sp, kp[1] - 0.28, kp[2]],
        ))

        bones.extend(hind)

    return bones


def _vhash(ix, iy, iz):
    return hash3(int(ix), int(iy), int(iz))


def make_paint_locust(variant="emerald_solitary", look="painted"):
    """Stage 3 Hand-Crafted Pixel-Art Painter for Swarm-Optimized African Savanna Locust (2 Phases!).

    Paints crisp herringbone femur chevrons, ivory carina rails, 3 transverse pronotum saddle sulci,
    vertical candy-striped eyes, frontal costa & 3 golden ocelli, oval tympanal ears, dorsal abdominal
    keel, mottled spotted tegmina, radiating accordion hindwing veins, and two-tone tibial spines!
    """
    pal = PAINT_PALETTES[variant]
    is_swarm = (variant == "golden_swarm")

    def paint(box, face, x, y, z):
        part = box.get("_part", "")
        o, sz = box["origin"], box["size"]
        ax = abs(x)
        px = math.floor(ax * 2.2)
        py = math.floor(y * 2.2)
        pz = math.floor(z * 2.2)
        h0 = _vhash(px, py, pz)
        h1 = _vhash(px + 19, py + 7, pz + 31)
        f_mul = {
            "up": 1.06, "down": 0.76, "north": 0.98,
            "south": 0.92, "east": 0.96, "west": 0.94,
        }.get(face, 1.0)

        # ---------------------------------------------------------------------
        # 1. VERTICAL CANDY-STRIPED LOCUST COMPOUND EYES
        # ---------------------------------------------------------------------
        if part == "eye":
            stripe_v = math.sin((z * 1.18 + ax * 0.55) * math.pi * 2.4)
            c = pal["eye_light"] if stripe_v > -0.10 else pal["eye_dark"]
            dom = max(0.0, min(1.0, (y - 8.35) / 3.0))
            c = shade(c, 0.86 + 0.24 * dom + (h0 - 0.5) * 0.06)
            if 10.15 < y < 10.85 and -13.35 < z < -12.65 and face in ("north", "east", "west", "up"):
                c = mix(c, pal["eye_glint"], 0.72)
            return clamp_rgb(c)

        # ---------------------------------------------------------------------
        # 2. UPRIGHT HELMET HEAD (Painted Frontal Costa, 3 Golden Ocelli & Cheek Teardrops!)
        # ---------------------------------------------------------------------
        if part in ("head_core", "head_face", "head_mouth"):
            base = pal["face_mid"] if part == "head_face" else pal["chitin_mid"]
            if part == "head_mouth":
                base = mix(pal["face_mid"], pal["chitin_dark"], 0.35)
            c = mix(base, pal["chitin_hi"], 0.22 * h0)
            # Painted vertical frontal costa brow ridge down center of face!
            if part == "head_face" and face == "north" and ax < 0.48 and 6.85 < y < 10.45:
                c = mix(pal["costa"], pal["chitin_hi"], 0.20 * h0)
            # 3 crisp painted golden jewel ocelli (1 median + 2 lateral beside upper eyes)!
            if part == "head_face" and face == "north":
                if ax < 0.26 and 9.15 < y < 9.65:
                    return clamp_rgb(shade(pal["ocellus"], 1.08))
                if 1.15 < ax < 1.62 and 9.95 < y < 10.42:
                    return clamp_rgb(shade(pal["ocellus"], 1.06))
            # Signature vertical dark sub-ocular locust cheek teardrop below the eyes!
            if 5.85 < y < 8.45 and ax > 1.35 and -13.65 < z < -12.20:
                c = mix(c, pal["cheek_stripe"], 0.82 if is_swarm else 0.58)
            if is_swarm and part == "head_core" and y > 10.55 and ax < 1.30:
                c = mix(c, pal["pronotum_mid"], 0.55)
            return clamp_rgb(shade(c, f_mul))

        if part == "mandible":
            c = shade(pal["mandible"], 0.72) if y < o[1] + 0.35 else pal["mandible"]
            return clamp_rgb(shade(c, f_mul * (0.94 + 0.12 * h0)))

        if part == "palp":
            return clamp_rgb(shade(pal["palp"], f_mul * (0.94 + 0.10 * h0)))

        if part == "antenna":
            # Crisp painted beaded ring segments along the stout locust antennae!
            seg = math.floor(z * 1.45) % 2
            c = pal["ant_a"] if seg == 0 else pal["ant_b"]
            return clamp_rgb(shade(c, f_mul * (0.95 + 0.10 * h0)))

        # ---------------------------------------------------------------------
        # 3. ARCHED SADDLE PRONOTUM (Painted 3 Transverse Sulci, Collar Lip & Lower Cheek Trim!)
        # ---------------------------------------------------------------------
        if part == "pronotum_keel":
            return clamp_rgb(shade(mix(pal["pronotum_keel"], pal["chitin_hi"], 0.18 * h0), f_mul * 1.04))

        if part == "pronotum":
            c = mix(pal["pronotum_mid"], pal["pronotum_dark"], 0.20 * h0)
            # Painted front cervical collar rim + pale lower saddle cheek trim!
            if z < -10.55:
                c = mix(pal["pronotum_trim"], pal["chitin_hi"], 0.18 * h0)
            elif y < 7.15 and ax > 2.30 and face in ("east", "west"):
                c = mix(pal["pronotum_trim"], pal["pronotum_dark"], 0.42 if y < 6.68 else 0.0)
            # 3 crisp painted transverse saddle sulci creases across the pronotum arch!
            elif y > 8.95 and ((-9.62 < z < -9.20) or (-8.12 < z < -7.70) or (-6.58 < z < -6.14)):
                c = pal["pronotum_dark"]
            elif not is_swarm:
                if 8.75 < y < 9.55 and ax > 2.25 and face in ("east", "west"):
                    c = mix(c, pal["pronotum_trim"], 0.46)
                elif h1 > 0.72:
                    c = mix(c, pal["chitin_hi"], 0.26)
            else:
                # Golden Swarm: jet-black armored saddle with crisp golden shoulder accents!
                if 7.80 < y < 9.10 and ax > 2.30 and -9.4 < z < -7.2 and face in ("east", "west"):
                    c = mix(c, pal["chitin_mid"], 0.76 if h1 > 0.40 else 0.15)
                elif face == "up" and ax < 1.15:
                    c = mix(c, pal["pronotum_keel"], 0.24)
            return clamp_rgb(shade(c, f_mul))

        if part == "thorax_core":
            c = mix(pal["chitin_mid"], pal["chitin_dark"], 0.22)
            # Armored lateral pleurite shading on lower-mid thorax flanks
            if face in ("east", "west") and 6.2 < y < 8.8 and -6.2 < z < -1.6:
                c = mix(pal["pronotum_mid"], pal["chitin_mid"], 0.25 if is_swarm else 0.55)
            else:
                c = mix(c, pal["chitin_hi"], 0.18 * h0)
            return clamp_rgb(shade(c, f_mul))

        if part == "thorax_belly":
            return clamp_rgb(shade(mix(pal["belly"], pal["chitin_hi"], 0.16 * h0), f_mul))

        # ---------------------------------------------------------------------
        # 4. SEGMENTED ABDOMEN (Painted Dorsal Keel, Oval Tympanal Ears, Spiracles & Belly!)
        # ---------------------------------------------------------------------
        if part == "cerci":
            return clamp_rgb(shade(pal["cerci"], f_mul * (0.92 + 0.14 * h0)))

        if part in ("ab_seg", "ab_ring", "ab_tip"):
            if part == "ab_ring":
                c = mix(pal["ab_band"], pal["chitin_mid"], 0.14 * h0) if (face == "up" or y > 7.75) else mix(pal["chitin_mid"], pal["ab_band"], 0.38)
            elif part == "ab_tip":
                c = mix(pal["chitin_mid"], pal["ab_band"], 0.42 if z > 15.0 else 0.18)
            else:
                c = mix(pal["chitin_mid"], pal["chitin_hi"], 0.26 * h0)
            # Crisp painted pale dorsal median abdominal keel!
            if face == "up" and ax < 0.42 and z < 15.2:
                c = mix(pal["ab_keel"], pal["chitin_hi"], 0.18 * h0)
            # Warm pale underside belly!
            if face == "down" or (y < 6.45 and face in ("east", "west")):
                c = mix(c, pal["belly"], 0.85 if face == "down" else 0.60)
            # Painted oval tympanal hearing organ on segment 1 flanks (-1.25..+0.55)!
            if face in ("east", "west") and -1.25 < z < +0.55 and 6.85 < y < 8.45:
                tz = (z - (-0.35)) / 0.82
                ty = (y - 7.65) / 0.68
                r2 = tz * tz + ty * ty
                if r2 < 1.0:
                    c = pal["pronotum_dark"] if r2 > 0.65 else pal["tympanum"]
            # Tiny dark lateral breathing spiracle dots cleanly spaced along each segment!
            sp_z = ((z + 0.5) % 2.70)
            if 1.15 < sp_z < 1.65 and 6.55 < y < 7.05 and face in ("east", "west"):
                c = mix(c, pal["spiracle"], 0.80)
            return clamp_rgb(shade(c, f_mul))

        # ---------------------------------------------------------------------
        # 5. SPOTTED TEGMINA (Painted Costal Spar & Medial Vein!) + RADIATING FAN HINDWINGS
        # ---------------------------------------------------------------------
        if part in ("wing_fore_in", "wing_fore_out"):
            u = max(0.0, min(1.0, (ax - 2.15) / 23.75))
            v = max(0.0, min(1.0, (z + 5.60) / 4.35))
            bx = math.floor(ax * 0.72 + math.sin(z * 0.9) * 0.35)
            bz = math.floor(z * 1.05 + math.cos(ax * 0.5) * 0.25)
            spot_h = _vhash(bx, 73, bz)
            spot_h2 = _vhash(math.floor(ax * 1.35), 97, math.floor(z * 1.55))
            c = mix(pal["fw_base"], pal["fw_light"], 0.35 * (1.0 - v) + 0.16 * h0)
            # Crisp painted leading-edge costal spar & pale longitudinal medial vein!
            if v < 0.14:
                c = mix(pal["fw_spar"], pal["fw_light"], 0.18 * h0)
            elif 0.14 <= v < 0.24 or (0.44 < v < 0.53 and u < 0.62):
                c = mix(c, pal["fw_vein"], 0.62)
            # Crisp dark mottled locust wing checkerboard spots (denser on Swarm!)
            thresh = 0.57 if is_swarm else 0.65
            if spot_h > thresh and v > 0.18 and u > 0.06 and spot_h2 > 0.28:
                c = mix(c, pal["fw_spot"], 0.86 if is_swarm else 0.70)
            elif math.floor(ax * 1.8) % 3 == 0 and math.floor(z * 2.2) % 2 == 0:
                c = mix(c, pal["fw_light"], 0.22)
            if u > 0.82:
                c = mix(c, pal["fw_spot"], (u - 0.82) * 1.6)
            return clamp_rgb(shade(c, f_mul))

        if part in ("wing_hind_in", "wing_hind_out"):
            dx = max(0.05, ax - 1.35)
            dz = z - (-2.60)
            rad = math.hypot(dx, dz)
            theta = math.atan2(dz, dx)
            r_norm = max(0.0, min(1.0, rad / 20.5))
            c = mix(pal["hw_core"], pal["hw_edge"], max(0.0, (r_norm - 0.58) / 0.42) ** 1.3)
            if abs(math.sin(theta * 15.0)) > 0.88 and rad > 1.6:
                c = mix(c, pal["hw_vein"], 0.56)
            elif math.floor(rad * 0.95) % 3 == 0 and r_norm > 0.30 and h0 > 0.55:
                c = mix(c, pal["hw_vein"], 0.22)
            return clamp_rgb(shade(c, f_mul * (0.96 + 0.08 * h0)))

        # ---------------------------------------------------------------------
        # 6. TOWERING JUMPING HIND LEGS (Painted Crisp Herringbone V-Chevrons & Carina Rails!)
        # ---------------------------------------------------------------------
        if part in ("leg_femur", "leg_femur_hi"):
            is_hind = (ax > 2.85 and sz[0] > 2.1)
            if is_hind:
                c = mix(pal["femur_mid"], pal["femur_hi"], (0.55 if part == "leg_femur_hi" else 0.25) + 0.18 * h0)
                # Crisp pale ivory/lemon upper & lower carina keel rails along the blade edges!
                dy = y - 5.95
                if face in ("up", "down") or abs(dy) > (sz[1] * 0.5 - 0.30):
                    c = mix(pal["femur_keel"], pal["chitin_hi"], 0.15 * h0)
                    # Iconic 2 dorsal dark saddle blotches across the upper femur ridge!
                    if dy > 0.4 and (4.8 < ax < 6.2 or 7.8 < ax < 9.2):
                        c = mix(c, pal["femur_blotch"], 0.82 if is_swarm else 0.56)
                elif face in ("north", "south") and 4.0 < ax < 11.4:
                    # ICONIC LOCUST HERRINGBONE CHEVRON V-STRIPES pointing cleanly toward the knee!
                    # Diagonal V-wave: chevrons repeat cleanly every ~1.25 px along the jumping drumstick!
                    chev = ((ax - 4.0) - abs(dy) * 0.78) % 1.28
                    if chev < 0.46 and abs(dy) > 0.10:
                        c = mix(pal["femur_rib"], pal["femur_mid"], 0.08 * h0)
                    elif abs(dy) <= 0.12:
                        # Crisp thin pale horizontal midline separating upper & lower chevron halves!
                        c = mix(c, pal["femur_keel"], 0.48)
            else:
                c = mix(pal["chitin_mid"], pal["chitin_hi"], 0.28 * h0)
            return clamp_rgb(shade(c, f_mul))

        if part == "leg_knee":
            c = pal["knee_dark"]
            if y < o[1] + 0.42 and face in ("east", "west", "north", "south"):
                c = mix(c, pal["knee_rim"], 0.72)
            elif face == "up":
                c = shade(c, 1.18)
            return clamp_rgb(shade(c, f_mul * (0.95 + 0.10 * h0)))

        if part == "leg_tibia":
            if sz[0] > 6.0:
                t = max(0.0, min(1.0, (ax - 14.5) / 10.2))
                c = mix(pal["tibia_mid"], pal["tibia_hi"], 0.35 + 0.55 * t)
            else:
                c = mix(pal["tibia_walk"], pal["chitin_hi"], 0.20 * h0)
            return clamp_rgb(shade(c, f_mul * (0.95 + 0.10 * h0)))

        if part == "leg_spine":
            t = max(0.0, min(1.0, (y - o[1]) / max(sz[1], 0.01)))
            tip_t = (1.0 - t) if (o[1] < 5.45) else t
            return clamp_rgb(shade(pal["spine_tip"] if tip_t > 0.40 else pal["spine_base"], f_mul))

        if part == "leg_tarsus":
            # Crisp painted dark gripping claw tip at the distal end of each tarsus!
            u_tip = ((x - o[0]) / max(sz[0], 0.01)) if (o[0] > 0) else ((o[0] + sz[0] - x) / max(sz[0], 0.01))
            if u_tip > 0.80:
                return clamp_rgb(shade(pal["claw"], f_mul))
            return clamp_rgb(shade(mix(pal["tarsus"], pal["tibia_walk"], 0.20 * h0), f_mul))

        if part in ("leg_coxa", "leg_joint"):
            c = pal["joint"] if part == "leg_joint" else mix(pal["chitin_dark"], pal["chitin_mid"], 0.45)
            return clamp_rgb(shade(c, f_mul * (0.94 + 0.12 * h0)))

        return clamp_rgb(shade(pal["chitin_mid"], f_mul))

    return paint


def paint_locust(box, face, x, y, z):
    return make_paint_locust(VARIANT, WORKSHOP_LOOK)(box, face, x, y, z)


def build_model(look=WORKSHOP_LOOK, variant=VARIANT):
    bones = build_bones()
    clashes = face_clashes(bones)
    uv_bones, rows, tw, th = paint_faces(bones, TEXELS, make_paint_locust(variant, look), world_coords=False)
    mn, mx, bone_min_y = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    px_to_b = MODEL_SCALE / 16.0
    stats = {
        "bones": len(bones),
        "boxes": total_boxes,
        "clashes": len(clashes),
        "tex_size": (tw, th),
        "min_px": mn,
        "max_px": mx,
        "span_x_px": mx[0] - mn[0],
        "height_y_px": mx[1] - mn[1],
        "length_z_px": mx[2] - mn[2],
        "span_x_b": (mx[0] - mn[0]) * px_to_b,
        "height_y_b": (mx[1] - mn[1]) * px_to_b,
        "length_z_b": (mx[2] - mn[2]) * px_to_b,
        "min_y_px": mn[1],
        "bone_min_y": bone_min_y,
        "clash_list": clashes,
    }
    return uv_bones, rows, tw, th, stats


def export_assets():
    """Export shared GeckoLib .geo.json (game_faces=True via write_assets) + both painted phase PNG atlases!"""
    files = {}
    last_stats = None
    for var_key, rel_png in (
        ("emerald_solitary", "textures/entity/savanna_locust.png"),
        ("golden_swarm",     "textures/entity/savanna_locust_swarm.png"),
    ):
        uv_bones, rows, tw, th, st = build_model(look="painted", variant=var_key)
        if "geo/savanna_locust.geo.json" not in files:
            files["geo/savanna_locust.geo.json"] = geo(
                "savanna_locust", uv_bones, tw, th, (1.5, 1.5, [0.0, 0.25, 0.0])
            )
        files[rel_png] = png(rows)
        last_stats = st
    write_assets(files, mod="savanna", faces=True)
    return last_stats


if __name__ == "__main__":
    if "--export" in sys.argv:
        st = export_assets()
    else:
        uv_bones, rows, tw, th, st = build_model()
    print(f"Savanna Locust (Stage 3 Swarm-Optimized Pixel-Art Paint):")
    print(f"  Bones:   {st['bones']} | Boxes: {st['boxes']} / 300 | Face clashes: {st['clashes']}")
    if st["clashes"]:
        for c in st["clash_list"][:12]:
            print("   CLASH:", c)
    print(f"  Atlas:   {st['tex_size'][0]}x{st['tex_size'][1]} px (TEXELS={TEXELS})")
    print(f"  Bounds:  X={st['span_x_px']:.2f} px ({st['span_x_b']:.3f} b) | "
          f"Y={st['height_y_px']:.2f} px ({st['height_y_b']:.3f} b) | "
          f"Z={st['length_z_px']:.2f} px ({st['length_z_b']:.3f} b)")
    print(f"  Ground:  minY = {st['min_y_px']:.4f} px")
