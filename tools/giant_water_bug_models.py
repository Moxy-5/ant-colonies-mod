"""African Giant Water Bug (Lethocerus cordofanus) — Stage 1 Plain 3D Shape Builder.

River Apex Aquatic Insect — antcolonies:giant_water_bug (savanna, 'six_legged' family).
Real-photo reference set (no AI image):
  - Dorsal proportions (~2.3:1), pronotum furrow, scutellum, X-crossing hemelytra:
      Belostomatidae_HuntingtonVT (Wikipedia/Wikimedia Commons) & Lichen Labs dorsal
  - Bulging kidney eyes & 3-segment conical dagger rostrum:
      Lichen Labs 8X Dorsal Head close-up
  - Open dome-V hemelytra, milky-translucent veined fan hindwings, amber tergites:
      UF/IFAS EENY-301 wings-spread specimen
  - Real African morphs (Dead-Leaf Olive-Tan & Dark River Mahogany):
      Wikimedia Commons Category:Lethocerus_cordofanus (Tanzania / Zambia / sand 3/4)

Scale: MODEL_SCALE = 0.160 (100.0 model px = 1.0 real block, 1 px = 0.0100 blocks).
Target drawn size (1.0x adult):
  - Core body length:     ~0.500 blocks (~50.0 px from head brow to rear hemelytra tip)
  - Full predator reach:  ~0.610 blocks (~61.0 px including forward-curved raptorial claws & siphons)
  - Oval body width:      ~0.218 blocks (~21.8 px across connexivum rim; ~2.3:1 L:W ratio)
  - Grounded stance span: ~0.445 blocks (~44.5 px across broad splayed swimming oars)
  - Sleek flat thickness: ~0.078 blocks (~7.8 px hull depth; ~0.098b top height above y=0.000)
  - Open 4-wing span:     ~0.764 blocks (~76.4 px tip-to-tip milky fan hindwings)

Run:
    python tools/giant_water_bug_models.py
"""
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, shade, hash3, paint_faces, face_clashes,
    rot, turn_y, turn_z, mat_mul,
)
from insect_prey_common import (  # noqa: E402
    box_along_x, world_bounds, clamp_rgb,
)

MODEL_SCALE = 0.160  # 100.0 model px = 1.0 real block (1 px = 0.0100 b -> 50 px = 0.500 b!)
TEXELS = 2.0         # Crisp 256x256 Stage 1 clay texture (scales to 512x256 in Stage 3 paint)
WORKSHOP_LOOK = "plain"

# Clean color-coded Stage 1 Clay Palette so every anatomical region reads effortlessly
PLAIN_PALETTE = {
    "hull_belly":      (158, 138, 102),  # warm sandy-ochre hydrofoil ventral hull
    "hull_keel":       (134, 114, 80),   # central ventral keel
    "connexivum":      (120, 98, 64),    # flat lateral banded rim skirt around abdomen
    "tergite_amber":   (198, 114, 46),   # burnt-amber dorsal abdomen (100% hidden under closed wings!)
    "tergite_rib":     (154, 78, 30),    # darker intersegmental dorsal rings
    "pronotum":        (132, 110, 74),   # trapezoidal olive-tan pronotum shield
    "pronotum_rear":   (118, 98, 66),    # posterior pronotum lobe behind transverse furrow
    "pronotum_groove": (84, 68, 44),     # transverse pronotum crease
    "scutellum":       (100, 80, 50),    # crisp dark-umber triangular scutellum
    "head":            (124, 102, 68),   # recessed triangular forehead / vertex
    "eye":             (26, 19, 22),     # huge glossy pitch-mahogany kidney compound eyes
    "eye_glint":       (238, 234, 226),  # subtle specular highlight
    "rostrum_base":    (96, 70, 42),     # thick conical beak base
    "rostrum_tip":     (198, 120, 42),   # glossy amber-orange piercing needle tip
    "corium":          (146, 122, 80),   # leathery anterior hemelytron
    "corium_rim":      (178, 154, 106),  # pale outer costal border of forewing
    "membrane":        (86, 70, 50),     # smoky overlapping posterior wingtip membrane
    "hindwing_spar":   (144, 118, 76),   # structural leading-edge hindwing spar
    "hindwing_memb":   (222, 230, 226),  # milky-translucent fan hindwing blade
    "siphon":          (74, 60, 42),     # twin retractable tail breathing straps
    "rapt_coxa":       (110, 88, 56),    # muscular foreleg shoulder
    "rapt_femur":      (152, 128, 86),   # massive raptorial bicep femur
    "rapt_groove":     (92, 72, 44),     # inner clasping furrow along fore-femur
    "rapt_tibia":      (128, 104, 68),   # curved sickle fore-tibia
    "rapt_claw":       (60, 44, 30),     # sharp hooked dark raptorial claw
    "oar_coxa":        (114, 92, 60),    # mid/hind leg hip
    "oar_femur":       (138, 114, 74),   # flattened swimming femur
    "oar_tibia":       (124, 100, 64),   # broad paddle-blade tibia
    "oar_tarsus":      (102, 82, 52),    # tapered swimming tarsus + claw
    "oar_fringe":      (206, 176, 110),  # golden swimming-hair fringe blade
}


