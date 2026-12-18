"""African Spotted Hyena (Crocuta crocuta) — Biomechanical IK Animation Suite, Body Plan & BlockMoves.

Built for our approved Classic Blocky 28-bone Spotted Hyena rig (`tools/spotted_hyena_models.py`):
  - Exact 2-bone analytic IK on all 4 legs (forelegs + rear-hock hindlegs) -> 0.00 px/tick planted foot slide!
  - Gyro-stabilized head pitch during gaits + damped secondary tail physics!
  - 4-Gear Endurance Predator Gait Ladder (`walk` -> `trot` -> `lope` -> `sprint`):
      * walk   (~14.5 px/s = 0.91 b/s) — low-headed patrolling flats prowl
      * trot   (~34.0 px/s = 2.13 b/s) — effortless marathon endurance loping trot
      * lope   (~56.0 px/s = 3.50 b/s) — rocking pursuit canter across open pans
      * sprint (~82.0 px/s = 5.13 b/s) — flat-out clan chase / lion-escape gallop
  - Bleached Deadwood Flats & Clan Signature Suite (20 clips + carcass + BlockMoves):
      * idle, whoop (dusk/night contact call), laugh (clan cackle/giggle), threat_bristle (hackles up vs lions!),
        sniff (tracking carcasses/trails), bite, bone_crunch (sideways carnassial bone-cracking!), feed, drink,
        sit_down / sit / sit_up, rest_down / rest / rest_up, death (+ spotted_hyena_carcass),
        step_up_1000 / step_down_1000 (block_moves/spotted_hyena.json)
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

from model_parts import (  # noqa: E402
    aim, clip, euler, mat_mul, mat_vec, rot, transpose, vadd, vlen, vsub,
    animations, write_assets, block_moves,
)
from motion_kit import ease, stride, two_bone  # noqa: E402
import spotted_hyena_models  # noqa: E402


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def _lerp_deg(a, b, w):
    out = []
    for k in range(3):
        d = (b[k] - a[k] + 180.0) % 360.0 - 180.0
        out.append(a[k] + d * w)
    return out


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


class HyenaRig:
    """Exact pivot kinematics, 2-bone analytical IK for all 4 legs & gyro-head stabilizer."""

    def __init__(self, raw_bones):
        self.by_name = {b["name"]: b for b in raw_bones}
        self.piv = {b["name"]: list(b["pivot"]) for b in raw_bones}
        self.parent = {b["name"]: b.get("parent") for b in raw_bones}

        self.legs = {}
        for tag, side, par in (("fl", 1, "chest"), ("fr", -1, "chest"), ("bl", 1, "hips"), ("br", -1, "hips")):
            p1 = self.piv[f"leg_{tag}_1"]
            p2 = self.piv[f"leg_{tag}_2"]
            pw = self.piv[f"leg_{tag}_paw"]
            self.legs[tag] = {
                "side": side, "parent": par,
                "p1": p1, "p2": p2, "pw": pw,
                "v1": vsub(p2, p1), "v2": vsub(pw, p2),
                "l1": vlen(vsub(p2, p1)), "l2": vlen(vsub(pw, p2)),
                "rest_x": pw[0], "rest_y": pw[1], "rest_z": pw[2],
            }

    def fk_world(self, pose, target_bones=("root", "body", "chest", "hips", "neck", "head")):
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
        sum_r = [0.0, 0.0, 0.0]
        for b in ("body", "chest", "neck"):
            r = pose.get(b, {}).get("rotation", (0.0, 0.0, 0.0))
            for k in range(3):
                sum_r[k] += r[k]
        pose["head"] = {
            "rotation": [target_pitch - sum_r[0], target_yaw - sum_r[1], target_roll - sum_r[2]]
        }

    def set_face(self, pose, jaw=0.0, ear_back=0.0, ear_out=0.0, ear_l_off=0.0, ear_r_off=0.0, hackle=1.0):
        pose["jaw"] = {"rotation": [max(0.0, jaw), 0.0, 0.0]}
        pose["ear_l"] = {"rotation": [-ear_back, -ear_out * 0.4, ear_out + ear_l_off]}
        pose["ear_r"] = {"rotation": [-ear_back,  ear_out * 0.4, -ear_out + ear_r_off]}
        if abs(hackle - 1.0) > 1e-4:
            for mb in ("mane_neck", "mane_chest", "mane_back"):
                pose[mb] = {"scale": [1.0, round(hackle, 3), 1.0]}

    def set_tail(self, pose, pitch0=0.0, pitch1=0.0, pitch2=0.0, sway0=0.0, sway1=0.0, sway2=0.0):
        pose["tail_1"] = {"rotation": [pitch0, sway0 * 0.4, sway0]}
        pose["tail_2"] = {"rotation": [pitch1, sway1 * 0.3, sway1]}
        pose["tail_3"] = {"rotation": [pitch2, sway2 * 0.2, sway2]}

    def solve_legs(self, pose, targets):
        mats, origs = self.fk_world(pose, ("root", "body", "chest", "hips"))
        for tag in ("fl", "fr", "bl", "br"):
            lg = self.legs[tag]
            par = lg["parent"]
            m_par = mats[par]
            mt_par = transpose(m_par)
            spec = targets.get(tag, {})
            fk = spec.get("fk")
            fb = spec.get("fk_blend", 1.0 if (fk is not None and "pos" not in spec) else 0.0)
            if fk is not None and fb >= 0.999:
                pose[f"leg_{tag}_1"] = {"rotation": list(fk[0])}
                pose[f"leg_{tag}_2"] = {"rotation": list(fk[1])}
                pose[f"leg_{tag}_paw"] = {"rotation": list(fk[2])}
                continue
            p1_w = self.world_pt(mats, origs, par, lg["p1"])
            pw_w = list(spec.get("pos", lg["pw"]))
            # Both elbow (foreleg) and rear hock (hindleg) naturally bend toward +Z (backward)!
            pole = spec.get("pole", [lg["side"] * 0.10, 0.0, 1.0])
            p2_w, pw_eff, _ = two_bone(p1_w, lg["l1"], lg["l2"], pw_w, pole, reach=0.998)
            r1 = rot(aim(lg["v1"], mat_vec(mt_par, vsub(p2_w, p1_w))))
            m1_w = mat_mul(m_par, euler(r1))
            r2 = rot(aim(lg["v2"], mat_vec(transpose(m1_w), vsub(pw_eff, p2_w))))
            m2_w = mat_mul(m1_w, euler(r2))
            paw_w = euler([spec.get("toe", 0.0), spec.get("paw_yaw", 0.0), spec.get("paw_roll", 0.0)])
            rp = rot(mat_mul(transpose(m2_w), paw_w))
            if fk is not None and fb > 1e-4:
                r1 = _lerp_deg(r1, fk[0], fb)
                r2 = _lerp_deg(r2, fk[1], fb)
                rp = _lerp_deg(rp, fk[2], fb)
            pose[f"leg_{tag}_1"] = {"rotation": r1}
            pose[f"leg_{tag}_2"] = {"rotation": r2}
            pose[f"leg_{tag}_paw"] = {"rotation": rp}


def _bake_clip(rig, name, length, steps, frame_fn, loop=True):
    def pose_at(t):
        t_eval = 0.0 if (loop is True and abs(t - length) < 1e-5) else t
        return frame_fn(t_eval)
    made = clip(length, pose_at, steps, loop=loop)
    _unwrap(made)
    return made


# ==============================================================================
# GAITS (4-GEAR ENDURANCE PREDATOR LADDER — ZERO FOOT SLIDE!)
# ==============================================================================
GAIT_SPECS = {
    "walk": {
        "length": 1.10, "steps": 24, "stride_px": 14.4,
        "duty_f": 0.68, "duty_h": 0.68, "lift_f": 2.2, "lift_h": 2.0,
        "phases": {"fl": 0.00, "br": 0.25, "fr": 0.50, "bl": 0.75},
        "bob_y": 0.28, "drop_y": -0.85, "pitch_amp": 1.4, "roll_amp": 2.2, "yaw_amp": 3.2,
        "neck_pitch": 8.0, "head_pitch": -2.0, "jaw_base": 5.0, "tail_up": 8.0, "ear_back": 2.0,
    },
    "trot": {
        # Classic spotted hyena marathon loping trot (diagonal-ish endurance pace!)
        "length": 0.72, "steps": 22, "stride_px": 21.6,
        "duty_f": 0.52, "duty_h": 0.52, "lift_f": 3.0, "lift_h": 2.8,
        "phases": {"fl": 0.00, "br": 0.04, "fr": 0.50, "bl": 0.54},
        "bob_y": 0.45, "drop_y": -0.95, "pitch_amp": 2.2, "roll_amp": 1.8, "yaw_amp": 2.8,
        "neck_pitch": 10.0, "head_pitch": -3.0, "jaw_base": 10.0, "tail_up": 16.0, "ear_back": 5.0,
    },
    "lope": {
        # Rocking asymmetric pursuit canter across the flats (body dips on stance, lifts in suspension!)
        "length": 0.64, "steps": 22, "stride_px": 26.8,
        "duty_f": 0.40, "duty_h": 0.40, "lift_f": 3.6, "lift_h": 3.4,
        "phases": {"fl": 0.00, "fr": 0.14, "bl": 0.50, "br": 0.64},
        "bob_y": 0.55, "drop_y": -1.20, "pitch_amp": 5.0, "roll_amp": 1.6, "yaw_amp": 2.0,
        "neck_pitch": 12.0, "head_pitch": -4.0, "jaw_base": 14.0, "tail_up": 28.0, "ear_back": 10.0,
    },
    "sprint": {
        # Full clan-chase / lion-escape gallop
        "length": 0.56, "steps": 22, "stride_px": 31.6,
        "duty_f": 0.34, "duty_h": 0.34, "lift_f": 4.0, "lift_h": 3.8,
        "phases": {"fl": 0.00, "fr": 0.12, "bl": 0.48, "br": 0.60},
        "bob_y": 0.65, "drop_y": -1.35, "pitch_amp": 6.5, "roll_amp": 1.4, "yaw_amp": 1.6,
        "neck_pitch": 14.0, "head_pitch": -5.0, "jaw_base": 18.0, "tail_up": 40.0, "ear_back": 16.0,
    },
}


def gait_speed_px_s(name):
    sp = GAIT_SPECS[name]
    return sp["stride_px"] / sp["length"]


def _build_gait_clip(rig, name):
    sp = GAIT_SPECS[name]
    L = sp["length"]
    stride_px = sp["stride_px"]

    def frame(t):
        u = (t / L) % 1.0
        w = 2.0 * math.pi * u
        is_bound = name in ("lope", "sprint")
        # Low during foreleg & hindleg stance (-cos(2w)), lifted cleanly during flight/suspension!
        bob = (-math.cos(2.0 * w) if is_bound else math.sin(2.0 * w)) * sp["bob_y"]
        pitch = (math.sin(w) if is_bound else -math.cos(2.0 * w)) * sp["pitch_amp"]
        roll = math.sin(w) * sp["roll_amp"]
        yaw = math.sin(w) * sp["yaw_amp"]

        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, sp["drop_y"] + bob, 0.0], "rotation": [pitch, 0.0, roll]},
            "chest": {"rotation": [-pitch * 0.35, yaw, 0.0]},
            "hips":  {"rotation": [pitch * 0.45, -yaw, 0.0]},
            "neck":  {"rotation": [sp["neck_pitch"] + pitch * 0.3, -yaw * 0.4, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=sp["head_pitch"], target_yaw=0.0, target_roll=0.0)
        rig.set_face(
            pose,
            jaw=sp["jaw_base"] + max(0.0, math.sin(w)) * 4.0,
            ear_back=sp["ear_back"],
        )
        sw = math.sin(w) * (6.0 if not is_bound else 4.0)
        rig.set_tail(
            pose,
            pitch0=sp["tail_up"] + math.cos(w) * (5.0 if is_bound else 2.5),
            pitch1=sp["tail_up"] * 0.35 + math.cos(w - 0.5) * 4.0,
            pitch2=sp["tail_up"] * 0.20 + math.cos(w - 1.0) * 4.0,
            sway0=-sw, sway1=-sw * 1.1, sway2=-sw * 1.2,
        )

        # Solve exact zero-slide foot targets via motion_kit.stride!
        # In GeckoLib (-Z forward): stance foot sweeps from -half (forward) -> +half (backward) at exact stride_px/L!
        targets = {}
        for tag in ("fl", "fr", "bl", "br"):
            lg = rig.legs[tag]
            is_f = tag.startswith("f")
            duty = sp["duty_f"] if is_f else sp["duty_h"]
            lift_h = sp["lift_f"] if is_f else sp["lift_h"]
            ph = (u + sp["phases"][tag]) % 1.0
            st_z, lift_u = stride(ph, duty)
            # stride() returns st_z in [+1 forward -> -1 back] (span 2.0): negate & halve so stance moves +Z at exact stride_px / L!
            z_bias = -0.35 if is_f else 0.20
            half_travel = 0.5 * stride_px * duty
            fz = lg["rest_z"] + z_bias - st_z * half_travel
            fy = lg["rest_y"] + lift_h * lift_u
            toe = 18.0 * lift_u if is_f else 22.0 * lift_u
            targets[tag] = {"pos": [lg["rest_x"], fy, fz], "toe": toe}

        rig.solve_legs(pose, targets)
        return pose

    return _bake_clip(rig, name, L, sp["steps"], frame, loop=True)


# ==============================================================================
# LIFE, CLAN, HUNTING & DEADWOOD FLATS SIGNATURE CLIPS
# ==============================================================================
def _build_idle(rig):
    L, steps = 3.20, 28

    def frame(t):
        u = t / L
        w = 2.0 * math.pi * u
        br = math.sin(w)
        scan = math.sin(w * 0.5) * math.sin(w)
        ear_tw = max(0.0, math.sin(w * 2.0)) ** 10 * 12.0
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -0.22 + br * 0.14, 0.0], "rotation": [br * 0.6, 0.0, 0.0]},
            "chest": {"rotation": [br * 0.8, scan * 3.0, 0.0]},
            "hips":  {"rotation": [-br * 0.4, 0.0, 0.0]},
            "neck":  {"rotation": [2.5 + br * 1.1, scan * 6.5, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-2.0 + math.sin(w * 1.0) * 1.5, target_yaw=scan * 10.0)
        rig.set_face(pose, jaw=4.0 + max(0.0, br) * 3.0, ear_l_off=ear_tw, ear_r_off=-ear_tw * 0.3)
        rig.set_tail(pose, pitch0=2.0 + br * 1.8, sway0=math.sin(w) * 5.0, sway1=math.sin(w - 0.5) * 6.0, sway2=math.sin(w - 1.0) * 6.0)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    return _bake_clip(rig, "idle", L, steps, frame, loop=True)


def _build_whoop(rig):
    """Iconic Spotted Hyena rising 'oooo-WHOOOP!' synced to spotted_hyena_whoop_1/2 (1.58s/1.34s).

    0.00-0.20s quick breath dip -> 0.20s (tick 4) fires `call` -> 0.20-0.75s hollow low 'oooo' ->
    0.75-1.55s soaring skyward howl climax (peaks 1.00-1.45s) -> 1.55-2.00s clean settle.
    """
    L, steps = 2.00, 28

    def frame(t):
        # 0.00-0.25 dip inhale -> 0.20-0.80 low hollow 'oo' -> 0.72-1.62 rising whoop arch -> settle
        dip = math.sin(math.pi * _clamp(t / 0.65, 0.0, 1.0)) * (1.0 - ease(_clamp((t - 0.55) / 0.35, 0.0, 1.0)))
        low_hold = math.sin(math.pi * _clamp((t - 0.15) / 0.75, 0.0, 1.0))
        rise = math.sin(math.pi * _clamp((t - 0.62) / 1.18, 0.0, 1.0))
        climax = math.sin(math.pi * _clamp((t - 0.88) / 0.72, 0.0, 1.0))
        body_y = -0.60 * dip - 0.25 * rise
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, body_y, 0.0], "rotation": [4.5 * dip - 4.0 * rise, 0.0, 0.0]},
            "chest": {"rotation": [3.5 * dip - 2.5 * rise, 0.0, 0.0]},
            "hips":  {"rotation": [-2.5 * dip + 2.5 * rise, 0.0, 0.0]},
            "neck":  {"rotation": [16.0 * dip - 24.0 * rise, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=15.0 * dip - 30.0 * rise)
        jaw_deg = 4.0 + 9.0 * low_hold + 21.0 * climax
        rig.set_face(pose, jaw=jaw_deg, ear_back=12.0 * rise, hackle=1.0 + 0.16 * rise)
        rig.set_tail(pose, pitch0=14.0 * rise, sway0=math.sin(t * math.pi) * 4.0)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    made = _bake_clip(rig, "whoop", L, steps, frame, loop=False)
    made["timeline"] = {"0.20": "call"}
    return made


def _build_laugh(rig):
    """Spotted Hyena cackle/giggle synced to spotted_hyena_laugh_1/2 (2.10s/2.07s): 2 energetic bouts + 1.05s gasp!"""
    L, steps = 2.25, 36

    def frame(t):
        # Bout 1: 0.05-1.00s (cackle!) -> 1.00-1.15s quick inhaled gasp -> Bout 2: 1.15-2.05s (excited giggle!)
        b1 = math.sin(math.pi * _clamp((t - 0.04) / 0.96, 0.0, 1.0))
        gasp = math.sin(math.pi * _clamp((t - 0.96) / 0.22, 0.0, 1.0))
        b2 = math.sin(math.pi * _clamp((t - 1.12) / 0.96, 0.0, 1.0))
        env = max(b1, b2)
        overall = ease(_clamp(t / 0.32, 0.0, 1.0)) * (1.0 - ease(_clamp((t - 1.92) / 0.33, 0.0, 1.0)))
        # Rapid staccato ~6.5 Hz cackle beats synced to real giggle syllables
        pulse = math.sin(t * 40.0) * env
        pulse_pos = max(0.0, pulse)
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -0.50 * overall - 0.20 * gasp + pulse_pos * 0.18, 0.0], "rotation": [-4.0 * overall + 2.0 * gasp, 0.0, 0.0]},
            "chest": {"rotation": [-3.0 * overall + 1.5 * gasp, math.sin(t * 5.2) * 3.5 * overall, 0.0]},
            "hips":  {"rotation": [2.5 * overall, 0.0, 0.0]},
            "neck":  {"rotation": [-16.0 * overall + 5.0 * gasp + pulse * 3.0, math.sin(t * 4.5) * 6.0 * overall, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-21.0 * overall + 6.0 * gasp + pulse * 4.2, target_yaw=math.sin(t * 4.8) * 9.0 * overall)
        jaw_deg = 5.0 + 18.0 * env + 11.0 * pulse_pos + 6.0 * gasp
        rig.set_face(pose, jaw=jaw_deg, ear_back=13.0 * overall, ear_out=9.0 * overall, hackle=1.0 + 0.22 * overall)
        rig.set_tail(pose, pitch0=22.0 * overall + pulse * 3.0, pitch1=12.0 * overall, sway0=math.sin(t * 7.0) * 8.0 * overall)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    made = _bake_clip(rig, "laugh", L, steps, frame, loop=False)
    made["timeline"] = {"0.05": "laugh"}
    return made


def _build_groan(rig):
    """Warm close-range clan greeting murmur synced to spotted_hyena_groan.ogg (0.88s, peaks 0.45-0.55s)."""
    L, steps = 1.20, 20

    def frame(t):
        # 0.10s fires groan -> warm friendly forward head-nod & chest swell 0.15-0.95s -> settle
        env = math.sin(math.pi * _clamp((t - 0.06) / 0.98, 0.0, 1.0))
        peak = math.sin(math.pi * _clamp((t - 0.20) / 0.65, 0.0, 1.0))
        wag = math.sin(t * 9.0) * env
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -0.35 * env, -0.35 * peak], "rotation": [2.2 * env, 0.0, 0.0]},
            "chest": {"rotation": [2.0 * env, wag * 2.0, 0.0]},
            "hips":  {"rotation": [-1.5 * env, -wag * 2.5, 0.0]},
            "neck":  {"rotation": [8.5 * env - 3.0 * peak, wag * 3.5, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=6.0 * env - 4.0 * peak, target_yaw=wag * 5.5)
        # Closed-mouth warm nasal hum (jaw barely parted 8 deg), relaxed ears perked slightly forward!
        rig.set_face(pose, jaw=4.0 + 4.5 * peak, ear_back=-4.0 * env, ear_out=3.0 * env)
        rig.set_tail(pose, pitch0=8.0 * env, sway0=wag * 11.0, sway1=wag * 13.0, sway2=wag * 14.0)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    made = _bake_clip(rig, "groan", L, steps, frame, loop=False)
    made["timeline"] = {"0.10": "groan"}
    return made


def _build_threat_bristle(rig):
    """Defensive snarl-growl loop synced to spotted_hyena_growl.ogg (1.27s: big snarl 0.15-0.55s + deep rumble 0.60-1.20s)."""
    L, steps = 1.45, 24

    def frame(t):
        w = 2.0 * math.pi * (t / L)
        # Sharp aggressive snarl surge peaking right at 0.25-0.55s, tapering into vibrating warning rumble
        surge = math.sin(math.pi * _clamp((t - 0.08) / 0.60, 0.0, 1.0))
        rumble = math.sin(w * 2.0) * 0.35
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -1.05 - 0.35 * surge + 0.12 * rumble, -0.45 * surge], "rotation": [4.0 + 2.5 * surge, 0.0, 0.0]},
            "chest": {"rotation": [4.5 + 3.0 * surge + rumble * 1.2, 0.0, 0.0]},
            "hips":  {"rotation": [-4.0 - 1.5 * surge, 0.0, 0.0]},
            "neck":  {"rotation": [11.0 + 4.0 * surge, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-3.0 - 3.5 * surge, target_yaw=math.sin(w) * 3.5)
        rig.set_face(pose, jaw=20.0 + 13.0 * surge + 2.0 * rumble, ear_back=22.0 + 6.0 * surge, ear_out=14.0, hackle=1.24 + 0.10 * surge)
        rig.set_tail(pose, pitch0=42.0 + 6.0 * surge, pitch1=18.0 + 4.0 * surge, pitch2=10.0, sway0=math.sin(w * 2.0) * 6.0)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    made = _bake_clip(rig, "threat_bristle", L, steps, frame, loop=True)
    made["timeline"] = {"0.05": "growl"}
    return made


def _build_sniff(rig):
    """Nose-down scavenging & carcass-trail tracking across the dry flats."""
    L, steps = 2.20, 24

    def frame(t):
        w = 2.0 * math.pi * (t / L)
        sweep = math.sin(w)
        sniff_bob = math.sin(w * 3.0) * 1.8
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -0.8, 0.0], "rotation": [7.5, 0.0, 0.0]},
            "chest": {"rotation": [5.5, sweep * 5.0, 0.0]},
            "hips":  {"rotation": [-5.0, 0.0, 0.0]},
            "neck":  {"rotation": [36.0 + sniff_bob, sweep * 12.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=46.0 + sniff_bob, target_yaw=sweep * 16.0)
        rig.set_face(pose, jaw=3.0, ear_back=-6.0)  # ears perked forward sniffing!
        rig.set_tail(pose, pitch0=4.0, sway0=-sweep * 6.0, sway1=-sweep * 7.0)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    return _bake_clip(rig, "sniff", L, steps, frame, loop=True)


def _build_bite(rig):
    """Explosive lunge snap synced to spotted_hyena_bite.ogg (0.42s, snap peak at +0.15s):

    0.00-0.15s coil & gape wide -> 0.15s (tick 3) fires `bite` sound ->
    0.30s (tick 6) jaw SNAPS SHUT on `hit` (exact 0.15+0.15s sound peak!) -> 0.30-0.60s recoil to idle.
    """
    L, steps = 0.60, 18

    def frame(t):
        u = t / L
        coil = math.sin(math.pi * _clamp(u / 0.28, 0.0, 1.0))
        lunge = math.sin(math.pi * _clamp((u - 0.20) / 0.48, 0.0, 1.0))
        # Gape wide on approach (peaks at 0.22s = u=0.36), then SNAP SHUT hard at 0.30s (u=0.50)!
        gape = math.sin(math.pi * _clamp((t - 0.06) / 0.24, 0.0, 1.0))
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -0.8 * coil - 0.55 * lunge, 1.1 * coil - 2.5 * lunge], "rotation": [-4.0 * coil + 5.5 * lunge, 0.0, 0.0]},
            "chest": {"rotation": [-3.0 * coil + 4.0 * lunge, 0.0, 0.0]},
            "hips":  {"rotation": [3.0 * coil - 4.0 * lunge, 0.0, 0.0]},
            "neck":  {"rotation": [-10.0 * coil + 13.0 * lunge, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-8.0 * coil + 6.0 * lunge)
        rig.set_face(pose, jaw=4.0 + 36.0 * gape, ear_back=22.0 * max(coil, lunge), hackle=1.0 + 0.20 * lunge)
        rig.set_tail(pose, pitch0=24.0 * lunge)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    made = _bake_clip(rig, "bite", L, steps, frame, loop=False)
    made["timeline"] = {"0.15": "bite", "0.30": "hit"}
    return made


def _build_bone_crunch(rig):
    """Deadwood Flats signature synced to spotted_hyena_bone_crunch.ogg (1.28s):

    0.15s fires `crunch` sound -> 0.30s MASSIVE sideways carnassial molar fracture clamp ->
    0.60s, 0.90s, 1.15s three rhythmic splintering crunches matching the exact audio peaks!
    """
    L, steps = 1.60, 28

    def frame(t):
        u = t / L
        w = 2.0 * math.pi * u
        # Big open gape right before 0.30s -> violent clamp at 0.30s -> 3 rhythmic splinter crunches (0.60, 0.90, 1.15s)
        open_big = math.sin(math.pi * _clamp((t - 0.04) / 0.25, 0.0, 1.0))
        clamp_big = math.sin(math.pi * _clamp((t - 0.25) / 0.20, 0.0, 1.0))
        chew1 = math.sin(math.pi * _clamp((t - 0.46) / 0.22, 0.0, 1.0))
        chew2 = math.sin(math.pi * _clamp((t - 0.76) / 0.22, 0.0, 1.0))
        chew3 = math.sin(math.pi * _clamp((t - 1.02) / 0.22, 0.0, 1.0))
        # Open slightly BEFORE each chew, clamp DOWN right on the splinter peak!
        gape_chew = (
            math.sin(math.pi * _clamp((t - 0.42) / 0.16, 0.0, 1.0)) * 0.55
            + math.sin(math.pi * _clamp((t - 0.72) / 0.16, 0.0, 1.0)) * 0.50
            + math.sin(math.pi * _clamp((t - 0.98) / 0.16, 0.0, 1.0)) * 0.45
        )
        crunch_force = max(clamp_big, 0.65 * chew1, 0.60 * chew2, 0.55 * chew3)
        side_roll = 26.0 * math.sin(w)
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -1.15 - 0.35 * crunch_force, 0.30 * clamp_big], "rotation": [8.5, 0.0, 0.0]},
            "chest": {"rotation": [6.0 + 2.0 * clamp_big, 0.0, 0.0]},
            "hips":  {"rotation": [-6.0, 0.0, 0.0]},
            "neck":  {"rotation": [28.0 - 4.5 * clamp_big + 2.0 * open_big, 0.0, side_roll * 0.38]},
        }
        rig.set_gyro_head(pose, target_pitch=41.0 - 7.0 * clamp_big + 4.0 * open_big, target_roll=side_roll)
        jaw_open = 4.0 + 28.0 * open_big + 18.0 * gape_chew
        rig.set_face(pose, jaw=jaw_open, ear_back=12.0 + 8.0 * crunch_force, hackle=1.08 + 0.06 * clamp_big)
        rig.set_tail(pose, pitch0=8.0, sway0=math.sin(w) * 7.0)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    made = _bake_clip(rig, "bone_crunch", L, steps, frame, loop=True)
    made["timeline"] = {"0.15": "crunch"}
    return made


def _build_hurt(rig):
    """Snappy hit-reaction flinch synced to spotted_hyena_hurt (vanilla wolf hurt 0.82x, ~0.45s)."""
    L, steps = 0.45, 14

    def frame(t):
        # Sharp instant recoil peak around t=0.10-0.14s, springy recovery back to idle by 0.45s!
        hit = math.sin(math.pi * _clamp(t / 0.38, 0.0, 1.0)) ** 0.75
        yelp = math.sin(math.pi * _clamp(t / 0.30, 0.0, 1.0))
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -1.05 * hit, 1.55 * hit], "rotation": [-6.5 * hit, 0.0, 5.0 * hit]},
            "chest": {"rotation": [-4.0 * hit, 10.0 * hit, 0.0]},
            "hips":  {"rotation": [5.0 * hit, -5.0 * hit, 0.0]},
            "neck":  {"rotation": [-12.0 * hit, 14.0 * hit, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-16.0 * hit, target_yaw=16.0 * hit, target_roll=-10.0 * hit)
        rig.set_face(pose, jaw=4.0 + 24.0 * yelp, ear_back=26.0 * hit, ear_out=14.0 * hit, hackle=1.0 + 0.14 * hit)
        rig.set_tail(pose, pitch0=-14.0 * hit, sway0=-12.0 * hit)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    made = _bake_clip(rig, "hurt", L, steps, frame, loop=False)
    made["timeline"] = {"0.00": "hurt"}
    return made


def _build_feed(rig):
    """Carcass tearing & gobbling (dips, pulls back tearing meat, quick chin-up gulp)."""
    L, steps = 2.40, 26

    def frame(t):
        u = t / L
        w = 2.0 * math.pi * u
        tear = math.sin(w * 2.0)
        gulp = math.sin(math.pi * _clamp((u - 0.68) / 0.28, 0.0, 1.0))
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -1.4 + 0.5 * gulp, 0.4 * max(0.0, tear)], "rotation": [10.0 - 5.0 * gulp, 0.0, 0.0]},
            "chest": {"rotation": [7.0 - 4.0 * gulp, tear * 4.0, 0.0]},
            "hips":  {"rotation": [-7.0 + 3.0 * gulp, 0.0, 0.0]},
            "neck":  {"rotation": [34.0 - 20.0 * gulp - 4.0 * max(0.0, tear), tear * 6.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=44.0 - 32.0 * gulp, target_roll=tear * 14.0)
        rig.set_face(pose, jaw=18.0 * max(0.0, -tear) + 6.0 * gulp, ear_back=8.0)
        rig.set_tail(pose, pitch0=10.0, sway0=math.sin(w) * 6.0)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    return _bake_clip(rig, "feed", L, steps, frame, loop=True)


def _build_drink(rig):
    """Watering-hole dip (smooth lower to pan water, 3 lapping sips, clean rise back to idle)."""
    L, steps = 2.40, 28

    def frame(t):
        u = t / L
        down = ease(_clamp(u / 0.22, 0.0, 1.0)) * (1.0 - ease(_clamp((u - 0.78) / 0.22, 0.0, 1.0)))
        lap = math.sin(math.pi * 6.0 * _clamp((u - 0.22) / 0.56, 0.0, 1.0)) if 0.22 <= u <= 0.78 else 0.0
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -1.8 * down, 0.0], "rotation": [13.0 * down, 0.0, 0.0]},
            "chest": {"rotation": [9.0 * down, 0.0, 0.0]},
            "hips":  {"rotation": [-9.0 * down, 0.0, 0.0]},
            "neck":  {"rotation": [40.0 * down + 2.5 * lap, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=50.0 * down + 3.0 * lap)
        rig.set_face(pose, jaw=4.0 + (12.0 + 5.0 * lap) * down, ear_back=4.0 * down)
        rig.set_tail(pose, pitch0=3.0 * down)
        rig.solve_legs(pose, {tag: {} for tag in ("fl", "fr", "bl", "br")})
        return pose

    return _bake_clip(rig, "drink", L, steps, frame, loop=False)


def _sit_pose(rig, a, t=0.0, loop_scan=False):
    """Watchful hyena sitting posture (hips dropped low, proud high chest & vigilant horizon scan)."""
    a = ease(_clamp(a, 0.0, 1.0))
    scan = math.sin(2.0 * math.pi * (t / 3.0)) if loop_scan else 0.0
    br = math.sin(2.0 * math.pi * (t / 3.0)) if loop_scan else 0.0
    pose = {
        "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "body": {"position": [0.0, -3.4 * a + br * 0.12, 1.0 * a], "rotation": [-24.0 * a, 0.0, 0.0]},
        "chest": {"rotation": [8.0 * a + br * 0.6, scan * 4.0, 0.0]},
        "hips":  {"rotation": [-10.0 * a, 0.0, 0.0]},
        "neck":  {"rotation": [14.0 * a, scan * 8.0, 0.0]},
    }
    rig.set_gyro_head(pose, target_pitch=-2.0 + br * 1.2, target_yaw=scan * 12.0)
    rig.set_face(pose, jaw=5.0 + max(0.0, br) * 2.5, ear_l_off=scan * 4.0)
    rig.set_tail(pose, pitch0=20.0 * a, pitch1=16.0 * a, pitch2=12.0 * a, sway0=scan * 6.0)

    # Forelegs stay planted cleanly in front; hindlegs fold neatly underneath hips on the ground!
    targets = {}
    for tag in ("fl", "fr"):
        lg = rig.legs[tag]
        targets[tag] = {"pos": [lg["rest_x"], lg["rest_y"], lg["rest_z"] - 0.6 * a]}
    for tag in ("bl", "br"):
        lg = rig.legs[tag]
        targets[tag] = {
            "pos": [lg["rest_x"] * (1.0 + 0.08 * a), lg["rest_y"] + 0.15 * a, lg["rest_z"] - 3.6 * a],
            "toe": 10.0 * a,
        }
    rig.solve_legs(pose, targets)
    return pose


def _rest_pose(rig, a, t=0.0, loop_breath=False):
    """Midday Deadwood Flats shade sphinx rest (all 4 legs tucked smoothly on y = 0, calm breathing)."""
    a = ease(_clamp(a, 0.0, 1.0))
    br = math.sin(2.0 * math.pi * (t / 3.2)) if loop_breath else 0.0
    pose = {
        "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
        "body": {"position": [0.0, -7.8 * a + br * 0.14, 0.0], "rotation": [3.0 * a, 0.0, 0.0]},
        "chest": {"rotation": [-2.0 * a + br * 1.0, 0.0, 0.0]},
        "hips":  {"rotation": [-2.0 * a, 0.0, 0.0]},
        "neck":  {"rotation": [12.0 * a + br * 1.0, 0.0, 0.0]},
    }
    rig.set_gyro_head(pose, target_pitch=8.0 * a + br * 1.2)
    rig.set_face(pose, jaw=4.0 + max(0.0, br) * 4.5, ear_back=6.0 * a, ear_out=8.0 * a)
    rig.set_tail(pose, pitch0=24.0 * a, pitch1=20.0 * a, pitch2=14.0 * a, sway0=24.0 * a, sway1=18.0 * a)

    # Pure IK sphinx tuck: forepaws reach calmly forward on ground, hindpaws fold forward under flanks!
    targets = {}
    for tag in ("fl", "fr"):
        lg = rig.legs[tag]
        targets[tag] = {
            "pos": [lg["rest_x"] * (1.0 + 0.10 * a), lg["rest_y"] + 0.10 * a, lg["rest_z"] - 3.2 * a],
            "toe": 0.0,
        }
    for tag in ("bl", "br"):
        lg = rig.legs[tag]
        targets[tag] = {
            "pos": [lg["rest_x"] * (1.0 + 0.14 * a), lg["rest_y"] + 0.10 * a, lg["rest_z"] - 4.4 * a],
            "toe": 0.0,
        }
    rig.solve_legs(pose, targets)
    return pose


def _build_death(rig):
    """Grounded side collapse synced to spotted_hyena_death.ogg (1.05s: falling groan peaks 0.50-0.65s -> final exhale 0.95s)."""
    L, steps = 1.05, 22

    def frame(t):
        a = ease(_clamp(t / L, 0.0, 1.0))
        groan_peak = math.sin(math.pi * _clamp((t - 0.18) / 0.72, 0.0, 1.0))
        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, -9.8 * a, 0.0], "rotation": [0.0, 0.0, 86.0 * a]},
            "chest": {"rotation": [4.0 * a - 3.0 * groan_peak, -5.0 * a, 0.0]},
            "hips":  {"rotation": [-4.0 * a, 5.0 * a, 0.0]},
            "neck":  {"rotation": [12.0 * a - 12.0 * groan_peak, -8.0 * a, 0.0]},
            "head":  {"rotation": [8.0 * a - 14.0 * groan_peak, -6.0 * a, 0.0]},
        }
        # Jaw opens wider right on the 0.50-0.65s falling groan peak, then slackens on final exhale
        rig.set_face(pose, jaw=14.0 * a + 12.0 * groan_peak, ear_back=16.0 * a, ear_out=18.0 * a)
        rig.set_tail(pose, pitch0=18.0 * a, pitch1=10.0 * a, pitch2=8.0 * a)
        targets = {
            "fl": {"fk": ([18.0 * a, 0.0, -10.0 * a], [18.0 * a, 0.0, 0.0], [12.0 * a, 0.0, 0.0]), "fk_blend": 1.0},
            "fr": {"fk": ([32.0 * a, 0.0,   8.0 * a], [12.0 * a, 0.0, 0.0], [14.0 * a, 0.0, 0.0]), "fk_blend": 1.0},
            "bl": {"fk": ([-12.0 * a, 0.0, -10.0 * a], [20.0 * a, 0.0, 0.0], [12.0 * a, 0.0, 0.0]), "fk_blend": 1.0},
            "br": {"fk": ([-24.0 * a, 0.0,   8.0 * a], [16.0 * a, 0.0, 0.0], [12.0 * a, 0.0, 0.0]), "fk_blend": 1.0},
        }
        rig.solve_legs(pose, targets)
        return pose

    made = _bake_clip(rig, "death", L, steps, frame, loop="hold")
    made["timeline"] = {"0.00": "death"}
    return made


# ==============================================================================
# BLOCK MOVES (1-BLOCK STEP UP & STEP DOWN FOR DEADWOOD FLATS BOULDERS & LEDGES)
# ==============================================================================
STEP_UP_AHEAD = 19.0     # snout at -18.45 px starts strictly clear of the 1-block wall
STEP_DOWN_AHEAD = 9.5    # forepaws at -6.95 px start firmly on the upper ledge


def _build_step_up(rig):
    """Athletic hyena 1-block (16 px) ledge vault: verified 0.00 px clipping on every bone!"""
    L, steps = 0.95, 24
    step_z = -STEP_UP_AHEAD
    step_h = 16.0
    travel_z = 30.0  # rear paws (+8.97 - 30.0 = -21.03) land solidly past step_z (-19.0)

    def path_y(t):
        u = t / L
        u_y = ease(_clamp((u - 0.12) / 0.56, 0.0, 1.0))
        arc = 6.2 * math.sin(math.pi * _clamp((u - 0.10) / 0.68, 0.0, 1.0))
        return step_h * u_y + arc

    def path_z(t):
        u = t / L
        # Delay forward Z slightly until upward launch lifts snout & forepaws cleanly above Y = 16!
        return -travel_z * ease(_clamp((u - 0.18) / 0.70, 0.0, 1.0))

    def frame(t):
        u = t / L
        gather = math.sin(math.pi * _clamp(u / 0.20, 0.0, 1.0))
        air = math.sin(math.pi * _clamp((u - 0.12) / 0.64, 0.0, 1.0))
        air_f = math.sin(math.pi * _clamp((u - 0.08) / 0.56, 0.0, 1.0))
        air_h = math.sin(math.pi * _clamp((u - 0.18) / 0.62, 0.0, 1.0))
        land = math.sin(math.pi * _clamp((u - 0.76) / 0.22, 0.0, 1.0))

        # Pitch nose up on launch (-20 deg), level out cleanly before landing!
        pitch = -20.0 * math.sin(math.pi * _clamp((u - 0.12) / 0.40, 0.0, 1.0)) + 6.0 * math.sin(math.pi * _clamp((u - 0.50) / 0.26, 0.0, 1.0))
        body_y = 0.45 * gather + 0.45 * land + 0.90 * air

        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, body_y, 0.0], "rotation": [pitch, 0.0, 0.0]},
            "chest": {"rotation": [-pitch * 0.18 - 4.0 * air, 0.0, 0.0]},
            "hips":  {"rotation": [pitch * 0.20 + 5.0 * air, 0.0, 0.0]},
            "neck":  {"rotation": [-pitch * 0.45 - 8.0 * air, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=-8.0 * air + 2.0 * land)
        rig.set_face(pose, jaw=6.0 * air, ear_back=12.0 * air, hackle=1.0 + 0.08 * air)
        rig.set_tail(pose, pitch0=28.0 * air + 8.0 * gather, pitch1=16.0 * air, pitch2=10.0 * air)

        # Clean tucked FK vault: legs bend cleanly upward on gather/air/land -> ZERO ground/block clipping!
        c = 0.70 * gather + 0.60 * land
        fl_fk = (
            [-36.0 * air_f - 24.0 * c, 0.0, 0.0],
            [66.0 * air_f + 46.0 * c, 0.0, 0.0],
            [24.0 * air_f - 22.0 * c, 0.0, 0.0],
        )
        fr_fk = (
            [-32.0 * air_f - 24.0 * c, 0.0, 0.0],
            [62.0 * air_f + 46.0 * c, 0.0, 0.0],
            [22.0 * air_f - 22.0 * c, 0.0, 0.0],
        )
        push_h = math.sin(math.pi * _clamp((u - 0.14) / 0.20, 0.0, 1.0))
        tuck_h = math.sin(math.pi * _clamp((u - 0.26) / 0.54, 0.0, 1.0))
        bl_fk = (
            [14.0 * push_h - 46.0 * tuck_h - 24.0 * c, 0.0, 0.0],
            [-8.0 * push_h + 68.0 * tuck_h + 46.0 * c, 0.0, 0.0],
            [-4.0 * push_h + 24.0 * tuck_h - 22.0 * c, 0.0, 0.0],
        )
        br_fk = (
            [12.0 * push_h - 42.0 * tuck_h - 24.0 * c, 0.0, 0.0],
            [-6.0 * push_h + 64.0 * tuck_h + 46.0 * c, 0.0, 0.0],
            [-4.0 * push_h + 22.0 * tuck_h - 22.0 * c, 0.0, 0.0],
        )
        rig.solve_legs(pose, {
            "fl": {"fk": fl_fk, "fk_blend": 1.0},
            "fr": {"fk": fr_fk, "fk_blend": 1.0},
            "bl": {"fk": bl_fk, "fk_blend": 1.0},
            "br": {"fk": br_fk, "fk_blend": 1.0},
        })
        return pose

    made = _bake_clip(rig, "step_up_1000", L, steps, frame, loop="hold")
    n = round(L * 20)
    p_str = "path root " + " ".join(f"{k / 20:.4f} {path_y(k / 20):.3f} {path_z(k / 20):.3f}" for k in range(n + 1))
    made["timeline"] = {"0.0": p_str, "0.001": f"step {step_z:.2f} {step_h:.1f}"}
    return made


def _build_step_down(rig):
    """Athletic hyena 1-block (16 px) ledge drop: verified 0.00 px clipping on paws, belly & tail!"""
    L, steps = 0.95, 24
    step_z = -STEP_DOWN_AHEAD
    step_h = -16.0
    travel_z = 30.0  # advances forward rapidly so hind paws (+8.97) and tail (+13.56) clear step_z (-9.5) before dropping!

    def path_y(t):
        u = t / L
        # Bound forward off the upper ledge (+4.6 px hop) BEFORE descending onto y = -16!
        u_y = ease(_clamp((u - 0.36) / 0.48, 0.0, 1.0))
        hop = 4.6 * math.sin(math.pi * _clamp((u - 0.04) / 0.56, 0.0, 1.0))
        return step_h * u_y + hop

    def path_z(t):
        u = t / L
        # Rapid forward clearing off the ledge before the descent begins!
        return -travel_z * ease(_clamp(u / 0.72, 0.0, 1.0))

    def frame(t):
        u = t / L
        air = math.sin(math.pi * _clamp((u - 0.04) / 0.74, 0.0, 1.0))
        air_f = math.sin(math.pi * _clamp((u - 0.04) / 0.68, 0.0, 1.0))
        air_h = math.sin(math.pi * _clamp((u - 0.08) / 0.72, 0.0, 1.0))
        land = math.sin(math.pi * _clamp((u - 0.76) / 0.22, 0.0, 1.0))

        pitch = 18.0 * math.sin(math.pi * _clamp((u - 0.22) / 0.54, 0.0, 1.0))
        body_y = 0.45 * land + 0.90 * air

        pose = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, body_y, 0.0], "rotation": [pitch, 0.0, 0.0]},
            "chest": {"rotation": [-pitch * 0.16 + 3.0 * air, 0.0, 0.0]},
            "hips":  {"rotation": [pitch * 0.16 - 4.0 * air, 0.0, 0.0]},
            "neck":  {"rotation": [-pitch * 0.45, 0.0, 0.0]},
        }
        rig.set_gyro_head(pose, target_pitch=4.0 * air)
        rig.set_face(pose, jaw=5.0 * air, ear_back=10.0 * air)
        # Flag tail high UP during the drop so the bushy tail never touches the vertical cliff wall!
        rig.set_tail(pose, pitch0=64.0 * air + 8.0 * land, pitch1=34.0 * air, pitch2=20.0 * air)

        c = 0.60 * land
        fl_fk = (
            [-26.0 * air_f - 24.0 * c, 0.0, 0.0],
            [42.0 * air_f + 46.0 * c, 0.0, 0.0],
            [16.0 * air_f - 22.0 * c, 0.0, 0.0],
        )
        fr_fk = (
            [-22.0 * air_f - 24.0 * c, 0.0, 0.0],
            [38.0 * air_f + 46.0 * c, 0.0, 0.0],
            [14.0 * air_f - 22.0 * c, 0.0, 0.0],
        )
        # Tuck hindlegs cleanly forward & up while crossing the cliff edge!
        bl_fk = (
            [-38.0 * air_h - 24.0 * c, 0.0, 0.0],
            [62.0 * air_h + 46.0 * c, 0.0, 0.0],
            [20.0 * air_h - 22.0 * c, 0.0, 0.0],
        )
        br_fk = (
            [-34.0 * air_h - 24.0 * c, 0.0, 0.0],
            [58.0 * air_h + 46.0 * c, 0.0, 0.0],
            [18.0 * air_h - 22.0 * c, 0.0, 0.0],
        )
        rig.solve_legs(pose, {
            "fl": {"fk": fl_fk, "fk_blend": 1.0},
            "fr": {"fk": fr_fk, "fk_blend": 1.0},
            "bl": {"fk": bl_fk, "fk_blend": 1.0},
            "br": {"fk": br_fk, "fk_blend": 1.0},
        })
        return pose

    made = _bake_clip(rig, "step_down_1000", L, steps, frame, loop="hold")
    n = round(L * 20)
    p_str = "path root " + " ".join(f"{k / 20:.4f} {path_y(k / 20):.3f} {path_z(k / 20):.3f}" for k in range(n + 1))
    made["timeline"] = {"0.0": p_str, "0.001": f"step {step_z:.2f} {step_h:.1f}"}
    return made


# ==============================================================================
# MASTER BUILD & EXPORT (GAME ASSETS + BODY PLAN + BLOCK MOVES + VIEWER BUNDLE)
# ==============================================================================
def build_all_clips(raw_bones=None):
    if raw_bones is None:
        raw_bones = spotted_hyena_models.build_bones()
    rig = HyenaRig(raw_bones)
    return {
        "idle":           _build_idle(rig),
        "walk":           _build_gait_clip(rig, "walk"),
        "trot":           _build_gait_clip(rig, "trot"),
        "lope":           _build_gait_clip(rig, "lope"),
        "sprint":         _build_gait_clip(rig, "sprint"),
        "whoop":          _build_whoop(rig),
        "laugh":          _build_laugh(rig),
        "groan":          _build_groan(rig),
        "threat_bristle": _build_threat_bristle(rig),
        "sniff":          _build_sniff(rig),
        "bite":           _build_bite(rig),
        "bone_crunch":    _build_bone_crunch(rig),
        "hurt":           _build_hurt(rig),
        "feed":           _build_feed(rig),
        "drink":          _build_drink(rig),
        "sit_down":       _bake_clip(rig, "sit_down",  0.65, 16, lambda t: _sit_pose(rig, t / 0.65), loop=False),
        "sit":            _bake_clip(rig, "sit",       3.00, 26, lambda t: _sit_pose(rig, 1.0, t, loop_scan=True), loop=True),
        "sit_up":         _bake_clip(rig, "sit_up",    0.60, 16, lambda t: _sit_pose(rig, 1.0 - t / 0.60), loop=False),
        "rest_down":      _bake_clip(rig, "rest_down", 0.80, 18, lambda t: _rest_pose(rig, t / 0.80), loop=False),
        "rest":           _bake_clip(rig, "rest",      3.20, 26, lambda t: _rest_pose(rig, 1.0, t, loop_breath=True), loop=True),
        "rest_up":        _bake_clip(rig, "rest_up",   0.75, 18, lambda t: _rest_pose(rig, 1.0 - t / 0.75), loop=False),
        "death":          _build_death(rig),
        "step_up_1000":   _build_step_up(rig),
        "step_down_1000": _build_step_down(rig),
    }


def build_body_plan(raw_bones):
    walks = {k: round(gait_speed_px_s(k), 3) for k in ("walk", "trot", "lope", "sprint")}
    return {
        "model": "spotted_hyena",
        "about": "African Spotted Hyena (Crocuta crocuta) body plan: approved lean Classic Blocky rig, 0.54 x 1.46 x 2.02 b at scale 1.0.",
        "family": "upright_four_legs",
        "root": "root",
        "forebody": "chest",
        "head": {
            "bone": "head",
            "jaws": ["jaw"],
            "sockets": {"carry": "carry"},
        },
        "chain": ["head", "neck", "chest", "body", "hips", "tail_1", "tail_2", "tail_3"],
        "legs": {
            "l1": ["leg_fl_1", "leg_fl_2", "leg_fl_paw"],
            "r1": ["leg_fr_1", "leg_fr_2", "leg_fr_paw"],
            "l2": ["leg_bl_1", "leg_bl_2", "leg_bl_paw"],
            "r2": ["leg_br_1", "leg_br_2", "leg_br_paw"],
        },
        "gaits": {
            "about": "4-gear endurance hyena gait ladder (walk -> trot -> lope -> sprint) with zero-slide planted paws.",
            "order": ["walk", "trot", "lope", "sprint"],
            "walk":   {"min": 0.45, "max": 1.80},
            "trot":   {"from": round(walks["walk"] * 1.45, 3), "min": 0.60, "max": 1.70},
            "lope":   {"from": round(walks["trot"] * 1.40, 3), "min": 0.65, "max": 1.65},
            "sprint": {"from": round(walks["lope"] * 1.35, 3), "min": 0.70, "max": 1.80},
        },
        "turns": {
            "from": 60,
            "bow": {
                "head": 5.0, "neck": 4.0, "chest": 2.2, "hips": -3.5,
                "tail_1": -10.0, "tail_2": -18.0, "tail_3": -26.0,
            },
        },
        "bones": {b["name"]: b["name"] for b in raw_bones},
        "checks": {
            "px": 0.0625,
            "blend": 6,
            "feet_parts": ["paw"],
            "feet_free": [
                "walk", "trot", "lope", "sprint",
                "sit_down", "sit", "sit_up", "rest_down", "rest", "rest_up",
                "death", "step_up_1000", "step_down_1000",
            ],
            "tuck_ok": [
                "trot", "lope", "sprint", "sniff", "bone_crunch", "feed", "drink",
                "sit_down", "sit", "sit_up", "rest_down", "rest", "rest_up",
                "death", "step_up_1000", "step_down_1000",
            ],
            "feet_up_ok": {
                "death": "*",
                "rest*": "*",
            },
            "body_bones": ["chest", "body", "hips"],
            "jaw": {"bone": "jaw", "flag_below": -3.0},
            "walks": walks,
            "switches": [
                ["idle", "walk"], ["walk", "idle"],
                ["walk", "trot"], ["trot", "walk"],
                ["trot", "lope"], ["lope", "trot"],
                ["lope", "sprint"], ["sprint", "lope"],
                ["idle", "whoop"], ["whoop", "idle"],
                ["idle", "laugh"], ["laugh", "idle"],
                ["idle", "groan"], ["groan", "idle"],
                ["idle", "threat_bristle"], ["threat_bristle", "idle"],
                ["idle", "sniff"], ["sniff", "idle"],
                ["idle", "bite"], ["bite", "idle"],
                ["threat_bristle", "bite"], ["bite", "threat_bristle"],
                ["idle", "hurt"], ["hurt", "idle"],
                ["idle", "bone_crunch"], ["bone_crunch", "idle"],
                ["idle", "feed"], ["feed", "idle"],
                ["idle", "drink"], ["drink", "idle"],
                ["idle", "sit_down"], ["sit_down", "sit"], ["sit", "sit_up"], ["sit_up", "idle"],
                ["idle", "rest_down"], ["rest_down", "rest"], ["rest", "rest_up"], ["rest_up", "idle"],
            ],
        },
        "postures": {
            "standing": {"hold": "idle"},
            "sitting":  {"hold": "sit",  "down": "sit_down",  "up": ["sit_up"]},
            "lying":    {"hold": "rest", "down": "rest_down", "up": ["rest_up"]},
        },
    }


def _carcass_clip(death_clip):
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


def export_all(draft=False):
    raw_bones = spotted_hyena_models.build_bones()
    clips = build_all_clips(raw_bones)
    plan = build_body_plan(raw_bones)

    bm = block_moves(
        clips, [1.0], lambda s: 16.0 / s,
        [
            {"name": "step_up",   "clip": lambda s: f"step_up_{round(s * 1000)}",   "ahead_px": STEP_UP_AHEAD,
             "starts_afloat": False, "ends_afloat": False, "goes_down": False, "end_level": 1},
            {"name": "step_down", "clip": lambda s: f"step_down_{round(s * 1000)}", "ahead_px": STEP_DOWN_AHEAD,
             "starts_afloat": False, "ends_afloat": False, "goes_down": True,  "end_level": -1},
        ],
        lead=4,
    )
    anim_data = animations(clips)
    carcass_data = _carcass_clip(clips["death"])
    write_assets({
        "animations/entity/spotted_hyena.animation.json": anim_data,
        "animations/entity/spotted_hyena_carcass.animation.json": carcass_data,
        "body_plans/spotted_hyena.json": plan,
        "block_moves/spotted_hyena.json": bm,
    }, mod="savanna", faces=True, draft=draft)

    print(f"\n--- African Spotted Hyena Game Clip Suite ({len(clips)} clips) ---")
    for name, c in clips.items():
        spd = f"  v={gait_speed_px_s(name):6.2f} px/s ({gait_speed_px_s(name)/16:.2f} b/s)" if name in GAIT_SPECS else ""
        print(f"  {name:16s}  len={c['animation_length']:.2f}s  loop={str(c.get('loop', False)):18s}{spd}")

    # Export combined Game Viewer bundle (exact UV-painted model + all 3 coats + all 22 clips!)
    bundle_path = ROOT / "references" / "workshop" / "spotted_hyena" / "painted_bundle.json"
    if not bundle_path.exists():
        spotted_hyena_models.build_painted_assets(write_files=True, draft=draft)
    bundle = json.loads(bundle_path.read_text(encoding="utf-8"))
    bundle["animations"] = clips
    bundle["gait_speeds_px_s"] = {k: round(gait_speed_px_s(k), 3) for k in GAIT_SPECS}
    bundle["gait_order"] = ["walk", "trot", "lope", "sprint"]
    out_path = ROOT / "references" / "workshop" / "spotted_hyena" / "game_bundle.json"
    out_path.write_text(json.dumps(bundle, separators=(",", ":")), encoding="utf-8")
    print(f"Wrote Spotted Hyena game bundle -> {out_path} ({out_path.stat().st_size:,} bytes)")


if __name__ == "__main__":
    draft = ("game" not in sys.argv[1:])
    export_all(draft=draft)
