"""African Cheetah vs. Impala — Speed-Adaptable Claws-Forward Hunting Leap & Takedown Duets.

Three synchronized two-animal hunting duets authored in one shared Stage Frame (tools/duets.py;
16 px = 1 block, +x stage left, +y up, -z stage forward), with intros that adapt seamlessly to
every non-casual pursuit speed:

  1. cheetah_hunt_sprint  (Full 70 mph Pursuit — entry: cheetah `sprint` vs impala `gallop`)
     Zero wind-up! Launches directly out of full double-suspension rotary sprint into a long,
     low-slung rocket-flat claws-forward leap, hooks the impala's left haunch with flared 1.72x
     cleats & hooked inner dewclaw, whips the rudder tail sideways, sends the impala tumbling
     onto its left side, skids to a stop on the safe dorsal side, pins the shoulder & clamps the
     throat with all 4 curved fangs!

  2. cheetah_hunt_canter  (Mid-Speed Pursuit — entry: cheetah `canter` / `trot` vs impala `trot`)
     Surging acceleration bound straight out of canter/trot as the impala bolts from trot into
     gallop -> spring-loaded claws-forward leap -> dewclaw trip -> tumble & throat pin!

  3. cheetah_hunt_stalk   (Close-Range Ambush — entry: cheetah `stalk` vs impala `idle` / `graze_loop`)
     Low stealth stalk -> deep coiled ambush spring crouch right as the impala snaps its head up
     in alarm and bolts -> steep explosive claws-forward ambush leap -> dewclaw trip -> tumble & pin!

All 3 duets end seamlessly in cheetah `idle` (alert savanna scan after kill) and impala `death`
(lying on its left side, hooves away from the cheetah).

Run:
    python tools/cheetah_impala_duet.py          # bake all 3 duets into drafts/savanna + preview bundle
    python tools/clip_check.py cheetah --duet    # full offline engine check (0 flags target!)
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import cheetah_anims as ca  # noqa: E402
import impala_anims as ia  # noqa: E402
from model_parts import clip, euler, mat_mul, mat_vec, vadd, vsub  # noqa: E402
from motion_kit import ease, pulse, secondary_lag, stage_note  # noqa: E402

SIZE_A = 0.90  # Cheetah drawn scale (stage px per cheetah model px)
SIZE_B = 1.00  # Impala drawn scale (stage px per impala model px)

LEN = 7.50     # Total duet length (s) -> 150 game ticks at 20 tps (includes full 5.0s neck-bite struggle hold!)
STEPS = 150    # 1 keyframe per game tick (0.05 s) for razor-sharp sync!


def _clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else (hi if v > hi else v)


def _ss(a, b, t):
    if b <= a:
        return 1.0 if t >= b else 0.0
    return ease(_clamp((t - a) / (b - a), 0.0, 1.0))


def _lerp(a, b, w):
    return a + (b - a) * w


def _lerp_ang(a, b, w):
    d = (b - a + 180.0) % 360.0 - 180.0
    return a + d * w


def _sample_clip_pose(anim_dict, t, bone_names):
    """Sample any Bedrock/GeckoLib animation dict cleanly at time t -> {bone: {rotation/position/scale}}."""
    L = float(anim_dict.get("animation_length", 1.0))
    loop = anim_dict.get("loop", False)
    if loop is True and L > 1e-6:
        tt = t % L
    else:
        tt = _clamp(t, 0.0, L)

    bones_data = anim_dict.get("bones", {})
    out = {}
    for bn in bone_names:
        chans = bones_data.get(bn)
        if not chans:
            continue
        entry = {}
        for ch in ("rotation", "position", "scale"):
            ks = chans.get(ch)
            if not ks:
                continue
            pts = sorted((float(k), v) for k, v in ks.items())
            if tt <= pts[0][0]:
                entry[ch] = list(pts[0][1])
            elif tt >= pts[-1][0]:
                entry[ch] = list(pts[-1][1])
            else:
                for i in range(1, len(pts)):
                    if tt <= pts[i][0]:
                        t0, v0 = pts[i - 1]
                        t1, v1 = pts[i]
                        f = (tt - t0) / max(1e-6, t1 - t0)
                        entry[ch] = [v0[k] + (v1[k] - v0[k]) * f for k in range(3)]
                        break
        if entry:
            out[bn] = entry
    return out


def _mix_pose(p, q, w, all_bones):
    """Smoothly blend two full bone-pose dicts (shortest angular arc on rotation, linear on position/scale)."""
    if w <= 1e-5:
        return {bn: {ch: list(v) for ch, v in chs.items()} for bn, chs in p.items()}
    if w >= 1.0 - 1e-5:
        return {bn: {ch: list(v) for ch, v in chs.items()} for bn, chs in q.items()}
    out = {}
    for bn in all_bones:
        a = p.get(bn)
        b = q.get(bn)
        if not a and not b:
            continue
        a = a or {}
        b = b or {}
        e = {}
        for ch, rest in (("rotation", (0.0, 0.0, 0.0)), ("position", (0.0, 0.0, 0.0)), ("scale", (1.0, 1.0, 1.0))):
            if ch in a or ch in b:
                va = a.get(ch, rest)
                vb = b.get(ch, rest)
                if ch == "rotation":
                    e[ch] = [_lerp_ang(va[k], vb[k], w) for k in range(3)]
                else:
                    e[ch] = [va[k] + (vb[k] - va[k]) * w for k in range(3)]
        out[bn] = e
    return out


def _add_rot(pose, bn, dr):
    cur = list(pose.get(bn, {}).get("rotation", (0.0, 0.0, 0.0)))
    pose.setdefault(bn, {})["rotation"] = [cur[k] + dr[k] for k in range(3)]


def _stage_to_local(stage_pt, sx, sz, syaw_deg, scale):
    """Convert a stage-space 3D point [x, y, z] into an actor's local model coordinates."""
    dx = stage_pt[0] - sx
    dz = stage_pt[2] - sz
    r = math.radians(syaw_deg)
    c, s = math.cos(r), math.sin(r)
    # Forward transform: wx = sx + (c*lx - s*lz)*scale, wz = sz + (s*lx + c*lz)*scale  (since +yaw rotates -Z toward +X!)
    # Wait: verify! At yaw=+90, -Z=(0,-1) -> wx = -s*(-1) = +1 (+X stage left)! YES!
    lx = ( c * dx + s * dz) / scale
    lz = (-s * dx + c * dz) / scale
    ly = stage_pt[1] / scale
    return [lx, ly, lz]


def _local_to_stage(loc_pt, sx, sz, syaw_deg, scale):
    """Convert an actor's local model coordinates [lx, ly, lz] into stage-space [x, y, z]."""
    r = math.radians(syaw_deg)
    c, s = math.cos(r), math.sin(r)
    lx, ly, lz = loc_pt[0] * scale, loc_pt[1] * scale, loc_pt[2] * scale
    return [sx + c * lx - s * lz, ly, sz + s * lx + c * lz]


