"""Soft joints: a spine bends at a joint like a hose instead of hinging two boxes (docs/plans/soft-spine.md, step 1).

A model's body is boxes on bones, and where two bones meet the boxes only overlap a little (the honey badger's chest,
waist and hips by 0.3 to 0.75 px), so a joint bent past about 10 degrees opens a notch in the outline: the body looks
cracked in two. At a joint named soft, the boxes of the two bones near it are cut into thin slices along the body, and
each slice's corners are moved by a blend of the two bones' turns, by how far they lie from the joint:

    d = (corner at rest - the joint's pivot) . the way from the joint into the child bone (the body's axis, z)
    the child's share w = smoothstep(-length, length, d); past the blend (|d| over the length) that is 0 or 1, the
    parent's wholly or the child's, whichever bone's box it is (so a long box reaching through a joint bends too)
    the corner placed on the parent, turned about the joint's pivot by w of the joint's own turn (and moved by w of
    its shift): no sag toward the joint, as blending the two bones' places would give

So a corner at the same rest place moves the same way whichever box it belongs to, and the two bones' boxes meet. The
model's file is not touched; at rest both turns are the same and nothing moves. The legs and anything else on the two
bones stay firm on their bone (keep the length short of them: the badger's 1.2 px leaves his legs' joints, 1.45 and
1.95 px off, wholly on the chest and hips).

The same rule is drawn by the shared offline viewer (tools/viewer_common.js, buildModel's opts.soft), used by the
checks (tools/badger_raid_poses.py's Badger) and drawn by the game (the framework's client/SoftMesh, since 2026-12-12), which
must match this file corner for corner: after a change here run python tools/soft_joints_game.py golden, change
SoftMesh the same way, and SoftMeshTest (./gradlew build) says whether they agree. Which joints are soft is the body plan's
"soft" (tools/body_plan.py), one place for the game and the tools.

    soft = SoftBody(geo_bones, {"chest": 1.2, "hips": 1.2})
    soft.quads(bone)              every face of the bone's boxes as quads of (rest point, weights), sliced near a joint
    soft.points(bone)             their corners and the boxes' middles, (rest point, weights)
    soft.riding(host, p)          the weights of a point that rides on the back without being of it (a mane, a crest: its
                                  own bone, its boxes over several of the back's): by where it stands along the body
    soft.place(p, weights, world) the posed point, world(b) -> (P_b, R_b) as a rig gives them: on one bone
                                  P_b + R_b (p - pivot_b); between two, the joint's turn taken part way
"""

import math

SLICE = 0.4   # the longest slice along the body (px): a 31 degree bend over 2.4 px is then about 6 straight pieces


def _sub(a, b):
    return [a[0] - b[0], a[1] - b[1], a[2] - b[2]]


def _dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def _mv(m, v):
    return [m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2], m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
            m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2]]


def _turn(r):
    """A box's own turn in file degrees (the viewer's setRot: x and z negated, the order Z, Y, X)."""
    def tx(a):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        return [[1, 0, 0], [0, c, -s], [0, s, c]]

    def ty(a):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        return [[c, 0, s], [0, 1, 0], [-s, 0, c]]

    def tz(a):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        return [[c, -s, 0], [s, c, 0], [0, 0, 1]]

    def mm(a, b):
        return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mm(mm(tz(-r[2]), ty(r[1])), tx(-r[0]))


def smoothstep(e0, e1, x):
    t = max(0.0, min(1.0, (x - e0) / (e1 - e0)))
    return t * t * (3.0 - 2.0 * t)


class Joint:
    def __init__(self, child, parent, pivot, way, length):
        self.child, self.parent, self.pivot, self.way, self.length = child, parent, pivot, way, length


