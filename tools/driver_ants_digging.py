"""Driver ants, essential 8: Digging. A medium worker feels a wall of soil, bites, needs three pulls, and the crumb gives all at once; she
carries it off on the shared walk, drops it, and it sticks to her jaw until she wipes it off with a front foot. docs/plans/driver-ants-ten/digging.md
   python tools/driver_ants_digging.py OUT [check|keys|black|floor|film|slow1|slow2|join] [flat]      (flat: the same work down into flat ground; floor: pictures of it)

Lengths are her own model's units unless a name says stage. She stands with the wall DIST in front of her middle; a point in her frame
is (left, up, forward). What her jaws must reach is given as a place (track 'jaw'), and the body is put where that makes it true.
"""
import base64
import bisect
import io
import math
import random
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import anim_lab as lab  # noqa: E402
import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_walk as dw  # noqa: E402

smooth = dw.smooth
ONE = (1, 1, 1)
FILM = cf.ROOT / 'Blockbench/Driver-ant-films/films/digging.mp4'
SIZE = da.SIZE['medium']
CRUMB = da.PER_BLOCK / 38                           # stage: a little under half a pixel of a soil block, 1.5
DIST = 7.35                                         # from her middle to the wall when she digs
GRIP = (0, 2.5, -8.75)                              # between the tips of her jaws, in the head's bone
SEAT = (0, 2.5, -8.55)                              # where the middle of the crumb sits


# --- the soil: earth blocks, the crumb, the heap -----------------------------------------------------------------------
def earth(seed, dark=0, n=16):
    rnd, im = random.Random(seed), Image.new('RGB', (n, n))
    tones = [(134, 98, 68)] * 5 + [(121, 86, 59)] * 4 + [(148, 109, 76)] * 3 + [(98, 69, 47)] * 2 + [(112, 92, 76)]
    for y in range(n):
        for x in range(n):
            im.putpixel((x, y), tuple(max(0, v - dark) for v in rnd.choice(tones)))
    b = io.BytesIO()
    im.save(b, 'PNG')
    return b.getvalue()


class Prop(da.Body):
    """Plain cubes with a coat of earth. bones: {name: (pivot, [(origin, size)])}, stage units."""

    def __init__(self, label, bones, png, tex=16, per=None):
        self.name = self.label = label
        self.size, self.at, self.yaw, self.lift, self.hidden = 1.0, (0.0, 0.0), 0.0, 0.0, set()
        self.tw = self.th = tex
        self.png, self.bones = png, []
        for i, (n, (piv, cubes)) in enumerate(bones.items()):
            cs = []
            for j, (o, s) in enumerate(cubes):
                w = [tex if per is None else max(1, round(v / per)) for v in s]
                u = (3 * i + 5 * j) % max(1, tex - max(w) + 1)
                face = {'north': (w[0], w[1]), 'south': (w[0], w[1]), 'east': (w[2], w[1]), 'west': (w[2], w[1]), 'up': (w[0], w[2]), 'down': (w[0], w[2])}
                cs.append({'origin': list(o), 'size': list(s), 'inflate': 0, 'uv': {f: {'uv': [u, u], 'uv_size': list(z)} for f, z in face.items()}})
            self.bones.append({'name': n, 'pivot': list(piv), 'cubes': cs})
        self.model = lab.Model('soil_' + label, bones=self.bones)
        self.pivot = {b['name']: list(b['pivot']) for b in self.bones}


def cube(c, s):
    return [(tuple(v - s / 2 for v in c), (s, s, s))]


def soil():
    B, C = da.PER_BLOCK, CRUMB
    wall = Prop('wall', {'a': ((0, 0, 0), [((-B * .62, 0, -B), (B, B, B))]), 'b': ((0, 0, 0), [((B * .38, 0, -B), (B, B, B))]),
                         'c': ((0, 0, 0), [((-B * 1.62, 0, -B), (B, B, B))])}, earth(5))
    crumb = Prop('crumb', {'crumb': ((0, 0, 0), cube((0, 0, 0), C))}, earth(11, n=8), 8, per=C / 3)
    h, y = HEAP, C / 2
    lay = ((0, 0, 0), (1.7, 0, -.5), (.5, 0, -1.75), (2.2, 0, -2.2), (3.5, 0, .1), (1.3, 1, -1.2))
    heap = Prop('heap', {'heap': ((0, 0, 0), sum((cube((h[0] + a, y + b * C, h[1] + c), C) for a, b, c in lay), []))}, earth(23, n=8), 8, per=C / 3)
    spots = {f'bit_{i}': ((0, 0, 0), cube((0, 0, 0), s)) for i, s in enumerate((.42, .34, .28, .36))}
    spots['scar'] = ((0, 0, 0), [((-C / 2, -C / 2, 0), (C, C, .02))])
    bits = Prop('bits', spots, earth(31, 52, 8), 8, per=C / 3)
    return wall, crumb, heap, bits


# --- the time line (seconds) --------------------------------------------------------------------------------------------
BITE, SHUT, GIVE, GO1, HALT1 = 1.12, 1.36, 3.42, 4.0, 6.35
OPEN, STROKE1, STROKE2, FREE, GO2, HALT2, END = 6.95, 8.02, 8.42, 8.50, 9.15, 11.25, 12.0
FIRST = -120                                        # how far she turns (to her left) to carry it off
FLICK = (2.2, 1.2)                                  # where the wipe sends it, stage x, z
HEAP = (15.7, 14.6)                                 # stage x, z


def K(keys, t):
    """A track: (time, value or tuple[, power]) from key to key, soft at both; power under 1: quick at first, over 1: quick at the end."""
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    i = bisect.bisect_right([k[0] for k in keys], t)
    a, b = keys[i - 1], keys[i]
    k = smooth(((t - a[0]) / (b[0] - a[0])) ** (b[2] if len(b) > 2 else 1))
    if isinstance(a[1], tuple):
        return tuple(x + (y - x) * k for x, y in zip(a[1], b[1]))
    return a[1] + (b[1] - a[1]) * k


LATE = [0.0, 0.0]                                   # how much later each stop comes, so that no foot is caught in the air (Digger sets it)


def pace(t):
    return smooth((t - GO1) / .25) - smooth((t - HALT1 - LATE[0] + .3) / .3) + smooth((t - GO2) / .25) - smooth((t - HALT2 - LATE[1] + .3) / .3)


