"""Pictures of the driver ants' home, true to scale (docs/plans/driver-ants-game/home.md): the nest of driver_ants_home.py, cube by cube,
with Astra's own ant models in it.      python tools/driver_ants_home_pictures.py OUT [side|above|days|close]     (about 20 seconds each)

Stage units here: one cube of soil (4 pixels) is 1, a block is 4. An ant is as big beside a block as in the game.
"""
import base64
import io
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_home as home  # noqa: E402
import driver_ants_walk as dw  # noqa: E402

PER = 4 / da.PER_BLOCK                              # the kit's stage units into these
X0, X1, Z0, Z1, DEEP = -11, 13, -8, 11, 7           # the piece of land shown, in blocks

# the film stage without its plain, its fog and its near light
PAGE = cf.PAGE
for old, new in (("scene.fog=new THREE.Fog(0xcfd6cc,260,900);", ""), ("gr.position.y=-0.02;scene.add(gr);", ""),
                 ("0xbfd4dc", "0xe9e4d8"), ("GPX>1?0.9:0.66", "0.92"), ("sun.position.set(-90,150,-70)", "sun.position.set(-50,130,150)"), ("cam=new THREE.PerspectiveCamera(30,W/H,1,2000)", "cam=new THREE.PerspectiveCamera(30,W/H,20,4000)")):
    assert old in PAGE, old
    PAGE = PAGE.replace(old, new)

TILES = {'soil': [(134, 92, 62), (124, 84, 56), (143, 100, 69), (117, 78, 52)], 'deep': [(112, 80, 60), (104, 73, 54), (120, 87, 66), (98, 68, 50)],
         'dug': [(206, 160, 116), (198, 152, 108), (214, 168, 124), (190, 144, 102)], 'top': [(150, 146, 84), (140, 137, 77), (159, 155, 92), (132, 129, 72)],
         'heap': [(158, 104, 68), (146, 94, 60), (170, 116, 78), (138, 88, 56)], 'wood': [(146, 122, 96), (132, 108, 84), (158, 134, 108), (120, 98, 76)],
         'ring': [(196, 164, 120), (184, 152, 110), (204, 174, 130), (176, 144, 104)], 'food': [(92, 52, 40), (120, 74, 40), (66, 44, 40), (140, 96, 60)]}
ORDER = list(TILES)


def atlas():
    r = random.Random(4)
    im = Image.new('RGB', (16, 16 * len(ORDER)))
    for i, k in enumerate(ORDER):
        for y in range(16):
            for x in range(16):
                im.putpixel((x, 16 * i + y), r.choice(TILES[k]))
    b = io.BytesIO()
    im.save(b, 'PNG')
    return 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()


class Land:
    """Cubes on the stage: {(x, y, z): kind}. Only faces that touch no other cube are drawn."""

    def __init__(self, cubes, label='land'):
        self.name = self.label = label
        self.cubes = cubes

    def data(self):
        out = []
        for (x, y, z), kind in self.cubes.items():
            uv = {}
            for f, n, u, w in (('east', (1, 0, 0), z, y), ('west', (-1, 0, 0), z, y), ('north', (0, 0, -1), x, y), ('south', (0, 0, 1), x, y),
                               ('up', (0, 1, 0), x, z), ('down', (0, -1, 0), x, z)):
                if (x + n[0], y + n[1], z + n[2]) in self.cubes:
                    continue
                k = 'soil' if kind == 'top' and f != 'up' else kind
                uv[f] = [u * 4 % 16, 16 * ORDER.index(k) + (w * 4 % 16), 4, 4]
            for a, c in (('east', 'west'), ('west', 'east')):       # the mirror swaps them
                if a in uv and c not in uv:
                    uv[c] = uv[a]
            if uv:
                out.append({'c': [[x + (k >> 2 & 1), y + (k >> 1 & 1), z + (k & 1)] for k in range(8)], 'uv': uv})
        return {'label': self.label, 'bones': [{'name': 'land', 'cubes': out}], 'tw': 16, 'th': 16 * len(ORDER), 'png': atlas()}

    def matrices(self, pose, hidden=None):
        return [[1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0]]


# ---- the land ------------------------------------------------------------------------------------------------------------------------------

def dug(keys):
    return set().union(*[p['cubes'] for p in home.parts() if p['key'] in keys]) if keys else set()


