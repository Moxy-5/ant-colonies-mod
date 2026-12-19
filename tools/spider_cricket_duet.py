"""The king baboon spider takes an armored ground cricket: one duet, two clips (2026-12-03; the user: "make a hunting and
catching duet animation for the tarantula and the new insects ... as good as possible"; "the tarantula prepares readying
its fangs going up than it jumps onto the insect sinking its fangs and pumping venom"). docs/plans/spider-hunt.md, part B.

The first try of the animation steps (reference, key poses, timing, offline checks, joins, game films, beside the
reference). The real strike (watched 2026-12-03, muted, frame by frame):
  - "King baboon feeding video" (YouTube TS42N5aGjeI, real speed): the strike under a quarter of a second (4 game ticks),
    the whole spider swinging about 25 degrees toward the cricket as it strikes; then seconds of stillness over the prey,
    front legs drawn in round it, the prey under its head.
  - "You've NEVER Seen A FEEDING Video Like This! Tarantulas in SLO-MO!" (YouTube eMnMgC9PW44, 240 frames a second played
    at an eighth, so a video second is 2.5 game ticks), 101.3 to 102.6 s: the front swings toward the cricket and the
    front legs and palps arch up and over it and close down round it like a cage, the head dropping onto it: about 1.5
    game ticks from still to closed. The body barely lifts; it does not jump (the cricket was within its legs' reach).
The game takes the cage of legs, the swing toward the prey and the stillness; it stretches the wind-up so a player sees
it coming (the user's "readying its fangs going up") and adds a short pounce (the spider stalks in the game rather than
waiting, docs/plans/spider-hunt.md), both fun first.

One shared stage (tools/duets.py; stage px, a sixteenth of a block): A the spider (drawn at 0.35: a spider pixel is 0.35
stage px), B the cricket (0.160). The cricket grazes on the stage's middle facing -z (its graze_chomp: the seam); the
spider stands off its left side (stage +x), facing it, turned 15 degrees off square.

  0.00  lock on: the palps tap the ground twice, the front legs lift a hair, the body sinks a little
  0.30  ready: the front rises and the body rocks back over its loaded back legs, the front legs lift and reach forward
        over the prey, the palps rise, the jaws lift and the fangs unfold; 0.62 dead still
  0.55  the cricket stops chewing: its head comes up and its antennae swing toward the spider (it felt something)
  0.80  the pounce (4 ticks): the back legs push, the spider flies half a body length, swinging square to the cricket,
        front legs spread over it; it lands with its front legs and palps closing round the cricket like a cage
  1.00  the bite: the fangs stab down into the cricket's near side, behind its head; the cricket is shoved over a little,
        kicks hard with its long hind legs, snaps its jaws, its antennae thrash
  1.25  the first squeeze of the jaws: the cricket squirts its yellow blood from its sides (beat "squirt"); then the jaws
        squeeze again at 1.75, 2.25 and 2.75, the abdomen pulsing with each, the kicks slower and weaker
  2.90  the cricket goes limp (to 3.6); the spider holds still, its palps turning the prey
  3.80  the lift: the spider raises its front with the cricket hanging in its fangs, legs dangling (to 4.2), held to 4.4

The spider's fang tips are solved onto the cricket's posed body every frame (its body shifted so the tips' middle sits on
the bite point), its front legs' feet onto points of the cricket's far side; in the lift the cricket hangs from the tips.
Every number here is my pick.

python tools/spider_cricket_duet.py probe [t ...]   where the tips, the bite point and the feet are at those moments
python tools/spider_cricket_duet.py page            the key poses page, references/spider_catch_viewer.html
python tools/spider_cricket_duet.py game            the catch (three size bakes) and the carry into the game's clip
                                                    files, the three duets into the spider's body plan; then
                                                    python tools/duets.py write king_baboon_spider
"""
import json
import math
import os
import subprocess
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import anim_lab as lab  # noqa: E402
import armored_ground_cricket_models as cm  # noqa: E402
import king_baboon_spider_anims as sa  # noqa: E402
import prey_batch1_anims as pa  # noqa: E402
from model_parts import clip, dump_json  # noqa: E402
from motion_kit import ease, pulse, stage_note, stage_to_world, world_to_stage  # noqa: E402

# the size pair it is baked for: the spider's drawn size against the cricket's, as a share of the approved look's (the
# game plays the bake nearest a pair's sizes; tools/duets.py matches each within 12 %); set by the "game" command
PROPORTION = float(os.environ.get("SPIDER_DUET_PROPORTION", "1.0"))
SPIDER = 0.35 * PROPORTION     # stage px a spider px (its drawn size)
# which cricket (2026-12-18, the user: "make the spider catch the field cricket"): the same catch on the field cricket's
# own body (SPIDER_DUET_PREY=field_cricket, set by the "game field_cricket" command): its own bite point and cage, its
# struggle on its own bones, no yellow blood (only the armored one bleeds), hanging as Neon's in_fangs clip has it; the
# lift ends on the armored catch's carry pose (the carry clips are made once, from that catch)
PREY = os.environ.get("SPIDER_DUET_PREY", "armored_ground_cricket")
FIELD = PREY == "field_cricket"
CRICKET = 0.132 if FIELD else 0.160    # stage px a cricket px
LEN = 4.4                      # the duet (s)
STEPS = 88                     # a frame a game tick

# --- the beats (s) --------------------------------------------------------------------------------------------------
TAPS = (0.05, 0.17)            # the palps tap the ground
READY = (0.30, 0.62)           # the wind-up rises, then held dead still to the jump
ALERT = (0.55, 0.75)           # the cricket stops chewing, head up, antennae toward the spider
T_JUMP = 0.80                  # the back legs push
T_BITE = 1.00                  # landed, the fangs in
SQUEEZES = (1.25, 1.75, 2.25, 2.75)
T_SQUIRT = SQUEEZES[0]
KICKS = ((0.97, 1.0), (1.30, 0.9), (1.62, 0.75), (2.00, 0.55), (2.45, 0.35), (2.90, 0.18))
LIMP = (2.90, 3.60)
LIFT = (3.80, 4.20)

JUMP = 12.0                    # how far it flies (spider px: half its body length)
YAW_START, YAW_HOLD = -75.0, -90.0     # the spider's heading on the stage (+ left; -90 faces stage -x)
ARC = 2.0                      # its body's rise in the air (spider px)
BITE_C = (3.3, 5.6, -6.0) if FIELD else (5.6, 8.8, -3.4)   # the bite point on the cricket (cricket px): its near side, half way up its thorax
CAGE = {"l1": (-7.0, 0.0, -17.0), "r1": (-7.0, 0.0, 17.0)} if FIELD else {"l1": (-8.0, 0.0, -18.0), "r1": (-8.0, 0.0, 20.0)}   # the front legs' feet on the ground round the cricket's
                               # head and tail ends, on its far side (cricket px): a cage of legs (the slow-motion video)
SPREAD = {"l2": (1.2, 0.0, -0.6), "r2": (-1.2, 0.0, -0.6), "l3": (1.4, 0.0, 0.0), "r3": (-1.4, 0.0, 0.0),
          "l4": (1.0, 0.0, 0.8), "r4": (-1.0, 0.0, 0.8)}   # where legs II to IV land against their rest spots
LIFTS = {"2": (0.83, 0.97), "3": (0.84, 0.99), "4": (0.86, 1.02)}  # each pair's foot off and down again in the pounce


def _clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else hi if v > hi else v


def _ss(a, b, t):
    return ease(_clamp((t - a) / (b - a)))


