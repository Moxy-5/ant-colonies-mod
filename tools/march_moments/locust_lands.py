"""The locust comes down in the middle of the raid. For a breath everybody only turns the head; then they are on it: the two hind legs first, before it can fold them, for
only folded legs can leap. It opens its wings and beats: a small one who has bitten into the tip of one goes up and down with it. The soldier ends it.

All places are the stage's own; the locust looks along the march (-z). Its body has a score of its own; its feet are in the air with it, on the ground, or where
somebody has them. Who holds is a Biter (cricket_caught.py): her jaws are exactly on it, her feet stand, and she is seen to be dragged."""
import math

import _locust as lo
import cricket_caught as cc
import driver_ants as da
import driver_ants_guard as gd
import driver_ants_walks as ws
from driver_ants_walk import smooth

REASON = 'the locust leaps away from one ant and comes down among all the others; what moves is seized'
TRUE = ('Borrowed from the American army ant Eciton burchelli: what leapt from the raid and came down in it again was killed within seconds (Rettenmeyer 1961); not seen on driver ants. '
        'Written of driver ants: what flees them "often run or jump the wrong way" into the swarm (Tercel and others 2026, a review); they hold prey by the legs and stretch it; the soldiers have the long shearing jaws. '
        'True of locusts: the leap needs the hind shins folded tight against the thighs first (Heitler 1977, Bennet-Clark 1975), so stretched legs cannot leap. '
        'Invented: that the ants take the hind legs first on purpose, how few of them it takes, the small one who rides on the wing, that one bite ends it, every timing.')
PLACE = 'stream'
IN = {'crook': .31, 'medium_b': .31, 'small_a': .28, 'small_c': .28, 'rider': .28, 'soldier': .25}
OUT = {}
SECONDS = 6.6
LAND, ALL = .78, .92                                # it is down; every head is round
COCK = (1.14, 1.52)                                 # it begins to fold its legs for the next leap
BITE_L, BITE_R = 1.50, 1.62                         # medium_b has the left hind foot; the one it kicked has the right one
SPRING, YANK = 1.72, 1.82                           # it leaps, and gets no further than its legs are long
BURST = 1.98                                        # wings
BITE_W, BITE_A, BITE_C = 2.05, 2.34, 2.62           # one has a wing's tip, one a fore foot, one a middle foot
BEAT, BEATS = .30, 6                                # one beat of the wings, and how many
CALMED = BURST + BEAT * BEATS
TUGS = (2.50, 2.98, 3.46)
BITE_S = 4.10
QUIET = 5.6
marks = {'down': LAND, 'all turn': ALL, 'left leg held': BITE_L, 'right leg held': BITE_R, 'held back': YANK, 'wings': BURST, 'rides': BITE_W, 'soldier': BITE_S, 'still': QUIET}

S, track, ease, mix, pulse, towards, angles, ZERO = lo.S, gd.track, gd.ease, gd.mix, cc.pulse, cc.towards, cc.angles, (0, 0, 0)
W = 2 * math.pi


