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
        else:
            import impala_anims
            import warthog_anims
            self.rig = (impala_anims.ImpalaRig if name == "impala" else warthog_anims.WarthogRig)(self.bones)
            self.seg = {t: self.rig.legs[t]["names"] for t in self.rig.legs}
        self.home = {t: self.piv[s[-1]] for t, s in self.seg.items()}      # each foot joint's place at rest (model px)
        self.trunk = {t: self.parent[s[0]] for t, s in self.seg.items()}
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
        add(pose, "body" if self.cat else "waist", position=d)      # (its parents never turn, so this shift is the stage's)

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
                self.rig.solve_leg(q, tag, want, upper_rx=upper)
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
                    v = near_deg(v, last.get(b, v))
                    last[b] = v
                bones.setdefault(b, {}).setdefault(ch, {})[key] = [round(x, 3) for x in v]
    for b, chans in bones.items():                                   # a channel some frames leave out: at rest there
        for ch, keys in chans.items():
            for k in range(len(frames)):
                key = f"{k / rate:.4f}".rstrip("0").rstrip(".") or "0"
                keys.setdefault(key, [1.0] * 3 if ch == "scale" else [0.0] * 3)
            bones[b][ch] = dict(sorted(keys.items(), key=lambda kv: float(kv[0])))
    return {"animation_length": round(length, 4), "bones": bones, "timeline": {"0.0": mk.stage_note(length, path)}}


def write_duet(a, b, name, clip_a, clip_b, spec, about):
    """Puts both clips in the game's own animation files and the duet in A's body plan (then: tools/duets.py write). Only
    these keys are touched."""
    for actor, key, made in ((a, spec["clip_a"], clip_a), (b, spec["clip_b"], clip_b)):
        f = ASSETS / f"animations/entity/{actor.name}.animation.json"
        raw = f.read_text(encoding="utf-8")
        data = json.loads(raw)
        data["animations"][key] = made
        write_as(f, raw, data)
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
