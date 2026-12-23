"""African Cheetah (Acinonyx jubatus) — Stage 1 v5 (Saved) + Stage 2 Detail Sculpt Variations (A / B / C).

Built for antcolonies:cheetah (savanna / Golden Grass Plains, 'upright_four_legs' family):
  - Native 1:1 Minecraft/GeckoLib scale: MODEL_SCALE = 1.0 (16.0 model px = 1.0 block)
  - Shared 39-bone spring-spine rig across ALL 4 selectable variants (0 face clashes, minY = 0.000):
      * v5    : Saved Stage 1 v5 baseline (crisp Minecraft voxel planes + approved 2-step tapered snout)
      * opt_a : Option A · Soft Chamfered Voxel — clean octagonal bevels softening every sharp box corner +
                Style A Crisp Rounded Cup-Ears (most Minecraft-native!)
      * opt_b : Option B · Smooth Rounded Feline — circular multi-facet contours across skull, cheeks,
                ribcage, wasp waist, croup & cylindrical rudder tail + Style B Real Cheetah Low-Profile Oval Cups
      * opt_c : Option C · Athletic Hero Sculpt — rounded contours + subtle cheek ruff, sculpted nape scruff
                ridge & expressive Style C Alert Hollow Cup-Ears w/ outer base notch
"""
import base64
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    cube, rot_cube, shade, mix, paint_faces, png, geo, animations,
    write_assets, face_clashes, from_axes, unit, cross, vsub, vlen, rot,
    hash3, fur_grain, smooth,
)

MODEL_SCALE = 1.00
TEXELS = 3.0
LOCKED_VARIANT = "opt_c"
VARIANTS = ("v5", "opt_a", "opt_b", "opt_c")
COAT_LOOKS = ("classic", "king")

WORKSHOP_PARTS = {
    "head":       ["neck_base", "neck_upper", "head", "brow_l", "brow_r",
                   "lid_l", "lid_r", "pupil_l", "pupil_r", "ear_l", "ear_r", "jaw", "tongue"],
    "torso":      ["body", "waist", "chest", "hips"],
    "tail":       ["tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6"],
    "front_legs": ["leg_fl_1", "leg_fl_2", "leg_fl_paw", "leg_fr_1", "leg_fr_2", "leg_fr_paw"],
    "hind_legs":  ["leg_bl_1", "leg_bl_2", "leg_bl_3", "leg_bl_paw",
                   "leg_br_1", "leg_br_2", "leg_br_3", "leg_br_paw"],
}


def _box(x0, x1, y0, y1, z0, z1, part, rot_deg=None, piv=None):
    lo = [min(x0, x1), min(y0, y1), min(z0, z1)]
    hi = [max(x0, x1), max(y0, y1), max(z0, z1)]
    if rot_deg is None:
        return cube(lo, hi, part)
    return rot_cube(lo, hi, part, rotation=rot_deg, pivot=piv)


def _chamfer_z(x_wall, y_deck, r, z0, z1, part, sx, sy, pitch_deg=0.0):
    """Exact flush 45-degree chamfer slab slicing off a 90-deg (sx*x_wall, sy*y_deck) corner with zero overhang!"""
    L = r * 1.41421356 * 0.96
    T = r * 0.56
    cx = sx * (x_wall - 0.5 * r - 0.35355 * T)
    cy = y_deck - sy * (0.5 * r + 0.35355 * T)
    cz = 0.5 * (z0 + z1)
    return _box(
        cx - 0.5 * L, cx + 0.5 * L,
        cy - 0.5 * T, cy + 0.5 * T,
        z0, z1, part,
        [pitch_deg, 0.0, sx * sy * 45.0],
        [cx, cy, cz],
    )


def _limb_seg(cubes, p0, p1, w, d, part, pad0=0.45, pad1=0.45, x_off=0.0, z_off=0.0, roll_deg=0.0):
    """Build one clean box aligned tightly along bone axis p0 -> p1 (local -Y along bone)."""
    vec = vsub(p1, p0)
    length = vlen(vec)
    if length < 0.1:
        return
    ly = unit(vsub(p0, p1))
    lz = unit(cross([1.0, 0.0, 0.0], ly))
    lx = unit(cross(ly, lz))
    if abs(roll_deg) > 1e-4:
        rad = math.radians(roll_deg)
        c, s = math.cos(rad), math.sin(rad)
        lx, lz = (
            [c * lx[k] + s * lz[k] for k in range(3)],
            [-s * lx[k] + c * lz[k] for k in range(3)],
        )
    R = from_axes(lx, ly, lz)
    mid = [(p0[k] + p1[k]) * 0.5 for k in range(3)]
    # Keep x_off/z_off in unrolled bone frame so rotated octagon slabs stay concentric
    lz0 = unit(cross([1.0, 0.0, 0.0], ly))
    lx0 = unit(cross(ly, lz0))
    mid_shifted = [
        mid[k] + lx0[k] * x_off + lz0[k] * z_off + ly[k] * ((pad0 - pad1) * 0.5)
        for k in range(3)
    ]
    sl = (length + pad0 + pad1) * 0.5
    cubes.append(rot_cube(
        [mid_shifted[0] - w * 0.5, mid_shifted[1] - sl, mid_shifted[2] - d * 0.5],
        [mid_shifted[0] + w * 0.5, mid_shifted[1] + sl, mid_shifted[2] + d * 0.5],
        part, rotation=rot(R), pivot=mid_shifted,
    ))


def _rounded_limb_seg(cubes, p0, p1, w, d, part, pad0=0.45, pad1=0.45, x_off=0.0, z_off=0.0):
    """2-box soft-chamfered limb cross-section (clean Minecraft bevel!)."""
    _limb_seg(cubes, p0, p1, w, d * 0.72, part, pad0=pad0, pad1=pad1, x_off=x_off, z_off=z_off)
    _limb_seg(cubes, p0, p1, w * 0.72, d, part, pad0=pad0 - 0.03, pad1=pad1 - 0.03, x_off=x_off, z_off=z_off)


def _oct_limb_seg(cubes, p0, p1, w, d, part, pad0=0.45, pad1=0.45, x_off=0.0, z_off=0.0):
    """True convex 8-sided cylinder along bone axis (auto-adapts to clean flush oval for deep thighs/arms!)."""
    if max(w, d) > min(w, d) * 1.22:
        # Elongated elliptical muscle (upper arm / thigh): 3-box flush rounded oval — zero sideways rib poke!
        _limb_seg(cubes, p0, p1, w,          d * 0.58,   part, pad0=pad0,        pad1=pad1,        x_off=x_off, z_off=z_off)
        _limb_seg(cubes, p0, p1, w * 0.80,   d * 0.86,   part, pad0=pad0 - 0.02, pad1=pad1 - 0.02, x_off=x_off, z_off=z_off)
        _limb_seg(cubes, p0, p1, w * 0.54,   d,          part, pad0=pad0 - 0.04, pad1=pad1 - 0.04, x_off=x_off, z_off=z_off)
        return
    d45 = min(w, d) * 0.99
    _limb_seg(cubes, p0, p1, w,          d * 0.425,   part, pad0=pad0,        pad1=pad1,        x_off=x_off, z_off=z_off, roll_deg=0.0)
    _limb_seg(cubes, p0, p1, w * 0.425,  d,           part, pad0=pad0 - 0.02, pad1=pad1 - 0.02, x_off=x_off, z_off=z_off, roll_deg=0.0)
    _limb_seg(cubes, p0, p1, d45,        d45 * 0.425, part, pad0=pad0 - 0.04, pad1=pad1 - 0.04, x_off=x_off, z_off=z_off, roll_deg=45.0)
    _limb_seg(cubes, p0, p1, d45 * 0.425, d45,        part, pad0=pad0 - 0.06, pad1=pad1 - 0.06, x_off=x_off, z_off=z_off, roll_deg=45.0)


def _axis_seg(cubes, p0, p1, w, h, part, pad0=0.45, pad1=0.45, y_off=0.0, roll_deg=0.0):
    """Build a clean segment box aligned along axis p0 -> p1 (local +Z from p0 toward p1, +Y dorsal)."""
    vec = vsub(p1, p0)
    length = vlen(vec)
    if length < 0.1:
        return
    lz = unit(vec)
    lx0 = unit(cross([0.0, 1.0, 0.0], lz))
    ly0 = unit(cross(lz, lx0))
    if ly0[1] < 0.0:
        lx0 = [-v for v in lx0]
        ly0 = [-v for v in ly0]
    lx, ly = lx0, ly0
    if abs(roll_deg) > 1e-4:
        rad = math.radians(roll_deg)
        c, s = math.cos(rad), math.sin(rad)
        lx = [c * lx0[k] + s * ly0[k] for k in range(3)]
        ly = [-s * lx0[k] + c * ly0[k] for k in range(3)]
    R = from_axes(lx, ly, lz)
    mid = [
        (p0[k] + p1[k]) * 0.5 + lz[k] * ((pad1 - pad0) * 0.5) + ly0[k] * y_off
        for k in range(3)
    ]
    sl = (length + pad0 + pad1) * 0.5
    cubes.append(rot_cube(
        [mid[0] - w * 0.5, mid[1] - h * 0.5, mid[2] - sl],
        [mid[0] + w * 0.5, mid[1] + h * 0.5, mid[2] + sl],
        part, rotation=rot(R), pivot=mid,
    ))


def _rounded_axis_seg(cubes, p0, p1, w, h, part, pad0=0.45, pad1=0.45, y_off=0.0):
    """2-box soft-chamfered cross-section along p0 -> p1."""
    _axis_seg(cubes, p0, p1, w, h * 0.72, part, pad0=pad0, pad1=pad1, y_off=y_off)
    _axis_seg(cubes, p0, p1, w * 0.72, h, part, pad0=pad0 - 0.03, pad1=pad1 - 0.03, y_off=y_off)


def _oct_axis_seg(cubes, p0, p1, w, h, part, pad0=0.45, pad1=0.45, y_off=0.0):
    """True convex 8-sided circular tube along p0 -> p1 (smooth cylindrical rudder tail & neck!)."""
    d45 = math.sqrt((2.0 * w * w * h * h) / (w * w + h * h))
    _axis_seg(cubes, p0, p1, w,           h * 0.425,   part, pad0=pad0,        pad1=pad1,        y_off=y_off, roll_deg=0.0)
    _axis_seg(cubes, p0, p1, w * 0.425,   h,           part, pad0=pad0 - 0.02, pad1=pad1 - 0.02, y_off=y_off, roll_deg=0.0)
    _axis_seg(cubes, p0, p1, d45,         d45 * 0.425, part, pad0=pad0 - 0.04, pad1=pad1 - 0.04, y_off=y_off, roll_deg=45.0)
    _axis_seg(cubes, p0, p1, d45 * 0.425, d45,         part, pad0=pad0 - 0.06, pad1=pad1 - 0.06, y_off=y_off, roll_deg=45.0)


def _build_cheetah_paw(cx, z_ankle, is_front, s_side, tag, rounded=False):
    """Compact, streamlined athletic cheetah paw flush on Y = 0.000 + dedicated extendable semi-retractable cleat-claws bone!"""
    w = 1.78 if is_front else 1.68
    hw = w * 0.5
    paw_h = 1.48 if is_front else 1.42
    z_back = z_ankle + (0.74 if is_front else 0.70)
    z_front = z_ankle - (1.44 if is_front else 1.34)

    cubes = [
        _box(cx - hw * 0.80, cx + hw * 0.80, 0.00, 0.24, z_front + 0.18, z_back - 0.14, "paw_pad"),
    ]
    if rounded:
        # Soft chamfered oval paw body (eliminates boxy side corners!)
        cubes.append(_box(cx - hw * 0.98, cx + hw * 0.98, 0.22, paw_h * 0.68, z_front + 0.22, z_back - 0.06, "paw_cream"))
        cubes.append(_box(cx - hw * 0.80, cx + hw * 0.80, 0.26, paw_h * 0.88, z_front + 0.14, z_back, "paw_cream"))
    else:
        cubes.append(_box(cx - hw, cx + hw, 0.22, paw_h * 0.82, z_front + 0.14, z_back, "paw_cream"))

    cubes.append(_box(
        cx - hw * 0.82, cx + hw * 0.82, paw_h * 0.62, paw_h + 0.30, z_front + 0.54, z_back + 0.05,
        "paw_cream", [20.0, 0.0, 0.0], [cx, paw_h * 0.86, z_ankle - 0.05],
    ))

    # Front paws carry the cheetah's iconic hooked inner dewclaw (used to trip prey at 70 mph!)
    if is_front:
        dx = cx - s_side * (hw * 0.86)
        dz = z_ankle - 0.22
        cubes.append(_box(
            dx - 0.12, dx + 0.12, 0.88, 1.24, dz - 0.22, dz + 0.10,
            "claw_root", [24.0, s_side * 18.0, s_side * -14.0], [dx, 1.10, dz],
        ))
        cubes.append(_box(
            dx - 0.075, dx + 0.075, 0.72, 0.96, dz - 0.34, dz - 0.10,
            "claw_tip", [42.0, s_side * 22.0, s_side * -18.0], [dx, 0.88, dz - 0.18],
        ))

    toe_specs = (
        (-0.68,  0.08, 0.26,  6.0),
        (-0.23, -0.14, 0.30,  2.0),
        ( 0.23, -0.14, 0.30, -2.0),
        ( 0.68,  0.08, 0.26, -6.0),
    )
    claw_cubes = []
    claw_piv = [cx, 0.36, z_front - 0.08]
    for frac, z_shift, thw, yaw in toe_specs:
        tx = cx + frac * (hw * 0.88)
        tz0 = z_front - 0.26 + z_shift
        tz1 = z_front + 0.38 + z_shift
        cubes.append(_box(
            tx - thw, tx + thw, 0.14, paw_h * 0.66, tz0, tz1,
            "paw_toe", [8.0, yaw, 0.0], [tx, paw_h * 0.40, (tz0 + tz1) * 0.5],
        ))
        # Sculpted 2-segment semi-retractable cheetah cleat-claw (tapered, curved downward, extends bigger in sprint/attack!)
        # Segment 1: Dark horn root arch emerging cleanly from toe sheath
        claw_cubes.append(_box(
            tx - 0.145, tx + 0.145, 0.19, 0.55, tz0 - 0.30, tz0 + 0.14,
            "claw_root", [16.0, yaw, 0.0], [tx, 0.36, tz0],
        ))
        # Segment 2: Sleek 45-deg diamond-tapered curved sprint-cleat tip (zero blocky square edges, cleanly above Y=0.04 at rest!)
        claw_cubes.append(_box(
            tx - 0.082, tx + 0.082, 0.08, 0.32, tz0 - 0.56, tz0 - 0.16,
            "claw_tip", [30.0, yaw, 0.0], [tx, 0.23, tz0 - 0.22],
        ))
        claw_cubes.append(_box(
            tx - 0.048, tx + 0.048, 0.05, 0.21, tz0 - 0.70, tz0 - 0.42,
            "claw_tip", [40.0, yaw, 0.0], [tx, 0.15, tz0 - 0.46],
        ))

    claw_bone = {
        "name": f"claws_{tag}",
        "parent": f"leg_{tag}_paw",
        "pivot": claw_piv,
        "cubes": claw_cubes,
    }
    return cubes, claw_bone


