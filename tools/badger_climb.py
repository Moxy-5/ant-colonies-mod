"""The honey badger's hive raid, step 2: the climb, offline (docs/plans/honey-badger-hive-raid.md).

    python tools/badger_climb.py [out.html] [--trees=0,1:7.5,4]

builds the page "The Badger Climbs" (references/badger_climb.html by default): each named survey tree's climb ("1:7.5":
its first 7.5 blocks only), played tick by tick, every tick checked, the faults red on the timeline.

The climb is a rule, not a baked loop: every tree differs. His way (Way) is found for his whole body from the open
ground near the survey's start to its comb (never in leaves, half a block clear behind his back, a quarter open each
side of his middle), then smoothed into a line on the wood (Rail) kept clear of the wood for his body's cross-section.

The gaits (Gaits) are made from step 1's key poses (badger_raid_poses), not invented: on the bark the hitch (the front
paws reach up in turn, both hind feet come up together, then they push him up: climb_reach and climb_gather, their
spines, each paw's turn, splay and hook, their stride of 4.4 px), on top of a limb the walk (limb_walk, one paw at a
time). He starts in the rear key pose fitted to the tree's own foot, both hind feet hopping up onto the bark.

Grips before bodies (the plan's "Keeping the paws right"): every hold is picked before he moves, on the real quarters,
on the line at the paw's own place along it, toes along it, chosen by his leg's comfort through the hold; Neon's rig
(read only) solves each leg to put the paw there. A holding paw never moves in the world, a swinging paw swings out
round his side as far as the wood beside him leaves room, his tail lifts off the wood just as far as it must. Every tick
is checked with step 1's checks (badger_raid_poses.check) plus a swinging paw in the wood and a holding paw sliding.

Up a trunk it is clean (2026-12-11). Onto a limb's top he goes only by a haul, where step 1's over key pose fits the
edge clean (Gaits.over_at), straight up the face under it (Way's fit, route_for: the way's pieces); the haul itself is
not made yet: two tries failed, the haul as a chain of key poses waits for the user (docs/plans/honey-badger-hive-
raid.md, "Step 2"). The page still climbs each tree's trunk on rail_for.
"""
import json
import math
import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
sys.path.insert(0, str(TOOLS))
import badger_raid_poses as P  # noqa: E402
from badger_raid_poses import LEGS, PX, SAY, TORSO, dot, sc  # noqa: E402
from model_parts import cross, euler, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub  # noqa: E402

UP = [0.0, 1.0, 0.0]
TICK = 1.0 / 20.0


def smoothstep(a, b, x):
    t = max(0.0, min(1.0, (x - a) / (b - a)))
    return t * t * (3 - 2 * t)


def lerp(a, b, t):
    return a + (b - a) * t


def lerpv(a, b, t):
    return [lerp(x, y, t) for x, y in zip(a, b)]


# --- the way up for a whole badger ------------------------------------------------------------------------------------
WOOD_DIR = {"up": (0, -1, 0), "+x": (1, 0, 0), "-x": (-1, 0, 0), "+z": (0, 0, 1), "-z": (0, 0, -1)}
NEIGHBOURS = [(dx, dy, dz) for dx in (-1, 0, 1) for dy in (-1, 0, 1) for dz in (-1, 0, 1) if (dx, dy, dz) != (0, 0, 0)]
TURN = 6.0       # going round a corner of the bark (his back turning a quarter), in quarters walked
APPROACH = 4     # a haul over an edge comes straight up the face under it this many quarters (my pick: a block)
FENCE = 3        # he looks for a way no further than this many blocks out from the tree's own blocks (with no way up the
                 # search went on over the open ground for ever)


