"""The savanna lilies: the river lily (the crimson flag, Hesperantha coccinea) and the impala lily (Adenium
multiflorum), the death's head hawkmoth's flowers (docs/plans/lilies-and-moth.md). Made again from scratch on
2026-12-06 after the user's "it can be made prettier ... what if the flowers werent physical and drawn only so they can
have crazy detail", from their pictures in references/inspiration/ (river_lily_flowers.jpg, impala_lily_photo.jpg,
impala_lily_flowers.jpg).

    python tools/savanna_lilies.py               writes references/savanna_lilies_look.html (the artifact
                                                 "The Savanna Lilies")
    python tools/savanna_lilies.py counts        prints every plant's size, faces and parts
    python tools/savanna_lilies.py swatch <png>  writes both sheets of paintings, magnified, to look at

The colours are PAL and TILES below (one place).

How they are made (the raisin bush's way, tools/raisin_bush.py, whose pieces this reuses, nothing copied):

- **Stems, branches, pods and the tuber knob are boxes** painted with 16-texel tiles, as every Minecraft block.
- **Leaves are painted pictures at 32 texels a block** (LEAF); **flowers, buds and seed capsules at 64** (FINE, four
  times a Minecraft texture). A flower is two pictures crossed: its face, and its side (the tube and the petals edge
  on). Every texel is worked out from 16 samples (smooth outlines) and shows when 7 of them are inside.
- **One sheet a species**, shared by every shape and stage (a stage changes the shape: spikes, flowers, buds, pods).
  Its regions sit on a 4 texel grid, 4 texels apart, the gaps filled with their edges' colours, so Minecraft's
  mipmaps (the block is drawn cutout_mipped, as its leaves) fade the fine paint far off without mixing paintings.
- **Each fan, spike and stem piece is its own part** (NeoForge's composite model turns a part to any heading about the
  upright). Inside a part an element turns about one axis by a block model's angle (-45, -22.5, 22.5, 45), so a
  flower faces out, up or to a side, tilted by those. A face's paint may lie any way on it (a face's quarter turn,
  its "rotation" in a block model), so a picture can be laid along any of its card's sides.

Units are pixels, y up, the plant's foot at x = z = 0 on the ground; a block model's own coordinates are these plus 8
on x and z (a model may reach x, z in [-24, 24], y in [-16, 32]). Every look and number here is my pick: plants are
fun first, inspired by the real ones.
"""
import base64
import io
import math
import random
import sys
from pathlib import Path

from PIL import Image

import raisin_bush as rb
import viewer_page

ROOT = rb.ROOT
OUT = ROOT / "references/savanna_lilies_look.html"
FINE = 4             # texels a model pixel for flowers, buds and capsules (64 a block)
LEAF = 2             # for leaves (32 a block)
SS = 4               # samples along a texel's side (16 a texel)
NEED = 7             # samples of the 16 a texel needs to show
GRID = 4             # regions start on this grid, this far apart
SEEDS = [7, 11, 5]
STAGES = {"river": ["leafy", "buds", "early", "full", "late", "seed"], "impala": ["leafy", "buds", "flowering", "pods"]}
SIZES = {"river": ["grown", "young", "sprout"], "impala": ["grown", "young", "seedling"]}
DEFAULT = {"river": "full", "impala": "flowering"}
BUDGET = {"river": 200, "impala": 600}
LIGHT = math.atan2(-1.0, -0.7)     # the paintings are lit from the top left (image x to the right, y down)
R_SPAN, R_DEPTH = 3.0, 1.75        # a river lily flower: px across, px from its foot to its face
A_SPAN, A_DEPTH = 3.25, 2.0        # an impala lily flower


def _rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


PAL = {k: _rgb(v) for k, v in {
    # the river lily's flowers (the user's red picture): scarlet, lit petals orange-red, darker veins
    "r_deep": "#b8161c", "r_mid": "#f23b22", "r_light": "#ff6b40", "r_glow": "#ff9c66", "r_edge": "#c41d1f",
    "r_vein": "#b9141d", "r_back": "#c62e22", "r_backpale": "#df5641", "r_throat": "#f6ab3e", "r_anther": "#ffdc4e",
    "r_style": "#fff3ea", "r_tube": "#c82420", "r_dead": "#64161f", "r_deadbrown": "#7a4a2c",
    "spathe": "#5d8e34", "spathe_dark": "#3e6a25", "capsule": "#82b04e", "capsule_dark": "#5a8934",
    # its sword leaves
    "l_base": "#d5e3a6", "l_mid": "#5a9934", "l_dark": "#3a6e24", "l_rib": "#8dc45b", "l_dry": "#cdb67d",
    "l_drydark": "#a3864f",
    # the impala lily's flowers (the user's photo): white heart, pink flush, crimson rim, striped throat
    "a_white": "#fffafb", "a_blush": "#ffd9e2", "a_pink": "#f98fad", "a_hot": "#ea4b7d", "a_crim": "#c9164b",
    "a_dark": "#930c37", "a_throat": "#5b1232", "a_stripe": "#ad224e", "a_back": "#fde4eb", "a_backpink": "#f3a2ba",
    "a_tube": "#e4688f", "a_tubepale": "#f8b5c8", "calyx": "#6b7a3c", "a_fade": "#d9a6ad", "a_fadebrown": "#a2735c",
    # its glossy leaves
    "a_leaf": "#2c5b28", "a_leafmid": "#447b34", "a_leaflight": "#73a34e", "a_rib": "#a0c672", "a_under": "#6a9450",
}.items()}
TILES = {"stem": ["#4f8a2f", "#5f9a38", "#447a28", "#6aa444"], "bark": ["#8c8f6d", "#9a9c7b", "#7e8162", "#aaac8b"],
         "root": ["#d6c7a0", "#c8b78e", "#e3d6b3", "#b5a279"], "pod": ["#873a32", "#9b4a3e", "#71302a", "#aa5d4a"]}


# ---- small helpers ----
def clamp(v, a=0.0, b=1.0):
    return a if v < a else b if v > b else v


def smooth(e0, e1, x):
    t = clamp((x - e0) / (e1 - e0))
    return t * t * (3 - 2 * t)


def mix(c1, c2, t):
    t = clamp(t)
    return tuple(c1[i] + (c2[i] - c1[i]) * t for i in range(3))


def dim(c, k):
    return tuple(clamp(v * k, 0, 255) for v in c)


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def neg(a):
    return tuple(-v for v in a)


def unit(a):
    n = math.sqrt(rb.dot(a, a))
    return tuple(v / n for v in a)


def r3(v):
    return [round(x, 3) for x in v]


def wrap(a):
    return (a + math.pi) % (2 * math.pi) - math.pi


# ---- painting ----
class Canvas:
    """A painting w by h texels, worked at SS by SS samples a texel: shapes painted in order, later over earlier; a
    texel shows when NEED of its samples are painted, its colour their mean."""

    def __init__(self, w, h):
        self.w, self.h = w, h
        self.px = [[None] * (w * SS) for _ in range(h * SS)]

    def paint(self, fn, box=None):
        """fn(x, y) -> a colour or None, x and y in texels from the top left; box (x0, y0, x1, y1) limits it."""
        x0, y0, x1, y1 = box or (0, 0, self.w, self.h)
        i0, i1 = max(0, int(x0 * SS)), min(self.w * SS, int(math.ceil(x1 * SS)))
        j0, j1 = max(0, int(y0 * SS)), min(self.h * SS, int(math.ceil(y1 * SS)))
        for j in range(j0, j1):
            y = (j + 0.5) / SS
            row = self.px[j]
            for i in range(i0, i1):
                c = fn((i + 0.5) / SS, y)
                if c is not None:
                    row[i] = c

    def image(self):
        img = Image.new("RGBA", (self.w, self.h), (0, 0, 0, 0))
        out = img.load()
        for ty in range(self.h):
            for tx in range(self.w):
                got = [self.px[ty * SS + j][tx * SS + i] for j in range(SS) for i in range(SS)]
                got = [c for c in got if c is not None]
                if len(got) >= NEED:
                    out[tx, ty] = tuple(int(round(sum(c[k] for c in got) / len(got))) for k in range(3)) + (255,)
        return img


