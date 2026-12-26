"""African Cheetah (Acinonyx jubatus) — Biomechanical IK Animation, Spring-Spine Gallop & BlockMoves Engine.

Built specifically for our locked Stage 2 Option C · Athletic Hero 39-bone rig:
  - Exact 2-bone analytic foreleg IK + 3-bone digitigrade hind-leg IK (zero foot sliding, zero hyper-extension!)
  - Active Gyro-Stabilized Head Control: computes exact accumulated world pitch of waist + chest + neck_base + neck_upper
    so the cheetah's eyes stay dead-level on prey even through extreme rotary-gallop spine flexion!
  - 2nd-order damped spring physics (`secondary_lag`) across all 6 counterbalance rudder tail bones!
  - 5-Gear Smooth Acceleration Ladder (no 1 -> 100 teleport, every planted paw locked to ground speed!):
      * stalk   (~12.5 px/s = 0.78 b/s) — low crouched shoulder-blade stealth glide
      * walk    (~20.5 px/s = 1.28 b/s) — relaxed 4-beat savanna patrol
      * trot    (~46.0 px/s = 2.88 b/s) — springy diagonal 2-beat hunter trot
      * canter  (~86.0 px/s = 5.38 b/s) — asymmetric 3-beat accelerating bound (bridge gear!)
      * sprint  (~162.0 px/s = 10.13 b/s) — iconic double-suspension rotary gallop (extended + gathered flight!)
  - Explosive Acceleration & Braking One-Shots: sprint_launch, sprint_brake
  - Predator & Life Suite: idle, pounce, bite, sit_down, sit, sit_up, rest_down, rest, rest_up, drink, death
  - BlockMoves: step_up_1000, step_down_1000
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    aim, clip, euler, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub,
    animations, write_assets, block_moves, write_block_moves,
)
from motion_kit import (  # noqa: E402
    walk_feet,
    clip_now, digitigrade_leg, ease, on_path, path_note, pulse, ramp,
    secondary_lag, stride, travel, two_bone,
)
import cheetah_models  # noqa: E402


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def _lerp_deg(a, b, w):
    out = []
    for k in range(3):
        d = (b[k] - a[k] + 180.0) % 360.0 - 180.0
        out.append(a[k] + d * w)
    return out


def _eval_cos_knots(u, knots):
    """C1-smooth cosine interpolation through sorted (u_i, val_i) knots (scalar or list)."""
    if u <= knots[0][0]:
        return knots[0][1]
    if u >= knots[-1][0]:
        return knots[-1][1]
    for i in range(len(knots) - 1):
        u0, v0 = knots[i]
        u1, v1 = knots[i + 1]
        if u <= u1:
            t = (u - u0) / max(1e-6, u1 - u0)
            w = 0.5 - 0.5 * math.cos(math.pi * t)
            if isinstance(v0, (list, tuple)):
                return [v0[k] + (v1[k] - v0[k]) * w for k in range(len(v0))]
            return v0 + (v1 - v0) * w
    return knots[-1][1]


def _unwrap(made):
    """Keep consecutive rotation keyframes within 180 deg so GeckoLib never flips the long way round."""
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


class CheetahRig:
    """Exact pivot kinematics, analytical IK solver, gyro-head stabilizer & expression controller."""

    def __init__(self, raw_bones):
        self.by_name = {b["name"]: b for b in raw_bones}
        self.piv = {b["name"]: list(b["pivot"]) for b in raw_bones}
        self.parent = {b["name"]: b.get("parent") for b in raw_bones}

        self.fore = {}
        for tag, side in (("fl", 1), ("fr", -1)):
            sh = self.piv[f"leg_{tag}_1"]
            el = self.piv[f"leg_{tag}_2"]
            wr = self.piv[f"leg_{tag}_paw"]
            self.fore[tag] = {
                "side": side, "sh": sh, "el": el, "wr": wr,
                "v1": vsub(el, sh), "v2": vsub(wr, el),
                "l1": vlen(vsub(el, sh)), "l2": vlen(vsub(wr, el)),
                "rest_y": wr[1], "rest_x": wr[0], "rest_z": wr[2],
            }

        self.hind = {}
        for tag, side in (("bl", 1), ("br", -1)):
            hp = self.piv[f"leg_{tag}_1"]
            kn = self.piv[f"leg_{tag}_2"]
            hk = self.piv[f"leg_{tag}_3"]
            an = self.piv[f"leg_{tag}_paw"]
            v3 = vsub(an, hk)
            rest_hock = math.degrees(math.atan2(-v3[2], max(0.01, -v3[1])))
            self.hind[tag] = {
                "side": side, "hp": hp, "kn": kn, "hk": hk, "an": an,
                "v1": vsub(kn, hp), "v2": vsub(hk, kn), "v3": v3,
                "l1": vlen(vsub(kn, hp)), "l2": vlen(vsub(hk, kn)), "l3": vlen(v3),
                "rest_hock": rest_hock, "rest_y": an[1], "rest_x": an[0], "rest_z": an[2],
            }

    def fk_world(self, pose, target_bones=("root", "body", "waist", "chest", "hips", "neck_base", "neck_upper", "head")):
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

    def set_gyro_head(self, pose, target_pitch=0.0, target_yaw=0.0, target_roll=0.0):
        """Counter-rotate `head` against body+waist+chest+neck_base+neck_upper so eyes stay rock-steady on prey!"""
        sum_r = [0.0, 0.0, 0.0]
        for b in ("body", "waist", "chest", "neck_base", "neck_upper"):
            r = pose.get(b, {}).get("rotation", (0.0, 0.0, 0.0))
            for k in range(3):
                sum_r[k] += r[k]
        pose["head"] = {
            "rotation": [target_pitch - sum_r[0], target_yaw - sum_r[1], target_roll - sum_r[2]]
        }

    def stabilize_head_height(self, pose, target_head_y, base_nb, base_nu,
                              target_pitch=0.0, target_yaw=0.0, target_roll=0.0,
                              nb_limits=(-34.0, 52.0), nu_limits=(-26.0, 32.0)):
        """Lock head world-Y onto a laser-flat horizontal rail via neck counter-pitch + gyro head leveling!"""
        nb = base_nb
        nu = base_nu
        for _ in range(7):
            pose["neck_base"] = {"rotation": [nb, 0.0, 0.0]}
            pose["neck_upper"] = {"rotation": [nu, 0.0, 0.0]}
            mats, origs = self.fk_world(pose, ("root", "body", "waist", "chest", "neck_base", "neck_upper"))
            head_w = self.world_pt(mats, origs, "neck_upper", self.piv["head"])
            err_y = head_w[1] - target_head_y
            if abs(err_y) < 0.02:
                break
            # Positive rx on forward (-Z) neck tilts head DOWN (-Y) -> positive err_y needs positive delta_rx!
            delta = err_y * 10.5
            nb = _clamp(nb + delta * 0.65, nb_limits[0], nb_limits[1])
            nu = _clamp(nu + delta * 0.35, nu_limits[0], nu_limits[1])
        pose["neck_base"] = {"rotation": [nb, 0.0, 0.0]}
        pose["neck_upper"] = {"rotation": [nu, 0.0, 0.0]}
        self.set_gyro_head(pose, target_pitch=target_pitch, target_yaw=target_yaw, target_roll=target_roll)

    def solve_legs(self, pose, targets):
        """Exact analytical IK solver for 2-bone forelegs & 3-bone digitigrade hind legs (supports FK blend + scapula/hip glide)."""
        mats, origs = self.fk_world(pose, ("root", "body", "waist", "chest", "hips"))
        m_chest, m_hips = mats["chest"], mats["hips"]
        mt_chest, mt_hips = transpose(m_chest), transpose(m_hips)

        for tag in ("fl", "fr"):
            f = self.fore[tag]
            spec = targets.get(tag, {})
            sh_off = spec.get("root_off")
            fk = spec.get("fk")
            fb = spec.get("fk_blend", 1.0 if (fk is not None and "pos" not in spec) else 0.0)
            if fk is not None and fb >= 0.999:
                c1 = {"rotation": list(fk[0])}
                if sh_off is not None:
                    c1["position"] = list(sh_off)
                pose[f"leg_{tag}_1"] = c1
                pose[f"leg_{tag}_2"] = {"rotation": list(fk[1])}
                pose[f"leg_{tag}_paw"] = {"rotation": list(fk[2])}
                continue
            sh_loc = vadd(f["sh"], sh_off) if sh_off is not None else f["sh"]
            sh_w = self.world_pt(mats, origs, "chest", sh_loc)
            wr_w = list(spec.get("pos", f["wr"]))
            pole = spec.get("pole", [f["side"] * 0.14, 0.0, 1.0])
            el_w, wr_eff, _ = two_bone(sh_w, f["l1"], f["l2"], wr_w, pole, reach=0.985)
            r1 = rot(aim(f["v1"], mat_vec(mt_chest, vsub(el_w, sh_w))))
            m1_w = mat_mul(m_chest, euler(r1))
            r2 = rot(aim(f["v2"], mat_vec(transpose(m1_w), vsub(wr_eff, el_w))))
            m2_w = mat_mul(m1_w, euler(r2))
            paw_w = euler([spec.get("toe", 0.0), spec.get("paw_yaw", 0.0), spec.get("paw_roll", 0.0)])
            rp = rot(mat_mul(transpose(m2_w), paw_w))
            if fk is not None and fb > 1e-4:
                r1 = _lerp_deg(r1, fk[0], fb)
                r2 = _lerp_deg(r2, fk[1], fb)
                rp = _lerp_deg(rp, fk[2], fb)
            c1 = {"rotation": r1}
            if sh_off is not None:
                c1["position"] = list(sh_off)
            pose[f"leg_{tag}_1"] = c1
            pose[f"leg_{tag}_2"] = {"rotation": r2}
            pose[f"leg_{tag}_paw"] = {"rotation": rp}

        for tag in ("bl", "br"):
            h = self.hind[tag]
            spec = targets.get(tag, {})
            hp_off = spec.get("root_off")
            fk = spec.get("fk")
            fb = spec.get("fk_blend", 1.0 if (fk is not None and "pos" not in spec) else 0.0)
            if fk is not None and fb >= 0.999:
                c1 = {"rotation": list(fk[0])}
                if hp_off is not None:
                    c1["position"] = list(hp_off)
                pose[f"leg_{tag}_1"] = c1
                pose[f"leg_{tag}_2"] = {"rotation": list(fk[1])}
                pose[f"leg_{tag}_3"] = {"rotation": list(fk[2])}
                pose[f"leg_{tag}_paw"] = {"rotation": list(fk[3])}
                continue
            hp_loc = vadd(h["hp"], hp_off) if hp_off is not None else h["hp"]
            hp_w = self.world_pt(mats, origs, "hips", hp_loc)
            an_w = list(spec.get("pos", h["an"]))
            pole = spec.get("pole", [h["side"] * 0.14, 0.0, -1.0])
            hock_deg = spec.get("hock", h["rest_hock"])
            pts, _ = digitigrade_leg(
                hp_w, (h["l1"], h["l2"], h["l3"]), an_w, pole=pole,
                hock_deg=hock_deg, side_yaw_deg=spec.get("yaw", 0.0), reach=0.985,
            )
            _, kn_w, hk_w, an_eff = pts
            r1 = rot(aim(h["v1"], mat_vec(mt_hips, vsub(kn_w, hp_w))))
            m1_w = mat_mul(m_hips, euler(r1))
            r2 = rot(aim(h["v2"], mat_vec(transpose(m1_w), vsub(hk_w, kn_w))))
            m2_w = mat_mul(m1_w, euler(r2))
            r3 = rot(aim(h["v3"], mat_vec(transpose(m2_w), vsub(an_eff, hk_w))))
            m3_w = mat_mul(m2_w, euler(r3))
            paw_w = euler([spec.get("toe", 0.0), spec.get("paw_yaw", 0.0), spec.get("paw_roll", 0.0)])
            rp = rot(mat_mul(transpose(m3_w), paw_w))
            if fk is not None and fb > 1e-4:
                r1 = _lerp_deg(r1, fk[0], fb)
                r2 = _lerp_deg(r2, fk[1], fb)
                r3 = _lerp_deg(r3, fk[2], fb)
                rp = _lerp_deg(rp, fk[3], fb)
            c1 = {"rotation": r1}
            if hp_off is not None:
                c1["position"] = list(hp_off)
            pose[f"leg_{tag}_1"] = c1
            pose[f"leg_{tag}_2"] = {"rotation": r2}
            pose[f"leg_{tag}_3"] = {"rotation": r3}
            pose[f"leg_{tag}_paw"] = {"rotation": rp}

    def set_face(self, pose, blink=0.0, look_x=0.0, look_y=0.0, brow_drop=0.0, brow_tilt=0.0,
                 ear_back=0.0, ear_out=0.0, ear_asym=0.0, jaw=0.0, tongue=0.0):
        """Animate cheetah eyes, brows, ears, jaw & tongue cleanly within rest-pose clearances."""
        b = _clamp(blink, 0.0, 1.0)
        ly = -0.64 * b
        pose["lid_l"] = {"position": [0.0, ly, 0.0]}
        pose["lid_r"] = {"position": [0.0, ly, 0.0]}
        px = _clamp(look_x, -0.18, 0.18)
        py = _clamp(look_y, -0.10, 0.10)
        tuck = 0.09 if b > 0.6 else 0.0
        pose["pupil_l"] = {"position": [px, py, tuck]}
        pose["pupil_r"] = {"position": [px, py, tuck]}
        pose["brow_l"] = {"position": [0.0, -brow_drop, 0.0], "rotation": [0.0, 0.0, -brow_tilt]}
        pose["brow_r"] = {"position": [0.0, -brow_drop, 0.0], "rotation": [0.0, 0.0, brow_tilt]}
        # Ears: positive X pitches back, Z tilts outward
        pose["ear_l"] = {"rotation": [ear_back + ear_asym, -ear_out * 0.4,  ear_out]}
        pose["ear_r"] = {"rotation": [ear_back - ear_asym,  ear_out * 0.4, -ear_out]}
        # Jaw: positive X opens downward
        j = max(0.0, jaw)
        pose["jaw"] = {"rotation": [j, 0.0, 0.0]}
        pose["tongue"] = {"rotation": [tongue - max(0.0, j - 10.0) * 0.18, 0.0, 0.0]}

    def set_claws(self, pose, fl=0.0, fr=0.0, bl=0.0, br=0.0):
        """Animate the cheetah's semi-retractable cleat-claws (0.0 = resting exposed cleats, 1.0 = full 1.72x sprint/attack traction flare!)."""
        for tag, ext in (("fl", fl), ("fr", fr), ("bl", bl), ("br", br)):
            e = _clamp(ext, 0.0, 1.0)
            pose[f"claws_{tag}"] = {
                "scale": [1.0 + 0.16 * e, 1.0 + 0.22 * e, 1.0 + 0.72 * e],
                "position": [0.0, 0.08 * e, -0.06 * e],
                "rotation": [0.0, 0.0, 0.0],
            }

    def apply_tail(self, pose, pitch_lift, yaw_arr, pitch_arr):
        """6-bone heavy counterbalance rudder tail: positive rx lifts tail UP (+Z axis)."""
        weights = (0.34, 0.22, 0.16, 0.12, 0.09, 0.07)
        for i in range(6):
            pose[f"tail_{i + 1}"] = {
                "rotation": [pitch_lift * weights[i] + pitch_arr[i], yaw_arr[i], 0.0]
            }


