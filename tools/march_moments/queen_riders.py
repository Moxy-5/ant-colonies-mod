"""Two small ones on the queen's back: a captain who sits up and looks out, and a sleeper who slides off her place and climbs back to it.

    actors, pose_at, seconds = scene()      the queen, the captain, the sleeper
    seats()                                 sitting places for more riders: [(bone of the queen, point in that bone's model space, yaw)]
    seated(ant, seat, queen, pose, ...)     the pose of a plain sitting ant there; ant is a Rider('small') or Rider('callow_small', size=da.SIZE['small'])
    python tools/march_moments/queen_riders.py        the checks of its own: the riders' feet on the plates, bodies in the queen

A rider lives on a map of one plate: s, how far down its left side from the ridge, and z, along the queen; both in the queen's units. Her feet
stand on spots of that map, so they go with the plate whatever it does.
"""
import bisect
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import driver_ants as da  # noqa: E402
import driver_ants_queen as dq  # noqa: E402
from driver_ants_nest_moves import tuned  # noqa: E402
from driver_ants_walk import Walk, heading_path, smooth  # noqa: E402

REASON = 'the queen walks, and at every step her belly rocks below the two who ride on it; one step rocks it more than the sleeper can sleep through'
TRUE = ('Riders on a walking queen: written of the American army ants (Eciton), not of driver ants; that a driver ant queen walks in the middle of a dense crowd that runs over her is seen. '
        'Feelers and touch tell them everything: true of all of them. Invented: the captain, the sleeper (a young one, still pale), and the question asked with a feeler.')
PLACE = 'riding'
IN = OUT = {'queen': .1746}                         # her walk, dq.GAIT: one stride a second. After 9 seconds she is in the same step as at 0
SECONDS = 9.0
SMALL = da.SIZE['small'] / da.SIZE['queen']         # a small one's unit in the queen's

# --- the story, in seconds ------------------------------------------------------------------------------------------------
ROCK = 1.35                                         # the big rock of the belly begins
SLIP, CATCH = 1.55, 2.12                            # she slides, asleep; her front feet have hold
TREAD = (2.70, 3.45)
HAUL = 3.45                                         # from here her feet walk by themselves
UP, ROUND, DOWN_ = 4.65, (4.8, 6.0), 6.45          # she is up; turns round; sits
ASK = (6.75, 7.4, 8.0, 8.65)                       # the queen's feeler goes back, touches, leaves, is on the ground again
ANSWER = (7.72, 7.94)
marks = {'slips': SLIP, 'catches': CATCH, 'treads': TREAD[0], 'up again': UP, 'sits': DOWN_, 'the queen asks': ASK[1], 'the captain answers': ANSWER[0]}


class Line:
    """Values over time: soft, and never beyond a key (where it turns round or rests, its slope is 0)."""

    def __init__(self, *keys):
        self.t = [k[0] for k in keys]
        self.v = [k[1] if isinstance(k[1], tuple) else (k[1],) for k in keys]
        self.one = not isinstance(keys[0][1], tuple)
        n = len(keys)
        self.m = [[0.0] * len(self.v[0]) for _ in keys]
        for j in range(1, n - 1):
            for i in range(len(self.v[0])):
                a = (self.v[j][i] - self.v[j - 1][i]) / (self.t[j] - self.t[j - 1])
                b = (self.v[j + 1][i] - self.v[j][i]) / (self.t[j + 1] - self.t[j])
                self.m[j][i] = 2 * a * b / (a + b) if a * b > 0 else 0.0

    def __call__(self, t):
        T, V, M = self.t, self.v, self.m
        if t <= T[0] or t >= T[-1]:
            out = V[0] if t <= T[0] else V[-1]
        else:
            i = bisect.bisect_right(T, t)
            h = T[i] - T[i - 1]
            u = (t - T[i - 1]) / h
            a, b, c, d = 2 * u ** 3 - 3 * u * u + 1, (u ** 3 - 2 * u * u + u) * h, 3 * u * u - 2 * u ** 3, (u ** 3 - u * u) * h
            out = tuple(a * p + b * m + c * q + d * n for p, m, q, n in zip(V[i - 1], M[i - 1], V[i], M[i]))
        return out[0] if self.one else out


