"""Full-size Matabele ants in half-size tunnels: going in, round a bend, turning round, and two that meet in a bend (Astra's idea: they touch
feelers, then one backs up to the chamber). Offline films only, nothing in the game uses this.
Her waist follows the way; head and gaster follow it as a train does. Every foot is planted on a real spot of the ground, tight in a tunnel, wide
outside it, and stays there; backing up is the same walk run backwards.
    python tools/tunnel_walks.py OUT check SCENE | look SCENE T... | film SCENE A B        SCENE: in, turn, turn15, meet, pass (check only), slope, steep (check only),
    shaft, shaftload (check only), loaded, rescue, rescueslope and rescueshaft (check only)"""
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
        each = r if isinstance(r, (list, tuple)) else [r] * len(points)
        for a, b, c, r in zip(points, points[1:], points[2:], each):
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
    LOOK = 13                                       # how far ahead her head points (model units)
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
        neck = max(-self.NECK, min(self.NECK, turn(chest, heading(self.way(s + 6 * k), self.way(s + self.LOOK * k)))))
        tail = max(-self.WAIST, min(self.WAIST, turn(chest, heading(self.way(s - 9 * k), w))))
        return w, chest, neck, tail

    def frame(self, s):
        """Where the ground under her waist is, her right, up and back, and how her head and her gaster turn (bone rotations)."""
        (x, z), a, neck, tail = self.line(s)
        c, n = math.cos(math.radians(a)), math.sin(math.radians(a))
        return ((x, FLOOR, z), (c, 0, -n), (0, 1, 0), (n, 0, c)), (0, neck, 0), (0, tail, 0)

    def spot(self, s, q):
        """A point beside her (model units: right, back) when her waist is at s."""
        o, right, _, back = self.frame(s)[0]
        return tuple(o[i] + (q[0] * right[i] + q[1] * back[i]) * self.k for i in range(3))

    def settle(self, p):
        """The nearest spot a foot can stand on."""
        x, z = self.ground.near((p[0], p[2]), .35)
        return x, FLOOR, z

    def place(self, p):
        o, right, up, back = self.now
        return tuple(o[i] * U + (p[0] * right[i] + p[1] * up[i] + p[2] * back[i]) * self.size for i in range(3))

    def foot(self, g, u):
        u = round(u % 1, 4)
        if (g, u) not in self.clip:
            self.clip[g, u] = self.model.world(f'leg_{g}_foot', self.tips[g], cf.as_lab(cf.clip_pose(self.walk, u * self.T)))
        return self.clip[g, u]

    then = None                                     # (when, way): from then on she goes another way (she stands still at that moment)
    glance = ()                                     # (from, to, degrees): when she turns her head aside

    def on_way(self, t):
        """The way she is on at t, eased over from the first to the second."""
        if self.then:
            b, one, two = smooth((t - self.then[0]) / 1.2), self.first, self.then[1]
            self.way = one if b == 0 else two if b == 1 else lambda s: tuple(x + (y - x) * b for x, y in zip(one(s), two(s)))

    def plant(self, g, i):
        """Where foot g stands in its stride number i: wide where that spot is outside a tunnel, tight in one."""
        if (g, i) not in self.memo:
            now = self.way
            if self.then:                           # a foot that stood when she changed her way stands on till it is lifted
                c, n = self.down[g]
                ph = self.time(self.then[0])[0] / self.P - c
                last = math.floor(ph) + (smooth((ph % 1 - n) / (1 - n)) > .5)
                self.way = self.first if i <= last else self.then[1]
            a, n = self.down[g]
            s = (i + a + n / 2) * self.P
            q = self.foot(g, a + n / 2)
            p = self.spot(s, (q[0] * self.tight, q[2]))
            wide = self.ground.open((p[0], p[2]))
            if wide:
                p = self.spot(s, (q[0] * (self.tight + (1 - self.tight) * wide), q[2]))
            self.memo[g, i] = self.settle(p)
            self.way = now
        return self.memo[g, i]

    load, nod = None, 0
    now = ((0, 0, 0), (1, 0, 0), (0, 1, 0), (0, 0, 1))

    def pose(self, t):
        s, v = self.time(t)
        still = 1 - smooth(abs(v) / 2.5)
        self.on_way(t)
        self.now, neck, tail = self.frame(s)
        o, right, up, back = self.now
        self.at = (o[0] * U, o[2] * U)
        ph = s / self.P
        p = cf.as_lab(cf.clip_pose(self.walk, (ph % 1) * self.T))
        if self.load:                               # her head and jaws as the game holds them round a bundle
            p.update(cf.as_lab(cf.clip_pose(self.load.clip, t % self.load.clip['animation_length'])))
        neck = tuple(x + sum(d * smooth((t - i) / .7) * smooth((j - t) / .7) for i, j, d in self.glance) * (y == 1) for y, x in enumerate(neck))
        for b, r in (('head', neck), ('petiole', tail)):
            q = p.get(b, ZERO)
            p[b] = (tuple(x + y for x, y in zip(q[0], r)), q[1], q[2])
        self.feelers(p, t, still)
        if isinstance(self.load, Hurt):
            self.load.head(p, t)
        self.miss = 0.0
        for g in self.LEGS:
            c, n = self.down[g]
            i = math.floor(ph - c)
            f = ph - c - i
            q, lift = self.plant(g, i), 0.0
            low = self.foot(g, c + n / 2)[1]
            if f > n:                               # in the air: on its way to the next spot; if she stands still it is put down
                w = smooth((f - n) / (1 - n))
                m = self.plant(g, i + 1)
                w += ((1.0 if w > .5 else 0.0) - w) * still
                over = abs(sum((e - d) * u for d, e, u in zip(q, m, up)))       # over a step or a corner: higher
                q = tuple(d + (e - d) * w for d, e in zip(q, m))
                lift = ((self.foot(g, ph)[1] - low) * self.k + min(1.2, over * .5) * math.sin(math.pi * w)) * (1 - still)
            d = [q[j] - o[j] + up[j] * lift for j in range(3)]
            goal = (sum(x * y for x, y in zip(d, right)) / self.k, sum(x * y for x, y in zip(d, up)) / self.k + low, sum(x * y for x, y in zip(d, back)) / self.k)
            self.miss = max(self.miss, self._leg(p, g, goal) * self.k)
        self.last = p
        if isinstance(self.load, Hurt):
            self.load.follow(t)
        return p

    touch = ()                                      # (from, to): when she greets with her feelers

    def feelers(self, p, t, still):
        if self.load:
            return
        for k, side in enumerate('lr'):
            m = 1 if side == 'l' else -1
            up = 5 * math.sin(t * 5.1 + 1.7 * k + len(self.label))
            out = 6 * math.sin(t * 3.3 + 2.6 * k)
            for a, b in self.touch:
                w = smooth((t - a) / .35) * smooth((b - t) / .35)
                up += w * (9 * math.sin(t * 2 * math.pi * 3.2 + math.pi * k) - up)      # quick little taps, one feeler after the other
                out += w * (5 * math.sin(t * 2 * math.pi * 1.6 + k) + 8 - out)
            o = p.get(f'antenna_{side}_1', ZERO)
            p[f'antenna_{side}_1'] = ((o[0][0] + up, o[0][1] + m * out, o[0][2]), o[1], o[2])


