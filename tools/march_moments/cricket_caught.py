"""The field cricket is caught: the raid's first small one touches its feeler, it goes stiff, and when it springs there is already a jaw on its hind leg.

Everything is thought in the cricket's own place (LOC: to its left, ahead; it looks at who is coming, so ahead is where the raid comes from) and turned to the stage
at the end. The cricket's body has a score of its own; each of its feet is on the ground, in the air with it, or where a jaw has it (GRIP). An ant who
holds a foot is moved bodily so that her jaws are always exactly on it: her own feet stand, so she is seen to lean and to be dragged, and steps after."""
import math

import _cricket as ck
import driver_ants as da
import driver_ants_baby as db
import driver_ants_guard as gd
import driver_ants_walks as ws
import wrong_way as ww
from driver_ants_walk import Walk

REASON = 'the front of a raid runs into a field cricket at dusk: a feeler touches a feeler, and what does not smell of home is held'
TRUE = ('Seen on driver ants (Dorylus): they hunt mostly insects and take them in a crowd (Gotwald 1974), with their jaws, for their sting is no use; soldiers have the long shearing '
        'jaws; prey is cut up into pieces that can be carried. Borrowed: holding by the legs and stretching to all sides until it cannot fight is written of weaver ants '
        '(Oecophylla) and of the American army ants Eciton and Labidus (Gotwald 1972, after Schneirla). True of crickets: they feel with long feelers, go stiff at a touch, and '
        'kick and leap with the hind legs. Invented: how few ants it takes, the one who is thrown and goes back to the very leg that threw her, that the soldier ends it with one bite.')
PLACE = 'stream'
IN = {'small_a': .28, 'small_c': .28, 'small_e': .28, 'medium_b': .31, 'medium_d': .31, 'soldier': .25}
OUT = {}
SECONDS = 6.2

TOUCH, STIFF = .74, .90                             # her feeler on its feeler; it goes stiff
BITE_B, BITE_A = 1.36, 1.56                         # the hind leg; a front leg
CROUCH, SPRING, TAUT, LAND = 1.42, 1.62, 1.73, 1.93
THROWN = 1.66
BITE_E, BITE_D, BITE_C = 2.06, 2.20, 2.66
TUGS = (2.95, 3.32, 3.66)
BITE_S = 4.0
QUIET = 5.4
marks = {'touch': TOUCH, 'stiff': STIFF, 'held': BITE_B, 'spring': SPRING, 'thrown': THROWN, 'back again': BITE_C, 'spread': TUGS[2], 'soldier': BITE_S, 'still': QUIET}

YAW = 160
smooth, track, ease = ws.smooth, gd.track, gd.ease
ZERO = (0, 0, 0)


def LOC(l, f, up=None):
    """A place in the cricket's own terms (left, ahead) on the stage."""
    a = math.radians(YAW)
    x, z = l * math.cos(a) - f * math.sin(a), -l * math.sin(a) - f * math.cos(a)
    return (x, z) if up is None else (x, up, z)


def AT(x, z):
    """A place on the stage in the cricket's terms."""
    a = math.radians(YAW)
    return x * math.cos(a) - z * math.sin(a), -(x * math.sin(a) + z * math.cos(a))


def pulse(t, a, up, down):
    return ease(t, a, a + up) * (1 - ease(t, a + up, a + up + down))


def towards(u):
    """The heading of one who looks along this way (stage x, z)."""
    return math.degrees(math.atan2(-u[0], -u[1]))


