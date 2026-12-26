"""Driver ants, 4 of 10: On guard. The soldier stands at the trail's edge, something moves the ground, she rears up and holds; a small worker
runs into her back leg, and only one feeler comes down to ask who it is. The story: docs/plans/driver-ants-animations.md; how it was made and
which pieces the game can use: docs/plans/driver-ants-ten/guard.md.     python tools/driver_ants_guard.py OUT [keys|black|check[:from:to]|sheet|film|slow]

Stage units, she looks towards -z; the trail runs behind her along x. Her left is +x, where the camera stands.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import driver_ants_walk as dw  # noqa: E402

SECONDS = 12.0
STOP = 1.1                                          # both feelers stop dead
PLANT = 1.62                                        # half a second of nothing later: her front feet step apart
RISE = 1.88                                         # the body tips up, the head a beat later, the jaws last
SHIFT = 3.55                                        # a foot takes its weight again
BUMP = 4.25                                         # the little one runs into her back leg
MEET = 7.25                                         # she stands under the feeler
TOUCH = (7.66, 8.1)                                 # the two touches
OFF = 8.24                                          # and she is off
DOWN = 9.95                                         # the guard comes down again
smooth = dw.smooth


def ease(t, a, b):
    return smooth((t - a) / (b - a))


def track(t, keys):
    """A value over time: keys (time, value), eased from each to the next; a value may be a tuple."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (a, u), (b, v) in zip(keys, keys[1:]):
        if t < b:
            k = ease(t, a, b)
            return tuple(p + (q - p) * k for p, q in zip(u, v)) if isinstance(u, tuple) else u + (v - u) * k
    return keys[-1][1]


def mix(a, b, k):
    return tuple(p + (q - p) * k for p, q in zip(a, b))


# --- the guard ---------------------------------------------------------------------------------------------------------
LOOP = 3.6                                          # the standing loop's length, for the game
HOLD = dict(pitch=18, up=.5, chest=6, head=0, jaws=38, waist=-15, belly=9)


def feel(t):
    """Standing: the feelers look about, each for itself (left, right; each up, outwards) and their outer halves a little later. Loops."""
    w = 2 * math.pi / LOOP

    def one(t, n, a):
        return (3 + 11 * math.sin(n * w * t + a) + 4 * math.sin((n + 1) * w * t), 13 + 11 * math.cos(n * w * t + a + .6))
    return (one(t, 2, 0), one(t, 1, 2.1)), (one(t - .09, 2, 0), one(t - .09, 1, 2.1))


