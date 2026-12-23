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
BIG = {'medium': 25, 'small': 25, 'soldier': 20}    # how far the jaws stand open with a load


class Mover(sw.Worker):
    """The swipe's worker. deep: from when to when her front feet may go below the ground, for there is a hole then."""
    deep = None

    def feet_at(self, t, feet):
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
                   (.42, (0, 1.9, 7.2), .7), (.55, (0, 2.6, 7.3)), (B - .02, (0, 2.5, 7.4)), (B + .22, (0, 1.2, 7.6)), (L - .1, (0, 1.1, 7.7)), (e - .02, (0, 2.6, 7.6))),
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
    f = BIG[name]
    T = {'feel_l': [(0, (3.1, 1.2, 8.0)), (.11, (1.7, 1.5, 9.8)), (.17, (1.7, 1.5, 9.8)), (.27, (2.6, 3.4, 9.0)), (.36, (1.8, 1.9, 9.6)), (.42, (2.4, 2.4, 9.2)), (.56, (4.4, 4.2, 7.4)), (.90, (5.2, 7.2, 8.0)), (1.12, (4.5, 4.7, 8.5))],
         'feel_r': [(0, (-3.2, 1.0, 7.8)), (.08, (-3.0, 2.8, 8.6)), (.21, (-1.7, 1.4, 9.8)), (.28, (-1.7, 1.4, 9.8)), (.46, (-3.6, 3.6, 8.2)), (.60, (-4.6, 4.2, 7.2)), (.95, (-5.2, 7.0, 7.8)), (1.18, (-4.5, 4.9, 8.3))],
         'jaw': [(0, (0, 2.0, 8.2)), (.20, (.35, 2.5, 7.9)), (.40, (0, 2.3, 7.4)), (.54, (0, .85, 9.7), 1.4), (.64, (0, .85, 9.7)), (.86, (0, 5.7, 7.7), .75), (1.06, (0, 3.9, 8.1)), (1.24, (0, 4.4, 8.0))],
         'pitch': [(.4, 0), (.56, -3, 1.4), (.64, -3), (.86, 6, .75), (1.06, 1), (1.26, 2)],
         'chest': [(.4, -3), (.56, -5), (.64, -5), (.88, 5, .75), (1.08, -1), (1.28, 0)],
         'head': [(0, (-9, 0, 0)), (.20, (-7, 5, -3)), (.40, (-4, 0, 0)), (.54, (-13, 0, 0), 1.4), (.64, (-13, 0, 0)), (.88, (15, 0, 0), .75), (1.08, (5, 0, 0)), (1.28, (8, 0, 0))],
         'waist': [(.45, 0), (.62, 4), (.92, -9), (1.15, 3), (1.3, 0)], 'belly': [(.5, 2), (.66, 4), (.96, -3), (1.2, 7), (1.34, 4)],
         'jaws': [(.24, 2), (.42, 44), (.52, 44), (.60, f), (1.3, f)]}
    w = mover(name, STAND, T, (1.36, LADEN), None, {'r1': [(.98, 1.14, (-.5, 0, .5), .9)]})
    return take(w, 1.4, marks={'up': .60})


def lay_down(name):
    """She comes with the crumb: one feeler finds the grub first, she lowers the crumb close to it, lets go, pushes it nearer with shut jaws, and touches the grub once more."""
    f = BIG[name]
    T = {'feel_l': [(0, LADEN['feel_l']), (.22, (2.4, 3.4, 10.6)), (.32, (2.4, 3.4, 10.6)), (.46, (3.8, 5.0, 9.6)), (.9, (4.4, 4.0, 8.2)), (1.30, (4.4, 4.4, 8.0)), (1.52, (2.2, 3.2, 10.8)), (1.60, (2.2, 3.2, 10.8)), (1.70, (2.5, 4.4, 10.0)), (1.80, (1.8, 3.1, 10.8)),
                    (1.88, (1.8, 3.1, 10.8)), (2.1, (3.2, 2.6, 8.6))],
         'feel_r': [(0, LADEN['feel_r']), (.5, (-4.6, 5.4, 8.2)), (.8, (-4.2, 2.8, 8.2)), (1.0, (-3.6, 2.2, 9.0)), (1.35, (-4.0, 3.4, 8.2)), (1.8, (-3.6, 2.6, 8.4))],
         'jaw': [(0, LADEN['jaw']), (.30, (.3, 4.6, 7.8)), (.66, (0, 1.3, 8.5)), (.84, (0, 1.2, 8.5)), (1.06, (0, 2.6, 6.9)), (1.20, (0, 1.7, 7.2)), (1.40, (0, 1.5, 8.4), 1.3), (1.50, (0, 1.6, 8.3)), (1.76, (.3, 2.7, 8.0)), (2.0, (.2, 2.4, 8.0))],
         'pitch': [(.3, 2), (.66, -3), (.84, -3), (1.06, 1), (1.40, -2), (1.75, 1)], 'chest': [(.3, 0), (.66, -5), (.84, -5), (1.08, -1), (1.40, -4), (1.75, 0)],
         'head': [(0, (8, 0, 0)), (.28, (8, 5, -4)), (.66, (-12, 0, 0)), (.84, (-12, 0, 0)), (1.06, (-5, 0, 0)), (1.20, (-13, 0, 0)), (1.42, (-10, 0, 0)), (1.76, (-3, 6, -4)), (1.95, (-3, 5, -3))],
         'waist': [(.3, 0), (.72, 4), (1.1, -4), (1.45, 3), (1.8, -1)], 'belly': [(.3, 4), (.75, 6), (1.15, 1), (1.5, 5)],
         'jaws': [(0, f), (.74, f), (.86, 42, .7), (1.08, 38), (1.22, 2)]}
    w = mover(name, LADEN, T, (2.3, STAND), None, {'l1': [(.50, .64, (.5, 0, .7), .8), (2.0, 2.14, (0, 0, 0), .8)], 'r2': [(1.24, 1.38, (0, 0, .9), .8), (2.12, 2.26, (0, 0, 0), .8)]})
    return take(w, 2.35, marks={'go': .80})


