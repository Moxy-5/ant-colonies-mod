"""The leg goes home: the one it kicked has it under her, a small one has its foot. It kicks once more, all by itself, and the small one
goes flying. Both stand still as stones, feelers up, just as the
locust had stood. Nothing. She gives it one more hard bite, to be sure, the small one comes back for its foot, and on they go.

Built as cricket_leg.py is. From marks['loop0'] to marks['loop1'] it is one whole round of the steady walk: every joint is the same at both ends and both have gone
1 s x .24 blocks."""
import math

import _locust as lo
import driver_ants as da
import driver_ants_baby as bb
from cricket_team import Carried
from dropped_grub import LADEN, Carrier, words

REASON = 'a leg that has been cut off can still twitch, and this one has kicked her before'
TRUE = ('Seen on driver ants: large prey is cut into pieces that can be carried (Gotwald 1974), slung lengthwise under the body, by one or by two who both face the way they go '
        '(Franks, Sendova-Franks & Anderson 2001). True of locusts: a hind leg has its own reflexes and its knee can still move for a while when it is cut off. '
        'Invented: that this one twitches just now, that they freeze as the locust did, the second bite, and every timing.')
PLACE = 'stream'
IN = {'crook': .24, 'locust_hind_r': .24, 'mate': .24}
OUT = dict(IN)
SECONDS = 7.3
V = .24 * da.PER_BLOCK
KICK, KICK2 = 1.70, 1.86                            # it twitches, twice in one go
BITE, BITE2 = 3.06, 3.36                            # she looks after it
LET, DOWN = KICK + .05, KICK + .43                    # the small one is flung off, and lands
BACK, TAKE = 3.56, 4.20                             # she comes back; she has it again
FAR = 10.5
GO = 4.44
SET = .35
marks = {'twitch': KICK, 'dead still': 2.0, 'bites it': BITE, 'on they go': GO, 'loop0': 5.5, 'loop1': 6.5}

tr, smooth = bb.track, bb.smooth
PACE = {'medium': 3.0, 'small': 5.0}                # strides a second at V


def steady(kind, t0, ease=SET):
    T = SECONDS + 2 - t0
    k = T - ease / 2 - .005
    return (t0, t0 + T, PACE[kind] * k, (0, -V * k, 0), ease, .01)


def before(kind, t1, stop=.12):
    """The same walk, from long before to a stand at t1; whole halves of a stride."""
    n = PACE[kind] * 4
    T = n / PACE[kind] + stop / 2 + .005
    return (t1 - T, t1, n, (0, -V * n / PACE[kind], 0), .01, stop)


def hit(t, at, quick=.035, slow=.16):
    return 0.0 if t < at else smooth((t - at) / quick) * math.exp(-max(0.0, t - at - quick) / slow)


class Flung(Carrier):
    """One whose feet leave the ground for a moment: air(t) 0 to 1, arc(t) how high (stage units)."""

    def feet_at(self, t, *a):
        feet = super().feet_at(t, *a)
        n = smooth((t - LET) / .1) * (1 - smooth((t - BACK - .02) / .16))       # she comes down square on her six feet
        if n > .001:
            feet = {k: (x * (1 - n), up, f * (1 - n)) for k, (x, up, f) in feet.items()}
        k, h = fly(t), arc(t) / self.a.size
        if k > .001 or h > .001:
            for leg, (x, up, f) in feet.items():
                w = -1 if leg[0] == 'r' else 1
                feet[leg], self.down[leg] = (x * (1 - k) - .5 * w * k, up * (1 - k) + h + (.7 if leg[1] == '1' else -.1) * k, f * (1 - k) + 1.5 * k), False
        return feet


def fly(t):
    return smooth((t - LET) / .07) * (1 - smooth((t - DOWN + .10) / .10))


def arc(t):
    u = (t - LET) / (DOWN - LET)
    return 0.0 if not 0 < u < 1 else 6.2 * 4 * u * (1 - u)


