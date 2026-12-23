"""A little moment of the march: the newborn. A pale new ant, a day old, wobbles along in the stream, meets the first blade of grass of her life and forgets
everything else, until a grown-up one lays her head against her and pushes her on. The form: tools/march_moments.py.

Feet: every step is planned beforehand (when it lifts, when and where it lands), so a planted foot is a spot of the ground, whatever the body does or is made to do.
"""
import bisect
import io
import math
import random

from PIL import Image

import driver_ants as da
import driver_ants_greeting as gr
import driver_ants_walk as dw
import driver_ants_walks as ws

REASON = "a day-old ant's feeler meets something she has never met (a blade of grass), and she stops the way for it; the one behind her feels her standing there"
TRUE = ('Seen on driver ants: pale new adults walk along when the colony moves; the column is so dense that the ones behind must get past; all are blind and learn by feeler. '
        'Borrowed from other ants: new adults are soft, slow and unsteady, and nestmates touch, push or carry the ones that stand still in a move. '
        'Invented: the blade of grass that nods back, the wait, the three little shoves with the head, the feeler kept on her back.')
PLACE = 'stream'
IN = {'newborn': .28, 'passer': .28, 'big': .31}
OUT = {'newborn': .28, 'passer': .28, 'big': .28}          # the big one walks at the newborn's speed, right behind her
SECONDS, EARLY = 7.0, .3                                    # the scores below begin EARLY before their 0
marks = {'touch': 1.43, 'past her': 2.0, 'feels again': 2.42, 'taps': 3.2, 'push': 4.15, 'push 2': 4.65, 'push 3': 5.15, 'trots': 6.6}

smooth, track = dw.smooth, gr.track
da.SIZE.setdefault('callow_small', da.SIZE['small'])       # as big as the grown one
N, T0, T1 = 200, -2.0, 11.0
STAND = .04                                                # of a stride, past a half one: all six feet are down there
FAST = {k: {**ws.EXTRA, **ws.WALKS[k], **ws.HURRY[k]} for k in ('small', 'medium')}
# how a newborn walks: long slow steps lifted much too high, body high on its legs, swaying
TODDLE = {**FAST['small'], 'travel': 5.6, 'lift': 4.1, 'up': .35, 'sway': 6.0, 'bob': .34, 'heavy': 1.7, 'head': 2, 'chest': 1, 'wide': .1}
HER = FAST['small']['travel'] * da.SIZE['small'] / FAST['small']['period']                   # stage units a second
BIG = FAST['medium']['travel'] * da.SIZE['medium'] / FAST['medium']['period']


def blend(a, b, k):
    if isinstance(a, (tuple, list)):
        return tuple(blend(p, q, k) for p, q in zip(a, b))
    return a + (b - a) * k


def total(f, a=T0, b=T1):
    """The line of f's sum from a on, N values a second."""
    out = [0.0]
    for i in range(round((b - a) * N)):
        out.append(out[-1] + f(a + (i + .5) / N) / N)
    return out


def read(line, t):
    f = min(max((t - T0) * N, 0), len(line) - 1.001)
    i = int(f)
    return line[i] + (line[i + 1] - line[i]) * (f - i)


class Way:
    """Her place and heading: x, z lines and a heading; at(t) = (x, z, heading)."""

    def __init__(self, speed, heading, start, when=0.0):
        self.heading = heading
        x = total(lambda t: -math.sin(math.radians(heading(t))) * speed(t))
        z = total(lambda t: -math.cos(math.radians(heading(t))) * speed(t))
        ox, oz = read(x, when) - start[0], read(z, when) - start[1]
        self.x, self.z = [v - ox for v in x], [v - oz for v in z]

    def __call__(self, t):
        return read(self.x, t), read(self.z, t), self.heading(t)


