"""African Lion Pride (Panthera leo) Bespoke Animation & BlockMoves Engine.

Parameterized directly by each pride member's measured bone pivots (Male Lion / Kalahari, Lioness, Lion Cub) so
every clip uses exact analytical IK (2-bone forelegs + 3-segment digitigrade hind legs), 2nd-order damped spring
physics (`secondary_lag`) for living mane & tufted tail inertia, living pupil micro-glances & blinks, and zero
ground/body/switch clipping.

Clip Suite (18 Core & Character Clips + 2 BlockMoves = 20 clips per pride member):
  Locomotion:  idle, walk, stalk, trot, gallop
  Action:      roar, bite, swipe, pounce
  Posture:     sit_down, sit, sit_up, rest_down, rest, rest_up
  Life:        groom, drink, death
  BlockMoves:  step_up_1000, step_down_1000
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import (  # noqa: E402
    aim, clip, euler, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub,
)
from motion_kit import (  # noqa: E402
    TurnPath, TurnSteps, arc_note, digitigrade_leg, ease, foot_at, on_path, path_note, pulse, quadruped_gait, ramp,
    secondary_lag, stage_note, stage_to_world, surface_target, travel, two_bone, world_to_stage,
)


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def _kscal(t, keys):
    """Smoothstep-eased scalar keyframe sampler: keys = ((t0, v0), (t1, v1), ...)."""
    if t <= keys[0][0]:
        return keys[0][1]
    for i in range(len(keys) - 1):
        t0, v0 = keys[i]
        t1, v1 = keys[i + 1]
        if t <= t1:
            u = ease((t - t0) / max(1e-6, t1 - t0))
            return v0 + (v1 - v0) * u
    return keys[-1][1]


def _kvec(t, keys):
    """Smoothstep-eased 3-vector keyframe sampler: keys = ((t0, [x,y,z]), ...)."""
    if t <= keys[0][0]:
        return list(keys[0][1])
    for i in range(len(keys) - 1):
        t0, v0 = keys[i]
        t1, v1 = keys[i + 1]
        if t <= t1:
            u = ease((t - t0) / max(1e-6, t1 - t0))
            return [v0[k] + (v1[k] - v0[k]) * u for k in range(3)]
    return list(keys[-1][1])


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


class LionRig:
    """Exact pivot measurements & analytical FK/IK solver for any Lion Pride member (Male, Lioness, Cub)."""

    def __init__(self, raw_bones, kind="male"):
        self.kind = kind
        self.by_name = {b["name"]: b for b in raw_bones}
        self.has_mane = "mane_crown" in self.by_name
        self.piv = {b["name"]: list(b["pivot"]) for b in raw_bones}
        self.parent = {b["name"]: b.get("parent") for b in raw_bones}

        self.fore = {}
        for tag, side in (("fl", 1), ("fr", -1)):
            sh = self.piv[f"leg_{tag}_1"]
            el = self.piv[f"leg_{tag}_2"]
            wr = self.piv[f"leg_{tag}_paw"]
            self.fore[tag] = {
                "side": side,
                "sh": sh, "el": el, "wr": wr,
                "v1": vsub(el, sh), "v2": vsub(wr, el),
                "l1": vlen(vsub(el, sh)), "l2": vlen(vsub(wr, el)),
                "rest_y": wr[1],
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
                "side": side,
                "hp": hp, "kn": kn, "hk": hk, "an": an,
                "v1": vsub(kn, hp), "v2": vsub(hk, kn), "v3": v3,
                "l1": vlen(vsub(kn, hp)), "l2": vlen(vsub(hk, kn)), "l3": vlen(v3),
                "rest_hock": rest_hock,
                "rest_y": an[1],
            }
        self.sc = self.piv["chest"][1] / 19.0
        self.trunk_len = abs(self.fore["fl"]["sh"][2] - self.hind["bl"]["hp"][2])
        # Front-most cube edge below 16.5 px (what can meet a 1-block step face!)
        low_zs = [c["origin"][2] for b in raw_bones for c in b.get("cubes", []) if c["origin"][1] < 16.5]
        self.low_front_z = min(low_zs) if low_zs else -20.0

    def fk_world(self, pose, target_bones=("root", "body", "chest", "waist", "hips", "neck", "head")):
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

    def solve_legs(self, pose, targets):
        """Hybrid Planted-IK / Airborne-Direct-FK solver for 2-bone forelegs and 3-bone digitigrade hind legs.

        Each leg spec may provide:
          - Ground/world IK target: {"pos": [x,y,z], "toe": deg, "pole": [x,y,z], ...}
          - Direct FK override:     {"fk": (r1, r2, rp)} (or (r1, r2, r3, rp) for hind)
          - Smooth phase blend:     {"pos": ..., "fk": ..., "fk_blend": 0.0..1.0}
        """
        mats, origs = self.fk_world(pose, ("root", "body", "chest", "waist", "hips"))
        m_chest, m_hips = mats["chest"], mats["hips"]
        mt_chest, mt_hips = transpose(m_chest), transpose(m_hips)

        for tag in ("fl", "fr"):
            f = self.fore[tag]
            spec = targets.get(tag, {})
            fk = spec.get("fk")
            fb = spec.get("fk_blend", 1.0 if (fk is not None and "pos" not in spec) else 0.0)
            if fk is not None and fb >= 0.999:
                pose[f"leg_{tag}_1"] = {"rotation": list(fk[0])}
                pose[f"leg_{tag}_2"] = {"rotation": list(fk[1])}
                pose[f"leg_{tag}_paw"] = {"rotation": list(fk[2])}
                continue
            sh_w = self.world_pt(mats, origs, "chest", f["sh"])
            wr_w = list(spec.get("pos", f["wr"]))
            pole = spec.get("pole", [f["side"] * 0.28, 0.0, 1.0])
            el_w, wr_eff, _ = two_bone(sh_w, f["l1"], f["l2"], wr_w, pole, reach=0.985)
            r1 = rot(aim(f["v1"], mat_vec(mt_chest, vsub(el_w, sh_w))))
            m1_w = mat_mul(m_chest, euler(r1))
            r2 = rot(aim(f["v2"], mat_vec(transpose(m1_w), vsub(wr_eff, el_w))))
            m2_w = mat_mul(m1_w, euler(r2))
            if "paw_local" in spec:
                pl = spec["paw_local"]
                pb = spec.get("paw_blend", 1.0)
                if pb >= 0.999:
                    rp = list(pl)
                else:
                    paw_w = euler([spec.get("toe", 0.0), spec.get("paw_yaw", 0.0), spec.get("paw_roll", 0.0)])
                    rg = rot(mat_mul(transpose(m2_w), paw_w))
                    rp = _lerp_deg(rg, pl, pb)
            else:
                paw_w = euler([spec.get("toe", 0.0), spec.get("paw_yaw", 0.0), spec.get("paw_roll", 0.0)])
                rp = rot(mat_mul(transpose(m2_w), paw_w))
            if fk is not None and fb > 1e-4:
                r1 = _lerp_deg(r1, fk[0], fb)
                r2 = _lerp_deg(r2, fk[1], fb)
                rp = _lerp_deg(rp, fk[2], fb)
            pose[f"leg_{tag}_1"] = {"rotation": r1}
            pose[f"leg_{tag}_2"] = {"rotation": r2}
            pose[f"leg_{tag}_paw"] = {"rotation": rp}

        for tag in ("bl", "br"):
            h = self.hind[tag]
            spec = targets.get(tag, {})
            fk = spec.get("fk")
            fb = spec.get("fk_blend", 1.0 if (fk is not None and "pos" not in spec) else 0.0)
            if fk is not None and fb >= 0.999:
                pose[f"leg_{tag}_1"] = {"rotation": list(fk[0])}
                pose[f"leg_{tag}_2"] = {"rotation": list(fk[1])}
                pose[f"leg_{tag}_3"] = {"rotation": list(fk[2])}
                pose[f"leg_{tag}_paw"] = {"rotation": list(fk[3])}
                continue
            hp_w = self.world_pt(mats, origs, "hips", h["hp"])
            an_w = list(spec.get("pos", h["an"]))
            pole = spec.get("pole", [h["side"] * 0.22, 0.0, -1.0])
            hock_deg = spec.get("hock", h["rest_hock"])
            pts, _ = digitigrade_leg(hp_w, (h["l1"], h["l2"], h["l3"]), an_w, pole=pole,
                                     hock_deg=hock_deg, side_yaw_deg=spec.get("yaw", 0.0), reach=0.985)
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
            pose[f"leg_{tag}_1"] = {"rotation": r1}
            pose[f"leg_{tag}_2"] = {"rotation": r2}
            pose[f"leg_{tag}_3"] = {"rotation": r3}
            pose[f"leg_{tag}_paw"] = {"rotation": rp}

    def set_eyes(self, pose, blink=0.0, look_x=0.0, look_y=0.0, squint=0.0,
                 wide=0.0, brow_y=0.0, brow_tilt=0.0, lid_tilt=0.0, pupil_scale=1.0,
                 brow_asym=0.0, nose_sniff=0.0, nose_flare=0.0):
        """Full feline eye & nose expression rig:
          - Flush DUAL eyelids (`lid_left/right` upper + `ulid_left/right` lower cheek) meeting seamlessly in the
            middle of the eye at a crisp dark lash crease (zero floating window-wiper plate, zero rubber-band stretch!)
          - Articulated brows (`brow_left/right` height + inward/outward angle)
          - Real pupil gaze (`position`), dilation/constriction (`scale`), and clean socket-tuck behind closed lids
          - Expressive sniffing/flaring nose (`nose` upward wrinkle + nostril flare)
        """
        sc = self.sc
        b = _clamp(blink, 0.0, 1.0)
        sq = _clamp(squint, 0.0, 1.0)
        wd = _clamp(wide, 0.0, 1.0)
        is_c = (self.kind == "cub")

        # Upper lid drops 65% smoothly from behind the brow; lower lid (under_eye) rises 35% to meet it in the middle!
        up_close = _clamp(max(b, sq * 0.56), 0.0, 1.0)
        lo_close = _clamp(max(b, sq * 0.48), 0.0, 1.0)
        up_y = (0.12 * wd * (1.0 - up_close)) - ((0.84 if is_c else 0.78) * up_close)
        up_sy = 1.0 + (0.15 if is_c else 0.12) * up_close
        lo_y = 0.10 * lo_close
        lo_sy = 1.0 + (0.62 if is_c else 0.46) * lo_close
        lt = lid_tilt * (1.0 - b)

        pose["lid_left"] = {"position": [0.0, up_y, 0.0], "rotation": [0.0, 0.0, -lt], "scale": [1.0, up_sy, 1.0]}
        pose["lid_right"] = {"position": [0.0, up_y, 0.0], "rotation": [0.0, 0.0, lt], "scale": [1.0, up_sy, 1.0]}
        pose["ulid_left"] = {"position": [0.0, lo_y, 0.0], "rotation": [0.0, 0.0, 0.0], "scale": [1.0, lo_sy, 1.0]}
        pose["ulid_right"] = {"position": [0.0, lo_y, 0.0], "rotation": [0.0, 0.0, 0.0], "scale": [1.0, lo_sy, 1.0]}

        pose["brow_left"] = {
            "position": [0.0, (brow_y + brow_asym) * sc, 0.0],
            "rotation": [0.0, 0.0, -brow_tilt],
        }
        pose["brow_right"] = {
            "position": [0.0, (brow_y - brow_asym) * sc, 0.0],
            "rotation": [0.0, 0.0, brow_tilt],
        }
        px = _clamp(look_x, -0.32, 0.32) * sc
        py = _clamp(look_y, -0.18, 0.18) * sc
        # Slide each pupil ALONG its angled eye tangent plane (14 deg male, 11 deg lioness, 10 deg cub) so sideways gaze NEVER sinks behind the yellow iris!
        eye_tan = math.tan(math.radians(14.0 if self.kind == "male" else (11.0 if self.kind == "lioness" else 10.0)))
        tuck_z = 0.16 * sc * _clamp((b - 0.50) / 0.35, 0.0, 1.0)
        psx = _clamp(pupil_scale, 0.70, 1.55)
        psy = _clamp(1.0 + (psx - 1.0) * 0.55, 0.80, 1.32)
        pose["pupil_left"] = {"position": [px, py, px * eye_tan + tuck_z], "scale": [psx, psy, 1.0]}
        pose["pupil_right"] = {"position": [px, py, -px * eye_tan + tuck_z], "scale": [psx, psy, 1.0]}
        ns = _clamp(nose_sniff, 0.0, 1.2)
        nf = _clamp(nose_flare, 0.0, 1.2)
        pose["nose"] = {
            "position": [0.0, 0.14 * sc * ns, -0.06 * sc * ns],
            "rotation": [-12.0 * ns, 0.0, 0.0],
            "scale": [1.0 + 0.10 * nf, 1.0 - 0.07 * ns, 1.0 + 0.06 * nf],
        }

    def set_claws(self, pose, fl=0.0, fr=0.0, bl=0.0, br=0.0, hook=0.0):
        """Articulate locked V02 · Splaying Hunter toes & retractable 2-seg curved bone-ivory claws.
        At 0.0: compact toes & claws 100% hidden vertically inside the furry toe domes.
        At 1.0: ±13° toe splay + -14° knuckle arch + curved ivory sickles pivoting out along real phalanx arc!
        `hook=0.0` keeps tips safely clear of Y=0 when planted; `hook=1.0` adds deep predatory downward hook mid-air!
        """
        sc = self.sc
        hk = _clamp(hook, 0.0, 1.0)
        is_c = (self.kind == "cub")
        for tag, ext in (("fl", fl), ("fr", fr), ("bl", bl), ("br", br)):
            e = _clamp(ext, 0.0, 1.0)
            p_sc = sc * (0.88 if tag[0] == "b" else 1.0)
            e_sm = ease(e) if e > 0.0 else 0.0
            splay_deg = 10.5 if is_c else 13.0
            splay_dx = (0.20 if is_c else 0.28) * p_sc
            knuckle_arch = -11.0 if is_c else -14.0
            claw_rx = (60.0 + 12.0 * hk) if is_c else (64.0 + 14.0 * hk)
            claw_dy = (-0.01 - 0.08 * hk) * p_sc if is_c else (-0.02 - 0.12 * hk) * p_sc
            claw_dz = (-0.82 - 0.08 * hk) * p_sc if is_c else (-0.86 - 0.10 * hk) * p_sc
            claw_sy = (1.76 + 0.12 * hk) if is_c else (1.98 + 0.12 * hk)
            claw_sz = 1.12 if is_c else 1.20
            for i in range(4):
                frac = (i - 1.5) / 1.5
                toe_ry = -frac * splay_deg * e_sm
                toe_dx = frac * splay_dx * e_sm
                toe_rx = knuckle_arch * e_sm * (1.0 if i in (1, 2) else 0.78)
                toe_dy = 0.18 * p_sc * e_sm * (1.0 if i in (1, 2) else 0.65)
                pose[f"toe_{tag}_{i}"] = {
                    "rotation": [toe_rx, toe_ry, -frac * 3.5 * e_sm],
                    "position": [toe_dx, toe_dy, -0.10 * p_sc * e_sm * (1.0 if i in (1, 2) else 0.5)],
                }
                c_rx = (claw_rx - toe_rx * 0.42) * e_sm
                pose[f"claw_{tag}_{i}"] = {
                    "rotation": [c_rx, 0.0, 0.0],
                    "position": [0.0, claw_dy * e_sm, claw_dz * e_sm],
                    "scale": [1.0, 1.0 + (claw_sy - 1.0) * e_sm, 1.0 + (claw_sz - 1.0) * e_sm],
                }

    def apply_tail(self, pose, pitch_lift, yaw_arr, pitch_arr):
        """GeckoLib +Z tail: POSITIVE rx lifts tail UP off the ground (turn_x(-rx)*[0,0,1] = [0,+sin(rx),cos(rx)])."""
        weights = (0.42, 0.24, 0.16, 0.10, 0.08)
        for i in range(5):
            pose[f"tail_{i + 1}"] = {
                "rotation": [pitch_lift * weights[i] + pitch_arr[i], yaw_arr[i], 0.0]
            }

    def apply_mane(self, pose, crown_r, cheek_r, sh_r, chest_r, chest_t=None):
        if not self.has_mane:
            return
        pose["mane_crown"] = {"rotation": list(crown_r)}
        pose["mane_cheeks"] = {"rotation": list(cheek_r)}
        pose["mane_shoulders"] = {"rotation": list(sh_r)}
        mc = {"rotation": list(chest_r), "position": list(chest_t) if chest_t is not None else [0.0, 0.0, 0.0]}
        pose["mane_chest"] = mc


def _bake_clip(rig, length, steps, frame_fn, loop=True, tail_lag=0.09, mane_lag=0.08, warm=0):
    """Bake frames with 2nd-order damped spring physics (`secondary_lag`) for tail_1..5 & mane_*. warm: frames before
    the clip's start (frame_fn at times below 0) that only settle the tail and mane, so a clip entered out of a loop
    (a turn out of the walk) starts with the loop's own swing, not from rest."""
    is_loop = (loop is True)
    dt = length / steps
    n_eval = steps if is_loop else (steps + 1)
    frames = [frame_fn(i, i * dt) for i in range(-warm, n_eval)]
    poses = [f[0] for f in frames]
    tp_lift = [f[1] for f in frames]
    ty_drv = [f[2] for f in frames]
    tp_drv = [f[3] for f in frames]
    mane_drv = [f[4] for f in frames]

    ty_chain = [secondary_lag(ty_drv, dt, tail_lag * (0.7 + 0.35 * k), damping=0.74, loop=is_loop) for k in range(5)]
    tp_chain = [secondary_lag(tp_drv, dt, tail_lag * (0.7 + 0.32 * k), damping=0.78, loop=is_loop) for k in range(5)]

    m_crown = secondary_lag(mane_drv, dt, mane_lag * 0.75, damping=0.76, loop=is_loop)
    m_cheek = secondary_lag(mane_drv, dt, mane_lag * 0.95, damping=0.72, loop=is_loop)
    m_sh = secondary_lag(mane_drv, dt, mane_lag * 1.25, damping=0.78, loop=is_loop)
    m_chest = secondary_lag(mane_drv, dt, mane_lag * 1.45, damping=0.68, loop=is_loop)

    for i in range(len(frames)):
        gains = (0.36, 0.52, 0.72, 0.92, 1.15)
        y_row = [ty_chain[k][i] * gains[k] for k in range(5)]
        p_row = [tp_chain[k][i] * gains[k] for k in range(5)]
        rig.apply_tail(poses[i], tp_lift[i], y_row, p_row)
        mc, mk, ms, mh = m_crown[i], m_cheek[i], m_sh[i], m_chest[i]
        m_ch_t = frames[i][5] if len(frames[i]) > 5 else None
        rig.apply_mane(
            poses[i],
            [mc[0] * 0.45, mc[1] * 0.35, mc[2] * 0.45],
            [mk[0] * 0.55, mk[1] * 0.55, mk[2] * 0.65],
            [ms[0] * 0.65, ms[1] * 0.40, ms[2] * 0.50],
            [mh[0] * 0.85, mh[1] * 0.45, mh[2] * 0.75],
            chest_t=m_ch_t,
        )
    poses = poses[warm:]

    def pose_at(t):
        idx = int(round(t / dt))
        if is_loop:
            idx %= steps
        else:
            idx = max(0, min(steps, idx))
        return poses[idx]

    made = clip(length, pose_at, steps, loop=loop)
    _unwrap(made)
    return made


# ====================================================================================================
# HOLDS MADE AGAINST THE PREY (the Motion Studio phase 3, step 3)
# ====================================================================================================
def _sample(made, t):
    """A baked clip's pose at time t (its keyframes, straight lines between them, as GeckoLib plays them)."""
    pose = {}
    for bone, chans in made["bones"].items():
        for ch, keys in chans.items():
            ts = sorted(keys, key=float)
            if t <= float(ts[0]):
                v = keys[ts[0]]
            elif t >= float(ts[-1]):
                v = keys[ts[-1]]
            else:
                for a, b in zip(ts, ts[1:]):
                    if float(a) <= t <= float(b):
                        u = (t - float(a)) / max(1e-9, float(b) - float(a))
                        v = [x + (y - x) * u for x, y in zip(keys[a], keys[b])]
                        break
            pose.setdefault(bone, {})[ch] = list(v)
    return pose


def _jaw(rig, pose):
    """Her jaw (the carry socket, on her head) in her model's frame."""
    mats, origs = rig.fk_world(pose, ("root", "body", "chest", "neck", "head", "carry"))
    return rig.world_pt(mats, origs, "carry", rig.piv["carry"])


_MADE_AGAINST = {}          # (holder, hold clip): the print of the buffalo's spots it is made from (tools/spots.py)


def _mark_made_against(made, holder):
    """Each clip made against the buffalo's spots says so (a "made_against buffalo <print>" note, its first timeline
    key): tools/spots.py --check (the build) then fails when the buffalo's table moves on and the clip is not made again
    (the new phase 2, idea 56, 2026-11-27)."""
    for name, clip in made.items():
        sign = _MADE_AGAINST.get((holder, name))
        if sign is not None:
            # a note of its own, at the first time key free (another note at 0.0 is left whole: the game reads notes by
            # how they start, so one prefixed with this would be lost; review 2026-11-27)
            notes = clip.setdefault("timeline", {})
            for key in [k for k, v in notes.items() if isinstance(v, str) and v.startswith("made_against ")]:
                del notes[key]
            key = next(f"{i / 1000:.3f}".rstrip("0").rstrip(".") + ("" if i % 1000 else ".0") for i in range(1000)
                       if (f"{i / 1000:.3f}".rstrip("0").rstrip(".") + ("" if i % 1000 else ".0")) not in notes)
            notes[key] = f"made_against buffalo {sign}"
    return made


def _turn_bow(kind):
    """The turn clips' bow (the plan's turns.bow: each piece's look along the curve, px of the way, + ahead) as the
    walk maker uses it: head, neck, chest, hips and the tail's pull ("tail": the first tail piece's look; each piece after
    it trails by the first's less the hips', as the tail chain is driven, which the plan's own pieces must say)."""
    import json as _json
    import os as _os
    from mod_paths import model_assets  # noqa: E402
    stem = {"lioness": "lioness", "cub": "lion_cub"}.get(kind, "lion")
    plan = _json.load(open(_os.path.join(model_assets(stem), "body_plans", f"{stem}.json"), encoding="utf-8"))
    bow = plan["turns"]["bow"]
    step = bow["tail_1"] - bow["hips"]
    for k in range(2, 6):
        want = bow["tail_1"] + (k - 1) * step
        if abs(bow[f"tail_{k}"] - want) > 1e-6:
            raise SystemExit(f"{stem}'s turns.bow: tail_{k} is {bow[f'tail_{k}']}, its tail chain trails to {want}")
    return {"head": bow["head"], "neck": bow["neck"], "chest": bow["chest"], "hips": bow["hips"], "tail": bow["tail_1"]}


def _prey_heights(holder, hold_clip):
    """For the buffalo pair this hold is made for: the sizes, the prey's clips and the height of the spots it holds at
    every tick of each (the mean of those spots, in the holder's model px) and their spread (px)."""
    import json as _json
    import os as _os
    from mod_paths import model_assets  # noqa: E402  (where each model's files live)
    base = model_assets("buffalo")
    plan = _json.load(open(_os.path.join(base, "body_plans", "buffalo.json"), encoding="utf-8"))
    pair = next(p for p in plan["spots"]["pairs"] if p["holder"] == holder and p["hold"] == hold_clip)
    table = _json.load(open(_os.path.join(base, "spots", "buffalo.json"), encoding="utf-8"))["spots"]
    import spots as _spots                              # what the clip is made from, for the build's check
    _MADE_AGAINST[(holder, hold_clip)] = _spots.partner_print("buffalo", holder, hold_clip)
    names = table["names"]
    live_names = [k for k, v in plan["spots"]["at"].items() if "pose" not in v]
    held = [names.index(n) for n in pair.get("spots", live_names)]
    scale = pair["size"] / pair["holder_size"]
    out = {}
    for clip in pair["clips"]:
        rows = table["clips"][clip]
        hs = [[row[3 * i + 1] * scale for i in held] for row in rows]
        out[clip] = ([sum(h) / len(h) for h in hs], max(max(h) - min(h) for h in hs))
    return pair, out


def _solve_jaw(rig, base, y, Z, guess, pitch=(-60.0, 70.0), shift=9.0):
    """Her neck's pitch and her body's shift ahead so her jaw is at height y and reach Z (Newton, two unknowns);
    base(pitch, shift) gives the pose. The limits: the pitch's range (degrees), the shift's (px at size 1, either way,
    or a (back, ahead) pair)."""
    lo, hi = (-shift, shift) if isinstance(shift, (int, float)) else shift
    npitch, dz = guess
    for _ in range(12):
        def at(n, d):
            j = _jaw(rig, base(n, d))
            return j[1] - y, j[2] - Z
        f0 = at(npitch, dz)
        if abs(f0[0]) < 0.005 and abs(f0[1]) < 0.005:
            break
        h = 0.05
        fa, fb = at(npitch + h, dz), at(npitch, dz + h)
        j11, j21 = (fa[0] - f0[0]) / h, (fa[1] - f0[1]) / h
        j12, j22 = (fb[0] - f0[0]) / h, (fb[1] - f0[1]) / h
        det = j11 * j22 - j12 * j21
        if abs(det) < 1e-9:
            break
        npitch -= (j22 * f0[0] - j12 * f0[1]) / det
        dz -= (-j21 * f0[0] + j11 * f0[1]) / det
        npitch, dz = _clamp(npitch, pitch[0], pitch[1]), _clamp(dz, lo * rig.sc, hi * rig.sc)
    return npitch, dz


def make_feeds(rig, holder, rest_frame):
    """feed for a lion form (the Motion Studio phase 3, step 5; reworked Batch 1 2026-11-28): lying at a carcass
    as it rests (hind legs match rest so rest_down / rest_up fit cleanly), left forepaw splayed forward-outward with
    claws bracing the meat, unmistakable sideways carnassial-shear head tilt + taut shoulder/neck tug-back to tear a
    chunk free, chin-up rhythmic chew, and relaxed low ground tail. Neck pitch is solved once at t_hit with the
    carnassial shear roll baked in so the jaw meets the spot height at 0.000 px error."""
    import clip_check as cc
    sc = rig.sc
    hits = cc.Animal(holder).plan_data["holds"]["clips"]
    lying = rest_frame(1.0, 0.0, False)[0]
    Z = _jaw(rig, lying)[2] - 1.0 * sc                 # a little stretched from its resting head: clear of its forepaws
    L, N = 3.0, 60
    made = {}
    for name in ("feed",):
        pair, heights = _prey_heights(holder, name)
        y = heights["carcass"][0][0]
        t_hit = hits[name] / 20.0
        state = {"at": None, "miss": 0.0}

        def frame(i, t, y=y, t_hit=t_hit, state=state):
            chew = pulse(t, 0.56 * L, 0.08 * L, 0.24 * L, 0.10 * L)     # 0 jaws tearing meat, 1 head lifted chewing
            on = 1.0 - chew
            shake = on * math.sin(2.0 * math.pi * 2.0 * (t - t_hit))    # zero at t_hit: the game places it there
            pull = on * (0.5 - 0.5 * math.cos(2.0 * math.pi * 2.0 * (t - t_hit)))
            chomp = chew * (0.5 - 0.5 * math.cos(2.0 * math.pi * 9.0 * t / L))
            out = {}

            def shape(p, targs):
                rx = p["body"]["rotation"][0]
                dy = p["body"]["position"][1]

                # Left forepaw splays forward-outward pinning/bracing the carcass; right braces wide for leverage!
                fl_w = rig.fore["fl"]["wr"]
                fr_w = rig.fore["fr"]["wr"]
                targs["fl"]["pos"] = [fl_w[0] + 1.25 * sc, fl_w[1], fl_w[2] - 11.0 * sc]
                targs["fl"]["paw_yaw"] = -12.0
                targs["fl"]["pole"] = [0.54, 0.34, 1.0]
                targs["fr"]["pos"] = [fr_w[0] - 1.05 * sc, fr_w[1], fr_w[2] - 9.0 * sc]
                targs["fr"]["paw_yaw"] = 10.0
                targs["fr"]["pole"] = [-0.52, 0.34, 1.0]
                for htag in ("bl", "br"):
                    targs[htag]["pos"][1] += 0.35 * sc

                def base(npitch, dz, shake=shake, pull=pull, on=on, chew=chew):
                    p["body"] = {"position": [0.0, dy, dz + 0.65 * sc * pull],
                                 "rotation": [rx + 1.2 * pull, 1.2 * shake, 0.8 * shake]}
                    p["chest"] = {"rotation": [-1.5 + 3.2 * pull - 1.5 * chew, 2.8 * shake, 2.4 * shake + 2.5 * on]}
                    p["neck"] = {"rotation": [npitch - 17.5 * chew + 4.5 * pull, 6.0 * shake, 7.0 * shake + 6.5 * on]}
                    p["head"] = {"rotation": [0.5 * npitch - 2.5 - 12.5 * chew + 2.0 * pull,
                                              -5.5 * shake, 14.0 * shake + 17.0 * on]}
                    return p
                if state["at"] is None:
                    still = lambda n, d: base(n, d, shake=0.0, pull=0.0, on=1.0, chew=0.0)
                    npitch, _ = _solve_jaw(rig, still, y, Z, (20.0, 0.0), pitch=(-40.0, 80.0), shift=(-6.0, 4.0))
                    state["at"] = (npitch, 0.0)
                    j = _jaw(rig, still(*state["at"]))
                    state["miss"], state["reach"] = abs(j[1] - y), -j[2]
                base(*state["at"])
                p["jaw"] = {"rotation": [9.0 * on - 4.0 * pull + 3.0 * chew + 14.0 * chomp, 0.0, 0.0]}
                p["tongue"] = {"position": [0.0, 0.0, -0.45 * sc * chomp], "rotation": [4.0 * chomp, 0.0, 0.0]}
                p["tongue_tip"] = {"rotation": [5.0 * chomp, 0.0, 0.0]}
                p["ear_left"] = {"rotation": [-24.0 * on - 8.0, -14.0 * on - 6.0, 10.0 * on - 8.0]}
                p["ear_right"] = {"rotation": [-24.0 * on - 8.0, 14.0 * on + 6.0, -10.0 * on + 8.0]}
                rig.set_eyes(p, squint=0.38 + 0.44 * on, blink=pulse(t, 2.10, 0.08, 0.08, 0.10))
                rig.set_claws(p, fl=0.90 * on + 0.25 * chew, fr=0.68 * on + 0.15 * chew, bl=0.0, br=0.0, hook=0.0)
                out["mane"] = [-20.0 - 5.5 * pull, -9.0 * shake, -7.0 * shake]
            got = rest_frame(1.0, 0.0, False, shape=shape)
            flick = math.sin(2.0 * math.pi * 2.0 * t / L)
            # Ground-draped tail cleanly clearing y=0.00 (matches rest's 82-86 deg lift at flat-lying height!)
            return got[0], 82.0, 26.0 + 11.0 * flick, 3.0 * shake, out["mane"], got[5]
        frame(0, t_hit)                                 # (solves it at its bite before the bake)
        made[name] = _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.07, mane_lag=0.06)
        npitch, dz = state["at"]
        print(f"  {holder} {name}: jaw {y:.2f} px high at reach {state['reach']:.2f} (a carcass of size {pair['size']}), "
              f"neck about {npitch:.0f} deg, its height missed by {state['miss']:.3f} px")
    return _mark_made_against(made, holder)


def make_holds(rig, bite, rest_targets):
    """throat_hold, hold_sink and hold_down for the lioness (reworked Batch 1 2026-11-28: deep crouched body drop
    so hold_sink and hold_down track the downed buffalo's spots at 0.00 px height error instead of capping neck pitch)."""
    import clip_check as cc                             # the blends and her bite's tick, read where the game reads them
    sc = rig.sc
    hits = cc.Animal("lioness").plan_data["holds"]["clips"]           # each hold's bite tick (her body plan's holds)
    bite_hit = hits["bite"]
    reach = _jaw(rig, _sample(bite, bite_hit / 20.0))
    Z = reach[2]                                        # her jaw's reach ahead at the bite: every hold keeps it
    stand_y = reach[1]

    def solve(base, y, guess):
        return _solve_jaw(rig, base, y, Z, guess)

    def hold_frame(t, y, low, shake, clamp_w, guess):
        """One frame of a hold: low 0 (standing, reaching) to 1 (deep braced crouch over downed prey); shake the tug
        of her head side to side (-1..1: under a pixel at her jaw); her jaw solved to height y at her bite's reach."""
        dy = -0.30 * sc - 7.0 * sc * low

        def base(npitch, dz):
            return {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, dz], "rotation": [7.5 * low, 0.6 * shake, 1.2 * shake]},
                "chest": {"rotation": [3.0 + 6.5 * low, 0.8 * shake, 1.5 * shake]},
                "waist": {"rotation": [-2.0 - 4.5 * low, -1.2 * shake, -1.0 * shake]},
                "hips": {"rotation": [-1.5 - 4.5 * low, -1.0 * shake, 0.0]},
                "neck": {"rotation": [npitch, 1.0 * shake, 3.0 * shake]},
                "head": {"rotation": [0.45 * npitch - 6.0, -2.0 * shake, 7.0 * shake]},
            }
        npitch, dz = solve(base, y, guess)
        p = base(npitch, dz)
        gape = 7.0 - 3.0 * clamp_w
        p.update({
            "jaw": {"rotation": [gape, 0.0, 0.0]},
            "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [1.0, 0.0, 0.0]},
            "tongue_tip": {"rotation": [2.0, 0.0, 0.0]},
            "ear_left": {"rotation": [-34.0, -18.0, 15.0]},
            "ear_right": {"rotation": [-34.0, 18.0, -15.0]},
        })
        rig.set_eyes(p, squint=0.88, blink=0.0)
        targs = rest_targets(x_pad=1.40)                # wide braced paws stay put while her body drops with the cow
        for tag in ("fl", "fr"):
            targs[tag]["pos"][2] -= (0.8 + 1.2 * low) * sc
            targs[tag]["pole"] = [rig.fore[tag]["side"] * 0.62, 0.10 + 0.22 * low, 1.0]
        for tag in ("bl", "br"):
            targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 10.0 + 18.0 * low, 12.0, 56.0)
        rig.solve_legs(p, targs)
        rig.set_claws(p, fl=0.88, fr=0.88, bl=0.55, br=0.55, hook=0.0)
        mane_drv = [-6.0 * low, -12.0 * shake, -8.0 * shake]
        return p, (npitch, dz), 18.0 + 8.0 * low, -18.0 * shake, mane_drv

    def lowness(y, y_down):
        return _clamp((stand_y - y) / max(1e-6, stand_y - y_down), 0.0, 1.0)

    made = {}
    report = []
    # the cow down first: its height sets how low "low" is
    pair_d, h_down = _prey_heights("lioness", "hold_down")
    y_down = sum(h_down["held_down"][0]) / len(h_down["held_down"][0])

    def bake(name, L, N, track, loop):
        state = {"guess": (0.0, 0.0)}
        t_hit = hits[name] / 20.0                       # her jaw centred at her bite: the game places her by it there

        def frame(i, t):
            y = track(t)
            shake = math.sin(2.0 * math.pi * 3.0 * (t - t_hit) / L) if loop else math.sin(2.0 * math.pi * 1.5 * (t - t_hit))
            clamp_w = 0.5 + 0.5 * math.sin(2.0 * math.pi * t / (L if loop else 1.0))
            p, state["guess"], tl, ty, md = hold_frame(t, y, lowness(y, y_down), shake, clamp_w, state["guess"])
            return p, tl, ty, 3.0, md
        return _bake_clip(rig, L, N, frame, loop=loop, tail_lag=0.06, mane_lag=0.05)

    # throat_hold: a standing cow's throat (1.9 s loop, one bite a time round)
    pair_t, h_throat = _prey_heights("lioness", "throat_hold")
    ys, spread = h_throat["idle"]
    y_throat = sum(ys) / len(ys)
    made["throat_hold"] = bake("throat_hold", 1.9, 38, lambda t: y_throat, True)
    report.append(f"throat_hold: jaw {y_throat:.2f} px high (her bite's {stand_y:.2f}), spots spread {spread:.2f}")
    # hold_down: a cow down (1.9 s loop)
    made["hold_down"] = bake("hold_down", 1.9, 38, lambda t: y_down, True)
    report.append(f"hold_down: jaw {y_down:.2f} px high, spots spread {h_down['held_down'][1]:.2f}")
    # hold_sink: on the cow's held_sink clock (her tick k is its tick k - 1), one tick longer so both end together
    pair_s, h_sink = _prey_heights("lioness", "hold_sink")
    track_s, spread_s = h_sink["held_sink"]
    lead = cc.Animal("buffalo").blend_ticks()[0] - cc.Animal("lioness").blend_ticks()[0]   # the cow's blend less hers
    n = len(track_s) - 1 + lead

    def sink_y(t):
        k = int(round(t * 20)) - lead
        return track_s[max(0, min(len(track_s) - 1, k))]
    made["hold_sink"] = bake("hold_sink", n / 20.0, n, sink_y, False)
    report.append(f"hold_sink: jaw {track_s[0]:.2f} down to {track_s[-1]:.2f} px over {n} ticks, spots spread {spread_s:.2f}")
    for line in report:
        print("  lioness " + line)
    return _mark_made_against(made, "lioness")


