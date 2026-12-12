"""The drylands' look, part 1: the paint (the user, 2026-12-12: "build all the new blocks and I'll look over them in
the viewer"). Looks only: nothing here is in the game yet.

Every texture is 16 pixels to a block, as the game's are, painted by rule from a seed so it comes out the same each
run. The colours are Astra's daylight targets (docs/projects/termites-2/Ground.md on codex/astra-colonies):
golden turf #CCB060, worn ochre #B68B50, red earth #AE5838, damp earth #80452F, seed heads #E7CD91, shoots #849343.
"""
import base64
import io
import math
import os
import random
import zipfile

from PIL import Image

JAR = os.path.expanduser("~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar")

TURF = (204, 176, 96)
OCHRE = (182, 139, 80)
RED = (174, 88, 56)
DAMP = (128, 69, 47)
SEED = (231, 205, 145)
SHOOT = (132, 147, 67)
GOLD = (198, 142, 58)      # the gold turf of Astra's picture (ground-seasons.png), on average
WOOD_TINT = (191, 183, 85)  # Minecraft's own savanna grass colour: the woodland floor as it is today
GRASS_TINT = GOLD          # the dry savanna's grass colour, were it only a biome colour on Minecraft's grass block


def rng(seed):
    return random.Random(seed)


def mul(c, k):
    return tuple(max(0, min(255, round(v * k))) for v in c[:3])


def mix(a, b, t):
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))


def uri(img):
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()


_jar = []


def vanilla(name):
    """One of Minecraft's own block textures (its first 16 x 16 frame), from the game's jar on this PC."""
    if not _jar:
        _jar.append(zipfile.ZipFile(JAR))
    img = Image.open(io.BytesIO(_jar[0].read("assets/minecraft/textures/block/%s.png" % name))).convert("RGBA")
    return img.crop((0, 0, 16, 16))