class Prey:
    S = S

    def __init__(self):
        self.a = lo.whole()
        self.a.still()
        self.last = {k: tuple(v) for k, v in self.a.end.items()}
        self.rest = {k: (v[0] * S, 0.0, v[2] * S) for k, v in self.a.tiptoe.items()}
        self.kept = {}
        L, R = self.last, self.rest
        up = lambda q, h: (q[0], q[1] + h, q[2])  # noqa: E731

        def draw(first, e, h=.5):
            """Pulled out to where it lies at last, in three tugs that each give a little back."""
            p = [up(mix(first, e, k), h) for k in (.5, .38, .85, .74, 1.0)]
            return [(TUGS[0], p[0]), (TUGS[0] + .16, p[1]), (TUGS[1], p[2]), (TUGS[1] + .14, p[3]), (TUGS[2], p[4]), (5.0, up(e, .3)), (QUIET, e)]
        l0, r0 = self.drawn('l3', BITE_L), self.drawn('r3', BITE_R)
        l1, r1 = (4.7, .7, 8.4), (-4.5, .7, 8.7)
        self.grip = {'l3': (BITE_L, [(BITE_L, l0), (BITE_L + .16, up(mix(l0, l1, .55), .6)), (SPRING, up(mix(l0, l1, .8), .4)), (YANK, l1), (2.2, up(l1, .1))] + draw(l1, L['l3'], .7)),
                     'r3': (BITE_R, [(BITE_R, r0), (SPRING, up(mix(r0, r1, .6), .8)), (YANK, r1), (2.2, up(r1, .1))] + draw(r1, L['r3'], .7))}
        for k, b in (('r1', BITE_A), ('l2', BITE_C)):
            q = self.loose(k, b)
            self.grip[k] = (b, [(b, up(q, .15))] + [v for v in draw(q, L[k], .35) if v[0] > b + .1])

    def body(self, t):
        """Its middle on the stage (x, z), its turn to its left; and how hard it fights."""
        T = lambda *k: track(t, k)  # noqa: E731
        if t < LAND:
            u = LAND - t
            return .5 * u, 2.4 + 78 * u, 0.0, 0.0
        beat = self.beat(t)[1]
        x = T((LAND, 0), (1.0, .2), (SPRING, .2), (YANK, -.3), (2.3, .7), (2.7, -.6), (3.1, .6), (3.5, -.3), (4.0, 0))
        z = T((LAND, 2.4), (1.0, .3), (COCK[0], .3), (SPRING - .03, .9), (YANK, -3.0), (1.95, -1.4), (2.15, -2.4), (2.5, -.9), (2.75, -1.9), (3.0, -.5), (3.25, -1.2), (3.5, -.2), (4.0, 0))
        turn = T((LAND, 0), (1.0, 5), (SPRING, 4), (YANK, -3), (2.3, 7), (2.7, -7), (3.1, 6), (3.5, -4), (4.0, 1), (QUIET, 0))
        return x, z + .3 * beat, turn, beat

    def beat(self, t):
        """The wings: (how far they are open, how much they beat now, their angle up)."""
        air = 1 - ease(t, LAND - .1, LAND + .05)
        if t < 1.5:                                 # it glides in on open wings, two last beats, and they fold half as it hits
            up = 26 + 26 * math.sin(W * 7 * t + .5) * air
            return 1 - .82 * ease(t, LAND + .02, LAND + .30), 0.0, up * air + 6 * (1 - air), 10 * air
        k = ease(t, BURST - .10, BURST)
        n = (t - BURST) / BEAT
        fade = 1 - .55 * smooth((n - 2) / (BEATS - 2))
        go = k * (1 - ease(t, CALMED - .1, CALMED + .12))
        # up faster than down; at BITE_W they are down for the first time
        ph = n - .09 * math.sin(W * n)
        s = -math.cos(W * (ph - .10))
        up = 24 + 33 * fade * s
        shiver = 16 * math.sin(W * 12 * t) * pulse(t, BITE_S + .02, .05, .5)
        rest = track(t, [(CALMED, 14), (BITE_S, 9), (BITE_S + .1, 26), (4.45, 18), (4.88, 0)])
        return .18 + .82 * k, go * fade, (6 * (1 - k) + k * (up * go + rest * (1 - go))) + shiver, 9 * go * math.sin(W * (ph - .10))

    def loose(self, k, t, off=ZERO):
        x, z, turn, _ = self.body(t)
        r = math.radians(turn)
        a, b, c = (p + q for p, q in zip(self.rest[k], off))
        return x + a * math.cos(r) + c * math.sin(r), b, z + c * math.cos(r) - a * math.sin(r)

    def drawn(self, k, t):
        """A hind foot that is being folded up for the leap."""
        w = 1 if k[0] == 'l' else -1
        k0 = ease(t, *COCK)
        q = mix(self.loose(k, LAND + .2), self.loose(k, t, (w * -.35, 0, -2.6)), k0)
        return q[0], q[1] + .35 * math.sin(math.pi * k0), q[2]

    def foot(self, k, t):
        g = self.grip.get(k) if hasattr(self, 'grip') else None
        if g and t >= g[0]:
            q = track(t, g[1])
            if k in ('r1', 'l2'):                   # they give way a little as it is thrown about
                q = (q[0] + .35 * (self.body(t)[0]), q[1], q[2] + .3 * (self.body(t)[1] + .8) * (1 - ease(t, 3.2, 3.6)))
            return q
        if t < LAND:
            sd = 1 if k[0] == 'l' else -1
            y = self.high(t)
            off = {'1': (sd * .8, y + 1.0, -1.6), '2': (sd * 1.2, y + .8, .3), '3': (sd * .6, y + 1.2, 7.5)}[k[1]]
            j = ease(t, LAND - .22, LAND - .02)     # they are put forward for the ground
            to = (sd * 1.4, y - .1 if k[1] != '3' else y + .3, {'1': -1.2, '2': -.6, '3': .8}[k[1]])
            return self.loose(k, t, mix(off, to, j))
        if k[1] == '3':
            splay = self.loose(k, LAND, (1.4 if k[0] == 'l' else -1.4, 0, .8))
            return mix(splay, self.drawn(k, t), ease(t, LAND + .02, LAND + .22)) if t < COCK[0] else self.drawn(k, t)
        sd = 1 if k[0] == 'l' else -1
        splay = self.loose(k, LAND, (sd * 1.4, 0, {'1': -1.2, '2': -.6}[k[1]]))
        q = mix(splay, self.loose(k, 1.0), ease(t, LAND + .02, LAND + .22))
        if t > YANK - .1:                           # nobody has it yet: it scrabbles
            j = ease(t, YANK - .1, YANK)
            q = mix(q, self.loose(k, t), j * (1 - ease(t, 3.4, 3.8)))
            for i, s in enumerate((1.86, 2.1, 2.36, 2.62, 2.88, 3.14, 3.5, 4.2)):
                b = pulse(t, s + (.12 if k in ('r2', 'l1') else 0), .08, .13) * (1 - .1 * i)
                q = (q[0] + sd * .5 * b, q[1] + .9 * b, q[2] - .7 * b * (1 if i % 2 else -1))
            q = mix(q, self.last[k], ease(t, 3.3, 4.6))
        return q

    @staticmethod
    def high(t):
        u = max(0.0, LAND - t)
        return 30 * (1 - (1 - min(1, u / LAND)) ** 2) * .98 if u else 0.0

    def pose(self, t):
        t = round(t, 5)
        x, z, turn, beat = self.body(t)
        self.a.at, self.a.yaw, self.a.lift = (x, z), turn, 0.0
        if t in self.kept:
            return self.kept[t]
        T = lambda *k: track(t, k)  # noqa: E731
        st = lo.STILL
        open_, go, up_w, twist = self.beat(t)
        n = (t - BURST) / BEAT
        lift = go * (.5 - .5 * math.cos(W * (n - .42)))       # the body goes up as the wings go down
        jolt = 0 if t < BITE_S else math.exp(-(t - BITE_S) / .12) * math.cos(W * 6 * (t - BITE_S))
        up = T((LAND - .02, 0), (LAND + .05, -3.4), (.98, -.5), (COCK[0], -.6), (SPRING - .04, -2.4), (YANK - .02, 3.6), (1.90, -2.9), (BURST, -1.6), (2.4, -.4), (TUGS[1], -.9), (TUGS[2], -1.8), (BITE_S - .04, -1.7), (BITE_S + .07, -3.3), (4.5, -3.2), (QUIET, st['up']))
        up += 3.4 * lift + (self.high(t) / S if t < LAND else 0) + .3 * jolt
        pitch = T((0, 4), (.45, 6), (LAND - .06, 15), (LAND + .06, -5), (.98, 1), (COCK[0], 1), (SPRING - .04, 7), (YANK - .02, 15), (1.90, -5), (BURST, 2), (2.3, 6), (TUGS[2], 2), (BITE_S - .04, 3), (BITE_S + .07, -4), (4.6, -1), (QUIET, 0)) + 5 * lift
        roll = T((0, 3), (.5, -4), (LAND, 2), (LAND + .1, -4), (1.0, 0), (YANK, 5), (1.95, -4), (2.35, 9), (2.7, -9), (3.1, 7), (3.5, -4), (BITE_S, 0), (BITE_S + .1, 5), (QUIET, st['roll']))
        head = T((LAND - .1, (3, 0, 0)), (LAND + .06, (-9, 0, 0)), (1.0, (3, 0, 0)), (COCK[1], (3, 0, 0)), (SPRING, (-4, 0, 0)), (YANK, (9, 0, 0)), (1.95, (-6, 3, 0)), (2.4, (7, -7, 3)), (2.8, (3, 8, -3)), (3.2, (7, -6, 2)), (3.6, (3, 3, 0)), (BITE_S - .03, (6, 0, 0)), (BITE_S + .07, (12, 0, 0)), (4.6, (3, 3, -2)), (QUIET, st['head']))
        back = 1 - ease(t, LAND, LAND + .25)
        whip = ease(t, YANK, YANK + .1) * (1 - ease(t, 3.6, 4.2))
        fl, fr = (tuple(mix(mix((8, 6, 4), (28, 34, 0), back), st['feelers'][i], ease(t, 4.2, QUIET - .1))) for i in (0, 1))
        fl, fr = (tuple(a + whip * b for a, b in zip(f, (13 * math.sin(W * 2.7 * t + q), 9 + 7 * math.sin(W * 2.1 * t + q), -8 * math.sin(W * 2.7 * t + q - .8)))) for f, q in ((fl, 0), (fr, 2.3)))
        fl, fr = (tuple(a + b * pulse(t, BITE_S, .06, .6) for a, b in zip(f, (22, 0, -14))) for f in (fl, fr))
        sink = ease(t, 4.6, 5.4)
        w = []
        for i in (0, 1):
            e = st['wings'][i]
            v = (open_, up_w - (2 if i else 0), 5, twist, 14 * go * math.cos(W * (n - .10)))
            w.append(tuple(a + (b - a) * sink for a, b in zip(v, e)))
        p = self.a.pose(up=up, pitch=pitch, roll=roll, head=tuple(head), belly=tuple(a + b for a, b in zip(T((LAND, (3, 0, 0)), (LAND + .07, (-7, 0, 0)), (1.0, (0, 0, 0)), (SPRING, (4, 0, 0)), (YANK, (-6, 0, 0)), (2.0, (0, 0, 0)), (4.0, (3, 0, 0)), (BITE_S + .08, (9, 0, 0)), (4.6, (4, 0, 0)), (QUIET, st['belly'])), (7 * lift, 5 * math.sin(W * 1.6 * t) * whip, 0))),
                        wings=tuple(w), jaws=T((0, 0), (YANK, 5), (2.2, 14), (3.8, 6), (BITE_S + .05, 20), (QUIET, st['jaws'])), feelers=(fl, fr), tips={k: self.foot(k, t) for k in lo.LEGS}, poles=self.poles(t))
        self.missed = dict(self.a.missed)
        self.kept[t] = p
        return p

    @staticmethod
    def poles(t):
        """The knees of the hind legs: up while it stands, a little out once they are drawn straight, as the dead one has them."""
        k = 1 - ease(t, 4.4, QUIET)
        return {'l3': (.5 * k, 1.0, -.25 * k), 'r3': (-.5 * k, 1.0, -.25 * k)} if k > .02 else None