# --- pressed round the queen --------------------------------------------------------------------------------------------------------
SEAT = 5.4                                          # `press` for ever: how long one round is
# The queen's side as she lies (`idle`), 0.4 to 0.7 blocks behind her middle: (height, how far it stands out from her middle line), blocks. It bulges out over the ant.
SIDE_OF_HER = ((0, .075), (.02, .0957), (.035, .1136), (.05, .1315), (.065, .1494), (.08, .1610), (.12, .1520), (.2, .12))
FOOT_OF_HER = .1136                                 # the place counted from: the ant stands W before it (medium .193, small .161 blocks from the queen's middle line)


def side(name, x, y, off=0.0):
    """A place on the queen's side in the track's units: x to the ant's left, y up; off: that much nearer to the ant."""
    unit = dc.FIT[name][0] * da.SIZE[name] / da.PER_BLOCK
    h = max(0.0, y * unit)
    out = next(a + (b - a) * (h - u) / (v - u) for (u, a), (v, b) in zip(SIDE_OF_HER, SIDE_OF_HER[1:]) if h <= v)
    return (x, y, W + (FOOT_OF_HER - out) / unit - off)


def at_her(name):
    """How she lies pressed to the queen, for her size: her brow under the bulge, her mouth at the queen's side."""
    brow = lambda x, y, off=0.0: (x, y, min(side(name, x, y)[2], side(name, x, y + 2.6)[2] + 2.4) - off)  # noqa: E731
    return dict(jaw=brow(0, 2.6, .4), pitch=1, chest=-1, head=(-6, 0, 0), roll=0, waist=-1, belly=5, jaws=3, feel_l=side(name, 3.1, 4.3, .2), feel_r=side(name, -3.2, 3.8, .2)), brow


def press(name):
    """Close against her, quite still: the back end breathes, and once in a round a feeler slips a little down the queen's side and is laid back."""
    P, _ = at_her(name)
    L, S = SEAT, lambda *q: side(name, *q)
    beat = lambda t, n, a=0.0: math.sin(2 * math.pi * n * t / L + a)  # noqa: E731
    T = {'feel_l': [(0, P['feel_l']), (2.2, P['feel_l']), (2.9, S(3.3, 3.2, .2)), (3.4, S(3.3, 3.2, .2)), (3.52, S(3.6, 4.4, 1.2)), (3.68, S(2.9, 4.6, .1)), (4.6, P['feel_l'])],
         'head': [(0, P['head']), (2.6, P['head']), (3.5, (-4, 2, 3)), (4.7, P['head'])]}
    w = mover(name, P, T, (L, P), None, None, lambda t: {'jaw': (0, .10 * beat(t, 2), 0), 'waist': .5 * beat(t, 2, -.5), 'belly': 1.9 * beat(t, 2, -.8) - .5 * math.sin(2 * math.pi * t / .9)})
    return take(w, L, True, close=.3, fps=30)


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
    return take(mover(name, P, T, (2.65, P)), 2.7)


