"""Driver ants, 7 of 10: the queen. She walks, halts, her long belly comes down after her, she breathes, lays one egg, and a small
nurse feels it, means to take it, feels it once more, and carries it off.   docs/plans/driver-ants-ten/queen.md
What is true (Schneirla on army ant queens): she stops at once, stands on all six with the belly's underside on the ground, it
shivers, waves run down it from the front, and the egg slides out over a small shelf under the tip.

    python tools/driver_ants_queen.py OUT [keys|black|check|check1|check2|sheet|end|lay|film|slow|join]      check1 and check2: its halves; film and slow, then join: the finished queen.mp4

    actors, pose_at, seconds = scene()          pose_at(t) -> {label: pose}; it also puts everybody in her place
    Queen, QueenWalk                            her belly's seven joints, her weight, and feelers that reach the ground
"""
import math
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import motion_kit as mk  # noqa: E402
from driver_ants_road import jaw_point  # noqa: E402
from driver_ants_walk import DOWN, GAITS, TRIPOD, Walk, heading_path, smooth  # noqa: E402

SPINE = ('petiole', 'gaster_1', 'gaster_2', 'gaster_3', 'gaster_4', 'gaster_5', 'terminal')
GAIT = dict(period=1.0, travel=4.0, lift=.9, up=.34, touch=(2.5, 15.1), head=-11, chest=0, heavy=.6)
EGG = .42                                           # the egg's size (a pick): a third as long as the nurse who carries it
HZ = 120
WIDE = (.6, 1.6)                                     # her hind feet: so much further out and forward than in the model

# --- the story's times, in seconds -------------------------------------------------------------------------------------
STOP = (1.8, 2.4)                                   # the queen's halt
SHIVER = (3.8, 4.6)
WAVES = ((4.2, .6), (4.9, 1.0))                     # when a wave starts at the waist, and how strong
RUN = 1.0                                           # how long a wave takes to the tip
DIP = (4.5, 5.4, 6.45, 7.4)                         # the tip goes down, is down, lets go, is up again
OUT = (5.5, 6.25)                                   # the egg comes out along the shelf
LAID = 6.45                                         # and lies on the ground
COME = (6.4, 7.05)                                  # the nurse steps in
FEEL1 = (7.05, 7.85)
ALMOST = (7.85, 8.2, 8.45)                          # she goes to take it, stops, draws back
FEEL2 = (8.4, 9.2)
REACH, GRIP, UP = 9.2, 9.55, 9.95                   # her jaws go to it, have it, lift it
AWAY = 9.95
SECONDS = 12.0


def ramp(t, a, b):
    return smooth((t - a) / (b - a))


def bump(t, a, b, soft=.25):
    """0, up to 1 and back to 0 again, between a and b."""
    return ramp(t, a, a + soft) * (1 - ramp(t, b - soft, b))


def mix(a, b, k):
    return tuple(x + (y - x) * k for x, y in zip(a, b))


class Acting(da.Ant):
    """An ant whose walk can be added to: .more is what is put on top of the walk's own words."""
    more = None

    def pose(self, **kw):
        for k, v in (self.more or {}).items():
            old = kw.get(k)
            kw[k] = v if old is None else tuple(a + b for a, b in zip(old, v)) if isinstance(old, tuple) else old + v
        return super().pose(**kw)


class Queen(Acting):
    """Her belly has seven joints of its own (the kit knows two). spine: the turns (tail down, to her left, roll) of each."""
    spine = ((0, 0, 0),) * 7
    swell = (1.0,) * 7
    FLOOR, SOFT = -.085, .09                        # her units: where the belly is held up, and how softly (that lifts it a little: it rests at about .05)

    def pose(self, **kw):
        p = super().pose(**kw)
        p.pop('gaster_front'), p.pop('gaster_back')
        was = 1.0
        for i, b in enumerate(SPINE):
            r = list(self.spine[i])
            s = self.swell[i] / was                 # a child is swollen with its parent: undone here
            was = self.swell[i]

            def put(r):
                p[b] = ((-r[0], -r[1], r[2]), (0, 0, 0), (s, s, 1.0))
                return self.low(b, p)
            for _ in range(9):                      # the ground holds it up: turned until its underside only rests there
                y = put(r)
                want = self.FLOOR + self.SOFT * math.log1p(math.exp(min(60, (y - self.FLOOR) / self.SOFT)))
                if want - y < .004:
                    break
                slope = (put([r[0] - 1, r[1], r[2]]) - y)
                if slope < .005:
                    break
                r[0] -= min(8.0, (want - y) / slope)
            put(r)
        return p

    def low(self, bone, pose):
        if bone not in self.__dict__.setdefault('_under', {}):      # its own rear half, and the front half of the next one
            def points(name, way):
                pts = [q for b in self.data()['bones'] if b['name'] == name for c in b['cubes'] for q in c['c']]
                mid = (min(q[2] for q in pts) + max(q[2] for q in pts)) / 2
                y0 = min(q[1] for q in pts)
                return [q for q in pts if q[1] < y0 + 1.2 and (q[2] - mid) * way >= 0]
            i = SPINE.index(bone)
            self._under[bone] = points(bone, 1 if i < 5 else 0) + (points(SPINE[i + 1], -1) if i < 6 else [])
        xf = self.model.transforms(pose, self.model.chain(bone))
        steps = self.model._steps(bone, xf)
        return min(da.lab.place(steps, q)[1] for q in self._under[bone])


