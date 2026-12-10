"""African Giant Water Bug (Lethocerus cordofanus) — Stage 2 Sculpted 3D Detail Builder.

River Apex Aquatic Insect — antcolonies:giant_water_bug (savanna, 'six_legged' family).
Real-photo reference set (no AI image):
  - Dorsal proportions (~2.3:1), pronotum furrow, scutellum, X-crossing hemelytra:
      Belostomatidae_HuntingtonVT (Wikipedia/Wikimedia Commons) & Lichen Labs dorsal
  - Bulging kidney eyes & 3-segment conical dagger rostrum:
      Lichen Labs 8X Dorsal Head close-up
  - Open dome-V hemelytra, milky-translucent veined fan hindwings, amber tergites:
      UF/IFAS EENY-301 wings-spread specimen
  - Real African morphs (Dead-Leaf Olive-Tan & Dark River Mahogany):
      Wikimedia Commons Category:Lethocerus_cordofanus (Tanzania / Zambia / sand 3/4)

Scale: MODEL_SCALE = 0.160 (100.0 model px = 1.0 real block, 1 px = 0.0100 blocks).
Target drawn size (1.0x adult):
  - Core body length:     ~0.500 blocks (~50.0 px from head brow to rear hemelytra tip)
  - Full predator reach:  ~0.616 blocks (~61.6 px including forward-curved raptorial claws & siphons)
  - Oval body width:      ~0.217 blocks (~21.7 px across connexivum rim; ~2.30:1 L:W ratio)
  - Grounded stance span: ~0.445 blocks (~44.5 px across broad splayed swimming oars)
  - Sleek flat thickness: ~0.078 blocks (~7.8 px hull depth; ~0.098b top height above y=0.000)
  - Open 4-wing span:     ~0.765 blocks (~76.5 px tip-to-tip milky fan hindwings)

Stage 2 Sculpted 3D Detail additions (over Stage 1 approved 177-box silhouette):
  1. Recessed orbital eye rims, median vertex keel, tucked sub-ocular antennae, labrum hood & 3-ring conical rostrum
  2. Flared pale lateral pronotum flange, twin anterior calli, midline crease & bossed dark/pale-corner scutellum
  3. Sculpted hemelytron costal beading, claval suture vein, membrane transition rib & overlapping wingtip veins
  4. Mantis-class raptorial forelegs w/ dual ventral clasping lips, armored knee cap, serrated tibia & hooked claw barb
  5. Broad paddle-blade swimming oars w/ dorsal keel spine, knee/ankle banding cuffs, twin swimming claws & 2-tier golden setae fringes
  6. Branching 3D hindwing radial venation spars, sculpted ventral sternite plates & grooved twin breathing straps

Run:
    python tools/giant_water_bug_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, hash3, smooth, paint_faces, face_clashes,
    rot, turn_y, turn_z, mat_mul,
)
from insect_prey_common import (  # noqa: E402
    box_along_x, world_bounds, clamp_rgb,
)

MODEL_SCALE = 0.160  # 100.0 model px = 1.0 real block (1 px = 0.0100 b -> 50 px = 0.500 b!)
TEXELS = 3.0         # Crisp 512x256 / 512x512 RGBA pixel-art + translucent hindwings & 2-tier oar fringes!
WORKSHOP_LOOK = "painted"
COAT = "olive_tan"

COAT_VARIANTS = [
    ("olive_tan", "Dead-Leaf Olive-Tan",  "Common (~65%) · Mottled khaki-olive & umber dead-leaf camo, pale pronotum bands, dark/ochre scutellum, banded tan legs & milky-veined hindwings"),
    ("mahogany",  "Dark River Mahogany",  "Uncommon (~35%) · Tanzania wet-peat mahogany & bronze armor, russet pronotum streaks, smoky obsidian wingtips, chestnut leg bands & glowing amber beak tip"),
]

COAT_PALETTES = {
    "olive_tan": {
        # Warm sunken dead-leaf olive-tan & umber marbling (Wikipedia Lethocerus + sand L. cordofanus)
        "leaf_deep":       (62, 48, 28),     # dark umber leaf marbling & crevices
        "leaf_dark":       (92, 74, 44),     # warm olive-umber shadow base
        "leaf_mid":        (134, 112, 68),   # classic golden-olive dead-leaf midtone
        "leaf_bright":     (166, 142, 88),   # sunlit ochre-khaki leaf crown & stripes
        "leaf_pale":       (198, 174, 118),  # creamy-buff costal border & pronotum flange
        "pron_stripe":     (178, 154, 98),   # twin longitudinal pale tawny pronotum bands
        "pron_groove":     (54, 42, 24),     # deep transverse furrow & midline suture
        "scut_dark":       (68, 52, 30),     # crisp dark-umber scutellum core
        "scut_mid":        (102, 80, 48),    # subtle warm scutellum center ridge
        "scut_corner":     (184, 158, 102),  # bright sandy-ochre anterolateral corner triangles
        "memb_base":       (78, 62, 42),     # smoky warm-brown overlapping wingtip membrane
        "memb_edge":       (54, 42, 28),     # deeper smoky wingtip margin
        "memb_vein":       (42, 32, 20),     # crisp parallel longitudinal wingtip veins
        "memb_cell":       (108, 88, 60),    # subtle translucent-look parchment membrane highlight
        "terg_bright":     (218, 128, 46),   # glowing burnt-amber dorsal tergites (under wings!)
        "terg_mid":        (184, 96, 32),    # rich copper-orange tergite flanks
        "terg_dark":       (118, 56, 20),    # intersegmental dark chestnut dorsal seam
        "spiracle":        (52, 36, 22),     # velvet dark-peat lateral breathing channel
        "belly_pale":      (184, 164, 122),  # clean sandy-buff hydrofoil underside
        "belly_mid":       (154, 134, 96),   # muted olive-cream sternite plate
        "belly_dark":      (108, 90, 60),    # segmental sternite shadow & keel line
        "connex_dark":     (72, 56, 34),     # dark checkered connexivum segment
        "connex_light":    (184, 158, 102),  # bright ochre checkered connexivum band
        "eye_core":        (22, 16, 20),     # glossy obsidian-mahogany kidney compound eye
        "eye_sheen":       (64, 44, 46),     # subtle warm plum-mahogany dome curvature sheen
        "eye_rim":         (74, 58, 36),     # orbital socket rim
        "eye_glint":       (248, 246, 240),  # crisp specular catchlight
        "rost_collar":     (66, 48, 28),     # dark umber conical rostrum collar
        "rost_mid":        (134, 88, 42),    # honey-amber mid rostrum sheath
        "rost_tip":        (222, 132, 38),   # glossy amber-orange piercing dagger tip
        "hind_spar":       (138, 108, 64),   # structural golden-umber costal & radial spars
        "hind_vein":       (156, 126, 78),   # fine radiating wing veins on translucent blade
        "hind_memb":       (236, 240, 232),  # milky-pearl translucent hindwing membrane
        "hind_smoke":      (206, 204, 186),  # warm smoky outer trailing margin
        "leg_dark":        (68, 50, 30),     # dark chocolate transverse leg band
        "leg_mid":         (128, 104, 64),   # warm olive-tan leg chitin
        "leg_band":        (182, 156, 100),  # bright sandy-ochre transverse leg band
        "leg_groove":      (58, 42, 24),     # recessed raptorial switchblade groove
        "leg_claw":        (42, 30, 20),     # glossy dark obsidian hooked claws
        "setae_o_root":    (152, 118, 58),   # outer golden swimming-hair root
        "setae_o_tip":     (236, 206, 128),  # sunlit golden-straw comb fringe tip
        "setae_i_root":    (118, 88, 42),    # deeper 2nd-tier setae root
        "setae_i_tip":     (194, 160, 88),   # deeper 2nd-tier setae tip
        "siphon_dark":     (58, 46, 30),     # twin dark retractable tail breathing straps
        "siphon_tip":      (132, 108, 70),   # hydrofuge snorkel hair tips
    },
    "mahogany": {
        # Tanzania dark glossy wet-peat mahogany & silt-bronze morph (Wikimedia L. cordofanus)
        "leaf_deep":       (34, 22, 18),     # wet-peat obsidian-mahogany shadow
        "leaf_dark":       (56, 36, 26),     # deep roasted chocolate armor base
        "leaf_mid":        (84, 54, 36),     # burnished silt-mahogany midtone
        "leaf_bright":     (116, 76, 46),    # warm bronze-russet crown highlight
        "leaf_pale":       (154, 110, 66),   # muted antique-bronze costal edge & pronotum flange
        "pron_stripe":     (128, 86, 50),    # subtle burnished copper-amber pronotum streaks
        "pron_groove":     (28, 18, 15),     # crisp dark transverse furrow
        "scut_dark":       (38, 24, 19),     # dark glossy espresso scutellum core
        "scut_mid":        (68, 44, 30),     # subtle warm bronze center boss
        "scut_corner":     (138, 94, 56),    # warm russet-amber scutellum corners
        "memb_base":       (46, 34, 28),     # deep smoky obsidian-brown wingtip membrane
        "memb_edge":       (28, 22, 20),     # charcoal-smoky overlapping margin
        "memb_vein":       (20, 15, 14),     # jet-dark parallel wingtip veins
        "memb_cell":       (72, 54, 42),     # subtle warm smoky cell sheen
        "terg_bright":     (206, 98, 34),    # fiery molten-copper dorsal tergites (under wings!)
        "terg_mid":        (158, 68, 24),    # deep burnt-sienna tergite flanks
        "terg_dark":       (88, 36, 16),     # dark mahogany intersegmental dorsal seam
        "spiracle":        (30, 20, 16),     # dark peat lateral breathing channel
        "belly_pale":      (138, 106, 74),   # warm chestnut-buff hydrofoil underside
        "belly_mid":       (108, 80, 54),    # roasted tan sternite plate
        "belly_dark":      (66, 46, 32),     # deep umber sternite crease & keel
        "connex_dark":     (38, 26, 20),     # dark espresso connexivum segment
        "connex_light":    (138, 96, 56),    # warm amber-bronze checkered band
        "eye_core":        (14, 12, 18),     # glossy pitch-obsidian kidney eye
        "eye_sheen":       (50, 42, 56),     # cool plum-slate dome curvature sheen
        "eye_rim":         (48, 32, 24),     # dark mahogany orbital socket rim
        "eye_glint":       (244, 248, 255),  # crisp cool moonlight catchlight
        "rost_collar":     (40, 26, 20),     # dark espresso rostrum collar
        "rost_mid":        (114, 64, 30),    # burnished copper mid beak sheath
        "rost_tip":        (232, 126, 34),   # glowing fiery-amber piercing needle tip!
        "hind_spar":       (94, 64, 38),     # dark chestnut structural wing spars
        "hind_vein":       (120, 86, 52),    # warm chestnut radiating wing veins
        "hind_memb":       (226, 222, 210),  # smoky champagne-ivory translucent hindwing
        "hind_smoke":      (176, 166, 148),  # dusky trailing wing margin
        "leg_dark":        (38, 25, 20),     # dark chocolate transverse leg band
        "leg_mid":         (82, 54, 36),     # mahogany leg chitin
        "leg_band":        (144, 102, 60),   # warm chestnut-ochre transverse leg bands
        "leg_groove":      (32, 20, 16),     # recessed raptorial switchblade groove
        "leg_claw":        (24, 16, 15),     # jet-obsidian hooked claws
        "setae_o_root":    (128, 86, 38),    # antique honey-gold setae root
        "setae_o_tip":     (218, 174, 92),   # warm antique-gold swimming fringe tip
        "setae_i_root":    (96, 62, 26),     # deeper bronze-gold 2nd-tier root
        "setae_i_tip":     (176, 132, 64),   # deeper 2nd-tier tip
        "siphon_dark":     (34, 24, 20),     # dark mahogany breathing straps
        "siphon_tip":      (104, 74, 46),    # bronze hydrofuge snorkel tips
    },
}

# Rich Stage 2 Studio-Clay Anatomical Palette (makes every sculpted rib, flange, vein & joint pop clearly!)
PLAIN_PALETTE = {
    "hull_belly":       (162, 142, 106),  # warm sandy-ochre hydrofoil ventral hull
    "hull_sternite":    (144, 124, 88),   # sculpted ventral sternite ridge plates
    "hull_keel":        (126, 106, 72),   # central ventral boat-keel
    "connexivum":       (118, 96, 62),    # flat lateral banded rim skirt around abdomen
    "connex_notch":     (168, 142, 92),   # pale ochre segmental connexivum bands
    "tergite_amber":    (204, 118, 48),   # burnt-amber dorsal abdomen (100% hidden under closed wings!)
    "tergite_rib":      (152, 76, 28),    # darker intersegmental dorsal tergite ridges
    "spiracle_wall":    (74, 52, 34),     # recessed lateral air-channel ledge beneath closed wings
    "pronotum":         (134, 112, 76),   # trapezoidal olive-tan pronotum shield
    "pronotum_callus":  (148, 124, 84),   # gently raised anterior muscular pronotum calli
    "pronotum_flange":  (174, 150, 102),  # pale flared lateral pronotum bevel rim
    "pronotum_rear":    (118, 98, 66),    # posterior pronotum lobe behind transverse furrow
    "pronotum_groove":  (78, 62, 40),     # transverse pronotum crease & midline suture
    "scutellum":        (96, 76, 48),     # crisp dark-umber triangular scutellum center
    "scutellum_corner": (166, 142, 94),   # iconic pale-ochre anterolateral scutellum corner pads
    "head":             (126, 104, 70),   # recessed triangular forehead / vertex
    "head_keel":        (148, 124, 84),   # median forehead ridge & labrum beak-hood
    "eye_rim":          (86, 68, 46),     # sculpted orbital socket rim framing kidney eye
    "eye":              (22, 16, 20),     # huge glossy pitch-mahogany kidney compound eyes
    "eye_glint":        (242, 238, 232),  # crisp specular catchlight
    "antenna":          (82, 62, 40),     # tiny tucked sub-ocular antennae
    "rostrum_collar":   (76, 56, 36),     # thickened conical beak basal ring
    "rostrum_base":     (102, 74, 44),    # conical mid rostrum sheath
    "rostrum_tip":      (204, 124, 42),   # glossy amber-orange piercing needle stylet tip
    "corium":           (146, 122, 80),   # leathery anterior hemelytron
    "corium_vein":      (114, 92, 58),    # sculpted claval-corium vein & membrane transition rib
    "corium_rim":       (182, 158, 108),  # pale outer costal beading border of forewing
    "membrane":         (84, 68, 48),     # smoky overlapping posterior wingtip membrane
    "membrane_vein":    (62, 48, 34),     # sculpted longitudinal wingtip veins
    "hindwing_spar":    (142, 114, 72),   # 3D structural costal & branching radial hindwing spars
    "hindwing_memb":    (224, 232, 228),  # milky-translucent fan hindwing blade
    "siphon":           (74, 60, 42),     # twin retractable tail breathing straps
    "siphon_tip":       (118, 96, 64),    # grooved hydrofuge breathing-hair snorkel tips
    "rapt_coxa":        (106, 84, 54),    # muscular foreleg shoulder & elbow knuckle
    "rapt_femur":       (154, 130, 86),   # massive raptorial bicep femur
    "rapt_lip":         (174, 148, 98),   # raised inner femoral clasping flange
    "rapt_groove":      (84, 64, 38),     # recessed inner switchblade groove along fore-femur
    "rapt_tibia":       (130, 106, 70),   # curved sickle fore-tibia
    "rapt_tooth":       (78, 58, 38),     # serrated inner tibial gripping edge
    "rapt_claw":        (56, 40, 26),     # sharp hooked dark raptorial claw + barb
    "oar_coxa":         (104, 82, 54),    # armored hip/knee/ankle banding cuffs
    "oar_femur":        (140, 116, 76),   # flattened swimming femur
    "oar_tibia":        (124, 100, 64),   # broad paddle-blade tibia
    "oar_spine":        (96, 76, 48),     # dorsal structural oar keel spine
    "oar_tarsus":       (106, 84, 54),    # tapered swimming tarsus blade
    "oar_fringe":       (214, 184, 114),  # outer sunlit golden swimming-hair fringe
    "oar_fringe_in":    (174, 142, 82),   # deeper offset 2nd-tier golden setae under-fringe
}


def _flat_oval_slice(cubes, z0, z1, y_bot, y_top, rx, part_top, part_bot=None, jitter=0.0):
    """Streamlined dorso-ventrally flattened hydrofoil cross-section along Z (0 coplanar clashes)."""
    if part_bot is None:
        part_bot = part_top
    h = y_top - y_bot
    yc = y_bot + h * 0.54
    j = jitter * 0.013
    # Lower keeled boat-hull core
    cubes.append(cube([-rx * 0.56, y_bot + j * 0.4, z0 + j],
                      [ rx * 0.56, yc + 0.08 + j * 0.3, z1 - j], part_bot))
    # Mid broad hydrofoil hull
    ins1 = 0.022 + j
    cubes.append(cube([-rx * 0.85, y_bot + h * 0.16 + j * 0.5, z0 + ins1],
                      [ rx * 0.85, y_top - h * 0.15 - j * 0.3, z1 - ins1], part_bot))
    # Outer beveled connexivum rim waist (widest horizontal contour)
    ins2 = 0.044 + j
    cubes.append(cube([-rx * 1.00, y_bot + h * 0.36 + j * 0.6, z0 + ins2],
                      [ rx * 1.00, y_top - h * 0.28 - j * 0.4, z1 - ins2], part_top))


def _build_raptorial_foreleg(s, hip, y_belly):
    """Stage 2 Sculpted Mantis-Class Raptorial Foreleg (Pair I):
    Massive flattened-oval bicep femur, recessed switchblade groove flanked by raised clasping lips,
    armored knee knuckle, serrated sickle tibia, and curved hooked tarsal claw w/ basal barb.
    """
    side = "l" if s > 0 else "r"
    hx, hy, hz = hip
    kx, ky, kz = s * 11.1, y_belly + 2.25, -26.4
    ax, ay, az = s * 5.9,  y_belly + 1.05, -32.4
    tx, ty, tz = s * 2.5,  0.46,           -30.5  # exact minY ~ 0.000 px on claw bottom!

    dx1, dy1, dz1 = kx - hx, ky - hy, kz - hz
    L1 = math.sqrt(dx1 * dx1 + dy1 * dy1 + dz1 * dz1)
    psi1 = math.degrees(math.atan2(-dz1, s * dx1))
    pitch1 = math.degrees(math.atan2(dy1, math.hypot(dx1, dz1)))
    M1 = mat_mul(turn_y(s * psi1), turn_z(s * pitch1))
    r1_deg = rot(M1)

    def mat_t_vec(M, v):
        return [
            M[0][0] * v[0] + M[1][0] * v[1] + M[2][0] * v[2],
            M[0][1] * v[0] + M[1][1] * v[1] + M[2][1] * v[2],
            M[0][2] * v[0] + M[1][2] * v[1] + M[2][2] * v[2],
        ]

    v2_loc = mat_t_vec(M1, [ax - kx, ay - ky, az - kz])
    L2 = math.sqrt(sum(c * c for c in v2_loc))
    psi2 = math.degrees(math.atan2(-v2_loc[2], s * v2_loc[0]))
    pitch2 = math.degrees(math.atan2(v2_loc[1], math.hypot(v2_loc[0], v2_loc[2])))
    M2_loc = mat_mul(turn_y(s * psi2), turn_z(s * pitch2))
    r2_deg = rot(M2_loc)
    M2_world = mat_mul(M1, M2_loc)

    v3_loc = mat_t_vec(M2_world, [tx - ax, ty - ay, tz - az])
    L3 = math.sqrt(sum(c * c for c in v3_loc))
    psi3 = math.degrees(math.atan2(-v3_loc[2], s * v3_loc[0]))
    pitch3 = math.degrees(math.atan2(v3_loc[1], math.hypot(v3_loc[0], v3_loc[2])))
    M3_loc = mat_mul(turn_y(s * psi3), turn_z(s * pitch3))
    r3_deg = rot(M3_loc)

    p_fem = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tib = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tar = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    ux0 = hx / s
    fem_cubes = [
        # Heavy armored coxa/trochanter shoulder socket
        box_along_x(s, ux0 - 1.05, ux0 + 2.25, hy - 1.15, hy + 1.15, hz - 1.38, hz + 1.38, "rapt_coxa"),
        # Main muscular flattened-oval bicep femur
        box_along_x(s, ux0 + 1.35, ux0 + L1 * 0.74, hy - 1.38, hy + 1.44, hz - 2.38, hz + 2.32, "rapt_femur"),
        # Outer muscular dorsal-lateral swelling ridge
        box_along_x(s, ux0 + 2.35, ux0 + L1 * 0.66, hy - 0.96, hy + 1.72, hz - 1.65, hz + 2.68, "rapt_femur"),
        # Recessed inner clasping switchblade groove
        box_along_x(s, ux0 + 1.95, ux0 + L1 * 0.86, hy - 0.68, hy + 0.74, hz - 2.52, hz - 1.84, "rapt_groove"),
        # Detail #4: Upper & lower raised clasping flange lips framing the groove!
        box_along_x(s, ux0 + 2.15, ux0 + L1 * 0.82, hy + 0.78, hy + 1.24, hz - 2.64, hz - 2.12, "rapt_lip"),
        box_along_x(s, ux0 + 2.20, ux0 + L1 * 0.80, hy - 1.18, hy - 0.74, hz - 2.60, hz - 2.10, "rapt_lip"),
        # Distal tapered femur knee collar
        box_along_x(s, ux0 + L1 * 0.68, ux0 + L1 + 0.65, hy - 1.04, hy + 1.08, hz - 1.44, hz + 1.36, "rapt_femur"),
    ]

    tx0 = (hx + s * L1) / s
    tib_cubes = [
        # Armored elbow/knee joint cap
        box_along_x(s, tx0 - 0.65, tx0 + 1.35, hy - 0.92, hy + 0.92, hz - 0.98, hz + 0.96, "rapt_coxa"),
        # Main curved sickle-blade fore-tibia
        box_along_x(s, tx0 + 0.72, tx0 + L2 * 0.76, hy - 0.78, hy + 0.82, hz - 1.04, hz + 0.92, "rapt_tibia"),
        # Detail #4: Serrated dark inner tibial gripping ridge (locks prey into femoral groove!)
        box_along_x(s, tx0 + 1.15, tx0 + L2 * 0.84, hy - 0.42, hy + 0.44, hz + 0.76, hz + 1.24, "rapt_tooth"),
        # Tapered distal tibia blade + wrist cuff
        box_along_x(s, tx0 + L2 * 0.68, tx0 + L2 + 0.35, hy - 0.60, hy + 0.64, hz - 0.76, hz + 0.72, "rapt_tibia"),
    ]

    cx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        # Robust tarsal claw base
        box_along_x(s, cx0 - 0.35, cx0 + L3 * 0.58, hy - 0.46, hy + 0.48, hz - 0.52, hz + 0.48, "rapt_claw"),
        # Detail #4: Tiny inward hooked gripping barb at mid-tarsus
        box_along_x(s, cx0 + L3 * 0.24, cx0 + L3 * 0.54, hy - 0.34, hy + 0.36, hz + 0.36, hz + 0.74, "rapt_tooth"),
        # Sharp hooked needle-tip raptorial claw (exact y=0.000 rest touch)
        box_along_x(s, cx0 + L3 * 0.48, cx0 + L3 + 0.25, hy - 0.30, hy + 0.32, hz - 0.32, hz + 0.30, "rapt_claw"),
    ]

    return [
        {"name": f"leg_{side}1_femur", "parent": "body", "pivot": p_fem, "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"leg_{side}1_tibia", "parent": f"leg_{side}1_femur", "pivot": p_tib, "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"leg_{side}1_tarsus", "parent": f"leg_{side}1_tibia", "pivot": p_tar, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def _build_paddle_leg(prefix, s, hip, foot_xz, knee_frac, knee_y, ankle_frac, ankle_y,
                      fem_w, fem_h, tib_w, tib_h, tar_w, tar_h, fringe_w, foot_y=0.0):
    """Stage 2 Sculpted Broad Paddle Swimming Oar Leg (Pair II or Pair III):
    Armored joint cuffs, structural dorsal oar spine, 2-tier layered golden setae fringe blades,
    and twin diverging swimming claws grounded cleanly at y = foot_y.
    """
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    r3 = R
    pad_ry = tar_h * 0.74

    y3 = foot_y + pad_ry * 1.15
    for _ in range(4):
        a3_rad = math.radians(abs(math.atan2(y3 - y2, r3 - r2) * 180.0 / math.pi))
        y3 = foot_y + pad_ry * math.cos(a3_rad) + 0.18 * math.sin(a3_rad)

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

    p_fem = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tib = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tar = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    ux0 = hx / s
    fem_cubes = [
        # Coxa hip socket
        box_along_x(s, ux0 - 0.85, ux0 + 1.85, hy - fem_h * 0.92, hy + fem_h * 0.92,
                    hz - fem_w * 0.72, hz + fem_w * 0.72, "oar_coxa"),
        # Broad flattened swimming femur
        box_along_x(s, ux0 + 1.15, ux0 + L1 * 0.86, hy - fem_h, hy + fem_h,
                    hz - fem_w, hz + fem_w, "oar_femur"),
        # Detail #5: Dorsal structural femur ridge
        box_along_x(s, ux0 + 2.00, ux0 + L1 * 0.78, hy + fem_h * 0.78, hy + fem_h * 1.16,
                    hz - fem_w * 0.42, hz + fem_w * 0.42, "oar_spine"),
        # Armored knee cap collar
        box_along_x(s, ux0 + L1 * 0.78, ux0 + L1 + 0.55, hy - fem_h * 0.86, hy + fem_h * 0.88,
                    hz - fem_w * 0.78, hz + fem_w * 0.78, "oar_coxa"),
    ]

    tx0 = (hx + s * L1) / s
    tib_cubes = [
        # Broadened paddle-blade tibia
        box_along_x(s, tx0 - 0.45, tx0 + L2 * 0.88, hy - tib_h, hy + tib_h,
                    hz - tib_w, hz + tib_w, "oar_tibia"),
        # Detail #5: Raised dorsal oar keel spine along centerline of paddle
        box_along_x(s, tx0 + 0.65, tx0 + L2 * 0.82, hy + tib_h * 0.72, hy + tib_h * 1.18,
                    hz - tib_w * 0.36, hz + tib_w * 0.36, "oar_spine"),
        # Armored ankle cuff
        box_along_x(s, tx0 + L2 * 0.80, tx0 + L2 + 0.35, hy - tib_h * 0.84, hy + tib_h * 0.84,
                    hz - tib_w * 0.76, hz + tib_w * 0.76, "oar_coxa"),
        # Detail #5: 2-tier layered golden swimming-hair fringe cards (outer sunlit + offset inner tier!)
        box_along_x(s, tx0 + 0.55, tx0 + L2 * 0.94, hy + 0.04, hy + 0.28,
                    hz + tib_w * 0.86, hz + tib_w + fringe_w, "oar_fringe"),
        box_along_x(s, tx0 + 0.85, tx0 + L2 * 0.90, hy - 0.28, hy - 0.04,
                    hz + tib_w * 0.84, hz + tib_w + fringe_w * 0.78, "oar_fringe_in"),
    ]

    cx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        # Flattened paddle tarsus blade
        box_along_x(s, cx0 - 0.30, cx0 + L3 * 0.72, hy - tar_h, hy + tar_h,
                    hz - tar_w, hz + tar_w, "oar_tarsus"),
        # Detail #5: Twin diverging tiny swimming claws at oar tip (grounded cleanly at y=0.000!)
        box_along_x(s, cx0 + L3 * 0.64, cx0 + L3 + 0.18, hy - pad_ry, hy + pad_ry,
                    hz - tar_w * 0.66, hz - tar_w * 0.12, "rapt_claw"),
        box_along_x(s, cx0 + L3 * 0.64, cx0 + L3 + 0.16, hy - pad_ry * 0.94, hy + pad_ry * 0.94,
                    hz + tar_w * 0.12, hz + tar_w * 0.64, "rapt_claw"),
        # Trailing golden swimming-hair fringe along tarsus paddle (a card, 0.24 thick as the tibia's: Claude 2026-12-10,
        # was 0.26, a hair over the game's BoneMesh.CARD 0.25, so its see-through hairs were drawn as a solid box's face)
        box_along_x(s, cx0 + 0.35, cx0 + L3 * 0.86, hy - 0.12, hy + 0.12,
                    hz + tar_w * 0.84, hz + tar_w + fringe_w * 0.82, "oar_fringe"),
    ]

    return [
        {"name": f"{prefix}_femur", "parent": "body", "pivot": p_fem, "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia", "parent": f"{prefix}_femur", "pivot": p_tib, "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia", "pivot": p_tar, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def build_bones():
    """Stage 2 Sculpted 3D Detail — African Giant Water Bug (Lethocerus cordofanus)."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []}]

    y_belly = 2.2

    # =========================================================================
    # 1. BODY: HYDROFOIL HULL + SEGMENTED CONNEXIVUM + VENTRAL STERNITES + SCUTELLUM + AMBER BACK
    # =========================================================================
    body_cubes = []

    hull_slices = [
        (-9.6,  -6.4, y_belly + 0.06, y_belly + 5.72,  9.10, 0.00, 0.0),
        (-6.6,  -3.2, y_belly + 0.00, y_belly + 5.84,  9.88, 0.00, 0.0),
        (-3.4,  +0.4, y_belly + 0.00, y_belly + 5.88, 10.55, 7.00, y_belly + 5.26),
        (+0.2,  +4.2, y_belly + 0.02, y_belly + 5.82, 10.85, 7.35, y_belly + 5.24),
        (+4.0,  +8.0, y_belly + 0.14, y_belly + 5.66, 10.55, 6.95, y_belly + 5.10),
        (+7.8, +11.6, y_belly + 0.34, y_belly + 5.42,  9.80, 6.10, y_belly + 4.90),
        (+11.4, +15.0, y_belly + 0.62, y_belly + 5.12,  8.62, 4.90, y_belly + 4.66),
        (+14.8, +18.2, y_belly + 0.98, y_belly + 4.78,  7.05, 3.55, y_belly + 4.38),
        (+18.0, +21.4, y_belly + 1.42, y_belly + 4.42,  5.05, 1.95, y_belly + 4.10),
        (+21.2, +24.4, y_belly + 2.05, y_belly + 4.00,  2.65, 0.00, 0.0),
    ]
    for idx, (z0, z1, yb, yt, rx, rx_t, yt_ab) in enumerate(hull_slices):
        # Detail #3: Alternating pale-banded connexivum rim notches along outer abdomen!
        rim_part = "connex_notch" if idx in (2, 4, 6, 8) else "connexivum"
        _flat_oval_slice(body_cubes, z0, z1, yb, yt, rx, rim_part, "hull_belly", jitter=idx + 1)

        # Detail #6: Sculpted segmented ventral sternite keel plates along the underside
        stern_part = "hull_keel" if idx % 2 == 0 else "hull_sternite"
        body_cubes.append(cube([-rx * 0.28, yb - 0.20 + idx * 0.011, z0 + 0.18],
                               [ rx * 0.28, yb + 0.45 + idx * 0.008, z1 - 0.18], stern_part))

        # Detail #3: Sculpted burnt-amber dorsal tergites + dark recessed spiracular side walls (revealed in flight!)
        if rx_t > 1.0:
            t_part = "tergite_amber" if idx % 2 == 1 else "tergite_rib"
            body_cubes.append(cube([-rx_t, yt_ab - 0.65, z0 + 0.28 + idx * 0.01],
                                   [ rx_t, yt_ab + (idx % 2) * 0.06, z1 - 0.28 - idx * 0.01], t_part))
            # Raised dark spiracular air-channel wall along left/right flanks of dorsal abdomen
            if idx in (2, 4, 6):
                for s in (-1, 1):
                    body_cubes.append(box_along_x(
                        s, rx_t - 0.15, rx_t + 0.82,
                        yt_ab - 0.58, yt_ab - 0.08,
                        z0 + 0.36, z1 - 0.36, "spiracle_wall"))

    # Detail #2: Crisp triangular scutellum w/ raised center boss + pale anterolateral corner pads!
    scut_steps = [
        (-9.05, -6.55, 5.55, 0.00),
        (-6.68, -4.15, 4.22, 0.018),
        (-4.28, -1.75, 2.88, 0.036),
        (-1.88, +0.95, 1.48, 0.054),
    ]
    for z0, z1, hw, dy in scut_steps:
        body_cubes.append(cube([-hw, y_belly + 5.62 + dy, z0],
                               [ hw, y_belly + 6.96 - dy * 1.4, z1], "scutellum"))
    # Raised central scutellum boss + pale corner shoulder triangles
    body_cubes.append(cube([-2.35, y_belly + 6.84, -8.45], [2.35, y_belly + 7.22, -4.65], "scutellum"))
    for s in (-1, 1):
        body_cubes.append(box_along_x(s, 3.15, 5.38, y_belly + 6.52, y_belly + 7.12, -8.92, -6.78, "scutellum_corner"))

    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": [0.0, y_belly + 3.4, 0.0],
        "cubes": body_cubes,
    })

    # =========================================================================
    # 2. PRONOTUM: TRAPEZOIDAL SHIELD + FLARED LATERAL FLANGE + TWIN CALLI + TRANSVERSE FURROW
    # =========================================================================
    pron_piv = [0.0, y_belly + 4.4, -9.2]
    pron_cubes = [
        # Posterior lobe (smooth shoulder taper into wing bases)
        cube([-8.95, y_belly + 1.85, -12.55], [ 8.95, y_belly + 6.62,  -8.70], "pronotum_rear"),
        cube([-7.65, y_belly + 6.18, -12.35], [ 7.65, y_belly + 7.22,  -8.90], "pronotum_rear"),
        # Recessed transverse pronotum furrow
        cube([-8.15, y_belly + 2.22, -13.62], [ 8.15, y_belly + 6.36, -12.32], "pronotum_groove"),
        # Anterior trapezoidal lobe
        cube([-7.95, y_belly + 1.65, -16.15], [ 7.95, y_belly + 6.70, -13.38], "pronotum"),
        cube([-6.50, y_belly + 6.26, -15.95], [ 6.50, y_belly + 7.48, -13.58], "pronotum"),
        cube([-6.55, y_belly + 1.78, -18.75], [ 6.55, y_belly + 6.38, -15.90], "pronotum"),
        cube([-5.10, y_belly + 5.96, -18.50], [ 5.10, y_belly + 7.06, -16.12], "pronotum"),
        # Detail #2: Crisp dark midline pronotum crease
        cube([-0.42, y_belly + 7.24, -18.15], [ 0.42, y_belly + 7.56,  -9.35], "pronotum_groove"),
        # Ventral prosternum keel
        cube([-5.45, y_belly + 0.38, -18.10], [ 5.45, y_belly + 2.12,  -9.30], "hull_belly"),
        cube([-2.50, y_belly + 0.04, -17.50], [ 2.50, y_belly + 0.66,  -9.90], "hull_keel"),
    ]
    for s in (-1, 1):
        # Forward pronotum side-cheeks cradling rear of bulging eyes
        pron_cubes.append(box_along_x(s, 4.10, 5.95, y_belly + 2.38, y_belly + 5.92, -20.50, -18.42, "pronotum"))
        # Detail #2: Twin gently raised muscular anterior pronotum calli
        pron_cubes.append(box_along_x(s, 0.85, 4.65, y_belly + 7.12, y_belly + 7.72, -17.55, -13.95, "pronotum_callus"))
        # Detail #2: Flared pale lateral pronotum bevel flange (stepped smoothly along sloping side!)
        pron_cubes.append(box_along_x(s, 6.32, 7.25, y_belly + 4.35, y_belly + 5.38, -18.55, -15.85, "pronotum_flange"))
        pron_cubes.append(box_along_x(s, 7.65, 8.65, y_belly + 4.45, y_belly + 5.52, -15.95, -12.85, "pronotum_flange"))
        pron_cubes.append(box_along_x(s, 8.55, 9.48, y_belly + 4.55, y_belly + 5.62, -12.95,  -9.05, "pronotum_flange"))

    bones.append({
        "name": "pronotum",
        "parent": "body",
        "pivot": pron_piv,
        "cubes": pron_cubes,
    })

    # =========================================================================
    # 3. HEAD: ORBITAL EYE RIMS + MEDIAN VERTEX KEEL + TUCKED ANTENNAE + LABRUM HOOD
    # =========================================================================
    head_piv = [0.0, y_belly + 4.0, -18.8]
    head_cubes = [
        cube([-2.40, y_belly + 2.25, -22.15], [ 2.40, y_belly + 6.32, -18.45], "head"),
        cube([-1.82, y_belly + 2.55, -23.92], [ 1.82, y_belly + 5.72, -21.92], "head"),
        cube([-1.22, y_belly + 2.75, -25.05], [ 1.22, y_belly + 5.02, -23.70], "head"),
        # Detail #1: Raised median forehead keel & pointed triangular labrum beak-hood!
        cube([-0.68, y_belly + 5.96, -23.55], [ 0.68, y_belly + 6.62, -19.10], "head_keel"),
        cube([-0.82, y_belly + 3.25, -25.62], [ 0.82, y_belly + 4.72, -24.72], "head_keel"),
        cube([-1.62, y_belly + 1.85, -23.55], [ 1.62, y_belly + 2.82, -18.85], "hull_belly"),
    ]
    for s in (-1, 1):
        # Detail #1: Sculpted orbital brow & rear eye-socket rim framing each huge kidney eye
        head_cubes.append(box_along_x(s, 1.78, 2.55, y_belly + 5.85, y_belly + 6.72, -23.05, -19.35, "eye_rim"))
        head_cubes.append(box_along_x(s, 2.30, 4.95, y_belly + 2.55, y_belly + 6.12, -19.45, -18.75, "eye_rim"))
        # Massive bulging glossy kidney-shaped compound eyes
        head_cubes.append(box_along_x(s, 2.12, 4.65, y_belly + 2.40, y_belly + 6.45, -23.22, -19.22, "eye"))
        head_cubes.append(box_along_x(s, 4.38, 5.48, y_belly + 2.95, y_belly + 5.90, -22.58, -19.78, "eye"))
        head_cubes.append(box_along_x(s, 2.42, 4.32, y_belly + 6.22, y_belly + 6.96, -22.68, -19.68, "eye"))
        head_cubes.append(box_along_x(s, 1.92, 4.08, y_belly + 2.85, y_belly + 5.82, -23.85, -23.02, "eye"))
        head_cubes.append(box_along_x(s, 3.22, 4.12, y_belly + 5.44, y_belly + 6.24, -23.45, -22.84, "eye_glint"))
        # Detail #1: Tiny tucked sub-ocular antenna nestled in pocket beneath eye cheek!
        head_cubes.append(box_along_x(s, 2.65, 4.35, y_belly + 1.88, y_belly + 2.48, -22.35, -20.95, "antenna"))

    bones.append({
        "name": "head",
        "parent": "pronotum",
        "pivot": head_piv,
        "cubes": head_cubes,
    })

    # =========================================================================
    # 4. ARTICULATED 3-RING CONICAL PIERCING BEAK (ROSTRUM) — FOLDED UNDER CHIN AT REST!
    # =========================================================================
    rost_piv = [0.0, y_belly + 2.85, -24.48]
    rost_base_cubes = [
        # Detail #1: Thickened basal beak collar ring
        cube([-1.06, y_belly + 1.85, -25.28], [ 1.06, y_belly + 3.06, -23.72], "rostrum_collar"),
        # Segment 1 tapered sheath
        cube([-0.88, y_belly + 0.55, -25.14], [ 0.88, y_belly + 1.98, -23.86], "rostrum_base"),
        # Segment 2 middle beak cone
        cube([-0.66, y_belly - 0.85, -24.94], [ 0.66, y_belly + 0.72, -24.02], "rostrum_base"),
    ]
    bones.append({
        "name": "rostrum_base",
        "parent": "head",
        "pivot": rost_piv,
        "rotation": [64.0, 0.0, 0.0],
        "cubes": rost_base_cubes,
    })
    rost_tip_piv = [0.0, y_belly - 0.70, -24.48]
    rost_tip_cubes = [
        # Detail #1: Glossy amber-orange piercing stylet collar + needle dagger tip!
        cube([-0.50, y_belly - 1.95, -24.84], [ 0.50, y_belly - 0.55, -24.12], "rostrum_tip"),
        cube([-0.34, y_belly - 2.95, -24.72], [ 0.34, y_belly - 1.85, -24.24], "rostrum_tip"),
        cube([-0.20, y_belly - 3.72, -24.60], [ 0.20, y_belly - 2.85, -24.36], "rostrum_tip"),
    ]
    bones.append({
        "name": "rostrum_tip",
        "parent": "rostrum_base",
        "pivot": rost_tip_piv,
        "rotation": [10.0, 0.0, 0.0],
        "cubes": rost_tip_cubes,
    })

    # =========================================================================
    # 5. PREY SOCKET (EMPTY ANCHOR INSIDE RAPTORIAL CRADLE FOR HELD TADPOLE / BARB)
    # =========================================================================
    bones.append({
        "name": "prey_socket",
        "parent": "body",
        "pivot": [0.0, y_belly + 1.5, -29.2],
        "cubes": [],
    })

    # =========================================================================
    # 6. SCULPTED HEMELYTRA (FOREWINGS) — COSTAL BEADING + CLAVAL VEIN + X-CROSSING MEMBRANE VEINS!
    # =========================================================================
    for s in (-1, 1):
        side = "l" if s > 0 else "r"
        fw_piv = [s * 8.6, y_belly + 5.95, -8.3]
        y_lap = 0.20 if s > 0 else 0.00
        z_lap = 0.04 if s > 0 else 0.00
        y_side = 0.025 if s > 0 else 0.000
        fw_cubes = [
            # Anterior leathery corium flanking triangular scutellum
            box_along_x(s, 5.05, 8.75, y_belly + 5.78 + y_side, y_belly + 6.66 + y_side, -8.72, -6.22, "corium"),
            box_along_x(s, 3.65, 9.48, y_belly + 5.83 + y_side, y_belly + 6.74 + y_side, -6.36, -3.72, "corium"),
            box_along_x(s, 2.25, 10.02, y_belly + 5.88 + y_side, y_belly + 6.80 + y_side, -3.86, -1.22, "corium"),
            box_along_x(s, 0.85, 10.28, y_belly + 5.84 + y_side, y_belly + 6.76 + y_side, -1.36, +1.28, "corium"),
            # Mid corium meeting seamlessly along midline claval suture
            box_along_x(s, -0.05 if s > 0 else 0.010, 10.35, y_belly + 5.76 + y_side, y_belly + 6.68 + y_side, +1.12 + z_lap, +4.95 - z_lap, "corium"),
            box_along_x(s, -0.03 if s > 0 else 0.025, 10.02, y_belly + 5.62 + y_side, y_belly + 6.54 + y_side, +4.80 + z_lap, +8.65 - z_lap, "corium"),
            box_along_x(s, -0.01 if s > 0 else 0.040,  9.28, y_belly + 5.38 + y_side, y_belly + 6.30 + y_side, +8.50 + z_lap, +12.25 - z_lap, "corium"),
            box_along_x(s,  0.01 if s > 0 else 0.055,  8.15, y_belly + 5.16 + y_side, y_belly + 6.02 + y_side, +12.10 + z_lap, +15.05 - z_lap, "corium"),
            # Detail #3: Pale outer costal beading border (2 stepped curves following wing hull!)
            box_along_x(s, 8.72, 9.56, y_belly + 5.62 + y_side, y_belly + 6.38 + y_side, -8.00, +3.80, "corium_rim"),
            box_along_x(s, 8.20, 9.15, y_belly + 5.34 + y_side, y_belly + 6.12 + y_side, +3.60, +11.60, "corium_rim"),
            # Detail #3: Raised sculpted longitudinal corium-embolium vein rib
            box_along_x(s, 6.20, 7.05, y_belly + 6.52 + y_side, y_belly + 6.92 + y_side, -6.80, +9.80, "corium_vein"),
            # Detail #3: Sculpted corium-to-membrane step rib (classic true-bug hemelytron divider!)
            box_along_x(s, 0.35, 7.65, y_belly + 5.68 + y_side, y_belly + 6.18 + y_side, +13.75 + z_lap, +15.18 - z_lap, "corium_vein"),
            # Overlapping smoky membranous posterior wingtips (true Hemiptera X-cross across midline!)
            box_along_x(s, -1.90, 6.95, y_belly + 4.90 + y_lap, y_belly + 5.56 + y_lap, +14.85 + z_lap, +18.35 - z_lap, "membrane"),
            box_along_x(s, -1.55, 5.15, y_belly + 4.54 + y_lap, y_belly + 5.14 + y_lap, +18.20 + z_lap, +21.75 - z_lap, "membrane"),
            box_along_x(s, -0.82, 2.75, y_belly + 4.18 + y_lap, y_belly + 4.70 + y_lap, +21.60 + z_lap, +24.95 - z_lap, "membrane"),
            # Detail #3: Subtle raised membrane vein ribs on overlapping wingtips!
            box_along_x(s, 1.45, 2.05, y_belly + 5.14 + y_lap, y_belly + 5.66 + y_lap, +15.10 + z_lap, +18.10 - z_lap, "membrane_vein"),
            box_along_x(s, 3.85, 4.45, y_belly + 5.12 + y_lap, y_belly + 5.64 + y_lap, +15.15 + z_lap, +17.95 - z_lap, "membrane_vein"),
            box_along_x(s, 0.85, 1.42, y_belly + 4.76 + y_lap, y_belly + 5.24 + y_lap, +18.40 + z_lap, +21.45 - z_lap, "membrane_vein"),
        ]
        bones.append({
            "name": f"forewing_{side}",
            "parent": "body",
            "pivot": fw_piv,
            "cubes": fw_cubes,
        })

    # =========================================================================
    # 7. MILKY-TRANSLUCENT 2-BONE FAN HINDWINGS W/ BRANCHING 3D RADIAL SPARS!
    # =========================================================================
    for s in (-1, 1):
        side = "l" if s > 0 else "r"
        hw_in_piv = [s * 5.2, y_belly + 5.45, -4.6]
        hw_out_piv = [s * 21.8, y_belly + 5.45, -4.6]

        hw_in_cubes = [
            # Structural leading-edge costal spar
            box_along_x(s, 5.05, 22.05, y_belly + 5.36, y_belly + 5.72, -5.22, -4.08, "hindwing_spar"),
            # Detail #6: Branching 3D medial & anal radial wing-vein struts!
            rot_cube(
                [min(s * 5.6, s * 21.2), y_belly + 5.42, -1.65],
                [max(s * 5.6, s * 21.2), y_belly + 5.66, -0.95],
                "hindwing_spar", rotation=[0.0, s * -14.0, 0.0], pivot=[s * 5.6, y_belly + 5.54, -1.30]),
            rot_cube(
                [min(s * 6.0, s * 18.2), y_belly + 5.40, +1.55],
                [max(s * 6.0, s * 18.2), y_belly + 5.64, +2.20],
                "hindwing_spar", rotation=[0.0, s * -28.0, 0.0], pivot=[s * 6.0, y_belly + 5.52, +1.85]),
            # Broad fan-shaped milky-translucent inner wing blade
            box_along_x(s, 5.45, 21.95, y_belly + 5.44, y_belly + 5.62, -4.18, +5.55, "hindwing_memb"),
            box_along_x(s, 6.25, 18.75, y_belly + 5.41, y_belly + 5.58, +5.38, +9.45, "hindwing_memb"),
        ]
        hw_out_cubes = [
            box_along_x(s, 21.62, 36.25, y_belly + 5.38, y_belly + 5.70, -5.12, -4.22, "hindwing_spar"),
            # Detail #6: Outer branching radial vein spar
            rot_cube(
                [min(s * 21.9, s * 35.4), y_belly + 5.42, -1.45],
                [max(s * 21.9, s * 35.4), y_belly + 5.64, -0.88],
                "hindwing_spar", rotation=[0.0, s * -8.0, 0.0], pivot=[s * 21.9, y_belly + 5.53, -1.16]),
            box_along_x(s, 21.74, 35.85, y_belly + 5.45, y_belly + 5.61, -4.28, +3.55, "hindwing_memb"),
            box_along_x(s, 35.45, 38.25, y_belly + 5.43, y_belly + 5.59, -3.42, +1.58, "hindwing_memb"),
        ]
        bones.append({
            "name": f"hindwing_{side}_in",
            "parent": "body",
            "pivot": hw_in_piv,
            "cubes": hw_in_cubes,
        })
        bones.append({
            "name": f"hindwing_{side}_out",
            "parent": f"hindwing_{side}_in",
            "pivot": hw_out_piv,
            "cubes": hw_out_cubes,
        })

    # =========================================================================
    # 8. GROOVED RETRACTABLE TWIN TAIL BREATHING STRAPS (SIPHONS)
    # =========================================================================
    for s in (-1, 1):
        side = "l" if s > 0 else "r"
        siph_piv = [s * 0.95, y_belly + 3.25, +23.2]
        siph_cubes = [
            box_along_x(s, 0.55, 1.38, y_belly + 3.00, y_belly + 3.52, +22.65, +26.75, "siphon"),
            box_along_x(s, 0.65, 1.24, y_belly + 3.06, y_belly + 3.46, +26.60, +28.35, "siphon"),
            # Detail #6: Tapered hydrofuge breathing-hair snorkel tips!
            box_along_x(s, 0.72, 1.16, y_belly + 3.12, y_belly + 3.42, +28.25, +29.35, "siphon_tip"),
        ]
        bones.append({
            "name": f"siphon_{side}",
            "parent": "body",
            "pivot": siph_piv,
            "cubes": siph_cubes,
        })

    # =========================================================================
    # 9. SIX SCULPTED ARTICULATED LEGS: RAPTORIAL PAIR I + 2-TIER FRINGED PADDLE OARS II & III
    # =========================================================================
    for s in (-1, 1):
        side = "l" if s > 0 else "r"
        bones.extend(_build_raptorial_foreleg(s, hip=(s * 4.4, y_belly + 1.85, -17.2), y_belly=y_belly))

        bones.extend(_build_paddle_leg(
            prefix=f"leg_{side}2", s=s,
            hip=(s * 6.4, y_belly + 1.45, -4.6),
            foot_xz=(s * 20.8, +4.2),
            knee_frac=0.44, knee_y=y_belly + 2.35,
            ankle_frac=0.78, ankle_y=y_belly + 0.90,
            fem_w=1.55, fem_h=0.78,
            tib_w=1.35, tib_h=0.56,
            tar_w=0.92, tar_h=0.40,
            fringe_w=1.45,
        ))

        bones.extend(_build_paddle_leg(
            prefix=f"leg_{side}3", s=s,
            hip=(s * 6.0, y_belly + 1.35, +4.4),
            foot_xz=(s * 21.6, +25.2),
            knee_frac=0.42, knee_y=y_belly + 2.40,
            ankle_frac=0.78, ankle_y=y_belly + 0.92,
            fem_w=1.80, fem_h=0.86,
            tib_w=1.65, tib_h=0.60,
            tar_w=1.15, tar_h=0.42,
            fringe_w=1.95,
        ))

    return bones