class One(gr.Meeter):
    """beats: her strides, a line; gait(t): how she walks just then; lean: her body's own acting on top; late: {leg: seconds}, by clumsy(t); more: steps
    of her own [(leg, from, to, (left, ahead) from where it belongs, how high, held up?)]."""

    def __init__(self, ant, way, beats, gait, lean=None, feel=None, clumsy=lambda t: 0.0, late=None, more=()):
        self.foot = 0.0
        dw.Walk.__init__(self, ant, way, None, **FAST['small'])
        self.pace, self.t0, self.n, self.done = (lambda t: 1.0), T0, N, beats
        self.gait, self.clumsy = gait, clumsy
        self.lean = {k: [track(x) for x in v] if isinstance(v, tuple) else track(v) for k, v in (lean or {}).items()}
        self.feel, self.end = feel or {'l': [], 'r': []}, {}
        for s in 'lr':
            bone = f'antenna_{da.SIDE[s]}_2'
            c = min(next(b for b in ant.data()['bones'] if b['name'] == bone)['cubes'], key=lambda q: sum(p[2] for p in q['c']))['c']
            self.end[s] = (bone, tuple(sum(c[k][i] for k in (0, 2, 4, 6)) / 4 for i in range(3)))
        w = round(.09 * N)
        busy = [1.0 if b > a + 1e-9 else 0.0 for a, b in zip(beats, beats[1:])]
        run = [0.0]
        for v in busy:
            run.append(run[-1] + v)
        self.busy = [smooth((run[min(len(busy), i + w)] - run[max(0, i - w)]) / (min(len(busy), i + w) - max(0, i - w))) for i in range(len(busy))]
        self.steps = {k: self._steps(k, off, (late or {}).get(k, 0.0), [m for m in more if m[0] == k]) for k, off in dw.TRIPOD.items()}

    def _steps(self, k, off, late, more):
        a, side, rnd = self.a, 1 if k[0] == 'l' else -1, random.Random(k + 'newborn')
        home = (a.tip[k][0], -a.tip[k][2])

        def place(t, by=(0.0, 0.0)):
            g = self.gait(t)
            return self.out(self.path(t), (home[0] + side * g['wide'] + by[0], home[1] + g['spread'] + by[1]))
        out, n = [], math.floor(self.done[0] + off) + 1
        out.append((T0 - 1, T0 - .9, place(T0), 0.0, False))
        rest = [T0 + i / N for i in range(1, len(self.done) - 30) if self.done[i] > self.done[i - 1] + 1e-9 and self.done[i + 30] - self.done[i] < 1e-9]      # where the beat stops
        while n + 1 + dw.DOWN / 2 - off < self.done[-1]:
            t0, t1, mid = (self.when(n + u - off) for u in (dw.DOWN, 1, 1 + dw.DOWN / 2))
            mid = next((r for r in rest if t1 - .02 <= r < mid), mid)      # she stands before she is over it: it belongs under her as she stands
            c = self.clumsy(t0)
            wait = c * late * rnd.uniform(.7, 1.2)
            by = (c * side * rnd.uniform(-.4, .3), c * rnd.uniform(-.4, .4))
            g = self.gait((t0 + t1) / 2)
            far = math.dist(out[-1][2], place(mid, by)) / a.size
            c1 = 1 + .2 * c * (k[1] == '1')                      # the front ones highest of all
            h = c1 * g['lift'] * (1 + c * rnd.uniform(-.25, .3)) * (.45 + .55 * smooth(far / (.45 * g['travel'])))
            out.append((t0 + wait, t1 + wait * .85, place(mid, by), h, False))
            n += 1
        for _, t0, t1, by, h, held in more:
            i = bisect.bisect([q[0] for q in out], t0)
            out.insert(i, (t0, t1, place(t1, by), h, held))
        return out

    def feet(self, t, now):
        out, self.up = {}, {}
        for k, steps in self.steps.items():
            i = bisect.bisect_right([q[0] for q in steps], t) - 1
            t0, t1, there, h, held = steps[i]
            q, y = there, 0.0
            if t < t1:
                here, v = steps[i - 1][2], (t - t0) / (t1 - t0)
                m = smooth(v) if not held else smooth((v - .55) / .45)
                q = tuple(p + (r - p) * m for p, r in zip(here, there))
                y = h * (math.sin(math.pi * v) ** 1.3 if not held else smooth((t - t0) / .11) * smooth((t1 - t) / .22))
            self.up[k] = y > 0
            x, f = self.back(now, q)
            out[k] = (x - self.a.tip[k][0], y, f + self.a.tip[k][2])
        return out

    def pose(self, t):
        a, g = self.a, self.gait(t)
        now = self.path(t)
        a.at, a.yaw = (now[0], now[1]), now[2]
        P = .3
        amp, beats = read(self.busy, t), self.strides(t)
        beat = lambda k, late=0.0: amp * math.sin(2 * math.pi * (k * (beats - late) - .5 * dw.DOWN))  # noqa: E731
        ahead = lambda s: self.path(t + s * P)[2]  # noqa: E731
        look = -.62 * (ahead(.75) - now[2])
        trail = [now[2] - ahead(-.35), ahead(-.35) - ahead(-.8)]
        h, breath = g['heavy'], (1 - amp) * math.sin(2 * math.pi * t / 1.5)
        kw = dict(up=g['up'] + .05 * breath + g['bob'] * beat(2), slide=(.09 * g['sway'] * beat(1, .06) if g['sway'] > 2 else 0.0, 0.0), roll=.9 * g['sway'] * beat(1), yaw=1.1 * beat(1, .1), pitch=0.0,
                  chest=(g['chest'], .3 * look, 0), head=(g['head'] + 1.1 * h * beat(2, .12), .7 * look - 1.6 * h * beat(1, .16), 0),
                  waist=(0, .75 * trail[0] - 1.6 * beat(1, .15), 0), belly=(1.2 * beat(2, .2) + 1.6 * breath, .8 * trail[1] - 2.4 * h ** .5 * beat(1, .27), 0), jaws=0.0)
        for k, v in self.lean.items():
            x = tuple(f(t) for f in v) if isinstance(v, list) else v(t)
            kw[k] = tuple(p + q for p, q in zip(kw[k], x)) if isinstance(x, tuple) else kw[k] + x
        p = a.pose(**kw, feet=self.feet(t, now))
        self.missed, self.taps = dict(a.missed), {}
        lead = .5 * (ahead(1.1) - now[2])
        for i, s in enumerate('lr'):
            side = 1 if s == 'l' else -1
            q, v = self.stepped(t, .30 + .5 * i, dw.TAP, lambda at, side=side: self.out(self.path(at), (side * self.gait(at)['touch'][0], self.gait(at)['touch'][1])))
            x, f = self.back(now, q)
            rise = math.sin(math.pi * v)
            dw.Walk._reach(self, p, s, (x + side * .8 * rise, .2 + 1.6 * rise, -f - .6 * rise), lead)
        return p