# --- the cricket -------------------------------------------------------------------------------------------------------
class Cricket:
    S = ck.S

    def __init__(self):
        self.a = ck.whole()
        self.a.yaw = YAW
        self.a.still()
        a = math.radians(YAW)
        self.last = {}
        for k, (x, y, z) in self.a.end.items():     # back to (left, ahead)
            self.last[k] = (x * math.cos(a) - z * math.sin(a), y, -(x * math.sin(a) + z * math.cos(a)))
        self.rest = {k: (v[0] * self.S, 0.0, -v[2] * self.S) for k, v in self.a.tiptoe.items()}
        L = self.last
        tug = lambda *v: list(zip([TUGS[0] - .05, TUGS[0], TUGS[0] + .16, TUGS[1], TUGS[1] + .14, TUGS[2]], v))  # noqa: E731
        mid = lambda p, q, k, up=0.0: tuple(a + (b - a) * k + (up if i == 1 else 0) for i, (a, b) in enumerate(zip(p, q)))  # noqa: E731
        R = self.rest

        def draw(k, first, up=.4):
            """From where it is caught out to where it lies at last, in three pulls that each give a little back."""
            e = L[k]
            return tug(first, mid(first, e, .48, up), mid(first, e, .36, up), mid(first, e, .82, up), mid(first, e, .72, up), mid(first, e, 1.0, .35)) + [(4.9, mid(e, e, 0, .3)), (QUIET, e)]
        b0, b1 = R['l3'], (3.4, .3, -5.1)
        a1 = (-3.9, .3, 7.0)
        self.grip = {
            'l3': (BITE_B, [(BITE_B, b0), (SPRING, b0), (TAUT, (3.7, .5, -5.9)), (1.90, b1), (2.12, b1), (2.24, (3.9, .4, -4.9)), (2.36, (3.6, .4, -4.5)), (2.6, (4.4, .4, -5.0))] + draw('l3', (4.4, .4, -5.0), .6)),
            'r1': (BITE_A, [(BITE_A, R['r1']), (SPRING, R['r1']), (1.78, (-3.5, .7, 7.0)), (1.95, a1), (2.2, a1), (2.32, (-3.7, .4, 7.2)), (2.6, (-4.1, .3, 6.6))] + draw('r1', (-4.1, .3, 6.6))),
            'l2': (BITE_E, [(BITE_E, (4.9, .2, 3.2)), (2.26, (4.7, .2, 3.4)), (2.6, (4.6, .3, 2.6))] + draw('l2', (4.6, .3, 2.6))),
            'r2': (BITE_D, [(BITE_D, (-3.3, .2, 3.0)), (2.32, (-3.2, .2, 3.2)), (2.6, (-3.9, .3, 2.3))] + draw('r2', (-3.9, .3, 2.3))),
            'r3': (BITE_C, [(BITE_C, (-5.2, .5, -5.9)), (2.75, (-4.4, .8, -5.4)), (2.89, (-5.4, .5, -5.8))] + draw('r3', (-5.4, .5, -5.8), .6))}

    # its body: (to the left, ahead) in stage units, turn to the left
    def body(self, t):
        T = lambda *k: track(t, k)  # noqa: E731
        shiver = math.sin(2 * math.pi * 13 * t) * pulse(t, BITE_S, .06, .5)
        fight = pulse(t, 2.36, .08, .14) - pulse(t, 2.64, .06, .12) + .8 * pulse(t, 3.08, .06, .14) - .6 * pulse(t, 3.44, .06, .14)
        l = T((SPRING, 0), (TAUT, .1), (LAND, .9), (2.24, 1.0), (TUGS[0], .7), (TUGS[1], .3), (TUGS[2], 0)) - .35 * fight
        f = T((TOUCH + .06, 0), (STIFF, -.5), (CROUCH, -.5), (SPRING - .03, -1.2), (TAUT, 2.7), (LAND - .05, 2.2), (2.14, 2.0), (2.24, 2.6), (2.36, 2.0), (TUGS[0] - .1, 1.7), (TUGS[0], 1.1), (TUGS[1], .4), (TUGS[2], 0))
        turn = T((SPRING, 0), (TAUT, 3), (LAND, 17), (2.14, 15), (2.24, 19), (2.4, 13), (TUGS[0], 8), (TUGS[1], 3), (TUGS[2], 0)) + 5 * fight
        return l, f, turn, fight, shiver

    def put(self, t):
        l, f, turn, *_ = self.body(t)
        self.a.at, self.a.yaw = LOC(l, f), YAW - turn

    def loose(self, k, t, off=ZERO):
        """Where a foot would be that goes along with the body (plus off: left, up, ahead)."""
        l, f, turn, *_ = self.body(t)
        a = math.radians(turn)
        x, y, z = (p + q for p, q in zip(self.rest[k], off))
        return l + x * math.cos(a) + z * math.sin(a), y, f - x * math.sin(a) + z * math.cos(a)

    def foot(self, k, t):
        """(left, up, ahead) of a foot's tip."""
        g = self.grip.get(k)
        if g and t >= g[0]:
            return track(t, g[1])
        R = self.rest[k]
        mix = gd.mix
        # up in the air with the body: trailing, and down again where it lands
        off = {'r3': (-1.4, 1.2, -1.6)}.get(k, (0, 1.6, -1.2 if k[1] != '1' else .6))
        air = lambda s: self.loose(k, s, tuple(v * (1 - ease(s, 1.82, LAND)) for v in off))  # noqa: E731
        up = {'r3': (1.67, 1.80)}.get(k, (SPRING + .02, SPRING + .10))
        q = mix(R, air(t), ease(t, *up)) if t < LAND else self.loose(k, LAND)
        if k == 'r3':                               # the free one kicks: back hard as it springs, once more after it has come down, and lashes as she takes it
            q = mix(q, (-4.6, 1.5, -9.0), pulse(t, SPRING, .05, .16))
            q = mix(q, (-4.6, 2.4, -7.6), pulse(t, 2.10, .09, .20))
            q = mix(q, (-5.2, .5, -5.9), ease(t, 2.46, BITE_C))
        if k in ('l2', 'r2') and t > LAND:
            q = mix(q, self.grip[k][1][0][1], ease(t, LAND, self.grip[k][0]))
        if k == 'l1' and t > LAND:                  # nobody has this one: it scrabbles, ever weaker, and is left lying
            e, at = self.last[k], self.loose(k, LAND)
            n = track(t, [(2.0, 0), (2.2, .35), (2.95, .5), (3.66, 1.0)])
            q = mix(at, e, n)
            for i, (s, w) in enumerate(((2.12, 1.0), (2.42, 1.0), (2.74, .9), (3.12, .8), (3.5, .6), (4.06, .45), (4.45, .2))):
                q = tuple(a + b for a, b in zip(q, (v * w * pulse(t, s, .09, .15) for v in (.8, 1.5, 1.2 if i % 2 else -.6))))
        return q

    def pose(self, t):
        self.put(t)
        T = lambda *k: track(t, k)  # noqa: E731
        _, _, _, fight, shiver = self.body(t)
        w = 2 * math.pi
        calm = 1 - ease(t, TOUCH + .04, STIFF)
        dead = ease(t, BITE_S + .5, QUIET)
        breath = math.sin(w * 1.3 * t) * calm + .5 * math.sin(w * 3.1 * t) * ease(t, LAND, 2.3) * (1 - ease(t, BITE_S + .2, BITE_S + .9))
        st = ck.STILL
        up = T((TOUCH, 0), (STIFF, .5), (CROUCH, .4), (SPRING - .03, -1.35), (TAUT, 3.3), (1.80, 3.4), (LAND, -.9), (2.02, -.2), (2.14, -.9), (2.24, 1.2), (2.38, -.8), (TUGS[0], -.7), (TUGS[0] + .16, -.3), (TUGS[1], -1.3), (TUGS[1] + .14, -1.0),
               (TUGS[2], -1.7), (BITE_S - .03, -1.45), (BITE_S + .06, -1.85), (QUIET, st['up'])) + .10 * breath + .12 * shiver
        pitch = T((TOUCH, 0), (STIFF, 3), (CROUCH, 3), (SPRING - .03, 7), (TAUT, 17), (1.82, 6), (LAND, -3), (2.06, 1), (2.14, 0), (2.24, 10), (2.38, -4), (2.6, 2), (TUGS[0], 4), (TUGS[1], 2), (BITE_S - .03, 3), (BITE_S + .06, -3), (4.4, 0), (QUIET, st['pitch']))
        roll = T((SPRING, 0), (TAUT, -5), (LAND - .03, -15), (2.06, 3), (2.24, -8), (2.4, 2), (3.0, 0), (BITE_S, 0), (BITE_S + .08, 5), (4.5, -1), (QUIET, st['roll'])) + 6 * fight + 1.5 * shiver
        head = T((TOUCH, (0, 0, 0)), (STIFF, (5, 0, 0)), (CROUCH, (5, 0, 0)), (SPRING, (-6, 0, 0)), (TAUT, (8, 0, 0)), (LAND, (0, 0, 0)), (2.1, (2, 0, 0)), (BITE_S - .02, (5, 0, 0)), (BITE_S + .07, (9, 0, 0)), (4.5, (7, 2, 0)), (QUIET - .15, st['head']))
        look = 3 * math.sin(w * .8 * t) * calm
        head = (head[0] + 2 * breath * calm, head[1] + look + 9 * fight, head[2] + 4 * fight)
        # feelers: slow sweeps, each for itself; the touched one is snatched away; flat back in the leap; whipping; up stiff at the bite; then they sink, one after the other
        sweep = lambda n, a: math.sin(w * n * t + a) * calm  # noqa: E731
        whip = lambda a: ease(t, LAND, 2.1) * (1 - ease(t, 3.5, 4.0)) * math.sin(w * 2.3 * t + a)  # noqa: E731
        r = T((TOUCH - .3, (-16, 2, 7)), (TOUCH, (-22, -1, 9)), (TOUCH + .05, (-22, -1, 9)), (STIFF - .02, (26, 8, -14)), (CROUCH, (22, 10, -10)), (SPRING, (18, 22, 0)), (TAUT, (30, 66, -6)), (LAND, (24, 40, 2)), (2.2, (22, 34, 0)), (3.5, (16, 38, 2)), (BITE_S - .02, (18, 40, 0)),
              (BITE_S + .08, (42, 34, -18)), (4.45, (38, 36, -12)), (4.85, (4, 41, 8)), (5.0, (10, 41, 2)), (QUIET, st['feelers'][1]))
        l = T((TOUCH, (-4, 0, 6)), (STIFF, (14, 12, -6)), (CROUCH, (14, 14, -6)), (SPRING, (16, 24, 0)), (TAUT, (28, 68, -6)), (LAND, (22, 44, 2)), (2.2, (24, 38, 0)), (3.5, (14, 42, 2)), (BITE_S - .02, (14, 44, 0)), (BITE_S + .08, (38, 40, -18)), (4.3, (34, 42, -12)),
              (4.9, st['feelers'][0]))
        l = (l[0] + 7 * sweep(.62, 0) + 10 * whip(0), l[1] + 9 * sweep(.5, 1) + 5 * whip(1), l[2] + 5 * sweep(.62, -1) - 9 * whip(-.7))
        near = 1 - ease(t, TOUCH - .35, TOUCH - .05)
        r = (r[0] + near * 7 * sweep(.55, 2) + 10 * whip(2.4), r[1] + near * 9 * sweep(.7, 3) + 5 * whip(3), r[2] + near * 5 * sweep(.55, 1) - 9 * whip(1.7))
        kw = dict(up=up, pitch=pitch, roll=roll, head=head, feelers=(l, r),
                  belly=T((TOUCH, (0, 0, 0)), (SPRING - .02, (-3, 0, 0)), (TAUT, (6, 0, 0)), (LAND, (-7, 0, 0)), (2.1, (0, 0, 0)), (4.0, (3, 0, 0)), (4.1, (9, 0, 0)), (4.6, (2, 0, 0)), (QUIET, st['belly'])),
                  wings=9 * pulse(t, SPRING + .02, .06, .22) + 4 * pulse(t, 2.16, .06, .2) + 3 * pulse(t, BITE_S, .05, .3),
                  jaws=T((TOUCH, 0), (STIFF, 6), (LAND, 4), (BITE_S, 16), (BITE_S + .1, 18), (QUIET, st['jaws'])), palps=(5 * math.sin(w * 2.6 * t) * calm) + 34 * ease(t, 1.9, 2.6), tails=8 * ease(t, TOUCH, STIFF) * (1 - dead) + st['tails'] * dead,
                  tips={k: LOC(q[0], q[2], q[1]) for k in ck.LEGS for q in [self.foot(k, t)]})
        kw['belly'] = tuple(a + b for a, b in zip(kw['belly'], (1.5 * breath, -7 * fight, 0)))
        return self.a.pose(**kw)


