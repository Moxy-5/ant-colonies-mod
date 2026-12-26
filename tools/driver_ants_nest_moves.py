"""The driver ants' clips for life in the nest (2026-12-23; docs/plans/driver-ants-game/nest-plan.md, clips.md): digging a slope, taking a crumb and
laying it down by the grubs, pressing close round the queen, passing with food, cleaning a sister, dozing and being woken.

No film stands behind these: they are made here, with the swipe film's own worker (sw.Worker), who is told where her jaws and feeler tips go and
solves the rest. Made and written by driver_ant_clips.py, which calls sign_up; every clip's reason and place is in clips.md.

    python tools/driver_ants_nest_moves.py OUT.png who clip [n [from to]]        a sheet of her as the clip has her (key poses, to look at)
    python tools/driver_ants_nest_moves.py OUT.png who clip black                the same as black shapes

Places are (to her left, up, ahead of her middle) in the medium worker's units, and are made to fit the others (dc.FIT). Seen on real ants: the queen's
ants keep their mouths on her belly and lick and stroke her (Schneirla 1944; Rettenmeyer 1963); one that is cleaned stands still, and the cleaner's
feeler tips stay close together beside her jaws (Nilsson-Moller 2018); a sleeper's feelers are folded, and a push from a sister wakes her (Cassill
2009). All else, and every timing, is a pick.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import driver_ants_swipe as sw  # noqa: E402

smooth, W = sw.smooth, sw.W
dc = None                                           # driver_ant_clips, given by sign_up

STAND = dict(jaw=(0, 1.6, 8.3), pitch=0, chest=-3, head=(-9, 0, 0), roll=0, waist=0, belly=2, jaws=2, feel_l=(3.1, .9, 7.6), feel_r=(-3.2, .9, 7.5))     # about as she rests in `idle`
LADEN = dict(jaw=(0, 4.3, 8.0), pitch=2, chest=0, head=(8, 0, 0), roll=0, waist=0, belly=4, jaws=25, feel_l=(4.6, 5.0, 8.4), feel_r=(-4.6, 5.2, 8.2))    # as `carry` holds her head
BIG = 25                                            # how far the jaws stand open with a load


def laden(name):
    """Just where `carry` holds her head over `idle`, so that the crumb does not jump from the one clip to the other (measured on the clip files)."""
    return dict(LADEN, jaw=(0, 4.0, 8.7) if name == 'soldier' else (0, 3.1, 8.8))


class Mover(sw.Worker):
    """The swipe's worker. deep: from when to when her front feet may go below the ground, for there is a hole then."""
    deep = None
    base = {}                                       # feet that stand elsewhere all through the clip: {leg: (left, up, ahead)}

    def feet_at(self, t, feet):
        feet = {k: tuple(p + q for p, q in zip(v, self.base.get(k, (0, 0, 0)))) for k, v in feet.items()}
        out = super().feet_at(t, feet)
        if self.deep and self.deep[0] < t < self.deep[1]:
            w = smooth((t - self.deep[0]) / .1) * smooth((self.deep[1] - t) / .1)
            for k in ('l1', 'r1'):
                keys = self.front.get(k, ())
                near = [q for q in keys if q[1] is not None]
                if near and near[0][0] < t < near[-1][0]:
                    y = sw.curve([(q[0], q[1]) for q in near], t)[1]
                    out[k] = (out[k][0], min(out[k][1], (y - self.a.tip[k][1]) * w + out[k][1] * (1 - w)), out[k][2])
        return out


def mover(name, start, tracks, end=None, front=None, steps=None, extra=None):
    """tracks: what differs from `start`, each [(second, value[, power])]; before the first and (end given) after the last key she is as in start / end."""
    full = {}
    for k, v0 in start.items():
        keys = [(q[0], *q[1:]) for q in tracks.get(k, [])]
        if not keys or keys[0][0] > 0:
            keys = [(0.0, v0)] + keys
        if end:
            when, pose = end
            keys = [q for q in keys if q[0] < when - .05] + [(when, pose[k])]
        full[k] = keys
    k = dc.FIT[name][0]
    dc.dg.GRIP = dc.JAWS[name]
    front = {n: [(t, None if p is None else tuple(v * k for v in p), toe) for t, p, toe in keys] for n, keys in (front or {}).items()}
    steps = {n: [(a, b, tuple(v * k for v in to), high * k) for a, b, to, high in q] for n, q in (steps or {}).items()}
    return Mover(name, (0.0, 0.0, 0.0), [], dc.fitted(full, name), front, steps, extra, name)


def take(w, length, loop=False, marks=None, **kw):
    t = dc.Take(w.a, w.pose, length, loop, **kw)
    t.marks, t.worker = marks or {}, w
    if w.a.name == 'soldier':
        t.mend = (dc.feelers_out, dc.feelers_dry)
    else:
        t.mend = (dc.feelers_dry,)
    return t


# --- digging the slope: the approved swipe, struck at the ground --------------------------------------------------------------
EDGE = 6.5                                          # the near edge of the cubes she breaks, ahead of her middle