# --- the blade of grass -------------------------------------------------------------------------------------------------------------
class Blade(da.Body):
    """One young blade: five pieces, each on the one below. Not a file of its own: the film of the march takes bones and png from here."""
    LONG, WIDE = (1.7, 1.6, 1.5, 1.3, 1.1), (.72, .68, .6, .46, .3)

    def __init__(self, at, yaw=0.0):
        self.name = self.label = 'grass_blade'
        self.size, self.at, self.yaw, self.lift, self.hidden = 1.0, at, yaw, 0.0, set()
        im, rnd = Image.new('RGBA', (8, 16)), random.Random(4)
        for y in range(16):
            for x in range(8):
                k = .72 + .33 * (1 - y / 15) + (.10 if x % 4 == 1 else 0) + rnd.uniform(-.05, .05)
                im.putpixel((x, y), tuple(min(255, round(v * k)) for v in (112, 150, 58)) + (255,))
        b = io.BytesIO()
        im.save(b, 'PNG')
        self.png, self.tw, self.th = b.getvalue(), 8, 16
        self.bones, y = [], 0.0
        for i, (l, w) in enumerate(zip(self.LONG, self.WIDE)):
            face = {'uv': [0, 13 - 3 * i], 'uv_size': [4, 3]}
            self.bones.append({'name': f'blade_{i}', 'pivot': [0, y, 0], **({'parent': f'blade_{i - 1}'} if i else {}),
                               'cubes': [{'origin': [-.11, y - (.12 if i else 0), -w / 2], 'size': [.22, l + (.12 if i else 0), w], 'uv': {f: face for f in ('north', 'south', 'east', 'west', 'up', 'down')}}]})
            y += l
        self.model = da.lab.Model('grass_blade', bones=self.bones)
        self.pivot = {b['name']: list(b['pivot']) for b in self.bones}
        self.high = [sum(self.LONG[:i]) for i in range(len(self.LONG))]

    REST = (3, 5, 8, 13, 18)                               # it leans a little towards the way, more at its tip

    def pose(self, push=0.0, along=0.0):
        """push: degrees it is bent away from the way (- towards it); along: forwards, as they march."""
        return {f'blade_{i}': ((k * along, 0, -(r - k * push)), (0, 0, 0), (1, 1, 1)) for i, (r, k) in enumerate(zip(self.REST, (.5, .7, .8, .8, .8)))}

    def spot(self, y, pose, off=0.0):
        """A place on the side that looks at the way, y up the blade; off: so far before it."""
        i = max(j for j, h in enumerate(self.high) if h <= y)
        return self.world(f'blade_{i}', (-.16 - off, y, 0), pose)