def bleed(img, passes=GRID):
    """Gives each see-through texel within passes texels of paint the mean colour of its painted neighbours (it stays
    see-through), so the mipmaps blend a painting's edge with its own colours, not black."""
    w, h = img.size
    px = img.load()
    known = {(x, y) for y in range(h) for x in range(w) if px[x, y][3]}
    for _ in range(passes):
        new = {}
        for y in range(h):
            for x in range(w):
                if (x, y) in known:
                    continue
                near = [px[x + i, y + j] for i in (-1, 0, 1) for j in (-1, 0, 1)
                        if (i or j) and (x + i, y + j) in known]
                if near:
                    new[(x, y)] = tuple(int(sum(c[k] for c in near) / len(near)) for k in range(3)) + (0,)
        for xy, c in new.items():
            px[xy] = c
        known |= set(new)


def petal(cx, cy, ang, r0, length, width, b, k, bend=0.0, lead=1.0, trail=1.0):
    """A petal (or a leaf of a rosette) from round the centre (cx, cy) outward at angle ang: a function of a point giving
    (t, q, d) inside it (t along it, 0 at r0 and 1 at its tip; q across, -1 at its trailing edge to 1 at its leading
    one; d the texels to its nearer edge) or None. Its half width at t is width * t^b * (1 - t)^k scaled to peak at
    width; its axis curls by bend radians toward the leading side at the tip (a pinwheel)."""
    peak = (b / (b + k)) ** b * (k / (b + k)) ** k

    def at(x, y):
        dx, dy = x - cx, y - cy
        r = math.hypot(dx, dy)
        t = (r - r0) / length
        if t <= 0.0 or t >= 1.0:
            return None
        phi = wrap(math.atan2(dy, dx) - ang - bend * t * t)
        if abs(phi) > 1.5:
            return None
        off = r * math.sin(phi)
        lim = width * (t ** b) * ((1 - t) ** k) / peak * (lead if off > 0 else trail)
        if abs(off) >= lim:
            return None
        return t, off / lim, lim - abs(off)
    return at


def ray(cx, cy, ang, r_a, r_b, half):
    """A thin line from r_a to r_b out from the centre at angle ang, half texels either side: inside or not."""
    ca, sa = math.cos(ang), math.sin(ang)

    def at(x, y):
        dx, dy = x - cx, y - cy
        along = dx * ca + dy * sa
        return r_a <= along <= r_b and abs(-dx * sa + dy * ca) < half
    return at


def curve(p0, p1, p2, n=28):
    """Points along a quadratic curve from p0 to p2 drawn toward p1, with their t."""
    out = []
    for i in range(n + 1):
        t = i / n
        a, b, c = (1 - t) ** 2, 2 * (1 - t) * t, t * t
        out.append((a * p0[0] + b * p1[0] + c * p2[0], a * p0[1] + b * p1[1] + c * p2[1], t))
    return out


def strand(pts, hw):
    """A strip along points pts (from curve) of half width hw(t): a function of a point giving (t, q) inside it (q
    across, -1 to 1) or None."""
    xs = [p[0] for p in pts]
    ys = [p[1] for p in pts]
    pad = max(hw(p[2]) for p in pts) + 0.6
    box = (min(xs) - pad, min(ys) - pad, max(xs) + pad, max(ys) + pad)

    def at(x, y):
        best = None
        for i, (px, py, t) in enumerate(pts):
            d = (x - px) ** 2 + (y - py) ** 2
            if best is None or d < best[0]:
                best = (d, i)
        d, i = best
        j = min(i + 1, len(pts) - 1)
        k = max(i - 1, 0)
        tx, ty = pts[j][0] - pts[k][0], pts[j][1] - pts[k][1]
        n = math.hypot(tx, ty) or 1.0
        off = ((x - pts[i][0]) * ty - (y - pts[i][1]) * tx) / n
        t = pts[i][2]
        w = hw(t)
        if w <= 0 or abs(off) >= w or (i == len(pts) - 1 and d > w * w):
            return None
        return t, off / w
    return at, box


def tile(name, seed):
    """A 16 by 16 tile of bark, stem, root or pod (16 texels a block, as Minecraft's own)."""
    rng = random.Random(seed)
    cols = [_rgb(c) for c in TILES[name]]
    img = Image.new("RGBA", (16, 16))
    px = img.load()
    fibre = [rng.randrange(len(cols)) for _ in range(16)]
    for y in range(16):
        for x in range(16):
            if name in ("stem", "pod"):            # long fibres down the stem or pod
                c = cols[fibre[x]] if rng.random() < 0.8 else cols[rng.randrange(len(cols))]
            elif name == "bark":                   # smooth, faint rings and pale patches
                c = cols[0] if rng.random() < 0.55 else cols[1]
                if y % 5 == 2 and rng.random() < 0.5:
                    c = cols[2]
                if rng.random() < 0.06:
                    c = cols[3]
            else:                                  # the pale lumpy tuber
                c = cols[rng.randrange(len(cols))] if rng.random() < 0.5 else cols[0]
            px[x, y] = c + (255,)
    return img


# ---- the river lily's paintings ----
def star_geometry(v):
    rng = random.Random(300 + v)
    rot0 = rng.uniform(0, math.pi / 3)
    petals = []
    for k in (1, 3, 5, 0, 2, 4):                   # the inner three first: the outer three lie over them
        inner = k % 2 == 1
        ang = rot0 + k * math.pi / 3 + rng.uniform(-0.07, 0.07)
        petals.append((inner, ang, rng.uniform(0.95, 1.02) * (0.94 if inner else 1.0),
                       rng.uniform(0.95, 1.05) * (0.9 if inner else 1.0)))
    return rot0, petals


def paint_star(w, h, v, side, half=False):
    """A river lily flower's face (or its back): six scarlet petals, lit from the top left, veined, a yellow throat,
    three yellow stamens and a white three-branched style; half: just opening, a smaller cup."""
    cv = Canvas(w, h)
    cx, cy = w / 2, h / 2
    rot0, petals = star_geometry(v)
    R = (w / 2 - 0.1) * (0.68 if half else 1.0)
    r0 = 0.4
    cupr = R * 0.38

    def cup(x, y):
        r = math.hypot(x - cx, y - cy)
        if r > cupr:
            return None
        if side == "back":
            return mix(PAL["spathe"], PAL["r_back"], r / cupr)
        return mix(PAL["r_throat"], PAL["r_deep"], smooth(0.25, 1.0, r / cupr))
    cv.paint(cup)
    for inner, ang, lf, wf in petals:
        shape = petal(cx, cy, ang, r0, (R - r0) * lf, R * (0.3 if half else 0.45) * wf, 0.42, 0.62, bend=0.06)
        lit = 0.5 + 0.5 * math.cos(ang - LIGHT)

        def col(x, y, shape=shape, inner=inner, lit=lit):
            g = shape(x, y)
            if g is None:
                return None
            t, q, d = g
            if side == "back":
                c = mix(PAL["r_back"], PAL["r_backpale"], 0.7 * smooth(0.2, 0.8, t) * (1 - abs(q)) * (0.6 + 0.4 * lit))
                c = mix(c, PAL["spathe_dark"], 0.55 * (1 - smooth(0.0, 0.28, t)))
                if abs(q) < 0.14 and t < 0.9:
                    c = mix(c, PAL["r_vein"], 0.35)
            else:
                c = mix(PAL["r_deep"], PAL["r_mid"], smooth(0.0, 0.4, t))
                c = mix(c, PAL["r_light"], (0.2 + 0.55 * lit) * smooth(0.2, 0.65, t) * (1 - 0.65 * abs(q)))
                c = mix(c, PAL["r_glow"], 0.45 * lit * smooth(0.45, 0.8, t) * max(0.0, 1 - 2.4 * abs(q + 0.2)))
                if abs(q) < 0.13 and 0.1 < t < 0.88:
                    c = mix(c, PAL["r_vein"], 0.55)
                for vein in (-0.52, 0.52):
                    if abs(q - vein) < 0.09 and 0.2 < t < 0.72:
                        c = mix(c, PAL["r_vein"], 0.3)
                if d < 0.4:
                    c = mix(c, PAL["r_edge"], 0.5)
            if inner:
                c = dim(c, 0.86)
            if half:
                c = dim(c, 0.9)
            return c
        cv.paint(col)
    if side == "front":
        stamens = [rot0 + math.pi / 6 + j * 2 * math.pi / 3 for j in range(3)]
        styles = [rot0 + math.pi / 2 + j * 2 * math.pi / 3 for j in range(3)]
        reach = 0.55 if half else 1.0

        def heart(x, y):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            if r < 0.7 * reach + 0.15:
                return PAL["r_throat"]
            for a in stamens:
                if math.hypot(dx - 2.15 * reach * math.cos(a), dy - 2.15 * reach * math.sin(a)) < 0.45 * reach + 0.05:
                    return PAL["r_anther"]
                if ray(0, 0, a, 0.3, 1.9 * reach, 0.16)(dx, dy):
                    return mix(PAL["r_glow"], PAL["r_style"], 0.5)
            for a in styles:
                if ray(0, 0, a, 0.3, 2.3 * reach, 0.17)(dx, dy):
                    return PAL["r_style"]
            return None
        cv.paint(heart)
    return cv.image()