def dig_down(name):
    """The swipe's own beat (feel, bite, strokes by turns, the break, the last stroke), but the soil lies before her feet: her nose is down, her back end up,
    like a dog at a rabbit hole. The strokes land ahead, rake back under her and leave by her hind legs; once the cubes are broken she reaches down into the hole."""
    small = name == 'small'
    sw.GIVE, sw.STROKES = (3, 8) if small else (4, 11)
    sw.BREAK, sw.LAST = sw.contact(sw.GIVE), sw.contact(sw.STROKES - 1)
    sw.BOUTS = [(dc.BITE, 1, 0.0)]
    b, B, L = dc.BITE, sw.BREAK, sw.LAST
    e, end = L + .16, dc.BITE + L + .68
    at = lambda *ks: [(b + k[0], *k[1:]) for k in ks]  # noqa: E731
    J = {'jaw': at((-.75, (0, 1.9, 7.6)), (-.55, (.8, 2.3, 8.0)), (-.32, (-.6, 1.5, 7.9)), (-.12, (0, 3.0, 7.4)), (0, (0, -1.0, 8.4), 1.5), (.12, (0, -1.0, 8.4)), (.21, (.25, -.7, 8.3)), (.30, (-.2, -.8, 8.3)),
                   (.42, (0, 1.2, 7.3), .7), (.55, (0, 1.7, 7.4)), (B - .02, (0, 1.6, 7.4)), (B + .22, (0, .4, 7.6)), (L - .1, (0, .3, 7.7)), (e - .02, (0, 2.2, 7.6))),
         'pitch': at((-.75, -1), (-.12, 2), (0, -7, 1.5), (.12, -7), (.42, -8), (.55, -9), (B + .22, -10), (L, -10), (e + .2, -1)),
         'chest': at((-.75, -3), (0, -4), (.42, -3), (.55, -3), (B + .22, -5), (L, -5), (e + .2, -3)),
         'head': at((-.75, (-10, 0, 0)), (-.55, (-8, 7, -3)), (-.32, (-14, -6, 3)), (-.12, (-6, 0, 0)), (0, (-34, 0, 0), 1.5), (.12, (-34, 0, 0)), (.21, (-31, 6, 12)), (.30, (-31, -6, -12)), (.42, (-20, 0, 0), .7), (.55, (-17, 0, 0)),
                    (B, (-17, 0, 0)), (B + .22, (-27, 0, 0)), (L, (-28, 0, 0)), (e + .2, (-9, 0, 0))),
         'roll': at((-.12, 0), (.21, 2), (.30, -2), (.42, 0)),
         'waist': at((-.75, -1), (-.12, 2), (.06, -10), (.42, -8), (.6, -8), (L, -8), (e + .25, -2)),
         'belly': at((-.75, 3), (0, 1), (.42, 2), (.65, -6), (L, -6), (e + .3, 4)),
         'jaws': at((-.3, 2), (-.12, 32), (0, 30), (.10, 11), (.32, 11), (.45, 20), (.62, 5), (e, 3)),
         'feel_l': at((-.75, (2.9, .6, 9.4)), (-.65, (2.9, .6, 9.4)), (-.53, (1.6, 2.6, 9.0)), (-.44, (1.5, .5, 9.8)), (-.36, (1.5, .5, 9.8)), (-.12, (4.0, 4.6, 6.4)), (.12, (4.6, 4.2, 5.6)), (.45, (5.6, 5.4, 3.2)), (e, (5.6, 5.4, 3.2)), (e + .25, (3.6, 2.2, 7.6))),
         'feel_r': at((-.75, (-2.6, 2.6, 8.4)), (-.62, (-1.9, .5, 9.2)), (-.54, (-1.9, .5, 9.2)), (-.42, (-3.0, 2.2, 8.6)), (-.32, (-3.3, .5, 8.8)), (-.25, (-3.3, .5, 8.8)), (-.08, (-4.0, 4.6, 6.4)), (.12, (-4.6, 4.2, 5.6)), (.50, (-5.6, 6.6, 3.8)),
                      (e, (-5.6, 6.6, 3.8)), (e + .30, (-3.6, 2.2, 7.5)))}
    front = {}
    for s, side in (('l1', 1), ('r1', -1)):
        ks = [k for k in range(sw.STROKES) if (k % 2 == 0) == (side > 0)]
        keys = [(sw.contact(ks[0]) - .32, None, 0), (sw.contact(ks[0]) - .13, (3.9, 3.6, 7.0), 10)]
        for k in ks:
            c, low, far = sw.contact(k), .4 if k <= sw.GIVE else -1.0 - .3 * (k % 2), 8.8 - .3 * (k % 3)
            keys += [(c, (2.9, low + .5, far), 55), (c + .035, (2.8, low, far - .6), 45), (c + .085, (2.4, max(low, -.4) + .1, EDGE - .3), 20), (c + .115, (2.1, .45, 4.0), -5), (c + .165, (2.1, .5, 2.4), -30), (c + .200, (2.9, 1.3, 2.0), -35),
                     (c + .245, (4.0, 2.8, 3.6), -15), (c + .295, (3.9, 3.5, 6.2), 15)]
        stop = sw.contact(ks[-1]) + .245
        keys = [q for q in keys if q[0] < stop + .01] + [(stop + .17, None, 0)]
        front[s] = [(b + t, None if p is None else (side * p[0], p[1], p[2]), toe) for t, p, toe in keys]
    _, _, brace = sw.bout(b)
    w = mover(name, STAND, J, (end, STAND), front, brace, sw.flurry)
    w.deep = (b + B - .02, b + L + .22)
    rate = dc.QUICK if small else 1.0
    t = take(w, end / rate, True, {'break': round((b + B) / rate, 2)}, rate=rate, close=.2, soft=2 if small else 1, fps=60)
    return t


# --- a crumb of food: taken, and laid down by the grubs ---------------------------------------------------------------------------
CRUMB = (0, 1.1, 9.6)                               # where it lies: ahead of her jaws


def pick_up(name):
    """Two quick touches of the feelers, jaws round it, up with it: the head rises a little too far, sinks under the weight, and a front foot takes its weight again."""
    f, laden_ = BIG, laden(name)
    T = {'feel_l': [(0, (3.1, 1.2, 8.0)), (.11, (1.7, 1.5, 9.8)), (.17, (1.7, 1.5, 9.8)), (.27, (2.6, 3.4, 9.0)), (.36, (1.8, 1.9, 9.6)), (.42, (2.4, 2.4, 9.2)), (.56, (4.4, 4.2, 7.4)), (.90, (5.2, 7.2, 8.0)), (1.12, (4.5, 4.7, 8.5))],
         'feel_r': [(0, (-3.2, 1.0, 7.8)), (.08, (-3.0, 2.8, 8.6)), (.21, (-1.7, 1.4, 9.8)), (.28, (-1.7, 1.4, 9.8)), (.46, (-3.6, 3.6, 8.2)), (.60, (-4.6, 4.2, 7.2)), (.95, (-5.2, 7.0, 7.8)), (1.18, (-4.5, 4.9, 8.3))],
         'jaw': [(0, (0, 2.0, 8.2)), (.20, (.35, 2.5, 7.9)), (.40, (0, 2.3, 7.4)), (.54, (0, .85, 9.7), 1.4), (.64, (0, .85, 9.7)), (.88, (0, 5.0, 7.9), .75), (1.08, (0, 2.7, 8.7)), (1.26, laden_['jaw'])],
         'pitch': [(.4, 0), (.56, -3, 1.4), (.64, -3), (.86, 6, .75), (1.06, 1), (1.26, 2)],
         'chest': [(.4, -3), (.56, -5), (.64, -5), (.88, 5, .75), (1.08, -1), (1.28, 0)],
         'head': [(0, (-9, 0, 0)), (.20, (-7, 5, -3)), (.40, (-4, 0, 0)), (.54, (-13, 0, 0), 1.4), (.64, (-13, 0, 0)), (.88, (15, 0, 0), .75), (1.08, (5, 0, 0)), (1.28, (8, 0, 0))],
         'waist': [(.45, 0), (.62, 4), (.92, -9), (1.15, 3), (1.3, 0)], 'belly': [(.5, 2), (.66, 4), (.96, -3), (1.2, 7), (1.34, 4)],
         'jaws': [(.24, 2), (.42, 44), (.52, 44), (.60, f), (1.3, f)]}
    w = mover(name, STAND, T, (1.36, laden_), None, {'r1': [(.40, .52, (-.5, 0, .9), .9), (1.10, 1.24, (0, 0, 0), .9)]})
    return take(w, 1.4, marks={'up': .60})


