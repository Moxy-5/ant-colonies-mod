"""Over the guard: a soldier stands at her post with open jaws, and a small one pushed out of the stream goes up her hind leg, over her back
and her big head, looks out from up there, and runs down her lifted front leg and home into the stream.

Stage: the soldier is at (0, 0) and faces -x (yaw 90); the way is behind her, at +x, and the small one's lane is about 11 units (.2 blocks) from
her middle. Everything below is thought in the soldier's own frame (she looks towards -z, her left is +x, y up) and turned to the stage at the end.
The small one's body goes along keys (place of her chest, heading, nose up); each foot is set down on the nearest spot of the soldier (or the
ground) under where it belongs, and stays on that spot of the soldier's body, whatever she does, until it is lifted again.
"""
import math

import driver_ants as da
import driver_ants_guard as gd
import driver_ants_walks as ws
from driver_ants_walk import DOWN, TAP, TRIPOD, smooth

REASON = 'the stream squeezes a small one out against a guard\'s hind leg; an obstacle is walked over, and the guard lets her'
TRUE = ('Seen on driver ants: soldiers flank the way facing outwards, reared, with open jaws; the column is so dense that the ants walk over one another, '
        'soldiers too; they are blind, touch tells them everything. Borrowed: ants of all kinds go straight over what stands in their way, with their feelers tapping '
        'ahead. Invented: the stop on her head to feel about from up there, the feeler folded away to make room, the shake of the head afterwards.')
PLACE = 'post'
IN = OUT = {'soldier': 0, 'small': .28}

SECONDS = 7.0
BUMP, GO = .47, .92                                 # her feelers and brow meet the leg; she starts up it
TOP, LEAVE = 2.75, 3.98                             # she stands on the head; she turns to go down
OFF = 5.36                                          # all of her is on the ground again
marks = {'bump': BUMP, 'up': GO, 'top': TOP, 'down': LEAVE, 'off': OFF, 'feels': 5.62, 'shakes': 6.12}
S = da.SIZE['small']
track, ease, mix = gd.track, gd.ease, gd.mix
add = lambda *v: tuple(map(sum, zip(*v)))  # noqa: E731
mul = lambda v, k: tuple(c * k for c in v)  # noqa: E731
dot = lambda a, b: sum(p * q for p, q in zip(a, b))  # noqa: E731
unit = lambda v: tuple(da.mk.unit(list(v)))  # noqa: E731


def bump(t, a, b):
    return math.sin(math.pi * min(1, max(0, (t - a) / (b - a)))) ** 2


