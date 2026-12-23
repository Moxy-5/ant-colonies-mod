"""The kit for the fight with the king baboon spider: the spider's body, ants that can stand on anything, and the small sums both animators need.

EVERYTHING HERE IS IN WORLD BLOCKS: x to the right, y up, z towards the usual camera; a place is (x, y, z). Heading h in degrees: 0 looks to -z, + turns to its right
(90 looks to +x). ahead(h) = (sin h, 0, -cos h). The middle of the fight is (0, 0, 0). Only this file knows the stage's own mirrored units (da.PER_BLOCK to a block).

    s = Spider()
    p = s.pose(at=(0, 0), h=180, up=-.02, pitch=20, feet={'l1': (x, y, z)}, fangs=1)     # a foot that is told stands exactly there; the others stand as the model does
    s.set(p)                                     # what the questions below are asked of
    q, along, out = s.on_leg('l1', 'tarsus', .6, 90)      # a place on the skin of a leg: k 0 to 1 towards the foot, angle round it (0 its upper side, 90 its front, -90 its back)
    q, ahead, up = s.on_back(left, forward)      # a place on its back in its own model units (body or belly, whichever is higher there)
    s.tip('l1'), s.fang('l'), s.mouth()          # the foot's tip, a fang's tip, between the fangs
    s.inside((left, up, forward))                # a point that goes along with the body (its own model units), in the world

    a = Bug('small', 'pin')                      # an ant: 'small' .13 blocks long, 'medium' .21, 'soldier' .38
    p = a.stand((x, y, z), ahead, up, feet={...}, head=(..), jaws=30, ...)      # anywhere, any way up. feet: {leg: world point on what she stands on}; the rest as in driver_ants.Ant.pose
    p = a.bite(q, ahead, up, ...)                # the same, but her jaws are at q and the body is where that puts it
    w = Walker(a, path, t0, t1)                  # path(t) -> (x, z, heading): feet that are down stay down, steps come from the way covered; w.pose(t, **more words)
"""
import base64
import bisect
import copy
import functools
import io
import json
import math

from PIL import Image

import coat_film as cf
import driver_ants as da
import driver_ants_baby as db

PB = da.PER_BLOCK
GRAND = 1.1                                         # the biggest its species gets in the game (its moves there are checked from .75 to 1.1)
UNIT = .35 / 16 * GRAND                             # blocks a model unit of the spider: KingBaboonSpiderEntity.MODEL_SCALE
S = UNIT * PB                                       # stage units a model unit
ONE = (1, 1, 1)
LEGS = ('l1', 'l2', 'l3', 'l4', 'r1', 'r2', 'r3', 'r4')
PARTS = ('femur', 'tibia', 'tarsus')
LONG = {'small': .130, 'medium': .207, 'soldier': .379}
da.SIZE['king_baboon_spider'] = S


# --- the same sums as in driver_ants and model_parts, written out: a hundred ants a picture need them quick -------------
def _mul(a, b):
    (a0, a1, a2), (a3, a4, a5), (a6, a7, a8) = a
    (b0, b1, b2), (b3, b4, b5), (b6, b7, b8) = b
    return [[a0 * b0 + a1 * b3 + a2 * b6, a0 * b1 + a1 * b4 + a2 * b7, a0 * b2 + a1 * b5 + a2 * b8],
            [a3 * b0 + a4 * b3 + a5 * b6, a3 * b1 + a4 * b4 + a5 * b7, a3 * b2 + a4 * b5 + a5 * b8],
            [a6 * b0 + a7 * b3 + a8 * b6, a6 * b1 + a7 * b4 + a8 * b7, a6 * b2 + a7 * b5 + a8 * b8]]


def _app(a, v):
    x, y, z = v
    return [r[0] * x + r[1] * y + r[2] * z for r in a]


def _rot(r):
    a, b, g = -math.radians(r[0]), math.radians(r[1]), -math.radians(r[2])
    ca, sa, cb, sb, cg, sg = math.cos(a), math.sin(a), math.cos(b), math.sin(b), math.cos(g), math.sin(g)
    return [[cb * cg, sa * sb * cg - ca * sg, ca * sb * cg + sa * sg], [cb * sg, sa * sb * sg + ca * cg, ca * sb * sg - sa * cg], [-sb, sa * cb, ca * cb]]


def _vlen(v):
    x, y, z = v
    return math.sqrt(x * x + y * y + z * z)


def _munit(v):
    x, y, z = v
    n = math.sqrt(x * x + y * y + z * z)
    return [x / n, y / n, z / n]


SLOW = da.mul, da.app, da.rot, da.mk.vlen, da.mk.unit
da.mul, da.app, da.rot, da.mk.vlen, da.mk.unit = _mul, _app, _rot, _vlen, _munit


# --- sums --------------------------------------------------------------------------------------------------------------
def clamp(v, a=0.0, b=1.0):
    return a if v < a else b if v > b else v


def smooth(v):
    v = clamp(v)
    return v * v * (3 - 2 * v)


def ease(t, a, b):
    """0 before a, 1 after b, soft between."""
    return smooth((t - a) / (b - a)) if b > a else float(t >= b)


def pulse(t, a, up, down):
    """Up in `up` seconds from a, down again in `down`."""
    return ease(t, a, a + up) * (1 - ease(t, a + up, a + up + down))


def add(a, b, k=1.0):
    return tuple(p + q * k for p, q in zip(a, b))


def sub(a, b):
    return tuple(p - q for p, q in zip(a, b))


def mul(a, k):
    return tuple(p * k for p in a)


def dot(a, b):
    return sum(p * q for p, q in zip(a, b))


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def length(a):
    return math.sqrt(sum(v * v for v in a))


def unit(a):
    n = length(a)
    return tuple(v / n for v in a) if n > 1e-12 else (0.0, 1.0, 0.0)


def mix(a, b, k):
    return tuple(p + (q - p) * k for p, q in zip(a, b)) if isinstance(a, (tuple, list)) else a + (b - a) * k


def track(t, keys):
    """A value over time: keys (time, value), each soft into the next; a value may be a tuple. It stands still at every key: for a flow use `flow`."""
    if t <= keys[0][0]:
        return keys[0][1]
    i = bisect.bisect_right(keys, t, key=lambda k: k[0])
    if i >= len(keys):
        return keys[-1][1]
    (a, u), (b, v) = keys[i - 1], keys[i]
    return mix(u, v, ease(t, a, b))


