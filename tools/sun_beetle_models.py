"""African Sun Beetle (Pachnoda marginata peregrina — Flower Chafer) — Model & Paint Builder.

Prey Insects Batch 1 (#3 of 3) — antcolonies:sun_beetle (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.22 (72.73 model px = 1.0 real block, px = 0.01375 blocks/px).
Target drawn size:
  - Body length:   ~0.34 blocks (~25 px clypeus to exposed pygidium)
  - Body width:    ~0.24 blocks (~17.5 px elytra; ~0.35b across splayed gripping legs)
  - Height:        ~0.15 blocks (~11.1 px sleek, gently vaulted flower-chafer profile)

Stage 2/3 (Sculptural Detail + Rich Pixel-Art Paint):
  - Sculpted detail: 3-plate Cetoniid anatomy (shovel-lip clypeus + fan-club scarab antennae,
    trapezoid pronotum, triangular center scutellum, center-split elytra w/ Cetoniid lateral
    flight notches & tucked translucent buzz-wings, exposed golden pygidium, toothed fore-tibiae).
  - Rich pixel art (TEXELS = 3.5, world_coords=True):
    * Radiant marigold-golden outer border framing pronotum & elytra
    * Velvety deep mahogany-chestnut dorsal heart & twin elytra saddle with soft velvet sheen
      and subtle longitudinal chafer striae
    * Two signature dark espresso terminal spots floating inside the golden rear elytra band
      (exact real-life Pachnoda marginata peregrina hallmark!)
    * Exposed golden pygidium with paired chestnut dimples & glossy bronze-chestnut legs!

Run:
    python tools/sun_beetle_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import cube, rot_cube, mix, shade, hash3, smooth, paint_faces, png, face_clashes  # noqa: E402
from insect_prey_common import (  # noqa: E402
    dome_ring_z, oval_slab_y, radial_leg_3, radial_antenna_2,
    world_bounds, make_plain_painter, clamp_rgb,
)

MODEL_SCALE = 0.145  # 110.345 model px = 1.0 real block (~0.23b body — approved flower-chafer prey scale!)
TEXELS = 3.5        # crisp velvety golden-and-mahogany chafer pixel art!
WORKSHOP_LOOK = "rich"  # "rich" = Stage 3 pixel-art paint; "plain" = Stage 1 studio clay

PLAIN_PALETTE = {
    "pronotum_rim":  (230, 174, 54),
    "pronotum_mid":  (112, 52, 28),
    "scutellum":     (76, 36, 20),
    "elytron_rim":   (232, 176, 56),
    "elytron_mid":   (124, 58, 30),
    "pygidium":      (214, 152, 48),
    "belly":         (74, 38, 22),
    "head":          (86, 44, 24),
    "clypeus":       (110, 58, 30),
    "eye":           (24, 20, 18),
    "antenna":       (148, 86, 38),
    "antenna_club":  (204, 134, 48),
    "wing":          (208, 194, 166),
    "leg_coxa":      (84, 42, 24),
    "leg_femur":     (108, 54, 28),
    "leg_tibia":     (76, 36, 20),
    "leg_tarsus":    (52, 26, 16),
    "leg_joint":     (132, 68, 34),
}


def build_bones():
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0]}]
    y_belly = 3.0

    # =========================================================================
    # 1. BODY: CHESTNUT UNDERSIDE + TRAPEZOID PRONOTUM + TRIANGULAR SCUTELLUM + PYGIDIUM
    # =========================================================================
    body_cubes = []
    oval_slab_y(body_cubes, y_belly, y_belly + 2.35, +1.2, 6.75, 9.80, "belly", jitter=0.1)
    oval_slab_y(body_cubes, y_belly + 2.10, y_belly + 4.10, +3.6, 6.95, 7.60, "belly", jitter=0.2)

    # Broad tapering TRAPEZOIDAL PRONOTUM (-9.1 front collar -> -2.2 broad shoulders)
    dome_ring_z(body_cubes, -9.1, -7.2, y_belly + 1.85, 4.35, 3.10, "pronotum_rim", detail=3, jitter=0.1)
    dome_ring_z(body_cubes, -7.4, -4.8, y_belly + 1.95, 6.15, 4.35, "pronotum_rim", detail=3, jitter=0.2)
    dome_ring_z(body_cubes, -5.0, -2.2, y_belly + 2.00, 7.75, 5.15, "pronotum_rim", detail=4, jitter=0.3)
    dome_ring_z(body_cubes, -7.8, -2.5, y_belly + 2.45, 4.85, 4.90, "pronotum_mid", detail=3, jitter=0.4)

    # Signature Cetoniinae TRIANGULAR SCUTELLUM WEDGE pointing straight back between the elytra!
    body_cubes.append(cube([-2.15, y_belly + 5.75, -2.35], [2.15, y_belly + 7.22, -0.35], "scutellum"))
    body_cubes.append(cube([-1.45, y_belly + 5.85, -0.45], [1.45, y_belly + 7.26, +1.25], "scutellum"))
    body_cubes.append(cube([-0.72, y_belly + 5.95, +1.15], [0.72, y_belly + 7.24, +2.65], "scutellum"))

    # Exposed blunt golden PYGIDIUM (abdomen tip peeking past the rear edge of the elytra!)
    dome_ring_z(body_cubes, +9.8, +12.1, y_belly + 1.45, 4.35, 3.35, "pygidium", detail=3, jitter=0.6)
    dome_ring_z(body_cubes, +11.8, +13.1, y_belly + 1.55, 2.75, 2.35, "pygidium", detail=3, jitter=0.7)

    bones.append({"name": "body", "parent": "root", "pivot": [0.0, y_belly + 3.2, +0.8], "cubes": body_cubes})

    # =========================================================================
    # 2. PAIRED SPLIT ELYTRA WING COVERS (Distinct center seam + Cetoniid side notch!)
    # =========================================================================
    for side, s in (("left", 1), ("right", -1)):
        epiv = [s * 2.4, y_belly + 6.4, -2.0]
        ec = []

        def _half_box(u0, u1, y0, y1, z0, z1, part):
            a, b = s * u0, s * u1
            ec.append(cube([min(a, b), y0, z0], [max(a, b), y1, z1], part))

        # Gently vaulted Cetoniid cross-section (sleek rounded shoulder -> curved back -> crisp seam!)
        _half_box(1.95, 8.35, y_belly + 3.45, y_belly + 5.75, -2.15, +1.82, "elytron_rim")
        _half_box(2.15, 7.65, y_belly + 5.45, y_belly + 6.95, -2.02, +1.88, "elytron_rim")
        _half_box(2.35, 6.25, y_belly + 6.75, y_belly + 7.52, -1.85, +1.92, "elytron_mid")

        _half_box(0.14, 8.55, y_belly + 3.95, y_belly + 5.85, +1.65, +7.65, "elytron_rim")
        _half_box(0.18, 7.80, y_belly + 5.55, y_belly + 7.05, +1.76, +7.48, "elytron_mid")
        _half_box(0.22, 6.35, y_belly + 6.85, y_belly + 7.72, +1.92, +7.25, "elytron_mid")
        _half_box(0.27, 4.25, y_belly + 7.55, y_belly + 8.08, +2.15, +6.90, "elytron_mid")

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
        rot_cube([-2.45, y_belly + 2.15, -10.85], [2.45, y_belly + 4.45, -8.55],
                 "head", rotation=[-8.0, 0.0, 0.0], pivot=head_piv),
        rot_cube([-1.95, y_belly + 2.05, -12.05], [1.95, y_belly + 3.35, -10.55],
                 "clypeus", rotation=[-18.0, 0.0, 0.0], pivot=head_piv),
    ]
    for s in (-1, 1):
        head_cubes.append(cube(
            [s * 2.40 - 0.56, y_belly + 2.85, -10.15],
            [s * 2.40 + 0.56, y_belly + 4.10, -8.95],
            "eye",
        ))
    bones.append({"name": "head", "parent": "body", "pivot": head_piv, "cubes": head_cubes})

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


# =============================================================================
# STAGE 3: RICH PIXEL-ART PAINT (Pachnoda marginata peregrina Flower Chafer!)
# =============================================================================
_PLAIN_PAINTER = make_plain_painter(PLAIN_PALETTE)
_FACE_BIAS = {"up": 1.08, "down": 0.76, "north": 0.99, "south": 0.92, "east": 0.96, "west": 0.96}

C_GOLD_BRIGHT = (248, 200, 56)   # radiant sunlit marigold margin
C_GOLD_WARM   = (226, 162, 42)   # rich honey-amber yellow
C_AMBER_DEEP  = (188, 118, 34)   # golden bevel transition
C_MAHOGANY    = (114, 46, 22)    # velvety burnt-chestnut dorsal patch
C_CINNAMON    = (148, 66, 32)    # warm sunlit velvet sheen on mahogany
C_ESPRESSO    = (54, 24, 14)     # deep dark chocolate spots & suture seam
C_BRONZE      = (96, 48, 24)     # metallic-chestnut scarab legs & belly
C_COPPER      = (146, 78, 36)    # sunlit leg highlights


def paint_sun_beetle_rich(box, face, x, y, z):
    part = box.get("_part", "")
    fb = _FACE_BIAS.get(face, 1.0)
    gx, gy, gz = int(math.floor(x * 3.0)), int(math.floor(y * 3.0)), int(math.floor(z * 3.0))
    n_fine = hash3(gx, gy, gz)
    ax = abs(x)

    # --- Glossy Black Compound Eyes with White Catchlight ---
    if part == "eye":
        if face in ("north", "east", "west", "up") and y > 6.65 and z < -9.55:
            return (244, 240, 228)
        return clamp_rgb(shade((20, 18, 18), fb))

    # --- Pronotum Shield: Bright Golden Border Framing Velvety Mahogany Trapezoid Heart ---
    if part in ("pronotum_rim", "pronotum_mid"):
        # Compute smooth organic trapezoid heart boundary in world (x, z)
        # Front at z = -8.3 (narrower), rear at z = -2.3 (broader)
        t_z = max(0.0, min(1.0, (z + 8.5) / 6.2))
        heart_half_w = 2.55 + 3.05 * t_z
        in_heart = (z > -8.25 and z < -2.45 and ax < heart_half_w)
        # Subtle curved notch at center-front of the mahogany heart
        if ax < 0.85 and z < -7.55:
            in_heart = False

        if in_heart:
            # Velvety mahogany with soft warm sunlit sheen in center & crisp dark edge
            edge_d = min(heart_half_w - ax, z + 8.25, -2.45 - z)
            if edge_d < 0.45:
                col = C_ESPRESSO
            else:
                sheen = smooth(1.0 - math.hypot(x / 3.4, (z + 5.2) / 2.6))
                col = mix(C_MAHOGANY, C_CINNAMON, 0.25 + 0.55 * sheen)
        else:
            # Radiant golden-marigold collar margin!
            col = mix(C_GOLD_WARM, C_GOLD_BRIGHT, smooth((y - 5.2) / 4.2))
            # Tiny classic Pachnoda dark shoulder dimple on the golden side margin
            if math.hypot(ax - 6.35, z + 3.85) < 0.52:
                col = C_ESPRESSO

        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    # --- Signature Center Triangular Scutellum ---
    if part == "scutellum":
        # Glossy espresso-mahogany triangle with warm cinnamon center sheen
        sheen = smooth(1.0 - math.hypot(x / 1.4, (z - 0.1) / 2.2))
        col = mix(C_ESPRESSO, C_MAHOGANY, 0.35 + 0.50 * sheen)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    # --- Paired Split Elytra: Golden Outer Frame + Velvety Mahogany Saddle + 2 Rear Terminal Dots! ---
    if part in ("elytron_rim", "elytron_mid"):
        # Smooth organic flower-chafer mahogany wing saddle in world (x, z)
        # Curves gracefully around the golden outer border (ax > 6.35) and opens cleanly into
        # the broad golden rear terminal zone past z ~ +6.6!
        # Slight scalloped waist indent along mid-side like real Pachnoda marginata peregrina!
        side_lim = 6.35 - 0.55 * math.exp(-((z - 3.0) / 2.4) ** 2) - 0.45 * max(0.0, z - 4.5)
        rear_lim = 6.65 - 0.32 * (ax / 5.5) ** 2
        in_saddle = (-1.75 < z < rear_lim) and (ax < side_lim) and (y > 8.15 or (ax < 5.75 and y > 7.15))

        if ax < 0.34:
            # Crisp dark central dorsal wing suture line!
            col = C_ESPRESSO
        elif in_saddle:
            edge_d = min(side_lim - ax, rear_lim - z, z + 1.65)
            if edge_d < 0.48:
                col = C_ESPRESSO  # sharp crisp velvety outline where brown meets gold!
            else:
                # Silky warm cinnamon-mahogany velvet with fine longitudinal chafer striae!
                sheen = smooth(1.0 - math.hypot((ax - 2.6) / 3.2, (z - 2.6) / 3.8))
                col = mix(C_MAHOGANY, C_CINNAMON, 0.20 + 0.58 * sheen)
                # Fine subtle longitudinal striae lines along elytra
                if int(math.floor(ax * 1.45)) % 2 == 0 and abs((ax * 1.45) % 1.0 - 0.5) < 0.14:
                    col = mix(col, C_ESPRESSO, 0.22)
        else:
            # Radiant marigold-golden border & broad rear terminal zone!
            col = mix(C_GOLD_WARM, C_GOLD_BRIGHT, smooth((y - 6.6) / 3.6))
            # THE SIGNATURE Pachnoda marginata peregrina REAR TERMINAL DOTS (1 per elytron!)
            d_rear_dot = math.hypot((ax - 3.35) / 1.15, (z - 8.35) / 1.05)
            if d_rear_dot < 0.95:
                col = C_ESPRESSO if d_rear_dot > 0.45 else C_MAHOGANY
            # Cute subtle dark humeral shoulder spot on front-outer golden corner
            elif math.hypot((ax - 7.15) / 0.85, (z + 0.55) / 0.85) < 0.85:
                col = C_ESPRESSO
            # Subtle warm amber lower skirt rim
            elif y < 7.25:
                col = mix(col, C_AMBER_DEEP, 0.48)

        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    # --- Exposed Golden Pygidium with Two Cute Chestnut Dimples ---
    if part == "pygidium":
        col = mix(C_GOLD_WARM, C_GOLD_BRIGHT, smooth((y - 4.8) / 3.0))
        if math.hypot((ax - 1.55) / 0.85, (y - 6.35) / 0.85) < 0.92 and z > 11.4:
            col = C_MAHOGANY
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    # --- Squared Scarab Head & Shovel-Lip Clypeus ---
    if part == "head":
        col = mix(C_ESPRESSO, C_MAHOGANY, 0.55)
        if face == "up" and ax < 1.15 and z < -9.5:
            col = mix(col, C_GOLD_WARM, 0.52)  # classic pale golden crown streak on Pachnoda head!
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "clypeus":
        col = mix(C_MAHOGANY, C_AMBER_DEEP, 0.52 if z < -11.45 else 0.18)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "antenna_club":
        col = mix(C_AMBER_DEEP, C_GOLD_BRIGHT, 0.65)
        return clamp_rgb(shade(col, fb))
    if part == "antenna":
        return clamp_rgb(shade(C_COPPER, fb))

    if part == "wing":
        # Smoky golden-amber veined buzz wings
        vein = abs(math.sin(z * 1.8 + ax * 1.4)) < 0.16
        col = (142, 118, 86) if vein else (214, 198, 166)
        return clamp_rgb(shade(col, fb))

    # --- Metallic Chestnut-Bronze Scarab Legs & Belly ---
    if part in ("leg_femur", "leg_joint"):
        col = mix(C_BRONZE, C_COPPER, 0.35 + 0.30 * (1.0 if face == "up" else 0.0))
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))
    if part in ("leg_tibia", "leg_coxa"):
        col = mix(C_ESPRESSO, C_BRONZE, 0.52)
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))
    if part == "leg_tarsus":
        return clamp_rgb(shade(C_ESPRESSO, fb))
    if part == "belly":
        col = mix(C_ESPRESSO, C_BRONZE, 0.42 + 0.15 * n_fine)
        return clamp_rgb(shade(col, fb))

    base = PLAIN_PALETTE.get(part, C_MAHOGANY)
    return clamp_rgb(shade(base, fb))


def paint_sun_beetle(box, face, x, y, z):
    if WORKSHOP_LOOK == "plain":
        return _PLAIN_PAINTER(box, face, x, y, z)
    return paint_sun_beetle_rich(box, face, x, y, z)


def workshop_look():
    bones = build_bones()
    bones, rows, tw, th = paint_faces(bones, TEXELS, paint_sun_beetle, world_coords=True)
    return bones, png(rows), tw, th


def main():
    bones = build_bones()
    clashes = face_clashes(bones)
    mn, mx, bmin = world_bounds(bones)
    total_boxes = sum(len(b.get("cubes", [])) for b in bones)
    w, h, l = mx[0] - mn[0], mx[1] - mn[1], mx[2] - mn[2]
    _, rows, tw, th = paint_faces(bones, TEXELS, paint_sun_beetle, world_coords=True)
    print(f"African Sun Beetle — Stage 2/3 ({WORKSHOP_LOOK}, {tw}x{th} tex):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes}, Face clashes: {len(clashes)}")
    for cl in clashes[:8]:
        print("  CLASH:", cl)
    print(f"  Bounds (px): W={w:.2f} ({w*MODEL_SCALE/16:.3f}b) H={h:.2f} ({h*MODEL_SCALE/16:.3f}b) L={l:.2f} ({l*MODEL_SCALE/16:.3f}b)")
    print("  Foot min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k})


if __name__ == "__main__":
    main()
