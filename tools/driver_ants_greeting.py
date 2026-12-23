"""Driver ants, animation 3 of 10: Hello, sister. Two workers meet head on, find each other with a feeler, touch each other's face by
turns, go round each other and walk on; the small one turns back for one last touch. And the short one for a busy trail: one quick touch
in passing. The rules: docs/plans/driver-ants-ten.md; this one's note: docs/plans/driver-ants-ten/greeting.md.

    python tools/driver_ants_greeting.py OUT [check|check:0-3|keys|black|sheet|film:1 ... film:5|join] [quick]

quick: the short one, for check and sheet. The film is made in five pieces, one command each, and then joined.

scene() and quick() give (actors, pose_at, seconds). pose_at(t) puts both in their places and returns {label: pose}.
Everything is written as a score, times in seconds: how fast each walks, where she heads, how her body leans, and what each feeler does. Under
it runs the approved walk (driver_ants_walk.Walk), not touched: this file only adds leaning to it and gives the feelers other goals.
Stage units; x + is the medium one's left; she walks towards -z and the small one towards +z. They pass left side to left side.
"""
import bisect
import math
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_walk as dw  # noqa: E402

smooth = dw.smooth
N = 200


def track(keys):
    """A line through [(time, value)] that eases, never goes past a key, and holds at both ends."""
    ts, vs = [k[0] for k in keys], [float(k[1]) for k in keys]
    d = [(vs[i + 1] - vs[i]) / (ts[i + 1] - ts[i]) for i in range(len(ts) - 1)]
    m = [0.0] + [0.0 if a * b <= 0 else 2 * a * b / (a + b) for a, b in zip(d, d[1:])] + [0.0]

    def at(t):
        if t <= ts[0]:
            return vs[0]
        if t >= ts[-1]:
            return vs[-1]
        i = bisect.bisect_right(ts, t) - 1
        h = ts[i + 1] - ts[i]
        u = (t - ts[i]) / h
        return ((1 + 2 * u) * (1 - u) ** 2 * vs[i] + u * (1 - u) ** 2 * h * m[i] + u * u * (3 - 2 * u) * vs[i + 1] + u * u * (u - 1) * h * m[i + 1])
    return at


class Leaning(da.Ant):
    """The kit's ant, with something added on top of whatever pose she is given (the walk's)."""
    more = {}

    def pose(self, **kw):
        for k, v in self.more.items():
            o = kw.get(k, (0, 0, 0) if isinstance(v, tuple) else 0.0)
            kw[k] = tuple(a + b for a, b in zip(o, v)) if isinstance(v, tuple) else o + v
        return super().pose(**kw)


class Way:
    """Where she goes: her speed forwards and to her left (1: her full walk) and her heading, as tracks; at the time `when` she is at `at`."""

    def __init__(self, ant, ahead, heading, aside=((0, 0),), when=0.0, at=(0.0, 0.0), t0=-3.0, t1=16.0):
        full = dw.Walk.speed(ant)
        ahead, aside, self.heading, self.t0 = track(ahead), track(aside), track(heading), t0
        xs, zs, x, z, steps = [], [], 0.0, 0.0, []
        for i in range(round((t1 - t0) * N) + 1):
            xs.append(x)
            zs.append(z)
            t = t0 + (i + .5) / N
            a, f, s = math.radians(self.heading(t)), ahead(t), aside(t)
            turn = abs(self.heading(t + .02) - self.heading(t - .02)) / .04
            # how busily she steps: small moves are made in small quick steps, not in slow long ones
            need = max(abs(f), abs(s) * 2.2, turn / (24 / dw.GAITS[ant.name]['period']))
            steps.append(max(need, min(1.0, need) ** .6 if need > .02 else 0.0))
            x += (-math.sin(a) * f + math.cos(a) * s) * full / N
            z += (-math.cos(a) * f - math.sin(a) * s) * full / N
        i = round((when - t0) * N)
        self.xs, self.zs = [v - xs[i] + at[0] for v in xs], [v - zs[i] + at[1] for v in zs]
        w = 8                                               # a short glide, so that no step starts with a jerk
        self.steps = [sum(steps[max(0, i - w):i + w + 1]) / len(steps[max(0, i - w):i + w + 1]) for i in range(len(steps))]

    def _at(self, line, t):
        f = min(max((t - self.t0) * N, 0), len(line) - 1.001)
        i = int(f)
        return line[i] + (line[i + 1] - line[i]) * (f - i)

    def __call__(self, t):
        return self._at(self.xs, t), self._at(self.zs, t), self.heading(t)

    def pace(self, t):
        return self._at(self.steps, t)


