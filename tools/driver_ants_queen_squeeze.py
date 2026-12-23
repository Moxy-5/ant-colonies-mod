"""Driver ants: the queen squeezes into a small tunnel (8 by 8 pixels). The door is one cube lower than the tunnel, 8 wide and 4 high, and she is 4.4 high: every
plate of her belly has to be pressed flat to get under the lip. Workers pull at her jaws and push behind; the fattest plate sticks, two heaves, a wiggle, and she pops
through. Then one flat right-angle bend with the roof off, her belly bending joint by joint.   docs/plans/driver-ants-ten/queen_squeeze.md

    python tools/driver_ants_queen_squeeze.py OUT [keys|black|at=1.2,3.4|near=11.2|film=0-5|slow=8-14|check=0-5|join=film0.6-5,...]
    film, slow and check take the seconds to do, so parts can run side by side; join puts the named pieces together as the film

Stage units; x 0 the tunnel's middle, y 0 its floor, z 0 the face of the bank; she goes towards -z and we look from +x. A place along her way is s: how far inside the
door it is (stage units). Her own measures are her model's units. Times are seconds of the story (the film begins at START): up to BEND the door, from BEND on the bend, which is a stage of its own.
"""
import bisect
import io
import math
import random
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_digging as dg  # noqa: E402
import driver_ants_queen as dq  # noqa: E402
import driver_ants_swipe as sw  # noqa: E402
import driver_ants_walk as dw  # noqa: E402
import half_tunnels as ht  # noqa: E402

smooth, K, GONE = dw.smooth, dg.K, (.001, .001, .001)
FILM = cf.ROOT / 'Blockbench/Driver-ant-films/films/queen_squeeze.mp4'
U = ht.U                                            # stage units in a pixel of a block
C = 4 * U                                           # a cube
Q = da.SIZE['queen']                                # stage units in one of her units
LIP = C                                             # how high the door is
DEEP = C                                            # how thick its lip is
HZ = 240
START, BEND, END = .6, 17.6, 27.0                   # the film begins at START
SPINE = dq.SPINE
JOINT = (-5.67, -4.35, -.91, 3.21, 7.39, 11.31, 14.66, 17.31)       # where each belly joint is along her (her units, + behind), and her tip
CHEST = -6.0                                        # where her body turns: this point goes along the way


def ramp(t, a, b):
    return smooth((t - a) / (b - a))


def bump(t, a, b, soft=.2):
    return ramp(t, a, a + soft) * (1 - ramp(t, b - soft, b))


def mix(a, b, k):
    return tuple(x + (y - x) * k for x, y in zip(a, b)) if isinstance(a, tuple) else a + (b - a) * k


class Line:
    """Through every key, never past one (Fritsch and Carlson): flat keys stand still. keys: (time, number or tuple)."""

    def __init__(self, keys):
        self.t = [k[0] for k in keys]
        self.v = [k[1] if isinstance(k[1], tuple) else (k[1],) for k in keys]
        self.one = not isinstance(keys[0][1], tuple)
        n, w = len(keys), len(self.v[0])
        d = [[(self.v[i + 1][j] - self.v[i][j]) / (self.t[i + 1] - self.t[i]) for j in range(w)] for i in range(n - 1)]
        self.m = [[0.0] * w for _ in range(n)]
        for i in range(1, n - 1):
            for j in range(w):
                a, b = d[i - 1][j], d[i][j]
                if a * b > 0:
                    h0, h1 = self.t[i] - self.t[i - 1], self.t[i + 1] - self.t[i]
                    w1, w2 = 2 * h1 + h0, h1 + 2 * h0
                    self.m[i][j] = (w1 + w2) / (w1 / a + w2 / b)

    def __call__(self, t):
        if t <= self.t[0] or t >= self.t[-1]:
            q = self.v[0] if t <= self.t[0] else self.v[-1]
            return q[0] if self.one else q
        i = bisect.bisect_right(self.t, t) - 1
        h = self.t[i + 1] - self.t[i]
        u = (t - self.t[i]) / h
        a, b, c, d = 2 * u ** 3 - 3 * u * u + 1, (u ** 3 - 2 * u * u + u) * h, 3 * u * u - 2 * u ** 3, (u ** 3 - u * u) * h
        q = tuple(a * x + b * m + c * y + d * n for x, m, y, n in zip(self.v[i], self.m[i], self.v[i + 1], self.m[i + 1]))
        return q[0] if self.one else q


def inv3(m):
    (a, b, c), (d, e, f), (g, h, i) = m
    k = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
    return [[(e * i - f * h) / k, (c * h - b * i) / k, (b * f - c * e) / k], [(f * g - d * i) / k, (a * i - c * g) / k, (c * d - a * f) / k],
            [(d * h - e * g) / k, (b * g - a * h) / k, (a * e - b * d) / k]]


def facing(dx, dz):
    return math.degrees(math.atan2(-dx, -dz))


# --- the story's times, in seconds -------------------------------------------------------------------------------------
STEP_UP = (1.3, 2.7)                                # from the foot of the tree to the hole
FEEL = (2.6, 4.2)                                   # her feelers on the lip and the sides
TUCK = (3.9, 4.9)                                   # her legs come in
HEAVES = (11.05, 11.65)                             # stuck: they heave twice in vain
WIGGLE = (11.95, 12.65)
POP = 12.88
# where the middle of her model is, pixels from the bank's face
WAY = [(-2, 17.0), (1.3, 17.0), (2.7, 14.2), (4.75, 14.2), (5.5, 12.9), (8.05, 4.1), (8.4, 3.2), (8.65, 2.95), (9.45, .95), (9.75, .55), (9.95, .3), (10.55, -1.75), (10.8, -2.15), (10.95, -2.2),
       (11.14, -2.72), (11.42, -2.3), (11.58, -2.34), (11.78, -2.98), (12.04, -2.5), (12.7, -2.5), (POP, -2.75), (POP + .27, -5.3), (POP + .75, -5.4), (POP + 1.2, -6.0), (17.6, -18.3), (20, -26)]
# how hard her front pulls (plates drawn apart inside the lip) and how hard they push (plates slid together outside it)
PULL = Line([(7.8, 0), (8.45, .45), (8.7, -.15), (9.2, 0), (9.72, .6), (9.98, -.2), (10.4, 0), (10.9, .35), (11.14, .85), (11.4, .5), (11.6, .55), (11.78, 1.0), (12.05, .7), (12.7, .75), (POP, 1.0), (POP + .16, -.55), (POP + .3, -1.0),
             (POP + .62, .2), (POP + .95, 0), (15.0, 0), (15.2, .3), (15.4, 0)])
PUSH = Line([(8.0, 0), (8.45, .35), (8.7, .1), (9.72, .5), (9.98, .15), (10.8, .5), (11.14, .9), (11.4, .6), (11.6, .6), (11.78, 1.0), (12.05, .8), (12.7, .85), (POP, 1.0), (POP + .14, 0)])


class QueenAnt(dq.Acting):
    """Her belly is put where it belongs plate by plate: each joint's place on the stage, how it lies, how wide and high."""

    def belly(self, p, joints):
        """joints: for each of the seven: (place in her model's space, (tail up, yaw, roll), (wide, high))."""
        p.pop('gaster_front', None), p.pop('gaster_back', None)
        parent = 'body'
        L = self._turn('body', p)
        R, W = L, (1.0, 1.0)
        for name, (P, turn, wide) in zip(SPINE, joints):
            o = self.model.world(parent, tuple(self.pivot[name]), p)
            shift = da.app(inv3(L), da.sub(P, o))
            r = da.rot(turn)
            p[name] = (da.euler(da.mul(da.tr(R), r)), tuple(shift), (wide[0] / W[0], wide[1] / W[1], 1.0))
            L = self._turn(name, p)
            R, W, parent = r, wide, name
        return p


