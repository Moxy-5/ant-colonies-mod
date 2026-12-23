"""The rhinoceros beetle for the fight the driver ants lose (rhino_*.py): the game's own model, the horned male, with a pose kit and a walk.

    import _rhino as rk
    b = rk.Rhino()                                  # an actor like da.Body, .name 'rhino'; b.at / b.yaw / b.lift are yours
    p = b.pose(up=.3, roll=4)                       # standing; its feet stay where the model has them, whatever the body does
    p = b.pose(spots={'l1': (x, y, z)})             # a foot's tip at a place of the stage
    p = b.pose(tuck=1)                              # the shiny box: down on its fringe, legs folded flat under it, feelers under the head
    p = b.pose(tuck={'l1': .3, 'body': 1})          # leg by leg: 1 away, 0 out. words: the six legs, feel_l, feel_r, head, body (how far it is sat down)
    w = rk.Trundle(b, way, seconds)                 # its walk; w.spots(t): where its six feet are, a foot that is down stays on its spot
    y, n = b.top(x, z)                              # how high its hard back is over a place of its own body, and the way out there (model as it stands, closed)

Everything is in stage units: the bones are scaled when they are read (RhinocerosBeetleEntity.MODEL_SCALE .160: .010 blocks a model unit), so it is .40 blocks
long with its horn, as long as a soldier ant. Left is its own left (+x), it looks to -z.
Its folded flying wings are left out: they lie shut inside the closed shell, and the film's data has no scale to fold them with.
"""
import functools
import json
import math

import coat_film as cf
import driver_ants as da
from driver_ants_walk import smooth

S = .160 / 16 * da.PER_BLOCK                        # stage units a unit of the game's model
LEGS = ('l1', 'l2', 'l3', 'r1', 'r2', 'r3')
OFF = {'l1': 0, 'r2': 0, 'l3': 0, 'r1': .5, 'l2': .5, 'r3': .5}
ONE, ZERO = (1, 1, 1), (0, 0, 0)
DOWN, STRIDE = .62, 12.8 * S                        # the part of a stride a foot is down; the ground a stride covers (its game walk: .16 blocks a second, .8 s)
SIT = -5.25 * S                                     # how far it lets itself down: the legs lie flat between belly and ground
SHELL = ('body', 'elytron_l', 'elytron_r', 'pronotum')
# folded legs: which way thigh, shin and toes point (to its side, up, forward), lying under the belly
FOLD = {'1': ((.15, -.40, .90), (-.46, .0, -.89), (-.28, 0, -.96)), '2': ((.04, -.42, .90), (-.155, 0, -.99), (-.1, 0, -.99)), '3': ((-.03, -.40, -.92), (-.44, 0, .90), (-.2, 0, .98))}
CHIN = (-2.0, -1.0, -1.85)                          # a folded feeler, from its root: in under the chin (to its side, up, forward)


# --- the stage all scenes of this fight share: it sits at (0, 0), looks up the stream and half to the camera, which stands on the sunny side, at +x
YAW, TURNED = 220, 158                              # how it sits at first, and after they have turned it round (rhino_pull)


def LOC(n, f, up=None, yaw=YAW):
    """A place in its own terms on the stage: n towards the camera (its own right side), f ahead of it."""
    a = math.radians(yaw)
    x, z = -n * math.cos(a) - f * math.sin(a), n * math.sin(a) - f * math.cos(a)
    return (x, z) if up is None else (x, up, z)


LID_UP, LID_LOW = (-.08, .66, 0), (-.15, -.38, 0)    # how far an open lid is drawn in (towards the head, up)


def _lids(head):
    """Two lids for each eye, for the films only (a real beetle has none; the user's wish: it shuts its eyes while it plays dead).
    Open they lie inside the brow and the rim under the eye; shut they meet before the eye with a thin dark line between them."""
    skin, out = head['cubes'][4]['uv'], []
    for s, w in (('l', 1), ('r', -1)):
        for n, x, y0, y1 in (('up', 2.80, 5.61, 6.26), ('low', 2.78, 5.24, 5.54)):
            out.append({'name': f'lid_{n}_{s}', 'parent': 'head', 'pivot': [w * 2.5, (y0 + y1) / 2, -6.64],
                        'cubes': [{'origin': [2.2 if w > 0 else -x, y0, -7.14], 'size': [x - 2.2, y1 - y0, 1.0], 'uv': skin}]})
    return out