class Meeter(dw.Walk):
    """The walk, with a leaning body and feelers that can be given something to touch."""

    def __init__(self, ant, way, lean=None, feel=None, foot=0.0):
        """foot: which foot she comes in on, as a part of a stride."""
        self.foot = foot
        super().__init__(ant, way, way.pace)
        self.lean = {k: [track(x) for x in v] if isinstance(v, tuple) else track(v) for k, v in (lean or {}).items()}
        self.feel = feel or {'l': [], 'r': []}
        self.end = {}                                       # the very end of a feeler, not the middle of its last piece
        for s in 'lr':
            bone = f'antenna_{da.SIDE[s]}_2'
            cubes = next(b for b in ant.data()['bones'] if b['name'] == bone)['cubes']
            c = min(cubes, key=lambda q: sum(p[2] for p in q['c']))['c']
            self.end[s] = (bone, tuple(sum(c[k][i] for k in (0, 2, 4, 6)) / 4 for i in range(3)))

    def strides(self, t):
        return super().strides(t) + self.foot

    def when(self, n):
        return super().when(n - self.foot)

    def pose(self, t):
        self.a.more = {k: tuple(f(t) for f in v) if isinstance(v, list) else v(t) for k, v in self.lean.items()}
        self.tapping, self.lead = {}, 0.0
        p = super().pose(t)
        self.a.more = {}
        return p

    def _reach(self, p, s, goal, lead):
        self.tapping[s], self.lead = goal, lead
        super()._reach(p, s, goal, lead)

    def to_her(self, q):
        """A place on the stage in her own model's units."""
        a, r = self.a, math.radians(self.a.yaw)
        dx, dz = (q[0] - a.at[0]) / a.size, (q[2] - a.at[1]) / a.size
        return (dx * math.cos(r) - dz * math.sin(r), q[1] / a.size, dx * math.sin(r) + dz * math.cos(r))

    def touch(self, p, s, t, scene):
        """Turns a feeler to what its score says at t. A score is [(from, to, what)]; what: 'walk'; ('pose', (up, outwards), (the same for
        the outer half)), held in the air and never quite still; or a place, see Meeting.place. Between two of them the feeler turns
        from the one way of being held to the other, lifted a little, so it never whips round."""
        keys = self.feel[s]
        if not keys or t <= keys[0][0] or t >= keys[-1][1]:
            return None
        i = max(j for j, k in enumerate(keys) if k[0] <= t)
        a, b, what = keys[i]
        walk = self.turns(p, s)
        v = self.held(p, s, what, t, scene, walk)
        if t > b:
            a2, _, next_ = keys[i + 1]
            k = smooth((t - b) / (a2 - b))
            there = self.held(p, s, next_, t, scene, walk)
            v = [x + (y - x) * k for x, y in zip(v, there)]
            if 'walk' not in (what, next_):
                v[0] -= 9 * math.sin(math.pi * k)
        self.turn(p, s, v)
        return what if t <= b else None

    def turns(self, p, s):
        return [p[f'antenna_{da.SIDE[s]}_{n}'][0][i] for n in (1, 2) for i in (0, 1)]

    def turn(self, p, s, v):
        for n in (0, 1):
            p[f'antenna_{da.SIDE[s]}_{n + 1}'] = ((v[2 * n], v[2 * n + 1], 0), (0, 0, 0), (1, 1, 1))

    def held(self, p, s, what, t, scene, walk):
        if what == 'walk':
            return walk
        if what[0] == 'pose':
            w, n = (1, 1) if s == 'l' else (-1, 2)
            (u1, o1), (u2, o2) = what[1:]
            return [-u1 - 3 * math.sin(9.1 * t + n), -w * (o1 + 3 * math.sin(7.3 * t + 2 * n)), -u2 - 4 * math.sin(12.7 * t + 2 * n), -w * o2]
        mid, goal = self.tip[s], self.to_her(scene.place(self, p, s, what, t))
        self.tip[s] = self.end[s]
        super()._reach(p, s, goal, 0.0)                     # the walk's reach is a soft one,
        self.close(p, s, goal)                              # so the last bit is closed here
        self.tip[s] = mid
        return self.turns(p, s)

    def close(self, p, s, goal):
        """From how the feeler is held now, the smallest turns of its two halves that bring its end to the goal."""
        v = self.turns(p, s)

        def put(v):
            self.turn(p, s, v)
            return self.a.model.world(*self.tip[s], p)
        for _ in range(6):
            q = put(v)
            e = da.sub(goal, q)
            if dot(e, e) < 1e-6:
                break
            J = [da.sub(put([x + (i == j) for j, x in enumerate(v)]), q) for i in range(4)]
            M = [[sum(J[i][a] * J[i][b] for i in range(4)) + (4e-5 if a == b else 0) for b in range(3)] for a in range(3)]
            c = [da.cross(M[1], M[2]), da.cross(M[2], M[0]), da.cross(M[0], M[1])]
            det = dot(M[0], c[0])
            y = [sum(c[i][a] * e[i] for i in range(3)) / det for a in range(3)]
            d = [dot(J[i], y) for i in range(4)]
            big = max(1.0, max(abs(x) for x in d) / 15)
            v = [x + u / big for x, u in zip(v, d)]
        put(v)