def ramp(t, a, b, soft=.3):
    """0 to 1 from a to b at an even speed, with soft ends."""
    n = 40
    f = lambda x: min(1, max(0, (x - a) / soft), max(0, (b - x) / soft)) if a < x < b else 0  # noqa: E731
    if t <= a:
        return 0.0
    if t >= b:
        return 1.0
    return sum(f(a + (t - a) * (i + .5) / n) for i in range(n)) * (t - a) / n / (b - a - soft)


def heading(t):
    return FIRST * ramp(t, GO1 + .08, GO1 + 2.18) - FIRST * ramp(t, GO2 + .05, GO2 + 2.02)


# --- her body, in tracks. All are what she does standing; the walk takes over between them ------------------------------
W = DIST                                            # the wall, forward of her middle
G = W + 1.35                                        # her jaws' tips when she has bitten: this far in
H = GRIP[1]
TRACKS = {
    # the place between her jaws' tips: left, up, forward
    'jaw': [(0, (0, 2.7, W - .9)), (.35, (.9, 3.3, W - .7)), (.7, (-.6, 2.6, W - .85)), (.98, (0, 2.9, W - 1.5)), (BITE + .08, (0, 2.9, G), 1.5), (SHUT + .1, (0, 2.9, G)),
            (1.72, (0, 2.95, G - .16)), (1.92, (0, 2.9, G)), (2.38, (.12, 3.0, G - .6)), (2.60, (0, 2.95, G - .4)), (3.02, (-.1, 2.9, G - 1.35)), (GIVE - .02, (-.1, 2.8, G - 1.6)),
            (GIVE + .12, (0, 4.9, W - 2.4), .6), (GIVE + .30, (0, 3.0, W - 1.75)), (GO1, (0, 3.6, W - 1.7)), (GO1 + .6, (0, 3.4, W - .9)),
            (HALT1, (0, 2.6, 8.7)), (OPEN - .05, (0, 1.42, 8.2)), (OPEN + .18, (0, 1.42, 8.2)), (OPEN + .5, (0, 3.5, 7.8)), (7.72, (0, 3.45, 7.8)), (STROKE1 - .1, (1.7, 3.1, 7.3)),
            (STROKE1 + .1, (1.6, 2.7, 7.3)), (STROKE2 - .08, (1.8, 3.1, 7.3)), (FREE + .04, (1.6, 2.7, 7.3)), (8.95, (0, 2.9, 8.5)), (GO2, (0, 2.7, 8.7)),
            (HALT2, (0, 2.9, W - .9)), (11.5, (0, 3.0, W - .9)), (11.68, (0, 3.0, W - 1.4)), (11.82, (0, 2.9, G), 1.5)],
    'pitch': [(0, 2.0), (.98, 6), (BITE + .08, 1, 1.5), (SHUT, 1), (1.72, 7), (1.92, 3), (2.38, 9), (2.60, 5), (3.02, 13), (GIVE - .02, 14), (GIVE + .10, 6, .6), (GIVE + .3, 3), (GO1, 2),
              (HALT1, 0), (OPEN, -3), (OPEN + .5, 6), (STROKE1, 5), (FREE, 5), (GO2, 0), (HALT2, 2), (11.68, 6), (11.82, 1, 1.5)],
    'chest': [(0, 0), (BITE, 3), (1.72, -3), (1.92, 0), (2.38, -3), (2.6, -1), (3.02, 2), (GIVE, 3), (GIVE + .12, 9, .6), (GIVE + .32, 3), (GO1, 2), (HALT1, -3), (OPEN, -5), (OPEN + .5, 4),
              (FREE, 2), (GO2, -3), (HALT2, 0)],
    # how her head looks in the world: nose up, to her left, roll
    'head': [(0, (-4, 0, 0)), (.35, (2, 7, -3)), (.7, (-7, -6, 3)), (.98, (5, 0, 0)), (BITE + .08, (-6, 0, 0), 1.5), (SHUT, (-6, 0, 0)), (1.72, (-1, 0, 0)), (1.92, (-6, 0, 0)), (2.2, (-3, 5, 5)),
             (2.42, (-2, -5, -5)), (2.60, (-5, 0, 0)), (2.85, (0, 6, 7)), (3.08, (9, -4, -4)), (GIVE - .02, (12, -5, -5)), (GIVE + .10, (24, 0, 0), .6), (GIVE + .3, (4, 0, 0)), (GO1, (8, 0, 0)),
             (HALT1, (-6, 0, 0)), (OPEN - .05, (-19, 0, 0)), (OPEN + .18, (-19, 0, 0)), (OPEN + .5, (6, 0, 0)), (7.72, (5, 0, 0)), (STROKE1 - .1, (-14, 17, 6)), (STROKE1 + .1, (-19, 15, 4)),
             (STROKE2 - .08, (-13, 18, 7)), (FREE + .04, (-20, 15, 4)), (8.95, (-6, 0, 0)), (GO2, (-8, 0, 0)), (HALT2, (-4, 0, 0)), (11.68, (5, 0, 0)), (11.82, (-6, 0, 0), 1.5)],
    'roll': [(1.92, 0), (2.2, 2), (2.42, -2), (2.6, 0), (2.85, 3), (3.08, -2), (GIVE, -2), (GIVE + .12, 0)],
    'waist': [(0, -4), (.98, 2), (BITE + .1, -9), (1.76, 1), (1.95, -4), (2.44, 0), (2.66, -5), (3.12, -3), (GIVE, -3), (GIVE + .16, -14), (GIVE + .42, -5), (GO1, 0), (HALT1, 0), (OPEN + .5, -6), (GO2, 0), (HALT2, -4)],
    'belly': [(0, 4), (.5, 8), (BITE, 3), (1.8, 7), (2.0, 4), (2.48, 9), (2.7, 5), (3.16, 8), (GIVE, 9), (GIVE + .2, -10), (GIVE + .48, 5), (GO1, 0), (OPEN, 0), (7.3, 7), (7.8, 3), (8.6, 7), (GO2, 0), (HALT2, 3), (END, 8)],
    'jaws': [(0, 2), (.75, 2), (.98, 32), (BITE + .08, 30), (SHUT, 9.5), (GO1, 9.5), (OPEN, 9.5), (OPEN + .13, 34, .7), (7.50, 34), (7.60, 24), (7.70, 36), (GO2 - .25, 30), (GO2 - .1, 2), (11.4, 2), (11.68, 32), (11.82, 30), (11.95, 12)],
    # the tips of the feelers: (left, up, forward) for each; l and r are her own
    'feel_l': [(0, (2.9, 3.6, W)), (.10, (2.9, 3.6, W)), (.20, (2.2, 5.2, W - .9)), (.31, (1.5, 5.4, W)), (.42, (1.5, 5.4, W)), (.54, (2.8, 4.6, W - 1)), (.66, (1.9, 3.0, W)), (.74, (1.9, 3.0, W)), (.96, (4.0, 6.0, W - 2.0)),
               (BITE + .1, (4.4, 6.4, W - 1.6)), (SHUT + .1, (3.3, 5.2, W - .2)), (1.55, (2.8, 4.7, W)), (1.75, (4.0, 6.4, W - 1.6)), (1.95, (2.7, 4.8, W)), (2.05, (2.7, 4.8, W)), (2.35, (4.2, 6.6, W - 1.8)), (2.62, (2.9, 4.9, W)),
               (3.0, (5.0, 6.6, W - 3.4)), (GIVE, (5.0, 6.4, W - 3.6)), (GIVE + .14, (4.0, 9.0, W - 2.4), .7), (GIVE + .4, (4.2, 5.2, W - .7)), (GO1, (3.6, 4.6, W - .6)),
               (HALT1, (3, 1.6, 8.6)), (OPEN, (4.4, 3.8, 8.8)), (7.26, (4.6, 6.6, 7.6)), (7.44, (3.6, 4.7, 9.0)), (7.54, (3.6, 4.7, 9.0)), (STROKE1 - .16, (6.4, 6.0, 4.2)), (8.72, (6.4, 6.0, 4.2)), (GO2, (3, 2.0, 8.6)),
               (HALT2, (2.9, 3.6, W)), (11.36, (2.9, 3.6, W)), (11.62, (4.2, 6.2, W - 1.8)), (END, (4.2, 6.2, W - 1.4))],
    'feel_r': [(0, (-2.6, 5.4, W - .9)), (.12, (-1.9, 4.4, W)), (.24, (-1.9, 4.4, W)), (.36, (-3.0, 4.6, W - .9)), (.48, (-3.1, 2.9, W)), (.59, (-3.1, 2.9, W)), (.70, (-2.4, 4.6, W - 1)), (.78, (-1.7, 4.5, W)), (.84, (-1.7, 4.5, W)), (1.0, (-4.0, 6.0, W - 2.0)),
               (BITE + .1, (-4.4, 6.4, W - 1.6)), (SHUT + .16, (-3.3, 5.0, W - .3)), (1.6, (-2.9, 4.6, W)), (1.78, (-4.1, 6.2, W - 1.6)), (2.0, (-2.9, 4.4, W)), (2.12, (-2.9, 4.4, W)), (2.38, (-4.2, 6.4, W - 1.8)), (2.68, (-2.7, 4.7, W)),
               (3.02, (-5.0, 6.8, W - 3.4)), (GIVE, (-5.0, 6.6, W - 3.6)), (GIVE + .17, (-4.2, 8.8, W - 2.4), .7), (GIVE + .46, (-4.0, 5.0, W - .7)), (GO1, (-3.6, 4.8, W - .6)),
               (HALT1, (-3, 2.4, 8.6)), (OPEN, (-4.4, 3.6, 8.8)), (7.35, (-4.6, 6.8, 7.6)), (7.86, (-4.6, 6.6, 7.6)), (8.8, (-4.4, 5.6, 7.8)), (GO2, (-3, 1.2, 8.6)),
               (HALT2, (-2.4, 5.0, W - .8)), (11.34, (-1.9, 4.4, W)), (11.46, (-1.9, 4.4, W)), (11.66, (-4.2, 6.2, W - 1.8)), (END, (-4.2, 6.2, W - 1.4))],
}
# feet she moves by herself, on top of where the walk left them: {leg: [(from, to, (left, up, forward) from its place, how high it swings)]}
# a foot on the wall is told its place on the wall by 'wall'
STEPS = {
    'l1': [(1.92, 2.12, ('wall', 4.7, 1.7), .5), (GIVE - .01, GIVE + .17, (.4, 0, -1.5), .5), ],
    'r1': [(2.58, 2.78, ('wall', -4.5, 2.2), .5), (GIVE - .02, GIVE + .19, (-.4, 0, -1.9), .5)],
    'l2': [(GIVE + .24, GIVE + .38, (.2, 0, -1.5), 1.1)],
    'r2': [(GIVE + .42, GIVE + .56, (-.2, 0, -1.3), 1.0)],
    'l3': [(1.42, 1.56, (.7, 0, -.7), .8), (GIVE + .37, GIVE + .51, (.3, 0, -1.7), 1.0)],
    'r3': [(1.50, 1.64, (-.8, 0, -.4), .8), (GIVE + .19, GIVE + .34, (-.3, 0, -1.6), 1.0)],
}
LATER = {'r3': (11.28, 11.42, (.3, 0, 2.3), .8), 'r1': (11.37, 11.51, (0, 0, 1.5), .7), 'l2': (11.47, 11.61, (0, 0, 1.8), .8)}       # she stands square before she bites again

