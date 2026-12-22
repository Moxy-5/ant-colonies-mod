"""The hunt kit: two animals posed together in one stage, for the lioness's hunting duets (2026-12-22,
docs/plans/lioness-hunts.md; makers tools/lioness_impala_duet.py and tools/lioness_warthog_duet.py).

It holds ways of building only, no animal's story: where a body is, how a leg finds the ground or a hide, how a jaw or a
paw is kept on a moving neck, how a weight falls, and a quick picture sheet of any poses at all (drawn over many cores).

The stage (tools/duets.py): sixteenths of a block, +x the stage's left, +y up, -z its front. A place is (x, z, yaw), yaw
in degrees, + to the left; 0 faces -z. A pose is {bone: {"rotation": [x, y, z], "position": [x, y, z]}} as the clips hold it:
  rotation x: - the nose (or the leg's foot) up and forward... for a body: - rears it up, + dips it;
           a leg's upper bone: - swings the foot forward, + back;
  rotation y: + turns to the animal's left;   rotation z: + rolls it onto its LEFT side, - onto its right.

    A = Actor("lioness", 0.97)          its model, its rig, its size
    A.point(pose, place, "head", q)     where a point of a bone (rest coordinates) is on the stage
    A.leg(pose, place, "fl", at=[x, y, z], level=1.0)   the foot (paw or hoof joint) put at a stage point, by the
                                        rig's own two-bone sums, worked in the body's own frame so it also holds with the
                                        body rolled over; level: how far the foot lies flat to the ground (0: it follows the
                                        limb). fk=(...) gives the joints by hand; blend mixes the two
    A.reach(pose, place, "carry", None, target, dofs)   turns the named joints a little so the point meets the target
    A.put(pose, place, "hips", None, at)   shifts the whole body so that point is there (her hips over her hind feet)
    A.settle(pose, place)               how far to lift the body so its lowest point rests on the ground
    track({t: v, ...})                  a value through its keys as one flowing curve: it stops only where it turns round
    sheet(rows, path, black=False)      pictures: rows of (label, [(actor, pose, place), ...])
"""
import json
import math
import sys
from multiprocessing import Pool
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import anim_lab as lab  # noqa: E402
import clip_check as cc  # noqa: E402
import motion_kit as mk  # noqa: E402
from model_parts import euler, mat_mul, mat_vec, rot, transpose, vadd, vlen, vsub  # noqa: E402

ASSETS = HERE.parent / "savanna/src/main/resources/assets/antcolonies"
IDENT = [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]


def clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else hi if v > hi else v


def ss(a, b, t):
    """0 before a, 1 after b, eased between."""
    return mk.ease(clamp((t - a) / (b - a)))


def mixv(a, b, w):
    return [x + (y - x) * w for x, y in zip(a, b)]


def near_deg(v, ref):
    """v turned by whole circles to lie nearest ref."""
    return [x + 360.0 * round((r - x) / 360.0) for x, r in zip(v, ref)]


def same_turn(e):
    """The other three angles that make the very same turn."""
    return [e[0] + 180.0, 180.0 - e[1], e[2] + 180.0]


def nearest_turn(e, ref):
    """The same turn as e in the angles nearest ref (so a joint never spins the long way between two frames)."""
    a, b = near_deg(e, ref), near_deg(same_turn(e), ref)
    return min((a, b), key=lambda v: sum(abs(x - r) for x, r in zip(v, ref)))


# --- time -------------------------------------------------------------------------------------------------------------
class track:
    """A value (a number or a list) through its keys {seconds: value}, one smooth curve that never overshoots a key and
    only comes to rest at a key where it turns round or is held (monotone cubic). So a pose passes THROUGH its keys; it does
    not stop at each, which is what makes keyed motion look like a row of poses."""

    def __init__(self, keys):
        ks = sorted((float(t), v if isinstance(v, (list, tuple)) else [v]) for t, v in keys.items())
        self.one = not isinstance(next(iter(keys.values())), (list, tuple))
        self.t = [k[0] for k in ks]
        self.v = [list(map(float, k[1])) for k in ks]
        n, m = len(ks), len(self.v[0])
        self.m = [[0.0] * m for _ in range(n)]
        for c in range(m):
            h = [self.t[i + 1] - self.t[i] for i in range(n - 1)]
            d = [(self.v[i + 1][c] - self.v[i][c]) / h[i] for i in range(n - 1)]
            for i in range(1, n - 1):
                if d[i - 1] * d[i] > 0:
                    w1, w2 = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]
                    self.m[i][c] = (w1 + w2) / (w1 / d[i - 1] + w2 / d[i])

    def __call__(self, t):
        T = self.t
        if t <= T[0]:
            out = self.v[0]
        elif t >= T[-1]:
            out = self.v[-1]
        else:
            i = 0
            while t > T[i + 1]:
                i += 1
            h = T[i + 1] - T[i]
            u = (t - T[i]) / h
            a, b = (1 + 2 * u) * (1 - u) ** 2, u * (1 - u) ** 2
            c, d = u * u * (3 - 2 * u), u * u * (u - 1)
            out = [a * p + b * h * mp + c * q + d * h * mq
                   for p, mp, q, mq in zip(self.v[i], self.m[i], self.v[i + 1], self.m[i + 1])]
        return out[0] if self.one else list(out)


def fall(t, t0, y0, v0, t1, y1):
    """A weight's height from (t0, y0), going up at v0 px a second, to the ground y1 at t1: a true thrown arc, so it is fastest
    as it lands. The pull is whatever makes it land on time."""
    if t <= t0:
        return y0
    T, u = t1 - t0, min(t, t1) - t0
    g = 2.0 * (y0 + v0 * T - y1) / (T * T)
    return y0 + v0 * u - 0.5 * g * u * u


def spring(rows, dt, lag, damping=0.6):
    """Something loose that follows (a tail, a limp neck, an ear): it lags, swings past and settles. rows: numbers or lists."""
    if not isinstance(rows[0], (list, tuple)):
        return mk.secondary_lag(rows, dt, lag, damping=damping, loop=False)
    cols = [mk.secondary_lag([r[i] for r in rows], dt, lag, damping=damping, loop=False) for i in range(len(rows[0]))]
    return [list(r) for r in zip(*cols)]


# --- turning in space ---------------------------------------------------------------------------------------------------
def quat(m):
    """A turn (matrix) as a quaternion."""
    t = m[0][0] + m[1][1] + m[2][2]
    if t > 0:
        s = math.sqrt(t + 1.0) * 2
        q = [s / 4, (m[2][1] - m[1][2]) / s, (m[0][2] - m[2][0]) / s, (m[1][0] - m[0][1]) / s]
    else:
        i = max(range(3), key=lambda k: m[k][k])
        j, k = (i + 1) % 3, (i + 2) % 3
        s = math.sqrt(max(1e-12, 1.0 + m[i][i] - m[j][j] - m[k][k])) * 2
        q = [(m[k][j] - m[j][k]) / s, 0.0, 0.0, 0.0]
        q[1 + i], q[1 + j], q[1 + k] = s / 4, (m[j][i] + m[i][j]) / s, (m[k][i] + m[i][k]) / s
    n = math.sqrt(sum(c * c for c in q))
    return [c / n for c in q]


def qmat(q):
    w, x, y, z = q
    return [[1 - 2 * (y * y + z * z), 2 * (x * y - w * z), 2 * (x * z + w * y)],
            [2 * (x * y + w * z), 1 - 2 * (x * x + z * z), 2 * (y * z - w * x)],
            [2 * (x * z - w * y), 2 * (y * z + w * x), 1 - 2 * (x * x + y * y)]]


def qmul(a, b):
    return [a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3], a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
            a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1], a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0]]


def qinv(q):
    return [q[0], -q[1], -q[2], -q[3]]


def qlog(q):
    """The turn as a vector (its axis, as long as its half angle), the short way round."""
    if q[0] < 0:
        q = [-c for c in q]
    n = math.sqrt(q[1] ** 2 + q[2] ** 2 + q[3] ** 2)
    k = math.atan2(n, q[0]) / n if n > 1e-9 else 1.0
    return [c * k for c in q[1:]]