# --- the queen's back -----------------------------------------------------------------------------------------------------
class Back:
    """The skin of the queen's plates, in each bone's model space."""

    def __init__(self, queen):
        self.cubes = {}
        for b in queen.data()['bones']:
            boxes = []
            for c in b['cubes']:
                q = c['c']
                ax = [da.sub(q[i], q[0]) for i in (4, 2, 1)]
                n = [math.sqrt(sum(v * v for v in a)) or 1e-9 for a in ax]
                boxes.append((q[0], [[v / l for v in a] for a, l in zip(ax, n)], n))
            self.cubes[b['name']] = boxes

    def ray(self, bone, o, d, first):
        """Where a ray from o along d meets the plate: the first skin it comes to, or the last it leaves."""
        best = None
        for corner, ax, n in self.cubes[bone]:
            lo, hi, r = -1e9, 1e9, da.sub(o, corner)
            for a, l in zip(ax, n):
                p, v = sum(x * y for x, y in zip(r, a)), sum(x * y for x, y in zip(d, a))
                if abs(v) < 1e-9:
                    if not 0 <= p <= l:
                        lo, hi = 1, 0
                        break
                    continue
                u0, u1 = sorted((-p / v, (l - p) / v))
                lo, hi = max(lo, u0), min(hi, u1)
            if lo <= hi:
                k = lo if first else hi
                best = k if best is None else min(best, k) if first else max(best, k)
        return best

    def spot(self, bone, s, z, h=0.0):
        """The place s down the left side at z, h above the skin; and the way up there."""
        if bone == 'thorax':                        # her shoulders are flat enough
            k = self.ray(bone, (s, 12.0, z), (0, -1, 0), True)
            return (s, (12.0 - k if k is not None else 4.3) + h, z), (0.0, 1.0, 0.0)
        y0, r = MIDDLE[bone]
        a = s / r
        n = (math.sin(a), math.cos(a), 0.0)
        k = self.ray(bone, (0.0, y0, z), n, False)
        k = (r if k is None else k) + h
        return (n[0] * k, y0 + n[1] * k, z), n

    def above(self, bone, q):
        """How high a place in the bone's space is over the skin (below 0: in the plate)."""
        x, y, z = q
        if bone == 'thorax':
            k = self.ray(bone, (x, 12.0, z), (0, -1, 0), True)
            return 1.0 if k is None else y - 12.0 + k
        y0 = MIDDLE[bone][0]
        h = math.hypot(x, y - y0) or 1e-6
        k = self.ray(bone, (0.0, y0, z), (x / h, (y - y0) / h, 0.0), False)
        return 1.0 if k is None else h - k

    def lies(self, bone, s, z):
        """How far from the plate's middle line a body lies that rests across it at s (softened between the edges)."""
        y0, r = MIDDLE[bone]
        a, most = s / r, []
        for i in range(-9, 10):
            b = a + i * .1 / r * 1.1
            k = self.ray(bone, (0.0, y0, z), (math.sin(b), math.cos(b), 0.0), False) or r
            most.append(k * math.cos(b - a))
        m = max(most)
        return m + .05 * math.log(sum(math.exp((v - m) / .05) for v in most) / 4)


MIDDLE = {'gaster_1': (3.38, 2.6), 'gaster_2': (3.35, 3.05), 'gaster_3': (3.19, 3.2), 'gaster_4': (2.98, 2.85), 'gaster_5': (2.69, 2.2)}     # a plate's middle line, and how thick it is


def round_y(a):
    c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
    return [[c, 0, s], [0, 1, 0], [-s, 0, c]]


class Rider(da.Ant):
    """A small one on a plate. A foot is told a place in the plate's own space."""
    SOLE = .17                                      # the middle of a foot's end is this far above what it stands on (her units)
    TOE = 1.0                                       # how long the foot's last piece is

    def ride(self, queen, qp, bone, at, top, face, feet, skin=None, **words):
        """at: the place under her middle, top: the way up there (both in the bone's space), face: where she faces on the plate, + to her right."""
        left = (top[1], -top[0], 0.0)
        R = da.mul(dq.turned(queen, bone, qp), da.mul(da.tr([left, top, (0, 0, 1)]), round_y(face)))
        O = queen.world(bone, at, qp)
        self.yaw, self.at, self.lift = queen.yaw + face, (O[0], O[2]), O[1]
        want = {}
        for k, q in feet.items():
            v = [c / self.size for c in da.app(da.tr(R), da.sub(queen.world(bone, q, qp), O))]
            want[k] = (v[0] - self.tip[k][0], v[1] - self.tip[k][1] + self.SOLE, self.tip[k][2] - v[2])
        self.want = {k: queen.world(bone, q, qp) for k, q in feet.items()}
        p = self.pose(feet=want, **words)
        if skin:                                    # the toes lie on the skin, whichever way it slopes there
            toes = {}
            for k in da.LEGS:
                name, g = f'leg_{da.SIDE[k[0]]}{k[1]}_foot', want[k]
                q = [a + b for a, b in zip(self.tip[k], (g[0], g[1], -g[2]))]
                back = 1 if k[1] == '3' else -1      # the hind feet point backwards
                e = self.model.world(name, (self.tip[k][0], self.tip[k][1], self.tip[k][2] + back * self.TOE), p)
                w = [c * self.size / queen.size for c in e]
                w = da.app(da.mul(da.tr([left, top, (0, 0, 1)]), round_y(face)), w)
                h0 = skin.above(bone, feet[k]) + self.SOLE * SMALL
                h1 = skin.above(bone, [a + b for a, b in zip(at, w)])
                toes[k] = -back * smooth((.18 - h0) / .15) * max(-50.0, min(50.0, math.degrees(math.atan2((h1 - h0) / SMALL, math.dist(q, e)))))
            p = self.pose(feet=want, toes=toes, **words)
        M = da.mul(da.tr(round_y(self.yaw)), R)     # all of her is turned with the plate, in her body's bone
        r, d, one = p['body']
        piv = self.pivot['body']
        p['body'] = (da.euler(da.mul(M, da.rot(r))), tuple(a - b for a, b in zip(da.app(M, [a + b for a, b in zip(piv, d)]), piv)), one)
        return p


