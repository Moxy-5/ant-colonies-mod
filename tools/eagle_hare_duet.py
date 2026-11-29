"""The martial eagle's swoop on the scrub hare: one duet, two clips (2026-11-28; the user: "the eagle swooping down and
catching the rabbit in its talons ... take your time on it"). The animals are fun first, inspired by the real ones:
a martial eagle hunts from a long, shallow stoop and takes a hare or a small antelope on the ground, flaring at the last
moment with its legs thrown forward, killing with the grip of its feet and then mantling (wings spread and arched over
the prey, tail fanned on the ground) while it looks round. A hare hears or sees it at the last moment and bolts; caught,
it screams and kicks hard with its long hind feet. Every number here is my pick, judged on the strips.

One shared stage (tools/duets.py): A is the eagle (drawn at 0.5, so a sixteenth of a block is two eagle pixels), B the
hare (at 1.0: its pixels are the stage's). The hare starts on the stage's middle facing -z, grazing; the eagle comes in
from behind it, 2.75 blocks back and about 2 up, in its stoop (stoop_dive's own pose: the seam), heading the same way.
The eagle's height over the ground is its clip's root (the stage track has none): the plan's "entry_lift_a" tells the
checker the stoop is flown at that height before the duet (the game must ease the eagle down onto the stage as its
clip's root takes the height over).

  0.00  the hare grazes (graze's own first frame: the seam); the eagle dives at it from behind
  0.42  the hare hears the wings: the head snaps up, the ears swivel back to the sound, the white tail flicks up
  0.58  it springs: the hind feet push, the front paws lift; 0.76 in the air (the run's bound), 1.09 and 1.13 the paws land
  0.70  the eagle flares: the body swings up, the wings open wide and forward to brake, the tail fans, the legs swing
        forward with the toes wide open, the feet reaching for the hare's back
  1.15  the strike: the feet slam onto the shoulders and the rump and close; both skid on (the hare's run, 4 blocks a
        second, dying out in a quarter second)
  1.15  the hare is knocked down and over onto its right side (the way its own death falls), the eagle pulled over with
        it, wings up and beating twice for balance, its feet keeping their grip as the hare turns under them
  1.62  pinned on its side, the hare kicks four times, weaker each time (the upper hind leg hard, the one under it less),
        screaming, the head straining up; the eagle's feet squeeze with each kick and its wings hitch
  1.75  the eagle mantles: wings spread and arched down round the hare, tail fanned and pressed down, head up and
        looking round (a raptor's quick looks), glancing down at the prey
  3.35  the hare goes limp; 3.95 still: the death clip's last frame (its "dead" clip, the hare's exit)
  4.10  the eagle settles into its mantle (its "mantle" clip, the eagle's exit: the last frame is that loop's first)

The eagle's feet are solved onto the hare's posed body every frame (each foot joint put just over a point of the hare's
fur, the hare's own pose taken through both stage frames), so they ride the kicks and the roll. The eagle's body and its
root follow the hare's calm pose (the struggle left out), so the kicks rock the feet, not the whole bird.

python tools/eagle_hare_duet.py [t ...]   prints where the feet and the root are at those moments (a probe)
"""
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import anim_lab as lab  # noqa: E402
import martial_eagle_anims as ea  # noqa: E402
import motion_kit as mk  # noqa: E402
import scrub_hare_models as hm  # noqa: E402
from model_parts import clip, mat_vec, vadd  # noqa: E402
from motion_kit import bird_look, ease, pulse, stage_note  # noqa: E402

LEN = 5.0                      # the duet (s)
STEPS = 100                    # a frame a game tick
EAGLE = 0.5                    # the eagle's drawn size: stage px per eagle px

# --- the hare -----------------------------------------------------------------------------------------------------
T_ALERT = 0.42                 # hears the wings
T_SPRING = 0.58                # springs
T_FLY = 0.76                   # both hind feet off the ground: the run's bound from here
U_FLY = 0.414                  # ... at this moment of the run's stride (the left hind foot leaves at 0.414)
T_HIT = 1.15                   # the strike
T_DOWN = 1.48                  # on its side
KICKS = ((1.62, 1.0), (2.08, 0.85), (2.58, 0.6), (3.08, 0.36))    # (time, strength) of each kick
T_LIMP = 3.35                  # the struggle fading
T_DEAD = 3.95                  # still: the death clip's last frame from here
SKID = 0.25                    # how long the run takes to die out under the eagle (s)
RUN = hm.RUN
SPEED = RUN["speed"]           # the run's speed (px a second)
PUSH = (RUN["hind"][2] + SPEED * RUN["len"] * RUN["hind"][1]) - hm.HIND_TOE   # the lunge over the planted hind feet
U_HIT = (U_FLY + (T_HIT - T_FLY) / RUN["len"]) % 1.0


def _clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else hi if v > hi else v


def _ss(a, b, t):
    return ease(_clamp((t - a) / (b - a)))


def _mix(p, q, w):
    """Two poses joint by joint (each channel eased straight), w of the way from p to q."""
    out = {}
    for b in set(p) | set(q):
        a, c, e = p.get(b, {}), q.get(b, {}), {}
        for ch, rest in (("rotation", (0.0, 0.0, 0.0)), ("position", (0.0, 0.0, 0.0)), ("scale", (1.0, 1.0, 1.0))):
            if ch in a or ch in c:
                u, v = a.get(ch, rest), c.get(ch, rest)
                e[ch] = [x + (y - x) * w for x, y in zip(u, v)]
        out[b] = e
    return out