class Climber(Planted):
    """On a line up and down (z, y) at one x: floors, steps, walls. real: the soil's own surface, corner by corner; way: the smoother line her
    waist takes over it. side: 1 if she starts toward -z, -1 toward +z."""

    def __init__(self, label, share, way, time, ground, real, x, side):
        self.real, self.x, self.side = real, x, side
        super().__init__(label, share, way, time, ground)

    def frame(self, s):
        k = self.k
        ang = lambda a, b: math.degrees(math.atan2((b[1] - a[1]), -(b[0] - a[0]) * self.side))  # noqa: E731    0 level, 90 straight up
        w, f = self.way(s), self.way(s + 6 * k)
        chest = ang(w, f)
        neck = max(-self.NECK, min(self.NECK, turn(chest, ang(f, self.way(s + self.LOOK * k)))))
        if isinstance(self.load, Hurt):             # a wounded one is held up till she is past an edge, never bowed into it
            neck = max(neck, 10 * smooth(-neck / 15) if self.way(s + 12)[1] >= self.way(s - 12)[1] else -20)      # (lifted on the way up, bowed a little on the way down)
        self.nod = neck
        tail = max(-self.WAIST, min(self.WAIST, turn(chest, ang(self.way(s - 9 * k), w))))
        c, n, d = math.cos(math.radians(chest)), math.sin(math.radians(chest)), self.side
        # (a bone's rotation about x below 0 lifts the head; behind her the same turn lowers)
        return ((self.x, w[1], w[0]), (d, 0, 0), (0, c, n * d), (0, -n, c * d)), (self.PITCH * (neck + (6 if self.load else 0)), 0, 0), (self.PITCH * tail, 0, 0)

    PITCH = -1

    def settle(self, p):
        best = None
        for a, b in zip(self.real, self.real[1:]):
            d = math.dist(a, b)
            m = min(.3, d / 4) / d
            u = max(m, min(1 - m, ((p[2] - a[0]) * (b[0] - a[0]) + (p[1] - a[1]) * (b[1] - a[1])) / d / d))
            q = (a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u)
            e = math.dist(q, (p[2], p[1]))
            if best is None or e < best[0]:
                best = (e, q)
        return p[0], best[1][1], best[1][0]


