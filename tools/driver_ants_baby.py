"""Driver ants 5 of 10, Baby on board: a medium worker finds a big grub, stands over it, lifts it by the neck; the back end drags; a small
sister takes it; two steps out of time, the third together, and away. A second short piece sets it down.
The note: docs/plans/driver-ants-ten/baby.md.   python tools/driver_ants_baby.py OUT [check|sheet|keys|black|film|slow|down|downcheck|downsheet]

The pieces, for other scenes and for the game (any load, any two ants):
    Load(actor, front, back)     a thing with a front grip and a back grip: (bone, point, half its width there, stage units)
    Porter(ant, trail, steps)    she walks a trail in counted steps that always end with six feet down, and can hold a point of the stage in her
                                 jaws: her body and head are solved from it, so the grip never slides
Stage units (tools/driver_ants.py); a trail is walked by distance, so two ants on one trail share its bends.
"""
import bisect
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import driver_ants_walk as dw  # noqa: E402

smooth = dw.smooth
ALL_DOWN = .04                                      # at this part of a stride (and half a stride on) all six feet are down


# --- time ------------------------------------------------------------------------------------------------------------------
def track(*keys):
    """keys (t, value): a smooth line through them that never overshoots and does not stop at a key it only passes."""
    ts, vs = [k[0] for k in keys], [k[1] for k in keys]
    n = len(ts)
    d = [(vs[i + 1] - vs[i]) / (ts[i + 1] - ts[i]) for i in range(n - 1)]
    m = [0.0] * n
    for i in range(1, n - 1):
        if d[i - 1] * d[i] > 0:
            a, b = ts[i] - ts[i - 1], ts[i + 1] - ts[i]
            m[i] = 3 * (a + b) / ((2 * b + a) / d[i - 1] + (b + 2 * a) / d[i])

    def at(t):
        if t <= ts[0]:
            return vs[0]
        if t >= ts[-1]:
            return vs[-1]
        i = bisect.bisect_right(ts, t) - 1
        h = ts[i + 1] - ts[i]
        u = (t - ts[i]) / h
        return (vs[i] * (1 + 2 * u) * (1 - u) ** 2 + h * m[i] * u * (1 - u) ** 2 + vs[i + 1] * u * u * (3 - 2 * u) + h * m[i + 1] * u * u * (u - 1))
    return at


def glide(t, t0, t1, a, b):
    """0 to 1 from t0 to t1, getting going over a seconds and stopping over b."""
    T = t1 - t0
    a, b = min(a, T * .5), min(b, T * .5)
    v = 1 / (T - (a + b) / 2)
    x = min(max(t - t0, 0.0), T)
    if x < a:
        return v * x * x / 2 / a
    if x < T - b:
        return v * (x - a / 2)
    return 1 - v * (T - x) ** 2 / 2 / b


def trail_of(turn):
    """A trail by distance: turn(s) is its heading. trail(s) -> (x, z, heading)."""
    n, lo = 20, -60
    pts, x, z = [], 0.0, 0.0
    for i in range(160 * n):
        a = math.radians(turn(lo + (i + .5) / n))
        pts.append((x, z))
        x, z = x - math.sin(a) / n, z - math.cos(a) / n
    ox, oz = pts[-lo * n]

    def at(s):
        f = min(max((s - lo) * n, 0), len(pts) - 1.001)
        i = int(f)
        k = f - i
        return (pts[i][0] + (pts[i + 1][0] - pts[i][0]) * k - ox, pts[i][1] + (pts[i + 1][1] - pts[i][1]) * k - oz, turn(s))
    return at


