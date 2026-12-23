"""The field cricket for the hunt's three moments (cricket_caught, cricket_cut, cricket_team/cricket_leg): the game's own model, whole and in pieces.

    import _cricket as ck
    c = ck.whole()                                  # an actor like da.Body, .name 'cricket', c.at / c.yaw / c.lift are yours
    p = c.pose(up=-1, legs={'l3': (2, 0, 1)})       # its pose kit, much like Ant.pose; c.clip('idle', t): the game's own clips
    p = c.still()                                   # as it lies dead: the end of cricket_caught and the beginning of cricket_cut
    p = ck.without(['hind_l', 'head'], p)           # the same pose with those parts gone, pale cut faces in their places
    q = ck.piece('cricket_hind_l')                  # one piece as an actor
    s = ck.where('cricket_hind_l', c, p)            # where that piece is while it is part of the whole: {at, lift, yaw, pitch, roll, turn, bones}
    pose = ck.put(q, s)                             # puts the piece there and gives its pose (no jump from the whole to the piece)
    pose = ck.put(q, dict(at=(3, 0), yaw=40))       # or anywhere; what is not told is 0
    pose = ck.put(q, ck.mix(s, s2, k))              # softly from one place to the other, the short way round (s2 from ck.where or a dict)

Parts for without(): 'hind_l', 'hind_r', 'l1', 'l2', 'r1', 'r2', 'head', 'chest', 'belly' (the kinds' own names do too, except 'cricket_leg').
where('cricket_leg', c, p, 'r1'): which of the four small legs (l1 when not told). Take the pose BEFORE without() for where().
A piece: its middle at x 0 z 0, underside at y 0 as it lies, long side along z (head end, thigh end: -z). It turns about its own middle: at and lift say
where that lies (lift 0: on the ground when it is not turned). SIZE[kind] = (wide, high, long) in stage units, HIGH[kind]: how high its middle is.
A leg piece lies flat on its side, a bit bent; ck.bend(kind, knee, ankle) gives bones to open or fold it (degrees added; put(..., dict(bones=...))).
Stage units everywhere outside; inside the model units (S stage units each). Left is its own left, +x when it looks to -z.
"""
import base64
import functools
import io
import json
import math

from PIL import Image

import coat_film as cf
import driver_ants as da

UNIT = .132 / 16                                    # blocks a model unit: FieldCricketEntity.MODEL_SCALE
S = UNIT * da.PER_BLOCK                             # stage units a model unit
HIDE = -2000.0                                      # what is cut off is put this far under the ground (the film's data knows no scale)
LEGS = ('l1', 'l2', 'l3', 'r1', 'r2', 'r3')
KINDS = ('cricket_hind_l', 'cricket_hind_r', 'cricket_leg', 'cricket_head', 'cricket_chest', 'cricket_belly')
for _k in ('cricket', *KINDS):
    da.SIZE[_k] = S
ONE = (1, 1, 1)
FLESH = (200, 216, 40, 40)                          # an empty corner of its texture, painted pale


