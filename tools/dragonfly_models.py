"""Savanna Dragonfly (Sleek Emperor — Blue Emperor & Emerald Cruiser) — Stage 2 Sculpted Detail & Paint Builder.

Prey Insects Batch 2 (#1 of 4) — antcolonies:dragonfly (savanna, 'six_legged' family).
Reference Inspiration: references/inspiration/dragonfly.png (Anax imperator africana turnaround).
Box Budget: <= 300 boxes (user-approved 2026-12-06: solo aerial hunter, full sculpted head & 3D-spar wings!).

Selected Coats (Shared-Geo, 2 real African savanna variants):
  1. blue_emperor     — Blue Emperor (Anax imperator): sky-blue & black-striped abdomen w/ ochre lower ticks,
                        lime-green & dark-espresso striped thorax, glowing cyan-turquoise faceted eyes
  2. emerald_cruiser  — Emerald Cruiser (Phyllomacromia picta): obsidian & metallic emerald with lemon-yellow rings

Scale: MODEL_SCALE = 0.135 (118.52 model px = 1.0 real block, px = 0.0084375 blocks/px).
Target drawn size:
  - Body length:   ~0.43 blocks (~51 px from protruding frons brow to leaf cerci tips)
  - 4-Wing span:   ~0.58 blocks (~69 px tip-to-tip; proud Emperor V-dihedral & curved glass paddle wings)
  - Perched H:     ~0.16 blocks (~19 px from y=0.000 tarsus claws to raised wingtips)

Run:
    python tools/dragonfly_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png, face_clashes  # noqa: E402
from insect_prey_common import (  # noqa: E402
    smooth_ring_z, radial_leg_3, box_along_x,
    world_bounds, make_plain_painter, clamp_rgb,
)

MODEL_SCALE = 0.135  # 118.52 model px = 1.0 real block (~0.43b body, ~0.58b wingspan)
TEXELS = 4.0         # crisp 512x256 RGBA canvas for polygonal glass wing venation & jewel pixel art!
WORKSHOP_LOOK = "rich"
VARIANT = "blue_emperor"

DRAGONFLY_VARIANTS = [
    ("blue_emperor",    "Blue Emperor",    "Anax imperator · Sky-blue abdomen, apple-green thorax, cyan helmet eyes"),
    ("emerald_cruiser", "Emerald Cruiser", "Phyllomacromia picta · Obsidian & forest-emerald with lemon-yellow rings"),
]

# Clean Studio-Clay color-coded anatomical parts for Stage 2 Sculpted Detail review
PLAIN_PALETTE = {
    "eye":           (48, 186, 214),
    "eye_rim":       (34, 146, 178),
    "head_vertex":   (44, 52, 46),
    "ocelli":        (222, 194, 88),
    "head_frons":    (132, 198, 76),
    "head_clypeus":  (46, 56, 42),
    "head_labrum":   (174, 214, 78),
    "head_occiput":  (54, 48, 38),
    "antenna":       (42, 36, 32),
    "neck":          (66, 54, 40),
    "neck_collar":   (108, 166, 68),
    "thorax":        (124, 188, 72),
    "thorax_dark":   (68, 52, 38),
    "thorax_deck":   (58, 44, 34),
    "thorax_crest":  (148, 206, 82),
    "wing_mount":    (74, 56, 40),
    "wing_spar":     (68, 56, 46),
    "wing_strut":    (82, 68, 56),
    "wing_stigma":   (38, 30, 26),
    "wing_amber":    (218, 152, 58),
    "wing_fore_in":  (214, 238, 250),
    "wing_fore_out": (214, 238, 250),
    "wing_hind_in":  (204, 232, 246),
    "wing_hind_out": (204, 232, 246),
    "ab_base":       (78, 168, 214),
    "ab_mid":        (52, 156, 218),
    "ab_tip":        (44, 134, 198),
    "ab_keel":       (36, 44, 56),
    "ab_belly":      (216, 178, 78),
    "ab_joint":      (38, 44, 52),
    "cerci":         (68, 54, 42),
    "leg_coxa":      (64, 48, 36),
    "leg_femur":     (56, 42, 32),
    "leg_tibia":     (46, 34, 26),
    "leg_tarsus":    (36, 28, 22),
    "leg_joint":     (76, 58, 44),
}


def _add_voxel_eye_dome(cubes, s, cx, cy, cz):
    """Builds a sculpted 7-box multi-tier rounded spherical compound eye dome on side s (+1 left / -1 right).
    Zero coplanar clashes via tiny per-layer offsets; wraps front, outer cheek, crown, and back!
    """
    # Layer 1: Inner main sphere core (tallest & deepest)
    cubes.append(box_along_x(s, cx - 1.30, cx + 1.15, cy - 1.95, cy + 2.05, cz - 2.05, cz + 1.95, "eye"))
    # Layer 2: Upper-inner crown meeting close to midline (classic Anax kissing-eye helmet!)
    cubes.append(box_along_x(s, 0.22, cx + 0.65, cy + 1.55, cy + 2.68, cz - 1.65, cz + 1.55, "eye"))
    # Layer 3: Lower-inner rounded eye chin
    cubes.append(box_along_x(s, cx - 1.05, cx + 0.72, cy - 2.52, cy - 1.65, cz - 1.55, cz + 1.45, "eye_rim"))
    # Layer 4: Outer rounded cheek dome (widest bulge at |x| ~ 4.45 px)
    cubes.append(box_along_x(s, cx + 0.85, cx + 1.98, cy - 1.42, cy + 1.52, cz - 1.52, cz + 1.42, "eye"))
    # Layer 5: Outer apex lens cap (gives true spherical Minecraft voxel contour from Top & Front!)
    cubes.append(box_along_x(s, cx + 1.78, cx + 2.42, cy - 0.88, cy + 0.96, cz - 0.96, cz + 0.88, "eye"))
    # Layer 6: Forward vision dome lens (bulges smoothly beside the frons brow!)
    cubes.append(box_along_x(s, cx - 0.85, cx + 1.28, cy - 1.38, cy + 1.58, cz - 2.62, cz - 1.92, "eye"))
    # Layer 7: Rear rounded occiput eye curve
    cubes.append(box_along_x(s, cx - 0.92, cx + 1.18, cy - 1.44, cy + 1.50, cz + 1.82, cz + 2.48, "eye_rim"))


def build_bones():
    """Stage 2 Sculpted 3D Detail — Sleek Emperor Dragonfly (32 bones, ~245/300 boxes, 0 face clashes)."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []}]

    # Perched elevation: sleek spiny legs hold the tilted thorax ~6.8 px off the ground/perch
    y_belly = 6.8

    # =========================================================================
    # 1. BODY: PROTHORAX NECK + FORWARD-CANTED SCULPTED SYNTHORAX + WING DECK
    # =========================================================================
    body_cubes = []

    # Sculpted prothorax neck saddle + raised green dorsal collar
    smooth_ring_z(body_cubes, -11.45, -10.05, y_belly + 2.38, 1.85, 1.55, "neck", detail=2, jitter=0.1)
    body_cubes.append(cube([-1.45, y_belly + 3.55, -11.15], [1.45, y_belly + 4.35, -9.95], "neck_collar"))

    # Forward-canted muscular synthorax (inspired directly by Hero 3/4 & Thorax Detail closeup!)
    # Tier 1: Lower front chest (tilted forward over leg sockets)
    smooth_ring_z(body_cubes, -10.25, -8.10, y_belly + 2.62, 2.95, 2.78, "thorax", detail=3, jitter=0.2)
    # Tier 2: Main forward-cant flight-muscle shoulder powerhouse (broad, tall, muscular!)
    smooth_ring_z(body_cubes, -8.25, -5.30, y_belly + 3.68, 3.65, 3.62, "thorax", detail=4, jitter=0.3)
    # Tier 3: Mid-rear sloped thorax (houses hindwing flight muscles, tapers downward cleanly)
    smooth_ring_z(body_cubes, -5.45, -2.65, y_belly + 3.45, 3.30, 3.28, "thorax", detail=4, jitter=0.4)
    # Tier 4: Rear metathorax taper into the abdomen waist
    smooth_ring_z(body_cubes, -2.80, -0.35, y_belly + 2.95, 2.48, 2.28, "thorax_dark", detail=3, jitter=0.5)

    # Sculpted dorsal antehumeral crest & dark terraced wing-deck saddle (matches Thorax Detail!)
    body_cubes.append(rot_cube([-1.25, y_belly + 6.18, -9.25], [1.25, y_belly + 7.22, -6.50],
                               "thorax_crest", rotation=[14.0, 0.0, 0.0], pivot=[0.0, y_belly + 6.65, -7.9]))
    body_cubes.append(cube([-1.52, y_belly + 6.55, -7.25], [1.52, y_belly + 7.32, -2.15], "thorax_deck"))
    body_cubes.append(cube([-0.78, y_belly + 7.26, -6.95], [0.78, y_belly + 7.68, -2.45], "thorax_crest"))

    # Sculpted diagonal lateral shoulder ribs (subtle 3D voxel stair relief on thorax sides!)
    for s in (-1, 1):
        body_cubes.append(rot_cube(
            [min(s * 3.15, s * 3.88), y_belly + 1.85, -8.40],
            [max(s * 3.15, s * 3.88), y_belly + 5.35, -6.85],
            "thorax_dark", rotation=[-22.0, 0.0, 0.0], pivot=[s * 3.5, y_belly + 3.6, -7.6]))
        body_cubes.append(rot_cube(
            [min(s * 3.05, s * 3.72), y_belly + 1.95, -5.75],
            [max(s * 3.05, s * 3.72), y_belly + 5.15, -4.35],
            "thorax_dark", rotation=[-22.0, 0.0, 0.0], pivot=[s * 3.4, y_belly + 3.5, -5.0]))
        # 4 sculpted axillary wing-base terrace sockets on the upper thorax shoulders
        body_cubes.append(box_along_x(s, 1.45, 2.75, y_belly + 6.45, y_belly + 7.35, -7.85, -5.55, "wing_mount"))
        body_cubes.append(box_along_x(s, 1.35, 2.65, y_belly + 6.00, y_belly + 6.90, -4.85, -2.55, "wing_mount"))

    # Ventral dark sternum leg-anchor housing
    body_cubes.append(cube([-2.15, y_belly - 0.12, -9.65], [2.15, y_belly + 1.02, -3.30], "thorax_dark"))
    body_cubes.append(cube([-1.45, y_belly - 0.42, -9.15], [1.45, y_belly + 0.10, -4.10], "thorax_deck"))

    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": [0.0, y_belly + 3.0, -5.0],
        "cubes": body_cubes,
    })

    # =========================================================================
    # 2. HEAD: SCULPTED SPHERICAL HELMET EYES + PROTRUDING FACE MASK + OCELLI + ANTENNAE
    # =========================================================================
    head_piv = [0.0, y_belly + 2.85, -11.35]
    head_cubes = []

    y_head = y_belly + 3.25
    z_eye = -13.95

    # Dark occiput helmet rim framing the back of the head & eyes
    head_cubes.append(cube([-2.45, y_head - 1.95, -12.35], [2.45, y_head + 1.85, -11.15], "head_occiput"))
    head_cubes.append(cube([-1.65, y_head - 1.45, -15.85], [1.65, y_head + 1.90, -12.15], "head_vertex"))

    # Twin giant 7-box spherical compound eye domes (width ~9.2 px across, meeting at the top crown!)
    for s in (-1, 1):
        _add_voxel_eye_dome(head_cubes, s, cx=2.18, cy=y_head + 0.18, cz=z_eye)

    # Central vertex triangle & 3 tiny raised jewel ocelli bumps between the upper eyes
    head_cubes.append(cube([-0.68, y_head + 1.88, -16.15], [0.68, y_head + 2.48, -14.75], "head_vertex"))
    head_cubes.append(cube([-0.24, y_head + 2.38, -16.12], [0.24, y_head + 2.74, -15.65], "ocelli"))
    for s in (-1, 1):
        head_cubes.append(box_along_x(s, 0.36, 0.72, y_head + 2.32, y_head + 2.66, -15.48, -15.10, "ocelli"))

    # Iconic protruding layered Emperor FACE MASK (matches "Compound Eyes" closeup!):
    # 1) Bright sculpted protruding frons brow (upper snout bulge between front eye domes)
    head_cubes.append(cube([-1.62, y_head - 0.12, -17.05], [1.62, y_head + 1.56, -15.60], "head_frons"))
    head_cubes.append(cube([-1.18, y_head + 0.22, -17.48], [1.18, y_head + 1.32, -16.92], "head_frons"))
    # 2) Crisp dark recessed clypeus groove / mouth seam right under the frons
    head_cubes.append(cube([-1.48, y_head - 0.76, -17.15], [1.48, y_head - 0.04, -15.68], "head_clypeus"))
    # 3) Chunky rounded bright-lime labrum chin shield (lower face mask!)
    head_cubes.append(cube([-1.32, y_head - 2.18, -17.22], [1.32, y_head - 0.70, -15.52], "head_labrum"))
    head_cubes.append(cube([-0.92, y_head - 2.48, -16.92], [0.92, y_head - 2.08, -15.68], "head_labrum"))
    # 4) Tucked dark mandible cheeks framing the sides/underside of the labrum
    for s in (-1, 1):
        head_cubes.append(box_along_x(s, 1.05, 1.85, y_head - 2.12, y_head - 0.65, -16.65, -14.85, "head_occiput"))
        # 5) Twin sculpted 2-segment angled dark bristle antennae rising proudly from upper brow!
        head_cubes.append(rot_cube(
            [min(s * 0.68, s * 1.06), y_head + 1.85, -17.35],
            [max(s * 0.68, s * 1.06), y_head + 2.25, -16.05],
            "antenna", rotation=[-42.0, s * 20.0, 0.0], pivot=[s * 0.85, y_head + 1.98, -16.10]))
        head_cubes.append(rot_cube(
            [min(s * 1.04, s * 1.32), y_head + 2.75, -18.30],
            [max(s * 1.04, s * 1.32), y_head + 3.03, -17.05],
            "antenna", rotation=[-54.0, s * 30.0, 0.0], pivot=[s * 1.18, y_head + 2.86, -17.10]))

    bones.append({
        "name": "head",
        "parent": "body",
        "pivot": head_piv,
        "cubes": head_cubes,
    })

    # =========================================================================
    # 3. 3-BONE SCULPTED EMPEROR ABDOMEN (S1–S10 + KEEL + BELLY PLATES + LEAF CERCI)
    # =========================================================================
    y_ab = y_belly + 2.90

    # --- abdomen_1 (S1-S3): Swollen basal saddle tapering into sleek S3 waist ---
    ab1_piv = [0.0, y_ab, -0.35]
    ab1_cubes = []
    # S1-S2 swollen Emperor saddle bulb + dorsal keel + warm lower belly plate
    smooth_ring_z(ab1_cubes, -0.45, +2.45, y_ab + 0.02, 2.08, 1.92, "ab_base", detail=3, jitter=0.1)
    ab1_cubes.append(cube([-0.62, y_ab + 1.72, -0.25], [0.62, y_ab + 2.10, +2.35], "ab_keel"))
    ab1_cubes.append(cube([-1.32, y_ab - 2.02, -0.15], [1.32, y_ab - 1.38, +2.35], "ab_belly"))

    smooth_ring_z(ab1_cubes, +2.35, +5.30, y_ab - 0.04, 1.82, 1.66, "ab_base", detail=3, jitter=0.2)
    ab1_cubes.append(cube([-0.52, y_ab + 1.44, +2.45], [0.52, y_ab + 1.78, +5.15], "ab_keel"))
    ab1_cubes.append(cube([-1.12, y_ab - 1.78, +2.45], [1.12, y_ab - 1.18, +5.15], "ab_belly"))

    # S3 pinched sleek waist transition
    ab1_cubes.append(cube([-1.34, y_ab - 1.36, +5.20], [+1.34, y_ab + 1.28, +5.72], "ab_joint"))
    smooth_ring_z(ab1_cubes, +5.62, +9.15, y_ab - 0.08, 1.32, 1.24, "ab_base", detail=2, jitter=0.3)
    ab1_cubes.append(cube([-0.42, y_ab + 1.04, +5.75], [0.42, y_ab + 1.32, +9.02], "ab_keel"))
    ab1_cubes.append(cube([-0.82, y_ab - 1.40, +5.80], [0.82, y_ab - 0.92, +9.00], "ab_belly"))

    bones.append({
        "name": "abdomen_1",
        "parent": "body",
        "pivot": ab1_piv,
        "cubes": ab1_cubes,
    })

    # --- abdomen_2 (S4-S7): Long sleek segmented rod w/ dorsal carina & ochre lower belly strips ---
    ab2_piv = [0.0, y_ab - 0.08, +9.05]
    ab2_cubes = []
    seg_specs_2 = [
        (9.00,  12.15, 1.40, 1.28,  0.00),
        (12.25, 15.35, 1.35, 1.24, -0.02),
        (15.45, 18.55, 1.30, 1.19, -0.04),
        (18.65, 21.65, 1.24, 1.14, -0.06),
    ]
    for idx, (z0, z1, rx, ry, dy) in enumerate(seg_specs_2):
        yc = y_ab - 0.08 + dy
        ab2_cubes.append(cube([-rx * 0.94, yc - ry * 0.94, z0 - 0.16],
                              [+rx * 0.94, yc + ry * 0.94, z0 + 0.30], "ab_joint"))
        smooth_ring_z(ab2_cubes, z0 + 0.22, z1, yc, rx, ry, "ab_mid", detail=2, jitter=0.12 * idx)
        # Raised black dorsal spine ridge + warm golden lower-flank sternum bar (matches Abdomen Pattern closeup!)
        ab2_cubes.append(cube([-0.42, yc + ry * 0.88, z0 + 0.32], [0.42, yc + ry * 1.12, z1 - 0.08], "ab_keel"))
        ab2_cubes.append(cube([-rx * 0.72, yc - ry * 1.08, z0 + 0.38], [rx * 0.72, yc - ry * 0.68, z1 - 0.12], "ab_belly"))

    bones.append({
        "name": "abdomen_2",
        "parent": "abdomen_1",
        "pivot": ab2_piv,
        "cubes": ab2_cubes,
    })

    # --- abdomen_3 (S8-S10 + Sculpted Leaf-Blade Cerci & Epiproct) ---
    ab3_piv = [0.0, y_ab - 0.14, +21.55]
    ab3_cubes = []
    seg_specs_3 = [
        (21.45, 24.45, 1.20, 1.10,  0.00),
        (24.55, 27.35, 1.10, 1.02, -0.02),
        (27.45, 29.75, 0.94, 0.86, -0.04),
    ]
    for idx, (z0, z1, rx, ry, dy) in enumerate(seg_specs_3):
        yc = y_ab - 0.14 + dy
        ab3_cubes.append(cube([-rx * 0.92, yc - ry * 0.92, z0 - 0.15],
                              [+rx * 0.92, yc + ry * 0.92, z0 + 0.28], "ab_joint"))
        smooth_ring_z(ab3_cubes, z0 + 0.20, z1, yc, rx, ry, "ab_tip", detail=2, jitter=0.12 * idx)
        ab3_cubes.append(cube([-0.36, yc + ry * 0.86, z0 + 0.28], [0.36, yc + ry * 1.10, z1 - 0.08], "ab_keel"))
        ab3_cubes.append(cube([-rx * 0.62, yc - ry * 1.06, z0 + 0.32], [rx * 0.62, yc - ry * 0.68, z1 - 0.10], "ab_belly"))

    # Sculpted 2-part leaf-blade cerci (upper claspers) + ventral epiproct tip
    for s in (-1, 1):
        ab3_cubes.append(rot_cube(
            [min(s * 0.22, s * 0.82), y_ab - 0.30, 29.60],
            [max(s * 0.22, s * 0.82), y_ab + 0.18, 31.65],
            "cerci", rotation=[0.0, s * 7.0, 0.0], pivot=[s * 0.50, y_ab - 0.08, 29.65]))
        ab3_cubes.append(rot_cube(
            [min(s * 0.42, s * 0.98), y_ab - 0.24, 31.45],
            [max(s * 0.42, s * 0.98), y_ab + 0.14, 33.20],
            "cerci", rotation=[-4.0, s * 12.0, 0.0], pivot=[s * 0.65, y_ab - 0.06, 31.50]))
    ab3_cubes.append(cube([-0.36, y_ab - 0.62, 29.60], [0.36, y_ab - 0.18, 31.35], "cerci"))

    bones.append({
        "name": "abdomen_3",
        "parent": "abdomen_2",
        "pivot": ab3_piv,
        "cubes": ab3_cubes,
    })

    # =========================================================================
    # 4. FOUR SCULPTED 3D-SPAR + GLASS-LACE WINGS (2-BONE ARCHED CAMBER EACH!)
    # =========================================================================
    # Upgraded from flat cards -> sculpted 3D axillary base + 3D tapered leading-edge costal spar +
    # 3D basal radial strut + 3D amber/obsidian pterostigma tip block + broad airy glass-lace wing cards!
    y_fw = y_belly + 6.95
    y_hw = y_belly + 6.45

    for s, tag in ((1, "l"), (-1, "r")):
        # --- FOREWING (Span: 16.6 inner + 16.0 outer = 32.6 px/side -> ~69.6 px full wingspan!) ---
        fw_x0 = 2.15
        fw_in_len = 16.6
        fw_out_len = 16.0
        fw_tot = fw_in_len + fw_out_len
        fw_z_lead = -8.75
        fw_chord = 7.80

        fw_in_cubes = [
            box_along_x(
                s, fw_x0, fw_x0 + fw_in_len,
                y_fw - 0.05, y_fw + 0.05,
                fw_z_lead, fw_z_lead + fw_chord,
                "wing_fore_in",
                _wspan=(0.0, fw_in_len / fw_tot),
                _wside=s,
            ),
            # 3D sculpted leading-edge costal spar (hugs exact lead_min curve, 0 overhang!)
            box_along_x(s, fw_x0 - 0.20, fw_x0 + fw_in_len * 0.54,
                        y_fw - 0.24, y_fw + 0.26, fw_z_lead + 0.42, fw_z_lead + 0.96, "wing_spar"),
            box_along_x(s, fw_x0 + fw_in_len * 0.50, fw_x0 + fw_in_len + 0.12,
                        y_fw - 0.19, y_fw + 0.21, fw_z_lead + 0.34, fw_z_lead + 0.80, "wing_spar"),
            # 3D sculpted basal radial-medial vein strut fanning cleanly from thorax socket
            rot_cube(
                [min(s * (fw_x0 + 0.15), s * (fw_x0 + 10.5)), y_fw - 0.14, fw_z_lead + 1.50],
                [max(s * (fw_x0 + 0.15), s * (fw_x0 + 10.5)), y_fw + 0.14, fw_z_lead + 1.88],
                "wing_strut", rotation=[0.0, -s * 4.5, 0.0],
                pivot=[s * (fw_x0 + 0.2), y_fw, fw_z_lead + 1.68]),
        ]
        bones.append({
            "name": f"forewing_{tag}",
            "parent": "body",
            "pivot": [s * fw_x0, y_fw, fw_z_lead + 2.20],
            "rotation": [6.0, s * 9.0, -s * 13.5],  # iconic Emperor forward X-spread & proud V-dihedral!
            "cubes": fw_in_cubes,
        })

        fw_tip_x = fw_x0 + fw_in_len
        fw_out_cubes = [
            box_along_x(
                s, fw_tip_x, fw_tip_x + fw_out_len,
                y_fw - 0.05, y_fw + 0.05,
                fw_z_lead, fw_z_lead + fw_chord,
                "wing_fore_out",
                _wspan=(fw_in_len / fw_tot, 1.0),
                _wside=s,
            ),
            # 3D outer leading-edge costal spar (sits flush along u=0.51..0.68 before tip curve)
            box_along_x(s, fw_tip_x - 0.08, fw_tip_x + fw_out_len * 0.34,
                        y_fw - 0.16, y_fw + 0.18, fw_z_lead + 0.37, fw_z_lead + 0.74, "wing_spar"),
            # Iconic 3D dark obsidian + warm amber PTEROSTIGMA seated 100% INSIDE the curved leading edge!
            rot_cube(
                [min(s * (fw_tip_x + fw_out_len * 0.32), s * (fw_tip_x + fw_out_len * 0.62)),
                 y_fw - 0.14, fw_z_lead + 0.56],
                [max(s * (fw_tip_x + fw_out_len * 0.32), s * (fw_tip_x + fw_out_len * 0.62)),
                 y_fw + 0.16, fw_z_lead + 1.24],
                "wing_stigma", rotation=[0.0, -s * 6.0, 0.0],
                pivot=[s * (fw_tip_x + fw_out_len * 0.34), y_fw, fw_z_lead + 0.65]),
            rot_cube(
                [min(s * (fw_tip_x + fw_out_len * 0.60), s * (fw_tip_x + fw_out_len * 0.76)),
                 y_fw - 0.12, fw_z_lead + 0.92],
                [max(s * (fw_tip_x + fw_out_len * 0.60), s * (fw_tip_x + fw_out_len * 0.76)),
                 y_fw + 0.14, fw_z_lead + 1.56],
                "wing_amber", rotation=[0.0, -s * 12.0, 0.0],
                pivot=[s * (fw_tip_x + fw_out_len * 0.60), y_fw, fw_z_lead + 0.96]),
        ]
        bones.append({
            "name": f"forewing_{tag}_tip",
            "parent": f"forewing_{tag}",
            "pivot": [s * fw_tip_x, y_fw, fw_z_lead + 2.20],
            "rotation": [0.0, -s * 1.5, s * 4.5],
            "cubes": fw_out_cubes,
        })

        # --- HINDWING (Span: 15.6 inner + 15.2 outer = 30.8 px/side; broad curved Emperor anal lobe!) ---
        hw_x0 = 2.05
        hw_in_len = 15.6
        hw_out_len = 15.2
        hw_tot = hw_in_len + hw_out_len
        hw_z_lead = -4.95
        hw_chord = 9.80

        hw_in_cubes = [
            box_along_x(
                s, hw_x0, hw_x0 + hw_in_len,
                y_hw - 0.05, y_hw + 0.05,
                hw_z_lead, hw_z_lead + hw_chord,
                "wing_hind_in",
                _wspan=(0.0, hw_in_len / hw_tot),
                _wside=s,
            ),
            box_along_x(s, hw_x0 - 0.20, hw_x0 + hw_in_len * 0.54,
                        y_hw - 0.23, y_hw + 0.25, hw_z_lead + 0.50, hw_z_lead + 1.06, "wing_spar"),
            box_along_x(s, hw_x0 + hw_in_len * 0.50, hw_x0 + hw_in_len + 0.12,
                        y_hw - 0.18, y_hw + 0.20, hw_z_lead + 0.42, hw_z_lead + 0.88, "wing_spar"),
            rot_cube(
                [min(s * (hw_x0 + 0.15), s * (hw_x0 + 10.2)), y_hw - 0.14, hw_z_lead + 1.90],
                [max(s * (hw_x0 + 0.15), s * (hw_x0 + 10.2)), y_hw + 0.14, hw_z_lead + 2.28],
                "wing_strut", rotation=[0.0, -s * 7.5, 0.0],
                pivot=[s * (hw_x0 + 0.2), y_hw, hw_z_lead + 2.08]),
        ]
        bones.append({
            "name": f"hindwing_{tag}",
            "parent": "body",
            "pivot": [s * hw_x0, y_hw, hw_z_lead + 2.30],
            "rotation": [-2.0, -s * 8.5, -s * 7.0],  # crisp natural X-separation from forewing!
            "cubes": hw_in_cubes,
        })

        hw_tip_x = hw_x0 + hw_in_len
        hw_out_cubes = [
            box_along_x(
                s, hw_tip_x, hw_tip_x + hw_out_len,
                y_hw - 0.05, y_hw + 0.05,
                hw_z_lead, hw_z_lead + hw_chord,
                "wing_hind_out",
                _wspan=(hw_in_len / hw_tot, 1.0),
                _wside=s,
            ),
            box_along_x(s, hw_tip_x - 0.08, hw_tip_x + hw_out_len * 0.34,
                        y_hw - 0.15, y_hw + 0.17, hw_z_lead + 0.45, hw_z_lead + 0.80, "wing_spar"),
            rot_cube(
                [min(s * (hw_tip_x + hw_out_len * 0.32), s * (hw_tip_x + hw_out_len * 0.62)),
                 y_hw - 0.13, hw_z_lead + 0.66],
                [max(s * (hw_tip_x + hw_out_len * 0.32), s * (hw_tip_x + hw_out_len * 0.62)),
                 y_hw + 0.15, hw_z_lead + 1.44],
                "wing_stigma", rotation=[0.0, -s * 7.0, 0.0],
                pivot=[s * (hw_tip_x + hw_out_len * 0.34), y_hw, hw_z_lead + 0.78]),
            rot_cube(
                [min(s * (hw_tip_x + hw_out_len * 0.60), s * (hw_tip_x + hw_out_len * 0.76)),
                 y_hw - 0.11, hw_z_lead + 1.12],
                [max(s * (hw_tip_x + hw_out_len * 0.60), s * (hw_tip_x + hw_out_len * 0.76)),
                 y_hw + 0.13, hw_z_lead + 1.84],
                "wing_amber", rotation=[0.0, -s * 14.0, 0.0],
                pivot=[s * (hw_tip_x + hw_out_len * 0.60), y_hw, hw_z_lead + 1.16]),
        ]
        bones.append({
            "name": f"hindwing_{tag}_tip",
            "parent": f"hindwing_{tag}",
            "pivot": [s * hw_tip_x, y_hw, hw_z_lead + 2.30],
            "rotation": [0.0, s * 1.5, s * 3.0],
            "cubes": hw_out_cubes,
        })

    # =========================================================================
    # 5. SIX SLENDER FORWARD-SWEPT SPINY LEGS (EXACT y = 0.000 GROUNDING!)
    # =========================================================================
    leg_specs = [
        # (pair_idx, hip_x, hip_y, hip_z, foot_x, foot_z, knee_f, knee_y, ank_f, ank_y, rf, rt, rm, spines)
        (1, 1.72, y_belly + 0.42, -9.25,  5.60, -13.65, 0.42, y_belly + 0.88, 0.80, 2.28, 0.44, 0.31, 0.22, 2),
        (2, 2.12, y_belly + 0.36, -6.80,  7.55,  -7.60, 0.44, y_belly + 1.52, 0.80, 2.52, 0.48, 0.33, 0.24, 3),
        (3, 2.22, y_belly + 0.36, -4.35,  8.00,  +0.65, 0.45, y_belly + 2.18, 0.80, 2.74, 0.52, 0.35, 0.25, 3),
    ]
    for s, side_tag in ((1, "l"), (-1, "r")):
        for idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rm, spn in leg_specs:
            bones.extend(radial_leg_3(
                f"leg_{side_tag}{idx}", s, "body",
                (s * hx, hy, hz), (s * fx, fz),
                kf, ky, af, ay,
                r_femur=rf, r_tibia=rt, r_tarsus=rm, r_tip=rm * 0.95,
                tibia_spines=spn,
            ))

    return bones


