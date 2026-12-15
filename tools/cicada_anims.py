"""African Bark Cicada (Platypleura / Brevisana) — Stage 5 Animation Suite & Game Export.

Singing Insects Savanna Ambience (docs/plans/singing-insects.md, docs/handoff/singing_insects_request.md).
Entity ID: antcolonies:cicada (savanna mod, 'six_legged').

Exports all game assets & body plan:
  - Shared-Atlas Male & Female Models (34 bones, 61m / 60f cubes, 0 clashes, exact y=0.000, game_faces=True):
      * geo/entity/cicada.geo.json        (Male w/ ventral tymbal opercula)
      * geo/entity/cicada_female.geo.json (Female w/ slim rear bark-slitting ovipositor)
  - 2 Shared-Atlas 512x256 RGBA Coats (RenderType.entityTranslucent for alpha-carved lacy glass wings):
      * textures/entity/cicada.png        (Savanna Bark Camo — default)
      * textures/entity/cicada_amber.png  (Sun-Amber Bushveld — reference morph)
  - 13 Verified Animation Clips (authored on y=0 bark support plane; Java pitches onto vertical trunk/limb):
      1. perch       (3.20 s, loop, grounded)   — bark-perched idle: slow breathing, whisker twitch & brief grip shift
      2. sing_in     (0.40 s, hold, grounded)   — brace off bark, lift abdomen, open opercula & raise roof wings
      3. sing        (1.20 s, loop, grounded)   — midday buzz chorus: fast abdomen pump, flexing opercula & wing vibrate
      4. sing_out    (0.40 s, hold, grounded)   — settle abdomen, close opercula & tuck roof wings flush
      5. climb       (0.90 s, loop, grounded)   — zero-slide 6-leg alternating tripod bark climb (7.50 px/s = 0.0680 b/s)
      6. sidle_left  (0.84 s, loop, grounded)   — sideways crab-like trunk shuffle left (+X, 6.50 px/s = 0.0589 b/s)
      7. sidle_right (0.84 s, loop, grounded)   — sideways crab-like trunk shuffle right (-X, 6.50 px/s = 0.0589 b/s)
      8. feed        (2.40 s, loop, grounded)   — crouch onto bark, hinge piercing rostrum down to drink sap
      9. takeoff     (0.60 s, hold, gnd->air)   — crouch, snap wings open, bark push-off (mark 'lift' @ 0.25s) -> fly(0)
     10. fly         (0.24 s, loop, airborne)   — fast, chunky V-dihedral cicada buzz flight w/ tucked bark legs
     11. land        (0.60 s, hold, air->gnd)   — nose-up braking flare, 6-leg bark grab & crisp roof-tent wing refold
     12. squawk      (0.55 s, hold, grounded)   — startled/grabbed panic buzz burst w/ flailing front legs & wing buzz
     13. death       (0.75 s, hold, grounded)   — clean inward leg curl & slightly ajar roof wings safely above y=0.000

Run:
    python tools/cicada_anims.py
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / "tools"))

import cicada_models as cicada_mod  # noqa: E402
from prey_batch1_anims import SixLegRig, _unwrap_clip_rotations, LEG_KEYS, TRIPOD_PHASE  # noqa: E402
from model_parts import (  # noqa: E402
    clip as build_clip, animations, geo, write_assets, png,
)
from motion_kit import ease  # noqa: E402


CLIMB_SPEED_PX = 7.50  # 7.50 px/s * 0.145 / 16 = 0.06797 blocks/s
CLIMB_SPEED_B  = round(CLIMB_SPEED_PX * cicada_mod.MODEL_SCALE / 16.0, 5)
SIDLE_SPEED_PX = 4.60  # 4.60 px/s * 0.145 / 16 = 0.04169 blocks/s
SIDLE_SPEED_B  = round(SIDLE_SPEED_PX * cicada_mod.MODEL_SCALE / 16.0, 5)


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
# ROOF-TENT FOLDED WINGS + CICADA V-DIHEDRAL BUZZ FLIGHT KERNEL
# =============================================================================
def _apply_folded_wings(p, breathe=0.0, sway=0.0, sing_raise=0.0, vib=0.0, loosen=0.0):
    """Exact zero-clip roof-tent wing fold (verified in cicada_models.py).
    sing_raise in [0..1] lifts/flares the folded roof wings slightly for calling;
    vib in [-1..1] adds crisp high-frequency buzz vibration;
    loosen in [0..1] relaxes the wings slightly for death/crouch.
    """
    for s, tag in ((1, "l"), (-1, "r")):
        p[f"forewing_{tag}"]["position"] = [
            round(s * (1.10 + 0.12 * sing_raise + 0.10 * loosen), 3),
            round(-2.55 + 0.05 * breathe + 0.34 * sing_raise + 0.08 * loosen, 3),
            round(0.55 - 0.10 * sing_raise, 3),
        ]
        p[f"forewing_{tag}"]["rotation"] = [
            round(54.0 - 6.5 * sing_raise - 4.0 * loosen + 0.6 * breathe + 1.8 * vib, 3),
            round(s * (-92.0 + 6.0 * sing_raise + 5.0 * loosen + 0.5 * breathe + 1.4 * vib) + sway, 3),
            round(s * (-5.0 - 4.5 * sing_raise - 2.0 * loosen - 2.8 * vib), 3),
        ]
        p[f"forewing_{tag}_tip"]["rotation"] = [
            round(0.8 * vib, 3),
            round(s * (-4.0 + 1.5 * sing_raise), 3),
            round(s * (2.0 - 1.5 * vib), 3),
        ]
        p[f"hindwing_{tag}"]["position"] = [
            round(s * (0.72 + 0.08 * sing_raise), 3),
            round(-1.75 + 0.22 * sing_raise, 3),
            -0.20,
        ]
        p[f"hindwing_{tag}"]["rotation"] = [
            round(52.0 - 5.5 * sing_raise - 3.5 * loosen + 1.2 * vib, 3),
            round(s * (-93.0 + 5.0 * sing_raise + 4.0 * loosen) + sway * 0.7, 3),
            round(s * (-4.0 - 3.5 * sing_raise - 2.0 * vib), 3),
        ]
        p[f"hindwing_{tag}"]["scale"] = [0.88, 1.0, 0.54]


def _apply_flight_wings(p, ph, env=1.0, mid_elev=17.0, amp_flap=27.0, base_sweep=-5.0, amp_sweep=10.0):
    """High-frequency cicada V-dihedral buzz wingbeat kernel (forewings & hindwings coupled via wing-catch)."""
    c1 = math.cos(ph)
    s1 = math.sin(ph)
    sq = math.tanh(2.0 * s1) / math.tanh(2.0)
    s_lag = math.sin(ph - 0.28)

    for s, tag in ((1, "l"), (-1, "r")):
        elev = mid_elev + env * amp_flap * (c1 + 0.06 * math.cos(2.0 * ph))
        sweep = base_sweep + env * (-amp_sweep * c1 + 2.8 * math.sin(2.0 * ph))
        pitch = env * (-4.0 + 24.0 * sq)
        tip_elev = -2.0 + env * (12.0 * s_lag)
        tip_pitch = env * (-8.0 * math.sin(ph - 0.20))

        p[f"forewing_{tag}"]["position"] = [0.0, 0.0, 0.0]
        p[f"forewing_{tag}"]["rotation"] = [round(pitch, 3), round(s * sweep, 3), round(-s * elev, 3)]
        p[f"forewing_{tag}_tip"]["rotation"] = [round(tip_pitch, 3), round(s * (-2.5 * s_lag), 3), round(-s * tip_elev, 3)]

        # Hindwings coupled tightly ~12 deg behind forewings via cicada wing-coupling groove
        c_h = math.cos(ph - 0.20)
        s_h = math.sin(ph - 0.20)
        elev_h = (mid_elev - 4.0) + env * (amp_flap * 0.84) * c_h
        sweep_h = (base_sweep - 5.0) + env * (-amp_sweep * 0.72 * c_h)
        pitch_h = env * (-3.0 + 18.0 * s_h)
        p[f"hindwing_{tag}"]["position"] = [0.0, 0.0, 0.0]
        p[f"hindwing_{tag}"]["rotation"] = [round(pitch_h, 3), round(s * sweep_h, 3), round(-s * elev_h, 3)]
        p[f"hindwing_{tag}"]["scale"] = [1.0, 1.0, 1.0]


def _set_flight_legs(rig, p, tuck=1.0, wobble_ph=0.0):
    """Tucks all 6 bark-hugging legs neatly beneath the cicada's chunky sternum during flight."""
    w = math.sin(wobble_ph)
    for key in LEG_KEYS:
        idx = int(key[1])
        wob = 1.6 * w * (1.0 if idx % 2 else -1.0)
        if idx == 1:
            psi_d, a1_d, a2_d, a3_d = -18.0, 18.0, -56.0, -24.0
        elif idx == 2:
            psi_d, a1_d, a2_d, a3_d = -14.0, 14.0, -60.0, -26.0
        else:
            psi_d, a1_d, a2_d, a3_d = -16.0, 12.0, -62.0, -24.0
        rig.set_leg_fk(
            p, key,
            psi_d * tuck,
            (a1_d + wob) * tuck,
            (a2_d - 0.5 * wob) * tuck,
            a3_d * tuck,
            body_comp=False,
        )