def tree():
    """The foot of a big tree: a trunk 4 blocks thick that runs out into roots; wood goes a block into the ground."""
    out = {}
    roots = [(.75, 5.2), (2.5, 5.6), (3.9, 5.4), (5.6, 5.0), (1.6, 3.4), (4.8, 3.6)]
    for x in range(-28, 28):
        for z in range(-28, 28):
            r, a = math.hypot(x + .5, z + .5), math.atan2(z + .5, x + .5) % (2 * math.pi)
            for y in range(-4, 20):
                reach = 8.0 + .35 * math.sin(5 * a)
                for way, long_ in roots:
                    off = abs((a - way + math.pi) % (2 * math.pi) - math.pi) * r
                    top = 9 * max(0, 1 - (r - 6) / (4 * long_ - 6)) ** 1.6
                    if off < 2.1 and r < 4 * long_ and y < top:
                        reach = max(reach, r + 1)
                if r <= reach:
                    out[(x, y, z)] = 'wood'
    return out


def heap(n, keep_off):
    """n cubes let fall round the door one by one: where the ring is lowest, never steeper than a cube a cube, never on the way."""
    cost = {}
    for x in range(-14, 52):
        for z in range(-32, 36):
            dx, dz = x + .5 - 20, z + .5 - 2
            r = math.hypot(dx, dz)
            if r >= 7 and (x, z) not in keep_off and not (dx > 0 and abs(dz) < 6):      # the way out is three blocks wide
                cost[(x, z)] = abs(r - 16) * .9
    h = dict.fromkeys(cost, 0)
    for _ in range(n):
        for c in sorted(cost, key=cost.get):
            if h[c] <= min(h.get((c[0] + i, c[1] + j), 0) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                h[c] += 1
                cost[c] += 1.2
                break
    return {(x, y, z): 'heap' for (x, z), top in h.items() for y in range(top)}, h


def land(keys, keep, roofs=True):
    """The piece of land with these parts dug and their soil on the heap. keep(x, z): columns to show. roofs False: nothing over a hollow."""
    air, wood = dug(keys), tree()
    cubes = {}
    near = {(x + i, y + j, z + k) for x, y, z in air for i, j, k in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))}
    clash = [c for c in wood if c in air]
    for c in clash:
        del wood[c]
    under = {}
    for x, y, z in air:
        under[(x, z)] = min(under.get((x, z), 0), y)
    for x in range(4 * X0, 4 * X1):
        for z in range(4 * Z0, 4 * Z1):
            if not keep(x, z):
                continue
            for y in range(-4 * DEEP, 0):
                c = (x, y, z)
                if c in air or not roofs and y >= under.get((x, z), 0):
                    continue
                cubes[c] = 'dug' if c in near else 'top' if y == -1 else 'deep' if y < -16 else 'soil'
    for c, k in wood.items():
        if keep(c[0], c[2]) and (roofs or c[1] < 3) and c not in air and (roofs or (c[0], c[2]) not in under):
            cubes[c] = 'ring' if not roofs and c[1] == 2 else k
    if 'larder' in keys and not roofs:             # what the hunters brought
        for c in ((2, 0, -18), (3, 0, -18), (3, 0, -17), (4, 0, -18), (5, 0, -17), (3, 1, -18), (4, 0, -16), (2, 0, -16), (4, 0, -17)):
            cubes[(c[0], c[1] - 12, c[2])] = 'food'
    small = {'door2': (31, -18), 'back': (2, 35)}
    lots = {k: len(p['cubes']) for p in home.parts() for k in [p['key']] if k in keys}
    main_ = sum(n for k, n in lots.items() if k not in small)
    off = {(x + i, z + j) for x, y, z in air if y == -1 for i in range(-3, 4) for j in range(-3, 4)} | {(c[0], c[2]) for c in wood if c[1] >= 0}
    pile, h = heap(main_, off)
    cubes.update({c: k for c, k in pile.items() if keep(c[0], c[2]) and c not in cubes and (roofs or (c[0], c[2]) not in under)})
    for k, (mx, mz) in small.items():                # a little crater each, open where they come out
        if k not in lots:
            continue
        spots = sorted(((abs(math.hypot(x - mx, z - mz) - 5) + 1.3 * y, x, y, z) for x in range(mx - 10, mx + 11) for z in range(mz - 10, mz + 11) for y in range(4)
                        if (x, z) not in off and not (k == 'door2' and x > mx and abs(z - mz) < 3) and not (k == 'back' and z > mz and abs(x - mx) < 3)))
        for _, x, y, z in spots[:lots[k]]:
            if keep(x, z) and (roofs or (x, z) not in under):
                cubes[(x, y, z)] = 'heap'
    return cubes, h, len(clash)


