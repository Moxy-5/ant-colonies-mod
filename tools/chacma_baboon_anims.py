"""Chacma Baboon (Papio ursinus) — Bespoke Primate Animation & BlockMoves Engine.

First Monkey & First Primate in the Animal Maker Engine (`antcolonies:chacma_baboon`, savanna,
`upright_four_legs`, MODEL_SCALE = 0.50 -> 32.0 model px = 1.0 block, px = 0.03125 blocks/px).

Harnesses the full 35-bone primate rig:
  - Exact 2-bone analytical IK (`two_bone`) for front arms (`arm_l/r_{upper,fore,hand}`) & hind legs
    (`leg_l/r_{thigh,shin,foot}`), with backward primate elbows (+Z pole) & forward primate knees (-Z pole)
  - Articulated curlable 4-finger grasping rigs (`arm_l/r_fingers`) for foraging, eating & grooming
  - Full 9-bone expressive primate facial rig (`brow_l/r`, `lid_l/r`, `pupil_l/r`, `ear_l/r`, `jaw`, `tongue`):
    eye-first saccades, pale brow/eyelid threat flashes, asymmetric curious brow lifts, friendly lip-smacking,
    explosive "WAHOO!" alarm barks, and realistic 62-deg canine threat yawns!
  - 2nd-order damped spring physics (`secondary_lag`) driving the 5-bone broken-stick baboon tail (`tail_1..5`)

Clip Suite (19 Primate Character & Locomotion Clips + 2 BlockMoves = 21 Clips):
  Locomotion:  idle, walk (diagonal-sequence primate gait!), run (bounding rotary gallop!)
  Posture:     sit_down, sit (ischial callosity rest), sit_up, sleep (huddled cliff-sit sleep)
  Dexterity:   forage (one-handed ground pluck & inspect), eat_hand, sit_groom (with lip-smack), drink
  Social/Mood: threat_display (62-deg canine yawn + brow/lid flash), alert_bark ("wahoo!"),
               lip_smack (appeasement greeting), mood_curious (head-tilt & eye-track), mood_angry (ground-slap stare)
  Combat/Life: bite_swipe (knuckle swipe + canine bite), hit_recoil, death
  BlockMoves:  step_up_1000, step_down_1000 (32.0 px = 1.0 block agile primate vault & drop)
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import (  # noqa: E402
    aim, euler, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub,
)
from motion_kit import (  # noqa: E402
    ease, pulse, quadruped_gait, ramp, secondary_lag, two_bone,
)


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def _lerp_deg(a, b, w):
    """Shortest-arc component-wise Euler angle blend between a and b (prevents 360-deg IK<->FK flips)."""
    out = []
    for k in range(3):
        d = (b[k] - a[k] + 180.0) % 360.0 - 180.0
        out.append(a[k] + d * w)
    return out


def _unwrap(made):
    """Keep consecutive rotation keyframes within 180 deg so GeckoLib never interpolates the long way round."""
    for chans in made.get("bones", {}).values():
        keys = chans.get("rotation")
        if not keys:
            continue
        prev = None
        for tk in sorted(keys, key=float):
            v = list(keys[tk])
            if prev is not None:
                for i in range(3):
                    while v[i] - prev[i] > 180.0:
                        v[i] -= 360.0
                    while v[i] - prev[i] < -180.0:
                        v[i] += 360.0
            keys[tk] = [round(x, 3) for x in v]
            prev = v


class BaboonRig:
    """Exact pivot measurements, 2-bone primate arm/leg IK solver, and 9-bone expressive facial rig."""

    def __init__(self, raw_bones):
        self.by_name = {b["name"]: b for b in raw_bones}
        self.piv = {b["name"]: list(b["pivot"]) for b in raw_bones}
        self.parent = {b["name"]: b.get("parent") for b in raw_bones}

        self.fore = {}
        for tag, sname, side in (("fl", "l", 1), ("fr", "r", -1)):
            sh = self.piv[f"arm_{sname}_upper"]
            el = self.piv[f"arm_{sname}_fore"]
            wr = self.piv[f"arm_{sname}_hand"]
            fs = self.piv.get(f"food_socket_{sname}", wr)
            self.fore[tag] = {
                "side": side, "sname": sname,
                "sh": sh, "el": el, "wr": wr,
                "food": fs,
                "food_local": vsub(fs, wr),
                "v1": vsub(el, sh), "v2": vsub(wr, el),
                "l1": vlen(vsub(el, sh)), "l2": vlen(vsub(wr, el)),
                "rest_y": wr[1],
            }

        self.mouth_anchor = list(self.piv.get("mouth_anchor", [0.0, 24.9, -29.8]))

        self.hind = {}
        for tag, sname, side in (("bl", "l", 1), ("br", "r", -1)):
            hp = self.piv[f"leg_{sname}_thigh"]
            kn = self.piv[f"leg_{sname}_shin"]
            an = self.piv[f"leg_{sname}_foot"]
            self.hind[tag] = {
                "side": side, "sname": sname,
                "hp": hp, "kn": kn, "an": an,
                "v1": vsub(kn, hp), "v2": vsub(an, kn),
                "l1": vlen(vsub(kn, hp)), "l2": vlen(vsub(an, kn)),
                "rest_y": an[1],
            }

        low_zs = [c["origin"][2] for b in raw_bones for c in b.get("cubes", []) if c["origin"][1] < 32.5]
        self.low_front_z = min(low_zs) if low_zs else -22.0

    def fk_world(self, pose, target_bones=("root", "hips", "waist", "chest", "neck", "head")):
        ident = [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]
        mats, origs = {}, {}

        def eval_bone(name):
            if name in mats:
                return mats[name], origs[name]
            par = self.parent.get(name)
            mp, op = (ident, [0.0, 0.0, 0.0]) if par is None else eval_bone(par)
            ch = pose.get(name, {})
            r_deg = ch.get("rotation", [0.0, 0.0, 0.0])
            t_loc = ch.get("position", [0.0, 0.0, 0.0])
            rl = euler(r_deg)
            piv = self.piv[name]
            mw = mat_mul(mp, rl)
            shift_in_p = vadd(vadd(t_loc, piv), [-c for c in mat_vec(rl, piv)])
            ow = vadd(op, mat_vec(mp, shift_in_p))
            mats[name], origs[name] = mw, ow
            return mw, ow

        for b in target_bones:
            if b in self.by_name:
                eval_bone(b)
        return mats, origs

    def world_pt(self, mats, origs, bone, rest_pt):
        return vadd(origs[bone], mat_vec(mats[bone], rest_pt))

    def set_face(
        self, pose,
        look_x=0.0, look_y=0.0,
        blink=0.0, lid_flash=0.0,
        brow_l=0.0, brow_r=0.0, brow_tilt_l=0.0, brow_tilt_r=0.0,
        ear_l=0.0, ear_r=0.0,
        jaw=0.0, tongue_rot=0.0, tongue_ext=0.0,
    ):
        """Drive all 9 expressive primate facial bones smoothly with zero eye/tooth clipping.

        - look_x/look_y: binocular pupil saccades in model px (clamped inside amber iris!)
        - blink: 0..1 (1 = fully closed eye; smooth hooded eyelid descent + vertical scale)
        - lid_flash: 0..1 (threat pale-eyelid exposure lifting upper lid slightly upward)
        - brow_l/r: -1 (fierce angry furrow) .. +1 (high threat/curious brow flash!)
        - ear_l/r:  -1 (pinned back in anger/sprint) .. +1 (perked alertly forward!)
        - jaw:      0..64 deg downward opening (clamped >= 0 so lower canines NEVER poke upper lip!)
        """
        lx = _clamp(look_x, -0.34, 0.34)
        ly = _clamp(look_y, -0.14, 0.12)
        bl = _clamp(blink, 0.0, 1.0)
        fl = _clamp(lid_flash, 0.0, 1.0) * (1.0 - bl)
        jw = _clamp(jaw, 0.0, 64.0)

        for sname, s, br, bt, er in (
            ("l",  1, brow_l, brow_tilt_l, ear_l),
            ("r", -1, brow_r, brow_tilt_r, ear_r),
        ):
            # Supraorbital brow visor: lifts & pitches back on flash/surprise, lowers & angles inward on anger
            by = 0.56 * max(0.0, br) - 0.30 * max(0.0, -br)
            bz = 0.14 * max(0.0, br) - 0.08 * max(0.0, -br)
            brx = -12.0 * max(0.0, br) + 8.0 * max(0.0, -br)
            brz = s * (5.0 * max(0.0, br) - 7.0 * max(0.0, -br) + bt)
            pose[f"brow_{sname}"] = {
                "position": [0.0, by, bz],
                "rotation": [brx, 0.0, brz],
            }
            # Hooded upper eyelid: closes cleanly across slim 1.12 px almond eye on blink, lifts on pale-lid threat flash
            lid_y = -0.58 * bl + 0.14 * fl
            lid_sy = 1.0 + 2.20 * bl + 0.16 * fl
            pose[f"lid_{sname}"] = {
                "position": [0.0, lid_y, 0.0],
                "scale": [1.0, lid_sy, 1.0],
            }
            # Tracking primate pupils (recessed cleanly inside amber irises!)
            pose[f"pupil_{sname}"] = {
                "position": [lx, ly, 0.0],
            }
            # Expressive primate ears (perk forward vs flatten/pin back)
            pose[f"ear_{sname}"] = {
                "rotation": [0.0, s * (14.0 * max(0.0, er) - 24.0 * max(0.0, -er)), s * (-7.0 * max(0.0, -er))],
            }

        pose["jaw"] = {"rotation": [jw, 0.0, 0.0]}
        pose["tongue"] = {
            "rotation": [_clamp(tongue_rot, -10.0, 22.0), 0.0, 0.0],
            "position": [0.0, 0.12 * max(0.0, tongue_ext), -0.75 * _clamp(tongue_ext, 0.0, 1.0)],
        }

    def solve_hand_to_mouth(
        self, pose, tag, base_spec, w_mouth,
        lip_offset=(0.0, -0.45, -1.15),
        arc_out=2.6,
        supinate_deg=108.0,
        hand_cup_x=66.0,
        pinch_w=1.0,
    ):
        """Closed-loop 2-pass IK helper that brings `food_socket_l/r` cleanly right to live `mouth_anchor`!

        Blends smoothly from `base_spec` (w_mouth=0) to full hand-to-mouth feeding (w_mouth=1):
          1. Reads live world position of `mouth_anchor` on `head` (adapts to head pitch/yaw/breath).
          2. Protracts `clavicle_*` forward & inward so the arm clears the shaggy chest mantle.
          3. Runs 2-pass exact food-socket compensation so pinched fingertips arrive at `mouth_anchor + lip_offset`
             with natural forearm supination (`arm_*_wrist_roll`) and zero snout/chest clipping!
        """
        f = self.fore[tag]
        sn = f["sname"]
        side = f["side"]
        w = _clamp(w_mouth, 0.0, 1.0)
        if w <= 1e-4:
            return dict(base_spec)

        # Live world mouth position from current spine + head pose
        mh, oh = self.fk_world(pose, ("root", "hips", "waist", "chest", "neck", "head", "mouth_anchor"))
        mw = self.world_pt(mh, oh, "mouth_anchor", self.mouth_anchor)
        food_tgt = [
            mw[0] + side * 0.35 + lip_offset[0],
            mw[1] + lip_offset[1],
            mw[2] + lip_offset[2],
        ]

        # Protracted clavicle at peak reach
        cl_base = list(base_spec.get("clavicle", [0.0, 0.0, 0.0]))
        cl_pos_base = list(base_spec.get("clavicle_pos", [0.0, 0.0, 0.0]))
        cl_mouth = [-6.0, -side * 22.0, side * 10.0]
        cl_pos_mouth = [-side * 0.85, 0.85, -1.85]

        # Natural primate elbow pole (tucked cleanly outside & below chest barrel)
        pole_base = list(base_spec.get("pole", [side * 0.28, 0.0, 1.0]))
        pole_mouth = [side * 0.72, -0.78, 0.55]

        wroll_base = float(base_spec.get("wrist_roll", 0.0))
        wroll_mouth = -side * supinate_deg

        # First determine exact wrist position at w=1 using 2-pass closed-loop food_socket convergence
        # (evaluate in a tiny copy of pose so we never pollute caller's pose!)
        tmp_pose = {k: {ck: list(cv) for ck, cv in v.items()} for k, v in pose.items()}
        wr_est = [food_tgt[0] + side * 1.6, food_tgt[1] - 2.6, food_tgt[2] + 2.2]
        hand_loc_mouth = [hand_cup_x, -side * 8.0, side * 6.0]

        for _ in range(2):
            tmp_spec = {
                "clavicle": cl_mouth,
                "clavicle_pos": cl_pos_mouth,
                "pos": wr_est,
                "pole": pole_mouth,
                "wrist_roll": wroll_mouth,
                "hand_local": hand_loc_mouth,
                "fingers": 62.0 * pinch_w,
                "thumb": 56.0 * pinch_w,
            }
            # Solve just this arm inside tmp_pose
            tmp_pose[f"clavicle_{sn}"] = {"rotation": cl_mouth, "position": cl_pos_mouth}
            tm, to = self.fk_world(tmp_pose, ("root", "hips", "waist", "chest", f"clavicle_{sn}"))
            m_par = tm[f"clavicle_{sn}"]
            mt_par = transpose(m_par)
            sh_w = self.world_pt(tm, to, f"clavicle_{sn}", f["sh"])
            el_w, wr_eff, _ = two_bone(sh_w, f["l1"], f["l2"], wr_est, pole_mouth, reach=0.985)
            r1 = rot(aim(f["v1"], mat_vec(mt_par, vsub(el_w, sh_w))))
            m1_w = mat_mul(m_par, euler(r1))
            r2 = rot(aim(f["v2"], mat_vec(transpose(m1_w), vsub(wr_eff, el_w))))
            tmp_pose[f"arm_{sn}_upper"] = {"rotation": r1}
            tmp_pose[f"arm_{sn}_fore"] = {"rotation": r2}
            tmp_pose[f"arm_{sn}_wrist_roll"] = {"rotation": [0.0, wroll_mouth, 0.0]}
            tmp_pose[f"arm_{sn}_hand"] = {"rotation": hand_loc_mouth}
            tm2, to2 = self.fk_world(
                tmp_pose,
                ("root", "hips", "waist", "chest", f"clavicle_{sn}",
                 f"arm_{sn}_upper", f"arm_{sn}_fore", f"arm_{sn}_wrist_roll",
                 f"arm_{sn}_hand", f"food_socket_{sn}"),
            )
            fs_w = self.world_pt(tm2, to2, f"food_socket_{sn}", f["food"])
            err = vsub(food_tgt, fs_w)
            wr_est = vadd(wr_est, err)

        # Also evaluate base hand_local at w=0 so wrist rotation blends smoothly with zero gimbal snap!
        if "hand_local" in base_spec:
            hand_loc_base = list(base_spec["hand_local"])
        else:
            tmp_pose[f"clavicle_{sn}"] = {"rotation": cl_base, "position": cl_pos_base}
            tm, to = self.fk_world(tmp_pose, ("root", "hips", "waist", "chest", f"clavicle_{sn}"))
            m_par = tm[f"clavicle_{sn}"]
            sh_w = self.world_pt(tm, to, f"clavicle_{sn}", f["sh"])
            bp = list(base_spec.get("pos", f["wr"]))
            el_b, wr_b, _ = two_bone(sh_w, f["l1"], f["l2"], bp, pole_base, reach=0.988)
            r1b = rot(aim(f["v1"], mat_vec(transpose(m_par), vsub(el_b, sh_w))))
            m1b = mat_mul(m_par, euler(r1b))
            r2b = rot(aim(f["v2"], mat_vec(transpose(m1b), vsub(wr_b, el_b))))
            m2b = mat_mul(m1b, euler(r2b))
            mrb = mat_mul(m2b, euler([0.0, wroll_base, 0.0])) if abs(wroll_base) > 1e-4 else m2b
            hw_b = euler([base_spec.get("toe", 0.0), base_spec.get("yaw", 0.0), base_spec.get("roll", 0.0)])
            hand_loc_base = rot(mat_mul(transpose(mrb), hw_b))

        def lerp3(a3, b3, t):
            return [a3[k] + (b3[k] - a3[k]) * t for k in range(3)]

        # Curved natural feeding arc (bows gently outward/forward mid-lift to clear chest & chin!)
        bp = list(base_spec.get("pos", f["wr"]))
        arc = math.sin(math.pi * w)
        pos_out = lerp3(bp, wr_est, w)
        pos_out[0] += side * arc_out * arc
        pos_out[2] -= 1.4 * arc

        out = dict(base_spec)
        out.pop("toe", None)
        out.pop("yaw", None)
        out.pop("roll", None)
        out["clavicle"] = lerp3(cl_base, cl_mouth, w)
        out["clavicle_pos"] = lerp3(cl_pos_base, cl_pos_mouth, w)
        out["pos"] = pos_out
        out["pole"] = lerp3(pole_base, pole_mouth, w)
        out["wrist_roll"] = wroll_base + (wroll_mouth - wroll_base) * w
        out["hand_local"] = _lerp_deg(hand_loc_base, hand_loc_mouth, w)
        f_base = float(base_spec.get("fingers", 0.0))
        t_base = float(base_spec.get("thumb", 0.0)) if not isinstance(base_spec.get("thumb", 0.0), (list, tuple)) else 0.0
        out["fingers"] = f_base + (62.0 * pinch_w - f_base) * w
        out["thumb"] = t_base + (58.0 * pinch_w - t_base) * w
        return out

    def solve_legs(self, pose, targets):
        """Hybrid Planted-IK / Expressive-FK solver for primate arms (clavicle, elbow, wrist_roll,
        hand, thumb, fingers) & hind legs.

        Each arm target spec may provide:
          - Ground/world IK: {"pos": [x, y, z], "toe": deg, "yaw": deg, "roll": deg, "pole": [...],
                              "clavicle": [rx, ry, rz], "clavicle_pos": [dx, dy, dz],
                              "wrist_roll": deg, "hand_local": [rx, ry, rz],
                              "thumb": deg or [rx, ry, rz], "fingers": deg}
          - Direct FK:       {"fk": (r_upper, r_lower, r_hand_or_foot), ...}
          - Smooth blend:    {"pos": ..., "fk": ..., "fk_blend": 0..1}
        """
        # Write clavicle channels BEFORE evaluating FK so arm IK sees protracted shoulder positions!
        for tag in ("fl", "fr"):
            sn = self.fore[tag]["sname"]
            spec = targets.get(tag, {})
            if f"clavicle_{sn}" in self.by_name:
                cr = list(spec.get("clavicle", [0.0, 0.0, 0.0]))
                cp = list(spec.get("clavicle_pos", [0.0, 0.0, 0.0]))
                ch = {"rotation": cr}
                if any(abs(v) > 1e-5 for v in cp):
                    ch["position"] = cp
                pose[f"clavicle_{sn}"] = ch

        fk_bones = ["root", "hips", "waist", "chest"]
        for sn in ("l", "r"):
            if f"clavicle_{sn}" in self.by_name:
                fk_bones.append(f"clavicle_{sn}")
        mats, origs = self.fk_world(pose, fk_bones)
        m_hips = mats["hips"]
        mt_hips = transpose(m_hips)

        for tag in ("fl", "fr"):
            f = self.fore[tag]
            sn = f["sname"]
            side = f["side"]
            spec = targets.get(tag, {})
            fk = spec.get("fk")
            fb = spec.get("fk_blend", 1.0 if (fk is not None and "pos" not in spec) else 0.0)
            fing = spec.get("fingers", 0.0)
            pose[f"arm_{sn}_fingers"] = {"rotation": [fing, 0.0, 0.0]}

            # Articulated opposable thumb (scalar = pinch amount 0..1 or degrees; 3-list = explicit Euler)
            if f"arm_{sn}_thumb" in self.by_name:
                th = spec.get("thumb", 0.0)
                if isinstance(th, (list, tuple)):
                    pose[f"arm_{sn}_thumb"] = {"rotation": list(th)}
                else:
                    # Positive pinch swings thumb inward (+Y for r / -Y for l) and curls down (+X) toward fingertips!
                    pose[f"arm_{sn}_thumb"] = {"rotation": [0.75 * th, -side * 0.85 * th, side * 0.40 * th]}

            wroll_deg = float(spec.get("wrist_roll", 0.0))
            if f"arm_{sn}_wrist_roll" in self.by_name:
                pose[f"arm_{sn}_wrist_roll"] = {"rotation": [0.0, wroll_deg, 0.0]}

            if fk is not None and fb >= 0.999:
                pose[f"arm_{sn}_upper"] = {"rotation": list(fk[0])}
                pose[f"arm_{sn}_fore"]  = {"rotation": list(fk[1])}
                pose[f"arm_{sn}_hand"]  = {"rotation": list(fk[2])}
                continue

            par_b = f"clavicle_{sn}" if f"clavicle_{sn}" in mats else "chest"
            m_par = mats[par_b]
            mt_par = transpose(m_par)
            sh_w = self.world_pt(mats, origs, par_b, f["sh"])
            wr_w = list(spec.get("pos", f["wr"]))
            # Real primate elbow bends backward (+Z) & slightly outward
            pole = spec.get("pole", [side * 0.28, 0.0, 1.0])
            el_w, wr_eff, _ = two_bone(sh_w, f["l1"], f["l2"], wr_w, pole, reach=0.988)
            r1 = rot(aim(f["v1"], mat_vec(mt_par, vsub(el_w, sh_w))))
            m1_w = mat_mul(m_par, euler(r1))
            r2 = rot(aim(f["v2"], mat_vec(transpose(m1_w), vsub(wr_eff, el_w))))
            m2_w = mat_mul(m1_w, euler(r2))
            m_roll_w = mat_mul(m2_w, euler([0.0, wroll_deg, 0.0])) if abs(wroll_deg) > 1e-4 else m2_w
            if "hand_local" in spec:
                rh = list(spec["hand_local"])
            else:
                hand_w = euler([spec.get("toe", 0.0), spec.get("yaw", 0.0), spec.get("roll", 0.0)])
                rh = rot(mat_mul(transpose(m_roll_w), hand_w))
            if fk is not None and fb > 1e-4:
                r1 = _lerp_deg(r1, fk[0], fb)
                r2 = _lerp_deg(r2, fk[1], fb)
                rh = _lerp_deg(rh, fk[2], fb)
            pose[f"arm_{sn}_upper"] = {"rotation": r1}
            pose[f"arm_{sn}_fore"]  = {"rotation": r2}
            pose[f"arm_{sn}_hand"]  = {"rotation": rh}

        for tag in ("bl", "br"):
            h = self.hind[tag]
            sn = h["sname"]
            spec = targets.get(tag, {})
            fk = spec.get("fk")
            fb = spec.get("fk_blend", 1.0 if (fk is not None and "pos" not in spec) else 0.0)
            if fk is not None and fb >= 0.999:
                pose[f"leg_{sn}_thigh"] = {"rotation": list(fk[0])}
                pose[f"leg_{sn}_shin"]  = {"rotation": list(fk[1])}
                pose[f"leg_{sn}_foot"]  = {"rotation": list(fk[2])}
                continue

            hp_w = self.world_pt(mats, origs, "hips", h["hp"])
            an_w = list(spec.get("pos", h["an"]))
            # Real primate knee bends forward (-Z) & slightly outward
            pole = spec.get("pole", [h["side"] * 0.30, 0.0, -1.0])
            kn_w, an_eff, _ = two_bone(hp_w, h["l1"], h["l2"], an_w, pole, reach=0.988)
            r1 = rot(aim(h["v1"], mat_vec(mt_hips, vsub(kn_w, hp_w))))
            m1_w = mat_mul(m_hips, euler(r1))
            r2 = rot(aim(h["v2"], mat_vec(transpose(m1_w), vsub(an_eff, kn_w))))
            m2_w = mat_mul(m1_w, euler(r2))
            if "foot_local" in spec:
                rf = list(spec["foot_local"])
            else:
                foot_w = euler([spec.get("toe", 0.0), spec.get("yaw", 0.0), spec.get("roll", 0.0)])
                rf = rot(mat_mul(transpose(m2_w), foot_w))
            if fk is not None and fb > 1e-4:
                r1 = _lerp_deg(r1, fk[0], fb)
                r2 = _lerp_deg(r2, fk[1], fb)
                rf = _lerp_deg(rf, fk[2], fb)
            pose[f"leg_{sn}_thigh"] = {"rotation": r1}
            pose[f"leg_{sn}_shin"]  = {"rotation": r2}
            pose[f"leg_{sn}_foot"]  = {"rotation": rf}


def _bake_clip(rig, length, steps, frame_fn, loop=True, tail_lag=0.06):
    """Evaluate frame_fn(i, t) -> (pose, tail_pitch, tail_yaw, tail_curl) and apply 2nd-order spring lag to tail_1..5."""
    dt = length / steps
    frames = []
    t_drv = []
    for i in range(steps + 1):
        t = length * i / steps
        pose, tp, ty, tc = frame_fn(i, t)
        frames.append((t, pose))
        t_drv.append([tp, ty, tc])

    # Progressive 2nd-order damped spring chain along the 5-bone broken-stick tail!
    is_loop = (loop is True)
    t_segs = []
    for seg in range(5):
        lag_s = tail_lag * (0.65 + 0.45 * seg)
        damp = 0.80 - 0.04 * seg
        lagged = secondary_lag(t_drv[:-1] if is_loop else t_drv, dt, lag_s, damping=damp, loop=is_loop)
        if is_loop:
            lagged.append(list(lagged[0]))
        t_segs.append(lagged)

    # Pitch/yaw/curl distribution weights across the 5 broken-stick segments
    p_w = (0.40, 0.24, 0.14, 0.12, 0.10)
    y_w = (0.28, 0.24, 0.20, 0.16, 0.12)
    c_w = (-0.15, 0.10, 0.28, 0.34, 0.28)

    bones_out = {}
    for i, (t, pose) in enumerate(frames):
        # Write spring-driven broken-stick tail rotations unless clip explicitly posed tail_1..5
        if "tail_1" not in pose:
            for seg in range(5):
                tp, ty, tc = t_segs[seg][i]
                pose[f"tail_{seg + 1}"] = {
                    "rotation": [tp * p_w[seg] + tc * c_w[seg], ty * y_w[seg], 0.0]
                }
        tk = f"{t:.4f}".rstrip("0").rstrip(".") or "0"
        for bname, chans in pose.items():
            for ch, val in chans.items():
                bones_out.setdefault(bname, {}).setdefault(ch, {})[tk] = [round(v, 3) for v in val]

    out = {"animation_length": round(length, 4), "bones": bones_out}
    if loop is True:
        out["loop"] = True
    elif loop == "hold":
        out["loop"] = "hold_on_last_frame"
    _unwrap(out)
    return out


def _base_pose(hip_y=0.0, hip_z=0.0, hip_r=(0.0, 0.0, 0.0), waist_r=(0.0, 0.0, 0.0),
               chest_r=(0.0, 0.0, 0.0), neck_r=(0.0, 0.0, 0.0), head_r=(0.0, 0.0, 0.0),
               root_p=(0.0, 0.0, 0.0), root_r=(0.0, 0.0, 0.0)):
    return {
        "root":  {"position": list(root_p), "rotation": list(root_r)},
        "hips":  {"position": [0.0, hip_y, hip_z], "rotation": list(hip_r)},
        "waist": {"rotation": list(waist_r)},
        "chest": {"rotation": list(chest_r)},
        "neck":  {"rotation": list(neck_r)},
        "head":  {"rotation": list(head_r)},
    }


def _planted_rest(rig, lift_fl=0.0, lift_fr=0.0, fingers_l=0.0, fingers_r=0.0):
    return {
        "fl": {"pos": [rig.fore["fl"]["wr"][0], rig.fore["fl"]["rest_y"] + lift_fl, rig.fore["fl"]["wr"][2]], "fingers": fingers_l},
        "fr": {"pos": [rig.fore["fr"]["wr"][0], rig.fore["fr"]["rest_y"] + lift_fr, rig.fore["fr"]["wr"][2]], "fingers": fingers_r},
        "bl": {"pos": list(rig.hind["bl"]["an"])},
        "br": {"pos": list(rig.hind["br"]["an"])},
    }


def _seated_spine(sit_w, hunch=0.0, head_p=0.0, head_y=0.0, head_r=0.0, breath=0.0, chest_y=0.0):
    """Canonical upright ischial-callosity seated spine (Stage 2).

    Pitches hips back -52 deg and drops -16.9 px so the pink callosity pads rest flush on y = 0.00 px,
    lifting waist & chest into an authentic compact upright primate C-curve matching the Sit showcase!
    """
    return _base_pose(
        hip_y=-16.9 * sit_w + 0.14 * breath,
        hip_z=0.5 * sit_w,
        hip_r=(-52.0 * sit_w, 0.0, 0.0),
        waist_r=((-8.0 + hunch * 0.42) * sit_w, chest_y * 0.35, 0.0),
        chest_r=((8.0 + hunch * 0.58) * sit_w + 1.0 * breath, chest_y * 0.65, 0.0),
        neck_r=((24.0 + head_p * 0.42) * sit_w, head_y * 0.45, head_r * 0.38),
        head_r=((26.0 + head_p * 0.58) * sit_w - 0.7 * breath, head_y * 0.55, head_r * 0.62),
    )


def _seated_tail_pose(pose, sit_w, sway=0.0, breath=0.0):
    """Natural seated tail sweeping smoothly backward & to the side along the ground (zero hairpin kink, y >= 0.3 px)."""
    base_rots = (
        (82.0 + 2.0 * breath, 36.0 + 3.0 * sway, 0.0),
        (-28.0 + 1.5 * breath, 28.0 + 3.5 * sway, 0.0),
        (-34.0,                22.0 + 4.0 * sway, 0.0),
        (-26.0,                16.0 + 3.5 * sway, 0.0),
        (-16.0 - 1.5 * breath, 10.0 + 3.0 * sway, 0.0),
    )
    for seg, (rx, ry, rz) in enumerate(base_rots):
        pose[f"tail_{seg + 1}"] = {"rotation": [rx * sit_w, ry * sit_w, rz * sit_w]}


def _seated_targets(
    rig, sit_w=1.0,
    l_arm=None, r_arm=None,
    bl_off=(0.0, 0.0, 0.0), br_off=(0.0, 0.0, 0.0),
    fing_l=44.0, fing_r=44.0,
    thumb_l=20.0, thumb_r=20.0,
    arm_w=None,
):
    """Canonical upright seated IK targets shared by sit_down/sit/sit_up/sleep/eat_hand/sit_groom.

    - Hind legs fold cleanly forward & UP (pole [±0.22, 1.0, -0.35]) with flat plantigrade feet in front
      of the grounded rump (0 twisted crab thighs!).
    - Front arms use smooth IK with relaxed clavicles so the upper arms hang along the ribs and the
      forearms & curled hands drape naturally over the front of the bent knees (no zombie arms!).
    - Every seated clip shares this exact IK branch -> zero 180-deg gimbal flips on switches!
    """
    aw = sit_w if arm_w is None else arm_w
    fl_rest = list(rig.fore["fl"]["wr"])
    fr_rest = list(rig.fore["fr"]["wr"])
    bl_rest = list(rig.hind["bl"]["an"])
    br_rest = list(rig.hind["br"]["an"])

    # Flat plantigrade feet tucked cleanly in front of seated rump (0.0 px ground clip!)
    bl_sit = [6.6 + bl_off[0], rig.hind["bl"]["rest_y"] + bl_off[1], 0.6 + bl_off[2]]
    br_sit = [-6.6 + br_off[0], rig.hind["br"]["rest_y"] + br_off[1], 0.6 + br_off[2]]

    # Relaxed arms draped casually over the bent knees (elbows tucked cleanly by flanks, wrists resting on knees!)
    fl_sit_pos = [6.8, 10.1, -3.6]
    fr_sit_pos = [-6.8, 10.1, -3.6]

    def lerp3(a, b, w):
        return [a[i] + (b[i] - a[i]) * w for i in range(3)]

    # Smooth lift arc when transitioning hands between ground (quadruped) and knees (seated)
    arc_y = 2.4 * math.sin(math.pi * aw)
    fl_pos = lerp3(fl_rest, fl_sit_pos, aw)
    fr_pos = lerp3(fr_rest, fr_sit_pos, aw)
    fl_pos[1] += arc_y
    fr_pos[1] += arc_y

    def_fl = {
        "clavicle": [6.0 * aw, -10.0 * aw, 6.0 * aw],
        "pos": fl_pos,
        "pole": [0.24 + 0.04 * (1.0 - aw), -0.30 * aw, 1.0],
        "wrist_roll": 24.0 * aw,
        "toe": 38.0 * aw,
        "yaw": -16.0 * aw,
        "roll": 8.0 * aw,
        "fingers": fing_l * aw,
        "thumb": thumb_l * aw,
    }
    def_fr = {
        "clavicle": [6.0 * aw, 10.0 * aw, -6.0 * aw],
        "pos": fr_pos,
        "pole": [-0.24 - 0.04 * (1.0 - aw), -0.30 * aw, 1.0],
        "wrist_roll": -24.0 * aw,
        "toe": 38.0 * aw,
        "yaw": 16.0 * aw,
        "roll": -8.0 * aw,
        "fingers": fing_r * aw,
        "thumb": thumb_r * aw,
    }

    if l_arm:
        def_fl.update(l_arm)
    if r_arm:
        def_fr.update(r_arm)

    # Smooth pole blend from quadruped forward knee (-Z) to upright seated knee (+Y, -Z)
    bl_pole = lerp3([0.30, 0.0, -1.0], [0.22, 1.0, -0.35], sit_w)
    br_pole = lerp3([-0.30, 0.0, -1.0], [-0.22, 1.0, -0.35], sit_w)

    return {
        "bl": {"pos": lerp3(bl_rest, bl_sit, sit_w), "yaw": -12.0 * sit_w, "pole": bl_pole},
        "br": {"pos": lerp3(br_rest, br_sit, sit_w), "yaw":  12.0 * sit_w, "pole": br_pole},
        "fl": def_fl,
        "fr": def_fr,
    }


def build_all_clips(raw_bones):
    """Build all 21 Chacma Baboon animations + BlockMoves metadata."""
    rig = BaboonRig(raw_bones)
    clips = {}
    walk_speeds = {}

    # -----------------------------------------------------------------------
    # 1. IDLE (3.6 s loop) — Watchful, intelligent primate breathing & eye-first saccades!
    # -----------------------------------------------------------------------
    def f_idle(i, t):
        u = t / 3.6
        br = math.sin(2.0 * math.pi * u)
        br2 = math.sin(4.0 * math.pi * u)
        # Eye-first primate scanning: eyes dart left at 0.5..1.5 s, then right at 2.1..3.0 s; head follows 0.12s later!
        eye_l = pulse(t, 0.45, 0.16, 0.75, 0.22)
        eye_r = pulse(t, 2.05, 0.16, 0.72, 0.22)
        hd_l  = pulse(t, 0.58, 0.26, 0.55, 0.30)
        hd_r  = pulse(t, 2.18, 0.26, 0.52, 0.30)
        yaw   = 11.0 * hd_l - 10.0 * hd_r
        look_x = 0.36 * eye_l - 0.34 * eye_r
        # Two crisp natural blinks
        blink = max(pulse(t, 1.48, 0.06, 0.03, 0.08), pulse(t, 3.12, 0.06, 0.03, 0.08))
        # Subtle curious ear flicks & brow micro-expression
        ear_l = 0.45 * pulse(t, 0.50, 0.08, 0.20, 0.16)
        ear_r = 0.45 * pulse(t, 2.10, 0.08, 0.20, 0.16)
        brow  = 0.22 * (hd_l + hd_r)

        p = _base_pose(
            hip_y=-0.12 + 0.18 * br,
            waist_r=(0.6 * br, 0.5 * (hd_l - hd_r), 0.0),
            chest_r=(-1.2 * br + 0.4 * br2, 1.4 * (hd_l - hd_r), 0.0),
            neck_r=(-1.4 * br, yaw * 0.42, -1.6 * (hd_l - hd_r)),
            head_r=(1.8 * br, yaw * 0.58, -2.2 * (hd_l - hd_r)),
        )
        rig.set_face(p, look_x=look_x, look_y=0.04 * br, blink=blink,
                     brow_l=brow, brow_r=brow * 0.75, ear_l=ear_l, ear_r=ear_r)
        rig.solve_legs(p, _planted_rest(rig))
        return p, 3.5 * br, 5.0 * math.sin(2.0 * math.pi * u + 0.4), 4.0 * br2

    clips["idle"] = _bake_clip(rig, 3.6, 54, f_idle, loop=True, tail_lag=0.08)

    # -----------------------------------------------------------------------
    # 2. WALK (1.00 s loop) — Authentic Primate Diagonal-Sequence (DS) Quadrupedal Walk!
    #    Real Papio ursinus footfall: bl (0.00) -> fr (0.25) -> br (0.50) -> fl (0.75)
    # -----------------------------------------------------------------------
    WALK_L = 1.00
    WALK_PHASES = {"bl": 0.00, "fr": 0.25, "br": 0.50, "fl": 0.75}
    WALK_DUTY = 0.68
    WALK_STRIDE = 17.6
    walk_speeds["walk"] = WALK_STRIDE / (WALK_DUTY * WALK_L)

    def f_walk(i, t):
        ph = (t / WALK_L) % 1.0
        g = quadruped_gait(ph, WALK_PHASES, WALK_DUTY, WALK_STRIDE, lift_h=3.8,
                           bounce=0.42, suspend_h=0.0, spine_flex=3.8, cycle_s=WALK_L)
        sway = math.sin(2.0 * math.pi * ph)
        csw  = math.cos(2.0 * math.pi * ph)

        # Athletic -2.2 px primate walking crouch keeps all 4 hands/feet solidly inside IK reach!
        p = _base_pose(
            hip_y=-2.2 + g["body_y"],
            hip_r=(g["body_pitch"] * 0.45, 2.2 * sway, -1.6 * sway),
            waist_r=(g["spine_pitch"] * 0.55, -2.6 * sway, 1.3 * sway),
            chest_r=(g["spine_pitch"] * 0.45 + 1.0, -3.4 * sway, 1.8 * sway),
            neck_r=(-g["spine_pitch"] * 0.45, 2.0 * sway, -1.0 * sway),
            head_r=(-g["spine_pitch"] * 0.35 + 1.2 * csw, 2.6 * sway, -0.8 * sway),
        )
        # Alert horizon-scanning gaze while striding across the savanna
        rig.set_face(p, look_x=0.16 * sway, look_y=0.04,
                     blink=pulse(t, 0.76, 0.05, 0.02, 0.06),
                     brow_l=0.08, brow_r=0.08, ear_l=0.18, ear_r=0.18)

        targs = {}
        for tag in ("fl", "fr"):
            f = rig.fore[tag]
            ft = g["feet"][tag]
            lf = ft["lift"]
            # Subtle primate clavicle shoulder swing with stride
            cl_yaw = -f["side"] * (-ft["dz"] / max(WALK_STRIDE * 0.5, 1.0)) * 6.5
            targs[tag] = {
                "clavicle": [0.0, cl_yaw, 0.0],
                "pos": [f["wr"][0], f["rest_y"] + ft["dy"], f["wr"][2] + ft["dz"]],
                "toe": 22.0 * lf,
                "fingers": 26.0 * lf,  # fingers curl softly mid-swing and uncurl flat onto ground!
                "thumb": 12.0 * lf,
            }
        for tag in ("bl", "br"):
            h = rig.hind[tag]
            ft = g["feet"][tag]
            lf = ft["lift"]
            targs[tag] = {
                "pos": [h["an"][0], h["rest_y"] + ft["dy"], h["an"][2] + ft["dz"]],
                "toe": 20.0 * lf,
            }
        rig.solve_legs(p, targs)
        return p, 8.0 * csw + 4.0, 9.0 * sway, 6.0 * csw

    clips["walk"] = _bake_clip(rig, WALK_L, 28, f_walk, loop=True, tail_lag=0.06)

    # -----------------------------------------------------------------------
    # 3. RUN (0.56 s loop) — Explosive Bounding Primate Rotary Gallop!
    #    Real baboon bounding lope: hind pair drives -> airborne extension -> front hands catch -> gather!
    # -----------------------------------------------------------------------
    RUN_L = 0.56
    RUN_PHASES = {"bl": 0.00, "br": 0.12, "fl": 0.46, "fr": 0.58}
    RUN_DUTY = 0.44
    RUN_STRIDE = 21.6
    walk_speeds["run"] = RUN_STRIDE / (RUN_DUTY * RUN_L)

    def f_run(i, t):
        ph = (t / RUN_L) % 1.0
        g = quadruped_gait(ph, RUN_PHASES, RUN_DUTY, RUN_STRIDE, lift_h=6.6,
                           bounce=0.80, suspend_h=2.0, spine_flex=13.5, cycle_s=RUN_L)
        w1 = math.sin(2.0 * math.pi * ph)
        c1 = math.cos(2.0 * math.pi * ph)

        # Dynamic baboon gallop arch (tightened lateral roll so hind feet track dead-straight with zero sideways wiggle!)
        p = _base_pose(
            hip_y=-2.4 + g["body_y"],
            hip_r=(g["body_pitch"] * 0.72, 0.8 * w1, -0.9 * w1),
            waist_r=(g["spine_pitch"] * 0.52, 0.0, 0.0),
            chest_r=(g["spine_pitch"] * 0.42 - 2.0, -1.2 * w1, 1.0 * w1),
            neck_r=(-g["spine_pitch"] * 0.60 - 2.0, 0.0, 0.0),
            head_r=(-g["spine_pitch"] * 0.30 + 3.0, 0.0, 0.0),
        )
        # Focused predator-evasion / charge expression: furrowed brows, pinned-back ears, locked forward gaze!
        rig.set_face(p, look_x=0.0, look_y=0.06, brow_l=-0.55, brow_r=-0.55,
                     ear_l=-0.75, ear_r=-0.75, jaw=7.0 + 4.0 * max(0.0, c1))

        targs = {}
        for tag in ("fl", "fr"):
            f = rig.fore[tag]
            ft = g["feet"][tag]
            lf = ft["lift"]
            cl_yaw = -f["side"] * (-ft["dz"] / max(RUN_STRIDE * 0.5, 1.0)) * 9.0
            targs[tag] = {
                "clavicle": [0.0, cl_yaw, 0.0],
                "pos": [f["wr"][0], f["rest_y"] + ft["dy"], f["wr"][2] + ft["dz"]],
                "toe": 24.0 * lf,
                "fingers": 32.0 * lf,
                "thumb": 16.0 * lf,
            }
        for tag in ("bl", "br"):
            h = rig.hind[tag]
            ft = g["feet"][tag]
            lf = ft["lift"]
            targs[tag] = {
                "pos": [h["an"][0], h["rest_y"] + ft["dy"], h["an"][2] + ft["dz"]],
                "toe": 22.0 * lf,
            }
        rig.solve_legs(p, targs)
        # Aerodynamic trailing broken-stick tail whip
        return p, -16.0 + 16.0 * c1, 5.0 * w1, -10.0 * w1

    clips["run"] = _bake_clip(rig, RUN_L, 24, f_run, loop=True, tail_lag=0.045)

    # -----------------------------------------------------------------------
    # 4-6. SIT_DOWN / SIT / SIT_UP — Classic Upright Baboon Ischial Callosity Sitting!
    # -----------------------------------------------------------------------
    def f_sit_down(i, t):
        u = _clamp(t / 0.95, 0.0, 1.0)
        w = ease(u)
        # Weight-shifted primate sit: hips rock back onto callosities first while hands brace lightly,
        # then arms lift smoothly onto the bent knees as the torso settles upright!
        aw = ease(_clamp((u - 0.28) / 0.72, 0.0, 1.0))
        p = _seated_spine(w)
        rig.set_face(p, look_y=-0.10 * math.sin(math.pi * w), blink=pulse(t, 0.48, 0.06, 0.03, 0.08))
        rig.solve_legs(p, _seated_targets(rig, sit_w=w, arm_w=aw))
        _seated_tail_pose(p, w)
        return p, 0.0, 0.0, 0.0

    clips["sit_down"] = _bake_clip(rig, 0.95, 22, f_sit_down, loop="hold", tail_lag=0.06)

    def f_sit(i, t):
        u = t / 3.6
        br = math.sin(2.0 * math.pi * u)
        sw = math.sin(2.0 * math.pi * u + 0.4)
        # Intelligent seated sentinel looking around with eye-first saccades!
        el = pulse(t, 0.50, 0.16, 0.72, 0.24)
        er = pulse(t, 2.00, 0.16, 0.72, 0.24)
        hl = pulse(t, 0.64, 0.26, 0.52, 0.30)
        hr = pulse(t, 2.14, 0.26, 0.52, 0.30)
        blink = max(pulse(t, 1.56, 0.06, 0.03, 0.08), pulse(t, 3.16, 0.06, 0.03, 0.08))
        p = _seated_spine(1.0, head_p=2.2 * br, head_y=15.0 * hl - 14.0 * hr,
                          head_r=-3.5 * (hl - hr), breath=br, chest_y=2.2 * (hl - hr))
        rig.set_face(p, look_x=0.38 * el - 0.36 * er, look_y=0.05 * br, blink=blink,
                     brow_l=0.18 * (hl + hr), brow_r=0.14 * (hl + hr),
                     ear_l=0.35 * hl, ear_r=0.35 * hr)
        rig.solve_legs(p, _seated_targets(
            rig, sit_w=1.0,
            fing_l=44.0 + 5.0 * br, fing_r=44.0 - 4.0 * br,
            thumb_l=20.0 + 3.0 * br, thumb_r=20.0 - 3.0 * br,
        ))
        _seated_tail_pose(p, 1.0, sway=sw, breath=br)
        return p, 0.0, 0.0, 0.0

    clips["sit"] = _bake_clip(rig, 3.6, 54, f_sit, loop=True, tail_lag=0.08)

    def f_sit_up(i, t):
        u = _clamp(t / 0.85, 0.0, 1.0)
        w = 1.0 - ease(u)
        # Hands reach down to brace on ground first, then hips push up into quadruped stance!
        aw = 1.0 - ease(_clamp(u / 0.72, 0.0, 1.0))
        p = _seated_spine(w)
        rig.set_face(p, look_y=0.10 * math.sin(math.pi * w), brow_l=0.15 * math.sin(math.pi * w),
                     brow_r=0.15 * math.sin(math.pi * w))
        rig.solve_legs(p, _seated_targets(rig, sit_w=w, arm_w=aw))
        _seated_tail_pose(p, w)
        return p, 0.0, 0.0, 0.0

    clips["sit_up"] = _bake_clip(rig, 0.85, 20, f_sit_up, loop="hold", tail_lag=0.06)

    # -----------------------------------------------------------------------
    # 7. FORAGE (2.8 s loop) — Quadruped Tripod Ground Pluck -> Live Mouth-Target IK Nibble & Chew!
    #    Braces on left tripod hand, plucks morsel with right thumb+fingers, arcs cleanly up to mouth_anchor!
    # -----------------------------------------------------------------------
    def f_forage(i, t):
        u = t / 2.8
        lean = pulse(t, 0.06, 0.28, 2.04, 0.34)
        pluck = pulse(t, 0.22, 0.24, 0.36, 0.22)
        dig_osc = math.sin(2.0 * math.pi * _clamp((t - 0.34) / 0.44, 0.0, 1.0)) * pluck
        to_mouth = pulse(t, 0.96, 0.34, 0.42, 0.36)
        bite_open = pulse(t, 1.18, 0.14, 0.16, 0.14)
        pinch = max(pulse(t, 0.38, 0.16, 0.96, 0.16), to_mouth)
        chew = max(0.0, math.sin(2.0 * math.pi * (t - 1.60) * 3.4)) * pulse(t, 1.62, 0.12, 0.72, 0.22)

        # Athletic crouch shifted slightly left onto bracing left arm; head dips for pluck & turns gently right (+yaw) to meet right hand!
        p = _base_pose(
            hip_y=-2.4 * lean,
            hip_r=(-2.0 * lean, -2.5 * lean, 0.0),
            waist_r=(7.5 * lean - 2.5 * to_mouth, -2.5 * lean, 0.0),
            chest_r=(12.5 * lean - 6.0 * to_mouth, -3.5 * lean + 4.5 * to_mouth, 2.5 * lean),
            neck_r=(14.0 * lean - 10.0 * to_mouth, -4.0 * lean + 6.0 * to_mouth, -4.0 * to_mouth),
            head_r=(16.0 * lean - 9.0 * to_mouth + 2.2 * chew, -5.0 * lean + 9.0 * to_mouth, -5.0 * to_mouth),
        )
        rig.set_face(
            p,
            look_x=-0.18 * pluck + 0.16 * to_mouth,
            look_y=-0.20 * pluck - 0.08 * to_mouth,
            blink=pulse(t, 1.88, 0.06, 0.03, 0.08),
            brow_l=0.22 * to_mouth - 0.10 * pluck,
            brow_r=0.14 * to_mouth - 0.10 * pluck,
            ear_l=0.25 * lean, ear_r=0.25 * lean,
            jaw=21.0 * bite_open + 14.0 * chew,
            tongue_rot=8.0 * max(bite_open, chew),
            tongue_ext=0.35 * max(bite_open, chew),
        )

        fr_rest = list(rig.fore["fr"]["wr"])
        # Ground-pluck reach (wrist elevated cleanly at y >= 3.2 px so curled pinching fingers stay >= 0.3 px above grass!)
        fr_pluck_pos = [
            fr_rest[0] + 1.4 * pluck,
            fr_rest[1] + 2.8 * pluck + 0.9 * abs(dig_osc),
            fr_rest[2] - 4.4 * pluck - 1.1 * dig_osc,
        ]
        targs = _planted_rest(rig, fingers_l=0.0)
        base_fr = {
            "clavicle": [0.0, 10.0 * pluck, -4.0 * pluck],
            "pos": fr_pluck_pos,
            "pole": [-0.36, -0.20 * pluck, 1.0],
            "wrist_roll": 18.0 * pluck,
            "toe": 22.0 * pluck,
            "yaw": 12.0 * pluck,
            "fingers": 56.0 * pluck,
            "thumb": 52.0 * pluck,
        }
        targs["fr"] = rig.solve_hand_to_mouth(
            p, "fr", base_fr, to_mouth,
            lip_offset=(0.2, -0.55, -1.25),
            arc_out=2.8,
            supinate_deg=102.0,
            hand_cup_x=64.0,
            pinch_w=pinch,
        )
        rig.solve_legs(p, targs)
        return p, -12.0 * lean + 6.0 * to_mouth, 6.0 * math.sin(2.0 * math.pi * u), 8.0 * lean

    clips["forage"] = _bake_clip(rig, 2.8, 56, f_forage, loop=False, tail_lag=0.07)

    # -----------------------------------------------------------------------
    # 8. EAT_HAND (2.6 s once) — Seated Primate Scoop, Inspect, Live Mouth-Target IK Bite & Chew!
    #    Starts & ends flush at sit(0); uses clavicle protraction, 108-deg wrist_roll supination,
    #    opposable thumb pinch, and 2-pass exact food_socket_r -> mouth_anchor convergence!
    # -----------------------------------------------------------------------
    def f_eat_hand(i, t):
        u = t / 2.6
        br = math.sin(2.0 * math.pi * u)
        # 1. Scoop/pinch morsel from lap/ground beside right foot (0.12..0.75 s)
        scoop = pulse(t, 0.10, 0.24, 0.20, 0.24)
        # 2. Arc smoothly up to mouth_anchor, hold for bite, lower cleanly back to knee (0.58..1.72 s)
        to_mouth = pulse(t, 0.56, 0.38, 0.34, 0.42)
        bite_open = pulse(t, 0.86, 0.14, 0.18, 0.16)
        pinch_hold = max(pulse(t, 0.32, 0.14, 0.78, 0.14), 0.35 * scoop)
        # 3. Satisfied primate chewing after taking the morsel (1.28..2.42 s)
        chew = max(0.0, math.sin(2.0 * math.pi * (t - 1.28) * 3.2)) * pulse(t, 1.26, 0.12, 0.76, 0.26)

        p = _seated_spine(
            1.0,
            hunch=4.5 * max(scoop, to_mouth * 0.6),
            head_p=12.0 * scoop + 5.5 * to_mouth + 2.2 * chew,
            head_y=7.0 * scoop + 8.0 * to_mouth,     # +yaw turns head right toward active right hand!
            head_r=-4.5 * to_mouth,
            chest_y=3.0 * to_mouth,
            breath=br,
        )
        rig.set_face(
            p,
            look_x=0.22 * scoop + 0.16 * to_mouth,
            look_y=-0.18 * scoop - 0.10 * to_mouth,
            blink=max(pulse(t, 1.54, 0.06, 0.04, 0.08), pulse(t, 2.18, 0.06, 0.03, 0.08)),
            brow_l=0.18 * to_mouth, brow_r=0.14 * to_mouth,
            ear_l=-0.10 * chew, ear_r=-0.10 * chew,
            jaw=24.0 * bite_open + 16.0 * chew,
            tongue_rot=9.0 * max(bite_open, chew),
            tongue_ext=0.38 * max(bite_open, chew),
        )
        targs = _seated_targets(rig, sit_w=1.0, fing_l=44.0 + 4.0 * br, thumb_l=20.0)
        # Right hand dips smoothly from knee down toward lap/foot to scoop, then arcs cleanly to mouth_anchor!
        base_r = dict(targs["fr"])
        base_r["pos"] = [
            base_r["pos"][0] + 2.2 * scoop,
            base_r["pos"][1] - 4.6 * scoop,
            base_r["pos"][2] - 1.8 * scoop,
        ]
        base_r["clavicle"] = [6.0 + 4.0 * scoop, 10.0 + 8.0 * scoop, -6.0]
        base_r["wrist_roll"] = -24.0 + 30.0 * scoop
        base_r["toe"] = 38.0 - 12.0 * scoop
        base_r["fingers"] = 44.0 + 24.0 * pinch_hold
        base_r["thumb"] = 20.0 + 42.0 * pinch_hold

        targs["fr"] = rig.solve_hand_to_mouth(
            p, "fr", base_r, to_mouth,
            lip_offset=(0.15, -0.45, -1.15),
            arc_out=2.6,
            supinate_deg=108.0,
            hand_cup_x=66.0,
            pinch_w=pinch_hold,
        )
        rig.solve_legs(p, targs)
        _seated_tail_pose(p, 1.0, sway=0.35 * math.sin(2.0 * math.pi * u), breath=br)
        return p, 0.0, 0.0, 0.0

    clips["eat_hand"] = _bake_clip(rig, 2.6, 52, f_eat_hand, loop=False, tail_lag=0.08)

    # -----------------------------------------------------------------------
    # 9. SIT_GROOM (2.8 s loop) — Seated Social Troop Grooming: Fur-Parting + Pinch-to-Mouth + Lip-Smacking!
    # -----------------------------------------------------------------------
    def f_sit_groom(i, t):
        u = t / 2.8
        br = math.sin(2.0 * math.pi * u)
        # Smooth grooming envelope (enters & exits near seated knee-rest so sit<->sit_groom blends cleanly!)
        g_env = pulse(t, 0.02, 0.28, 2.20, 0.28)
        pick_l = (0.5 - 0.5 * math.cos(2.0 * math.pi * u * 3.0)) * g_env
        pick_r = (0.5 - 0.5 * math.cos(2.0 * math.pi * u * 3.0 + math.pi)) * g_env
        # Quick pinch-to-mouth speck nibble at 0.72..1.34 s (peak 1.02 s) using live mouth-target IK!
        nibble = pulse(t, 0.70, 0.24, 0.16, 0.26)
        nibble_jaw = pulse(t, 0.90, 0.08, 0.12, 0.10)
        # Exact integer 12 cycles so loop seam at t=0 / t=2.8 closes to 0.00 px!
        smack = max(0.0, math.sin(2.0 * math.pi * u * 12.0)) * g_env * (1.0 - 0.65 * nibble)

        p = _seated_spine(
            1.0,
            hunch=6.5 * g_env - 1.5 * nibble,
            head_p=8.5 * g_env - 3.0 * nibble + 1.8 * br,
            head_y=4.0 * (pick_l - pick_r) * (1.0 - nibble) + 7.5 * nibble,
            head_r=3.0 * math.sin(2.0 * math.pi * u) - 4.0 * nibble,
            chest_y=2.5 * nibble,
            breath=br,
        )
        rig.set_face(
            p,
            look_x=0.14 * (pick_l - pick_r) * (1.0 - nibble) + 0.16 * nibble,
            look_y=-0.14 * g_env + 0.05 * nibble,
            blink=pulse(t, 1.72, 0.08, 0.05, 0.09),
            brow_l=0.26 * g_env, brow_r=0.26 * g_env,
            ear_l=-0.26 * g_env, ear_r=-0.26 * g_env,
            jaw=11.0 * smack + 16.0 * nibble_jaw,
            tongue_rot=6.0 * max(smack, nibble_jaw),
            tongue_ext=0.45 * smack + 0.25 * nibble_jaw,
        )
        # Hands lift smoothly from knees to fur-parting height in front (smoothly blended by g_env!)
        targs = _seated_targets(
            rig, sit_w=1.0,
            l_arm={
                "clavicle": [6.0 - 3.0 * g_env, -10.0 - 6.0 * g_env, 6.0 + 2.0 * g_env],
                "clavicle_pos": [-0.4 * g_env, 0.2 * g_env, -0.8 * g_env],
                "pos": [6.8 - 2.4 * g_env - 0.6 * pick_l, 10.1 + 1.8 * g_env + 0.9 * pick_l, -3.6 - 4.4 * g_env - 1.0 * pick_l],
                "pole": [0.24 + 0.18 * g_env, -0.30 - 0.20 * g_env, 1.0 - 0.12 * g_env],
                "wrist_roll": 24.0 - 52.0 * g_env,
                "toe": 38.0 - 14.0 * g_env + 8.0 * pick_l,
                "yaw": -16.0 - 10.0 * g_env, "roll": 8.0 - 16.0 * g_env,
                "fingers": 44.0 - 10.0 * g_env + 34.0 * pick_l,
                "thumb": 20.0 + 10.0 * g_env + 30.0 * pick_l,
            },
            r_arm={
                "clavicle": [6.0 - 3.0 * g_env, 10.0 + 6.0 * g_env, -6.0 - 2.0 * g_env],
                "clavicle_pos": [0.4 * g_env, 0.2 * g_env, -0.8 * g_env],
                "pos": [-6.8 + 2.4 * g_env + 0.6 * pick_r, 10.1 + 1.8 * g_env + 0.9 * pick_r, -3.6 - 4.4 * g_env - 1.0 * pick_r],
                "pole": [-0.24 - 0.18 * g_env, -0.30 - 0.20 * g_env, 1.0 - 0.12 * g_env],
                "wrist_roll": -24.0 + 52.0 * g_env,
                "toe": 38.0 - 14.0 * g_env + 8.0 * pick_r,
                "yaw": 16.0 + 10.0 * g_env, "roll": -8.0 + 16.0 * g_env,
                "fingers": 44.0 - 10.0 * g_env + 34.0 * pick_r,
                "thumb": 20.0 + 10.0 * g_env + 30.0 * pick_r,
            },
        )
        if nibble > 1e-4:
            targs["fr"] = rig.solve_hand_to_mouth(
                p, "fr", targs["fr"], nibble,
                lip_offset=(0.15, -0.45, -1.15),
                arc_out=1.8,
                supinate_deg=108.0,
                hand_cup_x=66.0,
                pinch_w=0.95,
            )
        rig.solve_legs(p, targs)
        _seated_tail_pose(p, 1.0, sway=math.sin(2.0 * math.pi * u), breath=br)
        return p, 0.0, 0.0, 0.0

    clips["sit_groom"] = _bake_clip(rig, 2.8, 56, f_sit_groom, loop=True, tail_lag=0.08)

    # -----------------------------------------------------------------------
    # 10. THREAT_DISPLAY (2.3 s once) — ICONIC ALPHA-MALE HAUNCH-BRACED CANINE THREAT YAWN!
    #     Sits deep back onto haunches with tall upright shaggy chest, broad braced front arms,
    #     head thrown back in a massive 64-deg saber-fang yawn + pale eyelid/brow threat flash!
    # -----------------------------------------------------------------------
    def f_threat(i, t):
        pose_w = pulse(t, 0.04, 0.38, 1.32, 0.48)
        yawn_w = pulse(t, 0.24, 0.28, 0.92, 0.36)
        flash_w = pulse(t, 0.14, 0.18, 1.36, 0.32)
        tremble = math.sin(2.0 * math.pi * t * 14.0) * yawn_w

        # Rock weight deep onto haunches (-22 deg pelvis upright tilt!) so chest rises tall & front hands brace SOLIDLY at y = 0.00 px!
        p = _base_pose(
            hip_y=-13.2 * pose_w,
            hip_z=1.6 * pose_w,
            hip_r=(-22.0 * pose_w, 0.0, 0.0),
            waist_r=(-10.0 * pose_w, 0.0, 0.0),
            chest_r=(-4.0 * pose_w - 3.0 * yawn_w, 0.0, 0.0),
            neck_r=(12.0 * pose_w - 8.0 * yawn_w, 0.0, 0.0),
            head_r=(10.0 * pose_w - 14.0 * yawn_w + 1.4 * tremble, 0.0, 1.0 * tremble),
        )
        rig.set_face(
            p,
            look_x=0.0, look_y=-0.06 * yawn_w,
            blink=0.0,
            lid_flash=1.0 * flash_w,
            brow_l=1.0 * flash_w, brow_r=1.0 * flash_w,
            ear_l=-0.95 * pose_w, ear_r=-0.95 * pose_w,
            jaw=64.0 * yawn_w + 2.0 * tremble,
            tongue_rot=12.0 * yawn_w,
            tongue_ext=0.28 * yawn_w,
        )

        # Wide dominant front-arm ground brace + broad puffed-out clavicles!
        targs = _planted_rest(rig, fingers_l=0.0, fingers_r=0.0)
        targs["fl"]["clavicle"] = [-4.0 * pose_w, -10.0 * pose_w, -6.0 * pose_w]
        targs["fr"]["clavicle"] = [-4.0 * pose_w,  10.0 * pose_w,  6.0 * pose_w]
        targs["fl"]["pos"][0] += 1.6 * pose_w
        targs["fr"]["pos"][0] -= 1.6 * pose_w
        targs["fl"]["pos"][2] += 4.6 * pose_w
        targs["fr"]["pos"][2] += 4.6 * pose_w
        targs["fl"]["yaw"] = -14.0 * pose_w
        targs["fr"]["yaw"] =  14.0 * pose_w
        targs["bl"]["pos"][2] -= 3.2 * pose_w
        targs["br"]["pos"][2] -= 3.2 * pose_w
        targs["bl"]["pole"] = [0.28, 0.45 * pose_w, -1.0]
        targs["br"]["pole"] = [-0.28, 0.45 * pose_w, -1.0]
        rig.solve_legs(p, targs)
        return p, 34.0 * pose_w, 5.0 * tremble, -18.0 * pose_w

    clips["threat_display"] = _bake_clip(rig, 2.3, 46, f_threat, loop=False, tail_lag=0.05)

    # -----------------------------------------------------------------------
    # 11. ALERT_BARK (1.4 s once) — Signature Two-Syllable "WA-HOO!" Sentinel Alarm Bark!
    # -----------------------------------------------------------------------
    def f_alert_bark(i, t):
        alert = pulse(t, 0.04, 0.16, 0.96, 0.22)
        b1 = pulse(t, 0.18, 0.08, 0.12, 0.14)  # "WA-"
        b2 = pulse(t, 0.58, 0.08, 0.16, 0.18)  # "-HOO!"
        bark = max(b1, b2)

        # Brace solidly (-1.4 px athletic stance) so all 4 hands & feet stay firmly grounded while barking!
        p = _base_pose(
            hip_y=-1.4 * alert - 0.8 * bark,
            hip_r=(2.0 * alert, 0.0, 0.0),
            waist_r=(-2.0 * alert - 2.0 * bark, 0.0, 0.0),
            chest_r=(-3.0 * alert - 3.0 * bark, 0.0, 0.0),
            neck_r=(-8.0 * alert - 12.0 * b2 + 6.0 * b1, 0.0, 0.0),
            head_r=(-8.0 * b2 + 5.0 * b1, 0.0, 0.0),
        )
        rig.set_face(
            p, look_x=0.0, look_y=0.08 * alert,
            lid_flash=0.75 * bark,
            brow_l=0.90 * alert, brow_r=0.90 * alert,
            ear_l=0.85 * alert - 0.60 * bark, ear_r=0.85 * alert - 0.60 * bark,
            jaw=42.0 * b1 + 50.0 * b2,
            tongue_rot=12.0 * bark, tongue_ext=0.30 * bark,
        )
        rig.solve_legs(p, _planted_rest(rig))
        return p, 24.0 * alert + 14.0 * bark, 0.0, -20.0 * alert

    clips["alert_bark"] = _bake_clip(rig, 1.4, 28, f_alert_bark, loop=False, tail_lag=0.045)

    # -----------------------------------------------------------------------
    # 12. LIP_SMACK (1.6 s once) — Friendly Primate Appeasement / Greeting Lip-Smacking!
    # -----------------------------------------------------------------------
    def f_lip_smack(i, t):
        w = pulse(t, 0.05, 0.22, 1.04, 0.26)
        smack = max(0.0, math.sin(2.0 * math.pi * t * 4.5)) * w
        p = _base_pose(
            hip_y=-1.4 * w,
            waist_r=(4.0 * w, 0.0, 0.0),
            chest_r=(8.0 * w, 0.0, 0.0),
            neck_r=(-6.0 * w, 4.0 * math.sin(2.0 * math.pi * t * 1.2) * w, 5.0 * w),
            head_r=(-6.0 * w + 2.0 * smack, 5.0 * math.sin(2.0 * math.pi * t * 1.2) * w, 8.0 * w),
        )
        rig.set_face(
            p, look_x=0.10 * math.sin(2.0 * math.pi * t * 1.2), look_y=0.08 * w,
            blink=max(pulse(t, 0.52, 0.06, 0.04, 0.08), pulse(t, 1.08, 0.06, 0.04, 0.08)),
            brow_l=0.45 * w, brow_r=0.45 * w,
            ear_l=-0.45 * w, ear_r=-0.45 * w,  # friendly softened ears back
            jaw=2.0 * w + 13.0 * smack,
            tongue_rot=8.0 * smack, tongue_ext=0.55 * smack,
        )
        rig.solve_legs(p, _planted_rest(rig))
        return p, -8.0 * w, 14.0 * math.sin(2.0 * math.pi * t * 1.5) * w, 10.0 * w

    clips["lip_smack"] = _bake_clip(rig, 1.6, 32, f_lip_smack, loop=False, tail_lag=0.06)

    # -----------------------------------------------------------------------
    # 13. MOOD_CURIOUS (2.2 s once) — Intelligent Monkey Head-Tilt, Asymmetric Brow & Eye Study!
    # -----------------------------------------------------------------------
    def f_curious(i, t):
        w = pulse(t, 0.05, 0.25, 1.55, 0.30)
        tilt_l = pulse(t, 0.14, 0.24, 0.56, 0.24)
        tilt_r = pulse(t, 1.12, 0.24, 0.52, 0.26)
        # Right hand hovers inquisitively off ground during peak curiosity!
        paw_poise = pulse(t, 0.32, 0.24, 0.95, 0.28)
        roll = 18.0 * tilt_l - 15.0 * tilt_r
        yaw  = 12.0 * tilt_l - 11.0 * tilt_r

        p = _base_pose(
            hip_y=-0.8 * w,
            chest_r=(4.0 * w, yaw * 0.20, 0.0),
            neck_r=(-3.0 * w, yaw * 0.38, roll * 0.35),
            head_r=(-4.0 * w, yaw * 0.62, roll * 0.65),
        )
        # Signature intelligent asymmetric single-brow lift + sharp pupil tracking!
        rig.set_face(
            p,
            look_x=0.38 * tilt_l - 0.36 * tilt_r,
            look_y=0.10 * w,
            blink=pulse(t, 1.04, 0.05, 0.03, 0.07),
            brow_l=0.78 * tilt_l - 0.15 * tilt_r,
            brow_r=-0.15 * tilt_l + 0.75 * tilt_r,
            ear_l=0.75 * tilt_l + 0.25 * tilt_r,
            ear_r=0.25 * tilt_l + 0.75 * tilt_r,
            jaw=5.0 * paw_poise,
        )
        targs = _planted_rest(rig)
        fr = rig.fore["fr"]
        targs["fr"] = {
            "pos": [fr["wr"][0] + 1.2 * paw_poise, fr["rest_y"] + 4.8 * paw_poise, fr["wr"][2] - 3.6 * paw_poise],
            "toe": 26.0 * paw_poise,
            "fingers": 44.0 * paw_poise,
        }
        rig.solve_legs(p, targs)
        return p, 10.0 * w, 12.0 * (tilt_l - tilt_r), -8.0 * w

    clips["mood_curious"] = _bake_clip(rig, 2.2, 44, f_curious, loop=False, tail_lag=0.06)

    # -----------------------------------------------------------------------
    # 14. MOOD_ANGRY (1.6 s once) — Brooding Furrowed Glare + Aggressive Ground-Slap Threat!
    # -----------------------------------------------------------------------
    def f_angry(i, t):
        w = pulse(t, 0.04, 0.18, 1.08, 0.26)
        # Left hand raises high (0.20..0.52) and SLAMS forcefully onto the ground (0.52..0.68)!
        raise_l = pulse(t, 0.18, 0.20, 0.14, 0.12)
        slam_imp = pulse(t, 0.56, 0.06, 0.06, 0.18)
        snarl = pulse(t, 0.52, 0.10, 0.36, 0.22)

        p = _base_pose(
            hip_y=-1.2 * w - 1.6 * slam_imp,
            waist_r=(5.0 * w + 4.0 * slam_imp, -4.0 * raise_l, 0.0),
            chest_r=(8.0 * w + 6.0 * slam_imp - 8.0 * raise_l, -7.0 * raise_l, 5.0 * raise_l),
            neck_r=(-4.0 * w + 4.0 * slam_imp, 5.0 * raise_l, 0.0),
            head_r=(6.0 * w - 4.0 * snarl, 2.0 * raise_l, 0.0),
        )
        # Fierce low furrowed brow + pinned ears + brief snarling fang flash on ground-slap!
        rig.set_face(
            p, look_x=0.0, look_y=0.06 * w,
            brow_l=-0.95 * w, brow_r=-0.95 * w,
            ear_l=-0.95 * w, ear_r=-0.95 * w,
            jaw=30.0 * snarl, tongue_rot=6.0 * snarl,
        )
        targs = _planted_rest(rig)
        fl = rig.fore["fl"]
        targs["fl"] = {
            "pos": [fl["wr"][0] + 1.0 * raise_l, fl["rest_y"] + 9.2 * raise_l, fl["wr"][2] - 4.8 * raise_l],
            "toe": 22.0 * raise_l,
            "fingers": 20.0 * raise_l,
        }
        rig.solve_legs(p, targs)
        return p, 18.0 * w + 10.0 * slam_imp, -8.0 * raise_l, -16.0 * w

    clips["mood_angry"] = _bake_clip(rig, 1.6, 32, f_angry, loop=False, tail_lag=0.05)

    # -----------------------------------------------------------------------
    # 15. BITE_SWIPE (0.90 s once) — Fierce Right-Hand Swipe + Snapping Canine Bite!
    # -----------------------------------------------------------------------
    def f_bite_swipe(i, t):
        coil = pulse(t, 0.00, 0.14, 0.06, 0.14)
        swipe = pulse(t, 0.18, 0.10, 0.14, 0.18)
        bite_open = pulse(t, 0.28, 0.12, 0.12, 0.10)
        bite_snap = pulse(t, 0.52, 0.06, 0.08, 0.20)
        lunge = pulse(t, 0.22, 0.16, 0.22, 0.26)

        p = _base_pose(
            hip_y=-2.4 * max(coil, lunge),
            hip_z=2.0 * coil - 1.8 * lunge,
            waist_r=(6.0 * coil - 3.0 * lunge, 8.0 * coil - 10.0 * swipe, 0.0),
            chest_r=(8.0 * coil - 4.0 * lunge, 10.0 * coil - 12.0 * swipe, -5.0 * swipe),
            neck_r=(-8.0 * coil + 10.0 * lunge, -6.0 * coil + 8.0 * swipe, 0.0),
            head_r=(-8.0 * bite_open + 14.0 * bite_snap, 6.0 * swipe, 0.0),
        )
        rig.set_face(
            p, look_x=0.0, look_y=0.05 * lunge,
            brow_l=-1.0 * max(coil, lunge), brow_r=-1.0 * max(coil, lunge),
            ear_l=-1.0 * max(coil, lunge), ear_r=-1.0 * max(coil, lunge),
            jaw=54.0 * bite_open + 6.0 * bite_snap,
            tongue_rot=10.0 * bite_open,
        )
        targs = _planted_rest(rig)
        fr = rig.fore["fr"]
        targs["fr"] = {
            "pos": [fr["wr"][0] + 5.5 * swipe - 1.8 * coil,
                    fr["rest_y"] + 11.5 * swipe + 4.2 * coil,
                    fr["wr"][2] - 8.5 * swipe + 2.2 * coil],
            "toe": 26.0 * swipe,
            "fingers": 52.0 * max(coil, swipe),
        }
        rig.solve_legs(p, targs)
        return p, 24.0 * lunge - 10.0 * coil, -18.0 * swipe, -14.0 * lunge

    clips["bite_swipe"] = _bake_clip(rig, 0.90, 22, f_bite_swipe, loop=False, tail_lag=0.04)

    # -----------------------------------------------------------------------
    # 16. HIT_RECOIL (0.60 s once) — Crisp Directional Flinch, Yelping Jaw & Athletic Recovery!
    # -----------------------------------------------------------------------
    def f_hit_recoil(i, t):
        hit = pulse(t, 0.00, 0.10, 0.10, 0.34)
        p = _base_pose(
            hip_y=-2.6 * hit,
            hip_z=3.4 * hit,
            hip_r=(-6.0 * hit, 8.0 * hit, -5.0 * hit),
            waist_r=(-8.0 * hit, 6.0 * hit, 0.0),
            chest_r=(-10.0 * hit, 10.0 * hit, -6.0 * hit),
            neck_r=(-12.0 * hit, 10.0 * hit, -8.0 * hit),
            head_r=(-10.0 * hit, 8.0 * hit, -6.0 * hit),
        )
        rig.set_face(p, blink=0.95 * hit, brow_l=-0.85 * hit, brow_r=-0.85 * hit,
                     ear_l=-1.0 * hit, ear_r=-1.0 * hit, jaw=34.0 * hit, tongue_rot=8.0 * hit)
        targs = _planted_rest(rig)
        targs["fl"]["pos"][1] += 2.6 * hit
        targs["fr"]["pos"][1] += 1.8 * hit
        targs["fl"]["toe"] = 18.0 * hit
        targs["fr"]["toe"] = 14.0 * hit
        rig.solve_legs(p, targs)
        return p, -20.0 * hit, 18.0 * hit, 18.0 * hit

    clips["hit_recoil"] = _bake_clip(rig, 0.60, 16, f_hit_recoil, loop=False, tail_lag=0.04)

    # -----------------------------------------------------------------------
    # 17. DRINK (2.2 s loop) — Braced-Arm Savanna Waterhole Lapping + Sentinel Horizon Glances!
    # -----------------------------------------------------------------------
    def f_drink(i, t):
        u = t / 2.2
        bow = pulse(t, 0.06, 0.32, 1.44, 0.34)
        lap = max(0.0, math.sin(2.0 * math.pi * t * 3.2)) * pulse(t, 0.32, 0.14, 1.12, 0.18)
        peek = pulse(t, 1.15, 0.12, 0.35, 0.16)

        # Graceful baboon waterhole crouch: snout hovers cleanly at water surface (y ≈ +1.5 px, 0.0 px clip!)
        p = _base_pose(
            hip_y=-3.2 * bow,
            hip_r=(5.0 * bow, 0.0, 0.0),
            waist_r=(8.0 * bow, 0.0, 0.0),
            chest_r=(13.0 * bow, 0.0, 0.0),
            neck_r=(11.0 * bow - 7.0 * peek, 0.0, 0.0),
            head_r=(10.0 * bow - 7.0 * peek + 2.0 * lap, 0.0, 0.0),
        )
        rig.set_face(
            p, look_x=0.14 * math.sin(2.0 * math.pi * u), look_y=0.16 * peek - 0.12 * (1.0 - peek) * bow,
            blink=pulse(t, 0.88, 0.06, 0.03, 0.08),
            brow_l=0.45 * peek, brow_r=0.45 * peek,
            ear_l=0.55 * peek, ear_r=0.55 * peek,
            jaw=14.0 * lap, tongue_rot=14.0 * lap, tongue_ext=0.75 * lap,
        )
        targs = _planted_rest(rig)
        targs["fl"]["pos"][0] += 2.2 * bow
        targs["fr"]["pos"][0] -= 2.2 * bow
        rig.solve_legs(p, targs)
        return p, -10.0 * bow + 4.0 * peek, 5.0 * math.sin(2.0 * math.pi * u), 8.0 * bow

    clips["drink"] = _bake_clip(rig, 2.2, 44, f_drink, loop=False, tail_lag=0.07)

    # -----------------------------------------------------------------------
    # 18. SLEEP (3.2 s loop) — Authentic Huddled Upright Seated Baboon Cliff-Roost Sleep!
    # -----------------------------------------------------------------------
    def f_sleep(i, t):
        u = t / 3.2
        br = math.sin(2.0 * math.pi * u)
        # Curled forward into a cozy cliff-roost huddle: shoulders rounded inward, chin tucked onto chest/knees!
        p = _seated_spine(
            1.0, hunch=12.0 + 1.5 * br,
            head_p=16.5 + 1.8 * br, head_y=3.0, head_r=5.5, breath=br,
        )
        rig.set_face(p, blink=1.0, brow_l=-0.12, brow_r=-0.12, ear_l=-0.35, ear_r=-0.35, jaw=1.5 + 1.2 * max(0.0, br))
        targs = _seated_targets(
            rig, sit_w=1.0,
            bl_off=(-0.3, 0.0, 0.7), br_off=(0.3, 0.0, 0.7),
            l_arm={
                "clavicle": [9.0, -15.0, 8.0],
                "pos": [4.8, 9.6 + 0.25 * br, -3.4],
                "pole": [0.32, -0.30, 1.0],
                "wrist_roll": 38.0,
                "toe": 44.0, "yaw": -30.0, "roll": 14.0,
                "fingers": 60.0, "thumb": 32.0,
            },
            r_arm={
                "clavicle": [9.0, 15.0, -8.0],
                "pos": [-4.8, 9.6 + 0.25 * br, -3.4],
                "pole": [-0.32, -0.30, 1.0],
                "wrist_roll": -38.0,
                "toe": 44.0, "yaw": 30.0, "roll": -14.0,
                "fingers": 60.0, "thumb": 32.0,
            },
        )
        rig.solve_legs(p, targs)
        _seated_tail_pose(p, 1.0, sway=0.0, breath=br * 0.5)
        return p, 0.0, 0.0, 0.0

    clips["sleep"] = _bake_clip(rig, 3.2, 36, f_sleep, loop=True, tail_lag=0.10)

    # -----------------------------------------------------------------------
    # 19. DEATH (1.15 s hold) — Natural Slumped Side Collapse with Folded Limbs & Exact y >= 0.00 Ground Clamp!
    # -----------------------------------------------------------------------
    def f_death(i, t):
        stagger = pulse(t, 0.00, 0.16, 0.06, 0.18)
        fall = ease(_clamp((t - 0.14) / 0.72, 0.0, 1.0))
        settle = ease(_clamp((t - 0.72) / 0.36, 0.0, 1.0))

        # Buckles downward first, curls forward into a relaxed slumped fetal curve, and rolls onto right flank
        p = _base_pose(
            root_p=(0.0, 11.8 * fall, 0.0),
            root_r=(0.0, 0.0, 88.0 * fall),
            hip_y=-3.6 * stagger - 6.0 * fall,
            waist_r=(-4.0 * stagger + 14.0 * fall, 0.0, 0.0),
            chest_r=(-6.0 * stagger + 16.0 * fall, 0.0, 0.0),
            neck_r=(-8.0 * stagger + 16.0 * fall, 0.0, -8.0 * fall),
            head_r=(-6.0 * stagger + 18.0 * fall + 4.0 * settle, 0.0, -6.0 * fall),
        )
        rig.set_face(p, blink=ease(_clamp((t - 0.22) / 0.42, 0.0, 1.0)),
                     brow_l=-0.4 * stagger, brow_r=-0.4 * stagger,
                     ear_l=-0.7 * fall, ear_r=-0.7 * fall,
                     jaw=24.0 * stagger + 12.0 * fall, tongue_rot=6.0 * fall)
        # Relaxed folded primate arms & bent knees (no stiff parallel boards sticking out!)
        # Lower side (l = +X under +88 deg Z roll) tucks comfortably flat; upper side (r = -X) drapes softly downward!
        targs = {
            "fl": {
                "clavicle": [6.0 * fall, -10.0 * fall, 10.0 * fall],
                "pos": list(rig.fore["fl"]["wr"]),
                "fk": ([-18.0, -6.0, 10.0], [-48.0, 0.0, 6.0], [26.0, 0.0, 0.0]),
                "fk_blend": fall, "wrist_roll": 28.0 * fall,
                "fingers": 46.0 * fall, "thumb": 24.0 * fall,
            },
            "fr": {
                "clavicle": [10.0 * fall, 14.0 * fall, -14.0 * fall],
                "pos": list(rig.fore["fr"]["wr"]),
                "fk": ([-28.0, 12.0, 18.0], [-62.0, 0.0, -10.0], [32.0, 0.0, 0.0]),
                "fk_blend": fall, "wrist_roll": -32.0 * fall,
                "fingers": 52.0 * fall, "thumb": 28.0 * fall,
            },
            "bl": {
                "pos": list(rig.hind["bl"]["an"]),
                "fk": ([-36.0, -6.0, 6.0], [52.0, 0.0, 0.0], [24.0, 0.0, 0.0]),
                "fk_blend": fall,
            },
            "br": {
                "pos": list(rig.hind["br"]["an"]),
                "fk": ([-46.0, 8.0, 14.0], [64.0, 0.0, 0.0], [28.0, 0.0, 0.0]),
                "fk_blend": fall,
            },
        }
        rig.solve_legs(p, targs)
        # Set natural limp tail on ground before computing exact whole-body minY clamp!
        for seg, rv in enumerate(([22.0 * fall, 14.0 * fall, -8.0 * fall],
                                  [12.0 * fall, 10.0 * fall, -6.0 * fall],
                                  [-8.0 * fall,  8.0 * fall, -4.0 * fall],
                                  [-10.0 * fall, 6.0 * fall,  0.0],
                                  [-8.0 * fall,  4.0 * fall,  0.0])):
            p[f"tail_{seg + 1}"] = {"rotation": rv}

        # Exact dynamic ground clamp: guarantee 0.00 px subterranean clipping across EVERY bone!
        if fall > 1e-4:
            ms, os = rig.fk_world(p, list(rig.by_name.keys()))
            min_y = 1e9
            for b in raw_bones:
                bn = b["name"]
                for c in b.get("cubes", []):
                    o, sz = c["origin"], c["size"]
                    cm = euler(c["rotation"]) if c.get("rotation") else None
                    cp = c.get("pivot", [o[k] + sz[k] * 0.5 for k in range(3)])
                    for ix in (0, 1):
                        for iy in (0, 1):
                            for iz in (0, 1):
                                pt = [o[0] + ix * sz[0], o[1] + iy * sz[1], o[2] + iz * sz[2]]
                                if cm:
                                    pt = vadd(cp, mat_vec(cm, vsub(pt, cp)))
                                wy = rig.world_pt(ms, os, bn, pt)[1]
                                if wy < min_y:
                                    min_y = wy
            if min_y < 0.05:
                p["root"]["position"][1] += (0.05 - min_y)
        return p, 0.0, 0.0, 0.0

    clips["death"] = _bake_clip(rig, 1.15, 26, f_death, loop="hold", tail_lag=0.07)

    # -----------------------------------------------------------------------
    # 20-21. BLOCKMOVES: STEP_UP_1000 & STEP_DOWN_1000 (1.0 Block = 32.0 Model px!)
    #        Hands-First Primate Kopje Rock Scramble Up & Controlled Nose-Down Drop!
    # -----------------------------------------------------------------------
    def make_primate_step(up=True):
        B = 32.0  # MODEL_SCALE = 0.50 -> 32.0 model px = 1.0 Minecraft block!
        L = 0.95 if up else 0.90
        steps = round(L * 20)
        ahead_px = round(abs(rig.low_front_z) + 4.5, 2) if up else round(abs(rig.fore["fl"]["wr"][2]) + 5.0, 2)
        face_z = -ahead_px
        ledge_h = B if up else -B
        hind_z = rig.hind["bl"]["an"][2]
        travel_dist = round((hind_z - (face_z - 12.0)) + (10.0 if not up else 0.0), 2)
        path_rows = []

        t_coil = 0.16
        t_land = 0.78 if up else 0.74
        air_dur = t_land - t_coil

        def frame(i, t):
            u = t / L
            coil = pulse(t, 0.0, t_coil * 0.65, t_coil * 0.12, t_coil * 0.40)
            u_air = _clamp((t - t_coil) / air_dur, 0.0, 1.0)
            in_air = t_coil <= t <= t_land
            arc = math.sin(math.pi * u_air) if in_air else 0.0
            land = pulse(t, t_land - 0.02, 0.06, 0.02, L - t_land)

            if up:
                # Hands-first primate rock scramble:
                #   1. Rises cleanly to clear 32.0 px BEFORE nose/hands cross face_z (0 ledge clipping)
                #   2. Steep nose-up (-36 deg) launch reaching BOTH HANDS FIRST onto top of rock!
                #   3. Front hands plant on ledge top while hind legs tuck high & vault smoothly onto block!
                dy = B * ease(_clamp((t - t_coil * 0.45) / (air_dur * 0.55), 0.0, 1.0)) + 8.5 * arc
                u_fwd = ease(_clamp((t - (t_coil + air_dur * 0.14)) / (air_dur * 0.86), 0.0, 1.0))
                dz = -travel_dist * u_fwd

                reach_up = pulse(t, t_coil * 0.7, 0.16, 0.14, 0.22)     # nose-up hands-first climb!
                pull_over = pulse(t, t_coil + air_dur * 0.42, 0.16, 0.08, 0.20)  # level & pull hips onto ledge!

                p = _base_pose(
                    hip_y=-3.2 * coil - 1.8 * land,
                    hip_r=(10.0 * coil - 20.0 * reach_up + 8.0 * pull_over + 4.0 * land, 0.0, 0.0),
                    waist_r=(6.0 * coil - 10.0 * reach_up + 4.0 * pull_over + 2.0 * land, 0.0, 0.0),
                    chest_r=(4.0 * coil - 8.0 * reach_up + 6.0 * pull_over + 2.0 * land, 0.0, 0.0),
                    neck_r=(-8.0 * coil + 14.0 * reach_up - 8.0 * pull_over - 4.0 * land, 0.0, 0.0),
                    head_r=(-6.0 * coil + 10.0 * reach_up - 4.0 * pull_over - 2.0 * land, 0.0, 0.0),
                )
                rig.set_face(p, look_y=0.20 * max(coil, reach_up),
                             brow_l=0.35 * reach_up, brow_r=0.35 * reach_up,
                             ear_l=-0.45 * arc, ear_r=-0.45 * arc)

                # Front arms reach high & forward early (catching the ledge!), then pull through under chest!
                targs = {}
                for tag, stag in (("fl", -0.04), ("fr", 0.04)):
                    f = rig.fore[tag]
                    u_f = _clamp((t - t_coil * 0.65) / (air_dur * 0.72) + stag, 0.0, 1.0)
                    fl_lift = math.sin(math.pi * u_f) if (t_coil * 0.65 <= t <= t_land) else 0.0
                    f_reach = math.sin(math.pi * _clamp(u_f * 1.15, 0.0, 1.0)) if (t_coil * 0.65 <= t <= t_land) else 0.0
                    targs[tag] = {
                        "clavicle": [-6.0 * reach_up, -f["side"] * 12.0 * reach_up, 0.0],
                        "pos": [f["wr"][0], f["rest_y"] + 8.5 * fl_lift, f["wr"][2] - 6.5 * f_reach + 3.0 * pull_over],
                        "toe": 26.0 * fl_lift,
                        "fingers": 42.0 * fl_lift,
                        "thumb": 24.0 * fl_lift,
                    }
                # Hind legs push off late, tuck high over the ledge corner, and land solidly behind hands!
                for tag, stag in (("bl", -0.04), ("br", 0.04)):
                    h = rig.hind[tag]
                    u_h = _clamp((t - (t_coil + air_dur * 0.14)) / (air_dur * 0.86) + stag, 0.0, 1.0)
                    hl_lift = math.sin(math.pi * u_h) if (t_coil + air_dur * 0.10 <= t <= t_land) else 0.0
                    targs[tag] = {
                        "pos": [h["an"][0], h["rest_y"] + 8.8 * hl_lift, h["an"][2] + 3.5 * reach_up - 3.5 * pull_over],
                        "toe": 24.0 * hl_lift,
                    }
                rig.solve_legs(p, targs)
                path_rows.append((t, dy, dz))
                return p, 18.0 * reach_up + 24.0 * pull_over, 5.0 * math.sin(2.0 * math.pi * u), -14.0 * arc
            else:
                # Controlled primate drop: nose tilts down to spot landing, front hands reach down first to absorb!
                u_fwd = ease(_clamp((t - t_coil * 0.45) / (air_dur * 0.86), 0.0, 1.0))
                dz = -travel_dist * u_fwd
                dy = -B * ease(_clamp((t - (t_coil + air_dur * 0.36)) / (air_dur * 0.64), 0.0, 1.0)) + 7.2 * arc

                bp = 10.0 * coil + 20.0 * arc + 7.0 * land
                p = _base_pose(
                    hip_y=-2.6 * coil - 2.4 * land,
                    hip_r=(bp * 0.35, 0.0, 0.0),
                    waist_r=(bp * 0.35, 0.0, 0.0),
                    chest_r=(bp * 0.30, 0.0, 0.0),
                    neck_r=(-bp * 0.55, 0.0, 0.0),
                    head_r=(-bp * 0.35 + 14.0 * arc, 0.0, 0.0),
                )
                rig.set_face(p, look_y=-0.20 * arc,
                             brow_l=0.30 * arc, brow_r=0.30 * arc,
                             ear_l=-0.45 * arc, ear_r=-0.45 * arc)

                targs = {}
                for tag, stag in (("fl", -0.05), ("fr", 0.05)):
                    f = rig.fore[tag]
                    al = math.sin(math.pi * _clamp(u_air + stag, 0.0, 1.0)) if in_air else 0.0
                    targs[tag] = {
                        "pos": [f["wr"][0], f["rest_y"] + 5.2 * al, f["wr"][2] - 4.8 * al],
                        "toe": 24.0 * al,
                        "fingers": 38.0 * al,
                        "thumb": 18.0 * al,
                    }
                for tag, stag in (("bl", -0.05), ("br", 0.05)):
                    h = rig.hind[tag]
                    al = math.sin(math.pi * _clamp(u_air + stag, 0.0, 1.0)) if in_air else 0.0
                    targs[tag] = {
                        "pos": [h["an"][0], h["rest_y"] + 6.2 * al, h["an"][2] + 2.2 * al],
                        "toe": 22.0 * al,
                    }
                rig.solve_legs(p, targs)
                path_rows.append((t, dy, dz))
                return p, 36.0 * arc, 6.0 * math.sin(2.0 * math.pi * u), -16.0 * arc

        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.05)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {ledge_h:.1f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        # BlockMoves JSON entry for the game's BlockMoves engine!
        # (from the path note's own 3 decimals, so the move file matches the clip the game and the self-test read)
        rise_arr = [round(round(dy, 3) / B, 4) for _, dy, _ in rows]
        along_arr = [round(-round(dz, 3), 4) for _, _, dz in rows]
        bm = {
            "name": "step_up" if up else "step_down",
            "clips": ["step_up_1000" if up else "step_down_1000"],
            "ahead_px": ahead_px,
            "starts_afloat": False,
            "ends_afloat": False,
            "goes_down": not up,
            "end_level": 1 if up else -1,
            "wet_tick": -20,
            "ticks": steps,
            "rise": [rise_arr],
            "along": [along_arr],
        }
        return made, bm

    clips["step_up_1000"], bm_up = make_primate_step(up=True)
    clips["step_down_1000"], bm_dn = make_primate_step(up=False)

    block_moves = {
        "_made_by": "tools/chacma_baboon_anims.py: never edit by hand",
        "sizes": [1.0],
        "block_px": [32.0],
        "lead_ticks": 4,
        "rest_ticks": 2,
        "moves": [bm_up, bm_dn],
    }

    meta = {
        "walks": walk_speeds,
        "block_moves": block_moves,
    }
    return clips, meta