def _build_ears(variant):
    """Build variant-specific ears (v5 original + 3 upgraded sculpted circular/cupped ear styles!)."""
    ear_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        if variant == "v5":
            # Original saved v5: crisp upright corner voxel ears
            ep = [s * 1.98, 19.12, -11.75]
            cubes = [
                _box(s * 1.46, s * 2.50, 19.04, 20.18, -12.16, -11.32, "ear_black"),
                _box(s * 1.66, s * 2.30, 19.12, 19.98, -12.22, -11.84, "ear_inner"),
            ]
        elif variant == "opt_a":
            # Style A · Crisp Rounded Cup-Ears: Minecraft-native rounded semicircular rim + warm concave concha!
            ep = [s * 1.94, 19.00, -11.82]
            rot_e = [-4.0, s * -6.0, s * 6.0]
            cubes = [
                # Main curved black ear cup back & side rims
                _box(s * 1.42, s * 2.48, 18.90, 19.94, -12.10, -11.42, "ear_black", rot_e, ep),
                # Rounded semicircular top dome rim (eliminates sharp square top corners!)
                _box(s * 1.60, s * 2.30, 19.86, 20.24, -12.06, -11.46, "ear_black", rot_e, ep),
                # Outer rounded side-lobe cushion
                _box(s * 2.34, s * 2.58, 19.02, 19.76, -12.06, -11.48, "ear_black", rot_e, ep),
                # Recessed warm creamy-white inner hollow (concha) framed by dark rim
                _box(s * 1.60, s * 2.28, 19.04, 19.86, -12.18, -11.88, "ear_inner", rot_e, ep),
                _box(s * 1.74, s * 2.16, 19.78, 20.06, -12.16, -11.90, "ear_inner", rot_e, ep),
                # Delicate low cream-gold base ear-tuft sweeping cleanly into inner opening
                _box(s * 1.50, s * 1.82, 18.96, 19.26, -12.22, -11.94, "throat_cream", rot_e, ep),
            ]
        elif variant == "opt_b":
            # Style B · Real Cheetah Smooth Circular Semicircular Cups: wide, aerodynamic, true circular arch!
            ep = [s * 1.98, 18.84, -11.78]
            rot_e = [-5.0, s * -10.0, s * 13.0]
            cubes = [
                # Wide rounded outer black pinna base (wider than tall — authentic Acinonyx profile!)
                _box(s * 1.44, s * 2.64, 18.74, 19.60, -12.04, -11.38, "ear_black", rot_e, ep),
                # True circular 3-step arched rim (buttery smooth semicircular cheetah ear silhouette!)
                _box(s * 1.56, s * 2.52, 19.50, 19.86, -12.02, -11.40, "ear_black", rot_e, ep),
                _box(s * 1.72, s * 2.36, 19.78, 20.04, -12.00, -11.43, "ear_black", rot_e, ep),
                _box(s * 1.90, s * 2.18, 19.98, 20.14, -11.98, -11.46, "ear_black", rot_e, ep),
                # Smoothly rounded back dome cushion (looks genuinely circular from Back-Ear 3/4!)
                _box(s * 1.62, s * 2.44, 18.92, 19.76, -11.42, -11.20, "ear_black", rot_e, ep),
                # Warm recessed circular cream concha + soft feathered base tuft
                _box(s * 1.64, s * 2.42, 18.88, 19.57, -12.12, -11.82, "ear_inner", rot_e, ep),
                _box(s * 1.78, s * 2.28, 19.52, 19.82, -12.10, -11.84, "ear_inner", rot_e, ep),
                _box(s * 1.56, s * 1.92, 18.84, 19.24, -12.18, -11.90, "throat_cream", rot_e, ep),
            ]
        else:
            # Style C · Sculpted Expressive Hollow Big-Cat Cup-Ears: crisp contoured rim, Henry's-pocket base notch & deep concha!
            ep = [s * 1.92, 18.94, -11.84]
            rot_e = [-3.0, s * -8.0, s * 9.0]
            cubes = [
                # Sculpted dark outer shell
                _box(s * 1.44, s * 2.46, 18.86, 19.96, -12.06, -11.36, "ear_black", rot_e, ep),
                # Smooth rounded almond crest
                _box(s * 1.60, s * 2.30, 19.88, 20.26, -12.03, -11.42, "ear_black", rot_e, ep),
                _box(s * 1.76, s * 2.14, 20.18, 20.42, -12.00, -11.48, "ear_black", rot_e, ep),
                # Rounded back dome cushion
                _box(s * 1.64, s * 2.30, 19.04, 19.94, -11.40, -11.20, "ear_black", rot_e, ep),
                # Outer lateral rim curving down into subtle lower base notch!
                _box(s * 2.32, s * 2.58, 19.16, 19.86, -12.12, -11.46, "ear_black", rot_e, ep),
                # Thin sculpted forward inner rim framing a true hollow concave ear cup!
                _box(s * 1.38, s * 1.62, 19.00, 19.84, -12.22, -11.80, "ear_black", rot_e, ep),
                # Warm recessed creamy inner concha + delicate feathered inner tuft
                _box(s * 1.62, s * 2.32, 19.02, 19.90, -12.14, -11.84, "ear_inner", rot_e, ep),
                _box(s * 1.74, s * 2.18, 19.84, 20.14, -12.12, -11.86, "ear_inner", rot_e, ep),
                _box(s * 1.56, s * 1.88, 18.98, 19.34, -12.25, -11.96, "throat_cream", rot_e, ep),
            ]
        ear_bones.append({"name": f"ear_{tag}", "parent": "head", "pivot": ep, "cubes": cubes})
    return ear_bones


