"""The driver ants' walk, on any path. The feel is the user's and Astra's termite walk (Termites 2.0, tools/termite_movement.py on
codex/astra-colonies): a foot that is down stays on its spot of the ground, the steps are not quite even, the feelers go into a turn first,
then the head, then the body, and the belly comes last. New for the ants: quicker, a waist that bends in two places, and feelers that
tap the ground ahead by turns, each held on its spot for a moment.   python tools/driver_ants_walk.py OUT [check|sheet|film|slow]  (film and slow can run side by side)

    w = Walk(Ant('medium'), path)      path(t) -> (x, z, heading in degrees, + to her right as Actor.yaw), stage units
    pose = w.pose(t)                   also puts the ant in her place on the stage
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402

TRIPOD = {'l1': 0, 'r2': 0, 'l3': 0, 'r1': .5, 'l2': .5, 'r3': .5}
# period: seconds a stride; travel: how far a stride goes; lift: how high a foot comes; all but the period in her own model's units
GAITS = {'medium': dict(period=.36, travel=7.3, lift=1.5, up=-.1)}
DOWN = .58                                          # the part of a stride a foot is down: more than half, so three always are
TAP = .18                                           # the same for a feeler's tip


def smooth(v):
    v = min(1.0, max(0.0, v))
    return v * v * (3 - 2 * v)


class Walk:
    def __init__(self, ant, path, **gait):
        self.a, self.path = ant, path
        self.g = {**GAITS.get(ant.name, {}), **gait}
        self.period = self.g['period']
        self.tip = {}
        for s in 'lr':
            b = ant.model.by[f'antenna_{da.SIDE[s]}_2']
            far = min(b['cubes'], key=lambda c: c['origin'][2])
            self.tip[s] = (b['name'], tuple(far['origin'][i] + far['size'][i] / 2 for i in range(3)))

    @staticmethod
    def speed(ant, **gait):
        g = {**GAITS.get(ant.name, {}), **gait}
        return g['travel'] * ant.size / g['period']

    # --- the beat: strides done at t, a little uneven, and the time of a beat -------------------------------------------
    def strides(self, t):
        return t / self.period + .024 / self.period * math.sin(3.3 * t)

    def when(self, n):
        t = n * self.period
        for _ in range(12):
            t = n * self.period - .024 * math.sin(3.3 * t)
        return t

    # --- the ground and her own frame -----------------------------------------------------------------------------------
    def out(self, state, p):
        """A point beside her (left, forward; her units) as a place on the stage."""
        x, z, yaw = state
        a = math.radians(yaw)
        px, pz = p[0] * self.a.size, -p[1] * self.a.size
        return (x + px * math.cos(a) + pz * math.sin(a), z - px * math.sin(a) + pz * math.cos(a))

    def back(self, state, q):
        x, z, yaw = state
        a, dx, dz = math.radians(yaw), q[0] - x, q[1] - z
        return ((dx * math.cos(a) - dz * math.sin(a)) / self.a.size, -(dx * math.sin(a) + dz * math.cos(a)) / self.a.size)

    def stepped(self, t, off, down, spot):
        """Where something that steps is: (place on the stage, how far through its lift: 0 down). spot(time) -> where it is put."""
        phase = self.strides(t) + off
        n = math.floor(phase)
        u = phase - n
        here = spot(self.when(n + down / 2 - off))
        if u <= down:
            return here, 0.0
        v = (u - down) / (1 - down)
        there = spot(self.when(n + 1 + down / 2 - off))
        k = smooth(v)
        return (here[0] + (there[0] - here[0]) * k, here[1] + (there[1] - here[1]) * k), v

    def pose(self, t):
        a, g, P = self.a, self.g, self.period
        now = self.path(t)
        a.at, a.yaw = (now[0], now[1]), now[2]
        feet = {}
        for k, off in TRIPOD.items():
            home = (a.tip[k][0], -a.tip[k][2])
            spot, v = self.stepped(t, off, DOWN, lambda s, home=home: self.out(self.path(s), home))
            x, f = self.back(now, spot)
            feet[k] = (x - home[0], g['lift'] * math.sin(math.pi * v) ** 1.3, f - home[1])
        self.feet = feet
        ahead = lambda s: self.path(t + s * P)[2]  # noqa: E731    her heading so many strides from now
        beat = lambda k, late=0.0: math.sin(2 * math.pi * (k * (self.strides(t) - late) - .5 * DOWN))  # noqa: E731
        look = -.62 * (ahead(.75) - now[2])              # the kit's turns are + to her left
        trail = [now[2] - ahead(-.35), ahead(-.35) - ahead(-.8)]
        kw = dict(up=g['up'] + .09 * beat(2), roll=.9 * beat(1), yaw=1.1 * beat(1, .1), feet=feet,
                  chest=(-3, .3 * look, 0), head=(-7 + 1.1 * beat(2, .12), .7 * look - 1.6 * beat(1, .16), 0),
                  waist=(0, .75 * trail[0] - 1.6 * beat(1, .15), 0), belly=(1.2 * beat(2, .2), .8 * trail[1] - 2.4 * beat(1, .27), 0))
        p = a.pose(**kw)
        self.missed = dict(a.missed)
        lead = .5 * (ahead(1.1) - now[2])             # the feelers are the first to know
        self.taps = {}
        for i, s in enumerate('lr'):
            side = 1 if s == 'l' else -1

            def spot(at, side=side):
                st = self.path(at)
                r = math.radians(.55 * (self.path(at + 1.1 * P)[2] - st[2]))
                x, f = side * 2.6, 7.9
                return self.out(st, (x * math.cos(r) - (f - 5) * math.sin(r), 5 + (f - 5) * math.cos(r) + x * math.sin(r)))
            q, v = self.stepped(t, .30 + .5 * i, TAP, spot)     # each comes down just before the front foot on her other side
            x, f = self.back(now, q)
            rise = math.sin(math.pi * v)
            goal = (x + side * .8 * rise, .2 + 1.6 * rise, -f - .6 * rise)
            self.taps[s] = v == 0
            self._reach(p, s, goal, lead)
        return p

    def _reach(self, p, s, goal, lead):
        """Turns the two halves of a feeler so that its tip is at the goal, as near as can be to how she usually holds them."""
        w = 1 if s == 'l' else -1
        one, two = f'antenna_{da.SIDE[s]}_1', f'antenna_{da.SIDE[s]}_2'
        rest = (-14.0, 2.0 - w * .4 * lead, -26.0, 0.0)
        v = list(rest)

        def put(v):
            p[one] = ((-v[0], -w * v[1], 0), (0, 0, 0), (1, 1, 1))
            p[two] = ((-v[2], -w * v[3], 0), (0, 0, 0), (1, 1, 1))
            return self.a.model.world(self.tip[s][0], self.tip[s][1], p)
        for _ in range(7):
            q = put(v)
            e = [b - a for a, b in zip(q, goal)]
            J = []
            for i in range(4):
                u = list(v)
                u[i] += 1
                J.append([b - a for a, b in zip(q, put(u))])
            # least squares with a weak pull home: (J Jt + c) x = J e + c (rest - v)
            c = .0004
            M = [[sum(J[i][k] * J[j][k] for k in range(3)) + (c if i == j else 0) for j in range(4)]
                 + [sum(J[i][k] * e[k] for k in range(3)) + c * (rest[i] - v[i])] for i in range(4)]
            for i in range(4):
                for j in range(i + 1, 4):
                    k = M[j][i] / M[i][i]
                    M[j] = [x - k * y for x, y in zip(M[j], M[i])]
            d = [0.0] * 4
            for i in range(3, -1, -1):
                d[i] = (M[i][4] - sum(M[i][j] * d[j] for j in range(i + 1, 4))) / M[i][i]
            big = max(1.0, max(abs(x) for x in d) / 25)
            v = [x + y / big for x, y in zip(v, d)]
        put(v)


def heading_path(heading, speed, start=(0.0, 0.0), t0=-2.0, t1=20.0, n=200):
    """A path from her heading over time (degrees): she always walks the way she faces, and
    slower the harder she turns, or the feet on the outside would step past each other."""
    xs, zs, x, z = [], [], 0.0, 0.0
    for i in range(round((t1 - t0) * n) + 1):
        xs.append(x)
        zs.append(z)
        t = t0 + (i + .5) / n
        a, bend = math.radians(heading(t)), abs(heading(t + .1) - heading(t - .1)) * 5
        go = speed * (1 - .5 * smooth(bend / 95)) / n
        x, z = x - math.sin(a) * go, z - math.cos(a) * go
    i0 = round(-t0 * n)
    ox, oz = xs[i0] - start[0], zs[i0] - start[1]

    def path(t):
        f = min(max((t - t0) * n, 0), len(xs) - 1.001)
        i, k = int(f), f - int(f)
        return (xs[i] + (xs[i + 1] - xs[i]) * k - ox, zs[i] + (zs[i + 1] - zs[i]) * k - oz, heading(t))
    return path


SECONDS = 8.0


def heading(t):
    """The film's way: straight, a small wander, then a wide turn to her left and straight on."""
    return 13 * math.sin(2.1 * (t - 1.4)) * smooth((t - 1.4) / .5) * smooth((4.4 - t) / .6) - 125 * smooth((t - 4.2) / 2.0)