class Meeting:
    """Both on one stage. pose_at(t) gives {label: pose}; touching: which feelers are on something right now."""

    def __init__(self, big, tiny):
        self.w = {'medium': big, 'small': tiny}
        self.actors = [big.a, tiny.a]

    def place(self, me, p, s, what, t):
        """('at', (x, y, z)) a place on the stage; ('on', bone, (left, up, ahead)) a spot of the other one, in the other's own model."""
        other = self.w['small' if me.a.name == 'medium' else 'medium']
        if what[0] == 'at':
            return what[1]
        x, y, z = what[2]
        return other.a.world(what[1], (x, y, -z), self.now[other.a.label])

    def __call__(self, t):
        self.now = {n: w.pose(t) for n, w in self.w.items()}
        self.touching = {}
        for n, w in self.w.items():
            for s in 'lr':
                on = w.touch(self.now[n], s, t, self)
                if on and on != 'walk' and on[0] != 'pose':
                    self.touching[n, s] = on
        return self.now


# --- the score --------------------------------------------------------------------------------------------------------------
def meeting():
    big, tiny = Leaning('medium'), Leaning('small')
    up, open_, fore = ('pose', (16, 8), (2, 4)), ('pose', (8, 30), (-6, 6)), ('pose', (4, 0), (6, 8))
    spot = ('at', (1.15, 1.3, -5.75))                       # where the two feelers find each other
    m = Meeter(big, Way(big, [(1.0, 1), (1.62, 0), (2.02, 0), (2.25, .22), (2.5, 0), (3.72, 0), (4.05, .42), (4.55, .6), (5.05, .22), (5.7, .2), (6.0, 0), (6.24, 0), (6.7, .8), (7.1, 1)],
                        [(3.55, 0), (4.05, 14), (4.5, 14), (5.2, 0)], [(3.6, 0), (3.9, -.42), (4.4, 0)], when=1.9),
               lean=dict(jaws=[(1.35, 0), (1.75, -13), (4.2, -13), (5.0, 0)], slide=([(0, 0)], [(2.0, 0), (2.3, .5), (2.6, 1.1), (2.9, .1), (3.25, 0), (3.45, .5), (3.7, 0)]),
                         chest=([(1.2, 0), (1.6, 6), (2.0, 6), (3.6, 4), (4.1, 0)], [(1.9, 0), (2.4, 5), (3.5, 5), (4.0, 8), (4.6, 10), (5.2, 0)], [(0, 0)]),
                         head=([(1.2, 0), (1.55, 8), (3.6, 4), (4.1, 0)], [(1.9, 0), (2.3, 4), (3.6, 4), (4.6, 8), (5.2, 0)],
                               [(1.7, 0), (2.15, 9), (2.6, 9), (3.0, -5), (3.4, 6), (3.8, 0)])),
               feel={'l': [(1.30, 1.30, 'walk'), (1.55, 1.99, spot), (2.32, 2.42, ('on', 'head', (.95, 3.3, 5.45))), (2.72, 3.2, open_),      # she asks,
                           (3.42, 3.56, ('on', 'head', (.95, 3.4, 5.35))), (3.82, 3.98, up), (4.35, 9, 'walk')],                       # waits, asks once more
                     'r': [(1.35, 1.35, 'walk'), (1.65, 2.3, fore), (2.54, 2.66, ('on', 'head', (.3, 3.4, 5.65))), (2.95, 3.5, open_), (3.9, 9, 'walk')]})
    s = Meeter(tiny, Way(tiny, [(.95, 1), (1.6, 0), (2.02, 0), (2.25, .4), (2.5, 0), (3.6, 0), (3.95, .5), (4.6, .95), (5.1, .85), (5.6, .7), (6.0, 0), (6.7, 0), (7.05, .8), (7.4, 1.35), (8.4, 1.3)],
                         [(3.4, 180), (3.9, 200), (4.3, 192), (4.75, 166), (5.8, 58), (6.5, 58), (7.25, 186), (7.6, 180)], [(3.5, 0), (3.85, -.45), (4.35, 0)], when=1.9, at=(2.82, -9.55)),
               lean=dict(slide=([(0, 0)], [(2.2, 0), (2.5, -.4), (2.7, -.3), (2.88, 1.15), (3.0, 1.15), (3.14, 1.1), (3.27, 1.1), (3.5, 0)]),
                         chest=([(1.2, 0), (1.6, 7), (2.4, 10), (2.85, 15), (3.3, 15), (3.6, 9), (3.9, 0), (5.2, 0), (5.6, 6), (6.3, 6), (6.7, 0)], [(1.9, 0), (2.4, 8), (3.4, 8), (3.9, 0), (5.0, 0), (5.6, 12), (6.4, 12), (6.8, 0)], [(0, 0)]),
                         head=([(1.2, 0), (1.55, 8), (3.5, 6), (3.9, 0)], [(1.9, 0), (2.3, 5), (3.4, 5), (3.9, 0), (4.9, 0), (5.5, 18), (6.4, 18), (6.7, 0)],
                               [(1.7, 0), (2.25, -10), (2.7, -8), (3.1, 9), (3.5, 4), (3.8, 0), (5.4, 0), (5.7, 7), (6.4, 0)])),
               feel={'l': [(1.30, 1.30, 'walk'), (1.55, 1.99, spot), (2.28, 2.66, ('pose', (4, 34), (-6, 8))), (2.88, 3.0, ('on', 'head', (.95, 3.4, 6.1))), (3.36, 3.72, up), (4.2, 5.0, 'walk'),
                           (5.85, 6.24, ('on', 'gaster_back', (.3, 3.5, -9.6))), (6.5, 6.65, fore), (7.0, 9, 'walk')],
                     'r': [(1.35, 1.35, 'walk'), (1.7, 2.8, open_), (3.14, 3.26, ('on', 'antenna_r_1', (3.05, 3.75, 6.6))), (3.5, 3.55, open_), (3.9, 4.6, 'walk'), (5.1, 6.5, fore), (7.0, 9, 'walk')]})
    return Meeting(m, s)