class Holder(cc.Hunter):
    """One who takes a foot and pulls: she walks in the raid, stands and looks when it comes down, runs in, bites, leans back, and steps after each tug."""

    def __init__(self, scene, kind, label, leg, bite, side, walk, look, points, moves, lean=.6, setoff=None):
        """side: the way she pulls (stage x, z); walk: her last points in the raid; look: her heading as she stands; moves: [(from, to, strides, the second whose foot she then stands for)]."""
        self.c, self.leg, self.bite, self.kind = scene, leg, bite, kind
        self.size = da.SIZE[kind]
        n = math.hypot(*side)
        self.u = (side[0] / n, side[1] / n)
        self.yaw = towards((-self.u[0], -self.u[1]))
        self.lean, self.look = lean * self.size, look
        where = lambda t, l: tuple(p + (cc.REACH[kind] - l) * q for p, q in zip((lambda f: (f[0], f[2]))(self.c.foot(leg, t)), self.u))  # noqa: E731
        steps = [(t0, t1, where(ref, back[0] * self.size if back else self.lean), count) for t0, t1, count, ref, *back in moves]
        self.setoff = setoff or ALL + .16
        self.m = cc.Raider(kind, label, [(None, LAND + .06, walk, 0), (self.setoff, bite - .03, list(points) + [where(bite + .001, -.2 * self.size)], self.yaw)], steps)
        self.a = self.m.a

    def turned(self, t):
        """All at once: her head goes round to it, her jaws open."""
        k = ease(t, ALL - .09, ALL) * (1 - ease(t, self.setoff + .02, self.setoff + .24))
        return k, dict(head=(7 * k, max(-34, min(34, self.look)) * k, 0), chest=(4 * k, .25 * self.look * k, 0), jaws=26 * k, belly=(5 * k, 0, 0))

    def acts(self, t):
        h, b = cc.HOLDS[self.kind], self.bite
        held = ease(t, b - .10, b)
        pull = sum(pulse(t, s - .14, .14, .2) for s in TUGS) if t > b + .1 else 0.0
        strain = held * (1 - ease(t, 4.7, QUIET))
        shake = strain * math.sin(W * 5.3 * t + len(self.a.label)) * ease(t, b + .1, b + .5)
        k, more = self.turned(t)
        if t > b - .45:
            more['jaws'] = track(t, [(b - .45, more['jaws']), (b - .2, 32), (b - .05, 34), (b, h['jaws'])])
        for n, v in dict(head=(h['head'] * ease(t, b - .22, b) - 2 * pull, 2.2 * shake, 1.5 * shake), chest=(2 * strain + 3 * pull, 0, 0), pitch=held * (-3 + 2 * pull), waist=(-5 * strain - 6 * pull, 0, 0),
                         belly=(9 * strain + 11 * pull + 1.6 * math.sin(7 * t) * strain, 3 * shake, 0), roll=1.2 * shake).items():
            more[n] = tuple(x + y for x, y in zip(more.get(n, ZERO), v)) if isinstance(v, tuple) else more.get(n, 0) + v
        fee = (30, 26, 14, 20) if self.kind == 'small' else (24, 30, 6, 24)
        q = 4 * math.sin(8.7 * t + b)
        return more, ((fee[0] + q, *fee[1:]), (fee[0] - q, *fee[1:])), max(k, ease(t, b - .06, b + .1))