def _adult_climb(rig, *, king):
    """Both adult rigs use the same push, with four more ticks for the heavier males."""
    length, ticks = (1.50, 30) if king else (1.30, 26)
    rate = 1.30 / length if king else 1.0
    ahead = round(abs(rig.low_front_z) + 3, 2)
    ledge = -ahead
    travel = round(rig.hind["bl"]["an"][2] - ledge + 5.0, 2)
    # Lead with the near shoulder. Gather the hind paws below the lip before pushing.
    if king:
        beats = {"fl": (0.055, 0.40, 0.66, 0.98, -5.7),
                 "fr": (0.11, 0.56, 0.95, 1.22, -15.8),
                 "bl": (0.025, 0.295, 0.72, 1.10, 17.45),
                 "br": (0.29, 0.56, 0.75, 1.20, 11.4)}
    else:
        beats = {"fl": (0.055, 0.40, 0.66, 0.95, -5.2),
                 "fr": (0.11, 0.56, 0.95, 1.22, -14.2),
                 "bl": (0.025, 0.295, 0.72, 1.10, 13.6),
                 "br": (0.29, 0.56, 0.75, 1.20, 9.6)}
    wrist = 6.8 if king else 5.9
    plans = {}
    for tag, (lift, plant, push, land, offset) in beats.items():
        front = tag.startswith("f")
        x, y, z = rig.fore[tag]["wr"] if front else rig.hind[tag]["an"]
        plans[tag] = [(x, y, z, 0), (lift, plant, (x, y + (16 if front else 0), ledge + offset, 0)),
                      (push, land, (x, y + 16, z - travel, 0))]
    rows = []

    def bound_path(t):
        u = t / 1.30
        fore = 16 * ease(_clamp((t - 0.045) / (0.49 - 0.045), 0, 1))
        back = 16 * ease(_clamp((t - 0.60) / (1.055 - 0.60), 0, 1))
        dz = -travel * (0.77 * ease(u) + 0.23 * u)
        if king:
            # Let the head rise before the lower mane reaches the lip.
            dz = -travel * (0.89 * ease(u) + 0.11 * u)
            dz += 0.9 * pulse(t, 0.02, 0.13, 0.015, 0.19)
        dz += 0.85 * pulse(t, 0.26, 0.28, 0, 0.29)
        return (fore + back) / 2, dz, fore - back

    def frame(i, seconds):
        u = seconds / length
        t = seconds * rate

        # Hold the hind feet under the pelvis while the shoulders take the weight.
        # Extend through the hocks before the last paw leaves at 0.75 s.
        coil = pulse(t, 0.32, 0.21, 0.015, 0.19)
        drive = pulse(t, 0.55, 0.175, 0.02, 0.15)
        load = pulse(t, 0, 0.105, 0, 0.15)
        catch = pulse(t, 0.32, 0.14, 0, 0.20)
        gather = pulse(t, 0.28, 0.235, 0, 0.185)
        extend = pulse(t, 0.56, 0.25, 0, 0.30)
        settle = pulse(t, 0.94, 0.15, 0, 0.21)
        dy, dz, rise_difference = bound_path(t)
        # The rider interpolates whole ticks. Solve each intermediate pose
        # against the same interpolation so the pushing paws stay planted.
        if i % 2:
            before, after = bound_path(t - 0.025 * rate), bound_path(t + 0.025 * rate)
            dy, dz = (before[0] + after[0]) / 2, (before[1] + after[1]) / 2
        pitch = -math.degrees(math.atan2(rise_difference, rig.trunk_len))
        bend = pulse(t, 0.24, 0.20, 0.115, 0.28)
        pitch *= 1 - 0.29 * bend
        pitch -= 4.8 * coil
        roll = 1.6 * (pulse(t, 0.04, 0.15, 0, 0.16) - pulse(t, 0.30, 0.16, 0, 0.20))
        sink = -0.20 - 0.82 * load - 0.56 * catch - 1.18 * settle - 0.28 * extend - 1.45 * bend - 0.85 * gather - coil
        press = -1.50 * pulse(t, 0.82, 0.13, 0.02, 0.16)
        flex = 4.0 * gather - 6 * extend
        neck = -0.46 * pitch + 2 * load - 3 * catch + 4 * extend
        head = -0.39 * pitch + 2 * load - 3 * catch - 2 * extend
        tail = 14 + 49 * math.sin(math.pi * u) + 22 * extend + 7 * settle
        if king:
            sink += 0.24 * load - 0.47 * catch - 0.27 * settle
            tail = 14 + 43 * math.sin(math.pi * u) + 17 * extend + 5 * settle
        p = {
            "root": {"position": [0, dy, dz]},
            "body": {"position": [0, sink, 0],
                     "rotation": [pitch, 0, 0]},
            "chest": {"position": [0, press, 0],
                      "rotation": [-0.13 * pitch + 4 * catch - 3 * extend, -roll, roll]},
            "waist": {"rotation": [0.10 * pitch - flex, 0, 0]},
            "hips": {"rotation": [flex, 0, -roll * 0.6]},
            "neck": {"rotation": [neck, 0, -roll]},
            "head": {"rotation": [head, 0, 0]},
            "ear_left": {"rotation": [-7 * gather, 0, 0]},
            "ear_right": {"rotation": [-6 * extend, 0, 0]},
        }
        rig.set_eyes(p, look_y=0.16 * gather)
        targets = {}
        for tag, plan in plans.items():
            front = tag.startswith("f")
            lift = (3.75 if t < 0.55 else 2.8) if front else (2.8 if t < beats["bl"][2] else 1.7)
            pos, arc, _ = foot_at(t, plan, lift=lift, reach=front)
            # Curl the trailing wrist clear of the edge and delay the near hock's tuck.
            if tag == "fr" and t < 0.53:
                pos[2] += wrist * arc ** 2
            if tag == "bl" and t > 0.72:
                pos[1] -= 1.5 * pulse(t, 0.72, 0.15, 0, 0.10)
            targets[tag] = {"pos": pos, "toe": -12 * arc * arc}
            if not front:
                targets[tag]["hock"] = rig.hind[tag]["rest_hock"] + (25 if t >= beats["bl"][2] else 11) * arc + 4 * gather - 6 * extend
                pos[2] -= (2.15 if king else 1.4) * pulse(t, 0.76, 0.10, 0.06, 0.09)
                targets[tag]["hock"] += 15 * coil - 17 * drive - 8 * pulse(t, 0.78, 0.10, 0.05, 0.10)
                targets[tag]["pole"] = [rig.hind[tag]["side"] * (0.30 + 0.42 * pulse(t, 0.78, 0.14, 0.03, 0.13)), 0.0, -1.0]
        rig.solve_legs(p, targets)
        p["root"]["position"] = [0, 0, 0]
        if i % 2 == 0:
            rows.append(f"{seconds:.4f} {dy:.3f} {dz:.3f}")
        sway = 9 * math.sin(2 * math.pi * u)
        if king:
            mane = [-4 * load - 4 * catch + 4 * drive - 3 * settle, 0, -roll]
            bib = [0, 1.3 * pulse(t, 0.015, 0.12, 0.04, 0.16), 0]
            return p, tail, sway, 0, mane, bib
        return p, tail, sway, 0, [0, 0, 0]

    made = _bake_clip(rig, length, ticks * 2, frame, loop="hold",
                      tail_lag=0.083 if king else 0.069,
                      mane_lag=0.084 if king else 0.08)
    made["timeline"] = {"0.0": f"step {ledge:.2f} 16.0", "0.05": "path root " + " ".join(rows)}
    return made, ahead

def _cub_leap(rig, *, escaping=False):
    """Keep the short escape leap. At play, gather slowly and flick the tail before springing."""
    ahead = round(abs(rig.low_front_z) + 3, 2)
    travel = round(rig.hind["bl"]["an"][2] + ahead + 5.5, 2)
    rows = []

    extra_ticks = 0 if escaping else 11
    duration = (20 + extra_ticks) / 20

    def frame(i, elapsed):
        # Preserve the escape clip's launch, flight and landing clock.
        t = elapsed if escaping else max(0, elapsed - extra_ticks / 20)
        crouch = (pulse(t, 0, 0.14, 0.015, 0.095) if escaping else
                  pulse(elapsed, 0, 0.46, 0.185, 0.155))
        bob = 0 if escaping else pulse(elapsed, 0.44, 0.09, 0, 0.11)
        launch = pulse(t, 0.15, 0.125, 0, 0.145)
        flight = _clamp((t - 0.25) / 0.50, 0, 1)
        arc = 4 * flight * (1 - flight)
        # A parabolic flight ends one block higher than takeoff.
        dy = 16 * flight + 13 * arc
        dz = -travel * ease(_clamp((t - 0.25) / 0.50, 0, 1))
        land = pulse(t, 0.715, 0.085, 0, 0.20)
        pitch = (5 if escaping else 2.5) * crouch - 20 * launch - 10 * arc + 6 * land
        depth = (2.2 if escaping else 3.35) * crouch - 0.36 * bob
        p = {
            "root": {"position": [0, 0, 0]},
            "body": {"position": [0, -0.12 - depth - 1.55 * land, 0],
                     "rotation": [pitch, 0, 0]},
            "chest": {"rotation": [-0.15 * pitch + 4 * land, 0, 0]},
            "waist": {"rotation": [0.20 * pitch - 4 * arc, 0, 0]},
            "hips": {"rotation": [-0.15 * pitch + 3 * arc, 0, 0]},
            "neck": {"rotation": [-0.45 * pitch - 6 * crouch, 0, 0]},
            "head": {"rotation": [-0.4 * pitch - 4 * crouch + 6 * arc, 0, 0]},
            "ear_left": {"rotation": [-11 * arc, 0, 0]},
            "ear_right": {"rotation": [-11 * arc, 0, 0]},
        }
        rig.set_eyes(p, look_y=0.2 * crouch - 0.15 * arc)
        targets = {}
        for tag in ("fl", "fr"):
            x, y, z = rig.fore[tag]["wr"]
            reach = pulse(t, 0.155, 0.245, 0.06, 0.28)
            targets[tag] = {"pos": [x, y + 4.4 * reach, z - 3.7 * reach], "toe": 14 * reach}
        for tag in ("bl", "br"):
            x, y, z = rig.hind[tag]["an"]
            trail = pulse(t, 0.25, 0.09, 0, 0.12)
            tuck = pulse(t, 0.32, 0.19, 0.08, 0.22)
            targets[tag] = {"pos": [x, y + 3.1 * tuck + 1.3 * trail, z + 3.3 * trail - 1.2 * tuck],
                            "toe": 18 * trail + 12 * tuck,
                            "hock": rig.hind[tag]["rest_hock"] + 19 * crouch - 17 * launch + 16 * tuck}
        rig.solve_legs(p, targets)
        rows.append(f"{elapsed:.4f} {dy:.3f} {dz:.3f}")
        lift = 16 + 37 * launch + 25 * arc + 16 * land
        sway = 6 * math.sin(2 * math.pi * t)
        if not escaping:
            # An uneven swish, then a quick tip flick as the haunches rise.
            lift += 34 * crouch + 12 * bob
            sway += (17 * pulse(elapsed, 0.04, 0.16, 0.03, 0.14)
                     - 20 * pulse(elapsed, 0.29, 0.15, 0.02, 0.15)
                     + 13 * pulse(elapsed, 0.53, 0.09, 0, 0.12))
        return p, lift, sway, 0, [0, 0, 0]

    clip = _bake_clip(rig, duration, 20 + extra_ticks, frame, loop="hold", tail_lag=0.065)
    clip["timeline"] = {"0.0": f"step {-ahead:.2f} 16.0", "0.05": "path root " + " ".join(rows)}
    return clip, ahead


