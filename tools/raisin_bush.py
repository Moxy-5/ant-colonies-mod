"""The raisin bush (velvet raisin, Grewia flava), made from scratch (docs/plans/raisin-bush.md, step 1; 2026-12-05, the
user: "lets make some berry bushes for it to feed off of raising bushes ... lets just remake them from scratch").

    python tools/raisin_bush.py            writes references/raisin_bush_look.html (the artifact "The Raisin Bush")
    python tools/raisin_bush.py counts     prints the size and box count of every bush

The bush is grown, not drawn: a few seeded numbers (how many stems, how high they rise, how far they arch out) make a
fountain of thin stems from one root crown, going up steeply and arching out and over; side twigs along their outer
half; flat sprays of small leaves in two rows along every twig (grey-green on top, pale underneath, as the real leaf);
flowers, berries and raisins at the leaf joints.

How it fits Minecraft (a block model's rules): every stem and twig is drawn flat in its own upright plane as stepped
pixel boxes, then the whole plane is turned about the upright axis to its heading. A block model may turn a box about
one axis by -45, -22.5, 0, 22.5 or 45 degrees, and a box can first be laid along any of the four sides, so headings
come in 16 steps of 22.5 degrees. Drawn this way an arching stem is about 10 boxes (laid on the grid at its own
heading it was about 30). Leaves are flat boxes a quarter pixel thick drawn with their top and bottom only.

The whole grown bush is one block's model (the middle block; a model may reach a block past its own on every side and
a block above), the eight blocks round it kept free for it (planned: invisible blocks that keep routes, grass and
other blocks out). Units are pixels (16 a block), y up, the root crown at x = z = 0 on the ground; the middle block is
x, z in [-8, 8], so the model's limit is x, z in [-24, 24] and y up to 32.
"""
import json
import math
import random
import sys
from pathlib import Path

import viewer_page

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
OUT = ROOT / "references/raisin_bush_look.html"
LIMIT = 24.0        # a block model reaches at most a block past its own: 24 px from the middle block's centre
TOP = 32.0          # and at most 2 blocks up
GRID = 0.25

# plain colours for the shape stage (the paint comes after the user's OK on the shape)
COLOURS = {
    "bark": "#6f6457",        # the old stems: grey-brown
    "twig": "#958671",        # young twigs: paler, warmer
    "leaf": "#6f8a57",        # leaf top: grey-green (its underside drawn pale, below)
    "flower": "#f4c81c",      # yellow star
    "flower_eye": "#c98a10",
    "stalk": "#7d8a4c",
    "berry_green": "#93b04c",
    "berry_ripe": "#d0661f",
    "berry_ripe2": "#a7421b",
    "raisin": "#4b2b1d",
    "raisin2": "#5e3824",
}
UNDER = {"leaf": "#c3c9ad"}   # a leaf's underside: pale, felted
FLAT = {"flower"}            # drawn with their top and bottom faces only
ENDLESS = {"leaf"}           # drawn without their two small end faces
STAGES = ["leafy", "flowers", "green", "ripe", "raisins"]


def snap(v):
    return round(v / GRID) * GRID


def snap_heading(deg):
    return (round(deg / 22.5) * 22.5) % 360


class Bush:
    """Boxes in a plane's own frame: forward is +x, up is +y, the plane's left +z; each plane is turned to its heading
    about the upright through its origin. A box is (lo, hi, material, stage or None, heading, origin)."""

    def __init__(self):
        self.boxes = []

    def box(self, lo, hi, mat, plane, stage=None):
        lo = [snap(v) for v in lo]
        hi = [snap(v) for v in hi]
        a = [min(lo[i], hi[i]) for i in range(3)]
        b = [max(lo[i], hi[i]) for i in range(3)]
        if any(b[i] - a[i] <= 0 for i in range(3)):
            return
        self.boxes.append((a, b, mat, stage, plane[0], plane[1]))

    def world(self, box):
        """The box's eight corners in the bush's own pixels."""
        lo, hi, _, _, h, o = box
        c, s = math.cos(math.radians(h)), math.sin(math.radians(h))
        out = []
        for x in (lo[0], hi[0]):
            for y in (lo[1], hi[1]):
                for z in (lo[2], hi[2]):
                    out.append((o[0] + x * c - z * s, o[1] + y, o[2] + x * s + z * c))
        return out


