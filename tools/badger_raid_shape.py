"""The plain shapes the honey badger's raid clips are made on (docs/plans/honey-badger-hive-raid.md, step 3), and the
combs that hang there.

Two standard shapes, as the climb's clips have theirs (tools/badger_clips.py): the standard limb with a comb hung beside
it on his right (raid A, at three heights), and the standard trunk with a comb hung on its bark to his left (raid B). A
comb here is the game's own block (its block model's boxes, whole and raided), so the bite torn out of it is the one the
game shows.

Plain shapes are a few boxes, so what the checks ask of the wood (how deep, how far off, what lies under) is worked out
from the boxes themselves instead of felt for step by step as on a surveyed tree: the same answers, in less than half
the time.
"""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import badger_clips as K  # noqa: E402
from badger_clips import P, PX, dot, sc, unit, vadd, vsub  # noqa: E402

FULL, RAIDED = "stage_6", "raided"


def comb_at(corner, facing, stage):
    """The comb's boxes [x0, y0, z0, x1, y1, z1, the name of its paint] with its upper block's lowest corner at corner
    (blocks: any place, not only whole blocks: a plain shape's comb hangs where the clip wants it)."""
    assets = P.ROOT / P.A
    states = json.loads((assets / "blockstates/hanging_beehive.json").read_text(encoding="utf-8"))["variants"]
    out = []
    for half, down in (("upper", 0.0), ("lower", 1.0)):
        v = states.get("facing=%s,half=%s,stage=%s" % (facing, half, stage))
        if not v:
            continue
        m = json.loads((assets / "models/block" / (v["model"].split("/")[-1] + ".json")).read_text(encoding="utf-8"))
        for e in m.get("elements", []):
            lo, hi = list(e["from"]), list(e["to"])
            for _ in range((v.get("y", 0) // 90) % 4):   # Minecraft's y 90: (x, z) -> (16 - z, x)
                lo, hi = [16 - hi[2], lo[1], lo[0]], [16 - lo[2], hi[1], hi[0]]
            tex = next(iter(e.get("faces", {}).values()), {}).get("texture", "#").lstrip("#")
            tex = m.get("textures", {}).get(tex, tex).split("/")[-1].replace("beehive_", "")
            out.append([corner[0] + lo[0] / 16, corner[1] - down + lo[1] / 16, corner[2] + lo[2] / 16,
                        corner[0] + hi[0] / 16, corner[1] - down + hi[1] / 16, corner[2] + hi[2] / 16, tex])
    return out


class Shape(K.Shapes):
    """Boxes of wood, the ground, and a comb that can be whole or raided; every answer worked out from the boxes."""

    def __init__(self, boxes, kind="a plain shape", combs=None):
        super().__init__(boxes, kind)
        self.stages = combs or {}      # {stage: its boxes}
        self.stage(next(iter(self.stages), None))
        self.ground = ([0.0, -20.0, 0.0], [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]], [60.0, 20.0, 60.0])
        self.all = self.boxes + [self.ground]

    def stage(self, name):
        """The comb shown and felt from now on (whole, raided)."""
        self.combs = self.stages.get(name, [])
        self.hull = None
        if self.combs:
            self.hull = [min(b[k] for b in self.combs) for k in range(3)] + [max(b[k + 3] for b in self.combs)
                                                                             for k in range(3)]

    def near_comb(self, p, reach=0.0):
        h = self.hull
        return h and all(h[i] - reach < p[i] < h[i + 3] + reach for i in range(3))

    def solid(self, p, comb=False):
        for c, ax, h in self.all:
            d0, d1, d2 = p[0] - c[0], p[1] - c[1], p[2] - c[2]
            for a, hh in zip(ax, h):
                if abs(d0 * a[0] + d1 * a[1] + d2 * a[2]) >= hh:
                    break
            else:
                return "wood"
        if comb and self.near_comb(p) and self.in_comb(p):
            return "comb"
        return None

    def leave(self, p, d, comb):
        """How far along d (a unit way) p must go to be out of the wood (and wax), in blocks."""
        t = 0.0
        for _ in range(40):
            q = vadd(p, sc(d, t + 1e-7))
            far = None
            for c, ax, h in self.all:
                loc = vsub(q, c)
                best = 1e9
                for a, hh in zip(ax, h):
                    x = dot(loc, a)
                    if abs(x) >= hh:
                        break
                    v = dot(d, a)
                    if abs(v) > 1e-9:
                        best = min(best, (hh - x if v > 0 else -hh - x) / v)
                else:
                    far = best if far is None else max(far, best)
            if comb and self.near_comb(q):
                for b in self.combs:
                    best = 1e9
                    for i in range(3):
                        if not b[i] < q[i] < b[i + 3]:
                            break
                        if abs(d[i]) > 1e-9:
                            best = min(best, ((b[i + 3] if d[i] > 0 else b[i]) - q[i]) / d[i])
                    else:
                        far = best if far is None else max(far, best)
            if far is None:
                return t
            t += far + 1e-7
        return t

    def depth(self, p, n=None, comb=False):
        if not self.solid(p, comb):
            return 0.0
        dirs = [n] if n else [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]
        return min(4.0, min(self.leave(p, d, comb) for d in dirs) * 16.0)

    def meet(self, p, d, reach, comb):
        """The first wood (or wax) from p along d within reach blocks: (how far, its way out, what) or None."""
        got = None
        for c, ax, h in self.all:
            loc = vsub(p, c)
            lo, hi, n = 0.0, reach, None
            for a, hh in zip(ax, h):
                x, v = dot(loc, a), dot(d, a)
                if abs(v) < 1e-12:
                    if abs(x) >= hh:
                        break
                    continue
                t0, t1 = (-hh - x) / v, (hh - x) / v
                if t0 > t1:
                    t0, t1 = t1, t0
                if t0 > lo:
                    lo, n = t0, sc(a, -1.0 if v > 0 else 1.0)
                hi = min(hi, t1)
                if lo >= hi:
                    break
            else:
                if n is not None and (got is None or lo < got[0]):
                    got = (lo, n, "wood")
        if comb and self.hull:
            for b in self.combs:
                lo, hi, n = 0.0, reach, None
                for i in range(3):
                    if abs(d[i]) < 1e-12:
                        if not b[i] < p[i] < b[i + 3]:
                            break
                        continue
                    t0, t1 = (b[i] - p[i]) / d[i], (b[i + 3] - p[i]) / d[i]
                    if t0 > t1:
                        t0, t1 = t1, t0
                    if t0 > lo:
                        lo, n = t0, [(-1.0 if d[i] > 0 else 1.0) if k == i else 0.0 for k in range(3)]
                    hi = min(hi, t1)
                    if lo >= hi:
                        break
                else:
                    if n is not None and (got is None or lo < got[0]):
                        got = (lo, n, "comb")
        return got

    def height(self, p, n, comb=False):
        if self.solid(p, comb):
            return -self.depth(p, n, comb)
        got = self.meet(p, sc(n, -1.0), 3.0 * PX, comb)
        return got[0] * 16.0 if got else 3.0

    def cast(self, p, d, reach, comb=False):
        d = unit(d)
        if self.solid(p, comb):
            return None
        got = self.meet(p, d, reach, comb)
        return {"at": vadd(p, sc(d, got[0] - 1e-6)), "normal": list(got[1]), "what": got[2]} if got else None


# --- the two standard shapes ------------------------------------------------------------------------------------------
STEP = 0.125         # (blocks) where on the limb his middle stands when the raid's clip starts: this far past 3 blocks
LIMB_H = 6.0         # the limb's height where it leaves the trunk (the climb's standard tree)
A_GAP = 3.0          # raid A: the comb's near side this far (px) off the limb's side
A_AHEAD = 5.0        # and its near corner this far up the limb from his middle (px, level)


def limb_spot(s=3.0):
    """Raid A's shape frame: on the limb under his middle, head up the limb, back out of its top."""
    return K.limb_frame(LIMB_H, s)


def limb_shape(low, gap=A_GAP, ahead=A_AHEAD, s=3.0):
    """Raid A's shape: the standard trunk and limb, a comb beside the limb on his right with its top `low` px below his
    feet, hung from a stub of wood off the limb's side (over its far half: its near half is open from above)."""
    S = limb_spot(s)
    tree = K.standard(LIMB_H, limb=True, length=6.0)
    half = K.STANDARD["width"] / 2
    x0, top, z1 = S.at[0] + ahead * PX, S.at[1] - low * PX, -half - gap * PX
    corner = [x0, top - 1.0, z1 - 1.0]     # the raided bite is at the corner down the limb and nearest it (facing east)
    stages = {st: comb_at(corner, "east", st) for st in (FULL, RAIDED)}
    far = z1 - 0.75           # a twig's end over the comb's far half
    stub = ([x0 + 0.75, top + 1.5 * PX, (-half + 0.1 + far) / 2], [[1, 0, 0], [0, 1, 0], [0, 0, 1]],
            [0.125, 1.5 * PX, (-half + 0.1 - far) / 2])
    return Shape(tree.boxes + [stub], "the standard limb, a comb beside it", stages), S


B_SIDE = 6.4         # raid B: the comb's block this far (px) to the left of his middle line, as beside tree 8's
B_TOP = 7.25         # and its top this far (px) over the clips' edge line (the haul's first pose hangs its toes there)


def trunk_shape(height, top=B_TOP, side=B_SIDE):
    """Raid B's shape: the standard trunk's bare face going on up past him, and a comb hung against it on his left (its
    plates along the bark, the raided bite at the corner by the bark and by him). height: the clips' edge line."""
    S = K.face_frame(height)
    tree = K.standard(height + 3.0, limb=False)
    corner = [-2.0, S.at[1] + top * PX - 1.0, S.at[2] + side * PX]
    stages = {st: comb_at(corner, "west", st) for st in (FULL, RAIDED)}
    return Shape(tree.boxes, "the standard trunk, a comb beside him", stages), S


FOOT_X = -1.98       # where the hop off lands him: his middle, standing, his nose to the trunk


def foot_shape():
    """The trunk's foot and the ground before it, with no comb in reach: (shape, the frame he stands in)."""
    return (Shape(K.standard(9.0, limb=False).boxes, "the tree's foot"), K.P.frame([FOOT_X, 0.0, 0.0], [1.0, 0.0, 0.0], [0.0, 1.0, 0.0]))