# --- the soldier -------------------------------------------------------------------------------------------------------
class Post:
    """She holds. Only what the small one does to her moves her: a hair of sinking, a feeler out of the way, the lifted leg that gives."""
    HIGH = (26, 22, 26, 22)
    AWAY = (-28, -6, -30, 10)

    def __init__(self):
        self.a = da.Ant('soldier', at=(0.0, 0.0), yaw=90)
        self.g = gd.Guard()
        self.falls, self.kept = [], {}
        self.mats = {}

    def sink(self, t):
        on = track(t, [(1.0, 0.0), (1.9, .6), (2.4, 1.0), (4.6, 1.0), (5.15, 0.0)])
        return -.10 * on - sum(.05 * smooth((t - f) / .035) * math.exp(-max(0, t - f) / .07) for f in self.falls if f < t < f + .5)

    def give(self, t):
        """How far the lifted front leg goes down under her, and swings back when it is let go."""
        x = track(t, [(4.55, 0.0), (4.95, .55), (5.12, .6)])
        if t > 5.12:
            x = .6 * math.exp(-(t - 5.12) / .13) * math.cos(17 * (t - 5.12))
        return x

    def pose(self, t):
        t = round(t, 5)
        if t in self.kept:
            return self.kept[t]
        H = gd.HOLD
        # her breath: held while somebody walks on her; one deep one afterwards; whole breaths in all, so guard_hold goes on from it
        still = 1 - .8 * ease(t, 1.0, 1.5) * (1 - ease(t, 4.9, 5.5))
        breath = math.sin(2 * math.pi * 4 * t / SECONDS) * still
        on = track(t, [(1.2, 0.0), (1.8, 1.0), (2.2, .2), (4.3, .2), (4.8, -1.0), (5.2, 0.0)])       # which side the weight is on (+ her right)
        shake = 0.0
        if marks['shakes'] < t:
            u = t - marks['shakes']
            shake = 19 * math.sin(2 * math.pi * u / .21) * smooth(u / .07) * math.exp(-u / .17)
        dip = bump(t, 5.98, 6.6)                    # the nose goes down a little for the shake
        jaws = H['jaws'] - 13 * track(t, [(5.98, 0.0), (6.14, 1.0), (6.38, 1.0), (6.72, -.12), (6.9, 0.0)])
        look = track(t, [(5.45, 0.0), (5.68, 1.0), (5.95, 1.0), (6.1, 0.0)])       # the head tips a hair to the feeler that asks
        kw = dict(pitch=H['pitch'], up=H['up'] + self.sink(t), roll=.8 * on, chest=(H['chest'], 0, 0), head=(H['head'] - 5 * dip - 2 * look, shake, 5 * look + .35 * shake),
                  jaws=jaws, waist=(H['waist'] + 1.5 * breath, -.25 * shake, 0), belly=(H['belly'] + 3.2 * breath, 0, 0),
                  feet={'l1': (1.6, 1.7 - self.give(t), -1.8), 'r1': (-1.6, 1.7, 1.1)})
        q = 2.5 * shake / 13
        pat = track(t, [(5.62, 0.0), (5.70, 1.0), (5.78, .1), (5.87, 1.0), (5.96, 0.0)])
        left = track(t, [(2.05, self.HIGH), (2.75, self.AWAY), (5.0, self.AWAY), (5.32, (30, 30, 35, 20)), (5.62, (92, -6, 62, -14)), (5.96, (92, -6, 62, -14)), (6.2, (40, 26, 30, 16)),
                          (6.75, self.HIGH)])
        left = add(left, (9 * pat, 0, 22 * pat, 0))
        right = add(self.HIGH, (-3 * look, 0, 0, 0))
        p = self.a.pose(**kw, feelers=((left[0], left[1] + q), (right[0], right[1] - q)), tips=((left[2] - 2 * abs(q), left[3]), (right[2], right[3])))
        self.kept[t] = p
        return p

    def boxes(self, t):
        t = round(t, 5)
        if t not in self.mats:
            p = self.pose(t)
            self.data = getattr(self, 'data', None) or self.a.data()['bones']
            ms = self.a.matrices(p)
            out = []
            for b, m in zip(self.data, ms):
                for q in b['cubes']:
                    c = [[m[i] * v[0] + m[3 + i] * v[1] + m[6 + i] * v[2] + m[9 + i] for i in range(3)] for v in (q['c'][0], q['c'][4], q['c'][2], q['c'][1])]
                    e = [da.sub(c[i], c[0]) for i in (1, 2, 3)]
                    ln = [da.mk.vlen(v) for v in e]
                    out.append((b['name'], c[0], [mul(v, 1 / n) for v, n in zip(e, ln)], ln))
            self.mats[t] = out, {b['name']: m for b, m in zip(self.data, ms)}
        return self.mats[t]

    def hold(self, bone, p, t):
        """A stage point as a point of this bone at t."""
        m = self.boxes(t)[1][bone]
        d = [p[i] - m[9 + i] for i in range(3)]
        return tuple(sum(m[3 * j + i] * d[i] for i in range(3)) for j in range(3))

    def back(self, bone, q, t, way=False):
        m = self.boxes(t)[1][bone]
        return tuple(m[i] * q[0] + m[3 + i] * q[1] + m[6 + i] * q[2] + (0 if way else m[9 + i]) for i in range(3))


# her legs as the files name them: the ant's right hind leg, and her left front one
HIND, FRONT = 'leg_l3', 'leg_r1'
WALKED = ('thorax', 'petiole', 'head', HIND, HIND + '_lower', HIND + '_foot', FRONT, FRONT + '_lower', FRONT + '_foot')