def _add(p, bone, rot):
    r = p.setdefault(bone, {}).setdefault("rotation", [0.0, 0.0, 0.0])
    p[bone]["rotation"] = [r[i] + rot[i] for i in range(3)]


def hare_travel(t):
    """How far the hare has gone forward (px): still, the push (eased up to the run's speed), the bound, the skid."""
    if t <= T_SPRING:
        return 0.0
    if t <= T_FLY:
        T, u = T_FLY - T_SPRING, t - T_SPRING
        a = (3.0 * PUSH / T - SPEED) / T
        b = (PUSH - a * T * T) / T ** 3
        return a * u * u + b * u ** 3
    if t <= T_HIT:
        return PUSH + SPEED * (t - T_FLY)
    hit = PUSH + SPEED * (T_HIT - T_FLY)
    u = min(t - T_HIT, SKID)
    return hit + SPEED * u - SPEED * u * u / (2.0 * SKID)


def hare_path(t):
    return 0.0, -hare_travel(t), 0.0


def _alert(t):
    """The moment it hears: gathered on all four feet, the head up, the ears swivelled back to the sound, the nose
    still, the white tail flicked up."""
    p = {}
    hm._body(p, dy=-0.15, dz=-1.1, pitch=6.0, flex=1.5, about=hm.z_of(10.0))
    p["neck"] = {"rotation": [-8.0, 0.0, 0.0]}
    p["head"] = {"rotation": [-6.0, 0.0, 0.0]}
    p["jaw"] = {"rotation": [0.0, 0.0, 0.0]}
    hm._ears(p, back=-6.0, left=(-38.0, 4.0), right=(-38.0, 4.0))
    hm._nose(p, 0.0)
    p["tail"] = {"rotation": [16.0, 0.0, 0.0]}
    hm._stand(p, front=-0.5)
    return p


def _hind_planted(p, t):
    """The spring: the hind toes held on their spots as the body lunges over them, the heels rising."""
    e = _ss(T_SPRING, T_FLY, t)
    for leg in ("hind_left", "hind_right"):
        hm._leg(p, leg, 0.0, hm.HIND_TOE + hare_travel(t), heel=RUN["push"] * e)


def _lying(t, struggle):
    """Pinned on its right side, before the roll: death's slack pose with the struggle on it."""
    p = hm._death_base(0.0, 1.0, 0.0)
    alive = 1.0 - _ss(T_LIMP, T_DEAD, t)
    fight = alive * _ss(T_HIT, T_HIT + 0.25, t) * struggle
    kick = sum(pulse(t, tk, 0.07, 0.05, 0.3) * a for tk, a in KICKS) * struggle
    scream = sum(pulse(t, tk - 0.04, 0.06, 0.14, 0.24) * a for tk, a in KICKS) * struggle
    # the kicks: both long hind feet driven straight out behind (the one under it pressed to the ground, less)
    for leg, gain in (("hind_left", 1.0), ("hind_right", 0.45)):
        b1, b2, b3 = hm.LEGS[leg][1]
        _add(p, b1, [62.0 * kick * gain, 0.0, 0.0])
        _add(p, b2, [-18.0 * kick * gain, 0.0, 0.0])
        _add(p, b3, [48.0 * kick * gain, 0.0, 0.0])
    # the front legs paddling, out of step with each other
    for leg, ph in (("front_left", 0.0), ("front_right", math.pi)):
        pad = math.sin(2.0 * math.pi * t / 0.34 + ph) * fight
        b1, b2, _ = hm.LEGS[leg][1]
        _add(p, b1, [-14.0 * pad - 6.0 * fight, 0.0, 0.0])
        _add(p, b2, [10.0 * pad, 0.0, 0.0])
    # the head strained up off the ground, jerking with each kick; the mouth wide in a scream
    _add(p, "neck", [-10.0 * fight - 8.0 * kick, 0.0, 15.0 * fight])
    _add(p, "head", [-6.0 * fight + 6.0 * kick, 4.0 * math.sin(2.0 * math.pi * t / 0.5) * fight, 10.0 * fight])
    _add(p, "jaw", [16.0 * scream, 0.0, 0.0])
    _add(p, "tail", [12.0 * kick, 0.0, 0.0])
    return p


def _roll_at(t, struggle):
    """How far over it is (degrees, - onto its right side): knocked over, a bump as it lands, rocked by its kicks."""
    over = -88.0 * _ss(T_HIT + 0.03, T_DOWN, t)
    bump = 3.0 * pulse(t, T_DOWN - 0.02, 0.06, 0.0, 0.2)
    rock = 5.0 * sum(pulse(t, tk, 0.07, 0.05, 0.3) * a for tk, a in KICKS) * struggle * (1.0 - _ss(T_LIMP, T_DEAD, t))
    return over + bump + rock


def lie_share(t):
    """How far the hare has gone from its run to lying pinned (0 to 1)."""
    return _ss(T_HIT, T_DOWN, t)


