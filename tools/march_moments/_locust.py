"""The savanna locust for the driver ants' hunt: the game's own model, whole and in pieces (the same words as _cricket.py, which see).

    import _locust as lo
    c = lo.whole()                                  # an actor like da.Body, .name 'locust', c.at / c.yaw / c.lift are yours
    p = c.pose(up=-1, legs={'l3': (2, 0, 1)}, wings=lo.OPEN)       # its pose kit; c.clip('idle', t): the game's own clips
    p = c.still()                                   # as it lies dead: the end of locust_lands and the beginning of locust_cut
    p = lo.without(['hind_l', 'fan_l'], p)          # the same pose with those parts gone, pale cut faces in their places
    q = lo.piece('locust_fan_l')                    # one piece as an actor
    s = lo.where('locust_hind_l', c, p)             # where that piece is while it is part of the whole: {at, lift, turn, bones}. Take the pose BEFORE without()
    pose = lo.put(q, s)                             # puts the piece there and gives its pose (no jump from the whole to the piece)
    pose = lo.put(q, dict(at=(3, 0), yaw=40))       # or anywhere; what is not told is 0
    pose = lo.put(q, ck.mix(s, s2, k))              # softly from one place to the other

Wings: (left, right), each (open 0 to 1, up, sweep back, twist nose up[, how far the fan is behind the cover on its way up]); one for both will do.
Folded and spread are the game's own (idle, flutter_fly); in between the fan unfolds as in the game, by the bone's own size.
A piece lies flat, its long side along z, the end that was on the body at -z; it turns about its own middle: at and lift say where that lies above the ground
(lift 0: lying). SIZE[kind] = (wide, high, long), HIGH[kind]: how high its middle is; END[kind]: the cut end, as a point of the bone BONE[kind].
Stage units everywhere outside; inside the model units (S stage units each). Left is its own left, +x when it looks to -z.
"""
import functools
import io
import json
import math

from PIL import Image

import _cricket as ck
import coat_film as cf
import driver_ants as da

UNIT = .145 / 16                                    # blocks a model unit: SavannaLocustEntity.MODEL_SCALE
S = UNIT * da.PER_BLOCK                             # stage units a model unit
HIDE = ck.HIDE
LEGS = ('l1', 'l2', 'l3', 'r1', 'r2', 'r3')
ONE = (1, 1, 1)
ZERO = (0, 0, 0)
FROM = {'locust_hind_l': 'leg_l3_femur', 'locust_hind_r': 'leg_r3_femur', 'locust_leg_l': 'leg_l2_femur', 'locust_leg_r': 'leg_r2_femur', 'locust_fan_l': 'hindwing_l', 'locust_fan_r': 'hindwing_r',
        'locust_cover_l': 'forewing_l', 'locust_cover_r': 'forewing_r', 'locust_head': 'head', 'locust_belly': 'abdomen_1'}
KINDS = tuple(FROM)
STRAW = 'locust_straw'                              # a bit of dry grass: what shows the wind
for _k in ('locust', *KINDS, STRAW):
    da.SIZE[_k] = S
FLESH = None                                        # an empty corner of its texture, painted pale


