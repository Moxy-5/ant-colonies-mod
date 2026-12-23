"""How the small one gets up there: over the ground, up the side of the sitting beetle, over its shoulder, and round to where rhino_slip.py has her stand.
The cut between rhino_sits.py and rhino_slip.py falls in the middle of it, so both scenes play the same climb on the clock of rhino_sits.py.

    c = Climb(actor)            # a Loose; p = c.pose(t) from FROM to TOP, sits' own seconds; START is where she stands before it (x, z, yaw)
"""
import math

import _rhino as rk
import _rhino_ants as ra
import driver_ants as da

FROM, TOP = 5.02, 7.95                              # her front feet leave the ground; she stands on top
CUT = 6.30 - .15                                    # rhino_slip's clock is this much behind
S, HIGH = da.SIZE['small'], 3 * da.SIZE['small']
TURN, STRIDE, DOWN = 3.5, 2.9, .62                  # she comes round over so much way; a stride; how much of it a foot is down
END = (2.45, -2.6)                                  # (towards the camera, ahead) in the beetle's terms: rhino_slip's LANE and place
smooth = ra.smooth

# the way over the beetle as it sits, seen from behind: (towards the camera, up)
LINE = [(16.0, 0.0), (6.15, 0.0), (6.0, 2.9), (6.05, 5.7), (5.5, 7.09), (4.5, 7.9), (3.5, 8.35), (2.45, 8.73), (1.5, 8.95), (.5, 9.18), (-.5, 9.18), (-1.5, 8.95), (-2.45, 8.73), (-3.5, 8.35), (-4.5, 7.9)]
GONE = [0.0]
for _p, _q in zip(LINE, LINE[1:]):
    GONE.append(GONE[-1] + math.dist(_p, _q))


def surface(s):
    """The place (n, up) after so much way, and the way out of it."""
    i = next((j for j in range(len(GONE) - 2) if s < GONE[j + 1]), len(GONE) - 2)
    (a, b), (c, d) = LINE[i], LINE[i + 1]
    m = GONE[i + 1] - GONE[i]
    k = (s - GONE[i]) / m
    return (a + (c - a) * k, b + (d - b) * k), ((d - b) / m, (a - c) / m)


def foothold(s):
    """There is nothing to stand on between the ground and the fringe of hairs: the foot goes to one or the other."""
    (n, y), _ = surface(s)
    if n < 6.2 and .02 < y < 1.9 and s < GONE[3]:
        return GONE[1] - .1 if y < .8 else GONE[1] + 2.1
    return s


WALL_END = GONE[LINE.index((2.45, 8.73))]           # where she will stand


