"""The team: the cricket's belly is too heavy for the medium one alone. A small one takes the other end; they tug against each other, stand, lift it
together and go. A very small one finds no place left, and runs along with one feeler on it.

The carrying is Baby on board's (tools/driver_ants_baby.py: Load, and jaws pinned to what they hold), the counted steps are the dropped grub's Carrier.
From marks['loop0'] to marks['loop1'] it is one whole round of the steady walk: every joint is the same at both ends and all have gone 1.5 s x .20 blocks."""
import math

import _cricket as ck
import driver_ants as da
import driver_ants_baby as bb
import driver_ants_walks as ws
from dropped_grub import Carrier, words

REASON = 'the belly of the cricket is too heavy for the one who has it, and it comes to a stand in the way of the others'
TRUE = ('Seen on driver ants: two carry one piece, both facing the same way with it slung under them, an unusually big one in front who gets it moving and an unusually '
        'small one behind (Dorylus wilverthi: Franks, Sendova-Franks & Anderson 2001; Franks et al. 1999: 39 of 100 pieces go home in teams). Ants stop joining once it runs '
        'at the usual pace, and one who finds too little work left does not join (the same papers): that is the very small one. Borrowed: pulling against each other '
        'at first is told of wood ants (Sudd 1963), the papers say army ants do not. Invented: the tail held as a handle, the feeler laid on it, every timing.')
PLACE = 'stream'
IN = {'medium': 0, 'cricket_belly': 0, 'small': .28, 'tiny': .28}
OUT = {'medium': .20, 'cricket_belly': .20, 'small': .20, 'tiny': .20}
SECONDS = 7.7
V = .20 * da.PER_BLOCK                              # the team's pace, stage units a second
GO, SET = 4.70, .5                                  # they go together; so long until they are at full pace
marks = {'takes the end': 2.0, 'tug': 2.1, 'still': 3.3, 'lifts': 3.7, 'together': GO, 'left behind': 4.2, 'feeler on it': 5.75, 'loop0': 6.0, 'loop1': 7.5}

tr, smooth = bb.track, bb.smooth
U = ck.piece('cricket_belly', 'x').size             # stage units in one of the cricket's own


def bump(t, a, b):
    return math.sin(math.pi * min(1.0, max(0.0, (t - a) / (b - a))))


class Carried(bb.Load):
    """A piece of the cricket: turned as one, single joints on top ({bone: turn}). Baby on board's way of hanging a thing, but it can lie flat too."""

    def __init__(self, actor, front, back):
        self.a, self.front, self.back = actor, front, back

    def hang(self, at, yaw, lift=0.0, roll=0.0, joints=None):
        a = self.a
        a.yaw = yaw

        def put(tilt):
            p = {'piece': ((-tilt, 0, roll), (0, 0, 0), (1, 1, 1)), **{b: (r, (0, 0, 0), (1, 1, 1)) for b, r in (joints or {}).items()}}
            a.at, a.lift = (0.0, 0.0), 0.0
            q = a.world(*self.front[:2], p)
            a.at, a.lift = (at[0] - q[0], at[2] - q[2]), at[1] - q[1]
            return p

        def solve(f, lo, hi):                       # f falls as the tilt grows
            if f(put(lo)) <= 0:
                return lo
            for _ in range(24):
                mid = (lo + hi) / 2
                lo, hi = (mid, hi) if f(put(mid)) > 0 else (lo, mid)
            return lo
        tilt = solve(lambda p: min(q[1] for q in self.corners(p)) - .02, 0.0, 50.0)
        if lift > 0:
            y = a.world(*self.back[:2], put(tilt))[1] + lift
            tilt = solve(lambda p: a.world(*self.back[:2], p)[1] - y, tilt - 25, tilt)
        self.tilt = tilt
        return put(tilt)


def steady(t0, rate, ease=SET):
    """Off at t0 and on for ever, at the team's pace: a move for Carrier."""
    T = SECONDS + 2 - t0
    k = T - ease / 2 - .005
    return (t0, t0 + T, rate * k, (0, -V * k, 0), ease, .01)