def _bake_clip(rig, name, length, steps, frame_fn, loop=True, tail_lag=0.075):
    """Bake frames with 2nd-order damped spring physics (`secondary_lag`) across all 6 tail bones."""
    clip_now(name)
    is_loop = (loop is True)
    dt = length / steps
    raw_frames = [frame_fn(length * k / steps) for k in range(steps + 1)]

    # Extract 6-bone tail target trajectories for spring lag
    tail_t_rx = [[f.get(f"tail_{i + 1}", {}).get("rotation", [0.0, 0.0, 0.0])[0] for f in raw_frames] for i in range(6)]
    tail_t_ry = [[f.get(f"tail_{i + 1}", {}).get("rotation", [0.0, 0.0, 0.0])[1] for f in raw_frames] for i in range(6)]
    tail_t_rz = [[f.get(f"tail_{i + 1}", {}).get("rotation", [0.0, 0.0, 0.0])[2] for f in raw_frames] for i in range(6)]

    # Wave cascades smoothly down tail_1 -> tail_6 (distal rudder tip trails with realistic whip inertia!)
    lag_rx, lag_ry, lag_rz = [], [], []
    for i in range(6):
        tl = tail_lag * (0.75 + 0.28 * i)
        zeta = 0.72 - 0.03 * i
        lag_rx.append(secondary_lag(tail_t_rx[i], dt, tl, damping=zeta, loop=is_loop))
        lag_ry.append(secondary_lag(tail_t_ry[i], dt, tl * 1.10, damping=zeta, loop=is_loop))
        lag_rz.append(secondary_lag(tail_t_rz[i], dt, tl * 1.05, damping=zeta, loop=is_loop))

    for k, f in enumerate(raw_frames):
        for i in range(6):
            f[f"tail_{i + 1}"] = {"rotation": [lag_rx[i][k], lag_ry[i][k], lag_rz[i][k]]}

    if is_loop:
        # Enforce bit-exact seamless loop closure (frame N == frame 0)
        raw_frames[-1] = {
            bn: {ch: list(val) for ch, val in chans.items()}
            for bn, chans in raw_frames[0].items()
        }

    def sample_baked(t):
        idx = int(round((t / length) * steps))
        idx = max(0, min(steps, idx))
        return raw_frames[idx]

    made = clip(length, sample_baked, steps, loop=loop)
    _unwrap(made)
    return made


# ==============================================================================
# GAIT SPECIFICATIONS (Exact Ground-Locked Speed = stride_len / (duty * cycle))
# ==============================================================================
GAIT_SPECS = {
    # 1. STALK: Low crouched stealth glide (shoulders stay sleek, eyes dead-locked!)
    "stalk": {
        "cycle": 1.32, "steps": 28, "duty": 0.72, "stride": 10.2, "lift": 1.85,
        "phases": walk_feet(0.20),
        "body_y": -3.10, "bounce": 0.18, "sway_x": 0.24, "sway_yaw": 2.4, "roll": 1.4,
        "waist_pitch": 3.5, "chest_pitch": -2.5, "hips_pitch": -4.0,
        "neck_base": 24.0, "neck_upper": 14.0, "head_pitch": -1.5,
        "hock_base": 30.0, "hock_amp": 7.0,
        "tail_lift": 16.0, "tail_sway": 7.5, "tail_wave": 5.0,
        "z_shift_f": -0.20, "z_shift_b": 0.10,
    },
    # 2. WALK: Relaxed, confident golden-plains patrol (100% reach-verified, 0.00 miss!)
    "walk": {
        "cycle": 0.90, "steps": 24, "duty": 0.66, "stride": 10.0, "lift": 2.35,
        "phases": walk_feet(0.18),                    # as filmed cheetahs walk (tools/real_strides.py)
        "body_y": -1.85, "bounce": 0.28, "sway_x": 0.28, "sway_yaw": 2.8, "roll": 1.8,
        "waist_pitch": 0.0, "chest_pitch": 0.0, "hips_pitch": 0.0,
        "neck_base": 3.5, "neck_upper": 2.0, "head_pitch": 0.0,
        "hock_base": 20.0, "hock_amp": 10.0,
        "tail_lift": 16.0, "tail_sway": 8.5, "tail_wave": 6.0,
        "z_shift_f": -0.15, "z_shift_b": 0.00,
    },
    # 3. TROT: Brisk, elastic diagonal 2-beat savanna hunter trot
    "trot": {
        "cycle": 0.58, "steps": 22, "duty": 0.48, "stride": 11.0, "lift": 3.10,
        "phases": {"fl": 0.00, "br": 0.00, "fr": 0.50, "bl": 0.50},
        "body_y": -2.20, "bounce": 0.45, "sway_x": 0.15, "sway_yaw": 2.0, "roll": 1.6,
        "waist_pitch": 1.5, "chest_pitch": -1.5, "hips_pitch": 0.0,
        "neck_base": 9.0, "neck_upper": 6.0, "head_pitch": 0.0,
        "hock_base": 22.0, "hock_amp": 12.0,
        "tail_lift": 26.0, "tail_sway": 5.5, "tail_wave": 4.8,
        "z_shift_f": -0.20, "z_shift_b": 0.05,
    },
    # 4. CANTER: Asymmetric 3-beat accelerating lope (natural bridge gear between Trot & Sprint!)
    "canter": {
        "cycle": 0.56, "steps": 26, "duty": 0.34, "stride": 11.4, "lift": 3.45,
        "touch": {"bl": 0.00, "br": 0.10, "fr": 0.44, "fl": 0.54},
        "body_y": -2.30, "bounce": 1.65, "sway_x": 0.08, "sway_yaw": 1.2, "roll": 1.6,
        "waist_pitch": 0.0, "chest_pitch": 0.0, "hips_pitch": 0.0,
        "neck_base": 15.0, "neck_upper": 8.0, "head_pitch": 0.0,
        "head_target_y": 13.45,
        "hock_base": 20.0, "hock_amp": 12.0,
        "tail_lift": 22.0, "tail_sway": 3.5, "tail_wave": 4.5,
        "z_shift_f": -0.35, "z_shift_b": -0.10,
        "spine_flex": 13.5, "fk_amp": 0.62,
    },
    # 5. SPRINT: 1200fps Double-Suspension Rotary Gallop (Full Forward Reach + Straight-Back Kick + Cross-Under Coil + Laser Head!)
    "sprint": {
        "cycle": 0.58, "steps": 28, "duty": 0.24, "stride": 12.2, "lift": 3.85,
        "touch": {"bl": 0.00, "br": 0.08, "fr": 0.50, "fl": 0.58},
        "body_y": -2.35, "bounce": 2.45, "sway_x": 0.05, "sway_yaw": 1.0, "roll": 1.8,
        "waist_pitch": 0.0, "chest_pitch": 0.0, "hips_pitch": 0.0,
        "neck_base": 19.0, "neck_upper": 10.0, "head_pitch": 0.0,
        "head_target_y": 13.05,
        "hock_base": 18.0, "hock_amp": 14.0,
        "tail_lift": 25.0, "tail_sway": 2.5, "tail_wave": 5.0,
        "z_shift_f": -0.45, "z_shift_b": -0.25,
        "spine_flex": 24.0, "fk_amp": 1.00,
    },
}


