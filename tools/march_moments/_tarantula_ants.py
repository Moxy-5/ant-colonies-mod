"""The ants one knows in the fight with the king baboon spider, and the march home: the young one, the old soldier with the broken feeler, the rider who never lets go, and those round them.
MOVES = {shot: maker}; maker(boss) -> f(t) -> {label: (ant, pose)} (_tarantula_act.py calls them, t is the shot's own clock). The many of the count: _tarantula_crowd.py.

An ant on the ground is a `Player`: a path (`trail`), her steps come from it (T.Walker), and words for her body on top. With `hold` her jaws are at a place, however she stands: when that place moves, she
is moved bodily and steps after it. `Flyer`: thrown, comes down, runs. `Hung`: hangs by her jaws alone and swings with her own weight. Where the spider is and when it does things is asked of boss.at(t)."""
import functools
import math

import _tarantula as T
import _tarantula_board as B
import _tarantula_shots as shots_
import driver_ants as da
from _tarantula import ahead, clamp, ease, flow, mix, noise, pulse, smooth, track

MOVES = {}
SIX = ('l1', 'l2', 'l3', 'r1', 'r2', 'r3')
UP = (0.0, 1.0, 0.0)
HZ = 120


def shot(f):
    name = f.__name__.rstrip('_')

    def maker(boss):
        c = Cast(boss, next(s['seconds'] for s in shots_.SHOTS if s['name'] == name))
        f(c, boss)
        return c.done()
    MOVES[name] = maker
    return f


class Cast:
    """Who plays in a shot. add(ant, t -> pose; None: she is not there)."""

    def __init__(self, boss, seconds):
        self.boss, self.T1, self.L, self.rooms = boss, seconds, [], []

    def bug(self, kind, label=None):
        return T.Bug(kind, label or f'h.{kind[0]}{len(self.L)}')

    def add(self, a, f):
        self.L.append((a, f))
        return a

    def go(self, kind, path, label=None, **k):
        """One who goes her way on the ground."""
        a = kind if isinstance(kind, T.Bug) else self.bug(kind, label)
        p = Player(a, path, self.T1, seed=k.pop('seed', len(self.L) * .37 + .1), **k)
        self.add(a, p.pose)
        return p

    def done(self):
        def f(t):
            out = {}
            for a, g in self.L:
                p = g(t)
                if p is not None:
                    out[a.label] = (a, p)
            return out
        if self.rooms:
            f.room = lambda t: [r for g in self.rooms for r in g(t)]
        return f


# --- ways ---------------------------------------------------------------------------------------------------------------
def trail(points, keys, turn=None, soft=.035, by_point=False):
    """Along a soft curve through world points (x, z); keys: [(second, how far, 0 to 1)], flowing (it may stand, and go backwards); by_point: how far is told in points instead: 2.5 is
    half way from the third to the fourth. turn(t): degrees added to the way she looks."""
    P = [tuple(map(float, p)) for p in points]
    Q = [T.add(P[0], T.sub(P[0], P[1]))] + P + [T.add(P[-1], T.sub(P[-1], P[-2]))]
    L, at = [], []
    for a, b, c, d in zip(Q, Q[1:], Q[2:], Q[3:]):
        at.append(len(L))
        m = max(4, round(math.dist(b, c) / .008))
        for i in range(m):
            k = i / m
            L.append(tuple(.5 * (2 * b[j] + (c[j] - a[j]) * k + (2 * a[j] - 5 * b[j] + 4 * c[j] - d[j]) * k * k + (3 * b[j] - a[j] - 3 * c[j] + d[j]) * k ** 3) for j in (0, 1)))
    L.append(P[-1])
    D, H = [0.0], []
    for a, b in zip(L, L[1:]):
        D.append(D[-1] + math.dist(a, b))
        h = T.heading((b[0] - a[0], 0, b[1] - a[1]))
        H.append(T.turn_to(H[-1], h) if H else h)
    H.append(H[-1])
    total, n = D[-1], 200
    if by_point:
        F = [D[i] / total for i in at] + [1.0]

        def far(v):
            i = max(0, min(len(F) - 2, math.floor(v)))
            return F[i] + (F[i + 1] - F[i]) * (v - i)
        keys = [(t, far(v)) for t, v in keys]
    S, j = [], 0
    for i in range(n + 1):                          # even steps along it
        d = total * i / n
        while j < len(D) - 2 and D[j + 1] < d:
            j += 1
        k = (d - D[j]) / (D[j + 1] - D[j]) if D[j + 1] > D[j] else 0
        S.append((*mix(L[j], L[j + 1], k), H[j]))
    r = max(1, round(soft / max(total, 1e-6) * n))
    G = [sum(q[2] for q in S[max(0, i - r):i + r + 1]) / len(S[max(0, i - r):i + r + 1]) for i in range(n + 1)]
    u0, u1 = ahead(G[0]), ahead(G[-1])

    def path(t):
        f = flow(t, keys)
        if f < 0 or f > 1:                          # straight on beyond the ends
            (x, z, _), u, d, h = (S[0], u0, f * total, G[0]) if f < 0 else (S[-1], u1, (f - 1) * total, G[-1])
            x, z = x + u[0] * d, z + u[2] * d
        else:
            i = min(n - 1, int(f * n))
            k = f * n - i
            x, z, h = mix(S[i][0], S[i + 1][0], k), mix(S[i][1], S[i + 1][1], k), mix(G[i], G[i + 1], k)
        return x, z, h + (turn(t) if turn else 0.0)
    path.long = total
    return path


def steady(x, z, h, v, wob=.012, seed=0.0, late=0.0):
    """Straight on at v blocks a second, a little to the left and right of her line; at (x, z) at second 0."""
    f, r = ahead(h), T.right(h)

    def path(t):
        d = v * (t - late) + .012 * math.sin(1.3 * t + 7 * seed)
        s, c = wob * math.sin(5.0 * d + 6.3 * seed), 5.0 * wob * math.cos(5.0 * d + 6.3 * seed)
        return x + f[0] * d + r[0] * s, z + f[2] * d + r[2] * s, h + math.degrees(math.atan(c))
    return path


def shifted(path, dx=None, dz=None, dh=None):
    def f(t):
        x, z, h = path(t)
        return x + (dx(t) if dx else 0), z + (dz(t) if dz else 0), h + (dh(t) if dh else 0)
    return f


def table(f, t0, t1, hz=60, soft=0):
    """f told at even moments and read between them (soft: over how many moments to each side it is evened out)."""
    n = round((t1 - t0) * hz)
    L = [f(t0 + i / hz) for i in range(n + 1)]
    if soft:
        def even(i):
            g = L[max(0, i - soft):i + soft + 1]
            return tuple(sum(v[j] for v in g) / len(g) for j in range(len(g[0]))) if isinstance(g[0], tuple) else sum(g) / len(g)
        L = [even(i) for i in range(n + 1)]

    def read(t):
        x = clamp((t - t0) * hz, 0, n - 1e-6)
        i = int(x)
        return mix(L[i], L[i + 1], x - i)
    return read


def when(f, t0, t1, hz=120):
    """The first moment at which f(t) is true (t1 when never)."""
    for i in range(round((t1 - t0) * hz) + 1):
        if f(t0 + i / hz):
            return t0 + i / hz
    return t1


# --- words ----------------------------------------------------------------------------------------------------------------
def plus(*W):
    out = {}
    for w in W:
        for k, v in (w or {}).items():
            o = out.get(k)
            out[k] = v if o is None or k in ('feelers', 'tips') else T.add(o, v) if isinstance(v, tuple) else o + v
    return out


def times(w, k):
    return {n: tuple(k * x for x in v) if isinstance(v, tuple) else k * v for n, v in w.items() if n not in ('feelers', 'tips')}


def fee(c, seed=0.0, up=-8.0, out=10.0, amp=1.0, quick=1.0):
    """Feelers that feel about: each its own way, the outer halves later. c: their clock (let it stand, and they stand)."""
    s = c * quick + 9.1 * seed
    f = lambda i, d=0.0: (up + amp * (13 * math.sin(7.3 * (s - d) + 2.6 * i) + 6 * math.sin(3.1 * (s - d) + i + seed)), out + amp * (11 * math.sin(4.9 * (s - d) + 1.7 * i) + 5 * math.sin(2.3 * (s - d) + 2 * i)))  # noqa: E731
    a, b = (f(0), f(1)), (f(0, .12), f(1, .12))
    return dict(feelers=a, tips=tuple((x[0] - 6, x[1] - 3) for x in b))


FLAT = dict(up_=-1.15, chest=(3, 0, 0), head=(8, 0, 0), belly=(-5, 0, 0))
LOOK_UP = dict(up_=.7, pitch=11, chest=(15, 0, 0), head=(26, 0, 0), waist=(-6, 0, 0), belly=(-6, 0, 0))


# --- players ----------------------------------------------------------------------------------------------------------------
class Player:
    def __init__(self, a, path, T1, words=None, hold=None, touch=None, legs=None, seed=.1, t0=-.3, floor=False, least=None):
        """words(t): added to those of the walk. hold(t) -> (place, 0 to 1) her jaws are there. touch(t) -> [('l', place, 0 to 1)]: a feeler's tip is there. legs(t) -> {leg: ((left, up, forward), 0 to 1)}:
        a foot off the ground, her own units, as she stands. floor: nothing of her goes under the ground (for those who rear up or sit). least(t): her jaws are at least so high (they
        hold something that lies on the ground)."""
        self.a, self.path, self.words, self.hold, self.touch, self.legs, self.floor, self.least = a, path, words, hold, touch, legs, floor, least
        self.w = T.Walker(a, path, t0, T1 + .2, seed=seed)

    def pose(self, t):
        a, (x, z, h) = self.a, self.path(t)
        f, feet, kw = ahead(h), self.w.feet(t), plus(self.w.words(t), self.words(t) if self.words else None)
        if self.legs:
            for l, (o, k) in self.legs(t).items():
                if k > 0:
                    b = a.spot(l, (x, 0, z), f)
                    q = T.add(T.add(T.add(b, T.cross(UP, f), o[0] * a.u), UP, o[1] * a.u), f, o[2] * a.u)
                    feet[l] = mix(feet[l], q, k)
        pos = (x, 0.0, z)
        p = a.stand(pos, f, feet=feet, **kw)
        if self.floor:
            y = lowest(a, p)
            if y < .001:
                pos = (x, .001 - y, z)
                p = a.stand(pos, f, feet=feet, **kw)
        if self.least:
            y = self.least(t) - a.jaw(p)[1]
            if y > 0:
                pos = T.add(pos, UP, y)
                p = a.stand(pos, f, feet=feet, **kw)
        if self.hold:
            q, k = self.hold(t)
            if k > 0:
                pos = T.add(pos, T.sub(mix(a.jaw(p), q, k), a.jaw(p)))
                p = a.stand(pos, f, feet=feet, **kw)
        for s, q, k in self.touch(t) if self.touch else ():
            if k > 0:
                feel(a, p, s, q, k)
        return p


def lowest(a, p):
    """How low the lowest corner of her head, middle and back end is (world), however she lies."""
    y = 9.0
    for b in ('head', 'thorax', 'gaster_front', 'gaster_back'):
        for q in _corners(a.kind, b, tuple(tuple(c['origin']) + tuple(c['size']) for c in a.model.by[b]['cubes'][:3])):
            y = min(y, T._wo(a.world(b, q, p))[1])
    return y


@functools.lru_cache(None)
def _corners(kind, bone, boxes):
    c = max(boxes, key=lambda c: c[3] * c[4] * c[5])
    return [(c[0] + c[3] * i, c[1] + c[4] * j, c[2] + c[5] * k) for i in (0, 1) for j in (0, 1) for k in (0, 1)]


def feeler_tip(a, p, side):
    n = f'antenna_{da.SIDE[side]}_2'
    if n not in a.__dict__.setdefault('_tips', {}):
        c = min(a.model.by[n]['cubes'], key=lambda c: c['origin'][2])
        v = c.get('pivot', [0, 0, 0])
        q = (c['origin'][0] + c['size'][0] / 2, c['origin'][1] + c['size'][1] / 2, c['origin'][2])
        a._tips[n] = tuple(x + y for x, y in zip(v, T.cf.lab.turn(tuple(x - y for x, y in zip(q, v)), c.get('rotation', (0, 0, 0)))))
    return T._wo(a.world(n, a._tips[n], p))


def feel(a, p, side, goal, k=1.0):
    """Bends a feeler of the pose p so that its tip is at goal (k 0 to 1: how much of the way there)."""
    n1, n2 = (f'antenna_{da.SIDE[side]}_{i}' for i in (1, 2))
    v = [p[n1][0][0], p[n1][0][1], p[n2][0][0], p[n2][0][1]]
    v0 = list(v)

    def put(v):
        p[n1], p[n2] = ((v[0], v[1], 0), (0, 0, 0), T.ONE), ((v[2], v[3], 0), (0, 0, 0), T.ONE)
        return feeler_tip(a, p, side)
    q = put(v)
    goal = mix(q, goal, k)
    for _ in range(7):
        e = T.sub(goal, q)
        if T.length(e) < .0006:
            break
        J = []
        for i in range(4):
            w = list(v)
            w[i] += 2.0
            J.append(T.mul(T.sub(put(w), q), .5))
        M = [[sum(J[i][r] * J[i][c] for i in range(4)) + (2e-9 if r == c else 0) for c in range(3)] for r in range(3)]
        d = 1 / max(1e-30, T.dot(M[0], T.cross(M[1], M[2])))
        y = (T.dot(e, T.cross(M[1], M[2])) * d, T.dot(M[0], T.cross(e, M[2])) * d, T.dot(M[0], T.cross(M[1], e)) * d)
        for i in range(4):
            v[i] = clamp(v[i] + clamp(T.dot(J[i], y), -18, 18), v0[i] - 75, v0[i] + 75)
        q = put(v)
    put(v)
    return p


