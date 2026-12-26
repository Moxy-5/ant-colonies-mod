"""Driver ants: the swipe dig. In a small tunnel (8 by 8 pixels) a medium worker feels the wall, gives it one bite, and sweeps the soil out with her front
legs, standing on the other four; two cubes break, and their crumbs shoot low under her belly onto a pile. A second worker packs a load of it and
carries it out while the first one keeps on. docs/plans/driver-ants-ten/swipe.md
   python tools/driver_ants_swipe.py OUT [check|keys|black|at=1.2,3.4|close=1.2,3.4|load=8.2|film|slow|join=film0-5,film5-10,...]
   check=0-5, film=0-5, slow=0.8-3: only these seconds, so parts can run side by side; join puts the pieces named together as the film

A place on the stage is (x, y, z) in stage units: x 0 is the middle of the tunnel, y 0 its floor, z 0 the wall as the film begins; she digs towards -z, and we
look in from +x. A place in an ant's own frame is (left, up, forward) in her model's units. Times are seconds of the film. Times inside a bout of digging count from its bite.
"""
import bisect
import io
import math
import random
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_digging as dg  # noqa: E402
import driver_ants_walk as dw  # noqa: E402
import half_tunnels as ht  # noqa: E402

smooth, K, ONE, GONE = dw.smooth, dg.K, (1, 1, 1), (.001, .001, .001)
FILM = cf.ROOT / 'Blockbench/Driver-ant-films/films/swipe.mp4'
U = da.PER_BLOCK / 16                               # stage units in a pixel of a block
C = 4 * U                                           # a cube
S = da.SIZE['medium']
W = 7.35                                            # the wall, forward of her middle, when she digs (her units)
SIDE_X = 2.7                                        # how far beside the tunnel's middle she stands (stage)

# --- the time line -----------------------------------------------------------------------------------------------------
# a bout: the bite lands at 0; her front feet strike by turns; the soil gives at stroke GIVE; the strokes after it throw
STROKE0, BEAT, GIVE, STROKES = .62, .17, 4, 11
contact = lambda k: STROKE0 + BEAT * k  # noqa: E731
BREAK = contact(GIVE)                               # 1.30 after the bite
LAST = contact(STROKES - 1)                         # 2.32
END = 15.4
# (bite, side of the tunnel: +1 the near column of two cubes, wall z)
BOUTS = [(.95, 1, 0.0), (5.70, -1, 0.0), (11.0, 1, -C)]
STAND = W * S                                       # from the wall to her middle, stage


def ramp(t, a, b, soft=.25):
    """0 to 1 from a to b at an even speed, soft at both ends."""
    soft = min(soft, (b - a) / 2)
    t = min(max(t, a), b)

    def area(x):                                    # under a line that rises over soft and then stays at 1
        return x * x / 2 / soft if x < soft else x - soft / 2
    whole = b - a - soft
    if t <= b - soft:
        return area(t - a) / whole
    return 1 - (b - t) ** 2 / 2 / soft / whole


def curve(keys, t):
    """Through every key without stopping at any (a cubic with the slopes of its neighbours)."""
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    i = bisect.bisect_right([k[0] for k in keys], t)
    (t0, a), (t1, b) = keys[i - 1][:2], keys[i][:2]

    def slope(j):
        if j in (0, len(keys) - 1):
            return (0,) * len(a)
        (p, x), (q, y) = keys[j - 1][:2], keys[j + 1][:2]
        return tuple((v - w) / (q - p) for v, w in zip(y, x))
    h, u = t1 - t0, (t - t0) / (t1 - t0)
    m0, m1 = slope(i - 1), slope(i)
    return tuple((2 * u ** 3 - 3 * u * u + 1) * a[j] + (u ** 3 - 2 * u * u + u) * h * m0[j] + (3 * u * u - 2 * u ** 3) * b[j] + (u ** 3 - u * u) * h * m1[j] for j in range(len(a)))


# --- a worker: the shared walk, and what she does standing laid over it ------------------------------------------------
class Worker(dw.Walk):
    """moves: [(from, to, strides, [(x, z, yaw she gains)[, from, to]])]. tracks as in the digging film, places in her frame.
    front: {'l1': [(t, place or None, toe)]} her front feet when they work (None: where she stands). steps: {leg: [(from, to, offset, how high)]}."""

    def __init__(self, label, start, moves, tracks, front=None, steps=None, extra=None, name='medium'):
        ant = da.Ant(name, label=label)
        self.start, self.moves, self.tracks, self.front, self.steps, self.extra = start, moves, tracks, front or {}, steps or {}, extra
        super().__init__(ant, self._path)
        self.grid = [self._strides(-1 + i / 200) for i in range(int((END + 4) * 200))]
        self.pace = lambda t: (self._strides(t + .01) - self._strides(t - .01)) / .02 * self.period
        self.rump, self.ends = dg.corners(ant, 'gaster_back'), {s: dg.corners(ant, f'antenna_{da.SIDE[s]}_2') for s in 'lr'}
        self.keep = {}

    def _path(self, t):
        p = list(self.start)
        for a, b, _, parts in self.moves:
            for d, *when in parts:
                k = ramp(t, *(when or (a, b)))
                p = [v + w * k for v, w in zip(p, d)]
        return tuple(p)

    def _strides(self, t):
        # .54: one three of her feet is about to lift, the other just down; every move is a whole number of half strides, so she always stops on six feet
        return .54 + sum(n * ramp(t, a, b) for a, b, n, _ in self.moves)

    def strides(self, t):
        return self._strides(t)

    def when(self, n):
        i = min(max(bisect.bisect_left(self.grid, n), 1), len(self.grid) - 1)
        a, b = self.grid[i - 1], self.grid[i]
        return -1 + (i - 1 + (min(max((n - a) / (b - a), 0), 1) if b > a else 1)) / 200

    def own(self, t):
        """How much of her is hers and not the walk's."""
        k = 1.0
        for a, b, *_ in self.moves:
            k = min(k, max(1 - smooth((t - a) / .3), smooth((t - b + .3) / .4)))
        return k

    def feet_at(self, t, feet):
        out, self.lifted, self.toes = dict(feet), {}, {}
        for k, steps in self.steps.items():
            place = (0, 0, 0)
            for a, b, to, high in steps:
                if t >= a:
                    u = min(1.0, (t - a) / (b - a))
                    place = tuple(p + (q - p) * smooth(u) + (high * math.sin(math.pi * u) if i == 1 else 0) for i, (p, q) in enumerate(zip(place, to)))
                    self.lifted[k] = u < 1
            out[k] = tuple(p + q for p, q in zip(feet[k], place))
        for k, keys in self.front.items():
            i = bisect.bisect_right([q[0] for q in keys], t)
            if 0 < i < len(keys) and not (keys[i - 1][1] is None and keys[i][1] is None):
                home = (self.a.tip[k][0], self.a.tip[k][1], -self.a.tip[k][2])
                rest = tuple(h + f for h, f in zip(home, feet[k]))
                near = [(q[0], (*(rest if q[1] is None else q[1]), q[2])) for q in keys[max(0, i - 3):i + 3]]
                x, y, z, toe = curve(near, t)
                out[k], self.toes[k], self.lifted[k] = (x - home[0], max(y, home[1]) - home[1], z - home[2]), toe, True
        return out

    def pose(self, t):
        if t in self.keep:
            p, self.a.at, self.a.yaw, self.missed, self.lifted = self.keep[t]
            return p
        super().pose(t)
        a, g, P = self.a, self.g, self.period
        now, m = self.path(t), self.own(t)
        feet = self.feet_at(t, self.feet)
        ahead = lambda s: self.path(t + s * P)[2]  # noqa: E731
        beat = lambda k, late=0.0: math.sin(2 * math.pi * (k * (self.strides(t) - late) - .5 * dw.DOWN))  # noqa: E731
        look, h = -.62 * (ahead(.75) - now[2]), g['heavy']
        trail = [now[2] - ahead(-.35), ahead(-.35) - ahead(-.8)]
        T = {'twist': 0.0, 'wag': 0.0, 'load': 0.0, **{k: K(v, t) for k, v in self.tracks.items()}}
        for k, v in (self.extra(t) if self.extra else {}).items():             # what comes on top: the beat of the strokes, a shake of the head
            T[k] = tuple(p + q for p, q in zip(T[k], v)) if isinstance(v, tuple) else T[k] + v
        load = T['load']                  # with a load she carries her head higher
        w = dict(up=g['up'] + .5 * load + .09 * beat(2), roll=.9 * beat(1), yaw=1.1 * beat(1, .1), pitch=2.5 * load, chest=(g['chest'] + 6 * load, .3 * look, 0),
                 head=(g['head'] + 11 * load + 1.1 * h * beat(2, .12), (.7 * look - 1.6 * h * beat(1, .16)) * (1 - .4 * load), 0),
                 waist=(-3 * load, .75 * trail[0] - 1.6 * beat(1, .15), 0), belly=(1.2 * beat(2, .2), .8 * trail[1] - 2.4 * beat(1, .27), 0))
        hw, breath = T['head'], .5 * math.sin(2 * math.pi * t / .9)
        mix = lambda x, y: tuple(p + (q - p) * m for p, q in zip(x, y)) if isinstance(x, tuple) else x + (y - x) * m  # noqa: E731
        cy = T['twist']
        kw = dict(roll=mix(w['roll'], T['roll']), yaw=mix(w['yaw'], 0), pitch=mix(w['pitch'], T['pitch']), chest=mix(w['chest'], (T['chest'], cy, 0)),
                  head=mix(w['head'], (hw[0] - T['pitch'] - T['chest'], hw[1] - cy, hw[2])), waist=mix(w['waist'], (T['waist'], T['wag'], 0)),
                  belly=mix(w['belly'], (T['belly'] + breath, T['wag'], 0)), jaws=T['jaws'])
        q = a.model.world('head', dg.GRIP, a.pose(**kw))
        j = T['jaw']
        own = (j[0] - q[0], j[1] - q[1], j[2] + q[2])
        self.kw = dict(kw, slide=(own[0] * m, own[2] * m), up=w['up'] + (own[1] - w['up']) * m)
        p = a.pose(**self.kw, feet=feet, toes=self.toes)
        for _ in range(4):                          # her back end may rest on the ground, never go into it
            low = min(a.model.world('gaster_back', c, p)[1] for c in self.rump)
            if low > .06:
                break
            w3 = self.kw['waist']
            self.kw['waist'] = (w3[0] - (.1 - low) * 7, *w3[1:])
            p = a.pose(**self.kw, feet=feet, toes=self.toes)
        self.missed = dict(a.missed)
        lead = .5 * (ahead(1.1) - now[2])
        for i, s in enumerate('lr'):                # the walk's tap and her own touch, one into the other
            q, v = self.stepped(t, .30 + .5 * i, dw.TAP, self.spot(s))
            tap, side, rise, f = self.back(now, q), (1 if s == 'l' else -1), math.sin(math.pi * v), T['feel_' + s]
            wide, high = 1.6 * load, 1.4 * load     # round the load, not through it
            self._reach(p, s, mix((tap[0] + side * (.8 * rise + wide), .2 + high + 1.6 * rise, -tap[1] - .6 * rise), (f[0], f[1], -f[2] + .12)), lead)
        self.keep[t] = (p, a.at, a.yaw, self.missed, self.lifted)
        return p

    spot = dg.Digger.spot