# --- the ants ----------------------------------------------------------------------------------------------------------
class Biter(da.Ant):
    """The kit's ant with a lean of her own on top of the walk's, whose jaws are put exactly where they hold: the whole body goes along, the feet stand."""
    more, feet_more, goal, hold, nods, pushed = {}, {}, None, 0.0, True, ZERO
    bite = .10
    _mid = db.Porter.jaw_mid

    @property
    def a(self):
        return self

    def jaw(self, p):
        return self.place(self._mid(p))

    def pose(self, **kw):
        for k, v in self.more.items():
            o = kw.get(k, ZERO if isinstance(v, tuple) else 0.0)
            kw[k] = tuple(a + b for a, b in zip(o, v)) if isinstance(v, tuple) else (v if k == 'jaws' else o + v)
        feet = dict(kw.get('feet') or {})
        for k, v in self.feet_more.items():
            feet[k] = tuple(a + b for a, b in zip(feet.get(k, ZERO), v))
        kw['feet'] = feet
        p = super().pose(**kw)
        low = .47 * self.size / .45 - self.jaw(p)[1]
        if self.nods and self.hold < 1 and low > 0:     # her jaws do not plough the ground when she stops
            h = kw['head']
            kw['head'] = (h[0] + math.degrees(low / (4.2 * self.size)), *h[1:])
            p = super().pose(**kw)
        if self.hold > 0 and self.goal:
            if self.nods:                           # first her head goes to the height of it, then the body does the rest
                h, y = kw['head'], self.jaw(p)[1]
                for _ in range(2):
                    q = super().pose(**{**kw, 'head': (h[0] + 6, *h[1:])})
                    by = (self.goal[1] - y) / max(.05, (self.jaw(q)[1] - y) / 6)
                    h = (max(-34, min(26, h[0] + by * self.hold)), *h[1:])
                    kw['head'] = h
                    p = super().pose(**kw)
                    y = self.jaw(p)[1]
            d = da.app(da.tr(da.rot((0, self.yaw, 0))), [(a - b) / self.size * self.hold for a, b in zip(self.goal, self.jaw(p))])
            s = kw.get('slide', (0, 0))
            self.pushed = (d[0], d[1], -d[2])
            p = super().pose(**{**kw, 'slide': (s[0] + d[0], s[1] - d[2]), 'up': kw.get('up', 0) + d[1]})
        return p