def lay_down(name):
    """She comes with the crumb: one feeler finds the grub first, she lowers the crumb close to it, lets go, pushes it nearer with shut jaws, and touches the grub once more."""
    f, laden_ = BIG, laden(name)
    T = {'feel_l': [(0, LADEN['feel_l']), (.22, (2.4, 3.4, 10.6)), (.32, (2.4, 3.4, 10.6)), (.46, (3.8, 5.0, 9.6)), (.9, (4.4, 4.0, 8.2)), (1.30, (4.4, 4.4, 8.0)), (1.52, (2.2, 3.2, 10.8)), (1.60, (2.2, 3.2, 10.8)), (1.70, (2.5, 4.4, 10.0)), (1.80, (1.8, 3.1, 10.8)),
                    (1.88, (1.8, 3.1, 10.8)), (2.1, (3.2, 2.6, 8.6))],
         'feel_r': [(0, LADEN['feel_r']), (.5, (-4.6, 5.4, 8.2)), (.8, (-4.2, 2.8, 8.2)), (1.0, (-3.6, 2.2, 9.0)), (1.35, (-4.0, 3.4, 8.2)), (1.8, (-3.6, 2.6, 8.4))],
         'jaw': [(0, laden_['jaw']), (.30, (.3, 3.7, 8.3)), (.66, (0, .85, 8.7)), (.90, (0, .8, 8.7)), (1.10, (0, 2.4, 7.5)), (1.22, (0, 1.5, 7.5)), (1.40, (0, 1.2, 8.2), 1.3), (1.50, (0, 1.3, 8.1)), (1.76, (.3, 2.7, 8.0)), (2.0, (.2, 2.4, 8.0))],
         'pitch': [(.3, 2), (.66, -4), (.90, -4), (1.10, 1), (1.40, -2), (1.75, 1)], 'chest': [(.3, 0), (.66, -7), (.90, -7), (1.12, -1), (1.40, -4), (1.75, 0)],
         'head': [(0, (8, 0, 0)), (.28, (8, 5, -4)), (.66, (-15, 0, 0)), (.90, (-15, 0, 0)), (1.10, (-5, 0, 0)), (1.22, (-13, 0, 0)), (1.42, (-10, 0, 0)), (1.76, (-3, 6, -4)), (1.95, (-3, 5, -3))],
         'waist': [(.3, 0), (.72, 4), (1.1, -4), (1.45, 3), (1.8, -1)], 'belly': [(.3, 4), (.75, 6), (1.15, 1), (1.5, 5)],
         'jaws': [(0, f), (.74, f), (.86, 42, .7), (1.08, 38), (1.22, 2)]}
    w = mover(name, laden_, T, (2.3, STAND), None, {'l1': [(.50, .64, (.5, 0, .7), .8), (2.0, 2.14, (0, 0, 0), .8)], 'r2': [(1.24, 1.38, (0, 0, .9), .8), (2.12, 2.26, (0, 0, 0), .8)]})
    return take(w, 2.35, marks={'go': .80})


# --- pressed round the queen --------------------------------------------------------------------------------------------------------
SEAT = 5.4                                          # `press` for ever: how long one round is
# The queen's side as she lies (`idle`), 0.4 to 0.7 blocks behind her middle: (height, how far it stands out from her middle line), blocks. It bulges out over the ant.
SIDE_OF_HER = ((0, .075), (.02, .0957), (.035, .1136), (.05, .1315), (.065, .1494), (.08, .1610), (.12, .1520), (.2, .12))
FOOT_OF_HER = .1136                                 # the place counted from
NEAR = {'small': W, 'medium': 6.0}                  # how far before it she stands, her units (the medium one .179, the small one .161 blocks from the queen's middle line)


def side(name, x, y, off=0.0):
    """A place on the queen's side in the track's units: x to the ant's left, y up; off: that much nearer to the ant."""
    unit = dc.FIT[name][0] * da.SIZE[name] / da.PER_BLOCK
    h = max(0.0, y * unit)
    out = next(a + (b - a) * (h - u) / (v - u) for (u, a), (v, b) in zip(SIDE_OF_HER, SIDE_OF_HER[1:]) if h <= v)
    return (x, y, NEAR[name] + (FOOT_OF_HER - out) / unit - off)


def at_her(name):
    """How she lies pressed to the queen, for her size: her brow under the bulge, her mouth at the queen's side."""
    brow = lambda x, y, off=0.0: (x, y, min(side(name, x, y)[2], side(name, x, y + 2.6)[2] + 2.4) - off)  # noqa: E731
    return dict(jaw=brow(0, 2.3, -.5), pitch=-3, chest=-3, head=(-5, 0, 0), roll=0, waist=-3, belly=6, jaws=3, feel_l=side(name, 3.1, 4.3, .2), feel_r=side(name, -3.2, 3.8, .2)), brow


def seated(w):
    """Where her feet are at the queen's side: the medium one's front feet drawn in under her, the small one's hind feet drawn up, so that all six stay down while she leans."""
    k = dc.FIT[w.a.name][0]
    w.base = {n: tuple(v * k for v in q) for n, q in ({'l1': (-.3, 0, -1.9), 'r1': (.3, 0, -1.9)} if w.a.name == 'medium' else {'l3': (0, 0, 1.1), 'r3': (0, 0, 1.1)}).items()}
    return w


def press(name):
    """Close against her, quite still: the back end breathes, and once in a round a feeler slips a little down the queen's side and is laid back."""
    P, B = at_her(name)
    L, S = SEAT, lambda *q: side(name, *q)
    beat = lambda t, n, a=0.0: math.sin(2 * math.pi * n * t / L + a)  # noqa: E731
    T = {'feel_l': [(0, P['feel_l']), (2.2, P['feel_l']), (2.9, S(3.3, 3.2, .2)), (3.4, S(3.3, 3.2, .2)), (3.52, S(3.6, 4.4, 1.2)), (3.68, S(2.9, 4.6, .1)), (4.6, P['feel_l'])],
         'head': [(0, P['head']), (.9, P['head']), (1.7, (3, 3, 5)), (3.5, (2, 4, 7)), (4.7, P['head'])],
         'jaw': [(0, P['jaw']), (.7, P['jaw']), (1.6, B(-.3, 3.3, -.9)), (2.6, B(-.3, 3.2, -.8)), (3.05, B(-.2, 3.0, .0)), (3.6, B(-.3, 3.1, -.6)), (4.8, P['jaw'])],
         'pitch': [(0, P['pitch']), (.8, P['pitch']), (1.8, 0), (3.6, 0), (4.9, P['pitch'])], 'roll': [(0, 0), (1.0, 0), (1.9, -2), (3.6, -2), (4.8, 0)],
         'waist': [(0, P['waist']), (.6, P['waist']), (1.3, -1), (1.9, -7), (3.6, -6), (4.9, P['waist'])]}
    w = mover(name, P, T, (L, P), None, {'l3': [(1.30, 1.46, (.4, 0, -1.1), .8), (4.5, 4.66, (0, 0, 0), .8)]}, lambda t: {'jaw': (0, .10 * beat(t, 2), .12 * beat(t, 2, .6)), 'waist': .5 * beat(t, 2, -.5), 'belly': 1.9 * beat(t, 2, -.8) - .5 * math.sin(2 * math.pi * t / .9)})
    return take(seated(w), L, True, close=.3, fps=30)