# --- jaws in something ---------------------------------------------------------------------------------------------------------
def grab(s, leg, h, high=.02, part='tarsus', angle=None):
    """The place on the skin of a leg at which one bites who looks along h and has her jaws so high: (part, k, angle)."""
    f = ahead(h)
    best = min((s.on_leg(leg, part, .02 * i, 0) + (.02 * i,) for i in range(5, 50)), key=lambda q: abs(q[0][1] - high))
    k = best[3]
    if angle is None:
        angle = max(range(-180, 180, 15), key=lambda a: -T.dot(s.on_leg(leg, part, k, a)[2], f))
    return part, k, angle


def bitten(boss, leg, g, deep=.004):
    """t -> that place, the tips of the jaws a little in the skin."""
    def f(t):
        q, _, o = boss.at(t).on_leg(leg, *g)
        return T.add(q, o, -deep)
    return f


def gnawer(c, a, q, h, tb=None, start=None, words=None, base=None, lead=None, keys=None, via=(), seed=.2, touch=None, legs=None, off=None, floor=False, more=None):
    """She holds q(t) and looks along h (a number or h(t)). tb, start: she comes from start [(x, z)] and bites at tb. lead(t): blocks her feet go before (-) or behind her body.
    off: the moment she lets go, and more(t) -> path from then on."""
    H = h if callable(h) else lambda t: h
    base = base or {}
    p = a.stand((0, 0, 0), ahead(0), **plus(dict(head=(-6, 0, 0), chest=(-3, 0, 0)), base))
    D = -a.jaw(p)[2]
    at = table(lambda t: tuple(q(t)), -1.0, c.T1 + 1.0, 60, 3)

    def held(t):
        k, d = at(t), ahead(H(t))
        m = D - (lead(t) if lead else 0)
        return k[0] - d[0] * m, k[2] - d[2] * m, H(t)
    path = held
    if tb is not None:
        x, z, hh = held(tb)
        d = ahead(hh)
        way = trail([start, *via, (x - d[0] * .05, z - d[2] * .05), (x, z)], keys or [(-1.0, -.5), (tb, 1.0)])

        def path(t):  # noqa: F811
            if t > tb + .25:
                return held(t)
            u, v, k = way(t), held(t), ease(t, tb - .45, tb + .2)
            return mix(u[0], v[0], k), mix(u[1], v[1], k), mix(T.turn_to(v[2], u[2]), v[2], k)
    if off is not None:
        inner = path

        def path(t):  # noqa: F811
            if t < off - .1:
                return inner(t)
            u, v, k = inner(min(t, off + .4)), more(t), ease(t, off - .1, off + .4)
            return mix(u[0], v[0], k), mix(u[1], v[1], k), mix(u[2], T.turn_to(u[2], v[2]), k)

    def hold(t):
        k = 1.0 if tb is None else ease(t, tb - .09, tb + .03)
        if off is not None:
            k *= 1 - ease(t, off - .02, off + .12)
        return q(t), k

    def word(t):
        k = 1.0 if tb is None else ease(t, tb - .35, tb)
        if off is not None:
            k *= 1 - ease(t, off, off + .3)
        j = 14.0
        if tb is not None:
            j = track(t, [(tb - .6, 4), (tb - .12, 36), (tb - .02, 36), (tb + .05, 13)])
        if off is not None:
            j += 14 * pulse(t, off - .04, .06, .5)
        return plus(times(base, k), dict(jaws=j), words(t) if words else None)
    pl = Player(a, path, c.T1, words=word, hold=hold, seed=seed, touch=touch, legs=legs, floor=floor)
    c.add(a, pl.pose)
    return pl


def tugging(seed, rate=1.0, k=1.0, pull=None):
    """The words of one who tugs without a break: hunched up near it, then all her weight back; no two pulls alike."""
    def f(t):
        s = rate * t * 2.1 + 3.7 * seed + .5 * noise(t, seed)
        u = s % 1.0
        w = (smooth(u / .22) * (1 - smooth((u - .5) / .5))) * (.6 + .4 * math.sin(2.1 * math.floor(s) + seed)) * k
        if pull:
            w = pull(t, w)
        sh = math.sin(2 * math.pi * 9 * t + seed) * w
        side = math.sin(1.7 * math.floor(s) + 2 * seed) * smooth(u / .3) * (1 - smooth((u - .4) / .6)) * k
        return plus(dict(pitch=-7 + 15 * w + .8 * sh, up_=.5 - 1.0 * w, chest=(6 - 3 * w, 4 * side, 0), head=(2 - 8 * w, 9 * side, 5 * side), waist=(0, -5 * side, 0), belly=(9 - 12 * w, -9 * side, 0), roll=3 * side),
                    fee(t, seed, 22, 28, .7))
    return f


# --- in the air ------------------------------------------------------------------------------------------------------------------
def loose(a, pos, f, up, t, seed=0.0, k=1.0, curl=0.0, wide=1.0):
    """Six feet with nothing under them: they feel for a hold, each in its own time."""
    left = T.cross(up, f)
    out = {}
    for i, (l, (x, g)) in enumerate(a.home.items()):
        s = 7.0 * t + 2.1 * i + 5 * seed
        o = (x * (.92 - .25 * curl), 1.2 + wide * k * 1.6 * math.sin(s) + 1.0 * curl, g * (.92 - .2 * curl) + wide * k * 2.0 * math.cos(s * .93))
        out[l] = T.add(T.add(T.add(pos, left, o[0] * a.u), up, o[1] * a.u), f, o[2] * a.u)
    return out


class Flyer:
    """pre: how she stood. Thrown at th with speed v, turning `turns` times round axis; a whole number: down on her feet and off along `run`; a half more: on her back, kicks, rolls over, then off. hurt: 'stagger' (she stands
        swaying before she goes) or a leg ('l2'), that she drags from then on."""

    def __init__(self, c, pre, th, v, turns, axis, run, pace=.42, seed=.3, hurt=None):
        a = self.a = pre.a
        self.pre, self.th, self.v, self.turns, self.seed = pre, th, v, turns, seed
        x, z, self.h = pre.path(th)
        self.p, self.axis = (x, 0.0, z), T.unit(axis)
        self.T = 2 * v[1] / (9.8 * .55)
        self.down = th + self.T
        self.back = abs(turns % 1 - .5) < .01
        self.up_at = self.down + (.62 if self.back else .10) + (.45 if hurt == 'stagger' else .12 if hurt else 0)       # she is on her feet, and goes
        if hurt and hurt != 'stagger':
            pace *= .62
        q = T.thrown(self.p, v, self.T)
        self.at = (q[0] + v[0] * .035, 0.0, q[2] + v[2] * .035)        # (she slides a hand's breadth)
        P = [(self.at[0], self.at[2])] + [(self.at[0] + dx, self.at[2] + dz) for dx, dz in run]
        w = trail(P, [(self.up_at, 0.0), (self.up_at + .35, .10), (c.T1 + 1.5, 1.0)])
        n = pace * (c.T1 + 1.5 - self.up_at) / w.long
        w = trail(P, [(self.up_at, 0.0), (self.up_at + .3, .06 * n), (c.T1 + 1.5, n)])
        h0 = self.h

        def path(t):
            X, Z, H = w(t)
            k = ease(t, self.up_at - .05, self.up_at + .35)
            return X, Z, mix(h0, T.turn_to(h0, H), k)

        def words(t):
            k = ease(t, self.down, self.down + .12)
            w = plus(times(FLAT, .9 * pulse(t, self.down - .02, .05, .4)), dict(jaws=10, head=(4, 0, 0)))
            if hurt == 'stagger':                   # the ground goes round
                q = k * (1 - ease(t, self.up_at, self.up_at + .5))
                w = plus(w, dict(roll=11 * q * math.sin(9.5 * t + seed), pitch=4 * q * math.sin(7 * t), head=(9 * q, 18 * q * math.sin(9.5 * t + seed - .9), 9 * q * math.sin(8 * t)), belly=(-6 * q, 10 * q * math.sin(9.5 * t - 1.4), 0), slide=(1.1 * q * math.sin(9.5 * t + seed - .3), 0)))
            elif hurt:                              # she goes down on that side with every other step
                x, z, _ = path(t)
                b = math.sin(2 * math.pi * math.dist((x, z), P[0]) / .075)
                w = plus(w, dict(roll=(5 + 5 * b) * k * (-1 if hurt[0] == 'l' else 1), up_=-.35 * k + .25 * b * k, head=(6 * k, 0, 0)))
            return w

        def legs(t):
            k = ease(t, self.down + .05, self.down + .2)
            return {hurt: (((-.5 if hurt[0] == 'l' else .5), 1.6 + .5 * math.sin(11 * t), -.8), k)}
        self.run = Player(a, path, c.T1, seed=seed, t0=self.down - .2, words=words, legs=legs if hurt and hurt != 'stagger' else None)
        c.add(a, self.pose)

    def pose(self, t):
        a, u = self.a, self.a.u
        if t <= self.th:
            return self.pre.pose(t)
        s = t - self.th
        f0 = ahead(self.h)
        k = clamp(s / self.T)
        ang = 360 * self.turns * (k + .035 * math.sin(2 * math.pi * k))
        if t > self.down:
            if not self.back or t >= self.down + .62:
                return self.run.pose(t)
            ang += 180 * smooth((t - self.down - .40) / .22) * (1 if self.turns > 0 else -1)
        f, up = T.about(f0, self.axis, ang), T.about(UP, self.axis, ang)
        hi = mix(1.45, 2.5, (1 + up[1]) / 2)        # her middle over the ground: less on her back
        q = T.thrown(self.p, self.v, s) if t < self.down else mix(T.thrown(self.p, self.v, self.T), self.at, 1 - (1 - clamp((t - self.down) / .14)) ** 2)
        C = (q[0], q[1] + (hi + (1.6 * math.sin(math.pi * clamp((t - self.down - .40) / .22)) if t > self.down else 0)) * u, q[2])
        pos = T.add(C, up, -2.5 * u)
        feet = loose(a, pos, f, up, t * (1.9 if t < self.down else 2.2), self.seed, 1.0, .3, wide=1.35)
        feet = {l: (q[0], max(q[1], .008), q[2]) for l, q in feet.items()}
        g = smooth(1 - s / .09)
        if g > 0:
            old = self.pre.w.feet(self.th)
            feet = {l: mix(feet[l], old[l], g) for l in SIX}
        g = smooth((t - (self.down if not self.back else self.down + .62) + .10) / .10)
        if g > 0:
            new = self.run.w.feet(max(t, self.up_at))
            feet = {l: mix(feet[l], new[l], g) for l in SIX}
        n = lambda i: math.sin(8.3 * t + 2 * i + 9 * self.seed)  # noqa: E731
        kw = dict(jaws=22 + 8 * n(1), head=(16 * n(0), 18 * n(1), 0), chest=(7 * n(2), 7 * n(3), 0), waist=(-9 * n(0), 8 * n(4), 0), belly=(-16 + 16 * n(5), 16 * n(6), 0), **fee(t, self.seed, 30, 34, 1.2))
        p = a.stand(pos, f, up, feet=feet, **kw)
        if t > self.down:                           # nothing of her in the ground
            y = lowest(a, p)
            if y < .013:
                p = a.stand(T.add(pos, (0, .013 - y, 0)), f, up, feet=feet, **kw)
        return p


def near_line(p, a, b):
    """The point of the line from a to b that is nearest to p."""
    u = T.sub(b, a)
    return T.add(a, u, clamp(T.dot(T.sub(p, a), u) / max(1e-9, T.dot(u, u))))