class Guard:
    """Her pose at any time, and what one feeler does when it asks."""

    def __init__(self):
        self.a = da.Ant('soldier')
        self.w = dw.Walk(self.a, lambda t: (0, 0, 0))   # only for its feeler tip and its reaching
        self.ask = None                              # set by the scene: ((time, place on the stage), ...)

    def kw(self, t):
        up = track(t, [(RISE, 0.0), (RISE + .75, 1.0), (DOWN + .1, 1.0), (DOWN + .85, 0.0)])                          # the body
        late = track(t, [(RISE + .2, 0.0), (RISE + .9, 1.14), (RISE + 1.2, 1.0), (DOWN + .2, 1.0), (DOWN + .98, -.35), (DOWN + 1.4, 0.0)])   # the heavy head
        jaws = track(t, [(RISE + .8, 0.0), (RISE + 1.15, 1.08), (RISE + 1.35, 1.0), (DOWN - .3, 1.0), (DOWN + .15, .12), (DOWN + .9, 0.0)])
        wake = ease(t, STOP, STOP + .12) - ease(t, DOWN + .8, DOWN + 1.5)                                               # she is listening
        sway = math.sin(2 * math.pi * t / LOOP)
        breath = math.sin(2 * math.pi * t / 1.8)
        # the front half never moves in the hold: breath goes only to the back end
        look = (-9 + 1.5 * math.sin(4 * math.pi * t / LOOP), 4 * sway)
        head = mix(look, (-3, 0), wake)
        still = 1 - ease(t, STOP, STOP + .1) * (1 - ease(t, STOP + .55, RISE + .5))
        dip = math.sin(math.pi * min(1, max(0, (t - PLANT - .1) / .5))) ** 2
        g = HOLD
        # one foot takes its weight again, the back dips with it
        shift = math.sin(math.pi * min(1, max(0, (t - SHIFT) / .5)))
        out = dict(pitch=g['pitch'] * up, up=-.4 * (1 - up) + .5 * wake * (1 - up) + g['up'] * up - .45 * dip, chest=(g['chest'] * up, 0, 0),
                   head=(head[0] * (1 - late) + g['head'] * late, head[1] * (1 - up), 0), jaws=g['jaws'] * jaws,
                   waist=(g['waist'] * up + 1.5 * breath * still * up, 1.2 * sway * (1 - up) * still, 0),
                   belly=(g['belly'] * up + (1.6 + 1.6 * up) * breath * still + .6 * shift, 0, 0))
        l1 = track(t, [(PLANT, (0, 0, 0)), (PLANT + .22, (.9, 0, .5)), (RISE + .72, (.9, 0, .5)), (RISE + 1.0, (1.8, 2.1, -1.5)), (RISE + 1.3, (1.6, 1.7, -1.8)),
                       (DOWN + .3, (1.6, 1.7, -1.8)), (DOWN + .74, (.9, 0, .5)), (DOWN + 1.3, (.9, 0, .5)), (DOWN + 1.55, (0, 0, 0))])
        r1 = track(t, [(PLANT + .14, (0, 0, 0)), (PLANT + .36, (-.9, 0, .5)), (RISE + .85, (-.9, 0, .5)), (RISE + 1.15, (-1.7, 2.1, 1.3)), (RISE + 1.4, (-1.6, 1.7, 1.1)),
                       (DOWN + .36, (-1.6, 1.7, 1.1)), (DOWN + .82, (-.9, 0, .5)), (DOWN + 1.6, (-.9, 0, .5)), (DOWN + 1.85, (0, 0, 0))])

        def hop(t0, t1, h):                          # a step's lift
            return h * math.sin(math.pi * min(1, max(0, (t - t0) / (t1 - t0)))) ** 1.7
        l1 = (l1[0], l1[1] + hop(PLANT, PLANT + .22, .9) + hop(DOWN + 1.3, DOWN + 1.55, .8), l1[2])
        r1 = (r1[0], r1[1] + hop(PLANT + .14, PLANT + .36, .9) + hop(DOWN + 1.6, DOWN + 1.85, .8), r1[2])
        out['feet'] = {'l1': l1, 'r1': r1, 'r2': (0, 0, 0), 'l3': (0, 0, 0), 'r3': (0, 0, 0),
                       'l2': (-.5 * ease(t, SHIFT, SHIFT + .5) + .5 * ease(t, DOWN + 1.0, DOWN + 1.25), hop(SHIFT, SHIFT + .5, .9) + hop(DOWN + 1.0, DOWN + 1.25, .7), 0)}
        return out

    def feelers(self, t):
        (l, r), (l2, r2) = feel(t)
        stop, stop2 = feel(STOP + .04)
        k = ease(t, STOP, STOP + .1)                 # dead: in three frames they are where they stay
        still = ((18, 6), (18, 6))
        rise = ease(t, RISE + .1, RISE + .95)
        asked = ease(t, TOUCH[1] + .5, TOUCH[1] + 1.4)   # afterwards the left one hangs a little lower than before
        high = ((mix((26, 22), (13, 31), asked)), (26, 22))
        back = ease(t, DOWN + .55, DOWN + 1.5)
        out = []
        for i, (go, held, s) in enumerate((((l, r), stop, still), ((l2, r2), stop2, ((14, 2), (14, 2))))):
            both = []
            for j in (0, 1):
                v = mix(go[j], mix(held[j], s[j], .3), k)
                h = high[j] if i == 0 else (high[j][0] - (6 if j == 0 else 0) * asked, high[j][1])
                v = mix(v, h, rise)
                both.append(mix(v, go[j], back))
            out.append(tuple(both))
        return tuple(out)

    def pose(self, t):
        f, tips = self.feelers(t)
        kw = self.kw(t)
        self.feet = kw['feet']
        p = self.a.pose(**kw, feelers=f, tips=tips)
        self.missed = dict(self.a.missed)
        if self.ask and self.ask[0][0] < t < self.ask[-1][0]:
            n = (f[0][0], f[0][1], tips[0][0], tips[0][1])
            self.turn(p, track(t, [(q[0], q[1] or n) for q in self.ask]))
        return p

    def turn(self, p, v):
        """Her left feeler at these angles: (up, outwards) of its inner and its outer half."""
        p[f'antenna_{da.SIDE["l"]}_1'] = ((-v[0], -v[1], 0), (0, 0, 0), (1, 1, 1))
        p[f'antenna_{da.SIDE["l"]}_2'] = ((-v[2], -v[3], 0), (0, 0, 0), (1, 1, 1))
        return self.a.world(*self.w.tip['l'], p)

    def reach(self, p, goal, near):
        """The angles that bring its tip to a place on the stage, as close as can be to the angles in near. Solved for single moments only
        and eased between them (her head is still in the hold), so the feeler can never snap from one way of reaching to another."""
        v = list(near)
        for _ in range(60):
            q = self.turn(p, v)
            e = [b - a for a, b in zip(q, goal)]
            J = [[b - a for a, b in zip(q, self.turn(p, [x + (i == j) for j, x in enumerate(v)]))] for i in range(4)]
            c, pull = .002, .0004
            M = [[sum(J[i][k] * J[j][k] for k in range(3)) + (c + pull) * (i == j) for j in range(4)]
                 + [sum(J[i][k] * e[k] for k in range(3)) + pull * (near[i] - v[i])] for i in range(4)]
            for i in range(4):
                for j in range(i + 1, 4):
                    k = M[j][i] / M[i][i]
                    M[j] = [x - k * y for x, y in zip(M[j], M[i])]
            d = [0.0] * 4
            for i in range(3, -1, -1):
                d[i] = (M[i][4] - sum(M[i][j] * d[j] for j in range(i + 1, 4))) / M[i][i]
            big = max(1.0, max(map(abs, d)) / 12)
            v = [x + y / big for x, y in zip(v, d)]
        return tuple(v)

    def asking(self, keys):
        """keys: (time, place of the tip, or four angles, or None for wherever she would hold it)."""
        near, out = (-85, 20, 0, 0), []
        for t, goal in keys:
            if goal is None:
                out.append((t, None))
                continue
            v = goal if len(goal) == 4 else self.reach(self.pose(t), goal, near)
            out.append((t, v))
        self.ask = out


