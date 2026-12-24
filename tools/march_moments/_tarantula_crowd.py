"""The many in the fight with the king baboon spider: the ring, those who come in for its feet, climb the standing legs, wait under the lifted ones, and fly.
The ants one knows are in _tarantula_ants.py. How these files go together: _tarantula_act.py.

An ant here is an `Extra`: pieces one after another (Ground, On, Air), each telling where she is, how she stands and where her six feet are; from one to the next she goes over softly, foot by foot.
Nothing is told in seconds of the film where the spider decides: when a leg goes up, when it is shaken hardest, where a foot stands, is asked of the spider's own moves (Legs)."""
import bisect
import functools
import importlib
import math

import _tarantula as T
import _tarantula_board as B

MOVES = {}
POOL = {}
HZ = 60
FEET = ('l1', 'l2', 'l3', 'r1', 'r2', 'r3')


def shot(f):
    MOVES[f.__name__] = f
    return f


def bug(kind, label):
    if label not in POOL:
        POOL[label] = T.Bug(kind, label)
    return POOL[label]


def seconds(name):
    return next(s['seconds'] for s in importlib.import_module('_tarantula_shots').SHOTS if s['name'] == name)


# --- the spider's legs over the whole shot -----------------------------------------------------------------------------
class Legs:
    """Where its feet are through the shot, asked once: foot(leg, t); when one goes up and comes down; how fast its tip is."""

    def __init__(self, boss, T1):
        self.boss, self.t0, self.n = boss, -.5, round((T1 + 1.0) * HZ)
        self.tab = {l: [] for l in T.LEGS}
        for i in range(self.n + 1):
            s = boss.at(self.t0 + i / HZ)
            for l in T.LEGS:
                self.tab[l].append(s.tip(l))
        s = boss.at(0)
        self.long = {(l, p): math.dist(s.on_leg(l, p, 0, 0)[0], s.on_leg(l, p, 1, 0)[0]) for l in T.LEGS for p in T.PARTS}

    def foot(self, leg, t):
        f = T.clamp((t - self.t0) * HZ, 0, self.n - 1e-6)
        i = int(f)
        return T.mix(self.tab[leg][i], self.tab[leg][i + 1], f - i)

    def lifted(self, leg, t, over=.03):
        return self.foot(leg, t)[1] > over

    def up(self, leg, over=.03, least=.3):
        """[(from, to)]: while its foot is off the ground for longer than a step."""
        out, a = [], None
        for i, p in enumerate(self.tab[leg]):
            t = self.t0 + i / HZ
            if p[1] > over and a is None:
                a = t
            if p[1] <= over and a is not None:
                out.append((a, t))
                a = None
        if a is not None:
            out.append((a, 99.0))
        return [(a, b) for a, b in out if b - a > least]

    def shakes(self, leg, a, b, least=.10):
        """The moments between a and b at which its foot is flung fastest (its way turns there): the ants let go then."""
        v = [math.dist(p, q) * HZ for p, q in zip(self.tab[leg], self.tab[leg][1:])]
        L = [(v[i], self.t0 + i / HZ) for i in range(2, len(v) - 2) if a <= self.t0 + i / HZ <= b and v[i] >= max(v[i - 2:i + 3]) and v[i] > .5]
        out = []
        for s, t in sorted(L, reverse=True):
            if all(abs(t - q) > least for q in out):
                out.append(t)
        return sorted(out)

    # a place on a leg, told by how far from the tip (blocks along it) and the angle round it
    def on(self, s, leg, u, ang):
        lt, lb, lf = (self.long[leg, p] for p in ('tarsus', 'tibia', 'femur'))
        if u < lt:
            return s.on_leg(leg, 'tarsus', T.clamp(1 - u / lt, 0, 1), ang)
        if u < lt + lb:
            return s.on_leg(leg, 'tibia', 1 - (u - lt) / lb, ang)
        return s.on_leg(leg, 'femur', T.clamp(1 - (u - lt - lb) / lf, 0, 1), ang)


# --- pieces ------------------------------------------------------------------------------------------------------------
# A piece answers at(t) -> (pos, fwd, up, {leg: world}, words)

IDLE = dict(up_=0.0, pitch=0.0, chest=(0, 0, 0), head=(0, 0, 0), jaws=6.0, belly=(0, 0, 0), waist=(0, 0, 0), feelers=((0, 16), (0, 16)), tips=((-10, 8), (-10, 8)), roll=0.0, yaw=0.0)


def busy(seed, t, k=1.0):
    """Feelers and head that are never still and never the same as the next one's."""
    f = lambda i: (2 + 16 * k * T.noise(1.9 * t, seed + i), 16 + 14 * k * T.noise(1.6 * t, seed + 3 + i))  # noqa: E731
    return dict(feelers=(f(0), f(.5)), tips=(f(.2), f(.7)), head=(4 * k * T.noise(1.1 * t, seed + 7), 12 * k * T.noise(.8 * t, seed + 8), 0))


