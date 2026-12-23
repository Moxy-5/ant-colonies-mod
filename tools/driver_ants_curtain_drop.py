"""The living curtain comes down when somebody breaks in, and climbs back up (tools/driver_ants_curtain_drop.js draws it).

    python tools/driver_ants_curtain_drop.py film                     Blockbench/Driver-ant-films/films/curtain_drop.mp4 (1280x720)
    python tools/driver_ants_curtain_drop.py sheet OUT.jpg [t t t..]  moments on one picture
    python tools/driver_ants_curtain_drop.py test OUT.mp4 [from to]   a small film, half size
    python tools/driver_ants_curtain_drop.py check                    numbers: jumps, ants in the floor, ants in the wall, ants that climb on air
"""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image  # noqa: E402

import driver_ants_curtain_film as cu  # noqa: E402

ANTS = 1500
SECONDS = 23.4
CUT, BACK = 10.6, 10.62
LAMP = [-.6, 2.2, 3.0, 13]
LOOK = [1.3, .62, .6, 1]
# the camera: second, from, to, width of view; soft between them, a hard cut in the black
CAMS = [[(0, (-.75, 1.12, 3.75), (.16, 1.14, 0), 40), (1.5, (-.75, 1.12, 3.65), (.20, 1.13, 0), 40), (3.6, (-.72, 1.02, 3.5), (.18, 1.0, 0), 41), (5.4, (-.55, .74, 3.25), (.08, .62, 0), 42),
         (7.4, (-.40, .64, 3.05), (.02, .36, 0), 42), (CUT, (-.32, .62, 2.86), (.0, .26, 0), 42)],
        [(BACK, (.55, .80, 3.2), (-.25, .42, 0), 46), (12.5, (.55, .86, 3.2), (-.22, .55, 0), 46), (15.8, (.45, .98, 3.25), (-.04, .98, -.05), 44), (19.3, (.1, 1.1, 3.3), (.0, 1.13, 0), 41), (SECONDS, (-.15, 1.14, 3.45), (.05, 1.12, 0), 40)]]


def cam(t, keys=None):
    ks = keys or CAMS[t > (CUT + BACK) / 2]
    n = len(ks)
    i = max(0, min(n - 2, sum(k[0] <= t for k in ks) - 1))
    a, b = ks[i], ks[i + 1]
    T = b[0] - a[0]
    k = max(0., min(1., (t - a[0]) / T))
    flat = [[*x[1], *x[2], x[3]] for x in ks]

    def slope(j):                                       # through the keys without a stop (a smooth curve)
        if j in (0, n - 1):
            return [0.] * 7
        return [(q - p) / (ks[j + 1][0] - ks[j - 1][0]) for p, q in zip(flat[j - 1], flat[j + 1])]
    h = (2 * k**3 - 3 * k**2 + 1, (k**3 - 2 * k**2 + k) * T, -2 * k**3 + 3 * k**2, (k**3 - k**2) * T)
    v = [h[0] * p + h[1] * m + h[2] * q + h[3] * w for p, m, q, w in zip(flat[i], slope(i), flat[i + 1], slope(i + 1))]
    return {'from': v[:3], 'to': v[3:6], 'fov': v[6], 'lamp': LAMP, 'look': LOOK}


def words(t):
    if CUT - .1 < t < BACK + 2.6:
        return 'A while later: they climb back up (time runs faster here)'
    return None


def data():
    d = json.loads(cu.DATA.read_text(encoding='utf-8'))
    d['motion'].setdefault('stands', [.3, .75])         # (a curtain.json from before the sway faded out near the floor)
    for n in ('small', 'medium', 'soldier'):
        c = cu.clip_frames(n, ('walk', 'walk_fast', 'carry') + (('guard_hold',) if n == 'soldier' else ()), 24)
        p = d['poses'][n]
        # the head of one clip on the legs of another, picture by picture
        def head_of(src, bones=('head', 'antenna', 'mandible')):
            return [dict({b: v for b, v in w.items() if not b.startswith(bones)}, **{b: v for b, v in h.items() if b.startswith(bones)}) for w, h in zip(c['walk_fast']['frames'], src)]
        p['walk_carry'] = dict(c['walk_fast'], frames=head_of(c['carry']['frames']))
        if n == 'soldier':
            p['guard_hold'] = c['guard_hold']
            p['walk_open'] = dict(c['walk_fast'], frames=head_of([c['guard_hold']['frames'][0]] * 24, ('mandible',)))
    return d


def show(size, ss=2):
    return cu.Show(data(), size, ss=ss)


def sheet(out, ts, size=(640, 360), cols=4, keys=None):
    with show(size) as s:
        s.b.sock.settimeout(300)
        ims = []
        for t in ts:
            im = s.pictures('drop', {'t': t, 'n': ANTS}, [cam(t, keys)])[0].resize(size, Image.LANCZOS)
            ims.append(cu.label(im, f'{t:.2f}'))
    cu.sheet(ims, out, cols)


def film(out, size=(1280, 720), a=0., b=SECONDS, keys=None):
    with show(size) as s:
        s.b.sock.settimeout(300)
        return cu.film(s, out, b - a, lambda t: ('drop', {'t': t + a, 'n': ANTS}, [cam(t + a, keys)]), lambda t: words(t + a))


if __name__ == '__main__':
    what, rest = sys.argv[1], sys.argv[2:]
    if what == 'film':
        print(film(cu.FILMS / 'curtain_drop.mp4'))
    elif what == 'test':
        film(rest[0], (640, 360), *(float(v) for v in rest[1:3]))
    elif what == 'check':
        with show((320, 180), 1) as s:
            s.b.sock.settimeout(300)
            print(json.dumps(s.b.evaluate(f'(DROP=DROP||makeDrop()).check({ANTS})'), indent=1))
            print('on air:', json.dumps(s.b.evaluate(f'DROP.air({ANTS})')))
            print('in the queen:', json.dumps(s.b.evaluate(f'DROP.her({ANTS})')))
    elif what == 'sheet':
        sheet(rest[0], [float(v) for v in rest[1:]] or [.5, 1.7, 2.1, 2.6, 3.0, 3.4, 3.9, 4.4, 5., 5.8, 7., 9.5, 11.8, 13, 14.5, 16, 18, 20, 21.5, 23.8])
