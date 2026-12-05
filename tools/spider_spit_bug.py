"""The king baboon spider bites a Picasso shield bug, gets its stink and spits it out: one duet and two after-clips
(2026-12-04, docs/plans/spider-hunt.md, part D and "The rest of the clips" step 3; the user: this one "is going to need
more care"). Made from the cricket catch's maker (tools/spider_cricket_duet.py), whose tell, wind-up and pounce it plays
unchanged up to the bite.

The clip map (every join the same pose, checked by "joins"):
  spider: creep / idle (the catch's seam: idle at 0)  -> duet_spit_bug -> wipe_fangs -> idle (it hunts on)
  bug:    idle (asleep under its plant)               -> duet_spat (ends on its back, flailing) -> right_itself
          (ends in walk_fast's first pose: it scuttles off, then its usual stink_hunker)

The references (read 2026-12-04 in the browser pane, muted, frame by frame by time; both at real speed):
  - "Bold Jumping Spider vs. Brown Marmorated Stink Bug" (YouTube syL9dwfvI1k): the spider holds the bug by a leg; the
    bug sprays (44 s); the cut hides the moment of letting go, then the spider is a body length off and backing away
    fast, about 3 of its lengths in 1.2 s (24 ticks), stops, and stays off; the bug stays put.
  - "Spider vs Stink bug" (YouTube 2btRjdh-IzI): a crevice spider seizes a green stink bug, holds it about 2 s and lets
    it go; the bug walks on unhurt.
  - "Stink Bug Breakdancing" (YouTube yag1TPImXn8): a stink bug on its back on a smooth desk spins and flails for half a
    minute without righting itself: it needs something to grip, so in the game a leg hooks the ground as it rocks.
  No video of the drop itself was found; the jerk is made after the real strike's speed (4 ticks, the catch's
  references) and the real fact that many hunters drop a stink bug at once (fun first: the spider and bug are animals).

The timeline (s; ticks at 20 a second; every number my pick):
  0.00-1.00  the catch's own tell, wind-up, pounce and bite (spider_cricket_duet), onto the bug's near flank
  1.00-1.30  the hold: the bug scrabbles, its antennae thrash; the jaws squeeze once (1.20)
  1.30-1.40  the bug's tell (2 ticks): it goes suddenly still, its antennae and feet stop
  1.40       beat "stink": the puff (a sound and the game's green dust)
  1.40-1.45  the spider's tell (1 tick): the palps flinch
  1.45-1.60  the jerk (3 ticks): its front thrown up and back, the fangs flung open, overshooting, settling to 1.80;
             the palps and abdomen a tick behind the body; legs I let go of the cage and rear
  1.50       the bug let go at the top of the jerk: flung (DROP "fling") or dropped (DROP "drop"), on its back by 1.80
  1.76-2.40  the back-off step: the body a step back at its walk's pace, legs in its walk's two sets of four, each foot
             straight from hold to hold
  2.20-2.55  the fangs fold, last; the duet ends at 2.60 in its idle pose
  wipe_fangs (2.0 s): the front lowered, the jaws wiped left and right on the sand twice, the palps rubbing the fangs
  right_itself (1.1 s): flailing on its back, rocking harder, a leg hooks the ground, rolled over that side onto its feet

python tools/spider_spit_bug.py probe [t ...]   tips, bite, lowest points, at those times
python tools/spider_spit_bug.py page            the key poses page, references/spider_spit_viewer.html (both drops)
python tools/spider_spit_bug.py check           the offline checks (ground, holds, joins), every 1/160 s
python tools/spider_spit_bug.py game            the three bakes into the game's clip files and the duet table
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
import picasso_shield_bug_models as bm  # noqa: E402
import prey_batch1_anims as pa  # noqa: E402
import spider_cricket_duet as scd  # noqa: E402  (its PROPORTION, so its spider size, is this one's)
from model_parts import clip, euler  # noqa: E402
from motion_kit import ease, pulse, stage_note, stage_to_world, world_to_stage  # noqa: E402

_ss, _lerp, _mix, _clamp, _tuples, _from_lab = scd._ss, scd._lerp, scd._mix, scd._clamp, scd._tuples, scd._from_lab
SPIDER = scd.SPIDER            # stage px a spider px
BUG = 0.125                    # stage px a bug px (its drawn size, PicassoShieldBugEntity.MODEL_SCALE)
DROP = os.environ.get("SPIT_DROP", "fling")   # how the bug comes off: "fling" (tossed over) or "drop" (falls, topples)

LEN = 2.6
QUICK_KEYS = 80                # keys a second (the jerk and the flight are fast: the burrow's step 2 lesson)
T_JUMP, T_BITE = scd.T_JUMP, scd.T_BITE
T_SQUEEZE = 1.20
TELL_B = (1.30, 1.40)          # the bug's tell
T_STINK = 1.40
FLINCH = (1.40, 1.45)          # the spider's tell: the palps
JERK = (1.45, 1.60)            # the jerk up, to its overshoot
SETTLE = (1.60, 1.80)
T_LET_GO = 1.50
T_DOWN = 1.80                  # the bug on its back
BACK = (1.76, 2.40)            # the body's step back
SETS = {"a": (1.76, 2.10), "b": (2.06, 2.40)}   # its walk's two sets of four (sa.TETRA_PHASE), each a straight step
SET_OF = {k: ("a" if sa.TETRA_PHASE[k] < 0.25 else "b") for k in sa.LEG_KEYS}
FOLD = (2.20, 2.55)            # the fangs fold, last
HOME = (2.10, 2.55)            # the body eases into its idle pose
STEP_BACK = 6.0                # spider px (a walk's stride is 6.5)
LIFT_H = 2.4                   # a step's foot lift (spider px, its walk's)

BITE_B = (7.2, 7.6, -1.0)      # the bite point on the bug (bug px): its near (left) flank, half way up the shield
CAGE = {"l1": (-11.0, 0.0, -14.0), "r1": (-11.0, 0.0, 15.0)}   # legs I's feet round its head and tail, far side
SPREAD = scd.SPREAD

# --- the bug -------------------------------------------------------------------------------------------------------
bm.WORKSHOP_LOOK = "rich"
BR = pa.SixLegRig(bm.build_bones())
_BCLIPS = lab.load_clips("picasso_shield_bug")
IDLE_B, FAST_B = _BCLIPS["idle"], _BCLIPS["walk_fast"]
_BM = lab.Model("picasso_shield_bug")


def _bug_low(pose, bones=None):
    """The lowest point of the bug (or of the given bones) in a pose (bug px, root position as posed)."""
    return min(q[1] for bn, cs, _ in _BM.posed(_tuples(pose)) if bones is None or bn in bones for q in cs)


def _copy(p):
    return {b: {c: list(v) for c, v in ch.items()} for b, ch in p.items()}


def _flail(p, t, w, fast=1.0):
    """On its back: the legs paddle in the air (each its own phase), the antennae wave; w: how hard."""
    for i, key in enumerate(pa.LEG_KEYS):
        ph = 2.0 * math.pi * (5.5 * fast * t + 0.37 * i)
        BR.set_leg_fk(p, key, w * 20.0 * math.sin(ph), -w * (24.0 + 14.0 * math.sin(ph + 1.1)),
                      w * (38.0 + 14.0 * math.cos(ph)), w * (30.0 + 10.0 * math.sin(ph + 0.6)), body_comp=False)
    for side, sgn, ph in (("l", 1.0, 0.0), ("r", -1.0, 1.9)):
        p[f"antenna_{side}1"]["rotation"] = [-10.0 * w + 18.0 * w * math.sin(9.0 * t + ph), sgn * w * (20.0 + 14.0 * math.sin(7.0 * t + ph)), 0.0]
        p[f"antenna_{side}2"]["rotation"] = [12.0 * w * math.sin(11.0 * t + ph), sgn * 6.0 * w, 0.0]
    p["head"]["rotation"] = [6.0 * w * math.sin(8.0 * t), 5.0 * w * math.sin(6.0 * t + 0.5), 0.0]
    return p


def _rolled(p, roll, x=0.0, lift=0.0, bones=None):
    """The bug turned about its long axis (degrees, - over its right side, away from the spider), shifted x (bug px)
    and set down with its shield's lowest point lift px over the ground."""
    p["root"] = {"rotation": [0.0, 0.0, roll], "position": [x, 0.0, 0.0]}
    low = _bug_low(p, bones)
    p["root"]["position"] = [x, lift - low, 0.0]
    return p