class Ground:
    """On the ground along path(t) -> (x, z, heading); words(t): on top of her walk. rear(t): 0 to 1, how far she stands up on her hind legs with open jaws."""

    def __init__(self, a, path, t0, t1, words=None, rear=None, seed=0.0):
        self.w = T.Walker(a, path, t0, t1, seed=seed)
        self.a, self.path, self.words, self.rear, self.seed = a, path, words, rear, seed

    def at(self, t):
        x, z, h = self.path(t)
        kw = {**IDLE, **self.w.words(t)}
        go = T.smooth(self.w.speed(t) / T.GAIT[self.a.kind]['speed'] / .5)
        b = busy(self.seed, t)
        kw['head'] = T.add(kw['head'], b['head'], 1 - .7 * go)
        for k, v in (self.words(t) if self.words else {}).items():
            kw[k] = v if k in ('feelers', 'tips') else T.add(kw[k], v) if isinstance(v, tuple) else kw[k] + v
        feet = self.w.feet(t)
        r = self.rear(t) if self.rear else 0.0
        if r > .001:
            u, f = self.a.u, T.ahead(h)
            n = T.noise(2.3 * t, self.seed)
            kw['pitch'] += 17 * r + 3 * r * n
            kw['chest'] = T.add(kw['chest'], (17 * r, 0, 0))
            kw['head'] = T.add(kw['head'], ((26 + 5 * n) * r, 0, 0))
            kw['jaws'] += (30 + 12 * T.noise(3.1 * t, self.seed + 2)) * r
            kw['up_'] += 1.1 * r
            for i, k in enumerate(('l1', 'r1')):
                w = 1 if k == 'l1' else -1
                g = T.add(T.add(feet[k], T.right(h), w * .4 * u * r), f, 1.0 * u * r)
                feet[k] = (g[0], g[1] + (3.6 + .9 * T.noise(3.3 * t, self.seed + i)) * u * r, g[2])
        return (x, 0.0, z), T.ahead(h), (0, 1, 0), feet, kw


LET = 2.4 * T.LONG['small'] / 13                    # a small one's foot is let go when it is so far (blocks) from where it belongs


def near(q, home, most, up=None):
    """A foot at q that is not further from where it belongs than this: she lets go before the leg is torn round. up: ... and lifts it then, that it does not scrape."""
    d = math.dist(q, home)
    return q if d <= most else T.add(T.mix(home, q, most / d), up or (0, 1, 0), min(.012, d - most) if up else 0)


class On:
    """On a leg of the spider: way(t) -> (blocks from its tip, angle round it, turn: 0 looks up the leg). She walks there as on the ground: a foot that is down keeps its place on the skin."""

    def __init__(self, a, legs, leg, way, t0, t1, seed=0.0, words=None):
        self.a, self.legs, self.leg, self.way, self.seed, self.words = a, legs, leg, way, seed, words
        self.start, self.N = t0 - .3, max(2, round((t1 - t0 + .6) * HZ))
        P = [way(self.start + i / HZ) for i in range(self.N + 1)]
        beat, st = [seed % 1.0], T.GAIT[a.kind]['travel'][0] * a.u
        for p, q in zip(P, P[1:]):
            d = math.hypot(q[0] - p[0], math.radians(q[1] - p[1]) * .035, math.radians(q[2] - p[2]) * .03)
            beat.append(beat[-1] + d / st)
        self.beat = beat

    def strides(self, t):
        f = T.clamp((t - self.start) * HZ, 0, self.N - 1e-6)
        i = int(f)
        return self.beat[i] + (self.beat[i + 1] - self.beat[i]) * (f - i)

    def when(self, n):
        i = bisect.bisect_left(self.beat, n)
        if i <= 0:
            return self.start
        if i > self.N:
            return self.start + self.N / HZ
        a, b = self.beat[i - 1], self.beat[i]
        return self.start + (i - 1 + ((n - a) / (b - a) if b > a else 1)) / HZ

    def spot(self, leg, t):
        """Where this foot of hers belongs on the skin: (from the tip, angle)."""
        u, ang, turn = self.way(t)
        l, g = self.a.home[leg]
        c, s = math.cos(math.radians(turn)), math.sin(math.radians(turn))
        l, g = l * self.a.u, g * self.a.u
        along, side = g * c - l * s, l * c + g * s            # side: to her left when she looks up the leg
        most = 84 if u < self.legs.long[self.leg, 'tarsus'] else 72 if u < self.legs.long[self.leg, 'tarsus'] + self.legs.long[self.leg, 'tibia'] else 60
        return max(.012, u + along), ang + T.clamp(side / .034 * 80, -most, most) * self.hand

    def at(self, t):
        s = self.legs.boss.at(t)
        L, leg = self.legs, self.leg
        self.hand = 1.0
        u, ang, turn = self.way(t)
        q, al, out = L.on(s, leg, u, ang)
        d = .03                                      # (soft over the joints of the leg)
        q0, _, o0 = L.on(s, leg, max(.004, u - d), ang)
        q1, _, o1 = L.on(s, leg, u + d, ang)
        up = T.unit(T.add(T.add(out, o0), o1))
        f = T.unit(T.sub(q1, q0))
        left = T.cross(up, f)
        self.hand = 1.0 if T.dot(T.sub(L.on(s, leg, u, ang + 40)[0], q), left) > 0 else -1.0
        q = T.mix(q, T.mix(q0, q1, .5), .35)
        fwd = T.about(f, up, turn)
        feet, b = {}, self.strides(t)
        go = T.smooth(abs(b - self.strides(t - .05)) / .05 / 2.0)
        for k, off in T.TRIPOD.items():
            ph = b + off
            n = math.floor(ph)
            v = ph - n
            p = self.spot(k, self.when(n + T.DOWN / 2 - off))
            y = 0.0
            if v > T.DOWN:
                v = (v - T.DOWN) / (1 - T.DOWN)
                p = T.mix(p, self.spot(k, self.when(n + 1 + T.DOWN / 2 - off)), T.smooth(v))
                y = go * 1.2 * self.a.u * math.sin(math.pi * v)
            g, _, o = L.on(s, leg, max(0.0, p[0]), p[1])
            now = self.spot(k, t)
            feet[k] = near(T.add(g, o, y), L.on(s, leg, max(0.0, now[0]), now[1])[0], 2.4 * self.a.u)
        kw = {**IDLE, **busy(self.seed, t, .8)}
        kw['head'] = T.add(kw['head'], (-16 + 5 * T.noise(3.7 * t, self.seed + 4), 0, 0))
        kw['jaws'] = 12 + 9 * T.noise(5.1 * t, self.seed + 5)
        kw['belly'] = (6 * T.noise(2.1 * t, self.seed + 6), 8 * T.noise(1.7 * t, self.seed + 9), 0)
        for k, v in (self.words(t) if self.words else {}).items():
            kw[k] = v if k in ('feelers', 'tips') else T.add(kw[k], v) if isinstance(v, tuple) else kw[k] + v
        return q, fwd, up, feet, kw