# --- one who carries ---------------------------------------------------------------------------------------------------------
class Porter(dw.Walk):
    """steps: [(from, to, strides, stage units, seconds to get going, seconds to stop)]: strides in halves. aside(s): off the trail, to her right."""

    def __init__(self, ant, trail, steps, start, aside=None, words=None, shuffles=(), **gait):
        super().__init__(ant, None, pace=None, **gait)
        self.trail, self.steps, self.start, self.aside, self.words = trail, steps, start, aside, words
        self.shuffles = shuffles                    # (leg, from, to, left, forward): one foot set down elsewhere while she stands
        self.path = self._path
        self.times = {}
        self.miss = 0.0

    def far(self, t):
        return self.start + sum(d * glide(t, *q[:2], *q[4:]) for q in self.steps for d in (q[3],))

    def strides(self, t):
        return ALL_DOWN + sum(q[2] * glide(t, *q[:2], *q[4:]) for q in self.steps)

    def when(self, n):
        key = round(n, 6)
        if key not in self.times:
            lo, hi = self.steps[0][0], self.steps[-1][1]
            if n <= self.strides(lo):
                return lo
            for _ in range(26):
                mid = (lo + hi) / 2
                lo, hi = (mid, hi) if self.strides(mid) < n else (lo, mid)
            self.times[key] = hi
        return self.times[key]

    def _path(self, t):
        s = self.far(t)
        x, z, yaw = self.trail(s)
        if self.aside:
            e, slope = self.aside(s), (self.aside(s + .1) - self.aside(s - .1)) / .2
            a = math.radians(yaw)
            x, z, yaw = x - e * math.cos(a), z + e * math.sin(a), yaw + math.degrees(math.atan(slope))
        return x, z, yaw

    def going(self, t):
        """How much she walks: 1 at her usual quickness, 0 standing."""
        return smooth((self.strides(t + .04) - self.strides(t - .04)) / .08 * self.period / .55)

    def feet_at(self, t, now, wide, tuck, lift):
        feet = {}
        self.down = {}
        phase = self.strides(t)
        for k, off in dw.TRIPOD.items():
            home = (self.a.tip[k][0], -self.a.tip[k][2])

            def spot(s, k=k, home=home):
                w = wide(s)
                return self.out(self.path(s), (home[0] * (1 + w), home[1] * (1 - tuck(s))))
            q, v = self.stepped(t, off, dw.DOWN, spot)
            x, f = self.back(now, q)
            up = lift * math.sin(math.pi * v) ** 1.3
            for leg, t0, t1, dx, df in self.shuffles:
                if leg != k or t <= t0:
                    continue
                n0, n = math.floor(self.strides(t1) + off), math.floor(phase + off)
                left = smooth((t - t0) / (t1 - t0)) if t < t1 else 1.0
                if n > n0:
                    left = 0.0
                elif v:
                    left *= 1 - smooth(v)
                x, f = x + dx * left, f + df * left
                if t < t1:
                    up += .8 * math.sin(math.pi * (t - t0) / (t1 - t0))
            self.down[k] = up < 1e-6
            feet[k] = (x - home[0], up, f - home[1])
        return feet

    def jaw_mid(self, p):
        """The middle between the ends of her jaws, a little inside them; her own units."""
        out = []
        for s in 'lr':
            b = self.a.model.by['mandible_' + s]
            far = min(b['cubes'], key=lambda c: c['origin'][2])
            tip = [far['origin'][i] + far['size'][i] / 2 for i in range(3)]
            out.append(self.a.model.world(b['name'], tuple(q + (r - q) * self.bite for q, r in zip(tip, b['pivot'])), p))
        return [(a + b) / 2 for a, b in zip(*out)]

    bite = .12

    def own(self, q):
        """A place on the stage in her own frame."""
        x, f = self.back((*self.a.at, self.a.yaw), (q[0], q[2]))
        return [x, q[1] / self.a.size, -f]

    def pose(self, t, hold=None):
        """hold: (point of the stage, how firmly 0 to 1): where the middle of her jaws must be."""
        a, w = self.a, self.words(t)
        now = self.path(t)
        a.at, a.yaw = (now[0], now[1]), now[2]
        go, size = self.going(t), a.size
        feet = self.feet = self.feet_at(t, now, w['wide'], w['tuck'], w.get('step', self.g['lift']))
        ahead = lambda d: self.path(t + d * self.period)[2]  # noqa: E731
        beat = lambda k, late=0.0: go * math.sin(2 * math.pi * (k * (self.strides(t) - late) - .5 * dw.DOWN))  # noqa: E731
        look = -.62 * (ahead(.75) - now[2])
        bend = [now[2] - ahead(-.35), ahead(-.35) - ahead(-.8)]
        h, heavy = self.g['heavy'], w.get('heavy', 0.0)      # heavy: a load damps the head and rocks the body more
        kw = dict(up=w['up'] + (.09 + .10 * heavy) * beat(2), roll=(.9 + 1.3 * heavy) * beat(1) + w.get('roll', 0), yaw=1.1 * beat(1, .1) + w.get('yaw', 0),
                  pitch=w['pitch'], slide=(0.0, w['slide']), feet=feet, chest=(w['chest'], .3 * look, 0),
                  head=(w['head'] + 1.1 * h * (1 - heavy) * beat(2, .12), .7 * look + (1 - heavy) * -1.6 * h * beat(1, .16) + w.get('turn', 0), 0),
                  jaws=w['jaws'], waist=(w['waist'], .75 * bend[0] - 1.6 * beat(1, .15), 0),
                  belly=(w['belly'] + 1.2 * beat(2, .2), .8 * bend[1] - 2.4 * beat(1, .27), 0))
        p = a.pose(**kw)
        if hold and hold[1] > 0:
            p = self._hold(kw, p, hold)
        self.missed = dict(a.missed)
        self._feel(t, p, w, now, .5 * (ahead(1.1) - now[2]))
        return p

    def _hold(self, kw, p, hold):
        """The body goes along and sideways and the head up and down until the jaws are where they must be. The feet stay."""
        start = self.jaw_mid(p)
        want = self.own(hold[0])
        want = [s + (q - s) * hold[1] for s, q in zip(start, want)]
        v = [kw['slide'][0], kw['slide'][1], kw['head'][0]]

        def put(v, feet=True):
            k = dict(kw, slide=(v[0], v[1]), head=(v[2], *kw['head'][1:]))
            return self.a.pose(**k)
        for _ in range(6):
            q = self.jaw_mid(p)
            e = [b - a for a, b in zip(q, want)]
            if max(abs(x) for x in e) < .002:
                break
            v[0] += e[0]
            u = list(v)
            u[2] += 2
            q2 = self.jaw_mid(put(u))
            dy, dz = (q2[1] - q[1]) / 2, (q2[2] - q[2]) / 2
            turn = max(-15.0, min(15.0, e[1] / dy)) if abs(dy) > 1e-4 else 0.0
            v[2] += turn
            v[1] -= e[2] - dz * turn
            p = put(v)
        self.miss = math.dist(self.jaw_mid(p), want) * self.a.size
        self.held_words = v
        return p

    def _near(self, p, s, goal):
        """A goal further off than the feeler is long is brought in along the line to it, or the two halves would jump about looking for it."""
        one, (two, tip) = f'antenna_{da.SIDE[s]}_1', self.tip[s]
        a, b = self.a.pivot[one], self.a.pivot[two]
        root = self.a.model.world('head', tuple(a), p)
        far, most = math.dist(root, goal), .93 * (math.dist(a, b) + math.dist(b, tip))
        k = min(1.0, most / far) if far > most else 1.0
        return [q + (g - q) * k for q, g in zip(root, goal)]

    def _feel(self, t, p, w, now, lead):
        """The feelers: tapping the ground ahead by turns as in the walk, patting a thing in reach (pat), or held out (air), and all between."""
        g, a, P = self.g, self.a, self.period
        self.taps = {}
        for i, s in enumerate('lr'):
            side = 1 if s == 'l' else -1

            def spot(at, side=side):
                st = self.path(at)
                r = math.radians(.55 * (self.path(at + 1.1 * P)[2] - st[2]))
                x, f = side * (g['touch'][0] + w.get('out', 0)), g['touch'][1] + w.get('reach', 0)
                m = f - 2.9
                return self.out(st, (x * math.cos(r) - (f - m) * math.sin(r), m + (f - m) * math.cos(r) + x * math.sin(r)))
            q, v = self.stepped(t, .30 + .5 * i, dw.TAP, spot)
            x, f = self.back(now, q)
            rise = math.sin(math.pi * v)
            goal = [x + side * .8 * rise, .32 + 1.6 * rise, -f - .6 * rise]
            for key in ('pat', 'air'):
                k = w.get(key)
                k = k(i, side) if k else None
                if k and k[0] > 0:
                    to = self.own(k[1]) if key == 'pat' else [k[1][0], k[1][1], -k[1][2]]
                    goal = [b + (c - b) * k[0] for b, c in zip(goal, to)]
            self._reach(p, s, self._near(p, s, goal), lead)


