"""The king baboon spider takes a sun beetle asleep under its plant, though it tries to fly: one duet and the beetle's
carried pose (2026-12-04, docs/plans/spider-hunt.md, part E and "The rest of the clips" step 4; the user: these catches
"need care"). Made from the cricket catch's maker (tools/spider_cricket_duet.py), whose tell, wind-up, pounce, squeezes,
stillness and lift it plays unchanged, and step 3's (tools/spider_spit_bug.py) way of setting a new prey under it.

The clip map (every join the same pose, checked by "check"):
  spider: creep / idle (the catch's seam)  -> duet_take_beetle -> carry_hold (-> carry_walk -> carry_down: the cricket's)
  beetle: idle (asleep under its plant at night, where it cannot fly off) -> duet_taken -> in_fangs (the game draws it
          at the fang tips from the holds file, as the cricket)

The references (read 2026-12-04 in the browser pane, muted, by time):
  - "Slow motion footage of a dung beetle taking flight" (YouTube y2owjAJ5hho, Drive South Africa; a scarab like the
    sun beetle), 6.0 to 9.2 s, a phone's slow motion read as 8 times slowed (its wings beat about every 0.2 video s, so
    about 40 a second, as a dung beetle's do): it braces, the wing cases crack open and rise in about 1.6 video s (4
    game ticks), the hind wings slide out from under their rear edges as they rise, beating by 8.6 s, off the ground at
    9.2 (about 6 to 7 ticks from the first crack).
  - "Tarantula VS June Bug" (YouTube ZujIculhNps) and "Tarantula versus June beetle" (IeVmUj3_4Cc): pet tarantulas
    holding June beetles, already caught; the beetle held under the jaws and front legs, its legs waving, never free.
    No video of the moment a spider pins a beetle's wing cases was found: the pin is made after the real strike's speed
    (4 ticks) and the take-off's timing (fun first: the spider and the beetle are animals).

The timeline (s; ticks at 20 a second; every number my pick):
  0.00-1.00  the catch's own tell, wind-up, pounce and bite (spider_cricket_duet); the beetle, asleep, wakes at 0.55
             (head up, antennae fanned) as the cricket stops chewing
  1.00-1.10  bitten: pressed down, its feet scrabbling
  1.10-1.20  its tell (2 ticks): it braces, nose up, as its own take-off does
  1.20       beat "wings": the wing case(s) pop up, overshooting, the hind wing sliding out and buzzing
  1.20-1.25  the spider's tell (1 tick): the palps flinch
  1.25-1.40  legs I lift off the sand and slam down onto the wing case (3 ticks), pressing it down past half open
  1.40-1.60  the case settles half open, pinned; the palps and abdomen a tick behind
  1.60-2.90  the struggle, slower: the wing buzzes in bursts, weaker each time, its feet scrabbling less
  2.90-3.60  limp: the wing folds back in, the case sags ajar
  3.80-4.20  the lift (the catch's own): legs I step off the case to their carry spots, the beetle hanging in the fangs

python tools/spider_take_beetle.py probe [t ...]   tips, bite, lowest points, at those times
python tools/spider_take_beetle.py page            the key poses page, references/spider_beetle_viewer.html
python tools/spider_take_beetle.py check           the offline checks (ground, holds, joins, cuts), every 1/160 s
python tools/spider_take_beetle.py game            the three bakes into the game's clip files, the duet table, holds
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
import king_baboon_spider_anims as sa  # noqa: E402
import prey_batch1_anims as pa  # noqa: E402
import spider_cricket_duet as scd  # noqa: E402  (its PROPORTION, so its spider size, is this one's)
import spider_spit_bug as ssb  # noqa: E402  (its clip writers and checks: short_way, keys, seam, _clip_pose)
import sun_beetle_models as bmod  # noqa: E402
from model_parts import clip  # noqa: E402
from motion_kit import ease, pulse, stage_note, stage_to_world, world_to_stage  # noqa: E402

_ss, _lerp, _mix, _clamp, _tuples, _from_lab = scd._ss, scd._lerp, scd._mix, scd._clamp, scd._tuples, scd._from_lab
_copy = ssb._copy
SPIDER = scd.SPIDER            # stage px a spider px
BEE = 0.145                    # stage px a beetle px (its drawn size, SunBeetleEntity.MODEL_SCALE)
VERSION = os.environ.get("BEETLE_PIN", "far")   # "far": the far case pops, the near held under the jaws; "both"

LEN = scd.LEN                  # 4.4, the catch's own
QUICK_KEYS = 80                # keys a second (the pop and the pin are fast: the burrow's step 2 lesson)
T_JUMP, T_BITE = scd.T_JUMP, scd.T_BITE
LIFT, LIMP = scd.LIFT, scd.LIMP
ALERT = (0.55, 0.75)           # it wakes: head up, antennae fanned
TELL_B = (1.10, 1.20)          # its tell: the brace
T_WINGS = 1.20                 # beat "wings"
POP = (1.20, 1.34)             # the case up to its overshoot
FLINCH = (1.20, 1.25)          # the spider's tell: the palps
RAISE = (1.25, 1.30)           # legs I up off the sand
SLAM = (1.30, 1.40)            # legs I down onto the case
PRESS = (1.34, 1.42)           # the case pressed down past half open
SETTLE = (1.42, 1.60)          # and back up to half open, pinned
BURSTS = ((1.45, 0.40, 1.0), (1.95, 0.30, 0.7), (2.40, 0.25, 0.45), (2.72, 0.16, 0.25))   # the wing buzzing: start,
                               # length, how hard (slower and weaker as the venom works)
FOLD_W = (2.90, 3.30)          # limp: the wing folds back in
SAG = (3.00, 3.60)             # the case sags from half open to ajar
AJAR = 0.35                    # how open it stays, dead (of half open)

# the half-open case (degrees, the left one; the right mirrored): lifted more than swung out (my pick; its take-off's
# full open is [56, 64, 10]), so it reads as a case lifted against the spider's legs
HALF = (30.0, 16.0, 6.0)
OVERSHOOT, PRESSED = 1.22, 0.86

VERSIONS = {
    # the far (right) case pops; the near one, under the spider's jaws, cannot: both legs I press the far one
    "far": {"name": "Only the far one pops",
            "bite": (7.0, 6.6, 3.2),           # the abdomen's near side, just under the near case's edge
            "open": ("elytron_right",),
            "wing": ("r",),
            "pins": {"l1": ("elytron_right", (-6.6, 10.0, -0.4)), "r1": ("elytron_right", (-4.6, 9.4, 8.2))}},
    # both cases pop behind the jaws (bitten at the neck, the joint behind its pronotum): l1 presses the far case,
    # r1 the near case
    "both": {"name": "Both pop",
             "bite": (7.2, 6.4, -4.6),
             "open": ("elytron_left", "elytron_right"),
             "wing": ("l", "r"),
             "pins": {"l1": ("elytron_right", (-6.0, 10.0, 1.6)), "r1": ("elytron_left", (5.0, 9.4, 8.2))}},
}
V = VERSIONS[VERSION]
CAGE = {"l1": (-12.0, 0.0, -10.0), "r1": (-12.0, 0.0, 15.0)}   # legs I's feet round its head and tail, far side
SPREAD = scd.SPREAD

# --- the beetle -----------------------------------------------------------------------------------------------------
bmod.WORKSHOP_LOOK = "rich"
BR = pa.SixLegRig(bmod.build_bones())
_BCLIPS = lab.load_clips("sun_beetle")
IDLE_B, DEATH_B = _BCLIPS["idle"], _BCLIPS["death"]
_BM = lab.Model("sun_beetle")


def _case(p, bone, w):
    """A wing case opened by w (1 = half open), the left's turn mirrored for the right."""
    s = 1.0 if bone.endswith("left") else -1.0
    p[bone] = {"rotation": [HALF[0] * w, s * HALF[1] * w, s * HALF[2] * w]}
    return p