def lowest(a, p):
    return importlib.import_module('_tarantula_ants').lowest(a, p)


class Air:
    """Thrown from where she was at t0 with this speed; she turns slowly about an axis; land: when she is down again."""

    def __init__(self, a, before, t0, v, axis, spin, seed=0.0):
        self.a, self.t0, self.v, self.axis, self.spin, self.seed = a, t0, v, axis, spin, seed
        self.p, self.f, self.u = before.at(t0)[:3]
        t, self.land = 0.0, 99.0
        while t < 4 and (T.thrown(self.p, v, t)[1] > .08 or self.under(t) > .004):          # (she is down when the first of her body touches, however she lies)
            t += 1 / 240
        self.land = t0 + t
        self.down = T.add(T.thrown(self.p, v, t), (v[0], 0, v[2]), .035)                     # (she slides on a hand's breadth)

    def under(self, d):
        pos, fwd, up, feet, kw = self.at(self.t0 + d)
        return lowest(self.a, self.a.stand(pos, fwd, up, feet=feet, **kw))

    def at(self, t):
        d = T.clamp(t - self.t0, 0, self.land - self.t0)
        p = T.add(T.thrown(self.p, self.v, d), (self.v[0], 0, self.v[2]), .035 * (1 - (1 - T.clamp((t - self.land) / .14)) ** 2))
        f, u = T.about(self.f, self.axis, self.spin * d), T.about(self.u, self.axis, self.spin * d)
        a, left, k = self.a, T.cross(u, f), T.ease(d, 0, .15)
        feet = {}
        for i, n in enumerate(FEET):
            l, g = a.home[n]
            w = 1 if l > 0 else -1
            kick = .8 * math.sin(17 * d + 2.1 * i + self.seed)
            q = T.add(T.add(p, left, (l + w * (1.2 + .4 * kick) * k) * a.u), f, (g + kick * k) * a.u)
            feet[n] = T.add(q, u, (2.2 + .8 * math.cos(15 * d + 1.7 * i)) * k * a.u)
        kw = {**IDLE, 'jaws': 24.0, 'head': (18 * k, 8 * math.sin(9 * d + self.seed), 0), 'belly': (-20 * k, 10 * math.sin(8 * d), 0), 'feelers': ((36, 30), (28, 38)), 'tips': ((20, 20), (26, 16))}
        return p, f, u, feet, kw


def blend(A, B, k, late=None):
    """From one way of standing to another; the feet go one tripod after the other, in little arcs."""
    if k <= 0:
        return A
    if k >= 1:
        return B
    e, pos = T.smooth(k), T.mix(A[0], B[0], T.smooth(k))
    up = T.unit(T.mix(A[2], B[2], e)) if T.dot(A[2], B[2]) > -.95 else T.about(A[2], A[1], 180 * e)
    fw = T.mix(A[1], B[1], e)
    if T.length(fw) < .15:
        fw = T.add(fw, T.cross(up, A[1]), .3)
    fw = T.unit(T.sub(fw, T.mul(up, T.dot(fw, up))))
    feet, far = {}, 0.0
    own = lambda S, q: tuple(T.dot(T.sub(q, S[0]), v) for v in (T.cross(S[2], S[1]), S[2], S[1]))  # noqa: E731    (left, up, forward of her)
    left = T.cross(up, fw)
    for n in FEET:
        q = T.smooth(T.clamp(k * 1.7 - 1.4 * T.TRIPOD[n]))
        far = math.dist(A[3][n], B[3][n])
        o = T.mix(own(A, A[3][n]), own(B, B[3][n]), e)
        home = T.add(T.add(T.add(pos, left, o[0]), up, o[1]), fw, o[2])
        feet[n] = near(T.add(T.mix(A[3][n], B[3][n], q), up, min(.02, .25 * far) * math.sin(math.pi * q)), home, LET, up)
    return pos, fw, up, feet, {w: _mix(A[4][w], B[4][w], e) for w in A[4]}


def _mix(a, b, k):
    if isinstance(a, tuple):
        return tuple(_mix(x, y, k) for x, y in zip(a, b))
    return a + (b - a) * k


class Extra:
    """parts: [(from when, piece, seconds it takes to go over into it)]; lies: from when till when she flies, lies and turns over: nothing of her sinks into the ground then"""

    def __init__(self, a, parts, lies=(9, 0)):
        self.a, self.parts, self.lies = a, parts, lies

    def pose(self, t):
        i = max(0, bisect.bisect_right(self.parts, t, key=lambda p: p[0]) - 1)
        t0, now, soft = self.parts[i]
        st = now.at(t)
        if i and soft and t < t0 + soft:
            st = blend(self.parts[i - 1][1].at(t), st, (t - t0) / soft)
        pos, fwd, up, feet, kw = st
        if not self.lies[0] < t < self.lies[1]:
            return self.a.stand(pos, fwd, up, feet=feet, **kw)
        feet = {n: (q[0], max(q[1], .003), q[2]) for n, q in feet.items()}
        p = self.a.stand(pos, fwd, up, feet=feet, **kw)
        y = lowest(self.a, p)
        return p if y >= .004 else self.a.stand(T.add(pos, (0, .004 - y, 0)), fwd, up, feet=feet, **kw)


