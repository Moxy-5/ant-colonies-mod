"""Savanna Rhinoceros Beetle (Oryctes boas) — Stage 2 Plain 3D Shape & Variant Builder.

Prey Insects Batch 2 (#4 of 4) — antcolonies:rhinoceros_beetle (savanna, 'six_legged' family).
Scale: MODEL_SCALE = 0.160 (100.0 model px = 1.0 real block, 1 px = 0.0100 blocks).
Target drawn size (1.0x adult):
  - Male total length:   ~0.40 blocks (~40.0 px sweeping horn tip to rear elytron)
  - Body length:         ~0.34 blocks (~34.0 px brow to rear elytron — Female total length)
  - Shell dome width:    ~0.204 blocks (~20.4 px); Stance width: ~0.320 blocks (~32.0 px)
  - Elytra dome height:  ~0.205 blocks (~20.5 px); Male horn tip: ~0.248 blocks (~24.8 px)
  - Unfolded flight span:~0.64 blocks (~64 px honey-parchment hindwings under open dome-V elytra)

Shared-rig variants:
  - form="male"   : towering curved cephalic horn + inner basal spur + concave peaked pronotum ridge
  - form="female" : smooth rounded armored pronotum dome + stubby brow tubercle (zero tall horn)

Run:
    python tools/rhinoceros_beetle_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube as _mp_rot_cube, mix, shade, hash3, paint_faces, png, face_clashes,
    euler, rot, turn_y, turn_z, mat_mul,
)
from insect_prey_common import (  # noqa: E402
    box_along_x, dome_ring_z, oval_slab_y, world_bounds, clamp_rgb,
)

MODEL_SCALE = 0.160  # 100.0 model px = 1.0 real block (1 px = 0.0100 b -> ~0.40b Male!)
TEXELS = 3.0         # crisp Stage 2 plain color-blocked atlas (upgraded to 4.0 in Stage 4)
WORKSHOP_LOOK = "plain"

PLAIN_PALETTE = {
    "elytron_top":    (142, 46, 28),    # glossy burnished mahogany crown
    "elytron_side":   (112, 34, 22),    # deeper oxblood-chestnut flank
    "elytron_seam":   (32, 16, 14),     # dark recessed midline suture
    "scutellum":      (52, 26, 22),     # dark triangular scutellum wedge
    "dorsal_abdomen": (58, 30, 22),     # sculpted ribbed dorsal abdomen (under elytra)
    "belly":          (42, 24, 20),     # dark armored sternum & underside
    "setae_fringe":   (186, 144, 76),   # signature golden-straw ventral setae skirt
    "pronotum":       (54, 34, 30),     # dark roasted espresso-plum pronotum armor
    "pronotum_crest": (72, 46, 40),     # raised peaked thoracic ridge / scoop rim
    "head":           (46, 28, 26),     # dark armored head capsule
    "horn":           (60, 36, 32),     # sweeping curved cephalic horn
    "horn_tip":       (78, 48, 40),     # beveled hooked horn tip & basal spur
    "eye":            (18, 16, 18),     # glossy black eye block
    "eye_glint":      (248, 248, 252),  # crisp 1-px white specular catchlight
    "antenna":        (74, 42, 32),     # segmented dark antennae
    "antenna_club":   (174, 90, 44),    # warm terracotta-amber lamellate club tips
    "wing_spar":      (108, 72, 38),    # dark umber leading-edge costal spar
    "wing_base":      (218, 194, 134),  # warm honey-parchment inner fan membrane
    "wing_mid":       (228, 206, 152),  # sunlit parchment mid wing
    "wing_tip":       (206, 180, 124),  # tapered almond-leaf outer tip
    "leg_coxa":       (50, 30, 26),     # dark espresso hip socket
    "leg_femur":      (62, 36, 30),     # muscular armored thigh
    "leg_joint":      (108, 56, 38),    # warm mahogany-umber knee & ankle joint band
    "leg_tibia":      (52, 30, 26),     # heavy fossorial digging shin
    "leg_spur":       (82, 46, 34),     # outer tibial digging tooth
    "leg_tarsus":     (42, 24, 22),     # flared 3-pronged gripping foot
}


def rot_cube(lo, hi, rot_deg, piv, part):
    return _mp_rot_cube(lo, hi, part, rotation=rot_deg, pivot=piv)


def _seg_yz(y0, z0, y1, z1, half_w, thick, part, pad=0.35):
    """Creates a cleanly oriented rectangular segment connecting (y0, z0) -> (y1, z1) in the YZ plane.
    In model_parts.euler([ax, 0, 0]): local +Y -> (0, cos ax, -sin ax), so ax = atan2(-dz, dy).
    Guarantees zero stair-stepping along curved horns & crests!
    """
    dy = y1 - y0
    dz = z1 - z0
    length = math.hypot(dy, dz) + pad
    cy = 0.5 * (y0 + y1)
    cz = 0.5 * (z0 + z1)
    ang_x = math.degrees(math.atan2(-dz, dy))
    lo = [-half_w, cy - 0.5 * length, cz - 0.5 * thick]
    hi = [ half_w, cy + 0.5 * length, cz + 0.5 * thick]
    return rot_cube(lo, hi, [round(ang_x, 2), 0.0, 0.0], [0.0, round(cy, 3), round(cz, 3)], part)


def _scarab_leg_3(
    prefix, s, parent, hip, foot_xz,
    knee_frac, knee_y, ankle_frac, ankle_y,
    r_femur, r_tibia, r_tarsus,
    tibia_spurs=2,
):
    """Heavy armored fossorial scarab leg in a radial vertical plane, grounded to exact y = 0.000."""
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    r3 = R
    pad_ry = r_tarsus * 0.72
    tip_ext = r_tarsus * 0.88

    # Solve exact foot center y3 so the lowest corner of the distal claw lands on exact y = 0.000
    y3 = pad_ry * 0.85
    for _ in range(6):
        a3 = math.degrees(math.atan2(y3 - y2, r3 - r2))
        rad = math.radians(a3)
        L3_cur = math.hypot(r3 - r2, y3 - y2)
        low_y = y2 + (L3_cur + tip_ext) * math.sin(rad) - pad_ry * math.cos(rad)
        y3 -= low_y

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

    # --- Femur ---
    rf = r_femur
    fem_cubes = [
        box_along_x(s, ux0 - rf * 0.45, ux0 + rf * 0.75,
                    hy - rf * 0.85, hy + rf * 0.85, hz - rf * 0.88, hz + rf * 0.88, "leg_coxa"),
        box_along_x(s, ux0 + rf * 0.42, ux0 + L1 * 0.86,
                    hy - rf * 0.96, hy + rf * 1.04, hz - rf * 0.94, hz + rf * 0.94, "leg_femur"),
        box_along_x(s, ux0 + L1 * 0.76, ux0 + L1 + rf * 0.46,
                    hy - rf * 0.82, hy + rf * 0.90, hz - rf * 0.84, hz + rf * 0.84, "leg_joint"),
    ]

    # --- Tibia ---
    rt = r_tibia
    ux1 = ux0 + L1
    tib_cubes = [
        box_along_x(s, ux1 + rt * 0.08, ux1 + L2 * 0.90,
                    hy - rt * 0.94, hy + rt * 1.00, hz - rt * 0.92, hz + rt * 0.92, "leg_tibia"),
        box_along_x(s, ux1 + L2 * 0.74, ux1 + L2 + rt * 0.34,
                    hy - rt * 0.78, hy + rt * 0.84, hz - rt * 0.80, hz + rt * 0.80, "leg_joint"),
    ]
    for i in range(tibia_spurs):
        frac = 0.36 + i * 0.30
        sp_u = ux1 + L2 * frac
        tib_cubes.append(box_along_x(
            s, sp_u - rt * 0.32, sp_u + rt * 0.34,
            hy + rt * 0.72, hy + rt * 1.48,
            hz - rt * 0.44, hz + rt * 0.44, "leg_spur",
        ))

    # --- Tarsus (wide 3-prong gripping foot, 0 clashes, exact y = 0.000) ---
    rta = r_tarsus
    ux2 = ux1 + L2
    tar_cubes = [
        box_along_x(s, ux2 + rta * 0.06, ux2 + L3 * 0.82,
                    hy - rta * 0.56, hy + rta * 0.70, hz - rta * 0.72, hz + rta * 0.72, "leg_tarsus"),
        box_along_x(s, ux2 + L3 * 0.54, ux2 + L3 + tip_ext,
                    hy - pad_ry, hy + rta * 0.46, hz - rta * 0.54, hz + rta * 0.54, "leg_tarsus"),
        box_along_x(s, ux2 + L3 * 0.58, ux2 + L3 + rta * 0.52,
                    hy - pad_ry * 0.88, hy + rta * 0.34, hz - rta * 1.40, hz - rta * 0.58, "leg_spur"),
        box_along_x(s, ux2 + L3 * 0.58, ux2 + L3 + rta * 0.52,
                    hy - pad_ry * 0.88, hy + rta * 0.34, hz + rta * 0.58, hz + rta * 1.40, "leg_spur"),
    ]

    return [
        {"name": f"{prefix}_femur",  "parent": parent,            "pivot": p_femur,  "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia",  "parent": f"{prefix}_femur", "pivot": p_tibia,  "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia", "pivot": p_tarsus, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def build_bones(form="male"):
    """Build the 35-bone Rhinoceros Beetle rig (form='male' or 'female')."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0]}]

    # =========================================================================
    # 1. BODY: STERNUM, RIBBED DORSAL ABDOMEN, SCUTELLUM & ROUNDED GOLDEN SETAE SKIRT
    # =========================================================================
    body_cubes = []

    # Heavy dark armored ventral sternum & belly (y = 7.2 .. 11.4)
    oval_slab_y(body_cubes, 7.2, 11.2, +6.4, 8.2, 11.2, "belly", jitter=0.1)
    body_cubes.append(cube([-6.4, 7.5, -6.0], [6.4, 11.8, +0.4], "belly"))

    # Sculpted glossy ribbed DORSAL ABDOMEN (hidden inside closed elytra, gleams in flight!)
    oval_slab_y(body_cubes, 11.0, 14.2, +7.6, 7.2, 9.2, "dorsal_abdomen", jitter=0.2)
    oval_slab_y(body_cubes, 13.9, 16.4, +7.2, 5.4, 7.6, "dorsal_abdomen", jitter=0.35)
    # Rounded rear pygidium hull closing the rear underside cleanly under the curved elytra!
    dome_ring_z(body_cubes, +14.8, +18.4, 7.8, 6.2, 5.4, "belly", detail=3, jitter=0.45)

    # Signature triangular SCUTELLUM wedged flush at top front seam between elytra
    body_cubes.append(cube([-2.7, 17.5, -1.9], [2.7, 19.30, +0.2], "scutellum"))
    body_cubes.append(cube([-1.7, 17.6, +0.1], [1.7, 19.35, +1.9], "scutellum"))
    body_cubes.append(cube([-0.8, 17.7, +1.8], [0.8, 19.25, +3.2], "scutellum"))

    # SIGNATURE GOLDEN-STRAW VENTRAL SETAE FRINGE SKIRT (wrapping flanks, chest & rounded rump!)
    for s in (1, -1):
        # Mid-rear flank fringe tucked snugly beneath mahogany elytra rim
        body_cubes.append(rot_cube(
            [min(s * 7.6, s * 9.45), 6.2, +0.6],
            [max(s * 7.6, s * 9.45), 10.6, +15.2],
            [0.0, 0.0, s * 14.0], [s * 8.6, 10.2, +7.9], "setae_fringe",
        ))
        # Front-waist flank fringe under pronotum-elytra junction
        body_cubes.append(rot_cube(
            [min(s * 6.4, s * 8.25), 6.4, -6.2],
            [max(s * 6.4, s * 8.25), 10.2, +1.0],
            [0.0, s * -10.0, s * 16.0], [s * 7.5, 9.8, -2.6], "setae_fringe",
        ))
        # Angled rear-quarter rump fringe wrapping smoothly around back corners (Back view!)
        body_cubes.append(rot_cube(
            [min(s * 4.4, s * 8.2), 6.3, +14.6],
            [max(s * 4.4, s * 8.2), 10.2, +17.8],
            [14.0, s * 28.0, s * 12.0], [s * 6.4, 9.8, +16.2], "setae_fringe",
        ))
    # Rounded rear-center rump golden fringe (no hollow dark slot above it!)
    body_cubes.append(rot_cube(
        [-5.2, 6.2, +16.6], [5.2, 10.4, +18.7],
        [18.0, 0.0, 0.0], [0.0, 9.8, +17.6], "setae_fringe",
    ))
    # Front chest / sternum golden fringe (visible in Front view!)
    body_cubes.append(rot_cube(
        [-4.8, 6.4, -8.8], [4.8, 9.6, -6.0],
        [-16.0, 0.0, 0.0], [0.0, 9.2, -7.4], "setae_fringe",
    ))

    bones.append({"name": "body", "parent": "root", "pivot": [0.0, 10.2, +2.0], "cubes": body_cubes})

    # =========================================================================
    # 2. PAIRED VAULTED MAHOGANY ELYTRA (outer-shoulder hinge for high arched dome-V canopy!)
    # =========================================================================
    for side, s in (("l", 1), ("r", -1)):
        # Outer-front shoulder hinge so lifting & flaring arches both convex shells HIGH & WIDE
        # above the broad hindwings (matching the Take Off & Flying thumbnails with zero clipping!)
        epiv = [round(s * 4.4, 3), 18.2, -1.3]
        ec = []

        def _ecube(u0, u1, y0, y1, z0, z1, rot_deg, piv_xyz, part):
            a, b = s * u0, s * u1
            ec.append(rot_cube(
                [min(a, b), y0, z0], [max(a, b), y1, z1],
                rot_deg, [s * piv_xyz[0], piv_xyz[1], piv_xyz[2]], part,
            ))

        # Zone A: Front shoulder arch (z = -1.7 .. +3.2), +8° X slopes front (-Z) cleanly down toward pronotum!
        _ecube(1.85, 6.75, 17.55, 20.45, -1.65, +3.10,
               [+8.0, 0.0, s * 15.0], (4.2, 20.2, +2.8), "elytron_top")
        _ecube(5.65, 9.25, 14.20, 18.40, -1.70, +3.15,
               [+5.0, s * -6.0, s * 40.0], (7.5, 18.0, +2.8), "elytron_top")
        _ecube(8.10, 10.05, 10.25, 15.05, -1.60, +3.20,
               [0.0, s * -8.0, s * 10.0], (9.1, 12.6, +0.8), "elytron_side")

        # Zone B: High Mid-Dome (z = +2.6 .. +11.6) — broad glossy mahogany vault!
        _ecube(0.45, 5.45, 18.25, 20.80, +2.55, +11.65,
               [0.0, 0.0, s * 13.0], (2.8, 19.6, +7.1), "elytron_top")
        _ecube(4.70, 8.95, 15.20, 19.25, +2.65, +11.55,
               [0.0, 0.0, s * 39.0], (6.9, 17.3, +7.1), "elytron_top")
        _ecube(7.90, 10.25, 10.05, 15.95, +2.75, +11.45,
               [0.0, 0.0, s * 11.0], (9.1, 13.0, +7.1), "elytron_side")
        # Flush dark recessed center suture strip (crisp black line, zero fin!)
        _ecube(0.08, 0.65, 18.10, 20.30, +2.00, +11.75,
               [0.0, 0.0, 0.0], (0.36, 19.2, +6.9), "elytron_seam")

        # Zone C: Rear Dorsal Slope (z = +11.2 .. +16.8) — -19° X pivoted at front-top hinge curves flush DOWN!
        _ecube(0.45, 5.05, 18.10, 20.70, +11.15, +16.85,
               [-19.0, 0.0, s * 13.0], (2.7, 20.6, +11.3), "elytron_top")
        _ecube(4.30, 8.45, 15.10, 19.05, +11.25, +16.75,
               [-17.0, s * 9.0, s * 38.0], (6.4, 18.8, +11.4), "elytron_top")
        _ecube(7.25, 9.65, 10.15, 15.25, +11.35, +16.45,
               [-10.0, s * 14.0, s * 11.0], (8.5, 14.8, +11.5), "elytron_side")
        _ecube(0.08, 0.62, 18.00, 20.22, +11.25, +16.70,
               [-19.0, 0.0, 0.0], (0.35, 20.1, +11.3), "elytron_seam")

        # Zone D: Tucked Rounded Rear Rump Cap (z = +15.9 .. +20.2) — -54° X pivoted at Zone C rear-top edge!
        _ecube(0.40, 4.55, 16.05, 18.75, +16.15, +21.15,
               [-54.0, s * 6.0, s * 11.0], (2.4, 18.6, +16.3), "elytron_top")
        _ecube(3.65, 7.65, 13.80, 17.20, +15.85, +20.55,
               [-48.0, s * 22.0, s * 26.0], (5.6, 17.0, +16.0), "elytron_side")
        _ecube(0.08, 0.58, 16.00, 18.30, +16.25, +20.95,
               [-54.0, 0.0, 0.0], (0.33, 18.2, +16.3), "elytron_seam")

        bones.append({"name": f"elytron_{side}", "parent": "body", "pivot": epiv, "cubes": ec})

    # =========================================================================
    # 3. BROAD LEAF-FAN RHINOCEROS BEETLE HINDWINGS (2-bone marginal-joint origami pleat!)
    # =========================================================================
    # Built in full lush open shape (~66 px / 0.66b span x ~12.8 px broad curved chord, matching
    # the inspiration sheet's Take Off & Flying silhouettes!) with a dark costal leading spar and
    # tapered almond-leaf outer blade. Grounded poses fold & accordion-pleat via bone scale + rot
    # 100% invisibly inside the closed elytra; takeoff opens elytra FIRST, then unfurls wings in
    # open air for ZERO clipping on every single frame!
    for side, s in (("l", 1), ("r", -1)):
        wx0 = round(s * 5.0, 3)
        wy0 = 15.2
        wz0 = +0.6

        # Inner broad fan segment (x = 5.0 -> 19.2, chord swells up to 12.6 px wide!)
        wi_cubes = [
            # Strong dark-umber leading-edge costal spar (sweeping gently slightly back as it goes out)
            rot_cube(
                [min(s * 4.6, s * 19.4), wy0 - 0.22, wz0 - 1.75],
                [max(s * 4.6, s * 19.4), wy0 + 0.22, wz0 - 0.55],
                [0.0, s * -4.0, 0.0], [s * 12.0, wy0, wz0 - 1.15], "wing_spar",
            ),
            # Inner root membrane (tapered near thorax so it never clips pronotum/legs)
            box_along_x(s, 5.2, 11.4, wy0 - 0.12, wy0 + 0.12, wz0 - 0.90, wz0 + 8.60, "wing_base"),
            # Full broad central fan membrane (12.4 px wide chord, stepped slightly in Y -> 0 clashes!)
            box_along_x(s, 9.8, 19.3, wy0 - 0.16, wy0 + 0.08, wz0 - 1.10, wz0 + 11.30, "wing_mid"),
            # Rounded broad anal trailing lobe (gives lush curved beetle-wing belly!)
            rot_cube(
                [min(s * 11.0, s * 18.4), wy0 - 0.20, wz0 + 7.20],
                [max(s * 11.0, s * 18.4), wy0 + 0.04, wz0 + 12.20],
                [0.0, s * 14.0, 0.0], [s * 14.7, wy0 - 0.08, wz0 + 9.70], "wing_base",
            ),
        ]

        # Outer curved almond-leaf blade pivoted at real scarab marginal hinge (x = 19.1)
        wo_piv = [round(s * 19.1, 3), wy0, round(wz0 - 0.6, 3)]
        wo_cubes = [
            # Outer leading costal spar sweeping softly backward toward the pointed tip
            rot_cube(
                [min(s * 18.9, s * 32.6), wy0 - 0.18, wz0 - 1.15],
                [max(s * 18.9, s * 32.6), wy0 + 0.18, wz0 - 0.15],
                [0.0, s * -13.0, 0.0], [s * 25.7, wy0, wz0 - 0.65], "wing_spar",
            ),
            # Mid-outer broad membrane panel
            rot_cube(
                [min(s * 18.8, s * 27.6), wy0 - 0.14, wz0 - 0.60],
                [max(s * 18.8, s * 27.6), wy0 + 0.10, wz0 + 9.60],
                [0.0, s * -6.0, 0.0], [s * 23.2, wy0 - 0.02, wz0 + 4.50], "wing_mid",
            ),
            # Swept tapered outer almond tip panel
            rot_cube(
                [min(s * 25.4, s * 31.8), wy0 - 0.18, wz0 + 0.80],
                [max(s * 25.4, s * 31.8), wy0 + 0.06, wz0 + 7.40],
                [0.0, s * -14.0, 0.0], [s * 28.6, wy0 - 0.06, wz0 + 4.10], "wing_tip",
            ),
            # Crisp curved almond-leaf apex point (x -> 33.6, span = 67.2 px = 0.67b!)
            rot_cube(
                [min(s * 29.8, s * 33.8), wy0 - 0.22, wz0 + 1.40],
                [max(s * 29.8, s * 33.8), wy0 + 0.02, wz0 + 5.20],
                [0.0, s * -20.0, 0.0], [s * 31.8, wy0 - 0.10, wz0 + 3.30], "wing_tip",
            ),
        ]

        bones.append({"name": f"wing_{side}_inner", "parent": "body",           "pivot": [wx0, wy0, wz0], "cubes": wi_cubes})
        bones.append({"name": f"wing_{side}_outer", "parent": f"wing_{side}_inner", "pivot": wo_piv,    "cubes": wo_cubes})

    # =========================================================================
    # 4. ARTICULATED ARMORED PRONOTUM (Male: Forward-Leaning Peaked Crest + Concave Scoop!)
    # =========================================================================
    pro_cubes = []
    # Broad armored thoracic base & collar
    pro_cubes.append(cube([-8.7, 9.4, -5.6], [8.7, 15.4, -1.5], "pronotum"))
    pro_cubes.append(cube([-7.4, 9.6, -8.8], [7.4, 14.0, -5.4], "pronotum"))
    pro_cubes.append(cube([-5.6, 9.4, -10.2], [5.6, 13.0, -8.4], "pronotum"))

    # Sloping faceted armored cheeks flaring outward (Hero 3/4 & Front views!)
    for s in (1, -1):
        pro_cubes.append(rot_cube(
            [min(s * 5.2, s * 9.1), 10.2, -8.8],
            [max(s * 5.2, s * 9.1), 16.0, -1.7],
            [0.0, s * -16.0, s * 22.0], [s * 7.2, 13.1, -5.2], "pronotum",
        ))

    if form == "male":
        # Rear dorsal arch sloping UP forward (-14° X leans top forward!) to the thoracic peak!
        pro_cubes.append(rot_cube(
            [-6.6, 14.8, -6.2], [6.6, 19.6, -1.6],
            [-14.0, 0.0, 0.0], [0.0, 17.2, -3.9], "pronotum",
        ))
        # Iconic forward-peaked thoracic prow/crest rising to y = 21.5 at z = -6.5 (Side view match!)
        pro_cubes.append(rot_cube(
            [-4.6, 17.2, -7.8], [4.6, 21.2, -3.2],
            [-22.0, 0.0, 0.0], [0.0, 19.2, -5.5], "pronotum_crest",
        ))
        # Sharp beveled crown prow tip
        pro_cubes.append(rot_cube(
            [-3.0, 19.4, -8.5], [3.0, 21.6, -5.4],
            [-28.0, 0.0, 0.0], [0.0, 20.5, -6.9], "pronotum_crest",
        ))
        # Flanking buttress shoulders carving the concave scoop behind the horn
        for s in (1, -1):
            pro_cubes.append(rot_cube(
                [min(s * 3.2, s * 6.8), 13.6, -9.2],
                [max(s * 3.2, s * 6.8), 19.0, -4.4],
                [-20.0, s * -18.0, s * 20.0], [s * 5.0, 16.3, -6.8], "pronotum_crest",
            ))
        # Smooth concave scoop basin dropping down behind the head horn
        pro_cubes.append(rot_cube(
            [-3.8, 12.6, -10.0], [3.8, 15.4, -6.6],
            [-38.0, 0.0, 0.0], [0.0, 14.0, -8.3], "pronotum",
        ))
    else:
        # FEMALE SIGNATURE: Smooth, rounded, dome-armored pronotum (flush smooth dorsal curve!)
        pro_cubes.append(rot_cube(
            [-6.8, 14.6, -6.6], [6.8, 18.8, -1.6],
            [-8.0, 0.0, 0.0], [0.0, 16.7, -4.1], "pronotum",
        ))
        pro_cubes.append(rot_cube(
            [-5.2, 13.4, -9.2], [5.2, 16.8, -5.6],
            [-22.0, 0.0, 0.0], [0.0, 15.1, -7.4], "pronotum_crest",
        ))
        pro_cubes.append(rot_cube(
            [-4.2, 16.6, -7.0], [4.2, 19.2, -2.0],
            [-10.0, 0.0, 0.0], [0.0, 17.9, -4.5], "pronotum_crest",
        ))

    bones.append({"name": "pronotum", "parent": "body", "pivot": [0.0, 12.4, -2.0], "cubes": pro_cubes})

    # =========================================================================
    # 5. ARMORED HEAD, RECESSED EYES, CLUBBED ANTENNAE & SLEEK CURVED HORN
    # =========================================================================
    head_cubes = [
        cube([-4.3, 8.0, -13.6], [4.3, 12.8, -8.8], "head"),
        rot_cube([-3.3, 7.8, -15.0], [3.3, 11.2, -12.6], [-12.0, 0.0, 0.0], [0.0, 9.5, -13.8], "head"),
        cube([-2.4, 7.3, -14.4], [2.4, 8.6, -11.4], "belly"),
    ]
    for s in (1, -1):
        head_cubes.append(cube([min(s * 3.4, s * 4.75), 10.8, -12.8], [max(s * 3.4, s * 4.75), 12.1, -10.2], "pronotum"))
        head_cubes.append(cube([min(s * 3.9, s * 4.72), 9.2, -12.4], [max(s * 3.9, s * 4.72), 10.85, -10.8], "eye"))
        head_cubes.append(cube([min(s * 4.62, s * 4.82), 10.05, -12.15], [max(s * 4.62, s * 4.82), 10.70, -11.45], "eye_glint"))

    bones.append({"name": "head", "parent": "pronotum", "pivot": [0.0, 10.4, -9.2], "cubes": head_cubes})

    # 2-Bone Segmented Clubbed Scarab Antennae (tight connected 3-seg dark stalk -> warm amber club!)
    for side, s in (("l", 1), ("r", -1)):
        ap1 = [round(s * 3.5, 3), 8.6, -12.4]
        a1_cubes = [
            rot_cube(
                [min(s * 3.2, s * 5.6), 7.9, -13.1],
                [max(s * 3.2, s * 5.6), 9.0, -11.9],
                [0.0, s * 22.0, s * -18.0], [s * 4.4, 8.45, -12.5], "antenna",
            ),
            rot_cube(
                [min(s * 4.9, s * 7.1), 7.1, -13.6],
                [max(s * 4.9, s * 7.1), 8.2, -12.4],
                [0.0, s * 28.0, s * -24.0], [s * 6.0, 7.65, -13.0], "antenna",
            ),
        ]
        ap2 = [round(s * 6.5, 3), 7.3, -13.1]
        a2_cubes = [
            rot_cube(
                [min(s * 6.1, s * 8.1), 5.9, -14.3],
                [max(s * 6.1, s * 8.1), 7.7, -12.6],
                [-10.0, s * 20.0, s * -28.0], [s * 7.1, 6.8, -13.45], "antenna_club",
            ),
        ]
        bones.append({"name": f"antenna_{side}1", "parent": "head", "pivot": ap1, "cubes": a1_cubes})
        bones.append({"name": f"antenna_{side}2", "parent": f"antenna_{side}1", "pivot": ap2, "cubes": a2_cubes})

    # DEDICATED HORN BONE — built with exact tangent-aligned curve segments (_seg_yz)!
    # Zero stair-stepping: sweeps smoothly forward-up then curves gracefully backward into hooked tip (Detail #1!)
    horn_cubes = []
    if form == "male":
        # Main sweeping cephalic horn spline: (y, z) waypoints from snout base to hooked apex tip!
        spine = [
            (10.8, -12.4),  # armored base root on head
            (12.2, -15.4),  # forward thrust
            (14.5, -17.8),  # sweeping upward curve
            (17.8, -19.2),  # steep rising blade
            (21.4, -19.6),  # towering upper shaft
            (24.2, -18.7),  # iconic backward-curved rhinoceros hook tip!
        ]
        widths = [1.85, 1.55, 1.32, 1.12, 0.88]
        thicks = [3.10, 2.70, 2.35, 1.95, 1.45]
        parts  = ["horn", "horn", "horn", "horn_tip", "horn_tip"]
        for i in range(len(spine) - 1):
            y0, z0 = spine[i]
            y1, z1 = spine[i + 1]
            horn_cubes.append(_seg_yz(y0, z0, y1, z1, widths[i], thicks[i], parts[i], pad=0.75))

        # Sharp beveled apex hook fin at very tip (Detail #1!)
        horn_cubes.append(_seg_yz(23.8, -19.1, 25.0, -17.6, 0.68, 1.05, "horn_tip", pad=0.35))

        # Secondary INNER BASAL HORN SPUR rising cleanly behind the sweeping horn curve (Detail #1!)
        horn_cubes.append(_seg_yz(12.2, -14.0, 15.2, -13.6, 1.02, 1.65, "horn", pad=0.55))
        horn_cubes.append(_seg_yz(14.9, -13.7, 17.3, -12.6, 0.72, 1.25, "horn_tip", pad=0.45))
    else:
        # Hornless Female: stout little Oryctes boas brow tubercle
        horn_cubes.append(_seg_yz(11.0, -12.4, 13.6, -13.8, 1.25, 2.05, "horn", pad=0.40))

    bones.append({"name": "horn", "parent": "head", "pivot": [0.0, 11.2, -12.2], "cubes": horn_cubes})

    # =========================================================================
    # 6. SIX HEAVY ARMORED FOSSORIAL LEGS (low, wide, planted tank stance — exact y = 0.000!)
    # =========================================================================
    leg_specs = [
        # (idx, hip_x, hip_y, hip_z, foot_x, foot_z, k_frac, k_y, a_frac, a_y, rf, rt, rta, spurs)
        (1, 5.6, 8.4, -5.8, 13.4, -12.6, 0.48, 9.0, 0.84, 1.45, 1.38, 1.15, 0.84, 2),
        (2, 6.8, 8.4, +1.8, 15.8,  +2.4, 0.50, 9.2, 0.84, 1.45, 1.42, 1.15, 0.84, 2),
        (3, 6.4, 8.4, +9.4, 15.0, +17.6, 0.52, 9.2, 0.85, 1.45, 1.48, 1.20, 0.88, 2),
    ]
    for side, s in (("l", 1), ("r", -1)):
        for idx, hx, hy, hz, fx, fz, kf, ky, af, ay, rf, rt, rta, sp in leg_specs:
            bones.extend(_scarab_leg_3(
                f"leg_{side}{idx}", s, "body",
                (s * hx, hy, hz), (s * fx, fz),
                kf, ky, af, ay,
                rf, rt, rta, tibia_spurs=sp,
            ))

    return bones


