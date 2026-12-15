"""African Field Cricket (Gryllus bimaculatus) — Redesigned Model with 2-Segment Articulated Palps & Turnaround-Sheet Paint.

Singing Insects Savanna Ambience (docs/plans/singing-insects.md, docs/handoff/singing_insects_request.md).
Inspiration Reference: references/inspiration/field_cricket.jpg + Tettigonia grooming reference video.
Entity ID: antcolonies:field_cricket (savanna, 'six_legged' family).

Design & Budget:
  - MODEL_SCALE = 0.132 (121.21 model px = 1.0 real block; 1 px = 0.00825 b)
  - Body length (brow to abdomen tip): ~25.6 px = 0.211 blocks (right in 0.20-0.22b target!)
  - Graceful upward-sweeping 3-segment whip antennae: ~26.9 px = 0.222 blocks (longer than body!)
  - Expressive "tiny hands" mouth rig: sculpted labrum, paired articulated mandibles, AND
    2-segment jointed maxillary palps (palp_l1/l2, palp_r1/r2) that cradle feet & tuck food!
  - Towering chamfered jumping hind femora w/ tidy pale tibial spurs & ochre-banded abdomen peeking under ridged tegmina
  - Lean 71m / 72f boxes across 39 bones (0 face clashes, exact y = 0.000 ground contact)
  - Shared 256x256 100% Opaque RGB atlas across BOTH Male (field_cricket.geo.json w/ broader stridulatory
    harp tegmina + pale shoulder spots) and Female (field_cricket_female.geo.json w/ sleeker tegmina
    and long straight ovipositor needle)!
  - 2 Shared-Geo Coats:
      1. savanna_walnut (field_cricket.png)       — Turnaround-sheet default: warm espresso-chocolate head &
                                                    pronotum, white eye catchlights, toasted-bronze ridged wings,
                                                    ochre-amber & dark-brown banded abdomen, mahogany jumping legs
      2. classic_ebony  (field_cricket_ebony.png) — Midnight Gryllus bimaculatus morph: glossy charcoal-ebony
                                                    shell, glowing pale straw-yellow twin basal wing spots, warm legs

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

MODEL_SCALE = 0.132  # 121.21 px = 1.0 block -> 25.6 px body = 0.211 blocks
TEXELS = 4.0         # crisp 256x256 100% opaque RGB atlas

CRICKET_VARIANTS = [
    ("savanna_walnut", "Savanna Walnut & Amber",
     "Default (~65%) · Turnaround-sheet palette: warm espresso-chocolate dome head w/ bright white eye catchlights, toasted-bronze ridged wings, ochre-amber banded abdomen & pale hind tibial spurs"),
    ("classic_ebony", "Classic Two-Spotted Ebony",
     "Night Morph (~35%) · Glossy midnight-ebony Gryllus bimaculatus, crisp white eye catchlights, twin glowing pale straw-yellow basal wing spots & warm chestnut legs"),
]

PALETTES = {
    "savanna_walnut": {
        "chitin_hi":     (110, 82, 64),    # warm sunlit walnut dome sheen (Hero & Front views!)
        "chitin_mid":    (66, 48, 38),     # rich espresso-chocolate head & pronotum
        "chitin_dark":   (38, 27, 22),     # deep dark-roast shadow
        "pronotum_rim":  (132, 98, 72),    # crisp pale-taupe pronotum margin bevel!
        "brow_bar":      (148, 114, 84),   # cute subtle pale forehead highlight bar (Front view!)
        "eye_core":      (16, 14, 16),     # glossy jet-black eye
        "eye_rim":       (44, 34, 30),
        "eye_glint":     (252, 250, 246),  # iconic bright-white eye catchlight!
        "labrum":        (118, 78, 52),    # warm chestnut rounded upper lip
        "mandible":      (144, 92, 52),    # burnished amber-chestnut chewing jaws
        "palp_hi":       (178, 116, 62),   # warm sunlit honey-chestnut articulated palps!
        "palp_lo":       (112, 68, 38),
        "antenna_a":     (146, 94, 54),    # warm banded amber-brown sweeping whips
        "antenna_b":     (76, 48, 32),
        "ab_band_hi":    (204, 134, 54),   # iconic warm ochre-amber abdomen band!
        "ab_band_mid":   (156, 96, 40),    # warm caramel-ochre tergite
        "ab_dark":       (42, 30, 24),     # crisp dark-espresso abdominal stripe!
        "belly":         (132, 96, 66),    # warm tan ventral sternites
        "cercus":        (134, 88, 54),    # warm russet tail cerci
        "ovipositor_hi": (148, 94, 52),    # burnished chestnut-amber ovipositor needle
        "ovipositor_lo": (82, 48, 30),
        "wing_base":     (138, 96, 60),    # warm toasted-bronze ridged tegmina!
        "wing_hi":       (188, 138, 86),   # crisp pale-bronze longitudinal & harp veins!
        "wing_dark":     (78, 52, 36),     # warm umber recessed vein grooves
        "wing_skirt":    (102, 68, 44),    # downturned lateral wing flank
        "spot_hi":       (228, 184, 108),  # warm golden-ochre basal male wing glow
        "spot_edge":     (186, 138, 76),
        "femur_hi":      (162, 102, 58),   # sunlit warm-amber top ridge on jumping thigh!
        "femur_mid":     (96, 58, 38),     # rich mahogany-walnut jumping femur
        "femur_dark":    (56, 34, 24),     # deep chocolate thigh underside
        "knee_hi":       (194, 126, 68),   # bright warm-amber knee bevel (Hero view!)
        "tibia_mid":     (94, 58, 38),     # dark walnut-mahogany tibiae
        "spur_hi":       (226, 184, 124),  # crisp pale cream-tan hind tibial spurs!
        "spur_lo":       (168, 122, 74),
        "tarsus":        (114, 74, 48),
    },
    "classic_ebony": {
        "chitin_hi":     (76, 76, 88),     # glossy cool-slate specular sheen on black chitin
        "chitin_mid":    (36, 35, 42),     # rich midnight-ebony head & pronotum
        "chitin_dark":   (18, 17, 22),     # deep obsidian shadow
        "pronotum_rim":  (68, 64, 74),     # subtle glossy bevel highlight
        "brow_bar":      (78, 74, 84),
        "eye_core":      (12, 12, 16),
        "eye_rim":       (38, 38, 46),
        "eye_glint":     (248, 250, 255),  # crisp pinpoint moonlight eye catchlight!
        "labrum":        (64, 46, 38),
        "mandible":      (102, 64, 42),    # warm mahogany chewing jaws
        "palp_hi":       (122, 84, 58),    # nimble warm-umber articulated palps
        "palp_lo":       (74, 50, 38),
        "antenna_a":     (82, 64, 52),
        "antenna_b":     (46, 36, 34),
        "ab_band_hi":    (84, 66, 54),     # subtle warm dusky-umber band on dark abdomen
        "ab_band_mid":   (54, 44, 42),
        "ab_dark":       (24, 22, 28),
        "belly":         (82, 68, 58),
        "cercus":        (88, 66, 52),
        "ovipositor_hi": (124, 82, 54),
        "ovipositor_lo": (70, 44, 32),
        "wing_base":     (56, 48, 46),     # dark leathery tegmina
        "wing_hi":       (92, 80, 72),     # etched harp & file veins
        "wing_dark":     (34, 29, 32),
        "wing_skirt":    (42, 36, 38),
        "spot_hi":       (246, 228, 138),  # iconic glowing pale straw-yellow Gryllus spots!
        "spot_edge":     (204, 178, 94),
        "femur_hi":      (94, 66, 52),     # glossy chestnut-ebony jumping thigh highlight
        "femur_mid":     (50, 38, 36),
        "femur_dark":    (28, 22, 24),
        "knee_hi":       (118, 82, 58),
        "tibia_mid":     (68, 50, 40),
        "spur_hi":       (184, 152, 108),  # tidy pale straw-tan hind tibial spurs
        "spur_lo":       (124, 96, 66),
        "tarsus":        (86, 64, 50),
    },
}


def _lean_leg_3(
    prefix, s, parent, hip, foot_xz,
    knee_frac, knee_y, ankle_frac, ankle_y,
    r_femur, r_tibia, r_tarsus,
    jumping_swell=False,
    hind_spurs=False,
    part_femur="leg_femur", part_tibia="leg_tibia", part_tarsus="leg_tarsus",
    foot_y=0.0,
):
    """Articulated 3-bone cricket leg with exact y=0.000 grounding, optional chamfered jumping thigh
    and tidy pale hind tibial spurs matching references/inspiration/field_cricket.jpg."""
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
            s, ux0 - r_femur * 0.25, ux0 + L1 + r_femur * 0.30,
            hy - r_femur * 0.90, hy + r_femur * 0.98,
            hz - r_femur * 0.86, hz + r_femur * 0.86,
            part_femur,
        ),
    ]
    if jumping_swell:
        # Chamfered blocky-sculpted athletic jumping thigh + sunlit knee cap ridge!
        fem_cubes.append(box_along_x(
            s, ux0 + L1 * 0.05, ux0 + L1 * 0.64,
            hy - r_femur * 1.46, hy + r_femur * 1.62,
            hz - r_femur * 1.12, hz + r_femur * 1.12,
            part_femur,
        ))
        fem_cubes.append(box_along_x(
            s, ux0 + L1 * 0.62, ux0 + L1 * 0.96,
            hy - r_femur * 1.06, hy + r_femur * 1.28,
            hz - r_femur * 0.94, hz + r_femur * 0.94,
            "leg_knee",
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
    if hind_spurs:
        # 4 tidy pale-cream tibial spurs along the rear dorsal edge (Hero, Side & Back views!)
        for frac in (0.20, 0.39, 0.58, 0.77):
            u_sp = tx0 + L2 * frac
            tib_cubes.append(box_along_x(
                s, u_sp - 0.26, u_sp + 0.26,
                hy + r_tibia * 0.82, hy + r_tibia * 0.82 + 0.74,
                hz - 0.24, hz + 0.24,
                "tibia_spur",
            ))

    mx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        box_along_x(
            s, mx0 - r_tarsus * 0.28, mx0 + L3,
            hy - pad_ry, hy + pad_ry * 0.88,
            hz - r_tarsus * 0.90, hz + r_tarsus * 0.90,
            part_tarsus,
        ),
    ]

    return [
        {"name": f"{prefix}_femur",  "parent": parent,            "pivot": p_femur,  "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia",  "parent": f"{prefix}_femur", "pivot": p_tibia,  "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia", "pivot": p_tarsus, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def _chain_along_neg_z(prefix, parent, pts, radii, part):
    """Builds an N-segment articulated bone chain along local -Z with exact parent-space alignment."""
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

    M_cur = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
    x0, y0, z0 = pts[0]
    z_acc = 0.0
    out = []
    cur_parent = parent
    for i in range(len(pts) - 1):
        L, r_loc, M_cur = seg_local(pts[i], pts[i + 1], M_cur)
        rad = radii[i]
        piv = [round(x0, 3), round(y0, 3), round(z0 - z_acc, 3)]
        z_hi = z0 - z_acc + rad * 0.25
        z_lo = z0 - z_acc - L - (rad * 0.18 if i < len(pts) - 2 else 0.0)
        bname = f"{prefix}{i + 1}"
        out.append({
            "name": bname, "parent": cur_parent, "pivot": piv, "rotation": r_loc,
            "cubes": [cube([x0 - rad, y0 - rad, z_lo], [x0 + rad, y0 + rad, z_hi], part)],
        })
        z_acc += L
        cur_parent = bname
    return out


def build_bones(sex="male"):
    """Builds the redesigned 39-bone African Field Cricket skeleton (with 2-segment articulated palps!).
    sex='both' packs ONE unified shared 256x256 RGB atlas usable identically by both
    field_cricket.geo.json (Male) and field_cricket_female.geo.json (Female)!
    """
    bones = []
    bones.append({"name": "root", "parent": None, "pivot": [0.0, 0.0, 0.0], "cubes": []})

    # =========================================================================
    # SMOOTH BEVELLED STEPPED-BARREL PRONOTUM + COMPACT THORAX
    # =========================================================================
    body_cubes = [
        cube([-3.85, 3.05, -8.30], [3.85, 7.35, -3.45], "pronotum"),
        cube([-3.12, 7.20, -8.10], [3.12, 8.10, -3.65], "pronotum"),
        cube([-3.45, 2.80, -3.60], [3.45, 6.80, -0.25], "thorax_core"),
        cube([-2.75, 2.38, -7.95], [2.75, 3.15, -0.50], "ab_belly"),
    ]
    bones.append({"name": "body", "parent": "root", "pivot": [0.0, 4.90, -4.20], "cubes": body_cubes})

    # =========================================================================
    # BIG ENDEARING ROUNDED-CHAMFERED HEAD + BRIGHT-GLINT EYES + LABRUM
    # =========================================================================
    head_cubes = [
        # Main blocky-rounded cranium flush with pronotum
        cube([-3.55, 3.25, -12.40], [3.55, 7.60, -8.15], "head_core"),
        cube([-2.82, 7.42, -12.00], [2.82, 8.28, -8.45], "head_crown"),
        # Slightly tapered face/frons
        cube([-2.80, 2.65, -13.10], [2.80, 6.80, -12.28], "head_face"),
        # Rounded overhanging labrum (upper lip plate framing the animated mandibles!)
        cube([-1.52, 2.15, -13.42], [1.52, 3.35, -12.68], "labrum"),
        # Bold glossy oval compound eyes with crisp white catchlights!
        cube([3.20, 4.75, -12.15], [4.02, 7.15, -9.85], "eye"),
        cube([-4.02, 4.75, -12.15], [-3.20, 7.15, -9.85], "eye"),
    ]
    bones.append({"name": "head", "parent": "body", "pivot": [0.0, 5.25, -8.25], "cubes": head_cubes})

    # Paired articulated chewing mandibles peeking out beneath the labrum
    for s, tag in ((1, "l"), (-1, "r")):
        x0, x1 = (0.08, 1.12) if s > 0 else (-1.12, -0.08)
        bones.append({
            "name": f"mandible_{tag}", "parent": "head",
            "pivot": [s * 0.85, 2.75, -12.55],
            "cubes": [cube([x0, 1.72, -13.14], [x1, 2.85, -12.05], "mandible")],
        })

    # =========================================================================
    # 2-SEGMENT ARTICULATED MAXILLARY PALPS ("tiny hands" flanking the mouth!)
    # Curving downward & slightly inward right beneath the face (y_min = 1.26 px)
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        palp_pts = (
            [s * 1.98, 3.15, -12.85],  # cheek socket flanking labrum
            [s * 2.38, 2.12, -14.15],  # articulated elbow joint
            [s * 1.65, 1.52, -14.62],  # curling fingertip in front of mandibles!
        )
        bones.extend(_chain_along_neg_z(f"palp_{tag}", "head", palp_pts, (0.34, 0.25), "palp"))

    # =========================================================================
    # GRACEFUL UPWARD-ARCHING 3-SEGMENT WHIP ANTENNAE (~26.9 px > 25.6 px body!)
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        ant_pts = (
            [s * 1.48, 6.45, -12.95],
            [s * 4.20, 9.20, -20.00],
            [s * 7.80, 12.60, -27.20],
            [s * 12.20, 14.80, -33.60],
        )
        bones.extend(_chain_along_neg_z(f"antenna_{tag}", "head", ant_pts, (0.30, 0.22, 0.16), "antenna"))

    # =========================================================================
    # WARM OCHRE-AMBER & ESPRESSO BANDED ABDOMEN + CERCI + FEMALE OVIPOSITOR
    # Clearly visible peeking out beneath & behind the ridged bronze tegmina!
    # =========================================================================
    ab1_cubes = [
        cube([-3.30, 2.55, -0.50], [3.30, 6.60, 5.45], "ab_seg"),
        cube([-2.58, 2.15, -0.32], [2.58, 2.85, 5.25], "ab_belly"),
    ]
    bones.append({"name": "abdomen_1", "parent": "body", "pivot": [0.0, 4.70, -0.45], "cubes": ab1_cubes})

    ab2_cubes = [
        cube([-2.80, 2.80, 5.25], [2.80, 6.20, 9.60], "ab_seg"),
        cube([-1.95, 3.25, 9.45], [1.95, 5.60, 12.40], "ab_seg"),
        cube([-2.10, 2.45, 5.40], [2.10, 3.05, 9.40], "ab_belly"),
    ]
    if sex in ("female", "both"):
        ab2_cubes.append(cube([-0.32, 3.92, 11.95], [0.32, 4.58, 22.80], "ovipositor"))
    bones.append({"name": "abdomen_2", "parent": "abdomen_1", "pivot": [0.0, 4.55, 5.35], "cubes": ab2_cubes})

    for s, tag in ((1, "l"), (-1, "r")):
        cx = s * 1.15
        bones.append({
            "name": f"cercus_{tag}", "parent": "abdomen_2",
            "pivot": [cx, 4.50, 11.85],
            "rotation": [10.0, s * 24.0, 0.0],
            "cubes": [cube([cx - 0.30, 4.22, 11.70], [cx + 0.30, 4.78, 17.90], "cercus")],
        })

    # =========================================================================
    # RIDGED CONVEX LEATHERY TEGMINA (Male harp+spots vs Female sleek in shared atlas!)
    # 3 cubes/wing give the turnaround sheet's gently rounded back while revealing banded belly!
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        y_off = 0.00 if s > 0 else 0.22
        z_start = -3.62 if s > 0 else -3.66
        z_end_off = 0.00 if s > 0 else 0.08
        deck_in = -0.32 if s > 0 else -0.42
        wcubes = []
        if sex in ("male", "both"):
            w_mid, w_out, w_len = 2.85, 3.72, 13.55
            x0, x1 = (deck_in, w_mid) if s > 0 else (-w_mid, -deck_in)
            r0, r1 = (w_mid - 0.14, w_out) if s > 0 else (-w_out, -(w_mid - 0.14))
            sk0, sk1 = (w_out - 0.44, w_out + 0.04) if s > 0 else (-(w_out + 0.04), -(w_out - 0.44))
            wcubes.append(cube([x0, 6.86 + y_off, z_start], [x1, 7.36 + y_off, z_start + w_len + z_end_off], "wing_deck_m"))
            wcubes.append(cube([r0, 6.42 + y_off, z_start + 0.12], [r1, 7.04 + y_off, z_start + w_len - 0.55 + z_end_off], "wing_ridge_m"))
            wcubes.append(cube([sk0, 5.20 + y_off, z_start + 0.28], [sk1, 6.56 + y_off, z_start + w_len - 2.35 + z_end_off], "wing_skirt_m"))
        if sex in ("female", "both"):
            w_mid, w_out, w_len = 2.65, 3.48, 13.15
            x0, x1 = (deck_in, w_mid) if s > 0 else (-w_mid, -deck_in)
            r0, r1 = (w_mid - 0.14, w_out) if s > 0 else (-w_out, -(w_mid - 0.14))
            sk0, sk1 = (w_out - 0.44, w_out + 0.04) if s > 0 else (-(w_out + 0.04), -(w_out - 0.44))
            wcubes.append(cube([x0, 6.86 + y_off, z_start], [x1, 7.36 + y_off, z_start + w_len + z_end_off], "wing_deck_f"))
            wcubes.append(cube([r0, 6.42 + y_off, z_start + 0.12], [r1, 7.04 + y_off, z_start + w_len - 0.55 + z_end_off], "wing_ridge_f"))
            wcubes.append(cube([sk0, 5.20 + y_off, z_start + 0.28], [sk1, 6.56 + y_off, z_start + w_len - 2.35 + z_end_off], "wing_skirt_f"))
        bones.append({
            "name": f"wing_{tag}", "parent": "body",
            "pivot": [s * 2.15, 7.02 + y_off, -3.65],
            "cubes": wcubes,
        })

    # =========================================================================
    # 6 ARTICULATED 3-BONE LEGS (exact y = 0.000, towering jumping knees + tidy pale spurs!)
    # =========================================================================
    for s, tag in ((1, "l"), (-1, "r")):
        bones.extend(_lean_leg_3(
            f"leg_{tag}1", s, "body",
            hip=(s * 2.85, 3.35, -7.20),
            foot_xz=(s * 6.65, -12.15),
            knee_frac=0.45, knee_y=4.65,
            ankle_frac=0.78, ankle_y=1.50,
            r_femur=0.62, r_tibia=0.45, r_tarsus=0.36,
        ))
        bones.extend(_lean_leg_3(
            f"leg_{tag}2", s, "body",
            hip=(s * 3.05, 3.30, -3.70),
            foot_xz=(s * 8.05, -3.10),
            knee_frac=0.45, knee_y=4.85,
            ankle_frac=0.78, ankle_y=1.55,
            r_femur=0.64, r_tibia=0.46, r_tarsus=0.36,
        ))
        bones.extend(_lean_leg_3(
            f"leg_{tag}3", s, "body",
            hip=(s * 3.55, 3.85, -0.85),
            foot_xz=(s * 7.85, 13.60),
            knee_frac=0.42, knee_y=10.65,
            ankle_frac=0.84, ankle_y=1.65,
            r_femur=0.98, r_tibia=0.50, r_tarsus=0.40,
            jumping_swell=True,
            hind_spurs=True,
            part_femur="leg_femur_j",
        ))

    return bones


def _sstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / max(1e-6, b - a)))
    return t * t * (3.0 - 2.0 * t)


def make_painter(variant="savanna_walnut"):
    P = PALETTES[variant]
    is_walnut = (variant == "savanna_walnut")
    FACE_BIAS = {"up": 1.10, "down": 0.74, "north": 1.00, "south": 0.92, "east": 0.95, "west": 0.95}

    def paint(box, face, x, y, z):
        part = box.get("_part", "")
        o, sz = box["origin"], box["size"]
        u = (x - o[0]) / max(sz[0], 1e-4)
        v = (y - o[1]) / max(sz[1], 1e-4)
        w = (z - o[2]) / max(sz[2], 1e-4)
        bias = FACE_BIAS.get(face, 1.0)
        g = hash3(int(math.floor(x * 2.0)), int(math.floor(y * 2.0)), int(math.floor(z * 2.0)))

        # 1. SMOOTH BEVELLED PRONOTUM
        if part == "pronotum":
            col = mix(P["chitin_dark"], P["chitin_mid"], 0.42 + 0.58 * v)
            if face == "up":
                sheen = math.exp(-((abs(x) - 1.35) ** 2) / 1.5) * (0.45 + 0.35 * (1.0 - w))
                col = mix(col, P["chitin_hi"], sheen * 0.78)
                # Crisp pale walnut/slate front & rear pronotum margin rims (Hero & Top views!)
                if w < 0.16 or w > 0.86:
                    col = mix(col, P["pronotum_rim"], 0.56)
            elif face in ("east", "west"):
                if v > 0.74 or w < 0.16 or w > 0.86:
                    col = mix(col, P["pronotum_rim"], 0.46)
                elif v < 0.24:
                    col = mix(col, P["femur_mid"], 0.32)
            return clamp_rgb(shade(col, bias * (0.95 + 0.10 * g)))

        # 2. ENDEARING BLOCKY-ROUNDED HEAD + SUBTLE BROW HIGHLIGHT + LABRUM
        if part in ("head_core", "head_crown", "head_face"):
            col = mix(P["chitin_dark"], P["chitin_mid"], 0.38 + 0.62 * v)
            if part == "head_crown" and face == "up":
                col = mix(col, P["chitin_hi"], 0.68)
            elif part == "head_face" and face == "north":
                # Subtle horizontal brow highlight band matching Front view!
                if 0.66 < v < 0.86 and abs(x) < 2.2:
                    col = mix(col, P["brow_bar"], 0.62)
                elif v < 0.32:
                    col = mix(col, P["labrum"], 0.45)
                # Subtle cheek highlight bars
                if 0.28 < v < 0.56 and 1.1 < abs(x) < 2.3:
                    col = mix(col, P["chitin_hi"], 0.36)
            elif face == "up" and abs(x) < 2.1:
                col = mix(col, P["chitin_hi"], 0.58)
            return clamp_rgb(shade(col, bias * (0.95 + 0.10 * g)))

        if part == "labrum":
            col = mix(P["chitin_mid"], P["labrum"], 0.55 + 0.45 * (1.0 - v))
            return clamp_rgb(shade(col, bias * (0.96 + 0.08 * g)))

        if part == "eye":
            col = mix(P["eye_core"], P["eye_rim"], 0.32 * v)
            # Crisp iconic bright-white specular catchlight pixel on upper-front eye corner (Hero & Front views!)
            if face in ("north", "east", "west") and 0.56 <= v <= 0.84 and w < 0.46:
                col = mix(col, P["eye_glint"], 0.94)
            return clamp_rgb(col)

        if part == "mandible":
            col = mix(P["chitin_dark"], P["mandible"], 0.45 + 0.55 * v)
            return clamp_rgb(shade(col, bias))

        if part == "palp":
            # Warm expressive segmented palps with bright sunlit dorsal highlight!
            seg_ring = 1.0 if (int(math.floor(w * 3.0)) % 2 == 0) else 0.0
            col = mix(P["palp_lo"], P["palp_hi"], 0.42 + 0.38 * v + 0.20 * seg_ring)
            return clamp_rgb(shade(col, bias))

        if part == "antenna":
            # Crisp subtle banded whip segmentation matching Hero & Side views!
            ring = int(math.floor(w * 9.0)) % 2
            col = P["antenna_a"] if ring == 0 else P["antenna_b"]
            return clamp_rgb(shade(col, bias))

        if part == "thorax_core":
            return clamp_rgb(shade(mix(P["chitin_dark"], P["chitin_mid"], 0.5 + 0.5 * v), bias))

        # 3. WARM OCHRE-AMBER & ESPRESSO BANDED ABDOMEN (Hero, Side & Back views!)
        if part == "ab_seg":
            # Crisp alternating dark espresso & warm ochre-amber tergite stripes!
            stripe_pos = (z * 0.58) % 1.0
            if stripe_pos < 0.46:
                col = P["ab_dark"]
            else:
                # Warm golden-ochre peak on lower flanks & sunlit dorsal curve
                band_hi = _sstep(0.46, 0.72, stripe_pos) * (1.0 - 0.5 * _sstep(0.84, 1.0, stripe_pos))
                col = mix(P["ab_band_mid"], P["ab_band_hi"], band_hi * (0.65 + 0.35 * (1.0 - abs(v - 0.55))))
            if face == "down":
                col = mix(col, P["belly"], 0.55)
            return clamp_rgb(shade(col, bias * (0.95 + 0.10 * g)))

        if part == "ab_belly":
            return clamp_rgb(shade(mix(P["ab_dark"], P["belly"], 0.55 + 0.35 * g), bias))

        if part == "cercus":
            col = mix(P["ab_dark"], P["cercus"], 0.45 + 0.45 * (1.0 - w))
            return clamp_rgb(shade(col, bias))

        if part == "ovipositor":
            col = mix(P["ovipositor_lo"], P["ovipositor_hi"], 0.38 + 0.62 * v)
            if w > 0.86:
                col = mix(col, P["chitin_dark"], 0.48)
            return clamp_rgb(shade(col, bias))

        # 4. RIDGED LEATHERY TEGMINA (Male 2-spotted harp vs Female sleek veined in shared atlas!)
        if part in ("wing_deck_m", "wing_deck_f", "wing_ridge_m", "wing_ridge_f"):
            is_male = part.endswith("_m")
            is_ridge = part.startswith("wing_ridge")
            col = mix(P["wing_dark"], P["wing_base"], 0.45 + 0.55 * (1.0 - 0.25 * w))

            if face == "up" or is_ridge:
                # Prominent longitudinal + angled rib veins matching Hero, Top & Back views!
                if is_ridge:
                    rib = abs(math.sin((w * 11.0 + u * 2.2) * math.pi))
                    col = mix(col, P["wing_hi"], 0.52 if rib < 0.26 else 0.0)
                    if u > 0.76 or u < 0.18:
                        col = mix(col, P["wing_hi"], 0.35)
                elif is_male:
                    # Male stridulatory harp & diagonal file veins!
                    dx_s = (abs(x) - 1.38) / 1.15
                    dz_s = (w - 0.14) / 0.14
                    spot_d2 = dx_s * dx_s + dz_s * dz_s
                    if spot_d2 < 1.05:
                        sp_t = 1.0 - _sstep(0.32, 1.05, spot_d2)
                        spot_col = mix(P["spot_edge"], P["spot_hi"], sp_t)
                        col = mix(col, spot_col, 0.74 if is_walnut else 0.94)
                    # Crisp curved harp + longitudinal stridulatory veins
                    diag = abs(math.sin((w * 9.5 + abs(x) * 1.15) * math.pi))
                    long_v = abs(math.sin((abs(x) * 2.6) * math.pi))
                    if diag < 0.18 or long_v < 0.16:
                        col = mix(col, P["wing_hi"], 0.62)
                    if w > 0.90:
                        col = mix(col, P["wing_dark"], 0.45)
                else:
                    # Female sleek parallel longitudinal veined tegmina
                    long_v = abs(math.sin((abs(x) * 3.1 + w * 1.4) * math.pi))
                    if long_v < 0.20:
                        col = mix(col, P["wing_hi"], 0.52)
                    if w < 0.10 or w > 0.92:
                        col = mix(col, P["wing_dark"], 0.38)
            return clamp_rgb(shade(col, bias * (0.95 + 0.10 * g)))

        if part in ("wing_skirt_m", "wing_skirt_f"):
            col = mix(P["wing_dark"], P["wing_skirt"], 0.45 + 0.55 * v)
            if abs(math.sin(w * 9.0 * math.pi)) < 0.18:
                col = mix(col, P["wing_hi"], 0.32)
            return clamp_rgb(shade(col, bias))

        # 5. ATHLETIC JUMPING HIND FEMORA + KNEE CAP + PALE TIBIAL SPURS
        if part == "leg_femur_j":
            col = mix(P["femur_dark"], P["femur_mid"], 0.35 + 0.65 * v)
            if face == "up" or v > 0.72:
                col = mix(col, P["femur_hi"], 0.66)
            elif face in ("east", "west", "north", "south"):
                # Subtle chevron muscle striation on jumping thigh!
                chev = abs(math.sin((u * 7.5 + abs(v - 0.5) * 2.6) * math.pi))
                if chev < 0.22:
                    col = mix(col, P["femur_dark"], 0.44)
                elif chev > 0.84:
                    col = mix(col, P["femur_hi"], 0.34)
            return clamp_rgb(shade(col, bias * (0.95 + 0.10 * g)))

        if part == "leg_knee":
            col = mix(P["femur_hi"], P["knee_hi"], 0.45 + 0.55 * v)
            return clamp_rgb(shade(col, bias))

        if part == "tibia_spur":
            # Crisp pale cream-tan hind tibial spurs matching Hero, Side & Back views!
            col = mix(P["spur_lo"], P["spur_hi"], 0.35 + 0.65 * v)
            return clamp_rgb(shade(col, bias))

        if part == "leg_femur":
            col = mix(P["femur_dark"], P["femur_mid"], 0.40 + 0.60 * v)
            if v > 0.72:
                col = mix(col, P["femur_hi"], 0.45)
            return clamp_rgb(shade(col, bias))

        if part == "leg_tibia":
            col = mix(P["femur_dark"], P["tibia_mid"], 0.45 + 0.55 * v)
            return clamp_rgb(shade(col, bias * (0.95 + 0.10 * g)))

        if part == "leg_tarsus":
            col = mix(P["femur_dark"], P["tarsus"], 0.42 + 0.58 * v)
            return clamp_rgb(shade(col, bias))

        return clamp_rgb(shade(P["chitin_mid"], bias))

    return paint


def build_painted_pair(variant="savanna_walnut"):
    """Packs ONE shared 256x256 opaque RGB atlas for BOTH Male & Female geos!"""
    master_bones = build_bones(sex="both")
    uv_bones, rows, tw, th = paint_faces(
        master_bones, TEXELS, make_painter(variant), world_coords=False,
    )

    def strip_for(sex):
        out = []
        for mb, ub in zip(master_bones, uv_bones):
            nb = dict(ub)
            kept = []
            for mc, uc in zip(mb.get("cubes", []), ub.get("cubes", [])):
                pt = mc.get("_part", "")
                if sex == "male" and (pt in ("ovipositor", "wing_deck_f", "wing_ridge_f", "wing_skirt_f")):
                    continue
                if sex == "female" and (pt in ("wing_deck_m", "wing_ridge_m", "wing_skirt_m")):
                    continue
                kept.append(uc)
            nb["cubes"] = kept
            out.append(nb)
        return out

    male_bones = strip_for("male")
    female_bones = strip_for("female")
    return {
        "male": male_bones,
        "female": female_bones,
        "rows": rows,
        "tex_w": tw,
        "tex_h": th,
        "clashes_male": face_clashes(male_bones),
        "clashes_female": face_clashes(female_bones),
    }


POSTURES = {
    "idle": {
        "label": "Idle (Calm)",
        "desc": "Expressive round head w/ bright white eye catchlights, warm 2-segment palps poised below mouth, towering jumping knees & ochre-banded abdomen",
        "bones": {},
    },
    "call": {
        "label": "Evening Call (45°)",
        "desc": "Male raises ridged leathery tegmina ~45° and rubs them rapidly side-to-side while body stays calmly anchored",
        "bones": {
            "wing_l": {"rotation": [44.0,  6.0, -4.0]},
            "wing_r": {"rotation": [46.0, -6.0,  4.0]},
        },
    },
    "groom_foot": {
        "label": "Foot Groom (Palps!)",
        "desc": "Straight from real cricket video: front-left leg lifts into mouth while both 2-segment maxillary palps curl inward to cradle & steady the foot!",
        "bones": {
            "body":       {"position": [-0.30, 0.25, 0.0], "rotation": [4.0, 2.0, -4.0]},
            "head":       {"rotation": [12.0, -6.0, -4.0]},
            "mandible_l": {"rotation": [0.0, 0.0,  14.0]},
            "mandible_r": {"rotation": [0.0, 0.0, -14.0]},
            "palp_l1":    {"rotation": [-18.0,  22.0, 0.0]},
            "palp_l2":    {"rotation": [-24.0,  28.0, 0.0]},
            "palp_r1":    {"rotation": [-16.0, -24.0, 0.0]},
            "palp_r2":    {"rotation": [-22.0, -30.0, 0.0]},
            "leg_l1_femur":  {"rotation": [0.0, 24.0, -42.0]},
            "leg_l1_tibia":  {"rotation": [0.0,  0.0,  28.0]},
            "leg_l1_tarsus": {"rotation": [0.0,  0.0,  20.0]},
        },
    },
    "hop": {
        "label": "Escape Hop",
        "desc": "Athletic towering jumping femora launch into a clean ~1-block savanna escape arc",
        "bones": {
            "body":       {"position": [0.0, 8.8, 0.0], "rotation": [-14.0, 0.0, 0.0]},
            "head":       {"rotation": [8.0, 0.0, 0.0]},
            "antenna_l1": {"rotation": [-4.0, -24.0, 0.0]},
            "antenna_r1": {"rotation": [-4.0,  24.0, 0.0]},
            "leg_l3_femur": {"rotation": [0.0, -10.0, -26.0]},
            "leg_r3_femur": {"rotation": [0.0,  10.0,  26.0]},
            "leg_l3_tibia": {"rotation": [0.0,   0.0, -64.0]},
            "leg_r3_tibia": {"rotation": [0.0,   0.0,  64.0]},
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
        body_only = [b for b in res["male"] if b["name"] in ("root", "body", "head", "abdomen_1", "abdomen_2")]
        bmn, bmx, _ = world_bounds(body_only)
        print(
            f"Field Cricket [{vkey:14s}]: tex={res['tex_w']}x{res['tex_h']} RGB | "
            f"bones={len(res['male'])} | Male={nm}c (clashes={len(res['clashes_male'])}), "
            f"Female={nf}c (clashes={len(res['clashes_female'])}) | "
            f"minY={mn[1]:.4f} px | BodyLen={(bmx[2]-bmn[2])*px:.3f}b"
        )
        for cl in res["clashes_male"] + res["clashes_female"]:
            print("  CLASH:", cl)


if __name__ == "__main__":
    summarize()