# --- ways on the ground -------------------------------------------------------------------------------------------------
def keys(K):
    """A path along keys [(t, x, z, heading)], soft in and out at each; the headings go the short way round."""
    K = [tuple(k) for k in K]
    for i in range(1, len(K)):
        K[i] = (*K[i][:3], T.turn_to(K[i - 1][3], K[i][3]))
    L = [(k[0], k[1:]) for k in K]
    return lambda t: T.track(t, L)


def jaw_far(a):
    """How far before her middle her jaws bite when she stands on the ground."""
    if not hasattr(a, 'far'):
        a.stand((0, 0, 0), T.ahead(0))
        a.far = -a.jaw(a.stand((0, 0, 0), T.ahead(0)))[2]
    return a.far


def at_foot(legs, leg, t, way, a, more=0.0):
    """Where she stands when she bites this foot, looking the heading `way`."""
    f, d = legs.foot(leg, t), T.ahead(way)
    k = jaw_far(a) + .015 + more
    return f[0] - d[0] * k, f[2] - d[2] * k


# --- the ring ----------------------------------------------------------------------------------------------------------
class Field:
    """Who has which place, so that nobody stands in another."""

    def __init__(self, seed, taken=(), rooms=()):
        self.r, self.spots, self.taken, self.rooms, self.n = T.dice(seed), [], list(taken), list(rooms), 0

    def find(self, kind, place, room=.5, tries=80):
        for _ in range(tries):
            x, z = place(self.r)
            if math.hypot(x - B.HOLE[0], z - B.HOLE[1]) < .56 or math.dist((x, z), (1.35, -1.25)) < .4 or math.dist((x, z), (1.62, -1.02)) < .25:
                continue
            if any(math.dist((x, z), q[:2]) < q[2] for q in self.taken + self.rooms):
                continue
            if all(math.dist((x, z), q[:2]) > room * (T.LONG[kind] + q[2]) for q in self.spots):
                self.spots.append((x, z, T.LONG[kind]))
                return x, z
        return None

    def name(self, kind):
        self.n += 1
        return bug(kind, f'c.{kind}{self.n}')


def watcher(fd, kind, x, z, T1, look=(0, 0), nerve=None, stir=.028, words=None):
    """One of the ring: she shuffles to and fro, looks at the spider, comes a little nearer and goes back again. nerve(t, x, z) -> blocks she keeps off more (0: she stays)."""
    a, r, sd = fd.name(kind), fd.r, fd.r() * 40
    h0, slow = T.heading((look[0] - x, 0, look[1] - z)) + 26 * (r() - .5), .55 + .5 * r()

    def path(t):
        d = T.unit((x - look[0], 0, z - look[1]))
        n = stir * T.noise(slow * t, sd) + (nerve(t, x, z) if nerve else 0)
        s = stir * .6 * T.noise(slow * .8 * t, sd + 11)
        return x + d[0] * n - d[2] * s, z + d[2] * n + d[0] * s, h0 + 16 * T.noise(.5 * slow * t, sd + 5)
    return Extra(a, [(-9, Ground(a, path, 0, T1, words=words, seed=sd), 0)])


def play(L):
    def f(t):
        return {e.a.label: (e.a, e.pose(t)) for e in L}
    return f


def rooms(boss, T1):
    f = getattr(boss, 'room', None)
    return [q for i in range(5) for q in f(T1 * i / 4)] if f else []


@shot
def ring(boss):
    """The wave has broken: the last ones still run out; then everybody turns round and looks. Where it turns to, they give way; behind its back they come nearer."""
    T1 = seconds('ring')
    face = []
    for i in range(round(T1 * 12) + 13):
        s = boss.at(i / 12 - .5)
        a, b = s.inside((0, 6, 6)), s.inside((0, 6, -2))
        face.append(T.unit((a[0] - b[0], 0, a[2] - b[2])))

    def nerve(t, x, z):
        i = T.clamp((t + .5 - .18) * 12, 0, len(face) - 1.001)          # (they see it a little late)
        f = T.mix(face[int(i)], face[int(i) + 1], i - int(i))
        c = T.dot(f, T.unit((x, 0, z)))
        return .11 * T.smooth((c - .45) / .5) - .05 * T.smooth((-c - .2) / .6)
    fd, L = Field(41, rooms=rooms(boss, T1)), []
    ragged = lambda r: (lambda x, z: (x * (1 + .10 * math.sin(5 * math.atan2(z, x) + 1) + .06 * math.sin(11 * math.atan2(z, x))), z * (1 + .10 * math.sin(5 * math.atan2(z, x) + 1) + .06 * math.sin(11 * math.atan2(z, x)))))(*B.ring(.90, 1.16)(r))  # noqa: E731
    crews = ((26, B.ring(.86, .98), ('small',), .46, True), (80, ragged, ('small', 'small', 'medium'), .43, False), (72, B.ring(1.26, 1.8), ('small', 'medium', 'medium'), .5, False),
             (7, B.ring(1.5, 1.95, a0=60, a1=200), ('soldier',), .5, False))
    for n, place, kinds, room, runs in crews:
        for i in range(n):
            kind = kinds[int(fd.r() * len(kinds)) % len(kinds)]
            q = fd.find(kind, place, room)
            if not q:
                continue
            e = watcher(fd, kind, *q, T1, nerve=nerve)
            if runs:                                # still on her way out of its reach
                a, w, d = e.a, e.parts[0][1], T.unit((q[0], 0, q[1]))
                r0 = .50 + .16 * fd.r()
                t1 = max(.3, (math.hypot(*q) - r0) / (.36 + .08 * fd.r()) - .35)
                back, sd = w.path, w.seed
                side = 1 if fd.r() < .5 else -1

                def path(t, d=d, t1=t1, r0=r0, back=back, side=side):
                    x, z, h = back(t)
                    out = T.heading(d)
                    k, turn = T.ease(t, t1 - .15, t1 + .45), T.ease(t, t1 - .1, t1 + .5)
                    r = r0 + (math.hypot(x, z) + .02 - r0) * T.clamp((t + .35) / (t1 + .35))
                    g = out + side * ((h - out) * side % 360) * turn
                    return d[0] * r * (1 - k) + x * k, d[2] * r * (1 - k) + z * k, g
                e = Extra(a, [(-9, Ground(a, path, 0, T1, seed=sd), 0)])
            L.append(e)
    return play(L)


