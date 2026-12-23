"""The armored ground cricket for the driver ants' fight with it (armored_fight, armored_cut, armored_home): the game's own model, whole and in pieces, and its
yellow blood as drops. It does what _cricket.py does for the field cricket, and stands on its pose kit.

    import _armored as ar
    c = ar.whole(); p = c.pose(up=-1, head=(4, 0, 0), jaws=30, belly=(2, 0, 0), legs={...}, tips={...})     # words as in _cricket.Cricket.pose
    p = ar.without(['shield', 'hind_l'], p)         # the same pose with those parts gone, pale faces where they were
    q = ar.piece('armored_shield')                  # one part as an actor
    s = ar.where('armored_shield', c, p)            # its place while it is part of the whole: {at, lift, turn, bones}; ck.mix(s, s2, k) goes from one to the other
    pose = ar.put(q, s)                             # there; `at` and `lift` say where the part's own pivot is (PIVOT[kind], model units), `turn` how it lies
    d = ar.drop('b0'); ar.place(d, (x, y, z))       # a little cube of blood with its middle there; ar.away(d): not to be seen
Stage units outside, model units (S stage units each) inside; left is its own left, +x when it looks to -z.
"""
import functools
import io
import json
import math

from PIL import Image

import _cricket as ck
import coat_film as cf
import driver_ants as da

UNIT = .160 / 16                                    # blocks a model unit: ArmoredGroundCricketEntity.MODEL_SCALE
S = UNIT * da.PER_BLOCK                             # stage units a model unit
LEGS, ONE, HIDE = ck.LEGS, ck.ONE, ck.HIDE
PIECES = {'armored_hind_l': 'leg_l3_femur', 'armored_hind_r': 'leg_r3_femur', 'armored_leg': 'leg_l1_femur', 'armored_shield': 'shield', 'armored_head': 'head',
          'armored_belly': 'abdomen', 'armored_chest': 'chest'}
KINDS = (*PIECES, 'armored_drop')
ROOM = {'armored_drop': 150}                        # how many of a kind the film's stage must have room for
for _k in ('armored', *PIECES):
    da.SIZE[_k] = S
da.SIZE['armored_drop'] = 1.0
PIVOT = {'armored_shield': (0.0, 7.6, -2.8), 'armored_head': (0.0, 5.0, -9.6), 'armored_belly': (0.0, 4.45, 7.0), 'armored_chest': (0.0, 4.65, -2.9)}
PALE, DARK, GOLD = (416, 208), (448, 208), (480, 208)      # corners of its texture nobody uses, 24 x 24, painted here