class Climb:
    def __init__(self, a):
        self.a = a
        n = 480
        # how fast: she gets hold, climbs, has a hard time at the shoulder, and walks the rest
        speed = lambda u: ra.track(u, [(0, 0.0), (.07, 1.0), (.42, 1.0), (.55, .55), (.66, .7), (.78, 1.15), (.92, 1.0), (1.0, 0.0)])  # noqa: E731
        m = round((TOP - FROM) * n)
        v = [speed((i + .5) / m) for i in range(m)]
        start = GONE[1] - 3.7
        side = TURN * 2 / math.pi                   # how much of the bend goes on up, and how much along the back
        self.total = WALL_END - start - side + TURN
        k = self.total / sum(v)
        self.way = [0.0]
        for q in v:
            self.way.append(self.way[-1] + q * k)
        self.n, self.start, self.side = n, start, side
        self.beats = round(self.total / STRIDE * 2) / 2
        x, z = rk.LOC(LINE[1][0] + 3.7, END[1] - side)
        self.START = (x, z, ra.facing((x, z), rk.LOC(0, END[1] - side)))

    def gone(self, t):
        x = min(max((t - FROM) * self.n, 0), len(self.way) - 1.001)
        i = int(x)
        return self.way[i] + (self.way[i + 1] - self.way[i]) * (x - i)

    def when(self, far):
        import bisect
        return FROM + min(max(bisect.bisect_left(self.way, far), 0), len(self.way) - 1) / self.n

    def path(self, far):
        """(way over the beetle, along its back, her heading in the flat: 0 up, 1 ahead)."""
        b = far - (self.total - TURN)
        if b <= 0:
            return self.start + far, END[1] - self.side, 0.0
        h = math.pi / 2 * b / TURN
        return WALL_END - self.side + self.side * math.sin(h), END[1] - self.side * math.cos(h), h

    def put(self, s, f, off=0.0):
        """A place in the flat, on the beetle (so far off it), as (n, up, f)."""
        (n, y), (a, b) = surface(s)
        return n + a * off, y + b * off, f

    def home(self, k, far):
        s, f, h = self.path(far)
        q = self.a.tip[k]
        along, right = -q[2] * S, -q[0] * S
        # to her right is ahead when she goes up (away from the camera, its head to her right)
        return s + math.cos(h) * along - math.sin(h) * right, f + math.sin(h) * along + math.cos(h) * right

    def foot(self, k, t):
        beat = self.gone(t) / self.total * self.beats
        x = beat + (0.0 if k in ('l1', 'r2', 'l3') else .5) + DOWN / 2
        i = math.floor(x)
        u = x - i
        far = lambda j: min(max((j + DOWN / 2 - (x - beat)) / self.beats, 0), 1) * self.total  # noqa: E731
        here = self.home(k, far(i))
        a = foothold(here[0])
        p, n = self.put(a, here[1], .17), surface(a)[1]
        if u <= DOWN:
            return p, (*n, 0)
        there = self.home(k, far(i + 1))
        b, v = foothold(there[0]), smooth((u - DOWN) / (1 - DOWN))
        q, o = self.put(b, there[1], .17), surface(b)[1]
        up = .75 * math.sin(math.pi * (u - DOWN) / (1 - DOWN))
        w = da.mk.unit([c + (d - c) * v for c, d in zip(n, o)] + [0])
        return tuple(c + (d - c) * v + e * up for c, d, e in zip(p, q, w)), tuple(w)

    def body(self, t):
        """The middle of her chest, her nose and her back (n, up, f), softened over a tenth of a second."""
        out = [[0.0] * 3 for _ in range(3)]
        N = 9
        for j in range(N):
            far = self.gone(t + (j - N // 2) * .018)
            s, f, h = self.path(far)
            at = lambda d: self.put(s + math.cos(h) * d, f + math.sin(h) * d)  # noqa: E731
            a, b = at(2.5), at(-2.1)
            nose = da.mk.unit(da.sub(a, b))
            mean = [sum(surface(s + math.cos(h) * d)[1][i] for d in (-2, -1, 0, 1, 2)) for i in (0, 1)] + [0]
            back = [p - q * sum(x * y for x, y in zip(mean, nose)) for p, q in zip(mean, nose)]
            back = da.mk.unit(back)
            mid = [(p + q) / 2 for p, q in zip(a, b)]
            # over a shoulder she keeps her belly off it; in the corner at the foot of the wall she hangs between the two
            high = max(sum((p - q) * r for p, q, r in zip(at(d), mid, back)) for d in (-1.2, -.6, 0, .6, 1.2))
            c = [p + r * (HIGH + max(high, -.35)) for p, r in zip(mid, back)]
            for i, v in enumerate((c, nose, back)):
                out[i] = [p + q / N for p, q in zip(out[i], v)]
        return out

    def pose(self, t, **more):
        stage = lambda v: rk.LOC(v[0], v[2], v[1])  # noqa: E731
        c, nose, back = self.body(t)
        fwd, up = da.mk.unit(stage(nose)), da.mk.unit(stage(back))
        up = da.mk.unit([p - q * sum(x * y for x, y in zip(up, fwd)) for p, q in zip(up, fwd)])
        z = [-v for v in fwd]
        left = da.cross(up, z)
        roll = math.degrees(math.asin(max(-1, min(1, left[1]))))
        yaw = math.degrees(math.atan2(-left[2], left[0]))
        # what is left when yaw and roll are taken off is how far her nose is up
        r = da.mul(da.tr(da.mul(da.rot((0, yaw, 0)), da.rot((0, 0, roll)))), da.tr([left, up, z]))
        pitch = math.degrees(math.atan2(-r[1][2], r[2][2]))
        feet = {}
        for k in da.LEGS:
            q, n = self.foot(k, t)
            feet[k] = (stage(q), stage(n))
        q = 2 * math.pi * t
        steep = min(1, max(0, pitch / 60))
        work = steep * math.sin(q * 3.1)
        foot = steep * (1 - ra.ease(c[1], 3.2, 4.8))     # at the foot of the wall she curls her rear up from the ground
        fl = tuple((26 - 22 * max(0, math.sin(q * 2.3 + a)), 26, 8 - 10 * max(0, math.sin(q * 2.3 + a)), 18) for a in (0, 2.6))
        kw = dict(feelers=fl, jaws=3, head=(2 * steep + 16 * foot + 3 * work, 4 * work, 0), chest=(4 * steep, 0, 0), waist=(-6 * steep - 22 * foot, 3 * work, 0), belly=(-10 * steep - 30 * foot + 3 * work, 5 * work, 0))
        kw.update(more)
        return self.a.pose_at(yaw, pitch, roll, feet, body=stage(c), **kw)


def stands(a):
    return a.at, a.yaw, a.lift


def blend(a, p, b, q, k):
    """From one pose (with the place its actor stands) to another: (pose, at, yaw, lift). a, b: stands(actor)."""
    e = lambda n: (p.get(n, (ra.ZERO,) * 2 + ((1, 1, 1),)), q.get(n, (ra.ZERO,) * 2 + ((1, 1, 1),)))  # noqa: E731
    out = {}
    for n in {**p, **q}:
        x, y = e(n)
        out[n] = (tuple(da.euler(rk.between(da.rot(x[0]), da.rot(y[0]), k))), tuple(i + (j - i) * k for i, j in zip(x[1], y[1])), y[2])
    return out, tuple(i + (j - i) * k for i, j in zip(a[0], b[0])), a[1] + (ra.near(b[1], a[1]) - a[1]) * k, a[2] + (b[2] - a[2]) * k
