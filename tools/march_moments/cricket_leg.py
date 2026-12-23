"""The leg: a small one has the cricket's big hind leg slung under her, far too long for her; its thick end runs into the one before her. That one turns
round, feels the thing along to its other end, which drags, and takes it; they go on in step.

Built as cricket_team.py is. From marks['loop0'] to marks['loop1'] it is one whole round of the steady walk: every joint is the same at both ends and both
have gone 1 s x .24 blocks."""
import math

import _cricket as ck
import driver_ants as da
import driver_ants_baby as bb
import driver_ants_walks as ws
from cricket_team import Carried
from dropped_grub import LADEN, Carrier, words

REASON = 'the leg she carries sticks out far before her, where her feelers cannot go, and the one before her stops'
TRUE = ('Seen on driver ants: large prey is cut into pieces that can be carried (Gotwald 1974), slung lengthwise under the body, by one or by two who both face the way they go '
        '(Franks, Sendova-Franks & Anderson 2001); small ones carry the most for their own weight (Huber, Powell & Tercel 2026, a preprint); others join until it goes at the '
        'usual pace (Franks 1986 on Eciton). Invented: the bump, the turn, that she follows the leg to its dragging end, and every timing.')
PLACE = 'stream'
IN = {'small': .28, 'cricket_hind_l': .28, 'other': .28}
OUT = {'small': .24, 'cricket_hind_l': .24, 'other': .24}
SECONDS = 5.9
V = .24 * da.PER_BLOCK
RATE = 5.0                                          # strides a second when they go together
BUMP, GO, SET = 1.0, 3.96, .35
marks = {'bump': BUMP, 'turns': 1.42, 'feels it': 1.95, 'along it': 2.3, 'takes the end': 3.62, 'together': GO, 'loop0': 4.8, 'loop1': 5.8}

tr, smooth = bb.track, bb.smooth
UP = .75                                            # the hold is in its upper half (the leg lies on its side: up is its own z)


def bump(t, a, b):
    return math.sin(math.pi * min(1.0, max(0.0, (t - a) / (b - a))))


def steady(t0, ease=SET):
    T = SECONDS + 2 - t0
    k = T - ease / 2 - .005
    return (t0, t0 + T, RATE * k, (0, -V * k, 0), ease, .01)