def _lerp(a, b, w):
    return [x + (y - x) * w for x, y in zip(a, b)]


def _mix(p, q, w):
    """Pose p eased toward pose q by w (channel by channel; a channel one lacks counts as zero)."""
    if w <= 0.0:
        return p
    out = {}
    for bone in set(p) | set(q):
        a, b = p.get(bone, {}), q.get(bone, {})
        out[bone] = {}
        for ch in set(a) | set(b):
            z = [1.0, 1.0, 1.0] if ch == "scale" else [0.0, 0.0, 0.0]
            out[bone][ch] = _lerp(a.get(ch, z), b.get(ch, z), w)
    return out


def _from_lab(pose):
    return {b: {"rotation": list(r), "position": list(p)} for b, (r, p, _s) in pose.items()}


def _tuples(pose):
    return {b: (tuple(ch.get("rotation", (0, 0, 0))), tuple(ch.get("position", (0, 0, 0))),
                tuple(ch.get("scale", (1, 1, 1)))) for b, ch in pose.items()}


_M = {}


def _model(name):
    if name not in _M:
        _M[name] = lab.Model(name)
    return _M[name]


def _at(name, pose, bone, point):
    return _model(name).world(bone, point, _tuples(pose))


def _fang_tips():
    """Each fang's tip in its rest pose (spider px): the corner of its boxes furthest from its hinge."""
    S = _model("king_baboon_spider")
    tips = {}
    for side in ("left", "right"):
        bone = f"fang_{side}"
        piv = S.by[bone]["pivot"]
        tips[bone] = max((p for bn, cs, _ in S.cubes if bn == bone for p in cs),
                         key=lambda p: sum((a - b) ** 2 for a, b in zip(p, piv)))
    return tips


TIPS = _fang_tips()


# --- the cricket ----------------------------------------------------------------------------------------------------
_CLIPS = lab.load_clips(PREY)
if FIELD:
    import field_cricket_models as fm  # noqa: E402
    CR = pa.SixLegRig(fm.build_bones("male"))
    GRAZE, DEATH, FANGS = _CLIPS["idle"], _CLIPS["death"], _CLIPS["in_fangs"]   # (its seam is its idle: it sits or sings)
else:
    cm.WORKSHOP_LOOK = "rich"
    CR = pa.SixLegRig(cm.build_bones())
    GRAZE, DEATH = _CLIPS["graze_chomp"], _CLIPS["death"]
# its bones' names, and how far it may be pressed down and rolled before its jaw meets the ground
JAWS = ("mandible_l", "mandible_r") if FIELD else ("mandible_left", "mandible_right")
ABDOMEN = "abdomen_1" if FIELD else "abdomen"
PRESS, PRESS_SHOVE, PRESS_SQ, ROLL = (0.45, 0.55, 0.2, 9.0) if FIELD else (0.85, 0.9, 0.35, 12.0)


def _squeeze(t):
    return sum(pulse(t, s - 0.05, 0.08, 0.06, 0.16) for s in SQUEEZES)


def _kick(t):
    return sum(s * pulse(t, k, 0.05, 0.03, 0.18) for k, s in KICKS)


def _thrash(t):
    """How hard the cricket fights: from the bite, dying away as the venom works, nothing once limp."""
    if t < T_BITE - 0.02:
        return 0.0
    return math.exp(-(t - T_BITE) / 1.1) * (1.0 - _ss(*LIMP, t))


def _alert(p, w):
    """The cricket's grazing pose with its head up and its antennae swung toward the spider (its left), by w."""
    if w <= 0.0:
        return p
    q = {b: {c: list(v) for c, v in ch.items()} for b, ch in p.items()}
    for bone, rot in (("head", (-12.0, 10.0, 0.0)), ("antenna_l1", (-24.0, 26.0, 0.0)), ("antenna_l2", (-8.0, 10.0, 0.0)),
                      ("antenna_r1", (-22.0, 30.0, 0.0)), ("antenna_r2", (-6.0, 8.0, 0.0)),
                      (JAWS[0], (0.0, 0.0, -4.0)), (JAWS[1], (0.0, 0.0, 4.0))):
        q.setdefault(bone, {})["rotation"] = rot
    q["body"]["position"] = [0.0, -0.15, -0.45]       # (sinking 0.55 put a hind foot 1 px into the ground)
    q["body"]["rotation"] = [4.0, 0.0, 0.0]
    return _mix(p, q, w)


KICK_LEG = (-10.0, 16.0, 44.0, 30.0) if FIELD else (-12.0, 34.0, 62.0, 40.0)   # a hind leg thrown up and back in a kick


def _struggle(t):
    """The cricket in the spider's grip: shoved down and over away from it, kicking, snapping, thrashing; limp later."""
    thr, kick, sq, limp = _thrash(t), _kick(t), _squeeze(t), _ss(*LIMP, t)
    shove = _ss(T_BITE - 0.02, T_BITE + 0.06, t)
    jolt = pulse(t, T_SQUIRT - 0.02, 0.04, 0.04, 0.2)
    p = CR.empty_pose()
    # (no sink as it goes limp: pressed down 1.75 px and rolled 12 degrees by the bite, any more put its jaw in the
    # ground; its loose legs and antennae show it limp)
    p["body"]["position"] = [0.0, -PRESS - PRESS_SHOVE * shove - PRESS_SQ * sq, -0.2]
    p["body"]["rotation"] = [3.0 + 3.0 * jolt, 2.0 * thr * math.sin(9.0 * t), -ROLL * shove - 3.0 * thr * math.sin(13.0 * t)]
    p["head"]["rotation"] = [-4.0 + 9.0 * thr * math.sin(25.0 * t) + 8.0 * limp, 12.0 * thr * math.sin(19.0 * t), 0.0]
    p[ABDOMEN]["rotation"] = [-4.0 + 9.0 * thr * math.sin(17.0 * t) + 4.0 * kick, 7.0 * thr * math.sin(9.0 * t), 0.0]
    snap = 8.0 + 16.0 * thr * abs(math.sin(31.0 * t))
    p[JAWS[0]]["rotation"] = [0.0, 0.0, snap * (1.0 - limp)]
    p[JAWS[1]]["rotation"] = [0.0, 0.0, -snap * (1.0 - limp)]
    for side, sgn, ph in (("l", 1.0, 0.0), ("r", -1.0, 1.7)):
        p[f"antenna_{side}1"]["rotation"] = [-6.0 + 26.0 * thr * math.sin(13.0 * t + ph) + 20.0 * limp,
                                             sgn * (14.0 + 22.0 * thr * math.sin(11.0 * t + ph)), 0.0]
        p[f"antenna_{side}2"]["rotation"] = [12.0 * thr * math.sin(15.0 * t + ph) + 14.0 * limp, sgn * 6.0, 0.0]
    # the feet scrabble (the front and middle ones slip as it fights), the hind legs kick up and back
    offs = {k: (0.9 * thr * math.sin(23.0 * t + i), 0.0, 1.1 * thr * math.sin(29.0 * t + 2.0 * i))
            for i, k in enumerate(pa.LEG_KEYS)}
    CR.pin_all_legs(p, offsets=offs)
    if kick > 0.0:
        k = CR.empty_pose()
        for key in ("l3", "r3"):
            CR.set_leg_fk(k, key, *KICK_LEG, body_comp=True)
        for key in ("l3", "r3"):
            for b in CR.legs[key]["names"]:
                p[b]["rotation"] = _lerp(p[b]["rotation"], k[b]["rotation"], _clamp(kick))
    if limp > 0.0:
        dead = _from_lab(DEATH.pose(DEATH.length))
        legs = {b: dead[b] for key in pa.LEG_KEYS for b in CR.legs[key]["names"] if b in dead}
        p = _mix(p, {**p, **legs}, 0.55 * limp)
    return p