class Scene:
    F = 4.05                                        # from the leader's middle ahead to where her jaws hold it

    def __init__(self):
        b = ck.piece('cricket_belly', 'cricket_belly')
        P = b.pivot
        z0 = min(c['origin'][2] for q in b.bones for c in q.get('cubes', []))
        self.root = P['cercus_r']
        self.load = Carried(b, (b.bones[1]['name'], (0, 3.7, z0 + .8), 1.45), ('cercus_r', (self.root[0], self.root[1] + .3, self.root[2] + 1.3), .2))
        self.long = (self.load.back[1][2] - self.load.front[1][2]) * U
        self.leader()
        self.follower()
        self.third()

    # --- the big one in front ---
    def leader(self):
        moves = [(.40, .98, 1, (0, -1.5, 0), .1, .2), (1.26, 1.66, .5, (0, -.55, 0), .1, .15),              # alone: it drags a little, and less
                 (2.24, 2.46, .5, (0, .55, 0), .06, .1), (2.56, 2.88, .5, (0, -.85, 0), .1, .1), (3.06, 3.26, .5, (0, .3, 0), .06, .08),      # the tug
                 (4.14, 4.44, .5, (0, -.95, 0), .1, .1), steady(GO, 4)]
        G = GO
        w = words('medium', dict(
            up=tr((0, 2.6), (.3, 2.1), (.58, 2.85), (1.0, 2.5), (1.24, 2.2), (1.5, 2.6), (1.75, 2.1), (2.14, 2.0), (2.3, 2.3), (2.5, 2.1), (2.75, 2.7), (3.0, 2.5), (3.2, 2.4), (3.62, 2.4), (3.8, 2.3), (4.02, 2.9), (4.3, 2.85), (G, 2.7), (G + .4, 2.72)),
            pitch=tr((0, 6), (.3, 0), (.58, 19), (1.0, 14), (1.24, 5), (1.5, 15), (1.75, 4), (2.14, 3), (2.32, -1), (2.5, 2), (2.75, 15), (3.0, 11), (3.2, 7), (3.6, 8), (4.02, 11), (G, 9), (G + .4, 9)),
            slide=0, chest=0, head=-44, jaws=52,
            waist=tr((0, -10), (.3, -4), (.6, -16), (1.24, -8), (1.5, -16), (1.75, -4), (2.2, -4), (2.32, -14), (2.75, -20), (3.2, -14), (4.0, -20), (G, -19), (G + .4, -19)),
            belly=tr((0, 0), (.6, -4), (1.24, 2), (1.5, -4), (1.75, 7), (2.14, 7), (2.32, -8), (2.75, 0), (3.6, 0), (4.0, -4), (G, 0)),
            yaw=tr((1.24, 0), (1.42, 5), (1.6, -4), (1.75, 0)), roll=tr((.3, 0), (.5, 3), (.75, -3), (1.0, 0), (1.26, 0), (1.42, -4), (1.6, 3), (1.75, 0)),
            heavy=tr((0, 1), (G, 1), (G + .4, .7)), tuck=.3, wide=.08, step=1.25), air=self.air1)
        self.m = Carrier('medium', (0, 0, 0), moves, w)
        # where her jaws have it: how far ahead of her middle, how high
        F = self.F
        self.f = tr((0, F), (.3, F - .35), (.55, F + .5), (.98, F), (1.24, F - .3), (1.48, F + .55), (1.7, F), (2.1, F), (2.3, F - .95), (2.46, F - .6), (2.74, F + .5), (2.95, F + .2), (3.04, F + .2), (3.2, F - .35), (3.5, F - .1),
                    (4.1, F), (4.3, F + .45), (4.5, F), (G, F), (G + .3, F + .1), (G + .6, F))
        self.y = tr((0, 1.95), (.3, 1.78), (.58, 2.95), (.8, 2.75), (1.0, 2.5), (1.24, 1.9), (1.5, 2.75), (1.75, 1.78), (2.14, 1.78), (2.3, 2.05), (2.5, 1.9), (2.75, 2.7), (3.0, 2.4), (3.2, 2.3), (3.62, 2.3), (3.78, 2.15), (4.02, 2.75), (4.25, 2.5), (G, 2.38), (G + .4, 2.42))

    def air1(self, t, i, side):
        """Held out; both go up and stand still when it is torn from behind, and when it suddenly gets light."""
        up = max(bump(t, 2.14, 2.6), smooth((t - 3.2) / .12) * (1 - smooth((t - 4.12) / .25)))
        go = self.m.going(t)
        return 1.0, (side * (3.9 - .8 * up), 3.4 + 2.2 * up + .3 * go * math.sin(2 * math.pi * (self.m.strides(t) + .5 * i)) + .1 * math.sin(5 * t + 2 * i) * (1 - smooth((t - 5) / .4)), 7.0)

    # --- the small one behind ---
    def follower(self):

        self.GAP = 3.15                             # her middle behind her jaws' hold
        x = -1.35                                   # beside the middle: she comes at it a little from the side
        end = lambda t: self.m.path(t)[1] - self.f(t) + self.long  # noqa: E731    where the handle is (z)
        self.arrive = 1.62
        steps = [(2.12, 2.36, .5, (0, .75, 0), .05, .08), (2.6, 2.86, .5, (0, -1.3, 0), .05, .1), (3.0, 3.2, .5, (0, .5, 0), .05, .08),
                 (3.5, 3.76, .5, (0, 0, 0), .08, .08), (4.26, 4.52, .5, (0, -.95, 0), .06, .08), steady(GO, 4)]
        at = end(1.9) + self.GAP
        # after all the pulling she must be just behind it when they go
        short = end(GO) + self.GAP - (at + sum(s[3][1] for s in steps[:-1]))
        steps[3] = (*steps[3][:3], (0, short, 0), *steps[3][4:])
        n, st, v = 10, 6.5 * .45, .28 * da.PER_BLOCK
        T = n * st / v + .14
        w = words('small', dict(
            up=tr((1.5, -.5), (1.72, 0), (1.95, .2), (2.1, 0), (2.3, -.7), (2.5, -.4), (2.75, .6), (3.0, .3), (3.2, -.3), (3.5, -.2), (3.68, -.7), (3.92, 1.2), (4.1, .9), (4.3, .85), (4.55, .9), (GO, .85), (GO + .4, .85)),
            pitch=tr((1.5, 0), (1.62, -4), (1.74, 3), (1.95, 5), (2.12, 4), (2.3, 11), (2.5, 9), (2.75, -3), (3.0, 4), (3.2, 10), (3.5, 7), (3.68, -4), (3.92, 9), (4.2, 7), (GO + .4, 6)),
            head=tr((1.5, -3), (1.7, 4), (1.95, -14), (2.1, -18), (GO, -18)), chest=tr((1.6, -1), (2, 0)),
            jaws=tr((1.7, 0), (1.86, 42), (1.98, 42), (2.05, 12)),
            waist=tr((1.6, 0), (2.1, 0), (2.3, -9), (2.75, -12), (3.2, -8), (3.68, -4), (3.92, -12), (GO, -8)),
            belly=tr((1.55, 0), (1.64, 9), (1.8, 0), (2.12, 0), (2.3, -4), (2.6, -2), (2.75, -8), (3.2, 0), (3.5, 4), (3.68, -6), (3.92, 6), (4.2, 0)),
            yaw=tr((1.5, 0), (1.95, 12), (9, 12)), wag=tr((1.5, 0), (1.95, -5), (9, -5)), tilt=tr((3.3, 0), (3.42, 10), (3.56, 10), (3.7, 0)),
            heavy=tr((2, 0), (2.3, 1), (GO, 1), (GO + .4, .5)), tuck=tr((1.8, 0), (2.0, .1)), wide=tr((2.0, 0), (2.3, .05), (3.5, .05), (GO, .05)), step=tr((0, 1.1), (3, .9), (GO, 1.1))), pat=self.pat2, air=self.air2)
        self.s = Carrier('small', (x, at + n * st, 0), [(self.arrive - T, self.arrive, n, (0, -n * st, 0), .1, .18), *steps], w)

    def pat2(self, t, i, side):
        """Her feelers run into it, and stay."""
        k = smooth((t - 1.42 - .05 * i) / .12) * (1 - smooth((t - 1.86 - .04 * i) / .12))
        if k <= 0:
            return None
        q = self.load.a.world('abdomen_2', (-side * .1 + self.root[0] * (0 if side > 0 else 1.4), self.root[1] + 1.0, self.root[2] - .5), self.now['cricket_belly'])
        return k, [q[0] + side * .2, q[1] + .3 * abs(math.sin(15 * t + i)), q[2]]

    def air2(self, t, i, side):
        k = smooth((t - 1.88 - .05 * i) / .15)
        ask = smooth((t - 3.28) / .1) * (1 - smooth((t - 3.6) / .15))
        go = self.s.going(t) * smooth((t - GO) / .3)
        tap = go * max(0.0, math.sin(2 * math.pi * (self.s.strides(t) + .5 * i)))
        return k, (side * (3.6 - .8 * ask), 3.4 + 1.8 * ask + .7 * tap, 6.0)

    # --- the third ---
    def third(self):
        z = lambda t: self.m.path(t)[1]  # noqa: E731
        k = .36
        st, v = 6.5 * k, .28 * da.PER_BLOCK
        n = 14
        T = n * st / v + .14
        A = 2.55
        z1 = z(A) + 3.6
        moves = [(A - T, A, n, (0, -n * st, 0), .1, .2), (3.36, 3.72, 1.5, (-.3, 1.6, 0), .1, .12)]
        off, there = 4.78, 5.75                     # she runs after them, quicker than they go, and is beside them again
        extra = z1 + 1.6 - z(GO) - 6.35 + V * (off + .06 - GO - SET / 2)
        go = steady(off, 16 / 3, ease=.12)
        moves += [(off, there, extra / V * 16 / 3, (-1.3, -extra, 0), .15, .5), go]
        w = words('small', dict(
            up=tr((A - .1, -.5), (A, -.3), (A + .15, .2), (3.0, .5), (3.2, -.5), (3.4, 0), (3.72, 0), (3.9, .3), (4.15, .3), (4.3, .7), (4.8, .7), (off, -.4), (off + .5, -.2), (5.8, .5)),
            pitch=tr((A - .1, 0), (A + .05, -4), (A + .2, 3), (3.0, 4), (3.16, -4), (3.4, 2), (3.9, 6), (4.3, 11), (4.8, 11), (off, 0), (5.4, 1), (5.8, 7)),
            head=tr((A, -3), (A + .2, 8), (3.0, 8), (4.2, 10), (4.8, 10), (off + .1, -3), (5.8, 12)),
            turn=tr((A, 0), (A + .2, 24), (3.02, 26), (3.16, 12), (3.4, 0), (3.72, 0), (3.92, 22), (4.8, 22), (off + .05, 4), (5.6, -10), (5.9, -10)),
            yaw=tr((A, 0), (A + .2, 10), (3.05, 11), (3.2, 4), (3.5, 0), (3.92, 9), (4.8, 9), (off + .1, 0)),
            jaws=tr((A + .1, 0), (2.9, 40), (3.05, 40), (3.18, 6), (3.7, 6), (3.95, 38), (4.62, 38), (4.8, 0)),
            belly=tr((A - .1, 0), (A, 10), (A + .2, 0), (3.02, 0), (3.16, -12), (3.4, 0), (4.3, 9), (4.8, 9), (off, -3), (5.6, 0)),
            step=1.1), pat=self.pat3)
        self.t = Carrier('small', (4.75, z1 + n * st, 0), moves, w)
        a = self.t.a
        a.size, a.label = k, 'tiny'
        self.t.start = (4.75, z1 + n * st, 0)

    def pat3(self, t, i, side):
        """Along its side for a free spot; then its place in the empty air; at last one feeler laid on the free tail."""
        b = self.load.a
        k = smooth((t - 2.5 - .06 * i) / .12) * (1 - smooth((t - 3.08) / .08))
        if k > 0:
            q = b.world(b.bones[1]['name'], (3.4, 2.6, b.pivot[b.bones[1]['name']][2] + 4.0 + 1.2 * math.sin(9 * t + 2 * i)), self.now['cricket_belly'])
            return k, [q[0] + .1, q[1] + .35 * abs(math.sin(13 * t + 1.6 * i)), q[2]]
        on = smooth((t - 5.45) / .3) if i == 1 else 0.0
        if on > 0:
            return on, b.world('cercus_l', (b.pivot['cercus_l'][0], b.pivot['cercus_l'][1] + .3, b.pivot['cercus_l'][2] + 5.2), self.now['cricket_belly'])
        k = smooth((t - 3.8 - .06 * i) / .15) * (1 - smooth((t - 4.9 - .05 * i) / .15))
        if k > 0:
            return k, self.t.spot(t, 1.0 + side * .35, 1.7 + .12 * math.sin(3 * t + i), 3.6)
        return None

    # --- the belly ---
    def belly(self, t):
        m = self.m
        go = m.going(t)
        q = 2 * math.pi * m.strides(t)
        x, z, _ = m.path(t)
        side = .10 * go * math.sin(q - 1.2) + tr((1.24, 0), (1.42, .35), (1.6, -.3), (1.75, 0))(t)
        at = [x + side, self.y(t) + .05 * go * math.sin(2 * q - .6), z - self.f(t)]
        up = tr((2.1, 0), (2.25, .2), (2.45, .1), (3.0, 0), (3.6, 0), (3.72, -.0), (3.9, 1.05), (4.05, .8), (4.3, .85), (4.45, .6), (4.62, .85), (GO, .8), (GO + .4, .85))(t)
        lag = go * math.sin(q - 2.2)
        # one tail lies along under the small one, who has it by the root; the other sticks out to the side
        held = smooth((t - 1.9) / .2)
        joints = {'cercus_r': (-23 * held, 9 * held, 0), 'cercus_l': (3 * lag - 15 * smooth((t - 5.0) / .5), 20 * smooth((t - 3.7) / .3) + 4 * lag, 0)}
        return at, self.load.hang(at, tr((1.24, 0), (1.42, -3), (1.6, 3), (1.75, 0))(t) + 1.2 * lag, up, roll=1.8 * go * math.sin(q - .4), joints=joints)

    def pose_at(self, t):
        self.now = {}
        a = self.load.a
        neck, self.now['cricket_belly'] = self.belly(t)
        place = (a.at, a.yaw, a.lift)
        tail = a.world(*self.load.back[:2], self.now['cricket_belly'])
        self.neck, self.tail = neck, tail
        self.now['medium'] = self.m.pose(t, (neck, 1.0))
        self.now['small'] = self.s.pose(t, (tail, smooth((t - 1.8) / .2)))
        self.now['tiny'] = self.t.pose(t)
        a.at, a.yaw, a.lift = place
        return dict(self.now)





def scene():
    s = Scene()
    scene.now = s
    return [s.m.a, s.load.a, s.s.a, s.t.a], s.pose_at, SECONDS


def eye(t):
    """The film's own two: beside them and low, on the side of the third one; and from behind on the other side, high."""
    z = tr((0, 0), (1.4, 0), (GO, .2), (GO + .7, -3), (7.6, -V * (7.6 - GO - .25)))(t) if t < 0 else scene.now.m.path(min(t, SECONDS))[1] + tr((0, 0), (2, 1.2), (4.6, 2), (5.6, 2.5))(t)
    r = tr((0, 1.05), (2, .95), (4.7, .95), (5.7, 1.1))(t)
    return [{'from': [24 * r, 9 * r, z - 15 * r], 'to': [.6, 1.3, z], 'fov': 26}, {'from': [-13 * r, 17 * r, z + 19 * r], 'to': [.6, 1, z], 'fov': 26}]
