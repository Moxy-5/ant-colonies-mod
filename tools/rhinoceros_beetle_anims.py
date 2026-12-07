"""Savanna Rhinoceros Beetle (Oryctes boas) — Stage 5 Animation Suite & Game Export.

Prey Insects Batch 2 (#4 of 4) — antcolonies:rhinoceros_beetle (savanna mod, 'six_legged').
Exports all game assets & body plan:
  - Sexual Dimorphism (Shared 33-bone rig & 8 clips, exact y=0.000, 0 face clashes, game_faces=True):
      * Male (Horned):   rhinoceros_beetle.geo.json        (188/300 boxes, ~0.403b L x 0.676b open span)
      * Female (Hornless): rhinoceros_beetle_female.geo.json (176/300 boxes, ~0.351b L x 0.676b open span)
  - 2 Coats x 2 Forms (4 lossless 512x512 RGBA cutout textures, RenderType.entityCutoutNoCull):
      * rhinoceros_beetle.png / rhinoceros_beetle_female.png                   — Classic Savanna Mahogany
      * rhinoceros_beetle_obsidian.png / rhinoceros_beetle_female_obsidian.png — Rare Midnight Obsidian
  - 8 High-Craft Verified Animation Clips (shared by Male & Female, 0.00 deg seams):
      1. idle        (2.80 s, loop, grounded) — armored breathing, horn poise, 3-bead antenna sniffing, wings stowed
      2. walk        (0.80 s, loop, grounded) — zero-slide 6-leg alternating tripod tank trundle (16.0 px/s = 0.160 b/s)
      3. dig_push    (1.80 s, loop, grounded) — nose-down bulldozing scoop w/ 3-tooth fore-tibia soil scraping
      4. horn_threat (1.30 s, hold, grounded) — low catapult brace -> explosive upward horn flip (hit tick 12 / 0.62 s)
      5. takeoff     (0.90 s, hold, gnd->air) — strictly sequenced: elytra dome-V FIRST -> broad wings unfurl -> liftoff
      6. fly         (0.40 s, loop, airborne) — heavy 22 deg nose-up humming flight, wings strictly below raised canopy
      7. land        (0.90 s, hold, air->gnd) — smooth reverse: 6-leg touchdown -> wing fold in open air -> elytra close
      8. death       (0.85 s, hold, grounded) — armored leg-tuck settle safely above y=0.000

Run:
    python tools/rhinoceros_beetle_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import rhinoceros_beetle_models as rb_mod  # noqa: E402
from prey_batch1_anims import SixLegRig, _unwrap_clip_rotations, LEG_KEYS  # noqa: E402
from model_parts import (  # noqa: E402
    clip as build_clip, animations, geo, write_assets, paint_faces, png,
)
from motion_kit import ease, pulse  # noqa: E402


WALK_SPEED_PX = 16.0  # 16.0 px/s * 0.160 / 16 = 0.160 b/s — heavy armored scarab tank trundle!
WALK_SPEED_B  = round(WALK_SPEED_PX * rb_mod.MODEL_SCALE / 16.0, 5)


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
# ZERO-CLIP ORIGAMI-PLEAT WING STOWING & ARCHED TWIN-SHIELD FLIGHT KERNEL
# =============================================================================
def _stowed_rhino_wings(p):
    """Pleats broad curved veined hindwings 100% invisibly inside the closed mahogany dome."""
    for side, s in (("l", 1), ("r", -1)):
        p[f"wing_{side}_inner"]["position"] = [round(s * -2.2, 3), -0.5, 1.8]
        p[f"wing_{side}_inner"]["rotation"] = [0.0, round(s * -86.0, 3), 0.0]
        p[f"wing_{side}_inner"]["scale"]    = [0.36, 1.0, 0.24]
        p[f"wing_{side}_outer"]["rotation"] = [0.0, round(s * -168.0, 3), 0.0]
        p[f"wing_{side}_outer"]["scale"]    = [0.22, 1.0, 0.22]


def _rhino_flight_wings(p, ely_u, wing_u, out_u, flap_z, sweep_y, pitch_x, tip_lag, beat_env):
    """Strictly sequenced zero-clipping scarab wing kinematics:
      1. Outer-shoulder mahogany elytra lift HIGH & flare wide FIRST into twin arched dome shields.
      2. Broad almond-leaf wings sweep out cleanly in open air STRICTLY BELOW the raised canopy.
    """
    vib = 1.5 * math.sin(flap_z * 0.08) * beat_env
    # Twin arched dome-V canopy (never upside-down!)
    p["elytron_l"]["position"] = [round( 1.8 * ely_u, 3), round(3.4 * ely_u, 3), round(-0.8 * ely_u, 3)]
    p["elytron_r"]["position"] = [round(-1.8 * ely_u, 3), round(3.4 * ely_u, 3), round(-0.8 * ely_u, 3)]
    p["elytron_l"]["rotation"] = [round(38.0 * ely_u + vib, 3), round( 58.0 * ely_u, 3), round( 10.0 * ely_u + 0.8 * vib, 3)]
    p["elytron_r"]["rotation"] = [round(38.0 * ely_u + vib, 3), round(-58.0 * ely_u, 3), round(-10.0 * ely_u - 0.8 * vib, 3)]

    for side, s in (("l", 1), ("r", -1)):
        px_in = s * (-2.2 * (1.0 - wing_u))
        py_in = -0.5 * (1.0 - wing_u) - 0.6 * wing_u
        pz_in =  1.8 * (1.0 - wing_u) + 0.8 * wing_u
        ry_in = s * (-86.0 * (1.0 - wing_u) + (-20.0 + sweep_y * beat_env) * wing_u)
        rx_in = (24.0 + pitch_x * beat_env) * wing_u
        rz_in = s * (12.0 * (1.0 - beat_env) + flap_z * beat_env) * wing_u
        p[f"wing_{side}_inner"]["position"] = [round(px_in, 3), round(py_in, 3), round(pz_in, 3)]
        p[f"wing_{side}_inner"]["rotation"] = [round(rx_in, 3), round(ry_in, 3), round(rz_in, 3)]
        p[f"wing_{side}_inner"]["scale"]    = [round(0.36 + 0.64 * wing_u, 4), 1.0, round(0.24 + 0.76 * wing_u, 4)]

        ry_out = s * (-168.0 * (1.0 - out_u) - 4.0 * out_u)
        rx_out = (5.0 * (pitch_x / 14.0) * beat_env) * out_u
        rz_out = s * (tip_lag * beat_env) * out_u
        p[f"wing_{side}_outer"]["rotation"] = [round(rx_out, 3), round(ry_out, 3), round(rz_out, 3)]
        p[f"wing_{side}_outer"]["scale"]    = [round(0.22 + 0.78 * out_u, 4), 1.0, round(0.22 + 0.78 * out_u, 4)]


def _tucked_flight_legs(p, ph=0.0, wob_env=1.0):
    """Tucks all 6 heavy armored legs cleanly beneath the golden setae fringe during flight."""
    for side, s in (("l", 1), ("r", -1)):
        w1 = 2.6 * math.sin(ph + 0.5) * wob_env
        w2 = 2.4 * math.sin(ph + 1.6) * wob_env
        w3 = 2.8 * math.sin(ph + 2.7) * wob_env
        p[f"leg_{side}1_femur"]["rotation"]  = [round( 6.0 + w1 * 0.5, 3), round(s * -14.0, 3), round(s * (22.0 + w1), 3)]
        p[f"leg_{side}1_tibia"]["rotation"]  = [0.0, 0.0, round(s * (28.0 - w1 * 0.6), 3)]
        p[f"leg_{side}1_tarsus"]["rotation"] = [0.0, 0.0, round(s * -8.0, 3)]

        p[f"leg_{side}2_femur"]["rotation"]  = [round( 4.0 + w2 * 0.5, 3), round(s * -12.0, 3), round(s * (26.0 + w2), 3)]
        p[f"leg_{side}2_tibia"]["rotation"]  = [0.0, 0.0, round(s * (24.0 - w2 * 0.6), 3)]
        p[f"leg_{side}2_tarsus"]["rotation"] = [0.0, 0.0, round(s * -8.0, 3)]

        p[f"leg_{side}3_femur"]["rotation"]  = [round(-8.0 + w3 * 0.5, 3), round(s * -10.0, 3), round(s * (28.0 + w3), 3)]
        p[f"leg_{side}3_tibia"]["rotation"]  = [0.0, 0.0, round(s * (22.0 - w3 * 0.6), 3)]
        p[f"leg_{side}3_tarsus"]["rotation"] = [0.0, 0.0, round(s * -6.0, 3)]


def build_rhino_clips(raw_bones):
    rig = SixLegRig(raw_bones)

    # -------------------------------------------------------------------------
    # 1. IDLE (2.80 s, loop, grounded, exact y=0.000 pinned 6 legs!)
    # -------------------------------------------------------------------------
    def _idle(t, L):
        ph = 2.0 * math.pi * (t / L)
        br = math.sin(ph)
        p = rig.empty_pose()

        p["body"]["position"]     = [0.0, round(0.14 * br, 3), 0.0]
        p["body"]["rotation"]     = [round(0.65 * br, 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [round(-0.8 * br, 3), round(1.8 * math.sin(ph), 3), 0.0]
        p["head"]["rotation"]     = [round(1.6 * br, 3), round(3.2 * math.sin(ph), 3), 0.0]
        p["horn"]["rotation"]     = [round(-1.2 * br, 3), 0.0, 0.0]

        # Expressive scarab lamellate antenna sniffing & club taps!
        p["antenna_l1"]["rotation"] = [round(6.5 * math.sin(ph * 2.0), 3), round( 6.0 * math.sin(ph), 3), 0.0]
        p["antenna_l2"]["rotation"] = [round(8.0 * math.sin(ph * 3.0), 3), round( 5.0 * math.cos(ph * 2.0), 3), 0.0]
        p["antenna_r1"]["rotation"] = [round(6.5 * math.cos(ph * 2.0), 3), round(-6.0 * math.sin(ph), 3), 0.0]
        p["antenna_r2"]["rotation"] = [round(8.0 * math.cos(ph * 3.0), 3), round(-5.0 * math.sin(ph * 2.0), 3), 0.0]

        _stowed_rhino_wings(p)
        rig.pin_all_legs(p)
        return p

    p_idle0 = _idle(0.0, 2.80)

    # -------------------------------------------------------------------------
    # 2. WALK (0.80 s, loop, grounded, exact 0.00 px foot-slide tripod tank gait!)
    # -------------------------------------------------------------------------
    def _walk(t, L):
        ph = 2.0 * math.pi * (t / L)
        p = rig.empty_pose()

        # Heavy armored beetle lumber: sturdy low center of mass, rhythmic shoulder roll!
        sway = math.sin(ph)
        bob  = math.sin(2.0 * ph)
        p["body"]["position"]     = [round(0.24 * sway, 3), round(0.20 * bob, 3), 0.0]
        p["body"]["rotation"]     = [round(1.0 * bob, 3), round(1.9 * sway, 3), round(1.8 * sway, 3)]
        p["pronotum"]["rotation"] = [round(-0.9 * bob, 3), round(-1.5 * sway, 3), round(-0.7 * sway, 3)]
        p["head"]["rotation"]     = [round(-0.6 * bob, 3), round(-1.2 * sway, 3), 0.0]
        p["horn"]["rotation"]     = [round(-0.8 * bob, 3), 0.0, 0.0]

        p["antenna_l1"]["rotation"] = [round( 4.0 + 5.0 * math.sin(ph), 3), round( 6.0, 3), 0.0]
        p["antenna_l2"]["rotation"] = [round( 5.5 * math.cos(ph), 3), round( 3.0, 3), 0.0]
        p["antenna_r1"]["rotation"] = [round( 4.0 + 5.0 * math.cos(ph), 3), round(-6.0, 3), 0.0]
        p["antenna_r2"]["rotation"] = [round( 5.5 * math.sin(ph), 3), round(-3.0, 3), 0.0]

        _stowed_rhino_wings(p)
        rig.solve_tripod_gait(p, t, L, WALK_SPEED_PX, duty=0.62, lift_h=2.00, x_flare=0.35)
        return p

    # -------------------------------------------------------------------------
    # 3. DIG_PUSH (1.80 s, loop, grounded — bulldozing scoop & 3-tooth fore-leg scrape!)
    # -------------------------------------------------------------------------
    def _dig_push(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        # Smooth bell envelope so u=0 and u=1 sit right at idle(0) for seamless blends!
        env = 0.5 - 0.5 * math.cos(ph)
        # Double scoop heave inside the crouched digging posture
        scoop = math.sin(2.0 * ph - 0.4)
        scrape_l = max(0.0, math.sin(3.0 * ph))
        scrape_r = max(0.0, math.sin(3.0 * ph + math.pi))
        p = rig.empty_pose()

        p["body"]["position"]     = [0.0, round(-0.55 * env + 0.22 * scoop * env, 3), round(-0.45 * env, 3)]
        p["body"]["rotation"]     = [round( 7.5 * env - 2.4 * scoop * env, 3), round(1.8 * math.sin(ph) * env, 3), 0.0]
        p["pronotum"]["rotation"] = [round( 6.5 * env - 3.2 * scoop * env, 3), round(-1.4 * math.sin(ph) * env, 3), 0.0]
        p["head"]["rotation"]     = [round( 6.5 * env - 5.5 * scoop * env, 3), 0.0, 0.0]
        p["horn"]["rotation"]     = [round( 5.5 * env - 8.5 * scoop * env, 3), 0.0, 0.0]

        # Lift & sweep antennae protectively upward-outward away from flying soil (zero ground clip!)
        p["antenna_l1"]["rotation"] = [round( 10.0 * env + 4.0 * scoop * env, 3), round( 20.0 * env, 3), round(-28.0 * env, 3)]
        p["antenna_l2"]["rotation"] = [round(  6.0 * env, 3), round( 8.0 * env, 3), round(-12.0 * env, 3)]
        p["antenna_r1"]["rotation"] = [round( 10.0 * env + 4.0 * scoop * env, 3), round(-20.0 * env, 3), round( 28.0 * env, 3)]
        p["antenna_r2"]["rotation"] = [round(  6.0 * env, 3), round(-8.0 * env, 3), round( 12.0 * env, 3)]

        _stowed_rhino_wings(p)
        rig.pin_all_legs(p)

        # Alternating 3-tooth fossorial fore-leg scraping strictly ABOVE y = 0.000!
        for key, s, sc in (("l1", 1, scrape_l), ("r1", -1, scrape_r)):
            amt = sc * env
            if amt > 1e-4:
                f_rot = p[f"leg_{key}_femur"]["rotation"]
                t_rot = p[f"leg_{key}_tibia"]["rotation"]
                a_rot = p[f"leg_{key}_tarsus"]["rotation"]
                # Lift femur slightly upward (-s*Z lifts leg UP), swing forward (+s*Y), flex tibia in!
                p[f"leg_{key}_femur"]["rotation"]  = [round(f_rot[0], 3), round(f_rot[1] + s * 10.0 * amt, 3), round(f_rot[2] - s * 16.0 * amt, 3)]
                p[f"leg_{key}_tibia"]["rotation"]  = [round(t_rot[0], 3), round(t_rot[1], 3), round(t_rot[2] - s * 18.0 * amt, 3)]
                p[f"leg_{key}_tarsus"]["rotation"] = [round(a_rot[0], 3), round(a_rot[1], 3), round(a_rot[2] + s * 14.0 * amt, 3)]
        return p

    # -------------------------------------------------------------------------
    # 4. HORN_THREAT (1.30 s, hold, grounded — catapult brace -> explosive upward horn flip!)
    #    Hit / toss apex at t = 0.62 s (tick 12). Exact 0.00 deg seams at t=0 and t=L -> idle(0)!
    # -------------------------------------------------------------------------
    def _horn_threat(t, L):
        u = t / L
        # Phase 1: Hunker & cock horn low (peaks around u = 0.28)
        cock = pulse(u, 0.02, 0.24, 0.14, 0.12)
        # Phase 2: Explosive upward toss/flip (fires u = 0.36..0.52, apex at u = 0.48 -> t = 0.62 s!)
        toss = pulse(u, 0.34, 0.14, 0.16, 0.32)
        p = rig.empty_pose()

        p["body"]["position"]     = [0.0, round(-0.85 * cock + 0.55 * toss, 3), round(-0.45 * cock + 0.40 * toss, 3)]
        p["body"]["rotation"]     = [round(  8.5 * cock - 10.0 * toss, 3), 0.0, 0.0]
        p["pronotum"]["rotation"] = [round(  8.0 * cock - 14.0 * toss, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round(  9.5 * cock - 16.0 * toss, 3), 0.0, 0.0]
        p["horn"]["rotation"]     = [round(  8.0 * cock - 12.0 * toss, 3), 0.0, 0.0]

        p["antenna_l1"]["rotation"] = [round( 12.0 * cock + 18.0 * toss, 3), round( 18.0 * max(cock, toss), 3), round(-26.0 * cock, 3)]
        p["antenna_l2"]["rotation"] = [round(  6.0 * cock + 12.0 * toss, 3), round(  8.0 * max(cock, toss), 3), round(-12.0 * cock, 3)]
        p["antenna_r1"]["rotation"] = [round( 12.0 * cock + 18.0 * toss, 3), round(-18.0 * max(cock, toss), 3), round( 26.0 * cock, 3)]
        p["antenna_r2"]["rotation"] = [round(  6.0 * cock + 12.0 * toss, 3), round( -8.0 * max(cock, toss), 3), round( 12.0 * cock, 3)]

        _stowed_rhino_wings(p)
        rig.pin_all_legs(p)
        if u < 0.06:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.06, u))
        if u > 0.90:
            return _blend_poses(rig, p, p_idle0, smoothstep(0.90, 1.0, u))
        return p

    # -------------------------------------------------------------------------
    # 5. TAKEOFF (0.90 s, hold, gnd->air — zero-clip sequenced elytra -> wings -> liftoff!)
    # 6. FLY     (0.40 s, loop, airborne — heavy 22 deg nose-up humming scarab flight!)
    # 7. LAND    (0.90 s, hold, air->gnd — exact smooth reverse -> touchdown -> fold -> close!)
    # -------------------------------------------------------------------------
    FLY_LEN = 0.40

    def _fly(t, L):
        ph = 2.0 * math.pi * (t / L)
        s = math.sin(ph)
        c = math.cos(ph)
        flap_z  = 12.0 + 18.0 * s
        sweep_y = 14.0 * c
        pitch_x = 14.0 * c
        tip_lag = -10.0 * c

        p = rig.empty_pose()
        p["body"]["position"]     = [0.0, round(8.2 - 0.65 * s, 3), 0.0]
        p["body"]["rotation"]     = [round(-22.0 + 1.5 * s, 3), 0.0, round(-1.2 * s, 3)]
        p["pronotum"]["rotation"] = [round(-3.0 + 0.8 * c, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round( 6.0 - 1.2 * c, 3), 0.0, 0.0]
        p["horn"]["rotation"]     = [round( 2.0 - 0.8 * c, 3), 0.0, 0.0]

        p["antenna_l1"]["rotation"] = [round(16.0 + 4.0 * s, 3),  14.0, 0.0]
        p["antenna_l2"]["rotation"] = [round( 8.0 + 3.0 * c, 3),   6.0, 0.0]
        p["antenna_r1"]["rotation"] = [round(16.0 + 4.0 * c, 3), -14.0, 0.0]
        p["antenna_r2"]["rotation"] = [round( 8.0 + 3.0 * s, 3),  -6.0, 0.0]

        _rhino_flight_wings(p, 1.0, 1.0, 1.0, flap_z, sweep_y, pitch_x, tip_lag, 1.0)
        _tucked_flight_legs(p, ph=ph, wob_env=1.0)
        return p

    def _takeoff(t, L):
        u = t / L
        # Strictly sequenced:
        #   Phase 1 (0.02..0.34): Elytra pop HIGH & WIDE FIRST while wings stay 100% pleated flat!
        #   Phase 2 (0.31..0.60): Broad almond-leaf wings sweep out cleanly in open air & unfurl!
        #   Phase 3 (0.50..1.00 = last 0.40 s = 1 exact fly cycle): Liftoff & leg tuck -> exact 0.00 deg seam into fly(0)!
        ely_u    = ease(min(1.0, max(0.0, (u - 0.02) / 0.32)))
        wing_u   = ease(min(1.0, max(0.0, (u - 0.31) / 0.29)))
        out_u    = ease(min(1.0, max(0.0, (u - 0.40) / 0.24)))
        # Lift body height slightly ahead of pitching rump down so hind feet clear y=0 cleanly on BOTH takeoff & land!
        pos_u    = ease(min(1.0, max(0.0, (u - 0.48) / 0.44)))
        leg_u    = ease(min(1.0, max(0.0, (u - 0.50) / 0.38)))
        air_u    = ease(min(1.0, max(0.0, (u - 0.56) / 0.44)))
        beat_env = ease(min(1.0, max(0.0, (u - 0.54) / 0.22)))

        bph = 2.0 * math.pi * (t - (L - FLY_LEN)) / FLY_LEN
        s = math.sin(bph)
        c = math.cos(bph)
        flap_z  = 12.0 + 18.0 * s
        sweep_y = 14.0 * c
        pitch_x = 14.0 * c
        tip_lag = -10.0 * c

        p = rig.empty_pose()
        brace = pulse(u, 0.04, 0.16, 0.22, 0.18)
        p["body"]["position"]     = [0.0, round(-0.55 * brace + 8.2 * pos_u - 0.65 * s * beat_env, 3), 0.0]
        p["body"]["rotation"]     = [round(-5.0 * brace - 22.0 * air_u + 1.5 * s * beat_env, 3), 0.0, round(-1.2 * s * beat_env, 3)]
        p["pronotum"]["rotation"] = [round(-3.0 * air_u + 0.8 * c * beat_env, 3), 0.0, 0.0]
        p["head"]["rotation"]     = [round( 6.0 * air_u - 1.2 * c * beat_env, 3), 0.0, 0.0]
        p["horn"]["rotation"]     = [round( 2.0 * air_u - 0.8 * c * beat_env, 3), 0.0, 0.0]

        p["antenna_l1"]["rotation"] = [round(16.0 * ely_u + 4.0 * s * beat_env, 3), round( 14.0 * ely_u, 3), 0.0]
        p["antenna_l2"]["rotation"] = [round( 8.0 * ely_u + 3.0 * c * beat_env, 3), round(  6.0 * ely_u, 3), 0.0]
        p["antenna_r1"]["rotation"] = [round(16.0 * ely_u + 4.0 * c * beat_env, 3), round(-14.0 * ely_u, 3), 0.0]
        p["antenna_r2"]["rotation"] = [round( 8.0 * ely_u + 3.0 * s * beat_env, 3), round( -6.0 * ely_u, 3), 0.0]

        _rhino_flight_wings(p, ely_u, wing_u, out_u, flap_z, sweep_y, pitch_x, tip_lag, beat_env)

        # Blend legs cleanly from grounded y=0 pin -> tucked flight pose!
        p_gnd = rig.empty_pose()
        p_gnd["body"]["position"] = [0.0, round(-0.55 * brace, 3), 0.0]
        p_gnd["body"]["rotation"] = [round(-5.0 * brace, 3), 0.0, 0.0]
        rig.pin_all_legs(p_gnd)

        p_air = rig.empty_pose()
        _tucked_flight_legs(p_air, ph=bph, wob_env=beat_env)

        for key in LEG_KEYS:
            for seg in ("femur", "tibia", "tarsus"):
                bn = f"leg_{key}_{seg}"
                rg = p_gnd[bn]["rotation"]
                ra = p_air[bn]["rotation"]
                p[bn]["rotation"] = [round(rg[k] * (1.0 - leg_u) + ra[k] * leg_u, 3) for k in range(3)]
        return p

    def _land(t, L):
        # Exact smooth reverse: fly(0) -> touchdown -> wings fold in open air -> elytra close -> idle(0)!
        return _takeoff(L - t, L)

    # -------------------------------------------------------------------------
    # 8. DEATH (0.85 s, hold, grounded — heavy armored curl safely above y=0.000!)
    # -------------------------------------------------------------------------
    def _death(t, L):
        u = ease(t / L)
        u_leg = smoothstep(0.0, 0.55, t / L)
        u_drop = smoothstep(0.18, 1.0, t / L)
        p = rig.empty_pose()

        # Drop body gently onto lower sternum while curling all 6 fossorial legs up/inward strictly above y=0!
        p["body"]["position"]     = [0.0, round(-2.35 * u_drop, 3), 0.0]
        p["body"]["rotation"]     = [round( 2.5 * u, 3), 0.0, round(3.5 * u, 3)]
        p["pronotum"]["rotation"] = [round( 3.0 * u, 3), round(-3.0 * u, 3), 0.0]
        p["head"]["rotation"]     = [round( 6.0 * u, 3), round(-4.0 * u, 3), 0.0]
        p["horn"]["rotation"]     = [round( 3.0 * u, 3), 0.0, 0.0]

        p["antenna_l1"]["rotation"] = [round(18.0 * u, 3), round( 14.0 * u, 3), round(-22.0 * u, 3)]
        p["antenna_l2"]["rotation"] = [round(12.0 * u, 3), 0.0, round(-10.0 * u, 3)]
        p["antenna_r1"]["rotation"] = [round(18.0 * u, 3), round(-14.0 * u, 3), round( 22.0 * u, 3)]
        p["antenna_r2"]["rotation"] = [round(12.0 * u, 3), 0.0, round( 10.0 * u, 3)]

        _stowed_rhino_wings(p)
        for key in LEG_KEYS:
            rig.set_leg_fk(p, key, 0.0, 42.0 * u_leg, 26.0 * u_leg, 50.0 * u_leg, body_comp=False)

        if t < 0.06:
            return _blend_poses(rig, p_idle0, p, smoothstep(0.0, 0.06, t))
        return p

    clips = {
        "idle":        build_clip(2.80, lambda t: _idle(t, 2.80),        28, loop=True),
        "walk":        build_clip(0.80, lambda t: _walk(t, 0.80),        24, loop=True),
        "dig_push":    build_clip(1.80, lambda t: _dig_push(t, 1.80),    30, loop=True),
        "horn_threat": build_clip(1.30, lambda t: _horn_threat(t, 1.30), 26, loop="hold"),
        "takeoff":     build_clip(0.90, lambda t: _takeoff(t, 0.90),     28, loop="hold"),
        "fly":         build_clip(FLY_LEN, lambda t: _fly(t, FLY_LEN),   20, loop=True),
        "land":        build_clip(0.90, lambda t: _land(t, 0.90),        28, loop="hold"),
        "death":       build_clip(0.85, lambda t: _death(t, 0.85),       18, loop="hold"),
    }
    for c in clips.values():
        _unwrap_clip_rotations(c)
    return clips


def build_body_plan(bones):
    px = round(rb_mod.MODEL_SCALE / 16.0, 7)
    return {
        "model": "rhinoceros_beetle",
        "about": (
            "Savanna Rhinoceros Beetle (Oryctes boas) — Prey Batch 2 (#4 of 4), "
            "33 bones, 188/300 boxes (Male) / 176/300 boxes (Hornless Female), "
            "~0.403b L x 0.676b open wing span at MODEL_SCALE=0.160, 2 coats (Savanna Mahogany & "
            "Midnight Obsidian) x 2 forms (512x512 lossless RGBA cutout), 8 shared clips."
        ),
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": [],
            "antennae": {
                "left":  ["antenna_l1", "antenna_l2"],
                "right": ["antenna_r1", "antenna_r2"],
            },
        },
        "chain": ["horn", "head", "pronotum", "body"],
        "legs": {
            k: [f"leg_{k}_femur", f"leg_{k}_tibia", f"leg_{k}_tarsus"]
            for k in LEG_KEYS
        },
        "bones": {b["name"]: b["name"] for b in bones},
        "checks": {
            "about": "Offline checks for tools/clip_check.py (MODEL_SCALE=0.160 -> px=0.010 blocks/px).",
            "px": px,
            "blend": 4,
            "walks": {"walk": WALK_SPEED_PX},
            "air": ["fly"],
            "feet_parts": ["tarsus"],
            "feet_free": ["takeoff", "fly", "land", "death"],
            "feet_up_ok": {
                "dig_push": ["l1", "r1"],
                "takeoff":  "*",
                "fly":      "*",
                "land":     "*",
                "death":    "*",
            },
            "tuck_ok": ["takeoff", "fly", "land", "death"],
            "body_bones": ["body"],
            "ground_clear": 2.0,
            "switches": [
                ["idle",        "walk"],
                ["walk",        "idle"],
                ["idle",        "dig_push"],
                ["dig_push",    "idle"],
                ["idle",        "horn_threat"],
                ["horn_threat", "idle"],
                ["idle",        "takeoff"],
                ["takeoff",     "fly"],
                ["fly",         "land"],
                ["land",        "idle"],
                ["idle",        "death"],
            ],
        },
    }


def main():
    raw_male   = rb_mod.build_bones(form="male")
    raw_female = rb_mod.build_bones(form="female")

    # Shared animation suite built on Male rig (identical leg/wing/head/body pivots for Female!)
    clips = build_rhino_clips(raw_male)
    plan  = build_body_plan(raw_male)

    # Paint all 4 lossless 512x512 RGBA textures (Male & Female x Mahogany & Obsidian)
    ub_m, rows_mm, tw_m, th_m = paint_faces(
        raw_male, rb_mod.TEXELS, rb_mod.make_paint_rhino("mahogany", "painted"), world_coords=False,
    )
    _, rows_mo, tw_mo, th_mo = paint_faces(
        raw_male, rb_mod.TEXELS, rb_mod.make_paint_rhino("obsidian", "painted"), world_coords=False,
    )
    assert (tw_m, th_m) == (tw_mo, th_mo), "Male coats must share exact texture dimensions!"

    ub_f, rows_fm, tw_f, th_f = paint_faces(
        raw_female, rb_mod.TEXELS, rb_mod.make_paint_rhino("mahogany", "painted"), world_coords=False,
    )
    _, rows_fo, tw_fo, th_fo = paint_faces(
        raw_female, rb_mod.TEXELS, rb_mod.make_paint_rhino("obsidian", "painted"), world_coords=False,
    )
    assert (tw_f, th_f) == (tw_fo, th_fo), "Female coats must share exact texture dimensions!"

    files = {
        "geo/entity/rhinoceros_beetle.geo.json":                     geo("rhinoceros_beetle", ub_m, tw_m, th_m, (0.85, 0.55, [0.0, 0.22, 0.0])),
        "geo/entity/rhinoceros_beetle_female.geo.json":              geo("rhinoceros_beetle_female", ub_f, tw_f, th_f, (0.85, 0.55, [0.0, 0.22, 0.0])),
        "textures/entity/rhinoceros_beetle.png":                     png(rows_mm),
        "textures/entity/rhinoceros_beetle_obsidian.png":            png(rows_mo),
        "textures/entity/rhinoceros_beetle_female.png":              png(rows_fm),
        "textures/entity/rhinoceros_beetle_female_obsidian.png":     png(rows_fo),
        "animations/entity/rhinoceros_beetle.animation.json":        animations(clips),
        "body_plans/rhinoceros_beetle.json":                         plan,
    }
    write_assets(files, mod="savanna", faces=True)

    # Register in body_plans/index.json if not already listed
    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    idx_data = json.loads(idx_path.read_text(encoding="utf-8"))
    if "rhinoceros_beetle" not in idx_data["plans"]:
        idx_data["plans"].append("rhinoceros_beetle")
        idx_path.write_text(json.dumps(idx_data, indent=1) + "\n", encoding="utf-8")
        print("registered rhinoceros_beetle in body_plans/index.json")

    print(
        f"Exported Savanna Rhinoceros Beetle: 33 bones, "
        f"{sum(len(b.get('cubes', [])) for b in raw_male)}/300 Male boxes, "
        f"{sum(len(b.get('cubes', [])) for b in raw_female)}/300 Female boxes, "
        f"4 lossless RGBA textures ({tw_m}x{th_m}), {len(clips)} shared clips "
        f"(walk={WALK_SPEED_B:.3f} b/s)!"
    )


if __name__ == "__main__":
    main()
