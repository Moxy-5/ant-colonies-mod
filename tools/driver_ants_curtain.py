"""The living curtain of the driver ants (2026-12-23; docs/plans/driver-ants-game/curtain.md): who hangs where, in which pose,
and how the whole of it moves. It writes one file, which the game and the films both read:

    savanna/src/main/resources/assets/antcolonies/driver_ants/curtain.json

    python tools/driver_ants_curtain.py                  makes the curtain and writes the file
    python tools/driver_ants_curtain.py check            looks the written file over: claws in the air, bodies in each other, order
    python tools/driver_ants_curtain.py poses OUT.png    a picture of every pose, from the back and from the side

How the curtain is made: it GROWS, as a real one does (Schneirla 1971, read in Anderson 2002): ants run down over the others and hook on at
the lower end or on the outside. Each new ant slides inwards against those already there until she touches them, and she only
stays where her claws reach something. So the first n of the list are always a whole curtain, and nobody hangs on one who
comes later.

Two rooms of numbers: "file" is the model file's own (x mirrored, as in the .geo.json), "true" is x turned round, as the game
draws it. A point of a model is at + turn * ((-x, y, z) * unit).
"""
import json
import math
import pickle
import random
import sys
import tempfile
import time
from multiprocessing import Pool
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import motion_kit as mk  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / 'savanna/src/main/resources/assets/antcolonies/driver_ants/curtain.json'
UNIT = {k: v * da.SOLDIER_BLOCKS / da.SOLDIER_UNITS for k, v in da.SIZE.items()}      # blocks in one pixel of the model file
LEGS = da.LEGS
PULL = 0.93                                             # a claw a hand's breadth from its hold still counts as holding (see check)
REACH = 0.99

add = lambda a, b: [a[0] + b[0], a[1] + b[1], a[2] + b[2]]  # noqa: E731
sub = lambda a, b: [a[0] - b[0], a[1] - b[1], a[2] - b[2]]  # noqa: E731
mulv = lambda a, k: [a[0] * k, a[1] * k, a[2] * k]  # noqa: E731
dot = lambda a, b: a[0] * b[0] + a[1] * b[1] + a[2] * b[2]  # noqa: E731
cross, unit, mul, tr, app = da.cross, mk.unit, da.mul, da.tr, da.app


# --- the poses ---------------------------------------------------------------------------------------------------------
class Hanger:
    """One size of ant and her pose kit for hanging. Left is her own left."""

    def __init__(self, size):
        self.size = size
        self.a = da.Ant(size, size=1.0)
        self.parts = {b['name']: b['cubes'] for b in self.a.data()['bones']}
        self.tip = {}
        for k in LEGS:                                  # the end of the last piece of each leg: her claw
            piv = self.a.tip[k]
            cs = [c for q in self.parts[self.bone(k, '_foot')] for c in q['c']]
            far = sorted(cs, key=lambda c: -math.dist(c, piv))[:4]
            self.tip[k] = [sum(c[i] for c in far) / 4 for i in range(3)]

    @staticmethod
    def bone(k, part=''):
        return f'leg_{da.SIDE[k[0]]}{k[1]}{part}'

    def pose(self, claws, up=0.0, slide=(0, 0), pitch=0.0, yaw=0.0, roll=0.0, chest=(0, 0, 0), head=(0, 0, 0), jaws=0.0, waist=(0, 0, 0), belly=(0, 0, 0),
             feelers=((0, 0), (0, 0)), tips=None, breath=0.0, knees=None):
        """claws: {leg: (out, up, forward)}: where the claw is, in her model's pixels: out from her middle line to the leg's own
        side, up from the ground she would stand on, forward from the middle of her chest. knees: {leg: (out, up, forward)}, which way
        the knee bends (else up and out). breath: how far the back of her belly slides out, pixels."""
        a, one = self.a, (1, 1, 1)
        p = a.pose(up=up, slide=slide, pitch=pitch, yaw=yaw, roll=roll, chest=chest, head=head, jaws=jaws, waist=waist, belly=belly, feelers=feelers, tips=tips)
        p['gaster_back'] = (p['gaster_back'][0], (0, 0, breath), one)
        rp = a._turn('thorax', p)
        self.missed = {}
        for k in LEGS:
            s = 1 if k[0] == 'l' else -1
            n = self.bone(k)
            hip0, knee0, foot0, tip0 = a.pivot[n], a.knee[k], a.tip[k], self.tip[k]
            o, u, f = claws[k]
            goal = [s * o, u, -f]
            hip = list(a.model.world('thorax', tuple(hip0), p))
            a0, b0, c0 = sub(knee0, hip0), sub(foot0, knee0), sub(tip0, foot0)
            la, lb, lc = mk.vlen(a0), mk.vlen(b0), mk.vlen(c0)
            way = unit(sub(goal, hip))
            ko, ku, kf = (knees or {}).get(k, (1.0, .45, 0.0))
            pole = [s * ko, ku, -kf]
            # the last piece goes on where the shin points, bent a little to what it holds
            toe = way
            for _ in range(3):
                ankle = sub(goal, mulv(toe, lc))
                knee, foot, miss = mk.two_bone(hip, la, lb, ankle, pole, reach=REACH)
                toe = unit(add(mulv(unit(sub(foot, knee)), .6), mulv(way, .4)))
            if miss > .05:
                self.missed[k] = round(miss, 2)
            n0, n1 = cross(a0, b0), cross(sub(knee, hip), sub(foot, knee))
            r1 = mul(da.frame(sub(knee, hip), n1), tr(da.frame(a0, n0)))
            r2 = mul(da.frame(sub(foot, knee), n1), tr(da.frame(b0, n0)))
            nt = n1 if mk.vlen(cross(toe, n1)) > 1e-6 else n0
            r3 = mul(da.frame(toe, nt), tr(da.frame(c0, cross(a0, b0))))
            p[n] = (da.euler(mul(tr(rp), r1)), (0, 0, 0), one)
            p[n + '_lower'] = (da.euler(mul(tr(r1), r2)), (0, 0, 0), one)
            p[n + '_foot'] = (da.euler(mul(tr(r2), r3)), (0, 0, 0), one)
        return p


def wave(t, T, k=1, at=0.0):
    """A soft wave that fits k times into the loop of T seconds."""
    return math.sin(2 * math.pi * (k * t / T + at))


def bump(t, a, b):
    """0, then up and back to 0 between the seconds a and b."""
    return math.sin(math.pi * (t - a) / (b - a)) ** 2 if a < t < b else 0.0


def ramp(t, a, b):
    return mk.ease(min(1.0, max(0.0, (t - a) / (b - a))))


def feel(t, T, at=0.0, k=2, lift=10, wide=14, base=((8, 8), (8, 8))):
    """Two feelers that sweep, each on a beat of its own; the outer halves come after."""
    l, r = base
    f = ((l[0] + lift * wave(t, T, k, at), l[1] + wide * wave(t, T, k, at + .21)), (r[0] + lift * wave(t, T, k + 1, at + .4), r[1] + wide * wave(t, T, k, at + .63)))
    g = ((l[0] + lift * 1.5 * wave(t, T, k, at - .08), l[1] + wide * wave(t, T, k, at + .13)), (r[0] + lift * 1.5 * wave(t, T, k + 1, at + .32), r[1] + wide * wave(t, T, k, at + .55)))
    return dict(feelers=f, tips=g)


def mixed(a, b, k):
    return tuple(x + (y - x) * k for x, y in zip(a, b))


def grip(t, a, b, home, over):
    """A claw that lets go at a, feels over there, and hooks on again at the old place at b."""
    return mixed(home, over, bump(t, a, b))


UPRIGHT = {k: (.35, 1.0, 0.0) for k in LEGS}              # knees up, as she stands; hanging they lie along her


# Every pose: seconds, frames, which claws hold ("free" ones may be in the air), and what she does at time t. The body lies along her own
# axis; how she hangs in the room (head down, head up, across) is the slot's turn. The back is outwards, the claws reach in and along.
def chain(t, T):                                        # stretched: hind claws hold the one above, front claws the one below
    c = {'l1': (2.2, .6, 9.4), 'r1': (1.6, .3, 10.0), 'l2': (3.3, -.6, -5.4), 'r2': (3.5, -.6, 5.0), 'l3': (1.9, .6, -11.0), 'r3': (1.3, .3, -10.3)}
    c['r2'] = grip(t, 2.6, 3.9, c['r2'], (6.4, 3.0, 8.0))
    b = wave(t, T, 2)
    return dict(claws=c, breath=.14 * b, belly=(3 * b, 2, 0), head=(-4, 3 * wave(t, T, 1), 0), jaws=6, **feel(t, T, .1, 2, 8, 10))


def chain_side(t, T):                                   # the same, bent: one hind leg and one front leg do the holding, the others hook the neighbours
    c = {'l1': (3.0, .2, 8.4), 'r1': (3.6, .2, 6.8), 'l2': (3.1, -.6, -5.6), 'r2': (3.8, -.5, -4.4), 'l3': (.6, .4, -10.8), 'r3': (3.4, .0, -8.2)}
    c['l2'] = grip(t, 4.2, 5.3, c['l2'], (6.6, 3.4, -2.0))
    b = wave(t, T, 2, .3)
    return dict(claws=c, breath=.14 * b, chest=(0, -7, 0), waist=(3, 6, 0), belly=(2 + 3 * b, 12, 0), head=(-6, -12 + 4 * wave(t, T, 1, .2), 5), jaws=8,
                **feel(t, T, .5, 2, 9, 12))


def hug(t, T):                                          # flat on the others, all six claws hooked in close by
    c = {'l1': (2.9, -.8, 7.0), 'r1': (3.3, -.6, 5.6), 'l2': (3.2, -1.0, 4.4), 'r2': (3.4, -1.0, -4.2), 'l3': (2.8, -.6, -7.8), 'r3': (2.4, -.7, -8.6)}
    c['r1'] = grip(t, 1.0, 2.1, c['r1'], (5.8, 3.4, 8.6))
    b = wave(t, T, 2, .1)
    return dict(claws=c, breath=.15 * b, belly=(4 + 3 * b, -4, 0), head=(-10, 6 + 4 * wave(t, T, 1, .4), 0), jaws=4, **feel(t, T, .3, 3, 9, 14, ((-6, 10), (-2, 6))))


def hook(t, T):                                         # legs round the neighbours on both sides, the belly curled in between them
    c = {'l1': (4.2, .0, 6.4), 'r1': (2.4, -.4, 8.0), 'l2': (3.5, -.4, 5.0), 'r2': (3.3, -.8, -5.2), 'l3': (4.0, .4, -7.2), 'r3': (2.2, -.4, -9.2)}
    c['l3'] = grip(t, 3.0, 4.2, c['l3'], (6.6, 3.8, -8.4))
    b = wave(t, T, 2, .6)
    return dict(claws=c, breath=.14 * b, chest=(0, 6, 0), waist=(6, -5, 0), belly=(16 + 3 * b, -12, 0), head=(-4, 14 + 3 * wave(t, T, 1), -4), jaws=10,
                **feel(t, T, .8, 2, 10, 12))


def across(t, T):                                       # lies across two chains, three claws in each
    c = {'l1': (5.0, -.4, 6.8), 'r1': (6.2, -.2, 5.4), 'l2': (7.6, -.6, .2), 'r2': (7.4, -.2, -1.0), 'l3': (6.2, -.5, -5.6), 'r3': (5.2, -.3, -7.2)}
    c['r2'] = grip(t, 3.6, 4.7, c['r2'], (8.0, 3.2, 1.6))
    b = wave(t, T, 2, .45)
    return dict(claws=c, breath=.14 * b, chest=(2, 4, 0), waist=(4, 0, 0), belly=(8 + 3 * b, 5, 0), head=(-8, 5 * wave(t, T, 1, .1), 0), jaws=8, **feel(t, T, .15, 3, 10, 14))