def flow(t, keys):
    """The same without the standstills (a curve through all keys that never shoots over)."""
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    if isinstance(keys[0][1], (tuple, list)):
        return tuple(flow(t, [(k, v[i]) for k, v in keys]) for i in range(len(keys[0][1])))
    i = bisect.bisect_right(keys, t, key=lambda k: k[0]) - 1

    def slope(j):
        if j <= 0 or j >= len(keys) - 1:
            return 0.0
        a, b = [(keys[n + 1][1] - keys[n][1]) / (keys[n + 1][0] - keys[n][0]) for n in (j - 1, j)]
        return 0.0 if a * b <= 0 else 2 * a * b / (a + b)
    (a, u), (b, v) = keys[i], keys[i + 1]
    h = b - a
    k = (t - a) / h
    return (2 * k ** 3 - 3 * k * k + 1) * u + (k ** 3 - 2 * k * k + k) * h * slope(i) + (3 * k * k - 2 * k ** 3) * v + (k ** 3 - k * k) * h * slope(i + 1)


def noise(t, seed=0.0):
    """A calm wander between about -1 and 1, never the same twice."""
    return .5 * math.sin(1.7 * t + 5.1 * seed) + .3 * math.sin(2.9 * t + 2.3 * seed + 1) + .2 * math.sin(4.7 * t + 7.7 * seed + 2)


def dice(seed):
    """The same chance numbers every time: r = dice(3); r() is 0 to 1."""
    s = [seed * 7919 % 2147483646 + 1]

    def go():
        s[0] = s[0] * 16807 % 2147483647
        return s[0] / 2147483647
    for _ in range(4):
        go()
    return go


def ahead(h):
    a = math.radians(h)
    return (math.sin(a), 0.0, -math.cos(a))


def right(h):
    a = math.radians(h)
    return (math.cos(a), 0.0, math.sin(a))


def heading(v):
    return math.degrees(math.atan2(v[0], -v[2]))


def turn_to(a, b):
    """b as the heading next to a (no full turns between them)."""
    return a + (b - a + 180) % 360 - 180


def about(v, axis, deg):
    """A way turned round an axis (right hand, as seen in the world)."""
    k, a = unit(axis), math.radians(deg)
    return add(add(mul(v, math.cos(a)), mul(cross(k, v), math.sin(a))), mul(k, dot(k, v) * (1 - math.cos(a))))


def thrown(p, v, t, g=9.8 * .55):
    """Where something thrown from p with speed v (blocks a second) is after t seconds. (A little less than real weight: small things, seen large.)"""
    return (p[0] + v[0] * t, p[1] + v[1] * t - g * t * t / 2, p[2] + v[2] * t)


def _st(p):
    return [-p[0] * PB, p[1] * PB, p[2] * PB]


def _wo(p):
    return (-p[0] / PB, p[1] / PB, p[2] / PB)


def _axes(fwd, up):
    """Her own axes (left, up, back) as columns, in the stage's mirrored numbers."""
    b = unit((fwd[0], -fwd[1], -fwd[2]))            # -fwd, x mirrored
    u = (-up[0], up[1], up[2])
    u = unit(sub(u, mul(b, dot(u, b))))
    x = cross(u, b)
    return [[x[i], u[i], b[i]] for i in range(3)]