# --- the count ---------------------------------------------------------------------------------------------------------
SLOTS = ((.62, 0), (.62, 120), (.62, 240), (1.35, 50), (1.35, 170), (1.35, 290), (2.05, 95), (2.05, 215), (2.05, 335))
# places of the sleeve: how far up (1 is the ankle, 2 about the knee; the soft skin is under the joints), and the angle round the leg


FIRST = .078                                        # so far up the leg her middle is when she has just got on it: her back end is off the ground


def slot(legs, leg, i, r):
    k, ang = SLOTS[i]
    lt, lb = legs.long[leg, 'tarsus'], legs.long[leg, 'tibia']
    u = lt * k if k < 1 else lt + lb * (k - 1) * .92
    return u + .012 * (r() - .5), ang + 25 * int(leg[1]) + 18 * (r() - .5)


def jolted(t0, sd):
    """One hard shake for somebody on a leg: pressed flat, thrown up as far as her feet let her, her back end swings after."""
    def f(t):
        q, w = T.pulse(t, t0 + .02, .04, .16), T.pulse(t, t0 + .10, .06, .45)
        s = math.sin(24 * (t - t0) + sd) * w
        return dict(up_=-.9 * q + 1.5 * w, pitch=7 * s, roll=9 * s, head=(22 * w - 10 * q, 12 * s, 0), belly=(-26 * w + 8 * q, 22 * s, 0), jaws=10 * w)
    return f


def fighter(fd, legs, leg, T1, way, come=None, climb=None, off=None, home=None, kind='small', wait=None, start=None, jolt=None, pace=1.25):
    """One of those at the feet. way: the heading she looks at the foot. come: when she is there (None: she is there already). climb: (when, from the tip, angle): she goes up the leg to this place
    (None: she stays at the foot). off: when the leg throws her off (she must be on it). wait: when the foot goes up under her jaws: she steps back a bit and waits under it, jaws up.
    start: the place in the ring she comes from."""
    a, r = fd.name(kind), fd.r
    sd = r() * 40
    d = T.ahead(way)
    foot = lambda t: at_foot(legs, leg, t, way, a)  # noqa: E731
    K0 = come if come is not None else -9.0
    if come is not None:
        x1, z1 = foot(come)
        far = start or (x1 - d[0] * .5, z1 - d[2] * .5)
        run = math.dist(far, (x1, z1)) / (T.GAIT[kind]['speed'] * (pace + (.3 if pace < 1.4 else .15) * r()))
        if pace > 1.4:                              # the rush: at the start of the shot nobody is under way yet; who must be there first runs 2.1 times her walk and stands nearer
            run = min(run, max(.3, come - .02))
            near = min(1.0, 2.1 * T.GAIT[kind]['speed'] * run / math.dist(far, (x1, z1)))
            far = T.mix((x1, z1), far, near)
        h1 = T.heading((x1 - far[0], 0, z1 - far[1]))

    def path(t, end=(wait if wait is not None else 99.0)):
        if come is not None and t < come:
            k = T.clamp((t - come + run) / run)
            k = .35 * T.smooth(k) + .65 * k
            x, z = T.mix(far, (x1, z1), k)
            w = .012 * math.sin(9 * k + sd) * math.sin(math.pi * k)
            return x - d[2] * w, z + d[0] * w, T.turn_to(way, h1) + (way - T.turn_to(way, h1)) * T.smooth((k - .75) / .25)
        x, z = foot(min(t, end))
        tug = .004 * T.noise(3.4 * t, sd) - .003
        x, z = x + d[0] * tug, z + d[2] * tug
        if t > end:
            b = .052 * T.ease(t, end, end + .35) + .006 * T.noise(1.4 * t, sd + 2)
            x, z = x - d[0] * b, z - d[2] * b
        return x, z, way + 5 * T.noise(.9 * t, sd + 1) + (14 * T.noise(.7 * t, sd + 3) if t > end else 0)

    def words(t):
        on = T.ease(t, K0 - .1, K0 + .1) * (1 - T.ease(t, wait, wait + .2) if wait is not None else 1)
        q = T.noise(4.2 * t, sd + 4)
        return dict(jaws=14 * T.ease(t, K0 - .5, K0 - .1) * (1 - .7 * on) + 5 * on * q, head=((-3 + 5 * q) * on, 7 * on * T.noise(3.1 * t, sd + 5), 0), pitch=2.5 * on * T.noise(3.4 * t, sd), belly=(8 * on, 0, 0))
    rear = (lambda t: T.ease(t, wait + .1, wait + .55)) if wait is not None else None
    P, lies = [(-9, Ground(a, path, min(0, K0), T1, words=words, rear=rear, seed=sd), 0)], (9, 0)
    if climb:
        tc, u, ang = climb
        go = max(.3, (u - FIRST) / .17)

        def up(t):
            k = T.clamp((t - tc - .1) / go)
            k = .5 * k + .5 * T.smooth(k)
            q = T.noise(.8 * t, sd + 6)
            return FIRST + (max(u, FIRST) - FIRST) * k + .003 * q * k, ang + 40 * (1 - k) * (1 if sd > 20 else -1) + 5 * q * k, 14 * T.noise(.6 * t, sd + 7) + (150 if sd % 1 < .22 and tc <= -1 else 0)
        on = On(a, legs, leg, up, tc, T1, seed=sd, words=jolted(jolt, sd) if jolt else None)
        if tc <= -1:
            P = [(-9, on, 0)]
        else:
            P.append((tc, on, .42))
        if off is not None:
            e = 1 / 60
            p0, p1 = on.at(off - e)[0], on.at(off + e)[0]
            v = T.mul(T.sub(p1, p0), 1 / (2 * e))
            n = T.length(v)
            v = T.mul(v, min(1.0, 1.5 / max(n, 1e-6)) * .75)
            c = legs.boss.at(off).middle()
            o = T.unit((p0[0] - c[0], 0, p0[2] - c[2]))
            v = (v[0] + o[0] * (.25 + .35 * r()) + .3 * (r() - .5), max(.55, v[1] * .5 + .8 + .6 * r()), v[2] + o[2] * (.25 + .35 * r()) + .3 * (r() - .5))
            air = Air(a, on, off, v, (r() - .5, r() - .3, r() - .5), 240 + 260 * r(), seed=sd)
            q, t2 = air.down, air.land
            g = T.unit((q[0], 0, q[2]))
            h = T.heading(air.at(t2)[1])
            back = home or (q[0] + g[0] * .12, q[2] + g[2] * .12)
            p2 = keys([(t2, q[0], q[2], h), (t2 + .45, q[0] + .01 * g[0], q[2] + .01 * g[2], T.heading((back[0] - q[0], 0, back[1] - q[2]))), (t2 + 1.3, *back, T.heading((-back[0], 0, -back[1])))])
            shake = lambda t: dict(roll=16 * math.sin(26 * (t - t2)) * T.pulse(t, t2 + .2, .05, .4), head=(0, 18 * math.sin(20 * (t - t2)) * T.pulse(t, t2 + .3, .1, .5), 0))  # noqa: E731
            P += [(off, air, .06), (t2, Ground(a, p2, t2, T1, words=shake, seed=sd), .32)]
            lies = (off, t2 + .40)
    return Extra(a, P, lies)