# ---- the ants ------------------------------------------------------------------------------------------------------------------------------

class Placed:
    """An ant (or egg, grub, pupa) at a place of the nest: x, y, z in cubes, yaw as Actor's, tilt: nose down, degrees."""
    made = 0
    LONG = {'egg': .045, 'pupa_small': .11, 'pupa_medium': .17, 'pupa_soldier': .3}          # blocks

    def __init__(self, name, x, y, z, yaw=0.0, tilt=0.0, walking=False, seed=0):
        Placed.made += 1
        r = random.Random(seed or Placed.made)
        ant = name in dw.GAITS or name.startswith('callow')
        size = {'callow_small': .45, 'callow_medium': .62, 'callow_soldier': 1.0}.get(name)
        self.a = a = da.Ant(name, size=size) if ant else da.Body(name)
        if name in self.LONG:
            lo = min(c['origin'][2] for b in a.bones for c in b.get('cubes', []))
            hi = max(c['origin'][2] + c['size'][2] for b in a.bones for c in b.get('cubes', []))
            a.size = self.LONG[name] * da.PER_BLOCK / (hi - lo)
        self.pose = {}
        if name in dw.GAITS and walking:
            v = dw.Walk.speed(a)
            self.pose = dw.Walk(a, lambda t: (0.0, -v * t, 0.0)).pose(1 + r.random())
        elif ant and name != 'queen':
            self.pose = a.pose(feelers=((r.uniform(-15, 15), r.uniform(-10, 20)), (r.uniform(-15, 15), r.uniform(-10, 20))), head=(r.uniform(-8, 6), r.uniform(-14, 14), 0))
        a.at, a.yaw, a.lift = (0, 0), 0, 0
        a.size *= PER
        self.label = a.label = f'{name}{Placed.made}'
        low = min(p[1] for m, b in zip(a.matrices(self.pose), a.data()['bones']) for q in b['cubes'] for p in [[sum(c[i] * m[3 * i + j] for i in range(3)) + m[9 + j] for j in range(3)] for c in q['c']])
        y_, t_ = math.radians(yaw), math.radians(tilt)

        def place(p):
            px, py, pz = (v * a.size for v in p)
            py -= low
            py, pz = py * math.cos(t_) + pz * math.sin(t_), pz * math.cos(t_) - py * math.sin(t_)
            return (x + px * math.cos(y_) + pz * math.sin(y_), y + py, z - px * math.sin(y_) + pz * math.cos(y_))
        a.place = place

    def data(self):
        return self.a.data()

    def matrices(self, pose, hidden=None):
        return self.a.matrices(self.pose)


WEST, EAST, NORTH, SOUTH = 90, -90, 0, 180          # yaw 0 looks toward -z; + turns her to her right, which is -x here


def crowd(n, box, y, kinds, seed, walking=.35, gap=1.1):
    """n ants strewn over a floor, not standing in each other."""
    r, out, at = random.Random(seed), [], []
    long_ = {'small': .5, 'medium': .85, 'soldier': 1.5, 'callow_small': .5, 'callow_medium': .85}
    for _ in range(4000):
        if len(out) >= n:
            break
        k = r.choice(kinds)
        x, z = r.uniform(box[0], box[1]), r.uniform(box[2], box[3])
        if all(math.dist((x, z), q[:2]) > gap * (long_[k] + q[2]) / 2 for q in at):
            at.append((x, z, long_[k]))
            out.append(Placed(k, x, y, z, r.uniform(0, 360), walking=r.random() < walking))
    return out


