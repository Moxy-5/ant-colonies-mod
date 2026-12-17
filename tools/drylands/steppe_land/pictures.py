"""The pictures of the page "Walk one whole steppe" (build.js beside this): python tools/drylands/steppe_land/pictures.py
Writes tiles.png (the ground's own tiles, after Neon's 32 on the page) and plants.json. Minecraft's own stones and grass are look-alikes
painted here from their measured colour, never Minecraft's pictures."""
import sys
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]))
from drylands.highland import plants  # noqa: E402
from drylands.steppe_look import painted  # noqa: E402

rnd = painted.hash2


def like(mean, spread, salt, wide=2):
    """A look-alike: streaks so many pixels wide and a fine grain round one colour."""
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            t = ((rnd((x + y % 2) // wide % 8, y, salt) - .5) * 2.6 + (rnd(x, y, salt + 1) - .5) * 1.6) * spread
            im.putpixel((x, y), tuple(max(0, min(255, round(c + t))) for c in mean) + (255,))
    return im


def grown(top, soil, salt):
    """A grass block's side: its soil with the grass hanging over."""
    im = like(soil, 9, salt)
    for x in range(16):
        for y in range(2 + int(rnd(x, 1, salt) * 3)):
            im.putpixel((x, y), top.getpixel((x, y)))
    return im


def ours(name):
    return Image.open(painted.OURS / (name + ".png")).convert("RGBA").crop((0, 0, 16, 16))


green, lush = like((122, 140, 70), 9, 11), like((146, 148, 78), 9, 12)
TILES = [painted.turf("top"), painted.turf("side"), like((136, 136, 136), 8, 21, 3), like((108, 109, 102), 7, 22, 3),
         green, grown(green, (134, 96, 67), 13), lush, grown(lush, (134, 96, 67), 14),
         ours("red_earth"), ours("red_earth_pebble"), ours("hardpan_flat"), ours("hardpan_cracked"),
         like((216, 203, 155), 5, 31), like((142, 106, 80), 5, 32, 3), like((224, 221, 212), 6, 33), like((90, 112, 48), 10, 34),
         like((127, 127, 127), 15, 35, 3), like((201, 178, 140), 6, 36, 4)]
NAMES = ["dry_grass_dry", "dry_grass_dry_1", "dry_grass_dry_2", "dry_grass_green_1", "dry_grass_green_2", "savanna_aloe_flowering_f0", "savanna_aloe_flowering_f2",
         "savanna_aloe_flowering_f4", "sansevieria_grown_f0", "sansevieria_grown_f2", "kopje_berry_shrub_fruiting", "kopje_berry_shrub_leafy",
         "resurrection_bush_dry", "kopje_rain_lily_blooming", "silver_bushman_grass_short_0", "silver_bushman_grass_tall_0", "silver_bushman_grass_tall_1"]

sheet = Image.new("RGBA", (16 * len(TILES), 16))
for n, tile in enumerate(TILES):
    sheet.paste(tile, (n * 16, 0))
sheet.save(HERE / "tiles.png")
plants.pack(NAMES, HERE / "plants.json", {"wine_grass_%d" % n: painted.wine(n) for n in range(4)})
