"""African Field Cricket (Gryllus bimaculatus) — Redesigned Stage 5 Animation Suite & Game Export.

Singing Insects Savanna Ambience (docs/plans/singing-insects.md, docs/handoff/singing_insects_request.md).
Inspiration Reference: references/inspiration/field_cricket.jpg + Tettigonia grooming reference video.
Entity ID: antcolonies:field_cricket (savanna mod, 'six_legged').

Exports all game assets & body plan:
  - Shared-Atlas Male & Female Models (39 bones incl. 2-segment maxillary palps, 65m / 66f cubes,
    0 clashes, exact y=0.000, 0.213b body at MODEL_SCALE=0.132, game_faces=True):
      * geo/entity/field_cricket.geo.json        (Male w/ ridged harp tegmina + shoulder spots)
      * geo/entity/field_cricket_female.geo.json (Female w/ sleeker veined tegmina + long straight ovipositor)
  - 2 Shared-Atlas 256x256 100% Opaque RGB Coats:
      * textures/entity/field_cricket.png        (Savanna Walnut & Amber — turnaround-sheet default)
      * textures/entity/field_cricket_ebony.png  (Classic Two-Spotted Ebony — midnight morph)
  - 16 Verified Animation Clips (with articulated 2-segment maxillary palps across all behaviors!):
      1. idle                (3.00 s, loop, grounded)     — calm breathing, graceful whip waves & curious palp wiggles
      2. groom               (2.20 s, hold, grounded)     — Sit Back & Nibble Left Foot (3D elbow-out, 0 head clip, palps cradle foot)
      3. groom_right         (2.20 s, hold, grounded)     — Sit Back & Nibble Right Foot (exact bilateral mirror of groom)
      4. groom_antenna       (2.90 s, hold, grounded)     — Bow Into Leg-Hook -> Rear Up & Pin/Thread Left Feeler Through Palps -> Flick
      5. groom_antenna_right (2.90 s, hold, grounded)     — Bow Into Leg-Hook -> Rear Up & Pin/Thread Right Feeler Through Palps -> Flick
      6. walk                (0.72 s, loop, grounded)     — zero-slide 6-leg tripod scuttle (10.50 px/s = 0.0866 b/s)
      7. hop                 (0.80 s, hold, gnd-air-gnd)  — ~1-block escape hop (marks 'kick_off' @ 0.20s, 'land' @ 0.60s)
      8. call_in             (0.35 s, hold, grounded)     — smooth lift of male ridged tegmina up to ~45 deg
      9. call                (0.80 s, loop, grounded)     — evening chirp: tegmina held ~45 deg rubbing rapidly, body still
     10. call_out            (0.35 s, hold, grounded)     — smooth fold of tegmina back flat over banded abdomen
     11. hush                (0.65 s, hold, grounded)     — drop low, freeze silent, sweep whips back & tuck palps under chin
     12. slip_in             (0.75 s, hold, grounded)     — low head-first hurried scuttle into grass/burrow cover
     13. peek                (1.10 s, hold, grounded)     — cautious emergence feelers-first w/ curious palp drumming -> idle(0)
     14. eat                 (1.80 s, loop, grounded)     — grass/seed nibbling w/ palps scooping food into scissoring jaws!
     15. in_fangs            (1.00 s, loop, airborne)     — limp dangling carried pose for King Baboon Spider fangs
     16. death               (0.75 s, hold, grounded)     — clean inward leg curl & slack palps safely above y=0.000

Run:
    python tools/field_cricket_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import field_cricket_models as cricket_mod  # noqa: E402
from prey_batch1_anims import SixLegRig, _unwrap_clip_rotations, LEG_KEYS  # noqa: E402
from model_parts import (  # noqa: E402
    clip as build_clip, animations, geo, write_assets, png,
    rot, euler, mat_mul, mat_vec, transpose, vadd, vsub, vlen,
)
from prey_batch1_anims import _wrap_near  # noqa: E402
from motion_kit import ease  # noqa: E402


WALK_SPEED_PX = 10.50  # 10.50 px/s * 0.132 / 16 = 0.08663 blocks/s
WALK_SPEED_B  = round(WALK_SPEED_PX * cricket_mod.MODEL_SCALE / 16.0, 5)


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / max(1e-6, b - a)))
    return t * t * (3.0 - 2.0 * t)


def _mirror_bone_name(bn):
    """Swaps left <-> right bone names on our bilaterally symmetric 39-bone rig."""
    for a, b in (
        ("_l1_", "_r1_"), ("_l2_", "_r2_"), ("_l3_", "_r3_"),
        ("_r1_", "_l1_"), ("_r2_", "_l2_"), ("_r3_", "_l3_"),
    ):
        if a in bn:
            return bn.replace(a, b, 1)
    for a, b in (
        ("_l1", "_r1"), ("_l2", "_r2"), ("_l3", "_r3"),
        ("_r1", "_l1"), ("_r2", "_l2"), ("_r3", "_l3"),
    ):
        if bn.endswith(a):
            return bn[:-len(a)] + b
    if bn.endswith("_l"):
        return bn[:-2] + "_r"
    if bn.endswith("_r"):
        return bn[:-2] + "_l"
    return bn


def _mirror_pose_x(rig, pose):
    """Exact reflection of a pose across X = 0 (swaps L<->R bones; negates pos.x, rot.y, rot.z)."""
    out = rig.empty_pose()
    for bn, data in pose.items():
        mbn = _mirror_bone_name(bn)
        if "position" in data:
            px, py, pz = data["position"]
            out[mbn]["position"] = [round(-px, 3), round(py, 3), round(pz, 3)]
        if "rotation" in data:
            rx, ry, rz = data["rotation"]
            out[mbn]["rotation"] = [round(rx, 3), round(-ry, 3), round(-rz, 3)]
        if "scale" in data:
            out[mbn]["scale"] = list(data["scale"])
    return out


def _blend_poses(rig, p_a, p_b, alpha):
    out = rig.empty_pose()
    a = max(0.0, min(1.0, alpha))
    for bn in rig.all_anim_bones:
        da, db = p_a.get(bn, {}), p_b.get(bn, {})
        for ch in ("position", "rotation", "scale"):
            default = [1.0, 1.0, 1.0] if ch == "scale" else [0.0, 0.0, 0.0]
            if ch in da or ch in db:
                va = da.get(ch, default)
                vb = db.get(ch, default)
                out[bn][ch] = [round(va[k] * (1.0 - a) + vb[k] * a, 3) for k in range(3)]
    return out


def _orient_x_to(dv):
    """Returns 3x3 rotation matrix mapping local +X to unit(dv), keeping local +Y roughly world +Y."""
    L = max(1e-6, vlen(dv))
    ex = [dv[0] / L, dv[1] / L, dv[2] / L]
    up = [0.0, 1.0, 0.0] if abs(ex[1]) < 0.92 else [0.0, 0.0, 1.0]
    ez = [ex[1] * up[2] - ex[2] * up[1], ex[2] * up[0] - ex[0] * up[2], ex[0] * up[1] - ex[1] * up[0]]
    zl = max(1e-6, vlen(ez))
    ez = [ez[0] / zl, ez[1] / zl, ez[2] / zl]
    ey = [ez[1] * ex[2] - ez[2] * ex[1], ez[2] * ex[0] - ez[0] * ex[2], ez[0] * ex[1] - ez[1] * ex[0]]
    return [[ex[0], ey[0], ez[0]], [ex[1], ey[1], ez[1]], [ex[2], ey[2], ez[2]]]


def _solve_leg_3d_elbow(rig, pose, key, knee_dir_w, foot_target_w, tarsus_dir_w=None,
                        allow_stretch=False, max_stretch=1.48):
    """Exact 3D non-planar leg solver: sends femur along knee_dir_w (strictly outside/below cheek!),
    then bends tibia in 3D around the face to place tarsus precisely at foot_target_w with ZERO head clip!
    When allow_stretch=True, smoothly scales leg tibia along local +X (colinear w/ tarsus -> zero shear!)
    only as much as needed so the tarsus makes real physical contact with the target (e.g. antenna_l1!)."""
    leg = rig.legs[key]
    nf, nt, nm = leg["names"]
    rf0, rt0, rm0 = leg["rest"]
    L1, L2, L3 = leg["L"]
    bw, M_b = rig.body_world(pose)
    H_w = vadd(bw, mat_vec(M_b, leg["hip_rel"]))

    kd_l = max(1e-6, vlen(knee_dir_w))
    K_w = vadd(H_w, [knee_dir_w[i] / kd_l * L1 for i in range(3)])
    M1_w = _orient_x_to(vsub(K_w, H_w))
    r1_tot = rot(mat_mul(transpose(M_b), M1_w))

    dv_kf = vsub(foot_target_w, K_w)
    dist_kf = max(1e-6, vlen(dv_kf))
    s_tib = 1.0
    if allow_stretch and dist_kf > (L2 + L3):
        s_tib = min(max_stretch, dist_kf / max(1e-6, L2 + L3))

    if tarsus_dir_w is None:
        t_dir = [dv_kf[i] / dist_kf for i in range(3)]
    else:
        tl = max(1e-6, vlen(tarsus_dir_w))
        t_dir = [tarsus_dir_w[i] / tl for i in range(3)]

    A_tgt = vsub(foot_target_w, [t_dir[i] * (L3 * s_tib) for i in range(3)])
    M2_w = _orient_x_to(vsub(A_tgt, K_w))
    r2_tot = rot(mat_mul(transpose(M1_w), M2_w))

    M3_w = _orient_x_to(t_dir)
    r3_tot = rot(mat_mul(transpose(M2_w), M3_w))

    pose[nf]["rotation"] = [round(_wrap_near(r1_tot[i], rf0[i]) - rf0[i], 3) for i in range(3)]
    pose[nt]["rotation"] = [round(_wrap_near(r2_tot[i], rt0[i]) - rt0[i], 3) for i in range(3)]
    pose[nm]["rotation"] = [round(_wrap_near(r3_tot[i], rm0[i]) - rm0[i], 3) for i in range(3)]
    if allow_stretch:
        pose[nt]["scale"] = [round(s_tib, 3), 1.0, 1.0]


def _ant_l1_world(rig, pose, dist_px):
    """Exact world 3D point `dist_px` along antenna_l1 (local -Z) for true foot-to-antenna contact."""
    bw, M_b = rig.body_world(pose)
    bmap = {b["name"]: b for b in rig.bones}
    b_piv = bmap["body"]["pivot"]
    h_piv = bmap["head"]["pivot"]
    a_piv = bmap["antenna_l1"]["pivot"]
    a_rest = bmap["antenna_l1"].get("rotation", [0.0, 0.0, 0.0])

    h_rot = pose["head"].get("rotation", [0.0, 0.0, 0.0])
    hw = vadd(bw, mat_vec(M_b, vsub(h_piv, b_piv)))
    M_h = mat_mul(M_b, euler(h_rot))

    a_dr = pose["antenna_l1"].get("rotation", [0.0, 0.0, 0.0])
    aw = vadd(hw, mat_vec(M_h, vsub(a_piv, h_piv)))
    M_a = mat_mul(M_h, euler([a_rest[i] + a_dr[i] for i in range(3)]))
    return vadd(aw, mat_vec(M_a, [0.0, 0.0, -dist_px]))


def _set_ant(p, tag, r1, r2, r3):
    p[f"antenna_{tag}1"]["rotation"] = [round(x, 3) for x in r1]
    p[f"antenna_{tag}2"]["rotation"] = [round(x, 3) for x in r2]
    p[f"antenna_{tag}3"]["rotation"] = [round(x, 3) for x in r3]


def _set_palp(p, tag, r1, r2):
    p[f"palp_{tag}1"]["rotation"] = [round(x, 3) for x in r1]
    p[f"palp_{tag}2"]["rotation"] = [round(x, 3) for x in r2]


def _set_palp_wiggle(p, ph, amp=1.0, lift=0.0, curl=0.0):
    """Expressive 2-segment maxillary palp motion (zero-centered at ph=0 for silky switches!).
    +rx pitches palps DOWN; -rx lifts palps UP toward mouth/chin;
    +s * ry swings palp INWARD toward the midline mouth!
    """
    for s, tag in ((1, "l"), (-1, "r")):
        # Alternating cute tapping rhythm (evaluates to 0 at ph=0!)
        w1 = math.sin(2.0 * ph) if s > 0 else -math.sin(2.0 * ph)
        w2 = math.sin(4.0 * ph) if s > 0 else -math.sin(4.0 * ph) * 0.85
        _set_palp(
            p, tag,
            [-lift + amp * (4.5 * w1 + 2.5 * w2), s * (curl + amp * 3.5 * w1), 0.0],
            [-0.7 * lift + amp * (6.0 * w2),      s * (1.2 * curl + amp * 4.5 * w2), 0.0],
        )


def _set_whip_wave(p, ph, amp_y=7.5, amp_x=4.5, sweep_back=0.0, droop=0.0):
    """Graceful propagating wave along the cricket's upward-arching 3-segment whip antennae.
    Evaluates cleanly near [0, 0, 0] at ph=0 (when sweep_back=0, droop=0) for zero-snap switches!
    """
    for s, tag in ((1, "l"), (-1, "r")):
        sb_y = -s * 28.0 * sweep_back
        sb_x = 12.0 * sweep_back + droop
        w1 = (0.75 * math.sin(ph) + 0.25 * math.sin(2.0 * ph)) if s > 0 else (-0.75 * math.sin(ph) + 0.25 * math.sin(2.0 * ph))
        w2 = (0.65 * math.sin(ph) + 0.35 * (1.0 - math.cos(ph))) * (1.0 if s > 0 else -0.8)
        w3 = (0.55 * math.sin(ph) - 0.35 * (1.0 - math.cos(ph))) * (1.0 if s > 0 else -0.8)
        v1 = math.sin(ph) if s > 0 else -math.sin(2.0 * ph) * 0.65
        v2 = (0.7 * math.sin(ph) + 0.3 * math.sin(2.0 * ph)) * (1.0 if s > 0 else -0.85)
        v3 = (0.5 * math.sin(ph) - 0.3 * math.sin(2.0 * ph)) * (1.0 if s > 0 else -0.85)
        _set_ant(
            p, tag,
            [sb_x + amp_x * w1, sb_y + s * amp_y * v1, 0.0],
            [0.45 * droop + 0.70 * amp_x * w2, -s * 12.0 * sweep_back + s * 0.65 * amp_y * v2, 0.0],
            [0.25 * droop + 0.55 * amp_x * w3, -s * 8.0 * sweep_back + s * 0.50 * amp_y * v3, 0.0],
        )


def _set_hop_legs(rig, p, ext=1.0, gather=0.0):
    """Streamlined airborne hop legs: towering hind jumping femora kick smoothly back,
    then gather cleanly to prepare for a cushioned 6-leg landing!
    """
    for key in ("l1", "r1"):
        rig.set_leg_fk(
            p, key,
            (-12.0 * ext + 8.0 * gather),
            (-8.0 * ext - 4.0 * gather),
            (-30.0 * ext - 8.0 * gather),
            (10.0 * ext),
            body_comp=False,
        )
    for key in ("l2", "r2"):
        rig.set_leg_fk(
            p, key,
            (-14.0 * ext + 4.0 * gather),
            (-10.0 * ext - 4.0 * gather),
            (-32.0 * ext - 8.0 * gather),
            (10.0 * ext),
            body_comp=False,
        )
    for key in ("l3", "r3"):
        lg = rig.legs[key]
        act = max(ext, gather)
        psi_d = 10.0 * act
        a1_tgt = (-4.0 * ext + 34.0 * gather) / max(ext + gather, 1e-4) if act > 1e-4 else lg["a0"][0]
        a2_tgt = (-26.0 * ext - 64.0 * gather) / max(ext + gather, 1e-4) if act > 1e-4 else lg["a0"][1]
        a3_tgt = (-14.0 * ext - 28.0 * gather) / max(ext + gather, 1e-4) if act > 1e-4 else lg["a0"][2]
        rig.set_leg_fk(
            p, key,
            psi_d,
            (a1_tgt - lg["a0"][0]) * act,
            (a2_tgt - lg["a0"][1]) * act,
            (a3_tgt - lg["a0"][2]) * act,
            body_comp=False,
        )


# =============================================================================
# BUILD ALL 13 REDESIGNED AFRICAN FIELD CRICKET CLIPS
# =============================================================================
def build_cricket_clips(raw_bones):
    rig = SixLegRig(raw_bones)

    # -------------------------------------------------------------------------
    # 1. IDLE (3.00 s, loop, grounded — calm breathing + whips + cute palp wiggles!)
    # -------------------------------------------------------------------------
    def _idle(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        br = math.sin(ph)
        br2 = math.sin(2.0 * ph)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(0.12 * br, 3), 0.0]
        p["body"]["rotation"] = [round(-0.6 * br, 3), 0.0, 0.0]
        look = 3.8 * math.sin(ph - 0.5) * (0.6 + 0.4 * math.cos(2.0 * ph))
        p["head"]["rotation"] = [round(1.2 * br, 3), round(look, 3), round(0.5 * math.sin(ph), 3)]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"mandible_{tag}"]["rotation"] = [0.0, 0.0, round(s * (1.0 + 1.0 * br2), 3)]
            p[f"cercus_{tag}"]["rotation"] = [round(1.5 * br2, 3), round(s * 2.0 * math.sin(ph + (0.0 if s > 0 else 1.2)), 3), 0.0]
            p[f"wing_{tag}"]["rotation"] = [round(0.4 * br, 3), 0.0, 0.0]

        # Cute curious 2-segment palp wiggling ("tasting" the savanna air!)
        _set_palp_wiggle(p, ph, amp=1.15, lift=0.0, curl=0.0)
        _set_whip_wave(p, ph, amp_y=7.5, amp_x=4.5)

        p["abdomen_1"]["rotation"] = [round(1.8 * br2, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(2.0 * math.sin(2.0 * ph - 0.5), 3), 0.0, 0.0]

        rig.pin_all_legs(p)
        return p

    p_idle0 = _idle(0.0, 3.00)

    # -------------------------------------------------------------------------
    # 2A. GROOM (2.20 s, hold, grounded — "Sit Back & Nibble Foot", ZERO head clip!)
    #     Straight from real cricket video: thorax sits back taller on mid/hind legs,
    #     head tucks chin down & left, leg_l1 elbows wide OUTSIDE & BELOW the cheek and
    #     folds upward under the chin directly between both curling 2-segment palps!
    # -------------------------------------------------------------------------
    def _groom(t, L):
        u = max(0.0, min(1.0, t / L))
        # Smooth sit-back -> two deliberate foot-nibbling strokes -> smooth plant back to idle(0)
        act = smoothstep(0.05, 0.24, u) * (1.0 - smoothstep(0.76, 0.95, u))
        leg_u = smoothstep(0.08, 0.28, u) * (1.0 - smoothstep(0.72, 0.92, u))
        # Bell curve during lift/lower so tarsus arcs cleanly ABOVE y=0.25 while swinging in/out!
        lift_arc = math.sin(math.pi * leg_u)
        chew = math.sin(2.0 * math.pi * 9.0 * u) * leg_u
        stroke = math.sin(2.0 * math.pi * 2.0 * max(0.0, min(1.0, (u - 0.25) / 0.48))) * (leg_u ** 1.2)

        p = rig.empty_pose()

        # Whole-body rear: props thorax UP & BACK on mid/hind legs, opening a generous pocket
        # below the chin so leg_l1_tibia & tarsus clear the cheek & labrum with 0.00 px penetration!
        p["body"]["position"] = [round(-0.35 * act, 3), round(1.55 * act - 0.08 * stroke, 3), round(0.35 * act, 3)]
        p["body"]["rotation"] = [round(-11.0 * act + 0.8 * stroke, 3), round(2.0 * act, 3), round(-4.5 * act, 3)]
        # Chin tucks DOWN (+rx) and turns LEFT (-ry) toward the lifted elbow, bringing palps & jaws right onto the foot!
        p["head"]["rotation"] = [
            round(26.0 * act + 1.8 * chew + 2.0 * stroke, 3),
            round(-14.0 * act, 3),
            round(-4.0 * act, 3),
        ]

        # Active chewing mandibles nibbling along the held tarsus!
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"mandible_{tag}"]["rotation"] = [0.0, 0.0, round(s * (3.0 + 14.5 * leg_u * (0.5 + 0.5 * chew)), 3)]

        # Both 2-segment maxillary palps curl inward around the lifted foot & knead gently!
        for s, tag in ((1, "l"), (-1, "r")):
            alt = stroke if s > 0 else -stroke
            _set_palp(
                p, tag,
                [-10.0 * leg_u + 5.0 * alt,  s * (26.0 * leg_u + 4.5 * chew), 0.0],
                [-14.0 * leg_u + 6.5 * chew, s * (32.0 * leg_u + 5.5 * alt),  0.0],
            )

        # Both long whip antennae sweep proudly up & wide in a V (just like the video at 0:21!)
        for s, tag in ((1, "l"), (-1, "r")):
            w = math.sin(2.0 * math.pi * 1.5 * u + (0.0 if s > 0 else 1.4))
            _set_ant(
                p, tag,
                [-14.0 * act + 2.5 * w * act, -s * (10.0 * act), 0.0],
                [-6.0 * act, -s * (5.0 * act), 0.0],
                [-3.0 * act, -s * (3.0 * act), 0.0],
            )

        p["abdomen_1"]["rotation"] = [round(5.0 * act, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(4.0 * act, 3), 0.0, 0.0]

        # Pin all 5 stance legs cleanly on y=0!
        rig.pin_all_legs(p)
        if leg_u > 1e-4:
            # Interpolate 3D knee_dir & foot_target smoothly in WORLD SPACE (with upward lift_arc!)
            # so tarsus never dips near y=0 during transition and tibia stays strictly outside cheek!
            bw, M_b = rig.body_world(p)
            leg = rig.legs["l1"]
            rest_foot = [6.65, 0.25, -12.15]
            rest_kdir = [0.55, 0.42, -0.72]
            rest_tdir = [0.55, -0.68, -0.48]

            goal_kdir = [0.88, -0.44, -0.20]
            goal_foot = [1.05 + 0.14 * stroke, 2.35 + 0.14 * stroke + 0.08 * chew, -13.25 - 0.14 * stroke]
            goal_tdir = [-0.66, 0.24, -0.71]

            kdir = [rest_kdir[k] * (1.0 - leg_u) + goal_kdir[k] * leg_u for k in range(3)]
            kdir[0] += 0.25 * lift_arc  # elbow bows extra wide outward while swinging in/out!
            ftgt = [rest_foot[k] * (1.0 - leg_u) + goal_foot[k] * leg_u for k in range(3)]
            ftgt[1] += 0.75 * lift_arc  # lifts foot cleanly off ground along the arc!
            tdir = [rest_tdir[k] * (1.0 - leg_u) + goal_tdir[k] * leg_u for k in range(3)]

            p_l1 = rig.empty_pose()
            p_l1["body"]["position"] = list(p["body"]["position"])
            p_l1["body"]["rotation"] = list(p["body"]["rotation"])
            _solve_leg_3d_elbow(rig, p_l1, "l1", kdir, ftgt, tdir)
            # Blend final 10% into pinned rest pose at ends so foot plants to exact 0.00 px
            w_ik = smoothstep(0.0, 0.18, leg_u)
            for seg in ("femur", "tibia", "tarsus"):
                bn = f"leg_l1_{seg}"
                r0, r1 = p[bn]["rotation"], p_l1[bn]["rotation"]
                p[bn]["rotation"] = [round(r0[k] * (1.0 - w_ik) + r1[k] * w_ik, 3) for k in range(3)]

        if u < 0.05:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.05, u))
        if u > 0.94:
            return _blend_poses(rig, p, p_idle0, smoothstep(0.94, 1.0, u))
        return p

    # -------------------------------------------------------------------------
    # 2B. GROOM_ANTENNA (2.90 s, hold, grounded — "Bow Into Hook -> Rear Up & Pin/Thread Through Palps")
    #     Beat 1 (0.00..0.95 s): Cricket sits tall & bows head DOWN + LEFT into the lifted elbow-out leg_l1,
    #       so leg_l1 visibly hooks onto antenna_l1 and pulls it ~88 deg straight DOWN across the face
    #       directly between both curling 2-segment palps and across the chewing mandibles!
    #     Beat 2 (0.95..2.30 s): leg_l1 actively holds/pins the lower bend right below the chin while
    #       the thorax rears even taller & head rises/turns RIGHT, drawing the feeler smoothly through
    #       the working palps & jaws. Loose antenna_l2/l3 drape softly FORWARD & OUTWARD (zero vertical spike!).
    #     Beat 3 (2.30..2.90 s): leg_l1 arcs cleanly back to y=0; cleaned feeler springs gently back to V-arc!
    # -------------------------------------------------------------------------
    def _groom_antenna(t, L):
        u = max(0.0, min(1.0, t / L))
        # Whole-body sit-back envelope (stays tall from u=0.16..0.82 so antenna_l2/l3 drape safely above y=0!)
        sit_u = smoothstep(0.04, 0.20, u) * (1.0 - smoothstep(0.82, 0.96, u))
        # Beat 1: Bow head into leg hook & sweep antenna down into mouth (u = 0.06..0.34)
        bow_u = smoothstep(0.06, 0.20, u) * (1.0 - smoothstep(0.32, 0.72, u))
        hook_reach = smoothstep(0.05, 0.17, u) * (1.0 - smoothstep(0.64, 0.88, u))
        sweep_dn   = smoothstep(0.14, 0.33, u)
        # Beat 2: Rear taller & turn right, pulling feeler cleanly through mouth (u = 0.34..0.78)
        pull_prog = smoothstep(0.34, 0.78, u)
        pull_env  = smoothstep(0.28, 0.38, u) * (1.0 - smoothstep(0.76, 0.88, u))
        end_fade  = 1.0 - smoothstep(0.80, 0.95, u)
        # 2 gentle rhythmic tug pulses during Beat 2
        tug = math.sin(2.0 * math.pi * 2.0 * max(0.0, min(1.0, (u - 0.34) / 0.44))) * pull_env
        # Beat 3: Real damped harmonic "taut fishing-rod / springy bristle" TWANG with base -> mid -> tip phase lag!
        def _twang(u_now, u0, damp=4.8, freq=3.2):
            if u_now <= u0:
                return 0.0
            tau = (u_now - u0) / max(1e-6, 1.0 - u0)
            env = math.exp(-damp * tau) * (1.0 - smoothstep(0.72, 1.0, tau))
            # Starts cleanly at 0 (sin), overshoots negative/upward first, then rings & damps smoothly to 0!
            return env * math.sin(2.0 * math.pi * freq * tau)

        tw1 = _twang(u, 0.70, damp=4.4, freq=2.6)
        tw2 = _twang(u, 0.72, damp=4.0, freq=2.8)
        tw3 = _twang(u, 0.74, damp=3.6, freq=3.0)

        chew = math.sin(2.0 * math.pi * 13.0 * u) * (0.4 * sweep_dn * end_fade + 0.6 * pull_env)
        p = rig.empty_pose()

        # Whole-body rear (rears tall +2.35 px & -16.0 deg so antenna_l1 can be pushed DEEPLY down into jaws
        # while the taut bowed distal whip clears y=0 cleanly!)
        body_y  = 2.30 * sit_u + 0.30 * pull_prog * end_fade - 0.08 * tug
        body_rx = -16.2 * sit_u - 2.8 * pull_prog * end_fade + 0.8 * tug
        body_ry = -2.0 * bow_u + 6.0 * pull_prog * end_fade
        body_rz = -4.5 * sit_u + 2.5 * pull_prog * end_fade
        p["body"]["position"] = [round(-0.32 * sit_u, 3), round(body_y, 3), round(0.45 * sit_u + 0.15 * pull_prog * end_fade, 3)]
        p["body"]["rotation"] = [round(body_rx, 3), round(body_ry, 3), round(body_rz, 3)]

        # Head bows DOWN (+18 deg) & LEFT (-16 deg) to meet the stretched leg in Beat 1, then lifts & pulls RIGHT
        # in Beat 2 against the taut resistance of the feeler!
        head_rx = 18.0 * bow_u + 10.0 * pull_env * (1.0 - 0.80 * pull_prog) + 2.2 * tug + 1.6 * chew
        head_ry = -16.0 * bow_u + 15.0 * pull_prog * end_fade
        head_rz = -6.0 * bow_u + 5.5 * pull_prog * end_fade
        p["head"]["rotation"] = [round(head_rx, 3), round(head_ry, 3), round(head_rz, 3)]

        # Active chewing mandibles & alternating 2-segment maxillary palps gripping & drawing the taut feeler!
        work = smoothstep(0.20, 0.33, u) * (1.0 - smoothstep(0.70, 0.82, u))
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"mandible_{tag}"]["rotation"] = [0.0, 0.0, round(s * (2.5 + 15.5 * work * (0.5 + 0.5 * chew)), 3)]
            sc = math.sin(2.0 * math.pi * 6.5 * u + (0.0 if s > 0 else math.pi)) * work
            _set_palp(
                p, tag,
                [-12.0 * work + 6.0 * sc,  s * (30.0 * work + 5.5 * sc), 0.0],
                [-14.0 * work + 7.5 * sc,  s * (36.0 * work + 6.5 * sc), 0.0],
            )

        # Left whip antenna — TAUT SPRINGY BRISTLE PHYSICS:
        #   1. Pushed DEEPER DOWN (+78 deg!) right into the mandibles & curled palps under elastic load.
        #   2. Distal l2 & l3 hold a TAUT PARABOLIC BOW (-84 deg / -20 deg) like a bent fishing rod under tension
        #      (never limp spaghetti, never dipping below y=0!), with subtle propagating elastic quiver from chewing!
        #   3. As pull_prog slides base -> tip, tension shifts smoothly out toward l2/l3 -> sudden SLIP-FREE at u=0.70
        #      triggers a damped harmonic base->mid->tip WHIP TWANG (overshoot UP past rest, rebound, settle)!
        in_mouth = smoothstep(0.14, 0.31, u) * (1.0 - smoothstep(0.66, 0.76, u))
        load_1   = in_mouth * (1.0 - 0.52 * pull_prog)
        load_2   = smoothstep(0.18, 0.34, u) * (1.0 - smoothstep(0.68, 0.78, u))
        load_3   = smoothstep(0.28, 0.52, u) * (1.0 - smoothstep(0.69, 0.79, u))
        # Propagating elastic tension quiver as jaws tug along the taut bristle
        q1 = 1.6 * chew + 2.4 * tug
        q2 = 2.4 * math.sin(2.0 * math.pi * 13.0 * u - 0.7) * work + 3.2 * tug
        q3 = 3.2 * math.sin(2.0 * math.pi * 13.0 * u - 1.4) * work + 3.8 * tug
        _set_ant(
            p, "l",
            [78.0 * load_1 + 24.0 * load_2 * pull_prog - 16.0 * tw1 + q1,
             26.0 * load_1 + 12.0 * load_2 * pull_prog - 9.0 * tw1, 0.0],
            [-84.0 * load_1 - 36.0 * load_2 * pull_prog - 22.0 * tw2 + q2,
             -32.0 * load_1 - 20.0 * load_2 * pull_prog - 11.0 * tw2, 0.0],
            [-20.0 * load_1 - 14.0 * load_2 * pull_prog - 10.0 * load_3 - 26.0 * tw3 + q3,
             -16.0 * load_1 - 12.0 * load_2 * pull_prog - 10.0 * tw3, 0.0],
        )
        # Right whip stays calmly poised up & wide out of the way
        _set_ant(
            p, "r",
            [-12.0 * sit_u + 2.0 * math.sin(2.0 * math.pi * 1.8 * u) * sit_u, 10.0 * sit_u, 0.0],
            [-5.0 * sit_u, 5.0 * sit_u, 0.0],
            [-2.0 * sit_u, 3.0 * sit_u, 0.0],
        )

        p["abdomen_1"]["rotation"] = [round(5.0 * sit_u, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(4.0 * sit_u, 3), 0.0, 0.0]

        # Pin all 5 stance legs cleanly on y=0; route leg_l1 via stretched 3D elbow-out solver (ZERO head clip!):
        #   Beat 1 (u = 0.05..0.34): tibia smoothly stretches up to ~1.35x so leg_l1 reaches UP & OVER antenna_l1
        #     at its exact world point P_ant(3.6 px) and physically PUSHES it straight down into the palps & jaws!
        #   Beat 2 (u = 0.34..0.78): foot stays locked right onto the lower feeler bend beneath the chin,
        #     guiding/pinning it as thorax rears tall & head draws the feeler smoothly through the working palps!
        #   Beat 3 (u = 0.78..0.94): foot smoothly un-stretches back to 1.0x and arcs cleanly down onto y=0!
        rig.pin_all_legs(p)
        p["leg_l1_tibia"]["scale"] = [1.0, 1.0, 1.0]
        if hook_reach > 1e-4:
            rest_foot = [6.65, 0.25, -12.15]
            rest_kdir = [0.55, 0.42, -0.72]
            rest_tdir = [0.55, -0.68, -0.48]

            # Exact world position right on the antenna_l1 shaft during Catch & Pin; as leg releases (u=0.62..0.84),
            # smoothly let go toward a calm side-out release point instead of chasing the springing whip skyward!
            contact_dist = 3.4 + 1.2 * pull_prog
            p_ant = _ant_l1_world(rig, p, contact_dist)
            off_x = 0.50 + 0.18 * sweep_dn
            off_y = 0.38 * (1.0 - sweep_dn) - 0.12 * sweep_dn
            off_z = 0.08
            ant_foot = [p_ant[0] + off_x, max(1.70, p_ant[1] + off_y), p_ant[2] + off_z]
            rel_u = smoothstep(0.60, 0.78, u)
            rel_foot = [4.80, 3.20, -13.20]
            goal_foot = [ant_foot[k] * (1.0 - rel_u) + rel_foot[k] * rel_u for k in range(3)]

            # Knee arcs high & wide outside the left eye during the catch, then lowers wide below cheek during pin
            # (angled -Z forward throughout so tibia stays far away from ry=90 deg gimbal lock!)
            hook_kdir = [0.74, 0.36, -0.56]
            pin_kdir  = [0.76, -0.32, -0.56]
            goal_kdir = [hook_kdir[k] * (1.0 - sweep_dn) + pin_kdir[k] * sweep_dn for k in range(3)]

            arc = math.sin(math.pi * hook_reach)
            kdir = [rest_kdir[k] * (1.0 - hook_reach) + goal_kdir[k] * hook_reach for k in range(3)]
            kdir[0] += 0.10 * arc
            ftgt = [rest_foot[k] * (1.0 - hook_reach) + goal_foot[k] * hook_reach for k in range(3)]
            ftgt[1] += 0.70 * arc

            p_l1 = rig.empty_pose()
            p_l1["body"]["position"] = list(p["body"]["position"])
            p_l1["body"]["rotation"] = list(p["body"]["rotation"])
            # Pass tarsus_dir_w=None so tarsus aligns cleanly with stretched tibia (zero shear!)
            _solve_leg_3d_elbow(rig, p_l1, "l1", kdir, ftgt, tarsus_dir_w=None, allow_stretch=True, max_stretch=1.45)
            w_ik = smoothstep(0.0, 0.18, hook_reach)
            for seg in ("femur", "tibia", "tarsus"):
                bn = f"leg_l1_{seg}"
                r0, r1 = p[bn]["rotation"], p_l1[bn]["rotation"]
                p[bn]["rotation"] = [round(r0[k] * (1.0 - w_ik) + r1[k] * w_ik, 3) for k in range(3)]
            s1 = p_l1["leg_l1_tibia"].get("scale", [1.0, 1.0, 1.0])
            p["leg_l1_tibia"]["scale"] = [round(1.0 + (s1[0] - 1.0) * w_ik, 3), 1.0, 1.0]

        if u < 0.05:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.05, u))
        if u > 0.94:
            return _blend_poses(rig, p, p_idle0, smoothstep(0.94, 1.0, u))
        return p

    # Exact bilateral right-side mirrors (leg_r1 + antenna_r) so crickets alternate both sides naturally!
    def _groom_right(t, L):
        return _mirror_pose_x(rig, _groom(t, L))

    def _groom_antenna_right(t, L):
        return _mirror_pose_x(rig, _groom_antenna(t, L))

    # -------------------------------------------------------------------------
    # 3. WALK (0.72 s, loop, grounded — nimble zero-slide 6-leg tripod scuttle!)
    # -------------------------------------------------------------------------
    def _walk(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        bob = 0.22 * math.sin(2.0 * ph)
        sway = 1.6 * math.sin(ph)
        p["body"]["position"] = [round(0.20 * math.sin(ph), 3), round(bob, 3), 0.0]
        p["body"]["rotation"] = [round(-1.0 + 0.8 * math.cos(2.0 * ph), 3), round(sway * 0.7, 3), round(sway * 0.6, 3)]
        p["head"]["rotation"] = [round(1.4 - 0.6 * math.cos(2.0 * ph), 3), round(-sway * 0.7, 3), 0.0]

        # Palps pat/taste ahead rhythmically as the cricket trots!
        _set_palp_wiggle(p, ph, amp=1.4, lift=3.0, curl=2.0)
        _set_whip_wave(p, ph, amp_y=6.0, amp_x=4.0)

        p["abdomen_1"]["rotation"] = [round(1.2 * math.sin(2.0 * ph - 0.4), 3), round(-sway * 0.45, 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(1.4 * math.sin(2.0 * ph - 0.8), 3), round(-sway * 0.55, 3), 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"cercus_{tag}"]["rotation"] = [round(1.8 * math.sin(2.0 * ph - 1.0), 3), round(-sway * 0.4), 0.0]

        rig.solve_tripod_gait(p, t, L, WALK_SPEED_PX, duty=0.58, lift_h=1.25, x_flare=0.22)
        return p

    # -------------------------------------------------------------------------
    # 4. HOP (0.80 s, hold, gnd->air->gnd; marks 'kick_off'@0.20s, 'land'@0.60s)
    # -------------------------------------------------------------------------
    def _hop(t, L):
        u = max(0.0, min(1.0, t / L))
        p = rig.empty_pose()

        if u < 0.25:
            c = smoothstep(0.0, 1.0, u / 0.25)
            p["body"]["position"] = [0.0, round(-1.10 * c, 3), round(0.40 * c, 3)]
            p["body"]["rotation"] = [round(-6.5 * c, 3), 0.0, 0.0]
            p["head"]["rotation"] = [round(5.0 * c, 3), 0.0, 0.0]
            p["abdomen_1"]["rotation"] = [round(2.5 * c, 3), 0.0, 0.0]
            p["abdomen_2"]["rotation"] = [round(2.0 * c, 3), 0.0, 0.0]
            _set_palp_wiggle(p, 0.0, amp=0.0, lift=14.0 * c, curl=8.0 * c)
            _set_whip_wave(p, 0.0, amp_y=0.0, amp_x=0.0, sweep_back=0.25 * c)
            rig.pin_all_legs(p)
        elif u <= 0.75:
            au = (u - 0.25) / 0.50
            arc = math.sin(math.pi * au) ** 0.80
            pitch = -15.0 * (1.0 - 2.0 * au) * math.sin(math.pi * au)
            y_base = -1.10 * (1.0 - au) + (-0.70) * au
            y_pos = y_base + 10.60 * arc
            p["body"]["position"] = [0.0, round(y_pos, 3), round(0.40 * (1.0 - au), 3)]
            p["body"]["rotation"] = [round(pitch, 3), 0.0, 0.0]
            p["head"]["rotation"] = [round(-0.45 * pitch, 3), 0.0, 0.0]
            p["abdomen_1"]["rotation"] = [round(-3.5 * arc, 3), 0.0, 0.0]
            p["abdomen_2"]["rotation"] = [round(-3.0 * arc, 3), 0.0, 0.0]
            for s, tag in ((1, "l"), (-1, "r")):
                p[f"wing_{tag}"]["rotation"] = [round(5.5 * arc, 3), round(s * 2.2 * arc, 3), 0.0]
                p[f"cercus_{tag}"]["rotation"] = [round(-5.5 * arc, 3), 0.0, 0.0]
            _set_palp_wiggle(p, 0.0, amp=0.0, lift=14.0 + 10.0 * arc, curl=10.0 + 8.0 * arc)
            _set_whip_wave(p, 0.0, amp_y=0.0, amp_x=0.0, sweep_back=0.25 + 0.55 * arc)

            p_crouch = rig.empty_pose()
            p_crouch["body"]["position"] = [0.0, -1.10, 0.40]
            p_crouch["body"]["rotation"] = [-6.5, 0.0, 0.0]
            rig.pin_all_legs(p_crouch)

            p_ext = rig.empty_pose()
            _set_hop_legs(rig, p_ext, ext=1.0, gather=0.0)

            p_gath = rig.empty_pose()
            _set_hop_legs(rig, p_gath, ext=0.0, gather=1.0)

            p_land = rig.empty_pose()
            p_land["body"]["position"] = [0.0, -0.70, 0.0]
            p_land["body"]["rotation"] = [3.0, 0.0, 0.0]
            rig.pin_all_legs(p_land)

            if au < 0.36:
                w = smoothstep(0.0, 0.36, au)
                pa, pb = p_crouch, p_ext
            elif au < 0.72:
                w = smoothstep(0.36, 0.72, au)
                pa, pb = p_ext, p_gath
            else:
                w = smoothstep(0.72, 1.0, au)
                pa, pb = p_gath, p_land

            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    p[bn]["rotation"] = [round(pa[bn]["rotation"][k] * (1.0 - w) + pb[bn]["rotation"][k] * w, 3) for k in range(3)]
        else:
            lu = (u - 0.75) / 0.25
            cush = (1.0 - smoothstep(0.0, 1.0, lu))
            p["body"]["position"] = [0.0, round(-0.70 * cush, 3), 0.0]
            p["body"]["rotation"] = [round(3.0 * cush, 3), 0.0, 0.0]
            p["head"]["rotation"] = [round(-2.0 * cush, 3), 0.0, 0.0]
            _set_palp_wiggle(p, 0.0, amp=0.0, lift=14.0 * cush, curl=8.0 * cush)
            _set_whip_wave(p, 0.0, amp_y=0.0, amp_x=0.0, sweep_back=0.25 * cush)
            rig.pin_all_legs(p)

        if u < 0.12:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.12, u))
        if u > 0.88:
            return _blend_poses(rig, p, p_idle0, smoothstep(0.88, 1.0, u))
        return p

    # -------------------------------------------------------------------------
    # 5-7. CALL_IN (0.35 s) / CALL (0.80 s, loop) / CALL_OUT (0.35 s)
    #      Evening cricket chirp: ridged tegmina lifted ~45 deg rubbing rapidly!
    # -------------------------------------------------------------------------
    def _call(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        burst = smoothstep(0.02, 0.10, u) * (1.0 - smoothstep(0.76, 0.86, u))
        rub = math.sin(6.0 * ph) * burst
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(0.18 + 0.04 * burst, 3), 0.0]
        p["body"]["rotation"] = [round(-1.5, 3), 0.0, round(0.4 * rub, 3)]
        p["head"]["rotation"] = [round(1.5, 3), 0.0, 0.0]

        p["wing_l"]["rotation"] = [
            round(43.5 + 1.8 * burst, 3),
            round(4.5 + 6.5 * rub, 3),
            round(-3.5 + 2.2 * rub, 3),
        ]
        p["wing_r"]["rotation"] = [
            round(45.5 + 1.8 * burst, 3),
            round(-4.5 - 6.5 * rub, 3),
            round(3.5 - 2.2 * rub, 3),
        ]

        _set_palp_wiggle(p, ph, amp=0.5, lift=2.0, curl=3.0)
        _set_whip_wave(p, ph, amp_y=3.0, amp_x=2.0)
        p["abdomen_1"]["rotation"] = [round(1.2 * burst, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(1.0 * burst, 3), 0.0, 0.0]

        rig.pin_all_legs(p)
        return p

    p_call0 = _call(0.0, 0.80)

    def _call_in(t, L):
        u = smoothstep(0.0, 1.0, t / L)
        p = _blend_poses(rig, p_idle0, p_call0, u)
        rig.pin_all_legs(p)
        return p

    def _call_out(t, L):
        u = smoothstep(0.0, 1.0, t / L)
        p = _blend_poses(rig, p_call0, p_idle0, u)
        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 8. HUSH (0.65 s, hold — startled freeze: drop low, feelers back, palps tucked tight!)
    # -------------------------------------------------------------------------
    def _hush(t, L):
        u = smoothstep(0.0, 0.52, t / L)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(-1.00 * u, 3), round(0.25 * u, 3)]
        p["body"]["rotation"] = [round(2.5 * u, 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(2.0 * u, 3), 0.0, 0.0]
        p["abdomen_1"]["rotation"] = [round(-1.8 * u, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-1.4 * u, 3), 0.0, 0.0]
        # Tuck palps neatly up under chin so they clear y=0 completely when crouching!
        _set_palp_wiggle(p, 0.0, amp=0.0, lift=24.0 * u, curl=14.0 * u)
        _set_whip_wave(p, 0.0, amp_y=0.0, amp_x=0.0, sweep_back=0.92 * u, droop=0.0)
        rig.pin_all_legs(p)

        if t < 0.08:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.08, t))
        return p

    p_hush_end = _hush(0.65, 0.65)

    # -------------------------------------------------------------------------
    # 9. SLIP_IN (0.75 s, hold, grounded — low head-first scuttle into cover!)
    # -------------------------------------------------------------------------
    def _slip_in(t, L):
        u = max(0.0, min(1.0, t / L))
        ph = 2.0 * math.pi * (2.0 * u)
        tuck_env = smoothstep(0.0, 0.22, u)
        p = rig.empty_pose()

        p["body"]["position"] = [round(0.14 * math.sin(ph), 3), round(-0.88 + 0.12 * math.sin(2.0 * ph), 3), round(0.25 - 0.48 * tuck_env, 3)]
        p["body"]["rotation"] = [round(3.5 + 0.6 * math.cos(2.0 * ph), 3), round(1.2 * math.sin(ph), 3), round(1.0 * math.sin(ph), 3)]
        p["head"]["rotation"] = [round(3.5, 3), round(-1.2 * math.sin(ph), 3), 0.0]
        p["abdomen_1"]["rotation"] = [round(-2.4, 3), round(-1.0 * math.sin(ph), 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.0, 3), round(-1.2 * math.sin(ph), 3), 0.0]
        _set_palp_wiggle(p, ph, amp=0.4, lift=26.0, curl=14.0)
        _set_whip_wave(p, ph, amp_y=1.2, amp_x=1.0, sweep_back=0.96, droop=0.0)

        rig.solve_tripod_gait(p, t, L / 2.0, WALK_SPEED_PX * 1.10, duty=0.58, lift_h=0.90, x_flare=0.14)
        if u < 0.16:
            return _blend_poses(rig, p_hush_end, p, smoothstep(0.0, 0.16, u))
        return p

    # -------------------------------------------------------------------------
    # 10. PEEK (1.10 s, hold, grounded — emerging feelers-first w/ curious palp drumming!)
    # -------------------------------------------------------------------------
    def _peek(t, L):
        u = max(0.0, min(1.0, t / L))
        unfurl = smoothstep(0.0, 0.42, u)
        rise = smoothstep(0.45, 0.92, u)
        probe = smoothstep(0.18, 0.45, u) * (1.0 - smoothstep(0.68, 0.94, u))
        scan = math.sin(2.0 * math.pi * 1.5 * u) * probe
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(-1.00 * (1.0 - rise), 3), round(0.25 * (1.0 - rise), 3)]
        p["body"]["rotation"] = [round(2.5 * (1.0 - rise), 3), round(2.8 * scan, 3), 0.0]
        p["head"]["rotation"] = [round(2.0 * (1.0 - rise) - 3.0 * probe, 3), round(9.0 * scan, 3), 0.0]
        p["abdomen_1"]["rotation"] = [round(-1.8 * (1.0 - rise), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-1.4 * (1.0 - rise), 3), 0.0, 0.0]

        # Palps unfurl from chin-tuck and drum curiously tasting the savanna air!
        _set_palp_wiggle(p, 2.0 * math.pi * 2.0 * u, amp=2.2 * probe, lift=24.0 * (1.0 - rise), curl=14.0 * (1.0 - rise))

        back = 0.92 * (1.0 - unfurl)
        for s, tag in ((1, "l"), (-1, "r")):
            sw = math.sin(2.0 * math.pi * 2.0 * u + (0.0 if s > 0 else 1.5))
            _set_ant(
                p, tag,
                [12.0 * back - 6.0 * probe + 4.0 * sw * probe, -s * 28.0 * back + s * (10.0 * probe + 8.0 * sw * probe), 0.0],
                [-4.0 * probe + 3.0 * sw * probe, -s * 12.0 * back + s * (6.0 * sw * probe), 0.0],
                [-2.0 * probe, -s * 8.0 * back + s * (5.0 * sw * probe), 0.0],
            )
        rig.pin_all_legs(p)
        if u < 0.12:
            return _blend_poses(rig, p_hush_end, p, smoothstep(0.0, 0.12, u))
        if u > 0.88:
            return _blend_poses(rig, p, p_idle0, smoothstep(0.88, 1.0, u))
        return p

    # -------------------------------------------------------------------------
    # 11. EAT (1.80 s, loop, grounded — palps scoop & tuck grass into scissoring jaws!)
    # -------------------------------------------------------------------------
    def _eat(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        dip = 0.5 - 0.5 * math.cos(ph)
        nibble = 0.5 + 0.5 * math.sin(8.0 * ph)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(-0.48 * dip, 3), round(-0.16 * dip, 3)]
        p["body"]["rotation"] = [round(4.2 * dip + 0.6 * dip * math.sin(4.0 * ph), 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(6.8 * dip + 1.6 * dip * math.sin(4.0 * ph), 3), round(2.8 * dip * math.sin(2.0 * ph), 3), 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"mandible_{tag}"]["rotation"] = [0.0, 0.0, round(s * (2.0 + 16.0 * dip * nibble), 3)]
            # Alternating scooping/tucking palp motion like tiny hands feeding the mouth!
            sc = math.sin(4.0 * ph + (0.0 if s > 0 else math.pi)) * dip
            _set_palp(
                p, tag,
                [-12.0 * dip + 8.0 * sc, s * (16.0 * dip + 10.0 * sc), 0.0],
                [-14.0 * dip + 10.0 * sc, s * (20.0 * dip + 12.0 * sc), 0.0],
            )
            _set_ant(
                p, tag,
                [-6.0 * dip + 2.0 * dip * math.sin(4.0 * ph + (0.0 if s > 0 else 1.4)), s * (-4.0 * dip + 3.0 * math.sin(2.0 * ph)), 0.0],
                [-4.0 * dip, s * (-2.0 * dip), 0.0],
                [-2.0 * dip, 0.0, 0.0],
            )

        p["abdomen_1"]["rotation"] = [round(-2.0 * dip + 1.4 * math.sin(2.0 * ph), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-1.6 * dip + 1.2 * math.sin(2.0 * ph - 0.5), 3), 0.0, 0.0]

        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 12. IN_FANGS (1.00 s, loop, airborne — limp dangling pose in spider fangs!)
    # -------------------------------------------------------------------------
    def _in_fangs(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        sw = math.sin(ph)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, 0.0, 0.0]
        p["body"]["rotation"] = [round(2.0 + 0.8 * sw, 3), 0.0, round(1.4 * sw, 3)]
        p["head"]["rotation"] = [round(14.0 + 1.2 * sw, 3), 0.0, 0.0]
        p["abdomen_1"]["rotation"] = [round(-5.5 - 1.0 * sw, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-6.5 - 1.2 * sw, 3), 0.0, 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"mandible_{tag}"]["rotation"] = [0.0, 0.0, round(s * 4.0, 3)]
            p[f"cercus_{tag}"]["rotation"] = [round(-12.0 - 1.5 * sw, 3), 0.0, 0.0]
            _set_palp(p, tag, [16.0 + 2.0 * sw, 0.0, 0.0], [18.0 + 2.5 * sw, 0.0, 0.0])
            _set_ant(
                p, tag,
                [42.0 + 2.0 * sw, s * 10.0, 0.0],
                [26.0 + 2.5 * math.sin(ph - 0.4), 0.0, 0.0],
                [18.0 + 2.5 * math.sin(ph - 0.8), 0.0, 0.0],
            )

        for key in ("l1", "r1", "l2", "r2"):
            idx = int(key[1])
            rig.set_leg_fk(p, key, -10.0, -18.0 + 1.5 * sw * idx, -52.0, -24.0, body_comp=False)
        for key in ("l3", "r3"):
            lg = rig.legs[key]
            rig.set_leg_fk(
                p, key,
                8.0,
                (-14.0 - lg["a0"][0]) + 1.5 * sw,
                (-66.0 - lg["a0"][1]),
                (-28.0 - lg["a0"][2]),
                body_comp=False,
            )
        return p

    # -------------------------------------------------------------------------
    # 13. DEATH (0.75 s, hold, grounded — clean curl safely above y=0.000!)
    # -------------------------------------------------------------------------
    def _death(t, L):
        u = ease(t / L)
        u_leg = smoothstep(0.0, 0.52, t / L)
        u_drop = smoothstep(0.18, 1.0, t / L)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(-1.35 * u_drop, 3), 0.0]
        p["body"]["rotation"] = [round(1.5 * u, 3), 0.0, round(5.5 * u, 3)]
        p["head"]["rotation"] = [round(2.0 * u, 3), round(-5.0 * u, 3), round(2.5 * u, 3)]
        p["abdomen_1"]["rotation"] = [round(-2.0 * u, 3), round(3.0 * u, 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.0 * u, 3), round(4.0 * u, 3), 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            _set_palp(p, tag, [-22.0 * u, s * 10.0 * u, 0.0], [-18.0 * u, s * 14.0 * u, 0.0])
            _set_ant(
                p, tag,
                [8.0 * u, s * (-20.0 * u), 0.0],
                [4.0 * u, s * (-10.0 * u), 0.0],
                [2.0 * u, s * (-6.0 * u), 0.0],
            )
            p[f"cercus_{tag}"]["rotation"] = [round(-4.0 * u, 3), 0.0, 0.0]

        for key in ("l1", "r1", "l2", "r2"):
            rig.set_leg_fk(p, key, -14.0 * u_leg, 36.0 * u_leg, -78.0 * u_leg, -34.0 * u_leg, body_comp=False)
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"leg_{tag}3_femur"]["rotation"]  = [0.0, round(s * -8.0 * u_leg, 3), round(s * -20.0 * u_leg, 3)]
            p[f"leg_{tag}3_tibia"]["rotation"]  = [0.0, 0.0, round(s * -44.0 * u_leg, 3)]
            p[f"leg_{tag}3_tarsus"]["rotation"] = [0.0, 0.0, round(s * 20.0 * u_leg, 3)]

        if t < 0.10:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.10, t))
        return p

    # -------------------------------------------------------------------------
    # 14. STRUGGLE (1.20 s, loop, grounded: the driver ants have it by the legs; for Claude's docs/plans/driver-ants-behaviour.md)
    # -------------------------------------------------------------------------
    def _struggle(t, L):
        """Pressed low, it heaves twice a loop: one hind leg shoves back, then the other, the body thrown to that side."""
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u

        def shove(at):
            d = (u - at) % 1.0
            return smoothstep(0.0, 0.10, d) * (1.0 - smoothstep(0.16, 0.40, d))

        left, right = shove(0.08), shove(0.58)
        both, side = left + right, left - right
        p = rig.empty_pose()
        # (its held feet stay in the ants' jaws, client/HeldLegs: the more it heaves, the more its legs are seen to pull and give)
        p["body"]["position"] = [round(0.7 * side, 3), round(1.0 * both, 3), round(-1.3 * both, 3)]
        p["body"]["rotation"] = [round(-5.0 * both, 3), round(9.0 * side, 3), round(8.0 * side, 3)]
        p["head"]["rotation"] = [round(-6.0 * both, 3), round(-9.0 * side, 3), 0.0]
        p["abdomen_1"]["rotation"] = [round(3.0 * both, 3), round(-7.0 * side, 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(3.0 * both, 3), round(-9.0 * side, 3), 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"cercus_{tag}"]["rotation"] = [round(6.0 * both, 3), 0.0, 0.0]
            _set_palp(p, tag, [6.0 * math.sin(2 * ph), 0.0, 0.0], [8.0 * math.sin(2 * ph - 0.6), 0.0, 0.0])
            _set_ant(
                p, tag,
                [-10.0 * both + 4.0 * math.sin(ph), s * 8.0 * math.sin(ph + s * 0.7), 0.0],
                [8.0 * math.sin(ph - 0.6 + s * 0.5), s * 7.0 * math.sin(ph - 0.5), 0.0],
                [10.0 * math.sin(ph - 1.2 + s * 0.5), s * 8.0 * math.sin(ph - 1.0), 0.0],
            )
        for i, key in enumerate(("l1", "r2", "r1", "l2")):
            w = max(0.0, math.sin(ph + i * math.pi / 2.0))
            rig.set_leg_fk(p, key, 5.0 * math.sin(ph + i * 1.7), 13.0 * w, -9.0 * w, -4.0 * w, body_comp=True)
        for key, k in (("l3", left), ("r3", right)):
            rig.set_leg_fk(p, key, 9.0 * k, -16.0 * k, 30.0 * k, 6.0 * k, body_comp=True)
        return p

    clips = {
        "idle":                build_clip(3.00, lambda t: _idle(t, 3.00),                30, loop=True),
        "groom":               build_clip(2.20, lambda t: _groom(t, 2.20),               44, loop="hold"),
        "groom_right":         build_clip(2.20, lambda t: _groom_right(t, 2.20),         44, loop="hold"),
        "groom_antenna":       build_clip(2.90, lambda t: _groom_antenna(t, 2.90),       58, loop="hold"),
        "groom_antenna_right": build_clip(2.90, lambda t: _groom_antenna_right(t, 2.90), 58, loop="hold"),
        "walk":                build_clip(0.72, lambda t: _walk(t, 0.72),                24, loop=True),
        "hop":           build_clip(0.80, lambda t: _hop(t, 0.80),           32, loop="hold"),
        "call_in":       build_clip(0.35, lambda t: _call_in(t, 0.35),       10, loop="hold"),
        "call":          build_clip(0.80, lambda t: _call(t, 0.80),          28, loop=True),
        "call_out":      build_clip(0.35, lambda t: _call_out(t, 0.35),      10, loop="hold"),
        "hush":          build_clip(0.65, lambda t: _hush(t, 0.65),          16, loop="hold"),
        "slip_in":       build_clip(0.75, lambda t: _slip_in(t, 0.75),       24, loop="hold"),
        "peek":          build_clip(1.10, lambda t: _peek(t, 1.10),          26, loop="hold"),
        "eat":           build_clip(1.80, lambda t: _eat(t, 1.80),           30, loop=True),
        "in_fangs":      build_clip(1.00, lambda t: _in_fangs(t, 1.00),      16, loop=True),
        "death":         build_clip(0.75, lambda t: _death(t, 0.75),         16, loop="hold"),
        "struggle":      build_clip(1.20, lambda t: _struggle(t, 1.20),      36, loop=True),
    }

    clips["hop"]["timeline"]  = {"0.20": "kick_off", "0.60": "land"}
    clips["call"]["timeline"] = {"0": "call_loop 0.80"}

    for c in clips.values():
        _unwrap_clip_rotations(c)
    return clips


def build_body_plan(bones):
    return {
        "model": "field_cricket",
        "about": (
            "African Field Cricket (Gryllus bimaculatus) — Savanna Singing Insects ambience. "
            "39 bones (incl. 2-segment articulated maxillary palps), 65m/66f cubes, 0 clashes, 0.213b body at "
            "MODEL_SCALE=0.132, 2 shared-atlas 256x256 opaque RGB coats (Savanna Walnut & Classic Ebony), Male+Female geos, 16 clips."
        ),
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": ["mandible_l", "mandible_r"],
            "antennae": {
                "left":  ["antenna_l1", "antenna_l2", "antenna_l3"],
                "right": ["antenna_r1", "antenna_r2", "antenna_r3"],
            },
        },
        "chain": ["head", "body", "abdomen_1", "abdomen_2"],
        "legs": {
            k: [f"leg_{k}_femur", f"leg_{k}_tibia", f"leg_{k}_tarsus"]
            for k in LEG_KEYS
        },
        "bones": {b["name"]: b["name"] for b in bones},
        "checks": {
            "about": "Offline checks for tools/clip_check.py (MODEL_SCALE=0.132 -> px=0.00825 blocks/px).",
            "px": round(cricket_mod.MODEL_SCALE / 16.0, 7),
            "blend": 4,
            "walks": {"walk": WALK_SPEED_PX},
            "air": ["in_fangs"],
            "feet_parts": ["tarsus"],
            "feet_free": ["groom", "groom_right", "groom_antenna", "groom_antenna_right", "hop", "slip_in", "in_fangs", "death", "struggle"],
            "feet_up_ok": {
                "groom": ["l1"],
                "groom_right": ["r1"],
                "groom_antenna": ["l1"],
                "groom_antenna_right": ["r1"],
                "hop": "*",
                "in_fangs": "*",
                "death": "*",
            },
            "tuck_ok": ["groom", "groom_right", "groom_antenna", "groom_antenna_right", "hop", "hush", "slip_in", "in_fangs", "death", "struggle"],
            "body_bones": ["body"],
            "switches": [
                ["idle",                "walk"],
                ["walk",                "idle"],
                ["idle",                "groom"],
                ["groom",               "idle"],
                ["idle",                "groom_right"],
                ["groom_right",         "idle"],
                ["idle",                "groom_antenna"],
                ["groom_antenna",       "idle"],
                ["idle",                "groom_antenna_right"],
                ["groom_antenna_right", "idle"],
                ["idle",          "hop"],
                ["hop",           "idle"],
                ["idle",          "call_in"],
                ["call_in",       "call"],
                ["call",          "call_out"],
                ["call_out",      "idle"],
                ["idle",          "hush"],
                ["hush",          "peek"],
                ["hush",          "slip_in"],
                ["slip_in",       "peek"],
                ["peek",          "idle"],
                ["idle",          "eat"],
                ["eat",           "idle"],
                ["idle",          "death"],
            ],
        },
    }


def main():
    raw_male = cricket_mod.build_bones("male")
    clips = build_cricket_clips(raw_male)
    plan = build_body_plan(raw_male)

    res_walnut = cricket_mod.build_painted_pair("savanna_walnut")
    res_ebony  = cricket_mod.build_painted_pair("classic_ebony")
    ub_m, ub_f, rows_walnut, tw, th = res_walnut["male"], res_walnut["female"], res_walnut["rows"], res_walnut["tex_w"], res_walnut["tex_h"]
    rows_ebony, tw2, th2 = res_ebony["rows"], res_ebony["tex_w"], res_ebony["tex_h"]
    assert (tw, th) == (tw2, th2), "Shared-atlas coats must share exact texture dimensions!"

    files = {
        "geo/entity/field_cricket.geo.json":              geo("field_cricket", ub_m, tw, th, (0.50, 0.24, [0.0, 0.10, 0.0])),
        "geo/entity/field_cricket_female.geo.json":       geo("field_cricket_female", ub_f, tw, th, (0.50, 0.24, [0.0, 0.10, 0.0])),
        "textures/entity/field_cricket.png":              png(rows_walnut),
        "textures/entity/field_cricket_ebony.png":        png(rows_ebony),
        "animations/entity/field_cricket.animation.json": animations(clips),
        "body_plans/field_cricket.json":                  plan,
    }
    write_assets(files, mod="savanna", faces=True)

    # Remove old superseded field_cricket_russet.png if present
    old_tex = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "textures" / "entity" / "field_cricket_russet.png"
    if old_tex.exists():
        old_tex.unlink()
        print("removed superseded", old_tex.relative_to(ROOT))

    # Register in body_plans/index.json if not already listed
    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    idx_data = json.loads(idx_path.read_text(encoding="utf-8"))
    if "field_cricket" not in idx_data["plans"]:
        idx_data["plans"].append("field_cricket")
        idx_path.write_text(json.dumps(idx_data, indent=1) + "\n", encoding="utf-8")
        print("registered field_cricket in body_plans/index.json")

    print(
        f"Exported African Field Cricket v2: {len(raw_male)} bones, "
        f"{sum(len(b.get('cubes', [])) for b in ub_m)}m / {sum(len(b.get('cubes', [])) for b in ub_f)}f boxes, "
        f"2 RGB coats ({tw}x{th}), {len(clips)} clips (walk={WALK_SPEED_B:.4f} b/s)!"
    )


if __name__ == "__main__":
    main()