def on_map(state, left, ahead):
    """A place beside her (her units) on the map: state = (s, z, yaw)."""
    s, z, a = state[0], state[1], math.radians(state[2])
    x, f = left * SMALL, ahead * SMALL
    return s + x * math.cos(a) - f * math.sin(a), z - x * math.sin(a) - f * math.cos(a)


def bent(p, ant, s, one, two):
    """Sets a feeler: each half (up, outwards), degrees."""
    w = 1 if s == 'l' else -1
    for n, (u, o) in ((1, one), (2, two)):
        p[f'antenna_{da.SIDE[s]}_{n}'] = ((-u, -w * o, 0), (0, 0, 0), (1, 1, 1))


# --- the queen --------------------------------------------------------------------------------------------------------------
MEET = (.5, 5.45, -10.78)                          # where the two feelers meet, in the space of her shoulders


class Bearer(dq.QueenWalk):
    """Her walk; one big rock of the belly; and her left feeler, which goes back over her head to ask."""
    asks = Line((ASK[0], 0.0), (ASK[1], 1.0), (ASK[2], 1.0), (ASK[3], 0.0))

    def __init__(self, ant, path, pace, seconds):
        super().__init__(ant, path, pace, seconds)
        self.acts.append(self.rock)

    def rock(self, t, spine, swell):
        for j in range(7):
            swell[j] = 1.0                          # the march plays turns and places, no swelling
            u = t - ROCK - .07 * j                  # each plate a moment later than the one before
            if j and u > 0:                         # left side down, back up a little too far, and still
                k = math.sin(2 * math.pi * u / 1.05) * math.exp(-2.1 * u) * smooth(u / .12) * smooth((3.4 - u) / 1.0)
                spine[j][2] += (4.6 if j < 4 else 1.6) * k
                spine[j][1] += (-1.6 if j < 4 else 1.4) * k
        k = max(0.0, self.asks(t))
        h = self.a.more['head']
        self.a.more['head'] = (h[0] + 23 * k, h[1] + 9 * k, h[2])
        self.k = k

    def _reach(self, p, s, goal, lead):
        if s == 'l' and self.k > 0:
            to = self.a.model.world('thorax', MEET, p)
            over = (4.3, 5.4, -13.6)                # round the outside of her own head
            u, v = self.k, 1 - self.k
            goal = (goal[0], goal[1] + .26, goal[2])
            goal = tuple(v * v * a + 2 * u * v * b + u * u * c for a, b, c in zip(goal, over, to))
            return self.reach(p, goal, smooth((self.k - .1) / .3))
        super()._reach(p, s, goal, lead)

    def reach(self, p, goal, k):
        """QueenWalk's own way of placing a feeler's tip, but on the way round her head the elbow goes ahead of it (or it would flip over)."""
        a, one, two = self.a, f'antenna_{da.SIDE["l"]}_1', f'antenna_{da.SIDE["l"]}_2'
        root, knee0, tip0 = a.pivot[one], a.pivot[two], self.tip['l'][1]
        R = a._turn('head', p)
        to = da.app(da.tr(R), da.sub(goal, a.model.world('head', (0, 0, 0), p)))
        a0, b0 = da.sub(knee0, root), da.sub(tip0, knee0)
        knee, tip, _ = dq.mk.two_bone(root, dq.mk.vlen(a0), dq.mk.vlen(b0), to, dq.mix((.9, .75, -.1), (.35, .6, -1.0), k), reach=.99)
        n0, n1 = da.cross(a0, b0), da.cross(da.sub(knee, root), da.sub(tip, knee))
        r1 = da.mul(da.frame(da.sub(knee, root), n1), da.tr(da.frame(a0, n0)))
        r2 = da.mul(da.frame(da.sub(tip, knee), n1), da.tr(da.frame(b0, n0)))
        p[one], p[two] = (da.euler(r1), (0, 0, 0), (1, 1, 1)), (da.euler(da.mul(da.tr(r1), r2)), (0, 0, 0), (1, 1, 1))