class Hung:
    """She hangs by her jaws alone at q(t); the rest of her is a weight on a stiff neck: it lags, swings on, drops. out(t): out of the skin there (she does not go through it). d0: the way from her jaws to
    her middle when it begins at t0. floor (a height, or t -> height): her middle stays over it, and it brakes her. beside(t): lines of points, legs that she does not swing into."""

    def __init__(self, a, q, out, t0, t1, d0, up0=UP, g=6.5, drag=1.3, floor=None, beside=None, brake=9.0):
        self.a, self.q, self.t0, self.n = a, q, t0, round((t1 - t0) * 240)
        Q, O = table(lambda t: tuple(q(t)), t0 - .1, t1 + .1, 120), table(lambda t: tuple(out(t)), t0 - .1, t1 + .1, 120)
        self.R = R = a.long * .47
        fl = floor if callable(floor) else (lambda t: floor)
        E = table(lambda t: tuple(c for L in beside(t) for q in L for c in q), t0 - .1, t1 + .1, 60) if beside else None
        per = len(beside(t0)[0]) if beside else 0
        p0 = Q(t0)
        x, v, dt = T.add(p0, T.unit(d0), R), T.mul(T.sub(Q(t0 + .02), Q(t0 - .02)), 25), 1 / 240
        self.D, self.U, up = [], [], up0
        for i in range(self.n + 2):
            t = t0 + i * dt
            p, o = Q(t), T.unit(O(t))
            v = T.add(T.mul(v, 1 - drag * dt), (0, -g, 0), dt)
            y = T.add(x, v, dt)
            d = T.unit(T.sub(y, p))
            k = T.dot(d, o)
            if k < .34:                             # (her head has some thickness)
                d = T.unit(T.add(T.sub(d, T.mul(o, k)), o, .36))
            if E:
                N = E(t)
                N = [N[j:j + 3] for j in range(0, len(N), 3)]
                for far in (.7, 1.25, 1.9):         # her middle and her back end keep off the other legs
                    b = T.add(p, d, R * far)
                    c = min((near_line(b, N[j], N[j + 1]) for j in range(len(N) - 1) if (j + 1) % per), key=lambda c: math.dist(b, c))
                    m = math.dist(b, c)
                    if m < .055:
                        d = T.unit(T.add(d, T.mul(T.sub(b, c), 1 / max(m, 1e-6)), (.055 - m) / (R * far)))
            if floor is not None and p[1] + d[1] * R < fl(t):
                v = T.mul(v, 1 - brake * dt)
                e = clamp((fl(t) - p[1]) / R, -.95, .95)
                w = T.unit((d[0], 0, d[2]))
                d = (w[0] * math.sqrt(1 - e * e), e, w[2] * math.sqrt(1 - e * e))
            y = T.add(p, d, R)
            v, x = T.mul(T.sub(y, x), 1 / dt), y
            f = T.mul(d, -1)
            up = T.unit(T.sub(up, T.mul(f, T.dot(up, f))))
            self.D.append(d)
            self.U.append(up)

    def way(self, t):
        x = clamp((t - self.t0) * 240, 0, self.n)
        i = int(x)
        return T.unit(mix(self.D[i], self.D[i + 1], x - i)), T.unit(mix(self.U[i], self.U[i + 1], x - i))

    def words(self, t, seed=.4):
        d, up = self.way(t)
        e, _ = self.way(t - .07)
        f = T.mul(d, -1)
        left = T.cross(up, f)
        dv = T.sub(e, d)                            # where her middle was: her back end is still there
        b, y = clamp(-70 * T.dot(dv, up), -30, 30), clamp(-70 * T.dot(dv, left), -30, 30)
        return plus(dict(jaws=12, head=(-.35 * b, -.35 * y, 0), chest=(-.2 * b, -.2 * y, 0), waist=(.6 * b - 6, .6 * y, 0), belly=(b - 12, y, 0)), fee(t, seed, 34, 34, 1.0))

    def pose(self, t, feet=None, k=1.0, seed=.4, curl=.3, **more):
        """feet, k: feet of before that are still held (k 0) and are let go (1)."""
        d, up = self.way(t)
        f = T.mul(d, -1)
        w = plus(self.words(t, seed), more)
        a = self.a
        a.bite(self.q(t), f, up, **w)
        pos = a.frame[0]
        L = {l: (q[0], max(q[1], .009), q[2]) for l, q in loose(a, pos, f, up, .8 * t, seed, .9, curl).items()}         # (what trails in the air does not scrape)
        if feet and k < 1:
            L = {l: mix(feet[l], L[l], k) for l in SIX}
        return a.bite(self.q(t), f, up, feet=L, **w)


# --- on the skin of a leg -----------------------------------------------------------------------------------------------------------
def clinging(a, s, leg, part, k, angle, down=False, turn=0.0, grip=1.0, t=0.0, seed=0.0, lift=0.0, **words):
    """All six feet on a leg (or a piece of the spider); grip 0: her feet have lost it."""
    q, al, out = s.on_leg(leg, part, k, angle, lift)
    fwd = T.about(T.mul(al, 1 if down else -1), out, turn)
    far = math.dist(s.on_leg(leg, part, 0, 0)[0], s.on_leg(leg, part, 1, 0)[0])
    left = T.cross(out, fwd)
    way = 1 if T.dot(T.sub(s.on_leg(leg, part, k, angle + 50)[0], q), left) > 0 else -1
    feet = {}
    for f, (l, g) in a.home.items():
        p = T.add(q, fwd, g * a.u)
        feet[f] = s.on_leg(leg, part, k + T.dot(T.sub(p, q), al) / far, angle + way * (78 if l > 0 else -78))[0]
    if grip < 1:
        L = loose(a, q, fwd, out, t, seed)
        feet = {f: mix(L[f], feet[f], grip) for f in SIX}
    return a.stand(q, fwd, out, feet=feet, **{**dict(head=(-18, 0, 0), jaws=14), **words})


# --- the places all shots agree on ---------------------------------------------------------------------------------------------------
@functools.lru_cache(None)
def sitting():
    """The spider as it sits: for places, before it moves."""
    s = T.Spider()
    s.set(s.pose(h=B.H, palps=((4, 0, 0), (0, 4, 0))))
    return s


def palp_tip(s, side='r'):
    """The tip of one of its feelers."""
    w, b = (1 if side == 'l' else -1), f'pedipalp_{side}2'
    c = max((c for c in s.model.by[b]['cubes'] if 'rotation' not in c), key=lambda c: w * (c['origin'][0] + (c['size'][0] if w > 0 else 0)))
    return s.point(b, (c['origin'][0] + (c['size'][0] if w > 0 else 0), c['origin'][1] + c['size'][1] / 2, c['origin'][2] + c['size'][2] / 2))


def first_foot():
    """Where the young one stands when she feels the foot r1 for the first time: (x, z, heading)."""
    p = sitting().tip('r1')
    return p[0] + .087, p[2] + .018, 274.0


def second_foot():
    """... and before the next one: its feeler, that hangs down beside."""
    q = palp_tip(sitting())
    h = 32.0
    d = ahead(h)
    return q[0] - d[0] * .087, q[2] - d[2] * .087, h


def below_face():
    """Where she stands and looks up, alone."""
    return .098, .432, 348.0


# those who came up behind her: they stand there when it rears up, and when it strikes
FRONT = {'a': ('small', .545, .06, 282), 'b': ('small', .672, .085, 279), 'c': ('medium', .74, .24, 281), 'd': ('small', .53, .52, 296), 'e': ('small', .70, .42, 284),
         'f': ('small', -.17, .62, 12), 'g': ('medium', -.42, .60, 38), 'i': ('small', -.32, .78, 24), 'j': ('medium', .60, .68, 312), 'k': ('small', .44, .64, 310), 'm': ('small', .88, .08, 276)}


# === the shots =========================================================================================================================
@shot
def stream(c, boss):
    # the young one: runs in .2, stops 1.45, feelers up, looks back to the river 1.75-2.25, off again 2.5, out by 3.8. The broken one walks beside, heavily
    keys = [(-1.0, -.62), (0.0, -.12), (1.1, .42), (1.45, .485), (2.42, .49), (2.62, .53), (3.0, .66), (4.0, 1.12), (5.0, 1.62)]
    y = trail([(2.44, 1.10), (2.18, 1.065), (1.93, 1.085), (1.62, 1.06), (1.36, 1.09)], keys, turn=lambda t: 34 * ease(t, 1.62, 1.85) * (1 - ease(t, 2.25, 2.55)))

    def words(t):
        up, look = ease(t, 1.35, 1.6) * (1 - ease(t, 2.35, 2.6)), ease(t, 1.68, 1.9) * (1 - ease(t, 2.22, 2.45))
        go = pulse(t, 2.44, .10, .25)
        return plus(times(LOOK_UP, .75 * up - .1 * look), dict(chest=(0, -12 * look, 0), head=(0, -26 * look, 5 * look), up_=-.8 * go, belly=(6 * go, 0, 0), jaws=3),
                    fee(t, .3, mix(-10, 34, up), mix(8, 20, up), .8, 1.3))
    c.go(c.bug('small', 'young'), y, words=words, seed=.3)
    b = trail([(2.66, .69), (2.2, .705), (1.72, .69), (1.3, .70)], [(-1, -.16), (0, .0), (2.0, .33), (4.0, .68), (5.0, .85)])
    c.go(c.bug('soldier', 'broken'), b, words=lambda t: plus(dict(jaws=16 + 4 * noise(t, 3), head=(2 + 3 * noise(.8 * t, 1), 9 * noise(.7 * t, 2) + 10 * pulse(t, 1.7, .5, .8), 0))), seed=.7)
    r = T.dice(5)
    lanes = ((.44, .375, 'sss', 5), (.345, .29, 'smsm', 9), (.20, .33, 'msms', 9), (.07, .285, 'mmsm', 9), (-.07, .315, 'smms', 9), (-.21, .28, 'mmsm', 8), (-.35, .30, 'smmm', 7))
    for n, (z, v, kinds, many) in enumerate(lanes):
        x = .95 + .25 * r()
        gap = (4.55 - x) / many
        for i in range(many):
            k = {'s': 'small', 'm': 'medium'}[kinds[i % len(kinds)]]
            xx = x + gap * (i + .30 * (r() - .5))
            sd = r()
            c.go(k, steady(xx, z + .02 * (r() - .5), 270, v, .011, sd), seed=sd, words=lambda t, sd=sd: dict(jaws=5, head=(3 * noise(t, sd * 9), 8 * noise(.8 * t, sd * 7), 0)))
    # two quick ones who go round everybody, and three on their own nearer to us
    c.go('small', trail([(2.95, .56), (2.45, .555), (2.2, .52), (1.7, .55), (1.0, .57)], [(-1, -.22), (0, 0), (4, .98), (5, 1.2)]), seed=.9)
    c.go('small', trail([(3.5, .56), (2.9, .54), (2.5, .57), (2.0, .54), (1.4, .56)], [(-1, -.2), (0, 0), (4, .86), (5, 1.08)]), seed=.15)
    c.go('small', trail([(1.72, .93), (1.4, .90), (.9, .95)], [(-1, -.4), (0, 0), (1.0, .42), (2, .9), (5, 2)]), seed=.55)


@shot
def stick(c, boss):
    # walks up, slower and slower; r1: right feeler 1.00, left 1.20, right 1.38; goes round it; the next one: left 2.02, right 2.20, left 2.36; stops dead 2.44; lifts her head 2.65-4.3.
    # and comes back a step 2.65-3.35 to where one sees her alone under its face. Far back at the right edge one comes 3.9, stops dead 4.5, and gets a push from the next one 4.72; from 4.9 only feelers, from 5.4 nothing
    x1, z1, h1 = first_foot()
    x2, z2, h2 = second_foot()
    s = sitting()
    path_ = trail([(x1 + .34, z1 + .035), (x1 + .16, z1 + .012), (x1, z1)], [(-.8, -.30), (0, .10), (.6, .80), (.95, 1.0), (9, 1.0)])

    def path(t):
        x, z, h = path_(t)
        k, b = ease(t, 1.44, 1.92), ease(t, 2.62, 3.40)
        x3, z3, h3 = below_face()
        return mix(mix(x, x2, k), x3, b), mix(mix(z, z2, k), z3, b), mix(mix(T.turn_to(h1, h), T.turn_to(h1, h2), ease(t, 1.50, 1.96)), T.turn_to(T.turn_to(h1, h2), h3), b)
    foot, palp = s.tip('r1'), palp_tip(s)
    calm = lambda t: t if t < 4.7 else 4.7 + .28 * (1 - (1 - clamp((t - 4.7) / .7)) ** 2.5)  # noqa: E731

    def words(t):
        up = ease(t, 2.62, 4.3)
        chest = ease(t, 2.9, 4.45)
        duck = pulse(t, 2.42, .07, .30)
        br = .8 * math.sin(2 * math.pi * .8 * t) * ease(t, 2.4, 2.8) * (1 - ease(t, 4.4, 5.3))
        w = plus(dict(up_=-.35 * duck + .75 * chest + .10 * br, pitch=11 * chest, chest=(15 * chest + br, 0, 0), head=(27 * up + 5 * pulse(t, .6, .3, .5), 6 * up, 0), waist=(-6 * chest, 0, 0), belly=(-7 * chest - br, 0, 0), jaws=3 + 5 * up))
        k = ease(t, 2.4, 2.6)
        f, g = fee(calm(t), .3, 4, 8, .55), fee(calm(t), .3, 40, 22, .30, .7)
        return plus(w, {n: mix2(f[n], g[n], k * smooth((t - 2.5) / 1.6)) for n in f})

    def touch(t):
        """Tap, tap: the tip comes, is there for a moment, and springs back."""
        def tap(a):
            return pulse(t, a - .10, .10, .12)
        A, D = T.add(foot, (.0125, .012, .006)), T.add(foot, (.010, .020, -.008))
        o = T.unit(T.sub((x2, 0, z2), (palp[0], 0, palp[2])))
        P, Q = T.add(palp, T.add(T.mul(o, .011), (0, .004, 0))), T.add(palp, T.add(T.mul(o, .011), (0, .015, 0)))
        w = T.right(h2)
        return [('r', A, tap(1.0) + tap(1.38)), ('l', D, tap(1.20)), ('l', T.add(P, w, -.004), tap(2.02) + tap(2.36)), ('r', T.add(Q, w, .004), tap(2.20))]
    c.go(c.bug('small', 'young'), path, words=words, touch=touch, seed=.35)

    def comer(k, frm, keys, at, turn=None, bump=None):
        kind, x, z, h = FRONT[k]
        d = ahead(h)
        p = trail([frm, (x - d[0] * .1, z - d[2] * .1), (x, z)], keys, turn)
        sd = ord(k) * .137

        def w(t):
            u = ease(t, at + .05, at + .9)
            o = plus(times(LOOK_UP, .85 * u), fee(calm(t), sd, mix(-8, 32, u), mix(10, 24, u), mix(1, .4, u)), dict(jaws=5))
            return plus(o, bump(t)) if bump else o
        c.go(c.bug(kind, 'h.' + k), p, words=w, seed=sd)
    comer('a', (1.05, .16), [(3.0, -.35), (4.1, .72), (4.38, .97), (4.5, 1.0), (4.72, 1.0), (4.80, 1.045), (9, 1.045)], 4.3, bump=lambda t: dict(pitch=-7 * pulse(t, 4.70, .06, .3), head=(-14 * pulse(t, 4.72, .07, .3), 0, 0), belly=(-14 * pulse(t, 4.70, .05, .25), 0, 0)))
    comer('b', (1.45, .10), [(3.0, -.2), (4.3, .78), (4.72, 1.02), (4.86, .99), (9, .985)], 4.7, bump=lambda t: dict(head=(-20 * pulse(t, 4.70, .05, .25), 0, 0)))


