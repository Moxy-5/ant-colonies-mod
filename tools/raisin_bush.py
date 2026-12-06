"""The raisin bush (velvet raisin, Grewia flava), made from scratch (docs/plans/raisin-bush.md; 2026-12-05, the user:
"lets just remake them from scratch"; painted 2026-12-06, the user: "thats alot of faces for a berry bush any ideas?",
then "That sounds perfect build it that way and add the insects to the plan").

    python tools/raisin_bush.py            writes references/raisin_bush_look.html (the artifact "The Raisin Bush")
    python tools/raisin_bush.py counts     prints every bush's size, faces, sheet and perches
    python tools/raisin_bush.py game       writes the bush's blocks into the savanna mod (models, sheets, block states,
                                           its outline, perches and climbing lines; the berries' and raisins' pictures)

The colours are PAL below (one place): change one there and run both commands again.

The bush is grown, not drawn: a few seeded numbers make a fountain of thin stems from one root crown, going up steeply
and arching out and over, and flat sprays of small leaves along them. It is drawn as Minecraft draws its plants:

- **The stems are straight sticks** a pixel thick, each tilted at one of a block model's own angles (a box may turn
  about one axis by -45, -22.5, 0, 22.5 or 45 degrees, and may first be laid along any axis, so a stick rises at 0,
  22.5, 45, 67.5 or 90 degrees, leaning toward one of the four sides). So every stem stands in one of four upright
  planes; forks go off square to their stem.
- **The sprays are painted pictures** (cutout: a texel is see-through or not), a cross of two along each twig: one
  upright (the frond from the side, its droop painted in) and one lying flat (the frond from above, its two rows of
  leaves; its underside painted the leaf's pale felted underside), both turned about the upright to the spray's own
  heading (16 headings, 22.5 degrees apart). The upright pictures' two sides differ (more pale leaves on one), so the
  bush shows two colours as you walk round it, as the real one in a breeze. A texel is a model pixel (16 a block), as
  every Minecraft texture.
- **The round is a change of paint:** one shape a bush and a sheet of paintings for each stage (SHEETS: leafy,
  flowers, green berries, ripe, ripe half eaten, raisins, raisins half eaten). Flowers and fruit are painted at the
  leaf joints (the flower where its berry will hang); a few berry bunches are small boxes (their colour a cell of the
  sheet, see-through when the sheet has no fruit there), so the fruit stands out and an insect sits on a real bump;
  fallen raisins are small boxes on the ground.
- **Climbing lines and perches** for the insects at the fruit (the plan's step 5): a perch is a point on a twig over a
  fruit joint (the way an insect there faces, the berry, whether a box is there); its climbing line runs from the
  ground outside the bush's blocks to a stem's foot, up its sticks and out along the spray's twig.

Elements are written as a block model's: from, to, one turn (axis, angle, origin) and faces with their uv in the
sheet (0 to 16), each face's corners as Minecraft's FaceBakery lays them (CORNERS), so the page draws what the game
will. Units are pixels, y up, the root crown at x = z = 0 on the ground (the middle block x, z in [-8, 8]); a block
model's own coordinates are these plus 8 on x and z. A model may reach a block past its own block on every side
(x, z in [-24, 24]) and y from -16 to 32.
"""
import base64
import io
import json
import math
import random
import zlib
import sys
from pathlib import Path

from PIL import Image

import raisin_bush_boxes
import viewer_page

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
OUT = ROOT / "references/raisin_bush_look.html"
LIMIT = 24.0        # a block model reaches at most a block past its own: 24 px from the middle block's centre
TOP = 32.0          # and at most 2 blocks up
STAGES = ["leafy", "flowers", "green", "ripe", "raisins", "burned"]
SHEETS = ["leafy", "flowers", "green", "ripe", "ripe_half", "raisins", "raisins_half", "burned"]
FRUIT = {"green": "green", "ripe": "ripe", "ripe_half": "ripe", "raisins": "raisin", "raisins_half": "raisin"}
HALF = {"ripe_half", "raisins_half"}


def _hex(h):
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), 255)


# the paint: each a dark, a middle and a light tone
PAL = {k: [_hex(c) for c in v] for k, v in {
    "leaf": ["#546c40", "#6a8452", "#83a067"],      # grey-green, the top of a leaf
    "pale": ["#a3ad8c", "#bcc3a3", "#d2d7bf"],      # its felted underside
    "twig": ["#7f705c", "#938470", "#a59783"],
    "bark": ["#594f44", "#6a5f53", "#7a6f62"],
    "flower": ["#e0a810", "#f4c81c", "#ffe25c"],
    "eye": ["#b87908", "#c98a10", "#d99a20"],
    "stalk": ["#6b7840", "#7d8a4c", "#8f9c5c"],
    "green": ["#76923a", "#93b04c", "#b4cc6c"],
    "ripe": ["#a7421b", "#d0661f", "#f09048"],
    "ripe2": ["#7c2e14", "#a7421b", "#cf6a3a"],
    "raisin": ["#2e1a12", "#4b2b1d", "#70492f"],
    "char": ["#211d1a", "#332d28", "#4a423b"],      # burned: the stems and twigs charred (step 3, my pick)
    "scorched": ["#6e4a2a", "#8a6038", "#a8794a"],  # and the few leaves left on it, scorched brown
}.items()}

# FaceBakery's corners of each face as (x, y, z) picks of the box (0: from, 1: to): corner i takes uv
# (u0, v0), (u0, v1), (u1, v1), (u1, v0) for i = 0 to 3 (BlockFaceUV with no uv turn)
FACES = ["down", "up", "north", "south", "west", "east"]
CORNERS = {
    "down": [(0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)],
    "up": [(0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)],
    "north": [(1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)],
    "south": [(0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)],
    "west": [(0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)],
    "east": [(1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)],
}
NORMALS = {"down": (0, -1, 0), "up": (0, 1, 0), "north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0),
           "east": (1, 0, 0)}
