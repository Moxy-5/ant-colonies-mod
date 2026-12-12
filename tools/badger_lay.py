"""Lays the badger's ready-made climbing clips on the surveyed trees (the honey badger's hive raid, step 2; the plan:
docs/plans/honey-badger-hive-raid.md, "Laid on real trees").

The clips are made once on a plain standard tree (tools/badger_clips.py), with the life in them (badger_life.py: his
back, head and tail moving with his paws); what the body fit bends here comes on top of that. A real tree's way up is found as the climb
tool finds it (badger_climb.Way: his own way from the survey's start to its end, over an edge only where the over key
pose fits): up a trunk face, over the edge and along the top of a limb, or (a face-only tree) up the bark all the way to
beside the comb. The whole climb is laid on a standard tree sized to match (as many hitches as the real face is tall, as
many limb steps as its top is long), then laid on the real tree grips first, body after:

1. The bend, the guide. Both trees' ways are lines laid the same way (badger_climb.Rail: smoothed, kept clear for his
   body). A point is moved from the standard tree to the real one by keeping where it lies against its line (how far
   along it, scaled between marks so a hitch keeps its length, and how far across, out and ahead of it). His body's
   bent frame is only where the paws are looked for from; it is not where he ends up.
2. The grips. Each hold of each paw (a stretch of ticks it holds still in the clip) gets one grip on the real wood,
   looked for round where the clip's stride puts the paw against his body: each spot is dropped onto the wood along the
   way out of the wood under it in the clip, the paw seated flat on the quarter's face it lands on (or laid along the
   clip's wood across an edge), lifted till no pad is in the wood; each is scored by how far his leg is past the
   checks' lines through the hold, how far it moved and how far it was lifted. Where nothing near holds, a wider ring.
3. His body after (docs/plans/soft-spine.md, steps 2 and 3). His body against the bent frame is three smooth curves
   through the whole climb (his waist's turn and shift, his chest's and hips' bends at their soft joints), fitted at
   once to his four paws: a holding paw pulls toward its grip, a swinging paw toward its place eased from its last
   grip to its next against his body, each sole turns him a little square to its wood; then his body's points in the
   wood are pushed out and a leg stretched too far pulled in, in the same solve. No tick is fitted on its own, so none
   jolts. Grips and body are found three rounds over, each round's grips looked for from the last round's body; then
   the grips last: each grip his finished body's leg cannot reach through its hold, or that puts his paw inside
   himself, is looked for again every half px round it, one that reaches and stays out of him taken; his body is not
   moved after.
4. The swings and the tail. A paw between two holds swings as the clip swings it, the difference between its grips
   eased in, out round his side only as far as the wood beside him leaves room, lifted along its wood where it must
   be; his tail is lifted toward his back where the clip's tail would go into the real wood, eased a few degrees a
   tick. His legs are solved to reach his paws, each knee and elbow bending the way it bent in the clip.

Every tick is then checked on the real tree with the clips' own checks (and a swinging paw in the wood). The page
("The Badger Climbs Real Trees") shows each tree's whole climb: up, along the limb or the bark to where his way ends
beside the comb, a pause, back and down.

Usage (5 to 15 minutes a tree; --jobs=n lays n trees at once):
  python tools/badger_lay.py [out.html] [--trees=7,0,...] [--jobs=8]
"""

import base64
import json
import math
import re
import sys
import time
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import badger_clips as K  # noqa: E402
import badger_climb as C  # noqa: E402
from badger_clips import (P, PX, LEGS, TAGS, UP, vadd, vsub, sc, dot, cross, mat_mul, mat_vec, transpose,  # noqa: E402
                          smoothstep, vlen)
from badger_climb import lerp, lerpv  # noqa: E402
from model_parts import euler, from_axes, rot  # noqa: E402

OUT = ROOT / "references" / "badger_lay.html"
LEAD = 1.25    # the flat ground before the face both lines start on (blocks): he stands there and lands there
AHEAD = 0.6    # how far ahead of his middle his front paws reach on the limb (blocks): his walk ends this short
PAUSE = 20     # ticks at the end of the walk (the raid's own clips will go there)
REACH_PX = 3   # how far across the wood a holding paw may be moved to find firm wood (px): about a third of a paw
TREES = [7, 0, 1, 3, 4, 5, 6, 11]   # the surveyed trees laid (indexes; the page calls them 8, 1, 2, 4, 5, 6, 7, 12)


# --- the two lines ----------------------------------------------------------------------------------------------------
class Line:
    """A way's rail as a line to bend along: at arc length s its point and its frame's columns (across, out, along)."""

    def __init__(self, rail):
        self.rail, self.length = rail, rail.length

    def at(self, s):
        p, n, t = self.rail.at(s)
        return p, from_axes(cross(t, n), n, t)

    def locate(self, p):
        """The arc length of the line's point nearest p."""
        pts, ss = self.rail.pts, self.rail.s
        d2 = lambda q: (q[0] - p[0]) ** 2 + (q[1] - p[1]) ** 2 + (q[2] - p[2]) ** 2
        i = min(range(0, len(pts), 8), key=lambda j: d2(pts[j]))
        i = min(range(max(0, i - 8), min(len(pts), i + 9)), key=lambda j: d2(pts[j]))
        best = (d2(pts[i]), ss[i])
        for j in (i - 1, i):
            if 0 <= j < len(pts) - 1:
                ab = vsub(pts[j + 1], pts[j])
                L2 = dot(ab, ab)
                if L2 < 1e-12:
                    continue
                u = max(0.0, min(1.0, dot(vsub(p, pts[j]), ab) / L2))
                q = vadd(pts[j], sc(ab, u))
                if d2(q) < best[0]:
                    best = (d2(q), ss[j] + u * (ss[j + 1] - ss[j]))
        return best[1]


class Bend:
    """Moves points and turns from the standard tree onto the real one (rule 1 at the top). marks: [(s on the
    standard line, s on the real line)], in order: between two marks the length is scaled, outside them kept."""

    def __init__(self, std, real, marks):
        self.std, self.real, self.marks = std, real, marks

    def s(self, s0):
        m = self.marks
        if s0 <= m[0][0]:
            return m[0][1] + s0 - m[0][0]
        for (a0, a1), (b0, b1) in zip(m, m[1:]):
            if s0 <= b0:
                return a1 + (s0 - a0) * (b1 - a1) / (b0 - a0)
        return m[-1][1] + s0 - m[-1][0]

    def put(self, p):
        """p moved onto the real tree, and the turn that moves a direction at p there."""
        s0 = self.std.locate(p)
        q0, A = self.std.at(s0)
        c = mat_vec(transpose(A), vsub(p, q0))
        q1, B = self.real.at(self.s(s0))
        return vadd(q1, mat_vec(B, c)), mat_mul(B, transpose(A))


def std_line(tree, gaits, H2, limb_to=None):
    """The standard tree's line, laid as a real tree's is: the flat ground before the west face (as Rail's lead lays
    it out from the way's last quarter on the ground, at the face's foot), up the face's middle at the quarters'
    middles, then (limb_to blocks) up the limb's top."""
    pts = []
    for j in range(8, 0, -1):
        d = (LEAD + 0.5) * j / 8
        if d <= LEAD:
            pts.append(([-1.125 - d, 0.0, 0.0], list(UP)))
    pts.append(([-1.125, 0.0, 0.0], list(UP)))
    y = 0.375
    while y < H2:
        pts.append(([-1.0, y, 0.0], [-1.0, 0.0, 0.0]))
        y += 0.25
    if limb_to:
        e, d, n = K.edge(H2)
        s = 0.125
        while s < limb_to:
            pts.append((vadd(e, sc(d, s)), n))
            s += 0.25
    return Line(C.Rail(tree, pts, lead=0, tube=gaits.tube))