# ====================================================================================================
# ALL 20 BESPOKE LION PRIDE CLIPS (18 CORE/CHARACTER + 2 BLOCKMOVES)
# ====================================================================================================
def build_all_clips(raw_bones, kind="male"):
    rig = LionRig(raw_bones, kind)
    sc = rig.sc
    is_cub = kind == "cub"
    is_lns = kind == "lioness"
    clips = {}
    walk_speeds = {}

    def rest_targets(dy_add=0.0, x_pad=0.0):
        out = {}
        for tag in ("fl", "fr"):
            w = rig.fore[tag]["wr"]
            s = rig.fore[tag]["side"]
            out[tag] = {"pos": [w[0] + s * x_pad * sc, w[1] + dy_add, w[2]], "toe": 0.0}
        for tag in ("bl", "br"):
            a = rig.hind[tag]["an"]
            s = rig.hind[tag]["side"]
            out[tag] = {"pos": [a[0] + s * x_pad * sc, a[1] + dy_add, a[2]], "toe": 0.0}
        return out

    # 1. IDLE (3.6s loop) — Regal breathing, proud horizon scan, eye-tracking pupils, soft blinks, lazy tail flick
    def make_idle():
        L, N = 3.6, 36
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            breath = math.sin(ph)
            scan = math.sin(ph - 0.5)
            flick = pulse(t, 1.45, 0.18, 0.50, 0.30) * math.sin(2.0 * math.pi * (t - 1.45) * 2.2)
            ear_t = pulse(t, 2.35, 0.08, 0.14, 0.14)
            blink = pulse(t, 0.85, 0.07, 0.06, 0.10) + pulse(t, 2.80, 0.07, 0.05, 0.10)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, -0.18 * sc + 0.24 * sc * breath, 0.0], "rotation": [0.4 * breath, 0.0, 0.0]},
                "chest": {"rotation": [-1.2 * breath, 1.8 * scan, 0.0]},
                "waist": {"rotation": [0.6 * breath, -1.0 * scan, 0.0]},
                "hips": {"rotation": [-0.4 * breath, -0.6 * scan, 0.0]},
                "neck": {"rotation": [-1.4 * breath + 1.0 * math.sin(ph * 0.5), 4.2 * scan, 0.0]},
                "head": {"rotation": [1.2 * breath - 0.8 * math.sin(ph), 5.8 * scan, 1.6 * scan]},
                "jaw": {"rotation": [0.0, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
                "ear_left": {"rotation": [-2.0 + 9.0 * ear_t, -4.0 * scan - 12.0 * ear_t, 2.5 * breath]},
                "ear_right": {"rotation": [-2.0, 4.0 * scan, -2.5 * breath]},
            }
            sniff_i = pulse(t, 1.90, 0.10, 0.20, 0.14) * (0.5 - 0.5 * math.cos(2.0 * math.pi * (t - 1.90) * 4.2))
            rig.set_eyes(p, blink=min(1.0, blink), look_x=0.22 * scan, nose_sniff=0.45 * sniff_i, nose_flare=0.35 * sniff_i)
            rig.solve_legs(p, rest_targets())
            return p, 2.0, 7.0 * math.sin(ph) + 18.0 * flick, 2.0 * breath, [2.5 * breath, -3.5 * scan, 1.2 * scan]
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.10, mane_lag=0.09)
    clips["idle"] = make_idle()

    # Parameterized feline gaits (walk, stalk, trot, gallop)
    def make_gait(name, L, N, phases, duty, stride_len, lift_h, bounce, suspend_h, spine_flex,
                  body_drop=0.0, chest_p=0.0, neck_p=0.0, head_p=0.0, ear_pin=0.0, squint=0.0,
                  hock_stance=None, sway_yaw=3.2, sway_roll=2.2, tail_lift=0.0, tail_yaw_amp=10.0,
                  stance_x_pad=0.45, turn=None):
        sl = stride_len * sc
        lh = lift_h * sc
        bnc = bounce * sc
        sus = suspend_h * sc
        bdrop = body_drop * sc
        speed = sl / max(1e-6, duty * L)
        steps = None
        if turn is None:
            walk_speeds[name] = round(speed, 3)
        else:
            # The gait walked round a curve (the Motion Studio phase 3, part C step 5; motion_kit.TurnSteps): entered at
            # the gait's phase turn["entry"], turning turn["angle"] degrees (+ left) over turn["over"] strides from its
            # first frame, played for turn["strides"] strides so it ends on the gait's first frame with every foot set
            # down after the turn (the game goes back to the gait's loop there, from its start).
            # each piece leads or trails the root's heading by the curve's turn over a short way ahead of it or behind
            # (the plan's turns.bow, my picks, px of the way: the head 6 ahead, the neck 4, the chest 2.5; the hips 4
            # behind, the tail's pull 12): the head looks into the turn first, the forequarters steer, the hips follow,
            # so the trunk bows into the curve as a cat's does (about 30 degrees from chest to hips at the sharpest),
            # never folded round it. The game draws the same bow on a steered walk (step 5 part 3), so it is read from
            # the plan, not written twice.
            # The root starts turning once the head has looked (s0 = the head's lead), so the first frame is the walk's.
            reach = _turn_bow(kind)
            path = TurnPath(turn["angle"], reach["head"], reach["head"] + speed * turn["over"] * L)
            homes = {tag: (rig.fore[tag]["wr"][0] + rig.fore[tag]["side"] * stance_x_pad * sc, rig.fore[tag]["wr"][2])
                     for tag in ("fl", "fr")}
            homes.update({tag: (rig.hind[tag]["an"][0] + rig.hind[tag]["side"] * stance_x_pad * sc, rig.hind[tag]["an"][2])
                          for tag in ("bl", "br")})

            def home(tag, s):
                """A foot's place at the middle of its stance with the trunk bowed as it is at distance s: under its
                shoulder (the chest turned about its pivot) or its hip (the hips turned about theirs)."""
                hx, hz = homes[tag]
                bone = "chest" if tag in ("fl", "fr") else "hips"
                a = math.radians(path.heading(s + reach[bone]) - path.heading(s))
                px_, pz_ = rig.piv[bone][0], rig.piv[bone][2]
                x, z = hx - px_, hz - pz_
                return px_ + x * math.cos(a) - z * math.sin(a), pz_ + x * math.sin(a) + z * math.cos(a)
            steps = TurnSteps(path, speed, L, phases, duty, home, turn["entry"])

        def bend(t):
            """Each piece's turn against its parent's (degrees, + left): the head's look, the trunk's bow, the tail's pull."""
            if steps is None:
                return None
            s = speed * t
            h = {k: path.heading(s + d) - path.heading(s) for k, d in reach.items()}
            return {"chest": h["chest"], "waist": 0.0, "hips": h["hips"], "neck": h["neck"] - h["chest"],
                    "head": h["head"] - h["neck"], "tail": h["tail"] - h["hips"]}

        def frame(i, t):
            u = ((turn["entry"] if turn else 0.0) + t / L) % 1.0
            ph = 2.0 * math.pi * u
            g = quadruped_gait(u, phases, duty, sl, lh, bounce=bnc, suspend_h=sus, spine_flex=spine_flex, cycle_s=L)
            by = -0.22 * sc + bdrop + g["body_y"]
            bp = g["body_pitch"]
            sp = g["spine_pitch"]
            sw_y = sway_yaw * math.sin(ph)
            sw_r = sway_roll * math.cos(ph)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, by, 0.0], "rotation": [bp, 0.0, 0.0]},
                "chest": {"rotation": [chest_p - sp * 0.55, sw_y, sw_r]},
                "waist": {"rotation": [sp * 0.90, -sw_y * 1.15, -sw_r * 0.5]},
                "hips": {"rotation": [-chest_p * 0.35 + sp * 0.55, -sw_y * 0.85, -sw_r]},
                "neck": {"rotation": [neck_p - bp * 0.55 + sp * 0.35, -sw_y * 0.55, -sw_r * 0.4]},
                "head": {"rotation": [head_p - bp * 0.45, -sw_y * 0.45, -sw_r * 0.3]},
                "jaw": {"rotation": [4.0 * max(0.0, math.sin(ph)) if name == "gallop" else 0.0, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
                "ear_left": {"rotation": [-ear_pin, -ear_pin * 0.45, ear_pin * 0.35]},
                "ear_right": {"rotation": [-ear_pin, ear_pin * 0.45, -ear_pin * 0.35]},
            }
            rig.set_eyes(p, blink=0.0, squint=squint)
            targs = {}
            for tag in ("fl", "fr"):
                fd = g["feet"][tag]
                w = rig.fore[tag]["wr"]
                s_sign = rig.fore[tag]["side"]
                toe = 0.0 if fd["planted"] else (22.0 * fd["lift"] * (0.4 - fd["swing"] * 0.8))
                pole_f = [s_sign * 0.64, 0.24, 1.0] if name == "stalk" else [s_sign * 0.50, 0.0, 1.0]
                targs[tag] = {
                    "pos": [w[0] + s_sign * stance_x_pad * sc, w[1] + fd["dy"], w[2] + fd["dz"]],
                    "toe": toe,
                    "pole": pole_f,
                }
            for tag in ("bl", "br"):
                fd = g["feet"][tag]
                a = rig.hind[tag]["an"]
                s_sign = rig.hind[tag]["side"]
                base_hk = rig.hind[tag]["rest_hock"] if hock_stance is None else hock_stance
                hk = _clamp(base_hk + fd["swing"] * 10.0 + fd["lift"] * 14.0, 8.0, 58.0)
                toe = 0.0 if fd["planted"] else (24.0 * fd["lift"] * (0.3 - fd["swing"] * 0.7))
                targs[tag] = {
                    "pos": [a[0] + s_sign * stance_x_pad * sc, a[1] + fd["dy"], a[2] + fd["dz"]],
                    "toe": toe,
                    "hock": hk,
                }
            b = bend(t)
            if b is not None:
                # round the curve: each foot where TurnSteps sets it (a planted paw keeping its heading in the world),
                # the trunk, neck and head turned along the curve (a bone's own Y turn is - for a left turn)
                for tag in ("fl", "fr", "bl", "br"):
                    (fx, fz), _, paw = steps.foot(tag, t, g["feet"][tag]["dz"])
                    targs[tag]["pos"][0], targs[tag]["pos"][2] = fx, fz
                    targs[tag]["paw_yaw"] = -paw
                    # the elbow's or knee's aim turned with its own chest or hips (measured: kept in the root's frame,
                    # the inside elbow went 0.75 px into its own chest as the chest bowed 10 degrees into the turn)
                    fore = tag in ("fl", "fr")
                    side = (rig.fore if fore else rig.hind)[tag]["side"]
                    px_, py_, pz_ = targs[tag].get("pole", [side * 0.22, 0.0, -1.0])
                    a = math.radians(b["chest"] if fore else b["hips"])
                    targs[tag]["pole"] = [px_ * math.cos(a) - pz_ * math.sin(a), py_, px_ * math.sin(a) + pz_ * math.cos(a)]
                for bone in ("chest", "waist", "hips", "neck", "head"):
                    p[bone]["rotation"][1] -= b[bone]
            rig.solve_legs(p, targs)
            if name == "gallop":
                # Smooth continuous sprint traction cleats (ramp out as paw lands & pushes off, retract cleanly into flight!)
                def _gclaw(ftag):
                    return 0.62 * _clamp(1.0 - g["feet"][ftag]["lift"] * 2.0, 0.0, 1.0)
                rig.set_claws(p, fl=_gclaw("fl"), fr=_gclaw("fr"), bl=_gclaw("bl"), br=_gclaw("br"), hook=0.0)
            mane_drv = [-bp * 0.9 - (8.0 if name == "gallop" else 0.0) - g["body_y"] * 2.2, -sw_y * 1.4, -sw_r * 1.8]
            tail_p_drv = -sp * 0.45 - bp * 0.35
            tail_y_drv = tail_yaw_amp * math.sin(ph)
            if b is not None:
                tail_y_drv -= b["tail"]                  # the tail drawn round after the hips (its lag swings it out)
            if name == "stalk":
                return p, tail_lift, tail_y_drv, tail_p_drv, mane_drv, [0.0, 1.5 * sc, -0.5 * sc]
            return p, tail_lift, tail_y_drv, tail_p_drv, mane_drv

        if turn is None:
            return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.075, mane_lag=0.065)
        length = L * turn["strides"]
        made = _bake_clip(rig, length, round(N * turn["strides"]), frame, loop="hold", tail_lag=0.075, mane_lag=0.065,
                          warm=2 * N)
        made["timeline"] = {"0.0": arc_note(length, path, speed)}
        return made

    # 2. WALK — Regal patrol lateral-sequence stride (perkier bouncy tail for Cub!)
    walk_L = 0.94 if is_cub else (1.22 if is_lns else 1.35)
    walk_args = dict(
        phases={"bl": 0.0, "fl": 0.25, "br": 0.50, "fr": 0.75},
        duty=0.66, stride_len=17.5, lift_h=3.8 if is_cub else 3.4, bounce=0.72 if is_cub else 0.45,
        suspend_h=0.0, spine_flex=5.2 if is_cub else 4.5,
        body_drop=-0.25, chest_p=0.5, neck_p=1.5, head_p=-2.0, ear_pin=0.0 if is_cub else 2.0,
        sway_yaw=3.4 if is_cub else 3.0, sway_roll=2.4 if is_cub else 2.0,
        tail_lift=24.0 if is_cub else 8.0, tail_yaw_amp=16.0 if is_cub else 11.0, stance_x_pad=0.85,
    )
    clips["walk"] = make_gait("walk", walk_L, 32, **walk_args)

    # 3. STALK — Belly-to-the-grass predatory ambush crawl (reworked Batch 1 2026-11-28: extra-low elbows-up cat slink,
    # flat pinned ears, laser-locked head & low ground-skimming tail sweep; keeps exact stride_len/duty/L so Gaits match!)
    stalk_L = 1.20 if is_cub else (1.55 if is_lns else 1.70)
    clips["stalk"] = make_gait(
        "stalk", stalk_L, 36,
        phases={"bl": 0.0, "fl": 0.25, "br": 0.50, "fr": 0.75},
        duty=0.72, stride_len=14.5, lift_h=2.0, bounce=0.22 if is_cub else 0.14, suspend_h=0.0, spine_flex=2.6,
        body_drop=-4.6 if is_cub else (-5.8 if is_lns else -5.2),
        chest_p=7.5 if is_cub else 9.2, neck_p=11.0 if is_cub else 13.0, head_p=-18.0 if is_cub else -21.5,
        ear_pin=8.0 if is_cub else 32.0, squint=0.15 if is_cub else 0.84,
        hock_stance=44.0 if is_cub else 48.0, sway_yaw=4.5 if is_cub else 3.8, sway_roll=2.4,
        tail_lift=28.0 if is_cub else 18.0, tail_yaw_amp=16.0 if is_cub else 12.0,
        stance_x_pad=1.15 if is_cub else 1.30,
    )

    # 4. TROT — Brisk diagonal savanna patrol trot (bouncy high-tail cub trot!)
    trot_L = 0.62 if is_cub else (0.76 if is_lns else 0.85)
    clips["trot"] = make_gait(
        "trot", trot_L, 24,
        phases={"fl": 0.0, "br": 0.02, "fr": 0.50, "bl": 0.52},
        duty=0.54, stride_len=21.0, lift_h=4.9 if is_cub else 4.6, bounce=1.15 if is_cub else 0.85,
        suspend_h=0.5 if is_cub else 0.4, spine_flex=6.5 if is_cub else 6.0,
        body_drop=-0.45, chest_p=1.5, neck_p=3.5, head_p=-4.5, ear_pin=2.0 if is_cub else 6.0,
        sway_yaw=2.2, sway_roll=2.6, tail_lift=32.0 if is_cub else 14.0, tail_yaw_amp=12.0 if is_cub else 7.0,
        stance_x_pad=0.65,
    )

    # 5. GALLOP — Explosive rotary big-cat gallop with sprint traction cleats & streaming tail!
    gal_L = 0.60 if is_cub else (0.60 if is_lns else 0.66)
    clips["gallop"] = make_gait(
        "gallop", gal_L, 28,
        phases={"bl": 0.0, "br": 0.14, "fl": 0.48, "fr": 0.64},
        duty=0.38, stride_len=24.5, lift_h=5.6, bounce=1.1 if is_cub else 1.0, suspend_h=3.2, spine_flex=13.5,
        body_drop=-0.6, chest_p=2.0, neck_p=6.0, head_p=-7.0, ear_pin=12.0 if is_cub else 28.0,
        squint=0.15 if is_cub else 0.45,
        hock_stance=20.0, sway_yaw=1.4, sway_roll=1.6, tail_lift=44.0 if is_cub else 32.0,
        tail_yaw_amp=8.0 if is_cub else 4.0, stance_x_pad=0.55,
    )

    # 6. ROAR (Male 3.40s 2-wave patrol bellow; Lioness 2.50s sharper Pride Contact Call) / CUB_CALL (Cub 1.60s squeaky mew!)
    def make_roar():
        if is_lns:
            L, N = 2.50, 50
            def frame(i, t):
                gather = pulse(t, 0.04, 0.30, 0.06, 0.18)
                w1_flank = pulse(t, 0.32, 0.28, 0.46, 0.38)
                w1_chest = pulse(t, 0.40, 0.30, 0.50, 0.40)
                w1_head = pulse(t, 0.48, 0.30, 0.54, 0.42)
                w2_head = pulse(t, 1.56, 0.18, 0.18, 0.32)
                bellow = _clamp(w1_head + 0.52 * w2_head, 0.0, 1.0)
                jaw_deg = _clamp(44.0 * w1_head + 24.0 * w2_head, 0.0, 46.0)
                dy = -0.25 * sc - 0.85 * sc * gather - 0.55 * sc * w1_chest
                dz = 0.55 * sc * gather - 0.95 * sc * w1_chest
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.0, dy, dz], "rotation": [1.5 * gather - 1.6 * w1_chest, 0.0, 0.0]},
                    "chest": {"rotation": [3.5 * gather - 5.5 * w1_chest, 0.0, 0.0]},
                    "waist": {"rotation": [-2.2 * gather + 4.2 * w1_flank, 0.0, 0.0]},
                    "hips": {"rotation": [1.2 * gather - 1.8 * w1_flank, 0.0, 0.0]},
                    "neck": {"rotation": [5.0 * gather - 6.5 * w1_head + 2.0 * w2_head, 0.0, 0.0]},
                    "head": {"rotation": [3.0 * gather - 8.5 * w1_head - 4.0 * w2_head, 0.0, 0.0]},
                    "jaw": {"rotation": [jaw_deg, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * bellow, 0.0, 0.0]},
                    "tongue_tip": {"rotation": [10.0 * bellow, 0.0, 0.0]},
                    "ear_left": {"rotation": [-22.0 * bellow, -14.0 * bellow, 10.0 * bellow]},
                    "ear_right": {"rotation": [-22.0 * bellow, 14.0 * bellow, -10.0 * bellow]},
                }
                rig.set_eyes(p, blink=pulse(t, 2.08, 0.07, 0.06, 0.10), squint=0.55 * bellow)
                rig.solve_legs(p, rest_targets(x_pad=0.30))
                rig.set_claws(p, fl=0.36 * bellow, fr=0.36 * bellow, hook=0.0)
                tail_y = 14.0 * w1_flank * math.sin(math.pi * _clamp((t - 0.30) / 1.2, 0.0, 1.0))
                return p, 16.0 * bellow, tail_y, 2.5 * w1_flank, [0.0, 0.0, 0.0]
            return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.08, mane_lag=0.08)

        L, N = 3.40, 68
        def frame(i, t):
            # Phase 1: deep lung gather
            gather = pulse(t, 0.04, 0.42, 0.08, 0.24)
            # Phase 2: slow rolling primary diaphragm wave (flanks -> chest -> neck/head megaphone)
            w1_flank = pulse(t, 0.44, 0.34, 0.50, 0.44)
            w1_chest = pulse(t, 0.56, 0.36, 0.56, 0.46)
            w1_head = pulse(t, 0.68, 0.38, 0.62, 0.46)
            # Phase 3: secondary trailing heavy bellow / grunt wave (classic real-lion cadence)
            w2_flank = pulse(t, 1.88, 0.24, 0.24, 0.36)
            w2_chest = pulse(t, 1.98, 0.26, 0.26, 0.36)
            w2_head = pulse(t, 2.08, 0.28, 0.28, 0.40)

            bellow = _clamp(w1_head + 0.68 * w2_head, 0.0, 1.0)
            jaw_deg = _clamp(52.0 * w1_head + 34.0 * w2_head, 0.0, 54.0)
            # All 4 paws stay firmly locked at y=0.00 while the chest/belly roll forward & down into the roar!
            dy = -0.25 * sc - 1.25 * sc * gather - 0.85 * sc * w1_chest - 0.65 * sc * w2_chest
            dz = 0.75 * sc * gather - 1.35 * sc * w1_chest - 0.85 * sc * w2_chest
            body_rx = 2.0 * gather - 1.8 * w1_chest + 1.4 * w2_chest
            chest_rx = 4.5 * gather - 6.5 * w1_chest - 2.5 * w2_chest
            waist_rx = -3.0 * gather + 5.5 * w1_flank + 4.5 * w2_flank
            hips_rx = 1.6 * gather - 2.4 * w1_flank - 2.0 * w2_flank
            # Megaphone throat extension: neck thrusts smoothly forward-level, head stares fiercely forward on wave 1 & nods heavy on wave 2
            neck_rx = 7.5 * gather - 3.5 * w1_head + 5.5 * w2_head
            head_rx = 4.5 * gather - 5.5 * w1_head - 3.5 * w2_head
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, dz], "rotation": [body_rx, 0.0, 0.0]},
                "chest": {"rotation": [chest_rx, 0.0, 0.0]},
                "waist": {"rotation": [waist_rx, 0.0, 0.0]},
                "hips": {"rotation": [hips_rx, 0.0, 0.0]},
                "neck": {"rotation": [neck_rx, 0.0, 0.0]},
                "head": {"rotation": [head_rx, 0.0, 0.0]},
                "jaw": {"rotation": [jaw_deg, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [6.0 * bellow, 0.0, 0.0]},
                "tongue_tip": {"rotation": [12.0 * bellow, 0.0, 0.0]},
                "ear_left": {"rotation": [-30.0 * bellow, -20.0 * bellow, 16.0 * bellow]},
                "ear_right": {"rotation": [-30.0 * bellow, 20.0 * bellow, -16.0 * bellow]},
            }
            rig.set_eyes(p, blink=pulse(t, 2.92, 0.08, 0.08, 0.12), squint=0.72 * bellow)
            rig.solve_legs(p, rest_targets(x_pad=0.35))
            # Powerful front-paw brace spread during the diaphragm bellow peak, relaxing back inside sheaths at rest!
            rig.set_claws(p, fl=0.48 * bellow, fr=0.48 * bellow, hook=0.0)
            # Slow heavy authoritative tail sweep (zero jitter)
            tail_y = 18.0 * w1_flank * math.sin(math.pi * _clamp((t - 0.45) / 1.4, 0.0, 1.0)) - 14.0 * w2_flank
            mane_drv = [-11.0 * w1_chest - 6.5 * w2_chest + 4.0 * gather, 0.0, 0.0]
            return p, 14.0 * bellow, tail_y, 3.0 * w1_flank + 2.5 * w2_flank, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.09, mane_lag=0.085)

    def make_cub_call():
        """Adorable squeaky 'mrr-row!' cub contact call (replaces territorial male roar on Cub!)."""
        L, N = 1.60, 36
        def frame(i, t):
            mew = pulse(t, 0.16, 0.24, 0.44, 0.34)
            chirp = pulse(t, 0.96, 0.14, 0.14, 0.24)
            call = _clamp(mew + 0.65 * chirp, 0.0, 1.0)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, -0.15 * sc + 0.45 * sc * call, -0.35 * sc * call], "rotation": [-3.5 * call, 0.0, 0.0]},
                "chest": {"rotation": [-5.0 * call, 0.0, 0.0]},
                "waist": {"rotation": [2.5 * call, 0.0, 0.0]},
                "hips": {"rotation": [2.0 * call, 0.0, 0.0]},
                "neck": {"rotation": [-12.0 * call, 0.0, 0.0]},
                "head": {"rotation": [-16.0 * mew - 10.0 * chirp, 0.0, 4.0 * mew]},
                "jaw": {"rotation": [34.0 * mew + 22.0 * chirp, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * call, 0.0, 0.0]},
                "tongue_tip": {"rotation": [10.0 * call, 0.0, 0.0]},
                "ear_left": {"rotation": [12.0 * call, 14.0 * call, 8.0 * call]},
                "ear_right": {"rotation": [12.0 * call, -14.0 * call, -8.0 * call]},
            }
            rig.set_eyes(p, wide=0.85 * call, pupil_scale=1.22, brow_y=0.20 * call, look_y=0.10 * call)
            rig.solve_legs(p, rest_targets(x_pad=0.25))
            wag = 18.0 * call * math.sin(2.0 * math.pi * t * 2.5)
            return p, 42.0 * call + 14.0, wag, 3.0 * call, [0.0, 0.0, 0.0]
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.07, mane_lag=0.07)

    if is_cub:
        clips["cub_call"] = make_cub_call()
    else:
        clips["roar"] = make_roar()

    # 7. BITE (0.75s) — Spring coil -> explosive fang lunge -> CRUSH SNAP at tick 7-8 (0.38s)!
    def make_bite():
        L, N = 0.75, 24
        def frame(i, t):
            coil = pulse(t, 0.0, 0.13, 0.03, 0.08)
            lunge = pulse(t, 0.15, 0.14, 0.16, 0.24)
            gape = ramp(t, ((0.0, 0.0), (0.14, 14.0), (0.29, 46.0), (0.38, 3.0), (0.50, 0.0), (L, 0.0)))
            snap = pulse(t, 0.36, 0.04, 0.04, 0.12)
            gf = gape / 46.0
            dy = -0.25 * sc - 2.0 * sc * coil - 0.9 * sc * lunge
            dz = 2.0 * sc * coil - 3.0 * sc * lunge
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, dz], "rotation": [-2.2 * coil + 2.8 * lunge, 0.0, 0.0]},
                "chest": {"rotation": [4.0 * coil - 3.5 * gf + 4.5 * snap, 0.0, 0.0]},
                "waist": {"rotation": [-3.0 * coil + 2.0 * lunge, 0.0, 0.0]},
                "hips": {"rotation": [-2.0 * coil + 1.5 * lunge, 0.0, 0.0]},
                "neck": {"rotation": [-8.0 * coil + 11.0 * lunge + 5.0 * snap, 0.0, 0.0]},
                "head": {"rotation": [-10.0 * coil - 18.0 * gf + 9.0 * snap, 0.0, 0.0]},
                "jaw": {"rotation": [gape, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [4.0 * gf, 0.0, 0.0]},
                "tongue_tip": {"rotation": [10.0 * gf, 0.0, 0.0]},
                "ear_left": {"rotation": ([10.0 * lunge, 10.0 * lunge, 6.0 * lunge] if is_cub else [-34.0 * lunge, -18.0 * lunge, 14.0 * lunge])},
                "ear_right": {"rotation": ([10.0 * lunge, -10.0 * lunge, -6.0 * lunge] if is_cub else [-34.0 * lunge, 18.0 * lunge, -14.0 * lunge])},
            }
            if is_cub:
                rig.set_eyes(p, blink=snap * 0.5, wide=0.72 * lunge, pupil_scale=1.24)
            else:
                rig.set_eyes(p, blink=snap * 0.7, squint=0.8 * lunge)
            targs = rest_targets(x_pad=0.65)
            for tag in ("fl", "fr"):
                targs[tag]["pole"] = [rig.fore[tag]["side"] * 0.42, 0.0, 1.0]
            rig.solve_legs(p, targs)
            rig.set_claws(p, fl=(0.24 if is_cub else 0.58) * lunge, fr=(0.24 if is_cub else 0.58) * lunge, hook=0.0)
            mane_drv = [-10.0 * lunge + 12.0 * snap, 0.0, 0.0]
            return p, 16.0 * lunge, 22.0 * lunge * math.sin(2.0 * math.pi * t * 3.5), 4.0 * snap, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.05, mane_lag=0.045)
    clips["bite"] = make_bite()

    # 8a/8b/8c. DIRECT-FK REAL-LION SWIPE ARSENAL (3 Approved Styles — Planted 3 Legs IK, Striking Arm Pure FK!)
    def make_fk_swipe(L, N, keys):
        def frame(i, t):
            bT_raw = _kvec(t, keys["bodyT"])
            bT = [bT_raw[0] * sc, bT_raw[1] * sc, bT_raw[2] * sc]
            bR = _kvec(t, keys["bodyR"])
            cR = _kvec(t, keys["chestR"])
            nR = _kvec(t, keys["neckR"])
            hR = _kvec(t, keys["headR"])
            jw = _kscal(t, keys["jaw"])
            pin = _clamp(jw / 30.0, 0.0, 1.0)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": bT, "rotation": bR},
                "chest": {"rotation": cR},
                "waist": {"rotation": [-bR[0] * 0.30, -cR[1] * 0.45, -cR[2] * 0.35]},
                "hips": {"rotation": [-bR[0] * 0.25, -cR[1] * 0.25, 0.0]},
                "neck": {"rotation": nR},
                "head": {"rotation": hR},
                "jaw": {"rotation": [jw * (0.35 if is_cub else 1.0), 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [jw * (0.04 if is_cub else 0.16), 0.0, 0.0]},
                "tongue_tip": {"rotation": [jw * (0.08 if is_cub else 0.30), 0.0, 0.0]},
                "ear_left": {"rotation": ([10.0 * pin, 12.0 * pin, 6.0 * pin] if is_cub else [-30.0 * pin, -18.0 * pin, 14.0 * pin])},
                "ear_right": {"rotation": ([10.0 * pin, -12.0 * pin, -6.0 * pin] if is_cub else [-30.0 * pin, 18.0 * pin, -14.0 * pin])},
            }
            if is_cub:
                # Playful Cub Paw-Bat: curious wide dilated eyes, perky ears & soft 35% playful milk-claw flick!
                rig.set_eyes(p, wide=0.82 * pin, pupil_scale=1.28, brow_y=0.18 * pin)
            else:
                rig.set_eyes(p, squint=0.78 * pin)
            targs = rest_targets(x_pad=0.35)
            # Striking right foreleg stays on pure Direct FK throughout with an anatomical elbow-tuck recovery (0.00 px clip!)
            fb = _kscal(t, ((0.0, 0.0), (0.04, 1.0), (L - 0.05, 1.0), (L, 0.0)))
            targs["fr"] = {
                "pos": list(targs["fr"]["pos"]),
                "fk": (_kvec(t, keys["fr1"]), _kvec(t, keys["fr2"]), _kvec(t, keys["frP"])),
                "fk_blend": fb,
            }
            rig.solve_legs(p, targs)
            # Striking right paw stays sheathed during early lift, SNAPS OUT across the swipe arc (35% playful flick on Cub; 100% lethal on Adults!), retracts cleanly!
            c_peak = 0.35 if is_cub else 1.0
            fr_claw = c_peak * _kscal(t, ((0.0, 0.0), (0.14, 0.0), (0.24, 1.0), (0.64, 1.0), (0.76, 0.0), (L, 0.0)))
            fl_brace = (0.0 if is_cub else keys.get("fl_brace", 0.0)) * pulse(t, 0.20, 0.14, 0.34, 0.18)
            rig.set_claws(p, fl=fl_brace, fr=fr_claw, hook=1.0 if fr_claw > 0.25 else 0.0)
            mane_drv = [-9.0 * pin, cR[1] * 1.15, cR[2] * 1.10]
            return p, 16.0 * pin, -cR[1] * 1.35, 3.5 * pin, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.05, mane_lag=0.045)

    # 8a. SWIPE (1.00s) — Style 1 · Wide Horizontal Hook Smack (24 px sweep clear of mane!)
    clips["swipe"] = make_fk_swipe(1.00, 32, {
        "bodyT": ((0.0, [0, -0.2, 0]), (0.24, [0.9, -0.6, 0.7]), (0.37, [1.1, -0.5, -0.2]),
                  (0.50, [0.9, -0.7, -1.1]), (0.66, [0.5, -0.4, -0.5]), (0.84, [0.2, -0.2, -0.1]), (1.00, [0, -0.2, 0])),
        "bodyR": ((0.0, [0, 0, 0]), (0.24, [-2, 10, 2]), (0.37, [-2, 4, 0]),
                  (0.50, [-1, -13, -3]), (0.66, [1, -11, -2]), (1.00, [0, 0, 0])),
        "chestR": ((0.0, [0, 0, 0]), (0.24, [-2, 14, 3]), (0.37, [-3, 5, 1]),
                   (0.50, [-2, -17, -4]), (0.66, [2, -13, -2]), (1.00, [0, 0, 0])),
        "neckR": ((0.0, [0, 0, 0]), (0.24, [2, -12, -2]), (0.37, [2, -4, 0]),
                  (0.50, [3, 14, 3]), (0.66, [2, 10, 2]), (1.00, [0, 0, 0])),
        "headR": ((0.0, [0, 0, 0]), (0.24, [2, -10, -2]), (0.37, [2, -4, 0]),
                  (0.50, [2, 12, 3]), (0.66, [2, 8, 2]), (1.00, [0, 0, 0])),
        "jaw": ((0.0, 0), (0.24, 14), (0.37, 24), (0.50, 36), (0.66, 22), (1.00, 0)),
        "fr1": ((0.0, [0, 0, 0]), (0.24, [-62, 52, 18]), (0.37, [-84, 22, 10]),
                (0.50, [-78, -32, -12]), (0.66, [-58, -32, -10]), (0.82, [-26, -8, -2]), (1.00, [0, 0, 0])),
        "fr2": ((0.0, [0, 0, 0]), (0.24, [25, 65, 0]), (0.37, [8, 78, 0]),
                (0.50, [28, 82, 0]), (0.66, [26, 48, 0]), (0.82, [-24, 10, 0]), (1.00, [0, 0, 0])),
        "frP": ((0.0, [0, 0, 0]), (0.09, [0, 0, 0]), (0.24, [70, 0, 0]), (0.37, [76, 0, 0]),
                (0.50, [62, 0, 0]), (0.66, [28, 0, 0]), (0.82, [14, 0, 0]), (1.00, [0, 0, 0])),
    })

    # 8b. SWIPE_HEAVY (1.05s) — Style 2 · High Overhead-Outward Club (Male pride-fight takedown blow!)
    if kind == "male":
        clips["swipe_heavy"] = make_fk_swipe(1.05, 34, {
        "fl_brace": 0.38,
        "bodyT": ((0.0, [0, -0.2, 0]), (0.28, [1.0, -0.4, 1.0]), (0.41, [1.1, -0.4, 0.0]),
                  (0.54, [0.8, -0.9, -1.3]), (0.70, [0.4, -0.5, -0.6]), (0.88, [0.1, -0.2, -0.1]), (1.05, [0, -0.2, 0])),
        "bodyR": ((0.0, [0, 0, 0]), (0.28, [-4, 11, 3]), (0.41, [-3, 4, 1]),
                  (0.54, [2, -13, -3]), (0.70, [2, -10, -2]), (1.05, [0, 0, 0])),
        "chestR": ((0.0, [0, 0, 0]), (0.28, [-4, 15, 4]), (0.41, [-3, 5, 1]),
                   (0.54, [3, -17, -4]), (0.70, [3, -12, -2]), (1.05, [0, 0, 0])),
        "neckR": ((0.0, [0, 0, 0]), (0.28, [4, -13, -3]), (0.41, [3, -4, 0]),
                  (0.54, [1, 14, 3]), (0.70, [1, 9, 2]), (1.05, [0, 0, 0])),
        "headR": ((0.0, [0, 0, 0]), (0.28, [3, -11, -2]), (0.41, [2, -4, 0]),
                  (0.54, [1, 12, 3]), (0.70, [1, 8, 2]), (1.05, [0, 0, 0])),
        "jaw": ((0.0, 0), (0.28, 16), (0.41, 28), (0.54, 38), (0.70, 20), (1.05, 0)),
        "fr1": ((0.0, [0, 0, 0]), (0.28, [-106, 42, 24]), (0.41, [-86, 14, 12]),
                (0.54, [-66, -34, -14]), (0.70, [-52, -24, -8]), (0.88, [-24, -6, -2]), (1.05, [0, 0, 0])),
        "fr2": ((0.0, [0, 0, 0]), (0.28, [38, 55, 0]), (0.41, [10, 75, 0]),
                (0.54, [24, 78, 0]), (0.70, [10, 38, 0]), (0.88, [-24, 8, 0]), (1.05, [0, 0, 0])),
        "frP": ((0.0, [0, 0, 0]), (0.28, [65, 0, 0]), (0.41, [78, 0, 0]),
                (0.54, [44, 0, 0]), (0.70, [20, 0, 0]), (0.88, [12, 0, 0]), (1.05, [0, 0, 0])),
    })

    # 8c. SWIPE_QUICK (0.90s) — Style 3 · Fast Cat-Boxer Sparring Hook (snappy boxing cuff!)
    clips["swipe_quick"] = make_fk_swipe(0.90, 28, {
        "bodyT": ((0.0, [0, -0.2, 0]), (0.22, [0.8, -0.6, 0.6]), (0.34, [1.0, -0.5, -0.2]),
                  (0.45, [0.8, -0.5, -0.9]), (0.60, [0.4, -0.3, -0.3]), (0.76, [0.1, -0.2, -0.1]), (0.90, [0, -0.2, 0])),
        "bodyR": ((0.0, [0, 0, 0]), (0.22, [-2, 9, 2]), (0.34, [-2, 3, 0]),
                  (0.45, [-1, -12, -3]), (0.58, [0, -8, -1]), (0.90, [0, 0, 0])),
        "chestR": ((0.0, [0, 0, 0]), (0.22, [-2, 12, 3]), (0.34, [-3, 4, 1]),
                   (0.45, [-2, -16, -4]), (0.58, [1, -10, -2]), (0.90, [0, 0, 0])),
        "neckR": ((0.0, [0, 0, 0]), (0.22, [2, -10, -2]), (0.34, [2, -3, 0]),
                  (0.45, [2, 13, 3]), (0.58, [1, 8, 1]), (0.90, [0, 0, 0])),
        "headR": ((0.0, [0, 0, 0]), (0.22, [2, -9, -2]), (0.34, [2, -3, 0]),
                  (0.45, [2, 11, 3]), (0.58, [1, 7, 1]), (0.90, [0, 0, 0])),
        "jaw": ((0.0, 0), (0.22, 12), (0.34, 22), (0.45, 32), (0.58, 16), (0.90, 0)),
        "fr1": ((0.0, [0, 0, 0]), (0.22, [-68, 44, 22]), (0.34, [-88, 18, 8]),
                (0.45, [-74, -38, -14]), (0.60, [-56, -22, -6]), (0.76, [-26, -6, -2]), (0.90, [0, 0, 0])),
        "fr2": ((0.0, [0, 0, 0]), (0.22, [48, 72, 0]), (0.34, [12, 82, 0]),
                (0.45, [42, 85, 0]), (0.60, [20, 42, 0]), (0.76, [-24, 8, 0]), (0.90, [0, 0, 0])),
        "frP": ((0.0, [0, 0, 0]), (0.09, [0, 0, 0]), (0.22, [68, 0, 0]), (0.34, [78, 0, 0]),
                (0.45, [52, 0, 0]), (0.60, [22, 0, 0]), (0.76, [12, 0, 0]), (0.90, [0, 0, 0])),
    })

    # 8d. SWIPE_COMBO (1.45s) — Rearing 1-2 Pride-King Boxing Flurry (Right Hook -> Weight Shift -> Left Hook -> Slam!)
    def make_swipe_combo():
        L, N = 1.45, 44
        def frame(i, t):
            rear = _kscal(t, ((0.0, 0.0), (0.18, 0.85), (0.32, 1.0), (1.02, 0.92), (1.22, 0.0), (L, 0.0)))
            slam = pulse(t, 1.14, 0.08, 0.05, 0.16)
            # Torso twists into RIGHT hook (0.30..0.52), shifts hard across into LEFT hook (0.68..0.92)!
            bT_raw = _kvec(t, ((0.0, [0, -0.2, 0]), (0.22, [0.9, 1.4, 2.2]), (0.48, [1.2, 1.8, 0.8]),
                               (0.70, [-1.0, 1.6, 1.2]), (0.92, [-1.2, 1.3, 0.2]),
                               (1.20, [0.0, -2.0, -1.2]), (L, [0, -0.2, 0])))
            bR = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [-18, 11, 3]), (0.48, [-20, -14, -4]),
                           (0.68, [-19, -12, -3]), (0.92, [-17, 15, 4]), (1.20, [4, 0, 0]), (L, [0, 0, 0])))
            cR = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [-6, 14, 4]), (0.48, [-5, -18, -5]),
                           (0.68, [-5, -14, -4]), (0.92, [-4, 18, 5]), (1.20, [4, 0, 0]), (L, [0, 0, 0])))
            nR = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [15, -13, -3]), (0.48, [16, 16, 4]),
                           (0.68, [15, 13, 3]), (0.92, [14, -17, -4]), (1.20, [-4, 0, 0]), (L, [0, 0, 0])))
            hR = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [9, -10, -2]), (0.48, [10, 14, 3]),
                           (0.68, [10, 11, 2]), (0.92, [9, -14, -3]), (1.20, [-4, 0, 0]), (L, [0, 0, 0])))
            jw = _kscal(t, ((0.0, 0), (0.24, 22), (0.48, 40), (0.70, 26), (0.92, 42), (1.22, 10), (L, 0)))
            pin = _clamp(max(rear, jw / 32.0), 0.0, 1.0)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [bT_raw[0] * sc, bT_raw[1] * sc, bT_raw[2] * sc], "rotation": bR},
                "chest": {"rotation": cR},
                "waist": {"rotation": [4.0 * rear, -cR[1] * 0.40, -cR[2] * 0.30]},
                "hips": {"rotation": [6.0 * rear, -cR[1] * 0.20, 0.0]},
                "neck": {"rotation": nR},
                "head": {"rotation": hR},
                "jaw": {"rotation": [jw, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [jw * 0.14, 0.0, 0.0]},
                "tongue_tip": {"rotation": [jw * 0.25, 0.0, 0.0]},
                "ear_left": {"rotation": [-30.0 * pin, -18.0 * pin, 14.0 * pin]},
                "ear_right": {"rotation": [-30.0 * pin, 18.0 * pin, -14.0 * pin]},
            }
            rig.set_eyes(p, squint=0.78 * pin)
            targs = rest_targets(x_pad=0.65)
            for tag in ("bl", "br"):
                targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 16.0 * rear + 10.0 * slam, 12.0, 56.0)
            # BOTH forelegs lift into pure Direct FK during the rearing 1-2 flurry, then hand off cleanly to IK touchdown!
            fb = _kscal(t, ((0.0, 0.0), (0.14, 1.0), (0.98, 1.0), (1.12, 0.0), (L, 0.0)))
            fr1 = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [-58, 48, 22]), (0.36, [-78, 18, 10]),
                            (0.48, [-66, -34, -14]), (0.70, [-36, 12, 8]), (0.94, [-42, 20, 12]),
                            (1.16, [-14, 0, 0]), (L, [0, 0, 0])))
            fr2 = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [38, 65, 0]), (0.36, [12, 78, 0]),
                            (0.48, [34, 82, 0]), (0.70, [52, 24, 0]), (0.94, [48, 20, 0]),
                            (1.16, [14, 0, 0]), (L, [0, 0, 0])))
            frP = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [66, 0, 0]), (0.36, [76, 0, 0]),
                            (0.48, [58, 0, 0]), (0.70, [34, 0, 0]), (0.94, [30, 0, 0]),
                            (1.12, [0, 0, 0]), (L, [0, 0, 0])))
            # Mirrored Left Foreleg (fl): -ry = outward left (+X), +ry = across right (-X), -ry on fl2 = palm inward!
            fl1 = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [-36, -16, -10]), (0.48, [-42, -24, -14]),
                            (0.68, [-62, -48, -22]), (0.80, [-80, -18, -10]), (0.92, [-68, 34, 14]),
                            (1.16, [-14, 0, 0]), (L, [0, 0, 0])))
            fl2 = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [48, -20, 0]), (0.48, [54, -26, 0]),
                            (0.68, [36, -66, 0]), (0.80, [10, -78, 0]), (0.92, [32, -82, 0]),
                            (1.16, [14, 0, 0]), (L, [0, 0, 0])))
            flP = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [34, 0, 0]), (0.48, [38, 0, 0]),
                            (0.68, [66, 0, 0]), (0.80, [76, 0, 0]), (0.92, [52, 0, 0]),
                            (1.12, [0, 0, 0]), (L, [0, 0, 0])))
            set_arc = pulse(t, 0.96, 0.08, 0.04, 0.14)
            fr_pos = [targs["fr"]["pos"][0], targs["fr"]["pos"][1] + 3.4 * sc * set_arc, targs["fr"]["pos"][2]]
            fl_pos = [targs["fl"]["pos"][0], targs["fl"]["pos"][1] + 3.4 * sc * set_arc, targs["fl"]["pos"][2]]
            targs["fr"] = {"pos": fr_pos, "fk": (fr1, fr2, frP), "fk_blend": fb}
            targs["fl"] = {"pos": fl_pos, "fk": (fl1, fl2, flP), "fk_blend": fb}
            rig.solve_legs(p, targs)
            # 1-2 Boxing Flurry: Right claws SNAP OUT on Hook 1 (0.20..0.58), Left claws SNAP OUT on Hook 2 (0.60..1.00), hind traction anchor!
            fr_c = _kscal(t, ((0.0, 0.0), (0.16, 0.0), (0.24, 1.0), (0.54, 1.0), (0.66, 0.0), (L, 0.0)))
            fl_c = _kscal(t, ((0.0, 0.0), (0.56, 0.0), (0.66, 1.0), (0.96, 1.0), (1.08, 0.0), (L, 0.0)))
            rig.set_claws(p, fl=fl_c, fr=fr_c, bl=0.50 * rear, br=0.50 * rear, hook=1.0 if max(fl_c, fr_c) > 0.25 else 0.0)
            mane_drv = [-10.0 * rear + 10.0 * slam, cR[1] * 1.15, cR[2] * 1.15]
            return p, 54.0 * rear + 12.0 * slam, -cR[1] * 1.4, 4.0 * slam, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.055, mane_lag=0.05)
    if kind == "male":
        clips["swipe_combo"] = make_swipe_combo()

    # 8e. JUMP_SMACK (1.00s) — Bounding Mid-Air Hook Smack! (Leap straight out of the gallop -> Mid-Air Torso-Whip Direct-FK Smack -> Land IK!)
    # The Motion Studio phase 3, step 4 (BUGS 375): it is played out of a gallop, so it carries its own travel (a path
    # note, at the gallop clip's own speed from its first tick, easing to a stop as it lands) and starts where the old
    # standing coil let go (0.20 s into the old 1.20 s timeline, whose keys are kept): a coil in place stopped a running
    # lioness dead. Its feet are solved against the path: planted where they stand, moving with the body in the air,
    # planted again where they land.
    def make_jump_smack():
        L0, T0 = 1.20, 0.20                     # the old timeline (its keys) and where the leap now starts on it
        L, N = L0 - T0, 32
        v = walk_speeds["gallop"]
        def path(t):
            return travel(t + T0, v, T0, T0, 0.72, 0.80)
        dz_end = -path(L)
        def frame(i, t):
            dz = -path(t)
            t = t + T0
            coil = pulse(t, 0.0, 0.18, 0.04, 0.10)
            u_air = _clamp((t - 0.22) / 0.56, 0.0, 1.0)
            arc = math.sin(math.pi * u_air) if 0.22 <= t <= 0.78 else 0.0
            land = pulse(t, 0.76, 0.08, 0.06, 0.22)
            # Forward-diagonal leap with mid-air torso whip INTO the apex right-paw smack!
            bT_raw = _kvec(t, ((0.0, [0.0, -0.2, 0.0]), (0.18, [0.6, -4.0, 3.0]),
                               (0.38, [1.4, 7.6, -2.5]), (0.52, [1.2, 9.6, -5.8]),
                               (0.64, [0.4, 6.2, -6.8]), (0.82, [0.0, -2.6, -3.2]), (L0, [0.0, -0.2, 0.0])))
            bR = _kvec(t, ((0.0, [0, 0, 0]), (0.18, [7, 10, 2]), (0.38, [-14, 14, 4]),
                           (0.54, [-4, -18, -5]), (0.68, [10, -14, -3]), (0.84, [5, -4, 0]), (L0, [0, 0, 0])))
            cR = _kvec(t, ((0.0, [0, 0, 0]), (0.18, [5, 12, 3]), (0.38, [-6, 16, 4]),
                           (0.54, [-2, -22, -6]), (0.68, [5, -15, -3]), (0.84, [4, -4, 0]), (L0, [0, 0, 0])))
            nR = _kvec(t, ((0.0, [0, 0, 0]), (0.18, [6, -10, -2]), (0.38, [8, -14, -3]),
                           (0.54, [4, 18, 4]), (0.68, [-4, 12, 3]), (0.84, [-4, 3, 0]), (L0, [0, 0, 0])))
            hR = _kvec(t, ((0.0, [0, 0, 0]), (0.18, [-12, -8, -2]), (0.38, [4, -12, -3]),
                           (0.54, [3, 16, 4]), (0.68, [-5, 10, 2]), (0.84, [-5, 2, 0]), (L0, [0, 0, 0])))
            jw = _kscal(t, ((0.0, 0), (0.22, 14), (0.42, 28), (0.56, 42), (0.72, 20), (0.90, 0), (L0, 0)))
            pin = _clamp(max(coil * 0.6, arc, jw / 32.0), 0.0, 1.0)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [bT_raw[0] * sc, bT_raw[1] * sc, bT_raw[2] * sc], "rotation": bR},
                "chest": {"rotation": cR},
                "waist": {"rotation": [-7.0 * coil + 10.0 * arc - 4.0 * land, -cR[1] * 0.45, -cR[2] * 0.35]},
                "hips": {"rotation": [-6.0 * coil + 8.0 * arc - 3.0 * land, -cR[1] * 0.25, 0.0]},
                "neck": {"rotation": nR},
                "head": {"rotation": hR},
                "jaw": {"rotation": [jw, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [jw * 0.14, 0.0, 0.0]},
                "tongue_tip": {"rotation": [jw * 0.25, 0.0, 0.0]},
                "ear_left": {"rotation": [-32.0 * pin, -18.0 * pin, 14.0 * pin]},
                "ear_right": {"rotation": [-32.0 * pin, 18.0 * pin, -14.0 * pin]},
            }
            rig.set_eyes(p, squint=0.80 * pin)
            targs = rest_targets(x_pad=0.55)
            # Smooth IK <-> Direct-FK phase blend strictly while airborne so takeoff & touchdown are 100% ground-IK clean!
            fb_fr = _kscal(t, ((0.0, 0.0), (0.26, 0.0), (0.34, 1.0), (0.62, 1.0), (0.72, 0.0), (L0, 0.0)))
            fb_air = _kscal(t, ((0.0, 0.0), (0.28, 0.0), (0.36, 1.0), (0.62, 1.0), (0.72, 0.0), (L0, 0.0)))
            # Right foreleg: wide outward cock mid-leap -> EXPLOSIVE horizontal cross-body apex smack!
            fr1 = _kvec(t, ((0.26, [-36, 16, 8]), (0.38, [-76, 52, 22]), (0.48, [-90, 18, 10]),
                            (0.58, [-80, -38, -14]), (0.70, [-48, -16, -4]), (0.80, [-14, 0, 0])))
            fr2 = _kvec(t, ((0.26, [44, 24, 0]), (0.38, [30, 68, 0]), (0.48, [10, 80, 0]),
                            (0.58, [28, 84, 0]), (0.70, [32, 24, 0]), (0.80, [10, 0, 0])))
            frP = _kvec(t, ((0.26, [24, 0, 0]), (0.38, [68, 0, 0]), (0.48, [78, 0, 0]),
                            (0.58, [60, 0, 0]), (0.70, [14, 0, 0]), (0.80, [0, 0, 0])))
            # Left foreleg: athletic mid-air tuck -> reaches down cleanly for landing cushion!
            fl1 = _kvec(t, ((0.28, [-22, 0, 0]), (0.42, [-42, -16, -12]), (0.58, [-52, -10, -8]), (0.74, [-22, 0, 0])))
            fl2 = _kvec(t, ((0.28, [30, 0, 0]), (0.42, [74, 0, 0]), (0.58, [54, 0, 0]), (0.74, [16, 0, 0])))
            flP = _kvec(t, ((0.28, [12, 0, 0]), (0.42, [44, 0, 0]), (0.58, [34, 0, 0]), (0.74, [0, 0, 0])))
            # Hind legs: powerful explosive backward trail mid-air -> sweep under body for landing!
            b_fk = (
                _kvec(t, ((0.28, [18, 0, 0]), (0.46, [44, 0, 0]), (0.64, [12, 0, 0]), (0.76, [-6, 0, 0]))),
                _kvec(t, ((0.28, [-10, 0, 0]), (0.46, [-18, 0, 0]), (0.64, [-24, 0, 0]), (0.76, [-8, 0, 0]))),
                _kvec(t, ((0.28, [12, 0, 0]), (0.46, [24, 0, 0]), (0.64, [28, 0, 0]), (0.76, [10, 0, 0]))),
                _kvec(t, ((0.28, [10, 0, 0]), (0.46, [34, 0, 0]), (0.64, [16, 0, 0]), (0.76, [0, 0, 0]))),
            )
            air_h = 6.0 * sc * arc
            targs["fr"] = {"pos": [targs["fr"]["pos"][0], targs["fr"]["pos"][1] + air_h, targs["fr"]["pos"][2] - 2.4 * sc * land],
                           "fk": (fr1, fr2, frP), "fk_blend": fb_fr}
            targs["fl"] = {"pos": [targs["fl"]["pos"][0], targs["fl"]["pos"][1] + air_h, targs["fl"]["pos"][2] - 2.4 * sc * land],
                           "fk": (fl1, fl2, flP), "fk_blend": fb_air}
            for tag in ("bl", "br"):
                targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 22.0 * coil + 14.0 * land, 12.0, 56.0)
                targs[tag]["pos"][1] += 4.5 * sc * arc
                targs[tag]["pos"][2] -= 2.2 * sc * land
                targs[tag]["fk"] = b_fk
                targs[tag]["fk_blend"] = fb_air
            # against the path: a foot planted where it stood (its leg pushes back as the body goes), with the body in
            # the air, planted where it lands (it reaches forward for it)
            for tag, w in (("fr", fb_fr), ("fl", fb_air), ("bl", fb_air), ("br", fb_air)):
                targs[tag]["pos"][2] += on_path(w, t >= 0.5, dz, dz_end)
            p["root"]["position"] = [0.0, 0.0, dz]
            rig.solve_legs(p, targs)
            p["root"]["position"] = [0.0, 0.0, 0.0]
            # Hind launch cleats on coil; right smacking paw explodes 100% splayed mid-air -> retracts cleanly on landing!
            fr_c = _kscal(t, ((0.0, 0.0), (0.24, 0.0), (0.34, 1.0), (0.62, 1.0), (0.72, 0.0), (L0, 0.0)))
            fl_c = _kscal(t, ((0.0, 0.0), (0.28, 0.0), (0.38, 0.68), (0.60, 0.68), (0.70, 0.0), (L0, 0.0)))
            rig.set_claws(p, fl=fl_c, fr=fr_c, bl=0.65 * coil, br=0.65 * coil, hook=1.0 if arc > 0.2 else 0.0)
            mane_drv = [-14.0 * arc + 10.0 * land, cR[1] * 1.0, cR[2] * 1.0]
            return p, 34.0 * coil + 36.0 * arc + 14.0 * land, -cR[1] * 1.35, -5.0 * arc + 4.0 * land, mane_drv
        made = _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.05, mane_lag=0.045)
        made["timeline"] = {"0.0": path_note(L, path)}
        return made
    if not is_cub:
        clips["jump_smack"] = make_jump_smack()

    # 8f. STALK_LEAP_BITE (1.45s) — Seamless 0-deg Chain from STALK -> Torpedo Leap -> Clamping Throat Bite -> Stand!
    # The Motion Studio phase 3, step 4 (BUGS 375): the leap carries its own travel (a path note: still through the coil,
    # easing up to the gallop clip's own speed as the hind legs drive, held through the flight, easing to a stop as it
    # lands on its bite at 0.80 s), its feet solved against it: planted where they stand, moving with the body in the
    # air, planted where they land.
    def make_stalk_leap_bite():
        L, N = 1.45, 44
        v = walk_speeds["gallop"]
        def path(t):
            return travel(t, v, 0.26, 0.36, 0.70, 0.80)
        dz_end = -path(L)
        def frame(i, t):
            dz = -path(t)
            # Starts at t=0.0 in EXACT new belly-low `stalk` baseline -> deeper coiled hind-quarter gather before launch!
            st_drop = -6.02 if is_lns else -5.42
            st_coil = -6.65 if is_lns else -6.05
            st_base = _kscal(t, ((0.0, 1.0), (0.28, 1.0), (0.44, 0.0), (L, 0.0)))
            coil = pulse(t, 0.04, 0.16, 0.08, 0.10)
            u_air = _clamp((t - 0.30) / 0.48, 0.0, 1.0)
            arc = math.sin(math.pi * u_air) if 0.30 <= t <= 0.78 else 0.0
            clamp_b = pulse(t, 0.76, 0.08, 0.22, 0.28)
            # Low torpedo leap trajectory (crisp coiled gather -> vertical launch & landing clearance) -> clamping bite -> rise to idle
            bT_raw = _kvec(t, ((0.0, [0.0, st_drop, 0.0]), (0.24, [0.0, st_coil, 3.2]),
                               (0.42, [0.0, 7.6, -2.8]), (0.58, [0.0, 9.4, -6.8]),
                               (0.70, [0.0, 5.2, -6.6]), (0.82, [0.0, -2.8, -5.6]),
                               (1.00, [0.0, -2.0, -3.4]), (L, [0.0, -0.20, 0.0])))
            bR = _kvec(t, ((0.0, [0.0, 0, 0]), (0.24, [6.5, 0, 0]), (0.44, [-16.0, 0, 0]),
                           (0.62, [8.0, 0, 0]), (0.82, [8.5, 0, 0]), (1.02, [4.0, 0, 0]), (L, [0.0, 0, 0])))
            cR = _kvec(t, ((0.0, [9.5, 0, 0]), (0.24, [11.5, 0, 0]), (0.46, [-10.0, 0, 0]),
                           (0.66, [4.0, 0, 0]), (0.84, [8.0, 0, 0]), (1.05, [4.0, 0, 0]), (L, [0.0, 0, 0])))
            wR = _kvec(t, ((0.0, [0.0, 0, 0]), (0.24, [-8.5, 0, 0]), (0.48, [16.0, 0, 0]),
                           (0.80, [-6.0, 0, 0]), (1.05, [-2.0, 0, 0]), (L, [0.0, 0, 0])))
            hP = _kvec(t, ((0.0, [-3.3, 0, 0]), (0.24, [-9.5, 0, 0]), (0.48, [11.5, 0, 0]),
                           (0.80, [-4.0, 0, 0]), (1.05, [-2.0, 0, 0]), (L, [0.0, 0, 0])))
            nR = _kvec(t, ((0.0, [13.5, 0, 0]), (0.24, [15.0, 0, 0]), (0.48, [-6.0, 0, 0]),
                           (0.68, [6.0, 0, 0]), (0.84, [18.0, 0, 0]), (1.02, [10.0, 0, 0]), (L, [0.0, 0, 0])))
            hdR = _kvec(t, ((0.0, [-22.5, 0, 0]), (0.24, [-26.0, 0, 0]), (0.50, [-16.0, 0, 0]),
                            (0.68, [-10.0, 0, 0]), (0.82, [11.0, 0, 0]), (0.98, [6.0, 0, 0]), (L, [0.0, 0, 0])))
            # Jaws explode open to 52 deg mid-leap -> CRUSH SHUT to 4 deg on touchdown at t=0.80!
            jw = _kscal(t, ((0.0, 0.0), (0.28, 6.0), (0.50, 42.0), (0.68, 52.0),
                            (0.80, 4.0), (1.00, 3.0), (1.18, 0.0), (L, 0.0)))
            gf = jw / 52.0
            pin = _clamp(max(st_base * 0.85, arc, clamp_b), 0.0, 1.0)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [bT_raw[0] * sc, bT_raw[1] * sc, bT_raw[2] * sc], "rotation": bR},
                "chest": {"rotation": cR},
                "waist": {"rotation": wR},
                "hips": {"rotation": hP},
                "neck": {"rotation": nR},
                "head": {"rotation": hdR},
                "jaw": {"rotation": [jw, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [6.0 * gf, 0.0, 0.0]},
                "tongue_tip": {"rotation": [12.0 * gf, 0.0, 0.0]},
                "ear_left": {"rotation": [-30.0 * pin, -15.0 * pin, 11.0 * pin]},
                "ear_right": {"rotation": [-30.0 * pin, 15.0 * pin, -11.0 * pin]},
            }
            rig.set_eyes(p, blink=pulse(t, 0.79, 0.04, 0.04, 0.10) * 0.65, squint=0.78 * pin)
            targs = rest_targets(x_pad=1.35 * st_base + 0.45 * (1.0 - st_base))
            # Engage Direct FK strictly once airborne (0.40..0.64) so takeoff & touchdown are 100% exact ground-IK!
            fb_air = _kscal(t, ((0.0, 0.0), (0.36, 0.0), (0.44, 1.0), (0.60, 1.0), (0.68, 0.0), (L, 0.0)))
            air_h = 7.2 * sc * arc
            # BOTH forelegs spear forward & wide open in Direct FK (palms turned inward to hook prey's shoulders!)
            for tag, s_sign in (("fl", 1), ("fr", -1)):
                f1 = _kvec(t, ((0.36, [-36, 0, 0]), (0.48, [-84, -s_sign * 18, -s_sign * 12]),
                               (0.60, [-76, -s_sign * 10, -s_sign * 6]), (0.70, [-30, 0, 0])))
                f2 = _kvec(t, ((0.36, [24, 0, 0]), (0.48, [16, -s_sign * 42, 0]),
                               (0.60, [14, -s_sign * 28, 0]), (0.70, [16, 0, 0])))
                fP = _kvec(t, ((0.36, [22, 0, 0]), (0.48, [68, 0, 0]), (0.60, [48, 0, 0]), (0.70, [0, 0, 0])))
                targs[tag]["pos"][1] += air_h
                targs[tag]["pos"][2] -= (4.2 * clamp_b + 5.5 * arc) * sc
                targs[tag]["pole"] = [s_sign * (0.64 * st_base + 0.50 * (1.0 - st_base)), 0.24 * st_base, 1.0]
                targs[tag]["fk"] = (f1, f2, fP)
                targs[tag]["fk_blend"] = fb_air
            # Hind legs drive explosively straight back in Direct FK during the torpedo flight!
            b_fk = (
                _kvec(t, ((0.36, [18, 0, 0]), (0.50, [46, 0, 0]), (0.62, [22, 0, 0]), (0.70, [-6, 0, 0]))),
                _kvec(t, ((0.36, [-14, 0, 0]), (0.50, [-14, 0, 0]), (0.62, [-20, 0, 0]), (0.70, [-8, 0, 0]))),
                _kvec(t, ((0.36, [14, 0, 0]), (0.50, [22, 0, 0]), (0.62, [22, 0, 0]), (0.70, [8, 0, 0]))),
                _kvec(t, ((0.36, [10, 0, 0]), (0.50, [34, 0, 0]), (0.62, [16, 0, 0]), (0.70, [0, 0, 0]))),
            )
            for tag in ("bl", "br"):
                targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + (50.0 - rig.hind[tag]["rest_hock"]) * st_base + 8.0 * coil + 12.0 * clamp_b, 12.0, 56.0)
                targs[tag]["pos"][1] += 5.5 * sc * arc
                targs[tag]["pos"][2] += (5.2 * arc - 3.6 * clamp_b) * sc
                targs[tag]["fk"] = b_fk
                targs[tag]["fk_blend"] = fb_air
            # against the path: a foot planted where it stood (its leg pushes back as the body goes), with the body in
            # the air, planted where it lands (it reaches forward for it)
            for tag in ("fl", "fr", "bl", "br"):
                targs[tag]["pos"][2] += on_path(fb_air, t >= 0.54, dz, dz_end)
            p["root"]["position"] = [0.0, 0.0, dz]
            rig.solve_legs(p, targs)
            p["root"]["position"] = [0.0, 0.0, 0.0]
            # Silent 0% during stalk -> hind cleats on launch -> BOTH front talons flare 100% mid-leap & clamp!
            f_c = _kscal(t, ((0.0, 0.0), (0.30, 0.0), (0.42, 1.0), (0.72, 1.0), (0.98, 0.72), (1.16, 0.0), (L, 0.0)))
            b_c = _kscal(t, ((0.0, 0.0), (0.16, 0.0), (0.26, 0.70), (0.38, 0.0), (L, 0.0)))
            rig.set_claws(p, fl=f_c, fr=f_c, bl=b_c, br=b_c, hook=1.0 if arc > 0.25 else 0.0)
            twitch = 24.0 * coil * math.sin(2.0 * math.pi * t * 6.5)
            mane_drv = [-14.0 * arc + 11.0 * clamp_b, 0.0, 0.0]
            # Slight mane_chest lift while ultra-low in stalk coil so chest fringe clears ground cleanly!
            m_ch_t = [0.0, 1.8 * sc * (st_base * 0.6 + coil * 0.5), -0.6 * sc * coil]
            return p, 24.0 * st_base + 24.0 * coil + 36.0 * arc + 16.0 * clamp_b, twitch, -6.0 * arc + 5.0 * clamp_b, mane_drv, m_ch_t
        made = _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.05, mane_lag=0.045)
        made["timeline"] = {"0.0": path_note(L, path)}
        return made
    if not is_cub:
        clips["stalk_leap_bite"] = make_stalk_leap_bite()

    # 8g. GALLOP_SWAT (0.95s) — Mid-Sprint Running Hindquarter Trip-Swat (forward bounding momentum + Direct-FK extended hook!)
    def make_gallop_swat():
        L, N = 0.95, 30
        def frame(i, t):
            u = t / L
            surge = math.sin(math.pi * u)
            reach_k = pulse(t, 0.16, 0.22, 0.18, 0.28)
            bT_raw = _kvec(t, ((0.0, [0.0, -0.4, 0.0]), (0.26, [0.6, 2.2, -3.2]),
                               (0.46, [0.8, 3.0, -5.2]), (0.68, [0.3, -1.2, -2.8]), (L, [0.0, -0.4, 0.0])))
            bR = _kvec(t, ((0.0, [2, 0, 0]), (0.26, [-7, 9, 2]), (0.46, [-4, -14, -4]),
                           (0.68, [5, -6, -1]), (L, [2, 0, 0])))
            cR = _kvec(t, ((0.0, [2, 0, 0]), (0.26, [-6, 12, 3]), (0.46, [-3, -18, -5]),
                           (0.68, [4, -7, -2]), (L, [2, 0, 0])))
            nR = _kvec(t, ((0.0, [5, 0, 0]), (0.26, [4, -10, -2]), (0.46, [6, 15, 3]),
                           (0.68, [4, 6, 1]), (L, [5, 0, 0])))
            hR = _kvec(t, ((0.0, [-6, 0, 0]), (0.26, [-4, -9, -2]), (0.46, [-3, 13, 3]),
                           (0.68, [-5, 5, 1]), (L, [-6, 0, 0])))
            jw = _kscal(t, ((0.0, 4), (0.28, 22), (0.48, 36), (0.72, 12), (L, 4)))
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [bT_raw[0] * sc, bT_raw[1] * sc, bT_raw[2] * sc], "rotation": bR},
                "chest": {"rotation": cR},
                "waist": {"rotation": [9.0 * surge, -cR[1] * 0.40, -cR[2] * 0.30]},
                "hips": {"rotation": [6.5 * surge, -cR[1] * 0.25, 0.0]},
                "neck": {"rotation": nR},
                "head": {"rotation": hR},
                "jaw": {"rotation": [jw, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [jw * 0.14, 0.0, 0.0]},
                "tongue_tip": {"rotation": [jw * 0.24, 0.0, 0.0]},
                "ear_left": {"rotation": [-28.0, -14.0 * reach_k, 10.0 * reach_k]},
                "ear_right": {"rotation": [-28.0, 14.0 * reach_k, -10.0 * reach_k]},
            }
            rig.set_eyes(p, squint=0.65)
            targs = rest_targets(x_pad=0.55)
            # Dynamic bounding gallop-stride on fl/bl/br + FAR-REACHING Direct-FK trip-swat on fr!
            fl_air = pulse(t, 0.14, 0.18, 0.18, 0.22)
            targs["fl"]["pos"][1] += 4.2 * sc * fl_air
            targs["fl"]["pos"][2] -= 5.0 * sc * math.sin(math.pi * _clamp((t - 0.12) / 0.60, 0.0, 1.0))
            targs["fl"]["toe"] = 22.0 * fl_air
            for tag, off in (("bl", 0.0), ("br", 0.10)):
                ha = pulse(t, 0.20 + off, 0.16, 0.18, 0.20)
                targs[tag]["pos"][1] += 4.5 * sc * ha
                targs[tag]["pos"][2] += 5.5 * sc * ha - 3.0 * sc * (1.0 - ha) * surge
                targs[tag]["hock"] = _clamp(22.0 + 14.0 * ha, 12.0, 48.0)
                targs[tag]["toe"] = 24.0 * ha
            fb = _kscal(t, ((0.0, 0.0), (0.14, 1.0), (0.50, 1.0), (0.66, 0.0), (L, 0.0)))
            fr1 = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [-74, 38, 16]), (0.38, [-96, 12, 8]),
                            (0.50, [-84, -34, -12]), (0.66, [-58, -10, -4]), (L, [0, 0, 0])))
            fr2 = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [18, 62, 0]), (0.38, [6, 78, 0]),
                            (0.50, [28, 82, 0]), (0.66, [48, 16, 0]), (L, [0, 0, 0])))
            frP = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [72, 0, 0]), (0.38, [80, 0, 0]),
                            (0.50, [52, 0, 0]), (0.66, [0, 0, 0]), (L, [0, 0, 0])))
            fr_set = pulse(t, 0.46, 0.10, 0.08, 0.16)
            fr_pos = [targs["fr"]["pos"][0], targs["fr"]["pos"][1] + 6.0 * sc * fr_set, targs["fr"]["pos"][2] - 2.6 * sc * fr_set]
            targs["fr"] = {"pos": fr_pos, "fk": (fr1, fr2, frP), "fk_blend": fb}
            rig.solve_legs(p, targs)
            # Right swatting paw explodes 100% out mid-trip-swat; grounded sprint paws flash 55% traction cleats!
            fr_c = _kscal(t, ((0.0, 0.0), (0.08, 0.0), (0.24, 1.0), (0.56, 1.0), (0.72, 0.0), (L, 0.0)))
            rig.set_claws(p, fl=0.55 * (1.0 - fl_air), fr=fr_c, bl=0.55 * (1.0 - surge), br=0.55 * (1.0 - surge),
                          hook=1.0 if fr_c > 0.30 else 0.0)
            mane_drv = [-10.0 * surge, cR[1] * 1.1, cR[2] * 1.1]
            return p, 32.0 + 8.0 * surge, -cR[1] * 1.2, -4.0 * surge, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.05, mane_lag=0.045)
    if not is_cub:
        clips["gallop_swat"] = make_gallop_swat()

    # 8h. TAKEDOWN_PIN (1.30s) — Heavy Double-Paw Pin + Clamped Throat Shake!
    def make_takedown_pin():
        L, N = 1.30, 40
        def frame(i, t):
            pin_w = pulse(t, 0.06, 0.16, 0.72, 0.28)
            slam = pulse(t, 0.12, 0.08, 0.08, 0.16)
            # 2 forceful predatory side-to-side head tugs while pinned!
            shake_env = pulse(t, 0.36, 0.10, 0.44, 0.16)
            shake = shake_env * math.sin(2.0 * math.pi * (t - 0.36) * 3.2)
            jw = _kscal(t, ((0.0, 0), (0.14, 44), (0.26, 7), (0.92, 6), (1.10, 0), (L, 0)))
            dy = -0.22 * sc - 3.6 * sc * pin_w - 0.8 * sc * slam
            dz = -2.8 * sc * pin_w
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, dz], "rotation": [8.5 * pin_w, 3.0 * shake, 2.0 * shake]},
                "chest": {"rotation": [7.0 * pin_w, 6.0 * shake, 3.5 * shake]},
                "waist": {"rotation": [-5.0 * pin_w, -4.0 * shake, -2.0 * shake]},
                "hips": {"rotation": [-4.5 * pin_w, -2.5 * shake, 0.0]},
                "neck": {"rotation": [16.0 * pin_w, 13.0 * shake, 7.0 * shake]},
                "head": {"rotation": [11.0 * pin_w - 14.0 * (jw / 44.0), 15.0 * shake, 12.0 * shake]},
                "jaw": {"rotation": [jw, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [4.0 * (jw / 44.0), 0.0, 0.0]},
                "tongue_tip": {"rotation": [8.0 * (jw / 44.0), 0.0, 0.0]},
                "ear_left": {"rotation": [-34.0 * pin_w, -20.0 * pin_w, 16.0 * pin_w]},
                "ear_right": {"rotation": [-34.0 * pin_w, 20.0 * pin_w, -16.0 * pin_w]},
            }
            rig.set_eyes(p, squint=0.85 * pin_w)
            targs = rest_targets(x_pad=1.65 * pin_w)
            for tag in ("fl", "fr"):
                s_sign = rig.fore[tag]["side"]
                targs[tag]["pos"][2] -= 3.8 * sc * pin_w
                targs[tag]["pole"] = [s_sign * 0.55, 0.15 * pin_w, 1.0]
            for tag in ("bl", "br"):
                targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 16.0 * pin_w, 12.0, 52.0)
            rig.solve_legs(p, targs)
            # Front talons locked 95% splayed & anchored pinning prey; hind paws 55% traction anchor!
            rig.set_claws(p, fl=0.95 * pin_w, fr=0.95 * pin_w, bl=0.55 * pin_w, br=0.55 * pin_w, hook=0.0)
            mane_drv = [-8.0 * pin_w + 8.0 * slam, -16.0 * shake, -10.0 * shake]
            m_ch_t = [0.0, 1.2 * sc * pin_w, -0.8 * sc * pin_w]
            return p, 24.0 * pin_w, -24.0 * shake, 4.0 * slam, mane_drv, m_ch_t
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.05, mane_lag=0.045)
    if not is_cub:
        clips["takedown_pin"] = make_takedown_pin()

    # 8h-bis. HOLDS MADE AGAINST THE BUFFALO (the Motion Studio phase 3, step 3; docs/plans/motion-studio-phase3.md).
    # A holder stands where her jaw at her bite meets the buffalo's spot (the game places her so). Holding a cow's throat,
    # going down with a cow brought down and holding it down, her jaw must be at the spot's height there, at the same
    # reach ahead as in her bite: then her place is the same for every hold and she never slides while the cow sinks.
    # The heights come from the buffalo's spot table (tools/spots.py, from its own clips) at the pair's sizes (its plan's
    # spots.pairs); her neck and body are solved each tick so her jaw is there. hold_sink plays with the cow's held_sink
    # on one clock (both start on the same tick; her clip starts one tick before the cow's, the blends being 4 and 5).
    if is_lns:
        clips.update(make_holds(rig, clips["bite"], rest_targets))

    # 8h-ter. CLING (1.60s loop; Batch 1 2026-11-28) — Rearing powerfully onto a standing/moving buffalo's haunch/rump,
    # BOTH forelegs raised high in Direct FK with 100% hooked splayed talons gripping its flanks, jaws clamped & tugging!
    def make_cling():
        L, N = 1.60, 40
        t_hit = 0.40  # tick 8
        def frame(i, t):
            ph = 2.0 * math.pi * (t - t_hit) / L
            heave = 0.5 - 0.5 * math.cos(ph)
            shake = math.sin(2.0 * ph)
            clamp_w = 0.5 + 0.5 * math.cos(ph)
            dy = 1.35 * sc + 0.55 * sc * heave
            dz = 1.60 * sc - 0.45 * sc * heave
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, dz], "rotation": [-20.0 + 3.0 * heave, 1.8 * shake, 2.2 * shake]},
                "chest": {"rotation": [-5.0 + 2.5 * heave, 2.6 * shake, 3.0 * shake]},
                "waist": {"rotation": [5.5 - 1.5 * heave, -2.0 * shake, -1.6 * shake]},
                "hips": {"rotation": [8.5 - 1.5 * heave, -1.6 * shake, 0.0]},
                "neck": {"rotation": [23.0 + 2.0 * heave, 2.4 * shake, 4.5 * shake]},
                "head": {"rotation": [7.5 - 1.5 * heave, -3.5 * shake, 8.5 * shake]},
                "jaw": {"rotation": [8.0 - 3.0 * clamp_w, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [1.5, 0.0, 0.0]},
                "tongue_tip": {"rotation": [2.5, 0.0, 0.0]},
                "ear_left": {"rotation": [-36.0, -22.0, 18.0]},
                "ear_right": {"rotation": [-36.0, 22.0, -18.0]},
            }
            rig.set_eyes(p, squint=0.90, blink=0.0, brow_y=-0.26, brow_tilt=12.0)
            targs = rest_targets(x_pad=1.35)
            for tag in ("bl", "br"):
                targs[tag]["pos"][2] += 1.0 * sc
                targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 14.0 + 8.0 * heave, 14.0, 56.0)
            # BOTH forelegs raised high hugging inward onto the prey's haunch/flanks (pure Direct FK, 0 body clip!)
            for tag, s_sign in (("fl", 1), ("fr", -1)):
                f1 = [-66.0 + 4.5 * heave, -s_sign * 18.0 + 3.0 * shake, -s_sign * 10.0]
                f2 = [24.0 - 3.5 * heave, -s_sign * 36.0, 0.0]
                fP = [56.0 - 4.0 * heave, 0.0, 0.0]
                targs[tag] = {"fk": (f1, f2, fP), "fk_blend": 1.0}
            rig.solve_legs(p, targs)
            rig.set_claws(p, fl=1.0, fr=1.0, bl=0.78, br=0.78, hook=1.0)
            mane_drv = [-12.0 + 3.0 * heave, -14.0 * shake, -10.0 * shake]
            return p, 44.0 + 6.0 * heave, -26.0 * shake, 3.0 * heave, mane_drv
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.055, mane_lag=0.05)
    if not is_cub:
        clips["cling"] = make_cling()

    # 8h-quater. HIT_RECOIL (0.75s one-shot; Batch 1 2026-11-28) — Visceral sideways-back stagger when horned by a
    # defending buffalo mother/bull: front paws knock up off the grass, ears flatten, startled snarl, catch & glare!
    def make_hit_recoil():
        L, N = 0.75, 24
        def frame(i, t):
            hit = pulse(t, 0.02, 0.11, 0.12, 0.34)
            jolt = pulse(t, 0.03, 0.08, 0.07, 0.14)
            catch = pulse(t, 0.28, 0.12, 0.08, 0.24)
            dx = 2.4 * sc * hit
            dy = -0.20 * sc + 0.65 * sc * jolt - 1.9 * sc * catch
            dz = 3.5 * sc * hit + 1.0 * sc * catch
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [dx, dy, dz],
                         "rotation": [-11.5 * jolt + 5.0 * catch, -13.0 * hit, 12.5 * hit]},
                "chest": {"rotation": [-7.0 * jolt + 4.5 * catch, -15.0 * hit, 9.5 * hit]},
                "waist": {"rotation": [5.0 * jolt - 4.5 * catch, 11.0 * hit, -6.5 * hit]},
                "hips": {"rotation": [4.5 * jolt - 4.0 * catch, 8.0 * hit, -5.0 * hit]},
                "neck": {"rotation": [-9.0 * jolt + 8.0 * catch, 14.0 * hit, -10.0 * hit]},
                "head": {"rotation": [-10.0 * jolt + 4.0 * catch, 18.0 * hit, -12.0 * hit]},
                "jaw": {"rotation": [36.0 * jolt + 10.0 * catch, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * jolt, 0.0, 0.0]},
                "tongue_tip": {"rotation": [9.0 * jolt, 0.0, 0.0]},
                "ear_left": {"rotation": [-38.0 * hit, -24.0 * hit, 22.0 * hit]},
                "ear_right": {"rotation": [-38.0 * hit, 24.0 * hit, -22.0 * hit]},
            }
            rig.set_eyes(p, wide=0.95 * jolt, squint=0.65 * catch, pupil_scale=1.0 + 0.42 * jolt,
                         brow_y=0.15 * jolt - 0.25 * catch, brow_tilt=-12.0 * jolt + 12.0 * catch)
            targs = rest_targets(x_pad=1.10 * hit)
            # Front paws lift cleanly off the ground during peak shove, then slam down wide to arrest the stagger!
            targs["fr"]["pos"][0] += 1.8 * sc * hit
            targs["fr"]["pos"][1] += 4.2 * sc * jolt
            targs["fr"]["pos"][2] += 1.6 * sc * hit
            targs["fr"]["toe"] = 24.0 * jolt
            targs["fl"]["pos"][0] += 1.4 * sc * hit
            targs["fl"]["pos"][1] += 2.6 * sc * jolt
            targs["fl"]["pos"][2] += 1.2 * sc * hit
            targs["fl"]["toe"] = 18.0 * jolt
            # Hind paws step/brace cleanly back & absorb the impact crouch
            for tag in ("bl", "br"):
                targs[tag]["pos"][0] += 1.4 * sc * hit
                targs[tag]["pos"][2] += 2.2 * sc * hit
                targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 16.0 * jolt + 20.0 * catch, 14.0, 56.0)
            rig.solve_legs(p, targs)
            rig.set_claws(p, fl=0.82 * hit, fr=0.90 * hit, bl=0.65 * hit, br=0.65 * hit, hook=0.8 if jolt > 0.25 else 0.0)
            mane_drv = [-14.0 * jolt + 8.0 * catch, 18.0 * hit, -14.0 * hit]
            return p, 38.0 * jolt + 18.0 * catch, 28.0 * hit, 5.0 * jolt, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.045, mane_lag=0.045)
    clips["hit_recoil"] = make_hit_recoil()

    # 8i. BLUFF_CHARGE (1.35s) — Territorial Threat Snarl -> Stomping Forward Lunge -> Warning Paw Slap!
    def make_bluff_charge():
        L, N = 1.35, 42
        def frame(i, t):
            snarl = pulse(t, 0.02, 0.24, 0.70, 0.30)
            lunge = pulse(t, 0.36, 0.18, 0.26, 0.38)
            stomp = pulse(t, 0.42, 0.08, 0.10, 0.16)
            bT_raw = _kvec(t, ((0.0, [0.0, -0.2, 0.0]), (0.24, [0.0, -2.4, 1.6]),
                               (0.48, [0.8, -1.6, -4.8]), (0.66, [0.7, -2.2, -5.4]),
                               (0.92, [0.2, -1.4, -2.6]), (L, [0.0, -0.2, 0.0])))
            bR = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [4, 6, 1]), (0.48, [2, 9, 2]),
                           (0.64, [3, -12, -3]), (0.90, [2, -4, 0]), (L, [0, 0, 0])))
            cR = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [5, 8, 2]), (0.48, [2, 13, 3]),
                           (0.64, [4, -16, -4]), (0.90, [3, -5, 0]), (L, [0, 0, 0])))
            nR = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [10, -7, -1]), (0.48, [8, -11, -2]),
                           (0.64, [9, 14, 3]), (0.90, [7, 4, 0]), (L, [0, 0, 0])))
            hR = _kvec(t, ((0.0, [0, 0, 0]), (0.24, [-12, -6, -1]), (0.48, [-10, -9, -2]),
                           (0.64, [-8, 12, 2]), (0.90, [-8, 3, 0]), (L, [0, 0, 0])))
            jw = _kscal(t, ((0.0, 0), (0.22, 28), (0.48, 34), (0.64, 42), (0.92, 22), (L, 0)))
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [bT_raw[0] * sc, bT_raw[1] * sc, bT_raw[2] * sc], "rotation": bR},
                "chest": {"rotation": cR},
                "waist": {"rotation": [-4.0 * snarl, -cR[1] * 0.40, -cR[2] * 0.30]},
                "hips": {"rotation": [-3.5 * snarl, -cR[1] * 0.20, 0.0]},
                "neck": {"rotation": nR},
                "head": {"rotation": hR},
                "jaw": {"rotation": [jw, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * (jw / 42.0), 0.0, 0.0]},
                "tongue_tip": {"rotation": [10.0 * (jw / 42.0), 0.0, 0.0]},
                "ear_left": {"rotation": [-36.0 * snarl, -22.0 * snarl, 18.0 * snarl]},
                "ear_right": {"rotation": [-36.0 * snarl, 22.0 * snarl, -18.0 * snarl]},
            }
            rig.set_eyes(p, squint=0.88 * snarl)
            targs = rest_targets(x_pad=0.65 * snarl)
            # Left foreleg lifts & stomps forward onto the savanna floor; right foreleg snaps a sharp Direct-FK bluff cuff!
            fl_step = pulse(t, 0.32, 0.09, 0.04, 0.09)
            targs["fl"]["pos"][1] += 3.8 * sc * fl_step
            targs["fl"]["pos"][2] -= 4.2 * sc * lunge
            for tag in ("bl", "br"):
                targs[tag]["pos"][2] -= 2.4 * sc * lunge
                targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 12.0 * snarl, 12.0, 50.0)
            # Right foreleg stays planted on exact IK during initial snarl, lifts cleanly into pure FK warning slap,
            # then tucks elbow down onto the ground cleanly (zero IK<->FK cancellation)!
            fb = _kscal(t, ((0.0, 0.0), (0.32, 0.0), (0.42, 1.0), (0.88, 1.0), (1.02, 0.0), (L, 0.0)))
            fr1 = _kvec(t, ((0.30, [20, 0, 0]), (0.40, [-36, 18, 10]), (0.52, [-74, 44, 20]),
                            (0.64, [-78, -34, -12]), (0.78, [-42, -14, -4]), (0.92, [-14, -2, 0]), (1.04, [10, 0, 0])))
            fr2 = _kvec(t, ((0.30, [-38, 0, 0]), (0.40, [-26, 22, 0]), (0.52, [42, 70, 0]),
                            (0.64, [30, 82, 0]), (0.78, [-28, 20, 0]), (0.92, [-26, 4, 0]), (1.04, [-18, 0, 0])))
            frP = _kvec(t, ((0.30, [0, 0, 0]), (0.40, [8, 0, 0]), (0.52, [66, 0, 0]),
                            (0.64, [52, 0, 0]), (0.78, [22, 0, 0]), (0.92, [16, 0, 0]), (1.04, [6, 0, 0])))
            targs["fr"] = {"pos": [targs["fr"]["pos"][0], targs["fr"]["pos"][1], targs["fr"]["pos"][2] - 2.6 * sc * lunge],
                           "fk": (fr1, fr2, frP), "fk_blend": fb}
            rig.solve_legs(p, targs)
            # Right warning-slap claws flash 100% out mid-cuff; left stomping paw flares 75% threat grip!
            fr_c = _kscal(t, ((0.0, 0.0), (0.36, 0.0), (0.46, 1.0), (0.78, 1.0), (0.90, 0.0), (L, 0.0)))
            fl_c = _kscal(t, ((0.0, 0.0), (0.30, 0.0), (0.42, 0.78), (0.76, 0.70), (0.94, 0.0), (L, 0.0)))
            rig.set_claws(p, fl=fl_c, fr=fr_c, hook=1.0 if fr_c > 0.35 else 0.0)
            lash = 24.0 * snarl * math.sin(2.0 * math.pi * t * 2.8)
            mane_drv = [-8.0 * lunge + 8.0 * stomp, cR[1] * 1.1, cR[2] * 1.0]
            return p, 22.0 * snarl, lash, 4.0 * stomp, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.055, mane_lag=0.05)
    if not is_cub:
        clips["bluff_charge"] = make_bluff_charge()

    # 8j. PRIDE_GREET (1.80s) — Affectionate Cheek/Mane Rub & High-Curling Greeting Tail!
    def make_pride_greet():
        L, N = 1.80, 44
        def frame(i, t):
            gr = pulse(t, 0.10, 0.42, 0.72, 0.46)
            rub = gr * math.sin(math.pi * _clamp((t - 0.30) / 1.10, 0.0, 1.0))
            sway = gr * math.sin(2.0 * math.pi * (t - 0.25) / 1.35)
            dy = -0.20 * sc - 1.2 * sc * gr
            dz = -1.6 * sc * rub
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [-1.2 * sc * rub, dy, dz], "rotation": [2.5 * gr, -6.0 * rub, -4.5 * rub]},
                "chest": {"rotation": [3.5 * gr, -8.0 * rub, -5.0 * rub]},
                "waist": {"rotation": [-2.0 * gr, 6.0 * rub, 3.0 * rub]},
                "hips": {"rotation": [-1.5 * gr, 5.0 * rub, 2.0 * rub]},
                "neck": {"rotation": [9.0 * gr, 16.0 * rub + 4.0 * sway, -12.0 * rub]},
                "head": {"rotation": [4.0 * gr, 18.0 * rub + 5.0 * sway, -18.0 * rub]},
                "jaw": {"rotation": [0.0, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
                "ear_left": {"rotation": [-6.0 * gr, -10.0 * gr, -10.0 * gr]},
                "ear_right": {"rotation": [-6.0 * gr, 10.0 * gr, 10.0 * gr]},
            }
            rig.set_eyes(p, blink=pulse(t, 0.75, 0.14, 0.24, 0.16) * 0.85, squint=0.52 * gr)
            targs = rest_targets(x_pad=0.30 * gr)
            step = pulse(t, 0.20, 0.16, 0.06, 0.16)
            targs["fl"]["pos"][1] += 2.2 * sc * step
            targs["fl"]["pos"][2] -= 1.8 * sc * rub
            rig.solve_legs(p, targs)
            mane_drv = [4.0 * gr, -10.0 * rub, -8.0 * rub]
            return p, 58.0 * gr, 16.0 * sway, 3.0 * gr, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.09, mane_lag=0.08)
    clips["pride_greet"] = make_pride_greet()

    # 9. POUNCE (1.25s) — Coiled ambush spring -> airborne leap -> heavy front-paw strike -> clean recover!
    def make_pounce():
        L, N = 1.25, 36
        def frame(i, t):
            coil = pulse(t, 0.0, 0.26, 0.06, 0.16)
            air = pulse(t, 0.28, 0.20, 0.14, 0.22)
            land = pulse(t, 0.76, 0.12, 0.08, 0.24)
            u_air = _clamp((t - 0.28) / 0.50, 0.0, 1.0)
            arc = math.sin(math.pi * u_air) if 0.28 <= t <= 0.78 else 0.0
            dy = -0.25 * sc - 4.8 * sc * coil + 9.2 * sc * arc - 2.8 * sc * land
            dz = 3.5 * sc * coil - 4.5 * sc * air - 1.8 * sc * land
            body_p = (8.0 * coil
                      - 18.0 * math.sin(math.pi * _clamp((t - 0.26) / 0.28, 0.0, 1.0))
                      + 13.0 * math.sin(math.pi * _clamp((t - 0.54) / 0.26, 0.0, 1.0))
                      + 5.0 * land)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, dz], "rotation": [body_p, 0.0, 0.0]},
                "chest": {"rotation": [6.5 * coil - 11.0 * arc + 6.0 * land, 0.0, 0.0]},
                "waist": {"rotation": [-9.0 * coil + 13.0 * arc - 5.0 * land, 0.0, 0.0]},
                "hips": {"rotation": [-8.0 * coil + 10.0 * arc - 3.5 * land, 0.0, 0.0]},
                "neck": {"rotation": [10.0 * coil - 4.0 * arc + 5.0 * land, 0.0, 0.0]},
                "head": {"rotation": [-18.0 * coil + 5.0 * arc - 8.5 * land, 0.0, 0.0]},
                "jaw": {"rotation": [36.0 * arc + 14.0 * land, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [4.0 * arc, 0.0, 0.0]},
                "tongue_tip": {"rotation": [10.0 * arc, 0.0, 0.0]},
                "ear_left": {"rotation": [-30.0 * max(coil, arc), -18.0 * arc, 12.0 * arc]},
                "ear_right": {"rotation": [-30.0 * max(coil, arc), 18.0 * arc, -12.0 * arc]},
            }
            rig.set_eyes(p, squint=0.8 * max(coil, arc))
            targs = rest_targets()
            for tag in ("fl", "fr"):
                w = rig.fore[tag]["wr"]
                s_sign = rig.fore[tag]["side"]
                targs[tag] = {
                    "pos": [w[0] + s_sign * 1.4 * sc * arc, w[1] + 8.0 * sc * arc, w[2] - 8.2 * sc * arc - 1.5 * sc * land],
                    "toe": 28.0 * arc,
                }
            for tag in ("bl", "br"):
                a = rig.hind[tag]["an"]
                s_sign = rig.hind[tag]["side"]
                targs[tag] = {
                    "pos": [a[0] + s_sign * 0.8 * sc * coil, a[1] + 6.4 * sc * arc, a[2] + 7.5 * sc * arc],
                    "toe": 30.0 * arc,
                    "hock": _clamp(rig.hind[tag]["rest_hock"] + 24.0 * coil - 12.0 * arc + 12.0 * land, 10.0, 56.0),
                }
            rig.solve_legs(p, targs)
            # Silent 0% early coil -> hind launch cleats -> BOTH front paws flare 100% mid-air -> retract on landing!
            f_c = _kscal(t, ((0.0, 0.0), (0.24, 0.0), (0.34, 1.0), (0.76, 1.0), (0.94, 0.0), (L, 0.0)))
            b_c = _kscal(t, ((0.0, 0.0), (0.14, 0.0), (0.26, 0.68), (0.40, 0.0), (L, 0.0)))
            rig.set_claws(p, fl=f_c, fr=f_c, bl=b_c, br=b_c, hook=1.0 if arc > 0.20 else 0.0)
            mane_drv = [-12.0 * arc + 8.0 * land, 0.0, 0.0]
            # Tail lifted cleanly clear of ground during deep coil AND streaming during leap!
            return p, 34.0 * coil + 32.0 * arc + 12.0 * land, 16.0 * coil * math.sin(2.0 * math.pi * t * 5.0), -6.0 * arc, mane_drv
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.055, mane_lag=0.05)
    clips["pounce"] = make_pounce()

    # 10. SIT_DOWN / SIT / SIT_UP — Regal Pride Rock sentry sit (zero tail/hip ground clipping!)
    def sit_frame(f, t, loop_breath=False):
        ph = 2.0 * math.pi * t / 3.2 if loop_breath else 0.0
        br = math.sin(ph) if loop_breath else 0.0
        scan = math.sin(ph - 0.4) if loop_breath else 0.0
        blink = (pulse(t, 1.1, 0.08, 0.07, 0.10) + pulse(t, 2.5, 0.08, 0.06, 0.10)) if loop_breath else 0.0
        dy = -0.20 * sc - 4.7 * sc * f + 0.16 * sc * br * f
        dz = 1.6 * sc * f
        body_p = -20.0 * f
        p = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, dy, dz], "rotation": [body_p, 0.0, 0.0]},
            "chest": {"rotation": [-4.5 * f - 1.0 * br * f, 2.0 * scan * f, 0.0]},
            "waist": {"rotation": [-6.5 * f, -1.0 * scan * f, 0.0]},
            "hips": {"rotation": [-7.5 * f, 0.0, 0.0]},
            "neck": {"rotation": [14.5 * f - 1.0 * br * f, 4.5 * scan * f, 0.0]},
            "head": {"rotation": [11.0 * f + 1.0 * br * f, 6.0 * scan * f, 1.5 * scan * f]},
            "jaw": {"rotation": [0.0, 0.0, 0.0]},
            "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
            "ear_left": {"rotation": [-2.0 * f, -4.0 * scan * f, 2.0 * br * f]},
            "ear_right": {"rotation": [-2.0 * f, 4.0 * scan * f, -2.0 * br * f]},
        }
        rig.set_eyes(p, blink=min(1.0, blink), look_x=0.22 * scan * f)
        targs = {}
        for tag in ("fl", "fr"):
            w = rig.fore[tag]["wr"]
            targs[tag] = {"pos": [w[0], w[1], w[2] + 2.8 * sc * f], "toe": 0.0}
        for tag in ("bl", "br"):
            a = rig.hind[tag]["an"]
            s_sign = rig.hind[tag]["side"]
            targs[tag] = {
                "pos": [a[0] + s_sign * 2.2 * sc * f, a[1], a[2] - 4.8 * sc * f],
                "toe": 0.0,
                "hock": rig.hind[tag]["rest_hock"] + 38.0 * f,
                "pole": [s_sign * 0.55, 0.25, -1.0],
            }
        rig.solve_legs(p, targs)
        flick = pulse(t, 1.6, 0.16, 0.45, 0.26) * math.sin(2.0 * math.pi * (t - 1.6) * 2.2) if loop_breath else 0.0
        tail_y = (28.0 + 8.0 * math.sin(ph) + 14.0 * flick) * f
        # Tail sweeps cleanly UP & around the seated haunch (+122 deg total lift across 5 joints -> 0.0 px ground clip!)
        return p, 122.0 * f, tail_y, -2.0 * br * f, [5.0 * f + 2.0 * br * f, -3.0 * scan * f, 0.0]

    clips["sit_down"] = _bake_clip(rig, 0.75, 22, lambda i, t: sit_frame(ease(t / 0.75), t, False), loop=False)
    clips["sit"] = _bake_clip(rig, 3.20, 36, lambda i, t: sit_frame(1.0, t, True), loop=True)
    clips["sit_up"] = _bake_clip(rig, 0.75, 22, lambda i, t: sit_frame(1.0 - ease(t / 0.75), t, False), loop=False)

    # 11. REST_DOWN / REST / REST_UP — FULL FLAT-ON-THE-GROUND Savanna Lounge! Belly, chest, elbows & hind legs ALL laid flat!
    rest_drop = 9.75 if kind == "male" else (9.35 if is_lns else 4.65)
    rest_body_rx = -6.5 if kind == "male" else (-5.8 if is_lns else -4.0)

    def rest_frame(f, t, loop_breath=False, shape=None):
        # shape(pose, leg targets): another clip made lying as it rests (the feed clips) changes the pose before its
        # legs are solved
        ph = 2.0 * math.pi * t / 3.8 if loop_breath else 0.0
        br = math.sin(ph) if loop_breath else 0.0
        blink = pulse(t, 0.9, 0.24, 1.15, 0.28) if loop_breath else 0.0
        dy = -0.20 * sc - rest_drop * f + 0.14 * sc * br * f
        p = {
            "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "body": {"position": [0.0, dy, 0.0], "rotation": [rest_body_rx * f + 0.4 * br * f, 0.0, 0.0]},
            "chest": {"rotation": [-1.5 * f - 0.8 * br * f, 2.0 * f, 0.0]},
            "waist": {"rotation": [-2.0 * f, -1.2 * f, 0.0]},
            "hips": {"rotation": [-2.5 * f, -1.8 * f, 0.0]},
            "neck": {"rotation": [9.5 * f - 0.7 * br * f, 3.8 * f, 0.0]},
            "head": {"rotation": [-2.5 * f + 0.7 * br * f, 5.2 * f, 2.2 * f]},
            "jaw": {"rotation": [0.0, 0.0, 0.0]},
            "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
            "ear_left": {"rotation": [-8.0 * f, -6.0 * f, -8.0 * f]},
            "ear_right": {"rotation": [-8.0 * f, 6.0 * f, 8.0 * f]},
        }
        rig.set_eyes(p, blink=blink, squint=0.35 * f)
        targs = {}
        # Forearms lie 100% FLAT & HORIZONTAL on the ground in front of the chest (0.00 px elbow clip)!
        for tag in ("fl", "fr"):
            w = rig.fore[tag]["wr"]
            s_sign = rig.fore[tag]["side"]
            z_ext = (9.8 if tag == "fl" else 8.8) * sc * f
            x_off = (0.8 if tag == "fl" else -0.2) * s_sign * sc * f
            targs[tag] = {
                "pos": [w[0] + x_off, w[1], w[2] - z_ext],
                "toe": 0.0,
                "paw_yaw": (4.0 if tag == "fl" else -8.0) * f,
                "pole": [s_sign * 0.45, 0.32 * f, 1.0],
            }
        # Hind legs: FULL DOWN FLAT ON THE GROUND! Knees drop LOW beside the flanks (negative Y pole), hocks & paws lie flat!
        for tag in ("bl", "br"):
            a = rig.hind[tag]["an"]
            s_sign = rig.hind[tag]["side"]
            rest_hk = rig.hind[tag]["rest_hock"]
            targs[tag] = {
                "pos": [a[0] + s_sign * 3.4 * sc * f, a[1] + 0.30 * sc * f, a[2] - 7.6 * sc * f],
                "toe": 0.0,
                "hock": rest_hk + (83.5 - rest_hk) * f,
                "yaw": s_sign * 14.0 * f,
                "paw_yaw": s_sign * 14.0 * f,
                "pole": [s_sign * 0.85, -0.18 * f, -0.50],
            }
        if shape:
            shape(p, targs)
        rig.solve_legs(p, targs)
        flick = pulse(t, 2.1, 0.18, 0.55, 0.30) * math.sin(2.0 * math.pi * (t - 2.1) * 2.0) if loop_breath else 0.0
        tail_y = (32.0 + 14.0 * flick) * f
        # Drape mane_chest smoothly onto the ground surface so the whole chest/belly can lie ALL THE WAY DOWN!
        mane_chest_t = [0.0, 2.4 * sc * f, -1.6 * sc * f]
        return p, 86.0 * f, tail_y, -1.0 * br * f, [-20.0 * f + 1.5 * br * f, -2.0 * f, 0.0], mane_chest_t

    clips["rest_down"] = _bake_clip(rig, 0.95, 24, lambda i, t: rest_frame(ease(t / 0.95), t, False), loop=False)
    clips["rest"] = _bake_clip(rig, 3.80, 38, lambda i, t: rest_frame(1.0, t, True), loop=True)
    clips["rest_up"] = _bake_clip(rig, 0.95, 24, lambda i, t: rest_frame(1.0 - ease(t / 0.95), t, False), loop=False)

    # 11b. FEED (a 3.0 s loop; the Motion Studio phase 3, step 5): lying at a carcass, its jaw on a feeding spot
    clips.update(make_feeds(rig, {"male": "lion", "lioness": "lioness", "cub": "lion_cub"}[kind], rest_frame))

    # 11c. PANT (2.40 s lying loop; Batch 1 2026-11-28) — Post-chase exhaustion resting flat on the grass (exact
    # rest_frame leg geometry -> 0.0 deg seam with rest_down / rest / rest_up!): rapid heavy rib heave, open mouth &
    # lolling pink tongue bobbing over the chin!
    def make_pant():
        L, N = 2.40, 48
        def frame(i, t):
            p_wave = 0.5 - 0.5 * math.cos(2.0 * math.pi * 4.0 * t / L)
            slow = math.sin(2.0 * math.pi * t / L)
            out = {}
            def shape(p, targs):
                rx = p["body"]["rotation"][0]
                dy = p["body"]["position"][1]
                p["body"] = {"position": [0.0, dy + 0.34 * sc * p_wave, 0.0], "rotation": [rx + 0.8 * p_wave, 0.0, 0.0]}
                p["chest"] = {"rotation": [-1.5 - 2.8 * p_wave, 2.0, 0.0]}
                p["waist"] = {"rotation": [-2.0 + 2.4 * p_wave, -1.2, 0.0]}
                p["hips"] = {"rotation": [-2.5 - 0.8 * p_wave, -1.8, 0.0]}
                p["neck"] = {"rotation": [11.5 - 2.4 * p_wave, 3.8 + 1.2 * slow, 0.0]}
                p["head"] = {"rotation": [-3.0 + 2.6 * p_wave, 5.2 + 1.6 * slow, 2.2]}
                p["jaw"] = {"rotation": [21.0 + 7.5 * p_wave, 0.0, 0.0]}
                p["tongue"] = {
                    "position": [0.0, -0.14 * sc, (-2.25 - 0.55 * p_wave) * sc],
                    "rotation": [20.0 + 6.0 * p_wave, 0.0, 0.0],
                }
                p["tongue_tip"] = {"rotation": [26.0 + 10.0 * p_wave, 0.0, 0.0]}
                p["ear_left"] = {"rotation": [-12.0 - 2.0 * p_wave, -10.0, -14.0]}
                p["ear_right"] = {"rotation": [-12.0 - 2.0 * p_wave, 10.0, 14.0]}
                rig.set_eyes(p, blink=pulse(t, 1.05, 0.16, 0.22, 0.18) * 0.92, squint=0.58, look_y=-0.08)
                out["mane"] = [-20.0 - 3.5 * p_wave, -2.0, 0.0]
            got = rest_frame(1.0, 0.0, False, shape=shape)
            return got[0], 82.0, 30.0 + 8.0 * slow, -1.8 * p_wave, out["mane"], got[5]
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.08, mane_lag=0.075)
    clips["pant"] = make_pant()

    # 11b. REST_STRETCH_UP (3.80s) — Seamless 0-deg Chain from REST -> Slow Concave Bow-Stretch & Yawn -> Convex Cat-Arch Curl -> IDLE!
    def make_rest_stretch_up():
        L, N = 3.80, 76
        def frame(i, t):
            # Starts at t=0.0 BIT-FOR-BIT identical to rest_frame(1.0, 0.0, False)! Ends at t=L in clean standing idle!
            # Phase 1 (0.00..0.55): slow sleepy stir from rest
            # Phase 2 (0.55..1.85): deep CONCAVE play-bow scoop + long lingering 50-deg yawn & curling tongue
            # Phase 3 (1.85..3.00): gradual roll into CONVEX cat back-arch ("Halloween cat" dome curl!)
            # Phase 4 (3.00..3.80): slow relaxed uncurl & blink into proud standing idle!
            r_f = _kscal(t, ((0.0, 1.0), (0.28, 0.94), (0.72, 0.45), (1.20, 0.0), (L, 0.0)))
            bow = _kscal(t, ((0.0, 0.0), (0.32, 0.05), (0.95, 0.85), (1.35, 1.0), (1.72, 0.92), (2.20, 0.0), (L, 0.0)))
            arch = _kscal(t, ((0.0, 0.0), (1.75, 0.0), (2.25, 0.82), (2.58, 1.0), (2.95, 0.65), (3.48, 0.0), (L, 0.0)))
            yawn = _kscal(t, ((0.0, 0.0), (0.68, 0.0), (1.05, 0.88), (1.42, 1.0), (1.68, 0.92), (1.98, 0.0), (L, 0.0)))
            end_blink = pulse(t, 3.12, 0.14, 0.10, 0.16)

            dy = -0.20 * sc - rest_drop * r_f - 2.6 * sc * bow + 0.10 * sc * arch
            dz = 3.2 * sc * bow + 1.0 * sc * arch
            body_rx = rest_body_rx * r_f + 19.5 * bow - 1.5 * arch

            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, dz], "rotation": [body_rx, 0.0, 0.0]},
                # Note +Z spine sign: +rx on waist/hips curls rump UP (concave bow scoop), -rx curls pelvis DOWN (convex cat-arch dome!)
                "chest": {"rotation": [-1.5 * r_f + 8.5 * bow + 11.5 * arch, 2.0 * r_f, 0.0]},
                "waist": {"rotation": [-2.0 * r_f + 12.0 * bow - 17.0 * arch, -1.2 * r_f, 0.0]},
                "hips": {"rotation": [-2.5 * r_f + 10.0 * bow - 15.0 * arch, -1.8 * r_f, 0.0]},
                "neck": {"rotation": [9.5 * r_f - 17.0 * bow + 12.0 * arch, 3.8 * r_f, 0.0]},
                "head": {"rotation": [-2.5 * r_f - 12.0 * bow - 6.0 * yawn - 10.0 * arch, 5.2 * r_f, 2.2 * r_f]},
                "jaw": {"rotation": [50.0 * yawn, 0.0, 0.0]},
                "tongue": {
                    "position": [0.0, -0.10 * sc * yawn, -2.9 * sc * yawn],
                    "rotation": [16.0 * yawn, 0.0, 0.0],
                },
                "tongue_tip": {"rotation": [-32.0 * yawn, 0.0, 0.0]},
                "ear_left": {"rotation": [-8.0 * r_f - 20.0 * yawn - 6.0 * arch, -6.0 * r_f - 12.0 * yawn, -8.0 * r_f + 10.0 * yawn]},
                "ear_right": {"rotation": [-8.0 * r_f - 20.0 * yawn - 6.0 * arch, 6.0 * r_f + 12.0 * yawn, 8.0 * r_f - 10.0 * yawn]},
            }
            rig.set_eyes(p, blink=max(0.92 * yawn, end_blink), squint=0.35 * r_f + 0.55 * bow + 0.25 * arch)
            targs = {}
            # Forepaws glide slowly forward for the deep bow, then step softly back underneath for the convex cat-arch!
            fl_step = pulse(t, 1.90, 0.16, 0.06, 0.16)
            fr_step = pulse(t, 2.12, 0.16, 0.06, 0.16)
            for tag, stp in (("fl", fl_step), ("fr", fr_step)):
                w = rig.fore[tag]["wr"]
                s_sign = rig.fore[tag]["side"]
                z_ext = ((9.8 if tag == "fl" else 8.8) * r_f + 11.4 * bow - 1.6 * arch) * sc
                x_off = ((0.8 if tag == "fl" else -0.2) * r_f + 0.5 * bow) * s_sign * sc
                targs[tag] = {
                    "pos": [w[0] + x_off, w[1] + 2.0 * sc * stp, w[2] - z_ext],
                    "toe": 10.0 * stp,
                    "paw_yaw": (4.0 if tag == "fl" else -8.0) * r_f,
                    "pole": [s_sign * (0.28 + 0.17 * max(r_f, bow)), 0.32 * max(r_f, bow), 1.0],
                }
            for tag in ("bl", "br"):
                a = rig.hind[tag]["an"]
                s_sign = rig.hind[tag]["side"]
                rest_hk = rig.hind[tag]["rest_hock"]
                # Hind legs unfold gradually from full flat rest UP onto tall stretching legs, then tuck gently under arch!
                targs[tag] = {
                    "pos": [a[0] + s_sign * (3.4 * r_f + 0.4 * bow) * sc, a[1] + 0.30 * sc * r_f,
                            a[2] - 7.6 * sc * r_f + 2.4 * sc * bow - 2.6 * sc * arch],
                    "toe": 0.0,
                    "hock": _clamp(rest_hk + (83.5 - rest_hk) * r_f - 4.0 * bow + 14.0 * arch, 12.0, 84.0),
                    "yaw": s_sign * 14.0 * r_f,
                    "paw_yaw": s_sign * 14.0 * r_f,
                    "pole": [s_sign * (0.22 + 0.63 * r_f), -0.18 * r_f, -1.0 + 0.50 * r_f],
                }
            rig.solve_legs(p, targs)
            # Iconic real-cat stretch: slowly splay both front paws & unsheathe claws at the peak of the deep bow & yawn,
            # then smoothly retract them back inside the velvet sheaths as the lion arches up and stands!
            stretch_c = _kscal(t, ((0.0, 0.0), (0.48, 0.0), (0.96, 0.88), (1.68, 0.88), (2.06, 0.0), (L, 0.0)))
            rig.set_claws(p, fl=stretch_c, fr=stretch_c, hook=0.0)
            # Drape mane_chest cleanly clear of ground during rest & deep bow (0.00 px clip on Kalahari too!)
            mane_chest_t = [0.0, (2.4 * r_f + 4.6 * bow) * sc, (-1.6 * r_f - 1.5 * bow) * sc]
            # Tail curls luxuriously high over the back during both the bow (+104 deg) AND the convex cat-arch (+132 deg -> 0.00 px clip!)
            tail_lift = 86.0 * r_f + 104.0 * bow + 132.0 * arch
            tail_p_drv = 6.0 * bow + 4.0 * arch
            mane_drv = [-20.0 * r_f - 12.0 * bow + 8.0 * arch, -2.0 * r_f, 0.0]
            return p, tail_lift, 32.0 * r_f, tail_p_drv, mane_drv, mane_chest_t
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.11, mane_lag=0.095)
    clips["rest_stretch_up"] = make_rest_stretch_up()

    # 12. GROOM (4.40s) — Ground-Up Rework: Pure Smooth Direct-FK Paw Curl + Asymmetric Upward Cat Licks + Cheek Face-Wash!
    def make_groom():
        L, N = 4.40, 88
        # Measure exact rest IK angles on leg_fr so Direct-FK offsets start & end at 0.00 deg seam with `rest`!
        rest_p0 = rest_frame(1.0, 0.0, False)[0]
        fr1_base = list(rest_p0["leg_fr_1"]["rotation"])
        fr2_base = list(rest_p0["leg_fr_2"]["rotation"])
        frP_base = list(rest_p0["leg_fr_paw"]["rotation"])

        def lick_stroke(t, t0, dur):
            """Asymmetric real-cat upward tongue stroke: quick dip -> slow upward drag -> clean retract & swallow pause."""
            if t < t0 or t > t0 + dur:
                return 0.0, 0.0, 0.0
            u = (t - t0) / dur
            # ext: tongue extension envelope (peaks smoothly through the upward drag)
            if u < 0.24:
                ext = ease(u / 0.24)
            elif u < 0.72:
                ext = 1.0
            else:
                ext = 1.0 - ease((u - 0.72) / 0.28)
            # sweep: -1 (dipped onto base of paw) -> +1 (long slow upward drag across paw fur!)
            if u < 0.24:
                sweep = -ease(u / 0.24)
            elif u < 0.72:
                sweep = -1.0 + 2.0 * ease((u - 0.24) / 0.48)
            else:
                sweep = 1.0 - ease((u - 0.72) / 0.28)
            # tip_curl: flat onto paw at start, curls smoothly upward as tongue sweeps up!
            tip = ext * (10.0 + 24.0 * max(0.0, sweep))
            return ext, sweep, tip

        def frame(i, t):
            # Starts & ends at fg = 0 (bit-for-bit identical to rest_frame(1.0, 0.0, False) -> 0.0 deg rest <-> groom blend!)
            fg = _kscal(t, ((0.0, 0.0), (0.68, 1.0), (3.72, 1.0), (L, 0.0)))
            # 3 unhurried asymmetric upward cat licks + a gentle cheek/face rub against the damp paw in the middle!
            e1, s1, c1 = lick_stroke(t, 0.72, 0.78)
            e2, s2, c2 = lick_stroke(t, 1.56, 0.80)
            e3, s3, c3 = lick_stroke(t, 3.16, 0.62)
            ext = max(e1, e2, e3)
            sweep = s1 + s2 + s3
            tip_c = c1 + c2 + c3
            # Gentle affectionate feline cheek/brow rub along the raised damp wrist (2.40..3.12s)!
            rub = pulse(t, 2.38, 0.22, 0.26, 0.26)
            rub_glide = rub * math.sin(math.pi * _clamp((t - 2.46) / 0.56, 0.0, 1.0))

            dy = -0.20 * sc - rest_drop + 0.55 * sc * fg
            neck_dip = (15.5 if is_cub else 18.0) * fg - 4.5 * sweep + 3.0 * rub
            head_dip = (13.5 if is_cub else 16.0) * fg - 7.5 * sweep + 4.0 * rub
            # Turn smoothly right (+ry) right over the low curled right forepaw; tilt cheek warmly during face-wash rub!
            neck_yaw = 3.8 + 8.0 * fg + 4.0 * rub_glide
            head_yaw = 5.2 + 8.0 * fg + 5.5 * rub_glide
            head_roll = 2.2 - 5.0 * fg - 13.0 * rub_glide

            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, 0.0], "rotation": [rest_body_rx, 0.0, 0.0]},
                "chest": {"rotation": [-1.5 + 1.5 * fg, 2.0 + 4.0 * fg + 1.5 * rub_glide, 1.5 * fg]},
                "waist": {"rotation": [-2.0, -1.2 - 1.2 * fg, 0.0]},
                "hips": {"rotation": [-2.5, -1.8, 0.0]},
                "neck": {"rotation": [9.5 + neck_dip, neck_yaw, -2.0 * fg - 2.5 * rub_glide]},
                "head": {"rotation": [-2.5 + head_dip, head_yaw, head_roll]},
                "jaw": {"rotation": [26.0 * ext, 0.0, 0.0]},
                "tongue": {
                    "position": [0.0, -0.14 * sc * ext, -3.45 * sc * ext],
                    "rotation": [26.0 * ext - 6.0 * max(0.0, sweep), 0.0, 0.0],
                },
                "tongue_tip": {"rotation": [tip_c, 0.0, 0.0]},
                "ear_left": {"rotation": [-8.0 - 5.0 * fg - 4.0 * rub, -6.0 - 5.0 * fg, -8.0 - 4.0 * rub]},
                "ear_right": {"rotation": [-8.0 - 5.0 * fg - 4.0 * rub, 6.0 + 5.0 * fg, 8.0 + 4.0 * rub]},
            }
            rig.set_eyes(p, blink=0.88 * rub + pulse(t, 1.48, 0.08, 0.06, 0.10) * 0.7, squint=0.35 + 0.50 * fg)
            targs = {}
            # Left foreleg & both full-down Sleek Sprinter hind legs stay completely flat & peaceful on the ground!
            fl = rig.fore["fl"]["wr"]
            targs["fl"] = {
                "pos": [fl[0] + 0.8 * sc, fl[1], fl[2] - 9.8 * sc],
                "toe": 0.0,
                "paw_yaw": 4.0,
                "pole": [0.45, 0.32, 1.0],
            }
            # Right foreleg: VERIFIED LOW SILKY DIRECT-FK CURL directly under the chin (paw_top y=4.4, tongue y=5.0 -> 0 face clip!)
            paw_yield = 2.0 * ext * max(0.0, -sweep)
            fr1_fk = [
                fr1_base[0] - 6.0 * fg - 2.0 * rub_glide,
                fr1_base[1] + 10.0 * fg - 2.0 * rub_glide,
                fr1_base[2] - 14.0 * fg,
            ]
            fr2_fk = [
                fr2_base[0] - 1.5 * fg - 4.5 * rub_glide + paw_yield,
                fr2_base[1] - 15.0 * fg,
                fr2_base[2] + 18.0 * fg,
            ]
            frP_fk = [
                frP_base[0] - 10.0 * fg - 3.0 * rub_glide + paw_yield * 1.2,
                frP_base[1] + 14.0 * fg,
                frP_base[2] - 22.0 * fg,
            ]
            targs["fr"] = {"fk": (fr1_fk, fr2_fk, frP_fk), "fk_blend": 1.0}
            for tag in ("bl", "br"):
                a = rig.hind[tag]["an"]
                s_sign = rig.hind[tag]["side"]
                targs[tag] = {
                    "pos": [a[0] + s_sign * 3.4 * sc, a[1] + 0.30 * sc, a[2] - 7.6 * sc],
                    "toe": 0.0,
                    "hock": 83.5,
                    "yaw": s_sign * 14.0,
                    "paw_yaw": s_sign * 14.0,
                    "pole": [s_sign * 0.85, -0.18, -0.50],
                }
            rig.solve_legs(p, targs)
            tail_y = 32.0 + 7.5 * fg * math.sin(2.0 * math.pi * t / L)
            mane_chest_t = [0.0, 2.4 * sc, -1.6 * sc]
            mane_drv = [-20.0 + 2.5 * fg + 1.5 * ext, -2.0 - 3.5 * fg - 2.0 * rub_glide, 2.5 * fg + 3.0 * rub_glide]
            return p, 86.0, tail_y, 1.2 * ext, mane_drv, mane_chest_t
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.10, mane_lag=0.09)
    clips["groom"] = make_groom()

    # 13. DRINK (3.00s watering-hole cycle — dips down, laps 4x with clearly visible 2-bone backward J-scoop tongue!)
    def make_drink():
        L, N = 3.00, 44
        def frame(i, t):
            f = pulse(t, 0.05, 0.50, 1.85, 0.55)
            lap_ph = 2.0 * math.pi * (t - 0.50) * 2.15
            lap = f * (0.5 - 0.5 * math.cos(lap_ph))
            dy = -0.22 * sc - 3.4 * sc * f
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, dy, 0.0], "rotation": [9.5 * f, 0.0, 0.0]},
                "chest": {"rotation": [8.0 * f, 0.0, 0.0]},
                "waist": {"rotation": [-4.2 * f, 0.0, 0.0]},
                "hips": {"rotation": [-4.6 * f, 0.0, 0.0]},
                "neck": {"rotation": [23.0 * f + 2.2 * lap, 0.0, 0.0]},
                "head": {"rotation": [13.5 * f + 3.5 * lap, 0.0, 0.0]},
                "jaw": {"rotation": [24.0 * lap, 0.0, 0.0]},
                "tongue": {
                    "position": [0.0, -0.20 * sc * lap, -3.35 * sc * lap],
                    "rotation": [28.0 * lap, 0.0, 0.0],
                },
                "tongue_tip": {"rotation": [40.0 * lap, 0.0, 0.0]},
                "ear_left": {"rotation": [4.0 * f, -8.0 * f + 8.0 * f * math.sin(2.0 * math.pi * t / L), 0.0]},
                "ear_right": {"rotation": [4.0 * f, 8.0 * f + 8.0 * f * math.sin(2.0 * math.pi * t / L), 0.0]},
            }
            rig.set_eyes(p, blink=pulse(t, 1.6, 0.08, 0.06, 0.10), look_y=-0.15 * f)
            targs = rest_targets()
            for tag in ("fl", "fr"):
                s_sign = rig.fore[tag]["side"]
                targs[tag]["pos"][0] += s_sign * 2.0 * sc * f
                targs[tag]["pos"][2] -= 1.6 * sc * f
            rig.solve_legs(p, targs)
            return p, 8.0 * f, 10.0 * math.sin(2.0 * math.pi * t / L), 2.0 * lap, [5.5 * f + 2.0 * lap, 0.0, 0.0]
        return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.09, mane_lag=0.08)
    clips["drink"] = make_drink()

    # 14. DEATH (1.20s hold) — Heavy crumple onto ground with IK paws staying cleanly AT y=0.00 (zero underground clip!)
    def make_death():
        L, N = 1.20, 28
        def frame(i, t):
            u = ease(t / L)
            u2 = ease(_clamp((t - 0.30) / (L - 0.30), 0.0, 1.0))
            drop = (5.2 if kind == "male" else (6.6 if is_lns else 3.4)) * u
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, -0.20 * sc - drop, 0.0], "rotation": [1.5 * u, 0.0, 14.0 * u2]},
                "chest": {"rotation": [2.0 * u, -6.0 * u2, 10.0 * u2]},
                "waist": {"rotation": [-1.5 * u, 5.0 * u2, -5.0 * u2]},
                "hips": {"rotation": [-1.0 * u, 6.0 * u2, -4.0 * u2]},
                "neck": {"rotation": [8.0 * u, -10.0 * u2, 16.0 * u2]},
                "head": {"rotation": [9.0 * u, -12.0 * u2, 20.0 * u2]},
                "jaw": {"rotation": [16.0 * u2, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, -0.75 * sc * u2], "rotation": [14.0 * u2, 0.0, 10.0 * u2]},
                "tongue_tip": {"rotation": [18.0 * u2, 0.0, 8.0 * u2]},
                "ear_left": {"rotation": [-20.0 * u, -12.0 * u, -18.0 * u]},
                "ear_right": {"rotation": [-20.0 * u, 12.0 * u, 18.0 * u]},
            }
            rig.set_eyes(p, blink=u)
            targs = {}
            for tag in ("fl", "fr"):
                w = rig.fore[tag]["wr"]
                s_sign = rig.fore[tag]["side"]
                # Paws splay limply out flat ON y=0 as the lion crumples!
                targs[tag] = {
                    "pos": [w[0] + s_sign * (3.2 if s_sign > 0 else 4.6) * sc * u, w[1], w[2] - 6.8 * sc * u],
                    "toe": 0.0,
                    "pole": [s_sign * 0.65, 0.25, 1.0],
                }
            for tag in ("bl", "br"):
                a = rig.hind[tag]["an"]
                s_sign = rig.hind[tag]["side"]
                targs[tag] = {
                    "pos": [a[0] + s_sign * (3.6 if s_sign > 0 else 4.8) * sc * u, a[1], a[2] - 4.2 * sc * u],
                    "toe": 0.0,
                    "hock": rig.hind[tag]["rest_hock"] + 42.0 * u,
                    "pole": [s_sign * 0.85, 0.35, -0.75],
                }
            rig.solve_legs(p, targs)
            return p, 34.0 * u, -24.0 * u2, 0.0, [-10.0 * u, -6.0 * u2, 12.0 * u2]
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.08, mane_lag=0.08)
    clips["death"] = make_death()

    # ================================================================================================
    # 14b. REAL-CAT FACIAL EMOTIONS & BODY LANGUAGE SUITE (8 Full-Body Moods + 8 Layered Face Overlays)
    # ================================================================================================
    def _emotion_face_eval(mood, t, L):
        """Return facial expression dict (eyes kwargs, ear_l, ear_r, jaw, tongue, tongue_tip) for any of the 8 feline moods."""
        ph = 2.0 * math.pi * t / L
        s1, c1 = math.sin(ph), math.cos(ph)
        s2 = math.sin(2.0 * ph)
        if mood == "content":
            # Soft almond eyes, warm trusting 0.65s cat slow-blink, level relaxed brow, neutral ears
            sb = pulse(t, 1.05, 0.24, 0.22, 0.26)
            return {
                "eyes": dict(blink=sb * 0.96, squint=0.40, look_x=0.10 * s1, brow_y=0.06, brow_tilt=-3.5, lid_tilt=-2.0, pupil_scale=1.02),
                "ear_l": [-4.0, -7.0 - 2.0 * s1, -7.0],
                "ear_r": [-4.0, 7.0 + 2.0 * s1, 7.0],
                "jaw": 0.0, "tg_z": 0.0, "tg_rx": 0.0, "tip_rx": 0.0,
            }
        if mood == "alert":
            # Wide bright eyes, lifted focused brows, sharp steady horizon tracking, twin forward radar ears + wind-check sniff
            scan = math.sin(ph - 0.3)
            snf = pulse(t, 0.88, 0.10, 0.38, 0.12) * (0.5 - 0.5 * math.cos(2.0 * math.pi * (t - 0.88) * 4.4))
            return {
                "eyes": dict(blink=pulse(t, 2.45, 0.06, 0.04, 0.08), wide=0.88, look_x=0.26 * scan, look_y=0.05,
                             brow_y=0.26, brow_tilt=2.5, lid_tilt=0.0, pupil_scale=0.98,
                             nose_sniff=0.72 * snf, nose_flare=0.60 * snf),
                "ear_l": [10.0, 14.0 - 4.0 * scan, 8.0],
                "ear_r": [10.0, -14.0 - 4.0 * scan, -8.0],
                "jaw": 0.0, "tg_z": 0.0, "tg_rx": 0.0, "tip_rx": 0.0,
            }
        if mood == "curious":
            # Wide bright dilated eyes (1.34x), inquisitive asymmetric brow lift, independent radar ears + cute double-sniff bursts!
            look = math.sin(ph)
            tw_l = pulse(t, 0.80, 0.10, 0.18, 0.14)
            tw_r = pulse(t, 2.10, 0.10, 0.18, 0.14)
            sn1 = pulse(t, 0.45, 0.10, 0.52, 0.12) * (0.5 - 0.5 * math.cos(2.0 * math.pi * (t - 0.45) * 4.6))
            sn2 = pulse(t, 2.05, 0.10, 0.52, 0.12) * (0.5 - 0.5 * math.cos(2.0 * math.pi * (t - 2.05) * 4.6))
            snf = max(sn1, sn2)
            return {
                "eyes": dict(blink=pulse(t, 2.75, 0.07, 0.04, 0.09), wide=0.92, look_x=0.28 * look, look_y=0.08 * c1,
                             brow_y=0.30, brow_tilt=-4.0, lid_tilt=-2.0, pupil_scale=1.34, brow_asym=0.14 * math.sin(ph),
                             nose_sniff=0.92 * snf, nose_flare=0.80 * snf),
                "ear_l": [12.0 + 5.0 * tw_l, 18.0 - 12.0 * tw_l, 6.0],
                "ear_r": [12.0 + 5.0 * tw_r, -18.0 + 12.0 * tw_r, -6.0],
                "jaw": 2.5 * max(0.0, s1), "tg_z": 0.0, "tg_rx": 0.0, "tip_rx": 0.0,
            }
        if mood == "angry":
            if is_cub:
                # Kitten Spit-Hiss! Startled wide bright eyes, flat pinned ears, puffed spit-hiss & nose wrinkle!
                spit = pulse(t, 0.55, 0.14, 0.45, 0.22) + pulse(t, 1.75, 0.14, 0.35, 0.20)
                spit = _clamp(spit, 0.0, 1.0)
                return {
                    "eyes": dict(blink=pulse(t, 2.45, 0.06, 0.04, 0.06), wide=0.82, look_x=0.08 * s2, look_y=0.02,
                                 brow_y=-0.12, brow_tilt=11.0, lid_tilt=7.0, pupil_scale=1.34,
                                 nose_sniff=0.65 * spit, nose_flare=0.75 * spit),
                    "ear_l": [-36.0, -26.0, 26.0],
                    "ear_r": [-36.0, 26.0, -26.0],
                    "jaw": 10.0 + 18.0 * spit, "tg_z": 0.0, "tg_rx": 6.0 * spit, "tip_rx": 10.0 * spit,
                }
            # Hard unblinking narrow glare, heavy inward-down predator brow (\ /), constricted sharp pupils (0.76x), airplane ears, snarling nose wrinkle!
            snarl = 0.5 + 0.5 * math.sin(ph)
            return {
                "eyes": dict(blink=0.0, squint=0.72, look_x=0.04 * s2, look_y=-0.04,
                             brow_y=-0.34, brow_tilt=15.0, lid_tilt=12.5, pupil_scale=0.76,
                             nose_sniff=0.55 + 0.35 * snarl, nose_flare=0.65 + 0.35 * snarl),
                "ear_l": [-28.0 - 4.0 * snarl, -26.0, 24.0],
                "ear_r": [-28.0 - 4.0 * snarl, 26.0, -24.0],
                "jaw": 14.0 + 7.5 * snarl, "tg_z": 0.0, "tg_rx": 3.0 * snarl, "tip_rx": 6.0 * snarl,
            }
        if mood == "fearful":
            # Wide "saucer eyes", inner-up worried brow (/ \), massive dilated adrenaline pupils (1.52x), darting gaze, pinned flat ears, defensive hiss!
            dart = math.sin(2.0 * ph) * 0.26
            hiss = pulse(t, 0.65, 0.16, 0.55, 0.24)
            return {
                "eyes": dict(blink=pulse(t, 2.25, 0.05, 0.04, 0.06), wide=1.0, look_x=dart, look_y=0.04,
                             brow_y=0.22, brow_tilt=-14.5, lid_tilt=-6.0, pupil_scale=1.52,
                             nose_sniff=0.30 + 0.45 * hiss, nose_flare=0.55 + 0.45 * hiss),
                "ear_l": [-38.0, -24.0, 26.0],
                "ear_r": [-38.0, 24.0, -26.0],
                "jaw": 10.0 + 18.0 * hiss, "tg_z": 0.0, "tg_rx": 5.0 * hiss, "tip_rx": 10.0 * hiss,
            }
        if mood == "submissive":
            # Averting gaze sideways & down, soft squinted lids, inner-up appeasing brow, frequent nervous blinks, dropped sideways ears
            nb = pulse(t, 0.70, 0.07, 0.05, 0.08) + pulse(t, 1.95, 0.07, 0.06, 0.09) + pulse(t, 2.85, 0.07, 0.04, 0.08)
            return {
                "eyes": dict(blink=min(1.0, nb), squint=0.52, look_x=0.28 + 0.05 * s1, look_y=-0.15,
                             brow_y=0.14, brow_tilt=-13.5, lid_tilt=-8.5, pupil_scale=1.18),
                "ear_l": [-14.0, -18.0, -22.0],
                "ear_r": [-14.0, 18.0, 22.0],
                "jaw": 0.0, "tg_z": 0.0, "tg_rx": 0.0, "tip_rx": 0.0,
            }
        if mood == "sleepy":
            # Heavy drooping lids (84% closed), long sluggish 1.2s blink drift, soft low brow, drowsy drooping ears
            drift = pulse(t, 1.20, 0.55, 0.65, 0.55)
            return {
                "eyes": dict(blink=drift * 0.98, squint=0.84, look_x=0.04 * s1, look_y=-0.14,
                             brow_y=-0.18, brow_tilt=-4.0, lid_tilt=-3.0, pupil_scale=0.95),
                "ear_l": [-10.0 - 4.0 * drift, -12.0, -16.0 - 4.0 * drift],
                "ear_r": [-10.0 - 4.0 * drift, 12.0, 16.0 + 4.0 * drift],
                "jaw": 0.0, "tg_z": 0.0, "tg_rx": 0.0, "tip_rx": 0.0,
            }
        # mood == "flehmen" — Iconic real-lion scent-sampling face! Active nose-wrinkle sniffing bursts into the savanna breeze!
        taste = pulse(t, 1.40, 0.20, 0.35, 0.25)
        sn_f1 = pulse(t, 0.30, 0.14, 0.78, 0.16) * (0.5 - 0.5 * math.cos(2.0 * math.pi * (t - 0.30) * 3.8))
        sn_f2 = pulse(t, 2.05, 0.14, 0.72, 0.16) * (0.5 - 0.5 * math.cos(2.0 * math.pi * (t - 2.05) * 3.8))
        sn_fl = 0.42 + 0.68 * max(sn_f1, sn_f2)
        return {
            "eyes": dict(blink=pulse(t, 2.55, 0.14, 0.14, 0.18) * 0.92, squint=0.56, look_x=0.06 * s1, look_y=0.12,
                         brow_y=0.16, brow_tilt=-6.0, lid_tilt=-4.0, pupil_scale=1.08,
                         nose_sniff=sn_fl, nose_flare=0.45 + 0.55 * max(sn_f1, sn_f2)),
            "ear_l": [-6.0, -14.0, -10.0],
            "ear_r": [-6.0, 14.0, 10.0],
            "jaw": 14.0 + 5.0 * taste, "tg_z": -1.1 * sc * taste, "tg_rx": 10.0 * taste, "tip_rx": -14.0 * taste,
        }

    def make_face_overlay(mood, L, N):
        """Face-only looping overlay clip (touches ONLY brow, lid, pupil, ear, jaw, tongue) for parallel GeckoLib controller!"""
        def pose_at(t):
            fe = _emotion_face_eval(mood, t, L)
            p = {
                "ear_left": {"rotation": fe["ear_l"]},
                "ear_right": {"rotation": fe["ear_r"]},
                "jaw": {"rotation": [fe["jaw"], 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, fe["tg_z"]], "rotation": [fe["tg_rx"], 0.0, 0.0]},
                "tongue_tip": {"rotation": [fe["tip_rx"], 0.0, 0.0]},
            }
            rig.set_eyes(p, **fe["eyes"])
            return p
        made = clip(L, pose_at, N, loop=True)
        _unwrap(made)
        return made

    def make_mood_body(mood, L, N):
        """Full-body real-cat body-language & facial emotion loop (eyes + head carriage + spine posture + tail language!)."""
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            br = math.sin(ph)
            sw = math.sin(ph - 0.4)
            fe = _emotion_face_eval(mood, t, L)

            # Default standing neutral baseline
            bx, by, bz = 0.0, -0.18 * sc + 0.22 * sc * br, 0.0
            body_r = [0.3 * br, 0.0, 0.0]
            chest_r = [-1.0 * br, 1.5 * sw, 0.0]
            waist_r = [0.5 * br, -0.8 * sw, 0.0]
            hips_r = [-0.4 * br, -0.5 * sw, 0.0]
            neck_r = [-1.0 * br, 3.0 * sw, 0.0]
            head_r = [1.0 * br, 4.0 * sw, 1.5 * sw]
            x_pad = 0.20
            hock_add = 0.0
            paw_z_f, paw_z_b = 0.0, 0.0
            tail_lift, tail_y, tail_p = 6.0, 7.0 * br, 1.5 * br
            mane_drv = [2.0 * br, -2.5 * sw, 1.0 * sw]
            mane_chest_t = None

            if mood == "content":
                by = -0.24 * sc + 0.28 * sc * br
                neck_r = [1.5 - 1.2 * br, 3.5 * sw, 2.0 * sw]
                head_r = [-1.0 + 1.0 * br, 4.5 * sw, 5.0 * math.sin(ph)]
                tail_lift = 10.0 + 4.0 * br
                tail_y = 12.0 * math.sin(ph)
                mane_drv = [2.5 * br, -3.0 * sw, 2.0 * sw]
            elif mood == "alert":
                by = 0.25 * sc + 0.14 * sc * br
                body_r = [-2.2, 0.0, 0.0]
                chest_r = [-4.2 - 0.8 * br, 2.5 * sw, 0.0]
                waist_r = [1.8, -1.5 * sw, 0.0]
                hips_r = [1.0, -0.8 * sw, 0.0]
                neck_r = [-10.5 - 0.6 * br, 6.5 * sw, 0.0]
                head_r = [6.5 + 0.6 * br, 9.5 * sw, 0.0]
                x_pad = 0.15
                tail_lift = 18.0
                tip_tw = pulse(t, 1.55, 0.12, 0.30, 0.18) * math.sin(2.0 * math.pi * (t - 1.55) * 3.0)
                tail_y = 14.0 * tip_tw
                mane_drv = [-3.0, -5.0 * sw, 0.0]
            elif mood == "curious":
                # Neck cranes forward + unmistakable curious cat head tilt (+15 deg -> -15 deg!)
                tilt = math.sin(ph)
                by = -0.75 * sc + 0.18 * sc * br
                bz = -1.35 * sc - 0.30 * sc * math.cos(ph)
                body_r = [2.6, 0.0, 0.0]
                chest_r = [3.5, 2.5 * tilt, 1.5 * tilt]
                waist_r = [-1.8, -1.8 * tilt, 0.0]
                hips_r = [-1.2, -1.0 * tilt, 0.0]
                neck_r = [8.5 - 1.0 * br, 5.5 * tilt, 4.0 * tilt]
                head_r = [-8.0 + 1.5 * math.cos(ph), 7.5 * tilt, 15.0 * tilt]
                x_pad = 0.40
                paw_z_f = -0.6 * sc
                tail_lift = 16.0 + 4.0 * math.cos(ph)
                tail_y = 12.0 * math.sin(ph)
                mane_drv = [3.5, -5.5 * tilt, -4.0 * tilt]
            elif mood == "angry":
                if is_cub:
                    # Puffed-up Kitten Spit-Hiss: high convex Halloween-cat back arch, crouched wide stance & tall bristling tail!
                    puff = 0.5 + 0.5 * math.sin(2.0 * ph)
                    by = -0.35 * sc + 0.25 * sc * puff
                    bz = 0.45 * sc
                    body_r = [1.5, 0.0, 0.0]
                    chest_r = [10.0 + 2.0 * puff, 2.0 * math.sin(ph), 0.0]
                    waist_r = [-15.0 - 2.0 * puff, -2.0 * math.sin(ph), 0.0]
                    hips_r = [-11.5, 0.0, 0.0]
                    neck_r = [-6.0, 0.0, 0.0]
                    head_r = [5.0, 0.0, 0.0]
                    x_pad = 0.85
                    hock_add = 10.0
                    tail_lift = 96.0 + 8.0 * puff
                    tail_y = 14.0 * math.sin(2.0 * ph)
                    mane_drv = [0.0, 0.0, 0.0]
                else:
                    # Tall rigid dominant stance, lowered forward-thrust head guarding throat, heavy lashing tail!
                    lash = math.sin(2.0 * ph)
                    by = 0.15 * sc + 0.16 * sc * math.sin(2.0 * ph)
                    bz = -1.45 * sc
                    body_r = [2.6, 1.8 * lash, 0.0]
                    chest_r = [5.2, 3.0 * lash, 0.0]
                    waist_r = [-6.0, -3.5 * lash, 0.0]
                    hips_r = [-4.5, -2.5 * lash, 0.0]
                    neck_r = [14.0 - 1.5 * br, -2.5 * lash, 0.0]
                    head_r = [-15.5 + 1.5 * br, -2.0 * lash, 0.0]
                    x_pad = 1.15
                    paw_z_f = -1.0 * sc
                    tail_lift = 22.0 + 4.0 * abs(lash)
                    tail_y = 30.0 * lash
                    tail_p = 5.0 * abs(lash)
                    mane_drv = [-6.0 + 2.0 * br, 4.5 * lash, 0.0]
            elif mood == "fearful":
                # Pulled tightly back & crouched low with defensive convex back-arch & guarded tucked tail!
                trem = math.sin(4.0 * ph)
                by = -2.55 * sc + 0.14 * sc * br
                bz = 2.45 * sc
                body_r = [-2.5, 0.0, 0.0]
                chest_r = [8.5, 1.5 * trem, 0.0]
                waist_r = [-11.5, -1.5 * trem, 0.0]
                hips_r = [-9.5, 0.0, 0.0]
                neck_r = [-6.5, 3.0 * math.sin(ph), 0.0]
                head_r = [11.5, 4.5 * math.sin(ph), 2.5 * math.sin(ph)]
                x_pad = 0.85
                hock_add = 18.0
                paw_z_b = 0.6 * sc
                # Tail tucked low behind haunches while staying strictly above y=0 (tail_lift=68 offsets -21 deg hips curl!)
                tail_lift = 68.0
                tail_y = 6.0 * trem
                mane_drv = [5.0, -2.0 * trem, 0.0]
                mane_chest_t = [0.0, 0.8 * sc, 0.0]
            elif mood == "submissive":
                # Low compressed appeasing posture, head dipped low & turned politely away from dominant gaze!
                by = -1.45 * sc + 0.14 * sc * br
                bz = 0.60 * sc
                body_r = [1.6, -1.8, 0.0]
                chest_r = [2.4, -2.6, -1.0]
                waist_r = [-1.6, 1.6, 0.0]
                hips_r = [-1.2, 1.2, 0.0]
                neck_r = [8.5 + 1.5 * br, -6.5 - 1.2 * br, 3.0]
                head_r = [5.0 + 1.2 * br, -10.0 - 1.8 * br, 8.0]
                x_pad = 0.42
                hock_add = 10.0
                tail_lift = 18.0
                tail_y = -10.0 + 3.0 * br
                mane_drv = [3.5, 5.0, 2.0]
                mane_chest_t = [0.0, 0.4 * sc, -0.2 * sc]
            elif mood == "sleepy":
                # Heavy drooping head nods, relaxed low shoulders, deep sluggish breaths
                nod = 0.5 - 0.5 * math.cos(ph)
                by = -0.80 * sc + 0.30 * sc * br
                body_r = [1.8 + 0.6 * nod, 0.0, 0.0]
                chest_r = [2.8 + 1.0 * nod - 1.2 * br, 0.0, 0.0]
                waist_r = [-1.2 + 0.6 * br, 0.0, 0.0]
                hips_r = [-1.2, 0.0, 0.0]
                neck_r = [9.5 + 5.5 * nod, 2.0 * sw, 1.5 * sw]
                head_r = [6.5 + 7.5 * nod, 2.5 * sw, 3.0 * sw]
                x_pad = 0.22
                hock_add = 5.0
                tail_lift = 12.0
                tail_y = 4.0 * br
                mane_drv = [4.0 + 2.5 * nod, 0.0, 0.0]
            else:  # flehmen
                # Iconic lion scent-sampling: neck stretched forward & UP, nose high in the breeze, dreamy swaying head!
                sniff = math.sin(ph)
                by = -0.12 * sc + 0.18 * sc * br
                bz = -0.85 * sc
                body_r = [-2.0, 0.0, 0.0]
                chest_r = [-2.8 - 0.8 * br, 1.8 * sniff, 0.0]
                waist_r = [1.2, -1.0 * sniff, 0.0]
                hips_r = [0.8, -0.6 * sniff, 0.0]
                neck_r = [-10.5 - 1.8 * br, 4.0 * sniff, 1.2 * sniff]
                head_r = [-12.5 - 2.0 * math.cos(ph), 4.8 * sniff, 3.0 * sniff]
                x_pad = 0.25
                tail_lift = 18.0
                tail_y = 8.0 * sniff
                mane_drv = [-4.5, -3.0 * sniff, 0.0]

            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [bx, by, bz], "rotation": body_r},
                "chest": {"rotation": chest_r},
                "waist": {"rotation": waist_r},
                "hips": {"rotation": hips_r},
                "neck": {"rotation": neck_r},
                "head": {"rotation": head_r},
                "jaw": {"rotation": [fe["jaw"], 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, fe["tg_z"]], "rotation": [fe["tg_rx"], 0.0, 0.0]},
                "tongue_tip": {"rotation": [fe["tip_rx"], 0.0, 0.0]},
                "ear_left": {"rotation": fe["ear_l"]},
                "ear_right": {"rotation": fe["ear_r"]},
            }
            rig.set_eyes(p, **fe["eyes"])
            targs = rest_targets(x_pad=x_pad)
            for tag in ("fl", "fr"):
                targs[tag]["pos"][2] += paw_z_f
            for tag in ("bl", "br"):
                targs[tag]["pos"][2] += paw_z_b
                targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + hock_add, 12.0, 56.0)
            rig.solve_legs(p, targs)
            if mood == "angry":
                c_ang = 0.72 + 0.10 * abs(math.sin(2.0 * ph))
                rig.set_claws(p, fl=c_ang, fr=c_ang, hook=0.0)
            elif mood == "fearful":
                c_fr = 0.88 + 0.08 * abs(math.sin(4.0 * ph))
                rig.set_claws(p, fl=c_fr, fr=c_fr, bl=0.45, br=0.45, hook=0.0)
            if mane_chest_t is not None:
                return p, tail_lift, tail_y, tail_p, mane_drv, mane_chest_t
            return p, tail_lift, tail_y, tail_p, mane_drv

        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.08, mane_lag=0.075)

    for _mood, _len, _steps in (
        ("content", 3.80, 38),
        ("alert", 3.00, 30),
        ("curious", 3.40, 34),
        ("angry", 2.80, 32),
        ("fearful", 2.80, 32),
        ("submissive", 3.40, 34),
        ("sleepy", 4.20, 42),
        ("flehmen", 3.60, 36),
    ):
        if is_cub and _mood == "flehmen":
            continue
        clips[f"mood_{_mood}"] = make_mood_body(_mood, _len, _steps)
        clips[f"face_{_mood}"] = make_face_overlay(_mood, _len, _steps)

    # ================================================================================================
    # 14c. SIGNATURE LIONESS & CUB BEHAVIORS (Ambush Freeze, Maternal Cub Groom, Play-Pounce, Wrestle, Mama Nuzzle)
    # ================================================================================================
    if is_lns:
        # L1. AMBUSH_FREEZE (2.40s loop) — Melts visibly flatter into the grass than `stalk`, flat pinned ears,
        # rock-steady gaze, and ONLY a tense hypnotic tail-tip flick!
        def make_ambush_freeze():
            L, N = 2.40, 36
            def frame(i, t):
                ph = 2.0 * math.pi * t / L
                br = math.sin(ph)
                # Body stays stone-still; crisp predator tail-tip twitch burst twice per loop!
                tw_env = pulse(t, 0.35, 0.10, 0.45, 0.16) + pulse(t, 1.50, 0.10, 0.45, 0.16)
                tw = _clamp(tw_env, 0.0, 1.0) * math.sin(2.0 * math.pi * t * 3.5) * 20.0
                dy = -6.25 * sc + 0.05 * sc * br
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.0, dy, 0.0], "rotation": [2.4, 0.0, 0.0]},
                    "chest": {"rotation": [11.0 - 0.3 * br, 0.0, 0.0]},
                    "waist": {"rotation": [-4.0 + 0.2 * br, 0.0, 0.0]},
                    "hips": {"rotation": [-4.4, 0.0, 0.0]},
                    "neck": {"rotation": [15.0, 0.0, 0.0]},
                    "head": {"rotation": [-25.5, 0.8 * math.sin(ph), 0.0]},
                    "jaw": {"rotation": [0.0, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
                    "ear_left": {"rotation": [-30.0, -18.0, 16.0]},
                    "ear_right": {"rotation": [-30.0, 18.0, -16.0]},
                }
                rig.set_eyes(p, wide=0.60, squint=0.45, pupil_scale=1.36, brow_y=-0.18, brow_tilt=8.5, look_x=0.04 * math.sin(ph))
                targs = rest_targets(x_pad=1.40)
                for tag in ("fl", "fr"):
                    s_sign = rig.fore[tag]["side"]
                    targs[tag]["pos"][2] -= 1.9 * sc
                    targs[tag]["pole"] = [s_sign * 0.70, 0.30, 1.0]
                for tag in ("bl", "br"):
                    targs[tag]["hock"] = 51.0
                rig.solve_legs(p, targs)
                return p, 42.0, tw, 1.2 * br, [0.0, 0.0, 0.0]
            return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.07, mane_lag=0.07)

        # L2. CUB_GROOM (3.20s) — Affectionate maternal dip & 3 slow gentle upward tongue licks onto a cub in front!
        def make_cub_groom():
            L, N = 3.20, 64
            def lick(t, t0, dur):
                if t < t0 or t > t0 + dur:
                    return 0.0, 0.0
                u = (t - t0) / dur
                if u < 0.25:
                    e = ease(u / 0.25)
                    return e, -e
                if u < 0.72:
                    return 1.0, -1.0 + 2.0 * ease((u - 0.25) / 0.47)
                e = 1.0 - ease((u - 0.72) / 0.28)
                return e, e

            def frame(i, t):
                dip = _kscal(t, ((0.0, 0.0), (0.48, 1.0), (2.68, 1.0), (L, 0.0)))
                e1, s1 = lick(t, 0.56, 0.64)
                e2, s2 = lick(t, 1.28, 0.66)
                e3, s3 = lick(t, 2.02, 0.62)
                ext = max(e1, e2, e3)
                swp = s1 + s2 + s3
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.0, -0.20 * sc - 1.6 * sc * dip, -1.2 * sc * dip], "rotation": [5.5 * dip, 0.0, 0.0]},
                    "chest": {"rotation": [5.0 * dip - 1.5 * swp, 0.0, 0.0]},
                    "waist": {"rotation": [-3.0 * dip, 0.0, 0.0]},
                    "hips": {"rotation": [-2.2 * dip, 0.0, 0.0]},
                    "neck": {"rotation": [26.0 * dip - 6.5 * swp, 3.0 * dip, 0.0]},
                    "head": {"rotation": [12.0 * dip - 9.0 * swp, 4.0 * dip, 5.0 * dip], },
                    "jaw": {"rotation": [16.0 * ext, 0.0, 0.0]},
                    "tongue": {"position": [0.0, -0.06 * sc * ext, -2.2 * sc * ext], "rotation": [14.0 * ext, 0.0, 0.0]},
                    "tongue_tip": {"rotation": [(8.0 + 20.0 * max(0.0, swp)) * ext, 0.0, 0.0]},
                    "ear_left": {"rotation": [-8.0 * dip, -10.0 * dip, -10.0 * dip]},
                    "ear_right": {"rotation": [-8.0 * dip, 10.0 * dip, 10.0 * dip]},
                }
                rig.set_eyes(p, blink=pulse(t, 1.50, 0.14, 0.22, 0.16) * 0.90, squint=0.52 * dip, look_y=-0.12 * dip)
                targs = rest_targets(x_pad=0.55 * dip)
                rig.solve_legs(p, targs)
                return p, 34.0 * dip, 12.0 * dip * math.sin(2.0 * math.pi * t / L), 2.0 * dip, [0.0, 0.0, 0.0]
            return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.09, mane_lag=0.09)

        clips["ambush_freeze"] = make_ambush_freeze()
        clips["cub_groom"] = make_cub_groom()

    if is_cub:
        # C1. PLAY_POUNCE (1.65s) — Low play-crouch -> iconic rapid BUTT-WIGGLE -> high goofy spring-leap -> paw splat!
        def make_play_pounce():
            L, N = 1.65, 50
            def frame(i, t):
                crouch = _kscal(t, ((0.0, 0.0), (0.18, 1.0), (0.64, 1.0), (0.86, 0.0), (L, 0.0)))
                wig_env = pulse(t, 0.20, 0.08, 0.34, 0.10)
                wig = wig_env * math.sin(2.0 * math.pi * (t - 0.20) * 5.2)
                u_air = _clamp((t - 0.68) / 0.50, 0.0, 1.0)
                arc = math.sin(math.pi * u_air) if 0.68 <= t <= 1.18 else 0.0
                splat = pulse(t, 1.16, 0.08, 0.10, 0.24)
                dy = -0.18 * sc - 3.6 * sc * crouch + 8.4 * sc * arc - 2.2 * sc * splat
                dz = 2.0 * sc * crouch - 4.0 * sc * arc - 2.4 * sc * splat
                body_p = 10.0 * crouch - 18.0 * math.sin(math.pi * _clamp((t - 0.68) / 0.26, 0.0, 1.0)) + 13.0 * math.sin(math.pi * _clamp((t - 0.94) / 0.24, 0.0, 1.0)) + 4.0 * splat
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.45 * sc * wig, dy, dz], "rotation": [body_p, 4.0 * wig, 5.0 * wig]},
                    "chest": {"rotation": [8.0 * crouch - 10.0 * arc + 5.0 * splat, -4.0 * wig, -3.0 * wig]},
                    "waist": {"rotation": [-5.0 * crouch + 12.0 * arc, 16.0 * wig, 10.0 * wig]},
                    "hips": {"rotation": [-6.0 * crouch + 10.0 * arc, 20.0 * wig, 12.0 * wig]},
                    "neck": {"rotation": [11.0 * crouch - 5.0 * arc + 4.0 * splat, -5.0 * wig, 0.0]},
                    "head": {"rotation": [-19.0 * crouch + 4.0 * arc - 6.0 * splat, -4.0 * wig, 0.0]},
                    "jaw": {"rotation": [24.0 * arc + 10.0 * splat, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [4.0 * arc, 0.0, 0.0]},
                    "tongue_tip": {"rotation": [8.0 * arc, 0.0, 0.0]},
                    "ear_left": {"rotation": [12.0 * crouch - 6.0 * arc, 14.0 * crouch, 8.0 * crouch]},
                    "ear_right": {"rotation": [12.0 * crouch - 6.0 * arc, -14.0 * crouch, -8.0 * crouch]},
                }
                rig.set_eyes(p, wide=0.90 * max(crouch, arc), pupil_scale=1.36, brow_y=0.20 * crouch)
                targs = rest_targets(x_pad=0.80 * max(crouch, splat))
                for tag in ("fl", "fr"):
                    w = rig.fore[tag]["wr"]
                    s_sign = rig.fore[tag]["side"]
                    targs[tag] = {
                        "pos": [w[0] + s_sign * (0.9 * crouch + 1.8 * arc + 1.2 * splat) * sc,
                                w[1] + 7.2 * sc * arc,
                                w[2] - (1.8 * crouch + 6.8 * arc + 2.4 * splat) * sc],
                        "toe": 26.0 * arc,
                    }
                for tag in ("bl", "br"):
                    a = rig.hind[tag]["an"]
                    s_sign = rig.hind[tag]["side"]
                    targs[tag] = {
                        "pos": [a[0] + s_sign * 0.9 * sc * crouch, a[1] + 5.8 * sc * arc, a[2] + 6.2 * sc * arc],
                        "toe": 28.0 * arc,
                        "hock": _clamp(rig.hind[tag]["rest_hock"] + 22.0 * crouch - 10.0 * arc + 10.0 * splat, 12.0, 56.0),
                    }
                rig.solve_legs(p, targs)
                # Tiny playful milk claws flash 55% mid-leap & retract on splat!
                f_c = 0.55 * _kscal(t, ((0.0, 0.0), (0.68, 0.0), (0.80, 1.0), (1.14, 1.0), (1.30, 0.0), (L, 0.0)))
                rig.set_claws(p, fl=f_c, fr=f_c, hook=0.8 if arc > 0.2 else 0.0)
                return p, 52.0 * crouch + 40.0 * arc + 24.0 * splat, 32.0 * wig, -4.0 * arc, [0.0, 0.0, 0.0]
            return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.055, mane_lag=0.055)

        # C2. PLAY_WRESTLE (2.20s) — Playful side-shoulder flop & alternating front paw-bats in the air (0.00 px clip!)
        def make_play_wrestle():
            L, N = 2.20, 56
            def frame(i, t):
                # Lift front paws cleanly UP before rolling onto shoulder & unroll before planting (0.00 px clip!)
                lift_f = _kscal(t, ((0.0, 0.0), (0.18, 1.0), (1.92, 1.0), (L, 0.0)))
                flop = _kscal(t, ((0.0, 0.0), (0.14, 0.0), (0.46, 1.0), (1.64, 1.0), (1.98, 0.0), (L, 0.0)))
                bat_l = flop * math.sin(2.0 * math.pi * (t - 0.44) * 2.4)
                bat_r = flop * math.sin(2.0 * math.pi * (t - 0.44) * 2.4 + math.pi)
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.7 * sc * flop, -0.18 * sc - 1.8 * sc * flop, 0.0],
                             "rotation": [-12.0 * flop, 6.0 * flop, 34.0 * flop]},
                    "chest": {"rotation": [-6.0 * flop, 8.0 * flop + 6.0 * bat_l, 10.0 * flop]},
                    "waist": {"rotation": [-4.0 * flop, -8.0 * flop, -12.0 * flop]},
                    "hips": {"rotation": [-6.0 * flop, -6.0 * flop, -14.0 * flop]},
                    "neck": {"rotation": [10.0 * flop, -14.0 * flop, -18.0 * flop]},
                    "head": {"rotation": [8.0 * flop, -10.0 * flop + 6.0 * bat_l, -20.0 * flop]},
                    "jaw": {"rotation": [22.0 * flop + 6.0 * abs(bat_l), 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * flop, 0.0, 0.0]},
                    "tongue_tip": {"rotation": [10.0 * flop, 0.0, 0.0]},
                    "ear_left": {"rotation": [-12.0 * flop, -10.0 * flop, -14.0 * flop]},
                    "ear_right": {"rotation": [-8.0 * flop, 10.0 * flop, 12.0 * flop]},
                }
                rig.set_eyes(p, wide=0.88 * flop, pupil_scale=1.35, brow_y=0.16 * flop, look_x=-0.16 * flop)
                targs = rest_targets(x_pad=0.75 * flop)
                for tag in ("bl", "br"):
                    s_sign = rig.hind[tag]["side"]
                    targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 22.0 * flop, 12.0, 56.0)
                    targs[tag]["pole"] = [s_sign * 0.60, 0.25, -0.85]
                fb = _kscal(t, ((0.0, 0.0), (0.06, 1.0), (2.06, 1.0), (L, 0.0)))
                fl1 = [-68.0 * lift_f + 16.0 * bat_l, -18.0 * flop, -14.0 * flop]
                fl2 = [34.0 * lift_f + 22.0 * bat_l, -24.0 * flop, 0.0]
                flP = [26.0 * flop + 12.0 * bat_l, 0.0, 0.0]
                fr1 = [-72.0 * lift_f + 16.0 * bat_r, 22.0 * flop, 16.0 * flop]
                fr2 = [32.0 * lift_f + 22.0 * bat_r, 26.0 * flop, 0.0]
                frP = [26.0 * flop + 12.0 * bat_r, 0.0, 0.0]
                targs["fl"] = {"pos": [targs["fl"]["pos"][0], targs["fl"]["pos"][1] + 2.8 * sc * lift_f, targs["fl"]["pos"][2]],
                               "fk": (fl1, fl2, flP), "fk_blend": fb}
                targs["fr"] = {"pos": [targs["fr"]["pos"][0], targs["fr"]["pos"][1] + 2.8 * sc * lift_f, targs["fr"]["pos"][2]],
                               "fk": (fr1, fr2, frP), "fk_blend": fb}
                rig.solve_legs(p, targs)
                rig.set_claws(p, fl=0.42 * flop * max(0.0, bat_l), fr=0.42 * flop * max(0.0, bat_r), hook=0.5)
                return p, 64.0 * flop, 24.0 * bat_l, 4.0 * flop, [0.0, 0.0, 0.0]
            return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.07, mane_lag=0.07)

        # C3. MAMA_NUZZLE (1.85s) — Happy high tail + nose stretched UP high with closed trusting eyes for affectionate chin-bumps!
        def make_mama_nuzzle():
            L, N = 1.85, 42
            def frame(i, t):
                nuz = _kscal(t, ((0.0, 0.0), (0.34, 1.0), (1.42, 1.0), (L, 0.0)))
                bump = nuz * math.sin(2.0 * math.pi * _clamp((t - 0.30) / 1.15, 0.0, 1.0))
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.5 * sc * bump, -0.15 * sc + 0.55 * sc * nuz, -1.2 * sc * nuz],
                             "rotation": [-5.5 * nuz, 4.0 * bump, 3.0 * bump]},
                    "chest": {"rotation": [-6.5 * nuz, 5.0 * bump, 4.0 * bump]},
                    "waist": {"rotation": [3.5 * nuz, -3.0 * bump, -2.0 * bump]},
                    "hips": {"rotation": [2.5 * nuz, -2.0 * bump, 0.0]},
                    "neck": {"rotation": [-22.0 * nuz, 10.0 * bump, -8.0 * bump]},
                    "head": {"rotation": [-14.0 * nuz - 5.0 * abs(bump), 14.0 * bump, -14.0 * bump]},
                    "jaw": {"rotation": [0.0, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
                    "ear_left": {"rotation": [-6.0 * nuz, -10.0 * nuz, -12.0 * nuz]},
                    "ear_right": {"rotation": [-6.0 * nuz, 10.0 * nuz, 12.0 * nuz]},
                }
                rig.set_eyes(p, blink=0.88 * nuz, squint=0.55 * nuz, look_y=0.14 * nuz)
                targs = rest_targets(x_pad=0.25 * nuz)
                step = pulse(t, 0.22, 0.16, 0.06, 0.14)
                targs["fl"]["pos"][1] += 1.6 * sc * step
                targs["fl"]["pos"][2] -= 1.4 * sc * nuz
                rig.solve_legs(p, targs)
                return p, 68.0 * nuz, 18.0 * bump, 4.0 * nuz, [0.0, 0.0, 0.0]
            return _bake_clip(rig, L, N, frame, loop=False, tail_lag=0.075, mane_lag=0.075)

        clips["play_pounce"] = make_play_pounce()
        clips["play_wrestle"] = make_play_wrestle()
        clips["mama_nuzzle"] = make_mama_nuzzle()

        # C4. PLAY-WRESTLING DUETS (2026-11-28, v2 remake) — Lively, bouncy, zero-slide two-cub play wrestling!
        # Grounded paws stay 100% locked at rest (x, z); all stage travel happens strictly while airborne; soft velvet
        # paws (claws 0.0) solve directly onto the partner's posed 3D chest surface; active beats every 0.4-0.6s!
        def make_cub_duets():
            DA = -0.85  # LionEntity.Measures.of(CUB).drawAheadPx

            # --- DUET 1: cub_pounce_tumble (3.50 s, 70 ticks — Oblivious Paw-Groom Ambush & Flush-on-Grass Roll!) --
            # Clever genuine sneak-up: Cub B is ALREADY turned broadside (136 deg) casually licking/grooming its lifted
            # front right paw, completely oblivious! No fake "walk-turn around to expose your flank" setup!
            # Beat 1 (0.00..0.52): Cub B calmly grooms its lifted front paw; Cub A drops into a low butt-wiggle crouch!
            # Beat 2 (0.52..0.95): Cub A launches a spring-pounce squarely onto Cub B's broadside shoulder (push_down)!
            # Beat 3 (0.95..2.42): REAL GRAVITY push-down -> flush-on-grass side roll (-82 deg, ZERO floating!) with
            #                      Cub B's head & eyes curled back up looking right at Cub A + playful chest pats!
            # Beat 4 (2.42..3.50): B rolls back to belly FIRST, pushes up, bucks A back, and takes a quick curved
            #                      4-beat turn-step (136 -> 176 deg) so both cubs finish naturally facing each other!
            L1, N1 = 3.50, 70

            def pounce_path_a(t):
                # Moves ONLY on genuine pounce leap (0.52..0.88) and startled buck-back hop (2.56..3.04)!
                w_go = ease(_clamp((t - 0.52) / 0.36, 0.0, 1.0))
                w_bk = ease(_clamp((t - 2.56) / 0.48, 0.0, 1.0))
                w = w_go * (1.0 - w_bk)
                return (-2.0 * w, 18.0 + (10.0 - 18.0) * w, 10.0 * w)

            def pounce_path_b(t):
                # Starts ALREADY broadside at (2.6, -12.4, 136 deg) oblivious & grooming — 100% stationary through
                # grooming, push-down, flush roll & belly push-up (0.00..2.80), then does a snappy curved 40-deg
                # turn-step (2.80..3.32) to face Cub A cleanly at (2.6, -13.6, 176 deg)!
                if t < 2.80:
                    return (2.6, -12.4, 136.0)
                u = ease(_clamp((t - 2.80) / 0.52, 0.0, 1.0))
                return (2.6, -12.4 - 1.2 * u, 136.0 + 40.0 * u)

            # 4-beat world-locked stepping plan for Cub B's quick end turn-step (2.80..3.32) to face Cub A.
            _CUB_B_STEPS = {
                "br": [(2.80, 2.98, 3.08), (3.08, 3.24, 3.32)],
                "fr": [(2.86, 3.04, 3.14), (3.14, 3.28, 3.32)],
                "bl": [(2.92, 3.10, 3.20), (3.16, 3.30, 3.32)],
                "fl": [(2.98, 3.16, 3.26), (3.20, 3.32, 3.32)],
            }

            def _cub_b_rest(tag):
                return list(rig.fore[tag]["wr"]) if tag in ("fl", "fr") else list(rig.hind[tag]["an"])

            def _cub_b_foot_world(tag, t_pose):
                bx, bz, byaw = pounce_path_b(t_pose)
                rp = _cub_b_rest(tag)
                return stage_to_world((bx, bz), byaw, [rp[0], 0.0, rp[2]], 1.0, DA)

            def _cub_b_step_target(tag, t):
                bx, bz, byaw = pounce_path_b(t)
                rp = _cub_b_rest(tag)
                w_cur = _cub_b_foot_world(tag, 0.0)
                lift = 0.0
                for t0, t1, t_land in _CUB_B_STEPS[tag]:
                    w_nxt = _cub_b_foot_world(tag, t_land)
                    if t < t0:
                        break
                    if t <= t1:
                        u_sw = _clamp((t - t0) / max(1e-6, t1 - t0), 0.0, 1.0)
                        ue = ease(_clamp((u_sw - 0.18) / 0.64, 0.0, 1.0))
                        w_cur = [w_cur[k] * (1.0 - ue) + w_nxt[k] * ue for k in range(3)]
                        lift = math.sin(math.pi * u_sw)
                        break
                    w_cur = w_nxt
                loc = world_to_stage((bx, bz), byaw, w_cur, 1.0, DA)
                return [loc[0], rp[1] + 2.6 * sc * lift, loc[2]], lift

            def torso_pounce_b(t):
                # Oblivious paw-grooming right from t=0 (smoothly from idle), then startled glance right before impact!
                groom = _kscal(t, ((0.0, 0.0), (0.14, 1.0), (0.56, 1.0), (0.70, 0.0), (L1, 0.0)))
                lick = groom * max(0.0, math.sin(2.0 * math.pi * (t - 0.14) * 3.2))
                brace = pulse(t, 0.68, 0.08, 0.12, 0.10)
                # REAL GRAVITY: On exact impact (0.86..1.10), drop straight down to grass (drop=1.0, dy=-4.15).
                # ONLY AFTER belly is down on grass (1.14..1.44) roll sideways -82 deg flush ON the grass (roll_w=1.0).
                # To stand up: unroll back to belly FIRST (2.12..2.42), THEN push straight up off grass (2.46..2.78)!
                drop = _kscal(t, ((0.0, 0.0), (0.86, 0.0), (1.10, 1.0), (2.46, 1.0), (2.78, 0.0), (L1, 0.0)))
                roll_w = _kscal(t, ((0.0, 0.0), (1.14, 0.0), (1.44, 1.0), (2.12, 1.0), (2.42, 0.0), (L1, 0.0)))
                heave = pulse(t, 2.44, 0.10, 0.08, 0.16)
                turn_end = pulse(t, 2.78, 0.10, 0.34, 0.14)
                lead_end = pulse(t, 2.74, 0.10, 0.30, 0.16)
                wiggle = roll_w * math.sin(2.0 * math.pi * (t - 1.36) * 2.4)
                bat_l = roll_w * math.sin(2.0 * math.pi * (t - 1.38) * 3.0)
                bat_r = roll_w * math.sin(2.0 * math.pi * (t - 1.38) * 3.0 + math.pi * 0.85)
                kick_l = roll_w * math.sin(2.0 * math.pi * (t - 1.38) * 4.0)
                kick_r = roll_w * math.sin(2.0 * math.pi * (t - 1.38) * 4.0 + math.pi)
                w_bob = turn_end * 0.24 * math.sin(4.0 * math.pi * (t - 2.80) / 0.52)

                dy = (-0.18 * sc - 0.55 * sc * groom - 0.45 * sc * turn_end + w_bob * sc - 1.0 * sc * brace
                      - 4.15 * sc * drop - 0.65 * sc * roll_w + 1.2 * sc * heave)
                body_p = (4.0 * groom - 2.0 * turn_end + 5.0 * brace + 4.0 * drop * (1.0 - roll_w) - 4.0 * roll_w
                          - 12.0 * heave)
                body_y = 6.0 * roll_w + 4.0 * wiggle
                body_r = 4.0 * groom + 3.5 * turn_end - 82.0 * roll_w + 4.0 * wiggle
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.0, dy, 0.0], "rotation": [body_p, body_y, body_r]},
                    "chest": {"rotation": [5.0 * groom + 4.0 * brace + 8.0 * roll_w - 6.0 * heave,
                                           8.0 * groom - 10.0 * turn_end - 14.0 * roll_w + 4.0 * bat_l, 4.0 * roll_w]},
                    "waist": {"rotation": [-3.0 * groom - 4.0 * brace - 4.0 * roll_w + 6.0 * heave,
                                           -8.0 * turn_end - 5.0 * wiggle, 5.0 * roll_w]},
                    "hips": {"rotation": [-3.0 * groom - 5.0 * brace - 4.0 * roll_w + 8.0 * heave,
                                          -6.0 * turn_end - 6.0 * wiggle, 6.0 * roll_w]},
                    "neck": {"rotation": [20.0 * groom - 6.0 * lick - 6.0 * drop * (1.0 - roll_w) + 14.0 * roll_w + 8.0 * heave,
                                          12.0 * groom - 14.0 * lead_end - 14.0 * brace - 22.0 * roll_w,
                                          6.0 * groom - 5.0 * lead_end + 18.0 * roll_w]},
                    "head": {"rotation": [16.0 * groom - 8.0 * lick - 6.0 * drop * (1.0 - roll_w) + 16.0 * roll_w,
                                          14.0 * groom - 18.0 * lead_end - 18.0 * brace - 26.0 * roll_w + 6.0 * bat_l,
                                          8.0 * groom - 6.0 * lead_end + 20.0 * roll_w]},
                    "jaw": {"rotation": [14.0 * lick + 20.0 * roll_w + 6.0 * abs(bat_l) + 12.0 * drop * (1.0 - roll_w) + 16.0 * heave, 0.0, 0.0]},
                    "tongue": {"position": [0.0, -0.05 * sc * lick, -1.6 * sc * lick], "rotation": [12.0 * lick + 5.0 * max(roll_w, heave), 0.0, 0.0]},
                    "tongue_tip": {"rotation": [18.0 * lick + 10.0 * max(roll_w, heave), 0.0, 0.0]},
                    "ear_left": {"rotation": [-6.0 * groom - 10.0 * roll_w, -8.0 * roll_w, -8.0 * groom - 10.0 * roll_w]},
                    "ear_right": {"rotation": [-6.0 * groom - 8.0 * roll_w, 10.0 * roll_w, 8.0 * groom + 10.0 * roll_w]},
                }
                st = (groom, lick, brace, drop, roll_w, heave, turn_end, lead_end, wiggle, bat_l, bat_r, kick_l, kick_r)
                return p, st

            def frame_pounce_b(i, t):
                p, st = torso_pounce_b(t)
                groom, lick, brace, drop, roll_w, heave, turn_end, lead_end, wiggle, bat_l, bat_r, kick_l, kick_r = st
                blink_b = pulse(t, 0.34, 0.08, 0.06, 0.08) + pulse(t, 1.68, 0.06, 0.04, 0.08) + pulse(t, 2.86, 0.06, 0.04, 0.08)
                rig.set_eyes(p, blink=0.85 * min(1.0, blink_b), squint=0.45 * groom,
                             wide=0.90 * max(brace, drop, heave),
                             pupil_scale=1.38, brow_y=0.20 * max(brace, drop, heave),
                             look_x=-0.38 * roll_w - 0.20 * brace, look_y=-0.16 * groom + 0.14 * roll_w)
                targs = {}
                fb_f = _kscal(t, ((0.0, 0.0), (0.98, 0.0), (1.18, 1.0), (2.38, 1.0), (2.60, 0.0), (L1, 0.0)))
                fb_b = _kscal(t, ((0.0, 0.0), (1.04, 0.0), (1.24, 1.0), (2.32, 1.0), (2.54, 0.0), (L1, 0.0)))
                fl_pos, fl_lift = _cub_b_step_target("fl", t)
                fr_pos, fr_lift = _cub_b_step_target("fr", t)
                bl_pos, bl_lift = _cub_b_step_target("bl", t)
                br_pos, br_lift = _cub_b_step_target("br", t)
                # Lift front right paw smoothly up toward lowered muzzle during oblivious paw-grooming (0.00..0.70)!
                fr_groom = [fr_pos[0] + 0.6 * sc * groom, fr_pos[1] + 4.4 * sc * groom + 0.4 * sc * lick, fr_pos[2] - 2.6 * sc * groom]
                targs["fl"] = {
                    "pos": fl_pos,
                    "toe": 20.0 * fl_lift,
                    "fk": ([-82.0 + 18.0 * roll_w + 14.0 * bat_l, 10.0 + 16.0 * roll_w, 6.0 + 22.0 * roll_w],
                           [18.0 + 38.0 * roll_w + 14.0 * bat_l, 12.0 * roll_w, 0.0],
                           [14.0 + 12.0 * roll_w + 10.0 * bat_l, 0.0, 0.0]),
                    "fk_blend": fb_f,
                }
                targs["fr"] = {
                    "pos": fr_groom,
                    "toe": 20.0 * fr_lift,
                    "paw_local": [36.0, -14.0, 10.0],
                    "paw_blend": groom,
                    "fk": ([-82.0 - 22.0 * roll_w + 10.0 * bat_r, -8.0 - 10.0 * roll_w, -8.0 - 48.0 * roll_w],
                           [18.0 + 74.0 * roll_w + 10.0 * bat_r, -12.0 * roll_w, 0.0],
                           [14.0 + 20.0 * roll_w, 0.0, 0.0]),
                    "fk_blend": fb_f,
                }
                targs["bl"] = {
                    "pos": bl_pos,
                    "toe": 20.0 * bl_lift,
                    "hock": _clamp(rig.hind["bl"]["rest_hock"] + 14.0 * bl_lift + 16.0 * brace + 24.0 * drop * (1.0 - roll_w), 12.0, 56.0),
                    "fk": ([-52.0 + 22.0 * kick_l, -10.0, -16.0],
                           [62.0 - 18.0 * kick_l, 0.0, 0.0],
                           [-38.0 + 14.0 * kick_l, 0.0, 0.0],
                           [24.0 + 10.0 * kick_l, 0.0, 0.0]),
                    "fk_blend": fb_b,
                }
                targs["br"] = {
                    "pos": br_pos,
                    "toe": 20.0 * br_lift,
                    "hock": _clamp(rig.hind["br"]["rest_hock"] + 14.0 * br_lift + 16.0 * brace + 24.0 * drop * (1.0 - roll_w), 12.0, 56.0),
                    "fk": ([-78.0 + 12.0 * kick_r, -16.0, -46.0],
                           [84.0 - 12.0 * kick_r, 0.0, 0.0],
                           [-52.0 + 10.0 * kick_r, 0.0, 0.0],
                           [30.0, 0.0, 0.0]),
                    "fk_blend": fb_b,
                }
                rig.solve_legs(p, targs)
                rig.set_claws(p, fl=0.0, fr=0.0, bl=0.0, br=0.0)
                return p, 22.0 * groom + 44.0 * brace + 52.0 * roll_w + 38.0 * heave, 12.0 * groom * math.sin(2.0 * math.pi * t * 1.4) + 20.0 * wiggle - 16.0 * turn_end, 0.0, [0.0, 0.0, 0.0]

            def frame_pounce_a(i, t):
                pb, _ = torso_pounce_b(t)
                mb, ob = rig.fk_world(pb, ("root", "body", "chest", "waist", "hips", "neck", "head"))
                xb, zb, yb = pounce_path_b(t)
                xa, za, ya = pounce_path_a(t)
                roll_b = _kscal(t, ((0.0, 0.0), (1.14, 0.0), (1.44, 1.0), (2.12, 1.0), (2.42, 0.0), (L1, 0.0)))
                b_pt_l = [4.0 * roll_b + 2.2 * (1.0 - roll_b), 10.2 * roll_b + 12.6 * (1.0 - roll_b), -5.0]
                b_pt_r = [4.0 * roll_b - 2.2 * (1.0 - roll_b), 10.2 * roll_b + 12.6 * (1.0 - roll_b), -8.2]
                loc_fl = world_to_stage((xa, za), ya, surface_target(stage_to_world((xb, zb), yb, rig.world_pt(mb, ob, "chest", b_pt_l), 1.0, DA), (0.0, 1.0, 0.0), 1.8), 1.0, DA)
                loc_fr = world_to_stage((xa, za), ya, surface_target(stage_to_world((xb, zb), yb, rig.world_pt(mb, ob, "chest", b_pt_r), 1.0, DA), (0.0, 1.0, 0.0), 1.8), 1.0, DA)

                crouch = _kscal(t, ((0.0, 0.0), (0.12, 1.0), (0.44, 1.0), (0.54, 0.0), (L1, 0.0)))
                wig_env = pulse(t, 0.14, 0.06, 0.24, 0.08)
                wig = wig_env * math.sin(2.0 * math.pi * (t - 0.14) * 5.8)
                pounce_arc = math.sin(math.pi * _clamp((t - 0.52) / 0.36, 0.0, 1.0)) if 0.52 <= t <= 0.88 else 0.0
                pin = _kscal(t, ((0.0, 0.0), (0.82, 0.0), (0.92, 1.0), (2.46, 1.0), (2.58, 0.0), (L1, 0.0)))
                push_down = pulse(t, 0.86, 0.10, 0.16, 0.16)
                pat_l = pin * (1.0 - push_down) * max(0.0, math.sin(2.0 * math.pi * (t - 1.18) * 2.6))
                pat_r = pin * (1.0 - push_down) * max(0.0, math.sin(2.0 * math.pi * (t - 1.18) * 2.6 + math.pi))
                nip_bob = pulse(t, 1.60, 0.12, 0.08, 0.14)
                hop_bk = math.sin(math.pi * _clamp((t - 2.56) / 0.48, 0.0, 1.0)) if 2.56 <= t <= 3.04 else 0.0
                bow_end = pulse(t, 3.02, 0.08, 0.18, 0.18)
                bounce = pin * 0.45 * math.sin(2.0 * math.pi * (t - 1.18) * 2.6)

                dy = (-0.18 * sc - 2.9 * sc * crouch + 6.8 * sc * pounce_arc
                      - 0.8 * sc * pin - 1.4 * sc * push_down + bounce * sc + 0.4 * sc * nip_bob
                      + 4.8 * sc * hop_bk - 2.4 * sc * bow_end)
                body_p = (11.0 * crouch - 16.0 * math.sin(math.pi * _clamp((t - 0.52) / 0.20, 0.0, 1.0))
                          + 10.0 * math.sin(math.pi * _clamp((t - 0.72) / 0.16, 0.0, 1.0))
                          + 8.0 * push_down - 6.0 * pin * (1.0 - push_down)
                          + 10.0 * hop_bk + 10.0 * bow_end)
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.4 * sc * wig, dy, 0.0], "rotation": [body_p, 5.0 * wig, 6.0 * wig + 4.0 * (pat_l - pat_r)]},
                    "chest": {"rotation": [9.0 * crouch - 8.0 * pounce_arc + 6.0 * push_down - 3.0 * pin + 7.0 * nip_bob + 8.0 * bow_end,
                                           -5.0 * wig + 8.0 * (pat_l - pat_r), -4.0 * wig]},
                    "waist": {"rotation": [-6.0 * crouch + 10.0 * pounce_arc + 5.0 * pin - 5.0 * bow_end, 18.0 * wig, 11.0 * wig]},
                    "hips": {"rotation": [-6.0 * crouch + 8.0 * pounce_arc + 5.0 * pin - 5.0 * bow_end, 22.0 * wig, 12.0 * wig]},
                    "neck": {"rotation": [12.0 * crouch - 4.0 * pounce_arc + 14.0 * pin + 12.0 * nip_bob + 10.0 * bow_end, -5.0 * wig, -6.0 * nip_bob]},
                    "head": {"rotation": [-20.0 * crouch + 4.0 * pounce_arc + 16.0 * pin + 14.0 * nip_bob - 10.0 * hop_bk - 14.0 * bow_end,
                                          -4.0 * wig + 10.0 * (pat_l - pat_r), 8.0 * nip_bob]},
                    "jaw": {"rotation": [22.0 * pounce_arc + 18.0 * pin + 12.0 * nip_bob + 18.0 * hop_bk + 12.0 * bow_end, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * max(pin, bow_end), 0.0, 0.0]},
                    "tongue_tip": {"rotation": [10.0 * max(pin, bow_end), 0.0, 0.0]},
                    "ear_left": {"rotation": [12.0 * crouch - 8.0 * pounce_arc - 14.0 * hop_bk + 8.0 * bow_end, 12.0 * crouch, 8.0 * crouch - 12.0 * hop_bk]},
                    "ear_right": {"rotation": [12.0 * crouch - 8.0 * pounce_arc - 14.0 * hop_bk + 8.0 * bow_end, -12.0 * crouch, -8.0 * crouch + 12.0 * hop_bk]},
                }
                blink_a = pulse(t, 1.95, 0.06, 0.04, 0.08) + pulse(t, 3.15, 0.06, 0.04, 0.08)
                rig.set_eyes(p, blink=0.85 * min(1.0, blink_a), wide=0.92 * max(crouch, pounce_arc, hop_bk, bow_end),
                             pupil_scale=1.38, brow_y=0.22 * max(crouch, hop_bk))
                targs = rest_targets(x_pad=0.0)
                air = max(pounce_arc, hop_bk)
                for tag, loc, pat in (("fl", loc_fl, pat_l), ("fr", loc_fr, pat_r)):
                    w = rig.fore[tag]["wr"]
                    s_sign = rig.fore[tag]["side"]
                    base_p = [w[0] + s_sign * 1.1 * air * sc, w[1] + 5.6 * sc * air, w[2] - 4.0 * sc * pounce_arc + 1.4 * sc * hop_bk]
                    x_lo, x_hi = (w[0] - 2.4, w[0] + 3.8) if s_sign > 0 else (w[0] - 3.8, w[0] + 2.4)
                    pin_p = [_clamp(loc[0], x_lo, x_hi),
                             _clamp(loc[1] + 1.8 * pat, 2.8, 8.8),
                             _clamp(loc[2], w[2] - 7.4, w[2] + 1.5)]
                    targs[tag] = {
                        "pos": [base_p[k] * (1.0 - pin) + pin_p[k] * pin for k in range(3)],
                        "toe": 22.0 * air,
                        "paw_local": [26.0 + 14.0 * pat, 0.0, 0.0],
                        "paw_blend": pin,
                        "pole": [s_sign * 0.45, 0.05, 0.90],
                    }
                for tag in ("bl", "br"):
                    a = rig.hind[tag]["an"]
                    targs[tag] = {
                        "pos": [a[0], a[1] + 4.8 * sc * air, a[2] + 3.2 * sc * pounce_arc - 1.4 * sc * hop_bk],
                        "toe": 24.0 * air,
                        "hock": _clamp(rig.hind[tag]["rest_hock"] + 20.0 * crouch + 12.0 * pin + 16.0 * bow_end, 12.0, 56.0),
                    }
                rig.solve_legs(p, targs)
                rig.set_claws(p, fl=0.0, fr=0.0, bl=0.0, br=0.0)
                return p, 54.0 * crouch + 48.0 * pin + 38.0 * hop_bk + 48.0 * bow_end, 32.0 * wig + 20.0 * (pat_l - pat_r), -4.0 * pounce_arc, [0.0, 0.0, 0.0]

            duet_pounce_b = _bake_clip(rig, L1, N1, frame_pounce_b, loop=False, tail_lag=0.055, mane_lag=0.055)
            duet_pounce_b["timeline"] = {"0.0": stage_note(L1, pounce_path_b)}
            duet_pounce_a = _bake_clip(rig, L1, N1, frame_pounce_a, loop=False, tail_lag=0.055, mane_lag=0.055)
            duet_pounce_a["timeline"] = {"0.0": stage_note(L1, pounce_path_a)}

            # Shared curved-walk & natural spine-curving helpers for all Lion Cub duets (zero chess-piece movement!)
            def _make_step_walker(path_fn, steps_map, lift_h=2.6):
                def _rest(tag):
                    return list(rig.fore[tag]["wr"]) if tag in ("fl", "fr") else list(rig.hind[tag]["an"])
                def _foot_w(tag, tp):
                    bx, bz, byaw = path_fn(tp)
                    rp = _rest(tag)
                    return stage_to_world((bx, bz), byaw, [rp[0], 0.0, rp[2]], 1.0, DA)
                def step_at(tag, t, air_lift=0.0):
                    bx, bz, byaw = path_fn(t)
                    rp = _rest(tag)
                    w_cur = _foot_w(tag, 0.0)
                    lift = 0.0
                    for t0, t1, t_land in steps_map.get(tag, ()):
                        w_nxt = _foot_w(tag, t_land)
                        if t < t0:
                            break
                        if t <= t1:
                            u_sw = _clamp((t - t0) / max(1e-6, t1 - t0), 0.0, 1.0)
                            # Lift paw off grass BEFORE moving horizontally & set straight down -> real cat step + 0.00 px slide!
                            ue = ease(_clamp((u_sw - 0.18) / 0.64, 0.0, 1.0))
                            w_cur = [w_cur[k] * (1.0 - ue) + w_nxt[k] * ue for k in range(3)]
                            lift = math.sin(math.pi * u_sw)
                            break
                        w_cur = w_nxt
                    loc = world_to_stage((bx, bz), byaw, w_cur, 1.0, DA)
                    return [loc[0], rp[1] + lift_h * sc * lift + air_lift, loc[2]], lift
                return step_at

            def _turn_rate(path_fn, t, L_max, scale_dps=130.0):
                """Signed turning curvature (+ = turning RIGHT, - = turning LEFT) from path yaw rate."""
                t0 = _clamp(t - 0.04, 0.0, L_max)
                t1 = _clamp(t + 0.04, 0.0, L_max)
                if t1 - t0 < 1e-4:
                    return 0.0
                dyaw = path_fn(t1)[2] - path_fn(t0)[2]
                while dyaw > 180.0:
                    dyaw -= 360.0
                while dyaw < -180.0:
                    dyaw += 360.0
                return _clamp(-(dyaw / (t1 - t0)) / scale_dps, -1.0, 1.0)

            # --- DUET 2: cub_box_flip (3.50 s, 70 ticks — Option A: Oblivious Grass-Sniff Sneak-Boop & Cat-Bounce!) -
            # Clever genuine sneak-up: Cub B is ALREADY standing angled away (146 deg) peacefully sniffing a patch
            # of savanna grass (ZERO setup turn-around & ZERO fake walk-back at the end!).
            # Beat 1 (0.00..0.78): Cub B sniffs the grass oblivious; Cub A immediately creeps in on flat stalking paws!
            # Beat 2 (0.78..1.08): Cub A flicks a cheeky velvet paw BOOP onto Cub B's shoulder (sneak_boop)!
            # Beat 3 (0.94..1.42): STARTLED HALLOWEEN-CAT BOING! B explodes straight up in mid-air with arched spine,
            #                      spinning to face A (146 -> 174 deg), landing in a puffed defensive crouch!
            # Beat 4 (1.66..3.50): Playful counter-swat -> A dodges into a giggly butt-wiggle play-bow -> both cubs
            #                      finish cleanly in idle facing each other!
            L2, N2 = 3.50, 70

            def box_path_a(t):
                # Immediate flat stalk-walk in (0.06..0.76), recoil hop (1.16..1.52), dodge hop (2.12..2.46) -> ends facing B!
                if t <= 0.76:
                    u = ease(_clamp((t - 0.06) / 0.70, 0.0, 1.0))
                    uy = ease(_clamp((t - 0.12) / 0.60, 0.0, 1.0))
                    return (-2.8 * u, 18.0 + (9.8 - 18.0) * u, 10.0 * uy)
                if t <= 1.16:
                    return (-2.8, 9.8, 10.0)
                if t <= 1.52:
                    u = ease(_clamp((t - 1.16) / 0.36, 0.0, 1.0))
                    return (-2.8 + (-3.2 - (-2.8)) * u, 9.8 + (14.4 - 9.8) * u, 10.0 + (4.0 - 10.0) * u)
                if t <= 2.12:
                    return (-3.2, 14.4, 4.0)
                if t <= 2.46:
                    u = ease(_clamp((t - 2.12) / 0.34, 0.0, 1.0))
                    return (-3.2 + (-2.4 - (-3.2)) * u, 14.4 + (16.4 - 14.4) * u, 4.0 * (1.0 - u))
                return (-2.4, 16.4, 0.0)

            def box_path_b(t):
                # Starts ALREADY positioned & sniffing grass at (3.2, -13.6, 146 deg), startled mid-air BOING spin
                # (0.96..1.38) to face A at (3.2, -15.6, 174 deg), counter-lunge hop (1.68..2.02) -> ends facing A!
                if t <= 0.96:
                    return (3.2, -13.6, 146.0)
                if t <= 1.38:
                    u = ease(_clamp((t - 0.96) / 0.42, 0.0, 1.0))
                    return (3.2, -13.6 + (-15.6 - (-13.6)) * u, 146.0 + (174.0 - 146.0) * u)
                if t <= 1.68:
                    return (3.2, -15.6, 174.0)
                if t <= 2.02:
                    u = ease(_clamp((t - 1.68) / 0.34, 0.0, 1.0))
                    return (3.2 + (2.6 - 3.2) * u, -15.6 + (-13.2 - (-15.6)) * u, 174.0 + (172.0 - 174.0) * u)
                return (2.6, -13.2, 172.0)

            _BOX_A_STEPS = {
                "bl": [(0.06, 0.22, 0.30), (0.36, 0.52, 0.60), (0.58, 0.72, 0.76), (1.16, 1.52, 1.52), (2.12, 2.46, 2.46)],
                "fl": [(0.14, 0.30, 0.38), (0.44, 0.60, 0.68), (0.62, 0.76, 0.76), (1.16, 1.52, 1.52), (2.12, 2.46, 2.46)],
                "br": [(0.22, 0.38, 0.46), (0.50, 0.66, 0.74), (1.16, 1.52, 1.52), (2.12, 2.46, 2.46)],
                "fr": [(0.30, 0.46, 0.54), (0.56, 0.72, 0.76), (1.16, 1.52, 1.52), (2.12, 2.46, 2.46)],
            }
            _BOX_B_STEPS = {
                "bl": [(0.96, 1.38, 1.38), (1.68, 2.02, 2.02)],
                "fl": [(0.96, 1.38, 1.38), (1.68, 2.02, 2.02)],
                "br": [(0.96, 1.38, 1.38), (1.68, 2.02, 2.02)],
                "fr": [(0.96, 1.38, 1.38), (1.68, 2.02, 2.02)],
            }
            _box_a_step = _make_step_walker(box_path_a, _BOX_A_STEPS, lift_h=2.4)
            _box_b_step = _make_step_walker(box_path_b, _BOX_B_STEPS, lift_h=2.4)

            def torso_box_b(t):
                # Already positioned & immediately dips nose to sniff savanna grass (0.00..0.94)!
                sniff = _kscal(t, ((0.0, 0.0), (0.14, 1.0), (0.82, 1.0), (0.94, 0.0), (L2, 0.0)))
                boing = math.sin(math.pi * _clamp((t - 0.94) / 0.46, 0.0, 1.0)) if 0.94 <= t <= 1.40 else 0.0
                land_crouch = pulse(t, 1.38, 0.08, 0.10, 0.14)
                hop_lunge = math.sin(math.pi * _clamp((t - 1.66) / 0.38, 0.0, 1.0)) if 1.66 <= t <= 2.04 else 0.0
                swat = _kscal(t, ((0.0, 0.0), (1.94, 0.0), (2.06, 1.0), (2.24, 1.0), (2.42, 0.0), (L2, 0.0)))
                sniff_bob = sniff * math.sin(2.0 * math.pi * (t - 0.14) * 3.8)
                swat_pat = swat * max(0.0, math.sin(2.0 * math.pi * (t - 2.06) * 3.2))

                dy = (-0.18 * sc - 1.6 * sc * sniff + 8.6 * sc * boing - 2.4 * sc * land_crouch
                      + 4.8 * sc * hop_lunge - 0.7 * sc * swat)
                body_p = (9.0 * sniff - 6.0 * boing + 8.0 * land_crouch - 10.0 * hop_lunge - 5.0 * swat)
                body_r = 6.0 * boing * math.sin(math.pi * _clamp((t - 0.94) / 0.46, 0.0, 1.0))
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.0, dy, 0.0], "rotation": [body_p, 8.0 * swat_pat, body_r]},
                    "chest": {"rotation": [8.0 * sniff + 15.0 * boing + 6.0 * land_crouch - 4.0 * swat, 10.0 * swat_pat, 0.0]},
                    "waist": {"rotation": [-5.0 * sniff - 22.0 * boing - 6.0 * land_crouch + 4.0 * swat, 0.0, 0.0]},
                    "hips": {"rotation": [-5.0 * sniff - 16.0 * boing - 5.0 * land_crouch + 4.0 * swat, 0.0, 0.0]},
                    "neck": {"rotation": [16.0 * sniff + 4.0 * sniff_bob - 10.0 * boing + 10.0 * land_crouch + 10.0 * swat,
                                          14.0 * sniff, 8.0 * sniff]},
                    "head": {"rotation": [12.0 * sniff + 6.0 * sniff_bob - 8.0 * boing - 14.0 * land_crouch + 10.0 * swat,
                                          16.0 * sniff + 8.0 * swat_pat, 10.0 * sniff]},
                    "jaw": {"rotation": [26.0 * boing + 16.0 * hop_lunge + 16.0 * swat, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * max(boing, swat), 0.0, 0.0]},
                    "tongue_tip": {"rotation": [10.0 * max(boing, swat), 0.0, 0.0]},
                    "ear_left": {"rotation": [6.0 * sniff - 26.0 * boing + 10.0 * land_crouch + 6.0 * swat, -14.0 * boing, -24.0 * boing]},
                    "ear_right": {"rotation": [6.0 * sniff - 26.0 * boing + 10.0 * land_crouch + 6.0 * swat, 14.0 * boing, 24.0 * boing]},
                }
                st = (sniff, boing, land_crouch, hop_lunge, swat, swat_pat)
                return p, st

            def torso_box_a(t):
                stalk = _kscal(t, ((0.0, 0.0), (0.08, 1.0), (0.72, 1.0), (0.82, 0.0), (L2, 0.0)))
                boop = _kscal(t, ((0.0, 0.0), (0.74, 0.0), (0.86, 1.0), (1.08, 1.0), (1.18, 0.0), (L2, 0.0)))
                hop_rec = math.sin(math.pi * _clamp((t - 1.14) / 0.40, 0.0, 1.0)) if 1.14 <= t <= 1.54 else 0.0
                hop_dg = math.sin(math.pi * _clamp((t - 2.10) / 0.38, 0.0, 1.0)) if 2.10 <= t <= 2.48 else 0.0
                play_bow = _kscal(t, ((0.0, 0.0), (2.40, 0.0), (2.52, 1.0), (3.00, 1.0), (3.24, 0.0), (L2, 0.0)))
                wig = play_bow * math.sin(2.0 * math.pi * (t - 2.50) * 5.2)
                s_bob = stalk * 0.24 * math.sin(6.0 * math.pi * (t - 0.06) / 0.70)
                tr_hd = _turn_rate(box_path_a, t + 0.10, L2)
                tr_ch = _turn_rate(box_path_a, t + 0.03, L2)
                tr_hp = _turn_rate(box_path_a, t - 0.05, L2)

                dy = (-0.18 * sc - 2.2 * sc * stalk + s_bob * sc - 0.8 * sc * boop + 4.4 * sc * hop_rec
                      + 4.6 * sc * hop_dg - 3.0 * sc * play_bow)
                body_p = (7.0 * stalk - 5.0 * boop - 8.0 * hop_rec - 8.0 * hop_dg + 13.0 * play_bow)
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.35 * sc * wig, dy, 0.0], "rotation": [body_p, 6.0 * wig, -4.0 * tr_ch + 6.0 * wig]},
                    "chest": {"rotation": [7.0 * stalk - 4.0 * boop + 9.0 * play_bow, 12.0 * tr_ch + 10.0 * boop, 0.0]},
                    "waist": {"rotation": [-5.0 * stalk + 4.0 * boop - 10.0 * play_bow, 10.0 * tr_hp + 18.0 * wig, 10.0 * wig]},
                    "hips": {"rotation": [-5.0 * stalk + 4.0 * boop - 9.0 * play_bow, 8.0 * tr_hp + 22.0 * wig, 11.0 * wig]},
                    "neck": {"rotation": [11.0 * stalk + 10.0 * boop + 12.0 * play_bow, 14.0 * tr_hd, 5.0 * tr_hd]},
                    "head": {"rotation": [-18.0 * stalk + 10.0 * boop - 20.0 * play_bow, 18.0 * tr_hd + 8.0 * boop, 6.0 * tr_hd]},
                    "jaw": {"rotation": [14.0 * boop + 18.0 * hop_rec + 18.0 * play_bow, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * max(boop, play_bow), 0.0, 0.0]},
                    "tongue_tip": {"rotation": [10.0 * max(boop, play_bow), 0.0, 0.0]},
                    "ear_left": {"rotation": [12.0 * stalk - 10.0 * hop_dg + 10.0 * play_bow, 10.0 * stalk, 8.0 * stalk]},
                    "ear_right": {"rotation": [12.0 * stalk - 10.0 * hop_dg + 10.0 * play_bow, -10.0 * stalk, -8.0 * stalk]},
                }
                st = (stalk, boop, hop_rec, hop_dg, play_bow, wig, tr_hp)
                return p, st

            def frame_box_a(i, t):
                p, st = torso_box_a(t)
                stalk, boop, hop_rec, hop_dg, play_bow, wig, tr_hp = st
                pb, _ = torso_box_b(t)
                mb, ob = rig.fk_world(pb, ("root", "body", "chest", "waist", "hips", "neck", "head"))
                xb, zb, yb = box_path_b(t)
                xa, za, ya = box_path_a(t)
                b_sh = rig.world_pt(mb, ob, "chest", [2.6, 11.2, -6.2])
                loc_fl = world_to_stage((xa, za), ya, surface_target(stage_to_world((xb, zb), yb, b_sh, 1.0, DA), (0.0, 1.0, 0.0), 2.0), 1.0, DA)

                blink_a = pulse(t, 1.65, 0.06, 0.04, 0.08) + pulse(t, 3.15, 0.06, 0.04, 0.08)
                rig.set_eyes(p, blink=0.85 * min(1.0, blink_a), wide=0.95 * max(stalk, boop, hop_rec, play_bow),
                             pupil_scale=1.42, brow_y=0.22 * max(stalk, hop_rec))
                air = max(hop_rec, hop_dg)
                targs = {}
                for tag in ("fl", "fr", "bl", "br"):
                    pos_s, lift = _box_a_step(tag, t, air_lift=4.0 * sc * air)
                    targs[tag] = {"pos": pos_s, "toe": 22.0 * max(lift, air)}
                    if tag in ("bl", "br"):
                        targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 16.0 * stalk + 18.0 * play_bow + 12.0 * lift, 12.0, 56.0)
                w_fl = rig.fore["fl"]["wr"]
                boop_fl = [_clamp(loc_fl[0], w_fl[0] - 2.4, w_fl[0] + 4.0),
                           _clamp(loc_fl[1], 3.2, 9.2),
                           _clamp(loc_fl[2], w_fl[2] - 7.6, w_fl[2] + 1.5)]
                targs["fl"]["pos"] = [targs["fl"]["pos"][k] * (1.0 - boop) + boop_fl[k] * boop for k in range(3)]
                targs["fl"]["paw_local"] = [28.0, 0.0, 0.0]
                targs["fl"]["paw_blend"] = boop
                targs["fl"]["pole"] = [0.45, 0.05, 0.90]
                rig.solve_legs(p, targs)
                rig.set_claws(p, fl=0.0, fr=0.0, bl=0.0, br=0.0)
                return p, 12.0 * stalk + 46.0 * boop + 54.0 * play_bow + 36.0 * air, 28.0 * wig + 18.0 * stalk * math.sin(2.0 * math.pi * t * 3.5) + 14.0 * tr_hp, 0.0, [0.0, 0.0, 0.0]

            def frame_box_b(i, t):
                p, st = torso_box_b(t)
                sniff, boing, land_crouch, hop_lunge, swat, swat_pat = st
                pa, _ = torso_box_a(t)
                ma, oa = rig.fk_world(pa, ("root", "body", "chest", "waist", "hips", "neck", "head"))
                xa, za, ya = box_path_a(t)
                xb, zb, yb = box_path_b(t)
                a_sh = rig.world_pt(ma, oa, "chest", [2.8, 11.8, -4.6])
                loc_fl = world_to_stage((xb, zb), yb, surface_target(stage_to_world((xa, za), ya, a_sh, 1.0, DA), (0.0, 1.0, 0.0), 3.6), 1.0, DA)

                blink_b = pulse(t, 0.45, 0.08, 0.05, 0.08) + pulse(t, 2.95, 0.06, 0.04, 0.08)
                rig.set_eyes(p, blink=0.85 * min(1.0, blink_b), wide=1.0 * boing + 0.88 * max(land_crouch, hop_lunge, swat),
                             pupil_scale=1.42, brow_y=0.28 * boing + 0.18 * max(land_crouch, swat), look_y=-0.16 * sniff)
                air = max(boing, hop_lunge)
                targs = {}
                for tag in ("fl", "fr", "bl", "br"):
                    s_sign = rig.fore[tag]["side"] if tag in ("fl", "fr") else rig.hind[tag]["side"]
                    pos_s, lift = _box_b_step(tag, t, air_lift=6.2 * sc * boing + 4.4 * sc * hop_lunge)
                    pos_s = [pos_s[0] + s_sign * 1.4 * sc * boing, pos_s[1], pos_s[2] + (1.4 if tag in ("bl", "br") else -1.2) * sc * boing]
                    targs[tag] = {"pos": pos_s, "toe": 26.0 * max(lift, air)}
                    if tag in ("bl", "br"):
                        targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 18.0 * land_crouch + 14.0 * lift - 10.0 * boing, 10.0, 56.0)
                w_fl = rig.fore["fl"]["wr"]
                swat_fl = [_clamp(loc_fl[0], w_fl[0] - 2.4, w_fl[0] + 4.0),
                           _clamp(loc_fl[1] + 1.6 * swat_pat, 3.2, 9.2),
                           _clamp(loc_fl[2], w_fl[2] - 7.6, w_fl[2] + 1.5)]
                targs["fl"]["pos"] = [targs["fl"]["pos"][k] * (1.0 - swat) + swat_fl[k] * swat for k in range(3)]
                targs["fl"]["paw_local"] = [26.0 + 10.0 * swat_pat, 0.0, 0.0]
                targs["fl"]["paw_blend"] = swat
                targs["fl"]["pole"] = [0.45, 0.05, 0.90]
                rig.solve_legs(p, targs)
                rig.set_claws(p, fl=0.0, fr=0.0, bl=0.0, br=0.0)
                return p, 24.0 * sniff + 68.0 * boing + 48.0 * swat + 32.0 * land_crouch, 14.0 * sniff * math.sin(2.0 * math.pi * t * 1.6) + 20.0 * swat_pat, -8.0 * boing, [0.0, 0.0, 0.0]

            duet_box_b = _bake_clip(rig, L2, N2, frame_box_b, loop=False, tail_lag=0.055, mane_lag=0.055)
            duet_box_b["timeline"] = {"0.0": stage_note(L2, box_path_b)}
            duet_box_a = _bake_clip(rig, L2, N2, frame_box_a, loop=False, tail_lag=0.055, mane_lag=0.055)
            duet_box_a["timeline"] = {"0.0": stage_note(L2, box_path_a)}

            # --- DUET 3: cub_tail_stalk (3.50 s, 70 ticks — Option D: Oblivious Horizon-Scan & Tail-Tuft Swat!) -----
            # Clever genuine sneak-up: Cub B is ALREADY facing straight away (0 deg) scanning the savanna horizon
            # while its lifted black tail tuft lazily flicks side-to-side — ZERO fake 180-deg setup stroll & ZERO
            # awkward walk-back at the end!
            # Beat 1 (0.00..0.90): Cub B scans the horizon oblivious, flicking its black tail tuft; Cub A stalks in & wiggles!
            # Beat 2 (0.80..1.04): Cub A dab-steps & SWATS B's waving tail_4/tail_5 tuft!
            # Beat 3 (0.98..2.06): Shocked tail-snap + head-whip + snappy 172-deg curved left trot-pivot (0 -> 172 deg)
            #                      on lift-before-swing world-locked paws!
            # Beat 4 (2.06..3.50): Cheeky payback shoulder boop -> A's startled play-bow -> both finish cleanly facing each other!
            L3, N3 = 3.50, 70

            def tail_path_b(t):
                # Starts ALREADY facing straight away at (0.0, -13.6, 0.0 deg) oblivious!
                # Snappy 172-deg curved left trot-pivot (1.12..2.06) to (3.2, -14.4, 172 deg) -> ends facing Cub A!
                if t <= 1.12:
                    return (0.0, -13.6, 0.0)
                if t <= 2.06:
                    u = ease(_clamp((t - 1.12) / 0.94, 0.0, 1.0))
                    uy = ease(_clamp((t - 1.14) / 0.90, 0.0, 1.0))
                    x = 3.2 * u - 2.6 * math.sin(math.pi * u)
                    z = -13.6 + (-14.4 - (-13.6)) * u - 1.2 * math.sin(math.pi * u)
                    return (x, z, 172.0 * uy)
                return (3.2, -14.4, 172.0)

            def tail_path_a(t):
                # Starts slightly back & right at (2.2, 19.8, -6 deg) clear of B's idle tail tip at t=0,
                # stalk-walks in (0.14..0.68), dab-step onto tuft (0.76..1.00), innocent hop back & left (1.20..1.60),
                # dodge play-bow hop (2.20..2.48) -> ends cleanly facing Cub B!
                if t <= 0.14:
                    return (2.2, 19.8, -6.0)
                if t <= 0.68:
                    u = ease(_clamp((t - 0.14) / 0.54, 0.0, 1.0))
                    uy = ease(_clamp((t - 0.16) / 0.48, 0.0, 1.0))
                    return (2.2 + (2.8 - 2.2) * u, 19.8 + (17.2 - 19.8) * u, -6.0 + (-8.0 - (-6.0)) * uy)
                if t <= 0.76:
                    return (2.8, 17.2, -8.0)
                if t <= 1.00:
                    u = ease(_clamp((t - 0.76) / 0.24, 0.0, 1.0))
                    return (2.8 + (2.4 - 2.8) * u, 17.2 + (15.8 - 17.2) * u, -8.0 + (-10.0 - (-8.0)) * u)
                if t <= 1.20:
                    return (2.4, 15.8, -10.0)
                if t <= 1.60:
                    u = ease(_clamp((t - 1.20) / 0.40, 0.0, 1.0))
                    return (2.4 + (-3.4 - 2.4) * u, 15.8, -10.0 + (6.0 - (-10.0)) * u)
                if t <= 2.20:
                    return (-3.4, 15.8, 6.0)
                if t <= 2.48:
                    u = ease(_clamp((t - 2.20) / 0.28, 0.0, 1.0))
                    return (-3.4 + (-2.4 - (-3.4)) * u, 15.8 + (16.8 - 15.8) * u, 6.0 * (1.0 - u))
                return (-2.4, 16.8, 0.0)

            _TAIL_B_STEPS = {
                "bl": [(1.12, 1.24, 1.30), (1.30, 1.44, 1.50), (1.50, 1.64, 1.70), (1.70, 1.84, 1.90), (1.88, 2.02, 2.06)],
                "fl": [(1.16, 1.28, 1.34), (1.34, 1.48, 1.54), (1.54, 1.68, 1.74), (1.74, 1.88, 1.94), (1.92, 2.04, 2.06)],
                "br": [(1.20, 1.32, 1.38), (1.38, 1.52, 1.58), (1.58, 1.72, 1.78), (1.78, 1.92, 1.98), (1.94, 2.06, 2.06)],
                "fr": [(1.24, 1.36, 1.42), (1.42, 1.56, 1.62), (1.62, 1.76, 1.82), (1.82, 1.96, 2.02), (1.96, 2.06, 2.06)],
            }
            _TAIL_A_STEPS = {
                "bl": [(0.14, 0.30, 0.40), (0.42, 0.60, 0.68), (0.76, 1.00, 1.00), (1.20, 1.60, 1.60), (2.20, 2.48, 2.48)],
                "fl": [(0.20, 0.36, 0.46), (0.46, 0.64, 0.68), (0.76, 1.00, 1.00), (1.20, 1.60, 1.60), (2.20, 2.48, 2.48)],
                "br": [(0.28, 0.44, 0.54), (0.52, 0.68, 0.68), (0.76, 1.00, 1.00), (1.20, 1.60, 1.60), (2.20, 2.48, 2.48)],
                "fr": [(0.34, 0.50, 0.60), (0.54, 0.68, 0.68), (0.76, 1.00, 1.00), (1.20, 1.60, 1.60), (2.20, 2.48, 2.48)],
            }
            _tail_b_step = _make_step_walker(tail_path_b, _TAIL_B_STEPS, lift_h=3.2)
            _tail_a_step = _make_step_walker(tail_path_a, _TAIL_A_STEPS, lift_h=2.8)

            def torso_tail_b(t):
                # Already facing straight away (0 deg) scanning the horizon oblivious & flicking its black tail tuft!
                tempt = _kscal(t, ((0.0, 0.0), (0.14, 1.0), (0.92, 1.0), (1.02, 0.0), (L3, 0.0)))
                scan = tempt * math.sin(2.0 * math.pi * (t - 0.14) * 1.15)
                shock = pulse(t, 0.96, 0.08, 0.14, 0.14)
                pivot = pulse(t, 1.10, 0.10, 0.74, 0.14)
                boop = _kscal(t, ((0.0, 0.0), (2.02, 0.0), (2.14, 1.0), (2.28, 1.0), (2.44, 0.0), (L3, 0.0)))
                pat = boop * max(0.0, math.sin(2.0 * math.pi * (t - 2.14) * 3.0))
                w_bob = pivot * 0.34 * math.sin(10.0 * math.pi * (t - 1.12) / 0.94)

                tr_hd = _turn_rate(tail_path_b, t + 0.10, L3)
                tr_ch = _turn_rate(tail_path_b, t + 0.03, L3)
                tr_hp = _turn_rate(tail_path_b, t - 0.05, L3)

                dy = (-0.18 * sc - 0.65 * sc * pivot + w_bob * sc - 0.4 * sc * tempt + 2.0 * sc * shock - 0.7 * sc * boop)
                body_p = (3.0 * tempt - 8.0 * shock - 6.0 * boop)
                body_r = -6.5 * tr_ch
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.0, dy, 0.0], "rotation": [body_p, 8.0 * pat, body_r]},
                    "chest": {"rotation": [3.0 * tempt - 5.0 * boop, 16.0 * tr_ch + 6.0 * scan - 14.0 * shock + 10.0 * pat, 0.0]},
                    "waist": {"rotation": [-3.0 * tempt + 5.0 * boop, 14.0 * tr_hp - 10.0 * shock, 0.0]},
                    "hips": {"rotation": [-3.0 * tempt + 5.0 * boop, 10.0 * tr_hp, 0.0]},
                    "neck": {"rotation": [-5.0 * tempt - 6.0 * shock + 10.0 * boop,
                                          20.0 * tr_hd + 14.0 * scan - 24.0 * shock, 6.0 * tr_hd + 5.0 * scan - 8.0 * shock]},
                    "head": {"rotation": [-6.0 * tempt - 8.0 * shock + 10.0 * boop,
                                          24.0 * tr_hd + 18.0 * scan - 28.0 * shock + 8.0 * pat, 8.0 * tr_hd + 6.0 * scan - 10.0 * shock]},
                    "jaw": {"rotation": [22.0 * shock + 16.0 * pivot + 16.0 * boop, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * max(shock, boop), 0.0, 0.0]},
                    "tongue_tip": {"rotation": [10.0 * max(shock, boop), 0.0, 0.0]},
                    "ear_left": {"rotation": [10.0 * tempt - 20.0 * shock + 8.0 * boop, 8.0 * tempt - 10.0 * shock, -16.0 * shock]},
                    "ear_right": {"rotation": [10.0 * tempt - 20.0 * shock + 8.0 * boop, -8.0 * tempt + 10.0 * shock, 16.0 * shock]},
                }
                t_wave = tempt * math.sin(2.0 * math.pi * (t - 0.14) * 1.9)
                tail_lift = 24.0 * tempt + 72.0 * shock + 56.0 * pivot + 48.0 * boop
                tail_sway = 14.0 * t_wave + 22.0 * tr_hp + 16.0 * pat
                st = (tempt, scan, shock, pivot, boop, pat, tail_lift, tail_sway)
                return p, st

            def torso_tail_a(t):
                stalk = _kscal(t, ((0.0, 0.0), (0.04, 0.0), (0.24, 1.0), (0.72, 1.0), (0.84, 0.0), (L3, 0.0)))
                wig_env = pulse(t, 0.44, 0.08, 0.22, 0.08)
                wig = wig_env * math.sin(2.0 * math.pi * (t - 0.44) * 5.8)
                dab_hop = math.sin(math.pi * _clamp((t - 0.76) / 0.24, 0.0, 1.0)) if 0.76 <= t <= 1.00 else 0.0
                dab = _kscal(t, ((0.0, 0.0), (0.82, 0.0), (0.92, 1.0), (1.08, 1.0), (1.18, 0.0), (L3, 0.0)))
                hop_inn = math.sin(math.pi * _clamp((t - 1.20) / 0.40, 0.0, 1.0)) if 1.20 <= t <= 1.60 else 0.0
                hop_dg = math.sin(math.pi * _clamp((t - 2.20) / 0.28, 0.0, 1.0)) if 2.20 <= t <= 2.48 else 0.0
                play_bow = _kscal(t, ((0.0, 0.0), (2.42, 0.0), (2.54, 1.0), (2.98, 1.0), (3.22, 0.0), (L3, 0.0)))
                bow_wig = play_bow * math.sin(2.0 * math.pi * (t - 2.52) * 5.0)
                tr_hd = _turn_rate(tail_path_a, t + 0.10, L3)
                tr_ch = _turn_rate(tail_path_a, t + 0.03, L3)
                tr_hp = _turn_rate(tail_path_a, t - 0.05, L3)

                dy = (-0.18 * sc - 2.0 * sc * stalk + 2.8 * sc * dab_hop - 0.8 * sc * dab
                      + 4.4 * sc * hop_inn + 3.6 * sc * hop_dg - 2.7 * sc * play_bow)
                body_p = (8.0 * stalk - 6.0 * dab_hop - 4.0 * dab - 8.0 * hop_inn - 7.0 * hop_dg + 14.0 * play_bow)
                p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.35 * sc * (wig + bow_wig), dy, 0.0],
                             "rotation": [body_p, 6.0 * (wig + bow_wig), -4.0 * tr_ch + 6.0 * (wig + bow_wig)]},
                    "chest": {"rotation": [8.0 * stalk - 4.0 * dab + 10.0 * play_bow, 12.0 * tr_ch + 10.0 * dab, 0.0]},
                    "waist": {"rotation": [-5.0 * stalk + 4.0 * dab - 11.0 * play_bow, 10.0 * tr_hp + 18.0 * (wig + bow_wig), 10.0 * (wig + bow_wig)]},
                    "hips": {"rotation": [-5.0 * stalk + 4.0 * dab - 10.0 * play_bow, 8.0 * tr_hp + 22.0 * (wig + bow_wig), 11.0 * (wig + bow_wig)]},
                    "neck": {"rotation": [12.0 * stalk + 12.0 * dab + 12.0 * play_bow, 14.0 * tr_hd, 5.0 * tr_hd]},
                    "head": {"rotation": [-18.0 * stalk + 12.0 * dab - 22.0 * play_bow, 18.0 * tr_hd + 8.0 * dab, 6.0 * tr_hd]},
                    "jaw": {"rotation": [16.0 * dab + 14.0 * hop_inn + 18.0 * play_bow, 0.0, 0.0]},
                    "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [5.0 * max(dab, play_bow), 0.0, 0.0]},
                    "tongue_tip": {"rotation": [10.0 * max(dab, play_bow), 0.0, 0.0]},
                    "ear_left": {"rotation": [12.0 * stalk - 10.0 * hop_inn + 10.0 * play_bow, 10.0 * stalk, 8.0 * stalk]},
                    "ear_right": {"rotation": [12.0 * stalk - 10.0 * hop_inn + 10.0 * play_bow, -10.0 * stalk, -8.0 * stalk]},
                }
                st = (stalk, wig, dab_hop, dab, hop_inn, hop_dg, play_bow, bow_wig, tr_hp)
                return p, st

            def frame_tail_b(i, t):
                p, st = torso_tail_b(t)
                tempt, scan, shock, pivot, boop, pat, tail_lift, tail_sway = st
                pa, _ = torso_tail_a(t)
                ma, oa = rig.fk_world(pa, ("root", "body", "chest", "waist", "hips", "neck", "head"))
                xa, za, ya = tail_path_a(t)
                xb, zb, yb = tail_path_b(t)
                a_sh = rig.world_pt(ma, oa, "chest", [2.8, 11.8, -4.6])
                loc_fl = world_to_stage((xb, zb), yb, surface_target(stage_to_world((xa, za), ya, a_sh, 1.0, DA), (0.0, 1.0, 0.0), 3.6), 1.0, DA)

                blink_b = pulse(t, 0.42, 0.06, 0.04, 0.08) + pulse(t, 2.88, 0.06, 0.04, 0.08)
                rig.set_eyes(p, blink=0.85 * min(1.0, blink_b), wide=1.0 * shock + 0.88 * max(pivot, boop),
                             pupil_scale=1.40, brow_y=0.26 * shock + 0.18 * max(pivot, boop),
                             look_x=0.22 * scan - 0.35 * shock)
                targs = {}
                for tag in ("fl", "fr", "bl", "br"):
                    pos_s, lift = _tail_b_step(tag, t, air_lift=1.6 * sc * shock)
                    targs[tag] = {"pos": pos_s, "toe": 22.0 * max(lift, shock)}
                    if tag in ("bl", "br"):
                        targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 12.0 * lift + 10.0 * pivot, 12.0, 56.0)
                w_fl = rig.fore["fl"]["wr"]
                boop_fl = [_clamp(loc_fl[0], w_fl[0] - 2.4, w_fl[0] + 4.0),
                           _clamp(loc_fl[1] + 1.6 * pat, 3.2, 9.2),
                           _clamp(loc_fl[2], w_fl[2] - 7.6, w_fl[2] + 1.5)]
                targs["fl"]["pos"] = [targs["fl"]["pos"][k] * (1.0 - boop) + boop_fl[k] * boop for k in range(3)]
                targs["fl"]["paw_local"] = [26.0 + 10.0 * pat, 0.0, 0.0]
                targs["fl"]["paw_blend"] = boop
                targs["fl"]["pole"] = [0.45, 0.05, 0.90]
                rig.solve_legs(p, targs)
                rig.set_claws(p, fl=0.0, fr=0.0, bl=0.0, br=0.0)
                return p, tail_lift, tail_sway, 0.0, [0.0, 0.0, 0.0]

            def frame_tail_a(i, t):
                p, st = torso_tail_a(t)
                stalk, wig, dab_hop, dab, hop_inn, hop_dg, play_bow, bow_wig, tr_hp = st
                pb, stb = torso_tail_b(t)
                t_lift, t_sway = stb[6], stb[7]
                for k_t in range(1, 5):
                    pb[f"tail_{k_t}"] = {"rotation": [t_lift * (0.28 if k_t == 1 else 0.16), t_sway * (0.22 + 0.08 * k_t), 0.0]}
                mb, ob = rig.fk_world(pb, ("root", "body", "waist", "hips", "tail_1", "tail_2", "tail_3", "tail_4"))
                xb, zb, yb = tail_path_b(t)
                xa, za, ya = tail_path_a(t)
                b_tuft = rig.world_pt(mb, ob, "tail_4", [0.0, 0.0, 2.0])
                loc_fl = world_to_stage((xa, za), ya, surface_target(stage_to_world((xb, zb), yb, b_tuft, 1.0, DA), (0.0, 1.0, 0.0), 1.6), 1.0, DA)

                blink_a = pulse(t, 1.75, 0.06, 0.04, 0.08) + pulse(t, 3.12, 0.06, 0.04, 0.08)
                rig.set_eyes(p, blink=0.85 * min(1.0, blink_a), wide=0.95 * max(stalk, dab, hop_inn, play_bow),
                             pupil_scale=1.44, brow_y=0.22 * max(stalk, dab, hop_inn))
                air = max(dab_hop, hop_inn, hop_dg)
                targs = {}
                for tag in ("fl", "fr", "bl", "br"):
                    pos_s, lift = _tail_a_step(tag, t, air_lift=2.6 * sc * dab_hop + 4.2 * sc * hop_inn + 3.4 * sc * hop_dg)
                    targs[tag] = {"pos": pos_s, "toe": 22.0 * max(lift, air)}
                    if tag in ("bl", "br"):
                        targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 16.0 * stalk + 18.0 * play_bow + 12.0 * lift, 12.0, 56.0)
                w_fl = rig.fore["fl"]["wr"]
                dab_fl = [_clamp(loc_fl[0], w_fl[0] - 2.6, w_fl[0] + 4.2),
                          _clamp(loc_fl[1], 4.4, 9.2),
                          _clamp(loc_fl[2], w_fl[2] - 8.2, w_fl[2] + 1.5)]
                targs["fl"]["pos"] = [targs["fl"]["pos"][k] * (1.0 - dab) + dab_fl[k] * dab for k in range(3)]
                targs["fl"]["paw_local"] = [16.0, 0.0, 0.0]
                targs["fl"]["paw_blend"] = dab
                targs["fl"]["pole"] = [0.45, 0.05, 0.90]
                rig.solve_legs(p, targs)
                rig.set_claws(p, fl=0.0, fr=0.0, bl=0.0, br=0.0)
                return p, 14.0 * stalk + 42.0 * dab + 54.0 * play_bow + 34.0 * max(hop_inn, hop_dg), 30.0 * (wig + bow_wig) + 14.0 * tr_hp, 0.0, [0.0, 0.0, 0.0]

            duet_tail_b = _bake_clip(rig, L3, N3, frame_tail_b, loop=False, tail_lag=0.055, mane_lag=0.055)
            duet_tail_b["timeline"] = {"0.0": stage_note(L3, tail_path_b)}
            duet_tail_a = _bake_clip(rig, L3, N3, frame_tail_a, loop=False, tail_lag=0.055, mane_lag=0.055)
            duet_tail_a["timeline"] = {"0.0": stage_note(L3, tail_path_a)}

            return {
                "duet_pounce_a": duet_pounce_a,
                "duet_pounce_b": duet_pounce_b,
                "duet_box_a": duet_box_a,
                "duet_box_b": duet_box_b,
                "duet_tail_a": duet_tail_a,
                "duet_tail_b": duet_tail_b,
            }

        clips.update(make_cub_duets())

    # 14b. CLAWS_OUT OVERLAY (2.00s loop) — Claws-only parallel GeckoLib controller layer (touches ONLY toe_* & claw_*!)
    def make_claws_out_overlay():
        L, N = 2.00, 20
        def frame(t):
            pulse_c = 0.94 + 0.06 * math.sin(2.0 * math.pi * t / L)
            p = {}
            rig.set_claws(p, fl=pulse_c, fr=pulse_c, bl=0.65 * pulse_c, br=0.65 * pulse_c, hook=0.35)
            return p
        made = clip(L, frame, N, loop=True)
        _unwrap(made)
        return made

    clips["claws_out"] = make_claws_out_overlay()

    # 15 & 16. BLOCKMOVES: step_up_1000 & step_down_1000
    # NOTE: BlockMoves (and clip_check.py) ADD "path root t dy dz" onto the root at playback, so root.position
    # inside the clip itself stays [0, 0, 0] while IK solves in world coordinates using (dy, dz)!
    def make_step_down():
        B = 16.0
        L = 1.50
        steps = 30
        front_z = rig.fore["fl"]["wr"][2]
        hind_z = rig.hind["bl"]["an"][2]
        ahead_px = round(abs(front_z) + 4.5 * sc, 2)
        face_z = -ahead_px
        travel = round((hind_z - (face_z - 5.5 * sc)), 2)

        fl_mid_z = face_z - 6.0 * sc
        fr_mid_z = face_z - 6.5 * sc
        bl_mid_z = face_z + 6.5 * sc
        br_mid_z = face_z + 7.0 * sc
        plans = {
            "fl": [
                (rig.fore["fl"]["wr"][0], rig.fore["fl"]["wr"][1], front_z, 0.0),
                (0.06, 0.42, (rig.fore["fl"]["wr"][0], rig.fore["fl"]["wr"][1] - B, fl_mid_z, 0.0)),
                (0.84, 1.18, (rig.fore["fl"]["wr"][0], rig.fore["fl"]["wr"][1] - B, front_z - travel, 0.0)),
            ],
            "fr": [
                (rig.fore["fr"]["wr"][0], rig.fore["fr"]["wr"][1], front_z, 0.0),
                (0.22, 0.58, (rig.fore["fr"]["wr"][0], rig.fore["fr"]["wr"][1] - B, fr_mid_z, 0.0)),
                (1.04, 1.40, (rig.fore["fr"]["wr"][0], rig.fore["fr"]["wr"][1] - B, front_z - travel, 0.0)),
            ],
            "bl": [
                (rig.hind["bl"]["an"][0], rig.hind["bl"]["an"][1], hind_z, 0.0),
                (0.24, 0.56, (rig.hind["bl"]["an"][0], rig.hind["bl"]["an"][1], bl_mid_z, 0.0)),
                (0.68, 1.08, (rig.hind["bl"]["an"][0], rig.hind["bl"]["an"][1] - B, hind_z - travel, 0.0)),
            ],
            "br": [
                (rig.hind["br"]["an"][0], rig.hind["br"]["an"][1], hind_z, 0.0),
                (0.42, 0.74, (rig.hind["br"]["an"][0], rig.hind["br"]["an"][1], br_mid_z, 0.0)),
                (0.88, 1.30, (rig.hind["br"]["an"][0], rig.hind["br"]["an"][1] - B, hind_z - travel, 0.0)),
            ],
        }
        path_rows = []

        def frame(i, t):
            u = t / L
            dz = -travel * ease(u)
            u_front = ease(_clamp((t - 0.14) / 0.50, 0.0, 1.0))
            u_back = ease(_clamp((t - 0.68) / 0.60, 0.0, 1.0))
            dy_f = -B * u_front
            dy_b = -B * u_back
            dy = 0.5 * (dy_f + dy_b)
            lip_lift = 1.6 * sc * math.sin(math.pi * _clamp((t - 0.24) / 0.64, 0.0, 1.0))
            pitch_deg = _clamp(-math.degrees(math.atan2(dy_f - dy_b, max(10.0, rig.trunk_len))), -24.0, 24.0)

            p = {
                "root": {"position": [0.0, dy + lip_lift, dz], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, -0.20 * sc, 0.0], "rotation": [pitch_deg, 0.0, 0.0]},
                "chest": {"rotation": [-pitch_deg * 0.16, 0.0, 0.0]},
                "waist": {"rotation": [pitch_deg * 0.20, 0.0, 0.0]},
                "hips": {"rotation": [-pitch_deg * 0.10, 0.0, 0.0]},
                "neck": {"rotation": [-pitch_deg * 0.45, 0.0, 0.0]},
                "head": {"rotation": [-pitch_deg * 0.45, 0.0, 0.0]},
                "jaw": {"rotation": [0.0, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
                "ear_left": {"rotation": [-5.0 * math.sin(math.pi * u), 0.0, 0.0]},
                "ear_right": {"rotation": [-5.0 * math.sin(math.pi * u), 0.0, 0.0]},
            }
            rig.set_eyes(p, look_y=-0.15 * math.sin(math.pi * u))
            targs = {}
            for tag in ("fl", "fr", "bl", "br"):
                pos_w, arc, toe = foot_at(t, plans[tag], lift=3.8 * sc, reach=(tag[0] == "f"))
                targs[tag] = {"pos": pos_w, "toe": toe}
                if tag[0] == "b":
                    targs[tag]["hock"] = _clamp(rig.hind[tag]["rest_hock"] + 12.0 * arc, 12.0, 48.0)
            rig.solve_legs(p, targs)
            p["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
            path_rows.append((t, dy + lip_lift, dz))
            # Lift tail proudly high over the upper ledge behind the lion as it steps down!
            return p, 118.0 * ease(_clamp((t - 0.50) / 0.60, 0.0, 1.0)) + 16.0, 5.0 * math.sin(2.0 * math.pi * u), 0.0, [-pitch_deg * 0.4, 0.0, 0.0]

        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.07, mane_lag=0.06)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {-B:.1f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    def make_cub_hop_down():
        """Playful spring-hop BlockMove for the small Lion Cub (a 1-block 16 px ledge is taller than its shoulder!)."""
        B = 16.0
        L = 0.90
        steps = 18  # exact 20 Hz ticks (0.05 s)
        ahead_px = round(abs(rig.fore["fl"]["wr"][2]) + 3.5, 2)
        face_z = -ahead_px
        ledge_h = -B
        hind_z = rig.hind["bl"]["an"][2]
        travel = round((hind_z - (face_z - 5.5)) + 8.0, 2)
        path_rows = []

        def frame(i, t):
            u = t / L
            # Coil (0..0.22), airborne hop clearing ledge cleanly (0.20..0.76), soft paw-cushion settle (0.74..0.90)
            coil = pulse(t, 0.0, 0.16, 0.04, 0.10)
            u_air = _clamp((t - 0.18) / 0.56, 0.0, 1.0)
            arc = math.sin(math.pi * u_air) if 0.18 <= t <= 0.74 else 0.0
            land = pulse(t, 0.72, 0.06, 0.02, 0.10)
            dz = -travel * ease(_clamp((t - 0.16) / 0.60, 0.0, 1.0))
            dy = -B * ease(_clamp((t - 0.34) / 0.44, 0.0, 1.0)) + 4.2 * arc
            body_p = (8.0 * coil + 14.0 * math.sin(math.pi * u_air) * (1.0 if 0.18 <= t <= 0.74 else 0.0) + 5.0 * land)
            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, -0.20 * sc - 1.8 * coil - 1.2 * land, 0.0], "rotation": [body_p, 0.0, 0.0]},
                "chest": {"rotation": [-body_p * 0.15, 0.0, 0.0]},
                "waist": {"rotation": [body_p * 0.25, 0.0, 0.0]},
                "hips": {"rotation": [-body_p * 0.15, 0.0, 0.0]},
                "neck": {"rotation": [-body_p * 0.45, 0.0, 0.0]},
                "head": {"rotation": [-body_p * 0.45, 0.0, 0.0]},
                "jaw": {"rotation": [0.0, 0.0, 0.0]},
                "tongue": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "tongue_tip": {"rotation": [0.0, 0.0, 0.0]},
                "ear_left": {"rotation": [-12.0 * arc, 0.0, 0.0]},
                "ear_right": {"rotation": [-12.0 * arc, 0.0, 0.0]},
            }
            rig.set_eyes(p, look_y=-0.18 * arc)
            # Local paw targets: planted on ground at coil & land, neatly tucked under body during the hop!
            targs = {}
            for tag in ("fl", "fr"):
                w = rig.fore[tag]["wr"]
                targs[tag] = {
                    "pos": [w[0], w[1] + 2.6 * arc, w[2] - 2.4 * arc],
                    "toe": 24.0 * arc,
                }
            for tag in ("bl", "br"):
                a = rig.hind[tag]["an"]
                targs[tag] = {
                    "pos": [a[0], a[1] + 2.8 * arc, a[2] + 2.2 * arc],
                    "toe": 26.0 * arc,
                    "hock": _clamp(rig.hind[tag]["rest_hock"] + 16.0 * coil + 10.0 * arc, 12.0, 52.0),
                }
            rig.solve_legs(p, targs)
            path_rows.append((t, dy, dz))
            return p, 36.0 * arc + 42.0, 8.0 * math.sin(2.0 * math.pi * u), 0.0, [0.0, 0.0, 0.0]

        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.06, mane_lag=0.06)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {ledge_h:.1f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    if is_cub:
        clips["step_up_1000"], up_ahead = _cub_leap(rig)
        clips["escape_up_1000"], _ = _cub_leap(rig, escaping=True)
        clips["step_down_1000"], dn_ahead = make_cub_hop_down()
    else:
        clips["step_up_1000"], up_ahead = _adult_climb(rig, king=not is_lns)
        clips["step_down_1000"], dn_ahead = make_step_down()

    # TURNS (the Motion Studio phase 3, part C step 5, 2026-11-28; first the lioness): her walk walked round a curve of
    # 90 degrees, its heading eased over 2 of her strides (my pick, measured: over 1.1 and 1.5 strides her body swung up
    # to 70 degrees round a planted paw within one stance and the elbows went 0.8 px into the chest; over 2 they stay out,
    # and a walking big cat turns this gradually: a tight turn is a trot's or a pivot on the spot), begun once her head
    # has looked into it, a quarter of a stride in; a curve of about 1.9 blocks' radius at its middle. Each side made to
    # be entered at four points of her stride, a quarter apart (_0 the walk's start, the left hind's footfall; _25, _50,
    # _75): the server starts a turn at once and hands her the heading, and each screen enters the one nearest where its
    # own walk is (the legs jump an eighth of a stride at most, in the blend). Each is played on till the walk's start
    # comes round again with every foot set down after the turn (2.26 strides of turning and 0.67 of a stance after:
    # 3 to 3.75 strides), so the walk goes on from its start. The game plays them at the walk's rate and hands her the
    # heading from the "arc root" note, scaled to the turn it wants (docs/plans/motion-studio-phase3.md, step 5).
    if is_lns:
        for side, angle in (("left", 90.0), ("right", -90.0)):
            for tag, entry, strides in (("0", 0.0, 3.0), ("25", 0.25, 3.75), ("50", 0.5, 3.5), ("75", 0.75, 3.25)):
                clips[f"walk_turn_{side}_{tag}"] = make_gait(
                    "walk", walk_L, 32, turn={"angle": angle, "entry": entry, "over": 2.0, "strides": strides},
                    **walk_args)

    meta = {
        "walks": walk_speeds,
        "step_up_ahead": up_ahead,
        "step_down_ahead": dn_ahead,
    }
    return clips, meta
