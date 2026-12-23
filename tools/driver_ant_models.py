"""The driver ants' game files, made from the chosen Blockbench models (docs/plans/driver-ants-animations.md).

    python tools/driver_ant_models.py            write every geo and texture, then check them and print the table
    python tools/driver_ant_models.py check      only check what is on disk (it stops with an error at the first wrong thing)

In: Blockbench/Driver-ant-films/models/*.bbmodel, read by driver_ants.read. Out, in the savanna mod's assets:
geo/entity/driver_ant_*.geo.json and textures/entity/driver_ant_*.png. Never change those by hand: change the Blockbench
model (or this script) and run it again.

- The bones keep the file's names, although "leg_l1", "antenna_l_1" and "mandible_l" lie on the ant's own right: the clips
  are written for these names, and the body plan is what turns them round.
- "carry" is added to the four grown ants: an empty bone of the head, between the points of the jaws.
- The queen is moved along z as a whole, so that she stands with the middle of her feet at 0 (in her file she stands in front).
- <name>_young.png is the pale new adult's coat, drawn over the grown ant's own boxes.
- <name>_far is the look from some blocks away (InsectModel.farLook): the same bones, few boxes, worked out here from the
  full model. A body part is cut along its length into a few plain boxes (slabs); a leg, feeler or jaw becomes a chain of
  a few rods (rods); every face is then coloured by looking through it at the full model (paint).
"""
import base64
import io
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
from PIL import Image  # noqa: E402

ASSETS = da.cf.ASSETS
GROWN = {'driver_ant_small': 'small', 'driver_ant_medium': 'medium', 'driver_ant_soldier': 'soldier', 'driver_ant_queen': 'queen'}
CALLOW = {'driver_ant_small': 'callow_small', 'driver_ant_medium': 'callow_medium', 'driver_ant_soldier': 'callow_soldier'}
BROOD = {'driver_ant_egg': 'egg', 'driver_ant_grub': 'grub', 'driver_ant_grub_hatchling': 'grub_hatchling',
         'driver_ant_grub_mature': 'grub_mature', 'driver_ant_pupa': 'pupa_medium', 'driver_ant_pupa_small': 'pupa_small',
         'driver_ant_pupa_soldier': 'pupa_soldier'}
# The far looks: the most boxes allowed, and how many each part gets. A body part: how many boxes along its length. A limb:
# (rods along it, side teeth kept whole). Last: how many of a part's biggest boxes are made round (two boxes crossed). A limb's bone is found by the start of its name; the longest start that fits counts.
FAR = {
    'driver_ant_medium': (40, {'head': 2, 'thorax': 2, 'petiole': 1, 'gaster_front': 1, 'gaster_back': 3,
                               'leg': (1, 0), 'antenna': (1, 0), 'antenna_l_2': (2, 0), 'antenna_r_2': (2, 0), 'mandible': (3, 0)}, {'gaster_back': 1}),
    'driver_ant_soldier': (55, {'head': 4, 'thorax': 3, 'petiole': 1, 'gaster_front': 2, 'gaster_back': 5,
                                'leg': (1, 0), 'antenna': (1, 0), 'antenna_l_2': (2, 0), 'antenna_r_2': (2, 0), 'mandible': (5, 1)}, {'gaster_front': 1, 'gaster_back': 2}),
}
STEP = 0.08                                         # how finely a body part is felt out for its slabs (model units)
ROUND = 0.6                                         # the narrow side of a crossed pair: near an eight-sided outline
LEAST = 0.4                                         # the shortest slab, so that none is spent on a thin edge
TEXEL = 0.45                                        # a far face's pixel, in model units: coarse, or it flickers at a distance
# the corners of each face and their place on the texture, GeckoLib's own rule (coat_film's FV): (u end, v start), start, ...
FACES = {'west': ((1, 1, 1), (1, 1, 0), (1, 0, 0)), 'east': ((0, 1, 0), (0, 1, 1), (0, 0, 1)), 'north': ((1, 1, 0), (0, 1, 0), (0, 0, 0)),
         'south': ((0, 1, 1), (1, 1, 1), (1, 0, 1)), 'up': ((1, 1, 1), (0, 1, 1), (0, 1, 0)), 'down': ((1, 0, 0), (0, 0, 0), (0, 0, 1))}