class Bundle(cf.Actor):
    """Paralysed termites held in the jaws as the game draws them (SavannaClientEvents, MatabeleLoads.TERMITES): crosswise, two to a row, row under row.
    So ten of them hang 1.5 pixels into the floor. short: more than four in rows of four, the first row a little over the jaws (a proposal, not in the game)."""

    def __init__(self, owner, count=10, short=True):
        self.short = short and count > 4
        self.name = self.label = owner.label + '_load'
        self.owner, self.count = owner, count
        self.texture = cf.ASSETS / 'textures/entity/carried_termite.png'
        self.bones, self.hidden, self.at = [{'name': 'load'}], set(), (0, 0)
        self.clip = ht.json.loads((cf.ASSETS / 'animations/entity/matabele_major.animation.json').read_text(encoding='utf-8'))['animations']['carry' if count > 2 else 'carry_small']
        self.pivot = next(b['pivot'] for b in owner.bones if b['name'] == 'carry')
        owner.load = self

    def data(self):
        k = .15 * 16 / 8 / self.owner.k             # a termite 0.15 blocks long, in the carrier's units a model pixel
        cubes = []
        for i in range(self.count):
            row, col = divmod(i, 4 if self.short else 2)
            m = -1 if (col + row * self.short) % 2 else 1
            rows = -(-self.count // 4)
            drop, ahead = (rows - 1 - row - 1.05, -(col + (row == rows - 1) * (4 * rows - self.count) / 2) - .1) if self.short else (-(.1 + row), col - .5 if self.count > 1 else 0)
            askew, slid = ((i * 7 % 5 - 2) * 7, (i * 3 % 5 - 2) * .35) if self.short else (0, 0)     # a heap, not a chessboard
            ca, sa = math.cos(math.radians(askew)), math.sin(math.radians(askew))
            for uv, x0, w in (((0, 0), -2, 6), ((0, 4), -4, 2)):
                flat = [(m * (x0 + (j >> 2 & 1) * w) + slid, m * ((j & 1) * 2 - 1)) for j in range(8)]
                cs = [[self.pivot[0] + (flat[j][0] * ca - flat[j][1] * sa) * k, self.pivot[1] + drop * 2 * k + ((j >> 1 & 1) * 2 - 1) * k,
                       self.pivot[2] + (ahead * 2 + flat[j][0] * sa + flat[j][1] * ca) * k] for j in range(8)]
                cubes.append({'c': cs, 'uv': {f: list(v) for f, v in cf.lab.box_uv_faces(uv, (w, 2, 2)).items()}})
        return {'label': self.label, 'bones': [{'name': 'load', 'cubes': cubes}], 'tw': 16, 'th': 16, 'png': 'data:image/png;base64,' + ht.base64.b64encode(self.texture.read_bytes()).decode()}

    def matrices(self, pose, hidden=None):
        if hidden:
            return [None]
        i = next(i for i, b in enumerate(self.owner.bones) if b['name'] == 'carry')
        return [self.owner.matrices(self.owner.last)[i]]


class Hurt(ht.Narrow):
    """A wounded nestmate in the jaws (a proposal; the game seats her inside her rescuer). Folded like a pupa, as the real one does when a nestmate
    touches her with the feelers (Frank et al. 2017): legs in, gaster curled. Held by the waist, on her back (a pick: so she clears the floor and is
    read at a glance), her head the way they go."""
    GRIP = (0.0, 5.2, 0.6)
    HUG = {'1': (1.7, 1.6, -7.2), '2': (2.3, 1.2, -4.0), '3': (2.2, 1.0, -1.2)}      # where her feet lie: round her own gaster
    CURL = {'petiole': -62, 'gaster_front': -44, 'gaster_back': -30}

    def __init__(self, owner, share=1.0, stump='r2'):
        self.owner, self.mine, self.now = owner, {}, ((0, 0, 0), (1, 0, 0), (0, 1, 0), (0, 0, 1))
        super().__init__('matabele_major', owner.label + '_load', share, new=True)
        f = ht.json.loads((cf.ASSETS / 'animations/entity/matabele_major.animation.json').read_text(encoding='utf-8'))['animations']
        self.fold = f['carried']
        self.clip = {'animation_length': f['carry']['animation_length'], 'bones': {b: v for b, v in f['carry']['bones'].items() if b.startswith(('head', 'mandible'))}}
        self.hidden = {f'leg_{stump}_lower'}        # the leg she lost
        self.pivot = next(b['pivot'] for b in owner.bones if b['name'] == 'carry')
        self.tuck, self.laid, self.answer = None, 99, 99          # laid: when she is let go and lies by herself; answer: her head and one feeler lift
        self.adjust, self.stir = (), ()             # when the grip is changed; when a feeler of hers moves (from, to)
        owner.load = self

    place = Planted.place

    def held(self, t):
        """0 to 1: how far she is set down while the grip is changed."""
        return max((smooth((t - a) / .45) * smooth((b - t) / .45) for a, b in self.adjust), default=0.0)

    asks = ()                                       # (from, to): when her rescuer bends to her head and touches it

    def over(self, t):
        return tuple(max((smooth((t - a - w) / .5) * smooth((b - w - t) / .5) for a, b in self.asks), default=0.0) for w in (0, .3))

    def head(self, p, t):
        """The rescuer's head and feelers with her in the jaws; once she is let go, the head comes up and the feelers feel for her."""
        if t >= self.laid:
            e, q = smooth((t - self.laid) / .7), p['head']
            low, tap = self.over(t)
            down = -6 + 5
            p['head'] = ((q[0][0] + down + (4 - down) * e + 9 * low, q[0][1], q[0][2]), q[1], q[2])
            for side, m in (('l', 1), ('r', -1)):
                a = p.get(f'mandible_{side}', ZERO)
                p[f'mandible_{side}'] = ((a[0][0], a[0][1] + m * 14 * (1 - e), a[0][2]), a[1], a[2])
                beat = 7 * tap * math.sin(t * 2 * math.pi * 2.2 + (m > 0) * math.pi)       # soft, one feeler after the other
                p[f'antenna_{side}_1'] = ((16 + 5 * low + beat + 3 * math.sin(t * 2.6 + m), m * (13 - 9 * low), 0), (0, 0, 0), (1, 1, 1))
            return
        d = self.held(t)
        o = p['head']
        p['head'] = ((o[0][0] - 6 + 5 * d, o[0][1] + 5 * d * math.sin(t * 5), o[0][2]), o[1], o[2])
        for side, m in (('l', 1), ('r', -1)):
            o = p.get(f'mandible_{side}', ZERO)
            p[f'mandible_{side}'] = ((o[0][0], o[0][1] + m * 14 * d, o[0][2]), o[1], o[2])
            soft = 1 + 1.6 * d                      # she strokes her: slowly on the way, more while she stops
            p[f'antenna_{side}_1'] = ((16 + 5 * soft * math.sin(t * 4.2 + (m > 0) * 2.1), m * (20 - 7 * d + 4 * math.sin(t * 2.3 + m)), 0), (0, 0, 0), (1, 1, 1))

    rest = None

    def follow(self, t):
        if t >= self.laid:
            if self.rest is None:                   # (how she lay when she was let go)
                mine = self.owner.last, self.owner.now
                self.owner.pose(self.laid - 1e-3)
                self.rest = self.now
                self.owner.last, self.owner.now = mine
            self.now = self.rest
            return self.fold_up(t)
        a = self.owner
        j = tuple(v / U for v in a.world('carry', self.pivot, a.last))
        q = tuple(v / U for v in a.world('head', (0, 5.9, -6.1), a.last))
        n = math.radians(a.nod)                     # the way the rescuer's neck lifts or lowers her, over an edge or up a wall
        up = tuple(u * math.cos(n) + b * math.sin(n) for u, b in zip(a.now[2], a.now[3]))
        h = [x - y for x, y in zip(j, q)]
        k = sum(x * y for x, y in zip(h, up))
        f = [x - k * y for x, y in zip(h, up)]
        n = math.sqrt(sum(x * x for x in f))
        f = [x / n for x in f]
        # she hangs a little, nose down, and sways with the steps
        c = math.radians(-5 + 1.5 * math.sin(t * 6.1))
        fwd = [x * math.cos(c) + y * math.sin(c) for x, y in zip(f, up)]
        top = [y * math.cos(c) - x * math.sin(c) for x, y in zip(f, up)]
        back = [-x for x in fwd]
        top = [-v for v in top]                     # on her back
        right = [top[1] * back[2] - top[2] * back[1], top[2] * back[0] - top[0] * back[2], top[0] * back[1] - top[1] * back[0]]
        g = [v * self.k for v in self.GRIP]
        self.now = (tuple(j[i] - g[0] * right[i] - g[1] * top[i] - g[2] * back[i] for i in range(3)), right, top, back)
        self.fold_up(t)

    def fold_up(self, t):
        """How she lies in herself: folded, a slow breath, and now and then a feeler that moves."""
        p = cf.as_lab(cf.clip_pose(self.fold, t % self.fold['animation_length']))
        breath = 2 * math.sin(t * 2.1)
        for b, v in self.CURL.items():
            p[b] = ((v + breath, 0, 0), (0, 0, 0), (1, 1, 1))
        p['body'] = ZERO
        if not self.tuck:
            q = dict(p)
            for leg in self.LEGS:
                x, y, z = self.HUG[leg[1]]
                self._leg(q, leg, (x if leg[0] == 'l' else -x, y, z))
            self.tuck = {b: v for b, v in q.items() if b.startswith('leg_')}
        p.update(self.tuck)
        for i, side in enumerate('lr'):
            w = max((smooth((t - x) / .7) * smooth((y - t) / 1.1) for x, y in self.stir[i::2]), default=0.0)
            o = p[f'antenna_{side}_1']
            p[f'antenna_{side}_1'] = ((o[0][0] - w * (30 + 4 * math.sin(t * 9)), o[0][1] * (1 - .6 * w), o[0][2]), o[1], o[2])
            o = p[f'antenna_{side}_2']
            p[f'antenna_{side}_2'] = ((o[0][0] - 18 * w, *o[0][1:]), o[1], o[2])
        w = smooth((t - self.answer) / .8) * (1 - .6 * smooth((t - self.answer - 1.3) / 1.2))      # "still here": weak, slow, and it sinks again
        if w:
            o = p.get('head', ZERO)
            p['head'] = ((o[0][0] - 8 * w, o[0][1], o[0][2]), o[1], o[2])
            o = p['antenna_l_1']
            p['antenna_l_1'] = ((o[0][0] - w * (34 + 5 * math.sin(t * 7)), o[0][1] * (1 - .7 * w), o[0][2]), o[1], o[2])
        self.mine = p

    def matrices(self, pose, hidden=None):
        return super().matrices(self.mine, self.hidden | set(hidden or ()))


class Boxes:
    """Free air as boxes (x0, x1, y0, y1, z0, z1) in pixels, dug out of cubes of soil: what goes up and down."""

    def __init__(self, free, box):
        self.free, self.box = free, box

    def open(self, p):
        return 0.0

    def out3(self, p):
        return min(math.sqrt(sum(max(b[2 * i] - p[i], 0, p[i] - b[2 * i + 1]) ** 2 for i in range(3))) for b in self.free)

    def soil(self):
        b = [v // 4 for v in self.box]
        c = {(x, y, z) for x in range(b[0], b[1]) for y in range(b[2], b[3]) for z in range(b[4], b[5])}
        return ht.Soil({q for q in c if self.out3([v * 4 + 2 for v in q]) > 0}, grass=b[3] - 1)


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


def stairs(share=1.2, run=8, load=True, hurt=False):
    """Up a slope of 4 pixel steps with ten termites in her jaws; an empty-handed one follows."""
    n = 5
    real, free = [(80, 4), (24, 4)], [(0, 8, 4, 12, 24, 72)]
    for i in range(n):
        z, y = 24 - i * run, 8 + 4 * i
        real += [(z, y), (z - run, y)]
        free.append((0, 8, y, y + 8, z - run, z + 4))      # (a cube more of headroom over each step's edge)
    y, z = real[-1][1], real[-1][0]
    real[-1] = (-90, y)
    free.append((0, 8, y, y + 8, -56, z + 4))
    g = Boxes(free, (-12, 8, 0, 48, -56, 72))
    up = 4 / run
    way = Way([(80, 4), (24 + (7 if run > 4 else 5), 4), (24 + (n - 1) * -run - 1, y + .3), (24 + (n - 1) * -run - 8, y), (-90, y)], [6, 6, 4])
    a = Climber('a', share, way, Timing((0, 14, 5.5), (12, 80, 5.5)), g, real, 4, 1)
    b = Climber('b', 1.0, way, Timing((0, -4, 5.5), (12, 62, 5.5)), g, real, 4, 1)
    if hurt:
        Hurt(a)
        a.LOOK = 26
    elif load:
        Bundle(a, 10)
    assert up

    def cams(t):
        z = 58 - 5.1 * t
        h = 8 + 16 * smooth((30 - z) / 34)
        return [see((95, h + 7, z), (4, h - 1, z), 19), see((32, h + 18, z - 24), (4, h - 2, z), 27)]
    return g, [a, b], cams, 12.0


def shaft(load=False, hurt=False, share=1.2, down=False, room=True):
    """Up a shaft and over its edge; a smaller one comes down past her. With a wounded one: a cube more of room at both ends (room), up or down."""
    real = [(60, 4), (0, 4), (0, 36), (-60, 36)]
    free = [(0, 8, 4, 12, 0, 48), (0, 8, 4, 44, 0, 8), (0, 8, 36, 44, -40, 8)]
    if hurt and room:
        free += [(0, 8, 4, 16, 0, 12), (0, 8, 36, 48, -8, 8), (0, 8, 32, 44, 0, 12)]
        # (the foot: the inside corner; the head: the ceiling, for going up, and the far wall, for going down)
    g = Boxes(free, (-12, 8, 0, 52, -40, 48))
    g.part = lambda lo, hi, y: 'middle' if lo > 11.9 and hi < 36.1 else 'foot' if y < 20 else 'head'  # noqa: E731    (middle: all of both in the straight part)
    line = [(60, 4), (0, 4), (0, 32), (1.6, 37.4), (-5, 36), (-60, 36)]
    turns = [(10 if share > 1 else 8) if hurt else 12 if load else 9, 3, 2.5, 3]
    up, back = Way(line, turns), Way(line[::-1], turns[::-1])
    a = Climber('a', share, back if down else up, Timing((0, 26, 5.5), (12, 92, 5.5)), g, real[::-1] if down else real, 4 if load else 2.08, -1 if down else 1)
    if load:
        Hurt(a) if hurt else Bundle(a, 10)
        a.LOOK = 26 if hurt else 13

        def along(t):
            q = [a.way(a.time(t + d)[0]) for d in (-1, -.5, 0, .5, 1, 1.5, 2)]       # (smoothed, a little ahead of her)
            z, y = (sum(v[i] for v in q) / len(q) for i in (0, 1))
            return [see((95, y + 6, z), (4, y + 1, z), 19), see((42, y + 15, z + (14 if z > -2 else 18)), (4, y, z), 27)]
        if down and hurt:                           # (carefully over the edge)
            a.time = Timing((0, 30, 5), (4.4, 52, 4), (8.4, 64, 3), (10, 70, 4.5), (15.4, 94, 4.5))
        return g, [a], along, 14.6 if down and hurt else 12.0
    b = Climber('b', 1.0, back, Timing((0, 26, 5.5), (12, 92, 5.5)), g, real, 6.0, -1)

    def cams(t):
        k = smooth((t - 4.6) / 4.2)
        y, z = 7 + 21 * k, 9 - 5 * k
        return [see((95, y + 4, z), (4, y, z), 19), see((44, y + 17, 20), (4, y - 1, z - 2), 27)]
    return g, [a, b], cams, 12.0


def rescue():
    """A wounded nestmate carried home (Astra's idea): at the bend the rescuer slows, sets her down a moment, takes a better hold and leads her round."""
    g = Ground(*GROUND[:2], (-24, 40, -40, 16))     # (the soil outside the tunnel left off, to look in)
    g.whole = GROUND[2]
    a = Planted('a', 1.2, Way([(70, 12.4), (3.6, 12.4), (3.6, -15), (9, -23.5), (60, -24)], 6.5), None, g)
    a.LOOK = 24
    h = Hurt(a)
    at = lambda p: min((i / 20 for i in range(round(a.way.end * 20))), key=lambda s: math.dist(a.way(s), p))  # noqa: E731
    stop, home = at((17.5, 12.4)), at((13, -23.6))
    a.time = Timing((0, stop - 14, 4.6), (3.4, stop, 0), (5.4, stop, 0), (6.4, stop + 1.6, 2.4), (10.4, stop + 12, 2.8), (11.6, stop + 16.4, 4.6), (16.2, home, 0), (19, home, 0))
    h.adjust = ((3.7, 5.2), (16.6, 99))             # a better hold; and at last set down in the chamber
    h.stir = ((1.0, 2.6), (4.2, 6.0), (8.2, 9.8), (16.8, 18.8), (17.2, 18.9))

    def cams(t):
        k, j = smooth((t - 6.0) / 4), smooth((t - 10.4) / 5)
        x, z = 12 - 7 * k + 13 * j, 11.5 - 5 * k - 28.5 * j
        return [above(x, z, 28 + 6 * j), see((x - 7 + 9 * k, 17 + 13 * j + 4 * k, z + 27 + 6 * j), (x, 5, z), 26)]
    return g, [a], cams, 18.5


def still():
    """"Still With Me?" (Astra's idea): laid down in the chamber, she is asked with the feelers, answers weakly, and only then her rescuer goes."""
    g = Ground([], [CHAMBER], (-24, 28, -40, -12))     # (the near wall left off, to look in)
    g.whole = GROUND[2]
    a = Planted('a', 1.2, Way([(-60, -23), (60, -23)]), None, g)
    a.LOOK = 14
    h = Hurt(a)
    home, back = 59, 56.4                           # her waist at x -1 when she lays her down; a step back
    a.first, a.then = a.way, (4.8, Way([(-60, -23), (-2.4, -23), (2.4, -27.7), (60, -27.7)], 5))
    ask = 65.4
    a.time = Timing((0, home - 9, 4), (2.6, home, 0), (3.5, home, 0), (4.5, back, 0), (4.9, back, 0), (6, back + 2.8, 4.2), (8.0, ask, 0), (12.6, ask, 0), (13.6, ask + 2.6, 5), (15.4, ask + 11.6, 5))
    a.glance = ((7.3, 13.4, GLANCE),)
    h.adjust, h.laid = ((2.5, 99),), 3.5
    h.asks, h.answer = ((8.1, 9.9), (11.4, 12.7)), 10.2
    return g, [a], lambda t: [above(6, -26, 25), see((24, 15, -11), (6, 5, -25), 27)], 15.0


GLANCE = -52


def loaded(short=True):
    """A carrier meets an empty-handed one in the bend: she feels the load, backs up at once, waits at the chamber's wall, and goes on (Astra's idea)."""
    g = Ground(*GROUND)
    a = Planted('a', 1.0, Way([(-60, -13), (4, -13), (4, 12), (60, 12)], 5), None, g)
    b = Planted('b', 1.2, Way([(60, 12), (4, 12), (4, -14), (16, -26), (22, -60)], 5.5), None, g)
    Bundle(b, 10, short)
    at = lambda q, p: min((i / 20 for i in range(round(q.way.end * 20))), key=lambda s: math.dist(q.way(s), p))  # noqa: E731
    ma, mb, wait = at(a, (4, 4.4)), at(b, (12.6, 12)), at(a, (-13, -13))
    a.time = Timing((0, ma - 15.5, 6.5), (2.7, ma, 0), (3.9, ma, 0), (4.7, ma - 3, -6.5), (8.0, wait + 3, -6.5), (8.9, wait, 0), (12.6, wait, 0), (13.6, wait + 3.5, 6.5), (17, wait + 25.6, 6.5))
    b.time = Timing((0, mb - 15, 5.2), (3.0, mb, 0), (4.4, mb, 0), (5.4, mb + 2.8, 5.2), (17, mb + 63, 5.2))
    a.touch = ((2.6, 4.1),)

    def cams(t):
        k = smooth((t - 4.4) / 3.2)
        return [above(6 - 6 * k, 7 - 24 * k, 34 + 18 * k), see((8 - 8 * k, 36 - 6 * k, -7 - 36 * k), (8 - 8 * k, 4, 9.5 - 25 * k), 26 + 12 * k)]
    return g, [a, b], cams, 16.0


SCENES = {'still': still, 'rescue': rescue, 'rescueslope': lambda: stairs(hurt=True), 'rescueshaft': lambda: shaft(True, True), 'rescuedown': lambda: shaft(True, True, down=True), 'rescueshaft15': lambda: shaft(True, True, 1.0), 'rescuedown15': lambda: shaft(True, True, 1.0, True),
          'rescueshaftold': lambda: shaft(True, True, room=False), 'rescuedownold': lambda: shaft(True, True, down=True, room=False),
          'rescuesteep': lambda: stairs(run=4, hurt=True), 'old': lambda: loaded(False), 'in': going_in, 'turn': turning, 'turn15': turning_usual, 'meet': meeting, 'pass': passing, 'slope': stairs,
          'steep': lambda: stairs(run=4), 'shaft': shaft, 'shaftload': lambda: shaft(True), 'loaded': loaded}


# --- looking and measuring ---------------------------------------------------------------------------------------------------
def solid(a, p, legs=False, n=3):
    """Points all over her boxes (pixels), her feelers left out; legs: only them, else all but them."""
    out = []
    for m, b in zip(a.matrices(p), a.boxes):
        if m is None or 'anten' in b['name'] or b['name'].startswith('leg_') != legs:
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


def body_part(a, p, name):
    keep = a.boxes
    a.boxes = [b if b['name'] == name else {'name': b['name'], 'cubes': []} for b in keep]
    out = solid(a, p, n=3)
    a.boxes = keep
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


def check(name, a0=0.0, b=99.0, step=.06):
    """(step: at an edge she swings over in a third of a second; .2 stepped right over a cut of 1.7 pixels)"""
    ground, ants, _, end = SCENES[name]()
    end = min(end, b)
    for a in ants:
        a.boxes = a.data()['bones']
        if a.load:
            a.load.boxes = a.load.data()['bones']
    worst = {}

    def note(what, v, t):
        if v > worst.get(what, (-1, 0))[0]:
            worst[what] = (v, t)
    near = (9e9, 0)
    for i in range(round((end - a0) / step) + 1):
        t = a0 + i * step
        pts = []
        for a in ants:
            p = a.pose(t)
            whole = getattr(ground, 'whole', ground.box)       # (the ground as it would be, where a scene leaves some off to look in)
            x0, x1, z0, z1 = [*whole[:2], *whole[-2:]]
            inside = (isinstance(a, Climber) or x0 + 6 < a.at[0] / U < x1 - 6) and z0 + 6 < a.at[1] / U < z1 - 6
            if not inside:
                continue
            _, neck, tail = a.frame(a.time(t)[0])
            body, legs = solid(a, p, n=2), solid(a, p, True, 2)
            where = ''
            deep = getattr(ground, 'out3', None) or (lambda q: max(ground.out((q[0], q[2])), FLOOR - q[1], q[1] - FLOOR - 8 if not ground.open((q[0], q[2])) else 0))
            note(f'{a.label} body in the soil', max(map(deep, body)), t)
            note(f'{a.label} legs in the soil', max(map(deep, legs)), t)
            if a.load:
                bundle = solid(a.load, {}, n=2) + (solid(a.load, {}, True, 2) if isinstance(a.load, Hurt) else [])
                if isinstance(a.load, Hurt):
                    up = a.now[2]
                    hs = [sum((q[j] - a.now[0][j]) * up[j] for j in range(3)) for q in bundle]
                    note(f'{a.label} load stands high', max(hs), t)
                    a.low = min(getattr(a, 'low', (9, 0)), (min(hs), t))
                    rest = [q for n in ('thorax', 'petiole') + (('head',) if t >= a.load.laid + 1 else ()) for q in body_part(a, p, n)] + legs
                    a.gap = min(getattr(a, 'gap', (9, 0)), (nearest(bundle, rest), t))
                if hasattr(ground, 'part'):
                    ys = [q[1] for q in body + bundle]
                    where = f' ({ground.part(min(ys), max(ys), a.now[0][1])})'
                note(f'{a.label} load in the soil{where}', max(map(deep, bundle)), t)
                body = body + bundle
            note(f'{a.label} foot off its spot{where}', a.miss, t)
            note(f'{a.label} neck bent', max(map(abs, neck)), t)
            note(f'{a.label} waist bent', max(map(abs, tail)), t)
            o, _, up, _ = a.now
            note(f'{a.label} height', max(sum((q[j] - o[j]) * up[j] for j in range(3)) for q in body + legs), t)
            pts.append(body + legs if len(ants) > 1 else [])
        if len(pts) == 2:
            near = min(near, (nearest(*pts), t))
    if not worst:
        print(f'{name}: NOTHING MEASURED, nobody was on the ground')
    for k, (v, t) in sorted(worst.items()):
        print(f'{name}: {k} {v:.2f} at {t:.1f} s')
    for a in ants:
        if hasattr(a, 'gap'):
            print(f'{name}: the wounded one is never lower than {a.low[0]:.2f} over the floor under the rescuer; nearest the rescuer\'s chest or legs {a.gap[0]:.2f} at {a.gap[1]:.1f} s')
    if near[0] < 9e8:
        print(f'{name}: the two ants nearest {near[0]:.2f} at {near[1]:.1f} s (1.50 means that or more)')


def main():
    out, what, name = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
    if what == 'check':
        return check(name, *map(float, sys.argv[4:]))
    ground, ants, cams, end = SCENES[name]()

    def gone(a):
        x0, x1, z0, z1 = [*ground.box[:2], *ground.box[-2:]]
        x, z = a.at[0] / U, a.at[1] / U
        return not (x0 + 1 < x < x1 - 1 and z0 + 1 < z < z1 - 1)
    w, h = 760, 600
    with cf.Stage([ground.soil(), *ants, *(a.load for a in ants if a.load)], cams=cams(0), size=(w, h), ground=U) as s:
        def picture(t):
            s.cams = [s._cam(c, (0, 0, 0), 1) for c in cams(t)]
            p = {a.label: a.pose(t) for a in ants}
            im = Image.new('RGB', (w * 2, h))
            for i, q in enumerate(s.pictures(p, hidden={q.label: [b['name'] for b in q.bones] for a in ants if gone(a) for q in (a, a.load) if q})):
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