def build_head_and_neck(variant="v5"):
    """Build Compact Athletic 2-Bone Neck + Approved v5 Head (or Rounded Stage 2 Variations A / B / C!)."""
    # ------------------------------------------------------------------
    # 1. COMPACT ATHLETIC 2-BONE ASCENDING NECK
    # ------------------------------------------------------------------
    p_n0 = [0.0, 13.10, -7.15]
    p_n1 = [0.0, 15.05, -9.15]
    p_n2 = [0.0, 16.75, -10.95]

    neck_base_cubes = []
    neck_upper_cubes = []
    if variant == "v5":
        _axis_seg(neck_base_cubes, p_n0, p_n1, 4.30, 3.72, "coat_neck",    pad0=1.20, pad1=0.90, y_off=0.05)
        _axis_seg(neck_base_cubes, p_n0, p_n1, 3.28, 1.30, "coat_dorsal",  pad0=1.15, pad1=0.85, y_off=1.46)
        _axis_seg(neck_base_cubes, p_n0, p_n1, 1.98, 0.76, "neck_scruff",  pad0=0.82, pad1=0.72, y_off=1.92)
        _axis_seg(neck_base_cubes, p_n0, p_n1, 3.08, 1.06, "throat_cream", pad0=0.82, pad1=0.80, y_off=-1.14)

        _axis_seg(neck_upper_cubes, p_n1, p_n2, 3.78, 3.26, "coat_neck",    pad0=0.90, pad1=0.95, y_off=0.05)
        _axis_seg(neck_upper_cubes, p_n1, p_n2, 2.80, 1.14, "coat_dorsal",  pad0=0.85, pad1=0.88, y_off=1.30)
        _axis_seg(neck_upper_cubes, p_n1, p_n2, 1.66, 0.68, "neck_scruff",  pad0=0.70, pad1=0.55, y_off=1.70)
        _axis_seg(neck_upper_cubes, p_n1, p_n2, 2.74, 1.10, "throat_cream", pad0=0.88, pad1=0.98, y_off=-1.24)
    else:
        # Rounded / true cylindrical neck cross-sections (zero sharp side-top box corners!)
        nseg = _oct_axis_seg if variant in ("opt_b", "opt_c") else _rounded_axis_seg
        nseg(neck_base_cubes, p_n0, p_n1, 4.38, 3.84, "coat_neck", pad0=1.22, pad1=0.92, y_off=0.06)
        _axis_seg(neck_base_cubes, p_n0, p_n1, 2.74, 1.08, "coat_dorsal",  pad0=1.12, pad1=0.86, y_off=1.52)
        scruff_h = 0.96 if variant == "opt_c" else 0.64
        scruff_y = 2.02 if variant == "opt_c" else 1.84
        _axis_seg(neck_base_cubes, p_n0, p_n1, 1.62, scruff_h, "neck_scruff", pad0=0.90, pad1=0.74, y_off=scruff_y)
        _axis_seg(neck_base_cubes, p_n0, p_n1, 2.78, 1.02, "throat_cream", pad0=0.84, pad1=0.82, y_off=-1.26)

        nseg(neck_upper_cubes, p_n1, p_n2, 3.86, 3.36, "coat_neck", pad0=0.92, pad1=0.98, y_off=0.05)
        _axis_seg(neck_upper_cubes, p_n1, p_n2, 2.38, 1.00, "coat_dorsal", pad0=0.84, pad1=0.86, y_off=1.32)
        _axis_seg(neck_upper_cubes, p_n1, p_n2, 1.38, scruff_h * 0.84, "neck_scruff", pad0=0.72, pad1=0.52, y_off=1.74 if variant == "opt_c" else 1.62)
        _axis_seg(neck_upper_cubes, p_n1, p_n2, 2.52, 1.00, "throat_cream", pad0=0.90, pad1=0.98, y_off=-1.28)

    # ------------------------------------------------------------------
    # 2. HEAD SCULPT (Exact v5 Tapered Snout & Fierce 2:1 Eyes + Variant Edge Rounding!)
    # ------------------------------------------------------------------
    head_piv = [0.0, 16.75, -10.95]
    head_cubes = []

    if variant == "v5":
        # Exact saved v5 skull blocks
        head_cubes.extend([
            _box(-2.48, 2.48, 15.65, 19.12, -13.75, -10.30, "face_gold"),
            _box(-2.18, 2.18, 19.10, 19.28, -13.68, -10.45, "crown_gold"),
            _box(-2.06, 2.06, 15.88, 18.92, -10.48,  -9.88, "face_gold"),
            _box(-2.44, 2.44, 18.28, 19.10, -14.14, -13.54, "brow_gold"),
            _box(-0.88, 0.88, 17.34, 18.30, -14.12, -13.50, "face_bridge"),
            _box(-2.44, -1.16, 15.72, 17.38, -14.02, -13.50, "face_cheek_front"),
            _box( 1.16,  2.44, 15.72, 17.38, -14.02, -13.50, "face_cheek_front"),
        ])
    elif variant == "opt_a":
        # Option A · Soft Chamfered Voxel Skull: trims the sharp 90-deg crown, temple, cheek & back-of-head corners!
        head_cubes.extend([
            # Chamfered main skull core (slimmer top & bottom, full rounded width across mid-skull!)
            _box(-2.48, 2.48, 16.06, 18.68, -13.56, -10.66, "face_gold"),
            # Chamfered upper skull & soft bevel crown (no harsh sharp top-side right angles!)
            _box(-2.18, 2.18, 18.62, 19.08, -13.72, -10.56, "crown_gold"),
            _box(-1.82, 1.82, 19.04, 19.28, -13.52, -10.80, "crown_gold"),
            # Tapered lower jaw-cheek sweep (softens sharp lower skull corners!)
            _box(-2.18, 2.18, 15.66, 16.12, -13.52, -10.82, "face_cheek"),
            # Rounded back occiput (eliminates sharp rear vertical box corners!)
            _box(-2.08, 2.08, 16.02, 18.76, -10.72, -10.16, "face_gold"),
            _box(-1.66, 1.66, 16.26, 18.54, -10.20,  -9.84, "face_gold"),
            # Clean chamfered forehead brow bar (softened outer temple corners!)
            _box(-2.22, 2.22, 18.28, 19.00, -14.14, -13.54, "brow_gold"),
            _box(-2.42, 2.42, 18.32, 18.74, -13.98, -13.52, "brow_gold"),
            # Central golden bridge
            _box(-0.88, 0.88, 17.34, 18.30, -14.12, -13.50, "face_bridge"),
            # Softly chamfered front cheeks flanking the tapered snout
            _box(-2.28, -1.14, 15.96, 17.38, -14.00, -13.50, "face_cheek_front"),
            _box( 1.14,  2.28, 15.96, 17.38, -14.00, -13.50, "face_cheek_front"),
            _box(-2.04, -1.12, 15.70, 16.04, -13.92, -13.48, "face_cheek"),
            _box( 1.12,  2.04, 15.70, 16.04, -13.92, -13.48, "face_cheek"),
        ])
    elif variant == "opt_b":
        # Option B · True Circular / Cylindrical Cranium: flush 45-deg beveled skull, temples, cheeks & spherical occiput!
        head_cubes.extend([
            # Circular octagonal cranium core (wider mid-cheekbones, curved upper & lower faces!)
            _box(-2.50, 2.50, 16.36, 18.28, -13.42, -10.82, "face_gold"),
            _box(-1.90, 1.90, 15.80, 18.96, -13.66, -10.56, "face_gold"),
            # Exact flush 45-deg crown-temple & lower-cheek circular chamfers (zero overhang, zero 90-deg corners!)
            _chamfer_z(2.50, 18.94, 0.64, -13.56, -10.68, "face_gold",  +1, +1),
            _chamfer_z(2.50, 18.94, 0.64, -13.56, -10.68, "face_gold",  -1, +1),
            _chamfer_z(2.50, 15.80, 0.58, -13.48, -10.76, "face_cheek", +1, -1),
            _chamfer_z(2.50, 15.80, 0.58, -13.48, -10.76, "face_cheek", -1, -1),
            # Smoothly arched feline dome crown (gentle circular curve, matching gold tone!)
            _box(-1.68, 1.68, 18.86, 19.20, -13.62, -10.72, "crown_gold"),
            _box(-1.18, 1.18, 19.14, 19.36, -13.28, -11.08, "crown_gold"),
            # Smoothly tapered lower cheek oval
            _box(-1.78, 1.78, 15.62, 15.92, -13.52, -10.96, "face_cheek"),
            # Fully rounded spherical occiput (zero sharp back corners from any angle!)
            _box(-1.92, 1.92, 16.16, 18.64, -10.62, -10.08, "face_gold"),
            _box(-1.44, 1.44, 16.44, 18.38, -10.12,  -9.74, "face_gold"),
            # Smoothly curved forehead brow bevel (seamlessly blends into arched crown!)
            _box(-2.06, 2.06, 18.28, 18.94, -14.10, -13.54, "brow_gold"),
            _box(-2.34, 2.34, 18.32, 18.68, -13.94, -13.52, "brow_gold"),
            # Central golden bridge
            _box(-0.88, 0.88, 17.34, 18.30, -14.12, -13.50, "face_bridge"),
            # Soft rounded cheek-front contours tapering inward toward mouth corners
            _box(-2.22, -1.12, 16.08, 17.38, -13.98, -13.44, "face_cheek_front"),
            _box( 1.12,  2.22, 16.08, 17.38, -13.98, -13.44, "face_cheek_front"),
            _box(-1.88, -1.08, 15.70, 16.12, -13.90, -13.46, "face_cheek"),
            _box( 1.08,  1.88, 15.70, 16.12, -13.90, -13.46, "face_cheek"),
        ])
    else:
        # Option C · Athletic Hero Sculpt: flush 45-deg beveled skull + seamless aerodynamic cheekbone sweep!
        head_cubes.extend([
            # Sleek rounded cranium
            _box(-2.46, 2.46, 16.28, 18.38, -13.54, -10.72, "face_gold"),
            _box(-1.86, 1.86, 15.78, 18.98, -13.68, -10.56, "face_gold"),
            _box(-1.54, 1.54, 18.92, 19.26, -13.42, -10.84, "crown_gold"),
            # Exact flush 45-deg temple & lower-jawline bevels (zero overhang!)
            _chamfer_z(2.46, 18.96, 0.60, -13.58, -10.70, "face_gold",  +1, +1),
            _chamfer_z(2.46, 18.96, 0.60, -13.58, -10.70, "face_gold",  -1, +1),
            _chamfer_z(2.46, 15.78, 0.54, -13.46, -10.80, "face_cheek", +1, -1),
            _chamfer_z(2.46, 15.78, 0.54, -13.46, -10.80, "face_cheek", -1, -1),
            _box(-1.82, 1.82, 15.66, 16.05, -13.50, -10.84, "face_cheek"),
            # Rounded occiput
            _box(-1.98, 1.98, 16.10, 18.68, -10.68, -10.12, "face_gold"),
            _box(-1.52, 1.52, 16.36, 18.42, -10.16,  -9.78, "face_gold"),
            # Crisp chamfered brow shelf
            _box(-2.16, 2.16, 18.28, 18.96, -14.14, -13.54, "brow_gold"),
            _box(-2.38, 2.38, 18.32, 18.70, -13.96, -13.52, "brow_gold"),
            # Central golden bridge
            _box(-0.88, 0.88, 17.34, 18.30, -14.12, -13.50, "face_bridge"),
            # Tapered front cheeks
            _box(-2.22, -1.14, 16.02, 17.38, -14.00, -13.44, "face_cheek_front"),
            _box( 1.14,  2.22, 16.02, 17.38, -14.00, -13.44, "face_cheek_front"),
            _box(-1.90, -1.10, 15.70, 16.08, -13.92, -13.46, "face_cheek"),
            _box( 1.10,  1.90, 15.70, 16.08, -13.92, -13.46, "face_cheek"),
        ])

    # Shared APPROVED v5 2-Step Tapered Feline Snout (with subtle edge rounding on opt_a/b/c!)
    snout_round = variant != "v5"
    if snout_round:
        head_cubes.extend([
            # Smoothly beveled sloped golden nose bridge (narrower top crest softens sharp bridge edges!)
            _box(-0.78, 0.78, 16.94, 17.88, -15.52, -13.96, "muzzle_bridge", [15.5, 0.0, 0.0], [0.0, 17.80, -14.06]),
            _box(-0.56, 0.56, 17.42, 17.98, -15.42, -14.02, "muzzle_bridge", [15.5, 0.0, 0.0], [0.0, 17.82, -14.06]),
            # Step 1 base muzzle golden sides (compact, hugged tightly by tear marks!)
            _box(-1.08, 1.08, 16.36, 17.44, -14.84, -13.86, "face_gold"),
            # Step 2 tapered front muzzle golden core (chamfered corners!)
            _box(-0.84, 0.84, 16.46, 17.08, -15.46, -14.66, "face_gold"),
            # Tight tapered creamy-white upper lip w/ subtly rounded front cheek-pads!
            _box(-0.78, 0.78, 15.98, 16.48, -15.58, -14.68, "muzzle_white"),
            _box(-0.88, 0.88, 16.02, 16.42, -15.48, -14.66, "muzzle_white"),
            _box(-1.04, 1.04, 16.00, 16.36, -14.82, -13.92, "muzzle_white"),
        ])
    else:
        head_cubes.extend([
            _box(-0.82, 0.82, 16.92, 17.90, -15.52, -13.96, "muzzle_bridge", [15.5, 0.0, 0.0], [0.0, 17.82, -14.06]),
            _box(-1.08, 1.08, 16.34, 17.46, -14.84, -13.86, "face_gold"),
            _box(-0.84, 0.84, 16.46, 17.12, -15.50, -14.66, "face_gold"),
            _box(-0.86, 0.86, 15.98, 16.48, -15.58, -14.68, "muzzle_white"),
            _box(-1.04, 1.04, 16.00, 16.36, -14.82, -13.92, "muzzle_white"),
        ])

    head_cubes.extend([
        # Hollow U-shaped jet-black upper lip rim (cleanly staggered, zero coplanar overlaps — leaves pink palate open!)
        _box(-0.79,  0.79, 15.90, 16.01, -15.54, -15.27, "mouth_lip"),   # Front upper lip border
        _box(-0.83, -0.64, 15.91, 16.00, -15.26, -14.67, "mouth_lip"),   # Right front side lip
        _box( 0.64,  0.83, 15.91, 16.00, -15.26, -14.67, "mouth_lip"),   # Left front side lip
        _box(-1.02, -0.68, 15.89, 16.02, -14.65, -13.78, "mouth_lip"),   # Right rear cheek lip
        _box( 0.68,  1.02, 15.89, 16.02, -14.65, -13.78, "mouth_lip"),   # Left rear cheek lip
        # Crisp jet-black trapezoid nose pad + center philtrum split
        _box(-0.58, 0.58, 16.64, 16.96, -15.66, -15.34, "nose_black"),
        _box(-0.36, 0.36, 16.48, 16.68, -15.64, -15.38, "nose_black"),
        _box(-0.13, 0.13, 15.99, 16.52, -15.66, -15.40, "nose_black"),
        # Handcrafted open 3D inner mouth: ridged coral upper palate, pink upper gum arch & deep shadowed crimson throat!
        _box(-0.61, 0.61, 16.08, 16.30, -15.14, -13.10, "mouth_palate"),
        _box(-0.63, 0.63, 15.99, 16.14, -15.22, -14.92, "gum_pink"),
        _box(-0.59, 0.59, 15.56, 16.26, -13.36, -12.42, "mouth_throat"),
        # Under-skull rear throat cushion belongs on `head` behind jaw hinge (Z > -13.10) so opening jaw never lifts white blocks into throat!
        _box(-1.58, 1.58, 15.34, 15.76, -13.06, -10.80, "throat_cream"),
    ])
    # 4 delicate sculpted upper front incisors (separate tiny enamel teeth between the giant upper canines!)
    for ix in (-0.27, -0.095, 0.095, 0.27):
        head_cubes.append(_box(
            ix - 0.052, ix + 0.052, 15.84, 16.03, -15.16, -15.05,
            "tooth_ivory", [-6.0, 0.0, 0.0], [ix, 16.00, -15.10],
        ))

    # Shared APPROVED fierce 2:1 amber eyes, flush black tear stripes, animated lids/pupils/brows & canines
    brow_bones = []
    eye_bones = []
    for s, tag in ((1, "l"), (-1, "r")):
        head_cubes.append(_box(s * 0.16, s * 0.46, 16.50, 16.67, -15.61, -15.36, "nostril_pit"))
        head_cubes.append(_box(
            s * 0.90, s * 1.18, 15.86, 17.44, -14.48, -14.10, "tear_mark",
            [-12.0, 0.0, 0.0], [s * 1.04, 16.65, -14.29],
        ))
        temple_x = 2.46 if variant == "v5" else 2.38
        head_cubes.append(_box(s * 2.12, s * temple_x, 17.34, 18.31, -14.03, -13.48, "face_gold"))
        head_cubes.append(_box(s * 0.89, s * 2.13, 18.14, 18.28, -14.09, -13.66, "eye_liner"))
        head_cubes.append(_box(s * 0.89, s * 2.13, 17.40, 17.52, -14.07, -13.68, "eye_liner"))
        head_cubes.append(_box(s * 1.98, s * 2.14, 17.50, 18.16, -14.04, -13.70, "eye_liner"))
        head_cubes.append(_box(s * 0.91, s * 2.00, 17.51, 18.15, -13.86, -13.56, "eye_socket"))
        head_cubes.append(_box(s * 0.93, s * 1.99, 17.52, 18.14, -14.01, -13.71, "eye_amber"))

        pupil_piv = [s * 1.44, 17.83, -14.00]
        eye_bones.append({
            "name": f"pupil_{tag}", "parent": "head", "pivot": pupil_piv,
            "cubes": [
                _box(s * 1.24, s * 1.62, 17.56, 18.10, -14.04, -13.92, "eye_pupil"),
                _box(s * 1.48, s * 1.66, 17.90, 18.08, -14.06, -13.96, "eye_glint"),
            ],
        })
        lid_piv = [s * 1.46, 18.24, -14.00]
        eye_bones.append({
            "name": f"lid_{tag}", "parent": "head", "pivot": lid_piv,
            "cubes": [_box(s * 0.91, s * 2.11, 18.20, 18.58, -14.08, -13.86, "eye_lid")],
        })
        brow_piv = [s * 1.50, 18.56, -13.92]
        bw_outer = 2.38 if variant == "v5" else 2.26
        brow_bones.append({
            "name": f"brow_{tag}", "parent": "head", "pivot": brow_piv,
            "cubes": [_box(s * 0.90, s * bw_outer, 18.30, 18.66, -14.16, -13.56, "brow_gold")],
        })

        # HERO UPPER CANINE FANG (Continuous 4-segment spline-curved conical feline dagger via `_axis_seg`, 45-deg diamond cross-section!)
        # Zero stair-step jogs, zero blocky flat front! Cleanly sealed inside closed chin at jaw=0 deg, dramatic 0.78 px curve when open!
        fx, fz = s * 0.54, -14.90
        head_cubes.append(_box(fx - 0.14, fx + 0.14, 16.06, 16.24, fz - 0.14, fz + 0.14, "gum_pink"))
        u_pts = [
            [fx,             16.18, fz],
            [fx,             15.94, fz - 0.03],
            [fx - s * 0.01,  15.72, fz + 0.02],
            [fx - s * 0.02,  15.55, fz + 0.10],
            [fx - s * 0.025, 15.44, fz + 0.18],
        ]
        _axis_seg(head_cubes, u_pts[0], u_pts[1], 0.22, 0.24, "fang_base",   pad0=0.04, pad1=0.03, roll_deg=45.0)
        _axis_seg(head_cubes, u_pts[1], u_pts[2], 0.17, 0.18, "fang_mid",    pad0=0.03, pad1=0.03, roll_deg=45.0)
        _axis_seg(head_cubes, u_pts[2], u_pts[3], 0.12, 0.12, "fang_mid",    pad0=0.03, pad1=0.02, roll_deg=45.0)
        _axis_seg(head_cubes, u_pts[3], u_pts[4], 0.065, 0.065, "tooth_ivory", pad0=0.02, pad1=0.01, roll_deg=45.0)

        # Upper lateral gum ridge + sculpted carnassial shear teeth
        head_cubes.append(_box(s * 0.54, s * 0.69, 15.96, 16.12, -14.66, -13.68, "gum_pink"))
        for cz_p, ch_p in ((-14.48, 0.22), (-14.16, 0.26), (-13.86, 0.19)):
            _axis_seg(
                head_cubes,
                [s * 0.58, 16.02, cz_p], [s * 0.58, 16.00 - ch_p, cz_p + 0.04],
                0.11, 0.14, "fang_mid", pad0=0.02, pad1=0.01, roll_deg=45.0,
            )

    # ------------------------------------------------------------------
    # 3. DELICATE TAPERED CREAMY-WHITE CHIN & HANDCRAFTED OPEN 3D LOWER JAW + INTERLOCKING FANGS
    # ------------------------------------------------------------------
    jaw_piv = [0.0, 15.84, -13.10]
    jaw_cubes = [
        # Lower chin outer body (strictly forward of jaw hinge Z <= -13.06 so opening jaw never pushes blocks up into throat!)
        _box(-0.68, 0.68, 15.45, 15.81, -15.28, -14.09, "chin_white"),
        _box(-0.96, 0.96, 15.42, 15.79, -14.42, -13.06, "chin_white"),
        # Hollow U-shaped jet-black lower lip trim (outer rim ONLY, cleanly staggered — leaves entire pink mouth floor & tongue open!)
        _box(-0.66,  0.66, 15.80, 15.91, -15.27, -15.11, "mouth_lip"),   # Front lower lip rim
        _box(-0.70, -0.54, 15.79, 15.89, -15.09, -14.13, "mouth_lip"),   # Right lower lip rim
        _box( 0.54,  0.70, 15.79, 15.89, -15.09, -14.13, "mouth_lip"),   # Left lower lip rim
        _box(-0.88, -0.60, 15.77, 15.88, -14.11, -13.18, "mouth_lip"),   # Right rear cheek corner
        _box( 0.60,  0.88, 15.77, 15.88, -14.11, -13.18, "mouth_lip"),   # Left rear cheek corner
        # Rich open rose-coral inner mouth floor, lower gum arch & deep shadowed back-of-mouth throat floor!
        _box(-0.56, 0.56, 15.73, 15.84, -15.08, -13.40, "mouth_floor"),
        _box(-0.52, 0.52, 15.78, 15.895, -15.14, -14.93, "gum_pink"),
        _box(-0.62, 0.62, 15.74, 15.87, -13.66, -13.08, "mouth_throat"),
    ]
    if snout_round:
        # Soft rounded sub-chin bevel so chin bottom isn't a sharp flat slab from low angles
        jaw_cubes.append(_box(-0.52, 0.52, 15.36, 15.48, -15.16, -14.08, "chin_white"))
    # 4 delicate sculpted lower front incisors
    for ix in (-0.21, -0.072, 0.072, 0.21):
        jaw_cubes.append(_box(
            ix - 0.044, ix + 0.044, 15.82, 15.98, -15.16, -15.06,
            "tooth_ivory", [8.0, 0.0, 0.0], [ix, 15.84, -15.11],
        ))
    for s in (1, -1):
        # HERO LOWER CANINE FANG (Continuous 4-segment spline-curved conical fang interlocking cleanly inside & ahead of upper fang!)
        lx, lz = s * 0.41, -15.04
        jaw_cubes.append(_box(lx - 0.12, lx + 0.12, 15.72, 15.86, lz - 0.12, lz + 0.12, "gum_pink"))
        l_pts = [
            [lx,             15.76, lz],
            [lx,             15.98, lz - 0.02],
            [lx - s * 0.01,  16.16, lz + 0.03],
            [lx - s * 0.02,  16.30, lz + 0.10],
            [lx - s * 0.02,  16.40, lz + 0.17],
        ]
        _axis_seg(jaw_cubes, l_pts[0], l_pts[1], 0.19, 0.21, "fang_base",   pad0=0.04, pad1=0.03, roll_deg=45.0)
        _axis_seg(jaw_cubes, l_pts[1], l_pts[2], 0.145, 0.155, "fang_mid",  pad0=0.03, pad1=0.03, roll_deg=45.0)
        _axis_seg(jaw_cubes, l_pts[2], l_pts[3], 0.10, 0.10, "fang_mid",    pad0=0.03, pad1=0.02, roll_deg=45.0)
        _axis_seg(jaw_cubes, l_pts[3], l_pts[4], 0.055, 0.055, "tooth_ivory", pad0=0.02, pad1=0.01, roll_deg=45.0)

        # Lower lateral gum ridge + sculpted carnassial shear teeth
        jaw_cubes.append(_box(s * 0.44, s * 0.58, 15.78, 15.90, -14.72, -13.68, "gum_pink"))
        for cz_p, ch_p in ((-14.52, 0.19), (-14.20, 0.22)):
            _axis_seg(
                jaw_cubes,
                [s * 0.50, 15.86, cz_p], [s * 0.50, 15.88 + ch_p, cz_p + 0.03],
                0.095, 0.12, "fang_mid", pad0=0.02, pad1=0.01, roll_deg=45.0,
            )

    tongue_piv = [0.0, 15.86, -13.38]
    tongue_cubes = [
        _box(-0.38, 0.38, 15.80, 15.95, -14.48, -13.32, "tongue_pink"),
        _box(-0.32, 0.32, 15.82, 15.96, -14.84, -14.38, "tongue_pink", [4.0, 0.0, 0.0], [0.0, 15.89, -14.42]),
        _box(-0.22, 0.22, 15.82, 15.93, -15.04, -14.76, "tongue_pink", [10.0, 0.0, 0.0], [0.0, 15.88, -14.80]),
    ]

    ear_bones = _build_ears(variant)
    carry_bone = {"name": "carry", "parent": "head", "pivot": [0.0, 15.76, -15.05], "cubes": []}

    return [
        {"name": "neck_base",  "parent": "chest",      "pivot": p_n0,     "cubes": neck_base_cubes},
        {"name": "neck_upper", "parent": "neck_base",  "pivot": p_n1,     "cubes": neck_upper_cubes},
        {"name": "head",       "parent": "neck_upper", "pivot": head_piv, "cubes": head_cubes},
        *brow_bones,
        *eye_bones,
        *ear_bones,
        {"name": "jaw",        "parent": "head",       "pivot": jaw_piv,  "cubes": jaw_cubes},
        {"name": "tongue",     "parent": "jaw",        "pivot": tongue_piv, "cubes": tongue_cubes},
        carry_bone,
    ]


