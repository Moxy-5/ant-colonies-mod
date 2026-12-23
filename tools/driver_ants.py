"""The driver ants' stage (2026-12-22; docs/plans/driver-ants-animations.md): Astra's chosen Blockbench models as actors for
coat_film.Stage, and a pose kit in body language. The small worker, the medium worker and the soldier share one skeleton of
31 joints, so one kit poses all three.

    from driver_ants import Ant, Grub, stage
    a = Ant('soldier', at=(0, 0), yaw=20)
    pose = a.pose(pitch=18, lift=1, head=(-10, 0, 0), jaws=40, feelers=((10, 20), (0, 0)), feet={'l1': (0, 2, -1)})
    with stage([a], cams=['three']) as s: s.sheet([{a.label: pose}], 'out.png')

Stage units: the soldier's own model units, so she is filmed about 3.6 times as big as in the game, and the others to her scale.
A turn is (nose up, to her left, roll), degrees. A foot is told where to stand; the leg is solved to reach it, so a foot
that is not named stays where the model stands, whatever the body does. Left is the ant's own left. Astra's files name the
legs the other way round ("leg_l" is on the right side as she walks); SIDE below is the only place that knows.

    python tools/driver_ants.py bend OUT      the bend test: every joint, both ways, with the gaps it opens
"""
import base64
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import anim_lab as lab  # noqa: E402
import coat_film as cf  # noqa: E402
import motion_kit as mk  # noqa: E402

MODELS = cf.ROOT / 'Blockbench/Driver-ant-films/models'
SOLDIER_BLOCKS = 0.38                               # her length in the game, jaws and all
SOLDIER_UNITS = 21.77                               # the same in her model
PER_BLOCK = SOLDIER_UNITS / SOLDIER_BLOCKS          # stage units in one block
SIZE = {'soldier': 1.0, 'medium': 0.62, 'small': 0.45, 'grub': 0.72, 'grub_mature': 0.72, 'queen': 2.5}
SIDE = {'l': 'r', 'r': 'l'}                         # the ant's side -> the file's name for it
LEGS = ('l1', 'l2', 'l3', 'r1', 'r2', 'r3')


# --- small matrix helpers (rows) ---------------------------------------------------------------------------------------
def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def tr(a):
    return [list(c) for c in zip(*a)]


def app(a, v):
    return [sum(a[i][k] * v[k] for k in range(3)) for i in range(3)]


def cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def sub(a, b):
    return [p - q for p, q in zip(a, b)]


def rot(r):
    """The matrix of a file turn, by lab.turn's own rule."""
    return tr([list(lab.turn(e, r)) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])


def euler(m):
    """A matrix as a file turn (the reverse of rot)."""
    b = math.asin(max(-1.0, min(1.0, -m[2][0])))
    return (-math.degrees(math.atan2(m[2][1], m[2][2])), math.degrees(b), -math.degrees(math.atan2(m[1][0], m[0][0])))


def frame(along, normal):
    """The axes of a piece: along it, square to the leg's plane, and the third."""
    x = mk.unit(along)
    n = mk.unit(sub(normal, [c * sum(p * q for p, q in zip(normal, x)) for c in x]))
    return tr([x, n, cross(x, n)])


# --- the models --------------------------------------------------------------------------------------------------------
def read(name):
    """A Blockbench file's bones as a geo file would hold them (x mirrored, as the export does), and its texture."""
    d = json.loads((MODELS / f'{name}.bbmodel').read_text(encoding='utf-8'))
    els, groups, bones = {e['uuid']: e for e in d['elements']}, {g['uuid']: g for g in d['groups']}, []

    def turned(r):
        return [-r[0], -r[1], r[2]]

    def walk(nodes, parent):
        for n in nodes:
            if isinstance(n, str):
                e, inf = els[n], els[n].get('inflate', 0)
                c = {'origin': [-e['to'][0], e['from'][1], e['from'][2]], 'size': sub(e['to'], e['from']), 'inflate': inf, 'uv': {}}
                if any(e.get('rotation', [0])):
                    c['pivot'], c['rotation'] = [-e['origin'][0], *e['origin'][1:]], turned(e['rotation'])
                for f, face in e['faces'].items():
                    if face.get('texture') is None:
                        continue
                    a, b, u, v = face['uv']
                    c['uv'][f] = {'uv': [u, v], 'uv_size': [a - u, b - v]} if f in ('up', 'down') else {'uv': [a, b], 'uv_size': [u - a, v - b]}
                bones[parent]['cubes'].append(c)
            else:
                g = groups[n['uuid']]
                b = {'name': g['name'], 'pivot': [-g['origin'][0], *g['origin'][1:]], 'cubes': []}
                if any(g.get('rotation') or [0]):
                    b['rotation'] = turned(g['rotation'])
                if parent is not None:
                    b['parent'] = bones[parent]['name']
                bones.append(b)
                walk(n['children'], len(bones) - 1)
    walk(d['outliner'], None)
    t = d['textures'][0]
    return bones, d['resolution'], t['source']