class Raider(ww.Goer):
    """Runs along points and stands; steps while she stands. runs: [(from, to, [stage points], heading at the end)], the first one has been going on for ever;
    steps: [(from, to, (x, z), strides)]. from None: at the hurry's own speed."""

    def __init__(self, kind, label, runs, steps=(), start=None):
        a = Biter(kind, label=label)
        Walk.__init__(self, a, None, None, **{**ws.EXTRA, **ws.WALKS[kind]})
        self.fast, self.foot = {**self.g, **ws.HURRY[kind]}, 0.0
        g, n, m = self.g, self.N, round((SECONDS + 2 - self.T0) * self.N) + 1
        T = [self.T0 + i / n for i in range(m)]
        V, stride = ww.FAST.get(kind) or self.fast['travel'] * a.size / self.fast['period'], self.fast['travel'] * a.size
        X, rate, at = [None] * m, [0.0] * m, start
        self.stands, free = [], None
        for seg in sorted([(r[1], 'run', *r) for r in runs] + [(s[1], 'step', *s) for s in steps]):
            _, what, t0, t1, *rest = seg
            i1 = round((t1 - self.T0) * n)
            if what == 'run':
                pts, end = rest
                way = self._way(([at[:2]] if at else []) + list(pts), at, end)
                brake = .16 if kind != 'soldier' else .5
                gone = [0.0]                        # counted back from the end, dearer in the bends
                for p, q in zip(way, way[1:]):
                    d = math.dist(p[:2], q[:2])
                    gone.append(gone[-1] + d + .055 * abs(q[2] - p[2]))
                L = gone[-1]
                if t0 is None:
                    i0, k = 0, 1.0
                else:                               # she sets off from a stand and arrives at t1
                    i0 = round((t0 - self.T0) * n)
                    k = L / (V * (t1 - t0 - brake / 2 - .06))
                j = len(way) - 1
                was = None
                for i in range(i1, i0 - 1, -1):
                    s = t1 - T[i]
                    left = V * k * (s - brake / 2 if s > brake else s * s / (2 * brake))
                    if t0 is not None and T[i] - t0 < .12:
                        left = L - V * k * (T[i] - t0) ** 2 / .24
                    left = min(max(left, 0), L)
                    while j > 0 and gone[j] > L - left:
                        j -= 1
                    h = min(1, (L - left - gone[j]) / max(1e-9, gone[min(j + 1, len(gone) - 1)] - gone[j]))
                    p, q = way[j], way[min(j + 1, len(way) - 1)]
                    X[i] = tuple(a + (b - a) * h for a, b in zip(p, q))
                    if was is not None:
                        rate[i] = (was - left) * -n / stride
                    was = left
                at = way[-1]
            else:
                to, count = (*rest[0][:2], at[2]), rest[1]          # her heading stays
                i0 = round((t0 - self.T0) * n)
                for i in range(i0, i1 + 1):
                    k = smooth((T[i] - t0) / (t1 - t0))
                    X[i] = tuple(a + (b - a) * k for a, b in zip(at, to))
                    rate[i] = 6 * (u := (T[i] - t0) / (t1 - t0)) * (1 - u) * count / (t1 - t0)
                at = to
            if free is not None:
                self.stands.append((free, T[i0]))
            elif t0 is not None:
                self.stands.append((self.T0, T[i0]))
            free = T[i1]
            # whole half strides, so that all six are down when she stands
            tot = sum(rate[i0:i1]) / n
            if t0 is not None:
                want = max(.5, math.floor(tot * 2 - .3) / 2)
                for i in range(i0, i1):
                    rate[i] *= want / max(tot, 1e-9)
        self.stands.append((free, T[-1]))
        for i in range(1, m):                       # she stands where she has come to
            X[i] = X[i] or X[i - 1]
        for i in range(m - 2, -1, -1):
            X[i] = X[i] or X[i + 1]
        done = [0.0]
        for r in rate[:-1]:
            done.append(done[-1] + r / n)
        first = round((self.stands[0][0] - self.T0) * n) + 2
        done = [d - done[min(first, m - 1)] + .04 for d in done]
        on = [float(r > 0) for r in rate]
        w = round(.4 * g['period'] * n)
        cum = [0.0]
        for c in on:
            cum.append(cum[-1] + c)
        amp = [smooth((cum[min(m, i + w + 1)] - cum[max(0, i - w)]) / (min(m, i + w + 1) - max(0, i - w))) for i in range(m)]
        v = [math.dist(X[max(0, i - 1)][:2], X[min(m - 1, i + 1)][:2]) * n / 2 for i in range(m)]
        idle, c = [], 0.0
        for i in range(m):
            idle.append(c)
            c += (1 - on[i]) * g['idle'] / n
        self.L = dict(v=v, h=[smooth(q / V) for q in v], beat=on, turned=[0.0] * m, done=done, spin=[0.0] * m, amp=amp, feel=[d + i for d, i in zip(done, idle)],
                      x=[q[0] for q in X], z=[q[1] for q in X], head=[q[2] for q in X])
        self.done, self.t0, self.n, self.pace = done, self.T0, n, lambda t: 1.0
        self.path = lambda t: (self.at('x', t), self.at('z', t), self.at('head', t))
        hard = g['travel'] * a.size / g['period'] / (g['brake'] * g['period'])
        self.L['nod'] = self._spring(g['slow'], g['ring'], g['dip'] / hard)
        self.L['lean'] = self._spring(2.2 * g['slow'], .8, g['lean'] / hard)

    @staticmethod
    def _way(pts, at, last):
        """A soft line through the points: [(x, z, heading)], close together; the first run comes straight along the march."""
        if at is None:
            pts = [(pts[0][0], pts[0][1] + d) for d in (150, 20, 10)] + pts
        u = (math.sin(math.radians(last)), math.cos(math.radians(last)))
        P = [tuple(2 * a - b for a, b in zip(pts[0], pts[1]))] + list(pts) + [(pts[-1][0] - 4 * u[0], pts[-1][1] - 4 * u[1])]
        out = []
        for a, b, c, d in zip(P, P[1:], P[2:], P[3:]):
            m = max(4, round(math.dist(b, c) / .15))
            ds = [max(.01, math.dist(p, q)) ** .5 for p, q in ((a, b), (b, c), (c, d))]
            for i in range(m):
                k = i / m
                t = [0, ds[0], ds[0] + ds[1], sum(ds)]
                s = t[1] + k * ds[1]
                mix = lambda p, q, x, y: tuple((q_ * (s - x) + p_ * (y - s)) / (y - x) for p_, q_ in zip(p, q))  # noqa: E731,B023
                a1, a2, a3 = mix(a, b, t[0], t[1]), mix(b, c, t[1], t[2]), mix(c, d, t[2], t[3])
                b1, b2 = mix(a1, a2, t[0], t[2]), mix(a2, a3, t[1], t[3])
                out.append(mix(b1, b2, t[1], t[2]))
        out.append(P[-2])
        head = [towards((q[0] - p[0], q[1] - p[1])) for p, q in zip(out, out[1:])]
        head.append(last)
        for i in range(1, len(head)):
            head[i] += 360 * round((head[i - 1] - head[i]) / 360)
        run = 0.0
        for i in range(len(out) - 1, -1, -1):       # the last bit she looks where she will hold
            k = smooth(run / 2.5)
            head[i] = head[-1] + (head[i] - head[-1]) * k
            if i:
                run += math.dist(out[i], out[i - 1])
        run = 0.0
        for i in range(len(out) if at else 0):      # and she sets off looking where she stood
            k = smooth(run / 3.0)
            a = at[2] + 360 * round((head[0] - at[2]) / 360) if not i else a
            head[i] = a + (head[i] - a) * k
            run += math.dist(out[i], out[min(i + 1, len(out) - 1)])
            if run > 3.0:
                break
        r = 6                                       # and no kink in it
        head = [sum(head[max(0, i - r):i + r + 1]) / len(head[max(0, i - r):i + r + 1]) for i in range(len(head))]
        return [(*p, h) for p, h in zip(out, head)]


