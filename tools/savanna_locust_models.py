"""Savanna Locust (Schistocerca gregaria / Locusta migratoria) — Stage 1 Plain 3D Shape Builder.

Prey Insects Batch 2 (#3 of 4) — antcolonies:savanna_locust (savanna, 'six_legged' family).
Researched real African locust anatomy (solitarious Emerald vs gregarious Golden Swarm phases):
  - Tall upright hypognathous helmet-wedge head, large vertical oval compound eyes, short stout
    forward-sweeping antennae, articulated chewing mandibles & palps underneath.
  - Iconic high-arched saddle pronotum shield with dorsal median keel (carina) behind the head.
  - Sleek cylindrical-tapered 3-bone segmented abdomen gently upturned at the tip.
  - 4 independent 2-bone wings: long slender leathery tegmina (forewings) extending cleanly past
    the tail tip in a vertical roof-tent at rest + broad fan-like hindwings hidden underneath
    that burst open in a 0.47-block flutter-glide when catapult-jumping!
  - SIGNATURE SHOWSTOPPER: Towering spring-loaded jumping hind legs (leg_l3/r3) hugging tightly
    parallel to the flanks, with swollen muscular blade-femurs rising HIGH ABOVE the back and
    long spiny hind tibiae sweeping sharply down to exact y = 0.000!

Scale: MODEL_SCALE = 0.145 (110.34 model px = 1.0 real block, 1 px = 0.0090625 blocks).
Target drawn size:
  - Body length:   ~0.30 blocks (~33.2 px from vertical brow to folded tegmina wingtips)
  - Knee peak H:   ~0.13 blocks (~14.2 px from exact y = 0.000 feet to towering hind knee caps)
  - Open wingspan: ~0.48 blocks (~52.6 px tip-to-tip in jump/flutter-glide!)

Run:
    python tools/savanna_locust_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, mix, shade, hash3, paint_faces, png, face_clashes  # noqa: E402
from insect_prey_common import (  # noqa: E402
    smooth_ring_z, radial_leg_3, box_along_x,
    world_bounds, clamp_rgb,
)

MODEL_SCALE = 0.145  # 110.34 model px = 1.0 real block (~0.30b body, ~0.48b open glide span)
TEXELS = 4.0         # crisp 512x512 atlas
WORKSHOP_LOOK = "plain"
VARIANT = "emerald_solitary"

LOCUST_VARIANTS = [
    ("emerald_solitary", "Emerald Solitary",  "Solitarious phase · Vibrant savanna emerald-green, olive-speckled tegmina, chartreuse hindwing fans"),
    ("golden_swarm",     "Golden Swarm",      "Gregarious phase · Electric chrome-yellow & jet-black saddle armor, dark-spotted tegmina, golden fans"),
]

# Clean Studio-Clay color-coded anatomical parts for Stage 1 Plain 3D Shape review
PLAIN_PALETTE = {
    "head_core":      (108, 168, 72),   # emerald savanna clay preview
    "head_face":      (124, 182, 84),
    "head_mouth":     (76, 118, 52),
    "mandible":       (54, 42, 34),
    "eye":            (156, 98, 56),    # warm bronze-amber vertical striped locust eye preview
    "antenna":        (114, 146, 68),
    "pronotum":       (94, 154, 62),    # iconic arched saddle shield
    "pronotum_keel":  (186, 206, 112),  # pale dorsal median carina ridge!
    "thorax_core":    (86, 138, 58),
    "thorax_belly":   (152, 184, 96),
    "ab_seg":         (104, 160, 68),
    "ab_ring":        (78, 126, 52),
    "ab_belly":       (168, 194, 108),
    "ab_tip":         (84, 132, 56),
    "wing_fore_in":   (126, 152, 82),   # sleek narrow leathery tegmina (inner)
    "wing_fore_out":  (116, 142, 74),   # sleek narrow leathery tegmina (outer)
    "wing_spar":      (86, 112, 56),
    "wing_hind_in":   (224, 212, 92),   # bright pale-gold pleated hindwing fan!
    "wing_hind_out":  (212, 198, 82),
    "leg_coxa":       (88, 136, 58),
    "leg_femur":      (108, 166, 70),
    "leg_femur_hi":   (174, 204, 102),  # muscular chevron-ribbed hind drumstick highlight!
    "leg_knee":       (54, 44, 34),     # dark fortified catapult knee cap (semilunar process)
    "leg_tibia":      (184, 106, 64),   # warm terracotta-coral hind tibia preview (real locust pop!)
    "leg_tarsus":     (142, 92, 54),
    "leg_joint":      (72, 108, 48),
}


def build_bones():
    """Stage 1 Plain 3D Shape — Savanna Locust (37 bones, ~175 boxes, 0 face clashes, exact y=0.000)."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []}]

    # Agile elevated locust stance: sleek narrow body rides ~4.8 px above ground
    y_belly = 4.80

    # =========================================================================
    # 1. SLEEK THORAX + ICONIC ARCHED SADDLE PRONOTUM SHIELD (Dorsal Median Keel)
    # =========================================================================
    body_cubes = []

    # Narrow, laterally compressed Orthopteran thorax core (locusts are tall & lean, NOT round barrels!)
    smooth_ring_z(body_cubes, -10.80, -6.20, y_belly + 2.95, 2.55, 2.85, "thorax_core", detail=3, jitter=0.1)
    smooth_ring_z(body_cubes, -6.35, -1.30, y_belly + 2.88, 2.48, 2.71, "thorax_core", detail=3, jitter=0.2)

    # ICONIC ARCHED SADDLE PRONOTUM SHIELD hooding the neck & upper thorax!
    # Front collar arch curving smoothly over the shoulders + rear pointed dorsal shield lobe
    body_cubes.append(cube([-2.72, y_belly + 4.35, -11.05], [+2.72, y_belly + 6.18, -5.80], "pronotum"))
    body_cubes.append(cube([-2.32, y_belly + 5.72, -10.75], [+2.32, y_belly + 6.72, -5.15], "pronotum"))
    # Rear triangular tapered shield lobe extending back over the wing bases
    body_cubes.append(cube([-1.92, y_belly + 5.35, -5.25], [+1.92, y_belly + 6.45, -3.55], "pronotum"))
    body_cubes.append(cube([-1.28, y_belly + 5.20, -3.65], [+1.28, y_belly + 6.12, -2.25], "pronotum"))
    # Raised dorsal median ridge (pronotum carina — unmistakable locust silhouette!)
    body_cubes.append(cube([-0.46, y_belly + 6.52, -10.55], [+0.46, y_belly + 7.12, -3.40], "pronotum_keel"))
    # Lateral saddle cheek-flaps draping cleanly down both sides of the prothorax
    for s in (-1, 1):
        body_cubes.append(box_along_x(
            s, 2.38, 2.98, y_belly + 1.85, y_belly + 5.55, -10.85, -6.35, "pronotum",
        ))
        body_cubes.append(box_along_x(
            s, 2.15, 2.74, y_belly + 2.45, y_belly + 5.25, -6.50, -4.60, "pronotum",
        ))

    # Warm pale sternum keel anchoring the 6 legs (0.10 below core ring -> 0 clash!)
    body_cubes.append(cube([-1.75, y_belly - 0.12, -10.10], [+1.75, y_belly + 0.88, -1.65], "thorax_belly"))

    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": [0.0, y_belly + 2.90, -6.00],
        "cubes": body_cubes,
    })

    # =========================================================================
    # 2. UPRIGHT HYPOGNATHOUS HELMET-WEDGE HEAD + VERTICAL EYES + STOUT ANTENNAE + MANDIBLES
    #    Classic tall blunt grasshopper/locust profile!
    # =========================================================================
    head_piv = [0.0, y_belly + 3.40, -10.70]
    head_cubes = []

    # Tall, narrow vertical wedge-shaped head capsule (angled slightly downward-forward!)
    head_cubes.append(cube([-2.12, y_belly + 2.15, -14.05], [+2.12, y_belly + 6.45, -10.55], "head_core"))
    # Gently sloped vertical frons / blunt helmet brow (distinctive locust face!)
    head_cubes.append(cube([-1.82, y_belly + 1.55, -14.75], [+1.82, y_belly + 5.75, -13.65], "head_face"))
    # Crown dome crest between the vertical oval eyes
    head_cubes.append(cube([-1.52, y_belly + 5.95, -13.75], [+1.52, y_belly + 6.92, -10.95], "head_core"))
    # Lower clypeus / labrum chewing muzzle hanging vertically down
    head_cubes.append(cube([-1.58, y_belly + 0.35, -14.55], [+1.58, y_belly + 2.25, -12.35], "head_mouth"))

    # Large tall VERTICAL OVAL compound eyes perched high on upper sides of the head!
    for s in (-1, 1):
        head_cubes.append(box_along_x(
            s, 1.88, 2.74, y_belly + 3.55, y_belly + 6.62, -13.75, -11.65, "eye",
        ))
        head_cubes.append(box_along_x(
            s, 2.48, 3.04, y_belly + 3.98, y_belly + 6.22, -13.45, -11.95, "eye",
        ))
        # Cute small downward maxillary palps flanking the chewing mouthparts
        head_cubes.append(box_along_x(
            s, 0.85, 1.48, y_belly - 0.15, y_belly + 1.15, -14.68, -13.75, "head_mouth",
        ))

    bones.append({
        "name": "head",
        "parent": "body",
        "pivot": head_piv,
        "cubes": head_cubes,
    })

    # Articulated chewing mandibles (for grazing grass blades in Stage 4!)
    for s, tag in ((1, "l"), (-1, "r")):
        mp = [s * 0.72, y_belly + 0.75, -13.85]
        bones.append({
            "name": f"mandible_{tag}",
            "parent": "head",
            "pivot": mp,
            "cubes": [
                box_along_x(s, 0.08, 0.92, y_belly - 0.25, y_belly + 0.90, -14.42, -13.25, "mandible"),
            ],
        })

    # Short stout segmented locust antennae (much shorter & chunkier than cricket whips!)
    for s, tag in ((1, "l"), (-1, "r")):
        ap = [s * 1.12, y_belly + 5.65, -14.55]
        a1_cubes = [
            cube([ap[0] - 0.30, ap[1] - 0.28, ap[2] - 2.30], [ap[0] + 0.30, ap[1] + 0.28, ap[2] + 0.20], "antenna"),
            cube([ap[0] - 0.25, ap[1] - 0.24, ap[2] - 4.70], [ap[0] + 0.25, ap[1] + 0.24, ap[2] - 2.20], "antenna"),
        ]
        bones.append({
            "name": f"antenna_{tag}",
            "parent": "head",
            "pivot": ap,
            "rotation": [-18.0, s * -16.0, s * -4.0],
            "cubes": a1_cubes,
        })
        tp = [ap[0], ap[1], ap[2] - 4.60]
        a2_cubes = [
            cube([tp[0] - 0.22, tp[1] - 0.20, tp[2] - 2.35], [tp[0] + 0.22, tp[1] + 0.20, tp[2] + 0.12], "antenna"),
            cube([tp[0] - 0.16, tp[1] - 0.16, tp[2] - 4.35], [tp[0] + 0.16, tp[1] + 0.16, tp[2] - 2.25], "antenna"),
        ]
        bones.append({
            "name": f"antenna_{tag}_tip",
            "parent": f"antenna_{tag}",
            "pivot": tp,
            "rotation": [12.0, s * -10.0, 0.0],
            "cubes": a2_cubes,
        })

    # =========================================================================
    # 3. SLEEK TAPERED SEGMENTED ABDOMEN (3 Articulated Bones, Gently Upturned Tip)
    # =========================================================================
    ab1_piv = [0.0, y_belly + 2.75, -1.50]
    ab1_cubes = []
    smooth_ring_z(ab1_cubes, -1.75, +1.25, y_belly + 2.75, 2.32, 2.48, "ab_seg",  detail=3, jitter=0.1)
    smooth_ring_z(ab1_cubes, +1.10, +3.95, y_belly + 2.72, 2.22, 2.36, "ab_ring", detail=3, jitter=0.2)
    smooth_ring_z(ab1_cubes, +3.80, +6.55, y_belly + 2.68, 2.08, 2.20, "ab_seg",  detail=3, jitter=0.3)
    ab1_cubes.append(cube([-1.32, y_belly + 0.22, -1.35], [+1.32, y_belly + 0.90, +6.35], "ab_belly"))

    bones.append({
        "name": "abdomen_1",
        "parent": "body",
        "pivot": ab1_piv,
        "rotation": [0.0, 0.0, 0.0],
        "cubes": ab1_cubes,
    })

    ab2_piv = [0.0, y_belly + 2.68, +6.35]
    ab2_cubes = []
    smooth_ring_z(ab2_cubes, +6.20, +8.85,  y_belly + 2.68, 1.90, 2.00, "ab_ring", detail=2, jitter=0.4)
    smooth_ring_z(ab2_cubes, +8.70, +11.25, y_belly + 2.72, 1.66, 1.76, "ab_seg",  detail=2, jitter=0.5)
    ab2_cubes.append(cube([-1.05, y_belly + 0.72, +6.35], [+1.05, y_belly + 1.28, +11.10], "ab_belly"))

    bones.append({
        "name": "abdomen_2",
        "parent": "abdomen_1",
        "pivot": ab2_piv,
        "rotation": [2.0, 0.0, 0.0],
        "cubes": ab2_cubes,
    })

    ab3_piv = [0.0, y_belly + 2.75, +11.05]
    ab3_cubes = []
    smooth_ring_z(ab3_cubes, +10.90, +13.35, y_belly + 2.80, 1.38, 1.48, "ab_ring", detail=2, jitter=0.6)
    ab3_cubes.append(cube([-0.96, y_belly + 1.82, +13.20], [+0.96, y_belly + 3.88, +15.15], "ab_tip"))
    # Slight upward-curved locust abdominal apex / cerci nubs
    ab3_cubes.append(cube([-0.54, y_belly + 2.35, +15.05], [+0.54, y_belly + 3.82, +16.35], "ab_tip"))

    bones.append({
        "name": "abdomen_3",
        "parent": "abdomen_2",
        "pivot": ab3_piv,
        "rotation": [4.0, 0.0, 0.0],
        "cubes": ab3_cubes,
    })

    # =========================================================================
    # 4. SLEEK 4-WING SYSTEM (Long Narrow Tegmina + Broad Fan Hindwings, 2 Bones Each)
    #    Built in OPEN FLIGHT pose (0.48b span!) so both flight & folded vertical roof-tent
    #    work cleanly with zero wing clipping!
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        # --- FOREWING / TEGMINA (Inner + Outer Tip): long narrow sword-blade wings! ---
        # Total span per side = 23.6 px -> extends ~3.2 px PAST abdomen tip when folded straight back!
        fw_piv = [s * 2.25, y_belly + 5.55, -4.60]
        fw_in_strips = [
            # (u0, u1, z_lead_rel, z_trail_rel, thick, y_drop) — distinct z_lead per strip -> 0 clashes!
            ( 0.00,  3.20, -0.82, +2.65, 0.56, 0.00),
            ( 3.20,  6.50, -0.94, +3.10, 0.52, 0.03),
            ( 6.50,  9.90, -1.02, +3.35, 0.48, 0.06),
            ( 9.90, 13.10, -0.90, +3.30, 0.44, 0.09),
        ]
        fw_in_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate(fw_in_strips):
            dy = (idx % 2) * 0.016
            y0 = fw_piv[1] - yd - th + dy
            y1 = fw_piv[1] - yd + dy
            u0p = u0 - (0.05 if idx > 0 else 0.0)
            ax0, ax1 = fw_piv[0] + s * u0p, fw_piv[0] + s * u1
            fw_in_world.append(cube([min(ax0, ax1), y0, fw_piv[2] + zl], [max(ax0, ax1), y1, fw_piv[2] + zt], "wing_fore_in"))
            if idx < 3:
                sw = 0.76 - idx * 0.04
                fw_in_world.append(cube(
                    [min(ax0, ax1) + 0.02, y0 - 0.08, fw_piv[2] + zl - 0.04],
                    [max(ax0, ax1) - 0.02, y1 + 0.10, fw_piv[2] + zl + sw],
                    "wing_spar",
                ))
        bones.append({
            "name": f"forewing_{tag}",
            "parent": "body",
            "pivot": fw_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": fw_in_world,
        })

        fwt_piv = [fw_piv[0] + s * 13.00, fw_piv[1] - 0.09, fw_piv[2] - 0.50]
        fw_out_strips = [
            ( 0.00,  3.15, -0.35, +3.65, 0.42, 0.00),
            ( 3.15,  6.25, -0.25, +3.35, 0.38, 0.03),
            ( 6.25,  8.85, -0.10, +2.75, 0.35, 0.06),
            ( 8.85, 10.75, +0.20, +2.05, 0.32, 0.08),
        ]
        fw_out_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate(fw_out_strips):
            dy = (idx % 2) * 0.016
            y0 = fwt_piv[1] - yd - th + dy
            y1 = fwt_piv[1] - yd + dy
            u0p = u0 - (0.05 if idx > 0 else 0.0)
            ax0, ax1 = fwt_piv[0] + s * u0p, fwt_piv[0] + s * u1
            fw_out_world.append(cube([min(ax0, ax1), y0, fwt_piv[2] + zl], [max(ax0, ax1), y1, fwt_piv[2] + zt], "wing_fore_out"))
        bones.append({
            "name": f"forewing_{tag}_tip",
            "parent": f"forewing_{tag}",
            "pivot": fwt_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": fw_out_world,
        })

        # --- HINDWING (Inner + Outer Tip): broad semicircular fan tucked below forewing! ---
        hw_piv = [s * 2.10, y_belly + 4.78, -2.50]
        hw_in_strips = [
            ( 0.00,  3.40, -0.30, +7.60, 0.44, 0.00),
            ( 3.40,  7.00, -0.15, +8.85, 0.42, 0.03),
            ( 7.00, 10.60, +0.10, +8.75, 0.40, 0.06),
        ]
        hw_in_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate(hw_in_strips):
            dy = (idx % 2) * 0.016
            y0 = hw_piv[1] - yd - th + dy
            y1 = hw_piv[1] - yd + dy
            u0p = u0 - (0.05 if idx > 0 else 0.0)
            ax0, ax1 = hw_piv[0] + s * u0p, hw_piv[0] + s * u1
            hw_in_world.append(cube([min(ax0, ax1), y0, hw_piv[2] + zl], [max(ax0, ax1), y1, hw_piv[2] + zt], "wing_hind_in"))
        bones.append({
            "name": f"hindwing_{tag}",
            "parent": "body",
            "pivot": hw_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": hw_in_world,
        })

        hwt_piv = [hw_piv[0] + s * 10.50, hw_piv[1] - 0.10, hw_piv[2] + 0.60]
        hw_out_strips = [
            ( 0.00,  3.30, -0.25, +7.45, 0.38, 0.00),
            ( 3.30,  6.50, +0.35, +6.10, 0.35, 0.03),
            ( 6.50,  9.20, +1.15, +4.45, 0.32, 0.06),
        ]
        hw_out_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate(hw_out_strips):
            dy = (idx % 2) * 0.016
            y0 = hwt_piv[1] - yd - th + dy
            y1 = hwt_piv[1] - yd + dy
            u0p = u0 - (0.05 if idx > 0 else 0.0)
            ax0, ax1 = hwt_piv[0] + s * u0p, hwt_piv[0] + s * u1
            hw_out_world.append(cube([min(ax0, ax1), y0, hwt_piv[2] + zl], [max(ax0, ax1), y1, hwt_piv[2] + zt], "wing_hind_out"))
        bones.append({
            "name": f"hindwing_{tag}_tip",
            "parent": f"hindwing_{tag}",
            "pivot": hwt_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": hw_out_world,
        })

    # =========================================================================
    # 5. SIX ARTICULATED LEGS (Exact y = 0.000, leg_l1..r3 SixLegRig standard!)
    #    - Pair 1 & 2: nimble slender grasping walking legs
    #    - Pair 3: MASSIVE TOWERING SPRING-LOADED LOCUST JUMPING HIND LEGS!
    #      Hug tightly parallel to flanks, swollen drumstick femur rising HIGH ABOVE back,
    #      dark catapult knee cap, long spiny hind tibia sweeping steeply to y = 0.000!
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        # Front grasping leg (leg_l1 / r1)
        bones.extend(radial_leg_3(
            prefix=f"leg_{tag}1", s=s, parent="body",
            hip=(s * 1.95, y_belly + 0.95, -9.25),
            foot_xz=(s * 4.95, -13.10),
            knee_frac=0.45, knee_y=y_belly + 0.55,
            ankle_frac=0.76, ankle_y=1.65,
            r_femur=0.52, r_tibia=0.38, r_tarsus=0.28,
            femur_swell=1.12, tibia_broad=1.0, tibia_spines=0, foot_y=0.0,
        ))
        # Mid grasping leg (leg_l2 / r2)
        bones.extend(radial_leg_3(
            prefix=f"leg_{tag}2", s=s, parent="body",
            hip=(s * 2.15, y_belly + 0.92, -5.65),
            foot_xz=(s * 6.40, -5.85),
            knee_frac=0.46, knee_y=y_belly + 0.65,
            ankle_frac=0.77, ankle_y=1.70,
            r_femur=0.56, r_tibia=0.40, r_tarsus=0.30,
            femur_swell=1.15, tibia_broad=1.0, tibia_spines=0, foot_y=0.0,
        ))
        # SIGNATURE TOWERING JUMPING HIND LEG (leg_l3 / r3)!
        # Hip at (±2.45, 5.95, -2.20), foot at (±5.60, +10.80) -> tight parallel locust stance!
        # Towering knee at knee_y = 13.70 px (+2.5 px ABOVE the folded wing roof!)
        hind = radial_leg_3(
            prefix=f"leg_{tag}3", s=s, parent="body",
            hip=(s * 2.45, y_belly + 1.15, -2.20),
            foot_xz=(s * 5.65, +11.40),
            knee_frac=0.58, knee_y=y_belly + 8.95,
            ankle_frac=0.84, ankle_y=1.75,
            r_femur=0.92, r_tibia=0.44, r_tarsus=0.34,
            femur_swell=1.62, tibia_broad=1.08, tibia_spines=0,
            part_femur="leg_femur_hi", part_accent="leg_knee",
            foot_y=0.0,
        )
        # Sculpt the iconic vertically-deep blade-shaped muscular locust hind-femur chevron bulge!
        fem = hind[0]
        fp = fem["pivot"]
        # Deep muscular proximal drumstick tapering cleanly toward the fortified dark knee cap!
        x_lo, x_mid, x_hi = fp[0] + s * 1.15, fp[0] + s * 5.85, fp[0] + s * 8.15
        fem["cubes"].append(cube(
            [min(x_lo, x_mid), fp[1] - 1.72, fp[2] - 0.76],
            [max(x_lo, x_mid), fp[1] + 1.72, fp[2] + 0.76],
            "leg_femur",
        ))
        fem["cubes"].append(cube(
            [min(x_mid - s * 0.10, x_hi), fp[1] - 1.24, fp[2] - 0.64],
            [max(x_mid - s * 0.10, x_hi), fp[1] + 1.24, fp[2] + 0.64],
            "leg_femur_hi",
        ))
        bones.extend(hind)

    return bones