def paint_star_side(w, h, half=False):
    """A river lily flower from the side: the green sheath at its foot, the short red tube, the petals flaring to the
    front (x along its axis, its face at the right)."""
    cv = Canvas(w, h)
    cy = h / 2
    R = (h / 2 - 0.15) * (0.68 if half else 1.0)
    front = w - 0.05
    cup0 = w * 0.55

    def col(x, y):
        dy = abs(y - cy)
        low = y > cy
        if x < 2.1:
            hs = 0.55 + 0.45 * math.sin(math.pi * min(1.0, x / 2.3))
            if dy < hs:
                return mix(PAL["spathe"], PAL["spathe_dark"], 0.6 * dy / hs + (0.25 if low else 0.0))
        if x < cup0 + 0.3:
            hs = 0.48 + 0.1 * x
            if dy < hs:
                return mix(PAL["r_tube"], PAL["r_deep"], 0.45 if low else 0.0)
        if cup0 <= x <= front:
            f = (x - cup0) / (front - cup0)
            hh = 0.7 + (R - 0.7) * f ** 0.5
            if dy < hh:
                c = mix(PAL["r_deep"], PAL["r_mid"], f)
                c = mix(c, PAL["r_light"], 0.5 * smooth(0.55, 1.0, f) * (1.0 if not low else 0.45))
                if dy > hh - 0.45:
                    c = mix(c, PAL["r_edge"], 0.5)
                if dy < 0.45 * hh and f > 0.45:
                    c = dim(c, 0.82)
                return dim(c, 0.9) if half else c
        return None
    cv.paint(col)
    if not half:
        cv.paint(lambda x, y: PAL["r_anther"] if x > w - 0.85 and 0.15 < abs(y - cy) < 0.75 else None)
    return cv.image()


def paint_bud(w, h):
    """A river lily bud standing in its two green sheaths (its tip at the top)."""
    cv = Canvas(w, h)
    cx = w / 2

    def col(x, y):
        t = (h - y) / (h - 0.3)
        if t < 0 or t > 1:
            return None
        dx = x - cx - 0.35 * t * t
        if t < 0.45:                               # the two sheaths
            hs = 1.45 * (1 - t / 0.45) ** 0.6
            if abs(dx) < hs:
                c = mix(PAL["spathe"], PAL["spathe_dark"], abs(dx) / hs * 0.6)
                return PAL["spathe_dark"] if abs(dx) < 0.13 else c
        tb = (t - 0.15) / 0.85
        if tb > 0:
            hb = 1.2 * math.sin(math.pi * tb ** 0.85) ** 0.8 * (1 - 0.3 * tb)
            if abs(dx) < hb:
                c = mix(PAL["r_mid"], PAL["r_light"], 0.4 * (1 - (dx / hb + 1) / 2))
                if (dx * 1.3 + y * 0.55) % 1.15 < 0.33:
                    c = mix(c, PAL["r_deep"], 0.6)
                return c
        return None
    cv.paint(col)
    return cv.image()


def paint_faded(w, h):
    """A spent river lily flower: its petals twisted shut and shrivelled, dark red going brown, in its sheath."""
    cv = Canvas(w, h)
    cx = w / 2

    def col(x, y):
        t = (h - y) / (h - 0.2)
        if t < 0 or t > 1:
            return None
        dx = x - cx - 0.9 * t * t
        if t < 0.35:
            hs = 1.35 * (1 - t / 0.35) ** 0.6
            if abs(dx) < hs:
                return mix(PAL["spathe"], PAL["spathe_dark"], 0.3 + abs(dx) / hs * 0.5)
        tb = (t - 0.2) / 0.8
        if tb > 0:
            hb = 1.0 * (1 - tb) ** 0.55 * (0.72 + 0.28 * math.sin(tb * 11))
            if abs(dx) < hb:
                c = mix(PAL["r_dead"], PAL["r_deadbrown"], smooth(0.4, 0.95, tb))
                if (dx * 1.6 - y * 0.7) % 1.0 < 0.3:
                    c = dim(c, 0.75)
                return c
        return None
    cv.paint(col)
    return cv.image()


def paint_capsule(w, h):
    """A river lily seed capsule: three lobed, green, the dry petals' wisp at its top, its sheath below."""
    cv = Canvas(w, h)
    cx = w / 2

    def col(x, y):
        t = (h - y) / h
        dx = x - cx
        if t < 0.3:
            hs = 1.3 * (1 - t / 0.3) ** 0.6
            if abs(dx) < hs:
                return mix(PAL["spathe_dark"], PAL["r_deadbrown"], 0.35)
        e = (dx / 1.45) ** 2 + ((t - 0.55) / 0.33) ** 2
        if e < 1:
            c = mix(PAL["capsule"], PAL["capsule_dark"], 0.3 + 0.5 * (dx + 1.45) / 2.9)
            if abs(abs(dx) - 0.55) < 0.12:
                c = mix(c, PAL["capsule_dark"], 0.7)
            if e < 0.25 and dx < 0:
                c = mix(c, (220, 240, 170), 0.35)
            return c
        if t > 0.86 and abs(dx - 0.2 * (t - 0.86) * 8) < 0.33:
            return PAL["r_deadbrown"]
        return None
    cv.paint(col)
    return cv.image()


def paint_fan(w, h, v):
    """One flat fan of sword leaves as an iris's (the river lily's leaves, painted at 32 texels a block): 6 or 7 leaves
    from one foot, the outer ones shorter and arching out, a pale sheath at the foot, a lit keel, some tips dry."""
    rng = random.Random(100 + v)
    cv = Canvas(w, h)
    n = (5, 6, 6)[v]
    leaves = []
    for i in range(n):
        k = i / (n - 1) * 2 - 1
        leaves.append(dict(k=k, ang=k * rng.uniform(0.38, 0.5) + rng.uniform(-0.05, 0.05),
                           length=h * (0.97 - 0.34 * abs(k) ** 1.4) * rng.uniform(0.9, 1.0),
                           bend=k * rng.uniform(0.3, 0.5), width=rng.uniform(1.5, 1.8),
                           dry=abs(k) > 0.6 and rng.random() < 0.55, old=False))
    if v == 1:                                     # an old dry leaf lying out
        leaves[-1].update(dry=True, old=True, bend=1.0, length=h * 0.6)
    for leaf in sorted(leaves, key=lambda f: -abs(f["k"])):
        bx = w / 2 + leaf["k"] * 2.4
        a1, a2 = leaf["ang"], leaf["ang"] + leaf["bend"]
        p0 = (bx, h + 0.3)
        p1 = (bx + math.sin(a1) * leaf["length"] * 0.55, h + 0.3 - math.cos(a1) * leaf["length"] * 0.55)
        p2 = (p1[0] + math.sin(a2) * leaf["length"] * 0.45, p1[1] - math.cos(a2) * leaf["length"] * 0.45)
        wid = leaf["width"]
        at, box = strand(curve(p0, p1, p2), lambda t, wid=wid: wid * (1 - t) ** 0.55 * (0.85 + 0.15 * smooth(0, 0.15, t)))
        lit = 1.06 if leaf["ang"] < 0 else 0.95
        back = 0.9 if abs(leaf["k"]) > 0.5 else 1.0

        def col(x, y, at=at, leaf=leaf, lit=lit, back=back):
            g = at(x, y)
            if g is None:
                return None
            t, q = g
            if leaf["old"]:
                c = mix(PAL["l_dry"], PAL["l_drydark"], 0.3 + 0.5 * abs(q))
                return dim(c, back)
            c = mix(PAL["l_base"], PAL["l_mid"], smooth(0.04, 0.2, t))
            if abs(q) > 0.55:
                c = mix(c, PAL["l_dark"], 0.55)
            elif abs(q) < 0.22:
                c = mix(c, PAL["l_rib"], 0.45)
            if leaf["dry"] and t > 0.8:
                c = mix(c, PAL["l_dry"], smooth(0.8, 0.9, t))
            return dim(c, lit * back)
        cv.paint(col, box)
    return cv.image()