class Body(cf.Actor):
    """An actor read from a Blockbench file."""

    def __init__(self, name, at=(0.0, 0.0), yaw=0.0, lift=0.0, label=None, size=None):
        self.name, self.label, self.size = name, label or name, size or SIZE.get(name, 1.0)
        self.at, self.yaw, self.lift, self.hidden = at, yaw, lift, set()
        self.bones, res, src = read(name)
        self.tw, self.th = res['width'], res['height']
        self.png = base64.b64decode(src.split(',', 1)[1])
        self.model = lab.Model('driver_ant_' + name, bones=self.bones)
        self.pivot = {b['name']: list(b['pivot']) for b in self.bones}

    @property
    def texture(self):                              # coat_film reads the coat from here
        png = self.png

        class Held:
            @staticmethod
            def read_bytes():
                return png
        return Held


class Grub(Body):
    def pose(self, curl=0.0, sway=0.0, head=(0, 0, 0), roll=0.0, pitch=0.0, yaw=0.0, up=0.0):
        """curl: the whole grub bent like a comma (degrees, belly inwards), sway: to the side, shared out over the folds."""
        folds = sorted(b for b in self.pivot if b.startswith('fold_'))
        out = {'body': ((-pitch, yaw, roll), (0, up, 0), (1, 1, 1)), 'head': (tuple(head), (0, 0, 0), (1, 1, 1))}
        # the folds are all children of the body, so a bend is carried along by hand: each turns about the one before it
        mid = min(range(len(folds)), key=lambda i: abs(self.pivot[folds[i]][2]))
        for way in (1, -1):
            place, turn_ = list(self.pivot[folds[mid]]), rot((0, 0, 0))
            last = folds[mid]
            chain = [f for f in (folds[mid + 1:] if way > 0 else folds[:mid][::-1] + ['head'])]
            for f in chain:
                k = 1 / max(1, len(folds) - 1)
                turn_ = mul(turn_, rot((curl * k * way, sway * k * way, 0)))
                step = app(turn_, sub(self.pivot[f], self.pivot[last]))
                place = [p + s for p, s in zip(place, step)]
                r = mul(turn_, rot(head)) if f == 'head' else turn_
                out[f] = (euler(r), tuple(sub(place, self.pivot[f])), (1, 1, 1))
                last = f
        return out


class Ant(Body):
    def __init__(self, name, **kw):
        super().__init__(name, **kw)
        self.tip, self.knee = {}, {}
        for k in LEGS:
            n = f'leg_{SIDE[k[0]]}{k[1]}'
            self.tip[k], self.knee[k] = self.pivot[n + '_foot'], self.pivot[n + '_lower']

    def _turn(self, bone, pose):
        o = self.model.world(bone, (0, 0, 0), pose)
        return tr([sub(self.model.world(bone, e, pose), o) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])

    def pose(self, up=0.0, slide=(0.0, 0.0), pitch=0.0, yaw=0.0, roll=0.0, chest=(0, 0, 0), head=(0, 0, 0), jaws=0.0, waist=(0, 0, 0),
             belly=(0, 0, 0), feelers=((0, 0), (0, 0)), tips=None, feet=None, toes=None):
        """up, slide (left, forward): where the body goes, in her own units. pitch: nose up. chest: the front half on top of that;
        waist and belly: the back end. feelers: (left, right), each (up, outwards); tips: the outer halves the same way.
        jaws: degrees each opens (one number, or left and right). feet: {leg: (left, up, forward)} from where the model stands."""
        one = (1, 1, 1)

        def t(r):                                   # (nose up, to her left, roll) as a file turn
            return (-r[0], -r[1], r[2])
        p = {'body': (t((pitch, yaw, roll)), (slide[0], up, -slide[1]), one), 'forebody': (t(chest), (0, 0, 0), one),
             'head': (t(head), (0, 0, 0), one), 'petiole': (t(waist), (0, 0, 0), one),
             'gaster_front': (t([b / 2 for b in belly]), (0, 0, 0), one), 'gaster_back': (t([b / 2 for b in belly]), (0, 0, 0), one)}
        jaws = jaws if isinstance(jaws, (tuple, list)) else (jaws, jaws)
        tips = tips or feelers
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            f = SIDE[s]
            p[f'antenna_{f}_1'] = (t((feelers[i][0], w * feelers[i][1], 0)), (0, 0, 0), one)
            p[f'antenna_{f}_2'] = (t((tips[i][0], w * tips[i][1], 0)), (0, 0, 0), one)
            p[f'mandible_{f}'] = (t((0, w * jaws[i], 0)), (0, 0, 0), one)
        self.missed = {}
        rp = self._turn('thorax', p)
        for k in LEGS:
            n = f'leg_{SIDE[k[0]]}{k[1]}'
            hip0, knee0, foot0 = self.pivot[n], self.knee[k], self.tip[k]
            dx, dy, dz = (feet or {}).get(k, (0, 0, 0))
            goal = [foot0[0] + dx, foot0[1] + dy, foot0[2] - dz]
            hip = list(self.model.world('thorax', tuple(hip0), p))
            a0, b0 = sub(knee0, hip0), sub(foot0, knee0)
            out = mk.unit([goal[0] - hip[0], 0, goal[2] - hip[2]])
            knee, foot, miss = mk.two_bone(hip, mk.vlen(a0), mk.vlen(b0), goal, [out[0] * .15, 1.0, out[2] * .15], reach=.995)
            if abs(miss) > 0.02:
                self.missed[k] = round(miss, 2)
            n0, n1 = cross(a0, b0), cross(sub(knee, hip), sub(foot, knee))
            r1 = mul(frame(sub(knee, hip), n1), tr(frame(a0, n0)))
            r2 = mul(frame(sub(foot, knee), n1), tr(frame(b0, n0)))
            swing = math.degrees(math.atan2(foot[0] - hip[0], foot[2] - hip[2]) - math.atan2(foot0[0] - hip0[0], foot0[2] - hip0[2]))
            r3 = mul(rot((0, swing, 0)), rot(((toes or {}).get(k, 0), 0, 0)))
            p[n] = (euler(mul(tr(rp), r1)), (0, 0, 0), one)
            p[n + '_lower'] = (euler(mul(tr(r1), r2)), (0, 0, 0), one)
            p[n + '_foot'] = (euler(mul(tr(r2), r3)), (0, 0, 0), one)
        return p

    def foot_gap(self, pose, feet=None):
        """How far each foot is from where it was told to stand (her own units)."""
        out = {}
        for k in LEGS:
            d = (feet or {}).get(k, (0, 0, 0))
            q = self.model.world(f'leg_{SIDE[k[0]]}{k[1]}_foot', tuple(self.tip[k]), pose)
            out[k] = math.dist(q, [self.tip[k][0] + d[0], self.tip[k][1] + d[1], self.tip[k][2] - d[2]])
        return out