# --- the little one ----------------------------------------------------------------------------------------------------
class Little(da.Ant):
    """An ant whose walk can be given something on top: she stretches up while her walk's feet stay where they stand."""
    more = None

    def pose(self, **kw):
        m = self.more or {}
        for k in ('up', 'pitch'):
            kw[k] = kw.get(k, 0.0) + m.get(k, 0.0)
        for k in ('chest', 'head', 'waist', 'belly'):
            kw[k] = tuple(a + b for a, b in zip(kw.get(k, (0, 0, 0)), m.get(k, (0, 0, 0))))
        feet = dict(kw.get('feet') or {})
        for k, d in m.get('feet', {}).items():
            feet[k] = tuple(a + b for a, b in zip(feet.get(k, (0, 0, 0)), d))
        kw['feet'] = feet
        self.feet = feet
        return super().pose(**kw)


HIT = (7.92, 9.32, 45)                              # where she stands as she runs into the leg, and her heading
HEAD = (3.55, -6.35)                                # where her forehead comes to be, under the feeler
SPOT = [4.8, -6.7, 100]                             # where she stands under the feeler
WIDE = -31                                          # the heading that takes her clear of her sister's middle foot
STRETCH = dict(pitch=27, up=1.6, chest=(12, 0, 0), head=(12, 0, 0), waist=(-18, 0, 0), belly=(-4, 0, 0), feet={'l1': (0, 1.9, .9), 'r1': (0, 2.5, 1.1)})


