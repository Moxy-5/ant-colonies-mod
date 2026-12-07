"""The savanna lilies: the river lily (Crinum) and the impala lily (Adenium multiflorum), the death's head hawkmoth's
flowers (docs/plans/lilies-and-moth.md, step 1: the looks offline; 2026-12-06, the user: "Yes, start step 1").

    python tools/savanna_lilies.py          writes references/savanna_lilies_look.html (the artifact "The Savanna Lilies")
    python tools/savanna_lilies.py counts   prints every plant's size and faces at every stage

Grown, not drawn, as the raisin bush is (tools/raisin_bush.py, whose block model pieces this reuses: straight sticks
at a block model's angles, painted cutout pictures, each leaf, stem or branch its own part of a composite model turned
to any heading about the upright through the plant's middle). Units are pixels (16 a block), y up, the plant's middle
at x = z = 0 on the ground; a block model may reach a block past its own on every side and two blocks up.

- **The river lily:** a neck of leaf bases over the bulb, a fountain of strap leaves (each leaf one part: a standing
  picture of its arch seen from the side, and two flat strips along it, rising then drooping, its top seen from
  above), and in flower a stem leaning out of them with a head of trumpets (each a cross of two pictures, a standing
  one of its nodding profile and a flat one of its mouth from above). Each trumpet's mouth is a perch, where the moth
  hovers to drink.
- **The impala lily:** a swollen trunk of stacked boxes (each layer a square and a square turned 45 degrees, so it
  reads round), thick branches as sticks turned up, and at the branch tips crosses of three pictures (two standing,
  one flat) holding its flowers, its leaves or nothing, by the stage; its pods two sticks in a V.

Stage one of step 1 (this): the shapes in plain colours, one colour a material (PLAIN), for the user's OK before the
paint.
"""
import base64
import io
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

import raisin_bush as rb
import viewer_page

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "references/savanna_lilies_look.html"
SEEDS = [7, 11, 5]          # 14, 15 and 16 leaves on a grown river lily

# the plain colours: one a material (stage one of step 1, the shapes)
PLAIN = {k: rb._hex(v) for k, v in {
    "leaf": "#5d8a3a",        # the river lily's strap leaves, fresh green
    "neck": "#c3d29e",        # its pale leaf bases over the bulb
    "scape": "#6f9c45",       # its flower stem
    "trumpet": "#f3eee4",     # its white trumpets
    "bud": "#d78aa0",         # its pink buds
    "seed": "#86a13e",        # its round green seed pods
    "bark": "#9b968f",        # the impala lily's swollen grey trunk
    "twig": "#8f8b82",        # its thick branches
    "star": "#f6f1ec",        # its white star flowers
    "glossy": "#2f5b2b",      # its glossy dark leaves
    "pod": "#7d8b48",         # its horn pods
}.items()}

# a picture's corners (in its texels) and its painting: painter(put, look) where put(col, row, material)
STAGES = {"river": ["leafy", "buds", "flowering", "seed"], "impala": ["leafy", "bare", "flowering", "pods"]}
SIZES = {"river": ["grown", "young", "sprout"], "impala": ["grown", "young", "seedling"]}
BUDGET = {"river": 200, "impala": 600}