# --- what is carried -----------------------------------------------------------------------------------------------------------
class Load:
    def __init__(self, actor, front, back):
        self.a, self.front, self.back = actor, front, back
        rest = actor.pose() if isinstance(actor, da.Grub) else {}
        self.low = min(q[1] for q in self.corners(rest))

    def corners(self, pose):
        a = self.a
        if not hasattr(self, 'boxes'):
            self.boxes = a.data()['bones']
        return [[m[r] * c[0] + m[3 + r] * c[1] + m[6 + r] * c[2] + m[9 + r] for r in range(3)]
                for b, m in zip(self.boxes, a.matrices(pose)) for q in b['cubes'] for c in q['c']]

    def hang(self, at, yaw, lift=0.0, **words):
        """The pose with its front grip at this place of the stage, pointing along yaw, its back end lift above where it would drag."""
        a = self.a
        a.yaw = yaw

        def put(tilt):
            p = a.pose(pitch=tilt, **words)
            a.at, a.lift = (0.0, 0.0), 0.0
            q = a.world(*self.front[:2], p)
            a.at, a.lift = (at[0] - q[0], at[2] - q[2]), at[1] - q[1]
            return p

        def solve(f):                               # falls as the tilt grows
            lo, hi = -14.0, 50.0
            flo, fhi = f(put(lo)), f(put(hi))
            if flo <= 0 or fhi >= 0:
                return lo if flo <= 0 else hi
            for _ in range(30):                     # false position, the old end's weight halved: a few rounds are enough
                mid = (lo * fhi - hi * flo) / (fhi - flo)
                fm = f(put(mid))
                if abs(fm) < 1e-5 or hi - lo < 1e-5:
                    break
                if fm > 0:
                    lo, flo, fhi = mid, fm, fhi / 2
                else:
                    hi, fhi, flo = mid, fm, flo / 2
            return mid
        drag = put(solve(lambda p: min(q[1] for q in self.corners(p)) - .02))
        if lift > 0:
            y = a.world(*self.back[:2], drag)[1] + lift
            drag = put(solve(lambda p: a.world(*self.back[:2], p)[1] - y))
        return drag


def grub():
    return Load(da.Grub('grub_mature', size=.5, label='grub'), ('fold_0', (0, 3.3, -3.2), 1.0), ('fold_7', (0, 1.4, 6.25), .55))


# --- the scene ------------------------------------------------------------------------------------------------------------------
BASE = dict(up=-.1, pitch=0, slide=0, chest=-3, head=-7, jaws=0, waist=0, belly=0)


def words_of(tracks, wide=lambda t: 0.0, tuck=lambda t: 0.0, **more):
    """{word: track or number} over the walk's own words. wide: feet further out; tuck: front and hind feet nearer her, as she stands tall."""
    def at(t):
        out = {k: (v(t) if callable(v) else v) for k, v in {**BASE, **tracks}.items()}
        out.update({k: (lambda i, side, v=v: v(t, i, side)) for k, v in more.items()})
        out['wide'], out['tuck'] = wide, tuck
        return out
    return at