def _flat_oval_slice(cubes, z0, z1, y_bot, y_top, rx, part_top, part_bot=None, jitter=0.0):
    """Streamlined dorso-ventrally flattened hydrofoil cross-section along Z (0 coplanar clashes)."""
    if part_bot is None:
        part_bot = part_top
    h = y_top - y_bot
    yc = y_bot + h * 0.54
    j = jitter * 0.013
    # Lower keeled boat-hull core (narrower)
    cubes.append(cube([-rx * 0.56, y_bot + j * 0.4, z0 + j],
                      [ rx * 0.56, yc + 0.08 + j * 0.3, z1 - j], part_bot))
    # Mid broad hydrofoil hull
    ins1 = 0.022 + j
    cubes.append(cube([-rx * 0.85, y_bot + h * 0.16 + j * 0.5, z0 + ins1],
                      [ rx * 0.85, y_top - h * 0.15 - j * 0.3, z1 - ins1], part_bot))
    # Outer beveled connexivum rim waist (widest horizontal contour)
    ins2 = 0.044 + j
    cubes.append(cube([-rx * 1.00, y_bot + h * 0.36 + j * 0.6, z0 + ins2],
                      [ rx * 1.00, y_top - h * 0.28 - j * 0.4, z1 - ins2], part_top))