def _case_w(t):
    """How open the popping case(s) are (1 = half open): popped past half, pressed under, settled, sagging when dead."""
    if t <= POP[0]:
        return 0.0
    w = OVERSHOOT * _ss(*POP, t)
    w += (PRESSED - OVERSHOOT) * _ss(*PRESS, t)
    w += (1.0 - PRESSED) * _ss(*SETTLE, t)
    w += 0.05 * _buzz(t) * math.sin(2.0 * math.pi * 9.0 * t)     # trembling as the wing beats under it
    return w + (AJAR - 1.0) * _ss(*SAG, t)


def _buzz(t):
    """How hard the hind wing beats (0 to 1): the bursts, each easing in and out."""
    return sum(s * pulse(t, a, 0.04, max(0.0, n - 0.12), 0.08) for a, n, s in BURSTS)


def _wings(p, t):
    """The popping side's hind wing: slid out from under its case as it pops, buzzing in bursts, folded back in limp."""
    out = _ss(T_WINGS + 0.04, T_WINGS + 0.22, t) * (1.0 - _ss(*FOLD_W, t))
    b = _buzz(t)
    flap = b * 26.0 * math.sin(2.0 * math.pi * 10.0 * (t - BURSTS[0][0]))
    for side in V["wing"]:
        s = 1.0 if side == "l" else -1.0
        p[f"wing_{side}_hinge"] = {"rotation": [0.0, s * (30.0 * out + 8.0 * b), 0.0]}
        p[f"wing_{side}1"] = {"rotation": [8.0 * out + flap, 0.0, 0.0]}
        p[f"wing_{side}2"] = {"rotation": [-110.0 * out - 20.0 * b, 0.0, 0.0]}
        p[f"wing_{side}3"] = {"rotation": [100.0 * out + 20.0 * b, 0.0, 0.0]}
    return p


