"""The rocky steppe's two new looks as the user approved them (2026-12-17, "that look amazing"), painted from our own pictures: the pale silver
turf and the wine-red grass. Used by scenes.py beside this and ../steppe_land/pictures.py."""
from pathlib import Path

from PIL import Image

OURS = Path(__file__).resolve().parents[3] / "savanna/src/main/resources/assets/antcolonies/textures/block"


def hash2(x, z, salt):
    n = (x * 374761393 + z * 668265263 + salt * 1442695041) & 0xFFFFFFFF
    n = ((n ^ n >> 13) * 1274126177) & 0xFFFFFFFF
    return (n ^ n >> 16) / 4294967295


def turf(side):
    """The gold turf's own weave in a pale silver straw; side: top or side."""
    im = Image.open(OURS / ("straw_turf_%s.png" % side)).convert("RGBA")
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if r - b > 70 or side == "top":  # (the straw, not the soil under it)
                t = (r * .5 + g * .5 - 161) * .9
                px[x, y] = tuple(max(0, min(255, round(c + t))) for c in (196, 186, 152)) + (a,)
            else:  # (its soil the steppe's own gravelly tan, so no dark lines run along the slopes)
                t = (r + g + b) / 3 - 80
                px[x, y] = tuple(max(0, min(255, round(c + t * .8))) for c in (158, 133, 100)) + (a,)
    return im


def wine(n):
    """Red oat grass: the plains' own blades, gold at the foot and wine red above, each blade its own red; n: which of the four."""
    im = Image.open(OURS / ("dry_grass_dry%s.png" % ("_%d" % n if n else ""))).convert("RGBA")
    px = im.load()
    for x in range(16):
        for y in range(16):
            r, g, b, a = px[x, y]
            if a:
                t, tone = (15 - y) / 15, ((r + g + b) / 3 - 125) * .46 + (hash2(x, n, 3) - .5) * 26
                mix = min(1, max(0, (t - .08) / .42))
                tip = (160, 84, 64) if t > .72 and hash2(x, y, n) > .62 else (112, 42, 48)
                px[x, y] = tuple(max(0, min(255, round(p + (q - p) * mix + tone))) for p, q in zip((178, 138, 78), tip)) + (a,)
    return im
