"""The elephant's trunk scenes, first the films (2026-12-23): 'drink' and 'apple'. Look: the real elephants of Kruger and of
Dagenais 2021. The body is the idle clip's; here live the head, jaw, ears, lids and the reaching trunk (trunk_kit.Trunk).

    python tools/elephant_trunk_scenes.py drink|apple <folder> [--stills]
"""
import base64
import io
import json
import math
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import clip_check as cc  # noqa: E402
import hunt_film as hf  # noqa: E402
from model_parts import euler, mat_mul, mat_vec, transpose, unit, vadd, vsub  # noqa: E402
from trunk_kit import BONES, Trunk  # noqa: E402

GEO = Path(__file__).resolve().parent.parent / 'savanna/src/main/resources/assets/antcolonies/geo/entity'
LEAD = 0.25                        # seconds the tip is ahead of the face: a curl starts at the tip and runs up


def smooth(x):
    x = max(0.0, min(1.0, x))
    return x * x * x * (x * (6 * x - 15) + 10)


def keyed(keys, t):
    """Value (number or list) between keys [(t, v)], resting at each."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (a, va), (b, vb) in zip(keys, keys[1:]):
        if t <= b:
            f = smooth((t - a) / (b - a))
            return [p + (q - p) * f for p, q in zip(va, vb)] if isinstance(va, (list, tuple)) else va + (vb - va) * f
    return keys[-1][1]


def flowing(keys, t):
    """Through the keys without stopping at each: it only rests where a number turns round or stays."""
    if t <= keys[0][0]:
        return list(keys[0][1])
    if t >= keys[-1][0]:
        return list(keys[-1][1])
    i = next(i for i in range(len(keys) - 1) if t <= keys[i + 1][0])

    def slope(j, c):
        if j in (0, len(keys) - 1):
            return 0.0
        h0, h1 = keys[j][0] - keys[j - 1][0], keys[j + 1][0] - keys[j][0]
        d0, d1 = (keys[j][1][c] - keys[j - 1][1][c]) / h0, (keys[j + 1][1][c] - keys[j][1][c]) / h1
        return 0.0 if d0 * d1 <= 0 else 3 * (h0 + h1) / ((2 * h1 + h0) / d0 + (h1 + 2 * h0) / d1)
    h = keys[i + 1][0] - keys[i][0]
    u = (t - keys[i][0]) / h
    return [(1 + 2 * u) * (1 - u) ** 2 * p + u * (1 - u) ** 2 * h * slope(i, c) + u * u * (3 - 2 * u) * q + u * u * (u - 1) * h * slope(i + 1, c)
            for c, (p, q) in enumerate(zip(keys[i][1], keys[i + 1][1]))]


def bump(t, a, b):
    return math.sin(math.pi * (t - a) / (b - a)) ** 2 if a < t < b else 0.0


class Elephant:
    def __init__(self, form='african_elephant'):
        self.raw = json.load(open(GEO / f'{form}.geo.json', encoding='utf-8'))['minecraft:geometry'][0]['bones']
        self.piv = {b['name']: b['pivot'] for b in self.raw}
        self.parent = {b['name']: b.get('parent') for b in self.raw}
        self.form, self.animal = form, cc.Animal('african_elephant_calf' if form.endswith('calf') else 'african_elephant')
        self.idle = cc.Played(self.animal, 'idle')
        self.trunk, self.known = Trunk(self.raw), {}

    def frame(self, pose, bone):
        """(turn, shift) of a bone in the world for this pose."""
        r, p = pose.get(bone, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))[:2]
        R, pv = euler(r), self.piv[bone]
        T = vsub(vadd(pv, p), mat_vec(R, pv))
        if self.parent[bone]:
            PR, PT = self.frame(pose, self.parent[bone])
            return mat_mul(PR, R), vadd(PT, mat_vec(PR, T))
        return R, T

    def add(self, pose, bone, turn=(0, 0, 0), pos=(0, 0, 0)):
        r, p, s = pose.get(bone, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
        pose[bone] = (tuple(a + b for a, b in zip(r, turn)), tuple(a + b for a, b in zip(p, pos)), s)

    def body(self, scene, t):
        pose = dict(self.idle.pose(t % self.idle.length))
        for bone, chans in scene.head(t).items():
            self.add(pose, bone, *chans)
        return pose

    def trunk_at(self, scene, t):
        t = round(t * 360) / 360                          # (frames share these moments: a film asks for each many times)
        if (scene, t) not in self.known:
            self.known[scene, t] = self._trunk_at(scene, t)
        return self.known[scene, t]

    def _trunk_at(self, scene, t):
        """The whole trunk at one moment. At each key it is laid on a curve whose tip is on the mark, worked out for where
        the head is NOW; between keys the joints turn from one to the next. (One curve sliding from mark to mark folds
        through a kink where an S becomes a hook; joints that turn cannot.)"""
        pose = self.body(scene, t)
        R, T = self.frame(pose, 'head')
        inv, keys = transpose(R), scene.aim
        i = max(0, min(len(keys) - 2, sum(1 for k in keys if k[0] <= t) - 1))
        near, idle = [], [c for b in BONES for ch in pose[b][:2] for c in ch]
        for j in range(max(0, i - 1), min(len(keys), i + 3)):
            k = keys[j][1]
            if k[10] < .5:
                near.append((keys[j][0], idle))
                continue
            a, on = math.radians(k[3]), k[11]              # its curl: 0 hangs down, -90 forward, 90 back, 180 up under itself
            way = unit([k[4], -math.cos(a), math.sin(a)])
            spot = k[0:3] if on else mat_vec(inv, vsub(k[0:3], T))
            laid = self.trunk.reach(spot, way if on else mat_vec(inv, way), k[5:8], k[8], k[9])
            near.append((keys[j][0], [c for b in BONES for ch in (laid[b]['rotation'], laid[b]['position']) for c in ch]))
        v = flowing(near, t)
        return {b: (tuple(v[6 * n:6 * n + 3]), tuple(v[6 * n + 3:6 * n + 6]), pose[b][2]) for n, b in enumerate(BONES)}

    def pose(self, scene, t):
        pose = self.body(scene, t)
        for i, b in enumerate(BONES):                      # each joint a moment behind the one nearer the tip
            pose[b] = self.trunk_at(scene, t - LEAD * (1 - i / 6.0))[b]
        return pose

    def tip(self, pose):
        R, T = self.frame(pose, 'trunk_7')
        return vadd(mat_vec(R, self.trunk.end), T)


# --- things on the stage that are not animals: plain coloured boxes ----------------------------------------------------
_real_shape = hf._shape


def _shape(model, look):
    if not model.startswith('prop:'):
        return _real_shape(model, look)
    from PIL import Image
    cols = model[5:].split(',')
    im = Image.new('RGB', (len(cols), 1))
    for i, c in enumerate(cols):
        im.putpixel((i, 0), tuple(int(c[j:j + 2], 16) for j in (0, 2, 4)))
    buf = io.BytesIO()
    im.save(buf, 'PNG')
    faces = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
    return {'glow': len(cols) > 20, 'cubes': [[[[c, (i + .5) / len(cols), .5] for c in f] for f in faces] for i in range(len(cols))],
            'tex': 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()}


hf._shape = _shape
# water shines by itself (in the head's shade it went grey); LOOK_AT holds the camera on the head and the trunk
hf.PAGE = hf.PAGE.replace("new THREE.MeshLambertMaterial({map:t,side:2,alphaTest:.5})",
                          "new (a.glow?THREE.MeshBasicMaterial:THREE.MeshLambertMaterial)({map:t,side:2,alphaTest:.5})")
_real_page, LOOK_AT = hf._page, []


def _page(*args):
    page, half = _real_page(*args)
    if LOOK_AT:
        mid, half = LOOK_AT
        n = len(args[1])
        page = re.sub(r'"at": \[\[.*?\]\]', lambda _: '"at": ' + json.dumps([mid] * n), page, count=1)
    return page, half


hf._page = _page


AWAY = [0.0, 45.0, 0.0]            # a thing not on the stage now: no size, inside the body (far off, the camera would take it in)


def box(mid, half, turn=None):
    if mid is AWAY:
        half = 0.0
    half = half if isinstance(half, (list, tuple)) else (half,) * 3
    out = []
    for i in range(8):
        v = [half[j] * (1 if i >> (2 - j) & 1 else -1) for j in range(3)]
        out.append(vadd(mid, mat_vec(turn, v) if turn else v))
    return ('prop', out, None)




# --- the real drink ----------------------------------------------------------------------------------------------------
class Drink:
    length, zoom, look = 7.0, 1.25, ([0, 35, -56], [10, 33, 32])
    POOL = [0.0, 0.6, -61.0]
    SUCK, SQUIRT = (1.45, 2.95), (4.15, 5.35)
    #        where the tip is  its curl  side  leaving the face  long belly hold on the head
    aim = [(0.00, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0]),
           (0.90, [0, 6, -61, -8, 0, 0, -1, -0.2, 0.86, 0.35, 1, 0]),
           (1.35, [0, .8, -60, 3, 0, 0, -1, -0.2, 0.86, 0.35, 1, 0]),
           (3.00, [0, .8, -59, 3, 0, 0, -1, -0.2, 0.86, 0.35, 1, 0]),
           (3.40, [0, 9, -58, 50, 0, 0, -1, -0.5, 1, 0.35, 1, 0]),
           (4.05, [0, 30.5, -46.5, 172, 0, 0, -1, -2, 0.95, 0.35, 1, 1]),
           (5.40, [0, 31.2, -46.5, 172, 0, 0, -1, -2, 0.95, 0.35, 1, 1]),
           (6.05, [0, 13, -53, 32, 0, 0, -1, -0.2, 0.86, 0.35, 1, 0]),
           (6.90, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0])]

    def head(self, t):
        dip = keyed([(0, 0), (1.3, 1), (3.0, 1), (3.9, 0)], t)
        up = keyed([(3.1, 0), (4.1, 1), (5.4, 1), (6.4, 0)], t)
        gape = keyed([(3.35, 0), (4.0, 1), (5.4, 1), (5.75, 0)], t)
        gulp = bump(t, 5.75, 6.15) + bump(t, 6.15, 6.6) * .6
        draw = bump(t, 1.45, 2.3) + bump(t, 2.3, 2.95)
        flap = bump(t, 5.9, 6.9)
        ear = 7 * dip + 16 * flap
        shut = max(bump(t, 1.05, 1.35), smooth((t - 4.2) / .3) * (1 - smooth((t - 5.3) / .3)) * .75)
        return {'neck': ((6 * dip - 5 * up, 0, 0),), 'head': ((8 * dip - 9 * up + 1.2 * draw + 2.5 * gulp, 0, 0),),
                'jaw': ((25 * gape + 7 * gulp, 0, 0),), 'tongue': ((9 * gape, 0, 0),), 'chest': ((.7 * draw, 0, 0),),
                'ear_l': ((0, ear, 0),), 'ear_r': ((0, -ear, 0),),
                'lid_l': ((0, 0, 0), (0, -3.1 * shut, 0)), 'lid_r': ((0, 0, 0), (0, -3.1 * shut, 0))}

    def props(self, el):
        n = 34

        def water(t):
            pose = el.pose(self, t)
            tip = el.tip(pose)
            R, T = el.frame(pose, 'head')
            mouth = vadd(mat_vec(R, [0, 44.5, -48.0]), T)
            out = [box([0, .15, -61], (15, .15, 13))]
            for i in range(3):                                          # rings where the tip is in the water
                f = (t * 1.5 + i / 3) % 1
                on = self.SUCK[0] - .1 < t < self.SUCK[1] + .4
                out.append(box([tip[0], .32, tip[2]] if on else AWAY, (2.5 + 7 * f, .06, 2.5 + 7 * f)))
            for i in range(n):                                          # the stream, then what runs out of the mouth
                f = (t * 3.4 + i / n) % 1
                on = self.SQUIRT[0] < t - f * .12 < self.SQUIRT[1]
                w = [math.sin(i * 7.1) * .5, math.sin(i * 3.7) * .35, math.sin(i * 5.3) * .5]
                p = [a + (b - a) * f + c for a, b, c in zip(tip, mouth, w)]
                p[1] += 5.0 * f * (1 - f)
                out.append(box(p if on else AWAY, .85 + .3 * math.sin(i * 2.3)))
            for i in range(14):
                f = (t * (1.2 + .3 * math.sin(i * 5.1)) + i * .618) % 1
                late = self.SQUIRT[0] + .3 < t < self.SQUIRT[1] + .7
                drip = 2.95 < t < 4.1
                start = vadd(mouth, [math.sin(i * 9.1) * 2.8, -3 - i % 3, -2 + math.sin(i * 4.3) * 2.2]) if late else tip
                p = vadd(start, [0, -44 * f * f, 0])
                out.append(box(p if (late or drip and i % 3 == 0) and p[1] > .3 else AWAY, .45 + .25 * math.sin(i * 3.3)))
            return out
        cols = ['4f8fc0'] + ['8fc3e6', '7ab4dc', '6aa7d2'] + [('ffffff', 'd4efff', 'a8dcfa')[i % 3] for i in range(n)] + ['d4efff'] * 14
        return [hf.Actor('prop:' + ','.join(cols), water)]


# --- an apple from a hand ------------------------------------------------------------------------------------------------
class Apple:
    length, zoom, look = 8.2, 1.08, ([0, 34, -74], [10, 33, 42])
    HAND = [0.0, 25.5, -96.0]
    TAKE, EAT = 3.35, 4.95
    aim = [(0.00, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0]),
           (1.05, [2, 17, -80, -84, 0, 0, -1, -0.5, 1.08, 0.5, 1, 0]),
           (1.70, [2.5, 26, -88.5, -96, -.2, 0, -1, -0.5, 1.16, 0.35, 1, 0]),
           (2.10, [-2.5, 28.5, -89.5, -79, .2, 0, -1, -0.9, 1.1, 0.35, 1, 0]),
           (2.50, [1.5, 24, -89, -109, -.1, 0, -1, -0.9, 1.16, 0.45, 1, 0]),
           (3.05, [0, 25.5, -93.6, -93, 0, 0, -1, -0.9, 1.16, 0.35, 1, 0]),
           (3.40, [0, 25.5, -93.6, -93, 0, 0, -1, -0.9, 1.16, 0.35, 1, 0]),
           (3.85, [0, 21, -81, -55, 0, 0, -1, -0.5, 0.92, 0.35, 1, 0]),
           (4.85, [0, 42.5, -48.5, 163, 0, 0, -1, -3, 0.86, 0.42, 1, 1]),
           (5.15, [0, 43.5, -48, 163, 0, 0, -1, -3, 0.86, 0.42, 1, 1]),
           (5.95, [0, 13, -53, 32, 0, 0, -1, -0.2, 0.86, 0.35, 1, 0]),
           (6.90, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0])]

    def head(self, t):
        low = keyed([(0, 0), (1.6, 1), (3.5, 1), (4.6, 0)], t)
        up = keyed([(3.9, 0), (4.75, 1), (5.2, 1), (5.9, 0)], t)
        gape = keyed([(4.1, 0), (4.7, 1), (5.05, 1), (5.4, 0)], t)
        chew = sum(bump(t, a, a + .5) for a in (5.5, 6.05, 6.6, 7.15))
        keen = keyed([(.2, 0), (.9, 1), (3.4, 1), (4.2, 0)], t)
        flap = bump(t, 5.6, 6.5) + bump(t, 6.5, 7.4)
        ear = 13 * keen + 17 * flap
        shut = max(bump(t, .7, .95), bump(t, 3.5, 3.8), .85 * smooth((t - 5.5) / .3) * (1 - smooth((t - 7.2) / .4)))
        return {'neck': ((6 * low - 4 * up, 0, 0),), 'head': ((7 * low - 8 * up, 0, 0),),
                'jaw': ((25 * gape + 9 * chew, 0, 3 * math.sin(t * 5.7) * min(1, chew)),), 'tongue': ((9 * gape, 0, 0),),
                'ear_l': ((0, ear, 0),), 'ear_r': ((0, -ear, 0),),
                'lid_l': ((0, 0, 0), (0, -3.1 * shut, 0)), 'lid_r': ((0, 0, 0), (0, -3.1 * shut, 0))}

    def props(self, el):
        def stage(t):
            pose = el.pose(self, t)
            tip = el.tip(pose)
            R, _ = el.frame(pose, 'trunk_7')
            way = mat_vec(R, unit(el.trunk.bind[6]))
            apple = vadd(tip, [c * 1.8 for c in way]) if t > self.TAKE else list(self.HAND)
            if t > self.EAT:
                apple = AWAY
            out = [box(apple, 2.1), box(AWAY if apple is AWAY else vadd(apple, [0, 2.6, 0]), (.35, .8, .35))]
            z = -108.0                                                  # the player: 1.8 blocks, one arm held out
            arm = keyed([(3.6, 1), (4.5, 0)], t)
            sh = [0.0, 20.5, z]
            dx = unit([0, .08 * arm - (1 - arm), arm + .001])
            side = [1, 0, 0]
            up = [dx[1] * side[2] - dx[2] * side[1], dx[2] * side[0] - dx[0] * side[2], dx[0] * side[1] - dx[1] * side[0]]
            turn = [[side[i], up[i], dx[i]] for i in range(3)]
            out.append(box(vadd(sh, [c * 5.0 for c in dx]), (1.8, 1.8, 5.4), turn))
            out += [box([-5.4, 16.2, z], (3.6, 5.4, 1.8)), box([-10.8, 16.2, z], (1.8, 5.4, 1.8)), box([-5.4, 25.2, z], 3.6),
                    box([-5.4, 28.0, z], (3.75, 1.0, 3.75)), box([-3.6, 5.4, z], (1.75, 5.4, 1.8)), box([-7.2, 5.4, z], (1.75, 5.4, 1.8))]
            return out
        return [hf.Actor('prop:c8202a,6b4423,c69076,2aa7a7,c69076,c69076,4a2f1b,3a3f8f,3a3f8f', stage)]


SCENES = {'drink': Drink, 'apple': Apple}


def actors(name, form='african_elephant'):
    el, scene = Elephant(form), SCENES[name]()
    return el, scene, [hf.Actor(form, lambda t: el.animal.model.posed(el.pose(scene, t)), form)] + scene.props(el)


if __name__ == '__main__':
    which, folder = sys.argv[1], sys.argv[2]
    el, scene, cast = actors(which)
    if '--stills' in sys.argv:
        n = 12
        LOOK_AT[:] = scene.look if '--close' in sys.argv else []
        hf.stills(cast, [round(scene.length * k / n, 2) for k in range(n)], f'{folder}/{which}.png', cams=((1, .1, -.12),), cols=4,
                  w=470, h=350, zoom=1 if LOOK_AT else scene.zoom)
    else:
        LOOK_AT[:] = scene.look
        hf.film(cast, scene.length, f'{folder}/{which}.mp4', cams=((1, .1, -.12), (.7, .2, -.9)), slow=3, w=720, h=600, title='NOT FINISHED')