def joined(*parts):
    """Tracks one after the other: {name: keys} each with its own times already."""
    out = {}
    for p in parts:
        for k, v in p.items():
            out.setdefault(k, []).extend(v)
    return {k: sorted(v, key=lambda q: q[0]) for k, v in out.items()}


# --- the digger ---------------------------------------------------------------------------------------------------------
G = W + 1.35
FOLD = {'l': (5.6, 7.9, 3.6), 'r': (-5.6, 7.9, 3.6)}                          # her feelers, laid back out of the flying dirt


def bout(b, first=False):
    """The body's tracks for one bout, and her front feet, from the feel to the last stroke."""
    e = LAST + .16                                  # she comes down again
    at = lambda *ks: [(b + k[0], *k[1:]) for k in ks]  # noqa: E731
    tracks = {
        'jaw': at((-.75, (0, 2.7, W - .9)), (-.55, (.8, 3.3, W - .7)), (-.32, (-.6, 2.6, W - .85)), (-.12, (0, 2.9, W - 1.1)), (0, (0, 2.9, G), 1.5), (.12, (0, 2.9, G)), (.21, (.25, 3.1, G - .1)),
                  (.30, (-.2, 3.0, G - .1)), (.42, (0, 4.6, W - 1.3), .7), (.55, (0, 5.7, W - .5)), (BREAK - .02, (0, 5.6, W - .4)), (BREAK + .22, (0, 5.2, W + .5)), (LAST - .1, (0, 5.0, W + .6)),
                  (e - .02, (0, 4.4, W - .5))),
        'pitch': at((-.75, 2), (-.12, 6), (0, 1, 1.5), (.12, 1), (.42, 7), (.55, 8), (LAST, 7), (e + .2, 3)),
        'chest': at((-.75, 0), (0, 3), (.12, 2), (.42, 5), (.55, 6), (LAST, 6), (e + .2, 2)),
        'head': at((-.75, (-4, 0, 0)), (-.55, (2, 7, -3)), (-.32, (-7, -6, 3)), (-.12, (5, 0, 0)), (0, (-6, 0, 0), 1.5), (.12, (-6, 0, 0)), (.21, (-3, 6, 12)), (.30, (-3, -6, -12)), (.42, (12, 0, 0), .7),
                   (.55, (22, 0, 0)), (BREAK, (22, 0, 0)), (BREAK + .22, (15, 0, 0)), (LAST, (14, 0, 0)), (e + .2, (4, 0, 0))),
        'roll': at((-.12, 0), (.21, 2), (.30, -2), (.42, 0)),
        'waist': at((-.75, -4), (-.12, 2), (.06, -9), (.42, -10), (.6, -15), (LAST, -15), (e + .25, -4)),
        'belly': at((-.75, 4), (0, 3), (.42, 4), (.65, -4), (LAST, -4), (e + .3, 5)),
        'jaws': at((-.3, 2), (-.12, 32), (0, 30), (.10, 11), (.32, 11), (.45, 20), (.62, 5), (e, 3)),
        'feel_l': at((-.75, (2.9, 3.6, W)), (-.65, (2.9, 3.6, W)), (-.53, (1.6, 5.5, W - .7)), (-.44, (1.5, 5.4, W)), (-.36, (1.5, 5.4, W)), (-.12, (4.0, 6.2, W - 2.2)), (.12, (4.6, 6.6, W - 2)), (.45, FOLD['l']), (e, FOLD['l']), (e + .25, (4.2, 6.0, W - 1.4))),
        'feel_r': at((-.75, (-2.6, 5.4, W - .9)), (-.62, (-1.9, 4.4, W)), (-.54, (-1.9, 4.4, W)), (-.42, (-3.0, 4.2, W - .7)), (-.32, (-3.1, 2.9, W)), (-.25, (-3.1, 2.9, W)), (-.08, (-4.0, 6.2, W - 2.2)), (.12, (-4.6, 6.4, W - 2)), (.50, FOLD['r']),
                     (e, FOLD['r']), (e + .30, (-4.2, 6.0, W - 1.4)))}
    front = {}
    for s, side in (('l1', 1), ('r1', -1)):
        ks = [k for k in range(STROKES) if (k % 2 == 0) == (side > 0)]
        keys = [(contact(ks[0]) - .32, None, 0), (contact(ks[0]) - .13, (3.9, 5.6, 4.6), -10)]
        for k in ks:
            c, deep = contact(k), 0.0 if k < GIVE else .9        # once the soil is loose she reaches a little further in
            top = (3.0, 5.0 - .4 * (k % 3), W - .70 + deep)
            keys += [(c, top, 45), (c + .035, (3.0, top[1] - .5, W - .72 + deep), 45), (c + .085, (2.4, 1.3, W - .9 + deep), 25), (c + .115, (2.1, .5, W - 1.9), 0), (c + .165, (1.9, .5, 2.4), -35), (c + .195, (2.6, 1.2, 1.0), -45),
                     (c + .245, (4.1, 3.2, 2.4), -25), (c + .295, (4.0, 5.3, 5.0), 0)]
        end = contact(ks[-1]) + .245
        keys = [q for q in keys if q[0] < end + .01] + [(end + .17, None, 0)]
        front[s] = [(b + t, None if p is None else (side * p[0], p[1], p[2]), toe) for t, p, toe in keys]
    brace = {'l2': [(b + .31, b + .40, (.4, 0, 1.9), .9), (b + e + .16, b + e + .30, (0, 0, 0), .9)], 'r2': [(b + .41, b + .50, (-.4, 0, 1.9), .9), (b + e + .24, b + e + .38, (0, 0, 0), .9)],
             'l3': [(b + .10, b + .20, (.5, 0, -.3), .8), (b + e + .30, b + e + .42, (0, 0, 0), .8)], 'r3': [(b + .20, b + .30, (-.5, 0, -.3), .8), (b + e + .08, b + e + .20, (0, 0, 0), .8)]}
    return tracks, front, brace