def roof(t, T):                                         # under the roof, hanging by all six, as a fly does
    c = {'l1': (4.6, 0, 6.2), 'r1': (5.0, 0, 5.2), 'l2': (6.4, 0, 1.0), 'r2': (6.0, 0, -.6), 'l3': (4.4, 0, -7.0), 'r3': (5.0, 0, -6.2)}
    c['l1'] = grip(t, 2.0, 3.0, c['l1'], (5.0, 2.6, 7.6))
    b = wave(t, T, 2)
    return dict(claws=c, knees=UPRIGHT, breath=.14 * b, up=.1 * wave(t, T, 1), belly=(3 + 3 * b, 4, 0), head=(-4, 8 * wave(t, T, 1, .2), 0), jaws=6, **feel(t, T, .3, 3, 12, 16))


def reach(t, T):                                        # at the lower edge: hangs by four, one front leg free and feeling for the next one
    c = {'l1': (3.4 + 1.2 * wave(t, T, 1), 1.0 + 2.2 * max(0, wave(t, T, 1, .1)), 9.0 + .8 * wave(t, T, 2, .2)), 'r1': (4.2, .6, 6.2),
         'l2': (3.6, -.4, -5.2), 'r2': (3.8, -.4, -4.6), 'l3': (1.8, .4, -10.8), 'r3': (1.2, .4, -11.0)}
    b = wave(t, T, 2, .2)
    return dict(claws=c, breath=.14 * b, chest=(5 + 3 * wave(t, T, 1, .3), 4 * wave(t, T, 1), 0), belly=(2 + 3 * b, 0, 0), head=(8 + 6 * wave(t, T, 1, .35), 8 * wave(t, T, 1, .1), 0),
                jaws=12, **feel(t, T, .2, 3, 16, 20, ((14, 14), (14, 14))))


def tail(t, T):                                         # the last of a chain: two hind claws hold, the rest hangs loose
    s = wave(t, T, 1)
    c = {'l1': (3.2 + .5 * s, .8, 6.4 + .5 * wave(t, T, 1, .3)), 'r1': (3.0 - .5 * s, .4, 7.0), 'l2': (3.8 + .4 * s, -.2, 3.6), 'r2': (4.0 - .4 * s, .2, -2.6),
         'l3': (1.0, .6, -11.2), 'r3': (1.6, .4, -10.8)}
    b = wave(t, T, 2, .5)
    return dict(claws=c, breath=.16 * b, chest=(3, 3 * s, 0), belly=(5 + 3 * b, 0, 0), waist=(2, -2 * s, 0), head=(6 + 5 * wave(t, T, 1, .4), 7 * wave(t, T, 1, .15), 0), jaws=14,
                **feel(t, T, .6, 2, 16, 20, ((10, 16), (10, 16))))


def guard(t, T):                                        # a soldier in the outside, her head up out of the mass and her jaws open
    c = {'l1': (3.8, -.4, 6.4), 'r1': (4.0, -.6, 5.6), 'l2': (4.2, -.8, 3.4), 'r2': (4.0, -.8, -4.0), 'l3': (3.2, -.4, -7.8), 'r3': (3.6, -.6, -7.2)}
    c['l2'] = grip(t, 5.0, 6.1, c['l2'], (6.0, 2.0, 4.6))
    b = wave(t, T, 2)
    o = 30 + 5 * wave(t, T, 1, .2) - 16 * bump(t, 1.4, 1.9)
    return dict(claws=c, breath=.16 * b, chest=(9, 0, 0), belly=(5 + 2 * b, 0, 0), head=(16 + 3 * wave(t, T, 1), 10 * wave(t, T, 1, .3), 0), jaws=(o, o - 3),
                **feel(t, T, .4, 2, 14, 18, ((12, 18), (12, 18))))


def climb(t, T):                                        # over the others: three claws hold, three go to the next hold
    c, st = {}, 3.2
    homes = {'l1': (5.0, -.1, 5.6), 'l2': (6.6, -.1, .2), 'l3': (5.2, -.1, -6.4)}
    for k in LEGS:
        o, u, f = homes['l' + k[1]]
        ph = (t / T + (0.0 if k in ('l1', 'r2', 'l3') else .5)) % 1
        if ph < .62:
            c[k] = (o, u, f + st * (.5 - ph / .62))
        else:
            q = (ph - .62) / .38
            c[k] = (o + .5 * math.sin(math.pi * q), u + 2.0 * math.sin(math.pi * q), f - st * .5 + st * mk.ease(q))
    w = wave(t, T, 1)
    return dict(claws=c, knees=UPRIGHT, up=.15 * wave(t, T, 2), yaw=2.5 * w, chest=(0, -3 * w, 0), belly=(4, -4 * w, 0), head=(-6, -4 * w, 0), jaws=6,
                feelers=((-14 + 14 * w, 8 - 8 * w), (-14 - 14 * w, 8 + 8 * w)))


def stare(fn, up):
    """Somebody is there: a soldier holds on just as she did, stands still, her head up and her jaws wide open, only the feelers quiver."""
    def staring(t, T):
        d = dict(fn(0, T))
        q = wave(t, T, 6)
        d.update(breath=.05 * wave(t, T, 1), chest=(12, 0, 0), head=(up + 1.5 * wave(t, T, 1), 0, 0), jaws=(47 + 2 * wave(t, T, 2), 46 - 2 * wave(t, T, 2, .2)), feelers=((20 + 2 * q, 16), (20 - 2 * q, 16)))
        return d
    return staring


def other_way(fn):
    """The same pose with left and right changed round."""
    def turned(t, T):
        d = dict(fn(t, T))
        d['claws'] = {('r' if k[0] == 'l' else 'l') + k[1]: v for k, v in d['claws'].items()}
        for k in ('chest', 'head', 'waist', 'belly'):
            if k in d:
                d[k] = (d[k][0], -d[k][1], -d[k][2])
        return d
    return turned


FALL = {'l1': (5.4, 3.2, 5.6), 'r1': (5.0, 2.6, 6.2), 'l2': (6.8, 3.6, .8), 'r2': (6.6, 3.0, -.4), 'l3': (5.4, 3.4, -6.0), 'r3': (5.0, 2.8, -6.8)}
STAND = {'l1': (5.6, 0, 6.4), 'r1': (5.6, 0, 6.4), 'l2': (7.6, 0, .9), 'r2': (7.6, 0, .9), 'l3': (6.0, 0, -8.4), 'r3': (6.0, 0, -8.4)}


def let_go(t, T):                                       # front claws first, then the middle ones, the hind ones last
    held = chain(0, 7.2)['claws']
    c = {k: mixed(held[k], FALL[k], ramp(t, a, a + .16)) for k, a in (('l1', .10), ('r1', .16), ('r2', .24), ('l2', .28), ('r3', .40), ('l3', .44))}
    k = ramp(t, .1, .5)
    return dict(claws=c, knees={n: (1 - .65 * k, .45 + .55 * k, 0) for n in LEGS}, belly=(18 * k, 2 - 2 * k, 0), head=(-4 + 16 * k, 0, 0), jaws=6 + 16 * k, feelers=((8 + 22 * k, 18), (8 + 22 * k, 18)))


def fall(t, T):                                         # legs spread, feelers up, treading the air
    c = {k: (o + .5 * wave(t, T, 1, i * .17), u + .9 * wave(t, T, 1, i * .17 + .2), f + .9 * wave(t, T, 1, i * .17)) for i, (k, (o, u, f)) in enumerate(FALL.items())}
    return dict(claws=c, knees=UPRIGHT, belly=(18 + 3 * wave(t, T), 0, 0), head=(12, 3 * wave(t, T, 1, .3), 0), jaws=22, feelers=((30, 18), (30, 18)))


def land(t, T):                                         # the legs take it, she sinks, comes up, and one feeler asks where she is
    k = ramp(t, 0, .10)
    c = {n: mixed(FALL[n], STAND[n], k) for n in LEGS}
    sink = -1.3 * k * (1 - ramp(t, .16, .55))
    return dict(claws=c, knees=UPRIGHT, up=sink + .3 * bump(t, .45, .8), belly=(18 * (1 - ramp(t, .1, .5)) - 4 * bump(t, .1, .4), 0, 0), head=(12 - 26 * bump(t, .02, .5) - 12 * ramp(t, .1, .5), 0, 0),
                jaws=22 - 16 * ramp(t, .2, .7), feelers=((30 - 34 * ramp(t, .3, .7) + 20 * bump(t, .7, 1.0), 14), (30 - 22 * ramp(t, .4, .8), 14)))


def hook_on(t, T):                                      # turned round at the end of the chain: hind claws feel, catch, and she lets herself down
    held = chain(0, 7.2)['claws']
    hugc = hug(0, 7.0)['claws']
    c = {}
    for n, a in (('l3', .15), ('r3', .40), ('l2', .75), ('r2', .90), ('l1', 1.05), ('r1', 1.20)):
        k = ramp(t, a, a + .30)
        q = mixed(hugc[n], held[n], k)
        c[n] = (q[0], q[1] + 1.8 * bump(t, a, a + .30), q[2])
    k = ramp(t, .3, 1.4)
    return dict(claws=c, belly=(4 - 2 * k, -4 + 6 * k, 0), head=(-10 + 6 * k, 6 - 6 * k, 0), jaws=4 + 2 * k, breath=0,
                feelers=((-6 + 14 * k, 10), (-2 + 10 * k, 8)))


#        name: (seconds, frames, holds on with, loops, function)
POSES = {'guard_stare': (2.4, 16, LEGS, True, stare(guard, 26)), 'hug_stare': (2.4, 16, LEGS, True, stare(hug, 16)), 'hug_b_stare': (2.4, 16, LEGS, True, stare(other_way(hug), 16)), 'chain': (7.2, 24, LEGS, True, chain), 'chain_side': (8.0, 24, LEGS, True, chain_side), 'hug': (7.0, 24, LEGS, True, hug), 'hook': (7.6, 24, LEGS, True, hook),
         'chain_side_b': (8.6, 24, LEGS, True, other_way(chain_side)), 'hug_b': (7.8, 24, LEGS, True, other_way(hug)), 'hook_b': (8.2, 24, LEGS, True, other_way(hook)),
         'roof': (7.4, 24, LEGS, True, roof), 'roof_b': (8.0, 24, LEGS, True, other_way(roof)),
         'across': (8.4, 24, LEGS, True, across), 'reach': (6.4, 24, ('r1', 'l2', 'r2', 'l3', 'r3'), True, reach), 'tail': (6.0, 24, ('l3', 'r3'), True, tail),
         'guard': (8.0, 28, LEGS, True, guard), 'climb': (.48, 12, LEGS, True, climb), 'let_go': (.6, 10, ('l3', 'r3'), False, let_go), 'fall': (.5, 10, (), True, fall),
         'land': (1.1, 16, LEGS, False, land), 'hook_on': (1.6, 18, LEGS, False, hook_on)}
HANGING = ('chain', 'chain_side', 'hug', 'hook', 'chain_side_b', 'hug_b', 'hook_b', 'across', 'reach', 'tail', 'guard', 'roof', 'roof_b')


