"""
The king baboon spider's burrow (the hunt plan's part A, docs/plans/spider-hunt.md; 2026-12-03): its textures, painted
here so the preview (tools/spider_burrow_preview.py) and the game's blocks draw the same pixels.

  silk_side     the silk round the mouth on a block beside it: threads running out from the mouth's rim (the hole
                beyond the texture's top edge), thick by the rim, thinning out and fading by half a block
  silk_corner   the same on a block at the mouth's corner (the hole beyond the texture's top left corner)
  silk_rim      the ring of earth round the opening in the mouth's own block, matted with silk
  silk_wall     the shaft's top block's walls: earth under a silk lining, heavy at the rim, thinning down the wall

Real king baboons line their burrow's mouth with silk and lay a few threads out round it (my picks, the sizes and the
look: animals are fun first). The mouth's opening is 8 pixels across with its corners stepped in a pixel (a real
burrow's mouth is a little wider than the spider's body, its legs bracing on the walls; 12 pixels read as a pit wider
than the spider), so the silk anchors on that ring.

    python tools/spider_burrow_blocks.py          writes the textures into the savanna mod
"""
from __future__ import annotations

import math
import random
from pathlib import Path

from PIL import Image

import mod_paths

ASSETS = Path(mod_paths.assets('savanna'))
TEX = ASSETS / 'textures/block'

SILK = (233, 229, 218)          # fresh silk, a dusty white
SILK_DIRTY = (196, 184, 160)    # silk with dust stuck in it
GRIT = (138, 106, 74)           # specks of earth caught in the silk
OPEN = 4                        # the ring of earth round the opening (pixels): the opening is 16 - 2 x OPEN across
STEP = 1                        # the opening's corner steps (pixels)


def _put(img, x, y, rgb, a):
    """Lays silk over a pixel: the stronger of what is there and this."""
    if not (0 <= x < 16 and 0 <= y < 16) or a <= 0:
        return
    r, g, b, a0 = img.getpixel((x, y))
    a = min(255, int(a))
    if a > a0:
        img.putpixel((x, y), (*rgb, a))


def _thread(img, x0, y0, ang, length, a0, rnd):
    """A thread from (x0, y0) out at an angle (radians), fading to nothing over its length, a pixel at a time."""
    x, y = x0 + 0.5, y0 + 0.5
    dx, dy = math.cos(ang), math.sin(ang)
    n = int(length * 2)
    for i in range(n + 1):
        u = i / max(1, n)
        px, py = int(x + dx * i / 2), int(y + dy * i / 2)
        a = a0 * (1.0 - u) ** 1.3
        rgb = SILK if rnd.random() > 0.25 else SILK_DIRTY
        _put(img, px, py, rgb, a)


def silk_side(seed=7):
    """A few threads out from the rim along the top edge (the mouth beyond it), fading out by about half a block."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for k in range(5):
        x0 = 2 + k * 3 + rnd.uniform(-0.8, 0.8)
        fan = (x0 - 8.0) / 8.0 * 0.6
        ang = math.pi / 2 - fan + rnd.uniform(-0.2, 0.2)
        _thread(img, int(x0), 0, ang, rnd.uniform(4.0, 8.0), rnd.uniform(110, 150), rnd)
    for _ in range(2):
        _put(img, rnd.randint(2, 13), rnd.randint(0, 3), GRIT, 160)
    return img


def silk_corner(seed=11):
    """Two or three threads out from the mouth's corner beyond the top left."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for k in range(3):
        ang = math.pi / 4 + (k - 1) * 0.35 + rnd.uniform(-0.1, 0.1)
        _thread(img, 0, 0, ang, rnd.uniform(4.0, 7.0), rnd.uniform(100, 140), rnd)
    return img


def opening(x, y):
    """Whether a pixel of the mouth's block is in its opening (12 across, 2-pixel steps at its corners)."""
    lo, hi = OPEN, 15 - OPEN
    if not (lo <= x <= hi and lo <= y <= hi):
        return False
    cx = min(x - lo, hi - x)
    cy = min(y - lo, hi - y)
    return not (cx < STEP and cy < STEP)


def silk_rim(seed=3):
    """The ring of earth round the opening: silk matted over its inner edge (thinning out over 2 pixels), threads from
    there out across the ring, grit caught in it; the opening itself left clear."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for x in range(16):
        for y in range(16):
            if opening(x, y):
                continue
            # how far from the opening (pixels, 0 at its edge)
            d = min(abs(x - i) + abs(y - j) for i in range(16) for j in range(16) if opening(i, j)) - 1
            if d < 2 and rnd.random() > 0.15 * d:
                _put(img, x, y, SILK if rnd.random() > 0.35 else SILK_DIRTY, (190 - 60 * d) * (0.8 + 0.2 * rnd.random()))
    for k in range(10):
        ang = k * 2 * math.pi / 10 + rnd.uniform(-0.2, 0.2)
        x0, y0 = 7.5 + 4.6 * math.cos(ang), 7.5 + 4.6 * math.sin(ang)
        _thread(img, int(x0), int(y0), ang, rnd.uniform(3.0, 5.5), rnd.uniform(110, 150), rnd)
    for _ in range(4):
        x, y = rnd.randint(0, 15), rnd.randint(0, 15)
        if not opening(x, y):
            _put(img, x, y, GRIT, 200)
    return img


def silk_wall(seed=5):
    """A wall of the shaft's top block: the silk lining over the earth, heavy at the rim (top), thinning down it."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        base = 235 * (1.0 - y / 18.0) ** 1.6
        for x in range(16):
            if rnd.random() < 0.12 + y * 0.03:
                continue
            _put(img, x, y, SILK if rnd.random() > 0.35 else SILK_DIRTY, base * (0.75 + 0.25 * rnd.random()))
    # long threads down the wall
    for k in range(4):
        x = 2 + k * 4 + rnd.randint(-1, 1)
        for y in range(rnd.randint(9, 15)):
            _put(img, x, y, SILK, 190 - 10 * y)
    for _ in range(6):
        _put(img, rnd.randint(0, 15), rnd.randint(0, 11), GRIT, 220)
    return img


TEXTURES = {'spider_silk_side': silk_side, 'spider_silk_corner': silk_corner, 'spider_silk_rim': silk_rim,
            'spider_silk_wall': silk_wall}


def main():
    TEX.mkdir(parents=True, exist_ok=True)
    for name, fn in TEXTURES.items():
        fn().save(TEX / f'{name}.png')
        print('wrote', TEX / f'{name}.png')


if __name__ == '__main__':
    main()