class SoftBody:
    """The soft joints of one model (geo bones, {child bone: blend length px})."""

    def __init__(self, bones, joints, slice_px=SLICE):
        self.bones = {b["name"]: b for b in bones}
        self.slice = slice_px
        self.joints = []
        for child, length in joints.items():
            b = self.bones[child]
            cubes = b.get("cubes", [])
            mid = sum(c["origin"][2] + c["size"][2] / 2 for c in cubes) / max(1, len(cubes))
            way = [0.0, 0.0, -1.0 if mid < b["pivot"][2] else 1.0]   # along the body (z), from the joint into the child
            self.joints.append(Joint(child, b["parent"], list(b["pivot"]), way, float(length)))
        self.soft = {j.child for j in self.joints} | {j.parent for j in self.joints}

    def weights(self, bone, p):
        """A rest point of the bone's boxes: [(bone, share)]."""
        for j in self.joints:
            if bone in (j.child, j.parent):
                d = _dot(_sub(p, j.pivot), j.way)
                if d < j.length if bone == j.child else d > -j.length:
                    w = smoothstep(-j.length, j.length, d)
                    return [(b, s) for b, s in ((j.child, w), (j.parent, 1.0 - w)) if s > 1e-9]
        return [(bone, 1.0)]

    def riding(self, host, p):
        """The weights of a rest point over the back that hangs on the bone host: the back's own at that place along the body,
        however many joints from host (so a crest over a joint bends as the back under it does)."""
        for _ in range(len(self.joints) + 1):
            for j in self.joints:                          # out past a joint, into the child
                if j.parent == host and _dot(_sub(p, j.pivot), j.way) >= j.length:
                    host = j.child
                    break
            else:
                w = self.weights(host, p)
                if len(w) > 1 or w[0][0] == host:
                    return w
                host = w[0][0]
        return [(host, 1.0)]

    def tufts(self, bone, host):
        """A bone that rides on host: each of its boxes as (its eight rest corners, the weights all of it goes by: those of the
        middle of its foot)."""
        for c in self.bones[bone].get("cubes", []):
            at, _, _ = self._box(bone, c)
            yield [at([i, j, k]) for i in (0, 1) for j in (0, 1) for k in (0, 1)], self.riding(host, at([.5, 0, .5]))

    def place_riding(self, bone, host, p, weights, world):
        """A rest point of a riding bone posed: first where its own bone puts it on the host, then as the back there goes."""
        (Pb, Rb), (Ph, Rh) = world(bone), world(host)
        q = [Pb[i] + v - Ph[i] for i, v in enumerate(_mv(Rb, _sub(p, self.bones[bone]["pivot"])))]
        on = [a + b for a, b in zip(self.bones[host]["pivot"], _mv([list(r) for r in zip(*Rh)], q))]
        return self.place(on, weights, world)

    def near(self, bone, corners):
        """Whether a box with these rest corners reaches into a joint's blend."""
        for j in self.joints:
            if bone in (j.child, j.parent):
                ds = [_dot(_sub(q, j.pivot), j.way) for q in corners]
                if min(ds) < j.length and max(ds) > -j.length:
                    return True
        return False

    def _box(self, bone, c):
        """A box as (a rest point of local u in [0,1]^3, which local axis is sliced, how many slices)."""
        o, s = c["origin"], c["size"]
        r = c.get("rotation")
        R = _turn(r) if r and any(abs(v) > 1e-6 for v in r) else None
        cp = c.get("pivot", [0.0, 0.0, 0.0])

        def at(u):
            q = [o[0] + s[0] * u[0], o[1] + s[1] * u[1], o[2] + s[2] * u[2]]
            return [a + b for a, b in zip(_mv(R, _sub(q, cp)), cp)] if R else q
        corners = [at([i, j, k]) for i in (0, 1) for j in (0, 1) for k in (0, 1)]
        if bone not in self.soft or not self.near(bone, corners):
            return at, 2, 1
        way = [0.0, 0.0, 1.0]   # the box's own axis that lies most along the body
        axes = [_mv(R, e) if R else e for e in ([1, 0, 0], [0, 1, 0], [0, 0, 1])]
        k = max(range(3), key=lambda i: abs(_dot(axes[i], way)) * (1.0 if s[i] > 1e-6 else 0.0))
        return at, k, max(1, math.ceil(s[k] / self.slice - 1e-9))

    def quads(self, bone):
        """Every face of the bone's boxes as quads [(rest point, weights)] x 4, sliced along the body near a joint."""
        out = []
        for c in self.bones[bone].get("cubes", []):
            at, k, n = self._box(bone, c)
            a, b = [i for i in range(3) if i != k]
            ts = [i / n for i in range(n + 1)]

            def u(va, vb, vk):
                v = [0.0, 0.0, 0.0]
                v[a], v[b], v[k] = va, vb, vk
                return v
            faces = []
            for fa, fb in ((0, None), (1, None), (None, 0), (None, 1)):   # the four sides along k, sliced
                for t0, t1 in zip(ts, ts[1:]):
                    if fb is None:
                        faces.append([u(fa, 0, t0), u(fa, 1, t0), u(fa, 1, t1), u(fa, 0, t1)])
                    else:
                        faces.append([u(0, fb, t0), u(1, fb, t0), u(1, fb, t1), u(0, fb, t1)])
            for fk in (0, 1):   # the two ends
                faces.append([u(0, 0, fk), u(1, 0, fk), u(1, 1, fk), u(0, 1, fk)])
            for f in faces:
                q = [at(v) for v in f]
                out.append([(p, self.weights(bone, p)) for p in q])
        return out

    def points(self, bone, steps=(0, 1)):
        """The corners of the bone's boxes (with each slice's corners within a joint's blend, and steps across the
        other sides) and their middles: [(rest point, weights)]."""
        out = []
        for c in self.bones[bone].get("cubes", []):
            at, k, n = self._box(bone, c)
            ks = sorted({i / n for i in range(n + 1)} | set(steps))
            others = [i for i in range(3) if i != k]
            for va in steps:
                for vb in steps:
                    for vk in ks:
                        v = [0.0, 0.0, 0.0]
                        v[others[0]], v[others[1]], v[k] = va, vb, vk
                        if not (va in (0, 1) or vb in (0, 1) or vk in (0, 1) or n > 1):
                            continue
                        p = at(v)
                        w = self.weights(bone, p)
                        if vk in (0, 1) or len(w) > 1:   # a slice's corners only where it bends (straight elsewhere)
                            out.append((p, w))
            p = at([0.5, 0.5, 0.5])
            out.append((p, self.weights(bone, p)))
        return out

    def place(self, p, weights, world):
        """A rest point posed: world(bone) -> (the bone's pivot posed, its turn), as a rig's bone_world gives them.
        Between two bones the joint's own turn is taken part way (the child's share of it, about its pivot) on the
        parent: blending the two places instead would sag the bend's corners toward the joint (3.3 px from it, 0.12 px
        at 31 degrees, a crease on the bend's inside)."""
        if len(weights) == 1:
            b = weights[0][0]
            P, R = world(b)
            return [P[i] + q for i, q in enumerate(_mv(R, _sub(p, self.bones[b]["pivot"])))]
        (c, w), (pa, _) = weights
        Pc, Rc = world(c)
        Pp, Rp = world(pa)
        Rpt = [list(r) for r in zip(*Rp)]
        rel = [[sum(Rpt[i][k] * Rc[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
        rest = _sub(self.bones[c]["pivot"], self.bones[pa]["pivot"])
        now = _mv(Rpt, _sub(Pc, Pp))                       # the child's pivot against the parent, as posed
        cos = max(-1.0, min(1.0, (rel[0][0] + rel[1][1] + rel[2][2] - 1.0) / 2.0))
        ang = math.acos(cos)
        v = _sub(p, self.bones[c]["pivot"])
        if ang > 1e-9:
            ax = [rel[2][1] - rel[1][2], rel[0][2] - rel[2][0], rel[1][0] - rel[0][1]]
            n = math.sqrt(_dot(ax, ax))
            if n < 1e-12:   # a half turn: no clean way between, the child's own place
                return [Pc[i] + q for i, q in enumerate(_mv(Rc, v))]
            ax = [x / n for x in ax]
            a = w * ang
            ca, sa = math.cos(a), math.sin(a)
            k = _dot(ax, v)
            cr = [ax[1] * v[2] - ax[2] * v[1], ax[2] * v[0] - ax[0] * v[2], ax[0] * v[1] - ax[1] * v[0]]
            v = [v[i] * ca + cr[i] * sa + ax[i] * k * (1.0 - ca) for i in range(3)]   # Rodrigues' turn
        q = [rest[i] + w * (now[i] - rest[i]) + v[i] for i in range(3)]
        return [Pp[i] + x for i, x in enumerate(_mv(Rp, q))]