def _thrash(t):
    """How hard it fights: from the bite, a jolt at the pop, dying away as the venom works, nothing once limp."""
    if t < T_BITE - 0.02:
        return 0.0
    return (0.55 * math.exp(-(t - T_BITE) / 1.2) + 0.45 * _buzz(t)) * (1.0 - _ss(*LIMP, t))


def _alert(p, w):
    """Woken: its head up and its antennae fanned (lifted, spread)."""
    if w <= 0.0:
        return p
    q = _copy(p)
    q["head"] = {"rotation": [-8.0, 6.0, 0.0]}
    q["antenna_l1"] = {"rotation": [-18.0, 16.0, 0.0]}
    q["antenna_r1"] = {"rotation": [-18.0, -16.0, 0.0]}
    q["antenna_l2"] = {"rotation": [-10.0, 8.0, 0.0]}
    q["antenna_r2"] = {"rotation": [-10.0, -8.0, 0.0]}
    return _mix(p, q, w)


def _struggle(t):
    """In the spider's grip: pressed down and tipped from it, the brace before the pop, the feet scrabbling, the
    antennae thrashing; the legs curling in as it goes limp."""
    thr = _thrash(t)
    shove = _ss(T_BITE - 0.02, T_BITE + 0.06, t)
    brace = pulse(t, TELL_B[0], 0.05, 0.05, 0.12)
    limp = _ss(*LIMP, t)
    p = BR.empty_pose()
    p["body"]["position"] = [0.0, -0.4 * shove - 0.45 * brace, 0.0]
    p["body"]["rotation"] = [-5.0 * brace + 2.0 * thr * math.sin(15.0 * t), 0.0, -5.0 * shove]
    p["head"] = {"rotation": [-6.0 + 8.0 * thr * math.sin(19.0 * t) + 10.0 * limp, 7.0 * thr * math.sin(13.0 * t), 0.0]}
    for side, sgn, ph in (("l", 1.0, 0.0), ("r", -1.0, 1.7)):
        p[f"antenna_{side}1"] = {"rotation": [-14.0 + 20.0 * thr * math.sin(12.0 * t + ph) + 30.0 * limp,
                                              sgn * (14.0 + 14.0 * thr * math.sin(10.0 * t + ph)), 0.0]}
        p[f"antenna_{side}2"] = {"rotation": [8.0 * thr * math.sin(14.0 * t + ph), sgn * 6.0, 0.0]}
    offs = {k: (0.7 * thr * math.sin(21.0 * t + i), 0.0, 0.9 * thr * math.sin(27.0 * t + 2.0 * i))
            for i, k in enumerate(pa.LEG_KEYS)}
    BR.pin_all_legs(p, offsets=offs)
    if limp > 0.0:
        dead = _from_lab(DEATH_B.pose(DEATH_B.length))
        legs = {b: dead[b] for key in pa.LEG_KEYS for b in BR.legs[key]["names"] if b in dead}
        p = _mix(p, {**p, **legs}, 0.45 * limp)
        # its curled legs no longer hold it up: it settles onto its belly (worked out, not guessed: the body lowered
        # by as far as its lowest point floats, eased in as it goes limp)
        low = _bee_low(p)
        if low > 0.0:
            p["body"]["position"][1] -= low * limp
    return p


def _bee_low(pose):
    return min(q[1] for _bn, cs, _ in _BM.posed(_tuples(pose)) for q in cs)


DANGLE_CURL = 0.8              # hanging, its legs curled in as its own death clip curls them (the cricket's)