@functools.lru_cache(None)
def _geo():
    g = json.loads((cf.ASSETS / 'geo/entity/armored_ground_cricket.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
    im = Image.open(cf.ASSETS / 'textures/entity/armored_ground_cricket.png').convert('RGBA')
    for (u, v), c, w in ((PALE, (226, 204, 150), 4), (DARK, (74, 50, 34), 3), (GOLD, (226, 196, 40), 7)):
        for y in range(24):
            for x in range(24):
                k = (x * 7 + y * 13 + x * y) % 5 - 2
                im.putpixel((u + x, v + y), (*(max(0, min(255, q + w * k)) for q in c), 255))
    f = io.BytesIO()
    im.save(f, 'PNG')
    return g['bones'], im.size, f.getvalue()


def used(bones):
    """Does any face lie on the painted corners? (asked once by the check below)"""
    for b in bones:
        for c in b.get('cubes', []):
            for r in c['uv'].values():
                u, v, us, vs = *r['uv'], *r['uv_size']
                if max(u, u + us) > PALE[0] and max(v, v + vs) > PALE[1]:
                    return True
    return False


def _box(lo, hi, paint=PALE):
    return {'origin': [min(a, b) for a, b in zip(lo, hi)], 'size': [abs(a - b) for a, b in zip(lo, hi)],
            'uv': {f: {'uv': list(paint), 'uv_size': [16, 16]} for f in ('east', 'west', 'north', 'south', 'up', 'down')}}


def _side(k):
    return 1 if k[0] == 'l' else -1


def _cuts():
    """bone: (what it sits on, the pale block, the way it comes out); .6 sunk in until the part is gone."""
    out = {}
    for k in LEGS:
        w, big = _side(k), k[1] == '3'
        b = next(b for b in _geo()[0] if b['name'] == f'leg_{k}_femur')
        x, y, z = b['pivot']
        r, e = (.95, 3.60) if big else (.66, 3.60)
        z = min(z, .3) if big else z
        out['cut_' + k] = ('chest', ((w * (e - .1), y - r, z - r), (w * (e + .1), y + r, z + r)), (w, 0, 0))
    out['cut_neck'] = ('chest', ((-2.3, 5.0, -7.32), (2.3, 9.0, -7.18)), (0, 0, -1))
    out['cut_waist'] = ('chest', ((-3.3, 4.95, 1.34), (3.3, 9.3, 1.46)), (0, 0, 1))
    out['cut_belly'] = ('abdomen', ((-3.4, 5.1, .72), (3.4, 10.9, .86)), (0, 0, -1))
    out['cut_back'] = ('chest', ((-3.3, 9.28, -7.0), (3.3, 9.72, 1.2)), (0, 1, 0))
    return out


OF = {'hind_l': ('leg_l3_femur', ['cut_l3']), 'hind_r': ('leg_r3_femur', ['cut_r3']), **{k: (f'leg_{k}_femur', ['cut_' + k]) for k in ('l1', 'l2', 'r1', 'r2')},
      'head': ('head', ['cut_neck']), 'shield': ('shield', ['cut_back']), 'belly': ('abdomen', ['cut_waist']), 'chest': ('chest', ['cut_belly'])}


def _whole():
    """The game's bones; the body's blocks are shared out to a bone 'chest' (its trunk) and a bone 'shield' (the spiky saddle), so that each can come off."""
    out = json.loads(json.dumps(_geo()[0]))
    body = next(b for b in out if b['name'] == 'body')
    cubes, at = body.pop('cubes'), out.index(body) + 1
    out[at:at] = [{'name': 'chest', 'parent': 'body', 'pivot': list(body['pivot']), 'cubes': cubes[:6]}, {'name': 'shield', 'parent': 'body', 'pivot': [0, 9.6, 2.6], 'cubes': cubes[6:]}]
    for n, (on, box, way) in _cuts().items():
        out.append({'name': n, 'parent': on, 'pivot': [0, 0, 0], 'cubes': [_box(*([p[i] - .6 * way[i] for i in range(3)] for p in box))]})
    return out


class Thing(ck.Thing):
    def __init__(self, name, bones, label, size=S):
        self.name, self.label, self.size = name, label, size
        self.at, self.yaw, self.lift, self.hidden = (0.0, 0.0), 0.0, 0.0, set()
        self.bones, (self.tw, self.th), self.png = bones, _geo()[1], _geo()[2]
        self.model = cf.lab.Model('driver_ant_' + name, bones=bones)
        self.pivot = {b['name']: list(b['pivot']) for b in bones}
        self.rest = {b['name']: tuple(b.get('rotation') or (0, 0, 0)) for b in bones}

    def matrix(self, bone, pose):
        o = self.world(bone, (0, 0, 0), pose)
        return da.tr([[v / self.size for v in da.sub(self.world(bone, e, pose), o)] for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]), o


class Armored(Thing, ck.Cricket):
    def __init__(self, label='armored'):
        Thing.__init__(self, 'armored', _whole(), label)
        self.hip, self.knee, self.ankle, self.tiptoe = {}, {}, {}, {}
        for k in LEGS:
            f, t, e = f'leg_{k}_femur', f'leg_{k}_tibia', f'leg_{k}_tarsus'
            c, w = next(b for b in self.bones if b['name'] == e)['cubes'][-1], _side(k)
            end = (c['origin'][0] + (c['size'][0] if w > 0 else 0), c['origin'][1], c['origin'][2] + c['size'][2] / 2)
            for d, b in ((self.hip, f), (self.knee, t), (self.ankle, e)):
                d[k] = list(self.model.world(b, tuple(self.pivot[b]), {}))
            self.tiptoe[k] = list(self.model.world(e, end, {}))
        self.stands = min(p[1] for p in self.tiptoe.values())
        self.end = {k: tuple(v) for k, v in self.tiptoe.items()}

    def _at(self, p):
        d = [(p[0] - self.at[0]) / S, (p[1] - self.lift) / S, (p[2] - self.at[1]) / S]
        return da.app(da.tr(ck._yaw(self.yaw)), d)

    def pose(self, **kw):
        """As the field cricket's; it has one belly bone, two joints in a feeler, no palps, wings or tails. shield: the saddle by itself (up, to its left, roll)."""
        shield = kw.pop('shield', None)
        p = super().pose(**kw)
        b = kw.get('belly', (0, 0, 0))
        p['abdomen'] = ((-b[0], -b[1], b[2]), (0, 0, 0), ONE)
        for s, n in (('l', 'left'), ('r', 'right')):
            w = 1 if s == 'l' else -1
            p[f'mandible_{n}'] = ((0, 0, w * kw.get('jaws', 0.0)), (0, 0, 0), ONE)
        if shield:
            p['shield'] = ((-shield[0], -shield[1], shield[2]), (0, 0, 0), ONE)
        p = {n: v for n, v in p.items() if n in self.pivot}
        # its jaws do not go into the ground: the head comes up a little (14 degrees at most; the rest the body must do)
        if self.at[0] is not None and 'head' in p:
            if not hasattr(self, 'chin'):
                self.chin = [(b['name'], c) for b in self.data()['bones'] if b['name'].startswith('mandible') for u in b['cubes'] for c in u['c']]
            low = lambda q: min(self.world(n, c, q)[1] for n, c in self.chin)  # noqa: E731
            h, y = p['head'], low(p)
            if y < .05:
                up = lambda d: {**p, 'head': ((h[0][0] + d, *h[0][1:]), *h[1:])}  # noqa: E731
                w = 14 if low(up(4)) > y else -14
                a, b = 0.0, 1.0
                for _ in range(7):
                    m = (a + b) / 2
                    a, b = (m, b) if low(up(w * m)) < .05 else (a, m)
                p = up(w * b)
        return p

    def clip(self, name, t):
        return cf.clip_pose(_clips()[name], t)

    def joint(self, k, pose):
        """Where leg k goes into the trunk, and the way out of it there: (place, direction)."""
        a, b = (self.world('chest', (_side(k) * x, self.pivot[f'leg_{k}_femur'][1], self.pivot[f'leg_{k}_femur'][2]), pose) for x in (3.9, 5.9))
        return a, da.mk.unit(da.sub(b, a))


@functools.lru_cache(None)
def _clips():
    return json.loads((cf.ASSETS / 'animations/entity/armored_ground_cricket.animation.json').read_text(encoding='utf-8'))['animations']


def whole(label='armored'):
    return Armored(label)


def without(parts, pose):
    p = dict(cf.as_lab(pose))
    for n in parts:
        bone, cuts = OF[n]
        r = p.get(bone, ((0, 0, 0), (0, 0, 0), ONE))
        p[bone] = (r[0], (0, HIDE, 0), ONE)
        for c in cuts:
            p[c] = ((0, 0, 0), tuple(.6 * v for v in _cuts()[c][2]), ONE)
    return p


# --- the pieces --------------------------------------------------------------------------------------------------------
def _piece(kind):
    src = {b['name']: b for b in _whole()}
    top = PIECES[kind]
    pivot = list(src[top]['pivot'] if kind not in PIVOT else PIVOT[kind])
    PIVOT[kind] = tuple(pivot)

    def under(n):
        while n:
            if n == top:
                return True
            n = src[n].get('parent')
        return False
    bs = [b for n, b in src.items() if under(n) and not n.startswith('leg' if top == 'chest' else '-')]
    for b in bs:
        if b['name'] == top:
            b['parent'] = 'piece'
            b.pop('rotation', None)                 # where() gives the whole turn
        if b['name'].startswith('cut_'):
            b['cubes'][0]['origin'] = [v + .6 * q for v, q in zip(b['cubes'][0]['origin'], _cuts()[b['name']][2])]
    if kind == 'armored_shield':                    # what one sees from below: the dark hollow of the shell
        bs[0]['cubes'] += [_box((-3.9, 7.50, -7.6), (3.9, 7.66, 2.2), DARK), _box((-3.6, 9.62, 2.45), (3.6, 11.6, 2.62), PALE)]
    if kind == 'armored_head':
        bs[0]['cubes'].append(_box((-2.3, 6.2, -7.45), (2.3, 9.8, -7.30)))
    if top.startswith('leg'):
        w, c = _side(top[4]), bs[0]['cubes'][0]
        x = c['origin'][0] if w > 0 else c['origin'][0] + c['size'][0]
        bs[0]['cubes'].append(_box((x - .08 * w, c['origin'][1] + .15, c['origin'][2] + .15), (x, c['origin'][1] + c['size'][1] - .15, c['origin'][2] + c['size'][2] - .15)))
    for b in bs:
        b['pivot'] = [p - q for p, q in zip(b['pivot'], pivot)]
        for c in b.get('cubes', []):
            c['origin'] = [p - q for p, q in zip(c['origin'], pivot)]
            if 'pivot' in c:
                c['pivot'] = [p - q for p, q in zip(c['pivot'], pivot)]
    return [{'name': 'piece', 'pivot': [0, 0, 0]}, *bs]


def piece(kind, label=None):
    if kind == 'armored_drop':
        return drop(label or kind)
    ck.HIGH[kind] = 0.0
    return Thing(kind, _piece(kind), label or kind)


def where(kind, actor, pose):
    """Where this part of the whole is now, as ck.mix() and put() take it."""
    pose, top = cf.as_lab(pose), PIECES[kind]
    turn, _ = actor.matrix(top, pose)               # (its own rest turn is in it)
    if kind not in PIVOT:
        _piece(kind)
    at = actor.world(top, PIVOT[kind], pose)
    below = {n: v for n, v in pose.items() if n != top and top in actor.model.chain(n) and not n.startswith('cut_')}
    return {'at': (at[0], at[2]), 'lift': at[1], 'turn': turn, 'bones': below}


def put(actor, s):
    ck.HIGH.setdefault(actor.name, 0.0)
    return ck.put(actor, s)


def lie(q, hold, point, yaw, rise, bones, flat=False):
    """A leg piece held at hold (bone, place) at a point of the stage: from foot to hip it points along yaw and up by `rise` degrees; its knee on top, or to its side (flat)."""
    k = q.name[8:].replace('hind_l', 'l3').replace('hind_r', 'r3').replace('leg', 'l1')
    c = next(b for b in q.bones if b['name'] == f'leg_{k}_tarsus')['cubes'][0]
    end = [o + .5 * z for o, z in zip(c['origin'], c['size'])]
    p = put(q, dict(turn=[[1, 0, 0], [0, 1, 0], [0, 0, 1]], bones=bones))
    foot, knee, hip = q.world(f'leg_{k}_tarsus', end, p), q.world(f'leg_{k}_tibia', q.pivot[f'leg_{k}_tibia'], p), q.world(f'leg_{k}_femur', q.pivot[f'leg_{k}_femur'], p)
    along = da.sub(hip, foot)
    a, b = math.radians(yaw), math.radians(rise)
    to = [-math.sin(a) * math.cos(b), math.sin(b), -math.cos(a) * math.cos(b)]
    side = da.cross((0, 1, 0), to)
    turn = da.mul(da.frame(to, da.cross(to, side) if flat else side), da.tr(da.frame(along, da.cross(da.sub(knee, foot), along))))
    p = put(q, dict(turn=turn, bones=bones))
    e = q.world(*hold, p)
    q.at, q.lift = (point[0] - e[0], point[2] - e[2]), point[1] - e[1]
    return p


# --- the blood ----------------------------------------------------------------------------------------------------------
def drop(label, size=.5):
    """size: how long its side is, stage units."""
    return Thing('armored_drop', [{'name': 'piece', 'pivot': [0, 0, 0], 'cubes': [_box((-.5, -.5, -.5), (.5, .5, .5), GOLD)]}], label, size)


def place(d, p, turn=(0.0, 0.0, 0.0)):
    d.at, d.lift, d.yaw = (p[0], p[2]), p[1], turn[1]
    return {'piece': ((turn[0], 0, turn[2]), (0, 0, 0), ONE)}


def away(d):
    return place(d, (0.0, -60.0, 0.0))


# --- for the film's stage (tools/moving_house.py) ------------------------------------------------------------------------
def stage_model(kind):
    b = whole() if kind == 'armored' else piece(kind)
    d = b.data()
    for out, src in zip(d['bones'], b.bones):
        out['pivot'], out['parent'], out['rotation'] = src['pivot'], src.get('parent'), src.get('rotation')
    d['unit'] = UNIT if kind != 'armored_drop' else 1 / da.PER_BLOCK
    return d