# ==============================================================================
# SPEED-ADAPTABLE PURSUIT CONFIGURATIONS (3 Non-Casual Hunting Modes!)
# ==============================================================================
MODES = {
    "sprint": {
        "duet_name": "cheetah_hunt_sprint",
        "clip_a": "duet_hunt_sprint_a",
        "clip_b": "duet_cheetah_sprint_b",
        "about": "Full 70 mph rotary-sprint pursuit -> angled two-paw claws-forward leap, dewclaw trip, tumble & 5-second fangs-locked neck suffocation hold through impala struggle.",
        "entry_clip_a": "sprint",
        "entry_clip_b": "gallop",
        "t_launch": 0.44,       # Immediate launch straight out of sprint hind-drive (zero pause!)
        "t_hit":    0.96,       # Mid-air angled two-paw dewclaw swipe connects with fleeing impala's flank!
        "t_land":   1.24,       # Cheetah lands cleanly on +X dorsal side & pivots in
        "t_down":   1.48,       # Impala finishes tumbling onto its left side
        "t_pin":    1.78,       # Cheetah pins shoulder & clamps 4 curved fangs HARD onto impala's throat!
        "t_rel":    6.80,       # Full ~5.0s suffocation clamp as impala struggles & goes limp -> release & scan!
        "v_a0":     78.9,
        "v_b0":     64.0,
        "z_b_start": 34.0,
        "z_a_start": 62.0,
        "leap_arc_y": 4.2,
        "skid_b":   0.42,
        "x_a_chase": 10.6,
    },
    "canter": {
        "duet_name": "cheetah_hunt_canter",
        "clip_a": "duet_hunt_canter_a",
        "clip_b": "duet_cheetah_canter_b",
        "about": "Mid-speed canter/trot pursuit -> surging acceleration bound into angled claws-forward leap, dewclaw trip, tumble & 5-second fangs-locked neck hold.",
        "entry_clip_a": ["canter", "trot"],
        "entry_clip_b": "trot",
        "t_launch": 0.56,
        "t_hit":    1.08,
        "t_land":   1.36,
        "t_down":   1.58,
        "t_pin":    1.88,
        "t_rel":    6.88,       # Full 5.0s suffocation hold!
        "v_a0":     53.9,
        "v_b0":     40.0,
        "z_b_start": 26.0,
        "z_a_start": 53.0,
        "leap_arc_y": 5.0,
        "skid_b":   0.40,
        "x_a_chase": 10.6,
    },
    "stalk": {
        "duet_name": "cheetah_hunt_stalk",
        "clip_a": "duet_hunt_stalk_a",
        "clip_b": "duet_cheetah_stalk_b",
        "about": "Stealth stalk ambush -> deep coiled spring burst as impala bolts -> steep angled claws-forward ambush leap, dewclaw trip, tumble & 5-second fangs-locked neck hold.",
        "entry_clip_a": "stalk",
        "entry_clip_b": "idle",
        "t_launch": 0.62,
        "t_hit":    1.14,
        "t_land":   1.42,
        "t_down":   1.64,
        "t_pin":    1.94,
        "t_rel":    6.92,       # Full ~5.0s suffocation hold!
        "v_a0":     9.7,
        "v_b0":     0.0,
        "z_b_start": 10.0,
        "z_a_start": 38.0,
        "leap_arc_y": 6.0,
        "skid_b":   0.38,
        "x_a_chase": 10.6,
    },
}


def _build_stage_paths(cfg, mode_key):
    """Build exact continuous, velocity-matched stage paths (x, z, yaw) for Partner A (Cheetah) & Partner B (Impala)."""
    tl = cfg["t_launch"]
    th = cfg["t_hit"]
    tld = cfg["t_land"]
    tpin = cfg["t_pin"]
    skid = cfg["skid_b"]
    zb0 = cfg["z_b_start"]
    za0 = cfg["z_a_start"]

    # --- Partner B (Impala) Z trajectory: exact gait-matched ground speed (0.00 hoof slide!) -> tumble skid ---
    def b_z(t):
        if mode_key == "sprint":
            v = cfg["v_b0"]
            if t <= th:
                return zb0 - v * t
            z_hit = zb0 - v * th
            u = min(t - th, skid)
            return z_hit - (v * u - 0.5 * v * u * u / skid)
        elif mode_key == "canter":
            # Holds exact trot speed (40.0 px/s) through trot intro, then accelerates to gallop (64.0 px/s) cleanly!
            t_sw = 0.50
            v0, v1 = 40.0, 64.0
            if t <= t_sw:
                return zb0 - v0 * t
            z_sw = zb0 - v0 * t_sw
            if t <= th:
                return z_sw - v1 * (t - t_sw)
            z_hit = z_sw - v1 * (th - t_sw)
            u = min(t - th, skid)
            return z_hit - (v1 * u - 0.5 * v1 * u * u / skid)
        else:
            # Stalk ambush: stands still 0..0.34s -> bolts cleanly into gallop!
            t_bolt = 0.34
            v_top = 46.0
            if t <= t_bolt:
                return zb0
            if t <= th:
                dur = th - t_bolt
                u = t - t_bolt
                dist = 0.5 * v_top * u * u / dur
                return zb0 - dist
            dist_h = 0.5 * v_top * (th - t_bolt)
            z_hit = zb0 - dist_h
            u = min(t - th, skid)
            return z_hit - (v_top * u - 0.5 * v_top * u * u / skid)

    z_b_hit = b_z(th)
    z_b_stop = b_z(LEN)

    def b_path(t):
        bx = -0.6 * _ss(th, th + skid, t)
        return bx, b_z(t), 0.0

    # --- Partner A (Cheetah) trajectory: angled strongly INWARD (-24 deg!) so BOTH front paws & claws drive into Impala's flank! ---
    # Starting from x_a_chase=+10.6 and angling sharply inward (-24 deg) at x_a_hit=+13.6, z_a_hit=z_b_hit+19.2:
    #   * Outstretched right & left claws (`claws_fr` & `claws_fl`) BOTH converge right onto Impala's left flank/hip!
    #   * Cheetah's body drives diagonally into the interception while keeping hard torso cutting clean (<= 1.0 px)!
    z_a_hit = z_b_hit + 19.2
    z_a_pin = z_b_stop - 5.2
    x_a_chase = cfg["x_a_chase"]
    x_a_hit   = 16.4
    x_a_pin   = 17.8

    if mode_key == "sprint":
        z_a_launch = za0 - cfg["v_a0"] * tl
    elif mode_key == "canter":
        z_a_launch = za0 - cfg["v_a0"] * tl
    else:
        z_a_launch = za0 - (cfg["v_a0"] * 0.30 + 5.2)

    def a_path(t):
        if t <= tl:
            if mode_key in ("sprint", "canter"):
                az = za0 - cfg["v_a0"] * t
            else:
                if t <= 0.30:
                    az = za0 - cfg["v_a0"] * t
                else:
                    az = (za0 - cfg["v_a0"] * 0.30) - 5.2 * _ss(0.30, tl, t)
        elif t <= th:
            u = (t - tl) / (th - tl)
            az = _lerp(z_a_launch, z_a_hit, u)
        elif t <= tld + 0.16:
            w = _ss(th, tld + 0.16, t)
            w_skid = 1.0 - (1.0 - w) ** 1.65
            az = _lerp(z_a_hit, z_a_pin, w_skid)
        else:
            az = z_a_pin

        if t <= tl:
            ax = x_a_chase
        elif t <= th:
            ax = _lerp(x_a_chase, x_a_hit, _ss(tl, th, t))
        elif t <= tld + 0.18:
            # Swing smoothly WIDE on +X immediately after dewclaw strike so Cheetah passes cleanly outside falling Impala's torso & ears!
            w_out = _ss(th, tld + 0.18, t) ** 0.65
            ax = _lerp(x_a_hit, x_a_pin, w_out)
        else:
            ax = x_a_pin

        if t <= tl:
            ayaw = -4.0 * _ss(max(0.0, tl - 0.16), tl, t)
        elif t <= th:
            # Strong predatory inward interception angle (-26 deg) driving BOTH clawed paws straight onto the impala's flank!
            ayaw = _lerp(-4.0, -26.0, _ss(tl, th, t))
        elif t <= tld + 0.18:
            ayaw = _lerp(-26.0, -84.0, _ss(th + 0.04, tld + 0.18, t))
        else:
            ayaw = -84.0

        return ax, az, ayaw

    return a_path, b_path