def build_bones(variant="v5"):
    """Build the full 39-bone African Cheetah model for the requested variation (v5 / opt_a / opt_b / opt_c)."""
    waist_piv = [0.0, 13.55, 1.80]
    chest_piv = [0.0, 13.55, -2.20]
    hips_piv  = [0.0, 13.65, 5.10]

    # ------------------------------------------------------------------
    # A. MULTI-SEGMENT SPRING-SPINE TORSO (v5 Original vs Octagonal/Circular Rounded Variations!)
    # ------------------------------------------------------------------
    if variant == "v5":
        waist_cubes = [
            _box(-2.46, 2.46, 11.46, 14.92, -2.95, 5.75, "coat_flank"),
            _box(-2.06, 2.06, 14.69, 15.49, -2.85, 5.65, "coat_dorsal"),
            _box(-1.38, 1.38, 15.27, 15.73, -2.65, 5.45, "coat_dorsal"),
            _box(-2.06, 2.06, 10.55, 11.75, -3.15, 1.35, "belly_cream", [12.0, 0.0, 0.0], [0.0, 11.20, -0.90]),
            _box(-1.88, 1.88, 11.15, 12.15,  0.95, 5.55, "belly_cream", [5.0,  0.0, 0.0], [0.0, 11.65,  3.25]),
        ]
        chest_cubes = [
            _box(-3.06, 3.06, 10.15, 14.97, -8.55, -1.75, "coat_chest"),
            _box(-2.48, 2.48,  9.25, 10.65, -8.25, -2.55, "belly_cream", [-6.0, 0.0, 0.0], [0.0, 9.95, -5.40]),
            _box(-2.36, 2.36,  9.85, 11.05, -4.10, -1.55, "belly_cream", [14.0, 0.0, 0.0], [0.0, 10.45, -2.80]),
            _box(-2.68, 2.68, 10.10, 14.65, -9.45, -7.75, "coat_chest"),
            _box(-2.06, 2.06,  9.72, 13.92, -9.85, -8.35, "throat_cream", [-14.0, 0.0, 0.0], [0.0, 11.82, -9.10]),
            _box(-2.52, 2.52, 14.74, 15.55, -8.65, -1.85, "coat_dorsal"),
            _box(-1.66, 1.66, 15.33, 15.86, -8.45, -2.00, "coat_dorsal", [-2.0, 0.0, 0.0], [0.0, 15.59, -5.22]),
        ]
        for s in (1, -1):
            chest_cubes.append(_box(
                s * 2.52, s * 3.16, 11.55, 14.85, -8.15, -5.45, "coat_shoulder",
                [-8.0, 0.0, s * 2.0], [s * 2.84, 13.20, -6.80],
            ))
        hips_cubes = [
            _box(-2.82, 2.82, 11.35, 14.96, 4.45, 10.65, "coat_hips"),
            _box(-2.36, 2.36, 14.68, 15.46, 4.55, 9.65, "coat_dorsal", [-4.0, 0.0, 0.0], [0.0, 15.08, 7.10]),
            _box(-1.58, 1.58, 15.18, 15.66, 4.65, 8.95, "coat_dorsal", [-5.0, 0.0, 0.0], [0.0, 15.42, 6.80]),
            _box(-2.22, 2.22, 11.95, 14.78, 9.75, 12.25, "coat_hips", [-20.0, 0.0, 0.0], [0.0, 13.45, 11.00]),
            _box(-1.54, 1.54, 13.95, 15.05, 8.85, 11.95, "coat_dorsal", [-24.0, 0.0, 0.0], [0.0, 14.52, 10.40]),
            _box(-1.82, 1.82, 11.15, 11.85, 4.75, 8.95, "belly_cream", [-4.0, 0.0, 0.0], [0.0, 11.50, 6.85]),
        ]
    else:
        # Rounded / circular-bevel athletic torso for opt_a (soft chamfer), opt_b (full round), opt_c (sculpted muscle!)
        extra_round = variant in ("opt_b", "opt_c")

        # WAIST: Octagonal / circular slim greyhound loin (NO sharp upper or lower side edges!)
        waist_cubes = [
            # Wide middle cylinder band
            _box(-2.52, 2.52, 12.14, 14.22, -2.92, 5.72, "coat_flank"),
            # Narrower full-height inner core (tucked in by 0.72 px on top/bottom for flush 45-deg chamfers!)
            _box(-1.82, 1.82, 11.46, 14.92, -2.95, 5.75, "coat_flank"),
            _box(-1.68, 1.68, 14.74, 15.44, -2.85, 5.65, "coat_dorsal"),
            _box(-1.14, 1.14, 15.26, 15.72, -2.65, 5.45, "coat_dorsal"),
            # Smoothly rounded tucked greyhound underbelly
            _box(-1.74, 1.74, 10.60, 11.68, -3.15, 1.35, "belly_cream", [12.0, 0.0, 0.0], [0.0, 11.14, -0.90]),
            _box(-1.60, 1.60, 11.18, 12.10,  0.95, 5.55, "belly_cream", [5.0,  0.0, 0.0], [0.0, 11.64,  3.25]),
        ]
        if extra_round:
            waist_cubes.append(_box(-1.20, 1.20, 10.44, 11.02, -2.85, 1.15, "belly_cream", [12.0, 0.0, 0.0], [0.0, 10.74, -0.85]))
            waist_cubes.append(_box(-1.12, 1.12, 11.00, 11.46,  1.05, 5.25, "belly_cream", [5.0,  0.0, 0.0], [0.0, 11.24,  3.15]))
            # Exact flush 45-deg bevel strips rounding upper & lower waist barrel — ZERO overhang!
            for s in (1, -1):
                waist_cubes.append(_chamfer_z(2.52, 14.92, 0.70, -2.86, 5.64, "coat_flank", s, +1))
                waist_cubes.append(_chamfer_z(2.52, 11.46, 0.68, -2.84, 5.62, "coat_flank", s, -1))
        else:
            # Soft Minecraft chamfer step for Option A
            waist_cubes.append(_box(-2.18, 2.18, 11.62, 14.76, -2.90, 5.70, "coat_flank"))

        # CHEST: Rounded deep greyhound ribcage + smooth front prow (eliminates boxy corner shelves!)
        chest_cubes = [
            # Full width mid-ribcage band
            _box(-3.08, 3.08, 11.06, 14.08, -8.38, -1.92, "coat_chest"),
            # Narrower full-height inner ribcage core (tucked 0.88 px from outer wall -> exact flush 45-deg bevels!)
            _box(-2.22, 2.22, 10.14, 14.96, -8.56, -1.74, "coat_chest"),
            # Smooth rounded withers spine cap
            _box(-1.98, 1.98, 14.78, 15.50, -8.55, -1.86, "coat_dorsal"),
            _box(-1.34, 1.34, 15.32, 15.84, -8.35, -2.02, "coat_dorsal", [-2.0, 0.0, 0.0], [0.0, 15.58, -5.18]),
            # Smoothly rounded keel sternum & upward ribcage-to-waist taper
            _box(-2.12, 2.12,  9.38, 10.62, -8.20, -2.55, "belly_cream", [-6.0, 0.0, 0.0], [0.0, 10.00, -5.38]),
            _box(-1.52, 1.52,  9.14,  9.64, -7.85, -2.85, "belly_cream", [-6.0, 0.0, 0.0], [0.0,  9.40, -5.35]),
            _box(-2.06, 2.06,  9.88, 11.02, -4.10, -1.55, "belly_cream", [14.0, 0.0, 0.0], [0.0, 10.45, -2.82]),
            # Rounded front chest prow & tapered creamy brisket
            _box(-2.38, 2.38, 10.46, 14.34, -9.38, -7.85, "coat_chest"),
            _box(-1.82, 1.82,  9.80, 13.86, -9.80, -8.35, "throat_cream", [-14.0, 0.0, 0.0], [0.0, 11.83, -9.08]),
        ]
        if not extra_round:
            # Soft stepped Minecraft chamfer for Option A
            chest_cubes.append(_box(-2.68, 2.68, 10.42, 14.68, -8.46, -1.84, "coat_chest"))
        if variant == "opt_c":
            # Subtle sculpted nape-to-withers dorsal scruff flow (sleek, NEVER a hunch!)
            chest_cubes.append(_box(-0.92, 0.92, 15.64, 16.06, -8.25, -4.65, "neck_scruff", [-4.0, 0.0, 0.0], [0.0, 15.85, -6.45]))
        for s in (1, -1):
            # Rounded athletic shoulder contour (soft bevel, zero blocky corner!)
            chest_cubes.append(_box(
                s * 2.54, s * 3.16, 11.68, 14.12, -8.05, -5.55, "coat_shoulder",
                [-8.0, 0.0, s * 4.0], [s * 2.85, 12.90, -6.80],
            ))
            if extra_round:
                # Exact flush 45-deg bevels rounding upper & lower chest barrel — ZERO poking corners!
                chest_cubes.append(_chamfer_z(3.08, 14.96, 0.88, -8.32, -1.98, "coat_chest", s, +1))
                chest_cubes.append(_chamfer_z(3.08, 10.14, 0.90, -8.22, -2.18, "coat_chest", s, -1))

        # HIPS: Smooth rounded athletic croup & sculpted haunches (zero sharp rear box corners!)
        hips_cubes = [
            _box(-2.86, 2.86, 12.10, 14.18, 4.65, 10.25, "coat_hips"),
            _box(-2.12, 2.12, 11.36, 14.95, 4.45, 10.60, "coat_hips"),
            _box(-1.96, 1.96, 14.74, 15.42, 4.55,  9.65, "coat_dorsal", [-4.0, 0.0, 0.0], [0.0, 15.08, 7.10]),
            _box(-1.30, 1.30, 15.20, 15.64, 4.65,  8.95, "coat_dorsal", [-5.0, 0.0, 0.0], [0.0, 15.42, 6.80]),
            # Softly curved rear rump dome flowing smoothly into tail root
            _box(-2.02, 2.02, 12.06, 14.66, 9.80, 12.18, "coat_hips",   [-20.0, 0.0, 0.0], [0.0, 13.38, 11.00]),
            _box(-1.54, 1.54, 12.42, 14.26, 11.35, 12.52, "coat_hips",  [-26.0, 0.0, 0.0], [0.0, 13.35, 11.94]),
            _box(-1.30, 1.30, 13.98, 15.02,  8.85, 11.90, "coat_dorsal", [-24.0, 0.0, 0.0], [0.0, 14.50, 10.38]),
            _box(-1.62, 1.62, 11.16, 11.82,  4.75,  8.95, "belly_cream", [-4.0,  0.0, 0.0], [0.0, 11.50,  6.85]),
        ]
        if extra_round:
            for s in (1, -1):
                # Exact flush 45-deg croup & lower-hip bevels!
                hips_cubes.append(_chamfer_z(2.86, 14.95, 0.76, 4.68, 10.18, "coat_hips", s, +1))
                hips_cubes.append(_chamfer_z(2.86, 11.36, 0.74, 4.74, 9.95,  "coat_hips", s, -1))
        else:
            hips_cubes.append(_box(-2.50, 2.50, 11.64, 14.70, 4.55, 10.42, "coat_hips"))

    # ------------------------------------------------------------------
    # B. HEAVY 6-BONE COUNTERBALANCE RUDDER TAIL (Square in v5 -> Smooth Cylindrical Tube in opt_b/opt_c!)
    # ------------------------------------------------------------------
    tail_pts = [
        [0.0, 13.85, 11.85],
        [0.0, 11.55, 14.85],
        [0.0,  8.65, 17.55],
        [0.0,  6.05, 20.35],
        [0.0,  4.35, 23.35],
        [0.0,  3.85, 26.45],
        [0.0,  4.55, 29.35],
    ]
    tail_dims = [
        (2.22, 2.24, "tail_gold"),
        (2.04, 2.10, "tail_gold"),
        (1.94, 2.04, "tail_gold"),
        (1.88, 2.02, "tail_ring_dark"),
        (1.84, 2.04, "tail_ring_light"),
        (1.74, 1.94, "tail_tip_white"),
    ]
    seg_fn = (
        _oct_axis_seg if variant == "opt_b"
        else (_rounded_axis_seg if variant == "opt_c" else _axis_seg)
    )
    tail_bones = []
    for i in range(6):
        t_cubes = []
        w, h, part = tail_dims[i]
        p0, p1 = tail_pts[i], tail_pts[i + 1]
        if i == 3:
            mid = [(p0[k] + p1[k]) * 0.5 for k in range(3)]
            seg_fn(t_cubes, p0, mid, w, h, "tail_ring_dark",  pad0=0.50, pad1=0.20)
            seg_fn(t_cubes, mid, p1, w * 0.98, h * 0.99, "tail_ring_light", pad0=0.18, pad1=0.48)
        elif i == 4:
            mid = [(p0[k] + p1[k]) * 0.5 for k in range(3)]
            seg_fn(t_cubes, p0, mid, w, h, "tail_ring_dark",  pad0=0.48, pad1=0.20)
            seg_fn(t_cubes, mid, p1, w * 0.98, h * 0.99, "tail_ring_light", pad0=0.18, pad1=0.48)
        elif i == 5:
            mid = [p0[k] + (p1[k] - p0[k]) * 0.36 for k in range(3)]
            seg_fn(t_cubes, p0, mid, w * 1.02, h * 1.02, "tail_ring_dark", pad0=0.46, pad1=0.18)
            seg_fn(t_cubes, mid, p1, w * 0.96, h * 0.96, "tail_tip_white", pad0=0.16, pad1=0.22)
        else:
            seg_fn(t_cubes, p0, p1, w, h, part, pad0=0.50, pad1=0.50)
        tail_bones.append({
            "name": f"tail_{i + 1}",
            "parent": "hips" if i == 0 else f"tail_{i}",
            "pivot": p0,
            "cubes": t_cubes,
        })

    # ------------------------------------------------------------------
    # C. LONG ATHLETIC SPRINTER FORELIMBS & HIND LEGS (Rounded Muscle Contours on Stage 2 variants!)
    # ------------------------------------------------------------------
    paw_round = variant != "v5"
    lseg = (
        _oct_limb_seg if variant == "opt_b"
        else (_rounded_limb_seg if variant == "opt_c" else _limb_seg)
    )

    leg_bones = []
    for s, tag in ((1, "fl"), (-1, "fr")):
        cx = s * 2.26
        sh_piv  = [cx, 13.10, -7.25]
        elb_piv = [cx - s * 0.04, 8.65, -6.10]
        wr_piv  = [cx - s * 0.08, 1.56, -6.92]

        u_cubes = []
        lseg(u_cubes, sh_piv, elb_piv, 2.12, 2.68, "leg_upper", pad0=0.78, pad1=0.58)
        _limb_seg(u_cubes, sh_piv, elb_piv, 1.74, 1.98, "coat_shoulder", pad0=0.44, pad1=0.26, x_off=s * 0.18, z_off=0.26)

        l_cubes = []
        mid_f = [(elb_piv[k] + wr_piv[k]) * 0.5 for k in range(3)]
        lseg(l_cubes, elb_piv, mid_f, 1.82, 2.04, "leg_lower", pad0=0.60, pad1=0.38)
        lseg(l_cubes, mid_f,   wr_piv, 1.54, 1.66, "leg_cream", pad0=0.36, pad1=0.46)

        p_cubes, claw_bone = _build_cheetah_paw(wr_piv[0], wr_piv[2], is_front=True, s_side=s, tag=tag, rounded=paw_round)
        leg_bones.extend([
            {"name": f"leg_{tag}_1",   "parent": "chest",        "pivot": sh_piv,  "cubes": u_cubes},
            {"name": f"leg_{tag}_2",   "parent": f"leg_{tag}_1", "pivot": elb_piv, "cubes": l_cubes},
            {"name": f"leg_{tag}_paw", "parent": f"leg_{tag}_2", "pivot": wr_piv,  "cubes": p_cubes},
            claw_bone,
        ])

    for s, tag in ((1, "bl"), (-1, "br")):
        cx = s * 2.24
        hip_piv  = [cx, 13.05, 8.35]
        knee_piv = [cx - s * 0.04, 8.55, 6.75]
        hock_piv = [cx - s * 0.06, 5.05, 10.15]
        ank_piv  = [cx - s * 0.08, 1.48, 9.65]

        t_cubes = []
        lseg(t_cubes, hip_piv, knee_piv, 2.34, 3.55, "leg_upper", pad0=0.84, pad1=0.60)
        _limb_seg(t_cubes, hip_piv, knee_piv, 1.92, 2.55, "coat_hips", pad0=0.56, pad1=0.32, x_off=s * 0.20, z_off=0.45)

        g_cubes = []
        lseg(g_cubes, knee_piv, hock_piv, 1.82, 2.16, "leg_lower", pad0=0.60, pad1=0.54)
        _limb_seg(g_cubes, knee_piv, hock_piv, 1.38, 1.44, "leg_lower", pad0=0.22, pad1=0.46, z_off=0.42)

        m_cubes = []
        lseg(m_cubes, hock_piv, ank_piv, 1.50, 1.62, "leg_cream", pad0=0.50, pad1=0.46)

        p_cubes, claw_bone = _build_cheetah_paw(ank_piv[0], ank_piv[2], is_front=False, s_side=s, tag=tag, rounded=paw_round)
        leg_bones.extend([
            {"name": f"leg_{tag}_1",   "parent": "hips",         "pivot": hip_piv,  "cubes": t_cubes},
            {"name": f"leg_{tag}_2",   "parent": f"leg_{tag}_1", "pivot": knee_piv, "cubes": g_cubes},
            {"name": f"leg_{tag}_3",   "parent": f"leg_{tag}_2", "pivot": hock_piv, "cubes": m_cubes},
            {"name": f"leg_{tag}_paw", "parent": f"leg_{tag}_3", "pivot": ank_piv,  "cubes": p_cubes},
            claw_bone,
        ])

    return [
        {"name": "root",  "pivot": [0.0, 0.0, 0.0],    "cubes": []},
        {"name": "body",  "parent": "root",  "pivot": [0.0, 12.80, 0.50], "cubes": []},
        {"name": "waist", "parent": "body",  "pivot": waist_piv,          "cubes": waist_cubes},
        {"name": "chest", "parent": "waist", "pivot": chest_piv,          "cubes": chest_cubes},
        {"name": "hips",  "parent": "waist", "pivot": hips_piv,           "cubes": hips_cubes},
        *build_head_and_neck(variant),
        *tail_bones,
        *leg_bones,
    ]