def at(plane, x, y, z=0.0):
    """A point of a plane in the bush's own pixels."""
    h, o = plane
    c, s = math.cos(math.radians(h)), math.sin(math.radians(h))
    return (o[0] + x * c - z * s, o[1] + y, o[2] + x * s + z * c)


def path2d(points):
    """The 1-pixel cells (x, y) a line through the points passes, each touching the last by a side."""
    cells = []
    for p in points:
        c = (math.floor(p[0]), math.floor(p[1]))
        if cells and c == cells[-1]:
            continue
        if cells:
            last = list(cells[-1])
            while True:
                d = (c[0] - last[0], c[1] - last[1])
                if (abs(d[0]) + abs(d[1])) <= 1:
                    break
                i = 0 if abs(d[0]) >= abs(d[1]) else 1
                last[i] += 1 if d[i] > 0 else -1
                cells.append(tuple(last))
        cells.append(c)
    return cells


def runs2d(cells):
    """Cells in a row along x or up y merged into boxes [(x0, y0, x1, y1)]."""
    out = []
    i = 0
    while i < len(cells):
        j = i
        axis = None
        while j + 1 < len(cells):
            d = (cells[j + 1][0] - cells[j][0], cells[j + 1][1] - cells[j][1])
            ax = 0 if d[0] else 1
            if axis is None:
                axis = ax
            if ax != axis:
                break
            j += 1
        seg = cells[i:j + 1]
        out.append((min(c[0] for c in seg), min(c[1] for c in seg), max(c[0] for c in seg) + 1,
                    max(c[1] for c in seg) + 1))
        i = j + 1
    return out


def bezier(p, t):
    u = 1 - t
    return [u * u * u * p[0][i] + 3 * u * u * t * p[1][i] + 3 * u * t * t * p[2][i] + t * t * t * p[3][i]
            for i in range(len(p[0]))]


def leaf_at(bush, plane, x, y, side, size=1.0):
    """One small leaf beside a twig at x (its own plane's forward), on the side given: about 3.25 px long, 1.5 wide and
    three quarters of a pixel thick (so a spray reads as green from the side too), grey-green on top, pale under."""
    reach = 3.25 * size
    w = 1.5 if size > 0.8 else 1.0
    z0, z1 = (0.25, 0.25 + reach) if side > 0 else (-0.25 - reach, -0.25)
    bush.box((x - w / 2, y + 0.5, z0), (x + w / 2, y + 1.25, z1), "leaf", plane)


def spray(bush, plane, length, droop, rng, leaf_size=1.0, fruit=None):
    """A twig in its plane from the origin forward (+x): straight, then a step down at its outer part if it droops,
    with leaves in two rows (alternate sides, every 1.5 to 1.9 px) and a leaf on its tip. fruit(plane, x, y, side) is
    called at each joint."""
    bend = length * rng.uniform(0.5, 0.65)
    drop = 1.0 if droop >= 0.8 else 0.0
    bush.box((0, 0, -0.5), (bend, 1, 0.5), "twig", plane)
    bush.box((bend, -drop, -0.5), (length, 1 - drop, 0.5), "twig", plane)
    side = 1 if rng.random() < 0.5 else -1
    d = rng.uniform(0.7, 1.4)
    while d <= length - 0.5:
        y = 0.0 if d < bend else -drop
        leaf_at(bush, plane, d, y, side, leaf_size * (0.85 if d > length * 0.8 else 1.0))
        if fruit:
            fruit(plane, d, y, side)
        side = -side
        d += rng.uniform(1.5, 1.9)
    bush.box((length, 0.25 - drop, -0.75), (length + 3.0 * leaf_size, 1.0 - drop, 0.75), "leaf", plane)