# --- the captain ------------------------------------------------------------------------------------------------------------
class Captain:
    """She sits up on the queen's shoulders, front feet at the edge, and sways like one on a camel."""
    AT = (.12, -9.2)

    def __init__(self, queen, back):
        self.q, self.a, self.skin = queen, Rider('small', label='captain'), back
        z = self.AT[1]
        self.feet = {k: back.spot('thorax', *on_map((*self.AT, 0.0), self.a.tip[k][0] * n[0], -self.a.tip[k][2] * n[1]))[0]
                     for k, n in {'l1': (.62, 1.0), 'r1': (.62, 1.0), 'l2': (.8, 1.0), 'r2': (.8, 1.0), 'l3': (.8, .95), 'r3': (.8, .95)}.items()}
        self.at = back.spot('thorax', self.AT[0], z)[0]
        # what she does besides: she feels the bump behind her and turns an ear to it; she bends down to the queen's feeler
        self.hark = Line((2.2, 0.0), (2.5, 1.0), (3.0, 1.0), (3.45, 0.0))
        self.bow = Line((ASK[1] - .25, 0.0), (ASK[1] + .12, .72), (ANSWER[0], 1.0), (ANSWER[1] + .06, 1.0), (ANSWER[1] + .38, 0.0))
        self.proud = Line((ANSWER[1] + .12, 0.0), (ANSWER[1] + .42, 1.0), (SECONDS, 0.0))
        self.tap = Line((ASK[1] + .05, 0.0), (ANSWER[0] - .07, .55), (ANSWER[0], 1.0), (ANSWER[0] + .04, 1.0), (ANSWER[0] + .12, .45), (ANSWER[1], 1.0), (ANSWER[1] + .05, 1.0), (ANSWER[1] + .3, 0.0))

    def pose(self, t, qp):
        step = lambda late, k=1: math.sin(2 * math.pi * k * (t - late) - .58 * math.pi)  # noqa: E731    the queen's step, felt so much later
        hark, bow, proud = self.hark(t), self.bow(t), self.proud(t)
        calm = 1 - .6 * bow
        kw = dict(up=1.15 - .55 * bow + .16 * step(.10, 2) * calm + .15 * proud, slide=(.75 * step(.16) * calm, .55 * bow),
                  pitch=25 - 17 * bow + 2.2 * step(.14, 2) * calm + 4 * proud, roll=-8.5 * step(.16) * calm, yaw=2.5 * step(.2) * calm + 5 * hark,
                  chest=(7 - 9 * bow + 2 * proud, 0, 0), head=(-15 - 9 * bow + 2.6 * step(.24, 2) * calm + 7 * proud, 16 * hark + 5 * math.sin(2 * math.pi * t / 4.5 + .6) * (1 - hark) * calm, 3.8 * step(.3) * calm),
                  waist=(-7, -2.5 * step(.28), 0), belly=(-8 + 2.5 * step(.3, 2), -5 * step(.33), 0), jaws=3)
        p = self.a.ride(self.q, qp, 'thorax', self.at, (0.0, 1.0, 0.0), 0.0, self.feet, self.skin, **kw)
        # feelers high, by turns a little to and fro; the tips are the last to feel a step
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            slow = math.sin(2 * math.pi * t / 2.25 + 2.2 * i)
            one = (44 + 7 * slow + 4 * step(.3, 2) - 12 * bow, -6 + 5 * w * step(.3) + 6 * slow)
            two = (26 + 9 * math.sin(2 * math.pi * t / 2.25 + 2.2 * i - .9) + 7 * step(.42, 2), 4 + 9 * w * step(.42))
            if s == 'l':
                one = (one[0] - 14 * hark, one[1] + 62 * hark)
            bent(p, self.a, s, one, two)
        k = self.tap(t)
        if k > 0:                                   # her own tip comes down on the queen's
            to = self.q.world('thorax', (MEET[0] + .1 + .3 * (1 - k), MEET[1] + .12 + 1.5 * (1 - k), MEET[2] + .14 + .3 * (1 - k)), qp)
            q = {b: p[b] for b in p if 'antenna' in b}
            tuned(self.a, p, 'l', to, 16)
            u = smooth(k / .45)
            for b in q:
                p[b] = (tuple(x + (y - x) * u for x, y in zip(q[b][0], p[b][0])), *p[b][1:])
        return p


