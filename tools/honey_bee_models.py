"""East African Lowland Honeybee (Apis mellifera scutellata) — Unified 26-Cube Model & Paint Builder (v2).

Phase 1 of East African Honey Bees (docs/plans/east-african-honey-bees.md) — antcolonies:honey_bee.
ONE unified 24-28 cube model used identically across Hero real mobs (foragers/guards), the ~230-bee
living hive curtain, and the ~100-130-bee angry pursuit swarm (zero low-poly vs high-poly mismatch!).

Scale: MODEL_SCALE = 0.142 (112.676 model px = 1.0 real block; 1 px = 0.008875 blocks).
  - Worker (26 cubes, 28 w/ pollen baskets): ~0.23 blocks (~25.8 px head-to-tip)
  - Drone  (26 cubes, wrap-around eyes):     ~0.28 blocks (broader barrel, blunt darker tail)
  - Queen  (27 cubes, 4-seg royal abdomen):  ~0.34 blocks (sleek elongated golden-amber abdomen)

Clever 26-cube craft tricks matching references/inspiration/honey_bee.png:
  1. 3D Fluffy Golden Thorax Mane (4 cubes): 1 hunched core + 3 bold thin alpha-cutout stepped
     fur-tuft fins (radial front collar halo + twin angled dorsal-shoulder mane crests).
  2. Bent Elbowed Antennae (2 cubes): 2 thin alpha-cutout vertical cards with crisp L-shaped
     geniculate bee antennae (saves 2 cubes with zero loss in silhouette).
  3. Raised Glossy Compound Eyes (2 cubes on 1 tilted shield head): jet-black vertical ovals with
     a crisp upper-front pale-grey pixel glint framing a warm golden-brown fuzzy face & mandibles.
  4. 3-Segment Downward-Curved Tapered Abdomen (3 cubes, 3 articulated bones): classic scutellata
     darker espresso-black & glowing honey-gold bands; curls deeply for stinging.
  5. Coupled Frosted Veined Wings (2 cubes): broad rounded stepped-pixel almond silhouette with
     frosted milky translucent mosaic cells and smoky pixel veins (RenderType.entityTranslucent).
  6. 6 Articulated 2-Segment Banded Legs (12 cubes): dark espresso legs with bold honey-gold
     knee/ankle bands, exact y = 0.000 ground contact, plus toggleable hind-leg pollen baskets (+2).

Run:
    python tools/honey_bee_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png, face_clashes,
    euler, mat_mul, mat_vec, vadd, vsub,
)

MODEL_SCALE = 0.142  # 112.676 model px = 1.0 real block (~0.23b Worker!)
TEXELS = 3.5         # crisp 256x256 RGBA pixel art (4.5-5.0 on cutout fur/antennae/wings!)

# Exact East African Lowland Honeybee (Apis mellifera scutellata) palette tuned to reference sheet
PALETTE = {
    # Warm golden-orange / cinnamon fluffy thorax fur
    "fur_tip":      (252, 192, 52),   # bright sunlit golden fur spike tips
    "fur_bright":   (244, 166, 34),   # vibrant honey-amber fur crown
    "fur_gold":     (218, 130, 22),   # warm rich amber-orange core fur
    "fur_cinnamon": (162, 86, 18),    # burnt-cinnamon fur shadow & roots
    "fur_dark":     (96, 48, 16),     # dark umber dorsal scutum saddle
    "chest_dark":   (44, 28, 17),     # dark espresso ventral chest

    # Head, face & glossy eyes
    "face_bright":  (212, 144, 48),   # warm golden-ochre forehead & nose bridge
    "face_gold":    (176, 112, 34),   # honey-brown face
    "face_mid":     (124, 74, 26),    # toasted umber cheeks
    "face_dark":    (52, 32, 18),     # dark brow & twin mandibles
    "eye_black":    (18, 18, 23),     # deep jet-charcoal compound eye
    "eye_edge":     (40, 39, 48),     # crisp dark slate eye rim
    "eye_glint":    (186, 192, 204),  # signature reference upper-front pixel glint
    "ant_dark":     (30, 25, 24),     # charcoal-espresso elbowed antenna
    "ant_hi":       (78, 68, 62),     # crisp highlight on elbow bend

    # Scutellata banded abdomen (bold dark espresso-black + glowing honey-gold bands!)
    "ab_gold_hi":   (252, 186, 38),   # glowing honey-gold dorsal highlight
    "ab_gold":      (230, 152, 24),   # vibrant golden-amber band
    "ab_amber":     (178, 102, 18),   # rich warm ochre band border
    "ab_dark":      (36, 24, 17),     # deep espresso-black scutellata stripe
    "ab_deep":      (22, 16, 14),     # darkest shadow & pointed stinger tip
    "ab_belly_g":   (204, 142, 38),   # warm golden underside sternite
    "ab_belly_d":   (48, 32, 20),     # dark underside band

    # Queen royal amber-gold accents
    "queen_gold":   (248, 184, 52),
    "queen_copper": (198, 110, 26),
    "queen_dark":   (68, 36, 18),

    # Banded dark-espresso & honey-gold legs + bright savanna pollen baskets
    "leg_dark":     (34, 24, 19),
    "leg_mid":      (58, 40, 26),
    "leg_gold":     (238, 162, 28),
    "leg_claw":     (20, 15, 13),
    "pollen_hi":    (254, 208, 40),
    "pollen_mid":   (232, 154, 18),

    # Sleek curved fang-like retractable stinger (100% tucked at rest, pops sharply when deployed!)
    "sting_base":   (152, 84, 36),    # warm burnished amber-mahogany chitin socket base
    "sting_shaft":  (34, 22, 22),     # glossy dark obsidian-mahogany curved fang body
    "sting_edge":   (156, 160, 174),  # crisp glossy specular highlight along outer crescent ridge
    "sting_tip":    (14, 10, 13),     # razor-sharp jet obsidian pinpoint tip

    # Frosted milky-sky translucent veined wings (alpha 160-238)
    "wing_cell_a":  (238, 244, 252),  # bright frosted milk-glass pixel cell
    "wing_cell_b":  (210, 220, 234),  # soft cool-grey mosaic pixel cell
    "wing_vein":    (128, 136, 150),  # crisp smoky branching wing veins
    "wing_costal":  (98, 104, 118),   # stronger leading costal spar vein
}

PLAIN_PALETTE = {
    "thorax_core":       (222, 144, 32),
    "thorax_ruff_front": (246, 184, 56),
    "thorax_mane_l":     (238, 166, 44),
    "thorax_mane_r":     (238, 166, 44),
    "head_core":         (164, 106, 44),
    "eye_l":             (32, 32, 38),
    "eye_r":             (32, 32, 38),
    "ant_l":             (52, 46, 44),
    "ant_r":             (52, 46, 44),
    "abdomen_1":         (232, 158, 30),
    "abdomen_2":         (86, 54, 28),
    "abdomen_3":         (48, 32, 22),
    "abdomen_4":         (36, 24, 18),
    "wing_l":            (214, 228, 244),
    "wing_r":            (214, 228, 244),
    "leg_femur":         (74, 48, 30),
    "leg_tibia":         (118, 78, 36),
    "pollen":            (250, 198, 36),
    "stinger_1":         (156, 78, 42),
    "stinger_2":         (74, 34, 34),
    "stinger_3":         (26, 18, 22),
}


def _world_cube_corners(c):
    ox, oy, oz = c["origin"]
    sx, sy, sz = c["size"]
    rot = c.get("rotation")
    piv = c.get("pivot", [0.0, 0.0, 0.0])
    m = euler(rot) if rot and any(abs(r) > 1e-6 for r in rot) else None
    pts = []
    for dx in (0.0, sx):
        for dy in (0.0, sy):
            for dz in (0.0, sz):
                p = [ox + dx, oy + dy, oz + dz]
                if m is not None:
                    tr = mat_vec(m, vsub(p, piv))
                    p = vadd(piv, tr)
                pts.append(p)
    return pts


def compute_bounds(bones, pose=None):
    pose = pose or {}
    by_name = {b["name"]: b for b in bones}
    world_xf = {}

    def get_xf(name):
        if name in world_xf:
            return world_xf[name]
        b = by_name[name]
        piv = list(b.get("pivot", [0.0, 0.0, 0.0]))
        rest_r = list(b.get("rotation", [0.0, 0.0, 0.0]))
        ch = pose.get(name, {})
        pr = ch.get("rotation", [0.0, 0.0, 0.0])
        pp = ch.get("position", [0.0, 0.0, 0.0])
        ps = ch.get("scale", [1.0, 1.0, 1.0])
        tot_r = [rest_r[i] + pr[i] for i in range(3)]
        rm = euler(tot_r)
        sm = [[rm[r][c] * ps[c] for c in range(3)] for r in range(3)]
        parent = b.get("parent")
        if parent and parent in by_name:
            pm, pt = get_xf(parent)
            M = mat_mul(pm, sm)
            inner = vsub(vadd(piv, pp), mat_vec(sm, piv))
            T = vadd(mat_vec(pm, inner), pt)
        else:
            M = sm
            T = vsub(vadd(piv, pp), mat_vec(sm, piv))
        world_xf[name] = (M, T)
        return M, T

    lo = [1e9, 1e9, 1e9]
    hi = [-1e9, -1e9, -1e9]
    for b in bones:
        M, T = get_xf(b["name"])
        for c in b.get("cubes", []):
            for p in _world_cube_corners(c):
                wp = vadd(mat_vec(M, p), T)
                for k in range(3):
                    lo[k] = min(lo[k], wp[k])
                    hi[k] = max(hi[k], wp[k])
    return lo, hi


def _build_leg_pair(bones, idx, side, s, hip_piv, femur_len, femur_w, femur_d,
                    tibia_len, tibia_w, tibia_d, femur_rot, tibia_rot,
                    with_pollen=False):
    f_name = f"leg_{side}{idx}_femur"
    t_name = f"leg_{side}{idx}_tibia"

    hx, hy, hz = hip_piv
    fc = [
        cube(
            [hx - femur_w * 0.5, hy - femur_len, hz - femur_d * 0.5],
            [hx + femur_w * 0.5, hy + 0.15,      hz + femur_d * 0.5],
            "leg_femur",
        )
    ]
    fc[0]["_leg_idx"] = idx
    fc[0]["_seg"] = "femur"

    bones.append({
        "name": f_name,
        "parent": "body",
        "pivot": [round(hx, 3), round(hy, 3), round(hz, 3)],
        "rotation": [round(r, 3) for r in femur_rot],
        "cubes": fc,
    })

    kx, ky, kz = hx, hy - femur_len + 0.15, hz
    tc = [
        cube(
            [kx - tibia_w * 0.5, ky - tibia_len, kz - tibia_d * 0.5],
            [kx + tibia_w * 0.5, ky + 0.10,      kz + tibia_d * 0.5],
            "leg_tibia",
        )
    ]
    tc[0]["_leg_idx"] = idx
    tc[0]["_seg"] = "tibia"

    bones.append({
        "name": t_name,
        "parent": f_name,
        "pivot": [round(kx, 3), round(ky, 3), round(kz, 3)],
        "rotation": [round(r, 3) for r in tibia_rot],
        "cubes": tc,
    })

    if with_pollen:
        px0 = kx + s * (tibia_w * 0.42)
        px1 = kx + s * (tibia_w * 0.42 + 1.05)
        pc = [
            cube(
                [min(px0, px1), ky - tibia_len * 0.72, kz - tibia_d * 0.54],
                [max(px0, px1), ky - tibia_len * 0.14, kz + tibia_d * 0.54],
                "pollen",
            )
        ]
        bones.append({
            "name": f"pollen_{side}",
            "parent": t_name,
            "pivot": [round(kx + s * tibia_w * 0.5, 3), round(ky - tibia_len * 0.42, 3), round(kz, 3)],
            "cubes": pc,
        })


def build_bones(caste="worker", pollen=False):
    assert caste in ("worker", "drone", "queen")

    if caste == "worker":
        s_w, s_h, s_l = 1.00, 1.00, 1.00
        ab_scale = (1.00, 1.00, 1.00)
        head_w, head_h, head_d = 6.0, 6.2, 4.0
        eye_h, eye_d, eye_out = 5.1, 2.8, 0.78
        ab_extra = False
        wing_len, wing_w = 15.6, 7.0
    elif caste == "drone":
        s_w, s_h, s_l = 1.22, 1.16, 1.14
        ab_scale = (1.24, 1.18, 1.14)
        head_w, head_h, head_d = 7.2, 7.1, 4.5
        eye_h, eye_d, eye_out = 6.3, 3.6, 1.08
        ab_extra = False
        wing_len, wing_w = 18.8, 8.2
    else:  # queen
        s_w, s_h, s_l = 1.08, 1.06, 1.10
        ab_scale = (1.06, 1.02, 1.18)
        head_w, head_h, head_d = 5.9, 6.0, 3.9
        eye_h, eye_d, eye_out = 4.8, 2.6, 0.70
        ab_extra = True
        wing_len, wing_w = 17.8, 7.4

    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0]}]

    # =========================================================================
    # 1. THORAX + BOLD 3D FLUFFY GOLDEN MANE FINS (4 cubes total!)
    # =========================================================================
    y_chest = 5.45 * s_h
    th_w = 7.2 * s_w
    th_h = 6.9 * s_h
    th_z0 = -8.0 * s_l
    th_z1 = -1.1 * s_l
    th_zc = 0.5 * (th_z0 + th_z1)
    th_yc = y_chest + th_h * 0.5

    body_cubes = [
        # Cube 1: Solid hunched fuzzy thorax core
        cube(
            [-th_w * 0.5, y_chest, th_z0],
            [+th_w * 0.5, y_chest + th_h, th_z1],
            "thorax_core",
        ),
        # Cube 2: Bold Front Fur Collar Halo (spiky golden ruff bursting behind head & eyes!)
        rot_cube(
            [-th_w * 0.78, y_chest - 0.85 * s_h, th_z0 + 0.55],
            [+th_w * 0.78, y_chest + th_h + 2.15 * s_h, th_z0 + 0.65],
            "thorax_ruff_front",
            rotation=[-12.0, 0.0, 0.0],  # slight flare back framing the eyes & brow!
            pivot=[0.0, th_yc, th_z0 + 0.60],
            _texels=4.5,
        ),
        # Cube 3 & 4: Twin angled dorsal-shoulder fur mane crests flaring OUTWARD over shoulders!
        rot_cube(
            [th_w * 0.36, y_chest + 0.50 * s_h, th_z0 - 0.75],
            [th_w * 0.36 + 0.10, y_chest + th_h + 2.25 * s_h, th_z1 + 0.80],
            "thorax_mane_l",
            rotation=[0.0, 0.0, 26.0],   # +Z flares +Y tips OUTWARD toward +X (left shoulder)!
            pivot=[th_w * 0.36, y_chest + th_h * 0.58, th_zc],
            _texels=4.5,
        ),
        rot_cube(
            [-th_w * 0.36 - 0.10, y_chest + 0.50 * s_h, th_z0 - 0.75],
            [-th_w * 0.36, y_chest + th_h + 2.25 * s_h, th_z1 + 0.80],
            "thorax_mane_r",
            rotation=[0.0, 0.0, -26.0],  # -Z flares +Y tips OUTWARD toward -X (right shoulder)!
            pivot=[-th_w * 0.36, y_chest + th_h * 0.58, th_zc],
            _texels=4.5,
        ),
    ]

    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": [0.0, round(th_yc, 3), round(th_zc, 3)],
        "cubes": body_cubes,
    })

    # =========================================================================
    # 2. TILTED SHIELD HEAD + RAISED GLOSSY COMPOUND EYES (3 cubes!)
    # =========================================================================
    h_piv_y = y_chest + th_h * 0.48
    h_piv_z = th_z0 + 0.65  # tucked snugly into the fiery golden collar ruff!
    hy0 = y_chest - 0.40 * s_h
    hy1 = hy0 + head_h
    hz1 = th_z0 + 0.70
    hz0 = hz1 - head_d

    head_cubes = [
        cube([-head_w * 0.5, hy0, hz0], [+head_w * 0.5, hy1, hz1], "head_core"),
    ]
    if caste == "drone":
        # Drone signature: huge wrap-around glossy compound eyes nearly touching over the top brow!
        for side, s in (("l", 1), ("r", -1)):
            ex_in = s * 0.42
            ex_out = s * (head_w * 0.5 + eye_out)
            head_cubes.append(
                cube(
                    [min(ex_in, ex_out), hy0 + 0.75, hz0 + 0.35],
                    [max(ex_in, ex_out), hy1 + 0.45, hz0 + 0.35 + eye_d],
                    f"eye_{side}",
                )
            )
    else:
        for side, s in (("l", 1), ("r", -1)):
            ex_in = s * (head_w * 0.5 - 0.90)
            ex_out = s * (head_w * 0.5 + eye_out)
            head_cubes.append(
                cube(
                    [min(ex_in, ex_out), hy0 + 0.65, hz0 + 0.25],
                    [max(ex_in, ex_out), hy0 + 0.65 + eye_h, hz0 + 0.25 + eye_d],
                    f"eye_{side}",
                )
            )

    bones.append({
        "name": "head",
        "parent": "body",
        "pivot": [0.0, round(h_piv_y, 3), round(h_piv_z, 3)],
        "rotation": [16.0, 0.0, 0.0],
        "cubes": head_cubes,
    })

    # =========================================================================
    # 3. BENT ELBOWED ALPHA-CUTOUT ANTENNAE (2 cubes!)
    # =========================================================================
    ant_y = hy1 - 1.05
    ant_z = hz0 + 0.12
    for side, s in (("l", 1), ("r", -1)):
        ax = s * (head_w * 0.24)
        ac = [
            cube(
                [ax - 0.06, ant_y - 2.35, ant_z - 5.20],
                [ax + 0.06, ant_y + 2.35, ant_z + 0.20],
                f"ant_{side}",
            )
        ]
        ac[0]["_texels"] = 5.0
        bones.append({
            "name": f"ant_{side}",
            "parent": "head",
            "pivot": [round(ax, 3), round(ant_y, 3), round(ant_z, 3)],
            "rotation": [0.0, round(-s * 18.0, 3), 0.0],
            "cubes": ac,
        })

    # =========================================================================
    # 4. ARTICULATED DOWNWARD-ARCHING TAPERED ABDOMEN (3 cubes; 4 for Queen!)
    # =========================================================================
    aw, ah, al = ab_scale
    ab1_piv = [0.0, y_chest + th_h * 0.52, th_z1 - 0.20]
    ab1_w, ab1_h, ab1_l = 8.2 * aw, 7.3 * ah, 5.5 * al
    ab1_y0 = ab1_piv[1] - ab1_h * 0.52
    ab1_z0 = ab1_piv[2] - 0.35
    ab1_z1 = ab1_z0 + ab1_l

    bones.append({
        "name": "abdomen_1",
        "parent": "body",
        "pivot": [0.0, round(ab1_piv[1], 3), round(ab1_piv[2], 3)],
        "rotation": [-5.0, 0.0, 0.0],
        "cubes": [
            cube([-ab1_w * 0.5, ab1_y0, ab1_z0], [+ab1_w * 0.5, ab1_y0 + ab1_h, ab1_z1], "abdomen_1")
        ],
    })

    ab2_piv = [0.0, ab1_piv[1] - 0.22, ab1_z1 - 0.35]
    ab2_w = (7.2 if caste == "drone" else 6.8) * aw
    ab2_h = (6.4 if caste == "drone" else 6.0) * ah
    ab2_l = 5.1 * al
    ab2_y0 = ab2_piv[1] - ab2_h * 0.50
    ab2_z0 = ab2_piv[2] - 0.35
    ab2_z1 = ab2_z0 + ab2_l

    bones.append({
        "name": "abdomen_2",
        "parent": "abdomen_1",
        "pivot": [0.0, round(ab2_piv[1], 3), round(ab2_piv[2], 3)],
        "rotation": [-11.0, 0.0, 0.0],
        "cubes": [
            cube([-ab2_w * 0.5, ab2_y0, ab2_z0], [+ab2_w * 0.5, ab2_y0 + ab2_h, ab2_z1], "abdomen_2")
        ],
    })

    ab3_piv = [0.0, ab2_piv[1] - 0.22, ab2_z1 - 0.35]
    if caste == "drone":
        ab3_w, ab3_h, ab3_l = 5.2 * aw, 4.6 * ah, 3.6 * al
        ab3_pitch = -11.0
    elif caste == "queen":
        ab3_w, ab3_h, ab3_l = 5.4 * aw, 4.8 * ah, 5.2 * al
        ab3_pitch = -8.0
    else:
        ab3_w, ab3_h, ab3_l = 4.3 * aw, 3.9 * ah, 4.2 * al
        ab3_pitch = -14.0
    ab3_y0 = ab3_piv[1] - ab3_h * 0.50
    ab3_z0 = ab3_piv[2] - 0.35
    ab3_z1 = ab3_z0 + ab3_l

    bones.append({
        "name": "abdomen_3",
        "parent": "abdomen_2",
        "pivot": [0.0, round(ab3_piv[1], 3), round(ab3_piv[2], 3)],
        "rotation": [ab3_pitch, 0.0, 0.0],
        "cubes": [
            cube([-ab3_w * 0.5, ab3_y0, ab3_z0], [+ab3_w * 0.5, ab3_y0 + ab3_h, ab3_z1], "abdomen_3")
        ],
    })

    if ab_extra:
        ab4_piv = [0.0, ab3_piv[1] - 0.20, ab3_z1 - 0.35]
        ab4_w, ab4_h, ab4_l = 3.2 * aw, 3.0 * ah, 4.6 * al
        ab4_y0 = ab4_piv[1] - ab4_h * 0.50
        ab4_z0 = ab4_piv[2] - 0.35
        ab4_z1 = ab4_z0 + ab4_l
        bones.append({
            "name": "abdomen_4",
            "parent": "abdomen_3",
            "pivot": [0.0, round(ab4_piv[1], 3), round(ab4_piv[2], 3)],
            "rotation": [-9.0, 0.0, 0.0],
            "cubes": [
                cube([-ab4_w * 0.5, ab4_y0, ab4_z0], [+ab4_w * 0.5, ab4_y0 + ab4_h, ab4_z1], "abdomen_4")
            ],
        })

    # =========================================================================
    # 4b. TRUE 3D PHYSICAL CURVED FANG STINGER (3 stepped solid tapering cubes — 0 cubes on calm hive wall!)
    #     - 100% hidden inside rear abdomen at rest (& hidden via bone.setHidden(true) when not stinging!)
    #     - Worker: bold downward-hooking 3-segment curved obsidian fang
    #     - Queen:  longer sleek 3-segment curved royal sabre fang
    #     - Drone:  NO stinger (100% biologically accurate!)
    # =========================================================================
    if caste in ("worker", "queen"):
        if caste == "queen":
            st_parent = "abdomen_4"
            st_yc = ab4_y0 + ab4_h * 0.56
            st_z0 = ab4_z0 + 0.45
            k_len = 1.15
        else:
            st_parent = "abdomen_3"
            st_yc = ab3_y0 + ab3_h * 0.58
            st_z0 = ab3_z0 + 0.35
            k_len = 1.00

        # Chain 3 overlapping tapering solid cubes along a smooth downward-hooking fang arc:
        #   seg 1: sturdy root socket (-8 deg) -> seg 2: curved mid-blade (-28 deg) -> seg 3: razor hooked tip (-50 deg)!
        s1_len, s1_w, s1_h = 1.40 * k_len, 1.12, 1.12
        s2_len, s2_w, s2_h = 1.45 * k_len, 0.74, 0.78
        s3_len, s3_w, s3_h = 1.25 * k_len, 0.40, 0.44

        p1 = [0.0, st_yc, st_z0]
        # Advance along -8 deg (in GeckoLib, rotX < 0 pitches +Z DOWN toward -Y!)
        a1 = math.radians(8.0)
        p2 = [0.0, p1[1] - (s1_len - 0.28) * math.sin(a1), p1[2] + (s1_len - 0.28) * math.cos(a1)]
        a2 = math.radians(28.0)
        p3 = [0.0, p2[1] - (s2_len - 0.26) * math.sin(a2), p2[2] + (s2_len - 0.26) * math.cos(a2)]

        st_cubes = [
            rot_cube(
                [-s1_w * 0.5, p1[1] - s1_h * 0.5, p1[2]],
                [+s1_w * 0.5, p1[1] + s1_h * 0.5, p1[2] + s1_len],
                "stinger_1",
                rotation=[-8.0, 0.0, 0.0],
                pivot=p1,
                _texels=5.0,
            ),
            rot_cube(
                [-s2_w * 0.5, p2[1] - s2_h * 0.5, p2[2]],
                [+s2_w * 0.5, p2[1] + s2_h * 0.5, p2[2] + s2_len],
                "stinger_2",
                rotation=[-28.0, 0.0, 0.0],
                pivot=p2,
                _texels=5.0,
            ),
            rot_cube(
                [-s3_w * 0.5, p3[1] - s3_h * 0.5, p3[2]],
                [+s3_w * 0.5, p3[1] + s3_h * 0.5, p3[2] + s3_len],
                "stinger_3",
                rotation=[-50.0, 0.0, 0.0],
                pivot=p3,
                _texels=5.0,
            ),
        ]
        bones.append({
            "name": "stinger",
            "parent": st_parent,
            "pivot": [round(p1[0], 3), round(p1[1], 3), round(p1[2], 3)],
            "cubes": st_cubes,
        })

    # =========================================================================
    # 5. COUPLED FROSTED VEINED TRANSLUCENT WINGS (2 cubes!)
    # =========================================================================
    wy = y_chest + th_h - 0.30
    wz = th_zc + 0.25
    for side, s in (("l", 1), ("r", -1)):
        wx = s * (th_w * 0.30)
        x0 = wx - (0.75 if s > 0 else wing_w - 0.75)
        x1 = x0 + wing_w
        wc = [
            cube([x0, wy - 0.05, wz - 0.45], [x1, wy + 0.07, wz + wing_len], f"wing_{side}")
        ]
        wc[0]["_texels"] = 4.5
        bones.append({
            "name": f"wing_{side}",
            "parent": "body",
            "pivot": [round(wx, 3), round(wy, 3), round(wz, 3)],
            # Swept back & gently out in crisp reference V-dihedral (matches Front/Side/Back/Top!)
            "rotation": [14.0, round(s * 28.0, 3), round(-s * 14.0, 3)],
            "cubes": wc,
        })

    # =========================================================================
    # 6. 6 ARTICULATED 2-SEGMENT BANDED LEGS (12 cubes, +2 optional pollen!)
    # =========================================================================
    leg_scale = 1.0 if caste == "worker" else (1.14 if caste == "drone" else 1.12)
    y_hip = y_chest + 0.55 * s_h
    leg_specs = [
        # Front pair (l1/r1): agile stance reaching exact y = 0.000
        (1, 2.35 * s_w, th_z0 + 1.15 * s_l, 3.22 * leg_scale, 1.15 * s_w, 1.15 * s_w,
         3.62 * leg_scale, 0.92 * s_w, 0.92 * s_w, (-15.0, 14.0, -20.0), (16.0, 0.0, 16.0)),
        # Middle pair (l2/r2): sturdy mid-stance reaching exact y = 0.000 (0.15 px inside flank -> 0 clashes!)
        (2, 2.74 * s_w, th_zc + 0.15 * s_l, 3.28 * leg_scale, 1.32 * s_w, 1.35 * s_w,
         3.62 * leg_scale, 1.08 * s_w, 1.12 * s_w, (4.0, 6.0, -23.0), (8.0, 0.0, 19.0)),
        # Hind pair (l3/r3): longest + broadened corbicula pollen-basket tibia, swept back to exact y = 0.000!
        (3, 2.90 * s_w, th_z1 - 0.55 * s_l, 3.25 * leg_scale, 1.48 * s_w, 1.62 * s_w,
         3.68 * leg_scale, 1.25 * s_w, 1.82 * s_w, (24.0, -10.0, -22.0), (-8.0, 0.0, 18.0)),
    ]

    for idx, xo, zo, fl, fw, fd, tl, tw, td, fr, tr in leg_specs:
        for side, s in (("l", 1), ("r", -1)):
            _build_leg_pair(
                bones, idx, side, s,
                hip_piv=[s * xo, y_hip, zo],
                femur_len=fl, femur_w=fw, femur_d=fd,
                tibia_len=tl, tibia_w=tw, tibia_d=td,
                femur_rot=[fr[0], s * fr[1], s * fr[2]],
                tibia_rot=[tr[0], s * tr[1], s * tr[2]],
                with_pollen=(pollen and caste == "worker" and idx == 3),
            )

    # Auto-ground: exact minY == 0.000 px!
    lo, _ = compute_bounds(bones)
    min_foot_y = lo[1]
    if abs(min_foot_y) > 1e-4:
        dy = -min_foot_y
        for b in bones:
            if b["name"] == "root":
                continue
            b["pivot"][1] = round(b["pivot"][1] + dy, 3)
            for c in b.get("cubes", []):
                c["origin"][1] = round(c["origin"][1] + dy, 3)
                if "pivot" in c:
                    c["pivot"][1] = round(c["pivot"][1] + dy, 3)

    return bones


def _fur_grain(x, y, z):
    ix, iy, iz = int(math.floor(x * 2.1)), int(math.floor(y * 2.1)), int(math.floor(z * 2.1))
    return hash3(ix, iy, iz)


def make_painter(caste="worker", plain=False):
    P = PALETTE

    def colour(c, face, x, y, z):
        part = c.get("_part", "thorax_core")
        ox, oy, oz = c["origin"]
        sx, sy, sz = c["size"]
        u = (x - ox) / max(1e-6, sx)
        v = (y - oy) / max(1e-6, sy)
        w = (z - oz) / max(1e-6, sz)

        if plain:
            base = PLAIN_PALETTE.get(part, (200, 160, 80))
            if part == "thorax_ruff_front" and face not in ("north", "south"):
                return (0, 0, 0, 0)
            if part in ("thorax_mane_l", "thorax_mane_r", "ant_l", "ant_r") and face not in ("east", "west"):
                return (0, 0, 0, 0)
            if part in ("wing_l", "wing_r"):
                if face not in ("up", "down"):
                    return (0, 0, 0, 0)
                return (*base, 175)
            f_shade = {"up": 1.08, "down": 0.80, "north": 0.96, "south": 0.92, "east": 0.98, "west": 0.90}.get(face, 1.0)
            return tuple(int(max(0, min(255, ch * f_shade))) for ch in base) + (255,)

        # 1. THORAX CORE
        if part == "thorax_core":
            g = _fur_grain(x, y, z)
            if face == "down" or v < 0.22:
                return (*mix(P["chest_dark"], P["fur_dark"], 0.30 + 0.30 * g), 255)
            dx_c = abs(u - 0.5) * 2.0
            dz_c = abs(w - 0.5) * 2.0
            saddle = max(0.0, 1.0 - math.hypot(dx_c * 1.15, dz_c * 1.10))
            col = mix(P["fur_cinnamon"], P["fur_bright"], smooth(v * 1.12))
            if v > 0.72:
                col = mix(col, P["fur_tip"], 0.38 + 0.32 * g)
            if face == "up" and saddle > 0.32:
                col = mix(col, P["fur_dark"], (saddle - 0.32) * 0.88)
            col = mix(col, P["fur_tip"] if g > 0.58 else P["fur_cinnamon"], 0.28)
            return (*col, 255)

        # 2. BOLD ALPHA-CUTOUT FRONT FUR COLLAR HALO (signature fiery golden ruff!)
        if part == "thorax_ruff_front":
            if face not in ("north", "south"):
                return (0, 0, 0, 0)
            rx = (u - 0.5) * 2.0
            ry = (v - 0.44) * 2.0
            rad = math.hypot(rx * 1.00, ry * 0.96)
            ang = math.atan2(ry, rx)
            # 24 crisp distinct voxel fur teeth radiating outward around head & cheeks!
            seg_f = (ang + math.pi) / (2.0 * math.pi) * 24.0
            seg = int(math.floor(seg_f))
            in_tooth = abs((seg_f - seg) - 0.5) * 2.0  # 0 at tooth center -> 1 at notch gap!
            base_len = 0.86 + 0.14 * hash3(seg, 7, 13)
            # Crown & upper cheeks burst longest; chin shorter
            if ry < -0.45:
                base_len *= 0.72
            elif ry > 0.15:
                base_len *= 1.04
            # Carve crisp jagged notches between individual fur tufts!
            tooth_len = base_len - 0.16 * (in_tooth * in_tooth)
            if rad < 0.54 or rad > tooth_len:
                return (0, 0, 0, 0)
            tip_t = smooth((rad - 0.56) / max(0.12, tooth_len - 0.56))
            col = mix(P["fur_cinnamon"], P["fur_tip"], 0.25 + 0.75 * tip_t)
            if seg % 2 == 0:
                col = mix(col, P["fur_bright"], 0.35)
            return (*col, 255)

        # 3. BOLD ALPHA-CUTOUT DORSAL-SHOULDER FUR MANE CRESTS
        if part in ("thorax_mane_l", "thorax_mane_r"):
            if face not in ("east", "west"):
                return (0, 0, 0, 0)
            arch = 0.76 + 0.24 * math.sin(math.pi * max(0.0, min(1.0, w)))
            # 12 bold jagged Minecraft fur spikes running along the whole thorax ridge!
            col_f = w * 12.0
            col_i = int(math.floor(col_f))
            in_tooth = abs((col_f - col_i) - 0.5) * 2.0
            tooth_h = arch - 0.04 + 0.08 * hash3(col_i, 19, 3 if part == "thorax_mane_l" else 5) - 0.16 * (in_tooth * in_tooth)
            if v < 0.44 or v > tooth_h:
                return (0, 0, 0, 0)
            if (w < 0.06 or w > 0.94) and v < 0.56:
                return (0, 0, 0, 0)
            tip_t = smooth((v - 0.50) / max(0.12, tooth_h - 0.50))
            col = mix(P["fur_cinnamon"], P["fur_tip"], 0.22 + 0.78 * tip_t)
            if col_i % 2 == 0:
                col = mix(col, P["fur_bright"], 0.35)
            return (*col, 255)

        # 4. HEAD CORE
        if part == "head_core":
            g = _fur_grain(x, y, z)
            dx_c = abs(u - 0.5) * 2.0
            if face == "north":
                if v < 0.17:
                    if dx_c < 0.14:
                        return (*P["face_dark"], 255)
                    return (*mix(P["face_dark"], P["ab_deep"], 0.60), 255)
                if v > 0.85:
                    return (*mix(P["face_dark"], P["fur_dark"], 0.45), 255)
                col = mix(P["face_mid"], P["face_bright"], smooth(1.0 - dx_c * 0.78))
                if v > 0.52 and dx_c < 0.55:
                    col = mix(col, P["fur_bright"], 0.36)
                col = mix(col, P["fur_cinnamon"], 0.16 * g)
                return (*col, 255)
            if face == "up":
                return (*mix(P["face_dark"], P["fur_cinnamon"], 0.38 + 0.25 * g), 255)
            if face == "down":
                return (*P["face_dark"], 255)
            return (*mix(P["face_dark"], P["face_mid"], 0.35 + 0.25 * g), 255)

        # 5. RAISED GLOSSY COMPOUND EYES (+ Crisp Upper-Front Pale-Grey Glint!)
        if part in ("eye_l", "eye_r"):
            if face in ("north", "east", "west"):
                is_outer = (part == "eye_l" and face == "east") or (part == "eye_r" and face == "west")
                if is_outer and 0.62 <= v <= 0.80 and 0.12 <= w <= 0.34:
                    return (*P["eye_glint"], 255)
                if face == "north" and 0.62 <= v <= 0.80:
                    gx = u if part == "eye_l" else (1.0 - u)
                    if 0.30 <= gx <= 0.72:
                        return (*P["eye_glint"], 255)
                edge = (v < 0.10 or v > 0.91)
                return (*(P["eye_edge"] if edge else P["eye_black"]), 255)
            return (*P["eye_black"], 255)

        # 6. BENT ELBOWED ALPHA-CUTOUT ANTENNAE
        if part in ("ant_l", "ant_r"):
            if face not in ("east", "west"):
                return (0, 0, 0, 0)
            def seg_dist(px, py, ax, ay, bx, by):
                abx, aby = bx - ax, by - ay
                t = max(0.0, min(1.0, ((px - ax) * abx + (py - ay) * aby) / max(1e-6, abx * abx + aby * aby)))
                return math.hypot(px - (ax + abx * t), py - (ay + aby * t))
            d1 = seg_dist(w, v, 0.96, 0.50, 0.56, 0.86)
            d2 = seg_dist(w, v, 0.56, 0.86, 0.06, 0.24)
            d = min(d1, d2)
            if d > 0.088:
                return (0, 0, 0, 0)
            if math.hypot(w - 0.56, v - 0.86) < 0.11 or d < 0.032:
                return (*P["ant_hi"], 255)
            return (*P["ant_dark"], 255)

        # 7. BANDED SCUTELLATA ABDOMEN (Crisp Glowing Gold & Espresso-Black Stripes!)
        if part in ("abdomen_1", "abdomen_2", "abdomen_3", "abdomen_4"):
            g = _fur_grain(x, y, z)
            if caste == "queen":
                if part == "abdomen_1":
                    is_gold = (w < 0.36) or (0.62 <= w < 0.94)
                elif part == "abdomen_2":
                    is_gold = (0.18 <= w < 0.58) or (w >= 0.82)
                elif part == "abdomen_3":
                    is_gold = (0.14 <= w < 0.56)
                else:
                    is_gold = (w < 0.28)
                gold_c = mix(P["queen_copper"], P["queen_gold"], 0.45 + 0.45 * v)
                dark_c = P["queen_dark"] if part != "abdomen_4" else P["ab_deep"]
            elif caste == "drone":
                if part == "abdomen_1":
                    is_gold = (w < 0.30) or (0.60 <= w < 0.88)
                elif part == "abdomen_2":
                    is_gold = (0.24 <= w < 0.54)
                else:
                    is_gold = (w < 0.22)
                gold_c = mix(P["ab_amber"], P["ab_gold_hi"], 0.32 + 0.65 * v)
                dark_c = P["ab_dark"] if v > 0.35 else P["ab_deep"]
            else:
                # Worker: vivid golden bands visible cleanly in Hero, Side, Top, AND Back views!
                if part == "abdomen_1":
                    is_gold = (w < 0.30) or (0.62 <= w < 0.96)
                elif part == "abdomen_2":
                    is_gold = (0.32 <= w < 0.72)
                else:
                    is_gold = (w < 0.32)
                gold_c = mix(P["ab_amber"], P["ab_gold_hi"], 0.35 + 0.65 * smooth(v))
                dark_c = P["ab_dark"]

            # On south (rear-facing) end caps of ab1/ab2/ab3, paint curved golden chevron stripe so Back view matches ref!
            if face == "south":
                if part == "abdomen_1":
                    return (*(P["ab_gold_hi"] if v > 0.48 else P["ab_dark"]), 255)
                if part == "abdomen_2":
                    return (*(P["ab_gold"] if 0.38 <= v <= 0.72 else P["ab_dark"]), 255)
                if part == "abdomen_3":
                    return (*(P["ab_amber"] if 0.58 <= v <= 0.78 else P["ab_deep"]), 255)

            if face == "down":
                col = P["ab_belly_g"] if is_gold else P["ab_belly_d"]
                return (*mix(col, P["ab_deep"], 0.14 * g), 255)

            if is_gold:
                dorsal_hi = (1.0 - abs(u - 0.5) * 1.35) * (1.0 if face == "up" else v * 0.65)
                col = mix(P["ab_gold"], P["ab_gold_hi"], max(0.0, min(1.0, dorsal_hi)))
                col = mix(col, P["ab_amber"], 0.14 * g)
                return (*col, 255)
            else:
                col = mix(P["ab_deep"], dark_c, 0.55 + 0.35 * v)
                if face == "up" and abs(u - 0.5) < 0.34:
                    col = mix(col, (72, 48, 34), 0.28)
                return (*col, 255)

        # 8. BROAD ROUNDED FROSTED MILKY TRANSLUCENT VEINED WINGS
        if part in ("wing_l", "wing_r"):
            if face not in ("up", "down"):
                return (0, 0, 0, 0)
            u_out = u if part == "wing_l" else (1.0 - u)
            # Crisp Minecraft stepped-pixel mosaic grid (16x9)
            qw = math.floor(w * 16.0) / 16.0
            qu = math.floor(u_out * 9.0) / 9.0

            # Generous rounded almond-palm silhouette (narrow root -> broad middle/tip palm!)
            lead = 0.26 + 0.74 * math.sin(math.pi * min(1.0, math.pow(max(0.001, qw), 0.55)))
            trail = 0.06 + 0.24 * math.pow(qw, 1.9)
            if qw > 0.84:
                t_tip = (qw - 0.84) / 0.16
                lead -= 0.44 * t_tip * t_tip
                trail += 0.30 * t_tip * t_tip
            if qw < 0.04 or qw > 0.98 or qu < trail or qu > lead:
                return (0, 0, 0, 0)

            # Branching smoky-grey veins (costal leading margin + 2 radial veins + 2 cross-veins!)
            is_costal = (lead - qu) < 0.12 and qw < 0.88
            is_vein1 = abs(qu - (0.34 + 0.36 * qw)) < 0.062 and 0.08 < qw < 0.84
            is_vein2 = abs(qu - (0.18 + 0.32 * qw)) < 0.055 and 0.14 < qw < 0.76
            is_cross = (abs(qw - 0.44) < 0.045 or abs(qw - 0.69) < 0.045) and (trail + 0.06 < qu < lead - 0.08)

            if is_costal:
                return (*P["wing_costal"], 236)
            if is_vein1 or is_vein2 or is_cross:
                return (*P["wing_vein"], 218)

            cell_h = hash3(int(qw * 16), int(qu * 9), 41)
            col = mix(P["wing_cell_b"], P["wing_cell_a"], cell_h)
            alpha = int(162 + 36 * cell_h)
            return (*col, alpha)

        # 9. BANDED ESPRESSO & HONEY-GOLD LEGS + BRIGHT POLLEN BASKETS
        if part in ("leg_femur", "leg_tibia"):
            g = _fur_grain(x, y, z)
            if part == "leg_femur":
                if v < 0.26:
                    return (*P["leg_gold"], 255)
                col = mix(P["leg_dark"], P["leg_mid"], 0.35 + 0.35 * v + 0.18 * g)
                return (*col, 255)
            else:
                if 0.22 <= v <= 0.40:
                    return (*P["leg_gold"], 255)
                if v < 0.16:
                    return (*P["leg_claw"], 255)
                col = mix(P["leg_dark"], P["leg_mid"], 0.25 + 0.25 * g)
                return (*col, 255)

        if part == "pollen":
            g = _fur_grain(x, y, z)
            col = mix(P["pollen_mid"], P["pollen_hi"], 0.35 + 0.45 * v + 0.20 * g)
            return (*col, 255)

        # 10. TRUE 3D PHYSICAL CURVED FANG STINGER (3 solid tapering obsidian-mahogany segments!)
        if part in ("stinger_1", "stinger_2", "stinger_3"):
            if part == "stinger_1":
                # Warm burnished amber-mahogany root socket transitioning smoothly into dark obsidian blade
                col = mix(P["sting_base"], P["sting_shaft"], smooth(w * 1.15))
                if face == "up" or (face in ("east", "west") and v > 0.72):
                    col = mix(col, P["sting_edge"], 0.35)
                return (*col, 255)
            if part == "stinger_2":
                # Gleaming dark obsidian-mahogany mid-fang w/ crisp glossy highlight on curved outer ridge!
                col = P["sting_shaft"]
                if face == "up":
                    col = mix(col, P["sting_edge"], 0.62)
                elif face in ("east", "west") and v > 0.70:
                    col = mix(col, P["sting_edge"], 0.42)
                elif face == "down":
                    col = P["sting_tip"]
                return (*col, 255)
            # stinger_3: razor-sharp dark obsidian curved fang tip w/ crisp metallic glint!
            col = P["sting_tip"]
            if face == "up" and w < 0.80:
                col = mix(P["sting_shaft"], P["sting_edge"], 0.68)
            elif face in ("east", "west") and v > 0.66 and w < 0.75:
                col = mix(P["sting_shaft"], P["sting_edge"], 0.48)
            return (*col, 255)

        return (*P["fur_gold"], 255)

    return colour


def build_model(caste="worker", pollen=False, plain=False):
    bones_raw = build_bones(caste=caste, pollen=pollen)
    clashes = face_clashes(bones_raw)
    lo, hi = compute_bounds(bones_raw)
    cube_count = sum(len(b.get("cubes", [])) for b in bones_raw)
    bones_uv, rows, tw, th = paint_faces(bones_raw, TEXELS, make_painter(caste=caste, plain=plain))
    return {
        "caste": caste,
        "pollen": pollen,
        "plain": plain,
        "bones": bones_uv,
        "rows": rows,
        "tex_w": tw,
        "tex_h": th,
        "cubes": cube_count,
        "bone_count": len(bones_uv),
        "clashes": clashes,
        "bounds": (lo, hi),
    }


def _summary():
    for caste, pollen in (("worker", False), ("worker", True), ("drone", False), ("queen", False)):
        m = build_model(caste=caste, pollen=pollen, plain=False)
        lo, hi = m["bounds"]
        px_b = MODEL_SCALE / 16.0
        tag = f"{caste}{'+pollen' if pollen else ''}"
        print(
            f"{tag:14s}: {m['cubes']:2d} cubes, {m['bone_count']:2d} bones, "
            f"tex={m['tex_w']}x{m['tex_h']}, clashes={len(m['clashes'])}, "
            f"minY={lo[1]:.3f} px | size={(hi[2]-lo[2])*px_b:.3f}b L x {(hi[0]-lo[0])*px_b:.3f}b W x {(hi[1]-lo[1])*px_b:.3f}b H"
        )
        if m["clashes"]:
            for cl in m["clashes"]:
                print("   CLASH:", cl)


if __name__ == "__main__":
    _summary()