STAGE1_PALETTES = {
    "clay_guides": {
        "coat_chest": "#D9CBB8", "coat_shoulder": "#D2C3AE", "coat_flank": "#D6C8B4",
        "coat_dorsal": "#CBBBA5", "coat_hips": "#D4C5B0", "coat_neck": "#DCCFBC",
        "neck_scruff": "#C6B49D", "belly_cream": "#EAE0D0", "throat_cream": "#EFE6D7",
        "face_gold": "#DDD0BD", "face_cheek": "#D8CAB6", "face_cheek_front": "#DDD0BD",
        "face_bridge": "#E1D5C3", "crown_gold": "#D4C5B0", "brow_gold": "#C9B79E",
        "muzzle_bridge": "#D9CBB8", "muzzle_white": "#F4EFE6", "chin_white": "#F1EBE1",
        "mouth_lip": "#3A312B", "nose_black": "#221E1C", "nostril_pit": "#120F0E",
        "tear_mark": "#221D1A", "ear_black": "#312A26", "ear_inner": "#EFE7DA",
        "eye_socket": "#2A221C", "eye_liner": "#1D1714", "eye_amber": "#E8A225",
        "eye_pupil": "#14100D", "eye_glint": "#FFF8E8", "eye_lid": "#CBBBA5",
        "mouth_palate": "#B96E68", "mouth_throat": "#6D3534", "mouth_floor": "#B56A64", "gum_pink": "#C66E6E",
        "tongue_pink": "#D98182", "fang_base": "#E6DEC8", "fang_mid": "#F3EEE0", "tooth_ivory": "#FCF9F0",
        "leg_upper": "#D5C6B2", "leg_lower": "#DCCFBC", "leg_cream": "#E7DDD0",
        "paw_cream": "#EBE2D5", "paw_toe": "#E3D9CA", "paw_pad": "#423934", "claw_cleat": "#2C2623",
        "claw_root": "#2E2621", "claw_tip": "#A8977E",
        "tail_gold": "#D6C7B2", "tail_ring_dark": "#4B413A", "tail_ring_light": "#EDE5D8", "tail_tip_white": "#F7F3EC",
    },
    "blockout_coat": {
        "coat_chest": "#E0A44B", "coat_shoulder": "#DB9C42", "coat_flank": "#E3AA52",
        "coat_dorsal": "#D2923A", "coat_hips": "#DF9F46", "coat_neck": "#E5AE58",
        "neck_scruff": "#C98934", "belly_cream": "#F3E5CA", "throat_cream": "#F6EBDA",
        "face_gold": "#E6AE56", "face_cheek": "#E2A64D", "face_cheek_front": "#E7B15B",
        "face_bridge": "#E9B662", "crown_gold": "#DB9D43", "brow_gold": "#D29138",
        "muzzle_bridge": "#E5AE57", "muzzle_white": "#F7EFE2", "chin_white": "#F5ECDD",
        "mouth_lip": "#261E19", "nose_black": "#1B1715", "nostril_pit": "#0E0B0A",
        "tear_mark": "#1B1613", "ear_black": "#221C18", "ear_inner": "#F4E9D6",
        "eye_socket": "#211912", "eye_liner": "#17120E", "eye_amber": "#F2A81E",
        "eye_pupil": "#120E0B", "eye_glint": "#FFFBF0", "eye_lid": "#D99C44",
        "mouth_palate": "#BD645E", "mouth_throat": "#6B2E2E", "mouth_floor": "#B8605A", "gum_pink": "#CC6A6A",
        "tongue_pink": "#E07D80", "fang_base": "#EBE2CC", "fang_mid": "#F7F2E5", "tooth_ivory": "#FFFDF7",
        "leg_upper": "#E0A34A", "leg_lower": "#E7B360", "leg_cream": "#F0DFC1",
        "paw_cream": "#F3E7D2", "paw_toe": "#EFE0C6", "paw_pad": "#2D2520", "claw_cleat": "#231D19",
        "claw_root": "#28201B", "claw_tip": "#B3A186",
        "tail_gold": "#E1A54C", "tail_ring_dark": "#231C18", "tail_ring_light": "#F2E6D2", "tail_tip_white": "#FAF6EE",
    },
}

