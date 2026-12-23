"""The sail: a small one marches with the locust's big yellow fan upright in her jaws. A gust from her right catches it: it swings over, she is pushed
sideways in quick little steps, digs in, leans against it. The gust stops at once, she falls over to the other side after her own lean, the sail
swings across, she catches herself. Not a move. Then she sets it straight and marches on, a little quicker, as if nothing had happened.

Built on Baby on board's porter: her jaws are pinned to the root of the wing, her feet stand where they were put, and what is between them, the body, is
what the wind and her own stubbornness play for. From marks['loop0'] to marks['loop1'] is one whole round of the steady walk (1 s, .24 blocks): every joint is
the same at both ends."""
import math

import _locust as lo
import driver_ants as da
import driver_ants_baby as bb
from dropped_grub import Carrier, words

REASON = 'the wing she carries upright catches a gust from the side, and she has it in her jaws and will not let go'
TRUE = ('Seen on driver ants: large prey is cut up and carried off in pieces (Gotwald 1974). Borrowed: a wing or another flat thing carried upright over the head '
        'is seen on other ants with flat loads (leafcutters with their pieces of leaf are the well known ones), not written down of driver ants. '
        'Invented: the gust (bits of dry grass show it), that she leans against it and falls after her own lean when it stops, and every timing.')
PLACE = 'stream'
IN = {'small': .21, 'locust_fan_l': .21}
OUT = {'small': .24, 'locust_fan_l': .24}
SECONDS = 6.2
HIT, PUFF, GONE, SET, GO = 1.58, 2.72, 3.22, 4.22, 4.50     # the gust; a second, harder push of it; it is over; she sets the sail straight; off she goes
RATE = 5.0
V = .24 * da.PER_BLOCK
marks = {'gust': HIT, 'digs in': 2.12, 'harder': PUFF, 'gust gone': GONE, 'caught herself': 3.72, 'sets it straight': SET, 'goes on': GO, 'loop0': 5.1, 'loop1': 6.1}

tr, smooth = bb.track, bb.smooth
KIND = 'locust_fan_l'
# bits of dry grass the wind brings: when they come by her, how far behind her (before her: -), how high, how fast (blocks a second), size
STRAWS = [(HIT - .22 + .085 * i if i < 17 else PUFF - .12 + .06 * (i - 17), -36 - 18 * (.37 * i % 1) if i % 4 == 0 else 7 + 26 * (.61 * i % 1),
           2.5 + 11 * (.618 * i % 1), 1.5 + .9 * (.43 * i % 1), 1.1 + .6 * (.29 * i % 1)) for i in range(26)]
OUT.update({f'straw_{i}': .3 for i in range(len(STRAWS))})
IN.update({f'straw_{i}': .21 for i in range(len(STRAWS))})


class Sailor(Carrier):
    """A carrier whose head goes with the thing in her jaws. normal: the way its flat side looks, on the stage."""

    hops = {}                                       # {leg: track}: a foot that comes off the ground where it stands, her own units

    def feet_at(self, *a):
        feet = super().feet_at(*a)
        for k, h in self.hops.items():
            v = h(a[0])
            if v > .001:
                x, up, f = feet[k]
                feet[k], self.down[k] = (x, up + v, f), False
        return feet

    def _hold(self, kw, p, hold):
        kw = self.flat(kw, kw['head'][0])
        p = super()._hold(kw, self.a.pose(**kw), hold)
        kw = self.flat(dict(kw, slide=tuple(self.held_words[:2])), self.held_words[2])       # (nose up or down changes a little how it lies in the jaws)
        return super()._hold(kw, self.a.pose(**kw), hold)

    def flat(self, kw, nose):
        """Her jaws are a vice: her head rolls and turns until the wing lies flat between them, all but a little."""
        a, n = self.a, self.normal
        v = [kw['head'][1], kw['head'][2]]

        def off(v):
            p = a.pose(**{**kw, 'head': (nose, *v)})
            o = a.world('head', (0, 0, 0), p)
            return [sum(x * y for x, y in zip(da.mk.unit(da.sub(a.world('head', e, p), o)), n)) for e in ((0, 0, 1), (0, 1, 0))]
        for _ in range(3):
            e, u, w = off(v), off([v[0] + 1, v[1]]), off([v[0], v[1] + 1])
            A, B, C, D = u[0] - e[0], w[0] - e[0], u[1] - e[1], w[1] - e[1]
            d = A * D - B * C
            v = [v[0] - (e[0] * D - e[1] * B) / d, v[1] - (e[1] * A - e[0] * C) / d]
        soft = lambda x: x if abs(x) < 22 else math.copysign(22 + 14 * math.tanh((abs(x) - 22) / 14), x)  # noqa: E731    (no further than a neck goes)
        return dict(kw, head=(nose, soft(v[0]), soft(v[1])))