def _scrabble(t):
    """In the spider's grip: pressed down, the feet scrabbling, the antennae thrashing (the cricket's struggle, lighter);
    its tell before the stink is a sudden stillness (TELL_B), then the thrashing again. (2026-12-04: a press down as the
    tell put its knees into its body after two tries, a lighter press and splayed feet; the press is gone.)"""
    thr = _ss(T_BITE - 0.02, T_BITE + 0.06, t)
    still = _ss(*TELL_B, t) * (1.0 - _ss(T_STINK, T_STINK + 0.08, t))
    m = thr * (1.0 - still)
    p = BR.empty_pose()
    p["body"]["position"] = [0.0, -0.6 * thr, 0.0]
    p["body"]["rotation"] = [2.0 * m * math.sin(17.0 * t), 0.0, -6.0 * thr]   # tips toward the spider
    p["head"]["rotation"] = [8.0 * m * math.sin(21.0 * t), 6.0 * m * math.sin(13.0 * t), 0.0]
    for side, sgn, ph in (("l", 1.0, 0.0), ("r", -1.0, 1.7)):
        p[f"antenna_{side}1"]["rotation"] = [-8.0 + 22.0 * m * math.sin(14.0 * t + ph), sgn * (16.0 + 18.0 * m * math.sin(11.0 * t + ph)), 0.0]
        p[f"antenna_{side}2"]["rotation"] = [10.0 * m * math.sin(15.0 * t + ph), sgn * 6.0, 0.0]
    offs = {k: (0.8 * m * math.sin(23.0 * t + i), 0.0, 1.0 * m * math.sin(29.0 * t + 2.0 * i))
            for i, k in enumerate(pa.LEG_KEYS)}
    BR.pin_all_legs(p, offsets=offs)
    return p


def _bug_held(t):
    """The bug's own pose before it is let go (root on the ground)."""
    asleep = _from_lab(IDLE_B.pose(t % IDLE_B.length))
    return _mix(asleep, _scrabble(t), _ss(T_BITE - 0.02, T_BITE + 0.04, t))


# The flight. Its sideways travel and its half turn go in the duet's stage track (bug_path), so the clip's root carries
# only the flip (its roll about its long axis: the fangs lift its near (left) side, so it tumbles its top away, -), its
# height and one offset: on its back the root lies KX bug px to its right, which right_itself takes back to 0 as it
# rolls on over its right edge (the shield's middle travels that far), ending in walk_fast's first pose. It turns half
# round in the air, so that last roll carries it on away from the spider. The roll goes to -180 in the air and back to
# 0 the other way, so no key ever reads 360 for 0. Keys: (time, roll, travel away in stage px, height of its lowest
# point in bug px).
FLIGHTS = {
    "fling": [(T_LET_GO, 0.0, 0.0, None), (1.62, -110.0, -1.1, 9.0), (1.74, -175.0, -2.2, 0.6), (T_DOWN, -180.0, -2.4, 0.0)],
    "drop": [(T_LET_GO, 0.0, 0.0, None), (1.60, -70.0, -0.35, 0.4), (1.70, -140.0, -0.8, 0.8), (T_DOWN, -180.0, -1.0, 0.0)],
}
KX = 12.0                      # bug px its middle travels rolling over its edge (my pick: about two thirds its width)
SPIN = 180.0                   # it turns half round as it tumbles (my pick), so it rolls over away from the spider


def _carry_on(t, carried):
    """After the let-go, the fangs' own move carried on and faded out over CARRY_ON s (bug px): the bug leaves the fangs
    at their speed instead of stopping dead (2026-12-04: its legs jumped 3.4 px in a tick at the let-go)."""
    if not carried or t <= T_LET_GO:
        return [0.0, 0.0, 0.0]
    c0, c = carried(T_LET_GO), carried(t)
    w = 1.0 - _ss(T_LET_GO, T_LET_GO + CARRY_ON, t)
    return [(a - b) * w for a, b in zip(c, c0)]


CARRY_ON = 0.12


def _flight_at(t):
    """(roll, travel, height or None, how far through the flight 0 to 1) at t (after the let-go)."""
    keys = FLIGHTS[DROP]
    for a, b in zip(keys, keys[1:]):
        if t <= b[0]:
            f = ease((t - a[0]) / (b[0] - a[0]))
            ha = a[3]
            return (a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f, (ha, b[3], f),
                    _ss(T_LET_GO, T_DOWN, t))
    k = keys[-1]
    return k[1], k[2], (k[3], k[3], 1.0), 1.0


def _rock(t):
    """On its back from T_DOWN: the shield rocking after the landing, dying away."""
    if t <= T_DOWN:
        return 0.0
    return 7.0 * math.sin(2.0 * math.pi * 2.2 * (t - T_DOWN)) * math.exp(-(t - T_DOWN) / 0.5)


def bug_pose(t, carried=None):
    """The bug at time t: held, then lifted with the fangs (carried(t): their move in bug px), let go, flying and on its
    back flailing. Its root carries the roll, the height and the offset KX (eased in through the flight)."""
    d = carried(t) if carried else [0.0, 0.0, 0.0]
    if t <= T_LET_GO:
        p = _bug_held(t)
        if d[1] > 0.0:
            p["root"] = {"rotation": [0.0, 0.0, 0.0], "position": [0.0, d[1], 0.0]}
        return p
    roll, _travel, (ha, hb, f), e = _flight_at(t)
    d0 = carried(T_LET_GO) if carried else [0.0, 0.0, 0.0]
    ha = d0[1] if ha is None else ha
    h = 0.0 if t >= T_DOWN else ha + (hb - ha) * f + _carry_on(t, carried)[1]
    if DROP == "fling":   # the landing's little bounce on its shield
        h += 0.8 * pulse(t, T_DOWN, 0.04, 0.0, 0.08)
    p = _mix(_bug_held(T_LET_GO), _flail(BR.empty_pose(), t, 1.0), _ss(T_LET_GO, T_LET_GO + 0.12, t))
    return _rolled(p, roll + _rock(t), -KX * e, h)