AXES = {"x": (1.0, 0.0, 0.0), "y": (0.0, 1.0, 0.0), "z": (0.0, 0.0, 1.0)}
ANGLES = (-45.0, -22.5, 22.5, 45.0)
DIRS = [(1.0, 0.0, 0.0), (-1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, -1.0, 0.0), (0.0, 0.0, 1.0), (0.0, 0.0, -1.0)]
SIDES = [(1.0, 0.0, 0.0), (0.0, 0.0, 1.0), (-1.0, 0.0, 0.0), (0.0, 0.0, -1.0)]


def add(a, b):
    return tuple(a[i] + b[i] for i in range(3))


def sub(a, b):
    return tuple(a[i] - b[i] for i in range(3))


def mul(a, k):
    return tuple(v * k for v in a)


def dot(a, b):
    return sum(a[i] * b[i] for i in range(3))


def turn(v, axis, deg):
    """v turned about +axis by deg (right-handed, as FaceBakery turns an element)."""
    a = math.radians(deg)
    c, s = math.cos(a), math.sin(a)
    x, y, z = v
    if axis == "x":
        return (x, y * c - z * s, y * s + z * c)
    if axis == "y":
        return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def turned(p, rot):
    if not rot:
        return p
    axis, deg, o = rot
    return add(o, turn(sub(p, o), axis, deg))


def heading(deg):
    """A level direction at a compass angle (0: +x, 90: +z)."""
    a = math.radians(deg)
    return (math.cos(a), 0.0, math.sin(a))


def aim_stick(d):
    """The axis a box is laid along and the one turn (or none) that point it along d as near as a block model can."""
    best = None
    for a in DIRS:
        for c in [None] + [(ax, ang) for ax in "xyz" for ang in ANGLES if AXES[ax] != tuple(abs(v) for v in a)]:
            v = a if c is None else turn(a, c[0], c[1])
            score = dot(v, d)
            if best is None or score > best[0] + 1e-9:
                best = (score, a, c)
    return best[1], best[2]


def aim_card(d):
    """The side a picture is laid along and its turn about the upright that point it along the level direction d."""
    best = None
    for a in SIDES:
        for ang in (0.0,) + ANGLES:
            score = dot(turn(a, "y", ang), d)
            if best is None or score > best[0] + 1e-9:
                best = (score, a, ang)
    return best[1], best[2]