# --- small sums ---------------------------------------------------------------------------------------------------------
def add(a, b, k=1.0):
    return [p + q * k for p, q in zip(a, b)]


def dot(a, b):
    return sum(p * q for p, q in zip(a, b))


def unit(a):
    n = math.sqrt(dot(a, a)) or 1.0
    return [v / n for v in a]


def tidy(v):
    """Rounded for the file, and no -0.0."""
    return [round(x, 4) + 0.0 for x in v]


class Box:
    """A box of a geo file where it really is: its first corner o, and its three edges as unit axes with lengths."""

    def __init__(self, cube):
        o, s = cube['origin'], cube['size']

        def at(p):
            if 'rotation' not in cube:
                return list(p)
            return add(cube['pivot'], da.lab.turn(tuple(da.sub(p, cube['pivot'])), cube['rotation']))
        self.cube, self.size = cube, s
        self.o = at(o)
        self.axes = [unit(da.sub(at([o[i] + (i == k) for i in range(3)]), self.o)) for k in range(3)]
        self.mid = self.at((.5, .5, .5))

    def at(self, f):
        """The point at these parts (0 to 1) of the box's width, height and length."""
        p = self.o
        for k in range(3):
            p = add(p, self.axes[k], f[k] * self.size[k])
        return p

    def corners(self):
        return [self.at((i >> 2 & 1, i >> 1 & 1, i & 1)) for i in range(8)]

    def holds(self, p):
        d = da.sub(p, self.o)
        return all(-1e-6 <= dot(d, a) <= s + 1e-6 for a, s in zip(self.axes, self.size))

    def on_face(self, face, s, t):
        """The point of a face at (s, t) of its picture, from the picture's top left."""
        a, b, c = FACES[face]
        return self.at([q + (p - q) * s + (r - q) * t for p, q, r in zip(a, b, c)])

    def hit(self, p, way):
        """Where a look from p along way enters the box: (how far, face, s, t), or None."""
        d = da.sub(p, self.o)
        t0, t1, side = 0.0, 1e9, None
        for k in range(3):
            x, v, n = dot(d, self.axes[k]), dot(way, self.axes[k]), self.size[k]
            if abs(v) < 1e-9:
                if x < 0 or x > n:
                    return None
                continue
            a, b = -x / v, (n - x) / v
            if a > b:
                a, b = b, a
            if a > t0:
                t0, side = a, (k, v < 0)
            t1 = min(t1, b)
        if t1 < t0 or side is None:
            return None
        k, high = side
        face = (('east', 'west'), ('down', 'up'), ('north', 'south'))[k][high]
        q = add(d, way, t0)
        f = [dot(q, a) / (n or 1) for a, n in zip(self.axes, self.size)]
        a, b, c = FACES[face]
        s = next((f[i] if a[i] else 1 - f[i]) for i in range(3) if a[i] != b[i])
        t = next((f[i] if c[i] else 1 - f[i]) for i in range(3) if c[i] != b[i])
        return t0, face, min(max(s, 0), .9999), min(max(t, 0), .9999)


# --- the models as they are -----------------------------------------------------------------------------------------------
def load(name):
    """A Blockbench model: (bones, width, height, its texture's png bytes)."""
    bones, res, src = da.read(name)
    return bones, res['width'], res['height'], base64.b64decode(src.split(',', 1)[1])


def jaw_points(bones):
    """Between the points of the jaws: the middle of what lies in the front eighth of them, on the middle line."""
    pts = [p for b in bones if b['name'].startswith('mandible') for c in b['cubes'] for p in Box(c).corners()]
    front, back = min(p[2] for p in pts), max(p[2] for p in pts)
    tip = [p for p in pts if p[2] <= front + (back - front) / 8]
    return [0.0, sum(p[1] for p in tip) / len(tip), sum(p[2] for p in tip) / len(tip)]


def feet_middle(bones):
    """The middle, along z, between the front and the hind feet (the feet's own joints)."""
    z = {b['name']: b['pivot'][2] for b in bones}
    front, hind = ([z[f'leg_{s}{n}_foot'] for s in 'lr'] for n in (1, 3))
    return (sum(front) + sum(hind)) / 4