# --- the sleeper -------------------------------------------------------------------------------------------------------------
class Sleeper:
    BONE, Z = 'gaster_3', 5.15
    HOLD = {'l1': (3.5, Z - .62), 'r1': (3.38, Z + .66)}                    # where her front feet catch
    TRIPOD = {'l1': 0, 'r2': 0, 'l3': 0, 'r1': .5, 'l2': .5, 'r3': .5}
    FOLD = {1: (-1.0, -1.1), 2: (-1.6, .2), 3: (-1.1, -.9)}                    # her feet drawn in under her: (outwards, ahead)

    def __init__(self, queen, back):
        self.q, self.a, self.skin = queen, Rider('callow_small', label='sleeper', size=da.SIZE['small']), back
        z = self.Z
        self.s = Line((SLIP - .12, .28), (SLIP + .30, .85), (CATCH, 4.15), (CATCH + .07, 4.52), (CATCH + .24, 4.30), (CATCH + .4, 4.38), (TREAD[0], 4.42), (TREAD[0] + .3, 4.22), (TREAD[0] + .46, 4.40), (HAUL - .06, 4.25),
                      (HAUL + .02, 4.27), (HAUL + .14, 4.2), (HAUL + .36, 3.35), (HAUL + .50, 3.5), (HAUL + .80, 1.95), (HAUL + .90, 1.85), (UP, .22), (ROUND[0], .28), (ROUND[1], .28))
        self.z = Line((SLIP, z), (CATCH, z + .08), (HAUL, z + .06), (UP, z))
        self.yaw = Line((SLIP - .05, 38.0), (SLIP + .30, 50.0), (CATCH + .02, 96.0), (CATCH + .22, 80.0), (CATCH + .42, 93.0), (CATCH + .58, 88.0), (HAUL, 90.0), (UP, 86.0), (ROUND[0], 84.0), (ROUND[1], 398.0))
        self.fold = Line((SLIP, 1.0), (CATCH, 0.0), (ROUND[1] - .1, 0.0), (ROUND[1] + .25, 1.0))
        self.beat = Line((HAUL, 0.0), (HAUL + .15, .6), (HAUL + .36, 1.7), (HAUL + .50, 2.0), (HAUL + .80, 3.7), (HAUL + .90, 4.0), (UP, 6.0), (ROUND[0], 6.0), (ROUND[0] + .2, 6.9), (ROUND[1] - .1, 12.0), (ROUND[1] + .28, 13.0))
        L = Line
        self.words = {
            'up': L((SLIP, -.85), (SLIP + .3, -.65), (CATCH, -.6), (CATCH + .08, -.9), (CATCH + .3, -.7), (HAUL, -.7), (HAUL + .3, .15), (HAUL + .66, .35), (UP, .15), (ROUND[0], .1), (ROUND[1], .15), (ROUND[1] + .12, .35), (DOWN_, -1.32), (DOWN_ + .16, -1.1), (DOWN_ + .4, -1.22)),
            'pitch': L((SLIP, 2.0), (SLIP + .3, 5.0), (CATCH, 2.0), (CATCH + .1, -4.0), (CATCH + .35, 3.0), (HAUL, 3.0), (HAUL + .24, 9.0), (HAUL + .4, 3.0), (HAUL + .66, 10.0), (UP - .05, -4.0), (UP + .12, 1.0), (ROUND[1] + .12, 2.0), (ROUND[1] + .3, 9.0), (DOWN_, 2.0)),
            'head': L((SLIP, (-9.0, 0.0, 9.0)), (SLIP + .34, (-7.0, 0.0, 11.0)), (CATCH, (24.0, 0.0, 0.0)), (CATCH + .2, (14.0, 0.0, 0.0)), (TREAD[0], (16.0, 0.0, 0.0)), (TREAD[0] + .3, (2.0, -9.0, -6.0)), (HAUL - .1, (6.0, 6.0, 4.0)), (HAUL + .24, (20.0, 0.0, 0.0)), (HAUL + .4, (6.0, 0.0, 0.0)),
                      (HAUL + .66, (18.0, 0.0, 0.0)), (UP, (-6.0, 0.0, 0.0)), (ROUND[0], (-10.0, -10.0, 0.0)), (ROUND[0] + .3, (-10.0, -20.0, 0.0)), (ROUND[1] - .2, (-10.0, -18.0, 0.0)), (ROUND[1] + .15, (-4.0, 0.0, 0.0)), (DOWN_, (-15.0, 0.0, 4.0)), (DOWN_ + .45, (-10.0, 0.0, 10.0))),
            'chest': L((SLIP, (0.0, 0.0, 0.0)), (CATCH, (8.0, 0.0, 0.0)), (HAUL, (4.0, 0.0, 0.0)), (UP, (-2.0, 0.0, 0.0)), (ROUND[0] + .3, (-2.0, -9.0, 0.0)), (ROUND[1] - .15, (-2.0, -9.0, 0.0)), (DOWN_, (0.0, 0.0, 0.0))),
            'waist': L((SLIP, (2.0, 0.0, 0.0)), (CATCH, (-10.0, 0.0, 0.0)), (CATCH + .1, (14.0, 7.0, 0.0)), (CATCH + .3, (6.0, -7.0, 0.0)), (CATCH + .5, (9.0, 2.0, 0.0)), (TREAD[0], (9.0, 0.0, 0.0)), (HAUL, (6.0, 0.0, 0.0)), (HAUL + .3, (6.0, 0.0, 0.0)), (UP - .1, (2.0, 0.0, 0.0)), (UP + .1, (-4.0, 0.0, 0.0)),
                       (ROUND[0] + .3, (-2.0, 12.0, 0.0)), (ROUND[1] - .1, (-2.0, 12.0, 0.0)), (ROUND[1] + .12, (-9.0, -4.0, 0.0)), (DOWN_ + .04, (2.0, 3.0, 0.0)), (DOWN_ + .2, (0.0, -3.0, 0.0)), (DOWN_ + .4, (1.0, 0.0, 0.0))),
            'belly': L((SLIP, (2.0, 0.0, 0.0)), (CATCH, (-14.0, 0.0, 0.0)), (CATCH + .13, (20.0, 10.0, 0.0)), (CATCH + .34, (8.0, -9.0, 0.0)), (CATCH + .55, (13.0, 3.0, 0.0)), (HAUL, (8.0, 0.0, 0.0)), (HAUL + .35, (3.0, 0.0, 0.0)), (UP, (3.0, 0.0, 0.0)), (UP + .16, (-4.0, 0.0, 0.0)),
                       (ROUND[0] + .35, (0.0, 14.0, 0.0)), (ROUND[1] - .05, (0.0, 14.0, 0.0)), (ROUND[1] + .16, (-12.0, -6.0, 0.0)), (DOWN_ + .08, (2.0, 5.0, 0.0)), (DOWN_ + .24, (0.0, -4.0, 0.0)), (DOWN_ + .45, (2.0, 0.0, 0.0))),
            'jaws': L((SLIP + .3, 0.0), (CATCH, 20.0), (CATCH + .4, 9.0), (UP, 3.0), (DOWN_, 0.0))}
        # feelers: (up, outwards) of the near halves and of the tips
        low, wide = (-6.0, 42.0, 0.0, 34.0), (38.0, 26.0, 22.0, 20.0)
        self.feel = {s: L((SLIP + .3, low), (CATCH - .02, (50.0, 8.0, 40.0, 0.0)), (CATCH + .14, wide), (TREAD[0], wide), (HAUL, (10.0, 22.0, -14.0, 4.0)), (HAUL + .3 + d, (30.0, 10.0, 4.0, 0.0)), (UP, (6.0, 6.0, -14.0, 0.0)),
                          (UP + .16 + d, (0.0, 12.0, -18.0, 6.0)), (ROUND[0] + .2 + d, (12.0, 14.0, -8.0, 6.0)), (ROUND[1] - .1, (6.0, 14.0, -14.0, 4.0)), (ROUND[1] + .2 + d, (24.0, 22.0, 10.0, 10.0)), (DOWN_ + .12 + 2 * d, low)) for s, d in (('l', 0.0), ('r', .08))}
        self.free = Line((SLIP + .28, 0.0), (CATCH - .04, 1.0), (CATCH + .22, 1.0), (CATCH + .42, 0.0))       # legs in the air
        self.pre = {k: self.before(k, HAUL) for k in da.LEGS}

    def state(self, t):
        return self.s(t), self.z(t), self.yaw(t)

    def home(self, k, t, state=None):
        w, (o, f), n = 1 if k[0] == 'l' else -1, self.FOLD[int(k[1])], self.fold(t)
        x, a = self.a.tip[k][0] + w * o * n, -self.a.tip[k][2] + f * n
        return on_map(state or self.state(t), x * (1 - .12 * (1 - n)), a)

    def before(self, k, t):
        """A foot until she climbs: (s, z, how high over the skin)."""
        if t < SLIP - .12:
            return (*self.home(k, t), 0.0)
        go, side = self.home(k, t), 1 if k[0] == 'l' else -1
        if k[1] == '1':                             # the front ones drag along, then reach up and have hold
            c = smooth((t - CATCH + .16 - (.05 if k == 'r1' else 0)) / .16)
            return (*dq.mix(go, self.HOLD[k], c), .5 * math.sin(math.pi * c))
        fly = self.free(t)
        if k[1] == '2':
            stay = (4.2, self.Z - side * .95)
            c = smooth((t - CATCH - .2 - .05 * side) / .16)
            return (*dq.mix((go[0] + .15 * fly, go[1] - side * .25 * fly), stay, c), .38 * fly * (1 - c))
        # the hind ones: thrown out, hanging, then they run against the smooth plate and slip off it
        s = self.s(t)
        hang = (s + 1.14 + .06 * fly, self.Z - side * (.55 + .25 * fly))
        w = smooth((t - TREAD[0]) / .08)
        out = (*dq.mix(go, hang, smooth((t - CATCH + .1) / .2)), .30 * fly + .12 * (1 - fly) * smooth((t - CATCH) / .2) * (1 - w))
        if w:
            n = 4.6 * (min(t, HAUL) - TREAD[0]) + .35 * math.sin(2 * math.pi * (t - TREAD[0]) / .39) + (.5 if side < 0 else 0)
            end = smooth((t - HAUL + .16) / .14)
            u = n % 1
            if u < .55:                             # down it goes along the plate
                a, h = .45 + .85 * smooth(u / .55), 0.0
            else:
                v = (u - .55) / .45
                a, h = 1.30 - .85 * smooth(v), .34 * math.sin(math.pi * v)
            tread = (s + a, self.Z - side * .72, h)
            out = tuple(x + (y - x) * w for x, y in zip(out, tread))
            out = tuple(x + (y - x) * end for x, y in zip(out, (5.15 + .1 * side, self.Z - side * .66, 0.0)))
        return out

    def when(self, n):
        a, b = HAUL, ROUND[1] + .28
        for _ in range(26):
            m = (a + b) / 2
            a, b = (m, b) if self.beat(m) < n else (a, m)
        return b

    def spot(self, k, n):
        if n <= 0:
            return self.pre[k][:2]
        t = self.when(n + .25 - self.TRIPOD[k])
        st = self.state(t)
        if t < UP - .05 and k[1] != '2':            # climbing, her feet are closer under her
            x, a = self.a.tip[k][0] * .72, -self.a.tip[k][2] + (-.5 if k[1] == '1' else 1.7)
            return on_map(st, x, a)
        return self.home(k, ROUND[1] + .3 if n >= 12.5 else t, st)

    def foot(self, k, t):
        if t < HAUL:
            return self.before(k, t)
        n = self.beat(t) + self.TRIPOD[k]
        i = math.floor(n)
        u = n - i
        here = self.spot(k, i)
        if u <= .5:
            return (*here, 0.0)
        v = (u - .5) / .5
        return (*dq.mix(here, self.spot(k, i + 1), smooth(v)), (.34 if t < UP else .2) * math.sin(math.pi * v))

    def pose(self, t, qp):
        s, z, yaw = self.state(t)
        at, up = self.skin.spot(self.BONE, s, z)
        y0 = MIDDLE[self.BONE][0]
        lie = self.skin.lies(self.BONE, s, z) - .05
        at = (up[0] * lie, y0 + up[1] * lie, z)     # her middle lies on whatever sticks out most below her: the plate has eight sides and edges
        feet = {k: self.skin.spot(self.BONE, *self.foot(k, t))[0] for k in da.LEGS}
        kw = {k: f(t) for k, f in self.words.items()}
        # asleep she is only a weight on the plate: what it does, her body does a moment later, and her head later still
        sleep = 1 - smooth((t - CATCH + .2) / .1) + smooth((t - DOWN_) / .3)
        rock = lambda late, k=1: math.sin(2 * math.pi * k * (t - late) - .58 * math.pi)  # noqa: E731
        breath = math.sin(2 * math.pi * t / 2.25)
        kw['roll'] = -2.6 * sleep * rock(.42)
        kw['up'] += .06 * sleep * breath
        kw['head'] = (kw['head'][0] + 1.6 * sleep * rock(.5, 2), kw['head'][1] + 5 * sleep * rock(.52), kw['head'][2] - 4 * sleep * rock(.55))
        kw['belly'] = (kw['belly'][0] + 2.5 * sleep * math.sin(2 * math.pi * t / 2.25 - .8), kw['belly'][1] + 4 * sleep * rock(.5), 0)
        hang = smooth((t - CATCH - .1) / .1) * smooth((HAUL + .1 - t) / .15)
        run = smooth((t - TREAD[0]) / .1) * hang
        kick = math.sin(2 * math.pi * 4.6 * (t - TREAD[0]))
        kw['yaw'] = 3.2 * run * kick
        kw['belly'] = (kw['belly'][0], kw['belly'][1] - 7 * run * kick, 0)
        p = self.a.ride(self.q, qp, self.BONE, at, up, yaw, feet, self.skin, **kw)
        for i, w in enumerate('lr'):
            a, b, c, d = self.feel[w](t)
            quick = (1 - sleep) * smooth((t - UP) / .1) * smooth((DOWN_ - .2 - t) / .2)
            a += 9 * quick * math.sin(2 * math.pi * 3.1 * t + 2.4 * i) + 3 * hang * math.sin(2 * math.pi * 6 * t + i)
            c += 12 * quick * math.sin(2 * math.pi * 3.1 * t + 2.4 * i - .8) + 5 * hang * math.sin(2 * math.pi * 6 * t + i - .8)
            bent(p, self.a, w, (a, b), (c, d))
        return p