def paint_plain(box, face, x, y, z):
    """Crisp Stage 2 color-blocked shading with subtle facet border trim."""
    part = box.get("_part", "body")
    o = box["origin"]
    sz = box["size"]
    base = PLAIN_PALETTE.get(part, (140, 120, 110))
    f_mul = {
        "up": 1.12, "north": 1.00, "south": 0.94,
        "east": 0.96, "west": 0.96, "down": 0.78,
    }.get(face, 1.0)
    ux = (x - o[0]) / max(sz[0], 0.01)
    uy = (y - o[1]) / max(sz[1], 0.01)
    uz = (z - o[2]) / max(sz[2], 0.01)
    if face in ("up", "down"):
        a, b = ux, uz
    elif face in ("north", "south"):
        a, b = ux, uy
    else:
        a, b = uz, uy
    edge = 0.93 if (a < 0.06 or a > 0.94 or b < 0.06 or b > 0.94) else 1.0
    n = (hash3(int(x * 3.0 + 40), int(y * 3.0 + 40), int(z * 3.0 + 40) + len(part)) - 0.5) * 0.05
    r, g, b_col = clamp_rgb(tuple(c * f_mul * edge * (1.0 + n) for c in base))
    return (r, g, b_col, 255)


def build_model(form="male", look="plain"):
    bones = build_bones(form=form)
    clashes = face_clashes(bones)
    uv_bones, rows, tw, th = paint_faces(bones, TEXELS, paint_plain, world_coords=False)
    mn, mx, bone_min_y = world_bounds(bones)
    px_to_b = MODEL_SCALE / 16.0
    stats = {
        "form": form,
        "look": look,
        "bones": len(bones),
        "boxes": sum(len(b.get("cubes", [])) for b in bones),
        "clashes": len(clashes),
        "clash_list": clashes,
        "min_px": mn,
        "max_px": mx,
        "span_x_b": (mx[0] - mn[0]) * px_to_b,
        "height_y_b": (mx[1] - mn[1]) * px_to_b,
        "length_z_b": (mx[2] - mn[2]) * px_to_b,
        "min_y_px": mn[1],
        "tex_size": (tw, th),
    }
    return uv_bones, rows, tw, th, stats


def main():
    for form in ("male", "female"):
        uv_bones, rows, tw, th, st = build_model(form=form, look="plain")
        mn, mx = st["min_px"], st["max_px"]
        print(
            f"[{form:6s}] bones={st['bones']} boxes={st['boxes']} clashes={st['clashes']} "
            f"tex={tw}x{th} minY={st['min_y_px']:.4f}px | "
            f"X=[{mn[0]:.2f},{mx[0]:.2f}] ({st['span_x_b']:.3f}b) "
            f"Y=[{mn[1]:.2f},{mx[1]:.2f}] ({st['height_y_b']:.3f}b) "
            f"Z=[{mn[2]:.2f},{mx[2]:.2f}] ({st['length_z_b']:.3f}b)"
        )
        if st["clashes"]:
            for cl in st["clash_list"][:8]:
                print("  CLASH:", cl)


if __name__ == "__main__":
    main()