def grub_pose(kind):
    g = da.Grub('grub', size=1.0)
    n, T = 16, 5.0
    fs = []
    for i in range(n):
        t = T * i / n
        k = {'curl': 26, 'straight': 6}[kind]
        fs.append(bones_of(g.pose(curl=k + 5 * wave(t, T, 1), sway=4 * wave(t, T, 1, .2), head=(6 * wave(t, T, 2), 5 * wave(t, T, 1, .4), 0))))
    return {'seconds': T, 'loop': True, 'holds': [], 'frames': fs}


def bones_of(pose):
    out = {}
    for b, (r, p, _) in pose.items():
        v = [round(c, 2) + 0.0 for c in (*r, *p)]
        if any(abs(c) > .004 for c in v):
            out[b] = v
    return out


def all_poses(sizes=('small', 'medium', 'soldier')):
    out, missed = {}, {}
    for s in sizes:
        h = Hanger(s)
        out[s] = {}
        for name, (T, n, holds, loop, fn) in POSES.items():
            fs = []
            for i in range(n):
                t = T * i / (n if loop else n - 1)
                fs.append(bones_of(h.pose(**fn(t, T))))
                for k, m in h.missed.items():
                    missed[(s, name, k)] = max(m, missed.get((s, name, k), 0))
            out[s][name] = {'seconds': T, 'loop': loop, 'holds': list(holds), 'frames': fs}
    out['grub'] = {'curl': grub_pose('curl'), 'straight': grub_pose('straight')}
    return out, missed


# --- the bodies as balls and sticks, to pack them ----------------------------------------------------------------------
def fast(m, v):
    a, b, c = m
    x, y, z = v
    return [a[0] * x + a[1] * y + a[2] * z, b[0] * x + b[1] * y + b[2] * z, c[0] * x + c[1] * y + c[2] * z]


def lane_of(balls):
    """How far a body's balls go to her side, and to her front and back (with room for a neighbour's ball)."""
    return max(abs(c[0]) + r for c, r in balls), min(c[2] - r for c, r in balls) - .04, max(c[2] + r for c, r in balls) + .04


class Shape:
    """One size in one pose, at rest, in blocks and true coordinates: balls for the body, places along the legs, the claws."""

    def __init__(self, h, name, frame_pose, holds):
        u, a = UNIT[h.size], h.a
        xf = a.model.transforms(frame_pose)

        def at(bone, p):
            q = da.lab.place(a.model._steps(bone, xf), p)
            return [-q[0] * u, q[1] * u, q[2] * u]
        big = h.size == 'soldier'
        hw, hr = (1.5, 1.35) if big else (.95, 1.2) if h.size == 'medium' else (.45, 1.05)
        balls = [('head', (s * hw, 3.05, z), hr) for s in (-1, 1) for z in ((-4.0, -5.4) if big else (-4.2,))]
        balls += [('thorax', (0, 3.1, z), .95) for z in (-1.9, -.4, 1.1)] + [('petiole', (0, 3, 2.6), .65)]
        balls += [('gaster_front', (0, 3, 4.2), 1.05), ('gaster_back', (0, 3, 6.0), 1.3), ('gaster_back', (0, 3, 8.2), 1.15)]
        if big:
            balls += [(f'mandible_{s}', tuple(a.pivot[f'mandible_{s}'][i] + d for i, d in enumerate((0, 0, -3))), .6) for s in 'lr']
        self.balls = [(at(b, p), r * u) for b, p, r in balls]
        self.claws, self.sticks = {}, []
        for k in LEGS:
            n = h.bone(k)
            js = [at('thorax', a.pivot[n]), at(n, a.knee[k]), at(n + '_lower', a.tip[k]), at(n + '_foot', h.tip[k])]
            self.claws[k] = js[3]
            for p, q, m in ((js[0], js[1], 3), (js[1], js[2], 4), (js[2], js[3], 2)):
                self.sticks += [add(p, mulv(sub(q, p), (i + .5) / m)) for i in range(m)]
        self.mid = at('thorax', (0, 3, 1))
        self.holds, self.size, self.name = tuple(holds), h.size, name
        self.lane = lane_of(self.balls)


class GrubShape:
    def __init__(self):
        u = UNIT['grub']
        self.balls = [([0, 1.9 * u, z * u], 1.7 * u) for z in (-2.4, -.4, 1.6, 3)]
        self.claws, self.sticks, self.mid, self.holds, self.size, self.name = {}, [], [0, 1.9 * u, 0], (), 'grub', 'curl'
        self.lane = lane_of(self.balls)


def basis(head, back):
    """The turn of an ant whose head points along head and whose back is towards back (columns: right, back, tail)."""
    z = mulv(unit(head), -1)
    y = unit(sub(back, mulv(z, dot(back, z))))
    return tr([cross(y, z), y, z])


def quat(m):
    t = m[0][0] + m[1][1] + m[2][2]
    if t > 0:
        s = math.sqrt(t + 1) * 2
        q = [(m[2][1] - m[1][2]) / s, (m[0][2] - m[2][0]) / s, (m[1][0] - m[0][1]) / s, s / 4]
    else:
        i = max(range(3), key=lambda k: m[k][k])
        j, k = (i + 1) % 3, (i + 2) % 3
        s = math.sqrt(max(0, m[i][i] - m[j][j] - m[k][k] + 1)) * 2
        q = [0, 0, 0, (m[k][j] - m[j][k]) / s]
        q[i], q[j], q[k] = s / 4, (m[j][i] + m[i][j]) / s, (m[k][i] + m[i][k]) / s
    return [round(v, 5) for v in q]


def about(v, axis, deg):
    a, c, s = unit(axis), math.cos(math.radians(deg)), math.sin(math.radians(deg))
    return add(add(mulv(v, c), mulv(cross(a, v), s)), mulv(a, dot(a, v) * (1 - c)))


# --- the curtain -------------------------------------------------------------------------------------------------------
ROOF = 2.0
FLOOR = 0.0
NESTLE = .90                                            # how near two bodies may come, as a share of touching (they are not round)
SEED = 26                                               # which of the many curtains that could grow: chosen by eye (seeds)
N = 1000                                                # the curtain of a young nest: in the middle and high up
WIDE = 5                                                # and which of the great ones that could grow round it
FULL = 2000                                             # as many slots as the file holds: the great curtain, down to the queen and along the roof
CELL = .02                                              # blocks: the grain of the landscape the climbers go over
TOUCH = 0.0135                                          # blocks: a claw this near another ant is hooked into her (1.25 pixels of a medium one)
# The ropes the mass is made of: where each begins at the roof (x, z), how long it is with all ants there, how thick, and with what
# share of the ants there it begins to grow. The longest in the middle, over the queen; no two alike.
ROPES = [dict(x=.0, z=.02, long=1.46, thick=.22, start=0.0, thin=.26), dict(x=-.17, z=.08, long=1.26, thick=.19, start=0.0, thin=.1), dict(x=.18, z=-.03, long=1.28, thick=.19, start=0.0),
         dict(x=.09, z=.17, long=1.08, thick=.16, start=.0), dict(x=-.08, z=-.15, long=1.14, thick=.17, start=.0), dict(x=-.35, z=-.03, long=1.00, thick=.18, start=.04),
         dict(x=.37, z=.05, long=1.44, thick=.17, start=.06, thin=.42), dict(x=-.55, z=.07, long=.66, thick=.17, start=.12), dict(x=.56, z=-.04, long=.94, thick=.17, start=.15),
         dict(x=-.26, z=.25, long=.88, thick=.13, start=.16), dict(x=.30, z=.26, long=.70, thick=.12, start=.24), dict(x=-.76, z=-.02, long=1.12, thick=.14, start=.26, thin=.45),
         dict(x=.76, z=.05, long=.56, thick=.15, start=.32), dict(x=-.88, z=.05, long=.36, thick=.12, start=.48), dict(x=.92, z=-.02, long=.42, thick=.12, start=.50)]
ROOTS = [dict(at=(-.24, .03), long=1.46, w=.030, seed=3), dict(at=(.26, .02), long=1.58, w=.034, seed=5), dict(at=(.02, -.06), long=1.02, w=.026, seed=8),
         dict(at=(-.62, .05), long=1.10, w=.024, seed=13), dict(at=(.70, .02), long=1.22, w=.026, seed=21), dict(at=(-.92, -.10), long=.80, w=.02, seed=34)]

# From the 1,000th ant on it grows wider and lower. f goes on from 1 (1,000 ants) to 2 (2,000). First the middle comes down to the queen's back, then chains to the
# floor beside and behind her, then a bunch on each side, on roots of their own. foot: at its lower end a rope spreads out over what it stands on.
LATER = {0: dict(later=1.72, foot=.17), 1: dict(later=1.72, foot=.14), 2: dict(later=1.72, foot=.12), 4: dict(later=1.50), 5: dict(later=1.74, foot=.10), 6: dict(later=1.73, foot=.10), 8: dict(later=1.22), 9: dict(later=1.12), 10: dict(later=1.04)}
WIDER = [dict(x=.36, z=-.36, long=1.94, thick=.15, start=1.02, thin=.7), dict(x=-.42, z=-.34, long=1.93, thick=.16, start=1.06, thin=.6), dict(x=.10, z=-.42, long=1.42, thick=.17, start=1.05),
         dict(x=-.98, z=-.16, long=1.92, thick=.17, start=1.12, thin=.8), dict(x=1.04, z=-.12, long=1.30, thick=.17, start=1.14, thin=.3), dict(x=-.66, z=.26, long=1.02, thick=.14, start=1.18),
         dict(x=.60, z=.26, long=1.16, thick=.14, start=1.16, thin=.2), dict(x=-1.20, z=.05, long=.84, thick=.17, start=1.20), dict(x=1.40, z=.04, long=1.36, thick=.17, start=1.26, thin=.35),
         dict(x=-1.50, z=-.06, long=1.18, thick=.15, start=1.34, thin=.3), dict(x=1.24, z=.20, long=.70, thick=.14, start=1.34), dict(x=1.58, z=-.12, long=.62, thick=.13, start=1.44),
         dict(x=-1.36, z=.24, long=.56, thick=.12, start=1.46), dict(x=-.74, z=-.44, long=.86, thick=.14, start=1.30), dict(x=.84, z=-.40, long=1.02, thick=.14, start=1.30)]
MORE_ROOTS = [dict(at=(1.38, .00), long=1.42, w=.032, seed=55), dict(at=(-1.46, -.02), long=1.30, w=.030, seed=89), dict(at=(-.96, -.20), long=1.50, w=.026, seed=144), dict(at=(.34, -.40), long=1.30, w=.026, seed=233)]
QUEEN = (.60, .135, .275, math.radians(10))             # half her length, half as wide as she is, how high her back is, how she lies: the same whichever way round she lies


def root_line(r):
    """A hanging root as straight pieces (from, to, thick): it wanders down, gets thinner, and has a few thin side roots."""
    rnd, p, out = random.Random(r['seed']), [r['at'][0], ROOF + .05, r['at'][1]], []
    dx, dz, n = rnd.uniform(-.3, .3), rnd.uniform(-.3, .3), max(4, round(r['long'] / .09))
    for i in range(n):
        dx, dz = dx * .75 + rnd.uniform(-.28, .28), dz * .75 + rnd.uniform(-.28, .28)
        q = [p[0] + dx * .09, p[1] - r['long'] / n, p[2] + dz * .09]
        w = r['w'] * (1 - .55 * i / n)
        out.append((p, q, w))
        if i > n * .45 and rnd.random() < .38:
            out.append((q, [q[0] + rnd.choice((-1, 1)) * rnd.uniform(.05, .13), q[1] - rnd.uniform(.08, .16), q[2] + rnd.uniform(-.09, .09)], w * .5))
        p = q
    return [{'from': [round(v, 4) for v in a], 'to': [round(v, 4) for v in b], 'thick': round(w, 4)} for a, b, w in out]