class QueenWalk(Walk):
    """The shared walk, with her weight: the belly is carried just clear of the ground, tilts from side to side, follows round a
    bend along the way she went, and comes down when she stops, the front of it first."""

    def __init__(self, ant, path, pace, seconds=30.0):
        super().__init__(ant, path, pace, **GAIT)
        self.seconds = seconds
        # her hind feet stand wider than the model's, or the thighs brush the belly
        self.wide = {(ant.tip[k][0], -ant.tip[k][2]): (ant.tip[k][0] + w * WIDE[0], -ant.tip[k][2] + WIDE[1]) for k, w in (('l3', 1), ('r3', -1))}
        self.acts = []                              # functions of (t, spine, swell) that change the lists: laying
        n0 = [ant.pivot[b] for b in SPINE]
        self.lag = [.7 * (q[2] + 8) / GAIT['travel'] for q in n0]     # strides behind her chest each joint is
        self._weigh()

    def out(self, state, p):
        return super().out(state, self.wide.get(p, p))

    def go(self, t):
        return smooth(self.pace(t) / .6) if self.pace else 1.0

    def _weigh(self):
        """Springs, worked out once: each joint of the belly slower and later than the one before it."""
        carried = (-1.6, -1.8, .3, 1.4, 2.8, 4.2, 5.5)       # she holds it up from the waist, and it hangs down behind
        lying = (3.0, 1.0, .5, .8, 1.6, 2.2, 2.0)            # let down: more than the ground allows, so it lies on it
        val = [[c, 0.0, 0.0] for c in carried]
        vel = [[0.0] * 3 for _ in SPINE]
        body, bv = [0.0, 0.0], [0.0, 0.0]           # her own sinking and her small lurch forward as she stops
        self.springs = []
        before = 1.0
        for i in range(round((self.seconds + 2) * HZ)):
            t = -2 + i / HZ
            g, n = self.go(t), self.strides(t)
            H = [self.path(t)[2]] + [self.path(self.when(n - k))[2] for k in self.lag]
            for j in range(7):
                late = .10 + .07 * j
                step = math.sin(2 * math.pi * (2 * (n - late) - .5 * DOWN))
                side = math.sin(2 * math.pi * (n - late - .5 * DOWN))
                goal = (carried[j] * g + lying[j] * (1 - g) + g * (.5 + .3 * j) * step,
                        H[j] - H[j + 1] + g * (-1.7 if j < 3 else 1.1) * side,
                        g * (2.0 if j == 1 else .7) * side)
                w = (10.5 - .7 * j, 8.0 - .4 * j, 6.0)
                for a in range(3):
                    vel[j][a] += (w[a] ** 2 * (goal[a] - val[j][a]) - 2 * (.42 if a == 0 else .65) * w[a] * vel[j][a]) / HZ
                    val[j][a] += vel[j][a] / HZ
            pull = (self.pace(t) - before) * HZ if self.pace else 0.0
            before = self.pace(t) if self.pace else 1.0
            for a, (goal, w, z) in enumerate(((-.54 * (1 - g), 8.5, .5), (-.10 * pull, 8.0, .5))):
                bv[a] += (w * w * (goal - body[a]) - 2 * z * w * bv[a]) / HZ
                body[a] += bv[a] / HZ
            self.springs.append(([tuple(v) for v in val], tuple(body)))

    def pose(self, t):
        f = min(max((t + 2) * HZ, 0), len(self.springs) - 1.001)
        i, k = int(f), f - int(f)
        (s0, b0), (s1, b1) = self.springs[i], self.springs[i + 1]
        spine, sink = [list(mix(a, b, k)) for a, b in zip(s0, s1)], mix(b0, b1, k)
        still = 1 - self.go(t)
        breath = [.5 + .5 * math.sin(2 * math.pi * t / 2.5 - .75 * j) for j in range(7)]
        swell = [1 + (.012 + .026 * still) * b * (0 if j == 0 else .5 if j in (1, 6) else 1) for j, b in enumerate(breath)]
        self.a.more = dict(up=sink[0] + .05 * still * math.sin(2 * math.pi * t / 2.5 + .6), slide=(0.0, sink[1]),
                           head=(1.6 * still * math.sin(2 * math.pi * t / 2.5 - .4), 3.0 * still * math.sin(1.3 * t), 0))
        for act in self.acts:
            self.a.more['up'] += act(t, spine, swell) or 0
        self.a.spine, self.a.swell = [tuple(s) for s in spine], swell
        self.t = t
        return super().pose(t)

    def _reach(self, p, s, goal, lead):
        """Her feelers are folded back in the model, so the shared search never gets them down. Here: elbow up and outwards, tip on
        the ground. Standing still she goes on feeling about, one feeler and then the other."""
        a, w, f = self.a, 1 if s == 'l' else -1, da.SIDE[s]
        k = 1 - self.go(self.t)
        if k > 0:
            goal = mix(goal, about(self.t, 0 if s == 'l' else 1, w, (2.5, 15.0), (.7, .5), 1.5), k)
        goal = (goal[0], goal[1] + .26, goal[2])    # what is put there is the middle of the last piece, and it has a length
        one, two = f'antenna_{f}_1', f'antenna_{f}_2'
        root, knee0, tip0 = a.pivot[one], a.pivot[two], self.tip[s][1]
        o = a.model.world('head', (0, 0, 0), p)
        R = da.tr([da.sub(a.model.world('head', e, p), o) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])
        to = da.app(da.tr(R), da.sub(goal, o))
        a0, b0 = da.sub(knee0, root), da.sub(tip0, knee0)
        knee, tip, _ = mk.two_bone(root, mk.vlen(a0), mk.vlen(b0), to, [w * .9, .75, -.1], reach=.99)
        n0, n1 = da.cross(a0, b0), da.cross(da.sub(knee, root), da.sub(tip, knee))
        r1 = da.mul(da.frame(da.sub(knee, root), n1), da.tr(da.frame(a0, n0)))
        r2 = da.mul(da.frame(da.sub(tip, knee), n1), da.tr(da.frame(b0, n0)))
        p[one] = (da.euler(r1), (0, 0, 0), (1, 1, 1))
        p[two] = (da.euler(da.mul(da.tr(r1), r2)), (0, 0, 0), (1, 1, 1))