def _build_raptorial_foreleg(s, hip, y_belly):
    """Builds a thick, mantis-style raptorial foreleg (Pair I) curving forward around the head.

    Exact y = 0.000 rest grounding at the hooked claw tip; massive Belostomatidae bicep femur!
    """
    side = "l" if s > 0 else "r"
    hx, hy, hz = hip
    kx, ky, kz = s * 11.1, y_belly + 2.25, -26.4
    ax, ay, az = s * 5.9,  y_belly + 1.05, -32.4
    tx, ty, tz = s * 2.5,  0.46,           -30.5  # yields exact minY ~ 0.000 px on claw bottom!

    dx1, dy1, dz1 = kx - hx, ky - hy, kz - hz
    L1 = math.sqrt(dx1 * dx1 + dy1 * dy1 + dz1 * dz1)
    psi1 = math.degrees(math.atan2(-dz1, s * dx1))
    pitch1 = math.degrees(math.atan2(dy1, math.hypot(dx1, dz1)))
    M1 = mat_mul(turn_y(s * psi1), turn_z(s * pitch1))
    r1_deg = rot(M1)

    def mat_t_vec(M, v):
        return [
            M[0][0] * v[0] + M[1][0] * v[1] + M[2][0] * v[2],
            M[0][1] * v[0] + M[1][1] * v[1] + M[2][1] * v[2],
            M[0][2] * v[0] + M[1][2] * v[1] + M[2][2] * v[2],
        ]

    v2_loc = mat_t_vec(M1, [ax - kx, ay - ky, az - kz])
    L2 = math.sqrt(sum(c * c for c in v2_loc))
    psi2 = math.degrees(math.atan2(-v2_loc[2], s * v2_loc[0]))
    pitch2 = math.degrees(math.atan2(v2_loc[1], math.hypot(v2_loc[0], v2_loc[2])))
    M2_loc = mat_mul(turn_y(s * psi2), turn_z(s * pitch2))
    r2_deg = rot(M2_loc)
    M2_world = mat_mul(M1, M2_loc)

    v3_loc = mat_t_vec(M2_world, [tx - ax, ty - ay, tz - az])
    L3 = math.sqrt(sum(c * c for c in v3_loc))
    psi3 = math.degrees(math.atan2(-v3_loc[2], s * v3_loc[0]))
    pitch3 = math.degrees(math.atan2(v3_loc[1], math.hypot(v3_loc[0], v3_loc[2])))
    M3_loc = mat_mul(turn_y(s * psi3), turn_z(s * pitch3))
    r3_deg = rot(M3_loc)

    p_fem = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tib = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tar = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    ux0 = hx / s
    # Extra-meaty flattened-oval Belostomatidae raptorial fore-femur!
    fem_cubes = [
        box_along_x(s, ux0 - 1.05, ux0 + 2.25, hy - 1.15, hy + 1.15, hz - 1.38, hz + 1.38, "rapt_coxa"),
        box_along_x(s, ux0 + 1.35, ux0 + L1 * 0.74, hy - 1.38, hy + 1.44, hz - 2.38, hz + 2.32, "rapt_femur"),
        box_along_x(s, ux0 + 2.35, ux0 + L1 * 0.66, hy - 0.96, hy + 1.72, hz - 1.65, hz + 2.68, "rapt_femur"),
        box_along_x(s, ux0 + 1.95, ux0 + L1 * 0.86, hy - 0.74, hy + 0.80, hz - 2.52, hz - 1.82, "rapt_groove"),
        box_along_x(s, ux0 + L1 * 0.68, ux0 + L1 + 0.65, hy - 1.04, hy + 1.08, hz - 1.44, hz + 1.36, "rapt_femur"),
    ]

    tx0 = (hx + s * L1) / s
    tib_cubes = [
        box_along_x(s, tx0 - 0.65, tx0 + 1.35, hy - 0.90, hy + 0.90, hz - 0.96, hz + 0.94, "rapt_coxa"),
        box_along_x(s, tx0 + 0.72, tx0 + L2 * 0.76, hy - 0.78, hy + 0.82, hz - 1.04, hz + 0.92, "rapt_tibia"),
        box_along_x(s, tx0 + L2 * 0.68, tx0 + L2 + 0.35, hy - 0.60, hy + 0.64, hz - 0.76, hz + 0.72, "rapt_tibia"),
    ]

    cx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        box_along_x(s, cx0 - 0.35, cx0 + L3 * 0.58, hy - 0.46, hy + 0.48, hz - 0.52, hz + 0.48, "rapt_claw"),
        box_along_x(s, cx0 + L3 * 0.48, cx0 + L3 + 0.25, hy - 0.30, hy + 0.32, hz - 0.32, hz + 0.30, "rapt_claw"),
    ]

    return [
        {"name": f"leg_{side}1_femur", "parent": "body", "pivot": p_fem, "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"leg_{side}1_tibia", "parent": f"leg_{side}1_femur", "pivot": p_tib, "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"leg_{side}1_tarsus", "parent": f"leg_{side}1_tibia", "pivot": p_tar, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def _build_paddle_leg(prefix, s, hip, foot_xz, knee_frac, knee_y, ankle_frac, ankle_y,
                      fem_w, fem_h, tib_w, tib_h, tar_w, tar_h, fringe_w, foot_y=0.0):
    """Builds a flattened, fringed Belostomatidae swimming oar leg (Pair II or Pair III)."""
    hx, hy, hz = hip
    fx, fz = foot_xz
    dx, dz = fx - hx, fz - hz
    R = math.hypot(dx, dz)
    psi = math.degrees(math.atan2(-dz, s * dx))

    r0, y0 = 0.0, hy
    r1, y1 = R * knee_frac, knee_y
    r2, y2 = R * ankle_frac, ankle_y
    r3 = R
    pad_ry = tar_h * 0.74

    # Exact rotated-corner compensation so bottom corner lands cleanly at y = foot_y (0.000 px!)
    y3 = foot_y + pad_ry * 1.15
    for _ in range(4):
        a3_rad = math.radians(abs(math.atan2(y3 - y2, r3 - r2) * 180.0 / math.pi))
        y3 = foot_y + pad_ry * math.cos(a3_rad) + 0.18 * math.sin(a3_rad)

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

    p_fem = [round(hx, 3), round(hy, 3), round(hz, 3)]
    p_tib = [round(hx + s * L1, 3), round(hy, 3), round(hz, 3)]
    p_tar = [round(hx + s * (L1 + L2), 3), round(hy, 3), round(hz, 3)]

    ux0 = hx / s
    fem_cubes = [
        box_along_x(s, ux0 - 0.85, ux0 + 1.85, hy - fem_h * 0.92, hy + fem_h * 0.92,
                    hz - fem_w * 0.72, hz + fem_w * 0.72, "oar_coxa"),
        box_along_x(s, ux0 + 1.15, ux0 + L1 * 0.86, hy - fem_h, hy + fem_h,
                    hz - fem_w, hz + fem_w, "oar_femur"),
        box_along_x(s, ux0 + L1 * 0.78, ux0 + L1 + 0.55, hy - fem_h * 0.85, hy + fem_h * 0.85,
                    hz - fem_w * 0.78, hz + fem_w * 0.78, "oar_coxa"),
    ]

    tx0 = (hx + s * L1) / s
    tib_cubes = [
        box_along_x(s, tx0 - 0.45, tx0 + L2 * 0.88, hy - tib_h, hy + tib_h,
                    hz - tib_w, hz + tib_w, "oar_tibia"),
        box_along_x(s, tx0 + L2 * 0.80, tx0 + L2 + 0.35, hy - tib_h * 0.84, hy + tib_h * 0.84,
                    hz - tib_w * 0.76, hz + tib_w * 0.76, "oar_coxa"),
        box_along_x(s, tx0 + 0.60, tx0 + L2 * 0.94, hy - 0.16, hy + 0.16,
                    hz + tib_w * 0.86, hz + tib_w + fringe_w, "oar_fringe"),
    ]

    cx0 = (hx + s * (L1 + L2)) / s
    tar_cubes = [
        box_along_x(s, cx0 - 0.30, cx0 + L3 * 0.72, hy - tar_h, hy + tar_h,
                    hz - tar_w, hz + tar_w, "oar_tarsus"),
        box_along_x(s, cx0 + L3 * 0.64, cx0 + L3 + 0.18, hy - pad_ry, hy + pad_ry,
                    hz - tar_w * 0.52, hz + tar_w * 0.52, "rapt_claw"),
        box_along_x(s, cx0 + 0.35, cx0 + L3 * 0.86, hy - 0.14, hy + 0.14,
                    hz + tar_w * 0.84, hz + tar_w + fringe_w * 0.80, "oar_fringe"),
    ]

    return [
        {"name": f"{prefix}_femur", "parent": "body", "pivot": p_fem, "rotation": r1_deg, "cubes": fem_cubes},
        {"name": f"{prefix}_tibia", "parent": f"{prefix}_femur", "pivot": p_tib, "rotation": r2_deg, "cubes": tib_cubes},
        {"name": f"{prefix}_tarsus", "parent": f"{prefix}_tibia", "pivot": p_tar, "rotation": r3_deg, "cubes": tar_cubes},
    ]


def build_bones():
    """Stage 1 Plain 3D Shape — African Giant Water Bug (Lethocerus cordofanus)."""
    bones = [{"name": "root", "pivot": [0.0, 0.0, 0.0], "cubes": []}]

    y_belly = 2.2

    # =========================================================================
    # 1. BODY: SMOOTH TEARDROP-OVAL HYDROFOIL HULL + CONNEXIVUM RIM + SCUTELLUM + HIDDEN AMBER BACK
    # =========================================================================
    body_cubes = []

    # 10-step organic leaf-oval hull profile (widest at z ~ +1..+4, gently tapering front & back!)
    # (z0, z1, y_bot, y_top, rx_rim, rx_tergite, y_terg_top)
    hull_slices = [
        (-9.6,  -6.4, y_belly + 0.06, y_belly + 5.72,  9.10, 0.00, 0.0),
        (-6.6,  -3.2, y_belly + 0.00, y_belly + 5.84,  9.88, 6.40, y_belly + 5.42),
        (-3.4,  +0.4, y_belly + 0.00, y_belly + 5.88, 10.55, 7.20, y_belly + 5.48),
        (+0.2,  +4.2, y_belly + 0.02, y_belly + 5.82, 10.85, 7.50, y_belly + 5.44),
        (+4.0,  +8.0, y_belly + 0.14, y_belly + 5.66, 10.55, 7.10, y_belly + 5.26),
        (+7.8, +11.6, y_belly + 0.34, y_belly + 5.42,  9.80, 6.20, y_belly + 5.02),
        (+11.4, +15.0, y_belly + 0.62, y_belly + 5.12,  8.62, 5.00, y_belly + 4.76),
        (+14.8, +18.2, y_belly + 0.98, y_belly + 4.78,  7.05, 3.60, y_belly + 4.46),
        (+18.0, +21.4, y_belly + 1.42, y_belly + 4.42,  5.05, 2.00, y_belly + 4.16),
        (+21.2, +24.4, y_belly + 2.05, y_belly + 4.00,  2.65, 0.00, 0.0),
    ]
    for idx, (z0, z1, yb, yt, rx, rx_t, yt_ab) in enumerate(hull_slices):
        _flat_oval_slice(body_cubes, z0, z1, yb, yt, rx, "connexivum", "hull_belly", jitter=idx + 1)
        # Subtle central ventral keel rib
        body_cubes.append(cube([-rx * 0.25, yb - 0.20 + idx * 0.011, z0 + 0.18],
                               [ rx * 0.25, yb + 0.45 + idx * 0.008, z1 - 0.18], "hull_keel"))
        # Hidden burnt-amber dorsal tergite plates strictly INSIDE & BELOW closed wings (zero peek!)
        if rx_t > 1.0:
            t_part = "tergite_amber" if idx % 2 == 1 else "tergite_rib"
            body_cubes.append(cube([-rx_t, yt_ab - 0.65, z0 + 0.28 + idx * 0.01],
                                   [ rx_t, yt_ab + (idx % 2) * 0.06, z1 - 0.28 - idx * 0.01], t_part))

    # Crisp triangular scutellum (classic Hemiptera dorsal shield wedge behind pronotum!)
    scut_steps = [
        (-9.05, -6.55, 5.55, 0.00),
        (-6.68, -4.15, 4.22, 0.018),
        (-4.28, -1.75, 2.88, 0.036),
        (-1.88, +0.95, 1.48, 0.054),
    ]
    for z0, z1, hw, dy in scut_steps:
        body_cubes.append(cube([-hw, y_belly + 5.62 + dy, z0],
                               [ hw, y_belly + 6.96 - dy * 1.4, z1], "scutellum"))

    bones.append({
        "name": "body",
        "parent": "root",
        "pivot": [0.0, y_belly + 3.4, 0.0],
        "cubes": body_cubes,
    })

    # =========================================================================
    # 2. PRONOTUM: SMOOTH TRAPEZOIDAL SHIELD WITH TRANSVERSE FURROW & EYE-CRADLE CHEEKS
    # =========================================================================
    pron_piv = [0.0, y_belly + 4.4, -9.2]
    pron_cubes = [
        # Posterior lobe (smooth shoulder taper into wing bases)
        cube([-8.95, y_belly + 1.85, -12.55], [ 8.95, y_belly + 6.62,  -8.70], "pronotum_rear"),
        cube([-7.65, y_belly + 6.18, -12.35], [ 7.65, y_belly + 7.22,  -8.90], "pronotum_rear"),
        # Recessed transverse pronotum furrow (signature Belostomatidae crease!)
        cube([-8.15, y_belly + 2.22, -13.62], [ 8.15, y_belly + 6.36, -12.32], "pronotum_groove"),
        # Anterior trapezoidal lobe tapering smoothly forward toward eyes
        cube([-7.95, y_belly + 1.65, -16.15], [ 7.95, y_belly + 6.70, -13.38], "pronotum"),
        cube([-6.50, y_belly + 6.26, -15.95], [ 6.50, y_belly + 7.48, -13.58], "pronotum"),
        cube([-6.55, y_belly + 1.78, -18.75], [ 6.55, y_belly + 6.38, -15.90], "pronotum"),
        cube([-5.10, y_belly + 5.96, -18.50], [ 5.10, y_belly + 7.06, -16.12], "pronotum"),
        # Ventral prosternum keel (houses raptorial foreleg hips & cradles resting rostrum)
        cube([-5.45, y_belly + 0.38, -18.10], [ 5.45, y_belly + 2.12,  -9.30], "hull_belly"),
        cube([-2.50, y_belly + 0.04, -17.50], [ 2.50, y_belly + 0.66,  -9.90], "hull_keel"),
    ]
    for s in (-1, 1):
        pron_cubes.append(box_along_x(s, 4.10, 5.95, y_belly + 2.38, y_belly + 5.92, -20.50, -18.42, "pronotum"))

    bones.append({
        "name": "pronotum",
        "parent": "body",
        "pivot": pron_piv,
        "cubes": pron_cubes,
    })

    # =========================================================================
    # 3. HEAD: RECESSED TRIANGULAR FOREHEAD + HUGE BULGING KIDNEY COMPOUND EYES
    # =========================================================================
    head_piv = [0.0, y_belly + 4.0, -18.8]
    head_cubes = [
        cube([-2.40, y_belly + 2.25, -22.15], [ 2.40, y_belly + 6.32, -18.45], "head"),
        cube([-1.82, y_belly + 2.55, -23.92], [ 1.82, y_belly + 5.72, -21.92], "head"),
        cube([-1.22, y_belly + 2.75, -25.05], [ 1.22, y_belly + 5.02, -23.70], "head"),
        cube([-1.62, y_belly + 1.85, -23.55], [ 1.62, y_belly + 2.82, -18.85], "hull_belly"),
    ]
    for s in (-1, 1):
        head_cubes.append(box_along_x(s, 2.12, 4.65, y_belly + 2.40, y_belly + 6.45, -23.22, -19.22, "eye"))
        head_cubes.append(box_along_x(s, 4.38, 5.48, y_belly + 2.95, y_belly + 5.90, -22.58, -19.78, "eye"))
        head_cubes.append(box_along_x(s, 2.42, 4.32, y_belly + 6.22, y_belly + 6.96, -22.68, -19.68, "eye"))
        head_cubes.append(box_along_x(s, 1.92, 4.08, y_belly + 2.85, y_belly + 5.82, -23.85, -23.02, "eye"))
        head_cubes.append(box_along_x(s, 3.22, 4.12, y_belly + 5.44, y_belly + 6.24, -23.45, -22.84, "eye_glint"))

    bones.append({
        "name": "head",
        "parent": "pronotum",
        "pivot": head_piv,
        "cubes": head_cubes,
    })

    # =========================================================================
    # 4. ARTICULATED 2-BONE PIERCING BEAK (ROSTRUM) — FOLDED UNDER CHIN AT REST!
    # =========================================================================
    rost_piv = [0.0, y_belly + 2.85, -24.48]
    rost_base_cubes = [
        cube([-0.92, y_belly + 0.55, -25.18], [ 0.92, y_belly + 2.98, -23.82], "rostrum_base"),
        cube([-0.68, y_belly - 0.85, -24.96], [ 0.68, y_belly + 0.72, -24.00], "rostrum_base"),
    ]
    bones.append({
        "name": "rostrum_base",
        "parent": "head",
        "pivot": rost_piv,
        "rotation": [64.0, 0.0, 0.0],  # folded snugly backward under chin at rest!
        "cubes": rost_base_cubes,
    })
    rost_tip_piv = [0.0, y_belly - 0.70, -24.48]
    rost_tip_cubes = [
        cube([-0.46, y_belly - 2.35, -24.82], [ 0.46, y_belly - 0.55, -24.14], "rostrum_tip"),
        cube([-0.26, y_belly - 3.50, -24.66], [ 0.26, y_belly - 2.25, -24.30], "rostrum_tip"),
    ]
    bones.append({
        "name": "rostrum_tip",
        "parent": "rostrum_base",
        "pivot": rost_tip_piv,
        "rotation": [10.0, 0.0, 0.0],
        "cubes": rost_tip_cubes,
    })

    # =========================================================================
    # 5. PREY SOCKET (EMPTY ANCHOR INSIDE RAPTORIAL CRADLE FOR HELD TADPOLE / BARB)
    # =========================================================================
    bones.append({
        "name": "prey_socket",
        "parent": "body",
        "pivot": [0.0, y_belly + 1.5, -29.2],
        "cubes": [],
    })

    # =========================================================================
    # 6. OVERLAPPING HEMELYTRA (FOREWINGS) — ZERO CLASHES + SMOOTH LEAF-OVAL + X-CROSSING!
    # =========================================================================
    # Every slab gets tiny per-slab Y/X offsets + left-vs-right Z/Y offsets so face_clashes == 0!
    for s in (-1, 1):
        side = "l" if s > 0 else "r"
        fw_piv = [s * 8.6, y_belly + 5.95, -8.3]
        # Left membrane overlaps cleanly ABOVE right membrane (+0.20 px) with tiny Z inset (0 clashes!)
        y_lap = 0.20 if s > 0 else 0.00
        z_lap = 0.04 if s > 0 else 0.00
        # Mid corium meeting flush along midline claval suture (0 gap, 0 amber peek, 0 clashes!)
        y_side = 0.025 if s > 0 else 0.000
        fw_cubes = [
            # Anterior leathery corium flanking triangular scutellum (smoothly widening curve)
            box_along_x(s, 5.05, 8.75, y_belly + 5.78 + y_side, y_belly + 6.66 + y_side, -8.72, -6.22, "corium"),
            box_along_x(s, 3.65, 9.48, y_belly + 5.83 + y_side, y_belly + 6.74 + y_side, -6.36, -3.72, "corium"),
            box_along_x(s, 2.25, 10.02, y_belly + 5.88 + y_side, y_belly + 6.80 + y_side, -3.86, -1.22, "corium"),
            box_along_x(s, 0.85, 10.28, y_belly + 5.84 + y_side, y_belly + 6.76 + y_side, -1.36, +1.28, "corium"),
            # Mid corium meeting seamlessly along midline (staggered x & z_lap -> 0 gap, 0 clashes!)
            box_along_x(s, -0.05 if s > 0 else 0.010, 10.35, y_belly + 5.76 + y_side, y_belly + 6.68 + y_side, +1.12 + z_lap, +4.95 - z_lap, "corium"),
            box_along_x(s, -0.03 if s > 0 else 0.025, 10.02, y_belly + 5.62 + y_side, y_belly + 6.54 + y_side, +4.80 + z_lap, +8.65 - z_lap, "corium"),
            box_along_x(s, -0.01 if s > 0 else 0.040,  9.28, y_belly + 5.38 + y_side, y_belly + 6.30 + y_side, +8.50 + z_lap, +12.25 - z_lap, "corium"),
            box_along_x(s,  0.01 if s > 0 else 0.055,  8.15, y_belly + 5.16 + y_side, y_belly + 6.02 + y_side, +12.10 + z_lap, +15.05 - z_lap, "corium"),
            # Pale outer costal margin strip along leading/lateral wing edge
            box_along_x(s, 8.72, 9.52, y_belly + 5.62 + y_side, y_belly + 6.32 + y_side, -8.00, +4.40, "corium_rim"),
            # Overlapping smoky membranous posterior wingtips (true Hemiptera X-cross across midline!)
            box_along_x(s, -1.90, 6.95, y_belly + 4.90 + y_lap, y_belly + 5.56 + y_lap, +14.85 + z_lap, +18.35 - z_lap, "membrane"),
            box_along_x(s, -1.55, 5.15, y_belly + 4.54 + y_lap, y_belly + 5.14 + y_lap, +18.20 + z_lap, +21.75 - z_lap, "membrane"),
            box_along_x(s, -0.82, 2.75, y_belly + 4.18 + y_lap, y_belly + 4.70 + y_lap, +21.60 + z_lap, +24.95 - z_lap, "membrane"),
        ]
        bones.append({
            "name": f"forewing_{side}",
            "parent": "body",
            "pivot": fw_piv,
            "cubes": fw_cubes,
        })

    # =========================================================================
    # 7. MILKY-TRANSLUCENT 2-BONE FAN HINDWINGS (STOWED 100% INSIDE CLOSED HEMELYTRA)
    # =========================================================================
    for s in (-1, 1):
        side = "l" if s > 0 else "r"
        hw_in_piv = [s * 5.2, y_belly + 5.45, -4.6]
        hw_out_piv = [s * 21.8, y_belly + 5.45, -4.6]

        hw_in_cubes = [
            box_along_x(s, 5.05, 22.05, y_belly + 5.36, y_belly + 5.72, -5.22, -4.08, "hindwing_spar"),
            box_along_x(s, 5.45, 21.95, y_belly + 5.44, y_belly + 5.62, -4.18, +5.55, "hindwing_memb"),
            box_along_x(s, 6.25, 18.75, y_belly + 5.41, y_belly + 5.58, +5.38, +9.45, "hindwing_memb"),
        ]
        hw_out_cubes = [
            box_along_x(s, 21.62, 36.25, y_belly + 5.38, y_belly + 5.70, -5.12, -4.22, "hindwing_spar"),
            box_along_x(s, 21.74, 35.85, y_belly + 5.45, y_belly + 5.61, -4.28, +3.55, "hindwing_memb"),
            box_along_x(s, 35.45, 38.25, y_belly + 5.43, y_belly + 5.59, -3.42, +1.58, "hindwing_memb"),
        ]
        bones.append({
            "name": f"hindwing_{side}_in",
            "parent": "body",
            "pivot": hw_in_piv,
            "cubes": hw_in_cubes,
        })
        bones.append({
            "name": f"hindwing_{side}_out",
            "parent": f"hindwing_{side}_in",
            "pivot": hw_out_piv,
            "cubes": hw_out_cubes,
        })

    # =========================================================================
    # 8. RETRACTABLE TWIN TAIL BREATHING STRAPS (SIPHONS)
    # =========================================================================
    for s in (-1, 1):
        side = "l" if s > 0 else "r"
        siph_piv = [s * 0.95, y_belly + 3.25, +23.2]
        siph_cubes = [
            box_along_x(s, 0.55, 1.38, y_belly + 3.00, y_belly + 3.52, +22.65, +26.85, "siphon"),
            box_along_x(s, 0.65, 1.24, y_belly + 3.06, y_belly + 3.46, +26.65, +28.45, "siphon"),
        ]
        bones.append({
            "name": f"siphon_{side}",
            "parent": "body",
            "pivot": siph_piv,
            "cubes": siph_cubes,
        })

    # =========================================================================
    # 9. SIX ARTICULATED LEGS: RAPTORIAL PAIR I + FRINGED PADDLE OARS II & III
    # =========================================================================
    for s in (-1, 1):
        side = "l" if s > 0 else "r"
        bones.extend(_build_raptorial_foreleg(s, hip=(s * 4.4, y_belly + 1.85, -17.2), y_belly=y_belly))

        bones.extend(_build_paddle_leg(
            prefix=f"leg_{side}2", s=s,
            hip=(s * 6.4, y_belly + 1.45, -4.6),
            foot_xz=(s * 20.8, +4.2),
            knee_frac=0.44, knee_y=y_belly + 2.35,
            ankle_frac=0.78, ankle_y=y_belly + 0.90,
            fem_w=1.55, fem_h=0.78,
            tib_w=1.35, tib_h=0.56,
            tar_w=0.92, tar_h=0.40,
            fringe_w=1.35,
        ))

        bones.extend(_build_paddle_leg(
            prefix=f"leg_{side}3", s=s,
            hip=(s * 6.0, y_belly + 1.35, +4.4),
            foot_xz=(s * 21.6, +25.2),
            knee_frac=0.42, knee_y=y_belly + 2.40,
            ankle_frac=0.78, ankle_y=y_belly + 0.92,
            fem_w=1.80, fem_h=0.86,
            tib_w=1.65, tib_h=0.60,
            tar_w=1.15, tar_h=0.42,
            fringe_w=1.85,
        ))

    return bones


# Rest stowed wing transforms (100% invisibly tucked inside dorsal cavity beneath closed hemelytra!)
STOWED_WINGS = {
    "hindwing_l_in":  {"position": [-2.2, -0.45, +3.2], "rotation": [0.0, -88.0, 0.0], "scale": [0.38, 1.0, 0.24]},
    "hindwing_r_in":  {"position": [ 2.2, -0.45, +3.2], "rotation": [0.0,  88.0, 0.0], "scale": [0.38, 1.0, 0.24]},
    "hindwing_l_out": {"rotation": [0.0, -170.0, 0.0], "scale": [0.22, 1.0, 0.22]},
    "hindwing_r_out": {"rotation": [0.0,  170.0, 0.0], "scale": [0.22, 1.0, 0.22]},
}


def make_paint_plain():
    """Clean Stage 1 Clay painter with subtle directional shading & translucent hindwing preview."""
    f_bias = {"up": 1.06, "down": 0.80, "north": 1.02, "south": 0.90, "east": 0.96, "west": 0.96}

    def paint(box, face, x, y, z):
        part = box["_part"]
        base = PLAIN_PALETTE.get(part, (140, 120, 90))
        fb = f_bias.get(face, 1.0)
        o, sz = box["origin"], box["size"]
        lx = int(math.floor((x - o[0]) * 2.0))
        ly = int(math.floor((y - o[1]) * 2.0))
        lz = int(math.floor((z - o[2]) * 2.0))
        grain = 0.97 + 0.06 * hash3(lx + 11, ly + 29, lz + 53)
        alpha = 255
        if part == "hindwing_memb":
            alpha = 152
        elif part == "oar_fringe":
            u = (x - o[0]) / max(0.01, sz[0])
            w = (z - o[2]) / max(0.01, sz[2])
            tooth = abs(math.sin(u * 26.0))
            if w > 0.35 + 0.65 * tooth:
                return (0, 0, 0, 0)
            alpha = 238
        return clamp_rgb(shade(base, fb * grain)) + (alpha,)

    return paint


def build_model(look=WORKSHOP_LOOK):
    bones = build_bones()
    clashes = face_clashes(bones)
    uv_bones, rows, tw, th = paint_faces(bones, TEXELS, make_paint_plain(), world_coords=False)
    body_only_bones = [b for b in bones if not b["name"].startswith("hindwing_")]
    mn, mx, bone_min_y = world_bounds(body_only_bones)
    full_mn, full_mx, _ = world_bounds(bones)
    px_to_b = MODEL_SCALE / 16.0

    hull_bones = [b for b in bones if b["name"] in ("root", "body", "pronotum", "head", "forewing_l", "forewing_r")]
    h_mn, h_mx, _ = world_bounds(hull_bones)

    stats = {
        "look": look,
        "bones": len(bones),
        "boxes": sum(len(b.get("cubes", [])) for b in bones),
        "clashes": len(clashes),
        "clash_list": clashes,
        "min_px": mn,
        "max_px": mx,
        "hull_length_b": (h_mx[2] - h_mn[2]) * px_to_b,
        "hull_width_b": (h_mx[0] - h_mn[0]) * px_to_b,
        "hull_height_b": (h_mx[1] - h_mn[1]) * px_to_b,
        "reach_length_b": (mx[2] - mn[2]) * px_to_b,
        "stance_width_b": (mx[0] - mn[0]) * px_to_b,
        "wingspan_b": (full_mx[0] - full_mn[0]) * px_to_b,
        "total_height_b": (mx[1] - mn[1]) * px_to_b,
        "min_y_px": mn[1],
        "bone_min_y": bone_min_y,
        "tex_size": (tw, th),
    }
    return uv_bones, rows, tw, th, stats


def main():
    uv_bones, rows, tw, th, st = build_model()
    print(
        f"[giant_water_bug / {st['look']}] bones={st['bones']} boxes={st['boxes']}/300 "
        f"clashes={st['clashes']} tex={tw}x{th} minY={st['min_y_px']:.4f}px\n"
        f"  Core Hull:  L={st['hull_length_b']:.3f}b  W={st['hull_width_b']:.3f}b  "
        f"Thickness={st['hull_height_b']:.3f}b  (L:W={st['hull_length_b']/max(0.001, st['hull_width_b']):.2f}:1)\n"
        f"  Full Reach: L={st['reach_length_b']:.3f}b  StanceW={st['stance_width_b']:.3f}b  "
        f"TopH={st['total_height_b']:.3f}b  OpenWingspan={st['wingspan_b']:.3f}b"
    )
    if st["clashes"]:
        for cl in st["clash_list"][:10]:
            print("  CLASH:", cl)
    for k in sorted(st["bone_min_y"]):
        if "tarsus" in k or "rostrum" in k or "body" in k:
            print(f"    {k:16s} minY = {st['bone_min_y'][k]:.3f} px")


if __name__ == "__main__":
    main()
