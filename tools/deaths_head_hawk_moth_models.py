"""African Death's-Head Hawk Moth (Acherontia atropos) — Stage 2 Shape Detail Builder.

Prey Insects Batch 2 (#2 of 4) — antcolonies:deaths_head_hawk_moth (savanna, 'six_legged' family).
Inspiration reference: references/inspiration/deaths_head_hawk_moth.png

Stage 2 Upgrades (per user feedback 2026-12-06: "the skull is the weakest part it looks printed
onto the back I want more detail and for it to pop out and look at real death hawk moths skull"):
  - HERO CENTERPIECE — True 3D Sculpted Relief Death-Mask Skull (`thorax_skull` child bone, 25 cubes):
    * Built from real Acherontia atropos dorsal fur-tuft macro-anatomy instead of a flat printed tile!
    * Recessed dark pitch-velvet socket bed (`skull_bed`) sitting ~0.80 px below the raised ridges.
    * 3-tier arched bone-gold domed cranium + lateral parietal fur flares catching directional light.
    * Heavy brooding supraorbital brow arches overhanging genuinely HOLLOW 3D eye sockets.
    * Raised central nasal bridge dividing the orbits + sunken spade-shaped 3D nasal cavity.
    * Sweeping high zygomatic cheekbones & sub-orbital malar pads tapering to pinched temples.
    * Sculpted maxilla + 3 raised 3D striated jaw/teeth ribs with dark vertical clefts + flanking
      posterior metathoracic pale collar tufts (resembling faint crossed clavicles on real moths!).
    * Dark velvety cowl/patagia shoulder capes & furry prothorax neck ruff hugging the skull's sides.
  - Sculpted Stage 2 Details across the whole moth (~260/300 boxes, 0 face clashes, exact y = 0.000):
    * 3-tier hemispherical glossy compound eyes + dark upper eye-brow rims (clean face, NO face skull!).
    * Plush dual-tier labial palps + tighter 8-segment 3D coiled watch-spring proboscis.
    * Sculpted 3D forewing costal/median venation spars & scalloped trailing wing fringes.
    * Tapered bee-mimic abdomen with plush multi-tuft anal tail plume & paired hawkmoth tibial spurs.

Scale: MODEL_SCALE = 0.150 (106.67 model px = 1.0 real block, 1 px = 0.009375 blocks).
Run:
    python tools/deaths_head_hawk_moth_models.py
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
    world_bounds, clamp_rgb,
)

MODEL_SCALE = 0.150  # 106.67 model px = 1.0 real block (~0.34b body, ~0.60b spread wingspan)
TEXELS = 4.0         # crisp 512x512 opaque atlas for 1:1 skull fur & bark-marbled wing pixel art
WORKSHOP_LOOK = "paint"
VARIANT = "savanna_gold"

MOTH_VARIANTS = [
    ("savanna_gold",      "Classic Savanna",   "Acherontia atropos · Bark-marbled forewings, saffron chevron hindwings, warm bone-gold 3D thorax skull"),
    ("obsidian_midnight", "Midnight Obsidian", "Rare melanic morph · Moonlit charcoal-ash forewings, burnt-amber hindwings, stark bleached-ivory 3D skull"),
]

# Full Stage 3 Pixel-Art Variant Palettes (Classic Savanna matching inspiration sheet + Rare Midnight Obsidian)
PAINT_PALETTES = {
    "savanna_gold": {
        "thorax_dark":    (28, 22, 24),
        "thorax_mid":     (44, 35, 36),
        "thorax_sheen":   (64, 62, 74),     # subtle cool slate-velvet sheen on patagia shoulders
        "thorax_warm":    (86, 66, 46),
        "thorax_belly":   (112, 86, 52),
        # 3D Sculpted Relief Skull (real Acherontia atropos bone-ivory -> fawn-gold -> tawny-ochre!)
        "skull_bed":      (16, 13, 15),     # deep light-absorbing pitch velvet inside eye orbits & clefts
        "skull_crown":    (246, 228, 172),  # bright bone-ivory forehead crest
        "skull_bone":     (228, 196, 126),  # warm fawn-gold cranium & high cheekbones
        "skull_brow":     (194, 148, 76),   # toasted honey-ochre brooding brows & temples
        "skull_jaw":      (222, 192, 128),  # pale bone maxilla & striated teeth ribs
        "skull_tuft":     (176, 138, 72),   # subtle metathoracic crossed-collar ochre tufts
        # Clean Velvet Head (NO face skull!)
        "head_dark":      (34, 26, 26),
        "head_mid":       (54, 42, 38),
        "head_collar":    (204, 168, 104),  # crisp warm-buff brow collar band (close-up reference)
        "head_palp":      (64, 48, 38),
        "head_palp_hi":   (96, 72, 52),
        "eye_base":       (18, 14, 22),
        "eye_rim":        (38, 30, 32),
        "eye_glint":      (218, 212, 232),  # crisp moonlight specular glint!
        "ant_dark":       (38, 30, 26),
        "ant_ring":       (68, 54, 44),
        "ant_tip":        (238, 228, 198),  # signature ivory Acherontia antenna tips
        "prob_base":      (172, 108, 66),   # warm burnished copper-russet coiled proboscis
        "prob_dark":      (118, 68, 38),
        # Plump Banded Bee-Mimic Abdomen
        "ab_gold":        (240, 178, 38),
        "ab_gold_deep":   (204, 138, 24),
        "ab_band":        (28, 23, 25),
        "ab_stripe":      (24, 20, 22),     # sleek velvety charcoal-black dorsal center line!
        "ab_stripe_hi":   (42, 36, 38),
        "ab_belly":       (214, 176, 94),
        "ab_belly_tick":  (68, 52, 36),
        "ab_tuft":        (42, 36, 40),
        # Forewings (Camo Bark Marbling: charcoal-espresso + burnt russet-ochre + pale buff fascia + white discal dot!)
        "fw_dark":        (32, 26, 28),
        "fw_espresso":    (56, 42, 38),
        "fw_russet":      (168, 94, 44),
        "fw_ochre":       (214, 146, 66),
        "fw_buff":        (228, 200, 148),
        "fw_ash":         (114, 110, 118),
        "fw_dot":         (248, 238, 206),  # crisp cream discal spot!
        "fw_under":       (212, 168, 84),   # warm golden-buff underside (Bottom View reference!)
        "fw_under_dark":  (74, 56, 42),
        # Hindwings (Bright Golden-Saffron + Bold Jagged Charcoal Chevron Bands!)
        "hw_gold":        (246, 186, 36),
        "hw_amber":       (224, 146, 24),
        "hw_band":        (28, 22, 24),
        "hw_fringe":      (248, 208, 88),
        "hw_under":       (236, 194, 92),
        # 6 Furry Legs
        "leg_dark":       (34, 27, 26),
        "leg_mid":        (56, 44, 38),
        "leg_joint":      (196, 148, 66),
        "leg_spur":       (168, 122, 54),
    },
    "obsidian_midnight": {
        "thorax_dark":    (18, 18, 24),
        "thorax_mid":     (32, 32, 42),
        "thorax_sheen":   (68, 76, 96),
        "thorax_warm":    (56, 52, 60),
        "thorax_belly":   (72, 68, 76),
        # Ghostly Stark Bleached-Ivory 3D Relief Skull!
        "skull_bed":      (12, 12, 16),
        "skull_crown":    (248, 244, 234),
        "skull_bone":     (222, 214, 198),
        "skull_brow":     (168, 160, 152),
        "skull_jaw":      (214, 206, 190),
        "skull_tuft":     (142, 138, 136),
        # Clean Midnight Velvet Head
        "head_dark":      (22, 22, 28),
        "head_mid":       (38, 38, 48),
        "head_collar":    (184, 180, 172),
        "head_palp":      (42, 40, 48),
        "head_palp_hi":   (68, 66, 78),
        "eye_base":       (14, 12, 22),
        "eye_rim":        (28, 28, 38),
        "eye_glint":      (224, 236, 250),
        "ant_dark":       (26, 26, 32),
        "ant_ring":       (52, 52, 64),
        "ant_tip":        (244, 242, 236),
        "prob_base":      (148, 96, 74),
        "prob_dark":      (94, 56, 42),
        # Moody Burnt-Amber & Obsidian Banded Abdomen
        "ab_gold":        (224, 136, 36),
        "ab_gold_deep":   (182, 96, 22),
        "ab_band":        (18, 18, 24),
        "ab_stripe":      (16, 16, 20),     # deep jet-obsidian dorsal center line!
        "ab_stripe_hi":   (30, 30, 38),
        "ab_belly":       (184, 136, 74),
        "ab_belly_tick":  (44, 38, 42),
        "ab_tuft":        (28, 28, 36),
        # Moonlit Charcoal-Ash & Burnt-Copper Forewings
        "fw_dark":        (20, 20, 26),
        "fw_espresso":    (40, 38, 46),
        "fw_russet":      (146, 76, 44),
        "fw_ochre":       (178, 112, 58),
        "fw_buff":        (206, 202, 208),
        "fw_ash":         (118, 124, 142),
        "fw_dot":         (250, 248, 244),
        "fw_under":       (178, 138, 86),
        "fw_under_dark":  (54, 48, 56),
        # Glowing Burnt-Amber Hindwings + Jet-Black Chevrons!
        "hw_gold":        (232, 138, 30),
        "hw_amber":       (194, 94, 20),
        "hw_band":        (18, 17, 22),
        "hw_fringe":      (240, 172, 76),
        "hw_under":       (206, 148, 78),
        # Legs
        "leg_dark":       (22, 22, 28),
        "leg_mid":        (40, 40, 48),
        "leg_joint":      (176, 136, 78),
        "leg_spur":       (148, 108, 60),
    },
}

# Clean Studio-Clay color-coded anatomical parts for Stage 2 Shape Detail review
# Notice how subtle bone-to-ochre value hierarchy lets the 3D sculpted relief skull POP even in clay!
PLAIN_PALETTE = {
    "thorax_core":    (46, 36, 32),
    "thorax_cape":    (32, 26, 24),     # deep light-absorbing pitch-espresso velvet capes framing the skull
    "thorax_ruff":    (40, 32, 28),     # plush prothorax neck fur ruff
    "thorax_collar":  (52, 40, 34),
    "thorax_belly":   (70, 56, 44),
    # --- 3D Sculpted Acherontia atropos Relief Skull Palette ---
    "skull_bed":      (24, 19, 18),     # deep recessed pitch-velvet eye sockets, nasal cleft & teeth grooves
    "skull_crown":    (242, 224, 174),  # bright bone-ivory forehead dome crest (catches zenith light!)
    "skull_bone":     (228, 202, 138),  # warm fawn-gold cranium & cheekbones (real Acherontia scale tone!)
    "skull_brow":     (214, 178, 108),  # slightly warmer ochre-amber brooding brow arches & temples
    "skull_jaw":      (218, 192, 130),  # striated pale maxilla & raised teeth-tuft ridges
    "skull_tuft":     (182, 148, 88),   # posterior metathorax ochre tufts framing the lower jaw
    # --- Clean Velvet Moth Head (NO face skull!) ---
    "head_core":      (44, 34, 30),
    "head_collar":    (186, 154, 98),   # slim flush pale-buff brow accent (bottom-center close-up)
    "head_palp":      (58, 46, 38),
    "head_palp_tip":  (74, 58, 46),
    "eye":            (20, 17, 22),     # glossy dark 3-tier hemispherical compound eye
    "eye_rim":        (36, 28, 26),     # dark furry orbital eye-brow trim
    "antenna":        (48, 38, 32),
    "antenna_tip":    (230, 218, 186),  # crisp ivory-cream Acherontia antenna tip hook
    "proboscis":      (168, 108, 68),   # warm copper-russet coiled watch-spring proboscis
    # --- Plump Banded Bee-Mimic Abdomen ---
    "ab_gold":        (232, 174, 46),
    "ab_band":        (34, 28, 27),
    "ab_stripe":      (78, 96, 122),    # flush slate-blue dorsal center stripe
    "ab_belly":       (188, 148, 72),
    "ab_tuft":        (46, 38, 34),     # furry tapered anal tail plume
    # --- Solid Stepped-Voxel Wings ---
    "wing_mount":     (40, 32, 28),
    "wing_spar":      (62, 48, 38),     # sturdy 3D leading-edge costal spar
    "wing_vein":      (84, 64, 48),     # subtle raised median venation rib
    "wing_fore_in":   (100, 76, 58),
    "wing_fore_out":  (90, 68, 52),
    "wing_fringe":    (128, 98, 72),    # crisp stepped trailing-edge wing fringe
    "wing_hind_in":   (240, 180, 40),
    "wing_hind_out":  (228, 166, 34),
    "wing_hind_band": (38, 30, 27),
    "wing_hind_tip":  (246, 198, 74),   # warm scalloped golden hindwing fringe
    # --- 6 Sturdy Furry Legs + Tibial Spurs ---
    "leg_coxa":       (48, 38, 32),
    "leg_femur":      (52, 40, 34),
    "leg_tibia":      (42, 32, 27),
    "leg_tarsus":     (32, 24, 21),
    "leg_joint":      (168, 132, 72),
    "leg_spur":       (142, 108, 58),   # iconic hawkmoth paired tibial spurs
}


def _build_3d_relief_skull(y_belly):
    """Sculpts a genuine 3D relief Acherontia atropos thorax death-mask on its own child bone!

    Real Acherontia atropos macro-anatomy:
      - Organic pear/teardrop human cranium silhouette (NOT a flat printed rectangle!):
        broad 3-tier arched bone-ivory forehead dome -> pinched temples -> high flared cheekbones
        -> sharply tapered striated jaw/teeth ribs + subtle metathoracic crossed-bone fur tufts.
      - Deep ~0.85 px genuinely HOLLOW 3D eye sockets beneath heavy brooding brow arches.
      - Sculpted central nasal bridge & sunken dark inverted-spade nasal cavity (zero side gaps!).
      - Proud +1.15 px vertical relief above the dark velvet bed with only a gentle -2.0 deg tilt
        so BOTH the domed cranium AND the striated jaw/teeth pop cleanly out of the thorax!
      - Every relief layer has a unique bottom-Y micro-offset inside the velvet bed -> 0 face clashes!
    """
    y0 = y_belly + 7.34  # cleanly proud on top of the dark contoured velvet thorax
    sc = []

    # 1. Dark pitch-velvet recessed skull cowl bed (deep shadow floor for eye orbits, nose & teeth clefts!)
    sc.append(cube([-2.96, y0 - 0.62, -10.12], [+2.96, y0 + 0.12, -1.30], "skull_bed"))

    # 2. 3-Tier Organic Rounded Cranium / Forehead Dome (broad arched bone dome catching top light!)
    # Smoothly rounded top forehead silhouette (narrower front brow cap -> widest parietal dome!)
    sc.append(cube([-1.68, y0 + 0.02, -9.96], [+1.68, y0 + 0.56, -9.42], "skull_bone"))   # rounded top crown edge
    sc.append(cube([-2.32, y0 + 0.04, -9.52], [+2.32, y0 + 0.68, -7.12], "skull_bone"))   # wide cranium body
    sc.append(cube([-1.88, y0 + 0.52, -9.36], [+1.88, y0 + 0.94, -7.20], "skull_bone"))   # mid forehead dome
    sc.append(cube([-1.28, y0 + 0.80, -9.06], [+1.28, y0 + 1.14, -7.36], "skull_crown"))  # bright zenith dome crest!
    # Soft curved parietal / upper-temple fur-tuft flares (gives the true teardrop skull rounding!)
    for s in (-1, 1):
        sc.append(box_along_x(s, 2.24, 2.68, y0 + 0.06, y0 + 0.54, -9.04, -7.16, "skull_brow"))

    # 3. Heavy Brooding Supraorbital Brow Arches overhanging genuinely HOLLOW 3D eye sockets!
    # Prominent glabella ridge between the brows
    sc.append(cube([-0.62, y0 + 0.42, -7.28], [+0.62, y0 + 1.06, -6.34], "skull_crown"))
    for s in (-1, 1):
        # Inner brooding brow ridge (heavy overhang casting real shadow into the hollow orbit!)
        sc.append(box_along_x(s, 0.54, 1.88, y0 + 0.46, y0 + 0.98, -7.20, -6.42, "skull_brow"))
        # Outer brow temple corner stepping smoothly down into the upper cheekbone (0.03 proud -> 0 clash!)
        sc.append(box_along_x(s, 1.82, 2.54, y0 + 0.08, y0 + 0.81, -7.22, -6.12, "skull_bone"))

    # 4. Sculpted Central Nasal Bridge (sleek raised bone spine separating the two deep hollow eye sockets!)
    # Leaves deep 0.82 px hollow dark eye sockets at x: ±0.46..±1.94, z: -6.42..-4.86!
    sc.append(cube([-0.46, y0 + 0.10, -6.46], [+0.46, y0 + 0.86, -4.96], "skull_bone"))
    sc.append(cube([-0.26, y0 + 0.76, -6.36], [+0.26, y0 + 0.98, -5.08], "skull_crown"))

    # 5. Sweeping High Cheekbones (Zygomatic Arches) & Seamless Sub-Orbital Cheek Pads!
    # Continuous solid bone under each eye -> ZERO accidental horizontal slits!
    # Leaves a crisp dark sunken inverted-spade 3D nasal cavity right at x: -0.52..+0.52, z: -4.96..-3.88!
    for s in (-1, 1):
        # High outer cheekbone arch framing the outside of the dark eye socket
        sc.append(box_along_x(s, 1.94, 2.74, y0 + 0.11, y0 + 0.78, -6.16, -4.34, "skull_bone"))
        sc.append(box_along_x(s, 2.08, 2.58, y0 + 0.70, y0 + 0.92, -5.82, -4.64, "skull_crown"))
        # Solid lower orbital rim & malar cheek sloping cleanly into the upper maxilla (zero gap!)
        sc.append(box_along_x(s, 0.52, 2.38, y0 + 0.13, y0 + 0.72, -4.88, -3.72, "skull_bone"))
        # Tapered lower cheek-to-jaw bevel (gives the iconic pinched skull cheeks!)
        sc.append(box_along_x(s, 1.48, 2.04, y0 + 0.15, y0 + 0.56, -4.36, -3.44, "skull_brow"))

    # 6. Tapered Sculpted Maxilla / Upper Jaw + 3 Proud 3D Striated Teeth Ribs!
    # Upper jaw arch closing cleanly below the dark sunken spade nasal cavity
    sc.append(cube([-1.54, y0 + 0.17, -3.88], [+1.54, y0 + 0.68, -2.96], "skull_jaw"))
    sc.append(cube([-1.18, y0 + 0.58, -3.76], [+1.18, y0 + 0.78, -3.08], "skull_crown"))
    # Three proud 3D bone teeth/striation ribs separated by genuine 0.34 px deep dark vertical grooves!
    sc.append(cube([-0.24, y0 + 0.19, -3.04], [+0.24, y0 + 0.64, -1.96], "skull_crown"))  # center incisor rib
    for s in (-1, 1):
        sc.append(box_along_x(s, 0.58, 1.12, y0 + 0.20, y0 + 0.60, -3.04, -2.04, "skull_jaw"))   # lateral tooth rib
        sc.append(box_along_x(s, 1.26, 1.56, y0 + 0.21, y0 + 0.44, -3.16, -2.38, "skull_brow"))  # outer jaw edge
    # Lower jaw shadow tip cleanly proud above the velvet bed
    sc.append(cube([-0.86, y0 + 0.22, -2.06], [+0.86, y0 + 0.38, -1.64], "skull_jaw"))

    # 7. Subtle Real-Moth Posterior Metathorax Ochre Collar Tufts (faint crossed-clavicle hint below jaw!)
    for s in (-1, 1):
        sc.append(box_along_x(s, 1.38, 2.38, y0 + 0.05, y0 + 0.34, -2.28, -1.52, "skull_tuft"))

    return {
        "name": "thorax_skull",
        "parent": "body",
        "pivot": [0.0, y0 + 0.20, -5.85],
        "rotation": [-2.0, 0.0, 0.0],
        "cubes": sc,
    }


def build_bones():
    """Stage 2 Shape Detail — African Death's-Head Hawk Moth (40 bones, ~260 boxes, 0 face clashes)."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []}]

    # Sturdy furry legs elevate the chunky belly cleanly above ground (matches Side View clearance)
    y_belly = 5.10

    # =========================================================================
    # 1. CHUNKY VELVETY THORAX + PLUSH FUR RUFF + DARK COWL CAPES
    # =========================================================================
    body_cubes = []

    # Plush furry thorax barrel (houses massive hummingbird-hover flight muscles)
    smooth_ring_z(body_cubes, -10.80, -9.15, y_belly + 3.68, 3.85, 3.25, "thorax_collar", detail=3, jitter=0.1)
    smooth_ring_z(body_cubes, -9.30, -4.55, y_belly + 3.92, 4.72, 3.88, "thorax_core",   detail=3, jitter=0.2)
    smooth_ring_z(body_cubes, -4.70, -1.05, y_belly + 3.78, 4.58, 3.70, "thorax_core",   detail=3, jitter=0.3)
    smooth_ring_z(body_cubes, -1.20, +0.55, y_belly + 3.55, 4.10, 3.34, "thorax_core",   detail=3, jitter=0.4)

    # Sculpted prothorax furry neck-ruff tufts wrapping softly behind the head & below the skull crown!
    body_cubes.append(cube([-3.32, y_belly + 6.32, -10.92], [+3.32, y_belly + 7.28, -9.98], "thorax_ruff"))
    for s in (-1, 1):
        body_cubes.append(box_along_x(
            s, 2.75, 4.30, y_belly + 5.72, y_belly + 7.12, -10.80, -9.45, "thorax_ruff",
        ))
        # Contoured pitch-espresso velvety patagia / shoulder capes curving smoothly BELOW the proud skull dome!
        body_cubes.append(box_along_x(
            s, 2.98, 4.86, y_belly + 4.35, y_belly + 7.48, -10.18, -1.10, "thorax_cape",
        ))
        body_cubes.append(box_along_x(
            s, 3.28, 5.36, y_belly + 3.15, y_belly + 6.42, -9.42, -1.85, "thorax_cape",
        ))
        # Sweeping rear tegulae fur fringes draping gently over the back shoulder transition
        body_cubes.append(box_along_x(
            s, 2.55, 4.44, y_belly + 5.75, y_belly + 7.08, -2.15, -0.35, "thorax_cape",
        ))
        # Upper shoulder wing-socket mounts
        body_cubes.append(box_along_x(
            s, 3.24, 4.66, y_belly + 6.55, y_belly + 7.38, -9.12, -5.85, "wing_mount",
        ))
        body_cubes.append(box_along_x(
            s, 2.92, 4.26, y_belly + 5.42, y_belly + 6.30, -4.85, -2.15, "wing_mount",
        ))

    # Warm furry ventral sternum cushion + subtle central keel tuft anchoring the 6 legs
    body_cubes.append(cube([-3.05, y_belly - 0.04, -9.55], [3.05, y_belly + 1.48, -0.75], "thorax_belly"))
    body_cubes.append(cube([-1.65, y_belly - 0.30, -8.85], [1.65, y_belly + 0.12, -1.45], "thorax_belly"))

    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": [0.0, y_belly + 3.85, -5.20],
        "cubes": body_cubes,
    })

    # Attach our HERO 3D Sculpted Relief Death-Mask Skull child bone!
    bones.append(_build_3d_relief_skull(y_belly))

    # =========================================================================
    # 2. CLEAN VELVET MOTH HEAD (NO FACE SKULL!) + 3-TIER EYES + PALPS + COILED PROBOSCIS
    #    Matches the bottom-center close-up & Side View of the inspiration image!
    # =========================================================================
    head_piv = [0.0, y_belly + 3.80, -10.55]
    head_cubes = []

    # Chunky dark velvet domed head (clean, cute furry moth brow — zero skull on the face!)
    smooth_ring_z(head_cubes, -14.25, -10.35, y_belly + 3.70, 3.16, 2.66, "head_core", detail=3, jitter=0.5)
    # Slim flush pale-buff brow stripe across top of head (just like the bottom-center close-up!)
    head_cubes.append(cube([-2.38, y_belly + 5.95, -12.60], [2.38, y_belly + 6.42, -11.35], "head_collar"))
    # Snout / frons cushion + gentle rounded velvet brow bevel
    head_cubes.append(cube([-2.12, y_belly + 2.02, -14.85], [2.12, y_belly + 5.05, -13.65], "head_core"))
    head_cubes.append(cube([-1.62, y_belly + 4.78, -14.55], [1.62, y_belly + 5.65, -13.35], "head_core"))

    # Plush 2-tier furry labial palps framing the coiled proboscis + 3-tier glossy hemispherical eyes!
    for s in (-1, 1):
        head_cubes.append(box_along_x(
            s, 0.72, 2.08, y_belly + 1.32, y_belly + 3.68, -15.32, -13.10, "head_palp",
        ))
        head_cubes.append(box_along_x(
            s, 0.86, 1.84, y_belly + 2.25, y_belly + 3.92, -15.64, -14.55, "head_palp_tip",
        ))
        # Dark furry upper eye-brow trim framing the bulging compound eye
        head_cubes.append(box_along_x(
            s, 2.48, 3.72, y_belly + 5.12, y_belly + 5.66, -13.85, -11.45, "eye_rim",
        ))
        # 3-Tier rounded hemispherical glossy compound eye domes!
        head_cubes.append(box_along_x(
            s, 2.58, 3.84, y_belly + 2.48, y_belly + 5.26, -13.98, -11.32, "eye",
        ))
        head_cubes.append(box_along_x(
            s, 3.38, 4.24, y_belly + 2.86, y_belly + 4.88, -13.62, -11.68, "eye",
        ))
        head_cubes.append(box_along_x(
            s, 3.92, 4.46, y_belly + 3.24, y_belly + 4.50, -13.24, -12.06, "eye",
        ))

    bones.append({
        "name": "head",
        "parent": "body",
        "pivot": head_piv,
        "cubes": head_cubes,
    })

    # --- Stout gently curved dark antennae with pale ivory hooked tips (2 bones per side) ---
    for s, side in ((1, "l"), (-1, "r")):
        ant_p = [s * 1.65, y_belly + 5.72, -13.80]
        ant_cubes_world = []
        # Small furry scape socket at antenna base
        ant_cubes_world.append(cube(
            [ant_p[0] - 0.46, ant_p[1] - 0.44, ant_p[2] - 0.65],
            [ant_p[0] + 0.46, ant_p[1] + 0.44, ant_p[2] + 0.25],
            "head_core",
        ))
        for idx, (z0, z1, r) in enumerate(((0.45, 2.65, 0.35), (2.50, 5.10, 0.30), (4.95, 6.85, 0.26))):
            dy = idx * 0.015
            ant_cubes_world.append(cube(
                [ant_p[0] - r, ant_p[1] - r + dy, ant_p[2] - z1],
                [ant_p[0] + r, ant_p[1] + r + dy, ant_p[2] - z0],
                "antenna",
            ))
        bones.append({
            "name": f"antenna_{side}",
            "parent": "head",
            "pivot": ant_p,
            "rotation": [-22.0, s * -32.0, s * -8.0],
            "cubes": ant_cubes_world,
        })

        tip_p = [ant_p[0], ant_p[1], ant_p[2] - 6.70]
        tip_cubes = [
            cube([tip_p[0] - 0.24, tip_p[1] - 0.24, tip_p[2] - 2.30],
                 [tip_p[0] + 0.24, tip_p[1] + 0.24, tip_p[2] + 0.10], "antenna"),
            # Crisp pale ivory Acherontia antenna tip + delicate recurved end nub!
            cube([tip_p[0] - 0.20, tip_p[1] - 0.20, tip_p[2] - 4.05],
                 [tip_p[0] + 0.20, tip_p[1] + 0.20, tip_p[2] - 2.20], "antenna_tip"),
            cube([tip_p[0] - 0.14, tip_p[1] - 0.12, tip_p[2] - 4.80],
                 [tip_p[0] + 0.14, tip_p[1] + 0.16, tip_p[2] - 3.98], "antenna_tip"),
        ]
        bones.append({
            "name": f"antenna_{side}_tip",
            "parent": f"antenna_{side}",
            "pivot": tip_p,
            "rotation": [12.0, s * -16.0, 0.0],
            "cubes": tip_cubes,
        })

    # --- 3-Bone Compact Coiled Watch-Spring Proboscis (8 crisp tapered segments, uncurls straight!) ---
    p1 = [0.0, y_belly + 2.10, -14.70]
    p2 = [0.0, p1[1], p1[2] - 2.45]
    p3 = [0.0, p1[1], p2[2] - 2.05]

    bones.append({
        "name": "proboscis_1",
        "parent": "head",
        "pivot": p1,
        "rotation": [82.0, 0.0, 0.0],
        "cubes": [
            cube([-0.46, p1[1] - 0.44, p1[2] - 1.35], [0.46, p1[1] + 0.44, p1[2] + 0.20], "proboscis"),
            cube([-0.38, p1[1] - 0.36, p1[2] - 2.55], [0.38, p1[1] + 0.36, p1[2] - 1.25], "proboscis"),
        ],
    })
    bones.append({
        "name": "proboscis_2",
        "parent": "proboscis_1",
        "pivot": p2,
        "rotation": [104.0, 0.0, 0.0],
        "cubes": [
            cube([-0.33, p2[1] - 0.31, p2[2] - 1.15], [0.33, p2[1] + 0.31, p2[2] + 0.14], "proboscis"),
            cube([-0.28, p2[1] - 0.26, p2[2] - 2.15], [0.28, p2[1] + 0.26, p2[2] - 1.05], "proboscis"),
        ],
    })
    bones.append({
        "name": "proboscis_3",
        "parent": "proboscis_2",
        "pivot": p3,
        "rotation": [108.0, 0.0, 0.0],
        "cubes": [
            cube([-0.24, p3[1] - 0.23, p3[2] - 0.98], [0.24, p3[1] + 0.23, p3[2] + 0.12], "proboscis"),
            cube([-0.20, p3[1] - 0.19, p3[2] - 1.78], [0.20, p3[1] + 0.19, p3[2] - 0.90], "proboscis"),
            # Tiny inner spiral curl tip (adds classic watch-spring coil finish!)
            cube([-0.16, p3[1] + 0.04, p3[2] - 2.02], [0.16, p3[1] + 0.48, p3[2] - 1.56], "proboscis"),
        ],
    })

    # =========================================================================
    # 3. PLUMP BANDED BEE-MIMIC TORPEDO ABDOMEN (3 Articulated Bones + Anal Tail Tuft)
    # =========================================================================
    ab1_piv = [0.0, y_belly + 3.45, -0.10]
    ab1_cubes = []
    smooth_ring_z(ab1_cubes, -0.60, +1.75, y_belly + 3.48, 4.20, 3.38, "ab_gold", detail=3, jitter=0.1)
    smooth_ring_z(ab1_cubes, +1.60, +3.50, y_belly + 3.42, 4.26, 3.40, "ab_band", detail=3, jitter=0.2)
    smooth_ring_z(ab1_cubes, +3.35, +5.70, y_belly + 3.34, 4.18, 3.30, "ab_gold", detail=3, jitter=0.3)
    smooth_ring_z(ab1_cubes, +5.55, +7.30, y_belly + 3.24, 3.98, 3.12, "ab_band", detail=3, jitter=0.4)
    ab1_cubes.append(cube([-2.30, y_belly - 0.02, -0.15], [2.30, y_belly + 0.72, +7.05], "ab_belly"))

    bones.append({
        "name": "abdomen_1",
        "parent": "body",
        "pivot": ab1_piv,
        "rotation": [-3.0, 0.0, 0.0],
        "cubes": ab1_cubes,
    })

    ab2_piv = [0.0, y_belly + 3.18, +6.95]
    ab2_cubes = []
    smooth_ring_z(ab2_cubes, +6.70, +9.10, y_belly + 3.12, 3.76, 2.94, "ab_gold", detail=3, jitter=0.5)
    smooth_ring_z(ab2_cubes, +8.95, +10.80, y_belly + 2.98, 3.46, 2.70, "ab_band", detail=3, jitter=0.6)
    smooth_ring_z(ab2_cubes, +10.65, +13.00, y_belly + 2.84, 3.08, 2.40, "ab_gold", detail=3, jitter=0.7)
    smooth_ring_z(ab2_cubes, +12.85, +14.45, y_belly + 2.70, 2.66, 2.10, "ab_band", detail=2, jitter=0.8)
    ab2_cubes.append(cube([-1.70, y_belly + 0.34, +6.90], [1.70, y_belly + 0.96, +14.15], "ab_belly"))

    bones.append({
        "name": "abdomen_2",
        "parent": "abdomen_1",
        "pivot": ab2_piv,
        "rotation": [-3.5, 0.0, 0.0],
        "cubes": ab2_cubes,
    })

    ab3_piv = [0.0, y_belly + 2.66, +14.10]
    ab3_cubes = []
    smooth_ring_z(ab3_cubes, +13.90, +16.20, y_belly + 2.58, 2.24, 1.78, "ab_gold", detail=2, jitter=0.9)
    smooth_ring_z(ab3_cubes, +16.05, +17.90, y_belly + 2.46, 1.66, 1.32, "ab_band", detail=2, jitter=1.0)
    ab3_cubes.append(cube([-1.05, y_belly + 1.48, +17.75], [1.05, y_belly + 3.22, +19.55], "ab_gold"))
    # Sculpted 3-part velvety hawkmoth anal tail tuft!
    ab3_cubes.append(cube([-0.68, y_belly + 1.66, +19.45], [0.68, y_belly + 3.02, +20.65], "ab_band"))
    ab3_cubes.append(cube([-0.38, y_belly + 1.92, +20.52], [0.38, y_belly + 2.76, +21.48], "ab_tuft"))
    for s in (-1, 1):
        ab3_cubes.append(box_along_x(
            s, 0.38, 0.94, y_belly + 1.82, y_belly + 2.84, +19.35, +20.92, "ab_tuft",
        ))

    bones.append({
        "name": "abdomen_3",
        "parent": "abdomen_2",
        "pivot": ab3_piv,
        "rotation": [-3.0, 0.0, 0.0],
        "cubes": ab3_cubes,
    })

    # =========================================================================
    # 4. SOLID STEPPED-VOXEL 4-WING SYSTEM + 3D VENATION SPARS & SCALLOPED FRINGES
    #    Total wingspan = 2 * (4.15 + 28.05) = 64.40 px = 0.604 blocks!
    # =========================================================================
    for s, side in ((1, "l"), (-1, "r")):
        # --- FOREWING (Inner + Outer Tip): broad swept blade + costal spar + median vein + trailing fringe ---
        fw_piv = [s * 4.15, y_belly + 7.10, -7.85]
        fw_in_strips = [
            ( 0.00,  2.60, -1.00, +7.60, 0.96, 0.00),
            ( 2.60,  5.20, -0.75, +8.45, 0.92, 0.05),
            ( 5.20,  7.85, -0.45, +9.15, 0.88, 0.10),
            ( 7.85, 10.50, -0.10, +9.55, 0.84, 0.15),
            (10.50, 13.15, +0.30, +9.75, 0.80, 0.20),
            (13.15, 15.70, +0.75, +9.65, 0.76, 0.25),
        ]
        fw_in_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate(fw_in_strips):
            dy = (idx % 2) * 0.018
            y0 = fw_piv[1] - yd - th + dy
            y1 = fw_piv[1] - yd + dy
            u0p = u0 - (0.06 if idx > 0 else 0.0)
            ax0 = fw_piv[0] + s * u0p
            ax1 = fw_piv[0] + s * u1
            fw_in_world.append(cube(
                [min(ax0, ax1), y0, fw_piv[2] + zl],
                [max(ax0, ax1), y1, fw_piv[2] + zt],
                "wing_fore_in",
            ))
            # Chunky leading-edge costal spar
            if idx < 5:
                sw = 1.65 - idx * 0.08
                fw_in_world.append(cube(
                    [min(ax0, ax1) + 0.02, y0 - 0.12, fw_piv[2] + zl - 0.06],
                    [max(ax0, ax1) - 0.02, y1 + 0.15, fw_piv[2] + zl + sw],
                    "wing_spar",
                ))
            # Stage 2: Subtle proud 3D median wing vein rib (gives tactile sculpted contour in angled light!)
            if idx in (1, 2, 3, 4):
                vz = zl + (zt - zl) * 0.42
                fw_in_world.append(cube(
                    [min(ax0, ax1) + 0.06, y1 - 0.14, fw_piv[2] + vz - 0.42],
                    [max(ax0, ax1) - 0.06, y1 + 0.11, fw_piv[2] + vz + 0.42],
                    "wing_vein",
                ))
            # Stage 2: Stepped scalloped trailing-edge fringe scale tufts on outer inner strips!
            if idx in (2, 4, 5):
                fw_in_world.append(cube(
                    [min(ax0, ax1) + 0.22, y0 + 0.14, fw_piv[2] + zt - 0.15],
                    [max(ax0, ax1) - 0.22, y1 - 0.14, fw_piv[2] + zt + 0.52],
                    "wing_fringe",
                ))

        bones.append({
            "name": f"forewing_{side}",
            "parent": "body",
            "pivot": fw_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": fw_in_world,
        })

        # Forewing Outer Tip (u = 15.60 .. 28.05 px: sculpted pointed apex + scalloped margin!)
        fwt_piv = [fw_piv[0] + s * 15.60, fw_piv[1] - 0.25, fw_piv[2] + 1.45]
        fw_out_strips = [
            ( 0.00,  2.45, -0.25, +7.85, 0.72, 0.00),
            ( 2.45,  4.90, +0.25, +7.35, 0.68, 0.05),
            ( 4.90,  7.35, +0.85, +6.65, 0.64, 0.10),
            ( 7.35,  9.65, +1.50, +5.80, 0.60, 0.15),
            ( 9.65, 11.35, +2.20, +4.95, 0.56, 0.19),
            (11.35, 12.45, +2.85, +4.35, 0.50, 0.23),
        ]
        fw_out_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate(fw_out_strips):
            dy = (idx % 2) * 0.018
            y0 = fwt_piv[1] - yd - th + dy
            y1 = fwt_piv[1] - yd + dy
            u0p = u0 - (0.06 if idx > 0 else 0.0)
            ax0 = fwt_piv[0] + s * u0p
            ax1 = fwt_piv[0] + s * u1
            fw_out_world.append(cube(
                [min(ax0, ax1), y0, fwt_piv[2] + zl],
                [max(ax0, ax1), y1, fwt_piv[2] + zt],
                "wing_fore_out",
            ))
            if idx < 3:
                sw = 1.22 - idx * 0.12
                fw_out_world.append(cube(
                    [min(ax0, ax1) + 0.02, y0 - 0.10, fwt_piv[2] + zl - 0.05],
                    [max(ax0, ax1) - 0.02, y1 + 0.12, fwt_piv[2] + zl + sw],
                    "wing_spar",
                ))
            if idx in (1, 3):
                fw_out_world.append(cube(
                    [min(ax0, ax1) + 0.20, y0 + 0.12, fwt_piv[2] + zt - 0.14],
                    [max(ax0, ax1) - 0.20, y1 - 0.12, fwt_piv[2] + zt + 0.44],
                    "wing_fringe",
                ))

        bones.append({
            "name": f"forewing_{side}_tip",
            "parent": f"forewing_{side}",
            "pivot": fwt_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": fw_out_world,
        })

        # --- HINDWING (Inner + Outer Tip): plump golden-saffron fan + scalloped warm fringe! ---
        hw_piv = [s * 3.80, y_belly + 5.88, -2.55]
        hw_in_strips = [
            ( 0.00,  2.45, -0.35, +8.45, 0.72, 0.00),
            ( 2.45,  4.95, +0.05, +9.45, 0.70, 0.04),
            ( 4.95,  7.55, +0.55, +9.95, 0.68, 0.08),
            ( 7.55, 10.20, +1.10, +9.65, 0.64, 0.12),
        ]
        hw_in_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate(hw_in_strips):
            dy = (idx % 2) * 0.018
            y0 = hw_piv[1] - yd - th + dy
            y1 = hw_piv[1] - yd + dy
            u0p = u0 - (0.06 if idx > 0 else 0.0)
            ax0 = hw_piv[0] + s * u0p
            ax1 = hw_piv[0] + s * u1
            hw_in_world.append(cube(
                [min(ax0, ax1), y0, hw_piv[2] + zl],
                [max(ax0, ax1), y1, hw_piv[2] + zt],
                "wing_hind_in",
            ))
            # Stage 2: Scalloped golden fringe tabs along trailing hindwing margin!
            if idx in (1, 2, 3):
                hw_in_world.append(cube(
                    [min(ax0, ax1) + 0.24, y0 + 0.12, hw_piv[2] + zt - 0.12],
                    [max(ax0, ax1) - 0.24, y1 - 0.12, hw_piv[2] + zt + 0.44],
                    "wing_hind_tip",
                ))

        bones.append({
            "name": f"hindwing_{side}",
            "parent": "body",
            "pivot": hw_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": hw_in_world,
        })

        hwt_piv = [hw_piv[0] + s * 10.10, hw_piv[1] - 0.12, hw_piv[2] + 1.80]
        hw_out_strips = [
            ( 0.00,  2.35, -0.15, +7.25, 0.60, 0.00),
            ( 2.35,  4.75, +0.55, +6.30, 0.56, 0.04),
            ( 4.75,  6.95, +1.35, +5.10, 0.52, 0.08),
            ( 6.95,  8.70, +2.15, +3.95, 0.48, 0.12),
        ]
        hw_out_world = []
        for idx, (u0, u1, zl, zt, th, yd) in enumerate(hw_out_strips):
            dy = (idx % 2) * 0.018
            y0 = hwt_piv[1] - yd - th + dy
            y1 = hwt_piv[1] - yd + dy
            u0p = u0 - (0.06 if idx > 0 else 0.0)
            ax0 = hwt_piv[0] + s * u0p
            ax1 = hwt_piv[0] + s * u1
            hw_out_world.append(cube(
                [min(ax0, ax1), y0, hwt_piv[2] + zl],
                [max(ax0, ax1), y1, hwt_piv[2] + zt],
                "wing_hind_out",
            ))
            if idx in (0, 2):
                hw_out_world.append(cube(
                    [min(ax0, ax1) + 0.20, y0 + 0.10, hwt_piv[2] + zt - 0.10],
                    [max(ax0, ax1) - 0.20, y1 - 0.10, hwt_piv[2] + zt + 0.38],
                    "wing_hind_tip",
                ))

        bones.append({
            "name": f"hindwing_{side}_tip",
            "parent": f"hindwing_{side}",
            "pivot": hwt_piv,
            "rotation": [0.0, 0.0, 0.0],
            "cubes": hw_out_world,
        })

    # =========================================================================
    # 5. SIX STURDY FURRY HAWKMOTH LEGS + PAIRED TIBIAL SPURS (Exact y = 0.000!)
    #    Named leg_l1..r3 so it plugs directly into shared SixLegRig (Prey Batch 1 & 2 standard).
    # =========================================================================
    leg_specs = [
        (1, 2.35, y_belly + 0.62, -8.90, 6.20, -13.60, 0.42, y_belly + 0.95, 0.76, 2.25, 0.68, 0.56, 0.40, 0),
        (2, 2.85, y_belly + 0.55, -5.20, 8.60,  -5.50, 0.44, y_belly + 0.85, 0.77, 2.25, 0.72, 0.58, 0.42, 1),
        (3, 2.65, y_belly + 0.52, -1.55, 7.60,  +3.80, 0.44, y_belly + 0.80, 0.78, 2.20, 0.74, 0.60, 0.42, 1),
    ]
    for s, side in ((1, "l"), (-1, "r")):
        for idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rta, spurs in leg_specs:
            leg_bones = radial_leg_3(
                prefix=f"leg_{side}{idx}",
                s=s,
                parent="body",
                hip=(s * hx, hy, hz),
                foot_xz=(s * fx, fz),
                knee_frac=kf, knee_y=ky,
                ankle_frac=af, ankle_y=ay,
                r_femur=rf, r_tibia=rt, r_tarsus=rta,
                femur_swell=1.14,
                tibia_broad=1.10,
                tibia_spines=0,
                foot_y=0.0,
            )
            # Stage 2: Subtle iconic hawkmoth tibial spur nub on mid & hind legs (safely above y=0!)
            if spurs:
                tib = leg_bones[1]
                tp = tib["pivot"]
                u_spur = s * 2.55
                tib["cubes"].append(cube(
                    [min(tp[0] + u_spur, tp[0] + u_spur + s * 0.55), tp[1] - 0.88, tp[2] - 0.22],
                    [max(tp[0] + u_spur, tp[0] + u_spur + s * 0.55), tp[1] - 0.42, tp[2] + 0.22],
                    "leg_spur",
                ))
            bones.extend(leg_bones)

    return bones