def bug_path(t, carried=None):
    """(x, z, yaw) of the bug on the stage: carried with the fangs, then flung or dropped, turning half round; less
    the root's offset (KX), so the bug is drawn where it flies."""
    if t <= T_LET_GO:
        d = carried(t) if carried else [0.0, 0.0, 0.0]
        return (d[0] * BUG, d[2] * BUG, 0.0)
    d0 = carried(T_LET_GO) if carried else [0.0, 0.0, 0.0]
    _roll, travel, _h, e = _flight_at(t)
    yaw = SPIN * e
    left = (math.cos(math.radians(yaw)), math.sin(math.radians(yaw)))
    off = -KX * e * BUG
    on = _carry_on(t, carried)
    return ((d0[0] + on[0]) * BUG + travel - left[0] * off, (d0[2] + on[2]) * BUG - left[1] * off, yaw)


# --- the spider -----------------------------------------------------------------------------------------------------
PALP_IN = 0.15                 # s the palps take from the bite's pose into the hold (my pick)


def _upper(t):
    """The spider's body, jaws, fangs and palps (no legs yet), before its body is moved onto the bite: the catch's own
    up to the bite, then held, the squeeze, the flinch, the jerk, the settle, the fangs folding, its idle at the end."""
    if t <= T_BITE:
        return scd._spider_upper(t)
    p = _copy(scd._spider_upper(T_BITE))
    sq = pulse(t, T_SQUEEZE - 0.05, 0.08, 0.06, 0.16)
    flinch = pulse(t, FLINCH[0], 0.05, 0.05, 0.2)
    # the jerk: 0 to its overshoot (1.15) at 1.60, settling to 1 by 1.80 (the body); the palps and abdomen a tick behind
    def jerk(dt=0.0):
        u = t - dt
        if u <= JERK[0]:
            return 0.0
        if u <= JERK[1]:
            return 1.15 * ease((u - JERK[0]) / (JERK[1] - JERK[0]))
        return 1.15 - 0.15 * _ss(*SETTLE, u)
    j, jl = jerk(), jerk(0.05)
    calm = _ss(*HOME, t)
    fold = _ss(*FOLD, t)
    b, a = p["body"], p["abdomen"]
    b["rotation"][0] += 2.0 * sq - 30.0 * j          # front thrown up
    b["position"][1] += 4.2 * j
    b["position"][2] += 2.6 * j
    a["rotation"][0] += 5.0 * sq + 24.0 * jl
    out = _ss(JERK[0], JERK[0] + 0.05, t) * (1.0 - fold)   # the fangs flung wide open, then folded last
    for side, sgn in (("left", 1.0), ("right", -1.0)):
        p[f"chelicera_{side}"]["rotation"] = _lerp(p[f"chelicera_{side}"]["rotation"], [-24.0, -sgn * 12.0, 0.0], out)
        p[f"fang_{side}"]["rotation"] = _lerp(p[f"fang_{side}"]["rotation"], [-70.0, -sgn * 6.0, -sgn * 8.0], out)
        p[f"fang_{side}"]["rotation"] = _lerp(p[f"fang_{side}"]["rotation"], [0.0, 0.0, 0.0], fold)
        p[f"chelicera_{side}"]["rotation"] = _lerp(p[f"chelicera_{side}"]["rotation"], [0.0, 0.0, 0.0], fold)
    bite = _copy(p)
    into = _ss(T_BITE, T_BITE + PALP_IN, t)
    for side in ("l", "r"):
        # the palps: from the bite's own pose eased into the hold, a flinch, then flung up and out a tick behind
        # (2026-12-04: set straight to the hold, they snapped 133 degrees in a tick at the bite)
        sa._set_palp_fk(p, side, 8.0 - 14.0 * jl + 3.0 * flinch, 10.0 + 9.0 * flinch + 46.0 * jl,
                        -12.0 - 10.0 * flinch - 6.0 * jl)
        for bn in [k for k in p if k.startswith(f"pedipalp_{side}")]:
            p[bn] = dict(p[bn], rotation=_lerp(bite[bn]["rotation"], p[bn]["rotation"], into))
    idle = sa._pose_idle(0.0)
    keep = {k: v for k, v in p.items() if k in idle}
    return _mix(keep, {k: idle[k] for k in keep}, calm)


# where it stands: its fang tips' middle over the bite point at the bite, its pounce from JUMP behind
def _bite_stage(bpose):
    q = _BM.world("body", BITE_B, _tuples(bpose))
    return stage_to_world((0.0, 0.0), 0.0, q, BUG)


def _place():
    mid = scd._tips_mid(scd._spider_upper(T_BITE))
    bite = _bite_stage(_bug_held(T_BITE))
    hold = (bite[0] - mid[2] * SPIDER, bite[2])
    r = math.radians(scd.YAW_HOLD)
    start = (hold[0] - math.sin(r) * scd.JUMP * SPIDER, hold[1] + math.cos(r) * scd.JUMP * SPIDER)
    return hold, start


HOLD, START = _place()
_r = math.radians(scd.YAW_HOLD)
BACKED = (HOLD[0] - math.sin(_r) * STEP_BACK * SPIDER, HOLD[1] + math.cos(_r) * STEP_BACK * SPIDER)


def spider_root(t):
    u = _ss(T_JUMP, T_BITE, t)
    yaw = scd.YAW_START + (scd.YAW_HOLD - scd.YAW_START) * u
    x, z = START[0] + (HOLD[0] - START[0]) * u, START[1] + (HOLD[1] - START[1]) * u
    v = _ss(*BACK, t)
    return (x + (BACKED[0] - HOLD[0]) * v, z + (BACKED[1] - HOLD[1]) * v, yaw)


START_FEET = {k: stage_to_world(START, scd.YAW_START, sa.RIG["legs"][k]["foot0"], SPIDER) for k in sa.LEG_KEYS}
LAND_FEET = {k: stage_to_world(HOLD, scd.YAW_HOLD, [a + b for a, b in zip(sa.RIG["legs"][k]["foot0"], SPREAD.get(k, (0, 0, 0)))],
                               SPIDER) for k in sa.LEG_KEYS}
BACK_FEET = {k: stage_to_world(BACKED, scd.YAW_HOLD, sa.RIG["legs"][k]["foot0"], SPIDER) for k in sa.LEG_KEYS}
CAGE_FEET = {k: stage_to_world((0.0, 0.0), 0.0, v, BUG) for k, v in CAGE.items()}

_FIX = {}


def _fix(t):
    """How far the body moves (spider px: up, back) to keep its fang tips' middle on the bite point, while it holds."""
    t = min(t, T_STINK)
    key = round(t, 5)
    if key not in _FIX:
        root = spider_root(t)
        mid = scd._tips_mid(_upper(t))
        target = world_to_stage((root[0], root[1]), root[2], _bite_stage(_bug_held(t)), SPIDER)
        _FIX[key] = [0.0, target[1] - mid[1], target[2] - mid[2]]
    return _FIX[key]