def angles(p, turns, k):
    """turns: (left, right), each (up, outwards) of the inner half and of the outer half; k: how much of it."""
    for s, w, v in (('l', 1, turns[0]), ('r', -1, turns[1])):
        for n, (u, o) in ((1, v[:2]), (2, v[2:])):
            b = f'antenna_{da.SIDE[s]}_{n}'
            p[b] = (gd.mix(p[b][0], (-u, -w * o, 0), k), *p[b][1:])


REACH = {'small': 3.0, 'medium': 5.0, 'soldier': 9.6}
HOLDS = {'small': dict(head=-9, jaws=-6), 'medium': dict(head=-15, jaws=-12)}


class Hunter:
    """One who takes a leg: she runs in, bites at a moment, leans back and pulls with every tug, and steps back after it."""

    def __init__(self, scene, kind, label, leg, bite, side, points, moves, lean=.6, start=None, setoff=None, before=()):
        """side: the way she pulls (left, ahead); moves: [(from, to, strides, what she then stands for[, how far back she leans there])]: seconds; the fourth is a time of the leg's score."""
        self.c, self.leg, self.bite, self.kind = scene, leg, bite, kind
        self.size = da.SIZE[kind]
        n = math.hypot(*side)
        self.u = (side[0] / n, side[1] / n)
        x, z = LOC(*self.u)
        self.yaw = towards((-x, -z))
        self.lean = lean * self.size
        where = lambda t, l: LOC(*(p + (REACH[kind] - l) * q for p, q in zip((lambda f: (f[0], f[2]))(self.c.foot(leg, t)), self.u)))  # noqa: E731
        first = where(bite + .001, -.2 * self.size)
        steps, head = [], self.yaw
        for t0, t1, count, ref, *back in moves:
            steps.append((t0, t1, where(ref, back[0] * self.size if back else self.lean), count))
        self.m = Raider(kind, label, [*before, (setoff, bite - .03, [LOC(*q) for q in points] + [first], head)], steps, start)
        self.a = self.m.a

    def acts(self, t):
        """(lean lines, feelers, how much of them); the pulling itself."""
        h = HOLDS[self.kind]
        b = self.bite
        held = ease(t, b - .10, b)
        pull = sum(pulse(t, s - .14, .14, .2) for s in TUGS) if t > b + .1 else 0.0
        strain = held * (1 - ease(t, 4.7, QUIET))
        shake = strain * math.sin(2 * math.pi * 5.3 * t + len(self.a.label)) * ease(t, b + .1, b + .5)
        more = dict(jaws=track(t, [(b - .40, 0), (b - .2, 30), (b - .05, 32), (b, h['jaws'])]),
                    head=(h['head'] * ease(t, b - .22, b) - 2 * pull, 2.2 * shake, 1.5 * shake), chest=(2 * strain + 3 * pull, 0, 0), pitch=held * (-3 + 2 * pull),
                    waist=(-5 * strain - 6 * pull, 0, 0), belly=(9 * strain + 11 * pull + 1.6 * math.sin(7 * t) * strain, 3 * shake, 0), roll=1.2 * shake)
        fee = (30, 26, 14, 20) if self.kind == 'small' else (24, 30, 6, 24)
        q = 4 * math.sin(8.7 * t + self.bite)
        return more, ((fee[0] + q, *fee[1:]), (fee[0] - q, *fee[1:])), ease(t, b - .06, b + .1)

    def pose(self, t, cp):
        a = self.a
        more, fe, k = self.acts(t)
        a.more, a.hold = more, ease(t, self.bite - .09, self.bite) * self.lets_go(t)
        a.goal = self.spot(cp)
        a.lift = 0.0
        self.m.tapping, self.m.lead = {}, 0.0
        p = ws.Mover.pose(self.m, t)
        angles(p, fe, k)
        self.after(t, p)
        return p

    def lets_go(self, t):
        return 1.0

    def after(self, t, p):
        pass

    def spot(self, cp):
        """Where on the leg she has it: near the end."""
        a, n = self.c.a, f'leg_{self.leg}_tarsus'
        c = next(b for b in a.bones if b['name'] == n)['cubes'][0]
        return a.world(n, [o + s * k for o, s, k in zip(c['origin'], c['size'], (.45, .5, .5))], cp)