def flurry(t):
    """The beat of the strokes in the rest of her: she leans on the side that strikes, and her back end swings against it."""
    for b, *_ in BOUTS:
        w = smooth((t - b - STROKE0 + .15) / .15) * (1 - smooth((t - b - LAST) / .2))
        if w:
            q = math.pi * (t - b - STROKE0) / BEAT
            s, d, late = math.cos(q), math.cos(2 * q), math.cos(q - 1.1)
            return {'roll': 3.0 * w * s, 'twist': -6 * w * s, 'wag': 4.5 * w * late, 'pitch': -1.5 * w * d, 'belly': 3.2 * w * math.cos(2 * q - 1.6), 'waist': 1.6 * w * math.cos(2 * q - 1.0), 'jaw': (0, -.26 * w * d, .30 * w * d), 'head': (-2 * w * d, 0, 3 * w * s)}
    return {}


SIT, SHAKE = BOUTS[0][0] + BREAK + .30, BOUTS[0][0] + LAST + .80                # a clod lands on her head; she shakes it off
OFF = SHAKE + .17


def shake(t):
    u = t - SHAKE
    if not -.02 < u < .5:
        return {}
    k = smooth((u + .02) / .06) * (1 - smooth((u - .3) / .2))
    return {'head': (0, 15 * k * math.sin(2 * math.pi * 7.5 * u), 17 * k * math.sin(2 * math.pi * 7.5 * u + .5)), 'roll': 2.2 * k * math.sin(2 * math.pi * 7.5 * u - .6), 'wag': 3 * k * math.sin(2 * math.pi * 7.5 * u - 1.4)}


def digger():
    T, front, steps = [], {'l1': [], 'r1': []}, {}
    for i, (b, *_) in enumerate(BOUTS):
        tr, fr, br = bout(b)
        T.append(tr)
        for k in fr:
            front[k] += fr[k]
        for k in br:
            steps.setdefault(k, []).extend(br[k])
    # after the first bout: the clod on her head. A still moment, one feeler goes up to it, and she shakes
    h = SHAKE
    T.append({'jaw': [(h - .5, (0, 4.0, W - .3)), (h - .1, (0, 3.6, W + .2)), (h + .4, (0, 3.2, W - .1))],
              'head': [(h - .52, (8, 0, 0)), (h - .40, (8, 0, 0)), (h - .24, (2, 0, -13)), (h - .04, (0, 0, -15)), (h + .02, (-8, 0, 0)), (h + .4, (0, 0, 0))],
              'feel_l': [(h - .46, (4.6, 7.0, 6.0)), (h - .30, (2.2, 6.9, 5.4)), (h - .08, (2.0, 6.8, 5.4)), (h + .02, FOLD['l']), (h + .30, FOLD['l']), (h + .48, (3.4, 4.6, W - .4))],
              'feel_r': [(h - .1, (-4.4, 6.4, W - 2)), (h + .02, FOLD['r']), (h + .30, FOLD['r']), (h + .48, (-3.4, 4.0, W - .2))]})
    # the last seconds: the next column is felt already
    e = BOUTS[2][0] + LAST + 1.5
    T.append({'jaw': [(e, (0, 2.7, W - .9)), (e + .25, (.8, 3.3, W - .7)), (e + .5, (-.6, 2.6, W - .85))], 'head': [(e, (-4, 0, 0)), (e + .25, (2, 7, -3)), (e + .5, (-7, -6, 3))]})
    a, b, c = BOUTS
    x = SIDE_X
    z0 = STAND
    # sideways she first draws back a little, so that her jaws clear the wall
    aside = lambda f, to, dx: (f, to, 3.0, [((dx, 0, 0),), ((0, 1.6, 0), f, f + .35), ((0, -1.6, 0), to - .4, to)])  # noqa: E731
    moves = [aside(a[0] + LAST + 1.16, b[0] - .46, -2 * x), (b[0] + LAST + .45, c[0] - .55, 4.5, [((2 * x, 0, 0),), ((0, 1.2, 0), b[0] + LAST + .45, b[0] + LAST + .9), ((0, -C - 1.2, 0),)]),
             aside(c[0] + LAST + .55, c[0] + LAST + 1.55, -2 * x)]
    return Worker('digger', (x, z0, 0.0), moves, joined(*T), front, steps, lambda t: {**flurry(t), **shake(t)})


# --- the carrier --------------------------------------------------------------------------------------------------------
PILE = (.8, 18.9)                                   # the first pile's middle, stage x, z
REACH = 10.9                                        # the middle of the load, forward of her middle, as she takes it
LOAD = (2.25, 1.55, 1.75)                           # half the load: wide, high, deep (stage)
COME, HUG, SHUT2 = 4.05, (4.95, 5.23, 5.51, 5.79, 6.07), 6.68                 # she stands; her front feet gather, by turns; her jaws shut
SHOWER = BOUTS[1][0] + BREAK + .50                  # the next cubes come flying: 6.95


