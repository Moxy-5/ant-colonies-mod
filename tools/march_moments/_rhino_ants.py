"""The ants of the fight with the rhinoceros beetle (rhino_*.py): walkers who go anywhere and act on top of it, and one who has lost the ground.

    way = [('in', 2.05, [(x, z), (x, z)], yaw), ('step', 3.0, 3.3, (x, z, yaw)), ('ride', 4, 7, place), ('out', 6.0, [(x, z), (x, z)])]
    w = Goer('medium', 'm1', way, seconds, acts)    # acts(t) -> words, all may be left out:
        more={...}          added to the walk's pose: up, slide, pitch, roll, yaw, chest, head, waist, belly, jaws (Ant.pose's words), feet_more={leg: (left, up, ahead)}
        goal=(x, y, z), hold=0..1      where the middle of her jaws must be; the body goes along, the feet stay where they stand
        feelers=((up, out, up, out), (...)), feel=0..1     both halves of the left and of the right feeler, instead of tapping
        pat={'l': ((x, y, z), 0..1)}   the tip of a feeler on this place
    p = w.pose(t)
    way: 'in' has been going on for ever and ends at that second; 'step' goes to a place while she faces where she is told; 'ride' follows place(t); 'out' never ends.
    a step may name its strides as a fifth thing. Feet that are down stay on their spot of the ground in all of them.

    f = Loose('small', 'slider')                    # her body is put where it is told, each foot too
    p = f.pose_at(yaw, pitch, roll, feet={leg: ((x, y, z), up)}, body=(x, y, z) or jaws=(x, y, z), **words)
"""
import math

import _rhino as rk
import cricket_caught as cc
import driver_ants as da
import driver_ants_guard as gd
import driver_ants_walks as ws
import over_the_guard as og
import wrong_way as ww
from driver_ants_walk import DOWN, TRIPOD, Walk, smooth

ZERO = (0, 0, 0)
track, ease, pulse, angles = gd.track, gd.ease, cc.pulse, cc.angles
FAST = {**ww.FAST, 'soldier': .25 * da.PER_BLOCK}   # stage units a second


def mix(a, b, k):
    return gd.mix(a, b, k) if isinstance(a, (tuple, list)) else a + (b - a) * k


def near(yaw, to):
    """The same heading, told so that it is the short way from `to`."""
    return yaw + 360 * round((to - yaw) / 360)


def facing(a, b):
    """The yaw of one at a who looks at b (x, z)."""
    return math.degrees(math.atan2(a[0] - b[0], a[1] - b[1]))


def ahead(at, yaw, far, side=0.0):
    """The place so far before (and to her left of) one who stands at `at` with this yaw."""
    a = math.radians(yaw)
    return at[0] - math.sin(a) * far + math.cos(a) * side, at[1] - math.cos(a) * far - math.sin(a) * side