def turned(lean, side, yaw):
    """How the wing stands: root down, its front edge going up and `lean` degrees back over her, the wide part ahead of that; its top `side` degrees over to +x (downwind);
    turned `yaw` as she is turned (+ to her right)."""
    l, s, a = (math.radians(v) for v in (lean, side, yaw))
    m = da.tr([(0, -math.sin(l), math.cos(l)), (1, 0, 0), (0, math.cos(l), math.sin(l))])
    m = da.mul([[math.cos(s), math.sin(s), 0], [-math.sin(s), math.cos(s), 0], [0, 0, 1]], m)
    return da.mul([[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]], m)


class Scene:
    def __init__(self):
        self.w = lo.piece(KIND)
        x, y, z = self.w.pivot['hindwing_l']
        self.grip = ('hindwing_l', (x + .8, .25, z + .45))                # the root, at its front corner; between its two faces
        v, st, n = .21 * da.PER_BLOCK, 2.6, 9
        T = n * st / v + .16
        stop = HIT + .12
        run = SECONDS + 2 - GO
        k = run - .35 / 2 - .005
        moves = [(stop - T, stop, n, (0, -n * st, 0), .1, .22),
                 (HIT + .06, HIT + .56, 2.5, (3.6, -.5, 0), .06, .14),    # pushed: five quick little steps
                 (HIT + .06, HIT + .26, 0, (0, 0, -7), .1, .1), (1.84, 2.20, 0, (0, 0, 25), .16, .18),
                 (PUFF + .02, PUFF + .20, .5, (.6, .1, 0), .04, .08),     # and one more: it is not over
                 (GONE + .06, GONE + .46, 2, (-3.2, -.2, 0), .06, .14),   # after her own lean
                 (GONE + .06, GONE + .46, 0, (0, 0, -18), .1, .15),
                 (GO, GO + .42, 0, (-1.2, 0, 0), .15, .2), (GO, GO + run, RATE * k, (0, -V * k, 0), .35, .01)]
        # what the wind and she do to each other. f, x, y: where her jaws have it (ahead of her middle, over to +x, up); side, yaw, lean: how the wing stands
        self.f = tr((0, 3.0), (HIT, 3.0), (HIT + .1, 2.8), (2.2, 3.1), (GONE, 3.15), (3.5, 2.8), (3.8, 2.95), (SET, 2.95), (SET + .12, 2.8), (GO + .3, 3.0))
        self.y = tr((0, 1.62), (HIT, 1.62), (HIT + .1, 1.95), (1.85, 1.6), (2.2, 1.2), (PUFF, 1.1), (PUFF + .1, 1.35), (2.98, 1.0), (GONE, .98), (GONE + .14, 1.35), (3.5, 1.45), (3.75, 1.55), (SET, 1.6),
                    (SET + .1, 1.4), (SET + .22, 1.95), (GO + .15, 1.62))
        self.x = tr((HIT, 0), (HIT + .1, .75), (1.9, .65), (2.2, .25), (2.45, .1), (PUFF, .1), (PUFF + .09, .45), (3.0, 0), (GONE, -.05), (GONE + .13, -.65), (3.45, -.4), (3.8, -.12), (SET, -.12), (GO, 0))
        self.side = tr((HIT - .04, 0), (HIT + .15, 38), (HIT + .27, 31), (1.98, 35), (2.35, 23), (PUFF, 20), (PUFF + .12, 35), (3.02, 20), (GONE, 17), (GONE + .13, -8), (GONE + .28, -37),
                       (3.64, -18), (3.82, -13), (SET, -13), (SET + .2, 5), (GO, -1.5), (GO + .15, 0))
        self.yaw = tr((HIT - .02, 0), (HIT + .15, -24), (1.98, -20), (2.35, -6), (PUFF, -4), (PUFF + .1, -14), (3.0, -3), (GONE, -2), (GONE + .27, 14), (3.65, 5), (SET, 4), (SET + .2, 0))
        self.lean = tr((HIT, 30), (HIT + .13, 37), (2.2, 28), (GONE, 26), (3.5, 26), (3.75, 30), (SET, 30), (SET + .1, 34), (SET + .24, 24), (GO + .1, 30))
        self.wind = tr((HIT - .30, 0), (HIT - .20, .16), (HIT - .06, .04), (HIT + .06, 1), (2.0, .8), (2.5, .65), (PUFF, .7), (PUFF + .06, 1.1), (GONE - .02, .8), (GONE + .06, 0))
        w = words('small', dict(
            up=tr((0, .3), (HIT, .3), (HIT + .09, 1.1), (1.8, .3), (2.2, -.7), (PUFF, -.8), (PUFF + .1, -.2), (3.0, -1.0), (GONE, -1.05), (GONE + .16, .2), (3.6, .1), (3.8, .3), (SET, .35), (SET + .1, -.1), (SET + .22, .7), (GO + .2, .3)),
            pitch=tr((0, 7), (HIT, 7), (HIT + .1, 11), (2.2, 2), (GONE, 1), (3.45, 8), (3.8, 7), (SET, 7), (SET + .1, 3), (SET + .22, 11), (GO + .2, 7)),
            head=4, chest=2, jaws=10,
            roll=tr((HIT, 0), (HIT + .1, -9), (1.9, -3), (2.2, 9), (PUFF, 10), (PUFF + .1, 1), (3.0, 12), (GONE, 13), (GONE + .16, 20), (3.42, 21), (3.6, 7), (3.76, 0)),
            yaw=tr((HIT, 0), (HIT + .15, 10), (1.98, 8), (2.35, 0), (GONE, 0), (GONE + .27, -7), (3.65, 0)),
            waist=tr((0, -7), (HIT, -7), (HIT + .1, -14), (2.2, -4), (GONE, -5), (3.45, -14), (3.8, -7)),
            belly=tr((0, 0), (HIT, 0), (HIT + .1, -8), (2.2, 2), (GONE, 2), (3.42, -10), (3.8, 0)),
            wag=tr((HIT, 0), (HIT + .14, 9), (2.2, -7), (PUFF, -6), (PUFF + .12, 3), (3.0, -9), (GONE, -9), (3.45, 11), (3.8, 0)),
            heavy=.6, wide=tr((HIT, 0), (HIT + .3, .04), (GONE, .04), (GO, 0)), tuck=.09, step=1.1), air=self.air)
        self.m = Sailor('small', (0, 0, 0), moves, w)
        # the feet the wind takes off the ground, and those that come up as she tips over to the other side
        self.m.hops = {k: tr((a, 0), (a + .09, h), (a + .17, h * .8), (a + .27, 0)) for k, a, h in (('r1', HIT + .03, 1.6), ('r2', HIT + .05, 1.3), ('l1', GONE + .08, 2.4), ('l2', GONE + .11, 2.6), ('l3', GONE + .10, 1.4))}
        x, z, _ = self.m.path(0)
        self.m.start = (-x, -z, 0)
        self.straws = [lo.piece(lo.STRAW, f'straw_{i}') for i in range(len(STRAWS))]

    def air(self, t, i, side):
        """In the march they tap the ground to both sides. Flat in the wind; straight up when it is gone; down again."""
        wait = .28 if side < 0 else 0                # (the one on the side the sail falls to stays out from under it)
        flat = smooth((t - HIT - .02) / .24) * (1 - smooth((t - GONE - .02 - wait) / .24))
        up = smooth((t - GONE - .02 - wait) / .24) * (1 - smooth((t - SET - .1 - .12 * i) / .25))
        low = (3.5 if side > 0 else -2.6, (1.1 if side > 0 else 1.6) + .12 * math.sin(41 * t + 2 * i) * self.wind(t), 6.4 if side > 0 else 7.7)
        high = (side * 3.0, 7.2, 6.2)
        k = flat + up
        return k, tuple((a * flat + b * up) / (k or 1) for a, b in zip(low, high))

    def pose_at(self, t):
        m = self.m
        go, s = m.going(t), 2 * math.pi * m.strides(t)
        x, z, yaw = m.path(t)
        gust = self.wind(t)
        shake = gust * (math.sin(47 * t) + .6 * math.sin(71 * t + 1))
        side = self.side(t) + 1.3 * shake + go * 2.6 * math.sin(s - 1.3)
        turn = yaw + self.yaw(t) + go * 1.8 * math.sin(s - 1.7)
        lean = self.lean(t) + go * 1.6 * math.sin(2 * s - .8)
        a = math.radians(yaw)
        f, d = self.f(t), self.x(t)
        at = [x + d - f * math.sin(a), self.y(t) + .36 + .05 * go * math.sin(2 * s - .6), z - f * math.cos(a)]
        bend = -(13 * gust + 3.2 * gust * math.sin(38 * t) + go * 1.5 * math.sin(s - 2.4) + self.spring(t))
        stand = turned(lean, side, turn)
        m.normal = [q[1] for q in stand]
        out = {'small': m.pose(t, (at, 1.0))}
        out[KIND] = lo.held(self.w, {'hindwing_l_tip': ((0, 0, bend), (0, 0, 0), (1, 1, 1))}, stand, self.grip, at)
        out.update({a.label: self.straw(i, t) for i, a in enumerate(self.straws)})
        return out

    def straw(self, i, t):
        """It comes tumbling out of the grass on her right, over the way, and away."""
        a = self.straws[i]
        t0, behind, high, v, size = STRAWS[i]
        x = (t - t0) * v * da.PER_BLOCK
        lies = not -105 < x < 105                    # (not there: just under the ground)
        z = self.m.path(HIT)[1] + behind + .06 * x
        p = lo.put(a, dict(at=(x, z), lift=-4 if lies else high + 2.4 * math.sin(x / 11 + 2 * i), yaw=60 + 40 * i + 260 * (t - t0), pitch=25 * math.sin(9 * t + i), roll=40 * i))
        p['piece'] = (*p['piece'][:2], (size, size, size))
        return p

    @staticmethod
    def spring(t):
        """The thin outer half comes after when the root is swung over."""
        return tr((GONE, 0), (GONE + .1, 12), (GONE + .27, 14), (GONE + .42, -9), (GONE + .56, 4), (GONE + .7, 0), (SET, 0), (SET + .1, -7), (SET + .24, 6), (GO, 0))(t)


def scene():
    s = Scene()
    scene.now = s
    return [s.m.a, s.w, *s.straws], s.pose_at, SECONDS


def eye(t):
    m = scene.now.m
    z = m.path(min(t, SECONDS))[1] - .8
    return [{'from': [-31, 7, z - 20], 'to': [.8, 5.0, z], 'fov': 29}, {'from': [15, 11, z - 27], 'to': [.6, 4.6, z], 'fov': 29}]
