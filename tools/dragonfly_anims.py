"""Savanna Dragonfly — Stage 4 Masterclass 4-Wing Aerodynamics Animation Suite & Game Export.

Builds & exports all assets for Savanna Dragonfly (antcolonies:dragonfly, savanna mod, 'six_legged'):
  - Shared-Geo Sculpted Model: 32 bones, 206 / 300 boxes, 0 face clashes, exact y=0.000 perching
  - 2 Real African Savanna Coats (512x256 lossless RGBA):
      1. dragonfly.png          — Blue Emperor (Anax imperator africana)
      2. dragonfly_emerald.png  — Emerald Cruiser (Phyllomacromia picta)
  - 11 High-Frequency Verified Animation Clips:
      1. idle_perch      (3.20 s, loop, grounded) — abdominal breathing pump, crisp eye saccades, wing shimmer
      2. sun_obelisk_in  (0.65 s, hold, grounded) — smooth perch -> midday obelisk transition (feet pinned y=0)
      3. sun_obelisk     (2.80 s, loop, grounded) — savanna midday heat posture (tail skyward, wings shading thorax)
      4. sun_obelisk_out (0.65 s, hold, grounded) — smooth midday obelisk -> perch transition (feet pinned y=0)
      5. takeoff         (0.85 s, hold, grounded->air) — reed crouch + high wing cock + 0-deg in-phase power launch -> hover
      6. hover           (0.40 s, loop, airborne) — true 180-deg counter-stroking tilted-plane figure-8 hover w/
                                                    crisp tanh pronation/supination & outer-wingtip aeroelastic whip-flex!
      7. dart_fly        (0.34 s, loop, airborne) — 75-deg hindwing-lead high-speed pursuit, nose-down pitch, stabilized head
      8. glide           (2.40 s, loop, airborne) — regal Anax V-dihedral sunlit glide w/ thermal micro-corrections
      9. tail_dip        (1.60 s, loop, airborne) — 4 exact hover cycles w/ cascading 3-bone pan-water tail-kiss arcs!
     10. land            (0.75 s, hold, air->grounded) — nose-up braking flare, tail-high clearance, 6-leg deploy, y=0 touchdown
     11. death           (0.80 s, hold, grounded) — clean leg curl & wing slump resting cleanly on y=0.000

Run:
    python tools/dragonfly_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import dragonfly_models as df_mod
from prey_batch1_anims import SixLegRig, _unwrap_clip_rotations, LEG_KEYS
from model_parts import (
    clip as build_clip, animations, geo, write_assets, paint_faces, png,
)
from motion_kit import ease


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / max(1e-6, b - a)))
    return t * t * (3.0 - 2.0 * t)


# =============================================================================
# TRUE SLOW-MO DRAGONFLY 4-WING AERODYNAMICS KERNEL
# =============================================================================
# Verified GeckoLib Euler signs (tools/model_parts.py):
#   +rotX = PRONATE (leading edge -Z pitches DOWN for downstroke)
#   -rotX = SUPINATE (leading edge -Z pitches UP for upstroke)
#   +s * rotY = SWEEP FORWARD (-Z);  -s * rotY = SWEEP BACK (+Z)
#   -s * rotZ = FLAP UP (+Y);        +s * rotZ = FLAP DOWN (-Y)
#
# Note: Our rest geo already holds subtle proud dihedral:
#   forewing_l/r rest rot = [6.0, +s*9.0, -s*13.5],  forewing_tip rest rot = [0.0, -s*1.5, +s*4.5]
#   hindwing_l/r rest rot = [-2.0, -s*8.5, -s*7.0],  hindwing_tip rest rot = [0.0, +s*1.5, +s*3.0]
# Keyframe values in GeckoLib are ADDITIVE offsets on top of rest bone rotations!
# So we subtract rest angles cleanly when computing absolute target aerodynamic angles.

WING_REST = {
    "forewing_l":     ( 6.0,   9.0, -13.5),
    "forewing_r":     ( 6.0,  -9.0,  13.5),
    "forewing_l_tip": ( 0.0,  -1.5,   4.5),
    "forewing_r_tip": ( 0.0,   1.5,  -4.5),
    "hindwing_l":     (-2.0,  -8.5,  -7.0),
    "hindwing_r":     (-2.0,   8.5,   7.0),
    "hindwing_l_tip": ( 0.0,   1.5,   3.0),
    "hindwing_r_tip": ( 0.0,  -1.5,  -3.0),
}


def _set_wing_abs(p, name, rx, ry, rz):
    r0 = WING_REST[name]
    p[name]["rotation"] = [round(rx - r0[0], 3), round(ry - r0[1], 3), round(rz - r0[2], 3)]


def _wing_stroke_angles(
    ph, s,
    mid_elev=6.0, amp_flap=34.0,
    base_sweep=2.0, amp_sweep=15.0, f8_amp=4.5,
    pronate_deg=28.0, supinate_deg=-40.0, pitch_sharp=2.4,
    tip_bend_amp=16.0, tip_twist_amp=11.0, tip_sweep_amp=4.5,
    base_camber=-3.5,
    env=1.0,
):
    """Computes absolute (root_rx, root_ry, root_rz, tip_rx, tip_ry, tip_rz) for one dragonfly wing!
    ph=0: top of stroke; ph=pi/2: peak downstroke velocity; ph=pi: bottom; ph=3pi/2: peak upstroke velocity.
    """
    # 1. Flap elevation (+ = UP, - = DOWN) w/ slight 2nd-harmonic crisp bottom turnaround
    c1 = math.cos(ph)
    c2 = math.cos(2.0 * ph)
    elev = mid_elev + env * amp_flap * (c1 + 0.10 * c2)

    # 2. Steep tilted stroke-plane sweep (+ = FORWARD at bottom, - = BACK at top) + subtle figure-8 loop!
    sweep = base_sweep + env * (-amp_sweep * c1 + f8_amp * math.sin(2.0 * ph))

    # 3. Real high-speed slow-mo PRONATION / SUPINATION:
    #    tanh-sharpened velocity wave holds clean aerodynamic angle mid-stroke and flips rapidly at reversals!
    s1 = math.sin(ph)
    sq = math.tanh(pitch_sharp * s1) / math.tanh(pitch_sharp)
    mid_pitch = 0.5 * (pronate_deg + supinate_deg)
    half_pitch = 0.5 * (pronate_deg - supinate_deg)
    pitch = env * (mid_pitch + half_pitch * sq)

    # 4. Aeroelastic outer-wingtip whip-flex (lags behind stroke velocity by ~0.32 rad!)
    #    Downstroke (s_lag > 0) -> air bends outer tip UP (+tip_elev) & billows trailing edge UP (-tip_pitch)!
    s_lag = math.sin(ph - 0.34)
    tip_elev = base_camber + env * (tip_bend_amp * s_lag)
    tip_pitch = env * (-tip_twist_amp * math.sin(ph - 0.24))
    tip_sweep = env * (-tip_sweep_amp * s_lag)

    root_rx = pitch
    root_ry = s * sweep
    root_rz = -s * elev

    tip_rx = tip_pitch
    tip_ry = s * tip_sweep
    tip_rz = -s * tip_elev
    return (root_rx, root_ry, root_rz), (tip_rx, tip_ry, tip_rz)


def _apply_4wings(p, ph_fore, ph_hind, fore_kw, hind_kw):
    for s, tag in ((1, "l"), (-1, "r")):
        fr, ft = _wing_stroke_angles(ph_fore, s, **fore_kw)
        hr, ht = _wing_stroke_angles(ph_hind, s, **hind_kw)
        _set_wing_abs(p, f"forewing_{tag}", *fr)
        _set_wing_abs(p, f"forewing_{tag}_tip", *ft)
        _set_wing_abs(p, f"hindwing_{tag}", *hr)
        _set_wing_abs(p, f"hindwing_{tag}_tip", *ht)


def _set_basket_legs(rig, p, tuck_u, wobble_ph=0.0, wobble_amp=0.0):
    """Blends legs cleanly into the signature dragonfly forward-tucked spiny hunting basket in flight!"""
    for key in LEG_KEYS:
        idx = int(key[1])
        wob = wobble_amp * math.sin(wobble_ph + idx * 1.1)
        # Front legs tuck snugly up under chin; mid & hind legs fold cleanly forward-under sternum!
        if idx == 1:
            psi_d, a1_d, a2_d, a3_d = -18.0, 22.0, -54.0, -18.0
        elif idx == 2:
            psi_d, a1_d, a2_d, a3_d = -26.0, 14.0, -64.0, -20.0
        else:
            psi_d, a1_d, a2_d, a3_d = -32.0,  6.0, -70.0, -18.0
        rig.set_leg_fk(
            p, key,
            psi_d * tuck_u,
            (a1_d + wob) * tuck_u,
            (a2_d - wob * 0.6) * tuck_u,
            a3_d * tuck_u,
            body_comp=False,
        )


def _blend_poses(rig, p_a, p_b, u):
    out = rig.empty_pose()
    u = max(0.0, min(1.0, u))
    for bn in rig.all_anim_bones:
        for ch in ("rotation", "position"):
            va = p_a[bn].get(ch)
            vb = p_b[bn].get(ch)
            if va is not None or vb is not None:
                a0 = va if va is not None else [0.0, 0.0, 0.0]
                b0 = vb if vb is not None else [0.0, 0.0, 0.0]
                out[bn][ch] = [round(a0[i] * (1.0 - u) + b0[i] * u, 3) for i in range(3)]
    return out


# =============================================================================
# BUILD ALL 9 SAVANNA DRAGONFLY CLIPS
# =============================================================================
def build_dragonfly_clips(bones):
    rig = SixLegRig(bones)

    # Shared aerodynamic wing presets (exact seam guarantees across hover <-> takeoff / land / tail_dip!)
    HOVER_FORE = dict(
        mid_elev=9.0, amp_flap=34.0, base_sweep=5.5, amp_sweep=18.0, f8_amp=5.0,
        pronate_deg=27.0, supinate_deg=-48.0, pitch_sharp=2.2,
        tip_bend_amp=18.0, tip_twist_amp=12.5, tip_sweep_amp=5.0, base_camber=-3.5,
    )
    HOVER_HIND = dict(
        mid_elev=5.0, amp_flap=32.0, base_sweep=-5.5, amp_sweep=16.0, f8_amp=4.5,
        pronate_deg=25.0, supinate_deg=-44.0, pitch_sharp=2.2,
        tip_bend_amp=16.5, tip_twist_amp=11.5, tip_sweep_amp=4.5, base_camber=-3.0,
    )

    DART_FORE = dict(
        mid_elev=6.0, amp_flap=41.0, base_sweep=3.5, amp_sweep=20.0, f8_amp=5.2,
        pronate_deg=36.0, supinate_deg=-34.0, pitch_sharp=2.3,
        tip_bend_amp=20.5, tip_twist_amp=13.5, tip_sweep_amp=5.5, base_camber=-4.0,
    )
    DART_HIND = dict(
        mid_elev=3.0, amp_flap=38.0, base_sweep=-6.5, amp_sweep=18.0, f8_amp=4.6,
        pronate_deg=33.0, supinate_deg=-30.0, pitch_sharp=2.3,
        tip_bend_amp=19.0, tip_twist_amp=12.5, tip_sweep_amp=5.0, base_camber=-3.5,
    )

    HOVER_Y = 8.0  # crisp airborne clearance height in hover/flight (px)

    # -------------------------------------------------------------------------
    # 1. IDLE_PERCH (3.20 s, loop, y=0.000 exact grounded)
    # -------------------------------------------------------------------------
    def _idle_perch(t, L):
        u = t / L
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        # Subtle living thoracic breath
        breath = math.sin(ph)
        p["body"]["position"] = [0.0, 0.16 * breath, 0.0]
        p["body"]["rotation"] = [0.8 * breath, 0.0, 0.0]

        # Authentic rhythmic dragonfly abdominal ventilation pump (2 cycles per loop)
        ab_pump = math.sin(2.0 * ph)
        p["abdomen_1"]["rotation"] = [2.2 * ab_pump - 1.0, 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [1.8 * math.sin(2.0 * ph - 0.5), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [1.4 * math.sin(2.0 * ph - 1.0), 0.0, 0.0]

        # Crisp dragonfly compound-eye scanning saccades (quick snap -> alert hold -> snap right -> center!)
        yaw_h = 0.0
        pit_h = 0.0
        roll_h = 0.0
        if 0.14 <= u < 0.42:
            env_l = smoothstep(0.14, 0.19, u) * (1.0 - smoothstep(0.37, 0.42, u))
            yaw_h = 15.0 * env_l
            pit_h = -4.5 * env_l
            roll_h = 5.0 * env_l
        elif 0.56 <= u < 0.84:
            env_r = smoothstep(0.56, 0.61, u) * (1.0 - smoothstep(0.79, 0.84, u))
            yaw_h = -16.0 * env_r
            pit_h = -3.0 * env_r
            roll_h = -5.5 * env_r
        p["head"]["rotation"] = [pit_h - 0.8 * breath, yaw_h, roll_h]

        # Delicate perched wing sun-shimmer twitch around t = 0.48*L (zero pop at loop seam!)
        tw_env = math.sin(math.pi * max(0.0, min(1.0, (u - 0.43) / 0.12))) if 0.43 <= u <= 0.55 else 0.0
        tw = tw_env * math.sin((u - 0.43) * 95.0)
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"forewing_{tag}"]["rotation"] = [1.5 * breath + 2.5 * tw, s * 1.0 * tw_env, -s * (1.2 * breath + 3.2 * tw)]
            p[f"forewing_{tag}_tip"]["rotation"] = [0.0, 0.0, s * 1.8 * tw]
            p[f"hindwing_{tag}"]["rotation"] = [1.0 * breath - 2.0 * tw, 0.0, -s * (0.9 * breath - 2.6 * tw)]
            p[f"hindwing_{tag}_tip"]["rotation"] = [0.0, 0.0, -s * 1.5 * tw]

        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 2. SUN_OBELISK (2.80 s, loop, y=0.000 exact grounded — iconic savanna midday heat stance!)
    # -------------------------------------------------------------------------
    def _sun_obelisk(t, L):
        ph = 2.0 * math.pi * t / L
        sw = math.sin(ph)
        p = rig.empty_pose()

        # Thorax tilted tail-high, wings drooped forward-down shading the chest, abdomen aimed at sun!
        p["body"]["position"] = [0.0, 0.25 + 0.14 * sw, -0.35]
        p["body"]["rotation"] = [16.0 + 1.0 * sw, 0.0, 0.0]
        p["head"]["rotation"] = [-14.0 - 0.8 * sw, 7.0 * math.sin(ph), 0.0]

        # Cascading upward sky-needle obelisk arch on the 3-bone abdomen!
        p["abdomen_1"]["rotation"] = [22.0 + 1.4 * sw, 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [18.0 + 1.2 * math.sin(ph - 0.4), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [12.0 + 1.0 * math.sin(ph - 0.8), 0.0, 0.0]

        # Drooped sun-shade wing umbrella (classic tropical dragonfly obelisk!)
        for s, tag in ((1, "l"), (-1, "r")):
            _set_wing_abs(p, f"forewing_{tag}", 16.0, s * 14.0, s * (16.0 + 1.5 * sw))
            _set_wing_abs(p, f"forewing_{tag}_tip", 4.0, -s * 2.0, s * 5.0)
            _set_wing_abs(p, f"hindwing_{tag}", 12.0, s * 2.0, s * (12.0 + 1.2 * sw))
            _set_wing_abs(p, f"hindwing_{tag}_tip", 3.0, s * 1.0, s * 4.0)

        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 2b. SUN_OBELISK_IN & SUN_OBELISK_OUT (0.65 s each, hold, feet pinned y=0.000!)
    # -------------------------------------------------------------------------
    p_perch0 = _idle_perch(0.0, 3.20)
    p_obel0  = _sun_obelisk(0.0, 2.80)

    def _sun_obelisk_blend(u):
        s = smoothstep(0.0, 1.0, u)
        p = _blend_poses(rig, p_perch0, p_obel0, s)
        # Re-solve exact 6-leg IK onto y=0.000 throughout body pitch tilt!
        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 3. HOVER (0.40 s, loop, airborne — SIGNATURE 180-DEG COUNTER-STROKING AERODYNAMICS!)
    # -------------------------------------------------------------------------
    def _hover(t, L):
        ph = 2.0 * math.pi * (t / L)
        p = rig.empty_pose()

        # Counter-stroking cancels big vertical bounce -> ultra-stable surgical hover!
        p["body"]["position"] = [0.0, HOVER_Y + 0.26 * math.sin(2.0 * ph - 0.4), 0.0]
        p["body"]["rotation"] = [-4.0 + 1.3 * math.sin(ph), 0.0, 0.5 * math.sin(ph)]
        # Inertial gimbal head keeps eyes razor-level!
        p["head"]["rotation"] = [4.0 - 1.1 * math.sin(ph), 0.0, -0.4 * math.sin(ph)]

        # Subtle alive tail poise countering hover pitch
        p["abdomen_1"]["rotation"] = [-1.5 - 0.8 * math.sin(ph), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [-1.2 - 0.7 * math.sin(ph - 0.5), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [-0.8 - 0.6 * math.sin(ph - 1.0), 0.0, 0.0]

        # EXACT 180-DEG COUNTER-STROKING (forewing ph vs hindwing ph + pi)!
        _apply_4wings(p, ph, ph + math.pi, HOVER_FORE, HOVER_HIND)
        _set_basket_legs(rig, p, 1.0, wobble_ph=ph, wobble_amp=2.2)
        return p

    # -------------------------------------------------------------------------
    # 4. DART_FLY (0.32 s, loop, airborne — 75-DEG HINDWING-LEAD HIGH-SPEED PURSUIT!)
    # -------------------------------------------------------------------------
    def _dart_fly(t, L):
        ph = 2.0 * math.pi * (t / L)
        p = rig.empty_pose()

        # Aggressive sleek forward pursuit pitch + strong power-stroke micro-surge
        p["body"]["position"] = [0.0, HOVER_Y + 0.42 * math.sin(ph - 0.5), 0.0]
        p["body"]["rotation"] = [9.5 + 2.2 * math.sin(ph), 0.0, 0.0]
        # Head stabilizes cleanly forward toward prey!
        p["head"]["rotation"] = [-9.5 - 1.8 * math.sin(ph), 0.0, 0.0]

        # Razor-straight streamlined needle abdomen (minimal drag!)
        p["abdomen_1"]["rotation"] = [-3.5 - 0.6 * math.sin(ph), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [-1.5 - 0.5 * math.sin(ph - 0.5), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [-0.8 - 0.4 * math.sin(ph - 1.0), 0.0, 0.0]

        # Real forward-flight 75-DEG HINDWING-LEAD phase shift (hindwing leads forewing by +1.31 rad!)
        _apply_4wings(p, ph, ph + 1.31, DART_FORE, DART_HIND)
        _set_basket_legs(rig, p, 1.0, wobble_ph=ph, wobble_amp=1.5)
        return p

    # -------------------------------------------------------------------------
    # 5. GLIDE (2.40 s, loop, airborne — REGAL ANAX SUNLIT V-DIHEDRAL COAST!)
    # -------------------------------------------------------------------------
    def _glide(t, L):
        ph = 2.0 * math.pi * (t / L)
        sw1 = math.sin(ph)
        sw2 = math.sin(2.0 * ph + 0.6)
        p = rig.empty_pose()

        # Effortless undulating glide over pan water
        p["body"]["position"] = [0.0, HOVER_Y + 0.65 * sw1, 0.0]
        p["body"]["rotation"] = [3.5 + 1.8 * math.cos(ph), 0.0, 3.8 * sw1]
        p["head"]["rotation"] = [-3.5 - 1.4 * math.cos(ph), 6.0 * sw1, -3.2 * sw1]

        # Tail gently trims altitude & pitch
        p["abdomen_1"]["rotation"] = [-2.0 + 1.6 * sw1, -2.5 * sw1, 0.0]
        p["abdomen_2"]["rotation"] = [-1.0 + 1.4 * math.sin(ph - 0.5), -2.0 * sw1, 0.0]
        p["abdomen_3"]["rotation"] = [-0.5 + 1.0 * math.sin(ph - 1.0), -1.5 * sw1, 0.0]

        # Proud locked V-dihedral gliding wings w/ delicate thermal micro-flex on wingtips!
        for s, tag in ((1, "l"), (-1, "r")):
            _set_wing_abs(p, f"forewing_{tag}", 5.0 + 1.5 * sw2, s * (8.5 + 1.5 * sw1), -s * (18.5 + 2.2 * sw2))
            _set_wing_abs(p, f"forewing_{tag}_tip", -1.5 * sw2, -s * 1.5, s * (5.5 - 2.0 * sw2))
            _set_wing_abs(p, f"hindwing_{tag}", 1.5 + 1.2 * sw2, -s * (7.5 - 1.2 * sw1), -s * (11.5 + 1.8 * sw2))
            _set_wing_abs(p, f"hindwing_{tag}_tip", -1.2 * sw2, s * 1.5, s * (4.0 - 1.6 * sw2))

        _set_basket_legs(rig, p, 1.0, wobble_ph=ph, wobble_amp=1.0)
        return p

    # -------------------------------------------------------------------------
    # 6. TAIL_DIP (1.60 s, loop, airborne — 4 EXACT HOVER CYCLES + WATER-SURFACE TAIL KISS!)
    # -------------------------------------------------------------------------
    def _tail_dip(t, L):
        # 4 exact 0.40s hover wingbeats -> 0.000 deg exact seam with hover(0)!
        hover_t = t % 0.40
        p = _hover(hover_t, 0.40)
        u = t / L

        # Two graceful ovipositing water-dip arcs (peaks at u=0.28 and u=0.72), zero at u=0 & u=1!
        dip1 = math.sin(math.pi * max(0.0, min(1.0, (u - 0.10) / 0.36))) ** 2 if 0.10 <= u <= 0.46 else 0.0
        dip2 = math.sin(math.pi * max(0.0, min(1.0, (u - 0.54) / 0.36))) ** 2 if 0.54 <= u <= 0.90 else 0.0
        dip = max(dip1, dip2)

        # Thorax hovers slightly higher & pitches gently nose-up while 3-bone abdomen arcs down to kiss y~+0.8 px!
        p["body"]["position"][1] += 2.6 * dip
        p["body"]["rotation"][0] -= 7.0 * dip
        p["head"]["rotation"][0] += 6.5 * dip

        # Cascading downward water-tap curl across abdomen_1 -> abdomen_2 -> abdomen_3!
        p["abdomen_1"]["rotation"][0] -= 13.0 * dip
        p["abdomen_2"]["rotation"][0] -= 19.0 * dip
        p["abdomen_3"]["rotation"][0] -= 17.0 * dip
        return p

    # -------------------------------------------------------------------------
    # 7. TAKEOFF (0.85 s, hold — idle_perch(0) -> reed crouch -> 0-deg power launch -> hover(0)!)
    # -------------------------------------------------------------------------
    p_hover0 = _hover(0.0, 0.40)

    def _takeoff(t, L):
        u = t / L
        if u <= 1e-6:
            return _idle_perch(0.0, 3.20)
        if u >= 1.0 - 1e-6:
            return _hover(0.0, 0.40)

        # Phase 1 (0..0.24): reed-launch crouch & wings cock UP high; Phase 2 (0.20..1.0): 2-beat launch into hover!
        crouch = math.sin(math.pi * min(1.0, u / 0.26)) if u < 0.26 else 0.0
        air_u = smoothstep(0.18, 0.78, u)
        beat_env = smoothstep(0.22, 0.48, u)
        cock_env = math.sin(math.pi * max(0.0, min(1.0, (u - 0.04) / 0.34))) if 0.04 <= u <= 0.38 else 0.0

        # 2 smooth beats across launch (0..4*pi), shifting phase smoothly from 0-deg IN-PHASE -> 180-deg HOVER!
        ph_f = 4.0 * math.pi * max(0.0, (u - 0.20) / 0.80)
        phase_shift = math.pi * smoothstep(0.42, 0.90, u)
        ph_h = ph_f + phase_shift

        p_air = rig.empty_pose()
        p_air["body"]["position"] = [0.0, -0.75 * crouch + HOVER_Y * air_u + 0.42 * math.sin(ph_f - 0.4) * beat_env, 0.0]
        p_air["body"]["rotation"] = [-5.0 * crouch - 10.0 * math.sin(math.pi * air_u) - 4.0 * air_u, 0.0, 0.0]
        p_air["head"]["rotation"] = [4.5 * crouch + 8.5 * math.sin(math.pi * air_u) + 4.0 * air_u, 0.0, 0.0]
        p_air["abdomen_1"]["rotation"] = [5.0 * crouch + 4.0 * math.sin(math.pi * air_u) - 1.5 * air_u, 0.0, 0.0]
        p_air["abdomen_2"]["rotation"] = [3.0 * math.sin(math.pi * air_u) - 1.2 * air_u, 0.0, 0.0]
        p_air["abdomen_3"]["rotation"] = [-0.8 * air_u, 0.0, 0.0]

        # Keep early wing mid_elev elevated while near the ground so wingtips NEVER graze y < 0!
        early_lift = 16.0 * (1.0 - air_u) + 12.0 * cock_env
        kw_f = dict(HOVER_FORE, env=beat_env, amp_flap=32.0, mid_elev=HOVER_FORE["mid_elev"] + early_lift)
        kw_h = dict(HOVER_HIND, env=beat_env, amp_flap=30.0, mid_elev=HOVER_HIND["mid_elev"] + early_lift)
        _apply_4wings(p_air, ph_f, ph_h, kw_f, kw_h)
        _set_basket_legs(rig, p_air, air_u, wobble_ph=ph_f, wobble_amp=2.0 * beat_env)

        # Keep feet locked at y=0.000 during crouch before liftoff, then blend cleanly into basket!
        if air_u < 0.999:
            p_gnd = rig.empty_pose()
            p_gnd["body"]["position"] = [0.0, -0.75 * crouch, 0.0]
            p_gnd["body"]["rotation"] = [-5.0 * crouch, 0.0, 0.0]
            rig.pin_all_legs(p_gnd)
            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    rg = p_gnd[bn]["rotation"]
                    ra = p_air[bn]["rotation"]
                    p_air[bn]["rotation"] = [round(rg[k] * (1.0 - air_u) + ra[k] * air_u, 3) for k in range(3)]

        # Smooth entry from idle_perch(0) over first 18% (zero switch jump!) + exact seam into hover(0) over last 15%!
        start_b = smoothstep(0.0, 0.18, u)
        p_out = _blend_poses(rig, p_perch0, p_air, start_b)
        if start_b < 0.999 and air_u < 0.05:
            rig.pin_all_legs(p_out)
        end_b = smoothstep(0.85, 1.0, u)
        return _blend_poses(rig, p_out, p_hover0, end_b)

    # -------------------------------------------------------------------------
    # 8. LAND (0.75 s, hold — hover(0) -> nose-up braking flare w/ tail clearance -> gear deploy -> idle_perch(0)!)
    # -------------------------------------------------------------------------
    def _land(t, L):
        u = t / L
        if u <= 1e-6:
            return _hover(0.0, 0.40)
        if u >= 1.0 - 1e-6:
            return _idle_perch(0.0, 3.20)

        air_u = 1.0 - smoothstep(0.14, 0.78, u)
        flare = math.sin(math.pi * smoothstep(0.06, 0.70, u))
        cush  = math.sin(math.pi * max(0.0, min(1.0, (u - 0.72) / 0.24))) if u >= 0.72 else 0.0
        beat_env = 1.0 - smoothstep(0.50, 0.84, u)

        ph_f = 4.0 * math.pi * (u / 0.85)
        ph_h = ph_f + math.pi

        p_air = rig.empty_pose()
        p_air["body"]["position"] = [0.0, HOVER_Y * air_u - 0.55 * cush, 0.0]
        # Gentler braking flare (-10 deg) + tail lifted gently UP (+7/+5 deg) so tail clears perch cleanly!
        p_air["body"]["rotation"] = [-4.0 * air_u - 10.0 * flare - 2.5 * cush, 0.0, 0.0]
        p_air["head"]["rotation"] = [4.0 * air_u + 8.5 * flare + 2.0 * cush, 0.0, 0.0]
        p_air["abdomen_1"]["rotation"] = [-1.5 * air_u + 7.5 * flare + 2.0 * cush, 0.0, 0.0]
        p_air["abdomen_2"]["rotation"] = [-1.2 * air_u + 5.5 * flare, 0.0, 0.0]
        p_air["abdomen_3"]["rotation"] = [-0.8 * air_u + 3.0 * flare, 0.0, 0.0]

        early_lift = 14.0 * (1.0 - air_u)
        kw_f = dict(HOVER_FORE, env=beat_env, mid_elev=HOVER_FORE["mid_elev"] + 8.0 * flare + early_lift)
        kw_h = dict(HOVER_HIND, env=beat_env, mid_elev=HOVER_HIND["mid_elev"] + 6.0 * flare + early_lift)
        _apply_4wings(p_air, ph_f, ph_h, kw_f, kw_h)

        # Landing gear extends early (tuck drops 1 -> 0 before touchdown!)
        gear_tuck = 1.0 - smoothstep(0.20, 0.68, u)
        _set_basket_legs(rig, p_air, gear_tuck, wobble_ph=ph_f, wobble_amp=1.6 * beat_env)

        if gear_tuck < 0.999:
            p_gnd = rig.empty_pose()
            p_gnd["body"]["position"] = [0.0, -0.55 * cush, 0.0]
            p_gnd["body"]["rotation"] = [-2.5 * cush, 0.0, 0.0]
            rig.pin_all_legs(p_gnd)
            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    rg = p_gnd[bn]["rotation"]
                    ra = p_air[bn]["rotation"]
                    p_air[bn]["rotation"] = [round(rg[k] * (1.0 - gear_tuck) + ra[k] * gear_tuck, 3) for k in range(3)]

        # Exact seam into idle_perch(0)
        end_b = smoothstep(0.84, 1.0, u)
        return _blend_poses(rig, p_air, p_perch0, end_b)

    # -------------------------------------------------------------------------
    # 9. DEATH (0.80 s, hold, grounded — zero parts below y=0.000!)
    # -------------------------------------------------------------------------
    def _death(t, L):
        u = ease(t / L)
        p = rig.empty_pose()
        p["body"]["position"] = [0.0, -3.20 * u, 0.0]
        p["body"]["rotation"] = [4.0 * u, 0.0, 10.0 * u]
        p["head"]["rotation"] = [10.0 * u, -8.0 * u, 4.0 * u]
        p["abdomen_1"]["rotation"] = [-4.0 * u, 4.0 * u, 0.0]
        p["abdomen_2"]["rotation"] = [-3.0 * u, 5.0 * u, 0.0]
        p["abdomen_3"]["rotation"] = [-2.0 * u, 4.0 * u, 0.0]
        # Asymmetric slack wings resting cleanly above ground
        _set_wing_abs(p, "forewing_l", 10.0 * u,  12.0 * u, -20.0 * u)
        _set_wing_abs(p, "forewing_r",  8.0 * u, -10.0 * u,  14.0 * u)
        _set_wing_abs(p, "hindwing_l",  8.0 * u,  -6.0 * u, -14.0 * u)
        _set_wing_abs(p, "hindwing_r",  6.0 * u,   8.0 * u,  10.0 * u)
        for key in LEG_KEYS:
            rig.set_leg_fk(p, key, -18.0 * u, 44.0 * u, -76.0 * u, -30.0 * u, body_comp=False)
        return p

    clips = {
        "idle_perch":      build_clip(3.20, lambda t: _idle_perch(t, 3.20),          32, loop=True),
        "sun_obelisk_in":  build_clip(0.65, lambda t: _sun_obelisk_blend(t / 0.65),  16, loop="hold"),
        "sun_obelisk":     build_clip(2.80, lambda t: _sun_obelisk(t, 2.80),         28, loop=True),
        "sun_obelisk_out": build_clip(0.65, lambda t: _sun_obelisk_blend(1.0 - t / 0.65), 16, loop="hold"),
        "takeoff":         build_clip(0.85, lambda t: _takeoff(t, 0.85),             34, loop="hold"),
        "hover":           build_clip(0.40, lambda t: _hover(t, 0.40),               24, loop=True),
        "dart_fly":        build_clip(0.34, lambda t: _dart_fly(t, 0.34),            24, loop=True),
        "glide":           build_clip(2.40, lambda t: _glide(t, 2.40),               24, loop=True),
        "tail_dip":        build_clip(1.60, lambda t: _tail_dip(t, 1.60),            32, loop=True),
        "land":            build_clip(0.75, lambda t: _land(t, 0.75),                28, loop="hold"),
        "death":           build_clip(0.80, lambda t: _death(t, 0.80),               16, loop="hold"),
    }
    for c in clips.values():
        _unwrap_clip_rotations(c)
    return clips


def build_body_plan(bones):
    return {
        "model": "dragonfly",
        "about": (
            "Savanna Dragonfly (Style A: Sleek Emperor — Blue Emperor & Emerald Cruiser) — "
            "Prey Batch 2 (#1 of 4), 0.43b body x 0.58b 4-wing span at MODEL_SCALE=0.135, "
            "206/300 boxes, independent 4-wing 2-bone aeroelastic aerodynamics."
        ),
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": [],
            "antennae": {},
        },
        "chain": ["head", "body", "abdomen_1", "abdomen_2", "abdomen_3"],
        "legs": {
            k: [f"leg_{k}_femur", f"leg_{k}_tibia", f"leg_{k}_tarsus"]
            for k in LEG_KEYS
        },
        "bones": {b["name"]: b["name"] for b in bones},
        "checks": {
            "about": "Offline checks for tools/clip_check.py (MODEL_SCALE=0.135 -> px=0.0084375 blocks/px).",
            "px": round(df_mod.MODEL_SCALE / 16.0, 7),
            "blend": 4,
            "air": ["hover", "dart_fly", "glide", "tail_dip"],
            "feet_parts": ["tarsus"],
            "feet_free": ["takeoff", "hover", "dart_fly", "glide", "tail_dip", "land", "death"],
            "feet_up_ok": {
                "takeoff": "*",
                "hover": "*",
                "dart_fly": "*",
                "glide": "*",
                "tail_dip": "*",
                "land": "*",
                "death": "*",
            },
            "tuck_ok": ["takeoff", "hover", "dart_fly", "glide", "tail_dip", "land", "death"],
            "body_bones": ["body"],
            "ground_clear": 1.2,
            "switches": [
                ["idle_perch",      "sun_obelisk_in"],
                ["sun_obelisk_in",  "sun_obelisk"],
                ["sun_obelisk",     "sun_obelisk_out"],
                ["sun_obelisk_out", "idle_perch"],
                ["idle_perch",      "takeoff"],
                ["takeoff",         "hover"],
                ["hover",           "dart_fly"],
                ["dart_fly",        "hover"],
                ["hover",           "glide"],
                ["glide",           "hover"],
                ["dart_fly",        "glide"],
                ["glide",           "dart_fly"],
                ["hover",           "tail_dip"],
                ["tail_dip",        "hover"],
                ["hover",           "land"],
                ["land",            "idle_perch"],
                ["idle_perch",      "death"],
            ],
        },
    }


def main():
    raw_bones = df_mod.build_bones()
    clips = build_dragonfly_clips(raw_bones)
    plan = build_body_plan(raw_bones)

    # Paint BOTH shared-geo coats on the exact same UV layout!
    ub_blue, rows_blue, tw, th = paint_faces(
        raw_bones, df_mod.TEXELS, df_mod.VARIANT_PAINTERS["blue_emperor"], world_coords=False,
    )
    _, rows_em, tw2, th2 = paint_faces(
        raw_bones, df_mod.TEXELS, df_mod.VARIANT_PAINTERS["emerald_cruiser"], world_coords=False,
    )
    assert (tw, th) == (tw2, th2), "Shared-geo coats must share exact texture dimensions!"

    files = {
        "geo/entity/dragonfly.geo.json":             geo("dragonfly", ub_blue, tw, th, (0.85, 0.35, [0.0, 0.14, 0.05])),
        "textures/entity/dragonfly.png":             png(rows_blue),
        "textures/entity/dragonfly_emerald.png":     png(rows_em),
        "animations/entity/dragonfly.animation.json": animations(clips),
        "body_plans/dragonfly.json":                 plan,
    }
    write_assets(files, mod="savanna", faces=True)

    # Register in body_plans/index.json if not already listed
    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    idx_data = json.loads(idx_path.read_text(encoding="utf-8"))
    if "dragonfly" not in idx_data["plans"]:
        idx_data["plans"].append("dragonfly")
        idx_path.write_text(json.dumps(idx_data, indent=1) + "\n", encoding="utf-8")
        print("registered dragonfly in body_plans/index.json")

    print(f"Exported Savanna Dragonfly: {len(raw_bones)} bones, {sum(len(b.get('cubes',[])) for b in raw_bones)}/300 boxes, "
          f"2 coats ({tw}x{th} RGBA), {len(clips)} clips!")


if __name__ == "__main__":
    main()