@functools.lru_cache(None)
def _geo():
    g = json.loads((cf.ASSETS / 'geo/entity/rhinoceros_beetle.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
    bones = [b for b in g['bones'] if not b['name'].startswith('wing_')]
    for b in bones:
        b['pivot'] = [v * S for v in b['pivot']]
        for c in b.get('cubes', []):
            for k in ('origin', 'size', 'pivot'):
                if k in c:
                    c[k] = [v * S for v in c[k]]
    bones += _lids(next(b for b in bones if b['name'] == 'head'))
    return json.dumps(bones), (g['description']['texture_width'], g['description']['texture_height'])


def about(axis, a):
    """The turn by a (radians) round a unit axis."""
    x, y, z = axis
    c, s, k = math.cos(a), math.sin(a), 1 - math.cos(a)
    return [[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s], [z * x * k - y * s, z * y * k + x * s, c + z * z * k]]


def between(a, b, k):
    """From one turn to another, the short way."""
    if k <= 0 or k >= 1:
        return a if k <= 0 else b
    d = da.mul(b, da.tr(a))
    ax = [d[2][1] - d[1][2], d[0][2] - d[2][0], d[1][0] - d[0][1]]
    n = da.mk.vlen(ax)
    ang = math.atan2(n / 2, (d[0][0] + d[1][1] + d[2][2] - 1) / 2)
    return da.mul(about([v / n for v in ax], ang * k), a) if n > 1e-6 else b


def turned(yaw):
    return da.rot((0, yaw, 0))


class Rhino(da.Body):
    def __init__(self, label='rhino', coat=''):
        self.name, self.label, self.size = 'rhino', label, 1.0
        self.at, self.yaw, self.lift, self.hidden = (0.0, 0.0), 0.0, 0.0, set()
        self.bones, (self.tw, self.th) = json.loads(_geo()[0]), _geo()[1]
        self.png = (cf.ASSETS / f'textures/entity/rhinoceros_beetle{coat}.png').read_bytes()
        self.model = cf.lab.Model('driver_ant_rhino', bones=self.bones)
        self.pivot = {b['name']: list(b['pivot']) for b in self.bones}
        self.rest = {b['name']: tuple(b.get('rotation') or ZERO) for b in self.bones}
        self.hip, self.knee, self.ankle, self.toe, self.end = {}, {}, {}, {}, {}
        for k in LEGS:
            n = f'leg_{k}_'
            self.hip[k], self.knee[k], self.ankle[k] = (list(self.model.world(n + x, tuple(self.pivot[n + x]), {})) for x in ('femur', 'tibia', 'tarsus'))
            c = next(b for b in self.bones if b['name'] == n + 'tarsus')['cubes'][1]
            pts = [[c['origin'][i] + c['size'][i] * v for i, v in enumerate(q)] for q in ((0, 0, .5), (1, 0, .5), (0, 1, .5), (1, 1, .5))]
            self.toe[k] = list(min((self.model.world(n + 'tarsus', q, {}) for q in pts), key=lambda q: q[1]))
        self.club = {i: [w * 7.4 * S, 6.35 * S, -13.8 * S] for i, w in (('l', 1), ('r', -1))}
        self.missed = {}

    # --- places --------------------------------------------------------------------------------------------------------
    def own(self, p):
        """A place on the stage in its standing frame."""
        return da.app(da.tr(turned(self.yaw)), [p[0] - self.at[0], p[1] - self.lift, p[2] - self.at[1]])

    @functools.cached_property
    def boxes(self):
        """The hard back as boxes in its own frame: (corner, three ways, three lengths); not the fringe."""
        out = []
        for b in self.data()['bones']:
            if b['name'] in SHELL:
                for q in b['cubes']:
                    c = [q['c'][i] for i in (0, 4, 2, 1)]
                    e = [da.sub(v, c[0]) for v in c[1:]]
                    ln = [da.mk.vlen(v) for v in e]
                    if min(ln) > .4:
                        out.append((c[0], [[x / n for x in v] for v, n in zip(e, ln)], ln))
        return out

    def hit(self, o, d):
        """Where a line from o along d (own frame) first meets the back: (how far, the way out of that face), or None."""
        best = None
        for c, e, ln in self.boxes:
            a, b, face = -1e9, 1e9, None
            for v, n in zip(e, ln):
                s, w = sum(p * (q - r) for p, q, r in zip(v, o, c)), sum(p * q for p, q in zip(v, d))
                if abs(w) < 1e-9:
                    if s < 0 or s > n:
                        break
                    continue
                t0, t1 = (0 - s) / w, (n - s) / w
                if t0 > t1:
                    t0, t1 = t1, t0
                if t0 > a:
                    a, face = t0, [-math.copysign(1, w) * x for x in v]
                b = min(b, t1)
            else:
                if a <= b and a > 0 and (best is None or a < best[0]):
                    best = a, face
        return best

    def top(self, x, z):
        h = self.hit((x, 40, z), (0, -1, 0))
        return (40 - h[0], h[1]) if h else (0.0, [0, 1, 0])

    def on(self, p, pose, bone='body'):
        """A place of its own standing frame, carried along by a bone, on the stage."""
        return self.world(bone, p, pose)

    # --- the pose ------------------------------------------------------------------------------------------------------
    def pose(self, up=0.0, slide=(0.0, 0.0), pitch=0.0, yaw=0.0, roll=0.0, neck=ZERO, head=ZERO, feelers=((0, 0), (0, 0)), shell=0.0, spots=None, tuck=0.0):
        """up, slide (left, forward): the body. pitch nose up, yaw to its left, roll. neck: the shield behind the head, head: (up, to its left, roll).
        feelers: (left, right), each (up, outwards). shell: degrees both wing cases are lifted (a rattle, no more: there are no wings under them)."""
        t = lambda r: (-r[0], -r[1], r[2])  # noqa: E731
        tk = tuck if isinstance(tuck, dict) else dict.fromkeys((*LEGS, 'feel_l', 'feel_r', 'head', 'body'), tuck)
        q = lambda n: tk.get(n, 0.0)  # noqa: E731
        h = q('head')
        p = {'body': (t((pitch, yaw, roll)), (slide[0], up + SIT * q('body'), -slide[1]), ONE), 'pronotum': (t((neck[0] - 3 * h, *neck[1:])), ZERO, ONE), 'head': (t((head[0] - 5 * h, *head[1:])), ZERO, ONE)}
        for s, w in (('l', 1), ('r', -1)):
            a = 1 - tk.get('eyes', h)               # the eyes shut with the head drawn in, unless told otherwise
            for n, (x, y, z) in (('up', LID_UP), ('low', LID_LOW)):
                p[f'lid_{n}_{s}'] = (ZERO, (w * x * a, y * a, z), ONE)
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            (u, o), a = feelers[i], q('feel_' + s)
            out = da.rot((-u, -w * o, 0))           # out: the club before and beside the cheek; away: in under the chin
            f0, f1 = da.sub(self.club[s], self.pivot[f'antenna_{s}1']), [w * CHIN[0], CHIN[1], -CHIN[2]]
            n = da.cross(f0, f1)
            p[f'antenna_{s}1'] = (da.euler(between(out, about(da.mk.unit(n), math.atan2(da.mk.vlen(n), sum(x * y for x, y in zip(f0, f1)))), a)), ZERO, ONE)
            p[f'antenna_{s}2'] = ((-.6 * u * (1 - a), -w * .4 * o * (1 - a), 0), ZERO, ONE)
            p[f'elytron_{s}'] = ((-shell, -w * .5 * shell, -w * .5 * shell), ZERO, ONE)
        self.missed = {}
        o = self.model.world('body', ZERO, p)
        rp = da.tr([da.sub(self.model.world('body', e, p), o) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])
        for k in LEGS:
            n, w = f'leg_{k}_', 1 if k[0] == 'l' else -1
            goal = self.own(spots[k]) if spots and k in spots else list(self.toe[k])
            hip = list(self.model.world('body', tuple(self.hip[k]), p))
            a0, b0, c0 = da.sub(self.knee[k], self.hip[k]), da.sub(self.ankle[k], self.knee[k]), da.sub(self.toe[k], self.ankle[k])
            swing = math.degrees(math.atan2(goal[0] - hip[0], goal[2] - hip[2]) - math.atan2(self.toe[k][0] - self.hip[k][0], self.toe[k][2] - self.hip[k][2]))
            r3 = da.rot((0, swing, 0))
            c1 = da.app(r3, c0)
            flat = da.mk.unit([goal[0] - hip[0], 0, goal[2] - hip[2]])
            knee, foot, miss = da.mk.two_bone(hip, da.mk.vlen(a0), da.mk.vlen(b0), da.sub(goal, c1), [flat[0] * .25, 1.0, flat[2] * .25], reach=.995)
            if abs(miss) > .03 and q(k) < .02:
                self.missed[k] = round(miss, 2)
            n0 = da.cross(a0, b0)
            rests = [da.rot(self.rest[n + 'femur'])]
            rests.append(da.mul(rests[0], da.rot(self.rest[n + 'tibia'])))
            rests.append(da.mul(rests[1], da.rot(self.rest[n + 'tarsus'])))

            def turns(d1, d2, r3):
                n1 = da.cross(d1, d2)
                return [da.mul(da.mul(da.frame(d1, n1), da.tr(da.frame(a0, n0))), rests[0]), da.mul(da.mul(da.frame(d2, n1), da.tr(da.frame(b0, n0))), rests[1]), da.mul(r3, rests[2])]
            W = turns(da.sub(knee, hip), da.sub(foot, knee), r3)
            local = [da.mul(da.tr(rp), W[0]), da.mul(da.tr(W[0]), W[1]), da.mul(da.tr(W[1]), W[2])]
            a = q(k)
            if a > 0:
                f = [da.mk.unit([w * v[0], v[1], -v[2]]) for v in FOLD[k[1]]]
                n1 = da.cross(f[0], f[1])
                n1 = n1 if da.mk.vlen(n1) > .05 else [0, w, 0]
                T = [da.mul(da.mul(da.frame(f[0], n1), da.tr(da.frame(a0, n0))), rests[0]), da.mul(da.mul(da.frame(f[1], n1), da.tr(da.frame(b0, n0))), rests[1]),
                     da.mul(da.mul(da.frame(f[2], [0, 1, 0]), da.tr(da.frame(c0, [0, 1, 0]))), rests[2])]
                T = [T[0], da.mul(da.tr(T[0]), T[1]), da.mul(da.tr(T[1]), T[2])]
                local = [between(u, v, a) for u, v in zip(local, T)]
                for _ in range(12):                 # on its way in it does not go through the ground
                    w0 = da.mul(rp, local[0])
                    w1 = da.mul(w0, local[1])
                    w2 = da.mul(w1, local[2])
                    q1 = [i + j for i, j in zip(hip, da.app(da.mul(w0, da.tr(rests[0])), a0))]
                    q2 = [i + j for i, j in zip(q1, da.app(da.mul(w1, da.tr(rests[1])), b0))]
                    q3 = [i + j for i, j in zip(q2, da.app(da.mul(w2, da.tr(rests[2])), c0))]
                    deep, far = max((r - v[1] - self.lift, math.hypot(v[0] - hip[0], v[2] - hip[2])) for v, r in ((q1, 1.42 * S), (q2, 1.12 * S), (q3, .04)))
                    if deep < .01:
                        break
                    to = max((q1, q2, q3), key=lambda v: math.hypot(v[0] - hip[0], v[2] - hip[2]))
                    d = da.mk.unit([to[0] - hip[0], 0, to[2] - hip[2]])
                    local[0] = da.mul(da.tr(rp), da.mul(about([-d[2], 0, d[0]], min(.25, 1.05 * deep / max(far, 1.5))), w0))
            for part, m in zip(('femur', 'tibia', 'tarsus'), local):
                p[n + part] = (tuple(u - v for u, v in zip(da.euler(m), self.rest[n + part])), ZERO, ONE)
            self.end[k] = self.world(n + 'tarsus', self._toe(k), p)
        return p

    @functools.cache
    def _toe(self, k):
        c = next(b for b in self.bones if b['name'] == f'leg_{k}_tarsus')['cubes'][1]
        return min(([c['origin'][i] + c['size'][i] * v for i, v in enumerate(q)] for q in ((0, 0, .5), (1, 0, .5), (0, 1, .5), (1, 1, .5))),
                   key=lambda q: self.model.world(f'leg_{k}_tarsus', q, {})[1])


class Trundle:
    """The heavy walk. way: [(second, how fast in stage units a second, heading in degrees)], eased between; it is at `at` at the second `when`."""

    def __init__(self, b, way, seconds, at=(0.0, 0.0), when=0.0, n=120, t0=-1.5):
        import driver_ants_baby as bb
        v, h = bb.track(*[(q[0], q[1]) for q in way]), bb.track(*[(q[0], q[2]) for q in way])
        m = round((seconds + 1 - t0) * n) + 1
        self.b, self.n, self.t0, self.v, self.h = b, n, t0, v, h
        X, rate, x, z = [], [], 0.0, 0.0
        for i in range(m):
            t = t0 + i / n
            X.append((x, z))
            a, s = math.radians(h(t + .5 / n)), v(t + .5 / n)
            turn = abs(h(t + 1 / n) - h(t)) * n
            rate.append(max(abs(s) / STRIDE, turn / 40) if abs(s) + turn > .02 else 0.0)
            x, z = x - math.sin(a) * s / n, z - math.cos(a) * s / n
        i0 = min(m - 1, max(0, round((when - t0) * n)))
        o = X[i0]
        self.X = [(p[0] - o[0] + at[0], p[1] - o[1] + at[1]) for p in X]
        i = 0
        while i < m:                                # every stretch of walking ends on six feet: whole half strides
            if rate[i] == 0:
                i += 1
                continue
            j = i
            while j < m and rate[j] > 0:
                j += 1
            if j < m:
                have = sum(rate[i:j]) / n
                want = (max(1, round(have * 2)) / 2) if i else round(have * 2) / 2 or .5
                for q in range(i, j):
                    rate[q] *= want / have
            i = j
        self.done = [.06]
        for r in rate[:-1]:
            self.done.append(self.done[-1] + r / n)
        self.go = rate

    def _at(self, L, t):
        f = min(max((t - self.t0) * self.n, 0), len(L) - 1.001)
        i = int(f)
        a, b = L[i], L[i + 1]
        return tuple(p + (q - p) * (f - i) for p, q in zip(a, b)) if isinstance(a, tuple) else a + (b - a) * (f - i)

    def place(self, t):
        return (*self._at(self.X, t), self.h(t))

    def beat(self, t):
        return self._at(self.done, t)

    def when(self, s):
        import bisect
        i = min(max(bisect.bisect_left(self.done, s), 1), len(self.done) - 1)
        a, b = self.done[i - 1], self.done[i]
        return self.t0 + (i - 1 + (min(max((s - a) / (b - a), 0), 1) if b > a else 1)) / self.n

    def home(self, k, t):
        x, z, yaw = self.place(t)
        d = da.app(turned(yaw), self.b.toe[k])
        return x + d[0], z + d[2]

    def spots(self, t, high=2.4 * S):
        out, self.down = {}, {}
        for k in LEGS:
            ph = self.beat(t) + OFF[k]
            i = math.floor(ph)
            u, here = ph - i, self.home(k, self.when(i + DOWN / 2 - OFF[k]))
            self.down[k] = u <= DOWN
            if u <= DOWN:
                out[k] = (here[0], 0.0, here[1])
                continue
            v, there = (u - DOWN) / (1 - DOWN), self.home(k, self.when(i + 1 + DOWN / 2 - OFF[k]))
            q = smooth(v)
            out[k] = (here[0] + (there[0] - here[0]) * q, high * math.sin(math.pi * v) ** 1.2, here[1] + (there[1] - here[1]) * q)
        return out

    def body(self, t):
        """The heavy waddle that goes with the steps: words for pose()."""
        go = smooth(self._at(self.go, t) * STRIDE / 4.0)
        w = 2 * math.pi * (self.beat(t) - .1)
        return dict(up=go * .16 * math.cos(2 * w), roll=2.6 * go * math.sin(w), yaw=1.8 * go * math.sin(w - .5), pitch=.8 * go * math.sin(2 * w + .6), neck=(.9 * go * math.sin(2 * w - .4), -1.6 * go * math.sin(w - .9), 0),
                    head=(1.4 * go * math.sin(2 * w - .9), -1.4 * go * math.sin(w - 1.3), 0))


def stage_model(kind='rhino'):
    """The model as the film's stage takes it (the other fights' kits have the same way in)."""
    a = Rhino()
    d = a.data()
    for out, src in zip(d['bones'], a.bones):
        out['pivot'], out['parent'], out['rotation'] = src['pivot'], src.get('parent'), src.get('rotation')
    d['unit'] = a.size / da.SIZE.get(kind, 1.0) / da.PER_BLOCK
    return d