class Crawl(dw.Walk):
    """The queen on any way. place(s) -> (x, z) on the stage; front(t): where her chest is on it; door: is there a lip at s 0."""
    WIDE = {'l1': (4.18, 12.24), 'l2': (4.97, 8.29), 'l3': (5.25, 3.73)}
    CLOSE = {'l1': (3.6, 12.5), 'l2': (3.45, 8.35), 'l3': (3.7, 4.75)}

    def __init__(self, place, front, seconds, door=True, tuck=lambda t: 1.0, scrabble=lambda t: 0.0, label='queen'):
        ant = QueenAnt('queen', label=label)
        self.place, self.front, self.door, self.tuck, self.last = place, front, door, tuck, seconds
        self._plates(ant)
        rate = lambda t: abs(front(t + .02) - front(t - .02)) / .04 / (mix(4.0, 3.3, tuck(t)) * Q) + scrabble(t)  # noqa: E731
        gait = {**dq.GAIT, 'period': 1.0}
        super().__init__(ant, self._state, lambda t: max(0.0, rate(t)), **gait)
        self._settle()
        self.keep, self.tapping = {}, None
        self.acts = lambda t: {}

    def _plates(self, ant):
        """Each plate's shape at rest: how long, where its underside and its back are; and its back as steps, for those who ride on it."""
        self.shape, self.tops = {}, []
        for b in ant.data()['bones']:
            if not b['cubes'] or not (b['name'] in SPINE or b['name'] == 'thorax'):
                continue
            ps = [q for c in b['cubes'] for q in c['c']]
            self.shape[b['name']] = [f(q[i] for q in ps) for i in (1, 2) for f in (min, max)]       # low, high, front, back
            self.tops += [(b['name'], min(q[2] for q in c['c']), max(q[2] for q in c['c']), max(q[1] for q in c['c'])) for c in b['cubes']]
        self.pivots = [ant.pivot[n] for n in SPINE]

    # --- where she is ---------------------------------------------------------------------------------------------------
    def _state(self, t):
        """The middle of her model on the stage and the way she faces: her chest is on the way, and looks along it."""
        s = self.front(t)
        (x, z), (fx, fz) = self.place(s), self.place(s + 5 * Q)
        a = facing(fx - x, fz - z)
        r = math.radians(a)
        return x + math.sin(r) * -CHEST * Q, z + math.cos(r) * -CHEST * Q, a

    def _settle(self):
        """The belly, worked out once: how each plate is pressed and how far the joints are slid together or drawn apart."""
        self.rows, n = [], len(SPINE)
        size, speed = [1.0] * n, [0.0] * n
        for i in range(round((self.last + 4) * HZ)):
            t = -2 + i / HZ
            sf = self.front(t)
            pull, push = (PULL(t), PUSH(t)) if self.door else (0.0, 0.0)
            back, gaps = 0.0, []
            for j in range(n):                      # the slides, joint by joint
                s = sf - (JOINT[j] - CHEST) * Q
                inside = smooth((s + 1.0 * U) / (5.5 * U)) if self.door else 0.0
                g = 0.0 if j < 2 else (.34 if pull > 0 else .75) * pull * inside - .62 * push * (1 - inside)
                back += g
                gaps.append(back)
            row = []
            for j, name in enumerate(SPINE):
                low, high, z0, z1 = self.shape[name]
                s0, s1 = (sf - (z - CHEST + gaps[j]) * Q for z in (z0, z1))      # its front and its back edge along the way
                need = min(1.0, (LIP / Q - .13) / (high - low))
                k = smooth((s0 + 2.7 * U) / (2.5 * U)) * (1 - smooth((s1 - DEEP - .1 * U) / (2.2 * U))) if self.door else 0.0
                press = push * smooth((s0 + 5.5 * U) / (2 * U)) * (1 - k)         # the one that waits before the door is squeezed out thick
                goal = mix(1 + .055 * press, need, k) if j else 1.0
                speed[j] += (19 ** 2 * (goal - size[j]) - 2 * .27 * 19 * speed[j]) / HZ
                size[j] += speed[j] / HZ
                if k > .97 and size[j] > need:
                    size[j], speed[j] = need, 0.0
                before = bump(s0 / U, -3.6, 1.2, 2.2) if self.door and 0 < j < 6 else 0.0      # its front goes low, its back stands high
                after = smooth((s1 - DEEP + 1.6 * U) / (1.5 * U)) * (1 - smooth((s1 - DEEP - .6 * U) / (3.0 * U))) * smooth((s0 - DEEP + .2 * U) / U) if self.door and 0 < j < 6 else 0.0
                row.append((gaps[j], size[j], k, 6.5 * before - 7.5 * after))
            self.rows.append(row)

    def row(self, t):
        f = min(max((t + 2) * HZ, 0), len(self.rows) - 1.001)
        i, k = int(f), f - int(f)
        return [mix(a, b, k) for a, b in zip(self.rows[i], self.rows[i + 1])]

    def along(self, t, z, name=None):
        """Where a point z of her belly (her units, + behind) is along the way."""
        j = SPINE.index(name) if name else max(i for i in range(7) if i == 0 or JOINT[i] <= z)
        return self.front(t) - (z - CHEST + self.row(t)[j][0]) * Q

    def lie(self, t):
        """Every plate: (place of its joint on the stage, (tail up, yaw on the stage, roll), (wide, high))."""
        row, n, A = self.row(t), self.strides(t), self.act
        go = min(1.0, self.pace(t) / .6)
        spots, yaws = [], []
        cum = [r[0] for r in row] + [row[-1][0]]
        for j in range(8):
            spots.append(self.place(self.front(t) - (JOINT[j] - CHEST + cum[j]) * Q))
        up = []
        for j, name in enumerate(SPINE):
            low, high = self.shape[name][:2]
            y, (_, size, k, lean) = self.pivots[j][1], row[j]
            # carried just clear of the ground while she goes, down on it when she stands; under the lip her back is held against it
            free = .10 * go + (.10 + .05 * j / 6) * go * math.sin(2 * math.pi * (2 * (n - .10 - .06 * j) - .29)) + A['lift'][j]
            under = LIP / Q - .07 - (y + (high - y) * size)
            floor = .06 - (y + (low - y) * size)
            d = mix(max(free, floor), max(floor, min(free, under)), k)
            up.append(y + max(d, floor) + max(0.0, -lean) / 57.3 * (JOINT[j + 1] - JOINT[j]) * .8)
        up.append(up[-1] - .05)
        out = []
        for j in range(7):
            (x0, z0), (x1, z1) = spots[j], spots[j + 1]
            size, k = row[j][1], row[j][2]
            rest = self.pivots[j][1] - (self.pivots[j + 1][1] if j < 6 else self.pivots[6][1] - .05)
            tail = math.degrees(math.atan2((up[j + 1] - up[j]) + rest, (JOINT[j + 1] - JOINT[j]))) * (1 - .8 * k) + row[j][3] + A['tail'][j]
            sway = go * (1.0 if j < 3 else -.7) * math.sin(2 * math.pi * (n - .1 - .07 * j)) * (1 - .6 * k)
            roll = go * .9 * math.sin(2 * math.pi * (n - .15 - .07 * j)) * (1 - k)
            out.append(((x0 + A['side'][j] * Q, up[j] * Q, z0), (tail, facing(x0 - x1, z0 - z1) + sway + A['yaw'][j], roll + A['roll'][j]), (size ** -.55, size)))
        return out

    def top(self, t, x, z):
        """How high her back is at a place on the stage (straight ahead only), 0 behind her."""
        best, lie, row = 0.0, self.lie_at(t), self.row(t)
        u = z / Q - self._state(t)[1] / Q
        for name, z0, z1, y in self.tops:
            j = SPINE.index(name) if name in SPINE else None
            back = row[j][0] if j is not None else 0.0
            if z0 + back <= u <= z1 + back:
                h = y if j is None else lie[j][0][1] / Q + (y - self.pivots[j][1]) * lie[j][2][1] + (u - back - JOINT[j]) * math.sin(math.radians(lie[j][1][0]))
                best = max(best, h + (self.pose(t)['body'][1][1] if j is None else 0.0))
        return best * Q

    def lie_at(self, t):
        self.pose(t)
        return self.keep[t][3]

    # --- a moment -------------------------------------------------------------------------------------------------------
    def pose(self, t):
        a = self.a
        if t in self.keep:
            p, a.at, a.yaw, _, self.missed = self.keep[t]
            return p
        A = self.act = {'up': 0, 'pitch': 0, 'yaw': 0, 'roll': 0, 'chest': (0, 0, 0), 'head': (0, 0, 0), 'jaws': 0, 'slide': (0, 0), 'lift': [0] * 7, 'tail': [0] * 7, 'yaws': None, 'side': [0] * 7,
                        'rolls': None, 'feel': {}, **self.acts(t)}
        A['yaw_'], A['roll_'] = A['yaw'], A['roll']
        now = self.path(t)
        a.at, a.yaw = (now[0], now[1]), now[2]
        go, n = min(1.0, self.pace(t) / .3), self.strides(t)
        feet = {}
        for k, off in dw.TRIPOD.items():
            w, name = (1 if k[0] == 'l' else -1), 'l' + k[1]
            home = (a.tip[k][0], -a.tip[k][2])

            def spot(s, w=w, name=name):
                x, f = mix(self.WIDE[name], self.CLOSE[name], self.tuck(s))
                return self.out(self.path(s), (w * x, f))
            q, v = self.stepped(t, off, dw.DOWN, spot)
            x, f = self.back(now, q)
            feet[k] = (x - home[0], go * (mix(.9, .7, self.tuck(t)) + .5 * (bump(t, 10.9, 12.75, .2) if self.door else 0.0)) * math.sin(math.pi * v) ** 1.3, f - home[1])
        self.feet = feet
        beat = lambda k, late=0.0: math.sin(2 * math.pi * (k * (n - late) - .5 * dw.DOWN))  # noqa: E731
        look = -.5 * (self.path(t + .5)[2] - now[2])
        kw = dict(up=.30 - .25 * self.tuck(t) + .09 * go * beat(2) + A['up'], roll=.9 * go * beat(1) + A['roll_'], yaw=1.1 * go * beat(1, .1) + A['yaw_'], pitch=A['pitch'], slide=A['slide'], jaws=A['jaws'],
                  chest=(A['chest'][0], .3 * look + A['chest'][1], A['chest'][2]), head=(-8 + 1.0 * go * beat(2, .12) + A['head'][0], .7 * look - 1.4 * go * beat(1, .16) + A['head'][1], A['head'][2]), feet=feet)
        p = a.pose(**kw)
        self.missed = dict(a.missed)
        A['yaw'], A['roll'] = A['yaws'] or [0] * 7, A['rolls'] or [0] * 7
        lie = self.lie(t)
        r = math.radians(now[2])
        joints = []
        for (x, y, z), (tail, yaw, roll), wide in lie:
            dx, dz = x - now[0], z - now[1]
            joints.append((((dx * math.cos(r) - dz * math.sin(r)) / Q, y / Q, (dx * math.sin(r) + dz * math.cos(r)) / Q), (tail, yaw - now[2], roll), wide))
        a.belly(p, joints)
        self.taps = {}
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            q, v = self.stepped(t, .30 + .5 * i, dw.TAP, lambda s_, w=w: self.out(self.path(s_), (w * 2.6, 14.9)))
            x, f = self.back(now, q)
            rise = math.sin(math.pi * v) if go > .05 else 0.0
            goal = (x + w * .6 * rise, .15 + 1.3 * rise, -f - .4 * rise)
            own, k = A['feel'].get(s, ((0, 0, 0), 0.0))
            self.t = t
            dq.QueenWalk._reach(self, p, s, mix(goal, own, k), 0.0)
        self.keep[t] = (p, a.at, a.yaw, lie, self.missed)
        return p

    def go(self, t):                                # for the feelers' solver: she decides herself where they go
        return 1.0