# --- all of it -----------------------------------------------------------------------------------------------------------------
def scene():
    queen = dq.Queen('queen')
    always = lambda t: 1.0  # noqa: E731
    walk = Bearer(queen, heading_path(lambda t: 0.0, Walk.speed(queen, **dq.GAIT), t1=SECONDS + 3, pace=always), always, SECONDS + 1)
    back = Back(queen)
    captain, sleeper = Captain(queen, back), Sleeper(queen, back)

    def pose_at(t):
        qp = walk.pose(t)
        return {'queen': qp, 'captain': captain.pose(t, qp), 'sleeper': sleeper.pose(t, qp)}
    pose_at.parts = (walk, captain, sleeper)
    return [queen, captain.a, sleeper.a], pose_at, SECONDS


def eye(t):
    """Two cameras for the trial films, going with her: all of her, and close to whoever has her moment."""
    z = -t * 10.0
    k = smooth((t - ASK[0] - .05) / .5)
    a, b = dq.mix((50, 25, -10), (31, 24, -47), k), dq.mix((3.5, 12.5, 13), (2, 12.5, -25.5), k)
    return [{'from': [q[0], q[1], q[2] + z], 'to': [p[0], p[1], p[2] + z], 'fov': f} for q, p, f in (((84, 40, -60), (0, 7, 1), 29), (a, b, 20))]