def qexp(v):
    n = math.sqrt(sum(c * c for c in v))
    k = math.sin(n) / n if n > 1e-9 else 1.0
    return [math.cos(n), v[0] * k, v[1] * k, v[2] * k]


def slerp(a, b, w):
    return qmul(a, qexp([c * w for c in qlog(qmul(qinv(a), b))]))


class turns:
    """track's twin for a turn in space: {seconds: matrix} as one flowing turn, never stopping at a key it only passes. Two
    neighbouring keys must lie less than half a circle apart (it takes the short way)."""

    def __init__(self, keys):
        ks = sorted((float(t), quat(m)) for t, m in keys.items())
        self.t, self.q = [k[0] for k in ks], [k[1] for k in ks]
        n = len(ks)
        self.r = [qlog(qmul(qinv(self.q[i]), self.q[i + 1])) for i in range(n - 1)]
        h = [self.t[i + 1] - self.t[i] for i in range(n - 1)]
        self.m = [[0.0] * 3 for _ in range(n)]
        for i in range(1, n - 1):
            for c in range(3):
                a, b = self.r[i - 1][c] / h[i - 1], self.r[i][c] / h[i]
                if a * b > 0:
                    w1, w2 = 2 * h[i] + h[i - 1], h[i] + 2 * h[i - 1]
                    self.m[i][c] = (w1 + w2) / (w1 / a + w2 / b)

    def __call__(self, t):
        T = self.t
        if t <= T[0] or len(T) == 1:
            return qmat(self.q[0])
        if t >= T[-1]:
            return qmat(self.q[-1])
        i = 0
        while t > T[i + 1]:
            i += 1
        h = T[i + 1] - T[i]
        u = (t - T[i]) / h
        b1, b3 = [c * h / 3 for c in self.m[i]], [c * h / 3 for c in self.m[i + 1]]
        b2 = qlog(qmul(qmul(qinv(qexp(b1)), qexp(self.r[i])), qinv(qexp(b3))))
        q = self.q[i]
        for b, w in ((b1, 1 - (1 - u) ** 3), (b2, u * u * (3 - 2 * u)), (b3, u ** 3)):
            q = qmul(q, qexp([c * w for c in b]))
        return qmat(q)


def unit(v):
    m = math.sqrt(sum(c * c for c in v))
    return [c / m for c in v]


def cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


class Line:
    """The line a hunt runs along: s px along it (yaw degrees from the stage's front), y up, n to its left. Poses are set in
    these terms: a body lies "nose along the line, back to its far side"."""

    def __init__(self, yaw=0.0, x=0.0, z=0.0):
        r = math.radians(yaw)
        self.yaw, self.o = yaw, (x, z)
        # (yaw + turns to the left, as mk.stage_vectors has it)
        d, left = mk.stage_vectors(yaw)
        self.d, self.left, self.r = d, left, r

    def __call__(self, s, y, n=0.0):
        return [self.o[0] + self.d[0] * s + self.left[0] * n, y, self.o[1] + self.d[1] * s + self.left[1] * n]

    def way(self, v):
        return [self.d[0] * v[0] + self.left[0] * v[2], v[1], self.d[1] * v[0] + self.left[1] * v[2]]

    def of(self, p):
        a, b = p[0] - self.o[0], p[2] - self.o[1]
        return [a * self.d[0] + b * self.d[1], p[1], a * self.left[0] + b * self.left[1]]

    def place(self, s, n, yaw):
        p = self(s, 0.0, n)
        return (p[0], p[2], self.yaw + yaw)

    def at(self, p, ds=0.0, dy=0.0, dn=0.0):
        s, y, n = self.of(p)
        return self(s + ds, y + dy, n + dn)

    def matrix(self, fwd, up):
        """The turn on the stage of a body whose nose points along fwd and whose back faces up, both (s, y, n)."""
        b = [-c for c in unit(self.way(fwd))]
        u = unit(self.way(up))
        k = sum(x * y for x, y in zip(u, b))
        u = unit([x - k * y for x, y in zip(u, b)])
        x = cross(u, b)
        return [[x[i], u[i], b[i]] for i in range(3)]


# --- poses ------------------------------------------------------------------------------------------------------------
def copy_pose(p):
    return {b: {c: list(v) for c, v in chans.items()} for b, chans in p.items()}


def add(pose, bone, rotation=None, position=None):
    e = pose.setdefault(bone, {})
    if rotation:
        e["rotation"] = [a + b for a, b in zip(e.get("rotation", [0.0] * 3), rotation)]
    if position:
        e["position"] = [a + b for a, b in zip(e.get("position", [0.0] * 3), position)]


def mix(p, q, w):
    """Two poses joint by joint, the short way round."""
    if w <= 0.0:
        return copy_pose(p)
    if w >= 1.0:
        return copy_pose(q)
    out = {}
    for b in list(p) + [b for b in q if b not in p]:
        a, c, e = p.get(b, {}), q.get(b, {}), {}
        for ch, rest in (("rotation", [0.0] * 3), ("position", [0.0] * 3), ("scale", [1.0] * 3)):
            if ch in a or ch in c:
                u, v = a.get(ch, rest), c.get(ch, rest)
                e[ch] = mixv(u, nearest_turn(v, u) if ch == "rotation" else v, w)
        out[b] = e
    return out


def clip_pose(anims, name, t):
    """A clip of the game's file at time t (straight lines between its keys, as GeckoLib plays it)."""
    c = anims[name]
    L = float(c["animation_length"])
    t = t % L if c.get("loop") is True else clamp(t, 0.0, L)
    out = {}
    for bone, chans in c["bones"].items():
        for ch, keys in chans.items():
            if not isinstance(keys, dict):
                continue
            ks = sorted((float(k), v) for k, v in keys.items())
            v = ks[-1][1] if t >= ks[-1][0] else ks[0][1]
            for (t0, a), (t1, b) in zip(ks, ks[1:]):
                if t0 <= t <= t1:
                    v = mixv(a, b, (t - t0) / max(1e-9, t1 - t0))
                    break
            out.setdefault(bone, {})[ch] = list(v)
    return out