def _dangle(p, w):
    """Hanging from the fangs: the legs curled in, the antennae drooping."""
    if w <= 0.0:
        return p
    q = _copy(p)
    dead = _from_lab(DEATH_B.pose(DEATH_B.length))
    for key in pa.LEG_KEYS:
        for b in BR.legs[key]["names"]:
            if b in dead:
                q[b] = {"rotation": _lerp(p[b]["rotation"], dead[b]["rotation"], DANGLE_CURL)}
    for side, sgn in (("l", 1.0), ("r", -1.0)):
        q[f"antenna_{side}1"] = {"rotation": [26.0, sgn * 12.0, 0.0]}
        q[f"antenna_{side}2"] = {"rotation": [18.0, 0.0, 0.0]}
    q["head"] = {"rotation": [12.0, 0.0, 0.0]}
    return _mix(p, q, w)


def beetle_own(t):
    """The beetle's pose on the ground (before the lift is laid on): asleep, woken, bitten, its cases and wing."""
    asleep = _from_lab(IDLE_B.pose(t % IDLE_B.length))
    p = _alert(asleep, _ss(*ALERT, t))
    p = _mix(p, _struggle(t), _ss(T_BITE - 0.02, T_BITE + 0.04, t))
    w = _case_w(t)
    for bone in V["open"]:
        _case(p, bone, w)
    return _wings(p, t)


# --- the spider -----------------------------------------------------------------------------------------------------
def _bite_stage(bpose, lift=(0.0, 0.0, 0.0)):
    q = _BM.world("body", V["bite"], _tuples(bpose))
    w = stage_to_world((0.0, 0.0), 0.0, q, BEE)
    return [w[0] + lift[0], w[1], w[2] + lift[2]]     # (its height is the root's, in the pose)


def _place():
    mid = scd._tips_mid(scd._spider_upper(T_BITE))
    bite = _bite_stage(beetle_own(T_BITE))
    hold = (bite[0] - mid[2] * SPIDER, bite[2])
    r = math.radians(scd.YAW_HOLD)
    start = (hold[0] - math.sin(r) * scd.JUMP * SPIDER, hold[1] + math.cos(r) * scd.JUMP * SPIDER)
    return hold, start


HOLD, START = _place()


def spider_root(t):
    u = _ss(T_JUMP, T_BITE, t)
    yaw = scd.YAW_START + (scd.YAW_HOLD - scd.YAW_START) * u
    return (START[0] + (HOLD[0] - START[0]) * u, START[1] + (HOLD[1] - START[1]) * u, yaw)


START_FEET = {k: stage_to_world(START, scd.YAW_START, sa.RIG["legs"][k]["foot0"], SPIDER) for k in sa.LEG_KEYS}
LAND_FEET = {k: stage_to_world(HOLD, scd.YAW_HOLD, [a + b for a, b in zip(sa.RIG["legs"][k]["foot0"], SPREAD.get(k, (0, 0, 0)))],
                               SPIDER) for k in sa.LEG_KEYS}
CAGE_FEET = {k: stage_to_world((0.0, 0.0), 0.0, v, BEE) for k, v in CAGE.items()}
HOME_FEET = {k: stage_to_world(HOLD, scd.YAW_HOLD, scd.HOME[k], SPIDER) for k in ("l1", "r1")}


def _upper(t):
    """The spider's body, jaws, fangs and palps: the catch's own, with the palps' flinch at the pop and the body's jolt
    as the beetle bucks, the palps and abdomen a tick behind."""
    p = _copy(scd._spider_upper(t))
    if t <= T_WINGS:
        return p
    flinch = pulse(t, FLINCH[0], 0.05, 0.03, 0.15)
    jolt = pulse(t, POP[0] + 0.02, 0.05, 0.02, 0.18)          # the case kicks up under its front
    jolt_late = pulse(t, POP[0] + 0.07, 0.05, 0.02, 0.18)     # the abdomen, a tick behind
    press = pulse(t, SLAM[0], 0.06, 0.06, 0.2)
    p["body"]["rotation"][0] += -4.0 * jolt + 3.0 * press
    p["body"]["position"][1] += 0.5 * jolt
    p["abdomen"]["rotation"][0] += 4.0 * jolt_late
    for side in ("l", "r"):
        for bn in [k for k in p if k.startswith(f"pedipalp_{side}")]:
            r = p[bn]["rotation"]
            if bn.endswith("1"):
                p[bn]["rotation"] = [r[0] - 10.0 * flinch, r[1], r[2]]
    return p


_FIX = {}


def _fix(t):
    """How far the body moves (spider px: up, back) to keep its fang tips' middle on the bite point; in the lift it
    eases to the cricket catch's own (so it ends in carry_hold's pose)."""
    key = round(t, 5)
    if key not in _FIX:
        u = min(t, LIFT[0])
        root = spider_root(u)
        mid = scd._tips_mid(_upper(u))
        target = world_to_stage((root[0], root[1]), root[2], _bite_stage(beetle_own(u)), SPIDER)
        mine = [0.0, target[1] - mid[1], target[2] - mid[2]]
        theirs = scd._fix(LIFT[0])
        _FIX[key] = _lerp(mine, theirs, _ss(*LIFT, t))
    return _FIX[key]