def stage(p):
    """From the soldier's frame to the stage."""
    return p[2], p[1], -p[0]


# --- the small one -----------------------------------------------------------------------------------------------------
class Small(da.Ant):
    """An ant whose feet can be told a place and the way up there: see legs()."""

    def model_point(self, q):
        a = math.radians(self.yaw)
        x, y, z = q[0] - self.at[0], q[1] - self.lift, q[2] - self.at[1]
        return [v / self.size for v in (x * math.cos(a) - z * math.sin(a), y, x * math.sin(a) + z * math.cos(a))]

    def model_way(self, q):
        a = math.radians(self.yaw)
        return [q[0] * math.cos(a) - q[2] * math.sin(a), q[1], q[0] * math.sin(a) + q[2] * math.cos(a)]

    def legs(self, p, feet, high, out):
        """feet: {leg: (ankle's place, the way up where it stands)}, stage; high: the way her knees go up (model); out: 0 to 1, how much knees and
        toes keep pointing outwards by themselves, where the feet are close under her."""
        rp = self._turn('thorax', p)
        self.missed = {}
        for k in da.LEGS:
            n = f'leg_{da.SIDE[k[0]]}{k[1]}'
            hip0, knee0, foot0 = self.pivot[n], self.knee[k], self.tip[k]
            goal, up = self.model_point(feet[k][0]), self.model_way(feet[k][1])
            hip = list(self.model.world('thorax', tuple(hip0), p))
            a0, b0 = da.sub(knee0, hip0), da.sub(foot0, knee0)
            c = out[k]
            way = unit(mix(unit((goal[0] - hip[0], 0, goal[2] - hip[2])), unit((foot0[0] - hip0[0], 0, foot0[2] - hip0[2])), c))
            pole = [way[i] * (.15 + 1.1 * c) + high[i] * (1 - .55 * c) for i in range(3)]
            knee, foot, miss = da.mk.two_bone(hip, da.mk.vlen(a0), da.mk.vlen(b0), goal, pole, reach=.995)
            if abs(miss) > .02:
                self.missed[k] = round(miss * self.size, 2)
            n0, n1 = da.cross(a0, b0), da.cross(da.sub(knee, hip), da.sub(foot, knee))
            r1 = da.mul(da.frame(da.sub(knee, hip), n1), da.tr(da.frame(a0, n0)))
            r2 = da.mul(da.frame(da.sub(foot, knee), n1), da.tr(da.frame(b0, n0)))
            swing = math.degrees(math.atan2(way[0], way[2]) - math.atan2(foot0[0] - hip0[0], foot0[2] - hip0[2]))
            r3 = da.mul(tip_to(up), da.rot((0, swing, 0)))
            one = (1, 1, 1)
            p[n] = (da.euler(da.mul(da.tr(rp), r1)), (0, 0, 0), one)
            p[n + '_lower'] = (da.euler(da.mul(da.tr(r1), r2)), (0, 0, 0), one)
            p[n + '_foot'] = (da.euler(da.mul(da.tr(r2), r3)), (0, 0, 0), one)
        return p


def tip_to(n):
    """The turn that brings straight up to n the short way."""
    n = da.mk.unit(list(n))
    v, c = (n[2], 0.0, -n[0]), n[1]                 # up x n
    k = 1 / (1 + c) if c > -.99 else 0
    x, y, z = v
    return [[c + x * x * k, x * y * k - z, x * z * k + y], [y * x * k + z, c + y * y * k, y * z * k - x], [z * x * k - y, z * y * k + x, c + z * z * k]]