class Crook(Holder):
    """The one it kicked. It is the same leg."""

    def after(self, t, p):
        lo.crook(p)


class Rider:
    """She bites into the tip of a wing as it comes down, and goes where the wing goes."""
    nose = 0
    DROP = 5.30                                     # her feet are on the ground again
    BONE = 'forewing_r_tip'                         # the one before the camera

    def __init__(self, scene):
        self.c = scene
        self.tip = (-24.8, 10.0, -2.6)
        q = self.at(BITE_W)
        self.m = cc.Raider('small', 'rider', [(None, LAND + .06, [(-20.5, 20), (-20.5, -1.0)], 0), (ALL + .2, BITE_W - .03, [(-20.6, -3.0), (q[0] - 2.6, q[2] - .3)], -82)])
        self.a = self.m.a

    def at(self, t):
        c = self.c
        p = c.pose(t)
        return c.a.world(self.BONE, self.tip, p)

    def pose(self, t, cp):
        a = self.a
        a.hold, a.feet_more, a.more, a.lift = 0.0, {}, {}, 0.0
        self.m.tapping, self.m.lead = {}, 0.0
        if t < BITE_W:
            k = ease(t, ALL - .09, ALL) * (1 - ease(t, ALL + .22, ALL + .44))
            j = ease(t, 1.72, 1.9)
            a.more = dict(head=(7 * k + 13 * j, -34 * k, 0), chest=(4 * k + 6 * j, -8 * k, 0), jaws=track(t, [(ALL - .09, 0), (ALL, 26), (1.7, 26), (1.9, 36), (BITE_W - .05, 36), (BITE_W, -4)]))
            a.goal, a.hold = self.at(BITE_W), ease(t, BITE_W - .06, BITE_W)       # (it comes down to her: she does not go up for it)
            p = ws.Mover.pose(self.m, t)
            angles(p, ((34, 30, 20, 16), (34, 30, 20, 16)), max(k, j))
            return p
        hang = 1 - ease(t, self.DROP - .72, self.DROP - .22)      # (she straightens as the wing lets her down)
        q, q0, q1 = self.at(t), self.at(t - .07), self.at(t - .14)
        v, v0 = (q[1] - q0[1]) / .07, (q0[1] - q1[1]) / .07              # the wing's own way: she comes after it
        k = ease(t, BITE_W, BITE_W + .12) * hang
        nose = 38 + .75 * max(-55, min(55, .6 * v0 + .4 * v))
        swing = 16 * math.sin(W * 1.7 * (t - BITE_W)) * hang
        x, z, yaw = self.m.path(BITE_W)
        kick = math.sin(W * 4.2 * t)
        tuck = {n: ((-1.0 if n[0] == 'l' else 1.0) * k * .8, (.8 + .7 * math.sin(W * 4.2 * t + i * 2.1)) * k, (.7 * math.sin(W * 4.2 * t + i * 2.1 + 1) - .5) * k) for i, n in enumerate(da.LEGS)}
        a.at, a.yaw = (0.0, 0.0), yaw + swing
        settle = pulse(t, self.DROP, .06, .2)
        a.goal = None
        up = self.nose * (1 - hang)
        p = a.pose(up=-.35 * (1 - k) - .8 * settle, pitch=.5 * up, chest=(5 * k, 0, 0), head=(-16 * k - 9 * (1 - k) + .5 * up, 3 * kick * k, 0), waist=(-10 * k, 0, 0), belly=(16 * k + .25 * max(-50, min(50, v0)) * k, 8 * kick * k, 0), jaws=-5, feet=tuck)
        r = p['body']
        p['body'] = ((r[0][0] - nose * k, r[0][1], r[0][2] + .5 * swing * k), r[1], r[2])
        angles(p, ((36, 34 + 6 * kick, 24, 26), (30, 40 - 6 * kick, 14, 30)), 1.0)
        a.lift = 0.0
        j = a.jaw(p)
        a.at = (q[0] - j[0], q[2] - j[2])
        a.lift = (q[1] - j[1]) * ease(t, BITE_W - .001, BITE_W + .05) * (t < self.DROP)
        if t > self.DROP - .25:                     # let down with the wing: where her feet come to the ground they stay
            e = self.stand()
            m = ease(t, self.DROP - .25, self.DROP)
            a.at = mix(a.at, e, m)
            a.lift *= 1 - m
        return p

    def stand(self):
        if not hasattr(self, 'end'):
            self.end = (0, 0)
            q, j = self.at(QUIET), [0, 0, 0]
            high = []
            for self.nose in (0, 10):               # how far she must look up, so that her jaws are on the wing as she stands there
                high.append(self.a.jaw(self.pose(QUIET, None))[1])
            self.nose = max(-15, min(30, 10 * (q[1] - high[0]) / (high[1] - high[0])))
            j = self.a.jaw(self.pose(QUIET, None))
            self.end = (q[0] - j[0], q[2] - j[2])
        return self.end


