"""Savanna Field Cricket (Gryllus bimaculatus — African two-spotted black field cricket) — Stage 2-4 Detail & Paint.

Singing Insects Savanna Ambience (docs/plans/singing-insects.md, docs/handoff/singing_insects_request.md).
Entity ID: antcolonies:field_cricket (savanna, 'six_legged' family).

Design & Budget:
  - MODEL_SCALE = 0.115 (139.13 model px = 1.0 real block; 1 px = 0.0071875 b)
  - Body length (brow to abdomen tip): ~24.9 px = 0.179 blocks
  - Extra-long 3-segment sweeping whip antennae: ~31 px = 0.223 blocks (longer than body!)
  - Calm, smooth, glossy silhouette — ZERO spikes (instantly distinct from Armored Ground Cricket!)
  - Lightweight 54-55 boxes across 35 bones (0 face clashes, exact y = 0.000 ground contact)
  - Shared 256x256 100% Opaque RGB atlas across BOTH Male (field_cricket.geo.json w/ 2-spotted
    stridulatory harp tegmina) and Female (field_cricket_female.geo.json w/ plainer sleek tegmina
    and long straight ovipositor needle)!
  - 2 Shared-Geo Coats:
      1. classic_ebony (field_cricket.png)        — Glossy midnight-ebony Gryllus bimaculatus w/ crisp
                                                    pale straw-yellow basal wing spots & etched harp veins
      2. red_earth     (field_cricket_russet.png) — Warm espresso-mahogany & roasted-chestnut savanna
                                                    red-earth morph w/ toasted-bronze wings & cream spots

Run:
    python tools/field_cricket_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, mix, shade, hash3, smooth, paint_faces, png, face_clashes,
    euler, rot, turn_x, turn_y, turn_z, mat_mul, mat_vec, vadd, vsub, vlen,
)
from insect_prey_common import box_along_x, world_bounds, clamp_rgb  # noqa: E402

MODEL_SCALE = 0.115  # 139.13 px = 1.0 block -> 24.9 px body = 0.179 blocks
TEXELS = 4.0         # crisp 256x256 100% opaque RGB atlas

CRICKET_VARIANTS = [
    ("classic_ebony", "Classic Two-Spotted Ebony",
     "Default (~70%) · Glossy jet-black Gryllus bimaculatus, specular round head & pronotum, two pale straw-yellow wing spots & harp veins"),
    ("red_earth", "Red-Earth Chestnut Morph",
     "Thornveld Morph (~30%) · Glossy espresso-mahogany head & pronotum, toasted-bronze tegmina w/ golden-cream spots & terracotta-amber hind thighs"),
]

PALETTES = {
    "classic_ebony": {
        "chitin_hi":     (72, 72, 82),     # crisp glossy cool-slate specular sheen on black chitin!
        "chitin_mid":    (34, 33, 39),     # rich midnight-ebony body
        "chitin_dark":   (18, 17, 22),     # deep obsidian shadow
        "pronotum_rim":  (58, 54, 62),     # subtle glossy bevel highlight along smooth pronotum edge
        "eye_core":      (14, 14, 18),     # jet-black compound eye
        "eye_rim":       (38, 38, 46),     # subtle dark glossy eye bezel
        "eye_glint":     (224, 232, 244),  # crisp pinpoint moonlight eye glint!
        "mandible":      (84, 52, 36),     # warm mahogany-chestnut chewing jaws
        "palp":          (102, 74, 54),    # nimble tan-umber labial palps
        "antenna_a":     (68, 54, 46),     # warm dark-umber whip feelers
        "antenna_b":     (44, 36, 34),
        "belly":         (74, 62, 56),     # warm dusky-taupe sternites
        "ab_band":       (48, 44, 50),     # subtle glossy tergite shine
        "cercus":        (76, 58, 48),     # warm dusky-brown hairy tail cerci
        "ovipositor_hi": (118, 78, 52),    # glossy burnished chestnut-amber ovipositor needle!
        "ovipositor_lo": (68, 44, 32),
        "wing_base":     (54, 46, 44),     # smooth dark-umber leathery tegmina
        "wing_hi":       (86, 74, 66),     # crisp etched stridulatory harp & file veins!
        "wing_dark":     (34, 29, 30),     # smoky tegmina membrane cells
        "wing_skirt":    (40, 34, 36),     # downturned glossy lateral flank skirt
        "spot_hi":       (244, 226, 138),  # glowing pale straw-yellow Gryllus bimaculatus spots!
        "spot_edge":     (202, 176, 94),   # warm golden-straw spot rim
        "femur_hi":      (78, 58, 48),     # warm dark-chestnut muscular jumping thigh sheen
        "femur_mid":     (46, 36, 34),     # glossy ebony-espresso thigh core
        "femur_inner":   (108, 66, 44),    # authentic subtle chestnut lower jumping-thigh flush!
        "tibia_mid":     (66, 48, 38),     # warm dark-umber tibiae
        "tibia_tick":    (30, 22, 20),     # tiny painted tibial hair ticks (zero blocky spikes!)
        "tarsus":        (82, 62, 48),
    },
    "red_earth": {
        "chitin_hi":     (118, 74, 52),    # warm sunlit espresso-mahogany sheen
        "chitin_mid":    (66, 40, 30),     # rich roasted-chestnut chitin
        "chitin_dark":   (38, 22, 18),     # deep espresso shadow
        "pronotum_rim":  (102, 62, 44),    # glossy bronze pronotum bevel
        "eye_core":      (18, 14, 16),
        "eye_rim":       (54, 36, 32),
        "eye_glint":     (248, 232, 212),
        "mandible":      (112, 66, 40),
        "palp":          (134, 92, 60),
        "antenna_a":     (108, 74, 50),
        "antenna_b":     (72, 48, 34),
        "belly":         (118, 86, 62),
        "ab_band":       (86, 54, 38),
        "cercus":        (114, 78, 54),
        "ovipositor_hi": (146, 92, 54),
        "ovipositor_lo": (84, 50, 32),
        "wing_base":     (116, 82, 54),    # warm toasted-bronze tegmina!
        "wing_hi":       (156, 118, 78),   # crisp golden-tan harp/file veins!
        "wing_dark":     (76, 52, 36),
        "wing_skirt":    (88, 60, 42),
        "spot_hi":       (248, 224, 134),  # bright creamy-gold shoulder spots!
        "spot_edge":     (208, 174, 90),
        "femur_hi":      (152, 92, 56),    # warm terracotta-amber jumping thigh!
        "femur_mid":     (106, 62, 38),
        "femur_inner":   (174, 108, 62),
        "tibia_mid":     (102, 64, 42),
        "tibia_tick":    (46, 28, 20),
        "tarsus":        (122, 82, 54),
    },
}


def _lean_leg_3(
    prefix, s, parent, hip, foot_xz,
    knee_frac, knee_y, ankle_frac, ankle_y,
    r_femur, r_tibia, r_tarsus,
    jumping_swell=False,
    part_femur="leg_femur", part_tibia="leg_tibia", part_tarsus="leg_tarsus",
    foot_y=0.0,
):
    """Lean 3-bone articulated cricket leg (3-5 cubes/leg) with exact y=0 grounding."""
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    r3 = R
    pad_ry = r_tarsus * 0.85

    y3 = foot_y + pad_ry * 0.85
    for _ in range(4):
        a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))
        y3 = foot_y + pad_ry * math.cos(math.radians(abs(a3)))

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

    p_femur = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tibia = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tarsus = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    ux0 = hx / s
    fem_cubes = [
        box_along_x(
            s, ux0 - r_femur * 0.25, ux0 + L1 + r_femur * 0.28,
            hy - r_femur * 0.92, hy + r_femur * 0.96,
            hz - r_femur * 0.88, hz + r_femur * 0.88,
            part_femur,
        ),
    ]
    if jumping_swell:
        fem_cubes.append(box_along_x(
            s, ux0 + L1 * 0.06, ux0 + L1 * 0.62,
            hy - r_femur * 1.48, hy + r_femur * 1.72,
            hz - r_femur * 1.18, hz + r_femur * 1.18,
            part_femur,
        ))
        fem_cubes.append(box_along_x(
            s, ux0 + L1 * 0.56, ux0 + L1 * 0.84,
            hy - r_femur * 1.12, hy + r_femur * 1.24,
            hz - r_femur * 0.98, hz + r_femur * 0.98,
            part_femur,
        ))

    tx0 = (hx + s * L1) / s
    tib_cubes = [
        box_along_x(
            s, tx0 - r_tibia * 0.30, tx0 + L2 + r_tibia * 0.26,
            hy - r_tibia * 0.92, hy + r_tibia * 0.92,
            hz - r_tibia * 0.86, hz + r_tibia * 0.86,
            part_tibia,
        ),
    ]

    mx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        box_along_x(
            s, mx0 - r_tarsus * 0.28, mx0 + L3,
            hy - pad_ry, hy + pad_ry * 0.86,
            hz - r_tarsus * 0.90, hz + r_tarsus * 0.90,
            part_tarsus,
        ),
    ]

    return [
        {"name": f"{prefix}_femur",  "parent": parent,            "pivot": p_femur,  "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia",  "parent": f"{prefix}_femur", "pivot": p_tibia,  "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia", "pivot": p_tarsus, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def _antenna_chain_3(prefix, parent, pts, radii, part="antenna"):
    """Graceful 3-segment sweeping whip antenna (longer than the cricket's body!)."""
    p0, p1, p2, p3 = pts
    r1, r2, r3 = radii

    def seg_local(a, b, parent_mat):
        dv_w = vsub(b, a)
        L = vlen(dv_w)
        pT = [[parent_mat[j][i] for j in range(3)] for i in range(3)]
        dv = mat_vec(pT, dv_w)
        horiz = math.hypot(dv[0], dv[2])
        yaw = math.degrees(math.atan2(-dv[0], -dv[2]))
        pitch = math.degrees(math.atan2(dv[1], horiz))
        M_loc = mat_mul(turn_y(yaw), turn_x(pitch))
        return L, rot(M_loc), mat_mul(parent_mat, M_loc)

    I = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
    L1, rot1, M1 = seg_local(p0, p1, I)
    L2, rot2, M2 = seg_local(p1, p2, M1)
    L3, rot3, _M3 = seg_local(p2, p3, M2)

    x0, y0, z0 = p0
    piv1 = [round(x0, 3), round(y0, 3), round(z0, 3)]
    piv2 = [round(x0, 3), round(y0, 3), round(z0 - L1, 3)]
    piv3 = [round(x0, 3), round(y0, 3), round(z0 - L1 - L2, 3)]

    b1 = {
        "name": f"{prefix}1", "parent": parent, "pivot": piv1, "rotation": rot1,
        "cubes": [cube([x0 - r1, y0 - r1, z0 - L1 - r1 * 0.2], [x0 + r1, y0 + r1, z0 + r1 * 0.25], part)],
    }
    b2 = {
        "name": f"{prefix}2", "parent": f"{prefix}1", "pivot": piv2, "rotation": rot2,
        "cubes": [cube([x0 - r2, y0 - r2, z0 - L1 - L2 - r2 * 0.2], [x0 + r2, y0 + r2, z0 - L1 + r2 * 0.25], part)],
    }
    b3 = {
        "name": f"{prefix}3", "parent": f"{prefix}2", "pivot": piv3, "rotation": rot3,
        "cubes": [cube([x0 - r3, y0 - r3, z0 - L1 - L2 - L3], [x0 + r3, y0 + r3, z0 - L1 - L2 + r3 * 0.25], part)],
    }
    return [b1, b2, b3]


def build_bones(sex="male"):
    """Builds the Stage 2-4 Savanna Field Cricket skeleton.
    sex='both' packs ONE unified shared 256x256 RGB atlas usable identically by both
    field_cricket.geo.json (Male) and field_cricket_female.geo.json (Female)!
    """
    bones = []
    bones.append({"name": "root", "parent": None, "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # Smooth boxy-rounded spikeless pronotum + compact thorax
    body_cubes = [
        cube([-3.65, 3.05, -8.15], [3.65, 7.15, -3.55], "pronotum"),
        cube([-3.10, 6.95, -7.95], [3.10, 7.55, -3.75], "pronotum"),
        cube([-3.35, 2.75, -3.70], [3.35, 6.55, -0.35], "thorax_core"),
        cube([-2.65, 2.35, -7.80], [2.65, 3.15, -0.60], "ab_belly"),
    ]
    bones.append({"name": "body", "parent": "root", "pivot": [0.0, 4.75, -4.20], "cubes": body_cubes})

    # Big smooth friendly round glossy head
    head_cubes = [
        cube([-3.35, 3.30, -12.30], [3.35, 7.55, -8.05], "head_core"),
        cube([-2.75, 7.35, -12.00], [2.75, 8.05, -8.35], "head_core"),
        cube([-2.85, 3.00, -12.95], [2.85, 6.85, -12.15], "head_face"),
        cube([3.05, 4.95, -11.95], [3.75, 7.15, -9.75], "eye"),
        cube([-3.75, 4.95, -11.95], [-3.05, 7.15, -9.75], "eye"),
        cube([0.85, 2.25, -13.15], [1.45, 3.25, -12.35], "palp"),
        cube([-1.45, 2.25, -13.15], [-0.85, 3.25, -12.35], "palp"),
    ]
    bones.append({"name": "head", "parent": "body", "pivot": [0.0, 5.15, -8.10], "cubes": head_cubes})

    for s, tag in ((1, "l"), (-1, "r")):
        x0, x1 = (0.08, 1.05) if s > 0 else (-1.05, -0.08)
        bones.append({
            "name": f"mandible_{tag}", "parent": "head",
            "pivot": [s * 0.72, 3.10, -12.45],
            "cubes": [cube([x0, 2.20, -13.02], [x1, 3.20, -12.05], "mandible")],
        })

    # Extra-long 3-segment sweeping whip antennae (longer than body!)
    for s, tag in ((1, "l"), (-1, "r")):
        pts = (
            [s * 1.45, 6.15, -12.85],
            [s * 5.20, 7.85, -21.20],
            [s * 10.60, 8.95, -29.80],
            [s * 16.40, 8.10, -37.20],
        )
        bones.extend(_antenna_chain_3(f"antenna_{tag}", "head", pts, (0.28, 0.21, 0.15), "antenna"))

    # Sleek oval 2-bone abdomen + twin angled cerci + Female long straight ovipositor needle
    ab1_cubes = [
        cube([-3.20, 2.65, -0.55], [3.20, 6.25, 5.15], "ab_seg"),
        cube([-2.55, 2.35, -0.35], [2.55, 2.95, 4.95], "ab_belly"),
    ]
    bones.append({"name": "abdomen_1", "parent": "body", "pivot": [0.0, 4.55, -0.45], "cubes": ab1_cubes})

    ab2_cubes = [
        cube([-2.75, 2.85, 5.00], [2.75, 5.95, 9.25], "ab_seg"),
        cube([-1.95, 3.25, 9.10], [1.95, 5.45, 11.75], "ab_seg"),
        cube([-2.10, 2.55, 5.15], [2.10, 3.10, 9.05], "ab_belly"),
    ]
    if sex in ("female", "both"):
        ab2_cubes.append(cube([-0.34, 3.70, 11.35], [0.34, 4.38, 22.40], "ovipositor"))
    bones.append({"name": "abdomen_2", "parent": "abdomen_1", "pivot": [0.0, 4.45, 5.10], "cubes": ab2_cubes})

    for s, tag in ((1, "l"), (-1, "r")):
        cx = s * 1.15
        bones.append({
            "name": f"cercus_{tag}", "parent": "abdomen_2",
            "pivot": [cx, 4.35, 11.35],
            "rotation": [12.0, s * 28.0, 0.0],
            "cubes": [cube([cx - 0.30, 4.08, 11.20], [cx + 0.30, 4.62, 17.55], "cercus")],
        })

    # Flat-backed tegmina wings (separate male harp+spot deck vs female plain sleek deck in shared atlas!)
    for s, tag in ((1, "l"), (-1, "r")):
        y_off = 0.00 if s > 0 else 0.24
        z_start = -3.62 if s > 0 else -3.66
        z_end_off = 0.00 if s > 0 else 0.08
        deck_in = -0.35 if s > 0 else -0.45
        wcubes = []
        if sex in ("male", "both"):
            deck_w, w_len = 3.55, 13.45
            x_lo, x_hi = (deck_in, deck_w) if s > 0 else (-deck_w, -deck_in)
            sk_lo, sk_hi = (deck_w - 0.42, deck_w + 0.08) if s > 0 else (-deck_w - 0.08, -deck_w + 0.42)
            wcubes.append(cube([x_lo, 6.45 + y_off, z_start], [x_hi, 6.88 + y_off, z_start + w_len + z_end_off], "wing_deck_m"))
            wcubes.append(cube([sk_lo, 4.75 + y_off, z_start + 0.15], [sk_hi, 6.65 + y_off, z_start + w_len - 1.10], "wing_skirt_m"))
        if sex in ("female", "both"):
            deck_w, w_len = 3.30, 13.05
            x_lo, x_hi = (deck_in, deck_w) if s > 0 else (-deck_w, -deck_in)
            sk_lo, sk_hi = (deck_w - 0.42, deck_w + 0.08) if s > 0 else (-deck_w - 0.08, -deck_w + 0.42)
            wcubes.append(cube([x_lo, 6.45 + y_off, z_start], [x_hi, 6.88 + y_off, z_start + w_len + z_end_off], "wing_deck_f"))
            wcubes.append(cube([sk_lo, 4.75 + y_off, z_start + 0.15], [sk_hi, 6.65 + y_off, z_start + w_len - 1.10], "wing_skirt_f"))
        bones.append({
            "name": f"wing_{tag}", "parent": "body",
            "pivot": [s * 2.15, 6.65 + y_off, -3.65],
            "cubes": wcubes,
        })

    # 6 articulated 3-bone legs (nimble front/mid + smooth plump jumping hind legs)
    for s, tag in ((1, "l"), (-1, "r")):
        bones.extend(_lean_leg_3(
            f"leg_{tag}1", s, "body",
            hip=(s * 2.75, 3.30, -6.90),
            foot_xz=(s * 6.55, -11.45),
            knee_frac=0.46, knee_y=4.45,
            ankle_frac=0.78, ankle_y=1.45,
            r_femur=0.58, r_tibia=0.42, r_tarsus=0.34,
        ))
        bones.extend(_lean_leg_3(
            f"leg_{tag}2", s, "body",
            hip=(s * 2.95, 3.25, -3.65),
            foot_xz=(s * 7.80, -3.15),
            knee_frac=0.46, knee_y=4.65,
            ankle_frac=0.78, ankle_y=1.50,
            r_femur=0.60, r_tibia=0.44, r_tarsus=0.35,
        ))
        bones.extend(_lean_leg_3(
            f"leg_{tag}3", s, "body",
            hip=(s * 3.45, 3.65, -0.95),
            foot_xz=(s * 7.45, 12.60),
            knee_frac=0.42, knee_y=8.95,
            ankle_frac=0.84, ankle_y=1.65,
            r_femur=0.92, r_tibia=0.48, r_tarsus=0.38,
            jumping_swell=True,
            part_femur="leg_femur_j",
        ))

    return bones


def make_painter(variant="classic_ebony"):
    P = PALETTES[variant]
    FACE_BIAS = {"up": 1.09, "down": 0.76, "north": 0.99, "south": 0.92, "east": 0.95, "west": 0.95}

    def paint(box, face, x, y, z):
        part = box.get("_part", "")
        o, sz = box["origin"], box["size"]
        u = (x - o[0]) / max(sz[0], 1e-4)
        v = (y - o[1]) / max(sz[1], 1e-4)
        w = (z - o[2]) / max(sz[2], 1e-4)
        bias = FACE_BIAS.get(face, 1.0)
        g = hash3(int(math.floor(x * 2.0)), int(math.floor(y * 2.0)), int(math.floor(z * 2.0)))

        # 1. GLOSSY SMOOTH PRONOTUM & BIG ROUND HEAD (crisp specular sheen so black reads 3D!)
        if part == "pronotum":
            col = mix(P["chitin_dark"], P["chitin_mid"], 0.45 + 0.55 * v)
            if face == "up":
                # Subtle glossy dome specular streak across the smooth flat-topped pronotum!
                sheen = math.exp(-((abs(x) - 1.35) ** 2) / 1.4) * (0.45 + 0.35 * (1.0 - w))
                col = mix(col, P["chitin_hi"], sheen * 0.72)
                if w < 0.14 or w > 0.88:
                    col = mix(col, P["pronotum_rim"], 0.42)
            elif face in ("east", "west") and v > 0.72:
                col = mix(col, P["pronotum_rim"], 0.48)
            return clamp_rgb(shade(col, bias * (0.96 + 0.08 * g)))

        if part in ("head_core", "head_face"):
            col = mix(P["chitin_dark"], P["chitin_mid"], 0.40 + 0.60 * v)
            # Glossy forehead dome specular highlight (big endearing round glossy cricket head!)
            if (face == "up" and abs(x) < 1.9 and -11.4 < z < -9.2) or (face == "north" and v > 0.64 and abs(x) < 1.6):
                col = mix(col, P["chitin_hi"], 0.68)
            if part == "head_face" and v < 0.25:
                col = mix(col, P["mandible"], 0.35)
            return clamp_rgb(shade(col, bias * (0.96 + 0.08 * g)))

        if part == "eye":
            col = mix(P["eye_core"], P["eye_rim"], 0.35 * v)
            # Crisp pinpoint moonlight catchlight on the upper-front eye corner!
            if face in ("north", "east", "west") and 0.64 <= v <= 0.86 and w < 0.42:
                col = mix(col, P["eye_glint"], 0.84)
            return clamp_rgb(col)

        if part == "mandible":
            return clamp_rgb(shade(P["mandible"], bias))

        if part == "palp":
            return clamp_rgb(shade(P["palp"], bias))

        if part == "antenna":
            col = P["antenna_a"] if (int(math.floor(abs(z) * 1.4)) % 2 == 0) else P["antenna_b"]
            return clamp_rgb(shade(col, bias))

        # 2. TEGMINA WINGS — Male (two bright pale-yellow spots + etched harp veins!) vs Female (plainer!)
        if part in ("wing_deck_m", "wing_deck_f"):
            is_male = (part == "wing_deck_m")
            ax = abs(x)
            # w in [0..1] from shoulder (-3.65) to wing tip (+9.8)
            col = mix(P["wing_dark"], P["wing_base"], 0.45 + 0.35 * (1.0 - w) + 0.20 * g)
            if face == "up":
                if is_male:
                    # Iconic Gryllus bimaculatus pale straw-yellow basal oval shoulder spot!
                    dx_s = (ax - 1.85) / 1.15
                    dz_s = (w - 0.14) / 0.12
                    d2 = dx_s * dx_s + dz_s * dz_s
                    if d2 < 1.0:
                        col = mix(P["spot_edge"], P["spot_hi"], smooth(1.0 - d2))
                    else:
                        # Crisp diagonal acoustic harp & file veins across male tegmina!
                        harp1 = abs((w - 0.38) - 0.14 * (ax - 1.5)) < 0.026
                        harp2 = abs((w - 0.56) - 0.12 * (ax - 1.5)) < 0.024
                        chord_v = abs(ax - 2.65) < 0.22 and 0.24 < w < 0.88
                        apical = (w > 0.72) and (abs((ax * 0.9 + w * 4.5) % 1.0 - 0.5) < 0.14)
                        if harp1 or harp2 or chord_v or apical:
                            col = mix(col, P["wing_hi"], 0.74)
                else:
                    # Female: plainer smooth dark tegmina with delicate parallel veins & tiny subtle shoulder fleck
                    dx_s = (ax - 2.05) / 0.55
                    dz_s = (w - 0.11) / 0.06
                    if dx_s * dx_s + dz_s * dz_s < 0.9:
                        col = mix(col, P["spot_edge"], 0.52)
                    elif abs(ax - 1.2) < 0.16 or abs(ax - 2.3) < 0.16:
                        col = mix(col, P["wing_hi"], 0.38)
            return clamp_rgb(shade(col, bias))

        if part in ("wing_skirt_m", "wing_skirt_f"):
            col = P["wing_skirt"]
            if v > 0.76:
                col = mix(col, P["wing_hi"], 0.32)
            return clamp_rgb(shade(col, bias * (0.95 + 0.10 * g)))

        # 3. THORAX, ABDOMEN, CERCI & FEMALE LONG OVIPOSITOR NEEDLE
        if part in ("thorax_core", "ab_seg"):
            band = (int(math.floor((z + 1.0) / 1.8)) % 2 == 0)
            col = P["ab_band"] if band else P["chitin_mid"]
            return clamp_rgb(shade(col, bias * (0.94 + 0.12 * g)))

        if part == "ab_belly":
            return clamp_rgb(shade(P["belly"], bias * (0.94 + 0.12 * g)))

        if part == "cercus":
            col = mix(P["cercus"], P["chitin_dark"], 0.35 * w)
            return clamp_rgb(shade(col, bias))

        if part == "ovipositor":
            col = mix(P["ovipositor_lo"], P["ovipositor_hi"], 0.35 + 0.55 * v)
            if w > 0.85:
                col = mix(col, P["chitin_dark"], 0.45)
            return clamp_rgb(shade(col, bias))

        # 4. LEGS (plump smooth jumping thighs w/ subtle chestnut lower flush & painted tibial ticks)
        if part == "leg_femur_j":
            col = mix(P["femur_mid"], P["femur_hi"], 0.30 + 0.45 * v)
            if v < 0.32:
                col = mix(col, P["femur_inner"], 0.65)
            elif face in ("north", "south") and 0.32 <= v <= 0.78:
                # Subtle smooth muscle chevron sheen (calm & clean!)
                chev = abs(((u * 6.0 + v * 2.0) % 1.0) - 0.5) < 0.16
                if chev:
                    col = mix(col, P["femur_hi"], 0.38)
            return clamp_rgb(shade(col, bias))

        if part == "leg_femur":
            col = mix(P["chitin_mid"], P["femur_hi"], 0.35 * v + 0.15 * g)
            return clamp_rgb(shade(col, bias))

        if part == "leg_tibia":
            col = P["tibia_mid"]
            # Subtle painted tibial bristle ticks on upper edge (zero blocky spikes!)
            if v > 0.72 and (int(math.floor(u * 9.0)) % 2 == 0):
                col = P["tibia_tick"]
            return clamp_rgb(shade(col, bias))

        if part == "leg_tarsus":
            return clamp_rgb(shade(P["tarsus"], bias))

        return clamp_rgb(P["chitin_mid"])

    return paint


def build_painted_pair(variant="classic_ebony"):
    """Packs ONE shared 256x256 RGB atlas for BOTH Male & Female geos!"""
    master_bones = build_bones("both")
    clashes_m = face_clashes(build_bones("male"))
    clashes_f = face_clashes(build_bones("female"))
    uv_bones, rows, tw, th = paint_faces(master_bones, TEXELS, make_painter(variant))

    def strip_for(sex):
        out = []
        for mb, ub in zip(master_bones, uv_bones):
            nb = dict(ub)
            kept = []
            for mc, uc in zip(mb.get("cubes", []), ub.get("cubes", [])):
                p = mc.get("_part", "")
                if sex == "male" and p in ("ovipositor", "wing_deck_f", "wing_skirt_f"):
                    continue
                if sex == "female" and p in ("wing_deck_m", "wing_skirt_m"):
                    continue
                kept.append(uc)
            nb["cubes"] = kept
            out.append(nb)
        return out

    return {
        "variant": variant,
        "male": strip_for("male"),
        "female": strip_for("female"),
        "rows": rows,
        "tex_w": tw,
        "tex_h": th,
        "clashes_male": clashes_m,
        "clashes_female": clashes_f,
    }


STAGE2_POSTURES = {
    "idle": {
        "label": "Calm Idle",
        "desc": "Glossy two-spotted field cricket at rest: smooth spikeless pronotum, big round head, sweeping antennae longer than the body, plump jumping hind legs",
        "bones": {},
    },
    "call": {
        "label": "Male Dusk Call (45°)",
        "desc": "Body held still at the edge of cover while both tegmina lift to ~45° and rub rapidly side-to-side to chirp",
        "bones": {
            "wing_l":     {"rotation": [44.0,  5.0,  4.0]},
            "wing_r":     {"rotation": [46.0, -3.0, -4.0]},
            "antenna_l1": {"rotation": [-4.0,  6.0,  0.0]},
            "antenna_r1": {"rotation": [-4.0, -6.0,  0.0]},
        },
    },
    "hop": {
        "label": "Escape Hop",
        "desc": "Calm non-aggressive escape: coiled hind legs kick straight back launching the cricket 1-3 blocks into nearby grass",
        "bones": {
            "body":         {"position": [0.0, 4.6, 0.0], "rotation": [-18.0, 0.0, 0.0]},
            "head":         {"rotation": [10.0, 0.0, 0.0]},
            "antenna_l1":   {"rotation": [12.0, -14.0, 0.0]},
            "antenna_r1":   {"rotation": [12.0,  14.0, 0.0]},
            "leg_l1_femur": {"rotation": [ 8.0, -10.0,  22.0]},
            "leg_r1_femur": {"rotation": [ 8.0,  10.0, -22.0]},
            "leg_l2_femur": {"rotation": [ 6.0, -12.0,  26.0]},
            "leg_r2_femur": {"rotation": [ 6.0,  12.0, -26.0]},
            "leg_l3_femur": {"rotation": [ 0.0,  -8.0, -24.0]},
            "leg_r3_femur": {"rotation": [ 0.0,   8.0,  24.0]},
            "leg_l3_tibia": {"rotation": [ 0.0,   0.0, -78.0]},
            "leg_r3_tibia": {"rotation": [ 0.0,   0.0,  78.0]},
        },
    },
    "hush": {
        "label": "Hush / Freeze Low",
        "desc": "Footsteps nearby! Drops belly tight to the dirt, freezes silent, and sweeps its long whip feelers flat back along its flanks",
        "bones": {
            "body":         {"position": [0.0, -1.65, 0.0], "rotation": [-2.0, 0.0, 0.0]},
            "head":         {"rotation": [4.0, 0.0, 0.0]},
            "antenna_l1":   {"rotation": [-8.0, -64.0, 0.0]},
            "antenna_l2":   {"rotation": [ 0.0, -24.0, 0.0]},
            "antenna_r1":   {"rotation": [-8.0,  64.0, 0.0]},
            "antenna_r2":   {"rotation": [ 0.0,  24.0, 0.0]},
            "leg_l1_femur": {"rotation": [0.0, 0.0, -14.0]},
            "leg_r1_femur": {"rotation": [0.0, 0.0,  14.0]},
            "leg_l1_tibia": {"rotation": [0.0, 0.0,  18.0]},
            "leg_r1_tibia": {"rotation": [0.0, 0.0, -18.0]},
            "leg_l2_femur": {"rotation": [0.0, 0.0, -14.0]},
            "leg_r2_femur": {"rotation": [0.0, 0.0,  14.0]},
            "leg_l2_tibia": {"rotation": [0.0, 0.0,  18.0]},
            "leg_r2_tibia": {"rotation": [0.0, 0.0, -18.0]},
            "leg_l3_femur": {"rotation": [0.0, 0.0, -10.0]},
            "leg_r3_femur": {"rotation": [0.0, 0.0,  10.0]},
            "leg_l3_tibia": {"rotation": [0.0, 0.0,  14.0]},
            "leg_r3_tibia": {"rotation": [0.0, 0.0, -14.0]},
        },
    },
    "groom": {
        "label": "Feeler Groom",
        "desc": "Real cricket habit: bends one front leg & long whip antenna smoothly down through its mandibles to wipe it clean",
        "bones": {
            "head":         {"rotation": [-12.0, 14.0, -8.0]},
            "mandible_l":   {"rotation": [0.0, -18.0, 0.0]},
            "mandible_r":   {"rotation": [0.0,  18.0, 0.0]},
            "antenna_l1":   {"rotation": [-46.0, 22.0, 0.0]},
            "antenna_l2":   {"rotation": [-34.0, 16.0, 0.0]},
            "antenna_l3":   {"rotation": [-18.0, 10.0, 0.0]},
            "leg_l1_femur": {"rotation": [-18.0, 14.0, -18.0]},
            "leg_l1_tibia": {"rotation": [  0.0,  0.0, -24.0]},
        },
    },
}


def summarize():
    for vkey, vname, _ in CRICKET_VARIANTS:
        res = build_painted_pair(vkey)
        nm = sum(len(b["cubes"]) for b in res["male"])
        nf = sum(len(b["cubes"]) for b in res["female"])
        mn, mx, _ = world_bounds(res["male"])
        px = MODEL_SCALE / 16.0
        print(
            f"Field Cricket [{vkey:13s}]: tex={res['tex_w']}x{res['tex_h']} RGB | "
            f"Male={nm}c (clashes={len(res['clashes_male'])}), "
            f"Female={nf}c (clashes={len(res['clashes_female'])}) | "
            f"minY={mn[1]:.4f} px"
        )
        for cl in res["clashes_male"] + res["clashes_female"]:
            print("  CLASH:", cl)


if __name__ == "__main__":
    summarize()
