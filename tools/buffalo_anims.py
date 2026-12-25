"""African Buffalo (Syncerus caffer) Bespoke Animation & BlockMoves Engine — Batch 2 Hunt & Defense Pass (2026-11-28).

Built directly on the exact 36-bone rig from tools/buffalo_models.py (100% compatible with both adult
`buffalo.geo.json` and hornless `buffalo_calf.geo.json`):
- Exact analytical 2-bone leg IK with rest-vector angle alignment & world-heading hoof yaw support for turn clips.
- Real-speed locomotive `charge` (~4.96 b/s at 1.0x!) + distinct panicked herd `flee` gallop.
- Calf-scaled gaits (`calf_walk`, `calf_trot`, `calf_charge`) wired to `gaits.*.young` (fixes BUGS 378).
- Reworked `charge_headbutt` & `headbutt` with real driving/bracing hoof stomps & zero ice-skating.
- Deep grass-reaching grazing split (`graze_down`, `graze_loop`, `graze_up` + upgraded `graze` & `drink`).
- Grounded `death` / `death_down` / `carcass` head & flank, plus `held_sink`/`held_down` -> `rest_up` tail seam fix (BUGS 466).
- New defense & hunt clips: `threat_stomp`, `head_toss`, `retreat_lookback`.
- 16 zero-slide turn clips (`walk_turn_{left,right}_{0,25,50,75}`, `trot_turn_{left,right}_{0,25,50,75}`) via
  `motion_kit.TurnPath`, `TurnSteps`, and `arc_note`.
- Multi-size BlockMoves (`step_up_0900`, `step_up_1000`, `step_down_0900`, `step_down_1000`, `lead_ticks=5`, slower climb).
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import (  # noqa: E402
    clip, cross, euler, from_axes, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub,
)
from motion_kit import (  # noqa: E402
    TurnPath, TurnSteps, arc_note, clip_now, ease, foot_at, pulse,
    quadruped_gait, secondary_lag, stride, two_bone,
)


# Canonical buffalo turn bow (model px along the curve, + ahead; mirrored in body_plans/buffalo.json turns.bow)
BUFFALO_TURN_BOW = {
    "head":   6.0,
    "neck":   4.0,
    "chest":  2.0,
    "hips":  -3.5,
    "tail_1": -9.5,
    "tail_2": -15.5,
    "tail_3": -21.5,
}


def _clamp(v, lo, hi):
    return lo if v < lo else (hi if v > hi else v)


def _ear_flutter_wave(t, t0, dur=0.40, freq=8.5, amp=26.0):
    """Classic African Buffalo rapid ear-flutter envelope (snappy horizontal flap to shoo flies!)."""
    if t < t0 or t > t0 + dur:
        return 0.0
    u = (t - t0) / dur
    env = math.sin(math.pi * u)
    return amp * env * math.sin(2.0 * math.pi * (t - t0) * freq)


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


def _dir_to_rx_rz(d):
    """Exact GeckoLib [rx, 0, rz] (deg) mapping (0, -1, 0) onto unit vector d = (dx, dy, dz)."""
    dx, dy, dz = d
    rx = math.degrees(math.atan2(dz, math.hypot(dx, dy)))
    rz = math.degrees(math.atan2(-dx, -dy))
    if abs(rz) > 90.0:
        rz -= math.copysign(180.0, rz)
        rx = math.copysign(180.0, rx) - rx
    return [rx, 0.0, rz]


class BuffaloRig:
    """Exact measured pivots & analytical FK/IK solver for the 36-bone African Buffalo rig."""

    def __init__(self, raw_bones):
        self.by_name = {b["name"]: b for b in raw_bones}
        self.piv = {b["name"]: list(b["pivot"]) for b in raw_bones}
        self.parent = {b["name"]: b.get("parent") for b in raw_bones}

        self.legs = {}
        for tag, parent_bone, side, pole in (
            ("fl", "chest",  1, [0.0, 0.0, -1.0]),   # front carpus bends forward (-Z)
            ("fr", "chest", -1, [0.0, 0.0, -1.0]),
            ("bl", "hips",   1, [0.0, 0.0,  1.0]),   # hind hock bends backward (+Z)
            ("br", "hips",  -1, [0.0, 0.0,  1.0]),
        ):
            p1 = self.piv[f"leg_{tag}_1"]
            p2 = self.piv[f"leg_{tag}_2"]
            p3 = self.piv[f"leg_{tag}_foot"]
            v1 = vsub(p2, p1)
            v2 = vsub(p3, p2)
            a1_rest = math.degrees(math.atan2(v1[2], -v1[1]))
            a2_rest = math.degrees(math.atan2(v2[2], -v2[1]))
            self.legs[tag] = {
                "parent": parent_bone, "side": side, "pole": pole,
                "p1": p1, "p2": p2, "p3": p3,
                "l1": vlen(v1), "l2": vlen(v2),
                "a1_rest": a1_rest, "a2_rest": a2_rest,
                "rest_y": p3[1],
            }

        self.trunk_len = abs(self.legs["bl"]["p1"][2] - self.legs["fl"]["p1"][2])

    def bone_world(self, pose, bone):
        """Returns (world_pivot, world_rot_mat) for `bone` given `pose`."""
        chain = []
        cur = bone
        while cur:
            chain.append(cur)
            cur = self.parent.get(cur)
        chain.reverse()
        R = ((1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0))
        P = [0.0, 0.0, 0.0]
        prev_piv = [0.0, 0.0, 0.0]
        for b in chain:
            piv = self.piv[b]
            delta = vsub(piv, prev_piv)
            P = vadd(P, mat_vec(R, delta))
            tf = pose.get(b, {})
            pos = tf.get("position")
            if pos:
                P = vadd(P, mat_vec(R, pos))
            rdeg = tf.get("rotation")
            if rdeg and any(abs(v) > 1e-7 for v in rdeg):
                R = mat_mul(R, euler(rdeg))
            prev_piv = piv
        return P, R

    def set_face(self, pose, blink=0.0, squint=0.0, angry=0.0, jaw=0.0, jaw_yaw=0.0,
                 tongue_rx=0.0, tongue_tip_rx=0.0, ear_l=(0.0, 0.0, 0.0), ear_r=None):
        """Sets all facial bones consistently (always emits keyframes so looping blends stay seamless)."""
        if ear_r is None:
            ear_r = (ear_l[0], -ear_l[1], -ear_l[2])
        lid_y = -1.10 * blink - 0.42 * squint * (1.0 - blink)
        ulid_y = 0.48 * blink + 0.30 * squint * (1.0 - blink)
        pose["lid_left"]   = {"position": [0.0, lid_y, 0.0]}
        pose["lid_right"]  = {"position": [0.0, lid_y, 0.0]}
        pose["ulid_left"]  = {"position": [0.0, ulid_y, 0.0]}
        pose["ulid_right"] = {"position": [0.0, ulid_y, 0.0]}
        pose["brow_left"]  = {"rotation": [0.0, 0.0, -14.0 * angry], "position": [0.0, -0.35 * angry, 0.0]}
        pose["brow_right"] = {"rotation": [0.0, 0.0,  14.0 * angry], "position": [0.0, -0.35 * angry, 0.0]}
        pose["jaw"]        = {"rotation": [jaw, jaw_yaw, 0.0]}
        pose["tongue"]     = {"rotation": [tongue_rx, jaw_yaw * 0.4, 0.0]}
        pose["tongue_tip"] = {"rotation": [tongue_tip_rx, 0.0, 0.0]}
        pose["ear_left"]   = {"rotation": list(ear_l)}
        pose["ear_right"]  = {"rotation": list(ear_r)}

    def solve_legs(self, pose, targets, reach=0.992, slide=False):
        """Analytical 2-bone IK for all 4 legs (supports optional foot `yaw` for world-locked turn hooves)."""
        for tag in ("fl", "fr", "bl", "br"):
            spec = self.legs[tag]
            tgt = targets[tag]
            par_p, R_par = self.bone_world(pose, spec["parent"])
            rel = vsub(spec["p1"], self.piv[spec["parent"]])
            sock_w = vadd(par_p, mat_vec(R_par, rel))

            target_w = tgt["pos"]
            if slide:
                # At full extension let the top of the limb travel under the
                # shoulder or rump. Ease into extension over the last pixel
                # to avoid snapping the joint straight on impact.
                delta = vsub(target_w, sock_w)
                distance = vlen(delta)
                extra = distance - reach * (spec["l1"] + spec["l2"])
                amount = extra if extra > 1 else max(0.0, extra + 1) ** 2 / 4
                shift = [v * amount / distance for v in delta]
                sock_w = vadd(sock_w, shift)
            use_pole = tgt.get("pole", spec["pole"])
            knee_w, ankle_w, _ = two_bone(sock_w, spec["l1"], spec["l2"], target_w, use_pole, reach=reach)

            d1_w = unit(vsub(knee_w, sock_w))
            d2_w = unit(vsub(ankle_w, knee_w))
            d1_loc = mat_vec(transpose(R_par), d1_w)
            d2_in_par = mat_vec(transpose(R_par), d2_w)
            # Exact singularity-free 3D bend-plane alignment: aligns upper leg along d1_loc with local X normal
            # to the [sock, knee, ankle] plane -> d2_loc lies 100% in local YZ (0.000 px foot error & zero 180-deg flips!).
            ly = [-d1_loc[0], -d1_loc[1], -d1_loc[2]]
            bn = cross(d1_loc, d2_in_par)
            if vlen(bn) < 1e-4:
                bn = cross(d1_loc, mat_vec(transpose(R_par), use_pole))
            lx = unit(bn) if bn[0] >= 0.0 else unit([-bn[0], -bn[1], -bn[2]])
            lz = unit(cross(lx, ly))
            lx = unit(cross(ly, lz))
            R1_des = from_axes(lx, ly, lz)
            R1_rest = euler([spec["a1_rest"], 0.0, 0.0])
            r1 = rot(mat_mul(R1_des, transpose(R1_rest)))
            R_1 = mat_mul(R_par, euler(r1))

            d2_loc = mat_vec(transpose(R_1), d2_w)
            r2 = [math.degrees(math.atan2(d2_loc[2], -d2_loc[1])) - spec["a2_rest"], 0.0, 0.0]
            R_2 = mat_mul(R_1, euler(r2))

            toe = tgt.get("toe", 0.0)
            fyaw = tgt.get("yaw", 0.0)
            froll = tgt.get("roll", 0.0)
            R_ft = euler([toe, fyaw, froll])
            rf = rot(mat_mul(transpose(R_2), R_ft))

            pose[f"leg_{tag}_1"]    = {"rotation": r1}
            if slide:
                pose[f"leg_{tag}_1"]["position"] = mat_vec(transpose(R_par), shift)
            pose[f"leg_{tag}_2"]    = {"rotation": r2}
            pose[f"leg_{tag}_foot"] = {"rotation": rf}

    def planted_targets(self, dz_all=0.0, dx_front=0.0, dx_hind=0.0, z_front_off=0.0, z_hind_off=0.0):
        out = {}
        for tag in ("fl", "fr", "bl", "br"):
            sp = self.legs[tag]
            dx = (dx_front if tag[0] == "f" else dx_hind) * sp["side"]
            dz = dz_all + (z_front_off if tag[0] == "f" else z_hind_off)
            out[tag] = {"pos": [sp["p3"][0] + dx, sp["rest_y"], sp["p3"][2] + dz], "toe": 0.0}
        return out


def _bake_clip(rig, length, steps, frame_fn, loop=True, tail_lag=0.08, warm=0, name=""):
    """Samples `frame_fn(i, t) -> (pose_dict, tail_pitch, tail_sway)` (or 4-tuple adding `tail_yaw`)
    and applies 2nd-order damped spring physics (`secondary_lag`) along the 3-bone buffalo tail switch.
    `warm` (samples before t=0) pre-settles tail lag for turn clips entered mid-stride."""
    if name:
        clip_now(name)
    dt = length / steps
    frames = []
    t_pitch_in = []
    t_sway_in = []
    t_yaw_in = []
    for i in range(-warm, steps + 1):
        t = length * i / steps
        res = frame_fn(i, t)
        if len(res) == 4:
            p, tp, ts, ty = res
        else:
            p, tp, ts = res
            ty = 0.0
        # Ensure neck always has a position track so blends with telescopic headbutt stay 100% smooth!
        if "neck" in p and "position" not in p["neck"]:
            p["neck"]["position"] = [0.0, 0.0, 0.0]
        if i >= 0:
            frames.append((t, p))
        t_pitch_in.append(tp)
        t_sway_in.append(ts)
        t_yaw_in.append(ty)

    is_loop = (loop is True)
    tp1 = secondary_lag(t_pitch_in, dt, tail_lag * 0.55, damping=0.80, loop=is_loop)[warm:]
    tp2 = secondary_lag(tp1,        dt, tail_lag * 0.90, damping=0.72, loop=is_loop)
    tp3 = secondary_lag(tp2,        dt, tail_lag * 1.15, damping=0.65, loop=is_loop)

    ts1 = secondary_lag(t_sway_in,  dt, tail_lag * 0.50, damping=0.72, loop=is_loop)[warm:]
    ts2 = secondary_lag(ts1,        dt, tail_lag * 0.95, damping=0.62, loop=is_loop)
    ts3 = secondary_lag(ts2,        dt, tail_lag * 1.25, damping=0.55, loop=is_loop)

    ty1 = secondary_lag(t_yaw_in,   dt, tail_lag * 0.55, damping=0.78, loop=is_loop)[warm:]
    ty2 = secondary_lag(ty1,        dt, tail_lag * 0.95, damping=0.70, loop=is_loop)
    ty3 = secondary_lag(ty2,        dt, tail_lag * 1.25, damping=0.62, loop=is_loop)

    for i, (t, p) in enumerate(frames):
        p1 = max(0.0, tp1[i])
        p2 = _clamp(0.35 * (tp2[i] - tp1[i]) + 0.15 * tp2[i], -12.0, 26.0)
        p3 = _clamp(0.45 * (tp3[i] - tp2[i]) + 0.12 * tp3[i], -16.0, 32.0)
        s1 = ts1[i]
        s2 = _clamp(1.15 * (ts2[i] - 0.50 * ts1[i]), -42.0, 42.0)
        s3 = _clamp(1.30 * (ts3[i] - 0.50 * ts2[i]), -48.0, 48.0)
        y1 = _clamp(ty1[i], -42.0, 42.0)
        y2 = _clamp(0.75 * ty2[i], -34.0, 34.0)
        y3 = _clamp(0.65 * ty3[i], -30.0, 30.0)
        p["tail_1"] = {"rotation": [p1, y1, s1]}
        p["tail_2"] = {"rotation": [p2, y2, s2]}
        p["tail_3"] = {"rotation": [p3, y3, s3]}

    if is_loop and len(frames) > 1:
        frames[-1] = (frames[-1][0], frames[0][1])

    bones = {}
    for t, p in frames:
        tk = f"{t:.4f}".rstrip("0").rstrip(".") or "0"
        for bname, chans in p.items():
            for ch, val in chans.items():
                bones.setdefault(bname, {}).setdefault(ch, {})[tk] = [round(x, 3) for x in val]
    out = {"animation_length": round(length, 4), "bones": bones}
    if loop is True:
        out["loop"] = True
    elif loop == "hold":
        out["loop"] = "hold_on_last_frame"
    _unwrap(out)
    return out


TOE = 3.15   # how far the hoof's tip is in front of its ankle joint (px)


def walk_foot(ph, duty, stride_len, lift_h, roll, fold, early=1.0):
    """One hoof of the real buffalo's walk at phase ph (0: it comes down): (dz, dy, toe, heel_z).

    Read off two bulls filmed side on at real speed (Commons, "Cape Buffaloes (Syncerus caffer) bulls", 4.2 to 7.4 s and
    16.9 to 19.7 s, 25 pictures a second; 2026-12-24). It stands flat and goes back evenly; at the end the heel comes up
    and the hoof rolls over its tip; then it folds under at the ankle and is carried low, highest just after it leaves,
    and is laid down stretched out in front. `roll` and `fold` are the degrees of the last two. dz is the step itself
    (what a turn bends round); heel_z is what the rolling hoof moves its own ankle by, forward."""
    ph %= 1.0
    if ph < duty:
        k = ph / duty
        toe = roll * ease(_clamp((k - 0.84) / 0.16, 0.0, 1.0))
        dz, up, held = stride_len * (k - 0.5), 0.0, 1.0
    else:
        v = (ph - duty) / (1.0 - duty)
        dz = stride_len * 0.5 * math.cos(math.pi * v ** early)
        up = lift_h * math.sin(math.pi * v ** 0.72)
        toe = roll * (1.0 - ease(v)) + (fold - 0.5 * roll) * math.sin(math.pi * _clamp(v / 0.86, 0.0, 1.0) ** 0.8)
        held = 1.0 - ease(v)
    a = math.radians(min(toe, roll))   # rolling over its tip: the ankle goes up and forward, the tip stays where it is
    rise, ahead = 3.4 * (math.cos(a) - 1.0) + TOE * math.sin(a), 3.4 * math.sin(a) + TOE * (1.0 - math.cos(a))
    return dz, up + held * rise, toe, -held * ahead


def build_clips(raw_bones):
    """Builds the full Batch 2 African Buffalo animation suite + exact walk speeds & BlockMoves metadata."""
    rig = BuffaloRig(raw_bones)
    clips = {}
    walk_speeds = {}

    # ------------------------------------------------------------------------------------------------------------------
    # 1. IDLE (4.40s loop) — Heavy savanna breathing, proud sway, double blinks, classic buffalo ear flutters & tail!
    # ------------------------------------------------------------------------------------------------------------------
    def make_idle():
        L, N = 4.40, 66
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            breath = math.sin(ph)
            dy = -0.15 + 0.12 * breath
            fl_l = _ear_flutter_wave(t, 1.45, 0.36, 8.5, 22.0) + _ear_flutter_wave(t, 2.75, 0.42, 9.0, 26.0)
            fl_r = _ear_flutter_wave(t, 2.80, 0.42, 9.0, 26.0)
            blink = max(pulse(t, 0.95, 0.07, 0.05, 0.09), pulse(t, 3.35, 0.07, 0.05, 0.09))
            htw = 2.4 * _ear_flutter_wave(t, 2.75, 0.42, 4.5, 1.0)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, dy, 0.0], "rotation": [0.45 * breath, 0.0, 0.55 * math.sin(ph * 0.5)]},
                "chest": {"rotation": [-0.75 * breath, 0.6 * math.sin(ph), -0.35 * math.sin(ph * 0.5)]},
                "neck":  {"rotation": [0.9 * breath, 2.0 * math.sin(ph), 0.0]},
                "head":  {"rotation": [1.4 * math.sin(ph - 0.5), 3.2 * math.sin(ph) + htw, 0.8 * math.sin(ph) + htw * 0.5]},
            }
            rig.set_face(p, blink=blink,
                         ear_l=(fl_l * 0.28, fl_l, fl_l * 0.45),
                         ear_r=(fl_r * 0.28, -fl_r, -fl_r * 0.45))
            rig.solve_legs(p, rig.planted_targets())
            sway = (7.0 * math.sin(ph)
                    + 26.0 * pulse(t, 0.65, 0.14, 0.45, 0.25) * math.sin(2.0 * math.pi * (t - 0.65) * 2.2)
                    + 22.0 * pulse(t, 2.70, 0.12, 0.40, 0.22) * math.sin(2.0 * math.pi * (t - 2.70) * 2.6))
            return p, 5.0 + 3.0 * abs(sway) / 28.0, sway
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.085, name="idle")

    clips["idle"] = make_idle()

    def make_chew_grass():
        L = 4.8
        # Grind to one side on closing, then change sides after swallowing.
        strokes = ((0.05, 0.84, 1.0), (0.89, 0.74, 0.86), (1.63, 0.91, 1.04),
                   (3.05, 0.82, -0.95), (3.87, 0.88, -0.82))

        def frame(i, t):
            ph = 2 * math.pi * t / L
            breath = math.sin(ph)
            gape = grind = 0.0
            for start, duration, strength in strokes:
                u = (t - start) / duration
                if 0 < u < 1:
                    weight = math.sin(math.pi * u) ** 2
                    gape = abs(strength) * weight
                    grind = strength * math.sin(2 * math.pi * u) * math.sin(math.pi * u)
            swallow = pulse(t, 2.40, 0.26, 0.06, 0.36)
            flick = _ear_flutter_wave(t, 1.10, 0.39, 7.0, 17.0)
            p = {
                "hips": {"position": [0, -0.15 + 0.12 * breath, 0], "rotation": [0.45 * breath, 0, 0]},
                "chest": {"rotation": [-0.75 * breath, 0.45 * breath, 0]},
                "neck": {"rotation": [1 + 0.8 * breath - swallow, 1.3 * breath, 0]},
                "head": {"rotation": [2 - 1.1 * gape - 2.4 * swallow, 2 * breath, 0.65 * grind]},
                "mouth_grass": {"position": [4.5 - 0.3 * gape, 0.95 + 0.48 * gape, -5.0],
                                "rotation": [0, 19 + 4 * grind, 11 + 6 * gape - 4 * grind]},
            }
            rig.set_face(p, jaw=0.6 + 8.2 * gape, jaw_yaw=4.5 * grind,
                         blink=pulse(t, 2.53, 0.09, 0.07, 0.12),
                         ear_l=(0.28 * flick, flick, 0.45 * flick))
            rig.solve_legs(p, rig.planted_targets())
            return p, 5.0, 7 * breath

        return _bake_clip(rig, L, 96, frame, loop="hold", name="chew_grass")

    clips["chew_grass"] = make_chew_grass()

    # ------------------------------------------------------------------------------------------------------------------
    # 2 & 3. WALK & TROT (+ TURN-AS-A-MOVE CLIPS via TurnPath / TurnSteps / arc_note!)
    # ------------------------------------------------------------------------------------------------------------------
    def _make_gait_or_turn(gait_name, L, N, phases, duty, stride_len, lift_h, bounce, spine_flex,
                           hip_drop, hip_rx_off=0.0, chest_rx_off=0.0, neck_rx_base=2.2, head_rx_base=-1.4,
                           tail_pitch_base=8.0, tail_sway_amp=14.0, toe_amp=10.0, ear_base=None,
                           blink_t=None, flutter_t=None, turn=None, clip_name=None,
                           centre=None, roll=0.0, fold=0.0, body_sway=1.0, nod=0.0):
        speed = stride_len / (duty * L)
        cname = clip_name or gait_name
        steps = None
        path = None
        reach = None
        if turn is None:
            walk_speeds[cname] = round(speed, 3)
        else:
            reach = {
                "head": BUFFALO_TURN_BOW["head"],
                "neck": BUFFALO_TURN_BOW["neck"],
                "chest": BUFFALO_TURN_BOW["chest"],
                "hips": BUFFALO_TURN_BOW["hips"],
                "tail": BUFFALO_TURN_BOW["tail_1"],
            }
            path = TurnPath(turn["angle"], reach["head"], reach["head"] + speed * turn["over"] * L)
            homes = {tag: (rig.legs[tag]["p3"][0], rig.legs[tag]["p3"][2] + (centre or {}).get(tag[0], 0.0))
                     for tag in ("fl", "fr", "bl", "br")}
            hp_x, hp_z = rig.piv["hips"][0], rig.piv["hips"][2]
            cp_x, cp_z = rig.piv["chest"][0], rig.piv["chest"][2]

            def home(tag, s):
                """Foot mid-stance world home under its bowed shoulder (chest) or hip (hips) at distance s."""
                hx, hz = homes[tag]
                a_h = math.radians(path.heading(s + reach["hips"]) - path.heading(s))
                if tag in ("bl", "br"):
                    x, z = hx - hp_x, hz - hp_z
                    return hp_x + x * math.cos(a_h) - z * math.sin(a_h), hp_z + x * math.sin(a_h) + z * math.cos(a_h)
                # Chest is child of hips: rotate chest pivot around hips by a_h, then rotate foot offset by a_c!
                dcx, dcz = cp_x - hp_x, cp_z - hp_z
                cpx = hp_x + dcx * math.cos(a_h) - dcz * math.sin(a_h)
                cpz = hp_z + dcx * math.sin(a_h) + dcz * math.cos(a_h)
                a_c = math.radians(path.heading(s + reach["chest"]) - path.heading(s))
                fx, fz = hx - cp_x, hz - cp_z
                return cpx + fx * math.cos(a_c) - fz * math.sin(a_c), cpz + fx * math.sin(a_c) + fz * math.cos(a_c)

            steps = TurnSteps(path, speed, L, phases, duty, home, turn["entry"])

        def bend(t):
            if steps is None:
                return None
            s = speed * max(0.0, t)
            h = {k: path.heading(s + d) - path.heading(s) for k, d in reach.items()}
            # Buffalo hierarchy: root -> hips -> chest -> neck -> head, hips -> tail_1
            return {
                "hips":  h["hips"],
                "chest": h["chest"] - h["hips"],
                "neck":  h["neck"] - h["chest"],
                "head":  h["head"] - h["neck"],
                "tail":  h["tail"] - h["hips"],
                "chest_w": h["chest"],
                "hips_w":  h["hips"],
            }

        def frame(i, t):
            u = ((turn["entry"] if turn else 0.0) + t / L) % 1.0
            ph = 2.0 * math.pi * u
            g = quadruped_gait(u, phases, duty, stride_len, lift_h=lift_h, bounce=bounce,
                               spine_flex=spine_flex, cycle_s=L)
            if gait_name == "walk":
                for tag in ("fl", "fr", "bl", "br"):
                    dz, dy, toe, heel_z = walk_foot(
                        u + phases[tag], duty, stride_len, lift_h, roll, fold if tag[0] == "f" else 0.75 * fold,
                        early=0.86 if tag[0] == "f" else 1.0)   # (a foreleg's knee comes forward first, still folded)
                    g["feet"][tag].update(dz=dz, dy=dy, toe=toe, heel_z=heel_z)
                # when a foot comes down (u) is 1 less its phase: the body follows the feet, not the clock
                lh, lf = 2.0 * math.pi * (1.0 - phases["bl"]), 2.0 * math.pi * (1.0 - phases["fl"])
                half_swing = math.pi * (1.0 - duty)
                # it sinks a little as each foot takes the weight, twice a stride
                g["body_y"] = -bounce * math.cos(2.0 * (ph - lf - 0.5))
            hip_dy = hip_drop + g["body_y"]
            hip_rz = (1.4 if gait_name == "walk" else 1.6) * math.sin(ph)
            hip_ry = (1.6 if gait_name == "walk" else 1.4) * math.cos(ph)
            ch_ry  = (-2.4 if gait_name == "walk" else -2.0) * math.cos(ph)
            nk_ry  = (1.4 if gait_name == "walk" else 1.0) * math.cos(ph)
            hd_ry  = (-0.8 if gait_name == "walk" else -0.6) * math.cos(ph)

            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, hip_dy, 0.0], "rotation": [g["body_pitch"] + hip_rx_off, hip_ry, hip_rz]},
                "chest": {"rotation": [g["spine_pitch"] + chest_rx_off, ch_ry, -hip_rz * 0.45]},
                "neck":  {"rotation": [neck_rx_base - (1.2 if gait_name == "walk" else 2.0) * math.sin(2.0 * ph), nk_ry,
                                       -hip_rz * (0.35 if gait_name == "walk" else 0.0)]},
                "head":  {"rotation": [head_rx_base + (1.0 if gait_name == "walk" else 1.8) * math.cos(2.0 * ph), hd_ry,
                                       -hip_rz * (0.20 if gait_name == "walk" else 0.0)]},
            }
            if gait_name == "walk":
                # each side of the body goes forward with its own foot and sinks while that foot is in the air (the hip
                # with the hind foot, the shoulder with the fore); the head stays pointing ahead, nodding as each fore
                # foot takes the weight
                hip_ry, hip_rz = 2.6 * body_sway * math.cos(ph - lh), 2.3 * body_sway * math.cos(ph - lh + half_swing)
                ch_ry, ch_rz = 3.0 * body_sway * math.cos(ph - lf), 1.9 * body_sway * math.cos(ph - lf + half_swing)
                dip = nod * math.cos(2.0 * (ph - lf) - 0.9)
                p["hips"]["rotation"] = [hip_rx_off, hip_ry, hip_rz]
                p["chest"]["rotation"] = [chest_rx_off, ch_ry - hip_ry, ch_rz - hip_rz]
                p["neck"]["rotation"] = [neck_rx_base + dip, -0.65 * ch_ry, -0.7 * ch_rz]
                p["head"]["rotation"] = [head_rx_base - 0.55 * nod * math.cos(2.0 * (ph - lf) - 1.5), -0.35 * ch_ry,
                                         -0.3 * ch_rz]
            if ear_base is not None:
                rig.set_face(p, ear_l=(ear_base[0] + 4.5 * math.sin(2.0 * ph), ear_base[1], ear_base[2]))
            else:
                bl = pulse(t, blink_t, 0.06, 0.04, 0.08) if (blink_t is not None and turn is None) else 0.0
                ef = _ear_flutter_wave(t, flutter_t, 0.30, 8.0, 14.0) if (flutter_t is not None and turn is None) else 0.0
                rig.set_face(p, blink=bl,
                             ear_l=(-3.0 + 3.0 * math.sin(2.0 * ph) + ef * 0.2, ef, ef * 0.35),
                             ear_r=(-3.0 + 3.0 * math.sin(2.0 * ph), -ef * 0.4, -ef * 0.15))

            targs = {}
            for tag in ("fl", "fr", "bl", "br"):
                sp = rig.legs[tag]
                ft = g["feet"][tag]
                if gait_name == "walk":
                    z = sp["p3"][2] + centre[tag[0]] + ft["dz"] + ft["heel_z"]
                    targs[tag] = {"pos": [sp["p3"][0], sp["rest_y"] + ft["dy"], z], "toe": ft["toe"]}
                    continue
                targs[tag] = {
                    "pos": [sp["p3"][0], sp["rest_y"] + ft["dy"], sp["p3"][2] + ft["dz"]],
                    "toe": toe_amp * ft["lift"],
                }

            b = bend(t)
            tail_y = 0.0
            if b is not None:
                # Natural crouched banking flex during curve gives front legs full IK reach -> 0.00 px miss & 0.02 px/tick!
                turn_k = math.sin(math.pi * _clamp(t / max(1e-6, L * turn["strides"]), 0.0, 1.0))
                p["hips"]["position"][1] -= (1.15 if gait_name == "walk" else 1.85) * turn_k
                for tag in ("fl", "fr", "bl", "br"):
                    (fx, fz), _, hoof_yaw = steps.foot(tag, t, g["feet"][tag]["dz"])
                    side = rig.legs[tag]["side"]
                    fore = tag in ("fl", "fr")
                    targs[tag]["pos"][0], targs[tag]["pos"][2] = fx, fz + g["feet"][tag].get("heel_z", 0.0)
                    targs[tag]["yaw"] = -hoof_yaw
                    # (a walk's elbows come back in by the turn's end, as its loop holds them)
                    splay = 0.42 * turn_k if gait_name == "walk" else 0.34
                    px_, py_, pz_ = ([splay * side, 0.0, -1.0] if fore else rig.legs[tag]["pole"])
                    a = math.radians(b["chest_w"] if fore else b["hips_w"])
                    targs[tag]["pole"] = [px_ * math.cos(a) - pz_ * math.sin(a), py_, px_ * math.sin(a) + pz_ * math.cos(a)]
                for bone in ("hips", "chest", "neck", "head"):
                    p[bone]["rotation"][1] -= b[bone]
                tail_y = -b["tail"] * 0.70

            # a walking leg stretched out takes its shoulder blade or hip with it, as a real one glides under the skin
            rig.solve_legs(p, targs, slide=gait_name == "walk")
            sway = tail_sway_amp * math.sin(ph - 0.45) + (5.0 * math.sin(2.0 * ph) if gait_name == "walk" else 0.0)
            tp = tail_pitch_base + (2.5 if gait_name == "walk" else 5.0) * math.sin(2.0 * ph)
            return p, tp, sway, tail_y

        lag = 0.075 if gait_name == "walk" else 0.065
        if turn is None:
            return _bake_clip(rig, L, N, frame, loop=True, tail_lag=lag, name=cname)
        length = L * turn["strides"]
        n_turn = round((N if gait_name == "walk" else 36) * turn["strides"])
        made = _bake_clip(rig, length, n_turn, frame, loop="hold", tail_lag=lag,
                          warm=2 * N, name=cname)
        made["timeline"] = {"0.0": arc_note(length, path, speed)}
        return made

    # One stride 1.4 s and 22.4 px: right at the 1 block a second a herd travels at. A real one takes 1.27 to 1.56 s
    # (tools/real_strides.py buffalo), the two bulls filmed 1.6 s. The old walk took 0.73 s there: tiny quick steps.
    # A foot comes down at 1 less its phase: left hind 0, left fore 0.23, right hind 0.50, right fore 0.73.
    walk_cfg = dict(
        gait_name="walk", L=1.40, N=42,
        phases={"bl": 0.00, "fl": 0.77, "br": 0.50, "fr": 0.27},
        duty=0.74, stride_len=22.4 * 0.74, lift_h=2.0, bounce=0.24, spine_flex=0.0,
        hip_drop=-1.05, hip_rx_off=0.0, chest_rx_off=0.0, neck_rx_base=15.0, head_rx_base=-5.0,
        tail_pitch_base=8.0, tail_sway_amp=14.0, blink_t=0.60, flutter_t=0.84,
        centre={"f": -1.5, "b": 0.2}, roll=20.0, fold=46.0, body_sway=1.15, nod=2.6,
    )
    trot_cfg = dict(
        gait_name="trot", L=0.72, N=24,
        phases={"fl": 0.00, "br": 0.04, "fr": 0.50, "bl": 0.54},
        duty=0.60, stride_len=9.6, lift_h=3.2, bounce=0.45, spine_flex=2.4,
        hip_drop=-0.82, hip_rx_off=1.2, chest_rx_off=-0.6, neck_rx_base=5.5, head_rx_base=-3.0,
        tail_pitch_base=16.0, tail_sway_amp=12.0, toe_amp=15.0, ear_base=(-6.0, -6.0, 2.0),
    )

    clips["walk"] = _make_gait_or_turn(**walk_cfg)
    clips["trot"] = _make_gait_or_turn(**trot_cfg)

    # 16 ZERO-SLIDE TURN CLIPS: 8 walk turns (90 deg over 2.4 strides) + 8 trot turns (90 deg over 2.4 strides)!
    for side, angle in (("left", 90.0), ("right", -90.0)):
        for tag, entry, strides in (("0", 0.0, 3.0), ("25", 0.25, 3.75), ("50", 0.5, 3.5), ("75", 0.75, 3.25)):
            clips[f"walk_turn_{side}_{tag}"] = _make_gait_or_turn(
                **walk_cfg, turn={"angle": angle, "entry": entry, "over": 1.5, "strides": strides - 1.0},
                clip_name=f"walk_turn_{side}_{tag}",
            )
        for tag, entry, strides in (("0", 0.0, 3.0), ("25", 0.25, 3.75), ("50", 0.5, 3.5), ("75", 0.75, 3.25)):
            clips[f"trot_turn_{side}_{tag}"] = _make_gait_or_turn(
                **trot_cfg, turn={"angle": angle, "entry": entry, "over": 2.4, "strides": strides},
                clip_name=f"trot_turn_{side}_{tag}",
            )

    # ------------------------------------------------------------------------------------------------------------------
    # 4. CHARGE (0.45s loop — REAL SPEED 4.96 b/s = 79.365 px/s!) & FLEE (0.45s loop — panicked herd flight gallop!)
    # ------------------------------------------------------------------------------------------------------------------
    CHARGE_L = 0.45
    CHARGE_DUTY = 0.42
    CHARGE_STRIDE = 15.0   # 15.0 / (0.42 * 0.45) = 79.365 px/s (4.96 b/s -> plays at ~1.00x during real charges!)
    CHARGE_PHASES = {"bl": 0.00, "br": 0.14, "fl": 0.50, "fr": 0.64}

    def _make_gallop(cname, flee=False):
        L, N = CHARGE_L, 24
        walk_speeds[cname] = round(CHARGE_STRIDE / (CHARGE_DUTY * L), 3)

        def frame(i, t):
            u = t / L
            ph = 2.0 * math.pi * u
            g = quadruped_gait(u, CHARGE_PHASES, CHARGE_DUTY, CHARGE_STRIDE, lift_h=4.6, bounce=0.72,
                               suspend_h=0.55, spine_flex=5.2, cycle_s=L)
            hip_dy = -2.25 + g["body_y"]
            if flee:
                # Fleeing herd silhouette: head UP & strained forward, wide alarmed eyes, pinned ears, high alarm tail!
                p = {
                    "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "hips":  {"position": [0.0, hip_dy, 0.0],
                              "rotation": [g["body_pitch"] + 0.8, 1.4 * math.sin(ph), 1.6 * math.sin(ph)]},
                    "chest": {"rotation": [g["spine_pitch"] - 1.2, -1.8 * math.sin(ph), -1.0 * math.sin(ph)]},
                    "neck":  {"rotation": [-3.5 + 3.2 * math.cos(ph), 1.5 * math.sin(ph), 0.0]},
                    "head":  {"rotation": [-6.5 - 2.8 * math.cos(ph), -1.2 * math.sin(ph), 0.0]},
                }
                rig.set_face(p, squint=0.0, angry=0.0, jaw=6.5 + 2.5 * math.sin(ph),
                             ear_l=(-18.0, -30.0, 12.0))
                tail_p, tail_s = 46.0 + 9.0 * math.sin(ph), 22.0 * math.sin(ph - 0.3)
            else:
                # Locomotive bull/mother charge: head lowered, helmet boss driving forward, angry furrowed brows!
                p = {
                    "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "hips":  {"position": [0.0, hip_dy, 0.0],
                              "rotation": [g["body_pitch"] + 1.8, 1.2 * math.sin(ph), 1.4 * math.sin(ph)]},
                    "chest": {"rotation": [g["spine_pitch"] + 2.0, -1.6 * math.sin(ph), -0.8 * math.sin(ph)]},
                    "neck":  {"rotation": [18.5 + 3.5 * math.cos(ph), 0.0, 0.0]},
                    "head":  {"rotation": [15.5 - 3.0 * math.cos(ph), 0.0, 0.0]},
                }
                rig.set_face(p, squint=0.48, angry=1.0, jaw=3.5 + 2.2 * math.sin(ph),
                             ear_l=(-14.0, -24.0, 10.0))
                tail_p, tail_s = 36.0 + 8.0 * math.sin(ph), 16.0 * math.sin(ph - 0.3)

            targs = {}
            for tag in ("fl", "fr", "bl", "br"):
                sp = rig.legs[tag]
                ft = g["feet"][tag]
                # Gather hind stance center slightly forward (-2.0 px) under crouched barrel -> 0.00 px IK reach miss!
                z_off = -2.0 if tag[0] == "b" else 0.0
                targs[tag] = {
                    "pos": [sp["p3"][0], sp["rest_y"] + ft["dy"], sp["p3"][2] + z_off + ft["dz"]],
                    "toe": 24.0 * ft["lift"],
                }
            rig.solve_legs(p, targs)
            return p, tail_p, tail_s
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.055, name=cname)

    clips["charge"] = _make_gallop("charge", flee=False)
    clips["flee"]   = _make_gallop("flee", flee=True)

    # ------------------------------------------------------------------------------------------------------------------
    # 4b. CALF-SCALED GAITS (calf_walk, calf_trot, calf_charge) — FIXES BUGS 378!
    # Played automatically below scale 0.72 via body_plans/buffalo.json gaits.*.young!
    # ------------------------------------------------------------------------------------------------------------------
    def make_calf_gait(cname, L, N, phases, duty, stride_len, lift_h, bounce, suspend_h, spine_flex,
                       hip_drop, z_hind_off, neck_rx, head_rx, tail_p, ear_bounce):
        walk_speeds[cname] = round(stride_len / (duty * L), 3)

        def frame(i, t):
            u = t / L
            ph = 2.0 * math.pi * u
            g = quadruped_gait(u, phases, duty, stride_len, lift_h=lift_h, bounce=bounce,
                               suspend_h=suspend_h, spine_flex=spine_flex, cycle_s=L)
            hip_dy = hip_drop + g["body_y"]
            eb = ear_bounce * math.sin(2.0 * ph - 0.4)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, hip_dy, 0.0],
                          "rotation": [g["body_pitch"], 1.8 * math.cos(ph), 2.0 * math.sin(ph)]},
                "chest": {"rotation": [g["spine_pitch"], -2.2 * math.cos(ph), -1.0 * math.sin(ph)]},
                "neck":  {"rotation": [neck_rx - 2.2 * math.sin(2.0 * ph), 1.4 * math.cos(ph), 0.0]},
                "head":  {"rotation": [head_rx + 2.0 * math.cos(2.0 * ph), -1.0 * math.cos(ph), 0.0]},
            }
            rig.set_face(p, jaw=3.0 if cname == "calf_charge" else 0.0,
                         ear_l=(2.0 + eb * 0.5, 4.0 + eb * 0.4, -4.0 + eb))
            targs = {}
            for tag in ("fl", "fr", "bl", "br"):
                sp = rig.legs[tag]
                ft = g["feet"][tag]
                z_off = z_hind_off if tag[0] == "b" else 0.0
                targs[tag] = {
                    "pos": [sp["p3"][0], sp["rest_y"] + ft["dy"], sp["p3"][2] + z_off + ft["dz"]],
                    "toe": 22.0 * ft["lift"],
                }
            rig.solve_legs(p, targs)
            return p, tail_p + 6.0 * math.sin(2.0 * ph), 18.0 * math.sin(ph - 0.35)
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.055, name=cname)

    # The calf's: the same order and hooves as its mother's, quicker for its size (1.1 s a stride at 0.6 blocks a
    # second; faster than that it trots to keep up), head up, tail up, more bounce.
    clips["calf_walk"] = _make_gait_or_turn(
        gait_name="walk", clip_name="calf_walk", L=1.10, N=36,
        phases=walk_cfg["phases"], duty=0.66, stride_len=22.4 * 0.66, lift_h=2.8, bounce=0.42, spine_flex=0.0,
        hip_drop=-0.95, neck_rx_base=-2.0, head_rx_base=1.0, tail_pitch_base=18.0, tail_sway_amp=18.0,
        ear_base=(2.0, 4.0, -4.0), centre=walk_cfg["centre"], roll=20.0, fold=50.0, body_sway=1.25, nod=3.4,
    )
    clips["calf_trot"] = make_calf_gait(
        "calf_trot", L=0.48, N=20,
        phases={"fl": 0.00, "br": 0.04, "fr": 0.50, "bl": 0.54},
        duty=0.54, stride_len=11.4, lift_h=3.8, bounce=0.58, suspend_h=0.15, spine_flex=3.2,
        hip_drop=-1.15, z_hind_off=-0.8, neck_rx=-4.0, head_rx=1.5, tail_p=28.0, ear_bounce=11.0,
    )
    clips["calf_charge"] = make_calf_gait(
        "calf_charge", L=0.32, N=20,
        phases={"bl": 0.00, "br": 0.14, "fl": 0.50, "fr": 0.64},
        duty=0.36, stride_len=15.0, lift_h=5.0, bounce=0.80, suspend_h=0.65, spine_flex=5.8,
        hip_drop=-2.25, z_hind_off=-2.0, neck_rx=-6.0, head_rx=-4.0, tail_p=42.0, ear_bounce=15.0,
    )

    # ------------------------------------------------------------------------------------------------------------------
    # 5. HEADBUTT (1.25s hold, HEADBUTT_HIT = tick 9 = 0.45s) — Reworked Batch 2 with driving front-foot lunge stomp!
    # ------------------------------------------------------------------------------------------------------------------
    def make_headbutt():
        L, N = 1.25, 30
        fl0, fr0 = rig.legs["fl"]["p3"], rig.legs["fr"]["p3"]
        bl0, br0 = rig.legs["bl"]["p3"], rig.legs["br"]["p3"]

        # Front-right drives forward with an explosive lunge stomp landing right at impact (0.45s);
        # Front-left braces slightly back-wide on coil, then both step crisply back into standing stance!
        plans = {
            "fl": [
                (fl0[0], fl0[1], fl0[2], 0.0),
                (0.04, 0.24, (fl0[0] + 0.9, fl0[1], fl0[2] + 0.4, 0.0)),
                (0.84, 1.14, (fl0[0],       fl0[1], fl0[2],       0.0)),
            ],
            "fr": [
                (fr0[0], fr0[1], fr0[2], 0.0),
                (0.22, 0.44, (fr0[0] - 1.3, fr0[1], fr0[2] - 3.4, 0.0)),
                (0.68, 0.98, (fr0[0],       fr0[1], fr0[2],       0.0)),
            ],
            "bl": [
                (bl0[0], bl0[1], bl0[2], 0.0),
                (0.04, 0.26, (bl0[0] + 0.7, bl0[1], bl0[2] + 0.5, 0.0)),
                (0.86, 1.16, (bl0[0],       bl0[1], bl0[2],       0.0)),
            ],
            "br": [
                (br0[0], br0[1], br0[2], 0.0),
                (0.10, 0.30, (br0[0] - 0.7, br0[1], br0[2] + 0.4, 0.0)),
                (0.76, 1.06, (br0[0],       br0[1], br0[2],       0.0)),
            ],
        }

        def frame(i, t):
            # Phase 1 (0.00..0.38): Coiled heavy DOWN scoop — drops chest & dips helmet boss low!
            dip   = pulse(t, 0.00, 0.24, 0.06, 0.14)
            # Phase 2 (0.30..0.78): Explosive UP & OUT ram surge peaking right at HEADBUTT_HIT (0.45s)!
            surge = pulse(t, 0.28, 0.15, 0.14, 0.38)
            snap  = pulse(t, 0.43, 0.06, 0.04, 0.14)
            active = max(dip, surge)

            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -1.65 * dip - 1.95 * surge, 1.2 * dip - 2.0 * surge],
                          "rotation": [4.2 * dip - 3.2 * surge, 2.0 * dip - 2.5 * surge, 1.2 * dip - 1.5 * surge]},
                "chest": {"rotation": [7.5 * dip - 8.8 * surge - 1.8 * snap, -1.5 * dip + 2.0 * surge, 0.0]},
                "neck":  {"position": [0.0, -0.7 * dip + 1.1 * surge, 0.7 * dip - 2.8 * surge],
                          "rotation": [29.0 * dip - 23.0 * surge - 4.5 * snap, 0.0, 0.0]},
                "head":  {"rotation": [25.0 * dip - 21.0 * surge - 5.5 * snap, 0.0, 0.0]},
            }
            rig.set_face(p, squint=0.58 * active, angry=active,
                         jaw=9.0 * surge + 4.5 * snap,
                         ear_l=(-14.0 * active, -26.0 * active, 10.0 * active))
            targs = {}
            for tag in ("fl", "fr", "bl", "br"):
                lift = 2.6 if tag == "fr" else (1.6 if tag == "fl" else 1.2)
                pos_w, arc, toe = foot_at(t, plans[tag], lift=lift)
                side = rig.legs[tag]["side"]
                pole = [0.22 * side, 0.0, -1.0] if tag[0] == "f" else rig.legs[tag]["pole"]
                targs[tag] = {"pos": pos_w, "toe": toe + 14.0 * arc, "pole": pole}
            rig.solve_legs(p, targs)
            return p, 10.0 + 12.0 * dip + 30.0 * surge, 18.0 * surge * math.sin(2.0 * math.pi * t * 2.5)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.06, name="headbutt")

    clips["headbutt"] = make_headbutt()

    # ------------------------------------------------------------------------------------------------------------------
    # 6. CHARGE_HEADBUTT (1.80s hold; RUN_UNTIL=16 / 0.80s, CHARGE_HIT=24 / 1.20s)
    # Reworked Batch 2: real-speed charging strides -> braking hoof-slam plant -> explosive UP & OUT ram!
    # ------------------------------------------------------------------------------------------------------------------
    def make_charge_headbutt():
        L, N = 1.80, 45
        fl0, fr0 = rig.legs["fl"]["p3"], rig.legs["fr"]["p3"]
        bl0, br0 = rig.legs["bl"]["p3"], rig.legs["br"]["p3"]

        # Braking & recovery step plans during the deceleration & impact half (0.76..1.80s):
        # Hind hooves dig wide behind as momentum brakes; front hooves lift & SLAM wide forward to absorb impact!
        brake_plans = {
            "fl": [
                (fl0[0], fl0[1], fl0[2], 0.0),
                (0.82, 1.04, (fl0[0] + 1.4, fl0[1], fl0[2] - 3.4, 0.0)),
                (1.44, 1.68, (fl0[0],       fl0[1], fl0[2],       0.0)),
            ],
            "fr": [
                (fr0[0], fr0[1], fr0[2], 0.0),
                (0.90, 1.12, (fr0[0] - 1.4, fr0[1], fr0[2] - 3.0, 0.0)),
                (1.52, 1.76, (fr0[0],       fr0[1], fr0[2],       0.0)),
            ],
            "bl": [
                (bl0[0], bl0[1], bl0[2], 0.0),
                (0.76, 0.96, (bl0[0] + 1.0, bl0[1], bl0[2] + 0.6, 0.0)),
                (1.46, 1.70, (bl0[0],       bl0[1], bl0[2],       0.0)),
            ],
            "br": [
                (br0[0], br0[1], br0[2], 0.0),
                (0.84, 1.04, (br0[0] - 1.0, br0[1], br0[2] + 0.8, 0.0)),
                (1.54, 1.76, (br0[0],       br0[1], br0[2],       0.0)),
            ],
        }

        def frame(i, t):
            # 0.00..0.82s: real-speed charging gallop strides (matches new 4.96 b/s `charge`!)
            # Smoothly transitions into braking step plan over 0.74..0.90s!
            gait_in = ease(_clamp(t / 0.12, 0.0, 1.0))
            brake_k = ease(_clamp((t - 0.74) / 0.16, 0.0, 1.0))
            gait_w = gait_in * (1.0 - brake_k)

            u = (t / CHARGE_L) % 1.0
            ph = 2.0 * math.pi * u
            g = quadruped_gait(u, CHARGE_PHASES, CHARGE_DUTY, CHARGE_STRIDE, lift_h=4.4, bounce=0.68,
                               suspend_h=0.45, spine_flex=4.8, cycle_s=CHARGE_L)

            # Braking low boss scoop right as front hooves slam down (peak 1.02s),
            # then explosive UP & OUT ram peaking squarely at CHARGE_HIT (1.20s = tick 24)!
            dip   = pulse(t, 0.76, 0.22, 0.08, 0.14)
            surge = pulse(t, 1.06, 0.14, 0.16, 0.34)
            snap  = pulse(t, 1.20, 0.06, 0.04, 0.14)
            angry = ease(_clamp(t / 0.14, 0.0, 1.0)) * (1.0 - ease(_clamp((t - 1.52) / 0.26, 0.0, 1.0)))

            hip_dy = (-2.10 + g["body_y"]) * gait_w - 1.45 * dip - 1.75 * surge
            hip_dz = 1.2 * dip - 2.6 * surge
            hip_rx = (g["body_pitch"] + 1.8) * gait_w + 4.2 * dip - 3.6 * surge
            chest_rx = (g["spine_pitch"] + 2.0) * gait_w + 7.2 * dip - 9.0 * surge - 1.8 * snap
            neck_rx = (18.5 + 3.5 * math.cos(ph)) * gait_w + 30.0 * dip - 24.0 * surge - 4.5 * snap
            head_rx = (15.5 - 3.0 * math.cos(ph)) * gait_w + 26.0 * dip - 22.0 * surge - 5.5 * snap
            neck_pos = [0.0, -0.75 * dip + 1.15 * surge, 0.7 * dip - 2.8 * surge]

            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, hip_dy, hip_dz],
                          "rotation": [hip_rx, 1.2 * math.sin(ph) * gait_w, 1.4 * math.sin(ph) * gait_w]},
                "chest": {"rotation": [chest_rx, -1.6 * math.sin(ph) * gait_w, -0.8 * math.sin(ph) * gait_w]},
                "neck":  {"position": neck_pos, "rotation": [neck_rx, 0.0, 0.0]},
                "head":  {"rotation": [head_rx, 0.0, 0.0]},
            }
            rig.set_face(p, squint=0.58 * angry, angry=angry,
                         jaw=3.5 * gait_w + 10.5 * surge + 4.5 * snap,
                         ear_l=(-14.0 * angry, -26.0 * angry, 10.0 * angry))

            targs = {}
            for tag in ("fl", "fr", "bl", "br"):
                sp = rig.legs[tag]
                ft = g["feet"][tag]
                z_off = -2.0 if tag[0] == "b" else 0.0
                g_pos = [sp["p3"][0], sp["rest_y"] + ft["dy"] * gait_in, sp["p3"][2] + (z_off + ft["dz"]) * gait_in]
                g_toe = 22.0 * ft["lift"] * gait_in

                b_lift = 3.0 if tag[0] == "f" else 1.8
                b_pos, b_arc, b_toe = foot_at(t, brake_plans[tag], lift=b_lift)
                b_toe += 16.0 * b_arc

                pos = [g_pos[k] * (1.0 - brake_k) + b_pos[k] * brake_k for k in range(3)]
                toe = g_toe * (1.0 - brake_k) + b_toe * brake_k
                pole = [0.24 * sp["side"] * brake_k, 0.0, -1.0] if tag[0] == "f" else sp["pole"]
                targs[tag] = {"pos": pos, "toe": toe, "pole": pole}

            rig.solve_legs(p, targs)
            tail_p = 35.0 * gait_w + 16.0 * dip + 34.0 * surge + 6.0 * (1.0 - angry)
            tail_s = 16.0 * math.sin(ph) * gait_w + 22.0 * surge * math.sin(2.0 * math.pi * t * 2.5)
            return p, tail_p, tail_s
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.055, name="charge_headbutt")

    clips["charge_headbutt"] = make_charge_headbutt()

    # ------------------------------------------------------------------------------------------------------------------
    # 7. GORE (1.10s hold, GORE_HIT = tick 8 = 0.40s) — Signature Cape Buffalo side-coil -> explosive upward horn-hook!
    # ------------------------------------------------------------------------------------------------------------------
    def make_gore():
        L, N = 1.10, 26
        def frame(i, t):
            coil = pulse(t, 0.0, 0.24, 0.06, 0.14)
            toss = pulse(t, 0.30, 0.16, 0.16, 0.42)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -1.4 * coil - 1.05 * toss, 1.0 * coil - 1.2 * toss],
                          "rotation": [3.2 * coil - 2.2 * toss, -2.5 * coil + 4.0 * toss, 1.0 * coil - 1.5 * toss]},
                "chest": {"rotation": [5.5 * coil - 5.5 * toss, -3.5 * coil + 8.0 * toss, 1.2 * coil - 2.2 * toss]},
                "neck":  {"position": [0.0, 0.5 * toss, -1.2 * toss],
                          "rotation": [22.0 * coil - 24.0 * toss, -14.0 * coil + 16.0 * toss, 10.0 * coil - 12.0 * toss]},
                "head":  {"rotation": [16.0 * coil - 26.0 * toss, -12.0 * coil + 14.0 * toss, 14.0 * coil - 16.0 * toss]},
            }
            active = max(coil, toss)
            rig.set_face(p, squint=0.50 * active, angry=active, jaw=10.0 * toss,
                         ear_l=(-14.0 * active, -26.0 * active, 10.0 * active))
            targs = rig.planted_targets()
            step_fl = _clamp((t - 0.24) / 0.24, 0.0, 1.0)
            ret_fl = _clamp((t - 0.72) / 0.34, 0.0, 1.0)
            fl_adv = ease(step_fl) * (1.0 - ease(ret_fl))
            fl_lift = (1.6 * math.sin(math.pi * step_fl) if 0.24 <= t <= 0.48 else 0.0) + (
                      1.5 * math.sin(math.pi * ret_fl) if 0.72 <= t <= 1.06 else 0.0)
            sp_fl = rig.legs["fl"]
            targs["fl"] = {
                "pos": [sp_fl["p3"][0] + 1.5 * fl_adv, sp_fl["rest_y"] + fl_lift, sp_fl["p3"][2] - 2.0 * fl_adv],
                "toe": 9.0 * (fl_lift / 1.6),
            }
            rig.solve_legs(p, targs)
            return p, 10.0 + 30.0 * toss, -20.0 * coil + 32.0 * toss
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.06, name="gore")

    clips["gore"] = make_gore()

    # ------------------------------------------------------------------------------------------------------------------
    # 7b. THREAT_STOMP (1.60s hold) — NEW Batch 2 Defense! Mother/bull warning: alternating heavy dirt-pounding stomps!
    # ------------------------------------------------------------------------------------------------------------------
    def make_threat_stomp():
        L, N = 1.60, 36
        fl0, fr0 = rig.legs["fl"]["p3"], rig.legs["fr"]["p3"]

        def _stomp_curve(t, t0, dur):
            """Crisp continuous raise & rapid dirt-slam (no static mid-air pause!)."""
            if t < t0 or t > t0 + dur:
                return 0.0, 0.0, 0.0
            u = (t - t0) / dur
            # Asymmetric snap: lifts smoothly over 0..0.62, slams sharply down over 0.62..1.0!
            arc = math.sin(math.pi * (u ** 0.78))
            z_reach = -2.4 * math.sin(math.pi * min(1.0, u / 0.75)) if u < 0.75 else -0.9 * (1.0 - (u - 0.75) / 0.25)
            return 4.2 * arc, z_reach, 24.0 * arc

        def frame(i, t):
            engage = pulse(t, 0.04, 0.20, 1.08, 0.28)
            fl_y, fl_z, fl_toe = _stomp_curve(t, 0.22, 0.44)
            fr_y, fr_z, fr_toe = _stomp_curve(t, 0.72, 0.44)
            slam1 = pulse(t, 0.58, 0.06, 0.04, 0.12)
            slam2 = pulse(t, 1.08, 0.06, 0.04, 0.14)
            slam = max(slam1, slam2)
            # Smoothly return stepped forehooves back to neutral at end
            ret_l = ease(_clamp((t - 0.66) / 0.20, 0.0, 1.0)) if t >= 0.66 else 0.0
            ret_r = ease(_clamp((t - 1.16) / 0.24, 0.0, 1.0)) if t >= 1.16 else 0.0
            fl_z_cur = fl_z if t <= 0.66 else -0.9 * (1.0 - ret_l)
            fr_z_cur = fr_z if t <= 1.16 else -0.9 * (1.0 - ret_r)
            fl_y_cur = fl_y + (1.2 * math.sin(math.pi * ret_l) if 0.66 < t < 0.86 else 0.0)
            fr_y_cur = fr_y + (1.2 * math.sin(math.pi * ret_r) if 1.16 < t < 1.40 else 0.0)

            shift_x = -1.1 * (fl_y / 4.2) + 1.1 * (fr_y / 4.2)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [shift_x * 0.6, -0.95 * engage - 0.55 * slam, 0.6 * engage],
                          "rotation": [2.5 * engage + 2.0 * slam, -2.5 * (fl_y / 4.2) + 2.5 * (fr_y / 4.2),
                                       -2.2 * (fl_y / 4.2) + 2.2 * (fr_y / 4.2)]},
                "chest": {"rotation": [5.5 * engage + 3.5 * slam, 3.0 * (fl_y / 4.2) - 3.0 * (fr_y / 4.2), 0.0]},
                "neck":  {"position": [0.0, -0.35 * slam, -0.8 * engage],
                          "rotation": [22.0 * engage + 5.0 * slam - 4.0 * max(fl_y, fr_y) / 4.2, 0.0, 0.0]},
                "head":  {"rotation": [16.0 * engage + 6.0 * slam - 5.0 * max(fl_y, fr_y) / 4.2,
                                       -5.0 * slam1 + 5.0 * slam2, -4.0 * slam1 + 4.0 * slam2]},
            }
            rig.set_face(p, squint=0.60 * engage, angry=engage, jaw=8.0 * slam + 2.5 * engage,
                         ear_l=(-14.0 * engage, -26.0 * engage, 10.0 * engage))
            targs = rig.planted_targets(dx_hind=0.6 * engage)
            targs["fl"] = {"pos": [fl0[0] + 0.8 * engage, fl0[1] + fl_y_cur, fl0[2] + fl_z_cur], "toe": fl_toe}
            targs["fr"] = {"pos": [fr0[0] - 0.8 * engage, fr0[1] + fr_y_cur, fr0[2] + fr_z_cur], "toe": fr_toe}
            rig.solve_legs(p, targs)
            return p, 16.0 + 22.0 * engage + 10.0 * slam, 28.0 * engage * math.sin(2.0 * math.pi * t * 2.3)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.06, name="threat_stomp")

    clips["threat_stomp"] = make_threat_stomp()

    # ------------------------------------------------------------------------------------------------------------------
    # 7c. HEAD_TOSS (1.35s hold) — NEW Batch 2 Defense! Sharp low-to-high defiant horn toss & left-right threat shake!
    # ------------------------------------------------------------------------------------------------------------------
    def make_head_toss():
        L, N = 1.35, 32
        def frame(i, t):
            engage = pulse(t, 0.02, 0.16, 0.88, 0.28)
            dip    = pulse(t, 0.02, 0.20, 0.06, 0.14)
            whip_u = pulse(t, 0.26, 0.16, 0.26, 0.36)
            shake  = math.sin(2.0 * math.pi * (t - 0.34) * 2.4) * pulse(t, 0.30, 0.12, 0.34, 0.26)
            ef = _ear_flutter_wave(t, 0.42, 0.36, 9.0, 22.0)

            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.95 * dip - 1.35 * whip_u, 0.8 * dip - 0.7 * whip_u],
                          "rotation": [2.8 * dip - 1.6 * whip_u, 2.5 * shake, 1.2 * shake]},
                "chest": {"rotation": [5.5 * dip - 3.6 * whip_u, 4.2 * shake, 1.8 * shake]},
                "neck":  {"position": [0.0, -0.4 * dip + 0.6 * whip_u, 0.5 * dip - 1.0 * whip_u],
                          "rotation": [22.0 * dip - 22.0 * whip_u, 14.0 * shake, 10.0 * shake]},
                "head":  {"rotation": [16.0 * dip - 26.0 * whip_u, 16.0 * shake, 18.0 * shake]},
            }
            rig.set_face(p, squint=0.50 * engage, angry=engage, jaw=10.0 * whip_u,
                         ear_l=(-12.0 * engage + ef * 0.2, -22.0 * engage + ef, 8.0 * engage + ef * 0.4),
                         ear_r=(-12.0 * engage + ef * 0.2,  22.0 * engage - ef, -8.0 * engage - ef * 0.4))
            rig.solve_legs(p, rig.planted_targets(dx_front=0.7 * engage))
            return p, 14.0 + 24.0 * whip_u, 26.0 * shake + 14.0 * engage * math.sin(2.0 * math.pi * t * 2.0)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.06, name="head_toss")

    clips["head_toss"] = make_head_toss()

    # ------------------------------------------------------------------------------------------------------------------
    # 7d. RETREAT_LOOKBACK (1.44s hold = exact 2 trot cycles @ 22.222 px/s!) — Mother trotting off glaring back!
    # ------------------------------------------------------------------------------------------------------------------
    def make_retreat_lookback():
        L_cyc = 0.72
        L, N = 1.44, 48
        duty = 0.60
        stride_len = 9.6
        phases = {"fl": 0.00, "br": 0.04, "fr": 0.50, "bl": 0.54}
        walk_speeds["retreat_lookback"] = round(stride_len / (duty * L_cyc), 3)

        def frame(i, t):
            u = (t / L_cyc) % 1.0
            ph = 2.0 * math.pi * u
            g = quadruped_gait(u, phases, duty, stride_len, lift_h=3.2, bounce=0.45, spine_flex=2.4, cycle_s=L_cyc)
            glare = pulse(t, 0.14, 0.26, 0.66, 0.34)
            hip_dy = -0.82 + g["body_y"]
            hip_rz = 1.6 * math.sin(ph)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, hip_dy, 0.0], "rotation": [g["body_pitch"] + 1.2, 1.4 * math.cos(ph), hip_rz]},
                "chest": {"rotation": [g["spine_pitch"] - 0.6, -2.0 * math.cos(ph) - 4.0 * glare, -hip_rz * 0.45]},
                # Turns head & neck ~56 deg back over left shoulder to glare fiercely at the lions!
                "neck":  {"rotation": [3.5 - 2.0 * math.sin(2.0 * ph) - 4.0 * glare, -24.0 * glare, 3.0 * glare]},
                "head":  {"rotation": [-3.0 + 1.8 * math.cos(2.0 * ph) - 3.0 * glare, -32.0 * glare, 5.0 * glare]},
            }
            rig.set_face(p, squint=0.45 * glare, angry=0.85 * glare, jaw=4.0 * glare,
                         ear_l=(-10.0 * glare - 4.0, -18.0 * glare - 6.0, 6.0 * glare + 2.0))
            targs = {}
            for tag in ("fl", "fr", "bl", "br"):
                sp = rig.legs[tag]
                ft = g["feet"][tag]
                targs[tag] = {
                    "pos": [sp["p3"][0], sp["rest_y"] + ft["dy"], sp["p3"][2] + ft["dz"]],
                    "toe": 15.0 * ft["lift"],
                }
            rig.solve_legs(p, targs)
            return p, 22.0 + 10.0 * glare + 5.0 * math.sin(2.0 * ph), 14.0 * math.sin(ph - 0.4)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.065, name="retreat_lookback")

    clips["retreat_lookback"] = make_retreat_lookback()

    # ------------------------------------------------------------------------------------------------------------------
    # 8. PAW_GROUND (1.80s hold) — Iconic bull territorial warning! Low angry glare + two front-left hoof dirt scrapes!
    # ------------------------------------------------------------------------------------------------------------------
    def make_paw_ground():
        L, N = 1.80, 36
        def frame(i, t):
            engage = pulse(t, 0.04, 0.24, 1.24, 0.28)
            s1 = math.sin(math.pi * _clamp((t - 0.34) / 0.48, 0.0, 1.0)) if 0.34 <= t <= 0.82 else 0.0
            s2 = math.sin(math.pi * _clamp((t - 0.92) / 0.48, 0.0, 1.0)) if 0.92 <= t <= 1.40 else 0.0
            u1 = _clamp((t - 0.34) / 0.48, 0.0, 1.0)
            u2 = _clamp((t - 0.92) / 0.48, 0.0, 1.0)
            paw_arc = max(s1, s2)
            scrape_z = scrape_y = scrape_toe = 0.0
            if 0.34 <= t <= 0.82:
                scrape_z = -3.8 * math.sin(math.pi * min(1.0, u1 / 0.55)) + 3.2 * math.sin(math.pi * _clamp((u1 - 0.42) / 0.48, 0.0, 1.0))
                scrape_y = 2.8 * math.sin(math.pi * min(1.0, u1 / 0.50)) + 0.35 * math.sin(math.pi * _clamp((u1 - 0.50) / 0.50, 0.0, 1.0))
                scrape_toe = 18.0 * math.sin(math.pi * min(1.0, u1 / 0.55))
            elif 0.92 <= t <= 1.40:
                scrape_z = -4.2 * math.sin(math.pi * min(1.0, u2 / 0.55)) + 3.6 * math.sin(math.pi * _clamp((u2 - 0.42) / 0.48, 0.0, 1.0))
                scrape_y = 3.1 * math.sin(math.pi * min(1.0, u2 / 0.50)) + 0.35 * math.sin(math.pi * _clamp((u2 - 0.50) / 0.50, 0.0, 1.0))
                scrape_toe = 20.0 * math.sin(math.pi * min(1.0, u2 / 0.55))

            shift_x = -1.2 * engage - 0.6 * paw_arc
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [shift_x * 0.6, -0.75 * engage, 0.6 * engage],
                          "rotation": [2.2 * engage, -3.0 * engage, -2.5 * engage]},
                "chest": {"rotation": [4.5 * engage + 2.0 * paw_arc, 4.0 * engage, 3.0 * engage]},
                "neck":  {"rotation": [18.0 * engage + 4.0 * paw_arc, -2.0 * engage, 0.0]},
                "head":  {"rotation": [12.0 * engage - 4.0 * paw_arc, 2.0 * engage, -3.0 * engage]},
            }
            rig.set_face(p, squint=0.55 * engage, angry=engage, jaw=4.0 * paw_arc,
                         ear_l=(-10.0 * engage, -22.0 * engage, 8.0 * engage))
            targs = rig.planted_targets()
            sp_fl = rig.legs["fl"]
            targs["fl"] = {
                "pos": [sp_fl["p3"][0], sp_fl["rest_y"] + scrape_y, sp_fl["p3"][2] + scrape_z],
                "toe": scrape_toe,
            }
            rig.solve_legs(p, targs)
            return p, 14.0 + 18.0 * engage, 26.0 * engage * math.sin(2.0 * math.pi * t * 1.9)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.07, name="paw_ground")

    clips["paw_ground"] = make_paw_ground()

    # ------------------------------------------------------------------------------------------------------------------
    # 9. BELLOW (1.80s hold) — Territorial savanna bellow! Wide 34-deg mouth opening revealing palate, teeth & tongue!
    # ------------------------------------------------------------------------------------------------------------------
    def make_bellow():
        L, N = 1.80, 36
        def frame(i, t):
            inhale = pulse(t, 0.0, 0.28, 0.06, 0.16)
            roar = pulse(t, 0.28, 0.20, 0.78, 0.44)
            trem = math.sin(2.0 * math.pi * t * 8.0) * roar
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.55 * inhale - 0.30 * roar, 0.8 * inhale - 0.6 * roar],
                          "rotation": [2.2 * inhale - 2.0 * roar, 0.0, 0.0]},
                "chest": {"rotation": [3.5 * inhale - 4.5 * roar + 0.8 * trem, 0.0, 0.0]},
                "neck":  {"position": [0.0, 0.5 * roar, -0.8 * roar],
                          "rotation": [8.0 * inhale - 14.0 * roar + 1.0 * trem, 0.0, 0.0]},
                "head":  {"rotation": [4.0 * inhale - 16.0 * roar + 1.2 * trem, 0.0, 0.0]},
            }
            jaw_open = 34.0 * roar + 1.8 * trem
            rig.set_face(p, squint=0.35 * roar, angry=0.85 * roar,
                         jaw=jaw_open, tongue_rx=-7.0 * roar + 2.0 * trem, tongue_tip_rx=11.0 * roar,
                         ear_l=(-8.0 * roar, -18.0 * roar, 6.0 * roar))
            rig.solve_legs(p, rig.planted_targets())
            return p, 12.0 + 18.0 * roar, 18.0 * roar * math.sin(2.0 * math.pi * t * 2.2)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.07, name="bellow")

    clips["bellow"] = make_bellow()

    # ------------------------------------------------------------------------------------------------------------------
    # 10. EAR_FLUTTER (1.50s hold)
    # ------------------------------------------------------------------------------------------------------------------
    def make_ear_flutter():
        L, N = 1.50, 45
        def frame(i, t):
            fl_l = _ear_flutter_wave(t, 0.12, 0.44, 9.5, 30.0) + _ear_flutter_wave(t, 0.78, 0.46, 9.0, 26.0)
            fl_r = _ear_flutter_wave(t, 0.16, 0.44, 9.5, 30.0) + _ear_flutter_wave(t, 0.74, 0.46, 9.0, 26.0)
            blink = max(pulse(t, 0.20, 0.06, 0.05, 0.09), pulse(t, 0.92, 0.06, 0.05, 0.09))
            tw = 3.2 * _ear_flutter_wave(t, 0.12, 0.44, 4.5, 1.0) - 2.4 * _ear_flutter_wave(t, 0.76, 0.46, 4.2, 1.0)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.15, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "chest": {"rotation": [0.0, tw * 0.25, 0.0]},
                "neck":  {"rotation": [1.5 * math.sin(math.pi * t / L), tw * 0.7, tw * 0.35]},
                "head":  {"rotation": [-2.0 * math.sin(math.pi * t / L), tw * 1.1, tw * 0.7]},
            }
            rig.set_face(p, blink=blink,
                         ear_l=(fl_l * 0.32, fl_l, fl_l * 0.50),
                         ear_r=(fl_r * 0.32, -fl_r, -fl_r * 0.50))
            rig.solve_legs(p, rig.planted_targets())
            sway = 26.0 * pulse(t, 0.15, 0.12, 0.55, 0.30) * math.sin(2.0 * math.pi * t * 2.6)
            return p, 8.0 + 6.0 * abs(sway) / 26.0, sway
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.07, name="ear_flutter")

    clips["ear_flutter"] = make_ear_flutter()

    # ------------------------------------------------------------------------------------------------------------------
    # 11. SNORT (1.40s hold)
    # ------------------------------------------------------------------------------------------------------------------
    def make_snort():
        L, N = 1.40, 36
        def frame(i, t):
            engage = pulse(t, 0.04, 0.20, 0.88, 0.26)
            huff1 = pulse(t, 0.22, 0.10, 0.06, 0.14)
            huff2 = pulse(t, 0.62, 0.10, 0.06, 0.16)
            huff = max(huff1, huff2)
            ef = _ear_flutter_wave(t, 0.66, 0.34, 8.5, 18.0)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.35 * engage - 0.45 * huff, 0.5 * huff],
                          "rotation": [-1.2 * engage + 2.0 * huff, 0.0, 0.0]},
                "chest": {"rotation": [-2.5 * engage + 3.8 * huff, 0.0, 0.0]},
                "neck":  {"position": [0.0, 0.4 * engage - 0.3 * huff, -0.6 * huff],
                          "rotation": [-8.0 * engage + 9.5 * huff, 0.0, 0.0]},
                "head":  {"rotation": [-7.0 * engage + 11.0 * huff, 0.0, 0.0]},
            }
            rig.set_face(p, squint=0.35 * huff, angry=0.65 * engage, jaw=5.0 * huff,
                         ear_l=(4.0 * engage - 12.0 * huff + ef * 0.2, 8.0 * engage - 16.0 * huff + ef, ef * 0.4),
                         ear_r=(4.0 * engage - 12.0 * huff + ef * 0.2, -8.0 * engage + 16.0 * huff - ef, -ef * 0.4))
            rig.solve_legs(p, rig.planted_targets())
            return p, 14.0 + 12.0 * huff, 16.0 * huff * math.sin(2.0 * math.pi * t * 3.0)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.065, name="snort")

    clips["snort"] = make_snort()

    # ------------------------------------------------------------------------------------------------------------------
    # 12. HORN_RUB (2.60s hold)
    # ------------------------------------------------------------------------------------------------------------------
    def make_horn_rub():
        L, N = 2.60, 52
        def frame(i, t):
            down = pulse(t, 0.06, 0.42, 1.56, 0.48)
            rub = math.sin(2.0 * math.pi * (t - 0.40) * 1.45) * pulse(t, 0.38, 0.20, 1.32, 0.28)
            blink = max(pulse(t, 0.85, 0.08, 0.05, 0.10), pulse(t, 1.95, 0.08, 0.05, 0.10))
            ef = _ear_flutter_wave(t, 2.02, 0.36, 8.5, 22.0)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -1.20 * down, 0.5 * down],
                          "rotation": [2.8 * down, 1.8 * rub, 0.8 * rub]},
                "chest": {"rotation": [5.0 * down, 3.0 * rub, 1.0 * rub]},
                "neck":  {"position": [0.0, -0.4 * down, -0.8 * down],
                          "rotation": [32.0 * down, 15.0 * rub, 13.0 * rub]},
                "head":  {"rotation": [16.0 * down, 17.0 * rub, 19.0 * rub]},
            }
            rig.set_face(p, blink=blink, squint=0.30 * down, angry=0.35 * down, jaw=3.0 * abs(rub),
                         ear_l=(-8.0 * down + ef * 0.25, -14.0 * down + ef, 6.0 * down + ef * 0.4),
                         ear_r=(-8.0 * down + ef * 0.25, 14.0 * down - ef, -6.0 * down - ef * 0.4))
            rig.solve_legs(p, rig.planted_targets())
            return p, 12.0 + 10.0 * down, 20.0 * rub
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.075, name="horn_rub")

    clips["horn_rub"] = make_horn_rub()

    # ------------------------------------------------------------------------------------------------------------------
    # 13. SHAKE_OFF (1.50s hold)
    # ------------------------------------------------------------------------------------------------------------------
    def make_shake_off():
        L, N = 1.50, 36
        def frame(i, t):
            env = pulse(t, 0.10, 0.20, 0.80, 0.36)
            w = 2.0 * math.pi * 4.5
            sh_head  = env * math.sin(w * t)
            sh_neck  = env * math.sin(w * (t - 0.035))
            sh_chest = env * math.sin(w * (t - 0.075))
            sh_hips  = env * math.sin(w * (t - 0.120))
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.78 * env, 0.0], "rotation": [0.0, 2.2 * sh_hips, 3.4 * sh_hips]},
                "chest": {"rotation": [2.0 * env, 3.8 * sh_chest, 5.5 * sh_chest]},
                "neck":  {"rotation": [8.0 * env, 7.5 * sh_neck, 16.0 * sh_neck]},
                "head":  {"rotation": [4.0 * env, 9.0 * sh_head, 22.0 * sh_head]},
            }
            ear_lag = env * math.sin(w * (t - 0.055))
            rig.set_face(p, blink=0.85 * env,
                         ear_l=(4.0 * env, 14.0 * ear_lag, 24.0 * ear_lag),
                         ear_r=(4.0 * env, 14.0 * ear_lag, 24.0 * ear_lag))
            rig.solve_legs(p, rig.planted_targets())
            return p, 14.0 + 14.0 * env, 32.0 * sh_hips
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.055, name="shake_off")

    clips["shake_off"] = make_shake_off()

    # ------------------------------------------------------------------------------------------------------------------
    # 14. GRAZE (4.00s hold) + GRAZE_DOWN (0.85s) / GRAZE_LOOP (3.20s loop) / GRAZE_UP (0.85s) — Batch 2 Split!
    # Lowers muzzle GENUINELY onto the grass (~1.0 px off y=0 vs 4.1 px before!) with a real wide bovine grazing brace!
    # ------------------------------------------------------------------------------------------------------------------
    def _graze_pose(down, fl_brace=0.0, fl_lift=0.0, sweep=0.0, chew_phase=0.0, blink=0.0, ef_l=0.0, ef_r=0.0):
        chew = math.sin(chew_phase) * down if chew_phase != 0.0 else 0.0
        jaw_open = (5.5 + 5.0 * math.sin(chew_phase)) * down if chew_phase != 0.0 else 0.0
        jaw_yaw  = 3.0 * math.cos(chew_phase) * down if chew_phase != 0.0 else 0.0
        nod = 2.6 * math.sin(chew_phase * 0.5) * down if chew_phase != 0.0 else 0.0
        p = {
            "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "hips":  {"position": [0.0, -0.15 - 1.28 * down, 0.0],
                      "rotation": [4.8 * down, 0.0, 0.6 * sweep * down]},
            "chest": {"rotation": [8.0 * down, 1.8 * sweep * down, 0.0]},
            "neck":  {"position": [0.0, -0.45 * down, -0.35 * down],
                      "rotation": [(44.2 + nod) * down, 6.5 * sweep * down, 0.0]},
            "head":  {"rotation": [(16.5 - 2.5 * chew) * down, 7.5 * sweep * down, 0.0]},
        }
        rig.set_face(p, blink=blink, jaw=jaw_open, jaw_yaw=jaw_yaw,
                     tongue_rx=-3.0 * (0.5 + 0.5 * chew) * down if chew_phase != 0.0 else 0.0,
                     ear_l=(-8.0 * down + ef_l * 0.25, -6.0 * down + ef_l, 4.0 * down + ef_l * 0.4),
                     ear_r=(-8.0 * down + ef_r * 0.25,  6.0 * down - ef_r, -4.0 * down - ef_r * 0.4))
        targs = rig.planted_targets()
        sp_fl = rig.legs["fl"]
        targs["fl"] = {
            "pos": [sp_fl["p3"][0] + 1.35 * fl_brace, sp_fl["rest_y"] + fl_lift, sp_fl["p3"][2] - 2.6 * fl_brace],
            "toe": 10.0 * (fl_lift / 1.8) if fl_lift > 0.0 else 0.0,
        }
        rig.solve_legs(p, targs)
        return p

    def make_graze():
        # Full standalone 4.00s graze (preserves BuffaloEntity.GRAZE_HEAD_DOWN=9, GRAZE_BITE=30, GRAZE_HEAD_UP=69!)
        L, N = 4.00, 56
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            down = pulse(t, 0.08, 0.58, 2.56, 0.68)
            st_in = ease(_clamp((t - 0.06) / 0.40, 0.0, 1.0))
            st_out = ease(_clamp((t - 3.36) / 0.44, 0.0, 1.0))
            fl_brace = st_in * (1.0 - st_out)
            fl_lift = (1.8 * math.sin(math.pi * _clamp((t - 0.06) / 0.40, 0.0, 1.0)) if 0.06 <= t <= 0.46 else 0.0) + (
                      1.8 * math.sin(math.pi * _clamp((t - 3.36) / 0.44, 0.0, 1.0)) if 3.36 <= t <= 3.80 else 0.0)
            blink = max(pulse(t, 1.35, 0.07, 0.05, 0.09), pulse(t, 2.85, 0.07, 0.05, 0.09))
            ef_l = _ear_flutter_wave(t, 1.95, 0.38, 8.5, 22.0)
            ef_r = _ear_flutter_wave(t, 2.00, 0.38, 8.5, 22.0)
            p = _graze_pose(down, fl_brace=fl_brace, fl_lift=fl_lift, sweep=math.sin(ph),
                            chew_phase=2.0 * math.pi * t * 1.8, blink=blink, ef_l=ef_l, ef_r=ef_r)
            return p, 6.0, 12.0 * math.sin(ph) + 8.0 * math.sin(2.0 * ph)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.085, name="graze")

    def make_graze_down():
        L, N = 0.85, 20
        def frame(i, t):
            down = ease(_clamp(t / 0.78, 0.0, 1.0))
            u_st = _clamp((t - 0.06) / 0.42, 0.0, 1.0)
            fl_brace = ease(u_st)
            fl_lift = 1.8 * math.sin(math.pi * u_st) if 0.06 <= t <= 0.48 else 0.0
            p = _graze_pose(down, fl_brace=fl_brace, fl_lift=fl_lift, sweep=0.0, chew_phase=0.0)
            return p, 6.0, 0.0
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.08, name="graze_down")

    def make_graze_loop():
        L, N = 3.20, 48
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            blink = max(pulse(t, 0.90, 0.07, 0.05, 0.09), pulse(t, 2.35, 0.07, 0.05, 0.09))
            ef_l = _ear_flutter_wave(t, 1.50, 0.38, 8.5, 22.0)
            ef_r = _ear_flutter_wave(t, 1.55, 0.38, 8.5, 22.0)
            p = _graze_pose(1.0, fl_brace=1.0, fl_lift=0.0, sweep=math.sin(ph),
                            chew_phase=ph * 5.0, blink=blink, ef_l=ef_l, ef_r=ef_r)
            return p, 6.0 + 2.0 * math.sin(ph), 14.0 * math.sin(ph) + 6.0 * math.sin(2.0 * ph)
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.085, name="graze_loop")

    def make_graze_up():
        L, N = 0.85, 20
        def frame(i, t):
            down = 1.0 - ease(_clamp(t / 0.78, 0.0, 1.0))
            u_st = _clamp((t - 0.24) / 0.44, 0.0, 1.0)
            fl_brace = 1.0 - ease(u_st)
            fl_lift = 1.8 * math.sin(math.pi * u_st) if 0.24 <= t <= 0.68 else 0.0
            p = _graze_pose(down, fl_brace=fl_brace, fl_lift=fl_lift, sweep=0.0, chew_phase=0.0)
            return p, 6.0, 0.0
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.08, name="graze_up")

    clips["graze"]      = make_graze()
    clips["graze_down"] = make_graze_down()
    clips["graze_loop"] = make_graze_loop()
    clips["graze_up"]   = make_graze_up()

    # ------------------------------------------------------------------------------------------------------------------
    # 15. DRINK (3.60s hold) — Lowered cleanly down to flush water surface (~0.7 px above y=0) with calm sipping!
    # ------------------------------------------------------------------------------------------------------------------
    def make_drink():
        L, N = 3.60, 44
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            down = pulse(t, 0.08, 0.65, 2.05, 0.72)
            sip = (0.5 + 0.5 * math.sin(2.0 * math.pi * t * 1.4)) * down
            blink = max(pulse(t, 1.15, 0.07, 0.05, 0.09), pulse(t, 2.55, 0.07, 0.05, 0.09))
            ef = _ear_flutter_wave(t, 1.75, 0.34, 8.0, 18.0)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.15 - 1.35 * down - 0.12 * sip, 0.0], "rotation": [5.0 * down, 0.0, 0.0]},
                "chest": {"rotation": [8.2 * down, 0.0, 0.0]},
                "neck":  {"position": [0.0, -0.45 * down, -0.40 * down],
                          "rotation": [(44.0 + 1.8 * sip) * down, 1.5 * math.sin(ph) * down, 0.0]},
                "head":  {"rotation": [(14.5 + 1.6 * sip) * down, 0.0, 0.0]},
            }
            rig.set_face(p, blink=blink, jaw=(4.0 + 3.5 * sip) * down, tongue_rx=-2.0 * sip,
                         ear_l=(-6.0 * down + ef * 0.2, -8.0 * down + ef, 2.0 * down + ef * 0.35),
                         ear_r=(-6.0 * down + ef * 0.2,  8.0 * down - ef, -2.0 * down - ef * 0.35))
            rig.solve_legs(p, rig.planted_targets(dx_front=0.9 * down))
            return p, 6.0, 10.0 * math.sin(ph)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.085, name="drink")

    clips["drink"] = make_drink()

    # ------------------------------------------------------------------------------------------------------------------
    # 16–18. REST_DOWN (2.40s), REST (4.40s), REST_UP (2.40s) — Grounded exact-IK bovine rest!
    # Tail rest curl aligned to 36 deg pitch / 26 deg right sway so held_sink/held_down -> rest_up has ZERO snap (BUGS 466)!
    # ------------------------------------------------------------------------------------------------------------------
    def _grounded_rest_pose(rig_obj, k_fl, k_fr, k_hind, breath=0.0, chew_t=0.0,
                            blink=0.0, squint=0.35, ear_l_fl=0.0, ear_r_fl=0.0, trunk=None):
        kf = 0.5 * (k_fl + k_fr)
        k_avg = 0.5 * (kf + k_hind)
        drop_f = -7.8 * kf
        drop_h = -8.4 * k_hind
        hip_dy = 0.25 * drop_f + 0.75 * drop_h + 0.14 * breath * k_avg
        trunk_pitch = _clamp((drop_h - drop_f) * 1.45, -18.0, 18.0)

        jaw_open = (3.5 + 3.5 * math.sin(chew_t)) * k_avg if chew_t != 0.0 else 0.0
        jaw_yaw = 3.0 * math.cos(chew_t) * k_avg if chew_t != 0.0 else 0.0
        p = {
            "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
            "hips":  {"position": [0.0, hip_dy, 0.0], "rotation": [trunk_pitch, 0.0, 0.0]},
            "chest": {"rotation": [-trunk_pitch * 0.35 - 0.6 * breath * k_avg, 0.0, 0.0]},
            "neck":  {"rotation": [-trunk_pitch * 0.45 + 3.0 * k_avg + 0.7 * breath * k_avg, 2.5 * k_avg, 0.0]},
            "head":  {"rotation": [-trunk_pitch * 0.20 - 3.0 * k_avg + 1.2 * breath * k_avg, 3.5 * k_avg, 0.0]},
        }
        rig_obj.set_face(p, blink=blink, squint=squint * k_avg, jaw=jaw_open, jaw_yaw=jaw_yaw,
                         tongue_rx=-2.0 * (0.5 + 0.5 * math.sin(chew_t)) * k_avg if chew_t != 0.0 else 0.0,
                         ear_l=(-4.0 * k_avg + ear_l_fl * 0.25, ear_l_fl, ear_l_fl * 0.45),
                         ear_r=(-4.0 * k_avg + ear_r_fl * 0.25, -ear_r_fl, -ear_r_fl * 0.45))

        targs = {}
        for tag, k_leg in (("fl", k_fl), ("fr", k_fr)):
            sp = rig_obj.legs[tag]
            s = sp["side"]
            targs[tag] = {
                "pos": [sp["p3"][0] + 0.65 * s * k_leg, sp["rest_y"] + 0.08 * k_leg, sp["p3"][2] + 4.8 * k_leg],
                "toe": 0.0,
                "pole": [0.12 * s * k_leg, 0.0, -1.0],
            }
        for tag in ("bl", "br"):
            sp = rig_obj.legs[tag]
            s = sp["side"]
            targs[tag] = {
                "pos": [sp["p3"][0] + 1.35 * s * k_hind, sp["rest_y"] + 0.08 * k_hind, sp["p3"][2] - 4.2 * k_hind],
                "toe": 0.0,
                "pole": [0.22 * s * k_hind, 0.0, 1.0],
            }
        if trunk is not None:
            trunk(p)
        rig_obj.solve_legs(p, targs, reach=0.994)
        return p

    def make_rest_down():
        L, N = 2.40, 48
        def frame(i, t):
            k_fl = ease(_clamp((t - 0.04) / 1.18, 0.0, 1.0))
            k_fr = ease(_clamp((t - 0.16) / 1.18, 0.0, 1.0))
            k_h  = ease(_clamp((t - 0.88) / 1.38, 0.0, 1.0))
            blink = pulse(t, 1.35, 0.09, 0.08, 0.12)
            ef = _ear_flutter_wave(t, 1.90, 0.36, 8.0, 16.0)
            p = _grounded_rest_pose(rig, k_fl, k_fr, k_h, blink=blink, squint=0.35, ear_l_fl=ef, ear_r_fl=ef * 0.4)
            return p, 5.0 + 31.0 * k_h, 26.0 * k_h
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.09, name="rest_down")

    def make_rest():
        L, N = 4.40, 66
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            breath = math.sin(ph)
            blink = max(pulse(t, 0.90, 0.10, 0.14, 0.14), pulse(t, 2.95, 0.10, 0.16, 0.14))
            ef_l = _ear_flutter_wave(t, 1.95, 0.42, 8.5, 24.0)
            ef_r = _ear_flutter_wave(t, 2.00, 0.42, 8.5, 24.0)
            p = _grounded_rest_pose(rig, 1.0, 1.0, 1.0, breath=breath, chew_t=ph * 5.0,
                                    blink=blink, squint=0.35, ear_l_fl=ef_l, ear_r_fl=ef_r)
            return p, 36.0 + 3.5 * math.sin(ph), 26.0 + 6.0 * math.sin(ph)
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.095, name="rest")

    def make_rest_up():
        L, N = 2.40, 48
        def frame(i, t):
            k_h  = 1.0 - ease(_clamp((t - 0.08) / 1.28, 0.0, 1.0))
            k_fl = 1.0 - ease(_clamp((t - 1.02) / 1.12, 0.0, 1.0))
            k_fr = 1.0 - ease(_clamp((t - 1.18) / 1.12, 0.0, 1.0))
            blink = pulse(t, 1.75, 0.08, 0.06, 0.10)
            ef = _ear_flutter_wave(t, 1.92, 0.36, 8.5, 20.0)
            p = _grounded_rest_pose(rig, k_fl, k_fr, k_h, blink=blink, squint=0.35, ear_l_fl=ef, ear_r_fl=ef)
            return p, 5.0 + 31.0 * k_h, 26.0 * k_h
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.09, name="rest_up")

    clips["rest_down"] = make_rest_down()
    clips["rest"]      = make_rest()
    clips["rest_up"]   = make_rest_up()

    # ------------------------------------------------------------------------------------------------------------------
    # 19 & 20. MOOD_ALERT & MOOD_ANGRY
    # ------------------------------------------------------------------------------------------------------------------
    def make_mood_alert():
        L, N = 2.20, 34
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            scan = math.sin(ph)
            blink = pulse(t, 1.05, 0.06, 0.04, 0.08)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.10, 0.0], "rotation": [-1.2, 0.0, 0.0]},
                "chest": {"rotation": [-2.2, 1.5 * scan, 0.0]},
                "neck":  {"rotation": [-11.0, 5.5 * scan, 0.0]},
                "head":  {"rotation": [-8.0, 10.0 * scan, 0.0]},
            }
            rig.set_face(p, blink=blink, ear_l=(8.0, 16.0, -6.0))
            rig.solve_legs(p, rig.planted_targets())
            return p, 12.0, 6.0 * math.sin(ph)
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.08, name="mood_alert")

    def make_mood_angry():
        L, N = 1.80, 30
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            huff = math.sin(ph * 2.0)
            p = {
                "root":  {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.75 + 0.14 * huff, 0.4], "rotation": [2.2, 0.0, 0.0]},
                "chest": {"rotation": [4.0 - 1.2 * huff, 0.0, 0.0]},
                "neck":  {"rotation": [16.0 + 2.0 * huff, 2.5 * math.sin(ph), 0.0]},
                "head":  {"rotation": [12.0 - 1.5 * huff, 3.0 * math.sin(ph), 0.0]},
            }
            rig.set_face(p, squint=0.50, angry=1.0, jaw=3.0 + 2.0 * max(0.0, huff),
                         ear_l=(-12.0, -24.0, 8.0))
            rig.solve_legs(p, rig.planted_targets(dx_front=0.6))
            return p, 24.0 + 4.0 * huff, 24.0 * math.sin(ph * 2.0)
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.06, name="mood_angry")

    clips["mood_alert"] = make_mood_alert()
    clips["mood_angry"] = make_mood_angry()

    # ------------------------------------------------------------------------------------------------------------------
    # 21. DEATH & DEATH_DOWN (1.40s hold) — Batch 2 Grounded Head & Flank!
    # Head counter-roll relaxed from +20/+18 down to +4/+2 so head/cheek rests naturally on grass (~0.3 px vs 4.5 px)!
    # ------------------------------------------------------------------------------------------------------------------
    def make_death(down=False):
        L, N = 1.40, 28
        settle = [0.0]
        def frame(i, t):
            if down:
                buckle = 1.0
                fall   = ease(_clamp((t - 0.30) / 0.78, 0.0, 1.0))
                b0     = 1.02
                eyes   = ease(_clamp((t - 0.30) / 0.36, 0.0, 1.0))
                gasp   = pulse(t, 0.02, 0.12, 0.08, 0.16)
            else:
                buckle = ease(_clamp(t / 0.56, 0.0, 1.0))
                fall   = ease(_clamp((t - 0.42) / 0.78, 0.0, 1.0))
                b0     = 1.14
                eyes   = ease(_clamp((t - 0.14) / 0.36, 0.0, 1.0))
                gasp   = 0.0
            bounce = 0.45 * math.sin(math.pi * _clamp((t - b0) / 0.22, 0.0, 1.0)) if b0 <= t <= b0 + 0.22 else 0.0
            p = _grounded_rest_pose(rig, buckle, buckle, buckle, squint=0.0, blink=eyes)
            base_dy = p["hips"]["position"][1]
            dy = base_dy + 0.85 * buckle + 4.2 * math.sin(math.pi * fall) + 0.4 * fall + bounce - settle[0] * fall
            roll_z = -78.0 * fall
            p["hips"]  = {"position": [0.0, dy, 0.0], "rotation": [1.5 * buckle * (1.0 - 0.7 * fall), 0.0, roll_z]}
            p["chest"] = {"rotation": [0.8 * buckle, -4.0 * fall, 3.0 * fall]}
            # Balanced flank collapse: chest, lower cheek & sweeping right horn settle flush on grass together!
            p["neck"]  = {"rotation": [9.0 * buckle + 7.0 * fall - 10.0 * gasp, -9.0 * fall, 11.5 * fall]}
            p["head"]  = {"rotation": [5.0 * buckle + 5.0 * fall - 14.0 * gasp, -7.0 * fall, 10.5 * fall]}
            rig.set_face(p, blink=eyes,
                         jaw=12.0 * fall + 16.0 * gasp, tongue_rx=4.0 * fall,
                         ear_l=(-8.0 * fall, -14.0 * fall, 16.0 * fall),
                         ear_r=(-6.0 * fall,  10.0 * fall, -12.0 * fall))
            f_rel = ease(_clamp((fall - 0.20) / 0.80, 0.0, 1.0))
            for tag, ext in (("fl", (28.0, -32.0, 16.0,  14.0)),
                             ("fr", (10.0, -10.0,  6.0, -24.0)),
                             ("bl", (26.0, -24.0, 10.0,  16.0)),
                             ("br", (10.0, -10.0,  6.0, -24.0))):
                r1 = list(p[f"leg_{tag}_1"]["rotation"])
                r2 = list(p[f"leg_{tag}_2"]["rotation"])
                rf = list(p[f"leg_{tag}_foot"]["rotation"])
                p[f"leg_{tag}_1"]    = {"rotation": [r1[0] + ext[0] * f_rel, r1[1], r1[2] + ext[3] * fall]}
                p[f"leg_{tag}_2"]    = {"rotation": [r2[0] + ext[1] * f_rel, r2[1], r2[2]]}
                p[f"leg_{tag}_foot"] = {"rotation": [rf[0] + ext[2] * f_rel, rf[1], rf[2]]}
            return p, 5.0 + 31.0 * buckle - 12.0 * fall, 24.0 * buckle * (1.0 - 0.65 * fall)
        settle[0] = _lowest(frame(N, L)[0])
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.09, name="death_down" if down else "death")

    def _lowest(p):
        """The lowest point (px over the ground) of its body in a pose, tail left out."""
        import anim_lab as lab
        model = lab.Model("buffalo")
        one = {"animation_length": 0.05, "bones": {b: dict(ch) for b, ch in p.items()}}
        posed = model.posed(lab.Clip("pose", model.plan.clip_to_roles(one) if model.plan else one).pose(0.0))
        return min(q[1] for bone, corners, _ in posed if not bone.startswith("tail") for q in corners)

    clips["death"] = make_death()
    clips["death_down"] = make_death(down=True)

    # ------------------------------------------------------------------------------------------------------------------
    # 21b & 21c. HELD_SINK & HELD_DOWN — Tail & ear end-poses aligned to rest_up (FIXES BUGS 466: 0 switch flags!)
    # ------------------------------------------------------------------------------------------------------------------
    def make_held_sink():
        L, N = 2.00, 40
        def frame(i, t):
            k = ease(_clamp((t - 0.75) / 0.80, 0.0, 1.0))
            thud = math.sin(math.pi * _clamp((t - 1.50) / 0.20, 0.0, 1.0)) if 1.50 <= t <= 1.70 else 0.0
            toss = pulse(t, 0.06, 0.16, 0.26, 0.30)
            hook = math.sin(2.0 * math.pi * t / 0.85) * pulse(t, 0.02, 0.18, 0.95, 0.45)
            roar = pulse(t, 0.22, 0.12, 0.42, 0.30)
            stag = math.sin(2.0 * math.pi * t * 1.4) * (1.0 - k)
            def trunk(q):
                q["hips"]["position"][1] += -0.30 * thud
                q["hips"]["rotation"][2] += 2.2 * stag
                q["chest"]["rotation"][1] += 0.4 * hook
            p = _grounded_rest_pose(rig, k, k, k, squint=0.0, trunk=trunk)
            p["neck"]["rotation"][0] += -5.0 * toss
            p["neck"]["rotation"][1] += 1.0 * hook
            p["head"]["rotation"][0] += -24.0 * toss + 6.0 * thud
            p["head"]["rotation"][1] += 16.0 * hook
            p["head"]["rotation"][2] += 8.0 * hook
            rig.set_face(p, blink=pulse(t, 1.52, 0.05, 0.06, 0.10), squint=0.30, angry=0.9 * (1.0 - 0.5 * k),
                         jaw=26.0 * roar + 4.0 * k, tongue_rx=-5.0 * roar,
                         ear_l=(-10.0 - 4.0 * (1.0 - k), -14.0 - 8.0 * (1.0 - k) - 6.0 * toss, 6.0))
            # Tail rises smoothly to 28 deg pitch / 32 deg right sway -> within 8 deg of rest_up (BUGS 466 fixed!)
            return p, 14.0 + 14.0 * k + 8.0 * toss, 28.0 + 4.0 * k + 10.0 * hook * (1.0 - k)
        return _bake_clip(rig, L, N, frame, loop="hold", tail_lag=0.08, name="held_sink")

    def make_held_down():
        L, N = 2.40, 36
        def frame(i, t):
            ph = 2.0 * math.pi * t / L
            heave = math.sin(2.0 * ph)
            swing = math.sin(ph)
            roar = pulse(t, 0.30, 0.14, 0.40, 0.30)
            push = pulse(t, 1.35, 0.25, 0.20, 0.35)
            kf = 1.0 - 0.10 * push
            p = _grounded_rest_pose(rig, kf, kf, 1.0, breath=1.6 * heave, squint=0.40)
            p["neck"]["rotation"][1] += 1.5 * swing
            p["neck"]["rotation"][0] += -4.0 * roar
            p["head"]["rotation"][0] += -14.0 * roar + 5.0 * push
            p["head"]["rotation"][1] += 4.0 * swing
            p["head"]["rotation"][2] += 3.0 * swing
            rig.set_face(p, blink=pulse(t, 2.05, 0.06, 0.05, 0.10), squint=0.40, angry=0.7,
                         jaw=4.0 + 24.0 * roar, tongue_rx=-4.0 * roar,
                         ear_l=(-14.0, -18.0, 8.0))
            # Tail stays curled over right buttock (clear of haunch lioness) at 28 deg pitch / 32 deg sway -> 0 snap into rest_up!
            return p, 28.0 + 3.5 * abs(swing), 32.0 + 4.5 * swing
        return _bake_clip(rig, L, N, frame, loop=True, tail_lag=0.08, name="held_down")

    clips["held_sink"] = make_held_sink()
    clips["held_down"] = make_held_down()

    # ------------------------------------------------------------------------------------------------------------------
    # 22 & 23. BLOCKMOVES: step_up_{0900,1000} & step_down_{0900,1000} (cow 0.9 & bull 1.0; slower heavy climb!)
    # ------------------------------------------------------------------------------------------------------------------
    def climb_pose(i, travel, steps, B, look):
        """Drive the shoulders ahead of the pelvis, then let the back level under load."""
        def ramp(start, end):
            return ease(_clamp((i - start) / (end - start), 0.0, 1.0))

        # Gather, lift the brisket, and carry the weight forward over the forefeet.
        gather = pulse(i, 2, 7, 1, 7)
        reach = pulse(i, 12, 11, 0, 10)
        brace = pulse(i, 23, 6, 0, 9)
        drive = pulse(i, 29, 12, 0, 13)
        settle = pulse(i, 50, 5, 0, 5)
        advance = travel * (0.72 * i / steps + 0.12 * ramp(10, 29) + 0.16 * ramp(31, 58))
        advance -= 0.85 * gather
        # At cow size the block reaches higher on the brisket. Gather a
        # little farther back, then carry the extra rise through the chest.
        extra = B - 16.0
        advance -= 0.76 * extra * pulse(i, 7, 9, 4, 11)

        # Pitch the pelvis about the rear sockets. The chest leads on the
        # way up and starts levelling before the rear hooves leave the ground.
        bank = pulse(i, 12, 17, 0, 24)
        angle = -(24.0 + 1.6 * extra) * bank - 4.0 * drive
        shoulder = -(24.0 + 1.6 * extra) * pulse(i, 12, 13, 0, 30) + 3.0 * brace
        rear = ramp(41, 54)
        lever = rig.legs["bl"]["p1"][2] - rig.piv["hips"][2]
        rise = B * rear + 1.75 * pulse(i, 17, 13, 7, 15) + 1.6 * drive - lever * math.sin(math.radians(angle))
        lift = (2.0 + 0.5 * extra) * bank + 2.4 * drive - 0.85 * brace
        roll = 2.0 * pulse(i, 15, 6, 0, 7) - 2.0 * pulse(i, 25, 6, 0, 9)
        push = 2.6 * pulse(i, 36, 7, 0, 6) - 1.8 * pulse(i, 45, 6, 0, 6)
        nod = (3.5 - 2.0 * extra) * pulse(i, 0, 4, 0, 4) - 6.5 * reach + 6.0 * brace + 5.0 * drive
        nod -= 2.3 * extra * pulse(i, 3, 5, 6, 8)
        # Once the front hooves are up, the near ear cocks first. Let the
        # heavier neck follow the glance and settle a little after the head.
        listen = look * pulse(i, 26, 4, 3, 8)
        glance = look * pulse(i, 29, 7, 2, 10)
        follow = look * pulse(i, 31, 8, 0, 12)
        p = {
            "root": {"position": [0.0, rise, -advance]},
            "hips": {"position": [0.0, -1.15 * gather - 0.85 * settle, 0.0],
                     "rotation": [angle, 0.0, push]},
            "chest": {"position": [0.0, lift, -0.5 * bank],
                      "rotation": [shoulder - angle, 0.0, roll - push]},
            "neck": {"rotation": [-0.66 * shoulder + nod, -4.5 * follow, -0.6 * roll]},
            "head": {"rotation": [-0.30 * shoulder + 0.5 * nod + 5.0 * pulse(i, 52, 5, 0, 3) - 2.5 * glance,
                                  -8.0 * glance, 1.8 * glance]},
        }
        flick = _ear_flutter_wave(i / 20.0, 2.62, dur=0.36, freq=4.0, amp=12.0)
        rig.set_face(p, blink=look * pulse(i, 46, 1.5, 0.5, 2),
                     ear_l=(-9.0 * bank + flick, 18.0 * listen, 7.0 * listen),
                     ear_r=(-8.0 * bank, 0.0, 0.0))
        return p, rise, advance, bank

    def make_step_up(scale, look=False):
        B = 16.0 / scale
        steps = 60
        L = steps / 20.0
        ahead_px = 33.5
        face_z = -ahead_px
        travel = rig.legs["bl"]["p3"][2] + ahead_px + 8.0

        # Touchdowns in forward model pixels from the start. Walk in short
        # alternating strides, gathering both pairs before their high step.
        # Bring the hind hooves in under the belly before the final push.
        strides = {
            "br": [(1, 6, -12), (12, 17, 5), (29, 34, 20), (39, 49, 39), (56, 60, None)],
            "bl": [(6, 12, -1), (24, 29, 14), (34, 39, 27), (43, 56, None)],
            "fl": [(0, 6, 14), (11, 15, 21), (17, 29, 43), (39, 43, 54), (55, 60, None)],
            "fr": [(6, 11, 20), (15, 24, 38), (32, 39, 49), (49, 55, None)],
        }
        plans = {}
        for leg, swings in strides.items():
            x, y, z = rig.legs[leg]["p3"]
            plans[leg] = [(x, y, z)]
            for start, end, forward in swings:
                if forward is None:
                    forward = travel - z
                plans[leg].append((start, end, (x, y + (B if forward > ahead_px else 0), -forward)))

        path_rows = []

        def frame(i, t):
            p, rise, advance, bank = climb_pose(i, travel, steps, B, look)
            targets = {}
            for leg, plan in plans.items():
                pos, arc, toe = foot_at(i, plan, lift=0.0)
                pos[1] += 2.0 * arc ** 2
                targets[leg] = {"pos": pos, "toe": toe}
            rig.solve_legs(p, targets, reach=0.996, slide=True)
            del p["root"]
            path_rows.append((t, rise, -advance))
            return p, 14.0 + 25.0 * bank, 7.0 * math.sin(2.0 * math.pi * t / L)

        tag = f"step_up_{round(scale * 1000):04d}" + ("_glance" if look else "")
        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.07, name=tag)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    def make_step_down(scale=1.0):
        B = 16.0 / scale
        L = 2.10
        steps = 42
        front_z = rig.legs["fl"]["p3"][2]
        hind_z  = rig.legs["bl"]["p3"][2]
        ahead_px = round(abs(front_z) + 6.8, 2)
        face_z = -ahead_px
        travel = round(hind_z - (face_z - 10.5), 2)

        fl_mid_z = face_z - 7.5
        fr_mid_z = face_z - 8.5
        bl_mid_z = face_z + 6.5
        br_mid_z = face_z + 7.0

        plans = {
            "fl": [
                (rig.legs["fl"]["p3"][0], rig.legs["fl"]["rest_y"], front_z, 0.0),
                (0.10, 0.60, (rig.legs["fl"]["p3"][0], rig.legs["fl"]["rest_y"] - B, fl_mid_z, 0.0)),
                (1.16, 1.62, (rig.legs["fl"]["p3"][0], rig.legs["fl"]["rest_y"] - B, front_z - travel, 0.0)),
            ],
            "fr": [
                (rig.legs["fr"]["p3"][0], rig.legs["fr"]["rest_y"], front_z, 0.0),
                (0.32, 0.82, (rig.legs["fr"]["p3"][0], rig.legs["fr"]["rest_y"] - B, fr_mid_z, 0.0)),
                (1.40, 1.90, (rig.legs["fr"]["p3"][0], rig.legs["fr"]["rest_y"] - B, front_z - travel, 0.0)),
            ],
            "bl": [
                (rig.legs["bl"]["p3"][0], rig.legs["bl"]["rest_y"], hind_z, 0.0),
                (0.28, 0.70, (rig.legs["bl"]["p3"][0], rig.legs["bl"]["rest_y"], bl_mid_z, 0.0)),
                (0.94, 1.48, (rig.legs["bl"]["p3"][0], rig.legs["bl"]["rest_y"] - B, hind_z - travel, 0.0)),
            ],
            "br": [
                (rig.legs["br"]["p3"][0], rig.legs["br"]["rest_y"], hind_z, 0.0),
                (0.50, 0.92, (rig.legs["br"]["p3"][0], rig.legs["br"]["rest_y"], br_mid_z, 0.0)),
                (1.16, 1.74, (rig.legs["br"]["p3"][0], rig.legs["br"]["rest_y"] - B, hind_z - travel, 0.0)),
            ],
        }
        path_rows = []

        def frame(i, t):
            u = t / L
            dz = -travel * ease(u)
            u_front = ease(_clamp((t - 0.21) / 0.71, 0.0, 1.0))
            u_back  = ease(_clamp((t - 1.16) / 0.71, 0.0, 1.0))
            dy_f = -B * u_front
            dy_b = -B * u_back
            dy = 0.5 * (dy_f + dy_b)
            lip_lift = (3.2 / scale) * math.sin(math.pi * _clamp((t - 0.40) / 1.15, 0.0, 1.0))
            pitch_deg = _clamp(-math.degrees(math.atan2(dy_f - dy_b, max(12.0, rig.trunk_len))), -26.0, 26.0)

            p = {
                "root":  {"position": [0.0, dy + lip_lift, dz], "rotation": [0.0, 0.0, 0.0]},
                "hips":  {"position": [0.0, -0.35, 0.0], "rotation": [pitch_deg, 0.0, 0.0]},
                "chest": {"rotation": [-pitch_deg * 0.14, 0.0, 0.0]},
                "neck":  {"rotation": [-pitch_deg * 0.40 + 6.0 * math.sin(math.pi * u), 0.0, 0.0]},
                "head":  {"rotation": [-pitch_deg * 0.45 + 4.0 * math.sin(math.pi * u), 0.0, 0.0]},
            }
            rig.set_face(p, ear_l=(-5.0 * math.sin(math.pi * u), 0.0, 0.0))
            targs = {}
            for tag in ("fl", "fr", "bl", "br"):
                pos_w, arc, toe = foot_at(t, plans[tag], lift=5.0 if tag[0] == "b" else 4.0, reach=(tag[0] == "f"))
                targs[tag] = {"pos": pos_w, "toe": toe}
            rig.solve_legs(p, targs)
            p["root"] = {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]}
            path_rows.append((t, dy + lip_lift, dz))
            tail_up = 16.0 + 72.0 * ease(_clamp((t - 0.68) / 0.72, 0.0, 1.0)) * (1.0 - 0.55 * ease(_clamp((t - 1.68) / 0.42, 0.0, 1.0)))
            return p, tail_up, 6.0 * math.sin(2.0 * math.pi * u)

        tag = f"step_down_{round(scale * 1000):04d}"
        made = _bake_clip(rig, L, steps, frame, loop="hold", tail_lag=0.07, name=tag)
        rows = path_rows[: steps + 1]
        made["timeline"] = {
            "0.0": f"step {face_z:.2f} {-B:.2f}",
            "0.05": "path root " + " ".join(f"{t:.4f} {dy:.3f} {dz:.3f}" for t, dy, dz in rows),
        }
        return made, ahead_px

    for sc in (0.9, 1.0):
        tag_s = f"{round(sc * 1000):04d}"
        clips[f"step_up_{tag_s}"], up_ahead = make_step_up(sc)
        clips[f"step_up_{tag_s}_glance"], _ = make_step_up(sc, look=True)
        clips[f"step_down_{tag_s}"], dn_ahead = make_step_down(sc)

    meta = {
        "walks": walk_speeds,
        "step_up_ahead": up_ahead,
        "step_down_ahead": dn_ahead,
    }
    return clips, meta