class Hash:
    def __init__(self, cell):
        self.c, self.d = cell, {}

    def key(self, p):
        return (math.floor(p[0] / self.c), math.floor(p[1] / self.c), math.floor(p[2] / self.c))

    def put(self, p, v):
        self.d.setdefault(self.key(p), []).append((p, v))

    def near(self, p, r):
        a, b = self.key([c - r for c in p]), self.key([c + r for c in p])
        for i in range(a[0], b[0] + 1):
            for j in range(a[1], b[1] + 1):
                for k in range(a[2], b[2] + 1):
                    yield from self.d.get((i, j, k), ())


def cloak(n):
    """How many lie on the queen when n are there."""
    return .125 * (n - 1200)


class Curtain:
    def __init__(self, seed=SEED):
        self.rnd = random.Random(seed)
        self.shapes = {}
        for size in ('small', 'medium', 'soldier'):
            h = Hanger(size)
            for n in HANGING:
                T, _, holds, _, fn = POSES[n]
                self.shapes[(size, n)] = Shape(h, n, h.pose(**fn(0, T)), holds)
            self.shapes[(size, 'climb')] = Shape(h, 'climb', h.pose(**climb(0, .48)), LEGS)
        self.shapes[('grub', 'curl')] = GrubShape()
        self.slots, self.balls, self.sticks, self.meta = [], Hash(.2), Hash(.03), []
        self.roots = [q for r in ROOTS for q in root_line(r)]
        for q in self.roots:
            for i in range(6):
                self.ball(add(q['from'], mulv(sub(q['to'], q['from']), i / 6)), q['thick'] * .5, -1)
        self.ropes = []
        for r in ROPES:
            a = [r['x'], ROOF, r['z']]
            self.ropes.append(dict(r, top=a, wig=(self.rnd.uniform(0, 6), self.rnd.uniform(0, 6)), n=0, tip=None, low=ROOF))

    def axis(self, r, h):
        """The middle of a rope h blocks below the roof: they lean in a little to the middle of the room and wander."""
        x, _, z = r['top']
        k = h / 1.3
        return [x * (1 + .05 * k) + .035 * math.sin(3.1 * h + r['wig'][0]), ROOF - h, z * (1 - .1 * k) + .03 * math.sin(2.7 * h + r['wig'][1])]

    def width(self, r, h, f):
        """How far out from its middle a rope may grow, f being how much of the curtain is there."""
        g = max(0.0, (f - r['start'] * .8) / (1 - r['start'] * .8)) if r['start'] < 1 else max(0.0, min(1.0, (f - r['start'] + .06) / .45))
        L = self.length(r, f)
        x = min(1.0, h / (L - r.get('thin', 0) * min(1, f / .3)))
        lump = 1 + .16 * math.sin(7.3 * h + r['wig'][1] * 2)                # knots and waists
        return (.03 + (.015 if x < 1 else 0) + r['thick'] * min(1.15, g ** .62) * max(1 - x ** 2.6, r.get('foot', 0) / r['thick'] * (f > 1.1 and h > L - .30)) * lump) * (1 + .75 * math.exp(-h / .13) * min(1, g * 3))

    def length(self, r, f):
        if r['start'] >= 1:
            return r['long'] * (.45 + .55 * min(1.0, (f - r['start']) / .4)) if f >= r['start'] else 0.0
        if f > 1 and 'later' in r:
            return r['long'] + (r['later'] - r['long']) * min(1.0, (f - 1) / .3)
        return r['long'] * (.60 + .40 * min(1.0, f / .55) ** .7) if f >= r['start'] else 0.0

    # --- one ant against all the others
    def around(self, p, r):
        """Everybody's balls (and the roots') no further than r from p, as (x, y, z, radius, who)."""
        px, py, pz = p
        rr, c, d, out = (r + .03) ** 2, self.balls.c, self.balls.d, []
        q = r + .03
        for i in range(math.floor((px - q) / c), math.floor((px + q) / c) + 1):
            for j in range(math.floor((py - q) / c), math.floor((py + q) / c) + 1):
                for k in range(math.floor((pz - q) / c), math.floor((pz + q) / c) + 1):
                    out += [b for b in d.get((i, j, k), ()) if (b[0] - px) ** 2 + (b[1] - py) ** 2 + (b[2] - pz) ** 2 < rr]
        return out

    def ball(self, p, r, who):
        self.balls.d.setdefault(self.balls.key(p), []).append((p[0], p[1], p[2], r, who))

    @staticmethod
    def lane(m, sh, c, way, near):
        """Of those near, only the ones in the lane she slides along, from c + way to c (her middle): as wide and as long as her body, and as slanting as her way."""
        (sx, _, tx), (sy, _, ty), (sz, _, tz) = m
        ws, a, b = sh.lane
        cs, ct = c[0] * sx + c[1] * sy + c[2] * sz, c[0] * tx + c[1] * ty + c[2] * tz - sh.mid[2]
        ds, dt = way[0] * sx + way[1] * sy + way[2] * sz, way[0] * tx + way[1] * ty + way[2] * tz
        s0, s1, t0, t1 = cs + min(0, ds) - ws - .02, cs + max(0, ds) + ws + .02, ct + min(0, dt) + a, ct + max(0, dt) + b
        out = []
        for q in near:
            u = q[0] * sx + q[1] * sy + q[2] * sz
            if s0 - q[3] < u < s1 + q[3] and t0 < q[0] * tx + q[1] * ty + q[2] * tz < t1:
                out.append(q)
        return out

    @staticmethod
    def slide(body, start, way, most, near):
        """How far this body (balls already turned) goes along way from start before it touches somebody. None: it is in somebody at the start."""
        best, (wx, wy, wz) = most, way
        for (bx, by, bz), r in body:
            px, py, pz = start[0] + bx, start[1] + by, start[2] + bz
            for x, y, z, w, _ in near:
                dx, dy, dz = x - px, y - py, z - pz
                al = dx * wx + dy * wy + dz * wz
                R = (r + w) * NESTLE
                k = R * R - (dx * dx + dy * dy + dz * dz) + al * al
                if k > 0:
                    k = math.sqrt(k)
                    if al - k < 0:
                        if al + k > 0:
                            return None
                    elif al - k < best:
                        best = al - k
        return best

    @staticmethod
    def hits(body, at, near):
        """Whether this body, there, is in somebody."""
        ax, ay, az = at
        for (bx, by, bz), r in body:
            px, py, pz = ax + bx, ay + by, az + bz
            for x, y, z, w, _ in near:
                dx = x - px
                k = (r + w) * NESTLE
                if -k < dx < k:
                    dy, dz = y - py, z - pz
                    if dx * dx + dy * dy + dz * dz < k * k:
                        return True
        return False

    @staticmethod
    def in_room(body, at):
        return all(FLOOR + .008 + r < at[1] + c[1] and at[1] + c[1] + r < ROOF + .004 for c, r in body)

    def holds(self, sh, m, at, near):
        """{claw: (who, gap, place)} for the claws that reach somebody (-1: a root, -2: the roof), and how many of the holding claws reach nothing."""
        got, air = {}, 0
        for k in sh.holds:
            p = add(at, fast(m, sh.claws[k]))
            best, who_ = TOUCH, None
            if ROOF - p[1] < TOUCH:
                best, who_ = abs(ROOF - p[1]), -2
            px, py, pz = p
            for x, y, z, w, who in near:
                dx, far = x - px, w + best
                if -far < dx < far:
                    d = (dx * dx + (y - py) ** 2 + (z - pz) ** 2) ** .5 - w
                    if d < best:
                        best, who_ = max(0.0, d), who
            if best > .003:
                for q, who in self.sticks.near(p, TOUCH):
                    d = math.dist(p, q) - .003
                    if d < best:
                        best, who_ = max(0.0, d), who
            if who_ is None:
                air += 1
            else:
                got[k] = (who_, best, p)
        return got, air

    def place(self, sh, m, at, got, rope, h, layer):
        i = len(self.slots)
        for c, r in sh.balls:
            self.ball(add(at, app(m, c)), r, i)
        for c in sh.sticks:
            self.sticks.put(add(at, app(m, c)), i)
        who = sorted({w for w, _, _ in got.values() if w >= 0})
        self.slots.append({'size': sh.size, 'pose': sh.name, 'at': [round(v, 4) for v in at], 'turn': quat(m), 'holds': who, 'layer': layer,
                           'phase': round(self.rnd.random(), 3)})
        self.meta.append(dict(m=m, sh=sh, at=at, rope=rope, h=h, mid=add(at, app(m, sh.mid)), claws=got))
        return i

    def through(self, sh, m, at, near):
        """How badly legs go through bodies here, hers through theirs and theirs through hers, and hers through the roof (0: not at all)."""
        bad = 0.0
        for q in sh.sticks:
            p = add(at, fast(m, q))
            bad += 1.5 * (p[1] > ROOF + .004)
            for x, y, z, w, who in near:
                d2 = (p[0] - x) ** 2 + (p[1] - y) ** 2 + (p[2] - z) ** 2
                if d2 < (.72 * w) ** 2:
                    bad += (1.0 - math.sqrt(d2) / w) * (2.0 if w > .021 or who == -1 else 1.0)     # (a soldier's head, a grub, a root: these one sees)
        for c, w in sh.balls:
            p = add(at, fast(m, c))
            bad += sum((1.0 - math.dist(p, q) / w) * (2.0 if w > .021 else 1.0) for q, _ in self.sticks.near(p, .72 * w) if math.dist(p, q) < .72 * w)
        return bad

    @staticmethod
    def hangs(got, mid):
        """Whether what she holds can carry her: two claws at least, one of them no lower than her middle."""
        return len(got) >= 2 and any(p[1] > mid[1] - .005 for _, _, p in got.values())

    # --- the two ways to join
    def best_pose(self, size, poses, m, at, near):
        """The same body in the same place: which of these poses finds the most holds."""
        best = None
        for n in self.rnd.sample(poses, 4) if len(poses) > 6 else poses:
            sh = self.shapes[(size, n)]
            if self.hits([(fast(m, c), v * .94) for c, v in sh.balls], at, near):
                continue
            got, air = self.holds(sh, m, at, near)
            if air > (2 if size == 'soldier' else 4):          # (hers are long: one sees them wave)
                continue
            if self.hangs(got, add(at, fast(m, sh.mid))):
                score = len(got) - 1.2 * air + self.rnd.random() * .8
                if best is None or score > best[0]:
                    best = (score, sh, got)
        return best

    def at_the_end(self, r, f):
        """One more at the lower end of the rope's first chain: she comes up from below along her own line until she touches."""
        rnd, best = self.rnd, None
        size = rnd.choices(('small', 'medium', 'soldier'), (.20, .80, 0))[0]                       # (nobody can hang on under a soldier's jaws)
        for _ in range(22):
            sh = self.shapes[(size, 'chain')]
            if r['tip'] is None:
                grip, back = add(self.axis(r, 0), [rnd.uniform(-.04, .04), 0, rnd.uniform(-.04, .04)]), about([0, 0, 1], [0, 1, 0], rnd.uniform(-180, 180))
            else:
                t = self.meta[r['tip']]
                grip, back = t['mid'], about(app(t['m'], [0, 1, 0]), [0, 1, 0], rnd.gauss(0, 45))
            want = sub(self.axis(r, ROOF - grip[1] + .20), grip)
            head = unit(add(unit(want), [rnd.gauss(0, .15), 0, rnd.gauss(0, .15)]))
            m = basis(head, back)
            body = [(fast(m, c), w) for c, w in sh.balls]
            hind = mulv(add(fast(m, sh.claws['l3']), fast(m, sh.claws['r3'])), .5)
            if r['tip'] is None:
                at = sub(add(grip, [0, -.004, 0]), hind)
            else:
                low = add(sub(grip, fast(m, sh.mid)), mulv(head, .55))
                go = self.slide(body, low, mulv(head, -1), .55, self.around(add(grip, mulv(head, .25)), .42))
                if go is None or go > .54:
                    continue
                at = add(low, mulv(head, -go))
            if not self.in_room(body, at):
                continue
            near = self.around(add(at, fast(m, sh.mid)), .30 if size == 'soldier' else .2)
            if self.slide(body, at, [0, 1, 0], 0, near) is None:
                continue
            b = self.best_pose(size, ('chain', 'chain_side', 'hook', 'hug', 'chain_side_b', 'hook_b', 'hug_b'), m, at, near)
            if b and (best is None or b[0] > best[0]):
                b = (b[0] - .8 * self.through(b[1], m, at, near), *b[1:])
            if b and (best is None or b[0] > best[0]):
                best = (*b, m, at)
        if best is None:
            return None
        _, sh, got, m, at = best
        i = self.place(sh, m, at, got, r, ROOF - at[1], 'core')
        r['tip'], r['low'] = i, min(r['low'], min(at[1] + fast(m, c)[1] for c, _ in sh.balls))
        return i

    def on_the_side(self, r, f, tries=30):
        """One more on the outside of the rope: she slides in until she touches, and stays if her claws find a hold."""
        rnd, some = self.rnd, []
        L = max(.12, ROOF - r['low'])
        small, soldiers = .34 - .10 * min(1, f), .08 + .07 * min(1, f)                      # the bigger ones are on the outside (Schneirla 1971)
        grubs = sum(s['size'] == 'grub' for s in self.slots) < .036 * len(self.slots) - 1
        size = 'grub' if grubs and rnd.random() < .5 else rnd.choices(('small', 'medium', 'soldier'), (small, 1 - small - soldiers, soldiers))[0]
        for _ in range(tries * 2 if size == 'soldier' else tries):
            h = L * (rnd.random() ** 1.1) * (.8 if size == 'grub' else 1.02)
            w = self.width(r, h, f)
            out = [math.sin(th := rnd.uniform(0, 2 * math.pi)), 0, math.cos(th)]
            edge = h > L * .84
            kind = 'curl' if size == 'grub' else 'chain'
            sh = self.shapes[(size, kind)]
            slope = (self.width(r, min(L, h + .08), f) - self.width(r, max(0, h - .08), f)) / .16
            down = unit(add([0, -1, 0], mulv(out, max(-.7, min(.5, slope)))))
            x = rnd.random()
            turn = rnd.gauss(0, 22) + (0 if x > .27 else 180 if x > .15 or edge else rnd.choice((-1, 1)) * rnd.uniform(50, 105))
            m = basis(about(down, out, turn), add(out, [rnd.gauss(0, .16), rnd.gauss(0, .16), rnd.gauss(0, .16)]))
            c, mid = self.axis(r, h), fast(m, sh.mid)
            body = [(fast(m, q), v) for q, v in sh.balls]
            far, R = w + .13, .30 if size == 'soldier' else .20
            start = sub(add(c, mulv(out, far)), mid)
            if not self.in_room(body, start):
                continue
            near = self.around(add(c, mulv(out, far * .5)), far * .5 + R)
            lane = self.lane(m, sh, c, mulv(out, far), near)
            go = self.slide(body, start, mulv(out, -1), far, lane)
            if go is None or far - go > w + .012:
                continue
            rad = far - go
            at = add(start, mulv(out, -go))
            p = add(at, mid)
            rr = R * R
            near = [b for b in near if (b[0] - p[0]) ** 2 + (b[1] - p[1]) ** 2 + (b[2] - p[2]) ** 2 < rr]
            if size == 'grub':
                who = {o for q, v in body for x, y, z, wq, o in near if o >= 0 and math.dist((x, y, z), add(at, q)) < (v + wq) * 1.1}
                if len(who) < 3:
                    continue
                b = (3.5 + 6.5 * rad / w, sh, {i: (o, 0, at) for i, o in enumerate(who)})
            else:
                kinds = ('guard', 'guard', 'hug', 'hug_b') if size == 'soldier' else ('tail', 'reach', 'chain', 'chain_side', 'chain_side_b') if edge else HANGING[:8]
                b = self.best_pose(size, kinds, m, at, near)
                if b is None:
                    continue
            score = b[0] - 2.4 * rad / w
            some.append((score, b[1], b[2], m, at, h, edge, near))
        if not some:
            return None
        some.sort(key=lambda b: -b[0])                  # of the best few, the one whose legs go through the fewest bodies
        _, sh, got, m, at, h, edge, _ = max(some[:6], key=lambda b: b[0] - 1.1 * self.through(b[1], b[3], b[4], b[7]))
        return self.place(sh, m, at, got, r, h, 'fringe' if edge or sh.name in ('tail', 'reach') else 'skin')

    def under_the_roof(self, f):
        """One who holds on to the roof itself, at the rim of the mass, her back down: so that the top has no straight edge."""
        rnd = self.rnd
        for _ in range(60):
            r = rnd.choice([q for q in self.ropes if q['tip'] is not None])
            a = rnd.uniform(0, 2 * math.pi)
            d = self.width(r, .06, f) + abs(rnd.gauss(0, .11 if f < 1 else .05)) + .02
            size = rnd.choices(('small', 'medium', 'soldier'), (.4, .54, .06))[0]
            sh = self.shapes[(size, 'climb')]
            m = basis([math.cos(b := rnd.uniform(0, 2 * math.pi)), rnd.gauss(0, .06), math.sin(b)], [0, -1, 0])
            p = [r['x'] + d * math.sin(a), ROOF - .002, r['z'] + d * math.cos(a)]
            at = sub(p, [fast(m, sh.mid)[0], 0, fast(m, sh.mid)[2]])
            body = [(fast(m, q), v) for q, v in sh.balls]
            mid = add(at, fast(m, sh.mid))
            near = self.around(mid, .3 if size == 'soldier' else .2)
            if self.slide(body, at, [0, 1, 0], 0, near) is None:
                continue
            b = self.best_pose(size, ('roof', 'roof_b'), m, at, near)
            if b:
                return self.place(b[1], m, at, b[2], r, .02, 'fringe')
        return None

    def on_the_queen(self):
        """One who lies on the queen's back, against somebody who is there already: so her cloak spreads from the feet of the chains."""
        rnd, (long, wide, high, yaw) = self.rnd, QUEEN
        ax, over = [math.cos(yaw), 0, -math.sin(yaw)], [math.sin(yaw), 0, math.cos(yaw)]
        there = [m for m in self.meta if m['mid'][1] < high + .16 and abs(m['mid'][0]) < long and abs(m['mid'][2] - .05) < .3 and m['sh'].size != 'grub']
        some = []
        for _ in range(60 if there else 0):
            t, a, far = rnd.choice(there)['mid'], rnd.uniform(0, 2 * math.pi), rnd.uniform(.06, .15)
            p = add(t, [far * math.cos(a), 0, far * math.sin(a)])
            along, side = dot(sub(p, [0, 0, .05]), ax), dot(sub(p, [0, 0, .05]), over)
            if abs(along) > .46 or abs(side) > wide * .95:
                continue
            up = unit(add(mulv(over, side / wide * 1.1), [0, math.sqrt(max(.05, 1 - (side / wide) ** 2)), 0]))
            size = rnd.choices(('small', 'medium'), (.42, .58))[0]                 # (a soldier would lie there like a plank)
            sh = self.shapes[(size, 'hug')]
            m = basis([math.cos(b := rnd.uniform(0, 2 * math.pi)), rnd.gauss(0, .1), math.sin(b)], up)
            body, mid = [(fast(m, q), v) for q, v in sh.balls], fast(m, sh.mid)
            c = add(mulv(ax, along), add([0, 0, .05], add(mulv(over, side), [0, high * math.sqrt(max(.02, 1 - (side / wide) ** 2)) - .02, 0])))
            start = sub(add(c, mulv(up, .24)), mid)
            go = self.slide(body, start, mulv(up, -1), .24, self.around(add(c, mulv(up, .12)), .32 if size == 'soldier' else .26))
            if go is None or go < .10:
                continue
            at = add(start, mulv(up, -go))
            if not self.in_room(body, at):
                continue
            near = self.around(add(at, mid), .30 if size == 'soldier' else .2)
            for n in ('hug', 'hug_b', 'hook', 'chain_side'):
                sh = self.shapes[(size, n)]
                if self.hits([(fast(m, q), v * .94) for q, v in sh.balls], at, near):
                    continue
                got, air = self.holds(sh, m, at, near)
                if len(got) >= 3 and any(v[0] >= 0 for v in got.values()):
                    some.append((len(got) - 1.2 * air - self.through(sh, m, at, near) - far * 4, len(some), sh, got, m, at))
        if not some:
            return None
        _, _, sh, got, m, at = max(some)
        return self.place(sh, m, at, got, None, ROOF - at[1], 'skin')

    def grow(self, n=N):
        fails, self.rim = 0, sum(s['pose'] in ('roof', 'roof_b') for s in self.slots)
        while len(self.slots) < n:
            f = len(self.slots) / N                     # (goes on to 2)
            if len(self.slots) > 25 and self.rim < .075 * min(N, len(self.slots)) + .035 * max(0, len(self.slots) - N) and self.under_the_roof(f) is not None:
                self.rim += 1
                continue
            if f > 1.2 and cloak(len(self.slots)) > sum(m['rope'] is None for m in self.meta) and self.on_the_queen() is not None:
                continue
            live = [r for r in self.ropes if f >= r['start']]

            def lack(r):                                # which rope is the most behind
                L = self.length(r, f)
                room_ = sum(self.width(r, L * (k + .5) / 8, f) ** 2 for k in range(8)) * L + .004 * L
                return (r['n'] + 1 + r.get('no', 0)) / room_
            r = min(live, key=lack)
            i = None
            if ROOF - r['low'] < self.length(r, f) - .06 or r['tip'] is None:
                i = self.at_the_end(r, f)
            if i is None and r['tip'] is not None:
                i = self.on_the_side(r, f)
            if i is None:
                r['no'] = r.get('no', 0) + 1
                fails += 1
                if fails > 4000:
                    print('no more room after', len(self.slots))
                    break
                continue
            r['n'] += 1
        return self

    def widen(self, seed):
        """From the curtain of a young nest to the great one: longer ropes, new ones, more roots, and the queen under it as something to hold on to."""
        self.rnd = rnd = random.Random(seed)
        for i, more in LATER.items():
            self.ropes[i].update(more, no=0)
        for r in WIDER:
            self.ropes.append(dict(r, top=[r['x'], ROOF, r['z']], wig=(rnd.uniform(0, 6), rnd.uniform(0, 6)), n=0, tip=None, low=ROOF))
        for q in [q for r in MORE_ROOTS for q in root_line(r)]:
            self.roots.append(q)
            for i in range(6):
                self.ball(add(q['from'], mulv(sub(q['to'], q['from']), i / 6)), q['thick'] * .5, -1)
        self.queen()
        return self

    def queen(self):
        long, wide, high, yaw = QUEEN
        for i in range(-12, 13):
            for k in (-1, 0, 1):
                for r, y in ((.075, high - .075), (.07, .07)):
                    d = k * (wide - r)
                    self.ball([long * i / 12 * math.cos(yaw) + d * math.sin(yaw), y - (.02 if k and y > .1 else 0), .05 - long * i / 12 * math.sin(yaw) + d * math.cos(yaw)], r, -4)

    def lift(self, i):
        """Takes ant i out of the maps of balls and sticks."""
        me = self.meta[i]
        for c, _ in me['sh'].balls:
            k = self.balls.key(add(me['at'], fast(me['m'], c)))
            self.balls.d[k] = [b for b in self.balls.d.get(k, ()) if b[4] != i]
        for c in me['sh'].sticks:
            k = self.sticks.key(add(me['at'], fast(me['m'], c)))
            self.sticks.d[k] = [b for b in self.sticks.d.get(k, ()) if b[1] != i]

    def settle(self):
        """When all are there, each shifts about a little where she is, and takes the pose in which the most of her claws have hold (of later ones too, as long as the earlier ones alone would carry her)."""
        rnd = self.rnd
        for i, (s, me) in enumerate(zip(self.slots, self.meta)):
            sh0, size = me['sh'], s['size']
            if size == 'grub' or s['pose'] in ('roof', 'roof_b') or me['rope'] is None:
                continue
            self.lift(i)
            near = self.around(me['mid'], .32 if size == 'soldier' else .22)
            poses = ('guard', 'hug', 'hug_b') if size == 'soldier' else (*HANGING[:8], 'tail', 'reach') if s['pose'] in ('tail', 'reach') else HANGING[:8]
            poses = poses if s['pose'] in poses else (*poses, s['pose'])
            some = []
            for k in range(9):
                m, at = me['m'], me['at']
                if k:
                    ax = unit([rnd.gauss(0, 1) for _ in range(3)])
                    deg = rnd.gauss(0, 7)
                    m = tr([about(c, ax, deg) for c in tr(m)])
                    at = [a + rnd.gauss(0, .005) for a in sub(me['mid'], fast(m, sh0.mid))]
                for n in poses:
                    sh = self.shapes[(size, n)]
                    old = k == 0 and n == s['pose']
                    body = [(fast(m, c), v * .94) for c, v in sh.balls]
                    if not old and (self.hits(body, at, near) or not self.in_room(body, at)):
                        continue
                    got, air = self.holds(sh, m, at, near)
                    if not old and not self.hangs({c: v for c, v in got.items() if v[0] < i}, add(at, fast(m, sh.mid))):
                        continue
                    some.append((sum(1 - .5 * v[1] / TOUCH for v in got.values()) - 1.5 * air, len(some), sh, got, m, at, old))
            some.sort(key=lambda b: -b[0])
            best = max([b for j, b in enumerate(some) if j < 5 or b[6]], key=lambda b: b[0] - 1.1 * self.through(b[2], b[4], b[5], near))
            _, _, sh, got, m, at, old = best
            if not old:
                me.update(sh=sh, m=m, at=at, mid=add(at, fast(m, sh.mid)))
                s.update(pose=sh.name, at=[round(v, 4) for v in at], turn=quat(m), holds=sorted({v[0] for v in got.values() if 0 <= v[0] < i}))
            me['claws'] = got
            for c, v in sh.balls:
                self.ball(add(at, fast(m, c)), v, i)
            for c in sh.sticks:
                self.sticks.put(add(at, fast(m, c)), i)

    def on_the_floor(self):
        """No foot below the floor: who reaches under it is lifted by that much."""
        for s, me in zip(self.slots, self.meta):
            low = min((add(me['at'], fast(me['m'], p))[1] for p in [*me['sh'].claws.values(), *me['sh'].sticks, *(c for c, _ in me['sh'].balls)]), default=0)
            if low < 0:
                me['at'] = add(me['at'], [0, -low, 0])
                me['mid'] = add(me['mid'], [0, -low, 0])
                s['at'] = [round(v, 4) for v in me['at']]

    def no_planks(self):
        """A soldier on the queen's back sticks out like a plank: a medium one lies there instead."""
        for i, (s, me) in enumerate(zip(self.slots, self.meta)):
            if me['rope'] is None and s['size'] == 'soldier':
                self.lift(i)
                near, best = self.around(me['mid'], .25), None
                for n in ('hug', 'hug_b', 'hook', 'chain_side'):
                    sh = self.shapes[('medium', n)]
                    for back in range(-12, 13):         # along her own line, and down till she touches
                        at = sub(add(me['mid'], add(mulv(tr(me['m'])[2], back * .02), [0, .16, 0])), fast(me['m'], sh.mid))
                        body = [(fast(me['m'], q), v) for q, v in sh.balls]
                        go = self.slide(body, at, [0, -1, 0], .40, self.around(me['mid'], .5))
                        if go is None or go > .39:
                            continue
                        at = add(at, [0, -go, 0])
                        got, air = self.holds(sh, me['m'], at, self.around(add(at, fast(me['m'], sh.mid)), .25))
                        if any(0 <= v[0] < i for v in got.values()) and (best is None or len(got) - air > best[0]):
                            best = (len(got) - air, sh, at, got)
                if best is None:                        # only later ones about her: a medium one in her very place, let down on those who were there before her
                    sh = self.shapes[('medium', 'hug_b')]
                    under = [b for b in self.around(me['mid'], .4) if b[4] < i]
                    body = [(fast(me['m'], q), v) for q, v in sh.balls]
                    at = sub(me['mid'], fast(me['m'], sh.mid))
                    at = add(at, [0, -min(self.slide(body, at, [0, -1, 0], .06, under) or 0, .06), 0])
                    best = (0, sh, at, self.holds(sh, me['m'], at, under)[0])
                _, sh, at, got = best
                s.update(size=sh.size, pose=sh.name, at=[round(v, 4) for v in at], holds=sorted({v[0] for v in got.values() if 0 <= v[0] < i}) or s['holds'])
                me.update(sh=sh, at=at, mid=add(at, fast(me['m'], sh.mid)), claws=got)
                for c, v in sh.balls:
                    self.ball(add(at, fast(me['m'], c)), v, i)
                for c in sh.sticks:
                    self.sticks.put(add(at, fast(me['m'], c)), i)

    def last_ones(self):
        """Whoever's front claws reach for one who is not there hangs as the last of a chain does, or feels about for the next. If that one comes later:
        slot['alone'] = [the pose until then, the number of ants up to which it holds]."""
        never, later = 0, 0
        for i, (s, me) in enumerate(zip(self.slots, self.meta)):
            s.pop('alone', None)
            if s['size'] in ('grub', 'soldier') or s['pose'] in ('tail', 'reach', 'roof', 'roof_b') or me['rope'] is None:
                continue
            self.lift(i)
            who = [v[0] for c, v in self.holds(me['sh'], me['m'], me['at'], self.around(me['mid'], .3))[0].items() if c in ('l1', 'r1') and v[0] != i]
            for c, v in me['sh'].balls:
                self.ball(add(me['at'], fast(me['m'], c)), v, i)
            for c in me['sh'].sticks:
                self.sticks.put(add(me['at'], fast(me['m'], c)), i)
            if any(w < i for w in who):
                continue
            near = [b for b in self.around(me['mid'], .3) if b[4] < i]
            some = []
            for n in ('tail', 'reach'):
                sh = self.shapes[(s['size'], n)]
                if self.hits([(fast(me['m'], c), v * .9) for c, v in sh.balls], me['at'], near):
                    continue
                got = {c: v for c, v in self.holds(sh, me['m'], me['at'], near)[0].items() if v[0] < i}      # (her own legs count as i)
                if self.hangs(got, me['mid']):
                    some.append((len(got) + .5 * self.rnd.random(), sh, got))
            if not some:
                continue
            _, sh, got = max(some, key=lambda b: b[0])
            if who:
                s['alone'], later = [sh.name, min(who)], later + 1
            else:
                s['pose'], me['sh'], me['claws'], never = sh.name, sh, got, never + 1
        print('hang as the last of a chain:', never, 'and until the next one comes:', later)

    # --- those who go about over the others
    def face(self, n, way):
        """The front (way 1) or the back (-1) of the first n as a landscape: {cell of (x, y): how far out}, over the bumps, with the small holes closed and the edges round."""
        top = {}
        for me in self.meta[:n]:
            for q, r in me['sh'].balls:
                x, y, z = add(me['at'], fast(me['m'], q))
                k = math.ceil(r / CELL)
                i0, j0 = round(x / CELL), round(y / CELL)
                for i in range(i0 - k, i0 + k + 1):
                    for j in range(j0 - k, j0 + k + 1):
                        d = r * r - (i * CELL - x) ** 2 - (j * CELL - y) ** 2
                        if d >= 0:
                            v = way * z + math.sqrt(d)
                            if v > top.get((i, j), -9):
                                top[(i, j)] = v
        wide = {}                                       # a body lies on the highest thing under it
        for (i, j), v in top.items():
            for a in range(-2, 3):
                for b in range(-2, 3):
                    if v > wide.get((i + a, j + b), -9):
                        wide[(i + a, j + b)] = v
        for _ in range(3):
            old, wide = wide, {}
            for (i, j), v in old.items():
                vs = [old[k] for k in ((i + 1, j), (i - 1, j), (i, j + 1), (i, j - 1)) if k in old]
                wide[(i, j)] = (v + sum(vs) / len(vs)) * .5 if vs else v
        core = set(top)
        return {k: v for k, v in wide.items() if k in core or sum((k[0] + a, k[1] + b) in core for a in (-1, 0, 1) for b in (-1, 0, 1)) >= 3}

    def walks(self, n, many, seed=5):
        """Closed ways over the front and the back of the first n: down, round, up again, round. Each is a list of places and turns, evenly in time."""
        rnd, out, faces = random.Random(seed + n), [], {w: self.face(n, w) for w in (1, -1)}

        def far(f, x, y):                               # between the cells
            i, j = math.floor(x / CELL), math.floor(y / CELL)
            u, v = x / CELL - i, y / CELL - j
            q = [f.get(k) for k in ((i, j), (i + 1, j), (i, j + 1), (i + 1, j + 1))]
            return None if None in q else (q[0] * (1 - u) + q[1] * u) * (1 - v) + (q[2] * (1 - u) + q[3] * u) * v
        shut = {1: set(), -1: set()}                    # where nobody goes: over a soldier's face, and over another's way

        def close(w, x, y, wide):
            k = math.ceil(wide / CELL)
            for i in range(round(x / CELL) - k, round(x / CELL) + k + 1):
                for j in range(round(y / CELL) - k, round(y / CELL) + k + 1):
                    if math.hypot(i * CELL - x, j * CELL - y) < wide:
                        shut[w].add((i, j))
        for me in self.meta[:n]:
            if me['sh'].size == 'soldier':
                for q, _ in me['sh'].balls[:4]:
                    p = add(me['at'], fast(me['m'], q))
                    for w in (1, -1):
                        if w * p[2] > (far(faces[w], p[0], p[1]) or 9) - .05:
                            close(w, p[0], p[1], .05)
        tries = 0
        while len(out) < many and tries < 900000:
            tries += 1
            size, w = rnd.choices(('small', 'medium'), (.55, .45))[0], 1 if rnd.random() < .62 else -1
            f, u = faces[w], UNIT[size]
            bend, lean, turn = rnd.uniform(.065, .115) * (1 if size == 'medium' else .85), math.radians(rnd.gauss(0, 24)), rnd.choice((-1, 1))
            if tries < 200000:                          # (long ways first; the thinner the curtain, the shorter they have to be)
                long = rnd.uniform(.25, .8)
            else:
                long = rnd.uniform(.08, .4)
            cx, cy = rnd.uniform(-1.05, 1.05), rnd.uniform(.6, 1.85)
            round_, steps, flat = 2 * long + 2 * math.pi * bend, 96, []
            for i in range(steps):
                d = round_ * i / steps
                if d < long:
                    x, y = -bend, long / 2 - d
                elif d < long + math.pi * bend:
                    t = (d - long) / bend
                    x, y = -bend * math.cos(t), -long / 2 - bend * math.sin(t)
                elif d < 2 * long + math.pi * bend:
                    x, y = bend, d - math.pi * bend - 1.5 * long
                else:
                    t = (d - 2 * long - math.pi * bend) / bend
                    x, y = bend * math.cos(t), long / 2 + bend * math.sin(t)
                x += .022 * math.sin(4 * math.pi * i / steps + cx * 9)                 # nobody goes along a ruler
                x, y = cx + turn * x * math.cos(lean) - y * math.sin(lean), cy + turn * x * math.sin(lean) + y * math.cos(lean)
                z = far(f, x, y) if y < ROOF - .06 and (round(x / CELL), round(y / CELL)) not in shut[w] else None
                if z is None:
                    break
                flat.append((x, y, z))
            if len(flat) < steps:
                continue
            zs = [p[2] - .008 for p in flat]
            for _ in range(2):
                zs = [max(z, (zs[i - 1] + zs[(i + 1) % steps]) / 2) * .5 + (zs[i - 1] + zs[(i + 1) % steps]) * .25 for i, z in enumerate(zs)]
            on = [[x, y, w * z] for (x, y, _), z in zip(flat, zs)]
            ahead = [unit(sub(on[(i + 2) % steps], on[i - 2])) for i in range(steps)]
            if min(dot(ahead[i], ahead[i - 1]) for i in range(steps)) < math.cos(math.radians(22)):
                continue
            if any(min([math.dist(p, b[:3]) - b[3] for b in self.around(p, .1) if b[4] < n] or [1]) > .066 for p in on[::2]):       # (over a gap she would float)
                continue
            path = []
            for (x, y, z), a in zip(on, ahead):
                e = .05                                 # the slope under her, from a little further round
                g = [far(f, x + dx, y + dy) for dx, dy in ((e, 0), (-e, 0), (0, e), (0, -e))]
                sx = 0 if None in g[:2] else max(-.8, min(.8, (g[0] - g[1]) / (2 * e)))
                sy = 0 if None in g[2:] else max(-.8, min(.8, (g[2] - g[3]) / (2 * e)))
                m = basis(a, [-sx, -sy, w])
                path.append([*sub([x, y, z], fast(m, [0, 0, u])), *quat(m)])
            for i in range(1, steps):                   # turns the short way round
                if sum(p * q for p, q in zip(path[i][3:], path[i - 1][3:])) < 0:
                    path[i][3:] = [-v for v in path[i][3:]]
            along = [0.0]
            for i in range(steps):
                along.append(along[-1] + math.dist(on[i], on[(i + 1) % steps]))
            way = along[-1]
            pace = {'small': .14, 'medium': .17}[size] * rnd.uniform(.85, 1.2)         # blocks a second, and now and then she stops and feels
            stops = [(rnd.uniform(.05, .95) * way, rnd.uniform(.5, 1.5)) for _ in range(max(1, round(way / .45)))]
            loops = round(way / (3.2 / .62 * u))

            def clock(d):                               # when she is d blocks along
                t = d / pace
                for q, long_ in stops:
                    k = min(1.0, max(0.0, (d - q) / .035 + .5))
                    t += long_ * k * k * (3 - 2 * k)
                return t
            fine = [way * k / 1200 for k in range(1201)]
            times = [clock(d) for d in fine]
            whole, keys, j, i = times[-1], [], 0, 0
            count = min(240, max(96, round(whole * 12)))
            for k in range(count):
                t = whole * k / count
                while times[j + 1] < t:
                    j += 1
                d = fine[j] + (fine[j + 1] - fine[j]) * (t - times[j]) / max(1e-9, times[j + 1] - times[j])
                while along[i + 1] < d:
                    i += 1
                x = (d - along[i]) / max(1e-9, along[i + 1] - along[i])
                p, q = path[i], path[(i + 1) % steps]
                if sum(a * b for a, b in zip(p[3:], q[3:])) < 0:
                    q = q[:3] + [-v for v in q[3:]]
                v = [a + (b - a) * x for a, b in zip(p, q)]
                k2 = math.sqrt(sum(a * a for a in v[3:]))
                keys.append([*(round(a, 4) for a in v[:3]), *(round(a / k2, 4) for a in v[3:]), round(loops * d / way, 3)])
            dt = whole / count
            if max(2 * math.degrees(math.acos(min(1.0, abs(sum(a * b for a, b in zip(keys[k][3:7], keys[k - 1][3:7])))))) for k in range(count)) / dt > 330:
                continue
            for x, y, _ in flat[::2]:
                close(w, x, y, .053)
            out.append({'size': size, 'pose': 'climb', 'seconds': round(whole, 2), 'steps': loops, 'path': keys})
        return out

    # --- how much light gets in to each, with n ants there
    def light(self, counts):
        cell, rays = .035, []
        for i in range(26):
            y = 1 - 2 * (i + .5) / 26
            a = i * 2.39996
            q = math.sqrt(1 - y * y)
            rays.append((q * math.cos(a), y, q * math.sin(a)))
        out = [[] for _ in self.slots]
        for n in counts:
            grid = {}
            for me in self.meta[:n]:
                for c, r in me['sh'].balls:
                    p = add(me['at'], app(me['m'], c))
                    k = (math.floor(p[0] / cell), math.floor(p[1] / cell), math.floor(p[2] / cell))
                    grid[k] = min(1.0, grid.get(k, 0) + (r / cell) ** 3 * 4.2)
            for j, me in enumerate(self.meta):
                if j >= n:
                    out[j].append(None)
                    continue
                o = add(me['mid'], app(me['m'], [0, .035, 0]))
                tot = got = 0.0
                for d in rays:
                    if o[1] + d[1] > ROOF + 5:
                        continue
                    w = 1.15 + d[1] * .35 + dot(d, app(me['m'], [0, 1, 0])) * .8
                    if w <= 0:
                        continue
                    go, s = 1.0, .05
                    while s < .8 and go > .04:
                        p = add(o, mulv(d, s))
                        if p[1] > ROOF:
                            go *= .55
                            break
                        go *= 1 - .8 * grid.get((math.floor(p[0] / cell), math.floor(p[1] / cell), math.floor(p[2] / cell)), 0)
                        s += cell
                    tot += w
                    got += w * go
                x = min(1.0, max(0.0, (got / tot * 1.35 - .42) / .50))                              # the inside black, the outside clear
                x = max(.03, x * x * (3 - 2 * x))
                out[j].append(round(x * (.85 if me['sh'].size == 'grub' else 1), 2))
        return out