def _build_duet_pair(mode_key, rig_a, rig_b, cheetah_anims_all, impala_anims_all):
    """Generate synchronized (clip_a, clip_b, duet_spec) for one pursuit speed mode."""
    cfg = MODES[mode_key]
    a_path, b_path = _build_stage_paths(cfg, mode_key)
    tl, th, tld, td, tpin, trel = (
        cfg["t_launch"], cfg["t_hit"], cfg["t_land"], cfg["t_down"], cfg["t_pin"], cfg["t_rel"]
    )
    a_bones = list(rig_a.by_name.keys())
    b_bones = list(rig_b.by_name.keys())

    # Cache key reference clips for bit-exact entry & exit seams!
    c_idle0  = _sample_clip_pose(cheetah_anims_all["idle"], 0.0, a_bones)
    i_death_len = float(impala_anims_all["death"]["animation_length"])
    i_death_end = _sample_clip_pose(impala_anims_all["death"], i_death_len, b_bones)
    i_idle0  = _sample_clip_pose(impala_anims_all["idle"], 0.0, b_bones)

    # ==========================================================================
    # PARTNER B: IMPALA POSE EVALUATOR (Pursuit -> Dewclaw Trip -> Tumble -> Kick -> Limp Death!)
    # ==========================================================================
    def impala_pose_at(t):
        # 1. Pre-hit pursuit intro adapted to speed mode!
        if mode_key == "sprint":
            run_p = _sample_clip_pose(impala_anims_all["gallop"], t, b_bones)
        elif mode_key == "canter":
            # Exact trot (0..0.46s) matching 40.0 px/s -> crisp transition to gallop (0.46..0.60s) matching 64.0 px/s!
            tr_p = _sample_clip_pose(impala_anims_all["trot"], t, b_bones)
            ga_p = _sample_clip_pose(impala_anims_all["gallop"], max(0.0, t - 0.44), b_bones)
            run_p = _mix_pose(tr_p, ga_p, _ss(0.46, 0.62, t), b_bones)
        else:
            # Stalk ambush: stands calm (idle) 0..0.24s -> snaps head up in alarm -> bolts into gallop!
            if t < 0.24:
                run_p = _sample_clip_pose(impala_anims_all["idle"], t, b_bones)
            else:
                al_p = _sample_clip_pose(impala_anims_all["snort_alarm"], min(0.45, (t - 0.24) * 1.4), b_bones)
                ga_p = _sample_clip_pose(impala_anims_all["gallop"], max(0.0, t - 0.34), b_bones)
                run_p = _mix_pose(
                    _mix_pose(i_idle0, al_p, _ss(0.24, 0.36, t), b_bones),
                    ga_p, _ss(0.38, 0.68, t), b_bones,
                )

        if t <= th:
            # Glance ears nervously back right before impact!
            panic = _ss(max(0.0, th - 0.28), th, t)
            if panic > 1e-3:
                _add_rot(run_p, "ear_l", [-22.0 * panic, -18.0 * panic, 0.0])
                _add_rot(run_p, "ear_r", [-22.0 * panic,  18.0 * panic, 0.0])
                _add_rot(run_p, "tail_base", [26.0 * panic, 0.0, 0.0])
            return run_p

        # 2. Post-hit: dewclaw trip destabilization -> roll onto left side -> 2 weakening kicks -> exact death end pose!
        # Freeze stride pose at hit moment and blend smoothly into tumbled lying pose
        hit_p = impala_pose_at(th) if t > th else run_p  # safe: th branch returns immediately above
        fall_w = _ss(th, td, t)
        limp_w = _ss(trel - 0.32, trel + 0.12, t)

        # Start from exact death end pose (left side on ground, rz=+86, root_y=-9.4), add 5-second progressive struggle!
        down_p = {bn: {ch: list(v) for ch, v in chs.items()} for bn, chs in i_death_end.items()}

        # 5-Second Progressive Struggle Choreography (5 weakening kicks + thrashing legs & gasping neck -> stillness!):
        #   Fierce initial kicks as cheetah clamps trachea, fading steadily until impala goes completely limp ~0.35s before release!
        limp_w = _ss(trel - 0.85, trel - 0.20, t)
        alive = 1.0 - limp_w
        kicks_spec = (
            (tpin + 0.30, 1.00, 0.42),   # Kick 1: explosive panic thrash right after jaws clamp neck!
            (tpin + 1.15, 0.90, 0.46),   # Kick 2: fierce double-kick bicycle struggle!
            (tpin + 2.15, 0.72, 0.48),   # Kick 3: heavy straining kick as air runs out
            (tpin + 3.20, 0.48, 0.44),   # Kick 4: weakening exhausted kick
            (tpin + 4.15, 0.24, 0.36),   # Kick 5: final faint shudder before going limp!
        )
        kick = sum(pulse(t, tk, 0.10, 0.08, dur - 0.18) * amp for tk, amp, dur in kicks_spec) * alive
        # Secondary frantic leg-paddling ripple during the active struggle window
        paddle_env = _ss(tpin - 0.05, tpin + 0.25, t) * alive
        paddle = math.sin(2.0 * math.pi * (t - tpin) * 2.15) * (0.45 + 0.55 * (1.0 - _ss(tpin, trel - 0.8, t))) * paddle_env
        thrash = _ss(th, th + 0.18, t) * alive

        # Upper right hind leg (`hr`) & front right leg (`fr`) kick wildly outward/backward (toward -X, AWAY from cheetah!)
        _add_rot(down_p, "leg_hr_thigh",  [52.0 * kick + 18.0 * paddle, 0.0, -16.0 * kick])
        _add_rot(down_p, "leg_hr_gaskin", [-38.0 * kick - 12.0 * paddle, 0.0, 0.0])
        _add_rot(down_p, "leg_hr_cannon", [32.0 * kick + 10.0 * paddle, 0.0, 0.0])
        _add_rot(down_p, "leg_fr_upper",  [-38.0 * kick - 16.0 * paddle, 0.0, -12.0 * kick])
        _add_rot(down_p, "leg_fr_fore",   [28.0 * kick + 12.0 * paddle, 0.0, 0.0])
        _add_rot(down_p, "leg_fr_cannon", [-18.0 * kick, 0.0, 0.0])
        # Grounded lower legs twitch lightly (stays cleanly above ground!)
        _add_rot(down_p, "leg_hl_thigh",  [14.0 * kick - 6.0 * paddle, 0.0, 0.0])
        _add_rot(down_p, "leg_fl_upper",  [-4.0 * kick + 3.0 * paddle, 0.0, 0.0])
        # Subtle breathing/heaving chest & hip strain (keeps waist safe from clipping cheetah!)
        _add_rot(down_p, "chest", [4.0 * kick, 0.0, -3.0 * kick])
        _add_rot(down_p, "hips",  [-5.0 * kick, 0.0, -3.0 * kick])
        _add_rot(down_p, "tail_base", [22.0 * kick + 8.0 * paddle, 0.0, 0.0])
        # Head & neck strain weakly against the cheetah's locked throat grip, mouth gasping open!
        neck_strain = (12.0 * pulse(t, th, 0.14, 0.18, 0.30) + 9.0 * kick + 3.0 * paddle) * alive
        _add_rot(down_p, "neck_base", [-neck_strain * 0.55, 0.0, -5.0 * thrash])
        _add_rot(down_p, "neck_mid",  [-neck_strain * 0.45, 0.0, -4.0 * thrash])
        _add_rot(down_p, "head", [-8.0 * thrash - 6.0 * kick, 0.0, -6.0 * thrash])
        down_p["jaw"] = {"rotation": [round((10.0 * thrash + 14.0 * kick) * alive, 3), 0.0, 0.0]}
        _add_rot(down_p, "ear_l", [-24.0 * alive, 0.0, 0.0])
        _add_rot(down_p, "ear_r", [-24.0 * alive, 0.0, 0.0])

        # Mid-tumble buckling impulse (right after dewclaw snag: tripped IMMEDIATELY off hooves -> zero sliding hoof!)
        tumble_mid = math.sin(math.pi * fall_w) ** 0.50
        p = _mix_pose(hit_p, down_p, fall_w, b_bones)
        if tumble_mid > 1e-3:
            _add_rot(p, "hips", [-18.0 * tumble_mid, -10.0 * tumble_mid, 14.0 * tumble_mid])
            _add_rot(p, "leg_hl_thigh", [42.0 * tumble_mid, 0.0, 14.0 * tumble_mid])
            _add_rot(p, "leg_hr_thigh", [-28.0 * tumble_mid, 0.0, -14.0 * tumble_mid])
            _add_rot(p, "leg_fl_upper", [-30.0 * tumble_mid, 0.0, 0.0])
            _add_rot(p, "leg_fl_fore",  [44.0 * tumble_mid, 0.0, 0.0])
            _add_rot(p, "leg_fr_upper", [-22.0 * tumble_mid, 0.0, 0.0])
            _add_rot(p, "neck_base", [-14.0 * tumble_mid, 0.0, 0.0])
            cur_rp = list(p.get("root", {}).get("position", (0.0, 0.0, 0.0)))
            cur_rp[1] += 4.5 * tumble_mid
            p.setdefault("root", {})["position"] = cur_rp
        return p

    # Pre-bake all Impala frames first so Cheetah can query Impala's EXACT live posed shoulder & neck in stage space!
    times = [LEN * k / STEPS for k in range(STEPS + 1)]
    b_frames = [impala_pose_at(t) for t in times]

    def impala_stage_pt(k, bone_name, local_offset=(0.0, 0.0, 0.0)):
        """Exact stage-space 3D coordinate of a point on the posed Impala at frame k!"""
        pose_b = b_frames[k]
        p_w, r_w = rig_b.bone_world(pose_b, bone_name)
        q = vadd(p_w, mat_vec(r_w, list(local_offset)))
        bx, bz, byaw = b_path(times[k])
        return _local_to_stage(q, bx, bz, byaw, SIZE_B)

    # ==========================================================================
    # PARTNER A: CHEETAH POSE EVALUATOR (Speed-Adapted Intro -> Claws-Forward Leap -> Dewclaw Swipe -> Skid & Throat Pin!)
    # ==========================================================================
    def cheetah_pose_at(k):
        t = times[k]
        ax, az, ayaw = a_path(t)

        # 1. Speed-adapted pursuit intro pose (bit-exact entry seam at t=0.00!)
        if mode_key == "sprint":
            intro_p = _sample_clip_pose(cheetah_anims_all["sprint"], t, a_bones)
        elif mode_key == "canter":
            intro_p = _sample_clip_pose(cheetah_anims_all["canter"], t * (1.0 + 0.15 * _clamp(t / tl)), a_bones)
        else:
            # Stalk creep -> coiled ambush wind-up right before explosive launch!
            st_p = _sample_clip_pose(cheetah_anims_all["stalk"], t, a_bones)
            coil_w = _ss(0.24, tl - 0.06, t)
            if coil_w > 1e-3:
                # Deep ambush crouch: hips drop low, shoulders compress, head laser-locked, claws flare 1.72x!
                crouch_p = {
                    "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                    "body": {"position": [0.0, -4.4, 0.0], "rotation": [8.0, 0.0, 0.0]},
                    "waist": {"rotation": [8.0, 0.0, 0.0]},
                    "chest": {"rotation": [8.0, 0.0, 0.0]},
                    "hips": {"rotation": [-18.0, 0.0, 0.0]},
                    "neck_base": {"rotation": [24.0, 0.0, 0.0]},
                    "neck_upper": {"rotation": [12.0, 0.0, 0.0]},
                }
                rig_a.set_gyro_head(crouch_p, target_pitch=-2.0)
                rig_a.set_face(crouch_p, brow_drop=0.09, brow_tilt=7.0, ear_back=22.0, ear_out=10.0, jaw=8.0)
                rig_a.apply_tail(crouch_p, 28.0, [0.0] * 6, [0.0] * 6)
                rig_a.solve_legs(crouch_p, {
                    "fl": {"pos": [rig_a.fore["fl"]["rest_x"], rig_a.fore["fl"]["rest_y"], rig_a.fore["fl"]["rest_z"] - 1.2]},
                    "fr": {"pos": [rig_a.fore["fr"]["rest_x"], rig_a.fore["fr"]["rest_y"], rig_a.fore["fr"]["rest_z"] - 1.2]},
                    "bl": {"pos": [rig_a.hind["bl"]["rest_x"], rig_a.hind["bl"]["rest_y"], rig_a.hind["bl"]["rest_z"] - 1.6], "hock": 44.0},
                    "br": {"pos": [rig_a.hind["br"]["rest_x"], rig_a.hind["br"]["rest_y"], rig_a.hind["br"]["rest_z"] - 1.6], "hock": 44.0},
                })
                rig_a.set_claws(crouch_p, fl=1.0, fr=1.0, bl=1.0, br=1.0)
                intro_p = _mix_pose(st_p, crouch_p, coil_w, a_bones)
            else:
                intro_p = st_p

        if t <= tl - 0.10:
            # Ramp claws up to full traction flare as launch approaches!
            c_ramp = _ss(max(0.0, tl - 0.30), tl, t)
            if mode_key == "sprint":
                rig_a.set_claws(intro_p, fl=0.9 + 0.1 * c_ramp, fr=0.9 + 0.1 * c_ramp, bl=1.0, br=1.0)
            elif mode_key == "canter":
                rig_a.set_claws(intro_p, fl=0.65 + 0.35 * c_ramp, fr=0.65 + 0.35 * c_ramp, bl=0.75 + 0.25 * c_ramp, br=0.75 + 0.25 * c_ramp)
            return intro_p

        # 2. ICONIC CLAWS-FORWARD HUNTING LEAP & DEWCLAW SWIPE (tl - 0.10 .. tld + 0.12)
        def leap_pose():
            u = _clamp((t - tl) / max(1e-5, tld - tl), 0.0, 1.0)
            u_hit = (th - tl) / max(1e-5, tld - tl)
            arc = math.sin(math.pi * u) ** 0.80
            # Ballistic height arc (keeps ALL claws cleanly above Y=0 throughout entire flight & landing!)
            by = 0.8 + cfg["leap_arc_y"] * arc

            pitch = -12.0 * math.sin(math.pi * _clamp(u * 1.25, 0.0, 1.0)) + 2.0 * _ss(u_hit + 0.10, 1.0, u)
            ext   = math.sin(math.pi * _clamp(u / 0.90, 0.0, 1.0))
            coil_land = _ss(u_hit + 0.14, 1.0, u)
            # Peak right-paw reach happens RIGHT AT t_hit (zero pullback before impact -> razor-close dewclaw contact!)
            reach_hit = pulse(t, th - 0.14, 0.14, 0.06, 0.14)
            swipe_post = pulse(t, th + 0.04, 0.08, 0.06, 0.14)

            # GeckoLib local +ry rotates -Z toward -X (INWARD toward Impala's flank!)
            yaw_aim = 8.0 * reach_hit + 4.0 * ext

            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, by, 0.0], "rotation": [pitch, 0.0, 4.0 * reach_hit]},
                "waist": {"rotation": [-5.0 * ext + 6.0 * coil_land, yaw_aim * 0.45, 0.0]},
                "chest": {"rotation": [-8.0 * ext + 6.0 * coil_land, yaw_aim * 0.55, 3.0 * reach_hit]},
                "hips":  {"rotation": [12.0 * ext - 10.0 * coil_land, -yaw_aim * 0.40, 0.0]},
            }
            p["neck_base"]  = {"rotation": [14.0 - 8.0 * ext + 4.0 * coil_land, yaw_aim * 0.45, 0.0]}
            p["neck_upper"] = {"rotation": [6.0 - 4.0 * ext, yaw_aim * 0.30, 0.0]}
            rig_a.set_gyro_head(p, target_pitch=-2.0 + 3.0 * reach_hit, target_yaw=yaw_aim * 0.25)

            # PREDATOR FACE: ears pinned flat back, brows furrowed fierce, jaws snapping open 46 deg flashing ALL 4 CURVED FANGS!!
            jaw_w = 18.0 * ext + 28.0 * reach_hit
            rig_a.set_face(p, brow_drop=0.09, brow_tilt=7.5, ear_back=24.0, ear_out=10.0, jaw=jaw_w, tongue=5.0 * reach_hit)

            # HEAVY 6-BONE RUDDER TAIL WHIPS DRAMATICALLY SIDEWAYS mid-air to steer & absorb rotational torque!!
            tail_whip = -38.0 * math.sin(math.pi * _clamp((u - 0.10) / 0.85, 0.0, 1.0)) - 16.0 * reach_hit
            t_yaw = [tail_whip * (0.28 + 0.16 * i) for i in range(6)]
            t_pitch = [-4.0 * ext + 4.0 * coil_land] * 6
            rig_a.apply_tail(p, 16.0 + 8.0 * ext, t_yaw, t_pitch)

            # FRONT LEGS — BOTH PAWS & CLAWS CONVERGING FIERCELY ONTO IMPALA'S FLANK & HIP SURFACE!
            fr_r1 = -74.0 * ext - 10.0 * reach_hit + 14.0 * swipe_post - 22.0 * coil_land
            fr_r2 =  14.0 * ext - 22.0 * swipe_post - 42.0 * coil_land
            fr_ry =  -8.0 * reach_hit
            fr_rz =   2.0 * reach_hit
            fr_paw = [16.0 * ext + 14.0 * reach_hit, 4.0 * ext, 24.0 * ext + 10.0 * reach_hit]

            fl_r1 = -72.0 * ext -  8.0 * reach_hit - 22.0 * coil_land
            fl_r2 =  14.0 * ext - 12.0 * swipe_post - 42.0 * coil_land
            fl_ry =  14.0 * reach_hit   # Left paw hooks INWARD onto the Impala's waist/flank right beside the right paw!
            fl_paw = [16.0 * ext + 10.0 * reach_hit, 8.0 * reach_hit, -20.0 * ext]

            # HIND LEGS — FULL STRAIGHT-BACK ROCKET LAUNCH SUSTAINED THROUGH STRIKE (`t_hit`) -> TUCK FOR LANDING!
            h_ext  = math.sin(math.pi * _clamp(u / 0.82, 0.0, 1.0))
            h_tuck = _ss(0.68, 1.0, u)
            bl_r1 =  74.0 * h_ext - 30.0 * h_tuck
            bl_r2 = -58.0 * h_ext + 24.0 * h_tuck
            bl_r3 =  46.0 * h_ext - 16.0 * h_tuck
            br_r1 =  70.0 * h_ext - 26.0 * h_tuck
            br_r2 = -54.0 * h_ext + 20.0 * h_tuck
            br_r3 =  42.0 * h_ext - 14.0 * h_tuck

            p["leg_fr_1"]   = {"rotation": [fr_r1, fr_ry, fr_rz], "position": [0.0, -0.15 * ext, -1.35 * ext]}
            p["leg_fr_2"]   = {"rotation": [fr_r2, 0.0, 0.0]}
            p["leg_fr_paw"] = {"rotation": fr_paw}
            p["leg_fl_1"]   = {"rotation": [fl_r1, fl_ry, 6.0 * ext], "position": [0.0, -0.15 * ext, -1.15 * ext]}
            p["leg_fl_2"]   = {"rotation": [fl_r2, 0.0, 0.0]}
            p["leg_fl_paw"] = {"rotation": fl_paw}

            p["leg_bl_1"]   = {"rotation": [bl_r1, 0.0, 0.0], "position": [0.0, 0.0, 0.85 * h_ext - 0.70 * h_tuck]}
            p["leg_bl_2"]   = {"rotation": [bl_r2, 0.0, 0.0]}
            p["leg_bl_3"]   = {"rotation": [bl_r3, 0.0, 0.0]}
            p["leg_bl_paw"] = {"rotation": [16.0 * h_ext, 0.0, 0.0]}

            p["leg_br_1"]   = {"rotation": [br_r1, 0.0, 0.0], "position": [0.0, 0.0, 0.80 * h_ext - 0.60 * h_tuck]}
            p["leg_br_2"]   = {"rotation": [br_r2, 0.0, 0.0]}
            p["leg_br_3"]   = {"rotation": [br_r3, 0.0, 0.0]}
            p["leg_br_paw"] = {"rotation": [14.0 * h_ext, 0.0, 0.0]}

            rig_a.set_claws(p, fl=1.0, fr=1.0, bl=1.0, br=1.0)
            return p

        # 3. SKID-LANDING, 5-SECOND FANGS-LOCKED NECK BITE HOLD (HOLDING DOWN STRUGGLING IMPALA!) + SAVANNA SCAN (tld .. LEN)
        def pin_and_scan_pose():
            clamp_w = _ss(tpin - 0.22, tpin + 0.14, t) * (1.0 - _ss(trel - 0.12, trel + 0.36, t))
            brace_w = pulse(t, tld - 0.04, 0.12, 0.14, 0.24)
            scan_w  = _ss(trel + 0.06, trel + 0.36, t) * (1.0 - _ss(LEN - 0.22, LEN, t))
            step_lift = 1.6 * (1.0 - _ss(tld, tld + 0.20, t))

            # Reactive predator tug-of-war strain synced to the Impala's 5 weakening kicks!
            alive_b = 1.0 - _ss(trel - 0.85, trel - 0.20, t)
            kicks_spec = (
                (tpin + 0.30, 1.00, 0.42),
                (tpin + 1.15, 0.90, 0.46),
                (tpin + 2.15, 0.72, 0.48),
                (tpin + 3.20, 0.48, 0.44),
                (tpin + 4.15, 0.24, 0.36),
            )
            tug = sum(pulse(t, tk, 0.10, 0.08, dur - 0.18) * amp for tk, amp, dur in kicks_spec) * alive_b * clamp_w
            pant_breath = math.sin(2.0 * math.pi * t * 1.45) * 0.22 * clamp_w
            # Bite-down opening lunge right before clamping fangs shut onto the trachea!
            bite_open_in = pulse(t, tpin - 0.20, 0.12, 0.06, 0.14)

            imp_chest_st = impala_stage_pt(k, "chest", (0.0, 0.0, 0.0))
            chest_loc = _stage_to_local(imp_chest_st, ax, az, ayaw, SIZE_A)

            # Deep, heavy suffocation hold: Cheetah drops low & presses weight forward onto the Impala's neck/shoulder,
            # keeping jaws & 4 curved fangs clamped dead-center around neck_mid (Y~5.15) and cleanly above ground (Y>0)!
            by = -1.8 * brace_w - 2.6 * clamp_w - 0.25 * tug + pant_breath - 0.25 * (1.0 - clamp_w)
            body_p = -5.0 * brace_w + 8.5 * clamp_w + 1.8 * tug
            body_roll = 3.0 * tug * math.sin(t * 7.0)
            waist_p = 4.0 * brace_w + 3.5 * clamp_w + 1.5 * tug
            chest_p = -6.0 * brace_w + 6.5 * clamp_w + 1.8 * tug
            hips_p  = 8.0 * brace_w - 8.5 * clamp_w - 1.5 * tug

            scan_yaw = math.sin((t - trel) * 5.6) * 20.0 * scan_w
            tug_yaw  = math.sin(t * 9.0) * 3.5 * tug
            nb_p = -5.0 * brace_w + 26.0 * clamp_w + 2.0 * tug - 4.0 * scan_w
            nu_p =  3.0 * brace_w + 12.0 * clamp_w + 1.5 * tug - 2.0 * scan_w

            p = {
                "root": {"position": [0.0, 0.0, 0.0], "rotation": [0.0, 0.0, 0.0]},
                "body": {"position": [0.0, by, 0.0], "rotation": [body_p, 0.0, body_roll]},
                "waist": {"rotation": [waist_p, -tug_yaw * 0.4, 0.0]},
                "chest": {"rotation": [chest_p, scan_yaw * 0.15 + tug_yaw * 0.5, 0.0]},
                "hips":  {"rotation": [hips_p, 0.0, 0.0]},
                "neck_base":  {"rotation": [nb_p, scan_yaw * 0.42 + tug_yaw, 0.0]},
                "neck_upper": {"rotation": [nu_p, scan_yaw * 0.35 + tug_yaw * 0.5, 0.0]},
            }
            # Head stays locked fiercely DOWN onto the impala's throat, clenching through each kick, then lifts to scan!
            rig_a.set_gyro_head(
                p,
                target_pitch=18.0 * clamp_w + 3.0 * tug - 2.0 * scan_w,
                target_yaw=scan_yaw * 0.75 + tug_yaw * 0.6,
                target_roll=3.5 * tug,
            )

            # JAWS & 4 CURVED FANGS:
            #   - Snaps wide open (46 deg) right as it lunges down to bite the throat!
            #   - Clamps down firmly around the impala's trachea (24 deg locked bite, clenching tighter to 18 deg on every struggle kick!)
            #   - Releases cleanly once the impala stops moving!
            jaw_c = 44.0 * bite_open_in + (25.0 - 6.0 * tug) * clamp_w * (1.0 - 0.5 * bite_open_in) + 6.0 * brace_w
            rig_a.set_face(
                p,
                brow_drop=0.09 * (clamp_w + brace_w),
                brow_tilt=7.0 * (clamp_w + brace_w),
                ear_back=22.0 * (clamp_w + brace_w) + 6.0 * tug,
                ear_out=10.0 * clamp_w + 2.0,
                jaw=jaw_c,
                tongue=3.0 * clamp_w,
            )

            # Heavy counterbalance tail braces low & sways slightly with the struggle kicks, then lifts calmly on scan!
            t_lift = 10.0 + 34.0 * brace_w + 10.0 * clamp_w + 8.0 * tug
            t_yaw = [math.sin(t * 2.4 - i * 0.45) * (2.5 + 1.8 * i) + math.sin(t * 6.5 - i * 0.5) * 4.5 * tug for i in range(6)]
            rig_a.apply_tail(p, t_lift, t_yaw, [0.0] * 6)

            fl = rig_a.fore["fl"]
            fr = rig_a.fore["fr"]
            bl = rig_a.hind["bl"]
            br = rig_a.hind["br"]

            fl_rest = [fl["rest_x"], fl["rest_y"] + step_lift, fl["rest_z"] - 0.6 * brace_w]
            # Left forepaw presses firmly down onto the Impala's shoulder/chest (kept well below shoulder IK pole -> 0 snap!)
            fl_pin_tgt = [
                _clamp(chest_loc[0] - 0.2, fl["rest_x"] - 1.2, fl["rest_x"] + 2.4),
                _clamp(chest_loc[1] + 1.6 - 0.3 * tug, 4.2, 6.0),
                _clamp(chest_loc[2] + 1.4, fl["rest_z"] - 4.2, fl["rest_z"] - 1.4),
            ]
            fl_pos = [_lerp(fl_rest[i], fl_pin_tgt[i], clamp_w) for i in range(3)]

            targets = {
                "fl": {"pos": fl_pos, "toe": 18.0 * clamp_w + 6.0 * tug},
                "fr": {"pos": [fr["rest_x"], fr["rest_y"] + step_lift, fr["rest_z"] - 0.8 * brace_w], "toe": 0.0},
                "bl": {"pos": [bl["rest_x"], bl["rest_y"] + step_lift, bl["rest_z"] - 0.5 * brace_w], "hock": 18.0 + 20.0 * brace_w + 16.0 * clamp_w + 4.0 * tug},
                "br": {"pos": [br["rest_x"], br["rest_y"] + step_lift, br["rest_z"] - 0.5 * brace_w], "hock": 18.0 + 20.0 * brace_w + 16.0 * clamp_w + 4.0 * tug},
            }
            rig_a.solve_legs(p, targets)

            # Flared claws dig hard into the impala's shoulder (`fl`) & savanna dirt during the 5s hold, relaxing on release!
            c_pin = _clamp(brace_w + 0.92 * clamp_w + 0.08 * tug, 0.0, 1.0)
            c_grd = _clamp(brace_w + 0.60 * clamp_w + 0.25 * tug, 0.0, 1.0)
            rig_a.set_claws(p, fl=c_pin, fr=c_grd, bl=c_grd, br=c_grd)
            return p

        # Blend smoothly across the 3 phases + exact idle exit seam!
        if t < tl + 0.08:
            w = _ss(tl - 0.10, tl + 0.08, t)
            return _mix_pose(intro_p, leap_pose(), w, a_bones)
        if t < tld - 0.04:
            return leap_pose()
        if t < tld + 0.16:
            w = _ss(tld - 0.04, tld + 0.16, t)
            return _mix_pose(leap_pose(), pin_and_scan_pose(), w, a_bones)
        if t < LEN - 0.24:
            return pin_and_scan_pose()
        w_exit = _ss(LEN - 0.24, LEN, t)
        return _mix_pose(pin_and_scan_pose(), c_idle0, w_exit, a_bones)

    # Bake Cheetah frames + 2nd-order damped spring tail wave!
    a_frames = [cheetah_pose_at(k) for k in range(STEPS + 1)]
    dt = LEN / STEPS
    for i in range(6):
        tlag = 0.065 * (0.75 + 0.26 * i)
        zeta = 0.72 - 0.03 * i
        for ch_idx in range(3):
            raw_sig = [f.get(f"tail_{i + 1}", {}).get("rotation", [0.0, 0.0, 0.0])[ch_idx] for f in a_frames]
            sm = secondary_lag(raw_sig, dt, tlag, damping=zeta, loop=False)
            for k in range(STEPS + 1):
                a_frames[k].setdefault(f"tail_{i + 1}", {}).setdefault("rotation", [0.0, 0.0, 0.0])[ch_idx] = sm[k]
    # Keep exact entry/exit tail closure
    for i in range(6):
        bn = f"tail_{i + 1}"
        if bn in c_idle0 and "rotation" in c_idle0[bn]:
            a_frames[-1][bn] = {"rotation": list(c_idle0[bn]["rotation"])}

    # Build GeckoLib clips + stage timeline notes!
    idx_a = {round(times[k], 5): a_frames[k] for k in range(STEPS + 1)}
    idx_b = {round(times[k], 5): b_frames[k] for k in range(STEPS + 1)}

    clip_a = clip(LEN, lambda t: idx_a[round(t, 5)], STEPS, loop=False)
    clip_b = clip(LEN, lambda t: idx_b[round(t, 5)], STEPS, loop=False)
    ca._unwrap(clip_a)
    ia._unwrap(clip_b)
    # Prevent any +/-360 deg cumulative unwrap drift on exit frame against `idle` (0.00 deg seam!)
    for bn, chans in clip_a.get("bones", {}).items():
        ks = chans.get("rotation")
        if not ks or bn not in c_idle0 or "rotation" not in c_idle0[bn]:
            continue
        tks = sorted(ks, key=float)
        end_v = ks[tks[-1]]
        tgt_v = c_idle0[bn]["rotation"]
        shift = [round((end_v[i] - tgt_v[i]) / 360.0) * 360.0 for i in range(3)]
        if any(abs(s) > 1.0 for s in shift):
            # Smoothly unwind by shifting only after the jump (or shift entire track if t=0 stays within 180 deg)
            ks_first = ks[tks[0]]
            # Find where the 360 drift occurred and re-wrap cleanly around [-180, 180]
            for tk in tks:
                v = ks[tk]
                ks[tk] = [round(((v[i] - tgt_v[i] + 180.0) % 360.0) - 180.0 + tgt_v[i], 3) for i in range(3)]
            ca._unwrap({ "bones": { bn: { "rotation": ks } } })
            # If unwinding from frame 0 still drifted by 360, unwrap BACKWARD from the final frame!
            end_v2 = ks[tks[-1]]
            shift2 = [round((end_v2[i] - tgt_v[i]) / 360.0) * 360.0 for i in range(3)]
            if any(abs(s) > 1.0 for s in shift2):
                prev = list(tgt_v)
                for tk in reversed(tks):
                    v = list(ks[tk])
                    for i in range(3):
                        while v[i] - prev[i] > 180.0:
                            v[i] -= 360.0
                        while v[i] - prev[i] < -180.0:
                            v[i] += 360.0
                    ks[tk] = [round(x, 3) for x in v]
                    prev = v

    clip_a["timeline"] = {"0.0": stage_note(LEN, a_path, root="root")}
    clip_b["timeline"] = {"0.0": stage_note(LEN, b_path, root="root")}

    # Compute exact max stage radius for arena_radius (+32 px safe margin for horns & outstretched tail!)
    max_r = max(
        max(math.hypot(a_path(t)[0], a_path(t)[1]) for t in times),
        max(math.hypot(b_path(t)[0], b_path(t)[1]) for t in times),
    ) + 32.0

    spec = {
        "about": cfg["about"],
        "partner": "impala",
        "clip_a": cfg["clip_a"],
        "clip_b": cfg["clip_b"],
        "size_a": SIZE_A,
        "size_b": SIZE_B,
        "arena_radius": round(max_r, 1),
        "water_ok": False,
        "entry_clip_a": cfg["entry_clip_a"],
        "entry_clip_b": cfg["entry_clip_b"],
        "exit_clip_a": "idle",
        "exit_clip_b": "dead",
        "soft_bones": [
            "leg_fl_paw", "leg_fr_paw", "leg_fl_2", "leg_fr_2",
            "claws_fl", "claws_fr", "head", "jaw", "tongue",
            "brow_l", "brow_r", "lid_l", "lid_r",
        ],
        "beats": [
            {"t": round(tl, 2), "name": "leap_launch", "kind": "event"},
            {"t": round(th, 2), "name": "dewclaw_trip", "kind": "contact",
             "bone_a": "claws_fr", "bone_b": "hips", "max_gap": 4.5},
            {"t": round(td, 2), "name": "impala_down", "kind": "event"},
            {"t": round(tpin + 0.15, 2), "name": "shoulder_pin", "kind": "contact",
             "bone_a": "leg_fl_paw", "bone_b": "chest", "max_gap": 4.0},
            {"t": round(tpin + 0.25, 2), "name": "throat_clamp", "kind": "contact",
             "bone_a": "head", "bone_b": "neck_mid", "max_gap": 4.5},
            {"t": round(trel - 0.20, 2), "name": "impala_still", "kind": "event"},
            {"t": round(trel + 0.10, 2), "name": "release_scan", "kind": "event"},
        ],
    }
    return clip_a, clip_b, spec


