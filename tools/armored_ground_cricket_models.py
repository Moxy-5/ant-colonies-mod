"""Armored Ground Cricket (Acanthoplus discoidalis — Koringkriek) — Model Builder.

Prey Insects Batch 1 (#1 of 3) — antcolonies:armored_ground_cricket (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.25 (64 model px = 1.0 real block, px = 0.015625 blocks/px).
Target drawn size:
  - Body length:   ~0.42 blocks (~27 px nose to rear tip; ~0.55b with sweeping antennae)
  - Legspan width: ~0.36 blocks (~23 px across mid/hind feet)
  - Height:        ~0.24 blocks (~15.5 px to arched spiky saddle & high hind knees)

Realism-meets-Minecraft Stage 1 (Plain 3D Shape):
  - Chunky flightless katydid tank: no wings, plump barrel-shaped segmented abdomen,
    heavy overhanging spiked saddle pronotum (front collar spines, shoulder spines,
    flaring rear armor crown), vertical hypognathous head with strong downward mandibles,
    long sweeping 2-segment thread antennae, short upward-curving katydid ovipositor blade,
    and 6 long muscular flightless walking legs with big high-arched hind femora.

Run:
    python tools/armored_ground_cricket_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, paint_faces, png, face_clashes  # noqa: E402
from insect_prey_common import (  # noqa: E402
    smooth_ring_z, dome_ring_z, radial_leg_3, radial_antenna_2,
    world_bounds, make_plain_painter,
)

MODEL_SCALE = 0.225  # 71.11 model px = 1.0 real block (~0.42b body — clear Tarantula prey!)
TEXELS = 2.0
WORKSHOP_LOOK = "plain"

# Stage 1 Studio Clay color blocking (real-inspired sandstone, olive-bronze armor & contrasting spines)
PLAIN_PALETTE = {
    "thorax":       (118, 102, 76),   # armored bronze-olive thorax under-body
    "pronotum":     (132, 114, 82),   # iconic broad armored saddle shield
    "pronotum_rim": (152, 130, 94),   # raised flanged saddle border
    "spine":        (96, 74, 52),     # sharp thorny pronotum spikes (warm chestnut-bronze)
    "spine_tip":    (186, 158, 114),  # pale bone-ivory thorn tips (reads crisply from top!)
    "abdomen":      (152, 122, 86),   # plump warm sandstone barrel abdomen
    "abdomen_band": (118, 90, 62),    # dark terracotta segment banding
    "belly":        (106, 86, 62),    # shaded ventral sternites
    "ovipositor":   (104, 72, 46),    # subtle curved katydid rear blade
    "head":         (138, 112, 80),   # vertical armored face plate
    "eye":          (30, 24, 22),     # glossy dark compound eyes
    "mandible":     (64, 42, 30),     # chunky crushing jaws
    "antenna":      (84, 64, 46),     # long sweeping thread antennae
    "leg_coxa":     (112, 88, 62),
    "leg_femur":    (138, 106, 74),   # muscular tan-ochre femora
    "leg_tibia":    (102, 78, 54),    # spiny armored tibiae
    "leg_tarsus":   (66, 50, 38),     # dark gripping feet
    "leg_joint":    (86, 64, 46),     # knee & tibial spine accents
}


def _spine_cone(cubes, bx, by, bz, base_r, height, rot_deg, part="spine"):
    """Builds a crisp two-tier tapered Minecraft spike rooted at (bx, by, bz) pointing +Y locally."""
    piv = [bx, by, bz]
    # Broad conical base
    cubes.append(rot_cube(
        [bx - base_r, by - 0.15, bz - base_r],
        [bx + base_r, by + height * 0.56, bz + base_r],
        part, rotation=rot_deg, pivot=piv,
    ))
    # Sharp tapered bone-ivory tip
    tr = base_r * 0.50
    cubes.append(rot_cube(
        [bx - tr, by + height * 0.46, bz - tr],
        [bx + tr, by + height, bz + tr],
        "spine_tip", rotation=rot_deg, pivot=piv,
    ))


def build_bones():
    bones = []

    # Ground clearance: high-legged flightless savanna walker
    y_belly = 4.6

    # =========================================================================
    # 1. BODY / THORAX + ICONIC SPIKY ARMORED SADDLE PRONOTUM
    # =========================================================================
    body_cubes = []

    # Under-thorax core where legs anchor (Z from -7.4 front to +1.8 rear)
    smooth_ring_z(body_cubes, -7.2, -3.4, y_belly + 2.44, 3.55, 2.35, "thorax", detail=3, jitter=0.1)
    smooth_ring_z(body_cubes, -3.6, +1.4, y_belly + 2.60, 4.15, 2.55, "thorax", detail=3, jitter=0.2)

    # Enlarged armored saddle pronotum overhanging thorax (-8.2 front collar to +2.8 flared rear hood!)
    # Front collar arch (sloping forward slightly over the head)
    dome_ring_z(body_cubes, -8.3, -5.0, y_belly + 3.2, 4.25, 3.85, "pronotum", detail=3, jitter=0.3)
    # Mid saddle vault (broadest, heavily armored central shield)
    dome_ring_z(body_cubes, -5.2, -0.8, y_belly + 3.0, 4.95, 4.35, "pronotum", detail=4, jitter=0.4)
    # Flared raised rear saddle lip (iconic Acanthoplus helmet-like back shield overlapping abdomen!)
    dome_ring_z(body_cubes, -1.0, +2.6, y_belly + 3.7, 5.15, 3.95, "pronotum_rim", detail=4, jitter=0.5)

    # Raised armored lateral flank skirts on pronotum
    for s in (-1, 1):
        body_cubes.append(rot_cube(
            [s * 4.55 - 0.55, y_belly + 2.35, -6.8],
            [s * 4.55 + 0.55, y_belly + 5.20, +1.8],
            "pronotum_rim", rotation=[0.0, 0.0, s * -12.0], pivot=[s * 4.55, y_belly + 3.8, -2.5],
        ))

    # --- Signature Acanthoplus Conical Pronotum Spines (clean symmetric silhouette!) ---
    for s in (-1, 1):
        # Front brow/collar horn pair pointing up-forward-out
        _spine_cone(body_cubes, s * 2.45, y_belly + 6.45, -7.25, 0.62, 2.35, [-26.0, 0.0, s * 28.0])
        # Mid-lateral shoulder spikes jutting boldly outward
        _spine_cone(body_cubes, s * 4.75, y_belly + 5.10, -4.40, 0.66, 2.45, [-6.0, 0.0, s * 62.0])
        # Rear-lateral saddle spikes jutting outward & slightly back
        _spine_cone(body_cubes, s * 4.85, y_belly + 5.35, -0.45, 0.68, 2.55, [14.0, 0.0, s * 58.0])
        # Dorsal mid-ridge spine pair
        _spine_cone(body_cubes, s * 1.95, y_belly + 7.05, -2.60, 0.58, 2.05, [8.0, 0.0, s * 18.0])
        # Iconic rear crown rim spines (4 along the flared back lip -> unmistakable silhouette!)
        _spine_cone(body_cubes, s * 3.10, y_belly + 7.10, +2.05, 0.62, 2.45, [34.0, 0.0, s * 30.0])
        _spine_cone(body_cubes, s * 1.25, y_belly + 7.35, +2.35, 0.58, 2.25, [38.0, 0.0, s * 10.0])

    bones.append({"name": "body", "pivot": [0.0, y_belly + 2.8, -1.5], "cubes": body_cubes})

    # =========================================================================
    # 2. VERTICAL HYPOGNATHOUS HEAD, COMPOUND EYES, MANDIBLES & SWEEPING ANTENNAE
    # =========================================================================
    head_piv = [0.0, y_belly + 3.8, -7.8]
    head_cubes = [
        # Main vertical katydid cranium tucked cleanly under the overhanging pronotum collar
        rot_cube([-3.05, y_belly + 1.15, -11.35], [3.05, y_belly + 6.25, -7.45],
                 "head", rotation=[10.0, 0.0, 0.0], pivot=head_piv),
        # Rounded forehead crown
        rot_cube([-2.35, y_belly + 5.55, -10.85], [2.35, y_belly + 6.75, -7.65],
                 "head", rotation=[10.0, 0.0, 0.0], pivot=head_piv),
        # Lower cheek/clypeus taper down to heavy mandibles
        rot_cube([-2.45, y_belly + 0.35, -11.05], [2.45, y_belly + 2.05, -8.35],
                 "head", rotation=[12.0, 0.0, 0.0], pivot=head_piv),
    ]
    # Prominent rounded dark compound eyes on upper-front head corners
    for s in (-1, 1):
        head_cubes.append(cube(
            [s * 2.65 - 0.85, y_belly + 4.05, -11.20],
            [s * 2.65 + 0.85, y_belly + 5.75, -9.45],
            "eye",
        ))
        # Tiny brow ridge over eye
        head_cubes.append(cube(
            [s * 2.40 - 0.65, y_belly + 5.55, -10.95],
            [s * 2.40 + 0.65, y_belly + 6.10, -9.55],
            "pronotum_rim",
        ))

    bones.append({"name": "head", "parent": "body", "pivot": head_piv, "cubes": head_cubes})

    # Chunky articulated downward-pointing crushing mandibles!
    for side, s in (("left", 1), ("right", -1)):
        mpiv = [s * 1.45, y_belly + 0.95, -10.25]
        mcubes = [
            rot_cube(
                [s * 1.35 - 0.72, y_belly - 1.10, -10.85],
                [s * 1.35 + 0.72, y_belly + 1.05, -9.55],
                "mandible", rotation=[8.0, 0.0, s * -16.0], pivot=mpiv,
            ),
            # Inward-curving bite tip
            rot_cube(
                [s * 0.72 - 0.52, y_belly - 1.65, -10.65],
                [s * 0.72 + 0.52, y_belly - 0.55, -9.65],
                "mandible", rotation=[8.0, 0.0, s * -32.0], pivot=mpiv,
            ),
        ]
        bones.append({"name": f"mandible_{side}", "parent": "head", "pivot": mpiv, "cubes": mcubes})

    # Long, graceful 2-segment forward-sweeping katydid thread antennae
    for side, s in (("l", 1), ("r", -1)):
        bones.extend(radial_antenna_2(
            f"antenna_{side}", s, "head",
            root_pt=[s * 1.15, y_belly + 5.15, -11.20],
            mid_pt=[s * 4.20, y_belly + 8.35, -16.80],
            tip_pt=[s * 8.40, y_belly + 9.20, -22.20],
            r1=0.38, r2=0.25, part="antenna",
        ))

    # =========================================================================
    # 3. PLUMP BARREL-SHAPED SEGMENTED ABDOMEN + SHORT CURVED OVIPOSITOR BLADE
    # =========================================================================
    ab_piv = [0.0, y_belly + 3.2, +1.2]
    ab_cubes = []
    # Plumper, rounder barrel-shaped armored katydid abdomen (Z from +0.8 to +13.8)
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

    # Subtle shaded ventral keel along belly
    ab_cubes.append(cube([-2.6, y_belly - 0.15, +2.0], [2.6, y_belly + 1.05, +11.6], "belly"))

    # Compact upward-curving katydid rear ovipositor tip
    ov_piv = [0.0, y_belly + 2.1, +14.2]
    ab_cubes.append(rot_cube([-0.46, y_belly + 1.65, +14.0], [0.46, y_belly + 2.75, +16.8],
                             "ovipositor", rotation=[20.0, 0.0, 0.0], pivot=ov_piv))
    ab_cubes.append(rot_cube([-0.32, y_belly + 2.45, +16.4], [0.32, y_belly + 3.25, +18.2],
                             "ovipositor", rotation=[30.0, 0.0, 0.0], pivot=[0.0, y_belly + 2.8, +16.5]))

    bones.append({"name": "abdomen", "parent": "body", "pivot": ab_piv, "cubes": ab_cubes})

    # =========================================================================
    # 4. SIX LONG MUSCULAR FLIGHTLESS WALKING LEGS (Exact y=0.000 grounding!)
    # =========================================================================
    # Pair I (front): reaching forward to frame the head & guard the stance
    # Pair II (mid): wide braced lateral stance under the spiked saddle
    # Pair III (hind): tall, muscular high-arched katydid/cricket hind legs!
    leg_specs = [
        # (idx, hip_x, hip_y, hip_z, foot_x, foot_z, kf, ky, af, ay, rf, rt, rm, swell, spines)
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


def paint_cricket(box, face, x, y, z):
    return _PLAIN_PAINTER(box, face, x, y, z)


_PLAIN_PAINTER = make_plain_painter(PLAIN_PALETTE)


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_cricket)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w, h, l = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    print(f"Armored Ground Cricket — Stage 1 Plain 3D Shape:")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes}, Face clashes: {len(clashes)}")
    for cl in clashes[:8]:
        print("  CLASH:", cl)
    print(f"  Bounds (px): W={w:.2f} ({w*MODEL_SCALE/16:.3f}b) H={h:.2f} ({h*MODEL_SCALE/16:.3f}b) L={l:.2f} ({l*MODEL_SCALE/16:.3f}b)")
    print("  Foot min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k})


if __name__ == "__main__":
    main()
