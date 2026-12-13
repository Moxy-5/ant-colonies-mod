"""African Cheetah (Acinonyx jubatus) — Stage 1 Plain 3D Shape & Rig Builder (v2 Refined Sculpt).

Built for antcolonies:cheetah (savanna / Golden Grass Plains, 'upright_four_legs' family):
  - Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 block)
  - Proportions (beside Lioness 4.09 x 1.75 b):
      * Shoulder height (withers): ~15.8 px (~0.99 blocks) — sleek, athletic, lighter than Lioness
      * Standing head height:      ~20.6 px (~1.29 blocks) — proud lifted neck (zero AI hunchback!)
      * Nose-to-rump body length:  ~31.4 px (~1.96 blocks) — deep greyhound chest -> high wasp waist
      * Total standing length:     ~48.5 px (~3.03 blocks) — incl. heavy 6-bone counterbalance rudder tail
      * Body width (chest max):     ~6.3 px (~0.39 blocks) — narrow athletic sprinter build
  - Rig designed from day 1 for double-suspension spring-spine rotary gallop:
      * Multi-segment spine: body -> waist -> chest (forebody) + hips (hindbody)
      * Smooth axis-aligned 2-bone ascending neck (neck_base -> neck_upper -> head) for gyro-stabilized sprint head
      * Hero feline head: compact sloped muzzle (~52% skull width), flush brow shelf, 360-deg fur-framed
        recessed amber eyes w/ flush lid_l/r, sliding pupil_l/r, brow_l/r, flush tear-mark muzzle crease,
        black trapezoid nose pad, creamy-white whisker pads & slightly recessed white lower jaw, sealed 3D
        mouth + canines + 2-seg tongue, short rounded black-backed cheetah ears
      * Slender digitigrade sprinter limbs (3-joint front, 4-joint S-curve hind) + compact cleat-claw paws
      * 6-bone heavy counterbalance rudder tail (tail_1..tail_6)
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, shade, mix, paint_faces, png, geo, animations,
    write_assets, face_clashes, from_axes, unit, cross, vsub, vlen, rot,
)

MODEL_SCALE = 1.00
TEXELS = 2.0

WORKSHOP_PARTS = {
    "head":       ["neck_base", "neck_upper", "head", "brow_l", "brow_r",
                   "lid_l", "lid_r", "pupil_l", "pupil_r", "ear_l", "ear_r", "jaw", "tongue"],
    "torso":      ["body", "waist", "chest", "hips"],
    "tail":       ["tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6"],
    "front_legs": ["leg_fl_1", "leg_fl_2", "leg_fl_paw", "leg_fr_1", "leg_fr_2", "leg_fr_paw"],
    "hind_legs":  ["leg_bl_1", "leg_bl_2", "leg_bl_3", "leg_bl_paw",
                   "leg_br_1", "leg_br_2", "leg_br_3", "leg_br_paw"],
}


def _box(x0, x1, y0, y1, z0, z1, part, rot_deg=None, piv=None):
    lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
    hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
    if rot_deg is None:
        return cube(lo, hi, part)
    return rot_cube(lo, hi, part, rotation=rot_deg, pivot=piv)


def _limb_seg(cubes, p0, p1, w, d, part, pad0=0.45, pad1=0.45, x_off=0.0, z_off=0.0):
    """Build one clean box aligned tightly along bone axis p0 -> p1 (local -Y along bone)."""
    vec = vsub(p1, p0)
    length = vlen(vec)
    if length < 0.1:
        return
    ly = unit(vsub(p0, p1))
    lz = unit(cross([1.0, 0.0, 0.0], ly))
    lx = unit(cross(ly, lz))
    R = from_axes(lx, ly, lz)
    mid = [(p0[k] + p1[k]) * 0.5 for k in range(3)]
    mid_shifted = [
        mid[k] + lx[k] * x_off + lz[k] * z_off + ly[k] * ((pad0 - pad1) * 0.5)
        for k in range(3)
    ]
    sl = (length + pad0 + pad1) * 0.5
    cubes.append(rot_cube(
        [mid_shifted[0] - w * 0.5, mid_shifted[1] - sl, mid_shifted[2] - d * 0.5],
        [mid_shifted[0] + w * 0.5, mid_shifted[1] + sl, mid_shifted[2] + d * 0.5],
        part, rotation=rot(R), pivot=mid_shifted,
    ))


def _axis_seg(cubes, p0, p1, w, h, part, pad0=0.45, pad1=0.45, y_off=0.0):
    """Build a clean segment box aligned along axis p0 -> p1 (local +Z from p0 toward p1, +Y dorsal)."""
    vec = vsub(p1, p0)
    length = vlen(vec)
    if length < 0.1:
        return
    lz = unit(vec)
    # Keep +Y consistently pointing dorsally (upward) regardless of whether p1 is +Z or -Z!
    lx = unit(cross([0.0, 1.0, 0.0], lz))
    ly = unit(cross(lz, lx))
    if ly[1] < 0.0:
        lx = [-v for v in lx]
        ly = [-v for v in ly]
    R = from_axes(lx, ly, lz)
    mid = [
        (p0[k] + p1[k]) * 0.5 + lz[k] * ((pad1 - pad0) * 0.5) + ly[k] * y_off
        for k in range(3)
    ]
    sl = (length + pad0 + pad1) * 0.5
    cubes.append(rot_cube(
        [mid[0] - w * 0.5, mid[1] - h * 0.5, mid[2] - sl],
        [mid[0] + w * 0.5, mid[1] + h * 0.5, mid[2] + sl],
        part, rotation=rot(R), pivot=mid,
    ))


def _build_cheetah_paw(cx, z_ankle, is_front, s_side):
    """Compact, streamlined athletic cheetah paw flush on Y = 0.000 with blunt semi-retractable sprint cleats."""
    w = 1.78 if is_front else 1.68
    hw = w * 0.5
    paw_h = 1.48 if is_front else 1.42
    z_back = z_ankle + (0.74 if is_front else 0.70)
    z_front = z_ankle - (1.44 if is_front else 1.34)

    cubes = [
        # Ground-flush dark metacarpal/digital paw pad (exact Y = 0.000)
        _box(cx - hw * 0.80, cx + hw * 0.80, 0.00, 0.24, z_front + 0.18, z_back - 0.14, "paw_pad"),
        # Sleek oval paw body
        _box(cx - hw, cx + hw, 0.22, paw_h * 0.82, z_front + 0.14, z_back, "paw_cream"),
        # Smooth sloped instep bridge up into the wrist/ankle
        _box(cx - hw * 0.86, cx + hw * 0.86, paw_h * 0.62, paw_h + 0.30, z_front + 0.54, z_back + 0.06,
             "paw_cream", [20.0, 0.0, 0.0], [cx, paw_h * 0.86, z_ankle - 0.05]),
    ]

    # 4 compact tight sprinter toes + blunt dark cheetah traction cleats
    toe_specs = (
        (-0.68,  0.08, 0.26,  6.0),
        (-0.23, -0.14, 0.30,  2.0),
        ( 0.23, -0.14, 0.30, -2.0),
        ( 0.68,  0.08, 0.26, -6.0),
    )
    for frac, z_shift, thw, yaw in toe_specs:
        tx = cx + frac * (hw * 0.88)
        tz0 = z_front - 0.26 + z_shift
        tz1 = z_front + 0.38 + z_shift
        cubes.append(_box(
            tx - thw, tx + thw, 0.14, paw_h * 0.66, tz0, tz1,
            "paw_toe", [8.0, yaw, 0.0], [tx, paw_h * 0.40, (tz0 + tz1) * 0.5],
        ))
        cw = 0.13
        cubes.append(_box(
            tx - cw, tx + cw, 0.08, 0.44, tz0 - 0.26, tz0 + 0.08,
            "claw_cleat", [18.0, yaw, 0.0], [tx, 0.30, tz0],
        ))
    return cubes


def build_head_and_neck():
    """Build Compact Athletic 2-Bone Neck + Real-Cheetah Domed Heart-Shaped Head (v3!).

    Anatomical breakthroughs locked from real Acinonyx jubatus front & side references:
      - ~26% shorter, tighter athletic neck poised cleanly over the shoulders (zero giraffe stretch!)
      - High, softly domed golden cranium + heart-shaped cheeks tapering to a delicate shallow chin
      - Smooth aerodynamic forehead slope — NO heavy protruding lion brow shelf!
      - Higher-set, alert, serene golden-amber eyes w/ round big-cat pupils & crisp dark eyeliner
      - Compact housecat-short tapered muzzle (~1.35 px past eye plane): warm golden-buff sides,
        compact pale-cream lower whisker cushions, flush black nose w/ wide airflow nostrils
      - Graceful curved '( )' black tear marks sweeping from inner eye corners around the whisker
        pads cleanly into the black-edged outer mouth corners
      - Small, rounded aerodynamic ears tucked wider/lower onto the dome sides so crown rises between them
    """
    # ------------------------------------------------------------------
    # 1. COMPACT ATHLETIC 2-BONE ASCENDING NECK (~26% shorter than v2!)
    # ------------------------------------------------------------------
    p_n0 = [0.0, 13.10, -7.15]   # Root anchored smoothly inside upper chest
    p_n1 = [0.0, 15.05, -9.15]   # Compact mid-neck flex joint
    p_n2 = [0.0, 16.75, -10.95]  # Skull occiput junction poised tightly over shoulders!

    neck_base_cubes = []
    _axis_seg(neck_base_cubes, p_n0, p_n1, 4.30, 3.72, "coat_neck",    pad0=1.20, pad1=0.90, y_off=0.05)
    _axis_seg(neck_base_cubes, p_n0, p_n1, 3.28, 1.30, "coat_dorsal",  pad0=1.15, pad1=0.85, y_off=1.46)
    _axis_seg(neck_base_cubes, p_n0, p_n1, 1.98, 0.76, "neck_scruff",  pad0=0.82, pad1=0.72, y_off=1.92)
    _axis_seg(neck_base_cubes, p_n0, p_n1, 3.08, 1.06, "throat_cream", pad0=0.82, pad1=0.80, y_off=-1.14)

    neck_upper_cubes = []
    _axis_seg(neck_upper_cubes, p_n1, p_n2, 3.78, 3.26, "coat_neck",    pad0=0.90, pad1=0.95, y_off=0.05)
    _axis_seg(neck_upper_cubes, p_n1, p_n2, 2.80, 1.14, "coat_dorsal",  pad0=0.85, pad1=0.88, y_off=1.30)
    _axis_seg(neck_upper_cubes, p_n1, p_n2, 1.66, 0.68, "neck_scruff",  pad0=0.70, pad1=0.55, y_off=1.70)
    _axis_seg(neck_upper_cubes, p_n1, p_n2, 2.74, 1.10, "throat_cream", pad0=0.88, pad1=0.98, y_off=-1.24)

    # ------------------------------------------------------------------
    # 2. CLEAN AI-FAITHFUL MINECRAFT-VOXEL CHEETAH HEAD (v4 Sculpt!)
    #    Locked 1:1 to Image 1 Hero 3/4 + Image 2 Front/Side/Top views:
    #      - Crisp, sleek flat-topped feline skull (no busy multi-tier dome!)
    #      - Neat upright rounded-voxel ears flush on the upper outer corners
    #      - Sleek horizontal 2:1 glowing amber predator eyes tucked under crisp straight brow
    #      - Smooth gently-sloped ~1.95 px muzzle: golden bridge -> flush black trapezoid nose
    #        -> crisp creamy-white upper lip -> neatly recessed creamy-white chin
    #      - ONE razor-clean continuous flush black tear stripe from inner eye corner -> mouth corner
    # ------------------------------------------------------------------
    head_piv = [0.0, 16.75, -10.95]
    head_cubes = [
        # A. Crisp, clean rectangular-feline cranium (4.96 px wide x 3.47 px tall x 3.45 px deep)
        #    Clean flat Minecraft top plane (just ONE crisp top bevel — zero wedding-cake dome!)
        _box(-2.48, 2.48, 15.65, 19.12, -13.75, -10.30, "face_gold"),
        # Clean flat top cap (subtle 0.16 px crisp top bevel)
        _box(-2.18, 2.18, 19.10, 19.28, -13.68, -10.45, "crown_gold"),
        # Smooth occiput back plate joining upper neck cleanly
        _box(-2.06, 2.06, 15.88, 18.92, -10.48,  -9.88, "face_gold"),

        # B. Crisp Straight Forehead Brow Bar + Central Golden Nose Bridge (between horizontal amber eyes!)
        #    Overhangs the eye plane by ~0.34 px to cast that iconic fierce predator brow shadow!
        _box(-2.44, 2.44, 18.28, 19.10, -14.14, -13.54, "brow_gold"),
        # Central golden nose-bridge column between the eyes (clean ~1.76 px bridge!)
        _box(-0.88, 0.88, 17.34, 18.30, -14.12, -13.50, "face_bridge"),

        # C. Clean Front Cheeks flanking the protruding muzzle (straight vertical voxel planes!)
        _box(-2.44, -1.16, 15.72, 17.38, -14.02, -13.50, "face_cheek_front"),
        _box( 1.16,  2.44, 15.72, 17.38, -14.02, -13.50, "face_cheek_front"),

        # D. SLEEK 2-STEP TAPERED FELINE SNOUT (v5 Rethink — Exact AI Taper!)
        #    Step 1 (Base muzzle): 2.16 px wide, kept compact right between the flush tear stripes!
        #    Step 2 (Nose/lip tip): steps cleanly narrower to 1.68 px wide for a sleek feline point!
        # Smooth continuous sloped golden nose bridge flowing from lower-mid eye level -> black nose!
        _box(-0.82, 0.82, 16.92, 17.90, -15.52, -13.96, "muzzle_bridge", [15.5, 0.0, 0.0], [0.0, 17.82, -14.06]),
        # Step 1 base muzzle golden sides (compact, hugged tightly by tear marks — zero bulky box ahead of them!)
        _box(-1.08, 1.08, 16.34, 17.46, -14.84, -13.86, "face_gold"),
        # Step 2 tapered front muzzle golden core (narrower 1.68 px!)
        _box(-0.84, 0.84, 16.46, 17.12, -15.50, -14.66, "face_gold"),

        # E. TIGHT, TAPERED CREAMY-WHITE UPPER LIP / WHISKER PADS & CRISP DARK MOUTH SEAM
        #    Step 2 narrow front white upper lip (compact 0.50 px tall — zero thick blocky bumper!)
        _box(-0.86, 0.86, 15.98, 16.48, -15.58, -14.68, "muzzle_white"),
        # Step 1 side-back white lip taper meeting tear marks at outer mouth corners
        _box(-1.04, 1.04, 16.00, 16.36, -14.82, -13.92, "muzzle_white"),
        # Crisp dark horizontal mouth crease (tapered to match both steps!)
        _box(-0.82, 0.82, 15.88, 15.99, -15.52, -14.64, "mouth_lip"),
        _box(-1.00, 1.00, 15.89, 16.01, -14.80, -13.90, "mouth_lip"),

        # F. CRISP JET-BLACK TRAPEZOID NOSE PAD + CENTER PHILTRUM SPLIT + AIRFLOW NOSTRILS
        _box(-0.58, 0.58, 16.64, 16.96, -15.66, -15.34, "nose_black"),
        _box(-0.36, 0.36, 16.48, 16.68, -15.64, -15.38, "nose_black"),
        # Crisp dark center philtrum split down through white upper lip (signature AI detail!)
        _box(-0.13, 0.13, 15.99, 16.52, -15.66, -15.40, "nose_black"),

        # G. SEALED 3D NESTED MOUTH CAVITY & UPPER INCISORS (100% hidden when jaw closed!)
        _box(-0.54, 0.54, 16.01, 16.22, -14.96, -13.10, "mouth_palate"),
        _box(-0.50, 0.50, 15.66, 16.24, -13.30, -12.50, "mouth_throat"),
        _box(-0.30, 0.30, 15.84, 15.96, -14.98, -14.82, "tooth_ivory"),
    ]

    # Symmetric facial details: nostrils, RAZOR-CRISP tear marks hugging Step 1, sleek 2:1 amber eyes, canines
    brow_bones = []
    eye_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        # Subtle carved nostrils flanking nose septum
        head_cubes.append(_box(s * 0.16, s * 0.46, 16.50, 16.67, -15.61, -15.36, "nostril_pit"))

        # ONE RAZOR-CLEAN FLUSH TEAR STRIPE HUGGING THE TAPERED MUZZLE BORDER!
        # Drops cleanly from inner bottom corner of eye down the exact outer border of Step 1 -> mouth corner!
        head_cubes.append(_box(
            s * 0.90, s * 1.18, 15.86, 17.44, -14.48, -14.10, "tear_mark",
            [-12.0, 0.0, 0.0], [s * 1.04, 16.65, -14.29],
        ))

        # SLEEK HORIZONTAL 2:1 PREDATOR AMBER EYE (Exact match to AI Hero 3/4 + Front!)
        # Outer furry temple wall (keeps side view clean & fur-framed)
        head_cubes.append(_box(s * 2.12, s * 2.46, 17.34, 18.30, -14.05, -13.48, "face_gold"))
        # Crisp jet-black upper eyeliner bar directly beneath straight brow overhang
        head_cubes.append(_box(s * 0.89, s * 2.13, 18.14, 18.28, -14.09, -13.66, "eye_liner"))
        # Crisp dark lower eyeliner rim framing the sleek horizontal eye slit
        head_cubes.append(_box(s * 0.89, s * 2.13, 17.40, 17.52, -14.07, -13.68, "eye_liner"))
        # Sharp dark outer eyeliner corner accent (gives that fierce feline almond wing!)
        head_cubes.append(_box(s * 1.98, s * 2.14, 17.50, 18.16, -14.04, -13.70, "eye_liner"))
        # Deep orbital shadow + sleek horizontal glowing amber-gold iris (~1.10 x 0.64 px = ~1.8:1!)
        head_cubes.append(_box(s * 0.91, s * 2.00, 17.51, 18.15, -13.86, -13.56, "eye_socket"))
        head_cubes.append(_box(s * 0.93, s * 1.99, 17.52, 18.14, -14.01, -13.71, "eye_amber"))

        # Articulated crisp dark pupil + tiny upper-outer pinpoint moisture glint
        pupil_piv = [s * 1.44, 17.83, -14.00]
        eye_bones.append({
            "name": f"pupil_{tag}",
            "parent": "head",
            "pivot": pupil_piv,
            "cubes": [
                _box(s * 1.24, s * 1.62, 17.56, 18.10, -14.04, -13.92, "eye_pupil"),
                _box(s * 1.48, s * 1.66, 17.90, 18.08, -14.06, -13.96, "eye_glint"),
            ],
        })

        # Flush position-driven upper eyelid (hidden inside straight brow at rest; drops -0.64 px to blink!)
        lid_piv = [s * 1.46, 18.24, -14.00]
        eye_bones.append({
            "name": f"lid_{tag}",
            "parent": "head",
            "pivot": lid_piv,
            "cubes": [
                _box(s * 0.91, s * 2.11, 18.20, 18.58, -14.08, -13.86, "eye_lid"),
            ],
        })

        # Clean flush expressive brow bone (blends seamlessly with straight brow bar!)
        brow_piv = [s * 1.50, 18.56, -13.92]
        brow_bones.append({
            "name": f"brow_{tag}",
            "parent": "head",
            "pivot": brow_piv,
            "cubes": [
                _box(s * 0.90, s * 2.38, 18.30, 18.66, -14.16, -13.56, "brow_gold"),
            ],
        })

        # Sealed upper canines (hidden cleanly inside closed tapered white jaw)
        fx, fz = s * 0.48, -14.84
        head_cubes.append(_box(fx - 0.08, fx + 0.08, 15.62, 15.95, fz - 0.08, fz + 0.08, "tooth_ivory",
                               [-4.0, 0.0, s * 2.0], [fx, 15.92, fz]))
        head_cubes.append(_box(s * 0.50, s * 0.62, 15.76, 15.96, -14.58, -13.78, "tooth_ivory"))

    # ------------------------------------------------------------------
    # 3. DELICATE TAPERED CREAMY-WHITE CHIN & SEALED 3D LOWER JAW (v5 Taper!)
    #    Narrows cleanly to 1.36 px at chin tip — zero wide stacked white bar!
    # ------------------------------------------------------------------
    jaw_piv = [0.0, 15.84, -13.10]
    jaw_cubes = [
        # Narrow, delicate tapered chin tip tucked ~0.30 px behind front white upper lip!
        _box(-0.68, 0.68, 15.48, 15.90, -15.26, -14.06, "chin_white"),
        # Mid-jaw taper bridging smoothly back under the mouth corners
        _box(-0.96, 0.96, 15.44, 15.88, -14.42, -13.06, "chin_white"),
        # Smooth white throat connecting cleanly under cheeks into upper neck
        _box(-1.62, 1.62, 15.32, 15.82, -14.08, -10.80, "throat_cream"),
        # Sealed inner mouth floor & lower incisors
        _box(-0.52, 0.52, 15.68, 15.80, -14.84, -13.12, "mouth_floor"),
        _box(-0.28, 0.28, 15.76, 15.88, -14.88, -14.74, "tooth_ivory"),
    ]
    for s in (1, -1):
        lx, lz = s * 0.42, -14.76
        jaw_cubes.append(_box(lx - 0.07, lx + 0.07, 15.78, 16.06, lz - 0.07, lz + 0.07, "tooth_ivory",
                              [8.0, 0.0, s * -3.0], [lx, 15.84, lz]))

    tongue_piv = [0.0, 15.80, -13.38]
    tongue_cubes = [
        _box(-0.36, 0.36, 15.70, 15.85, -14.56, -13.32, "tongue_pink"),
        _box(-0.26, 0.26, 15.70, 15.82, -14.88, -14.44, "tongue_pink", [6.0, 0.0, 0.0], [0.0, 15.76, -14.50]),
    ]

    # ------------------------------------------------------------------
    # 4. NEAT UPRIGHT CORNER VOXEL EARS (Exact match to AI Hero 3/4 + Front + Side!)
    #    Perched cleanly on upper-outer skull corners — black outer/back rim + creamy-white inner!
    # ------------------------------------------------------------------
    ear_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        ep = [s * 1.98, 19.12, -11.75]
        ear_bones.append({
            "name": f"ear_{tag}",
            "parent": "head",
            "pivot": ep,
            "cubes": [
                # Crisp upright voxel ear back & dark rim (flush with outer skull edge X = +/-2.48!)
                _box(s * 1.46, s * 2.50, 19.04, 20.18, -12.16, -11.32, "ear_black"),
                # Clean warm creamy-white recessed inner ear facing forward!
                _box(s * 1.66, s * 2.30, 19.12, 19.98, -12.22, -11.84, "ear_inner"),
            ],
        })

    carry_bone = {"name": "carry", "parent": "head", "pivot": [0.0, 15.76, -15.05], "cubes": []}

    return [
        {"name": "neck_base",  "parent": "chest",      "pivot": p_n0,     "cubes": neck_base_cubes},
        {"name": "neck_upper", "parent": "neck_base",  "pivot": p_n1,     "cubes": neck_upper_cubes},
        {"name": "head",       "parent": "neck_upper", "pivot": head_piv, "cubes": head_cubes},
        *brow_bones,
        *eye_bones,
        *ear_bones,
        {"name": "jaw",        "parent": "head",       "pivot": jaw_piv,  "cubes": jaw_cubes},
        {"name": "tongue",     "parent": "jaw",        "pivot": tongue_piv, "cubes": tongue_cubes},
        carry_bone,
    ]


def build_bones():
    """Build the full 39-bone Stage 1 v2 African Cheetah model (zero hunchback, silky neck, spring-spine!)."""
    # ------------------------------------------------------------------
    # A. MULTI-SEGMENT ATHLETIC SPRING-SPINE TORSO
    #    Deep narrow greyhound chest -> continuous sweeping wasp-waist tuck -> smooth rounded croup!
    # ------------------------------------------------------------------
    waist_piv = [0.0, 13.55, 1.80]
    waist_cubes = [
        # Slender flexible lumbar spine core (deep overlap into chest & hips for gap-free hairpin flex!)
        _box(-2.46, 2.46, 11.46, 14.92, -2.95, 5.75, "coat_flank"),
        # Smooth gently arched dorsal loin ridge
        _box(-2.06, 2.06, 14.69, 15.49, -2.85, 5.65, "coat_dorsal"),
        _box(-1.38, 1.38, 15.27, 15.73, -2.65, 5.45, "coat_dorsal"),
        # High tucked-up greyhound wasp belly (clean smooth rise from deep chest to groin — zero triangular snag!)
        _box(-2.06, 2.06, 10.55, 11.75, -3.15, 1.35, "belly_cream", [12.0, 0.0, 0.0], [0.0, 11.20, -0.90]),
        _box(-1.88, 1.88, 11.15, 12.15,  0.95, 5.55, "belly_cream", [5.0,  0.0, 0.0], [0.0, 11.65,  3.25]),
    ]

    chest_piv = [0.0, 13.55, -2.20]
    chest_cubes = [
        # Deep, narrow athletic sprinter ribcage (huge lung volume, narrow sleek front = 6.12 px!)
        _box(-3.06, 3.06, 10.15, 14.97, -8.55, -1.75, "coat_chest"),
        # Deep keel sternum sweeping smoothly upward toward front brisket
        _box(-2.48, 2.48,  9.25, 10.65, -8.25, -2.55, "belly_cream", [-6.0, 0.0, 0.0], [0.0, 9.95, -5.40]),
        # Smooth upward transition bevel behind sternum (connects seamlessly to waist belly — zero hang-down corner!)
        _box(-2.36, 2.36,  9.85, 11.05, -4.10, -1.55, "belly_cream", [14.0, 0.0, 0.0], [0.0, 10.45, -2.80]),
        # Full rounded front chest prow & bright creamy brisket connecting cleanly into neck_base!
        _box(-2.68, 2.68, 10.10, 14.65, -9.45, -7.75, "coat_chest"),
        _box(-2.06, 2.06,  9.72, 13.92, -9.85, -8.35, "throat_cream", [-14.0, 0.0, 0.0], [0.0, 11.82, -9.10]),
        # Smooth sleek withers/shoulder top (NO boxy AI hunchback — just subtle athletic rounding!)
        _box(-2.52, 2.52, 14.74, 15.55, -8.65, -1.85, "coat_dorsal"),
        _box(-1.66, 1.66, 15.33, 15.86, -8.45, -2.00, "coat_dorsal", [-2.0, 0.0, 0.0], [0.0, 15.59, -5.22]),
    ]
    # Tightly hugged athletic feline shoulder muscles (sleek contour, zero blocky stick-out!)
    for s in (1, -1):
        chest_cubes.append(_box(
            s * 2.52, s * 3.16, 11.55, 14.85, -8.15, -5.45, "coat_shoulder",
            [-8.0, 0.0, s * 2.0], [s * 2.84, 13.20, -6.80],
        ))

    hips_piv = [0.0, 13.65, 5.10]
    hips_cubes = [
        # Muscular sprint pelvis / hindquarters (smoothly rounding down into tail — ZERO spiky hip peak!)
        _box(-2.82, 2.82, 11.35, 14.96, 4.45, 10.65, "coat_hips"),
        # Smooth rounded croup top sloping gently downward toward tail root
        _box(-2.36, 2.36, 14.68, 15.46, 4.55, 9.65, "coat_dorsal", [-4.0, 0.0, 0.0], [0.0, 15.08, 7.10]),
        _box(-1.58, 1.58, 15.18, 15.66, 4.65, 8.95, "coat_dorsal", [-5.0, 0.0, 0.0], [0.0, 15.42, 6.80]),
        # Smoothly tapered rear rump / ischium curve down to tail base
        _box(-2.22, 2.22, 11.95, 14.78, 9.75, 12.25, "coat_hips", [-20.0, 0.0, 0.0], [0.0, 13.45, 11.00]),
        _box(-1.54, 1.54, 13.95, 15.05, 8.85, 11.95, "coat_dorsal", [-24.0, 0.0, 0.0], [0.0, 14.52, 10.40]),
        # Clean tucked rear groin belly
        _box(-1.82, 1.82, 11.15, 11.85, 4.75, 8.95, "belly_cream", [-4.0, 0.0, 0.0], [0.0, 11.50, 6.85]),
    ]

    # ------------------------------------------------------------------
    # B. HEAVY 6-BONE COUNTERBALANCE RUDDER TAIL (Bold, weighted cheetah silhouette!)
    # ------------------------------------------------------------------
    tail_pts = [
        [0.0, 13.85, 11.85],  # tail_1 root at rounded croup
        [0.0, 11.55, 14.85],  # tail_2
        [0.0,  8.65, 17.55],  # tail_3
        [0.0,  6.05, 20.35],  # tail_4 (black/cream banding begins)
        [0.0,  4.35, 23.35],  # tail_5 (thickened vertical rudder blade)
        [0.0,  3.85, 26.45],  # tail_6 (gentle upward swoop)
        [0.0,  4.55, 29.35],  # tail_6 tip (bright white tip!)
    ]
    tail_dims = [
        (2.22, 2.24, "tail_gold"),
        (2.04, 2.10, "tail_gold"),
        (1.94, 2.04, "tail_gold"),
        (1.88, 2.02, "tail_ring_dark"),
        (1.84, 2.04, "tail_ring_light"),
        (1.74, 1.94, "tail_tip_white"),
    ]
    tail_bones = []
    for i in range(6):
        t_cubes = []
        w, h, part = tail_dims[i]
        p0, p1 = tail_pts[i], tail_pts[i + 1]
        if i == 3:
            mid = [(p0[k] + p1[k]) * 0.5 for k in range(3)]
            _axis_seg(t_cubes, p0, mid, w, h, "tail_ring_dark",  pad0=0.50, pad1=0.20)
            _axis_seg(t_cubes, mid, p1, w * 0.98, h * 0.99, "tail_ring_light", pad0=0.18, pad1=0.48)
        elif i == 4:
            mid = [(p0[k] + p1[k]) * 0.5 for k in range(3)]
            _axis_seg(t_cubes, p0, mid, w, h, "tail_ring_dark",  pad0=0.48, pad1=0.20)
            _axis_seg(t_cubes, mid, p1, w * 0.98, h * 0.99, "tail_ring_light", pad0=0.18, pad1=0.48)
        elif i == 5:
            mid = [p0[k] + (p1[k] - p0[k]) * 0.36 for k in range(3)]
            _axis_seg(t_cubes, p0, mid, w * 1.02, h * 1.02, "tail_ring_dark", pad0=0.46, pad1=0.18)
            _axis_seg(t_cubes, mid, p1, w * 0.96, h * 0.96, "tail_tip_white", pad0=0.16, pad1=0.22)
        else:
            _axis_seg(t_cubes, p0, p1, w, h, part, pad0=0.50, pad1=0.50)
        tail_bones.append({
            "name": f"tail_{i + 1}",
            "parent": "hips" if i == 0 else f"tail_{i}",
            "pivot": p0,
            "cubes": t_cubes,
        })

    # ------------------------------------------------------------------
    # C. LONG ATHLETIC SPRINTER FORELIMBS (Poised forward stance, balanced taper!)
    # ------------------------------------------------------------------
    leg_bones = []
    for s, tag in ((1, "fl"), (-1, "fr")):
        cx = s * 2.26
        sh_piv  = [cx, 13.10, -7.25]
        elb_piv = [cx - s * 0.04, 8.65, -6.10]
        wr_piv  = [cx - s * 0.08, 1.56, -6.92]

        u_cubes = []
        _limb_seg(u_cubes, sh_piv, elb_piv, 2.12, 2.68, "leg_upper", pad0=0.78, pad1=0.58)
        _limb_seg(u_cubes, sh_piv, elb_piv, 1.80, 2.02, "coat_shoulder", pad0=0.44, pad1=0.26, x_off=s * 0.18, z_off=0.26)

        l_cubes = []
        mid_f = [(elb_piv[k] + wr_piv[k]) * 0.5 for k in range(3)]
        _limb_seg(l_cubes, elb_piv, mid_f, 1.82, 2.04, "leg_lower", pad0=0.60, pad1=0.38)
        _limb_seg(l_cubes, mid_f,   wr_piv, 1.54, 1.66, "leg_cream", pad0=0.36, pad1=0.46)

        p_cubes = _build_cheetah_paw(wr_piv[0], wr_piv[2], is_front=True, s_side=s)

        leg_bones.extend([
            {"name": f"leg_{tag}_1",   "parent": "chest",        "pivot": sh_piv,  "cubes": u_cubes},
            {"name": f"leg_{tag}_2",   "parent": f"leg_{tag}_1", "pivot": elb_piv, "cubes": l_cubes},
            {"name": f"leg_{tag}_paw", "parent": f"leg_{tag}_2", "pivot": wr_piv,  "cubes": p_cubes},
        ])

    # ------------------------------------------------------------------
    # D. SPRING-LOADED DIGITIGRADE HIND LEGS (4-joint S-curve!)
    # ------------------------------------------------------------------
    for s, tag in ((1, "bl"), (-1, "br")):
        cx = s * 2.24
        hip_piv  = [cx, 13.05, 8.35]
        knee_piv = [cx - s * 0.04, 8.55, 6.75]
        hock_piv = [cx - s * 0.06, 5.05, 10.15]
        ank_piv  = [cx - s * 0.08, 1.48, 9.65]

        t_cubes = []
        _limb_seg(t_cubes, hip_piv, knee_piv, 2.34, 3.55, "leg_upper", pad0=0.84, pad1=0.60)
        _limb_seg(t_cubes, hip_piv, knee_piv, 1.98, 2.60, "coat_hips", pad0=0.56, pad1=0.32, x_off=s * 0.20, z_off=0.45)

        g_cubes = []
        _limb_seg(g_cubes, knee_piv, hock_piv, 1.82, 2.16, "leg_lower", pad0=0.60, pad1=0.54)
        _limb_seg(g_cubes, knee_piv, hock_piv, 1.40, 1.46, "leg_lower", pad0=0.22, pad1=0.46, z_off=0.42)

        m_cubes = []
        _limb_seg(m_cubes, hock_piv, ank_piv, 1.50, 1.62, "leg_cream", pad0=0.50, pad1=0.46)

        p_cubes = _build_cheetah_paw(ank_piv[0], ank_piv[2], is_front=False, s_side=s)

        leg_bones.extend([
            {"name": f"leg_{tag}_1",   "parent": "hips",         "pivot": hip_piv,  "cubes": t_cubes},
            {"name": f"leg_{tag}_2",   "parent": f"leg_{tag}_1", "pivot": knee_piv, "cubes": g_cubes},
            {"name": f"leg_{tag}_3",   "parent": f"leg_{tag}_2", "pivot": hock_piv, "cubes": m_cubes},
            {"name": f"leg_{tag}_paw", "parent": f"leg_{tag}_3", "pivot": ank_piv,  "cubes": p_cubes},
        ])

    return [
        {"name": "root",  "pivot": [0.0, 0.0, 0.0],    "cubes": []},
        {"name": "body",  "parent": "root",  "pivot": [0.0, 12.80, 0.50], "cubes": []},
        {"name": "waist", "parent": "body",  "pivot": waist_piv,          "cubes": waist_cubes},
        {"name": "chest", "parent": "waist", "pivot": chest_piv,          "cubes": chest_cubes},
        {"name": "hips",  "parent": "waist", "pivot": hips_piv,           "cubes": hips_cubes},
        *build_head_and_neck(),
        *tail_bones,
        *leg_bones,
    ]


STAGE1_PALETTES = {
    "clay_guides": {
        "coat_chest": "#D9CBB8", "coat_shoulder": "#D2C3AE", "coat_flank": "#D6C8B4",
        "coat_dorsal": "#CBBBA5", "coat_hips": "#D4C5B0", "coat_neck": "#DCCFBC",
        "neck_scruff": "#C6B49D", "belly_cream": "#EAE0D0", "throat_cream": "#EFE6D7",
        "face_gold": "#DDD0BD", "face_cheek": "#D8CAB6", "face_cheek_front": "#DDD0BD",
        "face_bridge": "#E1D5C3", "crown_gold": "#D4C5B0", "brow_gold": "#C9B79E",
        "muzzle_bridge": "#D9CBB8", "muzzle_white": "#F4EFE6", "chin_white": "#F1EBE1",
        "mouth_lip": "#3A312B", "nose_black": "#221E1C", "nostril_pit": "#120F0E",
        "tear_mark": "#221D1A", "ear_black": "#312A26", "ear_inner": "#EFE7DA",
        "eye_socket": "#2A221C", "eye_liner": "#1D1714", "eye_amber": "#E8A225",
        "eye_pupil": "#14100D", "eye_glint": "#FFF8E8", "eye_lid": "#CBBBA5",
        "mouth_palate": "#B96E68", "mouth_throat": "#6D3534", "mouth_floor": "#B56A64",
        "tongue_pink": "#D98182", "tooth_ivory": "#F5EFE2",
        "leg_upper": "#D5C6B2", "leg_lower": "#DCCFBC", "leg_cream": "#E7DDD0",
        "paw_cream": "#EBE2D5", "paw_toe": "#E3D9CA", "paw_pad": "#423934", "claw_cleat": "#2C2623",
        "tail_gold": "#D6C7B2", "tail_ring_dark": "#4B413A", "tail_ring_light": "#EDE5D8", "tail_tip_white": "#F7F3EC",
    },
    "blockout_coat": {
        "coat_chest": "#E0A44B", "coat_shoulder": "#DB9C42", "coat_flank": "#E3AA52",
        "coat_dorsal": "#D2923A", "coat_hips": "#DF9F46", "coat_neck": "#E5AE58",
        "neck_scruff": "#C98934", "belly_cream": "#F3E5CA", "throat_cream": "#F6EBDA",
        "face_gold": "#E6AE56", "face_cheek": "#E2A64D", "face_cheek_front": "#E7B15B",
        "face_bridge": "#E9B662", "crown_gold": "#DB9D43", "brow_gold": "#D29138",
        "muzzle_bridge": "#E5AE57", "muzzle_white": "#F7EFE2", "chin_white": "#F5ECDD",
        "mouth_lip": "#261E19", "nose_black": "#1B1715", "nostril_pit": "#0E0B0A",
        "tear_mark": "#1B1613", "ear_black": "#221C18", "ear_inner": "#F4E9D6",
        "eye_socket": "#211912", "eye_liner": "#17120E", "eye_amber": "#F2A81E",
        "eye_pupil": "#120E0B", "eye_glint": "#FFFBF0", "eye_lid": "#D99C44",
        "mouth_palate": "#BD645E", "mouth_throat": "#6B2E2E", "mouth_floor": "#B8605A",
        "tongue_pink": "#E07D80", "tooth_ivory": "#F7F2E6",
        "leg_upper": "#E0A34A", "leg_lower": "#E7B360", "leg_cream": "#F0DFC1",
        "paw_cream": "#F3E7D2", "paw_toe": "#EFE0C6", "paw_pad": "#2D2520", "claw_cleat": "#231D19",
        "tail_gold": "#E1A54C", "tail_ring_dark": "#231C18", "tail_ring_light": "#F2E6D2", "tail_tip_white": "#FAF6EE",
    },
}


def compute_bounds(bones):
    mn = [1e9, 1e9, 1e9]
    mx = [-1e9, -1e9, -1e9]
    n_cubes = 0
    for b in bones:
        for c in b.get("cubes", []):
            n_cubes += 1
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            corners = [
                [ox + dx, oy + dy, oz + dz]
                for dx in (0.0, sx) for dy in (0.0, sy) for dz in (0.0, sz)
            ]
            rot_deg = c.get("rotation")
            if rot_deg:
                px, py, pz = c.get("pivot", [0.0, 0.0, 0.0])
                rx, ry, rz = [math.radians(-rot_deg[0]), math.radians(rot_deg[1]), math.radians(-rot_deg[2])]
                cx, sx_ = math.cos(rx), math.sin(rx)
                cy, sy_ = math.cos(ry), math.sin(ry)
                cz, sz_ = math.cos(rz), math.sin(rz)
                rot_corners = []
                for x, y, z in corners:
                    x, y, z = x - px, y - py, z - pz
                    # Exact GeckoLib ZYX: Rx first, then Ry, then Rz
                    y, z = y * cx - z * sx_, y * sx_ + z * cx
                    x, z = x * cy + z * sy_, -x * sy_ + z * cy
                    x, y = x * cz - y * sz_, x * sz_ + y * cz
                    rot_corners.append([x + px, y + py, z + pz])
                corners = rot_corners
            for pt in corners:
                for k in range(3):
                    mn[k] = min(mn[k], pt[k])
                    mx[k] = max(mx[k], pt[k])
    return n_cubes, mn, mx


def verify_stage1():
    bones = build_bones()
    n_cubes, mn, mx = compute_bounds(bones)
    clashes = face_clashes(bones)
    length_px = mx[2] - mn[2]
    height_px = mx[1] - mn[1]
    width_px  = mx[0] - mn[0]
    print(f"African Cheetah Stage 1 v2 Check:")
    print(f"  Bones:   {len(bones)}")
    print(f"  Cubes:   {n_cubes} / 400 budget")
    print(f"  Bounds:  X=[{mn[0]:.2f}, {mx[0]:.2f}] ({width_px:.2f} px = {width_px/16:.3f} b)")
    print(f"           Y=[{mn[1]:.3f}, {mx[1]:.2f}] ({height_px:.2f} px = {height_px/16:.3f} b)")
    print(f"           Z=[{mn[2]:.2f}, {mx[2]:.2f}] ({length_px:.2f} px = {length_px/16:.3f} b)")
    print(f"  Clashes: {len(clashes)}")
    if clashes:
        for cl in clashes[:12]:
            print("   CLASH:", cl)
    return bones, n_cubes, mn, mx, clashes


def export_viewer_json(out_path):
    bones, n_cubes, mn, mx, clashes = verify_stage1()
    payload = {
        "name": "African Cheetah (Stage 1 — Plain 3D Shape)",
        "scale": MODEL_SCALE,
        "cube_count": n_cubes,
        "bone_count": len(bones),
        "clashes": len(clashes),
        "bounds_px": {"min": mn, "max": mx},
        "palettes": STAGE1_PALETTES,
        "bones": bones,
    }
    Path(out_path).write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    print(f"  Wrote viewer JSON -> {out_path} ({Path(out_path).stat().st_size:,} bytes)")


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "viewer_json":
        out = sys.argv[2] if len(sys.argv) > 2 else str(ROOT / "references" / "workshop" / "cheetah" / "stage1_data.json")
        Path(out).parent.mkdir(parents=True, exist_ok=True)
        export_viewer_json(out)
    else:
        verify_stage1()
