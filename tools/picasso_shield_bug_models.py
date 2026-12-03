"""Picasso Shield Bug (Sphaerocoris annulus) — Model Builder.

Prey Insects Batch 1 (#2 of 3) — antcolonies:picasso_shield_bug (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.20 (80 model px = 1.0 real block, px = 0.0125 blocks/px).
Target drawn size:
  - Body length:   ~0.26 blocks (~21 px head to dome apex)
  - Dome width:    ~0.22 blocks (~17.5 px dome; ~0.29b across compact feet)
  - Height:        ~0.16 blocks (~12.8 px high-domed Easter-egg silhouette)

Realism-meets-Minecraft Stage 1 (Plain 3D Shape):
  - True Hemiptera Scutelleridae pebble silhouette: ONE smooth, unbroken, high-arched
    convex oval scutellum dome covering the entire abdomen (NO down-the-middle beetle split!),
    broad trapezoid pronotum collar hugging the shoulders, cute downward-tilted triangular
    head tucked flush into the front notch, glossy black corner eyes, slender elbowed antennae,
    tucked ventral sap-piercing rostrum, pale outer rim (connexivum), and 6 compact walking legs.

Run:
    python tools/picasso_shield_bug_models.py
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, paint_faces, png, face_clashes  # noqa: E402
from insect_prey_common import (  # noqa: E402
    dome_ring_z, oval_slab_y, radial_leg_3, radial_antenna_2,
    world_bounds, make_plain_painter,
)

MODEL_SCALE = 0.20  # 80 model px = 1.0 real block
TEXELS = 2.0
WORKSHOP_LOOK = "plain"

# Stage 1 Studio Clay color blocking (iconic chartreuse-green dome, lime pronotum, coral/dark legs)
PLAIN_PALETTE = {
    "scutellum":    (118, 190, 74),   # unified bright chartreuse-green jewel dome
    "pronotum":     (146, 204, 78),   # broad bright lime-yellow shoulder collar
    "seam_collar":  (42, 46, 42),     # crisp dark pronotum-scutellum groove
    "rim":          (214, 198, 122),  # pale warm cream-gold connexivum outer lip
    "belly":        (46, 52, 48),     # sleek dark slate ventral sternites
    "head":         (104, 174, 68),   # neat tucked triangular shield-bug head
    "eye":          (22, 22, 26),     # glossy jet-black corner eyes
    "rostrum":      (72, 58, 48),     # tucked piercing sap straw under chin
    "antenna":      (42, 44, 48),     # slender elbowed charcoal antennae
    "leg_coxa":     (128, 76, 54),
    "leg_femur":    (178, 104, 66),   # warm terracotta-coral legs (real contrast!)
    "leg_tibia":    (84, 58, 46),
    "leg_tarsus":   (44, 38, 36),
    "leg_joint":    (132, 82, 54),
}


def build_bones():
    bones = []

    y_belly = 2.8  # compact low pebble clearance above grass/ground

    # =========================================================================
    # 1. UNIFIED HIGH-DOMED SCUTELLUM + TRAPEZOID PRONOTUM COLLAR (NO CENTER SPLIT!)
    # =========================================================================
    body_cubes = []

    # Smooth flat-bottomed dark underside + subtle pale connexivum rim framing the pebble
    oval_slab_y(body_cubes, y_belly, y_belly + 1.42, +0.4, 7.65, 8.95, "belly", jitter=0.1)
    oval_slab_y(body_cubes, y_belly + 1.26, y_belly + 2.38, +0.4, 8.55, 9.75, "rim", jitter=0.3)

    # Broad trapezoid pronotum collar sloping smoothly up from head notch (-8.6) to shoulders (-2.0)
    dome_ring_z(body_cubes, -8.6, -7.0, y_belly + 1.85, 4.85, 3.25, "pronotum", detail=3, jitter=0.1)
    dome_ring_z(body_cubes, -7.2, -5.2, y_belly + 1.92, 6.45, 4.95, "pronotum", detail=4, jitter=0.2)
    dome_ring_z(body_cubes, -5.4, -3.4, y_belly + 1.98, 7.75, 6.35, "pronotum", detail=4, jitter=0.3)
    dome_ring_z(body_cubes, -3.6, -1.9, y_belly + 2.02, 8.50, 7.25, "pronotum", detail=4, jitter=0.4)

    # Crisp narrow recessed suture line separating pronotum from the giant unified scutellum
    dome_ring_z(body_cubes, -2.1, -1.60, y_belly + 2.15, 8.40, 7.22, "seam_collar", detail=4, jitter=0.5)

    # Giant unified hemispherical Easter-egg SCUTELLUM covering entire abdomen (-1.8 to +10.4)
    # 7 silky rounded convex tiers -> authentic polished-pebble jewel bug profile!
    dome_ring_z(body_cubes, -1.8, +0.2, y_belly + 2.04, 8.68, 7.80, "scutellum", detail=4, jitter=0.6)
    dome_ring_z(body_cubes, +0.0, +2.4, y_belly + 2.04, 8.80, 8.22, "scutellum", detail=4, jitter=0.7)
    dome_ring_z(body_cubes, +2.2, +4.4, y_belly + 2.04, 8.60, 8.05, "scutellum", detail=4, jitter=0.8)
    dome_ring_z(body_cubes, +4.2, +6.2, y_belly + 2.04, 7.95, 7.40, "scutellum", detail=4, jitter=0.9)
    dome_ring_z(body_cubes, +6.0, +7.8, y_belly + 2.04, 6.85, 6.25, "scutellum", detail=4, jitter=1.0)
    dome_ring_z(body_cubes, +7.6, +9.2, y_belly + 2.04, 5.25, 4.65, "scutellum", detail=3, jitter=1.1)
    dome_ring_z(body_cubes, +9.0, +10.4, y_belly + 2.04, 3.15, 2.85, "scutellum", detail=3, jitter=1.2)

    bones.append({"name": "body", "pivot": [0.0, y_belly + 3.2, +0.5], "cubes": body_cubes})

    # =========================================================================
    # 2. TUCKED TRIANGULAR SHIELD-BUG HEAD, GLOSSY CORNER EYES, ROSTRUM & ANTENNAE
    # =========================================================================
    head_piv = [0.0, y_belly + 3.4, -8.3]
    head_cubes = [
        # Broad base nestled cleanly inside the front pronotum notch
        rot_cube([-3.15, y_belly + 2.05, -10.35], [3.15, y_belly + 4.45, -8.05],
                 "head", rotation=[-18.0, 0.0, 0.0], pivot=head_piv),
        # Narrowed triangular snout wedge (classic Pentatomomorpha/Scutelleridae face!)
        rot_cube([-1.95, y_belly + 2.15, -11.55], [1.95, y_belly + 3.85, -9.85],
                 "head", rotation=[-22.0, 0.0, 0.0], pivot=head_piv),
        # Tucked piercing sap-drinking straw (rostrum) angled cleanly beneath the chin
        rot_cube([-0.42, y_belly + 0.55, -10.35], [0.42, y_belly + 2.25, -9.35],
                 "rostrum", rotation=[38.0, 0.0, 0.0], pivot=[0.0, y_belly + 2.1, -9.8]),
    ]
    # Glossy black bead eyes perched on the outer head corners
    for s in (-1, 1):
        head_cubes.append(cube(
            [s * 3.05 - 0.68, y_belly + 2.85, -9.75],
            [s * 3.05 + 0.68, y_belly + 4.25, -8.40],
            "eye",
        ))

    bones.append({"name": "head", "parent": "body", "pivot": head_piv, "cubes": head_cubes})

    # Delicate 2-segment elbowed Hemiptera antennae
    for side, s in (("l", 1), ("r", -1)):
        bones.extend(radial_antenna_2(
            f"antenna_{side}", s, "head",
            root_pt=[s * 1.90, y_belly + 2.60, -10.75],
            mid_pt=[s * 4.55, y_belly + 3.85, -13.65],
            tip_pt=[s * 6.40, y_belly + 2.95, -16.40],
            r1=0.34, r2=0.26, part="antenna",
        ))

    # =========================================================================
    # 3. SIX COMPACT, NEATLY TUCKED WALKING LEGS (Exact y=0.000 grounding!)
    # =========================================================================
    leg_specs = [
        # (idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rm)
        (1, 3.80, y_belly + 0.85, -4.60, 10.90, -9.80, 0.48, 3.95, 0.80, 1.35, 0.68, 0.50, 0.40),
        (2, 4.60, y_belly + 0.85, +0.20, 12.60, +0.30, 0.50, 4.15, 0.80, 1.40, 0.72, 0.52, 0.40),
        (3, 4.30, y_belly + 0.85, +4.80, 11.70, +10.40, 0.50, 4.35, 0.82, 1.45, 0.76, 0.54, 0.42),
    ]
    for side, s in (("l", 1), ("r", -1)):
        for idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rm in leg_specs:
            bones.extend(radial_leg_3(
                f"leg_{side}{idx}", s, "body",
                hip=[s * hx, hy, hz],
                foot_xz=[s * fx, fz],
                knee_frac=kf, knee_y=ky,
                ankle_frac=af, ankle_y=ay,
                r_femur=rf, r_tibia=rt, r_tarsus=rm,
            ))

    return bones


_PLAIN_PAINTER = make_plain_painter(PLAIN_PALETTE)


def paint_picasso(box, face, x, y, z):
    return _PLAIN_PAINTER(box, face, x, y, z)


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_picasso)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w, h, l = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    print(f"Picasso Shield Bug — Stage 1 Plain 3D Shape:")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes}, Face clashes: {len(clashes)}")
    for cl in clashes[:8]:
        print("  CLASH:", cl)
    print(f"  Bounds (px): W={w:.2f} ({w*MODEL_SCALE/16:.3f}b) H={h:.2f} ({h*MODEL_SCALE/16:.3f}b) L={l:.2f} ({l*MODEL_SCALE/16:.3f}b)")
    print("  Foot min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k})


if __name__ == "__main__":
    main()
