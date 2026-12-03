"""African Sun Beetle (Pachnoda marginata peregrina — Flower Chafer) — Model Builder.

Prey Insects Batch 1 (#3 of 3) — antcolonies:sun_beetle (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.22 (72.73 model px = 1.0 real block, px = 0.01375 blocks/px).
Target drawn size:
  - Body length:   ~0.34 blocks (~24.8 px clypeus to exposed pygidium)
  - Body width:    ~0.24 blocks (~17.5 px elytra; ~0.37b across splayed gripping legs)
  - Height:        ~0.15 blocks (~11.0 px sleek, slightly flattened flower-chafer profile)

Realism-meets-Minecraft Stage 1 (Plain 3D Shape):
  - Classic 3-plate Cetoniinae scarab anatomy (completely distinct from the Picasso Bug!):
    1. Squared cowl head with upturned scarab shovel-lip (clypeus), glossy black side eyes,
       and adorable fan-tipped lamellate clubbed scarab antennae.
    2. Broad tapering trapezoidal pronotum shield (golden-amber trim + velvety mahogany center).
    3. Distinct triangular SCUTELLUM wedge nestled right between paired, center-split ELYTRA
       wing covers (`elytron_left`/`elytron_right`) with Cetoniid lateral side notches +
       tucked translucent flight wings (`wing_left`/`wing_right`) ready for buzz-flight clips!
    4. Blunt exposed PYGIDIUM (abdomen tip) peeking neatly past the back of the elytra.
    5. 6 sturdy scarab legs with broader digging front protibiae, grounded strictly at y=0.000.

Run:
    python tools/sun_beetle_models.py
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

MODEL_SCALE = 0.22  # 72.73 model px = 1.0 real block
TEXELS = 2.0
WORKSHOP_LOOK = "plain"

# Stage 1 Studio Clay color blocking (iconic golden-yellow border + velvety mahogany-chestnut heart!)
PLAIN_PALETTE = {
    "pronotum_rim":  (230, 174, 54),   # sunlit golden-yellow outer margin
    "pronotum_mid":  (112, 52, 28),    # velvety mahogany-brown dorsal heart
    "scutellum":     (76, 36, 20),     # signature center triangular wedge
    "elytron_rim":   (232, 176, 56),   # bright golden chafer wing border
    "elytron_mid":   (124, 58, 30),    # rich burnt-chestnut elytron center
    "pygidium":      (214, 152, 48),   # exposed blunt golden abdomen tip
    "belly":         (74, 38, 22),     # glossy chestnut-bronze underside
    "head":          (86, 44, 24),     # squared dark mahogany scarab head
    "clypeus":       (110, 58, 30),    # upturned scarab shovel-lip
    "eye":           (24, 20, 18),     # glossy black side compound eyes
    "antenna":       (148, 86, 38),
    "antenna_club":  (204, 134, 48),   # cute fan-tipped scarab antenna clubs!
    "wing":          (208, 194, 166),  # smoky tucked buzz-wings
    "leg_coxa":      (84, 42, 24),
    "leg_femur":     (108, 54, 28),    # chestnut-bronze gripping legs
    "leg_tibia":     (76, 36, 20),     # darker armored/toothed tibiae
    "leg_tarsus":    (52, 26, 16),
    "leg_joint":     (132, 68, 34),
}


def build_bones():
    bones = []

    y_belly = 3.0  # sleek low-slung scarab stance

    # =========================================================================
    # 1. BODY: CHESTNUT UNDERSIDE + TRAPEZOID PRONOTUM + TRIANGULAR SCUTELLUM + PYGIDIUM
    # =========================================================================
    body_cubes = []

    # Sleek oval ventral thorax & abdomen hull (Z from -8.8 to +11.6)
    oval_slab_y(body_cubes, y_belly, y_belly + 2.35, +1.2, 6.75, 9.80, "belly", jitter=0.1)
    # Slightly raised mid-abdomen core under the paired elytra
    oval_slab_y(body_cubes, y_belly + 2.10, y_belly + 4.10, +3.6, 6.95, 7.60, "belly", jitter=0.2)

    # Broad tapering TRAPEZOIDAL PRONOTUM (-9.2 front neck collar -> -2.2 broad shoulders)
    # Slopes gently forward like a real Cetoniid flower chafer!
    dome_ring_z(body_cubes, -9.1, -7.2, y_belly + 1.85, 4.35, 3.10, "pronotum_rim", detail=3, jitter=0.1)
    dome_ring_z(body_cubes, -7.4, -4.8, y_belly + 1.95, 6.15, 4.35, "pronotum_rim", detail=3, jitter=0.2)
    dome_ring_z(body_cubes, -5.0, -2.2, y_belly + 2.00, 7.75, 5.15, "pronotum_rim", detail=4, jitter=0.3)
    # Raised mahogany central heart inlay on pronotum (clean step, zero clash!)
    dome_ring_z(body_cubes, -7.8, -2.5, y_belly + 2.45, 4.85, 4.90, "pronotum_mid", detail=3, jitter=0.4)

    # Signature Cetoniinae TRIANGULAR SCUTELLUM WEDGE pointing straight back between the elytra!
    body_cubes.append(cube([-2.15, y_belly + 5.75, -2.35], [2.15, y_belly + 7.22, -0.35], "scutellum"))
    body_cubes.append(cube([-1.45, y_belly + 5.85, -0.45], [1.45, y_belly + 7.26, +1.25], "scutellum"))
    body_cubes.append(cube([-0.72, y_belly + 5.95, +1.15], [0.72, y_belly + 7.24, +2.65], "scutellum"))

    # Exposed blunt golden PYGIDIUM (abdomen tip peeking past the rear edge of the elytra!)
    dome_ring_z(body_cubes, +9.8, +12.1, y_belly + 1.45, 4.35, 3.35, "pygidium", detail=3, jitter=0.6)
    dome_ring_z(body_cubes, +11.8, +13.1, y_belly + 1.55, 2.75, 2.35, "pygidium", detail=3, jitter=0.7)

    bones.append({"name": "body", "pivot": [0.0, y_belly + 3.2, +0.8], "cubes": body_cubes})

    # =========================================================================
    # 2. PAIRED SPLIT ELYTRA WING COVERS (Distinct center seam + Cetoniid side notch!)
    # =========================================================================
    # Each elytron is its own child bone so it can subtly flex/vibrate during takeoff & buzz!
    for side, s in (("left", 1), ("right", -1)):
        epiv = [s * 2.4, y_belly + 6.4, -2.0]
        ec = []

        def _half_box(u0, u1, y0, y1, z0, z1, part):
            a, b = s * u0, s * u1
            ec.append(cube([min(a, b), y0, z0], [max(a, b), y1, z1], part))

        # Crisp center seam: inner margin sits at ~0.14 px with tiny per-tier offsets (zero Z-fighting!)
        # Gently vaulted Cetoniid cross-section (sleek rounded shoulder -> curved back -> crisp seam!)
        # Shoulder lobe flanking the triangular scutellum (-2.1 to +1.8)
        _half_box(1.95, 8.35, y_belly + 3.45, y_belly + 5.75, -2.15, +1.82, "elytron_rim")
        _half_box(2.15, 7.65, y_belly + 5.45, y_belly + 6.95, -2.02, +1.88, "elytron_rim")
        _half_box(2.35, 6.25, y_belly + 6.75, y_belly + 7.52, -1.85, +1.92, "elytron_mid")

        # Main broad streamlined flower-chafer wing deck (+1.6 to +7.6) — smoothly arched carapace!
        # Subtle Cetoniid lateral cutaway notch on lower-outer skirt (y_belly + 3.95 instead of 2.8)
        _half_box(0.14, 8.55, y_belly + 3.95, y_belly + 5.85, +1.65, +7.65, "elytron_rim")
        _half_box(0.18, 7.80, y_belly + 5.55, y_belly + 7.05, +1.76, +7.48, "elytron_mid")
        _half_box(0.22, 6.35, y_belly + 6.85, y_belly + 7.72, +1.92, +7.25, "elytron_mid")
        _half_box(0.27, 4.25, y_belly + 7.55, y_belly + 8.08, +2.15, +6.90, "elytron_mid")

        # Tapered rounded rear elytron skirt (+7.4 to +10.8 — exposes golden pygidium behind it!)
        _half_box(0.16, 7.35, y_belly + 3.45, y_belly + 5.55, +7.45, +9.65, "elytron_rim")
        _half_box(0.20, 6.15, y_belly + 5.25, y_belly + 6.65, +7.55, +9.55, "elytron_rim")
        _half_box(0.25, 4.85, y_belly + 3.35, y_belly + 5.45, +9.45, +10.90, "elytron_rim")

        bones.append({"name": f"elytron_{side}", "parent": "body", "pivot": epiv, "cubes": ec})

    # Tucked membranous buzz-wings (hidden cleanly inside elytra at rest, unfold laterally for flight!)
    for side, s in (("left", 1), ("right", -1)):
        wpiv = [s * 3.8, y_belly + 5.2, -0.5]
        a, b = s * 1.4, s * 6.4
        wc = [cube([min(a, b), y_belly + 4.85, -0.4], [max(a, b), y_belly + 5.15, +7.8], "wing")]
        bones.append({"name": f"wing_{side}", "parent": "body", "pivot": wpiv, "cubes": wc})

    # =========================================================================
    # 3. SQUARED SCARAB HEAD, UPTURNED CLYPEUS SHOVEL-LIP & FAN-CLUB ANTENNAE
    # =========================================================================
    head_piv = [0.0, y_belly + 3.4, -8.8]
    head_cubes = [
        # Sleek tucked squared cowl head base
        rot_cube([-2.45, y_belly + 2.15, -10.85], [2.45, y_belly + 4.45, -8.55],
                 "head", rotation=[-8.0, 0.0, 0.0], pivot=head_piv),
        # Classic upturned Cetoniid shovel-lip clypeus (great for nosing into fallen figs!)
        rot_cube([-1.95, y_belly + 2.05, -12.05], [1.95, y_belly + 3.35, -10.55],
                 "clypeus", rotation=[-18.0, 0.0, 0.0], pivot=head_piv),
    ]
    # Side compound eyes framed by the pronotum front corners
    for s in (-1, 1):
        head_cubes.append(cube(
            [s * 2.40 - 0.56, y_belly + 2.85, -10.15],
            [s * 2.40 + 0.56, y_belly + 4.10, -8.95],
            "eye",
        ))
    bones.append({"name": "head", "parent": "body", "pivot": head_piv, "cubes": head_cubes})

    # Cute fan-tipped scarab club antennae!
    for side, s in (("l", 1), ("r", -1)):
        bones.extend(radial_antenna_2(
            f"antenna_{side}", s, "head",
            root_pt=[s * 2.00, y_belly + 2.85, -10.65],
            mid_pt=[s * 4.10, y_belly + 3.45, -11.95],
            tip_pt=[s * 5.45, y_belly + 3.80, -13.05],
            r1=0.32, r2=0.26, part="antenna", club_tip=True,
        ))

    # =========================================================================
    # 4. SIX STURDY GRIPPING SCARAB LEGS (Broad front protibiae, exact y=0.000!)
    # =========================================================================
    leg_specs = [
        # (idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rm, t_broad, spines)
        (1, 3.65, y_belly + 1.05, -5.80, 10.60, -11.40, 0.45, 4.35, 0.78, 1.45, 0.84, 0.66, 0.46, 1.45, 2),
        (2, 4.75, y_belly + 1.05, -0.40, 12.60,  +0.20, 0.46, 4.65, 0.78, 1.55, 0.88, 0.64, 0.46, 1.15, 1),
        (3, 4.45, y_belly + 1.05, +4.80, 11.80, +11.80, 0.48, 4.95, 0.80, 1.65, 0.96, 0.68, 0.48, 1.15, 1),
    ]
    for side, s in (("l", 1), ("r", -1)):
        for idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rm, tb, sp in leg_specs:
            bones.extend(radial_leg_3(
                f"leg_{side}{idx}", s, "body",
                hip=[s * hx, hy, hz],
                foot_xz=[s * fx, fz],
                knee_frac=kf, knee_y=ky,
                ankle_frac=af, ankle_y=ay,
                r_femur=rf, r_tibia=rt, r_tarsus=rm,
                tibia_broad=tb, tibia_spines=sp,
            ))

    return bones


_PLAIN_PAINTER = make_plain_painter(PLAIN_PALETTE)


def paint_sun_beetle(box, face, x, y, z):
    return _PLAIN_PAINTER(box, face, x, y, z)


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_sun_beetle)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w, h, l = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    print(f"African Sun Beetle — Stage 1 Plain 3D Shape:")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes}, Face clashes: {len(clashes)}")
    for cl in clashes[:8]:
        print("  CLASH:", cl)
    print(f"  Bounds (px): W={w:.2f} ({w*MODEL_SCALE/16:.3f}b) H={h:.2f} ({h*MODEL_SCALE/16:.3f}b) L={l:.2f} ({l*MODEL_SCALE/16:.3f}b)")
    print("  Foot min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k})


if __name__ == "__main__":
    main()