def _onto(p, t):
    d = _fix(t)
    w = _clamp((t - (T_BITE - 0.08)) / 0.08) ** 2 * (1.0 - _ss(*HOME, t))
    pos = p["body"]["position"]
    p["body"]["position"] = [pos[0], pos[1] + d[1] * w, pos[2] + d[2] * w]
    return p


def _step(a, b, t, span):
    """A foot straight from hold a to hold b over span, lifted in an arc."""
    if t <= span[0]:
        return list(a)
    if t >= span[1]:
        return list(b)
    f = (t - span[0]) / (span[1] - span[0])
    w = _lerp(a, b, ease(f))
    w[1] += LIFT_H * SPIDER * math.sin(math.pi * f)
    return w


CAGE_IN = (T_BITE - 0.07, T_BITE + 0.02)   # legs I down round the bug (my pick)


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
            w = _lerp(START_FEET[key], LAND_FEET[key], ease(f))
            w[1] += 2.4 * SPIDER * math.sin(math.pi * f)
        else:
            w = _step(LAND_FEET[key], BACK_FEET[key], t, SETS[SET_OF[key]])
        sa._solve_leg_ik(p, key, local(w))
    # legs I: the catch's own up to the bite, round the bug, reared in the jerk, then stepped down onto their new holds
    caged = _copy(p)
    for key in ("l1", "r1"):
        sa._solve_leg_ik(caged, key, local(CAGE_FEET[key]))
    # the catch's own legs I (scd._legs) up to the last ticks before the bite, then down round the bug, not the cricket,
    # over CAGE_IN (2026-12-04: in 0.04 s their tips jumped 3.6 px in a tick at the big size)
    if t < CAGE_IN[0]:
        q = scd._legs(_copy(p), t)
        for key in ("l1", "r1"):
            for bn in sa.RIG["legs"][key]["names"]:
                p[bn] = q[bn]
        return p
    fk = _copy(p)
    scd._front_legs_fk(fk, min(t, T_BITE))
    lifted = 1.0 - _ss(*CAGE_IN, t)
    for key in ("l1", "r1"):
        for bn in sa.RIG["legs"][key]["names"]:
            caged[bn] = {"rotation": _lerp(caged[bn]["rotation"], fk[bn]["rotation"], lifted)}
    if t <= CAGE_IN[1]:
        for key in ("l1", "r1"):
            for bn in sa.RIG["legs"][key]["names"]:
                p[bn] = caged[bn]
        return p
    rear = _copy(p)
    for key in ("l1", "r1"):
        sa._set_leg_fk_radial(rear, key, 14.0, 46.0, 20.0, 18.0, body_comp=False)
    down = _copy(p)
    for key in ("l1", "r1"):
        span = SETS[SET_OF[key]]
        # from where the reared foot is to its hold: the step's start is the reared pose's foot, held in the world
        sa._solve_leg_ik(down, key, local(BACK_FEET[key]))
    up = _ss(JERK[0], JERK[0] + 0.08, t)
    for key in ("l1", "r1"):
        span = SETS[SET_OF[key]]
        land = _ss(span[0], span[1], t)
        for bn in sa.RIG["legs"][key]["names"]:
            r = _lerp(caged[bn]["rotation"], rear[bn]["rotation"], up)
            p[bn] = {"rotation": _lerp(r, down[bn]["rotation"], land)}
    return p


_FRAMES = {}


def _release_h(t):
    """How far the fangs have carried the bug (bug px, [x, y, z] in its own frame): the tips' move since the stink."""
    if t <= T_STINK:
        return [0.0, 0.0, 0.0]
    root0, root = spider_root(T_STINK), spider_root(t)
    m0 = stage_to_world((root0[0], root0[1]), root0[2], scd._tips_mid(_onto(_upper(T_STINK), T_STINK)), SPIDER)
    m1 = stage_to_world((root[0], root[1]), root[2], scd._tips_mid(_onto(_upper(t), t)), SPIDER)
    d = [(a - b) / BUG for a, b in zip(m1, m0)]
    d[1] = max(0.0, d[1])
    return d


ABD_CLEAR = 0.2                # spider px the abdomen keeps over the sand as the front is thrown up


def _abd_low(p):
    return min(pt[1] for bn, cs, _ in scd._model("king_baboon_spider").posed(_tuples(p))
               if bn.startswith(("abdomen", "spinneret")) for pt in cs)


def _abd_clear(p):
    """The abdomen lifted just enough to keep ABD_CLEAR over the sand as the front is thrown up and the abdomen trails a
    tick behind (2026-12-04: at the big size it went 0.5 px in; worked out, not a third guess at the jerk's numbers)."""
    if _abd_low(p) >= ABD_CLEAR:
        return p
    rot = p["abdomen"]["rotation"]
    lift = lambda d: dict(p, abdomen=dict(p["abdomen"], rotation=[rot[0] + d] + list(rot[1:])))
    lo, hi = 0.0, 40.0
    for _ in range(14):
        mid = (lo + hi) / 2.0
        lo, hi = (lo, mid) if _abd_low(lift(mid)) >= ABD_CLEAR else (mid, hi)
    return lift(hi)


def frame(t):
    key = round(t, 5)
    if key not in _FRAMES:
        p = _legs(_onto(_upper(t), t), t)
        if JERK[0] - 0.05 <= t <= HOME[1]:
            p = _abd_clear(p)
        if t >= LEN - 1e-6:
            p = sa._pose_idle(0.0)
        _FRAMES[key] = (p, bug_pose(t, _release_h))
    return _FRAMES[key]


def spider_pose(t):
    return frame(t)[0]


def spat_pose(t):
    return frame(t)[1]


def path_b(t):
    return bug_path(t, _release_h)


# --- the after-clips ------------------------------------------------------------------------------------------------
WIPE_LEN = 2.0


def wipe_pose(t):
    """wipe_fangs: from its idle pose to its idle pose, the feet on their holds throughout."""
    down = _ss(0.0, 0.35, t) * (1.0 - _ss(1.45, 2.0, t))
    swing = math.sin(2.0 * math.pi * (t - 0.35) / 0.55) * _ss(0.30, 0.45, t) * (1.0 - _ss(1.30, 1.50, t))
    p = sa._pose_idle(0.0)
    p["body"]["rotation"] = [p["body"]["rotation"][0] + 13.0 * down, p["body"]["rotation"][1] + 8.0 * swing,
                             p["body"]["rotation"][2] - 3.0 * swing]
    p["body"]["position"] = [p["body"]["position"][0], p["body"]["position"][1] - 1.1 * down,
                             p["body"]["position"][2] - 0.8 * down]
    p["abdomen"]["rotation"] = [p["abdomen"]["rotation"][0] - 6.0 * down, -3.0 * swing, 0.0]
    for side, sgn in (("left", 1.0), ("right", -1.0)):
        c = p[f"chelicera_{side}"]["rotation"]
        p[f"chelicera_{side}"]["rotation"] = [c[0] + 14.0 * down, c[1] - sgn * 3.0 * swing * down, c[2]]
    for side, ph in (("l", 0.0), ("r", math.pi)):
        rub = max(0.0, math.sin(2.0 * math.pi * (t - 0.35) / 0.55 * 2.0 + ph)) * down
        yaw, bend = 6.0 * down + 16.0 * rub, 4.0 * down + 10.0 * rub
        # the palp's lift solved (not guessed): its rub's own lift, raised just enough that its tip clears the sand by
        # PALP_CLEAR as the lowered front brings it down (2026-12-04: two guesses left it 3.4 and 2.2 px in the sand)
        lift = 8.0 * down + 10.0 * rub
        sa._set_palp_fk(p, side, yaw, lift, bend)
        if _palp_low(p, side) < PALP_CLEAR:
            lo, hi = lift, lift + 60.0
            for _ in range(18):
                mid = (lo + hi) / 2.0
                sa._set_palp_fk(p, side, yaw, mid, bend)
                lo, hi = (lo, mid) if _palp_low(p, side) >= PALP_CLEAR else (mid, hi)
            sa._set_palp_fk(p, side, yaw, hi, bend)
    p = _mix(p, sa._pose_idle(0.0), _ss(1.85, 2.0, t))
    sa._pin_all_legs(p)
    return p