def passing(foot=(.6, 0.0)):
    """The short one: nobody stops. A look aside, one touch, a small swerve."""
    big, tiny = Leaning('medium'), Leaning('small')
    spot = ('at', (3.3, 1.35, -4.6))
    lean = dict(yaw=[(.95, 0), (1.3, 6), (1.4, 6), (1.7, 0)], chest=([(1.0, 0), (1.3, 4), (1.5, 0)], [(.95, 0), (1.3, 11), (1.4, 10), (1.65, 0)], [(0, 0)]),
                head=([(1.0, 0), (1.3, 6), (1.6, 0)], [(.9, 0), (1.27, 8), (1.4, 7), (1.6, 0)], [(1.0, 0), (1.3, 6), (1.6, 0)]))
    feel = {'l': [(1.0, 1.0, 'walk'), (1.3, 1.39, spot), (1.56, 1.6, ('pose', (20, 4), (4, 4))), (1.85, 9, 'walk')], 'r': []}
    m = Meeter(big, Way(big, [(.9, 1), (1.3, .8), (1.8, 1)], [(1.15, 0), (1.5, 15), (2.1, 0)], when=1.32), lean=lean, feel=feel, foot=foot[0])
    s = Meeter(tiny, Way(tiny, [(.9, 1), (1.3, .75), (1.8, 1.1)], [(1.15, 180), (1.5, 200), (2.1, 180)], when=1.32, at=(5.5, -7.8)), lean=lean, feel=feel, foot=foot[1])
    return Meeting(m, s)