# --- the helpers --------------------------------------------------------------------------------------------------------
class Helper(dw.Walk):
    """A worker on any way: path(t) -> (x, z, facing) on the stage. more(t): what she does on top of the walk (the words of Ant.pose), extra(t): steps on the spot, strides a
    second. hold: (the point of her head that touches, t -> (place on the stage, how much)); feel(t): {side: (a place in her units, how much)}."""

    def __init__(self, name, label, path, more=None, extra=None, hold=None, feel=None, lift=None, when=(-9, 99)):
        self.when_ = when
        ant = dq.Acting(name, label=label)
        g = dw.GAITS[name]
        self.acts, self.hold, self.feel, self.lift, self.keep = more, hold, feel or (lambda t: {}), lift, {}

        def pace(t):
            (x0, z0, a0), (x1, z1, a1) = path(t - .025), path(t + .025)
            go = math.dist((x0, z0), (x1, z1)) / .05 / (g['travel'] * ant.size) + abs(a1 - a0) / .05 / 75
            return (go + (extra(t) if extra else 0.0)) * g['period']
        super().__init__(ant, path, pace)

    def pose(self, t):
        a = self.a
        a.hidden = set() if self.when_[0] <= t < self.when_[1] else {'body'}
        if t in self.keep:
            p, a.at, a.yaw, a.lift, self.missed = self.keep[t]
            return p
        more = {'up': 0.0, 'slide': (0.0, 0.0), **(self.acts(t) if self.acts else {})}
        a.lift = self.lift(t) if self.lift else 0.0
        a.more = more
        p = super().pose(t)
        if self.hold:
            point, where = self.hold
            goal, k = where(t)
            for _ in range(2 if k > 0 else 0):
                q = a.world('head', point, p)
                x, f = self.back((*a.at, a.yaw), (goal[0], goal[2]))
                x0, f0 = self.back((*a.at, a.yaw), (q[0], q[2]))
                more = {**more, 'up': more['up'] + k * (goal[1] - q[1]) / a.size, 'slide': (more['slide'][0] + k * (x - x0), more['slide'][1] + k * (f - f0))}
                a.more = more
                p = super().pose(t)
        self.keep[t] = (p, a.at, a.yaw, a.lift, self.missed)
        return p

    def _reach(self, p, s, goal, lead):
        own, k = self.feel(self.now_t).get(s, ((0, 0, 0), 0.0)) if hasattr(self, 'now_t') else ((0, 0, 0), 0.0)
        super()._reach(p, s, mix(goal, own, k), lead)


class Rider(Helper):
    """One who stands on the queen: her feet go up and down with the back below them. spot(t) -> (x, z on the stage, facing); over(t): where on the queen, for the steps."""

    def __init__(self, name, label, queen, over, hop=None, **kw):
        self.queen, self.over = queen, over         # over(t) -> (x, how far behind the queen's middle (stage), facing)
        self.hop = hop                              # (from, to, (x, z) on the stage): she jumps off
        super().__init__(name, label, over, when=(-9, hop[1] if hop else 99), **kw)
        ant, kit = self.a, self.a.pose
        self.kit = kit

        def pose(**words):
            c = math.radians(ant.yaw)
            feet = dict(words.get('feet') or {})
            for k in da.LEGS:
                dx, dy, df = feet.get(k, (0, 0, 0))
                x, z = (ant.tip[k][0] + dx) * ant.size, (ant.tip[k][2] - df) * ant.size
                h = queen.top(self.t, ant.at[0] + x * math.cos(c) + z * math.sin(c), ant.at[1] - x * math.sin(c) + z * math.cos(c))
                feet[k] = (dx, dy + max(-.35 * U, min(.35 * U, h - ant.lift)) / ant.size, df)
            return kit(**{**words, 'feet': feet})
        ant.pose = pose

    def stage(self, t):
        x, z, a = self.over(t)
        return x, z + self.queen.path(t)[1], a

    def pose(self, t):
        a = self.a
        if t in self.keep:
            return super().pose(t)
        if self.hop and t > self.hop[0]:            # in the air
            t0, t1, (x1, z1) = self.hop
            self.pose(t0)
            (x0, z0), h, u = a.at, a.lift, min(1.0, (t - t0) / (t1 - t0))
            a.hidden = {'body'} if t >= t1 else set()
            a.at, a.lift = (x0 + (x1 - x0) * u, z0 + (z1 - z0) * u), h * (1 - u) + 4 * 1.5 * U * u * (1 - u)
            up = math.sin(math.pi * u)
            a.more, self.missed = {}, {}
            p = self.kit(pitch=10 * (1 - u) - 4 * u, belly=(-14 * up, 0, 0), head=(8 * up, 0, 0), feelers=((22 * up, 18), (22 * up, 18)), feet={k: ((.8 if k[0] == 'l' else -.8) * up, 1.0 * up, 0) for k in da.LEGS})
            self.keep[t] = (p, a.at, a.yaw, a.lift, {})
            return p
        self.t = t
        x, z, yaw = self.stage(t)
        reach = 1.1 * U if a.name == 'medium' else .6 * U
        hs = [self.queen.top(t, x, z + reach * d) for d in (-1, -.5, 0, .5, 1)]
        self.high = sum(hs) / 5
        slope = math.degrees(math.atan2((hs[0] + hs[1]) - (hs[3] + hs[4]), 3 * reach)) * math.cos(math.radians(yaw))
        self.lift = lambda t: self.high
        words = self.acts
        self.acts = lambda t: (lambda w: {**w, 'pitch': w.get('pitch', 0) + .8 * max(-13.0, min(13.0, slope))})(words(t) if words else {})
        path, self.path = self.path, None
        # the steps are counted on her back; then she is put where that is on the stage
        self.path = lambda s: (lambda q: (q[0], q[1] + self.queen.path(t)[1], q[2]))(self.over(s))
        try:
            return super().pose(t)
        finally:
            self.path, self.acts = path, words


class Seat:
    """The little one on the queen's shoulders where the way bends: she sits, and is carried."""

    def __init__(self, name, label, queen, spot, more):
        self.a, self.queen, self.spot, self.acts, self.missed = da.Ant(name, label=label), queen, spot, more, {}

    def strides(self, t):
        return .3

    def pose(self, t):
        q, a = self.queen, self.a
        x, y, z = q.a.world('thorax', self.spot, q.pose(t))
        a.at, a.yaw, a.lift = (x, z), q.a.yaw, y
        return a.pose(**self.acts(t))


def keyed(keys):
    """A way from (time, (x, z in pixels, facing)): through every key, soft."""
    f = Line([(t, tuple(float(v) for v in p)) for t, p in keys])
    return lambda t: (lambda q: (q[0] * U, q[1] * U, q[2]))(f(t))


def trail(points, speed, t0=0.0):
    """Along a line of points (pixels) at an even pace (pixels a second), being at the first one at t0; before and after it goes straight on."""
    s = [0.0]
    for a, b in zip(points, points[1:]):
        s.append(s[-1] + math.dist(a, b))

    def at(d):
        i = min(max(bisect.bisect_right(s, d) - 1, 0), len(points) - 2)
        k = (d - s[i]) / (s[i + 1] - s[i])
        return tuple(a + (b - a) * k for a, b in zip(points[i], points[i + 1]))

    def f(t):
        d = speed * (t - t0)
        soft = [at(d + .5 * i) for i in range(-3, 4)]
        (x0, z0), (x1, z1) = at(d - 1.2), at(d + 1.2)
        return sum(p[0] for p in soft) / 7 * U, sum(p[1] for p in soft) / 7 * U, facing(x1 - x0, z1 - z0)
    return f