CAMS = {'side': ((74, 13, 0), 17), 'three': ((46, 24, -52), 17), 'front': ((10, 10, -74), 17), 'top': ((0.1, 84, 0), 17), 'back': ((46, 26, 52), 17),
        'low': ((40, 4.5, -58), 17), 'close': ((26, 13, -36), 15),
        'quarter': ((60, 13, -42), 17), 'face': ((56, 9, -46), 17)}


def cam(name, at=(0, 2.5, 0), near=1.0):
    d, fov = CAMS[name]
    return {'from': [at[i] + d[i] * near for i in range(3)], 'to': list(at), 'fov': fov, 'fixed': True}


def stage(actors, cams=('three',), at=(0, 2.5, 0), near=1.0, size=(640, 420), black=False):
    return cf.Stage(actors, [cam(c, at, near) if isinstance(c, str) else c for c in cams], size, black=black, ground=PER_BLOCK / 16)


def bend(out):
    """Every joint, both ways, for each size; and the leg solver's own check."""
    tries = [('standing', {}), ('body low', dict(up=-1.6)), ('body high', dict(up=1.6)), ('nose up 25', dict(pitch=25, up=.8)), ('nose down 15', dict(pitch=-15)),
             ('body left 20', dict(yaw=20)), ('roll 12', dict(roll=12)), ('chest up 25', dict(chest=(25, 0, 0))), ('chest left 25', dict(chest=(0, 25, 0))),
             ('head up 30', dict(head=(30, 0, 0))), ('head down 30', dict(head=(-30, 0, 0))), ('head left 35', dict(head=(0, 35, 0))), ('head roll 20', dict(head=(0, 0, 20))),
             ('jaws 45', dict(jaws=45)), ('jaws shut', dict(jaws=-10)), ('feelers up', dict(feelers=((40, 0), (40, 0)))), ('feelers down', dict(feelers=((-40, 0), (-40, 0)))),
             ('left feeler out', dict(feelers=((0, 45), (0, -25)))), ('belly down 40', dict(belly=(40, 0, 0), waist=(10, 0, 0))), ('belly up 30', dict(belly=(-30, 0, 0))),
             ('belly left', dict(belly=(0, 30, 0), waist=(0, 10, 0))), ('left foot up', dict(feet={'l1': (0, 3, 1)})), ('wide front', dict(feet={'l1': (1.5, 0, 1), 'r1': (-1.5, 0, 1)}))]
    for name in ('small', 'medium', 'soldier'):
        a = Ant(name, size=1.0)
        poses, titles = [], []
        for word, kw in tries:
            p = a.pose(**kw)
            gap = max(a.foot_gap(p, kw.get('feet')).values())
            titles.append(word + (f'  MISSED {a.missed}' if a.missed else '') + (f'  gap {gap:.2f}' if gap > .03 else ''))
            poses.append({name: p})
        with stage([a], cams=['three']) as s:
            s.sheet(poses, Path(out) / f'bend-{name}.png', cols=6, titles=titles, scale=.55)
        print(name, [t for t in titles if 'MISSED' in t or 'gap' in t] or 'every foot where it was told')


if __name__ == '__main__':
    if len(sys.argv) == 3 and sys.argv[1] == 'bend':
        bend(sys.argv[2])
    else:
        raise SystemExit(__doc__)