DANGLE_CURL = 0.8           # the legs curled in as its own death clip curls them (the hanging pose under it)


def _dangle(p, w):
    """Hanging from the fangs: the legs hang down loose, the antennae droop."""
    if w <= 0.0:
        return p
    if FIELD:
        return _mix(p, _from_lab(FANGS.pose(0.0)), w)      # (Neon's own carried pose: the game plays that clip in the jaws)
    q = CR.empty_pose()
    q.update({b: {c: list(v) for c, v in ch.items()} for b, ch in p.items()})
    for key in pa.LEG_KEYS:
        CR.set_leg_fk(q, key, 0.0, -14.0, -34.0, -20.0, body_comp=True)
    if DANGLE_CURL:
        dead = _from_lab(DEATH.pose(DEATH.length))
        hang = {b: dict(q[b]) for key in pa.LEG_KEYS for b in CR.legs[key]["names"]}
        curl = {b: dead[b] for b in hang if b in dead}
        q.update(_mix(hang, {**hang, **curl}, DANGLE_CURL))
    for side in ("l", "r"):
        q[f"antenna_{side}1"]["rotation"] = [30.0, (1 if side == "l" else -1) * 10.0, 0.0]
        q[f"antenna_{side}2"]["rotation"] = [24.0, 0.0, 0.0]
    q["head"]["rotation"] = [14.0, 0.0, 0.0]
    return _mix(p, q, w)


def cricket_own(t):
    """The cricket's pose before the spider's lift is laid on (its root still on the ground)."""
    g = _from_lab(GRAZE.pose(t % GRAZE.length))
    if t < T_BITE - 0.02:
        return _alert(g, _ss(*ALERT, t))
    return _mix(_alert(g, 1.0), _struggle(t), _ss(T_BITE - 0.02, T_BITE + 0.04, t))


# --- the spider -----------------------------------------------------------------------------------------------------
def _jump(t):
    return _ss(T_JUMP, T_BITE, t)


def spider_root(t):
    """(x, z, yaw) of the spider on the stage."""
    u = _jump(t)
    yaw = YAW_START + (YAW_HOLD - YAW_START) * u
    hx, hz = HOLD
    sx, sz = START
    return (sx + (hx - sx) * u, sz + (hz - sz) * u, yaw)


def _wind(t):
    return _ss(*READY, t) * (1.0 - _ss(T_JUMP, T_JUMP + 0.08, t))


def _front_legs_fk(p, t):
    """Legs I lifted: reaching forward over the prey in the wind-up, thrown wide in the air."""
    air = _ss(T_JUMP, T_JUMP + 0.08, t)
    for key in ("l1", "r1"):
        ready = (10.0, 30.0, 36.0, 26.0)
        wide = (24.0, 20.0, 8.0, 12.0)
        psi, a1, a2, a3 = _lerp(ready, wide, air)
        sa._set_leg_fk_radial(p, key, psi, a1, a2, a3, body_comp=False)


PALP_DOWN = 10.0 if FIELD else 28.0    # how far the palps come down round the prey (the field cricket lies lower: 28 put a palp in the ground)


def _spider_upper(t):
    """The spider's body, jaws, fangs and palps (no legs yet), before its body is moved onto the bite."""
    w, sq, u = _wind(t), _squeeze(t), _jump(t)
    hold = _ss(T_BITE - 0.06, T_BITE, t)
    lift = _ss(*LIFT, t)
    tap = pulse(t, TAPS[0], 0.04, 0.02, 0.06) + pulse(t, TAPS[1], 0.04, 0.02, 0.06)
    air = math.sin(math.pi * u) if 0.0 < u < 1.0 else 0.0
    p = sa._pose_idle(0.0) if t <= 0.0 else sa._empty_pose()
    if t > 0.0:
        sink = pulse(t, 0.0, 0.15, 0.1, 0.2)
        p["body"]["position"] = [0.0, -0.35 * sink + 1.0 * w + ARC * air + 3.0 * lift, 1.4 * w * (1.0 - u) + 1.0 * lift]
        p["body"]["rotation"] = [-20.0 * w - 8.0 * air - 14.0 * hold - 10.0 * lift + 2.0 * sq, 0.0, 0.0]
        p["abdomen"]["rotation"] = [8.0 * w + 6.0 * air + 4.0 * hold + 5.0 * sq + 6.0 * lift, 0.0, 0.0]
        p["spinneret_left"]["rotation"] = [4.0 * sq, 4.0, 0.0]
        p["spinneret_right"]["rotation"] = [4.0 * sq, -4.0, 0.0]
        out = max(w, _ss(T_JUMP, T_JUMP + 0.05, t))
        p["chelicera_left"]["rotation"] = [-22.0 * out + 12.0 * hold + 7.0 * sq, -10.0 * out + 6.0 * hold, 0.0]
        p["chelicera_right"]["rotation"] = [-22.0 * out + 12.0 * hold + 7.0 * sq, 10.0 * out - 6.0 * hold, 0.0]
        p["fang_left"]["rotation"] = [-62.0 * out + 22.0 * hold + 8.0 * sq, -5.0 * out, -6.0 * out + 2.0 * hold]
        p["fang_right"]["rotation"] = [-62.0 * out + 22.0 * hold + 8.0 * sq, 5.0 * out, 6.0 * out - 2.0 * hold]
        turn = math.sin(9.0 * t) * (_ss(LIMP[0], LIMP[0] + 0.3, t) - _ss(LIFT[0] - 0.2, LIFT[0], t))
        for side, ph in (("l", 0.0), ("r", 1.3)):
            yaw = -8.0 * w + 4.0 * air + 8.0 * hold + 3.0 * turn
            rise = 6.0 * tap + 38.0 * w + 20.0 * air - PALP_DOWN * hold + 6.0 * turn * math.sin(ph)
            bend = -10.0 * tap - 22.0 * w - 14.0 * air - 12.0 * hold
            sa._set_palp_fk(p, side, yaw, rise, bend)
    return p


def _tips_mid(p):
    tips = [_at("king_baboon_spider", p, b, TIPS[b]) for b in TIPS]
    return [(a + b) / 2.0 for a, b in zip(*tips)]


def _target(t):
    """The bite point in the spider's own frame at time t (the cricket's own pose, on the ground)."""
    root = spider_root(t)
    return world_to_stage((root[0], root[1]), root[2], _bite_stage(cricket_own(t)), SPIDER)


_FIX = {}


def _fix(t):
    """How far the body must move (spider px: up, back) for its fang tips' middle to sit on the bite point; from the
    lift on, the lift's first one (the spider then lifts the cricket rather than following it)."""
    t = min(t, LIFT[0])
    key = round(t, 5)
    if key not in _FIX:
        mid, target = _tips_mid(_spider_upper(t)), _target(t)
        _FIX[key] = [0.0, target[1] - mid[1], target[2] - mid[2]]
    return _FIX[key]


def _onto(p, t):
    """The spider's body moved (up and forward or back) so its fang tips' middle sits on the bite point."""
    d = _fix(t)
    w = _clamp((t - (T_BITE - 0.08)) / 0.08) ** 2
    pos = p["body"]["position"]
    p["body"]["position"] = [pos[0], pos[1] + d[1] * w, pos[2] + d[2] * w]
    return p