class Scene:
    """Lift, drag, the sister, in step."""
    seconds = 11.0
    NECK0 = 1.67                                    # the neck's height when the grub lies on the ground
    REACH = 4.3                                     # her middle to the neck, along the trail, when she stands over it

    def __init__(self):
        self.load = grub()
        self.trail = trail_of(lambda s: 26 * smooth((s - 12) / 16))
        self.medium()
        self.sister()

    # --- the one who leads ---
    def medium(self):
        steps = [(-1.0, .95, 4, 17.2, .1, .45), (1.42, 2.42, 2, 7.0, .2, .28),
                 (4.30, 4.72, .5, .95, .16, .16), (4.84, 5.20, .5, 1.05, .14, .14), (5.28, 5.98, 1.5, 3.2, .16, .2),        # alone, it drags
                 (7.02, 7.32, .5, .95, .08, .1), (8.06, 8.36, .5, .95, .08, .1),                                            # out of time
                 (8.86, 14.34, 14, 39.2, .55, .1)]                                                                          # together
        self.brace = [('l1', 3.02, 3.18, .5, .1), ('r1', 3.16, 3.32, -.5, .1), ('l3', 3.26, 3.42, .4, -.5)]
        tr = track
        self.w1 = words_of(dict(
            up=tr((.7, -.1), (1.0, .1), (1.4, .1), (1.85, 1.9), (2.4, 2.2), (2.95, 2.0), (3.25, 1.45), (3.5, 1.4), (3.85, 2.15), (4.05, 2.2), (4.22, 2.2),
                  (6.2, 2.3), (6.6, 2.4), (6.85, 2.55), (7.95, 2.5), (8.12, 2.8), (8.42, 2.5), (8.62, 2.5), (8.84, 2.3), (9.24, 2.55)),
            pitch=tr((1.4, 0), (1.9, 9), (2.4, 10), (3.3, 5), (3.5, 5), (4.0, 15), (4.2, 14.5), (6.2, 15), (6.75, 13), (7.02, 13), (7.2, 16), (7.5, 13), (7.94, 13), (8.12, 8), (8.4, 13), (9, 13)),
            slide=tr((.95, 0), (1.15, .3), (1.4, 0)),
            head=tr((.8, -7), (1.1, -11), (1.4, -4), (1.9, 6), (2.4, 0), (2.9, -40), (6, -36)),
            chest=tr((1.4, -3), (2.0, 0), (4, 0)),
            jaws=tr((1.6, 0), (2.4, 36), (2.7, 38), (2.98, 25), (4, 25)),
            waist=tr((1.4, 0), (2.4, -4), (3.4, 2), (4.0, -14), (4.4, -12), (5.0, -18), (6.1, -19), (6.55, -25), (9, -23)),
            belly=tr((3.0, 0), (3.45, 7), (4.0, -3), (4.4, 0)),
            heavy=tr((3.4, 0), (4.2, 1), (6.4, 1), (8.9, .5)),
            step=tr((1.3, 1.5), (1.6, 1.5), (4.2, 1.1), (8.8, 1.1), (9.4, 1.3)),
            out=tr((2.4, 0), (4, .7)), reach=tr((2.4, 0), (4, .3))), tuck=tr((1.3, 0), (1.9, .16), (6.8, .16), (7.4, .23)), pat=self.pat1, air=self.air1)
        a = da.Ant('medium')
        self.p1 = Porter(a, self.trail, steps, -24.2, words=self.w1, shuffles=self.brace)
        # the neck: how high, and how far ahead of her middle
        self.neck_y = tr((3.46, self.NECK0), (3.78, 2.1), (3.98, 2.5), (4.2, 2.24), (4.45, 2.32), (6.2, 2.32), (6.45, 2.22), (6.85, 2.24), (8.65, 2.22), (8.85, 2.08), (9.2, 2.24))
        self.neck_f = tr((3.4, self.REACH), (4.0, self.REACH + .08), (4.25, self.REACH + .25), (6.1, self.REACH + .2), (6.6, self.REACH), (7.02, self.REACH), (7.19, self.REACH - .42),
                         (7.5, self.REACH - .05), (7.92, self.REACH - .05), (8.1, self.REACH + .65), (8.4, self.REACH), (9, self.REACH))

    def on_load(self, along, side, up):
        """A place on the grub where it lay at first: along from its neck to its tail (0 to 1), beside, above the ground."""
        x, z, _ = self.trail(0)
        return [x + side, up, z - self.REACH + along * 4.6]

    def pat1(self, t, i, side):
        """She finds it: one feeler, the other, and then both along its back as she walks over it."""
        k = smooth((t - (.88 + .16 * i)) / .16) * (1 - smooth((t - 3.0) / .1))
        if k <= 0:
            return None
        x, z, _ = self.trail(0)
        far = max(-.1, min(1.05, (self.p1.a.at[1] - 4.3 - z + self.REACH) / 4.6))
        beat = 4.2 * t + .5 * i
        up = max(0.0, math.sin(2 * math.pi * beat))
        return k, self.on_load(far, -side * .45, 2.3 - .9 * smooth((far - .62) / .4) + .55 * up)

    def air1(self, t, i, side):
        """Held out of the way, quite still, from the bite until she walks; and again while she feels the sister take her end."""
        k = max(smooth((t - 2.35 - .06 * i) / .4) * (1 - smooth((t - 4.35) / .35)), smooth((t - 6.15) / .2) * (1 - smooth((t - 8.88 - .1 * i) / .35)))
        still = .12 * math.sin(5 * t + 2 * i)
        return k, (side * 3.7, 3.7 + still, 7.2)

    # --- the one who follows ---
    def sister(self):
        self.GAP = 3.35                             # her middle behind the leader's, once she has hold of it
        end = 5.2 - self.GAP
        steps = [(2.3, 6.26, 13, 31.2, .2, .9), (7.12, 7.42, .5, .95, .06, .1), (7.92, 8.20, .5, .95, .08, .1), (8.86, 14.34, 14, 39.2, .55, .1)]
        tr = track
        words = words_of(dict(
            up=tr((5.8, -.1), (6.2, -.7), (6.42, -.85), (6.75, .5), (6.92, .35), (7.04, .35), (7.2, -.6), (7.34, -.6), (7.62, .35), (7.92, .25), (8.1, .4), (8.4, .3), (8.66, .3), (8.84, .05), (9.24, .3)),
            head=tr((5.7, -7), (6.15, 2), (7, 4)), pitch=tr((6.3, 0), (6.75, 5), (7.92, 4), (8.1, 5), (8.4, 4)),
            jaws=tr((5.7, 0), (6.05, 44), (6.2, 44), (6.38, 34)), waist=tr((6.2, 0), (6.8, -6)), belly=tr((6.2, 0), (6.4, 6), (6.8, 0)),
            heavy=tr((6.4, 0), (6.8, .6)), step=tr((6, 1.2), (8.8, 1.2), (9.4, 1.4))), tuck=tr((6.6, 0), (7.3, .1)), pat=self.pat2, air=self.air2)
        self.p2 = Porter(da.Ant('small'), self.trail, steps, end - 31.2, words=words,
                         aside=lambda s: 5.5 * smooth((-6.0 - s) / 12))
        self.lift = tr((6.42, 0), (6.74, .7), (6.9, .58), (7.04, .6), (7.2, .0), (7.33, .03), (7.62, .62), (7.92, .6), (8.1, 1.0), (8.4, .54), (8.54, .6), (8.66, .59), (8.85, .42), (9.2, .6))

    def pat2(self, t, i, side):
        k = smooth((t - (5.3 + .12 * i)) / .2) * (1 - smooth((t - 6.7) / .1))
        if k <= 0:
            return None
        up = max(0.0, math.sin(2 * math.pi * (4.6 * t + .5 * i)))
        q = self.load.a.world('fold_7', (0, 1.7, 7.0), self.now['grub'])
        return k, [q[0] - side * .35, q[1] + .45 * up, q[2] + .1 + .3 * up]

    def air2(self, t, i, side):
        k = smooth((t - 5.72 - .06 * i) / .3)
        go = self.p2.going(t)
        tap = go * max(0.0, math.sin(2 * math.pi * (self.p2.strides(t) + .5 * i)))
        return k, (side * (3.5 + .2 * tap), 2.2 + .9 * tap + .1 * math.sin(4.4 * t + 2 * i), 6.8)

    # --- the grub ---
    def grub(self, t):
        p1 = self.p1
        s = p1.far(t)
        if t < 3.46:
            x, z, yaw = self.trail(0)
            at = [x, self.NECK0, z - self.REACH]
        else:
            swing = p1.going(t) * smooth((t - 4.2) / .3)
            side = .09 * swing * math.sin(2 * math.pi * (p1.strides(t) - .2))
            x, z, yaw = self.trail(s + self.neck_f(t))
            a = math.radians(yaw)
            at = [x + side * math.cos(a), self.neck_y(t) + .05 * swing * math.sin(2 * math.pi * (2 * p1.strides(t) - .1)), z - side * math.sin(a)]
        x2, z2, _ = self.trail(s + self.neck_f(t) - 4.6)      # its tail comes along the trail behind her, so it swings out in a bend
        yaw = math.degrees(math.atan2(x2 - at[0], z2 - at[2]))
        wake = track((1.0, .25), (1.25, 1), (2.6, .8), (3.3, .12), (20, .12))(t)      # it wriggles when touched and goes still in the jaws
        lag = p1.going(t) * smooth((t - 4.2) / .3)
        kw = dict(curl=track((1.0, 0), (1.3, -5), (2.0, 0), (3.5, 0), (3.95, -13), (4.3, -8), (6.4, -8), (6.8, -5), (7.05, -5), (7.2, 3), (7.52, -5), (7.94, -5), (8.12, -9),
                             (8.42, -5), (9, -5))(t),
                  sway=wake * 7 * math.sin(6.6 * t) + 4.5 * lag * math.sin(2 * math.pi * (p1.strides(t) - .42)),
                  roll=2.2 * lag * math.sin(2 * math.pi * (p1.strides(t) - .3)),
                  head=(track((1.0, 0), (1.3, 9), (2.2, 2), (3.4, 0), (4.0, 7), (4.6, 3))(t), wake * 9 * math.sin(6.6 * t - 1.2), 0))
        return at, self.load.hang(at, yaw, self.lift(t), **kw)

    def pose_at(self, t):
        self.now = {}
        neck, g = self.grub(t)
        self.now['grub'] = g
        self.now['medium'] = self.p1.pose(t, (neck, self.grip1(t)))
        tail = self.load.a.world(*self.load.back[:2], g)
        self.tail, self.neck = tail, neck
        self.now['small'] = self.p2.pose(t, (tail, self.grip2(t)))
        return dict(self.now)

    def grip1(self, t):
        return smooth((t - 2.42) / .5)

    def grip2(self, t):
        return smooth((t - 6.0) / .3)

    @property
    def cast(self):
        return [self.p1.a, self.load.a, self.p2.a]

    def holding(self, t):
        return [(self.p1, self.neck, self.grip1(t) == 1), (self.p2, self.tail, self.grip2(t) == 1)]