def walker(name='medium', head=heading, start=(-20, 42)):
    a = da.Ant(name)
    return a, Walk(a, heading_path(head, Walk.speed(a), start))


def check(seconds=SECONDS, fps=60, **kw):
    a, w = walker(**kw)
    last, slide, down_min, low, tipmax, missed, turn = {}, 0.0, 6, 9.0, 0.0, {}, {}
    prev, near, cross = None, 99.0, -99.0
    for i in range(round(seconds * fps)):
        t = i / fps
        p = w.pose(t)
        for k, v in w.missed.items():
            missed[k] = max(abs(v), missed.get(k, 0))
        down = 0
        for k, off in TRIPOD.items():
            u = (w.strides(t) + off) % 1
            q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)
            if u <= DOWN:
                down += 1
                if last.get(k, (None, None))[0]:
                    slide = max(slide, math.dist(q, last[k][1]))
            last[k] = (u <= DOWN, q)
        down_min = min(down_min, down)
        for s in 'lr':
            for i1, i2 in ((1, 2), (2, 3)):
                near = min(near, math.dist(last[f'{s}{i1}'][1], last[f'{s}{i2}'][1]) / a.size)
                cross = max(cross, a.tip[f'{s}{i1}'][2] - a.tip[f'{s}{i2}'][2] + w.feet[f'{s}{i2}'][2] - w.feet[f'{s}{i1}'][2])
        for s in 'lr':
            q = a.world(*w.tip[s], p)
            if w.taps[s]:
                tipmax = max(tipmax, q[1])
            low = min(low, q[1])
        ms = a.matrices(p)
        for b, m in zip(a.data()['bones'] if i == 0 else check.bones, ms):
            for q in b['cubes']:
                for c in q['c']:
                    low = min(low, m[1] * c[0] + m[4] * c[1] + m[7] * c[2] + m[10])
        if i == 0:
            check.bones = a.data()['bones']
        if prev:
            for b in p:
                if b in prev:
                    turn[b] = max(turn.get(b, 0), max(abs(x - y) for x, y in zip(p[b][0], prev[b][0])))
        prev = p
    print(f'{a.name}: speed {Walk.speed(a):.1f} stage units a second = {Walk.speed(a) / da.PER_BLOCK:.2f} blocks a second; {1 / w.period:.1f} strides a second')
    print(f'fewest feet down {down_min}; most a planted foot slides {slide:.3f}; highest a tapping tip {tipmax:.2f}; lowest point of her {low:.2f}; out of reach {missed or "never"}')
    print(f'nearest two feet of a side {near:.2f} of her units; a foot passes the one before it by {cross:.2f} (below 0: never)')
    print('fastest turns, degrees a frame:', {k: round(v, 1) for k, v in sorted(turn.items(), key=lambda x: -x[1])[:6]})