def _legs(p, t):
    """Legs II to IV planted (pushing off, flying, landing), legs I on the ground, lifted, then round the prey."""
    root = spider_root(t)
    for key in sa.LEG_KEYS:
        if key[1] == "1":
            continue
        up, down = LIFTS[key[1]]
        if t < up:
            w = START_FEET[key]
        elif t >= down:
            w = LAND_FEET[key]
        else:
            f = (t - up) / (down - up)
            w = _lerp(START_FEET[key], LAND_FEET[key], ease(f))
            w[1] += 2.4 * SPIDER * math.sin(math.pi * f)
        local = world_to_stage((root[0], root[1]), root[2], w, SPIDER)
        sa._solve_leg_ik(p, key, local)
    # legs I: planted (a hair lifted in the taps), lifted in the wind-up and the air, then round the prey
    lifted = max(_wind(t), _ss(T_JUMP, T_JUMP + 0.04, t) * (1.0 - _ss(T_BITE - 0.04, T_BITE, t)))
    tap = pulse(t, TAPS[0] + 0.02, 0.04, 0.02, 0.06) + pulse(t, TAPS[1] + 0.02, 0.04, 0.02, 0.06)
    planted = {k: {c: list(v) for c, v in ch.items()} for k, ch in p.items()}
    if t < T_BITE - 0.04:
        for key in ("l1", "r1"):
            f0 = sa.RIG["legs"][key]["foot0"]
            local = world_to_stage((root[0], root[1]), root[2],
                                   stage_to_world(START, YAW_START, [f0[0], 1.4 * tap, f0[2]], SPIDER), SPIDER)
            sa._solve_leg_ik(planted, key, local)
    else:
        # round the prey, then (in the lift) a step back to its own spots, a little drawn in, to carry it
        back = _ss(*LIFT, t)
        for key in ("l1", "r1"):
            cage = world_to_stage((root[0], root[1]), root[2], _cage_stage(key), SPIDER)
            f0 = sa.RIG["legs"][key]["foot0"]
            home = [f0[0] * 0.8, 0.0, f0[2] * 0.85]
            foot = _lerp(cage, home, back)
            foot[1] += 2.0 * math.sin(math.pi * back)
            sa._solve_leg_ik(planted, key, foot)
    fk = {k: {c: list(v) for c, v in ch.items()} for k, ch in p.items()}
    _front_legs_fk(fk, t)
    for key in ("l1", "r1"):
        for b in sa.RIG["legs"][key]["names"]:
            p[b] = {"rotation": _lerp(planted[b]["rotation"], fk[b]["rotation"], lifted)}
    return p


# --- the two together, frame by frame -------------------------------------------------------------------------------
def _bite_stage(cpose, lift=(0.0, 0.0, 0.0)):
    q = _at(PREY, cpose, "body", BITE_C)
    w = stage_to_world((0.0, 0.0), 0.0, q, CRICKET)
    return [w[0] + lift[0], w[1], w[2] + lift[2]]


def _cage_stage(key):
    return stage_to_world((0.0, 0.0), 0.0, CAGE[key], CRICKET)


def _gap(p, cpose, root):
    mid = stage_to_world((root[0], root[1]), root[2], _tips_mid(p), SPIDER)
    return [a - b for a, b in zip(mid, _bite_stage(cpose))]


_FRAMES = {}


def frame(t):
    """(spider pose, cricket pose, the cricket's lift [x, y, z] in stage px) at time t."""
    key = round(t, 5)
    if key in _FRAMES:
        return _FRAMES[key]
    cpose = cricket_own(t)
    root = spider_root(t)
    feet = (root[0], root[1])
    if FIELD:
        _FRAMES[key] = _frame_field(t, cpose, root)
        return _FRAMES[key]
    p = _onto(_spider_upper(t), t)
    lift = [0.0, 0.0, 0.0]
    if t > LIFT[0]:
        # the cricket hangs from the tips: it moves as far as the tips' middle has moved from its bite point since
        # the lift began
        now = _gap(p, cpose, root)
        then = _gap(_onto(_spider_upper(LIFT[0]), LIFT[0]), cricket_own(LIFT[0]), spider_root(LIFT[0]))
        lift = [a - b for a, b in zip(now, then)]
        lift[1] = max(0.0, lift[1])
    hang = _ss(*LIFT, t)
    cpose = _dangle(cpose, hang)
    if lift[1] > 0.0:
        cpose["root"] = {"position": [0.0, lift[1] / CRICKET, 0.0], "rotation": [0.0, 0.0, 0.0]}
    p = _legs(p, t)
    _FRAMES[key] = (p, cpose, lift)
    return _FRAMES[key]


_CARRY = []


def _carry_file():
    """The spider's carry_hold pose as the game has it (made by the armored cricket's catch): every catch ends on it."""
    if not _CARRY:
        _CARRY.append(_from_lab(lab.load_clips("king_baboon_spider")["carry_hold"].pose(0.0)))
    return _copy(_CARRY[0])


def _frame_field(t, cpose, root):
    """The field cricket's frame: as the armored one's to the lift; in the lift the spider eases onto the carry clips'
    own first pose and the cricket, easing into Neon's carried pose, keeps its bite point on the fang tips' middle."""
    w = _ss(*LIFT, t)
    p = _legs(_onto(_spider_upper(t), t), t)
    if w > 0.0:
        p = _mix(p, _carry_file(), w)
    cpose = _dangle(cpose, w)
    lift = [0.0, 0.0, 0.0]
    if t > LIFT[0]:
        lift = _gap(p, cpose, root)
        lift[1] = max(0.0, lift[1])
        cpose["root"] = {"position": [0.0, lift[1] / CRICKET, 0.0], "rotation": [0.0, 0.0, 0.0]}
    return (p, cpose, lift)


def _place():
    """Where the spider lands (its fang tips' middle over the bite point with its body unmoved) and where it starts."""
    global HOLD, START
    HOLD, START = (0.0, 0.0), (0.0, 0.0)
    cpose = cricket_own(T_BITE)
    mid = _tips_mid(_spider_upper(T_BITE))
    bite = _bite_stage(cpose)
    ahead = -mid[2] * SPIDER                       # the tips' middle this far ahead of the spider's feet
    HOLD = (bite[0] + ahead, bite[2])              # facing stage -x (yaw -90): ahead is -x
    r = math.radians(YAW_HOLD)
    START = (HOLD[0] - math.sin(r) * JUMP * SPIDER, HOLD[1] + math.cos(r) * JUMP * SPIDER)


HOLD = START = (0.0, 0.0)
_place()
START_FEET = {k: stage_to_world(START, YAW_START, sa.RIG["legs"][k]["foot0"], SPIDER) for k in sa.LEG_KEYS}
LAND_FEET = {k: stage_to_world(HOLD, YAW_HOLD, [a + b for a, b in zip(sa.RIG["legs"][k]["foot0"], SPREAD.get(k, (0, 0, 0)))],
                               SPIDER) for k in sa.LEG_KEYS}


def spider_pose(t):
    return frame(t)[0]


def cricket_pose(t):
    return frame(t)[1]


def cricket_path(t):
    lift = frame(t)[2]
    return (lift[0], lift[2], 0.0)


