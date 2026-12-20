"""African Savanna Vulture (Lappet-Faced / Savanna Scavenger) — Stage 1 Plain 3D Shape.

Built for antcolonies:vulture (savanna / Bleached Deadwood Flats, 'flier' family):
  - Completes the Deadwood Flats savanna food-web trio: Spotted Hyena -> Oryx -> Vulture!
  - Working model grid at MODEL_SCALE = 0.625 in-game (25.6 model px = 1.0 real block):
      * Perched standing height: ~1.10 blocks (~28.2 px) — sits just below Spotted Hyena's 1.14b shoulders
      * Perched folded width:    ~0.62 blocks (~15.8 px, W/H ~ 0.56 matching reference 0.55–0.58)
      * Perched length (beak-tail): ~1.18 blocks (~30.2 px, L/H ~ 1.07 matching reference 1.07)
      * Soaring wingspan:        ~3.02 blocks (~77.4 px tip-to-tip w/ 6 separated blocky primary fingers)
  - Flock-friendly Dual-Wing architecture (~165–185 cubes total across BOTH folded & spread wings):
      * Chunky layered stair-stepped folded wing capes (wing_fold_left/right + wing_fold_tip_left/right)
      * Broad plank-shaped spread soaring/threaten wings (wing_upper -> wing_fore -> wing_hand -> wing_tips + alula)
      * Articulated ruff bone (flares/puffs in threaten!), 2-bone bare pink S-neck, boxy skull + heavy
        two-tone hooked beak + sealed hinged jaw, chunky blocky tail fan, and stout ash-grey 3+1 feet
        grounded at exact minY = 0.000 with 0 face clashes.

Usage:
    python tools/vulture_models.py check
    python tools/vulture_models.py dump_json <out.json>
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, hash3, paint_faces, png, geo, write_assets,
    face_clashes, euler, mat_mul, mat_vec, vadd, vsub,
)

# --- Scale & Workshop Sliders ----------------------------------------------------------------------------------------
MODEL_SCALE = 0.625       # 25.6 model px = 1.0 real Minecraft block (px = 0.0390625 blocks)
BODY_PITCH = 40.0         # Classic hunched vulture diagonal stance (deg; 0 = horizontal soaring flight)
CHEST_HW = 5.15           # Core torso half-width (px) -> W/H = ~0.56 matching ref 0.551-0.576!
WING_SPAN_SCALE = 1.00    # Multiplier on spread soaring wingspan (1.00 -> ~77.4 px = ~3.02 blocks)
RUFF_FLARE = 1.00         # Multiplier on shaggy cream neck collar flare
BEAK_LEN = 5.75           # Heavy straight-backed cleaver & hooked raptor beak length (px)
TAIL_SPREAD = 0.12        # 0.0 = tight perched tail, 1.0 = wide soaring thermal rudder
JAW_OPEN = 0.0            # Preview-only lower mandible opening (deg)

WORKSHOP_LOOK = "lappet"  # Stage 4 Paint: "lappet" (Crimson Lappet-Faced), "bleached" (Arid Ochre), "griffon" (Smoky White-Backed), "plain", "clay"
TEXELS = 2.0              # Crisp 2 texels/px -> clean 256x256 opaque RGB pixel-art atlas!
COAT_LOOKS = ("lappet", "bleached", "griffon")

WORKSHOP_SHAPE = [
    ("BODY_PITCH",      "Perched torso hunch (deg)",   32.0, 48.0, 1.0),
    ("CHEST_HW",        "Torso half-width (px)",        4.4,  6.4, 0.2),
    ("WING_SPAN_SCALE", "Soaring wingspan scale",      0.85, 1.15, 0.02),
    ("RUFF_FLARE",      "Cream ruff collar flare",     0.80, 1.25, 0.05),
    ("BEAK_LEN",        "Hooked beak length (px)",      4.6,  6.6, 0.2),
    ("TAIL_SPREAD",     "Tail fan spread",             0.00, 1.00, 0.05),
    ("JAW_OPEN",        "Preview beak open (deg)",      0.0, 36.0, 2.0),
]

WORKSHOP_PARTS = {
    "head":         ["head", "jaw", "lid_left", "lid_right"],
    "neck":         ["neck_1", "neck_2", "ruff"],
    "body":         ["body"],
    "folded wings": ["wing_fold_left", "wing_fold_tip_left", "wing_fold_right", "wing_fold_tip_right"],
    "spread wings": ["wing_upper_left", "wing_fore_left", "wing_hand_left", "wing_tips_left", "alula_left",
                     "wing_upper_right", "wing_fore_right", "wing_hand_right", "wing_tips_right", "alula_right"],
    "tail":         ["tail_base", "tail_c", "tail_left", "tail_right"],
    "legs":         ["leg_upper_left", "leg_tarsus_left", "leg_foot_left",
                     "leg_upper_right", "leg_tarsus_right", "leg_foot_right"],
}

# --- Clean Stage 1 Plain & Clay Palettes (color-blocked straight from the reference image!) --------------------------
PLAIN_PALETTE = {
    "skin_head":       (168, 72, 68),    # Sun-weathered crimson-terracotta skull
    "skin_crown":      (132, 58, 54),    # Rugged flat crown with sparse dark down
    "skin_neck":       (158, 68, 66),    # Muscular bare wrinkled crimson neck
    "skin_dark":       (118, 44, 48),    # Deep oxblood brow overhang & side lappets
    "beak_ivory":      (154, 146, 120),  # Heavy weathered olive-horn cleaver bill
    "beak_cere":       (116, 98, 94),    # Fleshy slate-taupe cere
    "beak_tip":        (42, 40, 42),     # Sharp charcoal raptor meat-hook
    "mouth_inner":     (138, 62, 72),    # Deep crimson inner mouth
    "tongue":          (184, 96, 108),   # Pink tongue
    "eye":             (22, 20, 24),     # Crisp charcoal-black Minecraft eye
    "eyelid":          (186, 98, 118),   # Bare pink eyelid
    "ruff":            (226, 208, 176),  # Shaggy creamy-ivory collar ruff
    "ruff_shadow":     (198, 178, 146),  # Deeper cream ruff under-tufts
    "body_dark":       (74, 52, 38),     # Deep espresso-brown hunched body & chest
    "body_mid":        (94, 68, 48),     # Warm dark-umber mantle & belly
    "wing_shoulder":   (82, 58, 42),     # Hunched shoulder coverts
    "wing_covert":     (102, 74, 50),    # Layered blocky mid-wing coverts
    "wing_covert_hi":  (124, 92, 62),    # Sunlit warm umber shingle step highlights
    "wing_flight":     (68, 49, 36),     # Dark chocolate secondaries & primaries
    "wing_tip":        (46, 36, 30),     # Deep charcoal-brown outer primary fingers
    "wing_pale_tip":   (186, 172, 152),  # Signature pale cream-ash outer folded tips
    "tail_dark":       (62, 46, 36),     # Blocky dark-brown wedge tail feathers
    "tail_tip":        (48, 36, 30),     # Darker tail tips
    "thigh":           (76, 54, 40),     # Dark brown feathered drumsticks
    "tarsus":          (134, 128, 122),  # Stout stone-grey vulture legs & toes
    "foot_pad":        (114, 108, 102),  # Slightly darker toe knuckles
    "claw":            (44, 42, 44),     # Dark blocky curved scavenging claws
}

CLAY_PALETTE = {
    k: ((26, 24, 28) if k == "eye" else (188, 182, 174))
    for k in PLAIN_PALETTE
}


def _side_box(cubes, s, x_in, x_out, y0, y1, z0, z1, part, rot_deg=None, piv=None):
    """Symmetric mirrored box helper on side s (+1 left / -1 right). Keeps exact 0-clash separation."""
    xa, xb = sorted((s * x_in, s * x_out))
    lo = [xa, y0, z0]
    hi = [xb, y1, z1]
    if rot_deg is not None and any(abs(r) > 1e-5 for r in rot_deg):
        p = piv if piv is not None else [(lo[0] + hi[0]) * 0.5, (lo[1] + hi[1]) * 0.5, (lo[2] + hi[2]) * 0.5]
        cubes.append(rot_cube(lo, hi, part, rotation=rot_deg, pivot=p))
    else:
        cubes.append(cube(lo, hi, part))


def _build_folded_wing(s, side, by, bz, hw):
    """Chunky stair-stepped Minecraft blocky folded wing cape (matching Front, Side, Back & 3/4 views!).

    Authored in horizontal body-local space (+X left, +Y dorsal back, -Z front chest, +Z rear tail).
    When body tilts up by BODY_PITCH (~41 deg), the folded wing hugs the flanks smoothly and sweeps
    diagonally down-back with bold overlapping rectangular feather shingles and pale cream outer tips,
    clearing the ground cleanly at y ~ 2.0 px (7-8% of height, matching reference Side view!).
    """
    p_fold = [round(s * (hw * 0.92), 3), round(by + 1.1, 3), round(bz - 3.2, 3)]
    cubes = []

    # 1. Hunched blocky shoulder / carpal armor (gives the broad proud hunched vulture shoulders!)
    _side_box(cubes, s, hw * 0.68, hw * 1.38, by - 2.4, by + 4.3, bz - 6.2, bz - 0.9, "wing_shoulder",
              rot_deg=[4.0, s * -4.0, s * -5.0])
    # Upper dorsal shoulder cap bridging cleanly onto the hunched back (stays s*X >= 1.18 -> 0 midline clash)
    _side_box(cubes, s, 1.18, hw * 1.14, by + 2.6, by + 5.4, bz - 5.6, bz + 0.5, "wing_shoulder",
              rot_deg=[3.0, s * -2.0, s * -12.0])
    # Lower front carpal curve tucking cleanly toward breast side
    _side_box(cubes, s, hw * 0.74, hw * 1.26, by - 4.1, by - 1.4, bz - 5.1, bz - 0.2, "wing_shoulder",
              rot_deg=[6.0, s * -5.0, s * 8.0])

    # 2. Tier-1 Upper Covert Blocky Shingles (3 bold stair-stepped rectangular blocks along upper wing!)
    _side_box(cubes, s, hw * 0.92, hw * 1.46, by + 1.0, by + 4.3, bz - 3.2, bz + 1.5, "wing_covert_hi",
              rot_deg=[-3.0, s * 4.0, s * -5.0])
    _side_box(cubes, s, hw * 0.96, hw * 1.44, by - 2.1, by + 1.3, bz - 2.0, bz + 2.6, "wing_covert",
              rot_deg=[-3.0, s * 5.0, s * 2.0])
    _side_box(cubes, s, 1.22, hw * 1.04, by + 2.2, by + 5.1, bz - 0.5, bz + 4.4, "wing_covert",
              rot_deg=[-5.0, s * 5.0, s * -11.0])

    # 3. Tier-2 Mid / Greater Covert Blocky Shingles (staggered stepped shingles curving down-back!)
    _side_box(cubes, s, hw * 0.86, hw * 1.40, by + 0.1, by + 3.5, bz + 1.1, bz + 5.6, "wing_covert_hi",
              rot_deg=[-6.0, s * 7.0, s * -5.0])
    _side_box(cubes, s, hw * 0.88, hw * 1.38, by - 2.8, by + 0.4, bz + 1.8, bz + 6.4, "wing_covert",
              rot_deg=[-6.0, s * 8.0, s * 3.0])
    _side_box(cubes, s, 0.62 * hw, hw * 1.18, by - 4.2, by - 1.8, bz - 0.6, bz + 4.8, "wing_flight",
              rot_deg=[-4.0, s * 6.0, s * 9.0])

    # 4. Tier-3 Dark Secondaries & Scapular Mantle Overlap (tapers inward cleanly in Back view!)
    _side_box(cubes, s, 1.26, hw * 1.00, by + 0.8, by + 3.9, bz + 3.8, bz + 8.8, "wing_flight",
              rot_deg=[-8.0, s * 9.0, s * -8.0])
    _side_box(cubes, s, hw * 0.64, hw * 1.24, by - 2.4, by + 1.4, bz + 5.4, bz + 10.2, "wing_flight",
              rot_deg=[-8.0, s * 10.0, s * 2.0])
    # Stepped outer secondary feather shingle (gives that crisp jagged Minecraft feather silhouette!)
    _side_box(cubes, s, hw * 0.72, hw * 1.18, by - 3.8, by - 1.2, bz + 4.4, bz + 9.2, "wing_covert_hi",
              rot_deg=[-7.0, s * 9.0, s * 7.0])

    # 5. Articulated Folded Primary Tips (wing_fold_tip_left/right) sweeping cleanly to y ~ 2.0 px!
    p_tip = [round(s * (hw * 0.82), 3), round(by - 0.4, 3), round(bz + 8.4, 3)]
    tip_cubes = []
    # Upper dark folded primary blade
    _side_box(tip_cubes, s, 1.32, hw * 0.92, by - 0.5, by + 2.3, bz + 7.8, bz + 12.6, "wing_tip",
              rot_deg=[-9.0, s * 11.0, s * -6.0])
    # Mid stepped primary feather blade
    _side_box(tip_cubes, s, hw * 0.56, hw * 1.04, by - 2.3, by + 0.2, bz + 8.6, bz + 13.4, "wing_flight",
              rot_deg=[-8.0, s * 11.0, s * 2.0])
    # Lower-outer pale-tipped primary feather block (the iconic light-cream outer tips in Side & 3/4!)
    _side_box(tip_cubes, s, hw * 0.60, hw * 1.00, by - 3.3, by - 1.2, bz + 9.4, bz + 14.0, "wing_pale_tip",
              rot_deg=[-8.0, s * 10.0, s * 5.0])
    # Longest sharp charcoal primary tip feather
    _side_box(tip_cubes, s, 1.50, hw * 0.74, by - 1.7, by + 0.5, bz + 11.6, bz + 14.9, "wing_tip",
              rot_deg=[-10.0, s * 12.0, s * -2.0])

    return [
        {"name": f"wing_fold_{side}", "parent": "body", "pivot": p_fold, "cubes": cubes},
        {"name": f"wing_fold_tip_{side}", "parent": f"wing_fold_{side}", "pivot": p_tip, "cubes": tip_cubes},
    ]


def _build_spread_wing(s, side, by, bz, hw, span_scale):
    """Broad plank-shaped blocky vulture soaring & threaten wing (~77.4 px / ~3.02 blocks total wingspan!).

    4 articulated segments per wing:
      wing_upper -> wing_fore -> wing_hand (+ alula) -> wing_tips (6 separated blocky "finger" primaries!)
    Authored extending cleanly along +X (left) / -X (right) in body-local space.
    """
    sc = span_scale
    x0 = hw * 0.88                      # Shoulder attach (~4.75 px)
    x1 = x0 + 9.6 * sc                  # Elbow (~14.35 px)
    x2 = x1 + 10.6 * sc                 # Wrist (~24.95 px)
    x3 = x2 + 6.4 * sc                  # Hand knuckle (~31.35 px)
    wy = by + 2.6                       # High hunched vulture wing root!
    wz = bz - 3.2                       # Leading edge reference Z

    # --- 1. Upper Arm (Shoulder -> Elbow): deep broad thermal plank wing w/ seamless inner tertial curtain! ---
    u_piv = [round(s * x0, 3), round(wy, 3), round(wz, 3)]
    u_cubes = []
    # Thick leading-edge muscular spar (tucks deeply inside shoulder!)
    _side_box(u_cubes, s, x0 - 2.2, x1 + 0.8, wy - 1.3, wy + 1.3, wz - 1.9, wz + 1.8, "wing_shoulder")
    # Layered stepped upper covert armor slab (extends inward to x = 2.0 so shoulder never gaps on sweep!)
    _side_box(u_cubes, s, 2.0, x1 + 0.7, wy - 0.4, wy + 1.45, wz + 0.8, wz + 5.8, "wing_covert_hi",
              rot_deg=[-4.0, 0.0, 0.0])
    # Inner tertial / scapular bridge curtain (deep in X & Y so even peak forward Threaten lunge NEVER gaps!)
    _side_box(u_cubes, s, 1.3, x0 + 2.6, wy - 2.05, wy + 0.28, wz + 1.8, wz + 11.1, "wing_flight",
              rot_deg=[-5.0, s * 10.0, 0.0])
    # Broad inner secondary flight feathers (3 bold blocky feathers overlapping cleanly across shoulder-to-elbow!)
    for i in range(3):
        fx0 = (x0 - 0.8) + i * ((x1 - x0 + 1.0) / 3.0)
        fx1 = fx0 + ((x1 - x0 + 1.0) / 3.0) + 0.45
        y_off = -0.18 * (i % 2)
        _side_box(u_cubes, s, fx0, fx1, wy - 0.75 + y_off, wy + 0.35 + y_off, wz + 4.4, wz + 10.6 + i * 0.3,
                  "wing_flight", rot_deg=[-5.0, 0.0, 0.0])
    # Pale trailing edge step accent extending seamlessly across inner tertials & secondaries
    _side_box(u_cubes, s, 1.5, x1 + 0.4, wy - 0.90, wy - 0.08, wz + 9.8, wz + 11.4, "wing_pale_tip",
              rot_deg=[-5.0, 0.0, 0.0])

    # --- 2. Forearm (Elbow -> Wrist): broad blocky mid-wing coverts + overlapping secondaries (0 elbow gap!) ---
    f_piv = [round(s * x1, 3), round(wy, 3), round(wz + 0.2, 3)]
    f_cubes = []
    # Leading-edge forearm spar (sweeps very slightly forward-outward like a soaring vulture!)
    _side_box(f_cubes, s, x1 - 1.2, x2 + 0.6, wy - 1.05, wy + 1.15, wz - 1.7, wz + 1.6, "wing_shoulder",
              rot_deg=[0.0, s * -3.0, 0.0])
    # Layered mid-wing covert band (2 stepped rows extending inward past elbow pivot for zero gap!)
    _side_box(f_cubes, s, x1 - 1.6, x2 + 0.4, wy - 0.38, wy + 1.22, wz + 0.7, wz + 5.4, "wing_covert_hi",
              rot_deg=[-3.0, s * -2.0, 0.0])
    _side_box(f_cubes, s, x1 - 1.8, x2 + 0.2, wy - 0.64, wy + 0.52, wz + 4.2, wz + 7.8, "wing_covert",
              rot_deg=[-4.0, s * -2.0, 0.0])
    # 4 staggered blocky outer secondary feathers (innermost overlaps -2.4 px past elbow so flapping never splits!)
    for i in range(4):
        fx0 = (x1 - 2.4) if i == 0 else (x1 + i * ((x2 - x1) / 4.0) - 0.35)
        fx1 = x1 + (i + 1) * ((x2 - x1) / 4.0) + 0.38
        y_off = -0.16 * (i % 2) - 0.06
        z_end = wz + 11.1 - i * 0.25
        _side_box(f_cubes, s, fx0, fx1, wy - 0.65 + y_off, wy + 0.30 + y_off, wz + 6.0, z_end,
                  "wing_flight", rot_deg=[-4.0, s * -2.0, 0.0])

    # --- 3. Hand / Wrist (Wrist -> Knuckle) + Alula thumb tuft (overlaps wrist cleanly -> 0 gap!) ---
    h_piv = [round(s * x2, 3), round(wy, 3), round(wz + 0.1, 3)]
    h_cubes = []
    _side_box(h_cubes, s, x2 - 1.0, x3 + 0.4, wy - 0.85, wy + 0.95, wz - 1.5, wz + 1.6, "wing_covert",
              rot_deg=[0.0, s * 2.0, 0.0])
    _side_box(h_cubes, s, x2 - 1.6, x3 + 0.3, wy - 0.58, wy + 0.62, wz + 1.0, wz + 6.0, "wing_flight",
              rot_deg=[-2.0, s * 3.0, 0.0])
    # Inner primary base fan bridging wrist to tips (extends -2.0 px across wrist seam!)
    _side_box(h_cubes, s, x2 - 2.0, x3 + 0.1, wy - 0.66, wy + 0.22, wz + 4.8, wz + 9.8, "wing_tip",
              rot_deg=[-3.0, s * 4.0, 0.0])

    # Alula thumb feather tuft at leading wrist bend
    al_piv = [round(s * (x2 + 0.4), 3), round(wy + 0.3, 3), round(wz - 1.4, 3)]
    al_cubes = []
    _side_box(al_cubes, s, x2 + 0.2, x2 + 4.4 * sc, wy - 0.20, wy + 0.60, wz - 2.3, wz - 1.0, "wing_tip",
              rot_deg=[0.0, s * -14.0, s * 4.0])

    # --- 4. Wingtips: 6 BOLD SEPARATED BLOCKY "FINGER" PRIMARY FEATHERS (signature vulture thermal sky silhouette!) ---
    t_piv = [round(s * (x3 - 0.4), 3), round(wy + 0.05, 3), round(wz + 0.8, 3)]
    t_cubes = []
    # Distinct sky gaps between blocky finger feathers (matches Fly (Glide) & Threaten silhouettes!)
    # (length, z_offset_from_wz, yaw_deg, up_curl_deg, thickness_y, width_z, part)
    fingers = [
        (7.8 * sc, -1.0, -22.0, -14.0, 0.70, 1.05, "wing_tip"),       # Leading outer finger P10 (upturned!)
        (9.2 * sc,  0.8, -10.0, -11.0, 0.72, 1.10, "wing_tip"),       # Longest finger P9
        (9.1 * sc,  2.6,   2.0,  -8.0, 0.72, 1.10, "wing_tip"),       # P8
        (8.4 * sc,  4.4,  14.0,  -6.0, 0.70, 1.08, "wing_tip"),       # P7
        (7.2 * sc,  6.1,  26.0,  -4.0, 0.68, 1.05, "wing_flight"),    # P6
        (5.8 * sc,  7.7,  38.0,  -2.0, 0.66, 1.05, "wing_pale_tip"),  # Inner trailing pale primary accent P5
    ]
    for fi, (flen, zoff, fyaw, fup, fth, fw, fpart) in enumerate(fingers):
        y_stagger = 0.12 * (fi % 2)
        f_piv_loc = [s * (x3 - 0.3), wy + y_stagger, wz + zoff]
        _side_box(
            t_cubes, s, x3 - 0.5, x3 - 0.5 + flen,
            wy - fth * 0.5 + y_stagger, wy + fth * 0.5 + y_stagger,
            wz + zoff - fw * 0.5, wz + zoff + fw * 0.5,
            fpart, rot_deg=[0.0, s * fyaw, s * fup], piv=f_piv_loc,
        )

    return [
        {"name": f"wing_upper_{side}", "parent": "body", "pivot": u_piv, "cubes": u_cubes},
        {"name": f"wing_fore_{side}",  "parent": f"wing_upper_{side}", "pivot": f_piv, "cubes": f_cubes},
        {"name": f"wing_hand_{side}",  "parent": f"wing_fore_{side}",  "pivot": h_piv, "cubes": h_cubes},
        {"name": f"alula_{side}",      "parent": f"wing_hand_{side}",  "pivot": al_piv, "cubes": al_cubes},
        {"name": f"wing_tips_{side}",  "parent": f"wing_hand_{side}",  "pivot": t_piv, "cubes": t_cubes},
    ]


def build_bones(spread_wings=False, pose="perched"):
    """Construct the Stage 1 Savanna Vulture skeleton & plain 3D blocky shape.

    pose:
      - 'perched': natural hunched savanna boulder stance (folded wings visible, spread wings scaled 0)
      - 'glide':   level soaring flight (body horizontal, legs tucked back, spread wings scaled 1)
      - 'threaten': dramatic wings-wide carcass standoff (upright hunched body, puffed ruff, wide spread wings!)
    Note: exported game geo ALWAYS writes rest pose with all cubes at full scale (scale toggling happens in clips).
    When building for the interactive viewer preview, pose adjustments are applied cleanly in JS or via pose dict.
    """
    bp = BODY_PITCH
    hw = CHEST_HW
    rf = RUFF_FLARE
    bl = BEAK_LEN

    bones = []
    bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # --- 1. HUNCHED BLOCKY TORSO (authored horizontal in local space, pitched up by -BODY_PITCH at rest) ---
    by = 13.4
    bz = 0.6
    body_cubes = [
        # Core heavy dark-brown chest & upper torso block
        cube([-hw, by - 4.2, bz - 6.0], [hw, by + 4.1, bz + 2.8], "body_dark"),
        # Proud rounded-blocky lower breast keel (gives deep solid chest in Front & Side views)
        cube([-(hw - 0.8), by - 5.3, bz - 4.9], [hw - 0.8, by - 3.6, bz + 2.1], "body_dark"),
        # Hunched upper dorsal shoulder mantle block (classic vulture shoulder hump behind the ruff!)
        rot_cube([-(hw - 0.5), by + 2.6, bz - 5.2], [hw - 0.5, by + 5.1, bz + 2.4], "body_mid",
                 rotation=[-6.0, 0.0, 0.0], pivot=[0.0, by + 3.8, bz - 1.8]),
        # Tapered mid-waist / lower back block
        cube([-(hw - 0.7), by - 3.6, bz + 2.2], [hw - 0.7, by + 3.4, bz + 7.2], "body_mid"),
        # Belly taper under hips
        cube([-(hw - 1.5), by - 4.6, bz + 1.6], [hw - 1.5, by - 3.1, bz + 6.2], "body_dark"),
        # Compact tapered rump block feeding into the tail
        cube([-(hw - 1.6), by - 2.6, bz + 6.7], [hw - 1.6, by + 2.4, bz + 10.2], "body_mid"),
        # Lower chest front bridge tucked cleanly behind the cream ruff bib
        cube([-(hw - 1.2), by - 3.3, bz - 7.4], [hw - 1.2, by + 2.5, bz - 5.4], "body_dark"),
    ]
    bones.append({
        "name": "body", "parent": "root", "pivot": [0.0, by, bz],
        "rotation": [round(-bp, 3), 0.0, 0.0], "cubes": body_cubes,
    })

    # --- 2. SHAGGY CREAMY-IVORY NECK RUFF (jagged radiating collar tufts framing the bare pink throat!) ---
    rp = [0.0, round(by + 1.05, 3), round(bz - 6.0, 3)]
    ruff_cubes = [
        # Inner cream collar base tucked around lower neck (rich full collar backing behind jagged prongs!)
        cube([-3.45 * rf, rp[1] - 2.4, rp[2] - 2.0], [3.45 * rf, rp[1] + 2.35, rp[2] + 2.1], "ruff_shadow"),
        # High shaggy dorsal collar crown behind the bare pink neck (clearly wraps high in Back & Side views!)
        rot_cube([-2.8 * rf, rp[1] + 1.5, rp[2] - 0.1], [2.8 * rf, rp[1] + 4.4, rp[2] + 2.7], "ruff",
                 rotation=[-28.0, 0.0, 0.0], pivot=[0.0, rp[1] + 2.1, rp[2] + 1.0]),
        rot_cube([-1.6 * rf, rp[1] + 2.8, rp[2] + 0.8], [1.6 * rf, rp[1] + 5.6, rp[2] + 3.1], "ruff",
                 rotation=[-36.0, 0.0, 0.0], pivot=[0.0, rp[1] + 3.1, rp[2] + 1.8]),
        # Center lower V-bib jagged cream prong (below bare pink throat notch!)
        rot_cube([-1.15 * rf, rp[1] - 6.2, rp[2] - 2.3], [1.15 * rf, rp[1] - 2.8, rp[2] - 0.3], "ruff",
                 rotation=[22.0, 0.0, 0.0], pivot=[0.0, rp[1] - 3.4, rp[2] - 1.4]),
    ]
    # Jagged outward-flaring feather spikes around the collar (4 sharp stepped tufts per side!)
    for s in (1, -1):
        # Upper-back flaring collar plume (high shaggy shoulder spike in Side, Back & 3/4!)
        _side_box(ruff_cubes, s, 1.5 * rf, 4.4 * rf, rp[1] + 1.4, rp[1] + 4.5, rp[2] - 0.5, rp[2] + 2.5, "ruff",
                  rot_deg=[-22.0, s * -18.0, s * -32.0])
        # Upper-side outward spike
        _side_box(ruff_cubes, s, 2.2 * rf, 5.2 * rf, rp[1] - 0.1, rp[1] + 2.5, rp[2] - 1.6, rp[2] + 1.3, "ruff",
                  rot_deg=[-8.0, s * -22.0, s * -24.0])
        # Mid-side pointed downward-flaring tuft
        _side_box(ruff_cubes, s, 2.1 * rf, 4.9 * rf, rp[1] - 2.9, rp[1] - 0.2, rp[2] - 2.2, rp[2] + 0.6, "ruff",
                  rot_deg=[10.0, s * -20.0, s * -12.0])
        # Front-chest V-collar framing prong (leaves bare pink lower throat peeking cleanly in the center V!)
        _side_box(ruff_cubes, s, 1.15 * rf, 3.25 * rf, rp[1] - 5.1, rp[1] - 1.7, rp[2] - 2.6, rp[2] - 0.2, "ruff",
                  rot_deg=[18.0, s * -14.0, s * 16.0])
    bones.append({
        "name": "ruff", "parent": "body", "pivot": rp,
        "rotation": [round(bp * 0.24, 3), 0.0, 0.0], "cubes": ruff_cubes,
    })

    # --- 3. MUSCULAR HUNCHED VULTURE NECK + SCULPTED FLESHY SIDE LAPPETS (zero flamingo tube!) ---
    n1_p = [0.0, round(by + 1.35, 3), round(bz - 5.9, 3)]
    n1_cubes = [
        # Stout hunched lower bare neck emerging powerfully from the high shaggy cream ruff
        cube([-1.92, n1_p[1] - 1.72, n1_p[2] - 4.9], [1.92, n1_p[1] + 1.68, n1_p[2] + 1.25], "skin_neck"),
        # Wrinkled bare lower throat fold peeking into the V-opening of the ruff
        cube([-1.48, n1_p[1] - 2.18, n1_p[2] - 4.1], [1.48, n1_p[1] - 1.40, n1_p[2] + 0.55], "skin_dark"),
    ]
    bones.append({
        "name": "neck_1", "parent": "body", "pivot": n1_p,
        "rotation": [round(-34.0, 3), 0.0, 0.0], "cubes": n1_cubes,
    })

    n2_p = [0.0, round(n1_p[1] + 0.10, 3), round(n1_p[2] - 4.4, 3)]
    n2_cubes = [
        # Thick upper bare neck curving strongly forward into the heavy skull
        cube([-1.84, n2_p[1] - 1.55, n2_p[2] - 2.9], [1.84, n2_p[1] + 1.55, n2_p[2] + 1.15], "skin_neck"),
        # Rugged muscular nape ridge behind the skull base
        cube([-1.55, n2_p[1] + 1.25, n2_p[2] - 2.3], [1.55, n2_p[1] + 2.05, n2_p[2] + 0.55], "skin_head"),
    ]
    # Iconic fleshy side neck folds ("lappets") — breaks smooth cylinder into unmistakable Lappet-Faced Vulture!
    for s in (1, -1):
        _side_box(n2_cubes, s, 1.68, 2.42, n2_p[1] - 2.05, n2_p[1] + 0.72, n2_p[2] - 2.45, n2_p[2] + 0.35, "skin_dark",
                  rot_deg=[8.0, s * -12.0, s * -14.0])
    bones.append({
        "name": "neck_2", "parent": "neck_1", "pivot": n2_p,
        "rotation": [round(52.0, 3), 0.0, 0.0], "cubes": n2_cubes,
    })

    # --- 4. LOW, LONG FLAT-TOPPED RAPTOR SKULL, ANGRY OVERHANGING BROW & HEAVY CLEAVER BEAK ---
    hp = [0.0, round(n2_p[1] + 0.22, 3), round(n2_p[2] - 2.45, 3)]
    head_rot_x = round(bp - (-34.0 + 52.0), 3)  # Exact counter-pitch -> level 0 deg head (+22.0 deg)!

    b_base_z = hp[2] - 3.88
    b_cere_len = bl * 0.22   # Deep prominent fleshy cere hosting slit vulture nostril (~1.27 px)
    b_mid_len  = bl * 0.45   # Muscular, deep butcher-cleaver upper bridge (~2.59 px)
    b_arch_z   = b_base_z - b_cere_len - b_mid_len

    head_cubes = [
        # Long, low, flat-topped predatory cranium (4.70 wide x 3.36 tall x 6.00 long — ZERO cute square dome!)
        cube([-2.35, hp[1] - 1.58, hp[2] - 3.95], [2.35, hp[1] + 1.78, hp[2] + 2.05], "skin_head"),
        # Flat rugged crown plateau (sparse dark down stubble; stays sleek & low!)
        cube([-1.88, hp[1] + 1.56, hp[2] - 3.35], [1.88, hp[1] + 2.16, hp[2] + 1.45], "skin_crown"),
        # Heavy angular malar cheek / jawbone shelf beneath the eyes
        cube([-2.14, hp[1] - 2.02, hp[2] - 3.25], [2.14, hp[1] - 1.36, hp[2] + 1.25], "skin_dark"),
        # Recessed dark crimson inner upper palate & throat (strictly inset inside cere/jaw -> 0 clash!)
        cube([-0.94, hp[1] - 0.98, b_arch_z + 0.45],
             [0.94, hp[1] - 0.15, b_base_z - 0.22], "mouth_inner"),

        # --- HEAVY STRAIGHT-BACKED CLEAVER VULTURE BEAK (zero flamingo bend or 50/50 split!) ---
        # 1. Deep fleshy cere collar flush against the wrinkled face
        cube([-1.56, hp[1] - 1.05, b_base_z - b_cere_len],
             [1.56, hp[1] + 1.55, b_base_z + 0.30], "beak_cere"),
        # 2. Deep, flat-sided muscular cleaver bridge projecting strongly forward!
        rot_cube([-1.36, hp[1] - 1.06, b_arch_z],
                 [1.36, hp[1] + 1.54, b_base_z - b_cere_len + 0.30], "beak_ivory",
                 rotation=[3.5, 0.0, 0.0], pivot=[0.0, hp[1] + 0.55, b_base_z - b_cere_len]),
        # 3. Tapered forward upper culmen arch feeding cleanly into the predatory hook
        rot_cube([-1.18, hp[1] - 0.22, b_arch_z - 1.50],
                 [1.18, hp[1] + 1.44, b_arch_z + 0.44], "beak_ivory",
                 rotation=[28.0, 0.0, 0.0], pivot=[0.0, hp[1] + 1.42, b_arch_z + 0.05]),
        # 4. Crisp forward raptor hook prow (narrower & strictly at the very front!)
        rot_cube([-1.02, hp[1] - 1.12, b_arch_z - 1.62],
                 [1.02, hp[1] + 0.48, b_arch_z + 0.14], "beak_tip",
                 rotation=[10.0, 0.0, 0.0], pivot=[0.0, hp[1] + 0.44, b_arch_z + 0.02]),
        # 5a. Sharp vertical meat-hook core (sleek, pointed raptor hook!)
        cube([-0.80, hp[1] - 2.52, b_arch_z - 1.24],
             [0.80, hp[1] - 0.96, b_arch_z - 0.44], "beak_tip"),
        # 5b. Slanted front-prow wedge (21 deg -> razor-tapered predatory hook silhouette!)
        rot_cube([-0.78, hp[1] - 2.52, b_arch_z - 1.24],
                 [ 0.78, hp[1] - 0.92, b_arch_z - 0.68], "beak_tip",
                 rotation=[21.0, 0.0, 0.0], pivot=[0.0, hp[1] - 2.52, b_arch_z - 1.24]),
    ]

    # Deep-set intense dark raptor eyes + BOLD OVERHANGING SCOWLING BROW RIDGES + fleshy ear/cheek folds!
    for s in (1, -1):
        # Slightly smaller, sharper eye set right underneath the fierce overhanging supraorbital brow
        _side_box(head_cubes, s, 2.26, 2.44, hp[1] + 0.24, hp[1] + 1.12, hp[2] - 3.02, hp[2] - 1.94, "eye")
        # Bold overhanging scowling supraorbital brow shelf casting real 3D shadow over the eye!
        _side_box(head_cubes, s, 1.88, 2.74, hp[1] + 1.08, hp[1] + 1.84, hp[2] - 3.55, hp[2] - 1.05, "skin_dark",
                  rot_deg=[10.0, s * -6.0, s * -10.0])
        # Subtle fleshy cheek wattle ridge flanking the lower jaw hinge
        _side_box(head_cubes, s, 2.02, 2.58, hp[1] - 1.82, hp[1] - 0.22, hp[2] - 1.65, hp[2] + 0.65, "skin_dark",
                  rot_deg=[-6.0, s * -8.0, s * -10.0])

    bones.append({
        "name": "head", "parent": "neck_2", "pivot": hp,
        "rotation": [head_rot_x, 0.0, 0.0], "cubes": head_cubes,
    })

    # Blinking Eyelid Bones (nested cleanly right beneath the heavy brow overhang!)
    for s, side in ((1, "left"), (-1, "right")):
        lp = [round(s * 2.38, 3), round(hp[1] + 1.14, 3), round(hp[2] - 2.48, 3)]
        lc = []
        _side_box(lc, s, 2.27, 2.49, hp[1] + 1.02, hp[1] + 1.18, hp[2] - 3.04, hp[2] - 1.92, "eyelid")
        bones.append({"name": f"lid_{side}", "parent": "head", "pivot": lp, "cubes": lc})

    # Articulated Lower Jaw + Hidden Pink Tongue (100% sealed cleanly beneath straight cleaver bridge, 0 face clash!)
    jp = [0.0, round(hp[1] - 1.08, 3), round(b_base_z + 0.06, 3)]
    jaw_cubes = [
        # Deep fleshy lower cere base
        cube([-1.34, jp[1] - 0.62, b_base_z - b_cere_len - 0.04],
             [1.34, jp[1] + 0.22, jp[2] + 0.14], "beak_cere"),
        # Deep lower mandible body flush beneath upper cleaver bridge
        cube([-1.20, jp[1] - 0.56, b_arch_z + 0.12],
             [1.20, jp[1] + 0.24, b_base_z - b_cere_len + 0.06], "beak_ivory"),
        # Charcoal lower tip tucked cleanly into the notch behind the sharp upper meat-hook
        cube([-0.86, jp[1] - 0.48, b_arch_z - 0.96],
             [0.86, jp[1] + 0.18, b_arch_z + 0.10], "beak_tip"),
        # Nested pink tongue (strictly inside mouth cavity at rest!)
        cube([-0.62, jp[1] + 0.04, b_arch_z + 0.35],
             [0.62, jp[1] + 0.42, jp[2] - 0.18], "tongue"),
    ]
    bones.append({
        "name": "jaw", "parent": "head", "pivot": jp,
        "rotation": [round(-JAW_OPEN, 3), 0.0, 0.0], "cubes": jaw_cubes,
    })

    # --- 5. DUAL-WING ARCHITECTURE (Chunky Folded Capes + Broad Plank Spread Wings) ---
    for s, side in ((1, "left"), (-1, "right")):
        bones.extend(_build_folded_wing(s, side, by, bz, hw))
        bones.extend(_build_spread_wing(s, side, by, bz, hw, WING_SPAN_SCALE))

    # --- 6. BLOCKY LAYERED WEDGE TAIL FAN (short, broad vulture thermal rudder clearing ground cleanly!) ---
    tb_p = [0.0, round(by - 0.35, 3), round(bz + 9.4, 3)]
    tb_cubes = [
        # Upper & under blocky tail covert housing
        cube([-3.1, tb_p[1] - 1.6, tb_p[2] - 1.1], [3.1, tb_p[1] + 1.75, tb_p[2] + 2.2], "body_dark"),
        cube([-2.3, tb_p[1] - 1.2, tb_p[2] + 1.5], [2.3, tb_p[1] + 1.30, tb_p[2] + 3.6], "tail_dark"),
    ]
    bones.append({"name": "tail_base", "parent": "body", "pivot": tb_p, "rotation": [8.0, 0.0, 0.0], "cubes": tb_cubes})

    tf_p = [0.0, round(tb_p[1] - 0.10, 3), round(tb_p[2] + 1.8, 3)]
    # Center blocky tail feathers (z_lo strictly != tail_base z_lo -> 0 clash!)
    tc_cubes = [
        cube([-1.62, tf_p[1] - 0.68, tf_p[2] - 0.18], [1.62, tf_p[1] + 0.64, tf_p[2] + 5.6], "tail_dark"),
        cube([-1.32, tf_p[1] - 0.56, tf_p[2] + 4.4], [1.32, tf_p[1] + 0.50, tf_p[2] + 6.7], "tail_tip"),
    ]
    bones.append({"name": "tail_c", "parent": "tail_base", "pivot": tf_p, "cubes": tc_cubes})

    # Left & Right fanning blocky tail feathers (tucked compactly in Back view, fan wide in flight!)
    fan_yaw = round(5.0 + TAIL_SPREAD * 24.0, 3)
    for s, side in ((1, "left"), (-1, "right")):
        ts_p = [round(s * 1.35, 3), round(tf_p[1] - 0.14, 3), round(tf_p[2] + 0.2, 3)]
        ts_cubes = []
        _side_box(ts_cubes, s, 0.72, 2.68, tf_p[1] - 0.72, tf_p[1] + 0.42, tf_p[2] - 0.1, tf_p[2] + 5.4, "tail_dark",
                  rot_deg=[0.0, s * 3.0, 0.0])
        _side_box(ts_cubes, s, 1.50, 3.25, tf_p[1] - 0.82, tf_p[1] + 0.24, tf_p[2] + 0.5, tf_p[2] + 4.8, "tail_tip",
                  rot_deg=[0.0, s * 7.0, 0.0])
        bones.append({
            "name": f"tail_{side}", "parent": "tail_base", "pivot": ts_p,
            "rotation": [0.0, round(s * fan_yaw, 3), 0.0], "cubes": ts_cubes,
        })

    # --- 7. FEATHERED THIGHS, STOUT STONE-GREY TARSI & SPLAYED 3+1 BLOCKY SCAVENGING FEET ---
    # Parented to 'root' so feet stay rock-solid at EXACT minY = 0.000 with 0 face clashes!
    for s, side in ((1, "left"), (-1, "right")):
        lx = s * 2.45
        hip = [round(lx, 3), 10.6, 0.1]
        knee = [round(lx, 3), 6.2, 0.9]
        ankle = [round(lx, 3), 1.40, -0.45]

        # Chunky dark-brown feathered upper drumstick thigh
        u_cubes = [
            cube([lx - 1.55, 5.6, -1.75], [lx + 1.55, 11.8, 2.05], "thigh"),
            cube([lx - 1.22, 4.7, -1.15], [lx + 1.22, 6.4, 1.70], "thigh"),
        ]
        bones.append({"name": f"leg_upper_{side}", "parent": "root", "pivot": hip, "cubes": u_cubes})

        # Stout ash-grey bare lower shin / tarsus angled forward from knee (z=0.9) down to ankle (z=-0.45)!
        t_cubes = [
            rot_cube([lx - 0.98, knee[1] - 5.05, knee[2] - 0.98],
                     [lx + 0.98, knee[1] + 0.65, knee[2] + 0.98], "tarsus",
                     rotation=[-16.0, 0.0, 0.0], pivot=knee),
            # Chunky stone-grey ankle hub (strictly inset from foot pad Z -> 0 face clash!)
            cube([ankle[0] - 1.04, ankle[1] - 0.56, ankle[2] - 1.02],
                 [ankle[0] + 1.04, ankle[1] + 0.80, ankle[2] + 1.02], "foot_pad"),
        ]
        bones.append({"name": f"leg_tarsus_{side}", "parent": f"leg_upper_{side}", "pivot": knee, "cubes": t_cubes})

        # Splayed 3-forward + 1-rear chunky blocky scavenging foot — EXACT minY = 0.000 & 0 clashes!
        # Non-overlapping Z segments at y = 0.000 so down faces never overlap!
        az = ankle[2]
        f_cubes = [
            # Sole heel pad resting flush on y = 0.000
            cube([ankle[0] - 1.08, 0.0, az - 1.08], [ankle[0] + 1.08, 1.12, az + 1.08], "tarsus"),
            # Center forward toe (starts right in front of heel pad -> 0 overlap!)
            cube([ankle[0] - 0.52, 0.0, az - 4.05], [ankle[0] + 0.52, 1.04, az - 1.10], "tarsus"),
            cube([ankle[0] - 0.42, 0.0, az - 5.05], [ankle[0] + 0.42, 0.86, az - 4.07], "claw"),
            # Rear hallux balancing toe (starts right behind heel pad -> 0 overlap!)
            cube([ankle[0] - 0.46, 0.0, az + 1.10], [ankle[0] + 0.46, 0.96, az + 3.05], "tarsus"),
            cube([ankle[0] - 0.36, 0.0, az + 3.07], [ankle[0] + 0.36, 0.74, az + 3.92], "claw"),
        ]
        # Inner & outer splayed forward toes (distinct Y-rotated groups -> 0 coplanar clash & grounded cleanly!)
        for toe_yaw, toe_len, claw_len in ((-26.0, 2.85, 0.95), (26.0, 2.75, 0.95)):
            t_piv = [ankle[0], 0.5, az - 0.85]
            f_cubes.append(rot_cube(
                [ankle[0] - 0.46, 0.0, az - 0.85 - toe_len],
                [ankle[0] + 0.46, 0.96, az - 0.85],
                "tarsus", rotation=[0.0, s * toe_yaw, 0.0], pivot=t_piv,
            ))
            f_cubes.append(rot_cube(
                [ankle[0] - 0.36, 0.0, az - 0.85 - toe_len - claw_len],
                [ankle[0] + 0.36, 0.76, az - 0.85 - toe_len - 0.02],
                "claw", rotation=[0.0, s * toe_yaw, 0.0], pivot=t_piv,
            ))

        bones.append({"name": f"leg_foot_{side}", "parent": f"leg_tarsus_{side}", "pivot": ankle, "cubes": f_cubes})

    return bones


# --- World-Space Forward Kinematics Evaluator (for exact verification & proportion math!) ----------------------------
def eval_world_bounds(bones, include_spread=False, include_folded=True):
    """Evaluate exact transformed world-space AABB of all visible cubes in the rest pose."""
    by_name = {b["name"]: b for b in bones}
    world_M = {}
    world_P = {}

    def get_xform(name):
        if name in world_M:
            return world_M[name], world_P[name]
        b = by_name[name]
        p = b["pivot"]
        r = b.get("rotation", [0.0, 0.0, 0.0])
        R_loc = euler(r)
        if b.get("parent"):
            PM, PP = get_xform(b["parent"])
            par_piv = by_name[b["parent"]]["pivot"]
            rel = vsub(p, par_piv)
            wp = vadd(PP, mat_vec(PM, rel))
            wm = mat_mul(PM, R_loc)
        else:
            wp = list(p)
            wm = R_loc
        world_M[name] = wm
        world_P[name] = wp
        return wm, wp

    xs, ys, zs = [], [], []
    per_part_y = {}
    cube_count = 0
    for b in bones:
        bn = b["name"]
        is_spread = any(bn.startswith(k) for k in ("wing_upper_", "wing_fore_", "wing_hand_", "wing_tips_", "alula_"))
        is_folded = bn.startswith("wing_fold_")
        if is_spread and not include_spread:
            continue
        if is_folded and not include_folded:
            continue
        wm, wp = get_xform(bn)
        bpiv = b["pivot"]
        for c in b.get("cubes", []):
            cube_count += 1
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            crot = c.get("rotation")
            cpiv = c.get("pivot", [ox + sx * 0.5, oy + sy * 0.5, oz + sz * 0.5])
            cM = euler(crot) if (crot and any(abs(v) > 1e-6 for v in crot)) else None
            for dx in (0.0, sx):
                for dy in (0.0, sy):
                    for dz in (0.0, sz):
                        pt = [ox + dx, oy + dy, oz + dz]
                        if cM is not None:
                            pt = vadd(cpiv, mat_vec(cM, vsub(pt, cpiv)))
                        # Local to bone pivot -> world
                        wpt = vadd(wp, mat_vec(wm, vsub(pt, bpiv)))
                        xs.append(wpt[0])
                        ys.append(wpt[1])
                        zs.append(wpt[2])
                        per_part_y.setdefault(bn, []).append(wpt[1])
    return {
        "cubes": cube_count,
        "x": (min(xs), max(xs)),
        "y": (min(ys), max(ys)),
        "z": (min(zs), max(zs)),
        "W": max(xs) - min(xs),
        "H": max(ys) - min(ys),
        "L": max(zs) - min(zs),
        "part_y": {k: (round(min(v), 2), round(max(v), 2)) for k, v in per_part_y.items()},
    }


# --- Stage 4 Crisp Minecraft Pixel-Art Painter (3 Real African Vulture Coats: Crimson Lappet, Arid Ochre, Smoky White-Backed!) ---
COAT_PALETTES = {
    # Coat 1: True African Lappet-Faced Vulture (~45% — sunburnt terracotta-crimson boss w/ weathered horn cleaver beak!)
    "lappet": {
        "skin_hi":      (204, 102,  96),  # Sun-baked leathery terracotta-crimson crown highlight (zero bubblegum pink!)
        "skin_base":    (166,  70,  68),  # Deep weathered crimson-red bare vulture skin
        "skin_dark":    (118,  44,  48),  # Deep oxblood-crimson brow overhang, lappets & neck folds
        "skin_pale":    (188, 124, 108),  # Dry sun-parched dusty terracotta neck mottling
        "crown_stubble":( 68,  48,  42),  # Sparse bristly dark-brown crown down on flat skull top
        "beak_cere":    (116,  98,  94),  # Fleshy slate-taupe cere blending into crimson face
        "beak_ivory":   (154, 146, 120),  # Massive weathered olive-horn cleaver bill (kills flamingo white/black split!)
        "beak_ivory_d": (112, 104,  86),  # Deeper slate-horn underside & forward gradient
        "beak_tip":     ( 42,  40,  42),  # Sharp charcoal raptor meat-hook
        "beak_tip_hi":  ( 84,  78,  68),  # Weathered horn-bronze hook prow ridge
        "ruff_hi":      (242, 230, 200),  # Sunlit shaggy cream ruff tips
        "ruff_base":    (218, 200, 166),  # Creamy-ivory neck ruff
        "ruff_dark":    (166, 144, 114),  # Deep ruff feather shadow crevices
        "ruff_root":    (114,  90,  66),  # Collar root blending into espresso shoulders
        "body_dark":    ( 64,  44,  31),  # Deep espresso-brown hunched body & chest
        "body_mid":     ( 86,  61,  42),  # Rich dark-umber mantle
        "body_hi":      (112,  80,  55),  # Warm sunlit brown breast feather tips
        "wing_dark":    ( 60,  42,  30),  # Deep shoulder & covert base
        "wing_mid":     ( 92,  66,  45),  # Mid warm-chocolate wing coverts
        "wing_edge":    (138, 104,  72),  # Crisp warm-tan scalloped shingle edge!
        "flight_dark":  ( 50,  38,  30),  # Dark espresso flight feathers
        "flight_mid":   ( 74,  56,  44),  # Warm slate-brown flight vanes
        "tip_dark":     ( 36,  29,  26),  # Charcoal primary fingers
        "pale_tip":     (204, 190, 166),  # Iconic pale buff-ivory folded primary tips
        "pale_tip_d":   (156, 140, 118),  # Shaded buff-ash primary transition
        "tarsus_hi":    (160, 152, 144),  # Sunlit stone-grey leg scales
        "tarsus_base":  (132, 126, 120),  # Ash-grey vulture legs & toes
        "tarsus_scute": ( 92,  86,  82),  # Crisp dark horizontal leg scute grooves
        "claw":         ( 42,  40,  42),  # Glossy charcoal scavenging claws
    },
    # Coat 2: Arid Ochre Lappet Morph (~25% — sun-faded dusty coral-ochre Deadwood Flats morph!)
    "bleached": {
        "skin_hi":      (212, 150, 132),  # Sun-bleached dusty ochre-coral highlight
        "skin_base":    (174, 110,  98),  # Weathered sandstone-rose bare skin
        "skin_dark":    (124,  74,  68),  # Sunburnt russet-brown brow shadow & lappets
        "skin_pale":    (214, 178, 152),  # Dry pale sandy-ochre neck flecks
        "crown_stubble":( 98,  78,  62),  # Dusty taupe crown stubble
        "beak_cere":    (128, 116, 104),  # Dusty ash-taupe cere
        "beak_ivory":   (186, 174, 146),  # Pale sun-weathered horn-tan cleaver bill
        "beak_ivory_d": (142, 132, 108),  # Warm olive-sand lower mandible & forward fade
        "beak_tip":     ( 48,  45,  46),  # Weathered slate-charcoal meat-hook
        "beak_tip_hi":  ( 96,  88,  76),  # Pale weathered horn ridge
        "ruff_hi":      (250, 244, 226),  # Bright sun-bleached oatmeal ruff tips
        "ruff_base":    (234, 222, 194),  # Pale warm sandy-oatmeal ruff
        "ruff_dark":    (186, 168, 138),  # Warm buff feather crevices
        "ruff_root":    (144, 120,  94),  # Sun-warmed collar roots
        "body_dark":    (102,  78,  56),  # Sun-faded tawny-umber torso
        "body_mid":     (134, 104,  76),  # Warm dusty savanna brown mantle
        "body_hi":      (170, 138, 104),  # Sun-bleached sandy feather edges
        "wing_dark":    ( 98,  76,  56),  # Dusty cocoa-umber covert base
        "wing_mid":     (142, 112,  82),  # Warm arid tan-brown shingles
        "wing_edge":    (196, 166, 128),  # Bold sun-bleached buff covert scallops!
        "flight_dark":  ( 64,  50,  40),  # Contrasting dark umber flight feathers
        "flight_mid":   ( 94,  76,  60),  # Weathered brownish-slate vanes
        "tip_dark":     ( 42,  36,  32),  # Dark charcoal primary fingers
        "pale_tip":     (228, 218, 196),  # Bright sun-bleached ivory tips
        "pale_tip_d":   (186, 170, 146),  # Dusty buff transition
        "tarsus_hi":    (178, 170, 160),  # Dusty pale stone-grey scales
        "tarsus_base":  (148, 140, 132),  # Sun-dusted grey tarsi
        "tarsus_scute": (106,  98,  90),  # Warm taupe scute grooves
        "claw":         ( 48,  45,  46),  # Charcoal claws
    },
    # Coat 3: Smoky African White-Backed / Griffon (~30% — iconic Serengeti carcass flock scavenger, 0% pink!)
    "griffon": {
        "skin_hi":      (118, 112, 108),  # Sunlit dusty charcoal-slate skull highlight
        "skin_base":    ( 82,  78,  78),  # Smoky dark slate-charcoal bare skin
        "skin_dark":    ( 50,  48,  50),  # Deep charcoal brow overhang, lappets & folds
        "skin_pale":    (178, 170, 156),  # Sparse whitish-cream downy fluff dusted over neck!
        "crown_stubble":(192, 184, 168),  # Pale frosty-white down tufts on crown & nape (classic White-Backed!)
        "beak_cere":    ( 66,  64,  68),  # Dark slate-grey fleshy cere
        "beak_ivory":   ( 74,  70,  72),  # Solid dark charcoal-slate cleaver bill!
        "beak_ivory_d": ( 54,  52,  54),  # Deep obsidian-slate lower mandible
        "beak_tip":     ( 30,  28,  32),  # Jet-black razor meat-hook
        "beak_tip_hi":  ( 68,  66,  68),  # Cool slate specular edge on hook
        "ruff_hi":      (248, 246, 238),  # Bright snowy-cream downy neck collar!
        "ruff_base":    (230, 224, 210),  # Creamy-white White-Backed ruff
        "ruff_dark":    (178, 170, 154),  # Soft warm-grey collar shadow
        "ruff_root":    (128, 114,  96),  # Collar root into sandy mantle
        "body_dark":    ( 88,  70,  52),  # Warm earthy-umber body
        "body_mid":     (122,  98,  74),  # Sandy savanna brown back & mantle
        "body_hi":      (162, 134, 104),  # Pale sandy feather highlights
        "wing_dark":    ( 82,  66,  50),  # Warm earthy covert base
        "wing_mid":     (124, 100,  76),  # Classic sandy-tan White-Backed wing coverts
        "wing_edge":    (178, 152, 118),  # Crisp pale-buff scalloped covert rims
        "flight_dark":  ( 42,  36,  32),  # Stark dark-chocolate / black flight feathers (high contrast!)
        "flight_mid":   ( 62,  52,  46),  # Dark slate-umber vanes
        "tip_dark":     ( 28,  25,  24),  # Jet-charcoal primary fingers
        "pale_tip":     (216, 208, 192),  # Crisp pale cream-white folded outer edge
        "pale_tip_d":   (166, 156, 140),  # Warm ash transition
        "tarsus_hi":    (150, 146, 142),  # Ash-slate leg scales
        "tarsus_base":  (118, 114, 112),  # Darker charcoal-grey White-Backed legs
        "tarsus_scute": ( 78,  74,  74),  # Deep slate scute bands
        "claw":         ( 34,  32,  34),  # Jet-black claws
    },
}


def _painted_colour(c, face, x, y, z, coat="lappet"):
    """Crisp Minecraft-native pixel-art shading for the Savanna Vulture (TEXELS = 2.0, 100% opaque RGB)."""
    P = COAT_PALETTES[coat]
    part = c.get("_part", "body_dark")
    bone = c.get("_bone", "body")
    ox, oy, oz = c["origin"]
    sx, sy, sz = c["size"]
    lx = max(0.0, min(1.0, (x - ox) / max(1e-4, sx)))
    ly = max(0.0, min(1.0, (y - oy) / max(1e-4, sy)))
    lz = max(0.0, min(1.0, (z - oz) / max(1e-4, sz)))

    # Symmetrical quantized texel hash (keeps left & right wings/cheeks/legs naturally balanced!)
    ix = int(math.floor(abs(x) * TEXELS))
    iy = int(math.floor(y * TEXELS))
    iz = int(math.floor(z * TEXELS))
    h1 = hash3(ix, iy, iz)                        # Fine 1-texel grain [0..1]
    h2 = hash3(ix // 2, iy // 2, iz // 2)         # Coarse 2-texel patch [0..1]
    h_asym = hash3(int(math.floor(x * TEXELS)), iy, iz)

    # Subtle directional face bias (gives crisp Minecraft voxel readability)
    fk = {"up": 1.07, "down": 0.85, "north": 1.02, "south": 0.94, "east": 0.98, "west": 0.96}.get(face, 1.0)

    # --- 1. DEEP-SET FIERCE RAPTOR EYE (intense obsidian-brown gaze + subtle amber lower iris rim, no cute cartoon sparkle!) ---
    if part == "eye":
        if face in ("east", "west") and ly > 0.58 and lz < 0.38:
            return (206, 194, 180)  # Crisp cold raptor glint tucked under brow shadow
        if face in ("east", "west") and ly < 0.32:
            return (86, 56, 36)     # Fierce dark chestnut-amber lower iris ring
        return (16, 14, 18)

    if part == "eyelid":
        return shade(mix(P["skin_dark"], P["skin_base"], 0.35 + 0.3 * h1), fk)

    # --- 2. SUN-WEATHERED BARE VULTURE HEAD, CROWN STUBBLE & WRINKLED LAPPET NECK ---
    if part in ("skin_head", "skin_neck", "skin_dark", "skin_crown"):
        col = P["skin_base"] if part not in ("skin_dark", "skin_crown") else P["skin_dark"]
        if part == "skin_crown":
            # Rugged flat skull crown with sparse bristly down stubble!
            col = mix(P["skin_base"], P["skin_hi"], 0.35 * h1)
            if h_asym > 0.44:
                col = mix(col, P["crown_stubble"], 0.62 if face == "up" else 0.42)
            return shade(col, fk)
        # Sunlit warm highlight across upper crown & cheek tops
        if face == "up" or (part == "skin_head" and ly > 0.72):
            col = mix(col, P["skin_hi"], 0.40 + 0.24 * h1)
        elif face == "down" or ly < 0.22:
            col = mix(col, P["skin_dark"], 0.48)

        # Wrinkled organic bare-neck mottling & downy dust (matches real African vultures!)
        if part == "skin_neck" or bone in ("neck_1", "neck_2"):
            ring = math.sin(z * 3.1 + h2 * 2.8)
            if ring > 0.56:
                col = mix(col, P["skin_hi"], 0.24)
            elif ring < -0.56:
                col = mix(col, P["skin_dark"], 0.32)
            if h_asym > 0.72:
                col = mix(col, P["skin_pale"], 0.65)
            elif h_asym < 0.24:
                col = mix(col, P["skin_dark"], 0.52)
            # Warm/downy transition entering the shaggy cream ruff
            if bone == "neck_1" and lz > 0.52:
                col = mix(col, P["skin_pale"], 0.44 * (lz - 0.52) / 0.48)
        else:
            if h1 > 0.76:
                col = mix(col, P["skin_hi"], 0.30)
            elif h1 < 0.24:
                col = mix(col, P["skin_dark"], 0.38)
            # Dark shadowed orbital ring & ear-pit behind eye
            if bone == "head" and face in ("east", "west") and sx > 4.0:
                if 0.28 < ly < 0.50 and 0.64 < lz < 0.78:
                    col = mix(col, P["skin_dark"], 0.64)
        return shade(col, fk)

    # --- 3. HEAVY CLEAVER VULTURE BEAK (Fleshy Cere w/ Slit Nostril + Horn Bridge Grading Smoothly Into Hook!) ---
    if part == "beak_cere":
        col = mix(P["beak_cere"], P["beak_ivory_d"], 0.22 * h1)
        if face == "up":
            col = mix(col, P["beak_ivory_d"], 0.26)
        # Bold dark horizontal slit-shaped vulture nostril right on the fleshy cere sides!
        if bone == "head" and face in ("east", "west") and sy > 2.2:
            if 0.54 < ly < 0.72 and 0.14 < lz < 0.68:
                return (22, 18, 20)
            if ly < 0.08:
                col = shade(col, 0.56)
        elif bone == "jaw" and ly > 0.86:
            col = shade(col, 0.60)
        return shade(col, fk)

    if part == "beak_ivory":
        # Smooth continuous horn gradient: slightly paler near cere (lz -> 1), darkening smoothly toward hook (lz -> 0)!
        fwd_dark = 1.0 - lz
        col = mix(P["beak_ivory"], P["beak_ivory_d"], 0.18 + 0.55 * fwd_dark)
        col = mix(col, P["beak_tip_hi"], 0.35 * max(0.0, fwd_dark - 0.55) / 0.45)
        if face == "up":
            col = mix(col, P["beak_ivory"], 0.35 + 0.15 * h1)
        elif face == "down":
            col = shade(col, 0.84)
        # Subtle longitudinal keratin horn ridges
        if int(math.floor(y * 2.4)) % 3 == 0:
            col = shade(col, 0.95)
        rot_x = c.get("rotation", [0.0])[0]
        if bone == "head" and face in ("east", "west") and abs(rot_x) < 12.0 and sy > 2.0:
            # Clean dark shearing tomium cutting edge along bottom of upper cleaver bill!
            if ly < 0.09:
                return (42, 38, 36)
        if bone == "jaw" and face in ("east", "west") and ly > 0.86:
            return (54, 48, 46)
        return shade(col, fk)

    if part == "beak_tip":
        # Glossy charcoal hook with warm weathered horn-bronze highlight on the front prow ridge!
        col = mix(P["beak_tip"], P["beak_tip_hi"], 0.18 * h1)
        if face == "north":
            col = mix(P["beak_tip"], P["beak_tip_hi"], 0.45 + 0.25 * (1.0 - abs(lx - 0.5) * 2.0))
        elif face == "up":
            col = mix(col, P["beak_tip_hi"], 0.32)
        elif face == "down":
            col = shade(P["beak_tip"], 0.72)
        else:
            # Slightly lighter top-front transition toward ivory shoulder
            if ly > 0.65 and lz < 0.45:
                col = mix(col, P["beak_tip_hi"], 0.32)
        return shade(col, fk)

    if part == "mouth_inner":
        return shade(mix((116, 44, 54), (148, 66, 76), h1 * 0.5), fk)
    if part == "tongue":
        return shade(mix((172, 84, 96), (206, 114, 124), 0.4 + 0.4 * ly), fk)

    # --- 4. SHAGGY CREAMY-IVORY NECK RUFF (vertical feather barbs + sunlit pale tips!) ---
    if part in ("ruff", "ruff_shadow"):
        base = P["ruff_base"] if part == "ruff" else P["ruff_dark"]
        # Bold vertical/radial feather barb streaks along each jagged collar prong!
        streak = hash3(ix, 0, iz)
        col = mix(P["ruff_dark"], base, 0.35 + 0.65 * streak)
        # Bright sunlit cream tips on outer/lower ends of collar spikes!
        tip_t = max(0.0, 1.0 - ly) if part == "ruff" else 0.0
        if face == "up" or lz < 0.25:
            col = mix(col, P["ruff_hi"], 0.42 + 0.25 * h1)
        elif tip_t > 0.55:
            col = mix(col, P["ruff_hi"], 0.38 * ((tip_t - 0.55) / 0.45))
        # Shadowed darker collar root where feathers emerge from the dark shoulders
        if lz > 0.74:
            col = mix(col, P["ruff_root"], 0.55 * ((lz - 0.74) / 0.26))
        return shade(col, fk)

    # --- 5. LAYERED BLOCKY WING SHINGLES (scalloped warm-tan lower/trailing edges + dark quills!) ---
    if part in ("wing_shoulder", "wing_covert", "wing_covert_hi"):
        is_spread = bone.startswith(("wing_upper_", "wing_fore_", "wing_hand_"))
        is_hi = (part == "wing_covert_hi")
        base_d = P["wing_dark"] if part != "wing_covert_hi" else P["wing_mid"]
        base_m = P["wing_mid"] if part != "wing_covert_hi" else mix(P["wing_mid"], P["wing_edge"], 0.38)
        # Crisp Minecraft feather-shingle texture: darker base, warm scalloped trailing tip (lz -> 1)!
        col = mix(base_d, base_m, 0.25 + 0.55 * lz + 0.20 * h1)
        # Bold scalloped lighter feather edge along trailing edge (lz > 0.74) — iconic vulture layering!
        if lz > 0.74:
            scallop = 0.55 + 0.45 * math.sin((abs(x) + y) * 2.6)
            edge_k = (0.72 if is_hi else 0.48) * ((lz - 0.74) / 0.26) * scallop
            col = mix(col, P["wing_edge"], min(0.88, edge_k))
        # Subtle dark overlap shadow right under the previous shingle (lz < 0.20)
        elif lz < 0.20:
            col = shade(col, 0.76 + 0.24 * (lz / 0.20))
        # Individual vertical feather-seam pixel lines across broad slabs
        if is_spread:
            if int(math.floor(abs(x) * 1.5)) % 3 == 0 and h1 < 0.65:
                col = shade(col, 0.87)
            # Soaring underwing coverts: warm dark chocolate with crisp light carpal under-bar!
            if face == "down":
                col = mix(P["body_dark"], P["wing_mid"], 0.45 + 0.25 * h1)
                if lz > 0.70:
                    col = mix(col, P["wing_edge"], 0.35)
        else:
            # Folded wing shingle vertical feather divisions
            if int(math.floor(y * 1.5)) % 3 == 0 and h1 < 0.55:
                col = shade(col, 0.88)
        return shade(col, fk)

    # --- 6. FLIGHT FEATHERS, PRIMARY FINGERS & PALE OUTER TIPS ---
    if part in ("wing_flight", "wing_tip"):
        base = P["flight_dark"] if part == "wing_flight" else P["tip_dark"]
        mid = P["flight_mid"] if part == "wing_flight" else P["flight_dark"]
        # Fine feather rachis (central pale shaft) & barbule texture
        col = mix(base, mid, 0.25 + 0.45 * h1)
        if bone.startswith("wing_tips_"):
            # Slotted primary finger feathers: crisp pale central shaft & darker obsidian tip!
            if abs(lz - 0.5) < 0.16:
                col = mix(col, P["pale_tip_d"], 0.32)
            if lx > 0.75 or lx < 0.25:
                # Outer distal tip darkens toward jet-charcoal
                dist_t = lx if x > 0 else (1.0 - lx)
                if dist_t > 0.55:
                    col = mix(col, (26, 22, 20), 0.55 * ((dist_t - 0.55) / 0.45))
        else:
            # Secondary/primary feather trailing-edge sheen & subtle dark barb streaks
            if lz > 0.82:
                col = mix(col, P["wing_edge"], 0.28)
            elif lz < 0.18:
                col = shade(col, 0.80)
            if face == "down":
                # Silvery-slate soaring underwing sheen (makes circling vultures pop against blue sky!)
                col = mix(col, (96, 86, 78), 0.22)
        return shade(col, fk)

    if part == "wing_pale_tip":
        # Signature pale cream-buff outer folded primary tips & inner trailing edge accent!
        col = mix(P["pale_tip_d"], P["pale_tip"], 0.25 + 0.65 * lz + 0.15 * h1)
        if lz < 0.30:
            col = mix(P["flight_mid"], col, lz / 0.30)
        if h1 < 0.20:
            col = shade(col, 0.90)
        return shade(col, fk)

    # --- 7. HUNCHED TORSO, CHEST & FEATHERED THIGHS ---
    if part in ("body_dark", "body_mid", "thigh"):
        base = P["body_dark"] if part != "body_mid" else P["body_mid"]
        col = mix(base, P["body_mid"], 0.35 * h2 + 0.20 * h1)
        # Shaggy overlapping breast/back plumage chevrons
        row = int(math.floor(z * 1.4)) + int(math.floor(y * 1.4))
        if (ix + row) % 3 == 0 and h1 > 0.45:
            col = mix(col, P["body_hi"], 0.42)
        elif (ix + row) % 4 == 0 and h1 < 0.35:
            col = shade(col, 0.82)
        # Warm chestnut chest accents peeking under the cream V-ruff!
        if bone == "body" and face in ("north", "down") and lz < 0.45:
            col = mix(col, P["body_hi"], 0.22 * (1.0 - lz / 0.45))
        # Subtle pale downy feather tuft hints at bottom of dark thighs
        if part == "thigh" and ly < 0.22:
            col = mix(col, P["wing_edge"], 0.25 * (1.0 - ly / 0.22))
        return shade(col, fk)

    # --- 8. BLOCKY WEDGE TAIL ---
    if part in ("tail_dark", "tail_tip"):
        base = P["flight_dark"] if part == "tail_dark" else P["tip_dark"]
        col = mix(base, P["flight_mid"], 0.25 * h1)
        # Subtle feather shaft lines running down tail length
        if int(math.floor(abs(x) * 2.0)) % 3 == 0:
            col = mix(col, P["wing_edge"], 0.18)
        if lz > 0.78:
            col = shade(col, 0.80)
        return shade(col, fk)

    # --- 9. STOUT STONE-GREY SCALY TARSI, FEET & GLOSSY CHARCOAL CLAWS ---
    if part in ("tarsus", "foot_pad"):
        col = mix(P["tarsus_base"], P["tarsus_hi"], 0.35 + 0.35 * h1)
        # Crisp horizontal reptilian leg scute bands down the tarsus shin!
        if bone.startswith("leg_tarsus_"):
            band = int(math.floor(y * 1.6)) % 2
            if band == 0:
                col = mix(col, P["tarsus_scute"], 0.55)
            else:
                col = mix(col, P["tarsus_hi"], 0.35)
        else:
            # Toe scute ridges running across toe length (along Z)
            if int(math.floor(z * 1.8)) % 2 == 0:
                col = mix(col, P["tarsus_scute"], 0.48)
            else:
                col = mix(col, P["tarsus_hi"], 0.30)
            # Slight warm savanna dust on lower sole edge
            if ly < 0.25:
                col = mix(col, (148, 134, 114), 0.30)
        return shade(col, fk)

    if part == "claw":
        col = mix(P["claw"], (72, 68, 70), 0.32 * ly + 0.15 * h1)
        if face == "up":
            col = mix(col, (88, 84, 86), 0.30)
        return shade(col, fk)

    return shade(PLAIN_PALETTE.get(part, (140, 120, 100)), fk)


def make_texture(bones, look="lappet"):
    """Bake crisp 100% opaque RGB texture atlas + per-face UVs via model_parts.paint_faces."""
    if look in ("plain", "clay"):
        pal = CLAY_PALETTE if look == "clay" else PLAIN_PALETTE
        def flat_fn(c, face, x, y, z):
            base = pal.get(c.get("_part", "body_dark"), (140, 120, 100))
            fk = {"up": 1.06, "down": 0.86, "north": 1.02, "south": 0.94, "east": 0.98, "west": 0.96}.get(face, 1.0)
            return shade(base, fk)
        bones_uv, rows, w, h = paint_faces(bones, TEXELS, flat_fn)
    else:
        coat = look if look in COAT_PALETTES else "lappet"
        bones_uv, rows, w, h = paint_faces(bones, TEXELS, lambda c, f, x, y, z: _painted_colour(c, f, x, y, z, coat=coat))
    return bones_uv, w, h, png(rows)


def workshop_look(look=None):
    """Entry point for tools/workshop.py snapshot / versions / serve."""
    lk = look or WORKSHOP_LOOK
    bones = build_bones()
    bones_uv, w, h, png_bytes = make_texture(bones, look=lk)
    return {
        "bones": bones_uv,
        "w": w,
        "h": h,
        "png": png_bytes,
        "px": MODEL_SCALE / 16.0,
    }


def export_game():
    """Export GeckoLib 4 geo (game_faces=True automatically) and all 3 opaque RGB coat textures into savanna/."""
    bones = build_bones()
    bones_uv, w, h, png_lappet = make_texture(bones, look="lappet")
    _, w2, h2, png_bleached = make_texture(bones, look="bleached")
    _, w3, h3, png_griffon = make_texture(bones, look="griffon")
    assert (w, h) == (w2, h2) == (w3, h3), f"Atlas mismatch: {(w, h)} vs {(w2, h2)} vs {(w3, h3)}"
    # Generous visible bounds (3.8 x 2.0 blocks) so 3.1-block soaring wings never frustum-cull near screen edges!
    geo_data = geo("vulture", bones_uv, w, h, (3.8, 2.0, [0.0, 0.8, 0.0]))
    write_assets({
        "geo/entity/vulture.geo.json": geo_data,
        "textures/entity/vulture.png": png_lappet,
        "textures/entity/vulture_bleached.png": png_bleached,
        "textures/entity/vulture_griffon.png": png_griffon,
    }, mod="savanna", faces=True)
    print(f"Exported vulture geo ({w}x{h} atlas) + 3 coats (vulture.png, vulture_bleached.png, vulture_griffon.png) with game_faces=True!")


def run_check():
    bones = build_bones()
    total_cubes = sum(len(b.get("cubes", [])) for b in bones)
    clashes = face_clashes(bones)
    folded = eval_world_bounds(bones, include_spread=False, include_folded=True)
    spread = eval_world_bounds(bones, include_spread=True, include_folded=False)

    px_to_b = MODEL_SCALE / 16.0
    print(f"=== Savanna Vulture Stage 1 Geometry Check (MODEL_SCALE={MODEL_SCALE}) ===")
    print(f"Bones: {len(bones)} | Total cubes: {total_cubes} (folded={folded['cubes']}, spread={spread['cubes']})")
    print(f"Face clashes: {len(clashes)}")
    for cl in clashes[:12]:
        print("  CLASH:", cl)
    print(f"\nPERCHED (Folded Wings):")
    print(f"  X: [{folded['x'][0]:.2f} .. {folded['x'][1]:.2f}] -> W = {folded['W']:.2f} px ({folded['W']*px_to_b:.3f} b)")
    print(f"  Y: [{folded['y'][0]:.3f} .. {folded['y'][1]:.2f}] -> H = {folded['H']:.2f} px ({folded['H']*px_to_b:.3f} b)")
    print(f"  Z: [{folded['z'][0]:.2f} .. {folded['z'][1]:.2f}] -> L = {folded['L']:.2f} px ({folded['L']*px_to_b:.3f} b)")
    print(f"  Ratios vs Reference: W/H = {folded['W']/folded['H']:.3f} (ref 0.551-0.576) | L/H = {folded['L']/folded['H']:.3f} (ref 1.071)")
    print(f"\nSOARING (Spread Wings):")
    print(f"  Wingspan X: [{spread['x'][0]:.2f} .. {spread['x'][1]:.2f}] -> Span = {spread['W']:.2f} px ({spread['W']*px_to_b:.3f} b)")
    print(f"\nKey Part Vertical Ranges (px):")
    for k in ("leg_foot_left", "leg_tarsus_left", "leg_upper_left", "wing_fold_tip_left", "tail_c", "body", "ruff", "neck_1", "neck_2", "head"):
        if k in folded["part_y"]:
            lo, hi = folded["part_y"][k]
            print(f"  {k:20s}: y = [{lo:6.2f} .. {hi:6.2f}]  ({lo/folded['H']*100:4.1f}% .. {hi/folded['H']*100:5.1f}%)")


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "check"
    if cmd == "check":
        run_check()
    elif cmd == "game":
        run_check()
        export_game()
    elif cmd == "dump_painted":
        import base64
        out_path = Path(sys.argv[2])
        bones_raw = build_bones()
        bones_uv, w, h, png_lappet = make_texture(bones_raw, look="lappet")
        _, _, _, png_bleached = make_texture(bones_raw, look="bleached")
        # Re-attach _part labels for optional plain/clay/group modes in the live viewer!
        for br, bu in zip(bones_raw, bones_uv):
            for cr, cu in zip(br.get("cubes", []), bu.get("cubes", [])):
                cu["_part"] = cr.get("_part", "body_dark")
        data = {
            "model_scale": MODEL_SCALE,
            "body_pitch": BODY_PITCH,
            "tex_w": w,
            "tex_h": h,
            "palette": PLAIN_PALETTE,
            "textures": {
                "lappet": "data:image/png;base64," + base64.b64encode(png_lappet).decode("ascii"),
                "bleached": "data:image/png;base64," + base64.b64encode(png_bleached).decode("ascii"),
            },
            "bones": bones_uv,
        }
        out_path.write_text(json.dumps(data, separators=(",", ":")), encoding="utf-8")
        print(f"Wrote {out_path} ({out_path.stat().st_size} bytes, atlas {w}x{h})")
    elif cmd == "dump_json":
        out_path = Path(sys.argv[2])
        bones = build_bones()
        # Clean _part metadata for pure viewer export while keeping _part for bone coloring
        data = {
            "model_scale": MODEL_SCALE,
            "body_pitch": BODY_PITCH,
            "palette": PLAIN_PALETTE,
            "bones": bones,
        }
        out_path.write_text(json.dumps(data, separators=(",", ":")), encoding="utf-8")
        print(f"Wrote {out_path} ({out_path.stat().st_size} bytes)")
