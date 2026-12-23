"""Full-size Matabele ants in half-size tunnels: going in, round a bend, turning round, and two that meet in a bend (Astra's idea: they touch
feelers, then one backs up to the chamber). Offline films only, nothing in the game uses this.
Her waist follows the way; head and gaster follow it as a train does. Every foot is planted on a real spot of the ground, tight in a tunnel, wide
outside it, and stays there; backing up is the same walk run backwards.
    python tools/tunnel_walks.py OUT check SCENE | look SCENE T... | film SCENE A B        SCENE: in, turn, turn15, meet, pass (check only)"""
import io
import math
import subprocess
import sys
from pathlib import Path

from PIL import Image

import half_tunnels as ht
from half_tunnels import U, cf

ZERO = ((0, 0, 0), (0, 0, 0), (1, 1, 1))
FLOOR = 4.0


def smooth(v):
    v = max(0.0, min(1.0, v))
    return v * v * (3 - 2 * v)


class Way:
    """A line on the ground (pixels), its corners rounded, by the length walked."""

    def __init__(self, points, r=4.0):
        pts = [points[0]]
        for a, b, c in zip(points, points[1:], points[2:]):
            da, dc = math.dist(a, b), math.dist(b, c)
            k = min(r, da / 2, dc / 2)
            p, q = [tuple(b[i] + (e[i] - b[i]) * k / d for i in (0, 1)) for e, d in ((a, da), (c, dc))]
            pts += [tuple((1 - u) ** 2 * p[i] + 2 * u * (1 - u) * b[i] + u * u * q[i] for i in (0, 1)) for u in (j / 24 for j in range(25))]
        self.pts = pts + [points[-1]]
        self.s = [0.0]
        for a, b in zip(self.pts, self.pts[1:]):
            self.s.append(self.s[-1] + math.dist(a, b))
        self.end = self.s[-1]

    def __call__(self, s):
        i = 0
        while i < len(self.s) - 2 and self.s[i + 1] < s:
            i += 1
        while i < len(self.s) - 2 and self.s[i + 1] == self.s[i]:
            i += 1
        k = (s - self.s[i]) / (self.s[i + 1] - self.s[i])
        a, b = self.pts[i], self.pts[i + 1]
        return (a[0] + (b[0] - a[0]) * k, a[1] + (b[1] - a[1]) * k)


def arc(cx, z, r, back):
    """The points of a half circle from (cx + r, z) round to (cx - r, z); back: -1 bulges toward -z."""
    return [(cx + r * math.cos(math.pi * i / 16), z + back * r * math.sin(math.pi * i / 16)) for i in range(17)]


def heading(a, b):
    """The yaw that looks from a to b (0: along -z)."""
    return math.degrees(math.atan2(-(b[0] - a[0]), -(b[1] - a[1])))


def turn(a, b):
    return (b - a + 180) % 360 - 180


class Timing:
    """Where she is on her way by the time: keys (t, s, pace)."""

    def __init__(self, *keys):
        self.keys = keys

    def __call__(self, t):
        k = self.keys
        if t <= k[0][0]:
            return k[0][1] + (t - k[0][0]) * k[0][2], k[0][2]
        for (t0, s0, v0), (t1, s1, v1) in zip(k, k[1:]):
            if t <= t1:
                d = t1 - t0
                u = (t - t0) / d
                s = (2 * u ** 3 - 3 * u * u + 1) * s0 + (u ** 3 - 2 * u * u + u) * d * v0 + (3 * u * u - 2 * u ** 3) * s1 + (u ** 3 - u * u) * d * v1
                v = ((6 * u * u - 6 * u) * (s0 - s1) / d + (3 * u * u - 4 * u + 1) * v0 + (3 * u * u - 2 * u) * v1)
                return s, v
        return k[-1][1] + (t - k[-1][0]) * k[-1][2], k[-1][2]