class Climber(ws.Mover):
    ANKLE = .171                                    # her ankle above what she stands on

    def __init__(self, post):
        self.post = post
        super().__init__(Small('small'), None, [])

    # --- where she is ------------------------------------------------------------------------------------------------
    def on_leg(self, leg, u, h, t):
        """Over a leg of the soldier: u 0 at the foot, 1 at the knee, 2 at the hip; h above it, square to it."""
        a, p = self.post.a, self.post.pose(t)
        f, k, i = (a.world(b, a.pivot[b], p) for b in (leg + '_foot', leg + '_lower', leg))
        lo, hi = (f, k) if u <= 1 else (k, i)
        q = mix(lo, hi, u if u <= 1 else u - 1)
        d = unit(da.sub(hi, lo))
        side = unit(da.cross(d, (0, 1, 0)))
        n = unit(da.cross(side, d))
        q = add(q, mul(n, h))
        return -q[2], q[1], q[0]                    # in the soldier's frame

    def _score(self, start, marks_, seconds):
        g, f = self.g, self.fast
        V = f['travel'] * S / f['period']
        LOW = S * (3 + f['up'])
        k = lambda u, h, t: self.on_leg(HIND, u, h, t)  # noqa: E731
        d = lambda u, h, t: self.on_leg(FRONT, u, h, t)  # noqa: E731
        # (time, place of her chest's middle, heading (0: as the soldier looks, -90: along the way), nose up); then: she stands from here to the next
        self.keys = [(BUMP, (-7.75, LOW, 8.75), -52, 0), (BUMP + .1, (-8.0, LOW + .1, 8.95), -50, 5, 's'), (GO, (-7.9, LOW + .2, 8.85), -44, 14, 's'),
                     (1.2, k(.17, 1.12, 1.2), -38, 30), (1.42, k(.5, 1.0, 1.42), -38, 49), (1.64, k(.84, 1.15, 1.64), -38, 40), (1.84, k(1.12, 1.5, 1.84), -38, 6),
                     (2.06, k(1.55, 1.6, 2.06), -36, 2), (2.28, (-.6, 6.1, .35), -30, 22), (2.5, (-.1, 7.1, -1.9), -22, 27), (TOP, (.05, 7.85, -3.75), -18, 24, 's'),
                     (LEAVE, (.05, 7.85, -3.75), -18, 24, 's'), (4.2, (.45, 7.95, -3.8), -66, 10), (4.42, (1.6, 7.75, -3.45), -103, -14), (4.62, d(1.0, 1.55, 4.62), -90, -34),
                     (4.82, d(.62, 1.1, 4.82), -73, -47), (5.0, d(.22, 1.05, 5.0), -72, -46), (5.18, (9.3, 1.75, -4.1), -76, -24), (OFF, (11.6, LOW, -4.3), -88, 0)]
        self.face = [(0.0, -90), (.12, -90), (BUMP, -52)]
        self.home = [(OFF, -88), (OFF + .42, -158), (OFF + .97, -158), (OFF + 1.42, -90)]
        n = self.N
        self.t0, self.n = self.T0, n
        self.pace = lambda t: 1.0
        self.V = V
        # the ground before and after, at the pace of the stream
        m = round((seconds - self.T0) * n) + 1
        T = [self.T0 + i / n for i in range(m)]
        X = [None] * m
        a, b = round((BUMP - self.T0) * n), round((OFF - self.T0) * n)
        x, z = self.keys[0][1][0], self.keys[0][1][2]
        for i in range(a, -1, -1):
            r = math.radians(track(T[i], self.face))
            X[i] = ((x, LOW, z), track(T[i], self.face), 0.0)
            x, z = x + math.sin(r) * V / n, z + math.cos(r) * V / n
        x, z = self.keys[-1][1][0], self.keys[-1][1][2]
        for i in range(b, m):
            r = math.radians(track(T[i], self.home))
            X[i] = ((x, LOW, z), track(T[i], self.home), 0.0)
            x, z = x - math.sin(r) * V / n, z - math.cos(r) * V / n
        flat = [(q[0], (*q[1], q[2], q[3])) for q in self.keys]
        slope = []
        for i, q in enumerate(self.keys):
            if len(q) > 4:
                slope.append((0.0,) * 5)
            elif 0 < i < len(flat) - 1:
                (t0, p0), (t1, p1), (t2, p2) = flat[i - 1:i + 2]
                h0, h1 = t1 - t0, t2 - t1
                slope.append(tuple(((v1 - v0) / h0 * h1 + (v2 - v1) / h1 * h0) / (h0 + h1) for v0, v1, v2 in zip(p0, p1, p2)))
            else:
                r = math.radians(q[2])
                w = .35 if i == 0 else 1.0          # she is braked by the leg
                slope.append((-math.sin(r) * V * w, 0.0, -math.cos(r) * V * w, 0.0, 0.0))
        j = 0
        for i in range(a + 1, b):
            while T[i] > flat[j + 1][0]:
                j += 1
            h = flat[j + 1][0] - flat[j][0]
            u = (T[i] - flat[j][0]) / h
            c = (2 * u ** 3 - 3 * u * u + 1, (u ** 3 - 2 * u * u + u) * h, 3 * u * u - 2 * u ** 3, (u ** 3 - u * u) * h)
            v = [c[0] * p + c[1] * s + c[2] * q + c[3] * r for p, s, q, r in zip(flat[j][1], slope[j], flat[j + 1][1], slope[j + 1])]
            X[i] = (tuple(v[:3]), v[3], v[4])
        self.X = X
        speed = [math.dist(X[min(i + 1, m - 1)][0], X[max(i - 1, 0)][0]) * n / 2 if 0 < i < m - 1 else V for i in range(m)]
        turn = [abs(X[min(i + 1, m - 1)][1] - X[max(i - 1, 0)][1]) * n / 2 for i in range(m)]
        # her strides: long on the ground, short on the leg; before each stand they come out so that all six feet are down
        rate = [max(v / track(t, [(BUMP, V * f['period']), (GO, 1.9), (2.2, 2.1), (2.6, 2.3), (4.8, 1.9), (OFF, V * f['period'])]), w / 60)
                for t, v, w in zip(T, speed, turn)]
        i1, i2, i3, i4 = (round((t - self.T0) * n) for t in (BUMP + .1, GO, TOP, LEAVE))
        for lo, hi in ((0, i1), (i2, i3)):
            tot = sum(rate[lo:hi]) / n
            want = round((tot - .04 * (lo == 0)) * 2) / 2 + .04 * (lo == 0)
            for i in range(lo, hi):
                rate[i] *= want / tot
        for lo, hi in ((i1, i2), (i3, i4)):
            for i in range(lo, hi):
                rate[i] = 0.0
        done = [0.0]
        for r in rate:
            done.append(done[-1] + r / n)
        self.done = done[:m]
        amp = [track(t, [(BUMP - .05, 1.0), (BUMP + .12, 0.0), (GO, 0.0), (GO + .2, 1.0), (TOP - .1, 1.0), (TOP + .1, 0.0), (LEAVE, 0.0), (LEAVE + .15, 1.0)]) for t in T]
        idle = [0.0]
        for i, t in enumerate(T):
            idle.append(idle[-1] + (0 if rate[i] else (4.4 if t < GO else 2.0) / n))
        self.L = {'v': speed, 'h': [1.0] * m, 'beat': [1.0 if r else 0.0 for r in rate], 'turned': [0.0] * m, 'done': self.done, 'spin': [0.0] * m, 'amp': amp,
                  'feel': [p + q for p, q in zip(self.done, idle)], 'pitch': [q[2] for q in X], 'head': [q[1] for q in X], 'x': [q[0][0] for q in X], 'y': [q[0][1] for q in X],
                  'z': [q[0][2] for q in X]}
        self.L['nod'] = [0.0] * m
        self.path = lambda t: (self.at('z', t), -self.at('x', t), self.at('head', t) + 90)
        self.spots = {}

    # --- where a foot goes ---------------------------------------------------------------------------------------------
    def frame(self, t):
        """(chest's middle, her left, forward, up), on the stage."""
        c = add(stage((self.at('x', t), self.at('y', t), self.at('z', t))), (0, self.post.sink(t) * self.on(t), 0))
        a, b = math.radians(self.path(t)[2]), math.radians(self.at('pitch', t))
        ahead, left = (-math.sin(a), 0, -math.cos(a)), (math.cos(a), 0, -math.sin(a))
        return c, left, add(mul(ahead, math.cos(b)), (0, math.sin(b), 0)), add(mul(ahead, -math.sin(b)), (0, math.cos(b), 0))

    @staticmethod
    def on(t):
        return ease(t, 1.7, 2.2) * (1 - ease(t, 4.4, 4.7))

    @staticmethod
    def close(t):
        """How far apart her feet are, sideways (1: as on the ground) and lengthwise: on a leg they are close in."""
        return (track(t, [(BUMP, 1.0), (1.12, .16), (1.95, .18), (2.25, .55), (2.5, .74), (4.3, .74), (4.62, .16), (5.05, .16), (5.3, 1.0)]),
                track(t, [(GO, 1.0), (1.3, .8), (2.3, .8), (4.3, .8), (5.0, .8), (5.3, 1.0)]))

    def land(self, q, hip, t, near=2.62):
        """The spot under q where a foot can stand: (bone or None for the ground, place, way up)."""
        boxes = self.post.boxes(t)[0]
        found = [(None, (q[0], 0.0, q[2]), (0, 1, 0))]
        for name, o, e, ln in boxes:
            if name not in WALKED:
                continue
            d = da.sub(q, o)
            u = [dot(d, x) for x in e]
            if any(v < -3 or v > w + 3 for v, w in zip(u, ln)):
                continue
            for i in range(3):
                for end in (0, 1):
                    n = mul(e[i], 1 if end else -1)
                    if n[1] < -.35:
                        continue                    # not from below
                    v = [min(max(x, .04), w - .04) if w > .08 else w / 2 for x, w in zip(u, ln)]
                    v[i] = ln[i] * end
                    found.append((name, add(o, *(mul(x, c) for x, c in zip(e, v))), n))
        best = None
        for name, p, n in found:
            cost = math.dist(p, q) + 4 * max(0, math.dist(add(p, mul(n, .17)), hip) - near) + .35 * (1 - n[1])
            if best and cost >= best[0]:
                continue
            up = add(p, mul(n, .1))
            if any(all(-.02 < dot(da.sub(up, o), x) < w + .02 for x, w in zip(e, ln)) for _, o, e, ln in boxes):
                continue                            # that spot is inside something
            best = (cost, name, p, n)
        return best[1:]

    def spot(self, k, n):
        """Where foot k stands in its stride n, held to the body it stands on."""
        if (k, n) not in self.spots:
            mid = self.when(n + DOWN / 2 - TRIPOD[k])
            c, left, ahead, up = self.frame(mid)
            tip, side = self.a.tip[k], 1 if k[0] == 'l' else -1
            f = -tip[2] * S + .15 * S
            wide, long = self.close(mid + (0 if not .9 < mid < 5.4 else .055 * f))
            lat = abs(tip[0]) * S * (wide if wide > .5 or k[1] != '2' else wide * .8)
            q = add(c, mul(left, side * lat), mul(ahead, f * long), mul(up, -1.22 if wide > .4 else -1.0))
            h = self.a.pivot[f'leg_{da.SIDE[k[0]]}{k[1]}']
            hip = add(c, mul(left, h[0] * S), mul(ahead, -h[2] * S), mul(up, (h[1] - 3) * S))
            if q[1] <= .12 and up[1] > .97:
                got = (None, (q[0], 0.0, q[2]), (0, 1, 0))
            else:
                got = self.land(q, hip, mid)
            name, p, nn = got
            if name:
                p, nn = self.post.hold(name, add(p, mul(nn, self.ANKLE)), mid), self.post.hold(name, add(nn, self.post.boxes(mid)[1][name][9:]), mid)
            else:
                p = (p[0], self.ANKLE, p[2])
            self.spots[k, n] = name, p, nn
        return self.spots[k, n]

    def where(self, k, n, t):
        name, p, up = self.spot(k, n)
        return (self.post.back(name, p, t), self.post.back(name, up, t, True)) if name else (p, up)

    def foot(self, k, t):
        phase = self.strides(t) + TRIPOD[k]
        n = math.floor(phase + 1e-9)
        u = phase - n
        p, up = self.where(k, n, t)
        if u <= DOWN:
            return p, up, True
        v = (u - DOWN) / (1 - DOWN)
        p2, up2 = self.where(k, n + 1, t)
        s = smooth(v)
        w = unit(mix(up, up2, s))
        high = .5 if up == up2 == (0, 1, 0) else .62
        return add(mix(p, p2, s), mul(w, high * math.sin(math.pi * v) ** 1.3)), w, False

    # --- one moment ----------------------------------------------------------------------------------------------------
    def pose(self, t):
        a, L = self.a, lambda n, s=t: self.at(n, s)
        c, left, ahead, up = self.frame(t)
        a.at, a.yaw, a.lift = (c[0], c[2]), self.path(t)[2], c[1] - 3 * S
        P, amp, beats = self.fast['period'], L('amp'), self.strides(t)
        beat = lambda k, late=0.0: amp * math.sin(2 * math.pi * (k * (beats - late) - .5 * DOWN))  # noqa: E731
        turn, th = lambda s: self.path(t + s)[2], L('pitch')
        look, trail = -.62 * (turn(.14) - turn(0)), (turn(0) - turn(-.07), turn(-.07) - turn(-.16))
        # her front end is already where she is going, her back end still where she was
        fore = max(-32, min(32, L('pitch', t + .11) - th))
        aft = max(-34, min(34, L('pitch', t - .09) - th))
        jolt = track(t, [(BUMP - .02, 0.0), (BUMP + .07, 1.0), (BUMP + .32, 0.0)])
        feel = track(t, [(BUMP + .12, 0.0), (BUMP + .28, 1.0), (GO + .05, 1.0), (GO + .3, 0.0)])         # her feelers go up the leg, her head after them
        # on top: the front half comes up, a look to one side, to the other, and down again
        top = track(t, [(TOP - .12, 0.0), (TOP + .26, 1.1), (TOP + .42, 1.0), (LEAVE - .2, 1.0), (LEAVE + .1, 0.0)])
        see = track(t, [(TOP + .3, 0.0), (TOP + .46, 1.0), (TOP + .68, 1.0), (TOP + .84, -1.0), (TOP + 1.05, -1.0), (LEAVE + .05, -.6), (LEAVE + .3, 0.0)])
        # her belly is lifted over the ground as she tips up, over the big knee, and over the claw as she steps off
        over = 13 * bump(t, 1.0, 1.44) + 19 * bump(t, 1.82, 2.24) + 14 * bump(t, 5.08, 5.4)
        breath = (1 - amp) * math.sin(2 * math.pi * t / .55)
        kw = dict(up=.09 * beat(2) + .06 * breath + .5 * top, slide=(0, -.35 * jolt), pitch=th + 7 * top, roll=.7 * beat(1), yaw=1.1 * beat(1, .1),
                  chest=(-1 + .3 * fore + 13 * top + 3 * jolt, .3 * look + 8 * see, 0),
                  head=(-3 + .55 * fore + .5 * beat(2, .12) + 3 * top + 9 * jolt + 13 * feel + 7 * bump(t, 1.08, 1.34), .7 * look - .8 * beat(1, .16) + 24 * see, 7 * see),
                  waist=(.45 * aft - 9 * top, .75 * trail[0] - 1.6 * beat(1, .15), 0),
                  belly=(.55 * aft - over + 1.2 * beat(2, .2) + 1.8 * breath - 6 * top + 3 * jolt, .8 * trail[1] - 2.4 * beat(1, .27), 0))
        p = a.pose(**kw)
        feet, self.down = {}, {}
        for k in da.LEGS:
            q, n, self.down[k] = self.foot(k, t)
            feet[k] = (q, n)
        r = da.app(a._turn('body', p), (0, 1, 0))
        k = smooth(abs(th) / 20)
        high = unit(mix((0, 1, 0), r, k))
        a.legs(p, feet, high, {n: smooth(1.15 * (1 - self.close(t)[0])) for n in da.LEGS})
        self.missed = dict(a.missed)
        self.feelers(t, p, c, left, ahead, up, top, see, jolt)
        return p

    def feelers(self, t, p, c, left, ahead, up, top, see, jolt):
        phase0 = self.at('feel', t)
        true, self.done = self.done, self.L['feel']
        quick = .5 * (ease(t, GO, GO + .2) * (1 - ease(t, 2.2, 2.6)) + ease(t, LEAVE, LEAVE + .2) * (1 - ease(t, 4.7, 4.95)))      # she runs: they half hold still
        for i, s in enumerate('lr'):
            side = 1 if s == 'l' else -1

            def tap(n):
                """Where this feeler touches in its beat n: on whatever is there."""
                if (s, n) not in self.spots:
                    when = self.when(n + TAP / 2 - .30 - .5 * i)
                    c, left, ahead, up = self.frame(when)
                    rise = 1.2 * ease(when, BUMP, BUMP + .15) * (1 - ease(when, GO, GO + .2)) + .25 * (n % 3 - 1) * (BUMP < when < GO)
                    q = add(c, mul(left, side * 1.9 * S * (1 if up[1] > .97 else .6)), mul(ahead, 7.3 * S), mul(up, -1.1 + rise))
                    if q[1] < .2 and up[1] > .97:
                        self.spots[s, n] = None, (q[0], .09, q[2])
                    else:
                        name, x, nn = self.land(q, add(c, mul(ahead, 1.2)), when, 3.2)
                        x = add(x, mul(nn, .1))
                        if math.dist(x, q) > 1.6:   # nothing there: she feels in the air
                            name, x = None, q
                        self.spots[s, n] = name, self.post.hold(name, x, when) if name else x
                name, x = self.spots[s, n]
                return self.post.back(name, x, t) if name else x
            phase = phase0 + .30 + .5 * i
            n = math.floor(phase)
            v = max(0.0, (phase - n - TAP) / (1 - TAP))
            rise = math.sin(math.pi * v)
            q = add(mix(tap(n), tap(n + 1), smooth(v)), mul(up, .6 * rise), mul(left, side * .3 * rise), mul(ahead, .2 * rise))
            self._reach(p, s, a_goal(self.a, q), 0.0)
            wave = math.sin(2 * math.pi * 1.7 * (t - TOP) + 2.2 * i)
            tall = (44 + 10 * wave + 8 * side * see, 20 + 9 * math.cos(2 * math.pi * 1.7 * (t - TOP) + 2.2 * i)), (20 + 12 * wave, 6)
            for bone, v, b in ((f'antenna_{da.SIDE[s]}_1', tall[0], (30, 24)), (f'antenna_{da.SIDE[s]}_2', tall[1], (20, 14))):
                r = p[bone][0]
                r = mix(r, (-b[0], -side * b[1], 0), .8 * jolt)
                r = mix(r, (12 if bone[-1] == '1' else 24, -side * (12 if bone[-1] == '1' else 4), 0), quick)
                p[bone] = (mix(r, (-v[0], -side * v[1], 0), min(1, top)), *p[bone][1:])
        self.done = true


def a_goal(a, q):
    return a.model_point(q)


def cast():
    post = Post()
    w = Climber(post)
    # the soldier feels each pair of feet come down on her
    falls = []
    for n in range(0, 200):
        for off in (0, .5):
            t = w.when(n - off)
            if 1.0 < t < 5.05 and not TOP < t < LEAVE:
                falls.append(t)
    post.falls = falls
    post.kept.clear()
    post.mats.clear()
    w.spots.clear()
    return post, w


def scene():
    post, w = cast()
    scene.cast = post, w

    def pose_at(t):
        return {'soldier': post.pose(t), 'small': w.pose(t)}
    return [post.a, w.a], pose_at, SECONDS


def eye(t):
    """The film's two cameras, still: from the side she comes from, and from the side she goes off to."""
    return [{'from': [-20, 13, 47], 'to': [1.5, 4.2, 1.5], 'fov': 24}, {'from': [40, 21, -44], 'to': [2.5, 3.0, -4], 'fov': 26}]