# --- where they lie after a fright --------------------------------------------------------------------------------------
def fallen(slots, seed=7):
    """slot['fallen'] = [x, y, z, yaw]: her place on the floor when all have dropped: ragged and in clumps, thickest round the queen, there also on each other.
    Upright, yaw as a turn about y (0: head to -z). Any first n are a whole heap."""
    rnd, taken = random.Random(seed), {}
    long, wide, _, lie = QUEEN
    long += .07
    size_of = {'small': (.080, .022), 'medium': (.105, .030), 'soldier': (.135, .048), 'grub': (.05, .035)}     # half as long as she is, half as wide (legs go between legs)

    def from_queen(x, z):                               # blocks to her side
        z -= .05
        a, b = x * math.cos(lie) - z * math.sin(lie), x * math.sin(lie) + z * math.cos(lie)
        k = max(0.0, (abs(a) - long * .6) / (long * .4))        # (she tapers towards both ends)
        w = wide - (wide - .05) * min(1, k) ** 2
        return math.hypot(max(0, abs(a) - long), max(0, abs(b) - w)) or abs(b) - w

    def in_her(x, z, yaw, size):                        # the queen herself keeps her place (her own model is longer behind than QUEEN says)
        l, w = size_of[size]
        return any(from_queen(x - math.sin(yaw) * a * l, z - math.cos(yaw) * a * l) < w + .01 for a in (-1.1, -.5, 0, .5, 1.1))
    clumps = [(rnd.gauss(0, .62), .05 + rnd.gauss(0, .42), rnd.uniform(.07, .20)) for _ in range(17)] + [(rnd.gauss(0, 1.1), .25 + rnd.gauss(0, .7), rnd.uniform(.08, .22)) for _ in range(16)]
    rays = [(rnd.uniform(0, 2 * math.pi), rnd.uniform(.35, 1.0)) for _ in range(9)]                         # tongues that run out from the heap

    waves = [(k, rnd.uniform(0, 6.3), .11 / k ** .35) for k in (2, 3, 5, 7, 11, 17)]

    def edge(a):                                        # the ragged outline of the heap
        return max(.45, min(.93, .74 + sum(h * math.sin(k * a + b) for k, b, h in waves)))

    def wish(x, z, n):                                  # how gladly somebody lies here
        d, a = from_queen(x, z), math.atan2(z - .05, x * .8)
        reach = .14 + .24 * (n / 1000) ** .5 + sum(v * .42 * math.exp(-((a - b + math.pi) % (2 * math.pi) - math.pi) ** 2 / .05) for b, v in rays)
        return math.exp(-(max(0, d) / reach) ** 1.5) * .9 + max(math.exp(-((x - p) ** 2 + (z - q) ** 2) / w ** 2) for p, q, w in clumps) * .75 * math.exp(-max(0, d) / 1.2)

    def low(x, z, yaw, size):                           # on how many she would lie
        l, w = size_of[size]
        hx, hz, top = -math.sin(yaw), -math.cos(yaw), -1
        for i in range(math.floor((x - .3) / .15), math.floor((x + .3) / .15) + 1):
            for j in range(math.floor((z - .3) / .15), math.floor((z + .3) / .15) + 1):
                for X, Z, HX, HZ, L, W, up in taken.get((i, j), ()):
                    if up > top and any((x + hx * a * l - X - HX * b * L) ** 2 + (z + hz * a * l - Z - HZ * b * L) ** 2 < (w + W) ** 2 for a in (-.7, 0, .7) for b in (-.7, 0, .7)):
                        top = up
        return top + 1
    for n, s in enumerate(slots):
        x0, z0, best = s['at'][0], s['at'][2], None
        small = n < 1000                                # (a young nest is 3 wide and 2 deep)
        stray = rnd.random() < .17                      # some run on, away from the heap
        for go in range(400):
            if go > 60 and best:
                break
            far = abs(rnd.gauss(0, .30 + .002 * go + .35 * stray))
            a = rnd.uniform(0, 2 * math.pi)
            x, z = x0 + far * math.cos(a) * 1.5, z0 + far * math.sin(a) * 1.5
            if go < 60 and not stray and rnd.random() < .5:             # (towards the queen, most of them)
                k = rnd.random() * .8
                x, z = x * (1 - k), (z - .05) * (1 - k) + .05
            if math.hypot(x / (1.36 if small else 1.84), (z - .05) / (.80 if small else .94 if z < 0 else 1.5)) > (1 if stray else edge(math.atan2(z - .05, x)) + rnd.random() * .14) or from_queen(x, z) < .035:
                continue
            out = math.atan2(-(x - x0 * .3), -(z - .05))
            yaw = out + rnd.gauss(0, .9) + (math.pi if rnd.random() < .2 else 0)
            if in_her(x, z, yaw, s['size']):
                continue
            up = low(x, z, yaw, s['size'])
            q = wish(x, z, n + 1) - (.15 if up < 3 else .24) * up + rnd.random() * .16
            if up > 5:
                q -= 3
            if stray:
                q = min(.6, from_queen(x, z)) - up + .5 * max(math.exp(-((x - p) ** 2 + (z - o) ** 2) / w ** 2) for p, o, w in clumps)
            if best is None or q > best[0]:
                best = (q, x, z, yaw, up)
        _, x, z, yaw, up = best
        l, w = size_of[s['size']]
        taken.setdefault((math.floor(x / .15), math.floor(z / .15)), []).append((x, z, -math.sin(yaw), -math.cos(yaw), l, w, up))
        # (a deep heap settles: never much higher than the queen's back)
        s['fallen'] = [round(x, 3), round(.26 * (1 - math.exp(-up * .045 / .26)), 3), round(z, 3), round((yaw + math.pi) % (2 * math.pi) - math.pi, 3)]