class Goer(ws.Mover):
    def __init__(self, kind, label, way, seconds, acts=lambda t: {}, v=None):
        a = cc.Biter(kind, label=label)
        a.nods = False
        Walk.__init__(self, a, None, None, **{**ws.EXTRA, **ws.WALKS[kind]})
        self.fast, self.foot, self.acts, self.kind = {**self.g, **ws.HURRY[kind]}, 0.0, acts, kind
        g, n = self.g, self.N
        m = round((seconds + 1.5 - self.T0) * n) + 1
        T = [self.T0 + i / n for i in range(m)]
        V, stride = v or FAST[kind], self.fast['travel'] * a.size
        X, rate, at, self.stands, free = [None] * m, [0.0] * m, None, [], None
        idx = lambda t: min(m - 1, max(0, round((t - self.T0) * n)))  # noqa: E731
        for i, seg in enumerate(way):
            what = seg[0]
            if what == 'at':                        # she stands there from the beginning
                at = seg[1]
                X[0], free = tuple(at), self.T0
                continue
            if what == 'in':
                _, t1, pts, end = seg[:4]
                brake = seg[4] if len(seg) > 4 else (.16 if kind != 'soldier' else .5)
                line = cc.Raider._way(list(pts), None, end)
                gone = [0.0]
                for p, q in zip(line, line[1:]):
                    gone.append(gone[-1] + math.dist(p[:2], q[:2]) + .055 * abs(q[2] - p[2]))
                i0, i1, j = 0, idx(t1), len(line) - 1
                was = None
                for q in range(i1, -1, -1):
                    s = t1 - T[q]
                    left = min(V * (s - brake / 2 if s > brake else s * s / (2 * brake)), gone[-1])
                    while j > 0 and gone[j] > gone[-1] - left:
                        j -= 1
                    X[q] = self._on(line, gone, j, gone[-1] - left)
                    if was is not None:
                        rate[q] = (left - was) * n / stride
                    was = left
            elif what == 'out':
                _, t0, pts = seg[:3]
                line = cc.Raider._way([at[:2], *pts, tuple(2 * p - q for p, q in zip(pts[-1], pts[-2] if len(pts) > 1 else at)), ], at, facing(pts[-2] if len(pts) > 1 else at, pts[-1]))
                last = line[-1]
                a_ = math.radians(last[2])
                line += [(last[0] - math.sin(a_) * k * 5, last[1] - math.cos(a_) * k * 5, last[2]) for k in range(1, 40)]
                gone = [0.0]
                for p, q in zip(line, line[1:]):
                    gone.append(gone[-1] + math.dist(p[:2], q[:2]) + .055 * abs(q[2] - p[2]))
                i0, i1, j = idx(t0), m - 1, 0
                was = 0.0
                for q in range(i0, m):
                    s = T[q] - t0
                    left = V * (s * s / .5 if s < .25 else s - .125)
                    while j < len(gone) - 2 and gone[j + 1] < left:
                        j += 1
                    X[q] = self._on(line, gone, j, left)
                    rate[q] = (left - was) * n / stride
                    was = left
            else:
                t0, t1 = seg[1:3]
                i0, i1 = idx(t0), idx(t1)
                if what == 'step':
                    to = (*seg[3][:2], near(seg[3][2], at[2]) if len(seg[3]) > 2 else at[2])
                    place = lambda t, a0=at, to=to, t0=t0, t1=t1: tuple(p + (q - p) * smooth((t - t0) / (t1 - t0)) for p, q in zip(a0, to))  # noqa: E731
                else:
                    place = seg[3]
                L = [tuple(place(T[q])) for q in range(i0, i1 + 1)]
                go = [math.dist(p[:2], q[:2]) / (.62 * stride) + abs(q[2] - p[2]) / g['spin'] for p, q in zip(L, L[1:])] + [0.0]
                tot = sum(go)
                want = seg[4] if len(seg) > 4 else max(.5, round(tot * 2) / 2)
                for q, p in zip(range(i0, i1 + 1), L):
                    X[q] = p
                    rate[q] = go[q - i0] * n
                if tot > 1e-9:
                    for q in range(i0, i1):
                        rate[q] *= want / tot
            at = X[i1]
            if free is not None:
                self.stands.append((free, T[i0]))
            free = T[i1]
        if free is not None and free < T[-1]:
            self.stands.append((free, T[-1]))
        for q in range(1, m):
            X[q] = X[q] or X[q - 1]
        for q in range(m - 2, -1, -1):
            X[q] = X[q] or X[q + 1]
        done = [0.0]
        for r in rate[:-1]:
            done.append(done[-1] + r / n)
        first = idx(self.stands[0][0]) + 2 if self.stands else 0
        off = done[min(first, m - 1)]
        done = [d - off + .04 for d in done]
        on = [float(r > 1e-6) for r in rate]
        w, cum = round(.4 * g['period'] * n), [0.0]
        for c in on:
            cum.append(cum[-1] + c)
        amp = [smooth((cum[min(m, q + w + 1)] - cum[max(0, q - w)]) / (min(m, q + w + 1) - max(0, q - w))) for q in range(m)]
        v = [math.dist(X[max(0, q - 1)][:2], X[min(m - 1, q + 1)][:2]) * n / 2 for q in range(m)]
        idle, c = [], 0.0
        for q in range(m):
            idle.append(c)
            c += (1 - on[q]) * g['idle'] / n
        self.L = dict(v=v, h=[smooth(q / V) for q in v], beat=on, turned=[0.0] * m, done=done, spin=[0.0] * m, amp=amp, feel=[d + q for d, q in zip(done, idle)],
                      x=[q[0] for q in X], z=[q[1] for q in X], head=[q[2] for q in X])
        self.done, self.t0, self.n, self.pace = done, self.T0, n, lambda t: 1.0
        self.path = lambda t: (self.at('x', t), self.at('z', t), self.at('head', t))
        hard = g['travel'] * a.size / g['period'] / (g['brake'] * g['period'])
        self.L['nod'] = self._spring(g['slow'], g['ring'], g['dip'] / hard)
        self.L['lean'] = self._spring(2.2 * g['slow'], .8, g['lean'] / hard)

    @staticmethod
    def _on(line, gone, j, s):
        h = min(1, max(0, (s - gone[j]) / max(1e-9, gone[min(j + 1, len(gone) - 1)] - gone[j])))
        return tuple(a + (b - a) * h for a, b in zip(line[j], line[min(j + 1, len(line) - 1)]))

    def stepped(self, t, off, down, spot):
        """A foot that is down through a stand is put down for the stand: she stands with all six under her."""
        if down != DOWN:
            return super().stepped(t, off, down, spot)

        def middle(n):
            a, b = self.when(n - off), self.when(n + DOWN - off)
            for s0, s1 in self.stands:
                if a <= s0 + .01 and b >= s1 - .01:
                    return (max(s0, -1.9) + s1) / 2
            return self.when(n + DOWN / 2 - off)
        n = math.floor(self.strides(t) + off)
        u, here = self.strides(t) + off - n, spot(middle(n))
        if u <= down:
            return here, 0.0
        v, there = (u - down) / (1 - down), spot(middle(n + 1))
        return tuple(p + (q - p) * smooth(v) for p, q in zip(here, there)), v

    def pose(self, t, words=None):
        a, w = self.a, self.acts(t) if words is None else words
        a.more, a.feet_more = w.get('more', {}), w.get('feet_more', {})
        a.goal, a.hold = w.get('goal'), w.get('hold', 0.0)
        a.lift = w.get('lift', 0.0)
        self.tapping, self.lead = {}, 0.0
        p = ws.Mover.pose(self, t)
        if w.get('feel'):
            angles(p, w['feelers'], w['feel'])
        for s, (q, k) in w.get('pat', {}).items():
            if k > 0:
                free = {b: p[b] for b in p if b.startswith('antenna_' + da.SIDE[s])}
                self._reach(p, s, own(a, q), 0)
                for b in free:                      # the short way from her tapping to the touch
                    p[b] = (tuple(da.euler(rk.between(da.rot(free[b][0]), da.rot(p[b][0]), k))), *p[b][1:])
        return p