# --- the ground ---------------------------------------------------------------------------------------------------------
class Wood(ht.Soil):
    """Cubes of bark."""

    def data(self):
        d = super().data()
        r, im = random.Random(3), Image.new('RGB', (16, 48))
        for x in range(16):
            tone = r.choice([0, 0, -14, 10, -24])
            for y in range(48):
                v = tone + r.choice([-6, 0, 0, 5]) - (18 if (x * 5 + y // 5 * 3) % 11 == 0 else 0)
                im.putpixel((x, y), (112 + v, 100 + v, 86 + v))
        b = io.BytesIO()
        im.save(b, 'PNG')
        d['png'] = 'data:image/png;base64,' + ht.base64.b64encode(b.getvalue()).decode()
        return d


class Night(ht.Soil):
    """The same soil where no light comes: the inside of the hole as one sees it from outside."""

    def data(self):
        d, im = super().data(), Image.new('RGB', (16, 48))
        r = random.Random(9)
        for i in range(16 * 48):
            im.putpixel((i % 16, i // 16), r.choice([(46, 27, 18), (40, 23, 15), (52, 31, 20)]))
        b = io.BytesIO()
        im.save(b, 'PNG')
        d['png'] = 'data:image/png;base64,' + ht.base64.b64encode(b.getvalue()).decode()
        return d


TUNNEL = (-1, 0)                                    # the cubes the tunnel is wide


def door_ground(cut):
    """The bank at the foot of the tree, in cubes. cut: opened at the side for us to see in."""
    right = 1 if cut else 9
    bank = {(x, y, z) for x in range(-12, right) for y in range(0, 3) for z in range(-13, 0)}
    bank -= {(x, y, z) for x in TUNNEL for y in (0, 1) for z in range(-13, 0)}
    bank |= {(x, 1, -1) for x in TUNNEL}            # the lip: a cube is left standing over the door
    if cut:
        bank -= {(0, 2, z) for z in range(-13, -1)}                                 # the roof's near half is off, but over the door
    floor = {(x, -1, z) for x in range(-12, right) for z in range(-13, 0)}
    lawn = {(x, -1, z) for x in range(-12, 3 if cut else 12) for z in range(0, 13)}
    path = {(x, -1, z) for x in range(-1, 1) for z in range(0, 3)} | {(-2, -1, 0), (1, -1, 1), (0, -1, 3)}      # trodden soil before the door
    if cut:
        floor |= {(x, -2, z) for x in range(-12, right) for z in range(-13, 0)} | {(x, -2, z) for x in range(-12, 3) for z in range(0, 13)}
        path = {q for q in path if q[0] < 3}
    trunk = {(x, y, z) for x in range(-13, -4) for y in range(3, 26) for z in range(-12, -4) if not (x in (-13, -5) and z in (-12, -5))}
    # roots that run out of the trunk, down the bank beside the door
    trunk |= {(x, 3, -5) for x in (-5, -4)} | {(-4, 3, z) for z in range(-5, 0)} | {(-4, y, 0) for y in range(0, 4)} | {(-4, 0, 1), (-4, 0, 2), (-5, 0, 2), (-4, 1, 1)}
    trunk |= {(-9, 3, z) for z in range(-4, 0)} | {(-9, y, 0) for y in range(0, 4)} | {(-9, 0, 1), (-10, 0, 1), (-10, 0, 2)}
    dark = {q for q in bank | floor if not cut and q[2] <= -2 and q[2] >= -5 and -2 <= q[0] <= 1 and q[1] < 2} | ({(x, y, -5) for x in TUNNEL for y in (0, 1)} if not cut else set())
    bank, floor = bank - dark, floor - dark
    return [Night(dark, label='night'), ht.Soil(bank, grass=2, label='bank'), ht.Soil(floor | path, label='floor'), ht.Soil(lawn - path, grass=-1, label='lawn'), Wood(trunk, label='tree')]


def bend_ground():
    """The bend seen from above: the roof is off, and the walls on our side are cut down to one cube."""
    way = {(x, z) for x in TUNNEL for z in range(-1, 14)} | {(x, z) for x in range(-13, 1) for z in (-1, 0)}
    all_ = {(x, y, z) for x in range(-13, 5) for y in (0, 1) for z in range(-6, 14)}
    walls = {q for q in all_ if (q[0], q[2]) not in way and not (q[1] == 1 and q[0] > 0)}
    return [ht.Soil(walls, label='walls'), ht.Soil({(x, -1, z) for x in range(-13, 5) for z in range(-6, 14)}, label='floor')]


# --- crumbs from the lip --------------------------------------------------------------------------------------------------
class Crumbs:
    """Bits of soil that her back rubs off the lip: they fall beside her on our side and lie there."""

    def __init__(self, bursts):
        r, self.all = random.Random(5), []
        for t, many, hard in bursts:
            for _ in range(many):
                size = r.uniform(.45, 1.15)
                z = r.choice((-.25, -.25, -r.uniform(.2, 3.8), -4.2)) * U
                p = (r.uniform(2.75, 3.75) * U, LIP - size * .4, z)
                q = (p[0] + r.uniform(-.1, .5) * U, size / 2, z + r.gauss(0, 1.1 * hard) * U + (.9 * U * hard if z > -U else 0))
                self.all.append((t + r.uniform(0, .22), p, (min(q[0], 3.9 * U), *q[1:]), size, r.uniform(-40, 40), r.choice((-2, -1, 1, 2)), r.uniform(.3, 1.0)))
        self.prop = dg.Prop('crumbs', {f'c{i}': ((0, 0, 0), dg.cube((0, 0, 0), c[3])) for i, c in enumerate(self.all)}, sw.loose_earth(), 16, per=U / 6)

    def pose(self, t):
        out = {}
        for i, (t0, p, q, _, yaw, spin, hop) in enumerate(self.all):
            u = (t - t0) / .24
            if u < 0:
                out[f'c{i}'] = ((0, 0, 0), (0, 0, 0), GONE)
                continue
            if u < 1:                               # down, ever faster
                k = mix(p, (p[0] + (q[0] - p[0]) * .7, q[1], p[2] + (q[2] - p[2]) * .7), u)
                w = (k[0], p[1] + (q[1] - p[1]) * u * u, k[2])
            else:                                   # a small hop, and it lies
                v = min(1.0, (u - 1) / .8)
                a = mix(p, q, .7)
                w = (*(a[0] + (q[0] - a[0]) * v,), q[1] + 4 * hop * v * (1 - v), a[2] + (q[2] - a[2]) * v)
            turn = min(1.0, u / 1.8)
            out[f'c{i}'] = ((90 * spin * turn, yaw, 0), w, (1, 1, 1))
        return out


# --- the first stage: the door ------------------------------------------------------------------------------------------
_way = Line(WAY)
front = lambda t: -CHEST * Q - _way(t) * U  # noqa: E731
ACHE = 2 * math.pi


def queen_acts(t):
    """What she does on top of walking."""
    heave = sum(bump(t, h - .16, h + .3, .16) for h in HEAVES) + bump(t, POP - .14, POP + .1, .1)
    w = bump(t, *WIGGLE, soft=.14)
    wig = w * math.sin(ACHE * 3.1 * (t - WIGGLE[0]))
    late = lambda j: w * math.sin(ACHE * 3.1 * (t - WIGGLE[0]) - .55 * j)  # noqa: E731
    stand = 1 - ramp(t, 1.2, 1.6) + bump(t, 2.6, 4.9, .3)
    slow = math.sin(ACHE * t / 2.6)
    # the head: about as she waits; up to the lip; down and in under it; pulls; up and out of the dust
    head = K([(0, (0, 0, 0)), (.7, (2, 9, 0)), (1.3, (0, -6, 0)), (1.7, (0, 0, 0)), (2.6, (2, 0, 0)), (2.95, (17, 5, 0)), (3.35, (17, -7, 0)), (3.75, (4, 3, 4)), (4.15, (-4, 0, 0)), (4.6, (-9, 0, 0)), (5.4, (-10, 0, 0)), (7.0, (-6, 0, 0)),
              (POP + .2, (-6, 0, 0)), (POP + .32, (12, 0, 0)), (POP + .8, (8, 0, 0)), (POP + 1.2, (0, 0, 0))], t)
    shake = bump(t, POP + .42, POP + .86, .12) * math.sin(ACHE * 6.5 * (t - POP - .42))
    pitch = K([(2.6, 0), (2.95, 5), (3.6, 4), (4.3, -1), (5.4, -2), (10.8, 0)], t)
    # after the pop the tail whips up and comes down
    whip = K([(POP + .02, 0), (POP + .26, 1.0), (POP + .55, -.1), (POP + .75, .25), (POP + 1.0, 0)], t)
    breath = [.5 + .5 * math.sin(ACHE * t / 2.6 - .7 * j) for j in range(7)]
    out = {'pitch': pitch + 3.0 * heave, 'up': .05 * stand * slow - .15 * heave, 'yaw': -4.0 * wig, 'roll': 2.0 * wig, 'chest': (-2 * heave, 3 * wig, 0),
           'head': (head[0] - 5 * heave, head[1] + 5 * stand * math.sin(1.7 * t) * (t < 1.4) + 9 * wig + 13 * shake, head[2] + 8 * shake), 'slide': (.10 * wig, .22 * heave),
           'jaws': 8 * heave + K([(5.0, 0), (6.0, 6), (POP + .1, 6), (POP + .4, 16), (POP + .9, 2)], t),
           'yaws': [(1.0 if j > 1 else .4) * 5.0 * late(j) for j in range(7)], 'side': [(0, 0, 0, .15, .35, .5, .6)[j] * late(j) for j in range(7)], 'rolls': [3.6 * late(j + 1) * (j > 1) for j in range(7)],
           'lift': [.07 * stand * breath[j] + whip * max(0, j - 3) * .22 + max(0, late(j)) * (0, 0, 0, .05, .3, .42, .45)[j] for j in range(7)],
           'tail': [whip * (0, 0, 0, 0, 3, 7, 15)[j] + 4 * heave * (j == 6) + late(j) * (0, 0, 0, 0, 1.5, 4, 9)[j] for j in range(7)]}
    # her feelers
    feel = {}
    for i, s in enumerate('lr'):
        w = 1 if s == 'l' else -1
        idle = (w * (3.3 + .5 * math.sin(2.1 * t + i)), 3.0 + .8 * math.sin(3.3 * t + 2.2 * i), -15.2)
        d = _way(t) * U / Q                         # the face of the bank is so far ahead of her middle
        o = .12 * i                                 # one after the other
        tap = lambda a: max(0.0, math.sin(math.pi * min(1, max(0, (t - o - a) / .22))))  # noqa: E731
        lip = (w * 1.5, 5.35, -d + .1)
        side = (w * 4.4, 3.4 + .4 * i, -d - .1)
        low = (w * 1.6, .25, -d - .4)
        g = K([(2.55 + o, idle), (2.85 + o, lip), (3.05 + o, lip), (3.18 + o, (w * 2.4, 4.6, -d + 1.0)), (3.30 + o, (w * 2.9, 5.3, -d + .1)), (3.42 + o, (w * 2.9, 5.3, -d + .1)), (3.62 + o, side), (3.78 + o, side), (3.98 + o, low), (4.2 + o, low),
               (4.5 + o, (w * 2.6, 2.2, -15.5))], t) if t > 2.5 else idle
        g = (g[0], g[1] - .5 * tap(2.95) * (t > 2.8), g[2])
        inside = ramp(t, 4.7, 5.4)                  # under the lip: held forward and apart, feeling the two who pull
        soft = (w * (2.9 + .5 * math.sin(4.7 * t + 2 * i)), 2.4 + .7 * math.sin(6.1 * t + 2.6 * i), -15.6 - .3 * math.sin(5.3 * t + i))
        up = bump(t, POP + .1, POP + 1.3, .3)
        soft = mix(soft, (w * 3.2, 5.0 + .5 * math.sin(17 * t + 3 * i), -15.0), up)
        k = max(1 - ramp(t, 1.3, 1.6) + ramp(t, 2.4, 2.6), 0)
        feel[s] = (mix(g, soft, inside), min(1.0, k))
    out['feel'] = feel
    return out


class Door:
    """The first stage: everybody at the hole, times 0 to BEND."""

    def __init__(self, cut):
        self.cut = cut
        scrabble = lambda t: 1.9 * bump(t, 3.95, 4.85, .15) + 2.3 * bump(t, 10.9, 12.75, .2) + 2.2 * bump(t, POP, POP + .35, .1)  # noqa: E731
        q = self.queen = Crawl(lambda s: (0.0, -s), front, BEND + 1, tuck=lambda t: ramp(t, *TUCK), scrabble=scrabble)
        q.acts = queen_acts
        self.workers = [*self._pullers(), *self._pushers(), *self._riders(), *self._crowd()]
        self.crumbs = Crumbs([(7.75, 3, .6), (8.55, 5, .8), (9.85, 6, .9), (11.15, 5, .8), (11.8, 6, .9), (12.3, 5, .8), (POP + .08, 20, 1.5), (14.4, 4, .8), (15.3, 3, .7)])
        self.actors = [q.a, *(w.a for w in self.workers), self.crumbs.prop, *door_ground(cut)]

    # --- two pull at her jaws, walking backwards --------------------------------------------------------------------------
    def _pullers(self):
        out, q = [], self.queen
        for i, w in enumerate((1, -1)):
            grab, let = 5.75 + .3 * i, POP + .16
            face = 180 - w * 30

            def path(t, w=w, face=face, grab=grab, i=i):
                z = _way(t) * U - 14.6 * Q - 3.9   # as far before her jaws as her own jaws reach
                wait = (-6.4 - 1.2 * i) * U
                k = ramp(t, grab - 2.3, grab - .1)
                gone = 1.6 * U * ramp(t, let, let + .35) + 1.2 * U * ramp(t, let + .7, let + 1.6)
                z = mix(wait, z, k) - gone
                turn = ramp(t, let + .75, let + 1.55)                     # round, and on ahead of her
                return w * (4.0 + .8 * turn), z, face + w * 30 - w * 180 * turn if t > let + .7 else face
            tip = (w * .72, 1.85, -14.55)
            bone = f'mandible_{da.SIDE["l" if w > 0 else "r"]}'

            def where(t, bone=bone, tip=tip, grab=grab, let=let):
                k = ramp(t, grab - .12, grab + .05) * (1 - ramp(t, let, let + .1))
                return (q.a.world(bone, tip, q.pose(t)) if k else (0, 0, 0)), k

            def more(t, i=i, w=w, grab=grab, let=let):
                pull = ramp(t, grab, grab + .4) * (1 - ramp(t, let - .05, let + .05))
                heave = sum(bump(t, h - .16, h + .3, .16) for h in HEAVES) + bump(t, POP - .14, POP + .1, .1)
                sit = K([(let, 0), (let + .16, 1), (let + .45, .6), (let + .8, 0)], t)        # it gives: she sits down on her own back end
                ask = 1 - ramp(t, grab - .8, grab - .4)
                return dict(pitch=5 * pull + 5 * heave * pull + 13 * sit + 3 * ask, head=(4 * pull - 4 * heave + 8 * sit, 6 * ask * math.sin(2.3 * t + 2 * i), 0), waist=(-5 * pull - 6 * heave - 4 * sit, 0, 0),
                            belly=(6 * heave + 4 * sit, 4 * pull * math.sin(8 * t + i), 0), jaws=K([(grab - .5, 0), (grab - .15, 30), (grab + .05, 7), (let, 7), (let + .1, 30), (let + .6, 4)], t))
            extra = lambda t, i=i: 1.6 * bump(t, 10.9 + .05 * i, POP, .2) * 1.0  # noqa: E731
            out.append(Helper('medium', f'pull{i}', path, more, extra, hold=((0, 2.5, -8.45), where)))
        return out

    # --- and two push behind ------------------------------------------------------------------------------------------------
    def _pushers(self):
        out, q = [], self.queen
        tail = lambda t: -q.along(t, q.shape['gaster_5'][3], 'gaster_5')  # noqa: E731     the back edge of her last big plate, stage z
        start = [((8.6, 31.0, 20), 6.4), ((-7.0, 33.0, -24), 6.9)]
        for i, w in enumerate((1, -1)):
            (x0, z0, a0), on = start[i]

            def path(t, w=w, x0=x0, z0=z0, a0=a0, on=on, i=i):
                k = ramp(t, on - 1.7, on)
                stop = POP + .02
                z = tail(min(t, stop)) + 5.55       # her head at the plate
                z -= 1.9 * U * ramp(t, stop + .03, stop + .28) if t > stop else 0.0            # nothing there any more: she stumbles forward
                follow = ramp(t, POP + 1.3 + .2 * i, POP + 3.6 + .2 * i)
                z = mix(z, tail(t) + 5.55 + (7.0 + 2.6 * i) * U, follow) if t > stop else z
                x = mix(x0 * U, w * 1.55 * U, k)
                x += w * 1.35 * U * ramp(t, POP + .42, POP + .85) * (1 - follow) if t > stop else 0.0
                return mix(x, w * 1.0 * U, follow), mix(z0 * U, z, k), mix(a0, w * 5, k)

            def where(t, w=w, on=on):
                k = ramp(t, on - .1, on + .15) * (1 - ramp(t, POP, POP + .05))
                return (w * 1.36 * U, (.78 + .06 * w) * U, tail(t) - .28 * U), k

            def more(t, on=on, i=i):
                k = ramp(t, on - .2, on + .15) * (1 - ramp(t, POP, POP + .06))
                heave = sum(bump(t, h - .16, h + .3, .16) for h in HEAVES) + bump(t, POP - .14, POP + .02, .1)
                nose = K([(POP, 0), (POP + .2, 1), (POP + .55 + .1 * i, 1), (POP + .95 + .1 * i, 0)], t)             # on her chin
                shake = bump(t, POP + .75 + .1 * i, POP + 1.2 + .1 * i, .1) * math.sin(ACHE * 7 * t)
                return dict(pitch=6 * k + 4 * heave * k - 7 * nose, up=.2 * k - .4 * nose, head=(9 * k + 2 * nose, 14 * shake, 9 * shake), waist=(2 * k + 5 * heave * k - 14 * nose, 0, 0),
                            belly=(-4 * heave * k + 5 * nose, 5 * k * math.sin(9 * t + 2 * i) * (.3 + heave), 0), jaws=10 * nose)
            extra = lambda t, on=on, i=i: 2.3 * bump(t, 10.7 + .1 * i, POP + .3, .2)  # noqa: E731
            out.append(Helper('medium', f'push{i}', path, more, extra, hold=((0, 2.9, -8.2), where)))
        return out

    # --- two ride on her ------------------------------------------------------------------------------------------------------
    def _riders(self):
        q = self.queen
        zo = lambda t: q.path(t)[1]  # noqa: E731
        # the medium one stands on her back. When the bank comes she has to walk backwards to stay out, along the whole belly, till it slips away under her
        wall = 2.55 * U

        def back(t):
            u = 1.1 * U + zo(t)                     # where she would be if she just stood
            late = K([(12.0, 0), (POP + .02, 0), (POP + .3, -.9 * U), (POP + .8, .1 * U)], t)
            z = wall + late + .5 * U * math.log1p(math.exp((u - wall) / (.5 * U))) if u < 30 * U else u
            return K([(0, -.1), (2.4, .15), (6, 0), (20, 0)], t) * U, z - zo(t), K([(0, 14), (1.1, 14), (2.0, -10), (4, -6), (5.2, 4), (20, 0)], t)

        def fret(t):
            k = bump(t, 7.9, POP + .1, .5)
            fall = K([(POP, 0), (POP + .14, 1), (POP + .6, .5), (POP + 1.1, 0)], t)
            return dict(head=(4 * k + 6 * fall, 8 * math.sin(2.7 * t) * (1 - k) + 5 * k * math.sin(5 * t), 0), up=.4 * fall, waist=(-3 * k - 9 * fall, 0, 0), jaws=16 * fall, pitch=6 * fall)
        jump, ground = (13.82, 14.16), (0.0, 7.3 * U)
        big = Rider('medium', 'rider', q, back, hop=(*jump, ground), more=fret)

        def after(t):                               # on foot again, she trots in after her
            z = 2.9 * U - q.along(t, JOINT[7], 'terminal')
            return 0.0, mix(ground[1], z, ramp(t, 14.9, 16.4)), 0.0
        foot = Helper('medium', 'rider_', after, lambda t: dict(up=-.9 * bump(t, jump[1] - .02, jump[1] + .3, .1), head=(0, 6 * math.sin(3 * t), 0)), when=(jump[1], 99))

        # the little one sits on her shoulders and rides in: she ducks as the lip goes over her
        def sit(t):
            return .05 * U, -8.0 * Q + .5 * U * bump(t, 6.0, 9.0, 1.0), K([(0, 0), (.8, 30), (1.8, 30), (2.6, -25), (3.6, -20), (4.4, 0), (20, 0)], t)

        def duck(t):
            k = bump(t, 6.75, 9.0, .45)
            peep = bump(t, 9.2, 10.4, .3)
            return dict(up=-.85 * k, head=(4 * k + 16 * peep, 10 * (1 - k) * math.sin(1.9 * t + 1), 0), belly=(-4 * k, 0, 0))
        fold = lambda t: {s: ((w * 2.2, 2.0, -7.0), bump(t, 6.6, 9.1, .4)) for s, w in (('l', 1), ('r', -1))}  # noqa: E731
        little = Rider('small', 'little', q, sit, more=duck, feel=fold)
        down = []                                   # and two more small ones, who walk to her tail and jump off as she goes
        for i, (x0, z0, a0, go, to, wait) in enumerate(((.5, 6.4, 40, 2.3, (1.2, 28.4), (3.4, 29.6, 24)), (-.5, 9.0, -150, 1.7, (-1.0, 28.8), (-2.6, 31.4, -20)))):
            over = lambda t, x0=x0, z0=z0, a0=a0, go=go: (lambda q: (q[0] * U, q[1] * U, q[2]))(K([(0, (x0, z0, a0)), (go, (x0, z0, a0)), (go + .5, (x0 * .6, z0, -176)), (go + 1.5, (x0 * .6, 9.5, -180))], t))  # noqa: E731
            hop = (go + 1.55, go + 1.85, (to[0] * U, to[1] * U))
            down.append(Rider('small', f'down{i}', q, over, hop=hop, more=lambda t, i=i: dict(head=(2, 8 * math.sin(1.6 * t + 2 * i), 0))))
            stay = (*to, -180)
            down.append(Helper('small', f'down{i}_', keyed([(0, stay), (hop[1] + .3, stay), (hop[1] + 1.4, (wait[0], wait[1], wait[2] - 360 if wait[2] > 0 else wait[2])), (8.0 + i, (wait[0], wait[1], wait[2] - 360 if wait[2] > 0 else wait[2])),
                                                            (11.5 + i, (wait[0] * .8, 21.0 + 2.6 * i, wait[2] - 360 if wait[2] > 0 else wait[2]))]), lambda t, i=i: dict(head=(2, 7 * math.sin(1.4 * t + i), 0)), when=(hop[1], 99)))
        return [big, foot, little, *down]

    # --- and the rest ----------------------------------------------------------------------------------------------------------
    def _crowd(self):
        look = lambda seed, much=8: lambda t: dict(head=(2 * math.sin(1.3 * t + seed), much * math.sin(1.1 * t + 2 * seed), 0), belly=(2 * math.sin(2.4 * t + seed), 0, 0))  # noqa: E731
        out = []

        def guard(t):                               # a soldier stands guard beside the door, on the far side
            on = ramp(t, .3, .8) * (1 - ramp(t, 3.3, 3.9)) + ramp(t, 8.6, 9.2) * .6
            return dict(pitch=6 * on, head=(6 * on, 9 * math.sin(.8 * t), 0), jaws=10 + 22 * on + 2 * math.sin(2 * t), waist=(-6 * on, 0, 0), belly=(2 * math.sin(2 * t), 0, 0))
        out.append(Helper('soldier', 'guard', keyed([(0, (-8.3, 4.6, 186)), (30, (-8.3, 4.6, 186))]), guard))
        # beside her: they stand with their feelers on her, step along as she goes, and stay behind when she is in
        side = [('small', 'nurse0', [(0, (3.85, 22.4, 88)), (1.4, (3.85, 22.4, 88)), (2.8, (3.8, 19.8, 90)), (5.0, (3.8, 19.8, 90)), (8.2, (3.8, 11.0, 84)), (10.2, (3.85, 9.0, 88)), (13.1, (3.85, 9.0, 88)), (14.4, (5.0, 8.6, 28)), (30, (5.0, 8.6, 28))]),
                ('small', 'nurse1', [(0, (-3.85, 22.6, -88)), (1.5, (-3.85, 22.6, -88)), (2.9, (-3.8, 19.6, -90)), (5.1, (-3.8, 19.6, -90)), (8.6, (-3.8, 11.0, -86)), (10.2, (-3.85, 8.4, -88)), (13.0, (-3.85, 8.4, -88)), (14.4, (-4.9, 8.0, -28)), (30, (-4.9, 8.0, -28))]),
                ('medium', 'nurse2', [(0, (-7.2, 12.4, -70)), (30, (-7.2, 12.4, -70))])]
        for i, (name, label, keys) in enumerate(side):
            w = 1 if keys[0][1][0] > 0 else -1

            def pats(t, i=i, name=name):
                n = 8.6 if name == 'small' else 8.8
                return {s: ((v * 1.6, 3.6 + 1.3 * abs(math.sin(ACHE * 1.5 * t + i + (v > 0) * 1.5)), -n), 1 - ramp(t, 12.9, 13.3)) for s, v in (('l', 1), ('r', -1))}
            out.append(Helper(name, label, keyed(keys), look(i, 4), feel=pats))
        # and those who only pass: into the hole before her, and about their own ways
        out.append(Helper('small', 'pass0', trail([(9, 40), (7.2, 24), (6.6, 12), (4.4, 5), (1.8, -1), (1.8, -40)], 5.2, -1.6), look(3, 3)))
        out.append(Helper('medium', 'pass1', trail([(-14, 44), (-11, 30), (-12, 20), (-20, 15), (-46, 15)], 5.6, .4), look(4, 3)))
        out.append(Helper('small', 'pass2', trail([(11, 5), (10.5, 14), (9.6, 22), (10.5, 30), (11, 44)], 4.4, -.6), look(5, 3)))
        for i, (name, place) in enumerate((('small', (3.85, 19.2, 92)), ('small', (3.6, 25.6, 84)), ('medium', (-4.15, 26.0, -88)), ('small', (-5.4, 30.6, -40)), ('medium', (-4.3, 18.9, -92)), ('small', (6.1, 27.6, 62)), ('small', (6.0, 17.4, 66)), ('small', (-8.4, 21.6, -96)))):
            on = lambda t, n={'small': 8.5, 'medium': 8.8}[name], i=i: {s: ((v * 1.7, 2.6 + 1.6 * abs(math.sin(ACHE * (1.1 + .1 * (i % 4)) * t + i + (v > 0) * 1.6)), -n), .9 * (1 - ramp(t, 9, 10))) for s, v in (('l', 1), ('r', -1))}  # noqa: E731
            x, z, a = place
            w, z2 = (1 if x > 0 else -1), z - (2.7 if i < 5 else 0.0)                 # those who touch her step along with her; when she is past they look after her
            out.append(Helper(name, f'crowd{i}', keyed([(0, place), (1.35 + .05 * i, place), (2.8 + .05 * i, (x, z2, a)), (8.4 + .3 * i, (x, z2, a)), (10.0 + .3 * i, (x + w * .5, z2 - 1.2, w * (12 + 4 * i))), (30, (x + w * .5, z2 - 1.2, w * (12 + 4 * i)))]), look(10 + i, 5), feel=on))
        return out

    def pose_at(self, t):
        for w in self.workers:
            w.now_t = t
        out = {w.a.label: w.pose(t) for w in self.workers}
        out['queen'] = self.queen.pose(t)
        out['crumbs'] = self.crumbs.pose(t)
        return out


# --- the second stage: the bend -----------------------------------------------------------------------------------------
ROUND = 6.5 * U                                     # how wide she takes it


def corner(s):
    """Straight along -z to the corner, a quarter circle to her left, then along -x. s 0: where the circle begins."""
    if s <= 0:
        return 0.0, ROUND - s
    q = ROUND * math.pi / 2
    if s >= q:
        return -ROUND - (s - q), 0.0
    a = s / ROUND
    return -ROUND + ROUND * math.cos(a), ROUND - ROUND * math.sin(a)


_round = Line([(-2, -31.0), (0, -24.0), (.6, -21.8), (2.6, -13.6), (3.1, -11.9), (4.4, -7.4), (7.8, 5.4), (9.8, 13.2)])


class Bend:
    """The bend with its roof off; its own clock, from 0."""

    def __init__(self):
        shift = 13.5 * U                            # where her chest is as the head of the scene's clock starts
        way = lambda t: _round(t) * U + shift  # noqa: E731
        self.queen = q = Crawl(corner, way, END - BEND + 1, door=False, tuck=lambda t: 1.0)

        def acts(t):
            into = bump(t, .9, 3.2, .6)
            feel = {}
            for i, s in enumerate('lr'):
                w = 1 if s == 'l' else -1
                feel[s] = ((w * (3.0 + .4 * math.sin(5 * t + i)) + 1.1 * into, 1.6 + 1.2 * abs(math.sin(7 * t + 1.6 * i)), -15.3), .85)
            return {'head': (3, 10 * into, 0), 'chest': (0, 4 * into, 0), 'feel': feel}
        q.acts = acts

        def follow(offset, side, wob=0.0):
            """On the same way as she, so far before or behind her chest (pixels), and so far to the left of its middle."""
            def f(t):
                s = way(t) + offset * U
                (x, z), (x1, z1) = corner(s - 1.2 * U), corner(s + 1.2 * U)
                a = facing(x1 - x, z1 - z)
                m, r = corner(s), math.radians(a)
                d = (side + wob * math.sin(.9 * t + offset)) * U
                return m[0] - d * -math.cos(r), m[1] - d * math.sin(r), a
            return f
        look = lambda k, much=5: lambda t: dict(head=(2 * math.sin(2.1 * t + k), much * math.sin(1.7 * t + k), 0), belly=(1.5 * math.sin(3 * t + k), 0, 0))  # noqa: E731
        lead = [Helper('medium', 'lead0', follow(11.6, 1.2, .3), look(0)), Helper('medium', 'lead1', follow(15.0, -1.4, .3), look(1)), Helper('small', 'lead2', follow(18.4, .8, .4), look(2))]
        trail_ = [Helper('medium', 'after0', follow(-19.4, 1.1, .3), look(3)), Helper('medium', 'after1', follow(-22.6, -1.3, .3), look(4)), Helper('small', 'after2', follow(-25.6, .6, .5), look(5))]

        # one little worker stands in the corner's pocket and feels each plate as it goes by
        def pats(t):
            beat = lambda i: .5 + .5 * math.sin(ACHE * 1.7 * t + math.pi * i)  # noqa: E731
            return {'l': ((1.3, 2.6 + 2.0 * beat(0), -8.7), 1 - ramp(t, 7.3, 7.7)), 'r': ((-1.3, 2.6 + 2.0 * beat(1), -8.7), 1 - ramp(t, 7.3, 7.7))}

        def nod(t):
            near = bump(t, 1.2, 6.6, .5)
            return dict(head=(6 * near + 2 * math.sin(3 * t), 7 * math.sin(1.4 * t), 0), pitch=5 * near, belly=(3 * math.sin(2.6 * t), 0, 0), up=.2 * near)
        def corner_(t):                             # and when the last has gone by, she turns and looks after her
            k = ramp(t, 7.4, 9.0)
            return mix((1.0 * U, -1.0 * U, 135 - 3 * math.sin(.8 * t)), (.6 * U, -1.0 * U, 98.0), k)
        warden = Helper('small', 'warden', corner_, nod, feel=pats)
        little = Seat('small', 'little', q, (0, 4.42, -8.0), lambda t: dict(up=-.15, head=(4, 12 * math.sin(1.5 * t), 0), belly=(2 * math.sin(2.4 * t), 0, 0), feelers=((10 + 8 * math.sin(5 * t), 14), (10 + 8 * math.sin(5 * t + 2), 14))))
        self.workers = [*lead, *trail_, warden, little]
        self.actors = [q.a, *(w.a for w in self.workers), *bend_ground()]

    def pose_at(self, t):
        for w in self.workers:
            w.now_t = t
        out = {w.a.label: w.pose(t) for w in self.workers}
        out['queen'] = self.queen.pose(t)
        return out


# --- the cameras --------------------------------------------------------------------------------------------------------
CUT = 5.35                                          # from outside to the side that is cut open


def eye(t):
    if t < CUT:                                     # outside: the tree, the hole, everybody; slowly nearer
        k = ramp(t, .2, 5.2)
        return {'from': mix((43.0 * U, 25 * U, 50.0 * U), (28.0 * U, 12.5 * U, 31 * U), k), 'to': mix((-3.0 * U, 7.5 * U, 10.5 * U), (-.5 * U, 4.0 * U, 6.5 * U), k), 'fov': 34}
    if t < BEND:                                    # the side cut open
        z = K([(CUT, 5.0), (8.0, 1.0), (10.2, -.5), (13.6, -1.5), (17.6, -12.5)], t)
        far = K([(CUT, 44), (8.0, 37), (10.6, 30), (12.9, 29), (14.2, 34), (17.6, 42)], t)
        return {'from': (far * U, (7.5 + far * .13) * U, (z + far * .30) * U), 'to': (0, 3.6 * U, z * U), 'fov': 32}
    t -= BEND
    k, up = ramp(t, 1.8, 7.0), ramp(t, .1, 2.2)
    way = mix((30 * U, 33 * U, 15 * U), mix((17 * U, 41 * U, 11 * U), (13 * U, 41 * U, 6 * U), k), up)
    return {'from': way, 'to': mix((0.0, 1.0 * U, 9.0 * U), mix((-2.0 * U, 0.0, 6.0 * U), (-6.5 * U, 0.0, 1.0 * U), k), up), 'fov': 34}


def near(t):
    """Close to the lip."""
    if t >= BEND:
        return {'from': (8 * U, 27 * U, 12 * U), 'to': (-2.5 * U, 1 * U, 2.0 * U), 'fov': 32}
    z = K([(8, .6), (POP, -.6), (POP + .5, -1.2)], t)
    return {'from': (19 * U, 9.5 * U, (z + 12.5) * U), 'to': (0, 2.9 * U, (z + .7) * U), 'fov': 32}


class Stage(cf.Stage):
    """The film stage with the sun over our shoulder. low: how deep the plain lies (the cut-open ground stands on it)."""

    def __init__(self, actors, low=0.0, light=1.0, **kw):
        self.low, self.light = low, light
        super().__init__(actors, **kw)

    def __enter__(self):
        page = cf.PAGE
        for a, b in (('sun.position.set(-90,150,-70)', 'sun.position.set(125,120,72)'), ('0xfdf6ea,0x9c8c66,GPX>1?0.9:0.66', '0xfdf6ea,0xb8a488,'+str(self.light)), ('gr.position.y=-0.02', f'gr.position.y={-self.low - .3}'),
                     ('s.left=-90;s.right=90;s.top=90;s.bottom=-90', 's.left=-130;s.right=130;s.top=130;s.bottom=-130'), ('s.far=400', 's.far=500')):
            assert a in page, a
            page = page.replace(a, b)
        old, cf.PAGE = cf.PAGE, page
        try:
            return super().__enter__()
        finally:
            cf.PAGE = old


class Film:
    """The three shots, each with its stage; made when first needed."""

    def __init__(self, size=(1280, 720), black=False):
        self.size, self.black, self.made = size, black, {}

    def shot(self, t):
        return 'out' if t < CUT else 'door' if t < BEND else 'bend'

    def picture(self, t, view=eye, shot=None):
        n = shot or self.shot(t)
        if n not in self.made:
            s = Bend() if n == 'bend' else Door(n == 'door')
            st = Stage(s.actors, low=0.0 if n == 'out' else 2 * C if n == 'door' else C, light=.8 if n == 'bend' else 1.0, cams=[], size=self.size, ground=U, black=self.black)
            self.made[n] = (s, st.__enter__())
        s, st = self.made[n]
        c = view(t)
        return st.pictures(s.pose_at(t - (BEND if n == 'bend' else 0.0)), cams=[{'from': list(c['from']), 'to': list(c['to']), 'fov': c['fov']}])[0]

    def __enter__(self):
        return self

    def __exit__(self, *_):
        for _, st in self.made.values():
            st.__exit__()


KEYS = [(.6, 'she waits'), (3.0, 'feels the lip'), (4.6, 'draws her legs in'), (5.8, 'her head goes in'), (7.6, 'they pull'), (8.8, 'the first plate'), (10.0, 'the next one'), (11.8, 'she sticks: heave'), (12.35, 'wiggles'), (POP + .1, 'pops through'),
        (POP + .5, 'everybody falls about'), (15.6, 'on she goes'), (18.8, 'into the bend'), (20.4, ''), (22.0, 'joint by joint'), (23.6, '')]


def sheet(out, name, times, cols=4, view=eye, size=(960, 540), black=False, titles=None, scale=1.0, shot=None):
    w, h = (round(v * scale) for v in size)
    im = Image.new('RGB', (w * cols, h * math.ceil(len(times) / cols)))
    with Film(size, black) as f:
        for i, t in enumerate(times):
            p = f.picture(t, view, shot).resize((w, h), Image.LANCZOS)
            ImageDraw.Draw(p).text((8, 6), f'{t:.2f}' + ('  ' + titles[i] if titles else ''), fill=(0, 0, 0) if black else (255, 255, 255), font=cf.font(18))
            im.paste(p, (w * (i % cols), h * (i // cols)))
    path = Path(out) / f'squeeze-{name}.jpg'
    im.save(path, quality=90)
    print(path)


def shoot(out, what, a, b, k=1.0, view=eye, fps=60):
    word = 'The queen squeezes in   ' + ('real speed' if k == 1 else f'{k:g} times slower')
    path = Path(out) / f'squeeze-{what}.mp4'
    ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', str(fps), '-i', '-', '-c:v', 'libx264', '-crf', '17', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', str(path)], stdin=subprocess.PIPE)
    f = cf.font(18)
    with Film() as film:
        for i in range(round((b - a) * k * fps)):
            im = film.picture(a + i / fps / k, view)
            d = ImageDraw.Draw(im)
            d.rectangle([0, im.height - 28, 22 + d.textlength(word, font=f), im.height], fill=(28, 26, 24))
            d.text((10, im.height - 26), word, font=f, fill=(240, 236, 228))
            b_ = io.BytesIO()
            im.save(b_, 'JPEG', quality=94)
            ff.stdin.write(b_.getvalue())
    ff.stdin.close()
    if ff.wait():
        raise SystemExit('ffmpeg could not make the video')
    print(path)


# --- the checks ---------------------------------------------------------------------------------------------------------
def solid(actors):
    """The cubes of soil and wood on a stage."""
    return set().union(*(a.cells for a in actors if isinstance(a, ht.Soil)))


def check(t0=START, t1=END, fps=30):
    """In numbers: feet that slide or fall short, bodies in the soil, bodies in each other. Prints the worst of each, in pixels of a block."""
    most, made = {}, {}

    def note(what, value, where, t):
        if value > most.get(what, (0,))[0]:
            most[what] = (round(value, 3), where, round(t, 2))
    last = {}
    for f in range(round(t0 * fps), round(t1 * fps)):
        t = f / fps
        n = 'out' if t < CUT else 'door' if t < BEND else 'bend'
        if n not in made:
            s = Bend() if n == 'bend' else Door(n == 'door')
            cells = solid(s.actors)
            if n == 'door':                         # the walls that are cut away for us are there all the same
                cells |= {q for a in door_ground(False) if isinstance(a, ht.Soil) for q in a.cells} - {(x, y, -5) for x in TUNNEL for y in (0, 1)}      # (the dark at its end is only for the eye)
            made, last = {n: (s, {w.a.label: w.a.data()['bones'] for w in [s.queen, *s.workers]}, cells)}, {}
        s, data, cells = made[n]
        clock = t - (BEND if n == 'bend' else 0)
        out = s.pose_at(clock)
        B = {}
        for w in [s.queen, *s.workers]:
            a, name = w.a, w.a.label
            if a.hidden:
                B[name] = []
                continue
            on_her = isinstance(w, (Rider, Seat))
            B[name] = sw.boxes(a, out[name], data[name])
            for k, off in dw.TRIPOD.items():
                on = (w.strides(clock) + off) % 1 <= dw.DOWN
                q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], out[name])
                if on and last.get((name, k), (0,))[0] and not on_her:
                    note(f'{name}: a planted foot slides', math.dist(q, last[name, k][1]) / U, k, t)
                last[name, k] = (on, q)
            for k, v in w.missed.items():
                note(f'{name}: a foot falls short', abs(v) * a.size / U, k, t)
            for bone, o, e in B[name]:
                for i in range(8):
                    p = [o[j] + sum(e[g][j] for g in range(3) if i >> g & 1) for j in range(3)]
                    if tuple(math.floor(v / C) for v in p) in cells:
                        d = min(min(v % C, C - v % C) for v in p) / U
                        if d > .02:
                            note(f'{name}: in the soil, ' + bone.split('_')[0], d, (bone, *(round(v / U, 1) for v in p)), t)
        body = {}
        for k, v in B.items():                      # with the middle and the reach of each box, so that most need no closer look
            body[k] = [(bone, o, e, [o[i] + (e[0][i] + e[1][i] + e[2][i]) / 2 for i in range(3)], sum(c * c for a in e for c in a) / 4) for bone, o, e in v if not bone.startswith('antenna')]
        close = lambda p, q: (p[0] - q[3][0]) ** 2 + (p[1] - q[3][1]) ** 2 + (p[2] - q[3][2]) ** 2 < q[4]  # noqa: E731
        far = {'queen': 13 * U, 'soldier': 4 * U}
        names = {w.a.label: w.a for w in [s.queen, *s.workers]}
        for x in B:
            for y in B:
                if x == y or math.dist(names[x].at, names[y].at) > far.get(names[x].name, 2.2 * U) + far.get(names[y].name, 2.2 * U):
                    continue
                for bone, o, e, *_ in body[x]:
                    if x == 'queen':
                        continue
                    for u in (.05, .5, .95):        # points along the middle of each piece
                        m = max(range(3), key=lambda i: sum(v * v for v in e[i]))
                        p = [o[j] + sum(e[g][j] * (u if g == m else .5) for g in range(3)) for j in range(3)]
                        for box in body[y]:
                            d = close(p, box) and sw.depth(p, box) / U
                            if d:
                                note(f'{x} in {y}', d, (bone, box[0]), t)
        if n == 'door':
            for i, (t2, p, q, size, *_) in enumerate(s.crumbs.all):
                if clock > t2:
                    c = out['crumbs'][f'c{i}'][1]
                    for box in body['queen']:
                        if close(c, box):
                            note('a crumb in the queen', sw.depth(c, box) / U, box[0], t)
    for k, v in sorted(most.items(), key=lambda q: -q[1][0]):
        print(f'{v[0]:6.3f}  {k}  {v[1]}  at {v[2]}')


def join(out, names):
    """The pieces, in order, as the film in the repository."""
    lst = Path(out) / 'join.txt'
    FILM.parent.mkdir(parents=True, exist_ok=True)
    lst.write_text(''.join(f"file 'squeeze-{x}.mp4'\n" for x in names))
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(lst), '-c:v', 'libx264', '-crf', '22', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(FILM)], check=True)
    print(FILM, FILM.stat().st_size // 1024, 'KB')


if __name__ == '__main__':
    out = sys.argv[1]
    for what in sys.argv[2:] or ['keys']:
        name, _, arg = what.partition('=')
        span = [float(x) for x in arg.split('-')] if '-' in arg and name != 'join' else None
        if name in ('keys', 'black'):
            sheet(out, name, [t for t, _ in KEYS], black=name == 'black', titles=[w for _, w in KEYS] if name == 'keys' else None, scale=.6)
        elif name in ('at', 'near'):
            ts = [float(x) for x in arg.split(',')]
            sheet(out, name + arg.split(',')[0], ts, min(2 if len(ts) < 5 else 3, len(ts)), view=near if name == 'near' else eye)
        elif name == 'film':
            shoot(out, 'film' + arg, *(span or (START, END)))
        elif name == 'slow':
            shoot(out, 'slow' + arg, *(span or (8.3, 14.3)), 2.5, near)
        elif name == 'check':
            check(*(span or (START, END)))
        elif name == 'join':
            join(out, arg.split(','))