def mix2(a, b, k):
    return tuple(mix(x, y, k) for x, y in zip(a, b))


@shot
def rear(c, boss):
    # .08-.3 everybody flat; d tips over backwards .22, is on her feet again 1.5; while it hisses they creep backwards, in little starts; in the last second the young one turns round
    x2, z2, h2 = below_face()
    px, pz, ph = under(boss)
    e = c.T1

    def path(t):
        k = ease(t, .55, 2.7)
        x, z = mix(x2, x2 + .012, k), mix(z2, z2 + .055, k)
        g = ease(t, e - 1.15, e)
        return mix(x, px - .012, g), mix(z, pz, g), mix(h2, T.turn_to(h2, ph), ease(t, e - 1.2, e - .1))

    def words(t):
        k = ease(t, .10, .24)
        start = pulse(t, .08, .07, .25)
        return plus(times(LOOK_UP, 1 - k), times(FLAT, 1.0 * k), dict(head=(9 * k * (1 - ease(t, e - 1.2, e - .7)), 0, 0), jaws=3 + 9 * k, slide=(0, -1.2 * start)), fee(t, .3, mix(40, 24, k), mix(22, 58, k), .5 + .5 * pulse(t, e - 1.4, .4, 1), 1.2))
    c.go(c.bug('small', 'young'), path, words=words, seed=.35)
    for n, (k, (kind, x, z, h)) in enumerate(FRONT.items()):
        sd, d = ord(k) * .137, ahead(h)
        t0 = .06 + .16 * ((n * .618) % 1)
        away = .07 + .05 * ((n * .37) % 1)
        steps = lambda t, sd=sd: ease(t, .9, 4.9) + .045 * math.sin(2 * math.pi * (1.1 * t + sd)) * ease(t, 1, 1.5)  # noqa: E731

        def back(t, x=x, z=z, h=h, d=d, away=away, steps=steps, sd=sd):
            s = away * steps(t)
            return x - d[0] * s, z - d[2] * s, h + 5 * noise(.7 * t, sd * 9)

        def w(t, t0=t0, sd=sd):
            q = ease(t, t0, t0 + .13)
            return plus(times(LOOK_UP, .85 * (1 - q)), times(FLAT, (1.0 + .12 * noise(2 * t, sd)) * q), dict(head=(8 * q, 0, 0), jaws=5 + 14 * q, slide=(0, -1.0 * pulse(t, t0, .08, .3))), fee(t, sd, mix(30, 14, q), mix(24, 56, q), .5, 1.1))
        p = Player(c.bug(kind, 'h.' + k), back, c.T1, words=w, seed=sd)
        if k == 'd':
            c.add(p.a, tipped(p, .20, 1.45))
        else:
            c.add(p.a, p.pose)


def tipped(pl, a, b):
    """She rears up so fast that she goes over backwards at a, lies on her back, kicks, and rolls onto her feet by b."""
    def pose(t):
        if t <= a or t >= b:
            return pl.pose(t)
        x, z, h = pl.path(t)
        f0, bug = ahead(h), pl.a
        side = T.cross(f0, UP)
        over = 165 * smooth((t - a) / .34) ** 1.2 + 15 * smooth((t - a - .3) / .2)            # nose up and over
        roll = 180 * smooth((t - b + .30) / .28)                                            # and round her own length onto her feet
        turn = -180 * smooth((t - b + .30) / .28)
        f, up = T.about(f0, side, over), T.about(UP, side, over)
        f, up = T.about(T.about(f, f, roll), UP, turn), T.about(T.about(up, f, roll), UP, turn)
        hi = mix(1.5, 2.5, (1 + up[1]) / 2) + 2.2 * math.sin(math.pi * clamp((t - a) / .36)) + 1.4 * math.sin(math.pi * clamp((t - b + .30) / .28))
        k = smooth((t - a) / .45) * (1 - smooth((t - b + .3) / .28))
        C = (x - f0[0] * .055 * k, hi * bug.u, z - f0[2] * .055 * k)
        pos = T.add(C, up, -2.5 * bug.u)
        feet = loose(bug, pos, f, up, 1.8 * t, .4, 1.5, .3)
        g = max(1 - smooth((t - a) / .12), smooth((t - b + .10) / .10))
        if g > 0:
            old = pl.w.feet(t)
            feet = {l: mix(feet[l], old[l], g) for l in SIX}
        n = lambda i: math.sin(9 * t + 2 * i)  # noqa: E731
        return bug.stand(pos, f, up, feet=feet, jaws=24, head=(14 * n(0) * (1 - g), 12 * n(1) * (1 - g), 0), belly=(-14 * (1 - g) + 9 * n(2) * (1 - g), 10 * n(3) * (1 - g), 0), **fee(t, .4, 30, 40, 1.2))
    return pose


def under(boss):
    """Where the young one lies under r1: its tip is on her back end, that lies flat under it, and she looks to the right."""
    p = _pin()
    h = 98.0
    d = ahead(h)
    return p[0] + d[0] * .045, p[2] + d[2] * .045, h


@functools.lru_cache(None)
def _pin():
    q = sitting().stand_at('r1', (0, 0), B.H)
    return (q[0], .009, q[2])


PRESSED = dict(up_=-1.0, pitch=2, chest=(4, 0, 0))


@shot
def strike(c, boss):
    # at `hit` ten fly, land .5 to .8 later: some on their backs (they roll over), two stagger, one limps off; all run to the right; the young one is on the point of running and is under r1
    hit = when(lambda t: boss.at(t).tip('r1')[1] < .034, 0, .6)
    px, pz, ph = under(boss)

    def y(t):
        k = clamp((t + .3) / (hit + .3))
        return px - .012 * (1 - k), pz, ph

    def words(t):
        k = ease(t, hit - .02, hit + .04)
        s = pulse(t, hit, .05, .30)
        return lying(plus(times(FLAT, 1 - k), times(PRESSED, k), dict(head=(26 * s + 6 * k, -12 * k, 0), chest=(10 * s, 0, 0), jaws=12 + 26 * s), fee(t, .3, 24 + 20 * s, 50, .8, 1.6)), k)

    def legs(t):
        k = ease(t, hit, hit + .05)
        r = row(t, .8)
        s = pulse(t, hit, .05, .35)
        return {l: ((r[l][0] + (2 if l[0] == 'l' else -2) * s, r[l][1] + 2.2 * s, r[l][2]), k) for l in SIX}
    c.go(c.bug('small', 'young'), y, words=words, legs=legs, seed=.35)
    # who flies: (speed right, up, to us), turns, axis (right, up, to us), then off
    F = {'a': ((.12, 2.00, .10), 1.0, (.5, .2, 1), None), 'b': ((-.16, 1.72, -.10), 1.5, None, None), 'd': ((-.14, 2.12, -.12), -1.0, (1, .3, .4), 'stagger'), 'k': ((.10, 1.45, -.10), 1.0, (.8, .1, -.7), 'l2'), 'f': ((.06, 1.95, -.22), 1.5, None, None),
         'i': ((.52, 1.70, -.20), 1.0, (-.6, .3, 1), 'stagger'), 'g': ((.62, 1.45, -.06), -1.5, None, None), 'c': ((-.20, 1.62, .02), 1.5, None, None), 'j': ((-.02, 1.25, -.24), 1.0, (.2, .2, 1), None), 'm': ((-.22, 1.85, .06), -2.0, (.3, .2, -1), None)}
    for n, (k, (kind, x, z, h)) in enumerate(FRONT.items()):
        sd, d = ord(k) * .137, ahead(h)
        away = .07 + .05 * ((n * .37) % 1)
        x, z = x - d[0] * away, z - d[2] * away
        a = c.bug(kind, 'h.' + k)
        fl = lambda t, sd=sd: plus(times(FLAT, 1), dict(head=(8, 0, 0), jaws=19), fee(t, sd, 14, 56, .6, 1.2))  # noqa: E731
        if k in F:
            v, tu, ax, hurt = F[k]
            p = Player(a, lambda t, x=x, z=z, h=h: (x, z, h), c.T1, words=fl, seed=sd)
            ax = ax or ahead(h)
            Flyer(c, p, hit + .015 + .10 * math.hypot(x, z - .43), v, tu, ax, ((.12, .02 + .05 * math.sin(n)), (.5, .10 * math.sin(2 * n)), (1.4, .1)), .40 + .08 * math.sin(3 * n), sd, hurt)
        else:
            flee(c, a, x, z, h, hit + .08 + .05 * (n % 3), .46, sd, fl)
    r = T.dice(8)
    for i, (kind, x, z, h) in enumerate((('small', .92, .56, 292), ('small', 1.00, .06, 270), ('medium', .98, .40, 286), ('small', .80, .70, 300), ('medium', 1.16, .22, 275), ('small', .84, .06, 268))):
        flee(c, c.bug(kind, f'h.w{i}'), x, z, h, hit + .10 + .16 * r(), .42 + .1 * r(), r(), lambda t, i=i: plus(times(FLAT, 1), dict(jaws=14), fee(t, i * .3, 14, 50, .6)))
    e, cr = r, []
    q = _pin()
    f = [boss.at(hit + .1).fang(s) for s in 'lr'] if boss.at(0) else [(0, 0, .3)] * 2
    l1 = boss.at(hit + .1).tip('l1') if boss.at(0) else (.3, 0, .3)
    for i in range(34):
        o = (q, l1, *f)[i % 4]
        w = 2 * math.pi * e()
        s = .05 + .5 * e()
        crumbling(c, f'dust{i}', (o[0] + .02 * math.cos(w), 0, o[2] + .02 * math.sin(w)), (s * math.cos(w), .5 + 1.5 * e(), s * math.sin(w)), hit + .01 + .02 * e(), .4 + .7 * e(), i)


def crumbling(c, label, p, v, t0, k, seed):
    """A crumb that jumps up at t0, falls, hops once and lies."""
    a = T.crumb(label, (138, 116, 102))
    g = 9.8 * .55
    T0 = 2 * v[1] / g
    v2, p2 = (v[0] * .4, v[1] * .25, v[2] * .4), T.add(p, (v[0], 0, v[2]), T0)
    T2 = 2 * v2[1] / g

    def f(t):
        s = t - t0
        if s < 0:                                   # (not there yet: far under the ground)
            return a.put((p[0], -40.0, p[2]))
        q = T.thrown(p, v, s) if s < T0 else T.thrown(p2, v2, min(s - T0, T2))
        n = min(s, T0 + T2)
        return a.put((q[0], max(0, q[1]) + .007 * k, q[2]), ahead(40 * seed + 300 * n), T.about(UP, (math.cos(seed), 0, math.sin(seed)), 420 * n * (1 if seed % 2 else -1) if s < T0 + T2 else 90 * round(420 * n / 90)), k)
    c.add(a, f)


def flee(c, a, x, z, h, t0, pace, seed, before, to=(1.0, .05)):
    """She stands (words `before`), turns on the spot, and runs to the right."""
    P = [(x, z), (x + .10, z + .02), (x + to[0], z + to[1])]
    w = trail(P, [(t0, 0), (t0 + .30, .05), (t0 + 3, pace * 2.8 / (to[0] + .1))])
    end = lambda t: w(t)[2]  # noqa: E731
    s = 1 if seed % .2 > .1 else -1

    def path(t):
        X, Z, _ = w(t)
        H = h + ((end(t) - h) % 360 if s > 0 else -((h - end(t)) % 360)) * ease(t, t0 - .02, t0 + .30)
        return X, Z, H
    k = lambda t: ease(t, t0, t0 + .25)  # noqa: E731
    return c.go(a, path, words=lambda t: plus(times(before(t), 1 - k(t)), dict(up_=-.4 * k(t), jaws=6 * k(t), head=(5 * k(t), 0, 0)), {n: before(t)[n] for n in ('feelers', 'tips')} if k(t) < .5 else None), seed=seed)