def ants(cut=None):
    """Everybody in the grown nest; cut(x, z): who is in what is left of the land."""
    out = []

    def put(name, x, y, z, yaw=0.0, tilt=0.0, walking=True):
        if cut is None or cut(x, z):
            out.append(Placed(name, x, y, z, yaw, tilt, walking))

    def many(n, box, *a, **k):
        for p in crowd(n, box, *a, **k):
            c = p.a.place((0, 0, 0))
            if cut is None or cut(c[0], c[2]):
                out.append(p)
    # the wide way in: down on the one side, up on the other
    for i, k in enumerate(('medium', 'medium', 'small', 'medium', 'soldier', 'medium', 'small')):
        f = 1.2 + i * 1.55
        put(k, 24 - f, -f, .8 if i % 2 else 2.9, WEST if i % 2 else EAST, 45 if i % 2 else -45)
    put('medium', 10, -12, .8, WEST)
    put('small', 9, -12, 2.8, EAST)
    # the way down
    for i, k in enumerate(('small', 'medium', 'medium', 'small', 'medium')):
        f = 1.0 + i * 2.3
        put(k, -4 - f, -12 - f, .8 if i % 2 else 2.8, WEST if i % 2 else EAST, 45 if i % 2 else -45)
    # the first hall: brood by the far wall, small ones over it
    r = random.Random(5)
    for name, n, bx in (('egg', 26, (-3.4, -1.7)), ('grub', 9, (-1.2, 1.0)), ('grub_mature', 5, (1.2, 3.0)), ('pupa_medium', 8, (3.8, 6.0)), ('pupa_small', 5, (3.6, 6.2))):
        for _ in range(n):
            put(name, r.uniform(*bx), -12, r.uniform(-3.5, -1.6), r.uniform(0, 360), walking=False)
    many(9, (-3.4, 7.2, -1.2, .4), -12, ['small', 'small', 'small', 'medium', 'callow_medium'], 11)
    many(10, (-3.4, 7.2, .6, 7.2), -12, ['small', 'medium', 'medium', 'callow_small'], 12)
    # the queen in her hall, her own round her
    put('queen', -25.0, -24, -.6, -72, walking=False)
    many(8, (-31, -28.6, -3.4, 7.2), -24, ['small', 'medium', 'small'], 13)
    many(8, (-21.3, -17, -3.4, 7.2), -24, ['small', 'medium', 'medium'], 14)
    many(12, (-28.5, -21, 3.0, 7.2), -24, ['small', 'medium', 'soldier'], 15)
    many(5, (-28.5, -21, -3.6, -2.6), -24, ['small'], 16)
    # the larder, the small tunnels
    many(4, (.6, 7.4, -15.6, -12.6), -12, ['medium', 'small'], 17)
    for z in (-10.5, -7.5, -5.5):
        put('medium' if z < -6 else 'small', 1.6 if z < -7 else 2.4, -12, z, NORTH if z < -7 else SOUTH)
    for x, k in ((-4.5, 'medium'), (-11, 'small'), (-17, 'medium'), (-22, 'small')):
        put(k, x, -24 + math.floor((x + 24) / 2) , -14, WEST)
    for x, k in ((11, 'medium'), (17, 'medium'), (21.5, 'medium'), (27.5, 'medium')):
        put(k, x, -12 + math.floor((x - 8) / 2), -18, EAST if k == 'small' else WEST)
    for z in (14, 20, 27):
        put('small', 2, -12 + math.floor((z - 12) / 2), z, SOUTH)
    # outside: soldiers at the doors, the ones that come and go
    for x, z, yaw in ((25.5, -1.4, EAST), (25.7, 5.4, EAST), (33, -20.4, EAST), (4.8, 36.6, SOUTH)):
        put('soldier', x, 0, z, yaw, walking=False)
    many(12, (27, 50, -2.2, 6), 0, ['medium', 'medium', 'small'], 18, walking=1)
    return out


# ---- the pictures ----------------------------------------------------------------------------------------------------------------------------

def camera(to, away, up, side, fov):
    """away: how far, up: degrees over the horizon, side: degrees round from +z toward +x."""
    u, s = math.radians(up), math.radians(side)
    return {'from': [to[0] + away * math.cos(u) * math.sin(s), to[1] + away * math.sin(u), to[2] + away * math.cos(u) * math.cos(s)], 'to': list(to), 'fov': fov, 'fixed': True}