class SetDown(Scene):
    """They stop; the sister lowers the back end and lets go; the leader lowers the neck, opens, feels it once and walks on over it."""
    seconds = 5.9

    def medium(self):
        tr = track
        R = self.REACH
        steps = [(-3.0, 1.15, 9, 25.2, .3, .45), (3.75, 6.9, 7.5, 26.0, .4, .2)]
        w = words_of(dict(
            up=tr((.8, 2.35), (1.15, 2.2), (1.35, 2.3), (1.8, 2.3), (2.3, 1.7), (2.5, 1.65), (3.0, 2.2), (4.95, 2.5), (5.6, -.1)),
            pitch=tr((1.0, 13), (1.4, 14), (1.8, 14), (2.35, 5), (2.6, 5), (3.1, 9), (4.9, 6), (5.6, 0)), chest=tr((3.6, 0), (4.8, -3)),
            head=tr((2.4, -30), (3.0, -22), (3.6, -16), (4.1, -4), (5.1, -7)), jaws=tr((2.5, 25), (2.78, 37), (3.2, 34), (3.9, 0)),
            waist=tr((1.6, -23), (2.4, -16), (3.2, -18), (5.0, -18), (5.6, 0)), belly=tr((1.6, 0), (2.35, -4), (2.7, 0)), heavy=tr((1.0, .5), (1.6, 0)),
            step=tr((1.2, 1.3), (4.8, 1.5)), out=tr((3.6, .7), (4.6, 0)), reach=tr((3.6, .3), (4.6, 0))),
            tuck=tr((4.8, .16), (5.6, 0)), pat=self.pat1, air=self.air1)
        self.p1 = Porter(da.Ant('medium'), self.trail, steps, -25.2, words=w)
        self.neck_y = tr((.8, 2.1), (1.12, 1.98), (1.3, 2.1), (1.75, 2.1), (2.2, 1.74), (2.4, self.NECK0))
        self.neck_f = tr((.8, R), (1.15, R + .15), (1.4, R))

    def pat1(self, t, i, side):
        k = smooth((t - 2.0) / .1) * (1 - smooth((t - 3.65 - .1 * i) / .5))
        beat = max(0.0, math.sin(2 * math.pi * (2.6 * t + .5 * i)))
        x, z, _ = self.trail(0)
        return k, [x - side * .5, 2.35 + .5 * beat, z - self.REACH - 1.0 + .2 * i]

    def air1(self, t, i, side):
        return smooth((t - .75) / .4) * (1 - smooth((t - 2.72 - .12 * i) / .35)), (side * 3.3, 3.6 + .12 * math.sin(5 * t + 2 * i), 7.2)

    def sister(self):
        tr = track
        w = words_of(dict(
            up=tr((.8, .3), (1.15, .15), (1.3, .3), (1.6, -.5), (2.0, -.1)), pitch=tr((1.2, 4), (1.6, 0)), head=tr((1.6, 3), (2.1, 6), (3, 0)),
            jaws=tr((1.62, 34), (1.8, 46), (2.3, 40), (2.8, 0)), slide=tr((1.72, 0), (2.15, -1.3)), waist=tr((1.2, -6), (1.7, 0)), heavy=tr((1.0, .6), (1.6, 0)),
            step=1.2), tuck=lambda t: .08, pat=self.pat2, air=self.air2)
        self.GAP = 3.35
        self.p2 = Porter(da.Ant('small'), self.trail, [(-3.0, 1.15, 9, 25.2, .3, .45)], -25.2 - self.GAP, words=w)
        self.lift = tr((.8, .44), (1.12, .34), (1.3, .44), (1.65, 0))

    def pat2(self, t, i, side):
        beat = max(0.0, math.sin(2 * math.pi * (2.2 * t + .5 * i)))
        q = self.load.a.world('fold_7', (0, 2.0, 6.5), self.now['grub'])
        return smooth((t - 1.95 - .15 * i) / .35), [q[0] - side * .55, q[1] + .15 + .4 * beat * (1 - smooth((t - 3.6) / .8)), q[2]]

    def air2(self, t, i, side):
        go = self.p2.going(t)
        tap = go * max(0.0, math.sin(2 * math.pi * (self.p2.strides(t) + .5 * i)))
        return 1.0, (side * (3.0 + .2 * tap), 2.2 + .9 * tap + .1 * math.sin(4.4 * t + 2 * i), 7.0)

    def grub(self, t):
        p1 = self.p1
        s = min(p1.far(t), 0.0)
        go = p1.going(t) if t < 2 else 0.0
        x, z, yaw = self.trail(s + self.neck_f(t))
        side = .09 * go * math.sin(2 * math.pi * (p1.strides(t) - .2))
        at = [x + side, self.neck_y(t) + .05 * go * math.sin(2 * math.pi * (2 * p1.strides(t) - .1)), z]
        wake = smooth((t - 2.9) / .3) * (1 - .6 * smooth((t - 4.0) / .8))
        return at, self.load.hang(at, yaw, self.lift(t), curl=track((1.0, -5), (1.7, -7), (2.4, 0))(t), roll=2.2 * go * math.sin(2 * math.pi * (p1.strides(t) - .3)),
                                  sway=wake * 7 * math.sin(6.6 * t) + 4.5 * go * math.sin(2 * math.pi * (p1.strides(t) - .42)),
                                  head=(track((1, 3), (2.4, 0), (3.1, 7), (4, 2))(t), wake * 8 * math.sin(6.6 * t - 1.2), 0))

    def grip1(self, t):
        return 1 - smooth((t - 2.68) / .5)

    def grip2(self, t):
        return 1 - smooth((t - 1.72) / .4)