def about(t, seed, side, mid, spread, every):
    """A feeler feeling about while its ant stands: it rests on one spot, lifts, and is put on another. A goal in her units."""
    u = t / every + .5 * seed
    n = math.floor(u)

    def spot(n):
        q = [math.sin(12.9898 * (n + 17 * seed) + 78.2 * i) * 43758.5453 % 1 for i in (1, 2)]
        return side * (mid[0] + spread[0] * (2 * q[0] - 1)), mid[1] + spread[1] * (2 * q[1] - 1)
    k = smooth((u - n - .45) / .55)
    x, f = mix(spot(n), spot(n + 1), k)
    return x, .15 + 1.1 * math.sin(math.pi * k), -f


# --- laying -------------------------------------------------------------------------------------------------------------
def laying(t, spine, swell):
    """On top of the breathing: a shiver, two waves from the waist to the tip, and the tip going down to the ground."""
    shake = bump(t, *SHIVER, soft=.35)
    for j in range(3, 7):
        spine[j][1] += .38 * shake * math.sin(2 * math.pi * 8 * t - .8 * j)
    for start, much in WAVES:
        for j in range(1, 7):
            u = (t - start - RUN * (j - 1) / 6) / .42       # the wave is about two plates long
            if -1 < u < 1:
                b = (.5 + .5 * math.cos(math.pi * u)) * much
                swell[j] += .09 * b * (.6 if j in (1, 6) else 1)
    d = ramp(t, DIP[0], DIP[1])
    press = .05 * math.sin(2 * math.pi * 1.4 * (t - DIP[1])) * bump(t, DIP[1], DIP[2])
    # letting go: the whole belly lifts off the egg from the waist, then the tip uncurls, and last the arch goes down
    arch, curl = d * (1 - ramp(t, DIP[2] + .3, DIP[3] + 1.0)), d * (1 - ramp(t, DIP[2] + .15, DIP[3])) + d * press
    off = ramp(t, DIP[2] - .05, DIP[2] + .37) * (1 - ramp(t, DIP[2] + .6, DIP[2] + 2.0))
    for j, a in enumerate((-4.0, -6.0, -4.0, 2.0)):
        spine[j][0] += a * arch
    for j, a in enumerate((9.0, 13.0, 26.0)):
        spine[4 + j][0] += a * curl
    spine[0][0] -= 3.0 * off
    spine[1][0] -= 2.0 * off
    # she keeps the tip up out of the nurse's way until the egg is gone
    kept = ramp(t, DIP[2] + .3, DIP[3]) * (1 - ramp(t, AWAY + 1.0, AWAY + 1.9))
    for j, a in enumerate((-2.0, -5.0, -9.0)):
        spine[4 + j][0] += a * kept
    return .3 * arch