def curve(base, reach, rise, tip, lean):
    """A stem's line in its own plane, (forward, up, share of its length) every quarter pixel or so: from its foot
    (base px out from the root crown) already leaning out (lean: how far its first stretch leans, a share of its
    reach), up to its peak (about 0.85 of rise, a little past half its reach) and bending over and down to its tip,
    reach px out and tip px up."""
    p = [(base, 0.0), (base + lean * reach, 0.72 * rise), (0.72 * reach, 1.16 * rise), (reach, tip)]
    n = int((reach + rise + abs(rise - tip)) * 3)
    return [tuple(bezier(p, k / n)) + (k / n,) for k in range(n + 1)]


def stem(bush, rng, heading, shape, fruit, start=(0.0, 0.0, 0.0), thick=0.12, twigs=(3, 4), leaf_size=1.0,
         twig_len=(3.5, 6.0), fork=True, leaf_from=0.3):
    """One stem in its own upright plane (shape: base, reach, rise, tip, lean, as curve() takes them), leaning out from
    the ground and bending over at its tip; a pixel and a half thick near the ground, one above; leaves along it from
    leaf_from of its length, side twigs (each in its own plane) along its outer part, a spray on its end, and maybe a
    fork into a second, shorter stem turned 22.5 degrees off it."""
    plane = (snap_heading(heading), start)
    h = plane[0]
    pts = curve(*shape)
    foot = path2d([q[:2] for q in pts if q[2] <= thick])
    for x0, y0, x1, y1 in runs2d(foot):
        bush.box((x0 - 0.25, y0, -0.625), (x1 + 0.25, y1, 0.625), "bark", plane)
    for x0, y0, x1, y1 in runs2d(path2d([q[:2] for q in pts if q[2] >= thick - 0.01])):
        bush.box((x0, y0, -0.5), (x1, y1, 0.5), "bark" if y0 + start[1] < 5 else "twig", plane)
    if not twigs:
        return
    # leaves straight on the stem, two rows, about every 1.8 px along it
    side = 1 if rng.random() < 0.5 else -1
    gone = 0.0
    want = rng.uniform(1.6, 2.1)
    for a, b in zip(pts, pts[1:]):
        gone += math.hypot(b[0] - a[0], b[1] - a[1])
        if b[2] < leaf_from or gone < want:
            continue
        leaf_at(bush, plane, b[0], math.floor(b[1]), side, leaf_size)
        side = -side
        gone = 0.0
        want = rng.uniform(1.6, 2.1)
    # side twigs along its outer part, alternate sides, each turned 45 or 67.5 degrees off the stem
    n = rng.randint(*twigs)
    side = 1 if rng.random() < 0.5 else -1
    for k in range(n):
        f = 0.38 + 0.55 * (k + rng.uniform(0.25, 0.75)) / n
        r, y, _ = pts[int(f * (len(pts) - 1))]
        o = at(plane, r, y)
        th = snap_heading(h + side * rng.choice((45.0, 67.5)))
        spray(bush, (th, o), rng.uniform(*twig_len) * (1.15 - 0.4 * f), 0.4 + 1.2 * f, rng, leaf_size, fruit(th, o))
        side = -side
    # the stem's own end carries a spray straight on
    r, y, _ = pts[-1]
    spray(bush, (h, at(plane, r, y)), rng.uniform(3.0, 4.5), 1.0, rng, leaf_size, fruit(h, at(plane, r, y)))
    if fork:
        f = rng.uniform(0.35, 0.5)
        r, y, _ = pts[int(f * (len(pts) - 1))]
        base, reach, rise, tip, lean = shape
        peak = max(q[1] for q in pts)
        sub = (0.0, max(4.0, (reach - r) * 0.85), max(3.0, (peak - y) * 1.0), tip - y + rng.uniform(-2, 2), 0.3)
        stem(bush, rng, h + rng.choice((-22.5, 22.5)), sub, fruit, start=at(plane, r, y), thick=0.0, twigs=(2, 3),
             leaf_size=leaf_size, twig_len=twig_len, fork=False, leaf_from=0.15)