def paint_fan_edge(w, h, v):
    """The same fan seen edge on: a narrow sheaf, the leaves bowing a little out of its plane."""
    rng = random.Random(200 + v)
    cv = Canvas(w, h)
    for i in range(5):
        k = (i - 2) / 2
        length = h * (0.95 - 0.25 * abs(k)) * rng.uniform(0.88, 1.0)
        bow = k * rng.uniform(1.0, 2.0) + rng.uniform(-0.4, 0.4)
        p0 = (w / 2 + k * 0.4, h + 0.3)
        p1 = (w / 2 + k * 0.6, h + 0.3 - length * 0.6)
        p2 = (w / 2 + bow, h + 0.3 - length)
        at, box = strand(curve(p0, p1, p2, 20), lambda t: 0.85 - 0.3 * t)

        def col(x, y, at=at, k=k):
            g = at(x, y)
            if g is None:
                return None
            t, q = g
            c = mix(PAL["l_base"], PAL["l_mid"], smooth(0.04, 0.2, t))
            return dim(mix(c, PAL["l_dark"], 0.35 * abs(q)), 0.9 + 0.08 * k)
        cv.paint(col, box)
    return cv.image()


# ---- the impala lily's paintings ----
def adenium_geometry(v):
    rng = random.Random(500 + v)
    rot0 = rng.uniform(0, 2 * math.pi / 5)
    return rot0, [(rot0 + k * 2 * math.pi / 5 + rng.uniform(-0.06, 0.06), rng.uniform(0.95, 1.03),
                   rng.uniform(0.94, 1.06)) for k in range(5)]


def paint_adenium(w, h, v, side):
    """An impala lily flower's face (or its back): five pointed petals twisted like a pinwheel, white at the heart and
    up each petal's middle, flushed pink, rimmed crimson, the throat dark with pink stripes running out of it."""
    cv = Canvas(w, h)
    cx, cy = w / 2, h / 2
    rot0, petals = adenium_geometry(v)
    R = w / 2 - 0.1
    r0 = 0.6
    heart = 2.4
    cv.paint(lambda x, y: (PAL["a_white"] if side == "front" else PAL["a_tube"])
             if math.hypot(x - cx, y - cy) < heart else None)
    shapes = [(petal(cx, cy, ang, r0, (R - r0) * lf, R * 0.37 * wf, 1.0, 0.9, bend=0.42, lead=1.2, trail=0.85), ang)
              for ang, lf, wf in petals]
    for n, i in enumerate(list(range(5)) + [0]):
        shape, ang = shapes[i]
        lit = 0.5 + 0.5 * math.cos(ang - LIGHT)
        last = n == 5

        def col(x, y, shape=shape, lit=lit, last=last):
            g = shape(x, y)
            if g is None or (last and g[1] > 0):
                return None              # the first petal's trailing half goes over the last one: the pinwheel
            t, q, d = g
            if side == "back":
                c = mix(PAL["a_back"], PAL["a_backpink"], smooth(0.1, 0.7, t) * (0.4 + 0.6 * abs(q)))
                c = mix(c, PAL["a_tube"], 0.6 * (1 - smooth(0.0, 0.3, t)))
                if t > 0.84 or d < 0.35:
                    c = mix(c, PAL["a_crim"], 0.55)
                return dim(c, 0.95 + 0.07 * lit)
            streak = max(0.0, 1 - abs(q) / (0.42 * (1 - smooth(0.35, 0.92, t)) + 0.06))
            c = mix(PAL["a_white"], PAL["a_blush"], smooth(0.08, 0.3, t))
            c = mix(c, PAL["a_pink"], smooth(0.18, 0.75, t) * (0.55 + 0.45 * smooth(0.0, 0.7, abs(q))))
            c = mix(c, PAL["a_hot"], 0.8 * smooth(0.55, 0.95, t) * smooth(0.3, 0.9, abs(q)))
            c = mix(c, PAL["a_white"], 0.85 * streak)
            rim = 0.55 + 0.95 * t
            if d < rim or t > 0.86:
                c = mix(c, PAL["a_crim"], 0.92)
            if d < 0.3 or t > 0.95:
                c = mix(c, PAL["a_dark"], 0.55)
            return dim(c, 0.93 + 0.1 * lit)
        cv.paint(col)
    if side == "front":
        rays = [ray(cx, cy, ang + off, 0.9, 2.9, 0.15) for ang, _, _ in petals for off in (-0.2, 0.2)]

        def throat(x, y):
            r = math.hypot(x - cx, y - cy)
            if r < 0.5:
                return PAL["a_throat"]
            if r < 0.95:
                return mix(PAL["a_throat"], PAL["a_hot"], (r - 0.5) / 0.45)
            if any(f(x, y) for f in rays):
                return mix(PAL["a_stripe"], PAL["a_pink"], (r - 0.95) / 2.0)
            return None
        cv.paint(throat)
    return cv.image()


def paint_adenium_side(w, h):
    """An impala lily flower from the side: the small green calyx, the long pink tube widening, the petals flaring flat
    at the front, their backs pale with the crimson rim (x along its axis, its face at the right)."""
    cv = Canvas(w, h)
    cy = h / 2
    R = h / 2 - 0.1
    flare0 = w * 0.6

    def col(x, y):
        dy = abs(y - cy)
        low = y > cy
        if x < 1.3:
            hs = 0.6 + 0.3 * x / 1.3
            if dy < hs:
                return mix(PAL["calyx"], dim(PAL["calyx"], 0.7), dy / hs + (0.2 if low else 0))
        if x < flare0 + 0.4:
            f = clamp((x - 0.9) / (flare0 - 0.5))
            hs = 0.45 + 0.85 * f ** 1.8
            if dy < hs:
                c = mix(PAL["a_tube"], PAL["a_tubepale"], 0.8 * f)
                if abs(dy - 0.5 * hs) < 0.12:
                    c = dim(c, 0.88)
                return dim(c, 0.86) if low else c
        if x >= flare0:
            f = (x - flare0) / (w - 0.05 - flare0)
            if f > 1:
                return None
            hh = 1.2 + (R - 1.2) * f ** 0.55
            if dy < hh:
                c = mix(PAL["a_back"], PAL["a_backpink"], 0.35 + 0.65 * dy / hh)
                if dy > hh - (0.45 + 0.45 * f) or f > 0.86:
                    c = mix(c, PAL["a_crim"], 0.85)
                return dim(c, 0.88) if low else c
        return None
    cv.paint(col)
    return cv.image()


def paint_adenium_buds(w, h):
    """Three slender impala lily buds from one foot (their tips at the top): crimson, twisted pale stripes, green
    calyces."""
    cv = Canvas(w, h)
    for ang, length in ((-0.34, 0.7), (0.3, 0.8), (0.0, 1.0)):
        ca, sa = math.cos(ang), math.sin(ang)
        L = (h - 0.3) * length
        bx, by = w / 2, h

        def col(x, y, ca=ca, sa=sa, L=L, bx=bx, by=by):
            dx, dy = x - bx, by - y
            along = dx * sa + dy * ca
            across = dx * ca - dy * sa
            t = along / L
            if t <= 0 or t >= 1:
                return None
            if t < 0.14:
                return PAL["calyx"] if abs(across) < 0.32 + 0.6 * t / 0.14 else None
            tb = (t - 0.1) / 0.9
            hb = 0.95 * math.sin(math.pi * tb ** 0.72) ** 0.65 * (1 - 0.2 * tb)
            if abs(across) >= hb:
                return None
            if t < 0.2:
                return mix(PAL["calyx"], PAL["a_crim"], (t - 0.14) / 0.06)
            c = mix(PAL["a_crim"], PAL["a_hot"], 0.5 * (1 - (across / hb + 1) / 2))
            if (across * 1.4 + along * 0.6) % 1.3 < 0.38:
                c = mix(c, PAL["a_pink"], 0.55)
            return c
        cv.paint(col)
    return cv.image()


