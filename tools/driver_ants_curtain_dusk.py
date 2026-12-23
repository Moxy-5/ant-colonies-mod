"""At dusk most of the living curtain goes out to raid (tools/driver_ants_curtain_dusk.js draws it).

    python tools/driver_ants_curtain_dusk.py film                     Blockbench/Driver-ant-films/films/curtain_dusk.mp4 (1280x720)
    python tools/driver_ants_curtain_dusk.py sheet OUT.jpg [t t t..]  moments on one picture
    python tools/driver_ants_curtain_dusk.py test OUT.mp4 [from to]   a small film, half size
    python tools/driver_ants_curtain_dusk.py check                    numbers: jumps, ants in the soil or in each other, feet that slide, ants that climb on air
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image  # noqa: E402

import driver_ants_curtain_drop as drop  # noqa: E402
import driver_ants_curtain_film as cu  # noqa: E402

ANTS = 500                                              # of whom about 130 stay
FULL = 2000                                             # who hang there at first (the same as ANTS: one part, no cut)
SECONDS = 23.4
CUT, LATER = 9.0, 9.8                                   # when the second part begins, and where in its own time
# the camera: second, from, to, width of view
CAM = [(0, (.10, 1.10, 2.90), (0, 1.01, 0), 49), (2.0, (.12, 1.10, 2.90), (0, 1.01, 0), 49), (6.5, (.62, 1.06, 3.05), (-.25, .88, .1), 49), (11, (.86, 1.0, 2.95), (-.62, .62, .2), 50),
       (15.5, (.70, .98, 2.95), (-.52, .64, .2), 50), (20.0, (.16, 1.0, 2.95), (.0, .87, 0), 50), (SECONDS, (.02, 1.0, 2.80), (.02, .86, 0), 50)]
DAYLAMP, DUSKLAMP = [-1.2, 2.4, 3.0, 15], [-1.9, 1.35, 3.2, 11.5]
LOOK = [1.25, .7, .6, 1]


def dusk(t):
    return cu.ease((t - 1.5) / (SECONDS - 5))


def cam(t):
    e = dusk(t)
    return dict(drop.cam(t, CAM), lamp=[a + (b - a) * e for a, b in zip(DAYLAMP, DUSKLAMP)], look=[LOOK[0] + .45 * e, *LOOK[1:]])


def words(t):
    if t < 4.5:
        return 'At dusk they go out to raid (time runs faster here)'
    if FULL > ANTS and CUT < t < CUT + 2.6:
        return 'A while later: most of them have gone'
    if t > SECONDS - 4:
        return 'The rest stay with the queen and the grubs'
    return None


def told(t):
    """Two parts when the curtain is a big one: the whole of it begins to go; then, after a blink of the dark, the last ANTS of it, the column long on its way."""
    if FULL <= ANTS:
        return {'t': t, 'n': ANTS, 'dusk': dusk(t)}
    fade = cu.ease(abs(t - CUT) / .3)
    if t < CUT:
        return {'t': t, 'n': FULL, 'end': CUT + .2, 'dusk': dusk(t), 'fade': fade}
    return {'t': t - CUT + LATER, 'n': ANTS, 'dusk': dusk(t), 'fade': fade}


def sheet(out, ts, size=(640, 360), cols=4):
    with drop.show(size) as s:
        s.b.sock.settimeout(300)
        ims = [cu.label(s.pictures('dusk', told(t), [cam(t)])[0].resize(size, Image.LANCZOS), f'{t:.2f}') for t in ts]
    cu.sheet(ims, out, cols)


def film(out, size=(1280, 720), a=0., b=SECONDS):
    with drop.show(size) as s:
        s.b.sock.settimeout(300)
        return cu.film(s, out, b - a, lambda t: ('dusk', told(t + a), [cam(t + a)]), lambda t: words(t + a))


if __name__ == '__main__':
    what, rest = sys.argv[1], sys.argv[2:]
    if what == 'film':
        print(film(cu.FILMS / 'curtain_dusk.mp4'))
    elif what == 'test':
        film(rest[0], (640, 360), *(float(v) for v in rest[1:3]))
    elif what == 'check':
        with drop.show((320, 180), 1) as s:
            s.b.sock.settimeout(300)
            print(json.dumps(s.b.evaluate(f'(DUSK=DUSK||makeDusk()).check({ANTS})')))
            print('on air:', json.dumps(s.b.evaluate(f'DUSK.air({ANTS})')))
            print('in the queen:', json.dumps(s.b.evaluate(f'DUSK.her({ANTS})')))
            if FULL > ANTS:
                print('on air, first part:', json.dumps(s.b.evaluate(f'DUSK.air({FULL},{CUT + .2})')))
                print('in the queen, first part:', json.dumps(s.b.evaluate(f'DUSK.her({FULL},{CUT + .2})')))
    elif what == 'sheet':
        sheet(rest[0], [float(v) for v in rest[1:]] or [0, 1.5, 3, 4.5, 6, 7.5, 9, 10.5, 12, 13.5, 15, 16.5, 18, 19.5, 21, 23.5])