# Rest stowed wing transforms (100% invisibly tucked inside dorsal cavity beneath closed hemelytra!)
STOWED_WINGS = {
    "hindwing_l_in":  {"position": [-2.2, -0.45, +3.2], "rotation": [0.0, -88.0, 0.0], "scale": [0.38, 1.0, 0.24]},
    "hindwing_r_in":  {"position": [ 2.2, -0.45, +3.2], "rotation": [0.0,  88.0, 0.0], "scale": [0.38, 1.0, 0.24]},
    "hindwing_l_out": {"rotation": [0.0, -170.0, 0.0], "scale": [0.22, 1.0, 0.22]},
    "hindwing_r_out": {"rotation": [0.0,  170.0, 0.0], "scale": [0.22, 1.0, 0.22]},
}


def make_paint_plain():
    """Clean Stage 2 Detail Clay painter with subtle directional shading & feathered 2-tier setae preview."""
    f_bias = {"up": 1.06, "down": 0.80, "north": 1.02, "south": 0.90, "east": 0.96, "west": 0.96}

    def paint(box, face, x, y, z):
        part = box["_part"]
        base = PLAIN_PALETTE.get(part, (140, 120, 90))
        fb = f_bias.get(face, 1.0)
        o, sz = box["origin"], box["size"]
        lx = int(math.floor((x - o[0]) * 2.0))
        ly = int(math.floor((y - o[1]) * 2.0))
        lz = int(math.floor((z - o[2]) * 2.0))
        grain = 0.97 + 0.06 * hash3(lx + 11, ly + 29, lz + 53)
        alpha = 255
        if part == "hindwing_memb":
            alpha = 152
        elif part in ("oar_fringe", "oar_fringe_in"):
            u = (x - o[0]) / max(0.01, sz[0])
            w = (z - o[2]) / max(0.01, sz[2])
            phase = 0.0 if part == "oar_fringe" else 1.57
            tooth = abs(math.sin(u * 28.0 + phase))
            if w > 0.30 + 0.70 * tooth:
                return (0, 0, 0, 0)
            alpha = 240
        return clamp_rgb(shade(base, fb * grain)) + (alpha,)

    return paint