class Scene:
    F = 4.35                                        # from her middle ahead to where her jaws hold it
    KNEE = -44                                      # opened so far as it is carried

    def __init__(self):
        a = lo.piece('locust_hind_r')
        P = a.pivot
        f, e = P['leg_r3_femur'], P['leg_r3_tarsus']
        self.load = Carried(a, ('leg_r3_femur', (f[0] - 3.3, f[1], f[2] + .7), .45), ('leg_r3_tarsus', (e[0] - 1.6, e[1], e[2] + .1), .17))
        p = self.hang((0, 1.6, 0), 0, 0, .9)
        q = a.world(*self.load.back[:2], p)
        self.turn = math.degrees(math.atan2(q[0], q[2]))                # so that its foot is straight behind
        p = self.hang((0, 1.6, 0), -self.turn, 0, .9)
        q = a.world(*self.load.back[:2], p)
        if abs(q[0]) > .3:
            self.turn = -self.turn
            q = a.world(*self.load.back[:2], self.hang((0, 1.6, 0), -self.turn, 0, .9))
        self.tail = (q[0], q[2])
        self.cast()

    def hang(self, at, yaw, knee, lift, roll=0.0):
        """knee: folded so much more than it is carried."""
        return self.load.hang(at, yaw, lift, roll=roll, joints={b: r[0] for b, r in lo.bend('locust_hind_r', self.KNEE + knee, 8).items()})

    def snap(self, t):
        """The twitch: how much the knee folds and jumps open, degrees."""
        return 9 * hit(t, KICK, .04, .05) - 12 * hit(t, LET, .04, .12) + 8 * hit(t, KICK2 + .06, .05, .10)

    def bite(self, t):
        return hit(t, BITE, .05, .10) + .85 * hit(t, BITE2, .05, .12)

    def cast(self):
        L, K = LADEN['medium'], KICK
        shock = lambda t: .8 * hit(t, K + .02, .09, .16)  # noqa: E731
        stiff = lambda t: smooth((t - K - .02) / .10) * (1 - smooth((t - BITE + .22) / .16))  # noqa: E731
        late = lambda t: smooth((t - K - .02) / .10) * (1 - smooth((t - GO + .10) / .2))  # noqa: E731
        self.stiff, self.late = stiff, late
        w = words('medium', dict(
            up=lambda t: L['up'] + .1 + .5 * shock(t) + .35 * stiff(t) - .55 * self.bite(t) + .25 * tr((BITE - .2, 0), (BITE - .05, 1), (BITE + .02, 0), (9, 0))(t),
            pitch=lambda t: L['pitch'] - 7 * shock(t) - 3 * stiff(t) - 5 * self.bite(t) + 5 * tr((BITE - .2, 0), (BITE - .05, 1), (BITE + .02, 0), (9, 0))(t),
            head=lambda t: L['head'] + 4 * stiff(t) - 6 * self.bite(t) + 7 * tr((BITE - .2, 0), (BITE - .05, 1), (BITE + .02, 0), (9, 0))(t), chest=lambda t: 5 * stiff(t) - 5 * self.bite(t),
            turn=lambda t: 6 * tr((BITE2 + .1, 0), (BITE2 + .16, 1), (BITE2 + .24, -1), (BITE2 + .32, .8), (BITE2 + .42, 0), (9, 0))(t), jaws=lambda t: L['jaws'] + 9 * tr((BITE - .2, 0), (BITE - .05, 1), (BITE + .01, 0), (BITE2 - .1, 0), (BITE2 - .03, .8), (BITE2 + .02, 0), (9, 0))(t) - 5 * self.bite(t),
            waist=lambda t: L['waist'] - 9 * shock(t) + 3 * self.bite(t), belly=lambda t: 9 * stiff(t) - 14 * shock(t) + 7 * self.bite(t), heavy=lambda t: .7 * (1 - stiff(t)), tuck=L['tuck'], wide=.04, step=1.3), air=self.air1)
        self.m = Carrier('medium', (0, 0, 0), [before('medium', K + .10), steady('medium', GO)], w)
        self.m.start = (0, -self.m.path(0)[1], 0)
        self.m.a.label = 'crook'
        w = words('small', dict(
            up=lambda t: .5 + arc(t) / self.s.a.size + .3 * late(t) - 1.5 * hit(t, DOWN - .02, .05, .10), pitch=lambda t: 4 + 30 * hit(t, LET, .10, .16) - 9 * hit(t, DOWN, .05, .10) + 2 * late(t), head=lambda t: -4 + 5 * late(t) + 14 * hit(t, LET, .06, .15),
            chest=lambda t: 5 * late(t), turn=lambda t: 9 * hit(t, DOWN, .05, .12), jaws=tr((LET - .02, 9), (LET + .05, 30), (DOWN, 24), (DOWN + .2, 9), (TAKE - .3, 9), (TAKE - .12, 26), (TAKE, 9), (99, 9)),
            waist=lambda t: -7 - 16 * hit(t, LET, .08, .15), belly=lambda t: 10 * late(t) - 16 * hit(t, LET, .08, .15) + 4 * self.bite(t - .05), roll=lambda t: 13 * hit(t, LET, .10, .14), heavy=lambda t: .6 * (1 - late(t)), step=1.1), air=self.air2)
        self.s = Flung('small', (0, 0, 0), [before('small', K + .02), (LET, DOWN, 1, (0, FAR, 0), .04, .05), (BACK, TAKE - .04, 4, (0, -FAR, 0), .1, .12), steady('small', GO)], w)
        z = -self.F + self.tail[1] + 2.75 + self.m.path(GO)[1]
        self.s.start = (self.tail[0], 0, 0)
        self.s.start = (self.tail[0], z - self.s.path(GO)[1], 0)
        self.s.a.label = 'mate'

    def feel(self, t, i, side, who, high, wide, ahead, still):
        """In the walk they tap by turns, wide of the load; after the twitch they stand up stiff, and only their tips ask."""
        k = still(t)
        tap = who.going(t) * max(0.0, math.sin(2 * math.pi * (who.strides(t) + .5 * i)))
        q = .22 * math.sin(2 * math.pi * 1.6 * t + 2 * i) * smooth((t - 2.5) / .3) * k
        up = who.a.size / .62
        return 1.0, tuple(a + (b - a) * k for a, b in zip((side * wide, high + .6 * tap, ahead), (side * 2.3 * up, 8.4 * up + q, 6.6 * up)))

    def air1(self, t, i, side):
        return self.feel(t, i, side, self.m, 4.2, 5.4, 7.4, self.stiff)

    def air2(self, t, i, side):
        k, (x, y, f) = self.feel(t, i, side, self.s, 3.0, 3.6, 5.6, self.late)
        return k, (x, y + arc(t), f)

    def leg(self, t):
        m = self.m
        go, s = m.going(t), 2 * math.pi * m.strides(t)
        x, z, _ = m.path(t)
        b = self.bite(t)
        at = [x + .10 * go * math.sin(s - 1), LADEN['medium']['y'] + .15 + .06 * go * math.sin(2 * s - .6) + .3 * hit(t, KICK, .03, .1) - .35 * b, z - self.F]
        lift = .75 + 2.1 * hit(t, KICK, .03, .08) + 1.5 * hit(t, KICK2, .03, .08) + .06 * go * math.sin(2 * s - 1) - .75 * (1 - self.has(t))
        return at, self.hang(at, -self.turn + go * 1.4 * math.sin(s - 1.6) + 5 * hit(t, KICK, .03, .08), self.snap(t) + 5 * b, lift, roll=2.0 * go * math.sin(s - .5))

    @staticmethod
    def has(t):
        """How much the small one holds its foot up."""
        return 1 - smooth((t - LET - .10) / .16) * (1 - smooth((t - TAKE - .02) / .16))

    def pose_at(self, t):
        a, out = self.load.a, {}
        neck, out['locust_hind_r'] = self.leg(t)
        place = (a.at, a.yaw, a.lift)
        tail = a.world(*self.load.back[:2], out['locust_hind_r'])
        out['crook'] = lo.crook(self.m.pose(t, (neck, 1.0)))
        out['mate'] = self.s.pose(t, (tail, 1 - smooth((t - LET) / .05) if t < BACK else smooth((t - TAKE + .16) / .14)))
        a.at, a.yaw, a.lift = place
        return out


def scene():
    s = Scene()
    scene.now = s
    return [s.m.a, s.load.a, s.s.a], s.pose_at, SECONDS


def eye(t):
    z = scene.now.m.path(min(t, SECONDS))[1] + 1
    return [{'from': [27, 11, z - 13], 'to': [.4, 1.2, z], 'fov': 30}, {'from': [-9, 25, z + 16], 'to': [.4, 1, z], 'fov': 30}]