def fruiting(bush, rng, share_flower=0.4, share_fruit=0.42):
    """Returns fruit(heading, origin): the joints' flowers (a yellow star over the joint) and berries (hanging under
    it on a short stalk, sometimes twin-lobed as the real fruit; the same berry green, ripe and dried)."""
    def make(h, o):
        plane = (h, o)

        def at_joint(_, d, y, side):
            if rng.random() < share_flower:
                fz = side * 1.75
                cy = y + 1.25
                bush.box((d - 1.0, cy, fz - 0.25), (d + 1.0, cy + 0.25, fz + 0.25), "flower", plane, "flowers")
                bush.box((d - 0.25, cy, fz - 1.0), (d + 0.25, cy + 0.25, fz + 1.0), "flower", plane, "flowers")
                bush.box((d - 0.25, cy + 0.25, fz - 0.25), (d + 0.25, cy + 0.5, fz + 0.25), "flower_eye", plane,
                         "flowers")
            if rng.random() < share_fruit:
                bz = side * 1.0
                twin = rng.random() < 0.4
                ripe = "berry_ripe" if rng.random() < 0.55 else "berry_ripe2"
                dried = "raisin" if rng.random() < 0.6 else "raisin2"
                for stage, mat, s in (("green", "berry_green", 1.5), ("ripe", ripe, 1.5), ("raisins", dried, 1.25)):
                    top = y + 0.25
                    bush.box((d - 0.25, top - 0.5, bz - 0.25), (d + 0.25, top + 0.5, bz + 0.25), "stalk", plane, stage)
                    if twin:
                        w = s * 0.75
                        bush.box((d - w, top - 0.5 - w, bz - w / 2), (d, top - 0.5, bz + w / 2), mat, plane, stage)
                        bush.box((d, top - 0.5 - w + (0.25 if stage == "raisins" else 0), bz - w / 2),
                                 (d + w, top - 0.5, bz + w / 2), mat, plane, stage)
                    else:
                        bush.box((d - s / 2, top - 0.5 - s, bz - s / 2), (d + s / 2, top - 0.5, bz + s / 2), mat,
                                 plane, stage)
        return at_joint
    return make


def dropped(bush, rng, n, spread):
    """Raisins fallen on the ground under the bush."""
    for _ in range(n):
        a = math.radians(rng.uniform(0, 360))
        r = rng.uniform(3, spread)
        x, z = math.cos(a) * r, math.sin(a) * r
        mat = "raisin" if rng.random() < 0.6 else "raisin2"
        bush.box((x - 0.5, 0, z - 0.5), (x + 0.75, 0.75, z + 0.75), mat, (0.0, (0.0, 0.0, 0.0)), "raisins")


def grown(seed):
    """A grown bush, vase-shaped: 2 or 3 upright stems making its top, 5 or 6 leaning stems arching down round its
    sides, all from a root crown a few pixels across, most forking once."""
    rng = random.Random(seed)
    bush = Bush()
    fr = fruiting(bush, rng)
    n = 5
    start = rng.uniform(0, 360)
    for i in range(n):
        h = start + i * 360 / n + rng.uniform(-14, 14)
        shape = (rng.uniform(1.5, 4.0), rng.uniform(15, 17), rng.uniform(21, 26), rng.uniform(3, 7),
                 rng.uniform(0.42, 0.55))
        stem(bush, rng, h, shape, fr, twigs=(3, 4), fork=rng.random() < 0.7, leaf_from=0.3)
    for i in range(2):
        h = start + 36 + i * 180 + rng.uniform(-20, 20)
        shape = (rng.uniform(1.0, 2.5), rng.uniform(9, 12), rng.uniform(29, 32), rng.uniform(19, 24), 0.18)
        stem(bush, rng, h, shape, fr, twigs=(2, 3), fork=rng.random() < 0.5, leaf_from=0.4)
    dropped(bush, rng, rng.randint(4, 7), 13)
    trim(bush)
    return bush