PALP_CLEAR = 0.2               # spider px a palp's tip keeps over the sand in the wipe


def _palp_low(p, side):
    q = _copy(p)
    sa._pin_all_legs(q)
    return min(pt[1] for bn, cs, _ in scd._model("king_baboon_spider").posed(_tuples(q))
               if bn.startswith(f"pedipalp_{side}") for pt in cs)


RIGHT_LEN = 1.1
BUG_REST = {b["name"]: tuple(b.get("rotation", (0.0, 0.0, 0.0))) for b in BR.bones}


def _near(v, ref, rest):
    """Turn v written the way nearest ref (rest added: 360 degrees on, or its other three numbers), so a blend
    between two poses goes the short way (2026-12-04: the bug's femurs spun 680 degrees in a tick without it)."""
    a = [rest[i] + v[i] for i in range(3)]
    best = None
    for c in (a, [a[0] + 180.0, 180.0 - a[1], a[2] + 180.0]):
        c = [_wrap(c[i], rest[i] + ref[i]) - rest[i] for i in range(3)]
        gap = sum(abs(c[i] - ref[i]) for i in range(3))
        if best is None or gap < best[0]:
            best = (gap, c)
    return best[1]


def _right_roll(t):
    """right_itself's roll (degrees, from -180 on its back to 0): the landing's rocking dying on, two harder rocks, a
    lean onto its right edge, then over that edge onto its feet; and how far over (0 to 1)."""
    tt = LEN + t
    pre = -180.0 + _rock(tt) - 16.0 * math.sin(math.pi * 2.0 * t / 0.4) * _ss(0.0, 0.2, t) * (1.0 - _ss(0.30, 0.40, t))
    lean = 22.0 * _ss(0.28, 0.44, t)
    over = _ss(0.44, 0.84, t)
    return (pre + lean) * (1.0 - over), over


def right_pose(t):
    """right_itself: from the duet's last pose (on its back, flailing) to walk_fast's first. Lying on its shield till
    it goes over, its right legs (the edge's side) swing down and push in its own frame as it rolls, lifted so no foot
    goes into the sand; nearly upright, every foot is set down on its standing hold (the walking solver works only
    near upright: 2026-12-04, two tries planting feet in the roll flipped legs through their hips)."""
    p = _right_base(t)
    for key in ("r1", "r2", "r3"):
        _reach(p, key, _ss(*RIGHT_REACH, t))
        push = _ss(RIGHT_REACH[1], RIGHT_PUSH, t)
        if push > 0.0:
            q = _copy(p)
            BR.set_leg_fk(q, key, 0.0, 10.0, 6.0, 4.0, body_comp=False)
            for bn in BR.legs[key]["names"]:
                p[bn]["rotation"] = _lerp(p[bn]["rotation"], _near(q[bn]["rotation"], p[bn]["rotation"],
                                                                   BUG_REST.get(bn, (0.0, 0.0, 0.0))), push)
    low = _bug_low(p)
    if low < 0.0:                                   # pushed up on its legs
        p["root"]["position"][1] -= low
    reach = _ss(SET_DOWN[0], SET_DOWN[0] + 0.14, t)
    if reach > 0.0:
        down = _ss(*SET_DOWN, t)
        aimed = _copy(p)
        for key in pa.LEG_KEYS:
            f0 = BR.legs[key]["foot0"]
            BR.solve_leg_ik(aimed, key, [f0[0], 4.0 * (1.0 - down), f0[2]])
            for bn in BR.legs[key]["names"]:
                p[bn]["rotation"] = _lerp(p[bn]["rotation"], _near(aimed[bn]["rotation"], p[bn]["rotation"],
                                                                   BUG_REST.get(bn, (0.0, 0.0, 0.0))), reach)
    return _mix(p, _from_lab(FAST_B.pose(0.0)), _ss(0.92, RIGHT_LEN, t))


RIGHT_REACH = (0.28, 0.44)     # the right legs swing down past the shield's edge to the sand
RIGHT_PUSH = 0.66              # then push, straightening, as it goes over
SET_DOWN = (0.70, 0.90)        # nearly upright, every foot set down on its standing hold from 4 px above it


def _reach(p, key, w):
    """A right leg swung from its paddling down toward the sand, past the shield's edge (FK, the body's own frame)."""
    if w <= 0.0:
        return p
    q = _copy(p)
    BR.set_leg_fk(q, key, 0.0, 38.0, 20.0, 12.0, body_comp=False)
    for bn in BR.legs[key]["names"]:
        p[bn]["rotation"] = _lerp(p[bn]["rotation"], _near(q[bn]["rotation"], p[bn]["rotation"],
                                                           BUG_REST.get(bn, (0.0, 0.0, 0.0))), w)
    return p


def _right_base(t):
    tt = LEN + t
    roll, over = _right_roll(t)
    p = _flail(BR.empty_pose(), tt, 1.0 - _ss(0.55, 0.85, t))
    return _rolled(p, roll, -KX * (1.0 - over), 2.8 * over, bones=("body", "head"))



# --- the clips ------------------------------------------------------------------------------------------------------
def _keys(length):
    return int(round(length * QUICK_KEYS))


def spider_clip():
    out = clip(LEN, spider_pose, _keys(LEN), loop="hold")
    out["timeline"] = {"0.0": stage_note(LEN, spider_root)}
    return out


def spat_clip():
    out = clip(LEN, spat_pose, _keys(LEN), loop="hold")
    out["timeline"] = {"0.0": stage_note(LEN, path_b)}
    return out


def wipe_clip():
    return clip(WIPE_LEN, wipe_pose, int(round(WIPE_LEN * 40)), loop="hold")


def right_clip():
    return clip(RIGHT_LEN, right_pose, _keys(RIGHT_LEN), loop="hold")