COUNTS = (100, 250, 500, 1000, 1500, 2000)
CLIMBERS = {100: 3, 175: 5, 250: 7, 375: 9, 500: 12, 625: 14, 750: 16, 875: 18, 1000: 20, 1250: 24, 1500: 28, 1750: 31, 2000: 34}      # so many climb about, from so many ants on
MOTION = {'breathe': {'seconds': 6.0, 'out': .075}, 'sway': {'seconds': [11.0, 7.3], 'far': [.055, .034]}, 'stands': [.25, 1.15],
          'shiver': {'speed': .9, 'seconds': .9, 'reach': 2.6, 'far': .006, 'turn': .11, 'hertz': 11.0, 'slow': 3.4, 'up': .035, 'in_': .07,
                     'stare': {'reach': 1.5, 'after': .2, 'in': .42, 'seconds': 2.8, 'out': .9}}}


def check_points(cur, poses):
    """Where a few bones' turning points lie in the room in the first frame of their pose: for a test in the game that it turns and places as this does."""
    out, hangers = [], {k: da.Ant(k, size=1.0) for k in ('small', 'medium', 'soldier')}
    for i in (0, 7, 40, 150, 333):
        s, m = cur.slots[i], cur.meta[i]
        if s['size'] == 'grub':
            continue
        a, pose = hangers[s['size']], {b: (v[:3], v[3:], (1, 1, 1)) for b, v in poses[s['size']][s['pose']]['frames'][0].items()}
        for bone in ('leg_l1_foot', 'head', 'gaster_back'):
            q = a.model.world(bone, tuple(a.pivot[bone]), pose)
            u = UNIT[s['size']]
            out.append({'slot': i, 'bone': bone, 'at': [round(v, 4) for v in add(m['at'], fast(m['m'], [-q[0] * u, q[1] * u, q[2] * u]))]})
    return out