def press_feel(name):
    """Who are you? You are the queen: one feeler goes up her side in small touches, the head follows late, the other feeler stays where it is."""
    P, B = at_her(name)
    S = lambda *q: side(name, *q)  # noqa: E731
    T = {'feel_l': [(0, P['feel_l']), (.12, S(3.4, 5.0, 1.4)), (.24, S(2.6, 5.4)), (.32, S(2.6, 5.4)), (.43, S(3.2, 6.4, 1.4)), (.55, S(2.4, 6.8)), (.63, S(2.4, 6.8)), (.76, S(3.2, 7.8, 1.3)), (.92, S(2.2, 8.0)), (1.55, S(1.9, 8.2)),
                    (1.72, S(3.0, 7.2, 1.3)), (1.86, S(2.7, 5.8)), (1.96, S(2.7, 5.8)), (2.12, S(3.4, 5.2, 1.2)), (2.3, P['feel_l'])],
         'feel_r': [(0, P['feel_r']), (1.0, P['feel_r']), (1.12, S(-3.7, 4.6, 1.2)), (1.24, S(-3.0, 4.4)), (1.32, S(-3.0, 4.4)), (1.44, S(-3.7, 4.8, 1.2)), (1.56, P['feel_r'])],
         'jaw': [(.2, P['jaw']), (.95, B(.3, 4.0, 1.1)), (1.6, B(.3, 4.1, 1.1)), (2.3, P['jaw'])],
         'pitch': [(.2, 1), (1.0, 5), (1.6, 5), (2.35, 1)], 'chest': [(.2, -1), (.95, 5), (1.6, 5), (2.3, -1)], 'head': [(.25, P['head']), (1.05, (8, 6, -5)), (1.6, (8, 6, -5)), (2.4, P['head'])],
         'waist': [(.3, -1), (1.15, -8), (1.7, -8), (2.45, -1)], 'belly': [(.4, 5), (1.2, 8), (1.8, 8), (2.5, 5)]}
    return take(seated(mover(name, P, T, (2.65, P))), 2.7)


def press_clean(name):
    """She cleans the queen's side: short upward strokes with her mouth, three, then two a little further on, then one long one; her feeler tips stay close beside her jaws."""
    P, B = at_her(name)
    S = lambda *q: side(name, *q)  # noqa: E731
    T = {k: [(0, P[k])] for k in ('jaw', 'head', 'pitch', 'waist', 'belly', 'feel_l', 'feel_r', 'roll')}
    T['jaws'] = [(0, 3), (.3, 13), (3.75, 13), (4.0, 3)]
    for t0, x, y0, y1, long in ((.35, -1.3, 1.5, 3.3, .34), (.86, -1.1, 1.9, 3.5, .27), (1.27, -.9, 2.2, 4.3, .38), (2.05, 1.1, 1.6, 3.6, .36), (2.60, 1.3, 2.1, 4.0, .28), (3.15, .5, 1.9, 5.0, .55)):
        t1 = t0 + long
        T['jaw'] += [(t0, B(x, y0, -.7)), (t1, B(x * 1.1, y1, -.7))]
        T['head'] += [(t0, (-9, 4 * x, 5 * x)), (t1, (-1 + (y1 - 3.7) * 3, 3 * x, 8 * x))]
        T['pitch'] += [(t0, -4), (t1, 0)]
        T['waist'] += [(t0 + .05, -3), (t1 + .06, -7)]
        T['belly'] += [(t0 + .08, 4), (t1 + .09, 7)]
        T['roll'] += [(t0, 1.2 * x), (t1, 1.6 * x)]
        for s, w in (('feel_l', 1), ('feel_r', -1)):
            T[s] += [(t0, S(x + 1.9 * w, y0 + 2.2, .1)), (t1, S(x + 1.8 * w, y1 + 2.0, .1))]
    # before the second place she stops and asks with one feeler whether it is clean
    T['feel_l'] = [q for q in T['feel_l'] if not 1.63 < q[0] < 2.04] + [(1.73, S(1.1, 5.2, 1.0)), (1.80, S(.8, 4.4)), (1.85, S(.8, 4.4))]
    T['feel_l'].sort(key=lambda q: q[0])
    w = mover(name, P, T, (4.2, P), None, {'l1': [(1.66, 1.80, (.7, 0, .3), .8), (3.78, 3.92, (0, 0, 0), .8)], 'r2': [(1.82, 1.96, (.5, 0, .3), .8), (3.90, 4.04, (0, 0, 0), .8)]})
    return take(seated(w), 4.25)


def press_foot(name):
    """Somebody pushes in beside her: she gives way a little, lifts a front foot, lays it on the queen, it slips, and the second time it holds; then she takes it down again."""
    P, B = at_her(name)
    S = lambda *q: side(name, *q)  # noqa: E731
    up1, slip, up2 = S(4.3, 4.0, .3), S(4.5, 2.2, .5), S(4.1, 4.9, .2)
    front = {'l1': [(.55, None, 0), (.76, (6.3, 3.0, 4.6), 0), (.98, up1, 50), (1.14, up1, 50), (1.32, slip, 35), (1.48, (6.0, 3.6, 4.8), 5), (1.70, up2, 50), (3.0, up2, 50), (3.18, (6.2, 3.2, 4.8), 0), (3.40, None, 0)]}
    T = {'jaw': [(.1, P['jaw']), (.42, B(-.9, 2.6, .8)), (.90, B(-.7, 3.1, .8)), (1.12, B(-.7, 3.1, .8)), (1.32, B(-.4, 2.3, .6)), (1.70, B(-.6, 3.2, .6)), (2.9, B(-.5, 3.0, .5)), (3.5, P['jaw'])],
         'roll': [(.1, 0), (.42, -3.5), (.95, -4), (1.15, -4), (1.34, 1.5), (1.72, -4), (2.9, -3), (3.4, .6), (3.6, 0)], 'pitch': [(.5, 1), (.95, 3), (1.3, 0), (1.72, 4), (2.9, 3), (3.5, 1)],
         'head': [(.1, P['head']), (.45, (-6, -5, -4)), (1.1, (-4, -4, -4)), (1.32, (-10, 3, 2)), (1.8, (-1, -3, -4)), (2.9, (-3, -2, -3)), (3.6, P['head'])],
         'waist': [(.1, -1), (.5, 1), (1.3, 1), (1.85, -4), (3.5, -1)], 'belly': [(.1, 5), (.55, 8), (1.45, 8), (1.95, 4), (2.6, 7), (3.5, 5)],
         'feel_l': [(0, P['feel_l']), (.35, P['feel_l']), (.62, S(1.7, 6.0, 1.0)), (.8, S(1.4, 6.0, .1)), (3.1, S(1.4, 5.9, .1)), (3.5, P['feel_l'])]}
    w = mover(name, P, T, (3.7, P), front, {'r2': [(.22, .36, (-.9, 0, .4), .9), (3.42, 3.56, (0, 0, 0), .8)], 'l3': [(.40, .54, (-.6, 0, .5), .8), (3.54, 3.68, (0, 0, 0), .8)]})
    return take(seated(w), 3.75)


