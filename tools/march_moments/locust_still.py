"""What holds still is missed: the raid streams past a locust that does not stir. One brushes its face; a small one goes up its hind leg, over its back and its head
and down its feeler, which bends under her like a twig, and springs back up when she steps off. That is all it takes: one ant stops. A held breath. Her feeler
finds the drawn-up leg, and the leg goes off.

The climber's feet are set down on the nearest spot of the locust and stay on that spot (as in over_the_guard.py). The locust's feet are told where they are:
on the ground, drawn up to kick or to leap, out straight, and trailing in the air."""
import math

import _cricket as ck
import _locust as lo
import cricket_caught as cc
import driver_ants as da
import driver_ants_guard as gd
import driver_ants_walks as ws
import over_the_guard as og
from driver_ants_walk import DOWN, TAP, TRIPOD, smooth

REASON = 'a locust sits beside the way and does not stir; the ants are blind, and what holds still and smells of nothing alarming is only a thing to walk round or over'
TRUE = ('Borrowed from the American army ant Eciton burchelli: prey that stayed motionless was often missed, and attacked as soon as it moved (Rettenmeyer 1961); not seen on driver ants. '
        'True of driver ants: they are blind, walk over what lies in their way, and what flees them "often run or jump the wrong way" (Tercel and others 2026, a review). '
        'True of locusts: they kick with one hind leg at what touches them; the shin is first drawn up against the thigh and held for .3 to 1 s while the muscle loads the spring in the knee, '
        'then the leg is out straight in a few thousandths of a second (Heitler & Burrows 1977, Burrows & Morris 2001); the leap is the same with both; the wings open 20 to 30 thousandths '
        'of a second after the feet have left the ground (Pond 1972). Invented: the way over its back, the feeler that bends like a twig, that one ant alone notices, how far she flies, every timing.')
PLACE = 'edge'
IN = {'passer': .31, 'small': .28, 'crook': .31}
OUT = {'passer': .31, 'small': .28, 'crook': .31}
SECONDS = 8.6
CALM = .30                                          # until here it still moves its feelers
BRUSH = 1.38                                        # a feeler goes over its face
UP, KNEE, BACK, HEAD, TWIG, OFF = 1.00, 1.72, 2.25, 3.05, 3.42, 3.90      # the climber: foot of the leg, knee, back, head, on the feeler, off it
FLICK = 3.79
STOP, LOOK = 4.34, 4.50                             # one ant stands; her head is round
COCK = (4.75, 5.55)                                 # the hind legs are drawn up, slowly
GO, TOUCH, KICK = 5.18, 5.86, 5.90
DOWN_AGAIN = 6.46                                   # she is back on her feet
LEAP = 6.62
marks = {'brush': BRUSH, 'up the leg': UP, 'on its head': HEAD, 'on the feeler': TWIG, 'flick': FLICK, 'one stops': STOP, 'touch': TOUCH, 'kick': KICK, 'leap': LEAP}

S, track, ease, mix = lo.S, gd.track, gd.ease, gd.mix
s1 = da.SIZE['small']
add, mul, dot, unit = og.add, og.mul, og.dot, og.unit
LEG = 'leg_r3_'                                     # the leg she goes up, and the one that kicks: on the camera's side
WALKED = ('body', 'head', 'abdomen_1', 'forewing_l', 'forewing_r', LEG + 'femur', LEG + 'tibia', LEG + 'tarsus', 'antenna_r', 'antenna_r_tip')


def ring(t, at, hz, fade):
    """Something let go that swings out: 1 at once, then back and forth, ever less."""
    return 0.0 if t < at else math.exp(-(t - at) / fade) * math.cos(2 * math.pi * hz * (t - at))