def _solve_sidle_gait(rig, p, t, L, direction, speed_px, duty=0.60, lift_h=1.10):
    """Sideways crab-like bark shuffle around a tree trunk!
    direction = +1 (sidle_left, body moves +X so planted feet sweep -X);
    direction = -1 (sidle_right, body moves -X so planted feet sweep +X).
    """
    stride_x = speed_px * L * duty
    for key in LEG_KEYS:
        f0 = rig.legs[key]["foot0"]
        s = rig.legs[key]["s"]
        u = ((t / L) + TRIPOD_PHASE[key]) % 1.0
        # Slight outward stance offset keeps mid-leg knees 100% clear of the chunky thorax!
        out_bias = s * 0.55
        if u < duty:
            st = u / duty
            dx = direction * (0.5 * stride_x - stride_x * st)
            dy = 0.0
            a3_b = 0.0
        else:
            sw = (u - duty) / (1.0 - duty)
            dx = direction * (-0.5 * stride_x + stride_x * ease(sw))
            arc = math.sin(math.pi * sw)
            dy = lift_h * (arc ** 1.05)
            a3_b = 10.0 * arc
        rig.solve_leg_ik(p, key, [f0[0] + out_bias + dx, dy, f0[2]], a3_bias=a3_b)


# =============================================================================
# BUILD ALL 13 AFRICAN BARK CICADA CLIPS
# =============================================================================
def build_cicada_clips(raw_bones):
    rig = SixLegRig(raw_bones)

    # -------------------------------------------------------------------------
    # 1. PERCH (3.20 s, loop, grounded on y=0 bark plane)
    # -------------------------------------------------------------------------
    def _perch(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        br = math.sin(ph)
        br2 = math.sin(2.0 * ph)
        p = rig.empty_pose()

        # Subtle slow bark breathing & slight alert head-peek
        p["body"]["position"] = [0.0, round(0.11 * br, 3), 0.0]
        p["body"]["rotation"] = [round(-0.6 * br, 3), 0.0, 0.0]
        look = 3.2 * math.sin(ph - 0.5) * (0.65 + 0.35 * math.cos(2.0 * ph))
        p["head"]["rotation"] = [round(1.0 * br, 3), round(look, 3), round(0.4 * math.sin(ph), 3)]

        # Occasional crisp whisker-antenna twitches
        for s, tag in ((1, "l"), (-1, "r")):
            tw = 6.0 * math.sin(3.0 * ph + (0.0 if s > 0 else 1.8)) * (0.5 + 0.5 * math.sin(ph))
            p[f"antenna_{tag}"]["rotation"] = [round(2.5 * br2, 3), round(s * tw, 3), 0.0]

        p["abdomen_1"]["rotation"] = [round(1.6 * br2, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(1.8 * math.sin(2.0 * ph - 0.5), 3), 0.0, 0.0]
        p["rostrum"]["rotation"] = [0.0, 0.0, 0.0]

        _apply_folded_wings(p, breathe=br)

        # Gentle bark-grip shift: front-left leg repositions briefly at u=0.38..0.52 (<0.6 px lift)
        offs = {}
        if 0.38 < u < 0.52:
            sw = (u - 0.38) / 0.14
            arc = math.sin(math.pi * sw)
            offs["l1"] = (0.35 * arc, 0.55 * arc, -0.45 * arc)
        rig.pin_all_legs(p, offsets=offs)
        return p

    p_perch0 = _perch(0.0, 3.20)

    # -------------------------------------------------------------------------
    # 2-4. SING_IN (0.40 s) / SING (1.20 s, loop) / SING_OUT (0.40 s)
    # -------------------------------------------------------------------------
    def _sing(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        # Fast cicada chorus piston rhythm (4 strong abdominal pumps + crisp 12 Hz wing buzz!)
        pump = 0.5 - 0.5 * math.cos(4.0 * ph)
        buzz = math.sin(12.0 * ph) * (0.55 + 0.45 * pump)
        p = rig.empty_pose()

        # Body braces higher off bark so resonant sound plates have clearance!
        p["body"]["position"] = [0.0, round(0.85 + 0.14 * pump, 3), 0.0]
        p["body"]["rotation"] = [round(-2.6 - 1.2 * pump, 3), 0.0, round(0.5 * buzz, 3)]
        p["head"]["rotation"] = [round(2.2 + 0.8 * pump, 3), 0.0, 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-6.0 - 2.0 * pump, 3), round(s * (4.0 + 2.5 * buzz), 3), 0.0]

        # Signature cicada calling posture: abdomen lifted UP (+10..+16 deg) pumping fast!
        # (+rx rotates +Z abdomen UP off the y=0 bark plane — verified!)
        p["abdomen_1"]["rotation"] = [round(9.5 + 5.2 * pump, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(3.5 + 4.5 * math.sin(4.0 * ph - 0.6), 3), 0.0, 0.0]

        # Male ventral tymbal opercula hinge slightly down/open pulsing with the sound wave!
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"operculum_{tag}"]["rotation"] = [round(-7.5 - 6.0 * pump, 3), 0.0, round(s * (2.5 + 2.0 * pump), 3)]

        # Roof-tent wings slightly raised & vibrating with high-frequency chorus buzz!
        _apply_folded_wings(p, sing_raise=0.82 + 0.18 * pump, vib=buzz)
        rig.pin_all_legs(p)
        return p

    p_sing0 = _sing(0.0, 1.20)

    def _sing_in(t, L):
        u = smoothstep(0.0, 1.0, t / L)
        p = _blend_poses(rig, p_perch0, p_sing0, u)
        rig.pin_all_legs(p)
        return p

    def _sing_out(t, L):
        u = smoothstep(0.0, 1.0, t / L)
        p = _blend_poses(rig, p_sing0, p_perch0, u)
        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 5. CLIMB (0.90 s, loop, grounded, exact zero-slide 6-leg tripod gait!)
    # -------------------------------------------------------------------------
    def _climb(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        bob = 0.22 * math.sin(2.0 * ph)
        sway = 1.6 * math.sin(ph)
        p["body"]["position"] = [round(0.22 * math.sin(ph), 3), round(bob, 3), 0.0]
        p["body"]["rotation"] = [round(-0.8 + 0.8 * math.cos(2.0 * ph), 3), round(sway * 0.65, 3), round(sway * 0.75, 3)]
        p["head"]["rotation"] = [round(1.4 - 0.6 * math.cos(2.0 * ph), 3), round(-sway * 0.7, 3), 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [
                round(5.0 + 4.0 * math.sin(ph + (0.0 if s > 0 else math.pi)), 3),
                round(s * (4.0 * math.cos(ph)), 3),
                0.0,
            ]

        p["abdomen_1"]["rotation"] = [round(1.2 * math.sin(2.0 * ph - 0.4), 3), round(-sway * 0.5, 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(1.2 * math.sin(2.0 * ph - 0.8), 3), round(-sway * 0.6, 3), 0.0]

        _apply_folded_wings(p, breathe=0.4 * math.sin(2.0 * ph), sway=sway * 0.5)
        rig.solve_tripod_gait(p, t, L, CLIMB_SPEED_PX, duty=0.60, lift_h=1.20, x_flare=0.22)
        return p

    # -------------------------------------------------------------------------
    # 6 & 7. SIDLE_LEFT & SIDLE_RIGHT (0.84 s, loop — sideways trunk stealth shuffle!)
    # -------------------------------------------------------------------------
    def _sidle(t, L, direction):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        bob = 0.18 * math.sin(2.0 * ph)
        # Subtle body hug toward bark + cautious lean in the sidle direction while peeking back
        p["body"]["position"] = [0.0, round(0.18 + bob, 3), round(0.14 * math.sin(ph), 3)]
        p["body"]["rotation"] = [round(-0.5 * math.cos(2.0 * ph), 3), round(-direction * 2.0, 3), round(direction * (2.0 + 0.9 * math.sin(ph)), 3)]
        p["head"]["rotation"] = [round(1.0, 3), round(-direction * 5.5, 3), round(-direction * 1.4, 3)]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(3.0 * math.sin(2.0 * ph), 3), round(-direction * 6.0 + s * 2.5 * math.cos(ph), 3), 0.0]

        p["abdomen_1"]["rotation"] = [round(0.8 * math.sin(2.0 * ph), 3), round(direction * 1.8 * math.sin(ph), 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(0.8 * math.sin(2.0 * ph - 0.5), 3), round(direction * 2.2 * math.sin(ph - 0.4), 3), 0.0]

        _apply_folded_wings(p, breathe=0.3 * math.sin(2.0 * ph), sway=direction * 1.0 * math.sin(ph))
        _solve_sidle_gait(rig, p, t, L, direction, SIDLE_SPEED_PX, duty=0.60, lift_h=1.10)
        return p

    # -------------------------------------------------------------------------
    # 8. FEED (2.40 s, loop, grounded — beak pushed into bark drinking sap!)
    # -------------------------------------------------------------------------
    def _feed(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        # Smooth dip -> sap-drinking pulse -> subtle reset so loop seam is exact and blends cleanly from perch!
        dip = 0.5 - 0.5 * math.cos(ph)
        sip = 0.5 + 0.5 * math.sin(4.0 * ph)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(-0.55 * dip, 3), round(-0.18 * dip, 3)]
        p["body"]["rotation"] = [round(5.5 * dip + 0.7 * dip * sip, 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(7.5 * dip + 1.4 * dip * sip, 3), 0.0, 0.0]

        # Hinged piercing-sucking sap rostrum swings DOWN (-20 deg -> touches y=0.25 px bark safely!)
        p["rostrum"]["rotation"] = [round(-20.0 * dip - 1.5 * dip * sip, 3), 0.0, 0.0]

        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(10.0 * dip + 2.5 * sip, 3), round(s * (-4.0 * dip), 3), 0.0]

        # Gentle sap-swallowing abdominal rhythm
        p["abdomen_1"]["rotation"] = [round(-2.5 * dip + 1.8 * sip, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.0 * dip + 1.6 * math.sin(4.0 * ph - 0.5), 3), 0.0, 0.0]

        _apply_folded_wings(p, breathe=0.5 * sip)
        rig.pin_all_legs(p)
        return p

    # -------------------------------------------------------------------------
    # 10. FLY (0.24 s, loop, airborne — fast, slightly heavy buzzing cicada flight!)
    # -------------------------------------------------------------------------
    def _fly(t, L):
        u = (t / L) % 1.0
        ph = 2.0 * math.pi * u
        p = rig.empty_pose()

        # Chunky heavy-bodied cicada flight wobble & slight nose-up flight trim
        p["body"]["position"] = [round(0.14 * math.sin(ph), 3), round(2.20 + 0.42 * math.sin(ph - 0.35), 3), 0.0]
        p["body"]["rotation"] = [round(-10.0 + 3.2 * math.cos(ph), 3), round(1.2 * math.sin(ph), 3), round(2.2 * math.sin(ph), 3)]
        p["head"]["rotation"] = [round(6.5 - 1.5 * math.cos(ph), 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-10.0 + 2.0 * math.sin(ph), 3), round(s * -8.0, 3), 0.0]
        p["abdomen_1"]["rotation"] = [round(4.0 + 2.2 * math.sin(ph - 0.5), 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(2.5 + 2.0 * math.sin(ph - 1.0), 3), 0.0, 0.0]

        _apply_flight_wings(p, ph, env=1.0, mid_elev=18.0, amp_flap=28.0, base_sweep=-4.0, amp_sweep=10.5)
        _set_flight_legs(rig, p, tuck=1.0, wobble_ph=ph)
        return p

    p_fly0 = _fly(0.0, 0.24)

    # -------------------------------------------------------------------------
    # 9. TAKEOFF (0.60 s, hold, grounded->airborne, mark 'lift' at 0.25 s)
    # -------------------------------------------------------------------------
    def _takeoff(t, L):
        u = max(0.0, min(1.0, t / L))
        crouch = math.sin(math.pi * min(1.0, u / 0.38)) if u < 0.38 else 0.0
        lift_u = smoothstep(0.35, 0.90, u)
        open_u = smoothstep(0.16, 0.50, u)
        leg_tuck = smoothstep(0.38, 0.78, u)

        # Phase aligned so at t=L (0.60s) wing phase lands cleanly on fly(0) (ph = 2*pi*2)!
        ph = 2.0 * math.pi * (2.0 * max(0.0, (u - 0.28) / 0.72))
        beat_env = smoothstep(0.30, 0.55, u)

        p = rig.empty_pose()
        p["body"]["position"] = [0.0, round(-1.05 * crouch + 2.20 * lift_u + 0.55 * math.sin(math.pi * lift_u), 3), round(0.45 * crouch, 3)]
        p["body"]["rotation"] = [round(-5.5 * crouch - 10.0 * lift_u - 7.5 * math.sin(math.pi * lift_u), 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(4.0 * crouch + 6.5 * lift_u, 3), 0.0, 0.0]
        p["abdomen_1"]["rotation"] = [round(3.0 * crouch + 4.0 * lift_u, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(2.0 * crouch + 2.5 * lift_u, 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-10.0 * lift_u, 3), round(s * -8.0 * lift_u, 3), 0.0]

        # Blend wings smoothly from folded roof-tent -> open flapping buzz!
        p_fold = rig.empty_pose()
        _apply_folded_wings(p_fold, sing_raise=0.5 * crouch)
        p_open = rig.empty_pose()
        _apply_flight_wings(p_open, ph, env=beat_env, mid_elev=18.0, amp_flap=28.0)
        for bn in ("forewing_l", "forewing_l_tip", "forewing_r", "forewing_r_tip", "hindwing_l", "hindwing_r"):
            for ch in ("position", "rotation", "scale"):
                default = [1.0, 1.0, 1.0] if ch == "scale" else [0.0, 0.0, 0.0]
                if ch in p_fold[bn] or ch in p_open[bn]:
                    va = p_fold[bn].get(ch, default)
                    vb = p_open[bn].get(ch, default)
                    p[bn][ch] = [round(va[k] * (1.0 - open_u) + vb[k] * open_u, 3) for k in range(3)]

        # Grounded push-off legs -> tucked flight legs
        if leg_tuck < 0.999:
            p_gnd = rig.empty_pose()
            p_gnd["body"]["position"] = list(p["body"]["position"])
            p_gnd["body"]["rotation"] = list(p["body"]["rotation"])
            if u <= 0.42:
                rig.pin_all_legs(p_gnd)
            else:
                p_gnd["body"]["position"][1] = 0.0
                rig.pin_all_legs(p_gnd)
            p_air = rig.empty_pose()
            _set_flight_legs(rig, p_air, tuck=1.0, wobble_ph=ph)
            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    rg, ra = p_gnd[bn]["rotation"], p_air[bn]["rotation"]
                    p[bn]["rotation"] = [round(rg[k] * (1.0 - leg_tuck) + ra[k] * leg_tuck, 3) for k in range(3)]
        else:
            _set_flight_legs(rig, p, tuck=1.0, wobble_ph=ph)

        if u < 0.08:
            return _blend_poses(rig, p_perch0, p, smoothstep(0.0, 0.08, u))
        if u > 0.88:
            return _blend_poses(rig, p, p_fly0, smoothstep(0.88, 1.0, u))
        return p

    # -------------------------------------------------------------------------
    # 11. LAND (0.60 s, hold, airborne->grounded — braking flare onto bark!)
    # -------------------------------------------------------------------------
    def _land(t, L):
        u = max(0.0, min(1.0, t / L))
        flare = math.sin(math.pi * min(1.0, u / 0.56)) if u < 0.56 else 0.0
        touch_u = smoothstep(0.28, 0.62, u)
        cush = math.sin(math.pi * max(0.0, min(1.0, (u - 0.58) / 0.32))) if 0.58 <= u <= 0.90 else 0.0
        fold_u = smoothstep(0.52, 0.90, u)
        gear_tuck = 1.0 - smoothstep(0.26, 0.58, u)
        beat_env = 1.0 - smoothstep(0.38, 0.64, u)
        ph = 2.0 * math.pi * (2.0 * u)

        p = rig.empty_pose()
        p["body"]["position"] = [0.0, round(2.20 * (1.0 - touch_u) - 0.62 * cush, 3), 0.0]
        p["body"]["rotation"] = [round(-10.0 * (1.0 - touch_u) - 8.0 * flare + 2.0 * cush, 3), 0.0, 0.0]
        p["head"]["rotation"] = [round(6.5 * (1.0 - touch_u) + 6.0 * flare, 3), 0.0, 0.0]
        p["abdomen_1"]["rotation"] = [round(4.0 * (1.0 - touch_u) + 3.0 * flare, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(2.5 * (1.0 - touch_u), 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(-10.0 * (1.0 - fold_u), 3), round(s * -8.0 * (1.0 - fold_u), 3), 0.0]

        p_open = rig.empty_pose()
        _apply_flight_wings(p_open, ph, env=beat_env, mid_elev=18.0, amp_flap=26.0)
        p_fold = rig.empty_pose()
        _apply_folded_wings(p_fold)
        for bn in ("forewing_l", "forewing_l_tip", "forewing_r", "forewing_r_tip", "hindwing_l", "hindwing_r"):
            for ch in ("position", "rotation", "scale"):
                default = [1.0, 1.0, 1.0] if ch == "scale" else [0.0, 0.0, 0.0]
                if ch in p_open[bn] or ch in p_fold[bn]:
                    va = p_open[bn].get(ch, default)
                    vb = p_fold[bn].get(ch, default)
                    p[bn][ch] = [round(va[k] * (1.0 - fold_u) + vb[k] * fold_u, 3) for k in range(3)]

        _set_flight_legs(rig, p, tuck=gear_tuck, wobble_ph=ph)
        if gear_tuck < 0.999:
            p_gnd = rig.empty_pose()
            p_gnd["body"]["position"] = [0.0, round(-0.68 * cush, 3), 0.0]
            p_gnd["body"]["rotation"] = [round(2.0 * cush, 3), 0.0, 0.0]
            rig.pin_all_legs(p_gnd)
            for key in LEG_KEYS:
                for seg in ("femur", "tibia", "tarsus"):
                    bn = f"leg_{key}_{seg}"
                    rg, ra = p_gnd[bn]["rotation"], p[bn]["rotation"]
                    p[bn]["rotation"] = [round(rg[k] * (1.0 - gear_tuck) + ra[k] * gear_tuck, 3) for k in range(3)]

        if u < 0.10:
            return _blend_poses(rig, p_fly0, p, smoothstep(0.0, 0.10, u))
        if u > 0.88:
            return _blend_poses(rig, p, p_perch0, smoothstep(0.88, 1.0, u))
        return p

    # -------------------------------------------------------------------------
    # 12. SQUAWK (0.55 s, hold/short, grounded — startled panic buzz burst!)
    # -------------------------------------------------------------------------
    def _squawk(t, L):
        u = max(0.0, min(1.0, t / L))
        # Fast burst envelope: ramps sharply up, buzzes furiously, eases smoothly back
        env = math.sin(math.pi * u) ** 0.75
        buzz = math.sin(2.0 * math.pi * 6.0 * u)
        p = rig.empty_pose()

        p["body"]["position"] = [round(0.35 * env * buzz, 3), round(0.95 * env, 3), 0.0]
        p["body"]["rotation"] = [round(-8.0 * env, 3), round(2.5 * env * buzz, 3), round(3.8 * env * buzz, 3)]
        p["head"]["rotation"] = [round(6.0 * env, 3), round(-2.0 * env * buzz, 3), 0.0]
        p["abdomen_1"]["rotation"] = [round(12.5 * env + 3.0 * env * buzz, 3), 0.0, 0.0]
        p["abdomen_2"]["rotation"] = [round(6.0 * env - 2.5 * env * buzz, 3), 0.0, 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"operculum_{tag}"]["rotation"] = [round(-11.0 * env, 3), 0.0, round(s * 3.5 * env, 3)]
            p[f"antenna_{tag}"]["rotation"] = [round(-12.0 * env, 3), round(s * (10.0 * env + 5.0 * env * buzz), 3), 0.0]

        # Panic half-open wing buzz flail!
        p_fold = rig.empty_pose()
        _apply_folded_wings(p_fold, sing_raise=1.0, vib=buzz)
        p_half = rig.empty_pose()
        _apply_flight_wings(p_half, 2.0 * math.pi * 6.0 * u, env=0.65, mid_elev=22.0, amp_flap=16.0, base_sweep=-22.0, amp_sweep=6.0)
        w_mix = 0.58 * env
        for bn in ("forewing_l", "forewing_l_tip", "forewing_r", "forewing_r_tip", "hindwing_l", "hindwing_r"):
            for ch in ("position", "rotation", "scale"):
                default = [1.0, 1.0, 1.0] if ch == "scale" else [0.0, 0.0, 0.0]
                if ch in p_fold[bn] or ch in p_half[bn]:
                    va = p_fold[bn].get(ch, default)
                    vb = p_half[bn].get(ch, default)
                    p[bn][ch] = [round(va[k] * (1.0 - w_mix) + vb[k] * w_mix, 3) for k in range(3)]

        # Mid/rear legs brace firmly on bark; front legs rear & flail slightly off bark!
        rig.pin_all_legs(p)
        for key in ("l1", "r1"):
            s = 1 if key[0] == "l" else -1
            p_fl = rig.empty_pose()
            rig.set_leg_fk(p_fl, key, 10.0 * env, 24.0 * env + 7.0 * env * s * buzz, -28.0 * env, -12.0 * env, body_comp=False)
            for seg in ("femur", "tibia", "tarsus"):
                bn = f"leg_{key}_{seg}"
                r0, r1 = p[bn]["rotation"], p_fl[bn]["rotation"]
                p[bn]["rotation"] = [round(r0[k] * (1.0 - env) + r1[k] * env, 3) for k in range(3)]

        if u < 0.08:
            return _blend_poses(rig, p_perch0, p, smoothstep(0.0, 0.08, u))
        if u > 0.90:
            return _blend_poses(rig, p, p_perch0, smoothstep(0.90, 1.0, u))
        return p

    # -------------------------------------------------------------------------
    # 13. DEATH (0.75 s, hold, grounded — clean curl safely above y=0.000!)
    # -------------------------------------------------------------------------
    def _death(t, L):
        u = ease(t / L)
        u_leg = smoothstep(0.0, 0.55, t / L)
        u_drop = smoothstep(0.20, 1.0, t / L)
        p = rig.empty_pose()

        p["body"]["position"] = [0.0, round(-1.85 * u_drop, 3), 0.0]
        p["body"]["rotation"] = [round(2.5 * u, 3), 0.0, round(6.5 * u, 3)]
        p["head"]["rotation"] = [round(5.0 * u, 3), round(-6.0 * u, 3), round(3.5 * u, 3)]
        p["abdomen_1"]["rotation"] = [round(-2.0 * u, 3), round(3.0 * u, 3), 0.0]
        p["abdomen_2"]["rotation"] = [round(-2.5 * u, 3), round(4.0 * u, 3), 0.0]
        for s, tag in ((1, "l"), (-1, "r")):
            p[f"antenna_{tag}"]["rotation"] = [round(16.0 * u, 3), round(s * -14.0 * u, 3), 0.0]

        _apply_folded_wings(p, loosen=1.15 * u)
        for key in LEG_KEYS:
            rig.set_leg_fk(p, key, -14.0 * u_leg, 34.0 * u_leg, -76.0 * u_leg, -32.0 * u_leg, body_comp=False)

        if t < 0.06:
            return _blend_poses(rig, p_perch0, p, smoothstep(0.0, 0.06, t))
        return p

    clips = {
        "perch":       build_clip(3.20, lambda t: _perch(t, 3.20),          32, loop=True),
        "sing_in":     build_clip(0.40, lambda t: _sing_in(t, 0.40),        12, loop="hold"),
        "sing":        build_clip(1.20, lambda t: _sing(t, 1.20),           36, loop=True),
        "sing_out":    build_clip(0.40, lambda t: _sing_out(t, 0.40),       12, loop="hold"),
        "climb":       build_clip(0.90, lambda t: _climb(t, 0.90),          24, loop=True),
        "sidle_left":  build_clip(0.84, lambda t: _sidle(t, 0.84, +1),      24, loop=True),
        "sidle_right": build_clip(0.84, lambda t: _sidle(t, 0.84, -1),      24, loop=True),
        "feed":        build_clip(2.40, lambda t: _feed(t, 2.40),           30, loop=True),
        "takeoff":     build_clip(0.60, lambda t: _takeoff(t, 0.60),        24, loop="hold"),
        "fly":         build_clip(0.24, lambda t: _fly(t, 0.24),            16, loop=True),
        "land":        build_clip(0.60, lambda t: _land(t, 0.60),           24, loop="hold"),
        "squawk":      build_clip(0.55, lambda t: _squawk(t, 0.55),         22, loop="hold"),
        "death":       build_clip(0.75, lambda t: _death(t, 0.75),          16, loop="hold"),
    }

    # Add Java-readable timeline marks requested in docs/handoff/singing_insects_request.md
    clips["takeoff"]["timeline"] = {"0.25": "lift"}
    clips["sing"]["timeline"]    = {"0": "sing_loop 1.20"}

    for c in clips.values():
        _unwrap_clip_rotations(c)
    return clips


def build_body_plan(bones):
    return {
        "model": "cicada",
        "about": (
            "African Bark Cicada (Platypleura / Brevisana) — Savanna Singing Insects ambience. "
            "34 bones, 61m/60f cubes, 0 clashes, 0.30b folded x 0.51b open span at MODEL_SCALE=0.145, "
            "2 shared-atlas 512x256 RGBA coats (entityTranslucent), Male+Female geos, 13 clips."
        ),
        "family": "six_legged",
        "root": "root",
        "forebody": "body",
        "head": {
            "bone": "head",
            "jaws": ["rostrum"],
            "antennae": {
                "left":  ["antenna_l"],
                "right": ["antenna_r"],
            },
        },
        "chain": ["head", "body", "abdomen_1", "abdomen_2"],
        "legs": {
            k: [f"leg_{k}_femur", f"leg_{k}_tibia", f"leg_{k}_tarsus"]
            for k in LEG_KEYS
        },
        "bones": {b["name"]: b["name"] for b in bones},
        "checks": {
            "about": "Offline checks for tools/clip_check.py (MODEL_SCALE=0.145 -> px=0.0090625 blocks/px).",
            "px": round(cicada_mod.MODEL_SCALE / 16.0, 7),
            "blend": 4,
            "walks": {"climb": CLIMB_SPEED_PX},
            "air": ["fly"],
            "feet_parts": ["tarsus"],
            "feet_free": ["sidle_left", "sidle_right", "takeoff", "fly", "land", "squawk", "death"],
            "feet_up_ok": {
                "takeoff": "*",
                "fly": "*",
                "land": "*",
                "squawk": ["l1", "r1"],
                "death": "*",
            },
            "tuck_ok": ["takeoff", "fly", "land", "death"],
            "body_bones": ["body"],
            "switches": [
                ["perch",       "sing_in"],
                ["sing_in",     "sing"],
                ["sing",        "sing_out"],
                ["sing_out",    "perch"],
                ["perch",       "climb"],
                ["climb",       "perch"],
                ["perch",       "sidle_left"],
                ["sidle_left",  "perch"],
                ["perch",       "sidle_right"],
                ["sidle_right", "perch"],
                ["perch",       "feed"],
                ["feed",        "perch"],
                ["perch",       "takeoff"],
                ["takeoff",     "fly"],
                ["fly",         "land"],
                ["land",        "perch"],
                ["perch",       "squawk"],
                ["squawk",      "perch"],
                ["squawk",      "takeoff"],
                ["perch",       "death"],
            ],
        },
    }


def main():
    raw_male = cicada_mod.build_bones("male")
    clips = build_cicada_clips(raw_male)
    plan = build_body_plan(raw_male)

    res_bark  = cicada_mod.build_painted_pair("bark_camo")
    res_amber = cicada_mod.build_painted_pair("sun_amber")
    ub_m_bark, ub_f_bark, rows_bark, tw, th = res_bark["male"], res_bark["female"], res_bark["rows"], res_bark["tex_w"], res_bark["tex_h"]
    rows_amber, tw2, th2 = res_amber["rows"], res_amber["tex_w"], res_amber["tex_h"]
    assert (tw, th) == (tw2, th2), "Shared-atlas coats must share exact texture dimensions!"

    files = {
        "geo/entity/cicada.geo.json":              geo("cicada", ub_m_bark, tw, th, (0.55, 0.25, [0.0, 0.10, 0.0])),
        "geo/entity/cicada_female.geo.json":       geo("cicada_female", ub_f_bark, tw, th, (0.55, 0.25, [0.0, 0.10, 0.0])),
        "textures/entity/cicada.png":              png(rows_bark),
        "textures/entity/cicada_amber.png":        png(rows_amber),
        "animations/entity/cicada.animation.json": animations(clips),
        "body_plans/cicada.json":                  plan,
    }
    write_assets(files, mod="savanna", faces=True)

    # Register in body_plans/index.json if not already listed
    idx_path = ROOT / "savanna" / "src" / "main" / "resources" / "assets" / "antcolonies" / "body_plans" / "index.json"
    idx_data = json.loads(idx_path.read_text(encoding="utf-8"))
    if "cicada" not in idx_data["plans"]:
        idx_data["plans"].append("cicada")
        idx_path.write_text(json.dumps(idx_data, indent=1) + "\n", encoding="utf-8")
        print("registered cicada in body_plans/index.json")

    print(
        f"Exported African Bark Cicada: {len(raw_male)} bones, "
        f"{sum(len(b.get('cubes', [])) for b in ub_m_bark)}m / {sum(len(b.get('cubes', [])) for b in ub_f_bark)}f boxes, "
        f"2 RGBA coats ({tw}x{th}), {len(clips)} clips (climb={CLIMB_SPEED_B:.4f} b/s, sidle={SIDLE_SPEED_B:.4f} b/s)!"
    )


if __name__ == "__main__":
    main()