def hare_pose(t, struggle=1.0):
    if t < T_ALERT:
        return hm._graze(t)
    if t < T_SPRING:
        p = _mix(hm._graze(t), _alert(t), _ss(T_ALERT, T_ALERT + 0.12, t))
        hm._stand(p, front=-0.5)
        return p
    if t < T_FLY:
        p = _mix(_alert(t), hm._bound(U_FLY, RUN), _ss(T_SPRING, T_FLY, t))
        _hind_planted(p, t)
        return p
    if t < T_HIT:
        return hm._bound((U_FLY + (t - T_FLY) / RUN["len"]) % 1.0, RUN)
    if t >= T_DEAD:
        return hm._death(hm.DEATH_LEN)
    p = _mix(hm._bound(U_HIT, RUN), _lying(t, struggle), lie_share(t))
    hm._roll(p, _roll_at(t, struggle), hm.DEATH_EDGE)
    return p


# --- where the eagle holds it ---------------------------------------------------------------------------------------
# Each foot's hold: a point of the hare's fur (its bone, the point at rest (x, y, s back from the snout), the fur's
# outward way there at rest) when it is struck (on the back, either side of the spine: the right foot on the shoulders,
# the left on the rump) and when it lies on its right side (the left flank, now on top). The eagle's foot joint is put
# SOLE px out from that point, so the sole is on the fur and the curled toes sink into it.
GRIPS = {
    "right": (("chest", (0.3, 8.0, 5.8), (0.0, 1.0, 0.0)), ("chest", (1.75, 7.0, 5.6), (1.0, 0.0, 0.0))),
    "left": (("hips", (1.0, 8.0, 9.0), (0.0, 1.0, 0.0)), ("hips", (1.75, 5.6, 8.7), (1.0, 0.0, 0.0))),
}
SOLE = 1.3
FOOT_TILT = (-6.0, 10.0)       # the feet's tilt (degrees, toes up) on the back as it strikes and on the flank: the
                               # toes wrap down from a foot tipped up, so the talons sink in no deeper than the fur


def _grip(hp, feet, side, which):
    bone, (x, y, s), n = GRIPS[side][which]
    wp, wm = hm._fk(hp, bone)
    piv = hm._by()[bone]["pivot"]
    q = vadd(wp, mat_vec(wm, [x - piv[0], y - piv[1], hm.z_of(s) - piv[2]]))
    nn = mat_vec(wm, list(n))
    return mk.stage_to_world(feet, 0.0, [q[i] + SOLE * nn[i] for i in range(3)], 1.0)


def holds(t, struggle=1.0):
    """Each eagle foot's joint wanted (stage px), from the hare as posed at t."""
    hp, (hx, hz, _) = hare_pose(t, struggle), hare_path(t)
    w = lie_share(t)
    out = {}
    for side in ("left", "right"):
        a, b = _grip(hp, (hx, hz), side, 0), _grip(hp, (hx, hz), side, 1)
        out[side] = [a[i] + (b[i] - a[i]) * w for i in range(3)]
    return out


# --- the eagle ------------------------------------------------------------------------------------------------------
E_START = (0.0, 44.0, 60.0)    # its root at the start: stage x, z, and its height (eagle px)
E_START_V = (0.0, -32.0, -60.0)   # ... and how fast it is going (stage px a second; eagle px a second for the height)
E_HIT_V = (-100.0, -40.0)      # how fast it hits (stage px a second forward: 36 faster than the running hare; its
                               # height's fall, eagle px a second): it closes from behind and comes down onto the back
STRIKE_BACK, STAND_BACK = 4.5, 1.2  # how far the root is behind the middle of the two holds (stage px): striking, standing
STRIKE_HIP, STAND_HIP = 8.0, 9.5   # how high its hips are over the holds (eagle px): legs reaching, legs bent under it


def _root_held(t):
    """Once it holds the hare: its root over the middle of the two holds (the hare's calm pose, the kicks left out)."""
    h = holds(t, 0.0)
    mx = 0.5 * (h["left"][0] + h["right"][0])
    my = 0.5 * (h["left"][1] + h["right"][1])
    mz = 0.5 * (h["left"][2] + h["right"][2])
    g = _ss(T_HIT, T_HIT + 0.55, t)
    back = STRIKE_BACK + (STAND_BACK - STRIKE_BACK) * g
    hip = STRIKE_HIP + (STAND_HIP - STRIKE_HIP) * g - 2.0 * pulse(t, T_HIT, 0.07, 0.0, 0.3)
    return mx, mz + back, my / EAGLE + hip - ea.HIP_Y


def _hermite(p0, v0, p1, v1, T, t):
    u = _clamp(t / T)
    h00, h10, h01, h11 = 2 * u ** 3 - 3 * u ** 2 + 1, u ** 3 - 2 * u ** 2 + u, -2 * u ** 3 + 3 * u ** 2, u ** 3 - u ** 2
    return h00 * p0 + h10 * T * v0 + h01 * p1 + h11 * T * v1


_ROOT = {}


def eagle_root(t):
    """The eagle's root: stage x, z and its height (eagle px). Before the strike a curve from its start, in at its
    stoop's speed, flattening onto the strike; then over the holds."""
    key = round(t, 5)
    if key in _ROOT:
        return _ROOT[key]
    if t >= T_HIT:
        out = _root_held(t)
    else:
        c, d = _root_held(T_HIT), _root_held(T_HIT + 0.01)
        v1 = [(d[0] - c[0]) / 0.01, E_HIT_V[0], E_HIT_V[1]]
        out = tuple(_hermite(E_START[i], E_START_V[i], c[i], v1[i], T_HIT, t) for i in range(3))
    _ROOT[key] = out
    return out