class Timed(dw.Walk):
    """The shared walk begun at another point of her stride, so that she stops with her feet under her."""
    begun = 0.0

    def strides(self, t):
        return super().strides(t) + self.begun

    def when(self, n):
        return super().when(n - self.begun)


class Bumper:
    """She runs in, bumps, turns off, goes round her sister's feet to the front, is asked, and runs on under the raised chest."""
    begun = 0.0

    def __init__(self):
        self.a = Little('small', label='little')
        full = dw.Walk.speed(self.a)
        for _ in range(3):                           # the way round has to end where her forehead is under the feeler
            self._solve(full)
            if not self.begun:                       # begin her walk so that every foot can reach in the stretch
                def worst(b):
                    self.w.begun = b
                    self.pose(TOUCH[0])
                    return sum(map(abs, self.missed.values())), sum(math.dist((d[0], d[2]), (0, 0)) for k, d in self.feet.items() if k not in ('l1', 'r1'))
                self.begun = self.w.begun = min((i / 20 for i in range(1, 20)), key=worst)
            brow = forehead(self.a, self.pose(TOUCH[0]), .1)
            SPOT[0] += HEAD[0] - brow[0]
            SPOT[1] += HEAD[1] - brow[2]
        self._solve(full)

    def _solve(self, full):
        """Finds which way she goes past her sister's feet, and how fast."""
        def miss(x, n=100):
            q = self._way(x, full, n)(MEET + .1)
            return q[0] - SPOT[0], q[1] - SPOT[1]
        size = lambda x: math.hypot(*miss(x))  # noqa: E731
        x = getattr(self, 'solved', None) or min(((h, v) for h in range(-30, 41, 10) for v in (.6, .8, 1.0)), key=lambda x: math.hypot(*miss(x, 25)))
        d, best = [6.0, .12], size(x)
        while d[0] > .02:                            # feel about in smaller and smaller steps
            y = min(((x[0] + i * d[0], x[1] + j * d[1]) for i in (-1, 0, 1) for j in (-1, 0, 1)), key=size)
            if size(y) < best:
                x, best = y, size(y)
            else:
                d = [v / 2 for v in d]
        self.solved, self.left = x, math.hypot(*miss(x))
        self.path = self._way(x, full)
        self.w = Timed(self.a, self.path, self.pace)
        self.w.begun = self.begun

    def _way(self, x, full, n=100):
        turn, fast = x
        into = 1.75
        self.head = lambda t: track(t, [(BUMP + .3, HIT[2]), (BUMP + 1.35, WIDE), (BUMP + into, turn), (MEET + .1, SPOT[2]),
                                        (OFF + .15, SPOT[2]), (OFF + .5, 92), (OFF + 1.9, 92), (OFF + 3.4, 172)])
        self.go = lambda t: track(t, [(BUMP - .05, 1.0), (BUMP, 0.0), (BUMP + .08, -.3), (BUMP + .3, 0.0), (BUMP + .4, 0.0), (BUMP + .85, fast),
                                      (MEET - .4, fast), (MEET, 0.0), (OFF + .2, 0.0), (OFF + .46, 1.0)])
        self.pace = lambda t: max(0.0, self.go(t)) + .75 * ease(t, BUMP + .3, BUMP + .4) * (1 - ease(t, BUMP + .5, BUMP + .8)) * (1 - max(0, self.go(t)))
        t0, xs = -2.0, [(0.0, 0.0)]
        for i in range(round((SECONDS + 4) * n)):
            t = t0 + (i + .5) / n
            v, a = self.go(t) * full / n, math.radians(self.head(t))
            xs.append((xs[-1][0] - math.sin(a) * v, xs[-1][1] - math.cos(a) * v))

        def raw(t):
            f = min(max((t - t0) * n, 0), len(xs) - 1.001)
            i = int(f)
            return mix(xs[i], xs[i + 1], f - i)
        o = raw(BUMP)
        head = self.head
        return lambda t: (raw(t)[0] - o[0] + HIT[0], raw(t)[1] - o[1] + HIT[1], head(t))

    def pose(self, t, touch=None):
        k = track(t, [(MEET - .02, 0.0), (MEET + .32, 1.0), (OFF - .08, 1.0), (OFF + .2, 0.0)])
        jolt = track(t, [(BUMP - .03, 0.0), (BUMP + .05, 1.0), (BUMP + .3, 0.0)])      # her head is pushed back and up a little, once
        self.a.more = {'up': STRETCH['up'] * k, 'pitch': STRETCH['pitch'] * k,
                       'head': (STRETCH['head'][0] * k + 7 * jolt, 0, 0), 'chest': (4 * jolt + STRETCH['chest'][0] * k, 0, 0), 'waist': tuple(v * k for v in STRETCH['waist']),
                       'belly': tuple(v * k for v in STRETCH['belly']), 'feet': {f: tuple(v * k for v in d) for f, d in STRETCH['feet'].items()}}
        more, self.a.more = self.a.more, None        # the walk's feelers are found on the body of the walk: on the stretched one they cannot
        plain = self.w.pose(t)                       # reach the ground, and snap over
        self.a.more = more
        p = self.w.pose(t)
        p.update({n: v for n, v in plain.items() if n.startswith('antenna')})
        self.missed = dict(self.a.missed)
        self.feet = self.a.feet
        # her feelers: laid back by the bump, and lifted towards the big feeler
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            one, two = f'antenna_{da.SIDE[s]}_1', f'antenna_{da.SIDE[s]}_2'
            for bone, up, bump in ((one, (6, 26) if s == 'l' else (14, 22), (30, 24)), (two, (2, 14) if s == 'l' else (10, 10), (20, 14))):
                r = p[bone][0]
                r = mix(r, (-bump[0], -w * bump[1], 0), .8 * jolt)
                p[bone] = (mix(r, (-up[0], -w * up[1], 0), k), *p[bone][1:])
        return p