def own(a, q):
    """A place on the stage in the units of an ant who stands level."""
    return da.app(da.tr(da.rot((0, a.yaw, 0))), [(q[0] - a.at[0]) / a.size, (q[1] - a.lift) / a.size, (q[2] - a.at[1]) / a.size])


class Loose(og.Small):
    """She has lost the ground, or stands on something that is not flat: her body and each foot are put where they are told."""
    ANKLE = .38                                     # her ankle above what she stands on, own units

    def __init__(self, kind, label):
        super().__init__(kind, label=label)
        self.kind = kind
        self.bite = .10

    _mid = cc.Biter._mid

    @property
    def a(self):
        return self

    def jaw(self, p):
        return self.place(self._mid(p))

    def spread(self, k, body, yaw, pitch, roll=0.0, wide=1.0, long=1.0, low=0.0):
        """Where a foot would stand if the ground were tilted with her: (place, way up)."""
        r = da.mul(da.rot((0, yaw, 0)), da.rot((-pitch, 0, roll)))
        q = [self.tip[k][0] * wide, self.ANKLE - 3 + low, self.tip[k][2] * long]
        return tuple(b + self.size * v for b, v in zip(body, da.app(r, q))), tuple(da.app(r, (0, 1, 0)))

    def pose_at(self, yaw, pitch, roll, feet, body=None, jaws_at=None, knees=0.0, feelers=((24, 24, 6, 16), (24, 24, 6, 16)), **words):
        """body: the middle of her chest (3 units above her soles). feet: {leg: (place of the ankle, the way up there)}."""
        self.yaw, self.at, self.lift = yaw, (0.0, 0.0), 0.0
        turn = da.rot((-pitch, 0, roll))
        up = words.pop('up', 0.0)
        # the kit turns her about her own body joint; the chest's middle is kept where it is told
        kw = dict(pitch=pitch, roll=roll, up=up, **words)
        p = super().pose(**kw)
        mid = self.world('thorax', (0, 3, 0), p) if jaws_at is None else self.jaw(p)
        to = body if jaws_at is None else jaws_at
        self.at, self.lift = (to[0] - mid[0], to[2] - mid[2]), to[1] - mid[1]
        high = da.mk.unit([.5 * v + (.5 if i == 1 else 0) for i, v in enumerate(da.app(turn, (0, 1, 0)))])
        self.legs(p, feet, high, {k: knees for k in da.LEGS})
        angles(p, feelers, 1.0)
        return p