def count(boss, name, stand, goes, had, more, far, seed, leave=(), foot=6, nerve=None, kinds=('small', 'small', 'medium'), r0=.56, taken=(), bare=(), jolt=None, late=(), pace=1.25, stay=0):
    """The spider with the many at its legs. stand: the legs already up (they wait under them); goes: the one that goes up now; had, more: how many are on every standing leg at the start, and how many
    come on; far: how many stand round it; foot: how many are round every foot; leave: legs under which somebody else's ants wait; nerve: as for `watcher`; bare: legs whose foot stands free: nobody bites it, those on the leg sit about its knee;
    late: legs nobody is on yet: they climb on from the start of the shot;
    pace: how much faster than her walk she runs in; stay: so many keep their hold on the leg that is shaken."""
    T1 = seconds(name)
    legs = Legs(boss, T1)
    fd, L = Field(seed, taken=taken, rooms=rooms(boss, T1)), []
    r = fd.r
    lift = next((a for a, b in legs.up(goes) if b > a), T1 - 1) if goes else 99
    under = {}                                      # under a leg that is up: the place, and when the foot comes down there
    for l in stand:
        down = next((b for a, b in legs.up(l) if a <= 0 and b < T1), None)
        under[l] = (legs.foot(l, down + .1) if down else boss.at(0).stand_at(l, (0, 0), B.COUNT), down)
    for l in T.LEGS:
        f = under[l][0] if l in stand else legs.foot(l, 0)
        fd.taken.append((f[0], f[2], .165))
    ringed = []
    for i in range(far):
        kind = kinds[int(r() * 3) % len(kinds)]
        q = fd.find(kind, B.ring(r0, 1.12), .5)
        if q:
            ringed.append((kind, q))
    used = set()

    def nearest(p):
        c = min(((math.dist(q, p), i) for i, (k, q) in enumerate(ringed) if k == 'small' and i not in used), default=None)
        if c:
            used.add(c[1])
            return ringed[c[1]][1]
        d = T.unit((p[0], 0, p[1]))
        return p[0] + d[0] * .8, p[1] + d[2] * .8
    for l in T.LEGS:
        if l in stand:                              # they wait under it
            f, down = under[l]
            for i in range(0 if l in leave else 6):
                L.append(waiter(fd, f, 360 * i / 6 + 25 * r(), T1, down=down))
            continue
        for i in range(0 if l in bare else foot):
            h = 360 * i / foot + 30 * int(l[1]) + 12 * (r() - .5)
            if l == 'r1' and (abs((h - 345 + 180) % 360 - 180) < 45):
                continue
            here = (had and r() < .75) or name != 'count_a'
            come = None if here else .55 + 1.1 * r()
            kind = 'small'
            wait = lift - .02 + .1 * r() if l == goes else None
            if come is not None and wait is not None and come > lift - .25:
                come = lift - .3 - .3 * r()
            d = T.ahead(h)
            f = legs.foot(l, come or 0)
            L.append(fighter(fd, legs, l, T1, h, come=come, wait=wait, kind=kind, pace=pace, start=nearest((f[0] - d[0] * .4, f[2] - d[2] * .4)) if come else None))
        shakes = legs.shakes(l, lift + .1, lift + 2.2) if l == goes else []
        slots = [3, 7, 1, 5, 0, 8, 4, 2, 6] if l not in bare else [6, 7, 8]
        for i in range(min(len(slots), had + more)):
            u, ang = slot(legs, l, slots[i], r)
            here = i < had and l not in late
            if l == goes and i > max(had, 3):
                break
            h = 360 * r()
            if here:
                climb, come = (-5.0, u, ang), None
            else:
                come = (.15 + 2.2 * i / 8 + .2 * r() if l in late else .35 + .55 * r() if l == goes else .8 + (T1 - 2.2) * (i - had + r()) / max(1, more))
                climb = (come + .02, u, ang)
            f = legs.foot(l, come or 0)
            d = T.ahead(h)
            off = jolt + .03 + .05 * i / 7 if jolt and l not in ('r1', 'r2') and i in (1, 4) else None
            if l == goes and shakes:
                off = shakes[i % len(shakes)] + .02 * (r() - .5)
                late_one = climb[0] > off - .5
                off = off if i >= stay else None
                if late_one and not here:
                    climb = (lift - .7 - .4 * r(), u * .8, ang)
                    come = climb[0] - .02
            L.append(fighter(fd, legs, l, T1, h, come=come, climb=climb, off=off, jolt=jolt, pace=pace, start=nearest((f[0] - d[0] * .4, f[2] - d[2] * .4)) if come else None))
    for i, (kind, q) in enumerate(ringed):
        if i not in used:
            L.append(watcher(fd, kind, *q, T1, nerve=nerve))
    return play(L)