def gait_speed_px_s(name):
    """Exact physical forward speed (model px/sec) where every planted paw has 0.00 px world ground slide!"""
    g = GAIT_SPECS[name]
    return g["stride"] / (g["duty"] * g["cycle"])


def _build_gait_clip(rig, name):
    """Build a ground-locked locomotion clip (pure IK for stalk/walk/trot; 1200fps Hybrid IK-Stance + Athletic FK-Flight for canter/sprint)."""
    g = GAIT_SPECS[name]
    L, steps = g["cycle"], g["steps"]
    duty, stride_len, lift_h = g["duty"], g["stride"], g["lift"]
    phases = g.get("phases")
    touch = g.get("touch")
    is_gallop = name in ("canter", "sprint")
    sflex = g.get("spine_flex", 0.0)
    fk_amp = g.get("fk_amp", 0.0)

    # 1200fps Slow-Mo Airborne FK Trajectories (C1-smooth over swing u = 0..1):
    #   Anatomical Cat Foreleg: NEGATIVE r2 flexes (folds) the elbow forward/up under the chest; r2 = +15..+20 straightens it!
    #   Foreleg: lift-off -> humerus swept far back + wrist flicked in Gathered Flight (u~0.22) ->
    #            deep anatomical elbow fold tucked tightly up under chest (u~0.48) ->
    #            EXTREME FULL STRAIGHT FORWARD REACH PAST NOSE (u~0.80) -> ground-matching sweep -> IK touchdown!
    FORE_FK_KNOTS = [
        (0.00, [ 28.0,  -8.0,  22.0,  0.00,  0.65]),   # [r1, r2, rp, sh_y, sh_z]
        (0.14, [ 54.0, -32.0,  40.0,  0.15,  1.15]),   # Sweeping far back behind shoulder
        (0.24, [ 58.0, -52.0,  46.0,  0.18,  1.25]),   # Gathered Flight peak: humerus swept far back, forearm tucked cleanly under ribs!
        (0.35, [ 42.0, -84.0,  46.0,  0.16,  0.80]),   # Early elbow tuck keeps paw & claws cleanly above Y=0 on hind touchdown!
        (0.47, [ 10.0, -82.0,  40.0,  0.10,  0.20]),   # Mid-swing recovery: elbow flexed naturally tightly up under chest!
        (0.60, [-30.0, -54.0,  28.0, -0.04, -0.50]),   # Humerus driving rapidly forward while forearm smoothly unfolds!
        (0.72, [-60.0,  -6.0,  22.0, -0.22, -1.00]),   # Extended Flight whip-open!
        (0.81, [-69.0,  14.0,  24.0, -0.34, -1.15]),   # Extended Flight PEAK: sleek forward reach past chin/nose!
        (0.92, [-52.0,  12.0,  10.0, -0.15, -0.88]),   # Ground-matching downward paw sweep
        (1.00, [-26.0,   6.0,   2.0,  0.00, -0.70]),   # Seamless handoff into IK touchdown
    ]
    #   Hindleg: lift-off -> EXTREME STRAIGHT-BACK ROCKET KICK under horizontal tail (u~0.18) ->
    #            high-tucked mid-swing fold -> DEEP FORWARD CROSS-UNDER AHEAD OF FRONT PAWS (u~0.82) -> IK touchdown!
    HIND_FK_KNOTS = [
        (0.00, [ 50.0, -42.0,  24.0,  14.0,  0.00,  0.55]),  # [r1, r2, r3, rp, hp_y, hp_z]
        (0.16, [ 72.0, -56.0,  40.0,  22.0,  0.00,  0.88]),  # Extended Flight PEAK: razor-straight horizontal rocket kick!
        (0.28, [ 66.0, -50.0,  36.0,  20.0,  0.00,  0.80]),  # Trail hind sustaining full straight extension
        (0.48, [ -2.0,  36.0, -20.0,  22.0,  0.12, -0.15]),  # Mid-swing: knee tucked high cleanly above savanna ground!
        (0.64, [-24.0,  36.0, -24.0,  16.0,  0.18, -0.60]),  # Forward recovery with clean ground clearance!
        (0.76, [-38.0,  26.0, -24.0,  12.0,  0.20, -0.92]),  # Gathered Flight surge
        (0.86, [-40.0,  24.0, -24.0,  10.0,  0.22, -0.95]),  # Gathered Flight PEAK: hind paws cross AHEAD of front paws!
        (0.94, [-24.0,  14.0, -12.0,   5.0,  0.10, -0.70]),  # Pre-touchdown drop onto savanna
        (1.00, [-12.0,   6.0,  -4.0,   0.0,  0.00, -0.55]),  # Seamless handoff into IK touchdown
    ]

    def frame(t):
        ph = (t / L) % 1.0
        pose = {"root": {"rotation": [0.0, 0.0, 0.0], "position": [0.0, 0.0, 0.0]}}

        # Evaluate each foot's exact ground-locked stance & smooth swing curve
        f_eval = {}
        planted_n = 0
        for tag in ("bl", "fl", "br", "fr"):
            p = (ph - touch[tag]) % 1.0 if touch is not None else (ph + phases[tag]) % 1.0
            sw, lf = stride(p, duty)
            planted = p < duty
            if planted:
                planted_n += 1
            f_eval[tag] = {"p": p, "sw": sw, "lf": lf, "planted": planted}

        side_diff = 0.5 * ((f_eval["fl"]["sw"] - f_eval["fr"]["sw"]) + (f_eval["bl"]["sw"] - f_eval["br"]["sw"]))

        if is_gallop:
            # Exact 1200fps Double-Suspension Rotary Gallop Biomechanics:
            #   sprint: bl[0.00..0.24], br[0.08..0.32], EXT_FLIGHT[0.32..0.50], fr[0.50..0.74], fl[0.58..0.82], GAT_FLIGHT[0.82..1.00]
            #   canter: bl[0.00..0.34], br[0.10..0.44], fr[0.44..0.78], fl[0.54..0.88], GAT_FLIGHT[0.88..1.00]
            if name == "sprint":
                ext_air = math.sin(math.pi * _clamp((ph - 0.32) / 0.18, 0.0, 1.0)) ** 1.15
                gat_air = math.sin(math.pi * _clamp((ph - 0.82) / 0.18, 0.0, 1.0)) ** 1.15
                air_lift = g["bounce"] * (0.95 * ext_air + 1.05 * gat_air)
                coil_peak = 0.91
            else:
                ext_air = math.sin(math.pi * _clamp((ph - 0.36) / 0.16, 0.0, 1.0)) ** 1.4
                gat_air = math.sin(math.pi * _clamp((ph - 0.88) / 0.12, 0.0, 1.0)) ** 1.2
                air_lift = g["bounce"] * (0.35 * ext_air + 0.95 * gat_air)
                coil_peak = 0.94

            by = g["body_y"] + air_lift

            # Spring-spine coil (+1.0 at Gathered Flight peak) vs flat extension (-1.0 at Extended Flight peak):
            # Asymmetric cat spine: arches deeply into a C-bow on gather, stretches arrow-flat/slightly concave on extend!
            ang = 2.0 * math.pi * (ph - coil_peak)
            coil_wave = math.cos(ang)
            pitch_wave = math.sin(ang)  # +1 on hind drive launch, 0 in BOTH flights (level missile!), -1 on front catch

            coil_pos = max(0.0, coil_wave)
            ext_pos  = max(0.0, -coil_wave)

            body_pitch  = -pitch_wave * (4.8 if name == "sprint" else 3.2)
            waist_pitch = (coil_pos * 0.38 - ext_pos * 0.22) * sflex
            chest_pitch = (coil_pos * 0.66 - ext_pos * 0.34) * sflex
            hips_pitch  = (-coil_pos * 0.96 + ext_pos * 0.60) * sflex

            pose["body"]  = {"position": [0.0, by, 0.0], "rotation": [body_pitch, 0.0, side_diff * g["roll"]]}
            pose["waist"] = {"rotation": [waist_pitch, -side_diff * g["sway_yaw"], 0.0]}
            pose["chest"] = {"rotation": [chest_pitch, side_diff * g["sway_yaw"] * 0.8, 0.0]}
            pose["hips"]  = {"rotation": [hips_pitch, -side_diff * g["sway_yaw"] * 0.8, 0.0]}

            # LASER-FLAT GYRO-STABILIZED HEAD:
            # Solves exact neck counter-pitch so the head rides on a dead-level horizontal rail (constant world Y + 0 deg pitch!)
            base_nb = g["neck_base"] - coil_wave * (sflex * 0.28)
            base_nu = g["neck_upper"] - coil_wave * (sflex * 0.12)
            rig.stabilize_head_height(
                pose, target_head_y=g["head_target_y"], base_nb=base_nb, base_nu=base_nu,
                target_pitch=g["head_pitch"], target_yaw=0.0, target_roll=0.0,
            )

            # Heavy counterbalance rudder tail: counter-stabilized against hips_pitch so it streams LONG & HORIZONTAL
            # in Extended Flight (never curling up like a scorpion!) and pumps softly down in Gathered Coil!
            t_lift = g["tail_lift"] - hips_pitch * 0.55
            t_pump = (ext_pos * 2.5 - coil_pos * 8.0) * (1.0 if name == "sprint" else 0.65)
            t_pitch = [t_pump * w for w in (0.35, 0.22, 0.12, -0.02, -0.08, -0.12)]
            t_yaw = [math.sin(ang - i * 0.45) * g["tail_sway"] for i in range(6)]
            rig.apply_tail(pose, t_lift, t_yaw, t_pitch)

            ear_aero = 16.0 if name == "sprint" else 8.0
            rig.set_face(pose, brow_drop=0.06, brow_tilt=4.5, ear_back=ear_aero, ear_out=6.0,
                         jaw=4.5 if name == "sprint" else 1.5)
        else:
            air_lift = 0.0
            # Grounded 4-beat Stalk / Walk / 2-beat Trot
            tau = 2.0 * math.pi * ph
            bounce_wave = 0.5 - 0.5 * math.cos(2.0 * tau) if name != "trot" else (0.5 - 0.5 * math.cos(2.0 * tau - 0.35))
            by = g["body_y"] + g["bounce"] * bounce_wave
            bx = math.sin(tau) * g["sway_x"]
            yaw_sh = (f_eval["fr"]["sw"] - f_eval["fl"]["sw"]) * g["sway_yaw"]
            yaw_hp = (f_eval["br"]["sw"] - f_eval["bl"]["sw"]) * g["sway_yaw"]
            if name != "trot":                            # a shoulder goes forward with its own leg, not against it
                yaw_sh, yaw_hp = -yaw_sh, -yaw_hp
            roll_b = (f_eval["fl"]["lf"] - f_eval["fr"]["lf"]) * g["roll"]

            pose["body"]  = {"position": [bx, by, 0.0], "rotation": [0.0, 0.0, roll_b]}
            pose["waist"] = {"rotation": [g["waist_pitch"] + bounce_wave * 1.4, (yaw_sh - yaw_hp) * 0.35, 0.0]}
            pose["chest"] = {"rotation": [g["chest_pitch"] - bounce_wave * 1.2, yaw_sh * 0.75, -roll_b * 0.35]}
            pose["hips"]  = {"rotation": [g["hips_pitch"] + bounce_wave * 1.2, yaw_hp * 0.75, -roll_b * 0.35]}

            nb_bob = math.sin(2.0 * tau + 0.4) * (1.2 if name == "stalk" else 2.0)
            pose["neck_base"]  = {"rotation": [g["neck_base"] + nb_bob, -yaw_sh * 0.35, 0.0]}
            pose["neck_upper"] = {"rotation": [g["neck_upper"] - nb_bob * 0.4, -yaw_sh * 0.25, 0.0]}
            rig.set_gyro_head(pose, target_pitch=g["head_pitch"], target_yaw=0.0, target_roll=0.0)

            t_yaw = [math.sin(tau - i * 0.58) * g["tail_sway"] * (0.45 + 0.14 * i) for i in range(6)]
            t_pitch = [math.cos(2.0 * tau - i * 0.50) * g["tail_wave"] * (0.35 + 0.10 * i) for i in range(6)]
            rig.apply_tail(pose, g["tail_lift"], t_yaw, t_pitch)

            if name == "stalk":
                rig.set_face(pose, brow_drop=0.08, brow_tilt=5.5, ear_back=12.0, ear_out=10.0)
            else:
                rig.set_face(pose, brow_drop=0.02 if name == "trot" else 0.0, ear_back=4.0 if name == "trot" else 0.0)

        # Solve all 4 legs: 100% pure ground-locked IK during stance + 1200fps athletic airborne FK during gallop flight!
        targets = {}
        for tag in ("fl", "fr"):
            f = rig.fore[tag]
            fe = f_eval[tag]
            dz = -fe["sw"] * (stride_len * 0.5)
            dy = fe["lf"] * lift_h + (0.0 if fe["planted"] else air_lift * 0.85 * min(1.0, fe["lf"] * 2.2))
            spec = {
                "pos": [f["rest_x"], f["rest_y"] + dy, f["rest_z"] + g["z_shift_f"] + dz],
                "pole": [f["side"] * 0.12, 0.0, 1.0],
            }
            if fe["planted"]:
                st_u = fe["p"] / duty
                spec["toe"] = 14.0 * ease((st_u - 0.82) / 0.18) if st_u > 0.82 else 0.0
                if is_gallop:
                    # Free-floating scapula glides smoothly back through stance while IK locks paw to ground!
                    sc_z = (-0.70 + 1.35 * st_u) * fk_amp
                    spec["root_off"] = [0.0, 0.0, sc_z]
            else:
                sw_u = (fe["p"] - duty) / (1.0 - duty)
                spec["toe"] = 34.0 * math.sin(math.pi * sw_u) * (1.0 - 0.55 * sw_u)
                if is_gallop and fk_amp > 0.0:
                    vals = _eval_cos_knots(sw_u, FORE_FK_KNOTS)
                    r1, r2, rp, sc_y, sc_z = vals
                    # Smooth bell blend: 0.0 at lift-off & touchdown, full fk_amp through mid-air flight!
                    b_in  = ease(_clamp(sw_u / 0.14, 0.0, 1.0))
                    b_out = ease(_clamp((1.0 - sw_u) / 0.15, 0.0, 1.0))
                    spec["fk"] = ([r1, 0.0, 0.0], [r2, 0.0, 0.0], [rp, 0.0, 0.0])
                    spec["fk_blend"] = fk_amp * min(b_in, b_out)
                    spec["root_off"] = [0.0, sc_y * fk_amp, sc_z * fk_amp]
            targets[tag] = spec

        for tag in ("bl", "br"):
            h = rig.hind[tag]
            fe = f_eval[tag]
            dz = -fe["sw"] * (stride_len * 0.5)
            dy = fe["lf"] * lift_h + (0.0 if fe["planted"] else air_lift * 0.85 * min(1.0, fe["lf"] * 2.2))
            hock = _clamp(g["hock_base"] + fe["sw"] * g["hock_amp"] + fe["lf"] * 16.0, 6.0, 58.0)
            spec = {
                "pos": [h["rest_x"], h["rest_y"] + dy, h["rest_z"] + g["z_shift_b"] + dz],
                "hock": hock,
                "pole": [h["side"] * 0.12, 0.0, -1.0],
            }
            if fe["planted"]:
                st_u = fe["p"] / duty
                spec["toe"] = 16.0 * ease((st_u - 0.80) / 0.20) if st_u > 0.80 else 0.0
                if is_gallop:
                    hp_z = (-0.55 + 1.10 * st_u) * fk_amp
                    spec["root_off"] = [0.0, 0.0, hp_z]
            else:
                sw_u = (fe["p"] - duty) / (1.0 - duty)
                spec["toe"] = 36.0 * math.sin(math.pi * sw_u) * (1.0 - 0.50 * sw_u)
                if is_gallop and fk_amp > 0.0:
                    vals = _eval_cos_knots(sw_u, HIND_FK_KNOTS)
                    r1, r2, r3, rp, hp_y, hp_z = vals
                    b_in  = ease(_clamp(sw_u / 0.20, 0.0, 1.0))
                    b_out = ease(_clamp((1.0 - sw_u) / 0.16, 0.0, 1.0))
                    spec["fk"] = ([r1, 0.0, 0.0], [r2, 0.0, 0.0], [r3, 0.0, 0.0], [rp, 0.0, 0.0])
                    spec["fk_blend"] = fk_amp * min(b_in, b_out)
                    spec["root_off"] = [0.0, hp_y * fk_amp, hp_z * fk_amp]
            targets[tag] = spec

        rig.solve_legs(pose, targets)
        # Semi-retractable cleat-claws: resting cleats in walk, extending & flaring bigger for dirt traction in stalk/trot/canter/sprint!
        claw_base = {"stalk": 0.30, "walk": 0.0, "trot": 0.35, "canter": 0.62, "sprint": 0.80}[name]
        claw_dig  = {"stalk": 0.10, "walk": 0.0, "trot": 0.12, "canter": 0.22, "sprint": 0.20}[name]
        rig.set_claws(
            pose,
            fl=claw_base + (claw_dig if f_eval["fl"]["planted"] else 0.0),
            fr=claw_base + (claw_dig if f_eval["fr"]["planted"] else 0.0),
            bl=claw_base + (claw_dig if f_eval["bl"]["planted"] else 0.0),
            br=claw_base + (claw_dig if f_eval["br"]["planted"] else 0.0),
        )
        return pose

    return _bake_clip(rig, name, L, steps, frame, loop=True, tail_lag=0.065 if is_gallop else 0.085)