# --- the locust --------------------------------------------------------------------------------------------------------
class Still(og.Post):
    """og.Post's boxes(), hold() and back() on another body."""
    TURN = 14                                       # it aims before it leaps: this far to its left, over the column

    def __init__(self):
        self.a = lo.whole()
        self.kept, self.mats, self.data = {}, {}, self.a.data()['bones']
        self.R = {k: (v[0], 0.0, -v[2]) for k, v in self.a.tiptoe.items()}          # its feet: left, up, ahead; model units

    def sink(self, t):
        return 0.0

    def air(self, t):
        """(ahead, up, nose up) of its body in the leap, stage units and degrees."""
        u = max(0.0, t - LEAP)
        return 92 * u, 58 * u - 62 * u * u, 26 * smooth(u / .05) - 22 * smooth((u - .1) / .5)

    def foot(self, k, t):
        """Where a foot's tip is before it leaves the ground: left, up, ahead."""
        x, y, z = self.R[k]
        w = 1 if k[0] == 'l' else -1
        if k[1] != '3':
            return x, y, z
        near = (w * 5.6, 0.0, -6.2)                 # drawn up under the thigh
        k0 = ease(t, *COCK)
        up = .5 * math.sin(math.pi * k0)
        q = mix((x, y, z), near, k0)
        q = (q[0], q[1] + up, q[2])
        if k == 'r3':
            load = (w * 6.2, 3.2, -4.6)             # the one that will kick comes off the ground, shut tight
            q = mix(q, load, ease(t, COCK[1] - .15, COCK[1] + .1))
            out = (-25.4, 6.4, -13.6)
            q = mix(q, out, smooth((t - KICK) / .034))
            q = mix(q, (-20, 5.5, -13), ease(t, KICK + .08, KICK + .2))
            q = mix(q, near, ease(t, KICK + .22, KICK + .50))
        return q

    def pose(self, t):
        t = round(t, 5)
        if t in self.kept:
            return self.kept[t]
        a, T = self.a, lambda *k: track(t, k)
        w = 2 * math.pi
        calm = 1 - ease(t, CALM - .12, CALM + .05)
        cock = ease(t, *COCK)
        on = track(t, [(TWIG - .25, 0.0), (TWIG, .45), (TWIG + .28, 1.0), (FLICK, 1.0), (FLICK + .035, 0.0)])
        flick = ring(t, FLICK + .03, 7.5, .13)
        jolt = ring(t, KICK + .02, 6, .09)
        ahead, high, nose = self.air(t)
        u = t - LEAP
        aim = self.TURN * ease(t, KICK + .22, LEAP - .04)
        a.yaw = aim
        c, s = math.cos(math.radians(aim)), math.sin(math.radians(aim))
        a.at, a.lift = (-ahead * s, -ahead * c), 0.0
        dip = ease(t, KICK + .22, LEAP - .05)
        up = -1.2 * cock - 1.5 * dip * (1 - smooth(u / .03)) + .35 * jolt + high / S
        if u > 0:
            up += 1.2 * smooth(u / .05)
        spread = ease(t, LEAP + .03, LEAP + .13)
        beat = math.sin(w * 11 * (u - .05))
        wings = (spread, 30 + 34 * beat, 4, 6 + 12 * math.cos(w * 11 * (u - .05)), 12 * math.cos(w * 11 * (u - .05)))
        lash = 6 * calm * math.sin(w * .7 * t)
        fly = smooth(u / .08)
        back = (18 * fly, 26 * fly, 4 * fly)
        fr = (4 + lash - 46 * on + 24 * flick, 2 - 6 * on, 3 + 38 * on - 26 * flick)
        fl = (4 - lash, 2 + 4 * calm * math.sin(w * .5 * t + 1), 3)
        fr, fl = (tuple(p + q for p, q in zip(f, back)) for f in (fr, fl))
        # its feet: on the stage they stay where they stood though it turns to aim; then they trail
        tips = {}
        legs = {}
        for k in lo.LEGS:
            q = self.foot(k, min(t, LEAP))
            sd = 1 if k[0] == 'l' else -1
            if u <= 0:
                h = mix(q, self.turned(q, aim), dip) if k[1] == '3' else q
                tips[k] = (h[0] * S, h[1] * S, -h[2] * S)
            else:
                # the big ones push until they are straight, then hang back; the small ones are drawn in
                stay = self.turned(q, aim)
                stage = (stay[0] * S, stay[1] * S, -stay[2] * S)
                own = a._at(stage)
                gone = {'1': (sd * 5.0, up + 1.2, 10.5), '2': (sd * 6.0, up + .8, 1.0), '3': (sd * 5.0, up - 1.0, -26.0)}[k[1]]
                j = smooth(u / (.05 if k[1] == '3' else .09))
                own = [own[0], own[1], -own[2]]
                e = mix(own, gone, j)
                legs[k] = tuple(p - r for p, r in zip(e, (a.tiptoe[k][0], a.tiptoe[k][1], -a.tiptoe[k][2])))
        poles = {k: (.6 if k[0] == 'l' else -.6, 1.0, -.25) for k in ('l3', 'r3')}
        if t > KICK - .01 and u <= 0:
            poles['r3'] = (-.5, 1.0, .1)
        p = a.pose(up=up, slide=(0, -.5 * cock * (u <= 0)), pitch=5 * dip * (u <= 0) + 2.5 * cock * (u <= 0) + nose + 1.5 * jolt, roll=-3 * jolt + 2 * cock * (u <= 0), head=(-2 * cock, 0, 0),
                   belly=(1.2 * calm * math.sin(w * 1.1 * t) + 3 * cock * (u <= 0), 0, 0), wings=wings if spread > 0 else lo.SHUT, feelers=(fl, fr), tips=tips, legs=legs, poles=poles)
        self.missed = dict(a.missed)
        self.kept[t] = p
        return p

    @staticmethod
    def turned(q, deg):
        """A place (left, up, ahead) that goes along when the body turns to its left."""
        c, s = math.cos(math.radians(deg)), math.sin(math.radians(deg))
        return q[0] * c + q[2] * s, q[1], q[2] * c - q[0] * s