def scene():
    m = meeting()
    return m.actors, m, 9.0


def quick():
    m = passing()
    return m.actors, m, 2.8


# --- the measuring ------------------------------------------------------------------------------------------------------------
def boxes(actor, pose, data):
    """Every cube on the stage: (bone, middle, three half sides, how far it reaches)."""
    out = []
    for b, m in zip(data, actor.matrices(pose)):
        for q in b['cubes']:
            c = q['c']
            e = [[(x - y) / 2 for x, y in zip(c[k], c[0])] for k in (4, 2, 1)]
            mid = [c[0][i] + e[0][i] + e[1][i] + e[2][i] for i in range(3)]
            at = [m[i] * mid[0] + m[3 + i] * mid[1] + m[6 + i] * mid[2] + m[9 + i] for i in range(3)]
            half = [[m[i] * v[0] + m[3 + i] * v[1] + m[6 + i] * v[2] for i in range(3)] for v in e]
            out.append((b['name'], at, half, math.sqrt(sum(x * x for v in half for x in v))))
    return out


def dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def apart(p, q, enough=9.0):
    """How far two boxes are from each other, at least; below 0: how deep they are in each other."""
    d = da.sub(q[1], p[1])
    far = math.sqrt(dot(d, d)) - p[3] - q[3]
    if far > enough:
        return far
    best = far
    for ax in p[2] + q[2] + [da.cross(a, b) for a in p[2] for b in q[2]]:
        n = math.sqrt(dot(ax, ax))
        if n < 1e-7:
            continue
        best = max(best, (abs(dot(d, ax)) - sum(abs(dot(v, ax)) for v in p[2]) - sum(abs(dot(v, ax)) for v in q[2])) / n)
    return best


def kind(bone):
    return 'feeler' if bone.startswith('antenna') else 'leg' if bone.startswith('leg') else 'body'