def scene(part='baby'):
    """part 'down': the short piece where they set it down."""
    s = SetDown() if part == 'down' else Scene()
    return s.cast, s.pose_at, s.seconds


# --- pictures and films -----------------------------------------------------------------------------------------------------------
def cams_at(sc, t):
    """Beside and a little before them, and from behind on the other side; gliding, and at the end they walk away from it."""
    if isinstance(sc, SetDown):
        at = [0, 1.5, -2.2]
        return [{'from': [47 * .85, 11, -24], 'to': at, 'fov': 20}, {'from': [-36, 19, 26], 'to': at, 'fov': 20}]
    s = sum(sc.p1.far(min(t, 10.0) + .75 * max(t - 10.0, 0) + d) for d in (-.5, -.3, -.1, .1, .3, .5)) / 6
    s = max(s, -4.4) + track((0, 2.4), (2.5, 0), (5.2, -.6), (6.4, -2.2), (9.6, -2.2), (11.0, -1.0))(t)
    x, z, yaw = sc.trail(s)
    at, k = [x, 1.5, z], track((0, .98), (2.4, .76), (6.2, .74), (9.4, .78), (11.0, 1.0))(t)
    low = track((5.0, 0), (6.1, 1), (9.0, 1), (10.2, 0))(t)
    a = track((0, 0), (1, 1))(low)
    off = [-40 * k + (-33 + 40 * k) * a, 21 * k + (4.6 - 21 * k) * a, 32 * k + (1.5 - 32 * k) * a]
    to = [x, 1.5 + .1 * a, z - 1.1 * a]
    return [{'from': [x + 47 * k, 12 * k, z - 23 * k], 'to': at, 'fov': 20}, {'from': [q + d for q, d in zip((x, 0, z), off)], 'to': to, 'fov': 20 - 1.5 * a}]