# --- the one who goes over it --------------------------------------------------------------------------------------------
class Over(og.Climber):
    """og.Climber's feet on the locust: the way is told in keys (time, place of her chest's middle on the stage, heading, nose up)."""

    def on_leg(self, u, h, t):
        """Over the hind leg: u 0 at the foot, 1 at the knee, 2 at the hip; h above it, square to it."""
        a, p = self.post.a, self.post.pose(t)
        f, k, i = (a.world(LEG + b, a.pivot[LEG + b], p) for b in ('tarsus', 'tibia', 'femur'))
        a1, b1 = (f, k) if u <= 1 else (k, i)
        d = unit(da.sub(b1, a1))
        n = unit(da.cross(unit(da.cross(d, (0, 1, 0))), d))
        n = n if n[1] > 0 else mul(n, -1)
        return add(mix(a1, b1, u if u <= 1 else u - 1), mul(n, h))

    def twig(self, u, h, t):
        """Over its feeler: u 0 at the root, 1 at the joint, 2 at the tip."""
        a, p = self.post.a, self.post.pose(t)
        q = [a.world('antenna_r', a.pivot['antenna_r'], p), a.world('antenna_r_tip', a.pivot['antenna_r_tip'], p), a.world('antenna_r_tip', (-1.12, 10.45, -23.5), p)]
        a1, b1 = (q[0], q[1]) if u <= 1 else (q[1], q[2])
        d = unit(da.sub(b1, a1))
        n = unit(da.cross(unit(da.cross(d, (0, 1, 0))), d))
        n = n if n[1] > 0 else mul(n, -1)
        return add(mix(a1, b1, u if u <= 1 else u - 1), mul(n, h))

    def _score(self, start, marks_, seconds):
        g, f = self.g, self.fast
        V = f['travel'] * s1 / f['period']
        LOW = s1 * (3 + f['up'])
        L, W = self.on_leg, self.twig
        self.keys = [(UP - .12, (-3.7, LOW, 11.2), 0, 0), (UP + .12, L(.02, 1.25, UP), 0, 24), (UP + .36, L(.45, 1.0, UP), -2, 58), (KNEE, L(.93, 1.25, KNEE), -8, 34),
                     (BACK - .22, (-2.4, 7.95, .9), -22, -10), (BACK, (-1.0, 7.25, -.6), -14, -7), (BACK + .4, (-.55, 7.45, -3.3), 0, 6), (HEAD, (-.65, 7.55, -5.9), 6, -6),
                     (TWIG, add(W(.55, 1.25, TWIG), (0, 0, 0)), 8, -30), (TWIG + .18, W(1.0, .95, TWIG + .18), 8, -40), (TWIG + .35, W(1.5, .85, TWIG + .35), 8, -50), (OFF, (-2.0, 1.75, -14.3), 6, -14), (OFF + .16, (-2.2, LOW, -17.2), 4, 0)]
        n = self.N
        self.t0, self.n, self.pace, self.V = self.T0, n, (lambda t: 1.0), V
        m = round((SECONDS + 1 - self.T0) * n) + 1
        T = [self.T0 + i / n for i in range(m)]
        X = [None] * m
        a, b = (round((self.keys[j][0] - self.T0) * n) for j in (0, -1))
        x, z = self.keys[0][1][0], self.keys[0][1][2]
        for i in range(a, -1, -1):
            X[i] = ((x, LOW, z), 0.0, 0.0)
            z += V / n
        x, z, h = self.keys[-1][1][0], self.keys[-1][1][2], self.keys[-1][2]
        for i in range(b, m):
            yaw = h * (1 - smooth((T[i] - T[b]) / .5)) + 26 * math.sin(math.pi * min(1, max(0, (T[i] - T[b] - .1) / 1.2)))
            X[i] = ((x, LOW, z), yaw, 0.0)
            x, z = x - math.sin(math.radians(yaw)) * V / n, z - math.cos(math.radians(yaw)) * V / n
        flat = [(q[0], (*q[1], q[2], q[3])) for q in self.keys]
        slope = []
        for i, (t1, p1) in enumerate(flat):
            if 0 < i < len(flat) - 1:
                (t0, p0), (t2, p2) = flat[i - 1], flat[i + 1]
                h0, h1 = t1 - t0, t2 - t1
                slope.append(tuple(((v1 - v0) / h0 * h1 + (v2 - v1) / h1 * h0) / (h0 + h1) for v0, v1, v2 in zip(p0, p1, p2)))
            else:
                slope.append((0.0, 0.0, -V, 0.0, 0.0))
        j = 0
        for i in range(a + 1, b):
            while T[i] > flat[j + 1][0]:
                j += 1
            h = flat[j + 1][0] - flat[j][0]
            u = (T[i] - flat[j][0]) / h
            c = (2 * u ** 3 - 3 * u * u + 1, (u ** 3 - 2 * u * u + u) * h, 3 * u * u - 2 * u ** 3, (u ** 3 - u * u) * h)
            v = [c[0] * p + c[1] * s + c[2] * q + c[3] * r for p, s, q, r in zip(flat[j][1], slope[j], flat[j + 1][1], slope[j + 1])]
            X[i] = (tuple(v[:3]), v[3], v[4])
        speed = [math.dist(X[min(i + 1, m - 1)][0], X[max(i - 1, 0)][0]) * n / 2 if 0 < i < m - 1 else V for i in range(m)]
        full = V * f['period']
        rate = [max(v / track(t, [(UP - .1, full), (UP + .2, 1.9), (KNEE, 1.9), (BACK + .1, 2.4), (TWIG, 1.8), (OFF, 1.9), (OFF + .3, full)]), .5) for t, v in zip(T, speed)]
        done = [0.0]
        for r in rate:
            done.append(done[-1] + r / n)
        self.done = done[:m]
        self.L = {'v': speed, 'h': [1.0] * m, 'beat': [1.0] * m, 'turned': [0.0] * m, 'done': self.done, 'spin': [0.0] * m, 'amp': [1.0] * m, 'feel': self.done, 'pitch': [q[2] for q in X],
                  'head': [q[1] for q in X], 'x': [q[0][0] for q in X], 'y': [q[0][1] for q in X], 'z': [q[0][2] for q in X], 'nod': [0.0] * m}
        self.path = lambda t: (self.at('x', t), self.at('z', t), self.at('head', t))
        self.spots = {}

    def frame(self, t):
        c = (self.at('x', t), self.at('y', t), self.at('z', t))
        a, b = math.radians(self.path(t)[2]), math.radians(self.at('pitch', t))
        ahead, left = (-math.sin(a), 0, -math.cos(a)), (math.cos(a), 0, -math.sin(a))
        return c, left, add(mul(ahead, math.cos(b)), (0, math.sin(b), 0)), add(mul(ahead, -math.sin(b)), (0, math.cos(b), 0))

    @staticmethod
    def close(t):
        """How far apart her feet are, sideways and lengthwise."""
        return (track(t, [(UP - .1, 1.0), (UP + .2, .22), (KNEE, .34), (KNEE + .22, .62), (BACK, .66), (HEAD, .6), (TWIG, .3), (TWIG + .3, .24), (OFF, .5), (OFF + .2, 1.0)]),
                track(t, [(UP, 1.0), (UP + .3, .8), (OFF, .8), (OFF + .3, 1.0)]))

    def land(self, q, hip, t, near=2.62):
        boxes = [b for b in self.post.boxes(t)[0] if b[0] in WALKED]
        found = [(None, (q[0], 0.0, q[2]), (0, 1, 0))]
        for name, o, e, ln in boxes:
            u = [dot(da.sub(q, o), x) for x in e]
            if any(v < -3 or v > w + 3 for v, w in zip(u, ln)):
                continue
            for i in range(3):
                for end in (0, 1):
                    n = mul(e[i], 1 if end else -1)
                    if n[1] < -.35:
                        continue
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
                continue
            best = (cost, name, p, n)
        return best[1:]

    def pose(self, t):
        a = self.a
        c, left, ahead, up = self.frame(t)
        a.at, a.yaw, a.lift = (c[0], c[2]), self.path(t)[2], c[1] - 3 * s1
        beats, th = self.strides(t), self.at('pitch', t)
        beat = lambda k, late=0.0: math.sin(2 * math.pi * (k * (beats - late) - .5 * DOWN))  # noqa: E731
        turn = lambda s: self.path(t + s)[2]  # noqa: E731
        look, trail = -.62 * (turn(.14) - turn(0)), (turn(0) - turn(-.07), turn(-.07) - turn(-.16))
        fore = max(-32, min(32, self.at('pitch', t + .11) - th))
        aft = max(-34, min(34, self.at('pitch', t - .09) - th))
        over = 15 * og.bump(t, UP, UP + .45) + 18 * og.bump(t, KNEE - .02, BACK - .02) + 12 * og.bump(t, OFF - .2, OFF + .25)
        p = a.pose(up=.09 * beat(2), pitch=th, roll=.7 * beat(1), yaw=1.1 * beat(1, .1), chest=(-1 + .3 * fore, .3 * look, 0), head=(-3 + .55 * fore + .5 * beat(2, .12), .7 * look - .8 * beat(1, .16), 0),
                   waist=(.45 * aft, .75 * trail[0] - 1.6 * beat(1, .15), 0), belly=(.55 * aft - over + 1.2 * beat(2, .2), .8 * trail[1] - 2.4 * beat(1, .27), 0))
        feet, self.down = {}, {}
        for k in da.LEGS:
            q, n, self.down[k] = self.foot(k, t)
            feet[k] = (q, n)
        r = da.app(a._turn('body', p), (0, 1, 0))
        a.legs(p, feet, unit(mix((0, 1, 0), r, smooth(abs(th) / 20))), {n: smooth(1.15 * (1 - self.close(t)[0])) for n in da.LEGS})
        self.missed = dict(a.missed)
        self.feelers(t, p, c, left, ahead, up)
        return p

    def feelers(self, t, p, c, left, ahead, up):
        for i, s in enumerate('lr'):
            side = 1 if s == 'l' else -1

            def tap(n):
                if (s, n) not in self.spots:
                    when = self.when(n + TAP / 2 - .30 - .5 * i)
                    c, left, ahead, up = self.frame(when)
                    q = add(c, mul(left, side * 1.9 * s1 * (1 if up[1] > .97 else .5)), mul(ahead, 7.3 * s1), mul(up, -1.1))
                    if q[1] < .2 and up[1] > .97:
                        self.spots[s, n] = None, (q[0], .09, q[2])
                    else:
                        name, x, nn = self.land(q, add(c, mul(ahead, 1.2)), when, 3.2)
                        x = add(x, mul(nn, .1))
                        if math.dist(x, q) > 1.6:
                            name, x = None, q
                        self.spots[s, n] = name, self.post.hold(name, x, when) if name else x
                name, x = self.spots[s, n]
                return self.post.back(name, x, t) if name else x
            phase = self.strides(t) + .30 + .5 * i
            n = math.floor(phase)
            v = max(0.0, (phase - n - TAP) / (1 - TAP))
            rise = math.sin(math.pi * v)
            q = add(mix(tap(n), tap(n + 1), smooth(v)), mul(up, .6 * rise), mul(left, side * .3 * rise), mul(ahead, .2 * rise))
            self._reach(p, s, self.a.model_point(q), 0.0)


