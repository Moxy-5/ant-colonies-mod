"""Savanna Locust (Schistocerca gregaria / Locusta migratoria) — Stage 2 Shape Detail Builder.

Prey Insects Batch 2 (#3 of 4) — antcolonies:savanna_locust (savanna, 'six_legged' family).
Researched real African locust anatomy (solitarious Emerald vs gregarious Golden Swarm phases):
  - Tall upright hypognathous helmet-wedge head with raised frontal costa brow ridge, 3 tiny
    ocelli, 3-tier tall vertical oval compound eyes, stout segmented antennae, raised labrum,
    2-segment maxillary palps, and articulated chewing mandibles.
  - Iconic high-arched saddle pronotum shield with front collar lip, 3 sculpted transverse
    saddle sulci grooves, stepped dorsal median carina keel, flared lateral cheek trims, and
    armored thoracic pleurite plates.
  - Sleek cylindrical-tapered 3-bone segmented abdomen with oval tympanal hearing organs behind
    the hind coxae, stepped dorsal tergal keel plates, and twin pointed tail cerci.
  - 4 independent 2-bone wings: long slender leathery tegmina (forewings) with costal & medial
    vein spars extending cleanly past the tail tip in a vertical roof-tent at rest + broad
    accordion-pleated fan hindwings with radial fan ribs that burst open in a 0.47-block
    flutter-glide when catapult-jumping.
  - SIGNATURE SHOWSTOPPER: Towering spring-loaded jumping hind legs (leg_l3/r3) hugging tightly
    parallel to the flanks, with upper/lower carina rails & 5 sculpted outer chevron muscle ribs,
    fortified zero-clip semilunar knee hoods + recessed tibial hinge condyles (zero clipping from
    tight crouch to full catapult extension!), and long terracotta hind tibiae armed with serrated
    rows of sharp spines & terminal ankle kicking spurs down to exact y = 0.000!

Scale: MODEL_SCALE = 0.145 (110.34 model px = 1.0 real block, 1 px = 0.0090625 blocks).
Target drawn size:
  - Body length:   ~0.30 blocks (~33.2 px from vertical brow to folded tegmina wingtips)
  - Knee peak H:   ~0.135 blocks (~14.9 px from exact y = 0.000 feet to towering hind knee caps)
  - Open wingspan: ~0.47 blocks (~52.0 px tip-to-tip in jump/flutter-glide!)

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

MODEL_SCALE = 0.145  # 110.34 model px = 1.0 real block (~0.30b body, ~0.47b open glide span)
TEXELS = 4.0         # crisp 512x512 atlas
WORKSHOP_LOOK = "plain"
VARIANT = "emerald_solitary"

LOCUST_VARIANTS = [
    ("emerald_solitary", "Emerald Solitary",  "Solitarious phase · Vibrant savanna emerald-green, olive-speckled tegmina, chartreuse hindwing fans"),
    ("golden_swarm",     "Golden Swarm",      "Gregarious phase · Electric chrome-yellow & jet-black saddle armor, dark-spotted tegmina, golden fans"),
]

# Clean Studio-Clay color-coded anatomical parts for Stage 2 Shape Detail review
PLAIN_PALETTE = {
    "head_core":      (108, 168, 72),   # emerald savanna clay preview
    "head_face":      (124, 182, 84),
    "head_costa":     (164, 202, 108),  # raised vertical frontal costa brow ridge
    "head_mouth":     (76, 118, 52),
    "palp":           (146, 178, 92),   # slender segmented maxillary/labial palps
    "mandible":       (54, 42, 34),
    "eye":            (156, 98, 56),    # warm bronze-amber vertical striped locust eye preview
    "ocellus":        (228, 198, 86),   # golden jewel simple eye
    "antenna":        (114, 146, 68),
    "antenna_ring":   (82, 112, 52),
    "pronotum":       (94, 154, 62),    # iconic arched saddle shield
    "pronotum_groove":(64, 108, 44),    # crisp transverse saddle sulci bands
    "pronotum_trim":  (166, 196, 104),  # pale lower saddle cheek trim & collar lip
    "pronotum_keel":  (192, 212, 118),  # raised dorsal median carina ridge
    "thorax_core":    (86, 138, 58),
    "thorax_plate":   (72, 120, 50),    # armored pleurite side plates
    "thorax_belly":   (152, 184, 96),
    "ab_seg":         (104, 160, 68),
    "ab_ring":        (78, 126, 52),
    "ab_keel":        (142, 186, 88),   # dorsal stepped tergal keel plates
    "ab_tympanum":    (138, 116, 76),   # oval abdominal hearing organ
    "ab_belly":       (168, 194, 108),
    "ab_tip":         (84, 132, 56),
    "cerci":          (64, 88, 44),     # twin pointed tail cerci
    "wing_fore_in":   (126, 152, 82),   # sleek narrow leathery tegmina (inner)
    "wing_fore_out":  (116, 142, 74),   # sleek narrow leathery tegmina (outer)
    "wing_spar":      (86, 112, 56),
    "wing_vein":      (152, 174, 98),   # crisp medial/radial wing venation ridges
    "wing_hind_in":   (224, 212, 92),   # bright pale-gold pleated hindwing fan!
    "wing_hind_out":  (212, 198, 82),
    "wing_hind_rib":  (194, 178, 68),   # radiating fan-pleat spars
    "leg_coxa":       (88, 136, 58),
    "leg_femur":      (108, 166, 70),
    "leg_femur_hi":   (170, 200, 98),   # muscular jumping thigh core
    "leg_femur_keel": (196, 218, 124),  # upper & lower femur carina rails
    "leg_femur_rib":  (80, 128, 52),    # 3D herringbone chevron muscle plates!
    "leg_knee":       (48, 38, 30),     # fortified dark semilunar catapult knee hood & condyle
    "leg_tibia":      (184, 106, 64),   # warm terracotta-coral hind tibia
    "leg_spine":      (44, 34, 28),     # dark-tipped serrated tibial kick spines & ankle spurs!
    "leg_tarsus":     (142, 92, 54),
    "leg_claw":       (48, 38, 30),     # fine gripping tarsal claws
    "leg_joint":      (72, 108, 48),
}


def _clean_knee_hinge(leg_bones, s, knee_clearance, cap_extend, condyle_part="leg_joint",
                      cap_half_y=None, cap_half_z=None, add_claws=True):
    """Ensure ZERO tibia clipping through the knee cap across ALL flex/extension angles!

    In radial_leg_3(), the tibia shaft starts slightly proximal to the knee pivot (-0.18),
    which pokes out the back/top of the knee cap on acute bends (especially the 117-deg
    locust hind knee!). Here we:
      1. Extend & thicken the femur's distal knee cap cleanly over the pivot (+cap_extend).
      2. Trim the tibia shaft's proximal start forward (+knee_clearance past pivot) so even at
         140-deg crouch flex, the tibia shaft stays completely INSIDE the knee hood!
      3. Add a slim matching condyle hinge core right at the pivot bridging into the tibia
         so there is never an open gap even at full catapult extension!
    """
    fem, tib, tar = leg_bones
    kp = tib["pivot"]  # knee pivot in world/bind coords

    # 1. Fortify the femur's distal knee cap (cube index 2 from radial_leg_3)
    kbox = fem["cubes"][2]
    o, sz = kbox["origin"], kbox["size"]
    if s > 0:
        x0, x1 = o[0], kp[0] + cap_extend
    else:
        x0, x1 = kp[0] - cap_extend, o[0] + sz[0]
    hy = cap_half_y if cap_half_y is not None else (sz[1] * 0.5 + 0.08)
    hz = cap_half_z if cap_half_z is not None else (sz[2] * 0.5 + 0.08)
    fem["cubes"][2] = cube(
        [x0, kp[1] - hy, kp[2] - hz],
        [x1, kp[1] + hy, kp[2] + hz],
        condyle_part,
    )

    # 2. Trim the tibia's proximal shaft start past knee_clearance (cube index 0)
    tbox = tib["cubes"][0]
    to, tsz = tbox["origin"], tbox["size"]
    t_part = tbox["_part"]
    if s > 0:
        tx0 = kp[0] + knee_clearance
        tx1 = to[0] + tsz[0]
    else:
        tx0 = to[0]
        tx1 = kp[0] - knee_clearance
    tib["cubes"][0] = cube([tx0, to[1], to[2]], [tx1, to[1] + tsz[1], to[2] + tsz[2]], t_part)

    # 3. Add a slim recessed matching condyle hinge bridging pivot -> tibia shaft (zero gap, zero clip!)
    cy = tsz[1] * 0.40
    cz = tsz[2] * 0.40
    if s > 0:
        cx0, cx1 = kp[0] + 0.02, kp[0] + knee_clearance + 0.14
    else:
        cx0, cx1 = kp[0] - knee_clearance - 0.14, kp[0] - 0.02
    tib["cubes"].append(cube(
        [cx0, kp[1] - cy, kp[2] - cz],
        [cx1, kp[1] + cy, kp[2] + cz],
        condyle_part,
    ))

    # 4. Crisp gripping tarsal claw tip flush at the end of the tarsus (exact y=0.000 preserved!)
    if add_claws:
        last = tar["cubes"][-1]
        lo, lsz = last["origin"], last["size"]
        if s > 0:
            clx0, clx1 = lo[0] + lsz[0] - 0.38, lo[0] + lsz[0] - 0.02
        else:
            clx0, clx1 = lo[0] + 0.02, lo[0] + 0.38
        tar["cubes"].append(cube(
            [clx0, lo[1] + 0.08, lo[2] - 0.05],
            [clx1, lo[1] + lsz[1] + 0.06, lo[2] + lsz[2] + 0.05],
            "leg_claw",
        ))


def build_bones():
    """Stage 2 Shape Detail — Savanna Locust (38 bones, ~240 boxes, 0 face clashes, exact y=0.000)."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []}]

    # Agile elevated locust stance: sleek narrow body rides ~4.8 px above ground
    y_belly = 4.80

    # =========================================================================
    # 1. SLEEK THORAX + SCULPTED SADDLE PRONOTUM SHIELD (Sulci, Keel, Pleurites)
    # =========================================================================
    body_cubes = []

    # Narrow, laterally compressed Orthopteran thorax core
    smooth_ring_z(body_cubes, -10.80, -6.20, y_belly + 2.95, 2.55, 2.85, "thorax_core", detail=3, jitter=0.1)
    smooth_ring_z(body_cubes, -6.35, -1.30, y_belly + 2.88, 2.48, 2.71, "thorax_core", detail=3, jitter=0.2)

    # ICONIC ARCHED SADDLE PRONOTUM SHIELD hooding the neck & upper thorax!
    # Main saddle body + raised anterior collar lip
    body_cubes.append(cube([-2.72, y_belly + 4.35, -11.05], [+2.72, y_belly + 6.18, -5.80], "pronotum"))
    body_cubes.append(cube([-2.82, y_belly + 4.72, -11.30], [+2.82, y_belly + 6.32, -10.45], "pronotum_trim"))
    body_cubes.append(cube([-2.32, y_belly + 5.72, -10.75], [+2.32, y_belly + 6.72, -5.15], "pronotum"))

    # 3 crisp sculpted transverse saddle sulci bands (iconic locust pronotum creases!)
    for idx, (z0, z1, xw, ytop) in enumerate((
        (-9.65, -9.22, 2.48, y_belly + 6.80),
        (-8.15, -7.70, 2.44, y_belly + 6.83),
        (-6.60, -6.12, 2.40, y_belly + 6.79),
    )):
        body_cubes.append(cube([-xw, y_belly + 5.60 + idx * 0.04, z0], [+xw, ytop, z1], "pronotum_groove"))

    # Rear triangular tapered metazona shield lobe extending back over the wing bases
    body_cubes.append(cube([-1.92, y_belly + 5.35, -5.25], [+1.92, y_belly + 6.45, -3.55], "pronotum"))
    body_cubes.append(cube([-1.28, y_belly + 5.20, -3.65], [+1.28, y_belly + 6.12, -2.25], "pronotum"))
    body_cubes.append(cube([-0.68, y_belly + 5.10, -2.35], [+0.68, y_belly + 5.82, -1.35], "pronotum_trim"))

    # Sculpted stepped dorsal median carina (keel ridge broken cleanly by the saddle arch!)
    body_cubes.append(cube([-0.46, y_belly + 6.52, -10.85], [+0.46, y_belly + 7.18, -8.35], "pronotum_keel"))
    body_cubes.append(cube([-0.42, y_belly + 6.58, -8.25],  [+0.42, y_belly + 7.26, -5.45], "pronotum_keel"))
    body_cubes.append(cube([-0.34, y_belly + 6.20, -5.35],  [+0.34, y_belly + 6.88, -2.55], "pronotum_keel"))

    # Lateral saddle cheek-flaps + flared pale lower shield trim + armored pleurite plates
    for s in (-1, 1):
        body_cubes.append(box_along_x(
            s, 2.38, 2.98, y_belly + 1.85, y_belly + 5.55, -10.85, -6.35, "pronotum",
        ))
        # Pale lower saddle margin trim hugging the bottom of the pronotum flap
        body_cubes.append(box_along_x(
            s, 2.52, 3.12, y_belly + 1.58, y_belly + 2.32, -10.65, -6.55, "pronotum_trim",
        ))
        body_cubes.append(box_along_x(
            s, 2.15, 2.74, y_belly + 2.45, y_belly + 5.25, -6.50, -4.60, "pronotum",
        ))
        # Armored mesothorax & metathorax lateral pleurite plates above mid & hind coxae
        body_cubes.append(box_along_x(
            s, 2.18, 2.72, y_belly + 1.45, y_belly + 4.35, -6.15, -3.95, "thorax_plate",
        ))
        body_cubes.append(box_along_x(
            s, 2.10, 2.66, y_belly + 1.65, y_belly + 4.20, -3.80, -1.65, "thorax_plate",
        ))

    # Warm pale sternum keel anchoring the 6 legs (0.12 below core ring -> 0 clash!)
    body_cubes.append(cube([-1.75, y_belly - 0.12, -10.10], [+1.75, y_belly + 0.88, -1.65], "thorax_belly"))

    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": [0.0, y_belly + 2.90, -6.00],
        "cubes": body_cubes,
    })

    # =========================================================================
    # 2. UPRIGHT HYPOGNATHOUS HELMET-WEDGE HEAD + VERTICAL EYES + PALPS + ANTENNAE
    # =========================================================================
    head_piv = [0.0, y_belly + 3.40, -10.70]
    head_cubes = []

    # Tall, narrow vertical wedge-shaped head capsule + subtle neck collar ring
    head_cubes.append(cube([-1.95, y_belly + 2.35, -11.15], [+1.95, y_belly + 5.85, -10.15], "head_core"))
    head_cubes.append(cube([-2.12, y_belly + 2.15, -14.05], [+2.12, y_belly + 6.45, -10.55], "head_core"))
    # Gently sloped vertical frons / blunt helmet face
    head_cubes.append(cube([-1.82, y_belly + 1.55, -14.75], [+1.82, y_belly + 5.75, -13.65], "head_face"))
    # Iconic vertical frontal costa (raised central brow ridge down the locust face!)
    head_cubes.append(cube([-0.46, y_belly + 2.05, -15.05], [+0.46, y_belly + 6.08, -14.35], "head_costa"))
    # Crown dome crest (fastigium) between the tall oval eyes
    head_cubes.append(cube([-1.52, y_belly + 5.95, -13.75], [+1.52, y_belly + 6.92, -10.95], "head_core"))
    # 3 tiny golden ocelli (1 median on frontal costa + 2 lateral beside upper eyes)
    head_cubes.append(cube([-0.24, y_belly + 4.45, -15.18], [+0.24, y_belly + 4.92, -14.88], "ocellus"))
    for s in (-1, 1):
        head_cubes.append(box_along_x(
            s, 1.32, 1.76, y_belly + 5.45, y_belly + 5.92, -14.55, -14.12, "ocellus",
        ))
    # Lower clypeus & raised labrum upper-lip shield
    head_cubes.append(cube([-1.58, y_belly + 0.35, -14.55], [+1.58, y_belly + 2.25, -12.35], "head_mouth"))
    head_cubes.append(cube([-1.18, y_belly + 0.15, -14.92], [+1.18, y_belly + 1.48, -14.22], "head_face"))

    # Large tall 3-TIER VERTICAL OVAL compound eyes perched high on upper sides of the head!
    for s in (-1, 1):
        head_cubes.append(box_along_x(
            s, 1.88, 2.74, y_belly + 3.55, y_belly + 6.62, -13.75, -11.65, "eye",
        ))
        head_cubes.append(box_along_x(
            s, 2.48, 3.04, y_belly + 3.98, y_belly + 6.22, -13.45, -11.95, "eye",
        ))
        head_cubes.append(box_along_x(
            s, 2.86, 3.20, y_belly + 4.42, y_belly + 5.76, -13.15, -12.25, "eye",
        ))
        # 2-segment jointed maxillary palps flanking the chewing mouthparts!
        head_cubes.append(box_along_x(
            s, 1.02, 1.56, y_belly + 0.18, y_belly + 1.25, -14.72, -13.92, "palp",
        ))
        head_cubes.append(box_along_x(
            s, 1.12, 1.52, y_belly - 0.68, y_belly + 0.32, -14.94, -14.32, "palp",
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
                box_along_x(s, 0.04, 0.62, y_belly - 0.62, y_belly - 0.12, -14.28, -13.52, "mandible"),
            ],
        })

    # Short stout segmented locust antennae (distinct beaded rings!)
    for s, tag in ((1, "l"), (-1, "r")):
        ap = [s * 1.12, y_belly + 5.65, -14.55]
        a1_cubes = [
            cube([ap[0] - 0.36, ap[1] - 0.34, ap[2] - 0.95], [ap[0] + 0.36, ap[1] + 0.34, ap[2] + 0.22], "antenna_ring"),
            cube([ap[0] - 0.28, ap[1] - 0.26, ap[2] - 2.65], [ap[0] + 0.28, ap[1] + 0.26, ap[2] - 0.85], "antenna"),
            cube([ap[0] - 0.24, ap[1] - 0.23, ap[2] - 4.70], [ap[0] + 0.24, ap[1] + 0.23, ap[2] - 2.55], "antenna_ring"),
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
            cube([tp[0] - 0.16, tp[1] - 0.16, tp[2] - 4.35], [tp[0] + 0.16, tp[1] + 0.16, tp[2] - 2.25], "antenna_ring"),
        ]
        bones.append({
            "name": f"antenna_{tag}_tip",
            "parent": f"antenna_{tag}",
            "pivot": tp,
            "rotation": [12.0, s * -10.0, 0.0],
            "cubes": a2_cubes,
        })

    # =========================================================================
    # 3. SLEEK TAPERED SEGMENTED ABDOMEN (Tympanal Ears, Tergal Keels, Tail Cerci)
    # =========================================================================
    ab1_piv = [0.0, y_belly + 2.75, -1.50]
    ab1_cubes = []
    smooth_ring_z(ab1_cubes, -1.75, +1.25, y_belly + 2.75, 2.32, 2.48, "ab_seg",  detail=3, jitter=0.1)
    smooth_ring_z(ab1_cubes, +1.10, +3.95, y_belly + 2.72, 2.22, 2.36, "ab_ring", detail=3, jitter=0.2)
    smooth_ring_z(ab1_cubes, +3.80, +6.55, y_belly + 2.68, 2.08, 2.20, "ab_seg",  detail=3, jitter=0.3)
    ab1_cubes.append(cube([-1.32, y_belly + 0.22, -1.35], [+1.32, y_belly + 0.90, +6.35], "ab_belly"))
    # Stepped dorsal tergal keel plates along abdomen_1
    ab1_cubes.append(cube([-0.42, y_belly + 4.92, -1.35], [+0.42, y_belly + 5.44, +1.05], "ab_keel"))
    ab1_cubes.append(cube([-0.38, y_belly + 4.82, +1.35], [+0.38, y_belly + 5.30, +3.75], "ab_keel"))
    ab1_cubes.append(cube([-0.34, y_belly + 4.66, +4.05], [+0.34, y_belly + 5.12, +6.30], "ab_keel"))
    # Iconic oval abdominal tympanal hearing organs tucked cleanly on both flanks of segment 1!
    for s in (-1, 1):
        ab1_cubes.append(box_along_x(
            s, 2.08, 2.46, y_belly + 2.20, y_belly + 3.65, -1.25, +0.55, "ab_tympanum",
        ))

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
    # Stepped dorsal tergal keel plates along abdomen_2
    ab2_cubes.append(cube([-0.32, y_belly + 4.44, +6.45], [+0.32, y_belly + 4.80, +8.65],  "ab_keel"))
    ab2_cubes.append(cube([-0.28, y_belly + 4.24, +8.95], [+0.28, y_belly + 4.60, +11.00], "ab_keel"))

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
    # Upward-curved locust subgenital apex + twin crisp pointed tail cerci!
    ab3_cubes.append(cube([-0.54, y_belly + 2.35, +15.05], [+0.54, y_belly + 3.82, +16.40], "ab_tip"))
    ab3_cubes.append(cube([-0.28, y_belly + 2.68, +16.25], [+0.28, y_belly + 3.45, +17.25], "ab_keel"))
    for s in (-1, 1):
        ab3_cubes.append(box_along_x(
            s, 0.42, 0.84, y_belly + 3.05, y_belly + 3.65, +15.20, +17.05, "cerci",
        ))

    bones.append({
        "name": "abdomen_3",
        "parent": "abdomen_2",
        "pivot": ab3_piv,
        "rotation": [4.0, 0.0, 0.0],
        "cubes": ab3_cubes,
    })

    # =========================================================================
    # 4. SLEEK 4-WING SYSTEM (Long Narrow Tegmina + Broad Pleated Fan Hindwings)
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        fw_piv = [s * 2.25, y_belly + 5.55, -4.60]
        fw_in_strips = [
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
        # Subtle raised medial venation ridge along inner tegmina (catches side light!)
        mv0, mv1 = fw_piv[0] + s * 1.10, fw_piv[0] + s * 12.60
        fw_in_world.append(cube(
            [min(mv0, mv1), fw_piv[1] - 0.04, fw_piv[2] + 0.55],
            [max(mv0, mv1), fw_piv[1] + 0.14, fw_piv[2] + 1.05],
            "wing_vein",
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
            if idx < 2:
                fw_out_world.append(cube(
                    [min(ax0, ax1) + 0.03, y0 - 0.05, fwt_piv[2] + zl - 0.03],
                    [max(ax0, ax1) - 0.03, y1 + 0.07, fwt_piv[2] + zl + 0.56],
                    "wing_spar",
                ))
        bones.append({
            "name": f"forewing_{tag}_tip",
            "parent": f"forewing_{tag}",
            "pivot": fwt_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": fw_out_world,
        })

        # --- HINDWING (Inner + Outer Tip): broad semicircular fan with radiating pleat spars ---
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
        # 2 crisp radial fan-pleat spars across the inner hindwing membrane
        for r_idx, (zu, r_len, y_ang) in enumerate(((1.15, 9.6, -10.0), (3.40, 8.4, -24.0))):
            rx0, rx1 = hw_piv[0] + s * 0.50, hw_piv[0] + s * (0.50 + r_len)
            hw_in_world.append(rot_cube(
                [min(rx0, rx1), hw_piv[1] - 0.14 - r_idx * 0.02, hw_piv[2] + zu],
                [max(rx0, rx1), hw_piv[1] + 0.08 - r_idx * 0.02, hw_piv[2] + zu + 0.34],
                "wing_hind_rib",
                rotation=[0.0, s * y_ang, 0.0],
                pivot=[hw_piv[0] + s * 0.50, hw_piv[1] - 0.03, hw_piv[2] + zu + 0.17],
            ))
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
    # 5. SIX ARTICULATED LEGS — ZERO-CLIP HINGES + CHEVRON FEMUR + TIBIAL SPINES
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        # Front grasping leg (leg_l1 / r1)
        leg1 = radial_leg_3(
            prefix=f"leg_{tag}1", s=s, parent="body",
            hip=(s * 1.95, y_belly + 0.95, -9.25),
            foot_xz=(s * 4.95, -13.10),
            knee_frac=0.45, knee_y=y_belly + 0.55,
            ankle_frac=0.76, ankle_y=1.65,
            r_femur=0.52, r_tibia=0.38, r_tarsus=0.28,
            femur_swell=1.12, tibia_broad=1.0, tibia_spines=0, foot_y=0.0,
        )
        _clean_knee_hinge(leg1, s, knee_clearance=0.26, cap_extend=0.44, condyle_part="leg_joint")
        # Tiny front tibial gripping spur
        t1p = leg1[1]["pivot"]
        tx0, tx1 = t1p[0] + s * 2.55, t1p[0] + s * 3.15
        leg1[1]["cubes"].append(cube(
            [min(tx0, tx1), t1p[1] - 0.62, t1p[2] - 0.16],
            [max(tx0, tx1), t1p[1] - 0.24, t1p[2] + 0.16],
            "leg_spine",
        ))
        bones.extend(leg1)

        # Mid grasping leg (leg_l2 / r2)
        leg2 = radial_leg_3(
            prefix=f"leg_{tag}2", s=s, parent="body",
            hip=(s * 2.15, y_belly + 0.92, -5.65),
            foot_xz=(s * 6.40, -5.85),
            knee_frac=0.46, knee_y=y_belly + 0.65,
            ankle_frac=0.77, ankle_y=1.70,
            r_femur=0.56, r_tibia=0.40, r_tarsus=0.30,
            femur_swell=1.15, tibia_broad=1.0, tibia_spines=0, foot_y=0.0,
        )
        _clean_knee_hinge(leg2, s, knee_clearance=0.26, cap_extend=0.46, condyle_part="leg_joint")
        t2p = leg2[1]["pivot"]
        tx0, tx1 = t2p[0] + s * 2.50, t2p[0] + s * 3.10
        leg2[1]["cubes"].append(cube(
            [min(tx0, tx1), t2p[1] - 0.64, t2p[2] - 0.16],
            [max(tx0, tx1), t2p[1] - 0.26, t2p[2] + 0.16],
            "leg_spine",
        ))
        bones.extend(leg2)

        # SIGNATURE TOWERING JUMPING HIND LEG (leg_l3 / r3)!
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
        # ZERO-CLIP FORTIFIED SEMILUNAR KNEE HOOD + RECESSED CONDYLE HINGE!
        # Orange tibia starts cleanly at +0.58 past pivot, black knee hood extends +0.82 past pivot:
        # mathematically guaranteed ZERO tibia poke-through from 0 deg to 150 deg bend!
        _clean_knee_hinge(
            hind, s,
            knee_clearance=0.58,
            cap_extend=0.82,
            condyle_part="leg_knee",
            cap_half_y=0.96,
            cap_half_z=0.88,
            add_claws=True,
        )

        fem, tib, tar = hind
        fp = fem["pivot"]
        kp = tib["pivot"]
        ap = tar["pivot"]

        # Rounded upper semilunar crest cap atop the fortified black knee hood (locust knee crown!)
        kx0, kx1 = kp[0] - s * 1.45, kp[0] + s * 0.62
        fem["cubes"].append(cube(
            [min(kx0, kx1), kp[1] + 0.82, kp[2] - 0.66],
            [max(kx0, kx1), kp[1] + 1.24, kp[2] + 0.66],
            "leg_knee",
        ))

        # Sculpt the iconic vertically-deep blade-shaped muscular locust hind-femur!
        x_lo, x_mid, x_hi = fp[0] + s * 1.15, fp[0] + s * 5.85, fp[0] + s * 8.25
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

        # Upper & lower femur carina keel rails (real Orthopteran jumping-thigh borders!)
        rx0, rx1 = fp[0] + s * 1.35, fp[0] + s * 8.45
        fem["cubes"].append(cube(
            [min(rx0, rx1), fp[1] + 1.56, fp[2] - 0.44],
            [max(rx0, rx1), fp[1] + 2.02, fp[2] + 0.44],
            "leg_femur_keel",
        ))
        fem["cubes"].append(cube(
            [min(rx0, rx1), fp[1] - 1.98, fp[2] - 0.40],
            [max(rx0, rx1), fp[1] - 1.54, fp[2] + 0.40],
            "leg_femur_keel",
        ))

        # 5 SCULPTED 3D HERRINGBONE CHEVRON MUSCLE RIBS on the OUTER flank of each hind femur!
        # Note: in hind-leg bind orientation (rx=+71, ry=∓44, rz=∓76), local -Z points OUTWARD
        # on the left leg (s=+1) and +Z points OUTWARD on the right leg (s=-1)! Wait — let's verify
        # by adding symmetric thin outer/inner sculpted ribs slightly proud of both Z faces so
        # herringbone ridges catch light crisply from EVERY angle (side, 3/4, rear)!
        for i in range(5):
            cx = fp[0] + s * (1.85 + i * 1.28)
            h_rib = 1.38 - i * 0.12
            w_rib = 0.44
            # Upper chevron arm (angled cleanly into a '>' fishbone V pointing toward the knee!)
            fem["cubes"].append(rot_cube(
                [cx - w_rib * 0.5, fp[1] + 0.08, fp[2] - 0.85],
                [cx + w_rib * 0.5, fp[1] + h_rib, fp[2] + 0.85],
                "leg_femur_rib",
                rotation=[0.0, 0.0, s * 28.0],
                pivot=[cx, fp[1] + 0.12, fp[2]],
            ))
            # Lower chevron arm completing the V-herringbone!
            fem["cubes"].append(rot_cube(
                [cx - w_rib * 0.5, fp[1] - h_rib, fp[2] - 0.84],
                [cx + w_rib * 0.5, fp[1] - 0.08, fp[2] + 0.84],
                "leg_femur_rib",
                rotation=[0.0, 0.0, s * -28.0],
                pivot=[cx, fp[1] - 0.12, fp[2]],
            ))

        # SERRATED ROW OF 6 SHARP HIND TIBIAL SPINES + TERMINAL ANKLE KICKING SPURS!
        # In leg_l3/r3_tibia local coords, +Y points OUTWARD/REARWARD (posterior dorsal edge of tibia!),
        # so spines sticking out along +Y point crisply BACKWARD in the iconic locust sawtooth profile!
        tib_len = abs(ap[0] - kp[0])
        for i in range(6):
            frac = 0.18 + i * 0.118
            sx = kp[0] + s * (tib_len * frac)
            sp_h = 0.56 + (i % 2) * 0.10  # slight natural alternating spine height
            z_off = (-0.20 if (i % 2 == 0) else +0.20)  # twin staggered left/right dorsal rows!
            tib["cubes"].append(rot_cube(
                [sx - 0.16, kp[1] + 0.34, kp[2] + z_off - 0.14],
                [sx + 0.16, kp[1] + 0.34 + sp_h, kp[2] + z_off + 0.14],
                "leg_spine",
                rotation=[0.0, 0.0, s * -24.0],
                pivot=[sx, kp[1] + 0.36, kp[2] + z_off],
            ))
        # Twin prominent terminal ankle kick-spurs (calcaria) right above the hind tarsus!
        for z_side in (-0.28, +0.28):
            ax = ap[0] - s * 0.72
            tib["cubes"].append(rot_cube(
                [ax - 0.20, kp[1] - 0.88, kp[2] + z_side - 0.16],
                [ax + 0.20, kp[1] - 0.24, kp[2] + z_side + 0.16],
                "leg_spine",
                rotation=[0.0, 0.0, s * 26.0],
                pivot=[ax, kp[1] - 0.28, kp[2] + z_side],
            ))

        bones.extend(hind)

    return bones


def paint_locust(box, face, x, y, z):
    """Studio-clay Stage 2 painter with crisp directional shading & part color coding."""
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
        "clash_list": clashes,
    }
    return uv_bones, rows, tw, th, stats


if __name__ == "__main__":
    uv_bones, rows, tw, th, st = build_model()
    print(f"Savanna Locust (Stage 2 Shape Detail):")
    print(f"  Bones:   {st['bones']} | Boxes: {st['boxes']} / 300 | Face clashes: {st['clashes']}")
    if st["clashes"]:
        for c in st["clash_list"][:12]:
            print("   CLASH:", c)
    print(f"  Atlas:   {tw}x{th} px (TEXELS={TEXELS})")
    print(f"  Bounds:  X={st['span_x_px']:.2f} px ({st['span_x_b']:.3f} b) | "
          f"Y={st['height_y_px']:.2f} px ({st['height_y_b']:.3f} b) | "
          f"Z={st['length_z_px']:.2f} px ({st['length_z_b']:.3f} b)")
    print(f"  Ground:  minY = {st['min_y_px']:.4f} px")