# --- more riders ------------------------------------------------------------------------------------------------------------------
SEATS = (('gaster_2', .35, 1.1, -24.0), ('gaster_4', -.45, 9.1, 28.0), ('gaster_5', .15, 12.9, 172.0), ('gaster_1', -.3, -2.3, 12.0))


def seats():
    """Good places for a small one to sit all the way, best first: (bone, point on its skin in that bone's model space, yaw: + to the queen's right). None is in the way of the two above."""
    back = Back(da.Body('queen'))
    return [(bone, tuple(round(v, 3) for v in back.spot(bone, s, z)[0]), yaw) for bone, s, z, yaw in SEATS]


def seated(ant, seat, queen, pose, **words):
    """The pose of a plain sitting small one (a Rider) on a seat, in the queen's pose; it also puts her there."""
    back = queen.__dict__.setdefault('_back', None) or Back(queen)
    queen._back = back
    bone, (x, y, z), yaw = seat
    y0, r = MIDDLE[bone]
    s = math.atan2(x, y - y0) * r
    at, up = back.spot(bone, s, z)
    feet = {}
    for k in da.LEGS:
        w, (o, f) = 1 if k[0] == 'l' else -1, Sleeper.FOLD[int(k[1])]
        feet[k] = back.spot(bone, *on_map((s, z, yaw), ant.tip[k][0] + w * o, -ant.tip[k][2] + f))[0]
    p = ant.ride(queen, pose, bone, at, up, yaw, feet, back, **{**dict(up=-.7, pitch=3, head=(-4, 0, 0), waist=(4, 0, 0), belly=(6, 0, 0)), **words})
    for s_, one, two in (('l', (4, 12), (-20, 8)), ('r', (-4, 18), (-26, 12))):
        bent(p, ant, s_, one, two)
    return p