def carrier():
    x, z = 1.6, PILE[1] + 3.6 + REACH * S           # where she stands to load
    P = W + .9                                      # the pile's edge, forward of her
    s = SHUT2
    fold = {k: (v[0] * .95, 6.6, 3.0) for k, v in FOLD.items()}
    T = {'jaw': [(COME, (0, 2.6, P - .8)), (COME + .35, (.7, 3.0, P - .6)), (COME + .65, (-.5, 2.5, P - .6)), (HUG[0], (0, 4.4, P - .4)), (HUG[-1], (0, 4.4, P - .2)), (s - .18, (0, 3.9, P - .2)), (s - .04, (0, 2.2, P + 1.6), 1.4), (s + .08, (0, 2.2, P + 1.6)),
                 (s + .30, (0, 4.5, P - .2), .8), (s + .48, (0, 4.1, P - .4)), (SHOWER - .02, (0, 4.1, P - .4)), (SHOWER + .10, (0, 3.6, P - 1.5), .6), (SHOWER + .75, (0, 3.6, P - 1.4)), (SHOWER + 1.0, (0, 4.2, P - .6))],
         'pitch': [(COME, 1), (HUG[0], 3), (HUG[-1], 2), (s, -2), (s + .3, 7, .8), (s + .5, 4), (SHOWER, 4), (SHOWER + .1, 1, .6), (SHOWER + .75, 1), (SHOWER + 1.0, 3)],
         'chest': [(COME, -2), (HUG[0], -1), (s, -4), (s + .3, 6, .8), (s + .5, 3), (SHOWER, 3), (SHOWER + .1, 0, .6), (SHOWER + .75, 0), (SHOWER + 1.0, 3)],
         'head': [(COME, (-6, 0, 0)), (COME + .35, (0, 7, -4)), (COME + .65, (-8, -6, 3)), (HUG[0], (8, 0, 0)), (HUG[-1], (8, 0, 0)), (s - .18, (4, 0, 0)), (s - .04, (-3, 0, 0)), (s + .08, (-3, 0, 0)), (s + .30, (14, 0, 0), .8), (s + .48, (8, 0, 0)), (SHOWER, (8, 0, 0)),
                  (SHOWER + .1, (4, -4, -5), .6), (SHOWER + .75, (4, -4, -5)), (SHOWER + 1.0, (8, 0, 0))],
         'roll': [(0, 0)],
         'waist': [(COME, 0), (HUG[0], 4), (s, 6), (s + .32, -8), (s + .55, -2), (SHOWER, -2), (SHOWER + .14, 5, .6), (SHOWER + .75, 4), (SHOWER + 1.0, 0)],
         'belly': [(COME, 4), (s, 8), (s + .35, -4), (s + .6, 5), (SHOWER + .16, 14, .6), (SHOWER + .8, 10), (SHOWER + 1.1, 4)],
         'jaws': [(0, 2), (HUG[-1], 2), (s - .16, 44), (s - .04, 44), (s + .06, 25)],
         'load': [(0, 0), (s + .3, 0), (s + .6, 1)],
         'feel_l': [(COME, (2.6, 2.0, P + .9)), (COME + .15, (1.9, 3.6, P + 1.3)), (COME + .25, (1.9, 3.6, P + 1.3)), (COME + .40, (3.0, 4.8, P)), (COME + .53, (2.9, 1.4, P + .5)), (COME + .61, (2.9, 1.4, P + .5)), (COME + .85, (4.6, 6.0, P - 2)), (s, (4.8, 6.2, P - 2)), (s + .3, (5.0, 7.0, P - 2)),
                    (SHOWER, (4.6, 5.8, P - 1.4)), (SHOWER + .1, fold['l'], .6), (SHOWER + .42, fold['l']), (SHOWER + .58, (4.6, 6.8, P - 1.6)), (SHOWER + .70, (4.4, 5.6, P - 1.0)), (SHOWER + .95, (4.8, 4.6, P - 1.2))],
         'feel_r': [(COME, (-2.4, 3.2, P)), (COME + .11, (-1.6, 2.6, P + 1.0)), (COME + .21, (-1.6, 2.6, P + 1.0)), (COME + .35, (-3.0, 4.6, P)), (COME + .47, (-3.4, 2.4, P + .6)), (COME + .57, (-3.4, 2.4, P + .6)), (COME + .91, (-4.6, 5.8, P - 2)), (s, (-4.8, 6.0, P - 2)), (s + .34, (-5.0, 6.8, P - 2)),
                    (SHOWER, (-4.6, 5.8, P - 1.4)), (SHOWER + .12, fold['r'], .6), (SHOWER + .72, fold['r']), (SHOWER + 1.0, (-4.8, 4.8, P - 1.2))]}
    steps = {'l3': [(6.32, 6.43, (0, 0, 1.6), .8), (7.02, 7.14, (0, 0, 0), .8)], 'r3': [(6.45, 6.56, (0, 0, 1.6), .8), (7.08, 7.20, (0, 0, 0), .8)]}
    front = {}
    for k, side in (('l1', 1), ('r1', -1)):
        hs = [h for i, h in enumerate(HUG) if (i % 2 == 0) == (side > 0)]
        keys = [(hs[0] - .36, None, 0)]
        for h in hs:                                # out over the dirt, down, and in against the load
            keys += [(h - .14, (4.5, 4.4, W - .6), 0), (h, (4.3, 3.2, W + .9), 40), (h + .12, (4.0, 1.2, W + .7), 30), (h + .24, (3.9, .9, W - .3), 0)]
        keys += [(s - .24, (4.6, 3.4, W - .3), 0), (s - .08, (4.0, 2.3, W + 1.0), 40), (s + .08, (4.0, 2.0, W + 1.0), 40), (s + .22, (4.6, 2.6, W - .9), 0), (s + .40 + .05 * side, None, 0)]
        front[k] = [(t, None if p is None else (side * p[0], *p[1:]), toe) for t, p, toe in keys]
    go = SHOWER + .85
    moves = [(-.5, COME, 13.0, [((-1.0, -52.0, 0),)]),
             (go, 11.0, 9.0, [((1.5, 8.5, 0), go, go + 1.4), ((0, 0, 178), go + .1, 10.9), ((3.2, 3.0, 0), 9.0, 11.0)]),
             (11.0, 14.6, 10.5, [((0, 46.0, 0),)])]
    # the second move hands straight over to the third: she does not stop between them
    return Worker('carrier', (x + 1.0, z + 52.0, 0.0), moves, joined(T), front, steps)


HUG2 = (13.95, 14.23, 14.51, 14.79, 15.07)


def second():
    """Another one comes in for the next load."""
    x, z = -1.8, PILE[1] + 3.6 + REACH * S
    P, h, k = W + .9, HUG2, 13.05
    T = {'jaw': [(k, (0, 2.6, P - .8)), (k + .3, (.7, 3.0, P - .6)), (k + .6, (-.5, 2.5, P - .6)), (h[0], (0, 4.4, P - .4)), (h[-1], (0, 4.4, P - .2))], 'pitch': [(k, 1), (h[0], 3)], 'chest': [(0, -1)], 'roll': [(0, 0)],
         'head': [(k, (-6, 0, 0)), (k + .3, (0, 7, -4)), (k + .6, (-8, -6, 3)), (h[0], (8, 0, 0))], 'waist': [(k, 0), (h[0], 4)], 'belly': [(0, 4)], 'jaws': [(0, 2)],
         'feel_l': [(k, (2.6, 2.0, P + .9)), (k + .15, (1.9, 3.6, P + 1.3)), (k + .25, (1.9, 3.6, P + 1.3)), (k + .4, (3.0, 4.8, P)), (k + .55, (2.9, 1.4, P + .5)), (k + .62, (2.9, 1.4, P + .5)), (h[0] - .05, (4.6, 6.0, P - 2))],
         'feel_r': [(k, (-2.4, 3.2, P)), (k + .1, (-1.6, 2.6, P + 1.0)), (k + .2, (-1.6, 2.6, P + 1.0)), (k + .35, (-3.0, 4.6, P)), (k + .48, (-3.4, 2.4, P + .6)), (k + .58, (-3.4, 2.4, P + .6)), (h[0], (-4.6, 5.8, P - 2))]}
    front = {}
    for leg, side in (('l1', 1), ('r1', -1)):
        hs = [q for i, q in enumerate(h) if (i % 2 == 0) == (side > 0)]
        keys = [(hs[0] - .36, None, 0)]
        for q in hs:
            keys += [(q - .14, (4.5, 4.4, W - .6), 0), (q, (4.3, 3.2, W + .9), 40), (q + .12, (4.0, 1.2, W + .7), 30), (q + .24, (3.9, .9, W - .3), 0)]
        keys += [(END + .2, (4.5, 4.4, W - .6), 0), (END + .5, None, 0)]
        front[leg] = [(t, None if p is None else (side * p[0], *p[1:]), toe) for t, p, toe in keys]
    moves = [(8.3, k, 14.0, [((0, -60.0, 0),), ((3.2, 0, 0), 11.8, 12.9)])]
    return Worker('second', (x - 3.2, z + 60.0, 0.0), moves, joined(T), front)


# --- the soil: the tunnel cut open, the cubes that break, their cracks, the crumbs ---------------------------------------
class Stage(cf.Stage):
    """The film stage with its sun moved, so that it shines in at the open side and onto the wall she digs."""

    def __enter__(self):
        page = cf.PAGE
        cf.PAGE = page.replace('sun.position.set(-90,150,-70)', 'sun.position.set(-105,95,85)').replace('0xfdf6ea,0x9c8c66,GPX>1?0.9:0.66', '0xfdf6ea,0xa08c70,0.72').replace('gr.position.y=-0.02', f'gr.position.y={-C - .02}')
        try:
            return super().__enter__()
        finally:
            cf.PAGE = page


class Earth(ht.Soil):
    def matrices(self, pose, hidden=None):
        if (pose or {}).get('gone'):
            return [None]
        return [[ht.U, 0, 0, 0, ht.U, 0, 0, 0, ht.U, 0, -4 * ht.U, 0]]


COLUMN = [(0 if side > 0 else -1, -1 if z == 0 else -2) for _, side, z in BOUTS]        # the cubes of a bout: x and z in cubes


def earth():
    cells = {(x, y, z) for x in range(-3, 1) for y in range(0, 4) for z in range(-6, 15)}
    cells -= {(x, y, z) for x in (-1, 0) for y in (1, 2) for z in range(0, 15)}
    cells -= {(0, 3, z) for z in range(-6, 15)}                                   # the roof's near half is off, for light and a clear view
    dug = [{(x, 1, z), (x, 2, z)} for x, z in COLUMN]
    return Earth(cells - set().union(*dug), label='soil'), [Earth(d, label=f'dug{i}') for i, d in enumerate(dug)]