class First(Hunter):
    """The first one: her feeler finds its feeler. Twice she touches it, then she knows, and runs in for a front leg."""

    def __init__(self, scene):
        super().__init__(scene, 'small', 'small_a', 'r1', BITE_A, (-.78, .62), [AT(2.6, 14.0)], [(1.64, 1.88, 1.0, 2.05), (2.46, 2.62, .5, 2.75, -.2), (3.00, 3.14, .5, TUGS[1]), (3.40, 3.54, .5, TUGS[2])],
                         setoff=.96, before=[(None, TOUCH - .10, [(1.2, 18.0)], 16)])

    def after(self, t, p):
        on = [(TOUCH, .10), (TOUCH + .17, .09)]
        k = max(ease(t, s - .09, s) * (1 - ease(t, s + .04, s + .04 + r)) for s, r in on)
        stop = ease(t, TOUCH - .15, TOUCH) * (1 - ease(t, .96, 1.06))
        if stop:                                    # she stands, both feelers up and forward
            angles(p, ((20, 12, 10, 4), (24, 20, 14, 8)), stop)
        if k:
            c = self.c.a
            q = c.world('antenna_r3', (-1.48, 6.8, -34.0), self.c.now)
            if t > TOUCH + .06:                     # the second time it is not there any more
                q = (-.3, 1.5, 15.6)
            free = {b: p[b] for b in p if b.startswith('antenna')}
            self.m._reach(p, 'r', self.a_own(q), 0)
            self.gap = math.dist(self.a.world(*self.m.tip['r'], p), q)
            for b in free:
                p[b] = (gd.mix(free[b][0], p[b][0], k), *p[b][1:])
        feel = ease(t, 5.35, 5.5) * (1 - ease(t, 6.0, 6.18))
        if feel:                                    # it is still now: she feels its cheek
            tap = pulse(t, 5.48, .09, .10) + pulse(t, 5.72, .09, .12)
            angles(p, ((30, 26, 14, 20), (18 - 16 * tap, 26, -4 - 22 * tap, 12)), feel)

    def a_own(self, q):
        a = self.a
        return da.app(da.tr(da.rot((0, a.yaw, 0))), [(q[0] - a.at[0]) / a.size, (q[1] - a.lift) / a.size, (q[2] - a.at[1]) / a.size])


