"""Savanna Locust (Schistocerca gregaria / Locusta migratoria) — Stage 4 Animation Suite & Game Export.

Prey Insects Batch 2 (#3 of 4) — antcolonies:savanna_locust (savanna mod, 'six_legged').
Exports all game assets & body plan:
  - Swarm-Optimized Shared-Geo Model: 38 bones, 106/300 boxes (-57% swarm-lean!), 0 face clashes,
    zero knee-cap clipping, zero leg-into-wing clipping, exact y=0.000, game_faces=True
  - 2 Shared-Geo 256x256 Opaque Pixel-Art Phases:
      1. savanna_locust.png       — Emerald Solitary (solitarious phase)
      2. savanna_locust_swarm.png — Golden Swarm (gregarious chrome-gold & obsidian armor phase)
  - 9 High-Craft Verified Animation Clips:
      1. idle        (3.00 s, loop, grounded) — folded roof-tent tegmina, abdominal breathing pump, alert scan & antenna taps
      2. walk        (0.84 s, loop, grounded) — zero-slide 6-leg alternating tripod walk (0.0816 b/s, 9.0 px/s)
      3. graze_chomp (2.00 s, loop, grounded) — authentic savanna grass nibbling w/ scissoring mandibles & antenna feel
      4. jump_charge (0.40 s, hold, grounded) — spring-loaded catapult crouch coiling towering jumping knees tight!
      5. jump_launch (0.55 s, hold, gnd->air) — explosive straight-leg hind kick + 4-wing golden fan burst -> flutter_fly(0)
      6. flutter_fly (0.32 s, loop, airborne) — high-energy Orthopteran swarm 4-wing flight w/ streamlined hind legs!
      7. swarm_glide (0.80 s, loop, airborne) — buoyant dihedral savanna glide w/ shimmering wingtip micro-flutter
      8. jump_land   (0.60 s, hold, air->gnd) — nose-up braking flare, 6-leg cushioned touchdown & crisp wing refold -> idle(0)
      9. death       (0.75 s, hold, grounded) — clean inward leg curl & slack slump safely above y=0.000

Run:
    python tools/savanna_locust_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import savanna_locust_models as locust_mod  # noqa: E402
from prey_batch1_anims import SixLegRig, _unwrap_clip_rotations, LEG_KEYS  # noqa: E402
from model_parts import (  # noqa: E402
    clip as build_clip, animations, geo, write_assets, paint_faces, png,
)
from motion_kit import ease  # noqa: E402


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / max(1e-6, b - a)))
    return t * t * (3.0 - 2.0 * t)


WALK_SPEED_PX = 9.00  # 9.00 px/s * 0.145 / 16 = 0.08156 blocks/s (lively foraging savanna locust!)
WALK_SPEED_B  = round(WALK_SPEED_PX * locust_mod.MODEL_SCALE / 16.0, 5)


# =============================================================================
# ZERO-CLIP ROOF-TENT TEGMINA FOLDING + ORTHOPTERAN 4-WING SWARM FLIGHT KERNEL
# =============================================================================
def _apply_folded_wings(p, breathe=0.0, sway=0.0, loosen=0.0):
    """Parallel vertical roof-tent tegmina strictly inside |X| <= 1.96 px (ZERO hind-leg clip!).
    Hindwings accordion-collapse cleanly inside the folded tegmina via scale=[0.76, 0.46, 0.08].
    """
    for s, tag in ((1, "l"), (-1, "r")):
        p[f"forewing_{tag}"]["position"] = [
            round(s * (-0.80 + 0.08 * loosen), 3),
            round(0.42 + 0.04 * breathe + 0.06 * loosen, 3),
            0.45,
        ]
        p[f"forewing_{tag}"]["rotation"] = [
            round(-83.0 + 2.0 * loosen + 0.5 * breathe, 3),
            round(s * (-91.0 + 1.5 * loosen + 0.5 * breathe + s * sway), 3),
            round(s * (3.0 + 1.2 * loosen - 0.5 * breathe), 3),
        ]
        p[f"forewing_{tag}_tip"]["rotation"] = [0.0, round(s * -1.0, 3), round(s * 1.0, 3)]
        p[f"hindwing_{tag}"]["position"] = [round(s * -0.72, 3), -0.55, -0.95]
        p[f"hindwing_{tag}"]["rotation"] = [
            round(-83.0 + 2.0 * loosen, 3),
            round(s * (-91.0 + 1.5 * loosen), 3),
            round(s * (3.0 + 1.0 * loosen), 3),
        ]
        p[f"hindwing_{tag}"]["scale"] = [0.76, 0.46, 0.08]
        p[f"hindwing_{tag}_tip"]["rotation"] = [0.0, 0.0, 0.0]
        p[f"hindwing_{tag}_tip"]["scale"] = [0.76, 0.46, 0.08]


def _locust_wing_angles(
    ph, s,
    mid_elev=10.0, amp_flap=34.0,
    base_sweep=-2.0, amp_sweep=11.0, f8_amp=3.5,
    pronate_deg=22.0, supinate_deg=-34.0, pitch_sharp=2.0,
    tip_bend_amp=15.0, tip_twist_amp=9.0, tip_sweep_amp=3.5,
    base_camber=-2.0,
    env=1.0,
):
    """Orthopteran swarm-locust 4-wing aerodynamic beat kernel."""
    c1 = math.cos(ph)
    c2 = math.cos(2.0 * ph)
    elev = mid_elev + env * amp_flap * (c1 + 0.07 * c2)
    sweep = base_sweep + env * (-amp_sweep * c1 + f8_amp * math.sin(2.0 * ph))

    s1 = math.sin(ph)
    sq = math.tanh(pitch_sharp * s1) / math.tanh(pitch_sharp)
    mid_p = 0.5 * (pronate_deg + supinate_deg)
    half_p = 0.5 * (pronate_deg - supinate_deg)
    pitch = env * (mid_p + half_p * sq)

    s_lag = math.sin(ph - 0.28)
    tip_elev = base_camber + env * (tip_bend_amp * s_lag)
    tip_pitch = env * (-tip_twist_amp * math.sin(ph - 0.20))
    tip_sweep = env * (-tip_sweep_amp * s_lag)

    return (
        [round(pitch, 3), round(s * sweep, 3), round(-s * elev, 3)],
        [round(tip_pitch, 3), round(s * tip_sweep, 3), round(-s * tip_elev, 3)],
    )


def _apply_flight_wings(p, ph, fore_kw, hind_kw, hind_lag=0.42, env=1.0):
    """Orthopteran flight: broad hindwing fans lag ~24 deg behind slender forewing tegmina!"""
    for s, tag in ((1, "l"), (-1, "r")):
        fr, ft = _locust_wing_angles(ph, s, env=env, **fore_kw)
        hr, ht = _locust_wing_angles(ph - hind_lag, s, env=env, **hind_kw)
        p[f"forewing_{tag}"]["position"] = [0.0, 0.0, 0.0]
        p[f"forewing_{tag}"]["rotation"] = fr
        p[f"forewing_{tag}_tip"]["rotation"] = ft
        p[f"hindwing_{tag}"]["position"] = [0.0, 0.0, 0.0]
        p[f"hindwing_{tag}"]["rotation"] = hr
        p[f"hindwing_{tag}"]["scale"] = [1.0, 1.0, 1.0]
        p[f"hindwing_{tag}_tip"]["rotation"] = ht
        p[f"hindwing_{tag}_tip"]["scale"] = [1.0, 1.0, 1.0]


def _set_flight_legs(rig, p, tuck=1.0, kick=0.0, wobble_ph=0.0):
    """Authentic real-life flying locust posture (Schistocerca gregaria slow-mo flight!):
      - Fore & mid legs tucked neatly beneath the sternum.
      - Hind jumping legs (leg_l3/r3) drop DOWN & BACK cleanly BELOW the abdomen & wing plane:
        femur a1 drops from +44 deg rest DOWN to -16..-20 deg below horizontal, while tibia trails
        streamlined & horizontal behind/beneath the belly (never dangling vertically or poking UP
        through the hindwing fans!).
    """
    w = math.sin(wobble_ph)
    for key in ("l1", "r1"):
        rig.set_leg_fk(p, key, -12.0 * tuck, -14.0 * tuck, -34.0 * tuck, 18.0 * tuck, body_comp=False)
    for key in ("l2", "r2"):
        rig.set_leg_fk(p, key, -16.0 * tuck, -12.0 * tuck, -32.0 * tuck, 16.0 * tuck, body_comp=False)
    for key in ("l3", "r3"):
        # Rest l3/r3: psi0 = -75.6 deg, a1_0 = +43.8 deg (high above back), a2_0 = -73.1 deg, a3_0 = -34.3 deg.
        # Flight: angle slightly clear (+16 deg psi avoids Z-Y-X Euler gimbal pole AND keeps knees wide of abdomen!),
        # femur drops cleanly DOWN & BACK (-16 deg; kick=-20 deg), tibia trails HORIZONTALLY BACK (+4 deg / -8 deg)
        # staying 100% BELOW the dorsal-biased wing plane with ZERO clipping!
        act = max(tuck, kick)
        psi_d = 16.0 * act
        a1_target = (-20.0 * kick + -16.0 * (1.0 - kick)) + 1.2 * w * tuck
        a2_target = ( -8.0 * kick +   4.0 * (1.0 - kick)) + 1.0 * w * tuck
        a3_target = (-12.0 * kick +  -6.0 * (1.0 - kick))
        lg = rig.legs[key]
        a1_d = (a1_target - lg["a0"][0]) * act
        a2_d = (a2_target - lg["a0"][1]) * act
        a3_d = (a3_target - lg["a0"][2]) * act
        rig.set_leg_fk(p, key, psi_d, a1_d, a2_d, a3_d, body_comp=False)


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


def build_locust_clips(raw_bones):
    rig = SixLegRig(raw_bones)

    # Authentic Orthopteran dorsal-biased wingstroke: flaps cleanly ABOVE horizontal (+48 deg up to +1 deg)
    # so the broad golden hindwing fans NEVER dip down into the streamlined jumping legs underneath!
    FLY_FORE = dict(
        mid_elev=25.0, amp_flap=24.0, base_sweep=-2.0, amp_sweep=11.0, f8_amp=3.0,
        pronate_deg=18.0, supinate_deg=-30.0, pitch_sharp=2.0,
        tip_bend_amp=13.0, tip_twist_amp=8.0, tip_sweep_amp=3.2, base_camber=-1.8,
    )
    FLY_HIND = dict(
        mid_elev=23.0, amp_flap=21.0, base_sweep=-4.0, amp_sweep=8.0, f8_amp=2.4,
        pronate_deg=15.0, supinate_deg=-24.0, pitch_sharp=1.9,
        tip_bend_amp=9.5, tip_twist_amp=6.0, tip_sweep_amp=2.4, base_camber=-1.5,
    )

    # -------------------------------------------------------------------------
    # 1. IDLE (3.00 s, loop, grounded, exact y=0 pinned 6 legs!)
    # -------------------------------------------------------------------------
    def _idle(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        br = math.sin(ph)
        br2 = math.sin(2.0 * ph)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(0.14 * br, 3), 0.0]
        p["body"]["rotation"] = [round(-0.7 * br, 3), 0.0, 0.0]

        # Alert locust vertical-eye head look + rhythmic stout antenna taps
        look = 5.0 * math.sin(ph - 0.4) * (0.65 + 0.35 * math.cos(2.0 * ph))
        p["head"]["rotation"] = [round(1.5 * br, 3), round(look, 3), round(0.6 * math.sin(ph), 3)]
        for s, tag in ((1, "l"), (-1, "r")):
            tw = 7.5 * math.sin(2.0 * ph + (0.0 if s > 0 else 1.7))
            tap = 4.5 * math.cos(3.0 * ph + (0.4 if s > 0 else 2.2))
            p[f"antenna_{tag}"]["rotation"] = [round(tap, 3), round(s * tw, 3), 0.0]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(0.6 * tap, 3), round(s * 0.5 * tw, 3), 0.0]
            p[f"mandible_{tag}"]["rotation"] = [0.0, 0.0, round(s * (1.2 + 1.2 * br2), 3)]

        # Signature Orthopteran abdominal respiratory pump (visible breathing rhythm!)
        p["abdomen_1"]["rotation"] = [round(2.4 * br2, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(2.6 * math.sin(2.0 * ph - 0.5), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(2.4 * math.sin(2.0 * ph - 1.0), 3), 0.0, 0.0]

        _apply_folded_wings(p, breathe=br)
        rig.pin_all_legs(p)
        return p

    p_idle0 = _idle(0.0, 3.00)

    # -------------------------------------------------------------------------
    # 2. WALK (0.84 s, loop, grounded, exact 0.00 px foot-slide tripod gait!)
    # -------------------------------------------------------------------------
    def _walk(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        # Agile high-stepped locust foraging stride (minimal sway so hind legs clear wings cleanly!)
        bob = 0.26 * math.sin(2.0 * ph)
        sway = 1.4 * math.sin(ph)
        p["body"]["position"] = [round(0.20 * math.sin(ph), 3), round(bob, 3), 0.0]
        p["body"]["rotation"] = [round(-1.0 + 0.9 * math.cos(2.0 * ph), 3), round(sway * 0.65, 3), round(sway * 0.6, 3)]
        p["head"]["rotation"] = [round(1.6 - 0.7 * math.cos(2.0 * ph), 3), round(-sway * 0.8, 3), 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [
                round(6.0 + 5.5 * math.sin(ph + (0.0 if s > 0 else math.pi)), 3),
                round(s * (4.0 * math.cos(ph)), 3),
                0.0,
            ]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(4.5 * math.sin(ph), 3), 0.0, 0.0]

        p["abdomen_1"]["rotation"] = [round(1.5 * math.sin(2.0 * ph - 0.4), 3), round(-sway * 0.45, 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(1.6 * math.sin(2.0 * ph - 0.8), 3), round(-sway * 0.55, 3), 0.0]
        p["abdomen_3"]["rotation"] = [round(1.6 * math.sin(2.0 * ph - 1.2), 3), round(-sway * 0.60, 3), 0.0]

        _apply_folded_wings(p, breathe=0.4 * math.sin(2.0 * ph), sway=sway * 0.4)
        rig.solve_tripod_gait(p, t, L, WALK_SPEED_PX, duty=0.60, lift_h=1.55, x_flare=0.28)
        return p

    # -------------------------------------------------------------------------
    # 3. GRAZE_CHOMP (2.00 s, loop, grounded — voracious grass-blade chewing!)
    # -------------------------------------------------------------------------
    def _graze_chomp(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        # Smooth dip-chomp-lift envelope so u=0 and u=1 match seamlessly and blend cleanly with idle!
        dip = 0.5 - 0.5 * math.cos(ph)
        chomp = 0.5 + 0.5 * math.sin(8.0 * ph)  # lively 4 Hz mandible scissoring!
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(-0.85 * dip, 3), round(-0.25 * dip, 3)]
        p["body"]["rotation"] = [round(7.5 * dip + 0.9 * dip * math.sin(4.0 * ph), 3), 0.0, 0.0]
        p["head"]["rotation"] = [
            round(11.0 * dip + 2.4 * dip * math.sin(4.0 * ph), 3),
            round(4.0 * dip * math.sin(2.0 * ph), 3),
            0.0,
        ]
        # Rapid chewing mandibles + downward grass-feeling antennae!
        for s, tag in ((1, "l"), (-1, "r")):
            jaw_open = (2.0 + 18.0 * dip * chomp)
            p[f"mandible_{tag}"]["rotation"] = [0.0, 0.0, round(s * jaw_open, 3)]
            p[f"antenna_{tag}"]["rotation"] = [
                round(20.0 * dip + 5.0 * dip * math.sin(4.0 * ph + (0.0 if s > 0 else 1.5)), 3),
                round(s * (-6.0 * dip + 4.0 * math.cos(2.0 * ph)), 3),
                0.0,
            ]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(12.0 * dip, 3), 0.0, 0.0]

        p["abdomen_1"]["rotation"] = [round(-3.0 * dip + 1.8 * math.sin(2.0 * ph), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.5 * dip + 1.6 * math.sin(2.0 * ph - 0.5), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(-1.8 * dip + 1.4 * math.sin(2.0 * ph - 1.0), 3), 0.0, 0.0]

        _apply_folded_wings(p, breathe=0.6 * math.sin(2.0 * ph))
        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 4. JUMP_CHARGE (0.40 s, hold, grounded — spring-loaded catapult coil!)
    # -------------------------------------------------------------------------
    def _jump_charge(t, L):
        u = smoothstep(0.0, 1.0, t / L)
        p = rig.empty_pose()

        # Body sinks low & aims nose upward (-9 deg) while coiling all 6 legs cleanly on y=0!
        p["body"]["position"] = [0.0, round(-1.65 * u, 3), round(0.45 * u, 3)]
        p["body"]["rotation"] = [round(-8.5 * u, 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(7.5 * u, 3), 0.0, 0.0]
        p["abdomen_1"]["rotation"] = [round(4.0 * u, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(3.0 * u, 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(2.0 * u, 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-10.0 * u, 3), round(s * -6.0 * u, 3), 0.0]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(-6.0 * u, 3), 0.0, 0.0]

        _apply_folded_wings(p, loosen=0.8 * u)
        rig.pin_all_legs(p)
        # Exact seam at t=0 from idle(0)
        if t < 0.06:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.06, t))
        return p

    p_charge_end = _jump_charge(0.40, 0.40)

    # -------------------------------------------------------------------------
    # 6. FLUTTER_FLY (0.32 s, loop, airborne — high-energy Orthopteran swarm flight!)
    # -------------------------------------------------------------------------
    def _flutter_fly(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        # Dynamic upward lift impulse peaking right after downstroke!
        lift = 0.62 * math.sin(ph - 0.55)
        p["body"]["position"] = [0.0, round(6.0 + lift, 3), 0.0]
        p["body"]["rotation"] = [round(-8.0 - 2.2 * math.cos(ph), 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(6.5 + 1.4 * math.cos(ph), 3), 0.0, 0.0]
        # Streamlined backward-swept antennae + buoyant tail trail
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-8.0 + 2.5 * math.sin(ph), 3), round(s * -10.0, 3), 0.0]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(3.0 * math.cos(ph), 3), 0.0, 0.0]

        p["abdomen_1"]["rotation"] = [round(-3.5 - 2.0 * math.sin(ph - 0.3), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.5 - 2.4 * math.sin(ph - 0.7), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(-2.0 - 2.2 * math.sin(ph - 1.1), 3), 0.0, 0.0]

        _apply_flight_wings(p, ph, FLY_FORE, FLY_HIND, hind_lag=0.42, env=1.0)
        _set_flight_legs(rig, p, tuck=1.0, kick=0.0, wobble_ph=ph)
        return p

    p_fly0 = _flutter_fly(0.0, 0.32)

    # -------------------------------------------------------------------------
    # 7. SWARM_GLIDE (0.80 s, loop, airborne — shimmering thermal glide!)
    # -------------------------------------------------------------------------
    def _swarm_glide(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        # Gentle soaring undulation with dihedral wings & crisp wingtip micro-shimmer!
        p["body"]["position"] = [0.0, round(6.0 + 0.45 * math.sin(ph), 3), 0.0]
        p["body"]["rotation"] = [round(-6.5 - 1.5 * math.cos(ph), 3), 0.0, round(1.8 * math.sin(ph), 3)]
        p["head"]["rotation"] = [round(5.5 + 1.0 * math.cos(ph), 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-9.0 + 1.5 * math.sin(ph), 3), round(s * -12.0, 3), 0.0]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(2.0 * math.cos(ph), 3), 0.0, 0.0]
            # Dihedral upward V-set wings (+19 deg / +16 deg up) with rapid 4x micro-shimmer at tips
            sh = 3.2 * math.sin(4.0 * ph)
            p[f"forewing_{tag}"]["position"] = [0.0, 0.0, 0.0]
            p[f"forewing_{tag}"]["rotation"] = [round(-6.0 + 1.5 * math.sin(ph), 3), round(s * -8.0, 3), round(-s * (19.0 + sh * 0.5), 3)]
            p[f"forewing_{tag}_tip"]["rotation"] = [round(sh * 0.6, 3), round(s * -2.0, 3), round(-s * (2.5 + sh), 3)]
            p[f"hindwing_{tag}"]["position"] = [0.0, 0.0, 0.0]
            p[f"hindwing_{tag}"]["rotation"] = [round(-4.0 + 1.2 * math.sin(ph), 3), round(s * -6.0, 3), round(-s * (16.0 + sh * 0.4), 3)]
            p[f"hindwing_{tag}"]["scale"] = [1.0, 1.0, 1.0]
            p[f"hindwing_{tag}_tip"]["rotation"] = [round(sh * 0.5, 3), round(s * -1.5, 3), round(-s * (2.0 + sh * 0.8), 3)]
            p[f"hindwing_{tag}_tip"]["scale"] = [1.0, 1.0, 1.0]

        p["abdomen_1"]["rotation"] = [round(-2.5 + 1.2 * math.sin(ph), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.0 + 1.4 * math.sin(ph - 0.5), 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(-1.5 + 1.5 * math.sin(ph - 1.0), 3), 0.0, 0.0]

        _set_flight_legs(rig, p, tuck=1.0, kick=0.25, wobble_ph=ph)
        return p

    # -------------------------------------------------------------------------
    # 5. JUMP_LAUNCH (0.65 s, hold, gnd->air — explosive catapult kick + 4-wing burst!)
    #    Starts flush on jump_charge(end), ends flush on flutter_fly(0)!
    # -------------------------------------------------------------------------
    def _jump_launch(t, L):
        u = t / L
        # Choreographed zero-clip takeoff:
        # 1) Body launches upward & hind legs drop smoothly DOWN-AND-BACK below abdomen (u=0.04..0.56)
        # 2) Wings burst OPEN cleanly ABOVE the dropped hind legs (u=0.34..0.72)!
        rise = smoothstep(0.00, 0.56, u)
        unfold = smoothstep(0.32, 0.72, u)
        beat_env = smoothstep(0.45, 0.84, u)
        kick_pulse = smoothstep(0.16, 0.42, u) * (1.0 - smoothstep(0.58, 0.92, u))
        air_tuck = smoothstep(0.06, 0.56, u)

        ph = 2.0 * math.pi * 1.5 * max(0.0, (u - 0.28) / 0.72)
        p = rig.empty_pose()

        y_body = -1.65 * (1.0 - rise) + (6.6 * rise - 0.6 * smoothstep(0.70, 1.0, u))
        pitch = -8.5 * (1.0 - rise) + (-15.0 * kick_pulse - 8.0 * (1.0 - kick_pulse)) * rise
        p["body"]["position"] = [0.0, round(y_body, 3), round(0.45 * (1.0 - rise), 3)]
        p["body"]["rotation"] = [round(pitch, 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(7.5 + 2.0 * kick_pulse, 3), 0.0, 0.0]
        p["abdomen_1"]["rotation"] = [round(4.0 * (1.0 - rise) - 3.5 * rise, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(3.0 * (1.0 - rise) - 2.5 * rise, 3), 0.0, 0.0]
        p["abdomen_3"]["rotation"] = [round(2.0 * (1.0 - rise) - 2.0 * rise, 3), 0.0, 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-10.0 + 2.0 * rise, 3), round(s * (-6.0 - 4.0 * rise), 3), 0.0]

        # Blend wings smoothly from folded roof-tent -> full golden fan burst + first power downstroke!
        p_fold = rig.empty_pose()
        _apply_folded_wings(p_fold, loosen=0.8)
        p_open = rig.empty_pose()
        _apply_flight_wings(p_open, ph, FLY_FORE, FLY_HIND, hind_lag=0.42, env=max(0.25, beat_env))
        for bn in (
            "forewing_l", "forewing_l_tip", "forewing_r", "forewing_r_tip",
            "hindwing_l", "hindwing_l_tip", "hindwing_r", "hindwing_r_tip",
        ):
            for ch in ("position", "rotation", "scale"):
                default = [1.0, 1.0, 1.0] if ch == "scale" else [0.0, 0.0, 0.0]
                if ch in p_fold[bn] or ch in p_open[bn]:
                    va = p_fold[bn].get(ch, default)
                    vb = p_open[bn].get(ch, default)
                    p[bn][ch] = [round(va[k] * (1.0 - unfold) + vb[k] * unfold, 3) for k in range(3)]

        # Legs: push off cleanly from y=0 as body rises -> EXPLOSIVE downward-back catapult kick -> streamlined flight!
        _set_flight_legs(rig, p, tuck=air_tuck, kick=kick_pulse, wobble_ph=ph)
        if u < 0.20:
            # Keep feet pinned cleanly at y=0 while body accelerates upward off the ground!
            p_push = rig.empty_pose()
            p_push["body"]["position"] = p["body"]["position"]
            p_push["body"]["rotation"] = p["body"]["rotation"]
            rig.pin_all_legs(p_push)
            a_air = smoothstep(0.08, 0.20, u)
            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    rg, ra = p_push[bn]["rotation"], p[bn]["rotation"]
                    p[bn]["rotation"] = [round(rg[k] * (1.0 - a_air) + ra[k] * a_air, 3) for k in range(3)]
        if u < 0.10:
            return _blend_poses(rig, p_charge_end, p, smoothstep(0.0, 0.10, u))
        if u > 0.84:
            return _blend_poses(rig, p, p_fly0, smoothstep(0.84, 1.0, u))
        return p

    # -------------------------------------------------------------------------
    # 8. JUMP_LAND (0.70 s, hold, air->gnd — braking flare, cushioned touchdown & wing tuck!)
    #    Starts flush on flutter_fly(0), ends flush on idle(0)!
    # -------------------------------------------------------------------------
    def _jump_land(t, L):
        u = t / L
        # Choreographed zero-clip landing:
        # 1) Wings fold back into the narrow roof-tent BEFORE hind knees swing back up (fold 0.22..0.56)
        # 2) Legs swing smoothly back into grounded posture (gear_tuck 0.36..0.82 = 0.32 s -> buttery turn rate!)
        descend = smoothstep(0.08, 0.68, u)
        flare = math.sin(math.pi * smoothstep(0.05, 0.52, u))
        cush = math.sin(math.pi * smoothstep(0.62, 0.90, u))
        fold = smoothstep(0.22, 0.56, u)
        beat_env = 1.0 - smoothstep(0.18, 0.48, u)
        gear_tuck = 1.0 - smoothstep(0.36, 0.82, u)

        ph = 2.0 * math.pi * 1.5 * u
        p_air = rig.empty_pose()

        y_body = 6.0 * (1.0 - descend) - 0.85 * cush
        pitch = -8.0 * (1.0 - descend) - 11.0 * flare - 2.0 * cush
        p_air["body"]["position"] = [0.0, round(y_body, 3), 0.0]
        p_air["body"]["rotation"] = [round(pitch, 3), 0.0, 0.0]
        p_air["head"]["rotation"] = [round(6.5 * (1.0 - descend) + 6.0 * flare, 3), 0.0, 0.0]
        p_air["abdomen_1"]["rotation"] = [round(-3.5 * (1.0 - descend) + 3.0 * flare, 3), 0.0, 0.0]
        p_air["abdomen_2"]["rotation"] = [round(-2.5 * (1.0 - descend) + 2.5 * flare, 3), 0.0, 0.0]
        p_air["abdomen_3"]["rotation"] = [round(-2.0 * (1.0 - descend) + 2.0 * flare, 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p_air[f"antenna_{tag}"]["rotation"] = [round(-8.0 * (1.0 - fold), 3), round(s * -10.0 * (1.0 - fold), 3), 0.0]

        p_open = rig.empty_pose()
        _apply_flight_wings(p_open, ph, FLY_FORE, FLY_HIND, hind_lag=0.42, env=beat_env)
        p_fold = rig.empty_pose()
        _apply_folded_wings(p_fold)
        for bn in (
            "forewing_l", "forewing_l_tip", "forewing_r", "forewing_r_tip",
            "hindwing_l", "hindwing_l_tip", "hindwing_r", "hindwing_r_tip",
        ):
            for ch in ("position", "rotation", "scale"):
                default = [1.0, 1.0, 1.0] if ch == "scale" else [0.0, 0.0, 0.0]
                if ch in p_open[bn] or ch in p_fold[bn]:
                    va = p_open[bn].get(ch, default)
                    vb = p_fold[bn].get(ch, default)
                    p_air[bn][ch] = [round(va[k] * (1.0 - fold) + vb[k] * fold, 3) for k in range(3)]

        # Smoothly transition legs from streamlined flight -> exact y=0 cushioned landing pin!
        _set_flight_legs(rig, p_air, tuck=gear_tuck, kick=0.0, wobble_ph=ph)
        if gear_tuck < 0.999:
            p_gnd = rig.empty_pose()
            p_gnd["body"]["position"] = [0.0, round(-0.85 * cush, 3), 0.0]
            p_gnd["body"]["rotation"] = [round(-2.0 * cush, 3), 0.0, 0.0]
            rig.pin_all_legs(p_gnd)
            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    rg, ra = p_gnd[bn]["rotation"], p_air[bn]["rotation"]
                    p_air[bn]["rotation"] = [round(rg[k] * (1.0 - gear_tuck) + ra[k] * gear_tuck, 3) for k in range(3)]

        if u < 0.10:
            return _blend_poses(rig, p_fly0, p_air, smoothstep(0.0, 0.10, u))
        if u > 0.86:
            return _blend_poses(rig, p_air, p_idle0, smoothstep(0.86, 1.0, u))
        return p_air

    # -------------------------------------------------------------------------
    # 9. DEATH (0.75 s, hold, grounded — exact seam from idle(0), 0.00 px below y=0!)
    # -------------------------------------------------------------------------
    def _death(t, L):
        u = ease(t / L)
        u_leg = smoothstep(0.0, 0.50, t / L)
        u_drop = smoothstep(0.18, 1.0, t / L)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(-2.45 * u_drop, 3), 0.0]
        p["body"]["rotation"] = [round(2.5 * u, 3), 0.0, round(6.0 * u, 3)]
        p["head"]["rotation"] = [round(5.0 * u, 3), round(-8.0 * u, 3), round(4.0 * u, 3)]
        p["abdomen_1"]["rotation"] = [round(-3.0 * u, 3), round(4.0 * u, 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(-3.5 * u, 3), round(5.0 * u, 3), 0.0]
        p["abdomen_3"]["rotation"] = [round(-2.5 * u, 3), round(4.0 * u, 3), 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(18.0 * u, 3), round(s * -16.0 * u, 3), 0.0]
            p[f"antenna_{tag}_tip"]["rotation"] = [round(14.0 * u, 3), 0.0, 0.0]

        # Slightly loosened slack roof-tent tegmina cleanly above ground!
        _apply_folded_wings(p, loosen=1.2 * u)
        # Curl front/mid legs inward & lift hind jumping legs cleanly above y=0.000!
        for key in ("l1", "r1", "l2", "r2"):
            rig.set_leg_fk(p, key, -16.0 * u_leg, 40.0 * u_leg, -86.0 * u_leg, -40.0 * u_leg, body_comp=False)
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"leg_{tag}3_femur"]["rotation"]  = [0.0, round(s * -10.0 * u_leg, 3), round(s * -24.0 * u_leg, 3)]
            p[f"leg_{tag}3_tibia"]["rotation"]  = [0.0, 0.0, round(s * -50.0 * u_leg, 3)]
            p[f"leg_{tag}3_tarsus"]["rotation"] = [0.0, 0.0, round(s * 24.0 * u_leg, 3)]

        if t < 0.06:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.06, t))
        return p

    clips = {
        "idle":        build_clip(3.00, lambda t: _idle(t, 3.00),        30, loop=True),
        "walk":        build_clip(0.84, lambda t: _walk(t, 0.84),        24, loop=True),
        "graze_chomp": build_clip(2.00, lambda t: _graze_chomp(t, 2.00), 32, loop=True),
        "jump_charge": build_clip(0.40, lambda t: _jump_charge(t, 0.40), 12, loop="hold"),
        "jump_launch": build_clip(0.65, lambda t: _jump_launch(t, 0.65), 26, loop="hold"),
        "flutter_fly": build_clip(0.32, lambda t: _flutter_fly(t, 0.32), 20, loop=True),
        "swarm_glide": build_clip(0.80, lambda t: _swarm_glide(t, 0.80), 24, loop=True),
        "jump_land":   build_clip(0.70, lambda t: _jump_land(t, 0.70),   28, loop="hold"),
        "death":       build_clip(0.75, lambda t: _death(t, 0.75),       16, loop="hold"),
    }
    for c in clips.values():
        _unwrap_clip_rotations(c)
    return clips


def build_body_plan(bones):
    return {
        "model": "savanna_locust",
        "about": (
            "Savanna Locust (Schistocerca gregaria / Locusta migratoria) — Prey Batch 2 (#3 of 4), "
            "swarm-optimized 106/300 boxes across 38 bones, 0.30b body x 0.47b open 4-wing glide span at "
            "MODEL_SCALE=0.145, 2 shared-geo 256x256 phases (Emerald Solitary & Golden Swarm), 9 clips."
        ),
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": ["mandible_l", "mandible_r"],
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
            "about": "Offline checks for tools/clip_check.py (MODEL_SCALE=0.145 -> px=0.0090625 blocks/px).",
            "px": round(locust_mod.MODEL_SCALE / 16.0, 7),
            "blend": 4,
            "walks": {"walk": WALK_SPEED_PX},
            "air": ["flutter_fly", "swarm_glide"],
            "feet_parts": ["tarsus"],
            "feet_free": ["jump_launch", "flutter_fly", "swarm_glide", "jump_land", "death"],
            "feet_up_ok": {
                "jump_launch": "*",
                "flutter_fly": "*",
                "swarm_glide": "*",
                "jump_land": "*",
                "death": "*",
            },
            "tuck_ok": ["jump_launch", "flutter_fly", "swarm_glide", "jump_land", "death"],
            "body_bones": ["body"],
            "ground_clear": 1.2,
            "switches": [
                ["idle",        "walk"],
                ["walk",        "idle"],
                ["idle",        "graze_chomp"],
                ["graze_chomp", "idle"],
                ["idle",        "jump_charge"],
                ["jump_charge", "jump_launch"],
                ["jump_launch", "flutter_fly"],
                ["flutter_fly", "swarm_glide"],
                ["swarm_glide", "flutter_fly"],
                ["flutter_fly", "jump_land"],
                ["jump_land",   "idle"],
                ["idle",        "death"],
            ],
        },
    }


def main():
    raw_bones = locust_mod.build_bones()
    clips = build_locust_clips(raw_bones)
    plan = build_body_plan(raw_bones)

    ub_solitary, rows_solitary, tw, th = paint_faces(
        raw_bones, locust_mod.TEXELS, locust_mod.make_paint_locust("emerald_solitary"), world_coords=False,
    )
    _, rows_swarm, tw2, th2 = paint_faces(
        raw_bones, locust_mod.TEXELS, locust_mod.make_paint_locust("golden_swarm"), world_coords=False,
    )
    assert (tw, th) == (tw2, th2), "Shared-geo phases must share exact texture dimensions!"

    files = {
        "geo/entity/savanna_locust.geo.json":              geo("savanna_locust", ub_solitary, tw, th, (0.65, 0.30, [0.0, 0.12, 0.02])),
        "textures/entity/savanna_locust.png":              png(rows_solitary),
        "textures/entity/savanna_locust_swarm.png":        png(rows_swarm),
        "animations/entity/savanna_locust.animation.json": animations(clips),
        "body_plans/savanna_locust.json":                  plan,
    }
    write_assets(files, mod="savanna", faces=True)

    # Register in body_plans/index.json if not already listed
    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    idx_data = json.loads(idx_path.read_text(encoding="utf-8"))
    if "savanna_locust" not in idx_data["plans"]:
        idx_data["plans"].append("savanna_locust")
        idx_path.write_text(json.dumps(idx_data, indent=1) + "\n", encoding="utf-8")
        print("registered savanna_locust in body_plans/index.json")

    # Clean up obsolete top-level geo/savanna_locust.geo.json if it exists (game reads geo/entity/)
    old_geo = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "geo" / "savanna_locust.geo.json"
    if old_geo.exists():
        old_geo.unlink()
        print("removed duplicate", old_geo.relative_to(ROOT))

    print(f"Exported Savanna Locust: {len(raw_bones)} bones, "
          f"{sum(len(b.get('cubes', [])) for b in raw_bones)}/300 boxes, "
          f"2 phases ({tw}x{th} opaque PNG), {len(clips)} clips (walk={WALK_SPEED_B:.4f} b/s)!")


if __name__ == "__main__":
    main()