def make_paint_water_bug(coat=COAT, look=WORKSHOP_LOOK):
    """Stage 3 Pixel-Art Painter (Dead-Leaf Olive-Tan & Dark River Mahogany) + Stage 2 Clay fallback."""
    if look != "painted":
        return make_paint_plain()

    pal = COAT_PALETTES[coat]
    f_bias = {"up": 1.06, "down": 0.80, "north": 1.02, "south": 0.90, "east": 0.96, "west": 0.96}

    def _mottle(wx, wz, freq=0.55):
        """Smooth organic dead-leaf marbling value in [0..1] (macro-coherent, never harsh TV static)."""
        m = (
            0.50 * math.sin(wx * freq + math.cos(wz * freq * 0.72) * 1.4)
            + 0.32 * math.cos(wz * freq * 0.88 - wx * freq * 0.45)
            + 0.18 * math.sin((wx + wz) * freq * 1.35)
        )
        return smooth(0.5 + 0.5 * m)

    def paint(box, face, x, y, z):
        part = box["_part"]
        o, sz = box["origin"], box["size"]
        ux = (x - o[0]) / max(0.01, sz[0])
        uy = (y - o[1]) / max(0.01, sz[1])
        uz = (z - o[2]) / max(0.01, sz[2])
        fb = f_bias.get(face, 1.0)
        is_edge = (ux < 0.08 or ux > 0.92 or uz < 0.08 or uz > 0.92)
        bevel = 0.94 if is_edge else 1.0

        # Subtle crisp Minecraft texel grain (±4%)
        lx = int(math.floor((x - o[0]) * 2.2))
        ly = int(math.floor((y - o[1]) * 2.2))
        lz = int(math.floor((z - o[2]) * 2.2))
        grain = 0.96 + 0.08 * hash3(lx + 17, ly + 43, lz + 79)
        ax = abs(x)

        # --- 1. FEATHERED 2-TIER GOLDEN SWIMMING-HAIR FRINGES (ALPHA CUTOUT) ---
        if part in ("oar_fringe", "oar_fringe_in"):
            # Fine feathered comb hairs radiating outward along +Z (w = 0 at paddle root -> 1 at outer tip)
            u = ux
            w = uz
            freq = 32.0 if part == "oar_fringe" else 28.0
            phase = 0.0 if part == "oar_fringe" else 1.57
            strand = abs(math.sin(u * freq + phase))
            tip_cut = 0.24 + 0.76 * (strand ** 0.75)
            if w > tip_cut:
                return (0, 0, 0, 0)
            c_root = pal["setae_o_root"] if part == "oar_fringe" else pal["setae_i_root"]
            c_tip = pal["setae_o_tip"] if part == "oar_fringe" else pal["setae_i_tip"]
            col = mix(c_root, c_tip, smooth(w * 1.15))
            return clamp_rgb(shade(col, fb * grain)) + (245,)

        # --- 2. MILKY-TRANSLUCENT FAN HINDWINGS W/ RADIATING VEINS (RGBA TRANSLUCENT) ---
        if part == "hindwing_memb":
            # Radial veins fanning outward from wing base (|x| ~ 5, z ~ -4.5)
            rx = max(0.5, ax - 4.8)
            rz = z + 4.8
            ang = math.atan2(rz, rx)
            rad = math.hypot(rx, rz)
            # 6 main radiating fan veins + fine cross-vein lattice near leading half
            vein_s = abs(math.sin(ang * 7.5))
            cross_s = abs(math.sin(rad * 0.62))
            is_vein = (vein_s > 0.935) or (rz < 3.0 and cross_s > 0.955 and vein_s > 0.25)
            if is_vein:
                col = mix(pal["hind_vein"], pal["hind_spar"], smooth(1.0 - rad / 36.0))
                return clamp_rgb(shade(col, fb)) + (232,)
            # Smooth milky-pearl inner glow fading into subtle smoky trailing/outer edge
            edge_u = smooth((rad - 20.0) / 18.0) * 0.55 + smooth((rz - 3.5) / 7.5) * 0.45
            col = mix(pal["hind_memb"], pal["hind_smoke"], edge_u)
            alpha = int(124 + 28 * (1.0 - edge_u))
            return clamp_rgb(shade(col, fb)) + (alpha,)

        if part == "hindwing_spar":
            col = mix(pal["hind_spar"], pal["hind_vein"], smooth((ax - 6.0) / 30.0))
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        # --- 3. PRONOTUM: TRAPEZOIDAL ARMOR + TWIN PALE LONGITUDINAL BANDS + DEAD-LEAF MARBLING ---
        if part in ("pronotum", "pronotum_callus", "pronotum_rear"):
            m = _mottle(ax * 0.95, z, 0.52)
            col = mix(pal["leaf_dark"], pal["leaf_mid"], 0.35 + 0.65 * m)
            if part == "pronotum_callus":
                # Twin pale longitudinal tawny stripes running through the anterior pronotum calli!
                band = smooth(1.0 - abs(ax - 2.65) / 1.55)
                col = mix(col, pal["pron_stripe"], 0.62 * band)
                if face == "up":
                    col = mix(col, pal["leaf_bright"], 0.24)
            elif part == "pronotum_rear":
                # Subtle paler posterior band & subtle longitudinal continuation streaks
                band = smooth(1.0 - abs(ax - 3.2) / 1.8)
                col = mix(col, pal["pron_stripe"], 0.35 * band)
                if z > -9.6:
                    col = mix(col, pal["leaf_pale"], 0.28 * smooth((z + 9.6) / 0.9))
            # Crisp dark border along midline & rear margin
            if ax < 0.75:
                col = mix(col, pal["pron_groove"], 0.55 * (1.0 - ax / 0.75))
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        if part == "pronotum_flange":
            col = mix(pal["leaf_bright"], pal["leaf_pale"], 0.55 + 0.35 * uy)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part == "pronotum_groove":
            return clamp_rgb(shade(pal["pron_groove"], fb * grain)) + (255,)

        # --- 4. TRIANGULAR SCUTELLUM (DARK UMBER CORE + PALE OCHRE CORNERS + SUBTLE MIDLINE) ---
        if part == "scutellum":
            # Classic Lethocerus dark-centered triangular shield with fine pale center hair-line!
            m = _mottle(ax, z, 0.7)
            col = mix(pal["scut_dark"], pal["scut_mid"], 0.30 + 0.45 * m)
            if ax < 0.55 and z > -8.2:
                col = mix(col, pal["leaf_bright"], 0.48 * (1.0 - ax / 0.55))
            # Darker beveled lateral margin framing the hemelytra
            if ux < 0.14 or ux > 0.86:
                col = mix(col, pal["leaf_deep"], 0.42)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part == "scutellum_corner":
            col = mix(pal["leaf_bright"], pal["scut_corner"], 0.65)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        # --- 5. HEMELYTRA CORIUM: SUNKEN DEAD-LEAF MARBLING + RETICULATE VEINS + PALE COSTAL RIM ---
        if part == "corium":
            if face == "down":
                return clamp_rgb(shade(pal["leaf_deep"], 0.92 * grain)) + (255,)
            m = _mottle(ax * 0.92, z * 0.92, 0.48)
            col = mix(pal["leaf_dark"], pal["leaf_mid"], m)
            # Organic darker sunken-leaf blotches & warm sunlit ochre streaks
            blotch = smooth((_mottle(ax + 4.2, z - 3.1, 0.78) - 0.58) * 3.0)
            col = mix(col, pal["leaf_deep"], 0.48 * blotch)
            hi = smooth((_mottle(ax - 2.4, z + 5.5, 0.64) - 0.62) * 3.2)
            col = mix(col, pal["leaf_bright"], 0.45 * hi)
            # Subtle longitudinal hemelytron venation lines
            vein = abs(math.sin(ax * 2.15 + math.sin(z * 0.22) * 0.8))
            if vein > 0.91 and face == "up":
                col = mix(col, pal["leaf_deep"], 0.34)
            # Crisp dark midline claval suture shadow
            if ax < 0.75:
                col = mix(col, pal["leaf_deep"], 0.52 * (1.0 - ax / 0.75))
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        if part == "corium_rim":
            # Bright pale costal leading border w/ tiny subtle mottled ticks
            tick = 0.25 if (int(math.floor((z + 10.0) * 0.55)) % 2 == 0) else 0.75
            col = mix(pal["leaf_bright"], pal["leaf_pale"], tick)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part == "corium_vein":
            col = mix(pal["leaf_deep"], pal["leaf_dark"], 0.45)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        # --- 6. SMOKY OVERLAPPING WINGTIP MEMBRANES W/ PARALLEL LONGITUDINAL VENATION ---
        if part == "membrane":
            # Crisp parallel branching longitudinal veins across smoky brown parchment!
            rib = abs(math.sin((ax * 2.85) + (z - 15.0) * 0.35))
            col = mix(pal["memb_base"], pal["memb_cell"], smooth(1.0 - (z - 14.5) / 11.0) * 0.55)
            if rib > 0.84 and face == "up":
                col = mix(col, pal["memb_vein"], 0.78)
            # Darker smoky trailing tip border
            if z > 22.0 or ux < 0.12 or ux > 0.88:
                col = mix(col, pal["memb_edge"], 0.45)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part == "membrane_vein":
            return clamp_rgb(shade(pal["memb_vein"], fb * grain)) + (255,)

        # --- 7. HIDDEN BURNT-AMBER DORSAL ABDOMEN (EXPOSED IN FLIGHT!) ---
        if part == "tergite_amber":
            sheen = smooth(1.0 - ax / 7.8)
            col = mix(pal["terg_mid"], pal["terg_bright"], 0.35 + 0.65 * sheen)
            if uz < 0.16 or uz > 0.84:
                col = mix(col, pal["terg_dark"], 0.55)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part == "tergite_rib":
            col = mix(pal["terg_dark"], pal["terg_mid"], 0.45 * smooth(1.0 - ax / 7.5))
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part == "spiracle_wall":
            return clamp_rgb(shade(pal["spiracle"], fb * grain)) + (255,)

        # --- 8. HYDROFOIL UNDERSIDE BELLY, STERNITES & CHECKERED CONNEXIVUM RIM ---
        if part == "hull_belly":
            col = mix(pal["belly_mid"], pal["belly_pale"], smooth(1.0 - ax / 9.8) * 0.65)
            if uz < 0.12 or uz > 0.88:
                col = mix(col, pal["belly_dark"], 0.35)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part in ("hull_sternite", "hull_keel"):
            col = pal["belly_dark"] if part == "hull_keel" else pal["belly_mid"]
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        if part == "connexivum":
            col = mix(pal["connex_dark"], pal["leaf_dark"], 0.35)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part == "connex_notch":
            col = mix(pal["connex_light"], pal["leaf_bright"], 0.35)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        # --- 9. HEAD, GLOSSY KIDNEY COMPOUND EYES & 3-RING AMBER DAGGER ROSTRUM ---
        if part in ("head", "head_keel"):
            col = pal["leaf_bright"] if part == "head_keel" else pal["leaf_mid"]
            if part == "head" and ax > 1.2:
                col = mix(col, pal["leaf_dark"], 0.35)
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        if part == "eye_rim":
            return clamp_rgb(shade(pal["eye_rim"], fb * grain)) + (255,)

        if part == "eye_glint":
            return pal["eye_glint"] + (255,)

        if part == "eye":
            # Glossy dark compound eye with subtle hexagonal facet micro-sheen!
            facet = 0.08 * ((lx + ly + lz) & 1)
            dom = smooth(uy * 0.8 + 0.15)
            col = mix(pal["eye_core"], pal["eye_sheen"], 0.28 * dom + facet)
            return clamp_rgb(shade(col, fb)) + (255,)

        if part == "antenna":
            return clamp_rgb(shade(pal["leg_dark"], fb * grain)) + (255,)

        if part == "rostrum_collar":
            return clamp_rgb(shade(pal["rost_collar"], fb * bevel * grain)) + (255,)

        if part == "rostrum_base":
            # Smooth dark-to-amber conical transition down the beak sheath
            col = mix(pal["rost_mid"], pal["rost_collar"], smooth(uy))
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        if part == "rostrum_tip":
            # Glossy glowing amber-orange needle stylet tip (matches Lichen Labs 8X macro!)
            col = mix(pal["rost_tip"], pal["rost_mid"], smooth(uy) * 0.45)
            return clamp_rgb(shade(col, fb * 1.04)) + (255,)

        # --- 10. BANDED RAPTORIAL FORELEGS & BROAD SWIMMING OAR LEGS ---
        if part in ("rapt_femur", "rapt_tibia", "oar_femur", "oar_tibia", "oar_tarsus"):
            # Authentic Belostomatidae organic mottled-transverse leg banding (natural, never harsh stripes!)
            freq = 6.8 if "femur" in part else 9.2
            band_wave = math.sin(ux * freq + (0.4 if "femur" in part else 0.0))
            if part == "rapt_femur":
                # Fore-femora are mottled ochre-olive w/ softer dark-umber saddle bands
                m_leg = _mottle(ux * 6.5, uz * 6.5, 0.72)
                col = mix(pal["leg_mid"], pal["leg_band"], 0.35 + 0.35 * m_leg)
                if band_wave < -0.25:
                    col = mix(col, pal["leg_dark"], 0.58 * smooth((-band_wave - 0.25) / 0.75))
            else:
                if band_wave > 0.30:
                    col = mix(pal["leg_mid"], pal["leg_band"], 0.72)
                elif band_wave < -0.30:
                    col = mix(pal["leg_mid"], pal["leg_dark"], 0.78)
                else:
                    col = pal["leg_mid"]
            col = mix(pal["leg_dark"], col, 0.55 + 0.45 * smooth(uy))
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        if part == "rapt_lip":
            col = mix(pal["leg_band"], pal["leaf_pale"], 0.40)
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        if part in ("rapt_groove", "rapt_tooth"):
            return clamp_rgb(shade(pal["leg_groove"], fb * grain)) + (255,)

        if part in ("rapt_coxa", "oar_coxa", "oar_spine"):
            col = mix(pal["leg_dark"], pal["leg_mid"], 0.38)
            return clamp_rgb(shade(col, fb * bevel * grain)) + (255,)

        if part == "rapt_claw":
            return clamp_rgb(shade(pal["leg_claw"], fb * grain)) + (255,)

        # --- 11. TWIN RETRACTABLE BREATHING STRAPS (SIPHONS) ---
        if part == "siphon":
            return clamp_rgb(shade(pal["siphon_dark"], fb * grain)) + (255,)
        if part == "siphon_tip":
            col = mix(pal["siphon_dark"], pal["siphon_tip"], smooth(uz))
            return clamp_rgb(shade(col, fb * grain)) + (255,)

        return clamp_rgb(shade(pal["leaf_mid"], fb * grain)) + (255,)

    return paint