# --- carrying it home -----------------------------------------------------------------------------------------------
# (2026-12-03; the user: "taking it down into its burrow is perfect ... lets make the animation of the spider carrying it
# and walking"). No video of a tarantula walking with prey was found (three searches); the carry is the catch's last pose
# (the cricket hung from the fangs, held under the jaws by the palps) kept while it stands and while it walks, as
# tarantulas carry prey in their jaws. The game draws the cricket as it draws the eagle's hare (MartialEagleRenderer):
# the cricket itself in its "carried" pose, turned square across the spider (its heading + 90), its bite point on the
# middle of the spider's fang tips.
CARRY_SPEED = 12.0             # spider px a second (0.26 blocks a second; its walk 14): heavier, two legs' palps busy
CARRY_LEN = 0.92               # one stride (its walk 0.80): slower, more feet down at once
HOLD_LEN = 2.4                 # the standing hold's loop (s)


def _copy(p):
    return {b: {c: list(v) for c, v in ch.items()} for b, ch in p.items()}


_BASE = []


def _carry_base():
    """The catch's last pose without its legs: the body, jaws, fangs and palps the carry keeps."""
    if not _BASE:
        p = _onto(_spider_upper(LIFT[1]), LIFT[1])
        _BASE.append({b: ch for b, ch in _copy(p).items() if not b.startswith("leg_")})
    return _copy(_BASE[0])


HOME = {k: ([v[0] * 0.8, 0.0, v[2] * 0.85] if k[1] == "1" else [a + b for a, b in zip(v, SPREAD[k])])
        for k, v in ((k, sa.RIG["legs"][k]["foot0"]) for k in sa.LEG_KEYS)}     # where its feet stand as it holds it


def carry_hold_pose(t):
    """Standing with the cricket in its jaws: breathing, the palps shifting their hold now and then."""
    u = (t % HOLD_LEN) / HOLD_LEN
    w1 = math.sin(2.0 * math.pi * u)
    p = sa._empty_pose()
    p.update(_carry_base())
    p["body"]["position"][1] += 0.12 * w1
    p["body"]["rotation"][0] += -0.6 * w1
    p["abdomen"]["rotation"][0] += 1.6 * w1
    shift = pulse(u, 0.35, 0.10, 0.10, 0.15)
    for side, k in (("l", 1.0), ("r", -1.0)):
        sa._set_palp_fk(p, side, 8.0 + 3.0 * shift * k, -28.0 + 6.0 * shift, -12.0 - 4.0 * shift)
    for key in sa.LEG_KEYS:
        sa._solve_leg_ik(p, key, HOME[key])
    return p


def carry_walk_pose(t):
    """Walking with it: Neon's walk (its feet's own pattern and spots, read from its gait) under the carry's raised
    front. Setting off from the hold is a plain blend, as the game's clip change will be: its feet skate for the
    blend's few ticks (0.47 stage px a tick at worst, its own walk's start 0.28; two tries to lessen it made it worse
    or swung legs I through the cricket). A start whose feet stay put is the Motion Studio's starts and stops (C6), for
    every animal."""
    targets = {}
    solve = sa._solve_leg_ik

    def keep(pose, key, foot, a3_bias=0.0):
        targets[key] = (list(foot), a3_bias)
    sa._solve_leg_ik = keep
    try:
        g = sa._pose_gait(t, CARRY_LEN, CARRY_SPEED, duty=0.62, lift_h=2.0, crouch=0.0, bob=0.22, sway_x=0.22)
    finally:
        sa._solve_leg_ik = solve
    p = _copy(g)
    base = _carry_base()
    for bone in base:
        if bone not in ("body", "abdomen"):
            p[bone] = base[bone]
    gb, ga = g["body"], g["abdomen"]["rotation"]
    p["body"]["position"] = [gb["position"][0], base["body"]["position"][1] + gb["position"][1],
                             base["body"]["position"][2]]
    p["body"]["rotation"] = [base["body"]["rotation"][0] + gb["rotation"][0], gb["rotation"][1], gb["rotation"][2]]
    p["abdomen"]["rotation"] = [base["abdomen"]["rotation"][0] + ga[0], ga[1], ga[2]]
    u = (t % CARRY_LEN) / CARRY_LEN
    w1 = math.sin(2.0 * math.pi * u)
    for side, k in (("l", 1.0), ("r", -1.0)):
        sa._set_palp_fk(p, side, 8.0 + 2.0 * w1 * k, -28.0, -12.0)
    for key, (foot, bias) in targets.items():
        solve(p, key, foot, bias)
    return p


def carried_pose(t=0.0):
    """The cricket as it hangs in the spider's jaws (the catch's last frame, its own root on its feet)."""
    if FIELD:
        return _from_lab(FANGS.pose(0.0))
    c = _copy(frame(LEN)[1])
    c.pop("root", None)
    return c


BITE_CARRIED = None


def _bite_carried():
    global BITE_CARRIED
    if BITE_CARRIED is None:
        BITE_CARRIED = _at(PREY, carried_pose(), "body", BITE_C)
    return BITE_CARRIED


def hang(root, spider_p):
    """Where the carried cricket is drawn: (x, z, yaw, y) on the stage, its bite point on the fang tips' middle."""
    tips = stage_to_world((root[0], root[1]), root[2], _tips_mid(spider_p), SPIDER)
    yaw = root[2] + 90.0
    at = stage_to_world((0.0, 0.0), yaw, _bite_carried(), CRICKET)
    return (tips[0] - at[0], tips[2] - at[2], yaw, tips[1] - at[1])


SEQ_HOLD, SEQ_BLEND, SEQ_LEN = 0.6, 0.25, 5.4     # the page's carry: hold, ease into the walk, walk to its end


def _seq(tau):
    """The page's carry after the catch: (spider pose, spider root (x, z, yaw)) at tau seconds after it."""
    w = _ss(SEQ_HOLD, SEQ_HOLD + SEQ_BLEND, tau)
    hold = carry_hold_pose(tau)
    walk = carry_walk_pose(max(0.0, tau - SEQ_HOLD))
    p = _mix(hold, walk, w)
    # how far it has walked: its walk's speed, by how far into the walk it is (a tick at a time)
    d, k = 0.0, 0
    while (k + 1) / 20.0 <= tau:
        d += CARRY_SPEED * SPIDER / 20.0 * _ss(SEQ_HOLD, SEQ_HOLD + SEQ_BLEND, (k + 0.5) / 20.0)
        k += 1
    d += CARRY_SPEED * SPIDER * (tau - k / 20.0) * w
    r = math.radians(YAW_HOLD)
    return p, (HOLD[0] + math.sin(r) * d, HOLD[1] - math.cos(r) * d, YAW_HOLD)


def carry_probe():
    """The carry's checks: the cricket's lowest point, the spider's feet on the ground, the two not cutting each other."""
    C = _model(PREY)
    for name, fn, L in (("carry_hold", carry_hold_pose, HOLD_LEN), ("carry_walk", carry_walk_pose, CARRY_LEN)):
        low_c, cut, feet = 9.0, {}, []
        for k in range(24):
            t = L * k / 24
            p = fn(t)
            root = (HOLD[0], HOLD[1], YAW_HOLD)
            x, z, yaw, y = hang(root, p)
            boxes = []
            for bn, cs, _ in C.posed(_tuples(carried_pose())):
                pts = [stage_to_world((x, z), yaw, q, CRICKET) for q in cs]
                pts = [[a, b + y, c] for a, b, c in pts]
                low_c = min(low_c, min(q[1] for q in pts))
                if bn in ("body", "head", ABDOMEN):
                    boxes.append(pts)
            for bn, cs, _ in _model("king_baboon_spider").posed(_tuples(p)):
                if bn.startswith("fang"):
                    continue
                pts = [stage_to_world((root[0], root[1]), root[2], q, SPIDER) for q in cs]
                n = sum(1 for q in pts for b in boxes if lab.inside_box(q, b, 0.05))
                if n:
                    cut[bn] = cut.get(bn, 0) + n
            lows = {}
            for bn, cs, _ in _model("king_baboon_spider").posed(_tuples(p)):
                if bn.endswith("tarsus"):
                    lows[bn] = min([lows.get(bn, 9.0)] + [stage_to_world((root[0], root[1]), root[2], q, SPIDER)[1]
                                                         for q in cs])
            feet.append(sum(1 for v in lows.values() if v < 0.05))
        print(f"{name}: cricket lowest {low_c:5.2f} stage px | feet down {min(feet)} to {max(feet)} | the spider in "
              f"the cricket (not counting fangs): {cut or 'none'}")