# the same work downwards into flat ground: only what differs (no wall; she stands over the place, back end high)
F = 7.0                                             # the hole, forward of her middle
FLOOR = {
    'jaw': [(0, (0, .9, F + .5)), (.35, (.5, 1.1, F + .8)), (.7, (-.2, .8, F + .5)), (.98, (0, 1.9, F)), (BITE + .08, (0, -1.25, F), 1.5), (SHUT + .1, (0, -1.25, F)),
            (1.72, (0, -1.1, F)), (1.92, (0, -1.25, F)), (2.38, (.12, -.75, F)), (2.60, (0, -.95, F)), (3.06, (-.1, -.3, F)), (GIVE - .02, (-.1, -.15, F)),
            (GIVE + .12, (0, 4.2, F - .3), .6), (GIVE + .30, (0, 2.6, F + .5)), (GO1, (0, 3.4, F + .8))],
    'pitch': [(0, -2), (.98, 1), (BITE + .08, -9, 1.5), (SHUT, -9), (1.72, -3), (1.92, -7), (2.38, 0), (2.60, -5), (3.06, 3), (GIVE - .02, 4), (GIVE + .12, 9, .6), (GIVE + .3, 4), (GO1, 2)],
    'chest': [(0, -7), (.98, -6), (BITE + .08, -11), (SHUT, -11), (1.72, -14), (2.38, -17), (2.6, -13), (3.06, -20), (GIVE, -20), (GIVE + .14, 6, .6), (GIVE + .32, 0), (GO1, 2)],
    'head': [(0, (-25, 0, 0)), (.35, (-20, 6, 0)), (.7, (-27, -4, 0)), (.98, (-32, 0, 0)), (BITE + .08, (-54, 0, 0), 1.5), (SHUT, (-54, 0, 0)), (1.72, (-50, 0, 0)), (1.92, (-54, 0, 0)), (2.2, (-50, 5, 5)),
             (2.42, (-47, -5, -5)), (2.60, (-52, 0, 0)), (2.85, (-47, 6, 7)), (3.08, (-44, -4, -4)), (GIVE - .02, (-43, -5, -5)), (GIVE + .12, (8, 0, 0), .6), (GIVE + .3, (-10, 0, 0)), (GO1, (4, 0, 0))],
    'waist': [(0, 0), (BITE + .1, 6), (1.76, 14), (1.95, 8), (2.44, 14), (2.66, 8), (3.12, 12), (GIVE, 12), (GIVE + .16, -14), (GIVE + .42, -5), (GO1, 0)],
    'belly': [(0, 6), (BITE, 12), (1.8, 18), (2.0, 12), (2.48, 20), (2.7, 14), (3.16, 24), (GIVE, 24), (GIVE + .2, -8), (GIVE + .48, 5), (GO1, 0)],
    'feel_l': [(0, (2.4, .2, 8.4)), (.10, (2.4, .2, 8.4)), (.22, (3.0, 1.8, 7.6)), (.34, (2.2, .2, 6.9)), (.44, (2.2, .2, 6.9)), (.56, (2.8, 1.6, 8)), (.66, (1.4, .2, 9.0)), (.76, (1.4, .2, 9.0)), (.98, (4.2, 3.6, 7.6)),
               (BITE + .1, (4.4, 2.0, 7.6)), (1.55, (2.9, .2, 7.6)), (1.75, (4.2, 1.6, 7.6)), (1.95, (2.8, .2, 7.4)), (2.05, (2.8, .2, 7.4)), (2.35, (4.4, 1.9, 7.4)), (2.62, (3.0, .2, 7.6)),
               (3.0, (5.0, 2.6, 6.2)), (GIVE, (5.0, 2.6, 6.0)), (GIVE + .14, (4.0, 7.6, 6.4), .7), (GIVE + .4, (4.0, 3.2, 8)), (GO1, (3.4, 2.4, 8.2))],
}
FLOOR['feel_r'] = [(k[0] + (.09 if .05 < k[0] < 3 else .03), (-k[1][0] - .15, *k[1][1:]), *k[2:]) for k in FLOOR['feel_l']]
FLOOR_STEPS = {'l1': [(1.92, 2.08, (.9, 0, .9), .8), (GIVE - .03, GIVE + .13, (.4, 0, -1.0), .8)], 'r1': [(2.60, 2.76, (-.9, 0, 1.2), .8), (GIVE - .01, GIVE + .16, (-.4, 0, -1.2), .8)],
               'l3': [(.80, .94, (0, 0, .9), .8), (GIVE + .37, GIVE + .51, (.3, 0, -1.2), 1.0)], 'r3': [(.94, 1.08, (0, 0, 1.4), .8), (GIVE + .19, GIVE + .34, (-.3, 0, -1.0), 1.0)]}