# --- the spider --------------------------------------------------------------------------------------------------------
class Spider(cf.Actor):
    def __init__(self, label='spider'):
        super().__init__('king_baboon_spider', size=S, label=label)
        self.pivot = {b['name']: list(b['pivot']) for b in self.bones}
        self.rest = {b['name']: tuple(b.get('rotation') or (0, 0, 0)) for b in self.bones}
        self.hip, self.knee, self.ankle, self.toe, self.skin = {}, {}, {}, {}, {}
        for k in LEGS:
            w = 1 if k[0] == 'l' else -1
            n = f'leg_{k}_'
            for d, b in ((self.hip, 'femur'), (self.knee, 'tibia'), (self.ankle, 'tarsus')):
                d[k] = list(self.model.world(n + b, tuple(self.pivot[n + b]), {}))
            c = max(self.model.by[n + 'tarsus']['cubes'], key=lambda c: w * (c['origin'][0] + (c['size'][0] if w > 0 else 0)))
            self.toe[k] = (c['origin'][0] + (c['size'][0] if w > 0 else 0), c['origin'][1] + c['size'][1] / 2, c['origin'][2] + c['size'][2] / 2)
            for b in PARTS:                         # (its boxes along it, for the skin)
                self.skin[k, b] = [c for c in self.model.by[n + b]['cubes'] if 'rotation' not in c]
        self.tiptoe = {k: list(self.model.world(f'leg_{k}_tarsus', self.toe[k], {})) for k in LEGS}
        self.floor = sum(p[1] for p in self.tiptoe.values()) / 8                # the feet's middle line stands this high over the ground
        self.now, self.missed = {}, {}
        self.fang_tip = {}
        for s in ('left', 'right'):
            c = [c for c in self.model.by['fang_' + s]['cubes']]
            hinge = self.pivot['fang_' + s]
            pts = [[c['origin'][i] + c['size'][i] * j[i] for i in range(3)] for c in c for j in ((0, 0, 0), (0, 0, 1), (0, 1, 0), (0, 1, 1), (1, 0, 0), (1, 0, 1), (1, 1, 0), (1, 1, 1))]
            self.fang_tip[s] = max(pts, key=lambda p: math.dist(p, hinge))
        self.hull = _hull(self.bones)

    # --- posing
    def stand_at(self, leg, at=(0, 0), h=0.0):
        """Where this foot stands in the model's own standing pose (world)."""
        p = self.tiptoe[leg]
        return self._ground(p[0], p[2], at, h)

    @staticmethod
    def _ground(x, z, at, h):
        f, r = ahead(h), right(h)
        return (at[0] + UNIT * (-x * r[0] - z * f[0]), 0.0, at[1] + UNIT * (-x * r[2] - z * f[2]))

    def reach(self, leg, out, forward, at=(0, 0), h=0.0, up=0.0):
        """A place beside the standing body: out from its middle line on that leg's side, forward, up (model units)."""
        p = self._ground(out if leg[0] == 'l' else -out, -forward, at, h)
        return (p[0], up * UNIT, p[2])

    def pose(self, at=(0.0, 0.0), h=0.0, up=0.0, pitch=0.0, roll=0.0, yaw=0.0, slide=(0.0, 0.0), belly=(0.0, 0.0), jaws=0.0, spread=0.0, fangs=0.0, palps=None, spin=0.0,
             feet=None, bodily=None, ankles=None, poles=None, clip=None):
        """at, h: where it stands and looks. up, slide (left, forward): the body against that, in its own model units. pitch nose up, roll its left side up, yaw to its left (degrees).
        belly: (up, to its left). jaws: the two thick jaw stems lifted (30 is much), spread: apart. fangs: 0 folded away, 1 out for a bite, 1.3 wide.
        palps: (left, right), each (up, outwards, bent): degrees. feet: {leg: world point of its tip}; bodily: {leg: (left, up, forward)}: the tip goes along with the body instead.
        ankles: {leg: degrees the last piece bends in more}. poles: {leg: (left, up, forward)} the way the knee goes, against the body.
        clip: (name, seconds): the game's own clip for all that is not told here (its legs too, but only those not told in feet or bodily)."""
        one = lambda r, p=(0, 0, 0): (tuple(r), tuple(p), ONE)  # noqa: E731
        base = cf.as_lab(cf.clip_pose(_clips()[clip[0]], clip[1])) if clip else {}
        p = dict(base)

        def more(bone, r, q=(0, 0, 0)):
            a = p.get(bone, ((0, 0, 0), (0, 0, 0), ONE))
            p[bone] = (tuple(x + y for x, y in zip(a[0], r)), tuple(x + y for x, y in zip(a[1], q)), ONE)
        more('body', (-pitch, -yaw, roll), (slide[0], up, -slide[1]))
        more('abdomen', (-belly[0], -belly[1], 0))
        for s, w in (('left', 1), ('right', -1)):
            more('chelicera_' + s, (-jaws, -w * spread, 0))
            more('fang_' + s, (-58 * fangs, -w * 5 * fangs, 0))
            more('spinneret_' + s, (spin, w * spin, 0))
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            u, o, b = palps[i] if palps else (0, 0, 0)
            more(f'pedipalp_{s}1', (0, -w * o, w * u))
            more(f'pedipalp_{s}2', (0, 0, -w * b))
        self.at, self.yaw, self.lift = (-at[0] * PB, at[1] * PB), h, 0.0
        self.missed = {}
        # legs
        o = self.model.world('body', (0, 0, 0), p)
        rp = da.tr([da.sub(self.model.world('body', e, p), o) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])
        for k in LEGS:
            n, w = f'leg_{k}_', 1 if k[0] == 'l' else -1
            told = feet and k in feet
            if not told and not (bodily and k in bodily):
                if clip:
                    if ankles and k in ankles:
                        more(n + 'tarsus', (0, 0, -w * ankles[k]))
                    continue
                goal = list(self.tiptoe[k])
                goal[1] = self.floor
            elif told:
                goal = self._own(feet[k])
                goal[1] += .45                      # (the tip is the middle of a box .9 thick)
            else:
                q = bodily[k]
                goal = [a + b for a, b in zip(da.app(rp, (q[0], q[1], -q[2])), o)]
            bend = (ankles or {}).get(k, 0.0)
            hip = list(self.model.world('body', tuple(self.pivot[n + 'femur']), p))
            c = self.pivot[n + 'tarsus']
            t0 = da.rot((0, 0, self.rest[n + 'tarsus'][2] - w * bend))
            tip0 = [a + b for a, b in zip(c, da.app(t0, da.sub(self.toe[k], c)))]        # the tip against the knee, in the shin's own numbers
            A, B = da.sub(self.pivot[n + 'tibia'], self.pivot[n + 'femur']), da.sub(tip0, self.pivot[n + 'tibia'])
            A[1] = A[2] = 0.0
            la, lb = da.mk.vlen(A), da.mk.vlen(B)
            d = da.sub(goal, hip)
            flat = da.mk.unit([d[0], 0, d[2]])
            pole = (poles or {}).get(k)
            pole = da.app(rp, (pole[0], pole[1], -pole[2])) if pole else [flat[0] * .25, 1.0, flat[2] * .25]
            knee, tip, miss = da.mk.two_bone(hip, la, lb, goal, pole, reach=.997)
            if abs(miss) > .04:
                self.missed[k] = round(miss, 2)
            n1 = da.cross(pole, d)                  # square to the leg's plane; the model's own z axis is that for a left leg, against it for a right one
            zl = [v * w for v in da.mk.unit(n1)]
            x1 = da.mk.unit(da.sub(knee, hip))
            x1 = [v * w for v in x1]                # its boxes run along +x (left) or -x (right)
            w1 = _basis(x1, [-v for v in zl])
            tb = da.mk.unit(da.sub(tip, knee))
            off = math.atan2(B[1], B[0] * w)        # the tip is not quite on the shin's own line
            xb = [v * w for v in tb]
            w2 = da.mul(_basis(xb, [-v for v in zl]), da.rot((0, 0, math.degrees(off) * w)))
            p[n + 'femur'] = one(a - b for a, b in zip(da.euler(da.mul(da.tr(rp), w1)), self.rest[n + 'femur']))
            p[n + 'tibia'] = one(a - b for a, b in zip(da.euler(da.mul(da.tr(w1), w2)), self.rest[n + 'tibia']))
            p[n + 'tarsus'] = one((0, 0, -w * bend))
        return p

    def _own(self, q):
        """A world point in its model's numbers (as it stands: at, h)."""
        s = _st(q)
        d = [(s[0] - self.at[0]) / S, s[1] / S, (s[2] - self.at[1]) / S]
        a = math.radians(self.yaw)
        return [d[0] * math.cos(a) - d[2] * math.sin(a), d[1], d[0] * math.sin(a) + d[2] * math.cos(a)]

    # --- asking
    def set(self, pose):
        self.now, self._m = cf.as_lab(pose), {}
        self._x = self.model.transforms(self.now)
        return pose

    def point(self, bone, q):
        """A point of a bone (the geo file's numbers) in the world, in the pose that was set."""
        return add(self._mat(bone)[3], add(add(mul(self._mat(bone)[0], q[0]), self._mat(bone)[1], q[1]), self._mat(bone)[2], q[2]))

    def _mat(self, bone):
        m = self._m.get(bone)
        if not m:
            steps = self.model._steps(bone, self._x)
            o, x, y, z = (_wo(self.place(cf.lab.place(steps, e))) for e in ((0, 0, 0), (1, 0, 0), (0, 1, 0), (0, 0, 1)))
            m = self._m[bone] = (sub(x, o), sub(y, o), sub(z, o), o)
        return m

    def tip(self, leg):
        return self.point(f'leg_{leg}_tarsus', self.toe[leg])

    def joint(self, leg, part):
        """The upper end of a piece: femur (the hip), tibia (the knee), tarsus (the ankle)."""
        return self.point(f'leg_{leg}_{part}', self.pivot[f'leg_{leg}_{part}'])

    def on_leg(self, leg, part='tarsus', k=.6, angle=0.0, lift=0.0):
        """(place, the way towards the foot, the way out of the skin). lift: blocks off the skin."""
        w, n = 1 if leg[0] == 'l' else -1, f'leg_{leg}_{part}'
        x0 = self.pivot[n][0]
        x1 = self.toe[leg][0] if part == 'tarsus' else self.pivot[f'leg_{leg}_{PARTS[PARTS.index(part) + 1]}'][0]
        x = x0 + (x1 - x0) * k
        c = next((c for c in self.skin[leg, part] if c['origin'][0] - .01 <= x <= c['origin'][0] + c['size'][0] + .01 and c['size'][1] > .7), self.skin[leg, part][0])
        y, z, hy, hz = c['origin'][1] + c['size'][1] / 2, c['origin'][2] + c['size'][2] / 2, c['size'][1] / 2, c['size'][2] / 2
        a = math.radians(angle)
        ny, nz = math.cos(a), -math.sin(a)          # -z is its front
        r = 1 / max(abs(ny) / hy, abs(nz) / hz)
        X, Y, Z, _ = self._mat(n)
        out = unit(add(mul(Y, ny), Z, nz))
        return add(self.point(n, (x, y + ny * r, z + nz * r)), out, lift), unit(mul(X, w)), out

    def on_back(self, left, forward, bone=None):
        """(place, the way its head is, up out of the skin) on the body's or the belly's upper side; its own model units, as the model stands (the belly is forward < -2)."""
        best = None
        for b in ('body', 'abdomen'):
            if bone and b != bone:
                continue
            y = _top(self.hull[b], left, -forward)
            if y is None:
                continue
            p = self.point(b, (left, y, -forward))
            if best is None or p[1] > best[0][1]:
                X, Y, Z, _ = self._mat(b)
                e = .5
                g = [(_top(self.hull[b], left + a, -forward + c) or y) for a, c in ((e, 0), (-e, 0), (0, e), (0, -e))]
                sx, sz = clamp((g[0] - g[1]) / (2 * e), -1.2, 1.2), clamp((g[2] - g[3]) / (2 * e), -1.2, 1.2)
                up = unit(add(add(mul(Y, 1), X, -sx), Z, -sz))
                best = (p, unit(mul(Z, -1)), up)
        return best

    def inside(self, q):
        return self.point('body', (q[0], q[1], -q[2]))

    def fang(self, s='l'):
        s = {'l': 'left', 'r': 'right'}.get(s, s)
        return self.point('fang_' + s, self.fang_tip[s])

    def mouth(self):
        return mix(self.fang('l'), self.fang('r'), .5)

    def middle(self):
        """Its weight's middle, about: a point between the body and the belly."""
        return mix(self.point('body', self.pivot['body']), self.point('abdomen', (0, 6, 7)), .45)