VARIANT_META = {
    "v5":    {"label": "Original v5 (Saved)", "tag": "Crisp Voxel Baseline", "note": "Saved Stage 1 v5 baseline — crisp rectangular Minecraft voxel planes & approved 2-step tapered snout."},
    "opt_a": {"label": "Option A · Soft Chamfer", "tag": "Minecraft-Native Bevels + Cupped Ears", "note": "Softens sharp 90° skull, cheek, chest, waist & rump corners with clean stepped bevels + Style A Crisp Rounded Cup-Ears (most Minecraft-native)."},
    "opt_b": {"label": "Option B · True Circular", "tag": "45° Octagonal Cylinders + Real Cheetah Ears", "note": "Full 45°-chamfered circular skull, torso, 8-sided cylindrical limbs & rudder tail + Style B Real Cheetah Low-Profile Semicircular Ears."},
    "opt_c": {"label": "Option C · Athletic Hero", "tag": "45° Beveled Body + Scruff + Alert Hollow Cups", "note": "Sleek 45°-beveled cranium & athletic torso, subtle nape scruff flow, rounded limbs & Style C Sculpted Expressive Hollow Cup-Ears."},
}


def compute_bounds(bones):
    mn = [1e9, 1e9, 1e9]
    mx = [-1e9, -1e9, -1e9]
    n_cubes = 0
    for b in bones:
        for c in b.get("cubes", []):
            n_cubes += 1
            ox, oy, oz = c["origin"]
            sx, sy, sz = c["size"]
            corners = [
                [ox + dx, oy + dy, oz + dz]
                for dx in (0.0, sx) for dy in (0.0, sy) for dz in (0.0, sz)
            ]
            rot_deg = c.get("rotation")
            if rot_deg:
                px, py, pz = c.get("pivot", [0.0, 0.0, 0.0])
                rx, ry, rz = [math.radians(-rot_deg[0]), math.radians(rot_deg[1]), math.radians(-rot_deg[2])]
                cx, sx_ = math.cos(rx), math.sin(rx)
                cy, sy_ = math.cos(ry), math.sin(ry)
                cz, sz_ = math.cos(rz), math.sin(rz)
                rot_corners = []
                for x, y, z in corners:
                    x, y, z = x - px, y - py, z - pz
                    y, z = y * cx - z * sx_, y * sx_ + z * cx
                    x, z = x * cy + z * sy_, -x * sy_ + z * cy
                    x, y = x * cz - y * sz_, x * sz_ + y * cz
                    rot_corners.append([x + px, y + py, z + pz])
                corners = rot_corners
            for pt in corners:
                for k in range(3):
                    mn[k] = min(mn[k], pt[k])
                    mx[k] = max(mx[k], pt[k])
    return n_cubes, mn, mx


def verify_all():
    results = {}
    for v in VARIANTS:
        bones = build_bones(v)
        n_cubes, mn, mx = compute_bounds(bones)
        clashes = face_clashes(bones)
        print(f"[{v:5s}] bones={len(bones)} cubes={n_cubes:3d}/400  "
              f"size=({mx[2]-mn[2]:.2f} x {mx[1]-mn[1]:.2f} x {mx[0]-mn[0]:.2f} px = "
              f"{(mx[2]-mn[2])/16:.2f} x {(mx[1]-mn[1])/16:.2f} x {(mx[0]-mn[0])/16:.2f} b)  "
              f"minY={mn[1]:.3f}  clashes={len(clashes)}")
        for cl in clashes[:8]:
            print("   CLASH:", cl)
        results[v] = {
            "meta": VARIANT_META[v],
            "cube_count": n_cubes,
            "bone_count": len(bones),
            "clashes": len(clashes),
            "bounds_px": {"min": mn, "max": mx},
            "bones": bones,
        }
    return results


def export_stage2_json(out_path):
    results = verify_all()
    payload = {
        "name": "African Cheetah (Stage 2 — Detail Sculpt Variations)",
        "scale": MODEL_SCALE,
        "palettes": STAGE1_PALETTES,
        "variants": results,
    }
    Path(out_path).write_text(json.dumps(payload, separators=(",", ":")), encoding="utf-8")
    print(f"Wrote Stage 2 multi-variant JSON -> {out_path} ({Path(out_path).stat().st_size:,} bytes)")


def _hex_rgb(h):
    h = h.lstrip("#")
    return (float(int(h[0:2], 16)), float(int(h[2:4], 16)), float(int(h[4:6], 16)))


def _cell_spot(u, v, cell_u, cell_v, rad_min, rad_max, seed=0.0, keep_prob=0.92, oval_v=1.0):
    """Organic 2D staggered hex-jittered cellular spot mask -> returns spot strength 0..1 (solid core, soft 1-texel fur rim)."""
    best = 999.0
    best_r = rad_min
    gu0 = math.floor(u / cell_u)
    gv0 = math.floor(v / cell_v)
    s_int = int(seed)
    for dv in (-1, 0, 1):
        gv = gv0 + dv
        row_shift = 0.5 if (gv & 1) else 0.0
        for du in (-1, 0, 1):
            gu = gu0 + du
            h0 = hash3(gu + s_int * 13, gv - s_int * 7, s_int * 3 + 1)
            if h0 > keep_prob:
                continue
            h1 = hash3(gu * 3 + 4, gv * 5 - 1, s_int + 17)
            h2 = hash3(gu * 7 - 3, gv * 2 + 5, s_int + 31)
            h3 = hash3(gu * 11 + 1, gv * 9 + 2, s_int + 53)
            cu = (gu + row_shift + 0.20 + 0.60 * h1) * cell_u
            cv = (gv + 0.20 + 0.60 * h2) * cell_v
            r = rad_min + (rad_max - rad_min) * h3
            # Slight organic eccentricity per spot so spots feel painted, never geometric circles
            du_s = (u - cu)
            dv_s = (v - cv) / oval_v
            d = math.hypot(du_s, dv_s) / max(0.05, r)
            if d < best:
                best = d
                best_r = r
    if best <= 0.86:
        return 1.0
    if best <= 1.10:
        return 1.0 - smooth((best - 0.86) / 0.24)
    return 0.0


def _tail_center_y(z):
    """Approximate centerline Y of the 6-bone rudder tail for cylindrical surface unwrapping."""
    pts = (
        (11.85, 13.85), (14.85, 11.55), (17.55, 8.65),
        (20.35, 6.05), (23.35, 4.35), (26.45, 3.85), (29.35, 4.55),
    )
    if z <= pts[0][0]:
        return pts[0][1]
    for (z0, y0), (z1, y1) in zip(pts, pts[1:]):
        if z <= z1:
            t = (z - z0) / max(1e-4, z1 - z0)
            return y0 + (y1 - y0) * t
    return pts[-1][1]