WIPE = [(7.76, None), (STROKE1 - .10, 'above'), (STROKE1 + .06, 'low'), (STROKE2 - .10, 'above'), (FREE + .03, 'under'), (8.72, 'back'), (8.92, None)]


def corners(ant, bone):
    d = next(b for b in ant.data()['bones'] if b['name'] == bone)
    return [tuple(c) for q in d['cubes'] for c in q['c']]


class Digger(dw.Walk):
    """The shared walk, with what she does standing laid over it."""

    def __init__(self, ant, floor=False):
        self.floor, self.tracks, self.steps = floor, dict(TRACKS), {**STEPS, **(FLOOR_STEPS if floor else {})}
        if floor:                                   # the second bite is the first one over again
            for k, v in FLOOR.items():
                if k.startswith('feel'):
                    again = [(HALT2, v[0][1]), *[(q[0] + HALT2 - .35, *q[1:]) for q in v if .5 < q[0] < 1.3]]
                else:
                    again = [(HALT2, v[0][1]), *[(q[0] + HALT2 - .66, *q[1:]) for q in v if .9 < q[0] < 1.4]]
                self.tracks[k] = v + [q for q in TRACKS[k] if GO1 < q[0] <= GO2] + again
        self.scale, LATE[:] = 1.0, [0.0, 0.0]
        super().__init__(ant, lambda t: (0, 0, 0), pace)
        for i, (a, b) in enumerate(((GO1, HALT1), (GO2, HALT2))):
            extra = (self.strides(b) - self.strides(a) + .1) % .5 - .1             # whole half strides from stop to stop
            LATE[i] = -extra * self.period
            super().__init__(ant, lambda t: (0, 0, 0), pace)
        turn = .54 - self.strides(GO1 - .1)                                        # one three about to lift, the other just down
        self.done = [v + turn for v in self.done]
        lo, hi = 0.2, 2.5                           # the way back is as long as it takes to stand before the wall again
        for _ in range(30):
            self.scale = (lo + hi) / 2
            self._lay()
            lo, hi = (lo, self.scale) if self.way[-1][1] < DIST * SIZE else (self.scale, hi)
        self.path = self._path
        self.end = (1.6, 2.5, -8.6)                # the tip of her left jaw, in the file's own place
        self.rump = corners(ant, 'gaster_back')
        self.ends = {s: corners(ant, f'antenna_{da.SIDE[s]}_2') for s in 'lr'}

    def _lay(self):
        v, n, x, z = self.speed(self.a), 200, 0.0, DIST * SIZE
        self.way = []
        for i in range(int(2 * n), int((END + 3) * n)):
            t = i / n
            far = -heading(t)                       # off the wall backwards first, on the spot, then away; the same turned round on the way back
            drive = pace(t) * (-.55 * (1 - smooth((far - 35) / 30)) + smooth((far - 62) / 35) if t < 7.5 else self.scale * (.1 + .9 * smooth((48 - far) / 40)))
            a = math.radians(heading(t))
            self.way.append((x, z))
            x, z = x - math.sin(a) * v * drive / n, z - math.cos(a) * v * drive / n

    def _path(self, t):
        f = min(max((t - 2) * 200, 0), len(self.way) - 1.001)
        i = int(f)
        (x, z), (x1, z1) = self.way[i], self.way[i + 1]
        return (x + (x1 - x) * (f - i), z + (z1 - z) * (f - i), heading(t))

    # how much of her is hers and not the walk's
    def own(self, t):
        return max(1 - smooth((t - GO1 - .12) / .5), smooth((t - HALT1 + .25) / .4) * (1 - smooth((t - GO2 + .1) / .4)), smooth((t - HALT2 + .3) / .4))

    def gone(self, k, t):
        """How far a foot is into the first step it takes when she walks off with the crumb: 0 (still down) to 1."""
        def ph(s):
            return self.strides(s) + dw.TRIPOD[k]
        a, b = ph(GO1 - .1), ph(t)
        if math.floor(b) > math.floor(a):
            return 1.0
        lift = lambda u: smooth(max(0, u - dw.DOWN) / (1 - dw.DOWN))  # noqa: E731
        u0, u = lift(a % 1), lift(b % 1)
        return (u - u0) / (1 - u0) if u > u0 else 0.0

    def feet_at(self, t, feet):
        """The walk's feet with her own steps on top; also which feet are held on the wall."""
        out, self.lifted = dict(feet), {}
        for k, steps in self.steps.items():
            base = feet[k]
            home = (self.a.tip[k][0], self.a.tip[k][1], -self.a.tip[k][2])
            place, toe = (0, 0, 0), 0.0
            for a, b, to, high in steps:
                if t < a:
                    break
                wall = to[0] == 'wall'
                goal = (to[1] - home[0] - base[0], to[2] - home[1], W - .25 - home[2] - base[2]) if wall else to
                u = min(1.0, (t - a) / (b - a))
                s = smooth(u)
                up = high * math.sin(math.pi * u)
                place = tuple(p + (q - p) * s for p, q in zip(place, goal))
                place = (place[0], place[1] + (0 if wall or toe else up), place[2] - (up if wall or toe else 0))
                toe += ((80 if wall else 0) - toe) * s
                self.lifted[k] = u < 1 or wall
            left = 1 - self.gone(k, t)
            out[k] = (base[0] + place[0] * left, base[1] + place[1] * left, base[2] + place[2] * left)
            self.toes[k] = toe * left
        for k, (a, b, to, high) in LATER.items():
            if t > a:
                u = min(1.0, (t - a) / (b - a))
                out[k] = tuple(x + y * smooth(u) + (high * math.sin(math.pi * u) if i == 1 else 0) for i, (x, y) in enumerate(zip(out[k], to)))
                self.lifted[k] = u < 1
        return out

    def pose(self, t):
        super().pose(t)                             # puts her in her place; its feet and feelers are the walk's
        a, g, P = self.a, self.g, self.period
        now, m = self.path(t), self.own(t)
        self.toes = {}
        feet = self.feet_at(t, self.feet)
        ahead = lambda s: self.path(t + s * P)[2]  # noqa: E731
        beat = lambda k, late=0.0: math.sin(2 * math.pi * (k * (self.strides(t) - late) - .5 * dw.DOWN))  # noqa: E731
        look, h = -.62 * (ahead(.75) - now[2]), g['heavy']
        trail = [now[2] - ahead(-.35), ahead(-.35) - ahead(-.8)]
        load = smooth((t - GIVE) / .3) * (1 - smooth((t - HALT1) / .3))        # with the crumb she carries her head higher
        w = dict(up=g['up'] + .35 * load + .09 * beat(2), roll=.9 * beat(1), yaw=1.1 * beat(1, .1), pitch=1.5 * load, chest=(g['chest'] + 5 * load, .3 * look, 0),
                 head=(g['head'] + 8 * load + 1.1 * h * beat(2, .12), .7 * look - 1.6 * h * beat(1, .16), 0),
                 waist=(0, .75 * trail[0] - 1.6 * beat(1, .15), 0), belly=(1.2 * beat(2, .2), .8 * trail[1] - 2.4 * beat(1, .27), 0))
        T = {k: K(v, t) for k, v in self.tracks.items()}
        hw = T['head']
        breath = .5 * math.sin(2 * math.pi * t / .9)
        mix = lambda x, y: tuple(p + (q - p) * m for p, q in zip(x, y)) if isinstance(x, tuple) else x + (y - x) * m  # noqa: E731
        kw = dict(roll=mix(w['roll'], T['roll']), yaw=mix(w['yaw'], 0), pitch=mix(w['pitch'], T['pitch']), chest=mix(w['chest'], (T['chest'], 0, 0)),
                  head=mix(w['head'], (hw[0] - T['pitch'] - T['chest'], hw[1], hw[2])), waist=mix(w['waist'], (T['waist'], 0, 0)),
                  belly=mix(w['belly'], (T['belly'] + breath, 0, 0)), jaws=T['jaws'])
        # where the body must be for the jaws to be where they should
        p0 = a.pose(**kw)
        q = a.model.world('head', GRIP, p0)
        j = T['jaw']
        own = (j[0] - q[0], j[1] - q[1], j[2] + q[2])
        slide, up = (own[0] * m, own[2] * m), w['up'] + (own[1] - w['up']) * m
        shake = smooth((t - 2.95) / .3) * (t < GIVE)                           # she strains
        self.kw = dict(kw, slide=slide, up=up + .035 * shake * math.sin(2 * math.pi * 11 * t))
        wipe = self.wiping(t, feet['l1'], a.pose(**self.kw)) if WIPE[0][0] < t < WIPE[-1][0] else None
        if wipe:
            feet['l1'], self.toes['l1'] = wipe
            self.lifted['l1'] = True
        p = a.pose(**self.kw, feet=feet, toes=self.toes)
        for _ in range(4):                          # her back end may rest on the ground, never go into it
            low = min(a.model.world('gaster_back', c, p)[1] for c in self.rump)
            if low > .06:
                break
            w3 = self.kw['waist']
            self.kw['waist'] = (w3[0] - (.1 - low) * 7, *w3[1:])
            p = a.pose(**self.kw, feet=feet, toes=self.toes)
        self.missed, self.now_feet = dict(a.missed), feet
        lead = .5 * (ahead(1.1) - now[2])
        for i, s in enumerate('lr'):                # the walk's tap and her own touch, one into the other
            tap = self.back(now, self.stepped(t, .30 + .5 * i, dw.TAP, self.spot(s))[0])
            v = self.stepped(t, .30 + .5 * i, dw.TAP, self.spot(s))[1]
            side, rise = (1 if s == 'l' else -1), math.sin(math.pi * v)
            f = T['feel_' + s]
            goal = mix((tap[0] + side * .8 * rise, .2 + 1.6 * rise, -tap[1] - .6 * rise), (f[0], f[1], -f[2] + .12))
            self._reach(p, s, goal, lead)
            for _ in range(3 if m > .3 else 0):     # and no feeler goes into the soil
                deep = max(-a.world(self.tip[s][0], c, p)[1 if self.floor else 2] for c in self.ends[s]) / SIZE
                if deep < .03:
                    break
                goal = (goal[0] + side * .3 * deep, goal[1] + deep, goal[2]) if self.floor else (goal[0] + side * .3 * deep, goal[1] + .3 * deep, goal[2] + deep)
                self._reach(p, s, goal, lead)
        return p

    def spot(self, s):
        side = 1 if s == 'l' else -1

        def at(when):
            st = self.path(when)
            r = math.radians(.55 * (self.path(when + 1.1 * self.period)[2] - st[2]))
            x, f = side * self.g['touch'][0], self.g['touch'][1]
            k = f - 2.9
            return self.out(st, (x * math.cos(r) - (f - k) * math.sin(r), k + (f - k) * math.cos(r) + x * math.sin(r)))
        return at

    def wiping(self, t, rest, jaw):
        """Her left front foot while it wipes the crumb off her left jaw."""
        if not WIPE[0][0] < t < WIPE[-1][0]:
            return None
        home = (self.a.tip['l1'][0], self.a.tip['l1'][1], -self.a.tip['l1'][2])
        q = self.a.model.world(f'mandible_{da.SIDE["l"]}', self.end, jaw)
        spots = {n: (q[0] + a - home[0], q[1] + b - home[1], -q[2] + c - home[2]) for n, (a, b, c) in {'above': (.7, 2.5, .1), 'low': (-.4, 0, 1.2), 'back': (-.3, .7, 1.0), 'under': (-.15, -.35, .8)}.items()}
        spots[None] = tuple(rest)
        at = K([(a, spots[n]) for a, n in WIPE], t)
        return at, K([(a, 0 if n is None else -35 if n == 'above' else -55) for a, n in WIPE], t)