class Planted(ht.Narrow):
    NECK, WAIST = 60, 75                            # the most she bends there (degrees)

    def __init__(self, label, share, way, time, ground):
        super().__init__('matabele_major', label, share, new=True)
        self.lift, self.way, self.time, self.ground = FLOOR * U, way, time, ground
        self.tight = .48 if share > 1 else .55
        self.P = self.speed * self.T / U            # pixels a stride
        self.memo, self.clip = {}, {}

    def line(self, s):
        """Waist, and the headings of the chest, the head and the gaster."""
        k = self.k
        w = self.way(s)
        chest = heading(w, self.way(s + 6 * k))
        neck = max(-self.NECK, min(self.NECK, turn(chest, heading(self.way(s + 6 * k), self.way(s + 13 * k)))))
        tail = max(-self.WAIST, min(self.WAIST, turn(chest, heading(self.way(s - 9 * k), w))))
        return w, chest, neck, tail

    def spot(self, s, q):
        """A point beside her (model units) on the ground when her waist is at s."""
        (x, z), a, _, _ = self.line(s)
        a = math.radians(a)
        px, pz = q[0] * self.k, q[1] * self.k
        return (x + px * math.cos(a) + pz * math.sin(a), z - px * math.sin(a) + pz * math.cos(a))

    def foot(self, g, u):
        u = round(u % 1, 4)
        if (g, u) not in self.clip:
            self.clip[g, u] = self.model.world(f'leg_{g}_foot', self.tips[g], cf.as_lab(cf.clip_pose(self.walk, u * self.T)))
        return self.clip[g, u]

    def plant(self, g, i):
        """Where foot g stands in its stride number i: wide where that spot is outside a tunnel, tight in one."""
        if (g, i) not in self.memo:
            a, n = self.down[g]
            s = (i + a + n / 2) * self.P
            q = self.foot(g, a + n / 2)
            p = self.spot(s, (q[0] * self.tight, q[2]))
            wide = self.ground.open(p)
            if wide:
                p = self.spot(s, (q[0] * (self.tight + (1 - self.tight) * wide), q[2]))
            self.memo[g, i] = self.ground.near(p, .35)
        return self.memo[g, i]

    def pose(self, t):
        s, v = self.time(t)
        still = 1 - smooth(abs(v) / 2.5)
        (x, z), yaw, neck, tail = self.line(s)
        self.at, self.yaw = (x * U, z * U), yaw
        ph = s / self.P
        p = cf.as_lab(cf.clip_pose(self.walk, (ph % 1) * self.T))
        for b, r in (('head', neck), ('petiole', tail)):
            o = p.get(b, ZERO)
            p[b] = ((o[0][0], o[0][1] + self.SIGN * r, o[0][2]), o[1], o[2])
        self.feelers(p, t, still)
        a = math.radians(yaw)
        self.miss, self.far = 0.0, {}
        for g in self.LEGS:
            c, n = self.down[g]
            i = math.floor(ph - c)
            f = ph - c - i
            q, y = self.plant(g, i), self.foot(g, ph)[1]
            low = self.foot(g, c + n / 2)[1]
            if f > n:                               # in the air: on its way to the next spot; if she stands still it is put down
                w = smooth((f - n) / (1 - n))
                m = self.plant(g, i + 1)
                w += ((1.0 if w > .5 else 0.0) - w) * still
                q = tuple(b + (d - b) * w for b, d in zip(q, m))
                y += (low - y) * still
            else:
                y = low
            dx, dz = q[0] - x, q[1] - z
            goal = ((dx * math.cos(a) - dz * math.sin(a)) / self.k, y, (dx * math.sin(a) + dz * math.cos(a)) / self.k)
            self.miss = max(self.miss, self._leg(p, g, goal) * self.k)
        return p

    touch = ()                                      # (from, to): when she greets with her feelers

    def feelers(self, p, t, still):
        for k, side in enumerate('lr'):
            m = 1 if side == 'l' else -1
            up = 5 * math.sin(t * 5.1 + 1.7 * k + len(self.label))
            out = 6 * math.sin(t * 3.3 + 2.6 * k)
            for a, b in self.touch:
                w = smooth((t - a) / .35) * smooth((b - t) / .35)
                up += w * (9 * math.sin(t * 2 * math.pi * 3.2 + math.pi * k) - up)      # quick little taps, one feeler after the other
                out += w * (5 * math.sin(t * 2 * math.pi * 1.6 + k) + 8 - out)
            o = p.get(f'antenna_{side}_1', ZERO)
            p[f'antenna_{side}_1'] = ((o[0][0] + up, o[0][1] + m * out * self.SIGN, o[0][2]), o[1], o[2])