# --- an animal on the stage ---------------------------------------------------------------------------------------------
class Actor:
    def __init__(self, name, size=1.0, sexed=None):
        self.name, self.size = name, size
        self.animal = cc.Animal(name)
        self.model = lab.Model(sexed or name)
        self.da = self.animal.drawn_ahead()
        geo = json.loads((ASSETS / f"geo/entity/{sexed or name}.geo.json").read_text(encoding="utf-8"))
        self.bones = geo["minecraft:geometry"][0]["bones"]
        self.piv = {b["name"]: list(b["pivot"]) for b in self.bones}
        self.parent = {b["name"]: b.get("parent") for b in self.bones}
        self.anims = json.loads((ASSETS / f"animations/entity/{name}.animation.json").read_text(encoding="utf-8"))["animations"]
        self.cat = "leg_fl_paw" in self.piv
        if self.cat:
            import lion_anims
            self.rig = lion_anims.LionRig(self.bones, "lioness" if name == "lioness" else "male")
            self.seg = {t: tuple(f"leg_{t}_{k}" for k in ("1", "2", "paw")) for t in ("fl", "fr")}
            self.seg.update({t: tuple(f"leg_{t}_{k}" for k in ("1", "2", "3", "paw")) for t in ("bl", "br")})
        elif "fl_upper" in self.piv:                                  # (the gemsbok: its feet are steered, it needs no rig here)
            self.rig = None
            self.seg = {t: tuple(f"{t}_{k}" for k in ("upper", "lower", "hoof")) for t in ("fl", "fr")}
            self.seg.update({t: tuple(f"{t}_{k}" for k in ("thigh", "gaskin", "shin", "hoof")) for t in ("bl", "br")})
        else:
            import impala_anims
            import warthog_anims
            self.rig = (impala_anims.ImpalaRig if name == "impala" else warthog_anims.WarthogRig)(self.bones)
            self.seg = {t: self.rig.legs[t]["names"] for t in self.rig.legs}
        self.home = {t: self.piv[s[-1]] for t, s in self.seg.items()}      # each foot joint's place at rest (model px)
        self.trunk = {t: self.parent[s[0]] for t, s in self.seg.items()}
        self.leg_of = {b: t for t, s in self.seg.items() for b in s}      # which leg a bone belongs to
        self.trunk_bone = "body" if self.rig is None or self.cat else "waist"
        self._chains = {}

    # where things are
    def chain(self, bone):
        c = self._chains.get(bone)
        if c is None:
            c, b = [], bone
            while b:
                c.append(b)
                b = self.parent[b]
            c.reverse()
            self._chains[bone] = c
        return c

    def fk(self, pose, bone):
        """(where the bone's pivot is, how it is turned) in the animal's own frame."""
        R, P, prev = IDENT, [0.0, 0.0, 0.0], [0.0, 0.0, 0.0]
        for b in self.chain(bone):
            piv, tf = self.piv[b], pose.get(b)
            d = vsub(piv, prev)
            if tf and "position" in tf:
                d = vadd(d, tf["position"])
            P = vadd(P, mat_vec(R, d))
            if tf and "rotation" in tf and any(abs(v) > 1e-9 for v in tf["rotation"]):
                R = mat_mul(R, euler(tf["rotation"]))
            prev = piv
        return P, R

    def local(self, pose, bone, q=None):
        P, R = self.fk(pose, bone)
        return P if q is None else vadd(P, mat_vec(R, vsub(q, self.piv[bone])))

    def to_stage(self, place, p):
        return mk.stage_to_world(place[:2], place[2], p, self.size, self.da)

    def to_local(self, place, q):
        return mk.world_to_stage(place[:2], place[2], q, self.size, self.da)

    def point(self, pose, place, bone, q=None):
        return self.to_stage(place, self.local(pose, bone, q))

    def way(self, pose, place, bone, v):
        """A direction of the bone (at rest: [0, 1, 0] its up, [1, 0, 0] its left, [0, 0, -1] ahead) on the stage."""
        o = self.to_stage(place, [0.0, 0.0, 0.0])
        w = vsub(self.to_stage(place, mat_vec(self.fk(pose, bone)[1], v)), o)
        return [c / self.size for c in w]

    def boxes(self, pose, place):
        tup = {b: (tuple(c.get("rotation", (0.0, 0.0, 0.0))), tuple(c.get("position", (0.0, 0.0, 0.0))),
                   tuple(c.get("scale", (1.0, 1.0, 1.0)))) for b, c in pose.items() if b in self.model.by}
        d, left = mk.stage_vectors(place[2])
        return [(bn, [cc.place_point(place[:2], d, left, self.size, self.da, p) for p in cs], col)
                for bn, cs, col in self.model.posed(tup)]

    def low(self, pose, place, only=None, skip=()):
        """The lowest point of the body (stage px over the ground) and its bone."""
        return min((min(p[1] for p in cs), bn) for bn, cs, _ in self.boxes(pose, place)
                   if (only is None or bn in only) and not any(bn.startswith(s) for s in skip))

    def settle(self, pose, place, sink=0.3, skip=()):
        """How far (model px) the whole body has to go up so its lowest point lies sink px in the grass."""
        return -(self.low(pose, place, skip=skip)[0] + sink) / self.size

    def put(self, pose, place, bone, q, at):
        """Shifts the whole body so point q of bone (None: its pivot) is at the stage point at: her hips over her hind feet
        as she rears, a shoulder on the ground as it rolls."""
        d = vsub(self.to_local(place, at), self.local(pose, bone, q))
        add(pose, self.trunk_bone, position=d)                      # (its parents never turn, so this shift is the stage's)

    def facing(self, place):
        """The stage turn of a body at this place."""
        o = self.to_stage(place, [0.0, 0.0, 0.0])
        cols = [[c / self.size for c in vsub(self.to_stage(place, v), o)] for v in ([1.0, 0, 0], [0, 1.0, 0], [0, 0, 1.0])]
        return [[cols[j][i] for j in range(3)] for i in range(3)]

    def turned(self, pose, place, bone):
        """How a bone is turned on the stage (matrix)."""
        return mat_mul(self.facing(place), self.fk(pose, bone)[1])

    def turn_to(self, pose, place, bone, m):
        """Turns a bone so that on the stage it is turned as m, whatever carries it."""
        par = self.parent[bone]
        P = mat_mul(self.facing(place), self.fk(pose, par)[1]) if par else self.facing(place)
        r = list(rot(mat_mul(transpose(P), m)))
        pose.setdefault(bone, {})["rotation"] = nearest_turn(r, pose.get(bone, {}).get("rotation", [0.0] * 3))

    def drop(self, pose, place, sink=0.4, only=None):
        """The body let down (or lifted) till it lies on the ground."""
        only = only or ("chest", "waist", "hips", "body")
        add(pose, self.trunk_bone, position=[0.0, -(self.low(pose, place, only)[0] + sink) / self.size, 0.0])

    def aim(self, pose, place, bone, way, to, w=1.0):
        """Turns a bone, by the shortest turn, so that its own way (at rest) points along to on the stage; w: how much of it."""
        m = self.turned(pose, place, bone)
        fr, to = unit(mat_vec(m, way)), unit(to)
        ax = cross(fr, to)
        k = vlen(ax)
        if k > 1e-6 and w > 0.0:
            an = math.atan2(k, sum(p * q for p, q in zip(fr, to))) * w
            self.turn_to(pose, place, bone, mat_mul(qmat(qexp([c / k * an / 2 for c in ax])), m))

    def rope(self, pose, place, floor=(2.4, 1.8, 1.5, 1.5, 2.6), tip=(0.0, 9.0, 32.3), side=(0.0, 0.0, 0.0)):
        """The cat's tail as a rope: a piece that would go into the ground lies along it instead, the rest as it was. side:
        the way it slides out from under her when it is pressed straight down."""
        names = [f"tail_{i}" for i in range(1, 6)]
        was = [self.turned(pose, place, b) for b in names]
        for i, b in enumerate(names):
            self.turn_to(pose, place, b, was[i])
            a = self.point(pose, place, b)
            e = self.point(pose, place, names[i + 1]) if i < 4 else self.point(pose, place, b, list(tip))
            if e[1] >= floor[i]:
                continue
            v = vsub(e, a)
            n = vlen(v)
            rise = math.asin(clamp((floor[i] - a[1]) / n, -1.0, 1.0))
            w = clamp((rise - math.asin(clamp(v[1] / n, -1.0, 1.0))) / 0.7)
            h = [v[0] / n + side[0] * w, v[2] / n + side[2] * w]
            m = math.hypot(*h) or 1.0
            to = [h[0] / m * math.cos(rise), math.sin(rise), h[1] / m * math.cos(rise)]
            fr = [c / n for c in v]
            ax = cross(fr, to)
            k = vlen(ax)
            if k > 1e-6:                                              # the shortest turn from the way it points to the way it can lie
                an = math.atan2(k, sum(p * q for p, q in zip(fr, to)))
                self.turn_to(pose, place, b, mat_mul(qmat(qexp([c / k * an / 2 for c in ax])), was[i]))

    # a foot on a place
    def leg(self, pose, place, tag, at=None, level=0.0, toe=0.0, yaw=0.0, fk=None, blend=1.0, tip=None, pole=None,
            hock=None, upper=None):
        """Puts leg tag's foot joint at the stage point at (blend 1) or in the joints fk gives (blend 0), or between.
        level 0..1: how flat to the ground the foot lies (toe: degrees toes-up of that, yaw its turn from the body);
        tip: the foot's own angles when it is not level. Returns how far the foot missed (stage px)."""
        seg = self.seg[tag]
        old = {b: pose.get(b, {}).get("rotation", [0.0] * 3) for b in seg}
        free = None
        if fk is not None:
            free = {b: list(r) if isinstance(r, (list, tuple)) else [float(r), 0.0, 0.0] for b, r in zip(seg, fk)}
        got = None
        if at is not None and blend > 0.0:
            # the body's own frame: the place wanted, as it lies to a body at rest (so knees always bend the right way)
            P, R = self.fk(pose, self.trunk[tag])
            want = vadd(self.piv[self.trunk[tag]], mat_vec(transpose(R), vsub(self.to_local(place, at), P)))
            q = {}
            if self.cat:
                spec = {"pos": want, "toe": 0.0}
                if pole:
                    spec["pole"] = pole
                if hock is not None:
                    spec["hock"] = hock
                others = {t: {"fk": ([0.0] * 3,) * 4} for t in self.seg if t != tag}
                self.rig.solve_legs(q, {**others, tag: spec})
            else:
                # the rig swings the thigh by a rule of its own; where the hoof then falls short the swing goes on, the
                # way that brings it nearer, till it is there
                def miss(u):
                    self.rig.solve_leg(q, tag, want, upper_rx=u)
                    return math.dist(self.local({b: q[b] for b in seg}, seg[-1]), want)
                m = miss(upper)
                if upper is None and m > 0.05:
                    u = q[seg[0]]["rotation"][0]
                    step = 4.0 if miss(u + 1.0) < m else -4.0
                    while abs(step) > 0.2 and m > 0.05:
                        k = miss(clamp(u + step, -75.0, 75.0))
                        if k < m - 1e-6:
                            u, m = clamp(u + step, -75.0, 75.0), k
                        else:
                            step *= 0.4
                    miss(u)
            got = {b: list(q[b]["rotation"]) for b in seg}
            if tip is not None:
                got[seg[-1]] = list(tip)
        if got is None:
            turns = free
        elif free is None or blend >= 1.0:
            turns = got
        else:
            turns = {b: mixv(free[b], nearest_turn(got[b], free[b]), blend) for b in seg}
        for b in seg:
            pose[b] = {"rotation": list(turns[b])}
        if level > 0.0:
            _, Rp = self.fk(pose, seg[-2])
            flat = rot(mat_mul(transpose(Rp), euler([-toe, yaw, 0.0])))
            pose[seg[-1]] = {"rotation": mixv(turns[seg[-1]], nearest_turn(flat, turns[seg[-1]]), level)}
        for b in seg:
            pose[b]["rotation"] = nearest_turn(pose[b]["rotation"], old[b])
        return math.dist(self.point(pose, place, seg[-1]), at) if at is not None and blend >= 1.0 else 0.0

    def steer(self, pose, place, tag, at, level=0.0, toe=0.0, yaw=0.0, blend=1.0, rounds=9):
        """Brings the foot from where the pose has it to the stage point at (blend: that much of the way) by the smallest
        turns of the leg's own joints. The leg keeps the bend the pose gave it, so it can never flip over between two
        moments as a leg solved from nothing can. Returns the miss (stage px)."""
        seg = self.seg[tag]
        want = mixv(self.point(pose, place, seg[-1]), at, blend) if blend < 1.0 else at
        dofs = [(seg[0], "rotation", 0, 1.0, 120.0), (seg[0], "rotation", 1, 0.25, 60.0), (seg[0], "rotation", 2, 0.4, 70.0)]
        dofs += [(b, "rotation", 0, 1.0, 120.0) for b in seg[1:-1]]
        short = self.reach(pose, place, seg[-1], None, want, dofs, rounds=rounds)
        if level > 0.0:
            _, Rp = self.fk(pose, seg[-2])
            old = pose.get(seg[-1], {}).get("rotation", [0.0] * 3)
            flat = mat_mul(transpose(Rp), euler([-toe, yaw, 0.0]))
            q = quat(flat)                                           # an ankle gives 90 degrees; past that the foot tips with the leg
            an = 2.0 * vlen(qlog(q))
            q = slerp((1.0, 0.0, 0.0, 0.0), q, min(1.0, math.radians(90.0) / max(1e-6, an)))
            pose[seg[-1]] = {"rotation": list(rot(qmat(slerp(quat(euler(old)), q, level))))}
        return short

    # a point kept on another
    def reach(self, pose, place, bone, q, target, dofs, rounds=12, aim_at=None):
        """Turns the joints in dofs [(bone, "rotation" or "position", axis 0..2, ease, most), ...] a little so point q of
        bone (None: its pivot) meets target on the stage: ease is how readily each gives (1: a degree or a pixel as easily as
        any other), most its limit from where it stands. aim_at (way at rest, stage way, weight) also turns the bone to
        look along a way. Returns the miss left (stage px)."""
        base = [pose.setdefault(b, {}).setdefault(ch, [0.0] * 3)[ax] for b, ch, ax, _, _ in dofs]
        x = [0.0] * len(dofs)

        def put():
            for (b, ch, ax, _, _), b0, v in zip(dofs, base, x):
                pose[b][ch][ax] = b0 + v

        def err():
            e = vsub(target, self.point(pose, place, bone, q))
            if aim_at:
                w = self.way(pose, place, bone, aim_at[0])
                e = e + [aim_at[2] * (a - b) for a, b in zip(aim_at[1], w)]
            return e
        for _ in range(rounds):
            put()
            e0 = err()
            if vlen(e0[:3]) < 0.02 and not aim_at:
                break
            J = []
            for i, d in enumerate(dofs):
                x[i] += 0.05
                put()
                J.append([(a - b) / 0.05 * d[3] for a, b in zip(e0, err())])       # d(point)/d(dof), by its ease
                x[i] -= 0.05
            m = len(e0)
            A = [[sum(j[r] * j[c] for j in J) + (0.02 if r == c else 0.0) for c in range(m)] for r in range(m)]
            y = solve(A, e0)
            for i, d in enumerate(dofs):
                step = d[3] * sum(J[i][r] * y[r] for r in range(m))
                x[i] = clamp(x[i] + clamp(step, -12.0, 12.0), -d[4], d[4])
        put()
        return vlen(vsub(target, self.point(pose, place, bone, q)))