# =============================================================================
# POLYGONAL GLASS-LACE DRAGONFLY WING CARD PAINTER (Stage 2 & Stage 3!)
# =============================================================================
def _wing_envelope(u_all, is_hind):
    """Returns (lead_min, trail_max) in normalized chord [0..1] for graceful broad Emperor wings."""
    # Narrower stem at thorax root flaring smoothly into a broad graceful paddle!
    lead_min = 0.04 + 0.06 * (1.0 - min(1.0, u_all / 0.16)) ** 1.5
    if u_all > 0.74:
        t = (u_all - 0.74) / 0.26
        lead_min += 0.32 * (t ** 2.0)

    if is_hind:
        if u_all < 0.16:
            trail_max = 0.24 + 0.68 * (u_all / 0.16) ** 0.78
        elif u_all < 0.50:
            t = (u_all - 0.16) / 0.34
            trail_max = 0.92 + 0.04 * math.sin(t * math.pi) - 0.04 * t
        elif u_all < 0.80:
            t = (u_all - 0.50) / 0.30
            trail_max = 0.88 - 0.14 * (t ** 1.25)
        else:
            t = (u_all - 0.80) / 0.20
            trail_max = 0.74 - 0.34 * (t ** 1.8)
    else:
        if u_all < 0.18:
            trail_max = 0.24 + 0.54 * (u_all / 0.18) ** 0.80
        elif u_all < 0.76:
            t = (u_all - 0.18) / 0.58
            trail_max = 0.78 + 0.13 * math.sin(t * math.pi * 0.92) - 0.03 * t
        else:
            t = (u_all - 0.76) / 0.24
            trail_max = 0.78 - 0.38 * (t ** 1.85)

    return lead_min, trail_max