def kept(seed):
    return Path(tempfile.gettempdir()) / f'driver_ants_curtain_{seed}.pickle'


def grown(seed, wide):
    """The first thousand, and then the great one round them (each kept, so that many great ones can be tried round the same thousand)."""
    if not kept(seed).exists():
        cur = Curtain(seed).grow(N)
        cur.settle()
        cur.settle()
        kept(seed).write_bytes(pickle.dumps(cur))
    cur = pickle.loads(kept(seed).read_bytes()).widen(wide).grow(FULL)
    print(wide, 'grown', len(cur.slots), flush=True)
    cur.settle()
    cur.settle()
    kept(f'{seed}_{wide}').write_bytes(pickle.dumps(cur))
    return cur


def cur_light(cur, n):
    return cur.light((n,))


def cur_walks(cur, n, k):
    return cur.walks(n, k)


def write(cur, poses, out=OUT):
    with Pool(8) as pool:                               # each number of ants for itself, side by side
        lights = pool.starmap(cur_light, [(cur, n) for n in COUNTS], 1)
        walks = pool.starmap(cur_walks, [(cur, n, k) for n, k in CLIMBERS.items()], 1)
    for i, s in enumerate(cur.slots):
        s['open'] = [l[i][0] for l in lights]
    fallen(cur.slots)
    cur.roots = [q for q in cur.roots if q['to'][1] > .36]          # (none may stand on the queen's back)
    goes_on = {tuple(q['from']) for q in cur.roots}
    cur.roots = [q if tuple(q['to']) in goes_on or q['thick'] < .012 else dict(q, thick=round(q['thick'] * .5, 4)) for q in cur.roots]    # (a cut one ends thin)
    data = {'about': 'The living curtain of the driver ants. Made by tools/driver_ants_curtain.py: never edit by hand. docs/plans/driver-ants-game/curtain.md',
            'unit': {k: round(UNIT[k], 6) for k in ('small', 'medium', 'soldier', 'grub', 'queen')}, 'counts': list(COUNTS), 'check': check_points(cur, poses), 'motion': MOTION, 'roof': ROOF,
            'roots': cur.roots, 'poses': poses, 'slots': cur.slots, 'walks': {str(n): w for n, w in zip(CLIMBERS, walks)}}
    out.parent.mkdir(parents=True, exist_ok=True)
    body = json.dumps({k: v for k, v in data.items() if k not in ('slots', 'poses', 'roots', 'walks')}, indent=1)[:-2]
    lines = [body + ',', ' "roots": [', ',\n'.join('  ' + json.dumps(r) for r in data['roots']), ' ],', ' "poses": {']
    lines.append(',\n'.join(f'  {json.dumps(s)}: {{\n' + ',\n'.join(
        f'   {json.dumps(n)}: ' + json.dumps(p, separators=(',', ':')) for n, p in ps.items()) + '\n  }' for s, ps in poses.items()))
    lines += [' },', ' "walks": {', ',\n'.join(f'  "{n}": [\n' + ',\n'.join('   ' + json.dumps(w, separators=(',', ':')) for w in ws) + '\n  ]' for n, ws in data['walks'].items())]
    lines += [' },', ' "slots": [', ',\n'.join('  ' + json.dumps(s) for s in data['slots']), ' ]', '}']
    out.write_text('\n'.join(lines) + '\n', encoding='utf-8', newline='\n')
    json.loads(out.read_text(encoding='utf-8'))
    return data