def solve(A, b):
    n = len(b)
    M = [list(r) + [v] for r, v in zip(A, b)]
    for c in range(n):
        p = max(range(c, n), key=lambda i: abs(M[i][c]))
        M[c], M[p] = M[p], M[c]
        if abs(M[c][c]) < 1e-12:
            continue
        for i in range(n):
            if i != c:
                f = M[i][c] / M[c][c]
                M[i] = [a - f * k for a, k in zip(M[i], M[c])]
    return [M[i][n] / M[i][i] if abs(M[i][i]) > 1e-12 else 0.0 for i in range(n)]


# --- from key poses to motion -----------------------------------------------------------------------------------------------
class Score:
    """Key poses {seconds: (pose, place)} played as one motion: the trunk goes through its keys as a body in space (its
    place and its turn on the stage, whatever the root does), every other joint through its own; lag {bone's name start:
    seconds} makes a part follow the one that leads it. path {seconds: (x, z, yaw)} is where the game has the animal."""

    def __init__(self, actor, keys, path, lag=None, anchor=None):
        self.a, self.path = actor, track(path)
        self.lag = lag or {}
        tb = self.tb = actor.trunk_bone
        self.anchor = anchor or tb
        self.pos = track({t: actor.point(p, pl, self.anchor) for t, (p, pl) in keys.items()})
        self.turn = turns({t: actor.turned(p, pl, tb) for t, (p, pl) in keys.items()})
        bones = {b for p, _ in keys.values() for b in p}
        self.rot, self.off, self.grown = {}, {}, {}
        for b in bones:
            sc = {t: p.get(b, {}).get("scale", [1.0] * 3) for t, (p, _) in keys.items()}
            if any(any(abs(v - 1.0) > 1e-6 for v in r) for r in sc.values()):
                self.grown[b] = track(sc)                            # (a pupil that widens)
            if b == tb or b == "root":
                continue
            rs = {t: p.get(b, {}).get("rotation", [0.0] * 3) for t, (p, _) in keys.items()}
            if any(any(abs(v) > 1e-6 for v in r) for r in rs.values()):
                self.rot[b] = turns({t: euler(r) for t, r in rs.items()})
            os_ = {t: p.get(b, {}).get("position", [0.0] * 3) for t, (p, _) in keys.items()}
            if any(any(abs(v) > 1e-6 for v in r) for r in os_.values()):
                self.off[b] = track(os_)
        self.late = {b: max([v for k, v in self.lag.items() if b.startswith(k)] or [0.0]) for b in bones}

    def place(self, t):
        return tuple(self.path(t))

    def pose(self, t, place, extra=None):
        """The pose at t: extra {bone: [x, y, z]} are degrees added to joints (a shake, a jerk, a breath) before the body is
        hung at its place."""
        p = {}
        for b, tr in self.rot.items():
            p[b] = {"rotation": list(rot(tr(t - self.late[b])))}
        for b, tr in self.off.items():
            p.setdefault(b, {})["position"] = tr(t - self.late[b])
        for b, tr in self.grown.items():
            p.setdefault(b, {})["scale"] = tr(t)
        extra = {b: r["rotation"] if isinstance(r, dict) else r for b, r in (extra or {}).items()}
        for b, r in extra.items():
            if b != self.tb:
                add(p, b, rotation=r)
        m = self.turn(t)
        if extra and self.tb in extra:
            m = mat_mul(m, euler(extra[self.tb]))
        p[self.tb] = {"rotation": list(rot(mat_mul(transpose(self.a.facing(place)), m)))}
        self.a.put(p, place, self.anchor, None, self.pos(t))
        return p