# --- those who walk ------------------------------------------------------------------------------------------------------
def reach(m, p, s, q, k):
    """Feeler s of a walker goes to a stage point, by k; how far its tip is from it."""
    a = m.a
    r = math.radians(a.yaw)
    x, y, z = q[0] - a.at[0], q[1] - a.lift, q[2] - a.at[1]
    own = [v / a.size for v in (x * math.cos(r) - z * math.sin(r), y, x * math.sin(r) + z * math.cos(r))]
    free = {b: p[b] for b in p if b.startswith('antenna')}
    m._reach(p, s, own, 0)
    gap = math.dist(a.world(*m.tip[s], p), q)
    for b in free:
        p[b] = (mix(free[b][0], p[b][0], k), *p[b][1:])
    return gap


class Passer:
    """She goes by its face: one feeler over its brow, and that is all."""

    def __init__(self, scene):
        self.c = scene
        self.m = cc.Raider('medium', 'passer', [(None, 6.0, [(-7.6, 10), (-6.9, 2), (-5.2, -6), (-5.2, -16), (-6.0, -84)], 0)])
        self.a = self.m.a
        self.a.more = {}

    def pose(self, t):
        self.m.tapping, self.m.lead = {}, 0.0
        k = ease(t, BRUSH - .16, BRUSH) * (1 - ease(t, BRUSH + .16, BRUSH + .28))
        self.a.more = {'head': (3 * k, 13 * k, 0)}
        p = ws.Mover.pose(self.m, t)
        if k:
            u = (t - BRUSH) / .16
            q = self.c.a.world('head', (-3.1 + .4 * u, 7.2 - 1.8 * u, -13.6 + 1.0 * u), self.c.now)
            self.gap = reach(self.m, p, 'l', q, k)
        return p