BEATS = [
    {"t": T_BITE, "name": "The bite", "say": "The cricket catch's own wind-up and pounce, unchanged: it lands with its "
     "front legs round the sleeping bug like a cage and its fangs in the bug's near side.",
     "ref": "The same tell and strike as the cricket catch (its references and your OK of 2026-12-03)."},
    {"t": 1.38, "name": "The bug's tell", "say": "2 ticks: its scrabbling legs and thrashing antennae stop dead, a "
     "sudden stillness.", "ref": "My pick: a tell before the stink so the puff reads."},
    {"t": T_STINK + 0.03, "name": "Stink!", "say": "The puff of stink off its back (pale green dust and a sound in the "
     "game). The spider's palps flinch first, one tick after.",
     "ref": "Shield bugs and stink bugs spray from glands on their sides when grabbed; the jumping spider let go after "
     "the spray (YouTube syL9dwfvI1k, 44 s)."},
    {"t": 1.55, "name": "The jerk", "say": "3 ticks: its front thrown up and back, the fangs flung wide open, the bug "
     "let go at the top (1.50). Its palps and abdomen come a tick behind.",
     "ref": "No video caught the moment of letting go; made at the real strike's speed (4 ticks)."},
    {"t": 1.60, "name": "Overshoot", "say": "The jerk's top, a little past where it settles; legs I reared off the "
     "bug.", "ref": "Overshoot and settle, as every fast move here."},
    {"t": 1.66, "name": "In the air", "say": "Flung: the bug tumbles over in a little arc, turning half round. Or "
     "dropped: it falls off the fangs and topples onto its back.", "ref": "Your pick: the two buttons above."},
    {"t": 1.95, "name": "On its back", "say": "The bug lands on its shield, legs paddling in the air, rocking.",
     "ref": "A stink bug on its back flails and spins (YouTube yag1TPImXn8)."},
    {"t": 2.15, "name": "Backing off", "say": "One step back at its walk's pace: its legs in its walk's two sets of "
     "four, each foot straight from hold to hold. Fangs still open.",
     "ref": "The jumping spider backed away about 3 of its lengths in 1.2 s (YouTube syL9dwfvI1k, 49 s): a game "
     "spider takes one step, then wipes."},
    {"t": LEN, "name": "Settled", "say": "Fangs folded last; it stands in its idle pose (the duet's end).",
     "ref": "The fangs are always last to fold."},
    {"t": LEN + 0.42, "name": "The bug rocks", "say": "Rocking harder on its back, it leans onto its left edge and "
     "its legs on that side reach down and grip.", "ref": "On rough ground a bug rights itself by hooking a leg."},
    {"t": LEN + 0.62, "name": "Wiping / rolling over", "say": "The spider's front down, its jaws dragged left and right "
     "on the sand, its palps rubbing the fangs. The bug rolls over its edge onto its feet.",
     "ref": "Tarantulas clean their fangs with their palps and wipe their mouthparts on the ground after a bad taste."},
    {"t": LEN + 1.10, "name": "On its feet", "say": "The bug is up, in its scuttle's first stride.", "ref": ""},
    {"t": LEN + 1.75, "name": "Scuttling off", "say": "It runs off (its own walk_fast), then hunkers with its stink as "
     "usual. The spider goes on hunting.", "ref": ""},
]
AFTER = 3.6


def page():
    global DROP
    import viewer_page
    from fang_compare import look
    raw = lambda name: json.loads((ROOT / "savanna/src/main/resources/assets/antcolonies/animations/entity" /
                                   f"{name}.animation.json").read_text(encoding="utf-8"))["animations"]
    sclips, bclips = raw("king_baboon_spider"), raw("picasso_shield_bug")
    versions = {}
    for k, name in (("fling", "Flung over"), ("drop", "Dropped, toppling")):
        DROP = k
        _FRAMES.clear()
        versions[k] = {"name": name, "clip": spat_clip(),
                       "track": [list(path_b(i / 20.0)) for i in range(round(LEN * 20) + 1)]}
    DROP = "fling"
    _FRAMES.clear()
    data = {
        "spider": {"look": look("king_baboon_spider"), "scale": SPIDER,
                   "clips": {"idle": sclips["idle"], "duet": spider_clip(), "wipe": wipe_clip()}},
        "bug": {"look": look("picasso_shield_bug"), "scale": BUG,
                "clips": {"idle": bclips["idle"], "walk_fast": bclips["walk_fast"], "stink_hunker": bclips["stink_hunker"],
                          "right": right_clip()}},
        "versions": versions,
        "track_a": [list(spider_root(i / 20.0)) for i in range(round(LEN * 20) + 1)],
        "len": LEN, "after": AFTER, "stink": T_STINK, "beats": BEATS,
        "scuttle": 1.0, "scuttle_speed": 46.0 * BUG / 16.0,
    }
    viewer_page.build("spider_spit.template.html", data, ROOT / "references/spider_spit_viewer.html")


# --- writing the clips: each turn key the short way from the one before (the burrow's short_way, 2026-12-04) ----------
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
SPIDER_FILE = ASSETS / "animations/entity/king_baboon_spider.animation.json"
BUG_FILE = ASSETS / "animations/entity/picasso_shield_bug.animation.json"
PLAN_FILE = ASSETS / "body_plans/king_baboon_spider.json"