def _basis(x, z):
    """The turn whose x axis is x and z axis about z (rows of the matrix)."""
    x = da.mk.unit(x)
    d = sum(a * b for a, b in zip(z, x))
    z = da.mk.unit([a - d * b for a, b in zip(z, x)])
    y = da.cross(z, x)
    return da.tr([x, y, z])


def _hull(bones):
    """For the back: the boxes of the body and the belly that are more than hair, as they stand (their own turn left out)."""
    out = {}
    for b in bones:
        if b['name'] in ('body', 'abdomen'):
            L = []
            for c in b['cubes']:
                if min(c['size']) < .15:
                    continue
                pts = [[c['origin'][i] + c['size'][i] * j[i] for i in range(3)] for j in ((0, 1, 0), (0, 1, 1), (1, 1, 0), (1, 1, 1))]
                if 'rotation' in c:
                    v = c.get('pivot', [0, 0, 0])
                    pts = [[q + r for q, r in zip(v, cf.lab.turn(tuple(a - q for a, q in zip(p, v)), c['rotation']))] for p in pts]
                L.append((min(p[0] for p in pts), max(p[0] for p in pts), min(p[2] for p in pts), max(p[2] for p in pts), max(p[1] for p in pts)))
            out[b['name']] = L
    return out


def _top(hull, x, z):
    return max((h for a, b, c, d, h in hull if a <= x <= b and c <= z <= d), default=None)


@functools.lru_cache(None)
def _clips():
    return json.loads((cf.ASSETS / 'animations/entity/king_baboon_spider.animation.json').read_text(encoding='utf-8'))['animations']