def one_to_see(wide, out):
    cur = grown(SEED, wide)
    for s, l in zip(cur.slots, cur.light((FULL,))):
        s['open'] = [l[0]] * len(COUNTS)
    fallen(cur.slots)
    out.write_text(json.dumps({'unit': UNIT, 'motion': MOTION, 'counts': COUNTS, 'roof': ROOF, 'roots': cur.roots, 'poses': all_poses()[0], 'walks': {}, 'slots': cur.slots}), encoding='utf-8')
    report(cur)


def report(cur):
    n = len(cur.slots)
    air = [0] * 7
    for s, m in zip(cur.slots, cur.meta):
        if s['size'] != 'grub':
            air[len(m['sh'].holds) - len(m['claws'])] += 1
    print(n, 'ants;', {k: sum(s['size'] == k for s in cur.slots) for k in ('small', 'medium', 'soldier', 'grub')}, {k: sum(s['layer'] == k for s in cur.slots) for k in ('core', 'skin', 'fringe')})
    print('claws that should hold and do not, 0 to 6 of them:', air, ' in all', sum(i * v for i, v in enumerate(air)), 'of', sum(len(m['sh'].holds) for m in cur.meta))
    print('ropes:', [(r['n'], round(ROOF - r['low'], 2)) for r in cur.ropes])


def check():
    """Looks the written file over: the order, a way up to the roof for everybody, how near each holding claw is to somebody over the whole loop, and bodies in bodies."""
    data = json.loads(OUT.read_text(encoding='utf-8'))
    slots, faults = data['slots'], []
    for i, s in enumerate(slots):
        if any(h >= i for h in s['holds']):
            faults.append(f'{i} holds on to a later one: {s["holds"]}')
    c = Curtain()
    c.queen()
    models = {k: Hanger(k) for k in ('small', 'medium', 'soldier')}
    made, placed = {}, []
    for i, s in enumerate(slots):                       # each at five moments of her loop
        key = (s['size'], s['pose'])
        if key not in made:
            if s['size'] == 'grub':
                made[key] = [c.shapes[('grub', 'curl')]]
            else:
                p = data['poses'][s['size']][s['pose']]
                fs = p['frames']
                made[key] = [Shape(models[s['size']], s['pose'], {b: (v[:3], v[3:], (1, 1, 1)) for b, v in fs[len(fs) * k // 5].items()}, p['holds']) for k in range(5)]
        x, y, z, w = s['turn']
        m = [[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
             [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]
        placed.append((m, s['at'], made[key]))
        c.slots.append(s)
        for q, r in made[key][0].balls:
            c.ball(add(s['at'], fast(m, q)), r, i)
        for q in made[key][0].sticks:
            c.sticks.put(add(s['at'], fast(m, q)), i)
    air, deep, claws, loose = {}, [], 0, []
    for i, (m, at, shs) in enumerate(placed):
        sh = shs[0]
        near = [b for b in c.around(add(at, fast(m, sh.mid)), .3) if b[4] != i]
        worst = max([0] + [1 - math.dist(p, b[:3]) / (r + b[3]) for q, r in sh.balls for p in [add(at, fast(m, q))] for b in near])
        if worst > .3:
            deep.append((round(worst, 2), i, sh.size, sh.name))
        if sh.size == 'grub':
            continue
        best = {}
        for sh in shs:
            for k in sh.holds:
                p = add(at, fast(m, sh.claws[k]))
                d = min([abs(ROOF - p[1])] + [math.dist(p, b[:3]) - b[3] for b in near] + [math.dist(p, q) - .003 for q, w in c.sticks.near(p, .03) if w != i])
                best[k] = min(best.get(k, 9), d)
        claws += len(best)
        n = sum(d > .02 for d in best.values())
        if n:
            air[(sh.size, sh.name)] = air.get((sh.size, sh.name), 0) + n
        if len(best) - n < 2:
            loose.append(i)
    print(len(slots), 'places;', len(faults), 'faults in the order', faults[:3])
    print('claws more than 0.02 blocks from anybody:', sum(air.values()), 'of', claws, sorted(air.items(), key=lambda v: -v[1])[:8])
    print('fewer than two claws on somebody:', len(loose), loose[:12])
    print('bodies deep in each other (over 0.3 of touching):', len(deep), sorted(deep, reverse=True)[:8])


if __name__ == '__main__':
    if len(sys.argv) > 1 and sys.argv[1] == 'poses':
        import driver_ants_curtain_film as film
        film.pose_sheet(sys.argv[2], *all_poses())
    elif sys.argv[1:] == ['check']:
        check()
    elif sys.argv[1:2] == ['seeds']:                        # several at once, each into a file of its own, to choose from by eye: seeds FOLDER 1 2 3
        with Pool(len(sys.argv) - 3) as pool:
            pool.starmap(one_to_see, [(int(k), Path(sys.argv[2]) / f'{k}.json') for k in sys.argv[3:]], 1)
    else:                                               # "again": the ants of the last run, only the light, the ways and the numbers anew
        t0 = time.time()
        if sys.argv[1:] == ['again'] and kept(f'{SEED}_{WIDE}').exists():
            cur = pickle.loads(kept(f'{SEED}_{WIDE}').read_bytes())
        else:
            cur = grown(SEED, WIDE)
        cur.no_planks()
        cur.on_the_floor()
        cur.last_ones()
        report(cur)
        print(f'grown, {time.time() - t0:.0f} s', flush=True)
        ps, _ = all_poses()
        data = write(cur, ps)
        print('walks:', {k: len(v) for k, v in data['walks'].items()})
        print(f'{OUT.stat().st_size / 1e6:.2f} MB, {time.time() - t0:.0f} s')
