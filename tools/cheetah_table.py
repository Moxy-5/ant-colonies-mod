"""The cheetah at its kill: where it lies against the impala's body, and what is wrong with a pose there (2026-12-22).

The impala's body is Neon's (remains_impala_meaty and _female_meaty, tools/prey_carcasses.js), lying as the game draws it:
its legs to its own right, its back to its own left. The cheetah lies behind its rump, a little round to its back, and eats
the haunch: AT is where the body's middle is from the cheetah's (stage px: sixteenths of a block, the cheetah facing -z),
YAW the body's heading against the cheetah's (degrees, + to the right). The game's number is the same place seen from the body
(docs/plans/cheetah.md, "The meal's place").
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import clip_check as cc  # noqa: E402
from coat_film import Actor, Stage, as_lab  # noqa: E402

SIZE = 0.9                       # the cheetah as the game draws it
AT, YAW = (-2.5, -22.5), -22.0
# what the cheetah peels first from there (the game takes the piece nearest its mouth): the body after so many bites
BITTEN = ['piece_hide_haunch', 'piece_meat_haunch', 'piece_meat_leg_hind', 'piece_hide_flank', 'piece_meat_flank', 'piece_tail']


def actors(bites=2, body='remains_impala_meaty'):
    return (Actor('cheetah', size=SIZE),
            Actor(body, at=AT, yaw=YAW, hidden=BITTEN[:bites], label='kill'))


def show(poses, out, cams=('side', 'three'), titles=None, cols=3, black=False, bites=2, near=0.66, size=(560, 380), middle=(0, 1, -12)):
    """A picture sheet of cheetah poses at the kill."""
    with Stage(actors(bites), cams=cams, middle=middle, near=near, size=size, black=black) as s:
        return s.sheet([{'cheetah': p} for p in poses], out, cols=cols, titles=titles)


def show_alone(poses, out, cams=('side', 'three'), titles=None, cols=3, black=False, near=0.6, size=(560, 380), middle=(0, 1, 2)):
    """A picture sheet of cheetah poses with nothing beside it."""
    with Stage((Actor('cheetah', size=SIZE),), cams=cams, middle=middle, near=near, size=size, black=black) as s:
        return s.sheet([{'cheetah': p} for p in poses], out, cols=cols, titles=titles)


_CACHE = {}


def _boxes(actor, pose, bites_hidden=()):
    out = []
    for bn, cs, col in actor.model.posed(as_lab(pose)):
        if bites_hidden and any(n in bites_hidden for n in actor.model.chain(bn)):
            continue
        out.append((bn, [actor.place(q) for q in cs], col))
    return out


def faults(pose, bites=2, body='remains_impala_meaty'):
    """{'ground': parts under the ground (deepest px), 'in_kill': the cheetah's parts in the body, 'kill_in': the body's parts
    in the cheetah, 'mouth': its mouth's place}: the head and jaw a little in the meat is its bite, anything else a fault."""
    key = (bites, body)
    if key not in _CACHE:
        c, k = actors(bites, body)
        _CACHE[key] = (c, _boxes(k, {}, k.hidden))
    c, kill = _CACHE[key]
    mine = _boxes(c, pose)
    ground = {}
    for bn, cs, _ in mine:
        y = min(q[1] for q in cs)
        if y < -0.1:
            ground[bn] = min(ground.get(bn, 0), round(y, 2))
    ba, bb = cc.Boxes(mine), cc.Boxes(kill)
    return {'ground': ground, 'in_kill': _deep(mine, bb), 'kill_in': _deep(kill, ba)}


def _deep(posed, into):
    got = {}
    pts = cc.with_edges_all(posed)
    (x0, y0, z0), (x1, y1, z1) = into.lo, into.hi
    for bn, q in pts:
        if x0 <= q[0] <= x1 and y0 <= q[1] <= y1 and z0 <= q[2] <= z1:
            d = into.depth(q)
            if isinstance(d, tuple):
                d = d[0]
            if d and d > 0.15:
                got[bn] = max(got.get(bn, 0), round(d, 2))
    return got