def tinted(img, tint):
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            px[x, y] = (r * tint[0] // 255, g * tint[1] // 255, b * tint[2] // 255, a)
    return out


def ground(base, seed, spread=0.09, grains=(), size=16):
    """Minecraft-like soil: every pixel one of five tones of the base, loosely clumped, then a few grains.
    grains: [(colour, how many, blob)] with blob 1 (a pixel) or 2 (a pixel and a neighbour). Tiles."""
    r = rng(seed)
    coarse = [[r.random() for _ in range(4)] for _ in range(4)]

    def low(x, y):
        fx, fy = x / 4, y / 4
        x0, y0 = int(fx) % 4, int(fy) % 4
        x1, y1 = (x0 + 1) % 4, (y0 + 1) % 4
        tx, ty = fx - int(fx), fy - int(fy)
        a = coarse[y0][x0] * (1 - tx) + coarse[y0][x1] * tx
        b = coarse[y1][x0] * (1 - tx) + coarse[y1][x1] * tx
        return a * (1 - ty) + b * ty

    img = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            v = 0.5 * low(x, y) + 0.5 * r.random()
            step = max(-2, min(2, round((v - 0.5) * 6)))
            img.putpixel((x, y), mul(base, 1 + spread * step / 2) + (255,))
    for colour, n, blob in grains:
        for _ in range(n):
            x, y = r.randrange(size), r.randrange(size)
            img.putpixel((x, y), colour + (255,))
            if blob > 1:
                dx, dy = r.choice(((1, 0), (0, 1), (-1, 0), (0, -1)))
                img.putpixel(((x + dx) % size, (y + dy) % size), mul(colour, r.choice((0.9, 1.08))) + (255,))
    return img


def patchwork(tones, seed, clump=0.3):
    """A ground as Astra's picture paints it: every pixel its own flat colour picked from a list [(colour, share)],
    a pixel now and then taking its neighbour's, so the top is a patchwork with no strokes or blotches."""
    r = rng(seed)
    colours, shares = [c for c, _ in tones], [w for _, w in tones]
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            if (x or y) and r.random() < clump:
                c = img.getpixel((x - 1, y))[:3] if x and (not y or r.random() < 0.5) else img.getpixel((x, y - 1))[:3]
            else:
                c = r.choices(colours, shares)[0]
            img.putpixel((x, y), c + (255,))
    return img


GOLD_TONES = (((188, 132, 54), 16), ((204, 146, 58), 16), ((222, 162, 64), 14), ((238, 182, 74), 9),   # the picture's
              ((172, 120, 50), 12), ((152, 106, 46), 9), ((132, 92, 42), 4),                           # turf, measured
              ((166, 140, 56), 7), ((132, 114, 48), 1), ((210, 130, 52), 5), ((248, 202, 96), 3))      # and more colour
RED_TONES = (((186, 92, 48), 28), ((202, 101, 52), 26), ((167, 82, 45), 20), ((220, 114, 58), 16),
             ((140, 66, 40), 6), ((236, 132, 66), 3))


def gold_top(seed=14):
    """The gold turf's top, from Astra's picture and with more colour: gold, ochre and thatch brown pixel by pixel,
    with olive gold, warm orange and pale straw among them."""
    return patchwork(GOLD_TONES, seed)


def turf_side(top, soil, seed=12):
    """A turf block's side: the soil with the turf hanging over its top edge, ragged."""
    img = soil.copy()
    r = rng(seed)
    for x in range(16):
        depth = 2 + r.choice((0, 1, 1, 2, 3))
        for y in range(depth):
            c = top.getpixel((x, y))
            img.putpixel((x, y), mul(c, 0.86 if y == depth - 1 else 1.0) + (255,))
    return img


def fringe(top, seed, corner=False):
    """A ragged edge of one ground lying over the next: see-through but for fingers reaching in from the north edge
    (corner: from the north-west corner only). Laid on the lower-ranked ground's top, turned to the side it meets."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    r = rng(seed)
    if corner:
        for y in range(6):
            for x in range(6):
                if math.hypot(x, y) < 3.2 + r.random() * 2.2:
                    img.putpixel((x, y), top.getpixel((x, y)))
        return img
    depth, d = [], r.uniform(3, 6)
    for x in range(16):
        d = max(1.5, min(8.5, d + r.uniform(-1.6, 1.6)))
        depth.append(d + (r.uniform(2, 4) if r.random() < 0.16 else 0))
    for x in range(16):
        for y in range(16):
            if y < depth[x] or (y < depth[x] + 3 and r.random() < 0.14):
                img.putpixel((x, y), top.getpixel((x, y)))
    return img


def leaves(tones, seed, holes=0.14, clump=0.5):
    """A dense leaf block: tones [(colour, weight)], see-through holes in loose clumps."""
    r = rng(seed)
    coarse = [[r.random() for _ in range(4)] for _ in range(4)]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    bag = [c for c, w in tones for _ in range(w)]
    for y in range(16):
        for x in range(16):
            v = clump * coarse[y // 4][x // 4] + (1 - clump) * r.random()
            if v < holes:
                continue
            img.putpixel((x, y), r.choice(bag) + (255,))
    return img


def mopane_leaves(seed, greens, pairs=24):
    """Mopane leaves: each leaf two leaflets spread like a butterfly's wings, on a short dark stalk. Open: sky shows."""
    r = rng(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    wing = ((1, 0), (2, -1), (1, -1), (2, -2), (3, -2))
    for _ in range(pairs):
        x, y = r.randrange(16), r.randrange(16)
        c = r.choice(greens)
        flip = r.choice((1, -1))
        for dx, dy in wing:
            for s in (1, -1):
                k = 1.0 if (dx + dy) % 2 == 0 else 0.86
                img.putpixel(((x + s * dx) % 16, (y + flip * dy) % 16), mul(c, k if s > 0 else k * 0.92) + (255,))
        img.putpixel((x % 16, (y + flip) % 16), (70, 52, 36, 255))
    for y in range(16):                                  # leaves further in, in shadow: the crown reads as a mass
        for x in range(16):
            if img.getpixel((x, y))[3] == 0 and r.random() < 0.55:
                img.putpixel((x, y), mul(greens[1], r.choice((0.55, 0.62, 0.7))) + (255,))
    return img


def tuft_leaves(seed, greens, n=9):
    """Sparse leaf tufts at twig tips (the corkwood's): little three-leaved sprigs, most of the block sky."""
    r = rng(seed)
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for _ in range(n):
        x, y = r.randrange(16), r.randrange(16)
        c = r.choice(greens)
        for dx, dy in ((0, 0), (-1, -1), (1, -1), (0, -1), (0, -2)):
            if r.random() < 0.85:
                img.putpixel(((x + dx) % 16, (y + dy) % 16), mul(c, r.choice((0.85, 1.0, 1.1))) + (255,))
        img.putpixel((x, (y + 1) % 16), (120, 92, 60, 255))
    return img


def shepherd_bark(seed=31):
    """The shepherd's tree's trunk: warm ivory, faintly streaked down its length, a few muted grey scars."""
    r = rng(seed)
    base = (226, 214, 190)
    img = Image.new("RGBA", (16, 16))
    col = [r.choice((0.96, 0.98, 1.0, 1.0, 1.02, 1.04)) for _ in range(16)]
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), mul(base, col[x] * r.choice((0.97, 1.0, 1.0, 1.02))) + (255,))
    for _ in range(4):                                   # a scar: a short flat lens, grey, darker in its middle
        x, y, w = r.randrange(16), r.randrange(16), r.choice((3, 4, 5))
        for i in range(w):
            img.putpixel(((x + i) % 16, y), (182, 176, 162, 255))
        img.putpixel(((x + w // 2) % 16, y), (150, 144, 132, 255))
        img.putpixel(((x + w // 2) % 16, (y + 1) % 16), (204, 196, 178, 255))
    for _ in range(7):
        img.putpixel((r.randrange(16), r.randrange(16)), (198, 188, 168, 255))
    return img


def fissured_bark(seed, base, deep, ridge):
    """Rough dark bark split into long ridges (the mopane's)."""
    r = rng(seed)
    img = ground(base, seed, 0.08)
    for x in range(16):
        if r.random() < 0.45:
            y, ln = r.randrange(16), r.randrange(4, 12)
            for i in range(ln):
                img.putpixel((x, (y + i) % 16), mul(deep, r.choice((0.92, 1.0, 1.08))) + (255,))
        elif r.random() < 0.4:
            y, ln = r.randrange(16), r.randrange(3, 8)
            for i in range(ln):
                img.putpixel((x, (y + i) % 16), mul(ridge, r.choice((0.95, 1.0, 1.05))) + (255,))
    return img


def cork_bark(seed=41):
    """The corkwood's trunk: tan papery bark in thin flakes curling up at their lower edge (a pale lip over a dark
    shadow), with a few windows of the yellow-green underbark where a flake has come away."""
    r = rng(seed)
    img = ground((192, 154, 106), seed, 0.07)
    for _ in range(4):                                   # windows of underbark
        x0, y0, w, h = r.randrange(16), r.randrange(16), r.choice((2, 3)), r.choice((2, 3))
        for dy in range(h):
            for dx in range(w):
                img.putpixel(((x0 + dx) % 16, (y0 + dy) % 16), mul((150, 150, 96), r.choice((0.92, 1.0, 1.06))) + (255,))
    for _ in range(9):                                   # flake lips: pale over dark
        x0, y0, w = r.randrange(16), r.randrange(16), r.choice((3, 4, 5, 6))
        for dx in range(w):
            img.putpixel(((x0 + dx) % 16, y0), mul((226, 198, 152), r.choice((0.96, 1.0))) + (255,))
            img.putpixel(((x0 + dx) % 16, (y0 + 1) % 16), mul((132, 96, 62), r.choice((0.92, 1.0, 1.08))) + (255,))
    return img


def line(cells, x0, y0, x1, y1, colour):
    """A one-pixel line into a dict of cells {(x, y): colour}; returns its pixels in order."""
    n = max(1, int(max(abs(x1 - x0), abs(y1 - y0)) * 2))
    got = []
    for i in range(n + 1):
        p = (int(round(x0 + (x1 - x0) * i / n)), int(round(y0 + (y1 - y0) * i / n)))
        if not got or got[-1] != p:
            got.append(p)
        cells[p] = colour
    return got


def spray(img, box, seed, wood, thin, leaf=(), hook=None, tip=None, flower=None, lean=0.0, leafy=0.5, zig=30.0,
          fork=0.75, feather=False, stout=0.4):
    """A twig spray painted into box (x, y, w, h) of img, growing up from the middle of its bottom edge: a main twig
    in zigzags, side twigs at its nodes, leaflets beside the thin twigs, hooks at nodes, tips and flowers at ends.
    The same seed draws the same twigs, so a leafy sheet and a bare or flowering one line up."""
    x0, y0, w, h = box
    r = rng(seed)
    cells, twigs, tips, nodes = {}, [], [], []

    def grow(x, y, ang, length, depth):
        side = r.choice((-1, 1))
        left = length
        while left > 0.5:
            n = min(left, r.uniform(2.5, 4.5))
            a = math.radians(ang + side * zig * r.uniform(0.6, 1.1))
            side = -side
            x1, y1 = x + math.cos(a) * n, y + math.sin(a) * n
            c = (wood if depth == 0 else thin)[r.randrange(2)]
            for p in line(cells, x, y, x1, y1, c):
                twigs.append((p, depth, a))
                if depth == 0 and left > length * (1 - stout):
                    cells[(p[0] + 1, p[1])] = wood[1]
            x, y, left = x1, y1, left - n
            nodes.append((x, y, a, depth))
            if depth < 2 and left > 2 and r.random() < fork:
                grow(x, y, ang + side * r.uniform(38, 68), left * r.uniform(0.5, 0.85), depth + 1)
        tips.append((x, y))

    grow(w / 2, h - 1, -90 + lean, h * 0.94, 0)
    r2 = rng(seed + 7)                                   # leaves and trim from their own dice: twigs stay put
    extra = {}
    for (px, py), depth, a in twigs:
        if depth == 0 and r2.random() < 0.6:
            continue
        if leaf and r2.random() < leafy:
            for s in (1, -1):
                for k in ((1, 2) if feather else (1,)):
                    q = (px + int(round(math.cos(a + math.pi / 2) * s * k)), py + int(round(math.sin(a + math.pi / 2) * s * k)))
                    if q not in cells and r2.random() < 0.8:
                        extra[q] = leaf[r2.randrange(len(leaf))]
    if tip:
        for x, y in tips:
            for dx, dy in ((0, 0), (0, -1), (1, 0), (-1, 0)):
                if r2.random() < 0.7:
                    extra[(int(round(x)) + dx, int(round(y)) + dy)] = tip[r2.randrange(len(tip))]
    if hook:
        for x, y, a, depth in nodes:
            if r2.random() < 0.55:
                q = (int(round(x + math.cos(a + math.pi / 2) * 1.2)), int(round(y + math.sin(a + math.pi / 2) * 1.2)))
                extra[q] = hook
    if flower:
        for x, y, a, depth in nodes:
            if depth >= 1 and r2.random() < 0.5:
                for dx, dy in ((0, 0), (1, 0), (0, -1), (1, -1)):
                    extra[(int(round(x)) + dx, int(round(y)) + dy)] = flower[(dx + dy) % len(flower)]
    for src in (cells, extra):
        for (x, y), c in src.items():
            if 0 <= x < w and 0 <= y < h:
                img.putpixel((x0 + x, y0 + y), c + (255,))


def ground_set():
    """Every ground texture of the page, by key."""
    dirt = vanilla("dirt")
    t = {
        "red_earth": patchwork(RED_TONES, 21),
        "ochre_earth": ground(OCHRE, 22, 0.08, (((140, 102, 58), 7, 2), ((222, 194, 134), 5, 1), ((158, 96, 60), 4, 1))),
        "stony_earth": ground((168, 124, 84), 23, 0.08, (((132, 127, 120), 6, 2), ((164, 156, 144), 6, 2),
                                                            ((98, 94, 88), 5, 1), ((190, 182, 166), 3, 1))),
        "damp_earth": ground(DAMP, 24, 0.09, (((84, 42, 30), 8, 1), ((150, 86, 58), 5, 1))),
        "dusty_stone": ground((178, 160, 136), 25, 0.08, (((140, 124, 104), 9, 2), ((204, 190, 166), 7, 2),
                                                            ((186, 138, 104), 6, 1), ((112, 100, 88), 4, 1))),
        "dirt": dirt, "coarse_dirt": vanilla("coarse_dirt"), "red_sand": vanilla("red_sand"),
        "gravel": vanilla("gravel"), "stone": vanilla("stone"),
        "grass_tinted_top": tinted(vanilla("grass_block_top"), GRASS_TINT),
        "gold_turf_top": gold_top(),
        "wood_grass_top": tinted(vanilla("grass_block_top"), WOOD_TINT),
    }
    t["gold_turf_side"] = turf_side(t["gold_turf_top"], dirt, 15)
    wood = vanilla("grass_block_side")
    wood.alpha_composite(tinted(vanilla("grass_block_side_overlay"), WOOD_TINT))
    t["wood_grass_side"] = wood
    side = vanilla("grass_block_side")
    over = tinted(vanilla("grass_block_side_overlay"), GRASS_TINT)
    side.alpha_composite(over)
    t["grass_tinted_side"] = side
    for name, top in (("grass", "grass_tinted_top"), ("ochre", "ochre_earth"),
                      ("stony", "stony_earth"), ("gold", "gold_turf_top"), ("wood", "wood_grass_top")):
        for i in range(3):
            t["fringe_%s_%d" % (name, i)] = fringe(t[top], 50 + i * 7 + len(name))
        t["fringe_%s_c" % name] = fringe(t[top], 71 + len(name), corner=True)
    return t


def tree_set():
    olive = ((72, 86, 44), (58, 72, 38), (88, 102, 52), (48, 60, 34), (102, 114, 60))
    return {
        "shepherd_bark": shepherd_bark(),
        "shepherd_leaves": leaves([(olive[0], 5), (olive[1], 4), (olive[2], 3), (olive[3], 2), (olive[4], 1)], 32, 0.1),
        "shepherd_leaves_top": leaves([(olive[2], 5), (olive[4], 4), (olive[0], 3), ((120, 130, 68), 1)], 33, 0.08),
        "mopane_bark": fissured_bark(34, (96, 86, 78), (62, 55, 50), (124, 113, 102)),
        "mopane_leaves_olive": mopane_leaves(35, ((98, 118, 56), (84, 104, 48), (112, 128, 62))),
        "mopane_leaves_ochre": mopane_leaves(35, ((176, 142, 62), (196, 160, 70), (150, 124, 58))),
        "mopane_leaves_copper": mopane_leaves(35, ((176, 96, 48), (150, 74, 40), (198, 122, 56))),
        "cork_bark": cork_bark(),
        "cork_leaves": tuft_leaves(42, ((108, 132, 62), (128, 146, 70), (92, 118, 58))),
    }