def nods(t, events):
    """After each touch it swings by itself: (when, how far, swings a second, how soon still)."""
    return sum(a * math.exp(-(t - t0) * d) * math.sin(2 * math.pi * f * (t - t0)) for t0, a, f, d in events if t > t0)


# --- the scene ----------------------------------------------------------------------------------------------------------------------
STOP, P1, P2, P3 = 1.14, 3.85, 4.35, 4.85
KEEP = 9.4                                                 # behind her as they trot: middle to middle


def newborn():
    a = da.Ant('callow_small', label='newborn', size=da.SIZE['small'])
    raw = track([(-.3, 1), (-.25, 1), (.05, 0), (4.9, 0), (5.35, .12), (5.9, .5), (6.4, 1)])            # 0: a newborn's steps, 1: everybody's
    v = track([(-.3, HER), (-.24, HER), (.02, 6.8), (.30, 5.6), (.62, 8.0), (.80, 3.0), (.96, 7.0), (STOP - .06, 5.5), (STOP + .10, 0), (P1, 0), (P1 + .09, 6.5), (P1 + .20, 0), (P1 + .27, -1.3), (P1 + .40, 0),
               (P2, 0), (P2 + .09, 10.5), (P2 + .24, 0), (P2 + .34, -.8), (P2 + .44, 0), (P3, 0), (P3 + .10, 13), (P3 + .34, 6.0), (P3 + .52, 8.5), (P3 + .70, 6.0), (P3 + .95, 10.5), (P3 + 1.1, 9.5), (6.4, HER)])
    head = track([(-.1, 0), (.2, -4), (.62, 5), (.82, 4), (1.15, -15), (P1, -15), (P1 + .25, -12), (P2 + .25, -4), (P3 + .2, 7), (P3 + .75, -3), (P3 + 1.15, 2), (6.4, 0)])
    way = Way(v, head, (0, 0), -EARLY)
    gait = lambda t: {k: blend(TODDLE[k], FAST['small'][k], raw(t)) for k in TODDLE}  # noqa: E731
    # her strides: three parts, each ends with all six feet down
    rate = lambda t: max(0.0, v(t)) / gait(t)['travel'] / a.size  # noqa: E731
    one = total(lambda t: rate(t) if t < STOP + .1 else 0.0)
    one = [q - one[-1] + STAND for q in one]
    three = total(lambda t: rate(t) if t > P3 + .03 else 0.0)
    two = [dw.smooth((T0 + i / N - P2 - .07) / .40) for i in range(len(one))]
    beats = [p + q + r for p, q, r in zip(one, two, three)]
    lean = dict(
        slide=([(.70, 0), (.82, -.9), (1.0, .2), (1.15, 0), (1.95, 0), (2.35, .5), (P1, .5), (P2 + .3, 0)],
               [(1.10, 0), (1.22, -1.5), (1.75, -1.3), (2.12, 1.1), (2.50, 1.2), (2.60, .1), (2.78, .1), (3.05, 1.3), (P1, 1.3), (P1 + .12, .5), (P1 + .45, .9), (P2 + .2, .2), (P2 + .5, .6), (P3 + .2, 0)]),
        up=[(1.08, 0), (1.22, .5), (1.75, .4), (2.12, -.75), (2.50, -.75), (2.62, -.2), (3.05, -.6), (P1, -.6), (P1 + .15, .1), (P3, 0)],
        pitch=[(1.08, 0), (1.20, 7), (1.75, 6), (2.12, -3), (2.5, -3), (2.60, 3), (2.78, 3), (3.05, -2), (P1, -2), (P1 + .1, -6), (P1 + .4, -1), (P2 + .1, -7), (P2 + .4, -1), (P3 + .1, -6), (P3 + .4, 0)],
        roll=[(.68, 0), (.81, 9), (.98, -4), (1.15, 0), (2.0, 0), (2.4, -3), (P1, -3), (P2, 0), (P3 + .25, 0), (P3 + .42, -6), (P3 + .62, 3), (P3 + .85, 0)],
        chest=([(1.08, 0), (1.20, 7), (1.75, 6), (2.12, -5), (2.5, -4), (2.6, 4), (2.78, 4), (3.05, -3), (P1, -3), (P2, 0)], [(1.0, 0), (1.25, 4), (1.8, 6), (2.15, 14), (P1, 14), (P1 + .3, 18), (P2 + .2, 12), (P3 + .2, 0)], [(0, 0)]),
        head=([(1.08, 0), (1.18, 12), (1.75, 9), (2.12, -6), (2.45, -3), (2.58, 9), (2.78, 7), (3.05, -4), (3.35, 5), (3.6, -3), (P1, -2), (P2, 2), (P3, 6), (P3 + .5, 0)],
              [(.98, 0), (1.12, 8), (1.24, -2), (1.7, 4), (2.12, 14), (2.5, 14), (2.62, 6), (3.05, 14), (P1, 14), (P1 + .15, 24), (P2 + .1, 26), (P2 + .45, 16), (P3 + .15, 0)],
              [(1.25, 0), (1.62, 13), (1.85, 13), (2.12, -5), (2.56, -5), (2.72, -15), (2.9, -15), (3.15, 6), (3.5, -8), (P1, -6), (P2 + .3, 5), (P3 + .2, 0)]),
        waist=([(1.1, 0), (1.25, -5), (1.9, -3), (2.2, -8), (2.6, -2), (3.05, -7), (P1, -6), (P1 + .08, 6), (P1 + .3, -3), (P2 + .08, 7), (P2 + .35, -2), (P3 + .08, 7), (P3 + .4, 0)],
               [(1.60, 0), (1.72, 7), (1.95, -2), (2.1, 0)], [(0, 0)]),
        belly=([(1.1, 0), (1.27, 9), (1.8, 5), (2.2, -9), (2.55, -8), (2.7, 5), (3.05, -7), (P1 - .05, -7), (P1 + .1, 8), (P1 + .35, -4), (P2 + .1, 9), (P2 + .4, -2), (P3 + .1, 9), (P3 + .45, 0)],
               [(1.60, 0), (1.74, 9), (1.98, -3), (2.15, 0), (2.88, 0), (2.94, 4), (3.05, 0), (3.12, 4), (3.24, 0)], [(0, 0)]))
    up, wide, back = ('pose', (20, 6), (2, 4)), ('pose', (12, 26), (-6, 6)), ('pose', (40, 14), (26, 4))
    feel = {'l': [(.95, .95, 'walk'), (1.13, 1.17, ('blade', 2.4)), (1.31, 1.72, back), (2.12, 2.20, ('blade', 1.8)), (2.31, 2.31, ('blade', 2.1, .7)), (2.42, 2.52, ('blade', 2.3)), (2.69, 2.80, back),
                  (3.04, 3.12, ('blade', 2.4)), (3.42, 3.46, ('blade', 2.8)), (3.66, P1 + .16, ('blade', 2.2)), (P1 + .32, P2 + .03, ('blade', 2.5)), (P2 + .30, P3, up), (P3 + .55, 20, 'walk')],
            'r': [(1.0, 1.0, 'walk'), (1.24, 1.80, back), (2.10, 2.52, wide), (2.62, 2.85, back), (3.20, 3.26, ('blade', 2.7)), (3.36, 3.38, ('blade', 2.6, .6)), (3.50, 3.56, ('blade', 1.9)), (3.74, P1 + .05, ('blade', 2.4)),
                  (P1 + .25, P3, wide), (P3 + .5, 20, 'walk')]}
    more = [('l1', 1.20, 1.98, (0, .5), 2.6, True), ('r1', 2.62, 2.98, (0, .2), 1.7, True), ('r3', 1.98, 2.12, (0, .9), 1.2, False), ('l2', 2.06, 2.20, (0, .8), 1.2, False),
            ('l3', P1 + .06, P1 + .20, (.1, 1.0), 1.9, False), ('r3', P1 + .19, P1 + .33, (0, .9), 1.9, False)]
    return One(a, way, beats, gait, lean, feel, lambda t: 1 - raw(t), {'r2': .085, 'l3': .02, 'l1': .02}, more)