def paint_adenium_leaves_top(w, h, v):
    """A tuft of the impala lily's glossy spoon-shaped leaves from above (32 texels a block)."""
    rng = random.Random(700 + v)
    cv = Canvas(w, h)
    cx, cy = w / 2, h / 2
    rot0 = rng.uniform(0, math.pi)
    for ring, n, lf in ((0, 6, 1.0), (1, 3, 0.62)):
        for i in range(n):
            ang = rot0 + i * 2 * math.pi / n + ring * 0.5 + rng.uniform(-0.15, 0.15)
            shape = petal(cx, cy, ang, 0.2, (w / 2 - 0.3) * lf * rng.uniform(0.85, 1.0), 1.9 * lf, 1.3, 0.45, bend=0.12)
            lit = 0.5 + 0.5 * math.cos(ang - LIGHT)

            def col(x, y, shape=shape, lit=lit, ring=ring):
                g = shape(x, y)
                if g is None:
                    return None
                t, q, d = g
                c = mix(PAL["a_leaf"], PAL["a_leafmid"], 0.3 + 0.5 * lit)
                if abs(q) < 0.14 and t < 0.85:
                    c = mix(c, PAL["a_rib"], 0.55)
                if -0.65 < q < -0.25 and 0.3 < t < 0.8:
                    c = mix(c, PAL["a_leaflight"], 0.45 * lit)
                if d < 0.35:
                    c = dim(c, 0.82)
                return dim(c, 1.05) if ring else c
            cv.paint(col)
    return cv.image()


def paint_adenium_leaves_side(w, h, v):
    """The same tuft from the side: the leaves rising and spreading out from the tip of the branch."""
    rng = random.Random(800 + v)
    cv = Canvas(w, h)
    for i, ang in enumerate((-1.15, 1.1, -0.6, 0.55, 0.0)):
        L = (h - 0.4) / max(0.45, math.cos(ang)) * rng.uniform(0.7, 0.95)
        L = min(L, w / 2 - 0.3) if abs(ang) > 0.8 else L
        shape = petal(w / 2, h, ang - math.pi / 2, 0.2, L, 1.5, 1.3, 0.45, bend=0.25 * (1 if ang > 0 else -1))

        def col(x, y, shape=shape, ang=ang):
            g = shape(x, y)
            if g is None:
                return None
            t, q, d = g
            c = mix(PAL["a_leafmid"], PAL["a_under"], 0.4 + 0.3 * abs(ang))
            if abs(q) < 0.15:
                c = mix(c, PAL["a_rib"], 0.4)
            if d < 0.3:
                c = dim(c, 0.85)
            return c
        cv.paint(col)
    return cv.image()


def paint_adenium_fallen(w, h):
    """A spent impala lily flower lying on the ground (it drops whole, tube and all), seen from above: fading pink,
    the crimson rim gone dull, a few brown marks."""
    cv = Canvas(w, h)
    cy = h / 2
    R = h / 2 - 0.15
    flare0 = w * 0.42

    def col(x, y):
        dy = abs(y - cy)
        if x < flare0 + 0.3:
            f = clamp(x / flare0)
            hs = 0.42 + 0.6 * f ** 2
            if dy < hs and x > 0.3:
                return mix(PAL["a_tube"], PAL["a_fade"], 0.5)
        if x >= flare0:
            f = (x - flare0) / (w - 0.1 - flare0)
            if f > 1:
                return None
            hh = 1.0 + (R - 1.0) * f ** 0.5 * (0.85 + 0.15 * math.sin(f * 9))
            if dy < hh:
                c = mix(PAL["a_blush"], PAL["a_fade"], 0.4 + 0.4 * f)
                if dy > hh - 0.7 or f > 0.85:
                    c = mix(c, dim(PAL["a_crim"], 0.8), 0.7)
                if (x * 3.1 + y * 1.7) % 4.3 < 0.35:
                    c = mix(c, PAL["a_fadebrown"], 0.6)
                return c
        return None
    cv.paint(col)
    return cv.image()


