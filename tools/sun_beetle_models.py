"""African Sun Beetle (Pachnoda marginata peregrina — Flower Chafer) — Model & Flight-Wing Paint Builder.

Prey Insects Batch 1 (#3 of 3) — antcolonies:sun_beetle (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.145 (110.345 model px = 1.0 real block, px = 0.0090625 blocks/px).
Target drawn size:
  - Body length:    ~0.23 blocks (~25 px clypeus to exposed pygidium)
  - Body width:     ~0.15 blocks (~17.5 px closed shell; ~0.23b across splayed gripping legs)
  - Unfolded span:  ~0.35 blocks (~38.5 px full realistic 2-segment flying wing span!)
  - Height:         ~0.10 blocks (~11.1 px closed)

Upgraded Flight Anatomy (Stage 4 Flight Remake — user request 2026-12-03):
  - Glossy banded bronze-mahogany DORSAL ABDOMEN sculpted underneath the elytra so opening the
    shell reveals authentic segmented scarab tergites (zero hollow void!).
  - Clean shoulder-hinged paired ELYTRA (`elytron_left`, `elytron_right`) that sit 100% flush at
    rest and swing wide open & upward into a bold V during flight!
  - True 2-SEGMENT ARTICULATED FOLDING HIND WINGS (`wing_l1 -> wing_l2`, `wing_r1 -> wing_r2`):
    * At rest: outer wing blades (`wing_*2`) fold ~175° cleanly under `wing_*1` and tuck 100%
      invisibly inside the closed elytra!
    * In flight: unfold cleanly into wide, curved, alpha-cutout smoky-amber VEINED INSECT WINGS
      (render with `RenderType.entityCutoutNoCull(texture)` in Java, matching King Baboon Spider!).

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

MODEL_SCALE = 0.145  # 110.345 model px = 1.0 real block (~0.23b body — approved prey scale!)
TEXELS = 3.5         # crisp velvety golden-and-mahogany chafer pixel art + delicate wing veins!
WORKSHOP_LOOK = "rich"

PLAIN_PALETTE = {
    "pronotum_rim":   (230, 174, 54),
    "pronotum_mid":   (112, 52, 28),
    "scutellum":      (76, 36, 20),
    "elytron_rim":    (232, 176, 56),
    "elytron_mid":    (124, 58, 30),
    "dorsal_abdomen": (96, 50, 26),
    "pygidium":       (214, 152, 48),
    "belly":          (74, 38, 22),
    "head":           (86, 44, 24),
    "clypeus":        (110, 58, 30),
    "eye":            (24, 20, 18),
    "antenna":        (148, 86, 38),
    "antenna_club":   (204, 134, 48),
    "wing_inner":     (222, 198, 138),
    "wing_outer":     (228, 206, 150),
    "leg_coxa":       (84, 42, 24),
    "leg_femur":      (108, 54, 28),
    "leg_tibia":      (76, 36, 20),
    "leg_tarsus":     (52, 26, 16),
    "leg_joint":      (132, 68, 34),
}


def build_bones():
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0]}]
    y_belly = 3.0

    # =========================================================================
    # 1. BODY: CHESTNUT UNDERSIDE + GLOSSY DORSAL ABDOMEN + PRONOTUM + SCUTELLUM + PYGIDIUM
    # =========================================================================
    body_cubes = []
    # Ventral thorax & abdomen hull
    oval_slab_y(body_cubes, y_belly, y_belly + 2.35, +1.2, 6.75, 9.80, "belly", jitter=0.1)
    # Sculpted glossy segmented DORSAL ABDOMEN (hidden when elytra close, gleams when elytra open in flight!)
    oval_slab_y(body_cubes, y_belly + 2.15, y_belly + 4.35, +3.6, 6.65, 7.20, "dorsal_abdomen", jitter=0.2)
    oval_slab_y(body_cubes, y_belly + 4.15, y_belly + 5.25, +3.8, 5.45, 6.20, "dorsal_abdomen", jitter=0.35)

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
    # 2. SHOULDER-HINGED PAIRED ELYTRA (100% flush at rest, swing wide into bold V in flight!)
    # =========================================================================
    for side, s in (("left", 1), ("right", -1)):
        # True front-shoulder anatomical hinge so lifting & flaring swings the shell cleanly clear!
        epiv = [s * 2.6, y_belly + 6.95, -2.05]
        ec = []

        def _half_box(u0, u1, y0, y1, z0, z1, part):
            a, b = s * u0, s * u1
            ec.append(cube([min(a, b), y0, z0], [max(a, b), y1, z1], part))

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

    # =========================================================================
    # 3. TRUE 3-SEGMENT Z-FOLD SCARAB HIND WINGS (100% hidden inside elytra at rest!)
    # =========================================================================
    # Real Coleoptera pack a 2x-body-length hind wing under short elytra via an accordion Z-fold:
    #   - wing_*1 (inner base):  z = +0.55 -> +8.15 (7.6 px)
    #   - wing_*2 (mid panel):   folded +178 deg under wing_*1 (z = +8.00 -> -1.40, 9.4 px)
    #   - wing_*3 (outer tip):   folded -178 deg under wing_*2 (z = -1.25 -> +6.35, 7.6 px)
    # Unfolded in flight -> 24.6 px per wing (~53 px dramatic veined amber scarab wingspan)!
    for side, s in (("l", 1), ("r", -1)):
        wx0 = s * 2.10
        wy1 = y_belly + 5.70
        wz0 = +0.55
        L1, L2, L3 = 7.60, 9.40, 7.60

        # Panel 1: Inner base (z: wz0 -> wz0 + L1)
        x1_lo, x1_hi = (wx0 - 1.35, wx0 + 4.45) if s > 0 else (wx0 - 4.45, wx0 + 1.35)
        w1_blade = cube([x1_lo, wy1 - 0.06, wz0], [x1_hi, wy1 + 0.06, wz0 + L1], "wing_inner")
        w1_blade["_texels"] = 4.5
        w1_blade["_doubleSide"] = True
        w1_blade["_wing_side"] = s
        w1_blade["_wing_bounds"] = (x1_lo, x1_hi, wz0, wz0 + L1)

        # Panel 2: Mid blade (hinged at z = wz0 + L1 - 0.15, folded backward along -Z)
        z2_hi = wz0 + L1 - 0.15
        z2_lo = z2_hi - L2
        wy2 = wy1 - 0.18
        p_w2 = [round(wx0, 3), round(wy2 + 0.06, 3), round(z2_hi, 3)]
        x2_lo, x2_hi = (wx0 - 1.25, wx0 + 4.38) if s > 0 else (wx0 - 4.38, wx0 + 1.25)
        w2_blade = cube([x2_lo, wy2 - 0.06, z2_lo], [x2_hi, wy2 + 0.06, z2_hi], "wing_mid")
        w2_blade["_texels"] = 4.5
        w2_blade["_doubleSide"] = True
        w2_blade["_wing_side"] = s
        w2_blade["_wing_bounds"] = (x2_lo, x2_hi, z2_lo, z2_hi)

        # Panel 3: Tapered rounded tip blade (hinged at z = z2_lo + 0.15, Z-folded forward along +Z)
        z3_lo = z2_lo + 0.15
        z3_hi = z3_lo + L3
        wy3 = wy2 - 0.18
        p_w3 = [round(wx0, 3), round(wy3 + 0.06, 3), round(z3_lo, 3)]
        x3_lo, x3_hi = (wx0 - 0.95, wx0 + 4.30) if s > 0 else (wx0 - 4.30, wx0 + 0.95)
        w3_blade = cube([x3_lo, wy3 - 0.06, z3_lo], [x3_hi, wy3 + 0.06, z3_hi], "wing_outer")
        w3_blade["_texels"] = 4.5
        w3_blade["_doubleSide"] = True
        w3_blade["_wing_side"] = s
        w3_blade["_wing_bounds"] = (x3_lo, x3_hi, z3_lo, z3_hi)

        p_w1 = [round(wx0, 3), round(wy1, 3), round(wz0, 3)]
        bones.append({"name": f"wing_{side}_hinge", "parent": "body",                "pivot": p_w1, "cubes": []})
        bones.append({"name": f"wing_{side}1",      "parent": f"wing_{side}_hinge", "pivot": p_w1, "cubes": [w1_blade]})
        bones.append({"name": f"wing_{side}2",      "parent": f"wing_{side}1",      "pivot": p_w2, "cubes": [w2_blade]})
        bones.append({"name": f"wing_{side}3",      "parent": f"wing_{side}2",      "pivot": p_w3, "cubes": [w3_blade]})

    # =========================================================================
    # 4. SQUARED SCARAB HEAD, UPTURNED CLYPEUS SHOVEL-LIP & FAN-CLUB ANTENNAE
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
    # 5. SIX STURDY GRIPPING SCARAB LEGS (Broad front protibiae, exact y=0.000!)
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
# RICH PIXEL-ART PAINT (Pachnoda marginata + Curved Veined Alpha-Cutout Wings!)
# =============================================================================
_PLAIN_PAINTER = make_plain_painter(PLAIN_PALETTE)
_FACE_BIAS = {"up": 1.08, "down": 0.76, "north": 0.99, "south": 0.92, "east": 0.96, "west": 0.96}

C_GOLD_BRIGHT = (248, 200, 56)
C_GOLD_WARM   = (226, 162, 42)
C_AMBER_DEEP  = (188, 118, 34)
C_MAHOGANY    = (114, 46, 22)
C_CINNAMON    = (148, 66, 32)
C_ESPRESSO    = (54, 24, 14)
C_BRONZE      = (96, 48, 24)
C_COPPER      = (146, 78, 36)

# Translucent smoky-amber insect wing palette (alpha cutout silhouette!)
C_WING_SPAR   = (72, 38, 16)     # bold dark chitin leading-edge costal spar & main veins
C_WING_VEIN   = (124, 82, 38)    # crisp branching chestnut venation
C_WING_MEMB   = (240, 218, 152)  # sunlit honey-gold gossamer membrane
C_WING_SMOKE  = (204, 168, 102)  # warm amber-smoky scarab outer wing tint


def _paint_insect_wing(box, face, x, y, z, seg_idx):
    """Paints a continuous 3-segment Z-fold curved veined beetle hind wing with crisp alpha-cutout edges (RGBA)!
    seg_idx: 0 = inner base (wing_*1), 1 = mid panel (wing_*2), 2 = rounded tip (wing_*3)."""
    s = box.get("_wing_side", 1)
    x0, x1, z0, z1 = box["_wing_bounds"]
    # Local span coordinate u_loc in [0, 1] along each panel from root/hinge -> outer edge:
    #   seg 0 (wing_*1): z0 -> z1; seg 1 (wing_*2, folded back): z1 -> z0; seg 2 (wing_*3, Z-folded forward): z0 -> z1!
    if seg_idx == 1:
        u_loc = max(0.0, min(1.0, (z1 - z) / max(0.01, z1 - z0)))
    else:
        u_loc = max(0.0, min(1.0, (z - z0) / max(0.01, z1 - z0)))

    # Global unified span coordinate u_all in [0, 1] across the entire 24.6 px wing!
    u_starts = (0.0, 7.60 / 24.60, 17.00 / 24.60)
    u_lens   = (7.60 / 24.60, 9.40 / 24.60, 7.60 / 24.60)
    u_all = u_starts[seg_idx] + u_loc * u_lens[seg_idx]

    # Normalized chord coordinate v_chord: 0 at LEADING EDGE (outer +s*X), 1 at TRAILING EDGE!
    if s > 0:
        v_chord = max(0.0, min(1.0, (x1 - x) / max(0.01, x1 - x0)))
    else:
        v_chord = max(0.0, min(1.0, (x - x0) / max(0.01, x1 - x0)))

    # Hide thin side faces cleanly except the crisp dark leading-edge costal spar!
    if face in ("north", "south", "east", "west"):
        lead_face = "east" if s > 0 else "west"
        if face == lead_face and u_all < 0.88:
            return C_WING_SPAR + (255,)
        return (0, 0, 0, 0)

    # Smooth continuous aerodynamic scarab wing silhouette across all 3 Z-fold panels!
    lead_min = 0.04 + 0.14 * max(0.0, 1.0 - u_all * 3.0) ** 2 + 0.24 * max(0.0, (u_all - 0.62) / 0.38) ** 2.2
    trail_max = 0.62 + 0.34 * math.sin(min(1.0, u_all * 1.12) * math.pi * 0.72) - 0.42 * max(0.0, (u_all - 0.65) / 0.35) ** 1.6
    # Graceful rounded apical wingtip cap
    if u_all > 0.84:
        dtip = math.hypot((u_all - 0.83) / 0.17, (v_chord - 0.36) / 0.26)
        if dtip > 1.0:
            return (0, 0, 0, 0)
    if v_chord < lead_min or v_chord > trail_max:
        return (0, 0, 0, 0)

    # Bold dark chitin leading-edge costal spar tapering gently toward the wingtip!
    spar_w = 0.13 * (1.0 - 0.45 * u_all)
    if v_chord < lead_min + spar_w:
        return C_WING_SPAR + (255,)

    # Characteristic scarab pterostigma / dark costal folding node near mid-wing (u_all ~ 0.52-0.64)!
    if 0.50 < u_all < 0.64 and v_chord < lead_min + 0.28:
        return mix(C_WING_SPAR, C_AMBER_DEEP, 0.30) + (255,)

    # Radiating longitudinal & fan beetle wing venation (continuous across all 3 panels!)
    vein = False
    for slope, off in ((0.18, 0.18), (0.38, 0.22), (0.62, 0.28)):
        lv = off + slope * min(u_all, 0.68) + (0.06 * (u_all - 0.68) if u_all > 0.68 else 0.0)
        if abs(v_chord - lv) < 0.036 and u_all < 0.92:
            vein = True
    # Transverse folding crease veins at u_all ~ 0.31 and u_all ~ 0.68
    for crease_u in (0.31, 0.68):
        if abs(u_all - crease_u) < 0.022 and v_chord < trail_max - 0.08:
            vein = True
    if vein:
        return C_WING_VEIN + (255,)

    # Sunlit golden-amber gossamer membrane with subtle smoky gradient toward outer tip!
    tint = smooth(u_all * 0.85 + v_chord * 0.25)
    col = mix(C_WING_MEMB, C_WING_SMOKE, tint * 0.68)
    if trail_max - v_chord < 0.055:
        col = mix(col, C_WING_VEIN, 0.45)
    return clamp_rgb(col) + (255,)


def paint_sun_beetle_rich(box, face, x, y, z):
    part = box.get("_part", "")
    if part == "wing_inner":
        return _paint_insect_wing(box, face, x, y, z, seg_idx=0)
    if part == "wing_mid":
        return _paint_insect_wing(box, face, x, y, z, seg_idx=1)
    if part == "wing_outer":
        return _paint_insect_wing(box, face, x, y, z, seg_idx=2)

    fb = _FACE_BIAS.get(face, 1.0)
    gx, gy, gz = int(math.floor(x * 3.0)), int(math.floor(y * 3.0)), int(math.floor(z * 3.0))
    n_fine = hash3(gx, gy, gz)
    ax = abs(x)

    if part == "eye":
        if face in ("north", "east", "west", "up") and y > 6.65 and z < -9.55:
            return (244, 240, 228)
        return clamp_rgb(shade((20, 18, 18), fb))

    # Glossy banded bronze-mahogany dorsal abdomen revealed when elytra swing open in flight!
    if part == "dorsal_abdomen":
        seg = (z + 2.5) % 2.15
        if seg < 0.35:
            col = C_ESPRESSO  # crisp tergite segment groove!
        elif seg < 0.82:
            col = mix(C_BRONZE, C_AMBER_DEEP, 0.45)  # warm golden-bronze segment highlight
        else:
            col = mix(C_MAHOGANY, C_BRONZE, 0.55)
        if ax < 1.8 and face == "up":
            col = mix(col, C_COPPER, 0.32)  # glossy dorsal sheen along back!
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part in ("pronotum_rim", "pronotum_mid"):
        t_z = max(0.0, min(1.0, (z + 8.5) / 6.2))
        heart_half_w = 2.55 + 3.05 * t_z
        in_heart = (z > -8.25 and z < -2.45 and ax < heart_half_w)
        if ax < 0.85 and z < -7.55:
            in_heart = False
        if in_heart:
            edge_d = min(heart_half_w - ax, z + 8.25, -2.45 - z)
            if edge_d < 0.45:
                col = C_ESPRESSO
            else:
                sheen = smooth(1.0 - math.hypot(x / 3.4, (z + 5.2) / 2.6))
                col = mix(C_MAHOGANY, C_CINNAMON, 0.25 + 0.55 * sheen)
        else:
            col = mix(C_GOLD_WARM, C_GOLD_BRIGHT, smooth((y - 5.2) / 4.2))
            if math.hypot(ax - 6.35, z + 3.85) < 0.52:
                col = C_ESPRESSO
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "scutellum":
        sheen = smooth(1.0 - math.hypot(x / 1.4, (z - 0.1) / 2.2))
        col = mix(C_ESPRESSO, C_MAHOGANY, 0.35 + 0.50 * sheen)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part in ("elytron_rim", "elytron_mid"):
        # Smooth underside lining when viewed from underneath open elytra in flight!
        if face == "down":
            return clamp_rgb(shade(mix(C_ESPRESSO, C_MAHOGANY, 0.45), fb))
        side_lim = 6.35 - 0.55 * math.exp(-((z - 3.0) / 2.4) ** 2) - 0.45 * max(0.0, z - 4.5)
        rear_lim = 6.65 - 0.32 * (ax / 5.5) ** 2
        in_saddle = (-1.75 < z < rear_lim) and (ax < side_lim) and (y > 8.15 or (ax < 5.75 and y > 7.15))
        if ax < 0.34:
            col = C_ESPRESSO
        elif in_saddle:
            edge_d = min(side_lim - ax, rear_lim - z, z + 1.65)
            if edge_d < 0.48:
                col = C_ESPRESSO
            else:
                sheen = smooth(1.0 - math.hypot((ax - 2.6) / 3.2, (z - 2.6) / 3.8))
                col = mix(C_MAHOGANY, C_CINNAMON, 0.20 + 0.58 * sheen)
                if int(math.floor(ax * 1.45)) % 2 == 0 and abs((ax * 1.45) % 1.0 - 0.5) < 0.14:
                    col = mix(col, C_ESPRESSO, 0.22)
        else:
            col = mix(C_GOLD_WARM, C_GOLD_BRIGHT, smooth((y - 6.6) / 3.6))
            d_rear_dot = math.hypot((ax - 3.35) / 1.15, (z - 8.35) / 1.05)
            if d_rear_dot < 0.95:
                col = C_ESPRESSO if d_rear_dot > 0.45 else C_MAHOGANY
            elif math.hypot((ax - 7.15) / 0.85, (z + 0.55) / 0.85) < 0.85:
                col = C_ESPRESSO
            elif y < 7.25:
                col = mix(col, C_AMBER_DEEP, 0.48)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "pygidium":
        col = mix(C_GOLD_WARM, C_GOLD_BRIGHT, smooth((y - 4.8) / 3.0))
        if math.hypot((ax - 1.55) / 0.85, (y - 6.35) / 0.85) < 0.92 and z > 11.4:
            col = C_MAHOGANY
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "head":
        col = mix(C_ESPRESSO, C_MAHOGANY, 0.55)
        if face == "up" and ax < 1.15 and z < -9.5:
            col = mix(col, C_GOLD_WARM, 0.52)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "clypeus":
        col = mix(C_MAHOGANY, C_AMBER_DEEP, 0.52 if z < -11.45 else 0.18)
        return clamp_rgb(shade(col, fb * (0.96 + 0.08 * n_fine)))

    if part == "antenna_club":
        return clamp_rgb(shade(mix(C_AMBER_DEEP, C_GOLD_BRIGHT, 0.65), fb))
    if part == "antenna":
        return clamp_rgb(shade(C_COPPER, fb))

    if part in ("leg_femur", "leg_joint"):
        col = mix(C_BRONZE, C_COPPER, 0.35 + 0.30 * (1.0 if face == "up" else 0.0))
        return clamp_rgb(shade(col, fb * (0.95 + 0.10 * n_fine)))
    if part in ("leg_tibia", "leg_coxa"):
        return clamp_rgb(shade(mix(C_ESPRESSO, C_BRONZE, 0.52), fb * (0.95 + 0.10 * n_fine)))
    if part == "leg_tarsus":
        return clamp_rgb(shade(C_ESPRESSO, fb))
    if part == "belly":
        return clamp_rgb(shade(mix(C_ESPRESSO, C_BRONZE, 0.42 + 0.15 * n_fine), fb))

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
    print(f"African Sun Beetle — Flight-Wing Remake ({WORKSHOP_LOOK}, {tw}x{th} RGBA tex):")
    print(f"  Bones: {len(bones)}, Boxes: {total_boxes}, Face clashes: {len(clashes)}")
    for cl in clashes[:8]:
        print("  CLASH:", cl)
    print(f"  Bounds (px): W={w:.2f} ({w*MODEL_SCALE/16:.3f}b) H={h:.2f} ({h*MODEL_SCALE/16:.3f}b) L={l:.2f} ({l*MODEL_SCALE/16:.3f}b)")
    print("  Foot min-Y:", {k: v for k, v in bmin.items() if "tarsus" in k})


if __name__ == "__main__":
    main()