def _paint_dragonfly_wing_card(box, face, x, y, z, translucent_mode=True, variant="blue_emperor"):
    """Paints authentic polygonal dragonfly glass-wing venation!
    Supports both Blue Emperor (warm honey-amber root & tips) and Emerald Cruiser (citrine-mint shimmer).
    """
    if face not in ("up", "down"):
        return (0, 0, 0, 0)

    o, sz = box["origin"], box["size"]
    s = box.get("_wside", 1)
    u0_span, u1_span = box.get("_wspan", (0.0, 1.0))
    is_hind = "hind" in box.get("_part", "")

    if s > 0:
        u_local = (x - o[0]) / max(1e-5, sz[0])
    else:
        u_local = ((o[0] + sz[0]) - x) / max(1e-5, sz[0])
    u_local = max(0.0, min(1.0, u_local))
    u_all = u0_span + u_local * (u1_span - u0_span)

    v = (z - o[2]) / max(1e-5, sz[2])
    v = max(0.0, min(1.0, v))

    lead_min, trail_max = _wing_envelope(u_all, is_hind)
    if v < lead_min or v > trail_max or u_all > 0.988:
        return (0, 0, 0, 0)

    # Rounded apex cap
    if u_all > 0.88:
        v_mid = 0.5 * (lead_min + trail_max)
        v_half = max(0.08, 0.5 * (trail_max - lead_min))
        if math.hypot((u_all - 0.88) / 0.11, (v - v_mid) / v_half) > 1.04:
            return (0, 0, 0, 0)

    span_h = max(0.05, trail_max - lead_min)
    vn = (v - lead_min) / span_h  # 0 at leading edge -> 1 at trailing edge
    is_em = (variant == "emerald_cruiser")

    # 1. Strong leading-edge costal rim & crisp trailing-edge rim
    if vn < 0.065:
        return (36, 42, 38, 255) if is_em else (56, 48, 40, 255)
    if vn > 0.945:
        return (104, 126, 118, 255) if is_em else (116, 128, 140, 255)

    # 2. Iconic dark obsidian & amber/citrine pterostigma tip patch (paired with 3D tip block!)
    if 0.70 <= u_all <= 0.83 and vn < 0.24:
        return (22, 26, 24, 255) if is_em else (34, 26, 24, 255)
    if 0.83 < u_all <= 0.90 and vn < 0.26:
        return (236, 214, 62, 255) if is_em else (228, 156, 56, 255)

    # 3. Primary longitudinal dragonfly veins (Subcosta, Radius, Media, Cubitus)
    main_veins = (
        0.16 + 0.03 * math.sin(u_all * 3.1),
        0.34 + 0.06 * u_all,
        0.56 + 0.08 * math.sin(u_all * 2.4),
        0.78 - 0.05 * u_all,
    )
    for mv in main_veins:
        if abs(vn - mv) < 0.022:
            return (64, 78, 72, 255) if is_em else (84, 82, 86, 255)

    # 4. Staggered polygonal cross-veins (authentic brick/honeycomb dragonfly cell mesh!)
    row_f = vn * (5.2 if is_hind else 4.4)
    row_i = int(math.floor(row_f))
    col_freq = 16.0 if row_i < 2 else (13.0 if row_i < 4 else 10.5)
    skew = 0.22 * vn
    col_f = (u_all + skew) * col_freq + (0.48 if (row_i % 2) else 0.0)
    du = min(col_f % 1.0, 1.0 - (col_f % 1.0))
    dv = min(row_f % 1.0, 1.0 - (row_f % 1.0))

    if du < 0.068 or dv < 0.068:
        return (206, 238, 224, 255) if is_em else (216, 232, 244, 255)

    # 5. Warm basal root glint near thorax socket
    if u_all < 0.14 and vn < 0.65:
        if is_em:
            return (198, 224, 118, 138 if translucent_mode else 255)
        return (230, 204, 136, 145 if translucent_mode else 255)

    if translucent_mode:
        glint = 1.0 if ((int(col_f) + row_i) % 5 == 0) else 0.0
        if is_em:
            return (226, 252, 238, 102) if glint else (182, 232, 208, 56)
        return (236, 248, 255, 104) if glint else (196, 224, 244, 58)

    return (0, 0, 0, 0)


