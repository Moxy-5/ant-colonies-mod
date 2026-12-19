"""The picture of a grotto's sunbeam ribbon (docs/plans/rocky-steppe.md, "The grotto's sunbeams"): white, its colour given
by the game (Neon's gold by day, warmer at dusk), only its see-through-ness painted. Neon's page draws each ribbon as a
flat quad with hard edges; in the game a soft one reads as light, so it fades out to both sides and at both ends (my pick):
full across its middle half, gone at its sides; in over its top tenth (where it comes out of the rock), out over its
last twelfth (where it meets the floor: light reaches the floor, as on Neon's page).

    python tools/sunbeam_texture.py      writes savanna/.../textures/particle/kopje_sunbeam.png
"""
import os
import sys

from PIL import Image

SIZE = 32
OUT = os.path.join(os.path.dirname(__file__), "..", "savanna", "src", "main", "resources", "assets", "antcolonies",
                   "textures", "particle", "kopje_sunbeam.png")


def smooth(a, b, t):
    k = min(1.0, max(0.0, (t - a) / (b - a)))
    return k * k * (3 - 2 * k)


def alpha(u, v):
    """u across 0 to 1, v down from its top 0 to 1."""
    side = abs(u - 0.5) * 2  # 0 in the middle, 1 at a side
    across = 1 - smooth(0.5, 1.0, side)
    along = smooth(0.0, 0.1, v) * (1 - smooth(0.92, 1.0, v))
    return across * along


def main():
    img = Image.new("RGBA", (SIZE, SIZE))
    for y in range(SIZE):
        for x in range(SIZE):
            a = alpha((x + 0.5) / SIZE, (y + 0.5) / SIZE)
            img.putpixel((x, y), (255, 255, 255, round(255 * a)))
    img.save(os.path.normpath(OUT))
    print("wrote", os.path.normpath(OUT))


if __name__ == "__main__":
    sys.exit(main())
