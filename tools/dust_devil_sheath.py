"""The picture on the dust devil's funnel (docs/plans/drylands-wind.md, part 4): the 16 by 16 swirl of Neon's approved
page, made by the page's own sum (references/deadwood_flats/neon_wind_effects.html, genVortexSheathTile). The pack's
textures/entity/dust_devil_sheath.png is another one, finer, for the model the game does not use.

    python tools/dust_devil_sheath.py      writes textures/particle/drylands_dust_sheath.png
"""
import math
from pathlib import Path

from PIL import Image

OUT = Path(__file__).resolve().parent.parent / "savanna/src/main/resources/assets/antcolonies/textures/particle/drylands_dust_sheath.png"


def mulberry32(a):
    def mul(x, y):
        return (x * y) & 0xFFFFFFFF

    def roll():
        nonlocal a
        a = (a + 0x6D2B79F5) & 0xFFFFFFFF
        t = mul(a ^ (a >> 15), 1 | a)
        t = ((t + mul(t ^ (t >> 7), 61 | t)) & 0xFFFFFFFF) ^ t
        return ((t ^ (t >> 14)) & 0xFFFFFFFF) / 4294967296
    return roll


def clamp(v, lo, hi):
    return max(lo, min(hi, v))


def sheath():
    roll, im = mulberry32(8842), Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            s1 = math.sin((x + y * 1.15) / 16 * math.pi * 4)
            s2 = math.cos((x * 2 - y * 0.7) / 16 * math.pi * 2)
            band = 0.55 + 0.30 * s1 + 0.15 * s2 + (roll() - 0.5) * 0.22
            alpha = clamp((band * 0.72 + 0.18) * (0.45 + 0.55 * math.sin((y + 0.5) / 16 * math.pi)) * 235, 0, 235)
            light = clamp(216 + s1 * 24 + (roll() - 0.5) * 22, 168, 255)
            if alpha > 36:
                im.putpixel((x, y), tuple(round(v) for v in (light, light * 0.97, light * 0.93, alpha)))
    return im


if __name__ == "__main__":
    sheath().save(OUT)
    print(OUT)