def eagle_path(t):
    x, z, _ = eagle_root(t)
    return x, z, 0.0


# The eagle's moves as numbers, eased from set to set (the stoop's own numbers first, for the seam), built into a pose
# by the eagle maker's own helpers (martial_eagle_anims: the flight body, the spread wings).
BASE = dict(pitch=0.0, roll=0.0, head_pitch=0.0, head_yaw=0.0, tail_pitch=0.0, tail_yaw=0.0, tail_spread=0.0,
            crest=0.0, brow=0.0, pupil=0.0, jaw=0.0, blink=0.0, sh_roll=0.0, sh_yaw=0.0, sh_pitch=0.0, el_roll=0.0,
            el_yaw=0.0, ha_roll=0.0, ha_yaw=0.0, ha_pitch=0.0, tip_roll=0.0, tip_yaw=0.0, alula_pitch=0.0,
            alula_roll=0.0, tuck=0.0, toes=0.0)
STOOP = dict(BASE, pitch=20.0, head_pitch=-6.0, tail_pitch=-2.0, tail_spread=-0.08, crest=-20.0, brow=14.0, pupil=0.55,
             sh_roll=12.0, sh_yaw=-18.0, sh_pitch=-6.0, el_roll=-6.0, el_yaw=-14.0, ha_roll=-6.0, ha_yaw=-10.0,
             ha_pitch=-4.0, tip_roll=-4.0, tip_yaw=-6.0, tuck=1.02, toes=1.0)
# the flare: body swung up, wings wide, forward and tilted up to brake, alula up, tail fanned down, legs thrown forward,
# toes wide open, eyes on the hare
FLARE = dict(BASE, pitch=-42.0, head_pitch=18.0, tail_pitch=22.0, tail_spread=0.9, crest=16.0, brow=16.0, pupil=0.55,
             jaw=6.0, sh_roll=32.0, sh_yaw=14.0, sh_pitch=22.0, el_roll=-4.0, ha_roll=12.0, ha_pitch=16.0,
             tip_roll=14.0, tip_yaw=10.0, alula_pitch=24.0, alula_roll=12.0, tuck=-0.46, toes=-0.35)
# just after: leaning forward onto it, wings up high for balance, the toes clenched
GRIP = dict(BASE, pitch=-22.0, head_pitch=24.0, tail_pitch=4.0, tail_spread=0.85, crest=14.0, brow=18.0, pupil=0.3,
            jaw=4.0, sh_roll=34.0, sh_yaw=4.0, sh_pitch=12.0, el_roll=-2.0, el_yaw=-4.0, ha_roll=20.0, ha_pitch=10.0,
            tip_roll=18.0, tip_yaw=8.0, alula_pitch=14.0, alula_roll=8.0, tuck=-0.46, toes=0.8)
# the mantle: wings spread and arched down round the prey, tail fanned and pressed down, head up, crest raised
MANTLE = dict(BASE, pitch=-4.0, head_pitch=2.0, tail_pitch=-26.0, tail_spread=1.0, crest=18.0, brow=18.0, pupil=0.2,
              sh_roll=2.0, sh_yaw=26.0, sh_pitch=-6.0, el_roll=-22.0, el_yaw=10.0, ha_roll=-38.0, ha_yaw=10.0,
              ha_pitch=-8.0, tip_roll=-24.0, tip_yaw=4.0, tuck=-0.46, toes=0.8)
MANTLE_LEN = 4.0               # the mantle loop (the eagle's exit clip)
# its looks round while mantling: (time, yaw, pitch + down, tilt, crest, brow), a quick look and a hold each
MANTLE_LOOKS = [(0.0, 0.0, 12.0, 0.0, 0.0, 0.0), (0.7, 26.0, 2.0, -6.0, 0.0, 0.0), (1.55, -24.0, 4.0, 6.0, 0.0, 0.0),
                (2.35, 6.0, 26.0, 0.0, 0.0, 0.0), (3.25, -8.0, 8.0, 0.0, 0.0, 0.0), (4.0, 0.0, 12.0, 0.0, 0.0, 0.0)]
DUET_LOOKS = [(1.75, 0.0, 22.0, 0.0, 0.0, 0.0), (2.3, 24.0, 4.0, -6.0, 0.0, 0.0), (2.85, 4.0, 24.0, 0.0, 0.0, 0.0),
              (3.35, -26.0, 2.0, 6.0, 0.0, 0.0), (3.95, 0.0, 28.0, 0.0, 0.0, 0.0)]
T_SETTLE = (4.1, 4.6)          # the duet's mantle eased into the mantle loop over these


def _blend(a, b, w):
    return {k: a[k] + (b[k] - a[k]) * w for k in a}


def _mantle_life(par, tm):
    """The mantle loop's own life at tm of its round: breathing, the looks round, a shrug of the wings."""
    w = 2.0 * math.pi * tm / MANTLE_LEN
    yaw, pitch, tilt, _, _ = bird_look(tm % MANTLE_LEN, MANTLE_LOOKS, snap_s=0.16)
    shrug = pulse(tm % MANTLE_LEN, 1.95, 0.18, 0.1, 0.35)
    q = dict(par)
    q["head_yaw"] += yaw
    q["head_pitch"] += pitch - 12.0
    q["roll"] += 0.6 * math.sin(w)
    q["sh_roll"] += 1.2 * math.sin(w) + 7.0 * shrug
    q["ha_roll"] += 3.0 * shrug
    q["crest"] += 3.0 * math.sin(w * 2.0)
    q["blink"] = ea._blink_pulse(tm % MANTLE_LEN, (0.4, 2.9))
    return q, 0.25 * math.sin(w)