def _onto(p, t):
    d = _fix(t)
    w = _clamp((t - (T_BITE - 0.08)) / 0.08) ** 2
    pos = p["body"]["position"]
    p["body"]["position"] = [pos[0], pos[1] + d[1] * w, pos[2] + d[2] * w]
    return p


def _pin_stage(key, t):
    """Where leg key's foot holds the wing case at time t (stage px): its point on the case, posed."""
    bone, pt = V["pins"][key]
    return _bite_free(_BM.world(bone, pt, _tuples(beetle_own(t))))


def _bite_free(q):
    return stage_to_world((0.0, 0.0), 0.0, q, BEE)


CAGE_IN = (T_BITE - 0.07, T_BITE + 0.02)   # legs I down round the beetle (the spit's)


def _arc(a, b, f, h):
    w = _lerp(a, b, ease(f))
    w[1] += h * math.sin(math.pi * f)
    return w


def _leg1_target(key, t):
    """Leg I's foot (stage px) from the bite on: on its cage hold, raised, slammed onto the case, held there, then
    stepped to its carry spot in the lift."""
    cage = CAGE_FEET[key]
    if t < RAISE[0]:
        return list(cage)
    if t < SLAM[0]:
        f = _ss(*RAISE, t)
        return [cage[0], cage[1] + 2.4 * SPIDER * f, cage[2]]
    if t < SLAM[1]:
        f = (t - SLAM[0]) / (SLAM[1] - SLAM[0])
        a = [cage[0], cage[1] + 2.4 * SPIDER, cage[2]]
        pin = _pin_stage(key, t)
        w = _lerp(a, pin, f * f)                       # down hard, quickest at the end (the slam)
        return w
    if t < LIFT[0]:
        return _pin_stage(key, t)
    f = _ss(*LIFT, t)
    w = _lerp(_pin_stage(key, LIFT[0]), HOME_FEET[key], f)
    w[1] += 2.0 * SPIDER * math.sin(math.pi * f)
    return w


def _legs(p, t):
    root = spider_root(t)
    local = lambda w: world_to_stage((root[0], root[1]), root[2], w, SPIDER)
    for key in sa.LEG_KEYS:
        if key[1] == "1":
            continue
        up, down = scd.LIFTS[key[1]]
        if t < up:
            w = START_FEET[key]
        elif t < down:
            f = (t - up) / (down - up)
            w = _arc(START_FEET[key], LAND_FEET[key], f, 2.4 * SPIDER)
        else:
            w = LAND_FEET[key]
        sa._solve_leg_ik(p, key, local(w))
    if t < CAGE_IN[0]:
        q = scd._legs(_copy(p), t)
        for key in ("l1", "r1"):
            for bn in sa.RIG["legs"][key]["names"]:
                p[bn] = q[bn]
        return p
    caged = _copy(p)
    for key in ("l1", "r1"):
        sa._solve_leg_ik(caged, key, local(_leg1_target(key, t)))
    if t > CAGE_IN[1]:
        for key in ("l1", "r1"):
            for bn in sa.RIG["legs"][key]["names"]:
                p[bn] = caged[bn]
        return p
    fk = _copy(p)
    scd._front_legs_fk(fk, t)
    lifted = 1.0 - _ss(*CAGE_IN, t)
    for key in ("l1", "r1"):
        for bn in sa.RIG["legs"][key]["names"]:
            p[bn] = {"rotation": _lerp(caged[bn]["rotation"], fk[bn]["rotation"], lifted)}
    return p


_FRAMES = {}


def _gap(p, bpose, root):
    mid = stage_to_world((root[0], root[1]), root[2], scd._tips_mid(p), SPIDER)
    return [a - b for a, b in zip(mid, _bite_stage(bpose))]