# --- passing with food ----------------------------------------------------------------------------------------------------------------
def tuned(a, p, s, goal, rounds=8):
    """Turns the feeler of side s a little at a time until its tip is at goal (stage)."""
    f = da.SIDE[s]
    bones = [f'antenna_{f}_{n}' for n in (1, 2)]
    v = [p[b][0][i] for b in bones for i in (0, 1)]

    def put(v):
        for i, b in enumerate(bones):
            p[b] = ((v[2 * i], v[2 * i + 1], 0), (0, 0, 0), (1, 1, 1))
        return tip_of(a, p, s)
    for _ in range(rounds):
        q = put(v)
        e = da.sub(goal, q)
        if math.dist(e, (0, 0, 0)) < .01:
            break
        J = [[(x - y) / 1.0 for x, y in zip(put([w + (i == j) for j, w in enumerate(v)]), q)] for i in range(4)]
        # the way down of the miss, one line search in it: slow and sure, and never far from where she held it
        g = [sum(J[i][k] * e[k] for k in range(3)) for i in range(4)]
        way = [sum(J[i][k] * g[i] for i in range(4)) for k in range(3)]
        k = sum(x * y for x, y in zip(way, e)) / max(1e-9, sum(x * x for x in way))
        v = [w + max(-14, min(14, k * x)) for w, x in zip(v, g)]
    put(v)
    return p


def tip_of(a, p, s):
    """The tip of a feeler on the stage: the far end of its second piece."""
    b = f'antenna_{da.SIDE[s]}_2'
    q = min(a.model.by[b]['cubes'], key=lambda c: c['origin'][1] + c['origin'][2])
    o, z = q['origin'], q['size']
    return a.world(b, (o[0] + z[0] / 2, o[1], o[2] + z[2] / 2), p)


def passing(name, how):
    """`greet_pass` with food in it: the same touch at the same place and the same moment (.35 to .44), whoever she is."""
    base, load = dc.MAKERS[name, 'greet_pass'](name), dc.MAKERS[name, 'carry'](name)
    a, heads = base.ant, dc.HEAD
    k = lambda t, *keys: sw.curve([(u, (v,)) for u, v in keys], t)[0]  # noqa: E731
    left, right = (f'antenna_{da.SIDE[s]}_' for s in 'lr')

    def pose(t):
        g = base.film(base.start + min(t, base.length))
        spot = tip_of(a, g, 'l')                                        # where the film's touch is
        c = load._pose(t % load.length)
        p = dict(g)
        if how == 'loaded':                         # her jaws are full: the head stays up and only leans aside, one feeler comes off the crumb
            r = c['head'][0]
            p['head'] = ((r[0] - 5 * k(t, (.10, 0), (.36, 1), (.44, 1), (.8, 0)), r[1] - k(t, (.08, 0), (.36, 9), (.44, 8), (.85, 0)), r[2] - k(t, (.1, 0), (.36, 4), (.44, 4), (.8, 0))), (0, 0, 0), (1, 1, 1))
            for b in ('mandible_l', 'mandible_r'):
                p[b] = c[b]
            for n in '12':
                p[right + n], p[left + n] = c[right + n], c[left + n]
            w = k(t, (.12, 0), (.33, 1), (.45, 1), (.72, 0))
            if w > 0:
                was = [c[left + n][0] for n in '12']
                tuned(a, p, 'l', spot)
                for n, q in zip('12', was):
                    p[left + n] = (tuple(u + (v - u) * w for u, v in zip(q, p[left + n][0])), (0, 0, 0), (1, 1, 1))
            return p
        # the empty one smells it: after the touch her head goes round after the food as it is carried by, and the feeler points after it
        r = g['head'][0]
        after = k(t, (.42, 0), (.72, 1), (.92, 1), (1.32, 0))
        rest = [g[b][0] for b in ('head', left + '1', left + '2')]
        p['head'] = ((r[0] + 7 * after, r[1] - 27 * after, r[2] - 7 * after), (0, 0, 0), (1, 1, 1))
        for n, (x, y) in zip('12', ((-26, 0), (-8, 0))):
            q = p[left + n][0]
            p[left + n] = ((q[0] + (x - q[0]) * .8 * after, q[1] * (1 - .55 * after), q[2]), (0, 0, 0), (1, 1, 1))
        q = p[right + '1'][0]
        p[right + '1'] = ((q[0] - 12 * k(t, (.5, 0), (.8, 1), (1.0, 1), (1.35, 0)), q[1], q[2]), (0, 0, 0), (1, 1, 1))
        return p
    return dc.Take(a, pose, .95 if how == 'loaded' else 1.4, only=heads)


def pass_loaded(name):
    """She carries, the other one is empty: over the walk, one feeler leaves the crumb for the touch and goes back to it."""
    return passing(name, 'loaded')


def pass_smell(name):
    """She is empty, the other one carries food: the same touch, and then she looks after it."""
    return passing(name, 'smell')


# --- cleaning a sister, dozing, being woken -------------------------------------------------------------------------------------------------
DOZE = dict(jaw=(0, 1.3, 7.7), pitch=3, chest=5, head=(3, 0, 0), roll=0, waist=3, belly=2, jaws=0, feel_l=(4.3, .35, 5.2), feel_r=(-4.4, .35, 5.0))
GROOMED = dict(jaw=(0, .9, 7.9), pitch=-1, chest=-4, head=(-14, 6, 9), roll=1.5, waist=1, belly=3, jaws=0, feel_l=(4.6, 1.6, 4.6), feel_r=(-4.0, .6, 6.4))
FOLDED = {'l1': (-.9, 0, -1.0), 'r1': (.9, 0, -1.0), 'l2': (-1.5, 0, .3), 'r2': (1.5, 0, .3), 'l3': (-1.0, 0, -1.3), 'r3': (1.0, 0, -1.3)}      # her feet drawn in under her


def low(name, by):
    """This much lower (medium units): a soldier's jaws are nearer the ground already."""
    return by * (.4 if name == 'soldier' else 1.0)


def dozing(name):
    j = DOZE['jaw']
    return dict(DOZE, jaw=(j[0], j[1] + (.45 if name == 'soldier' else 0), j[2]))


def held(feet):
    """Steps that were done before the clip began: her feet are there from the first moment."""
    return {k: [(-1.0, -.9, v, .8)] for k, v in feet.items()}


def doze(name):
    """Down on folded legs, jaws shut, feelers laid back: only the back end breathes, slowly, and once in a round one feeler tip quivers."""
    P, L = dozing(name), 7.2
    beat = lambda t, n, a=0.0: math.sin(2 * math.pi * n * t / L + a)  # noqa: E731
    f = P['feel_r']
    T = {'feel_r': [(0, f), (4.30, f), (4.38, (f[0], f[1] + .5, f[2] + .3)), (4.46, f), (4.55, (f[0], f[1] + .4, f[2] + .25)), (4.64, f)],
         'head': [(0, P['head']), (4.2, P['head']), (4.7, (5, 0, 2)), (6.2, P['head'])]}
    w = mover(name, P, T, (L, P), None, held(FOLDED), lambda t: {'jaw': (0, .09 * beat(t, 2), 0), 'waist': .7 * beat(t, 2, -.4), 'belly': 2.6 * beat(t, 2, -.7) - .5 * math.sin(2 * math.pi * t / .9)})
    return take(w, L, True, close=.3, fps=30)