def real_way(tree, gaits):
    """A surveyed tree's way for the clips: (its line, the foot's point, the edge's point, a word on its shape) or
    (None, ..., why not). The way must start at the foot of a face on flat ground and go up it; then either over one
    edge and along a limb's top at least two blocks (the climb ends where the way leaves that top: onto a limb's side,
    a fork), or (the edge None) up the bark all the way to beside the comb (raid B's tree)."""
    if not tree.t.get("roomy"):
        return None, None, None, "the survey found no way up it"
    path = tree.t["roomy"]["path"]
    way = C.Way(tree, path[0], path[-1], fit=lambda q, f: gaits.over_at(tree, q, f))
    if not way.nodes:
        return None, None, None, "no way up"
    nodes, pts = way.nodes, way.points()
    k = next((i for i, (q, f) in enumerate(nodes) if not (f == "up" and way.on_ground(q))), 0)
    if not way.overs:   # clinging to the bark all the way up, to beside the comb
        if any(f == "up" for q, f in nodes[k:]):
            return None, None, None, "a ledge on the way up the bark"
        if k == 0 or not way.on_ground(nodes[k - 1][0]):
            return None, None, None, "his way does not start on the ground at the face's foot"
        rail = C.Rail(tree, pts[k - 1:], lead=LEAD, tube=gaits.tube)
        if rail.at(0.0)[1][1] < 0.7:
            return None, None, None, "no flat ground at the face's foot"
        turns = sum(1 for (q, f), (q2, f2) in zip(nodes[k:], nodes[k + 1:]) if f2 != f)
        return Line(rail), pts[k][0], None, "%d quarters up the bark to beside the comb%s" % (
            len(nodes) - k, ", round %d corner%s" % (turns, "s" if turns > 1 else "") if turns else "")
    i, fit = way.overs[0]
    if any(f == "up" for q, f in nodes[k:i + 1]):
        return None, None, None, "a ledge on the way up the face"
    j = i + 1
    while j < len(nodes) and nodes[j][1] == "up":
        j += 1
    if j - (i + 1) < 8:
        return None, None, None, "a root ledge at the foot (the top over its edge is under two blocks long)"
    if k == 0 or not way.on_ground(nodes[k - 1][0]):
        return None, None, None, "his way does not start on the ground at the face's foot"
    rail = C.Rail(tree, pts[k - 1:j], lead=LEAD, tube=gaits.tube)
    if rail.at(0.0)[1][1] < 0.7:
        return None, None, None, "no flat ground at the face's foot"
    return Line(rail), pts[k][0], fit["edge"], "%d quarters up the face, %d along the top" % (i + 1 - k, j - i - 1)


# --- rule 2: grips first, body after ----------------------------------------------------------------------------------
TILT = 50.0       # a quarter's face a paw may grip: within this of the wood under it in the clip (degrees)
W_SWING = 0.25    # a swinging paw's pull on his body at the middle of its swing (a holding paw pulls 1)
KEEP_TURN = 0.02  # how hard his body keeps the bend's turn against what the paws ask (blocks squared, as Horn's sum)
W_SOLE = 0.03     # how hard each paw's sole turns his body square to the wood it grips (the same measure)
STRETCH = 0.95    # a leg reaching past this much of its length pulls his body harder (the solver stops at 0.985)
ROUNDS = 3        # grips, then his body, this many times (each round's grips are looked for from the last body)
# his body first, as smooth curves through the whole climb (docs/plans/soft-spine.md, steps 2 and 3; my picks)
KNOT = 8          # ticks between his curves' knots (a hitch up the trunk takes about 16, a limb step about 14)
W_BEND = 0.05     # how hard his chest and hips keep in line with his waist (as KEEP_TURN: per radian squared)
BEND_MAX = 25.0   # the most his chest or hips bends against his waist on top of the clip's own bend (degrees)
W_KEEP = 4.0      # how hard his body is kept out of the wood and each holding leg within its reach (as four paws pull)
WOOD_AIM = 0.1    # his body pushed out of the wood till no deeper than this (px; the check allows 0.3, legs' lower 0.5)
KEEP_PTS = 16     # points each of his bones is kept out of the wood by, spread over its cubes (for speed)
KEEP_BONES = {"waist": None, "chest": "front", "neck": "front", "head": "front", "jaw": "front",
              "leg_fl_upper": "front", "leg_fr_upper": "front", "hips": "hind", "tail_1": "hind",
              "leg_hl_upper": "hind", "leg_hr_upper": "hind"}   # his bones kept out of the wood, and the half each is in
BODY_ROUNDS = 4   # his curves solved (his waist, then his chest's and hips' bends, twice), then what is still in the
                  # wood or past reach looked for again, this many times
HALVES = {"front": ("fl", "fr"), "hind": ("hl", "hr")}
JOINT = {"front": "chest", "hind": "hips"}
TAIL_RATE = 4.0   # his tail lifts off the wood or settles back at most this many degrees a tick
RING = [(0.0, 0.0)] + [(r * math.cos(k * math.pi / 4), r * math.sin(k * math.pi / 4))
                       for r in (1.5, REACH_PX) for k in range(8)]   # where round the stride's spot a grip is tried, px
WIDE_RING = [(r * math.cos(k * math.pi / 4), r * math.sin(k * math.pi / 4)) for r in (4.5, 6.0) for k in range(8)]
FINE = [(x * 0.5, y * 0.5) for x in range(-8, 9) for y in range(-8, 9) if x * x + y * y <= 64]   # grips last: every
                  # half px out to 4 px round a spot (docs/plans/soft-spine.md, "grips last")
SOLVER_REACH = 0.985   # a leg reaches this much of its length at most (badger_clips' leg solver); past it a paw misses
EYE = [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]


def minrot(a, b):
    """The least turn taking way a to way b (both units)."""
    c = cross(a, b)
    s = vlen(c)
    if s < 1e-9:
        return [list(r) for r in EYE]
    return K.euler_axis(c, math.degrees(math.atan2(s, dot(a, b))))


def eig_sym(A):
    """A small symmetric matrix's eigenvalues and eigenvectors (the columns of V), by Jacobi's turns."""
    n = len(A)
    A = [list(r) for r in A]
    V = [[1.0 if i == j else 0.0 for j in range(n)] for i in range(n)]
    for _ in range(60):
        if sum(A[i][j] ** 2 for i in range(n) for j in range(i + 1, n)) < 1e-26:
            break
        for p in range(n):
            for q in range(p + 1, n):
                if abs(A[p][q]) < 1e-30:
                    continue
                th = (A[q][q] - A[p][p]) / (2.0 * A[p][q])
                t = (1.0 if th >= 0 else -1.0) / (abs(th) + math.sqrt(th * th + 1.0))
                c = 1.0 / math.sqrt(t * t + 1.0)
                s = t * c
                for k in range(n):
                    akp, akq = A[k][p], A[k][q]
                    A[k][p], A[k][q] = c * akp - s * akq, s * akp + c * akq
                for k in range(n):
                    apk, aqk = A[p][k], A[q][k]
                    A[p][k], A[q][k] = c * apk - s * aqk, s * apk + c * aqk
                for k in range(n):
                    vkp, vkq = V[k][p], V[k][q]
                    V[k][p], V[k][q] = c * vkp - s * vkq, s * vkp + c * vkq
    return [A[i][i] for i in range(n)], V


def fit_rigid(src, tgt, w, keep=0.0, ways=()):
    """The turn R and shift that best carry the points src onto tgt (weights w; least squares, Horn's quaternion way),
    pulled toward no turn by keep and turning each way a of ways [(a, b, weight)] toward its b: (R, shift), a point p
    going to R p + shift."""
    W = sum(w)
    ca = [sum(wi * p[k] for wi, p in zip(w, src)) / W for k in range(3)]
    cb = [sum(wi * p[k] for wi, p in zip(w, tgt)) / W for k in range(3)]
    S = [[keep if i == j else 0.0 for j in range(3)] for i in range(3)]
    for wi, a, b in [(wi, vsub(a, ca), vsub(b, cb)) for wi, a, b in zip(w, src, tgt)] + [(wi, a, b) for a, b, wi in ways]:
        for i in range(3):
            for j in range(3):
                S[i][j] += wi * a[i] * b[j]
    (xx, xy, xz), (yx, yy, yz), (zx, zy, zz) = S
    N = [[xx + yy + zz, yz - zy, zx - xz, xy - yx],
         [yz - zy, xx - yy - zz, xy + yx, zx + xz],
         [zx - xz, xy + yx, -xx + yy - zz, yz + zy],
         [xy - yx, zx + xz, yz + zy, -xx - yy + zz]]
    vals, V = eig_sym(N)
    k = max(range(4), key=lambda i: vals[i])
    R = C.quat_mat([V[i][k] for i in range(4)])
    return R, vsub(cb, mat_vec(R, ca))


def turned(F, R, shift):
    """Frame F carried by the turn R and shift."""
    return P.Frame(vadd(mat_vec(R, F.at), shift), *[list(c) for c in zip(*mat_mul(R, F.m))])


def cap_turn(D, most):
    """A turn D cut back to at most most degrees about its own axis: (the turn, its degrees before the cut)."""
    c = max(-1.0, min(1.0, (D[0][0] + D[1][1] + D[2][2] - 1.0) / 2.0))
    deg = math.degrees(math.acos(c))
    if deg <= most:
        return D, deg
    return K.euler_axis([D[2][1] - D[1][2], D[0][2] - D[2][0], D[1][0] - D[0][1]], most), deg


def angle_of(M):
    """A turn's angle, degrees."""
    return math.degrees(math.acos(max(-1.0, min(1.0, (M[0][0] + M[1][1] + M[2][2] - 1.0) / 2.0))))