def waiter(fd, foot, h, T1, off=.118, down=None):
    """She stands under a leg that is held up, on her hind legs, jaws open. down: when the foot comes down after all: she jumps back, and then she has it."""
    a, sd, d = fd.name('small'), fd.r() * 40, T.ahead(h)
    off += .03 * fd.r()

    def path(t):
        b = off + .010 * T.noise(1.3 * t, sd)
        if down is not None:
            b += .05 * T.pulse(t, down - .12, .14, .5) - (off - .078) * T.ease(t, down + .3, down + .8)
        s = .008 * T.noise(.9 * t, sd + 1)
        return foot[0] - d[0] * b - d[2] * s, foot[2] - d[2] * b + d[0] * s, h + 12 * T.noise(.7 * t, sd + 3)
    return Extra(a, [(-9, Ground(a, path, 0, T1, rear=lambda t: T.clamp(.8 + .3 * T.noise(1.1 * t, sd + 4)) * (1 - T.ease(t, down - .1, down + .1) if down is not None else 1), seed=sd), 0)])


@shot
def count_a(boss):
    return count(boss, 'count_a', (), 'l1', 0, 4, 44, 11, r0=.80, taken=[(.75, .50, .26)], pace=1.45, stay=2)


@shot
def count_b(boss):
    return count(boss, 'count_b', ('l1',), 'l3', 4, 2, 44, 12, taken=[(.73, .51, .25)])


@shot
def count_c(boss):
    return count(boss, 'count_c', ('l1', 'l3'), 'l2', 6, 3, 50, 13, taken=[(.08, .98, .33), (.40, 1.02, .30), (.10, .62, .26), (-.10, .90, .28), (.60, .67, .25)], bare=('r1',))


@shot
def rider(boss):
    return count(boss, 'rider', ('l1',), None, 3, 0, 26, 14)


@shot
def under(boss):
    return count(boss, 'under', ('l1',), None, 4, 0, 30, 15, leave=('l1',))


@shot
def slip(boss):
    """The front foot stands free for the young one, and nobody runs through the picture before it falls. One hard shake when it lands; then they all come nearer at once."""
    return count(boss, 'slip', ('l1', 'l3', 'l2'), None, 8, 0, 44, 16, foot=5, taken=[(.10, .62, .26), (.26, .70, .30), (.40, .90, .34), (.62, .75, .25), (-.10, .90, .28)], leave=('l1', 'l2'), bare=('r1',), jolt=2.05, nerve=lambda t, x, z: -.09 * T.ease(t, 1.9 + .2 * x, 3.4 + .2 * x))


def without(f, places):
    """The same crowd (everybody else stays who and where she is), but nobody of the ring in these places: [(x, z, radius)]."""
    gone = set()
    for l, (a, p) in f(0).items():
        q = T._wo(a.world('thorax', a.pivot['thorax'], p))
        if any(math.dist((q[0], q[2]), c[:2]) < c[2] for c in places):
            gone.add(l)
    return lambda t: {l: v for l, v in f(t).items() if l not in gone}


@shot
def over(boss):
    """Black with ants to the knees; the ground crowd looks up. The place at the bottom left before the camera is kept free (a back there would be cut by the edge and shine)."""
    return without(count(boss, 'over', (), None, 8, 1, 40, 17, foot=5, r0=.6, bare=('r1',), late=('l1', 'l2')), [(.05, .90, .18), (-.16, .96, .12)])


@shot
def last(boss):
    return count(boss, 'last', (), None, 8, 0, 22, 18, foot=5, r0=.6)