def lying(w, k=1.0):
    """The words w, and her waist and belly so bent that her back end lies flat on the ground, whatever the front of her does (k 0 to 1)."""
    P = math.radians(w.get('pitch', 0))
    a = clamp((w.get('up_', 0) + 1.38 - 1.83 * math.sin(P)) / 1.79, -.2, .62)
    A, W, V = math.degrees(a), w.get('waist', (0, 0, 0)), w.get('belly', (0, 0, 0))
    return {**w, 'waist': (mix(W[0], A - math.degrees(P), k), W[1] * (1 - k), 0), 'belly': (mix(V[0], -A, k), V[1] * (1 - k), 0)}


def row(t, k=1.0, rate=2.6):
    """Six legs that row and get no hold: forward through the air, back over the ground. {leg: (left, up, forward)} her own units."""
    out = {}
    for l, off in T.TRIPOD.items():
        u = (rate * t + off + (.07 if l[1] == '3' else 0)) % 1.0
        g, y = (mix(1.9, -1.9, u / .55), 0.0) if u < .55 else (mix(-1.9, 1.9, smooth((u - .55) / .45)), 1.7 * math.sin(math.pi * (u - .55) / .45))
        if l[1] == '3':
            g *= .5
        out[l] = (0.0, y * k, g * k)
    return out


@shot
def pinned(c, boss):
    # rows .0-.95, stops, sinks down; breathes; looks round and up at it 1.35-2.0; gathers herself, one more push with all legs 2.12-2.55; lies; the foot goes 2.88; she does not get it; a feeler; 3.42 off
    free = when(lambda t: boss.at(t).tip('r1')[1] > boss.at(1.0).tip('r1')[1] + .012, 2.0, 4.3) if boss.at(0) else 2.9
    px, pz, ph = under(boss)
    off = free + .50
    rest = boss.at(1.0).tip('r1') if boss.at(0) else (px, .02, pz)
    way = trail([(px, pz), (px + .09, pz + .004), (px + .5, pz - .05), (px + 1.2, pz - .06)], [(off, 0), (off + .16, .012), (off + .40, .10), (off + 1.0, .36), (off + 2, .8)])
    push = lambda t: ease(t, 2.10, 2.30) * (1 - ease(t, 2.52, 2.72))  # noqa: E731

    def path(t):
        x, z, h = way(t)
        d = ahead(ph)
        m = .004 * push(t) + .0015 * math.sin(2 * math.pi * 2.6 * t) * (1 - ease(t, .8, 1.0))
        return x + d[0] * m, z + d[2] * m, mix(ph, T.turn_to(ph, h), ease(t, off, off + .3))

    def words(t):
        r = 1 - ease(t, .78, 1.05)                  # rowing
        sag = ease(t, .92, 1.15) * (1 - ease(t, 1.98, 2.12)) + ease(t, 2.60, 2.80) * (1 - ease(t, off - .06, off + .06))
        look = ease(t, 1.34, 1.72) * (1 - ease(t, 1.92, 2.12))
        br = math.sin(2 * math.pi * 1.7 * t) * ease(t, 1.0, 1.2) * (1 - ease(t, off - .1, off))
        p, go = push(t), ease(t, off, off + .22)
        what = pulse(t, free + .20, .10, .22)       # a feeler goes up: is it gone?
        sh = p * math.sin(2 * math.pi * 11 * t)
        w = plus(times(PRESSED, 1 - go), dict(jaws=30 * r + 8 * sag + 30 * p + 8 + 4 * go, up_=.45 * r - .75 * sag + .55 * p + .16 * br - .35 * pulse(t, off - .05, .06, .2),
                 chest=(9 * r - 6 * sag + 8 * look + 6 * p + 2.4 * br + 6 * what, 5 * r * math.sin(2 * math.pi * 1.3 * t) - 15 * look, -4 * look), pitch=2 * p + sh * .8,
                 head=(16 * r - 13 * sag + 38 * look + 14 * p + 12 * what, 13 * r * math.sin(2 * math.pi * 1.3 * t - .6) - 48 * look + 16 * what, -10 * look), roll=1.0 * sh))
        lo = clamp(sag - look)
        f, g = fee(t, .3, 26, 34, .9 * (r + p + go) + .12, 1.5), fee(t, .3, -14, 30, .12, .8)
        k = {n: mix2(f[n], g[n], lo * (1 - what)) for n in f}
        return lying(plus(w, k), 1 - go)

    def legs(t):
        r, p = 1 - ease(t, .82, 1.02), push(t)
        sag = clamp(1 - r - p) * (1 - ease(t, off - .08, off + .04))
        g = row(t, 1.0)
        out = {}
        for i, l in enumerate(SIX):
            s = 1 if l[0] == 'l' else -1
            lie = (s * (.9 + .3 * math.sin(3 * i)), 0.0, {'1': 1.0, '2': -.6, '3': -.6}[l[1]] + .4 * math.sin(5 * i))
            brace = (s * .4, 0.0, {'1': -1.2, '2': -1.9, '3': -1.6}[l[1]] * (.4 + .6 * ease(t, 2.1, 2.5)))
            n = r + p + sag
            k = clamp(n)
            out[l] = (tuple((g[l][j] * r + brace[j] * p + lie[j] * sag) / max(n, 1e-6) for j in range(3)), k)
        return out
    y = c.bug('small', 'young')
    pl = Player(y, path, c.T1, words=words, legs=legs, seed=.35)
    c.add(y, pl.pose)
    r = T.dice(4)
    for i in range(4):
        w = 6.3 * r()
        crumbling(c, f'dust{i}', (rest[0] + .010 * math.cos(w), 0, rest[2] + .010 * math.sin(w)), (.10 * math.cos(w), .25 + .3 * r(), .10 * math.sin(w)), free + .02 + .05 * r(), .10 + .10 * r(), i)
    # the others run past behind, all the same way
    for i, (x, z, t0, v, kind) in enumerate(((-.25, .10, .15, .44, 'small'), (.02, -.12, -.2, .40, 'medium'), (-.5, -.02, .4, .46, 'small'), (-.45, .16, 1.55, .46, 'small'))):
        c.go(kind, steady(x, z, 88, v, .012, i * .3, t0), seed=i * .31, words=lambda t: dict(up_=-.3, head=(4, 0, 0), jaws=6))


ROW = {'n': ('medium', 1.04, .30, 288), 'o': ('small', .95, .07, 280), 'p': ('small', 1.12, -.06, 276), 'q': ('medium', .92, -.24, 262), 's': ('small', .20, 1.02, 342), 'u': ('medium', .00, .99, 350), 'v': ('small', .42, 1.06, 330),
       'w': ('small', 1.06, .50, 296)}


@shot
def dare(c, boss):
    # nobody. .5-1.2 heads go from one to the other; the young one shuffles 1.25-1.75, puts her head down, 1.95 off, flat and fast; the broken one looks after her 2.2-2.7, one heavy step 2.75-3.35
    r1 = _pin()
    goal = (r1[0] + .06, r1[2] + .05)
    P = [(.60, .86), (.50, .78), (.28, .60), goal]
    way = trail(P, [(1.93, 0), (2.10, .02), (2.35, .14), (3.5, .84), (4.2, 1.0)])

    def path(t):
        x, z, h = way(t)
        k = 1 - ease(t, 1.9, 2.15)
        a = pulse(t, 1.22, .14, .16)
        b = pulse(t, 1.52, .13, .18)
        return x + .012 * a - .012 * b, z + .010 * a - .012 * b + .010 * ease(t, 1.72, 1.9) * k, mix(h, T.turn_to(h, 318), k) + 9 * a - 10 * b + 5 * noise(.9 * t, 2) * k

    def words(t):
        low, go = ease(t, 1.70, 1.92), ease(t, 1.92, 2.15)
        look = track(t, [(.35, 0), (.60, 26), (.95, 26), (1.12, -4)])
        return plus(times(LOOK_UP, .35 * (1 - low)), times(FLAT, .85 * low), dict(head=(-8 * low + 6 * go, look, 0), chest=(0, .4 * look, 0), belly=(8 * pulse(t, 1.74, .16, .3), 0, 0), jaws=4 + 12 * low),
                    fee(t, .3, mix(24, -12, low), mix(26, 12, low), mix(1, .5, go), 1.4))
    c.go(c.bug('small', 'young'), path, words=words, seed=.35)
    # the broken one
    d = ahead(300)
    st = lambda t: .085 * ease(t, 2.75, 3.35)  # noqa: E731

    def bw(t):
        look = -20 * ease(t, .8, 1.3) * (1 - ease(t, 1.75, 2.0)) + 17 * pulse(t, 2.02, .45, 1.6)
        return plus(dict(head=(3 + 5 * pulse(t, 2.0, .4, 1.2) - 9 * ease(t, 2.0, 2.4), look, 0), chest=(0, .35 * look, 0), jaws=16 + 12 * ease(t, 2.6, 3.0), up_=.15 * math.sin(2 * math.pi * .45 * t) + .3 * ease(t, 2.3, 2.7)), fee(t, .7, 18, 26, .8, .55))
    c.go(c.bug('soldier', 'broken'), lambda t: (.70 + d[0] * st(t), .54 + d[2] * st(t), 300 + 3 * noise(.5 * t, 1) - 8 * ease(t, 2.3, 2.9)), words=bw, seed=.6)
    c.rooms.append(lambda t: [(.70, .54, .22), (.78, .72, .20), (.60, .86, .13)])
    for n, (k, (kind, x, z, h)) in enumerate(ROW.items()):
        watcher(c, kind, x, z, h, ord(k) * .137, n)


def watcher(c, kind, x, z, h, sd, n, look=1.0, label=None):
    """One of the front row: she shifts from foot to foot, looks at her neighbours, half a step forward and back again."""
    d = ahead(h)

    def path(t):
        s = .018 * noise(.9 * t + 3 * sd, sd * 5) + .02 * pulse(t, .4 + (n * .7) % 2.4, .25, .3)
        return x + d[0] * s, z + d[2] * s, h + 9 * noise(.6 * t, sd * 7)

    def w(t):
        a = .3 + (n * .61) % 1.6
        g = look * (24 * pulse(t, a, .22, .5) - 26 * pulse(t, a + 1.1, .22, .6)) * (1 if n % 2 else -1)
        return plus(dict(head=(8 + 4 * noise(t, sd), g, 0), chest=(4, .35 * g, 0), up_=-.35 + .12 * math.sin(2.3 * t + sd), jaws=10), fee(t, sd, 14, 22, 1.0, 1.2))
    return c.go(kind, path, label, words=w, seed=sd)


# --- the count -------------------------------------------------------------------------------------------------------------------------------
YOUNG_H = 300.0                                     # she stands to the right of the foot: we see her from the side
STAND = {'count_a': (.79, .43, 304), 'count_b': (.71, .44, 302), 'count_c': (.64, .45, 298)}


def young_at_foot(c, boss, k=1.0, tb=None, start=None):
    y = c.bug('small', 'young')
    g = grab(boss.at(0), 'r1', YOUNG_H, .019)
    p = gnawer(c, y, bitten(boss, 'r1', g), lambda t: YOUNG_H + 5 * noise(.8 * t, 4), tb, start, words=lambda t: tugging(.3, 1.15, 1.0)(t) if not callable(k) else tugging(.3, 1.15, k(t))(t), seed=.35)
    d = ahead(YOUNG_H)
    c.rooms.append(lambda t, f=boss.at(0).tip('r1'): [(f[0] - d[0] * .07, f[2] - d[2] * .07, .11)])
    return p


def broken_at_ring(c, name):
    x, z, h = STAND[name]
    d = ahead(h)
    go = lambda t: .05 * ease(t, 1.2, 1.9) + .05 * ease(t, 3.3, 4.0) - .06  # noqa: E731

    def w(t):
        s = 13 * noise(.55 * t, 3)
        return plus(dict(head=(3 + 4 * noise(.5 * t, 1), s, 0), chest=(0, .3 * s, 0), jaws=15 + 7 * noise(.6 * t, 5)), fee(t, .7, 14, 26, .8, .55))
    c.go(c.bug('soldier', 'broken'), lambda t: (x + d[0] * go(t), z + d[2] * go(t), h + 4 * noise(.4 * t, 1)), words=w, seed=.6)
    c.rooms.append(lambda t: [(x, z, .24)])


RIDER = ('tarsus', .50, -50)                        # where her jaws are, for the whole fight


def next_legs(boss):
    def f(t):
        s = boss.at(t)
        return [[s.joint(l, 'femur'), s.joint(l, 'tibia'), s.joint(l, 'tarsus'), s.tip(l)] for l in ('l2', 'l3')]
    return f


def rider_out(boss):
    return lambda t: boss.at(t).on_leg('l1', *RIDER)[2]


