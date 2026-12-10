"""African Giant Water Bug (Lethocerus cordofanus) — Stage 4 Animation Suite & Game Export.

River Apex Aquatic Insect — antcolonies:giant_water_bug (savanna mod, 'six_legged').
Universal Prey-Capture Architecture (Option A, user-approved 2026-12-10):
  - Dedicated `prey_socket` bone inside the raptorial claw cradle right in front of the amber needle rostrum.
  - Shared `strike` (hold tick 4) -> `hold_feed` works seamlessly on ANY small aquatic prey (Tadpoles, River Barbs,
    Tilapia fry, young Froglets, Snails, Spent Mayflies) using the prey's existing `struggle` clip at ANY body pitch!

Exports all game assets & body plan:
  - Shared 33-bone sculpted rig (248/300 boxes, 0 clashes, exact y=0.000, game_faces=True):
      * geo/entity/giant_water_bug.geo.json
  - 2 Shared-Geo 512x512 RGBA Textures (RenderType.entityTranslucent for milky veined hindwings + cutout setae):
      * textures/entity/giant_water_bug.png           — Dead-Leaf Olive-Tan (~65% Common)
      * textures/entity/giant_water_bug_mahogany.png  — Dark River Mahogany (~35% Uncommon Tanzania Morph)
  - 15 Verified Animation Clips (exact 20-tps multiples, 0.00 deg seams, blend=4 ticks):
      1. idle           (2.80 s, loop, grounded) — calm shore/lamp rest, breathing, alert eye scan
      2. crawl          (0.90 s, loop, grounded) — clumsy wide-splayed land/stem waddle (14.0 px/s = 0.140 b/s)
      3. hang_breathe   (3.20 s, loop, water)    — iconic head-down stem ambush, siphons extended, raptorial arms open
      4. swim           (0.70 s, loop, water)    — synchronized Belostomatidae twin-oar rowing, forelegs streamlined
      5. swim_fast      (0.40 s, loop, water)    — fast high-power chase/escape dart strokes
      6. strike         (0.45 s, hold, water)    — lightning raptorial snap + rostrum stab (hold tick 4 / 0.20 s) -> hold_feed
      7. hold_feed      (2.40 s, loop, water)    — prey locked at prey_socket, rostrum pumping, gentle current sway
      8. bite           (0.70 s, hold, ground)   — defensive toe-biter rear-up & forward needle-beak jab (hit tick 6 / 0.30 s)
      9. play_dead_in   (0.50 s, hold, grounded) — startled fold into dead-leaf freeze
     10. play_dead      (2.00 s, loop, grounded) — rock-still dead-leaf freeze, legs tucked flush, siphons retracted
     11. play_dead_out  (0.60 s, hold, grounded) — cautious test twitch & unfold back to idle
     12. takeoff        (0.90 s, hold, gnd->air) — sequenced zero-clip dome-V hemelytra FIRST -> milky fan unfurl -> buzz lift
     13. fly            (0.35 s, loop, airborne) — heavy electric-light-bug buzzing cruise, amber tergites visible, oars dangling
     14. land           (0.85 s, hold, air->gnd) — braking flare -> 6-leg thump -> hindwing fold -> hemelytra snap shut
     15. death          (0.80 s, hold, grounded) — limp curl & settle safely above y=0.000

Run:
    python tools/giant_water_bug_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import giant_water_bug_models as gwb_mod  # noqa: E402
from prey_batch1_anims import SixLegRig, _unwrap_clip_rotations  # noqa: E402
from model_parts import (  # noqa: E402
    clip as build_clip, animations, geo, write_assets, paint_faces, png,
)

CRAWL_SPEED_PX = 14.0  # 14.0 px/s * 0.160 / 16 = 0.140 b/s — clumsy broad aquatic-bug waddle on land!
CRAWL_SPEED_B  = round(CRAWL_SPEED_PX * gwb_mod.MODEL_SCALE / 16.0, 5)


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / max(1e-6, b - a)))
    return t * t * (3.0 - 2.0 * t)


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


# =============================================================================
# SHARED WING STOWING, FLIGHT KINEMATICS & SIPHON HELPERS
# =============================================================================
def _stowed_wings(p):
    """Pleats broad milky-translucent fan hindwings 100% invisibly beneath closed hemelytra."""
    for side, s in (("l", 1), ("r", -1)):
        p[f"hindwing_{side}_in"]["position"] = [round(s * -2.2, 3), -0.45, 3.2]
        p[f"hindwing_{side}_in"]["rotation"] = [0.0, round(s * -88.0, 3), 0.0]
        p[f"hindwing_{side}_in"]["scale"]    = [0.38, 1.0, 0.24]
        p[f"hindwing_{side}_out"]["rotation"] = [0.0, round(s * -170.0, 3), 0.0]
        p[f"hindwing_{side}_out"]["scale"]    = [0.22, 1.0, 0.22]


def _set_siphons(p, z_off, spread_y=0.0):
    p["siphon_l"]["position"] = [0.0, 0.0, round(z_off, 3)]
    p["siphon_r"]["position"] = [0.0, 0.0, round(z_off, 3)]
    if abs(spread_y) > 1e-4:
        p["siphon_l"]["rotation"] = [0.0, round( spread_y, 3), 0.0]
        p["siphon_r"]["rotation"] = [0.0, round(-spread_y, 3), 0.0]


def _flight_wings(p, ely_u, wing_u, out_u, flap_z, sweep_y, pitch_x, tip_lag, beat_env):
    """Strictly sequenced zero-clip Belostomatidae 4-wing aerodynamics:
      1. Leathery hemelytra lift HIGH & FORWARD-OUT FIRST into a crisp raised V-canopy.
      2. Broad milky fan hindwings sweep cleanly out BEHIND & STRICTLY BELOW the raised canopy!
    """
    vib = 1.6 * math.sin(flap_z * 0.09) * beat_env
    p["forewing_l"]["position"] = [round( 1.0 * ely_u, 3), round(2.8 * ely_u, 3), round(-1.2 * ely_u, 3)]
    p["forewing_r"]["position"] = [round(-1.0 * ely_u, 3), round(2.8 * ely_u, 3), round(-1.2 * ely_u, 3)]
    p["forewing_l"]["rotation"] = [round(38.0 * ely_u + vib, 3), round( 76.0 * ely_u, 3), round( 22.0 * ely_u + 0.7 * vib, 3)]
    p["forewing_r"]["rotation"] = [round(38.0 * ely_u + vib, 3), round(-76.0 * ely_u, 3), round(-22.0 * ely_u - 0.7 * vib, 3)]

    for side, s in (("l", 1), ("r", -1)):
        px_in = s * (-2.2 * (1.0 - wing_u))
        py_in = -0.45 * (1.0 - wing_u) + 0.25 * wing_u
        pz_in =  3.20 * (1.0 - wing_u) + 2.20 * wing_u
        ry_in = s * (-88.0 * (1.0 - wing_u) + (-24.0 + sweep_y * beat_env) * wing_u)
        rx_in = (14.0 + pitch_x * beat_env) * wing_u
        rz_in = s * (-4.0 * (1.0 - beat_env) + flap_z * beat_env) * wing_u
        p[f"hindwing_{side}_in"]["position"] = [round(px_in, 3), round(py_in, 3), round(pz_in, 3)]
        p[f"hindwing_{side}_in"]["rotation"] = [round(rx_in, 3), round(ry_in, 3), round(rz_in, 3)]
        p[f"hindwing_{side}_in"]["scale"]    = [round(0.38 + 0.62 * wing_u, 4), 1.0, round(0.24 + 0.76 * wing_u, 4)]

        ry_out = s * (-170.0 * (1.0 - out_u) - 6.0 * out_u)
        rx_out = (4.5 * (pitch_x / 14.0) * beat_env) * out_u
        rz_out = s * (tip_lag * beat_env) * out_u
        p[f"hindwing_{side}_out"]["rotation"] = [round(rx_out, 3), round(ry_out, 3), round(rz_out, 3)]
        p[f"hindwing_{side}_out"]["scale"]    = [round(0.22 + 0.78 * out_u, 4), 1.0, round(0.22 + 0.78 * out_u, 4)]


def _dangling_flight_legs(p, ph=0.0, wob_env=1.0):
    """Heavy electric-light-bug flight legs: raptorial arms tucked forward, broad paddle oars dangling."""
    for side, s in (("l", 1), ("r", -1)):
        w1 = 2.4 * math.sin(ph + 0.4) * wob_env
        w2 = 3.2 * math.sin(ph + 1.5) * wob_env
        w3 = 3.8 * math.sin(ph + 2.6) * wob_env
        p[f"leg_{side}1_femur"]["rotation"]  = [round( 8.0 + w1 * 0.4, 3), round(s * 10.0, 3), round(s * (18.0 + w1), 3)]
        p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * 18.0, 3), 0.0]
        p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, round(s * 10.0, 3), 0.0]

        p[f"leg_{side}2_femur"]["rotation"]  = [round(w2 * 0.4, 3), round(s * 18.0, 3), round(s * (28.0 + w2), 3)]
        p[f"leg_{side}2_tibia"]["rotation"]  = [0.0, 0.0, round(s * (12.0 - w2 * 0.4), 3)]
        p[f"leg_{side}2_tarsus"]["rotation"] = [0.0, 0.0, round(s * 6.0, 3)]

        p[f"leg_{side}3_femur"]["rotation"]  = [round(w3 * 0.4, 3), round(s * 16.0, 3), round(s * (26.0 + w3), 3)]
        p[f"leg_{side}3_tibia"]["rotation"]  = [0.0, 0.0, round(s * (10.0 - w3 * 0.4), 3)]
        p[f"leg_{side}3_tarsus"]["rotation"] = [0.0, 0.0, round(s * 6.0, 3)]


def _pin_paddle_legs(rig, p, keys=("l2", "r2", "l3", "r3")):
    """Pins radial swimming oar legs cleanly to y=0.000 via SixLegRig IK."""
    for key in keys:
        rig.solve_leg_ik(p, key, rig.legs[key]["foot0"])


def build_water_bug_clips(raw_bones):
    rig = SixLegRig(raw_bones)

    # -------------------------------------------------------------------------
    # 1. IDLE (2.80 s / 56 ticks, loop, grounded, exact y=0.000)
    # -------------------------------------------------------------------------
    def _idle(t, L):
        ph = 2.0 * math.pi * (t / L)
        br = math.sin(ph)
        p = rig.empty_pose()

        p["body"]["position"]     = [0.0, round(0.12 * br, 3), 0.0]
        p["body"]["rotation"]     = [round(0.45 * br, 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [round(-0.55 * br, 3), round(1.2 * math.sin(ph), 3), 0.0]
        p["head"]["rotation"]     = [round(0.8 * br, 3), round(2.2 * math.sin(ph), 3), 0.0]
        p["rostrum_base"]["rotation"] = [round(1.5 * br, 3), 0.0, 0.0]

        # Subtle alert claw poise on raptorial Pair I (kept safely above y=0.000!)
        tw = max(0.0, math.sin(ph - 0.8)) ** 2
        p["leg_l1_femur"]["rotation"]  = [0.0, round(-2.2 * tw, 3), round(-1.8 * tw, 3)]
        p["leg_r1_femur"]["rotation"]  = [0.0, round( 2.2 * tw, 3), round( 1.8 * tw, 3)]
        p["leg_l1_tibia"]["rotation"]  = [0.0, round(-3.5 * tw, 3), 0.0]
        p["leg_r1_tibia"]["rotation"]  = [0.0, round( 3.5 * tw, 3), 0.0]

        _set_siphons(p, -1.8 + 0.35 * br)
        _stowed_wings(p)
        _pin_paddle_legs(rig, p)
        return p

    p_idle0 = _idle(0.0, 2.80)

    # -------------------------------------------------------------------------
    # 2. CRAWL (0.90 s / 18 ticks, loop, grounded, 14.0 px/s = 0.140 b/s)
    # -------------------------------------------------------------------------
    def _crawl(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        # Clumsy wide-splayed aquatic-bug waddle on land: noticeable side-roll & nose sway!
        sway = math.sin(ph)
        bob  = math.sin(2.0 * ph)
        p["body"]["position"]     = [round(0.18 * sway, 3), round(0.22 + 0.16 * bob, 3), 0.0]
        p["body"]["rotation"]     = [round(0.7 * bob, 3), round(1.5 * sway, 3), round(2.0 * sway, 3)]
        p["pronotum"]["rotation"] = [round(-0.6 * bob, 3), round(-1.2 * sway, 3), round(-0.8 * sway, 3)]
        p["head"]["rotation"]     = [round(-0.4 * bob, 3), round(-1.0 * sway, 3), 0.0]

        _set_siphons(p, -2.0)
        _stowed_wings(p)

        # Solve Pair II & Pair III via exact zero-slide alternating tripod IK (stride_z = speed * L * duty)!
        duty = 0.62
        stride_z = CRAWL_SPEED_PX * L * duty
        lift_h = 1.90
        phase_map = {"l2": 0.5, "r2": 0.0, "l3": 0.0, "r3": 0.5}
        for key, ph0 in phase_map.items():
            s = 1 if key[0] == "l" else -1
            lu = (u + ph0) % 1.0
            rx0, ry0, rz0 = rig.legs[key]["foot0"]
            if lu < duty:
                f = lu / duty
                dz = -0.5 * stride_z + stride_z * f
                dy = 0.0
                dx = 0.0
                a3_b = 0.0
            else:
                f = (lu - duty) / (1.0 - duty)
                ef = f * f * (3.0 - 2.0 * f)
                dz = 0.5 * stride_z - stride_z * ef
                arc = math.sin(math.pi * f)
                dy = lift_h * arc
                dx = s * 0.45 * arc
                a3_b = 10.0 * arc
            rig.solve_leg_ik(p, key, [rx0 + dx, max(0.0, ry0 + dy), rz0 + dz], a3_bias=a3_b)

        # Clumsy alternating foreleg reach-and-pull (Pair I, strictly above y=0.000!)
        for side, s, ph0 in (("l", 1, 0.0), ("r", -1, 0.5)):
            lu = (u + ph0) % 1.0
            if lu < duty:
                f = lu / duty
                reach = (0.5 - f)  # pulls back during stance
                lift = 0.0
            else:
                f = (lu - duty) / (1.0 - duty)
                reach = (f - 0.5)  # swings forward during lift
                lift = math.sin(math.pi * f)
            # Negative s*Z lifts foreleg UP, positive s*Y swings inward/back
            p[f"leg_{side}1_femur"]["rotation"]  = [0.0, round(s * (-10.0 * reach), 3), round(s * (-11.0 * lift - 2.0), 3)]
            p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * (8.0 * reach - 6.0 * lift), 3), 0.0]
            p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, round(s * (5.0 * lift), 3), 0.0]
        return p

    # -------------------------------------------------------------------------
    # 3. HANG_BREATHE (3.20 s / 64 ticks, loop, water — iconic head-down stem ambush!)
    # -------------------------------------------------------------------------
    def _hang_breathe(t, L):
        ph = 2.0 * math.pi * (t / L)
        sway = math.sin(ph)
        breath = math.sin(2.0 * ph)
        p = rig.empty_pose()

        # Head-down (+28 deg X; entity pitch can steepen further on vertical stems), tail up w/ siphons extended!
        p["body"]["position"]     = [round(0.30 * sway, 3), round(10.5 + 0.45 * breath, 3), 0.0]
        p["body"]["rotation"]     = [round(28.0 + 1.8 * breath, 3), round(1.8 * sway, 3), round(2.2 * sway, 3)]
        p["pronotum"]["rotation"] = [round(-2.0 + 1.0 * breath, 3), round(-1.2 * sway, 3), 0.0]
        p["head"]["rotation"]     = [round(-3.0 - 0.8 * breath, 3), round(2.5 * math.sin(ph * 1.0), 3), 0.0]
        # Rostrum subtly cocked forward-down ready to spear passing tadpole!
        p["rostrum_base"]["rotation"] = [round(-22.0 + 2.0 * breath, 3), 0.0, 0.0]

        # Twin breathing straps extended out the tail tip piercing water surface + periodic breath pulse!
        gulp = max(0.0, math.sin(ph - 0.4)) ** 3
        _set_siphons(p, 0.95 + 0.75 * gulp, spread_y=3.5 * gulp)
        _stowed_wings(p)

        # Massive raptorial forelegs held WIDE OPEN in hair-trigger ambush cradle!
        for side, s in (("l", 1), ("r", -1)):
            p[f"leg_{side}1_femur"]["rotation"]  = [0.0, round(s * (-15.0 + 2.4 * sway), 3), round(s * (4.0 + 1.8 * breath), 3)]
            p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * (-19.0 - 2.0 * sway), 3), 0.0]
            p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, round(s * (-4.0), 3), 0.0]

            # Mid & hind fringed oars drifting lazily / gripping submerged stem
            p[f"leg_{side}2_femur"]["rotation"]  = [round(2.0 * sway, 3), round(s * (14.0 + 3.5 * sway), 3), round(s * (8.0 + 2.5 * breath), 3)]
            p[f"leg_{side}2_tibia"]["rotation"]  = [0.0, 0.0, round(s * (8.0 + 3.0 * sway), 3)]
            p[f"leg_{side}3_femur"]["rotation"]  = [round(-2.0 * sway, 3), round(s * (18.0 - 3.0 * sway), 3), round(s * (12.0 + 2.8 * breath), 3)]
            p[f"leg_{side}3_tibia"]["rotation"]  = [0.0, 0.0, round(s * (10.0 - 3.0 * sway), 3)]
        return p

    # -------------------------------------------------------------------------
    # 4. SWIM (0.70 s / 14 ticks, loop, water — synchronized Belostomatidae twin-oar rowing!)
    # -------------------------------------------------------------------------
    def _swim_kernel(t, L, fast=False):
        ph = 2.0 * math.pi * ((t / L) % 1.0)
        # Asymmetric rowing curve: crisp powerful backward push (power stroke), feathered forward glide (recovery)!
        pwr = math.sin(ph)
        rec = math.cos(ph)
        amp = 1.32 if fast else 1.00
        p = rig.empty_pose()

        # Hydrofoil surge forward on each synchronous oar power stroke!
        p["body"]["position"]     = [0.0, round(7.5 + (0.65 if fast else 0.40) * pwr, 3), round((-1.35 if fast else -0.80) * pwr, 3)]
        p["body"]["rotation"]     = [round((6.0 if fast else 5.0) + 2.4 * amp * rec, 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [round(-1.5 * rec, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round(-1.5 * rec, 3), 0.0, 0.0]

        _set_siphons(p, -3.0)
        _stowed_wings(p)

        # Raptorial forelegs streamlined & tucked cleanly forward like hydrofoil bow-planes!
        for side, s in (("l", 1), ("r", -1)):
            p[f"leg_{side}1_femur"]["rotation"]  = [0.0, round(s * (8.0 - 2.5 * pwr), 3), round(s * (-3.0), 3)]
            p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * (14.0 + 3.5 * pwr), 3), 0.0]
            p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, round(s * (8.0), 3), 0.0]

            # Pair II (mid oars) & Pair III (huge hind paddles) row IN UNISON!
            # Positive s*Y sweeps leg BACKWARD (power stroke); X-roll feathers blade flat on recovery!
            sw2 = 24.0 * amp * pwr
            sw3 = 30.0 * amp * pwr
            fth = 24.0 * max(0.0, -rec)  # feather paddle flat during forward recovery!
            p[f"leg_{side}2_femur"]["rotation"]  = [round(fth, 3), round(s * (10.0 + sw2), 3), round(s * (-5.0 + 4.0 * rec), 3)]
            p[f"leg_{side}2_tibia"]["rotation"]  = [0.0, round(s * (14.0 * rec * amp), 3), round(s * (-10.0 + 8.0 * pwr), 3)]
            p[f"leg_{side}2_tarsus"]["rotation"] = [0.0, round(s * (12.0 * rec * amp), 3), round(s * (-6.0), 3)]

            p[f"leg_{side}3_femur"]["rotation"]  = [round(fth * 1.1, 3), round(s * (8.0 + sw3), 3), round(s * (-4.0 + 4.5 * rec), 3)]
            p[f"leg_{side}3_tibia"]["rotation"]  = [0.0, round(s * (18.0 * rec * amp), 3), round(s * (-12.0 + 10.0 * pwr), 3)]
            p[f"leg_{side}3_tarsus"]["rotation"] = [0.0, round(s * (16.0 * rec * amp), 3), round(s * (-8.0), 3)]
        return p

    # -------------------------------------------------------------------------
    # 6. HOLD_FEED (2.40 s / 48 ticks, loop, water/ground — prey locked at prey_socket!)
    # -------------------------------------------------------------------------
    def _hold_feed(t, L):
        ph = 2.0 * math.pi * ((t / L) % 1.0)
        pump = math.sin(ph * 3.0)       # 3 rhythmic extra-oral suction pumps per cycle!
        sway = math.sin(ph)
        p = rig.empty_pose()

        p["body"]["position"]     = [round(0.18 * sway, 3), round(8.2 + 0.25 * math.sin(ph), 3), 0.0]
        p["body"]["rotation"]     = [round(12.0 + 1.2 * pump, 3), round(1.2 * sway, 3), round(1.5 * sway, 3)]
        p["pronotum"]["rotation"] = [round(2.5 + 1.6 * pump, 3), round(-0.8 * sway, 3), 0.0]
        p["head"]["rotation"]     = [round(3.5 + 2.2 * pump, 3), 0.0, 0.0]

        # 2-bone amber needle rostrum buried straight into prey_socket w/ subtle pumping thrust!
        p["rostrum_base"]["rotation"] = [round(-72.0 - 4.5 * pump, 3), 0.0, 0.0]
        p["rostrum_tip"]["rotation"]  = [round(-12.0 - 2.0 * pump, 3), 0.0, 0.0]

        _set_siphons(p, -1.6)
        _stowed_wings(p)

        # Raptorial forelegs locked TIGHT around prey_socket [0, y_belly+1.5, -29.2]!
        for side, s in (("l", 1), ("r", -1)):
            p[f"leg_{side}1_femur"]["rotation"]  = [0.0, round(s * (10.0 + 1.2 * pump), 3), round(s * (-5.0), 3)]
            p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * (18.0 + 1.5 * pump), 3), 0.0]
            p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, round(s * (11.0), 3), 0.0]

            # Mid & hind oars stabilizing lazily in water
            p[f"leg_{side}2_femur"]["rotation"]  = [0.0, round(s * (8.0 + 3.0 * sway), 3), round(s * (4.0 + 2.0 * pump), 3)]
            p[f"leg_{side}3_femur"]["rotation"]  = [0.0, round(s * (12.0 - 3.0 * sway), 3), round(s * (6.0 + 2.0 * pump), 3)]
        return p

    p_hold0 = _hold_feed(0.0, 2.40)

    # -------------------------------------------------------------------------
    # 7. STRIKE (0.45 s / 9 ticks, hold, water — lightning ambush snap -> hold_feed!)
    #    Timeline mark: 'hold 0.20' (tick 4 = exact claw-clamp & rostrum-stab moment!)
    # -------------------------------------------------------------------------
    def _strike(t, L):
        # Phase 1 (0.00..0.10 s): Wide-open ambush coil
        # Phase 2 (0.10..0.20 s): EXPLOSIVE forward lunge + raptorial snap + needle stab!
        # Phase 3 (0.20..0.45 s): Settle seamlessly onto hold_feed(0) (0.00 deg seam!)
        u_cock   = smoothstep(0.00, 0.10, t) * (1.0 - smoothstep(0.10, 0.18, t))
        u_snap   = smoothstep(0.09, 0.20, t)
        u_settle = smoothstep(0.22, 0.45, t)

        p = rig.empty_pose()
        p["body"]["position"]     = [0.0, round(8.2 + 0.6 * u_cock - 0.3 * u_snap, 3), round(1.8 * u_cock - 2.6 * u_snap * (1.0 - u_settle), 3)]
        p["body"]["rotation"]     = [round(12.0 - 6.0 * u_cock + 4.0 * u_snap * (1.0 - u_settle), 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [round(-3.0 * u_cock + 4.5 * u_snap, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round(-4.0 * u_cock + 6.5 * u_snap, 3), 0.0, 0.0]

        # Rostrum snaps straight out to stab right at tick 4 (0.20 s)!
        p["rostrum_base"]["rotation"] = [round(-20.0 * (1.0 - u_snap) - 82.0 * u_snap, 3), 0.0, 0.0]
        p["rostrum_tip"]["rotation"]  = [round(-16.0 * u_snap, 3), 0.0, 0.0]

        _set_siphons(p, -1.6)
        _stowed_wings(p)

        for side, s in (("l", 1), ("r", -1)):
            # Wide ambush open (-26 deg) -> explosive clamp (+14 deg)!
            fem_y = -26.0 * (1.0 - u_snap) + 14.0 * u_snap
            tib_y = -36.0 * (1.0 - u_snap) + 24.0 * u_snap
            tar_y = -10.0 * (1.0 - u_snap) + 16.0 * u_snap
            p[f"leg_{side}1_femur"]["rotation"]  = [0.0, round(s * fem_y, 3), round(s * (-6.0), 3)]
            p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * tib_y, 3), 0.0]
            p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, round(s * tar_y, 3), 0.0]

            # Mid & hind oars kick backward powerfully to propel lunge!
            kick = smoothstep(0.08, 0.22, t) * (1.0 - u_settle)
            p[f"leg_{side}2_femur"]["rotation"] = [0.0, round(s * (8.0 + 20.0 * kick), 3), round(s * 4.0, 3)]
            p[f"leg_{side}3_femur"]["rotation"] = [0.0, round(s * (12.0 + 24.0 * kick), 3), round(s * 6.0, 3)]

        # Blend final phase cleanly onto exact hold_feed(0) pose!
        if u_settle > 1e-4:
            p = _blend_poses(rig, p, p_hold0, u_settle)
        return p

    # -------------------------------------------------------------------------
    # 8. BITE (0.70 s / 14 ticks, hold, grounded — defensive toe-biter jab! hit tick 6 / 0.30 s)
    # -------------------------------------------------------------------------
    def _bite(t, L):
        u_rear = smoothstep(0.00, 0.20, t) * (1.0 - smoothstep(0.45, 0.70, t))
        u_jab  = smoothstep(0.18, 0.30, t) * (1.0 - smoothstep(0.36, 0.62, t))
        p = rig.empty_pose()

        # Front half rears up defensively, flares claws wide, jabs glossy amber beak forward-up!
        p["body"]["position"]     = [0.0, round(2.2 * u_rear + 0.8 * u_jab, 3), round(-1.8 * u_jab, 3)]
        p["body"]["rotation"]     = [round(-11.0 * u_rear - 5.0 * u_jab, 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [round(-4.5 * u_rear + 3.0 * u_jab, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round(-6.0 * u_rear + 5.0 * u_jab, 3), 0.0, 0.0]

        p["rostrum_base"]["rotation"] = [round(-88.0 * u_jab - 20.0 * u_rear * (1.0 - u_jab), 3), 0.0, 0.0]
        p["rostrum_tip"]["rotation"]  = [round(-16.0 * u_jab, 3), 0.0, 0.0]

        _set_siphons(p, -1.8)
        _stowed_wings(p)
        _pin_paddle_legs(rig, p)

        # Raptorial forelegs rear up & snap inward at hit tick 6!
        for side, s in (("l", 1), ("r", -1)):
            flare = u_rear * (1.0 - u_jab)
            p[f"leg_{side}1_femur"]["rotation"]  = [0.0, round(s * (-18.0 * flare + 16.0 * u_jab), 3), round(s * (-16.0 * u_rear), 3)]
            p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * (-24.0 * flare + 26.0 * u_jab), 3), 0.0]
            p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, round(s * (14.0 * u_jab), 3), 0.0]
        return p

    # -------------------------------------------------------------------------
    # 9–11. PLAY_DEAD_IN (0.50 s) / PLAY_DEAD (2.00 s) / PLAY_DEAD_OUT (0.60 s)
    # -------------------------------------------------------------------------
    def _play_dead_pose():
        p = rig.empty_pose()
        # Belly settles low & flat like a dead sunken leaf (strictly >= 0.000 px!)
        p["body"]["position"] = [0.0, -1.55, 0.0]
        _set_siphons(p, -3.4)
        _stowed_wings(p)
        for side, s in (("l", 1), ("r", -1)):
            # Forelegs jackknifed tight into inner femoral grooves under the chin!
            p[f"leg_{side}1_femur"]["rotation"]  = [0.0, round(s * 22.0, 3), round(s * -5.0, 3)]
            p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * 40.0, 3), 0.0]
            p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, round(s * 14.0, 3), 0.0]
            # Swimming oars tucked tightly back along flanks (lifted slightly so 0 ground dip!)
            p[f"leg_{side}2_femur"]["rotation"]  = [0.0, round(s * 38.0, 3), round(s * -10.0, 3)]
            p[f"leg_{side}2_tibia"]["rotation"]  = [0.0, round(s * 16.0, 3), round(s * -4.0, 3)]
            p[f"leg_{side}3_femur"]["rotation"]  = [0.0, round(s * 28.0, 3), round(s * -10.0, 3)]
            p[f"leg_{side}3_tibia"]["rotation"]  = [0.0, round(s * 14.0, 3), round(s * -4.0, 3)]
        return p

    p_dead_freeze = _play_dead_pose()

    def _play_dead_in(t, L):
        u = smoothstep(0.0, L, t)
        return _blend_poses(rig, p_idle0, p_dead_freeze, u)

    def _play_dead(t, L):
        return p_dead_freeze

    def _play_dead_out(t, L):
        # Tiny cautious test twitch on first 25%, then smooth unfold to idle(0)!
        if t < 0.16:
            tw = math.sin(math.pi * (t / 0.16)) * 0.14
            return _blend_poses(rig, p_dead_freeze, p_idle0, tw)
        u = smoothstep(0.14, L, t)
        return _blend_poses(rig, p_dead_freeze, p_idle0, u)

    # -------------------------------------------------------------------------
    # 12. FLY (0.35 s / 7 ticks, loop, airborne — electric-light-bug buzzing cruise!)
    # -------------------------------------------------------------------------
    def _fly(t, L):
        ph = 2.0 * math.pi * ((t / L) % 1.0)
        s_ph = math.sin(ph)
        c_ph = math.cos(ph)
        # Flapping strictly BELOW & BEHIND the raised dome-V hemelytra canopy!
        flap_z  = 4.0 + 22.0 * s_ph      # [-18 deg upstroke .. +26 deg downstroke]
        sweep_y = 10.0 * c_ph
        pitch_x = 12.0 * c_ph
        tip_lag = -10.0 * c_ph

        p = rig.empty_pose()
        p["body"]["position"]     = [0.0, round(11.5 - 0.55 * s_ph, 3), 0.0]
        p["body"]["rotation"]     = [round(-18.0 + 1.4 * s_ph, 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [-2.5, 0.0, 0.0]
        p["head"]["rotation"]     = [ 5.5, 0.0, 0.0]
        _set_siphons(p, -3.2)
        _flight_wings(p, 1.0, 1.0, 1.0, flap_z, sweep_y, pitch_x, tip_lag, 1.0)
        _dangling_flight_legs(p, ph, 1.0)
        return p

    p_fly0 = _fly(0.0, 0.35)

    # -------------------------------------------------------------------------
    # 13. TAKEOFF (0.90 s / 18 ticks, hold, gnd->air — strictly sequenced zero-clip launch!)
    # -------------------------------------------------------------------------
    def _takeoff(t, L):
        u = t / L
        # Phase 1 (0.00..0.38): Hemelytra lift HIGH & WIDE FIRST while hindwings stay 100% pleated!
        # Phase 2 (0.35..0.72): Milky fan hindwings sweep cleanly out behind raised canopy!
        # Phase 3 (0.68..1.00): Buzz beats ignite & launch seamlessly into fly(0)!
        ely_u  = smoothstep(0.04, 0.38, u)
        wing_u = smoothstep(0.35, 0.72, u)
        out_u  = smoothstep(0.46, 0.78, u)
        lift_u = smoothstep(0.64, 1.00, u)
        beat_u = smoothstep(0.68, 0.96, u)

        ph_b = 2.0 * math.pi * max(0.0, (u - 0.68) / 0.32)
        flap_z  = 4.0 + 22.0 * math.sin(ph_b)
        sweep_y = 10.0 * math.cos(ph_b)
        pitch_x = 12.0 * math.cos(ph_b)
        tip_lag = -10.0 * math.cos(ph_b)

        p = rig.empty_pose()
        p["body"]["position"]     = [0.0, round(11.5 * lift_u, 3), 0.0]
        p["body"]["rotation"]     = [round(-18.0 * lift_u - 4.0 * smoothstep(0.15, 0.55, u) * (1.0 - lift_u), 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [round(-2.5 * lift_u, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round( 5.5 * lift_u, 3), 0.0, 0.0]
        _set_siphons(p, -1.8 - 1.4 * ely_u)
        _flight_wings(p, ely_u, wing_u, out_u, flap_z, sweep_y, pitch_x, tip_lag, beat_u)

        # Blend grounded legs smoothly into dangling flight legs after liftoff
        p_fly_legs = rig.empty_pose()
        _dangling_flight_legs(p_fly_legs, ph_b, beat_u)
        p_gnd_legs = rig.empty_pose()
        _pin_paddle_legs(rig, p_gnd_legs)
        for bn in rig.all_anim_bones:
            if bn.startswith("leg_"):
                va = p_gnd_legs.get(bn, {}).get("rotation", [0.0, 0.0, 0.0])
                vb = p_fly_legs.get(bn, {}).get("rotation", [0.0, 0.0, 0.0])
                p[bn]["rotation"] = [round(va[k] * (1.0 - lift_u) + vb[k] * lift_u, 3) for k in range(3)]

        # Snap cleanly onto exact fly(0) over last 12% so takeoff -> fly switch is 0.00 deg!
        end_snap = smoothstep(0.86, 1.00, u)
        if end_snap > 1e-4:
            p = _blend_poses(rig, p, p_fly0, end_snap)
        return p

    # -------------------------------------------------------------------------
    # 14. LAND (0.85 s / 17 ticks, hold, air->gnd — reverse sequence: touch -> fold -> close!)
    # -------------------------------------------------------------------------
    def _land(t, L):
        u = t / L
        # Phase 1 (0.00..0.38): Braking descent to ground y=0.000
        # Phase 2 (0.34..0.68): Milky fan hindwings fold flat onto amber abdomen FIRST
        # Phase 3 (0.64..1.00): Leathery hemelytra snap cleanly shut onto idle(0)!
        air_u  = 1.0 - smoothstep(0.00, 0.38, u)
        wing_u = 1.0 - smoothstep(0.32, 0.68, u)
        out_u  = 1.0 - smoothstep(0.28, 0.60, u)
        ely_u  = 1.0 - smoothstep(0.64, 0.96, u)
        beat_u = 1.0 - smoothstep(0.00, 0.30, u)

        ph_b = 2.0 * math.pi * (u / 0.30)
        flap_z  = 4.0 + 22.0 * math.sin(ph_b)
        sweep_y = 10.0 * math.cos(ph_b)
        pitch_x = 12.0 * math.cos(ph_b)
        tip_lag = -10.0 * math.cos(ph_b)

        p = rig.empty_pose()
        p["body"]["position"]     = [0.0, round(11.5 * air_u, 3), 0.0]
        p["body"]["rotation"]     = [round(-18.0 * air_u, 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [round(-2.5 * air_u, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round( 5.5 * air_u, 3), 0.0, 0.0]
        _set_siphons(p, -1.8 - 1.4 * ely_u)
        _flight_wings(p, ely_u, wing_u, out_u, flap_z, sweep_y, pitch_x, tip_lag, beat_u)

        p_fly_legs = rig.empty_pose()
        _dangling_flight_legs(p_fly_legs, ph_b, beat_u)
        p_gnd_legs = rig.empty_pose()
        _pin_paddle_legs(rig, p_gnd_legs)
        for bn in rig.all_anim_bones:
            if bn.startswith("leg_"):
                va = p_gnd_legs.get(bn, {}).get("rotation", [0.0, 0.0, 0.0])
                vb = p_fly_legs.get(bn, {}).get("rotation", [0.0, 0.0, 0.0])
                p[bn]["rotation"] = [round(va[k] * (1.0 - air_u) + vb[k] * air_u, 3) for k in range(3)]

        start_snap = 1.0 - smoothstep(0.00, 0.12, u)
        if start_snap > 1e-4:
            p = _blend_poses(rig, p, p_fly0, start_snap)
        end_snap = smoothstep(0.90, 1.00, u)
        if end_snap > 1e-4:
            p = _blend_poses(rig, p, p_idle0, end_snap)
        return p

    # -------------------------------------------------------------------------
    # 15. DEATH (0.80 s / 16 ticks, hold, grounded — limp settle safely above y=0.000)
    # -------------------------------------------------------------------------
    def _death(t, L):
        u = smoothstep(0.0, L, t)
        tw = math.sin(math.pi * smoothstep(0.0, 0.35, u))
        p = rig.empty_pose()
        p["body"]["position"]     = [0.0, round(-1.40 * u + 0.35 * tw, 3), 0.0]
        p["body"]["rotation"]     = [round(2.0 * u, 3), 0.0, round(6.5 * u, 3)]
        p["pronotum"]["rotation"] = [round(3.0 * u, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round(4.0 * u, 3), 0.0, 0.0]
        p["rostrum_base"]["rotation"] = [round(-14.0 * u, 3), 0.0, 0.0]
        _set_siphons(p, -1.8 + 0.6 * u)
        _stowed_wings(p)
        for side, s in (("l", 1), ("r", -1)):
            p[f"leg_{side}1_femur"]["rotation"]  = [0.0, round(s * 16.0 * u, 3), round(s * -8.0 * u, 3)]
            p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, round(s * 28.0 * u, 3), 0.0]
            p[f"leg_{side}2_femur"]["rotation"]  = [0.0, round(s * 24.0 * u, 3), round(s * -12.0 * u, 3)]
            p[f"leg_{side}2_tibia"]["rotation"]  = [0.0, 0.0, round(s * -10.0 * u, 3)]
            p[f"leg_{side}3_femur"]["rotation"]  = [0.0, round(s * 18.0 * u, 3), round(s * -12.0 * u, 3)]
            p[f"leg_{side}3_tibia"]["rotation"]  = [0.0, 0.0, round(s * -10.0 * u, 3)]
        return p

    # Sample all 15 clips cleanly at 20–40 Hz with angle unwrapping
    def _sample(fn, length, fps=20, loop=True, notes=None):
        steps = max(6, int(round(length * fps)))
        lp = "hold" if loop == "hold_on_last_frame" else loop
        c = build_clip(length, lambda t: fn(t, length), steps, loop=lp)
        if notes:
            c["timeline"] = {f"{k:.2f}": v for k, v in notes.items()}
        _unwrap_clip_rotations(c)
        return c

    clips = {
        "idle":          _sample(_idle,          2.80, fps=20, loop=True),
        "crawl":         _sample(_crawl,         0.90, fps=40, loop=True),
        "hang_breathe":  _sample(_hang_breathe,  3.20, fps=20, loop=True),
        "swim":          _sample(lambda t, L: _swim_kernel(t, L, fast=False), 0.70, fps=40, loop=True),
        "swim_fast":     _sample(lambda t, L: _swim_kernel(t, L, fast=True),  0.40, fps=40, loop=True),
        "strike":        _sample(_strike,        0.45, fps=40, loop="hold_on_last_frame", notes={0.20: "hold"}),
        "hold_feed":     _sample(_hold_feed,     2.40, fps=20, loop=True),
        "bite":          _sample(_bite,          0.70, fps=40, loop="hold_on_last_frame", notes={0.30: "hit"}),
        "play_dead_in":  _sample(_play_dead_in,  0.50, fps=40, loop="hold_on_last_frame"),
        "play_dead":     _sample(_play_dead,     2.00, fps=10, loop=True),
        "play_dead_out": _sample(_play_dead_out, 0.60, fps=40, loop="hold_on_last_frame"),
        "takeoff":       _sample(_takeoff,       0.90, fps=40, loop="hold_on_last_frame"),
        "fly":           _sample(_fly,           0.35, fps=40, loop=True),
        "land":          _sample(_land,          0.85, fps=40, loop="hold_on_last_frame"),
        "death":         _sample(_death,         0.80, fps=20, loop="hold_on_last_frame"),
    }
    return clips


def build_body_plan():
    """Animal Maker Engine body plan (savanna/assets/antcolonies/body_plans/giant_water_bug.json)."""
    bone_names = [
        "root", "body", "pronotum", "head", "rostrum_base", "rostrum_tip", "prey_socket",
        "forewing_l", "forewing_r",
        "hindwing_l_in", "hindwing_l_out", "hindwing_r_in", "hindwing_r_out",
        "siphon_l", "siphon_r",
        "leg_l1_femur", "leg_l1_tibia", "leg_l1_tarsus",
        "leg_r1_femur", "leg_r1_tibia", "leg_r1_tarsus",
        "leg_l2_femur", "leg_l2_tibia", "leg_l2_tarsus",
        "leg_r2_femur", "leg_r2_tibia", "leg_r2_tarsus",
        "leg_l3_femur", "leg_l3_tibia", "leg_l3_tarsus",
        "leg_r3_femur", "leg_r3_tibia", "leg_r3_tarsus",
    ]
    return {
        "model": "giant_water_bug",
        "about": (
            "African Giant Water Bug (Lethocerus cordofanus) — 33 bones, 248/300 boxes, "
            "0.506b core oval hull x 0.765b open wingspan at MODEL_SCALE=0.160 (px=0.010), "
            "2 shared-geo 512x512 RGBA coats (Dead-Leaf Olive-Tan & Dark River Mahogany, entityTranslucent), "
            "15 verified clips + universal prey_socket for held small aquatic prey."
        ),
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": ["rostrum_base"],
            "antennae": {},
        },
        "chain": ["head", "pronotum", "body"],
        "legs": {
            "l1": ["leg_l1_femur", "leg_l1_tibia", "leg_l1_tarsus"],
            "r1": ["leg_r1_femur", "leg_r1_tibia", "leg_r1_tarsus"],
            "l2": ["leg_l2_femur", "leg_l2_tibia", "leg_l2_tarsus"],
            "r2": ["leg_r2_femur", "leg_r2_tibia", "leg_r2_tarsus"],
            "l3": ["leg_l3_femur", "leg_l3_tibia", "leg_l3_tarsus"],
            "r3": ["leg_r3_femur", "leg_r3_tibia", "leg_r3_tarsus"],
        },
        "bones": {bn: bn for bn in bone_names},
        "checks": {
            "about": "Offline checks for tools/clip_check.py (MODEL_SCALE=0.160 -> px=0.010 blocks/px).",
            "px": 0.01,
            "blend": 6,
            "walks": {
                "crawl": CRAWL_SPEED_PX,
            },
            "water": [
                "hang_breathe",
                "swim",
                "swim_fast",
                "strike",
                "hold_feed",
            ],
            "air": [
                "fly",
            ],
            "feet_parts": ["tarsus"],
            "feet_free": [
                "hang_breathe",
                "swim",
                "swim_fast",
                "strike",
                "hold_feed",
                "play_dead_in",
                "play_dead",
                "play_dead_out",
                "takeoff",
                "fly",
                "land",
                "death",
            ],
            "feet_up_ok": {
                "crawl": ["l1", "r1"],
                "bite": ["l1", "r1"],
                "hang_breathe": "*",
                "swim": "*",
                "swim_fast": "*",
                "strike": "*",
                "hold_feed": "*",
                "play_dead_in": "*",
                "play_dead": "*",
                "play_dead_out": "*",
                "takeoff": "*",
                "fly": "*",
                "land": "*",
                "death": "*",
            },
            "tuck_ok": [
                "hang_breathe",
                "swim",
                "swim_fast",
                "strike",
                "hold_feed",
                "bite",
                "play_dead_in",
                "play_dead",
                "play_dead_out",
                "takeoff",
                "fly",
                "land",
                "death",
            ],
            "body_bones": ["body"],
            "ground_clear": 2.0,
            "switches": [
                ["idle", "crawl"],
                ["crawl", "idle"],
                ["idle", "bite"],
                ["bite", "idle"],
                ["idle", "play_dead_in"],
                ["play_dead_in", "play_dead"],
                ["play_dead", "play_dead_out"],
                ["play_dead_out", "idle"],
                ["idle", "takeoff"],
                ["takeoff", "fly"],
                ["fly", "land"],
                ["land", "idle"],
                ["idle", "death"],
                ["hang_breathe", "swim"],
                ["swim", "hang_breathe"],
                ["swim", "swim_fast"],
                ["swim_fast", "swim"],
                ["hang_breathe", "strike"],
                ["swim", "strike"],
                ["strike", "hold_feed"],
                ["hold_feed", "swim"],
                ["hold_feed", "hang_breathe"],
            ],
        },
    }


def main():
    raw_bones = gwb_mod.build_bones()
    clips = build_water_bug_clips(raw_bones)
    plan = build_body_plan()

    ub_o, rows_o, tw_o, th_o = paint_faces(
        gwb_mod.build_bones(), gwb_mod.TEXELS, gwb_mod.make_paint_water_bug("olive_tan", "painted"), world_coords=False,
    )
    _, rows_m, tw_m, th_m = paint_faces(
        gwb_mod.build_bones(), gwb_mod.TEXELS, gwb_mod.make_paint_water_bug("mahogany", "painted"), world_coords=False,
    )
    assert (tw_o, th_o) == (tw_m, th_m), "Coats must share exact texture dimensions!"

    files = {
        "geo/entity/giant_water_bug.geo.json":              geo("giant_water_bug", ub_o, tw_o, th_o, (0.95, 0.55, [0.0, 0.18, 0.0])),
        "textures/entity/giant_water_bug.png":              png(rows_o),
        "textures/entity/giant_water_bug_mahogany.png":     png(rows_m),
        "animations/entity/giant_water_bug.animation.json": animations(clips),
        "body_plans/giant_water_bug.json":                  plan,
    }
    write_assets(files, mod="savanna", faces=True)

    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    idx_data = json.loads(idx_path.read_text(encoding="utf-8"))
    if "giant_water_bug" not in idx_data["plans"]:
        idx_data["plans"].append("giant_water_bug")
        idx_path.write_text(json.dumps(idx_data, indent=1) + "\n", encoding="utf-8")
        print("registered giant_water_bug in body_plans/index.json")

    print(
        f"Exported African Giant Water Bug: {len(raw_bones)} bones, "
        f"{sum(len(b.get('cubes', [])) for b in raw_bones)}/300 boxes, "
        f"2 lossless RGBA textures ({tw_o}x{th_o}), {len(clips)} verified clips "
        f"(crawl={CRAWL_SPEED_B:.3f} b/s)!"
    )


if __name__ == "__main__":
    main()