def passer(her):
    """A grown small one in a hurry: comes on her, swerves, a touch in passing, gone."""
    a = da.Ant('small', label='passer')
    v = track([(0, HER), (1.15, HER), (1.42, .62 * HER), (1.75, HER), (3, HER)])
    head = track([(1.0, 0), (1.32, 33), (1.52, 26), (1.72, 0), (1.95, -13), (2.25, 0)])
    g = FAST['small']
    at = her.path(1.3)
    way = Way(v, head, (at[0] - .48, at[1] + 7.42), 1.3)
    beats = total(lambda t: v(t) / g['travel'] / a.size)
    lean = dict(head=([(1.1, 0), (1.32, 7), (1.6, 0)], [(1.0, 0), (1.25, -8), (1.5, 12), (1.75, 14), (2.0, 0)], [(1.3, 0), (1.55, 7), (1.9, 0)]), roll=[(1.1, 0), (1.35, 4), (1.6, 0)])
    feel = {'l': [(1.18, 1.18, 'walk'), (1.34, 1.38, ('on', 'newborn', 'gaster_back', (.2, 3.2, -7.7))), (1.58, 1.66, ('on', 'newborn', 'gaster_front', (-.9, 3.0, -3.6))), (1.90, 1.94, ('pose', (16, 22), (0, 8))), (2.20, 20, 'walk')], 'r': []}
    return One(a, way, beats, lambda t: g, lean, feel)