class Plant(rb.Bush):
    """A plant on the raisin bush's pieces: sticks (Bush.stick, Bush.stem), pictures (raisin_bush.Card), parts; its own
    materials (tiles of one colour) and its pictures' painters."""

    def __init__(self, seed, tiles):
        self.rng = random.Random(seed)
        self.sheet = rb.Sheet()
        for t in tiles:
            self.sheet.add(t, 16, 16)
        self.tiles = tiles
        self.elements, self.sprays, self.berries, self.fallen = [], [], [], []
        self.part = 0.0
        self.cards = []           # (front key, back key, painter)
        self.perch = []           # the moth's (or an insect's) perches: {"at", "face", "mouth"} in the plant

    # ---- pieces ----
    def box(self, lo, hi, tile, tag, rot=None, bottom=False):
        el = rb.Element(lo, hi, rot, {n: ("tile", tile) for n in rb.FACES if bottom or n != "down"}, tag, self.part)
        self.elements.append(el)
        return el

    def card(self, o, a, u, w, h, r0, painter, angle=0.0, tilt=None, tag="card"):
        """A picture (raisin_bush.Card) in the part being built; tilt: its one turn (axis, degrees) about o, in place
        of a turn about the upright (a block model's element turns about one axis)."""
        c = rb.Card(o, a, u, w, h, r0, angle, self.part)
        k = len(self.cards)
        front, back = f"c{k}a", f"c{k}b"
        self.sheet.add(front, w, h)
        self.sheet.add(back, w, h)
        el = c.element(front, back)
        if tilt:
            el.rot = (tilt[0], tilt[1], o)
        el.tag = tag
        self.elements.append(el)
        self.cards.append((front, back, painter))
        return c, el

    def strip(self, o, elev, length, width, painter, tag):
        """A flat strip from o along the part's +x, rising at elev degrees (0, 22.5, 45, 67.5, 90 or their minus),
        width texels across: laid along x and turned about z, or for 67.5 and 90 laid along y."""
        r0 = (width - 1) / 2
        if abs(elev) <= 45:
            return self.card(o, (1.0, 0.0, 0.0), (0.0, 0.0, -1.0), length, width, r0, painter,
                             tilt=("z", elev) if elev else None, tag=tag)
        up = 1.0 if elev > 0 else -1.0
        tilt = None if abs(elev) == 90 else ("z", -22.5 * up)
        return self.card(o, (0.0, up, 0.0), (0.0, 0.0, -1.0), length, width, r0, painter, tilt=tilt, tag=tag)

    # ---- the paint ----
    def finish(self):
        self.sheet.pack()

    def paint(self, name="plain"):
        img = Image.new("RGBA", (self.sheet.w, self.sheet.h), (0, 0, 0, 0))
        px = img.load()
        for t in self.tiles:
            x0, y0, w, h = self.sheet.regions[t]
            for y in range(h):
                for x in range(w):
                    px[x0 + x, y0 + y] = PLAIN[t]
        for front, back, painter in self.cards:
            for key, look in ((front, "front"), (back, "back")):
                x0, y0, w, h = self.sheet.regions[key]

                def put(c, r, mat, x0=x0, y0=y0, w=w, h=h):
                    if 0 <= c < w and 0 <= r < h:
                        px[x0 + c, y0 + r] = PLAIN[mat]
                painter(put, look)
        return img

    def pack(self):
        els = []
        for k, e in enumerate(self.elements):
            rot = [-1, 0, 0, 0, 0] if not e.rot else ["xyz".index(e.rot[0]), e.rot[1], *e.rot[2]]
            rot.append(round(e.part, 4))
            faces = [[rb.FACES.index(name), *uv] for name, uv in self.uvs(k, e).items()]
            els.append([*[round(v, 4) for v in e.lo], *[round(v, 4) for v in e.hi],
                        *[round(v, 4) if isinstance(v, float) else v for v in rot], faces])
        buf = io.BytesIO()
        self.paint().save(buf, "PNG", optimize=True)
        return {"els": els, "sheet": [self.sheet.w, self.sheet.h],
                "url": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode(),
                "perches": self.perch, "stats": self.stats()}

    def stats(self):
        s = super().stats()
        s["perches"] = len(self.perch)
        return s


def r3(p):
    return [round(v, 3) for v in p]