def _rest(model):
    geo = json.loads((ASSETS / f"geo/entity/{model}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    return {b["name"]: tuple(b.get("rotation", (0.0, 0.0, 0.0))) for b in geo["bones"]}


def _wrap(v, ref):
    while v - ref > 180.0:
        v -= 360.0
    while v - ref < -180.0:
        v += 360.0
    return v


def short_way(made, rest, seed=None):
    """Each part's turn keys written the way nearest the key before: the same turn written 360 degrees on, or as its
    other three numbers (x and z half a turn on, y mirrored), whichever is nearest; seed: each part's turn as the clip
    before ends, so the join is written in the same numbers."""
    for bone, chans in made["bones"].items():
        frames = chans.get("rotation")
        if not frames:
            continue
        r0 = rest.get(bone, (0.0, 0.0, 0.0))
        prev = (seed or {}).get(bone)
        for k in sorted(frames, key=float):
            v = frames[k]
            if prev is not None:
                a = [r0[i] + v[i] for i in range(3)]
                best = None
                for c in (a, [a[0] + 180.0, 180.0 - a[1], a[2] + 180.0]):
                    c = [_wrap(c[i], r0[i] + prev[i]) - r0[i] for i in range(3)]
                    gap = sum(abs(c[i] - prev[i]) for i in range(3))
                    if best is None or gap < best[0] - 1e-6:
                        best = (gap, c)
                v = [round(x, 3) for x in best[1]]
                frames[k] = v
            prev = v
    return made


def keys(made, end):
    out = {}
    for bone, chans in made["bones"].items():
        frames = chans.get("rotation")
        if frames:
            out[bone] = list(frames[sorted(frames, key=float)[end]])
    return out


def made_clips():
    """This size's clips, written each from the clip before it: the spider's duet from its idle (the catch's seam),
    wipe_fangs from the duet's end; the bug's duet from its idle (asleep), right_itself from the duet's end."""
    files = {n: json.loads(p.read_text(encoding="utf-8"))["animations"] for n, p in (("spider", SPIDER_FILE), ("bug", BUG_FILE))}
    sr, br = _rest("king_baboon_spider"), _rest("picasso_shield_bug")
    duet = short_way(spider_clip(), sr, keys(files["spider"]["idle"], 0))
    wipe = short_way(wipe_clip(), sr, keys(duet, -1))
    spat = short_way(spat_clip(), br, keys(files["bug"]["idle"], 0))
    right = short_way(right_clip(), br, keys(spat, -1))
    return {"spider": {"duet_spit_bug": duet, "wipe_fangs": wipe}, "bug": {"duet_spat": spat, "right_itself": right}}


# --- the offline checks ---------------------------------------------------------------------------------------------
def _turn_gap(a, b, rest):
    """The angle (degrees) between two turns of a part (rest added), as drawn."""
    ma, mb = euler([rest[i] + a[i] for i in range(3)]), euler([rest[i] + b[i] for i in range(3)])
    tr = sum(ma[i][j] * mb[i][j] for i in range(3) for j in range(3))
    return math.degrees(math.acos(max(-1.0, min(1.0, (tr - 1.0) / 2.0))))


def _clip_pose(made, t):
    """A written clip's pose at t, sampled as the game samples it (straight between keys)."""
    out = {}
    for bone, chans in made["bones"].items():
        out[bone] = {}
        for ch, frames in chans.items():
            ks = sorted(frames, key=float)
            ts = [float(k) for k in ks]
            if t <= ts[0]:
                v = frames[ks[0]]
            elif t >= ts[-1]:
                v = frames[ks[-1]]
            else:
                i = max(j for j in range(len(ts)) if ts[j] <= t)
                f = (t - ts[i]) / (ts[i + 1] - ts[i])
                v = [a + (b - a) * f for a, b in zip(frames[ks[i]], frames[ks[i + 1]])]
            out[bone][ch] = list(v)
    return out


def seam(m1, t1, m2, t2, rest):
    p, q = _clip_pose(m1, t1), _clip_pose(m2, t2)
    worst_turn, worst_place = (0.0, ""), (0.0, "")
    for bone in set(p) | set(q):
        a, b = p.get(bone, {}), q.get(bone, {})
        ra, rb = a.get("rotation", [0.0] * 3), b.get("rotation", [0.0] * 3)
        g = _turn_gap(ra, rb, rest.get(bone, (0.0, 0.0, 0.0)))
        if g > worst_turn[0]:
            worst_turn = (g, bone)
        pa_, pb_ = a.get("position", [0.0] * 3), b.get("position", [0.0] * 3)
        d = math.dist(pa_, pb_)
        if d > worst_place[0]:
            worst_place = (d, bone)
    return worst_turn, worst_place


def check():
    """The offline checks at this size, every 1/160 s, from the written clips (as the game plays them)."""
    made = made_clips()
    files = {n: json.loads(p.read_text(encoding="utf-8"))["animations"] for n, p in (("spider", SPIDER_FILE), ("bug", BUG_FILE))}
    sr, br = _rest("king_baboon_spider"), _rest("picasso_shield_bug")
    S, B = made["spider"], made["bug"]
    print(f"size {scd.PROPORTION:g} (spider {SPIDER:.4f} stage px a px)")
    print("  seams (worst part: degrees as drawn, px):")
    for name, args in (("creep -> duet", (files["spider"]["creep"], 0.0, S["duet_spit_bug"], 0.0, sr)),
                       ("idle -> duet", (files["spider"]["idle"], 0.0, S["duet_spit_bug"], 0.0, sr)),
                       ("duet -> wipe_fangs", (S["duet_spit_bug"], LEN, S["wipe_fangs"], 0.0, sr)),
                       ("wipe_fangs -> idle", (S["wipe_fangs"], WIPE_LEN, files["spider"]["idle"], 0.0, sr)),
                       ("bug idle -> duet_spat", (files["bug"]["idle"], 0.0, B["duet_spat"], 0.0, br)),
                       ("duet_spat -> right_itself", (B["duet_spat"], LEN, B["right_itself"], 0.0, br)),
                       ("right_itself -> walk_fast", (B["right_itself"], RIGHT_LEN, files["bug"]["walk_fast"], 0.0, br))):
        (g, gb), (d, db) = seam(*args)
        print(f"    {name:28s} {g:6.3f} deg ({gb})  {d:5.3f} px ({db})")
    step = 1.0 / 160.0
    spider = scd._model("king_baboon_spider")

    def spider_pts(pose, root):
        return [(bn, stage_to_world((root[0], root[1]), root[2], q, SPIDER))
                for bn, cs, _ in spider.posed(_tuples(pose)) for q in cs]
    # the spider: nothing in the ground; planted feet on their holds; the feet's lanes
    low, holds, lanes = (0.0, 0.0, ""), (0.0, 0.0, ""), (99.0, 0.0, "")
    for i in range(int(LEN / step) + 1):
        t = i * step
        pose, root = _clip_pose(S["duet_spit_bug"], t), spider_root(t)
        pts = spider_pts(pose, root)
        y, bn = min((q[1], b) for b, q in pts)
        if y / SPIDER < low[0]:
            low = (y / SPIDER, t, bn)
        feet = {}
        for b, q in pts:
            if b.endswith("tarsus"):
                feet.setdefault(b[4:6], []).append(q)
        tips = {k: min(v, key=lambda q: q[1]) for k, v in feet.items()}
        for key, tip in tips.items():
            if key[1] == "1" and t < T_BITE + 0.02:
                continue
            if T_BITE + 0.02 <= t:
                sp = SETS[SET_OF[key]]
                if key[1] == "1":
                    hold = CAGE_FEET[key] if t < JERK[0] else (BACK_FEET[key] if t >= sp[1] else None)
                else:
                    hold = LAND_FEET[key] if t <= sp[0] else (BACK_FEET[key] if t >= sp[1] else None)
            elif t <= scd.LIFTS[key[1]][0]:
                hold = START_FEET[key]
            else:
                hold = None
            if hold is not None:
                d = math.dist((tip[0], tip[2]), (hold[0], hold[2])) / SPIDER
                if d > holds[0]:
                    holds = (d, t, key)
        ks = sorted(tips)
        for x in range(len(ks)):
            for y_ in range(x + 1, len(ks)):
                d = math.dist((tips[ks[x]][0], tips[ks[x]][2]), (tips[ks[y_]][0], tips[ks[y_]][2])) / SPIDER
                if d < lanes[0]:
                    lanes = (d, t, ks[x] + "/" + ks[y_])
    print(f"  spider duet: lowest {low[0]:6.2f} spider px at {low[1]:.3f} ({low[2]}); planted feet off their holds at "
          f"most {holds[0]:.2f} px ({holds[2]} at {holds[1]:.3f}); nearest two feet {lanes[0]:.1f} px ({lanes[2]} at "
          f"{lanes[1]:.3f})")
    low, holds = (0.0, 0.0, ""), (0.0, 0.0, "")
    rest_feet = None
    for i in range(int(WIPE_LEN / step) + 1):
        t = i * step
        pts = spider_pts(_clip_pose(S["wipe_fangs"], t), (0.0, 0.0, 0.0))
        y, bn = min((q[1], b) for b, q in pts)
        if y / SPIDER < low[0]:
            low = (y / SPIDER, t, bn)
        tips = {}
        for b, q in pts:
            if b.endswith("tarsus") and (b not in tips or q[1] < tips[b][1]):
                tips[b] = q
        rest_feet = rest_feet or tips
        for b, q in tips.items():
            d = math.dist((q[0], q[2]), (rest_feet[b][0], rest_feet[b][2])) / SPIDER
            if d > holds[0]:
                holds = (d, t, b)
    jaw = min(q[1] for b, q in spider_pts(_clip_pose(S["wipe_fangs"], 0.9), (0.0, 0.0, 0.0))
              if b.startswith(("fang", "chelicera"))) / SPIDER
    print(f"  wipe_fangs: lowest {low[0]:6.2f} px at {low[1]:.3f} ({low[2]}); feet off their holds at most "
          f"{holds[0]:.2f} px ({holds[2]}); the jaws over the sand at 0.9 s: {jaw:.2f} px")
    # the bug: nothing in the ground (its own px), in the duet and in right_itself; its gripping feet in the roll
    for name, c, length in (("duet_spat", B["duet_spat"], LEN), ("right_itself", B["right_itself"], RIGHT_LEN)):
        low = (0.0, 0.0, "")
        for i in range(int(length / step) + 1):
            t = i * step
            for bn, cs, _ in _BM.posed(_tuples(_clip_pose(c, t))):
                for q in cs:
                    if q[1] < low[0]:
                        low = (q[1], t, bn)
        print(f"  bug {name}: lowest {low[0]:6.2f} bug px at {low[1]:.3f} ({low[2]})")
    # the spider and the bug apart once it is let go: no spider part inside the bug's shield
    worst = (0, 0.0)
    for i in range(int(LEN / step) + 1):
        t = i * step
        if t < T_LET_GO + 0.02:
            continue
        root = spider_root(t)
        x, z, yaw = path_b(t)
        boxes = [[stage_to_world((x, z), yaw, q, BUG) for q in cs]
                 for bn, cs, _ in _BM.posed(_tuples(_clip_pose(B["duet_spat"], t))) if bn in ("body", "head")]
        n = sum(1 for _b, q in spider_pts(_clip_pose(S["duet_spit_bug"], t), root) for bx in boxes
                if lab.inside_box(q, bx, 0.02))
        worst = max(worst, (n, t))
    print(f"  after the let-go: spider points inside the bug at worst {worst[0]} (at {worst[1]:.2f})")


# --- into the game's files (played at step 5, not yet) --------------------------------------------------------------
BAKES = scd.BAKES             # the catch's three sizes: the spider 1.0, 0.79 and 1.2 times the approved look's


def bake(out):
    made = made_clips()
    if scd.PROPORTION != 1.0:     # wipe_fangs and right_itself are the same at every size (checked: their seams hold)
        del made["spider"]["wipe_fangs"], made["bug"]["right_itself"]
    Path(out).write_text(json.dumps(made), encoding="utf-8")


def duet_spec(suffix, k):
    return {
        "about": (f"The king baboon spider takes a Picasso shield bug asleep under its plant and spits it out "
                  f"(tools/spider_spit_bug.py; the spider {k:g} times the approved look's size against the bug): the "
                  f"catch's own wind-up and pounce, the bite, the bug's stink, the head jerked up and the bug flung "
                  f"off onto its back, a step back. Then the spider wipes its fangs (wipe_fangs) and the bug rights "
                  f"itself (right_itself) and scuttles off."),
        "partner": "picasso_shield_bug",
        "clip_a": f"duet_spit_bug{suffix}", "clip_b": f"duet_spat{suffix}",
        "size_a": round(0.35 * k, 4), "size_b": BUG,
        "arena_radius": round(scd.ARENA * max(1.0, k), 1), "water_ok": False,
        "entry_clip_a": "creep", "entry_clip_b": "idle",
        "exit_clip_a": "wipe_fangs", "exit_clip_b": "right_itself",
        "soft_bones": ["fang_left", "fang_right", "chelicera_left", "chelicera_right", "pedipalp_l1", "pedipalp_l2",
                       "pedipalp_r1", "pedipalp_r2", "leg_l1_tarsus", "leg_r1_tarsus"],
        "beats": [
            {"t": T_JUMP, "name": "pounce", "kind": "event"},
            {"t": T_BITE, "name": "bite", "kind": "event"},
            {"t": T_STINK, "name": "stink", "kind": "event"},
            {"t": T_LET_GO, "name": "let_go", "kind": "event"},
            {"t": T_DOWN, "name": "on_its_back", "kind": "event"},
        ],
    }


def game():
    import tempfile
    spider = json.loads(SPIDER_FILE.read_text(encoding="utf-8"))
    bug = json.loads(BUG_FILE.read_text(encoding="utf-8"))
    plan = json.loads(PLAN_FILE.read_text(encoding="utf-8"))
    for suffix, k in BAKES.items():
        with tempfile.TemporaryDirectory() as d:
            out = Path(d) / "bake.json"
            env = dict(os.environ, SPIDER_DUET_PROPORTION=str(k), SPIT_DROP="fling")
            subprocess.run([sys.executable, str(Path(__file__)), "bake", str(out)], env=env, check=True)
            made = json.loads(out.read_text(encoding="utf-8"))
        for name, c in made["spider"].items():
            spider["animations"][name + suffix if name.startswith("duet") else name] = c
        for name, c in made["bug"].items():
            bug["animations"][name + suffix if name.startswith("duet") else name] = c
        plan["duets"][f"spider_spit_bug{suffix}"] = duet_spec(suffix, k)
        print(f"baked spider_spit_bug{suffix}: the spider {k:g} times the approved look's size")
    for path, data in ((SPIDER_FILE, spider), (BUG_FILE, bug)):
        with open(path, "w", encoding="utf-8", newline="\n") as f:
            json.dump(data, f, indent=1)
    with open(PLAN_FILE, "w", encoding="utf-8", newline="\n") as f:
        json.dump(plan, f, indent=1)
        f.write("\n")
    print("wrote the two clip files and the plan's duets; now: python tools/duets.py write king_baboon_spider")


def probe(times):
    for t in times:
        p, b = frame(t)
        root = spider_root(t)
        tips = stage_to_world((root[0], root[1]), root[2], scd._tips_mid(p), SPIDER)
        bite = _bite_stage(b)
        low = min(stage_to_world((root[0], root[1]), root[2], q, SPIDER)[1]
                  for _bn, cs, _c in scd._model("king_baboon_spider").posed(_tuples(p)) for q in cs)
        blow = min(q[1] for _bn, cs, _ in _BM.posed(_tuples(b)) for q in cs) * BUG
        print(f"t {t:4.2f} root {root[0]:6.2f} {root[1]:6.2f} yaw {root[2]:6.1f} | tips-bite {math.dist(tips, bite):5.2f} "
              f"| spider lowest {low:5.2f} | bug lowest {blow:5.2f} | bug root {b.get('root', {}).get('rotation')}"
              f" {[round(v, 2) for v in b.get('root', {}).get('position', [0, 0, 0])]}")


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "probe"
    if cmd == "page":
        page()
    elif cmd == "check":
        check()
    elif cmd == "bake":
        bake(sys.argv[2])
    elif cmd == "game":
        game()
    elif cmd == "probe":
        probe([float(a) for a in sys.argv[2:]] or [0.0, 0.8, 1.0, 1.2, 1.35, 1.4, 1.45, 1.5, 1.55, 1.6, 1.7, 1.8, 2.0,
                                                  2.2, 2.4, 2.6])