def leaver(fd, legs, leg, u, ang, t0, T1, side=0):
    """On this leg till t0; then she climbs down it backwards (to turn round on so thin a leg would throw her legs about), steps back from it, turns and walks out to a place in the ring, where she turns
    again and looks."""
    a, r = fd.name('small'), fd.r
    sd = r() * 40
    t1 = t0 + .15 + max(.0, u - FIRST) / .22          # she is down there

    def way(t):
        k = T.clamp((t - t0) / (t1 - t0))
        k = .6 * k + .4 * T.smooth(k)
        return FIRST + (max(u, FIRST) - FIRST) * (1 - k), ang + 4 * T.noise(.8 * t, sd), 10 * T.noise(.6 * t, sd + 7)
    s0 = [legs.boss.at(t1 * i / 3) for i in range(4)]
    clear = lambda g: min((lambda p: p[0][1] + .03 * p[2][1])(legs.on(s0[i], leg, u + (FIRST - u) * i / 3, g)) for i in range(4))  # noqa: E731
    ang = ang if clear(ang) > .022 else max((ang + 30 * i for i in range(12)), key=clear)       # (a leg that lies on the ground: not on its underside)
    on = On(a, legs, leg, way, 0, t1 + .5, seed=sd)
    q, _, out = on.at(t1)[:3]
    f = legs.foot(leg, t1)
    o = T.unit(T.add((out[0], 0, out[2]), T.unit((f[0], 0, f[2])), .8))
    o = T.about(o, (0, 1, 0), side)
    x, z = f[0] + o[0] * .085, f[2] + o[2] * .085
    mine = math.degrees(math.atan2(z, x))
    e = next((q for q in (fd.find('small', lambda r, w=w: (lambda b, d: (math.cos(b) * d, math.sin(b) * d))(math.radians(mine + w * (r() - .5)), .62 + .42 * r()), .5, 30) for w in (40, 80, 140, 360)) if q), (x * 2, z * 2))
    b = (x + o[0] * .06, z + o[2] * .06)
    h0, go = T.heading((-o[0], 0, -o[2])), T.heading((e[0] - b[0], 0, e[1] - b[1]))
    far = math.dist(b, e) / .24
    p = keys([(t1, x, z, h0), (t1 + .35, *b, h0), (t1 + .85, *b, go), (t1 + .85 + far, *e, go), (t1 + 1.35 + far, *e, T.heading((-e[0], 0, -e[1])))])
    return Extra(a, [(-9, on, 0), (t1, Ground(a, p, t1, T1, seed=sd), .34)])


@shot
def fold(boss):
    """They let go: those on the legs climb down, those at the feet step back; then all stand still and look."""
    T1 = seconds('fold')
    legs = Legs(boss, T1)
    fd, L = Field(19, taken=[(.36, .64, .24), (-.10, .68, .18)], rooms=rooms(boss, T1)), []            # (nobody stands between us and the young one's way)
    r = fd.r
    for l in T.LEGS:                                # those at the feet walk backwards out of its way
        for i in range(3):
            f = legs.foot(l, 0)
            c = T.heading((-f[0], 0, -f[2]))
            h = c + 62 * (i - 1) + 14 * (r() - .5)
            a, d, sd = fd.name('small'), T.ahead(h), r() * 40
            x, z = at_foot(legs, l, 0, h, a)
            o = T.unit((x, 0, z))
            far = max(.13, .60 + .1 * r() - math.hypot(x, z))
            e = (x + o[0] * far, z + o[2] * far)
            if any(math.dist(e, q[:2]) < .10 for q in fd.spots) or any(math.dist(e, q[:2]) < q[2] for q in fd.rooms):
                continue
            fd.spots.append((*e, .13))
            t0, pace = (.15 + .5 * r(), .16) if l != 'r1' else (.08 + .06 * r(), .26)          # (next to us: out of the way of those who come down)
            p = keys([(t0, x, z, h), (t0 + .5, x - d[0] * .05, z - d[2] * .05, h), (t0 + far / pace + .5, *e, T.heading((-e[0], 0, -e[1])))])
            L.append(Extra(a, [(-9, Ground(a, p, 0, T1, words=lambda t, t0=t0: dict(jaws=16 * T.pulse(t, t0 - .2, .15, .3), head=(8 * T.ease(t, 1.5, 3), 0, 0)), seed=sd), 0)]))
    for l in T.LEGS:
        for i in range(6 if l != 'r1' else 2):          # (next to us: one after the other, to the left and to the right)
            L.append(leaver(fd, legs, l, *slot(legs, l, (3, 7, 1, 5, 0, 8)[i], r), .05 + .7 * r() if l != 'r1' else .35 + .38 * i, T1, side=(40, -40)[i % 2] if l == 'r1' else 0))
    for i in range(80):
        kind = ('small', 'small', 'medium')[int(r() * 3) % 3]
        q = fd.find(kind, B.ring(.66, 1.4), .5)
        if q:
            k = r()
            L.append(watcher(fd, kind, *q, T1, stir=.010, nerve=lambda t, x, z, k=k: .05 * T.ease(t, .2 + k, 1.6 + k)))
    return play(L)


@shot
def dare(boss):
    """The ring from down in its front row: nobody goes in."""
    T1 = seconds('dare')
    fd, L = Field(20, taken=[(.80, 1.52, .42), (.62, 1.2, .34), (.45, .80, .22)], rooms=rooms(boss, T1)), []
    for n, place, kinds, room in ((60, B.ring(.86, 1.12), ('small', 'small', 'medium'), .5), (50, B.ring(1.12, 1.7), ('small', 'medium', 'medium'), .55)):
        for _ in range(n):
            kind = kinds[int(fd.r() * len(kinds)) % len(kinds)]
            q = fd.find(kind, place, room)
            if q:
                L.append(watcher(fd, kind, *q, T1))
    return play(L)