def frame(t):
    """(spider pose, beetle pose, the beetle's lift [x, y, z] in stage px) at time t."""
    key = round(t, 5)
    if key in _FRAMES:
        return _FRAMES[key]
    bpose = beetle_own(t)
    root = spider_root(t)
    p = _onto(_upper(t), t)
    lift = [0.0, 0.0, 0.0]
    if t > LIFT[0]:
        now = _gap(p, bpose, root)
        then = _gap(_onto(_upper(LIFT[0]), LIFT[0]), beetle_own(LIFT[0]), spider_root(LIFT[0]))
        lift = [a - b for a, b in zip(now, then)]
        lift[1] = max(0.0, lift[1])
    bpose = _dangle(bpose, _ss(*LIFT, t))
    if lift[1] > 0.0:
        bpose["root"] = {"position": [0.0, lift[1] / BEE, 0.0], "rotation": [0.0, 0.0, 0.0]}
    p = _legs(p, t)
    if t >= LEN - 1e-6:
        p = scd.carry_hold_pose(0.0)
    _FRAMES[key] = (p, bpose, lift)
    return _FRAMES[key]


def spider_pose(t):
    return frame(t)[0]


def taken_pose(t):
    return frame(t)[1]


def beetle_path(t):
    lift = frame(t)[2]
    return (lift[0], lift[2], 0.0)


# --- carried home (the cricket's carry clips; the game draws the beetle at the fang tips from the holds file) --------
def carried_pose(t=0.0):
    """The beetle as it hangs in the spider's jaws (the catch's last frame, its own root on its feet)."""
    c = _copy(frame(LEN)[1])
    c.pop("root", None)
    return c


def _bite_carried():
    return _BM.world("body", V["bite"], _tuples(carried_pose()))


def hang(root, spider_p):
    """Where the carried beetle is drawn: (x, z, yaw, y) on the stage, its bite point on the fang tips' middle, turned
    square across the spider as the cricket is."""
    tips = stage_to_world((root[0], root[1]), root[2], scd._tips_mid(spider_p), SPIDER)
    yaw = root[2] + 90.0
    at = stage_to_world((0.0, 0.0), yaw, _bite_carried(), BEE)
    return (tips[0] - at[0], tips[2] - at[2], yaw, tips[1] - at[1])


# --- the clips ------------------------------------------------------------------------------------------------------
def _keys(length):
    return int(round(length * QUICK_KEYS))


def spider_clip():
    out = clip(LEN, spider_pose, _keys(LEN), loop="hold")
    out["timeline"] = {"0.0": stage_note(LEN, spider_root)}
    return out


def taken_clip():
    out = clip(LEN, taken_pose, _keys(LEN), loop="hold")
    out["timeline"] = {"0.0": stage_note(LEN, beetle_path)}
    return out


def in_fangs_clip():
    return clip(1.0, carried_pose, 2, loop="hold")


def probe(times):
    S = scd._model("king_baboon_spider")
    for t in times:
        p, b, lift = frame(t)
        root = spider_root(t)
        tips = stage_to_world((root[0], root[1]), root[2], scd._tips_mid(p), SPIDER)
        bite = _bite_stage(b, lift)
        low = min(stage_to_world((root[0], root[1]), root[2], q, SPIDER)[1] for _bn, cs, _c in S.posed(_tuples(p)) for q in cs)
        blow = min(q[1] for _bn, cs, _ in _BM.posed(_tuples(b)) for q in cs) * BEE
        feet = ""
        if t >= T_BITE:
            for key in ("l1", "r1"):
                tip = min((stage_to_world((root[0], root[1]), root[2], q, SPIDER) for bn, cs, _ in S.posed(_tuples(p))
                           if bn == f"leg_{key}_tarsus" for q in cs), key=lambda q: q[1])
                feet += f" {key}-hold {math.dist(tip, _leg1_target(key, t)) / SPIDER:4.2f}"
        print(f"t {t:4.2f} root {root[0]:6.2f} {root[1]:6.2f} yaw {root[2]:6.1f} | tips-bite {math.dist(tips, bite):5.2f} "
              f"| spider lowest {low:5.2f} | beetle lowest {blow:5.2f} | case {_case_w(t):4.2f} |{feet}")


def _main():
    cmd = sys.argv[1] if len(sys.argv) > 1 else "probe"
    if cmd == "page":
        page()
    elif cmd == "page_version":
        page_version(sys.argv[2])
    elif cmd == "cuts":
        cuts(step=float(sys.argv[2]) if len(sys.argv) > 2 else 1.0 / 80.0)
    elif cmd == "probe":
        probe([float(a) for a in sys.argv[2:]] or [0.0, 0.8, 1.0, 1.1, 1.2, 1.3, 1.34, 1.4, 1.5, 1.6, 2.0, 2.9, 3.6, 3.8,
                                                  4.0, 4.2, 4.4])