def grown(name):
    """A grown ant as the game has her: with the carry bone, and the queen moved to stand over her feet: (bones, w, h, png, shift)."""
    bones, w, h, png = load(GROWN[name])
    if name.endswith('soldier'):                    # the last two boxes of her tail wear a jaw tooth's coat, a dark speck on
        tail = next(b['cubes'] for b in bones if b['name'] == 'gaster_back')    # the pale young one: the box before them lends its own
        tail[-1]['uv'] = tail[-2]['uv'] = tail[-3]['uv']
    shift = -round(feet_middle(bones), 4) if name.endswith('queen') else 0.0
    if shift:
        for b in bones:
            b['pivot'][2] += shift
            for c in b['cubes']:
                c['origin'][2] += shift
                if 'pivot' in c:
                    c['pivot'][2] += shift
    at = next(i for i, b in enumerate(bones) if b['name'] == 'head') + 1
    bones.insert(at, {'name': 'carry', 'pivot': jaw_points(bones), 'cubes': [], 'parent': 'head'})
    return bones, w, h, png, shift


def shape(c):
    return tuple(tuple(tidy(c.get(k) or (0, 0, 0))) for k in ('origin', 'size', 'pivot', 'rotation'))


def young(name):
    """The pale adult's texture, once it is sure that her file has the grown ant's boxes with the grown ant's places on the
    texture: (png bytes, what differs). A box may hang on another bone (the grown ant's bones are the ones drawn)."""
    full, w, h, _ = load(GROWN[name])
    pale, pw, ph, png = load(CALLOW[name])
    here = {}
    for b in pale:
        for c in b['cubes']:
            here.setdefault(shape(c), []).append((b['name'], c['uv']))
    notes = []
    if (w, h) != (pw, ph):
        raise SystemExit(f'{CALLOW[name]}: its texture is {pw} x {ph}, the grown one {w} x {h}')
    if [(b['name'], b.get('parent'), tidy(b['pivot'])) for b in full] != [(b['name'], b.get('parent'), tidy(b['pivot'])) for b in pale]:
        raise SystemExit(f'{CALLOW[name]}: its bones are not the grown ant\'s')
    for b in full:
        for i, c in enumerate(b['cubes'], 1):
            found = here.get(shape(c)) or []
            match = next((f for f in found if f == (b['name'], c['uv'])), None) or next((f for f in found if f[1] == c['uv']), None)
            if match is None:
                raise SystemExit(f'{CALLOW[name]}: {b["name"]} box {i} has {"another place on the texture" if found else "no twin"}')
            found.remove(match)
            if match[0] != b['name']:
                notes.append(f'{b["name"]} box {i} hangs on {match[0]}')
    left = sum(map(len, here.values()))
    if left:
        raise SystemExit(f'{CALLOW[name]}: {left} boxes the grown ant does not have')
    return png, notes