class Clinger(Loose):
    """The stubborn one: she has something in her jaws that is stronger than she is. Her jaws are always at grip(t) (stage); behind them her body hangs, drags and swings
    by itself (a weight on a string that stands on its hind feet), so whatever the beetle does is seen in her a moment later.

    back(t): the heading in which the thing pulls her (her own when she hangs straight behind). words(t) -> all may be left out:
        round  degrees she walks round her grip (+ to her right), strong 0..1 how much she wants to be there
        trot   0..1: her feet run along; else they trail over the ground behind her.   plant 0..1: also the middle feet are on the ground, she stands
        paddle 0..1: feet that are in the air run for nothing.   feelers, head, belly, jaws, up: as pose_at; tug 0..1: she pulls"""
    LONG = 6.9                                      # from the middle of her chest to her jaws, own units
    N = 240

    def __init__(self, grip, back, seconds, words=lambda t: {}, label='stubborn', kind='small', t0=-1.2):
        super().__init__(kind, label)
        self.grip, self.back, self.words, self.t0 = grip, back, words, t0
        s, n, L = self.size, self.N, self.LONG * self.size
        G = grip(t0)
        a = math.radians(back(t0))
        c, v = [G[0] + math.sin(a) * L, 3 * s, G[2] + math.cos(a) * L], [0.0, 0.0, 0.0]
        spots, swing = {}, {}
        self.log = []
        for i in range(round((seconds + .2 - t0) * n) + 1):
            t = t0 + i / n
            w, G = words(t), grip(t)
            h = math.radians(back(t) + w.get('round', 0.0))
            want = [G[0] + math.sin(h) * L, 0, G[2] + math.cos(h) * L]
            k = 60 * w.get('strong', .15)
            floor = max(3 * s, G[1] - 4.5 * s)
            f = [k * (want[0] - c[0]) - 7 * v[0], 260 * (floor - c[1]) - 16 * v[1], k * (want[2] - c[2]) - 7 * v[2]]
            v = [p + q / n for p, q in zip(v, f)]
            was = list(c)
            c = [p + q / n for p, q in zip(c, v)]
            c[1] = max(c[1], 2.6 * s)
            d = [p - q for p, q in zip(c, G)]
            m = math.sqrt(sum(q * q for q in d))
            c = [g + q * L / m for g, q in zip(G, d)]
            v = [(p - q) * n for p, q in zip(c, was)]
            yaw = math.degrees(math.atan2(c[0] - G[0], c[2] - G[2]))
            pitch = math.degrees(math.asin(max(-1, min(1, (G[1] - c[1]) / L))))
            for j, q in enumerate(da.LEGS):         # where each foot is on the ground
                r = da.app(da.rot((0, yaw, 0)), [self.tip[q][0] * s, 0, (self.tip[q][2] * (1 - .25 * min(1, max(0, pitch / 45)))) * s])
                home = (c[0] + r[0], c[2] + r[2])
                at = spots.setdefault(q, home)
                far = math.dist(at, home)
                if q in swing:
                    u, a0 = swing[q]
                    u += 1 / n / .10
                    to = (home[0] + .05 * v[0], home[1] + .05 * v[2])
                    if u >= 1:
                        spots[q] = to
                        del swing[q]
                    else:
                        swing[q] = (u, a0)
                        e = u * u * (3 - 2 * u)
                        spots[q] = tuple(p + (o - p) * e for p, o in zip(a0, to))
                elif w.get('trot', 0) > .5 or w.get('plant', 0) > .5:
                    if far > (1.0 if w.get('trot', 0) > .5 else .8) * (1 + .12 * (j % 3)) and sum(1 for o in swing) < 3 and not ({q[0] + str(int(q[1]) + 1), q[0] + str(int(q[1]) - 1), ('r' if q[0] == 'l' else 'l') + q[1]} & set(swing)):
                        swing[q] = (0.0, at)
                elif far > 1.25:                    # it trails
                    spots[q] = tuple(o + (p - o) * 1.25 / far for p, o in zip(at, home))
            lift = {q: math.sin(math.pi * swing[q][0]) * .55 if q in swing else 0.0 for q in da.LEGS}
            self.log.append((tuple(c), near(yaw, self.log[-1][1]) if self.log else yaw, pitch, {q: (*spots[q], lift[q]) for q in da.LEGS}))

    def at_time(self, t):
        x = min(max((t - self.t0) * self.N, 0), len(self.log) - 1.001)
        i = int(x)
        a, b, k = self.log[i], self.log[i + 1], x - i
        return mix(a[0], b[0], k), mix(a[1], b[1], k), mix(a[2], b[2], k), {q: mix(a[3][q], b[3][q], k) for q in a[3]}

    def pose(self, t):
        s, w = self.size, dict(self.words(t))
        c, yaw, pitch, spots = self.at_time(t)
        for k in ('round', 'strong', 'trot'):
            w.pop(k, 0)
        plant, paddle, tug = w.pop('plant', 0.0), w.pop('paddle', 0.0), w.pop('tug', 0.0)
        head = w.pop('head', ZERO)
        up = ease(pitch, 14, 34)                    # how much of her front is off the ground
        body = pitch * .84 + 6 * tug
        turn, feet = da.mul(da.rot((0, yaw, 0)), da.rot((-body, 0, 0))), {}
        for k in da.LEGS:
            e = 1 if k[0] == 'l' else -1
            air = {'1': ease(pitch, 8, 20), '2': ease(pitch, 16, 32) * (1 - plant), '3': 0.0}[k[1]]
            x, z, h = spots[k]
            run = math.sin(2 * math.pi * 4.6 * t + (0 if k in ('l1', 'r2', 'l3') else math.pi))
            q = da.app(turn, [e * (abs(self.tip[k][0]) * .72 + .3 * paddle * run) * s, (-2.3 + .5 * paddle * run) * s, (self.tip[k][2] * .7 + (-.6 if k[1] == '1' else 1.0) - 1.1 * paddle * run) * s])
            hang = tuple(i + j for i, j in zip(c, q))
            hang = (hang[0], max(hang[1], self.ANKLE * s), hang[2])
            feet[k] = (mix((x, self.ANKLE * s + h, z), hang, air), mix((0, 1, 0), tuple(da.app(turn, (0, .8, -.4))), air))
        w.setdefault('belly', ZERO)
        w['belly'] = (w['belly'][0] - .62 * body * up - 3 * tug, *w['belly'][1:])
        w['waist'] = (-.30 * body * up, 0, 0)
        return self.pose_at(yaw, body, w.pop('roll', 0.0), feet, jaws_at=self.grip(t), head=(head[0] + (pitch - body), *head[1:]), jaws=w.pop('jaws', -3), **w)
