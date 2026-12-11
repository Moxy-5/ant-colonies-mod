"""The honey badger's hive raid, step 2: the climb, offline (docs/plans/honey-badger-hive-raid.md).

    python tools/badger_climb.py [out.html] [--trees 0,1,2] [--check]

The climb is a rule, not a baked loop: every tree differs, so his body glides along a smooth line laid on the tree's
real way (the survey's, step 0) and each paw, when the gait lifts it, steps to a hold found on the real quarter-block
wood ahead (grips before bodies, the plan's "Keeping the paws right"), then Neon's rig solves each leg to put the paw
there. A holding paw never moves in the world, so it cannot slide; what can go wrong is a hold out of reach, a leg bent
wrongly, a paw in the wood, his body in the wood or the leaves, too few paws holding: every tick is checked for all of
them (the step 1 checks, badger_raid_poses.check, plus the swinging paws, the leaves and the jumps).

The line (Rail): the way's quarter points smoothed, each point given the wood's side (the way out of the wood near
it, "his back") and dropped onto the wood along it; his middle rides that line, his chest and hips turned to the line
ahead and behind (so he bends over an edge as the line does), his belly 1.6 px off the bark when clinging and his
feet under him when he stands on a limb.

The gaits (my picks): on the bark a hitch, the front paws reaching up in turn, then both hind feet brought up together
while the front pair hold (the step 1 poses climb_reach and climb_gather), the body surging up as the hind feet push;
on a limb or the ground a slow walk, one paw at a time (hind left, front left, hind right, front right). Down, he backs
the same way: tail first down the trunk, the hind feet feeling down one at a time, then the front paws.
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
# the model's feet level behind the wood's surface along his back, px: on the bark his belly 1.6 px off it; on a limb
# crouched, belly low, his legs bent (standing tall his legs are straight and a paw ahead or behind is out of reach)
H_CLING, H_STAND = -2.4, -1.2
# his body rides on the paws holding (as step 1's settle): their wrists' mean height in his frame, px, on the bark and
# standing, reached a quarter of the way each tick (the steps under them differ by a pixel or more)
SETTLE = (3.4, 2.4)
SETTLE_RATE = 0.25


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

    def __init__(self, tree, start, goal):
        self.tree = tree
        self.memo = {}
        q0 = tuple(math.floor(v * 4) for v in start)
        qg = tuple(math.floor(v * 4) for v in goal)
        import heapq
        frontier, best, back = [], {}, {}
        for f in WOOD_DIR:
            for d in [(0, 0, 0)] + NEIGHBOURS:
                q = (q0[0] + d[0], q0[1] + d[1], q0[2] + d[2])
                pen = self.penalty(q, f)
                if pen is not None:
                    best[(q, f)] = pen
                    heapq.heappush(frontier, (pen + self.h(q, qg), pen, (q, f)))
        end = None
        while frontier:
            _, cost, node = heapq.heappop(frontier)
            if cost > best.get(node, 1e18):
                continue
            q, f = node
            if max(abs(a - b) for a, b in zip(q, qg)) <= 1:
                end = node
                break
            for d in NEIGHBOURS + [(0, 0, 0)]:
                q2 = (q[0] + d[0], q[1] + d[1], q[2] + d[2])
                L = math.sqrt(d[0] ** 2 + d[1] ** 2 + d[2] ** 2)
                for f2 in WOOD_DIR:
                    if f2 == f and L == 0:
                        continue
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
                        heapq.heappush(frontier, (nc + self.h(q2, qg), nc, (q2, f2)))
        self.nodes = []
        node = end
        while node is not None:
            self.nodes.append(node)
            node = back.get(node)
        self.nodes.reverse()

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
        if (self.open(q) and t.wood(*add(q, wd)) and self.open(add(q, wd, -1)) and self.open(add(q, wd, -2))):
            if f == "up":
                out = 2.0 * min(sum(0 if t.wood(*add(add(q, wd), a, k)) else 1 for k in (-1, 1))
                                for a in ((1, 0, 0), (0, 0, 1)))
            else:
                lat = (wd[2], 0, -wd[0])
                out = 0.0
                for k, w in ((1, 4.0), (-1, 4.0), (2, 1.0), (-2, 1.0)):
                    if not t.wood(*add(add(q, wd), lat, k)):
                        out += w
                for k in (1, -1):
                    if not self.open(add(q, lat, k)):
                        out += 4.0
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

    def __init__(self, tree, way, lead=1.25):
        """way: [(a point on the wood's surface, his back there)], as Way.points gives it."""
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
        self.s = [0.0]
        for a, b in zip(on, on[1:]):
            self.s.append(self.s[-1] + vlen(vsub(b, a)))
        self.length = self.s[-1]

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
        p, n, t = self.at(s)
        h = lerp(H_CLING, H_STAND, self.stand(s))
        return P.frame(vadd(p, sc(n, h * PX)), t, n)


def rail_for(tree):
    """The rail up a surveyed tree: his own way from the survey's start to its end."""
    path = tree.t["roomy"]["path"]
    return Rail(tree, Way(tree, path[0], path[-1]).points())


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


# --- the gaits (my picks) ----------------------------------------------------------------------------------------------
# cycle in ticks, stride in px (how far the body goes a cycle), each paw's swing (start, length) as parts of the cycle,
# and the body's surge: (how strongly its speed swells, the part of the cycle where it is fastest).
GAITS = {
    "hitch": {"cycle": 16, "stride": 6.0, "surge": (0.6, 0.9),
              "swing": {"fl": (0.02, 0.24), "fr": (0.28, 0.24), "hl": (0.58, 0.24), "hr": (0.58, 0.24)}},
    "walk": {"cycle": 18, "stride": 7.0, "surge": (0.15, 0.25),
             "swing": {"hl": (0.0, 0.22), "fl": (0.25, 0.22), "hr": (0.5, 0.22), "fr": (0.75, 0.22)}},
}
# backing down: the same gaits with the hind paws leading (tail first down the trunk, one hind foot at a time)
DOWN_SWING = {"hitch": {"hl": (0.02, 0.24), "hr": (0.28, 0.24), "fl": (0.58, 0.24), "fr": (0.58, 0.24)},
              "walk": {"fr": (0.0, 0.22), "hr": (0.25, 0.22), "fl": (0.5, 0.22), "hl": (0.75, 0.22)}}

# each paw's spot under him at the middle of its hold, model px (x across, z along; the wood found under it): on the
# bark his elbows and knees out to the sides (the step 1 climb poses), on top of a limb in narrow lanes
HOME = {"cling": {"fl": [3.0, -5.2], "fr": [-3.0, -5.2], "hl": [3.9, 5.8], "hr": [-3.9, 5.8]},
        "stand": {"fl": [2.0, -4.0], "fr": [-2.0, -4.0], "hl": [2.0, 6.2], "hr": [-2.0, 6.2]}}
GRIP = {"cling": {"f": {"hook": 28, "splay": 8}, "h": {"hook": 18, "splay": 22}},
        "stand": {"f": {"hook": 20, "splay": 6}, "h": {"hook": 14, "splay": 10}}}
POLES = {"cling": {"f": [1.0, 0.55, 0.35], "h": [1.0, 0.45, 0.6]}, "stand": {"f": [0.28, 0.5, 1.0], "h": [0.22, 0.5, 1.0]}}
# the spine at rest for each (degrees: neck, head; the tail), and the hitch's gathered arch on top
SPINE = {"cling": {"neck": [-14, 0, 0], "head": [-8, 0, 0], "tail": ([6, 0, 0], [3, 0, 0], [1, 0, 0])},
         "stand": {"neck": [-4, 0, 0], "head": [4, 0, 0], "tail": ([10, 0, 0], [2, 0, 0], [1, 0, 0])}}
ARCH = {"waist": [6, 0, 0], "chest": [-2, 0, 0], "hips": [7, 0, 0]}
CHEST_AHEAD, HIPS_BEHIND, NECK_AHEAD = 4.35 * PX, 5.0 * PX, 8.0 * PX
CLEAR = 1.0      # a swinging paw's lift off the wood at the middle of its swing, px
CURL = 25.0      # its claws curled in mid-swing, degrees
WRIST = (85.0, 45.0, 50.0)   # a swinging paw hangs from its forearm inside these (the checks' lines less 5 degrees)
TRIES = [(dx, dz) for dz in (0, -0.5, 0.5, -1.0, 1.0, -1.5, 1.5, -2.0, 2.0) for dx in (0, -0.75, 0.75)]


def mix(a, b, t):
    """Two lists of numbers (or of lists) blended."""
    return [mix(x, y, t) if isinstance(x, (list, tuple)) else lerp(x, y, t) for x, y in zip(a, b)]


class Climb:
    """One way along a rail, up (s rising) or down (backing, s falling), tick by tick."""

    def __init__(self, tree, badger, rail, down=False, part=None):
        self.tree, self.badger, self.rail, self.down = tree, badger, rail, down
        self.dir = -1.0 if down else 1.0
        a, b = part or (0.0, rail.length)   # a stretch of the rail only (for trying a piece)
        self.start, self.end = (b, a) if down else (a, b)
        self.cycles = []
        t, s = 0, self.start
        while (self.end - s) * self.dir > 1e-4:
            mid = s + self.dir * 0.5 * GAITS["walk"]["stride"] * PX
            gait = "walk" if self.rail.stand(mid) >= 0.5 else "hitch"
            g = GAITS[gait]
            dist = min(g["stride"] * PX, (self.end - s) * self.dir)
            self.cycles.append({"t0": t, "s0": s, "gait": gait, "cycle": g["cycle"], "dist": dist})
            s += self.dir * dist
            t += g["cycle"]
        last = self.cycles[-1]["gait"] if self.cycles else "walk"
        self.cycles.append({"t0": t, "s0": s, "gait": last, "cycle": GAITS[last]["cycle"], "dist": 0.0})   # settle
        self.ticks = t + GAITS[last]["cycle"] + 4
        self.swings = {tag: [] for tag in LEGS}
        for c in self.cycles:
            order = (DOWN_SWING if down else {k: v["swing"] for k, v in GAITS.items()})[c["gait"]]
            for tag, (a, ln) in order.items():
                ts = c["t0"] + a * c["cycle"]
                te = ts + ln * c["cycle"]
                mid = te + 0.5 * (1.0 - ln) * c["cycle"]
                self.swings[tag].append({"ts": ts, "te": te, "aim": self.s_at(mid)})
        self.sole, self.reach = {}, {}
        for tag in LEGS:   # each paw's sole middle from its wrist (the paw unturned), and how far its leg reaches
            paw = LEGS[tag][2]
            piv = badger.bones[paw]["pivot"]
            pads = [vsub(q, piv) for q, k in badger.pts[paw] if k == "pad"]
            self.sole[tag] = sc([sum(c) for c in zip(*pads)], 1.0 / len(pads))
            leg = badger.rig.legs[tag]
            self.reach[tag] = 0.95 * (leg["l0"] + leg["l1"])
        self.plan()

    def s_at(self, t):
        """Where his middle is on the rail at tick t: each cycle's stride, faster at its surge."""
        for c in reversed(self.cycles):
            if t >= c["t0"]:
                ph = min(1.0, (t - c["t0"]) / c["cycle"])
                a, top = GAITS[c["gait"]]["surge"]
                f = ph + a / (2 * math.pi) * (math.sin(2 * math.pi * (ph - top)) + math.sin(2 * math.pi * top))
                return c["s0"] + self.dir * c["dist"] * f
        return self.start

    def state(self, s):
        return self.rail.stand(s)

    def hold(self, tag, s, s_land, s_lift):
        """A paw's hold, chosen on the real wood before he moves (footholds first). A climber's paws follow the branch's
        own surface, not the blocks' faces: up a sloping limb a paw lies along the slope gripping the steps' edges, on
        the bark it lies flat on it (an animal's legs on a sloping branch stay crouched and square to it). Spots round
        where the paw should be at the middle of its hold (his middle at s) are dropped onto the wood along his down;
        the paw is laid on the line's smoothed surface there (the rail's back where the paw is) and seated on the real
        quarters (lifted till no pad is in a step's edge). Each is scored by how far it is from that spot, how far it
        drops below the surface's line or was lifted, and whether his leg reaches it from where his body will be when
        the paw lands (s_land) and lifts again (s_lift). Its wrist and turn in the world."""
        tree = self.tree
        fr = self.rail.frame(s)
        st = self.state(s)
        home = mix(HOME["cling"][tag], HOME["stand"][tag], st)
        surface = -lerp(H_CLING, H_STAND, st)
        grip = {k: lerp(GRIP["cling"][tag[0]][k], GRIP["stand"][tag[0]][k], st) for k in ("hook", "splay")}
        side = 1.0 if tag[1] == "l" else -1.0
        down = fr.to_world([0.0, -1.0, 0.0])
        ends = [self.rail.frame(v) for v in (s_land, s_lift)]
        sh = self.badger.rig.legs[tag]["p0"]
        best = None
        for dx, dz in TRIES:
            at = [home[0] + dx, surface + 5.0, home[1] + dz]
            hit = tree.cast(fr.world(at), down, 0.75)
            if not hit or hit["what"] != "wood":
                continue
            drop = surface - fr.model(hit["at"])[1]   # below the surface's line, px
            if drop > 4.0:
                continue
            n = self.rail.at(s - at[2] * PX)[1]
            n_m = fr.to_model(n)
            R_m = P.paw_turn(n_m, [0.0, 0.0, -1.0], splay=side * grip["splay"], hook=grip["hook"])
            wrist, lifted = self.seat(fr, tag, R_m, n_m, fr.model(hit["at"]))
            w = fr.world(wrist)
            far = sum(max(0.0, vlen(vsub(e.model(w), sh)) - self.reach[tag]) for e in ends)
            score = dx * dx + dz * dz + 0.5 * drop * drop + 4.0 * lifted + 10.0 * far
            if best is None or score < best[0]:
                best = (score, w, mat_mul(fr.m, R_m), n)
        if best is None:
            return None
        return {"wrist": best[1], "R": best[2], "n": best[3], "s": s}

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
        for _ in range(12):
            ins = [(tree.depth(fr.world(vadd(wrist, r)), n_w), k) for r, k in rel]
            lift = max([d - 0.05 for d, k in ins if k == "pad"] + [d - 0.6 for d, k in ins if k == "claw"] + [0.0])
            if lift <= 0.0 or lifted > 3.0:
                break
            wrist = vadd(wrist, sc(n_m, lift + 0.02))
            lifted += lift + 0.02
        return wrist, lifted

    def plan(self):
        """Every hold of every paw, before he moves: the first under him where he starts, then one each swing."""
        self.first = {}
        for tag in LEGS:
            sw = self.swings[tag]
            self.first[tag] = self.hold(tag, self.start, self.start, self.s_at(sw[0]["ts"]) if sw else self.end)
            last = self.first[tag]
            for k, w in enumerate(sw):
                lift = self.s_at(sw[k + 1]["ts"]) if k + 1 < len(sw) else self.end
                w["to"] = self.hold(tag, w["aim"], self.s_at(w["te"]), lift) or last
                last = w["to"]

    @staticmethod
    def swing_at(a, b, n, u):
        """A swinging paw at u (0 lifted, 1 set down) from wrist a to wrist b: up a step it rises first and then goes
        over, down a step it goes over first and then drops (never through the step's edge), CLEAR off the wood."""
        ha, hb = dot(a, n), dot(b, n)
        h = ha + (hb - ha) * (smoothstep(0.0, 0.5, u) if hb >= ha else smoothstep(0.5, 1.0, u))
        p = lerpv(a, b, smoothstep(0.1, 0.9, u))
        return vadd(vsub(p, sc(n, dot(p, n))), sc(n, h + CLEAR * PX * math.sin(math.pi * u)))

    def body(self, s, sup, state):
        """His body's frame from the paws (as step 1's settle): the rail's frame at s moved along his back till the
        paws' wrists sit at their usual height under him, and tipped nose up or down till the front pair sits as high as
        the hind pair; each eased a little every tick (state keeps the last)."""
        fr = self.rail.frame(s)
        st = self.state(s)
        m = {t: fr.model(p) for t, p in sup.items()}
        want = lerp(SETTLE[0], SETTLE[1], st)
        of, oh = (m["fl"][1] + m["fr"][1]) / 2 - want, (m["hl"][1] + m["hr"][1]) / 2 - want
        span = max(4.0, (m["hl"][2] + m["hr"][2] - m["fl"][2] - m["fr"][2]) / 2)
        goal = ((of + oh) / 2, math.atan2(of - oh, span))
        if state.get("v") is None:
            state["v"] = goal
        else:
            state["v"] = tuple(a + (b - a) * SETTLE_RATE for a, b in zip(state["v"], goal))
        lift, tilt = state["v"]
        x, yy, z = [list(c) for c in zip(*fr.m)]
        c, sn = math.cos(tilt), math.sin(tilt)
        y2 = vadd(sc(yy, c), sc(z, sn))
        z2 = vsub(sc(z, c), sc(yy, sn))
        return fr, P.Frame(vadd(fr.at, sc(yy, lift * PX)), x, y2, z2)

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
                    e = smoothstep(0.0, 1.0, u)
                    a, b = holds[tag], cur["to"]
                    n = unit(vadd(a["n"], b["n"]))
                    sup[tag] = lerpv(a["wrist"], b["wrist"], e)
                    w = self.swing_at(a["wrist"], b["wrist"], n, u)
                    R = mat_mul(slerp(a["R"], b["R"], e), euler([CURL * math.sin(math.pi * u), 0.0, 0.0]))
                    paws[tag] = {"wrist": w, "R": R, "n": n, "holds": False}
                else:
                    paws[tag] = dict(holds[tag], holds=True)
                    sup[tag] = holds[tag]["wrist"]
            rail_fr, fr = self.body(s, sup, state)
            if tick % every:
                continue
            pose = self.spine(s, rail_fr, fr, st, paws)
            grips = {}
            for tag, p in paws.items():
                side = 1.0 if tag[1] == "l" else -1.0
                pole = mix(POLES["cling"][tag[0]], POLES["stand"][tag[0]], st)
                wm = fr.model(p["wrist"])
                rig.solve_leg_exact(pose, tag, wm, pole=[side * pole[0], pole[1], pole[2]])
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

    def spine(self, s, rail_fr, fr, st, paws):
        """His spine along the rail: the chest turned to the rail ahead, the hips to the rail behind, the neck and head
        to the rail further ahead (each as the rail turns from where he is, so his body's tip on his paws stays); on the
        bark the hitch's arch as the hind feet come up under him."""
        rig = self.badger.rig
        fc, fh, fn = self.rail.frame(s + CHEST_AHEAD), self.rail.frame(s - HIPS_BEHIND), self.rail.frame(s + NECK_AHEAD)
        rel = lambda f: mat_mul(rail_fr.mt, f.m)
        hz = sum(fr.model(paws[t]["wrist"])[2] for t in ("hl", "hr")) / 2
        g = smoothstep(6.5, 3.2, hz) * (1.0 - st)
        e = lambda r: euler(r)
        waist = e(sc(ARCH["waist"], g))
        chest = mat_mul(rel(fc), e(sc(ARCH["chest"], g)))
        hips = mat_mul(rel(fh), e(sc(ARCH["hips"], g)))
        base = {k: mix(SPINE["cling"][k], SPINE["stand"][k], st) for k in ("neck", "head")}
        neck = mat_mul(rel(fn), e(base["neck"]))
        pose = {"waist": {"rotation": rot(waist)},
                "chest": {"rotation": rot(mat_mul(transpose(waist), chest))},
                "hips": {"rotation": rot(mat_mul(transpose(waist), hips))},
                "neck": {"rotation": rot(mat_mul(transpose(chest), neck))},
                "head": {"rotation": list(base["head"])}}
        for i, r in enumerate(mix(SPINE["cling"]["tail"], SPINE["stand"]["tail"], st)):
            pose["tail_%d" % (i + 1)] = {"rotation": list(r)}
        rig.set_face(pose, brow_rx=2.0, brow_rz=2.0, gaze_y=lerp(0.6, 0.2, st))
        return pose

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