def _feet(p, root):
    """Each spider foot's box corners on the stage (x, y, z), in the same order every frame, for a pose at a root."""
    out = {}
    for bn, cs, _ in _model("king_baboon_spider").posed(_tuples(p)):
        if bn.endswith("tarsus"):
            out.setdefault(bn, []).extend(stage_to_world((root[0], root[1]), root[2], q, SPIDER) for q in cs)
    return out


def _foot_slide(a, b):
    """How far a planted foot slid between two frames: its corners on the ground in both, the one that moved least
    (a foot rolls over its tip as the leg swings past it: the lowest corner changes, its tip stays)."""
    moves = [math.dist((p[0], p[2]), (q[0], q[2])) for p, q in zip(a, b) if p[1] < 0.1 and q[1] < 0.1]
    return min(moves) if moves else None


def _cricket_pts(cpose, x, z, yaw, y):
    out = []
    for _bn, cs, _ in _model(PREY).posed(_tuples(cpose)):
        out += [[a, b + y, c] for a, b, c in (stage_to_world((x, z), yaw, q, CRICKET) for q in cs)]
    return out


def carry_joins():
    """The carry's joins: the catch's last frame against the hold's first (both animals), the walk's loop, and the
    planted feet's slide while it walks (stage px a tick)."""
    def worst(p, q):
        return max(abs(a - b) for bone in p if bone in q for ch in ("rotation", "position")
                   if ch in p[bone] and ch in q[bone] for a, b in zip(p[bone][ch], q[bone][ch]))
    end = frame(LEN)[0]
    print(f"catch end -> hold: worst bone difference {worst(end, carry_hold_pose(0.0)):.3f} deg/px")
    cl = frame(LEN)
    c_end = _cricket_pts({k: v for k, v in cl[1].items() if k != "root"}, cl[2][0], cl[2][2], 0.0,
                         cl[2][1])
    x, z, yaw, y = hang((HOLD[0], HOLD[1], YAW_HOLD), carry_hold_pose(0.0))
    c_hold = _cricket_pts(carried_pose(), x, z, yaw, y)
    print(f"catch end -> hold: the cricket moves {max(math.dist(a, b) for a, b in zip(c_end, c_hold)):.3f} stage px")
    print(f"walk loop: worst bone difference {worst(carry_walk_pose(0.0), carry_walk_pose(CARRY_LEN)):.3f}; "
          f"hold loop {worst(carry_hold_pose(0.0), carry_hold_pose(HOLD_LEN)):.3f}")
    slide, prev = [], None
    for k in range(round(SEQ_LEN * 20) + 1):
        sp, root = _seq(k / 20.0)
        now = _feet(sp, root)
        if prev:
            for bn, q in now.items():
                m = _foot_slide(prev[bn], q)
                if m is not None:
                    slide.append((m, k / 20.0, bn))
        prev = now
    slide.sort(reverse=True)
    print("planted feet slide (stage px a tick), worst 5:", [(round(a, 3), t, b) for a, t, b in slide[:5]])
    print(f"  the walk moves {CARRY_SPEED * SPIDER / 20.0:.3f} stage px a tick; "
          f"slides over 0.05: {sum(1 for a, _t, _b in slide if a > 0.05)} of {len(slide)}")


# --- the clips and the page -----------------------------------------------------------------------------------------
def spider_clip():
    out = clip(LEN, spider_pose, STEPS, loop=False)
    out["timeline"] = {"0.0": stage_note(LEN, spider_root)}
    return out


def cricket_clip():
    out = clip(LEN, cricket_pose, STEPS, loop=False)
    out["timeline"] = {"0.0": stage_note(LEN, cricket_path)}
    return out


BEATS = [
    {"t": 0.0, "name": "Lock on", "say": "Stopped, facing the grazing cricket a little off square. The palps tap the "
     "ground twice and the front legs lift a hair: it feels where the cricket is.",
     "ref": "Real tarantulas feel for prey with their palps and leg tips before they commit."},
    {"t": 0.62, "name": "Ready", "say": "The front rises and the body rocks back over its bent back legs, the front legs "
     "reach forward over the prey, the palps rise, the jaws lift and the fangs unfold. Held dead still for 4 ticks.",
     "ref": "Stretched for the game: in the real videos the wind-up is under a tick. A tarantula's fangs point down, so it "
     "lifts its front to strike."},
    {"t": 0.70, "name": "The cricket feels it", "say": "The cricket stops chewing: its head comes up and its antennae "
     "swing toward the spider.",
     "ref": "My pick, to say why the spider goes now."},
    {"t": 0.90, "name": "The pounce", "say": "4 ticks: the back legs push, it flies half a body length and swings square "
     "to the cricket, front legs thrown wide over it.",
     "ref": "The real strike: the whole spider swings about 25 degrees toward the prey and the front legs come over it "
     "(YouTube TS42N5aGjeI at 59.5 s; eMnMgC9PW44 at 101.3 s, slowed 8 times)."},
    {"t": 1.00, "name": "The bite", "say": "Landed: the front legs and palps close round the cricket like a cage and the "
     "fangs stab down into its near side. The cricket is shoved over and kicks hard.",
     "ref": "The slow-motion video: the front legs and palps arch over the cricket and close down round it, the head "
     "dropping onto it, in about 1.5 ticks."},
    {"t": 1.40, "name": "Yellow blood", "say": "At 1.25 s, the first squeeze of the jaws: the cricket squirts yellow blood from its "
     "sides, its real defence. The spider holds on.",
     "ref": "Armored ground crickets bleed on purpose from openings in their sides when grabbed."},
    {"t": 2.25, "name": "The venom", "say": "The jaws squeeze again and again (1.75, 2.25, 2.75 s), the abdomen pulsing "
     "with each; the kicks come slower and weaker.",
     "ref": "On a real spider the venom is not seen: the jaws work slowly while it holds on. The pulses are the game's."},
    {"t": 3.40, "name": "Still", "say": "The cricket goes limp. The spider holds still over it, its palps turning the "
     "prey a little.",
     "ref": "The real video: seconds of stillness over the prey, the front legs drawn in round it."},
    {"t": 4.20, "name": "The lift", "say": "It raises its front with the cricket hanging in its fangs, legs dangling, "
     "ready to carry it home.",
     "ref": "Tarantulas lift and carry prey in their jaws back to the burrow."},
]