# --- the model ---------------------------------------------------------------------------------------------------------
@functools.lru_cache(None)
def _geo():
    g = json.loads((cf.ASSETS / 'geo/entity/field_cricket.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
    im = Image.open(cf.ASSETS / 'textures/entity/field_cricket.png').convert('RGBA')
    u, v, w, h = FLESH
    for y in range(h):
        for x in range(w):
            k = (x * 7 + y * 13 + x * y) % 5 - 2
            im.putpixel((u + x, v + y), (222 + 3 * k, 196 + 3 * k, 158 + 3 * k, 255))
    f = io.BytesIO()
    im.save(f, 'PNG')
    return g['bones'], im.size, f.getvalue()


def _pale(lo, hi):
    """A little block of plain pale flesh between two corners."""
    u, v, w, h = FLESH
    return {'origin': [min(a, b) for a, b in zip(lo, hi)], 'size': [abs(a - b) for a, b in zip(lo, hi)],
            'uv': {f: {'uv': [u, v], 'uv_size': [16, 16]} for f in ('east', 'west', 'north', 'south', 'up', 'down')}}


def _bones():
    return json.loads(json.dumps(_geo()[0]))


def _hip(k):
    """Where a leg goes into the chest: (side, middle of the cut face)."""
    b = next(b for b in _geo()[0] if b['name'] == f'leg_{k}_femur')
    w = 1 if k[0] == 'l' else -1
    d = da.app(da.rot(b['rotation']), (w, 0, 0))
    x = 3.45 if k[1] == '3' else 3.85
    go = max(0, (x - abs(b['pivot'][0])) / abs(d[0]))
    p = [b['pivot'][i] + go * d[i] for i in range(3)]
    return w, [w * x, p[1], min(p[2], -.95) if k[1] == '3' else min(max(p[2], -7.8), -4.0)]


CUTS = {}                                           # bone: (bone it sits on, block, the way out); sunk .6 in until the part is gone


def _cuts():
    if not CUTS:
        for k in LEGS:
            w, (x, y, z) = _hip(k)
            r = .68 if k[1] == '3' else .46
            CUTS['cut_' + k] = ('chest', ((x - .06 * w, y - r, z - r), (x + .06 * w, y + r, z + r)), (w, 0, 0))
        CUTS['cut_neck'] = ('chest', ((-3.0, 3.5, -8.36), (3.0, 7.15, -8.24)), (0, 0, -1))
        CUTS['cut_waist'] = ('chest', ((-2.95, 3.0, -.31), (2.95, 6.35, -.19)), (0, 0, 1))
        CUTS['cut_belly'] = ('abdomen_1', ((-2.95, 3.0, -.56), (2.95, 6.35, -.44)), (0, 0, -1))
    return CUTS


OF = {'hind_l': ('leg_l3_femur', 'cut_l3'), 'hind_r': ('leg_r3_femur', 'cut_r3'), **{k: (f'leg_{k}_femur', 'cut_' + k) for k in ('l1', 'l2', 'r1', 'r2')},
      'head': ('head', 'cut_neck'), 'chest': ('chest', 'cut_belly'), 'belly': ('abdomen_1', 'cut_waist')}


def _whole():
    """The game's bones, but the chest's own blocks and the wing covers sit on a bone 'chest', so that they can go while the belly stays."""
    out = _bones()
    body = next(b for b in out if b['name'] == 'body')
    chest = {'name': 'chest', 'parent': 'body', 'pivot': list(body['pivot']), 'cubes': body.pop('cubes')}
    out.insert(out.index(body) + 1, chest)
    for b in out:
        if b['name'] in ('wing_l', 'wing_r'):
            b['parent'] = 'chest'
    for n, (on, box, way) in _cuts().items():
        out.append({'name': n, 'parent': on, 'pivot': [0, 0, 0], 'cubes': [_pale(*([p[i] - .6 * way[i] for i in range(3)] for p in box))]})
    return out


class Thing(da.Body):
    def __init__(self, name, bones, label):
        self.name, self.label, self.size = name, label, S
        self.at, self.yaw, self.lift, self.hidden = (0.0, 0.0), 0.0, 0.0, set()
        self.bones, (self.tw, self.th), self.png = bones, _geo()[1], _geo()[2]
        self.model = cf.lab.Model('driver_ant_' + name, bones=bones)
        self.pivot = {b['name']: list(b['pivot']) for b in bones}
        self.rest = {b['name']: tuple(b.get('rotation') or (0, 0, 0)) for b in bones}

    def matrices(self, pose, hidden=None):
        """What is hidden under the ground is a point in the air here: not drawn, and out of the check's way."""
        out = super().matrices(pose, hidden)
        return [[0] * 9 + [self.at[0], 90, self.at[1]] if m and m[10] < -400 else m for m in out]

    def matrix(self, bone, pose):
        """(turn as rows, offset) of a bone: stage point = turn * model point * S + offset."""
        o = self.world(bone, (0, 0, 0), pose)
        return da.tr([[v / S for v in da.sub(self.world(bone, e, pose), o)] for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]), o


def _yaw(a):
    return da.rot((0, a, 0))


class Cricket(Thing):
    """pose(): in its own model units and degrees, words as in Ant.pose."""

    def __init__(self, label='cricket'):
        super().__init__('cricket', _whole(), label)
        self.hip, self.knee, self.ankle, self.tiptoe = {}, {}, {}, {}
        for k in LEGS:
            f, t, e = f'leg_{k}_femur', f'leg_{k}_tibia', f'leg_{k}_tarsus'
            c = next(b for b in self.bones if b['name'] == e)['cubes'][0]
            w = 1 if k[0] == 'l' else -1
            end = (c['origin'][0] + (c['size'][0] if w > 0 else 0), c['origin'][1], c['origin'][2] + c['size'][2] / 2)
            for d, b in ((self.hip, f), (self.knee, t), (self.ankle, e)):
                d[k] = list(self.model.world(b, tuple(self.pivot[b]), {}))
            self.tiptoe[k] = list(self.model.world(e, end, {}))
        self.stands = min(p[1] for p in self.tiptoe.values())
        self.end = {k: tuple(v) for k, v in self.tiptoe.items()}

    def _at(self, p):
        """A stage point in its model units."""
        d = [(p[0] - self.at[0]) / S, (p[1] - self.lift) / S, (p[2] - self.at[1]) / S]
        return da.app(da.tr(_yaw(self.yaw)), d)

    def pose(self, up=0.0, slide=(0.0, 0.0), pitch=0.0, yaw=0.0, roll=0.0, head=(0, 0, 0), belly=(0, 0, 0), wings=0.0, jaws=0.0, palps=0.0, feelers=((0, 0, 0), (0, 0, 0)), tails=0.0,
             legs=None, tips=None, toes=None, poles=None):
        """up, slide (left, forward): the body. pitch nose up, yaw to its left, roll. head, belly: (up, to its left, roll), belly shared by its two halves.
        feelers: (left, right), each (up, outwards, droop of the outer two thirds: + down). wings: degrees lifted. tails, palps: degrees up.
        legs: {leg: (left, up, forward)} where the foot's tip is, from where the model stands; tips: {leg: stage point} instead (what holds it says where).
        toes: {leg: degrees the last piece points down}. poles: {leg: (left, up, forward)} the way the knee goes, when up is wrong."""
        def t(r):
            return (-r[0], -r[1], r[2])
        p = {'body': (t((pitch, yaw, roll)), (slide[0], up, -slide[1]), ONE), 'head': (t(head), (0, 0, 0), ONE),
             'abdomen_1': (t([v * .55 for v in belly]), (0, 0, 0), ONE), 'abdomen_2': (t([v * .45 for v in belly]), (0, 0, 0), ONE)}
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            u, o, d = feelers[i]
            p[f'antenna_{s}1'] = ((-u, -w * o, 0), (0, 0, 0), ONE)
            p[f'antenna_{s}2'] = ((.6 * d, -w * .15 * o, 0), (0, 0, 0), ONE)
            p[f'antenna_{s}3'] = ((.4 * d, -w * .1 * o, 0), (0, 0, 0), ONE)
            p[f'palp_{s}1'] = ((-palps, 0, 0), (0, 0, 0), ONE)
            p[f'mandible_{s}'] = ((0, -w * jaws, 0), (0, 0, 0), ONE)
            p[f'wing_{s}'] = ((-wings, -w * .8 * wings, 0), (0, 0, 0), ONE)
            p[f'cercus_{s}'] = ((tails, 0, 0), (0, 0, 0), ONE)
        self.missed = {}
        o = self.model.world('body', (0, 0, 0), p)
        rp = da.tr([da.sub(self.model.world('body', e, p), o) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])
        for k in LEGS:
            n = f'leg_{k}_'
            w = 1 if k[0] == 'l' else -1
            if tips and k in tips:
                goal = self._at(tips[k])
            else:
                dx, dy, dz = (legs or {}).get(k, (0, 0, 0))
                goal = [self.tiptoe[k][0] + dx, self.tiptoe[k][1] + dy, self.tiptoe[k][2] - dz]
            hip = list(self.model.world('body', tuple(self.pivot[n + 'femur']), p))
            a0, b0, c0 = da.sub(self.knee[k], self.hip[k]), da.sub(self.ankle[k], self.knee[k]), da.sub(self.tiptoe[k], self.ankle[k])
            swing = math.degrees(math.atan2(goal[0] - hip[0], goal[2] - hip[2]) - math.atan2(self.tiptoe[k][0] - self.hip[k][0], self.tiptoe[k][2] - self.hip[k][2]))
            flat = da.mk.unit([goal[0] - hip[0], 0, goal[2] - hip[2]])
            down = math.radians((toes or {}).get(k, 0))
            r3 = da.rot((0, swing, 0))
            c1 = da.app(r3, c0)
            axis = [flat[2], 0, -flat[0]]           # turning about this tips the toe down
            r3 = da.mul(_about(axis, down), r3)
            c1 = da.app(r3, c0)
            la, lb = da.mk.vlen(a0), da.mk.vlen(b0)
            pole = (poles or {}).get(k)
            pole = [pole[0], pole[1], -pole[2]] if pole else [flat[0] * .2 + .05 * w, 1.0, flat[2] * .2]
            knee, foot, miss = da.mk.two_bone(hip, la, lb, da.sub(goal, c1), pole, reach=.995)
            if abs(miss) > .05:
                self.missed[k] = round(miss, 2)
            n0, n1 = da.cross(a0, b0), da.cross(da.sub(knee, hip), da.sub(foot, knee))
            rests = [da.rot(self.rest[n + 'femur'])]
            rests.append(da.mul(rests[0], da.rot(self.rest[n + 'tibia'])))
            rests.append(da.mul(rests[1], da.rot(self.rest[n + 'tarsus'])))
            w1 = da.mul(da.mul(da.frame(da.sub(knee, hip), n1), da.tr(da.frame(a0, n0))), rests[0])
            w2 = da.mul(da.mul(da.frame(da.sub(foot, knee), n1), da.tr(da.frame(b0, n0))), rests[1])
            w3 = da.mul(r3, rests[2])
            for part, m in (('femur', da.mul(da.tr(rp), w1)), ('tibia', da.mul(da.tr(w1), w2)), ('tarsus', da.mul(da.tr(w2), w3))):
                p[n + part] = (tuple(a - b for a, b in zip(da.euler(m), self.rest[n + part])), (0, 0, 0), ONE)
            self.end[k] = tuple(self.place([a + b for a, b in zip(foot, c1)]))
        return p

    def still(self, **more):
        """Dead: on its belly, spread out, everything sunk. The end of cricket_caught, the beginning of cricket_cut."""
        kw = dict(STILL)
        kw.update(more)
        return self.pose(**kw)

    def clip(self, name, t):
        return cf.clip_pose(_clips()[name], t)

    def part(self, bone, point, pose):
        return self.world(bone, point, pose)


# as it lies: belly on the ground, legs drawn out to all sides, feelers sunk out to both sides (there is room before its face for the soldier who holds its neck)
STILL = dict(up=-1.85, pitch=0.0, roll=2.0, head=(2, 5, -2), belly=(-1, -3, 0), feelers=((-23, 48, 14), (-25, 42, 11)), jaws=8, palps=34, tails=-4,
             legs={'l1': (3.0, 0, -2.0), 'r1': (-3.2, 0, -2.2), 'l2': (2.1, 0, -1.2), 'r2': (-2.1, 0, -2.1), 'l3': (8.0, 0, -1.0), 'r3': (-6.4, 0, -3.6)})


@functools.lru_cache(None)
def _clips():
    return json.loads((cf.ASSETS / 'animations/entity/field_cricket.animation.json').read_text(encoding='utf-8'))['animations']


def _about(axis, a):
    """The turn by a (radians) round a unit axis, right-handed."""
    x, y, z = axis
    c, s, k = math.cos(a), math.sin(a), 1 - math.cos(a)
    return [[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s], [z * x * k - y * s, z * y * k + x * s, c + z * z * k]]


def whole(label='cricket'):
    return Cricket(label)


def without(parts, pose):
    """The pose with these parts gone and their cut faces showing."""
    p = dict(cf.as_lab(pose))
    for n in parts:
        bone, cut = OF[n.replace('cricket_', '')]
        r = p.get(bone, ((0, 0, 0), (0, 0, 0), ONE))
        p[bone] = (r[0], (0, HIDE, 0), ONE)
        p[cut] = ((0, 0, 0), tuple(.6 * v for v in _cuts()[cut][2]), ONE)
    return p


# --- the pieces --------------------------------------------------------------------------------------------------------
FROM = {'cricket_hind_l': 'l3', 'cricket_hind_r': 'r3', 'cricket_leg': 'l1'}
KNEE = {'cricket_hind_l': 48.0, 'cricket_hind_r': 48.0, 'cricket_leg': 38.0}         # how much a leg is bent as it lies
SHIFT, HIGH, SIZE = {}, {}, {}


def _shift(bones, d):
    for b in bones:
        b['pivot'] = [p - q for p, q in zip(b['pivot'], d)]
        for c in b.get('cubes', []):
            c['origin'] = [p - q for p, q in zip(c['origin'], d)]
            if 'pivot' in c:
                c['pivot'] = [p - q for p, q in zip(c['pivot'], d)]


def _box(bones, only=None):
    m = cf.lab.Model('driver_ant_piece', bones=bones)
    pts = [m.world(n, p, {}) for n, cs, _ in m.cubes if not only or n in only for p in cs]
    return [min(p[i] for p in pts) for i in range(3)], [max(p[i] for p in pts) for i in range(3)]


@functools.lru_cache(None)
def _piece(kind):
    """(bones as json, shift from the model's own place, middle height)."""
    src = {b['name']: b for b in _whole()}
    root = {'name': 'piece', 'pivot': [0, 0, 0]}
    if kind in FROM:
        k = FROM[kind]
        w = 1 if k[0] == 'l' else -1
        bs = [src[f'leg_{k}_{n}'] for n in ('femur', 'tibia', 'tarsus')]
        for b, n, up in zip(bs, ('leg_femur', 'leg_tibia', 'leg_tarsus'), ('piece', 'leg_femur', 'leg_tibia')):
            b['name'], b['parent'] = n, up
        c = bs[0]['cubes'][0]
        x = c['origin'][0] if w > 0 else c['origin'][0] + c['size'][0]
        y, z, sy, sz = c['origin'][1], c['origin'][2], c['size'][1], c['size'][2]
        bs[0]['cubes'].append(_pale((x - .07 * w, y + .12, z + .12), (x, y + sy - .12, z + sz - .12)))
        bs[1]['rotation'] = [0, 0, w * KNEE[kind]]
        bs[0]['rotation'] = [0, 0, 0]
        m = cf.lab.Model('driver_ant_piece', bones=[root, *bs])
        e = bs[2]['cubes'][0]
        tip = m.world('leg_tarsus', (e['origin'][0] + (e['size'][0] if w > 0 else 0), e['origin'][1], z), {})
        a = da.mk.unit([tip[0] - bs[0]['pivot'][0], tip[1] - bs[0]['pivot'][1], 0])
        n = (0, 0, 1)
        r = da.mul(da.tr([(0, 0, 1), da.cross((0, 1, 0), (0, 0, 1)), (0, 1, 0)]), [a, da.cross(n, a), n])
        bs[0]['rotation'] = list(da.euler(r))
        lo, hi = _box([root, *bs])
    else:
        names = {'cricket_head': lambda n: n == 'head' or n.startswith(('mandible', 'palp', 'antenna')), 'cricket_chest': lambda n: n in ('chest', 'wing_l', 'wing_r') or n.startswith('cut_') and n != 'cut_belly',
                 'cricket_belly': lambda n: n.startswith(('abdomen', 'cercus')) or n == 'cut_belly'}[kind]
        top = {'cricket_head': 'head', 'cricket_chest': 'chest', 'cricket_belly': 'abdomen_1'}[kind]
        bs = [b for n, b in src.items() if names(n)]
        for b in bs:
            if b['name'] == top:
                b['parent'] = 'piece'
            if b['name'].startswith('cut_'):        # a piece shows its cut faces always
                way = _cuts()[b['name']][2]
                b['cubes'][0]['origin'] = [v + .6 * q for v, q in zip(b['cubes'][0]['origin'], way)]
        if kind == 'cricket_head':
            bs[0]['cubes'].append(_pale((-3.1, 3.5, -8.15), (3.1, 7.2, -8.08)))
        lo, hi = _box([root, *bs], {'cricket_head': ('head', 'mandible_l'), 'cricket_belly': ('abdomen_1', 'abdomen_2')}.get(kind))
    d = [(lo[0] + hi[0]) / 2, lo[1], (lo[2] + hi[2]) / 2]
    _shift(bs, d)
    high = (hi[1] - lo[1]) / 2
    root['pivot'] = [0, high, 0]
    SHIFT[kind], HIGH[kind], SIZE[kind] = d, high * S, tuple((b - a) * S for a, b in zip(lo, hi))
    return json.dumps([root, *bs])


def piece(kind, label=None):
    return Thing(kind, json.loads(_piece(kind)), label or kind)


for _k in KINDS:
    _piece(_k)


def _state(turn, middle, kind, bones):
    """A place in all the words a scene may want."""
    rz = math.asin(max(-1.0, min(1.0, -turn[1][0])))
    return {'at': (middle[0], middle[2]), 'lift': middle[1] - HIGH[kind], 'yaw': math.degrees(math.atan2(-turn[2][0], turn[0][0])),
            'pitch': -math.degrees(math.atan2(turn[1][2], turn[1][1])), 'roll': math.degrees(rz), 'turn': turn, 'bones': bones}


def turned(yaw=0.0, pitch=0.0, roll=0.0):
    return da.mul(_yaw(yaw), da.rot((-pitch, 0, roll)))


_PROTO = {}


def where(kind, actor, pose, which=None):
    """Where this piece of the whole is now (which: of the four small legs)."""
    pose = cf.as_lab(pose)
    proto = _PROTO.setdefault(kind, piece(kind))
    if kind in FROM:
        k = which or FROM[kind]
        r, o = actor.matrix(f'leg_{k}_femur', pose)
        flip = k[0] != FROM[kind][0]
        hip = actor.world(f'leg_{k}_femur', actor.pivot[f'leg_{k}_femur'], pose)
        # the bone's whole turn on the stage, from the model's axes; matrix() has the bone's own rest turn in it already
        if flip:
            r = da.mul(r, [[-1, 0, 0], [0, 1, 0], [0, 0, -1]])
        turn = da.mul(r, da.tr(da.rot(proto.rest['leg_femur'])))
        bones = {}
        for n in ('tibia', 'tarsus'):
            v = pose.get(f'leg_{k}_{n}', ((0, 0, 0),))[0]
            v = [a + b for a, b in zip(v, actor.rest[f'leg_{k}_{n}'])]
            v = [-v[0], v[1], -v[2]] if flip else v
            bones['leg_' + n] = (tuple(a - b for a, b in zip(v, proto.rest['leg_' + n])), (0, 0, 0), ONE)
        mid = da.sub((0, HIGH[kind] / S, 0), proto.pivot['leg_femur'])
        return _state(turn, [a + S * b for a, b in zip(hip, da.app(turn, mid))], kind, bones)
    top = {'cricket_head': 'head', 'cricket_chest': 'chest', 'cricket_belly': 'abdomen_1'}[kind]
    turn, o = actor.matrix(top, pose)
    d = SHIFT[kind]
    mid = actor.world(top, (d[0], d[1] + HIGH[kind] / S, d[2]), pose)
    return _state(turn, mid, kind, {b: pose[b] for b in proto.pivot if b in pose and b != top and not b.startswith('cut_')})


def put(actor, s):
    """Puts a piece at a place (from where(), mix() or just {at, lift, yaw, pitch, roll, bones}) and gives its pose."""
    turn = s.get('turn') or turned(s.get('yaw', 0), s.get('pitch', 0), s.get('roll', 0))
    t = _state(turn, (0, 0, 0), actor.name, None)
    actor.at, actor.lift, actor.yaw = tuple(s.get('at', (0, 0))), s.get('lift', 0.0), t['yaw']
    return {'piece': ((-t['pitch'], 0, t['roll']), (0, 0, 0), ONE), **(s.get('bones') or {})}


def mix(a, b, k):
    """From one place to another (k 0 to 1), the short way round."""
    ta, tb = (s.get('turn') or turned(s.get('yaw', 0), s.get('pitch', 0), s.get('roll', 0)) for s in (a, b))
    d = da.mul(tb, da.tr(ta))
    ang = math.acos(max(-1.0, min(1.0, (d[0][0] + d[1][1] + d[2][2] - 1) / 2)))
    ax = [d[2][1] - d[1][2], d[0][2] - d[2][0], d[1][0] - d[0][1]]
    turn = da.mul(_about(da.mk.unit(ax), ang * k), ta) if ang > 1e-4 and da.mk.vlen(ax) > 1e-6 else (tb if k >= .5 else ta)
    line = lambda p, q: tuple(u + (v - u) * k for u, v in zip(p, q))  # noqa: E731
    ba, bb = cf.as_lab(a.get('bones') or {}), cf.as_lab(b.get('bones') or {})
    zero = ((0, 0, 0), (0, 0, 0), ONE)
    near = lambda p, q: tuple(u + ((v - u + 180) % 360 - 180) * k for u, v in zip(p, q))  # noqa: E731
    bones = {n: (near(ba.get(n, zero)[0], bb.get(n, zero)[0]), line(ba.get(n, zero)[1], bb.get(n, zero)[1]), ONE) for n in {**ba, **bb}}
    rz = math.asin(max(-1.0, min(1.0, -turn[1][0])))
    return {'at': line(a.get('at', (0, 0)), b.get('at', (0, 0))), 'lift': a.get('lift', 0) + (b.get('lift', 0) - a.get('lift', 0)) * k, 'turn': turn, 'bones': bones,
            'yaw': math.degrees(math.atan2(-turn[2][0], turn[0][0])), 'pitch': -math.degrees(math.atan2(turn[1][2], turn[1][1])), 'roll': math.degrees(rz)}


def bend(kind, knee=0.0, ankle=0.0):
    """Bones of a leg piece: folded (+) or opened (-) this much more than it lies."""
    w = 1 if FROM[kind][0] == 'l' else -1
    return {'leg_tibia': ((0, 0, w * knee), (0, 0, 0), ONE), 'leg_tarsus': ((0, 0, w * ankle), (0, 0, 0), ONE)}


# --- for the film's stage ----------------------------------------------------------------------------------------------
def stage_model(kind):
    """As model(name) in tools/moving_house_stage_test.py gives it for an ant."""
    b = whole() if kind == 'cricket' else piece(kind)
    d = b.data()
    for out, src in zip(d['bones'], b.bones):
        out['pivot'], out['parent'], out['rotation'] = src['pivot'], src.get('parent'), src.get('rotation')
    d['unit'] = UNIT
    return d