class Soldier:
    """She comes over from the front, plants herself, opens her jaws wide, waits a breath, and closes them behind its head."""
    U = (.50, -.86)                                 # she stands on this side of its neck (stage x, z)

    def __init__(self, scene):
        self.c = scene
        u, n = self.U, (0.0, -5.4)
        where = lambda far: (n[0] + far * u[0], n[1] + far * u[1])  # noqa: E731
        self.m = cc.Raider('soldier', 'soldier', [(None, LAND + .1, [(17, -14), (17, -30)], 0), (1.2, 3.5, [(19, -36), (13.5, -34), where(14.4)], towards((-u[0], -u[1])))], [(BITE_S - .26, BITE_S + .03, where(9.6), 1.0)])
        self.a = self.m.a
        self.a.bite, self.a.nods = .30, False

    def pose(self, t, cp):
        a = self.a
        T = lambda *k: track(t, k)  # noqa: E731
        B = BITE_S
        k = ease(t, ALL - .05, ALL + .12) * (1 - ease(t, 1.3, 1.6))
        rear, down = T((3.2, 0), (3.72, 1), (B - .11, 1.0), (B, 0)), ease(t, B - .11, B + .01)
        settle = pulse(t, B, .07, .3)
        breath = math.sin(W * t / 1.7) * ease(t, 4.7, 5.3)
        a.more = dict(jaws=T((ALL - .05, 0), (ALL + .15, 18), (3.2, 14), (3.7, 36), (B - .10, 42), (B + .02, 6), (B + .12, 3), (4.8, 3)), pitch=11 * rear + 6 * down + 1.5 * settle, up=1.1 * rear + 1.2 * down - .3 * settle,
                      chest=(8 * rear - 5 * down + 3 * k, 8 * k, 0), head=(6 * rear - 27 * down + 2 * settle + 4 * k, 26 * k + 2.5 * T((4.2, 0), (4.4, 1), (4.6, -.6), (4.9, 0)), 0), waist=(-8 * rear + 3 * down, 0, 0), belly=(6 * rear + 6 * down + 2 * breath, 0, 0), slide=(0, -1.3 * rear))
        a.feet_more = {}
        a.hold = ease(t, B - .10, B)
        a.goal = self.c.a.world('body', (0, 9.0, -10.2), cp)
        self.m.tapping, self.m.lead = {}, 0.0
        p = ws.Mover.pose(self.m, t)
        q = 3 * math.sin(W * .9 * t)
        angles(p, ((34 + q, 34, 24, 26), (34 - q, 34, 24, 26)), max(k, ease(t, 3.3, 3.7)))
        return p