def doze_down(name):
    """The feet come in one after another, the body sinks, the feelers are laid back last, and one is lifted once more before it stays."""
    P = dozing(name)
    T = {'jaw': [(.25, STAND['jaw']), (.8, (0, 1.35, 8.1)), (1.05, (0, 1.3, 8.1)), (1.7, P['jaw'])], 'pitch': [(.25, 0), (.8, 2), (1.7, P['pitch'])], 'chest': [(.3, -3), (1.6, P['chest'])], 'waist': [(.2, 0), (.6, -2), (1.75, P['waist'])], 'belly': [(.3, 2), (.8, 6), (1.8, P['belly'])],
         'head': [(.2, STAND['head']), (.9, (-3, 0, 0)), (1.75, P['head'])], 'jaws': [(.4, 2), (1.2, 0)],
         'feel_l': [(.6, STAND['feel_l']), (1.4, P['feel_l'])], 'feel_r': [(.9, STAND['feel_r']), (1.6, P['feel_r']), (1.75, P['feel_r']), (1.92, (-3.8, 1.7, 6.6)), (2.2, P['feel_r'])]}
    when = dict(l3=.18, r2=.32, r3=.50, l2=.64, l1=.92, r1=1.10)
    w = mover(name, STAND, T, (2.3, P), None, {k: [(when[k], when[k] + .2, v, .7)] for k, v in FOLDED.items()})
    return take(w, 2.35)


def wake_up(name):
    """Touched at 0.3: one feeler answers first, then the other, the head comes up, then she stands up on one leg after another, front end first, and shakes the sleep off with one deep breath."""
    P, S = dozing(name), STAND
    T = {'feel_l': [(.30, P['feel_l']), (.42, (4.2, 1.7, 5.9)), (.52, (4.4, .7, 5.6)), (.85, (4.4, .7, 5.6)), (1.05, (3.4, 3.6, 7.9)), (1.2, (2.6, 1.6, 9.2)), (1.28, (2.6, 1.6, 9.2)), (1.45, (3.2, 3.2, 8.6)), (1.9, (3.4, 2.2, 8.4))],
         'feel_r': [(.80, P['feel_r']), (1.0, (-4.0, 2.8, 7.0)), (1.3, (-3.4, 4.6, 8.4)), (1.8, (-3.4, 3.0, 8.2))],
         'jaw': [(.75, P['jaw']), (1.10, (.2, 2.1, 8.1), .8), (1.35, (.2, 2.0, 8.1)), (1.75, (0, 3.5, 7.4), .8), (2.05, (0, 3.3, 7.4)), (2.5, S['jaw'])],
         'head': [(.70, P['head']), (1.05, (4, 6, -4)), (1.35, (3, 6, -4)), (1.75, (-4, 0, 0)), (2.1, (-4, 0, 0)), (2.5, S['head'])],
         'pitch': [(.8, P['pitch']), (1.15, 3), (1.75, 6), (2.05, 5), (2.5, 0)], 'chest': [(.8, P['chest']), (1.15, 5), (1.75, 3), (2.5, -3)],
         'waist': [(.9, P['waist']), (1.4, 3), (1.85, -8), (2.1, -8), (2.55, 0)], 'belly': [(.9, P['belly']), (1.4, 6), (1.9, -2), (2.15, -1), (2.55, 2)], 'jaws': [(1.5, 0), (1.8, 14), (2.05, 14), (2.35, 2)]}
    when = dict(l1=1.02, r1=1.20, r2=1.42, l2=1.56, l3=1.84, r3=2.02)
    w = mover(name, P, T, (2.6, S), None, {k: held(FOLDED)[k] + [(when[k], when[k] + .17, (0, 0, 0), .9)] for k in FOLDED})
    return take(w, 2.65)


def wake_other(name):
    """She finds one asleep: a touch, nobody answers; so two quick ones, and a small push with the brow. Then she waits with both feelers up until the other one stirs."""
    S = STAND
    T = {'feel_l': [(0, S['feel_l']), (.18, (2.0, 3.4, 9.0)), (.30, (1.5, 2.3, 10.2)), (.40, (1.5, 2.3, 10.2)), (.56, (2.4, 4.4, 8.8)), (.80, (2.3, 4.0, 9.0)), (.90, (1.3, 2.4, 10.2)), (.95, (1.3, 2.4, 10.2)), (1.06, (1.7, 3.6, 9.6)), (1.16, (1.1, 2.4, 10.2)), (1.21, (1.1, 2.4, 10.2)), (1.45, (3.6, 5.2, 8.2)),
                    (2.2, (3.4, 5.4, 8.4)), (2.6, (3.2, 3.0, 8.4))],
         'feel_r': [(0, S['feel_r']), (.7, (-3.4, 2.6, 8.4)), (.96, (-1.3, 2.4, 10.2)), (1.01, (-1.3, 2.4, 10.2)), (1.12, (-2.0, 3.8, 9.4)), (1.45, (-3.9, 5.0, 8.0)), (1.95, (-3.7, 5.6, 8.0)), (2.6, (-3.3, 2.8, 8.2))],
         'jaw': [(0, S['jaw']), (.3, (0, 2.0, 8.4)), (.6, (0, 2.6, 7.6)), (.95, (0, 2.2, 8.2)), (1.22, (0, 2.0, 8.0)), (1.38, (0, 1.8, 9.2), 1.4), (1.46, (0, 1.8, 9.2)), (1.8, (0, 3.4, 7.3)), (2.4, (0, 3.2, 7.4))],
         'head': [(0, S['head']), (.3, (-8, 0, 0)), (.6, (0, 6, -5)), (.95, (-8, 0, 0)), (1.38, (-16, 0, 0), 1.4), (1.46, (-16, 0, 0)), (1.85, (4, -7, 5)), (2.5, (2, -6, 4))],
         'pitch': [(0, 0), (.6, 1), (1.38, -2), (1.8, 4), (2.5, 3)], 'chest': [(0, -3), (.6, 0), (1.38, -3), (1.8, 2), (2.5, 1)], 'waist': [(0, 0), (1.2, 2), (1.46, 4), (1.9, -5), (2.6, -3)], 'belly': [(0, 2), (1.42, 5), (1.95, 2), (2.6, 3)]}
    w = mover(name, S, T, (2.9, S), None, {'l1': [(1.24, 1.36, (.3, 0, .9), .8), (1.68, 1.82, (0, 0, 0), .8)], 'r2': [(1.30, 1.42, (0, 0, .9), .8), (1.76, 1.90, (0, 0, 0), .8)]})
    return take(w, 2.95, marks={'touch': 1.40})


CHEEK = 3.0                                         # how far ahead of the cleaned one's middle the cleaner's mouth is