def spot(cam, p, size):
    """Where a point of the stage is in the picture."""
    flip = lambda q: (-q[0], q[1], q[2])  # noqa: E731
    dot = lambda a, b: sum(i * j for i, j in zip(a, b))  # noqa: E731
    f, t, q = flip(cam['from']), flip(cam['to']), flip(p)
    n = math.dist(f, t)
    look = [(b - a) / n for a, b in zip(f, t)]
    n = math.hypot(look[0], look[2])
    right = (-look[2] / n, 0, look[0] / n)
    up = (right[1] * look[2] - right[2] * look[1], right[2] * look[0] - right[0] * look[2], right[0] * look[1] - right[1] * look[0])
    d = [b - a for a, b in zip(f, q)]
    k = size[1] / 2 / math.tan(math.radians(cam['fov'] / 2)) / dot(d, look)
    return size[0] / 2 + dot(d, right) * k, size[1] / 2 - dot(d, up) * k


def shoot(actors, cams, size):
    cf.PAGE = PAGE
    with cf.Stage(actors, cams=cams, size=size) as s:
        return s.pictures({})


def note(d, im_at, text, at, f, line=True, sub=None, f2=None):
    """A label at im_at with a line to the thing at at."""
    x, y = im_at
    w = max(d.textlength(text, font=f), d.textlength(sub, font=f2) if sub else 0)
    h = f.size + 12 + (f2.size + 4 if sub else 0)
    if line:
        ex, ey = min(max(at[0], x), x + w + 16), y if at[1] < y else y + h
        d.line([ex, ey, *at], fill=(40, 34, 28), width=2)
        d.ellipse([at[0] - 4, at[1] - 4, at[0] + 4, at[1] + 4], fill=(40, 34, 28))
    d.rounded_rectangle([x, y, x + w + 16, y + h], 5, fill=(253, 250, 242), outline=(120, 108, 92))
    d.text((x + 8, y + 4), text, font=f, fill=(36, 30, 26))
    if sub:
        d.text((x + 8, y + 6 + f.size), sub, font=f2, fill=(104, 92, 78))


def scale_bar(d, cam, size, at, f):
    a, b = spot(cam, at, size), spot(cam, (at[0] - 4, at[1], at[2]), size)
    d.line([*a, *b], fill=(36, 30, 26), width=5)
    d.text((min(a[0], b[0]), a[1] + 8), '1 block', font=f, fill=(36, 30, 26))


def head(im, title, sub):
    d = ImageDraw.Draw(im)
    d.text((28, 18), title, font=cf.font(34), fill=(36, 30, 26))
    d.text((28, 62), sub, font=cf.font(20), fill=(104, 92, 78))
    return d


ALL = [p['key'] for p in home.parts()]


def side(out):
    size = (2000, 1060)

    def keep(x, z):
        return z < 2 and z >= -36
    cubes, h, clash = land(ALL, keep)
    who = ants(lambda x, z: z < 1.9)
    print('side:', len(cubes), 'cubes', len(who), 'ants; highest heap', max(h.values()), 'cubes; wood dug away by mistake', clash)
    cam = camera((3, -8, 0), 700, 10, 0, 6.6)
    im = shoot([Land(cubes), *who], [cam], size)[0]
    d, f, g = head(im, 'The home of the driver ants, cut open from the side', 'True to scale: each little cube is 4 pixels, 64 to a block, and the ants are as big as in the game. About 110 ants when grown.'), cf.font(23), cf.font(18)
    p = lambda *q: spot(cam, q, size)  # noqa: E731
    note(d, (70, 330), 'The wide way in', p(20, -4, 1.9), f, sub='a ramp for the queen, one block wide', f2=g)
    note(d, (120, 860), 'The first hall', p(-1, -11.5, 1), f, sub='eggs, grubs, pupae; done on the first day', f2=g)
    note(d, (1000, 900), 'The way down', p(-10, -18, 1.9), f, sub='straight on, so she never turns in a tunnel', f2=g)
    note(d, (1560, 900), "The queen's hall", p(-25, -22.6, 0), f, sub='6 blocks down, dug in the first days', f2=g)
    note(d, (560, 900), 'Small tunnel to the larder', p(2, -11, -4), f, sub='half a block wide and tall', f2=g)
    scale_bar(d, cam, size, (-38, -29.5, 2), g)
    im.quantize(256).save(out / 'home-side.png', optimize=True)
    return im