# --- the crumb: in the wall, in her jaws, on one jaw, on the ground -----------------------------------------------------
def axes(actor, bone, pose):
    o = actor.world(bone, (0, 0, 0), pose)
    return da.tr([[v / actor.size for v in da.sub(actor.world(bone, e, pose), o)] for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])


class Scene:
    def __init__(self, floor=False):
        self.floor, self.ant = floor, da.Ant('medium')
        self.walk = Digger(self.ant, floor)
        self.wall, self.crumb, self.heap, self.bits = soil()
        self.actors = [self.ant, *([] if floor else [self.wall]), self.crumb, self.heap, self.bits]
        for a in self.actors[1:]:                   # the stage's sun shines towards +z, so the set is shown turned half round (pose_at)
            a.yaw = 180.0
        # taken once at the moments where the hold changes
        p = self.walk.pose(SHUT)
        c = self.ant.world('head', SEAT, p)
        self.start = (c[0], -CRUMB / 2 - .03, c[2]) if floor else (c[0], c[1], -CRUMB / 2 - .03)            # it lies behind the flat face, just out of sight
        self.hold = self._rel('head', p, da.rot((0, 0, 0)), self.start)
        p = self.walk.pose(OPEN)
        self.jaw = f'mandible_{da.SIDE["l"]}'
        self.stuck = self._rel(self.jaw, p, *self._abs('head', p, self.hold))
        self.off = self.in_jaw(FREE)

    def _rel(self, bone, pose, R, c):
        A, o = axes(self.ant, bone, pose), self.ant.world(bone, (0, 0, 0), pose)
        return da.mul(da.tr(A), R), da.app(da.tr(A), da.sub(c, o))

    def _abs(self, bone, pose, rel):
        A, o = axes(self.ant, bone, pose), self.ant.world(bone, (0, 0, 0), pose)
        return da.mul(A, rel[0]), [x + y for x, y in zip(o, da.app(A, rel[1]))]

    def in_jaw(self, t, pose=None):
        """Stuck to one jaw; the first stroke only pushes it a little further out."""
        pose = pose or self.walk.pose(t)
        k = smooth((t - STROKE1 + .02) / .1)
        g = smooth((t - OPEN - .12) / .28) * (1 + .5 * math.sin(max(0, t - OPEN - .4) * 14) * math.exp(-max(0, t - OPEN - .4) * 7))       # it sags on its corner
        R, c = self.stuck
        R = da.mul(R, da.rot((14 * k, 0, 16 * g + 8 * k)))
        return self._abs(self.jaw, pose, (R, [c[0] + .1 * CRUMB * g, c[1] - (.2 * g + .15 * k) * CRUMB, c[2] - (.12 * g + .06 * k) * CRUMB]))

    def crumb_at(self, t, pose):
        if t < SHUT:
            return da.rot((0, 0, 0)), list(self.start)
        if t < OPEN:
            return self._abs('head', pose, self.hold)
        if t < FREE:
            return self.in_jaw(t, pose)
        # it drops: the side that is nearly up turns quite up on the way down; it lands a little tilted and rocks flat
        R0, c0 = self.off
        fall, s = .20, t - FREE
        i = max(range(3), key=lambda i: abs(R0[1][i]))
        up = [R0[k][i] * (1 if R0[1][i] > 0 else -1) for k in range(3)]
        axis, ang = da.mk.unit(da.cross(up, (0, 1, 0))), math.acos(min(1, up[1]))
        k = min(1.0, s / fall)
        a = ang * (.7 * k + .3 * smooth((s - fall) / .12))
        turn = da.tr([[v * math.cos(a) + w * math.sin(a) + x * sum(p * q for p, q in zip(axis, e)) * (1 - math.cos(a)) for v, w, x in zip(e, da.cross(axis, e), axis)]
                      for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])
        R = da.mul(turn, R0)
        low = CRUMB / 2 * sum(abs(v) for v in R[1])
        y = c0[1] + (CRUMB / 2 - c0[1]) * k * k
        return R, [c0[0] + FLICK[0] * k, max(y, low), c0[2] + FLICK[1] * k]

    def pose_at(self, t):
        p = self.walk.pose(t)
        R, c = self.crumb_at(t, p)
        out = {self.ant.label: p, **({} if self.floor else {'wall': {}}), 'heap': {}, 'crumb': {'crumb': (da.euler(R), tuple(c), ONE)}}
        x, y, z = self.start
        y, z = (.3, z) if self.floor else (y, .3)
        b = {'scar': ((-90, 0, 0), (x, 0, z), ONE if t > 3.0 else (.001, .001, .001)) if self.floor else ((0, 0, 0), (x, y, .02), ONE if t > 2.2 else (.001, .001, .001))}
        for i, (vx, vy, vz) in enumerate(((2.2, 3, 4), (-3, 5, 5.5), (.6, 1, 7), (3.6, 4, 3))):      # a little loose earth comes with it
            s = t - GIVE + .02
            r = float(self.bits.model.by[f'bit_{i}']['cubes'][0]['size'][0]) / 2
            hit = (vy + math.sqrt(vy * vy + 4 * 45 * (y - r))) / 90
            u = min(max(s, 0), hit)
            b[f'bit_{i}'] = ((0, 40 * i + 90 * u, 0), (x + (i - 1.5) * .35 + vx * u, max(r, y + vy * u - 45 * u * u), .0 + z + vz * u), ONE if s > 0 else (.001, .001, .001))
        out['bits'] = b
        self.ant.at, self.ant.yaw = (-self.ant.at[0], -self.ant.at[1]), self.ant.yaw + 180
        return out