def groomed(name):
    """She has stopped to be cleaned: head low and tilted, neck offered, feelers laid aside. She keeps quite still; once she leans into it, and at the end the free feeler wakes."""
    G = dict(GROOMED, jaw=(0, GROOMED['jaw'][1] + (.5 if name == 'soldier' else 0), 7.9))
    f = G['feel_r']
    T = {'jaw': [(.1, STAND['jaw']), (.7, G['jaw']), (2.5, G['jaw']), (2.9, (.35, 1.2, 8.0)), (3.5, (.35, 1.2, 8.0)), (4.2, G['jaw']), (4.7, G['jaw'])], 'roll': [(.15, 0), (.75, 1.5), (2.5, 1.5), (3.0, 3.5), (3.5, 3.5), (4.2, 1.5), (4.8, 1.5)],
         'head': [(.1, STAND['head']), (.7, G['head']), (2.5, G['head']), (2.95, (-13, 9, 15)), (3.5, (-13, 9, 15)), (4.2, G['head']), (4.7, G['head'])], 'pitch': [(.1, 0), (.7, -1), (4.8, -1)], 'chest': [(.1, -3), (.7, -4), (4.8, -4)],
         'waist': [(.2, 0), (.8, 1), (4.8, 1)], 'belly': [(.2, 2), (.9, 4), (2.0, 2.5), (3.1, 5), (4.2, 3), (4.9, 3)], 'jaws': [(.2, 2), (.7, 0), (4.8, 0)],
         'feel_l': [(.05, STAND['feel_l']), (.55, G['feel_l']), (4.75, G['feel_l'])], 'feel_r': [(.15, STAND['feel_r']), (.8, f), (4.35, f), (4.5, (-3.7, 2.4, 7.6)), (4.66, (-3.4, 1.0, 7.8)), (4.8, (-3.4, 2.0, 7.9))]}
    return take(mover(name, STAND, T, (5.2, STAND)), 5.25)


def groom_sister(name):
    """She cleans a sister: finds the neck with her feelers, then small strokes of the mouth along it, three and three, her feeler tips close together beside her jaws; she stops once to feel whether it is clean."""
    S = STAND
    up = 3.0
    T = {k: [(0, S[k])] for k in ('jaw', 'head', 'pitch', 'waist', 'belly', 'feel_l', 'feel_r', 'roll', 'chest')}
    T['jaws'] = [(0, 2), (.7, 11), (4.3, 11), (4.6, 2)]
    T['feel_l'] += [(.25, (1.8, up + .9, 9.6)), (.36, (1.8, up + .9, 9.6))]
    T['feel_r'] += [(.32, (-2.0, up + 1.6, 9.2)), (.46, (-1.6, up + .8, 9.6)), (.55, (-1.6, up + .8, 9.6))]
    for t0, x, long in ((.80, -.9, .26), (1.18, -.6, .26), (1.54, -.2, .30), (2.62, .3, .28), (3.02, .7, .28), (3.42, 1.0, .46)):
        t1 = t0 + long
        far = 8.7
        T['jaw'] += [(t0, (x - .35, up - .6, far)), (t1, (x + .35, up + .55 + (.5 if long > .4 else 0), far - .1))]
        T['head'] += [(t0, (-12, -4 + 4 * x, 6 * x)), (t1, (0, 4 + 4 * x, 6 * x + 3))]
        T['pitch'] += [(t0, 1), (t1, 3.5)]
        T['chest'] += [(t0, -1), (t1, 1)]
        T['waist'] += [(t0 + .05, 0), (t1 + .06, -3.5)]
        T['belly'] += [(t0 + .08, 3), (t1 + .09, 6)]
        T['roll'] += [(t0, x), (t1, 1.5 * x)]
        for s, w in (('feel_l', 1), ('feel_r', -1)):
            T[s] += [(t0, (x + 1.7 * w, up + 1.1, far + .5)), (t1, (x + 1.8 * w, up + 1.9, far + .3))]
    # is it clean? she draws back a little and feels along it, left and right
    T['jaw'] += [(2.10, (0, up + .5, 7.6)), (2.35, (0, up + .5, 7.7))]
    T['head'] += [(2.10, (-2, 5, -3)), (2.35, (-2, -4, 3))]
    T['feel_l'] = [q for q in T['feel_l'] if not 1.86 < q[0] < 2.6] + [(2.02, (1.2, up + 1.2, 9.4)), (2.10, (1.2, up + 1.2, 9.4)), (2.24, (1.9, up + 2.2, 9.0)), (2.36, (.7, up + .9, 9.4)), (2.44, (.7, up + .9, 9.4))]
    T['feel_r'] = [q for q in T['feel_r'] if not 1.86 < q[0] < 2.6] + [(2.12, (-1.6, up + 2.0, 9.0)), (2.24, (-1.0, up + 1.0, 9.4)), (2.32, (-1.0, up + 1.0, 9.4))]
    for k in T:
        T[k].sort(key=lambda q: q[0])
    w = mover(name, S, T, (4.75, S), None, {'l1': [(.55, .69, (.4, 0, .8), .8), (4.35, 4.49, (0, 0, 0), .8)], 'r2': [(2.46, 2.60, (0, 0, .8), .8), (4.46, 4.60, (0, 0, 0), .8)]})
    return take(w, 4.8)


def notice(name, side='l'):
    """A soldier at rest: something passes. One feeler wakes and points, only then the big head comes round, slowly, stays, and goes back in two moves. Her feet do not stir."""
    S = STAND
    T = {'feel_l': [(0, S['feel_l']), (.16, (4.4, 3.0, 6.6)), (.30, (5.4, 3.4, 5.6)), (.8, (6.2, 3.8, 5.0)), (1.3, (6.4, 4.6, 5.2)), (1.45, (6.0, 3.4, 5.4)), (1.6, (6.4, 4.4, 5.2)), (2.1, (5.4, 3.0, 6.4)), (2.7, S['feel_l'])],
         'feel_r': [(0, S['feel_r']), (.7, (-2.4, 2.0, 7.6)), (1.6, (-1.8, 3.0, 7.6)), (2.6, S['feel_r'])],
         'head': [(.25, S['head']), (.85, (-2, 33, -4)), (.98, (-2, 31, -4)), (1.65, (-2, 32, -5)), (2.0, (-6, 11, -1)), (2.2, (-6, 11, -1)), (2.75, S['head'])],
         'jaw': [(.3, S['jaw']), (.95, (2.6, 2.1, 7.6)), (1.65, (2.6, 2.2, 7.6)), (2.1, (.9, 1.8, 8.1)), (2.75, S['jaw'])],
         'jaws': [(.6, 2), (.95, 12), (1.6, 12), (1.9, 2)], 'waist': [(.4, 0), (1.05, -2), (1.8, -2), (2.7, 0)], 'belly': [(.5, 2), (1.1, 4), (2.7, 2)]}
    t = take(mover(name, S, T, (2.8, S)), 2.85)
    if side == 'r':
        film, w = t.film, t.worker
        t.film = lambda u: dc.mirrored(film(u))
    return t