def _make_cheetah_painter(look="classic"):
    """Authentic African Cheetah (Acinonyx jubatus) 3D model-space fur & spot painter ('classic' or rare 'king')."""
    # Sunlit Golden Grass Plains Cheetah palette (grounded in real photography + AI inspiration!)
    GOLD_DORSAL = (214.0, 146.0, 56.0)    # Rich warm golden-ochre along spine & crown
    GOLD_MID    = (232.0, 170.0, 74.0)    # Luminous savanna honey-gold flanks & shoulders
    GOLD_LIGHT  = (240.0, 194.0, 112.0)   # Warm sunlit buff lower flanks & lower limbs
    SCRUFF_GOLD = (204.0, 136.0, 50.0)    # Slightly deeper tawny nape scruff
    CREAM_BELLY = (246.0, 232.0, 204.0)   # Warm creamy ivory belly / throat / inner legs
    PURE_WHITE  = (251.0, 246.0, 236.0)   # Crisp ivory-white muzzle / chin / tail flag / ear spot
    SPOT_BLACK  = (26.0,  21.0,  18.0)    # Deep rich velvety charcoal-black spot core
    SPOT_RIM    = (74.0,  50.0,  28.0)    # Subtle warm dark-umber 1-texel fur rim on spots
    TEAR_BLACK  = (22.0,  17.0,  15.0)    # Iconic jet-black malar tear stripe
    EAR_BLACK   = (28.0,  22.0,  19.0)    # Deep black ear-back pinna
    EAR_INNER   = (244.0, 232.0, 210.0)   # Soft warm cream ear concha
    EAR_DEEP    = (162.0, 132.0, 102.0)   # Warm shaded hollow deep inside ear cup
    NOSE_BLACK  = (28.0,  24.0,  22.0)    # Leathery charcoal nose pad
    NOSE_SHEEN  = (56.0,  48.0,  44.0)    # Subtle dry-leather top bridge sheen
    EYE_LINER   = (20.0,  15.0,  12.0)
    EYE_BRIGHT  = (252.0, 190.0, 36.0)    # Glowing sunlit golden-amber inner iris
    EYE_AMBER   = (226.0, 142.0, 20.0)    # Rich warm amber mid iris
    EYE_LIMBAL  = (118.0,  64.0, 14.0)    # Deep burnt-amber outer iris edge
    EYE_PUPIL   = (16.0,  12.0,  10.0)
    EYE_GLINT   = (255.0, 253.0, 244.0)
    PALATE_PINK = (188.0, 102.0, 96.0)
    THROAT_DARK = (104.0,  46.0, 46.0)
    TONGUE_PINK = (224.0, 124.0, 128.0)
    TOOTH_IVORY = (248.0, 243.0, 230.0)
    PAW_PAD     = (44.0,  37.0,  33.0)
    CLAW_DARK   = (38.0,  32.0,  28.0)
    CLAW_TIP    = (118.0, 106.0, 92.0)

    is_king = (look == "king")

    def colour(box, face, px, py, pz):
        part = box.get("_part", "coat_flank")
        bone = box.get("_bone", "waist")

        # Fine directional fur grain (flows along body length Z / limb height Y)
        grain = fur_grain(px * 1.45, py * 1.45, pz * 1.05) * 0.055
        fine  = (hash3(math.floor(px * 3.0), math.floor(py * 3.0), math.floor(pz * 3.0)) - 0.5) * 0.045

        # Subtle baked form shading (softens underside crevices & boosts 3D readability in Minecraft lighting)
        ao = 1.0
        if face == "down":
            ao *= 0.87
        elif face == "up":
            ao *= 1.04

        # --------------------------------------------------------------
        # 1. EYES, LIDS, TEAR STRIPES, NOSE, MOUTH INTERIOR & CLAWS
        # --------------------------------------------------------------
        if part == "eye_amber":
            ex = 1.46 if px >= 0 else -1.46
            ey = 17.83
            nx = (px - ex) / 0.54
            ny = (py - ey) / 0.31
            r = math.hypot(nx * 0.92, ny * 1.05)
            col = mix((255.0, 206.0, 52.0), EYE_AMBER, smooth((r - 0.28) / 0.65))
            if r > 0.84:
                col = mix(col, EYE_LIMBAL, smooth((r - 0.84) / 0.26))
            if ny > 0.52:
                col = mix(col, EYE_LIMBAL, 0.38)  # Subtle upper brow cast shadow
            return col
        if part == "eye_pupil":
            return shade(EYE_PUPIL, 1.0 + fine * 0.3)
        if part == "eye_glint":
            return EYE_GLINT
        if part in ("eye_liner", "eye_socket"):
            return shade(EYE_LINER, 1.0 + fine * 0.4)
        if part == "eye_lid":
            return shade(GOLD_DORSAL, 0.96 + grain)
        if part == "tear_mark":
            return shade(TEAR_BLACK, 1.0 + fine * 0.8)
        if part == "nose_black":
            c = NOSE_SHEEN if face == "up" else NOSE_BLACK
            return shade(c, 0.96 + fine * 1.1)
        if part == "nostril_pit":
            return (14.0, 11.0, 10.0)
        if part == "mouth_lip":
            return shade((28.0, 22.0, 19.0), 1.0 + fine * 0.6)
        if part == "gum_pink":
            return shade((204.0, 102.0, 104.0), (0.94 if face == "down" else 1.02) + fine * 0.9)
        if part in ("mouth_palate", "mouth_floor"):
            # Subtle realistic ridged feline palate shading
            ridge = 0.05 * math.sin(pz * 9.0) if part == "mouth_palate" else 0.0
            return shade(PALATE_PINK, (0.92 if face == "down" else 1.0) + ridge + fine)
        if part == "mouth_throat":
            return shade(THROAT_DARK, 0.92 + fine)
        if part == "tongue_pink":
            c = shade(TONGUE_PINK, 1.05 if abs(px) > 0.13 else 0.91)  # Subtle center tongue groove
            return shade(c, 1.0 + fine * 0.8)
        if part == "fang_base":
            # Warm organic dentin-ivory at gum socket fading smoothly into enamel!
            return shade((234.0, 224.0, 198.0), 0.97 + fine * 0.25)
        if part == "fang_mid":
            # Gleaming pearly feline enamel with subtle glossy specular lift
            spec = 1.04 if face in ("north", "east", "west") else 0.96
            return shade((248.0, 244.0, 232.0), spec + fine * 0.2)
        if part == "tooth_ivory":
            return shade((255.0, 253.0, 245.0), 1.0 + fine * 0.15)
        if part == "paw_pad":
            return shade(PAW_PAD, 0.96 + fine * 1.4)
        if part == "claw_root":
            t = smooth((0.46 - py) / 0.28)
            return shade(mix(CLAW_DARK, (98.0, 84.0, 68.0), t * 0.55), 1.0 + fine * 0.8)
        if part == "claw_tip":
            t = smooth((0.30 - py) / 0.22)
            return shade(mix((128.0, 114.0, 96.0), (192.0, 178.0, 152.0), t * 0.72), 1.02 + fine * 0.6)
        if part == "claw_cleat":
            t = smooth((0.30 - py) / 0.22)
            return shade(mix(CLAW_DARK, CLAW_TIP, t * 0.45), 1.0 + fine)

        # --------------------------------------------------------------
        # 2. ICONIC CHEETAH EARS (Jet-Black Back + White "Follow-Me" Spot!)
        # --------------------------------------------------------------
        if part == "ear_black":
            # Back of ear: crisp bright creamy-white oval "follow-me" spot framed by jet-black rim!
            if pz > -11.72 and face in ("south", "up", "east", "west"):
                ex = (abs(px) - 1.94) / 0.34
                ey = (py - 19.56) / 0.32
                er = math.hypot(ex, ey)
                if er < 0.78:
                    return shade(PURE_WHITE, 0.98 + grain * 0.7)
                if er < 1.05:
                    f = smooth((er - 0.78) / 0.27)
                    return shade(mix(CREAM_BELLY, EAR_BLACK, f), 1.0 + grain * 0.5)
            # Subtle warm tawny-black tint right at the lower outer ear base
            base_t = smooth((19.12 - py) / 0.28)
            col = mix(EAR_BLACK, (78.0, 56.0, 36.0), base_t * 0.42)
            return shade(col, ao + grain * 0.7 + fine * 0.6)

        if part == "ear_inner":
            # Concave hollow shading: bright warm cream outer rim -> deeper warm shadow inside concha!
            dx = (abs(px) - 1.95) / 0.36
            dy = (py - 19.45) / 0.46
            depth = smooth(1.0 - math.hypot(dx, dy) * 0.92)
            col = mix(EAR_INNER, EAR_DEEP, depth * 0.65)
            return shade(col, 1.0 + grain * 0.8 + fine * 0.5)

        # --------------------------------------------------------------
        # 3. SPOT-FREE CREAMY MUZZLE, CHIN, THROAT & UNDERBELLY
        # --------------------------------------------------------------
        if part == "muzzle_white":
            col = shade(PURE_WHITE, ao + grain * 0.5 + fine * 0.4)
            # Subtle realistic feline whisker-pore micro-dots (2 crisp tiny flecks per white muzzle pad!)
            if face == "north" and pz < -15.35 and 16.06 <= py <= 16.40:
                ax = abs(px)
                for wx, wy in ((0.44, 16.26), (0.64, 16.16)):
                    if math.hypot((ax - wx) / 0.095, (py - wy) / 0.085) < 1.0:
                        col = mix(col, (76.0, 62.0, 52.0), 0.52)
                        break
            return col

        if part == "chin_white":
            return shade(PURE_WHITE, (0.92 if face == "down" else 0.99) + grain * 0.4 + fine * 0.4)

        if part in ("belly_cream", "throat_cream"):
            # Warm ivory underparts — authentic cheetahs have spot-free belly & throat!
            # Gently blend slightly golden where throat meets chest/neck sides
            side_t = smooth((abs(px) - 1.55) / 0.95)
            col = mix(CREAM_BELLY, GOLD_LIGHT, side_t * 0.28)
            return shade(col, ao + grain * 0.7 + fine * 0.5)

        # --------------------------------------------------------------
        # 4. HEAD, FOREHEAD, BROW & CHEEKS (Delicate Facial Speckles!)
        # --------------------------------------------------------------
        if bone in ("head", "brow_l", "brow_r") or part in (
            "face_gold", "crown_gold", "brow_gold", "face_bridge",
            "face_cheek", "face_cheek_front", "muzzle_bridge",
        ):
            # Base warm golden-tawny face gradient (richer ochre on crown & nose bridge, softer cream-gold on lower cheek!)
            dorsal_t = smooth((py - 16.6) / 2.4)
            base = mix(GOLD_LIGHT, GOLD_DORSAL, 0.35 + 0.55 * dorsal_t)
            if part in ("crown_gold", "brow_gold"):
                base = mix(base, GOLD_DORSAL, 0.45)
            elif part == "muzzle_bridge":
                base = mix(GOLD_MID, GOLD_DORSAL, 0.38)
            elif part == "face_bridge":
                base = mix(GOLD_MID, GOLD_LIGHT, 0.30)
            elif part == "face_cheek" and py < 16.35:
                # Soft pale lower cheek sweep toward white throat/chin
                base = mix(base, CREAM_BELLY, smooth((16.35 - py) / 0.65) * 0.68)

            # Symmetric delicate cheetah facial dots — planar-projected per head surface for ZERO stretching!
            allow_spot = True
            # Keep nose bridge, eye socket perimeter, and center inner brow crisp & clean!
            if pz < -13.65 and abs(px) < 1.35 and py < 18.42:
                allow_spot = False
            if pz < -13.55 and 17.22 <= py <= 18.38 and abs(px) < 2.30:
                allow_spot = False
            if py < 16.18 and pz < -12.90:
                allow_spot = False

            sp = 0.0
            if allow_spot:
                if face in ("east", "west") or (abs(px) > 2.02 and py < 18.55 and pz > -13.55):
                    # Side of cheek & temple: direct 2D (pz, py) -> crisp tiny round cheek dots (zero J-hooks!)
                    sp = _cell_spot(pz + 12.0, py - 16.0, 1.02, 1.02, 0.22, 0.28, seed=13.0, keep_prob=0.82, oval_v=1.0)
                elif face == "north" or pz < -13.52:
                    # Front forehead & outer front cheek: delicate symmetric cheetah forehead dots (real cheetah + AI portrait!)
                    ax = abs(px)
                    for fx, fy, fr in (
                        (0.42, 18.78, 0.21), (1.18, 18.84, 0.21), (1.88, 18.66, 0.21),
                        (0.76, 18.46, 0.17), (1.92, 16.92, 0.22), (1.72, 16.44, 0.19),
                    ):
                        d = math.hypot((ax - fx) / fr, (py - fy) / fr)
                        if d < 1.12:
                            sp = max(sp, 1.0 if d < 0.85 else (1.0 - smooth((d - 0.85) / 0.27)))
                else:
                    # Top crown & rounded back occiput: direct 2D (abs(px), pz) -> clean dotted crown & nape!
                    sp = _cell_spot(abs(px), pz + 12.0, 1.06, 1.04, 0.24, 0.32, seed=19.0, keep_prob=0.86, oval_v=1.0)

            col = base
            if sp > 0.0:
                col = mix(col, SPOT_RIM, min(1.0, sp * 1.4))
                if sp > 0.42:
                    col = mix(col, SPOT_BLACK, smooth((sp - 0.42) / 0.58))
            return shade(col, ao + grain + fine)

        # --------------------------------------------------------------
        # 5. ICONIC BANDED RUDDER TAIL + BUSHY WHITE FLAG TIP!
        # --------------------------------------------------------------
        if bone.startswith("tail_") or part.startswith("tail_"):
            yc = _tail_center_y(pz)
            dy = py - yc
            theta_t = math.atan2(px, dy)
            # Subtle pale underside on proximal golden tail
            vent_t = smooth((-dy - 0.15) / 0.95)
            base_tail = mix(GOLD_MID, CREAM_BELLY, vent_t * 0.62)

            # Organic fur-wavy coordinate along tail length
            zw = pz + math.sin(theta_t * 3.0 + pz * 0.7) * 0.12

            # Distal white flag tip (tail_6 tip)
            if zw >= 27.45:
                return shade(PURE_WHITE, (0.94 if face == "down" else 1.02) + grain * 0.6 + fine * 0.4)

            # Distal banded section (4 bold dark bands alternating with pale cream/white rings!)
            if zw >= 19.35:
                # 4 crisp jet-black bands across z = 19.35 .. 27.45
                bands = (
                    (19.35, 20.80),  # Ring 1
                    (21.95, 23.35),  # Ring 2
                    (24.45, 25.80),  # Ring 3
                    (26.65, 27.45),  # Ring 4 (bold pre-tip black band right before white flag!)
                )
                # Background brightens smoothly from golden-cream -> pure white toward tip!
                tip_prog = smooth((zw - 19.35) / 7.5)
                ring_light = mix(mix(GOLD_LIGHT, CREAM_BELLY, 0.60), PURE_WHITE, tip_prog)
                in_dark = 0.0
                for z0, z1 in bands:
                    if z0 - 0.16 <= zw <= z1 + 0.16:
                        e0 = smooth((zw - (z0 - 0.16)) / 0.22)
                        e1 = smooth(((z1 + 0.16) - zw) / 0.22)
                        in_dark = max(in_dark, min(e0, e1))
                # Ring 1 is slightly fainter on very bottom underside (authentic cheetah tail transition!)
                if zw < 21.2 and dy < -0.55:
                    in_dark *= 0.65
                col = mix(ring_light, SPOT_BLACK, in_dark)
                return shade(col, ao + grain + fine)

            # Proximal spotted tail (tail_1 .. tail_3): bold spots lengthening into dorsal bars!
            u_t = theta_t * 1.12
            v_t = pz
            oval = 0.78 if pz > 16.5 else 1.05
            sp = _cell_spot(u_t, v_t, 1.32, 1.48, 0.36, 0.50, seed=41.0, keep_prob=0.90, oval_v=oval)
            if dy < -0.55:
                sp *= 0.35  # Lighter underside
            col = base_tail
            if sp > 0.0:
                col = mix(col, SPOT_RIM, min(1.0, sp * 1.4))
                if sp > 0.42:
                    col = mix(col, SPOT_BLACK, smooth((sp - 0.42) / 0.58))
            return shade(col, ao + grain + fine)

        # --------------------------------------------------------------
        # 6. ATHLETIC SPRINTER LIMBS & PAWS (Graduated Spots -> Pure Cream Paws!)
        # --------------------------------------------------------------
        if bone.startswith("leg_") or part in ("leg_upper", "leg_lower", "leg_cream", "paw_cream", "paw_toe"):
            if part in ("paw_cream", "paw_toe"):
                # Clean warm creamy-buff athletic paws (spot-free toes + subtle inter-toe AO)
                c = mix(CREAM_BELLY, GOLD_LIGHT, 0.18 if part == "paw_toe" else 0.10)
                return shade(c, ao + grain * 0.6 + fine * 0.5)

            # Graduated golden -> pale buff -> warm cream down the leg!
            h_t = smooth((py - 2.0) / 10.5)
            base_leg = mix(CREAM_BELLY, GOLD_MID, 0.14 + 0.86 * h_t)
            if part == "coat_shoulder" or part == "coat_hips":
                base_leg = mix(base_leg, GOLD_DORSAL, 0.25)

            # Inner leg countershading (paler & cleaner on inner thighs/forearms!)
            is_inner = (abs(px) < 1.65)
            if is_inner:
                base_leg = mix(base_leg, CREAM_BELLY, 0.55)

            # Unwrap cylindrical leg surface
            cx_leg = 2.22 if px >= 0 else -2.22
            cz_leg = -6.70 if ("fl" in bone or "fr" in bone) else 8.40
            theta_l = math.atan2(px - cx_leg, pz - cz_leg)
            u_l = theta_l * 1.25 + (3.7 if px < 0 else 0.0)
            v_l = py

            sp = 0.0
            if py > 2.25 and not (is_inner and py < 8.0):
                if is_king and py > 7.5:
                    sp = _cell_spot(u_l, v_l, 2.20, 2.30, 0.65, 0.92, seed=67.0, keep_prob=0.86, oval_v=1.25)
                elif py > 7.8:
                    # Upper shoulder/thigh: bold cheetah spots!
                    sp = _cell_spot(u_l, v_l, 1.50, 1.56, 0.38, 0.52, seed=59.0, keep_prob=0.90, oval_v=1.0)
                elif py > 4.2:
                    # Mid forearm / shin: crisp medium-small round spots!
                    sp = _cell_spot(u_l, v_l, 1.26, 1.28, 0.28, 0.38, seed=61.0, keep_prob=0.86, oval_v=0.95)
                else:
                    # Lower ankle / wrist: sparse tiny round freckles fading onto cream paws!
                    sp = _cell_spot(u_l, v_l, 1.16, 1.16, 0.19, 0.25, seed=63.0, keep_prob=0.52, oval_v=0.95)
                    sp *= smooth((py - 2.35) / 1.85)

            col = base_leg
            if sp > 0.0:
                col = mix(col, SPOT_RIM, min(1.0, sp * 1.4))
                if sp > 0.42:
                    col = mix(col, SPOT_BLACK, smooth((sp - 0.42) / 0.58))
            return shade(col, ao + grain + fine)

        # --------------------------------------------------------------
        # 7. TORSO & NECK (Seamless Cylindrical Unwrap Across 45-deg Bevels!)
        # --------------------------------------------------------------
        is_neck = bone in ("neck_base", "neck_upper") or part in ("coat_neck", "neck_scruff")
        if is_neck:
            # Diagonal spine axis along compact ascending neck
            t_n = max(0.0, min(1.0, (-7.15 - pz) / 3.80))
            yc_n = 13.10 + 3.65 * t_n
            dy_n = py - yc_n
            theta = math.atan2(px, dy_n)
            u_arc = theta * 2.05
            v_long = pz * 1.25 - py * 0.45
            dorsal_t = smooth((dy_n + 0.6) / 2.4)
            base = mix(GOLD_LIGHT, GOLD_DORSAL, 0.28 + 0.65 * dorsal_t)
            if part == "neck_scruff":
                base = mix(base, SCRUFF_GOLD, 0.55)
        else:
            # Smooth torso spine axis (chest -> wasp waist -> hips)
            yc_b = 12.85 if pz < -2.0 else 13.20
            dy_b = py - yc_b
            theta = math.atan2(px, dy_b)
            # Circumference radius tracks ribcage / waist / hips width smoothly for 1:1 spot aspect!
            r_circ = 2.75 if pz < -1.8 else (2.40 if pz < 4.6 else 2.65)
            u_arc = theta * r_circ
            v_long = pz
            # Rich warm golden-ochre dorsal -> honey-gold flanks -> warm buff lower edge -> cream belly!
            dorsal_t = smooth((py - 11.4) / 4.2)
            base = mix(GOLD_LIGHT, GOLD_DORSAL, 0.20 + 0.76 * dorsal_t)
            if part == "coat_dorsal":
                base = mix(base, GOLD_DORSAL, 0.35)
            # Soft pale buff transition right above the white belly line
            if py < 11.8:
                base = mix(base, CREAM_BELLY, smooth((11.8 - py) / 1.8) * 0.55)

        # Compute spot / King-Cheetah stripe mask!
        sp = 0.0
        # Keep very bottom belly rim clean & spot-free
        ventral_fade = smooth((abs(theta) - 2.38) / -0.42)  # 1.0 on back/flanks, fades to 0 near belly!
        if ventral_fade > 0.01:
            if is_king:
                # RARE KING CHEETAH: 3 thick unbroken black dorsal stripes + bold merged flank blotches!
                wiggle = math.sin(v_long * 0.42) * 0.22 + math.cos(v_long * 0.85) * 0.10
                au = abs(u_arc + wiggle * 0.45)
                # Center spine stripe + twin parallel dorsal stripes
                s_mid  = 1.0 - smooth((au - 0.44) / 0.24)
                s_side = 1.0 - smooth((abs(au - 1.56) - 0.38) / 0.22)
                stripe = max(s_mid, s_side)
                if is_neck and part == "neck_scruff":
                    stripe = max(stripe, 1.0 - smooth((au - 0.55) / 0.22))
                # Large dramatic blotches across flanks & haunches
                w_u = u_arc + math.sin(v_long * 0.55) * 0.38
                w_v = v_long + math.cos(u_arc * 0.65) * 0.32
                blotch = _cell_spot(w_u, w_v, 2.75, 2.95, 0.78, 1.15, seed=91.0, keep_prob=0.88, oval_v=1.22)
                sp = max(stripe, blotch * smooth((au - 1.75) / 0.65)) * ventral_fade
            else:
                # CLASSIC AFRICAN CHEETAH: iconic solid round-to-oval black spots!
                if is_neck:
                    # Slightly smaller crisp spots on neck & nape scruff (matches real cheetahs!)
                    sp = _cell_spot(u_arc, v_long, 1.26, 1.28, 0.32, 0.43, seed=23.0, keep_prob=0.92, oval_v=1.05)
                else:
                    # Medium-bold solid black spots across back, flanks, shoulders & haunches!
                    sp = _cell_spot(u_arc, v_long, 1.66, 1.68, 0.42, 0.56, seed=7.0, keep_prob=0.92, oval_v=1.08)
                sp *= ventral_fade

        col = base
        if sp > 0.0:
            col = mix(col, SPOT_RIM, min(1.0, sp * 1.35))
            if sp > 0.40:
                col = mix(col, SPOT_BLACK, smooth((sp - 0.40) / 0.60))
        return shade(col, ao + grain + fine)

    return colour