# --- the page -------------------------------------------------------------------------------------------------------
BEATS = [
    {"t": 0.62, "name": "Ready", "say": "The cricket catch's own wind-up, unchanged: front up, fangs unfolded, dead still.",
     "ref": "Your OK of the cricket catch (2026-12-03)."},
    {"t": 0.72, "name": "It wakes", "say": "The sleeping beetle lifts its head and fans its antennae: it felt something.",
     "ref": "My pick, as the cricket stops chewing."},
    {"t": T_BITE, "name": "The bite", "say": "The pounce lands: legs I round the beetle like a cage, the fangs in its "
     "near side.", "ref": "The catch's own pounce (4 ticks, the real strike's speed)."},
    {"t": 1.16, "name": "It braces", "say": "Its tell, 2 ticks: it pushes down and tips its nose up, as its own take-off "
     "starts.", "ref": "The slow-motion dung beetle braces on its legs before its wing cases open (YouTube y2owjAJ5hho, "
     "6 s)."},
    {"t": 1.30, "name": "Wings!", "say": "The wing case pops up past half open and the hind wing slides out from under "
     "its edge (a sound here in the game). The spider's palps flinch a tick later and its front legs come up.",
     "ref": "The dung beetle's cases rise in about 4 game ticks and its wings slide out as they rise (y2owjAJ5hho, 6.0 "
     "to 7.6 s, read as 8 times slowed)."},
    {"t": 1.40, "name": "Pinned", "say": "Legs I slam down onto the case (3 ticks), pressing it down past half open; "
     "the spider's body jolts, its palps and abdomen a tick behind.", "ref": "No video of a spider pinning a beetle's "
     "wing cases was found: made at the real strike's speed."},
    {"t": 1.58, "name": "Held half open", "say": "The case settles half open under the front legs' feet: the key pose.",
     "ref": "Your call: which looks right, the two buttons above."},
    {"t": 2.05, "name": "Buzzing", "say": "The hind wing buzzes in bursts (1.45, 1.95, 2.40, 2.72 s), each weaker and "
     "shorter, the case trembling under the spider's feet; the jaws squeeze.", "ref": "Pet tarantulas holding June "
     "beetles: the beetle's legs wave, it never gets free (YouTube ZujIculhNps)."},
    {"t": 3.40, "name": "Limp", "say": "The wing folds back in and the case sags to a crack open; its legs curl.",
     "ref": "A dead beetle's cases often stay a little open."},
    {"t": 4.20, "name": "The lift", "say": "Its front legs step off the case to its carry spots and it lifts the beetle "
     "in its fangs: the cricket catch's own lift, ending in its carry pose.", "ref": "Tarantulas carry prey home in "
     "their jaws."},
    {"t": 4.90, "name": "Carrying", "say": "Standing with the beetle in its fangs (the cricket's carry_hold); it walks "
     "home and down its burrow with the cricket's clips.", "ref": ""},
]
AFTER = 1.6


def page_version(out):
    """This version's clips and tracks into a file, for the page."""
    S = json.loads(SPIDER_FILE.read_text(encoding="utf-8"))["animations"]
    hold = scd.carry_hold_pose
    end = spider_root(LEN)
    rows = []
    for k in range(round(scd.HOLD_LEN * 20) + 1):
        x, z, yaw, y = hang(end, hold(k / 20.0))
        rows.append([x, z, yaw, y])
    data = {"name": V["name"], "spider": spider_clip(), "beetle": taken_clip(), "in_fangs": in_fangs_clip(),
            "track_a": [list(spider_root(i / 20.0)) for i in range(round(LEN * 20) + 1)],
            "track_b": [list(beetle_path(i / 20.0)) + [frame(i / 20.0)[2][1]] for i in range(round(LEN * 20) + 1)],
            "track_c": rows}
    for r in data["track_b"]:
        r[3] = 0.0          # the beetle's height is its root's, in its pose
    Path(out).write_text(json.dumps(data), encoding="utf-8")


def page():
    import tempfile
    import viewer_page
    from fang_compare import look
    S = json.loads(SPIDER_FILE.read_text(encoding="utf-8"))["animations"]
    B = json.loads(BEETLE_FILE.read_text(encoding="utf-8"))["animations"]
    versions = {}
    for k in VERSIONS:
        with tempfile.TemporaryDirectory() as d:
            out = Path(d) / "v.json"
            subprocess.run([sys.executable, str(Path(__file__)), "page_version", str(out)],
                           env=dict(os.environ, BEETLE_PIN=k), check=True)
            versions[k] = json.loads(out.read_text(encoding="utf-8"))
    data = {
        "spider": {"look": look("king_baboon_spider"), "scale": SPIDER,
                   "clips": {"idle": S["idle"], "carry_hold": S["carry_hold"]}},
        "beetle": {"look": look("sun_beetle"), "scale": BEE, "clips": {"idle": B["idle"]}},
        "versions": versions, "first": "far", "len": LEN, "after": AFTER, "beats": BEATS,
    }
    viewer_page.build("spider_beetle.template.html", data, ROOT / "references/spider_beetle_viewer.html")


ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
SPIDER_FILE = ASSETS / "animations/entity/king_baboon_spider.animation.json"
BEETLE_FILE = ASSETS / "animations/entity/sun_beetle.animation.json"
PLAN_FILE = ASSETS / "body_plans/king_baboon_spider.json"
HOLD_FILE = ASSETS / "holds/king_baboon_spider.json"