@shot
def count_a(c, boss):
    # the young one at her foot all the time. The rider: in from the right, bites l1 at 1.30, sets her feet and pulls; it goes up (1.8) and she with it
    young_at_foot(c, boss)
    broken_at_ring(c, 'count_a')
    a = c.bug('medium', 'rider')
    q = bitten(boss, 'l1', RIDER)
    o = rider_out(boss)(0)
    h = T.heading(T.mul((o[0], 0, o[2]), -1))
    y0 = q(0)[1]
    up = when(lambda t: q(t)[1] > y0 + .035, 1.0, c.T1)
    base = dict(pitch=15, chest=(14, 0, 0), head=(15, 0, 0), up_=1.2, waist=(-13, 0, 0), belly=(-8, 0, 0))
    f = q(1.3)
    d = ahead(h)
    pre = gnawer(c, a, lambda t: q(min(t, up)), h, 1.30, (f[0] - d[0] * .62, f[2] - d[2] * .62 + .10), words=lambda t: plus(times(tugging(.8, .9, .8)(t), ease(t, 1.3, 1.5)), fee(t, .8, 14, 26, .8)), base=base, seed=.2, floor=True)
    c.L.pop()
    hung = Hung(a, q, rider_out(boss), up - .10, c.T1 + .4, T.mul(T.unit(T.add(d, (0, .12, 0))), -1), floor=.05, beside=next_legs(boss))

    def pose(t):
        if t < up - .10:
            return pre.pose(t)
        k = ease(t, up - .10, up + .06)
        if k < 1:
            old = pre.w.feet(up - .1)
            w = plus(times(pre.w.words(t), 1 - k), times(pre.words(t), 1 - k))
            return hung.pose(t, old, k, **{n: v for n, v in w.items() if n in ('head', 'chest', 'belly')})
        return hung.pose(t)
    c.add(a, pose)
    c.rooms.append(lambda t: [(f[0] - d[0] * (.09 + .1 * i), f[2] - d[2] * (.09 + .1 * i), .10) for i in range(5)])


def hanging(c, boss, label='rider', t0=-1.2, floor=.05, brake=9.0, still=None):
    """The rider, who hangs there from before the shot."""
    a = c.bug('medium', label)
    q, o = bitten(boss, 'l1', RIDER), rider_out(boss)
    d0 = T.unit(T.add(T.mul(o(t0), .8), (0, -1, 0)))
    f = T.mul(d0, -1)
    up0 = T.cross(f, T.cross(o(t0), f))
    h = Hung(a, q, o, t0, c.T1 + .4, d0, T.unit(up0), floor=floor, beside=next_legs(boss), brake=brake)
    if still is None:
        c.add(a, h.pose)
        return h
    d, _ = h.way(still)
    g = h.pose(still) and a.frame[0]
    f1 = T.unit((-d[0], 0, -d[2]))
    F = {l: a.spot(l, (g[0], 0, g[2]), f1) for l in SIX}

    def pose(t):                                    # thrown about till it lies still; then, one foot after the other, she stands
        k = ease(t, still, still + .35)
        return h.pose(t) if k <= 0 else h.pose(t, F, 1 - k)
    c.add(a, pose)
    return h


@shot
def count_b(c, boss):
    young_at_foot(c, boss, lambda t: 1.1)
    broken_at_ring(c, 'count_b')
    hanging(c, boss)


@shot
def count_c(c, boss):
    young_at_foot(c, boss, lambda t: 1.1 + .75 * ease(t, 1.5, c.T1))         # stronger and stronger; at the very end the foot gives by a hair
    broken_at_ring(c, 'count_c')
    hanging(c, boss)


@shot
def rider(c, boss):
    # snaps .36, .92, 1.50. One flies at every turn of the whip: up with the snap (.33, .90, .95, 1.47, 1.50), out to the right on the way back (.63, 1.17). The rider swings
    hanging(c, boss, t0=-.8)
    for i, (part, k, ang, tr, more) in enumerate((('tarsus', .80, 95, .33, (.45, 0, .1)), ('tarsus', .26, 120, .63, (0, 1.55, 0)), ('tarsus', .66, 180, .90, (.75, .1, 0)), ('tibia', .80, 40, .955, (.55, .7, .2)),
                                                  ('tarsus', .10, 60, 1.17, (.1, 1.5, -.2)), ('tibia', .55, 150, 1.465, (.9, .3, 0)), ('tibia', .42, -20, 1.50, (.2, .5, .1)))):
        thrown_off(c, boss, 'l1', part, k, ang, tr, more, i)


def thrown_off(c, boss, leg, part, k, ang, tr, more, i, fast=1.6):
    """A small one who clings to a leg until tr: then she goes on alone, as fast as it moved under her (at most `fast`), and `more`."""
    a = c.bug('small', f'h.fly{i}')
    down, turn, frac = i % 3 == 1, 34 * math.sin(2.4 * i), (i * .618) % 1
    at = lambda t: boss.at(t).on_leg(leg, part, k, ang)[0]  # noqa: E731
    v = T.mul(T.sub(at(tr + .008), at(tr - .008)), 62.5)
    v = T.add(T.mul(v, min(1.0, fast / max(1e-6, T.length(v)))), more)
    clinging(a, boss.at(tr), leg, part, k, ang, down, turn)
    pos0, f0, u0 = a.frame
    axis = T.unit((math.sin(2 * i + 1), .5 * math.cos(3 * i), math.cos(2 * i + 1)))
    spin = (300 + 160 * frac) * (1 if i % 2 else -1)
    C0 = T.add(pos0, u0, 2.5 * a.u)

    def pose(t):
        slack = ease(t, tr - .14, tr)               # her feet go first, one jaw still holds
        if t <= tr:
            s = boss.at(t)
            j = math.sin(2 * math.pi * 9 * t + i)
            return clinging(a, s, leg, part, k, ang, down, turn, grip=1 - .85 * slack, t=t, seed=i * .3, lift=.012 * slack, head=(-18 - 14 * slack, 4 * j, 0), belly=(6 * j - 20 * slack, 8 * j, 0), **fee(t, i * .3, 20, 34, .8))
        s = t - tr
        C = T.thrown(C0, v, s)
        g = spin * s * (.55 + .45 * smooth(s / .4))
        f, u = T.about(f0, axis, g), T.about(u0, axis, g)
        if C[1] < .02:
            return None
        pos = T.add(C, u, -2.5 * a.u)
        n = lambda j: math.sin(5.1 * t + 2 * j + 3 * i)  # noqa: E731
        return a.stand(pos, f, u, feet=loose(a, pos, f, u, t, i * .3, 1.0, .2), jaws=24, head=(12 * n(0), 14 * n(1), 0), waist=(-6 * n(0), 5 * n(4), 0), belly=(-14 + 10 * n(5), 12 * n(6), 0), **fee(t, i * .3, 30, 34, 1.2))
    c.add(a, pose)


def under_(c, boss):
    # the foot comes: they rise on their hind legs, reach, jaws wide; it stands still over them 1.15-1.34, they stretch; snatched 1.34: eight pairs of jaws shut on nothing; one goes over backwards
    y = lambda t: boss.at(t).tip('l1')[1]  # noqa: E731
    low = min((y(i / 60), i / 60) for i in range(0, 120))
    gone = when(lambda t: y(t) > low[0] + .03, low[1], 2.0)
    p = boss.at(low[1]).tip('l1')
    n = 8
    eye = T.heading((-.02 - p[0], 0, -.03 - p[2]))           # towards the camera the ring is open: one looks in between two of them
    for i in range(n):
        ang = eye + 40 + 280 * i / (n - 1) + 5 * math.sin(4 * i)
        d, far = ahead(ang), .102 + .006 * math.sin(3 * i)
        h, sd, late = ang + 180 + 8 * math.sin(7 * i), i * .37 + .1, .05 * ((i * .618) % 1)
        snap = gone + .02 + late
        a = c.bug('small', f'h.u{i}')

        def path(t, d=d, h=h, far=far, sd=sd, gone=gone, late=late):
            r = far + .008 * noise(1.4 * t, sd) - .012 * ease(t, .9, gone) - .012 * pulse(t, gone + late, .06, .3)
            return p[0] + d[0] * r, p[2] + d[2] * r, h + 5 * noise(1.1 * t, sd + 2)

        def stretch(t, sd=sd, gone=gone, late=late):
            k = .45 + .5 * ease(t, .1 + late, .62 + late) + .05 * noise(2 * t, sd) - .14 * pulse(t, .80 + late, .10, .2)
            return k + .25 * ease(t, .95 + late, gone) + .22 * pulse(t, gone + late, .05, .10) - .75 * ease(t, gone + .12 + late, gone + .45 + late)

        def words(t, stretch=stretch, sd=sd, snap=snap, i=i):
            k = stretch(t)
            tr = math.sin(2 * math.pi * 7 * t + i) * clamp(k)
            j = mix(30 + 12 * clamp(k), 0, ease(t, snap, snap + .035)) + 10 * ease(t, snap + .3, snap + .7)
            nod = pulse(t, snap, .04, .16)
            return plus(dict(pitch=24 * k + .8 * tr, up_=1.5 * k, slide=(0, -1.0 * k), chest=(20 * k, 0, 0), head=(26 * k - 22 * nod, 6 * noise(t, sd), 0), waist=(-10 * k, 0, 0), belly=(-16 * k, 5 * tr, 0), jaws=j), fee(t, sd, 30, 34, .8, 1.3))

        def legs(t, stretch=stretch, i=i):
            k = clamp((stretch(t) - .2) / .5)
            return {l: ((.3 * w, 3.6 + 1.5 * math.sin(9 * t + 2 * i + w), 1.6 + 1.3 * math.cos(7.7 * t + i + 1.4 * w)), k) for l, w in (('l1', 1), ('r1', -1))}
        pl = Player(a, path, c.T1, words=words, legs=legs, seed=sd, floor=True)
        c.add(a, tipped(pl, gone + .10, 2.8) if i == 5 else pl.pose)
    c.rooms.append(lambda t: [(p[0], p[2], .19), (.22, .10, .13), (.10, .04, .12), (-.02, -.03, .16)])         # (the rider hangs just above the picture)


shot(under_)


@shot
def slip(c, boss):
    # tugs at .50, 1.00 (a little, a little), 1.50 it runs away: they go backwards with it; 1.96 it stops and the young one sits down; looks at what she has done; 3.4 on her feet
    base = boss.at(0)

    def pull(t, w):
        k = sum(ease(t, a - .22, a) * (1 - ease(t, a + .16, a + .32)) for a in (.52, 1.02)) + ease(t, 1.28, 1.50) * (1 - ease(t, 1.9, 2.1))
        return max(.25 * w, k)
    h0 = 290.0
    g = grab(base, 'r1', h0, .019)
    q = bitten(boss, 'r1', g)
    y = c.bug('small', 'young')
    end = q(2.3)
    d = ahead(h0)
    D = .054
    e0 = (end[0] - d[0] * (D + .035), end[2] - d[2] * (D + .035))
    after = lambda t: (e0[0] - d[0] * .012 * ease(t, 2.0, 2.2), e0[1] - d[2] * .012 * ease(t, 2.0, 2.2), h0 + 22 * ease(t, 3.4, 3.8))  # noqa: E731
    sit = lambda t: ease(t, 1.97, 2.13) * (1 - ease(t, 3.30, 3.55))  # noqa: E731

    def words(t):
        s, w = sit(t), tugging(.3, 1.0, 1.0, pull)(t)
        stop = 1 - ease(t, 1.96, 2.06)
        look = ease(t, 2.35, 2.75)
        bounce = pulse(t, 2.10, .05, .16)
        o = plus(times(w, stop), dict(pitch=31 * s + 4 * bounce, up_=.3 * s, chest=(9 * s, 0, 0), head=(8 * s * (1 - look) + 20 * look * s + 16 * look * (1 - s), 7 * pulse(t, 2.9, .2, .3), 0), waist=(-9 * s, 0, 0), belly=(-17 * s - 6 * bounce, 0, 0)))
        f, z = fee(t, .3, 22, 30, .7), fee(t, .3, 34, 28, .5, .8)
        return plus(o, {n: mix2(f[n], z[n], ease(t, 2.0, 2.3)) for n in f})

    def legs(t):
        s = sit(t)
        return {l: ((.8 * w, 2.6 + .5 * math.sin(4 * t + w), 1.2 + .5 * math.cos(3 * t + 2 * w)), s) for l, w in (('l1', 1), ('r1', -1))} | {l: ((.5 * w, 0, 1.4), s) for l, w in (('l2', 1), ('r2', -1))}
    gnawer(c, y, q, h0, words=words, off=1.96, more=after, seed=.35, legs=legs, floor=True, lead=lambda t: .004)
    for i, (h, sd, lk) in enumerate(((206, .5, 2.05), (42, .8, 2.02))):
        gg = grab(base, 'r1', h, .019)
        qq = bitten(boss, 'r1', gg)
        gnawer(c, c.bug('small', f'h.t{i}'), qq, h, words=tugging(sd, .95, 1.0, lambda t, w, i=i: max(.2 * w, pull(t - .04 - .03 * i, w)) if t < 2.1 else .5 * w), seed=sd)
    c.rooms.append(lambda t: [(*(lambda p: (p[0], p[2]))(boss.at(t).tip('r1')), .20), (.16, .56, .16), (.24, .70, .16), (.34, .86, .18), (.42, 1.0, .2)])
    hanging(c, boss, t0=-.8, floor=lambda t: mix(.055, .034, ease(t, 2.3, 2.6)), brake=60.0, still=2.45)


