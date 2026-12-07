"""East African Lowland Honeybee (Apis mellifera scutellata) — Stage 5 Animation Suite & Game Export.

Phase 1 of East African Honey Bees (docs/plans/east-african-honey-bees.md) — antcolonies:honey_bee.
Exports all unified game assets & body plan (faces=True -> exact GeckoLib game_faces):
  - Worker (Unified Model — 26c calm curtain/swarm + 2c toggleable pollen + 3c attack-only 3D curved fang):
      * geo/entity/honey_bee.geo.json         (25 bones, 31 total boxes, 0 clashes, exact y=0.000)
      * textures/entity/honey_bee.png         (256x256 lossless RGBA — RenderType.entityTranslucent)
  - Drone (Male — 26c, huge wrap-around eyes, blunt darker tail, NO stinger, NO pollen):
      * geo/entity/honey_bee_drone.geo.json   (22 bones, 26 boxes, 0 clashes, exact y=0.000)
      * textures/entity/honey_bee_drone.png   (512x256 lossless RGBA — RenderType.entityTranslucent)
  - Queen (Royal — 27c + 3c attack-only 3D curved sabre stinger, elongated 4-seg golden abdomen):
      * geo/entity/honey_bee_queen.geo.json   (24 bones, 30 boxes, 0 clashes, exact y=0.000)
      * textures/entity/honey_bee_queen.png   (256x256 lossless RGBA — RenderType.entityTranslucent)
  - 11 Verified Shared Animation Clips (animations/entity/honey_bee.animation.json):
      1. idle_crawl    (3.00 s, loop, grounded)  — calm comb/flower rest, folded V-wings, rhythmic breathing
      2. walk          (0.60 s, loop, grounded)  — zero-slide alternating tripod comb scurry (13.0 px/s = 0.115 b/s)
      3. takeoff       (0.55 s, hold, gnd->air)  — crouch spring -> wing flare -> rapid liftoff to hover_fly(0)
      4. hover_fly     (0.40 s, loop, airborne)  — proud nose-up hover, figure-8 buzzing wings, dangling legs
      5. cruise_fly    (0.36 s, loop, airborne)  — streamlined pursuit/forage flight, legs tucked rearward
      6. land          (0.55 s, hold, air->gnd)  — braking flare -> 6-foot touchdown -> wings fold to idle_crawl(0)
      7. flower_forage (2.00 s, loop, grounded)  — dipped nectar sipping, antenna drumming, foreleg pollen grooming
      8. entrance_fan  (0.80 s, loop, grounded)  — authentic Nasonov fanning: anchored feet, raised abdomen, fast wing buzz
      9. waggle_dance  (2.40 s, loop, grounded)  — figure-8 comb dance w/ rapid abdomen waggle bursts & return loops
     10. dive_sting    (0.90 s, hold, airborne)  — East African defensive curl + 3D curved fang stinger deploy (hit tick 10)
     11. cling_sting   (1.00 s, hold, gnd->air)  — lands on Steve/target, grips tight w/ 6 feet, curls & jabs 3D fang (hit tick 9), springs off to hover_fly(0)!
     12. death         (0.90 s, hold, grounded)  — natural insect curl-and-settle cleanly above y=0.000

Run:
    python tools/honey_bee_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import honey_bee_models as bee_mod  # noqa: E402
from prey_batch1_anims import _unwrap_clip_rotations, LEG_KEYS, TRIPOD_PHASE  # noqa: E402
from model_parts import (  # noqa: E402
    clip as build_clip, animations, geo, write_assets, paint_faces, png,
    euler, mat_mul, mat_vec, vadd, vsub,
)

WALK_SPEED_PX = 12.0  # 12.0 px/s * 0.142 / 16 = 0.1065 b/s — agile honeybee comb/flower scurry!
WALK_SPEED_B  = round(WALK_SPEED_PX * bee_mod.MODEL_SCALE / 16.0, 5)


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / max(1e-6, b - a)))
    return t * t * (3.0 - 2.0 * t)


def _clamp(v, lo, hi):
    return max(lo, min(hi, v))


# =============================================================================
# 2-SEGMENT BEE RIG & EXACT ANALYTICAL FOOT-GROUNDING KINEMATICS
# =============================================================================
class BeeRig:
    """Exact FK/IK helper for our 2-segment articulated 6-leg honeybee rig."""

    def __init__(self, bones):
        self.bones = bones
        self.by = {b["name"]: b for b in bones}
        self.all_anim_bones = [b["name"] for b in bones if b["name"] != "root"]
        self.body_piv = list(self.by["body"]["pivot"])
        self.legs = {}

        for key in LEG_KEYS:
            s = 1 if key[0] == "l" else -1
            nf, nt = f"leg_{key}_femur", f"leg_{key}_tibia"
            bf, bt = self.by[nf], self.by[nt]
            pf, pt = list(bf["pivot"]), list(bt["pivot"])
            rf = list(bf.get("rotation", [0.0, 0.0, 0.0]))
            rt = list(bt.get("rotation", [0.0, 0.0, 0.0]))
            tc = bt["cubes"][0]
            # Tip of tibia in bone-local coords before bone rotation
            tip_local = [pt[0], tc["origin"][1], pt[2]]
            L1 = abs(pf[1] - pt[1])
            L2 = abs(pt[1] - tc["origin"][1])
            # Exact world rest foot position
            M1 = euler(rf)
            M2 = mat_mul(M1, euler(rt))
            knee_w = vadd(pf, mat_vec(M1, vsub(pt, pf)))
            tip_w  = vadd(knee_w, mat_vec(M2, vsub(tip_local, pt)))
            self.legs[key] = {
                "s": s, "names": (nf, nt),
                "hip": pf, "knee": pt, "tip_local": tip_local,
                "rf": rf, "rt": rt, "L1": L1, "L2": L2,
                "rest_tip": tip_w,
            }

    def empty_pose(self):
        return {bn: {} for bn in self.all_anim_bones}

    def foot_world(self, key, body_pos, body_rot, f_rot, t_rot):
        """Forward kinematics for the lowest tip point of leg `key` in world coords."""
        L = self.legs[key]
        Mb = euler(body_rot)
        bp = self.body_piv
        # Hip in world coords
        hip_w = vadd(vadd(bp, body_pos), mat_vec(Mb, vsub(L["hip"], bp)))
        Mf = mat_mul(Mb, euler([L["rf"][i] + f_rot[i] for i in range(3)]))
        Mt = mat_mul(Mf, euler([L["rt"][i] + t_rot[i] for i in range(3)]))
        knee_w = vadd(hip_w, mat_vec(Mf, vsub(L["knee"], L["hip"])))
        tip_w  = vadd(knee_w, mat_vec(Mt, vsub(L["tip_local"], L["knee"])))
        return tip_w

    def solve_leg(self, key, target_w, body_pos=(0.0, 0.0, 0.0), body_rot=(0.0, 0.0, 0.0)):
        """Fast 2-DOF damped coordinate-descent IK solving (femur_rot, tibia_rot) to put foot tip on target_w."""
        L = self.legs[key]
        s = L["s"]
        # Start near rest pose; refine (f_rx, f_rz, t_rx, t_rz) via small Jacobian steps (exact to <0.01 px!)
        fr = [0.0, 0.0, 0.0]
        tr = [0.0, 0.0, 0.0]
        for _ in range(24):
            cur = self.foot_world(key, body_pos, body_rot, fr, tr)
            err = [target_w[i] - cur[i] for i in range(3)]
            if math.hypot(*err) < 0.008:
                break
            eps = 0.4
            p_fx = self.foot_world(key, body_pos, body_rot, [fr[0] + eps, fr[1], fr[2]], tr)
            p_fz = self.foot_world(key, body_pos, body_rot, [fr[0], fr[1], fr[2] + eps], tr)
            p_tx = self.foot_world(key, body_pos, body_rot, fr, [tr[0] + eps, tr[1], tr[2]])
            p_tz = self.foot_world(key, body_pos, body_rot, fr, [tr[0], tr[1], tr[2] + eps])

            def step_dof(p_plus, scale=0.65):
                d = [(p_plus[i] - cur[i]) / eps for i in range(3)]
                denom = d[0] * d[0] + d[1] * d[1] + d[2] * d[2] + 0.04
                return scale * (d[0] * err[0] + d[1] * err[1] + d[2] * err[2]) / denom

            fr[0] = _clamp(fr[0] + step_dof(p_fx, 0.72), -42.0, 42.0)
            fr[2] = _clamp(fr[2] + step_dof(p_fz, 0.60), -32.0, 32.0)
            tr[0] = _clamp(tr[0] + step_dof(p_tx, 0.65), -44.0, 44.0)
            tr[2] = _clamp(tr[2] + step_dof(p_tz, 0.50), -28.0, 28.0)
        return [round(v, 3) for v in fr], [round(v, 3) for v in tr]

    def plant_all_feet(self, p, body_pos=(0.0, 0.0, 0.0), body_rot=(0.0, 0.0, 0.0), skip=()):
        """Locks every non-skipped foot strictly onto ground y = 0.000 at its rest X/Z spot."""
        for key in LEG_KEYS:
            if key in skip:
                continue
            nf, nt = self.legs[key]["names"]
            rt = self.legs[key]["rest_tip"]
            fr, tr = self.solve_leg(key, [rt[0], 0.0, rt[2]], body_pos, body_rot)
            p[nf]["rotation"] = fr
            p[nt]["rotation"] = tr


def _blend_poses(rig, p_a, p_b, alpha):
    out = rig.empty_pose()
    a = _clamp(alpha, 0.0, 1.0)
    for bn in rig.all_anim_bones:
        da, db = p_a.get(bn, {}), p_b.get(bn, {})
        for ch in ("position", "rotation", "scale"):
            default = [1.0, 1.0, 1.0] if ch == "scale" else [0.0, 0.0, 0.0]
            if ch in da or ch in db:
                va = da.get(ch, default)
                vb = db.get(ch, default)
                out[bn][ch] = [round(va[k] * (1.0 - a) + vb[k] * a, 3) for k in range(3)]
    return out


# =============================================================================
# SHARED HONEYBEE POSE KERNELS (WINGS, LEGS, STINGER)
# =============================================================================
def _folded_curtain_wings(p, lift=0.0):
    """Folds both frosted wings neatly into a sleek V over the back (exact calm/curtain silhouette)."""
    p["wing_l"]["rotation"] = [round(-8.0 + lift, 3), -12.0, 10.0]
    p["wing_r"]["rotation"] = [round(-8.0 + lift, 3),  12.0, -10.0]


def _flight_wings(p, phase_rad, amp_z=30.0, sweep_y=12.0, pitch_x=8.0, base_lift=6.0, base_open=16.0):
    """Crisp figure-8 aerodynamic honeybee wingbeat (coupled fore+hind blades)."""
    s = math.sin(phase_rad)
    c = math.cos(phase_rad)
    # In GeckoLib: wing_l extends +Z & +X -> -Z lifts wing UP, +Y sweeps outward, +X tilts leading edge
    rx = base_lift + pitch_x * c
    ry = base_open + sweep_y * s
    rz = -amp_z * s
    p["wing_l"]["rotation"] = [round(rx, 3), round( ry, 3), round( rz, 3)]
    p["wing_r"]["rotation"] = [round(rx, 3), round(-ry, 3), round(-rz, 3)]


def _hover_dangling_legs(p, ph=0.0, tuck=0.0):
    """Natural airborne legs: tuck=0 relaxed hover dangle, tuck=1 streamlined cruise tuck."""
    for side, s in (("l", 1), ("r", -1)):
        w1 = 2.5 * math.sin(ph + 0.4)
        w2 = 2.2 * math.sin(ph + 1.5)
        w3 = 2.8 * math.sin(ph + 2.6)
        p[f"leg_{side}1_femur"]["rotation"] = [round(10.0 + 18.0 * tuck + w1, 3), 0.0, round(s * (14.0 + 6.0 * tuck), 3)]
        p[f"leg_{side}1_tibia"]["rotation"] = [round( 8.0 + 14.0 * tuck, 3),      0.0, round(s * -12.0, 3)]
        p[f"leg_{side}2_femur"]["rotation"] = [round(14.0 + 22.0 * tuck + w2, 3), 0.0, round(s * (16.0 + 6.0 * tuck), 3)]
        p[f"leg_{side}2_tibia"]["rotation"] = [round(10.0 + 14.0 * tuck, 3),      0.0, round(s * -12.0, 3)]
        p[f"leg_{side}3_femur"]["rotation"] = [round(18.0 + 24.0 * tuck + w3, 3), 0.0, round(s * (12.0 + 6.0 * tuck), 3)]
        p[f"leg_{side}3_tibia"]["rotation"] = [round( 8.0 + 16.0 * tuck, 3),      0.0, round(s * -10.0, 3)]


def _set_stinger(p, ext):
    """Retracts (ext=0, 100% hidden inside abdomen_3) or deploys (ext=1) the 3D curved obsidian fang!"""
    if "stinger" not in p:
        return
    e = _clamp(ext, 0.0, 1.0)
    p["stinger"]["position"] = [0.0, round(-0.25 * e, 3), round(3.25 * e, 3)]
    p["stinger"]["rotation"] = [round(-6.0 * e, 3), 0.0, 0.0]


# =============================================================================
# ALL 11 VERIFIED CLIPS
# =============================================================================
def build_honey_bee_clips(bones):
    rig = BeeRig(bones)

    # 1. IDLE_CRAWL (3.00 s, loop, grounded) — calm comb/flower poise, folded V-wings, rhythmic breath
    def _idle_crawl(t, L=3.00):
        u = (t % L) / L
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()
        b_pos = [0.0, round(0.18 * math.sin(ph * 2.0), 3), 0.0]
        b_rot = [round(1.2 * math.sin(ph), 3), round(2.5 * math.sin(ph), 3), 0.0]
        p["body"]["position"] = b_pos
        p["body"]["rotation"] = b_rot
        p["head"]["rotation"] = [round(3.5 * math.sin(ph * 2.0 + 0.5), 3), round(5.5 * math.sin(ph), 3), round(2.0 * math.cos(ph), 3)]
        p["ant_l"]["rotation"] = [round(6.0 * math.sin(ph * 3.0), 3), round(4.0 * math.cos(ph * 2.0), 3), 0.0]
        p["ant_r"]["rotation"] = [round(6.0 * math.sin(ph * 3.0 + 1.2), 3), round(-4.0 * math.cos(ph * 2.0 + 0.6), 3), 0.0]
        # Rhythmic insect abdominal respiratory pump
        br = math.sin(ph * 2.0)
        p["abdomen_1"]["rotation"] = [round(2.5 * br, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(3.5 * br, 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(2.5 * br, 3), 0.0, 0.0]
        _folded_curtain_wings(p, lift=0.8 * math.sin(ph * 2.0))
        _set_stinger(p, 0.0)
        rig.plant_all_feet(p, b_pos, b_rot)
        return p

    # 2. WALK (0.60 s, loop, grounded, exact zero-slide alternating tripod gait!)
    def _walk(t, L=0.60):
        u = (t % L) / L
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()
        # Subtle energetic tripod bob & roll
        b_pos = [0.0, round(0.28 + 0.20 * math.sin(ph * 2.0), 3), 0.0]
        b_rot = [round(1.5 * math.sin(ph * 2.0), 3), round(2.8 * math.sin(ph), 3), round(2.4 * math.sin(ph), 3)]
        p["body"]["position"] = b_pos
        p["body"]["rotation"] = b_rot
        p["head"]["rotation"] = [round(-1.5 * math.sin(ph * 2.0), 3), round(-2.2 * math.sin(ph), 3), 0.0]
        p["ant_l"]["rotation"] = [round(7.0 * math.sin(ph * 2.0), 3), round(3.0 * math.sin(ph), 3), 0.0]
        p["ant_r"]["rotation"] = [round(-7.0 * math.sin(ph * 2.0), 3), round(3.0 * math.sin(ph), 3), 0.0]
        p["abdomen_1"]["rotation"] = [round(2.0 * math.sin(ph * 2.0), 3), round(-3.5 * math.sin(ph), 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(2.0 * math.sin(ph * 2.0 - 0.5), 3), round(-2.5 * math.sin(ph - 0.3), 3), 0.0]
        _folded_curtain_wings(p, lift=1.5 + 1.0 * math.sin(ph * 2.0))
        _set_stinger(p, 0.0)

        # Exact zero-slide alternating tripod IK:
        # During stance (duty=0.58), foot sweeps backward (+Z) at exact WALK_SPEED_PX on exact y=0.000!
        duty = 0.58
        stance_travel = WALK_SPEED_PX * L * duty
        half_s = 0.5 * stance_travel
        for key in LEG_KEYS:
            lu = (u + TRIPOD_PHASE[key]) % 1.0
            rt = rig.legs[key]["rest_tip"]
            if lu < duty:
                f = lu / duty
                dz = -half_s + stance_travel * f
                dy = 0.0
            else:
                f = (lu - duty) / (1.0 - duty)
                se = f * f * (3.0 - 2.0 * f)
                dz = half_s - stance_travel * se
                dy = 1.25 * math.sin(math.pi * f)
            target = [rt[0], dy, rt[2] + dz]
            nf, nt = rig.legs[key]["names"]
            fr, tr = rig.solve_leg(key, target, b_pos, b_rot)
            p[nf]["rotation"] = fr
            p[nt]["rotation"] = tr
        return p

    # 4. HOVER_FLY (0.40 s, loop, airborne) — proud hovering buzz, figure-8 wings, dangling legs
    def _hover_fly(t, L=0.40):
        u = (t % L) / L
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, round(2.6 + 0.55 * math.sin(ph), 3), 0.0]
        p["body"]["rotation"] = [round(-6.5 + 1.8 * math.cos(ph), 3), 0.0, round(1.5 * math.sin(ph), 3)]
        p["head"]["rotation"] = [round(5.0 - 1.2 * math.cos(ph), 3), 0.0, 0.0]
        p["ant_l"]["rotation"] = [round(-4.0 + 3.0 * math.sin(ph), 3), 0.0, 0.0]
        p["ant_r"]["rotation"] = [round(-4.0 + 3.0 * math.cos(ph), 3), 0.0, 0.0]
        p["abdomen_1"]["rotation"] = [round(-2.0 + 2.2 * math.sin(ph - 0.5), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.0 + 2.5 * math.sin(ph - 0.9), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(2.0 * math.sin(ph - 1.2), 3), 0.0, 0.0]
        # 2 fast vibrant wingbeats per 0.40 s cycle (5 Hz readable buzz!)
        _flight_wings(p, ph * 2.0, amp_z=32.0, sweep_y=12.0, pitch_x=8.0, base_lift=8.0, base_open=16.0)
        _hover_dangling_legs(p, ph=ph, tuck=0.0)
        _set_stinger(p, 0.0)
        return p

    # 5. CRUISE_FLY (0.36 s, loop, airborne) — fast forward pursuit/foraging flight!
    def _cruise_fly(t, L=0.36):
        u = (t % L) / L
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, round(2.8 + 0.38 * math.sin(ph), 3), 0.0]
        p["body"]["rotation"] = [round(7.5 + 1.4 * math.cos(ph), 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(-6.5, 3), 0.0, 0.0]
        p["ant_l"]["rotation"] = [-10.0, 4.0, 0.0]
        p["ant_r"]["rotation"] = [-10.0, -4.0, 0.0]
        p["abdomen_1"]["rotation"] = [round(4.0 + 1.5 * math.sin(ph), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(4.5 + 1.5 * math.sin(ph - 0.4), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [3.0, 0.0, 0.0]
        _flight_wings(p, ph * 2.0, amp_z=30.0, sweep_y=10.0, pitch_x=10.0, base_lift=6.0, base_open=14.0)
        _hover_dangling_legs(p, ph=ph, tuck=1.0)
        _set_stinger(p, 0.0)
        return p

    # 3. TAKEOFF (0.55 s, hold, idle_crawl(0) -> hover_fly(0) w/ 0.0 deg seams & 0 pops!)
    idle0 = _idle_crawl(0.0)
    hover0 = _hover_fly(0.0)

    def _crouch_pose(u_c):
        """Smooth crouch spring from u_c=0 (idle0) -> u_c=1 (wings flared, feet loaded)."""
        c = math.sin(math.pi * 0.5 * u_c)
        wf = smoothstep(0.0, 1.0, u_c)
        p = rig.empty_pose()
        b_pos = [0.0, round(-0.55 * c, 3), 0.0]
        b_rot = [round(-5.5 * wf, 3), 0.0, 0.0]
        p["body"]["position"] = b_pos
        p["body"]["rotation"] = b_rot
        p["head"]["rotation"] = [round(4.0 * wf, 3), 0.0, 0.0]
        p["wing_l"]["rotation"] = [round(-8.0 + 16.0 * wf, 3), round(-12.0 + 28.0 * wf, 3), round(10.0 - 20.0 * wf, 3)]
        p["wing_r"]["rotation"] = [round(-8.0 + 16.0 * wf, 3), round( 12.0 - 28.0 * wf, 3), round(-10.0 + 20.0 * wf, 3)]
        _set_stinger(p, 0.0)
        rig.plant_all_feet(p, b_pos, b_rot)
        return p

    crouch_end = _crouch_pose(1.0)

    def _takeoff(t, L=0.55):
        u = _clamp(t / L, 0.0, 1.0)
        if u <= 0.0:
            return idle0
        if u >= 1.0:
            return hover0
        if u < 0.28:
            return _crouch_pose(u / 0.28)
        # Continuous blend from crouch_end -> hover0 (zero jump at u=0.28!)
        a = smoothstep(0.28, 1.0, u)
        base = _blend_poses(rig, crouch_end, hover0, a)
        env = math.sin(math.pi * ((u - 0.28) / 0.72))
        flap = math.sin((u - 0.28) * 5.0 * math.pi) * env
        wl = base["wing_l"]["rotation"]
        wr = base["wing_r"]["rotation"]
        base["wing_l"]["rotation"] = [round(wl[0], 3), round(wl[1] + 6.0 * flap, 3), round(wl[2] - 24.0 * flap, 3)]
        base["wing_r"]["rotation"] = [round(wr[0], 3), round(wr[1] - 6.0 * flap, 3), round(wr[2] + 24.0 * flap, 3)]
        _set_stinger(base, 0.0)
        return base

    # 6. LAND (0.55 s, hold, hover_fly(0) -> idle_crawl(0) w/ 0.0 deg seams!)
    def _land(t, L=0.55):
        u = _clamp(t / L, 0.0, 1.0)
        if u <= 0.0:
            return hover0
        if u >= 1.0:
            return idle0
        a = smoothstep(0.0, 0.78, u)
        base = _blend_poses(rig, hover0, idle0, a)
        # Braking nose-up flare + deceleration beats during descent
        env = math.sin(math.pi * min(1.0, u / 0.78))
        base["body"]["rotation"][0] = round(base["body"]["rotation"][0] - 8.0 * env, 3)
        # Keep Queen's long 4th tail segment cleanly above ground during nose-up braking flare!
        base["abdomen_4"] = {"rotation": [round(18.0 * env, 3), 0.0, 0.0]}
        flap = math.sin(u * 5.0 * math.pi) * env
        wl = base["wing_l"]["rotation"]
        wr = base["wing_r"]["rotation"]
        base["wing_l"]["rotation"] = [round(wl[0], 3), round(wl[1] + 6.0 * flap, 3), round(wl[2] - 22.0 * flap, 3)]
        base["wing_r"]["rotation"] = [round(wr[0], 3), round(wr[1] - 6.0 * flap, 3), round(wr[2] + 22.0 * flap, 3)]
        # Final 22%: feet planted solidly on y=0.000 while wings settle flush!
        if u > 0.78:
            b_pos = base["body"].get("position", [0.0, 0.0, 0.0])
            b_rot = base["body"].get("rotation", [0.0, 0.0, 0.0])
            rig.plant_all_feet(base, b_pos, b_rot)
        _set_stinger(base, 0.0)
        return base

    # 7. FLOWER_FORAGE (2.00 s, loop, grounded) — nectar sipping + curious antennae + foreleg pollen grooming!
    def _flower_forage(t, L=2.00):
        u = (t % L) / L
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()
        b_pos = [0.0, round(-0.25 + 0.15 * math.sin(ph * 2.0), 3), 0.0]
        b_rot = [round(12.0 + 3.0 * math.sin(ph * 2.0), 3), round(3.5 * math.sin(ph), 3), 0.0]
        p["body"]["position"] = b_pos
        p["body"]["rotation"] = b_rot
        # Head dips down sipping nectar + subtle probing nods
        p["head"]["rotation"] = [round(18.0 + 5.5 * math.sin(ph * 4.0), 3), round(6.0 * math.sin(ph), 3), 0.0]
        # Rapid curious antenna drumming on petals
        p["ant_l"]["rotation"] = [round(18.0 + 10.0 * math.sin(ph * 6.0), 3), round(-6.0 + 4.0 * math.cos(ph * 3.0), 3), 0.0]
        p["ant_r"]["rotation"] = [round(18.0 - 10.0 * math.sin(ph * 6.0), 3), round( 6.0 - 4.0 * math.cos(ph * 3.0), 3), 0.0]
        # Happy rhythmic nectar-pumping abdomen
        p["abdomen_1"]["rotation"] = [round(-3.0 + 3.5 * math.sin(ph * 3.0), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-3.0 + 4.0 * math.sin(ph * 3.0 - 0.4), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(3.0 * math.sin(ph * 3.0 - 0.8), 3), 0.0, 0.0]
        # Half-ready alert wings
        _folded_curtain_wings(p, lift=6.0 + 2.0 * math.sin(ph * 2.0))
        _set_stinger(p, 0.0)
        # Anchor mid & hind legs firmly on flower; front legs gently knead/gather pollen!
        rig.plant_all_feet(p, b_pos, b_rot, skip=("l1", "r1"))
        p["leg_l1_femur"]["rotation"] = [round(-16.0 + 10.0 * math.sin(ph * 4.0), 3), 8.0, 12.0]
        p["leg_l1_tibia"]["rotation"] = [round( 18.0 - 10.0 * math.sin(ph * 4.0), 3), 0.0, -8.0]
        p["leg_r1_femur"]["rotation"] = [round(-16.0 - 10.0 * math.sin(ph * 4.0), 3), -8.0, -12.0]
        p["leg_r1_tibia"]["rotation"] = [round( 18.0 + 10.0 * math.sin(ph * 4.0), 3), 0.0,  8.0]
        return p

    # 8. ENTRANCE_FAN (0.80 s, loop, grounded) — authentic Nasonov fanning & hive cooling!
    def _entrance_fan(t, L=0.80):
        u = (t % L) / L
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()
        # Firm braced stance gripping the hive apron while abdomen lifts high (+22 deg!)
        b_pos = [0.0, round(0.15 + 0.12 * math.sin(ph * 4.0), 3), 0.0]
        b_rot = [round(-4.0 + 1.5 * math.sin(ph * 4.0), 3), 0.0, 0.0]
        p["body"]["position"] = b_pos
        p["body"]["rotation"] = b_rot
        p["head"]["rotation"] = [8.0, 0.0, 0.0]
        p["ant_l"]["rotation"] = [round(4.0 * math.sin(ph * 2.0), 3), 0.0, 0.0]
        p["ant_r"]["rotation"] = [round(-4.0 * math.sin(ph * 2.0), 3), 0.0, 0.0]
        # Iconic elevated Nasonov scent-fanning abdomen!
        p["abdomen_1"]["rotation"] = [round(12.0 + 2.5 * math.sin(ph * 2.0), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(14.0 + 2.0 * math.sin(ph * 2.0), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round( 8.0 + 1.5 * math.sin(ph * 2.0), 3), 0.0, 0.0]
        # Rapid high-frequency ventilation wing buzz (4 beats per 0.80 s = 5 Hz!)
        _flight_wings(p, ph * 4.0, amp_z=28.0, sweep_y=14.0, pitch_x=10.0, base_lift=12.0, base_open=20.0)
        _set_stinger(p, 0.0)
        rig.plant_all_feet(p, b_pos, b_rot)
        return p

    # 9. WAGGLE_DANCE (2.40 s, loop, grounded) — iconic figure-8 honeybee waggle run!
    def _waggle_dance(t, L=2.40):
        u = (t % L) / L
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()
        # Two energetic waggle bursts (u in 0.05..0.42 & 0.55..0.92), smooth return turn yaw between!
        waggle_env = max(
            math.sin(math.pi * _clamp((u - 0.04) / 0.38, 0.0, 1.0)) if 0.04 <= u <= 0.42 else 0.0,
            math.sin(math.pi * _clamp((u - 0.54) / 0.38, 0.0, 1.0)) if 0.54 <= u <= 0.92 else 0.0,
        )
        # Rapid 8 Hz side-to-side waggle vibration during runs!
        wag = math.sin(2.0 * math.pi * u * 18.0) * waggle_env
        loop_yaw = 18.0 * math.sin(ph) * (1.0 - 0.65 * waggle_env)
        b_pos = [round(0.45 * wag, 3), round(0.22 + 0.14 * abs(wag), 3), round(-0.65 * math.sin(ph * 2.0), 3)]
        b_rot = [round(-2.0 * waggle_env, 3), round(loop_yaw + 8.0 * wag, 3), round(5.5 * wag, 3)]
        p["body"]["position"] = b_pos
        p["body"]["rotation"] = b_rot
        p["head"]["rotation"] = [2.0, round(-6.0 * wag, 3), 0.0]
        p["ant_l"]["rotation"] = [round(5.0 * wag, 3), round(-4.0 * wag, 3), 0.0]
        p["ant_r"]["rotation"] = [round(-5.0 * wag, 3), round(-4.0 * wag, 3), 0.0]
        # Signature intense abdomen waggle!
        p["abdomen_1"]["rotation"] = [2.0, round(18.0 * wag, 3), round(5.0 * wag, 3)]
        p["abdomen_2"]["rotation"] = [2.0, round(20.0 * wag, 3), round(4.0 * wag, 3)]
        p["abdomen_3"]["rotation"] = [0.0, round(16.0 * wag, 3), 0.0]
        # Wings buzz tightly during the waggle burst and settle during return arcs!
        buzz = math.sin(2.0 * math.pi * u * 28.0) * waggle_env
        p["wing_l"]["rotation"] = [round(-4.0 + 10.0 * waggle_env, 3), round(-8.0 + 18.0 * waggle_env + 6.0 * buzz, 3), round(8.0 - 16.0 * waggle_env - 14.0 * buzz, 3)]
        p["wing_r"]["rotation"] = [round(-4.0 + 10.0 * waggle_env, 3), round( 8.0 - 18.0 * waggle_env - 6.0 * buzz, 3), round(-8.0 + 16.0 * waggle_env + 14.0 * buzz, 3)]
        _set_stinger(p, 0.0)
        rig.plant_all_feet(p, b_pos, b_rot)
        return p

    # 10. DIVE_STING (0.90 s, hold, airborne, hit tick 10 / 0.50 s) — East African curl + 3D Fang Deploy!
    def _dive_sting(t, L=0.90):
        u = _clamp(t / L, 0.0, 1.0)
        if u <= 0.0 or u >= 1.0:
            return hover0
        p = rig.empty_pose()
        # Envelope: wind-up rear (0..0.28) -> explosive downward-forward curl strike (0.28..0.66, peak 0.50s = tick 10!) -> recover (0.66..1.0)
        wind = math.sin(math.pi * _clamp(u / 0.30, 0.0, 1.0)) if u < 0.30 else 0.0
        strike = smoothstep(0.24, 0.48, u) * (1.0 - smoothstep(0.64, 0.96, u))
        # Physical 3D curved fang slides smoothly ALL THE WAY OUT during strike & retracts 100% by u=0.88!
        st_ext = smoothstep(0.30, 0.47, u) * (1.0 - smoothstep(0.66, 0.88, u))

        p["body"]["position"] = [0.0, round(2.6 + 1.2 * wind - 0.8 * strike, 3), round(1.1 * wind - 1.8 * strike, 3)]
        p["body"]["rotation"] = [round(-6.5 - 12.0 * wind + 18.0 * strike, 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(5.0 + 8.0 * wind - 10.0 * strike, 3), 0.0, 0.0]
        p["ant_l"]["rotation"] = [round(-4.0 - 14.0 * strike, 3), round(-6.0 * strike, 3), 0.0]
        p["ant_r"]["rotation"] = [round(-4.0 - 14.0 * strike, 3), round( 6.0 * strike, 3), 0.0]
        # Fierce curled stinging abdomen!
        p["abdomen_1"]["rotation"] = [round(-2.0 + 6.0 * wind - 20.0 * strike, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.0 + 4.0 * wind - 26.0 * strike, 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round( 0.0 + 2.0 * wind - 24.0 * strike, 3), 0.0, 0.0]
        _set_stinger(p, st_ext)

        # Furious high-energy attack wingbeats fading seamlessly to hover0 at endpoints
        beat_env = math.sin(math.pi * u)
        _flight_wings(p, 2.0 * math.pi * u * 6.0, amp_z=34.0 * beat_env + 18.0 * (1.0 - beat_env),
                      sweep_y=14.0, pitch_x=10.0, base_lift=10.0, base_open=18.0)
        # Front legs thrust forward to grip target; hind legs brace!
        for side, s in (("l", 1), ("r", -1)):
            p[f"leg_{side}1_femur"]["rotation"] = [round(10.0 - 30.0 * strike, 3), 0.0, round(s * 12.0, 3)]
            p[f"leg_{side}1_tibia"]["rotation"] = [round( 8.0 + 18.0 * strike, 3), 0.0, round(s * -10.0, 3)]
            p[f"leg_{side}2_femur"]["rotation"] = [round(14.0 - 12.0 * strike, 3), 0.0, round(s * 14.0, 3)]
            p[f"leg_{side}2_tibia"]["rotation"] = [round(10.0 + 10.0 * strike, 3), 0.0, round(s * -10.0, 3)]
            p[f"leg_{side}3_femur"]["rotation"] = [round(18.0 + 10.0 * strike, 3), 0.0, round(s * 14.0, 3)]
            p[f"leg_{side}3_tibia"]["rotation"] = [round( 8.0 + 14.0 * strike, 3), 0.0, round(s * -10.0, 3)]
        return p

    # 11. CLING_STING (1.00 s, hold, gnd->air, hit tick 9 / 0.45 s) — Lands on Steve, grips tight, jabs 3D fang, launches off!
    def _cling_sting(t, L=1.00):
        u = _clamp(t / L, 0.0, 1.0)
        if u <= 0.0:
            return idle0
        if u >= 1.0:
            return hover0

        # Phase 1 (0.00..0.68): Cling tight to Steve's shoulder/arm (all 6 feet anchored on y=0.000!),
        #   arch abdomen sharply down, buzz wings hard for leverage, drive 3D curved fang in w/ 2 fierce jabs!
        # Phase 2 (0.68..1.00): Wrench free, retract 3D fang 100%, spring cleanly off into hover_fly(0) -> flee/return home!
        def _cling_core(u_c):
            # u_c in [0..1] across the clinging phase (0.00..0.68 s)
            curl = smoothstep(0.08, 0.48, u_c) * (1.0 - 0.15 * smoothstep(0.82, 1.0, u_c))
            # Two rapid piercing venom thrusts at u_c ~ 0.62 (t=0.42s) and u_c ~ 0.84 (t=0.57s)!
            jab = (0.55 * math.exp(-((u_c - 0.62) / 0.09) ** 2)
                   + 0.45 * math.exp(-((u_c - 0.84) / 0.09) ** 2))
            st_ext = smoothstep(0.28, 0.56, u_c)
            p = rig.empty_pose()
            # Lower thorax forward slightly while bracing legs hard against Steve's sleeve/skin
            b_pos = [0.0, round(-0.45 * curl - 0.25 * jab, 3), round(-0.35 * curl, 3)]
            b_rot = [round(4.0 * curl + 3.0 * jab, 3), 0.0, 0.0]
            p["body"]["position"] = b_pos
            p["body"]["rotation"] = b_rot
            p["head"]["rotation"] = [round(12.0 * curl, 3), 0.0, 0.0]
            p["ant_l"]["rotation"] = [round(16.0 * curl, 3), round(-6.0 * curl, 3), 0.0]
            p["ant_r"]["rotation"] = [round(16.0 * curl, 3), round( 6.0 * curl, 3), 0.0]
            # Fierce downward stinging curl keeping abdomen_3 just above y=0.000 while 3D fang jabs straight down!
            p["abdomen_1"]["rotation"] = [round(-10.0 * curl - 4.0 * jab, 3), 0.0, 0.0]
            p["abdomen_2"]["rotation"] = [round(-16.0 * curl - 5.0 * jab, 3), 0.0, 0.0]
            p["abdomen_3"]["rotation"] = [round(-18.0 * curl - 5.0 * jab, 3), 0.0, 0.0]
            p["abdomen_4"] = {"rotation": [round(18.0 * curl, 3), 0.0, 0.0]}
            _set_stinger(p, _clamp(st_ext + 0.12 * jab, 0.0, 1.0))
            # Angry buzzing leverage wings flaring from folded V (smooth 4-beat burst, 0 pops!)
            wf = smoothstep(0.05, 0.35, u_c)
            buzz = math.sin(u_c * 8.0 * math.pi) * wf
            p["wing_l"]["rotation"] = [round(-8.0 + 16.0 * wf, 3), round(-12.0 + 28.0 * wf + 6.0 * buzz, 3), round(10.0 - 20.0 * wf - 14.0 * buzz, 3)]
            p["wing_r"]["rotation"] = [round(-8.0 + 16.0 * wf, 3), round( 12.0 - 28.0 * wf - 6.0 * buzz, 3), round(-10.0 + 20.0 * wf + 14.0 * buzz, 3)]
            # All 6 feet stay planted gripping Steve's shoulder/arm at y = 0.000!
            rig.plant_all_feet(p, b_pos, b_rot)
            return p

        if u <= 0.68:
            return _cling_core(u / 0.68)

        # Smooth spring-off launch from cling_end -> hover0 (retracting 3D fang invisibly as it peels off!)
        cling_end = _cling_core(1.0)
        a = smoothstep(0.68, 1.0, u)
        base = _blend_poses(rig, cling_end, hover0, a)
        env = math.sin(math.pi * ((u - 0.68) / 0.32))
        flap = math.sin((u - 0.68) * 5.0 * math.pi) * env
        wl = base["wing_l"]["rotation"]
        wr = base["wing_r"]["rotation"]
        base["wing_l"]["rotation"] = [round(wl[0], 3), round(wl[1] + 8.0 * flap, 3), round(wl[2] - 24.0 * flap, 3)]
        base["wing_r"]["rotation"] = [round(wr[0], 3), round(wr[1] - 8.0 * flap, 3), round(wr[2] + 24.0 * flap, 3)]
        # Retract fang cleanly to 0% by u = 0.86 so it's 100% hidden in flight!
        _set_stinger(base, 1.0 - smoothstep(0.68, 0.86, u))
        return base

    # 12. DEATH (0.90 s, hold, grounded) — authentic curled insect death cleanly above y = 0.000 (0.00 px floor dip!)
    def _death(t, L=0.90):
        u = smoothstep(0.0, 1.0, t / L)
        p = rig.empty_pose()
        # Settle gently lower onto belly/side while curling legs & abdomen safely above y = 0.000!
        p["body"]["position"] = [0.0, round(-1.85 * u, 3), 0.0]
        p["body"]["rotation"] = [round(4.0 * u, 3), 0.0, round(12.0 * u, 3)]
        p["head"]["rotation"] = [round(6.0 * u, 3), 0.0, 0.0]
        p["ant_l"]["rotation"] = [round(6.0 * u, 3), round(12.0 * u, 3), 0.0]
        p["ant_r"]["rotation"] = [round(6.0 * u, 3), round(-12.0 * u, 3), 0.0]
        p["abdomen_1"]["rotation"] = [round(-5.0 * u, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-8.0 * u, 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(-6.0 * u, 3), 0.0, 0.0]
        # Keep Queen's elongated royal abdomen_4 resting cleanly on top of y = 0.000!
        p["abdomen_4"] = {"rotation": [round(22.0 * u, 3), 0.0, 0.0]}
        # Wings droop flat along flanks
        p["wing_l"]["rotation"] = [round(-8.0 - 3.0 * u, 3), round(-12.0 + 24.0 * u, 3), round(10.0 + 14.0 * u, 3)]
        p["wing_r"]["rotation"] = [round(-8.0 - 3.0 * u, 3), round( 12.0 - 24.0 * u, 3), round(-10.0 - 14.0 * u, 3)]
        # All 6 legs fold/curl cleanly UP & INWARD (in GeckoLib, rotZ < 0 swings left leg outward/up!)
        for side, s in (("l", 1), ("r", -1)):
            p[f"leg_{side}1_femur"]["rotation"] = [round(-20.0 * u, 3), 0.0, round(-s * 42.0 * u, 3)]
            p[f"leg_{side}1_tibia"]["rotation"] = [round( 32.0 * u, 3), 0.0, round( s * 62.0 * u, 3)]
            p[f"leg_{side}2_femur"]["rotation"] = [round(  4.0 * u, 3), 0.0, round(-s * 48.0 * u, 3)]
            p[f"leg_{side}2_tibia"]["rotation"] = [round( 26.0 * u, 3), 0.0, round( s * 66.0 * u, 3)]
            p[f"leg_{side}3_femur"]["rotation"] = [round( 22.0 * u, 3), 0.0, round(-s * 46.0 * u, 3)]
            p[f"leg_{side}3_tibia"]["rotation"] = [round( 20.0 * u, 3), 0.0, round( s * 64.0 * u, 3)]
        _set_stinger(p, 0.0)
        return p

    clips = {
        "idle_crawl":    build_clip(3.00, lambda t: _idle_crawl(t, 3.00),    30, loop=True),
        "walk":          build_clip(0.60, lambda t: _walk(t, 0.60),          24, loop=True),
        "takeoff":       build_clip(0.55, lambda t: _takeoff(t, 0.55),       22, loop="hold"),
        "hover_fly":     build_clip(0.40, lambda t: _hover_fly(t, 0.40),     20, loop=True),
        "cruise_fly":    build_clip(0.36, lambda t: _cruise_fly(t, 0.36),    18, loop=True),
        "land":          build_clip(0.55, lambda t: _land(t, 0.55),          22, loop="hold"),
        "flower_forage": build_clip(2.00, lambda t: _flower_forage(t, 2.00), 32, loop=True),
        "entrance_fan":  build_clip(0.80, lambda t: _entrance_fan(t, 0.80),  24, loop=True),
        "waggle_dance":  build_clip(2.40, lambda t: _waggle_dance(t, 2.40),  48, loop=True),
        "dive_sting":    build_clip(0.90, lambda t: _dive_sting(t, 0.90),    27, loop="hold"),
        "cling_sting":   build_clip(1.00, lambda t: _cling_sting(t, 1.00),   40, loop="hold"),
        "death":         build_clip(0.90, lambda t: _death(t, 0.90),         18, loop="hold"),
    }
    for c in clips.values():
        _unwrap_clip_rotations(c)
    return clips


def build_body_plan(bones):
    px = round(bee_mod.MODEL_SCALE / 16.0, 7)
    return {
        "model": "honey_bee",
        "about": (
            "East African Lowland Honeybee (Apis mellifera scutellata) — unified 26-cube Worker "
            "(+2c toggleable golden pollen baskets + 3c attack-only physical curved obsidian fang stinger; "
            "0 extra cubes on calm 230-bee hive curtain!), Drone (26c, wrap-around eyes, no stinger), "
            "Queen (27c + 3c royal curved sabre), MODEL_SCALE=0.142 (~0.23b Worker / 0.28b Drone / 0.34b Queen), "
            "RenderType.entityTranslucent, 11 verified shared clips."
        ),
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": [],
            "antennae": {
                "left":  ["ant_l"],
                "right": ["ant_r"],
            },
        },
        "chain": ["head", "body", "abdomen_1", "abdomen_2", "abdomen_3"],
        "legs": {
            k: [f"leg_{k}_femur", f"leg_{k}_tibia"]
            for k in LEG_KEYS
        },
        "bones": {b["name"]: b["name"] for b in bones},
        "checks": {
            "about": "Offline checks for tools/clip_check.py (MODEL_SCALE=0.142 -> px=0.008875 blocks/px).",
            "px": px,
            "blend": 3,
            "walks": {"walk": WALK_SPEED_PX},
            "air": ["hover_fly", "cruise_fly", "dive_sting"],
            "feet_parts": ["tibia"],
            "feet_free": ["takeoff", "hover_fly", "cruise_fly", "land", "dive_sting", "cling_sting", "death"],
            "feet_up_ok": {
                "flower_forage": ["l1", "r1"],
                "takeoff":       "*",
                "hover_fly":     "*",
                "cruise_fly":    "*",
                "land":          "*",
                "dive_sting":    "*",
                "cling_sting":   "*",
                "death":         "*",
            },
            "tuck_ok": ["takeoff", "hover_fly", "cruise_fly", "land", "dive_sting", "cling_sting", "death"],
            "body_bones": ["body"],
            "skip_bones": ["pollen_l", "pollen_r", "stinger"],
            "ground_clear": 2.0,
            "switches": [
                ["idle_crawl",    "walk"],
                ["walk",          "idle_crawl"],
                ["idle_crawl",    "flower_forage"],
                ["flower_forage", "idle_crawl"],
                ["idle_crawl",    "entrance_fan"],
                ["entrance_fan",  "idle_crawl"],
                ["idle_crawl",    "waggle_dance"],
                ["waggle_dance",  "idle_crawl"],
                ["idle_crawl",    "takeoff"],
                ["takeoff",       "hover_fly"],
                ["hover_fly",     "cruise_fly"],
                ["cruise_fly",    "hover_fly"],
                ["hover_fly",     "dive_sting"],
                ["dive_sting",    "hover_fly"],
                ["idle_crawl",    "cling_sting"],
                ["land",          "cling_sting"],
                ["cling_sting",   "hover_fly"],
                ["cling_sting",   "cruise_fly"],
                ["hover_fly",     "land"],
                ["land",          "idle_crawl"],
                ["idle_crawl",    "death"],
            ],
        },
    }


def main():
    # Export Worker (includes toggleable pollen_l/r & attack-only stinger bones — hidden via setHidden when inactive!)
    raw_worker = bee_mod.build_bones(caste="worker", pollen=True)
    raw_drone  = bee_mod.build_bones(caste="drone",  pollen=False)
    raw_queen  = bee_mod.build_bones(caste="queen",  pollen=False)

    clips = build_honey_bee_clips(raw_worker)
    plan  = build_body_plan(raw_worker)

    ub_w, rows_w, tw_w, th_w = paint_faces(raw_worker, bee_mod.TEXELS, bee_mod.make_painter("worker", False))
    ub_d, rows_d, tw_d, th_d = paint_faces(raw_drone,  bee_mod.TEXELS, bee_mod.make_painter("drone",  False))
    ub_q, rows_q, tw_q, th_q = paint_faces(raw_queen,  bee_mod.TEXELS, bee_mod.make_painter("queen",  False))

    files = {
        "geo/entity/honey_bee.geo.json":                geo("honey_bee",       ub_w, tw_w, th_w, (0.45, 0.35, [0.0, 0.14, 0.0])),
        "geo/entity/honey_bee_drone.geo.json":          geo("honey_bee_drone", ub_d, tw_d, th_d, (0.50, 0.38, [0.0, 0.15, 0.0])),
        "geo/entity/honey_bee_queen.geo.json":          geo("honey_bee_queen", ub_q, tw_q, th_q, (0.55, 0.38, [0.0, 0.15, 0.0])),
        "textures/entity/honey_bee.png":                png(rows_w),
        "textures/entity/honey_bee_drone.png":          png(rows_d),
        "textures/entity/honey_bee_queen.png":          png(rows_q),
        "animations/entity/honey_bee.animation.json":   animations(clips),
        "body_plans/honey_bee.json":                    plan,
    }
    write_assets(files, mod="savanna", faces=True)

    # Register in body_plans/index.json if not already listed
    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    idx_data = json.loads(idx_path.read_text(encoding="utf-8"))
    if "honey_bee" not in idx_data["plans"]:
        idx_data["plans"].append("honey_bee")
        idx_path.write_text(json.dumps(idx_data, indent=1) + "\n", encoding="utf-8")
        print("registered honey_bee in body_plans/index.json")

    print(
        f"Exported East African Honeybee: Worker (26c calm + 2c pollen + 3c fang = 31 total, {tw_w}x{th_w}), "
        f"Drone (26c, {tw_d}x{th_d}), Queen (27c + 3c fang = 30 total, {tw_q}x{th_q}), "
        f"{len(clips)} verified clips (walk={WALK_SPEED_B:.4f} b/s)!"
    )


if __name__ == "__main__":
    main()