# =============================================================================
# STAGE 3 RICH PIXEL-ART COAT PAINTERS (1:1 Minecraft Voxel Shading!)
# =============================================================================
_FACE_BIAS = {"up": 1.06, "down": 0.78, "north": 0.96, "south": 0.93, "east": 0.98, "west": 0.91}


def _paint_blue_emperor_rich(box, face, x, y, z):
    """Coat 1: Blue Emperor (Anax imperator africana) — Reference-matched jewel pixel art!"""
    part = box.get("_part", "")
    if part in ("wing_fore_in", "wing_fore_out", "wing_hind_in", "wing_hind_out"):
        return _paint_dragonfly_wing_card(box, face, x, y, z, translucent_mode=True, variant="blue_emperor")

    fb = _FACE_BIAS.get(face, 1.0)
    gx, gy, gz = int(math.floor(x * 3.0)), int(math.floor(y * 3.0)), int(math.floor(z * 3.0))
    n_fine = hash3(gx, gy, gz)
    ax = abs(x)

    # --- 1. COMPOUND EYES: Glowing Faceted Cerulean-Turquoise-to-Sapphire Domes! ---
    if part in ("eye", "eye_rim"):
        # Smooth spherical jewel gradient: bright aqua-cyan crown -> rich turquoise mid -> deep teal rim
        y_n = max(0.0, min(1.0, (y - 7.8) / 4.8))
        z_n = max(0.0, min(1.0, (-11.6 - z) / 5.2))
        c_deep = (18, 114, 148)
        c_mid  = (34, 178, 208)
        c_hi   = (92, 228, 244)
        col = mix(c_deep, c_mid, smooth(0.20 + 0.65 * y_n + 0.20 * z_n))
        if y_n > 0.58:
            col = mix(col, c_hi, smooth((y_n - 0.58) / 0.42) * 0.65)
        if part == "eye_rim":
            col = mix(col, (14, 86, 118), 0.45)

        # Crisp subtle Minecraft compound-eye facet checkerboard + luminous sky-glint!
        facet = ((int(math.floor(x * 3.2)) + int(math.floor(y * 3.2)) + int(math.floor(z * 3.2))) % 2)
        col = shade(col, 1.04 if facet else 0.94)
        # Signature dark pseudopupil depth spot on front-outer eye hemisphere
        if math.hypot((ax - 3.05) / 0.85, (y - 10.35) / 0.85) < 0.85 and z < -14.8:
            col = mix(col, (10, 52, 76), 0.52)
        # Crisp bright specular highlight cluster on upper-front crown
        if face in ("up", "north", "east", "west") and y > 11.45 and -15.6 < z < -13.2 and 1.1 < ax < 2.9:
            if (int(math.floor(x * 2.5)) + int(math.floor(z * 2.5))) % 2 == 0:
                col = mix(col, (226, 252, 255), 0.62)
        return clamp_rgb(shade(col, fb)) + (255,)

    # --- 2. HEAD FACE MASK, VERTEX, OCELLI & ANTENNAE ---
    if part == "head_frons":
        # Vibrant apple-lime frons brow with authentic Anax dark sapphire-charcoal top bar!
        if y > 11.25 and face in ("up", "north"):
            col = (34, 62, 78) if z < -16.2 else (42, 46, 44)
        else:
            col = mix((116, 186, 62), (168, 222, 82), smooth((y - 9.9) / 1.5))
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part == "head_labrum":
        # Bright sunlit chartreuse-yellow rounded lower jaw shield
        col = mix((158, 204, 66), (206, 232, 92), smooth((y - 7.8) / 1.8))
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part == "head_clypeus":
        return clamp_rgb(shade((38, 42, 34), fb)) + (255,)
    if part == "head_vertex":
        return clamp_rgb(shade((36, 44, 40), fb)) + (255,)
    if part == "head_occiput":
        return clamp_rgb(shade(mix((48, 38, 30), (68, 56, 40), n_fine * 0.45), fb)) + (255,)
    if part == "ocelli":
        return clamp_rgb(shade((246, 212, 82), 1.05)) + (255,)
    if part == "antenna":
        return clamp_rgb(shade((34, 28, 24), fb)) + (255,)

    # --- 3. FORWARD-CANTED SYNTHORAX & NECK (Reference Thorax Detail!) ---
    if part == "neck":
        return clamp_rgb(shade(mix((54, 42, 32), (76, 62, 42), n_fine * 0.4), fb)) + (255,)
    if part == "neck_collar":
        col = mix((102, 168, 58), (146, 206, 76), smooth((y - 10.2) / 1.0))
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part == "thorax":
        # Apple-lime green thorax w/ crisp diagonal dark-espresso oblique sutures & sunlit dorsal highlight!
        y_n = max(0.0, min(1.0, (y - 7.4) / 6.2))
        col = mix((84, 148, 48), (154, 214, 74), smooth(y_n))
        # Subtle diagonal dark suture striping on sides matching Hero 3/4 & Thorax Detail!
        diag = (z + 8.5) + (y - 9.0) * 0.55
        if ax > 2.2 and (abs(diag - 2.1) < 0.42 or abs(diag - 4.7) < 0.42):
            col = (54, 42, 32)
        elif ax > 2.5 and y < 8.6:
            col = mix(col, (66, 52, 36), 0.55)
        elif face == "up" and ax < 1.8:
            col = mix(col, (176, 228, 92), 0.35)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine))) + (255,)

    if part == "thorax_crest":
        col = mix((136, 198, 68), (184, 232, 92), smooth((y - 13.0) / 1.8))
        if (int(math.floor(z * 1.4)) % 2 == 0) and ax < 0.45:
            col = mix(col, (72, 56, 40), 0.40)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part in ("thorax_dark", "thorax_deck"):
        # Rich espresso-walnut wing terrace & diagonal flank bars with warm olive-ochre accents
        base = (52, 40, 30) if part == "thorax_deck" else (62, 48, 34)
        if part == "thorax_dark" and z > -2.6 and y > 9.4 and ax > 1.2:
            # Subtle lime-to-turquoise transition patch at rear metathorax
            base = mix((78, 134, 54), (58, 136, 168), smooth((z + 2.6) / 2.2))
        return clamp_rgb(shade(mix(base, (82, 66, 46), n_fine * 0.32), fb)) + (255,)

    # --- 4. SEGMENTED BLUE EMPEROR ABDOMEN (Reference Abdomen Pattern!) ---
    if part == "ab_base":
        # S1 apple-green saddle -> vibrant turquoise-sky blue on S2 & S3!
        t_bl = smooth((z + 0.2) / 3.2)
        c_grn = (118, 186, 68)
        c_sky = (46, 178, 232)
        col = mix(c_grn, c_sky, t_bl)
        if face == "up" and ax < 0.85:
            col = mix(col, (26, 34, 44), 0.72)  # dark dorsal Emperor midline bar!
        elif y < 8.75:
            col = mix(col, (224, 182, 68), 0.45)  # warm ochre lower edge
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part in ("ab_mid", "ab_tip"):
        # Electric sky-blue dorsal sides w/ pale ice highlight, dark black dorsal border, & golden lower ticks!
        c_azure = (38, 164, 228) if part == "ab_mid" else (34, 146, 212)
        c_ice   = (106, 212, 250)
        y_n = max(0.0, min(1.0, (y - 8.5) / 2.4))
        col = mix((24, 118, 176), c_azure, smooth(y_n))
        if y_n > 0.65 and ax > 0.45:
            col = mix(col, c_ice, 0.42)
        # Bold jet-black serrated dorsal stripe along top midline!
        if ax < 0.56 and y > 10.05:
            col = (24, 28, 36)
        # Signature tiny golden-ochre side tick near front-bottom of each segment!
        seg_u = (z - 9.0) % 3.15
        if y < 9.15 and 0.35 < seg_u < 1.35:
            col = mix(col, (228, 188, 72), 0.68)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part == "ab_keel":
        # Jet-black dorsal spine keel with subtle slate specular pixel
        col = (24, 28, 36) if (int(math.floor(z * 1.5)) % 2 == 0) else (34, 40, 50)
        return clamp_rgb(shade(col, fb)) + (255,)

    if part == "ab_belly":
        # Golden-ochre & dark charcoal checkerboard underside (matches Bottom Turnaround!)
        seg_u = (z + 0.5) % 3.15
        col = (228, 184, 68) if seg_u < 1.85 else (56, 48, 38)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine))) + (255,)

    if part == "ab_joint":
        return clamp_rgb(shade((24, 28, 34), fb)) + (255,)
    if part == "cerci":
        col = mix((58, 44, 34), (92, 70, 50), 0.45 if face == "up" else 0.15)
        return clamp_rgb(shade(col, fb)) + (255,)

    # --- 5. 3D WING SPARS, STRUTS & PTEROSTIGMA TIPS ---
    if part == "wing_mount":
        return clamp_rgb(shade((66, 50, 36), fb)) + (255,)
    if part == "wing_spar":
        col = mix((54, 44, 36), (96, 82, 68), 0.48 if face == "up" else 0.15)
        return clamp_rgb(shade(col, fb)) + (255,)
    if part == "wing_strut":
        return clamp_rgb(shade((76, 64, 52), fb)) + (255,)
    if part == "wing_stigma":
        return clamp_rgb(shade((28, 22, 20), fb)) + (255,)
    if part == "wing_amber":
        return clamp_rgb(shade((232, 162, 58), fb)) + (255,)

    # --- 6. SIX SPINY ESPRESSO-BRONZE LEGS ---
    if part in ("leg_coxa", "leg_joint"):
        return clamp_rgb(shade((84, 64, 46), fb)) + (255,)
    if part == "leg_femur":
        return clamp_rgb(shade(mix((54, 40, 30), (74, 54, 38), 0.45 if face == "up" else 0.10), fb)) + (255,)
    if part == "leg_tibia":
        return clamp_rgb(shade((40, 30, 22), fb)) + (255,)
    if part == "leg_tarsus":
        return clamp_rgb(shade((28, 22, 18), fb)) + (255,)

    return clamp_rgb(shade(PLAIN_PALETTE.get(part, (120, 120, 120)), fb)) + (255,)