def rot_vec(M):
    """A turn as its axis times its angle (radians)."""
    a = math.radians(angle_of(M))
    w = [M[2][1] - M[1][2], M[0][2] - M[2][0], M[1][0] - M[0][1]]
    s = vlen(w)
    return [0.0, 0.0, 0.0] if s < 1e-12 else sc(w, a / s)


def turn_of(w):
    """The turn about axis w by its length (radians)."""
    a = vlen(w)
    return [list(r) for r in EYE] if a < 1e-12 else K.euler_axis(w, math.degrees(a))


def add_point(h, g, v, e, w, turn_only=False):
    """Into a tick's sums (h, g; least squares): a place v that a small turn x[:3] (and a shift x[3:]) should carry by e,
    weight w: v + x[:3] cross v (+ x[3:]) = v + e."""
    vv = dot(v, v)
    for a in range(3):
        for b in range(3):
            h[a][b] += w * ((vv if a == b else 0.0) - v[a] * v[b])
    c = cross(v, e)
    for a in range(3):
        g[a] += w * c[a]
    if turn_only:
        return
    sk = [[0.0, -v[2], v[1]], [v[2], 0.0, -v[0]], [-v[1], v[0], 0.0]]   # v cross
    for a in range(3):
        for b in range(3):
            h[a][3 + b] += w * sk[a][b]
            h[3 + a][b] -= w * sk[a][b]
        h[3 + a][3 + a] += w
        g[3 + a] += w * e[a]


def add_way(h, g, u, e, w):
    """Into a tick's sums: a way u that a small turn x[:3] should carry by e, weight w (a sole)."""
    add_point(h, g, u, e, w, turn_only=True)


def way_out(tree, p):
    """How deep p lies in the wood or comb (px, 0 outside) and the way out (the shortest of the six)."""
    if not tree.solid(p, True):
        return 0.0, None
    best, way = 4.0, None
    for d in ([1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]):
        for k in range(1, 65):
            if k / 16 >= best:
                break
            if not tree.solid(vadd(p, sc(d, k / 256)), True):
                best, way = k / 16, d
                break
    return best, way


def curve_at(i):
    """Tick i on a curve with a knot every KNOT ticks (a cubic B-spline): its first control point, the four weights."""
    u = i / KNOT
    k = int(u)
    f = u - k
    return k, [(1 - f) ** 3 / 6, (3 * f ** 3 - 6 * f * f + 4) / 6, (-3 * f ** 3 + 3 * f * f + 3 * f + 1) / 6, f ** 3 / 6]


def solve_curve(n, dof, H, G, bend=1e-5):
    """The curve (dof numbers a tick, a knot every KNOT ticks) that best meets each tick's sums (least squares: tick i
    asks x_i' H_i x_i - 2 G_i' x_i least), its control points kept from bending sharply where no tick asks (a small
    sum of their second differences, bend); solved as one banded system. Each tick's x."""
    m = (n - 1) // KNOT + 4
    N, hb = m * dof, 4 * dof - 1
    A = [[0.0] * (hb + 1) for _ in range(N)]
    rhs = [0.0] * N
    for i in range(n):
        k, bs = curve_at(i)
        h, g = H[i], G[i]
        for a in range(4):
            ra = (k + a) * dof
            for d in range(dof):
                rhs[ra + d] += bs[a] * g[d]
            for c in range(a, 4):
                rc, wac = (k + c) * dof, bs[a] * bs[c]
                for d in range(dof):
                    row, hd = A[ra + d], h[d]
                    off = rc - ra - d
                    for e in range(dof if c > a else dof):
                        if c > a or e >= d:
                            row[off + e] += wac * hd[e]
    for j in range(1, m - 1):   # second differences of the control points
        for d in range(dof):
            idx = [(j - 1) * dof + d, j * dof + d, (j + 1) * dof + d]
            for x, cx in zip(idx, (1.0, -2.0, 1.0)):
                for y, cy in zip(idx, (1.0, -2.0, 1.0)):
                    if y >= x:
                        A[x][y - x] += bend * cx * cy
    for r in range(N):
        A[r][0] += 1e-9
    for r in range(N):   # banded Cholesky, in place: A = U' U
        row = A[r]
        dg = math.sqrt(max(row[0], 1e-15))
        row[0] = dg
        for j in range(1, hb + 1):
            row[j] /= dg
        for j in range(1, hb + 1):
            if r + j >= N:
                break
            v = row[j]
            if v == 0.0:
                continue
            tgt = A[r + j]
            for l in range(j, hb + 1):
                tgt[l - j] -= v * row[l]
    y = rhs
    for r in range(N):
        y[r] /= A[r][0]
        yr = y[r]
        row = A[r]
        for j in range(1, min(hb, N - 1 - r) + 1):
            y[r + j] -= row[j] * yr
    for r in range(N - 1, -1, -1):
        row = A[r]
        sm = y[r]
        for j in range(1, min(hb, N - 1 - r) + 1):
            sm -= row[j] * y[r + j]
        y[r] = sm / row[0]
    out = []
    for i in range(n):
        k, bs = curve_at(i)
        out.append([sum(bs[a] * y[(k + a) * dof + d] for a in range(4)) for d in range(dof)])
    return out


def holds_of(ticks, tag):
    """Each hold of a paw: (its first tick, its last tick)."""
    out, start = [], None
    for i, tk in enumerate(ticks):
        h = tk["paws"][tag]["holds"]
        if h and start is None:
            start = i
        if not h and start is not None:
            out.append((start, i - 1))
            start = None
    if start is not None:
        out.append((start, len(ticks) - 1))
    return out