CARRY_BEATS = [
    {"t": LEN + 0.3, "name": "Carrying", "say": "Standing with the cricket hung crosswise in its fangs, held up under its "
     "jaws by its palps, its legs curled in as its own death clip curls them, clear of the sand: the catch's last pose, "
     "breathing.",
     "ref": "Tarantulas carry prey in their jaws. No video of one walking with prey was found: the pose is the catch's "
     "own, not checked against a real one."},
    {"t": LEN + 2.4, "name": "Walking with it", "say": "Neon's walk, a little slower (0.26 blocks a second, its walk "
     "0.31) with more feet down at once, under the carry's raised front; the cricket moves with its head.",
     "ref": "The game draws the cricket at the fang tips as it draws the eagle's hare at its feet. Setting off, its feet "
     "skate for a few ticks (as every animal's do today: starts and stops are a later step for all of them)."},
]


def page():
    import viewer_page
    from fang_compare import look
    raw = lambda name: json.loads((ROOT / "savanna/src/main/resources/assets/antcolonies/animations/entity" /
                                   f"{name}.animation.json").read_text(encoding="utf-8"))["animations"]
    sclips, cclips = raw("king_baboon_spider"), raw("armored_ground_cricket")
    data = {
        "spider": {"look": look("king_baboon_spider"), "scale": SPIDER,
                   "clips": {"idle": sclips["idle"], "duet": spider_clip()}},
        "cricket": {"look": look("armored_ground_cricket"), "scale": CRICKET,
                    "clips": {"graze": cclips["graze_chomp"], "duet": cricket_clip()}},
        "track_a": [spider_root(k / 20.0) for k in range(round(LEN * 20) + 1)],
        "track_b": [cricket_path(k / 20.0) for k in range(round(LEN * 20) + 1)],
        "len": LEN, "squirt": T_SQUIRT, "beats": BEATS + CARRY_BEATS,
        "seq_len": SEQ_LEN,
    }
    n = round(SEQ_LEN * 20)
    seq = [_seq(k / 20.0) for k in range(n + 1)]
    data["spider"]["clips"]["carry"] = clip(SEQ_LEN, lambda tau: _seq(tau)[0], n, loop=False)
    data["cricket"]["clips"]["carried"] = clip(1.0, carried_pose, 2, loop="hold")
    data["track_a2"] = [r for _p, r in seq]
    data["track_b2"] = [hang(r, sp) for sp, r in seq]
    viewer_page.build("spider_catch.template.html", data, ROOT / "references/spider_catch_viewer.html")


def probe(times):
    for t in times:
        p, c, lift = frame(t)
        root = spider_root(t)
        tips = [stage_to_world((root[0], root[1]), root[2], _at("king_baboon_spider", p, b, TIPS[b]), SPIDER)
                for b in TIPS]
        bite = _bite_stage(c, lift)
        gap = math.dist([(a + b) / 2.0 for a, b in zip(*tips)], bite)
        low = min(stage_to_world((root[0], root[1]), root[2], q, SPIDER)[1]
                  for _bn, cs, _c in _model("king_baboon_spider").posed(_tuples(p)) for q in cs)
        print(f"t {t:4.2f} root {root[0]:6.2f} {root[1]:6.2f} yaw {root[2]:6.1f} | tips-bite {gap:5.2f} | bite "
              f"{[round(v, 2) for v in bite]} | spider lowest {low:5.2f} | lift {[round(v, 2) for v in lift]}"
              f" | in the cricket: {overlap(t)}")


def overlap(t):
    """Which spider bones have points (box corners and middles) inside the cricket's body, head or abdomen."""
    p, c, lift = frame(t)
    root = spider_root(t)
    hit = {}
    boxes = [[stage_to_world((lift[0], lift[2]), 0.0, q, CRICKET) for q in cs]
             for bn, cs, _ in _model(PREY).posed(_tuples(c)) if bn in ("body", "head", ABDOMEN)]
    for bn, cs, _ in _model("king_baboon_spider").posed(_tuples(p)):
        pts = [stage_to_world((root[0], root[1]), root[2], q, SPIDER) for q in cs]
        pts.append([sum(v) / 8.0 for v in zip(*pts)])
        n = sum(1 for q in pts for b in boxes if lab.inside_box(q, b, 0.05))
        if n:
            hit[bn] = hit.get(bn, 0) + n
    return hit or "none"


# --- into the game (the hunt plan's part B, 2026-12-04) -------------------------------------------------------------
# Three bakes, so every grown spider can take every cricket (spiders 0.75 to 1.1 of their size, crickets 0.9 to 1.1; a
# duet fits a pair within 12 % of the sizes it was made for): the approved look (1.0) and a smaller and a bigger spider
# against the cricket (my picks: 0.79 and 1.2, so the three meet: 0.70 to 1.34). Each is its own duet with its own two
# clips; the carry clips come from the approved look's.
BAKES = {"": 1.0, "_small": 0.79, "_big": 1.2}
ARENA = 14.0                   # stage px: the spider's start (7 from the middle) and its legs' reach round it
SPIDER_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/animations/entity/king_baboon_spider.animation.json"
CRICKET_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/animations/entity/armored_ground_cricket.animation.json"
PLAN_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/body_plans/king_baboon_spider.json"


TAKE = "duet_take_field_cricket" if FIELD else "duet_take_cricket"
DUET = "spider_take_field_cricket" if FIELD else "spider_take_cricket"


def bake(out):
    """This proportion's two catch clips (and, at 1.0, the carry's) into a file, for the game command."""
    made = {"spider": {TAKE: spider_clip()}, "cricket": {"duet_taken": cricket_clip()}}
    if FIELD:
        made["hold"] = hold_spec() if PROPORTION == 1.0 else None
    elif PROPORTION == 1.0:
        made["spider"]["carry_hold"] = clip(HOLD_LEN, carry_hold_pose, round(HOLD_LEN * 20), loop=True)
        made["spider"]["carry_walk"] = clip(CARRY_LEN, carry_walk_pose, round(CARRY_LEN * 20), loop=True)
        made["cricket"]["in_fangs"] = clip(1.0, carried_pose, 2, loop="hold")
    Path(out).write_text(json.dumps(made), encoding="utf-8")


def duet_spec(suffix, k):
    if FIELD:
        return {
            "about": (f"The king baboon spider takes a field cricket sitting, eating or singing (tools/spider_cricket_duet.py game "
                      f"field_cricket; the spider {k:g} times the approved look's size against the cricket): the armored "
                      f"cricket's catch on the field cricket's own body: the palps tap, the wind-up, the pounce, the bite "
                      f"with the front legs as a cage, the kicks of its jumping legs, the venom, limp, the lift onto the "
                      f"carry."),
            "partner": "field_cricket",
            "clip_a": f"{TAKE}{suffix}", "clip_b": f"duet_taken{suffix}",
            "size_a": round(0.35 * k, 4), "size_b": CRICKET,
            "arena_radius": round(ARENA * max(1.0, k), 1), "water_ok": False,
            "entry_clip_a": "creep", "entry_clip_b": ["idle", "eat", "call"],
            "exit_clip_a": "carry_hold", "exit_clip_b": "in_fangs",
            "soft_bones": ["fang_left", "fang_right", "chelicera_left", "chelicera_right", "pedipalp_l1", "pedipalp_l2",
                           "pedipalp_r1", "pedipalp_r2", "leg_l1_tarsus", "leg_r1_tarsus"],
            "beats": [
                {"t": T_JUMP, "name": "pounce", "kind": "event"},
                {"t": T_BITE, "name": "bite", "kind": "event"},
                {"t": LIMP[1], "name": "dead", "kind": "event"},
            ],
        }
    return {
        "about": (f"The king baboon spider takes an armored ground cricket chewing or resting still (tools/spider_cricket_duet.py; the "
                  f"spider {k:g} times the approved look's size against the cricket): the palps tap, the wind-up, the "
                  f"pounce, the bite with the front legs as a cage, the cricket's yellow blood, the venom, limp, "
                  f"the lift."),
        "partner": "armored_ground_cricket",
        "clip_a": f"duet_take_cricket{suffix}", "clip_b": f"duet_taken{suffix}",
        "size_a": round(0.35 * k, 4), "size_b": CRICKET,
        "arena_radius": round(ARENA * max(1.0, k), 1), "water_ok": False,
        "entry_clip_a": "creep", "entry_clip_b": ["graze_chomp", "idle"],
        "exit_clip_a": "carry_hold", "exit_clip_b": "in_fangs",
        "soft_bones": ["fang_left", "fang_right", "chelicera_left", "chelicera_right", "pedipalp_l1", "pedipalp_l2",
                       "pedipalp_r1", "pedipalp_r2", "leg_l1_tarsus", "leg_r1_tarsus"],
        "beats": [
            {"t": T_JUMP, "name": "pounce", "kind": "event"},
            {"t": T_BITE, "name": "bite", "kind": "event"},
            {"t": T_SQUIRT, "name": "squirt", "kind": "event"},
            {"t": LIMP[1], "name": "dead", "kind": "event"},
        ],
    }