def above(out):
    size = (2000, 1500)
    cubes, h, clash = land(ALL, lambda x, z: True, roofs=False)
    who = ants()
    print('above:', len(cubes), 'cubes', len(who), 'ants; highest heap', max(h.values()), 'cubes', 'in all', sum(h.values()))
    cam = camera((4, -6, 5), 900, 83, 0, 5.4)
    im = shoot([Land(cubes), *who], [cam], size)[0]
    d, f, g = head(im, 'The same home from above, with the roofs off', 'The tree is sawn off just over the ground. In the game all of this lies under grass and roots, except the doors and the soil.'), cf.font(23), cf.font(18)
    p = lambda *q: spot(cam, q, size)  # noqa: E731
    note(d, (60, 700), 'The wide way in', p(20, -3, 2), f, sub='guards at the top', f2=g)
    note(d, (760, 1200), 'The first hall', p(6.5, -12, 5), f, sub='3 by 3 blocks', f2=g)
    note(d, (1500, 1010), "The queen's hall", p(-28, -24, 4), f, sub='4 by 3 blocks, deep down', f2=g)
    note(d, (820, 150), 'The larder', p(5.5, -12, -15), f, sub='2 by 2 blocks', f2=g)
    note(d, (190, 190), "The hunters' door", p(29, -1, -19), f, sub='food goes straight to the larder', f2=g)
    note(d, (1330, 190), 'Small tunnel', p(-15, 0, -14.6), f, sub="from the larder down to the queen's hall", f2=g)
    note(d, (560, 1370), 'The back door', p(1, -1, 33), f, sub='small', f2=g)
    note(d, (60, 1130), 'The ring of dug soil', p(23, 5, 17), f, sub='42 blocks when all is dug', f2=g)
    scale_bar(d, cam, size, (-36, 0, 41), g)
    im.quantize(256).save(out / 'home-above.png', optimize=True)
    return im


def days(out):
    w, h_ = 1000, 740
    steps = [('The first day, after about 14 minutes', '20 ants. The way in and the first hall. The queen walks in.', ['way1', 'hall']),
             ('Day 2', 'The larder with its small tunnel, and the door for the hunters.', ['way1', 'hall', 'link', 'larder', 'door2']),
             ('After 2 days', "The queen's hall is done: she moves down.", ['way1', 'hall', 'link', 'larder', 'door2', 'way2', 'back', 'deep']),
             ('After 2 and a half days: all of it', 'From now on they hunt, feed and grow. 110 ants after three weeks.', ALL)]
    im = Image.new('RGB', (2 * w, 2 * h_ + 100), (233, 228, 216))
    for i, (title, sub, keys) in enumerate(steps):
        cubes, _, _ = land(keys, lambda x, z: True, roofs=False)
        cam = camera((4, -6, 5), 900, 80, 0, 5.2)
        who = [Placed('queen', 2.2, -12, 3.6, 70)] if i < 2 else [Placed('queen', -25.0, -24, -.6, -72)]
        pic = shoot([Land(cubes), *who], [cam], (w, h_))[0]
        im.paste(pic, (w * (i % 2), 100 + h_ * (i // 2)))
        d = ImageDraw.Draw(im)
        note(d, (w * (i % 2) + 20, 100 + h_ * (i // 2) + 14), title, None, cf.font(25), line=False, sub=sub, f2=cf.font(18))
    head(im, 'How it grows, with 20 ants', 'Roofs off. Only the queen is drawn. A Minecraft day is 20 minutes.')
    im.quantize(256).save(out / 'home-days.png', optimize=True)
    return im


def close(out):
    size = (1000, 640)
    cubes, _, _ = land(ALL, lambda x, z: -30 < z < 5)
    who = ants(lambda x, z: z < 4.9)
    cams = [camera((2.5, -10, 0), 90, 16, -14, 11.5), camera((-24, -22, 0), 100, 18, 10, 12.5)]
    a, b = shoot([Land(cubes), *who], cams, size)
    im = Image.new('RGB', (2000, 740), (233, 228, 216))
    im.paste(a, (0, 100))
    im.paste(b, (1000, 100))
    head(im, 'Close up: the first hall, and the queen in hers', 'Left: eggs, grubs and pupae with the small ants that tend them. Right: the queen, longer than a block.')
    im.quantize(256).save(out / 'home-close.png', optimize=True)
    return im


def main():
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for name in sys.argv[2:] or ['side', 'above', 'days', 'close']:
        globals()[name](out)


if __name__ == '__main__':
    main()