def big(her):
    a = da.Ant('medium', label='big')
    g = FAST['medium']
    come = 2.62                                            # when she stands behind her
    head = track([(1.5, 0), (2.1, -9), (P1, -9), (P2 + .3, -6), (P3 + .3, 3), (P3 + .9, 0), (6.5, 0)])
    near = track([(come, 9.3), (2.9, 9.3), (3.62, 9.3), (P1 - .06, 7.35), (P3 + .22, 7.35), (P3 + .75, KEEP), (8, KEEP)])
    keep = Way(lambda t: 0.0, head, (0, 0))
    x, z = [], []
    v = track([(0, BIG), (1.75, BIG), (2.2, .62 * BIG), (come, 0)])
    dist = total(lambda t: v(t) if t < come else 0.0)
    for i in range(round((T1 - T0) * N) + 1):              # she is behind her, from the tail of her on
        t = T0 + i / N
        s, r = her.path(max(t, come)), math.radians(head(max(t, come)))
        tail = her.out(s, (0, -7.7))
        far = near(max(t, come)) - 7.7 * her.a.size
        x.append(tail[0] + far * math.sin(r))
        z.append(tail[1] + far * math.cos(r))
    i0 = round((come - T0) * N)
    for i in range(i0 - 1, -1, -1):
        r = math.radians(head(T0 + (i + .5) / N))
        d = dist[i + 1] - dist[i]
        x[i], z[i] = x[i + 1] + math.sin(r) * d, z[i + 1] + math.cos(r) * d
    keep.x, keep.z = x, z
    rate = lambda t: (math.hypot(read(x, t + .02) - read(x, t - .02), read(z, t + .02) - read(z, t - .02)) / .04) / g['travel'] / a.size  # noqa: E731
    one = total(lambda t: rate(t) if t < come else 0.0)
    one = [q - one[-1] + STAND for q in one]
    ramp = lambda t0, t1, i: smooth((T0 + i / N - t0) / (t1 - t0))  # noqa: E731
    three = total(lambda t: rate(t) if t > P3 + .02 else 0.0)
    beats = [p + ramp(3.44, 3.80, i) + ramp(P2 + .05, P2 + .38, i) + q for i, (p, q) in enumerate(zip(one, three))]
    lean = dict(
        slide=([(0, 0)], [(2.3, 0), (come, .7), (2.8, .2), (3.6, .1), (P1 - .12, -.5), (P1, 0), (P1 + .12, .6), (P1 + .4, -.4), (P2, -.2), (P2 + .12, .7), (P2 + .42, -.3), (P3, 0), (P3 + .15, .7), (P3 + .6, 0)]),
        up=[(2.3, 0), (come, .3), (3.5, .3), (P1 - .05, .68), (P3 + .25, .68), (P3 + .7, 0)],
        pitch=[(2.4, 0), (come, -3), (2.8, 2), (3.55, 3), (P1 - .05, -3), (P1 + .1, -5), (P1 + .38, -2), (P2 + .1, -6), (P2 + .4, -2), (P3 + .14, -7), (P3 + .6, 0)],
        chest=([(2.4, 0), (2.75, 4), (3.55, 5), (P1 - .06, 3), (P3 + .2, 3), (P3 + .6, 3)], [(0, 0)], [(0, 0)]),
        head=([(2.4, 0), (2.75, 6), (3.5, 8), (P1 - .06, -20), (P1 + .1, -15), (P1 + .38, -21), (P2 + .1, -14), (P2 + .4, -21), (P3 + .15, -13), (P3 + .35, -11), (P3 + .75, 9), (8, 9)],
              [(2.75, 0), (2.95, 5), (3.1, 0)], [(3.05, 0), (3.28, 11), (3.56, 11), (P1 - .06, 0), (P1 + .12, 4), (P1 + .38, -3), (P2 + .12, -5), (P2 + .4, 3), (P3 + .3, 0)]),
        waist=([(2.4, 0), (2.7, -4), (3.5, -2), (P1 - .02, 3), (P1 + .12, -5), (P1 + .4, 3), (P2 + .14, -6), (P2 + .42, 3), (P3 + .16, -6), (P3 + .6, 0)], [(0, 0)], [(0, 0)]),
        belly=([(2.45, 0), (2.75, 6), (3.2, 2), (P1 - .02, 5), (P1 + .16, -6), (P1 + .42, 4), (P2 + .16, -7), (P2 + .44, 4), (P3 + .2, -7), (P3 + .65, 0)], [(0, 0)], [(0, 0)]))
    on = lambda l, up, back, bone='gaster_back': ('on', 'newborn', bone, (l, up, -back))  # noqa: E731
    ear, side = ('pose', (24, 10), (6, 4)), ('pose', (4, 48), (-4, 26))
    feel = {'l': [(2.40, 2.40, 'walk'), (2.62, 2.68, on(.7, 3.2, 7.7)), (2.80, 2.80, ear), (2.90, 2.96, on(.7, 3.5, 7.0)), (3.14, 3.56, ear), (P1 - .08, P3 + .25, side), (P3 + .68, 20, on(.2, 3.5, 7.3))],
            'r': [(2.45, 2.45, 'walk'), (2.68, 2.98, ear), (3.08, 3.14, on(-.7, 3.5, 7.0)), (3.30, 3.56, ('pose', (14, 16), (0, 8))), (P1 - .08, P3 + .25, side), (P3 + .7, 20, 'walk')]}
    more = [('r3', P1 + .05, P1 + .18, (0, .7), 1.1, False), ('l3', P1 + .19, P1 + .32, (0, .6), 1.1, False), ('r3', P2 + .39, P2 + .49, (0, .5), 1.1, False), ('l1', P2 + .355, P2 + .46, (0, -.9), .9, False)]
    return One(a, keep, beats, lambda t: g, lean, feel, more=more)


