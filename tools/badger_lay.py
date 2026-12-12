"""Lays the badger's ready-made climbing clips on the surveyed trees (the honey badger's hive raid, step 2; the plan:
docs/plans/honey-badger-hive-raid.md, "Laid on real trees").

The clips are made once on a plain standard tree (tools/badger_clips.py). A real tree's way up is found as the climb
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
3. His body after. Every tick his body is the bent frame carried by the rigid turn and shift that best fit his four
   paws (Horn's method): a holding paw pulls toward its grip, a swinging paw toward its place eased from its last grip
   to its next against his body (so his body never jumps as a paw lifts or lands), each sole turns him a little square
   to its wood, and a leg stretched too far pulls harder. Grips and body are found three rounds over, each round's
   grips looked for from the last round's body.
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
W_SWING = 1.0     # a swinging paw's pull on his body at the middle of its swing (a holding paw pulls 1; 0.25 till
                  # 2026-12-11: a short swing's pull then dropped by half in one tick, and his body jolted with it)
KEEP_TURN = 0.02  # how hard his body keeps the bend's turn against what the paws ask (blocks squared, as Horn's sum)
W_SOLE = 0.03     # how hard each paw's sole turns his body square to the wood it grips (the same measure)
STRETCH = 0.95    # a leg reaching past this much of its length pulls his body harder (the solver stops at 0.985)
ROUNDS = 3        # grips, then his body, this many times (each round's grips are looked for from the last body)
# his body in two halves on a smooth path (docs/plans/soft-spine.md, steps 2 and 3; my picks)
W_OTHER = 0.2     # the other half's paws' pull on a half of his body (its own paws pull 1)
BEND_MAX = 25.0   # the most his chest or hips bends against his waist on top of the clip's own bend (degrees)
SMOOTH = 2.0      # each half's path against the guide smoothed over the ticks this wide (a Gauss curve's sigma, ticks)
W_PATH = 10.0     # how hard each tick's fit is pulled toward that smoothed path (as ten holding paws pull)
PATH_ROUNDS = 4   # fits and smoothings, each fit pulled toward the last one smoothed
HALVES = {"front": ("fl", "fr"), "hind": ("hl", "hr")}
JOINT = {"front": "chest", "hind": "hips"}
TAIL_RATE = 4.0   # his tail lifts off the wood or settles back at most this many degrees a tick
RING = [(0.0, 0.0)] + [(r * math.cos(k * math.pi / 4), r * math.sin(k * math.pi / 4))
                       for r in (1.5, REACH_PX) for k in range(8)]   # where round the stride's spot a grip is tried, px
WIDE_RING = [(r * math.cos(k * math.pi / 4), r * math.sin(k * math.pi / 4)) for r in (4.5, 6.0) for k in range(8)]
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


AXES = [[0.0, 6.6, 1.0], [6.0, 6.6, 1.0], [-6.0, 6.6, 1.0], [0.0, 12.6, 1.0], [0.0, 0.6, 1.0], [0.0, 6.6, 9.0],
        [0.0, 6.6, -7.0]]   # points round his middle (px) a fit is pulled toward a path by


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
        self.Ff, self.Fh = list(self.Fb), list(self.Fb)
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

    def mend_grips(self):
        """After his last body: each hold whose leg is past the checks' lines somewhere in it (his body moved a little
        since its grip was picked) looks again on this body, and takes the new grip if his leg is better off."""
        mended = 0
        for t in TAGS:
            for k, (a, b) in enumerate(self.holds[t]):
                g0 = self.grips[t][k]
                if g0.get("none"):
                    continue
                was = self.comfort(t, g0["wrist"], g0["R"], range(a, b + 1))
                if was <= 0.0:
                    continue
                g = self.grip(t, a, b, True)
                if g is not None and self.comfort(t, g["wrist"], g["R"], range(a, b + 1)) < was:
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

    def fit_half(self, i, half, path=None, more=(1.0, 1.0, 1.0, 1.0)):
        """One half of his body at tick i (front: his chest and front paws; hind: his hips and hind paws): the bend's
        frame carried by the turn and shift that best fit its own paws' pulls and soles' turns, the other half's paws
        pulling W_OTHER as hard (least squares), each paw's pull times more (a stretched leg's, from stretched);
        path: a frame the fit is pulled toward as hard as W_PATH (the last round smoothed)."""
        own = HALVES[half]
        src, tgt, w, ways = [], [], [], []
        for t, k1 in zip(TAGS, more):
            k0 = 1.0 if t in own else W_OTHER
            s, g, k = self.pull(t, i, self.Fb)
            src.append(s)
            tgt.append(g)
            w.append(k * k0 * k1)
            a, b, k = self.sole(t, i, self.Fb)
            if k > 0.0:
                ways.append((a, b, k * k0))
        if path is not None:
            for q in AXES:
                src.append(self.Fb[i].world(q))
                tgt.append(path.world(q))
                w.append(W_PATH / len(AXES))
        R, sh = fit_rigid(src, tgt, w, KEEP_TURN, ways)
        return turned(self.Fb[i], R, sh)

    def stretched(self, Fs, half):
        """How far each of a half's own legs is past STRETCH of its length (or folded too short) on the frames Fs,
        each tick, spread over the ticks round it on a Gauss curve SMOOTH wide (the most of them): so a stretched leg
        starts pulling his body to it a few ticks before and lets go a few after, never on one tick alone."""
        n = len(Fs)
        over = []
        for i in range(n):
            row = [0.0] * 4
            for j, t in enumerate(TAGS):
                if t not in HALVES[half] or self.ticks[i]["paws"][t].get("loose"):
                    continue
                g = self.pull(t, i, self.Fb)[1]
                lo, L = self.span[t]
                d = vlen(vsub(Fs[i].model(g), self.sh0[t][i]))
                row[j] = max(0.0, d - STRETCH * L, lo + 0.2 - d)
            over.append(row)
        reach = int(3 * SMOOTH) + 1
        ws = [math.exp(-0.5 * (k / SMOOTH) ** 2) for k in range(reach + 1)]
        return [[max(over[k][j] * ws[abs(k - i)] for k in range(max(0, i - reach), min(n, i + reach + 1)))
                 for j in range(4)] for i in range(n)]

    def smoothed(self, Fs):
        """A half's path smoothed: each tick's difference from the guide (its turn and its shift, against his body)
        averaged with the ticks round it on a Gauss curve SMOOTH wide, put back on the guide. The guide's own moves (a
        hitch's surge) are kept; only the fitting's tick to tick wobble goes."""
        n = len(Fs)
        Q = [C.quat(mat_mul(self.Fb[i].mt, Fs[i].m)) for i in range(n)]
        q = [self.Fb[i].model(Fs[i].at) for i in range(n)]
        reach = int(3 * SMOOTH) + 1
        ws = [math.exp(-0.5 * (k / SMOOTH) ** 2) for k in range(reach + 1)]
        out = []
        for i in range(n):
            qa, sh, W = [0.0] * 4, [0.0] * 3, 0.0
            for j in range(max(0, i - reach), min(n, i + reach + 1)):
                wk = ws[abs(j - i)]
                qj = Q[j] if sum(x * y for x, y in zip(Q[j], Q[i])) >= 0.0 else [-x for x in Q[j]]
                qa = [x + wk * y for x, y in zip(qa, qj)]
                sh = [x + wk * y for x, y in zip(sh, q[j])]
                W += wk
            L = math.sqrt(sum(x * x for x in qa))
            M = mat_mul(self.Fb[i].m, C.quat_mat([x / L for x in qa]))
            out.append(P.Frame(self.Fb[i].world(sc(sh, 1.0 / W)), *[list(c) for c in zip(*M)]))
        return out

    def fit_body(self):
        """His body every tick, in two halves on a smooth path (docs/plans/soft-spine.md, steps 2 and 3): each half
        fitted to its own paws (fit_half), then PATH_ROUNDS times over pulled toward its last path smoothed, so it
        glides as the guide does, a leg stretched too far pulling harder each round (stretched: spread over the
        ticks round it), so it still comes to its paws; then the halves joined (join)."""
        n = len(self.ticks)
        got = {}
        for half in HALVES:
            more = [[1.0] * 4 for _ in range(n)]
            Fs = [self.fit_half(i, half) for i in range(n)]
            for _ in range(PATH_ROUNDS):
                for i, row in enumerate(self.stretched(Fs, half)):
                    more[i] = [m * (1.0 + 3.0 * o) for m, o in zip(more[i], row)]
                path = self.smoothed(Fs)
                Fs = [self.fit_half(i, half, path[i], more[i]) for i in range(n)]
            got[half] = Fs
        self.Ff, self.Fh = got["front"], got["hind"]
        self.join()

    def join(self):
        """His body from its two halves, each tick: his waist laid from his chest's joint (where the front half puts
        it) to his hips' joint (where the hind half puts it), turned half way between the halves; his chest and hips
        bent at their soft joints by what is left of each half's turn against the waist (at most BEND_MAX on top of
        the clip's own bend). His frame (self.F), his bones (self.pose) and each paw's, shoulder's and knee's place
        against his body (rel, Rrel, nrel, sh, poles) as that bends them."""
        n = len(self.ticks)
        self.F, self.pose, self.bends = [], [], []
        self.rel, self.Rrel, self.nrel, self.sh = ({t: [None] * n for t in TAGS} for _ in range(4))
        self.poles = [dict() for _ in range(n)]
        for i in range(n):
            Ff, Fh = self.Ff[i], self.Fh[i]
            Pc, Ph = self.joint0["front"][i], self.joint0["hind"][i]
            Rm = C.slerp(Ff.m, Fh.m, 0.5)
            Jc, Jh = Ff.world(Pc), Fh.world(Ph)
            Rw = mat_mul(minrot(C.unit(mat_vec(Rm, vsub(Ph, Pc))), C.unit(vsub(Jh, Jc))), Rm)
            at = vsub(sc(vadd(Jc, Jh), 0.5), sc(mat_vec(Rw, sc(vadd(Pc, Ph), 0.5)), PX))
            Fw = P.Frame(at, *[list(c) for c in zip(*Rw)])
            pose = dict(self.pose0[i])
            Rpar = self.Rwaist0[i]
            bend = {}
            for half, Fhalf in (("front", Ff), ("hind", Fh)):
                D, deg = cap_turn(mat_mul(transpose(Rw), Fhalf.m), BEND_MAX)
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
            self.F.append(Fw)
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

    def run(self):
        for _ in range(ROUNDS):
            self.pick_grips()
            self.fit_body()
        self.pick_grips(whole=True)   # the last grips judged on his body, every tick of each hold
        self.fit_body()               # his body fitted to them (a leg stretched too far pulls him to it)
        self.mended = self.mend_grips()   # and a grip his last body has left uncomfortable looked for again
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


SEARCH = ("A honey badger's climbing clips laid on real surveyed acacias, grips first and body after: each holding paw "
          "set on the real bark where its stride lands, his body fitted to his four paws, up the bark to a hive's comb "
          "or over the edge onto a limb and back down; every tick checked (reach, joints, paws in the wood, sliding), "
          "faults shown red.")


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
            "p": "The ready-made clips laid on surveyed acacias, grips first and body after: each holding paw is set "
                 "on the real bark near where the clip's stride puts it, then his body is fitted to his four paws, up "
                 "each tree's real face to beside its comb, or over its real edge and along its real limb. A green ball "
                 "is a holding paw that passes every check, red a fault; the strip under the timeline is red where a "
                 "tick has a fault. Drag to turn, scroll to zoom."}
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