class Ground:
    """The free floor: tunnels and rooms as rectangles (x0, x1, z0, z1) in pixels; the same dug out of cubes of soil."""

    def __init__(self, tunnels, rooms, box):
        self.tunnels, self.rooms, self.box = tunnels, rooms, box

    def open(self, p):
        """0 in a tunnel, 1 from a pixel inside a room on."""
        return max((smooth(min(p[0] - a, b - p[0], p[1] - c, d - p[1])) for a, b, c, d in self.rooms), default=0.0)

    def out(self, p):
        """How deep a point is in the soil."""
        return min(math.hypot(max(a - p[0], 0, p[0] - b), max(c - p[1], 0, p[1] - d)) for a, b, c, d in self.tunnels + self.rooms)

    def near(self, p, m):
        best = min(((min(max(p[0], a + m * (a != self.box[0])), b - m), min(max(p[1], c + m), d - m)) for a, b, c, d in self.rooms + self.tunnels), key=lambda q: math.dist(p, q))
        return p if any(a + m <= p[0] <= b - m and c + m <= p[1] <= d - m for a, b, c, d in self.rooms + self.tunnels) else best

    def soil(self):
        x0, x1, z0, z1 = (v // 4 for v in self.box)
        c = {(x, y, z) for x in range(x0, x1) for y in range(3) for z in range(z0, z1)}
        return ht.Soil({q for q in c if not q[1] or self.out((q[0] * 4 + 2, q[2] * 4 + 2)) > 0})


# --- the scenes ------------------------------------------------------------------------------------------------------------
def above(x, z, high, fov=30):
    return {'from': (x * U, (4 + high) * U, z * U + .02), 'to': (x * U, 4 * U, z * U), 'fov': fov, 'fixed': True}


def see(at, to, fov=34):
    return {'from': tuple(v * U for v in at), 'to': tuple(v * U for v in to), 'fov': fov, 'fixed': True}


CHAMBER = (-24, 28, -40, -8)
GROUND = ([(0, 8, -8, 16), (0, 40, 8, 16)], [CHAMBER], (-24, 40, -40, 24))      # a chamber, a tunnel out of it, and its bend


def going_in():
    """Out of the chamber, legs drawn in at the hole, and round a bend."""
    way = Way([(-14, -38), (-9, -29), (4, -17), (4, 12), (60, 12)], 5.5)
    a = Planted('a', 1.2, way, Timing((0, 4, 6.5), (9, 62.5, 6.5)), Ground(*GROUND))
    b = Planted('b', 1.0, way, Timing((0, -11, 6.5), (9, 47.5, 6.5)), a.ground)

    def cams(t):
        k = smooth((t - 3.6) / 2.4)
        return [above(1 + 6 * k, -14 + 20 * k, 52), see((3 - 3 * k, 27, -37 + 13 * k), (4 + 2 * k, 4, -9 + 14 * k))]
    return a.ground, [a, b], cams, 9.0


def turning(share=1.2, r=1.9):
    """She turns round inside the tunnel, folding at the waist."""
    g = Ground([(0, 8, -20, 32)], [], (-12, 20, -20, 32))
    way = Way([(4 + r, 40), (4 + r, 12)] + arc(4, 0, r, -1) + [(4 - r, 12), (4 - r, 50)], .01)
    a = Planted('a', share, way, Timing((0, 22, 6), (2, 33, 4.5), (5, 47, 4.5), (7, 58, 6)), g)
    return g, [a], lambda t: [above(4, 3, 34), see((4, 21, 23), (4, 4, 1.5), 30)], 7.0


def turning_usual():
    return turning(1.0, 1.7)


def meeting():
    """Two of the biggest meet in the bend. They touch feelers; the one nearer the chamber backs up into it, lets the other by, and goes on."""
    g = Ground(*GROUND)
    a = Planted('a', 1.2, Way([(-20, -30), (-6, -24), (4, -14), (4, 12), (60, 12)], 5.5), None, g)
    b = Planted('b', 1.2, Way([(60, 12), (4, 12), (4, -14), (14, -24), (20, -60)], 5.5), None, g)
    at = lambda q, p: min((i / 20 for i in range(round(q.way.end * 20))), key=lambda s: math.dist(q.way(s), p))  # noqa: E731
    ma, mb, back = at(a, (4, 4.2)), at(b, (11.8, 12)), at(a, (-10.5, -26.5))
    far = at(b, (15, -30))
    a.time = Timing((0, ma - 15.5, 6.5), (2.7, ma, 0), (4.9, ma, 0), (6.0, ma - 3.5, -5.5), (10.2, back + 2.5, -5), (11.2, back, 0), (12.6, back, 0), (13.6, back + 3.5, 6.5), (17, back + 25.6, 6.5))
    b.time = Timing((0, mb - 17.5, 6.5), (3.0, mb, 0), (6.1, mb, 0), (7.1, mb + 3, 5.5), (12.6, mb + 33.5, 6), (13.6, mb + 40, 7), (17, mb + 64, 7))
    a.touch, b.touch = ((2.75, 5.0),), ((2.95, 5.2),)
    assert far > mb

    def cams(t):
        k = smooth((t - 5.6) / 3.5)
        return [above(6 - 4 * k, 7 - 23 * k, 34 + 20 * k), see((8 - 6 * k, 36 - 4 * k, -7 - 37 * k), (8 - 5 * k, 4, 9.5 - 25 * k), 26 + 12 * k)]
    return g, [a, b], cams, 17.5


def passing():
    """Only measured: two of the biggest side by side round the bend, one in the outer lane, one in the inner."""
    g = Ground(*GROUND)
    o = Way([(2.05, -60), (2.05, 13.95), (90, 13.95)], 3.9)
    n = Way([(90, 10.05), (5.95, 10.05), (5.95, -60)], .8)
    return g, [Planted('a', 1.2, o, Timing((0, 60, 6), (6, 96, 6)), g), Planted('b', 1.2, n, Timing((0, 65, 6), (6, 101, 6)), g)], None, 6.0


SCENES = {'in': going_in, 'turn': turning, 'turn15': turning_usual, 'meet': meeting, 'pass': passing}
Planted.SIGN = 1


# --- looking and measuring ---------------------------------------------------------------------------------------------------
def solid(a, p, legs=False, n=3):
    """Points all over her boxes (pixels), her feelers left out; legs: only them, else all but them."""
    out = []
    for m, b in zip(a.matrices(p), a.boxes):
        if 'anten' in b['name'] or b['name'].startswith('leg_') != legs:
            continue
        for q in b['cubes']:
            c = q['c']
            for i in range(n + 1):
                for j in range(n + 1):
                    for k in range(n + 1):
                        if n > 1 and 0 < i < n and 0 < j < n and 0 < k < n:
                            continue
                        o = [c[0][d] + (c[4][d] - c[0][d]) * i / n + (c[2][d] - c[0][d]) * j / n + (c[1][d] - c[0][d]) * k / n for d in range(3)]
                        out.append(tuple((o[0] * m[d] + o[1] * m[3 + d] + o[2] * m[6 + d] + m[9 + d]) / U for d in range(3)))
    return out


def nearest(a, b, c=1.5):
    """The least distance between two heaps of points, or c if it is more."""
    box = {}
    for q in b:
        box.setdefault(tuple(math.floor(v / c) for v in q), []).append(q)
    best = c
    for q in a:
        x, y, z = (math.floor(v / c) for v in q)
        for i in (x - 1, x, x + 1):
            for j in (y - 1, y, y + 1):
                for k in (z - 1, z, z + 1):
                    for w in box.get((i, j, k), ()):
                        best = min(best, math.dist(q, w))
    return best


def check(name, a0=0.0, b=99.0, step=.1):
    ground, ants, _, end = SCENES[name]()
    end = min(end, b)
    for a in ants:
        a.boxes = a.data()['bones']
    worst = {}

    def note(what, v, t):
        if v > worst.get(what, (0, 0))[0]:
            worst[what] = (v, t)
    near = (9e9, 0)
    for i in range(round((end - a0) / step) + 1):
        t = a0 + i * step
        pts = []
        for a in ants:
            p = a.pose(t)
            x0, x1, z0, z1 = ground.box
            inside = x0 + 6 < a.at[0] / U < x1 - 6 and z0 + 6 < a.at[1] / U < z1 - 6
            if not inside:
                continue
            _, _, neck, tail = a.line(a.time(t)[0])
            body, legs = solid(a, p, n=1), solid(a, p, True, 1)
            note(f'{a.label} body in the soil', max(ground.out((q[0], q[2])) for q in body), t)
            note(f'{a.label} legs in the soil', max(ground.out((q[0], q[2])) for q in legs), t)
            note(f'{a.label} foot off its spot', a.miss, t)
            note(f'{a.label} neck bent', abs(neck), t)
            note(f'{a.label} waist bent', abs(tail), t)
            note(f'{a.label} height', max(q[1] for q in body + legs) - FLOOR, t)
            pts.append((solid(a, p, n=2) + solid(a, p, True, 3)) if len(ants) > 1 else [])
        if len(pts) == 2:
            near = min(near, (nearest(*pts), t))
    for k, (v, t) in sorted(worst.items()):
        print(f'{name}: {k} {v:.2f} at {t:.1f} s')
    if near[0] < 9e8:
        print(f'{name}: the two ants nearest {near[0]:.2f} at {near[1]:.1f} s (1.50 means that or more)')


def main():
    out, what, name = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
    if what == 'check':
        return check(name, *map(float, sys.argv[4:]))
    ground, ants, cams, end = SCENES[name]()

    def gone(a):
        x0, x1, z0, z1 = ground.box
        x, z = a.at[0] / U, a.at[1] / U
        return not (x0 + 1 < x < x1 - 1 and z0 + 1 < z < z1 - 1)
    w, h = 760, 600
    with cf.Stage([ground.soil(), *ants], cams=cams(0), size=(w, h), ground=U) as s:
        def picture(t):
            s.cams = [s._cam(c, (0, 0, 0), 1) for c in cams(t)]
            p = {a.label: a.pose(t) for a in ants}
            im = Image.new('RGB', (w * 2, h))
            for i, q in enumerate(s.pictures(p, hidden={a.label: [b['name'] for b in a.bones] for a in ants if gone(a)})):
                im.paste(q, (i * w, 0))
            return im
        if what == 'look':
            ts = [float(v) for v in sys.argv[4:]]
            sheet = Image.new('RGB', (w * 2, h * len(ts)))
            for i, t in enumerate(ts):
                sheet.paste(picture(t), (0, h * i))
            sheet.resize((sheet.width * 2 // 3, sheet.height * 2 // 3)).save(out / f'tw_{name}.jpg', quality=88)
        else:
            a, b = float(sys.argv[4]), min(end, float(sys.argv[5]))
            ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', '30', '-i', '-', '-c:v', 'libx264', '-crf', '20', '-pix_fmt', 'yuv420p',
                                   str(out / f'tw_{name}_{a:g}.mp4')], stdin=subprocess.PIPE)
            for i in range(round((b - a) * 30)):
                buf = io.BytesIO()
                picture(a + i / 30).save(buf, 'JPEG', quality=92)
                ff.stdin.write(buf.getvalue())
            ff.stdin.close()
            ff.wait()


if __name__ == '__main__':
    main()