def _depth(q, corners):
    """How deep point q is inside a box (its 8 corners), in the corners' units; 0 if outside."""
    o = corners[0]
    best = None
    for i in (4, 2, 1):
        a = [c - w for c, w in zip(corners[i], o)]
        ln = math.sqrt(sum(v * v for v in a))
        if ln < 1e-9:
            return 0.0
        f = sum((x - w) * v for x, w, v in zip(q, o, a)) / (ln * ln)
        if not 0.0 < f < 1.0:
            return 0.0
        d = min(f, 1.0 - f) * ln
        best = d if best is None else min(best, d)
    return best


def _samples(pts):
    """A box's corners, its middle and its edges' middles."""
    mid = [sum(v) / 8.0 for v in zip(*pts)]
    edges = [[(a + b) / 2.0 for a, b in zip(pts[i], pts[j])] for i in range(8) for j in range(i + 1, 8)
             if bin(i ^ j).count("1") == 1]
    return pts + [mid] + edges


def _aabb(pts):
    return [min(q[i] for q in pts) for i in range(3)], [max(q[i] for q in pts) for i in range(3)]


def _meet(a, b):
    return all(a[0][i] <= b[1][i] and b[0][i] <= a[1][i] for i in range(3))


SOFT_S = ("fang",)             # in it on purpose


def cuts(step=1.0 / 80.0, t0=T_BITE - 0.05, t1=LEN, show=0.1):
    """How deep the two cut each other (stage px): each spider part's points inside the beetle's parts and each case and
    wing's points inside the spider's; the worst per pair of parts, those over show listed. Returns the worst."""
    S = scd._model("king_baboon_spider")
    worst = {}
    t = t0
    while t <= t1 + 1e-9:
        p, b, _lift = frame(t)
        root = spider_root(t)
        x, z, _ = beetle_path(t)
        bb = [(bn, [stage_to_world((x, z), 0.0, q, BEE) for q in cs]) for bn, cs, _ in _BM.posed(_tuples(b))
              if bn.startswith(("body", "head", "elytron", "wing_"))]
        sp = [(bn, [stage_to_world((root[0], root[1]), root[2], q, SPIDER) for q in cs])
              for bn, cs, _ in S.posed(_tuples(p)) if not bn.startswith(SOFT_S)]
        ab = {bn: _aabb(box) for bn, box in bb}
        asp = {bn: _aabb(pts) for bn, pts in sp}
        for sbn, pts in sp:
            for bbn, box in bb:
                if bbn.startswith("wing_") and bbn[5] not in V["wing"]:
                    continue                   # a folded wing, hidden under its case
                if not _meet(asp[sbn], ab[bbn]):
                    continue
                d = max(_depth(q, box) for q in _samples(pts))
                if d > worst.get((sbn, bbn), (0.0, 0.0))[0]:
                    worst[(sbn, bbn)] = (d, round(t, 4))
        for bbn, box in bb:
            if not bbn.startswith(("elytron", "wing_")) or (bbn.startswith("wing_") and bbn[5] not in V["wing"]):
                continue
            for sbn, pts in sp:
                if not _meet(asp[sbn], ab[bbn]):
                    continue
                d = max(_depth(q, pts) for q in _samples(box))
                if d > worst.get((bbn, sbn), (0.0, 0.0))[0]:
                    worst[(bbn, sbn)] = (d, round(t, 4))
        t += step
    rows = sorted(worst.items(), key=lambda kv: -kv[1][0])
    for k, v in rows:
        if v[0] > show:
            print(f"  {k[0]:20s} in {k[1]:20s}: {v[0]:5.2f} stage px ({v[0] / SPIDER:4.1f} spider px) at {v[1]:.3f}")
    print(f"  worst {rows[0][1][0] if rows else 0.0:.2f} stage px; {sum(1 for _k, v in rows if v[0] > show)} pairs over {show}")
    return rows


if __name__ == "__main__":
    _main()