# --- the others --------------------------------------------------------------------------------------------------------
class Passer:
    """A worker on the trail behind, once along it: when she is right behind the guard, and how far back (z). way -1: against the stream."""

    def __init__(self, kind, label, t0, z, way=1):
        self.a = da.Ant(kind, label=label)
        v = dw.Walk.speed(self.a)

        def path(t):
            u = .9 * (t - t0) + z
            return (t - t0) * v * way, z + .8 * math.sin(u), way * (math.degrees(math.atan(.72 * math.cos(u) / v)) - 90)
        self.w = dw.Walk(self.a, path)

    def pose(self, t):
        p = self.w.pose(t)
        self.missed, self.feet = dict(self.w.missed), self.w.feet
        return p


def forehead(ant, pose, back=.35):
    """The top of a head, in the middle; back: from its front edge towards the neck."""
    top = max(ant.model.by['head']['cubes'], key=lambda c: c['size'][0] * c['size'][1] * c['size'][2])
    o, s = top['origin'], top['size']
    return ant.world('head', (o[0] + s[0] / 2, o[1] + s[1], o[2] + s[2] * back), pose)


def cast():
    g, b = Guard(), Bumper()
    others = [Passer('medium', 'medium', -.5, 19.4), Passer('small', 'b', .7, 14.0), Passer('medium', 'd', 2.1, 30.0, way=-1),
              Passer('small', 'c', 5.6, 16.4), Passer('medium', 'e', 11.4, 22.0), Passer('small', 'f', 12.5, 13.8)]
    # twice on the forehead, the second a little further back; .22: half the tip's own thickness
    g.marks = [forehead(b.a, b.pose(t), k) for t, k in zip(TOUCH, (.12, .3))]
    one, two = [(q[0], q[1] + .22, q[2]) for q in g.marks]

    def over(q, x=0.0, y=.9, z=0.0):
        return q[0] + x, q[1] + y, q[2] + z
    g.asking([(BUMP + .35, None), (BUMP + .8, (-10, 50, 10, 30)), (BUMP + 1.35, over(one, 1.3, 1.5, .6)), (BUMP + 2.0, over(one, 1.0, 1.9, -1.0)), (MEET + .15, over(one, 1.0, 1.4, -.2)),
              (TOUCH[0], one), (TOUCH[0] + .06, one), (TOUCH[0] + .24, over(two, .6, 1.4, -.2)), (TOUCH[1], two), (TOUCH[1] + .07, two), (TOUCH[1] + .32, over(two, .6, 1.2)),
              (TOUCH[1] + .65, over(two, .7, 1.3)), (TOUCH[1] + 1.35, None)])
    return g, b, others