def paint_locust(box, face, x, y, z):
    """Studio-clay Stage 1 painter with crisp directional shading & subtle phase color coding."""
    part = box.get("_part", "")
    base = PLAIN_PALETTE.get(part, (120, 150, 90))
    f_mul = {
        "up":    1.08,
        "down":  0.76,
        "north": 0.98,
        "south": 0.90,
        "east":  0.96,
        "west":  0.93,
    }.get(face, 1.0)
    n = (hash3(int(round(x * 2.5)), int(round(y * 2.5)), int(round(z * 2.5))) - 0.5) * 0.05
    return clamp_rgb(shade(base, f_mul + n))


def build_model(look=WORKSHOP_LOOK, variant=VARIANT):
    bones = build_bones()
    clashes = face_clashes(bones)
    uv_bones, rows, tw, th = paint_faces(bones, TEXELS, paint_locust, world_coords=False)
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
    }
    return uv_bones, rows, tw, th, stats


if __name__ == "__main__":
    uv_bones, rows, tw, th, st = build_model()
    print(f"Savanna Locust (Stage 1 Plain 3D Shape):")
    print(f"  Bones:   {st['bones']} | Boxes: {st['boxes']} / 300 | Face clashes: {st['clashes']}")
    print(f"  Atlas:   {tw}x{th} px (TEXELS={TEXELS})")
    print(f"  Bounds:  X={st['span_x_px']:.2f} px ({st['span_x_b']:.3f} b) | "
          f"Y={st['height_y_px']:.2f} px ({st['height_y_b']:.3f} b) | "
          f"Z={st['length_z_px']:.2f} px ({st['length_z_b']:.3f} b)")
    print(f"  Ground:  minY = {st['min_y_px']:.4f} px")
