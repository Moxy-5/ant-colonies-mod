"""The cheetah's pose kit for what it does low or standing still with its head busy: eating, panting, looking out
(2026-12-22; docs/plans/hunt-animations.md). Neon's rig (tools/cheetah_anims.CheetahRig) solves the legs; this adds what a
meal and a breath need: a mouth that goes to a place with the head turned any way, a tail that lies on the ground, ribs that
swell. A pose is a flat set of controls, so a maker blends controls, not bones, and paws and mouth stay where they are put.

    kit = Low()                                    # the game's own model
    pose = kit.pose(**{**LIE, 'mouth': (0, 7, -17), 'head': (40, 0, 35)})     # {bone: {rotation, position, scale}}

Everything is in the cheetah's own model px in front of it: +x its left, +y up, -z ahead; 16 px a block at size 1 (the game
draws it at 0.9). Turns are (pitch, yaw, roll) in degrees: pitch + nose down, yaw + to its right,
roll + the top of it tips to its left (so its right cheek turns down onto the meat).

controls (all may be left out: standing at ease)
  body (x, y, z), body_r           the whole trunk moved and turned
  waist, chest, hips               each turned against the one before
  mouth (x, y, z)                  where its mouth goes (between its fangs); the neck reaches for it. None: neck, neck2 turn it
  neck, neck2                      the neck's two pieces turned against the chest (only without mouth)
  twist (a, b)                     each piece turned about its own length, + to its right: its share of a far look (with mouth)
  head                             the head's turn in the WORLD, whatever the body under it does
  fl, fr, bl, br                   (x, y, z) from each paw's own standing place; y 0 is flat on the ground
  fl_r .. br_r                     that paw's turn in the world
  elbow_l, elbow_r                 which way each elbow points (x, y, z)   knee_l, knee_r: each knee
  hock_l, hock_r                   how flat the hind foot lies (18 standing, 80 along the ground)
  jaw, tongue, tongue_out          jaw open in degrees (about 38 most), tongue's pitch, tongue longer (0 to 1)
  blink, look, brow                eyes shut 0 to 1; pupils (x, y); brows down (0 to 0.1)
  ear_l, ear_r                     (back, out) in degrees: (0, 0) up and forward, (25, 20) laid back
  tail                             (yaw at its root, curl a piece, lift): lying on the ground when lift is 0, + lifts it
  tail_up                          six more degrees of lift, one a piece (a flick of the tip)
  breath, gut                      -1 out .. 1 in: how far the ribs swell, and the belly (gut None: with the ribs); up to 1.8 when it is blown
  claws                            0 to 1
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(ROOT / 'tools'))
from cheetah_anims import CheetahRig  # noqa: E402
from model_parts import aim, euler, mat_mul, mat_vec, rot, transpose, vadd, vlen, vsub  # noqa: E402
from motion_kit import two_bone  # noqa: E402

ASSETS = ROOT / 'savanna/src/main/resources/assets/antcolonies'
MOUTH = [0.0, 15.95, -14.9]           # between the fangs (model px, at rest)
SPINE = ('root', 'body', 'waist', 'chest', 'hips')

STAND = {
    'body': (0, 0, 0), 'body_r': (0, 0, 0), 'waist': (0, 0, 0), 'chest': (0, 0, 0), 'hips': (0, 0, 0),
    'mouth': None, 'neck': (0, 0, 0), 'neck2': (0, 0, 0), 'twist': (0, 0), 'head': (0, 0, 0),
    'fl': (0, 0, 0), 'fr': (0, 0, 0), 'bl': (0, 0, 0), 'br': (0, 0, 0),
    'fl_r': (0, 0, 0), 'fr_r': (0, 0, 0), 'bl_r': (0, 0, 0), 'br_r': (0, 0, 0),
    'elbow_l': (0.14, 0, 1), 'elbow_r': (-0.14, 0, 1), 'knee_l': (0.14, 0, -1), 'knee_r': (-0.14, 0, -1),
    'hock_l': 18.0, 'hock_r': 18.0,
    'jaw': 0.0, 'tongue': 0.0, 'tongue_out': 0.0, 'blink': 0.0, 'look': (0, 0), 'brow': 0.0,
    'ear_l': (0, 0), 'ear_r': (0, 0), 'tail': (0, 0, 40), 'tail_up': (0, 0, 0, 0, 0, 0), 'breath': 0.0, 'gut': None, 'claws': 0.0,
}
# flat on its belly, elbows down, hind feet tucked beside it: how a cheetah lies at a kill
LIE = {**STAND, 'body': (0, -8.6, 0), 'body_r': (0, 0, 0), 'hips': (-3, 0, 0),
       'mouth': None, 'neck': (4, 0, 0), 'neck2': (2, 0, 0),
       'fl': (0.7, 0, -5.4), 'fr': (-0.7, 0, -5.4), 'elbow_l': (0.35, -0.2, 1), 'elbow_r': (-0.35, -0.2, 1),
       'bl': (1.5, 0, -4.6), 'br': (-1.5, 0, -4.6), 'knee_l': (0.75, 0.55, -1), 'knee_r': (-0.75, 0.55, -1),
       'hock_l': 82.0, 'hock_r': 82.0, 'tail': (16, 9, 0)}


def mix(a, b, k):
    """Controls part way (k, 0 to 1) from a to b."""
    out = {}
    for name in {**a, **b}:
        x, y = a.get(name, STAND.get(name)), b.get(name, STAND.get(name))
        if x is None or y is None:
            out[name] = x if k < 0.5 else y
        elif isinstance(x, (tuple, list)):
            out[name] = tuple(u + (v - u) * k for u, v in zip(x, y))
        else:
            out[name] = x + (y - x) * k
    return out


def about(v, deg):
    """The turn by deg about v."""
    n, a = vlen(v), math.radians(deg)
    x, y, z = (q / n for q in v)
    k, s, u = math.cos(a), math.sin(a), 1 - math.cos(a)
    return [[k + x * x * u, x * y * u - z * s, x * z * u + y * s], [y * x * u + z * s, k + y * y * u, y * z * u - x * s],
            [z * x * u - y * s, z * y * u + x * s, k + z * z * u]]


class Low:
    def __init__(self):
        geo = json.loads((ASSETS / 'geo/entity/cheetah.geo.json').read_text(encoding='utf-8'))
        self.bones = geo['minecraft:geometry'][0]['bones']
        self.rig = CheetahRig(self.bones)
        self.piv = self.rig.piv
        self.miss = 0.0                # how far short of its place the last pose's mouth fell (px)

    def pose(self, **controls):
        c = {**STAND, **controls}
        unknown = set(c) - set(STAND)
        if unknown:
            raise ValueError(f'no such control: {sorted(unknown)}')
        p = {'root': {'rotation': [0, 0, 0], 'position': [0, 0, 0]},
             'body': {'position': list(c['body']), 'rotation': list(c['body_r'])}}
        for b in ('waist', 'chest', 'hips'):
            p[b] = {'rotation': list(c[b])}
        self._neck(p, c)
        targets = {}
        for tag, el in (('fl', 'elbow_l'), ('fr', 'elbow_r')):
            f = self.rig.fore[tag]
            r = c[tag + '_r']
            targets[tag] = {'pos': vadd([f['rest_x'], f['rest_y'], f['rest_z']], c[tag]), 'pole': list(c[el]),
                            'toe': r[0], 'paw_yaw': r[1], 'paw_roll': r[2]}
        for tag, kn, hk in (('bl', 'knee_l', 'hock_l'), ('br', 'knee_r', 'hock_r')):
            h = self.rig.hind[tag]
            r = c[tag + '_r']
            targets[tag] = {'pos': vadd([h['rest_x'], h['rest_y'], h['rest_z']], c[tag]), 'pole': list(c[kn]),
                            'hock': c[hk], 'yaw': r[1], 'toe': r[0], 'paw_yaw': r[1], 'paw_roll': r[2]}
        self.rig.solve_legs(p, targets)
        self._face(p, c)
        self._tail(p, c)
        k = c['breath']
        p['ribs'] = {'scale': [1 + 0.075 * k, 1 + 0.045 * k, 1.0]}
        g = k if c['gut'] is None else c['gut']
        p['belly'] = {'scale': [1 + 0.05 * g, 1 + 0.04 * g, 1.0]}
        self.rig.set_claws(p, *(c['claws'],) * 4)
        return p

    def _neck(self, p, c):
        mats, origs = self.rig.fk_world(p, SPINE)
        mc = mats['chest']
        head = euler(c['head'])
        nb, nu, hd = (self.piv[n] for n in ('neck_base', 'neck_upper', 'head'))
        self.miss = 0.0
        if c['mouth'] is None:
            r1, r2 = list(c['neck']), list(c['neck2'])
            m2 = mat_mul(mat_mul(mc, euler(r1)), euler(r2))
        else:
            want = vsub(c['mouth'], mat_vec(head, vsub(MOUTH, hd)))
            root = self.rig.world_pt(mats, origs, 'chest', nb)
            v1, v2 = vsub(nu, nb), vsub(hd, nu)
            j, e, _ = two_bone(root, vlen(v1), vlen(v2), want, mat_vec(mc, [0, 1, 0.15]))
            self.miss = vlen(vsub(e, want))
            r1 = rot(mat_mul(aim(v1, mat_vec(transpose(mc), vsub(j, root))), about(v1, c['twist'][0])))
            m1 = mat_mul(mc, euler(r1))
            r2 = rot(mat_mul(aim(v2, mat_vec(transpose(m1), vsub(e, j))), about(v2, c['twist'][1])))
            m2 = mat_mul(m1, euler(r2))
        p['neck_base'], p['neck_upper'] = {'rotation': r1}, {'rotation': r2}
        p['head'] = {'rotation': rot(mat_mul(transpose(m2), head))}

    def mouth_of(self, **controls):
        """Where the mouth is in a pose whose neck is turned by hand (so that a clip can blend mouth places only)."""
        p = self.pose(**controls)
        mats, origs = self.rig.fk_world(p, SPINE + ('neck_base', 'neck_upper', 'head'))
        return tuple(self.rig.world_pt(mats, origs, 'head', MOUTH))

    def _face(self, p, c):
        b = max(0.0, min(1.0, c['blink']))
        for s in 'lr':
            p[f'lid_{s}'] = {'position': [0, -0.64 * b, 0]}
            p[f'pupil_{s}'] = {'position': [max(-0.18, min(0.18, c['look'][0])), max(-0.1, min(0.1, c['look'][1])), 0.09 if b > 0.6 else 0.0]}
            k = 1 if s == 'l' else -1
            back, out = c[f'ear_{s}']
            p[f'ear_{s}'] = {'rotation': [back, -k * out * 0.4, k * out]}
            p[f'brow_{s}'] = {'position': [0, -c['brow'], 0], 'rotation': [0, 0, -k * c['brow'] * 60]}
        j = max(0.0, c['jaw'])
        p['jaw'] = {'rotation': [j, 0, 0]}
        o = c['tongue_out']
        p['tongue'] = {'rotation': [c['tongue'] - max(0.0, j - 10) * 0.18, 0, 0], 'position': [0, 0.05 * o, -0.75 * o],
                       'scale': [1 + 0.12 * o, 1, 1 + 0.55 * o]}

    def _tail(self, p, c):
        mats, origs = self.rig.fk_world(p, ('root', 'body', 'waist', 'hips'))
        yaw0, curl, lift = c['tail']
        at = self.rig.world_pt(mats, origs, 'hips', self.piv['tail_1'])
        parent = mats['hips']
        elev = -10.0 + lift
        for i in range(6):
            a = self.piv[f'tail_{i + 1}']
            b = self.piv[f'tail_{i + 2}'] if i < 5 else vadd(a, [0, -0.45, 3.0])
            v = vsub(b, a)
            n = vlen(v)
            r_end = 1.22 - 0.05 * i                                    # how far its middle is off the ground when it lies
            fall = -48.0 + lift * 0.9                                  # hanging from its root, down to the ground
            elev = max(elev - 26.0, min(elev + 40.0, fall)) if i < 3 else min(elev + 34.0, max(fall, elev))
            low = math.degrees(math.asin(max(-1.0, min(1.0, (r_end - at[1]) / n))))
            e = max(elev, low) + c['tail_up'][i]
            e = max(e, low)
            elev = e
            y = math.radians(yaw0 + curl * i)
            d = [math.sin(y) * math.cos(math.radians(e)), math.sin(math.radians(e)), math.cos(y) * math.cos(math.radians(e))]
            r = rot(aim(v, mat_vec(transpose(parent), d)))
            p[f'tail_{i + 1}'] = {'rotation': r}
            parent = mat_mul(parent, euler(r))
            at = vadd(at, [q * n for q in d])