# --- the ants ----------------------------------------------------------------------------------------------------------
class Bug(da.Ant):
    """An ant who can stand anywhere, any way up. Two have a body of their own, by their labels: 'young' (small: a pale red-brown coat, she is not long out of the cocoon) and
    'broken' (the old soldier: a rust-red head, half a jaw and half a feeler gone on her left)."""
    bright, broken = 1.0, None

    MADE = {}

    def __init__(self, kind, label, size=1.0):
        special = label.split('.')[-1]
        first = self.MADE.get((kind, size, special if special in ('young', 'broken') else ''))
        if first:                                   # (the model is read from its file once; everybody else is the same body with another name)
            self.__dict__.update(copy.copy(first.__dict__), label=label, at=(0.0, 0.0), yaw=0.0, lift=0.0, hidden=set())
            return
        super().__init__(kind, label=label, size=da.SIZE[kind] * size)
        self.kind, self.u = kind, da.SIZE[kind] * size / PB          # blocks a unit of her own
        self.long = LONG[kind] * size
        if label.split('.')[-1] == 'young':
            self.name, self.png = 'ant_young', _coat(self.png, (52, 20, 12), (255, 158, 92))
            self.bright = 5.0
        elif label.split('.')[-1] == 'broken':
            self.name, self.broken = 'ant_broken', 'l'
            _old(self)
        da.SIZE[self.name] = da.SIZE[kind]
        self.home = {k: (self.tip[k][0], -self.tip[k][2]) for k in da.LEGS}          # (left, forward) of each foot, her own units
        self.sole = self.tip['l1'][1]
        self.MADE[kind, size, special if special in ('young', 'broken') else ''] = self

    def spot(self, leg, pos, fwd, up=(0, 1, 0), wide=1.0):
        """Where this foot stands when she stands there (world)."""
        l, f = self.home[leg]
        lf = cross(up, unit(fwd))
        return add(add(pos, lf, l * self.u * wide), unit(fwd), f * self.u)

    def stand(self, pos, fwd, up=(0, 1, 0), feet=None, air=None, **words):
        """pos: the point of the ground under her middle. feet: {leg: world point}. air: {leg: (left, up, forward)} against where she would stand, her own units.
        The other words are da.Ant.pose's: up_ (her body higher, own units), slide, pitch, yaw, roll, chest, head, jaws, waist, belly, feelers, tips, toes."""
        A = _axes(fwd, up)                          # columns: her left, up, back in the stage's numbers
        At = da.tr(A)
        base = _st(pos)
        off = dict(air or {})
        for k, q in (feet or {}).items():
            d = da.app(At, [(a - b) / self.size for a, b in zip(_st(q), base)])
            off[k] = (d[0] - self.tip[k][0], d[1], -(d[2] - self.tip[k][2]))
        if 'up_' in words:
            words['up'] = words.pop('up_')
        p = super().pose(feet=off, **words)
        yaw = math.degrees(math.atan2(-A[0][2] * -1, A[2][2])) if abs(A[0][2]) + abs(A[2][2]) > 1e-6 else 0.0
        self.at, self.lift, self.yaw = (base[0], base[2]), base[1], yaw
        T = da.mul(da.tr(da.rot((0, yaw, 0))), A)   # what is left of her turn goes into the body's own bone
        v = self.pivot['body']
        r, q, _ = p['body']
        R0 = da.rot(r)
        c = da.app(T, [a + b for a, b in zip(v, q)])
        p['body'] = (da.euler(da.mul(T, R0)), tuple(a - b for a, b in zip(c, v)), ONE)
        self.frame = (pos, unit(fwd), up)
        if self.broken:                             # half of this feeler is gone: far under the ground, as all that is hidden
            p[f'antenna_{da.SIDE[self.broken]}_2'] = ((0, 0, 0), (0, -2000, 0), ONE)
        return p

    def jaw(self, pose):
        """Between the tips of her jaws (world)."""
        return _wo(self.place(db.Porter.jaw_mid(_Own(self), pose)))

    def bite(self, q, fwd, up=(0, 1, 0), feet=None, air=None, **words):
        """Her jaws are at q (world). What of her feet is not told goes along with her."""
        p = self.stand((0, 0, 0), fwd, up, air=air, **{k: v for k, v in words.items()})
        pos = sub(q, self.jaw(p))
        return self.stand(pos, fwd, up, feet=feet, air=air, **words)