def scene():
    n = newborn()
    w = {'newborn': n, 'passer': passer(n), 'big': big(n)}
    st = n.path(1.6)
    blade = Blade((st[0] + 2.3, st[1] - 3.75), 25)

    def grass(t):
        held = track([(1.10, 0), (1.15, 9), (1.18, 5), (2.12, 0), (2.18, 4), (2.26, 0), (2.42, 0), (2.48, 6), (2.53, 0), (3.04, 0), (3.12, 4), (3.42, 7), (3.7, 3), (P1, 3), (P2, 4), (P2 + .15, 0), (5.35, 0), (5.60, 9), (6.10, 16), (6.33, 17), (6.44, 0)])(t)      # the big one's legs press it aside as she goes by
        ev = [(1.17, -13, 3.1, 2.6), (2.22, 5, 3.3, 4), (2.50, -11, 3.1, 3.4), (P2 + .12, -12, 2.9, 2.2), (6.39, -15, 2.7, 2.4)]
        return blade.pose(held + nods(t, ev), 0)

    def place(me, p, s, what, t):
        if what[0] == 'blade':
            return blade.spot(what[1], scene.now['grass_blade'], *what[2:])
        x, y, z = what[3]
        return w[what[1]].a.world(what[2], (x, y, -z), scene.now[what[1]])

    class Here:
        pass
    Here.place = staticmethod(place)

    def pose_at(t):
        t -= EARLY
        scene.now = now = {k: v.pose(t) for k, v in w.items()}
        now['grass_blade'] = grass(t)
        for v in w.values():
            for s in 'lr':
                v.touch(now[v.a.label], s, t, Here)
        return now
    scene.w = w
    return [n.a, w['big'].a, w['passer'].a, blade], pose_at, SECONDS


def eye(t):
    """The film's two cameras: along with the newborn, softly."""
    n = scene.w['newborn']
    ps = [n.path(min(SECONDS, max(0, t + d)) - EARLY) for d in (-.5, -.3, -.1, .1, .3, .5)]
    x, z = sum(p[0] for p in ps) / 6, sum(p[1] for p in ps) / 6 + 2.2
    return [{'from': [x - 25, 13, z - 22], 'to': [x, 1.2, z], 'fov': 24}, {'from': [x + 24, 20, z + 10], 'to': [x, 1, z], 'fov': 24}]