class Feet:
    """What each foot stands on, and when: {tag: [(from, to, what, ...), ...]}, what being
         "ground", (x, y, z), {toe, yaw}     flat on the ground at a stage point (y: the joint's height over its rest)
         "hide", bone, q, {level, tip}       on a point of the other animal's bone
         "free"                              as the key poses have it.
    Between two of them the foot travels: lift is how high it is picked up on the way."""

    def __init__(self, actor, script):
        self.a, self.s = actor, script

    def spot(self, tag, st, other):
        if st[2] == "ground":
            x, y, z = st[3]
            return [x, self.a.home[tag][1] * self.a.size + y, z], 1.0, (st[4] if len(st) > 4 else {})
        if st[2] == "hide":
            o = st[5] if len(st) > 5 else {}
            actor, pose, place = other
            return actor.point(pose, place, st[3], st[4]), o.get("level", 0.0), o
        return None, 0.0, {}

    def down(self, t, tag):
        """1 while the foot stands on the ground, 0 in the air or on a hide, between on the way."""
        rows, i = self.s[tag], 0
        while i + 1 < len(rows) and t >= rows[i + 1][0]:
            i += 1
        a = float(rows[i][2] == "ground")
        if t <= rows[i][1] or i + 1 >= len(rows):
            return a
        b = float(rows[i + 1][2] == "ground")
        return a + (b - a) * mk.ease(clamp((t - rows[i][1]) / max(1e-6, rows[i + 1][0] - rows[i][1])))

    def palm(self, pose, place, tag, st, other, w):
        """The sole laid on the other's hide, the toes running on the way the leg comes: {"sole": the way out of the hide there,
        as the other's bone has it}. Without it a paw arrives at its spot with its pads anywhere, even to the sky."""
        o = st[5] if st[2] == "hide" and len(st) > 5 else {}
        if "sole" not in o or w <= 0.0:
            return
        actor, p2, pl2 = other
        up = unit(mat_vec(actor.turned(p2, pl2, st[3]), o["sole"]))
        seg = self.a.seg[tag]
        to = vsub(self.a.point(pose, place, seg[-1]), self.a.point(pose, place, seg[-2]))
        k = sum(a * b for a, b in zip(to, up))
        to = unit([a - k * b for a, b in zip(to, up)])
        b = [-c for c in to]
        x = cross(up, b)
        want = [[x[i], up[i], b[i]] for i in range(3)]
        par = mat_mul(self.a.facing(place), self.a.fk(pose, seg[-2])[1])
        q = quat(mat_mul(transpose(par), want))                      # as the wrist has it; a wrist gives 70 degrees, no more
        an = 2.0 * vlen(qlog(q))
        q = slerp((1.0, 0.0, 0.0, 0.0), q, min(1.0, math.radians(70.0) / max(1e-6, an)))
        old = pose.get(seg[-1], {}).get("rotation", [0.0] * 3)
        pose[seg[-1]] = {"rotation": list(rot(qmat(slerp(quat(euler(old)), q, w))))}

    def put(self, t, pose, place, other=None, notes=None):
        for tag, rows in self.s.items():
            i = 0
            while i + 1 < len(rows) and t >= rows[i + 1][0]:
                i += 1
            here, nxt, w = rows[i], None, 0.0
            if t > here[1] and i + 1 < len(rows):
                nxt = rows[i + 1]
                w = clamp((t - here[1]) / max(1e-6, nxt[0] - here[1]))
            p, lv, o = self.spot(tag, here, other)
            if nxt is None:
                if p is not None:
                    miss = self.a.steer(pose, place, tag, p, lv, o.get("toe", 0.0), o.get("yaw", 0.0))
                    if notes is not None and miss > 0.6:
                        notes.append((round(t, 3), tag, round(miss, 1)))
                self.palm(pose, place, tag, here, other, 1.0)
                continue
            e = mk.ease(w)
            q, lv2, o2 = self.spot(tag, nxt, other)
            if p is None and q is None:
                continue
            toe, yaw = [o.get(k, 0.0) + (o2.get(k, 0.0) - o.get(k, 0.0)) * e for k in ("toe", "yaw")]
            if p is None or q is None:                       # taken from the air, or let go into it
                k = e if p is None else 1.0 - e
                self.a.steer(pose, place, tag, q if p is None else p, (lv2 if p is None else lv) * clamp(2.0 * k - 1.0), toe, yaw, blend=k)
            else:
                at = mixv(p, q, e)
                at[1] += o2.get("lift", 0.0) * math.sin(math.pi * w)
                fold = o2.get("fold", 6.0 * o2.get("lift", 0.0)) * math.sin(math.pi * clamp(1.5 * w)) if w < 0.667 else 0.0
                self.a.steer(pose, place, tag, at, lv + (lv2 - lv) * e, toe - fold, yaw)
            self.palm(pose, place, tag, here, other, 1.0 - e)
            self.palm(pose, place, tag, nxt, other, e)


def steps(score, t0, t1, period, phase, duty=0.5, lift=2.0, toe=0.0, ahead=0.0):
    """{tag: rows for Feet}: steps that stand still on the ground under a body that travels as its Score has it. Each foot
    stands for duty of a period, under where its hip or shoulder is halfway through that. phase {tag: 0..1}."""
    a, out = score.a, {}
    piv = a.piv[score.anchor]
    for tag, ph in phase.items():
        rows, k = [], 0
        while True:
            on = t0 + (k + ph) * period
            off = on + duty * period
            if off > t1 + 1e-6:
                break
            m = score.turn((on + off) / 2)
            c = score.pos((on + off) / 2)
            f, l = unit([-m[0][2], 0.0, -m[2][2]]), unit([m[0][0], 0.0, m[2][0]])
            x, z = (a.home[tag][0] - piv[0]) * a.size, -(a.home[tag][2] - piv[2]) * a.size + ahead
            rows.append((round(on, 3), round(off, 3), "ground", [c[0] + f[0] * z + l[0] * x, 0.0, c[2] + f[2] * z + l[2] * x], {"lift": lift, "toe": toe}))
            k += 1
        out[tag] = rows
    return out


# --- taking two bodies out of each other ---------------------------------------------------------------------------------
def _face_out(p, cs):
    """How deep p is in the box, and the way out of it through the nearest face."""
    o, best, n = cs[0], 1e9, None
    for k in (4, 2, 1):
        e = vsub(cs[k], o)
        le = vlen(e) or 1e-9
        e = [c / le for c in e]
        s = sum((pc - oc) * ec for pc, oc, ec in zip(p, o, e))
        for d, sign in ((s, -1.0), (le - s, 1.0)):
            if d < best:
                best, n = d, [c * sign for c in e]
    return best, n