def scene():
    g, b, others = cast()
    who = [g, b, *others]

    def pose_at(t):
        return {x.a.label: x.pose(t) for x in who}
    pose_at.who = who
    return [x.a for x in who], pose_at, SECONDS


# --- pictures ----------------------------------------------------------------------------------------------------------
KEYS = ((.5, 'nothing yet, two feelers looking'), (1.4, 'something. both feelers stop'), (2.3, 'she plants her feet and rises'), (3.4, 'and holds'),
        (BUMP + .05, 'bump'), (TOUCH[1], 'who is it? one feeler asks'), (9.6, 'back up, not quite as straight'), (DOWN + .6, 'and down again'))


def eyes(t):
    """Two cameras: the whole scene, still; and a near one: her face as she rises, a cut to the bump, then along to the touch."""
    wide = {'from': [47, 15, -57], 'to': [2.2, 3.6, 0], 'fov': 16.5}
    near = 17
    if t < SHIFT + .5:
        at = track(t, [(STOP + .3, (.8, 2.9, -4.5)), (RISE + .9, (.6, 4.4, -4.5))])
        eye = track(t, [(STOP + .3, (22, 9, -43)), (RISE + .9, (13, 4.5, -46))])
    else:
        at = track(t, [(BUMP + .5, (4.6, 2.8, 5.0)), (MEET - .3, (3.4, 3.2, -4.9)), (TOUCH[1] + .5, (3.4, 3.2, -4.9)), (DOWN, (1.5, 3.8, -3.5))])
        eye = track(t, [(BUMP + .5, (38, 9, -14)), (MEET - .3, (31, 7, -33)), (TOUCH[1] + .5, (31, 7, -33)), (DOWN, (24, 9, -42))])
        near = track(t, [(BUMP + .5, 19.5), (MEET - .6, 16.0), (MEET + .1, 13.5), (TOUCH[1] + .5, 13.5), (DOWN, 17.0)])
    return [wide, {'from': [a + b for a, b in zip(at, eye)], 'to': list(at), 'fov': near}]