def egg_frame(q, pose, u):
    """The egg on the shelf under her tip, u 0 (inside her) to 1 (off its end): its middle on the stage, and its turn."""
    m = q.world('terminal', (0, 2.42 - .04 * u, 15.55 + 1.95 * u), pose)
    return m, turned(q, 'terminal', pose)


def turned(a, bone, pose):
    """How a bone is turned on the stage, as a matrix."""
    o = a.world(bone, (0, 0, 0), pose)
    return da.tr([[c / a.size for c in da.sub(a.world(bone, e, pose), o)] for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])


def blend(A, B, k):
    """A turn on its way from A to B."""
    m = da.mul(da.tr(A), B)
    c = max(-1.0, min(1.0, (m[0][0] + m[1][1] + m[2][2] - 1) / 2))
    ang = math.acos(c)
    if ang < 1e-5:
        return B
    ax = [(m[2][1] - m[1][2]), (m[0][2] - m[2][0]), (m[1][0] - m[0][1])]
    x, y, z = (v / (2 * math.sin(ang)) for v in ax)
    a = ang * k
    C, S, V = math.cos(a), math.sin(a), 1 - math.cos(a)
    return da.mul(A, [[C + x * x * V, x * y * V - z * S, x * z * V + y * S], [y * x * V + z * S, C + y * y * V, y * z * V - x * S],
                      [z * x * V - y * S, z * y * V + x * S, C + z * z * V]])


def set_down(body, m, R):
    """Puts a loose thing with its middle at m, turned R; returns its pose."""
    mid = body.pivot['body']
    body.yaw, body.at, body.lift = 0.0, (m[0] - mid[0] * body.size, m[2] - mid[2] * body.size), m[1] - mid[1] * body.size
    return {'body': (da.euler(R), (0, 0, 0), (1, 1, 1))}


# --- the nurse ------------------------------------------------------------------------------------------------------------
class NurseWalk(Walk):
    """The shared walk; what her feelers do beside it is told by .want: side -> (goal in her units, how much)."""
    want = None

    def _reach(self, p, s, goal, lead):
        g, k = (self.want or {}).get(s, (goal, 0.0))
        super()._reach(p, s, mix(goal, g, k), lead)


class Way:
    """A way from how fast she goes (stage units a second, below 0: backwards) and where she faces, over time."""

    def __init__(self, speed, facing, end, full, t0=-2.0, t1=14.0, n=240):
        self.t0, self.n, self.facing, self.speed, self.full = t0, n, facing, speed, full
        x = z = 0.0
        self.at = []
        for i in range(round((t1 - t0) * n) + 1):
            self.at.append((x, z))
            t = t0 + (i + .5) / n
            a, v = math.radians(facing(t)), speed(t) / n
            x, z = x - math.sin(a) * v, z - math.cos(a) * v
        # end: (time, x, z), a place she is to be at
        x, z = self._raw(end[0])
        self.off = (end[1] - x, end[2] - z)

    def _raw(self, t):
        f = min(max((t - self.t0) * self.n, 0), len(self.at) - 1.001)
        i = int(f)
        return mix(self.at[i], self.at[i + 1], f - i)

    def __call__(self, t):
        x, z = self._raw(t)
        return x + self.off[0], z + self.off[1], self.facing(t)

    def pace(self, t):
        turn = math.radians(abs(self.facing(t + .04) - self.facing(t - .04)) / .08) * 3.2
        return min(1.0, math.hypot(self.speed(t), turn) / self.full)