def touches(pa, pb, most, most_ground):
    """Where the two are too deep: [(who, bone, point, other's bone, way out, px too deep)]; other None: the ground."""
    out = []
    ba, bb = cc.Boxes(pa), cc.Boxes(pb)
    if ba.overlaps(bb):
        for who, pts, into in (("a", pa, bb.near(ba)), ("b", pb, ba.near(bb))):
            worst = {}
            (x0, y0, z0), (x1, y1, z1) = into.lo, into.hi
            boxes = [(hn, cs, *l2, *h2) for hn, cs, l2, h2 in into.boxes]
            for bn, cs in [(b, c) for b, c, _ in pts]:
                if (max(p[0] for p in cs) < x0 or min(p[0] for p in cs) > x1 or max(p[1] for p in cs) < y0 or min(p[1] for p in cs) > y1
                        or max(p[2] for p in cs) < z0 or min(p[2] for p in cs) > z1):
                    continue
                for q in cc.with_edges(cs):
                    x, y, z = q
                    if not (x0 <= x <= x1 and y0 <= y <= y1 and z0 <= z <= z1):
                        continue
                    for hn, hs, a0, b0, c0, a1, b1, c1 in boxes:
                        if a0 <= x <= a1 and b0 <= y <= b1 and c0 <= z <= c1:
                            d, n = _face_out(q, hs)
                            d -= most(bn, hn)
                            if d > 0 and d > worst.get((bn, hn), (0.0,))[0]:
                                worst[(bn, hn)] = (d, q, n)
            out += [(who, bn, q, hn, n, d) for (bn, hn), (d, q, n) in worst.items()]
    for who, posed in (("a", pa), ("b", pb)):
        worst = {}
        for bn, cs, _ in posed:
            for q in cs:
                d = most_ground(who, bn) - q[1]
                if d > 0 and d > worst.get(bn, (0.0,))[0]:
                    worst[bn] = (d, q)
        out += [(who, bn, q, None, [0.0, 1.0, 0.0], d) for bn, (d, q) in worst.items()]
    return out


def ease_apart(actors, posed, hits, dofs):
    """One step of small turns that takes away the hits, sharing it out over the joints by how readily each gives.
    actors {"a": Actor, "b": Actor}; posed {"a": (pose, place), ...}; dofs [(who, bone, "r" or "p", ease)]; returns
    {(who, bone, "r"/"p"): [x, y, z]} to add."""
    hits = sorted(hits, key=lambda h: -h[5])[:16]
    cols = []
    for who, bone, kind, ease in dofs:
        act, (pose, place) = actors[who], posed[who]
        if kind == "p":
            f = act.facing(place)
            axes, piv = [[f[r][c] * act.size for r in range(3)] for c in range(3)], None
        else:
            piv = act.point(pose, place, bone)
            m0 = transpose(act.turned(pose, place, bone))
            r0 = pose.setdefault(bone, {}).setdefault("rotation", [0.0] * 3)
            axes = []
            for i in range(3):
                r0[i] += 1.0
                axes.append([2.0 * c for c in qlog(quat(mat_mul(act.turned(pose, place, bone), m0)))])
                r0[i] -= 1.0
        cols += [(who, bone, kind, ease, i, axes[i], piv) for i in range(3)]
    J = []
    for who, bn, q, hn, n, _ in hits:
        row = []
        for w, bone, kind, ease, i, ax, piv in cols:
            g = 0.0
            for sign, part, side in ((1.0, bn, who), (-1.0, hn, "b" if who == "a" else "a")):
                if part is None or side != w or bone not in actors[w].chain(part):
                    continue
                v = ax if kind == "p" else cross(ax, vsub(q, piv))
                g += sign * sum(a * b for a, b in zip(n, v))
            row.append(g)
        J.append(row)
    m = len(hits)
    A = [[sum(x * y * c[3] for x, y, c in zip(J[r], J[s], cols)) + (0.02 if r == s else 0.0) for s in range(m)] for r in range(m)]
    y = solve(A, [h[5] for h in hits])
    y = [max(0.0, v) for v in y]                                     # a touch only ever pushes
    out = {}
    for k, (who, bone, kind, ease, i, _, _) in enumerate(cols):
        v = ease * sum(J[r][k] * y[r] for r in range(m))
        out.setdefault((who, bone, kind), [0.0] * 3)[i] = clamp(v, -6.0, 6.0) if kind == "r" else clamp(v, -1.0, 1.0)
    return out


# --- how deep the two are in each other ---------------------------------------------------------------------------------
def _depth_job(job):
    k, pa, pb = job
    ba, bb = cc.Boxes(pa), cc.Boxes(pb)
    out = {}
    if ba.overlaps(bb):
        for tag, pts, into in (("a", cc.with_edges_all(pa), bb.near(ba)), ("b", cc.with_edges_all(pb), ba.near(bb))):
            for (bn, hit), d in into.deepest_named(pts).items():
                key = (bn, hit) if tag == "a" else (hit, bn)
                out[key] = max(out.get(key, 0.0), d)
    low = [min((min(p[1] for p in cs), bn) for bn, cs, _ in p_) for p_ in (pa, pb)]
    return k, out, low


def depths(frames, workers=8):
    """[(label, boxes of A, boxes of B)] -> {label: ({(A's bone, B's bone): px deep}, [lowest point of A, of B])}."""
    if len(frames) < 4:
        return {k: (d, lo) for k, d, lo in map(_depth_job, frames)}
    with Pool(min(workers, len(frames))) as pool:
        return {k: (d, lo) for k, d, lo in pool.map(_depth_job, frames)}


# --- pictures -----------------------------------------------------------------------------------------------------------
lab.VIEWS.setdefault("back", lab.View("OTHER SIDE", (1, 0, 0)))
lab.VIEWS.setdefault("three_b", lab.View("3/4 B", (0.75, -0.5, 0.75)))
lab.VIEWS.setdefault("three_c", lab.View("3/4 C", (-0.75, -0.5, -0.75)))
INK, PAPER, GROUND = (14, 14, 14), (246, 243, 236), (222, 214, 196)


def _cell(job):
    boxes, view, bounds, w, h, black, label = job
    cv = lab.Canvas(w, h)
    cv.rect(0, 0, w, h, PAPER)
    fr = lab.Frame(cv, (2, 2, w - 4, h - 4), lab.VIEWS[view], bounds)
    (lx, hx), (lz, hz) = [(min(p[i] for _, cs, _ in boxes for p in cs), max(p[i] for _, cs, _ in boxes for p in cs))
                          for i in (0, 2)]
    if view in ("side", "back", "front"):
        y = int(fr.px((0.0, 0.0, 0.0))[1])
        cv.rect(0, y, w, max(1, h - y), GROUND)
    else:
        for k in range(-160, 161, 16):                            # a line a block
            for a, b in (((k, 0, -160), (k, 0, 160)), ((-160, 0, k), (160, 0, k))):
                cv.line(fr.px(a), fr.px(b), GROUND, fr.cell)
        cv.depth = [1e9] * len(cv.depth)
    fr.boxes([(b, cs, dict.fromkeys(c, INK)) for b, cs, c in boxes] if black else boxes)
    if label and not black:
        cv.text(6, 5, label)
    return cv.color