class Scene:
    F = 2.95                                        # from the first one's middle ahead to where her jaws hold it
    OPEN = ck.bend('cricket_hind_l', -16, 6)

    def __init__(self):
        a = ck.piece('cricket_hind_l')
        P = a.pivot
        self.load = Carried(a, ('leg_femur', (P['leg_femur'][0] + 7.6, P['leg_femur'][1], P['leg_femur'][2] + UP), .45), ('leg_tarsus', (P['leg_tarsus'][0] + 1.0, P['leg_tarsus'][1], P['leg_tarsus'][2] + .5), .17))
        self.end = ('leg_femur', (P['leg_femur'][0] + .1, P['leg_femur'][1], P['leg_femur'][2]))      # its thick cut end
        p = self.load.hang((0, 1.5, 0), self.turn, .75, joints={b: r[0] for b, r in self.OPEN.items()})
        q, e = a.world(*self.load.back[:2], p), a.world(*self.end, p)
        self.tail, self.nose = (q[0], q[2]), (e[0], e[2])                  # where its ends are, seen from the grip
        self.first()
        self.second()

    turn = 0.0                                      # how it lies across her way, so that both ends are in the middle

    # --- the one who has it ---
    def first(self):
        st, v = 6.5 * .45, .28 * da.PER_BLOCK
        n, T = 11, 11 * st / v + .1
        moves = [(BUMP + .06 - T, BUMP + .06, n, (0, -n * st, 0), .1, .1), (1.10, 1.30, .5, (0, .9, 0), .05, .1), (3.72, 3.88, .5, (0, -.5, 0), .06, .06), steady(GO)]
        L = LADEN['small']
        w = words('small', dict(
            up=tr((0, 1.7), (BUMP, 1.7), (BUMP + .08, 2.2), (1.3, 1.2), (1.5, 1.35), (2.4, 1.35), (3.52, 1.3), (3.67, 1.75), (GO, 1.6), (GO + .3, 1.6)),
            pitch=tr((0, 11), (BUMP, 11), (BUMP + .07, -3), (1.26, 14), (1.5, 9), (3.57, 9), (3.68, 3), (3.86, 8), (GO + .3, 7)),
            head=L['head'], chest=0, jaws=40,
            waist=tr((0, -12), (BUMP, -12), (BUMP + .08, -20), (1.3, -2), (1.6, -6), (3.57, -6), (3.72, -14), (GO + .3, -11)),
            belly=tr((0, 0), (BUMP, 0), (BUMP + .07, -9), (1.28, 11), (1.6, 6), (3.57, 6), (3.72, -4), (GO + .3, 0)),
            tilt=tr((2.1, 0), (2.3, -8), (2.9, -8), (3.1, 0)),
            heavy=tr((0, 1), (GO, 1), (GO + .3, .6)), tuck=.24, wide=.05, step=1.15), air=self.air1)
        self.m = Carrier('small', (0, 0, 0), moves, w)
        self.m.start = (0, -self.m.path(0)[1], 0)
        F = self.F
        self.f = tr((0, F), (BUMP, F), (BUMP + .06, F - .5), (1.3, F + .1), (1.5, F), (3.58, F), (3.68, F + .15), (3.82, F), (GO, F))
        self.y = tr((0, 1.6), (BUMP, 1.6), (BUMP + .07, 1.95), (1.3, 1.35), (1.5, 1.4), (3.57, 1.4), (3.72, 1.6), (GO, 1.5), (GO + .3, 1.52))

    def air1(self, t, i, side):
        """Out of the way of the long thing, to both sides. Dead still after the bump; then they ask into the air."""
        up = max(smooth((t - BUMP) / .08) * (1 - smooth((t - 1.8) / .3)), bump(t, 3.56, 4.07))
        ask = smooth((t - 1.9) / .3) * (1 - smooth((t - 3.3) / .2)) * math.sin(4.2 * t + 2.2 * i)
        tap = self.m.going(t) * max(0.0, math.sin(2 * math.pi * (self.m.strides(t) + .5 * i)))
        return 1.0, (side * (4.3 - .9 * up + .6 * ask), 3.4 + 2.0 * up + .5 * tap + .5 * ask, 5.6 + .5 * up)

    # --- the one before her ---
    def second(self):
        st, v = 6.5 * .42, .28 * da.PER_BLOCK
        m = self.m
        grip = lambda t: m.path(t)[1] - self.f(t)  # noqa: E731
        n, T = 9, 9 * st / v + .16
        stop = BUMP - .1
        z0 = grip(BUMP) + self.nose[1] - 2.42       # her back end is just before the leg's as it comes
        zb, xb = grip(GO) + self.tail[1] + 2.9, self.tail[0] + .1              # behind its other end
        side = 4.1
        z1 = z0 - 1.2                               # knocked on
        near = grip(2) + self.nose[1] - 3.35        # nose to it
        run, past = zb - near, 2.0                  # past its end, then round and back to it
        moves = [(stop - T, stop, n, (0, -n * st, 0), .1, .22), (1.04, 1.2, .5, (0, z1 - z0, 0), .02, .08), (1.42, 1.9, 2.5, (0, near - z1, 180), .1, .14),
                 (2.28, 3.24, 7, (0, run + past, 0), .16, .2), (2.26, 2.92, 0, (side, 0, 0), .2, .2), (2.98, 3.38, 0, (xb - side, 0, 0), .1, .12), (2.94, 3.38, 1.5, (0, 0, -180), .1, .1),
                 (3.24, 3.6, 1, (0, .55 - past, 0), .1, .12), (3.72, 3.88, .5, (0, -.55, 0), .06, .06), steady(GO)]
        w = words('small', dict(
            up=tr((.7, -.5), (.92, .1), (BUMP, .1), (1.1, 1.0), (1.24, -.2), (1.4, 0), (1.9, .5), (2.1, .2), (2.3, -.2), (3.2, -.4), (3.54, -.5), (3.64, -.5), (3.8, .7), (GO, .5), (GO + .3, .5)),
            pitch=tr((.75, 0), (.92, -4), (BUMP, 0), (1.08, -13), (1.24, 4), (1.4, 0), (1.9, 8), (2.1, 3), (2.3, 0), (3.52, 0), (3.64, -3), (3.8, 8), (GO + .3, 4)),
            head=tr((.8, -3), (.95, 6), (1.08, 14), (1.3, 4), (1.9, 9), (2.1, 2), (2.35, -4), (3.52, -2), (3.72, -6)),
            turn=tr((1.24, 0), (1.42, -28), (1.7, -14), (1.92, 0), (2.28, 0), (2.42, 18), (2.95, 18), (3.15, 26), (3.52, 0)),
            jaws=tr((1.3, 0), (1.6, 42), (2.02, 42), (2.12, 4), (3.2, 4), (3.5, 36), (3.6, 36), (3.67, 9)),
            belly=tr((.8, 0), (.94, 8), (BUMP, 4), (1.07, -26), (1.26, 8), (1.45, 0), (2.0, 5), (2.3, 0), (3.64, 4), (3.8, -4), (GO + .3, 0)),
            waist=tr((BUMP, 0), (1.07, -16), (1.26, 0), (3.64, 0), (3.8, -9), (GO + .3, -7)),
            wag=tr((1.24, 0), (1.45, 16), (1.85, -5), (2.0, 0), (2.4, -8), (2.9, -8), (3.1, 16), (3.52, 0)),
            heavy=tr((3.62, 0), (3.82, .6)), wide=tr((1.3, 0), (1.5, .1), (1.9, 0)), step=1.1), pat=self.pat2, air=self.air2)
        o = Carrier('small', (0, 0, 0), moves, w)
        o.a.size, o.a.label = .42, 'other'
        x, z, _ = o.path(stop)
        o.start = (0, z0 - z, 0)
        self.o = o

    def pat2(self, t, i, side):
        """The thick end with both; then the near one runs along it to the thin end; both on that; hold."""
        a, now = self.load.a, self.now['cricket_hind_l']
        P = a.pivot
        beat = max(0.0, math.sin(2 * math.pi * (6 * t + .5 * i)))
        k = smooth((t - 1.84 - .05 * i) / .1) * (1 - smooth((t - 2.3) / .1))
        if k > 0:
            still = 1 - smooth((t - 2.06) / .06)
            q = a.world('leg_femur', (P['leg_femur'][0] + .2, P['leg_femur'][1] + .6 + side * 1.0, P['leg_femur'][2]), now)
            return k, [q[0], q[1] + .5 * beat * (1 - still), q[2]]
        k = smooth((t - 2.3) / .1) * (1 - smooth((t - 2.44) / .16)) if i == 1 else 0.0
        if k > 0:                                   # she runs along the thick part with it on her right
            nose, neck = a.world(*self.end, now), a.world(*self.load.front[:2], now)
            u = min(1.0, max(0.0, (self.o.path(t)[1] + 3.6 - nose[2]) / (neck[2] - nose[2])))
            return k, [nose[0] + (neck[0] - nose[0]) * u + .6, nose[1] + (neck[1] - nose[1]) * u + .4 * beat, nose[2] + (neck[2] - nose[2]) * u]
        k = smooth((t - 3.24 - .05 * i) / .12) * (1 - smooth((t - 3.5) / .1))
        if k > 0:                                   # here is the other end
            q = a.world(*self.load.back[:2], now)
            return k, [q[0] + side * .25, q[1] + .1 + .5 * beat, q[2] - .3]
        return None

    def air2(self, t, i, side):
        k = smooth((t - 1.02) / .05) * (1 - smooth((t - 1.78) / .1))
        if k > 0:                                   # up and stiff as it hits her, then to where it came from
            return k, (side * 3.0, 5.6, 6.2)
        k = smooth((t - 3.48 - .04 * i) / .12)
        tap = self.o.going(t) * smooth((t - GO) / .25) * max(0.0, math.sin(2 * math.pi * (self.o.strides(t) + .5 * i)))
        return k, (side * 3.5, 3.0 + .8 * tap, 6.0)

    # --- the leg ---
    def leg(self, t):
        m = self.m
        go, s = m.going(t), 2 * math.pi * m.strides(t)
        x, z, _ = m.path(t)
        alone = 1 - smooth((t - 3.62) / .15)
        knock = tr((BUMP - .02, 0), (BUMP + .06, 7), (1.2, -5), (1.36, 2), (1.5, 0))(t)
        at = [x + .08 * go * math.sin(s - 1), self.y(t) + .05 * go * math.sin(2 * s - .6), z - self.f(t)]
        lift = tr((BUMP, 0), (BUMP + .06, .5), (1.2, 0), (3.62, 0), (3.8, .95), (GO, .7), (GO + .3, .75))(t)
        yaw = self.turn + knock + go * (1.2 + 3.8 * alone) * math.sin(s - 1.6 - 0.0)
        return at, self.load.hang(at, yaw, lift, roll=2.5 * go * math.sin(s - .5), joints={b: (0, 0, r[0][2] + 3 * go * alone * math.sin(s - 2.6)) for b, r in self.OPEN.items()})

    def pose_at(self, t):
        self.now = {}
        a = self.load.a
        neck, self.now['cricket_hind_l'] = self.leg(t)
        place = (a.at, a.yaw, a.lift)
        tail = a.world(*self.load.back[:2], self.now['cricket_hind_l'])
        self.now['small'] = self.m.pose(t, (neck, 1.0))
        self.now['other'] = self.o.pose(t, (tail, smooth((t - 3.52) / .13)))
        a.at, a.yaw, a.lift = place
        return dict(self.now)


def scene():
    s = Scene()
    scene.now = s
    return [s.m.a, s.load.a, s.o.a], s.pose_at, SECONDS


def eye(t):
    m = scene.now.m
    z = m.path(min(t, SECONDS))[1] + tr((0, -5.5), (1.9, -5.5), (3.1, 0), (5, 0))(t)
    r = tr((0, 1.25), (1.0, 1.15), (3.8, 1.1), (4.6, 1.15))(t)
    return [{'from': [24 * r, 9 * r, z - 13 * r], 'to': [.4, 1.0, z], 'fov': 26}, {'from': [-11 * r, 18 * r, z + 17 * r], 'to': [.4, 1, z], 'fov': 26}]