def _coat(png, dark, pale, where=None):
    """The same picture in another colour, its light and dark kept. where: rectangles of it (u, v, w, h); all when not told."""
    im = Image.open(io.BytesIO(png)).convert('RGBA')
    L = [max(px[:3]) for px in im.getdata() if px[3] > 50]
    lo, hi = sorted(L)[len(L) // 50], sorted(L)[-len(L) // 50 - 1]
    for x0, y0, w, h in where or [(0, 0, *im.size)]:
        for y in range(max(0, int(y0)), min(im.size[1], int(math.ceil(y0 + h)))):
            for x in range(max(0, int(x0)), min(im.size[0], int(math.ceil(x0 + w)))):
                r, g, b, a = im.getpixel((x, y))
                k = clamp((max(r, g, b) - lo) / max(1, hi - lo)) ** .8
                im.putpixel((x, y), (*(round(p + (q - p) * k) for p, q in zip(dark, pale)), a))
    f = io.BytesIO()
    im.save(f, 'PNG')
    return f.getvalue()


def _old(a):
    """The old soldier: her head red as rust; of her left jaw the outer half is gone."""
    boxes = []
    for b in a.bones:
        if b['name'] == 'mandible_' + da.SIDE['l']:
            z = [c['origin'][2] + c['size'][2] / 2 for c in b['cubes']]
            b['cubes'] = [c for c, q in zip(b['cubes'], z) if q > min(z) + .58 * (max(z) - min(z))]
        if b['name'] == 'head':
            for c in b['cubes']:
                if isinstance(c.get('uv'), dict):
                    for f in c['uv'].values():
                        (u, v), (w, h) = f['uv'], f['uv_size']
                        boxes.append((min(u, u + w), min(v, v + h), abs(w), abs(h)))
    a.png = _coat(a.png, (46, 14, 9), (214, 96, 52), boxes)
    a.model = cf.lab.Model('driver_ant_soldier', bones=a.bones)


class _Own:
    """What db.Porter.jaw_mid wants to know of a Porter."""

    bite = .12

    def __init__(self, a):
        self.a = a


GAIT = {'small': dict(travel=(3.9, 5.6, 6.5), speed=.28, lift=1.15, heavy=.5), 'medium': dict(travel=(4.9, 7.3, 7.7), speed=.31, lift=1.5, heavy=1.0),
        'soldier': dict(travel=(4.4, 6.2, 6.4), speed=.25, lift=1.7, heavy=1.6)}           # her own units; speed: her hurry, blocks a second. They may run up to about 1.6 times that
TRIPOD = {'l1': 0, 'r2': 0, 'l3': 0, 'r1': .5, 'l2': .5, 'r3': .5}
DOWN = .58
HZ = 120


class Walker:
    """She goes along a path; her steps come from the way she covers and her turning, and a foot that is down stays on its spot.
    path(t) -> (x, z, heading). ground(x, z) -> how high it is there. on: something to walk on that moves: on(t, (x, y, z)) -> world, with its own x, z, heading for the path."""

    def __init__(self, bug, path, t0, t1, ground=None, on=None, seed=0.0, late=0.0):
        self.a, self.path, self.t0, self.t1, self.ground, self.on, self.seed = bug, path, t0, t1, ground, on, seed
        n = max(2, round((t1 - t0 + 1.0) * HZ))
        g, u = GAIT[bug.kind], bug.u
        P = [path(t0 - .5 + i / HZ) for i in range(n + 1)]
        self.start, self.N = t0 - .5, n
        beat, v = [seed % 1.0 + late], []
        for a, b in zip(P, P[1:]):
            d = math.hypot(b[0] - a[0], b[1] - a[1]) + math.radians(abs((b[2] - a[2] + 180) % 360 - 180)) * 5.0 * u
            s = d * HZ
            v.append(s)
            r = s / g['speed']
            T = g['travel']
            stride = (T[0] + (T[1] - T[0]) * smooth((r - .3) / .4) if r < .7 else T[1] + (T[2] - T[1]) * smooth((r - .7) / .35)) * u * (1 + .14 * smooth((r - 1.1) / .9))
            beat.append(beat[-1] + d / stride)
        self.beat, w = beat, round(.05 * HZ)
        cum = [0.0]
        for s in v:
            cum.append(cum[-1] + s)
        self.v = [(cum[min(n, i + w)] - cum[max(0, i - w)]) / (min(n, i + w) - max(0, i - w)) for i in range(n + 1)]

    def _i(self, t):
        return clamp((t - self.start) * HZ, 0, self.N - 1e-6)

    def strides(self, t):
        f = self._i(t)
        i = int(f)
        return self.beat[i] + (self.beat[i + 1] - self.beat[i]) * (f - i)

    def speed(self, t):
        return self.v[int(self._i(t))]

    def when(self, n):
        i = bisect.bisect_left(self.beat, n)
        if i <= 0:
            return self.start
        if i > self.N:
            return self.start + self.N / HZ
        a, b = self.beat[i - 1], self.beat[i]
        return self.start + (i - 1 + ((n - a) / (b - a) if b > a else 1)) / HZ

    def _spot(self, leg, t):
        x, z, h = self.path(t)
        p = self.a.spot(leg, (x, 0, z), ahead(h))
        return (p[0], self.ground(p[0], p[2]) if self.ground else 0.0, p[2])

    def feet(self, t):
        out, go = {}, smooth(self.speed(t) / GAIT[self.a.kind]['speed'] / .12)
        self.up = {}
        for k, off in TRIPOD.items():
            ph = self.strides(t) + off
            n = math.floor(ph)
            u = ph - n
            p = self._spot(k, self.when(n + DOWN / 2 - off))
            if u > DOWN:
                v = (u - DOWN) / (1 - DOWN)
                q = self._spot(k, self.when(n + 1 + DOWN / 2 - off))
                m = mix(p, q, smooth(v))
                lift = go * GAIT[self.a.kind]['lift'] * self.a.u * math.sin(math.pi * v) ** 1.3
                p = (m[0], m[1] + lift, m[2])
                self.up[k] = lift
            out[k] = p
        return out

    def words(self, t):
        """How her body goes along with her steps."""
        b, H, go = self.strides(t), GAIT[self.a.kind]['heavy'], smooth(self.speed(t) / GAIT[self.a.kind]['speed'] / .5)
        w = lambda k, late=0.0: go * math.sin(2 * math.pi * (k * (b - late) - .5 * DOWN))  # noqa: E731
        h = self.path(t)[2]
        lag = lambda d: (self.path(clamp(t + d, self.start, self.t1 + .4))[2] - h + 180) % 360 - 180  # noqa: E731
        look, back = -.6 * lag(.22), -lag(-.14)
        s = self.seed * 9.1 + t
        fee = lambda i: (-12 + 14 * math.sin(7.3 * s + 2.6 * i) - 6 * go, 8 + 12 * math.sin(4.9 * s + 1.7 * i))  # noqa: E731
        tip = lambda i: (-20 + 16 * math.sin(7.3 * s + 2.6 * i - .9), 6 + 10 * math.sin(4.9 * s + 1.7 * i - .7))  # noqa: E731
        return dict(up_=.09 * w(2), roll=.9 * w(1), yaw=1.1 * w(1, .1), chest=(-3, clamp(.3 * look, -14, 14), 0), head=(-6 + 1.1 * H * w(2, .12), clamp(.7 * look - 1.6 * H * w(1, .16), -32, 32), 0),
                    waist=(0, clamp(.7 * back - 1.6 * w(1, .15), -20, 20), 0), belly=(1.2 * w(2, .2), clamp(.8 * back - 2.4 * w(1, .27), -22, 22), 0),
                    feelers=(fee(0), fee(1)), tips=(tip(0), tip(1)))

    def pose(self, t, **more):
        """more: words that are added to those of the walk (jaws, head, chest, ...); feelers and tips replace them."""
        x, z, h = self.path(t)
        kw = self.words(t)
        for k, v in more.items():
            o = kw.get(k)
            kw[k] = v if o is None or k in ('feelers', 'tips') else add(o, v) if isinstance(v, tuple) else o + v
        y = self.ground(x, z) if self.ground else 0.0
        return self.a.stand((x, y, z), ahead(h), feet=self.feet(t), **kw)


def way(points, t0, t1, ease_in=.0, ease_out=.2, end=None):
    """A path(t) along world points [(x, z)], softly curved, from t0 to t1; ease_in, ease_out: seconds to get going and to stop (0: at full speed at once, as one who has come from far).
    end: the heading at the end. After t1 she stands, before t0 she goes on backwards along the first piece."""
    P = [tuple(p) for p in points]
    Q = [add(P[0], sub(P[0], P[1]))] + P + [add(P[-1], sub(P[-1], P[-2]))]
    L = []
    for a, b, c, d in zip(Q, Q[1:], Q[2:], Q[3:]):
        m = max(6, round(math.dist(b, c) / .01))
        for i in range(m):
            k = i / m
            L.append(tuple(.5 * (2 * b[j] + (c[j] - a[j]) * k + (2 * a[j] - 5 * b[j] + 4 * c[j] - d[j]) * k * k + (3 * b[j] - a[j] - 3 * c[j] + d[j]) * k ** 3) for j in (0, 1)))
    L.append(P[-1])
    D = [0.0]
    for a, b in zip(L, L[1:]):
        D.append(D[-1] + math.dist(a, b))
    H = [heading((b[0] - a[0], 0, b[1] - a[1])) if math.dist(a, b) > 1e-9 else None for a, b in zip(L, L[1:])]
    H = [h if h is not None else 0.0 for h in H] + [H[-1] or 0.0]
    for i in range(1, len(H)):
        H[i] = turn_to(H[i - 1], H[i])
    total, T = D[-1], t1 - t0
    v = total / max(1e-6, T - ease_in / 2 - ease_out / 2)
    if end is not None:
        end = turn_to(H[-1], end)

    def go(s):
        if s < ease_in:
            return v * s * s / (2 * ease_in)
        if s > T - ease_out and ease_out > 0:
            r = max(0.0, T - s)
            return total - v * r * r / (2 * ease_out)
        return v * (s - ease_in / 2)

    def path(t):
        s = t - t0
        d = go(s) if s > 0 else (0.0 if ease_in else v * s)
        if d < 0:
            u = unit((L[1][0] - L[0][0], 0, L[1][1] - L[0][1]))
            return (L[0][0] + u[0] * d, L[0][1] + u[2] * d, H[0])
        d = min(d, total)
        i = min(len(D) - 2, max(0, bisect.bisect_right(D, d) - 1))
        k = (d - D[i]) / (D[i + 1] - D[i]) if D[i + 1] > D[i] else 0
        h = H[i] + (H[i + 1] - H[i]) * k
        r = .05                                     # soft over the kinks
        j0, j1 = bisect.bisect_left(D, d - r), min(len(H) - 1, bisect.bisect_left(D, d + r))
        if j1 > j0:
            h = sum(H[j0:j1 + 1]) / (j1 + 1 - j0)
        if end is not None:
            h = mix(h, end, smooth(1 - (total - d) / .10))
        return (mix(L[i][0], L[i + 1][0], k), mix(L[i][1], L[i + 1][1], k), h)
    path.speed, path.length = v, total
    return path


# --- small things ------------------------------------------------------------------------------------------------------
class Thing(da.Body):
    """Boxes of our own as an actor. put(pos, fwd, up, k) gives its pose; k makes it larger or smaller (only the film knows that)."""

    def __init__(self, name, cubes, png, label=None, bone='leg_thing'):
        self.name, self.label, self.size = name, label or name, 1.0
        self.at, self.yaw, self.lift, self.hidden, self.scale = (0.0, 0.0), 0.0, 0.0, set(), 1.0
        self.bones = [{'name': bone, 'pivot': [0, 0, 0], 'cubes': cubes}]
        self.tw = self.th = 16
        self.png, self.model, self.pivot = png, cf.lab.Model('driver_ant_' + name, bones=self.bones), {bone: [0, 0, 0]}
        self.bone = bone

    def put(self, pos, fwd=(0, 0, -1), up=(0, 1, 0), k=1.0):
        q = _st(pos)
        self.at, self.lift, self.yaw, self.scale = (q[0], q[2]), q[1], 0.0, k
        return {self.bone: (da.euler(_axes(fwd, up)), (0, 0, 0), ONE)}


def paint(colour, spots=6, clear=0.0, seed=3):
    """A 16 x 16 picture in one colour, a little uneven; clear: how much of it is holes."""
    r, im = dice(seed), Image.new('RGBA', (16, 16))
    for y in range(16):
        for x in range(16):
            d = round((r() - .5) * 2 * spots)
            im.putpixel((x, y), (*(max(0, min(255, c + d)) for c in colour), 0 if r() < clear else 255))
    f = io.BytesIO()
    im.save(f, 'PNG')
    return f.getvalue()


def cube(lo, hi):
    """A box between two corners (blocks), for Thing."""
    return {'origin': [v * PB for v in lo], 'size': [(b - a) * PB for a, b in zip(lo, hi)], 'uv': {f: {'uv': [0, 0], 'uv_size': [16, 16]} for f in ('east', 'west', 'north', 'south', 'up', 'down')}}


def crumb(label, colour=(150, 104, 74)):
    """A crumb of soil or a puff of dust: a cube .02 blocks wide."""
    return Thing('crumb', [cube((-.01, -.01, -.01), (.01, .01, .01))], paint(colour), label)


# --- what is carried home ----------------------------------------------------------------------------------------------
def without(parts, pose):
    """The spider's pose with these gone: legs ('l1' ...), 'fang_l', 'fang_r'."""
    p = dict(cf.as_lab(pose))
    for n in parts:
        b = {'fang_l': 'fang_left', 'fang_r': 'fang_right'}.get(n, f'leg_{n}_femur')
        p[b] = (p.get(b, ((0, 0, 0),))[0], (0, -2000, 0), ONE)
    return p


class Leg(Spider):
    """One of its legs alone, with a pale cut face at the hip. put(hip, along, up, knee, ankle): the hip end's place, the way the thigh points, the way its upper side looks;
    knee, ankle: degrees bent (0: straight as a pole). Then on_leg(...), tip(), joint() as for the whole spider (their first word is told by itself)."""

    def __init__(self, leg='l1', label=None):
        src = json.loads((cf.ASSETS / 'geo/entity/king_baboon_spider.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
        self.leg, self.name, self.label, self.size, self.hidden = leg, 'spider_leg_' + leg, label or 'leg_' + leg, S, set()
        self.at, self.yaw, self.lift = (0.0, 0.0), 0.0, 0.0
        w = 1 if leg[0] == 'l' else -1
        bs = [json.loads(json.dumps(b)) for b in src['bones'] if b['name'].startswith(f'leg_{leg}_')]
        x, y, z = bs[0]['pivot']
        for b in bs:
            b['rotation'] = [0, 0, 0]
        bs[0].pop('parent', None)
        c = bs[0]['cubes'][0]
        e = c['origin'][0] + (0 if w > 0 else c['size'][0])
        cut = {'origin': [min(e, e - .12 * w), c['origin'][1] + .15, c['origin'][2] + .15], 'size': [.12, c['size'][1] - .3, c['size'][2] - .3],
               'uv': {f: {'uv': [500, 244], 'uv_size': [10, 10]} for f in ('east', 'west', 'north', 'south', 'up', 'down')}}
        bs[0]['cubes'].append(cut)
        self.bones, self.tw, self.th = bs, src['description']['texture_width'], src['description']['texture_height']
        self.model = cf.lab.Model('driver_ant_piece', bones=bs)
        self.pivot, self.rest = {b['name']: list(b['pivot']) for b in bs}, {b['name']: (0, 0, 0) for b in bs}
        self.skin, self.toe = {}, {}
        for b in PARTS:
            self.skin[leg, b] = [c for c in self.model.by[f'leg_{leg}_{b}']['cubes'] if 'rotation' not in c and c is not cut]
        c = max(self.model.by[f'leg_{leg}_tarsus']['cubes'], key=lambda c: w * (c['origin'][0] + (c['size'][0] if w > 0 else 0)))
        self.toe[leg] = (c['origin'][0] + (c['size'][0] if w > 0 else 0), c['origin'][1] + c['size'][1] / 2, c['origin'][2] + c['size'][2] / 2)
        self.long = abs(self.toe[leg][0] - x) * UNIT
        self.png = _pale_corner()

    @property
    def texture(self):
        png = self.png

        class Held:
            @staticmethod
            def read_bytes():
                return png
        return Held

    def put(self, hip, along, up=(0, 1, 0), knee=20.0, ankle=8.0):
        w, n = 1 if self.leg[0] == 'l' else -1, f'leg_{self.leg}_'
        a, u = unit((-along[0], along[1], along[2])), (-up[0], up[1], up[2])
        u = unit(sub(u, mul(a, dot(u, a))))
        x = mul(a, w)
        r = da.tr([list(x), list(u), list(cross(x, u))])
        q = _st(hip)
        self.at, self.lift, self.yaw = (q[0], q[2]), q[1], 0.0
        pv = self.pivot[n + 'femur']
        p = {n + 'femur': (da.euler(r), tuple(-v for v in pv), ONE), n + 'tibia': ((0, 0, w * knee), (0, 0, 0), ONE), n + 'tarsus': ((0, 0, w * ankle), (0, 0, 0), ONE)}
        return self.set(p)

    def carry(self, a, b, up=(0, 1, 0), knee=20.0, ankle=8.0, ka=('femur', .12), kb=('tarsus', .5)):
        """Lies so that its points ka and kb (part, k; on its middle line) are on the line from a to b, ka at a."""
        def mid(part, k):
            q, _, o = self.on_leg(self.leg, part, k, 0)
            q2, _, o2 = self.on_leg(self.leg, part, k, 180)
            return mix(q, q2, .5)
        self.put(a, sub(b, a), up, knee, ankle)
        d0, d1 = unit(sub(mid(*kb), mid(*ka))), unit(sub(b, a))
        ax = cross(d0, d1)
        al = sub(self.joint(self.leg, 'tibia'), self.joint(self.leg, 'femur'))
        if length(ax) > 1e-9:
            al = about(al, ax, math.degrees(math.atan2(length(ax), dot(d0, d1))))
        self.put(a, al, up, knee, ankle)
        return self.put(add(a, sub(a, mid(*ka))), al, up, knee, ankle)


@functools.lru_cache(None)
def _pale_corner():
    im = Image.open(cf.ASSETS / 'textures/entity/king_baboon_spider.png').convert('RGBA')
    box = im.crop((500, 244, 510, 254))
    if any(px[3] for px in box.getdata()):
        raise SystemExit('that corner of the spider\'s picture is not empty any more')
    for y in range(10):
        for x in range(10):
            k = (x * 7 + y * 13 + x * y) % 5 - 2
            im.putpixel((500 + x, 244 + y), (222 + 3 * k, 196 + 3 * k, 158 + 3 * k, 255))
    f = io.BytesIO()
    im.save(f, 'PNG')
    return f.getvalue()


class Fang(Spider):
    """One fang alone. put(root, along, up): the place of its thick end, the way its point goes (its bow's middle line), the way its back looks. ends(): (thick end, point)."""

    def __init__(self, side='left', label='fang'):
        src = json.loads((cf.ASSETS / 'geo/entity/king_baboon_spider.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
        self.name, self.label, self.size, self.hidden = 'spider_fang', label, S, set()
        self.texture = cf.ASSETS / 'textures/entity/king_baboon_spider.png'
        self.at, self.yaw, self.lift = (0.0, 0.0), 0.0, 0.0
        b = json.loads(json.dumps(next(b for b in src['bones'] if b['name'] == 'fang_' + side)))
        b.pop('parent', None)
        b['name'], b['rotation'] = 'fang', [0, 0, 0]
        self.bones, self.tw, self.th = [b], src['description']['texture_width'], src['description']['texture_height']
        self.model = cf.lab.Model('driver_ant_piece', bones=[b])
        self.pivot, self.rest = {'fang': list(b['pivot'])}, {'fang': (0, 0, 0)}
        pts = [[c['origin'][i] + c['size'][i] * j[i] for i in range(3)] for c in b['cubes'] for j in ((0, 0, 0), (0, 0, 1), (0, 1, 0), (0, 1, 1), (1, 0, 0), (1, 0, 1), (1, 1, 0), (1, 1, 1))]
        self.point_ = max(pts, key=lambda p: math.dist(p, b['pivot']))
        self.long = math.dist(self.point_, b['pivot']) * UNIT

    def put(self, root, along, up=(0, 1, 0)):
        pv = self.pivot['fang']
        d0 = da.mk.unit(da.sub(self.point_, pv))
        n0 = da.mk.unit([0, 1, 0])
        A = _basis(d0, da.cross(d0, n0))
        a, u = unit((-along[0], along[1], along[2])), (-up[0], up[1], up[2])
        B = _basis(a, cross(a, u))
        q = _st(root)
        self.at, self.lift, self.yaw = (q[0], q[2]), q[1], 0.0
        return self.set({'fang': (da.euler(da.mul(B, da.tr(A))), tuple(-v for v in pv), ONE)})

    def ends(self):
        return self.point('fang', self.pivot['fang']), self.point('fang', self.point_)


# --- for the film ------------------------------------------------------------------------------------------------------
def _named(a, bone):
    """The stage gives bones called leg_ the least shine: the spider is hairy all over, so all its bones are called that there, but for the fangs."""
    return 'leg_' + bone if a.name == 'king_baboon_spider' and not bone.startswith('fang') else bone


def _plain(a):
    return isinstance(a, (Spider, Thing))


def stage_model(a):
    """An actor's model as the stage takes it."""
    d = a.data()
    for out, src in zip(d['bones'], a.bones):
        out['name'], out['pivot'], out['rotation'] = _named(a, src['name']), src['pivot'], src.get('rotation')
        out['parent'] = _named(a, src['parent']) if src.get('parent') else None
    d['unit'] = (a.size if _plain(a) else da.SIZE[a.name]) / PB
    return d


def frame_of(a, pose):
    """An actor in this pose, for the film: ([x, y, z, yaw, size], {bone: six numbers})."""
    p = cf.as_lab(pose)
    k = getattr(a, 'scale', 1.0) if _plain(a) else a.size / da.SIZE[a.name]
    w = _wo((a.at[0], a.lift, a.at[1]))
    return [round(w[0], 5), round(w[1], 5), round(w[2], 5), round(a.yaw, 3), round(k, 4)], {_named(a, b): [*(round(v, 2) for v in r), *(round(v, 3) for v in q)] for b, (r, q, _) in p.items() if any(abs(v) > .004 for v in (*r, *q))}