def loose_earth(n=16):
    """The same soil, broken up: a little lighter than the wall, so that it shows."""
    r, im = random.Random(11), Image.new('RGB', (n, n))
    for i in range(n * n):
        im.putpixel((i % n, i // n), r.choice([(174, 112, 72), (163, 102, 64), (184, 121, 79), (150, 92, 57), (168, 107, 68)]))
    b = io.BytesIO()
    im.save(b, 'PNG')
    return b.getvalue()


def fresh():
    """What a bout lays bare is damp, so it is darker than the old wall: a thin skin on every face of soil round the hole."""
    solid, skins = set(earth()[0].cells), {}
    left = [{(x, y, z) for y in (1, 2)} for x, z in COLUMN]
    for n, hole in enumerate(left):
        around = solid | set().union(*left[n + 1:])
        for x, y, z in hole:
            for f, d in enumerate(((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, -1))):
                o = (x + d[0], y + d[1], z + d[2])
                if o in around:
                    to = next((m for m, h in enumerate(left) if o in h), None)
                    lo = [v * C - (C if i == 1 else 0) for i, v in enumerate((x, y, z))]
                    size = [C, C, C]
                    i = next(i for i in range(3) if d[i])
                    lo[i] += (C - .03 if d[i] > 0 else 0)
                    size[i] = .03
                    skins[f'skin{n}{"" if to is None else to}_{x}{y}{f}'] = ((0, 0, 0), [(tuple(lo), tuple(size))])
    r, im = random.Random(8), Image.new('RGB', (16, 16))
    for i in range(256):
        im.putpixel((i % 16, i // 16), r.choice([(112, 66, 41), (102, 59, 36), (120, 73, 46), (94, 54, 33), (108, 64, 41)]))
    b = io.BytesIO()
    im.save(b, 'PNG')
    return dg.Prop('fresh', skins, b.getvalue(), 16, per=U)


def cracks():
    """Dark lines that run out from the place she bites: on the wall, and round the corner on the side we see. Thin plates, half a pixel wide."""
    h, plates = U / 2, {}
    for n, ((b, side, wz), (cx, cz)) in enumerate(zip(BOUTS, COLUMN)):
        r, seen, i = random.Random(40 + n), set(), 0
        x0, y0 = side * SIDE_X, 2.9 * S
        for j in range(7):                          # seven lines, each a crooked walk outwards
            a = math.pi * (.02 + .16 * j) + r.uniform(-.08, .08)
            x, y = x0, y0
            for q in range(r.randint(9, 20)):
                a += r.uniform(-.42, .42)
                x, y = x + h * math.cos(a), y + h * abs(math.sin(a) + .12)
                g = (math.floor(x / h), math.floor(y / h))
                far = math.dist((x, y), (x0, y0))
                if g in seen or y > 2 * C - h or y < 0:
                    continue
                seen.add(g)
                lo, hi = cx * C, cx * C + C
                if lo < x < hi:
                    plates[f'crack{n}_{i}'] = (far, ((g[0] * h, g[1] * h, wz), (h, h, .05)))
                elif x >= hi and cx == 0:           # round the corner, onto the cut side
                    plates[f'crack{n}_{i}'] = (far, ((hi, g[1] * h, wz - (g[0] * h - hi) - h), (.05, h, h)))
                i += 1
    prop = dg.Prop('cracks', {k: ((0, 0, 0), [box]) for k, (_, box) in plates.items()}, dg.earth(31, 66, 8), 8, per=h)
    return prop, {k: far for k, (far, _) in plates.items()}


def lerp(a, b, k):
    return tuple(x + (y - x) * k for x, y in zip(a, b))


class Crumb:
    """One crumb of soil: a list of (from when, where it is as time goes)."""

    def __init__(self, i, r, size):
        self.i, self.size, self.segs, self.spin = i, size, [], r.choice((-1, 1)) * r.choice((1, 2))
        self.turn = r.uniform(-35, 35)

    def add(self, t, f):
        self.segs.append((t, f))

    def at(self, t):
        """(place, turn, scale) or None before it is there."""
        i = bisect.bisect_right([s[0] for s in self.segs], t)
        return self.segs[i - 1][1](t) if i else None


def rest(p, yaw):
    return lambda t: (p, (0, yaw, 0), 1.0)


def go(t0, t1, p, q, yaw, high=0.0, spin=0, big=1.0, power=1.0, late=0.0):
    """From p to q; high: how far it hops above the straight line; big: its size as it sets off, late: how long it hangs on before it falls."""
    def f(t):
        u = min(1.0, max(0.0, (t - t0 - late) / (t1 - t0 - late)))
        if big > 1:                                 # it falls: ever faster down, and the lump goes to crumbs on the way
            return (*[p[i] + (q[i] - p[i]) * (u * u if i == 1 else u) for i in range(3)],), (90 * spin * u, yaw * u, 0), 1 + (big - 1) * (1 - u) ** 2
        k = u if high else smooth(u)
        x, y, z = lerp(p, q, k ** power)
        return (x, y + 4 * high * u * (1 - u), z), (90 * spin * u, yaw, 0), 1.0
    return f


class Pile:
    """Crumbs lying on each other: each is put where it lies lowest, not too far from where it was thrown."""

    def __init__(self):
        self.lie = []                               # (crumb, x, z)
        self.y = {}

    def height(self, c, x, z, among):
        top = 0.0
        for o, ox, oz in among:
            if abs(ox - x) < .43 * (o.size + c.size) and abs(oz - z) < .43 * (o.size + c.size):
                top = max(top, self.y[o.i] + o.size / 2)
        return top + c.size / 2

    def land(self, c, x, z, r, spread, clear=-99):
        best = min(((self.height(c, a, b, self.lie) + .07 * math.dist((a, b), (x, z)), a, b) for a, b in [(x + r.gauss(0, spread), max(clear + c.size / 2, z + r.gauss(0, spread))) for _ in range(12)]))
        self.y[c.i] = self.height(c, best[1], best[2], self.lie)
        self.lie.append((c, best[1], best[2]))
        return (best[1], self.y[c.i], best[2])

    def take(self, gone):
        """These are carried off; the others sink. Returns {crumb: (old place, new place)} of those that moved."""
        old, keep, moved = dict(self.y), [q for q in self.lie if q[0].i not in gone], {}
        self.lie = []
        for c, x, z in keep:
            y = self.height(c, x, z, self.lie)
            self.lie.append((c, x, z))
            if abs(y - old[c.i]) > .01:
                moved[c] = ((x, old[c.i], z), (x, y, z))
            self.y[c.i] = y
        return moved


CRUMBS = 63                                         # to a bout of two cubes


class Scene:
    def __init__(self):
        self.dig, self.car, self.sec = digger(), carrier(), second()
        self.workers = [self.dig, self.car, self.sec]
        self.soil, self.dug = earth()
        self.cracks, self.far = cracks()
        self.fresh = fresh()
        self._crumbs()
        for w in self.workers:
            w.a.lift = 0.0
        self.actors = [w.a for w in self.workers] + [self.soil, *self.dug, self.cracks, self.fresh, self.loose]

    # --- the crumbs' whole way, worked out once -------------------------------------------------------------------------
    def _crumbs(self):
        r = random.Random(12)
        self.crumbs, piles = [], [Pile(), Pile()]
        todo = []                                   # (time, what happens), done in order
        for n, (b, side, wz) in enumerate(BOUTS):
            cs = [Crumb(n * 100 + i, r, r.uniform(.7, 1.45)) for i in range(CRUMBS)]
            self.crumbs += cs
            x0, t0 = COLUMN[n][0] * C + C / 2, b + BREAK
            me = (side * SIDE_X, wz + STAND)
            # how it lies in front of her after it came down: a slope that leans away from her
            slots, slope = [], Pile()
            for c in cs:
                d = r.random() ** .8
                slots.append((c, (min(max(side * SIDE_X + (x0 - side * SIDE_X) * d + r.uniform(-1, 1) * (2.0 + 3.6 * d), x0 - C / 2 + 1.8), x0 + C / 2 - 1.8), wz - .9 - 7.5 * d)))
            slots.sort(key=lambda q: -q[1][1])
            size = [c.size for c, _ in slots]
            places = [slope.land(c, *p, r, .9) for c, p in slots]
            order = [c for c, _ in slots]
            throws = [contact(k) + b for k in range(GIVE + 1, STROKES)]
            per = [len(order) * (i + 1) // len(throws) - len(order) * i // len(throws) for i in range(len(throws))]
            cells = [(x0 + C / 3 * (i - 1), 2 * C / 7 * (j + .5), wz - C / 3 * (k + .5)) for i in range(3) for j in range(7) for k in range(3)]
            for i, c in enumerate(order):           # the cubes give: every crumb is a lump of them that drops to its place
                p = places[i]
                q = min(cells, key=lambda e: abs(e[0] - p[0]) + .4 * abs(e[2] - p[2]) + r.uniform(0, 2.5))
                cells.remove(q)
                c.big, c.late = 4.3 / c.size, .01 + .05 * q[1] / C + r.uniform(0, .09)
                fall = c.late + .09 + .24 * math.sqrt(max(0.0, q[1] - p[1]) / (2 * C))
                c.add(t0, go(t0, t0 + fall, q, p, c.turn, spin=c.spin, big=c.big, late=c.late))
                c.add(t0 + fall, rest(p, c.turn))
                c.down = t0 + fall
            chips = []
            for k in range(GIVE):
                foot, tk = (1 if k % 2 == 0 else -1), b + contact(k)
                for j in range(4):
                    c = Crumb(n * 100 + CRUMBS + 4 * k + j, r, r.uniform(.34, .6))
                    p = (me[0] + foot * 3.0 * S + r.uniform(-.5, .5), (5.0 - .4 * (k % 3)) * S - .3 * j, wz + .35)
                    q = (p[0] + r.uniform(-1.4, 1.4), c.size / 2, wz + r.uniform(.6, 2.6))
                    c.add(tk + .02 * j, go(tk + .02 * j, tk + .02 * j + .2, p, q, c.turn, high=.7, spin=c.spin))
                    c.add(tk + .02 * j + .2, rest(q, c.turn))
                    c.down = tk + .3
                    chips.append(c)
                    self.crumbs.append(c)
            clod = max(order[-20:], key=lambda c: c.size) if n == 0 else None
            line = [c for c in order if c is not clod]
            for j, c in enumerate(chips):           # they go with the first loose soil
                todo.append((throws[j % 2] + .045 + .008 * j, 'throw', n, c, (1, -1)[j % 2], me))
            first = 0
            for s, (tk, m) in enumerate(zip(throws, per)):
                hand, first = line[first:first + m], first + m
                foot = 1 if (s + GIVE + 1) % 2 == 0 else -1
                for j, c in enumerate(hand):
                    todo.append((tk + .045 + .012 * j, 'throw', n, c, foot, me))
                for i in range(first, len(line)):   # what is left slides down to her
                    todo.append((tk + .07, 'slide', n, line[i], (places[i - first][0], places[i - first][1] + (line[i].size - size[i - first]) / 2, places[i - first][2])))
            if clod:
                self.clod = clod
        for h in HUG:
            todo.append((h + .10, 'hug', None, None))
        for h in HUG2:
            todo.append((h + .10, 'more', None, None))
        todo.sort(key=lambda q: q[0])
        # the load: how its crumbs sit round a core
        self.car.pose(SHUT2)
        a = self.car.a
        p = self.car.pose(SHUT2)
        x, z, yaw = self.car.path(SHUT2)
        ground = (x, LOAD[1] + .02, z - REACH * S)
        A, o = dg.axes(a, 'head', p), a.world('head', (0, 0, 0), p)
        self.hold = (da.tr(A), da.app(da.tr(A), da.sub(ground, o)))
        self.ground = ground
        self.core = Crumb(999, r, 1.0)
        seats, taken = [], []
        n = 30
        for i in range(n):
            y = 1 - 2 * (i + .5) / n
            w, g = math.sqrt(1 - y * y), i * 2.39996
            seats.append((LOAD[0] * .80 * w * math.cos(g), LOAD[1] * .74 * y, LOAD[2] * .78 * w * math.sin(g)))
        seats.sort(key=lambda q: q[1])
        share, hit = [seats[i * n // len(HUG):(i + 1) * n // len(HUG)] for i in range(len(HUG))], 0
        for t, what, n, c, *more in todo:
            if what == 'slide':
                p, to = c.at(t)[0], more[0]
                if math.dist(p, to) > .02 and t >= c.down:
                    c.add(t, go(t, t + .11, p, to, c.turn, spin=c.spin if math.dist(p, to) > .8 else 0))
                    c.add(t + .11, rest(to, c.turn))
                elif t < c.down:                    # still falling: it falls to the new place
                    c.segs = c.segs[:1]
                    c.segs[0] = (c.segs[0][0], go(c.segs[0][0], c.down, c.at(c.segs[0][0])[0], to, c.turn, spin=c.spin, big=c.big, late=c.late))
                    c.add(c.down, rest(to, c.turn))
            elif what == 'throw':
                foot, me = more
                self._throw(t, n, c, foot, me, piles[0 if n < 2 else 1], r, n == 1 and hit < 4)
                hit += n == 1
            elif what == 'more':                    # the next one pulls some towards herself
                pile, aim = piles[0], (-1.8, PILE[1] + 2.6)
                near = sorted(pile.lie, key=lambda q: math.dist(q[1:], aim) - .8 * pile.y[q[0].i])[:5]
                old = {o.i: o.at(t)[0] for o, *_ in near}
                moved = pile.take({q[0].i for q in near})
                for o1, *_ in near:
                    q = pile.land(o1, aim[0] + r.gauss(0, 1.0), aim[1] + r.gauss(0, .5), r, .4)
                    o1.add(t, go(t, t + .15, old[o1.i], q, o1.turn, high=.35, spin=o1.spin))
                    o1.add(t + .15, rest(q, o1.turn))
                for o1, (p, q) in moved.items():
                    o1.add(t + .03, go(t + .03, t + .15, p, q, o1.turn))
                    o1.add(t + .15, rest(q, o1.turn))
            else:
                i = HUG.index(round(t - .10, 2))
                pile = piles[0]
                near = sorted((q for q in pile.lie if c is None), key=lambda q: math.dist((q[1], q[2]), (ground[0], ground[2] - 1.5)) - .5 * pile.y[q[0].i])[:len(share[i])]
                moved = pile.take({q[0].i for q in near})
                for (o1, x1, z1), seat in zip(near, share[i]):
                    p = o1.at(t)[0]
                    q = tuple(v + w for v, w in zip(ground, seat))
                    o1.add(t, go(t, t + .15, p, q, o1.turn, high=.35, spin=o1.spin))
                    o1.add(t + .15, self._held(seat, o1.turn))
                    taken.append(o1)
                for o1, (p, q) in moved.items():
                    o1.add(t + .03, go(t + .03, t + .15, p, q, o1.turn))
                    o1.add(t + .15, rest(q, o1.turn))
        self.taken, self.seats = taken, seats
        # the clod on her head
        c, A = self.clod, self.dig
        c.segs = c.segs[:1]
        t0 = c.segs[0][0]
        self.sit = (.25, 4.25 + c.size / 2 / S + .06, -4.5)
        top = lambda t: A.a.world('head', self.sit, A.pose(t))  # noqa: E731
        start = (top(SIT)[0] + .6, 1.75 * C, -1.0)
        c.add(t0, lambda t: (lambda u: (lerp(start, top(SIT), u ** 1.7)[:1] + (start[1] + (top(SIT)[1] - start[1]) * u * u,) + (start[2] + (top(SIT)[2] - start[2]) * u,), (90 * u, c.turn, 0), 1.0))(min(1, (t - t0) / (SIT - t0))))
        c.segs = c.segs[1:]

        def ride(t):
            p = A.pose(t)
            e = da.euler(da.mul(dg.axes(A.a, 'head', p), da.rot((0, c.turn, 0))))
            hop = .5 * max(0.0, math.sin(math.pi * (t - SIT) / .16)) * (t < SIT + .16)
            q = A.a.world('head', self.sit, p)
            if t < BOUTS[0][0] + LAST + .1:         # it dances a little with her strokes
                hop += .22 * abs(math.sin(math.pi * (t - SIT) / BEAT))
            return (q[0], q[1] + hop, q[2]), e, 1.0
        c.add(SIT, ride)
        p, q = top(OFF), (12.4, c.size / 2, 7.2)
        c.add(OFF, go(OFF, OFF + .34, p, q, c.turn, high=1.6, spin=3))
        c.add(OFF + .34, go(OFF + .34, OFF + .46, q, (13.0, c.size / 2, 7.6), c.turn, high=.35, spin=1))
        c.add(OFF + .46, rest((13.0, c.size / 2, 7.6), c.turn))
        everything = self.crumbs + [self.core]
        self.loose = dg.Prop('crumbs', {f'c{c.i}': ((0, 0, 0), dg.cube((0, 0, 0), c.size)) for c in self.crumbs} | {'c999': ((0, 0, 0), [((-LOAD[0] * .8, -LOAD[1] * .8, -LOAD[2] * .8), tuple(1.6 * v for v in LOAD))])},
                             loose_earth(), 16, per=U / 6)
        self.everything = everything

    def _held(self, seat, yaw):
        def f(t):
            if t < SHUT2:
                return tuple(v + w for v, w in zip(self.ground, seat)), (0, yaw, 0), 1.0
            A, o = self._load(t)
            return tuple(v + w for v, w in zip(o, da.app(A, seat))), da.euler(da.mul(A, da.rot((0, yaw, 0)))), 1.0
        return f

    def _load(self, t):
        a, p = self.car.a, self.car.pose(t)
        R, d = self.hold
        A = dg.axes(a, 'head', p)
        return da.mul(A, R), tuple(v + w for v, w in zip(a.world('head', (0, 0, 0), p), da.app(A, d)))

    def _throw(self, t, n, c, foot, me, pile, r, hits):
        """One crumb: her foot catches it, it shoots back along the floor under her, hits the ground behind her and hops onto the pile."""
        p = c.at(t)[0]
        lane = me[0] + foot * r.uniform(.15, 1.25)
        low = c.size / 2 + .05
        under = (lane, low, me[1] - 1.2)            # below her chest
        out = (lane + r.uniform(-.5, .5), low + .05, me[1] + 7.8)                 # below her back end
        t1, t2 = t + .05, t + .125
        c.add(t, go(t, t1, p, under, c.turn, spin=c.spin, power=.8))
        c.add(t1, go(t1, t2, under, out, c.turn, high=.12, spin=c.spin))
        if hits:                                    # a few go too far, and find the one who is loading
            when = SHOWER + .05 * (c.i % 4)
            A, o = self._load(when)
            top = tuple(v + w for v, w in zip(o, da.app(A, (r.uniform(-1, 1), LOAD[1] + c.size / 2, r.uniform(-.8, .2)))))
            c.add(t2, go(t2, when, out, top, c.turn, high=1.1, spin=2 * c.spin))
            q = pile.land(c, top[0] + r.choice((-3.4, 3.2)), top[2] - r.uniform(1.5, 3.5), r, .4)
            c.add(when, go(when, when + .26, top, q, c.turn, high=1.5, spin=c.spin))
            c.add(when + .26, rest(q, c.turn))
            c.hit = when
            return
        mid = PILE if n == 0 else (PILE[0], PILE[1] - 1.2) if n == 1 else (PILE[0] + .6, PILE[1] - C)
        q = pile.land(c, mid[0] + (me[0] * .35 if n < 2 else 1.0) + r.gauss(0, 1.5), mid[1] + r.gauss(0, 1.3), r, 1.0, me[1] + 9.0)
        t3 = t2 + .19 + r.uniform(0, .05)
        c.add(t2, go(t2, t3, out, q, c.turn, high=r.uniform(.7, 2.2), spin=2 * c.spin))
        c.add(t3, rest(q, c.turn))
        c.land = t3

    # --- one moment ----------------------------------------------------------------------------------------------------
    def pose_at(self, t):
        out = {w.a.label: w.pose(t) for w in self.workers}
        for i, (b, *_) in enumerate(BOUTS):
            out[f'dug{i}'] = {'gone': t >= b + BREAK}
        gone = lambda i: t >= BOUTS[int(i)][0] + BREAK  # noqa: E731
        out['fresh'] = {k: ((0, 0, 0), (0, 0, 0), ONE if gone(k[4]) and not (k[5] != '_' and gone(k[5])) else GONE) for k in self.fresh.pivot}
        marks = {}
        for k, far in self.far.items():
            b = BOUTS[int(k[5])][0]
            grown = K([(b, 0.0), (b + .08, 2.2, .6), (b + .55, 3.0), *[q for s in range(GIVE) for q in ((b + contact(s), 3 + 4.2 * s), (b + contact(s) + .05, 3 + 4.2 * (s + 1), .6))]], t)
            marks[k] = ((0, 0, 0), (0, 0, 0), ONE if far < grown and b <= t < b + BREAK else GONE)
        out['cracks'] = marks
        dirt = {}
        for c in self.crumbs:
            q = c.at(t)
            dirt[f'c{c.i}'] = ((0, 0, 0), (0, 0, 0), GONE) if q is None else (q[1], q[0], (q[2],) * 3)
        if t >= HUG[0] + .2:                        # its core grows as she gathers
            A, o = (da.rot((0, 0, 0)), self.ground) if t < SHUT2 else self._load(t)
            k = K([(HUG[0] + .2, .3), (HUG[-1] + .25, 1.0)], t)
            dirt['c999'] = (da.euler(A), (o[0], o[1] - (0 if t >= SHUT2 else (1 - k) * LOAD[1] * .8), o[2]), (k, k, k))
        else:
            dirt['c999'] = ((0, 0, 0), (0, 0, 0), GONE)
        out['crumbs'] = dirt
        return out


# --- pictures -----------------------------------------------------------------------------------------------------------
CUTS = (8.75, 10.55)                                # the second shot: the one who carries; the third: the digger again


def eye(t):
    """The film's camera, in at the open side: three shots."""
    if t < CUTS[0]:
        z = K([(0, 2.0), (2.6, 3.0), (4.4, 9.0), (6.4, 14.5)], t)
        far, side, up = K([(0, 46), (2.6, 48), (4.4, 55), (6.4, 60)], t), .42, 13
    elif t < CUTS[1]:
        z, far, side, up = K([(8.75, 21), (10.55, 32)], t), 52, .16, 14
    else:
        z, far, side, up = K([(10.55, -10.5), (12.7, -10.0), (13.9, 10.0)], t), K([(12.7, 46), (13.9, 66)], t), K([(12.7, .42), (13.9, .22)], t), 13
    return {'from': [far * math.sqrt(.98 - side * side), up, z + far * side], 'to': [2, 4.0 + (far - 46) * .06, z], 'fov': 26, 'fixed': True}


def close(t):
    """Near her front feet."""
    b = min(BOUTS, key=lambda q: abs(q[0] + 1.2 - t))
    z = b[2] + 2.6
    return {'from': [35, 8.5, z + 15], 'to': [b[1] * SIDE_X * .8, 2.9, z], 'fov': 26, 'fixed': True}


SLOW = (.80, 3.00)                                  # one bite, and the sweep that follows
def near_carrier(t):
    return {'from': [36, 10, 36], 'to': [2, 2.8, 24], 'fov': 26, 'fixed': True}


KEYS = [(.35, 'feels the wall'), (.98, 'bites'), (1.7, 'sweeps'), (2.2, 'the cubes give'), (2.75, 'it shoots under her'), (3.95, 'a clod on her head'), (5.25, 'the second one gathers'), (6.85, 'takes her load'),
        (7.35, 'and gets a shower'), (9.6, 'turns'), (11.9, 'carries it out; another one comes'), (14.8, 'on it goes')]


def picture(out, name, times, cols, view=eye, size=(880, 495), black=False, titles=None, s=None):
    s = s or Scene()
    with Stage(s.actors, cams=[eye(0)], size=size, black=black, ground=U) as st:
        im = Image.new('RGB', (size[0] * cols, size[1] * math.ceil(len(times) / cols)))
        for i, t in enumerate(times):
            p = st.pictures(s.pose_at(t), cams=[st._cam(view(t), (0, 0, 0), 1)])[0]
            ImageDraw.Draw(p).text((8, 6), f'{t:.2f}' + ('  ' + titles[i] if titles else ''), fill=(255, 255, 255) if not black else (0, 0, 0), font=cf.font(18))
            im.paste(p, (size[0] * (i % cols), size[1] * (i // cols)))
    path = Path(out) / f'swipe-{name}.jpg'
    im.save(path, quality=90)
    print(path)


def shoot(out, what, a, b, k=1, view=eye, size=(1280, 720)):
    s = Scene()
    with Stage(s.actors, cams=[eye(0)], size=size, ground=U) as st:
        def at(t):
            st.cams = [st._cam(view(a + t / k), (0, 0, 0), 1)]
            return s.pose_at(a + t / k)
        print(st.film(at, (b - a) * k, Path(out) / f'swipe-{what}.mp4', slow=None, title='The swipe dig   ' + ('real speed' if k == 1 else f'{k} times slower')))


def boxes(a, pose, data):
    """Every cube of an ant as (bone, corner, its three edges)."""
    out = []
    for b, m in zip(data, a.matrices(pose)):
        for q in b['cubes']:
            c = [tuple(m[i] * v[0] + m[3 + i] * v[1] + m[6 + i] * v[2] + m[9 + i] for i in range(3)) for v in (q['c'][0], q['c'][4], q['c'][2], q['c'][1])]
            out.append((b['name'], c[0], [da.sub(v, c[0]) for v in c[1:]]))
    return out


def depth(p, box):
    """How deep a point is in a box (0: not in it)."""
    d, best = da.sub(p, box[1]), 9.0
    for e in box[2]:
        n = math.sqrt(sum(v * v for v in e))
        u = sum(v * w for v, w in zip(d, e)) / n
        if u <= 0 or u >= n:
            return 0.0
        best = min(best, u, n - u)
    return best


def check(t0=0.0, t1=END, fps=60):
    s = Scene()
    data = {w.a.label: w.a.data()['bones'] for w in s.workers}
    solid = set(s.soil.cells)
    most = {}

    def note(what, value, where, t):
        if value > most.get(what, (0,))[0]:
            most[what] = (round(value, 3), where, round(t, 2))
    last, few, prev = {}, {}, {}
    for f in range(round(t0 * fps), round(t1 * fps) + 1):
        t = f / fps
        out = s.pose_at(t)
        cells = solid | {q for i, d in enumerate(s.dug) if not out[f'dug{i}']['gone'] for q in d.cells}
        inside = lambda p, cells=cells: (math.floor(p[0] / C), math.floor(p[1] / C) + 1, math.floor(p[2] / C)) in cells  # noqa: E731
        sink = lambda p: min(min(v % C, C - v % C) for v in p)  # noqa: E731
        B = {}
        for w in s.workers:
            a, n = w.a, w.a.label
            B[n] = boxes(a, out[n], data[n])
            down = 0
            for k in da.LEGS:
                on = (w.strides(t) + dw.TRIPOD[k]) % 1 <= dw.DOWN and not w.lifted.get(k)
                q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], out[n])
                down += on
                if on and last.get((n, k), (0,))[0]:
                    note(f'{n}: a foot that is down slides', math.dist(q, last[n, k][1]), k, t)
                last[n, k] = (on, q)
            few[n] = min(few.get(n, (9,)), (down, round(t, 2)))
            for k, v in w.missed.items():
                note(f'{n}: a foot falls short (her units)', abs(v), k, t)
            for bone, o, e in B[n]:
                for i in range(8):
                    p = tuple(o[j] + sum(e[g][j] for g in range(3) if i >> g & 1) for j in range(3))
                    if inside(p):
                        note(f'{n}: in the soil, ' + bone.split('_')[0], sink(p), bone, t)
            for b, p in out[n].items():
                if b in prev.get(n, {}):
                    note(f'{n}: fastest turn, degrees a frame, ' + b.split('_')[0], max(min(abs(x - y) % 360, 360 - abs(x - y) % 360) for x, y in zip(p[0], prev[n][b][0])), b, t)
            prev[n] = out[n]
            head = [q for q in B[n] if q[0] == 'head']      # a leg through her own head: points along the middle of each piece of it
            for bone, o, e in B[n]:
                if bone.startswith(('leg_l1', 'leg_r1')):
                    m = max(range(3), key=lambda i: sum(v * v for v in e[i]))
                    for u in range(9):
                        p = tuple(o[j] + sum(e[i][j] * (u / 8 if i == m else .5) for i in range(3)) for j in range(3))
                        for box in head:
                            note(f'{n}: a front leg in her own head', depth(p, box), bone, t)
        for x, y in (('digger', 'carrier'), ('carrier', 'digger'), ('carrier', 'second'), ('second', 'carrier')):
            ax, ay = s.workers[('digger', 'carrier', 'second').index(x)].a.at, s.workers[('digger', 'carrier', 'second').index(y)].a.at
            if math.dist(ax, ay) < 15:
                for bone, o, e in B[x]:
                    m = tuple(o[j] + sum(v[j] for v in e) / 2 for j in range(3))
                    for box in B[y]:
                        note(f'{x} in {y}', depth(m, box), (bone, box[0]), t)
        lying = [(q[0], c.size / 2) for c in s.crumbs if c.i < 300 for q in [c.at(t)] if q and c is not s.clod and c not in s.taken]
        for n in B:                                 # and nobody's back end is in a heap
            for bone, o, e in B[n]:
                if bone.startswith('gaster'):
                    for i in range(8):
                        p = tuple(o[j] + sum(e[g][j] for g in range(3) if i >> g & 1) for j in range(3))
                        for q, h in lying:
                            d = h - max(abs(v - w) for v, w in zip(p, q))
                            if d > 0:
                                note(f'{n}: back end in a crumb', d, bone, t)
        body = {n: [q for q in v if q[0].split('_')[0] in ('head', 'thorax', 'petiole', 'gaster', 'forebody') or q[0].startswith(('leg_l2', 'leg_r2', 'leg_l3', 'leg_r3'))] for n, v in B.items()}
        for c in s.crumbs:
            q = c.at(t)
            if q is None:
                continue
            p, big = q[0], c.size * q[2]
            if p[1] - big / 2 < -.12:
                note('a crumb in the floor', big / 2 - p[1], c.i, t)
            if inside(p):
                note('a crumb in the soil', sink(p), c.i, t)
            held = c in s.taken and t > HUG[0]
            for w in s.workers:
                n = w.a.label
                if math.dist((p[0], p[2]), w.a.at) < 9 and not (held and n == 'carrier') and not (c is s.clod and n == 'digger' and t < OFF + .05):
                    for box in body[n]:
                        note(f'a crumb in {n}, ' + box[0].split('_')[0], depth(p, box), (c.i, box[0]), t)
        if SHUT2 < t < 14:
            low = min(s._held(c_, 0)(t)[0][1] for c_ in s.seats)
            note('the load near the floor: 2 less its lowest place', 2 - low, '', t)
    for n, (b, side, wz) in enumerate(BOUTS):       # does she touch what breaks
        if t0 <= b + BREAK < t1:
            for k in range(GIVE + 1):
                t = b + contact(k)
                p = s.dig.pose(t)
                leg = 'l1' if k % 2 == 0 else 'r1'
                q = s.dig.a.world(f'leg_{da.SIDE[leg[0]]}1_foot', s.dig.a.tip[leg], p)
                print(f'bout {n + 1}, stroke {k + 1} at {t:.2f}: {leg} at {q[2] - wz:.2f} from the wall, {q[1]:.2f} high, x {q[0]:.1f} (the cubes: {COLUMN[n][0] * C:.1f} to {COLUMN[n][0] * C + C:.1f})' + ('  THEY BREAK' if k == GIVE else ''))
            land = sorted(c.land for c in s.crumbs if c.i // 100 == n and hasattr(c, 'land'))
            print(f'   bite {b:.2f}, break {b + BREAK:.2f}, crumbs land behind her {land[0]:.2f} to {land[-1]:.2f}')
    print('fewest feet down', few)
    for k, v in sorted(most.items()):
        print(' ', k, *v)


def scene():
    s = Scene()
    return s.actors, s.pose_at, END


if __name__ == '__main__':
    out = sys.argv[1]
    for what in sys.argv[2:] or ['keys']:
        name, _, arg = what.partition('=')
        if name in ('keys', 'black'):
            picture(out, name, [t for t, _ in KEYS], 3, black=name == 'black', titles=[w for _, w in KEYS] if name == 'keys' else None)
        elif name in ('at', 'close', 'load'):
            ts = [float(x) for x in arg.split(',')]
            picture(out, name, ts, min(3, len(ts)), view={'close': close, 'load': near_carrier}.get(name, eye))
        elif name == 'check':                       # check=0-4: only these seconds
            check(*(float(x) for x in arg.split('-') if x))
        elif name == 'film':
            a, b = (float(x) for x in arg.split('-')) if arg else (0.0, END)
            shoot(out, f'film{arg}', a, b)
        elif name == 'slow':
            a, b = (float(x) for x in arg.split('-')) if arg else SLOW
            shoot(out, f'slow{arg}', a, b, 5, close)
        elif name == 'join':                        # every piece named, in order, as one film: join=film0-5,film5-10,slow0.8-3.15
            lst = Path(out) / 'join.txt'
            FILM.parent.mkdir(parents=True, exist_ok=True)
            lst.write_text(''.join(f"file 'swipe-{x}.mp4'\n" for x in arg.split(',')))
            subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(lst), '-c:v', 'libx264', '-crf', '23', '-preset', 'medium', '-pix_fmt', 'yuv420p',
                            '-movflags', '+faststart', str(FILM)], check=True)
            print(FILM, FILM.stat().st_size // 1024, 'KB')