def eagle_numbers(t):
    """The eagle's numbers at t of the duet, and a lift of its root (eagle px)."""
    th = 2.0 * math.pi * t / 1.4                           # the stoop's own shiver, fading in the flare
    trem = math.sin(th * 2.0) * 1.2
    wf, wg, wm = _ss(0.70, 1.04, t), _ss(1.12, 1.32, t), _ss(1.70, 2.30, t)
    par = _blend(_blend(_blend(STOOP, FLARE, wf), GRIP, wg), MANTLE, wm)
    calm = 1.0 - wf
    par["pitch"] += trem * 0.4 * calm
    par["roll"] += math.sin(th) * 2.0 * calm
    par["sh_roll"] += trem * calm
    par["ha_roll"] += trem * 0.6 * calm
    par["tip_roll"] += trem * calm
    # two hard beats for balance as the hare goes over under it
    beat = math.sin(2.0 * math.pi * (t - 1.30) / 0.26) * pulse(t, 1.30, 0.06, 0.34, 0.12)
    par["sh_roll"] += 20.0 * beat
    par["ha_roll"] += 12.0 * beat
    par["tip_roll"] += 10.0 * beat
    par["sh_pitch"] += 6.0 * beat
    lift = 1.2 * beat
    # each kick: the feet squeeze, the wings hitch up, the body rocks, the head jerks down at it
    jolt = sum(pulse(t, tk - 0.02, 0.06, 0.04, 0.3) * a for tk, a in KICKS)
    par["toes"] += 0.2 * jolt
    par["sh_roll"] += 9.0 * jolt
    par["roll"] += 3.0 * jolt
    par["tail_spread"] += 0.08 * jolt
    # the looks round while mantling
    if t > DUET_LOOKS[0][0]:
        yaw, pitch, tilt, _, _ = bird_look(t, DUET_LOOKS, snap_s=0.16)
        k = _ss(1.75, 2.1, t)
        par["head_yaw"] += yaw * k
        par["head_pitch"] += (pitch - 2.0) * k
    par["blink"] = ea._blink_pulse(t, (2.45, 3.7))
    # settled: into the mantle loop (its last moments, so the duet's last frame is the loop's first)
    s = _ss(*T_SETTLE, t)
    if s > 0.0:
        loop, loop_lift = _mantle_life(MANTLE, (t - LEN) % MANTLE_LEN)
        par = _blend(par, loop, s)
        lift += (loop_lift - lift) * s
    return par, lift


def eagle_build(par, root_y):
    """The eagle's pose from its numbers, its root at that height (eagle px)."""
    p = {}
    ea._set_flight_base(p, body_pitch_extra=par["pitch"], body_roll=par["roll"], body_y=root_y,
                        head_yaw=par["head_yaw"], head_pitch=par["head_pitch"], leg_tuck=par["tuck"],
                        toe_clench=par["toes"], tail_pitch=par["tail_pitch"], tail_yaw=par["tail_yaw"],
                        tail_spread=par["tail_spread"])
    ea._set(p, "jaw", rot=[par["jaw"], 0.0, 0.0])
    ea._set_crest(p, raise_delta=par["crest"])
    ea._set_eyes(p, brow_deg=par["brow"], pupil_z=par["pupil"], blink=par["blink"])
    for s, side in ((1, "left"), (-1, "right")):
        ea._apply_spread_wing(p, s, side, sh_roll=par["sh_roll"], sh_yaw=par["sh_yaw"], sh_pitch=par["sh_pitch"],
                              el_roll=par["el_roll"], el_yaw=par["el_yaw"], ha_roll=par["ha_roll"],
                              ha_yaw=par["ha_yaw"], ha_pitch=par["ha_pitch"], tip_roll=par["tip_roll"],
                              tip_yaw=par["tip_yaw"], alula_pitch=par["alula_pitch"], alula_roll=par["alula_roll"])
    return p


# --- the eagle's legs onto the holds (the game's own model and sums: anim_lab.Model, as the checker poses it) --------
_EM = []


def _em():
    if not _EM:
        _EM.append(lab.Model("martial_eagle"))
    return _EM[0]


def _tuples(pose, names):
    out = {}
    for n in names:
        ch = pose.get(n, {})
        out[n] = (tuple(ch.get("rotation", (0.0, 0.0, 0.0))), tuple(ch.get("position", (0.0, 0.0, 0.0))),
                  tuple(ch.get("scale", (1.0, 1.0, 1.0))))
    return out


def _at(pose, bone, point):
    M = _em()
    return M.world(bone, point, _tuples(pose, M.chain(bone)))


def _leg_set(pose, side, hip_x, hip_z, knee):
    pose[f"leg_upper_{side}"] = {"rotation": [hip_x, 0.0, hip_z]}
    pose[f"leg_lower_{side}"] = {"rotation": [knee, 0.0, 0.0]}