class Sheet:
    """A bush's paintings laid out on one sheet: regions (x, y, w, h in texels), packed in shelves, a texel of gap
    round each; its sides a multiple of 16 (so the block atlas keeps its mipmaps)."""

    def __init__(self):
        self.regions = {}
        self.w = self.h = 0

    def add(self, key, w, h):
        self.regions[key] = [0, 0, int(w), int(h)]
        return key

    def pack(self):
        items = sorted(self.regions.values(), key=lambda r: (-r[3], -r[2]))
        area = sum((r[2] + 1) * (r[3] + 1) for r in items)
        width = 64
        while width * width < area * 1.4:
            width += 16
        x = y = shelf = 0
        for r in items:
            if x + r[2] > width:
                x, y, shelf = 0, y + shelf + 1, 0
            r[0], r[1] = x, y
            x += r[2] + 1
            shelf = max(shelf, r[3])
        self.w = width
        self.h = ((y + shelf + 15) // 16) * 16

    def uv(self, key, c0, r0, c1, r1):
        """A face's uv (0 to 16) from texel corners of a region."""
        x, y, _, _ = self.regions[key]
        return [round((x + c0) * 16 / self.w, 5), round((y + r0) * 16 / self.h, 5),
                round((x + c1) * 16 / self.w, 5), round((y + r1) * 16 / self.h, 5)]


def in_part(p, part):
    """A point of a part (a stem and its sprays) in the bush: the part turned about the upright through the root crown
    by part degrees (right-handed)."""
    return turn(p, "y", part) if part else p


class Element:
    """One box or picture of the model: from, to, one turn (axis, angle, origin) or none, in its part's own frame;
    faces (name -> how its uv is found once the sheet is packed); tag: stick, card, berry, fallen (for counting);
    part: its part's turn about the upright through the root crown (NeoForge lets each part of a composite model be
    turned by any angle, its "transform"; so a stem leans any way, not only toward the four sides)."""

    def __init__(self, lo, hi, rot, faces, tag, part=0.0):
        self.lo, self.hi, self.rot, self.faces, self.tag, self.part = lo, hi, rot, faces, tag, part

    def corner(self, pick):
        return tuple(self.hi[i] if pick[i] else self.lo[i] for i in range(3))

    def points(self):
        """Its eight corners, turned, in the bush."""
        return [in_part(turned(self.corner((i, j, k)), self.rot), self.part) for i in (0, 1) for j in (0, 1) for k in (0, 1)]


class Card:
    """A painted picture: its twig's base o (also its turn's centre), laid along side a, its painting's up u (+y when
    it stands, a level side when it lies flat), w by h texels with the twig's row r0 at its base; turned about the
    upright by angle. Texel (col, row) covers along a [col, col + 1] and up u [r0 + 0.5 - row - 1, r0 + 0.5 - row]."""

    def __init__(self, o, a, u, w, h, r0, angle, part):
        self.o, self.a, self.u, self.w, self.h, self.r0, self.angle, self.part = o, a, u, w, h, r0, angle, part

    def local(self, col, row):
        """A point of the painting (texel corners: col, row from its top left) in its part, turned."""
        p = add(self.o, add(mul(self.a, col), mul(self.u, self.r0 + 0.5 - row)))
        return turned(p, ("y", self.angle, self.o) if self.angle else None)

    def point(self, col, row):
        """The same in the bush."""
        return in_part(self.local(col, row), self.part)

    def element(self, front, back):
        o, a, u = self.o, self.a, self.u
        t0, t1 = self.r0 + 0.5 - self.h, self.r0 + 0.5
        pts = [add(o, add(mul(a, s), mul(u, t))) for s in (0, self.w) for t in (t0, t1)]
        lo = tuple(min(p[i] for p in pts) for i in range(3))
        hi = tuple(max(p[i] for p in pts) for i in range(3))
        flat = [i for i in range(3) if abs(hi[i] - lo[i]) < 1e-9][0]
        names = {0: ("east", "west"), 1: ("up", "down"), 2: ("south", "north")}[flat]
        el = Element(lo, hi, ("y", self.angle, o) if self.angle else None, {}, "card", self.part)

        def texel(p):
            q = sub(p, o)
            return dot(q, a), self.r0 + 0.5 - dot(q, u)
        for name, key in zip(names, (front, back)):
            c0, r0 = texel(el.corner(CORNERS[name][0]))
            c1, r1 = texel(el.corner(CORNERS[name][2]))
            el.faces[name] = ("region", key, c0, r0, c1, r1)
        return el


class Spray:
    """A spray: a twig from base along a level heading, length texels long, straight to bend then drooping droop
    texels to its end; leaves at its joints (every 2 texels, one side then the other); a cross of two pictures, the
    upright one the whole twig, the flat one its level part."""

    def __init__(self, bush, base, deg, length, droop, rng, climb, depth, part):
        """base: in its part (deg its heading there, the part's own +x its stem's way)."""
        self.bush, self.base, self.length, self.droop, self.climb = bush, base, int(length), int(droop), climb
        self.depth = depth            # inner sprays a little darker (deeper in the bush)
        self.part = part
        self.seed = rng.randrange(1 << 30)
        a, angle = aim_card(heading(deg))
        self.dir = in_part(turn(a, "y", angle), part)
        self.at = in_part(base, part)
        n = self.length
        self.bend = n if self.droop == 0 else max(2, int(round(n * rng.uniform(0.45, 0.6))))
        self.rows = []
        for c in range(n):
            f = 0.0 if c < self.bend else (c - self.bend + 1) / (n - self.bend)
            self.rows.append(3 + int(round(self.droop * f ** 1.4)))
        self.joints = []
        side = rng.choice((1, -1))
        for c in range(1, n - 1):
            self.joints.append({"col": c, "side": side})
            side = -side
        up = turn(a, "y", 90.0)      # the flat picture's up: the level side to the twig's left
        self.upright = Card(base, a, (0.0, 1.0, 0.0), n + 3, 7 + self.droop, 3, angle, part)
        self.flat = Card(base, a, up, (n + 3) if self.droop == 0 else (self.bend + 4), 7, 3, angle, part)

    def fits(self):
        for card in (self.upright, self.flat):
            el = card.element("", "")
            if any(abs(el.lo[i]) > LIMIT - 0.5 or abs(el.hi[i]) > LIMIT - 0.5 for i in (0, 2)) or el.hi[1] > TOP:
                return False
            for col in (0, card.w):
                for row in (0, card.h):
                    p = card.point(col, row)
                    if abs(p[0]) > LIMIT - 0.5 or abs(p[2]) > LIMIT - 0.5 or p[1] > TOP:
                        return False
        return True

    def fruit_joints(self):
        return [j for j in self.joints if j.get("fruit")]


class Stem:
    """A stem: its joints in its part (its own +x its way), the same in the bush, the climbing line up to its foot,
    its part's turn."""

    def __init__(self, joints, climb, part):
        self.joints, self.climb, self.part = joints, climb, part
        self.world = [in_part(j, part) for j in joints]

    def length(self):
        return sum(math.dist(a, b) for a, b in zip(self.joints, self.joints[1:]))

    def at(self, s):
        """The point s px along it, and how many of its joints lie before it."""
        for i, (a, b) in enumerate(zip(self.joints, self.joints[1:])):
            d = math.dist(a, b)
            if s <= d or i == len(self.joints) - 2:
                f = min(1.0, s / d) if d else 0.0
                return add(a, mul(sub(b, a), f)), i + 1
            s -= d


class Bush:
    def __init__(self, seed):
        self.rng = random.Random(seed)
        self.sheet = Sheet()
        self.sheet.add("bark", 16, 16)
        self.sheet.add("twig", 16, 16)
        self.elements = []
        self.sprays = []
        self.berries = []        # (centre in its part, size, cell, part)
        self.fallen = []
        self.part = 0.0          # the part being built

    def stick(self, p, d, length, t, tile, last):
        """A straight stick from p along d (snapped to a block model's angles), length px, t thick; returns its end."""
        a, rot = aim_stick(d)
        i = [k for k in range(3) if a[k]][0]
        ext = length + t / 2
        lo, hi = list(p), list(p)
        for k in range(3):
            if k == i:
                lo[k], hi[k] = (p[k], p[k] + ext) if a[k] > 0 else (p[k] - ext, p[k])
            else:
                lo[k], hi[k] = p[k] - t / 2, p[k] + t / 2
        el = Element(tuple(lo), tuple(hi), (rot[0], rot[1], p) if rot else None, {}, "stick", self.part)
        start = [n for n, v in NORMALS.items() if v == tuple(-x for x in a)][0]
        end = [n for n, v in NORMALS.items() if v == a][0]
        for name in FACES:
            if name == start or (name == end and not last):
                continue
            el.faces[name] = ("tile", tile)
        self.elements.append(el)
        return turned(add(p, mul(a, length)), el.rot)

    def stem(self, foot, deg, segs, thick, climb_from=None):
        """A stem from foot (in the bush) toward compass heading deg: its own part, turned to deg, the stem along the
        part's +x (its sticks lean toward +x at a block model's angles)."""
        self.part = -deg
        p = in_part(foot, deg)       # the foot in the part's own frame
        joints = [p]
        for k, (slope, length) in enumerate(segs):
            s = math.radians(slope)
            d = (math.cos(s), math.sin(s), 0.0)
            p = self.stick(p, d, length, thick[k] if k < len(thick) else 1.0, "bark" if p[1] < 8 else "twig",
                           k == len(segs) - 1)
            joints.append(p)
        if climb_from is None:
            side = heading(deg)
            out = 0.0
            while max(abs(foot[0] + side[0] * out), abs(foot[2] + side[2] * out)) < LIMIT + 1.5:
                out += 0.5
            climb = [(foot[0] + side[0] * out, 0.0, foot[2] + side[2] * out)]
        else:
            climb = climb_from
        return Stem(joints, climb, self.part)

    def spray(self, base, deg, length, droop, climb, depth=1.0):
        """A spray, shortened till it fits inside the model; None if it cannot."""
        while length >= 3:
            s = Spray(self, base, deg, length, droop, self.rng, climb, depth, self.part)
            if s.fits():
                self.sprays.append(s)
                return s
            length -= 1
            droop = max(0, droop - 1)
        return None

    def dress(self, stem, start, gap, lengths, droops, ends, angles=(45.0, 67.5), depth=1.0):
        """Side sprays along a stem from start (a share of its length), every gap px, one side then the other, and a
        spray on its end (lengths, droops: (low, high) for the sides; ends: (length, droop) ranges for its end)."""
        rng = self.rng
        self.part = stem.part
        total = stem.length()
        s = total * start
        side = rng.choice((1, -1))
        while s < total - 1.5:
            p, k = stem.at(s)
            f = s / total
            deg = side * rng.choice(angles if f < 0.8 else angles[:2])
            self.spray(p, deg, rng.randint(*lengths), int(round(droops[0] + (droops[1] - droops[0]) * f)),
                       stem.climb + stem.world[:k] + [in_part(p, stem.part)], depth)
            side = -side
            s += rng.uniform(*gap)
        end = stem.joints[-1]
        self.spray(end, 0.0, rng.randint(*ends[0]), rng.randint(*ends[1]), stem.climb + stem.world, depth)

    def finish(self, fruiting=True, bumps=8):
        """Fruit at the joints, the berry boxes at a few of them, the sheet laid out and the pictures made."""
        rng = self.rng
        if fruiting:
            for s in self.sprays:
                for j in s.joints:
                    if j["side"] > 0 and j["col"] % 4 in (1, 2) and rng.random() < 0.6:
                        j["fruit"] = True
                        j["twin"] = rng.random() < 0.4
                        j["ripe"] = "ripe" if rng.random() < 0.6 else "ripe2"
            joints = [(s, j) for s in self.sprays for j in s.fruit_joints()]
            rng.shuffle(joints)
            for i, (s, j) in enumerate(joints):
                j["group"] = "A" if i % 2 == 0 else "B"
            # the berry boxes: on outer sprays' upright pictures, spread round the bush
            outer = [(s, j) for s, j in joints if math.hypot(s.at[0], s.at[2]) > 6 and s.at[1] > 6]
            outer.sort(key=lambda sj: math.atan2(sj[0].at[2], sj[0].at[0]))
            step = max(1, len(outer) // bumps) if outer else 1
            for s, j in outer[::step][:bumps]:
                j["box"] = True
        for k, s in enumerate(self.sprays):
            s.key = k
            self.sheet.add(f"u{k}f", s.upright.w, s.upright.h)
            self.sheet.add(f"u{k}b", s.upright.w, s.upright.h)
            self.sheet.add(f"f{k}t", s.flat.w, s.flat.h)
            self.sheet.add(f"f{k}b", s.flat.w, s.flat.h)
            self.elements.append(s.upright.element(f"u{k}f", f"u{k}b"))
            self.elements.append(s.flat.element(f"f{k}t", f"f{k}b"))
            for j in s.fruit_joints():
                if not j.get("box"):
                    continue
                c, r = j["col"], s.rows[j["col"]]
                cell = "berry" + j["group"]
                if j["twin"]:
                    for dc in (-0.25, 1.25):
                        self.berries.append((s.upright.local(c + dc, r + 3.0), 1.25, cell, s.part))
                else:
                    self.berries.append((s.upright.local(c + 1.0, r + 3.0), 1.5, cell, s.part))
        if fruiting:
            for cell in ("berryA", "berryB", "fallen"):
                self.sheet.add(cell, 2, 2)
            for centre, size, cell, part in self.berries:
                h = size / 2
                el = Element(sub(centre, (h, h, h)), add(centre, (h, h, h)), None,
                             {n: ("cell", cell) for n in FACES}, "berry", part)
                self.elements.append(el)
            for _ in range(rng.randint(5, 8)):
                a = math.radians(rng.uniform(0, 360))
                r = rng.uniform(3, 13)
                x, z = math.cos(a) * r, math.sin(a) * r
                el = Element((x - 0.625, 0.0, z - 0.625), (x + 0.625, 0.75, z + 0.625), None,
                             {n: ("cell", "fallen") for n in FACES if n != "down"}, "fallen")
                self.elements.append(el)
                self.fallen.append((x, 0.75, z))
        self.sheet.pack()

    # ---- the paint ----
    def paint(self, name):
        img = Image.new("RGBA", (self.sheet.w, self.sheet.h), (0, 0, 0, 0))
        px = img.load()
        for tile in ("bark", "twig"):
            x0, y0, w, h = self.sheet.regions[tile]
            rng = random.Random(zlib.crc32(tile.encode()))   # (was hash(tile): Python's string hash changes every run)
            pal = PAL["char" if name == "burned" else tile]
            for y in range(h):
                for x in range(w):
                    k = rng.random()
                    px[x0 + x, y0 + y] = pal[0 if k < 0.22 else 2 if k > 0.84 else 1]
        fruit = FRUIT.get(name)
        if fruit:
            for cell in ("berryA", "berryB"):
                if cell == "berryB" and name in HALF:
                    continue
                pal = PAL[fruit]
                x0, y0, _, _ = self.sheet.regions[cell]
                for (dx, dy), k in zip(((0, 0), (1, 0), (0, 1), (1, 1)), (2, 1, 1, 0)):
                    px[x0 + dx, y0 + dy] = pal[k]
            if fruit == "raisin":
                x0, y0, _, _ = self.sheet.regions["fallen"]
                for (dx, dy), k in zip(((0, 0), (1, 0), (0, 1), (1, 1)), (2, 1, 1, 0)):
                    px[x0 + dx, y0 + dy] = PAL["raisin"][k]
        for s in self.sprays:
            for key, card, look in ((f"u{s.key}f", s.upright, "front"), (f"u{s.key}b", s.upright, "back"),
                                    (f"f{s.key}t", s.flat, "top"), (f"f{s.key}b", s.flat, "under")):
                x0, y0, w, h = self.sheet.regions[key]
                paint_card(px, x0, y0, w, h, s, card is s.upright, look, name)
        return img

    def data_url(self, name):
        buf = io.BytesIO()
        self.paint(name).save(buf, "PNG", optimize=True)
        return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()

    # ---- the insects' perches and climbing lines ----
    def perches(self):
        climbs, out = [], []
        for s in self.sprays:
            js = s.fruit_joints()
            if not js:
                continue
            climbs.append([[round(v, 3) for v in p] for p in s.climb])
            ci = len(climbs) - 1
            for j in js:
                c = j["col"]
                twig = [s.upright.point(k + 0.5, s.rows[k] + 0.5) for k in range(0, c + 1)]
                at = s.upright.point(c + 0.5, s.rows[c])
                berry = s.upright.point(c + (0.5 if j["twin"] else 1.0), s.rows[c] + 3.0)
                out.append({"at": [round(v, 3) for v in at], "face": [round(v, 3) for v in s.dir],
                            "berry": [round(v, 3) for v in berry], "group": j["group"], "box": bool(j.get("box")),
                            "climb": ci, "twig": [[round(v, 3) for v in p] for p in twig]})
        return climbs, out

    def stats(self):
        pts = [p for e in self.elements if e.tag != "fallen" for p in e.points()]
        lo = [min(p[i] for p in pts) for i in range(3)]
        hi = [max(p[i] for p in pts) for i in range(3)]
        by = {}
        for e in self.elements:
            by[e.tag] = by.get(e.tag, 0) + len(e.faces)
        fits = all(-LIMIT - 0.01 <= e.lo[i] and e.hi[i] <= LIMIT + 0.01 for e in self.elements for i in (0, 2)) \
            and all(-16 <= e.lo[1] and e.hi[1] <= TOP for e in self.elements) \
            and all(abs(p[0]) <= LIMIT + 0.01 and abs(p[2]) <= LIMIT + 0.01 and p[1] <= TOP + 0.01
                    for e in self.elements for p in e.points())
        return {"tall": round(hi[1] / 16, 2), "wide": round((hi[0] - lo[0]) / 16, 2),
                "deep": round((hi[2] - lo[2]) / 16, 2), "faces": sum(by.values()), "by": by,
                "elements": len(self.elements), "sprays": len(self.sprays), "sheet": [self.sheet.w, self.sheet.h],
                "perches": len(self.perches()[1]), "fits": fits}

    def uvs(self, k, e):
        """Element k's faces' uv in the sheet (0 to 16), in FACES order of its faces."""
        out = {}
        for name, how in e.faces.items():
            if how[0] == "region":
                uv = self.sheet.uv(how[1], *how[2:])
            elif how[0] == "tile":
                w = abs(dot(sub(e.hi, e.lo), (1, 0, 0) if name in ("down", "up", "north", "south") else (0, 0, 1)))
                h = abs(dot(sub(e.hi, e.lo), (0, 0, 1) if name in ("down", "up") else (0, 1, 0)))
                rng = random.Random(k * 7 + FACES.index(name))
                ou, ov = rng.uniform(0, max(0.0, 16 - w)), rng.uniform(0, max(0.0, 16 - h))
                ou, ov = math.floor(ou * 4) / 4, math.floor(ov * 4) / 4
                w, h = min(w, 16.0), min(h, 16.0)       # a stick longer than its tile (the top stems) stretches it a little
                uv = self.sheet.uv(how[1], ou, ov, ou + w, ov + h)
            else:
                uv = self.sheet.uv(how[1], 0, 0, 2, 2)
            out[name] = uv
        return out

    def outline(self):
        """The bush's rough outline for clicking and the block's outline: three boxes stacked (its lower, middle and top
        layers), each as wide as the model's pieces in it, in pixels round the root crown (unturned)."""
        pts = []
        for e in self.elements:
            if e.tag == "fallen":
                continue
            for i in range(5):
                for j in range(5):
                    for k in range(5):
                        q = tuple(e.lo[a] + (e.hi[a] - e.lo[a]) * (i, j, k)[a] / 4 for a in range(3))
                        pts.append(in_part(turned(q, e.rot), e.part))
        top = min(TOP, max(p[1] for p in pts))
        cuts = [0.0, round(top * 0.4 * 2) / 2, round(top * 0.75 * 2) / 2, math.ceil(top * 2) / 2]
        boxes = []
        for a, b in zip(cuts, cuts[1:]):
            ps = [p for p in pts if a - 0.01 <= p[1] <= b + 0.01] or pts
            x0 = max(-LIMIT, math.floor(min(p[0] for p in ps) * 2) / 2)
            x1 = min(LIMIT, math.ceil(max(p[0] for p in ps) * 2) / 2)
            z0 = max(-LIMIT, math.floor(min(p[2] for p in ps) * 2) / 2)
            z1 = min(LIMIT, math.ceil(max(p[2] for p in ps) * 2) / 2)
            boxes.append([x0, a, z0, x1, b, z1])
        return boxes

    def pack(self, sheets=SHEETS):
        els = []
        for k, e in enumerate(self.elements):
            rot = [-1, 0, 0, 0, 0] if not e.rot else ["xyz".index(e.rot[0]), e.rot[1], *e.rot[2]]
            rot.append(round(e.part, 4))
            faces = [[FACES.index(name), *uv] for name, uv in self.uvs(k, e).items()]
            els.append([*[round(v, 4) for v in e.lo], *[round(v, 4) for v in e.hi],
                        *[round(v, 4) if isinstance(v, float) else v for v in rot], faces])
        climbs, perches = self.perches()
        made = {}
        sheet_urls = {}
        for name in sheets:
            sheet_urls[name] = made.setdefault(name, self.data_url(name))
        return {"els": els, "sheet": [self.sheet.w, self.sheet.h], "sheets": sheet_urls, "climbs": climbs,
                "perches": perches, "fallen": [[round(v, 3) for v in p] for p in self.fallen], "stats": self.stats()}


def paint_card(px, x0, y0, w, h, s, upright, look, name):
    """One side of one of a spray's pictures, for one sheet (look: front or back of the upright, top or under of the
    flat one)."""
    rng = random.Random(s.seed * 4 + ("front", "back", "top", "under").index(look))
    pale_share = {"front": 0.04, "back": 0.18, "top": 0.0, "under": 1.0}[look]
    dim = s.depth

    def put(c, r, colour):
        if 0 <= c < w and 0 <= r < h:
            px[x0 + c, y0 + r] = tuple(int(v * dim) for v in colour[:3]) + (255,)

    n = s.length if upright else min(s.length, w - 3)
    rows = s.rows if upright else [3] * n
    fruit = FRUIT.get(name)
    burned = name == "burned"
    # the leaves (a slanted oval forward of each joint), then the twig over them; burned (step 3): the twigs left
    # charred and one leaf in eight hanging on scorched (my pick)
    for j in s.joints:
        c = j["col"]
        if c >= n:
            continue
        r = rows[c]
        big = rng.random() < 0.45
        pal = PAL["pale" if rng.random() < pale_share else "leaf"]
        if burned:
            if rng.random() >= 0.125:
                continue
            pal, big = PAL["scorched"], False
        sgn = -1 if j["side"] > 0 else 1
        stamp = [(0, 1, 0), (1, 1, 1), (0, 2, 1), (1, 2, 1), (2, 2, 2)] + ([(1, 3, 1), (2, 3, 2)] if big else [])
        for dc, dr, k in stamp:
            put(c + dc, r + sgn * dr, pal[k])
    if burned:
        pass
    elif upright:
        r = rows[n - 1]
        tip = PAL["pale" if rng.random() < pale_share else "leaf"]
        put(n, r, tip[1])
        put(n + 1, r + (1 if s.droop else 0), tip[2])
        if s.droop == 0:
            put(n + 1, r - 1, tip[2])
    else:
        if s.droop == 0:
            put(n, 3, PAL["leaf" if look == "top" else "pale"][1])
            put(n + 1, 3, PAL["leaf" if look == "top" else "pale"][2])
    last = None
    for c in range(n):
        r = rows[c]
        tone = PAL["char" if burned else "twig"][rng.choice((0, 1, 1, 2))]
        if last is not None and r - last > 1:
            for rr in range(last + 1, r):
                put(c, rr, tone)
        put(c, r, tone)
        last = r
    # the flowers and the fruit at the fruiting joints, hanging under the twig
    for j in s.fruit_joints():
        c = j["col"]
        if c >= n:
            continue
        r = rows[c]
        if burned:
            continue
        if name == "flowers":
            for dc, dr in ((0, 1), (-1, 2), (1, 2), (0, 3)):
                put(c + dc, r + dr, PAL["flower"][rng.choice((1, 1, 2))])
            put(c, r + 2, PAL["eye"][1])
            continue
        if not fruit or (name in HALF and j["group"] == "B"):
            continue
        if look == "top":
            # from above only a berry's top beside the twig
            if not j.get("box"):
                pal = PAL[j["ripe"] if fruit == "ripe" else fruit]
                put(c, r + 2, pal[2])
                put(c + 1, r + 2, pal[1])
            continue
        put(c, r + 1, PAL["stalk"][1])
        if j.get("box"):
            continue
        pal = PAL[j["ripe"] if fruit == "ripe" else fruit]
        if fruit == "raisin":
            cells = ([(-1, 2, 1), (1, 2, 1), (-1, 3, 0), (0, 3, 1), (1, 3, 0)] if j["twin"]
                     else [(0, 2, 2), (0, 3, 1), (1, 3, 0)])
        else:
            cells = ([(-1, 2, 2), (0, 2, 0), (1, 2, 2), (-1, 3, 1), (0, 3, 1), (1, 3, 0)] if j["twin"]
                     else [(0, 2, 2), (1, 2, 1), (0, 3, 1), (1, 3, 0)])
        for dc, dr, k in cells:
            put(c + dc, r + dr, pal[k])


# ---- the bushes ----
def foot(rng, deg, spread=1.0):
    """Where a stem heading deg leaves the root crown: a little out from the middle its way."""
    out, across = heading(deg), heading(deg + 90)
    r, off = rng.uniform(0.6, 2.2) * spread, rng.uniform(-0.8, 0.8) * spread
    return (out[0] * r + across[0] * off, 0.0, out[2] * r + across[2] * off)


def grown(seed):
    """A grown bush: 5 stems arching out and over all round its sides (most forking once, 30 to 45 degrees off) and 2
    upright ones making its top, all from a root crown a few pixels across."""
    bush = Bush(seed)
    rng = bush.rng
    u = rng.uniform
    start = u(0, 360)
    for i in range(5):
        deg = start + i * 72 + u(-12, 12)
        segs = [(rng.choice((90.0, 67.5)), u(4.5, 6.0)), (67.5, u(4.0, 5.5)), (45.0, u(4.0, 5.0)), (22.5, u(3.0, 4.0)),
                (0.0, u(2.0, 3.0)), (-45.0, u(1.5, 2.5))]
        stem = bush.stem(foot(rng, deg), deg, segs, (1.5, 1.25, 1.25))
        bush.dress(stem, 0.32, (2.8, 3.6), (6, 9), (1, 3), ((7, 9), (3, 5)))
        if rng.random() < 0.75:
            k = rng.choice((1, 2))
            fdeg = deg + rng.choice((1, -1)) * u(30, 45)
            fsegs = [(67.5, u(3.5, 4.5)), (45.0, u(3.5, 4.5)), (22.5, u(3.0, 4.0)), (0.0, u(2.0, 3.0)),
                     (-45.0, u(1.5, 2.0))]
            fork = bush.stem(stem.world[k], fdeg, fsegs, (1.0,), climb_from=stem.climb + stem.world[:k + 1])
            bush.dress(fork, 0.3, (2.8, 3.6), (5, 8), (1, 3), ((6, 8), (3, 5)))
    # the top: two upright stems bending only a little out at their tops, their sprays going off sideways and back
    # over the middle so the crown is round, not two lobes
    for deg in (start + 36 + u(-20, 20), start + 216 + u(-20, 20)):
        segs = [(90.0, u(14.5, 16.5)), (67.5, u(3.5, 4.5)), (45.0, u(2.5, 3.5)), (22.5, u(1.5, 2.5))]
        stem = bush.stem(foot(rng, deg), deg, segs, (1.25,))
        bush.dress(stem, 0.34, (2.0, 2.6), (5, 7), (1, 3), ((5, 7), (2, 4)), angles=(45.0, 90.0, 112.5), depth=0.9)
    bush.finish()
    return bush


def young(seed):
    """A young bush, one block, knee high: 4 or 5 short stems all round, no fruit yet."""
    bush = Bush(seed + 100)
    rng = bush.rng
    u = rng.uniform
    n = rng.randint(4, 5)
    start = u(0, 360)
    for i in range(n):
        deg = start + i * 360 / n + u(-15, 15)
        segs = [(67.5, u(3.0, 4.0)), (45.0, u(2.5, 3.5)), (22.5, u(2.0, 3.0))]
        stem = bush.stem(foot(rng, deg, 0.4), deg, [(s, l * 0.85) for s, l in segs], (1.0,))
        bush.dress(stem, 0.4, (2.2, 3.0), (3, 4), (1, 2), ((4, 5), (2, 3)))
    bush.finish(fruiting=False)
    return bush


def sprout(seed):
    """A sprout: two shoots, a spray each."""
    bush = Bush(seed + 200)
    rng = bush.rng
    deg = rng.uniform(0, 360)
    for d in (deg, deg + 180 + rng.uniform(-30, 30)):
        stem = bush.stem((0.0, 0.0, 0.0), d, [(90.0, rng.uniform(2.0, 3.0)), (67.5, rng.uniform(1.5, 2.5))], (1.0,))
        bush.part = stem.part
        bush.spray(stem.joints[-1], rng.choice((-22.5, 22.5)), rng.randint(4, 5), 1, stem.climb + stem.world)
    bush.finish(fruiting=False)
    return bush


# ---- the page ----
def look(name):
    geo = json.loads((ASSETS / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    d = geo["description"]
    keep = ("name", "parent", "pivot", "rotation", "cubes")
    bones = [{k: b[k] for k in keep if k in b} for b in geo["bones"]]
    for b in bones:
        b["cubes"] = [{k: c[k] for k in ("origin", "size", "uv", "rotation", "pivot") if k in c} for c in b.get("cubes", [])]
    png = (ASSETS / f"textures/entity/{name}.png").read_bytes()
    return {"bones": bones, "texture": "data:image/png;base64," + base64.b64encode(png).decode(),
            "w": d["texture_width"], "h": d["texture_height"]}


def pose(clip):
    """A clip's first key of every channel (the pose it starts in)."""
    raw = json.loads((ASSETS / "animations/entity/impala.animation.json").read_text(encoding="utf-8"))["animations"]
    c = raw[clip]
    bones = {}
    for bone, chans in c["bones"].items():
        bones[bone] = {}
        for ch, keys in chans.items():
            if isinstance(keys, list):
                keys = {"0": keys}
            v = sorted(keys.items(), key=lambda kv: float(kv[0]))[0][1]
            if isinstance(v, dict):
                v = v.get("post", v.get("vector", v.get("pre")))
            bones[bone][ch] = {"0": v}
    return {clip: {"animation_length": 0.05, "loop": True, "bones": bones}}


SEEDS = [11, 23, 37]
KINDS = (("grown", grown), ("young", young), ("sprout", sprout))


# ---- the game's files (the plan's step 2) ----
GAME = ROOT / "savanna/src/main/resources"
MODELS = GAME / "assets/antcolonies/models/block/raisin_bush"
TEXTURES = GAME / "assets/antcolonies/textures/block/raisin_bush"
BLOCKSTATES = GAME / "assets/antcolonies/blockstates"
DATA = GAME / "data/antcolonies/raisin_bush"
QUARTERS = {"north": 0, "east": 1, "south": 2, "west": 3}   # a block state's turn: quarters clockwise from above
ROUND = ["leafy", "flowers", "green", "ripe", "raisins", "burned"]  # the grown bush's stages (its block state's "stage";
                                                                # burned: top-killed by a fire, step 3)
BITES = 12                                                    # the fruit a bush holds when it ripens (the plan's fruit left)
BLOCKS = {"grown": "raisin_bush", "young": "raisin_bush_young", "sprout": "raisin_bush_sprout"}


def sheet_for(stage, bites):
    """The sheet a grown bush is painted with: its stage's, the half one with 6 bites or fewer left, the leafy one when
    picked bare (the game's RaisinBushBlock.sheet says the same)."""
    if stage not in ("ripe", "raisins"):
        return stage
    return stage if bites > BITES // 2 else f"{stage}_half" if bites > 0 else "leafy"


def r4(v):
    return round(v, 4)


def element_json(bush, k, e):
    j = {"from": [r4(e.lo[0] + 8), r4(e.lo[1]), r4(e.lo[2] + 8)], "to": [r4(e.hi[0] + 8), r4(e.hi[1]), r4(e.hi[2] + 8)]}
    if e.rot:
        axis, angle, o = e.rot
        j["rotation"] = {"origin": [r4(o[0] + 8), r4(o[1]), r4(o[2] + 8)], "axis": axis, "angle": angle}
    j["faces"] = {name: {"uv": uv, "texture": "#sheet"} for name, uv in bush.uvs(k, e).items()}
    return j


def write_json(path, data, compact=True):
    path.parent.mkdir(parents=True, exist_ok=True)
    text = json.dumps(data, separators=(",", ":")) if compact else json.dumps(data, indent=2)
    path.write_text(text + "\n", encoding="utf-8")


def paint_particle():
    """The bush's break particles: a 16 by 16 of its leaves' two sides."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    rng = random.Random(5)
    for y in range(16):
        for x in range(16):
            k = rng.random()
            px[x, y] = PAL["pale" if k < 0.2 else "leaf"][rng.randrange(3)]
    return img


def paint_fruit(kind):
    """An item's picture: a bunch of three berries (ripe) or raisins, a little stalk at its top."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    pal = PAL["ripe"] if kind == "berries" else PAL["raisin"]
    for x, y in ((8, 2), (8, 3), (7, 4), (9, 4), (6, 5), (10, 5)):
        px[x, y] = PAL["stalk"][1]
    rng = random.Random(9)
    for cx, cy in ((5.0, 8.5), (11.0, 8.5), (8.0, 12.0)):
        r = 3.1 if kind == "berries" else 2.7
        for y in range(16):
            for x in range(16):
                dx, dy = x + 0.5 - cx, y + 0.5 - cy
                d = math.hypot(dx, dy)
                if d > r:
                    continue
                light = -(dx + dy) / (r * 1.6)              # lit from the top left
                tone = 2 if light > 0.35 else 0 if light < -0.3 or d > r - 0.8 else 1
                if kind == "raisins" and rng.random() < 0.25:
                    tone = max(0, tone - 1)                    # wrinkles
                px[x, y] = pal[tone]
        if kind == "berries":
            px[int(cx - 1), int(cy - 1)] = (255, 214, 160, 255)  # the shine
    return img


def game():
    """Writes the bush's blocks into the savanna mod: each shape's parts (a stem and its sprays, turned to its heading by
    its "transform"), a composite model a shape and sheet, the sheets, the block states, the outline, perches and
    climbing lines the game reads, the berries' and raisins' item pictures."""
    for folder in (MODELS, TEXTURES, DATA):
        if folder.exists():
            for old in sorted(folder.rglob("*"), reverse=True):
                old.unlink() if old.is_file() else old.rmdir()
    write_json(MODELS / "guard.json", {"textures": {"particle": "antcolonies:block/raisin_bush/particle"}}, False)
    TEXTURES.mkdir(parents=True, exist_ok=True)
    paint_particle().save(TEXTURES / "particle.png", optimize=True)
    items = GAME / "assets/antcolonies/textures/item"
    for kind, name in (("berries", "raisin_berries"), ("raisins", "raisins")):
        paint_fruit(kind).save(items / f"{name}.png", optimize=True)
        write_json(GAME / f"assets/antcolonies/models/item/{name}.json",
                   {"parent": "minecraft:item/generated", "textures": {"layer0": f"antcolonies:item/{name}"}}, False)
    report = []
    for kind, make in KINDS:
        sheets = SHEETS if kind == "grown" else ["leafy"]
        for n, seed in enumerate(SEEDS):
            bush = make(seed)
            st = bush.stats()
            assert st["fits"], f"{kind} {n} does not fit in a block model"
            name = f"{kind}_{n}"
            # the parts: the elements grouped by their part's turn
            parts = {}
            for k, e in enumerate(bush.elements):
                parts.setdefault(round(e.part, 4), []).append(element_json(bush, k, e))
            children = {}
            for i, (turn, els) in enumerate(parts.items()):
                write_json(MODELS / name / f"p{i}.json",
                           {"render_type": "minecraft:cutout", "ambientocclusion": False, "elements": els})
                children[f"p{i}"] = {"parent": f"antcolonies:block/raisin_bush/{name}/p{i}"}
                if turn:
                    children[f"p{i}"]["transform"] = {"rotation": {"y": turn}, "origin": "center"}
            for sheet in sheets:
                png = f"{name}_{sheet}" if kind == "grown" else name
                bush.paint(sheet).save(TEXTURES / f"{png}.png", optimize=True)
                kids = {key: {**c, "textures": {"sheet": f"antcolonies:block/raisin_bush/{png}"}}
                        for key, c in children.items()}
                write_json(MODELS / f"{png}.json",
                           {"loader": "neoforge:composite", "render_type": "minecraft:cutout", "ambientocclusion": False,
                            "textures": {"particle": "antcolonies:block/raisin_bush/particle"}, "children": kids})
            climbs, perches = bush.perches()
            write_json(DATA / f"{name}.json",
                       {"note": "written by tools/raisin_bush.py game; pixels round the root crown (y up from the "
                                "ground), unturned (the block state's facing turns it, quarters clockwise from above)",
                        "outline": bush.outline(), "faces": st["faces"], "climbs": climbs, "perches": perches,
                        "fallen": [[round(v, 3) for v in p] for p in bush.fallen]}, False)
            report.append(f"{name}: {len(parts)} parts, {st['faces']} faces, sheet {st['sheet']}, {st['perches']} perches")
    # the block states
    variants = {}
    for bites in range(BITES + 1):
        for facing, q in QUARTERS.items():
            for shape in range(len(SEEDS)):
                for stage in ROUND:
                    v = {"model": f"antcolonies:block/raisin_bush/grown_{shape}_{sheet_for(stage, bites)}"}
                    if q:
                        v["y"] = 90 * q
                    variants[f"bites={bites},facing={facing},shape={shape},stage={stage}"] = v
    write_json(BLOCKSTATES / "raisin_bush.json", {"variants": variants})
    for kind in ("young", "sprout"):
        variants = {}
        for facing, q in QUARTERS.items():
            for shape in range(len(SEEDS)):
                v = {"model": f"antcolonies:block/raisin_bush/{kind}_{shape}"}
                if q:
                    v["y"] = 90 * q
                variants[f"facing={facing},shape={shape}"] = v
        write_json(BLOCKSTATES / f"{BLOCKS[kind]}.json", {"variants": variants}, False)
    write_json(BLOCKSTATES / "raisin_bush_guard.json",
               {"variants": {"": {"model": "antcolonies:block/raisin_bush/guard"}}}, False)
    texels = sum(Image.open(f).size[0] * Image.open(f).size[1] for f in TEXTURES.glob("*.png"))
    print("\n".join(report))
    print(f"{len(list(TEXTURES.glob('*.png')))} sheets, {texels} texels in the block atlas")


def main():
    if len(sys.argv) > 1 and sys.argv[1] == "game":
        game()
        return
    if len(sys.argv) > 1 and sys.argv[1] == "counts":
        for kind, make in KINDS:
            for s in SEEDS:
                st = make(s).stats()
                print(kind, s, st)
        return
    first = raisin_bush_boxes
    data = {
        "stages": STAGES, "sheets": SHEETS,
        "bushes": {kind: [make(s).pack(SHEETS if kind == "grown" else ["leafy"]) for s in SEEDS] for kind, make in KINDS},
        "first": {"colours": first.COLOURS, "under": first.UNDER, "flat": sorted(first.FLAT),
                  "endless": sorted(first.ENDLESS), "stages": first.STAGES, "bushes": first.packs()},
        "impala": [
            {"key": "ewe", "label": "Impala ewe", "look": look("impala_female"), "clips": pose("idle")},
            {"key": "ram", "label": "Impala ram", "look": look("impala"), "clips": pose("idle")},
        ],
    }
    viewer_page.build("raisin_bush.template.html", data, OUT)


if __name__ == "__main__":
    main()