def leafy(tree, q):
    c = tree.cells.get((q[0] // 4, q[1] // 4, q[2] // 4))
    return bool(c) and (c[3] == 3 or (c[3] == 4 and not tree.wood(*q)))


class Way:
    """The cheapest way for his body from the survey way's start to its end, over the tree's quarters: each step a
    quarter beside the wood with the wood under him ("up", standing) or on one side (clinging), half a block clear
    behind his back, never in leaves. Walking costs a quarter a quarter, clinging two, going round a corner of the bark
    six more (so he keeps to one face), and a spot where the bark does not reach a quarter to either side of him (the
    paws' lanes) costs more (so he keeps to a face's middle). The survey's way was found for a point and winds round
    the trunk from face to face; a body doing that twists."""

    def __init__(self, tree, start, goal, foot=3, fit=None):
        """From the open ground within foot blocks of start (he walks there on the ground first, so the way starts
        where he leaves it: at the foot of the bark he climbs, not on a root step he would scramble over). fit(q, f):
        the haul over the edge above the face quarter q (Gaits.over_at), or None where it does not fit; given, the way
        goes from a face up onto a top only by a haul, at an edge where it fits, straight up the face for APPROACH
        quarters under it (so he arrives square under the edge, in the hitch); overs: where it hauls (the edge's node
        index in nodes, the fit)."""
        self.tree = tree
        self.memo = {}
        self.fit = fit
        self.yard = [(4 * (min(c[i] for c in tree.cells) - FENCE), 4 * (max(c[i] for c in tree.cells) + FENCE + 1))
                     for i in (0, 2)]
        via = {}   # a node reached by a haul: the face nodes straight under its edge, in order
        q0 = tuple(math.floor(v * 4) for v in start)
        qg = tuple(math.floor(v * 4) for v in goal)
        import heapq
        frontier, best, back = [], {}, {}
        r = 4 * foot
        for dx in range(-r, r + 1):
            for dz in range(-r, r + 1):
                for dy in range(-4, 5):
                    q = (q0[0] + dx, q0[1] + dy, q0[2] + dz)
                    if not self.on_ground(q):
                        continue
                    pen = self.penalty(q, "up")
                    if pen is not None:
                        best[(q, "up")] = pen
                        heapq.heappush(frontier, (pen + self.h(q, qg), pen, (q, "up")))
        end = None
        while frontier:
            _, cost, node = heapq.heappop(frontier)
            if cost > best.get(node, 1e18):
                continue
            q, f = node
            if max(abs(a - b) for a, b in zip(q, qg)) <= 1:
                end = node
                break
            if fit and f != "up":   # the haul: straight up this face to an edge where the over pose fits, onto its top
                wd = WOOD_DIR[f]
                ups = [(q[0], q[1] + j, q[2]) for j in range(1, APPROACH + 1)]
                qe = ups[-1]
                qt = (qe[0] + wd[0], qe[1] + 1, qe[2] + wd[2])
                pens = [self.penalty(u, f) for u in ups]
                top = self.penalty(qt, "up") if None not in pens else None
                if top is not None and fit(qe, f):
                    nc = cost + sum(2.0 + p for p in pens) + 1.5 + TURN + top
                    if nc < best.get((qt, "up"), 1e18):
                        best[(qt, "up")] = nc
                        back[(qt, "up")] = node
                        via[(qt, "up")] = [(u, f) for u in ups]
                        heapq.heappush(frontier, (nc + self.h(qt, qg), nc, (qt, "up")))
            for d in NEIGHBOURS + [(0, 0, 0)]:
                q2 = (q[0] + d[0], q[1] + d[1], q[2] + d[2])
                L = math.sqrt(d[0] ** 2 + d[1] ** 2 + d[2] ** 2)
                for f2 in WOOD_DIR:
                    if f2 == f and L == 0:
                        continue
                    if fit and f2 == "up" and not self.on_ground(q2) and (f != "up" or self.on_ground(q)):
                        continue   # onto a top in the tree (off a face over its edge, or sideways or down onto a limb
                        # beside him, or from the ground onto a low root step): only by the haul
                    pen = self.penalty(q2, f2)
                    if pen is None:
                        continue
                    wd = WOOD_DIR[f]
                    if f2 == f:
                        c = L * (1.0 if f == "up" else 2.0) + (1.0 if f != "up" and dot(d, wd) != 0 else 0.0)
                    else:
                        c = max(L, 1.0) * 1.5 + TURN
                    nc = cost + c + pen
                    if nc < best.get((q2, f2), 1e18):
                        best[(q2, f2)] = nc
                        back[(q2, f2)] = node
                        via.pop((q2, f2), None)
                        heapq.heappush(frontier, (nc + self.h(q2, qg), nc, (q2, f2)))
        self.nodes, hauls = [], []
        node = end
        while node is not None:
            self.nodes.append(node)
            if node in via:
                self.nodes += via[node][::-1]
                hauls.append(via[node][-1])
            node = back.get(node)
        self.nodes.reverse()
        j = next((k for k, (q, f) in enumerate(self.nodes) if not (f == "up" and self.on_ground(q))), 0)
        self.nodes = self.nodes[max(0, j - 1):]   # the walk over the ground is the game's: from his last step on it
        self.overs = [(self.nodes.index(e), fit(*e)) for e in hauls[::-1] if e in self.nodes]

    @staticmethod
    def on_ground(q):
        """Standing on the ground, not on the tree (its root steps are the tree's: the survey's other solids)."""
        return q[1] == 0

    @staticmethod
    def h(q, g):
        return math.sqrt(sum((a - b) ** 2 for a, b in zip(q, g)))

    def open(self, q):
        return not self.tree.wood(*q) and not leafy(self.tree, q)

    def penalty(self, q, f):
        """None where he cannot be (in wood or leaves, no wood on that side, his back not clear), else the extra cost
        of being there (the bark not reaching his paws' lanes)."""
        key = (q, f)
        if key in self.memo:
            return self.memo[key]
        t, wd = self.tree, WOOD_DIR[f]
        out = None
        add = lambda a, b, k=1: (a[0] + k * b[0], a[1] + k * b[1], a[2] + k * b[2])
        (x0, x1), (z0, z1) = self.yard
        if (x0 <= q[0] < x1 and z0 <= q[2] < z1 and self.open(q) and t.wood(*add(q, wd)) and self.open(add(q, wd, -1)) and self.open(add(q, wd, -2))):
            if f == "up":
                out = 2.0 * min(sum(0 if t.wood(*add(add(q, wd), a, k)) else 1 for k in (-1, 1))
                                for a in ((1, 0, 0), (0, 0, 1)))
            else:
                lat = (wd[2], 0, -wd[0])
                out = 0.0
                for k, w in ((1, 4.0), (-1, 4.0), (2, 1.0), (-2, 1.0)):
                    if not t.wood(*add(add(q, wd), lat, k)):
                        out += w
                for k in (1, -1):   # his body is half a block wide: it needs a quarter open each side of his middle
                    if not self.open(add(q, lat, k)) or not self.open(add(add(q, lat, k), wd, -1)):
                        out = None
                        break
        self.memo[key] = out
        return out

    def points(self):
        """The way as (a point on the wood's surface, his back there): blocks."""
        out = []
        for q, f in self.nodes:
            n = [-v for v in WOOD_DIR[f]]
            mid = [(v + 0.5) / 4 for v in q]
            out.append((vsub(mid, sc(n, 0.125)), n))
        return out


# --- the line his body rides ------------------------------------------------------------------------------------------
class Rail:
    """A smooth line laid on the wood along a tree's way: at arc length s (blocks) a point on the wood's surface, the
    way out of the wood there (his back) and the way along (his head), sampled every half pixel."""

    STEP = PX / 2

    def __init__(self, tree, way, lead=1.25, tube=None):
        """way: [(a point on the wood's surface, his back there)], as Way.points gives it; tube: his body's cross-section
        (Gaits.tube), to keep it out of the wood."""
        self.tree = tree
        pts = [list(p) for p, n in way]
        nrm = [list(n) for p, n in way]
        if lead > 0:   # the walk in: over flat ground, from as near out from the bark he first clings to as it lets
            cl = next((n for p, n in way if abs(n[1]) < 0.7), None)
            want = unit([cl[0], 0.0, cl[2]]) if cl else unit([pts[0][0] - pts[1][0], 0.0, pts[0][2] - pts[1][2]])
            best = None
            for k in range(8):
                out = [math.cos(k * math.pi / 4), 0.0, math.sin(k * math.pi / 4)]
                ground = []
                for j in range(8, 0, -1):   # out to half a body length past the walk in, for his hind feet
                    p = vadd(pts[0], sc(out, (lead + 0.5) * j / 8))
                    hit = tree.cast([p[0], pts[0][1] + 0.4, p[2]], [0.0, -1.0, 0.0], 0.8)
                    ground.append(hit["at"] if hit and abs(hit["at"][1] - pts[0][1]) < 0.05 else None)
                if all(ground) and (best is None or dot(out, want) > best[0]):
                    best = (dot(out, want), [g for g, j in zip(ground, range(8, 0, -1)) if j * (lead + 0.5) / 8 <= lead])
            if best:
                pts = best[1] + pts
                nrm = [list(UP)] * len(best[1]) + nrm
        smooth = self.gauss(pts, 2.5)
        dense = self.resample(smooth, self.STEP)
        backs = []
        for p in dense:   # each dense point's back from the way's nearest step
            k = min(range(len(pts)), key=lambda j: (pts[j][0] - p[0]) ** 2 + (pts[j][1] - p[1]) ** 2 + (pts[j][2] - p[2]) ** 2)
            backs.append(nrm[k])
        backs = self.gauss(backs, 14, unit_out=True)
        on = dense   # the way's steps lie on the wood; smoothed, the line runs through a staircase's middle
        self.pts = on
        self.backs = backs
        self.measure()
        if tube:
            self.clear(tube)

    def measure(self):
        self.s = [0.0]
        for a, b in zip(self.pts, self.pts[1:]):
            self.s.append(self.s[-1] + vlen(vsub(b, a)))
        self.length = self.s[-1]

    def clear(self, tube):
        """His body as a tube along the line, its cross-section at each point (tube(stand): half its width, and how far
        off the line its belly and back are, px): where wood pokes into it (wood beside his way, a step's corner the
        smoothed line cuts) the line moves sideways or out just as far as clears it, the moves smoothed along."""
        moves = []
        tries = sorted(((a * 0.5, b * 0.5) for a in range(-8, 9) for b in range(0, 7)), key=lambda m: abs(m[0]) + 2 * m[1])
        for i, p in enumerate(self.pts):
            s = self.s[i]
            _, n, t = self.at(s)
            l = cross(t, n)
            half, lo, hi = tube(self.stand(s))
            grid = [(x * half / 3, lo + (hi - lo) * y / 5) for x in range(-3, 4) for y in range(6)]
            got = (0.0, 0.0)
            for a, b in tries:
                if not any(self.tree.solid(vadd(p, vadd(sc(l, (x + a) * PX), sc(n, (y + b) * PX)))) for x, y in grid):
                    got = (a, b)
                    break
            moves.append(vadd(sc(l, got[0] * PX), sc(n, got[1] * PX)))
        moves = self.gauss(moves, 8)
        moves[0], moves[-1] = [0.0, 0.0, 0.0], [0.0, 0.0, 0.0]
        self.pts = [vadd(p, m) for p, m in zip(self.pts, moves)]
        self.measure()

    @staticmethod
    def gauss(pts, sigma, unit_out=False):
        k = int(3 * sigma) + 1
        w = [math.exp(-0.5 * (i / sigma) ** 2) for i in range(-k, k + 1)]
        out = []
        for i in range(len(pts)):
            acc, tw = [0.0, 0.0, 0.0], 0.0
            for j, wj in zip(range(i - k, i + k + 1), w):
                if 0 <= j < len(pts):
                    acc = vadd(acc, sc(pts[j], wj))
                    tw += wj
            v = sc(acc, 1.0 / tw)
            out.append(unit(v) if unit_out else v)
        if not unit_out:   # the ends held where the way starts and stops
            out[0], out[-1] = list(pts[0]), list(pts[-1])
        return out

    @staticmethod
    def resample(pts, step):
        out = [list(pts[0])]
        carry = 0.0
        for a, b in zip(pts, pts[1:]):
            seg = vlen(vsub(b, a))
            d = step - carry
            while d <= seg:
                out.append(lerpv(a, b, d / seg))
                d += step
            carry = seg - (d - step)
        if vlen(vsub(out[-1], pts[-1])) > 1e-6:
            out.append(list(pts[-1]))
        return out

    def wood_side(self, p):
        """The way out of the wood near p: away from the wood's quarters within half a block, nearer ones weighing more."""
        q = [math.floor(v * 4) for v in p]
        acc = [0.0, 0.0, 0.0]
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                for dz in range(-2, 3):
                    if self.tree.wood(q[0] + dx, q[1] + dy, q[2] + dz):
                        c = [(q[0] + dx + 0.5) / 4, (q[1] + dy + 0.5) / 4, (q[2] + dz + 0.5) / 4]
                        d = vsub(p, c)
                        L = vlen(d)
                        acc = vadd(acc, sc(d, 1.0 / max(L, 0.05) ** 3))
        return unit(acc) if vlen(acc) > 1e-9 else list(UP)

    def at(self, s):
        """(surface point, his back, his head's way) at arc length s: the head's way along the line, the back square to
        it (up a sloping limb his back tips with it)."""
        s = max(0.0, min(self.length, s))
        i = min(int(s / self.STEP), len(self.pts) - 2)
        while i > 0 and self.s[i] > s:
            i -= 1
        while i < len(self.pts) - 2 and self.s[i + 1] < s:
            i += 1
        f = (s - self.s[i]) / max(self.s[i + 1] - self.s[i], 1e-9)
        p = lerpv(self.pts[i], self.pts[i + 1], f)
        n = unit(lerpv(self.backs[i], self.backs[i + 1], f))
        a, b = max(0, i - 4), min(len(self.pts) - 1, i + 5)
        t = unit(vsub(self.pts[b], self.pts[a]))
        n = unit(vsub(n, sc(t, dot(n, t))))
        return p, n, t

    def stand(self, s):
        """How much he stands rather than clings at s: 0 on the bark (his back level), 1 on top of the wood."""
        return smoothstep(0.35, 0.75, self.at(s)[1][1])

    def frame(self, s):
        """The rail's own frame at s, on the line (the climb puts his frame over it at the gait's height)."""
        p, n, t = self.at(s)
        return P.frame(p, t, n)


def route_for(tree, gaits):
    """His way up a surveyed tree in pieces, split at each haul over an edge (the way goes from a face onto a top only
    there, where the over key pose fits): each piece its own rail (a rail never flows round the edge he hauls over), with
    the haul it begins with (the one the piece before ends with) and the one it ends with. None where there is no way
    with hauls (an edge nowhere fits)."""
    path = tree.t["roomy"]["path"]
    way = Way(tree, path[0], path[-1], fit=lambda q, f: gaits.over_at(tree, q, f))
    if not way.nodes:
        return None
    pts = way.points()
    k = next((i for i, (q, f) in enumerate(way.nodes) if not (f == "up" and way.on_ground(q))), 0)
    pieces, a, begin = [], k, None
    for i, fit in way.overs + [(len(pts) - 1, None)]:
        pieces.append({"rail": Rail(tree, pts[a:i + 1], lead=0, tube=gaits.tube), "begin": begin, "finish": fit,
                       "nodes": way.nodes[a:i + 1]})
        a, begin = i + 1, fit
    return pieces


def rail_for(tree, gaits=None):
    """The rail up a surveyed tree: his own way from the survey's start to its end, from where he leaves the ground
    (he rears up there first: the rear key pose, put at the rail's foot by the climb), kept clear for his body."""
    path = tree.t["roomy"]["path"]
    way = Way(tree, path[0], path[-1])
    k = next((i for i, (q, f) in enumerate(way.nodes) if not (f == "up" and way.on_ground(q))), 0)
    return Rail(tree, way.points()[k:], lead=0, tube=gaits.tube if gaits else None)


# --- turns as quaternions (for a paw's turn between two holds) ---------------------------------------------------------
def quat(m):
    tr = m[0][0] + m[1][1] + m[2][2]
    if tr > 0:
        s = math.sqrt(tr + 1.0) * 2
        q = [0.25 * s, (m[2][1] - m[1][2]) / s, (m[0][2] - m[2][0]) / s, (m[1][0] - m[0][1]) / s]
    elif m[0][0] > m[1][1] and m[0][0] > m[2][2]:
        s = math.sqrt(1.0 + m[0][0] - m[1][1] - m[2][2]) * 2
        q = [(m[2][1] - m[1][2]) / s, 0.25 * s, (m[0][1] + m[1][0]) / s, (m[0][2] + m[2][0]) / s]
    elif m[1][1] > m[2][2]:
        s = math.sqrt(1.0 + m[1][1] - m[0][0] - m[2][2]) * 2
        q = [(m[0][2] - m[2][0]) / s, (m[0][1] + m[1][0]) / s, 0.25 * s, (m[1][2] + m[2][1]) / s]
    else:
        s = math.sqrt(1.0 + m[2][2] - m[0][0] - m[1][1]) * 2
        q = [(m[1][0] - m[0][1]) / s, (m[0][2] + m[2][0]) / s, (m[1][2] + m[2][1]) / s, 0.25 * s]
    return q


def quat_mat(q):
    w, x, y, z = q
    return [[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)],
            [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
            [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]


def slerp(ma, mb, t):
    a, b = quat(ma), quat(mb)
    d = sum(x * y for x, y in zip(a, b))
    if d < 0:
        b, d = [-v for v in b], -d
    if d > 0.9995:
        q = [x + (y - x) * t for x, y in zip(a, b)]
    else:
        th = math.acos(d)
        sa, sb = math.sin((1 - t) * th) / math.sin(th), math.sin(t * th) / math.sin(th)
        q = [x * sa + y * sb for x, y in zip(a, b)]
    L = math.sqrt(sum(v * v for v in q))
    return quat_mat([v / L for v in q])


# --- the gaits, from step 1's approved key poses ------------------------------------------------------------------------
# Each gait's leg shapes come from the key poses (his paws' height under him, each paw's place across him, its claws'
# hook and splay, which way its elbow or knee points, the spine, the tail, the face); only the timing is my pick.
# The hitch up the bark is the key poses' own story: the front paws hold high (climb_reach's spots) while both hind feet
# come up under him (climb_gather's), the back arched; then the hind feet push him up a stride (from the gather's hind
# spots to the reach's) while the front paws reach again in turn. On a limb, a careful walk: each paw's home (where it
# is at the middle of its hold) is the middle of the stretch along him where its leg passes every leg check at
# limb_walk's height (measured when the gaits are made), and the stride is what the shortest stretch allows.
KEYS = {"cling": ["climb_reach", "climb_gather"], "stand": ["limb_walk"]}
TIMING = {   # my picks: the cycle (ticks), each paw's swing (start, length as parts of the cycle) up and backing down,
    # and when in the cycle his body moves (eased from start to end; None: evenly all through it)
    "cling": {"cycle": 16, "move": (0.0, 0.4),   # the push, then the front paws reach in turn, then the gather
              "up": {"fl": (0.2, 0.24), "fr": (0.46, 0.24), "hl": (0.76, 0.24), "hr": (0.76, 0.24)},
              "down": {"hl": (0.2, 0.24), "hr": (0.46, 0.24), "fl": (0.72, 0.14), "fr": (0.86, 0.14)}},   # tail first: the front paws one after the other (three always holding)
    "stand": {"cycle": 14, "move": None,   # a careful walk, one paw at a time
              "up": {"hl": (0.0, 0.25), "fl": (0.25, 0.25), "hr": (0.5, 0.25), "fr": (0.75, 0.25)},
              "down": {"fr": (0.0, 0.25), "hr": (0.25, 0.25), "fl": (0.5, 0.25), "hl": (0.75, 0.25)}},
}
GATHER = (0.76, 1.0)   # the hitch's back arches as the hind feet come up, and straightens through the push
MARGIN = (88.0, 48.0, 53.0)   # a planned hold keeps its wrist this far inside the checks' lines (90 / 50 / 55)
REACH_USE = 0.94              # and its leg no longer than this much of its length (the solver's limit is 0.985)
SWING_OUT = 1.5               # on the bark a swinging paw goes out round his side, px at the middle of its swing
STRIDE_USE = 0.85             # the stride uses this much of the shortest comfortable stretch
CLEAR = 1.0                   # a swinging paw's lift off the wood at the middle of its swing, px
CURL = 25.0                   # its claws curled in mid-swing, degrees
WRIST = (85.0, 45.0, 50.0)    # a swinging paw hangs from its forearm inside these
CHEST_AHEAD, HIPS_BEHIND, NECK_AHEAD = 4.35 * PX, 5.0 * PX, 8.0 * PX
TRIES = [(dx, dz) for dz in (0, -0.5, 0.5, -1.0, 1.0, -1.5, 1.5, -2.0, 2.0) for dx in (0, -0.5, 0.5, -1.0, 1.0)]


def mix(a, b, t):
    """Two lists of numbers (or of lists) blended."""
    return [mix(x, y, t) if isinstance(x, (list, tuple)) else lerp(x, y, t) for x, y in zip(a, b)]


def progress(ph, move):
    """How far through its strides the body is at ph (0 to 1 a cycle, past 1 into the next ones)."""
    k = math.floor(ph)
    f = ph - k
    return k + (f if move is None else smoothstep(move[0], move[1], f))


def leg_excess(rig, pose, tag, wrist_m, R_m, pole):
    """How far a leg reaching wrist_m with its paw turned R_m is past the checks' lines (0: comfortable): its reach past
    REACH_USE of the leg (px, weighted: a planted paw keeps a little reach in hand for his body's small moves), the
    elbow or knee bent past 150 degrees or pointing forward, the wrist's three turns past MARGIN."""
    paw = LEGS[tag][2]
    leg = rig.legs[tag]
    sh = rig.bone_world(pose, LEGS[tag][0])[0]
    e = 20.0 * max(0.0, vlen(vsub(wrist_m, sh)) - REACH_USE * (leg["l0"] + leg["l1"]))
    rig.solve_leg_exact(pose, tag, wrist_m, pole=pole)
    P.set_paw(rig, pose, tag, R_m)
    e += 20.0 * max(0.0, vlen(vsub(rig.bone_world(pose, paw)[0], wrist_m)) - 0.05)
    flex, bend, off, _ = P.leg_angles(rig, pose, tag)
    e += max(0.0, flex - 150.0)
    if off >= 0.3 and bend < -0.25:
        e += 30.0 + 100.0 * (-0.25 - bend)
    w = pose[paw]["rotation"]
    return e + sum(max(0.0, abs(v) - m) for v, m in zip(w, MARGIN))


def mix_spine(a, b, t):
    """Two key spines (their bones, tail, face) blended."""
    sp = {k: mix(a["spine"].get(k, [0, 0, 0]), b["spine"].get(k, [0, 0, 0]), t)
          for k in set(a["spine"]) | set(b["spine"])}
    tail = [mix(x, y, t) for x, y in zip(a["tail"], b["tail"])] if a["tail"] and b["tail"] else list(a["tail"] or b["tail"])
    face = {}
    for k in set(a["face"]) | set(b["face"]):
        x, y = a["face"].get(k, b["face"].get(k)), b["face"].get(k, a["face"].get(k))
        face[k] = tuple(mix(x, y, t)) if isinstance(x, (list, tuple)) else lerp(x, y, t)
    return {"spine": sp, "tail": tail, "face": face}


def mirror(k):
    out = dict(k)
    out["at"] = [-k["at"][0]] + list(k["at"][1:])
    if "pole" in k:
        out["pole"] = [-k["pole"][0]] + list(k["pole"][1:])
    return out


class Gaits:
    """The two gaits made from the key poses: for each ("cling" on the bark, "stand" on top of a limb) his paws' height
    under him (settle), his frame's height over the line of the wood (h), each paw's place across him, hook, splay,
    pole, home and comfortable stretch, the key spines, and the stride."""

    def __init__(self, badger):
        self.badger = badger
        rig = badger.rig
        samples = json.loads(P.SAMPLES.read_text(encoding="utf-8"))
        trees = [P.Tree(samples[i]) for i in P.PICKED]
        names = sum(KEYS.values(), []) + ["rear", "over"]
        specs = {sp["name"]: sp for sp in P.specs(trees) if sp["name"] in names}
        # the rear at the foot, kept as it stands to its face (posed on tree 0's west face, x = -1, its ground y = 0),
        # so it can be put at any face's foot
        self.rear = specs["rear"]
        fr = self.rear["frame"]
        self.rear_rel = self.kept(fr, [-1.0, 0.0, fr.at[2]], [-1.0, 0.0, 0.0])
        self.rear_spine = {"spine": self.rear.get("spine", {}), "tail": self.rear.get("tail", ()),
                           "face": self.rear.get("face", {})}
        # the haul over an edge, kept as it stands to its edge (posed on tree 0's north face, z = -2, at the trunk's top,
        # y = 9), its paws given in his own frame, so it can be put at any edge
        ov = specs["over"]
        fr = ov["frame"]
        paws = {}
        for tag, g in ov["paws"].items():
            g = dict(g)
            for k in ("at", "onto", "toe", "sole", "lay"):
                if k + "_w" in g:
                    v = g.pop(k + "_w")
                    g[k] = fr.model(v) if k == "at" else fr.to_model(v)
            paws[tag] = g
        self.over = dict(ov, paws=paws)
        self.over_rel = self.kept(fr, [fr.at[0], 9.0, -2.0], [0.0, 0.0, -1.0])
        self.over_spine = {"spine": ov.get("spine", {}), "tail": ov.get("tail", ()), "face": ov.get("face", {})}
        self.fits = {}
        rest = [q for b in ("waist", "chest", "hips") for q, k in badger.points({}, b)]   # his body's cross-section
        self.torso = (max(abs(q[0]) for q in rest), min(q[1] for q in rest), max(q[1] for q in rest))
        self.g = {}
        for state, keys in KEYS.items():
            built = [(specs[k], P.pose_of(specs[k], trees[specs[k]["tree"]], badger)) for k in keys]
            ys = [g["wrist"][1] for sp, md in built for g in md["grips"].values() if "hit" in g]
            paws = {}
            for tag in LEGS:
                pair = tag[0] + ("r" if tag[1] == "l" else "l")
                ks = [sp["paws"][tag] if "at" in sp["paws"][tag] else mirror(sp["paws"][pair]) for sp, md in built]
                if state == "cling":   # a paw keeps its turn while it holds: the one of the pose it lands in
                    ks = [ks[0 if tag[0] == "f" else 1]]
                side = 1.0 if tag[1] == "l" else -1.0
                paws[tag] = {"x": side * sum(abs(k["at"][0]) for k in ks) / len(ks),
                             "hook": sum(k.get("hook", 0.0) for k in ks) / len(ks),
                             "splay": sum(k.get("splay", 0.0) for k in ks) / len(ks),
                             "pole": ks[0].get("pole", rig.legs[tag]["pole"])}
            spines = [{"spine": sp.get("spine", {}), "tail": sp.get("tail", ()), "face": sp.get("face", {})}
                      for sp, md in built]
            self.g[state] = {"settle": sum(ys) / len(ys), "paws": paws, "spines": spines}
        self.spines = {"reach": self.g["cling"]["spines"][0], "gather": self.g["cling"]["spines"][1],
                       "walk": self.g["stand"]["spines"][0]}
        for state, g in self.g.items():
            seats = []
            t = TIMING[state]
            travel = {tag: progress(a + 1.0, t["move"]) - progress(a + ln, t["move"]) for tag, (a, ln) in t["up"].items()}
            if state == "cling":   # the key poses' own stride: the hind feet from the gather's spots to the reach's
                kz = lambda k, tag: specs[KEYS["cling"][k]]["paws"][tag]["at"][2]
                g["stride"] = sum(kz(0, tag) - kz(1, tag) for tag in ("hl", "hr")) / 2
            for tag, p in g["paws"].items():
                p["R"] = self.turn(state, tag, [0.0, 1.0, 0.0])
                seats.append(self.seat_height(tag, p["R"]))
                if state == "cling":   # lands where the key pose has it: the front paws high, the hind feet gathered
                    land = specs[KEYS["cling"][0 if tag[0] == "f" else 1]]["paws"][tag]["at"][2]
                    p["run"] = (land, land + g["stride"] * travel[tag])
                    p["home"] = land + g["stride"] * travel[tag] / 2
                    continue
                ok = None
                for k in range(len(g["spines"])):   # comfortable in every key spine of the gait
                    zs = set()
                    for i in range(-48, 49):
                        z = i * 0.25
                        if leg_excess(rig, self.template(state, k), tag, [p["x"], g["settle"], z], p["R"], p["pole"]) == 0:
                            zs.add(i)
                    ok = zs if ok is None else ok & zs
                runs, cur = [], None
                for i in sorted(ok):
                    if cur and i == cur[1] + 1:
                        cur[1] = i
                    else:
                        cur = [i, i]
                        runs.append(cur)
                a, b = max(runs, key=lambda r: r[1] - r[0]) if runs else (0, 0)
                p["run"] = (a * 0.25, b * 0.25)
                p["home"] = (a + b) * 0.125
            g["h"] = sum(seats) / len(seats) - g["settle"]   # his feet's level over the wood's line (minus: behind it)
            if state == "stand":
                g["stride"] = STRIDE_USE * min((p["run"][1] - p["run"][0]) / travel[tag] for tag, p in g["paws"].items())
            g["travel"] = {tag: g["stride"] * f for tag, f in travel.items()}   # each paw's way back under him, px

    def turn(self, state, tag, n_m):
        p = self.g[state]["paws"][tag]
        side = 1.0 if tag[1] == "l" else -1.0
        return P.paw_turn(n_m, [0.0, 0.0, -1.0], splay=side * p["splay"], hook=p["hook"])

    def seat_height(self, tag, R_m):
        """How high a paw turned R_m holds its wrist over flat wood (pads on it, claws in up to 0.6 px), px."""
        b = self.badger
        paw = LEGS[tag][2]
        piv = b.bones[paw]["pivot"]
        lows = [(mat_vec(R_m, vsub(q, piv))[1], k) for q, k in b.pts[paw]]
        pad = min(v for v, k in lows if k == "pad")
        claw = min([v for v, k in lows if k == "claw"] + [pad])
        return max(-pad, -claw - 0.6)

    def template(self, state, k=0):
        """A pose with only the spine of the gait's k-th key pose (for measuring legs)."""
        sp = self.g[state]["spines"][k]["spine"]
        return {b: {"rotation": list(r)} for b, r in sp.items()}

    def tube(self, st):
        """His body's cross-section where he stands st (0 clinging, 1 standing): half its width, and how far off the
        line of the wood its belly and back are (px)."""
        h = self.blend(st)["h"]
        return self.torso[0], self.torso[1] + h, self.torso[2] + h

    @staticmethod
    def kept(fr, at, n):
        """A key pose's frame as it stands to a place on a face (at; n: out of the face): its origin, head and back in
        (out of the face, up, along it)."""
        l = cross(n, UP)
        on = lambda v: [dot(v, n), v[1], dot(v, l)]
        return on(vsub(fr.at, at)), on(fr.to_world([0.0, 0.0, -1.0])), on(fr.to_world([0.0, 1.0, 0.0]))

    @staticmethod
    def put(rel, at, n):
        """A frame kept by kept() put at another place on another face."""
        l = cross(n, UP)
        back = lambda c: vadd(vadd(sc(n, c[0]), sc(UP, c[1])), sc(l, c[2]))
        return P.frame(vadd(at, back(rel[0])), back(rel[1]), back(rel[2]))

    def rear_on(self, foot, n):
        """The rear key pose at another face's foot (foot: the face at the ground under his middle; n: out of it)."""
        return dict(self.rear, frame=self.put(self.rear_rel, foot, n))

    def over_at(self, tree, q, f):
        """The haul over the edge above his belly's quarter q on a face (the wood on side f): the over key pose put at
        that edge (the face's plane, the wood's top, his quarter's middle along it), its paws on the tree's real top and
        face; with its holds, poles and spine, or None where it does not pass every check there. Kept per tree."""
        key = (id(tree), q, f)
        if key not in self.fits:
            wd = WOOD_DIR[f]
            n = [-float(v) for v in wd]
            E = [(q[i] + (1 if wd[i] > 0 else 0)) / 4 if wd[i] else (q[i] + 0.5) / 4 for i in range(3)]
            E[1] = (q[1] + 1) / 4
            spec = dict(self.over, frame=self.put(self.over_rel, E, n))
            made = P.build_pose(spec, tree, self.badger)
            out = None
            if all("hit" in g for g in made["grips"].values()) and all(
                    r["ok"] for r in P.check(spec, made, tree, self.badger)):
                fr, rig = spec["frame"], self.badger.rig
                out = {"frame": fr, "spec": spec, "edge": E, "n": n, "spine": self.over_spine,
                       "waist": fr.world(rig.bone_world(made["pose"], "waist")[0]),
                       "holds": {tag: {"wrist": fr.world(g["wrist"]), "R": mat_mul(fr.m, g["R"]), "n": g["n"]}
                                 for tag, g in made["grips"].items()},
                       "poles": {tag: g.get("pole", rig.legs[tag]["pole"]) for tag, g in spec["paws"].items()}}
            self.fits[key] = out
        return self.fits[key]

    def blend(self, st):
        """The gait's numbers at st (0 clinging, 1 standing): settle, h, and each paw's x, home, hook, splay, pole."""
        c, s = self.g["cling"], self.g["stand"]
        out = {"settle": lerp(c["settle"], s["settle"], st), "h": lerp(c["h"], s["h"], st), "paws": {}}
        for tag in LEGS:
            a, b = c["paws"][tag], s["paws"][tag]
            out["paws"][tag] = {k: (mix(a[k], b[k], st) if isinstance(a[k], (list, tuple)) else lerp(a[k], b[k], st))
                                for k in ("x", "home", "hook", "splay", "pole")}
        return out

    def report(self):
        for state, g in self.g.items():
            print("%s: settle %.2f px, frame %.2f px over the line, stride %.2f px" % (state, g["settle"], g["h"],
                                                                                    g["stride"]))
            for tag, p in g["paws"].items():
                print("   %s x %5.2f home %5.2f (comfortable %5.2f to %5.2f) hook %4.1f splay %4.1f pole %s" % (
                    tag, p["x"], p["home"], p["run"][0], p["run"][1], p["hook"], p["splay"],
                    [round(v, 2) for v in p["pole"]]))


class Climb:
    """One way along a rail, up (s rising) or down (backing, s falling), tick by tick."""

    def __init__(self, tree, badger, rail, gaits, down=False, part=None):
        self.tree, self.badger, self.rail, self.gaits, self.down = tree, badger, rail, gaits, down
        self.dir = -1.0 if down else 1.0
        a, b = part or (0.0, rail.length)   # a stretch of the rail only (for trying a piece)
        self.start, self.end = (b, a) if down else (a, b)
        self.cycles = []
        t, s = 0, self.start
        self.rear = None if down or a > 0 else self.rear_at_foot()
        if self.rear:   # reared at the foot, sniffing; then both hind feet jump up onto the bark under him
            s = self.rear["s"]
            self.cycles.append({"t0": 0, "s0": s, "gait": "cling", "cycle": TIMING["cling"]["cycle"], "dist": 0.0,
                                "start": True})
            t = TIMING["cling"]["cycle"]
        while (self.end - s) * self.dir > 1e-4:
            look = s + self.dir * 0.5 * gaits.g["stand"]["stride"] * PX
            gait = "stand" if self.rail.stand(look) >= 0.5 else "cling"
            tm = TIMING[gait]
            dist = min(gaits.g[gait]["stride"] * PX, (self.end - s) * self.dir)
            self.cycles.append({"t0": t, "s0": s, "gait": gait, "cycle": tm["cycle"], "dist": dist})
            s += self.dir * dist
            t += tm["cycle"]
        last = self.cycles[-1]["gait"] if self.cycles else "stand"
        self.cycles.append({"t0": t, "s0": s, "gait": last, "cycle": TIMING[last]["cycle"], "dist": 0.0})   # settle
        self.ticks = t + TIMING[last]["cycle"] + 4
        self.swings = {tag: [] for tag in LEGS}
        for c in self.cycles:
            for tag, (a, ln) in TIMING[c["gait"]]["down" if down else "up"].items():
                if c.get("start") and tag[0] == "f":   # the front paws already on the bark, as high as he reaches
                    continue
                ts = c["t0"] + round(a * c["cycle"])   # on whole ticks: a paw is up or down, never 0.99 of a swing
                self.swings[tag].append({"ts": ts, "te": ts + round(ln * c["cycle"])})
        self.plan()

    def rear_at_foot(self):
        """Where the rail starts at a face's foot: the rear key pose put there (its paws on this tree's real ground and
        bark), and how far up the rail his body is once both hind feet have come up (his front paws then where the
        hitch's reach has them). None where the rail does not start at a foot, or a paw finds nothing to hold."""
        p0, n0, t0 = self.rail.at(0.0)
        if p0[1] > 0.75 or abs(n0[1]) > 0.5:
            return None
        n = unit([n0[0], 0.0, n0[2]])
        spec = self.gaits.rear_on([p0[0], 0.0, p0[2]], n)
        made = P.build_pose(spec, self.tree, self.badger)
        fr = spec["frame"]
        holds = {}
        for tag, g in made["grips"].items():
            if "hit" not in g:
                return None
            holds[tag] = {"wrist": fr.world(g["wrist"]), "R": mat_mul(fr.m, g["R"]), "n": g["n"]}
        front = sc(vadd(holds["fl"]["wrist"], holds["fr"]["wrist"]), 0.5)
        want = sum(self.gaits.g["cling"]["paws"][t]["run"][0] for t in ("fl", "fr")) / 2
        s = 0.0
        for _ in range(4):
            s = max(0.0, s + (want - self.frame(s).model(front)[2]) * PX)
        return {"frame": fr, "spec": spec, "holds": holds, "s": s,
                "poles": {tag: g.get("pole", self.badger.rig.legs[tag]["pole"]) for tag, g in spec["paws"].items()}}

    def reared(self, t):
        """How much he is still in the rear at tick t: 1 till the first gather, 0 once his hind feet are on the bark."""
        if not self.rear or t >= self.cycles[0]["cycle"]:
            return 0.0
        return 1.0 - smoothstep(GATHER[0], GATHER[1], t / self.cycles[0]["cycle"])

    def planned(self, t):
        """His planned frame at tick t: on the rail (frame), or the rear's as he rises from it."""
        f = self.frame(self.s_at(t))
        r = self.reared(t)
        if r <= 0.0:
            return f
        g = self.rear["frame"]
        return P.Frame(lerpv(f.at, g.at, r), *[list(c) for c in zip(*slerp(f.m, g.m, r))])

    def pole(self, tag, t):
        pl = self.gaits.blend(self.state(self.s_at(t)))["paws"][tag]["pole"]
        r = self.reared(t)
        return mix(pl, self.rear["poles"][tag], r) if r > 0.0 else pl

    def cycle_at(self, t):
        for i in range(len(self.cycles) - 1, -1, -1):
            if t >= self.cycles[i]["t0"]:
                return i, min(1.0, (t - self.cycles[i]["t0"]) / self.cycles[i]["cycle"])
        return 0, 0.0

    def s_at(self, t):
        """Where his middle is on the rail at tick t: each cycle's stride, moving when its gait moves him."""
        i, ph = self.cycle_at(t)
        c = self.cycles[i]
        return c["s0"] + self.dir * c["dist"] * progress(ph, TIMING[c["gait"]]["move"])

    def gather(self, t):
        """How far the hitch's back is arched at tick t: up as the hind feet come up, down again through the push."""
        i, ph = self.cycle_at(t)
        if self.cycles[i]["gait"] != "cling":
            return 0.0
        if ph >= GATHER[0]:
            return smoothstep(GATHER[0], GATHER[1], ph)
        if i > 0 and self.cycles[i - 1]["gait"] == "cling":
            m = TIMING["cling"]["move"]
            return 1.0 - smoothstep(m[0], m[1], ph)
        return 0.0

    def key_spine(self, t):
        """The key poses' spine at tick t: the reach and the gather on the bark, the limb walk's on a limb."""
        sp = self.gaits.spines
        cl = mix_spine(sp["reach"], sp["gather"], self.gather(t))
        k = mix_spine(cl, sp["walk"], self.state(self.s_at(t)))
        r = self.reared(t)
        return mix_spine(k, self.gaits.rear_spine, r) if r > 0.0 else k

    def state(self, s):
        return self.rail.stand(s)

    def frame(self, s):
        """His planned frame at s: on the rail, his feet's level h px over the line of the wood."""
        p, n, t = self.rail.at(s)
        return P.frame(vadd(p, sc(n, self.gaits.blend(self.state(s))["h"] * PX)), t, n)

    def hold(self, tag, t_land, t_lift):
        """A paw's hold, chosen on the real wood before he moves (footholds first): spots round its home with his middle
        halfway through the hold are dropped onto the wood along his down, the paw laid on the line's smoothed surface
        there (the rail's back where the paw is: flat on the bark, along a sloping limb gripping its steps' edges, as
        the key poses lay it) and seated on the real quarters (lifted till no pad is in a step's edge). Each is scored
        by whether his leg is comfortable reaching it from where his body is when the paw lands (s_land) and when it
        lifts (s_lift), then by how far it is from home, how far it sits off the key poses' height, and how far it was
        lifted. Its wrist and turn in the world."""
        tree, rig = self.tree, self.badger.rig
        s_land, s_lift = self.s_at(t_land), self.s_at(t_lift)
        s = 0.5 * (s_land + s_lift)
        fr = self.frame(s)
        st = self.state(s)
        gb = self.gaits.blend(st)
        p = gb["paws"][tag]
        ends = []
        for t in (t_land, (t_land + t_lift) // 2, t_lift):
            tpl = {b: {"rotation": list(r)} for b, r in self.key_spine(t)["spine"].items()}
            ends.append((self.planned(t), tpl, self.pole(tag, t)))
        best = None
        lie = gb["settle"] + gb["h"]   # how high the key poses hold a wrist over the line of the wood, px
        for dx, dz in TRIES:
            # the paw's own place along the rail (over an edge the front paws are on top while his middle is on the
            # face below): looked for from there, down its back, the toes along the rail there
            q, n, t = self.rail.at(s - (p["home"] + dz) * PX)
            l = cross(t, n)
            hit = tree.cast(vadd(q, vadd(sc(l, (p["x"] + dx) * PX), sc(n, 5.0 * PX))), sc(n, -1.0), 0.75)
            if not hit or hit["what"] != "wood":
                continue
            n_m = fr.to_model(n)
            side = 1.0 if tag[1] == "l" else -1.0
            R_m = P.paw_turn(n_m, fr.to_model(t), splay=side * p["splay"], hook=p["hook"])
            wrist, lifted = self.seat(fr, tag, R_m, n_m, fr.model(hit["at"]))
            if lifted > 3.0 or self.gap(fr, tag, wrist, R_m, n) > 0.45:   # lifted off a step's edge clear of the bark
                continue
            w = fr.world(wrist)
            R_w = mat_mul(fr.m, R_m)
            bad = sum(leg_excess(rig, dict(tpl), tag, e.model(w), mat_mul(e.mt, R_w), pole) for e, tpl, pole in ends)
            off = dot(vsub(w, q), n) / PX - lie
            score = 10.0 * bad + dx * dx + dz * dz + 0.5 * off * off + 4.0 * lifted
            if best is None or score < best[0]:
                best = (score, w, R_w, n)
        if best is None:
            return None
        return {"wrist": best[1], "R": best[2], "n": best[3]}

    def seat(self, fr, tag, R_m, n_m, at_m):
        """A paw turned R_m set on the wood at at_m: its pads flat on it, claws in up to 0.6 px, lifted till no pad is in
        the wood (a step's edge): its wrist (model) and how much it was lifted (px)."""
        tree, badger = self.tree, self.badger
        paw = LEGS[tag][2]
        piv = badger.bones[paw]["pivot"]
        rel = [(mat_vec(R_m, vsub(q, piv)), k) for q, k in badger.pts[paw]]
        lows = [(dot(r, n_m), k) for r, k in rel]
        pad = min(v for v, k in lows if k == "pad")
        claw = min([v for v, k in lows if k == "claw"] + [pad])
        wrist = vadd(at_m, sc(n_m, max(-pad, -claw - 0.6)))
        n_w = fr.to_world(n_m)
        lifted = 0.0
        for _ in range(16):
            ins = [(tree.depth(fr.world(vadd(wrist, r)), n_w), k) for r, k in rel]
            lift = max([d - 0.05 for d, k in ins if k == "pad"] + [d - 0.6 for d, k in ins if k == "claw"] + [0.0])
            if lift <= 0.0 or lifted > 3.0:
                break
            wrist = vadd(wrist, sc(n_m, lift + 0.02))
            lifted += lift + 0.02
        return wrist, lifted

    def gap(self, fr, tag, wrist, R_m, n):
        """How far a seated paw's nearest point is off the wood along n, px (the checks' "touching")."""
        badger = self.badger
        piv = badger.bones[LEGS[tag][2]]["pivot"]
        return min(self.tree.height(fr.world(vadd(wrist, mat_vec(R_m, vsub(q, piv)))), n) for q, k in badger.pts[LEGS[tag][2]])

    def plan(self):
        """Every hold of every paw, before he moves: the first under him where he starts, then one each swing, and how
        far out round his side each swing goes (as far as SWING_OUT where the wood beside him leaves room)."""
        self.first = {}
        for tag in LEGS:
            sw = self.swings[tag]
            self.first[tag] = (self.rear["holds"][tag] if self.rear else
                               self.hold(tag, 0, sw[0]["ts"] if sw else self.ticks))
            last = self.first[tag]
            for k, w in enumerate(sw):
                w["to"] = self.hold(tag, w["te"], sw[k + 1]["ts"] if k + 1 < len(sw) else self.ticks) or last
                w["from"] = last
                for out in (1.0, 0.75, 0.5, 0.25, 0.0):   # the widest swing whose paw and leg stay out of the wood
                    w["out"] = out * SWING_OUT
                    if out == 0.0 or self.swing_room(tag, w) <= -0.1:
                        break
                last = w["to"]

    def swing_paw(self, tag, w, tick):
        """A swinging paw at tick (inside swing w): its wrist, turn and the wood's normal under it, world."""
        u = (tick - w["ts"]) / (w["te"] - w["ts"])
        e = smoothstep(0.0, 1.0, u)
        a, b = w["from"], w["to"]
        n = unit(vadd(a["n"], b["n"]))
        side = 1.0 if tag[1] == "l" else -1.0
        s = self.s_at(tick)
        wide = self.planned(tick).to_world([side * w["out"] * PX * (1.0 - self.state(s)), 0.0, 0.0])
        wrist = self.swing_at(a["wrist"], b["wrist"], n, u, wide, max(0.0, dot(a["n"], b["n"])))
        # the claws unhooked through the swing (toes lifted off the wood), hooking in again as it lands
        R = mat_mul(slerp(a["R"], b["R"], e), euler([-CURL * math.sin(math.pi * u), 0.0, 0.0]))
        return wrist, R, n

    def swing_room(self, tag, w):
        """How far a swing's leg goes past the checks' lines in the wood, px (the paw's 0.3, the lower leg's 0.5; the
        leg reached from his planned frame in the key spine, a tick at a time; minus: that much room left)."""
        rig, badger = self.badger.rig, self.badger
        lower, paw = LEGS[tag][1], LEGS[tag][2]
        worst = -9.0
        for tick in range(int(w["ts"]) + 1, int(math.ceil(w["te"]))):
            wrist, R, n = self.swing_paw(tag, w, tick)
            fr = self.planned(tick)
            pose = {b: {"rotation": list(r)} for b, r in self.key_spine(tick)["spine"].items()}
            rig.solve_leg_exact(pose, tag, fr.model(wrist), pole=self.pole(tag, tick))
            P.set_paw(rig, pose, tag, mat_mul(fr.mt, R))
            for bone, line in ((paw, 0.3), (lower, 0.5)):
                for q, k in badger.points(pose, bone):
                    worst = max(worst, self.tree.depth(fr.world(q)) - line)
            worst = max(worst, (P.leg_angles(rig, pose, tag)[0] - 150.0) / 10.0)   # nor the leg folded past its line
        return worst

    @staticmethod
    def swing_at(a, b, n, u, out, same=1.0):
        """A swinging paw at u (0 lifted, 1 set down) from wrist a to wrist b: up a step it rises first and then goes
        over, down a step it goes over first and then drops (never through the step's edge), CLEAR off the wood, and
        out round his side along out (world, blocks at the middle of the swing: on the bark lifting it straight off
        would put it into his chest). same: how far the two holds face the same way (1 one face, 0 across a corner,
        as the ground to the bark): across a corner the straight way between them is clear of both, and rising or
        lifting along their mean would put the paw into his body, so it goes straight."""
        ha, hb = dot(a, n), dot(b, n)
        e = smoothstep(0.1, 0.9, u)
        step = ha + (hb - ha) * (smoothstep(0.0, 0.5, u) if hb >= ha else smoothstep(0.5, 1.0, u))
        h = lerp(ha + (hb - ha) * e, step, same)
        p = lerpv(a, b, e)
        arc = math.sin(math.pi * u)
        return vadd(vadd(vsub(p, sc(n, dot(p, n))), sc(n, h + same * CLEAR * PX * arc)), sc(out, arc))

    def body(self, tick, sup, state):
        """His body's frame from the paws (as step 1's settle): his planned frame at the tick moved along his back till
        the paws' wrists sit at the key poses' height under him on average, and tipped nose up or down till the front
        pair sits as high as the hind pair; eased a quarter of the way each tick (state keeps the last). Reared, the
        rear key pose's own frame stands."""
        fr = self.planned(tick)
        s = self.s_at(tick)
        want = self.gaits.blend(self.state(s))["settle"]
        m = {t: fr.model(p) for t, p in sup.items()}
        of, oh = (m["fl"][1] + m["fr"][1]) / 2 - want, (m["hl"][1] + m["hr"][1]) / 2 - want
        span = max(4.0, (m["hl"][2] + m["hr"][2] - m["fl"][2] - m["fr"][2]) / 2)
        k = 1.0 - self.reared(tick)
        goal = (k * (of + oh) / 2, k * math.atan2(of - oh, span))
        state["v"] = goal if state.get("v") is None else tuple(a + (b - a) * 0.25 for a, b in zip(state["v"], goal))
        lift, tilt = state["v"]
        x, yy, z = [list(c) for c in zip(*fr.m)]
        c, sn = math.cos(tilt), math.sin(tilt)
        return fr, P.Frame(vadd(fr.at, sc(yy, lift * PX)), x, vadd(sc(yy, c), sc(z, sn)), vsub(sc(z, c), sc(yy, sn)))

    def run(self, every=1):
        """Every tick: the pose, its checks; returns the ticks (frame, bones, paws, faults)."""
        rig, badger, tree = self.badger.rig, self.badger, self.tree
        holds = dict(self.first)
        nxt = {tag: 0 for tag in LEGS}
        out, last_paw, state = [], {}, {}
        for tick in range(0, self.ticks + 1):
            s = self.s_at(tick)
            st = self.state(s)
            paws, sup = {}, {}
            for tag in LEGS:
                sw = self.swings[tag]
                while nxt[tag] < len(sw) and sw[nxt[tag]]["te"] <= tick:   # landed: the new hold is taken
                    holds[tag] = sw[nxt[tag]]["to"]
                    nxt[tag] += 1
                cur = sw[nxt[tag]] if nxt[tag] < len(sw) else None
                if cur and cur["ts"] < tick < cur["te"]:
                    u = (tick - cur["ts"]) / (cur["te"] - cur["ts"])
                    sup[tag] = lerpv(cur["from"]["wrist"], cur["to"]["wrist"], smoothstep(0.0, 1.0, u))
                    w, R, n = self.swing_paw(tag, cur, tick)
                    paws[tag] = {"wrist": w, "R": R, "n": n, "holds": False}
                else:
                    paws[tag] = dict(holds[tag], holds=True)
                    sup[tag] = holds[tag]["wrist"]
            rail_fr, fr = self.body(tick, sup, state)
            if tick % every:
                continue
            pose = self.spine(tick, s, rail_fr)
            self.tail_clear(fr, pose)
            grips = {}
            for tag, p in paws.items():
                wm = fr.model(p["wrist"])
                rig.solve_leg_exact(pose, tag, wm, pole=self.pole(tag, tick))
                P.set_paw(rig, pose, tag, mat_mul(fr.mt, p["R"]))
                if not p["holds"]:   # a swinging paw hangs inside its wrist's turns
                    w = pose[LEGS[tag][2]]["rotation"]
                    pose[LEGS[tag][2]]["rotation"] = [max(-m, min(m, v)) for v, m in zip(w, WRIST)]
                g = {"holds": "wood" if p["holds"] else None, "wrist": wm, "R": None}
                if p["holds"]:
                    g.update(hit={"what": "wood"}, n=p["n"])
                grips[tag] = g
            made = {"pose": pose, "grips": grips, "chunk": None}
            spec = {"frame": fr, "push": not paws["hl"]["holds"] and not paws["hr"]["holds"]}
            rows = P.check(spec, made, tree, badger)
            rows += self.extra(fr, pose, paws, last_paw, tick)
            out.append({"tick": tick, "s": s, "frame": fr, "pose": pose, "paws": paws, "rows": rows})
        return out

    def spine(self, tick, s, rail_fr):
        """His spine from the key poses, bent along the rail: the chest turned to the rail ahead, the hips to the rail
        behind, the neck to the rail further ahead (each as the rail turns from where he is, so his tip on his paws
        stays). On the bark it goes from the reach to the gather as the hind feet come up under him and back as they
        push; on a limb the limb walk's."""
        rig = self.badger.rig
        k = self.key_spine(tick)
        fc, fh, fn = self.rail.frame(s + CHEST_AHEAD), self.rail.frame(s - HIPS_BEHIND), self.rail.frame(s + NECK_AHEAD)
        base, r = self.frame(s), self.reared(tick)   # reared, his spine is the rear's own, not bent to the rail
        I = euler([0.0, 0.0, 0.0])
        rel = lambda f: slerp(I, mat_mul(base.mt, f.m), 1.0 - r)
        sp = k["spine"]
        waist = euler(sp.get("waist", [0, 0, 0]))
        chest = mat_mul(rel(fc), euler(sp.get("chest", [0, 0, 0])))
        hips = mat_mul(rel(fh), euler(sp.get("hips", [0, 0, 0])))
        neck = mat_mul(rel(fn), euler(sp.get("neck", [0, 0, 0])))
        pose = {"waist": {"rotation": rot(waist)},
                "chest": {"rotation": rot(mat_mul(transpose(waist), chest))},
                "hips": {"rotation": rot(mat_mul(transpose(waist), hips))},
                "neck": {"rotation": rot(mat_mul(transpose(chest), neck))},
                "head": {"rotation": list(sp.get("head", [0, 0, 0]))}}
        for i, r in enumerate(k["tail"]):
            pose["tail_%d" % (i + 1)] = {"rotation": list(r)}
        rig.set_face(pose, **k["face"])
        return pose

    def tail_clear(self, fr, pose):
        """His tail is soft: where the key poses' tail would go into the wood or the ground (low on the trunk, over a
        limb's edge) it is lifted toward his back just till it is out (the base most, the tip a little), as a real
        tail rests on what it meets."""
        tails = [b for b in ("tail_1", "tail_2", "tail_3") if b in pose]
        deep = lambda: max(self.tree.depth(fr.world(q)) for b in tails for q, k in self.badger.points(pose, b))
        if not tails or deep() <= 0.3:
            return
        base = [list(pose[b]["rotation"]) for b in tails]
        for lift in range(5, 95, 5):
            for b, r, w in zip(tails, base, (1.0, 0.4, 0.2)):
                pose[b]["rotation"] = [r[0] + w * lift, r[1], r[2]]
            if deep() <= 0.3:
                return

    def extra(self, fr, pose, paws, last_paw, tick):
        """The checks a still pose has no need of: a swinging paw in the wood, a holding paw sliding, any part jumping,
        his body in the leaves."""
        rows = []
        tree, badger = self.tree, self.badger
        for tag, p in paws.items():
            paw = LEGS[tag][2]
            pts = [fr.world(q) for q, k in badger.points(pose, paw)]
            if not p["holds"]:
                d = max(tree.depth(q) for q in pts)
                rows.append({"what": "swinging paw in the wood", "paw": tag, "value": round(d, 2), "line": "0.3 px",
                             "ok": d <= 0.3})
            got = fr.world(badger.rig.bone_world(pose, paw)[0])
            prev = last_paw.get(tag)
            if prev and prev[1] and p["holds"]:
                sl = vlen(vsub(got, prev[0])) / PX
                rows.append({"what": "slides", "paw": tag, "value": round(sl, 2), "line": "0.15 px a tick",
                             "ok": sl <= 0.15})
            last_paw[tag] = (got, p["holds"])
        return rows


# --- the page -------------------------------------------------------------------------------------------------------
KIND = {"umbrella_thorn_v2": "umbrella thorn", "camel_thorn_v2": "camel thorn", "baobab": "baobab", "fig": "fig"}
BONES_SHOWN = []


def doing(cl, tick):
    """What he is doing at a tick, in words."""
    if cl.reared(tick) >= 1.0:
        return "reared at the foot, sniffing up the trunk"
    if cl.reared(tick) > 0.0:
        return "both hind feet jumping up onto the bark"
    i, ph = cl.cycle_at(tick)
    c = cl.cycles[i]
    moving = [SAY[tag] for tag, sw in cl.swings.items() if any(w["ts"] < tick < w["te"] for w in sw)]
    if c["gait"] == "cling":
        if len(moving) == 2 and all("hind" in m for m in moving):
            return "the hitch: both hind feet coming up under him"
        if moving:
            return "the hitch: reaching up with the " + moving[0] + " paw"
        m = TIMING["cling"]["move"]
        return "the hitch: pushing up with both hind feet" if c["dist"] > 0 and m[0] <= ph <= m[1] else "the hitch: holding"
    return "walking up the limb" + (": the " + moving[0] + " paw stepping" if moving else "")


def climb_data(i, tree, badger, gaits, upto=None):
    """One tree's climb for the page (up to upto blocks along his way, or all of it): each tick's frame, bone turns,
    paws and faults."""
    rail = rail_for(tree, gaits)
    cl = Climb(tree, badger, rail, gaits, part=(0.0, min(upto, rail.length)) if upto else None)
    ticks = cl.run(1)
    r = lambda v, k: [round(c, k) for c in v]
    out, faults = [], 0
    for tk in ticks:
        fr, pose = tk["frame"], tk["pose"]
        bad = [x for x in tk["rows"] if not x["ok"]]
        faults += bool(bad)
        out.append({"at": r(fr.at, 4), "m": [r(row, 5) for row in fr.m],
                    "r": [r(pose.get(b, {}).get("rotation", [0, 0, 0]), 2) for b in BONES_SHOWN],
                    "paws": [{"at": r(p["wrist"], 4), "holds": p["holds"],
                              "ok": all(x["ok"] for x in tk["rows"] if x["paw"] == tag)} for tag, p in tk["paws"].items()],
                    "bad": ["%s %s %s" % (x["what"], SAY.get(x["paw"], x["paw"]), x["value"]) for x in bad],
                    "what": doing(cl, tk["tick"])})
    kind = KIND.get(tree.t["kind"], tree.t["kind"])
    print("tree %d: %d ticks, %d with a fault" % (i, len(out), faults))
    way = ("up its trunk, %.1f blocks of his %.1f-block way to the comb" % (upto, rail.length) if upto else
           "his whole way up, %.1f blocks" % rail.length)
    return {"name": "t%d" % i, "label": "Tree %d" % i, "faults": faults, "title": "Tree %d, a %s" % (i, kind),
            "note": "He climbs %s: %.1f seconds; %d of %d ticks have a fault." % (way, len(out) / 20.0, faults, len(out)),
            "cells": tree.t["cells"], "combs": tree.combs, "ticks": out}


def main():
    import base64
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    out = Path(args[0]) if args else ROOT / "references" / "badger_climb.html"
    pick = next((a.split("=", 1)[1] for a in sys.argv if a.startswith("--trees=")), "0,1,4,8")
    samples = json.loads(P.SAMPLES.read_text(encoding="utf-8"))
    base = P.model_home()
    geo = json.loads((base / P.GEO).read_text(encoding="utf-8"))["minecraft:geometry"][0]
    badger = P.Badger(geo["bones"], P.load_rig_class()(geo["bones"]))
    gaits = Gaits(badger)
    BONES_SHOWN[:] = [b["name"] for b in geo["bones"]]
    climbs = []
    for v in pick.split(","):   # "0" a whole climb, "0:6.5" its first 6.5 blocks
        i, _, upto = v.partition(":")
        climbs.append(climb_data(int(i), P.Tree(samples[int(i)]), badger, gaits, float(upto) if upto else None))
    tex = "data:image/png;base64," + base64.b64encode((base / P.TEX).read_bytes()).decode()
    data = {"badger": {"bones": geo["bones"], "w": geo["description"]["texture_width"],
                       "h": geo["description"]["texture_height"], "texture": tex, "soft": P.SOFT},
            "bones": BONES_SHOWN, "climbs": climbs}
    P.build("badger_climb.template.html", data, out)


if __name__ == "__main__":
    main()