def _solve3(J, r):
    """Solves the 3 by 3 J x = r (Gauss, pivoting)."""
    A = [row[:] + [r[i]] for i, row in enumerate(J)]
    for c in range(3):
        piv = max(range(c, 3), key=lambda i: abs(A[i][c]))
        A[c], A[piv] = A[piv], A[c]
        if abs(A[c][c]) < 1e-9:
            return [0.0, 0.0, 0.0]
        for i in range(3):
            if i != c:
                f = A[i][c] / A[c][c]
                A[i] = [A[i][k] - f * A[c][k] for k in range(4)]
    return [A[i][3] / A[i][i] for i in range(3)]


def reach_leg(pose, side, target, root_y, foot_pitch=0.0):
    """Puts the eagle's foot joint (leg_foot's pivot) on target (eagle px, its own frame) with the hip's pitch and roll
    and the knee, the foot then turned so it lies level (+ foot_pitch, toes up). A target out of reach is pulled in
    along the line from the hip. Returns how far the foot joint ended from where it was wanted (px)."""
    M = _em()
    foot = f"leg_foot_{side}"
    fpiv = M.by[foot]["pivot"]
    hip = _at(pose, f"leg_upper_{side}", M.by[f"leg_upper_{side}"]["pivot"])
    d = [target[i] - hip[i] for i in range(3)]
    far = math.sqrt(sum(v * v for v in d))
    lim = (ea.L1 + ea.L2) - 0.4
    want = [hip[i] + d[i] * min(1.0, lim / far) for i in range(3)] if far > 1e-6 else list(target)
    # first guess: the maker's own side-plane solve, no roll
    dh, dk, _ = ea._solve_bird_leg(want[1] - ea.ANKLE_Y, want[2] - ea.ANKLE_Z, hip_y_shift=root_y)
    x = [dh, 0.0, dk]
    for _ in range(14):
        _leg_set(pose, side, *x)
        f = _at(pose, foot, fpiv)
        err = [want[i] - f[i] for i in range(3)]
        if max(abs(e) for e in err) < 1e-3:
            break
        J = [[0.0] * 3 for _ in range(3)]
        for j in range(3):
            y = list(x)
            y[j] += 0.05
            _leg_set(pose, side, *y)
            g = _at(pose, foot, fpiv)
            for i in range(3):
                J[i][j] = (g[i] - f[i]) / 0.05
        step = _solve3(J, err)
        big = max(abs(s) for s in step)
        if big > 12.0:
            step = [s * 12.0 / big for s in step]
        x = [x[i] + step[i] for i in range(3)]
    _leg_set(pose, side, *x)
    # the foot level: its own forward way measured and turned
    pose[foot] = {"rotation": [-(x[0] + x[2]), 0.0, 0.0]}
    for _ in range(3):
        a = _at(pose, foot, fpiv)
        b = _at(pose, foot, [fpiv[0], fpiv[1], fpiv[2] - 1.0])
        pitch = math.degrees(math.atan2(b[1] - a[1], -(b[2] - a[2])))
        pose[foot]["rotation"][0] += pitch - foot_pitch
    f = _at(pose, foot, fpiv)
    return math.dist(f, target)


MISS = {}                      # clip -> the furthest a foot joint fell from its hold (eagle px)


def _to_eagle(t, q):
    x, z, _ = eagle_path(t)
    return mk.world_to_stage((x, z), 0.0, q, EAGLE)


def eagle_pose(t):
    par, lift = eagle_numbers(t)
    _, _, root_y = eagle_root(t)
    root_y += lift
    p = eagle_build(par, root_y)
    w = _ss(1.0, T_HIT, t)
    if w <= 0.0:
        return p
    h = holds(t)
    come = 1.0 - w                                          # the feet coming down onto the back from above, behind
    for side in ("left", "right"):
        q = [h[side][0], h[side][1] + 3.0 * come, h[side][2] + 3.5 * come]
        held = {b: dict(p[b]) for b in (f"leg_upper_{side}", f"leg_lower_{side}", f"leg_foot_{side}")}
        miss = reach_leg(p, side, _to_eagle(t, q), root_y, foot_pitch=FOOT_TILT[0] + (FOOT_TILT[1] - FOOT_TILT[0]) * lie_share(t))
        if t >= T_HIT:
            MISS["duet_snatch"] = max(MISS.get("duet_snatch", 0.0), miss)
        if w < 1.0:
            for b, before in held.items():
                p[b] = {"rotation": [x + (y - x) * w for x, y in zip(before["rotation"], p[b]["rotation"])]}
    return p


def mantle_pose(tm):
    """The mantle loop: standing on the dead hare as the duet leaves it."""
    par, lift = _mantle_life(MANTLE, tm)
    _, _, root_y = eagle_root(LEN)
    root_y += lift
    p = eagle_build(par, root_y)
    h = holds(LEN)
    for side in ("left", "right"):
        miss = reach_leg(p, side, _to_eagle(LEN, h[side]), root_y, foot_pitch=FOOT_TILT[1])
        MISS["mantle"] = max(MISS.get("mantle", 0.0), miss)
    return p


# --- after the kill (2026-11-29, the game's own changes, docs/plans/martial-eagle-game.md): the mantle's spread wings
# cannot blend into the folded-wing clips (each spread wing would shrink to its shoulder over the blend; clip_check
# flagged mantle -> idle, eat_tear and takeoff), so the eagle feeds on the kill and leaves it from its mantle, as real
# eagles feed mantled over their prey. Both start on the mantle loop's first frame, the feed ends on it too.
FEED_LEN = 2.4                 # one tear at the kill (plays once, then again)


