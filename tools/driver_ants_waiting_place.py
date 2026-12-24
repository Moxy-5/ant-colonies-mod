"""The place where a driver ant queen waits while the others dig their first nest: the opening of the hole, loose soil by it, and the tree's trunk.
For the films of driver_ants_nest_films.py:  Part(..., props=setting())

    python tools/driver_ants_waiting_place.py sheet OUT.png [wide]      one picture with the scene of driver_ants_queen_guard.py (wide: from farther off, with the trunk)

Places are blocks from the queen's entity middle, x and z as on the stage. As DriverPlan and DriverSite have it: the hole's mouth, 2 blocks towards -x and 1
towards +z, is the last whole ground before the slope; the ground itself is open over the slope's first two blocks beyond it, and deeper down it has a roof.
The stage cannot cut its ground open: the hole is drawn flat on it, darker with every step down.
"""
import io
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image  # noqa: E402

import driver_ants as da  # noqa: E402
import driver_ants_digging as dg  # noqa: E402
import driver_ants_nest_films as nf  # noqa: E402

B, PX = nf.B, nf.B / 16
MOUTH = (-2, 1)
EDGE, END, NEAR, FAR = -2.5, -4.5, .5, 1.5          # the opening: x from EDGE down to END, z from NEAR to FAR
STEPS = (.66, .50, .37, .26, .17, .12, .09, .07)     # how light each step of a quarter block is
HEAP = (-3.25, 2.25)
TRUNK = (-8, 0)
SOIL = [(134, 98, 68)] * 5 + [(121, 86, 59)] * 4 + [(148, 109, 76)] * 3 + [(98, 69, 47)] * 2 + [(112, 92, 76)]       # dg.earth's
BARK = [(104, 97, 87), (92, 86, 77), (114, 107, 96), (82, 76, 68)]


class Still:
    """A thing that only lies there."""

    def __init__(self, label, cubes, png):
        self.prop = dg.Prop(label, {'a': ((0, 0, 0), cubes)}, png, 16, per=PX)

    def pose(self, t):
        return {}


def coat(seed, light=1.0, tones=SOIL, long=1):
    """16 x 16 pixels; long: how many pixels a streak runs down."""
    r, im = random.Random(seed), Image.new('RGB', (16, 16))
    for x in range(16):
        for y in range(16):
            c = r.choice(tones) if y % long == 0 else c
            im.putpixel((x, y), tuple(round(v * light) for v in c))
    b = io.BytesIO()
    im.save(b, 'PNG')
    return b.getvalue()


def box(x, y, z, w, h, d):
    """Its low corner and its size, in blocks from the queen's middle."""
    return (x * B, y * B, nf.at_queen(z)), (w * B, h * B, d * B)


def loose():
    """The soil that lies about, as (x, layer, z) of cubes of 2 pixels, all on one grid; a cube of the second layer always has one under it."""
    r, out = random.Random(8), set()
    n = round((EDGE - END) * 8)
    for z, on in ((NEAR - 1 / 8, .7), (FAR, .9)):   # the rim: both long sides and the far end, open at the mouth
        row = [i for i in range(n - 1) if r.random() < on]
        out |= {(END + i / 8, 0, z) for i in row}
        if z == FAR:                                # a second layer only where the first is whole round it
            out |= {(END + i / 8, 1, z) for i in row if i - 1 in row and i + 1 in row and r.random() < .5}
    out |= {(END - 1 / 8, 0, NEAR + i / 8) for i in range(8) if r.random() < .8}
    for i in range(-4, 5):                          # what they have carried out so far: a low heap beside it
        for j in range(-2, 3):
            far = (i / 4.4) ** 2 + (j / 2.6) ** 2 + r.uniform(-.2, .2)
            if far < .8:
                out.add((HEAP[0] + i / 8, 0, HEAP[1] + j / 8))
            if far < .25:
                out.add((HEAP[0] + i / 8, 1, HEAP[1] + j / 8))
    out |= {(-4.25, 0, 2.0), (-4.125, 0, 2.5), (-4.875, 0, 1.25), (-5.125, 0, .75)}
    return sorted(out)


def setting(trunk=False):
    """What to put in a Part's props. trunk: the tree too; it stands 8 blocks off, outside the picture of the ring."""
    q = (EDGE - END) / len(STEPS)
    out = [Still(f'hole{i}', [box(EDGE - (i + 1) * q, 0, NEAR, q, .002, FAR - NEAR)], coat(40 + i, k)) for i, k in enumerate(STEPS)]
    out.append(Still('loose', [box(x, y / 8, z, 1 / 8, 1 / 8, 1 / 8) for x, y, z in loose()], coat(21)))
    if trunk:
        out.append(Still('trunk', [box(TRUNK[0] - .5, y, TRUNK[1] - .5, 1, 1, 1) for y in range(5)], coat(3, tones=BARK, long=4)))
    return out


def sheet(out, wide=False, at=(0.0,)):
    import driver_ants_queen_guard as qg
    p = qg.SHOTS['ring']()
    p.props += setting(wide)
    cams = [nf.eye((36, 58, -60), (-3.2 * B, 0, nf.at_queen(.4)), 5.2, 44)] if wide else p.cams
    with da.stage(p.acts(), cams=cams, size=p.size) as s:
        s.sheet(nf.Late(p.pose, at), out, cols=1)
    print(out, len(loose()), 'loose cubes')


if __name__ == '__main__':
    sheet(sys.argv[2], 'wide' in sys.argv[3:])