def scene():
    full = Walk.speed(da.Ant('queen'), **GAIT)
    queen, nurse, egg = Queen('queen'), Acting('small', label='nurse'), da.Body('egg', size=EGG)

    def pace(t):
        return 1 - ramp(t, *STOP)

    def facing(t):
        return 15 * (1 - ramp(t, -.2, 2.2))
    first = heading_path(facing, full, pace=pace)
    x, z, _ = first(STOP[1] + 1)
    way = heading_path(facing, full, start=(-x, -z - 44), pace=pace)
    qw = QueenWalk(queen, way, pace, SECONDS + 1)
    qw.acts.append(laying)

    # where the egg will lie: straight off the end of the shelf
    p = qw.pose(OUT[1])
    m, R = egg_frame(queen, p, 1.0)
    box = [c for b in egg.data()['bones'] for q in b['cubes'] for c in q['c']]
    half = [max(abs(c[i] - egg.pivot['body'][i]) for c in box) * EGG for i in range(3)]
    back = [R[0][2], R[2][2]]                       # which way the shelf points along the ground
    egg_yaw = math.degrees(math.atan2(back[0], back[1]))
    size = math.hypot(*back)
    lies = (m[0] + back[0] / size * .8, half[1], m[2] + back[1] / size * .8)
    flat = da.rot((0, egg_yaw, 0))
    end = (lies[0] + back[0] / size * half[2] * .62, half[1] * 1.0, lies[2] + back[1] / size * half[2] * .62)     # the end she takes it by

    # the nurse comes from behind, stands so that her jaws are just short of the egg, turns to her left and goes
    look = -34.0
    nfull = Walk.speed(nurse)

    def nface(t):
        return look + 12 * (1 - ramp(t, 1.5, 2.8)) - 118 * ramp(t, AWAY + .05, AWAY + 1.6)

    def nspeed(t):
        come = 6.2 / (COME[1] - COME[0]) * bump(t, COME[0], COME[1], soft=.2)
        return (nfull * (1 - ramp(t, 2.3, 2.8)) + come * .75 - 3.2 * bump(t, AWAY, AWAY + .55, soft=.2) + nfull * ramp(t, AWAY + .6, AWAY + 1.3))
    a = math.radians(look)
    stand = 9.0 * nurse.size                        # from her middle to the egg's end: her jaws are 7.3 ahead of it, her feelers reach 9.5
    at = (end[0] + math.sin(a) * stand, end[2] + math.cos(a) * stand)
    nway = Way(nspeed, nface, (COME[1] + .2, *at), nfull)
    # small steps by the egg: in to take it, back to feel it once more, in again (when, how far; stage units)
    steps = ((ALMOST[0], ALMOST[1], .42), (ALMOST[1] + .06, FEEL2[0] + .2, -.62), (REACH, GRIP - .03, .86))

    def nurse_way(t):
        x, z, h = nway(t)
        d = sum(far * ramp(t, a0, a1) for a0, a1, far in steps)
        return x - math.sin(a) * d, z - math.cos(a) * d, h

    def nurse_pace(t):                              # too short for her stride: quick little steps
        return max(nway.pace(t), *(.95 * bump(t, a0 - .03, a1 + .03, soft=.1) for a0, a1, _ in steps))
    nw = NurseWalk(nurse, nurse_way, nurse_pace)

    def words(t):
        """What the nurse does on top of the walk (and never with her feet: they stand)."""
        near = ramp(t, COME[0] + .3, COME[1] + .1) * (1 - ramp(t, UP - .3, UP + .1))
        almost = ramp(t, *ALMOST[:2]) * (1 - ramp(t, ALMOST[1] + .08, ALMOST[2]))
        reach = ramp(t, REACH, GRIP - .05) * (1 - ramp(t, GRIP + .05, UP + .1))
        hold = ramp(t, GRIP + .05, UP + .1)
        ask2 = bump(t, *FEEL2, soft=.25)
        jaws = 30 * almost + (34 * ramp(t, REACH - .05, GRIP - .12) - 17 * ramp(t, GRIP - .1, GRIP))
        wait = ramp(t, 2.8, 3.2) * (1 - ramp(t, COME[0], COME[1]))
        breathe = math.sin(2 * math.pi * t / 1.15)
        return dict(up=-.25 * near - .1 * wait + .5 * hold + .04 * breathe, pitch=-3 * near + 7 * reach + 4 * hold,
                    head=(-3 * near + 1 * almost + 9 * reach + 24 * hold + 4 * ask2, 5 * ask2 * math.sin(4 * (t - FEEL2[0])), 0),
                    slide=(0.0, .25 * almost - .3 * ask2), jaws=jaws, chest=(3 * reach, 0, 0),
                    waist=(-3 * near - 3 * hold, 0, 0), belly=(3 * breathe * (near + wait) - 4 * hold, 0, 0))

    def hers(point):
        """A place on the stage in the nurse's own units."""
        x, f = nw.back((*nurse.at, nurse.yaw), (point[0], point[2]))
        return x, point[1] / nurse.size, -f

    def feel(t):
        """Her feelers: about on the ground while she waits, on the egg while she checks, held up while she carries."""
        out = {}
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            g, k = about(t, 5 + i, w, (2.1, 7.6), (.6, .5), .5), ramp(t, 2.8, 3.1) * (1 - ramp(t, COME[0], COME[0] + .2))
            k1, k2 = bump(t, *FEEL1, soft=.18), bump(t, *FEEL2, soft=.2)
            if t > COME[1] - .3 and t < REACH + .4 and k < 1e-6:
                # pats: quick and by turns the first time; the second time slow, along the whole egg, both together
                pat = abs(math.sin(math.pi * (4.0 * (t - FEEL1[0]) + .5 * i)))
                p1 = self_top(-.15 * half[2] + .3 * half[2] * math.sin(5 * t + i), w, .2 + .75 * pat)
                run = .75 - 1.35 * ramp(t, FEEL2[0] + .15 + .06 * i, FEEL2[1] - .1)
                p2 = self_top(-run * half[2], w, .2)
                idle = (w * 2.6, 2.4, -8.2)
                g = mix(mix(idle, hers(p1), k1), hers(p2), k2)
                k = ramp(t, COME[1] - .3, COME[1]) * (1 - ramp(t, REACH + .1, REACH + .4))
            up = ramp(t, REACH + .05, GRIP)
            if up > 0:
                lift = (w * (3.7 + .35 * math.sin(7 * t + 2 * i)), 3.6 + .5 * math.sin(9 * t + 2.4 * i), -7.6)
                g, k = mix(g, lift, up), max(k, up)
            out[s] = (g, k)
        return out

    def self_top(along, w, above):
        """A spot on the egg's upper side: along it (towards the queen below 0), on this side of it, so far above it."""
        c, s_ = math.cos(math.radians(egg_yaw)), math.sin(math.radians(egg_yaw))
        side = -w * -.42 * half[0]
        e = math.sqrt(max(0.0, 1 - (along / half[2]) ** 2))
        return lies[0] + along * s_ + side * c, half[1] * (1 + .86 * e) + above, lies[2] + along * c - side * s_

    def nurse_pose(t):
        nw.want = {}
        nurse.at, nurse.yaw = nurse_way(t)[:2], nurse_way(t)[2]
        nw.want = feel(t)
        more = words(t)
        nurse.more = more
        p = nw.pose(t)
        k = ramp(t, REACH + .05, GRIP - .05) * (1 - ramp(t, GRIP + .05, UP + .15))
        if k > 0:                                   # the jaws go exactly to the end of the egg: the whole body leans there
            j = jaw_point(nurse, p, .12)
            d = [(b - a) / nurse.size * k for a, b in zip(j, end)]
            r = math.radians(nurse.yaw)
            x, f = d[0] * math.cos(r) - d[2] * math.sin(r), -(d[0] * math.sin(r) + d[2] * math.cos(r))
            nurse.more = {**more, 'up': more['up'] + d[1], 'slide': (more['slide'][0] + x, more['slide'][1] + f)}
            p = nw.pose(t)
        return p

    walked = nurse_pose

    def nurse_pose(t):                              # noqa: F811    the egg she lifts does not go down into the ground first
        p = walked(t)
        if grip and GRIP <= t < UP + .3:
            y = min(q[1] for q in held(p, box_mid))
            if y < .03:
                nurse.more = {**nurse.more, 'up': nurse.more['up'] + (.03 - y) / nurse.size}
                p = nw.pose(t)
        return p

    def held(p, points):
        """Points of the egg, from its middle, while she holds it."""
        Rh, mh = turned(nurse, 'head', p), nurse.world('head', (0, 0, 0), p)
        m, R = [a + b for a, b in zip(mh, da.app(Rh, grip[0]))], da.mul(Rh, grip[1])
        return [[a + b for a, b in zip(m, da.app(R, q))] for q in points]
    box_mid = [[(v - w) * EGG for v, w in zip(c, egg.pivot['body'])] for c in box]
    grip = ()
    p = nurse_pose(GRIP)
    Rh, mh = turned(nurse, 'head', p), nurse.world('head', (0, 0, 0), p)
    grip = (da.app(da.tr(Rh), da.sub(lies, mh)), da.mul(da.tr(Rh), flat))      # the egg as the head holds it

    def pose_at(t):
        qp = qw.pose(t)
        np = nurse_pose(t)
        egg.hidden = set() if t >= OUT[0] else {'body'}
        if t < OUT[1]:
            m, R = egg_frame(queen, qp, ramp(t, *OUT))
        elif t < LAID:
            k = ramp(t, OUT[1], LAID)
            m, R = egg_frame(queen, qp, 1.0)
            m, R = mix(m, lies, k), blend(R, flat, k)
        elif t < GRIP:
            m, R = lies, flat
        else:
            Rh, mh = turned(nurse, 'head', np), nurse.world('head', (0, 0, 0), np)
            m, R = [a + b for a, b in zip(mh, da.app(Rh, grip[0]))], da.mul(Rh, grip[1])
        return {'queen': qp, 'nurse': np, 'egg': set_down(egg, m, R)}
    pose_at.walks, pose_at.lies = {'queen': qw, 'nurse': nw}, lies
    return [queen, nurse, egg], pose_at, SECONDS