def _on_holds(par, root_y, clip_name):
    """A mantle pose from its numbers, its feet solved onto the dead hare as the mantle's."""
    p = eagle_build(par, root_y)
    h = holds(LEN)
    for side in ("left", "right"):
        miss = reach_leg(p, side, _to_eagle(LEN, h[side]), root_y, foot_pitch=FOOT_TILT[1])
        MISS[clip_name] = max(MISS.get(clip_name, 0.0), miss)
    return p


def feed_pose(t):
    """Feeding under its mantle: it leans down over the hare, the beak plunges to its flank, clamps, rips up with a
    twist of the head, swallows and looks up; the wings stay spread and arched round the kill, hitching at the rip."""
    par, lift = _mantle_life(MANTLE, 0.0)
    u = _clamp(t / FEED_LEN)
    if u < 0.32:                                       # the plunge
        f = ease(u / 0.32)
        lean, dip, jaw, pull = 34.0 * f, 58.0 * f, 16.0 * math.sin(math.pi * f), 0.0
    elif u < 0.48:                                     # the clamp: a little worry at the meat
        f = (u - 0.32) / 0.16
        lean, dip, jaw, pull = 34.0 + 3.0 * math.sin(math.pi * f), 58.0 + 5.0 * math.sin(math.pi * f), 3.0 * (1.0 - f), 0.0
    elif u < 0.72:                                     # the rip upward
        f = ease((u - 0.48) / 0.24)
        lean, dip, jaw, pull = 34.0 + (6.0 - 34.0) * f, 58.0 + (-12.0 - 58.0) * f, 3.0, math.sin(math.pi * f)
    else:                                              # the swallow, head up and a look round
        f = ease((u - 0.72) / 0.28)
        lean, dip, jaw, pull = 6.0 * (1.0 - f), -12.0 * (1.0 - f), 9.0 * math.sin(math.pi * f), 0.0
    par["pitch"] += lean
    par["head_pitch"] += dip
    par["head_yaw"] += 10.0 * pull
    par["jaw"] += jaw
    par["crest"] += 8.0 * pull
    # leaning down tips the arched wings toward the ground: they lift and flatten their arch as it leans (wingtips kept
    # out of the ground), and hitch at the rip
    k = lean / 34.0
    par["sh_roll"] += 16.0 * k + 6.0 * pull
    par["el_roll"] += 10.0 * k
    par["ha_roll"] += 22.0 * k + 4.0 * pull
    par["tip_roll"] += 12.0 * k
    par["tail_spread"] += 0.05 * pull
    par["blink"] = ea._blink_pulse(t, (0.5, 1.9))
    _, _, root_y = eagle_root(LEN)
    return _on_holds(par, root_y + lift - 0.6 * (lean / 34.0), "mantle_feed")


def _launch(p, u):
    """The ordinary takeoff's launch from its spring (u >= 0.26 of it: the power beats ending flush on fly_flap's first
    frame, martial_eagle_anims.make_takeoff), its wings spread all through."""
    f_air = ea._smoothstep(0.26, 0.44, u)
    f_end = ea._smoothstep(0.42, 1.0, u)
    wc = mk.wing_cycle((u - 0.30) / 0.70, flap_amp=42.0 - 6.0 * f_end, up_fold=28.0, wrist_lead=0.14,
                       feather_twist=20.0, asymmetry=0.44, body_heave=2.8, tip_flex=16.0)
    tuck = ea._smoothstep(0.32, 0.88, u)
    ea._set_flight_base(p, body_pitch_extra=ea._lerp(-24.0, wc["body_pitch"] * 0.65, f_air),
                        body_y=ea._lerp(-1.2, wc["body_y"], f_air), leg_tuck=tuck, toe_clench=tuck,
                        tail_pitch=-wc["body_pitch"] * 0.55 - 2.0,
                        tail_spread=ea._lerp(0.60, 0.35 + wc["power"] * 0.20, f_end))
    ea._set(p, "jaw", rot=[0.0, 0.0, 0.0])
    ea._set_crest(p, raise_delta=-10.0)
    ea._set_eyes(p, brow_deg=8.0)
    for s, side in ((1, "left"), (-1, "right")):
        ea._apply_spread_wing(p, s, side, sh_roll=wc["shoulder_roll"], sh_yaw=wc["shoulder_yaw"],
                              sh_pitch=wc["shoulder_pitch"], el_roll=wc["elbow_roll"], el_yaw=-wc["elbow_fold"] * 0.85,
                              ha_roll=wc["wrist_flex"], ha_yaw=wc["elbow_fold"] * 0.30, ha_pitch=wc["wrist_twist"],
                              tip_roll=wc["wrist_flex"] * 0.55 + wc["power"] * 8.0, tip_yaw=wc["primary_splay"] * 6.0,
                              alula_pitch=wc["power"] * 14.0, alula_roll=wc["power"] * 8.0)
    return p


TAKEOFF_LEN = 1.2              # leaving the kill (the takeoff's length: its launch is the takeoff's own)
T_CROUCH = 0.30                # crouched on the kill, wings raised for the first beat, by this share of it