def trim(bush):
    """Leaves out any box reaching past what one block's model may draw (a leaf at a stem's very tip, now and then)."""
    bush.boxes = [b for b in bush.boxes
                  if all(abs(p[0]) <= LIMIT and abs(p[2]) <= LIMIT and p[1] <= TOP for p in bush.world(b))]


def young(seed):
    """A young bush, one block, knee high: 4 or 5 short stems."""
    rng = random.Random(seed + 100)
    bush = Bush()
    fr = lambda h, o: None
    n = rng.randint(4, 5)
    start = rng.uniform(0, 360)
    for i in range(n):
        h = start + i * 360 / n + rng.uniform(-15, 15)
        shape = (0.5, rng.uniform(4.5, 6.5), rng.uniform(11, 14), rng.uniform(5, 8), 0.2)
        stem(bush, rng, h, shape, fr, thick=0.0, twigs=(1, 2), leaf_size=0.85, twig_len=(2.5, 3.5), fork=False,
             leaf_from=0.25)
    return bush


def sprout(seed):
    """A sprout: two shoots, each with a few leaves."""
    rng = random.Random(seed + 200)
    bush = Bush()
    fr = lambda h, o: None
    start = rng.uniform(0, 360)
    for i in range(2):
        h = start + i * 180 + rng.uniform(-30, 30)
        shape = (0.0, rng.uniform(1.5, 2.5), rng.uniform(5.0, 6.0), rng.uniform(4.0, 5.0), 0.1)
        stem(bush, rng, h, shape, fr, thick=0.0, twigs=(1, 1), leaf_size=0.75, twig_len=(2.0, 2.5), fork=False,
             leaf_from=0.3)
    return bush


def stats(bush):
    """Size in blocks, boxes and faces (each stage's extra at its most), and whether it keeps to the model's limits."""
    base = [b for b in bush.boxes if b[3] is None]
    pts = [p for b in base for p in bush.world(b)]
    lo = [min(p[i] for p in pts) for i in range(3)]
    hi = [max(p[i] for p in pts) for i in range(3)]
    faces = lambda bs: sum(2 if b[2] in FLAT else 4 if b[2] in ENDLESS else 6 for b in bs)
    extra = {s: [b for b in bush.boxes if b[3] == s] for s in STAGES[1:]}
    most = max(extra.values(), key=len)
    allp = [p for b in bush.boxes for p in bush.world(b)]
    fits = all(abs(p[0]) <= LIMIT + 0.01 and abs(p[2]) <= LIMIT + 0.01 and p[1] <= TOP + 0.01 for p in allp)
    return {"tall": round(hi[1] / 16, 2), "wide": round((hi[0] - lo[0]) / 16, 2), "deep": round((hi[2] - lo[2]) / 16, 2),
            "boxes": len(base), "faces": faces(base), "stage_boxes": len(most), "stage_faces": faces(most),
            "fits": fits}


def pack(bush):
    """The page's form: [x0, y0, z0, x1, y1, z1, material, stage (-1: always), heading, ox, oy, oz]."""
    mats = list(COLOURS)
    out = []
    for lo, hi, mat, stage, h, o in bush.boxes:
        out.append([*lo, *hi, mats.index(mat), STAGES.index(stage) if stage else -1, h, *[round(v, 3) for v in o]])
    return {"boxes": out, "stats": stats(bush)}


def look(name):
    import base64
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


def main():
    if len(sys.argv) > 1 and sys.argv[1] == "counts":
        for s in SEEDS:
            for kind, make in KINDS:
                print(kind, s, stats(make(s)))
        return
    data = {
        "colours": COLOURS, "under": UNDER, "flat": sorted(FLAT), "endless": sorted(ENDLESS), "stages": STAGES,
        "bushes": {kind: [pack(make(s)) for s in SEEDS] for kind, make in KINDS},
        "impala": [
            {"key": "ewe", "label": "Impala ewe", "look": look("impala_female"), "clips": pose("idle")},
            {"key": "ram", "label": "Impala ram", "look": look("impala"), "clips": pose("idle")},
        ],
    }
    viewer_page.build("raisin_bush.template.html", data, OUT)


if __name__ == "__main__":
    main()