# ---- the river lily ----
def leaf_curve(reach, high, tip, base=(0.5, 2.5)):
    """A strap leaf's arch along its part's +x: a curve from the neck up to about high px and down to its tip at reach
    px out and tip px up; points (x, y) every so often."""
    p0, p2 = base, (reach, tip)
    p1 = (reach * 0.22, 2 * high - (p0[1] + p2[1]) / 2)
    pts = []
    for i in range(201):
        t = i / 200
        x = (1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t * t * p2[0]
        y = (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t * t * p2[1]
        pts.append((t, x, y))
    return pts


def snap_elev(deg):
    return min((-67.5, -45.0, -22.5, 0.0, 22.5, 45.0, 67.5, 90.0), key=lambda a: abs(a - deg))


# a trumpet from the side, cols out from the head (row 1 the head's height), rows down: its stalk, the tube nodding
# down and the mouth flared open (NODDING), or held out more level (LEVEL, the newest ones)
NODDING = {0: [1], 1: [1, 2], 2: [2, 3], 3: [3, 4], 4: [3, 4, 5], 5: [2, 3, 4, 5, 6], 6: [1, 2, 5, 6]}
LEVEL = {0: [1], 1: [1], 2: [1, 2], 3: [1, 2], 4: [1, 2, 3], 5: [0, 1, 2, 3, 4], 6: [0, 4]}
# and from above (row 2 its middle line): the tube, then the six petals spread round the mouth
FROM_ABOVE = {0: [2], 1: [2], 2: [2], 3: [2], 4: [1, 2, 3], 5: [0, 1, 2, 3, 4], 6: [0, 1, 3, 4]}


def painted(cells, mat):
    def paint(put, look):
        for c, rows in cells.items():
            for r in rows:
                put(c, r, mat)
    return paint


def buds_profile(put, look):
    """The buds standing in their head, pointing up (cols across, rows from the top)."""
    for c, tall in ((0, 3), (1, 5), (2, 4), (3, 2)):
        for r in range(5 - tall, 5):
            put(c, r, "bud")


def river_lily(seed, size="grown", stage="flowering"):
    plant = Plant(seed, ["neck", "scape", "seed"])
    rng = plant.rng
    u = rng.uniform
    grown = size == "grown"
    n, reach, high = {"grown": ((12, 16), (9.0, 11.5), (5.0, 9.5)), "young": ((6, 8), (5.0, 7.0), (3.0, 5.0)),
                      "sprout": ((3, 3), (3.0, 4.0), (2.0, 3.0))}[size]
    half = {"grown": 1.5, "young": 1.0, "sprout": 0.5}[size]
    plant.part = 0.0
    plant.box((-half, 0.0, -half), (half, {"grown": 3.0, "young": 2.0, "sprout": 1.0}[size], half), "neck", "neck")
    count = rng.randint(*n)
    start = u(0, 360)
    headings = []
    for i in range(count):
        f = i / max(1, count - 1)                    # 0: the oldest, outermost and lowest; 1: the newest, upright
        deg = start + i * 137.5 + u(-8, 8)
        headings.append(deg % 360)
        r = reach[1] - (reach[1] - reach[0]) * f * u(0.8, 1.0)
        h = high[0] + (high[1] - high[0]) * f * u(0.85, 1.0)
        tip = u(0.5, 1.5) + f * u(0.0, 2.5)
        base = (0.5, 2.5) if grown else (0.3, {"young": 1.5, "sprout": 0.5}[size])
        leaf(plant, deg, r, h, tip, base, (4 if f < 0.5 else 3) if grown else 2)
    if grown and stage in ("buds", "flowering", "seed"):
        # the flower stem leans out between two leaves, its head of trumpets at its top
        gaps = sorted(headings)
        best = max(range(len(gaps)), key=lambda k: (gaps[(k + 1) % len(gaps)] - gaps[k]) % 360)
        sdeg = gaps[best] + ((gaps[(best + 1) % len(gaps)] - gaps[best]) % 360) / 2
        plant.part = -sdeg
        slope, length = (67.5, u(14.5, 16.0)) if stage != "seed" else (45.0, u(13.0, 14.5))
        top = plant.stick((0.8, 2.5, 0.0), (math.cos(math.radians(slope)), math.sin(math.radians(slope)), 0.0),
                          length, 1.0, "scape", True)
        if stage == "buds":
            for a in ((1.0, 0.0, 0.0), (0.0, 0.0, 1.0)):
                o = rb.sub(top, rb.mul(a, 2.0))
                plant.card(o, a, (0.0, 1.0, 0.0), 4, 5, 4.5, buds_profile, tag="flower")
        elif stage == "flowering":
            # each trumpet its own part turned to its heading, hanging out of the head all round: a standing
            # picture of its nodding profile and a flat one of it from above, tilted down along it
            top_w = rb.in_part(top, plant.part)
            m = rng.randint(6, 10)
            first = u(0, 360)
            for j in range(m):
                hd = first + j * 360 / m + u(-12, 12)
                plant.part = -hd
                o = rb.add(rb.turn(top_w, "y", hd), (0.0, u(-1.0, 0.5), 0.0))
                level = j % 4 == 0
                plant.card(o, (1.0, 0.0, 0.0), (0.0, 1.0, 0.0), 7, 7, 1, painted(LEVEL if level else NODDING, "trumpet"),
                           tag="flower")
                plant.card(o, (1.0, 0.0, 0.0), (0.0, 0.0, -1.0), 7, 5, 2, painted(FROM_ABOVE, "trumpet"),
                           tilt=None if level else ("z", -22.5), tag="flower")
                mouth = rb.in_part(rb.add(o, (6.5, -1.0 if level else -3.0, 0.0)), plant.part)
                way = rb.in_part((1.0, 0.0, 0.0), plant.part)
                plant.perch.append({"mouth": r3(mouth), "at": r3(rb.add(mouth, rb.mul(way, 3.0))),
                                    "face": r3(rb.mul(way, -1.0))})
        else:
            for k in range(rng.randint(4, 6)):
                ang = math.radians(k * 360 / 5 + u(-20, 20))
                c = (top[0] + math.cos(ang) * 1.6, top[1] - u(0.5, 2.0), top[2] + math.sin(ang) * 1.6)
                plant.box(rb.sub(c, (1.0, 1.0, 1.0)), rb.add(c, (1.0, 1.0, 1.0)), "seed", "seed", bottom=True)
    plant.finish()
    return plant


def leaf(plant, deg, reach, high, tip, base, width):
    """One strap leaf from base (on the neck), its own part turned to heading deg: its arch standing (seen from the
    side) and two flat strips along it (seen from above), the rising one and the drooping one."""
    plant.part = -deg
    pts = leaf_curve(reach, high, tip, base)
    top = max(pts, key=lambda q: q[2])
    hgt = int(math.ceil(max(q[2] for q in pts))) + 1
    cols = int(math.ceil(reach)) + 1
    marks = set()
    for t, x, y in pts:
        xi, yi = int(math.floor(x)), int(math.floor(y))
        marks.add((xi, yi))
        if t < 0.75 and width > 2:
            marks.add((xi, yi - 1))

    def arch(put, look):
        for xi, yi in marks:
            put(xi, hgt - 1 - yi, "leaf")
    plant.card((0.0, 0.5, 0.0), (1.0, 0.0, 0.0), (0.0, 1.0, 0.0), cols, hgt, hgt - 1, arch, tag="leaf")

    def strap(n):
        def paint(put, look):
            for c in range(n):
                if c >= n - 2:
                    put(c, (width - 1) // 2, "leaf")
                    continue
                for r in range(width):
                    if width > 2 and r in (0, width - 1) and (c * 7 + r * 3 + int(deg)) % 5 == 0:
                        continue
                    put(c, r, "leaf")
        return paint

    for (x0, y0), (x1, y1) in ((base, (top[1], top[2])), ((top[1], top[2]), (reach, tip))):
        elev = snap_elev(math.degrees(math.atan2(y1 - y0, x1 - x0)))
        n = max(2, int(round(math.hypot(x1 - x0, y1 - y0))))
        plant.strip((x0, y0, 0.0), elev, n, width, strap(n), "leaf")


# ---- the impala lily ----
def stars(seed, w, h, count):
    """A picture of a bunch of star flowers (each a plus with its tips): where they sit, kept apart."""
    rng = random.Random(seed)
    spots = []
    for _ in range(60):
        if len(spots) >= count:
            break
        c, r = rng.randint(1, w - 2), rng.randint(1, h - 2)
        if all(abs(c - c2) + abs(r - r2) >= 3 for c2, r2 in spots):
            spots.append((c, r))

    def paint(put, look):
        for c, r in spots:
            for dc, dr in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                put(c + dc, r + dr, "star")
    return paint


def rosette(seed, w, h, flat):
    """A tuft of glossy leaves at a branch tip: spoons from its middle (flat), or a V of them standing."""
    rng = random.Random(seed)

    def paint(put, look):
        cx, cy = (w - 1) / 2, (h - 1) / 2
        if flat:
            n = 6
            for k in range(n):
                a = (k + rng.random() * 0.3) * 2 * math.pi / n
                for s in (1.0, 2.0, 2.8):
                    put(int(round(cx + math.cos(a) * s)), int(round(cy + math.sin(a) * s)), "glossy")
            put(int(round(cx)), int(round(cy)), "glossy")
        else:
            for side in (-1, 1):
                for s in range(h):
                    c = int(round(cx + side * s * 0.75))
                    put(c, h - 1 - s, "glossy")
                    if s >= h - 2:
                        put(c + side, h - 1 - s, "glossy")
    return paint


def tip_cross(plant, p, w, h, painters):
    """Three pictures crossed at a branch tip: standing along the branch, standing across it, flat over it."""
    plant.card((p[0] - w / 2, p[1], p[2]), (1.0, 0.0, 0.0), (0.0, 1.0, 0.0), w, h, h / 2 - 0.5, painters[0], tag="tip")
    plant.card((p[0], p[1], p[2] - w / 2), (0.0, 0.0, 1.0), (0.0, 1.0, 0.0), w, h, h / 2 - 0.5, painters[1], tag="tip")
    plant.card((p[0] - w / 2, p[1] + 0.75, p[2]), (1.0, 0.0, 0.0), (0.0, 0.0, -1.0), w, w, w / 2 - 0.5, painters[2],
               tag="tip")


def caudex(plant, layers):
    """The swollen trunk: each layer a square box and one turned 45 degrees, so it reads round."""
    plant.part = 0.0
    for y0, y1, half in layers:
        plant.box((-half, y0, -half), (half, y1, half), "bark", "trunk")
        hs = half * 0.76
        plant.box((-hs, y0, -hs), (hs, y1, hs), "bark", "trunk", rot=("y", 45.0, (0.0, y0, 0.0)))


def impala_lily(seed, size="grown", stage="flowering"):
    plant = Plant(seed + 1000, ["bark", "twig", "pod"])
    rng = plant.rng
    u = rng.uniform
    if size == "seedling":
        plant.box((-1.0, 0.0, -1.0), (1.0, 2.5, 1.0), "bark", "trunk")
        tip_cross(plant, (0.0, 3.0, 0.0), 4, 3, [rosette(seed, 4, 3, False)] * 2 + [rosette(seed + 1, 4, 4, True)])
        plant.finish()
        return plant
    if size == "young":
        caudex(plant, [(0.0, 2.0, 2.4), (2.0, 4.0, 2.0), (4.0, 5.5, 1.5)])
        branches, tops = rng.randint(3, 4), 5.0
        segs = lambda: [(rng.choice((67.5, 45.0)), u(2.5, 3.5)), (67.5, u(2.0, 3.0))]
        thick = (1.25,)
    else:
        s = u(0.95, 1.05)
        ys = [0.0, 2.0, 3.5, 5.0, 6.5, 8.0, 9.5, 11.0]
        caudex(plant, [(y0, y1, round(4.4 * s * (1 - (y0 / 12.0) ** 1.6 * 0.58) * 4) / 4) for y0, y1 in zip(ys, ys[1:])])
        branches, tops = rng.randint(5, 7), 10.5
        thick = (2.0, 1.5, 1.25)
    ends = []
    start = u(0, 360)
    for i in range(branches):
        deg = start + i * 360 / branches + u(-14, 14)
        if size == "young":
            sg = segs()
            foot = rb.mul(rb.heading(deg), 0.8)
            stem = plant.stem((foot[0], tops, foot[2]), deg, sg, thick)
            ends.append((stem, 4))
            continue
        outer = i % 2 == 0
        sg = ([(45.0, u(5.0, 6.5)), (45.0, u(4.0, 5.5)), (67.5, u(3.0, 4.0))] if outer else
              [(67.5, u(5.5, 7.0)), (67.5, u(4.0, 5.0)), (90.0, u(2.5, 3.5))])
        h0 = u(7.5, 10.0) if outer else u(10.0, 10.5)
        r0 = 2.0 if outer else 1.0
        foot = rb.mul(rb.heading(deg), r0)
        stem = plant.stem((foot[0], h0, foot[2]), deg, sg, thick)
        ends.append((stem, 6))
        if rng.random() < 0.55:
            fdeg = deg + rng.choice((1, -1)) * u(28, 42)
            fsg = [(67.5, u(3.5, 4.5)), (45.0, u(2.5, 3.5)), (67.5, u(2.0, 3.0))]
            fork = plant.stem(stem.world[1], fdeg, fsg, (1.5, 1.25))
            ends.append((fork, 5))
    for k, (stem, w) in enumerate(ends):
        plant.part = stem.part
        p = stem.joints[-1]
        key = seed * 31 + k
        if stage == "flowering":
            tip_cross(plant, p, w + 1, w, [stars(key, w + 1, w, 3), stars(key + 7, w + 1, w, 3),
                                          stars(key + 13, w + 1, w + 1, 4)])
            if size == "grown" and len(stem.joints) > 3:
                q = rb.add(stem.joints[-2], rb.mul(rb.sub(stem.joints[-1], stem.joints[-2]), 0.35))
                tip_cross(plant, q, w, w - 1, [stars(key + 3, w, w - 1, 2), stars(key + 5, w, w - 1, 2),
                                              stars(key + 9, w, w, 3)])
        elif stage == "leafy" or size != "grown":
            tip_cross(plant, p, w, w, [rosette(key, w, w, False), rosette(key + 1, w, w, False),
                                       rosette(key + 2, w, w, True)])
        elif stage == "pods" and k % 2 == 0:
            for d in ((math.cos(math.radians(45)), math.sin(math.radians(45)), 0.0), (0.0, 0.707, 0.707)):
                plant.stick(p, d, u(5.5, 7.0), 1.0, "pod", True)
    plant.finish()
    return plant


MAKE = {"river": river_lily, "impala": impala_lily}


def counts():
    for kind, make in MAKE.items():
        for size in SIZES[kind]:
            for stage in (STAGES[kind] if size == "grown" else [STAGES[kind][0]]):
                for s in SEEDS:
                    st = make(s, size, stage).stats()
                    print(f"{kind:6} {size:8} {stage:9} seed {s:2}: {st['tall']:.2f} tall, {max(st['wide'], st['deep']):.2f}"
                          f" across, {st['faces']:3} faces {st['by']}, perches {st['perches']}, fits {st['fits']}")


def main():
    if len(sys.argv) > 1 and sys.argv[1] == "counts":
        counts()
        return
    plants = {}
    for kind, make in MAKE.items():
        plants[kind] = {}
        for size in SIZES[kind]:
            stages = STAGES[kind] if size == "grown" else [STAGES[kind][0]]
            plants[kind][size] = [{stage: make(s, size, stage).pack() for stage in stages} for s in SEEDS]
    bush = rb.grown(rb.SEEDS[0]).pack(["ripe"])
    data = {
        "stages": STAGES, "sizes": SIZES, "budget": BUDGET, "plants": plants,
        "raisin": {"els": bush["els"], "sheet": bush["sheet"], "url": bush["sheets"]["ripe"], "stats": bush["stats"]},
        "impala": {"look": rb.look("impala_female"), "clips": rb.pose("idle")},
    }
    viewer_page.build("savanna_lilies.template.html", data, OUT)


if __name__ == "__main__":
    main()