def scene(floor=False):
    s = Scene(floor)
    return s.actors, s.pose_at, END


# --- pictures -----------------------------------------------------------------------------------------------------------
def eyes(s, t):
    """Beside her from the open side of the wall, and close on her head; both glide along."""
    around = (-.4, -.2, 0, .2, .4)
    at = [sum(s.walk.path(t + d)[i] for d in around) / 5 for i in (0, 1)]
    yaw = sum(s.walk.path(t + d)[2] for d in around) / 5
    a, k = math.radians(yaw), smooth(-yaw / 120)
    hx, hz = at[0] - 4.2 * math.sin(a), at[1] - 4.2 * math.cos(a)
    f = math.radians(27 + 33 * k)                   # the second one comes round to her left side, where the crumb sticks
    cams = [{'from': [at[0] + 30, 11, at[1] + 23 + 6 * k], 'to': [at[0] + 1.5 * k, 2.0 + .5 * (1 - k), at[1] - .6 + 1.2 * (1 - k)], 'fov': 18.5},
            {'from': [hx + 25 * math.cos(f), 8.5, hz + 25 * math.sin(f)], 'to': [hx, 2.3, hz], 'fov': 21 - 3 * k}]
    return [{**c, 'from': [-c['from'][0], c['from'][1], -c['from'][2]], 'to': [-c['to'][0], c['to'][1], -c['to'][2]]} for c in cams]