# ==============================================================================
# ACCELERATION LAUNCH & HARD BRAKE ONE-SHOTS (No 1 -> 100 Teleport!)
# ==============================================================================
def _build_sprint_launch(rig):
    """Explosive 0 -> Sprint acceleration launch (0.65 s): coiled crouch -> massive hind drive -> into gallop!"""
    L, steps = 0.65, 20
    v_top = gait_speed_px_s("sprint")
    path = lambda t: travel(t, v_top * 0.52, 0.16, 0.50, 0.65, 0.65)
    dz_end = -path(L)

    def frame(t):
        u = t / L
        dz_world = -path(t)
        crouch = pulse(t, 0.0, 0.14, 0.06, 0.18)
        drive  = ease(_clamp((u - 0.24) / 0.42, 0.0, 1.0))
        air    = pulse(t, 0.34, 0.14, 0.12, 0.16)

        by = -3.2 * crouch + 1.2 * air - 1.6 * (1.0 - air) * drive
        chest_p = 10.0 * crouch - 10.0 * air
        hips_p  = -14.0 * crouch + 14.0 * air
        waist_p = 5.0 * crouch - 5.0 * air

        pose = {
            "root": {"position": [0.0, 0.0, dz_world], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, by, 0.0], "rotation": [6.0 * crouch - 8.0 * air, 0.0, 0.0]},
            "waist": {"rotation": [waist_p, 0.0, 0.0]},
            "chest": {"rotation": [chest_p, 0.0, 0.0]},
            "hips":  {"rotation": [hips_p, 0.0, 0.0]},
            "neck_base":  {"rotation": [20.0 * crouch + 16.0 * drive, 0.0, 0.0]},
            "neck_upper": {"rotation": [12.0 * crouch + 8.0 * drive, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-2.0)
        rig.apply_tail(pose, 20.0 + 26.0 * drive, [0.0] * 6, [-4.0 * air] * 6)
        rig.set_face(pose, brow_drop=0.07, brow_tilt=5.0, ear_back=16.0 * drive, ear_out=8.0, jaw=5.0 * air)

        targets = {}
        for tag, lead in (("fl", 0.0), ("fr", 0.05)):
            f = rig.fore[tag]
            free = ease(_clamp((u - (0.18 + lead)) / 0.14, 0.0, 1.0))
            landed = u > 0.78
            fz = f["rest_z"] + on_path(free, landed, dz_world, dz_end) - 4.2 * free
            fy = f["rest_y"] + (4.2 + max(0.0, by)) * free
            ext_fk = pulse(u, 0.24 + lead, 0.18, 0.20, 0.18)
            targets[tag] = {
                "pos": [f["rest_x"], fy, fz], "toe": 22.0 * free,
                "fk": ([-78.0, 0.0, 0.0], [12.0, 0.0, 0.0], [22.0, 0.0, 0.0]),
                "fk_blend": 0.92 * ext_fk,
                "root_off": [0.0, 0.0, -1.0 * ext_fk],
            }

        for tag, lead in (("bl", 0.0), ("br", 0.04)):
            h = rig.hind[tag]
            free = ease(_clamp((u - (0.34 + lead)) / 0.14, 0.0, 1.0))
            landed = u > 0.88
            bz = h["rest_z"] + on_path(free, landed, dz_world, dz_end) + 2.8 * free
            by_f = h["rest_y"] + (3.6 + max(0.0, by)) * free
            kick_fk = pulse(u, 0.40 + lead, 0.14, 0.22, 0.14)
            targets[tag] = {
                "pos": [h["rest_x"], by_f, bz], "hock": 38.0 * crouch + 14.0 * (1.0 - crouch), "toe": 18.0 * free,
                "fk": ([62.0, 0.0, 0.0], [-48.0, 0.0, 0.0], [36.0, 0.0, 0.0], [18.0, 0.0, 0.0]),
                "fk_blend": 0.90 * kick_fk,
                "root_off": [0.0, 0.0, 0.75 * kick_fk],
            }

        rig.solve_legs(pose, targets)
        c_ext = 0.35 + 0.65 * max(crouch, drive)
        rig.set_claws(pose, fl=c_ext, fr=c_ext, bl=c_ext, br=c_ext)
        pose["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
        return pose

    made = _bake_clip(rig, "sprint_launch", L, steps, frame, loop=False, tail_lag=0.06)
    made["timeline"] = {"0.0": path_note(L, path)}
    return made


def _build_sprint_brake(rig):
    """Athletic dust-kicking deceleration brake (0.60 s): forepaws brace, haunches drop, tail whips up as rudder!"""
    L, steps = 0.60, 18
    v_in = gait_speed_px_s("sprint") * 0.65
    path = lambda t: travel(t, v_in, 0.0, 0.0, 0.10, 0.54)
    dz_end = -path(L)

    def frame(t):
        u = t / L
        dz_world = -path(t)
        brace = pulse(t, 0.02, 0.14, 0.22, 0.22)
        by = -2.6 * brace
        pose = {
            "root": {"position": [0.0, 0.0, dz_world], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, by, 0.0], "rotation": [-10.0 * brace, 0.0, 0.0]},
            "waist": {"rotation": [8.0 * brace, 0.0, 0.0]},
            "chest": {"rotation": [-12.0 * brace, 0.0, 0.0]},
            "hips":  {"rotation": [14.0 * brace, 0.0, 0.0]},
            "neck_base":  {"rotation": [-8.0 * brace, 0.0, 0.0]},
            "neck_upper": {"rotation": [6.0 * brace, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=2.0 * brace)
        # Rudder tail whips high upward for dynamic air-brake balance!
        rig.apply_tail(pose, 24.0 + 42.0 * brace, [math.sin(u * math.pi) * 8.0] * 6, [4.0 * brace] * 6)
        rig.set_face(pose, brow_drop=0.05 * brace, ear_back=10.0 * brace, ear_out=8.0 * brace, jaw=6.0 * brace)

        targets = {}
        for tag, off in (("fl", -0.6), ("fr", 0.5)):
            f = rig.fore[tag]
            targets[tag] = {"pos": [f["rest_x"], f["rest_y"], f["rest_z"] + dz_world - 2.6 * brace + off * brace], "toe": -8.0 * brace}
        for tag, off in (("bl", 0.5), ("br", -0.5)):
            h = rig.hind[tag]
            targets[tag] = {"pos": [h["rest_x"], h["rest_y"], h["rest_z"] + dz_world - 1.8 * brace + off * brace],
                            "hock": 14.0 + 36.0 * brace, "toe": 0.0}
        rig.solve_legs(pose, targets)
        rig.set_claws(pose, fl=brace, fr=brace, bl=brace * 0.9, br=brace * 0.9)
        pose["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
        return pose

    made = _bake_clip(rig, "sprint_brake", L, steps, frame, loop=False, tail_lag=0.07)
    made["timeline"] = {"0.0": path_note(L, path)}
    return made


# ==============================================================================
# LIVING IDLE, PREDATOR ACTIONS, POSTURES & LIFE BEHAVIORS
# ==============================================================================
def _build_idle(rig):
    """Alert sunlit Golden Grass Plains standing idle (3.2 s loop): breathing, ear flicks, glance & blink!"""
    L, steps = 3.20, 32

    def frame(t):
        ph = (t / L) % 1.0
        tau = 2.0 * math.pi * ph
        breath = math.sin(tau * 2.0)
        scan = math.sin(tau) * 8.5 * pulse(t, 0.35, 0.55, 0.70, 0.65)
        blink = pulse(t, 1.45, 0.07, 0.03, 0.09)
        ear_tw = pulse(t, 2.25, 0.08, 0.04, 0.14) * 14.0

        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -0.25 + 0.16 * breath, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "waist": {"rotation": [0.6 * breath, 0.0, 0.0]},
            "chest": {"rotation": [-0.8 * breath, scan * 0.12, 0.0]},
            "hips":  {"rotation": [0.5 * breath, 0.0, 0.0]},
            "neck_base":  {"rotation": [-0.8 * breath, scan * 0.38, 0.0]},
            "neck_upper": {"rotation": [0.4 * breath, scan * 0.32, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-1.5 * breath, target_yaw=scan, target_roll=scan * 0.15)
        rig.set_face(pose, blink=blink, look_x=scan * 0.015, ear_asym=ear_tw, ear_out=2.0)

        # Gentle lazy rudder tail tip sweep
        t_yaw = [math.sin(tau - i * 0.45) * (1.8 + 1.6 * i) for i in range(6)]
        t_pitch = [math.cos(tau * 2.0 - i * 0.4) * (1.0 + 0.6 * i) for i in range(6)]
        rig.apply_tail(pose, 8.0, t_yaw, t_pitch)

        targets = {
            "fl": {"pos": [rig.fore["fl"]["rest_x"], rig.fore["fl"]["rest_y"], rig.fore["fl"]["rest_z"]]},
            "fr": {"pos": [rig.fore["fr"]["rest_x"], rig.fore["fr"]["rest_y"], rig.fore["fr"]["rest_z"]]},
            "bl": {"pos": [rig.hind["bl"]["rest_x"], rig.hind["bl"]["rest_y"], rig.hind["bl"]["rest_z"]], "hock": rig.hind["bl"]["rest_hock"]},
            "br": {"pos": [rig.hind["br"]["rest_x"], rig.hind["br"]["rest_y"], rig.hind["br"]["rest_z"]], "hock": rig.hind["br"]["rest_hock"]},
        }
        rig.solve_legs(pose, targets)
        return pose

    return _bake_clip(rig, "idle", L, steps, frame, loop=True, tail_lag=0.10)


def _build_pounce(rig):
    """Explosive predator ambush pounce (1.05 s, with path root travel): deep coil -> airborne strike -> crisp landing!"""
    L, steps = 1.05, 24
    path = lambda t: travel(t, 28.0, 0.26, 0.42, 0.64, 0.78)
    dz_end = -path(L)

    def frame(t):
        dz_w = -path(t)
        coil = pulse(t, 0.0, 0.18, 0.08, 0.14)
        leap = pulse(t, 0.24, 0.16, 0.18, 0.20)
        land = pulse(t, 0.68, 0.10, 0.08, 0.18)

        by = -3.2 * coil + 4.8 * leap - 2.4 * land
        pose = {
            "root": {"position": [0.0, 0.0, dz_w], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, by, 0.0], "rotation": [7.0 * coil - 10.0 * leap + 4.0 * land, 0.0, 0.0]},
            "waist": {"rotation": [7.0 * coil - 8.0 * leap + 4.0 * land, 0.0, 0.0]},
            "chest": {"rotation": [6.0 * coil - 9.0 * leap - 5.0 * land, 0.0, 0.0]},
            "hips":  {"rotation": [-10.0 * coil + 12.0 * leap - 4.0 * land, 0.0, 0.0]},
            "neck_base":  {"rotation": [22.0 * coil + 10.0 * leap + 14.0 * land, 0.0, 0.0]},
            "neck_upper": {"rotation": [12.0 * coil + 6.0 * leap + 8.0 * land, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-3.0 * coil + 6.0 * land)
        rig.apply_tail(pose, 16.0 + 36.0 * leap, [0.0] * 6, [-5.0 * leap] * 6)
        rig.set_face(pose, brow_drop=0.08, brow_tilt=6.0, ear_back=18.0 * (coil + leap), ear_out=10.0, jaw=44.0 * leap + 18.0 * land)

        targets = {}
        landed = t > 0.54
        for tag in ("fl", "fr"):
            f = rig.fore[tag]
            fz = f["rest_z"] + on_path(leap, landed, dz_w, dz_end) - 2.8 * leap
            fy = f["rest_y"] + max(0.0, by) + 2.4 * leap
            targets[tag] = {"pos": [f["rest_x"], fy, fz], "toe": 28.0 * leap}
        for tag in ("bl", "br"):
            h = rig.hind[tag]
            bz = h["rest_z"] + on_path(leap, landed, dz_w, dz_end) + 2.8 * leap
            by_f = h["rest_y"] + max(0.0, by) + 2.0 * leap
            targets[tag] = {"pos": [h["rest_x"], by_f, bz], "hock": 42.0 * coil + 14.0 * leap + 28.0 * land, "toe": 22.0 * leap}

        rig.solve_legs(pose, targets)
        c_p = _clamp(0.45 * coil + 1.0 * leap + 0.55 * land, 0.0, 1.0)
        rig.set_claws(pose, fl=c_p, fr=c_p, bl=c_p * 0.85, br=c_p * 0.85)
        pose["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
        return pose

    made = _bake_clip(rig, "pounce", L, steps, frame, loop=False, tail_lag=0.065)
    made["timeline"] = {"0.0": path_note(L, path)}
    return made


def _build_bite(rig):
    """Crisp predatory neck-bite lunge (0.55 s): wide jaw snap, canines exposed, ears pinned back!"""
    L, steps = 0.55, 16

    def frame(t):
        wind = pulse(t, 0.0, 0.12, 0.04, 0.10)
        snap = pulse(t, 0.16, 0.10, 0.08, 0.18)
        jaw_open = 46.0 * pulse(t, 0.08, 0.12, 0.10, 0.14)

        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -1.2 * wind - 1.4 * snap, 0.8 * wind - 1.6 * snap], "rotation": [4.0 * snap, 0.0, 0.0]},
            "waist": {"rotation": [4.0 * wind - 4.0 * snap, 0.0, 0.0]},
            "chest": {"rotation": [-5.0 * wind + 8.0 * snap, 0.0, 0.0]},
            "hips":  {"rotation": [-3.0 * wind, 0.0, 0.0]},
            "neck_base":  {"rotation": [-12.0 * wind + 26.0 * snap, 0.0, 0.0]},
            "neck_upper": {"rotation": [-6.0 * wind + 14.0 * snap, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-10.0 * wind + 6.0 * snap)
        rig.set_face(pose, brow_drop=0.08, brow_tilt=7.0, ear_back=22.0 * (wind + snap), ear_out=12.0, jaw=jaw_open, tongue=4.0 * snap)
        rig.apply_tail(pose, 16.0 + 14.0 * snap, [math.sin(t * 14.0) * 6.0] * 6, [0.0] * 6)

        targets = {
            "fl": {"pos": [rig.fore["fl"]["rest_x"], rig.fore["fl"]["rest_y"], rig.fore["fl"]["rest_z"]]},
            "fr": {"pos": [rig.fore["fr"]["rest_x"], rig.fore["fr"]["rest_y"], rig.fore["fr"]["rest_z"]]},
            "bl": {"pos": [rig.hind["bl"]["rest_x"], rig.hind["bl"]["rest_y"], rig.hind["bl"]["rest_z"]], "hock": 18.0 + 12.0 * wind},
            "br": {"pos": [rig.hind["br"]["rest_x"], rig.hind["br"]["rest_y"], rig.hind["br"]["rest_z"]], "hock": 18.0 + 12.0 * wind},
        }
        rig.solve_legs(pose, targets)
        c_b = 0.85 * max(wind, snap)
        rig.set_claws(pose, fl=c_b, fr=c_b, bl=0.45 * c_b, br=0.45 * c_b)
        return pose

    return _bake_clip(rig, "bite", L, steps, frame, loop=False, tail_lag=0.06)


def _sit_pose(rig, amt, t=0.0, loop_scan=False):
    """Shared Termite-Mound Lookout Sit evaluator (amt = 0 standing -> 1 full upright lookout sit, 0 ground bury!)."""
    a = ease(_clamp(amt, 0.0, 1.0))
    scan = math.sin(2.0 * math.pi * (t / 3.0)) * 16.0 * a if loop_scan else 0.0
    breath = math.sin(2.0 * math.pi * (t / 1.5)) * 0.5 * a if loop_scan else 0.0
    blink = pulse(t, 1.6, 0.07, 0.03, 0.09) if loop_scan else 0.0

    pose = {
        "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "body": {"position": [0.0, -4.35 * a + 0.10 * breath, 2.00 * a], "rotation": [-16.0 * a, 0.0, 0.0]},
        "waist": {"rotation": [-7.0 * a, scan * 0.08, 0.0]},
        "chest": {"rotation": [-9.0 * a - breath, scan * 0.18, 0.0]},
        "hips":  {"rotation": [-6.0 * a, 0.0, 0.0]},
        "neck_base":  {"rotation": [18.0 * a, scan * 0.35, 0.0]},
        "neck_upper": {"rotation": [12.0 * a, scan * 0.30, 0.0]},
    }
    rig.set_gyro_head(pose, target_pitch=-2.0 * a, target_yaw=scan, target_roll=scan * 0.12)
    rig.set_face(pose, blink=blink, look_x=scan * 0.01, ear_out=3.0 * a)

    # Heavy rudder tail lifts cleanly over Y=0 and sweeps gracefully around the side!
    t_yaw = [(11.0 + 3.5 * i) * a + (math.sin(t * 2.1 - i * 0.4) * 2.2 * a if loop_scan else 0.0) for i in range(6)]
    t_pitch = [(22.0, 16.0, 10.0, 6.0, 2.0, 0.0)[i] * a for i in range(6)]
    rig.apply_tail(pose, 12.0 + 62.0 * a, t_yaw, t_pitch)

    targets = {
        "fl": {"pos": [rig.fore["fl"]["rest_x"], rig.fore["fl"]["rest_y"], rig.fore["fl"]["rest_z"] + 2.2 * a]},
        "fr": {"pos": [rig.fore["fr"]["rest_x"], rig.fore["fr"]["rest_y"], rig.fore["fr"]["rest_z"] + 2.2 * a]},
        "bl": {
            "pos": [rig.hind["bl"]["rest_x"] + 0.45 * a, rig.hind["bl"]["rest_y"], rig.hind["bl"]["rest_z"] - 0.9 * a],
            "hock": rig.hind["bl"]["rest_hock"] + 56.0 * a,
        },
        "br": {
            "pos": [rig.hind["br"]["rest_x"] - 0.45 * a, rig.hind["br"]["rest_y"], rig.hind["br"]["rest_z"] - 0.9 * a],
            "hock": rig.hind["br"]["rest_hock"] + 56.0 * a,
        },
    }
    rig.solve_legs(pose, targets)
    return pose


def _rest_pose(rig, amt, t=0.0, loop_breath=False):
    """Shared Golden-Plains Sphinx Rest evaluator (100% pure IK — zero floor bury, zero 360-deg joint flips!)."""
    a = ease(_clamp(amt, 0.0, 1.0))
    breath = math.sin(2.0 * math.pi * (t / 3.2)) * a if loop_breath else 0.0
    blink = pulse(t, 1.8, 0.14, 0.25, 0.16) if loop_breath else 0.0

    pose = {
        "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "body": {"position": [0.0, -7.25 * a + 0.14 * breath, 0.40 * a], "rotation": [0.0, 0.0, 0.0]},
        "waist": {"rotation": [1.5 * a + 0.8 * breath, 0.0, 0.0]},
        "chest": {"rotation": [-1.5 * a - 1.0 * breath, 0.0, 0.0]},
        "hips":  {"rotation": [-2.0 * a, 0.0, 0.0]},
        "neck_base":  {"rotation": [8.0 * a, 4.0 * a, 0.0]},
        "neck_upper": {"rotation": [4.0 * a, 4.0 * a, 0.0]},
    }
    rig.set_gyro_head(pose, target_pitch=4.0 * a, target_yaw=8.0 * a)
    rig.set_face(pose, blink=max(blink, 0.25 * a), ear_out=6.0 * a)

    t_yaw = [(14.0 + 4.2 * i) * a for i in range(6)]
    t_pitch = [(22.0, 14.0, 8.0, 4.0, 2.0, 0.0)[i] * a for i in range(6)]
    rig.apply_tail(pose, 12.0 + 54.0 * a, t_yaw, t_pitch)

    # Pure IK Sphinx rest: front paws reach cleanly forward flat on Y=0, hind paws tuck smoothly beside hips at Y=0!
    targets = {
        "fl": {"pos": [rig.fore["fl"]["rest_x"] + 0.30 * a, rig.fore["fl"]["rest_y"], rig.fore["fl"]["rest_z"] - 4.8 * a], "toe": 0.0},
        "fr": {"pos": [rig.fore["fr"]["rest_x"] - 0.30 * a, rig.fore["fr"]["rest_y"], rig.fore["fr"]["rest_z"] - 4.8 * a], "toe": 0.0},
        "bl": {"pos": [rig.hind["bl"]["rest_x"] + 0.65 * a, rig.hind["bl"]["rest_y"], rig.hind["bl"]["rest_z"] - 2.6 * a], "hock": 14.0 + 54.0 * a, "toe": 0.0},
        "br": {"pos": [rig.hind["br"]["rest_x"] - 0.65 * a, rig.hind["br"]["rest_y"], rig.hind["br"]["rest_z"] - 2.6 * a], "hock": 14.0 + 54.0 * a, "toe": 0.0},
    }
    rig.solve_legs(pose, targets)
    return pose


def _build_drink(rig):
    """Graceful savanna watering-hole drink (2.40 s loop): smooth bow down -> 3 lapping sips -> smooth rise (0 switch pop!)."""
    L, steps = 2.40, 28

    def frame(t):
        dip = pulse(t, 0.04, 0.42, 1.44, 0.46)
        lap = (0.5 + 0.5 * math.sin(2.0 * math.pi * (t / 0.42))) * pulse(t, 0.45, 0.12, 1.25, 0.14)
        tau = 2.0 * math.pi * (t / L)

        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -3.10 * dip, 0.0], "rotation": [11.0 * dip, 0.0, 0.0]},
            "waist": {"rotation": [4.0 * dip, 0.0, 0.0]},
            "chest": {"rotation": [7.0 * dip, 0.0, 0.0]},
            "hips":  {"rotation": [-11.0 * dip, 0.0, 0.0]},
            "neck_base":  {"rotation": [40.0 * dip + 2.5 * lap, 0.0, 0.0]},
            "neck_upper": {"rotation": [24.0 * dip + 2.5 * lap, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=44.0 * dip + 4.0 * lap)
        rig.set_face(pose, ear_back=6.0 * dip, ear_out=8.0 * dip, jaw=10.0 * dip + 12.0 * lap, tongue=18.0 * lap)
        rig.apply_tail(pose, 10.0 + 4.0 * dip, [math.sin(tau - i * 0.4) * 3.0 for i in range(6)], [0.0] * 6)

        targets = {
            "fl": {"pos": [rig.fore["fl"]["rest_x"] + 0.55 * dip, rig.fore["fl"]["rest_y"], rig.fore["fl"]["rest_z"] - 0.7 * dip]},
            "fr": {"pos": [rig.fore["fr"]["rest_x"] - 0.55 * dip, rig.fore["fr"]["rest_y"], rig.fore["fr"]["rest_z"] - 0.7 * dip]},
            "bl": {"pos": [rig.hind["bl"]["rest_x"], rig.hind["bl"]["rest_y"], rig.hind["bl"]["rest_z"]], "hock": 14.0 + 8.0 * dip},
            "br": {"pos": [rig.hind["br"]["rest_x"], rig.hind["br"]["rest_y"], rig.hind["br"]["rest_z"]], "hock": 14.0 + 8.0 * dip},
        }
        rig.solve_legs(pose, targets)
        return pose

    return _bake_clip(rig, "drink", L, steps, frame, loop=False, tail_lag=0.09)


def _build_death(rig):
    """Clean side collapse (1.00 s hold_on_last_frame) resting flush on Y=0 with zero floor bury."""
    L, steps = 1.00, 20

    def frame(t):
        a = ease(_clamp(t / L, 0.0, 1.0))
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -7.2 * a, 0.0], "rotation": [0.0, 0.0, 86.0 * a]},
            "waist": {"rotation": [5.0 * a, -6.0 * a, 0.0]},
            "chest": {"rotation": [4.0 * a, -5.0 * a, 0.0]},
            "hips":  {"rotation": [-5.0 * a, 5.0 * a, 0.0]},
            "neck_base":  {"rotation": [10.0 * a, -8.0 * a, 0.0]},
            "neck_upper": {"rotation": [8.0 * a, -6.0 * a, 0.0]},
            "head": {"rotation": [8.0 * a, -6.0 * a, 0.0]},
        }
        rig.set_face(pose, blink=a, ear_back=18.0 * a, ear_out=22.0 * a, jaw=14.0 * a, tongue=8.0 * a)
        rig.apply_tail(pose, 18.0 * a, [-8.0 * a] * 6, [0.0] * 6)
        targets = {
            "fl": {"fk": ([22.0 * a, 0.0, -14.0 * a], [18.0 * a, 0.0, 0.0], [16.0 * a, 0.0, 0.0]), "fk_blend": 1.0},
            "fr": {"fk": ([38.0 * a, 0.0,  10.0 * a], [12.0 * a, 0.0, 0.0], [18.0 * a, 0.0, 0.0]), "fk_blend": 1.0},
            "bl": {"fk": ([-18.0 * a, 0.0, -12.0 * a], [-24.0 * a, 0.0, 0.0], [26.0 * a, 0.0, 0.0], [14.0 * a, 0.0, 0.0]), "fk_blend": 1.0},
            "br": {"fk": ([-32.0 * a, 0.0,  10.0 * a], [-18.0 * a, 0.0, 0.0], [22.0 * a, 0.0, 0.0], [14.0 * a, 0.0, 0.0]), "fk_blend": 1.0},
        }
        rig.solve_legs(pose, targets)
        return pose

    return _bake_clip(rig, "death", L, steps, frame, loop="hold", tail_lag=0.08)


# ==============================================================================
# BLOCK MOVES (Smooth 1-Block Step Up & Step Down — Zero Popping, Zero Hanging!)
# ==============================================================================
def _build_step_up(rig):
    """Graceful athletic 1-block (16 px) feline hop-step up (0.80 s): carries all 4 paws cleanly onto the upper block!"""
    L, steps = 0.80, 22
    step_z = -9.5
    step_h = 16.0
    travel_z = 22.0

    def path_y(t):
        return step_h * ease(_clamp((t - 0.14) / 0.44, 0.0, 1.0))

    def path_z(t):
        return -travel_z * ease(_clamp((t - 0.04) / 0.68, 0.0, 1.0))

    def frame(t):
        u = t / L
        ry = path_y(t)
        rz = path_z(t)
        arc_u = math.sin(math.pi * _clamp((u - 0.10) / 0.74, 0.0, 1.0))
        climb_pitch = -22.0 * arc_u

        pose = {
            "root": {"position": [0.0, ry, rz], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -1.8 * arc_u, 0.0], "rotation": [climb_pitch, 0.0, 0.0]},
            "waist": {"rotation": [7.0 * math.sin(2.0 * math.pi * u), 0.0, 0.0]},
            "chest": {"rotation": [-5.0 * arc_u, 0.0, 0.0]},
            "hips":  {"rotation": [5.0 * arc_u, 0.0, 0.0]},
            "neck_base":  {"rotation": [12.0 * arc_u, 0.0, 0.0]},
            "neck_upper": {"rotation": [8.0 * arc_u, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-3.0 * arc_u)
        rig.apply_tail(pose, 18.0 + 26.0 * arc_u, [0.0] * 6, [0.0] * 6)
        rig.set_face(pose, ear_back=8.0 * arc_u)

        targets = {}
        for tag, lead in (("fl", 0.0), ("fr", 0.04)):
            f = rig.fore[tag]
            a = math.sin(math.pi * _clamp((u - (0.04 + lead)) / 0.56, 0.0, 1.0))
            fy = f["rest_y"] + ry + 3.6 * a
            fz = f["rest_z"] + rz - 1.6 * a
            targets[tag] = {"pos": [f["rest_x"], fy, fz], "toe": 22.0 * a}
        for tag, lead in (("bl", 0.0), ("br", 0.04)):
            h = rig.hind[tag]
            a = math.sin(math.pi * _clamp((u - (0.20 + lead)) / 0.60, 0.0, 1.0))
            by_f = h["rest_y"] + ry + 3.4 * a
            bz = h["rest_z"] + rz + 1.4 * a
            targets[tag] = {"pos": [h["rest_x"], by_f, bz], "hock": 24.0 + 24.0 * a, "toe": 22.0 * a}

        rig.solve_legs(pose, targets)
        pose["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
        return pose

    made = _bake_clip(rig, "step_up_1000", L, steps, frame, loop=False, tail_lag=0.08)
    n = round(L * 20)
    p_str = "path root " + " ".join(f"{k / 20:.4f} {path_y(k / 20):.3f} {path_z(k / 20):.3f}" for k in range(n + 1))
    made["timeline"] = {"0.0": p_str, "0.001": f"step {step_z:.2f} {step_h:.1f}"}
    return made


def _build_step_down(rig):
    """Graceful feline 1-block (16 px) step-down drop (0.80 s): clears the upper block edge before descending!"""
    L, steps = 0.80, 22
    step_z = -9.5
    step_h = -16.0
    travel_z = 22.0

    def path_y(t):
        return step_h * ease(_clamp((t - 0.26) / 0.44, 0.0, 1.0))

    def path_z(t):
        return -travel_z * ease(_clamp((t - 0.04) / 0.68, 0.0, 1.0))

    def frame(t):
        u = t / L
        ry = path_y(t)
        rz = path_z(t)
        arc_u = math.sin(math.pi * _clamp((u - 0.14) / 0.72, 0.0, 1.0))
        drop_pitch = 20.0 * arc_u

        pose = {
            "root": {"position": [0.0, ry, rz], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -1.6 * arc_u, 0.0], "rotation": [drop_pitch, 0.0, 0.0]},
            "waist": {"rotation": [-5.0 * arc_u, 0.0, 0.0]},
            "chest": {"rotation": [5.0 * arc_u, 0.0, 0.0]},
            "hips":  {"rotation": [-6.0 * arc_u, 0.0, 0.0]},
            "neck_base":  {"rotation": [-12.0 * arc_u, 0.0, 0.0]},
            "neck_upper": {"rotation": [-6.0 * arc_u, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=4.0 * arc_u)
        rig.apply_tail(pose, 28.0 + 24.0 * arc_u, [0.0] * 6, [0.0] * 6)
        rig.set_face(pose, ear_back=6.0 * arc_u)

        targets = {}
        for tag, lead in (("fl", 0.0), ("fr", 0.04)):
            f = rig.fore[tag]
            a = math.sin(math.pi * _clamp((u - (0.04 + lead)) / 0.56, 0.0, 1.0))
            fy = f["rest_y"] + ry + 2.6 * a
            fz = f["rest_z"] + rz - 1.4 * a
            targets[tag] = {"pos": [f["rest_x"], fy, fz], "toe": 16.0 * a}
        for tag, lead in (("bl", 0.0), ("br", 0.04)):
            h = rig.hind[tag]
            a = math.sin(math.pi * _clamp((u - (0.22 + lead)) / 0.58, 0.0, 1.0))
            by_f = h["rest_y"] + ry + 2.6 * a
            bz = h["rest_z"] + rz + 1.4 * a
            targets[tag] = {"pos": [h["rest_x"], by_f, bz], "hock": 24.0 + 18.0 * a, "toe": 16.0 * a}

        rig.solve_legs(pose, targets)
        pose["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
        return pose

    made = _bake_clip(rig, "step_down_1000", L, steps, frame, loop=False, tail_lag=0.08)
    n = round(L * 20)
    p_str = "path root " + " ".join(f"{k / 20:.4f} {path_y(k / 20):.3f} {path_z(k / 20):.3f}" for k in range(n + 1))
    made["timeline"] = {"0.0": p_str, "0.001": f"step {step_z:.2f} {step_h:.1f}"}
    return made


# ==============================================================================
# MASTER BUILD & EXPORT (Game Drafts + Body Plan + Live 3D Animation Studio Bundle)
# ==============================================================================
def build_all_clips(raw_bones=None):
    if raw_bones is None:
        raw_bones = cheetah_models.build_bones(cheetah_models.LOCKED_VARIANT)
    rig = CheetahRig(raw_bones)
    clips = {
        "idle":          _build_idle(rig),
        "stalk":         _build_gait_clip(rig, "stalk"),
        "walk":          _build_gait_clip(rig, "walk"),
        "trot":          _build_gait_clip(rig, "trot"),
        "canter":        _build_gait_clip(rig, "canter"),
        "sprint":        _build_gait_clip(rig, "sprint"),
        "sprint_launch": _build_sprint_launch(rig),
        "sprint_brake":  _build_sprint_brake(rig),
        "pounce":        _build_pounce(rig),
        "bite":          _build_bite(rig),
        "sit_down":      _bake_clip(rig, "sit_down", 0.65, 16, lambda t: _sit_pose(rig, t / 0.65), loop=False),
        "sit":           _bake_clip(rig, "sit",      3.00, 28, lambda t: _sit_pose(rig, 1.0, t, loop_scan=True), loop=True),
        "sit_up":        _bake_clip(rig, "sit_up",   0.60, 16, lambda t: _sit_pose(rig, 1.0 - t / 0.60), loop=False),
        "rest_down":     _bake_clip(rig, "rest_down", 0.80, 18, lambda t: _rest_pose(rig, t / 0.80), loop=False),
        "rest":          _bake_clip(rig, "rest",     3.20, 26, lambda t: _rest_pose(rig, 1.0, t, loop_breath=True), loop=True),
        "rest_up":       _bake_clip(rig, "rest_up",  0.75, 18, lambda t: _rest_pose(rig, 1.0 - t / 0.75), loop=False),
        "drink":         _build_drink(rig),
        "death":         _build_death(rig),
        "step_up_1000":  _build_step_up(rig),
        "step_down_1000": _build_step_down(rig),
    }
    import cheetah_meal                                          # (it builds on this file's rig: brought in here, not at the top)
    import cheetah_lookout
    import cheetah_pant
    clips.update(cheetah_meal.clips(idle=_first_pose(clips["idle"])))
    clips.update(cheetah_pant.clips(rest=_first_pose(clips["rest"]), idle=_first_pose(clips["idle"])))
    clips.update(cheetah_lookout.clips(sit=_first_pose(clips["sit"])))
    return clips


def _first_pose(made):
    """A clip's first frame as a pose {bone: {channel: [x, y, z]}}."""
    return {b: {ch: list(ks[min(ks, key=float)]) for ch, ks in chs.items()} for b, chs in made["bones"].items()}


def build_body_plan(raw_bones):
    """Build drafts/savanna/body_plans/cheetah.json matching framework Gaits, Turns & clip_check.py."""
    walks = {k: round(gait_speed_px_s(k), 3) for k in ("stalk", "walk", "trot", "canter", "sprint")}
    return {
        "model": "cheetah",
        "about": "African Cheetah (Acinonyx jubatus) body plan: Option C Athletic Hero, 2.84 x 1.28 x 0.43 b at scale 1.0.",
        "family": "upright_four_legs",
        "root": "root",
        "forebody": "chest",
        "head": {
            "bone": "head",
            "jaws": ["jaw"],
            "sockets": {"carry": "carry"},
        },
        "chain": ["head", "neck_upper", "neck_base", "chest", "waist", "hips",
                  "tail_1", "tail_2", "tail_3", "tail_4", "tail_5", "tail_6"],
        "legs": {
            "l1": ["leg_fl_1", "leg_fl_2", "leg_fl_paw"],
            "r1": ["leg_fr_1", "leg_fr_2", "leg_fr_paw"],
            "l2": ["leg_bl_1", "leg_bl_2", "leg_bl_3", "leg_bl_paw"],
            "r2": ["leg_br_1", "leg_br_2", "leg_br_3", "leg_br_paw"],
        },
        "gaits": {
            "about": "5-gear accelerating cheetah gait ladder (walk -> trot -> canter -> sprint) + named stealth stalk; smooth phase-matched transitions!",
            "order": ["walk", "trot", "canter", "sprint"],
            "walk":   {"min": 0.4, "max": 1.8},
            "trot":   {"from": round(walks["walk"] * 1.45, 3), "min": 0.6, "max": 1.7},
            "canter": {"from": round(walks["trot"] * 1.45, 3), "min": 0.65, "max": 1.6},
            "sprint": {"from": round(walks["canter"] * 1.42, 3), "min": 0.70, "max": 1.8},
            "stalk":  {"min": 0.4, "max": 1.8},
        },
        "turns": {
            "from": 60,
            "bow": {
                "head": 5.5, "neck_upper": 4.2, "neck_base": 2.8, "chest": 2.0, "hips": -3.5,
                "tail_1": -10.0, "tail_2": -17.0, "tail_3": -24.0, "tail_4": -31.0, "tail_5": -38.0, "tail_6": -45.0,
            },
        },
        "bones": {b["name"]: b["name"] for b in cheetah_models.breathing(raw_bones)},
        "checks": {
            "px": 0.0625,
            "blend": 4,
            "feet_parts": ["paw", "claws"],
            "feet_free": [
                "stalk", "walk", "trot", "canter", "sprint",
                "sprint_launch", "sprint_brake", "pounce",
                "sit_down", "sit", "sit_up", "rest_down", "rest", "rest_up",
                "death", "step_up_1000", "step_down_1000",
                "eat_down", "eat", "eat_up", "pant", "pant_stand", "lookout",
            ],
            "tuck_ok": [
                "stalk", "trot", "canter", "sprint", "sprint_launch", "sprint_brake",
                "pounce", "sit_down", "sit", "sit_up", "rest_down", "rest", "rest_up",
                "drink", "death", "step_up_1000", "step_down_1000",
                "eat_down", "eat", "eat_up", "pant", "pant_stand", "lookout",
            ],
            "feet_up_ok": {
                "death": "*",
                "pounce": "*",
                "sprint_launch": "*",
                "rest*": "*",
                "eat*": "*",
                "pant": "*", "lookout": "*",
                "duet_hunt_*": "*",
            },
            "body_bones": ["chest", "ribs", "waist", "belly", "hips"],
            "jaw": {"bone": "jaw", "flag_below": -3.0},
            "walks": walks,
            "switches": [
                ["idle", "stalk"], ["stalk", "idle"],
                ["idle", "walk"],  ["walk", "idle"],
                ["stalk", "walk"], ["walk", "stalk"],
                ["walk", "trot"],  ["trot", "walk"],
                ["trot", "canter"], ["canter", "trot"],
                ["canter", "sprint"], ["sprint", "canter"],
                ["stalk", "sprint_launch"], ["sprint_launch", "sprint"],
                ["sprint", "sprint_brake"], ["sprint_brake", "idle"],
                ["stalk", "pounce"], ["pounce", "idle"],
                ["idle", "bite"], ["bite", "idle"],
                ["idle", "sit_down"], ["sit_down", "sit"], ["sit", "sit_up"], ["sit_up", "idle"],
                ["idle", "rest_down"], ["rest_down", "rest"], ["rest", "rest_up"], ["rest_up", "idle"],
                ["idle", "drink"], ["drink", "idle"],
                ["idle", "eat_down"], ["eat_down", "eat"], ["eat", "eat_up"], ["eat_up", "idle"],
                ["rest_down", "pant"], ["pant", "rest"], ["rest", "pant"], ["pant", "rest_up"],
                ["sprint_brake", "pant_stand"], ["pant_stand", "idle"], ["pant_stand", "rest_down"],
                ["sit_down", "lookout"], ["sit", "lookout"], ["lookout", "sit"], ["lookout", "sit_up"],
            ],
        },
        "postures": {
            "standing": {"hold": "idle"},
            "sitting":  {"hold": "sit", "down": "sit_down", "up": ["sit_up"], "clips": ["lookout"]},
            "lying":    {"hold": "rest", "down": "rest_down", "up": ["rest_up"], "clips": ["pant"]},
            "eating":   {"hold": "eat", "down": "eat_down", "up": ["eat_up"]},
        },
    }


def _carcass_clip(death_clip):
    """Build single-pose carcass loop matching death's exact final frame."""
    end_t = f"{float(death_clip['animation_length']):.4f}".rstrip("0").rstrip(".")
    bones_out = {}
    for bn, chs in death_clip.get("bones", {}).items():
        b_out = {}
        for ch, ks in chs.items():
            last_k = max(ks.keys(), key=float)
            b_out[ch] = list(ks[last_k])
        if b_out:
            bones_out[bn] = b_out
    return {
        "format_version": "1.8.0",
        "animations": {
            "carcass": {
                "loop": True,
                "animation_length": 0.05,
                "bones": bones_out,
            }
        },
    }


def export_all(draft=True):
    raw_bones = cheetah_models.build_bones(cheetah_models.LOCKED_VARIANT)
    clips = build_all_clips(raw_bones)
    plan = build_body_plan(raw_bones)

    # Write animations, carcass, body_plan AND block_moves cleanly
    bm = block_moves(
        clips, [1.0], lambda s: 16.0 / s,
        [
            {"name": "step_up",   "clip": lambda s: f"step_up_{round(s * 1000)}",   "ahead_px": 9.5,
             "starts_afloat": False, "ends_afloat": False, "goes_down": False, "end_level": 1},
            {"name": "step_down", "clip": lambda s: f"step_down_{round(s * 1000)}", "ahead_px": 9.5,
             "starts_afloat": False, "ends_afloat": False, "goes_down": True,  "end_level": -1},
        ],
        lead=4,
    )
    anim_data = animations(clips)
    carcass_data = _carcass_clip(clips["death"])
    write_assets({
        "animations/entity/cheetah.animation.json": anim_data,
        "animations/entity/cheetah_carcass.animation.json": carcass_data,
        "body_plans/cheetah.json": plan,
        "block_moves/cheetah.json": bm,
    }, mod="savanna", faces=True, draft=draft)

    # Summary print
    print("\n--- African Cheetah Stage 5 Clip Suite ---")
    for name, c in clips.items():
        spd = f"  v={gait_speed_px_s(name):6.2f} px/s ({gait_speed_px_s(name)/16:.2f} b/s)" if name in GAIT_SPECS else ""
        print(f"  {name:15s}  len={c['animation_length']:.2f}s  loop={str(c.get('loop', False)):18s}{spd}")

    # Export combined Stage 5 viewer JSON (Stage 3 UV-painted bundle + all 20 clips + gait speeds!)
    stage3_path = ROOT / "references" / "workshop" / "cheetah" / "stage3_paint.json"
    if not stage3_path.exists():
        cheetah_models.build_painted_assets(cheetah_models.LOCKED_VARIANT, write_draft=True)
    bundle = json.loads(stage3_path.read_text(encoding="utf-8"))
    bundle["animations"] = clips
    bundle["gait_speeds_px_s"] = {k: round(gait_speed_px_s(k), 3) for k in GAIT_SPECS}
    bundle["gait_order"] = ["stalk", "walk", "trot", "canter", "sprint"]
    out_path = ROOT / "references" / "workshop" / "cheetah" / "stage5_anims.json"
    out_path.write_text(json.dumps(bundle, separators=(",", ":")), encoding="utf-8")
    print(f"Wrote Stage 5 Animation Studio bundle -> {out_path} ({out_path.stat().st_size:,} bytes)")


if __name__ == "__main__":
    export_all(draft=("game" not in sys.argv[1:]))
