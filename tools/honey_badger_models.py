"""African Honey Badger / Ratel (Mellivora capensis) — Model & Workshop Builder.

Savanna fearless omnivore, beehive raider, snake fighter & heavy burrower
(antcolonies:honey_badger, savanna, 'upright_four_legs' family).

Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 real block):
  - Adult Honey Badger target:
      * Total length (nose to tail tip): ~1.75 blocks (~28.0 px; ~1.35b body + ~0.40b tail)
      * Height (paw to arched silver back): ~0.70 blocks (~11.2 px)
      * Width (broad muscular shoulders): ~0.55 blocks (~8.8 px)

Stage 1 (v5): Head Shape Focus — Macro-Verified Seamless Eyes, Socket & Mantle:
  - Low, broad, wedge-domed cranium (~6.5 px wide x ~4.5 px tall x ~6.5 px long)
  - Unbroken smoothly-domed silver-white dorsal crown helmet solidly seated over dark brow
    (zero overhang gaps, zero diagonal black brow slivers!)
  - Deeply embedded, solidly-welded predatory eyes framed by sculpted lower/outer cheek
    eyelid rims + crisp flush painted glossy obsidian iris & white catchlight (ZERO floating
    eye gap or protruding white brick at macro zoom!) + flush blinking lids (lid_l/r) +
    angled V-scowling brows (brow_l/r)
  - Compact sturdy blunt muzzle & projecting boxy charcoal nose pad with 2 sculpted nostrils
  - Tiny flush dark C-ridge ears (ear_l/r) tucked tightly below the silver mantle border
  - Heavy crushing lower jaw (jaw) + sealed 3D snarl cavity (4 curved ivory canines, neat
    incisors, vaulted rosy palate, cheek walls, dark throat, articulated tongue — 100% hidden
    when closed, fierce at 18-deg Hero Half-Snarl and 40-deg Wide Defensive Roar!)
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, paint_faces, face_clashes,
)

# ---------------------------------------------------------------------------
# Scale & Workshop Shape Parameters (16 model px = 1.0 block)
# ---------------------------------------------------------------------------
MODEL_SCALE = 1.00
HEAD_WIDTH  = 1.00   # cheek/temple breadth multiplier
MUZZLE_LEN  = 1.00   # snout projection length multiplier
CROWN_ARCH  = 1.00   # silver crown dome height multiplier
BROW_SCOWL  = 1.00   # scowling brow overhang intensity
JAW_DEPTH   = 1.00   # lower jaw thickness multiplier
TEXELS      = 4.0    # crisp 4-texel/px Minecraft pixel-art textures

WORKSHOP_SHAPE = [
    ("HEAD_WIDTH",  "Head breadth",         0.88, 1.14, 0.02),
    ("MUZZLE_LEN",  "Muzzle length",        0.85, 1.18, 0.02),
    ("CROWN_ARCH",  "Crown mantle arch",    0.85, 1.20, 0.02),
    ("BROW_SCOWL",  "Brow scowl depth",     0.80, 1.25, 0.05),
    ("JAW_DEPTH",   "Lower jaw thickness",  0.88, 1.18, 0.02),
]

WORKSHOP_PARTS = {
    "head": ["neck", "head", "jaw", "tongue",
             "brow_l", "brow_r", "lid_l", "lid_r",
             "ear_l", "ear_r"],
}


def _c(x0, x1, y0, y1, z0, z1, part, rot_deg=None, piv=None, **extra):
    lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
    hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
    if rot_deg is None:
        return cube(lo, hi, part, **extra)
    return rot_cube(lo, hi, part, rotation=rot_deg, pivot=piv, **extra)


def _hash(x, y, z, seed=0):
    v = math.sin(x * 12.9898 + y * 78.233 + z * 37.719 + seed * 19.19) * 43758.5453
    return v - math.floor(v)


# ---------------------------------------------------------------------------
# Stage 1 (v5): Sculpted Honey Badger Head + Seamless Bull-Neck Mantle Collar
# ---------------------------------------------------------------------------
def build_head_bones(include_neck=True):
    """Build the Stage 1 Honey Badger head rig (with optional bull-neck collar stub).

    Coordinate frame matches the full adult animal standing on Y = 0:
      - neck pivot: [0.0, 7.50, -5.20]
      - head pivot: [0.0, 7.65, -8.25]
      - nose tip:   z ~= -13.96, y ~= 7.10
      - crown peak: y ~= 10.18 (low, broad, sleek mustelid wedge!)
    """
    hw_s = HEAD_WIDTH
    ml_s = MUZZLE_LEN
    ca_s = CROWN_ARCH
    bs_s = BROW_SCOWL
    jd_s = JAW_DEPTH

    neck_piv = [0.0, 7.50, -5.20]
    head_piv = [0.0, 7.65, -8.25]
    hy = head_piv[1]
    hz = head_piv[2]

    # Key head dimensions (model pixels — low, broad, compact fierce wedge!)
    skull_hw   = 3.12 * hw_s     # 6.24 px across rear cranium
    cheek_hw   = 3.24 * hw_s     # 6.48 px across muscular cheekbones
    bridge_hw  = 1.66 * hw_s     # 3.32 px inter-orbital bridge -> sculpted carved eye alcoves!
    muzzle_hw  = 2.08 * hw_s     # 4.16 px compact sturdy muzzle
    nose_hw    = 1.48 * hw_s     # 2.96 px boxy projecting charcoal nose pad

    head_top   = hy + 1.54       # 9.19 px top of black skull under silver mantle
    crown_h    = 0.96 * ca_s     # sleek domed silver helmet -> crown peak ~10.15 px

    # Carved 3D orbital eye alcove bounds (forward-angled fierce predator sockets!)
    eye_y1      = hy + 1.04      # 8.69 px upper socket ceiling right under scowling brow
    eye_y0      = hy + 0.00      # 7.65 px cheek floor under eye
    eye_yc      = (eye_y0 + eye_y1) * 0.5
    eye_z_back  = hz - 1.45      # -9.70 px rear orbital wall
    eye_z_front = hz - 2.85      # -11.10 px forward orbital opening

    # Compact sturdy muzzle tip (matches Hero 3/4 & Head Detail proportions!)
    muzzle_len    = 2.38 * ml_s
    snout_front_z = eye_z_front - muzzle_len        # -13.48 px front of upper lip
    nose_front_z  = snout_front_z - 0.48 * ml_s     # -13.96 px projecting boxy nose pad tip!

    # =========================================================================
    # 1. BULL-NECK & SEAMLESS ANTERIOR MANTLE COLLAR STUB
    # =========================================================================
    neck_cubes = []
    if include_neck:
        nhw = 3.42 * hw_s
        neck_cubes.extend([
            _c(-nhw * 0.94, nhw * 0.94, 5.20, 9.02, hz - 0.25, -4.30, "neck_black"),
            _c(-nhw * 1.03, nhw * 1.03, 5.45, 8.62, hz + 0.50, -4.40, "neck_black"),
            _c(-nhw * 0.78, nhw * 0.78, 4.78, 6.08, hz - 0.10, -4.45, "throat_black",
               rot_deg=[-8.0, 0.0, 0.0], piv=[0.0, 5.45, -6.30]),
            _c(-nhw * 0.96, nhw * 0.96, 8.86, 9.72, hz - 0.28, -4.20, "mantle_edge",
               rot_deg=[8.5, 0.0, 0.0], piv=[0.0, 9.28, hz + 0.15]),
            _c(-nhw * 0.76, nhw * 0.76, 9.48, 10.22 + 0.14 * ca_s, hz - 0.16, -4.25, "mantle_mid",
               rot_deg=[7.5, 0.0, 0.0], piv=[0.0, 9.85, hz + 0.25]),
            _c(-nhw * 0.48, nhw * 0.48, 9.96, 10.50 + 0.20 * ca_s, hz + 0.08, -4.30, "mantle_top",
               rot_deg=[6.5, 0.0, 0.0], piv=[0.0, 10.24, hz + 0.30]),
        ])
        for s in (1, -1):
            neck_cubes.append(_c(
                s * (nhw * 0.70), s * (nhw * 1.02),
                8.66, 9.48,
                hz + 0.18, -4.28,
                "mantle_edge",
                rot_deg=[8.0, 0.0, s * 14.0],
                piv=[s * nhw * 0.84, 9.12, hz + 0.80],
            ))

    # =========================================================================
    # 2. SCULPTED HONEY BADGER CRANIUM, SEALED EYE SOCKETS & COMPACT SNOUT
    # =========================================================================
    head_cubes = [
        # --- A. Broad Low Cranium & Muscular Cheekbones (Jet-Black Mask) ---
        # Rear cranium behind eye sockets (solid back wall)
        _c(-skull_hw, skull_hw, hy - 1.56, head_top - 0.06,
           eye_z_back - 0.18, hz + 1.15, "face_black"),
        # Broad lower cheek & zygomatic mass beneath carved eye alcoves
        _c(-cheek_hw, cheek_hw, hy - 1.66, eye_y0 + 0.08,
           eye_z_front - 0.16, eye_z_back + 0.30, "face_black"),
        # Narrowed inter-orbital nasal-bridge core BETWEEN left & right carved eye alcoves!
        _c(-bridge_hw, bridge_hw, eye_y0 - 0.08, eye_y1 + 0.34,
           eye_z_front - 0.56, eye_z_back + 0.24, "face_black"),
        # Solid black forehead brow block tucked cleanly BENEATH the white mantle cap
        # Narrowed slightly at outer front corners so curved 3-part brow_l/r arches own the silhouette!
        _c(-skull_hw * 0.84, skull_hw * 0.84, eye_y1 + 0.06, head_top - 0.04,
           eye_z_front - 0.62, hz + 0.60, "brow_black",
           rot_deg=[10.0, 0.0, 0.0], piv=[0.0, head_top - 0.20, eye_z_back]),

        # --- B. Sleek Unbroken Silver-White Dorsal Crown Helmet ---
        # Sits solidly on top of brow_black (zero diagonal sliver, zero floating lip!)
        # Tier 1: Wide bright-silver forehead cap stopping sharply above the dark brow strip
        _c(-skull_hw * 0.96, skull_hw * 0.96, head_top - 0.08, head_top + 0.48 * ca_s,
           eye_z_front - 0.46, hz + 1.02, "mantle_edge",
           rot_deg=[10.0, 0.0, 0.0], piv=[0.0, head_top + 0.20, eye_z_back + 0.35]),
        # Tier 1B: Crisp overhanging white forehead brow bevel (seated solidly onto brow_black!)
        _c(-skull_hw * 0.82, skull_hw * 0.82, head_top - 0.22, head_top + 0.24 * ca_s,
           eye_z_front - 0.78, eye_z_front + 0.20, "mantle_edge",
           rot_deg=[13.5, 0.0, 0.0], piv=[0.0, head_top + 0.02, eye_z_front - 0.16]),
        # Tier 2: Gently arched warm silver-ash upper crown plate
        _c(-skull_hw * 0.72, skull_hw * 0.72, head_top + 0.34 * ca_s, head_top + 0.80 * ca_s,
           eye_z_front - 0.20, hz + 1.10, "mantle_mid",
           rot_deg=[9.0, 0.0, 0.0], piv=[0.0, head_top + 0.56 * ca_s, eye_z_back + 0.45]),
        # Tier 3: Low central crown crest flowing seamlessly into neck mantle!
        _c(-skull_hw * 0.45, skull_hw * 0.45, head_top + 0.66 * ca_s, head_top + crown_h,
           eye_z_front + 0.34, hz + 1.16, "mantle_top",
           rot_deg=[7.5, 0.0, 0.0], piv=[0.0, head_top + 0.82 * ca_s, eye_z_back + 0.55]),

        # --- C. Compact Blunt Rectangular Muzzle & Sculpted Charcoal Nose Pad ---
        # Flat-topped dark nasal bridge stepping cleanly below the silver brow (+9 deg downward slope!)
        _c(-muzzle_hw * 0.78, muzzle_hw * 0.78, hy - 0.20, hy + 0.76,
           snout_front_z + 0.14, eye_z_front + 0.46, "muzzle_dark",
           rot_deg=[9.0, 0.0, 0.0], piv=[0.0, hy + 0.28, eye_z_front]),
        # Sturdy compact upper muzzle / whisker cheeks
        _c(-muzzle_hw, muzzle_hw, hy - 1.20, hy + 0.14,
           snout_front_z + 0.08, eye_z_front + 0.48, "face_black"),
        # Crisp upper lip rim slightly overhanging closed lower jaw
        _c(-muzzle_hw * 0.90, muzzle_hw * 0.90, hy - 1.38, hy - 0.88,
           snout_front_z - 0.06, eye_z_front + 0.18, "lip_black"),
        # Projecting boxy charcoal-black nose pad (rhinarium)
        _c(-nose_hw, nose_hw, hy - 0.78, hy + 0.30,
           nose_front_z, snout_front_z + 0.36, "nose_pad"),
        # Subtle shiny upper nose-tip bevel
        _c(-nose_hw * 0.86, nose_hw * 0.86, hy + 0.16, hy + 0.42,
           nose_front_z + 0.08, snout_front_z + 0.42, "nose_top",
           rot_deg=[12.0, 0.0, 0.0], piv=[0.0, hy + 0.28, snout_front_z + 0.12]),
        # Central vertical philtrum split between sculpted dark nostrils
        _c(-0.22 * hw_s, 0.22 * hw_s, hy - 0.72, hy + 0.12,
           nose_front_z - 0.10, nose_front_z + 0.16, "nose_pad"),

        # --- D. Sealed 3D Upper Mouth Cavity (100% Hidden when Jaw Closed!) ---
        _c(-muzzle_hw * 0.58, muzzle_hw * 0.58, hy - 1.24, hy - 0.90,
           snout_front_z + 0.30, eye_z_back + 0.10, "mouth_palate"),
        _c(-muzzle_hw * 0.70, muzzle_hw * 0.70, hy - 2.18, hy - 0.68,
           eye_z_back - 0.25, eye_z_back + 0.55, "mouth_throat"),
        _c(-0.74 * hw_s, 0.74 * hw_s, hy - 1.62, hy - 1.20,
           snout_front_z + 0.22, snout_front_z + 0.50, "tooth_ivory"),
    ]

    # Symmetric Sculpted Head Details
    for s in (1, -1):
        # Clean flush cheek-to-muzzle taper wedge (tapers smoothly INWARD from cheek_hw 3.24 -> muzzle_hw 2.08!)
        head_cubes.append(_c(
            s * (muzzle_hw * 0.72), s * (cheek_hw * 0.92),
            hy - 1.54, eye_y0 + 0.02,
            snout_front_z + 0.55, eye_z_front + 0.50,
            "face_black",
            rot_deg=[0.0, s * 22.0, 0.0],
            piv=[s * (cheek_hw * 0.90), hy - 0.80, eye_z_front + 0.35],
        ))
        # Rounded angled lateral temple mantle hood (flush smooth rim above eye & ear — zero jagged notch!)
        head_cubes.append(_c(
            s * (skull_hw * 0.68), s * (skull_hw * 1.00),
            head_top - 0.14, head_top + 0.38 * ca_s,
            eye_z_front + 0.22, hz + 1.06,
            "mantle_edge",
            rot_deg=[9.8, 0.0, s * 12.0],
            piv=[s * skull_hw * 0.82, head_top + 0.12, eye_z_back + 0.25],
        ))
        # Solid deep orbital socket housing (welds rear cranium, bridge, and cheek -> ZERO light leaks!)
        head_cubes.append(_c(
            s * (bridge_hw - 0.14), s * (skull_hw * 0.90),
            eye_y0 - 0.14, eye_y1 + 0.12,
            eye_z_front + 0.46, eye_z_back + 0.26,
            "socket_dark",
        ))
        # Sculpted protective lower-outer eyelid & zygomatic skin rim cradling the eye cleanly!
        head_cubes.append(_c(
            s * (bridge_hw * 0.92), s * (skull_hw * 0.96),
            eye_y0 - 0.20, eye_y0 + 0.20,
            eye_z_front - 0.18, eye_z_back + 0.18,
            "cheek_rim",
            rot_deg=[3.0, s * -16.0, 0.0],
            piv=[s * (skull_hw * 0.74), eye_y0, eye_z_front + 0.55],
        ))
        # Sleek outer-posterior orbital temple wall wrapping cleanly up to the eye's outer corner!
        # Covers the side face of the eyeball cube completely so ONLY ONE clean angled cornea plane shows!
        head_cubes.append(_c(
            s * (skull_hw * 0.78), s * (skull_hw * 0.98),
            eye_y0 - 0.12, eye_y1 + 0.16,
            eye_z_front + 0.34, eye_z_back + 0.28,
            "face_black",
            rot_deg=[0.0, s * -16.0, 0.0],
            piv=[s * (skull_hw * 0.88), eye_yc, eye_z_back],
        ))
        # Dark fleshy inner mouth side-cheek liner (seals mouth corners cleanly during 40-deg roar!)
        head_cubes.append(_c(
            s * (muzzle_hw * 0.56), s * (muzzle_hw * 0.82),
            hy - 1.98, hy - 1.00,
            eye_z_front + 0.10, eye_z_back + 0.35,
            "mouth_throat",
        ))
        # Deep sculpted recessed nostril pit & outer nose ala
        head_cubes.append(_c(
            s * (0.26 * hw_s), s * (0.94 * hw_s),
            hy - 0.42, hy + 0.12,
            nose_front_z - 0.08, nose_front_z + 0.22,
            "nostril_pit",
        ))
        head_cubes.append(_c(
            s * (0.94 * hw_s), s * (nose_hw * 0.98),
            hy - 0.56, hy + 0.18,
            nose_front_z - 0.03, nose_front_z + 0.28,
            "nose_pad",
        ))
        # Clean v7 Curved Ivory Upper Canine (100% sealed inside closed jaw; dedicated fang pass later!)
        cx_u = s * (1.18 * hw_s)
        cz_u = snout_front_z + 0.50
        head_cubes.append(_c(
            cx_u - 0.20 * hw_s, cx_u + 0.20 * hw_s,
            hy - 1.84, hy - 1.14,
            cz_u - 0.20, cz_u + 0.20,
            "tooth_ivory",
            rot_deg=[-5.0, 0.0, s * 4.0],
            piv=[cx_u, hy - 1.28, cz_u],
        ))
        head_cubes.append(_c(
            cx_u - 0.12 * hw_s, cx_u + 0.12 * hw_s,
            hy - 2.12, hy - 1.72,
            cz_u - 0.12, cz_u + 0.12,
            "tooth_tip",
            rot_deg=[-11.0, 0.0, s * 6.0],
            piv=[cx_u, hy - 1.78, cz_u],
        ))
        head_cubes.append(_c(
            s * (1.02 * hw_s), s * (1.30 * hw_s),
            hy - 1.52, hy - 1.16,
            cz_u + 0.42, eye_z_back + 0.08,
            "tooth_ivory",
        ))

    # =========================================================================
    # 3. SOLIDLY-EMBEDDED NATURAL PREDATOR EYES, FLUSH LIDS & SCOWLING BROWS
    #    - Eyeball extends solidly INTO the nasal bridge, rear cranium, AND
    #      lower cheek floor -> ZERO air gap from ANY macro angle!
    #    - Glossy dark iris + crisp natural specular catchlight are PAINTED
    #      directly onto the eyeball's 4-texel/px cornea face -> ZERO floating
    #      white brick sticking out from the side!
    # =========================================================================
    eye_sub_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        # Deep, solid, single-plane predator eyeball angled 26 deg outward so ONE clean cornea plane
        # reads naturally from Front, Hero 3/4, Head Detail, AND Side (outer side tucked behind temple wall!)
        eye_piv = [s * (bridge_hw + 0.58 * hw_s), eye_yc, eye_z_front + 0.42]
        head_cubes.append(_c(
            s * (bridge_hw - 0.26 * hw_s), s * (bridge_hw + 1.06 * hw_s),
            eye_y0 - 0.14, eye_y1 - 0.04,
            eye_z_front + 0.08, eye_z_back + 0.18,
            f"eye_cornea_{tag}",
            rot_deg=[1.5, s * -26.0, 0.0],
            piv=eye_piv,
        ))

        # Sculpted 3-Segment Curved Supraorbital Brow Arch (brow_l / brow_r):
        # Smooth organic curve right above the eye (inner nasal blend -> arched mid crest -> curved outer taper)
        # Replaces the single sharp rectangular shelf with a natural rounded badger brow!
        brow_piv = [s * (bridge_hw + 0.56 * hw_s), eye_y1 + 0.04, eye_z_front + 0.26]
        brow_cubes = [
            # 1. Inner medial brow slope blending gently into the nasal bridge
            _c(
                s * (bridge_hw * 0.72), s * (bridge_hw + 0.42 * hw_s),
                eye_y1 - 0.09 * bs_s, eye_y1 + 0.13 * bs_s,
                eye_z_front - 0.26, eye_z_front + 0.62,
                "brow_black",
                rot_deg=[8.0, s * -6.0, s * (-14.0 * bs_s)],
                piv=[s * (bridge_hw + 0.08 * hw_s), eye_y1 + 0.02, eye_z_front + 0.10],
            ),
            # 2. Central curved supraorbital arch peaking smoothly over the eye
            _c(
                s * (bridge_hw + 0.22 * hw_s), s * (bridge_hw + 0.94 * hw_s),
                eye_y1 - 0.05 * bs_s, eye_y1 + 0.16 * bs_s,
                eye_z_front - 0.20, eye_z_back + 0.16,
                "brow_black",
                rot_deg=[6.0, s * -20.0, s * (-3.0 * bs_s)],
                piv=[s * (bridge_hw + 0.58 * hw_s), eye_y1 + 0.05, eye_z_front + 0.28],
            ),
            # 3. Outer lateral brow tail curving softly DOWNWARD into the rear temple (ZERO pointy corner!)
            _c(
                s * (bridge_hw + 0.74 * hw_s), s * (skull_hw * 0.96),
                eye_y1 - 0.14 * bs_s, eye_y1 + 0.10 * bs_s,
                eye_z_front + 0.10, eye_z_back + 0.24,
                "brow_black",
                rot_deg=[4.0, s * -34.0, s * (17.0 * bs_s)],
                piv=[s * (bridge_hw + 0.88 * hw_s), eye_y1 + 0.02, eye_z_front + 0.45],
            ),
        ]

        # Flush Articulated Upper Eyelid (lid_l / lid_r):
        lid_piv = [s * (bridge_hw + 0.58 * hw_s), eye_y1 - 0.02, eye_z_front + 0.42]
        lid_cubes = [
            _c(
                s * (bridge_hw - 0.18 * hw_s), s * (bridge_hw + 1.09 * hw_s),
                eye_y1 - 0.16, eye_y1 + 0.04,
                eye_z_front + 0.04, eye_z_back + 0.14,
                "lid_black",
                rot_deg=[1.5, s * -26.0, 0.0],
                piv=eye_piv,
            ),
        ]
        eye_sub_bones.extend([
            {"name": f"brow_{tag}", "parent": "head", "pivot": brow_piv, "cubes": brow_cubes},
            {"name": f"lid_{tag}",  "parent": "head", "pivot": lid_piv,  "cubes": lid_cubes},
        ])

    # =========================================================================
    # 4. TINY FLUSH C-RIDGE EARS (Authentic Nearly-Earless Mellivora capensis!)
    # =========================================================================
    ear_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        ear_piv = [s * (skull_hw * 0.98), hy + 0.22, hz - 0.35]
        ear_cubes = [
            _c(
                s * (skull_hw * 0.92), s * (skull_hw * 0.92 + 0.52 * hw_s),
                hy - 0.40, hy + 0.82,
                hz - 0.72, hz + 0.22,
                "ear_rim",
                rot_deg=[4.0, s * -16.0, s * 6.0],
                piv=ear_piv,
            ),
            _c(
                s * (skull_hw * 0.94), s * (skull_hw * 0.94 + 0.46 * hw_s),
                hy + 0.54, hy + 0.94,
                hz - 0.52, hz + 0.30,
                "ear_rim",
                rot_deg=[-8.0, s * -18.0, s * 10.0],
                piv=ear_piv,
            ),
            _c(
                s * (skull_hw * 0.94 + 0.14 * hw_s), s * (skull_hw * 0.94 + 0.48 * hw_s),
                hy - 0.22, hy + 0.58,
                hz - 0.76, hz - 0.16,
                "ear_inner",
                rot_deg=[4.0, s * -16.0, s * 6.0],
                piv=ear_piv,
            ),
        ]
        ear_bones.append({"name": f"ear_{tag}", "parent": "head", "pivot": ear_piv, "cubes": ear_cubes})

    # =========================================================================
    # 5. HEAVY CRUSHING LOWER JAW, LOWER CANINES/INCISORS & ARTICULATED TONGUE
    # =========================================================================
    jaw_piv = [0.0, hy - 1.44, eye_z_back + 0.18]   # [0.0, 6.21, -9.52]
    jaw_h   = 1.04 * jd_s
    jaw_y1  = hy - 1.34                              # 6.31 px
    jaw_y0  = jaw_y1 - jaw_h                         # 5.27 px
    jaw_hw  = muzzle_hw * 0.84                       # 1.75 px
    chin_z  = snout_front_z + 0.14                   # -13.34 px

    jaw_cubes = [
        _c(-jaw_hw, jaw_hw, jaw_y0, jaw_y1,
           chin_z, jaw_piv[2] + 0.85, "jaw_black"),
        _c(-jaw_hw * 1.12, jaw_hw * 1.12, jaw_y0 + 0.08, jaw_y1 + 0.28,
           jaw_piv[2] - 0.85, jaw_piv[2] + 1.25, "jaw_black"),
        _c(-jaw_hw * 0.74, jaw_hw * 0.74, jaw_y0 - 0.12 * jd_s, jaw_y0 + 0.30,
           chin_z + 0.24, jaw_piv[2] + 0.50, "throat_black",
           rot_deg=[-4.0, 0.0, 0.0], piv=[0.0, jaw_y0 + 0.08, (chin_z + jaw_piv[2]) * 0.5]),
        _c(-jaw_hw * 0.64, jaw_hw * 0.64, jaw_y1 - 0.42, jaw_y1 - 0.04,
           chin_z + 0.30, jaw_piv[2] + 0.20, "mouth_floor"),
        _c(-0.66 * hw_s, 0.66 * hw_s, jaw_y1 - 0.16, jaw_y1 + 0.28,
           chin_z + 0.20, chin_z + 0.48, "tooth_ivory"),
    ]

    for s in (1, -1):
        cx_l = s * (0.92 * hw_s)
        cz_l = chin_z + 0.40
        jaw_cubes.append(_c(
            cx_l - 0.17 * hw_s, cx_l + 0.17 * hw_s,
            jaw_y1 - 0.16, jaw_y1 + 0.44,
            cz_l - 0.17, cz_l + 0.17,
            "tooth_ivory",
            rot_deg=[8.0, 0.0, s * -4.0],
            piv=[cx_l, jaw_y1, cz_l],
        ))
        jaw_cubes.append(_c(
            cx_l - 0.11 * hw_s, cx_l + 0.11 * hw_s,
            jaw_y1 + 0.36, jaw_y1 + 0.66,
            cz_l - 0.11, cz_l + 0.11,
            "tooth_tip",
            rot_deg=[14.0, 0.0, s * -6.0],
            piv=[cx_l, jaw_y1 + 0.40, cz_l],
        ))
        jaw_cubes.append(_c(
            s * (0.84 * hw_s), s * (1.12 * hw_s),
            jaw_y1 - 0.14, jaw_y1 + 0.22,
            cz_l + 0.44, jaw_piv[2] - 0.18,
            "tooth_ivory",
        ))

    tongue_piv = [0.0, jaw_y1 - 0.16, jaw_piv[2] - 0.35]
    tongue_cubes = [
        _c(-0.74 * hw_s, 0.74 * hw_s, jaw_y1 - 0.30, jaw_y1 + 0.04,
           chin_z + 1.05, jaw_piv[2] - 0.10, "tongue_pink"),
        _c(-0.56 * hw_s, 0.56 * hw_s, jaw_y1 - 0.24, jaw_y1 + 0.02,
           chin_z + 0.48, chin_z + 1.24, "tongue_tip",
           rot_deg=[8.0, 0.0, 0.0], piv=[0.0, jaw_y1 - 0.10, chin_z + 1.15]),
    ]

    bones = []
    if include_neck:
        bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []})
        bones.append({"name": "neck", "parent": "root", "pivot": neck_piv, "cubes": neck_cubes})
        head_parent = "neck"
    else:
        bones.append({"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []})
        head_parent = "root"

    bones.append({"name": "head", "parent": head_parent, "pivot": head_piv, "cubes": head_cubes})
    bones.extend(eye_sub_bones)
    bones.extend(ear_bones)
    bones.append({"name": "jaw", "parent": "head", "pivot": jaw_piv, "cubes": jaw_cubes})
    bones.append({"name": "tongue", "parent": "jaw", "pivot": tongue_piv, "cubes": tongue_cubes})
    return bones


# ---------------------------------------------------------------------------
# Color Palettes & Crisp 4-Texel/px Minecraft Pixel-Art Painter
# ---------------------------------------------------------------------------
PLAIN_COLORS = {
    "neck_black":   (118, 122, 128),
    "throat_black": (106, 110, 116),
    "face_black":   (132, 136, 142),
    "brow_black":   (118, 122, 130),
    "cheek_rim":    (128, 132, 138),
    "lip_black":    (124, 128, 134),
    "muzzle_dark":  (138, 142, 148),
    "nose_pad":     (88,  92,  98),
    "nose_top":     (104, 108, 114),
    "nostril_pit":  (50,  52,  56),
    "jaw_black":    (126, 130, 136),
    "mantle_edge":  (224, 222, 216),
    "mantle_mid":   (206, 204, 198),
    "mantle_top":   (192, 190, 184),
    "socket_dark":  (70,  72,  78),
    "eye_cornea_l": (30,  32,  38),
    "eye_cornea_r": (30,  32,  38),
    "lid_black":    (110, 114, 120),
    "ear_rim":      (108, 112, 118),
    "ear_inner":    (66,  68,  74),
    "mouth_palate": (182, 112, 118),
    "mouth_floor":  (174, 106, 112),
    "mouth_gum":    (194, 120, 126),
    "mouth_throat": (98,  52,  58),
    "tongue_pink":  (208, 126, 132),
    "tongue_tip":   (218, 138, 142),
    "tooth_root":   (222, 210, 184),
    "tooth_ivory":  (242, 236, 218),
    "tooth_tip":    (252, 248, 236),
}

MANTLE_COLORS = {
    "neck_black":   (30,  28,  30),
    "throat_black": (24,  22,  24),
    "face_black":   (35,  33,  35),
    "brow_black":   (25,  24,  26),
    "cheek_rim":    (31,  29,  31),
    "lip_black":    (30,  28,  30),
    "muzzle_dark":  (43,  41,  43),
    "nose_pad":     (22,  21,  23),
    "nose_top":     (50,  48,  51),
    "nostril_pit":  (9,   9,   11),
    "jaw_black":    (32,  30,  32),
    "mantle_edge":  (224, 218, 206),
    "mantle_mid":   (196, 190, 179),
    "mantle_top":   (176, 171, 162),
    "socket_dark":  (16,  15,  17),
    "eye_cornea_l": (12,  11,  14),
    "eye_cornea_r": (12,  11,  14),
    "lid_black":    (26,  25,  27),
    "ear_rim":      (26,  24,  26),
    "ear_inner":    (14,  13,  15),
    "mouth_palate": (152, 64,  70),
    "mouth_floor":  (142, 58,  64),
    "mouth_gum":    (176, 78,  84),
    "mouth_throat": (66,  22,  26),
    "tongue_pink":  (192, 88,  94),
    "tongue_tip":   (208, 104, 110),
    "tooth_root":   (214, 196, 158),
    "tooth_ivory":  (240, 228, 200),
    "tooth_tip":    (253, 249, 236),
}


def make_painter(plain=False):
    pal = PLAIN_COLORS if plain else MANTLE_COLORS

    def colour(box, face, wx, wy, wz):
        part = box.get("_part", "face_black")
        base = pal.get(part, (140, 140, 140))

        # --- Single-Plane Painted Predator Eye (ONE Crisp Catchlight — Zero Double Dot!) ---
        if part in ("eye_cornea_l", "eye_cornea_r"):
            ax = abs(wx)
            if face == "north":
                # Single crisp white catchlight on the upper-outer cornea (ONE dot only!)
                if 2.18 <= ax <= 2.48 and 8.16 <= wy <= 8.44:
                    return (252, 253, 255)
                # Subtle warm dark-espresso iris ring framing the obsidian center pupil
                dx = (ax - 2.16) / 0.42
                dy = (wy - 8.14) / 0.34
                dist2 = dx * dx + dy * dy
                if dist2 < 0.40:
                    return (9, 9, 12) if not plain else (22, 24, 28)
                if dist2 < 0.90:
                    return (42, 30, 22) if not plain else (52, 56, 62)
                return (18, 16, 18) if not plain else (36, 38, 44)
            # Side & other faces stay dark socket tone — NEVER a second white dot!
            return (16, 15, 17) if not plain else (36, 38, 44)

        if plain:
            fm = {"up": 1.06, "down": 0.84, "north": 1.00, "south": 0.94, "east": 0.96, "west": 0.96}.get(face, 1.0)
            return shade(base, fm)

        # Crisp Minecraft pixel-art fur grain & directional texture variation
        gx = math.floor(wx * 2.2)
        gy = math.floor(wy * 2.2)
        gz = math.floor(wz * 1.4)
        n1 = _hash(gx, gy, gz, 11)
        n2 = _hash(math.floor(wx * 3.8), math.floor(wy * 3.8), math.floor(wz * 2.6), 29)

        if part in ("mantle_edge", "mantle_mid", "mantle_top"):
            delta = (n1 - 0.5) * 0.22 + (n2 - 0.5) * 0.10
            if part == "mantle_edge" and face in ("east", "west", "north"):
                delta += 0.06
            if part == "mantle_top" and n1 < 0.30:
                delta -= 0.09
            col = shade(base, 1.0 + delta)
            if face == "down":
                col = shade(col, 0.84)
            return col

        if part in ("face_black", "neck_black", "throat_black", "brow_black", "cheek_rim", "lip_black", "jaw_black", "muzzle_dark"):
            delta = (n1 - 0.5) * 0.26 + (n2 - 0.5) * 0.12
            if face == "up":
                delta += 0.10
            elif face == "down":
                delta -= 0.12
            return shade(base, max(0.65, 1.0 + delta))

        if part in ("tooth_root", "tooth_ivory", "tooth_tip"):
            t = max(0.0, min(1.0, (wy - 5.5) / 1.2))
            return mix(base, (253, 250, 240), 0.18 + 0.22 * (1.0 - t))

        if part in ("mouth_palate", "mouth_floor", "mouth_gum", "tongue_pink", "tongue_tip"):
            return shade(base, 0.94 + n2 * 0.12)

        return base

    return colour


def build_model(plain=False, include_neck=True):
    raw_bones = build_head_bones(include_neck=include_neck)
    clashes = face_clashes(raw_bones)
    bones, rows, w, h = paint_faces(raw_bones, TEXELS, make_painter(plain=plain), world_coords=True)
    return {
        "bones": bones,
        "tex_w": w,
        "tex_h": h,
        "rows": rows,
        "clashes": clashes,
    }


def check_head_stats():
    m = build_model(plain=False, include_neck=True)
    total_cubes = sum(len(b["cubes"]) for b in m["bones"])
    head_only_cubes = sum(len(b["cubes"]) for b in m["bones"] if b["name"] != "neck")
    print(f"Honey Badger Stage 1 Head v5: {len(m['bones'])} bones, {head_only_cubes} head cubes "
          f"(+{total_cubes - head_only_cubes} neck stub = {total_cubes} total), "
          f"tex={m['tex_w']}x{m['tex_h']}, face_clashes={len(m['clashes'])}")
    if m["clashes"]:
        for cl in m["clashes"][:10]:
            print("  CLASH:", cl)
    return m


if __name__ == "__main__":
    check_head_stats()