class Layer:
    """The standard climb's ticks laid on a real tree, grips first and body after (the top's rule 2)."""

    def __init__(self, ticks, bend, tree, badger):
        self.ticks, self.tree, self.badger = ticks, tree, badger
        rig = badger.rig
        self.Fb = []   # the bend's frames: the guide his body is fitted from
        for tk in ticks:
            at, M = bend.put(tk["frame"].at)
            self.Fb.append(P.Frame(at, *[list(c) for c in zip(*mat_mul(M, tk["frame"].m))]))
        # each paw as the clip made it, against his body: wrist (px), turn and the wood's way out under it
        self.rel0 = {t: [tk["frame"].model(tk["paws"][t]["wrist"]) for tk in ticks] for t in TAGS}
        self.Rrel0 = {t: [mat_mul(tk["frame"].mt, tk["paws"][t]["R"]) for tk in ticks] for t in TAGS}
        self.nrel0 = {t: [tk["frame"].to_model(tk["paws"][t]["n"]) for tk in ticks] for t in TAGS}
        self.pose0 = [tk["pose"] for tk in ticks]
        # his chest's and hips' joints as the clip bends him (px), and his waist's turn (for a bend's own angles)
        self.joint0 = {h: [rig.bone_world(pose, JOINT[h])[0] for pose in self.pose0] for h in HALVES}
        self.Rwaist0 = [rig.bone_world(pose, "waist")[1] for pose in self.pose0]
        self.poles = []
        for tk in ticks:
            poles = tk.get("poles") or {}
            if len(poles) < 4:   # a pole from the knee as the clip bent it
                poles = {t: vsub(rig.bone_world(tk["pose"], LEGS[t][1])[0], rig.bone_world(tk["pose"], LEGS[t][0])[0])
                         for t in TAGS}
            self.poles.append(poles)
        self.holds = {t: holds_of(ticks, t) for t in TAGS}
        self.where = {}   # each paw, each tick: ("hold", k) or ("between", k before or None, k after or None)
        for t in TAGS:
            w, hs = [], self.holds[t]
            k = 0
            for i in range(len(ticks)):
                while k < len(hs) and hs[k][1] < i:
                    k += 1
                if k < len(hs) and hs[k][0] <= i:
                    w.append(("hold", k))
                else:
                    w.append(("between", k - 1 if k > 0 else None, k if k < len(hs) else None))
            self.where[t] = w
        self.grips = {t: [None] * len(self.holds[t]) for t in TAGS}
        paw_pts = {t: badger.pts[LEGS[t][2]] for t in TAGS}
        self.few = {t: [qk for j, qk in enumerate(paw_pts[t]) if j % 4 == 0 or qk[1] == "claw" and j % 2 == 0]
                    for t in TAGS}   # a paw's points thinned, for trying grips quickly
        # each leg's shoulder or hip on his body as the clip bends it (px), and how far the leg reaches
        self.sh0 = {t: [rig.bone_world(tk["pose"], LEGS[t][0])[0] for tk in ticks] for t in TAGS}
        self.poles0 = self.poles
        self.Fw, self.D = list(self.Fb), {h: [EYE] * len(ticks) for h in HALVES}
        self.join()   # his body as the clip bends it, on the guide
        self.span = {t: (abs(rig.legs[t]["l0"] - rig.legs[t]["l1"]) + 0.3, rig.legs[t]["l0"] + rig.legs[t]["l1"])
                     for t in TAGS}
        self.wide = {}   # each swing (paw, hold before): how far out round his side it goes (1: as the clip)

    # the grips -------------------------------------------------------------------------------------------------------
    def seat(self, tag, at, R, n, pts):
        """A paw turned R set on the wood at the point at, its sole square to n: its lowest pad on at's plane, then
        lifted till no pad is in the wood and no claw deeper than 0.6 px. (wrist, px lifted)."""
        tree = self.tree
        piv = self.badger.bones[LEGS[tag][2]]["pivot"]
        rel = [(sc(mat_vec(R, vsub(q, piv)), PX), k) for q, k in pts]
        lows = [(dot(r, n) / PX, k) for r, k in rel]
        pad = min(v for v, k in lows if k == "pad")
        claw = min([v for v, k in lows if k == "claw"] + [pad])
        wrist = vadd(at, sc(n, max(-pad, -claw - 0.6) * PX))
        lifted = 0.0
        for _ in range(16):
            ins = [(tree.depth(vadd(wrist, r), n), k) for r, k in rel]
            lift = max([d - 0.05 for d, k in ins if k == "pad"] + [d - 0.6 for d, k in ins if k == "claw"] + [0.0])
            if lift <= 0.0 or lifted > 3.0:
                break
            wrist = vadd(wrist, sc(n, (lift + 0.02) * PX))
            lifted += lift + 0.02
        return wrist, lifted

    def gap(self, tag, wrist, R, n):
        """How far a seated paw's nearest point is off the wood along n, px (the checks' "touching")."""
        piv = self.badger.bones[LEGS[tag][2]]["pivot"]
        best = 3.0
        for q, k in self.few[tag]:
            best = min(best, self.tree.height(vadd(wrist, sc(mat_vec(R, vsub(q, piv)), PX)), n))
            if best <= 0.0:
                break
        return best

    def comfort(self, tag, wrist, R, ticks):
        """How far his leg is past the checks' lines holding a grip at these ticks, his body where it is now."""
        rig = self.badger.rig
        bad = 0.0
        for i in ticks:
            F = self.F[i]
            bad += C.leg_excess(rig, dict(self.pose[i]), tag, F.model(wrist), mat_mul(F.mt, R),
                                self.poles[i][tag])
        return bad

    def grip(self, tag, a, b, whole=False):
        """A hold's grip on the real wood (footholds first): round where the clip's stride puts the paw (his body as it
        is now, at the middle of the hold), each spot is dropped onto the wood along the wood's way out in the clip and
        the paw seated there, flat on the quarter's face it lands on (a tread of a limb's steps, a block's face) or laid
        along the clip's wood (across a step's edge, as the key poses lay it), turned from the clip's turn just as far
        as that asks. Each is scored by his leg's comfort through the hold, then by how far it is from the stride's
        spot and how far it was lifted (whole: the best few judged again at every tick of the hold, as the checks will
        judge them; a forearm is only 2.2 px long, so a paw a pixel aside can bend the wrist past its line mid-hold).
        {wrist, R, n} in the world, or None where there is no wood."""
        tree = self.tree
        mid = (a + b) // 2
        F = self.F[mid]
        w = F.world(self.rel[tag][mid])
        n0 = C.unit(F.to_world(self.nrel[tag][mid]))
        R0 = mat_mul(F.m, self.Rrel[tag][mid])
        e1 = C.unit(cross(n0, [1.0, 0.0, 0.0] if abs(n0[0]) < 0.9 else [0.0, 0.0, 1.0]))
        e2 = cross(n0, e1)
        h0 = dot(w, n0)   # the wrist's height in the clip, along its way out
        for ring in (RING, WIDE_RING):   # further out only where nothing near holds
            cands = []
            for da, db in ring:
                p = vadd(w, vadd(sc(e1, da * PX), sc(e2, db * PX)))
                hit = tree.cast(vadd(p, sc(n0, 6 * PX)), sc(n0, -1.0), 0.75)
                if not hit or hit["what"] != "wood":
                    continue
                nf = hit["normal"]
                for n in ([nf] if dot(nf, n0) >= math.cos(math.radians(TILT)) else []) + (
                        [n0] if dot(nf, n0) < math.cos(math.radians(5.0)) else []):
                    R = mat_mul(minrot(n0, n), R0)
                    wrist, lifted = self.seat(tag, hit["at"], R, n, self.few[tag])
                    if lifted > 3.0:
                        continue
                    off = (dot(wrist, n0) - h0) / PX
                    bad = self.comfort(tag, wrist, R, (a, mid, b))
                    cands.append((10.0 * bad + da * da + db * db + 0.25 * off * off + 4.0 * lifted, hit, n, R))
            kept = []
            for score, hit, n, R in sorted(cands, key=lambda c: c[0])[:8 if whole else 4]:
                wrist, lifted = self.seat(tag, hit["at"], R, n, self.badger.pts[LEGS[tag][2]])
                if lifted <= 3.0 and self.gap(tag, wrist, R, n) <= 0.45:
                    g = {"wrist": wrist, "R": R, "n": list(n), "lifted": lifted, "moved": vlen(vsub(wrist, w)) / PX}
                    if not whole:
                        return g
                    off = (dot(wrist, n0) - h0) / PX
                    over = self.comfort(tag, wrist, R, range(a, b + 1)) * 3.0 / (b - a + 1)
                    kept.append((10.0 * over + g["moved"] ** 2 + 0.25 * off * off + 4.0 * lifted, len(kept), g))
            if kept:
                return min(kept)[2]
        return None

    def pick_grips(self, whole=False):
        for t in TAGS:
            for k, (a, b) in enumerate(self.holds[t]):
                g = self.grip(t, a, b, whole)
                if g is None:   # no wood fits round the stride's spot: the clip's own place, a fault if it shows
                    mid = (a + b) // 2
                    F = self.F[mid]
                    g = {"wrist": F.world(self.rel[t][mid]), "R": mat_mul(F.m, self.Rrel[t][mid]),
                         "n": C.unit(F.to_world(self.nrel[t][mid])), "lifted": 0.0, "moved": 0.0, "none": True}
                self.grips[t][k] = g

    def in_reach(self, tag, wrist, a, b):
        """Whether his leg reaches a grip at every tick of the hold a to b, his body where it is now."""
        lo, L = self.span[tag]
        for i in range(a, b + 1):
            d = vlen(vsub(wrist, self.F[i].world(self.sh[tag][i]))) / PX
            if d > SOLVER_REACH * L or d < lo:
                return False
        return True

    def free(self, tag, wrist, R, a, b):
        """Whether a paw gripping here stays out of his own body (the checks' "in himself") at every tick of the hold
        a to b, his body where it is now."""
        piv = self.badger.bones[LEGS[tag][2]]["pivot"]
        pts = [vadd(wrist, sc(mat_vec(R, vsub(q, piv)), PX)) for q, k in self.badger.pts[LEGS[tag][2]]]
        for i in range(a, b + 1):
            if self.badger.inside_any(self.pose[i], P.TORSO, [self.F[i].model(q) for q in pts], 1.0):
                return False
        return True

    def last_grip(self, tag, a, b, g0):
        """Grips last (docs/plans/soft-spine.md, "grips last"): a hold's grip looked for again on his finished body,
        every half px round its grip and round the clip's stride spot (then the wide ring), dropped and seated as grip
        does; a grip his leg cannot reach at every tick of the hold, or that puts his paw inside himself, is never
        taken, the rest scored as grip scores them (his leg's comfort through the hold, how far from the stride's spot, how far lifted). The grip or None."""
        tree, full = self.tree, self.badger.pts[LEGS[tag][2]]
        mid = (a + b) // 2
        F = self.F[mid]
        w = F.world(self.rel[tag][mid])
        n0 = C.unit(F.to_world(self.nrel[tag][mid]))
        R0 = mat_mul(F.m, self.Rrel[tag][mid])
        e1 = C.unit(cross(n0, [1.0, 0.0, 0.0] if abs(n0[0]) < 0.9 else [0.0, 0.0, 1.0]))
        e2 = cross(n0, e1)
        h0 = dot(w, n0)
        seen = set()
        for spots in ([(g0["wrist"], d) for d in FINE] + [(w, d) for d in FINE], [(w, d) for d in WIDE_RING]):
            cands = []
            for c, (da, db) in spots:
                hit = tree.cast(vadd(vadd(c, vadd(sc(e1, da * PX), sc(e2, db * PX))), sc(n0, 6 * PX)), sc(n0, -1.0), 0.75)
                if not hit or hit["what"] != "wood":
                    continue
                key = tuple(round(x * 512) for x in hit["at"])
                if key in seen:
                    continue
                seen.add(key)
                nf = hit["normal"]
                for n in ([nf] if dot(nf, n0) >= math.cos(math.radians(TILT)) else []) + (
                        [n0] if dot(nf, n0) < math.cos(math.radians(5.0)) else []):
                    R = mat_mul(minrot(n0, n), R0)
                    wrist, lifted = self.seat(tag, hit["at"], R, n, self.few[tag])
                    if lifted <= 3.0 and self.in_reach(tag, wrist, a, b):
                        off = (dot(wrist, n0) - h0) / PX
                        cands.append(((vlen(vsub(wrist, w)) / PX) ** 2 + 0.25 * off * off + 4.0 * lifted, hit, n, R))
            best = None
            for _, hit, n, R in sorted(cands, key=lambda c: c[0])[:12]:
                wrist, lifted = self.seat(tag, hit["at"], R, n, full)
                if lifted > 3.0 or not self.in_reach(tag, wrist, a, b) or self.gap(tag, wrist, R, n) > 0.45 \
                        or not self.free(tag, wrist, R, a, b):
                    continue
                moved = vlen(vsub(wrist, w)) / PX
                off = (dot(wrist, n0) - h0) / PX
                over = self.comfort(tag, wrist, R, range(a, b + 1)) * 3.0 / (b - a + 1)
                score = 10.0 * over + moved ** 2 + 0.25 * off * off + 4.0 * lifted
                if best is None or score < best[0]:
                    best = (score, {"wrist": wrist, "R": R, "n": list(n), "lifted": lifted, "moved": moved})
            if best:
                return best[1]
        return None

    def last_grips(self):
        """Grips last: after his last body, each hold his leg cannot reach through, whose paw is inside himself, or
        that holds past the checks' lines somewhere, looks again (last_grip): a grip within reach and out of himself
        is taken where the old one was not, or where his leg is better off. His body is not moved again after, so nothing undoes it."""
        mended = 0
        for t in TAGS:
            for k, (a, b) in enumerate(self.holds[t]):
                g0 = self.grips[t][k]
                if g0.get("none"):
                    continue
                ok0 = self.in_reach(t, g0["wrist"], a, b) and self.free(t, g0["wrist"], g0["R"], a, b)
                was = self.comfort(t, g0["wrist"], g0["R"], range(a, b + 1))
                if ok0 and was <= 0.0:
                    continue
                g = self.last_grip(t, a, b, g0)
                if g is not None and (not ok0 or self.comfort(t, g["wrist"], g["R"], range(a, b + 1)) < was):
                    self.grips[t][k] = g
                    mended += 1
        return mended

    # his body --------------------------------------------------------------------------------------------------------
    def pull(self, tag, i, F):
        """Where paw tag pulls his body at tick i (F: the frames the residuals are read in): (the paw's place on his
        body as the clip made it, where it is wanted, how hard). A holding paw wants its grip; a paw between two holds
        wants its place eased from where its last grip left it against his body to where its next grip will (so his
        body never jumps as a paw lifts or lands), and pulls less mid-swing."""
        src = F[i].world(self.rel0[tag][i])
        wh = self.where[tag][i]
        gs, hs = self.grips[tag], self.holds[tag]
        if wh[0] == "hold":
            return src, gs[wh[1]]["wrist"], 1.0
        _, k0, k1 = wh
        res = lambda k, j: F[j].to_model(vsub(gs[k]["wrist"], F[j].world(self.rel0[tag][j])))
        if k0 is None and k1 is None:
            return src, src, W_SWING
        if k0 is None or k1 is None:
            k, j = (k1, hs[k1][0]) if k0 is None else (k0, hs[k0][1])
            return src, vadd(src, F[i].to_world(res(k, j))), 1.0
        b0, a1 = hs[k0][1], hs[k1][0]
        u = (i - b0) / (a1 - b0)
        e = lerpv(res(k0, b0), res(k1, a1), smoothstep(0.0, 1.0, u))
        return src, vadd(src, F[i].to_world(e)), 1.0 - (1.0 - W_SWING) * math.sin(math.pi * u)

    def sole(self, tag, i, F):
        """How paw tag's sole turns his body at tick i: (the wood's way out under it as the clip made it, where it is
        wanted, how hard). A holding paw wants its grip's way out (his body square to the wood it holds); between two
        holds the turn each grip asked is eased from the one to the next, as pull eases the places."""
        a = F[i].to_world(self.nrel0[tag][i])
        wh = self.where[tag][i]
        gs, hs = self.grips[tag], self.holds[tag]
        if wh[0] == "hold":
            return a, gs[wh[1]]["n"], W_SOLE
        _, k0, k1 = wh
        ask = lambda k, j: minrot(C.unit(self.nrel0[tag][j]), C.unit(F[j].to_model(gs[k]["n"])))
        if k0 is None and k1 is None:
            return a, a, 0.0
        if k0 is None or k1 is None:
            k, j = (k1, hs[k1][0]) if k0 is None else (k0, hs[k0][1])
            return a, F[i].to_world(mat_vec(ask(k, j), self.nrel0[tag][i])), W_SOLE
        b0, a1 = hs[k0][1], hs[k1][0]
        u = (i - b0) / (a1 - b0)
        Km = C.slerp(ask(k0, b0), ask(k1, a1), smoothstep(0.0, 1.0, u))
        return a, F[i].to_world(mat_vec(Km, self.nrel0[tag][i])), W_SOLE * (1.0 - (1.0 - W_SWING) * math.sin(math.pi * u))

    def demands(self):
        """What each paw asks of his body each tick, against the guide (px, his model's own axes): [(the paw's place
        on him as the clip made it, where it is wanted, how hard), (its sole's way out, the way wanted, how hard)]."""
        out = []
        for i in range(len(self.ticks)):
            Fb, row = self.Fb[i], []
            for t in TAGS:
                s, g, k = self.pull(t, i, self.Fb)
                a, b, ks = self.sole(t, i, self.Fb)
                row.append(((self.rel0[t][i], Fb.model(g), k), (self.nrel0[t][i], Fb.to_model(b), ks)))
            out.append(row)
        return out

    def fit_body(self):
        """His body, first, as smooth curves through the whole climb (docs/plans/soft-spine.md, steps 2 and 3): his
        waist's turn and shift against the guide, and his chest's and hips' bends at their soft joints, each a curve
        with a knot every KNOT ticks, fitted to every paw's pull and sole at once (least squares, each tick's turn
        linearised round the last answer); so no tick is fitted on its own and none can jolt. Then what his body
        still has in the wood, and each holding leg stretched past STRETCH of its length (or folded too short), is
        pushed out from where it lies (kept), and all solved again, BODY_ROUNDS times."""
        n = len(self.ticks)
        dem = self.demands()
        R = [EYE] * n
        q = [[0.0, 0.0, 0.0]] * n
        B = {h: [EYE] * n for h in HALVES}
        keep = [[] for _ in range(n)]
        stiff = {h: [1.0] * n for h in HALVES}
        for r in range(BODY_ROUNDS):
            for _ in range(2):
                R, q = self.solve_waist(dem, keep, R, q, B)
                for h in HALVES:
                    B[h] = self.solve_bend(dem, keep, R, q, B[h], h, stiff[h])
            self.Fw = [P.Frame(self.Fb[i].world(q[i]), *[list(c) for c in zip(*mat_mul(self.Fb[i].m, R[i]))])
                       for i in range(n)]
            self.D = B
            self.join()
            if r < BODY_ROUNDS - 1:   # what was pushed once is kept where it was pushed (so it never springs back)
                keep = [a + b for a, b in zip(keep, self.kept(dem))]
                for h in HALVES:   # a bend past BEND_MAX made stiffer there
                    for i in range(n):
                        stiff[h][i] *= 1.0 + 3.0 * max(0.0, angle_of(B[h][i]) - BEND_MAX) / BEND_MAX

    def some_points(self, pose, bone):
        """KEEP_PTS of the bone's points in this pose (model px), spread over its cubes (badger.points, fewer)."""
        b = self.badger
        pts = b.pts[bone]
        step = max(1, len(pts) // KEEP_PTS)
        if bone in b.wts:
            seen = {}

            def world(x):
                if x not in seen:
                    seen[x] = b.rig.bone_world(pose, x)
                return seen[x]
            return [b.soft.place(pts[k][0], b.wts[bone][k], world) for k in range(0, len(pts), step)]
        Pb, Rb = b.rig.bone_world(pose, bone)
        piv = b.bones[bone]["pivot"]
        return [vadd(Pb, mat_vec(Rb, vsub(pts[k][0], piv))) for k in range(0, len(pts), step)]

    def kept(self, dem):
        """What his body as it lies (self.F, self.pose) must still move, each tick: [(the half it bends with or None,
        its place on him unbent, px; where it is wanted, px against the guide)]: each of his points in the wood deeper
        than WOOD_AIM out by its way out, each holding leg's shoulder or hip toward its paw past STRETCH of its length
        (away from it, folded tighter than its shortest)."""
        out = []
        for i, tk in enumerate(self.ticks):
            Fw, Fb, pose, row = self.F[i], self.Fb[i], self.pose[i], []
            D = {h: cap_turn(self.D[h][i], BEND_MAX)[0] for h in HALVES}
            def unbent(half, pb):
                if half is None:
                    return pb
                J = self.joint0[half][i]
                return vadd(J, mat_vec(transpose(D[half]), vsub(pb, J)))
            for bone, half in KEEP_BONES.items():
                for qm in self.some_points(pose, bone):
                    w = Fw.world(qm)
                    d, way = way_out(self.tree, w)
                    if d > WOOD_AIM and way is not None:   # (none: over 4 px deep, no way out to push it by)
                        row.append((half, unbent(half, qm),
                                    vadd(Fb.model(w), sc(Fb.to_model(way), d - WOOD_AIM))))
            for j, t in enumerate(TAGS):
                if self.where[t][i][0] != "hold" or tk["paws"][t].get("loose"):
                    continue
                half = "front" if t in HALVES["front"] else "hind"
                lo, L = self.span[t]
                s = Fb.model(Fw.world(self.sh[t][i]))
                g = dem[i][j][0][1]
                d = vlen(vsub(g, s))
                if d < 1e-6:
                    continue
                u = sc(vsub(g, s), 1.0 / d)
                far, near = d - STRETCH * L, lo + 0.2 - d
                if far > 0.0:
                    row.append((half, unbent(half, self.sh[t][i]), vadd(s, sc(u, far))))
                elif near > 0.0:
                    row.append((half, unbent(half, self.sh[t][i]), vadd(s, sc(u, -near))))
            out.append(row)
        return out

    def solve_waist(self, dem, keep, R0, q0, B):
        """His waist's curves, one step: each tick's turn R (a small turn more on top of R0) and shift q (px) that
        best carry every paw's place (bent at his chest or hips by B) and sole to what it asks, the turn kept near the
        guide's by KEEP_TURN."""
        n = len(self.ticks)
        H, G = [], []
        for i in range(n):
            h = [[0.0] * 6 for _ in range(6)]
            g = [0.0] * 6
            for j, t in enumerate(TAGS):
                half = "front" if t in HALVES["front"] else "hind"
                J, D = self.joint0[half][i], B[half][i]
                (p, gm, w), (a, b, ws) = dem[i][j]
                v = mat_vec(R0[i], vadd(J, mat_vec(D, vsub(p, J))))
                add_point(h, g, v, vsub(gm, v), w / 256.0)   # the shift is solved whole, the turn as a small turn more
                if ws > 0.0:
                    u = mat_vec(R0[i], mat_vec(D, a))
                    add_way(h, g, u, vsub(b, u), ws)
            for half, p, gm in keep[i]:
                pb = p if half is None else vadd(self.joint0[half][i], mat_vec(B[half][i], vsub(p, self.joint0[half][i])))
                v = mat_vec(R0[i], pb)
                add_point(h, g, v, vsub(gm, v), W_KEEP / 256.0)
            w0 = rot_vec(R0[i])
            for d in range(3):
                h[d][d] += KEEP_TURN
                g[d] -= KEEP_TURN * w0[d]
                h[3 + d][3 + d] += 1e-6
            H.append(h)
            G.append(g)
        x = solve_curve(n, 6, H, G)
        return ([mat_mul(turn_of(x[i][:3]), R0[i]) for i in range(n)], [x[i][3:] for i in range(n)])

    def solve_bend(self, dem, keep, R, q, B0, half, stiff):
        """A half's bend's curve, one step: each tick's turn of his chest (front) or hips (hind) about its soft joint
        on his waist (a small turn more on top of B0) that best carries its own paws' places and soles to what they
        ask, kept straight by W_BEND (stiff: harder where it bent past BEND_MAX)."""
        n = len(self.ticks)
        H, G = [], []
        for i in range(n):
            h = [[0.0] * 3 for _ in range(3)]
            g = [0.0] * 3
            J, Rt = self.joint0[half][i], transpose(R[i])
            for j, t in enumerate(TAGS):
                if t not in HALVES[half]:
                    continue
                (p, gm, w), (a, b, ws) = dem[i][j]
                wv = mat_vec(B0[i], vsub(p, J))
                e = mat_vec(Rt, vsub(vsub(gm, q[i]), mat_vec(R[i], vadd(J, wv))))   # in his waist's own axes
                add_point(h, g, wv, e, w / 256.0, turn_only=True)
                if ws > 0.0:
                    u = mat_vec(B0[i], a)
                    add_way(h, g, u, mat_vec(Rt, vsub(b, mat_vec(R[i], u))), ws)
            for hk, p, gm in keep[i]:
                if hk != half:
                    continue
                wv = mat_vec(B0[i], vsub(p, J))
                e = mat_vec(Rt, vsub(vsub(gm, q[i]), mat_vec(R[i], vadd(J, wv))))
                add_point(h, g, wv, e, W_KEEP / 256.0, turn_only=True)
            k = W_BEND * stiff[i]
            b0 = rot_vec(B0[i])
            for d in range(3):
                h[d][d] += k
                g[d] -= k * b0[d]
            H.append(h)
            G.append(g)
        x = solve_curve(n, 3, H, G)
        return [mat_mul(turn_of(x[i]), B0[i]) for i in range(n)]

    def join(self):
        """His frame (self.F: his waist's), his bones (self.pose: his chest and hips bent at their soft joints by D,
        at most BEND_MAX on top of the clip's own bend) and each paw's, shoulder's and knee's place against his body
        (rel, Rrel, nrel, sh, poles) as that bends them."""
        n = len(self.ticks)
        self.F, self.pose, self.bends = list(self.Fw), [], []
        self.rel, self.Rrel, self.nrel, self.sh = ({t: [None] * n for t in TAGS} for _ in range(4))
        self.poles = [dict() for _ in range(n)]
        for i in range(n):
            pose = dict(self.pose0[i])
            Rpar = self.Rwaist0[i]
            bend = {}
            for half in HALVES:
                D, deg = cap_turn(self.D[half][i], BEND_MAX)
                bend[half] = deg
                bone = JOINT[half]
                local = pose.get(bone, {}).get("rotation", [0.0, 0.0, 0.0])
                Rl = mat_mul(mat_mul(transpose(Rpar), mat_mul(D, Rpar)), euler(local))
                pose[bone] = dict(pose.get(bone, {}), rotation=rot(Rl))
                J = self.joint0[half][i]
                for t in HALVES[half]:
                    self.rel[t][i] = vadd(J, mat_vec(D, vsub(self.rel0[t][i], J)))
                    self.Rrel[t][i] = mat_mul(D, self.Rrel0[t][i])
                    self.nrel[t][i] = mat_vec(D, self.nrel0[t][i])
                    self.sh[t][i] = vadd(J, mat_vec(D, vsub(self.sh0[t][i], J)))
                    self.poles[i][t] = mat_vec(D, self.poles0[i][t])
            self.pose.append(pose)
            self.bends.append(bend)

    # the swinging paws -----------------------------------------------------------------------------------------------
    def swing(self, tag, i, wide=1.0):
        """A paw between two holds at tick i: its wrist, turn and the wood's way out, eased from its last grip to its
        next one against his body, along the clip's own swing (out round his side as far as wide of the clip's)."""
        F, gs, hs = self.F, self.grips[tag], self.holds[tag]
        _, k0, k1 = self.where[tag][i]
        rel, Rr = self.rel[tag], self.Rrel[tag]
        ends = []
        for k, j in ((k0, hs[k0][1] if k0 is not None else None), (k1, hs[k1][0] if k1 is not None else None)):
            if k is None:
                ends.append(None)
                continue
            g = gs[k]
            ends.append((vsub(F[j].model(g["wrist"]), rel[j]), mat_mul(mat_mul(F[j].mt, g["R"]), transpose(Rr[j])),
                         g["n"]))
        at = rel[i]
        if ends[0] and ends[1]:
            b0, a1 = hs[k0][1], hs[k1][0]
            u = (i - b0) / (a1 - b0)
            e = smoothstep(0.0, 1.0, u)
            r, Km, n = lerpv(ends[0][0], ends[1][0], e), C.slerp(ends[0][1], ends[1][1], e), C.unit(
                vadd(ends[0][2], ends[1][2]))
            if wide != 1.0:   # round his side (his own x) only so far
                x = lerp(rel[b0][0], rel[a1][0], u)
                at = [x + wide * (at[0] - x), at[1], at[2]]
        elif ends[0] or ends[1]:
            r, Km, n = ends[0] or ends[1]
        else:
            r, Km, n = [0.0, 0.0, 0.0], EYE, F[i].to_world([0.0, 1.0, 0.0])
        return F[i].world(vadd(at, r)), mat_mul(F[i].m, mat_mul(Km, Rr[i])), list(n)

    def need_lift(self, tag, wrist, R, n):
        """How far a swinging paw must be lifted along n to be out of the wood (0.2 px), px (4 at most)."""
        piv = self.badger.bones[LEGS[tag][2]]["pivot"]
        pts = [vadd(wrist, sc(mat_vec(R, vsub(q, piv)), PX)) for q, kk in self.few[tag]]
        lift = 0.0
        while lift < 4.0 and max(self.tree.depth(vadd(q, sc(n, lift * PX))) for q in pts) > 0.2:
            lift += 0.25
        return lift

    def clear_swings(self, paws):
        """Each swing kept out of the wood: out round his side only as far as the wood beside him leaves room (as the
        climb's own swings), then lifted along its holds' way out as far as it still must, eased over the swing."""
        for t in TAGS:
            for k in range(len(self.holds[t]) - 1):
                a, b = self.holds[t][k][1] + 1, self.holds[t][k + 1][0]
                live = [i for i in range(a, b) if not paws[i][t].get("loose")]
                if not live:
                    continue
                best = None
                for wide in (1.0, 0.5, 0.0):
                    got = {i: self.swing(t, i, wide) for i in live}
                    need = {i: self.need_lift(t, *got[i]) for i in live}
                    worst = max(need.values())
                    if best is None or worst < best[0] - 1e-9:
                        best = (worst, wide, got, need)
                    if worst == 0.0:
                        break
                _, wide, got, need = best
                self.wide[(t, k)] = wide
                L = b - a
                peak = {i: max(need.get(j, 0.0) for j in range(i - 2, i + 3)) for i in live}
                for i in live:
                    wrist, R, n = got[i]
                    env = math.sin(math.pi * (i - a + 1) / (L + 1)) ** 0.5
                    lift = max(need[i], peak[i] * env)
                    paws[i][t].update(wrist=vadd(wrist, sc(n, lift * PX)), R=R, n=n)

    # his tail --------------------------------------------------------------------------------------------------------
    def tail_lifts(self):
        """His tail is soft (as the climb's): where the clip's tail would go into the real wood (a limb's steps behind
        him) it is lifted toward his back just till it is out, the base most, the tip a little; eased, never more than
        TAIL_RATE degrees a tick. Each tick's lift, degrees."""
        badger, tree = self.badger, self.tree
        need = []
        for i, tk in enumerate(self.ticks):
            pose = self.pose[i]
            tails = [b for b in ("tail_1", "tail_2", "tail_3") if b in pose]
            F = self.F[i]
            base = [list(pose[b]["rotation"]) for b in tails]

            def deep(lift):
                p = dict(pose)
                for b, r, w in zip(tails, base, (1.0, 0.4, 0.2)):
                    p[b] = {"rotation": [r[0] + w * lift, r[1], r[2]]}
                return max([tree.depth(F.world(q)) for b in tails for q, k in badger.points(p, b)] + [0.0])
            lift = 0
            while lift < 90 and deep(lift) > 0.25:
                lift += 5
            need.append(lift)
        reach = int(90 / TAIL_RATE) + 1
        return [max(need[j] - TAIL_RATE * abs(i - j) for j in range(max(0, i - reach), min(len(need), i + reach + 1)))
                for i in range(len(need))]

    # the laying ------------------------------------------------------------------------------------------------------
    def lay(self):
        """After the grips and his body: each tick's paws ({tag: wrist, R, n, holds, loose}) and bones (the clip's,
        his tail lifted off the wood)."""
        paws = []
        for i, tk in enumerate(self.ticks):
            pw = {}
            for t in TAGS:
                p = tk["paws"][t]
                wh = self.where[t][i]
                if wh[0] == "hold":
                    g = self.grips[t][wh[1]]
                    pw[t] = {"wrist": g["wrist"], "R": g["R"], "n": g["n"], "holds": True}
                else:
                    wrist, R, n = self.swing(t, i)
                    pw[t] = {"wrist": wrist, "R": R, "n": n, "holds": False, "loose": p.get("loose", False)}
            paws.append(pw)
        self.clear_swings(paws)
        bones = []
        for pose, lift in zip(self.pose, self.tail_lifts()):
            b = dict(pose)
            if lift > 0.0:
                for name, w in (("tail_1", 1.0), ("tail_2", 0.4), ("tail_3", 0.2)):
                    if name in b:
                        r = b[name]["rotation"]
                        b[name] = {"rotation": [r[0] + w * lift, r[1], r[2]]}
            bones.append(b)
        return paws, bones

    def posed(self, i, paws, bones, last):
        """Tick i posed (each leg solved to its paw) and checked: the laid tick."""
        badger, tk = self.badger, self.ticks[i]
        fr, pw = self.F[i], dict(paws[i])
        swinging = [t for t in TAGS if not pw[t]["holds"]]
        pose = K.pose_on(badger, fr, bones[i], pw, self.poles[i], swinging)
        for t in TAGS:
            if pw[t].get("loose"):   # hanging loose: judged where his leg puts it (it has nothing to reach)
                pw[t] = dict(pw[t], wrist=fr.world(badger.rig.bone_world(pose, LEGS[t][2])[0]), asked=False)
        return {"frame": fr, "pose": pose, "paws": pw, "clip": tk.get("clip", ""), "what": tk.get("what", ""),
                "air": tk.get("air", False),
                "rows": K.check_tick(self.tree, badger, fr, pose, pw, last, tk.get("air", False))}

    def run(self, note=lambda stage: None):
        """note: told after each stage ("grips", "body", "last"), so the game's copy of the rule can be held to every
        stage's answer (tools/badger_climb_game.py golden)."""
        for _ in range(ROUNDS):
            self.pick_grips()
            note("grips")
            self.fit_body()
            note("body")
        self.pick_grips(whole=True)   # the last grips judged on his body, every tick of each hold
        note("grips")
        self.fit_body()               # his body fitted to them (a leg stretched too far pulls him to it)
        note("body")
        self.mended = self.last_grips()   # and the grips last: each looked for again within his finished body's reach
        note("last")
        paws, bones = self.lay()
        last = {}
        out = [self.posed(i, paws, bones, last) for i in range(len(self.ticks))]
        gs = [g for t in TAGS for g in self.grips[t]]
        info = {"holds": len(gs), "unplanted": sum(1 for g in gs if g.get("none")),
                "lifted": sum(1 for g in gs if g["lifted"] > 0.05), "lift_max": max([g["lifted"] for g in gs] + [0.0]),
                "moved_max": max([g["moved"] for g in gs] + [0.0]),
                "narrowed": sum(1 for v in self.wide.values() if v < 1.0), "swings": len(self.wide),
                "body_max": max(vlen(vsub(a.at, b.at)) / PX for a, b in zip(self.F, self.Fb)),
                "bend_max": max(max(b.values()) for b in self.bends)}
        return out, info


def lay_on(ticks, bend, tree, badger):
    """The standard climb's ticks laid on the real tree, grips first and body after, every tick checked."""
    return Layer(ticks, bend, tree, badger).run()


# --- one tree ---------------------------------------------------------------------------------------------------------
def climb_tree(m, clips, tree):
    """The whole climb laid on a surveyed tree: (the laid ticks, what is known about it) or (None, why not)."""
    got = prepare(m, clips, tree)
    if got[0] is None:
        return got
    ticks, bend, info = got
    laid, planted = lay_on(ticks, bend, tree, m.badger)
    return laid, dict(planted, **info)


def prepare(m, clips, tree):
    """The whole climb on a standard tree sized to a surveyed tree, and the bend onto it: (ticks, bend, what is known)
    or (None, why not)."""
    gaits = m.gaits
    real, foot, E, shape = real_way(tree, gaits)
    if real is None:
        return None, shape
    s_foot, s_end = real.locate(foot), real.length - AHEAD
    if E is None:   # up the bark to beside the comb: a standard trunk with no limb, sized so his stop lands at the end
        H = 0.375 + (s_end - s_foot)
        for _ in range(2):
            ticks, std, H2, n_up, n_dn = m.whole(clips, H, 0, PAUSE, False, check=False)
            stop = next(tk for tk in ticks if tk["clip"] == "pause")["frame"].at
            H += (s_end - s_foot) - (stop[1] - 0.375)
        line = std_line(std, gaits, H2)
        marks = [(line.locate([-1.0, 0.375, 0.0]), s_foot), (line.locate(stop), s_end)]
        bend = Bend(line, real, marks)
        info = dict(shape=shape, H2=H2, n_up=n_up, n_dn=n_dn, n_limb=0, limb=False,
                    scale=[(marks[1][1] - marks[0][1]) / (marks[1][0] - marks[0][0])],
                    face=s_end - s_foot, top=0.0, out=[r[1] for r in real.at(s_foot + 0.5)[1]])
        return ticks, bend, info
    s_edge = real.locate(E)
    l0 = m.climbs["limb"][K.LIMB_LOOP]["s"]
    adv = vlen(clips["limb_up"]["advance"][0])
    n_limb = max(0, round((s_end - s_edge - l0) / adv))
    H = 0.375 + (s_edge - s_foot)
    ticks, std, H2, n_up, n_dn = m.whole(clips, H, n_limb, PAUSE, True, check=False)
    S_top = K.limb_frame(H2, l0)
    for _ in range(n_limb):
        S_top = K.frame_after(S_top, clips["limb_up"]["advance"])
    top_s = vlen(vsub(S_top.at, K.edge(H2)[0]))
    line = std_line(std, gaits, H2, limb_to=top_s + 1.2)
    marks = [(line.locate([-1.0, 0.375, 0.0]), s_foot), (line.locate(K.edge(H2)[0]), s_edge),
             (line.locate(S_top.at), s_end)]
    bend = Bend(line, real, marks)
    info = dict(shape=shape, H2=H2, n_up=n_up, n_dn=n_dn, n_limb=n_limb, limb=True,
                scale=[(b[1] - a[1]) / (b[0] - a[0]) for a, b in zip(marks, marks[1:])],
                face=s_edge - s_foot, top=real.length - s_edge, out=[r[1] for r in real.at(s_foot + 0.5)[1]])
    return ticks, bend, info


def fixed_view(laid, back):
    """The whole tree's still camera: well out from the face he climbs (back: its way out, at its foot), a little to
    its side, looking at the climb."""
    ats = [tk["frame"].at for tk in laid]
    mid = [sum(a[i] for a in ats) / len(ats) for i in range(3)]
    out = C.unit([back[0], 0.0, back[2]])
    side = cross(UP, out)
    span = max(max(a[1] for a in ats) - min(a[1] for a in ats), 4.0)
    eye = vadd(mid, vadd(sc(out, 0.9 * span + 4.0), vadd(sc(side, 0.45 * span), [0.0, 1.0, 0.0])))
    return [[round(v, 3) for v in eye], [round(v, 3) for v in mid]]


SEARCH = ("A honey badger's climbing clips laid on real surveyed acacias: up the bark to a hive's comb or over the edge "
          "onto a limb and back down, each holding paw gripping the real bark, his back swinging with his steps, his "
          "head steady and his tail trailing; pick a tree and a camera, play or scrub it tick by tick; every tick "
          "checked (reach, joints, paws in the wood, sliding), faults shown red.")


_MADE = {}


def maker():
    """The clips, made once in each process."""
    if not _MADE:
        m = K.Maker()
        _MADE["m"], _MADE["clips"] = m, m.make_clips()
        K.BONES_SHOWN[:] = [b["name"] for b in m.geo["bones"]]
    return _MADE["m"], _MADE["clips"]


def tree_item(i):
    """Tree i (a survey sample's index) laid and checked: (its page item or None, why not, the lines to say)."""
    t = time.time()
    m, clips = maker()
    samples = json.loads(P.SAMPLES.read_text(encoding="utf-8"))
    tree = P.Tree(samples[i])
    laid, info = climb_tree(m, clips, tree)
    name = "Tree %d" % (i + 1)
    if laid is None:
        return None, info, ["%s: not laid: %s" % (name, info)]
    return item_for(i, tree, laid, info, time.time() - t)


def item_for(i, tree, laid, info, took):
    """A laid tree's page item, and the lines to say about it."""
    name = "Tree %d" % (i + 1)
    kind = tree.t["kind"].replace("_v2", "").replace("_", " ")
    pt, pf = K.page_ticks(laid)
    marks, prev = [], None
    for j, tk in enumerate(laid):
        if tk["clip"] != prev:
            marks.append([j, tk["clip"]])
            prev = tk["clip"]
    bad_by = {}
    for tk in laid:
        for r in K.bad_rows(tk):
            key = "%s %s" % (r["what"], C.SAY.get(r.get("paw"), r.get("paw") or ""))
            bad_by[key] = bad_by.get(key, 0) + 1
    say = ["%s (%s, %.0f s): %d ticks, %d with a fault; %s; %.2f blocks of face, %.2f of top; %d hitches, %d limb "
           "steps; scales %s; holds %d, %d lifted off an edge (most %.2f px), %d with no wood under them; grips moved "
           "at most %.1f px, his body at most %.1f px off the bend" % (
               name, tree.t["kind"], took, len(laid), pf, info["shape"], info["face"], info["top"], info["n_up"],
               info["n_limb"], ", ".join("%.4f" % v for v in info["scale"]), info["holds"], info["lifted"],
               info["lift_max"], info["unplanted"], info["moved_max"], info["body_max"])]
    for key, n in sorted(bad_by.items(), key=lambda kv: -kv[1]):
        say.append("    %4d  %s" % (n, key))
    by_clip = {}
    for tk in laid:
        c = by_clip.setdefault(tk["clip"], [0, 0])
        c[0] += 1
        c[1] += bool(K.bad_rows(tk))
    say.append("    by clip: " + ", ".join("%s %d/%d" % (c, v[1], v[0]) for c, v in by_clip.items()))
    note = ("%s, %s: %.1f blocks of face to the edge, %.1f along the top; %d hitches up, %d limb steps; %.1f seconds; "
            "%d of %d ticks have a fault." % (name, kind, info["face"], info["top"], info["n_up"], info["n_limb"],
                                              len(pt) / 20, pf, len(pt))) if info["limb"] else (
        "%s, %s: %.1f blocks up the bark to beside the comb, no limb; %d hitches up; %.1f seconds; %d of %d ticks "
        "have a fault." % (name, kind, info["face"], info["n_up"], len(pt) / 20, pf, len(pt)))
    item = {"name": "tree%d" % i, "label": name, "faults": pf, "title": name, "note": note,
            "cells": tree.t["cells"], "combs": tree.combs, "fixed": fixed_view(laid, info["out"]),
            "ticks": pt, "marks": marks}
    return item, None, say


def write_page(items, skipped, out):
    m, _ = maker()
    geo = m.geo
    base = P.model_home()
    tex = "data:image/png;base64," + base64.b64encode((base / P.TEX).read_bytes()).decode()
    head = {"title": "The Badger Climbs Real Trees",
            "h1": "The badger climbs real trees",
            "p": "The ready-made clips laid on surveyed acacias: up each tree's real face to beside its comb, or over "
                 "its real edge and along its real limb, his paws gripping the real bark and his body one smooth path "
                 "through the whole climb. His back moves with his paws: his shoulders swing and dip with the paw that "
                 "reaches, his hips with the foot that steps, his back rounds before each push, his head stays steady "
                 "and his tail trails. A green ball is a holding paw that passes every check, red a fault; the strip "
                 "under the timeline is red where a tick has a fault. Drag to turn, scroll to zoom."}
    data = {"badger": {"bones": geo["bones"], "w": geo["description"]["texture_width"],
                       "h": geo["description"]["texture_height"], "texture": tex, "soft": P.SOFT},
            "bones": K.BONES_SHOWN, "clips": items, "head": head, "skipped": skipped}
    P.build("badger_clips.template.html", data, out)
    page = Path(out).read_text(encoding="utf-8")   # the template's own title and search line are the clips page's
    page = page.replace("<title>The Badger's Climbing Clips</title>", "<title>%s</title>" % head["title"], 1)
    page = re.sub(r'<meta name="claude:search" content="[^"]*">', '<meta name="claude:search" content="%s">' % SEARCH,
                  page, count=1)
    Path(out).write_text(page, encoding="utf-8")


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    out = Path(args[0]) if args else OUT
    which, jobs = TREES, 1
    for a in sys.argv[1:]:
        if a.startswith("--trees="):
            which = [int(v) for v in a.split("=", 1)[1].split(",")]
        if a.startswith("--jobs="):
            jobs = int(a.split("=", 1)[1])
    t0 = time.time()
    if jobs > 1:
        from concurrent.futures import ProcessPoolExecutor
        with ProcessPoolExecutor(min(jobs, len(which))) as pool:
            got = list(pool.map(tree_item, which))
    else:
        got = [tree_item(i) for i in which]
    items, skipped = [], []
    for i, (item, why, say) in zip(which, got):
        for line in say:
            print(line, flush=True)
        if item is None:
            skipped.append(["Tree %d" % (i + 1), why])
        else:
            items.append(item)
    write_page(items, skipped, out)
    print("wrote %s (%.0f s)" % (out, time.time() - t0), flush=True)


if __name__ == "__main__":
    main()
