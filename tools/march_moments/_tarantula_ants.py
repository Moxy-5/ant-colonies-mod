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

    def __init__(self, a, q, out, t0, t1, d0, up0=UP, g=14, drag=3, floor=None, beside=None, brake=9.0):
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
    p, d = sitting().tip('r1'), ahead(242.0)
    return p[0] - d[0] * .086, p[2] - d[2] * .086, 242.0


def second_foot(s=None):
    """... and before the next one: its feeler, that hangs down beside."""
    q = palp_tip(s or sitting())
    h = 15.0
    d = ahead(h)
    return q[0] - d[0] * .087, q[2] - d[2] * .087, h


def below_face():
    """Where she stands and looks up, alone."""
    return .098, .432, 348.0


# those who came up behind her: they stand there when it rears up, and when it strikes
FRONT = {'a': ('small', .355, .365, 288), 'b': ('small', .672, .085, 279), 'c': ('medium', .74, .24, 281), 'd': ('small', .53, .52, 296), 'e': ('small', .70, .42, 284),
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
    # and comes back a step 2.65-3.35 to where one sees her alone under its face. One more comes running from the right 3.9, all of her in the picture, stops dead 4.5: she has seen it too; from 4.9 only feelers, from 5.4 nothing
    x1, z1, h1 = first_foot()
    s = boss.at(1.0) or sitting()
    x2, z2, h2 = second_foot(s)
    path_ = trail([(x1 + .36, z1 + .02), (x1 + .17, z1 - .025), (x1, z1)], [(-.8, -.30), (0, .10), (.6, .80), (.95, 1.0), (9, 1.0)])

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
        n = T.unit((x1 - foot[0], 0, z1 - foot[2]))
        m = T.right(h1)
        A, D = T.add(T.add(foot, n, .014), T.add((0, .012, 0), m, .004)), T.add(T.add(foot, n, .014), T.add((0, .020, 0), m, -.004))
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
    comer('a', (1.02, .40), [(2.3, -.75), (4.24, .92), (4.44, 1.012), (4.56, 1.0), (9, 1.0)], 4.42, bump=lambda t: dict(pitch=-6 * pulse(t, 4.40, .07, .2), up_=-.5 * pulse(t, 4.44, .07, .3), belly=(-9 * pulse(t, 4.42, .06, .25), 0, 0)))


def mix2(a, b, k):
    return tuple(mix(x, y, k) for x, y in zip(a, b))


@shot
def rear(c, boss):
    # .08-.3 everybody flat; while it hisses they creep backwards, in little starts; in the last second the young one turns round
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
        kw = dict(jaws=24, head=(14 * n(0) * (1 - g), 12 * n(1) * (1 - g), 0), belly=(-14 * (1 - g) + 9 * n(2) * (1 - g), 10 * n(3) * (1 - g), 0), **fee(t, .4, 30, 40, 1.2))
        feet = {l: (q[0], max(q[1], .007 * (1 - g)), q[2]) for l, q in feet.items()}
        p = bug.stand(pos, f, up, feet=feet, **kw)
        y = lowest(bug, p)
        return p if y > .003 else bug.stand(T.add(pos, UP, .003 - y), f, up, feet=feet, **kw)
    return pose


def under(boss):
    """Where the young one lies under r1: its tip is on her back end, that lies flat under it, and she looks to the right."""
    p = _pin()
    h = 98.0
    d = ahead(h)
    return p[0] + d[0] * .045, p[2] + d[2] * .045 - .005, h             # (the foot is a little on our side of her: one sees it press)


@functools.lru_cache(None)
def _pin():
    q = sitting().stand_at('r1', (0, 0), B.H)
    return (q[0], .010, q[2])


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
    # 0-1.05 her belly is held: the front of her strains away from the foot and swings left and right, the legs row and slip on the spot; 1.2-2.0 she looks round at the foot and feels it, 1.50, 1.78; 2.05-2.4 once more
    # with everything; 2.45 flat, spent; the foot goes ~2.85; half a second nothing; a feeler; she gathers herself and shoots off
    free = when(lambda t: boss.at(t).tip('r1')[1] > boss.at(1.0).tip('r1')[1] + .012, 2.0, 4.3) if boss.at(0) else 2.9
    px, pz, ph = under(boss)
    off = free + .66
    way = trail([(px, pz), (px + .09, pz + .004), (px + .5, pz - .05), (px + 1.2, pz - .06)], [(off, 0), (off + .10, .015), (off + .30, .14), (off + .8, .46), (off + 2, 1.2)])
    fight = lambda t: 1 - ease(t, .92, 1.12) + ease(t, 2.02, 2.14) * (1 - ease(t, 2.34, 2.50))  # noqa: E731
    bend = lambda t: ease(t, 1.18, 1.46) * (1 - ease(t, 1.90, 2.06))  # noqa: E731
    W = .020                                        # her waist is so far behind her middle: she turns about it

    def swing(t):
        """How far the front of her is turned against the belly that is held (+ to our side)."""
        return fight(t) * (21 * math.sin(2 * math.pi * 1.45 * t + .4) + 5 * math.sin(2 * math.pi * 3.1 * t)) + 18 * bend(t)              # (she looks round only so far that the foot on her stays in sight)

    def path(t):
        x, z, h = way(t)
        go = ease(t, off, off + .2)
        d, a = ahead(ph), swing(t)
        e = ahead(ph + a)
        m = (.007 + .003 * math.sin(2 * math.pi * 2.9 * t)) * fight(t) * (1 - go)      # she pulls herself long, away from it
        return x + (e[0] - d[0]) * W + d[0] * m, z + (e[2] - d[2]) * W + d[2] * m, mix(ph + a, T.turn_to(ph, h), go)

    def words(t):
        f, b, go = fight(t), bend(t), ease(t, off, off + .16)
        flat = ease(t, 2.36, 2.60) * (1 - ease(t, off - .24, off - .08))
        crouch = pulse(t, off - .03, .16, .10)
        br = math.sin(2 * math.pi * 1.7 * t) * ease(t, 2.5, 2.7) * (1 - ease(t, off - .2, off - .1))
        what = pulse(t, off - .30, .12, .22)
        a, sh = swing(t), f * math.sin(2 * math.pi * 11 * t)
        w = plus(times(PRESSED, 1 - go), dict(jaws=10 + 28 * f - 6 * flat, up_=.75 * f + .9 * b - .55 * flat + .14 * br - .5 * crouch,
                 chest=(15 * f + 5 * b - 2 * flat + 2 * br, .25 * a * f - 20 * b, -5 * b), pitch=3 * f + .8 * sh,
                 head=(20 * f + 17 * b + 1 * flat + 8 * what, .45 * a * f - 42 * b + 14 * what, -8 * b), roll=1.2 * sh))
        g, l = fee(t, .3, mix(34, 4, b), mix(40, 14, b), .9 * f + .5 * b + .7 * go + .15, 1.5), fee(t, .3, -14, 30, .10, .8)
        k = {n: mix2(g[n], l[n], flat * (1 - what)) for n in g}
        o = lying(plus(w, k), 1 - go)
        o['waist'] = (o['waist'][0], o['waist'][1] + .70 * a * (1 - go), 0)
        return o

    def legs(t):
        f, b = fight(t), bend(t)
        flat = clamp(1 - f - b) * (1 - ease(t, off - .22, off - .06))
        g = row(t, 1.25, 3.1)
        out = {}
        for i, l in enumerate(SIX):
            s = 1 if l[0] == 'l' else -1
            lie = (s * (1.2 + .4 * math.sin(3 * i)), 0.0, {'1': 1.2, '2': -.4, '3': -.9}[l[1]] + .4 * math.sin(5 * i))
            n = f + flat
            out[l] = (tuple((g[l][j] * f + lie[j] * flat) / max(n, 1e-6) for j in range(3)), clamp(n))
            if l in ('r2', 'r3'):                   # (on our side the foot that holds her has the room of the hind leg: both stand further forward)
                a = off - {'r2': .16, 'r3': .30}[l]
                back = ease(t, a, a + .22)          # (and step back under her when she gathers herself)
                out[l] = ((-3.4 * flat, g[l][1] * f + 3.5 * back * (1 - back) / max(1 - back, .1), {'r2': 2.6, 'r3': 7.0 - 1.5 * flat}[l] + .7 * g[l][2] * f), 1 - back)
        return out

    def touch(t):
        """She feels what holds her."""
        s, k = boss.at(t), bend(t)
        if not s or k < .5:
            return []
        q = s.tip('r1')
        tap = lambda a: pulse(t, a - .08, .08, .10)  # noqa: E731
        return [('r', T.add(q, (.016, .030, .012)), max(tap(1.50), tap(1.78)))]
    y = c.bug('small', 'young')
    first = Player(y, path, c.T1, words=words, legs=legs, touch=touch, seed=.35)
    boxes = [(b, tuple(tuple(q['origin']) + tuple(q['size']) for q in y.model.by[b]['cubes'][:3])) for b in ('gaster_front', 'gaster_back')]

    def middle(p):
        """Where the middle of the last piece of her is."""
        return T.mul(functools.reduce(T.add, (T._wo(y.world('gaster_back', q, p)) for q in _corners(y.kind, *boxes[1]))), .125)

    def pressed(pl, t):
        """Her back end is soft and held: as low as the foot stands on it, so flat and broad it is, and it hardly turns, whatever the rest of her does; when the foot goes it fills out again."""
        p = pl.pose(t)
        s = boss.at(t)
        held = 1 - ease(t, free - .02, free + .12)
        if s and t < free + .3:
            for _ in range(3):                      # (she turns at the waist, her back end keeps its way)
                q = T.sub(middle(p), T._wo(y.world('gaster_front', y.model.by['gaster_front']['pivot'], p)))
                g = ph + .2 * swing(t)
                e = T.turn_to(g, T.heading((-q[0], 0, -q[2]))) - g
                r, o, z = p['petiole']
                p['petiole'] = ((r[0], r[1] - e * held, r[2]), o, z)
            k = 1 - clamp((s.tip('r1')[1] - .0095) / .017) if t < free - .03 else 1 - ease(t, free, free + .30)
            r, o, _ = p['gaster_front']
            z = (1 + .30 * k, 1 - .50 * k, 1 + .08 * k)
            p['gaster_front'] = (r, o, z)
            low = min(T._wo(y.world(b, q, p))[1] for b, B in boxes for q in _corners(y.kind, b, B))
            p['gaster_front'] = (r, (o[0], o[1] - k * (low - .001) / y.u, o[2]), z)
        return p

    def astray(t):
        """How far from its place under the foot her back end would be."""
        q, f = middle(pressed(first, min(t, free))), boss.at(1.0).tip('r1') if boss.at(0) else (px, 0, pz)
        return q[0] - (f[0] - .012), q[2] - (f[2] - .019)
    off_x, off_z = (table(lambda t, i=i: astray(t)[i], -.3, free, 60, 1) for i in (0, 1))

    def true(t):
        (x, z, h), k = path(t), 1 - ease(t, off, off + .4)
        return x - off_x(min(t, free)) * k, z - off_z(min(t, free)) * k, h
    pl = Player(y, true, c.T1, words=words, legs=legs, touch=touch, seed=.35)
    c.add(y, lambda t: pressed(pl, t))
    for i, (x, z, t0, v, kind) in enumerate(((-.40, .02, 3.20, .50, 'small'), (-.42, .14, 3.45, .48, 'small'))):       # not before the foot is gone does anybody run by
        c.go(kind, steady(x, z, 88, v, .012, i * .3, t0), seed=i * .31, words=lambda t: dict(up_=-.3, head=(4, 0, 0), jaws=6))


ROW = {'n': ('medium', 1.04, .30, 288), 'o': ('small', .95, .07, 280), 'p': ('small', 1.12, -.06, 276), 'q': ('medium', .92, -.24, 262), 's': ('small', .20, 1.02, 342), 'u': ('medium', .00, .99, 350), 'v': ('small', .42, 1.06, 330),
       'w': ('small', 1.06, .50, 296)}


@shot
def dare(c, boss):
    # nobody. .5-1.2 heads go from one to the other; the young one shuffles 1.25-1.75, puts her head down, 1.95 off, flat and fast; the broken one looks after her 2.2-2.7, one heavy step 2.75-3.35
    r1 = _pin()
    goal = (r1[0] + .06, r1[2] + .05)
    P = [(.60, .86), (.50, .78), (.28, .60), goal]
    way = trail(P, [(1.93, 0), (2.10, .02), (2.35, .14), (3.5, .94), (4.0, 1.0)])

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


@shot
def ring(c, boss):
    # so that one does not lose them: the young one runs on to the old one, 0-1.1, turns round beside her and looks back at it; the old one lifts her head as she passes
    way = trail([(.36, .50), (.50, .72), (.60, .86)], [(-.3, -.1), (0, 0), (.8, .95), (1.1, 1.0), (9, 1.0)])

    def path(t):
        x, z, h = way(t)
        return x, z, mix(h, T.turn_to(h, 318), ease(t, .8, 1.35))
    c.go(c.bug('small', 'young'), path, words=lambda t: plus(times(LOOK_UP, .35 * ease(t, 1.2, 1.6)), fee(t, .3)), seed=.35)
    c.go(c.bug('soldier', 'broken'), lambda t: (.70, .54, 300 + 3 * noise(.5 * t, 1)), words=lambda t: plus(dict(head=(3 + 8 * pulse(t, .5, .3, .8), 0, 0), jaws=16), fee(t, .7, 18, 26, .8, .55)), seed=.6)
    c.rooms.append(lambda t: [(.70, .54, .24), (.80, .72, .20), (.60, .86, .13), (.50, .72, .10), (.40, .56, .10)])


# --- the count -------------------------------------------------------------------------------------------------------------------------------
YOUNG_H = 300.0                                     # she stands to the right of the foot: we see her from the side
STAND = {'count_a': (.66, .45, 304), 'count_b': (.64, .46, 302), 'count_c': (.52, .57, 310)}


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
    h = hanging(c, boss, t0=-.8)
    for i, d in enumerate(h.D):                     # after the biggest crack she swings out on our side of the leg, not behind it: one sees that she is still there
        t = h.t0 + i / 240
        k = .85 * ease(t, 1.55, 1.64) * (1 - ease(t, 1.74, 1.94))
        if k > 0:
            h.D[i] = d = T.unit(mix(d, (-.82, -.38, .43), k))
            h.U[i] = T.unit(T.sub(h.U[i], T.mul(d, T.dot(h.U[i], d))))
    for i, (part, k, ang, tr, more) in enumerate((('tarsus', .80, 95, .33, (.45, 0, .1)), ('tarsus', .26, 120, .63, (0, 1.55, 0)), ('tarsus', .66, 180, .90, (.75, .1, 0)), ('tibia', .80, 40, .955, (.55, .7, .2)),
                                                  ('tarsus', .10, 60, 1.17, (.1, 1.5, -.2)), ('tibia', .55, 150, 1.465, (.9, .3, 0)), ('tibia', .42, -20, 1.50, (.1, -.3, .1)))):
        if i in (1, 4):                             # (as many as hang on it at the end of count_a)
            continue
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
    # the foot comes: they rise on their hind legs, reach, jaws wide; it stands still over them 1.15-1.34, they stretch; 1.24-1.3 three of them BITE it; it is snatched away ~1.43: five snap at nothing, two lose their hold, the third goes up with it, lets go .22 later, comes down on her back beside the others and kicks
    y = lambda t: boss.at(t).tip('l1')[1]  # noqa: E731
    low = min((y(i / 60), i / 60) for i in range(0, 120))
    gone = when(lambda t: y(t) > low[0] + .03, low[1], 2.0)
    p = boss.at(low[1]).tip('l1')
    n = 8
    eye = T.heading((-.02 - p[0], 0, -.03 - p[2]))           # towards the camera the ring is open: one looks in between two of them
    BITE, UPWARD = {1: 1.27, 3: 1.24, 5: 1.30}, 3
    reach = .066                                    # so far from the foot stands one who bites it, on her hind legs
    skins = {}
    if boss.at(0):
        for i in BITE:
            hh = eye + 40 + 280 * i / (n - 1) + 5 * math.sin(4 * i) + 180
            skins[i] = bitten(boss, 'l1', grab(boss.at(1.3), 'l1', hh, .074), .003)

    def holding(i, bite):
        def f(t):
            u = clamp(t, bite, gone)                # (the place in the air where the foot is or was)
            return skins[i](u), ease(t, bite - .07, bite) * (1 - ease(t, gone - .005, gone + .03))
        return f if i != UPWARD else lambda t: (skins[i](t), ease(t, bite - .07, bite))

    def torn(pl, q):
        a, t0, t1 = pl.a, gone - .02, gone + .22
        pl.pose(t0)
        f0, up0 = a.frame[1], a.frame[2]
        up = Hung(a, q, lambda t: T.unit(T.add(T.mul(f0, -1), (0, -.3, 0))), t0, t1 + .1, T.mul(f0, -1), up0)
        up.pose(t1)
        pos1, f1, u1 = a.frame
        G = 9.8 * .55
        goal = (p[0] - .145, 0, p[2] + .125)         # in front of the ring, where one sees her
        v = [0, .25, 0]
        T2 = (v[1] + math.sqrt(v[1] ** 2 + 2 * G * (pos1[1] - .025))) / G
        v[0], v[2] = (goal[0] - pos1[0]) / T2, (goal[2] - pos1[2]) / T2
        side = T.unit(T.cross(f1, u1))
        flat = T.unit((f1[0], 0, f1[2])) if abs(f1[1]) < .95 else ahead(60)

        def pose(t):
            if t <= t0:
                return pl.pose(t)
            if t <= t1:
                k = ease(t, t0, t0 + .06)
                return up.pose(t, pl.w.feet(t0), k)
            x = min(t - t1, T2)
            c_ = T.thrown(pos1, tuple(v), x)
            k = smooth(x / T2)
            f = T.unit(mix(f1, flat, k))            # she comes down on her back
            u = mix(u1, (0, -1, 0), k)
            u = T.unit(T.add(T.sub(u, T.mul(f, T.dot(u, f))), side, .5 * math.sin(math.pi * k)))
            u = T.unit(T.sub(u, T.mul(f, T.dot(u, f))))
            hop = .012 * abs(math.sin(math.pi * clamp((t - t1 - T2) / .16)))
            pos = (c_[0], c_[1] + hop, c_[2])
            m = lambda j: math.sin(9 * t + 2 * j)  # noqa: E731
            w = dict(jaws=26 + 8 * m(5), head=(12 * m(0), 14 * m(1), 0), belly=(-12 + 9 * m(2), 11 * m(3), 0), **fee(t, .5, 30, 40, 1.2))
            L = loose(a, pos, f, u, 2.1 * t, .5, 1.0, .3, wide=1.3)
            z = a.stand(pos, f, u, feet=L, **w)
            y_ = lowest(a, z)
            return z if y_ > .004 else a.stand(T.add(pos, UP, .004 - y_), f, u, feet=L, **w)
        return pose
    for i in range(1, n):                           # (number 0 would stand under its body)
        ang = eye + 40 + 280 * i / (n - 1) + 5 * math.sin(4 * i)
        d, far = ahead(ang), .102 + .006 * math.sin(3 * i)
        h, sd, late = ang + 180 + 8 * math.sin(7 * i), i * .37 + .1, .05 * ((i * .618) % 1)
        snap = gone + .02 + late
        a = c.bug('small', f'h.u{i}')

        bite = BITE.get(i)                          # when she bites (None: she only snaps)
        near = 0 if bite is None else far - reach

        def path(t, d=d, h=h, far=far, sd=sd, gone=gone, late=late, near=near):
            r = far + .008 * noise(1.4 * t, sd) * (1 - (near > 0) * ease(t, .8, 1.1)) - max(.012, near) * ease(t, .85, 1.22) + max(0, near - .012) * ease(t, gone + .1, gone + .5) - .012 * pulse(t, gone + late, .06, .3)
            return p[0] + d[0] * r, p[2] + d[2] * r, h + 5 * noise(1.1 * t, sd + 2)

        def stretch(t, sd=sd, gone=gone, late=late):
            k = .45 + .5 * ease(t, .1 + late, .62 + late) + .05 * noise(2 * t, sd) - .14 * pulse(t, .80 + late, .10, .2)
            return k + .25 * ease(t, .95 + late, gone) + .22 * pulse(t, gone + late, .05, .10) - .75 * ease(t, gone + .12 + late, gone + .45 + late)

        def words(t, stretch=stretch, sd=sd, snap=snap, i=i, bite=bite):
            k = stretch(t)
            tr = math.sin(2 * math.pi * 7 * t + i) * clamp(k)
            j = mix(30 + 12 * clamp(k), 0, ease(t, snap, snap + .035)) + 10 * ease(t, snap + .3, snap + .7)
            nod = pulse(t, snap, .04, .16)
            if bite is not None:
                j = track(t, [(bite - .5, 40), (bite - .06, 46), (bite, 13), (gone, 13), (gone + .05, 34), (gone + .4, 12)])
                nod = .6 * pulse(t, bite, .05, .14)
                tr += 2.5 * math.sin(2 * math.pi * 9 * t + i) * ease(t, bite, bite + .05) * (1 - ease(t, gone, gone + .1))
            return plus(dict(pitch=24 * k + .8 * tr, up_=1.5 * k, slide=(0, -1.0 * k), chest=(20 * k, 0, 0), head=(26 * k - 22 * nod, 6 * noise(t, sd), 0), waist=(-10 * k, 0, 0), belly=(-16 * k, 5 * tr, 0), jaws=j), fee(t, sd, 30, 34, .8, 1.3))

        def legs(t, stretch=stretch, i=i):
            k = clamp((stretch(t) - .2) / .5)
            return {l: ((.3 * w, 3.6 + 1.5 * math.sin(9 * t + 2 * i + w), 1.6 + 1.3 * math.cos(7.7 * t + i + 1.4 * w)), k) for l, w in (('l1', 1), ('r1', -1))}
        pl = Player(a, path, c.T1, words=words, legs=legs, seed=sd, floor=True, hold=None if bite is None else holding(i, bite))
        c.add(a, torn(pl, skins[i]) if i == UPWARD else pl.pose)
    hanging(c, boss, t0=-.8, floor=.05)
    c.rooms.append(lambda t: [(p[0], p[2], .19), (.22, .10, .13), (.10, .04, .12), (-.02, -.03, .16)])         # (the rider hangs just above the picture)


shot(under_)


def scratch(c, boss):
    """What the sliding foot does to the ground: two dark grooves behind it, piece by piece as it goes over the place, and crumbs before it at each of the three pulls."""
    if not boss.at(0):
        return
    P = [(t, boss.at(t).tip('r1')) for t in (.25 + i / 120 for i in range(138))]
    way, step_ = 0.0, .009
    n, last = 0, P[0][1]
    for (t0, p), (t1, q) in zip(P, P[1:]):
        d = (q[0] - p[0], 0, q[2] - p[2])
        way += T.length(d)
        if way >= n * step_ and T.length(d) > 1e-5:
            g = T.Thing('groove', [T.cube((x - .0045, 0, -.007), (x + .0045, .0006, .007)) for x in (-.013, .013)], T.paint((78, 74, 88)), f'groove{n}')
            at, f = (p[0], .0004 + .0003 * (n % 2), p[2]), T.unit(d)
            c.add(g, lambda t, g=g, at=at, f=f, t0=t0: g.put(at, f) if t >= t0 else None)
            n += 1
    r = T.dice(21)
    for i in range(30):
        t0 = (.34, .80, .80, 1.20, 1.23, 1.27)[i % 6] + .05 * r()
        p, d = boss.at(t0).tip('r1'), T.unit(T.sub(boss.at(1.36).tip('r1'), boss.at(.3).tip('r1')))
        w = 2.2 * (r() - .5)
        v = T.about(d, UP, math.degrees(w))
        s = .12 + .30 * r()
        crumbling(c, f'scrape{i}', (p[0] + .024 * v[0], 0, p[2] + .024 * v[2]), (s * v[0], .22 + .45 * r(), s * v[2]), t0, .16 + .26 * r(), i)


def landing(c, boss):
    """Where it comes down: crumbs under the body and the three feet; of those who waited there some jump back, some are thrown."""
    if not boss.at(0):
        return
    r = T.dice(33)
    feet = {l: boss.at(2.5).tip(l) for l in ('l1', 'l2', 'l3', 'r1')}
    for i in range(56):
        l, t0 = (('l1', 2.02), ('body', 2.05), ('l2', 2.08), ('body', 2.05), ('l1', 2.02), ('l3', 2.16), ('body', 2.05))[i % 7]
        w = 2 * math.pi * r()
        if l == 'body':
            o = (-.03 + .13 * math.cos(w), 0, .10 + .14 * abs(math.sin(w)))
        else:
            o = T.mul(feet[l], 1 - .35 * r() ** 2)
        s = .06 + .5 * r()
        crumbling(c, f'fall{i}', (o[0] + .025 * math.cos(w), 0, o[2] + .025 * math.sin(w)), (s * math.cos(w), .4 + 1.05 * r(), s * math.sin(w)), t0 + .02 * r(), .3 + .6 * r(), i)
    thrown = (('l1', -.02, .085, (.04, 1.50, .16), 1.0, (1, .2, .3)), ('l1', .08, .03, (.42, 1.45, .12), -1.5, None), ('l1', .03, -.09, (.30, 1.95, -.04), -1.0, (.3, .2, 1)),
              ('l2', .09, .02, (.45, 1.60, -.10), 1.5, None), ('l2', -.02, -.09, (.10, 1.70, -.30), 1.0, (.6, .3, -1)))
    look = lambda sd: lambda t: plus(times(LOOK_UP, 1 + .15 * noise(1.3 * t, sd)), dict(jaws=22 + 12 * noise(2 * t, sd)), fee(t, sd, 26, 30, .8))  # noqa: E731
    for i, (l, dx, dz, v, turns, axis) in enumerate(thrown):
        x, z = feet[l][0] + dx, feet[l][2] + dz
        h = T.heading((-dx, 0, -dz))
        p = Player(c.bug('small', f'h.f{i}'), lambda t, x=x, z=z, h=h: (x, z, h), c.T1, words=look(.3 * i), seed=.3 * i, floor=True)
        Flyer(c, p, 2.025 + (.06 if l == 'l2' else 0), v, turns, axis or ahead(h), ((.08, .02), (.16, -.02), (.22, -.10)), .10, .3 * i + .1, 'stagger' if i == 0 else None)
    for i, (l, dx, dz) in enumerate((('l1', -.09, .12), ('l1', .13, .08), ('l1', .15, -.03), ('l1', .05, .16), ('l2', .14, -.06), ('l2', .06, -.15))):
        o, n, sd = feet[l], math.hypot(dx, dz), .4 + .23 * i
        t0 = 1.74 + .05 * (i % 3)
        away = lambda t, t0=t0, n=n, i=i: n + (.10 + .02 * (i % 3)) * ease(t, t0, t0 + .24) - (.09 + .015 * (i % 2)) * ease(t, 2.75 + .13 * i, 3.6 + .1 * i)  # noqa: E731
        h = T.heading((-dx, 0, -dz))
        low = lambda t, t0=t0: ease(t, t0 - .04, t0 + .08) * (1 - ease(t, 2.6, 3.1))  # noqa: E731
        c.go(c.bug('small', f'h.j{i}'), lambda t, o=o, a=away, dx=dx / n, dz=dz / n, h=h: (o[0] + dx * a(t), o[2] + dz * a(t), h),
             words=lambda t, w=look(sd), low=low, t0=t0: plus(times(w(t), 1 - ease(t, t0, t0 + .15)), times(FLAT, low(t)), dict(jaws=14, up_=.9 * pulse(t, 2.05, .04, .12))), seed=sd, floor=True)
    c.rooms.append(lambda t: [(feet['l1'][0], feet['l1'][2], .28), (feet['l2'][0], feet['l2'][2], .26)])


@shot
def slip(c, boss):
    # tugs at .50, 1.00 (a little, a little), each with all of her; 1.5 it gives: head over heels backwards she goes, 1.56-2.35; sits there; looks up at what she has done; 3.4 on her feet
    base = boss.at(0)

    def pull(t, w):
        k = sum(ease(t, a - .24, a) * (1 - ease(t, a + .14, a + .30)) for a in (.54, 1.04)) + ease(t, 1.26, 1.48) * (1 - ease(t, 1.9, 2.1))
        return max(.25 * w, k)
    h0 = 290.0
    g = grab(base, 'r1', h0, .019)
    q = bitten(boss, 'r1', g)
    y = c.bug('small', 'young')
    end = q(2.3)
    d = ahead(h0)
    e0 = (end[0] - d[0] * .125, end[2] - d[2] * .125)
    gone = 1.55
    after = lambda t: (e0[0], e0[1], h0 + 22 * ease(t, 3.4, 3.8))  # noqa: E731
    sit = lambda t: ease(t, 2.36, 2.52) * (1 - ease(t, 3.30, 3.55))  # noqa: E731

    def words(t):
        s, w = sit(t), tugging(.3, 1.0, 1.0, pull)(t)
        k = (pull(t, 0) - .30 * pulse(t, .22, .15, .06) - .30 * pulse(t, .74, .12, .06)) * (1 - ease(t, 1.9, 2.0))         # before each tug she leans in, then throws herself back
        w = plus(w, dict(pitch=11 * k, up_=-.55 * k, chest=(-6 * k, 0, 0), head=(-9 * k, 0, 0), belly=(-7 * k, 0, 0)))
        stop = 1 - ease(t, gone, gone + .1)
        look = ease(t, 2.6, 2.95)
        bounce = pulse(t, 2.44, .05, .16)
        o = plus(times(w, stop), dict(pitch=31 * s + 4 * bounce, up_=.3 * s, chest=(9 * s, 0, 0), head=(8 * s * (1 - look) + 20 * look * s + 16 * look * (1 - s), 7 * pulse(t, 3.05, .2, .3), 0), waist=(-9 * s, 0, 0), belly=(-17 * s - 6 * bounce, 0, 0)))
        f, z = fee(t, .3, 22, 30, .7), fee(t, .3, 34, 28, .5, .8)
        return plus(o, {n: mix2(f[n], z[n], ease(t, 2.3, 2.6)) for n in f})

    def legs(t):
        s = sit(t)
        return {l: ((.8 * w, 2.6 + .5 * math.sin(4 * t + w), 1.2 + .5 * math.cos(3 * t + 2 * w)), s) for l, w in (('l1', 1), ('r1', -1))} | {l: ((.5 * w, 0, 1.4), s) for l, w in (('l2', 1), ('r2', -1))}
    pl = gnawer(c, y, q, h0, words=words, off=gone, more=after, seed=.35, legs=legs, floor=True, lead=lambda t: .004 + .016 * pull(t, 0))
    c.L[-1] = (y, tipped(pl, gone + .02, 2.36))
    scratch(c, boss)
    landing(c, boss)
    c.rooms.append(lambda t: [(*(lambda p: (p[0], p[2]))(boss.at(t).tip('r1')), .20), (.16, .56, .16), (.24, .70, .16), (.34, .86, .18), (.42, 1.0, .2)])
    hanging(c, boss, t0=-.8, floor=lambda t: mix(.055, .034, ease(t, 2.3, 2.6)), brake=60.0, still=2.45)


# --- the end ---------------------------------------------------------------------------------------------------------------------------------
class OnBack(T.Walker):
    """She walks on its back. Her path is in the spider's own model units: path(t) -> (left, forward, heading; 0 looks the way it looks, + to its right). Beside the hull it goes down steeply to the ground."""

    def __init__(self, bug, boss, path, t0, t1, soft=0.0, **k):
        """soft: seconds before and after over which the slope under her is evened out (its back has steps)."""
        self.boss, self.own, self.soft = boss, path, soft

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

    def pose(self, t, rise=0.0, grips=None, **more):
        """rise 0 to 1: her front feet off the skin. grips: {leg: (place, 0 to 1)}: this foot is there."""
        s, a = self.boss.at(t), self.a
        F = {}
        for k, (x, y, z) in self.feet(t).items():
            q = self.skin(s, x, z)
            F[k] = (q[0], q[1] + y, q[2])
        for k, (q, m) in (grips or {}).items():
            F[k] = mix(F[k], q, m)
        G, W = {}, [self.path(t + self.soft * i / 4) for i in range(-4, 5)] if self.soft else [self.path(t)]
        for k in SIX:                               # the plane she stands on: under her feet if all were down
            L = [self.skin(s, p[0], p[2]) for p in (a.spot(k, (x, 0, z), ahead(h), wide=.9) for x, z, h in W)]
            G[k] = tuple(sum(q[i] for q in L) / len(L) for i in range(3))
        mid = lambda ks: tuple(sum(G[k][i] for k in ks) / len(ks) for i in range(3))  # noqa: E731
        fore, hind, lf, rt = mid(('l1', 'r1')), mid(('l3', 'r3')), mid(('l1', 'l2', 'l3')), mid(('r1', 'r2', 'r3'))
        f, side = T.unit(T.sub(fore, hind)), T.unit(T.sub(lf, rt))
        up = T.unit(T.cross(f, side))
        L = [self.skin(s, x, z) for x, z, _ in W]
        c = tuple(sum(q[i] for q in L) / len(L) for i in range(3))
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


BITES = -5.0                                        # so far forward on its back she stands when she bites, head down before the front wall of its back body


def braced(s):
    """Her front feet against the front wall of its back body."""
    return {k: (s.on_back(l, -4.1, 'abdomen')[0], 1.0) for k, l in (('l1', 2.9), ('r1', -2.9))}


@shot
def last(c, boss):
    # her feelers go over the skin and find the gap between its two bodies (.05-.50); she comes a step nearer (.25-.70), her front feet braced against the wall of its back body, so that the gap stays free to see; head up and
    # jaws wide .38-.66, a moment so; down into the gap, still open, .77-.92; the jaws shut .95-1.06, with all her weight; holds, digs in deeper once 1.6; opens 2.20-2.6 (`fold` goes on from here: BITES is where she stands then)
    b = c.bug('soldier', 'broken')
    seam = lambda t: boss.at(t).on_back(.1, -1.9, 'body')[0]  # noqa: E731
    w = OnBack(b, boss, lambda t: (.2, BITES - 2.0 * (1 - ease(t, .25, .70)), 2 + 1.5 * noise(.5 * t, 2)), -.2, c.T1 + .2, seed=.6, soft=.16)

    def pose(t):
        s = boss.at(t)
        lift, bite, go = ease(t, .38, .66), clamp((t - .77) / .15) ** 2, ease(t, 2.20, 2.60)
        feeling = ease(t, -.05, .1) * (1 - ease(t, .42, .60))
        j = pulse(t, .95, .06, .30) + .7 * pulse(t, 1.58, .07, .30)
        work = bite * (1 - go) * math.sin(2 * math.pi * 3.1 * t) * (1 - ease(t, 1.4, 1.9))
        kw = dict(pitch=-3 * bite * (1 - go), chest=(4 + 13 * lift * (1 - bite) - 7 * bite * (1 - go) + 1.5 * work, 2 * work, 0), head=(-9 + 13 * go - 24 * feeling + 21 * lift * (1 - bite) - 13 * bite * (1 - go) - 2 * work, 4 * noise(1.5 * t, 1) * (1 - bite) + 4 * work, 0),
                  up_=-.75 + .15 * lift * (1 - bite) - .25 * bite * (1 - go), slide=(0, -.8 * lift * (1 - bite)), belly=(-6 * lift + 12 * j + 4 * bite, 0, 0),
                  jaws=mix(mix(14, 48, lift), 7, ease(t, .97, 1.12)) + 13 * go, grips=braced(s),
                  **fee(t, .7, mix(34, 48, bite), 36, .5, .8))
        p = w.pose(t, **kw)
        k = ease(t, .79, .92) * (1 - ease(t, 2.2, 2.5))
        if k > 0:
            q = T.add(seam(t), (0, -.006 - .013 * ease(t, .95, 1.06) - .006 * ease(t, 1.52, 1.62), 0))
            pos, f, up = b.frame
            m = mix((0, 0, 0), T.sub(q, b.jaw(p)), k)
            m = (m[0], max(m[1], -.014), m[2])      # (the head goes down, not the whole of her into its back)
            W = plus(w.words(t), {n: v for n, v in kw.items() if n != 'grips'})
            p = b.stand(T.add(pos, m), f, up, feet=w.foothold, **W)
        for side, (l, f, a0) in (('r', (-1.6, -1.4, .10)), ('l', (1.6, -1.4, .28))):
            if feeling > 0 and side != b.broken:
                n = boss.at(t).on_back(l + .9 * math.sin(6 * t), f + .5 * math.sin(9 * t + a0))
                if n:
                    feel(b, p, side, T.add(n[0], n[2], .004 + .012 * max(0, math.sin(15 * t))), feeling)
        return p
    c.add(b, pose)


@shot
def fold(c, boss):
    # the broken one stands as `last` left her, head down over the gap, takes a step back .15-1.3 and lifts her head; then she stays on its back, quite still; 4.3-5.3 her big head sinks. The young one comes in at the front from the right 1.9-4.1, stops once 2.75, feels the foot:
    # left 4.40, right 4.66, left 4.95; then nothing of her moves any more
    b = c.bug('soldier', 'broken')
    w = OnBack(b, boss, lambda t: (.2, mix(BITES, -7.45, ease(t, .15, 1.3)), 2 + 1.2 * noise(.3 * t, 2)), -.2, c.T1 + .2, seed=.6, soft=.20)

    def old(t):
        up, low, br = 1 - ease(t, 0, 1.1), ease(t, 4.30, 5.35), math.sin(2 * math.pi * .4 * t)
        look = 7 * noise(.35 * t, 2) * (1 - low) - 9 * ease(t, 2.6, 3.5) * (1 - .4 * low)         # (she has seen who comes)
        return w.pose(t, grips=braced(boss.at(t)), head=(4 * up + 7 * (1 - up) - 27 * low + .8 * br, look, 0), chest=(3 - 11 * low + .8 * br, .3 * look, 0), up_=.15 - .9 * up + .12 * br - .35 * low,
                      belly=(-2 * up, 0, 0), jaws=20 * up + 9 * (1 - up) - 5 * low, **fee(t, .7, mix(18, -12, low) + 30 * up, 26, mix(.6, .25, low), .5))
    c.add(b, old)
    g = max(range(0, 360, 15), key=lambda g: (lambda n: n[0] + .4 * n[2] - .3 * n[1])(boss.at(4.7).on_leg('r1', 'tarsus', .45, g)[2]))
    skin = lambda t, k: boss.at(t).on_leg('r1', 'tarsus', k, g)[0]  # noqa: E731   the side of its foot that we see: its feeler (palp) lies behind, she stays on our side of it
    f = skin(4.7, .45)
    h = 286.0
    e = ahead(h)
    P = [(.72, .66), (.46, .52), (.25, .37), (f[0] - e[0] * .081, f[2] - e[2] * .081)]
    way = trail(P, [(1.0, -.45), (1.9, .10), (2.65, .47), (2.80, .485), (3.05, .50), (4.05, 1.0), (9, 1.0)])         # (a short stop 2.7-3.0: there it is)

    def path(t):
        x, z, H = way(t)
        return x, z, mix(T.turn_to(h, H), h, ease(t, 3.5, 4.05))

    def words(t):
        up = ease(t, 2.60, 2.78) * (1 - ease(t, 3.0, 3.2))
        n = ease(t, 5.05, 5.6)
        return plus(times(LOOK_UP, .5 * up), dict(head=(3 + 6 * pulse(t, 3.8, .3, .5) - 8 * n, 0, 0), chest=(-2 * n, 0, 0), up_=-.3 * ease(t, 3.0, 3.3) * (1 - ease(t, 3.9, 4.2)) - .45 * n, jaws=2),
                    fee(mix(t, 5.3, ease(t, 5.0, 5.6)), .3, mix(6, -4, n), 12, mix(.6, .25, n), 1.1))

    def touch(t):
        tap = lambda a: pulse(t, a - .13, .13, .17)  # noqa: E731
        return [('l', skin(t, .62), tap(4.40) + tap(4.95)), ('r', skin(t, .38), tap(4.66))]
    c.go(c.bug('small', 'young'), path, words=words, touch=touch, seed=.35)
    c.rooms += [lambda t: [(*way(t)[:2], .10), (*way(t + .5)[:2], .10), (*way(t + 1)[:2], .10), (f[0] + .09, f[2] + .04, .10)]]


# --- home -----------------------------------------------------------------------------------------------------------------------------------------
class Pole:
    """A leg of the spider on its way home, high and slanting like a long pole, the knee its highest point: the big one goes under its foot end, her head thrown up, her jaws round it from below; behind, a small one on
    stretched legs has the lower rim of the cut end in her jaws; a second one hurries along on our side. lost: (from, to): the small one at the end has lost it."""

    def __init__(self, c, leg, x, z, v, seed, lost=None):
        self.L, self.leg, self.lost, self.seed = T.Leg(leg, f'pole.{leg}'), leg, lost, seed
        a, b, d = c.bug('soldier', f'h.{leg}big'), c.bug('small', f'h.{leg}small'), c.bug('small', f'h.{leg}side')
        self.zz = lambda t: z + .008 * math.sin(1.9 * t + 6 * seed)  # noqa: E731
        go = lambda t: x + v * t + .010 * math.sin(2 * math.pi * .55 * t + 5 * seed)  # noqa: E731
        way = lambda t: (go(t), self.zz(t), 95 + 2 * math.cos(1.9 * t + 6 * seed) + (10 * ease(t, lost[0] - .08, lost[0] + .08) * (1 - ease(t, lost[1] + .1, lost[1] + .5)) if lost else 0))  # noqa: E731   (her body a little beyond it, her jaws under it)

        def aw(t):
            o = plus(dict(up_=1.55 + .20 * math.sin(2 * math.pi * 1.1 * t + 6 * seed), pitch=9 + 1.2 * math.sin(2 * math.pi * .55 * t + seed), chest=(11, 0, 0), head=(24 + 2 * math.sin(2 * math.pi * 1.1 * t + 6 * seed + 1), 0, 0), jaws=17, belly=(-4, 3 * math.sin(2.6 * t + seed), 0)), fee(t, seed, 4, 46, .5, .7))
            if lost:                                # she feels the jerk
                o = plus(o, dict(pitch=-3 * pulse(t, lost[0] + .10, .06, .3), up_=-.5 * pulse(t, lost[0] + .10, .06, .35)))
            return o
        self.A = Player(a, way, c.T1, words=aw, seed=seed)
        self.twin = Player(T.Bug('soldier', 'twin'), way, c.T1, words=aw, seed=seed)         # who is asked where the jaws are at other moments: an ant is where she was last put
        lies = functools.lru_cache(4096)(self._pose)

        def pose(t):                                # (and the leg IS there then: on_leg may be asked)
            p, self.L.at, self.L.lift, self.L.yaw = lies(t)
            return self.L.set(p)
        self.pose = pose
        self.pose(0.0)
        rim = max(range(0, 360, 15), key=lambda g: (lambda n: .72 * n[2] - .70 * n[1])(self.L.on_leg(leg, 'femur', .02, g)[2]))

        def end(t):                                 # the lower rim of the cut, on our side
            self.pose(t)
            q = self.L.on_leg(leg, 'femur', .02, rim)
            return T.add(q[0], q[2], -.003)

        def hold1(t):
            return end(t), 1 - ease(t, lost[0] - .01, lost[0] + .04) * (1 - ease(t, lost[1] - .04, lost[1] + .05)) if lost else 1.0

        def way1(t):
            q = end(t)
            X, Z, H = q[0] - .044, q[2] + .003 * math.sin(2.6 * t + seed), 90 + 3 * math.sin(2.6 * t + 3 * seed)
            if lost:                                # she stumbles, stands, looks, and runs after it
                t0, t1 = lost
                X -= flow(t, [(t0 - .12, 0), (t0 + .10, .03), (t0 + .55, .118), (t0 + .72, .125), (t1 - .05, .0), (t1 + .2, 0)])
            return X, Z, H

        def bw(t):
            w = plus(dict(pitch=12, chest=(13, 0, 0), head=(20, 0, 0), up_=1.6, jaws=18, belly=(3 * math.sin(5 * t), 7 * math.sin(2.6 * t + seed), 0)), fee(t, seed + .4, 0, 40, .8))
            if lost:
                t0, t1 = lost
                f, r = pulse(t, t0 - .10, .12, .30), ease(t, t0 + .5, t0 + .6) * (1 - ease(t, t1 - .1, t1))
                o = ease(t, t0, t0 + .1) * (1 - ease(t, t1, t1 + .24))
                w = plus(w, dict(pitch=-14 * f - 9 * o, head=(-16 * f - 14 * o + 8 * r, 12 * pulse(t, t0 + .25, .1, .2), 0), up_=-1.0 * f - 1.0 * o, jaws=18 * pulse(t, t0, .06, .3) + 16 * ease(t, t1 - .3, t1 - .1) * (1 - ease(t, t1 - .02, t1 + .03)), chest=(-9 * o, 0, 0)))
            return w

        def way2(t):                                # beside it, in little spurts
            return go(t) - .19 + .020 * math.sin(1.7 * t + 9 * seed), z + .088 + .008 * math.sin(2.1 * t + 4 * seed), 90 + 6 * math.sin(2.1 * t + 4 * seed)
        up2 = lambda t: .5 + .5 * math.sin(1.7 * t + 9 * seed + 1) if not lost else max(.3, ease(t, lost[0] + .05, lost[0] + .25))  # noqa: E731   (she looks up to it)
        c.add(a, self.A.pose)
        c.add(b, Player(b, way1, c.T1, words=bw, hold=hold1, seed=seed + .5).pose)
        c.add(d, Player(d, way2, c.T1, words=lambda t: plus(dict(pitch=5 * up2(t), chest=(6 * up2(t), 0, 0), head=(12 * up2(t), 14 * up2(t), 0), jaws=6, belly=(3, 6 * math.sin(2.9 * t + seed), 0)), fee(t, seed + .7, 20, 30, .9)), seed=seed + .23).pose)
        c.add(self.L, self.pose)

    def _pose(self, t):
        L, seed = self.L, self.seed
        j = self.twin.a.jaw(self.twin.pose(t))
        m = (j[0], j[1] + .003, j[2])               # what she has between her jaws
        y = .075 + .005 * math.sin(2 * math.pi * 1.1 * t + 3 * seed)
        z = self.zz(t - .6) + .012 * math.sin(2.3 * t + 5 * seed)
        k = 0
        if self.lost:
            t0, t1 = self.lost
            k = clamp((t - t0) / .13) ** 2 * (1 - ease(t, t1, t1 + .26)) if t0 <= t <= t1 + .26 else 0
            y = mix(y, .021 + .020 * abs(math.sin(math.pi * clamp((t - t0 - .13) / .20))) + .009 * abs(math.sin(math.pi * clamp((t - t0 - .33) / .14))) + .003 * abs(math.sin(9 * t)) + .026 * pulse(t, t1 - .02, .10, .3), k)      # (the last bump is where she catches it)
            z += (.040 + .006 * math.sin(4 * t)) * k
        roll = math.radians(4 * math.sin(2 * math.pi * .55 * t + 9 * seed))
        up, h = (0.0, math.cos(roll), math.sin(roll)), (m[0] - .36, y, z)
        knee = 49 + 2.5 * math.sin(2 * math.pi * 1.1 * t + 6 * seed + 2) + 4 * k     # (it gives with the steps)
        for _ in range(4):                          # (its length is what it is: the foot end is right, the cut end comes where it comes)
            p = L.carry(h, m, up, knee=knee, ankle=12, ka=('femur', .06), kb=('tarsus', .45))
            q = mix(L.on_leg(self.leg, 'tarsus', .45, 0)[0], L.on_leg(self.leg, 'tarsus', .45, 180)[0], .5)
            h = (h[0] + m[0] - q[0], y, z)
        return p, L.at, L.lift, L.yaw


@shot
def legs_home(c, boss):
    # three legs pass like long poles before the sky; on the knee of the middle one the rider. 2.5 she crosses the moon, her head up; 2.8 the small one at its cut end loses it: it drops, bumps twice and drags, the rider is
    # shaken and bites on; the small one runs after it and has it again at 3.85
    lost = 2.8
    Pole(c, 'l4', .545, .13, .24, .25)
    m = Pole(c, 'l1', -.140, .20, .24, .6, lost=(lost, lost + 1.05))
    Pole(c, 'r4', -.83, .13, .24, .85)
    a = c.bug('medium', 'rider')

    def pose(t):
        m.pose(t)
        j = pulse(t, lost + .10, .05, .22) + .5 * pulse(t, lost + .37, .05, .2) - .4 * pulse(t, lost + 1.05, .12, .25)
        n = math.sin(2 * math.pi * 1.1 * t)
        chew = math.sin(2 * math.pi * .7 * t)
        return clinging(a, m.L, 'l1', 'tibia', .45, 0, down=True, lift=.004 * j, head=(-6 + 24 * pulse(t, 2.45, .45, .4) - 18 + 3 * chew - 6 * j, 7 * noise(.8 * t, 3), 0), chest=(-3 - 4 * j, 0, 0), jaws=11 + 2 * chew, belly=(3 * n + 15 * j, 5 * noise(t, 5) + 6 * math.sin(2 * math.pi * .55 * t + 5.4 + math.pi), 0), up_=.12 * n - .7 * j, **fee(t, .8, 44, 26, .7, .8))
    c.add(a, pose)
    r = T.dice(9)
    for i, (z, v) in enumerate(((-.20, .24), (-.36, .28), (-.52, .25))):
        for n in range(4):
            sd = r()
            c.go('medium' if (i + n) % 3 == 0 else 'small', steady(-1.35 + .62 * n + .2 * i + .15 * r(), z, 90, v, .012, sd), seed=sd, words=lambda t: dict(jaws=5))


@shot
def fang(c, boss):
    # the young one comes in with the fang 0-1.35; it pulls her over forwards 1.4, bang 1.56 it lies on its bow, hops once, she hangs on it with her behind in the air till 1.9; she heaves it up 1.9-2.5, nearly over backwards, and stands under it before the moon till 4.2; past the old one 5.0-6.0, a feeler on the
    # stump of hers 5.6-5.72; on she marches, the camera with her, the fang swaying before the moon, to the end. The broken one: comes from behind right .9-2.2, looks; 3.4-4.1 steps back and aside, 3.7-4.4 lowers her head; 6.45 lifts it, turns after her, and stays behind
    y, F = c.bug('small', 'young'), T.Fang()
    eye = next(q['cam'] for q in shots_.SHOTS if q['name'] == 'fang')
    X = lambda t: mix(flow(t, [(-1, .43), (0, .61), (1.3, .885), (1.45, .905), (1.75, .925), (2.0, .925), (4.0, .925), (4.6, .97), (5.2, 1.06), (6, 1.2)]), eye(t, None)['from'][0] - .045 + .02 * ease(t, 6.6, 7.6) + .012 * math.sin(2.1 * t), ease(t, 4.5, 5.6))  # noqa: E731   from 5 on
    Z = lambda x: flow(x, [(.3, .625), (.61, .635), (.80, .645), (.93, .65), (1.02, .595), (1.12, .475), (1.18, .452), (1.32, .50), (1.45, .575), (1.60, .60), (2, .60)])  # noqa: E731   the camera goes with her: she stays before the moon

    def way(t):
        x = X(t)
        return x, Z(x), T.heading((.02, 0, Z(x + .01) - Z(x - .01)))
    side = lambda t: .022 * ease(t, 2.42, 2.62) - .022 * ease(t, 2.9, 3.6)  # noqa: E731
    tilt = lambda t: flow(t, [(-.5, 30), (0, 33), (.5, 26), (1.0, 36), (1.35, 46), (1.56, 89), (1.64, 77), (1.73, 87), (1.90, 85), (2.14, 32), (2.36, -9), (2.62, 9), (2.9, 1), (3.4, 6), (4.0, 2), (4.4, 15), (4.8, 20), (5.6, 14), (6.0, 3), (6.35, 9), (6.7, 0), (7.05, 8), (7.4, 0), (7.9, 4), (8.4, 1), (10, 1)])  # noqa: E731
    lean = lambda t: flow(t, [(0, 3), (.6, -6), (1.1, 4), (1.5, -4), (2.1, 0), (2.50, 13), (2.78, -7), (3.1, 5), (3.6, -3), (4.2, 2), (5, 4), (5.7, -4), (6.1, 6), (6.5, -6), (6.9, 6), (7.3, -5), (7.8, 2), (8.4, 0), (10, 0)])  # noqa: E731   + to us

    hangs = lambda t: ease(t, 1.46, 1.60) * (1 - ease(t, 1.88, 2.06))  # noqa: E731

    def legs(t):
        k = hangs(t)
        return {l: ((.5 * w, 3.4 + 1.3 * math.sin(17 * t + 2 * w), -1.0 + 1.2 * math.cos(15 * t + 3 * w)), k) for l, w in (('l3', 1), ('r3', -1))}

    def words(t):
        a, b = tilt(t), lean(t)
        rush = ease(t, 1.32, 1.50) * (1 - ease(t, 1.85, 2.05))
        over = hangs(t)
        heave = pulse(t, 2.05, .22, .30)
        proud = ease(t, 2.2, 2.7) * (1 - .5 * ease(t, 4.1, 4.5) + .75 * ease(t, 5.7, 6.4))
        dip = pulse(t, 1.98, .08, .30)
        return plus(dict(up_=.55 - .5 * rush + .55 * proud - .7 * dip - .4 * heave, pitch=5 - 9 * rush + 5 * proud + 3 * heave - 21 * over, chest=(8 - .16 * (a - 28) + 9 * over, .12 * b, 0), head=(14 - .40 * (a - 28) + 14 * over, -.10 * b, .5 * b), jaws=17, roll=.18 * b, waist=(0, .1 * b, 0),
                         belly=(9 + 10 * rush - 11 * proud + 6 * dip + 6 * heave - 14 * over + 10 * pulse(t, 1.60, .05, .2), .3 * b, 0)), fee(t, .3, mix(40, 46, proud), mix(38, 34, proud), .8, 1.0))
    BH = 232.0
    bd = ahead(BH)
    bp = trail([(1.225 - bd[0] * .55, .40 - bd[2] * .55), (1.225 - bd[0] * .2, .40 - bd[2] * .2), (1.225, .40)], [(-1, -.8), (.6, .0), (1.9, .90), (2.25, 1.0), (9, 1.0)])

    def bpath(t):
        x, z, h = bp(t)
        k, m = ease(t, 3.40, 3.82), ease(t, 3.70, 4.12)
        return x + .045 * k + .030 * m, z - .100 * k - .040 * m, BH - 5 * ease(t, 3.4, 4.1) - 98 * ease(t, 6.55, 8.1)

    def bw(t):
        low = ease(t, 3.70, 4.40) * (1 - ease(t, 6.45, 7.1))
        see, after = ease(t, 2.0, 2.5) * (1 - ease(t, 3.5, 3.9)), ease(t, 6.4, 7.2)
        look = -14 * see + 5 * noise(.5 * t, 4) * (1 - low) - 14 * low * (1 - after) + 30 * after * (1 - .6 * ease(t, 6.6, 7.9))
        g, f = ease(t, 4.35, 4.80) * (1 - ease(t, 5.85, 6.2)), fee(t, .7, mix(22, 4, low), mix(28, 34, low), .7, .5)
        f['feelers'] = (mix(f['feelers'][0], (48, 14), g), f['feelers'][1])                     # the stump goes out to her
        return plus(dict(head=(2 + 14 * see + 4 * low + 12 * ease(t, 6.45, 7.1), look, -20 * g), chest=(5 * see + 1 * low + 4 * ease(t, 6.0, 6.8), .4 * look, 0), up_=.3 * see - .7 * low + .1 * math.sin(2.2 * t), pitch=-1.5 * low, jaws=16 - 13 * low + 6 * see), f)
    B_ = c.go(c.bug('soldier', 'broken'), bpath, words=bw, seed=.6)

    def stump(t):
        """The end of what is left of the old one's broken feeler."""
        n = f'antenna_{da.SIDE["l"]}_'
        return T._wo(B_.a.world(n + '1', tuple(B_.a.pivot[n + '2']), B_.pose(t)))
    pl = Player(y, shifted(way, dz=side, dh=lambda t: 8 * pulse(t, 2.50, .1, .2) - 5 * pulse(t, 2.95, .3, .5)), c.T1, words=words, seed=.35, touch=lambda t: [('l', stump(t), ease(t, 5.44, 5.58) * (1 - ease(t, 5.72, 5.88)))])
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