# --- the end ---------------------------------------------------------------------------------------------------------------------------------
class OnBack(T.Walker):
    """She walks on its back. Her path is in the spider's own model units: path(t) -> (left, forward, heading; 0 looks the way it looks, + to its right). Beside the hull it goes down steeply to the ground."""

    def __init__(self, bug, boss, path, t0, t1, **k):
        self.boss, self.own = boss, path

        def flat(t):
            l, f, h = path(t)
            return -l * T.UNIT, -f * T.UNIT, h
        super().__init__(bug, flat, t0, t1, **k)

    def skin(self, s, x, z):
        """(place) of the skin at the flat place x, z."""
        l, f = -x / T.UNIT, -z / T.UNIT
        g = s.on_back(l, f)
        if g:
            return g[0]
        for i in range(1, 40):                      # beside it: from the nearest edge down
            m = i * .25
            k = m / math.hypot(l, f + 7)
            e = s.on_back(l * (1 - k), f + (-7 - f) * k)
            if e:
                p = s.inside((l, 0, f))
                y = max(0.0, e[0][1] * (1 - smooth(m / 5.5)))
                return (p[0], y, p[2])
        p = s.inside((l, 0, f))
        return (p[0], 0.0, p[2])

    def pose(self, t, rise=0.0, **more):
        """rise 0 to 1: her front feet off the skin."""
        s, a = self.boss.at(t), self.a
        F = {}
        for k, (x, y, z) in self.feet(t).items():
            q = self.skin(s, x, z)
            F[k] = (q[0], q[1] + y, q[2])
        G = {}
        x, z, h = self.path(t)
        for k in SIX:                               # the plane she stands on: under her feet if all were down
            p = a.spot(k, (x, 0, z), ahead(h), wide=.9)
            G[k] = self.skin(s, p[0], p[2])
        mid = lambda ks: tuple(sum(G[k][i] for k in ks) / len(ks) for i in range(3))  # noqa: E731
        fore, hind, lf, rt = mid(('l1', 'r1')), mid(('l3', 'r3')), mid(('l1', 'l2', 'l3')), mid(('r1', 'r2', 'r3'))
        f, side = T.unit(T.sub(fore, hind)), T.unit(T.sub(lf, rt))
        up = T.unit(T.cross(f, side))
        c = self.skin(s, x, z)
        m = mid(SIX)
        pos = T.add(m, up, clamp(T.dot(T.sub(c, m), up) * .8, -.01, .06))
        kw = plus(self.words(t), more)
        for k in SIX:                               # no leg is longer than it is: over a hole or an edge it stands on the nearest thing
            h = T.dot(T.sub(F[k], pos), up)
            F[k] = T.add(F[k], up, clamp(h, -2.2 * a.u, 2.6 * a.u) - h)
        for i, k in enumerate(('l1', 'r1')):
            if rise > 0:
                w = 1 if k[0] == 'l' else -1
                q = T.add(T.add(T.add(pos, side, w * 4.6 * a.u), up, (5.4 + .5 * math.sin(2.1 * t + 2 * i)) * a.u), f, (6.0 + .5 * math.sin(1.7 * t + i)) * a.u)
                F[k] = mix(F[k], q, rise)
        self.foothold = F
        return a.stand(pos, f, up, feet=F, **kw)


@shot
def over(c, boss):
    # the broken one comes up over the edge at the right of its back 0-1.8, where we see her, step by heavy step; stands on top 2.0; raises head and jaws 2.05-2.65; a slow look; two soldiers at its sides from 1.4
    b = c.bug('soldier', 'broken')
    climb = [(-1.0, (13, -13.0, 64)), (0, (7.2, -10.8, 64)), (.6, (4.4, -9.6, 58)), (1.2, (2.0, -8.4, 40)), (1.8, (.5, -7.6, 12)), (2.05, (.3, -7.5, 6)), (9, (.3, -7.5, 6))]
    w = OnBack(b, boss, lambda t: flow(t, climb), -.2, c.T1 + .2, seed=.6)

    def pose(t):
        up = ease(t, 2.08, 2.65)
        br = math.sin(2 * math.pi * .45 * t)
        turn = -13 * pulse(t, 2.95, .5, .8)
        return w.pose(t, max(pulse(t, .60, .25, .35), ease(t, 2.22, 2.58)), pitch=15 * up, head=(4 - 12 * pulse(t, 1.75, .3, .3) + 13 * up + 1.5 * br, turn, 0), chest=(15 * up + br, .3 * turn, 0), up_=1.3 * up + .15 * br,
                      jaws=10 + 32 * ease(t, 2.25, 2.75), waist=(-7 * up, 0, 0), belly=(-12 * up, 0, 0), **fee(t, .7, mix(4, 46, up), 30, .7, .6))
    c.add(b, pose)
    for i, (P, K, sd) in enumerate((([(1.28, .30), (.98, .21), (.74, .17)], [(-1, -.55), (0, -.05), (1.5, .93), (1.8, 1.0), (9, 1.0)], .3), ([(-1.12, .36), (-.86, .33), (-.68, .30)], [(-1, -.6), (0, -.15), (1.8, .92), (2.2, 1.0), (9, 1.0)], .8))):
        def words(t, sd=sd, i=i):
            u = ease(t, 2.1 + .3 * i, 2.8 + .3 * i)
            return plus(dict(pitch=9 * u, chest=(9 * u, 0, 0), head=(7 * u + 3 * noise(.6 * t, sd), 8 * noise(.5 * t, sd + 1), 0), waist=(-5 * u, 0, 0), belly=(-5 * u, 0, 0), up_=.7 * u, jaws=16 + 18 * u), fee(t, sd, 18, 28, .8, .6))
        c.go(c.bug('soldier', f'h.side{i}'), trail(P, K), words=words, seed=sd, floor=True)
        c.rooms.append(lambda t, p=P[-1]: [(*p, .26)])


@shot
def last(c, boss):
    # her feelers go over the skin and find the seam (.12-.62); head up and jaws wide .45-.80; down and shut 1.00, with all her weight; holds, digs in deeper once 1.6; opens 2.25-2.7
    b = c.bug('soldier', 'broken')
    seam = lambda t: (lambda s: mix(s.on_back(.3, -1.0, 'body')[0], s.on_back(.3, -3.2, 'abdomen')[0], .45))(boss.at(t))  # noqa: E731
    w = OnBack(b, boss, lambda t: (.2, -7.7 + .25 * ease(t, .8, 1.0), 2 + 1.5 * noise(.5 * t, 2)), -.2, c.T1 + .2, seed=.6)

    def pose(t):
        s = boss.at(t)
        lift, bite, go = ease(t, .42, .78), clamp((t - .86) / .14) ** 2, ease(t, 2.25, 2.70)
        feeling = ease(t, 0, .2) * (1 - ease(t, .55, .8))
        j = pulse(t, 1.0, .05, .30) + .7 * pulse(t, 1.58, .07, .30)
        work = bite * (1 - go) * math.sin(2 * math.pi * 3.1 * t) * (1 - ease(t, 1.4, 1.9))
        kw = dict(pitch=-3 * bite * (1 - go), chest=(4 + 13 * lift * (1 - bite) - 15 * bite * (1 - .6 * go) + 1.5 * work, 2 * work, 0), head=(-12 + 22 * lift * (1 - bite) - 17 * bite * (1 - .5 * go) - 2 * work, 4 * noise(1.5 * t, 1) * (1 - bite) + 4 * work, 0),
                  up_=-.75 + .15 * lift * (1 - bite) - .25 * bite * (1 - go), slide=(0, -.8 * lift * (1 - bite)), belly=(-6 * lift + 12 * j + 4 * bite, 0, 0),
                  jaws=mix(mix(14, 44, lift), 7, ease(t, .965, 1.02)) + 16 * go, **fee(t, .7, mix(34, 48, bite), 36, .5, .8))
        p = w.pose(t, **kw)
        k = ease(t, .90, 1.0) * (1 - ease(t, 2.3, 2.6))
        if k > 0:
            q = T.add(seam(t), (0, -.010 - .006 * ease(t, 1.52, 1.62), 0))
            pos, f, up = b.frame
            m = mix((0, 0, 0), T.sub(q, b.jaw(p)), k)
            W = plus(w.words(t), kw)
            p = b.stand(T.add(pos, m), f, up, feet=w.foothold, **W)
        for side, (l, f, a0) in (('r', (-2.0, -2.4, .10)), ('l', (1.6, -2.3, .28))):
            if feeling > 0 and side != b.broken:
                n = boss.at(t).on_back(l + .9 * math.sin(6 * t), f + .5 * math.sin(9 * t + a0))
                if n:
                    feel(b, p, side, T.add(n[0], n[2], .004 + .012 * max(0, math.sin(15 * t))), feeling)
        return p
    c.add(b, pose)


@shot
def fold(c, boss):
    # the broken one stands at the right; her head sinks 2.3-3.4; the young one comes in at the front from the right 1.5-3.75, feels the foot: left 3.95, right 4.25, left 4.6; then only stands there
    d = ahead(286)
    x0, z0 = .635, .185
    near = lambda t: .175 * ease(t, 1.5, 3.1)  # noqa: E731    (as the legs draw in she comes two steps nearer)
    c.go(c.bug('soldier', 'broken'), lambda t: (x0 + d[0] * near(t), z0 + d[2] * near(t), 286 + 2 * noise(.4 * t, 1)), seed=.6,
         words=lambda t: plus(dict(head=(8 - 15 * ease(t, 2.3, 3.4), 5 * noise(.3 * t, 2), 0), chest=(-6 * ease(t, 2.4, 3.5), 0, 0), up_=-.5 * ease(t, 2.4, 3.6) + .12 * math.sin(2.2 * t), jaws=20 - 17 * ease(t, 1.4, 2.8)),
                              fee(t, .7, mix(20, -14, ease(t, 2.4, 3.5)), 24, mix(.7, .3, ease(t, 2.3, 3.4)), .5)))
    f = boss.at(4.6).tip('r1')
    h = 340.0
    e = ahead(h)
    P = [(.68, .62), (.42, .53), (.18, .44), (f[0] - e[0] * .097, f[2] - e[2] * .097)]
    way = trail(P, [(0, -.35), (1.4, .04), (2.2, .42), (2.45, .47), (2.75, .49), (3.75, 1.0), (9, 1.0)])         # (a short stop 2.4-2.75: there it is)

    def path(t):
        x, z, H = way(t)
        return x, z, mix(T.turn_to(h, H), h, ease(t, 3.2, 3.75))

    def words(t):
        up = ease(t, 2.30, 2.45) * (1 - ease(t, 2.70, 2.9))
        n = ease(t, 4.7, 5.4)
        return plus(times(LOOK_UP, .5 * up), dict(head=(3 + 6 * pulse(t, 3.5, .3, .6) - 7 * n, 0, 0), up_=-.3 * ease(t, 2.4, 2.8) * (1 - ease(t, 3.5, 3.9)), jaws=2), fee(t, .3, mix(6, -4, n), 12, mix(.6, .25, n), mix(1.1, .8, n)))

    def touch(t):
        tap = lambda a: pulse(t, a - .13, .13, .17)  # noqa: E731
        p = boss.at(t).tip('r1')
        r = T.right(h)
        A, D = T.add(T.add(p, e, -.011), (0, .011, 0)), T.add(T.add(p, e, -.011), (0, .024, 0))
        return [('l', T.add(A, r, -.005), tap(3.95) + tap(4.62)), ('r', T.add(D, r, .005), tap(4.27))]
    c.go(c.bug('small', 'young'), path, words=words, touch=touch, seed=.35)
    c.rooms += [lambda t: [(x0, z0, .25), (x0 - .10, z0, .2)], lambda t: [(*way(t)[:2], .10), (*way(t + .5)[:2], .10), (*way(t + 1)[:2], .10), (f[0] + .02, f[2] + .10, .10)]]