class Scene:
    def __init__(self):
        cc.SECONDS = SECONDS
        c = self.c = Prey()
        P = TUGS
        back = lambda first: [(YANK - .02, YANK + .22, 1.0, 2.1), (P[0] - .06, P[0] + .10, .5, P[0] + .02), (P[1] - .06, P[1] + .10, .5, P[1]), (P[2] - .06, P[2] + .10, .5, P[2])]  # noqa: E731
        self.who = [Crook(c, 'medium', 'crook', 'r3', BITE_R, (-.42, .90), [(-9.6, 44), (-9.6, 23.0)], -24, [(-8.8, 20.0)], back(0)),
                    Holder(c, 'medium', 'medium_b', 'l3', BITE_L, (.55, .84), [(10.4, 40), (10.4, 19.6)], 26, [(9.6, 17.4)], back(0)),
                    Holder(c, 'small', 'small_a', 'r1', BITE_A, (-.80, -.60), [(-7.5, 0), (-7.5, -18)], 34, [(-9.5, -20.5), (-12.0, -17), (-9.4, -12.5)], [(P[1] - .06, P[1] + .1, .5, P[1]), (P[2] - .06, P[2] + .1, .5, P[2])], setoff=ALL + .10),
                    Holder(c, 'small', 'small_c', 'l2', BITE_C, (.98, -.18), [(10.4, 8), (10.4, -10.5)], -34, [(12.0, -13.2), (15.0, -12.0), (14.0, -7.0)], [(P[1] - .06, P[1] + .1, .5, P[1]), (P[2] - .06, P[2] + .1, .5, P[2])], setoff=ALL + .2),
                    Rider(c), Soldier(c)]
        self.actors = [c.a] + [w.a for w in self.who]

    def __call__(self, t):
        self.who[4].at(BITE_W)
        self.who[4].stand()
        cp = self.c.now = self.c.pose(t)
        out = {}
        for w in self.who:
            out[w.a.label] = w.pose(t, cp)
            self.c.pose(t)                          # its place is that of this moment again
        out['locust'] = cp
        return out


def scene():
    s = scene.cast = Scene()
    return s.actors, s, SECONDS


def eye(t):
    k = smooth((t - .7) / .6)
    a = (0, 2 + 4 * (1 - k), 1 + 14 * (1 - k))
    f = 1.25 - .15 * k
    return [{'from': [a[0] - 44 * f, a[1] + 26 * f, a[2] - 10 * f], 'to': list(a), 'fov': 32}, {'from': [a[0] - 8 * f, a[1] + 50 * f, a[2] + 26 * f], 'to': list(a), 'fov': 32}]