class Crook:
    """The one who notices, and pays for it. Afterwards one of her feelers is bent (lo.crook): so one knows her again."""
    TO = (-16.0, 16.0)

    def __init__(self, scene):
        self.c = scene
        self.one = cc.Raider('medium', 'crook', [(None, STOP, [(-11.5, 40), (-11.5, 20), (-11.6, 6.6)], 0), (GO, TOUCH - .06, [(-10.0, 5.2), (-7.5, 3.3)], -80)])
        self.from_ = self.one.path(KICK)
        self.two = cc.Raider('medium', 'crook', [(7.36, 8.6, [(-13.0, 11), (-9, 0), (-7, -14), (-6, -24)], -8)], start=(*self.TO, -70))
        self.a = self.one.a
        self.two.a = self.a
        self.a.more = {}

    def pose(self, t):
        a = self.a
        a.lift, a.more, a.feet_more, a.hold = 0.0, {}, {}, 0.0
        for m in (self.one, self.two):
            m.tapping, m.lead = {}, 0.0
        if t < KICK + .012:
            still = ease(t, STOP - .12, STOP) * (1 - ease(t, GO, GO + .15))
            turn = ease(t, LOOK - .13, LOOK + .06)
            back = 1 - ease(t, GO, GO + .3)
            near = ease(t, TOUCH - .3, TOUCH - .05)
            a.more = dict(head=(4 * still, -30 * turn * back, 7 * turn * back), chest=(4 * still, -7 * turn * back, 0), belly=(6 * still, 0, 0), jaws=10 * ease(t, GO, TOUCH), up=-.3 * near, slide=(0, .5 * near))
            p = ws.Mover.pose(self.one, t)
            w = 2 * math.pi
            q = 3 * math.sin(w * 1.3 * t) * still
            cc.angles(p, ((30 + q, 18, 24, 4), (34 - q, 16, 26, 4)), ease(t, STOP - .05, STOP + .12) * (1 - ease(t, GO + .1, GO + .3)))
            k = ease(t, TOUCH - .22, TOUCH)
            if k:                                   # her right one, out to the drawn-up shin (the one that is bent for good afterwards)
                tap = .5 * math.sin(math.pi * min(1, max(0, (t - TOUCH + .22) / .22)))
                q = self.c.a.world(LEG + 'tibia', (-24.3, 5.95, -2.2), self.c.now)
                self.gap = reach(self.one, p, 'r', (q[0] - .15, q[1] + tap, q[2]), k)
            return p
        if t < DOWN_AGAIN:
            u = (t - KICK - .012) / (DOWN_AGAIN - KICK - .012)
            go = track(u, [(0, 0.0), (.10, .20), (.72, .93), (1, 1.0)])
            x, z, yaw = self.from_
            a.at, a.yaw = mix((x, z), self.TO, go), yaw + 14 * go
            fly = min(1.0, u / .80)
            h = 11.5 * 4 * fly * (1 - fly)
            tuck = smooth(u / .12) * (1 - smooth((u - .60) / .18))
            flop = math.sin(math.pi * min(1, max(0, (u - .80) / .2)))
            feet = {k: (-(1.6 if k[0] == 'l' else -1.6) * tuck, 1.7 * tuck, (-1.2 if k[1] == '1' else 1.2 if k[1] == '3' else 0) * tuck) for k in da.LEGS}
            p = a.pose(up=-1.1 * flop, chest=(-6 * tuck - 3 * flop, 0, 0), head=(12 * tuck - 14 * flop, 0, 0), waist=(-10 * tuck, 0, 0), belly=(26 * tuck - 8 * flop, 0, 0), jaws=26 - 12 * u, feet=feet)
            # once over backwards, as one piece: the turn is on the body itself, so the legs go round with her
            spin = 360 * track(u, [(0, 0.0), (.08, .06), (.70, .93), (.80, 1.0), (1, 1.0)])
            r = p['body']
            p['body'] = ((-spin, r[0][1], r[0][2]), r[1], r[2])
            a.lift = h
            cc.angles(p, ((-6, 40, -14, 18), (0, 44, -20, 22)), 1.0)
            return lo.crook(p, smooth((u - .7) / .2))
        # down, and still for a moment; a shake; then up with the jaws open: where is it?
        D = DOWN_AGAIN
        shake = math.sin(2 * math.pi * 8.5 * (t - D - .2)) * ease(t, D + .2, D + .26) * (1 - ease(t, D + .44, D + .58))
        cross = ease(t, D + .52, D + .66) * (1 - ease(t, 7.36, 7.6))
        low = 1 - ease(t, D + .05, D + .24)
        a.more = dict(up=-.9 * low + .9 * cross, pitch=11 * cross, chest=(-3 * low + 8 * cross, 0, 0), head=(-9 * low + 4 * cross, 19 * shake, 9 * shake), jaws=14 * low + 38 * cross, belly=(5 * low + 7 * cross, -7 * shake, 0), waist=(-6 * cross, 0, 0))
        p = ws.Mover.pose(self.two, t)
        cc.angles(p, ((34, 26, 22, 14), (34, 26, 22, 14)), max(low, cross, abs(shake) > 0 and 1 - ease(t, 7.4, 7.6)))
        return lo.crook(p)