# --- the film ---------------------------------------------------------------------------------------------------------------
def cameras(t, lies):
    """Left: all of her. Right: her head and feelers, then along the belly as it settles, then the egg and the nurse."""
    k = smooth((t - 2.1) / 1.6)
    z = lies[2]
    drift = 6 * (1 - ramp(t, -.5, 2.8))
    whole = {'from': [lies[0] + 116, 35, z - 96], 'to': [lies[0], 7.5, z - 38 + drift], 'fov': 30}
    head = ([lies[0] + 36, 15, z - 112], [lies[0] - 1, 4.5, z - 74 + drift])
    turn = ramp(t, LAID - .1, COME[1] + .5)         # from behind her tip, round to the nurse's side
    tail = ([lies[0] + 25 + 4 * turn, 13.5 - 1.5 * turn, z + 21 - 10 * turn], [lies[0] - .3, 2.4 - .8 * turn, z - 1 + 3.3 * turn])
    # the way between them goes round her side, not through her
    f = mix(head[0], tail[0], k)
    f = (f[0] + 88 * math.sin(math.pi * k), f[1] + 16 * math.sin(math.pi * k), f[2])
    to = mix(head[1], tail[1], k)
    go = ramp(t, AWAY + .2, AWAY + 1.4)             # a little back and aside, then still: the nurse walks out past it
    to = mix(to, (to[0] + 1.5, 2.6, to[2] + 3.2), go)
    return [whole, {'from': [f[0] + 13 * go, f[1] + 3 * go, f[2] + 6 * go], 'to': list(to), 'fov': 24 - 6 * k}]