def pictures(out, name, times, black=False, cols=4, size=(560, 420), cams=None):
    actors, pose_at, _ = scene()
    from PIL import Image, ImageDraw
    import coat_film as cf
    shots = []
    with da.stage(actors, cams=['three', 'top'], size=size, black=black) as s:
        for t, word in times:
            s.cams = cams or eyes(t)
            shots.append((word, s.pictures(pose_at(t))))
    n = len(shots[0][1])
    sheet = Image.new('RGB', (size[0] * cols, size[1] * n * math.ceil(len(shots) / cols)))
    d, f = ImageDraw.Draw(sheet), cf.font(18)
    for i, (word, pics) in enumerate(shots):
        for c, im in enumerate(pics):
            x, y = size[0] * (i % cols), size[1] * (i // cols * n + c)
            sheet.paste(im, (x, y))
            if c == 0 and word:
                d.text((x + 9, y + 7), word, font=f, fill=(20, 20, 20))
    path = Path(out) / f'guard-{name}.png'
    sheet.save(path)
    print(path)


def film(out, slow):
    actors, pose_at, seconds = scene()
    a, b, k = (MEET - .35, TOUCH[1] + .85, 4) if slow else (0.0, seconds, 1)
    with da.stage(actors, cams=['three', 'top'], size=(640, 500)) as s:
        def at(t):
            t = a + t / k
            s.cams = eyes(t)
            return pose_at(t)
        print(s.film(at, (b - a) * k, Path(out) / f'guard-{2 if slow else 1}.mp4', slow=None, fps=30, title='On guard   ' + (f'{k} times slower' if slow else 'real speed')))


# --- measuring ---------------------------------------------------------------------------------------------------------
def boxes(x, pose, data={}):
    """Each cube of an actor as its middle and three half edges on the stage: (bone, middle, edges)."""
    bones = data.setdefault(x.label, x.data()['bones'])
    out = []
    for b, m in zip(bones, x.matrices(pose)):
        for q in b['cubes']:
            c = [[m[i] * p[0] + m[3 + i] * p[1] + m[6 + i] * p[2] + m[9 + i] for i in range(3)] for p in q['c']]
            mid = [sum(p[i] for p in c) / 8 for i in range(3)]
            out.append((b['name'], mid, [[(c[j][i] - c[0][i]) / 2 for i in range(3)] for j in (4, 2, 1)]))
    return out


def deep(a, b):
    """How deep two boxes are in each other (0: they are apart)."""
    d = [q - p for p, q in zip(a[1], b[1])]
    ra, rb = sum(da.mk.vlen(e) for e in a[2]), sum(da.mk.vlen(e) for e in b[2])
    if da.mk.vlen(d) > ra + rb:
        return 0.0
    best = 9.0
    for ax in [*a[2], *b[2], *[da.cross(p, q) for p in a[2] for q in b[2]]]:
        n = da.mk.vlen(ax)
        if n < 1e-6:
            continue
        ax = [v / n for v in ax]
        dot = lambda v: abs(sum(p * q for p, q in zip(v, ax)))  # noqa: E731
        best = min(best, sum(map(dot, a[2])) + sum(map(dot, b[2])) - dot(d))
        if best <= 0:
            return 0.0
    return best


def meet(p, q):
    return all(p[0][i] < q[1][i] and q[0][i] < p[1][i] for i in (0, 1, 2))


def check(fps=30, a=0.0, b=SECONDS):
    """From a to b seconds only: parts can run side by side (check:0:4 check:4:8 ...)."""
    span = (a, b)
    actors, pose_at, seconds = scene()
    who = pose_at.who
    g, b = who[0], who[1]
    print('the way round: heading', round(b.solved[0], 1), 'at', round(b.solved[1], 2), 'of her pace;', 'misses by', round(b.left, 3))
    last, slide, fewest, low, missed, turn, prev, crossed = {}, {}, {}, {}, {}, {}, {}, {}
    for i in range(round(span[0] * fps), round(min(seconds, span[1]) * fps) + 1):
        t = i / fps
        poses = pose_at(t)
        for x in who:
            n, a, p = x.a.label, x.a, poses[x.a.label]
            for k, v in x.missed.items():
                missed[n, k] = max(abs(v), missed.get((n, k), 0))
            down = 0
            walk = getattr(x, 'w', None) if x is not g else None
            for k in da.LEGS:
                q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)
                on = q[1] < a.tip[k][1] * a.size + .012
                down += on
                was = last.get((n, k))
                if on and was and was[0] and was[2] is walk:
                    slide[n] = max(slide.get(n, (0,)), (math.dist(q, was[1]), k, round(t, 2)))
                last[n, k] = (on, q, walk)
            fewest[n] = min(fewest.get(n, (9,)), (down, round(t, 2)))
            bx = [q for q in boxes(a, p)]
            y = min((m[1] - sum(abs(e[1]) for e in es), bone, round(t, 2)) for bone, m, es in bx)
            low[n] = min(low.get(n, (9,)), y)
            if n in prev and prev[n][1] is walk:
                for bone in p:
                    # the joint's real turn, whatever its three numbers do
                    r = da.mul(da.tr(da.rot(prev[n][0][bone][0])), da.rot(p[bone][0]))
                    ang = math.degrees(math.acos(max(-1, min(1, (r[0][0] + r[1][1] + r[2][2] - 1) / 2))))
                    turn[n, bone] = max(turn.get((n, bone), (0,)), (round(ang, 1), round(t, 2)))
            prev[n] = (p, walk)
            x.boxes = bx
            x.lims = []
            for _, m, es in bx:
                h = [sum(abs(e[i]) for e in es) for i in (0, 1, 2)]
                x.lims.append(([m[i] - h[i] for i in (0, 1, 2)], [m[i] + h[i] for i in (0, 1, 2)]))
            x.all = ([min(v[0][i] for v in x.lims) for i in (0, 1, 2)], [max(v[1][i] for v in x.lims) for i in (0, 1, 2)])
        for i1, x in enumerate(who):
            for y in who[i1 + 1:]:
                if not meet(x.all, y.all):
                    continue
                # only boxes whose upright outlines meet can be in each other; those get the exact test
                those = [(q, v) for q, v in zip(y.boxes, y.lims) if meet(v, x.all)]
                for p, u in zip(x.boxes, x.lims):
                    if not meet(u, y.all):
                        continue
                    for q, w in those:
                        v = deep(p, q) if meet(u, w) else 0
                        if v > .02:
                            key = (x.a.label, p[0], y.a.label, q[0])
                            crossed[key] = max(crossed.get(key, (0,)), (round(v, 2), round(t, 2)))
    print('most a planted foot slides a frame:', {k: (round(v[0], 3), *v[1:]) for k, v in slide.items()})
    print('fewest feet down:', fewest)
    print('lowest point:', {k: (round(v[0], 2), *v[1:]) for k, v in low.items()})
    print('out of reach:', missed or 'never')
    print('in each other:', dict(sorted(crossed.items(), key=lambda v: -v[1][0])[:14]) or 'never')
    print('fastest joints, degrees a frame:')
    for n in ('soldier', 'little', 'b'):
        print('  ', n, [(k[1], *v) for k, v in sorted(turn.items(), key=lambda v: -v[1][0]) if k[0] == n][:9])
    for t, k in zip(TOUCH, (.12, .3)):
        poses = pose_at(t)
        there = forehead(b.a, poses['little'], k)
        print(f'touch at {t}: the tip of her feeler is {math.dist(g.a.world(*g.w.tip["l"], poses["soldier"]), there):.2f} from the little one\'s forehead, at height {there[1]:.2f}')
    a = {k: v for k, v in g.pose(BUMP - .2).items() if 'leg' not in k and k[:7] != 'antenna' and k[:3] in ('bod', 'for', 'tho', 'hea', 'man')}
    worst = 0
    for i in range(int((OFF - BUMP + .8) * 30)):
        q = g.pose(BUMP - .2 + i / 30)
        worst = max(worst, max(abs(u - v) for k in a for u, v in zip(a[k][0], q[k][0])))
    print(f'the guard\'s body, head and jaws turn {worst:.2f} degrees from before the bump till the little one is gone')


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    for word in sys.argv[2:] or ['check']:
        if word.startswith('check'):
            check(30, *map(float, word.split(':')[1:]))
        elif word in ('keys', 'black'):
            pictures(sys.argv[1], word, KEYS if word == 'keys' else [(t, str(i + 1)) for i, (t, _) in enumerate(KEYS)], black=word == 'black',
                     cams=None if word == 'keys' else eyes(0)[:1], size=(560, 420) if word == 'keys' else (640, 440))
        elif word == 'sheet':
            pictures(sys.argv[1], 'sheet', [(4.3 + i * .27, f'{4.3 + i * .27:.2f}') for i in range(16)])
        else:
            film(sys.argv[1], word == 'slow')