class Thrown(Hunter):
    """She gets to the other hind foot just as it kicks: thrown back, down on her feet, a shake of the head, and straight back to it."""
    DOWN = 2.0

    def __init__(self, scene):
        foot = (-3.7, -6.3)
        u = (-.5, -.87)
        self.from_ = LOC(foot[0] + 3.4 * u[0], foot[1] + 3.4 * u[1])
        x, z = LOC(*u)
        self.one = Raider('small', 'small_c', [(None, THROWN - .06, [(12.6, 5), (13.0, -4), (11.4, -8.8), self.from_], towards((-x, -z)))])
        yaw = self.one.path(THROWN)[2]
        self.to = LOC(-8.4, -15.6)
        super().__init__(scene, 'small', 'small_c', 'r3', BITE_C, (-.62, -.78), [], [(2.68, 2.88, 1.0, 2.92), (3.02, 3.16, .5, TUGS[1]), (3.44, 3.58, .5, TUGS[2])], start=(*self.to, yaw + 12), setoff=2.11)
        self.two, self.yaw0 = self.m, yaw
        self.one.a = self.a

    def pose(self, t, cp):
        a = self.a
        if t >= self.DOWN:
            return super().pose(t, cp)
        a.hold, a.lift, a.feet_more = 0.0, 0.0, {}
        if t < THROWN:
            a.more = dict(jaws=track(t, [(1.3, 0), (1.5, 30)]), head=(-10 * ease(t, 1.4, 1.6), 0, 0))
            self.one.tapping, self.one.lead = {}, 0.0
            p = ws.Mover.pose(self.one, t)
            angles(p, ((24, 24, 6, 16), (24, 24, 6, 16)), ease(t, 1.45, 1.62))
            return p
        s = (t - THROWN) / (self.DOWN - THROWN)
        go = track(t, [(THROWN, 0.0), (THROWN + .10, .42), (1.90, .96), (self.DOWN, 1.0)])
        a.at, a.yaw = gd.mix(self.from_, self.to, go), self.yaw0 + 12 * go
        a.lift = 2.6 * max(0.0, 1 - (2 * (t - THROWN) / .24 - 1) ** 2) if t < THROWN + .24 else 0.0
        up = ease(t, THROWN, THROWN + .06) * (1 - ease(t, 1.84, 1.92))
        flop = pulse(t, 1.88, .05, .07)
        tuck = {k: ((-1.2 if k[0] == 'l' else 1.2) * up * (.3 if k[1] == '1' else .8), (1.5 if k[1] != '3' else .6) * up, (1.6 if k[1] == '1' else 1.0) * up) for k in da.LEGS}
        a.more = {}
        p = a.pose(up=-.4 - .9 * flop, pitch=30 * up - 5 * flop, roll=-20 * up, yaw=0, chest=(-10 * up, 0, 0), head=(-14 * up - 8 * flop, 10 * up, 0), waist=(-10 * up, 0, 0), belly=(26 * up - 8 * flop, 12 * up, 0),
                   jaws=30 - 26 * ease(t, 1.75, 1.95), feet=tuck)
        angles(p, ((34 - 20 * s, 44, 26, 26), (20, 40, 10, 24)), 1.0)
        return p

    def after(self, t, p):
        angles(p, ((14, 44, 26, 26), (20, 40, 10, 24)), 1 - ease(t, self.DOWN, self.DOWN + .16))

    def acts(self, t):
        more, fe, k = super().acts(t)
        shake = pulse(t, 2.02, .05, .16)
        more['head'] = tuple(a + b for a, b in zip(more['head'], (0, 17 * shake * math.sin(2 * math.pi * 9 * (t - 2.0)), 0)))
        return more, fe, k