def shoot(out, what, size=(640, 520)):
    actors, pose_at, seconds = scene()
    out, black = Path(out), what == 'black'
    what = 'keys' if black else what
    with da.stage(actors, cams=['three', 'top'], size=size, black=black) as s:
        def at(t):
            poses = pose_at(t)
            s.cams = cameras(t, pose_at.lies)
            return poses
        if what == 'film':
            return s.film(at, seconds, out / 'queen-1.mp4', slow=None, fps=30, title='the queen   real speed')
        if what == 'slow':
            a, b = OUT[0] - .75, GRIP + .75
            return s.film(lambda t: at(a + t / 3), (b - a) * 3, out / 'queen-2.mp4', slow=None, fps=30, title='the queen   3 times slower')
        times = {'sheet': [.2 + i * .5 for i in range(24)], 'keys': [1.2, 3.4, 5.8, 7.5, 8.2, 8.9, 10.0, 11.0], 'end': [6.2 + .25 * i for i in range(24)], 'lay': [4.4 + .125 * i for i in range(24)]}[what]
        from PIL import Image, ImageDraw
        w, h = size[0] // (1 if what == 'keys' else 2), size[1] // (1 if what == 'keys' else 2)
        cols = 4 if what == 'keys' else 6
        rows = -(-len(times) // cols)
        im = Image.new('RGB', (w * cols, h * 2 * rows))
        for n, t in enumerate(times):
            for c, pic in enumerate(s.pictures(at(t))):
                pic = pic.resize((w, h))
                ImageDraw.Draw(pic).text((8, 6), f'{t:.2f}', fill=(0, 0, 0))
                im.paste(pic, (n % cols * w, (n // cols * 2 + c) * h))
        to = out / f'queen-{"black" if black else what}.png'
        im.save(to)
        return to


def join(out):
    """The two parts as one file, small enough for the repository."""
    out = Path(out)
    to = da.cf.ROOT / 'Blockbench/Driver-ant-films/films/queen.mp4'
    to.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', str(out / 'queen-1.mp4'), '-i', str(out / 'queen-2.mp4'), '-filter_complex', '[0:v][1:v]concat=n=2[v]',
                    '-map', '[v]', '-c:v', 'libx264', '-crf', '25', '-preset', 'slow', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(to)], check=True)
    return f'{to} {to.stat().st_size / 1e6:.1f} MB'


# --- the checks -------------------------------------------------------------------------------------------------------------
def corners(a, pose):
    """Every cube on the stage: (bone, eight corners)."""
    if '_cubes' not in a.__dict__:
        a._cubes = a.data()['bones']
    for b, m in zip(a._cubes, a.matrices(pose, hidden=())):
        for q in b['cubes']:
            yield b['name'], [tuple(m[i] * c[0] + m[3 + i] * c[1] + m[6 + i] * c[2] + m[9 + i] for i in range(3)) for c in q['c']]


def inside(p, box):
    """How deep a point is in a cube (eight corners), 0 when it is outside."""
    o, deep = box[0], 9.0
    d = da.sub(p, o)
    for k in (4, 2, 1):
        e = da.sub(box[k], o)
        n = mk.vlen(e)
        if n < 1e-9:
            return 0.0
        v = sum(x * y for x, y in zip(d, e)) / n
        if v <= 0 or v >= n:
            return 0.0
        deep = min(deep, v, n - v)
    return deep


def reach(points):
    return [min(c[k] for c in points) for k in range(3)], [max(c[k] for c in points) for k in range(3)]


def check(part=(0.0, SECONDS), fps=30):
    actors, pose_at, seconds = scene()
    queen, nurse, egg = actors
    A = {'queen': queen, 'nurse': nurse}
    slide, down, low, turn, last, prev, missed = {}, {}, {}, {}, {}, {}, {}
    still, grip, bumps, lift, belly = [], [], {}, 9.0, {}
    eggs = []
    for i in range(round(part[0] * fps), round(part[1] * fps) + 1):
        t = i / fps
        P = pose_at(t)
        for who, a in A.items():
            w, p = pose_at.walks[who], P[who]
            for k, v in w.missed.items():
                missed[who, k] = max((abs(v), round(t, 2)), missed.get((who, k), (0, 0)))
            n = 0
            for k, off in TRIPOD.items():
                on = (w.strides(t) + off) % 1 <= DOWN
                q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)
                n += on
                if on and last.get((who, k), (0,))[0]:
                    slide[who] = max(slide.get(who, 0), math.dist(q, last[who, k][1]))
                last[who, k] = (on, q)
            down[who] = min(n, down.get(who, 6))
            for b in p:
                r = da.rot(p[b][0])
                if (who, b) in prev:
                    m = da.mul(da.tr(prev[who, b]), r)
                    g = math.degrees(math.acos(max(-1, min(1, (m[0][0] + m[1][1] + m[2][2] - 1) / 2))))
                    if g > turn.get((who, b), (0, 0))[0]:
                        turn[who, b] = (g, t)
                prev[who, b] = r
        boxes = {who: list(corners(a, P[who])) for who, a in A.items()}
        for who, cs in boxes.items():
            y, b = min((c[1], b) for b, box in cs for c in box)
            low[who] = min(low.get(who, (9,)), (round(y, 3), b, round(t, 2)))
        belly[round(t, 2)] = min(c[1] for b, box in boxes['queen'] if b.startswith('gaster') for c in box)
        eb = [box for _, box in corners(egg, P['egg'])]
        if t >= OUT[0]:
            low['egg'] = min(low.get('egg', (9,)), (round(min(c[1] for box in eb for c in box), 3), 'egg', round(t, 2)))
        if LAID <= t < GRIP:
            still.append([sum(c[k] for box in eb for c in box) for k in range(3)])
            still[-1] = [v / len(eb) / 8 for v in still[-1]]
        if t >= GRIP:
            m = [sum(c[k] for box in eb for c in box) / len(eb) / 8 for k in range(3)]
            j = jaw_point(nurse, P['nurse'], .12)
            grip.append(math.dist(m, j))
            lift = min(lift, min(c[1] for box in eb for c in box)) if t > UP + .1 else lift
        # bodies in each other: the nurse and the queen; the egg and the nurse (her jaws may touch it)
        pairs = [('nurse', boxes['nurse'], boxes['queen'])]
        if t > LAID:
            pairs += [('egg', [('', box) for box in eb], boxes['queen'])]
        if t > OUT[1]:
            pairs += [('egg', [('', box) for box in eb], boxes['nurse']), ('of the nurse in the egg:', boxes['nurse'], [('egg', box) for box in eb])]
        for word, one, two in pairs:
            two = [(b2, box2, reach(box2)) for b2, box2 in two]
            lo, hi = reach([c for _, _, r in two for c in r])
            for b, box in one:
                for c in box:
                    if not all(lo[k] <= c[k] <= hi[k] for k in range(3)):
                        continue
                    for b2, box2, (l2, h2) in two:
                        if l2[0] <= c[0] <= h2[0] and l2[1] <= c[1] <= h2[1] and l2[2] <= c[2] <= h2[2]:
                            d = inside(c, box2)
                            if d > .02:
                                bumps[f'{word} {b}', b2] = max(bumps.get((f'{word} {b}', b2), (0, 0)), (round(d, 2), round(t, 2)))
    print('planted feet slide at most', {k: round(v, 3) for k, v in slide.items()}, '; fewest feet down', down)
    print('lowest points', low, '; out of reach', missed or 'never')
    ts = sorted(belly)
    print('underside of the belly:', ' '.join(f'{t:.1f}:{belly[t]:.2f}' for t in ts[::9]))
    if grip:
        print('egg on the ground moves', round(max(math.dist(still[0], q) for q in still), 4), '; in the jaws its distance changes by', round(max(grip) - min(grip), 4),
              '; carried it stays above', round(lift, 2))
    print('in each other', bumps or 'never')
    for who in A:
        print(who, 'fastest turns, degrees a frame at', fps, {b: (round(g, 1), round(t, 2)) for (w, b), (g, t) in sorted(turn.items(), key=lambda x: -x[1][0]) if w == who and g > 5})


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    for word in sys.argv[2:] or ['check', 'keys']:
        print(check({'check1': (0.0, 6.8), 'check2': (6.5, SECONDS)}.get(word, (0.0, SECONDS))) or 'checked' if word.startswith('check') else join(sys.argv[1]) if word == 'join' else shoot(sys.argv[1], word))