KEYS = [(.12, 'feels the soil'), (1.36, 'bites'), (2.40, 'pulls, a foot on the wall'), (3.38, 'pulls with everything'), (3.54, 'it gives'), (5.6, 'carries it off'),
        (7.55, 'jaws open, still there'), (8.0, 'the foot goes up'), (8.44, 'and wipes'), (11.9, 'back to work')]


def picture(out, name, times, cols, black=False, size=(520, 400), s=None, titles=None):
    s = s or Scene()
    with da.stage(s.actors, cams=['three', 'top'], size=size, black=black) as st:
        im = Image.new('RGB', (size[0] * cols, size[1] * 2 * math.ceil(len(times) / cols)))
        for i, t in enumerate(times):
            poses = s.pose_at(t)
            for c, p in enumerate(st.pictures(poses, cams=eyes(s, t))):
                d = ImageDraw.Draw(p)
                d.text((8, 6), f'{t:.2f}' + ('  ' + titles[i] if titles else ''), fill=(0, 0, 0), font=cf.font(18))
                im.paste(p, (size[0] * (i % cols), size[1] * (i // cols * 2 + c)))
    path = Path(out) / f'digging-{name}.png'
    im.save(path)
    print(path)


def check(t0=0.0, t1=END, floor=False, fps=60):
    s = Scene(floor)
    a, w = s.ant, s.walk
    data = {x.label: x.data()['bones'] for x in s.actors}
    legs = {k: f'leg_{da.SIDE[k[0]]}{k[1]}_foot' for k in da.LEGS}
    last, prev, slide, down_min, low, wall, missed, turn, heap = {}, None, (0,), (9,), (9,), {}, {}, {}, (99,)
    gap, near, wiped, trod = {}, (99,), [], {}
    head, back = {}, (99,)
    hx = [c for b in data['heap'] for q in b['cubes'] for c in q['c']]
    box = [(min(c[i] for c in hx), max(c[i] for c in hx)) for i in range(3)]
    for f in range(round(t0 * fps), round(t1 * fps) + 1):
        t = f / fps
        out = s.pose_at(t)
        p = out[a.label]
        for k, v in w.missed.items():
            missed.setdefault(k, []).append((round(t, 2), v))
        pts = {}
        for b, m in zip(data[a.label], a.matrices(p)):
            pts[b['name']] = [tuple(m[i] * c[0] + m[3 + i] * c[1] + m[6 + i] * c[2] + m[9 + i] for i in range(3)) for q in b['cubes'] for c in q['c']]
        down = 0
        for k in da.LEGS:
            u = (w.strides(t) + dw.TRIPOD[k]) % 1
            still = u <= dw.DOWN or (w.own(t) == 1 and pace(t) == 0)
            q = a.world(legs[k], a.tip[k], p)
            q = (-q[0], q[1], -q[2])
            on = still and not w.lifted.get(k)
            down += on
            if on and last.get(k) and last[k][0]:
                slide = max(slide, (round(math.dist(q, last[k][1]), 3), k, round(t, 2)))
            last[k] = (on, q)
        down_min = min(down_min, (down, round(t, 2)))
        for sd in 'lr':
            for i in (1, 2):
                near = min(near, (round(math.dist(last[f'{sd}{i}'][1], last[f'{sd}{i + 1}'][1]) / a.size, 2), f'{sd}{i}', round(t, 2)))
        for n, qs in pts.items():
            for q in qs:
                low = min(low, (round(q[1], 2), n, round(t, 2)))
                inside = q[2]                       # shown half turned: into the soil is towards +z here
                if not floor and inside > wall.get(n, (0.05,))[0]:
                    wall[n] = (round(inside, 2), round(t, 2))
                if all(lo < v < hi for v, (lo, hi) in zip((-q[0], q[1], -q[2]), box)):
                    heap = min(heap, (round(t, 2), n))
        if SHUT <= t < FREE:                       # each jaw's points in the crumb's own frame: how deep, or how far off
            R, c = da.rot(out['crumb']['crumb'][0]), out['crumb']['crumb'][1]
            for sd in 'lr':
                best = 9
                for q in pts[f'mandible_{da.SIDE[sd]}']:
                    v = da.app(da.tr(R), da.sub((-q[0], q[1], -q[2]), c))
                    best = min(best, max(abs(x) for x in v) - CRUMB / 2)
                g = gap.setdefault((sd, 'held' if t < OPEN else 'stuck'), [9, -9])
                g[0], g[1] = min(g[0], best), max(g[1], best)
        if abs(t - 8.25) < .55:                     # the wiping foot against the crumb
            R, c = da.rot(out['crumb']['crumb'][0]), out['crumb']['crumb'][1]
            v = min(max(abs(x) for x in da.app(da.tr(R), da.sub((-q[0], q[1], -q[2]), c))) - CRUMB / 2 for q in pts[legs['l1']])
            wiped.append((round(t, 2), round(v, 2)))
        inv = da.tr(axes(a, 'head', p))             # a leg or feeler through her own head
        o = a.world('head', (0, 0, 0), p)
        for n, qs in pts.items():
            if n.startswith('leg'):
                for c8 in range(0, len(qs), 8):
                    for u in range(9):              # along the middle of each cube, end to end of its long side
                        box8 = qs[c8:c8 + 8]
                        ends = max(((x, y) for x in range(8) for y in range(x)), key=lambda e: math.dist(box8[e[0]], box8[e[1]]))
                        q = [g + (h - g) * u / 8 for g, h in zip(box8[ends[0]], box8[ends[1]])]
                        v = [x / a.size for x in da.app(inv, da.sub(q, o))]
                        if abs(v[0]) < 1.85 and 2.0 < v[1] < 4.1 and -5.8 < v[2] < -2.95:
                            head[n] = max(head.get(n, (0,)), (round(min(1.85 - abs(v[0]), v[1] - 2.0, 4.1 - v[1], v[2] + 5.8, -2.95 - v[2]), 2), round(t, 2)))
        if GIVE + .05 < t < FREE:
            R, c = da.rot(out['crumb']['crumb'][0]), out['crumb']['crumb'][1]
            back = min(back, (round(c[2] - CRUMB / 2 * sum(abs(v) for v in R[2]), 2), round(t, 2)))
        if t > 8.9:                                 # and nobody steps on what she dropped
            R, c = da.rot(out['crumb']['crumb'][0]), out['crumb']['crumb'][1]
            for n, qs in pts.items():
                if any(max(abs(x) for x in da.app(da.tr(R), da.sub((-q[0], q[1], -q[2]), c))) < CRUMB / 2 for q in qs):
                    trod.setdefault(n, round(t, 2))
        if prev:
            for b in p:
                d = max(min(abs(x - y), 360 - abs(x - y)) for x, y in zip(p[b][0], prev[b][0]))
                if d > turn.get(b, (0,))[0]:
                    turn[b] = (round(d, 1), round(t, 2))
        prev = p
    print('most a planted foot slides', slide, '; fewest feet down', down_min, '; lowest point of her', low, '; nearest two feet of a side', near)
    print('deepest in the wall (stage)', wall)
    print('in the heap:', heap if len(heap) > 1 else 'never', '; in the crumb on the ground:', trod or 'never')
    print('jaw to crumb, nearest corner over the time (below 0: into it)', {k: [round(x, 2) for x in v] for k, v in gap.items()})
    print('wiping foot to crumb', [w for w in wiped if 7.98 < w[0] < 8.16 or 8.44 < w[0] < 8.6])
    print('leg in her own head, how deep and when', head or 'never', '; crumb to the wall once free', back)
    print('out of reach', {k: (len(v), v[0], max(v, key=lambda x: abs(x[1]))) for k, v in missed.items()} or 'never')
    print('fastest turns, degrees a frame of 1/60', sorted(turn.items(), key=lambda x: -x[1][0])[:14])


if __name__ == '__main__':
    out = sys.argv[1]
    for what in [x for x in sys.argv[2:] if x != 'flat'] or ['keys']:
        if what in ('keys', 'black'):
            picture(out, what, [t for t, _ in KEYS], 5, what == 'black', titles=[w for _, w in KEYS] if what == 'keys' else None)
        elif what.startswith('check'):              # check=0-4: only these seconds, so parts can run side by side
            check(*(float(x) for x in what[6:].split('-') if x), **({'floor': True} if 'flat' in sys.argv else {}))
        elif what.startswith('at='):
            ts = [float(x) for x in what[3:].split(',')]
            picture(out, 'at', ts, min(4, len(ts)), size=(640, 480))
        elif what.startswith('floor'):
            ts = [float(x) for x in what[6:].split(',')] if '=' in what else [.4, 1.3, 2.4, 3.4, 3.54, 4.1, 8.1, 11.9]
            picture(out, 'floor', ts, 4, size=(640, 480), s=Scene(True))
        elif what in ('film', 'slow1', 'slow2'):
            s = Scene('flat' in sys.argv)
            a, b, k = {'film': (0, END, 1), 'slow1': (2.7, 3.95, 4), 'slow2': (7.2, 8.95, 4)}[what]
            with da.stage(s.actors, cams=['three', 'top'], size=(640, 540)) as st:
                def at(t, st=st, s=s):
                    st.cams = [st._cam({**c, 'fixed': True}, (0, 0, 0), 1) for c in eyes(s, a + t / k)]
                    return s.pose_at(a + t / k)
                print(st.film(at, (b - a) * k, Path(out) / f'digging-{what}.mp4', slow=None, title='Digging   ' + ('real speed' if k == 1 else f'{k} times slower')))
        elif what == 'join':                        # the three pieces as one film
            lst = Path(out) / 'join.txt'
            lst.write_text(''.join(f"file 'digging-{x}.mp4'\n" for x in ('film', 'slow1', 'slow2')))
            subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(lst), '-c:v', 'libx264', '-crf', '24', '-preset', 'medium', '-pix_fmt', 'yuv420p',
                            '-movflags', '+faststart', str(FILM)], check=True)
            print(FILM, FILM.stat().st_size // 1024, 'KB')