class Soldier:
    """The last to come: she plants herself before its face, opens her jaws wide, waits a breath, and closes them behind its head."""
    U = (-.02, 1.0)

    def __init__(self, scene):
        self.c = scene
        u = self.U
        x, z = LOC(*u)
        neck = (0, 3.9)
        self.m = Raider('soldier', 'soldier', [(None, 3.42, [(-10.4, 27), LOC(neck[0] + 13.6 * u[0], neck[1] + 13.6 * u[1])], towards((-x, -z)))],
                        [(BITE_S - .24, BITE_S + .04, LOC(neck[0] + 8.5 * u[0], neck[1] + 8.5 * u[1]), 1.0)])
        self.a = self.m.a
        self.a.bite, self.a.nods = .30, False

    def pose(self, t, cp):
        a = self.a
        T = lambda *k: track(t, k)  # noqa: E731
        w = 2 * math.pi
        B = BITE_S
        rear, down = T((3.15, 0), (3.62, 1), (B - .11, 1.0), (B, 0)), ease(t, B - .11, B + .01)
        settle = pulse(t, B, .07, .3)
        breath = math.sin(w * t / 1.7) * ease(t, 4.6, 5.2)
        a.more = dict(jaws=T((3.1, 0), (3.6, 36), (B - .10, 40), (B + .02, 6), (B + .12, 3), (4.7, 3)), pitch=11 * rear + 6 * down + 1.5 * settle, up=1.1 * rear + 1.2 * down - .3 * settle,
                      chest=(8 * rear - 5 * down, 0, 0), head=(6 * rear - 27 * down + 2 * settle, 2.5 * T((4.1, 0), (4.3, 1), (4.5, -.6), (4.75, 0)), 0), waist=(-8 * rear + 3 * down, 0, 0), belly=(6 * rear + 6 * down + 2 * breath, 0, 0),
                      slide=(0, -1.3 * rear))
        a.feet_more = {}
        a.hold = ease(t, B - .10, B)
        a.goal = self.c.a.world('chest', (0, 5.5, -8.6), cp)
        self.m.tapping, self.m.lead = {}, 0.0
        p = ws.Mover.pose(self.m, t)
        q = 3 * math.sin(w * .9 * t)
        angles(p, ((34 + q, 34, 24, 26), (34 - q, 34, 24, 26)), ease(t, 3.2, 3.6))
        return p


class Scene:
    def __init__(self):
        c = self.c = Cricket()
        P = TUGS
        self.who = [First(c), Hunter(c, 'medium', 'medium_b', 'l3', BITE_B, (.80, -.60), [AT(-12.0, -1), AT(-11.7, -6), AT(-9.6, -12.0), AT(-6.4, -14.3)], [(1.68, 1.92, 1.0, 2.05), (2.24, 2.40, .5, 2.55, -.6), (3.00, 3.18, 1.0, P[1]), (3.42, 3.60, .5, P[2])]), Thrown(c),
                    Hunter(c, 'medium', 'medium_d', 'r2', BITE_D, (-1, -.16), [AT(14, 13), AT(11.8, 6.6)], [(2.40, 2.56, .5, 2.7), (3.02, 3.18, .5, P[1]), (3.42, 3.56, .5, P[2])]),
                    Hunter(c, 'small', 'small_e', 'l2', BITE_E, (.99, .12), [AT(-12, 9), AT(-11.6, 2.4)], [(2.42, 2.56, .5, 2.7), (3.02, 3.16, .5, P[1]), (3.42, 3.56, .5, P[2])]), Soldier(c)]
        self.actors = [c.a] + [w.a for w in self.who]

    def __call__(self, t):
        cp = self.c.now = self.c.pose(t)
        return {'cricket': cp, **{w.a.label: w.pose(t, cp) for w in self.who}}


def scene():
    s = scene.cast = Scene()
    return s.actors, s, SECONDS


def eye(t):
    """Two still cameras: before it and to its left, as a watcher beside the way would see it; and high from behind."""
    k = smooth((t - .9) / 1.2)
    a, b = (-1.5 * (1 - k), 1.2, 3.5 + 3 * (1 - k)), (-1, 0, 2.5 + 2 * (1 - k))
    f = 1.12 - .12 * k
    return [{'from': [a[0] - 52 * f, a[1] + 26 * f, a[2] + 4 * f], 'to': list(a), 'fov': 27}, {'from': [b[0] + 24 * f, b[1] + 52 * f, b[2] - 26 * f], 'to': list(b), 'fov': 27}]
