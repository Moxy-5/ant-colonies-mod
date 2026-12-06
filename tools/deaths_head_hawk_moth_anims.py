"""African Death's-Head Hawk Moth (Acherontia atropos) — Stage 4 Animation Suite & Game Export.

Prey Insects Batch 2 (#2 of 4) — antcolonies:deaths_head_hawk_moth (savanna mod, 'six_legged').
Exports all game assets & body plan:
  - Shared-Geo Sculpted Model: 40 bones, 268/300 boxes, 0 clashes, exact y=0.000, game_faces=True
  - 2 Shared-Geo 512x512 Opaque Pixel-Art Coats:
      1. deaths_head_hawk_moth.png          — Classic Savanna (Acherontia atropos, black dorsal stripe)
      2. deaths_head_hawk_moth_midnight.png — Rare Midnight Obsidian (ghostly ivory 3D skull, amber hindwings)
  - 11 High-Frequency Verified Animation Clips (Sphingidae coupled in-phase hover + threat squeak!):
      1. idle_perch       (3.20 s, loop, grounded) — A-frame delta cloak exposing 3D skull, breathing & antenna sweeps
      2. walk             (1.00 s, loop, grounded) — zero-slide 6-leg alternating tripod bark crawl (0.061 b/s)
      3. threat_squeak_in (0.45 s, hold, grounded) — explosive wing-snap opening cloak to reveal saffron hindwings
      4. threat_squeak    (1.60 s, loop, grounded) — signature mouse-squeak shiver, wing-flash & skull/abdomen pulse
      5. threat_squeak_out(0.45 s, hold, grounded) — graceful cloak re-fold flush back to idle_perch(0)
      6. takeoff          (0.85 s, hold, gnd->air) — crouch, delta unfold, 2 coupled power beats -> hover_fly(0)
      7. hover_fly        (0.36 s, loop, airborne) — Sphingidae hummingbird hover (coupled in-phase figure-8 + tip whip)
      8. feed_sip         (1.44 s, loop, airborne) — 4 exact hover cycles uncurling 3-bone coiled proboscis to sip!
      9. cruise_fly       (0.34 s, loop, airborne) — streamlined high-speed nocturnal migration flight
     10. land             (0.80 s, hold, air->gnd) — nose-up braking flare, 6-leg deploy onto y=0, delta cloak fold
     11. death            (0.80 s, hold, grounded) — clean inward leg curl & slack wings safely above y=0.000

Run:
    python tools/deaths_head_hawk_moth_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import deaths_head_hawk_moth_models as moth_mod  # noqa: E402
from prey_batch1_anims import SixLegRig, _unwrap_clip_rotations, LEG_KEYS  # noqa: E402
from model_parts import (  # noqa: E402
    clip as build_clip, animations, geo, write_assets, paint_faces, png,
)
from motion_kit import ease  # noqa: E402


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / max(1e-6, b - a)))
    return t * t * (3.0 - 2.0 * t)


# =============================================================================
# SPHINGIDAE COUPLED IN-PHASE 4-WING AERODYNAMICS & DELTA-CLOAK FOLDING
# =============================================================================
# Rest geo has all 4 wings at [0, 0, 0] (spread horizontal reference).
# GeckoLib Euler signs (verified in tools/model_parts.py):
#   +rotX = PRONATE (leading edge -Z pitches DOWN on downstroke)
#   -rotX = SUPINATE (leading edge -Z pitches UP on upstroke)
#   +s * rotY = SWEEP FORWARD (-Z);   -s * rotY = SWEEP BACK (+Z)
#   -s * rotZ = FLAP UP (+Y);         +s * rotZ = FLAP DOWN (-Y)

WALK_SPEED_PX = 6.50  # 6.50 px/s * 0.150 / 16 = 0.06094 blocks/s (plump bark-crawling moth pace!)
WALK_SPEED_B  = round(WALK_SPEED_PX * moth_mod.MODEL_SCALE / 16.0, 5)


def _apply_delta_cloak(p, breathe=0.0, sway=0.0):
    """Sets the sleek A-frame delta tent posture hiding hindwings & framing 100% of the 3D skull."""
    for s, tag in ((1, "l"), (-1, "r")):
        p[f"forewing_{tag}"]["position"] = [round(s * 0.65, 3), round(0.20 + 0.04 * breathe, 3), 2.15]
        p[f"forewing_{tag}"]["rotation"] = [
            round(-10.0 + 0.6 * breathe, 3),
            round(s * (-61.0 + 0.8 * breathe + s * sway), 3),
            round(s * (22.0 - 0.9 * breathe), 3),
        ]
        p[f"forewing_{tag}_tip"]["rotation"] = [-2.0, round(s * -4.0, 3), round(s * 4.0, 3)]
        p[f"hindwing_{tag}"]["position"] = [round(s * -0.55, 3), -2.20, 1.65]
        p[f"hindwing_{tag}"]["rotation"] = [-8.0, round(s * -76.0, 3), round(s * 16.0, 3)]
        p[f"hindwing_{tag}_tip"]["rotation"] = [2.0, round(s * -6.0, 3), round(s * 6.0, 3)]


def _moth_wing_angles(
    ph, s,
    mid_elev=6.0, amp_flap=30.0,
    base_sweep=-2.0, amp_sweep=14.0, f8_amp=4.0,
    pronate_deg=24.0, supinate_deg=-38.0, pitch_sharp=2.1,
    tip_bend_amp=14.0, tip_twist_amp=10.0, tip_sweep_amp=4.0,
    base_camber=-2.5,
    env=1.0,
):
    """Sphingidae hummingbird-style hovering & fast-cruise wingbeat kernel.
    ph=0: top of stroke; ph=pi/2: peak downstroke; ph=pi: bottom; ph=3pi/2: peak upstroke.
    """
    c1 = math.cos(ph)
    c2 = math.cos(2.0 * ph)
    elev = mid_elev + env * amp_flap * (c1 + 0.08 * c2)
    sweep = base_sweep + env * (-amp_sweep * c1 + f8_amp * math.sin(2.0 * ph))

    s1 = math.sin(ph)
    sq = math.tanh(pitch_sharp * s1) / math.tanh(pitch_sharp)
    mid_p = 0.5 * (pronate_deg + supinate_deg)
    half_p = 0.5 * (pronate_deg - supinate_deg)
    pitch = env * (mid_p + half_p * sq)

    s_lag = math.sin(ph - 0.30)
    tip_elev = base_camber + env * (tip_bend_amp * s_lag)
    tip_pitch = env * (-tip_twist_amp * math.sin(ph - 0.22))
    tip_sweep = env * (-tip_sweep_amp * s_lag)

    return (
        [round(pitch, 3), round(s * sweep, 3), round(-s * elev, 3)],
        [round(tip_pitch, 3), round(s * tip_sweep, 3), round(-s * tip_elev, 3)],
    )


def _apply_coupled_wings(p, ph, fore_kw, hind_kw, hind_lag=0.18, env=1.0):
    """Applies Sphingidae frenulum-coupled 4-wing beats (hindwings tightly in-phase with tiny 10-deg lag!)."""
    for s, tag in ((1, "l"), (-1, "r")):
        fr, ft = _moth_wing_angles(ph, s, env=env, **fore_kw)
        hr, ht = _moth_wing_angles(ph - hind_lag, s, env=env, **hind_kw)
        p[f"forewing_{tag}"]["rotation"] = fr
        p[f"forewing_{tag}_tip"]["rotation"] = ft
        p[f"hindwing_{tag}"]["rotation"] = hr
        p[f"hindwing_{tag}_tip"]["rotation"] = ht


def _set_tucked_flight_legs(rig, p, tuck_u, wobble_ph=0.0, wobble_amp=0.0):
    """Folds all 6 furry moth legs cleanly up against the plush ventral sternum in flight!"""
    for key in LEG_KEYS:
        idx = int(key[1])
        wob = wobble_amp * math.sin(wobble_ph + idx * 1.0)
        if idx == 1:
            psi_d, a1_d, a2_d, a3_d = -16.0, 26.0, -64.0, -24.0
        elif idx == 2:
            psi_d, a1_d, a2_d, a3_d = -20.0, 22.0, -68.0, -26.0
        else:
            psi_d, a1_d, a2_d, a3_d = -22.0, 18.0, -72.0, -24.0
        rig.set_leg_fk(
            p, key,
            psi_d * tuck_u,
            (a1_d + wob) * tuck_u,
            (a2_d - wob * 0.5) * tuck_u,
            a3_d * tuck_u,
            body_comp=False,
        )


def _set_proboscis_uncurl(p, u):
    """Uncurls the 3-bone watch-spring coiled proboscis smoothly from coiled (u=0) -> straight straw (u=1)!
    Rest rotations are [82, 104, 108]; additive [-66, -104, -108] points straight forward-down!
    """
    u = max(0.0, min(1.0, u))
    p["proboscis_1"]["rotation"] = [round(-66.0 * u, 3), 0.0, 0.0]
    p["proboscis_2"]["rotation"] = [round(-104.0 * u, 3), 0.0, 0.0]
    p["proboscis_3"]["rotation"] = [round(-108.0 * u, 3), 0.0, 0.0]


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
# BUILD ALL 11 AFRICAN DEATH'S-HEAD HAWK MOTH CLIPS
# =============================================================================
def build_moth_clips(bones):
    rig = SixLegRig(bones)

    # Shared Sphingidae coupled-wing presets (exact seamless transitions across hover <-> takeoff/land/feed_sip!)
    HOVER_FORE = dict(
        mid_elev=7.0, amp_flap=31.0, base_sweep=3.0, amp_sweep=15.0, f8_amp=4.2,
        pronate_deg=24.0, supinate_deg=-40.0, pitch_sharp=2.1,
        tip_bend_amp=15.0, tip_twist_amp=10.5, tip_sweep_amp=4.2, base_camber=-2.5,
    )
    HOVER_HIND = dict(
        mid_elev=2.0, amp_flap=27.0, base_sweep=-2.0, amp_sweep=11.0, f8_amp=3.2,
        pronate_deg=20.0, supinate_deg=-34.0, pitch_sharp=2.0,
        tip_bend_amp=11.0, tip_twist_amp=8.0, tip_sweep_amp=3.0, base_camber=-2.0,
    )

    CRUISE_FORE = dict(
        mid_elev=5.0, amp_flap=27.0, base_sweep=-8.0, amp_sweep=12.0, f8_amp=3.0,
        pronate_deg=20.0, supinate_deg=-32.0, pitch_sharp=2.0,
        tip_bend_amp=14.0, tip_twist_amp=9.0, tip_sweep_amp=3.8, base_camber=-3.0,
    )
    CRUISE_HIND = dict(
        mid_elev=1.0, amp_flap=23.0, base_sweep=-10.0, amp_sweep=9.0, f8_amp=2.4,
        pronate_deg=17.0, supinate_deg=-27.0, pitch_sharp=1.9,
        tip_bend_amp=10.0, tip_twist_amp=7.0, tip_sweep_amp=2.8, base_camber=-2.2,
    )

    # -------------------------------------------------------------------------
    # 1. IDLE_PERCH (3.20 s, loop, grounded, exact y=0 pinned 6 legs!)
    # -------------------------------------------------------------------------
    def _idle_perch(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        br = math.sin(ph)
        br2 = math.sin(2.0 * ph)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(0.14 * br, 3), 0.0]
        p["body"]["rotation"] = [round(-0.8 * br, 3), 0.0, 0.0]
        p["thorax_skull"]["position"] = [0.0, round(0.05 * br, 3), 0.0]

        # Subtle nocturnal alert head look & antenna scent-sweeps
        look = 4.5 * math.sin(ph - 0.5) * (0.6 + 0.4 * math.cos(2.0 * ph))
        p["head"]["rotation"] = [round(1.6 * br, 3), round(look, 3), round(0.8 * math.sin(ph), 3)]
        for s, tag in ((1, "l"), (-1, "r")):
            tw = 5.5 * math.sin(2.0 * ph + (0.0 if s > 0 else 1.4))
            p[f"antenna_{tag}"]["rotation"] = [round(8.0 + 2.5 * br, 3), round(s * (-22.0 + tw), 3), round(s * 14.0, 3)]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(2.0 * br2, 3), round(s * (0.6 * tw), 3), 0.0]

        # Rhythmic breathing pump cascading down the 3-bone bee-mimic abdomen
        p["abdomen_1"]["rotation"] = [round(1.8 * br, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(2.0 * math.sin(ph - 0.45), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(2.2 * math.sin(ph - 0.90), 3), 0.0, 0.0]

        _apply_delta_cloak(p, breathe=br)
        rig.pin_all_legs(p)
        return p

    p_perch0 = _idle_perch(0.0, 3.20)

    # -------------------------------------------------------------------------
    # 2. WALK (1.00 s, loop, grounded, exact 0.00 px foot-slide tripod bark crawl!)
    # -------------------------------------------------------------------------
    def _walk(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        # Chunky waddling nocturnal moth gait (gentle 2x bounce + subtle side sway)
        bob = 0.24 * math.sin(2.0 * ph)
        sway = 1.6 * math.sin(ph)
        p["body"]["position"] = [round(0.22 * math.sin(ph), 3), round(bob, 3), 0.0]
        p["body"]["rotation"] = [round(-1.2 + 1.0 * math.cos(2.0 * ph), 3), round(sway * 0.7, 3), round(sway * 0.85, 3)]
        p["head"]["rotation"] = [round(1.5 - 0.8 * math.cos(2.0 * ph), 3), round(-sway * 0.8, 3), 0.0]

        # Antennae sweep ahead probing bark/honeycomb while walking
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [
                round(12.0 + 4.0 * math.sin(ph + (0.0 if s > 0 else math.pi)), 3),
                round(s * (-10.0 + 6.0 * math.cos(ph)), 3),
                round(s * 6.0, 3),
            ]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(4.0 * math.sin(ph), 3), 0.0, 0.0]

        p["abdomen_1"]["rotation"] = [round(1.4 * math.sin(2.0 * ph - 0.4), 3), round(-sway * 0.5, 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(1.5 * math.sin(2.0 * ph - 0.8), 3), round(-sway * 0.6, 3), 0.0]
        p["abdomen_3"]["rotation"] = [round(1.6 * math.sin(2.0 * ph - 1.2), 3), round(-sway * 0.7, 3), 0.0]

        _apply_delta_cloak(p, breathe=0.5 * math.sin(2.0 * ph), sway=sway * 0.7)
        rig.solve_tripod_gait(p, t, L, WALK_SPEED_PX, duty=0.60, lift_h=1.45, x_flare=0.25)
        return p

    # -------------------------------------------------------------------------
    # 3-5. THREAT_SQUEAK_IN / THREAT_SQUEAK / THREAT_SQUEAK_OUT
    #      Signature Acherontia atropos startle wing-flash + mouse squeak!
    # -------------------------------------------------------------------------
    def _threat_squeak(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        # Two sharp squeak bursts per 1.60 s loop!
        burst = max(0.0, math.sin(2.0 * ph)) ** 1.6
        shiver = math.sin(10.0 * ph) * (0.35 + 0.65 * burst)
        p = rig.empty_pose()

        # Reared defensive chest + subtle 3D skull heave during squeak!
        p["body"]["position"] = [0.0, round(0.75 + 0.35 * burst, 3), 0.0]
        p["body"]["rotation"] = [round(-8.5 - 4.0 * burst, 3), 0.0, round(1.2 * shiver, 3)]
        p["thorax_skull"]["position"] = [0.0, round(0.18 * burst, 3), 0.0]
        p["head"]["rotation"] = [round(7.5 + 3.0 * burst, 3), 0.0, 0.0]

        # Aggressive warning abdomen arch & rhythmic squeak pumping!
        p["abdomen_1"]["rotation"] = [round(7.0 + 5.0 * burst, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(6.0 + 5.5 * burst, 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(5.0 + 5.0 * burst, 3), 0.0, 0.0]

        # Antennae splayed wide forward in alert threat
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-8.0 - 4.0 * burst, 3), round(s * 14.0, 3), round(s * -8.0, 3)]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(-4.0 * burst, 3), round(s * 6.0, 3), 0.0]

        # Forewings snapped HIGH & FORWARD flashing the glowing golden-saffron chevron hindwings!
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"forewing_{tag}"]["rotation"] = [
                round(-12.0 - 5.0 * burst, 3),
                round(s * (8.0 + 4.0 * burst), 3),
                round(s * (-24.0 - 10.0 * burst + 6.5 * shiver), 3),
            ]
            p[f"forewing_{tag}_tip"]["rotation"] = [
                round(-4.0, 3),
                round(s * 2.0, 3),
                round(s * (-6.0 - 3.5 * shiver), 3),
            ]
            p[f"hindwing_{tag}"]["rotation"] = [
                round(-4.0 - 3.0 * burst, 3),
                round(s * (-2.0 + 3.0 * burst), 3),
                round(s * (-10.0 - 6.0 * burst + 4.5 * shiver), 3),
            ]
            p[f"hindwing_{tag}_tip"]["rotation"] = [0.0, 0.0, round(s * (-3.0 - 2.5 * shiver), 3)]

        # Subtle nervous proboscis half-twitch during squeak bursts
        _set_proboscis_uncurl(p, 0.14 * burst)
        rig.pin_all_legs(p)
        return p

    p_threat0 = _threat_squeak(0.0, 1.60)

    def _threat_blend(u):
        p = _blend_poses(rig, p_perch0, p_threat0, smoothstep(0.0, 1.0, u))
        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 6. HOVER_FLY (0.36 s, loop, airborne — Sphingidae Hummingbird Hover!)
    # -------------------------------------------------------------------------
    def _hover_fly(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        # Steep hummingbird-hover pitch (~18 deg nose-up) + tight inertial counter-bob!
        bob_y = 0.42 * math.sin(ph - 0.55)
        pitch = -18.0 + 2.2 * math.cos(ph)
        p["body"]["position"] = [0.0, round(6.50 + bob_y, 3), 0.0]
        p["body"]["rotation"] = [round(pitch, 3), 0.0, 0.0]

        # Gimbal-stabilized head staying level while thorax pitches up!
        p["head"]["rotation"] = [round(-pitch * 0.72, 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-6.0 + 2.0 * math.sin(ph), 3), round(s * 6.0, 3), 0.0]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(2.5 * math.sin(ph - 0.4), 3), 0.0, 0.0]

        # Gracefully arched counter-balancing torpedo abdomen
        p["abdomen_1"]["rotation"] = [round(8.0 + 1.8 * math.sin(ph - 0.4), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(7.5 + 2.0 * math.sin(ph - 0.8), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(6.0 + 2.2 * math.sin(ph - 1.2), 3), 0.0, 0.0]

        _apply_coupled_wings(p, ph, HOVER_FORE, HOVER_HIND, hind_lag=0.18)
        _set_tucked_flight_legs(rig, p, 1.0, wobble_ph=ph, wobble_amp=1.2)
        return p

    p_hover0 = _hover_fly(0.0, 0.36)

    # -------------------------------------------------------------------------
    # 7. FEED_SIP (1.44 s = 4 exact hover cycles, loop, airborne — Nectar / Beehive Raid!)
    # -------------------------------------------------------------------------
    def _feed_sip(t, L):
        u = (t / L) % 1.0
        # 4 exact hover cycles -> exact 0.000-deg phase seam with hover_fly!
        ph = 2.0 * math.pi * ((u * 4.0) % 1.0)
        sip_wave = math.sin(math.pi * u) ** 1.3  # reaches forward smoothly mid-loop & recoils cleanly at seam!
        drink_pulse = 0.5 + 0.5 * math.sin(4.0 * math.pi * u)
        p = rig.empty_pose()

        bob_y = 0.38 * math.sin(ph - 0.55)
        pitch = -18.0 + 5.5 * sip_wave + 2.0 * math.cos(ph)
        p["body"]["position"] = [0.0, round(6.50 + bob_y - 0.55 * sip_wave, 3), round(-1.10 * sip_wave, 3)]
        p["body"]["rotation"] = [round(pitch, 3), 0.0, 0.0]

        # Head aims cleanly forward-down at flower / honeycomb while proboscis uncurls!
        p["head"]["rotation"] = [round(-pitch * 0.72 + 4.0 * sip_wave + 2.0 * drink_pulse * sip_wave, 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-6.0 - 4.0 * sip_wave, 3), round(s * (6.0 + 8.0 * sip_wave), 3), 0.0]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(3.0 * sip_wave, 3), 0.0, 0.0]

        # Uncurl the 3-bone watch-spring proboscis straight out to drink!
        _set_proboscis_uncurl(p, 0.96 * sip_wave)

        # Gentle drinking pump along abdomen
        p["abdomen_1"]["rotation"] = [round(8.0 + 2.5 * sip_wave * drink_pulse + 1.8 * math.sin(ph - 0.4), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(7.5 + 2.2 * sip_wave * drink_pulse + 2.0 * math.sin(ph - 0.8), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(6.0 + 2.0 * sip_wave * drink_pulse + 2.2 * math.sin(ph - 1.2), 3), 0.0, 0.0]

        _apply_coupled_wings(p, ph, HOVER_FORE, HOVER_HIND, hind_lag=0.18)
        _set_tucked_flight_legs(rig, p, 1.0, wobble_ph=ph, wobble_amp=1.0)
        return p

    # -------------------------------------------------------------------------
    # 8. CRUISE_FLY (0.34 s, loop, airborne — High-Speed Nocturnal Hawkmoth Flight!)
    # -------------------------------------------------------------------------
    def _cruise_fly(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        bob_y = 0.28 * math.sin(ph - 0.50)
        pitch = 4.5 + 1.8 * math.cos(ph)  # sleek streamlined forward nose-down dive!
        p["body"]["position"] = [0.0, round(6.50 + bob_y, 3), 0.0]
        p["body"]["rotation"] = [round(pitch, 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(-pitch * 0.80, 3), 0.0, 0.0]

        # Antennae swept cleanly back in the nocturnal slipstream!
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(10.0, 3), round(s * -24.0, 3), round(s * 8.0, 3)]
            p[f"antenna_{tag}_tip"]["rotation"] = [4.0, round(s * -10.0, 3), 0.0]

        # Straight aerodynamic torpedo abdomen with minimal tail wave
        p["abdomen_1"]["rotation"] = [round(-2.0 + 1.2 * math.sin(ph - 0.35), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-1.5 + 1.4 * math.sin(ph - 0.70), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(-1.0 + 1.6 * math.sin(ph - 1.05), 3), 0.0, 0.0]

        _apply_coupled_wings(p, ph, CRUISE_FORE, CRUISE_HIND, hind_lag=0.16)
        _set_tucked_flight_legs(rig, p, 1.0, wobble_ph=ph, wobble_amp=0.8)
        return p

    # -------------------------------------------------------------------------
    # 9. TAKEOFF (0.85 s, hold, grounded -> air, exact seam idle_perch(0) -> hover_fly(0)!)
    # -------------------------------------------------------------------------
    def _takeoff(t, L):
        u = max(0.0, min(1.0, t / L))

        # Phase 1 (0.00..0.36): brief launch crouch & smooth unfolding of delta wings -> spread ready!
        # Phase 2 (0.36..1.00): 2 powerful coupled hawkmoth wingbeats lifting smoothly into hover_fly(0)!
        unfold = smoothstep(0.06, 0.38, u)
        crouch = math.sin(math.pi * smoothstep(0.0, 0.36, u))
        lift   = smoothstep(0.32, 0.92, u)
        tuck   = smoothstep(0.36, 0.80, u)

        # Build the airborne hover-launch pose first
        p_air = rig.empty_pose()
        beat_u = smoothstep(0.34, 1.0, u)
        ph = 2.0 * math.pi * (2.0 * beat_u)  # 2 complete strokes ending at ph=4*pi == 0!
        beat_env = smoothstep(0.28, 0.50, u)

        body_y = -0.65 * crouch * (1.0 - lift) + 6.50 * lift + 0.35 * beat_env * math.sin(ph - 0.55)
        pitch = -4.0 * crouch * (1.0 - lift) - 18.0 * lift + 2.0 * beat_env * math.cos(ph)
        p_air["body"]["position"] = [0.0, round(body_y, 3), 0.0]
        p_air["body"]["rotation"] = [round(pitch, 3), 0.0, 0.0]
        p_air["head"]["rotation"] = [round(-pitch * 0.72, 3), 0.0, 0.0]
        p_air["abdomen_1"]["rotation"] = [round(8.0 * lift, 3), 0.0, 0.0]
        p_air["abdomen_2"]["rotation"] = [round(7.5 * lift, 3), 0.0, 0.0]
        p_air["abdomen_3"]["rotation"] = [round(6.0 * lift, 3), 0.0, 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p_air[f"antenna_{tag}"]["rotation"] = [round(8.0 * (1.0 - unfold) - 6.0 * unfold, 3), round(s * (-22.0 * (1.0 - unfold) + 6.0 * unfold), 3), round(s * 14.0 * (1.0 - unfold), 3)]

        # Smoothly unfold wings from delta cloak -> high-cocked flight strokes!
        p_cloak = rig.empty_pose()
        _apply_delta_cloak(p_cloak)
        p_stroke = rig.empty_pose()
        _apply_coupled_wings(p_stroke, ph, HOVER_FORE, HOVER_HIND, hind_lag=0.18, env=beat_env)
        for bn in ("forewing_l", "forewing_r", "forewing_l_tip", "forewing_r_tip",
                   "hindwing_l", "hindwing_r", "hindwing_l_tip", "hindwing_r_tip"):
            for ch in ("position", "rotation"):
                va = p_cloak[bn].get(ch, [0.0, 0.0, 0.0])
                vb = p_stroke[bn].get(ch, [0.0, 0.0, 0.0])
                p_air[bn][ch] = [round(va[k] * (1.0 - unfold) + vb[k] * unfold, 3) for k in range(3)]

        # Blend legs cleanly from y=0 pinned stance -> tucked flight legs once airborne!
        _set_tucked_flight_legs(rig, p_air, tuck, wobble_ph=ph, wobble_amp=1.2 * beat_env)
        if tuck < 0.999:
            p_gnd = rig.empty_pose()
            p_gnd["body"]["position"] = [0.0, round(-0.65 * crouch * (1.0 - lift), 3), 0.0]
            p_gnd["body"]["rotation"] = [round(-4.0 * crouch * (1.0 - lift), 3), 0.0, 0.0]
            rig.pin_all_legs(p_gnd)
            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    rg = p_gnd[bn]["rotation"]
                    ra = p_air[bn]["rotation"]
                    p_air[bn]["rotation"] = [round(rg[k] * (1.0 - tuck) + ra[k] * tuck, 3) for k in range(3)]

        # Exact seamless entry from idle_perch(0) and exact exit into hover_fly(0)!
        if u < 0.08:
            return _blend_poses(rig, p_perch0, p_air, smoothstep(0.0, 0.08, u))
        if u > 0.86:
            return _blend_poses(rig, p_air, p_hover0, smoothstep(0.86, 1.0, u))
        return p_air

    # -------------------------------------------------------------------------
    # 10. LAND (0.80 s, hold, air -> grounded, exact seam hover_fly(0) -> idle_perch(0)!)
    # -------------------------------------------------------------------------
    def _land(t, L):
        u = max(0.0, min(1.0, t / L))
        drop = 1.0 - smoothstep(0.04, 0.66, u)
        flare = math.sin(math.pi * smoothstep(0.05, 0.65, u))
        cush = math.sin(math.pi * smoothstep(0.60, 0.90, u))
        fold = smoothstep(0.56, 0.94, u)
        gear_tuck = 1.0 - smoothstep(0.24, 0.66, u)

        beat_u = smoothstep(0.0, 0.64, u)
        ph = 2.0 * math.pi * (2.0 * beat_u)
        beat_env = 1.0 - smoothstep(0.46, 0.68, u)

        p_air = rig.empty_pose()
        body_y = 6.50 * drop - 0.50 * cush + 0.30 * beat_env * math.sin(ph - 0.55)
        pitch = -18.0 * drop - 8.0 * flare - 2.0 * cush
        p_air["body"]["position"] = [0.0, round(body_y, 3), 0.0]
        p_air["body"]["rotation"] = [round(pitch, 3), 0.0, 0.0]
        p_air["head"]["rotation"] = [round(-pitch * 0.72, 3), 0.0, 0.0]
        p_air["abdomen_1"]["rotation"] = [round(8.0 * drop + 3.0 * flare, 3), 0.0, 0.0]
        p_air["abdomen_2"]["rotation"] = [round(7.5 * drop + 2.5 * flare, 3), 0.0, 0.0]
        p_air["abdomen_3"]["rotation"] = [round(6.0 * drop + 2.0 * flare, 3), 0.0, 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p_air[f"antenna_{tag}"]["rotation"] = [round(-6.0 * (1.0 - fold) + 8.0 * fold, 3), round(s * (6.0 * (1.0 - fold) - 22.0 * fold), 3), round(s * 14.0 * fold, 3)]

        # Smoothly fold wings from decelerating hover strokes -> sleek A-frame delta cloak!
        p_cloak = rig.empty_pose()
        _apply_delta_cloak(p_cloak)
        p_stroke = rig.empty_pose()
        _apply_coupled_wings(p_stroke, ph, HOVER_FORE, HOVER_HIND, hind_lag=0.18, env=beat_env)
        for bn in ("forewing_l", "forewing_r", "forewing_l_tip", "forewing_r_tip",
                   "hindwing_l", "hindwing_r", "hindwing_l_tip", "hindwing_r_tip"):
            for ch in ("position", "rotation"):
                va = p_stroke[bn].get(ch, [0.0, 0.0, 0.0])
                vb = p_cloak[bn].get(ch, [0.0, 0.0, 0.0])
                p_air[bn][ch] = [round(va[k] * (1.0 - fold) + vb[k] * fold, 3) for k in range(3)]

        _set_tucked_flight_legs(rig, p_air, gear_tuck, wobble_ph=ph, wobble_amp=1.2 * beat_env)
        if gear_tuck < 0.999:
            p_gnd = rig.empty_pose()
            p_gnd["body"]["position"] = [0.0, round(-0.50 * cush, 3), 0.0]
            p_gnd["body"]["rotation"] = [round(-2.0 * cush, 3), 0.0, 0.0]
            rig.pin_all_legs(p_gnd)
            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    rg = p_gnd[bn]["rotation"]
                    ra = p_air[bn]["rotation"]
                    p_air[bn]["rotation"] = [round(rg[k] * (1.0 - gear_tuck) + ra[k] * gear_tuck, 3) for k in range(3)]

        if u < 0.08:
            return _blend_poses(rig, p_hover0, p_air, smoothstep(0.0, 0.08, u))
        if u > 0.86:
            return _blend_poses(rig, p_air, p_perch0, smoothstep(0.86, 1.0, u))
        return p_air

    # -------------------------------------------------------------------------
    # 11. DEATH (0.80 s, hold, grounded — exact seam from idle_perch(0), 0.00 px below y=0!)
    # -------------------------------------------------------------------------
    def _death(t, L):
        u = ease(t / L)
        u_leg = smoothstep(0.0, 0.52, t / L)   # curl legs cleanly inward BEFORE body settles down!
        u_drop = smoothstep(0.18, 1.0, t / L)
        p_end = rig.empty_pose()
        p_end["body"]["position"] = [0.0, round(-2.65 * u_drop, 3), 0.0]
        p_end["body"]["rotation"] = [round(-2.5 * u, 3), 0.0, round(8.0 * u, 3)]
        p_end["head"]["rotation"] = [round(-2.0 * u, 3), round(-7.0 * u, 3), round(4.0 * u, 3)]
        p_end["abdomen_1"]["rotation"] = [round(2.0 * u, 3), round(4.0 * u, 3), 0.0]
        p_end["abdomen_2"]["rotation"] = [round(2.5 * u, 3), round(5.0 * u, 3), 0.0]
        p_end["abdomen_3"]["rotation"] = [round(2.0 * u, 3), round(4.0 * u, 3), 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p_end[f"antenna_{tag}"]["rotation"] = [round(8.0 + 10.0 * u, 3), round(s * (-22.0 - 14.0 * u), 3), round(s * (14.0 + 4.0 * u), 3)]
        # Blend wings smoothly from delta cloak into slack upturned death slump cleanly above y=0!
        p_cloak = rig.empty_pose()
        _apply_delta_cloak(p_cloak)
        wing_targets = {
            "forewing_l":     ([0.0, 0.0, 0.0], [ 8.0, -28.0, -16.0]),
            "forewing_r":     ([0.0, 0.0, 0.0], [ 6.0,  34.0,  12.0]),
            "forewing_l_tip": ([0.0, 0.0, 0.0], [ 0.0,   0.0,  -4.0]),
            "forewing_r_tip": ([0.0, 0.0, 0.0], [ 0.0,   0.0,   4.0]),
            "hindwing_l":     ([0.0, 0.0, 0.0], [ 6.0, -34.0, -12.0]),
            "hindwing_r":     ([0.0, 0.0, 0.0], [ 5.0,  38.0,  10.0]),
            "hindwing_l_tip": ([0.0, 0.0, 0.0], [ 0.0,   0.0,   0.0]),
            "hindwing_r_tip": ([0.0, 0.0, 0.0], [ 0.0,   0.0,   0.0]),
        }
        for bn, (tp, tr) in wing_targets.items():
            sp = p_cloak[bn].get("position", [0.0, 0.0, 0.0])
            sr = p_cloak[bn].get("rotation", [0.0, 0.0, 0.0])
            p_end[bn]["position"] = [round(sp[k] * (1.0 - u) + tp[k] * u, 3) for k in range(3)]
            p_end[bn]["rotation"] = [round(sr[k] * (1.0 - u) + tr[k] * u, 3) for k in range(3)]
        for key in LEG_KEYS:
            rig.set_leg_fk(p_end, key, -18.0 * u_leg, 44.0 * u_leg, -92.0 * u_leg, -44.0 * u_leg, body_comp=False)
        return p_end

    clips = {
        "idle_perch":        build_clip(3.20, lambda t: _idle_perch(t, 3.20),          32, loop=True),
        "walk":              build_clip(1.00, lambda t: _walk(t, 1.00),                24, loop=True),
        "threat_squeak_in":  build_clip(0.45, lambda t: _threat_blend(t / 0.45),       14, loop="hold"),
        "threat_squeak":     build_clip(1.60, lambda t: _threat_squeak(t, 1.60),       32, loop=True),
        "threat_squeak_out": build_clip(0.45, lambda t: _threat_blend(1.0 - t / 0.45), 14, loop="hold"),
        "takeoff":           build_clip(0.85, lambda t: _takeoff(t, 0.85),             34, loop="hold"),
        "hover_fly":         build_clip(0.36, lambda t: _hover_fly(t, 0.36),           24, loop=True),
        "feed_sip":          build_clip(1.44, lambda t: _feed_sip(t, 1.44),            48, loop=True),
        "cruise_fly":        build_clip(0.34, lambda t: _cruise_fly(t, 0.34),          24, loop=True),
        "land":              build_clip(0.80, lambda t: _land(t, 0.80),                32, loop="hold"),
        "death":             build_clip(0.80, lambda t: _death(t, 0.80),               16, loop="hold"),
    }
    for c in clips.values():
        _unwrap_clip_rotations(c)
    return clips


def build_body_plan(bones):
    return {
        "model": "deaths_head_hawk_moth",
        "about": (
            "African Death's-Head Hawk Moth (Acherontia atropos) — Prey Batch 2 (#2 of 4), "
            "0.34b body x 0.60b 4-wing span at MODEL_SCALE=0.150, 268/300 boxes, 32-cube sculpted "
            "3D relief thorax skull, solid stepped-voxel wings, 2 shared-geo 512x512 coats, 11 clips."
        ),
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": [],
            "antennae": {
                "left":  ["antenna_l", "antenna_l_tip"],
                "right": ["antenna_r", "antenna_r_tip"],
            },
        },
        "chain": ["head", "body", "abdomen_1", "abdomen_2", "abdomen_3"],
        "legs": {
            k: [f"leg_{k}_femur", f"leg_{k}_tibia", f"leg_{k}_tarsus"]
            for k in LEG_KEYS
        },
        "bones": {b["name"]: b["name"] for b in bones},
        "checks": {
            "about": "Offline checks for tools/clip_check.py (MODEL_SCALE=0.150 -> px=0.009375 blocks/px).",
            "px": round(moth_mod.MODEL_SCALE / 16.0, 7),
            "blend": 4,
            "walks": {"walk": WALK_SPEED_PX},
            "air": ["hover_fly", "feed_sip", "cruise_fly"],
            "feet_parts": ["tarsus"],
            "feet_free": ["takeoff", "hover_fly", "feed_sip", "cruise_fly", "land", "death"],
            "feet_up_ok": {
                "takeoff": "*",
                "hover_fly": "*",
                "feed_sip": "*",
                "cruise_fly": "*",
                "land": "*",
                "death": "*",
            },
            "tuck_ok": ["takeoff", "hover_fly", "feed_sip", "cruise_fly", "land", "death"],
            "body_bones": ["body"],
            "ground_clear": 1.2,
            "switches": [
                ["idle_perch",        "walk"],
                ["walk",              "idle_perch"],
                ["idle_perch",        "threat_squeak_in"],
                ["threat_squeak_in",  "threat_squeak"],
                ["threat_squeak",     "threat_squeak_out"],
                ["threat_squeak_out", "idle_perch"],
                ["idle_perch",        "takeoff"],
                ["takeoff",           "hover_fly"],
                ["hover_fly",         "feed_sip"],
                ["feed_sip",          "hover_fly"],
                ["hover_fly",         "cruise_fly"],
                ["cruise_fly",        "hover_fly"],
                ["hover_fly",         "land"],
                ["land",              "idle_perch"],
                ["idle_perch",        "death"],
            ],
        },
    }


def main():
    raw_bones = moth_mod.build_bones()
    clips = build_moth_clips(raw_bones)
    plan = build_body_plan(raw_bones)

    # Paint BOTH shared-geo coats on the exact same 512x512 UV layout!
    ub_classic, rows_classic, tw, th = paint_faces(
        raw_bones, moth_mod.TEXELS, moth_mod.make_paint_moth("savanna_gold"), world_coords=False,
    )
    _, rows_mid, tw2, th2 = paint_faces(
        raw_bones, moth_mod.TEXELS, moth_mod.make_paint_moth("obsidian_midnight"), world_coords=False,
    )
    assert (tw, th) == (tw2, th2), "Shared-geo coats must share exact texture dimensions!"

    files = {
        "geo/entity/deaths_head_hawk_moth.geo.json":              geo("deaths_head_hawk_moth", ub_classic, tw, th, (0.75, 0.30, [0.0, 0.12, 0.04])),
        "textures/entity/deaths_head_hawk_moth.png":              png(rows_classic),
        "textures/entity/deaths_head_hawk_moth_midnight.png":     png(rows_mid),
        "animations/entity/deaths_head_hawk_moth.animation.json": animations(clips),
        "body_plans/deaths_head_hawk_moth.json":                  plan,
    }
    write_assets(files, mod="savanna", faces=True)

    # Register in body_plans/index.json if not already listed
    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    idx_data = json.loads(idx_path.read_text(encoding="utf-8"))
    if "deaths_head_hawk_moth" not in idx_data["plans"]:
        idx_data["plans"].append("deaths_head_hawk_moth")
        idx_path.write_text(json.dumps(idx_data, indent=1) + "\n", encoding="utf-8")
        print("registered deaths_head_hawk_moth in body_plans/index.json")

    print(f"Exported African Death's-Head Hawk Moth: {len(raw_bones)} bones, "
          f"{sum(len(b.get('cubes', [])) for b in raw_bones)}/300 boxes, "
          f"2 coats ({tw}x{th} opaque PNG), {len(clips)} clips (walk={WALK_SPEED_B:.4f} b/s)!")


if __name__ == "__main__":
    main()
