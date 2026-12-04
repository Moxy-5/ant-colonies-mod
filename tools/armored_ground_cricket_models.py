"""Armored Ground Cricket (Acanthoplus discoidalis — Koringkriek) — Model & Paint Builder.

Prey Insects Batch 1 (#1 of 3) — antcolonies:armored_ground_cricket (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.225 (71.11 model px = 1.0 real block, px = 0.0140625 blocks/px).
Target drawn size:
  - Body length:   ~0.42 blocks (~30 px nose to rear tip; ~0.57b with sweeping antennae)
  - Legspan width: ~0.34 blocks (~24 px across mid/hind feet)
  - Height:        ~0.21 blocks (~15 px to arched spiky saddle & high hind knees)

Stage 2/3 (Sculptural Detail + Rich Pixel-Art Paint):
  - Sculpted detail: paired maxillary palps flanking the crushing mandibles, tiny rear
    katydid cerci beside the curved ovipositor, 12 conical two-tier pronotum spines.
  - Rich pixel art (TEXELS = 3.0, world_coords=True): weathered savanna olive-bronze &
    khaki pitted armor saddle with pale ochre flanged border, chestnut-to-ivory thorn
    gradients, banded terracotta/sandstone barrel tergites with pale cream flank stripe,
    glossy espresso eyes with specular glint, and diagonal chevron stripes on hind femora.

Run:
    python tools/armored_ground_cricket_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png, face_clashes  # noqa: E402
from insect_prey_common import (  # noqa: E402
    smooth_ring_z, dome_ring_z, radial_leg_3, radial_antenna_2,
    world_bounds, make_plain_painter, clamp_rgb,
)

MODEL_SCALE = 0.160  # 100.0 model px = 1.0 real block (~0.30b body — approved prey scale vs 0.70b Tarantula!)
TEXELS = 3.0
WORKSHOP_LOOK = "rich"  # "rich" = Stage 3 pixel-art paint; "plain" = Stage 1 studio clay

PLAIN_PALETTE = {
    "thorax":       (118, 102, 76),
    "pronotum":     (132, 114, 82),
    "pronotum_rim": (152, 130, 94),
    "spine":        (96, 74, 52),
    "spine_tip":    (186, 158, 114),
    "abdomen":      (152, 122, 86),
    "abdomen_band": (118, 90, 62),
    "belly":        (106, 86, 62),
    "ovipositor":   (104, 72, 46),
    "cerci":        (96, 70, 48),
    "head":         (138, 112, 80),
    "palp":         (114, 88, 60),
    "eye":          (30, 24, 22),
    "mandible":     (64, 42, 30),
    "antenna":      (84, 64, 46),
    "leg_coxa":     (112, 88, 62),
    "leg_femur":    (138, 106, 74),
    "leg_tibia":    (102, 78, 54),
    "leg_tarsus":   (66, 50, 38),
    "leg_joint":    (86, 64, 46),
}


def _spine_cone(cubes, bx, by, bz, base_r, height, rot_deg, part="spine"):
    """Builds a crisp two-tier tapered Minecraft spike rooted at (bx, by, bz) pointing +Y locally."""
    piv = [bx, by, bz]
    cubes.append(rot_cube(
        [bx - base_r, by - 0.15, bz - base_r],
        [bx + base_r, by + height * 0.56, bz + base_r],
        part, rotation=rot_deg, pivot=piv,
    ))
    tr = base_r * 0.50
    cubes.append(rot_cube(
        [bx - tr, by + height * 0.46, bz - tr],
        [bx + tr, by + height, bz + tr],
        "spine_tip", rotation=rot_deg, pivot=piv,
    ))


def build_bones():
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0]}]
    y_belly = 4.6

    # =========================================================================
    # 1. BODY / THORAX + ICONIC SPIKY ARMORED SADDLE PRONOTUM
    # =========================================================================
    body_cubes = []
    smooth_ring_z(body_cubes, -7.2, -3.4, y_belly + 2.44, 3.55, 2.35, "thorax", detail=3, jitter=0.1)
    smooth_ring_z(body_cubes, -3.6, +1.4, y_belly + 2.60, 4.15, 2.55, "thorax", detail=3, jitter=0.2)

    dome_ring_z(body_cubes, -8.3, -5.0, y_belly + 3.2, 4.25, 3.85, "pronotum", detail=3, jitter=0.3)
    dome_ring_z(body_cubes, -5.2, -0.8, y_belly + 3.0, 4.95, 4.35, "pronotum", detail=4, jitter=0.4)
    dome_ring_z(body_cubes, -1.0, +2.6, y_belly + 3.7, 5.15, 3.95, "pronotum_rim", detail=4, jitter=0.5)

    for s in (-1, 1):
        body_cubes.append(rot_cube(
            [s * 4.55 - 0.55, y_belly + 2.35, -6.8],
            [s * 4.55 + 0.55, y_belly + 5.20, +1.8],
            "pronotum_rim", rotation=[0.0, 0.0, s * -12.0], pivot=[s * 4.55, y_belly + 3.8, -2.5],
        ))

    for s in (-1, 1):
        _spine_cone(body_cubes, s * 2.45, y_belly + 6.45, -7.25, 0.62, 2.35, [-26.0, 0.0, s * 28.0])
        _spine_cone(body_cubes, s * 4.75, y_belly + 5.10, -4.40, 0.66, 2.45, [-6.0, 0.0, s * 62.0])
        _spine_cone(body_cubes, s * 4.85, y_belly + 5.35, -0.45, 0.68, 2.55, [14.0, 0.0, s * 58.0])
        _spine_cone(body_cubes, s * 1.95, y_belly + 7.05, -2.60, 0.58, 2.05, [8.0, 0.0, s * 18.0])
        _spine_cone(body_cubes, s * 3.10, y_belly + 7.10, +2.05, 0.62, 2.45, [34.0, 0.0, s * 30.0])
        _spine_cone(body_cubes, s * 1.25, y_belly + 7.35, +2.35, 0.58, 2.25, [38.0, 0.0, s * 10.0])

    bones.append({"name": "body", "parent": "root", "pivot": [0.0, y_belly + 2.8, -1.5], "cubes": body_cubes})

    # =========================================================================
    # 2. VERTICAL HYPOGNATHOUS HEAD, EYES, MAXILLARY PALPS, MANDIBLES & ANTENNAE
    # =========================================================================
    head_piv = [0.0, y_belly + 3.8, -7.8]
    head_cubes = [
        rot_cube([-3.05, y_belly + 1.15, -11.35], [3.05, y_belly + 6.25, -7.45],
                 "head", rotation=[10.0, 0.0, 0.0], pivot=head_piv),
        rot_cube([-2.35, y_belly + 5.55, -10.85], [2.35, y_belly + 6.75, -7.65],
                 "head", rotation=[10.0, 0.0, 0.0], pivot=head_piv),
        rot_cube([-2.45, y_belly + 0.35, -11.05], [2.45, y_belly + 2.05, -8.35],
                 "head", rotation=[12.0, 0.0, 0.0], pivot=head_piv),
    ]
    for s in (-1, 1):
        head_cubes.append(cube(
            [s * 2.65 - 0.85, y_belly + 4.05, -11.20],
            [s * 2.65 + 0.85, y_belly + 5.75, -9.45],
            "eye",
        ))
        head_cubes.append(cube(
            [s * 2.40 - 0.65, y_belly + 5.55, -10.95],
            [s * 2.40 + 0.65, y_belly + 6.10, -9.55],
            "pronotum_rim",
        ))
        # Stage 2 sculptural detail: sensory maxillary palps flanking the jaws!
        head_cubes.append(rot_cube(
            [s * 2.25 - 0.34, y_belly - 0.55, -11.65],
            [s * 2.25 + 0.34, y_belly + 0.85, -10.85],
            "palp", rotation=[-24.0, 0.0, s * -12.0], pivot=[s * 2.25, y_belly + 0.7, -10.9],
        ))

    bones.append({"name": "head", "parent": "body", "pivot": head_piv, "cubes": head_cubes})

    for side, s in (("left", 1), ("right", -1)):
        mpiv = [s * 1.45, y_belly + 0.95, -10.25]
        mcubes = [
            rot_cube(
                [s * 1.35 - 0.72, y_belly - 1.10, -10.85],
                [s * 1.35 + 0.72, y_belly + 1.05, -9.55],
                "mandible", rotation=[8.0, 0.0, s * -16.0], pivot=mpiv,
            ),
            rot_cube(
                [s * 0.72 - 0.52, y_belly - 1.65, -10.65],
                [s * 0.72 + 0.52, y_belly - 0.55, -9.65],
                "mandible", rotation=[8.0, 0.0, s * -32.0], pivot=mpiv,
            ),
        ]
        bones.append({"name": f"mandible_{side}", "parent": "head", "pivot": mpiv, "cubes": mcubes})

    for side, s in (("l", 1), ("r", -1)):
        bones.extend(radial_antenna_2(
            f"antenna_{side}", s, "head",
            root_pt=[s * 1.15, y_belly + 5.15, -11.20],
            mid_pt=[s * 4.20, y_belly + 8.35, -16.80],
            tip_pt=[s * 8.40, y_belly + 9.20, -22.20],
            r1=0.38, r2=0.25, part="antenna",
        ))

    # =========================================================================
    # 3. PLUMP BARREL-SHAPED SEGMENTED ABDOMEN + CURVED OVIPOSITOR & CERCI
    # =========================================================================
    ab_piv = [0.0, y_belly + 3.2, +1.2]
    ab_cubes = []
    segs = [
        (0.8,  3.7, y_belly + 3.25, 4.85, 3.65, "abdomen",      0.1),
        (3.4,  6.5, y_belly + 3.40, 5.45, 4.05, "abdomen_band", 0.2),
        (6.2,  9.2, y_belly + 3.30, 5.30, 3.90, "abdomen",      0.3),
        (8.9, 11.6, y_belly + 2.95, 4.55, 3.40, "abdomen_band", 0.4),
        (11.3, 13.5, y_belly + 2.55, 3.35, 2.55, "abdomen",     0.5),
        (13.2, 14.6, y_belly + 2.25, 2.05, 1.60, "abdomen_band", 0.6),
    ]
    for z0, z1, cy, rx, ry, part, jit in segs:
        smooth_ring_z(ab_cubes, z0, z1, cy, rx, ry, part, detail=4, jitter=jit, top_flat=1.06, bot_flat=0.88)

    ab_cubes.append(cube([-2.6, y_belly - 0.15, +2.0], [2.6, y_belly + 1.05, +11.6], "belly"))

    ov_piv = [0.0, y_belly + 2.1, +14.2]
    ab_cubes.append(rot_cube([-0.46, y_belly + 1.65, +14.0], [0.46, y_belly + 2.75, +16.8],
                             "ovipositor", rotation=[20.0, 0.0, 0.0], pivot=ov_piv))
    ab_cubes.append(rot_cube([-0.32, y_belly + 2.45, +16.4], [0.32, y_belly + 3.25, +18.2],
                             "ovipositor", rotation=[30.0, 0.0, 0.0], pivot=[0.0, y_belly + 2.8, +16.5]))
    # Stage 2 sculptural detail: tiny paired rear katydid cerci
    for s in (-1, 1):
        ab_cubes.append(rot_cube(
            [s * 1.15 - 0.26, y_belly + 1.95, +14.1],
            [s * 1.15 + 0.26, y_belly + 2.55, +15.8],
            "cerci", rotation=[14.0, s * 22.0, 0.0], pivot=[s * 1.15, y_belly + 2.25, +14.2],
        ))

    bones.append({"name": "abdomen", "parent": "body", "pivot": ab_piv, "cubes": ab_cubes})

    # =========================================================================
    # 4. SIX LONG MUSCULAR FLIGHTLESS WALKING LEGS (Exact y=0.000 grounding!)
    # =========================================================================
    leg_specs = [
        (1, 3.25, y_belly + 1.35, -5.60,  8.80, -11.40, 0.44,  7.40, 0.80, 2.05, 0.88, 0.64, 0.50, 1.00, 2),
        (2, 3.70, y_belly + 1.35, -1.60, 11.20,  -2.20, 0.45,  8.10, 0.80, 2.15, 0.94, 0.68, 0.52, 1.04, 2),
        (3, 3.90, y_belly + 1.85, +2.60, 11.60, +14.80, 0.48, 13.80, 0.84, 2.55, 1.24, 0.78, 0.56, 1.48, 3),
    ]
    for side, s in (("l", 1), ("r", -1)):
        for idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rm, sw, sp in leg_specs:
            bones.extend(radial_leg_3(
                f"leg_{side}{idx}", s, "body",
                hip=[s * hx, hy, hz],
                foot_xz=[s * fx, fz],
                knee_frac=kf, knee_y=ky,
                ankle_frac=af, ankle_y=ay,
                r_femur=rf, r_tibia=rt, r_tarsus=rm,
                femur_swell=sw, tibia_spines=sp,
            ))

    return bones


# =============================================================================
# STAGE 3: RICH PIXEL-ART PAINT (Real-Inspired Acanthoplus discoidalis!)
# =============================================================================
_PLAIN_PAINTER = make_plain_painter(PLAIN_PALETTE)
_FACE_BIAS = {"up": 1.08, "down": 0.76, "north": 1.00, "south": 0.92, "east": 0.96, "west": 0.96}

C_SAND       = (176, 144, 102)  # sunlit savanna sandstone
C_KHAKI      = (142, 126, 86)   # weathered olive-khaki armor plate
C_OLIVE_DARK = (92, 84, 56)     # recessed armor olive-bronze
C_TERRACOTTA = (158, 96, 62)    # warm African clay tergite bands
C_RUST_DEEP  = (114, 66, 42)    # deep abdominal segment shadow
C_CREAM      = (216, 194, 146)  # pale lateral flank stripe & saddle rim
C_UMBER      = (68, 50, 36)     # dark armor seams & sutures
C_ESPRESSO   = (36, 26, 20)     # crushing jaws & dark joints
C_IVORY      = (214, 188, 138)  # sharp bone-ivory thorn tips
C_AMBER      = (146, 98, 54)    # warm chitin ovipositor / leg highlights


def paint_cricket_rich(box, face, x, y, z):
    part = box.get("_part", "")
    bone = box.get("_bone", "")
    fb = _FACE_BIAS.get(face, 1.0)
    # Crisp Minecraft pixel-art grain (at model-pixel resolution)
    gx, gy, gz = int(math.floor(x * 2.5)), int(math.floor(y * 2.5)), int(math.floor(z * 2.5))
    n_fine = hash3(gx, gy, gz)
    n_med  = hash3(int(math.floor(x * 1.1)), int(math.floor(y * 1.1)), int(math.floor(z * 1.1)))

    # --- Compound Eyes (glossy espresso-black with bright specular catchlight!) ---
    if part == "eye":
        col = (28, 22, 20)
        # Facet shimmer + crisp off-white catchlight pixel on upper front corner
        if face in ("north", "east", "west", "up") and y > 9.6 and z < -10.45:
            if (face == "north" and abs(abs(x) - 2.95) < 0.45) or (face in ("east", "west") and z < -10.65 and y > 9.85):
                return (236, 232, 220)
        if y > 9.4:
            col = mix(col, (56, 46, 40), 0.35)
        return clamp_rgb(shade(col, fb * (0.94 + 0.12 * n_fine)))

    # --- Crushing Mandibles (dark lacquered mahogany-obsidian jaws) ---
    if part == "mandible":
        t = smooth((5.6 - y) / 2.6)
        col = mix(C_UMBER, C_ESPRESSO, t * 0.85)
        if abs(x) < 0.75 and y < 4.1:
            col = (26, 18, 15)  # razor bite edge
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))

    # --- Pronotum Armored Saddle & Flared Rim (pitted medieval desert armor!) ---
    if part in ("pronotum", "pronotum_rim"):
        # Warm olive-khaki crown fading to weathered bronze flanks with pale cream-ochre border!
        col = mix(C_KHAKI, C_SAND, 0.25 + 0.45 * smooth((y - 8.2) / 3.4))
        # Subtle dark median dorsal ridge groove down X = 0
        if abs(x) < 0.48 and face == "up":
            col = mix(col, C_OLIVE_DARK, 0.58)
        # Raised pale cream-ochre rim along the outer collar edge and flared rear crest
        if part == "pronotum_rim" and (z > 1.35 or abs(x) > 4.25 or z < -7.75):
            col = mix(col, C_CREAM, 0.58)
        # Dark recessed transverse collar grooves across the saddle (authentic katydid pronotum sulci!)
        if abs(z + 5.1) < 0.35 or abs(z + 0.9) < 0.38:
            col = mix(col, C_UMBER, 0.62)
        # Characteristic Acanthoplus armor dimple pores (subtle crisp stipple pits)
        if n_fine < 0.14 and face in ("up", "east", "west"):
            col = mix(col, C_UMBER, 0.42)
        elif n_med > 0.76:
            col = mix(col, C_CREAM, 0.22)
        return clamp_rgb(shade(col, fb * (0.94 + 0.12 * n_fine)))

    # --- Conical Pronotum Thorns (chestnut root -> sharp ivory-bone tip!) ---
    if part == "spine":
        col = mix(C_UMBER, C_AMBER, 0.45 + 0.35 * n_med)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))
    if part == "spine_tip":
        col = mix(C_SAND, C_IVORY, 0.68 + 0.20 * n_fine)
        return clamp_rgb(shade(col, fb))

    # --- Plump Barrel-Shaped Abdomen (banded terracotta/sandstone + pale cream side stripe!) ---
    if part in ("abdomen", "abdomen_band"):
        # Authentic Acanthoplus segment rings: warm terracotta-sandstone dorsal plates + dark seams
        seg_wave = (z - 0.8) % 2.85
        is_seam = seg_wave < 0.38 or seg_wave > 2.62
        if part == "abdomen_band":
            col = mix(C_TERRACOTTA, C_SAND, 0.35 + 0.25 * n_med)
        else:
            col = mix(C_SAND, C_KHAKI, 0.38 + 0.20 * n_med)
        # Subtle dark dorsal mid-stripe & terracotta saddle freckles
        if abs(x) < 1.15 and y > 9.4:
            col = mix(col, C_RUST_DEEP, 0.44)
        # Signature pale cream-sandstone lateral flank stripe along mid-side!
        if abs(x) > 3.15 and 6.8 < y < 8.7:
            col = mix(col, C_CREAM, 0.65)
        # Crisp dark umber tergite intersegmental grooves
        if is_seam:
            col = mix(col, C_UMBER, 0.68)
        # Shaded lower belly blend
        if y < 6.4:
            col = mix(col, C_OLIVE_DARK, smooth((6.4 - y) / 2.2) * 0.55)
        # Desert mottling specks
        if n_fine < 0.12:
            col = mix(col, C_UMBER, 0.36)
        return clamp_rgb(shade(col, fb * (0.94 + 0.12 * n_fine)))

    # --- Head Armor Plate ---
    if part == "head":
        col = mix(C_SAND, C_KHAKI, 0.35 + 0.30 * smooth((y - 6.0) / 4.5))
        # Dark vertical facial suture lines framing the front clypeus
        if face == "north" and abs(abs(x) - 1.35) < 0.28 and y < 9.2:
            col = mix(col, C_UMBER, 0.52)
        if face == "north" and abs(x) < 1.1 and y < 7.2:
            col = mix(col, C_CREAM, 0.32)  # pale lower frons plate
        return clamp_rgb(shade(col, fb * (0.94 + 0.12 * n_fine)))

    # --- Muscular Legs (diagonal chevron muscle bands on Pair III hind femora!) ---
    if part == "leg_femur":
        col = mix(C_SAND, C_AMBER, 0.42)
        # Classic katydid/cricket herringbone chevron striping on the big Pair III hind thigh!
        if "3_" in bone:
            o = box["origin"]
            sz = box["size"]
            u_along = (x - o[0]) / max(0.01, sz[0])
            if bone.startswith("leg_r"):
                u_along = 1.0 - u_along
            v_h = (y - o[1]) / max(0.01, sz[1])
            chev = math.sin((u_along * 18.0 + abs(v_h - 0.52) * 5.5))
            if chev > 0.38:
                col = mix(col, C_UMBER, 0.56)
            elif chev < -0.45:
                col = mix(col, C_CREAM, 0.32)
        else:
            if n_med < 0.30:
                col = mix(col, C_UMBER, 0.28)
        return clamp_rgb(shade(col, fb * (0.94 + 0.12 * n_fine)))

    if part == "leg_tibia":
        col = mix(C_AMBER, C_UMBER, 0.48 + 0.20 * n_med)
        return clamp_rgb(shade(col, fb * (0.94 + 0.12 * n_fine)))

    if part == "leg_tarsus":
        col = mix(C_UMBER, C_ESPRESSO, 0.55)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))

    if part == "leg_joint":
        col = mix(C_RUST_DEEP, C_IVORY, 0.28 if y > 4.0 else 0.08)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))

    if part in ("ovipositor", "cerci"):
        t = smooth((z - 14.0) / 4.2)
        col = mix(C_AMBER, C_ESPRESSO, t * 0.72)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))

    if part in ("antenna", "palp"):
        col = mix(C_AMBER, C_UMBER, 0.58 + 0.25 * n_med)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))

    # Thorax / belly fallback
    base = PLAIN_PALETTE.get(part, C_KHAKI)
    return clamp_rgb(shade(base, fb * (0.94 + 0.12 * n_fine)))


def paint_cricket(box, face, x, y, z):
    if WORKSHOP_LOOK == "plain":
        return _PLAIN_PAINTER(box, face, x, y, z)
    return paint_cricket_rich(box, face, x, y, z)


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_cricket, world_coords=True)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w, h, l = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    _, rows, tw, th = paint_faces(bones, TEXELS, paint_cricket, world_coords=True)
    print(f"Armored Ground Cricket — Stage 2/3 ({WORKSHOP_LOOK}, {tw}x{th} tex):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes}, Face clashes: {len(clashes)}")
    for cl in clashes[:8]:
        print("  CLASH:", cl)
    print(f"  Bounds (px): W={w:.2f} ({w*MODEL_SCALE/16:.3f}b) H={h:.2f} ({h*MODEL_SCALE/16:.3f}b) L={l:.2f} ({l*MODEL_SCALE/16:.3f}b)")
    print("  Foot min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k})


if __name__ == "__main__":
    main()