def build_model(coat=COAT, look=WORKSHOP_LOOK):
    bones = build_bones()
    clashes = face_clashes(bones)
    uv_bones, rows, tw, th = paint_faces(bones, TEXELS, make_paint_water_bug(coat=coat, look=look), world_coords=False)
    body_only_bones = [b for b in bones if not b["name"].startswith("hindwing_")]
    mn, mx, bone_min_y = world_bounds(body_only_bones)
    full_mn, full_mx, _ = world_bounds(bones)
    px_to_b = MODEL_SCALE / 16.0

    hull_bones = [b for b in bones if b["name"] in ("root", "body", "pronotum", "head", "forewing_l", "forewing_r")]
    h_mn, h_mx, _ = world_bounds(hull_bones)

    stats = {
        "coat": coat,
        "look": look,
        "bones": len(bones),
        "boxes": sum(len(b.get("cubes", [])) for b in bones),
        "clashes": len(clashes),
        "clash_list": clashes,
        "min_px": mn,
        "max_px": mx,
        "hull_length_b": (h_mx[2] - h_mn[2]) * px_to_b,
        "hull_width_b": (h_mx[0] - h_mn[0]) * px_to_b,
        "hull_height_b": (h_mx[1] - h_mn[1]) * px_to_b,
        "reach_length_b": (mx[2] - mn[2]) * px_to_b,
        "stance_width_b": (mx[0] - mn[0]) * px_to_b,
        "wingspan_b": (full_mx[0] - full_mn[0]) * px_to_b,
        "total_height_b": (mx[1] - mn[1]) * px_to_b,
        "min_y_px": mn[1],
        "bone_min_y": bone_min_y,
        "tex_size": (tw, th),
    }
    return uv_bones, rows, tw, th, stats


def main():
    for coat_id, label, _ in COAT_VARIANTS:
        uv_bones, rows, tw, th, st = build_model(coat=coat_id, look="painted")
        print(
            f"[giant_water_bug / {coat_id:9s}] bones={st['bones']} boxes={st['boxes']}/300 "
            f"clashes={st['clashes']} tex={tw}x{th} minY={st['min_y_px']:.4f}px | "
            f"Hull={st['hull_length_b']:.3f}x{st['hull_width_b']:.3f}x{st['hull_height_b']:.3f}b "
            f"Span={st['wingspan_b']:.3f}b"
        )
        if st["clashes"]:
            for cl in st["clash_list"][:8]:
                print("  CLASH:", cl)


if __name__ == "__main__":
    main()