def _paint_emerald_cruiser_rich(box, face, x, y, z):
    """Coat 2: Emerald Cruiser (Phyllomacromia picta) — Metallic Forest-Emerald, Obsidian & Lemon-Gold Rings!"""
    part = box.get("_part", "")
    if part in ("wing_fore_in", "wing_fore_out", "wing_hind_in", "wing_hind_out"):
        return _paint_dragonfly_wing_card(box, face, x, y, z, translucent_mode=True, variant="emerald_cruiser")

    fb = _FACE_BIAS.get(face, 1.0)
    gx, gy, gz = int(math.floor(x * 3.0)), int(math.floor(y * 3.0)), int(math.floor(z * 3.0))
    n_fine = hash3(gx, gy, gz)
    ax = abs(x)

    # --- 1. COMPOUND EYES: Glowing Luminous Neon-Emerald & Jade Faceted Domes! ---
    if part in ("eye", "eye_rim"):
        y_n = max(0.0, min(1.0, (y - 7.8) / 4.8))
        z_n = max(0.0, min(1.0, (-11.6 - z) / 5.2))
        c_deep = (10, 96, 52)
        c_mid  = (26, 188, 98)
        c_hi   = (108, 244, 158)
        col = mix(c_deep, c_mid, smooth(0.20 + 0.65 * y_n + 0.20 * z_n))
        if y_n > 0.56:
            col = mix(col, c_hi, smooth((y_n - 0.56) / 0.44) * 0.68)
        if part == "eye_rim":
            col = mix(col, (8, 68, 38), 0.48)

        facet = ((int(math.floor(x * 3.2)) + int(math.floor(y * 3.2)) + int(math.floor(z * 3.2))) % 2)
        col = shade(col, 1.05 if facet else 0.93)
        if math.hypot((ax - 3.05) / 0.85, (y - 10.35) / 0.85) < 0.85 and z < -14.8:
            col = mix(col, (6, 44, 24), 0.52)
        if face in ("up", "north", "east", "west") and y > 11.45 and -15.6 < z < -13.2 and 1.1 < ax < 2.9:
            if (int(math.floor(x * 2.5)) + int(math.floor(z * 2.5))) % 2 == 0:
                col = mix(col, (224, 255, 236), 0.65)
        return clamp_rgb(shade(col, fb)) + (255,)

    # --- 2. FACE MASK: Bright Lemon-Gold Frons & Labrum + Metallic-Jade Brow Bar! ---
    if part == "head_frons":
        if y > 11.20 and face in ("up", "north"):
            col = (18, 72, 48)
        else:
            col = mix((226, 194, 42), (252, 232, 86), smooth((y - 9.9) / 1.5))
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part == "head_labrum":
        col = mix((218, 178, 38), (248, 218, 74), smooth((y - 7.8) / 1.8))
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part == "head_clypeus":
        return clamp_rgb(shade((20, 28, 24), fb)) + (255,)
    if part == "head_vertex":
        return clamp_rgb(shade((16, 42, 30), fb)) + (255,)
    if part == "head_occiput":
        return clamp_rgb(shade((22, 32, 26), fb)) + (255,)
    if part == "ocelli":
        return clamp_rgb(shade((252, 232, 88), 1.05)) + (255,)
    if part == "antenna":
        return clamp_rgb(shade((18, 22, 20), fb)) + (255,)

    # --- 3. METALLIC FOREST-EMERALD THORAX W/ RAZOR-SHARP LEMON RACING STRIPES! ---
    if part == "neck":
        return clamp_rgb(shade((22, 30, 26), fb)) + (255,)
    if part == "neck_collar":
        return clamp_rgb(shade((240, 212, 56), fb)) + (255,)

    if part == "thorax":
        y_n = max(0.0, min(1.0, (y - 7.4) / 6.2))
        col = mix((16, 56, 38), (30, 118, 74), smooth(y_n))
        # Iconic Phyllomacromia bright lemon-yellow diagonal racing bands across metallic emerald flanks!
        diag = (z + 8.5) + (y - 9.0) * 0.55
        if ax > 2.2 and (abs(diag - 1.9) < 0.52 or abs(diag - 4.8) < 0.52):
            col = (244, 218, 56)
        elif face == "up" and 0.85 < ax < 1.95 and z < -5.8:
            col = (244, 218, 56)  # bright yellow antehumeral shoulder stripes!
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine))) + (255,)

    if part == "thorax_crest":
        col = (242, 216, 58) if (int(math.floor(z * 1.2)) % 2 == 0) else (24, 92, 58)
        return clamp_rgb(shade(col, fb)) + (255,)

    if part == "thorax_dark":
        # Sculpted diagonal side ribs painted bold lemon-gold on dark emerald-obsidian thorax!
        if ax > 2.6:
            return clamp_rgb(shade((242, 214, 54), fb)) + (255,)
        return clamp_rgb(shade(mix((18, 34, 26), (26, 62, 44), n_fine * 0.4), fb)) + (255,)

    if part == "thorax_deck":
        return clamp_rgb(shade((18, 28, 24), fb)) + (255,)

    # --- 4. OBSIDIAN & LEMON-GOLD TIGER-RINGED CRUISER ABDOMEN! ---
    if part == "ab_base":
        # S1 metallic emerald -> S2 bold lemon-yellow waist ring -> S3 obsidian w/ yellow saddle!
        if 1.1 < z < 3.4:
            col = (246, 220, 58)
        elif 6.2 < z < 7.6 and y > 9.4:
            col = (242, 214, 54)
        else:
            col = mix((18, 26, 24), (24, 72, 48), smooth((y - 8.2) / 3.0))
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part in ("ab_mid", "ab_tip"):
        # Sleek jet-obsidian body ringed with crisp lemon-gold dorsal saddles (extra-bold signal band on S7!)
        seg_u = (z - 9.0) % 3.15
        in_s7_beacon = (18.6 <= z <= 21.1)  # Iconic Phyllomacromia bright yellow S7 cruiser beacon!
        if in_s7_beacon and y > 9.0:
            col = (248, 224, 62)
        elif part == "ab_mid" and 0.55 < seg_u < 1.55 and y > 9.35:
            col = (242, 214, 54)
        elif part == "ab_tip" and 21.8 < z < 23.2 and y > 9.45:
            col = (238, 206, 52)
        else:
            # Glossy jet-obsidian with subtle metallic forest-teal dorsal sheen
            col = mix((18, 22, 24), (26, 54, 42), 0.45 if face == "up" else 0.12)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine))) + (255,)

    if part == "ab_keel":
        seg_u = (z - 9.0) % 3.15
        if (18.6 <= z <= 21.1) or (9.0 < z < 18.5 and 0.6 < seg_u < 1.5):
            col = (244, 218, 56)
        else:
            col = (16, 20, 22)
        return clamp_rgb(shade(col, fb)) + (255,)

    if part == "ab_belly":
        seg_u = (z + 0.5) % 3.15
        col = (212, 182, 48) if seg_u < 1.35 else (22, 26, 26)
        return clamp_rgb(shade(col, fb)) + (255,)

    if part == "ab_joint":
        return clamp_rgb(shade((14, 18, 18), fb)) + (255,)
    if part == "cerci":
        col = (28, 36, 32) if face == "up" else (18, 22, 20)
        return clamp_rgb(shade(col, fb)) + (255,)

    # --- 5. 3D WING SPARS & CITRINE-OBSIDIAN PTEROSTIGMA ---
    if part == "wing_mount":
        return clamp_rgb(shade((24, 48, 34), fb)) + (255,)
    if part == "wing_spar":
        col = mix((26, 34, 30), (54, 72, 62), 0.45 if face == "up" else 0.12)
        return clamp_rgb(shade(col, fb)) + (255,)
    if part == "wing_strut":
        return clamp_rgb(shade((46, 58, 52), fb)) + (255,)
    if part == "wing_stigma":
        return clamp_rgb(shade((18, 22, 20), fb)) + (255,)
    if part == "wing_amber":
        return clamp_rgb(shade((238, 214, 60), fb)) + (255,)

    # --- 6. SLEEK OBSIDIAN & BRONZE-GOLD JOINT LEGS ---
    if part in ("leg_coxa", "leg_joint"):
        return clamp_rgb(shade((96, 88, 38), fb)) + (255,)
    if part == "leg_femur":
        return clamp_rgb(shade(mix((20, 26, 24), (26, 62, 44), 0.42 if face == "up" else 0.10), fb)) + (255,)
    if part == "leg_tibia":
        return clamp_rgb(shade((18, 22, 22), fb)) + (255,)
    if part == "leg_tarsus":
        return clamp_rgb(shade((14, 16, 16), fb)) + (255,)

    return clamp_rgb(shade(PLAIN_PALETTE.get(part, (120, 120, 120)), fb)) + (255,)