def check(fps=30):
    import driver_ants_walks as ws
    actors, pose_at, seconds = scene()
    queen, *riders = actors
    bones = {a.label: a.data()['bones'] for a in actors}
    far, miss, deep, slide, was, skin, table = {}, {}, {}, {}, {}, {}, {}
    for i in range(round(seconds * fps) + 1):
        t = i / fps
        P = pose_at(t)
        qb = ws.boxes(queen, P['queen'], bones['queen'])
        for a, bone in zip(riders, ('thorax', Sleeper.BONE)):
            p = P[a.label]
            if bone == Sleeper.BONE:                # every point of her against the plate's skin
                M, O, back = da.tr(dq.turned(queen, bone, P['queen'])), queen.world(bone, (0, 0, 0), P['queen']), pose_at.parts[2].skin
                y0, r = MIDDLE[bone]
                for bn, bp, _, _ in ws.boxes(a, p, bones[a.label]):
                    for c in (*bp, *(dq.mix(bp[i], bp[7 - i], u) for i in range(4) for u in (.3, .5, .7))):
                        x, y, z = (v / queen.size for v in da.app(M, da.sub(c, O)))
                        h = math.hypot(x, y - y0)
                        key = round(math.degrees(math.atan2(x, y - y0)) / 2), round(z * 8)
                        if key not in table:
                            b = math.radians(2 * key[0])
                            table[key] = back.ray(bone, (0.0, y0, key[1] / 8), (math.sin(b), math.cos(b), 0.0), False)
                        k = table[key]
                        if k and (k - h) * queen.size > skin.get(bn, (.12,))[0]:
                            skin[bn] = (round((k - h) * queen.size, 2), round(t, 2))
            for k in da.LEGS:
                q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)
                d = math.dist(q, a.want[k]) - a.SOLE * a.size
                far[a.label] = max(far.get(a.label, (0,)), (round(abs(d), 3), k, round(t, 2)))
                if k in a.missed:
                    miss[a.label, k] = max(miss.get((a.label, k), (0,)), (abs(a.missed[k]), round(t, 2)))
            for bn, bp, b0, b1 in ws.boxes(a, p, bones[a.label]):
                for cn, cp, c0, c1 in qb:
                    if all(b0[j] < c1[j] and c0[j] < b1[j] for j in range(3)):
                        d = ws.deep(bp, cp)
                        if d > .12:
                            deep[a.label, bn] = max(deep.get((a.label, bn), (0,)), (round(d, 2), cn, round(t, 2)))
        s = actors and pose_at.parts[2]
        for k in da.LEGS:                           # does a foot on the plate slide?  (she does slide from SLIP to CATCH, and the hind ones tread)
            f = s.foot(k, t)
            if k in was and f[2] == 0 and was[k][2] == 0 and not SLIP - .2 < t < CATCH + .1:
                d = math.dist(f, was[k]) * queen.size
                slide[k] = max(slide.get(k, (0,)), (round(d, 2), round(t, 2)))
            was[k] = f
    print('feet from their spots on the plates, at most (stage units):', far)
    print('out of reach (her units):', miss or 'never')
    print('in the queen (stage units):', deep or 'never')
    print('the sleeper under the plate\'s skin (stage units):', skin or 'never')
    print('the sleeper\'s feet slide on the plate, stage units a picture:', slide)


if __name__ == '__main__':
    check()
    print(seats())