def lift_off_pose(t):
    """Leaving the kill: it crouches on it, the wings lifting for the first beat, springs off it (the feet let go and
    swing back) and beats away, ending on fly_flap's first frame as the ordinary takeoff does."""
    u = _clamp(t / TAKEOFF_LEN)
    c = ease(_clamp(u / T_CROUCH))
    par, lift = _mantle_life(MANTLE, 0.0)
    par["pitch"] += 14.0 * c
    par["head_pitch"] -= 10.0 * c
    par["sh_roll"] += 26.0 * c
    par["ha_roll"] += 20.0 * c
    par["crest"] -= 20.0 * c
    _, _, root_y = eagle_root(LEN)
    crouch = _on_holds(par, root_y + lift - 1.8 * c, "mantle_takeoff")
    w = ea._smoothstep(T_CROUCH, 0.52, u)
    if w <= 0.0:
        return crouch
    return _mix(crouch, _launch({}, max(u, 0.26)), w)


def eagle_feed_clip():
    return clip(FEED_LEN, feed_pose, 48, loop=False)


def eagle_lift_off_clip():
    return clip(TAKEOFF_LEN, lift_off_pose, 36, loop=False)


ARENA = 60.0                   # px: the furthest any part goes from the stage's middle (the eagle's start, 2.75 blocks
                               # behind the hare, its wings half spread), so the ring the game wants clear: 3.6 blocks


def plan_duets():
    """The eagle's body plan's "duets" (tools/duets.py bakes its game table from it)."""
    return {
        "about": "The martial eagle's swoop on a scrub hare (2026-11-28; tools/eagle_hare_duet.py makes both clips, "
                 "tools/duets.py bakes duets/martial_eagle.json, clip_check.py --duet checks them). Fun first, inspired "
                 "by the real hunt: a long shallow stoop, a flare with the legs thrown forward, the kill on the ground "
                 "and the mantle over it.",
        "eagle_snatch": {
            "about": "The eagle stoops from 2.75 blocks behind and 2 up; the grazing hare hears it, bolts one bound and "
                     "is struck on its back as its front paws land, knocked onto its right side, kicks and screams in "
                     "the eagle's feet and goes still; the eagle mantles over it. Dry flat ground; the eagle flies in "
                     "at its stoop's height (entry_lift_a, eagle px), the game easing it down onto the stage.",
            "partner": "scrub_hare",
            "clip_a": "duet_snatch",
            "clip_b": "duet_snatched",
            "size_a": EAGLE,
            "size_b": 1.0,
            "arena_radius": ARENA,
            "water_ok": False,
            "entry_clip_a": "stoop_dive",
            "entry_lift_a": E_START[2],
            "exit_clip_a": "mantle",
            "entry_clip_b": "graze",
            "exit_clip_b": "dead",
            "soft_bones": ["leg_foot_left", "leg_foot_right"],
            "beats": [
                {"t": T_ALERT, "name": "hare_hears", "kind": "event"},
                {"t": T_SPRING, "name": "hare_bolts", "kind": "event"},
                {"t": T_HIT, "name": "strike_shoulders", "kind": "contact", "bone_a": "leg_foot_right",
                 "bone_b": "chest", "max_gap": 0.5},
                {"t": T_HIT, "name": "strike_rump", "kind": "contact", "bone_a": "leg_foot_left", "bone_b": "hips",
                 "max_gap": 0.5},
                {"t": KICKS[0][0], "name": "pinned_kick", "kind": "contact", "bone_a": "leg_foot_left",
                 "bone_b": "hips", "max_gap": 0.5},
                {"t": KICKS[2][0], "name": "pinned_kick_3", "kind": "contact", "bone_a": "leg_foot_right",
                 "bone_b": "chest", "max_gap": 0.5},
                {"t": T_DEAD, "name": "hare_dead", "kind": "event"},
                {"t": LEN, "name": "mantled", "kind": "contact", "bone_a": "leg_foot_left", "bone_b": "hips",
                 "max_gap": 0.5},
            ],
        },
    }


# --- the clips ------------------------------------------------------------------------------------------------------
def hare_clip():
    out = hm._unwrap(clip(LEN, hare_pose, STEPS, loop=False))
    out["timeline"] = {"0.0": stage_note(LEN, hare_path)}
    return out


def hare_dead_clip():
    """Dead (the hare's exit from the catch, and the body left lying): death's last frame, held."""
    return clip(1.0, lambda t: hm._death(hm.DEATH_LEN), 2, loop="hold")


def eagle_clip():
    out = clip(LEN, eagle_pose, STEPS, loop=False)
    out["timeline"] = {"0.0": stage_note(LEN, eagle_path)}
    return out


def eagle_mantle_clip():
    return clip(MANTLE_LEN, mantle_pose, 80, loop=True)


if __name__ == "__main__":
    for arg in sys.argv[1:] or ["0", "0.5", "1.0", "1.15", "1.5", "2.0", "3.0", "5.0"]:
        t = float(arg)
        x, z, y = eagle_root(t)
        h = holds(t)
        p = eagle_pose(t)
        feet = {s: [round(v, 2) for v in mk.stage_to_world((x, z), 0.0, _at(p, f"leg_foot_{s}", _em().by[f"leg_foot_{s}"]["pivot"]), EAGLE)]
                for s in ("left", "right")}
        print(f"t {t:4.2f} hare z {hare_path(t)[1]:6.2f} | eagle root x {x:6.2f} z {z:6.2f} y {y:6.2f} | holds "
              f"L {[round(v, 2) for v in h['left']]} R {[round(v, 2) for v in h['right']]} | feet {feet}")
    print("misses", MISS)