VARIANT_PAINTERS = {
    "blue_emperor":    _paint_blue_emperor_rich,
    "emerald_cruiser": _paint_emerald_cruiser_rich,
}

_PLAIN_PAINTER = make_plain_painter(PLAIN_PALETTE)


def paint_dragonfly(box, face, x, y, z):
    if WORKSHOP_LOOK == "plain":
        part = box.get("_part", "")
        if part in ("wing_fore_in", "wing_fore_out", "wing_hind_in", "wing_hind_out"):
            return _paint_dragonfly_wing_card(box, face, x, y, z, translucent_mode=True, variant=VARIANT)
        return _PLAIN_PAINTER(box, face, x, y, z)
    return VARIANT_PAINTERS.get(VARIANT, _paint_blue_emperor_rich)(box, face, x, y, z)


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_dragonfly, world_coords=False)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w, h, l = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    _, rows, tw, th = paint_faces(bones, TEXELS, paint_dragonfly, world_coords=False)
    print(f"Savanna Dragonfly — Stage 3 Rich Paint ({WORKSHOP_LOOK}/{VARIANT}, {tw}x{th} RGBA tex):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes} / 300, Face clashes: {len(clashes)}")
    for cl in clashes[:12]:
        print("  CLASH:", cl)
    print(f"  Bounds (px): W={w:.2f} ({w*MODEL_SCALE/16:.3f}b) H={h:.2f} ({h*MODEL_SCALE/16:.3f}b) L={l:.2f} ({l*MODEL_SCALE/16:.3f}b)")
    print("  Foot min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k})


if __name__ == "__main__":
    main()