def call(name):
    """Too much soil behind her. She stops short, a feeler goes back to it; then she rears up on her hind legs, jaws open, both feelers high, waves them out of step
    while her head goes to one side and the other and her belly quivers; comes down, and one feeler asks the ground whether anybody comes."""
    S = STAND
    high = (0, 6.6, 6.6)
    T = {'jaw': [(0, S['jaw']), (.22, (.4, 1.3, 7.8)), (.42, (0, 1.0, 7.9)), (.72, (0, 7.0, 6.4), .7), (.86, high), (1.16, (1.1, 6.9, 6.4)), (1.52, (-1.1, 6.6, 6.5)), (1.84, (.5, 6.8, 6.5)), (2.02, high), (2.30, (0, 1.2, 8.2), 1.4), (2.42, (0, 1.7, 8.2))],
         'pitch': [(.42, -2), (.72, 15, .7), (.86, 13), (2.02, 13), (2.30, -1, 1.4), (2.44, 0)],
         'chest': [(.42, -5), (.74, 9, .7), (.90, 7), (2.02, 7), (2.32, -5, 1.4), (2.46, -3)],
         'head': [(0, S['head']), (.22, (-10, 9, -5)), (.42, (-14, 0, 0)), (.74, (16, 0, 0), .7), (.88, (12, 0, 0)), (1.16, (13, 17, -7)), (1.52, (12, -17, 7)), (1.84, (14, 7, -3)), (2.02, (12, 0, 0)), (2.32, (-14, 0, 0), 1.4), (2.48, (-9, 0, 0))],
         'waist': [(.42, 3), (.78, -8), (2.02, -7), (2.36, 3), (2.52, 0)],
         'belly': [(0, 2), (.42, 5), (.80, -4), *[(.95 + .08 * i, -4 + (3.2 if i % 2 else -1.2)) for i in range(12)], (2.02, -3), (2.38, 6), (2.54, 2)],
         'jaws': [(.44, 2), (.70, 40), (1.10, 34), (1.35, 42), (1.98, 36), (2.24, 2)],
         'feel_l': [(0, S['feel_l']), (.20, (6.2, 2.6, 3.4)), (.34, (6.6, 1.8, 2.2)), (.46, (5.4, 2.4, 5.4)), (.76, (3.6, 12.6, 7.4), .7), (.98, (8.6, 9.2, 5.0)), (1.20, (2.2, 12.4, 8.6)), (1.44, (9.0, 8.4, 5.8)), (1.64, (1.8, 12.2, 9.2)), (1.88, (8.0, 10.2, 5.2)),
                    (2.06, (4.4, 12.0, 7.8)), (2.34, (3.4, .9, 9.0)), (2.42, (3.4, .9, 9.0))],
         'feel_r': [(0, S['feel_r']), (.30, (-3.6, 1.2, 7.0)), (.46, (-4.6, 2.2, 6.2)), (.82, (-7.8, 9.8, 5.4), .7), (1.06, (-1.8, 12.6, 8.8)), (1.32, (-9.0, 8.6, 5.4)), (1.54, (-2.4, 12.4, 8.8)), (1.76, (-8.6, 9.4, 5.0)), (1.98, (-3.0, 12.2, 8.2)),
                    (2.32, (-4.4, 2.8, 8.0))]}
    w = mover(name, S, T, (2.56, S))
    return take(w, 2.6, marks={'heard': .95})


# --- the queen at home ------------------------------------------------------------------------------------------------------------------------
def queen_touched(name, side='l'):
    """Somebody touches her side: the breath stops short, one feeler goes round, and then the heavy head, late and only half way; she breathes out and lies as before."""
    m = dc.RoyalRest()
    w = 1 if side == 'l' else -1
    k = lambda t, *keys: sw.curve([(u, (v,)) for u, v in keys], t)[0]  # noqa: E731
    L = 3.4

    def pose(t):
        def more(u, spine, swell):
            hold = k(t, (.05, 0), (.25, 1), (.9, 1), (1.7, 0))
            for j in range(1, 7):
                swell[j] += hold * .022
            deep = k(t, (1.3, 0), (1.9, 1), (2.9, 0))
            for j in range(1, 6):
                swell[j] += .03 * deep
            return .12 * deep
        slow = t if t < .2 else .2 + (t - .2) * 2.3 / 3.2     # one breath long: 2.5 s of her rest, so that she goes on breathing where she was
        p = dict(m.pose(slow, more))
        turn, nod = k(t, (.30, 0), (1.05, 17), (1.25, 16), (1.75, 16), (2.6, 0)), k(t, (.30, 0), (1.05, -3), (1.75, -4), (2.6, 0))
        r = p['head'][0]
        p['head'] = ((r[0] + nod, r[1] - w * turn, r[2] + w * .22 * turn), *p['head'][1:])
        f = da.SIDE[side]
        # the feeler goes out, comes down on the little one, lifts once, and rests on her a moment
        out, up = k(t, (.10, 0), (.50, .7), (1.05, 1), (1.75, 1), (2.7, 0)), k(t, (.12, 0), (.45, 1), (1.05, 0), (1.18, .55), (1.32, 0))
        for n, goal in zip('12', ((-115 - 14 * up, 17 - 14 * up, -14), (-8 - 6 * up, -25 - 8 * up, 9))):
            b = f'antenna_{f}_{n}'
            q = p[b][0]
            goal = (goal[0], w * goal[1], w * goal[2])
            p[b] = (tuple(u + (v - u) * out for u, v in zip(q, goal)), *p[b][1:])
        home = k(t, (2.55, 0), (3.38, 1))           # her rest begins anew after this, so she ends as it begins
        return dc.between(p, m.pose(0), home) if home else p
    return dc.Take(m.a, pose, L, False, fps=40)


WHO = {'dig_down': (dig_down, 'small', 'medium'), 'pick_up': (pick_up,), 'lay_down': (lay_down,), 'press': (press, 'small', 'medium'), 'press_feel': (press_feel, 'small', 'medium'),
       'press_clean': (press_clean, 'small', 'medium'), 'press_foot': (press_foot, 'small', 'medium'),
       'pass_loaded': (pass_loaded,), 'pass_smell': (pass_smell,), 'doze': (doze,), 'doze_down': (doze_down,), 'wake_up': (wake_up,), 'wake_other': (wake_other, 'small', 'medium'),
       'groom_sister': (groom_sister, 'small', 'medium'), 'groomed': (groomed,), 'notice_l': (notice, 'soldier'), 'notice_r': (lambda name: notice(name, 'r'), 'soldier'),
       'call': (call,), 'touched_l': (queen_touched, 'queen'), 'touched_r': (lambda name: queen_touched(name, 'r'), 'queen')}
AIR = {'dig_down': ('l1', 'r1'), 'press_foot': ('l1',)}


def sign_up(clips):
    global dc
    dc = clips
    for n, (f, *who) in WHO.items():
        clips.clip(n, *who)(f)
    clips.AIR.update(AIR)


def main(argv):
    import driver_ant_clips as clips
    out, who, name, *more = argv
    black = 'black' in more
    more = [float(m) for m in more if m != 'black']
    global dc
    t = clips.MAKERS[who, name](who)
    n = int(more[0]) if more else 12
    a, b = more[1:3] if len(more) > 2 else (0.0, t.length)
    ts = [a + (b - a) * i / (n - 1) for i in range(n)]
    near = {'small': .4, 'medium': .52, 'soldier': .85}.get(who, 1)
    t.ant.at, t.ant.yaw = (0, 0), 0
    with da.stage([t.ant], cams=['side', 'three'], near=near, at=(0, 2.4 * t.ant.size, -1.5), size=(400, 300), black=black) as s:
        s.sheet([{t.ant.label: t.pose(u)} for u in ts], out, cols=min(6, n), titles=None if black else [f'{name} {u:.2f}' for u in ts])
    print(out)


if __name__ == '__main__':
    main(sys.argv[1:])