# ---- one sheet a species ----
class FineSheet(rb.Sheet):
    """The raisin bush's sheet, packed on a GRID texel grid with GRID texels between regions (so mipmaps two levels
    down never mix two paintings); its sides multiples of 16."""

    def pack(self):
        def pad(v):
            return -(-v // GRID) * GRID + GRID
        items = sorted(self.regions.values(), key=lambda r: (-r[3], -r[2]))
        area = sum(pad(r[2]) * pad(r[3]) for r in items)
        width = 64
        while width * width < area * 1.25 or width < max(r[2] for r in items):
            width += 16
        x = y = shelf = 0
        for r in items:
            if x + r[2] > width:
                x, y, shelf = 0, y + shelf, 0
            r[0], r[1] = x, y
            x += pad(r[2])
            shelf = max(shelf, pad(r[3]))
        self.w = width
        self.h = ((y + shelf + 15) // 16) * 16


class Kit:
    """A species' paintings on its one sheet: every shape and stage draws from it."""

    def __init__(self, name):
        self.name, self.sheet, self.painters, self._image = name, FineSheet(), {}, None

    def add(self, key, w, h, painter):
        self.sheet.add(key, w, h)
        self.painters[key] = painter

    def size(self, key):
        r = self.sheet.regions[key]
        return r[2], r[3]

    def image(self):
        if self._image is None:
            img = Image.new("RGBA", (self.sheet.w, self.sheet.h), (0, 0, 0, 0))
            for key, painter in self.painters.items():
                x, y, w, h = self.sheet.regions[key]
                pic = painter()
                assert pic.size == (w, h), key
                img.paste(pic, (x, y))
            bleed(img)
            self._image = img
        return self._image

    def url(self):
        buf = io.BytesIO()
        self.image().save(buf, "PNG", optimize=True)
        return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()


def river_kit():
    kit = Kit("river")
    kit.add("stem", 16, 16, lambda: tile("stem", 3))
    for v in range(3):
        kit.add(f"fan{v}", 9 * LEAF, 12 * LEAF, lambda v=v: paint_fan(9 * LEAF, 12 * LEAF, v))
        kit.add(f"edge{v}", 4 * LEAF, 12 * LEAF, lambda v=v: paint_fan_edge(4 * LEAF, 12 * LEAF, v))
    s, d = round(R_SPAN * FINE), round(R_DEPTH * FINE)
    for v in range(2):
        kit.add(f"star{v}", s, s, lambda v=v: paint_star(s, s, v, "front"))
        kit.add(f"star{v}_back", s, s, lambda v=v: paint_star(s, s, v, "back"))
    kit.add("cup", s, s, lambda: paint_star(s, s, 2, "front", half=True))
    kit.add("cup_back", s, s, lambda: paint_star(s, s, 2, "back", half=True))
    kit.add("star_side", d, s, lambda: paint_star_side(d, s))
    kit.add("cup_side", d, s, lambda: paint_star_side(d, s, half=True))
    kit.add("bud", 6, 12, lambda: paint_bud(6, 12))
    kit.add("faded", 6, 10, lambda: paint_faded(6, 10))
    kit.add("capsule", 6, 8, lambda: paint_capsule(6, 8))
    kit.sheet.pack()
    return kit


def impala_kit():
    kit = Kit("impala")
    for name, seed in (("bark", 4), ("root", 5), ("pod", 6)):
        kit.add(name, 16, 16, lambda name=name, seed=seed: tile(name, seed))
    s, d = round(A_SPAN * FINE), round(A_DEPTH * FINE)
    for v in range(3):
        kit.add(f"flower{v}", s, s, lambda v=v: paint_adenium(s, s, v, "front"))
        kit.add(f"flower{v}_back", s, s, lambda v=v: paint_adenium(s, s, v, "back"))
    kit.add("flower_side", d, s, lambda: paint_adenium_side(d, s))
    kit.add("buds", 8, 14, lambda: paint_adenium_buds(8, 14))
    for v in range(2):
        kit.add(f"tuft{v}", 6 * LEAF, 6 * LEAF, lambda v=v: paint_adenium_leaves_top(6 * LEAF, 6 * LEAF, v))
        kit.add(f"tuft{v}_side", 6 * LEAF, 4 * LEAF, lambda v=v: paint_adenium_leaves_side(6 * LEAF, 4 * LEAF, v))
    kit.add("fallen", 12, 8, lambda: paint_adenium_fallen(12, 8))
    kit.sheet.pack()
    return kit


# ---- the model ----
FACE_OF = {(1, 0, 0): "east", (-1, 0, 0): "west", (0, 1, 0): "up", (0, -1, 0): "down", (0, 0, 1): "south",
           (0, 0, -1): "north"}


def face_uv(corners):
    """The uv (u0, v0, u1, v1, in texels of its region) and quarter turn that lay a picture's texel corners on a face's
    four corners as FaceBakery does (BlockFaceUV: corner i takes u0 when (i + turn / 90) % 4 is 0 or 1, else u1, and
    v1 when it is 1 or 2, else v0)."""
    for turn in range(4):
        s = [(i + turn) % 4 for i in range(4)]
        u0, v0 = corners[s.index(0)]
        u1, v1 = corners[s.index(2)]
        if all(abs(corners[i][0] - (u0 if s[i] in (0, 1) else u1)) < 1e-6 and
               abs(corners[i][1] - (v1 if s[i] in (1, 2) else v0)) < 1e-6 for i in range(4)):
            return (u0, v0, u1, v1), turn * 90
    raise ValueError("no quarter turn lays this picture on its face")


class Plant:
    """One shape at one stage: its elements (boxes and pictures), each in a part turned about the upright, its
    perches (where the moth hovers at a flower)."""

    def __init__(self, kit, seed):
        self.kit, self.sheet = kit, kit.sheet
        self.rng = random.Random(seed)
        self.elements, self.perches, self.part = [], [], 0.0

    def where(self, p, rot=None):
        """A point of the part (turned by rot) in the plant."""
        return rb.in_part(rb.turned(p, rot), self.part)

    def way(self, d, rot=None):
        return rb.in_part(rb.turn(d, rot[0], rot[1]) if rot else d, self.part)

    def local(self, p):
        """A point of the plant in the part."""
        return rb.turn(p, "y", -self.part)

    def rod(self, p, d, length, t, tile_name, tag):
        """A straight stick from p along d (snapped to a block model's angles); returns its end, in the part."""
        end = rb.Bush.stick(self, p, d, length, t, tile_name, True)
        self.elements[-1].tag = tag
        return end

    def box(self, lo, hi, tile_name, tag, rot=None):
        faces = {n: ("tile", tile_name) for n in rb.FACES if n != "down"}
        self.elements.append(rb.Element(lo, hi, rot, faces, tag, self.part))

    def pic(self, c, a, u, w, h, front, back, rot=None, tag="flower"):
        """A flat painting w by h px centred on c (in the part): its painting's right along a and its up along u (both
        along the axes); its front faces cross(a, u) and shows region front, its back region back (None: no back);
        turned by rot (axis, angle, origin) as a block model turns an element."""
        n = cross(a, u)
        pts = [rb.add(c, rb.add(rb.mul(a, sa * w / 2), rb.mul(u, su * h / 2))) for sa in (-1, 1) for su in (-1, 1)]
        lo = tuple(min(p[i] for p in pts) for i in range(3))
        hi = tuple(max(p[i] for p in pts) for i in range(3))
        el = rb.Element(lo, hi, rot, {}, tag, self.part)
        nn = tuple(int(round(v)) for v in n)
        for name, key in ((FACE_OF[nn], front), (FACE_OF[neg(nn)], back)):
            if key is None:
                continue
            rw, rh = self.kit.size(key)
            corners = []
            for pick in rb.CORNERS[name]:
                q = rb.sub(el.corner(pick), c)
                corners.append(((rb.dot(q, a) / w + 0.5) * rw, (0.5 - rb.dot(q, u) / h) * rh))
            el.faces[name] = ("pic", key, corners)
        self.elements.append(el)
        return el

    def bloom(self, B, f, up, rot, face, back, side, span, depth, perch=True):
        """A flower: its foot at B, facing f with its painting's up along up (both along the axes), turned by rot about
        B; its face picture span px square depth px out along f, its side picture (tube and petals edge on) from B out
        to the face."""
        self.pic(rb.add(B, rb.mul(f, depth)), cross(up, f), up, span, span, face, back, rot, "flower")
        self.pic(rb.add(B, rb.mul(f, depth / 2)), f, up, depth, span, side, side, rot, "flower")
        if perch:
            fw = unit(self.way(f, rot))
            centre = self.where(rb.add(B, rb.mul(f, depth)), rot)
            self.perches.append({"at": r3(rb.add(centre, rb.mul(fw, 3.0))), "face": r3(neg(fw)), "flower": r3(centre)})

    def spindle(self, B, f, across, rot, key, length, width, tag):
        """Two pictures crossed along f from B, the painting's top at the far end: a bud, a spent flower, a capsule."""
        for a in (across, cross(f, across)):
            self.pic(rb.add(B, rb.mul(f, length / 2)), a, f, width, length, key, key, rot, tag)

    def uvs(self, k, e):
        out = {}
        tiles = {n: how for n, how in e.faces.items() if how[0] == "tile"}
        got = rb.Bush.uvs(self, k, rb.Element(e.lo, e.hi, e.rot, tiles, e.tag, e.part)) if tiles else {}
        for n in rb.FACES:
            how = e.faces.get(n)
            if how is None:
                continue
            if how[0] == "pic":
                (u0, v0, u1, v1), turn = face_uv(how[2])
                out[n] = (self.sheet.uv(how[1], u0, v0, u1, v1), turn)
            else:
                out[n] = (got[n], 0)
        return out

    def stats(self):
        pts = [p for e in self.elements for p in e.points()]
        lo = [min(p[i] for p in pts) for i in range(3)]
        hi = [max(p[i] for p in pts) for i in range(3)]
        by = {}
        for e in self.elements:
            by[e.tag] = by.get(e.tag, 0) + len(e.faces)
        fits = all(-rb.LIMIT - 0.01 <= e.lo[i] and e.hi[i] <= rb.LIMIT + 0.01 for e in self.elements for i in (0, 2)) \
            and all(-16 <= e.lo[1] and e.hi[1] <= rb.TOP for e in self.elements) \
            and all(abs(p[0]) <= rb.LIMIT + 0.01 and abs(p[2]) <= rb.LIMIT + 0.01 and p[1] <= rb.TOP + 0.01
                    for p in pts)
        own = all(abs(p[0]) <= 8.5 and abs(p[2]) <= 8.5 for p in pts)
        return {"tall": round(hi[1] / 16, 2), "wide": round((hi[0] - lo[0]) / 16, 2),
                "deep": round((hi[2] - lo[2]) / 16, 2), "reach": round(max(max(abs(p[0]), abs(p[2])) for p in pts) / 16, 2),
                "faces": sum(by.values()), "by": by, "elements": len(self.elements),
                "parts": len({round(e.part, 4) for e in self.elements}), "perches": len(self.perches),
                "fits": fits, "own": own}

    def pack(self):
        els = []
        for k, e in enumerate(self.elements):
            rot = [-1, 0, 0, 0, 0] if not e.rot else ["xyz".index(e.rot[0]), e.rot[1], *e.rot[2]]
            faces = [[rb.FACES.index(n), *uv, turn] for n, (uv, turn) in self.uvs(k, e).items()]
            els.append([*[round(v, 4) for v in e.lo], *[round(v, 4) for v in e.hi],
                        *[round(v, 4) if isinstance(v, float) else v for v in rot], round(e.part, 4), faces])
        return {"els": els, "kit": self.kit.name, "perches": self.perches, "stats": self.stats()}


# ---- the river lily (the crimson flag) ----
def river_progress(stage, m):
    """How far a spike of m flowers has come (flower k's age is this less k; under 0 a bud, then just opening, open for
    4 steps, faded, a capsule): None with no spike."""
    return {"leafy": None, "buds": -0.4, "early": 1.4, "full": m - 2.0, "late": m + 0.6, "seed": m + 4.6}[stage]


def river(seed, size, stage):
    """A clump of iris fans; in flower 2 to 4 spikes, the flowers opening from the bottom up."""
    p = Plant(KITS["river"], seed)
    rng = p.rng
    scale = {"grown": 1.0, "young": 0.62, "sprout": 0.42}[size]
    turn0 = rng.uniform(0, 360)
    fans = [dict(h=turn0 + i * (72 if i < 5 else 155) + rng.uniform(-18, 18), r=rng.uniform(0.5, 1.7) * (1.0 if i < 5 else 0.4), v=rng.randrange(3),
                 w=rng.uniform(0.85, 1.05), tall=rng.uniform(0.86, 1.06) * (1.0 if i < 5 else 0.78),
                 lean=rng.random() < 0.6 and i < 5) for i in range(7)]
    spikes = [dict(h=turn0 + 36 + j * 90 + rng.uniform(-25, 25), off=rng.uniform(0.5, 1.4), lean=rng.random() < 0.3,
                   length=rng.uniform(15.0, 17.5), m=rng.randint(5, 7), lag=(0.0, 1.3, 0.6, 2.0)[j],
                   low=rng.random() < 0.5) for j in range(4)]
    count = 3 + rng.randrange(2)
    for i, f in enumerate(fans[:{"grown": 7, "young": 3, "sprout": 1}[size]]):
        p.part = 90.0 - f["h"]                 # the part's +z points out along the fan's heading
        foot = (0.0, 0.0, 0.0 if size == "sprout" else f["r"] * scale)
        w, h = 9 * scale * f["w"], 12 * scale * f["tall"]
        rot = ("x", 22.5, foot) if f["lean"] and size != "sprout" else None
        c = rb.add(foot, (0.0, h / 2 - 0.4, 0.0))
        p.pic(c, (1, 0, 0), (0, 1, 0), w, h, f"fan{f['v']}", f"fan{f['v']}", rot, "leaf")
        p.pic(c, (0, 0, 1), (0, 1, 0), 4 * scale, h, f"edge{f['v']}", f"edge{f['v']}", rot, "leaf")
    if size != "grown" or stage == "leafy":
        return p
    for j, s in enumerate(spikes[:count]):
        m = s["m"]
        prog = river_progress(stage, m) - s["lag"]
        p.part = -s["h"]                       # the part's +x points out along the spike's heading
        foot = (s["off"], 0.0, 0.0)
        a = math.radians(22.5 if s["lean"] else 0.0)
        d = (math.sin(a), math.cos(a), 0.0)
        L = s["length"] * (0.74 if stage == "buds" else 1.0)
        p.rod(rb.add(foot, (0.0, -0.3, 0.0)), d, L + 0.3, 0.6, "stem", "stem")
        for k in range(m):
            age = prog - k
            frac = (0.55 if stage == "buds" else 0.44) + (0.42 if stage == "buds" else 0.53) * k / (m - 1)
            side = 1 if (k + j) % 2 == 0 else -1
            B = rb.add(rb.add(foot, rb.mul(d, frac * L)), (0.0, 0.0, side * (0.85 + 0.05 * k)))
            if age < 0:
                p.spindle(B, (0, 1, 0), (1, 0, 0), ("z", -22.5, B), "bud", 3.0, 1.5, "bud")
            elif age < 4.6:
                tilt = 45.0 if k >= m - 2 else 0.0 if (s["low"] and k < 2) else 22.5
                rot = ("z", tilt, B) if tilt else None
                if age < 0.6:
                    p.bloom(B, (1, 0, 0), (0, 1, 0), rot, "cup", "cup_back", "cup_side", R_SPAN, R_DEPTH, False)
                else:
                    v = (k + j) % 2
                    p.bloom(B, (1, 0, 0), (0, 1, 0), rot, f"star{v}", f"star{v}_back", "star_side", R_SPAN, R_DEPTH)
            elif age < 5.8:
                p.spindle(B, (1, 0, 0), (0, 1, 0), ("z", -22.5, B), "faded", 2.5, 1.5, "faded")
            else:
                p.spindle(B, (0, 1, 0), (1, 0, 0), ("z", -22.5, B), "capsule", 2.0, 1.5, "seed")
    return p


# ---- the impala lily ----
# the ways a flower in a bunch may face, in its branch tip's part (+x out along the branch): (facing, the painting's
# up, the one turn); a bunch takes each at most once
BUNCH = [((0, 1, 0), (1, 0, 0), None),
         ((1, 0, 0), (0, 1, 0), ("z", 45.0)), ((1, 0, 0), (0, 1, 0), ("z", 22.5)), ((1, 0, 0), (0, 1, 0), None),
         ((0, 0, 1), (0, 1, 0), ("x", -22.5)), ((0, 0, -1), (0, 1, 0), ("x", 22.5)),
         ((0, 0, 1), (0, 1, 0), ("x", -45.0)), ((0, 0, -1), (0, 1, 0), ("x", 45.0)),
         ((0, 0, 1), (0, 1, 0), ("y", 45.0)), ((0, 0, -1), (0, 1, 0), ("y", -45.0)),
         ((-1, 0, 0), (0, 1, 0), ("z", -45.0)), ((-1, 0, 0), (0, 1, 0), ("z", -22.5))]


def limb(p, start, heading, lean, length, thick, tag):
    """One straight piece of stem from start (in the plant) toward heading, leaning lean degrees from upright: its own
    part. Returns its end in the plant and in its part."""
    p.part = -heading
    a = math.radians(lean)
    end = p.rod(p.local(start), (math.sin(a), math.cos(a), 0.0), length, thick, "bark", tag)
    return p.where(end), end


def grow(p, rng, start, heading, lean, thick, pieces, lengths, forks, tips, tag="branch"):
    """A sinuous branch: pieces straight pieces wandering in heading and lean, then forking (forks levels more) or
    ending in a tip (its end in its part, the part's turn, its thickness)."""
    pos = start
    for i in range(pieces):
        lean_i = min(67.5, max(0.0 if forks == 0 else 22.5, lean + rng.choice((-22.5, 0.0, 0.0, 22.5))))
        heading_i = heading + rng.uniform(-26, 26)
        pos, end = limb(p, pos, heading_i, lean_i, rng.uniform(*lengths), thick, tag)
        thick = max(1.0, thick * 0.86)
    if forks > 0:
        for s in (-1, 1):
            grow(p, rng, pos, heading_i + s * rng.uniform(28, 50), max(0.0, lean_i - 22.5), thick * 0.8, 2,
                 (lengths[0] * 0.85, lengths[1] * 0.85), forks - 1, tips)
    else:
        tips.append((end, p.part, thick))


def tuft(p, T, size, v, lean_out=True):
    """A rosette of leaves at a branch tip T (in the current part): one picture from above, two from the side."""
    rot = ("z", -22.5, T) if lean_out else None
    p.pic(rb.add(T, (0.0, 0.5 * size / 6, 0.0)), (1, 0, 0), (0, 0, -1), size, size, f"tuft{v}", f"tuft{v}", rot, "leaf")
    for a in ((1, 0, 0), (0, 0, 1)):
        p.pic(rb.add(T, (0.0, size * 4 / 6 / 2 - 0.2, 0.0)), a, (0, 1, 0), size, size * 4 / 6, f"tuft{v}_side",
              f"tuft{v}_side", rot, "leaf")


def bunch(p, rng, T, n):
    """A bouquet of n flowers at a branch tip T (in the current part), facing out and up, and two or three bunches of
    buds among them."""
    picks = [BUNCH[0], BUNCH[1], BUNCH[2]] + rng.sample(BUNCH[3:], len(BUNCH) - 3)
    for i, (f, up, turn) in enumerate(picks[:n]):
        out = rb.turn(f, turn[0], turn[1]) if turn else f
        lift = 1.3 if out[1] > 0.9 else 0.8 if out[1] > 0.6 else 0.3 if out[1] > 0.3 else -0.3
        B = rb.add(T, (0.5 * out[0] + rng.uniform(-0.25, 0.25), lift + rng.uniform(-0.2, 0.2),
                       0.5 * out[2] + rng.uniform(-0.25, 0.25)))
        v = rng.randrange(3)
        p.bloom(B, f, up, (turn[0], turn[1], B) if turn else None, f"flower{v}", f"flower{v}_back", "flower_side",
                A_SPAN, A_DEPTH)
    for i in range(rng.randint(2, 3)):
        B = rb.add(T, (rng.uniform(-0.6, 0.6), 0.4, rng.uniform(-0.6, 0.6)))
        turn = rng.choice((("z", -22.5), ("z", 22.5), ("x", -22.5), ("x", 22.5)))
        p.spindle(B, (0, 1, 0), (1, 0, 0), (turn[0], turn[1], B), "buds", 3.5, 2.0, "bud")


def impala(seed, size, stage):
    """The impala lily from the user's photo: a pale tuber knob, a slender sinuous stem forking into upturned branches;
    leaf tufts, red buds, bouquets of flowers or V pods at the tips by its stage; fallen flowers under it."""
    p = Plant(KITS["impala"], seed)
    rng = p.rng
    k = {"grown": 1.0, "young": 0.6, "seedling": 0.35}[size]
    p.part = 0.0
    j = [rng.uniform(0.85, 1.15) for _ in range(6)]
    p.box((-2.6 * k * j[0], -1.2, -2.2 * k * j[1]), (2.6 * k * j[0], 1.5 * k, 2.2 * k * j[1]), "root", "knob",
          ("y", 22.5, (0.0, 0.0, 0.0)))
    if size != "seedling":
        p.box((0.4 * k, -1.0, -2.8 * k * j[2]), (3.6 * k * j[3], 1.0 * k, 0.2), "root", "knob", ("y", -45.0, (2.0 * k, 0.0, -1.3 * k)))
        p.box((-3.4 * k * j[4], -1.0, 0.0), (-0.6 * k, 0.8 * k, 2.8 * k * j[5]), "root", "knob")
    tips = []
    top = (0.0, 1.2 * k, 0.0)
    heading = rng.uniform(0, 360)
    if size == "seedling":
        pos, end = limb(p, top, heading, 0.0, 4.0, 1.2, "trunk")
        tuft(p, end, 4.0, 0, lean_out=False)
        return p
    if size == "young":
        pos = top
        for i in range(2):
            pos, end = limb(p, pos, heading + rng.uniform(-30, 30), rng.choice((0.0, 22.5)), 3.0, 1.8 - 0.3 * i, "trunk")
        for i in range(rng.randint(2, 3)):
            grow(p, rng, pos, heading + i * 130 + rng.uniform(-20, 20), 45.0, 1.3, 1, (2.8, 3.4), 0, tips)
        for i, (T, part, thick) in enumerate(tips):
            p.part = part
            tuft(p, T, 5.0, i % 2)
        return p
    # grown: one or two stems from the knob, each sinuous to the split, then branches forking once
    stems = 1 if rng.random() < 0.6 else 2
    for s in range(stems):
        pos = top if stems == 1 else rb.add(top, rb.mul(rb.heading(heading + s * 180), 0.9))
        lean = 0.0 if stems == 1 else 22.5
        h = heading + s * 180
        thick = 2.8 if stems == 1 else 2.3            # swollen at its foot, tapering
        for i in range(3):
            pos, end = limb(p, pos, h + rng.uniform(-12, 12), lean if i == 0 else (0.0 if i == 1 else 22.5),
                            rng.uniform(3.0, 3.8), thick, "trunk")
            thick *= 0.86
        n = (rng.randint(3, 4) if stems == 1 else 2)
        for b in range(n):
            bh = h + (b * 360 / n if stems == 1 else (b - 0.5) * 80) + rng.uniform(-20, 20)
            grow(p, rng, pos, bh, rng.choice((45.0, 45.0, 67.5)), 1.7, 2, (4.0, 5.2), 1, tips)
    fallen_at = []
    for i, (T, part, thick) in enumerate(tips):
        p.part = part
        if stage == "leafy":
            tuft(p, T, 6.0, i % 2)
        elif stage == "buds":
            for _ in range(rng.randint(2, 3)):
                B = rb.add(T, (rng.uniform(-0.6, 0.6), 0.3, rng.uniform(-0.6, 0.6)))
                turn = rng.choice((("z", -22.5), ("z", 22.5), ("x", -22.5), ("x", 22.5), ("z", -45.0)))
                p.spindle(B, (0, 1, 0), (1, 0, 0), (turn[0], turn[1], B), "buds", 3.5, 2.0, "bud")
            if i % 2 == 0:
                tuft(p, rb.add(T, (-0.8, -0.8, 0.0)), 4.5, i % 2)
        elif stage == "flowering":
            bunch(p, rng, T, rng.randint(5, 7))
            if i % 3 == 0:
                tuft(p, rb.add(T, (-1.2, -1.2, 0.0)), 4.0, i % 2)
            fallen_at.append(p.where(T))
        else:
            if i % 5 != 2:
                tip = rb.add(T, (0.3, 0.0, 0.0))
                for sgn in (1, -1):                   # a pair of slender pods hanging in a V
                    d = unit((0.55, rng.uniform(-0.75, -0.45), sgn * rng.uniform(0.45, 0.65)))
                    p.rod(tip, d, rng.uniform(5.5, 7.0), 0.6, "pod", "pod")
            if i % 3 != 1:
                tuft(p, rb.add(T, (-0.5, -0.5, 0.0)), 4.5, i % 2)
    if stage == "flowering":                   # the spent flowers it has dropped, under its crown
        p.part = 0.0
        for i in range(rng.randint(5, 8)):
            under = rng.choice(fallen_at)
            ang = rng.uniform(0, 2 * math.pi)
            r = rng.uniform(0.0, 3.0)
            c = (under[0] * 0.8 + r * math.cos(ang), 0.08 + 0.01 * i, under[2] * 0.8 + r * math.sin(ang))
            turn = rng.choice((0.0, 22.5, -22.5, 45.0, -45.0))
            p.pic(c, (1, 0, 0), (0, 0, -1), 3.0, 2.0, "fallen", None, ("y", turn, c) if turn else None, "fallen")
    return p


KITS = {}
MAKE = {"river": river, "impala": impala}


def kits():
    if not KITS:
        KITS["river"] = river_kit()
        KITS["impala"] = impala_kit()
    return KITS


def counts():
    kits()
    for kind, make in MAKE.items():
        print(f"{kind}: sheet {KITS[kind].sheet.w} x {KITS[kind].sheet.h}")
        for size in SIZES[kind]:
            for n, seed in enumerate(SEEDS):
                for stage in (STAGES[kind] if size == "grown" else ["leafy"]):
                    st = make(seed, size, stage).stats()
                    print(f"  {size} {'ABC'[n]} {stage:9} {st['tall']:.2f} tall, {max(st['wide'], st['deep']):.2f} across,"
                          f" {st['faces']:3} faces, {st['parts']:2} parts, {st['perches']:2} perches,"
                          f" fits {st['fits']}, own block {st['own']}  {st['by']}")


def swatch(out):
    """Both sheets side by side, eight times, on grey, to look at the paint."""
    kits()
    sheets = [KITS[k].image() for k in ("river", "impala")]
    z = 8
    w = sum(s.size[0] for s in sheets) * z + 3 * 16
    h = max(s.size[1] for s in sheets) * z + 32
    img = Image.new("RGBA", (w, h), (118, 122, 112, 255))
    x = 16
    for s in sheets:
        big = s.resize((s.size[0] * z, s.size[1] * z), Image.NEAREST)
        shown = Image.new("RGBA", big.size, (0, 0, 0, 0))
        shown.paste(big, (0, 0))
        alpha = big.split()[3].point(lambda v: 255 if v else 0)
        img.paste(big, (x, 16), alpha)
        x += big.size[0] + 16
    img.save(out)
    print("wrote", out)


def main():
    if len(sys.argv) > 1 and sys.argv[1] == "counts":
        counts()
        return
    if len(sys.argv) > 2 and sys.argv[1] == "swatch":
        swatch(sys.argv[2])
        return
    kits()
    plants = {}
    for kind, make in MAKE.items():
        plants[kind] = {}
        for size in SIZES[kind]:
            stages = STAGES[kind] if size == "grown" else ["leafy"]
            plants[kind][size] = [{stage: make(s, size, stage).pack() for stage in stages} for s in SEEDS]
    bush = rb.grown(rb.SEEDS[0]).pack(["ripe"])
    data = {
        "stages": STAGES, "sizes": SIZES, "budget": BUDGET, "default": DEFAULT, "plants": plants,
        "sheets": {k: kit.url() for k, kit in KITS.items()},
        "raisin": {"els": bush["els"], "sheet": bush["sheet"], "url": bush["sheets"]["ripe"], "stats": bush["stats"]},
        "impala": {"look": rb.look("impala_female"), "clips": rb.pose("idle")},
    }
    viewer_page.build("savanna_lilies.template.html", data, OUT)


if __name__ == "__main__":
    main()