HOLD_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/holds/king_baboon_spider.json"
HOLD_BONE = "body"


def hold_spec():
    """How the carried cricket hangs from the spider's jaws, for the game (2026-12-04, the hunt plan's part C): rigid in
    the frame of its body bone (the jaws' parent, held still through every carry clip), as the carry's hold pose has it.
    'tips': the fang tips' middle in that bone's rest frame (spider px); 'turn': the cricket's frame in the bone's, rows
    of a turn (its own x, y, z axes as the columns); 'grip': its bite point in its held pose (cricket px). All in the geo
    files' frame (x to the animal's left); the game turns them into GeckoLib's (x the other way)."""
    def sub(a, b):
        return [x - y for x, y in zip(a, b)]

    def det(a, b, c):
        return a[0] * (b[1] * c[2] - b[2] * c[1]) - b[0] * (a[1] * c[2] - a[2] * c[1]) + c[0] * (a[1] * b[2] - a[2] * b[1])

    p = _carry_file() if FIELD else carry_hold_pose(0.0)
    spider = _model("king_baboon_spider")
    tp = _tuples(p)

    def posed(pt):
        return list(spider.world(HOLD_BONE, pt, tp))
    o = posed((0.0, 0.0, 0.0))
    cols = [sub(posed(e), o) for e in ((1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0))]
    d = det(*cols)

    def rest(m):
        v = sub(m, o)
        return [det(v, cols[1], cols[2]) / d, det(cols[0], v, cols[2]) / d, det(cols[0], cols[1], v) / d]
    x, z, yaw, y = hang((0.0, 0.0, 0.0), p)

    def in_bone(c):
        w = stage_to_world((x, z), yaw, c, CRICKET)
        return rest([w[0] / SPIDER, (w[1] + y) / SPIDER, w[2] / SPIDER])
    r0 = in_bone((0.0, 0.0, 0.0))
    k = CRICKET / SPIDER
    axes = [[v / k for v in sub(in_bone(e), r0)] for e in ((1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0))]
    turn = [[round(axes[c][r], 6) for c in range(3)] for r in range(3)]
    grip = list(_bite_carried())
    tips = in_bone(tuple(grip))
    return {"tips": [round(v, 4) for v in tips], "turn": turn, "grip": [round(v, 4) for v in grip]}


def write_holds():
    data = {"about": ("How the king baboon spider carries its prey in its jaws (tools/spider_cricket_duet.py game, never by "
                      "hand): each prey rigid in the frame of the spider's '" + HOLD_BONE + "' bone as its carry clips "
                      "hold it. Geo frame (x to the animal's left), model px at size 1."),
            "bone": HOLD_BONE, "prey": {PREY: hold_spec()}}
    if HOLD_FILE.exists():
        # what the other tools put in it (the sun beetle's hold, the dig's ball of soil) stays: only the cricket's is ours
        old = json.loads(HOLD_FILE.read_text(encoding="utf-8"))
        data = {**old, **{k: data[k] for k in ("about", "bone")}, "prey": {**old.get("prey", {}), **data["prey"]}}
    HOLD_FILE.parent.mkdir(parents=True, exist_ok=True)
    with open(HOLD_FILE, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=1)
        f.write("\n")


def game(prey="armored_ground_cricket"):
    import tempfile
    global PREY, FIELD, CRICKET, TAKE, DUET
    if prey != PREY:                                  # (the specs below are this prey's; the poses come from the bakes)
        PREY, FIELD, CRICKET = prey, prey == "field_cricket", 0.132
        TAKE, DUET = "duet_take_field_cricket", "spider_take_field_cricket"
    cricket_file = CRICKET_FILE.with_name(f"{PREY}.animation.json")
    spider = json.loads(SPIDER_FILE.read_text(encoding="utf-8"))
    cricket = json.loads(cricket_file.read_text(encoding="utf-8"))
    plan = json.loads(PLAN_FILE.read_text(encoding="utf-8"))
    duets = plan.setdefault("duets", {})
    duets["about"] = ("The king baboon spider's catches (docs/plans/spider-hunt.md, parts B and C): each played where "
                      "its prey is busy, set on the prey as it stands (an ambush), the spider creeping to its first "
                      "spot unnoticed.")
    for suffix, k in BAKES.items():
        with tempfile.TemporaryDirectory() as d:
            out = Path(d) / "bake.json"
            env = dict(os.environ, SPIDER_DUET_PROPORTION=str(k), SPIDER_DUET_PREY=PREY)
            subprocess.run([sys.executable, str(Path(__file__)), "bake", str(out)], env=env, check=True)
            made = json.loads(out.read_text(encoding="utf-8"))
        for name, c in made["spider"].items():
            spider["animations"][name + suffix if name.startswith("duet") else name] = c
        for name, c in made["cricket"].items():
            cricket["animations"][name + suffix if name.startswith("duet") else name] = c
        duets[f"{DUET}{suffix}"] = duet_spec(suffix, k)
        if made.get("hold"):
            held = made["hold"]
        print(f"baked {DUET}{suffix}: the spider {k:g} times the approved look's size")
    for path, data in ((SPIDER_FILE, spider), (cricket_file, cricket)):
        dump_json(path, data)
    with open(PLAN_FILE, "w", encoding="utf-8", newline="\n") as f:
        json.dump(plan, f, indent=1)
        f.write("\n")
    if FIELD:
        old = json.loads(HOLD_FILE.read_text(encoding="utf-8"))
        old["prey"][PREY] = held
        with open(HOLD_FILE, "w", encoding="utf-8", newline="\n") as f:
            json.dump(old, f, indent=1)
            f.write("\n")
    else:
        write_holds()
    print(f"wrote {SPIDER_FILE.name}, {cricket_file.name}, {HOLD_FILE.name} and the plan's duets; now: python tools/duets.py write "
          f"king_baboon_spider")


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "probe"
    if cmd == "game":
        game(*sys.argv[2:3])
    elif cmd == "bake":
        bake(sys.argv[2])
    elif cmd == "page":
        page()
    elif cmd == "joins":
        carry_joins()
    elif cmd == "carry":
        carry_probe()
    else:
        probe([float(a) for a in sys.argv[2:]] or [0.0, 0.3, 0.62, 0.8, 0.9, 1.0, 1.25, 2.0, 3.0, 3.6, 3.9, 4.2, 4.4])