def main(draft=True):
    c_base = ROOT / ("drafts/savanna" if draft else "savanna/src/main/resources/assets/antcolonies")
    i_base = ROOT / "savanna/src/main/resources/assets/antcolonies"

    # Load Cheetah + production Impala geo & clips
    c_geo = json.loads((c_base / "geo/entity/cheetah.geo.json").read_text(encoding="utf-8"))
    i_geo = json.loads((i_base / "geo/entity/impala.geo.json").read_text(encoding="utf-8"))
    rig_a = ca.CheetahRig(c_geo["minecraft:geometry"][0]["bones"])
    rig_b = ia.ImpalaRig(i_geo["minecraft:geometry"][0]["bones"])

    c_anim_path = c_base / "animations/entity/cheetah.animation.json"
    i_anim_src  = i_base / "animations/entity/impala.animation.json"
    i_anim_dst  = i_anim_src  # Impala is a promoted animal; Partner B duet clips live alongside its clips!

    c_anim_doc = json.loads(c_anim_path.read_text(encoding="utf-8"))
    i_anim_doc = json.loads(i_anim_src.read_text(encoding="utf-8"))

    c_anims = c_anim_doc["animations"]
    i_anims = i_anim_doc["animations"]

    # Ensure impala has a clean held `dead` pose (exact final frame of `death`, matching scrub_hare's predator-duet exit!)
    i_death_len = float(i_anims["death"]["animation_length"])
    i_death_end = _sample_clip_pose(i_anims["death"], i_death_len, list(rig_b.by_name.keys()))
    i_anims["dead"] = clip(1.0, lambda _t: i_death_end, 1, loop="hold")

    duets_spec = {
        "about": "Speed-adaptable Cheetah vs. Impala claws-forward hunting leap, hooked-dewclaw trip, tumble & throat-pin duets (3 pursuit speeds: sprint, canter/trot, stalk ambush).",
    }

    for mode_key in ("sprint", "canter", "stalk"):
        cfg = MODES[mode_key]
        clip_a, clip_b, spec = _build_duet_pair(mode_key, rig_a, rig_b, c_anims, i_anims)
        c_anims[cfg["clip_a"]] = clip_a
        i_anims[cfg["clip_b"]] = clip_b
        duets_spec[cfg["duet_name"]] = spec
        print(f"Built duet {cfg['duet_name']:22s} ({LEN:.2f}s, {STEPS} ticks) | A={cfg['clip_a']} ({cfg['entry_clip_a']}) + B={cfg['clip_b']} ({cfg['entry_clip_b']})")

    # Write updated draft cheetah & impala animation files
    c_anim_path.write_text(json.dumps(c_anim_doc, indent=2) + "\n", encoding="utf-8")
    i_anim_dst.parent.mkdir(parents=True, exist_ok=True)
    i_anim_dst.write_text(json.dumps(i_anim_doc, indent=2) + "\n", encoding="utf-8")
    print(f"Updated {c_anim_path.relative_to(ROOT)} ({len(c_anims)} clips)")
    print(f"Wrote   {i_anim_dst.relative_to(ROOT)} ({len(i_anims)} clips)")

    # Register all 3 duets + feet_free / tuck_ok in cheetah's body plan
    c_plan_path = c_base / "body_plans/cheetah.json"
    c_plan = json.loads(c_plan_path.read_text(encoding="utf-8"))
    c_plan["duets"] = duets_spec
    for ck in ("feet_free", "tuck_ok"):
        lst = c_plan["checks"].setdefault(ck, [])
        for m in MODES.values():
            if m["clip_a"] not in lst:
                lst.append(m["clip_a"])
    c_plan_path.write_text(json.dumps(c_plan, indent=1) + "\n", encoding="utf-8")
    print(f"Registered 3 duets in {c_plan_path.relative_to(ROOT)}")

    # Register Partner B duet clips in impala's checks so clip_check allows them cleanly!
    i_plan_src = i_base / "body_plans/impala.json"
    i_plan_dst = i_plan_src
    i_plan = json.loads(i_plan_src.read_text(encoding="utf-8"))
    for ck in ("feet_free", "tuck_ok"):
        lst = i_plan["checks"].setdefault(ck, [])
        if "dead" not in lst:
            lst.append("dead")
        for m in MODES.values():
            if m["clip_b"] not in lst:
                lst.append(m["clip_b"])
    i_plan_dst.write_text(json.dumps(i_plan, indent=1) + "\n", encoding="utf-8")
    print(f"Updated impala plan -> {i_plan_dst.relative_to(ROOT)}")

    # Also bake duet table via tools/duets.py!
    import duets as duets_mod  # noqa: E402
    table = duets_mod.build_table("cheetah")
    d_out = c_base / "duets/cheetah.json"
    d_out.parent.mkdir(parents=True, exist_ok=True)
    d_out.write_text(json.dumps(table, indent=1) + "\n", encoding="utf-8")
    print(f"Wrote duet table -> {d_out.relative_to(ROOT)} ({len(table['duets'])} duets, fp {table['fingerprint']})")


if __name__ == "__main__":
    main(draft=("game" not in sys.argv[1:]))