def check(m, start, end, fps=60, words=True):
    """Measures from start to end; run the parts side by side (check:0-3 check:3-6 ...), each a few seconds of work."""
    data = {n: w.a.data()['bones'] for n, w in m.w.items()}
    near, slide, down_min, low, last, missed, turn, prev = {}, 0.0, 6, 9.0, {}, {}, {}, {}
    gaps, drag = {}, (0.0,)
    for i in range(max(0, round(start * fps) - 1), round(end * fps) + 1):      # a picture more at both ends, so nothing falls between two parts
        t = i / fps
        poses = m(t)
        bx = {n: boxes(w.a, poses[n], data[n]) for n, w in m.w.items()}
        for a in bx['medium']:
            for b in bx['small']:
                k = tuple(sorted((kind(a[0]), kind(b[0])))) if 'feeler' not in (kind(a[0]), kind(b[0])) else 'feeler of ' + ('both' if kind(a[0]) == kind(b[0]) else 'medium' if kind(a[0]) == 'feeler' else 'small')
                top = near.get(k, (9.0,))[0]
                v = apart(a, b, top)
                if v < top:
                    near[k] = (v, round(t, 2), a[0], b[0])
        for n in bx:
            for word, these, those in (("'s own legs and head", 'leg', ('head', 'mandible')), ("'s own legs and feelers", 'leg', ('antenna',)),
                                       ("'s own feelers and head", ('antenna_l_2', 'antenna_r_2'), ('head', 'mandible'))):
                for a in [b for b in bx[n] if b[0].startswith(these)]:
                    for b in [b for b in bx[n] if b[0].startswith(those)]:
                        top = near.get(n + word, (9.0,))[0]
                        v = apart(a, b, top)
                        if v < top:
                            near[n + word] = (v, round(t, 2), a[0], b[0])
        for (n, s), what in m.touching.items():
            w = m.w[n]
            o = 'small' if n == 'medium' else 'medium'
            q = w.a.world(*w.end[s], poses[n])
            if what[0] == 'at':
                gap = math.dist(q, m.w[o].a.world(*m.w[o].end[s], poses[o])) if (o, s) in m.touching else math.dist(q, what[1])
            else:
                me = min((b for b in bx[n] if b[0] == w.end[s][0]), key=lambda b: math.dist(b[1], q))
                gap = min(apart(me, b) for b in bx[o] if b[0] == what[1])
            g = gaps.setdefault((n, s, str(what)), [t, t, gap, gap])
            g[1], g[2], g[3] = t, min(g[2], gap), max(g[3], gap)
        for n, w in m.w.items():
            for k, v in w.missed.items():
                missed[n, k] = (max(abs(v), missed.get((n, k), (0,))[0]), round(t, 2))
            low = min(low, min(b[1][1] - sum(abs(v[1]) for v in b[2]) for b in bx[n]))
            down = 0
            for k, off in dw.TRIPOD.items():
                on = (w.strides(t) + off) % 1 <= dw.DOWN
                q = w.a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', w.a.tip[k], poses[n])
                was = last.get((n, k))
                down += on
                if was and on and was[0]:
                    slide = max(slide, math.dist(q, was[1]))
                elif was and w.feet[k][1] < .1 and was[2] < .1:      # a foot in the air by the walk's count, but too low to look it
                    drag = max(drag, (math.dist(q, was[1]), round(t, 2), n, k))
                last[n, k] = (on, q, w.feet[k][1])
            down_min = min(down_min, down)
            for b, r in poses[n].items():
                if n in prev:
                    v = max(abs((x - y + 180) % 360 - 180) for x, y in zip(r[0], prev[n][b][0])) * fps / 30
                    if 'leg' not in b and v > turn.get((n, b), (0,))[0]:
                        turn[n, b] = (round(v, 1), round(t, 2))
            prev[n] = poses[n]
    if words:
        print('nearest the two come (stage units; below 0: in each other):')
        for k, v in near.items():
            print('   ', k, round(v[0], 3), *v[1:])
        print('touches: how far the end of the feeler is from what it touches')
        for (n, s, what), g in sorted(gaps.items(), key=lambda x: x[1][0]):
            print(f'    {g[0]:.2f}-{g[1]:.2f} {n} {s} {what}: {g[2]:.3f} to {g[3]:.3f}')
        print(f'fewest feet down {down_min}; most a planted foot slides {slide:.4f}; most a low foot drags in one picture {drag}; lowest point {low:.3f}; a leg out of reach {missed or "never"}')
        print('fastest turns, degrees in 1/30 s:', dict(sorted(turn.items(), key=lambda x: -x[1][0])[:8]))
    return near, gaps


# --- the pictures ---------------------------------------------------------------------------------------------------------------
KEYS = [(1.0, 'two on one trail'), (1.8, 'a feeler finds a feeler'), (2.78, 'who are you?'), (4.6, 'round each other'), (6.1, 'one last touch'), (7.6, 'and off, in a hurry')]