def press_clean(name):
    """She cleans the queen's side: short upward strokes with her mouth, three, then two a little further on, then one long one; her feeler tips stay close beside her jaws."""
    P, B = at_her(name)
    S = lambda *q: side(name, *q)  # noqa: E731
    T = {k: [(0, P[k])] for k in ('jaw', 'head', 'pitch', 'waist', 'belly', 'feel_l', 'feel_r', 'roll')}
    T['jaws'] = [(0, 3), (.3, 13), (3.75, 13), (4.0, 3)]
    for t0, x, y0, y1, long in ((.35, -.9, 1.9, 3.7, .30), (.83, -.8, 2.0, 3.8, .30), (1.29, -.7, 2.1, 4.1, .33), (2.05, 1.0, 2.2, 4.3, .32), (2.53, 1.1, 2.3, 4.4, .34), (3.10, .3, 2.0, 5.3, .52)):
        t1 = t0 + long
        T['jaw'] += [(t0, B(x, y0, .05)), (t1, B(x * 1.1, y1, .05))]
        T['head'] += [(t0, (-14, 4 * x, 5 * x)), (t1, (2 + (y1 - 3.7) * 6, 3 * x, 7 * x))]
        T['pitch'] += [(t0, 0), (t1, 2.5 + (y1 - 3.7))]
        T['waist'] += [(t0 + .05, -1), (t1 + .06, -5)]
        T['belly'] += [(t0 + .08, 4), (t1 + .09, 7)]
        T['roll'] += [(t0, 1.2 * x), (t1, 1.6 * x)]
        for s, w in (('feel_l', 1), ('feel_r', -1)):
            T[s] += [(t0, S(x + 1.9 * w, y0 + 2.2, .1)), (t1, S(x + 1.8 * w, y1 + 2.0, .1))]
    # before the second place she stops and asks with one feeler whether it is clean
    T['feel_l'] = [q for q in T['feel_l'] if not 1.63 < q[0] < 2.04] + [(1.74, S(.6, 5.2, 1.0)), (1.82, S(.1, 4.4)), (1.90, S(.1, 4.4))]
    T['feel_l'].sort(key=lambda q: q[0])
    w = mover(name, P, T, (4.2, P), None, {'l1': [(1.66, 1.80, (.7, 0, .3), .8), (3.78, 3.92, (0, 0, 0), .8)], 'r2': [(1.82, 1.96, (.5, 0, .3), .8), (3.90, 4.04, (0, 0, 0), .8)]})
    return take(w, 4.25)


def press_foot(name):
    """Somebody pushes in beside her: she gives way a little, lifts a front foot, lays it on the queen, it slips, and the second time it holds; then she takes it down again."""
    P, B = at_her(name)
    S = lambda *q: side(name, *q)  # noqa: E731
    up1, slip, up2 = S(3.7, 4.0, .3), S(3.9, 2.4, .5), S(3.4, 4.9, .2)
    off = lambda p, d, u: (p[0] + .7, p[1] + u, p[2] - d)  # noqa: E731
    front = {'l1': [(.55, None, 0), (.72, off(up1, 1.6, -.6), 10), (.90, up1, 50), (1.10, up1, 50), (1.30, slip, 35), (1.46, off(up2, 1.7, -.4), 10), (1.66, up2, 50), (3.0, up2, 50), (3.16, off(up1, 1.9, -.8), 10), (3.36, None, 0)]}
    T = {'jaw': [(.1, P['jaw']), (.42, B(-.9, 2.6, .8)), (.90, B(-.7, 3.1, .8)), (1.12, B(-.7, 3.1, .8)), (1.32, B(-.4, 2.3, .6)), (1.70, B(-.6, 3.2, .6)), (2.9, B(-.5, 3.0, .5)), (3.5, P['jaw'])],
         'roll': [(.1, 0), (.42, -3.5), (.95, -4), (1.15, -4), (1.34, 1.5), (1.72, -4), (2.9, -3), (3.4, .6), (3.6, 0)], 'pitch': [(.5, 1), (.95, 3), (1.3, 0), (1.72, 4), (2.9, 3), (3.5, 1)],
         'head': [(.1, P['head']), (.45, (-6, -5, -4)), (1.1, (-4, -4, -4)), (1.32, (-10, 3, 2)), (1.8, (-1, -3, -4)), (2.9, (-3, -2, -3)), (3.6, P['head'])],
         'waist': [(.1, -1), (.5, 1), (1.3, 1), (1.85, -4), (3.5, -1)], 'belly': [(.1, 5), (.55, 8), (1.45, 8), (1.95, 4), (2.6, 7), (3.5, 5)],
         'feel_l': [(0, P['feel_l']), (1.2, P['feel_l']), (1.32, S(3.2, 5.8, 1.5)), (1.5, S(2.0, 6.4, .1)), (2.3, S(2.0, 6.3, .1)), (3.2, P['feel_l'])]}
    w = mover(name, P, T, (3.7, P), front, {'r2': [(.22, .36, (-.9, 0, .4), .9), (3.42, 3.56, (0, 0, 0), .8)], 'l3': [(.40, .54, (-.6, 0, .5), .8), (3.54, 3.68, (0, 0, 0), .8)]})
    return take(w, 3.75)


WHO = {'dig_down': (dig_down, 'small', 'medium'), 'pick_up': (pick_up,), 'lay_down': (lay_down,), 'press': (press, 'small', 'medium'), 'press_feel': (press_feel, 'small', 'medium'),
       'press_clean': (press_clean, 'small', 'medium'), 'press_foot': (press_foot, 'small', 'medium')}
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