# --- the far looks ---------------------------------------------------------------------------------------------------------
def slabs(cubes, n, rounded=0):
    """A body part as n plain boxes one behind the other. The part is felt out along its length (how wide, how high, how
    low at each step), and cut where the boxes then follow those three lines best.
    rounded: how many of the biggest become two crossed boxes, for a part that is round."""
    boxes = [Box(c) for c in cubes]
    pts = [p for b in boxes for p in b.corners()]
    lo, hi = [min(p[k] for p in pts) for k in range(3)], [max(p[k] for p in pts) for k in range(3)]
    steps = [max(1, round((hi[k] - lo[k]) / STEP)) for k in range(3)]
    size = [(hi[k] - lo[k]) / steps[k] for k in range(3)]
    lines = []                                      # at each step along z: (half width, bottom, top)
    for k in range(steps[2]):
        z = lo[2] + (k + .5) * size[2]
        near = [b for b in boxes if min(p[2] for p in b.corners()) <= z <= max(p[2] for p in b.corners())]
        held = [(lo[0] + (i + .5) * size[0], lo[1] + (j + .5) * size[1]) for i in range(steps[0]) for j in range(steps[1])
                if any(b.holds((lo[0] + (i + .5) * size[0], lo[1] + (j + .5) * size[1], z)) for b in near)]
        if not held:
            lines.append(lines[-1] if lines else (0.0, (lo[1] + hi[1]) / 2, (lo[1] + hi[1]) / 2))
            continue
        lines.append((max(abs(x) for x, _ in held) + size[0] / 2, min(y for _, y in held) - size[1] / 2, max(y for _, y in held) + size[1] / 2))

    def fit(a, b):                                  # one box for steps a to b: the middle value of each line, and what it misses
        mids = [sorted(v[i] for v in lines[a:b])[(b - a) // 2] for i in range(3)]
        return sum(abs(v[i] - mids[i]) * (2 if i == 0 else 1) for v in lines[a:b] for i in range(3)), mids
    m = len(lines)
    short = min(round(LEAST / size[2]), m // n)
    fits = {(a, b): fit(a, b) for a in range(m) for b in range(a + short, m + 1)}
    best = {(0, 0): (0.0, [])}
    for k in range(1, n + 1):
        for b in range(k * short, m + 1):
            best[k, b] = min(((best[k - 1, a][0] + fits[a, b][0], best[k - 1, a][1] + [(a, b)]) for a in range(b)
                              if (k - 1, a) in best and (a, b) in fits), key=lambda v: v[0])
    out = []
    for a, b in best[n, m][1]:
        half, y0, y1 = fits[a, b][1]
        out.append({'origin': [-half, y0, lo[2] + a * size[2]], 'size': [2 * half, y1 - y0, (b - a) * size[2]]})
    for c in sorted(out, key=lambda c: -math.prod(c['size']))[:rounded]:
        out.append({'origin': list(c['origin']), 'size': list(c['size'])})
        for k, box in ((0, out[-1]), (1, c)):       # one keeps its height, the other its width
            box['origin'][k] += box['size'][k] * (1 - ROUND) / 2
            box['size'][k] *= ROUND
    return out


def rod(p, q, wide, high, before, after):
    """A box from p to q, lying flat, a little longer at each end."""
    z = unit(da.sub(q, p))
    x = unit(da.cross([0, 1, 0], z)) if abs(z[1]) < .999 else [1.0, 0.0, 0.0]
    turn = da.euler(da.tr([x, da.cross(z, x), z]))
    return {'origin': [p[0] - wide / 2, p[1] - high / 2, p[2] - before], 'size': [wide, high, math.dist(p, q) + before + after],
            'pivot': list(p), 'rotation': list(turn)}


def rods(cubes, pivot, n, teeth):
    """A limb as a chain of n rods. Its long boxes lie end to end from the joint outwards (each along its own z): that line
    is followed, and the joints that bend it least are left out. teeth: how many of the biggest boxes beside the line stay."""
    boxes = [Box(c) for c in cubes]
    longs = [b for b in boxes if b.size[2] >= 1.3 * max(b.size[:2])] or boxes

    def rides(b, o):                                # a strip along another, thicker box
        d = da.sub(b.mid, o.mid)
        on = dot(d, o.axes[2])
        off = math.sqrt(max(0.0, dot(d, d) - on ** 2))
        return b.size[0] < .6 * o.size[0] and abs(on) < o.size[2] / 2 and off < .75 * o.size[0] and abs(dot(b.axes[2], o.axes[2])) > .97
    plain = [b for b in longs if not any(rides(b, o) for o in boxes)]

    def follow(chain, here):                        # the longest way on from here (a tooth starts on the line too, but ends soon)
        ways = [chain]
        for b in plain:
            for e in (0, 1):
                start = b.at((.5, .5, e))
                if all(b is not c[0] for c in chain) and (not chain or math.dist(here, start) < .9 * max(chain[-1][0].size[:2])
                                                          and b.size[0] < 1.5 * chain[-1][0].size[0]):
                    if chain or math.dist(here, start) <= min(math.dist(here, c.at((.5, .5, f))) for c in plain for f in (0, 1)) + 1e-6:
                        ways.append(follow([*chain, (b, start, b.at((.5, .5, 1 - e)))], b.at((.5, .5, 1 - e))))
        return max(ways, key=lambda w: sum(c[0].size[2] for c in w))
    chain = follow([], pivot)
    line = [chain[0][1]] + [[(p + q) / 2 for p, q in zip(a[2], b[1])] for a, b in zip(chain, chain[1:])] + [chain[-1][2]]
    n, m = min(n, len(chain)), len(chain)

    def miss(a, b):
        way = unit(da.sub(line[b], line[a]))
        return sum(dot(d, d) - dot(d, way) ** 2 for d in (da.sub(line[k], line[a]) for k in range(a + 1, b)))
    best = {(0, 0): (0.0, [])}
    for k in range(1, n + 1):
        for b in range(k, m + 1):
            best[k, b] = min(((best[k - 1, a][0] + miss(a, b), best[k - 1, a][1] + [(a, b)]) for a in range(k - 1, b) if (k - 1, a) in best),
                             key=lambda v: v[0])
    out = []
    for a, b in best[n, m][1]:
        run = [c[0] for c in chain[a:b]]
        total = sum(c.size[2] for c in run)
        wide, high = (sum(c.size[k] * c.size[2] for c in run) / total for k in (0, 1))
        out.append(rod(line[a], line[b], wide, high, wide * .3 if a else 0.0, wide * .3 if b < m else 0.0))
    on_line = {id(c[0]) for c in chain}
    beside = sorted((b for b in plain if id(b) not in on_line), key=lambda b: -math.prod(b.size))
    return out + [{k: list(b.cube[k]) for k in ('origin', 'size', 'pivot', 'rotation') if k in b.cube} for b in beside[:teeth]]


def part(table, bone):
    return table[max((k for k in table if bone.startswith(k)), key=len)]


def far(name, coats):
    """The far look of a grown ant: (bones, w, h, a picture for each coat). coats: the full model's pictures (grown, pale)."""
    bones = grown(name)[0]
    out = []
    for b in bones:
        f = {k: v for k, v in b.items() if k != 'cubes'}
        want = part(FAR[name][1], b['name']) if b['cubes'] else None
        f['cubes'] = [] if want is None else slabs(b['cubes'], want, FAR[name][2].get(b['name'], 0)) if isinstance(want, int) else rods(b['cubes'], b['pivot'], *want)
        out.append(f)
    return (out, *paint(out, bones, coats))


def paint(bones, full, coats):
    """Colours the far boxes: each pixel of a face is the average of what is seen looking straight through it at the full
    bone, nine looks a pixel. A pixel that sees past the bone takes the face's average. Gives (w, h, pictures)."""
    patches = []
    for b, f in zip(bones, full):
        solid = [Box(c) for c in f['cubes']]
        coat = {}
        for c in b['cubes']:
            box, c['uv'] = Box(c), {}
            c['size'] = [max(s, 0.02) for s in c['size']]
            for face, (p, q, r) in FACES.items():
                span = [next(box.size[i] for i in range(3) if x[i] != q[i]) for x in (p, r)]
                nu, nv = (max(1, round(s / TEXEL)) for s in span)
                k = next(i for i in range(3) if p[i] == q[i] == r[i])
                out = [v * (1 if q[k] else -1) for v in box.axes[k]]
                back = max(.4, .5 * min(box.size[i] for i in range(3)))
                px, seen = [], []
                for v in range(nv):
                    for u in range(nu):
                        got = []
                        for i in range(9):
                            eye = add(box.on_face(face, (u + (i % 3 + .5) / 3) / nu, (v + (i // 3 + .5) / 3) / nv), out, back)
                            hits = [(x[0], s, x) for s, o in enumerate(solid) if (x := o.hit(eye, [-a for a in out])) and x[0] < back * 2.5]
                            if hits:
                                _, s, (_, on, su, sv) = min(hits)
                                r_ = solid[s].cube['uv'][on]
                                xy = [int(a + k * n) - (n < 0 and k * n == int(k * n)) for a, n, k in zip(r_['uv'], r_['uv_size'], (su, sv))]
                                got.append([im.getpixel(xy)[:3] for im in coats])
                        px.append(got)
                        seen += got
                coat[id(c), face] = seen
                patches.append([nu, nv, c, face, px, seen, b['name']])
        whole = [g for s in coat.values() for g in s]
        for p in patches:
            if p[6] == b['name'] and not p[5]:
                p[5] = whole
    patches.sort(key=lambda p: (-p[1], -p[0]))
    for w in (32, 64, 128):
        x = y = shelf = 0
        for p in patches:
            if x + p[0] > w:
                x, y, shelf = 0, y + shelf, 0
            p[7:] = [x, y]
            x, shelf = x + p[0], max(shelf, p[1])
        if y + shelf <= w:
            break
    h = next(v for v in (16, 32, 64, 128) if v >= y + shelf)

    def mean(got, i):
        return tuple(round(sum(g[i][k] for g in got) / len(got)) for k in range(3)) + (255,)
    pictures = [Image.new('RGBA', (w, h)) for _ in coats]
    for nu, nv, c, face, px, seen, _, x, y in patches:
        c['uv'][face] = {'uv': [x, y], 'uv_size': [nu, nv]}
        for i, im in enumerate(pictures):
            for k, got in enumerate(px):
                im.putpixel((x + k % nu, y + k // nu), mean(got or seen, i))
    return w, h, pictures


# --- the files -------------------------------------------------------------------------------------------------------------
def geo_path(name):
    return ASSETS / f'geo/entity/{name}.geo.json'


def png_path(name):
    return ASSETS / f'textures/entity/{name}.png'


def write_geo(name, bones, w, h):
    """The geo file, one box to a line."""
    def cube(c):
        out = {'origin': tidy(c['origin']), 'size': tidy(c['size'])}
        if c.get('inflate'):
            out['inflate'] = c['inflate']
        if 'rotation' in c:
            out['pivot'], out['rotation'] = tidy(c['pivot']), tidy(c['rotation'])
        out['uv'] = c['uv']
        return json.dumps(out)
    head = {'identifier': f'geometry.{name}', 'texture_width': w, 'texture_height': h, 'visible_bounds_width': 4,
            'visible_bounds_height': 3, 'visible_bounds_offset': [0, 1, 0]}
    rows = []
    for b in bones:
        own = {'name': b['name'], **({'parent': b['parent']} if 'parent' in b else {}), 'pivot': tidy(b['pivot'])}
        if 'rotation' in b:
            own['rotation'] = tidy(b['rotation'])
        text = json.dumps(own)
        if b['cubes']:
            text = text[:-1] + ', "cubes": [\n     ' + ',\n     '.join(map(cube, b['cubes'])) + '\n    ]}'
        rows.append('    ' + text)
    geo_path(name).write_text('{\n "format_version": "1.12.0",\n "minecraft:geometry": [\n  {\n   "description": ' + json.dumps(head)
                              + ',\n   "bones": [\n' + ',\n'.join(rows) + '\n   ]\n  }\n ]\n}\n', encoding='utf-8', newline='\n')


def picture(png):
    return Image.open(io.BytesIO(png)).convert('RGBA')


def make():
    for name in GROWN:
        bones, w, h, png, shift = grown(name)
        write_geo(name, bones, w, h)
        png_path(name).write_bytes(png)
        carry = next(b['pivot'] for b in bones if b['name'] == 'carry')
        print(f'{name}: carry at {tidy(carry)}' + (f', moved {shift} along z' if shift else ''))
        if name in CALLOW:
            pale, notes = young(name)
            png_path(name + '_young').write_bytes(pale)
            print(f'  {CALLOW[name]}: ' + ('; '.join(notes) or 'the same boxes on the same bones'))
        if name in FAR:
            fb, fw, fh, coats = far(name, [picture(png), picture(pale)])
            write_geo(name + '_far', fb, fw, fh)
            for end, im in zip(('_far', '_far_young'), coats):
                im.save(png_path(name + end), optimize=True)
            print(f'  far: {sum(len(b["cubes"]) for b in fb)} boxes for {sum(len(b["cubes"]) for b in bones)}, texture {fw} x {fh}')
    for name, src in BROOD.items():
        bones, w, h, png = load(src)
        write_geo(name, bones, w, h)
        png_path(name).write_bytes(png)


# --- the check ---------------------------------------------------------------------------------------------------------------
def on_disk(name):
    g = json.loads(geo_path(name).read_text(encoding='utf-8'))['minecraft:geometry'][0]
    if g['description']['identifier'] != f'geometry.{name}':
        raise SystemExit(f'{name}: its identifier is {g["description"]["identifier"]}')
    return g['bones'], g['description']['texture_width'], g['description']['texture_height']


def frames(bones):
    return [(b['name'], b.get('parent'), tidy(b['pivot']), tidy(b.get('rotation', (0, 0, 0)))) for b in bones]


def check():
    def need(ok, words):
        if not ok:
            raise SystemExit('WRONG  ' + words)
    faces, table = 0, []
    for name in [*GROWN, *(n + '_far' for n in FAR), *BROOD]:
        bones, w, h = on_disk(name)
        base = name.removesuffix('_far')
        want = grown(base)[0] if base in GROWN else load(BROOD[name])[0]
        need(frames(bones) == frames(want), f'{name}: the bones are not the model\'s '
             + str([a for a, b in zip(frames(bones), frames(want)) if a != b][:3]))
        count = [len(b.get('cubes', [])) for b in bones]
        if name.endswith('_far'):
            most = FAR[base][0]
            need(sum(count) <= most, f'{name}: {sum(count)} boxes, at most {most}')
            bare = [b['name'] for b, k, f in zip(bones, count, want) if bool(k) != bool(f['cubes'])]
            need(not bare, f'{name}: {bare} should have boxes, or should not')
        else:
            need(count == [len(b['cubes']) for b in want], f'{name}: {count} boxes, the model has {[len(b["cubes"]) for b in want]}')
            for a, b in zip(bones, want):
                for i, (c, d) in enumerate(zip(a.get('cubes', []), b['cubes']), 1):
                    need(shape(c) == shape(d) and c['uv'] == d['uv'], f'{name}: {a["name"]} box {i} is not the model\'s')
        coats = [name] + ([name + '_young'] if base in CALLOW else [])
        for coat in coats:
            im = Image.open(png_path(coat)).convert('RGBA')
            need(im.size == (w, h), f'{coat}.png is {im.size}, the geo says {(w, h)}')
            clear = im.getchannel('A').point(lambda a: 255 if a < 255 else 0)
            for b in bones:
                for i, c in enumerate(b.get('cubes', []), 1):
                    need(set(c['uv']) == set(FACES), f'{name}: {b["name"]} box {i} has the faces {sorted(c["uv"])}')
                    for f, r in c['uv'].items():
                        (u, v), (du, dv) = r['uv'], r['uv_size']
                        (u, du), (v, dv) = ((min(a, a + n), abs(n)) for a, n in ((u, du), (v, dv)))     # (a turned face counts back)
                        need(du > 0 and dv > 0 and u >= 0 and v >= 0 and u + du <= w and v + dv <= h,
                             f'{name}: {b["name"]} box {i} {f} looks off the texture: {r}')
                        need(clear.crop((u, v, u + du, v + dv)).getbbox() is None, f'{coat}: {b["name"]} box {i} {f} has clear pixels')
                        faces += 1
        if name in CALLOW:
            notes = young(name)[1]                  # it stops by itself if a pale box has another place on the texture
            print(f'{CALLOW[name]}: {sum(count)} of {sum(count)} boxes match the grown ant in shape and texture place; on another bone: {len(notes)}')
        if name.endswith('queen'):
            mid = feet_middle(bones)
            need(abs(mid) < 0.001, f'{name}: the middle of her feet is at z {mid}')
            z = {b['name']: b['pivot'][2] for b in bones}
            print(f'{name}: front feet at z {z["leg_l1_foot"]}, hind feet at {z["leg_l3_foot"]}, middle {mid:.4f}')
        pts = [(b['name'], p) for b in bones for c in b.get('cubes', []) for p in Box(c).corners()]

        def span(k, skip=()):
            v = [p[k] for n, p in pts if not n.startswith(skip or ('-',))]
            return max(v) - min(v)
        table.append((name, len(bones), sum(count), span(2, ('antenna',)), span(0), span(1), min(p[1] for _, p in pts)))
    print(f'{faces} faces looked at, all on their textures and none on a clear pixel; {len(table)} models, the far bones the same as the full ones')
    print(f'\n{"model":28}{"bones":>6}{"boxes":>7}{"length":>9}{"width":>9}{"height":>9}{"lowest":>9}   (model units; length without the feelers)')
    for n, k, c, z, x, y, low in table:
        print(f'{n:28}{k:6}{c:7}{z:9.2f}{x:9.2f}{y:9.2f}{low:9.2f}')


if __name__ == '__main__':
    if sys.argv[1:] not in ([], ['check']):
        raise SystemExit(__doc__)
    if not sys.argv[1:]:
        make()
    check()