def eyes(t):
    """The two cameras: from the side, low, and from above. Wide while they come, close for the touching, along with the small one after."""
    x = track([(3.6, 1.7), (4.5, .8), (5.6, -1.6), (6.6, -1.2), (7.6, 1.2)])(t)
    z = track([(3.5, -5.6), (4.5, -3.2), (5.6, -.8), (6.6, -.6), (7.6, 5), (8.4, 11)])(t)
    k = track([(.3, 2.5), (1.6, 1.25), (2.2, 1.05), (3.6, 1.05), (4.4, 1.75), (5.3, 1.6), (5.9, 1.15), (6.5, 1.15), (7.4, 1.9), (8.4, 2.2)])(t)
    return cameras(x, z, k)


def quick_eyes(t):
    return cameras(2.9, track([(.6, -5.4), (2.4, -3.4)])(t), track([(.4, 2.3), (1.3, 1.5), (1.6, 1.6), (2.4, 2.2)])(t))


def cameras(x, z, k):
    at = [x, 1.2, z]
    return [{'from': [x + 15 * k, 8.5 * k, z - 9 * k], 'to': at, 'fov': 24}, {'from': [x + .1, 23 * k, z + 1], 'to': at, 'fov': 24}]


# the film's pieces: (short one?, from, to, how many times slower, what is written)
PIECES = [(False, .25, 8.4, 1, 'Hello, sister   real speed'), (False, 1.45, 3.6, 3, 'the touching   3 times slower'), (False, 5.5, 6.75, 3, 'one last touch   3 times slower'),
          (True, .3, 2.4, 1, 'on a busy trail: one touch in passing   real speed'), (True, 1.0, 1.75, 4, 'in passing   4 times slower')]


def film(n, out):
    short, a, b, slow, word = PIECES[n]
    m, cams = (passing(), quick_eyes) if short else (meeting(), eyes)
    with da.stage(m.actors, cams=cams(a), size=(640, 480)) as s:
        def at(u):
            s.cams = cams(a + u / slow)
            return m(a + u / slow)
        print(s.film(at, (b - a) * slow, out / f'greeting-{n + 1}.mp4', slow=None, fps=30, title=word))


def join(out):
    (out / 'greeting.txt').write_text(''.join(f"file 'greeting-{n + 1}.mp4'\n" for n in range(len(PIECES))), encoding='utf-8')
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-i', str(out / 'greeting.txt'), '-c:v', 'libx264', '-crf', '23', '-preset', 'medium', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(out / 'greeting.mp4')], check=True)
    print(out / 'greeting.mp4')


def sheet(m, times, out, black=False, size=(600, 440), scale=.8, cols=3, titles=None, cams=None):
    from PIL import Image, ImageDraw
    w, h = round(size[0] * scale), round(size[1] * scale)
    cams = cams or eyes
    k = len(cams(0))
    im = Image.new('RGB', (w * cols, h * k * -(-len(times) // cols)))
    with da.stage(m.actors, cams=cams(0), size=size, black=black) as s:
        for i, t in enumerate(times):
            for c, p in enumerate(s.pictures(m(t), cams(t))):
                p = p.resize((w, h))
                if titles is not False:
                    ImageDraw.Draw(p).text((8, 6), f'{t:.2f} ' + (titles[i] if titles else ''), fill=(0, 0, 0), font=cf.font(16))
                im.paste(p, (w * (i % cols), h * (i // cols * k + c)))
    im.save(out)
    print(out)


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    out = Path(sys.argv[1])
    short = 'quick' in sys.argv
    m = passing() if short else meeting()
    for x in [x for x in sys.argv[2:] if x != 'quick'] or ['check', 'keys']:
        if x.startswith('check'):
            check(m, *(float(v) for v in (x[6:] or '0-9').split('-')))
        elif x in ('keys', 'black'):
            sheet(m, [k[0] for k in KEYS], out / f'greeting-{x}.png', black=x == 'black', titles=[k[1] for k in KEYS] if x == 'keys' else False)
        elif x == 'sheet':
            a, b, n = (.9, 2.0, 12) if short else (1.3, 7.5, 24)
            sheet(m, [a + (b - a) * i / (n - 1) for i in range(n)], out / f'greeting-sheet{"-quick" if short else ""}.png', cols=6, scale=.6, cams=quick_eyes if short else eyes)
        elif x.startswith('film:'):
            film(int(x[5:]) - 1, out)
        elif x == 'join':
            join(out)