def _vhash(ix, iy, iz):
    return hash3(int(ix), int(iy), int(iz))


def make_paint_moth(variant="savanna_gold"):
    """Stage 3 Full 1:1 Pixel-Art Painter for African Death's-Head Hawk Moth (both coats!).

    Features:
      - Tactile directional fur-scale striations & carved orbital AO on the 32-cube 3D relief skull.
      - Continuous mirrored whole-wing camo-bark marbling, wavy fascia bands & cream discal dot on forewings.
      - Continuous organic curved jagged charcoal-black chevron bands across radiant saffron hindwings.
      - Warm golden-buff underside matching the inspiration sheet's Bottom View.
      - Glossy dark compound eyes with crisp moonlight specular glint, clean furry face (NO face skull!).
      - Plump gold/charcoal bee-mimic abdomen with powdery steel-blue central dorsal stripe.
    """
    pal = PAINT_PALETTES[variant]

    def paint(box, face, x, y, z):
        part = box.get("_part", "")
        o, sz = box["origin"], box["size"]
        # Crisp voxel-art pixel coordinates (~0.5-0.75 px texel clusters for clean Minecraft pixel feel!)
        qx = math.floor(abs(x) * 1.55)
        qy = math.floor(y * 1.55)
        qz = math.floor(z * 1.55)
        h0 = _vhash(qx, qy, qz)
        h_fur = _vhash(math.floor(abs(x) * 3.0), math.floor(y * 1.2), math.floor(z * 0.9))

        f_mul = {
            "up":    1.07,
            "down":  0.76,
            "north": 0.98,
            "south": 0.90,
            "east":  0.96,
            "west":  0.93,
        }.get(face, 1.0)

        # ---------------------------------------------------------------------
        # 1. 3D SCULPTED RELIEF THORAX SKULL (Plush fur striations + orbital AO!)
        # ---------------------------------------------------------------------
        if part == "skull_bed":
            # Pitch-velvet recessed eye socket, nasal cavity & teeth-groove floor
            c = shade(pal["skull_bed"], (0.90 + 0.18 * h_fur) * (0.92 if face == "up" else 0.84))
            return clamp_rgb(c)

        if part in ("skull_crown", "skull_bone", "skull_brow", "skull_jaw", "skull_tuft"):
            base = pal[part]
            # Subtle directional velvet fur-scale micro-grain along Z (plush moth scales, never flat plastic!)
            fur_var = 0.93 + 0.13 * h_fur
            if face == "up":
                # Gentle cranium zenith brightening + warm tawny-ochre fade near lower edges
                c = mix(base, pal["skull_crown"], 0.16) if part == "skull_bone" and z < -7.2 else base
                # Subtle organic scale-pile shading along the cranium dome & cheekbones
                if part in ("skull_crown", "skull_bone") and abs(x) > 1.85 and -6.2 < z < -4.2:
                    c = mix(c, pal["skull_brow"], 0.25)
                c = shade(c, 1.06 * fur_var)
            else:
                # Built-in relief AO on vertical sculpted walls so eye orbits, nose & teeth POP deeply!
                wall_ao = 0.78 if part != "skull_tuft" else 0.84
                c = mix(base, pal["skull_brow"], 0.32)
                c = shade(c, wall_ao * fur_var)
            return clamp_rgb(c)

        # ---------------------------------------------------------------------
        # 2. DARK VELVET THORAX, NECK RUFF & PATAGIA SHOULDER CAPES
        # ---------------------------------------------------------------------
        if part in ("thorax_core", "thorax_cape", "thorax_ruff", "thorax_collar", "wing_mount"):
            c = mix(pal["thorax_dark"], pal["thorax_mid"], 0.35 + 0.55 * h_fur)
            # Subtle real-moth dusty blue-slate velvet sheen along outer patagia shoulder capes!
            if part == "thorax_cape" and face in ("up", "east", "west") and abs(x) > 3.55:
                if _vhash(math.floor(abs(x) * 2.2), 11, math.floor(z * 1.1)) > 0.62:
                    c = mix(c, pal["thorax_sheen"], 0.42)
            # Warm subtle ochre collar dusting right along the front neck ruff rim
            if part == "thorax_ruff" and face in ("up", "north") and z < -10.35:
                c = mix(c, pal["thorax_warm"], 0.38 * h0)
            return clamp_rgb(shade(c, f_mul))

        if part == "thorax_belly":
            c = mix(pal["thorax_belly"], pal["thorax_warm"], 0.35 + 0.45 * h_fur)
            return clamp_rgb(shade(c, f_mul))

        # ---------------------------------------------------------------------
        # 3. CLEAN VELVET MOTH HEAD (NO FACE SKULL!), GLOSSY EYES, ANTENNAE & PROBOSCIS
        # ---------------------------------------------------------------------
        if part == "head_core":
            c = mix(pal["head_dark"], pal["head_mid"], 0.30 + 0.55 * h_fur)
            return clamp_rgb(shade(c, f_mul))

        if part == "head_collar":
            # Crisp warm-buff brow/collar accent band matching the bottom-center close-up!
            c = mix(pal["head_collar"], pal["skull_bone"], 0.25 * h0)
            return clamp_rgb(shade(c, f_mul * (0.94 + 0.10 * h_fur)))

        if part in ("head_palp", "head_palp_tip"):
            c = mix(pal["head_palp"], pal["head_palp_hi"], (0.55 if part == "head_palp_tip" else 0.25) + 0.35 * h_fur)
            return clamp_rgb(shade(c, f_mul))

        if part == "eye_rim":
            return clamp_rgb(shade(pal["eye_rim"], f_mul * (0.92 + 0.14 * h0)))

        if part == "eye":
            # Glossy dark obsidian-plum compound eye with subtle facet shimmer + crisp 2px moonlight catchlight!
            c = shade(pal["eye_base"], 0.90 + 0.22 * _vhash(math.floor(x * 4), math.floor(y * 4), math.floor(z * 4)))
            if face in ("east", "west", "north") and abs(x) > 4.18 and 9.10 < y < 9.54 and -13.25 < z < -12.78:
                c = mix(c, pal["eye_glint"], 0.85)
            return clamp_rgb(c)

        if part == "antenna":
            # Subtle dark/chocolate ringed antenna segments
            ring = 1 if int(math.floor(abs(z) * 1.4)) % 2 == 0 else 0
            c = pal["ant_dark"] if ring else pal["ant_ring"]
            return clamp_rgb(shade(c, f_mul * (0.94 + 0.10 * h0)))

        if part == "antenna_tip":
            c = mix(pal["ant_tip"], pal["skull_crown"], 0.20 * h0)
            return clamp_rgb(shade(c, f_mul))

        if part == "proboscis":
            # Burnished copper-russet coiled tongue with crisp transverse watch-spring banding!
            ring = 1 if int(math.floor((abs(z) + y) * 2.2)) % 2 == 0 else 0
            c = pal["prob_base"] if ring else mix(pal["prob_base"], pal["prob_dark"], 0.55)
            return clamp_rgb(shade(c, f_mul * (0.94 + 0.12 * h0)))

        # ---------------------------------------------------------------------
        # 4. PLUMP BEE-MIMIC BANDED ABDOMEN + POWDERY STEEL-BLUE DORSAL STRIPE
        # ---------------------------------------------------------------------
        if part in ("ab_gold", "ab_band"):
            # Flush powdery steel-blue dorsal center stripe running down the back midline!
            if face == "up" and abs(x) < 1.32 and z < 17.6:
                if abs(x) > 1.08:
                    # Crisp dark velvet pinstripe edging the blue dorsal band
                    c = pal["ab_band"]
                else:
                    c = mix(pal["ab_stripe"], pal["ab_stripe_hi"], 0.30 + 0.55 * h_fur)
                return clamp_rgb(shade(c, f_mul))
            if part == "ab_gold":
                # Rich warm saffron-gold ring deepening slightly to honey-amber along segment edges
                t_seg = (z - o[2]) / max(1e-4, sz[2])
                edge = abs(t_seg - 0.5) * 2.0
                c = mix(pal["ab_gold"], pal["ab_gold_deep"], 0.38 * edge + 0.18 * h_fur)
                return clamp_rgb(shade(c, f_mul))
            else:
                c = mix(pal["ab_band"], pal["thorax_mid"], 0.25 * h_fur)
                return clamp_rgb(shade(c, f_mul))

        if part == "ab_belly":
            # Warm creamy-gold underside with subtle dark segment ticks (Bottom View reference!)
            tick = 1 if int(math.floor((z + 0.6) * 0.52)) % 2 == 1 and (z - math.floor(z)) > 0.55 else 0
            c = mix(pal["ab_belly"], pal["ab_belly_tick"], 0.45 if tick else 0.12 * h_fur)
            return clamp_rgb(shade(c, f_mul))

        if part == "ab_tuft":
            c = mix(pal["ab_tuft"], pal["thorax_sheen"], 0.30 * h_fur)
            return clamp_rgb(shade(c, f_mul))

        # ---------------------------------------------------------------------
        # 5. STEPPED-VOXEL FOREWINGS (Chunky Minecraft Camo-Bark Marbling + Discal Dot!)
        # ---------------------------------------------------------------------
        if part in ("wing_fore_in", "wing_fore_out", "wing_spar", "wing_vein", "wing_fringe"):
            ax = abs(x)
            su = max(0.0, min(1.0, (ax - 4.15) / 28.05))
            z_lead = -8.85 + 5.30 * su
            chord = max(1.6, 9.45 * (1.0 - 0.68 * max(0.0, su - 0.46)))
            sv = max(0.0, min(1.0, (z - z_lead) / chord))

            # Ventral (underside) matches Bottom View: warm golden-buff w/ smoky outer shadow & dark band!
            if face == "down":
                c = pal["fw_under"]
                if su > 0.74:
                    c = mix(c, pal["fw_under_dark"], min(1.0, (su - 0.74) * 3.8))
                elif 0.44 < su + 0.08 * math.sin(sv * 6.0) < 0.56:
                    c = mix(c, pal["fw_under_dark"], 0.65)
                if sv < 0.16:
                    c = mix(c, pal["fw_under_dark"], 0.45)
                return clamp_rgb(shade(c, 0.90 + 0.10 * h0))

            # Crisp quantized pixel-mosaic grid (~0.65 px cells) for authentic Minecraft pixel-art bark!
            mx = math.floor(ax * 1.48)
            mz = math.floor(z * 1.48)
            m1 = _vhash(mx, 7, mz)
            m2 = _vhash(math.floor(ax * 0.78), 19, math.floor(z * 0.78))

            if part == "wing_fringe":
                # Checkered dark-chocolate & warm-buff scalloped trailing fringe!
                chk = (int(math.floor(ax * 0.95)) % 2) == 0
                c = pal["fw_buff"] if chk else pal["fw_dark"]
                return clamp_rgb(shade(c, f_mul * (0.94 + 0.10 * m1)))

            if part == "wing_spar":
                # Dark espresso-bark costal spar near thorax (frames skull cleanly!), ochre/russet dashes further out!
                dash = _vhash(math.floor(ax * 0.85), 31, 3)
                if su < 0.20:
                    c = pal["fw_dark"] if dash < 0.72 else pal["fw_espresso"]
                else:
                    c = pal["fw_dark"] if dash < 0.62 else (pal["fw_russet"] if dash < 0.86 else pal["fw_ochre"])
                return clamp_rgb(shade(c, f_mul * (0.92 + 0.14 * m1)))

            # Dorsal & side forewing bark-camo tapestry:
            c = pal["fw_dark"] if m1 < 0.42 else pal["fw_espresso"]

            # Warm mottled russet-orange & tawny-ochre camo blotches (iconic Hero Shot look!)
            if m2 > 0.46:
                c = mix(c, pal["fw_russet"], 0.78 if m1 > 0.35 else 0.45)
            if m2 > 0.66 and m1 > 0.45 and 0.14 < su < 0.84:
                c = mix(c, pal["fw_ochre"], 0.75)

            # Wavy sub-basal dusty-ash/buff transverse zigzag band (~22% span)
            band1 = abs(su - (0.21 + 0.055 * math.sin(sv * 9.5)))
            if band1 < 0.048 and sv > 0.14:
                c = pal["fw_buff"] if m1 > 0.52 else pal["fw_ash"]

            # Bold wavy mottled ochre-and-cream postmedial fascia (~62% span — stars in Tented Rest!)
            band2 = abs(su - (0.61 + 0.055 * math.sin(sv * 11.5 + 0.8)))
            if band2 < 0.068:
                if band2 < 0.028 and m1 > 0.36:
                    c = pal["fw_buff"]
                else:
                    c = pal["fw_ochre"] if m1 > 0.38 else pal["fw_russet"]

            # Smoky dark-charcoal apical tip with crisp pale ash submarginal flecks (su > 0.78)
            if su > 0.78:
                c = mix(c, pal["fw_dark"], 0.55)
                if 0.83 < su < 0.90 and m1 > 0.72:
                    c = pal["fw_ash"]

            # Raised median vein highlights
            if part == "wing_vein":
                c = mix(c, pal["fw_ochre"] if m1 > 0.45 else pal["fw_espresso"], 0.40)

            # ICONIC TINY CRISP CREAM DISCAL SPOT (real Acherontia atropos hallmark!)
            if face == "up" and abs(su - 0.41) < 0.036 and abs(sv - 0.34) < 0.085:
                d_dot = math.hypot((su - 0.41) / 0.022, (sv - 0.34) / 0.055)
                if d_dot < 1.0:
                    c = pal["fw_dot"]
                elif d_dot < 1.65:
                    c = pal["fw_dark"]

            return clamp_rgb(shade(c, f_mul * (0.94 + 0.10 * m1)))

        # ---------------------------------------------------------------------
        # 6. BRIGHT GOLDEN-SAFFRON HINDWINGS + JAGGED CHARCOAL CHEVRON BANDS!
        # ---------------------------------------------------------------------
        if part in ("wing_hind_in", "wing_hind_out", "wing_hind_tip"):
            ax = abs(x)
            hu = max(0.0, min(1.0, (ax - 3.80) / 18.80))
            z_hl = -2.90 + 4.30 * hu
            h_chord = max(1.6, 9.25 * (1.0 - 0.62 * max(0.0, hu - 0.38)))
            hv = max(0.0, min(1.0, (z - z_hl) / h_chord))

            if part == "wing_hind_tip":
                # Warm bright golden scalloped hindwing fringe with tiny dark charcoal vein ticks!
                tick = (int(math.floor(ax * 1.15)) % 3) == 0 and hv > 0.88
                c = pal["hw_band"] if tick else pal["hw_fringe"]
                return clamp_rgb(shade(c, f_mul * (0.94 + 0.10 * h0)))

            # Continuous curved + jagged chevron bands flowing seamlessly across all 8 stepped strips!
            zig1 = 0.045 * math.sin(hu * 20.0)
            zig2 = 0.055 * math.sin(hu * 28.0 + 1.1)
            b1_center = 0.43 - 0.08 * hu + zig1
            b2_center = 0.77 - 0.07 * hu + zig2
            in_b1 = abs(hv - b1_center) < (0.078 - 0.018 * hu) and 0.06 < hu < 0.88
            in_b2 = abs(hv - b2_center) < (0.092 - 0.015 * hu) and 0.04 < hu < 0.94

            if face == "down":
                c = pal["hw_under"]
                if in_b1 or in_b2:
                    c = mix(c, pal["hw_band"], 0.72)
                return clamp_rgb(shade(c, 0.92 + 0.08 * h0))

            # Radiant dorsal saffron-gold deepening to warm honey-amber near wing root!
            c = mix(pal["hw_amber"], pal["hw_gold"], min(1.0, hu * 3.5 + 0.25))
            # Subtle radiating wing-vein warmth
            if _vhash(math.floor(ax * 1.5), 41, math.floor(z * 1.5)) > 0.72:
                c = mix(c, pal["hw_fringe"], 0.28)
            if in_b1 or in_b2:
                c = mix(pal["hw_band"], pal["thorax_mid"], 0.16 * h0)
            return clamp_rgb(shade(c, f_mul * (0.95 + 0.08 * h0)))

        # ---------------------------------------------------------------------
        # 7. SIX STURDY FURRY LEGS + GOLDEN JOINT RINGS & TIBIAL SPURS
        # ---------------------------------------------------------------------
        if part in ("leg_coxa", "leg_femur", "leg_tibia", "leg_tarsus"):
            c = mix(pal["leg_dark"], pal["leg_mid"], (0.55 if part == "leg_femur" else 0.25) + 0.35 * h_fur)
            return clamp_rgb(shade(c, f_mul))
        if part == "leg_joint":
            return clamp_rgb(shade(pal["leg_joint"], f_mul * (0.94 + 0.12 * h0)))
        if part == "leg_spur":
            return clamp_rgb(shade(pal["leg_spur"], f_mul * (0.94 + 0.12 * h0)))

        return clamp_rgb(shade((128, 118, 110), f_mul))

    return paint


def paint_moth(box, face, x, y, z):
    """Default painter entry point (uses current VARIANT)."""
    return make_paint_moth(VARIANT)(box, face, x, y, z)


def build_model(look=WORKSHOP_LOOK, variant=VARIANT):
    """Builds geometry + painted texture atlas. Returns (uv_bones, rows, tw, th, stats)."""
    bones = build_bones()
    clashes = face_clashes(bones)
    uv_bones, rows, tw, th = paint_faces(bones, TEXELS, make_paint_moth(variant), world_coords=False)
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
    print(f"African Death's-Head Hawk Moth (Stage 3 Pixel-Art Paint — 3D Relief Skull):")
    print(f"  Bones:   {st['bones']} | Boxes: {st['boxes']} / 300 | Face clashes: {st['clashes']}")
    print(f"  Atlas:   {tw}x{th} px (TEXELS={TEXELS})")
    print(f"  Bounds:  X={st['span_x_px']:.2f} px ({st['span_x_b']:.3f} b) | "
          f"Y={st['height_y_px']:.2f} px ({st['height_y_b']:.3f} b) | "
          f"Z={st['length_z_px']:.2f} px ({st['length_z_b']:.3f} b)")
    print(f"  Ground:  minY = {st['min_y_px']:.4f} px")