def sheet(rows, path, views=("side", "three"), cols=6, cell=(400, 300), black=False, zoom=None, workers=14):
    """rows [(label, [(actor, pose, place), ...] or boxes)]: a picture of each from each view, in one frame that holds them
    all (zoom: a half-width in px round the middle of each picture instead, following the animals)."""
    seq = []
    for label, who in rows:
        seq.append((label, who if who and isinstance(who[0][0], str) else [b for a, p, q in who for b in a.boxes(p, q)]))
    w, h = cell
    jobs = []
    for v in views:
        view = lab.VIEWS[v]
        pr = [[view.project(p) for _, cs, _ in boxes for p in cs] for _, boxes in seq]
        for (label, boxes), pts in zip(seq, pr):
            src = pts if zoom else [p for q in pr for p in q]
            x0, x1, y0, y1 = (min(p[0] for p in src), max(p[0] for p in src), min(p[1] for p in src), max(p[1] for p in src))
            if zoom:
                cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
                x0, x1, y0, y1 = cx - zoom, cx + zoom, cy - zoom * h / w, cy + zoom * h / w
            jobs.append((boxes, v, ((x0 - 2, x1 + 2), (y0 - 3, y1 + 2)), w, h, black, f"{lab.VIEWS[v].title} {label}"))
    if len(jobs) < 3:
        cells = list(map(_cell, jobs))
    else:
        with Pool(min(workers, len(jobs))) as pool:
            cells = pool.map(_cell, jobs, chunksize=1)
    cols = min(cols, len(seq))
    per = (len(seq) + cols - 1) // cols
    cv = lab.Canvas(cols * w, per * h * len(views))
    cv.rect(0, 0, cv.width, cv.height, PAPER)
    for i, c in enumerate(cells):
        vi, k = divmod(i, len(seq))
        x, y = (k % cols) * w, (vi * per + k // cols) * h
        for r in range(h - 1):
            cv.color[(y + r) * cv.width + x:(y + r) * cv.width + x + w - 1] = c[r * w:r * w + w - 1]
    cv.save(str(path))
    return path


# --- the clips ----------------------------------------------------------------------------------------------------------
def stage_line(path, t):
    """A path as the game plays it: its value at each game tick, straight lines between (so a foot worked out against it stays
    where it was put in between the ticks too)."""
    k = math.floor(t * 20.0 + 1e-6)
    a, b, f = path(k / 20.0), path((k + 1) / 20.0), t * 20.0 - k
    return [x + (y - x) * f for x, y in zip(a, b)]


def bake(length, frames, path, rate=40):
    """A clip dict from frames (one pose every 1 / rate s) and its stage path."""
    bones, last = {}, {}
    for k, pose in enumerate(frames):
        key = f"{k / rate:.4f}".rstrip("0").rstrip(".") or "0"
        for b, chans in pose.items():
            for ch, v in chans.items():
                if ch == "rotation":
                    v = nearest_turn(v, last.get(b, [0.0] * 3))
                    last[b] = v
                bones.setdefault(b, {}).setdefault(ch, {})[key] = [round(x, 3) for x in v]
    for b, chans in bones.items():                                   # a channel some frames leave out: at rest there
        for ch, keys in chans.items():
            for k in range(len(frames)):
                key = f"{k / rate:.4f}".rstrip("0").rstrip(".") or "0"
                keys.setdefault(key, [1.0] * 3 if ch == "scale" else [0.0] * 3)
            bones[b][ch] = dict(sorted(keys.items(), key=lambda kv: float(kv[0])))
    return {"animation_length": round(length, 4), "bones": bones, "timeline": {"0.0": mk.stage_note(length, path)}}


def thin(clip, deg=0.05, px=0.006):
    """Leaves out the keys the game would draw anyway on its straight line between two others (within deg, px)."""
    for chans in clip["bones"].values():
        for ch, keys in chans.items():
            tol = deg if ch == "rotation" else px
            ks = [(float(k), k, v) for k, v in keys.items()]
            keep, i = [0], 0
            while i < len(ks) - 1:
                j = i + 1
                while j + 1 < len(ks) and j + 1 - i <= 24 and all(
                        abs(ks[m][2][c] - (ks[i][2][c] + (ks[j + 1][2][c] - ks[i][2][c]) * (ks[m][0] - ks[i][0]) / (ks[j + 1][0] - ks[i][0]))) <= tol
                        for m in range(i + 1, j + 1) for c in range(3)):
                    j += 1
                keep.append(j)
                i = j
            chans[ch] = {ks[k][1]: ks[k][2] for k in keep}
    return clip


def own_pace(actor, clip):
    """Says in the animal's body plan that this clip's feet and legs do as they like (a fight is no gait)."""
    f = ASSETS / f"body_plans/{actor.name}.json"
    raw = f.read_text(encoding="utf-8")
    plan = json.loads(raw)
    c, had = plan["checks"], False
    for k in ("feet_free", "tuck_ok"):
        if k in c and clip not in c[k]:
            c[k].append(clip)
            had = True
    if had:
        write_as(f, raw, plan)


def still_clip(actor, key, pose):
    """A clip that only holds this pose (dead prey as its duet left it), its root at rest."""
    f = ASSETS / f"animations/entity/{actor.name}.animation.json"
    raw = f.read_text(encoding="utf-8")
    data = json.loads(raw)
    bones = {b: {ch: {"0": [round(x, 3) for x in v]} for ch, v in chans.items() if any(abs(x - (ch == "scale")) > 5e-4 for x in v)}
             for b, chans in pose.items() if b != "root"}
    data["animations"][key] = {"animation_length": 1.0, "loop": "hold_on_last_frame", "bones": {b: c for b, c in bones.items() if c}}
    write_as(f, raw, data)


def write_duet(a, b, name, clip_a, clip_b, spec, about):
    """Puts both clips in the game's own animation files and the duet in A's body plan (then: tools/duets.py write). Only
    these keys are touched."""
    for actor, key, made in ((a, spec["clip_a"], clip_a), (b, spec["clip_b"], clip_b)):
        f = ASSETS / f"animations/entity/{actor.name}.animation.json"
        raw = f.read_text(encoding="utf-8")
        data = json.loads(raw)
        data["animations"][key] = made
        write_as(f, raw, data)
    own_pace(a, spec["clip_a"])
    own_pace(b, spec["clip_b"])
    f = ASSETS / f"body_plans/{a.name}.json"
    raw = f.read_text(encoding="utf-8")
    plan = json.loads(raw)
    duets = plan.setdefault("duets", {})
    duets["about"] = about
    duets[name] = spec
    write_as(f, raw, plan)


def write_as(f, raw, data):
    """The file written the way it was (its indent, its line ends), so the change is only what changed."""
    for kw in ({"indent": 1}, {"indent": 2}, {}, {"separators": (",", ":")}):
        for tail in ("\n", ""):
            if json.dumps(json.loads(raw), **kw) + tail == raw:
                f.write_text(json.dumps(data, **kw) + tail, encoding="utf-8", newline="\n")
                return
    from model_parts import animations  # noqa: F401  (the makers' own compact writer)
    raise SystemExit(f"{f.name}: written in a way this tool does not know")


def remembered(file, make):
    """make()'s answer, kept beside the maker's FIX_FILE till the code of the maker (file) or of this kit changes: every worker of a
    pool needs the key poses, and solving them takes seconds."""
    import hashlib
    import pickle
    sign = hashlib.md5(Path(file).read_bytes() + Path(__file__).read_bytes()).hexdigest()
    keep = HERE.parent / "run-film" / (Path(file).stem + ".pickle")   # (written and read by this tool alone)
    if keep.exists():
        try:
            was, got = pickle.loads(keep.read_bytes())
            if was == sign:
                return got
        except (EOFError, pickle.UnpicklingError):
            pass
    got = make()
    keep.parent.mkdir(exist_ok=True)
    keep.write_bytes(pickle.dumps((sign, got)))
    return got


# --- a whole duet, over many cores ------------------------------------------------------------------------------------------
# The maker is a module of this folder with A, B (Actors), LEN, NAME, SPEC, MID, STILL, FIX_FILE, story(t), most(p, q),
# most_ground(who, bone), DOFS, LEGS and Film(fix) with .at(t, more) -> ((pose, place), (pose, place)), .set_fix, .feet
# {"a": Feet, "b": Feet}, .scores {"a": Score, "b": Score}.
_FILMS = {}


def _film(maker):
    import importlib
    m = importlib.import_module(maker)
    if maker not in _FILMS:
        _FILMS[maker] = m.Film()
    return m, _FILMS[maker]


def _work(job):
    """(in a worker) at these times: "boxes" of both, how "deep" they are, or the "poses" themselves"""
    maker, fix, ts, what = job
    m, film = _film(maker)
    film.set_fix(fix)
    out = []
    for t in ts:
        a, b = film.at(t)
        if what == "poses":
            out.append((t, a, b))
        else:
            got = (t, m.A.boxes(*a), m.B.boxes(*b))
            out.append(got if what == "boxes" else _depth_job(got))
    return out


def over_time(maker, ts, fix=None, what="boxes", workers=16):
    n = min(workers, len(ts))
    with Pool(n) as pool:
        return sorted((f for p in pool.map(_work, [(maker, fix, ts[i::n], what) for i in range(n)]) for f in p), key=lambda f: f[0])


def _ease_one(job):
    maker, k, x, rounds = job
    m, film = _film(maker)
    film.fix = {}
    x = {a: list(v) for a, v in x.items()}
    left = 0.0
    for r in range(rounds + 1):
        a, b = film.at(k / 20.0, x)
        hits = touches(m.A.boxes(*a), m.B.boxes(*b), m.most, m.most_ground)
        left = max([h[5] for h in hits] or [0.0])
        if not hits or r == rounds:
            break
        t = m.story(k / 20.0)
        dofs = m.DOFS + [d for d in m.LEGS if film.feet[d[0]].down(t, film.feet[d[0]].a.leg_of[d[1]]) < 0.5]
        for key, v in ease_apart({"a": m.A, "b": m.B}, {"a": a, "b": b}, hits, dofs).items():
            x[key] = [p + q for p, q in zip(x.get(key, [0.0] * 3), v)]
    return k, x, left


def untangle(maker, rounds=3, workers=16, start=None):
    """Small turns, smooth in time, that take the two out of each other and out of the ground; kept in the maker's FIX_FILE."""
    m, _ = _film(maker)
    n = round(m.LEN * 20)
    x = {k: dict((start or {}).get(k, {})) for k in range(n + 1)}
    with Pool(workers) as pool:
        for r in range(rounds):
            left = {}
            for k, v, lf in pool.imap_unordered(_ease_one, [(maker, k, x[k], 3) for k in range(n + 1)], chunksize=2):
                x[k], left[k] = v, lf
            print(f"  round {r + 1}: still too deep in {sum(v > 0.05 for v in left.values())} of {n + 1} ticks, worst {max(left.values()):.2f} px over the aim")
            ker = (0.06, 0.24, 0.40, 0.24, 0.06) if r < rounds - 1 else (0.0, 0.15, 0.70, 0.15, 0.0)
            names = {q for v in x.values() for q in v}
            x = {k: {q: [0.0] * 3 if k in (0, n) else [sum(w * x[min(n, max(0, k + j - 2))].get(q, [0.0] * 3)[c] for j, w in enumerate(ker)) for c in range(3)]
                     for q in names} for k in range(n + 1)}
    m.FIX_FILE.parent.mkdir(exist_ok=True)
    m.FIX_FILE.write_text(json.dumps({k: {"|".join(q): v for q, v in f.items()} for k, f in x.items()}))


def load_fix(file):
    if not file.exists():
        return None
    return {int(k): {tuple(q.split("|")): v for q, v in f.items()} for k, f in json.loads(file.read_text()).items()}


def maker_main(maker, a):
    """What a maker's command line does: sheet A B N [views] [black] [raw] [zoom=] [cols=] [cell=WxH] [out=], deep, ease N [fresh], bake, reach."""
    m, film = _film(maker)                                          # (first here, alone: the workers then find the key poses remembered)
    fix = None if "raw" in a else load_fix(m.FIX_FILE)
    opt = {k: v for k, v in (x.split("=", 1) for x in a if "=" in x)}
    num = [float(v) for v in a[1:] if v.replace(".", "").isdigit()]
    if a[0] == "sheet":
        n = int(num[2])
        ts = [round(num[0] + (num[1] - num[0]) * k / max(1, n - 1), 4) for k in range(n)]
        sheet([(f"{t:.2f}", pa + pb) for t, pa, pb in over_time(maker, ts, fix)], opt.get("out", "duet_sheet.png"), views=[v for v in a if v in lab.VIEWS] or ["side", "three"],
              cols=int(opt.get("cols", 6)), cell=tuple(map(int, opt.get("cell", "320x240").split("x"))), black="black" in a, zoom=float(opt.get("zoom", 46)))
    elif a[0] == "deep":
        pairs, ground = {}, {}
        for k, d, low in over_time(maker, [round(k * 0.05, 4) for k in range(round(m.LEN * 20) + 1)], fix, "deep"):
            for x, v in d.items():
                if v > (1.2 if x[0] in m.SOFT or x[1] in m.SOFT else 1.0):
                    p = pairs.setdefault(x, [0, 0.0, k])
                    p[0] += 1
                    if v > p[1]:
                        p[1:] = [round(v, 1), k]
            for (v, b), who in zip(low, "ab"):
                if v < (-1.0 if any(w in b for w in ("paw", "hoof", "foot")) else -0.48):
                    g = ground.setdefault((who, b), [0, 0.0, k])
                    g[0] += 1
                    if v < g[1]:
                        g[1:] = [round(v, 1), k]
        print("in each other (ticks, worst px, when):", *sorted(pairs.items(), key=lambda i: -i[1][1])[:16], len(pairs), sep="\n  ")
        print("in the ground:", ground)
    elif a[0] == "ease":
        untangle(maker, int(num[0]) if num else 3, start=None if "fresh" in a else load_fix(m.FIX_FILE))
    elif a[0] == "bake":
        rate = 40
        got = over_time(maker, [k / rate for k in range(round(m.LEN * rate) + 1)], fix, "poses")
        clips = []
        for i, sc in ((1, film.scores["a"]), (2, film.scores["b"])):
            fr = [f[i][0] for f in got]
            for p in fr:
                p["root"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
            clips.append(thin(bake(m.LEN, fr, lambda t, sc=sc: [sc.path(m.story(t))[0] - m.MID[0], sc.path(m.story(t))[1] - m.MID[2], sc.path(m.story(t))[2]], rate)))
        still_clip(m.B, m.STILL, got[-1][2][0])
        write_duet(m.A, m.B, m.NAME, *clips, m.SPEC, "The lioness's hunts, both animals in one stage (docs/plans/lioness-hunts.md).")
    elif a[0] == "reach":
        film.set_fix(fix)
        by = {}
        for k in range(round(m.LEN * 20) + 1):
            film.at(k / 20.0)
        for t, tag, miss in film.notes:
            by.setdefault(tag, []).append((t, miss))
        for tag, v in by.items():
            print(tag, [x for x in v if x[1] > 1.0])


if __name__ == "__main__":
    A, B = Actor("lioness", 0.97), Actor("impala")
    out = sys.argv[1] if len(sys.argv) > 1 else "hunt_kit.png"
    p = clip_pose(A.anims, "ambush_freeze", 0.0)
    q = clip_pose(B.anims, "idle", 0.0)
    place = (30.0, 20.0, -50.0)
    r = copy_pose(p)
    r["body"] = {"position": [0.0, 8.0, 0.0], "rotation": [-55.0, 0.0, 0.0]}
    for tag in A.seg:
        at = A.to_stage(place, A.home[tag]) if tag[0] == "b" else B.point(q, (0, 0, 0), "chest", [2.0, 19.0, -5.0])
        print(tag, "miss", round(A.leg(r, place, tag, at, level=1.0 if tag[0] == "b" else 0.0), 2))
    n = copy_pose(r)
    print("jaw miss", A.reach(n, place, "carry", None, B.point(q, (0, 0, 0), "neck_mid"),
                              [("neck", "rotation", i, 1.0, 40.0) for i in range(3)] + [("head", "rotation", i, 1.0, 30.0) for i in range(2)]))
    print(sheet([("STAND", [(A, p, place), (B, q, (0, 0, 0))]), ("REAR", [(A, r, place), (B, q, (0, 0, 0))]),
                 ("JAW", [(A, n, place), (B, q, (0, 0, 0))])], out, views=("side", "three", "front")))
    print({k: v for k, v in depths([("n", A.boxes(n, place), B.boxes(q, (0, 0, 0)))]).items()})