def _some(job):
    kind, times = job
    sc, out = kind(), []
    for t in times:
        p = sc.pose_at(t)
        out.append((p, [(a.at, a.yaw, a.lift) for a in sc.cast]))
    return out


def bake(sc, times, hands=3):
    """Every moment worked out beforehand in a few processes side by side: a film is then twice as quick, with still one picture-maker."""
    n = len(times)
    jobs = [(type(sc), times[n * i // hands:n * (i + 1) // hands]) for i in range(hands)]
    with ProcessPoolExecutor(hands) as ex:
        return [x for part in ex.map(_some, jobs) for x in part]


def film(sc, out, name, title, slow=None, span=None, size=(620, 460), fps=30):
    t0, t1 = span or (0, sc.seconds)
    k = slow or 1
    with da.stage(sc.cast, cams=['three', 'back'], size=size) as s:
        done = bake(sc, [t0 + i / fps / k for i in range(round((t1 - t0) * k * fps))])

        def at(u):
            poses, places = done[round(u * fps)]
            for a, (a.at, a.yaw, a.lift) in zip(sc.cast, places):
                pass
            s.cams = cams_at(sc, t0 + u / k)
            return poses
        word = f'{title}   ' + (f'{slow} times slower' if slow else 'real speed')
        return s.film(at, (t1 - t0) * k, Path(out) / name, slow=None, title=word, fps=fps)


def sheet(sc, out, name, times, black=False, cols=4, size=(560, 400), one=None):
    from PIL import ImageDraw
    import coat_film as cf
    from PIL import Image
    w, h = size
    n = 1 if one is not None else 2
    im = Image.new('RGB', (w * cols, h * n * ((len(times) + cols - 1) // cols)), 'white')
    with da.stage(sc.cast, cams=['three', 'back'], size=size, black=black) as s:
        for i, t in enumerate(times):
            s.cams = cams_at(sc, t)
            for c, pic in enumerate(s.pictures(sc.pose_at(t))):
                if one is not None and c != one:
                    continue
                xy = (w * (i % cols), h * (i // cols * n + (0 if one is not None else c)))
                im.paste(pic, xy)
                ImageDraw.Draw(im).text((xy[0] + 8, xy[1] + 6), f'{i + 1}' if black else f'{t:.2f}', font=cf.font(20), fill=(0, 0, 0))
    path = Path(out) / name
    im.save(path)
    return path


KEYS = (1.2, 2.2, 3.45, 4.0, 5.6, 6.4, 7.22, 8.1, 9.8)


# --- the check ------------------------------------------------------------------------------------------------------------------------
def boxes(actor, pose):
    """Every cube as (middle, three axes, three half lengths, bone) on the stage."""
    if not hasattr(actor, 'held_boxes'):
        actor.held_boxes = [(b['name'], [q['c'] for q in b['cubes']]) for b in actor.data()['bones']]
    out = []
    for (name, cubes), m in zip(actor.held_boxes, actor.matrices(pose)):
        for c in cubes:
            w = [[m[r] * q[0] + m[3 + r] * q[1] + m[6 + r] * q[2] + m[9 + r] for r in range(3)] for q in (c[0], c[4], c[2], c[1], c[7])]
            ax = [da.sub(w[i], w[0]) for i in (1, 2, 3)]
            ln = [max(math.hypot(*x), 1e-9) for x in ax]
            out.append(([(a + b) / 2 for a, b in zip(w[0], w[4])], [[v / n for v in x] for x, n in zip(ax, ln)], [n / 2 for n in ln], name))
    return out


def depth(a, b):
    """How deep two boxes are in each other (0: apart)."""
    d = da.sub(b[0], a[0])
    if math.hypot(*d) > math.hypot(*a[2]) + math.hypot(*b[2]):
        return 0.0
    best = 99.0
    for x in a[1] + b[1] + [da.cross(p, q) for p in a[1] for q in b[1]]:
        n = math.hypot(*x)
        if n < 1e-6:
            continue
        r = sum(h * abs(sum(p * q for p, q in zip(x, u))) for box in (a, b) for h, u in zip(box[2], box[1]))
        o = (r - abs(sum(p * q for p, q in zip(x, d)))) / n
        if o <= 0:
            return 0.0
        best = min(best, o)
    return best


def check(sc, part=0, parts=1, fps=30, close=True):
    """part of parts: every frame is measured, but the parts can run side by side."""
    last, prev, before = {}, {}, {}
    slide, few, low, grip, miss, deep, snap, jerk = (0.0, 0, ''), (6, 0), (9.0, 0, ''), (0.0, 0, ''), {}, {}, {}, {}
    n_ = round(sc.seconds * fps)
    for i in range(max(0, n_ * part // parts - 12), n_ * (part + 1) // parts):      # a little over the seam: the turns, and feet already down
        t = i / fps
        poses = sc.pose_at(t)
        for w in (x for x in vars(sc).values() if isinstance(x, Porter)):
            a = w.a
            p = poses[a.label]
            for k, v in w.missed.items():
                miss[a.label + ' ' + k] = max((abs(v), t), miss.get(a.label + ' ' + k, (0, 0)))
            few = min(few, (sum(w.down.values()), t))
            for k in da.LEGS:
                q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)
                was = last.get((a.label, k))
                if w.down[k] and was and was[0]:
                    q0 = was[1]                      # where it landed: a slow drift counts as much as a jump
                    slide = max(slide, (math.dist(q, q0), round(t, 2), a.label + ' ' + k))
                else:
                    q0 = q
                last[a.label, k] = (w.down[k], q0)
        for w, spot, on in sc.holding(t):
            if on:
                j = w.a.place(w.jaw_mid(poses[w.a.label]))
                grip = max(grip, (math.dist(j, spot), t, w.a.label))
        bx = {a.label: boxes(a, poses[a.label]) for a in sc.cast}
        for n, bs in bx.items():
            for b in bs:
                y = b[0][1] - sum(h * abs(u[1]) for h, u in zip(b[2], b[1]))
                low = min(low, (y, t, n + ' ' + b[3]))
        if close:
            names = list(bx)
            for n, m in ((x, y) for k, x in enumerate(names) for y in names[k + 1:]):
                for b in bx[n]:
                    for c in bx[m]:
                        d = depth(b, c)
                        if d > .04:
                            key = f'{n} {b[3]} / {m} {c[3]}'
                            deep[key] = max(deep.get(key, (0, 0)), (round(d, 2), round(t, 2)))
        for n, p in poses.items():
            for b, v in p.items():
                m = da.rot(v[0])
                if (n, b) in prev:
                    x = da.mul(m, da.tr(prev[n, b]))
                    ang = math.degrees(math.acos(max(-1, min(1, (x[0][0] + x[1][1] + x[2][2] - 1) / 2))))
                    snap[f'{n} {b}'] = max(snap.get(f'{n} {b}', (0, 0)), (round(ang, 1), round(t, 2)))
                    if (n, b) in before:
                        jerk[f'{n} {b}'] = max(jerk.get(f'{n} {b}', (0, 0)), (round(abs(ang - before[n, b]), 1), round(t, 2)))
                    before[n, b] = ang
                prev[n, b] = m
    print(f'part {part + 1} of {parts}')
    print(f'most a planted foot leaves its spot {slide[0]:.4f} at {slide[1]} ({slide[2]}); fewest feet down {few[0]} at {few[1]:.2f}; lowest point {low[0]:.3f} at {low[1]:.2f} ({low[2]})')
    print(f'jaws from their grip at most {grip[0]:.4f} at {grip[1]:.2f} ({grip[2]}); out of reach {({k: (v[0], round(v[1], 2)) for k, v in miss.items()}) or "never"}')
    print('in each other, stage units (deepest, when):', *([f'\n   {k}: {v}' for k, v in sorted(deep.items(), key=lambda x: -x[1][0])[:24]] or ['never']))
    print('fastest turns a frame:', dict(sorted(snap.items(), key=lambda x: -x[1][0])[:8]))
    print('sharpest changes of that:', dict(sorted(jerk.items(), key=lambda x: -x[1][0])[:8]))


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    out = sys.argv[1]
    for what in sys.argv[2:] or ['check', 'sheet']:
        down = what.startswith('down')              # down, downcheck, downsheet: the same for the setting down
        what = (what[4:] or 'film') if down else what
        sc = SetDown() if down else Scene()
        tag = 'baby-down' if down else 'baby'
        if what.startswith('check'):                # check, or check1/4 ... check4/4 side by side
            a, b = (what[5:] or '1/1').split('/')
            check(sc, int(a) - 1, int(b))
        elif what in ('keys', 'black'):
            print(sheet(sc, out, f'{tag}-{what}.png', KEYS, cols=3, one=0, black=what == 'black'))
        elif what == 'sheet':
            print(sheet(sc, out, f'{tag}-sheet.png', [.3 + (sc.seconds - .4) / 15 * i for i in range(16)]))
        elif what == 'film':
            print(film(sc, out, f'{tag}-1.mp4', 'Setting it down' if down else 'Baby on board'))
        elif what == 'slow':
            print(film(sc, out, f'{tag}-2.mp4', 'Baby on board', 3, (6.1, 9.4)))
