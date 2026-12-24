"""The elephant's trunk scenes, first the films (2026-12-23): 'drink' and 'apple'. Look: the real elephants of Kruger and of
Dagenais 2021. The body is the idle clip's; here live the head, jaw, ears, lids and the reaching trunk (trunk_kit.Trunk).

    python tools/elephant_trunk_scenes.py drink|apple <folder> [--stills] [cow|tusker]
    python tools/water_spray.py bake                       # writes what the game plays: the two clips, the trunk's keys, the sums' test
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
import ear_kit  # noqa: E402
import hunt_film as hf  # noqa: E402
from model_parts import cross, rot, transpose, unit, vadd, vsub  # noqa: E402
from trunk_kit import BONES, Trunk, euler, mat_mul, mat_vec  # noqa: E402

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
        self.form, self.animal = form, cc.Animal('african_elephant_calf' if form.endswith('calf') else 'african_elephant', model=form)
        self.idle = cc.Played(self.animal, 'idle')
        self.trunk, self.known, self.bodies, self.ears = Trunk(self.raw), {}, {}, {}
        self.big = (self.piv['jaw'][2] - self.piv['trunk_1'][2]) / 8.8        # its head's size, and its trunk's height, of the bull's
        self.high = self.piv['trunk_1'][1] / 54.2

    def fit(self, p, on_head):
        """A place in a scene (they are written for the bull) on this one's body; TrunkScene.java does the same."""
        a = self.piv['trunk_1']
        return [p[0] * self.big, a[1] + (p[1] - 54.2) * self.big if on_head else p[1] * self.high, a[2] + (p[2] + 52.2) * self.big]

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
        """bare(), its ears alive (ear_kit: the scene says how far it holds them out, their weight does the rest)."""
        pose = self.bare(scene, t)
        if getattr(scene, 'length', 0) and 'ear_l_low' in self.piv and not getattr(scene, 'still', False):
            if scene not in self.ears:
                self.ears[scene] = ear_kit.track(self, scene, lambda x: self.bare(scene, x))
            rows = self.ears[scene]
            x = max(0.0, min(1.0, t / scene.length)) * (len(rows) - 1)
            i = min(len(rows) - 2, int(x))
            for bone, turn in rows[i].items():
                pose[bone] = (tuple(a + (b - a) * (x - i) for a, b in zip(turn, rows[i + 1][bone])), (0, 0, 0), (1, 1, 1))
        return pose

    def bare(self, scene, t):
        """The whole body but the living trunk. head(t): what each bone does on top of the idle clip. feet(t), if the scene has it:
        its feet stay on the ground however the body leans, but for {leg: (back, up[, to its left])} (pixels) of the steps it takes."""
        t = round(t * 360) / 360
        if (scene, t) not in self.bodies:
            idle = self.idle.pose(t % self.idle.length)
            pose = dict(idle)
            for bone, chans in scene.head(t).items():
                self.add(pose, bone, *chans)
            shut = -1.7 if self.form.endswith('calf') else -3.1
            for lid in ('lid_l', 'lid_r'):                     # (a blink of the idle clip on eyes already shut: no lower than shut)
                turn_, (x, y, z), *rest = pose[lid]
                pose[lid] = (turn_, (x, max(y, shut), z), *rest)
            if hasattr(scene, 'feet'):
                steps = scene.feet(t)
                for leg in ('fl', 'fr', 'bl', 'br'):
                    self.plant(pose, idle, leg, *steps.get(leg, (0, 0)))
            self.bodies[scene, t] = pose
        return dict(self.bodies[scene, t])

    def plant(self, pose, idle, leg, back=0.0, up=0.0, side=0.0, roll=0.0):
        """Bends a leg so that its foot stands where the idle clip has it (and so far off), flat, or tipped by `roll` degrees (+ onto its toes)."""
        a, b, f = (f'leg_{leg}_{n}' for n in ('1', '2', 'foot'))
        FR, FT = self.frame(idle, f)
        want = vadd(vadd(mat_vec(FR, self.piv[f]), FT), [side, up, back])
        PR, PT = self.frame(pose, self.parent[a])
        base = {n: pose.get(n, ((0, 0, 0), (0, 0, 0), (1, 1, 1))) for n in (a, b, f)}
        out = [0.0]                                            # its swing to the side


        def at(turns):
            R, T = PR, PT
            for n, x in zip((a, b), turns):
                r, p = base[n][:2]
                own = euler((r[0] + x, r[1], r[2] + (out[0] if n == a else 0)))
                T = vadd(T, mat_vec(R, vsub(vadd(self.piv[n], p), mat_vec(own, self.piv[n]))))
                R = mat_mul(R, own)
            return R, vadd(mat_vec(R, self.piv[f]), T)
        x = [0.0, 0.0]
        for _ in range(12):                                    # (damped: a leg near straight has no exact answer)
            q = at(x)[1]
            out[0] += 1.0
            side = at(x)[1][0] - q[0]
            out[0] += (want[0] - q[0]) / side - 1.0
            q = at(x)[1]
            e = [want[1] - q[1], want[2] - q[2]]
            if abs(e[0]) + abs(e[1]) < .02:
                break
            J = [[at([x[0] + 1, x[1]])[1][i] - q[i], at([x[0], x[1] + 1])[1][i] - q[i]] for i in (1, 2)]
            A = [[sum(J[k][i] * J[k][j] for k in (0, 1)) + (.004 if i == j else 0) for j in (0, 1)] for i in (0, 1)]
            g = [sum(J[k][i] * e[k] for k in (0, 1)) for i in (0, 1)]
            det = A[0][0] * A[1][1] - A[0][1] * A[1][0]
            x = [x[0] + (A[1][1] * g[0] - A[0][1] * g[1]) / det, x[1] + (A[0][0] * g[1] - A[1][0] * g[0]) / det]
        for n, d in zip((a, b), x):
            r, p, s = base[n]
            pose[n] = ((r[0] + d, r[1], r[2] + (out[0] if n == a else 0)), p, s)
        pose[f] = (tuple(rot(mat_mul(transpose(at(x)[0]), mat_mul(euler((roll, 0, 0)), FR) if roll else FR))), *base[f][1:])

    def key_now(self, scene, j, t):
        """The trunk's 42 numbers for key j, worked out for where the head is at t."""
        t = round(t * 360) / 360
        if (scene, j, t) in self.known:
            return self.known[scene, j, t]
        pose, k = self.body(scene, t), scene.aim[j][1]
        if k[10] < .5:
            v = [c for b in BONES for ch in pose[b][:2] for c in ch]
        else:
            R, T = self.frame(pose, 'head')
            inv, a, on = transpose(R), math.radians(k[3]), k[11]      # curl: 0 hangs down, -90 forward, 90 back, 180 up under itself
            way = unit([k[4], -math.cos(a), math.sin(a)])
            at = self.fit(k[0:3], on)
            if len(k) > 12 and k[12]:                          # counted from a live place (TrunkMarks.java)
                at = vadd(scene.mark(self, k[12], t), [c * self.big for c in k[0:3]])
            laid = self.trunk.reach(at if on else mat_vec(inv, vsub(at, T)), way if on else mat_vec(inv, way), k[5:8], k[8], k[9])
            v = [c for b in BONES for ch in (laid[b]['rotation'], laid[b]['position']) for c in ch]
        self.known[scene, j, t] = v
        return v

    def pose(self, scene, t):
        """At each key the tip is on its mark; between keys the joints turn from one to the next, the tip's first and the
        face's last. (One curve sliding from mark to mark folds through a kink where an S becomes a hook; joints cannot.)"""
        pose, keys = self.body(scene, t), scene.aim
        swell = getattr(scene, 'swell', lambda t, i: 0.0)
        before = 1.0
        for n, b in enumerate(BONES):
            at = t - LEAD * (1 - n / 6.0)
            i = max(0, min(len(keys) - 2, sum(1 for k in keys if k[0] <= at) - 1))
            v = flowing([(keys[j][0], self.key_now(scene, j, t)[6 * n:6 * n + 6]) for j in range(max(0, i - 1), min(len(keys), i + 3))], at)
            fat = 1 + swell(t, n)                          # (a bone's size passes on to the next: each takes the last one's back off)
            pose[b] = (tuple(v[:3]), tuple(v[3:]), (fat / before, 1.0, 1.0))
            before = fat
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
    length, zoom, look = 7.4, 1.25, ([0, 35, -56], [10, 33, 32])
    TOUCH, SUCK, SQUIRT = 1.25, (1.55, 3.0), (4.25, 5.35)
    MOUTH = [0.0, 43.5, -51.0]                             # on the head: the gap before the open jaw, over the tongue
    #        where the tip is  its curl  side  leaving the face  long belly hold on the head
    aim = [(0.00, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0]),
           (0.80, [0, 6, -61, -8, 0, 0, -1, -.2, .9, .35, 1, 0]),
           (1.25, [0, .8, -60, 3, 0, 0, -1, -.2, .9, .35, 1, 0]),
           (3.05, [0, .8, -59, 3, 0, 0, -1, -.2, .9, .35, 1, 0]),
           (3.45, [0, 9, -60, 40, 0, 0, -1, -.5, 1.0, .35, 1, 0]),
           (4.15, [0, 28.0, -54.5, 171, 0, 0, -1, -1.8, .97, .38, 1, 1]),
           (5.40, [0, 29.0, -54.5, 173, 0, 0, -1, -1.8, .97, .38, 1, 1]),
           (6.10, [0, 14, -56, 40, 0, 0, -1, -.4, .95, .4, 1, 0]),
           (7.00, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0])]

    def swell(self, t, i):
        """The water going up: bulges that run from the tip to the face; and back down when it blows."""
        up = smooth((t - 1.5) / .2) * (1 - smooth((t - 3.0) / .2)) * max(0.0, math.sin((t * 1.9 + i * .16) * 2 * math.pi)) ** 2
        out = smooth((t - 4.2) / .1) * (1 - smooth((t - 5.2) / .3)) * max(0.0, math.sin((t * 3.2 - i * .16) * 2 * math.pi)) ** 2
        return .15 * up + .10 * out

    def head(self, t):
        dip = keyed([(0, 0), (1.2, 1), (3.05, 1), (4.0, 0)], t)
        up = keyed([(3.2, 0), (4.15, 1), (5.4, 1), (6.4, 0)], t)
        gape = keyed([(3.5, 0), (4.1, 1), (5.35, 1), (5.65, 0)], t)
        gulp = bump(t, 5.7, 6.1) + bump(t, 6.1, 6.55) * .7
        draw = math.sin((t - 1.5) * 1.9 * 2 * math.pi) * smooth((t - 1.5) / .3) * (1 - smooth((t - 2.8) / .3))
        flap = bump(t, 6.0, 7.1)
        ear = 7 * dip + 16 * flap
        shut = max(bump(t, .95, 1.25), smooth((t - 4.3) / .3) * (1 - smooth((t - 6.3) / .4)) * .8)
        return {'neck': ((6 * dip - 5 * up + 2 * gulp, 0, 0),), 'head': ((8 * dip - 9 * up + .8 * draw + 4 * gulp, 0, 0),),
                'jaw': ((29 * gape + 13 * gulp, 0, 0),), 'tongue': ((9 * gape, 0, 0),), 'chest': ((.7 * draw, 0, 0),),
                'ear_l': ((0, ear, 0),), 'ear_r': ((0, -ear, 0),),
                'lid_l': ((0, 0, 0), (0, -3.1 * shut, 0)), 'lid_r': ((0, 0, 0), (0, -3.1 * shut, 0))}

    def hard(self, t):
        """How hard the water comes: two blows into the mouth, and a few drips off the tip on the way up."""
        a, b = self.SQUIRT
        blow = smooth((t - a) / .06) * (1 - smooth((t - b + .25) / .25)) * (1 - .55 * bump(t, 4.65, 4.95))
        return max(blow, .045 * (3.15 < t < 4.0), .03 * (b < t < 6.3))

    def props(self, el):
        import water_spray
        spot = [0.0, .32, -59.8]

        def pool(t):
            out = [box([0, .15, -60], (16, .15, 14))]
            for i in range(3):                             # rings run in to the tip while it sucks, and out where it leaves
                f = (t * 1.3 + i / 3) % 1
                on = self.TOUCH < t < self.SUCK[1] + .8
                far = 2.5 + 8 * ((1 - f) if t < self.SUCK[1] else min(1.0, f * .4 + (t - self.SUCK[1])))
                out.append(box(spot if on else AWAY, (far, .05 + .01 * i, far)))
            return out

        def mouth(t):
            R, T = el.frame(el.body(self, t), 'head')
            return vadd(mat_vec(R, el.fit(self.MOUTH, True)), T), 3.6
        tip = water_spray.trunk_nozzle(el, self, self.hard)

        def nozzle(t):
            at, way, hard = tip(t)
            if hard > .1:                                  # it points its nostrils at its own mouth (a little high: water falls)
                way = unit(vadd(vsub(mouth(t)[0], at), [0, 1.0, 0]))
            return at, way, hard
        water = water_spray.Water(self.length, nozzle, water_spray.back_height(el, jaw=True), speed=112.0, mouth=mouth, tight=.55, most=(800, 160))
        return [hf.Actor('prop:4f8fc0,79b4da,6ba9d3,5f9fcb', pool)] + water.actors()