def follow(a, k=1.0):
    """The film's two cameras, going along with her: beside and in front, and from above."""
    x, z = a.at
    at = [x, 1.6, z]
    return [{'from': [x + 34 * k, 17 * k, z - 32 * k], 'to': at, 'fov': 20}, {'from': [x + .1, 60 * k, z + 3], 'to': at, 'fov': 20}]


def shoot(out, what, seconds=SECONDS, **kw):
    a, w = walker(**kw)
    with da.stage([a], cams=['three', 'top'], size=(600, 500)) as s:
        eye = {}

        def at(t):
            p = w.pose(t)
            # the cameras glide: her way over a short while, not each step
            c = [sum(w.path(t + d)[i] for d in (-.3, -.15, 0, .15, .3)) / 5 for i in (0, 1)]
            hold, a.at = a.at, tuple(c)
            s.cams = follow(a)
            a.at = hold
            eye['t'] = t
            return {a.label: p}
        if what == 'film':
            print(s.film(at, seconds, Path(out) / f'walk-{a.name}-1.mp4', slow=None, title=f'{a.name} worker, not finished   real speed'))
        elif what == 'slow':
            print(s.film(lambda t: at(3.9 + t / 4), 8.8, Path(out) / f'walk-{a.name}-2.mp4', slow=None, title=f'{a.name} worker, not finished   4 times slower'))
        else:
            shots = []
            for t in (1.0, 1.06, 1.12, 1.18, 1.24, 1.30, 4.3, 4.6, 4.9, 5.2, 5.6, 6.1):
                poses = at(t)
                for c, im in enumerate(s.pictures(poses)):
                    shots.append((t, c, im.resize((420, 350))))
            from PIL import Image, ImageDraw
            sheet = Image.new('RGB', (420 * 6, 350 * 4))
            for n, (t, c, im) in enumerate(shots):
                i = n // 2
                ImageDraw.Draw(im).text((8, 6), f'{t:.2f}', fill=(0, 0, 0))
                sheet.paste(im, (420 * (i % 6), 350 * (i // 6 * 2 + c)))
            sheet.save(Path(out) / f'walk-{a.name}.png')
            print('sheet')


if __name__ == '__main__':
    out, what = sys.argv[1], (sys.argv[2:] or ['check', 'sheet'])
    for x in what:
        check() if x == 'check' else shoot(out, x)