class Scene:
    def __init__(self):
        cc.SECONDS = SECONDS                        # (as long as its Raiders' lines are worked out)
        self.c = Still()
        self.passer = Passer(self.c)
        self.crook = Crook(self.c)
        self.over = Over(self.c)
        self.over.a.label = 'small'
        self.actors = [self.c.a, self.passer.a, self.over.a, self.crook.a]

    def __call__(self, t):
        p = self.over.pose(t)                       # (asks for the locust at other times too)
        now = self.c.now = self.c.pose(t)
        self.c.kept.pop(round(t, 5), None)
        now = self.c.now = self.c.pose(t)           # again, so that its place is that of this moment
        return {'locust': now, 'small': p, 'passer': self.passer.pose(t), 'crook': self.crook.pose(t)}


def scene():
    s = scene.cast = Scene()
    return s.actors, s, SECONDS


def eye(t):
    """From the camera's side, before it; and from behind, high."""
    k = smooth((t - 4.2) / .6)
    m = (-3 - 6 * k, 3, -1 + 3 * k)
    r = 1 + .35 * k
    return [{'from': [m[0] - 40 * r, m[1] + 15 * r, m[2] - 24 * r], 'to': list(m), 'fov': 28}, {'from': [m[0] - 20 * r, m[1] + 42 * r, m[2] + 26 * r], 'to': list(m), 'fov': 28}]