# --- an apple from a hand ------------------------------------------------------------------------------------------------
class Apple:
    length, zoom, look = 8.8, 1.08, ([0, 34, -74], [10, 33, 42])
    HAND = [0.0, 25.5, -96.0]
    IN = .7                                                # how far the apple's middle is past the tip: half sunk in the ring of the fingers
    TAKE, GO, EAT = 3.40, 3.95, 5.42
    aim = [(0.00, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0]),
           (1.05, [2, 17, -80, -84, 0, 0, -1, -.5, 1.06, .5, 1, 0]),
           (1.70, [2.5, 26, -88.5, -96, -.2, 0, -1, -.6, 1.1, .4, 1, 0]),
           (2.10, [-2.5, 27.5, -89.5, -88, .2, 0, -1, -.8, 1.1, .4, 1, 0]),
           (2.50, [1.5, 24, -90, -98, -.1, 0, -1, -.8, 1.1, .4, 1, 0]),
           (3.10, [0, 25.5, -95.3, -91, 0, 0, -1, -.9, 1.1, .35, 1, 0]),
           (3.45, [0, 25.5, -95.3, -91, 0, 0, -1, -.9, 1.1, .35, 1, 0]),
           (3.68, [0, 26.3, -93.2, -80, 0, 0, -1, -.9, 1.1, .35, 1, 0]),
           (3.84, [0, 26.1, -93.4, -84, 0, 0, -1, -.9, 1.1, .35, 1, 0]),
           (4.30, [0, 21, -81, -45, 0, 0, -1, -.6, .95, .35, 1, 0]),
           (5.20, [0, 37.5, -54.0, 165, 0, 0, -1, -2.2, .92, .4, 1, 1]),
           (5.50, [0, 41.0, -52.5, 165, 0, 0, -1, -2.2, .92, .4, 1, 1]),
           (6.40, [0, 14, -56, 40, 0, 0, -1, -.4, .95, .4, 1, 0]),
           (7.40, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0])]
    CHEW = (5.95, 6.5, 7.05, 7.6)

    def head(self, t):
        low = keyed([(0, 0), (1.6, 1), (3.8, 1), (5.0, 0)], t)
        up = keyed([(4.2, 0), (5.2, 1), (5.6, 1), (6.3, 0)], t)
        tug = bump(t, 3.5, 4.0)
        gape = keyed([(4.4, 0), (5.1, 1), (5.45, 1), (5.8, 0)], t)
        chew = sum(bump(t, a, a + .5) for a in self.CHEW)
        keen = keyed([(.2, 0), (.9, 1), (3.6, 1), (4.5, 0)], t)
        flap = bump(t, 6.0, 6.9) + bump(t, 6.9, 7.8)
        ear = 13 * keen + 17 * flap
        shut = max(bump(t, .7, .95), bump(t, 3.55, 3.85), .85 * smooth((t - 5.7) / .3) * (1 - smooth((t - 7.8) / .4)))
        return {'neck': ((6 * low - 4 * up - 1.5 * tug, 0, 0),), 'head': ((7 * low - 8 * up - 2 * tug + 2.5 * chew, 0, 0),),
                'jaw': ((29 * gape + 15 * chew, 0, 5 * math.sin(t * 5.7) * min(1, chew)),), 'tongue': ((9 * gape, 0, 0),),
                'ear_l': ((0, ear, 0),), 'ear_r': ((0, -ear, 0),),
                'lid_l': ((0, 0, 0), (0, -3.1 * shut, 0)), 'lid_r': ((0, 0, 0), (0, -3.1 * shut, 0))}

    def props(self, el):
        def tip_of(t):
            pose = el.pose(self, t)
            return el.tip(pose), el.frame(pose, 'trunk_7')[0]
        tip0, R0 = tip_of(self.TAKE)
        held = mat_vec(transpose(R0), vsub(self.HAND, tip0))   # where the apple is in the fingers when they close: it stays there

        def stage(t):
            apple, turn = list(self.HAND), None
            if t > self.TAKE:
                tip, R = tip_of(t)
                turn = mat_mul(R, transpose(R0))
                apple = vadd(tip, mat_vec(R, held))
            gone = t > self.EAT
            stem = vadd(apple, mat_vec(turn, [0, 2.4, 0]) if turn else [0, 2.4, 0])
            out = [box(AWAY if gone else apple, 1.95, turn), box(AWAY if gone else stem, (.35, .8, .35), turn)]
            z = -108.0                                         # the player: 1.8 blocks, one arm held out until the apple is pulled free
            sh, hand = [0.0, 20.5, z], vadd(apple if self.TAKE < t < self.GO else self.HAND, [0, -3.4, 0])
            arm = keyed([(self.GO, 1), (4.7, 0)], t)
            to = unit(vsub(hand, sh))
            dx = unit([to[0] * arm, to[1] * arm - (1 - arm), to[2] * arm + .001])
            side = [1, 0, 0]
            up = cross(dx, side)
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
    form = next((f'african_elephant_{f}' for f in ('cow', 'tusker') if f in sys.argv), 'african_elephant')
    which_file = which + form[16:]
    el, scene, cast = actors(which, form)
    if '--stills' in sys.argv:
        n = 12
        LOOK_AT[:] = scene.look
        hf.stills(cast, [round(scene.length * k / n, 2) for k in range(n)] if which != "drink" else [.8, 1.7, 2.2, 3.4, 3.7, 4.3, 4.4, 4.6, 4.9, 5.2, 5.5, 5.9], f'{folder}/{which_file}.png', cams=((1, .1, -.12),), cols=4,
                  w=470, h=350, zoom=1 if LOOK_AT else scene.zoom)
    else:
        LOOK_AT[:] = scene.look
        hf.film(cast, scene.length, f'{folder}/{which_file}.mp4', cams=((1, .1, -.12), (.7, .2, -.9)), slow=3, w=720, h=600, title='NOT FINISHED')
