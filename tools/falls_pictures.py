"""The falls' pictures Neon's exporter left out (highland plan, step 6 rebuilt): the two splash drops, the froth at the lip and the light streaks
down the falling water, painted pixel for pixel by the formulas of Neon's page (references/rocky_steppe/rocky_steppe_river_studio.html on
neon/studio: buildAtlas and buildWaterfallTex). The streaks are that page's falling-water picture with only its light columns kept, so they can lie
over Minecraft's own water.

    python tools/falls_pictures.py        writes the four into the savanna mod's particle textures
"""
import math
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies', 'textures', 'particle')
M = 1 << 32


def int32(n):
    n = int(n) % M
    return n - M if n >= 1 << 31 else n


def hash2(x, y, s):
    """The page's hash, with JavaScript's own rounding (its multiply is done in doubles)."""
    n = int32(x * 374761393) + int32(y * 668265263) + int32(s * 1442695041)
    a = int32(n)
    n = float(int32(a ^ ((a % M) >> 13))) * 1274126177.0
    b = int32(n)
    return ((b ^ ((b % M) >> 16)) % M) / 4294967295


def px(r, g, b, a=255):
    return tuple(max(0, min(255, int(math.floor(v + 0.5)))) for v in (r, g, b, a))


def noise(base, spread, seed, alpha):
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            k = ((hash2(x, y, seed) - 0.5) * 0.75 + (hash2(x, y, seed + 99) - 0.5) * 0.42) * spread
            img.putpixel((x, y), px(base[0] + k, base[1] + k * 0.96, base[2] + k * 0.92, alpha))
    return img


def lip():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(5, 12):
        for x in range(1, 15):
            n, dy = hash2(x, y, 73), abs(y - 8) / 3.2
            if n > 0.35 + dy * 0.48:
                img.putpixel((x, y), px(252 if n > 0.72 else 220, 246, 252, (1 - dy * 0.65) * 205))
    return img


def streaks():
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            col = hash2(x, 0, 503)
            band = math.sin(y / 16 * math.pi * 2 + col * 6.28)
            if col > 0.60 and band > 0.05:
                froth = 34 if col > 0.76 and band > 0.40 else 0
                img.putpixel((x, y), px(78 + 42 + froth, 178 + 42 * 0.9 + froth, 192 + 42 * 0.85 + froth, 228 if froth else 196))
    return img


if __name__ == '__main__':
    for name, img in (('cascade_droplet_white', noise((238, 250, 253), 14, 61, 240)), ('cascade_droplet_water', noise((92, 206, 218), 18, 67, 230)),
                      ('cascade_lip', lip()), ('cascade_streak', streaks())):
        img.save(os.path.join(OUT, name + '.png'))
        print(name, sum(1 for p in img.getdata() if p[3]), 'pixels')