# The boxes that swell as it breathes (2026-12-22, the panting; docs/plans/cheetah.md): the ribcage's and the belly's, by
# their place in the chest's and the waist's lists. They move to a bone of their own (ribs, belly) on the same pivot, so a
# clip can widen them and leave the backbone, the shoulders, the neck and the legs where they are. At rest nothing changes.
BREATH_BONES = {"ribs": ("chest", (0, 1, 4, 5, 6, 11, 12, 14, 15)), "belly": ("waist", (0, 1, 4, 5, 6, 7, 9, 11))}


def breathing(bones):
    """The bones with the breath's boxes in bones of their own (painted already: not a pixel of the coat changes)."""
    out = []
    for b in bones:
        got = next((k for k, (of, _) in BREATH_BONES.items() if of == b["name"]), None)
        if got is None:
            out.append(b)
            continue
        mine = BREATH_BONES[got][1]
        out.append({**b, "cubes": [c for i, c in enumerate(b["cubes"]) if i not in mine]})
        out.append({"name": got, "parent": b["name"], "pivot": list(b["pivot"]), "cubes": [b["cubes"][i] for i in mine]})
    return out


def build_painted_assets(variant=LOCKED_VARIANT, write_draft=True, draft=True):
    """Bake real UV-mapped GeckoLib geo + Classic & Rare King Cheetah PNG textures + interactive Stage 3 viewer bundle."""
    base_bones = build_bones(variant)
    n_cubes, mn, mx = compute_bounds(base_bones)
    clashes = face_clashes(base_bones)
    assert len(clashes) == 0, f"Cannot paint {variant}: {len(clashes)} face clashes!"

    tex_bytes = {}
    uv_bones = None
    tw = th = 0
    for look in COAT_LOOKS:
        painted_bones, rows, w, h = paint_faces(
            base_bones, TEXELS, _make_cheetah_painter(look), world_coords=True
        )
        if uv_bones is None:
            uv_bones, tw, th = painted_bones, w, h
        tex_bytes[look] = png(rows)
        print(f"Painted [{variant} / {look:7s}] {w}x{h} PNG ({len(tex_bytes[look]):,} bytes) | {n_cubes}/400 cubes | 0 clashes")

    # Write draft game assets (geo goes through game_faces automatically via write_assets!)
    if write_draft:
        bw = round((mx[2] - mn[2]) / 16.0 + 0.5, 2)
        bh = round((mx[1] - mn[1]) / 16.0 + 0.5, 2)
        geo_data = geo("cheetah", breathing(uv_bones), tw, th, (bw, bh, [0.0, round(bh * 0.5, 2), 0.0]))
        write_assets({
            "geo/entity/cheetah.geo.json": geo_data,
            "textures/entity/cheetah.png": tex_bytes["classic"],
            "textures/entity/cheetah_king.png": tex_bytes["king"],
        }, mod="savanna", faces=True, draft=draft)

    # Export viewer bundle with pre-game_faces UV bones (exact face_point / WebGL orientation) + base64 PNGs!
    bundle = {
        "name": "African Cheetah (Stage 3/4 Paint — Option C Athletic Hero)",
        "variant": variant,
        "scale": MODEL_SCALE,
        "cube_count": n_cubes,
        "bone_count": len(uv_bones),
        "clashes": len(clashes),
        "bounds_px": {"min": mn, "max": mx},
        "tex_w": tw,
        "tex_h": th,
        "bones": uv_bones,
        "textures": {
            look: "data:image/png;base64," + base64.b64encode(tex_bytes[look]).decode("ascii")
            for look in COAT_LOOKS
        },
        "looks_meta": {
            "classic": {
                "label": "Classic African Cheetah",
                "tag": "Acinonyx jubatus · Solid Spots, Tear Marks, Ear-Back Signals & Banded Tail",
                "note": "Sunlit golden-tawny coat with ~2,000-style solid black oval spots, spot-free cream belly & throat, white ear-back 'follow-me' spots, 4 black tail rings & bright white flag tip.",
            },
            "king": {
                "label": "Rare King Cheetah",
                "tag": "Recessive Tabby Morph · 3 Dorsal Stripes & Merged Flank Blotches",
                "note": "Rare genetic morph featuring 3 bold unbroken black stripes down the spine & nape scruff plus dramatic merged flank blotches, keeping the iconic tear marks, ear-back spots & ringed tail.",
            },
        },
        "clay_palette": STAGE1_PALETTES["clay_guides"],
    }
    out_bundle = ROOT / "references" / "workshop" / "cheetah" / "stage3_paint.json"
    out_bundle.parent.mkdir(parents=True, exist_ok=True)
    out_bundle.write_text(json.dumps(bundle, separators=(",", ":")), encoding="utf-8")
    print(f"Wrote Stage 3 paint viewer bundle -> {out_bundle} ({out_bundle.stat().st_size:,} bytes)")
    return bundle


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "paint"
    if cmd == "stage2_json":
        out = sys.argv[2] if len(sys.argv) > 2 else str(ROOT / "references" / "workshop" / "cheetah" / "stage2_variants.json")
        Path(out).parent.mkdir(parents=True, exist_ok=True)
        export_stage2_json(out)
    elif cmd == "paint":
        build_painted_assets(LOCKED_VARIANT, write_draft=True, draft=True)
    elif cmd == "game":
        build_painted_assets(LOCKED_VARIANT, write_draft=True, draft=False)
    else:
        verify_all()