# --- the model ---------------------------------------------------------------------------------------------------------
@functools.lru_cache(None)
def _geo():
    global FLESH
    g = json.loads((cf.ASSETS / 'geo/entity/savanna_locust.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
    im = Image.open(cf.ASSETS / 'textures/entity/savanna_locust.png').convert('RGBA')
    used = Image.new('L', im.size)
    for b in g['bones']:
        for c in b.get('cubes', []):
            for f in c['uv'].values():
                (u, v), (w, h) = f['uv'], f['uv_size']
                used.paste(255, (math.floor(min(u, u + w)), math.floor(min(v, v + h)), math.ceil(max(u, u + w)), math.ceil(max(v, v + h))))
    n = 12
    FLESH = next((x, y) for y in range(im.size[1] - n, -1, -2) for x in range(im.size[0] - n, -1, -2) if not used.crop((x, y, x + n, y + n)).getbbox())
    for y in range(n):
        for x in range(n):
            k = (x * 7 + y * 13 + x * y) % 5 - 2
            im.putpixel((FLESH[0] + x, FLESH[1] + y), (226 + 3 * k, 222 + 3 * k, 166 + 3 * k, 255))
    f = io.BytesIO()
    im.save(f, 'PNG')
    return g['bones'], im.size, f.getvalue()


def _pale(lo, hi):
    """A little block of plain pale flesh between two corners."""
    return {'origin': [min(a, b) for a, b in zip(lo, hi)], 'size': [abs(a - b) for a, b in zip(lo, hi)],
            'uv': {f: {'uv': [FLESH[0] + 1, FLESH[1] + 1], 'uv_size': [10, 10]} for f in ('east', 'west', 'north', 'south', 'up', 'down')}}


def _bones():
    return json.loads(json.dumps(_geo()[0]))


CUTS = {}                                           # bone: (bone it sits on, block, the way out); sunk .6 in until the part is gone


def _cuts():
    if not CUTS:
        for k in LEGS:
            b = next(b for b in _geo()[0] if b['name'] == f'leg_{k}_femur')
            w, (x, y, z), r = (1 if k[0] == 'l' else -1), b['pivot'], .8 if k[1] == '3' else .45
            x = w * {'1': 2.98, '2': 2.98, '3': 2.36}[k[1]]
            CUTS['cut_' + k] = ('abdomen_1' if k[1] == '3' else 'body', ((x - .06 * w, y - r, z - r), (x + .06 * w, y + r, z + r)), (w, 0, 0))
        CUTS['cut_neck'] = ('body', ((-1.6, 5.6, -11.2), (1.6, 10.3, -11.12)), (0, 0, -1))
        CUTS['cut_waist'] = ('body', ((-1.5, 5.3, -1.36), (1.5, 9.7, -1.28)), (0, 0, 1))
    return CUTS


OF = {'hind_l': ('leg_l3_femur', 'cut_l3'), 'hind_r': ('leg_r3_femur', 'cut_r3'), **{k: (f'leg_{k}_femur', 'cut_' + k) for k in ('l1', 'l2', 'r1', 'r2')},
      'head': ('head', 'cut_neck'), 'belly': ('abdomen_1', 'cut_waist'), 'fan_l': ('hindwing_l', None), 'fan_r': ('hindwing_r', None), 'cover_l': ('forewing_l', None), 'cover_r': ('forewing_r', None)}


def _whole():
    out = _bones()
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
        self.rest = {b['name']: tuple(b.get('rotation') or ZERO) for b in bones}

    def matrices(self, pose, hidden=None):
        """What is hidden under the ground is a point in the air here: not drawn, and out of the check's way."""
        out = super().matrices(pose, hidden)
        return [[0] * 9 + [self.at[0], 90, self.at[1]] if m and m[10] < -400 else m for m in out]

    def matrix(self, bone, pose):
        """(turn as rows, offset) of a bone, its own size left out: stage point = turn * model point * S + offset."""
        o = self.world(bone, ZERO, pose)
        return da.tr([da.mk.unit(da.sub(self.world(bone, e, pose), o)) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]), o

    def lowest(self, pose, only=None):
        """How low its lowest corner is, stage units."""
        if not hasattr(self, 'cs'):
            self.cs = [(b['name'], [c for u in b['cubes'] for c in u['c']]) for b in self.data()['bones']]
        return min(m[1] * c[0] + m[4] * c[1] + m[7] * c[2] + m[10] for (n, cs), m in zip(self.cs, self.matrices(pose)) if m and (not only or n in only) for c in cs)


def slerp(a, b, k):
    """Between two turns (rows), the short way."""
    d = da.mul(b, da.tr(a))
    ang = math.acos(max(-1.0, min(1.0, (d[0][0] + d[1][1] + d[2][2] - 1) / 2)))
    ax = [d[2][1] - d[1][2], d[0][2] - d[2][0], d[1][0] - d[0][1]]
    if ang < 1e-4 or da.mk.vlen(ax) < 1e-6:
        return b if k >= .5 else a
    return da.mul(ck._about(da.mk.unit(ax), ang * k), a)


# --- wings: the game's folded ones, and spread ones in words (its left side; the right one is the mirror) --------------------
FOLDED = {'forewing': ((-83.0, -91.0, 3.0), (-.8, .4, .5), ONE), 'hindwing': ((-83.0, -91.0, 3.0), (-.7, -.6, -.9), (.76, .46, .08))}
SHUT, OPEN = (0, 0, 0, 0), (1, 12, 6, 4)            # open: as swarm_glide


def wing(s, open_, up=0.0, sweep=0.0, twist=0.0, late=0.0):
    """The four bones of one side's wings."""
    w, out = (1 if s == 'l' else -1), {}
    flip = lambda r: (r[0], w * r[1], w * r[2])  # noqa: E731
    for n, k0, lift in (('forewing', open_, up), ('hindwing', min(1.0, max(0.0, open_ * 1.25 - .25)), up - late - 3)):
        (r0, p0, s0), k = FOLDED[n], k0
        turn = da.euler(slerp(da.rot(r0), da.rot((twist, -sweep, -lift)), k)) if 0 < k < 1 else (r0 if k <= 0 else (twist, -sweep, -lift))
        size = tuple(a + (1 - a) * k for a in s0)
        out[f'{n}_{s}'] = (flip(turn), (w * p0[0] * (1 - k), p0[1] * (1 - k), p0[2] * (1 - k)), size)
        bend = -.22 * lift * k if n == 'forewing' else -.10 * lift * k
        out[f'{n}_{s}_tip'] = (flip((0, -1 * (1 - k), -bend + (1 - k if n == 'forewing' else 0))), ZERO, size if n == 'hindwing' else ONE)
    return out


class Locust(Thing):
    """pose(): in its own model units and degrees, words as in Ant.pose and _cricket.Cricket.pose."""

    def __init__(self, label='locust'):
        super().__init__('locust', _whole(), label)
        self.hip, self.knee, self.ankle, self.tiptoe = {}, {}, {}, {}
        for k in LEGS:
            f, t, e = f'leg_{k}_femur', f'leg_{k}_tibia', f'leg_{k}_tarsus'
            c = next(b for b in self.bones if b['name'] == e)['cubes'][0]
            w = 1 if k[0] == 'l' else -1
            end = (c['origin'][0] + (c['size'][0] if w > 0 else 0), c['origin'][1], c['origin'][2] + c['size'][2] / 2)
            for d, b in ((self.hip, f), (self.knee, t), (self.ankle, e)):
                d[k] = list(self.model.world(b, tuple(self.pivot[b]), {}))
            self.tiptoe[k] = list(self.model.world(e, end, {}))
        self.end = {k: tuple(v) for k, v in self.tiptoe.items()}

    _at = ck.Cricket._at

    def pose(self, up=0.0, slide=(0.0, 0.0), pitch=0.0, yaw=0.0, roll=0.0, head=ZERO, belly=ZERO, wings=SHUT, jaws=0.0, feelers=(ZERO, ZERO), legs=None, tips=None, toes=None, poles=None):
        """up, slide (left, forward): the body. pitch nose up, yaw to its left, roll. head, belly: (up, to its left, roll), belly shared by its three parts.
        feelers: (left, right), each (up, outwards, droop of the outer half: + down). legs: {leg: (left, up, forward)} where the foot's tip is, from where the model
        stands; tips: {leg: stage point} instead (what holds it says where). toes: {leg: degrees the last piece points down}. poles: {leg: (left, up, forward)} the way the knee goes."""
        def t(r):
            return (-r[0], -r[1], r[2])
        p = {'body': (t((pitch, yaw, roll)), (slide[0], up, -slide[1]), ONE), 'head': (t(head), ZERO, ONE)}
        for n, k in ((1, .45), (2, .3), (3, .25)):
            p[f'abdomen_{n}'] = (t([v * k for v in belly]), ZERO, ONE)
        both = wings if isinstance(wings[0], (tuple, list)) else (wings, wings)
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            u, o, d = feelers[i]
            p[f'antenna_{s}'] = ((-u, -w * o, 0), ZERO, ONE)
            p[f'antenna_{s}_tip'] = ((d, -w * .2 * o, 0), ZERO, ONE)
            p[f'mandible_{s}'] = ((0, 0, w * jaws), ZERO, ONE)
            p.update(wing(s, *both[i]))
        self.missed = {}
        o = self.model.world('body', ZERO, p)
        rp = da.tr([da.sub(self.model.world('body', e, p), o) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])
        for k in LEGS:
            n = f'leg_{k}_'
            w = 1 if k[0] == 'l' else -1
            if tips and k in tips:
                goal = self._at(tips[k])
            else:
                dx, dy, dz = (legs or {}).get(k, ZERO)
                goal = [self.tiptoe[k][0] + dx, self.tiptoe[k][1] + dy, self.tiptoe[k][2] - dz]
            hip = list(self.model.world('body', tuple(self.pivot[n + 'femur']), p))
            a0, b0, c0 = da.sub(self.knee[k], self.hip[k]), da.sub(self.ankle[k], self.knee[k]), da.sub(self.tiptoe[k], self.ankle[k])
            swing = math.degrees(math.atan2(goal[0] - hip[0], goal[2] - hip[2]) - math.atan2(self.tiptoe[k][0] - self.hip[k][0], self.tiptoe[k][2] - self.hip[k][2]))
            flat = da.mk.unit([goal[0] - hip[0], 0, goal[2] - hip[2]])
            r3 = da.mul(ck._about([flat[2], 0, -flat[0]], math.radians((toes or {}).get(k, 0))), da.rot((0, swing, 0)))
            c1 = da.app(r3, c0)
            la, lb = da.mk.vlen(a0), da.mk.vlen(b0)
            pole = (poles or {}).get(k)
            pole = [pole[0], pole[1], -pole[2]] if pole else [flat[0] * .2 + .05 * w, 1.0, flat[2] * .2]
            knee, foot, miss = da.mk.two_bone(hip, la, lb, da.sub(goal, c1), pole, reach=.99)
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
                p[n + part] = (tuple(a - b for a, b in zip(da.euler(m), self.rest[n + part])), ZERO, ONE)
            self.end[k] = tuple(self.place([a + b for a, b in zip(foot, c1)]))
        return p

    def still(self, **more):
        """Dead: on its belly, wings spread on the ground. The end of locust_lands, the beginning of locust_cut."""
        return self.pose(**{**STILL, **more})

    def clip(self, name, t):
        return cf.clip_pose(_clips()[name], t)


# as it lies: belly on the ground, the big legs drawn out straight behind, wings sunk open to both sides
STILL = dict(up=-4.15, pitch=0.0, roll=1.5, head=(-9, 4, -3), belly=(3, -4, 0), feelers=((-14, 34, 16), (-20, 26, 20)), jaws=9, wings=((1, -9.0, 14, 2, 1), (1, -10.0, 22, 2, 1)),
             legs={'l1': (3.2, 0, 1.6), 'r1': (-3.0, 0, .4), 'l2': (3.0, 0, -.6), 'r2': (-3.4, 0, -1.4), 'l3': (5.0, 0, -8.6), 'r3': (-4.0, 0, -9.2)})


@functools.lru_cache(None)
def _clips():
    return json.loads((cf.ASSETS / 'animations/entity/savanna_locust.animation.json').read_text(encoding='utf-8'))['animations']


def whole(label='locust'):
    return Locust(label)


def without(parts, pose):
    """The pose with these parts gone and their cut faces showing."""
    p = dict(cf.as_lab(pose))
    for n in parts:
        bone, cut = OF[n.replace('locust_', '')]
        p[bone] = (p.get(bone, (ZERO,))[0], (0, HIDE, 0), ONE)
        if cut:
            p[cut] = (ZERO, tuple(.6 * v for v in _cuts()[cut][2]), ONE)
    return p


# --- the pieces --------------------------------------------------------------------------------------------------------
KNEE = {'locust_hind_l': 84.0, 'locust_hind_r': 84.0, 'locust_leg_l': 40.0, 'locust_leg_r': 40.0}         # how much a leg is bent as it lies
SHIFT, HIGH, SIZE, END, BONE = {}, {}, {}, {}, dict(FROM)


@functools.lru_cache(None)
def _piece(kind):
    """The bones of a piece, as json: one new bone 'piece' at its middle, the part's own bones on it."""
    src, top = {b['name']: b for b in _whole()}, FROM[kind]
    root, model = {'name': 'piece', 'pivot': [0, 0, 0]}, cf.lab.Model('driver_ant_piece', bones=_whole())
    bs = [b for n, b in src.items() if top in model.chain(n) and not n.startswith('cut_')]
    b0, w = bs[0], -1 if '_r' in top[-2:] or top.startswith('leg_r') else 1
    b0['parent'] = 'piece'
    if 'leg' in top:                                # flat on its side, thigh end to -z
        c = b0['cubes'][0]
        x = c['origin'][0] if w > 0 else c['origin'][0] + c['size'][0]
        (_, y, z), (_, sy, sz) = c['origin'], c['size']
        END[kind] = (x, y + sy / 2, z + sz / 2)
        b0['cubes'].append(_pale((x - .07 * w, y + .15, z + .15), (x, y + sy - .15, z + sz - .15)))
        bs[1]['rotation'], b0['rotation'] = [0, 0, w * KNEE[kind]], [0, 0, 0]
        m = cf.lab.Model('driver_ant_piece', bones=[root, *bs])
        e = bs[2]['cubes'][0]
        tip = m.world(bs[2]['name'], (e['origin'][0] + (e['size'][0] if w > 0 else 0), e['origin'][1], z), {})
        a = da.mk.unit([tip[0] - b0['pivot'][0], tip[1] - b0['pivot'][1], 0])
        b0['rotation'] = list(da.euler(da.mul(da.tr([(0, 0, 1), (-1, 0, 0), (0, 1, 0)]), [a, da.cross((0, 0, 1), a), (0, 0, 1)])))
    elif 'wing' in top:                             # flat, its root to -z
        b0['rotation'] = [0, -w * 90, 0]
        END[kind] = tuple(b0['pivot'])
    else:
        z = {'head': -10.5, 'abdomen_1': -1.7}[top]
        END[kind] = (0, 7.9, z)
        b0['rotation'] = [0, 180, 0] if top == 'head' else [0, 0, 0]
        b0['cubes'].append(_pale((-1.7, 7.2, z - .05), (1.7, 10.6, z + .05)) if top == 'head' else _pale((-1.45, 5.3, z - .1), (1.45, 9.8, z)))
    m = cf.lab.Model('driver_ant_piece', bones=[root, *bs])
    pts = [m.world(n, p, {}) for n, cs, _ in m.cubes if 'antenna' not in n for p in cs]
    lo, hi = [min(p[i] for p in pts) for i in range(3)], [max(p[i] for p in pts) for i in range(3)]
    d = [(lo[0] + hi[0]) / 2, lo[1], (lo[2] + hi[2]) / 2]
    for b in bs:
        # the top bone turns about its own place: what lies under it keeps its numbers, only the place itself is moved
        for q in (b['pivot'], *(v for c in b.get('cubes', []) for v in (c['origin'], c.get('pivot')) if v)):
            q[:] = [p - v for p, v in zip(q, d)]
    END[kind] = tuple(p - v for p, v in zip(END[kind], d))
    high = (hi[1] - lo[1]) / 2
    root['pivot'] = [0, high, 0]
    SHIFT[kind], HIGH[kind], SIZE[kind] = d, high * S, tuple((b - a) * S for a, b in zip(lo, hi))
    return json.dumps([root, *bs])


def piece(kind, label=None):
    if kind == STRAW:
        HIGH[kind] = .15 * S
        c, f = _pale((-.2, 0, -2.6), (.2, .3, 2.6)), next(b for b in _bones() if b['name'] == 'hindwing_l')['cubes'][0]['uv']['up']
        c['uv'] = {k: {'uv': [f['uv'][0] + f['uv_size'][0] / 2, f['uv'][1] + f['uv_size'][1] / 2], 'uv_size': [1, 1]} for k in c['uv']}      # (yellow as its fan)
        return Thing(kind, [{'name': 'piece', 'pivot': [0, .15, 0], 'cubes': [c]}], label or kind)
    return Thing(kind, json.loads(_piece(kind)), label or kind)


_geo()
for _k in KINDS:
    _piece(_k)
_PROTO = {}


def words(turn, middle, kind, bones):
    """A place in all the words a scene may want."""
    return {'at': (middle[0], middle[2]), 'lift': middle[1] - HIGH[kind], 'turn': turn, 'bones': bones, 'yaw': math.degrees(math.atan2(-turn[2][0], turn[0][0]))}


def where(kind, actor, pose):
    """Where this piece of the whole is now."""
    pose = cf.as_lab(pose)
    proto = _PROTO.setdefault(kind, piece(kind))
    top = FROM[kind]
    turn = da.mul(actor.matrix(top, pose)[0], da.tr(da.rot(proto.rest[top])))
    hip = actor.world(top, actor.pivot[top], pose)
    bones = {}
    for b in proto.pivot:
        if b == 'piece':
            continue
        r, q, z = pose.get(b, (ZERO, ZERO, ONE))
        if b == top:
            if z != ONE:
                bones[b] = (ZERO, ZERO, z)
            continue
        bones[b] = (tuple(x + y - o for x, y, o in zip(r, actor.rest[b], proto.rest[b])), q, z)
    mid = da.sub((0, HIGH[kind] / S, 0), proto.pivot[top])
    return words(turn, [a + S * b for a, b in zip(hip, da.app(turn, mid))], kind, bones)


def put(actor, s):
    """Puts a piece at a place (from where(), ck.mix() or just {at, lift, yaw, pitch, roll, bones}) and gives its pose."""
    turn = s.get('turn') or ck.turned(s.get('yaw', 0), s.get('pitch', 0), s.get('roll', 0))
    yaw = math.degrees(math.atan2(-turn[2][0], turn[0][0]))
    actor.at, actor.lift, actor.yaw = tuple(s.get('at', (0, 0))), s.get('lift', 0.0), yaw
    # the turn that is left over goes on the bone (any turn, also upright ones)
    return {'piece': (da.euler(da.mul(da.tr(ck._yaw(yaw)), turn)), ZERO, ONE), **(s.get('bones') or {})}


def held(actor, pose_bones, turn, point, at):
    """A piece turned like this with its own point (bone, place in the model) exactly at a stage point: its pose."""
    p = put(actor, dict(turn=turn, bones=pose_bones, at=(0, 0), lift=0))
    q = actor.world(*point, p)
    actor.at, actor.lift = (at[0] - q[0], at[2] - q[2]), at[1] - q[1]
    return p


def bend(kind, knee=0.0, ankle=0.0):
    """Bones of a leg piece: folded (+) or opened (-) this much more than it lies."""
    n, w = FROM[kind][:7], 1 if FROM[kind][4] == 'l' else -1
    return {n + 'tibia': ((0, 0, w * knee), ZERO, ONE), n + 'tarsus': ((0, 0, w * ankle), ZERO, ONE)}


def crook(p, k=1.0):
    """The ant it kicked has a bent feeler from then on (her right one): so one knows her again."""
    b = f"antenna_{da.SIDE['r']}_2"
    v = p.get(b, (ZERO, ZERO, ONE))
    p[b] = (tuple(x + (y - x) * k for x, y in zip(v[0], (62, 58, 0))), *v[1:])
    return p


def hidden():
    return {'piece': (ZERO, (0, HIDE, 0), ONE)}


# --- for the film's stage ----------------------------------------------------------------------------------------------
def stage_model(kind):
    """As model(name) in tools/moving_house_stage_test.py gives it for an ant."""
    b = whole() if kind == 'locust' else piece(kind)
    d = b.data()
    for out, src in zip(d['bones'], b.bones):
        out['pivot'], out['parent'], out['rotation'] = src['pivot'], src.get('parent'), src.get('rotation')
    d['unit'] = UNIT
    return d