# --- home -----------------------------------------------------------------------------------------------------------------------------------------
class Pole:
    """A leg of the spider between two bearers. The jaws decide where it is: the big one holds it at its thick end from the side, the small one its foot. lost: (from, to): the small one has lost it."""

    def __init__(self, c, leg, x, z, big, v, side, seed, lost=None, label=None):
        self.L, self.leg, self.c, self.lost, self.side = T.Leg(leg, f'pole.{leg}'), leg, c, lost, side
        self.v = v
        a = self.a = c.bug(big, f'h.{leg}big')
        b = self.b = c.bug('small', f'h.{leg}small')
        self.k = .30 if big == 'soldier' else .20
        turn = 9.0 * side                           # side + : she is on our side of it, and turns her head to it (to her left)
        speed = lambda t: x + v * t + .010 * math.sin(2 * math.pi * .55 * t + 5 * seed)  # noqa: E731
        s = T.Leg(leg, 'x')
        s.put((0, .05, 0), (-1, 0, 0), knee=17, ankle=6)
        far = lambda part, k: abs(s.on_leg(leg, part, k, 0)[0][0])  # noqa: E731
        self.wide = math.dist(s.on_leg(leg, 'femur', self.k, 90)[0], s.on_leg(leg, 'femur', self.k, -90)[0]) / 2
        self.span = abs(s.tip(leg)[0]) - far('femur', self.k)
        hy = 24.0 * side
        self.aw = lambda t: plus(dict(chest=(4, .35 * hy, 0), head=(8, .65 * hy, -4 * side), jaws=15, up_=.8, pitch=5, belly=(2, 0, 0)), fee(t, seed, 26, 30, .8, .7))  # noqa: E731
        self.A = Player(a, lambda t: (speed(t), z + .5 * side * a.u * 5.5, 90 - turn), c.T1, words=self.aw, seed=seed)
        off = self.jaw_off = T.sub(a.jaw(self.A.pose(0)), (speed(0), 0, z + .5 * side * a.u * 5.5))

        def tail(t):
            """Where the small one's jaws should be."""
            return speed(t) + off[0] - self.span * .985, z + .5 * side * a.u * 5.5 + off[2] - side * self.wide
        self.tail = tail

        def path(t):
            X, Z = tail(t)
            X -= .054
            if lost:
                t0, t1 = lost                       # she stumbles, stands, looks, and runs after it
                X -= flow(t, [(t0 - .12, 0), (t0 + .10, .03), (t0 + .55, .118), (t0 + .72, .125), (t1 - .05, .0), (t1 + .2, 0)])
            return X, Z + .006 * math.sin(2.6 * t + 3 * seed), 90 + 3 * math.sin(2.6 * t + 3 * seed + 1.2)

        def bw(t):
            w = plus(dict(pitch=11, chest=(15, 0, 0), head=(6, 0, 0), up_=.6, jaws=16, belly=(3 * math.sin(5 * t), 7 * math.sin(2.6 * t + seed), 0)), fee(t, seed + .4, 22, 30, .8))
            if lost:
                t0, t1 = lost
                f, r = pulse(t, t0 - .10, .12, .30), ease(t, t0 + .5, t0 + .6) * (1 - ease(t, t1 - .1, t1))
                o = ease(t, t0, t0 + .1) * (1 - ease(t, t1 - .06, t1))
                w = plus(w, dict(pitch=-16 * f, head=(-16 * f + 8 * r, 12 * pulse(t, t0 + .25, .1, .2), 0), up_=-1.0 * f - .3 * r, jaws=18 * pulse(t, t0, .06, .3) + 16 * ease(t, t1 - .3, t1 - .1) * (1 - ease(t, t1 - .02, t1 + .03)), chest=(-7 * o, 0, 0)))
            return w
        self.B = Player(b, path, c.T1, words=bw, seed=seed + .5)
        c.add(a, self.A.pose)
        c.add(b, self.B.pose)
        c.add(self.L, self.pose)
        self.now = None

    def ends(self, t):
        a = self.a
        p = self.A.pose(t)
        j = a.jaw(p)
        f, L = T.ahead(90), T.right(90)
        q = T.add(j, L, -self.side * (self.wide - .003))
        q = (q[0], q[1] + .004, q[2])
        s = self.b.jaw(self.B.pose(t))
        s = (s[0], s[1], s[2])
        if self.lost:
            t0, t1 = self.lost
            fall_ = clamp((t - t0) / .11) ** 2
            hop = .010 * abs(math.sin(math.pi * clamp((t - t0 - .11) / .16))) + .004 * abs(math.sin(9 * t)) * (t > t0 + .27)
            d = (self.tail(t)[0] + .004, .011 + hop * (fall_ >= 1), q[2] + .010 * math.sin(4 * t))
            k = fall_ * (1 - ease(t, t1 - .02, t1 + .16))
            if t > t1 + .16 or t < t0:
                k = 0
            s = mix(s, d, k)
        return q, s

    def pose(self, t):
        q, s = self.ends(t)
        roll = 4 * math.sin(2 * math.pi * .9 * t + self.v * 40)
        up = (0.0, math.cos(math.radians(roll)), math.sin(math.radians(roll)))
        return self.L.carry(q, s, up, knee=17 + 1.5 * math.sin(2 * math.pi * 1.1 * t), ankle=6, ka=('femur', self.k), kb=('tarsus', .97))


@shot
def legs_home(c, boss):
    # three poles pass; on the middle one the rider. 2.5 the rider crosses the moon, her head up; 2.8 its small bearer loses the end: it drops and drags, the rider is shaken and bites on; she runs after it and has it again at 3.85
    Pole(c, 'l4', .68, .41, 'soldier', .24, 1, .25)
    lost = 2.8
    m = Pole(c, 'l1', .015, .50, 'medium', .24, 1, .6, lost=(lost, lost + 1.05))
    Pole(c, 'r4', -.57, .41, 'soldier', .235, 1, .85)
    a = c.bug('medium', 'rider')

    def pose(t):
        m.pose(t)
        j = pulse(t, lost + .10, .05, .22) + .5 * pulse(t, lost + .37, .05, .2) - .4 * pulse(t, lost + 1.05, .12, .25)
        n = math.sin(2 * math.pi * 1.1 * t)
        chew = math.sin(2 * math.pi * .7 * t)
        return clinging(a, m.L, 'l1', 'tibia', .55, 0, lift=.004 * j, head=(-6 + 24 * pulse(t, 2.45, .45, .4) - 18 + 3 * chew - 6 * j, 7 * noise(.8 * t, 3), 0), chest=(-3 - 4 * j, 0, 0), jaws=11 + 2 * chew, belly=(3 * n + 15 * j, 5 * noise(t, 5), 0), up_=.12 * n - .7 * j, **fee(t, .8, 44, 26, .7, .8))
    c.add(a, pose)
    r = T.dice(9)
    for i, (z, v) in enumerate(((-.10, .24), (-.26, .28), (-.42, .25))):
        for n in range(4):
            sd = r()
            c.go('medium' if (i + n) % 3 == 0 else 'small', steady(-1.35 + .62 * n + .2 * i + .15 * r(), z, 90, v, .012, sd), seed=sd, words=lambda t: dict(jaws=5))


@shot
def fang(c, boss):
    # the young one comes in with the fang 0-1.35; it pulls her over forwards 1.4, bang 1.56 it lies on its bow, hops once, she hangs on it with her behind in the air till 1.9; she heaves it up 1.9-2.5, nearly over backwards, and stands under it before the moon till 4.2; past the old one, a feeler on the
    # stump of hers 5.2-5.4; out by 6.1. The broken one: comes from behind right .9-2.2, looks; 3.4-4.1 steps back and aside, 3.7-4.4 lowers her head; 6.0 lifts it and turns after her. The last half second nothing but that look
    y, F = c.bug('small', 'young'), T.Fang()
    way = trail([(.61, .635), (.80, .645), (.925, .65), (1.13, .516), (1.62, .565)], [(-1, -.45), (0, .0), (1.3, 1.45), (1.45, 1.55), (1.75, 1.92), (2.0, 1.97), (4.15, 2.0), (4.5, 2.14), (5.0, 2.70), (5.5, 3.12), (6.2, 3.55), (7.5, 4.3)], by_point=True)
    side = lambda t: .022 * ease(t, 2.42, 2.62) - .022 * ease(t, 2.9, 3.6)  # noqa: E731
    tilt = lambda t: flow(t, [(-.5, 30), (0, 33), (.5, 26), (1.0, 36), (1.35, 46), (1.56, 89), (1.64, 77), (1.73, 87), (1.90, 85), (2.14, 32), (2.36, -9), (2.62, 9), (2.9, 1), (3.4, 6), (4.1, 2), (4.5, 22), (5.2, 26), (9, 26)])  # noqa: E731
    lean = lambda t: flow(t, [(0, 3), (.6, -6), (1.1, 4), (1.5, -4), (2.1, 0), (2.50, 13), (2.78, -7), (3.1, 5), (3.6, -3), (4.2, 2), (5, -3), (6, 2)])  # noqa: E731   + to us

    hangs = lambda t: ease(t, 1.46, 1.60) * (1 - ease(t, 1.88, 2.06))  # noqa: E731

    def legs(t):
        k = hangs(t)
        return {l: ((.5 * w, 3.4 + 1.3 * math.sin(17 * t + 2 * w), -1.0 + 1.2 * math.cos(15 * t + 3 * w)), k) for l, w in (('l3', 1), ('r3', -1))}

    def words(t):
        a, b = tilt(t), lean(t)
        rush = ease(t, 1.32, 1.50) * (1 - ease(t, 1.85, 2.05))
        over = hangs(t)
        heave = pulse(t, 2.05, .22, .30)
        proud = ease(t, 2.2, 2.7) * (1 - .5 * ease(t, 4.1, 4.5))
        dip = pulse(t, 1.98, .08, .30)
        return plus(dict(up_=.55 - .5 * rush + .55 * proud - .7 * dip - .4 * heave, pitch=5 - 9 * rush + 5 * proud + 3 * heave - 21 * over, chest=(8 - .16 * (a - 28) + 9 * over, .12 * b, 0), head=(14 - .40 * (a - 28) + 14 * over, -.10 * b, .5 * b), jaws=17, roll=.18 * b, waist=(0, .1 * b, 0),
                         belly=(9 + 10 * rush - 11 * proud + 6 * dip + 6 * heave - 14 * over + 10 * pulse(t, 1.60, .05, .2), .3 * b, 0)), fee(t, .3, mix(40, 46, proud), mix(38, 34, proud), .8, 1.0))
    BH = 232.0
    bd = ahead(BH)
    bp = trail([(1.225 - bd[0] * .55, .40 - bd[2] * .55), (1.225 - bd[0] * .2, .40 - bd[2] * .2), (1.225, .40)], [(-1, -.8), (.6, .0), (1.9, .90), (2.25, 1.0), (9, 1.0)])

    def bpath(t):
        x, z, h = bp(t)
        k, m = ease(t, 3.40, 3.82), ease(t, 3.70, 4.12)
        return x + .020 * k + .008 * m, z - .022 * k - .008 * m, BH - 5 * ease(t, 3.4, 4.1) - 52 * ease(t, 5.75, 6.9)

    def bw(t):
        low = ease(t, 3.70, 4.40) * (1 - ease(t, 5.95, 6.6))
        see, after = ease(t, 2.0, 2.5) * (1 - ease(t, 3.5, 3.9)), ease(t, 5.45, 6.4)
        look = -14 * see + 5 * noise(.5 * t, 4) * (1 - low) - 14 * low * (1 - after) + 30 * after * (1 - .5 * ease(t, 6.0, 6.9))
        g, f = ease(t, 4.35, 4.80) * (1 - ease(t, 5.5, 5.9)), fee(t, .7, mix(22, 4, low), mix(28, 34, low), .7, .5)
        f['feelers'] = (mix(f['feelers'][0], (48, 14), g), f['feelers'][1])                     # the stump goes out to her
        return plus(dict(head=(2 + 14 * see + 4 * low + 12 * ease(t, 6.0, 6.7), look, -20 * g), chest=(5 * see + 1 * low + 4 * ease(t, 6.0, 6.8), .4 * look, 0), up_=.3 * see - .7 * low + .1 * math.sin(2.2 * t), pitch=-1.5 * low, jaws=16 - 13 * low + 6 * see), f)
    B_ = c.go(c.bug('soldier', 'broken'), bpath, words=bw, seed=.6)

    def stump(t):
        """The end of what is left of the old one's broken feeler."""
        n = f'antenna_{da.SIDE["l"]}_'
        return T._wo(B_.a.world(n + '1', tuple(B_.a.pivot[n + '2']), B_.pose(t)))
    pl = Player(y, shifted(way, dz=side, dh=lambda t: 8 * pulse(t, 2.50, .1, .2) - 5 * pulse(t, 2.95, .3, .5)), c.T1, words=words, seed=.35, touch=lambda t: [('l', stump(t), ease(t, 5.02, 5.18) * (1 - ease(t, 5.36, 5.54)))])
    c.add(y, pl.pose)

    skin = [T.cf.lab.turn(tuple(o + n * k - v for o, n, k, v in zip(q['origin'], q['size'], e, q.get('pivot', (0, 0, 0)))), q.get('rotation', (0, 0, 0))) + tuple(q.get('pivot', (0, 0, 0))) for q in F.bones[0]['cubes']
            for e in ((0, 0, 0), (0, 0, 1), (0, 1, 0), (0, 1, 1), (1, 0, 0), (1, 0, 1), (1, 1, 0), (1, 1, 1))]
    skin = [tuple(q[i] + q[i + 3] for i in range(3)) for q in map(tuple, skin)]

    def held(t, j):
        a, b = math.radians(tilt(t)), math.radians(lean(t))
        d = T.unit((math.sin(a) * math.cos(b), math.cos(a) * math.cos(b), math.sin(b)))
        return F.put(T.add(j, d, -.014), d, T.unit((-math.cos(a), math.sin(a), 0)))

    def bow(t):
        """How high her jaws must be so that the fang lies on the ground and not in it."""
        if not 1.3 < t < 2.3:
            return 0.0
        held(t, (0.0, 0.0, 0.0))
        return .001 - min(F.point('fang', q)[1] for q in skin)
    pl.legs, pl.least = legs, table(bow, 1.2, 2.4, 60)

    def sword(t):
        return held(t, y.jaw(pl.pose(t)))
    c.add(F, sword)
    r = T.dice(9)
    for i, (z, v) in enumerate(((-.30, .24), (-.46, .28))):          # a few far behind; the last second is empty
        for n in range(3):
            sd = r()
            c.go('medium' if (i + n) % 3 == 0 else 'small', steady(.55 + .45 * n + .2 * i, z, 90, v, .012, sd), seed=sd, words=lambda t: dict(jaws=5))
