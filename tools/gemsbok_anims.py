"""The gemsbok's clip maker (2026-12-22, docs/plans/hunt-animations.md). It reads the game's own models (Neon's bull, cow
and calf, docs/handoff/gemsbok.md) and ADDS clips to the game's gemsbok.animation.json. The 15 clips that were there
first are Neon's (death_grown the game's own) and are never changed: their fingerprints stand below, and nothing is
written unless every one of them, and the three models, are still what they were.

    python tools/gemsbok_anims.py write [clip ...]   makes the clips (or those named) and puts them in the file
    python tools/gemsbok_anims.py check              the old clips and the models unchanged; the made clips as this makes them

After writing: python tools/spots.py write gemsbok gemsbok_baby (the build checks those tables).
Clip names are the game's: animation.gemsbok.<name>; a clip made on the calf's small model is calf_<name>.
How it poses: tools/gemsbok_rig.py.
"""
import hashlib
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mod_paths  # noqa: E402
import gemsbok_idle  # noqa: E402
import gemsbok_meet  # noqa: E402
from gemsbok_rig import TRUNK, HOW, TAGS, Rig, bake, geo_file, key, mix_place, ring  # noqa: E402
from model_parts import aim, euler, mat_mul, mat_vec, rot, transpose, vadd, vsub  # noqa: E402

PRE = 'animation.gemsbok.'
CLIPS = os.path.join(mod_paths.assets('savanna'), 'animations', 'entity', 'gemsbok.animation.json')
# what was there before this maker (2026-12-22): their contents' prints (the models' after tools/gemsbok_trunk.py's two joints,
# which moved no box: every corner in every clip measured the same before and after)
OLD = {'clips': {'death': '9a3694801d44',
           'death_grown': '5c8bd4e26560',
           'drink': '004e97a05dac',
           'gallop': '1775a0c912dc',
           'graze': 'd2a7b2ff0371',
           'horn_charge': '05a6e05bf86a',
           'horn_gore': '4f3a4d4640fc',
           'horn_threat': 'd93fd397fc83',
           'idle': '5e165b06a463',
           'rest_end': 'd2c46bfbe834',
           'rest_loop': '8fedc874f186',
           'rest_start': '8016de629b66',
           'sleep_loop': 'd067fc4ebe45',
           'trot': '2aabd21d098e',
           # (2026-12-25: Neon's walk with its front legs, neck and head 0.375 of a stride later, solved again on the same
           # hoof places: the right fore foot came after the left hind one, as no antelope walks. Was 5f55dc6546ea)
           'walk': '6b0b44fb4b4e'},
 'models': {'gemsbok': 'a0e90447259b', 'gemsbok_baby': 'c155f7d50499', 'gemsbok_female': 'ec69e291b1cd'}}


def sign(data):
    return hashlib.sha1(json.dumps(data, sort_keys=True).encode()).hexdigest()[:12]


def read(path):
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def unchanged(clips):
    """What of the first 15 clips or the three models is not as it was (a list of words; empty: all the same)."""
    out = [f'clip {k}' for k, v in OLD['clips'].items() if sign(clips.get(PRE + k)) != v]
    return out + [f'model {k}' for k, v in OLD['models'].items() if sign(read(geo_file(k))) != v]


# --- the ways a move is written ------------------------------------------------------------------------------------------
# Every part of the body has its own keys (gemsbok_rig.key), so one part leads and the next follows; nothing is posed as a
# whole at one moment. A hoof has a plan: where it stands, and from when to when it goes to its next place, how high.

FOLD = {'fl': {'fk': [[-62, 10, -6], [150, 0, 0], [-12, 0, 0]], 'at': [0, 1.35, 1.6]},      # lying: the first rest_loop's legs
        'fr': {'fk': [[-62, -10, 6], [150, 0, 0], [-12, 0, 0]], 'at': [0, 1.35, 1.6]},
        'bl': {'fk': [[-54, -10, -18], [106, 0, 0], [-142, 0, 0], [10, 0, 0]], 'at': [0, -0.9, 0]},
        'br': {'fk': [[-50, 10, 14], [102, 0, 0], [-142, 0, 0], [10, 0, 0]], 'at': [0, -0.6, 0]}}
STAND = {}


def place(rig, pose, tag, spec, came=0.0):
    """A hoof's place from the way it is written: {stand's own words}, {'knee': {...}} or 'fold' (lying). With 'spot' it is
    planted that far (px) along the way the animal goes, and stays there while the body goes over it (came: how far)."""
    if spec == 'fold':
        folded = dict(pose)
        rig.legs(folded, {tag: FOLD[tag]})
        return rig.place_of(folded, tag)
    if 'knee' in spec:
        return dict(rig.knee(pose, tag, **{k: v for k, v in spec['knee'].items() if k != 'give'}), give=spec['knee'].get('give', 1.1))
    if 'spot' in spec:
        spec = dict(spec, dz=came - spec['spot'] - rig.leg[tag]['toe'][2] / rig.size)
        spec.pop('spot')
    return dict(rig.stand(tag, **spec))


def places(rig, pose, t, plans, came=0.0):
    """Where the hooves are at t, from their plans: {tag: [first spec, (from, to, spec, lift[, how it gets there]), ...]}."""
    out = {}
    for tag in TAGS:
        plan = plans.get(tag) or [STAND]
        at, now = plan[0], None
        for t0, t1, spec, lift, *how in plan[1:]:
            if t >= t1:
                at = spec
                continue
            if t > t0:
                f = HOW[how[0] if how else 'io']((t - t0) / (t1 - t0))
                now = mix_place(place(rig, pose, tag, at, came), place(rig, pose, tag, spec, came), f, lift * rig.size)
            break
        out[tag] = now or place(rig, pose, tag, at, came)
    return out


def feet(rig, pose, t, plans, came=0.0):
    return rig.legs(pose, places(rig, pose, t, plans, came))


def above(rig, pose, bones=TRUNK):
    """Lifts the trunk out of the ground if a part of it would lie in it."""
    low = rig.lowest(pose, bones)
    if low < 0:
        pose['body']['position'][1] -= low


def breath(t, rate, amp):
    """In quicker than out."""
    u = (t * rate) % 1.0
    return amp * (math.sin(math.pi * u / 0.4) ** 2 if u < 0.2 else 0.5 + 0.5 * math.cos(math.pi * (u - 0.2) / 0.8))


def track(t, keys, names):
    return {n: key(t, keys[n]) for n in names if n in keys}


# --- caught: held_sink, held_down ----------------------------------------------------------------------------------------
# Three artists drew it, each alone (the hunter's story, the prey's, the weight's). Taken from the hunter's: the nailed hip:
# all the weight hangs low on its right haunch; that hip stops dead and everything else swings round it, and to reach
# what is behind it, it looks AWAY: nose up and to the left lays the horns over the right hip. From the prey's: the left
# front hoof that never agrees to lie down: it stays planted when all the rest has folded, and when the animal has been thrown
# flat it is the first thing to come back. The dog's sit with the horns upright, held more than a second, is the real one's.

DOWN_AT = dict(front=-14.1, rear=-14.1, x=-1.6, z=3.6, yaw=4.0, roll=-13.0)
PUSH = dict(dz=-6.5, out=2.4)                                # the hoof it pushes itself up with
HIND = dict(dz=-6.5, out=4.8)                                # a hind leg slid out beside the belly: thrown down, not resting
CURL = (.5, 1.7, 5.0)                                        # the tail lies round its haunch


def held_sink(rig):
    long = 2.7
    k = {
        'rear': [(0, 0), (.05, 0), (.36, -6.8, 'in'), (.44, -7.4, 'out'), (.66, -12.6, 'in'), (.78, -12.1, 'out'), (1.02, -13.3), (1.42, -13.7),
                 (1.9, -13.6), (2.42, -14.1)],
        'front': [(0, 0), (.1, .1), (.36, .5, 'out'), (.66, -2.6), (1.0, -5.8, 'in'), (1.14, -4.8, 'out'), (1.24, -5.2), (1.44, -2.6, 'out'), (1.6, -5.6, 'in'), (1.7, -5.3, 'out'), (1.94, -6.4),
                  (2.14, -8.8, 'in'), (2.22, -9.0), (2.4, -14.7, 'in'), (2.5, -13.6, 'out'), (2.6, -14.1, 'in'), (long, -14.1)],
        'x': [(0, 0), (.3, -.8), (.6, -1.6)],
        'z': [(0, 0), (.04, 0), (.12, -1.4, 'out'), (.3, 2.8), (.6, 3.6)],
        'yaw': [(0, 0), (.08, 0), (.4, -6), (.7, -10), (1.04, 8, 'in'), (1.4, 3), (1.9, 1), (2.2, 8), (2.42, 6, 'in'), (long, 4)],
        'roll': [(0, 0), (.04, 0), (.3, -14, 'out'), (.64, -11), (1.0, -8), (1.4, -14), (1.9, -13), (2.2, -9), (2.4, -17, 'in'), (2.52, -12, 'out'), (long, -13)],
        'neck': [(0, [0, 0, 0]), (.12, [2, 2, 0]), (.44, [-6, -4, 4], 'out'), (.7, [4, -18, 0]), (.76, [4, -18, 0]), (1.06, [40, 12, 0], 'in'), (1.2, [44, 11, 0], 'out'),
                 (1.46, [16, -4, 3], 'out'), (1.65, [36, 6, 0], 'in'), (1.75, [38, 6, 0], 'out'), (1.95, [38, 5, 0]), (2.16, [8, -10, 5], 'out'), (2.38, [2, -8, 4]),
                 (2.55, [30, -5, 0], 'in'), (long, [22, -4, 0], 'out')],
        'neck2': [(0, [0, 0, 0]), (.16, [0, 0, 0]), (.74, [-3, -14, 0]), (1.09, [24, 10, 0], 'in'), (1.24, [22, 9, 0]), (1.48, [4, -2, 0], 'out'), (1.68, [16, 4, 0], 'in'), (1.95, [15, 3, 0]),
                  (2.2, [0, -8, 4]), (2.4, [0, -6, 2]), (2.57, [14, 0, 0], 'in'), (long, [9, 0, 0])],
        'head': [(0, [0, 0, 0]), (.12, [-4, 4, 0]), (.46, [-8, -8, 4]), (.74, [-14, -12, -6]), (.82, [-13, -12, -6]), (1.13, [22, 8, 14], 'in'), (1.28, [12, 5, 10], 'out'),
                 (1.5, [-6, -4, 4], 'out'), (1.71, [10, 4, 8], 'in'), (1.95, [8, 3, 6]), (2.22, [-12, -4, 10]), (2.44, [-10, -4, 8]), (2.6, [-6, -4, 5], 'in'), (long, [-14, -4, 5], 'out')],
        'jaw': [(0, 0), (.14, 0), (.36, 9, 'out'), (.6, 13), (.95, 3), (1.46, 8), (1.9, 5), (2.16, 12), (2.42, 6), (long, 7)],
        'lids': [(0, 0), (.95, 0), (1.04, .8, 'in'), (1.25, .3), (1.4, 0), (1.62, .6, 'in'), (1.8, .2), (2.35, 0), (2.42, .9, 'in'), (2.6, .3), (long, .15)],
        'ears': [(0, [0, 0]), (.06, [0, 40], 'out'), (.3, [25, 50]), (.7, [45, 50]), (1.04, [20, 25]), (1.4, [36, 48]), (1.66, [16, 40]), (1.95, [20, 46]), (2.2, [36, 48]), (2.48, [20, 26]), (long, [34, 46])],
        'droop': [(0, [0, 0]), (.98, [0, 0]), (1.1, [14, 22], 'in'), (1.4, [6, 0]), (2.4, [0, 0]), (2.5, [18, 14], 'in'), (long, [4, 0])],
    }
    plans = {
        'fl': [STAND, (.46, .66, dict(dz=-6, out=2), 5), (.76, .94, dict(dz=-3, out=4), 0), (2.24, 2.44, 'fold', 0)],
        'fr': [STAND, (.80, .98, dict(dz=0, out=2.2), 1.2), (1.92, 2.14, {'knee': dict(ahead=4.5, down=1.3)}, 1.5), (2.2, 2.42, 'fold', 0)],
        'bl': [STAND, (.14, .32, dict(dz=1.5, out=2.4), 2), (.52, .70, dict(dz=-4.6, out=4), 2.4), (2.2, 2.5, HIND, .3)],
        'br': [STAND, (.08, .26, dict(dz=5, out=1.6), 2.4), (.40, .60, dict(dz=-3, out=2.8), 2), (2.04, 2.36, 'fold', .5)],
    }


    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        shake = 1.0 if .1 < t < 1.0 else .35                 # straining: a tremor, never even
        v['roll'] += shake * (.9 * math.sin(t * 31.0) + .5 * math.sin(t * 47.0 + 1)) * min(1.0, max(0.0, (t - .08) / .1)) * (0 if t > 2.36 else 1)
        v['front'] += (breath(t, 2.1, .3) if 1.7 < t < 1.95 else 0)
        v['head'] = [v['head'][0] + ring(t, 1.13, -7, 5, 7) + ring(t, 2.6, 4, 5, 8), v['head'][1], v['head'][2] + ring(t, 1.13, 6, 4, 6)]
        p = rig.pose(rig.hung(v['front'], v['rear'], v['x'], v['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'],
                     v['ears'], v['droop'])
        above(rig, p)
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, loop='hold', name='held_sink', tail=dict(ground=1.1, weight=1.3, hold=11.0, drag=7.5, aside=CURL))


def held_down(rig):
    long = 4.2
    d = DOWN_AT
    k = {
        'front': [(0, -14.1), (1.0, -14.1), (1.1, -14.4), (1.42, -8.2), (1.54, -7.8), (1.62, -8.3), (1.8, -14.8, 'in'), (1.89, -13.6, 'out'), (1.98, -14.1, 'in'), (2.66, -14.1),
                  (2.9, -11.6), (2.97, -11.7), (3.1, -14.6, 'in'), (3.18, -13.8, 'out'), (3.28, -14.1), (long, -14.1)],
        'rear': [(0, -14.1), (long, -14.1)],
        'yaw': [(0, 4), (.6, 5), (1.0, 7), (1.42, -4, 'out'), (1.58, -4), (1.8, 9, 'in'), (2.3, 9), (3.0, 6), (long, 4)],
        'roll': [(0, -13), (.45, -13), (.76, -16), (1.04, -13), (1.42, -9), (1.62, -10), (1.8, -17, 'in'), (1.9, -13, 'out'), (2.2, -14), (2.9, -11), (3.1, -14), (long, -13)],
        'neck': [(0, [22, -4, 0]), (.5, [19, -6, 0]), (.8, [24, 0, 0]), (1.04, [30, 2, 0]), (1.32, [4, -16, 0], 'out'), (1.58, [6, -18, 0]), (1.86, [42, 12, 0], 'in'),
                 (1.95, [46, 13, 0], 'out'), (2.52, [46, 13, 0]), (2.86, [18, 2, 0], 'out'), (2.98, [20, 1, 0]), (3.16, [32, 0, 0], 'in'), (3.34, [24, -4, 0]), (3.7, [20, -6, 0]), (long, [22, -4, 0])],
        'neck2': [(0, [9, 0, 0]), (.55, [7, -4, 0]), (.84, [10, 0, 0]), (1.06, [11, 2, 0]), (1.38, [-3, -14, 0], 'out'), (1.58, [-3, -14, 0]), (1.88, [12, 8, 0], 'in'),
                  (2.55, [12, 8, 0]), (2.9, [3, 2, 0], 'out'), (3.18, [13, 0, 0], 'in'), (3.55, [8, -2, 0]), (long, [9, 0, 0])],
        'head': [(0, [-14, -4, 5]), (.3, [-14, -12, 5]), (.62, [-14, -9, 4]), (.86, [-14, 0, 5]), (1.08, [-6, 0, 4]), (1.44, [-10, -8, -5], 'out'), (1.6, [-9, -8, -4]),
                 (1.92, [-54, 2, -6], 'in'), (2.08, [-60, 2, -11]), (2.55, [-60, 2, -11]), (2.95, [-26, -4, -2]), (3.14, [-20, -4, 2], 'in'), (3.62, [-14, -10, 6]),
                 (long, [-14, -4, 5])],
        'jaw': [(0, 7), (.8, 6), (1.0, 2), (1.3, 15, 'out'), (1.6, 8), (1.8, 11, 'in'), (2.4, 7), (2.86, 12), (3.1, 7), (long, 7)],
        'lids': [(0, .15), (.4, .1), (.72, .45), (.95, .1), (1.6, 0), (1.72, 1, 'in'), (2.15, .85), (2.6, .7), (2.72, .1, 'out'), (3.0, .1), (3.75, .1), (3.81, 1), (3.9, .15), (long, .15)],
        'ears': [(0, [34, 46]), (.3, [30, 44]), (.42, [8, 46], 'out'), (.8, [10, 48]), (1.05, [30, 45]), (1.35, [48, 50]), (1.7, [8, 22]), (2.45, [8, 24]), (2.6, [30, 34], 'out'),
                 (2.86, [44, 48]), (3.4, [36, 40]), (long, [34, 46])],
        'droop': [(0, [4, 0]), (1.5, [0, 0]), (1.76, [26, 20], 'in'), (2.4, [24, 20]), (2.6, [4, 10]), (long, [4, 0])],
    }
    plans = {'fl': ['fold', (.86, 1.08, PUSH, .8), (1.66, 1.84, dict(dz=-11, out=3), 0), (2.1, 2.4, 'fold', .6), (2.62, 2.8, PUSH, .8), (3.0, 3.2, 'fold', 0)],
             'fr': ['fold', (1.14, 1.38, {'knee': dict(ahead=3.6, down=1.3)}, 0), (1.62, 1.82, 'fold', 0)],
             'bl': [HIND, (1.16, 1.34, dict(dz=-4.5, out=4.4), 1.0), (1.64, 1.9, HIND, 0)],
             'br': ['fold']}


    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        quick = 1.0 if t < 1.0 or t > 3.2 else 1.5 if t > 1.9 and not 2.66 < t < 3.1 else 0.0    # it pants hardest just after it was thrown flat
        b = breath(t, 10 / long, .5 * quick)
        strain = max(0.0, 1 - abs(t - 1.5) / .2)
        v['roll'] += b * 1.1 + strain * 1.4 * math.sin(t * 43)
        v['front'] += .3 * b + 0
        v['neck'] = [v['neck'][0] - 1.8 * b, v['neck'][1], v['neck'][2]]
        v['head'] = [v['head'][0] + 1.2 * b + ring(t, 1.92, 5, 5, 8), v['head'][1], v['head'][2]]
        p = rig.pose(rig.hung(v['front'], v['rear'], d['x'], d['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'],
                     v['ears'], v['droop'])
        above(rig, p)
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, loop=True, name='held_down', tail=dict(ground=1.1, weight=1.3, hold=11.0, drag=7.5, aside=CURL))


# The calf's: not a fighter. It bolts on the spot, front legs running while its hind end is already held, sits down, is
# all legs when the front gives; then it calls for its mother, and listens.

CALF_AT = dict(front=-14.1, rear=-14.1, x=-1.0, z=2.4, yaw=3.0, roll=-12.0)


def calf_held_sink(rig):
    long = 2.0
    k = {
        'rear': [(0, 0), (.05, 0), (.52, -12.9, 'in'), (.62, -12.2, 'out'), (.95, -13.6), (1.3, -14.1)],
        'front': [(0, 0), (.06, -.5), (.24, 2.6, 'out'), (.54, -2.4), (.78, -3.0), (.95, -4.0), (1.04, -4.4), (1.24, -14.5, 'in'), (1.34, -13.4, 'out'), (1.46, -14.1)],
        'x': [(0, 0), (.4, -1.0)],
        'z': [(0, 0), (.05, 0), (.16, -2.6, 'out'), (.36, 1.4, 'in'), (.6, 2.4, 'out')],
        'yaw': [(0, 0), (.2, 5, 'out'), (.52, -6), (.8, -8), (1.0, -4), (1.24, 8, 'in'), (1.5, 4), (long, 3)],
        'roll': [(0, 0), (.2, 3, 'out'), (.52, -11), (.95, -9), (1.24, -4, 'in'), (1.4, -13, 'out'), (long, -12)],
        'neck': [(0, [0, 0, 0]), (.06, [8, 0, 0]), (.22, [-20, 6, 0], 'out'), (.44, [-8, -14, 0]), (.62, [-8, 4, 0]), (.84, [-6, -14, 0], 'out'), (1.02, [-9, -16, 0]),
                 (1.32, [34, 2, 0], 'in'), (1.44, [38, 3, 0], 'out'), (1.74, [14, 3, 0]), (long, [16, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.28, [-8, 6, 0], 'out'), (.5, [-4, -10, 0]), (.9, [-5, -12, 0]), (1.06, [-5, -12, 0]), (1.35, [16, 0, 0], 'in'), (1.76, [7, 2, 0]), (long, [8, 0, 0])],
        'head': [(0, [0, 0, 0]), (.08, [6, 0, 0]), (.28, [-8, 4, 5]), (.5, [2, -8, -4]), (.7, [-2, 4, 0]), (.94, [-6, -8, -4]), (1.1, [-6, -8, -4]), (1.37, [-26, 0, 8], 'in'),
                 (1.5, [-34, 0, 8], 'out'), (1.8, [-14, 4, 4]), (long, [-16, 0, 3])],
        'jaw': [(0, 0), (.1, 0), (.2, 20, 'out'), (.36, 6), (.8, 8), (.9, 26, 'out'), (1.06, 22), (1.2, 4), (1.7, 6), (long, 6)],
        'lids': [(0, 0), (1.22, 0), (1.3, 1, 'in'), (1.5, .6), (1.66, .1), (long, .1)],
        'ears': [(0, [0, 0]), (.08, [30, 44], 'out'), (.5, [44, 30]), (.9, [10, 34]), (1.3, [30, 24]), (1.7, [32, 34]), (long, [36, 40])],
        'droop': [(0, [0, 0]), (.7, [6, 0]), (1.3, [30, 34], 'in'), (1.5, [30, 26]), (long, [22, 20])],
    }
    plans = {
        'fl': [STAND, (.50, .66, dict(dz=-6, out=4), 1.2), (1.08, 1.28, 'fold', 0)],
        'fr': [STAND, (.08, .22, dict(dz=-5, lift=8, heel=45), 0, 'out'), (.26, .42, dict(dz=-7, out=3), 0, 'in'), (1.02, 1.24, 'fold', .5)],
        'bl': [STAND, (.28, .50, dict(dz=-6, out=5), 2), (1.1, 1.36, HIND, .3)],
        'br': [STAND, (.18, .42, dict(dz=-4, out=3), 2), (1.0, 1.3, 'fold', .5)],
    }


    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        b = breath(t, 3.2, 1.0) if t > 1.45 else 0
        v['roll'] += (1.6 * math.sin(t * 37) + math.sin(t * 58 + 1)) * (1 if .1 < t < 1.1 else 0) + b
        v['neck'] = [v['neck'][0] - 2 * b, v['neck'][1], v['neck'][2]]
        v['head'] = [v['head'][0] + ring(t, 1.37, -8, 6, 8), v['head'][1], v['head'][2]]
        p = rig.pose(rig.hung(v['front'], v['rear'], v['x'], v['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'],
                     v['ears'], v['droop'])
        out = key(t, [(0, 0), (.06, 0), (.26, 1, 'out'), (.95, 1), (1.3, 0)])            # stretched out behind, or it sits on it
        rig.tail_way(p, *[(0, -1 + .6 * out, a + .8 * out) for a in (.3, .12, .02)])
        above(rig, p)
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, loop='hold', name='calf_held_sink', tail=dict(ground=1.0, weight=1.2, hold=10.0, drag=9.0, aside=CURL))


def calf_held_down(rig):
    long = 3.8
    d = CALF_AT
    k = {
        'front': [(0, -14.1), (1.56, -14.1), (1.62, -14.3), (1.78, -9.4, 'out'), (1.92, -13.0, 'in'), (2.04, -10.8, 'out'), (2.2, -14.4, 'in'), (2.3, -13.7, 'out'), (2.4, -14.1), (long, -14.1)],
        'yaw': [(0, 3), (.4, 2), (1.6, 5), (1.76, -3, 'out'), (1.92, 7), (2.04, 0), (2.2, 6), (3.0, 5), (long, 3)],
        'roll': [(0, -12), (1.55, -13), (1.74, -8, 'out'), (1.9, -13), (2.04, -9), (2.2, -13), (long, -12)],
        'neck': [(0, [16, 0, 0]), (.24, [20, 0, 0]), (.46, [-14, -4, 0], 'out'), (.95, [-13, -5, 0]), (1.1, [0, -10, 0], 'out'), (1.55, [2, -12, 0]), (1.76, [-18, 6, 0], 'out'), (1.98, [-6, 10, 0]),
                 (2.3, [18, 6, 0]), (2.62, [36, 6, 0], 'in'), (2.7, [34, 6, 0]), (3.02, [35, 6, 0]), (3.3, [16, -5, 0]), (3.5, [15, -5, 0]), (long, [16, 0, 0])],
        'neck2': [(0, [8, 0, 0]), (.3, [10, 0, 0]), (.52, [-9, -4, 0], 'out'), (.98, [-8, -6, 0]), (1.2, [0, -14, 0]), (1.55, [0, -16, 0]), (1.85, [-6, 6, 0]), (2.35, [8, 2, 0]), (2.66, [16, 0, 0], 'in'),
                  (3.05, [16, 0, 0]), (3.36, [8, -5, 0]), (long, [8, 0, 0])],
        'head': [(0, [-16, 0, 3]), (.3, [-8, 0, 2]), (.56, [-26, -2, 0], 'out'), (.98, [-24, -4, 0]), (1.22, [0, -14, 6]), (1.55, [2, -18, 8]), (1.85, [-20, 6, -6]), (2.3, [-10, 4, 4]), (2.68, [-34, 2, 8], 'in'),
                 (3.06, [-34, 2, 8]), (3.4, [-15, -8, 5]), (long, [-16, 0, 3])],
        'jaw': [(0, 6), (.34, 2), (.46, 25, 'out'), (.58, 20), (.64, 5), (.72, 25, 'out'), (.9, 20), (1.0, 3), (1.7, 6), (1.8, 16, 'out'), (2.0, 6), (long, 6)],
        'lids': [(0, .1), (.5, .5), (.9, .4), (1.0, .05), (1.4, .05), (1.45, 1), (1.53, .05), (2.4, .1), (2.75, .8), (3.02, .85), (3.1, 0, 'out'), (long, .1)],
        'ears': [(0, [36, 40]), (.5, [30, 34]), (1.0, [28, 30]), (1.14, [-30, -10], 'out'), (1.5, [-26, 6]), (1.75, [40, 40], 'out'), (2.4, [24, 26]), (3.0, [22, 26]), (3.1, [-34, 18], 'out'),
                 (3.4, [10, 12]), (long, [36, 40])],
        'droop': [(0, [22, 20]), (.5, [28, 26]), (1.12, [0, 4], 'out'), (1.5, [2, 6]), (1.8, [10, 10]), (2.5, [30, 32]), (3.0, [32, 32]), (3.12, [0, 18], 'out'), (3.5, [6, 4]), (long, [22, 20])],
    }
    plans = {'fl': ['fold', (1.40, 1.60, PUSH, 1.2), (1.84, 1.95, dict(dz=-9, out=4), 1.5), (2.08, 2.3, 'fold', .2)],
             'fr': ['fold'],
             'bl': [HIND, (1.64, 1.78, dict(dz=-4, out=5, lift=1.5, heel=20), 1.0), (1.78, 1.9, HIND, 0)],
             'br': ['fold']}


    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        b = breath(t, 14 / long, 1.0) * (0 if .4 < t < .95 or 1.6 < t < 2.1 else 1.4 if 2.1 < t < 2.6 else .8)
        v['roll'] += b * .9
        v['neck'] = [v['neck'][0] - 1.8 * b, v['neck'][1], v['neck'][2]]
        quaver = math.sin(t * 60) * (1 if .48 < t < .92 else 0)              # the call shakes
        v['head'] = [v['head'][0] + b + .9 * quaver, v['head'][1], v['head'][2]]
        v['jaw'] += 2.5 * quaver
        p = rig.pose(rig.hung(v['front'], -14.1, d['x'], d['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'],
                     v['ears'], v['droop'])
        above(rig, p)
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, loop=True, name='calf_held_down', tail=dict(ground=1.0, weight=1.2, hold=10.0, drag=9.0, aside=CURL))


# --- a kill while it is held: from held_down's first pose over onto its side, ending exactly as the standing death does -----
def end_of(name):
    """The last pose of a clip in the file."""
    out = {}
    for b, chans in read(CLIPS)['animations'][PRE + name]['bones'].items():
        for ch, tr in chans.items():
            if isinstance(tr, dict) and 'vector' not in tr:
                tr = tr[max(tr, key=float)]
            if isinstance(tr, dict):
                tr = tr.get('vector') or tr.get('post')
                tr = tr.get('vector') if isinstance(tr, dict) else tr
            out.setdefault(b, {})[ch] = [float(c) for c in tr] if isinstance(tr, list) else [float(tr)] * 3
    return out


def between(a, b, f):
    """The turn that share of the way from one turn (a matrix) to another, by the shortest way."""
    d = mat_mul(b, transpose(a))
    c = min(1.0, max(-1.0, (d[0][0] + d[1][1] + d[2][2] - 1) / 2))
    angle = math.acos(c)
    ax = [d[2][1] - d[1][2], d[0][2] - d[2][0], d[1][0] - d[0][1]]
    n = math.sqrt(sum(v * v for v in ax))
    if n < 1e-6:
        return b if f >= .5 else a
    x, y, z = (v / n for v in ax)
    s, k = math.sin(angle * f), 1 - math.cos(angle * f)
    q = [[1 - k * (y * y + z * z), k * x * y - s * z, k * x * z + s * y], [k * x * y + s * z, 1 - k * (x * x + z * z), k * y * z - s * x],
         [k * x * z - s * y, k * y * z + s * x, 1 - k * (x * x + y * y)]]
    return mat_mul(q, a)


def sink_dead(rig, first, last, long, name, lay):
    """The held animal lets go: one last breath with the head up, the neck sinks, the trunk rolls over, slowly and then faster;
    the legs follow the roll, folded till it carries them off the ground; the head comes to rest last, on its cheek. It ends
    as the standing death does (last), but for the head (lay: its neck, neck_mid and head turns), which lies flat here."""
    end = end_of(last)
    if 'position' in end.get('root', {}) or any(end.get('root', {}).get('rotation', [0])):
        raise SystemExit(f'{last} moves its root')
    end = {b: {c: list(v) for c, v in chans.items()} for b, chans in end.items()}
    for b, v in lay.items():
        end.setdefault(b, {})['rotation'] = list(v)
    pick = lambda p, b, ch: p.get(b, {}).get(ch, [0.0, 0.0, 0.0])  # noqa: E731
    roll = {'body': (.42, .80, 'in'), 'neck_base': (.50, .86, 'io'), 'neck_mid': (.52, .89, 'io'), 'head': (.52, .92, 'io'), 'jaw': (.3, .95, 'io'),
            'ear_l': (.18, .6, 'io'), 'ear_r': (.22, .8, 'io'), 'lid_l': (.3, .72, 'io'), 'lid_r': (.3, .72, 'io'),
            'tail_base': (.4, .86, 'in'), 'tail_mid': (.4, .9, 'in'), 'tail_tip': (.4, .95, 'in')}
    legs = {'fl': (.58, .88), 'fr': (.56, .85), 'bl': (.60, .92), 'br': (.54, .84)}
    neck = ['neck_base', 'neck_mid', 'head']
    rest = [b for b in rig.names if b[:4] != 'tail' and b != 'root']
    clear = 1.7 * rig.size                                    # half a hoof: how high a leg's joint lies when the leg lies

    def frame(t):
        u, p, share = t / long, {}, {}
        for b in rig.names:
            if b == 'root':
                continue
            t0, t1, how = (*legs[b[:2]], 'io') if b[:3] in ('fl_', 'fr_', 'bl_', 'br_') else roll.get(b, (.4, .85, 'io'))
            f = key(u, [(0, 0.0), (t0, 0.0), (t1, 1.0, how), (1.01, 1.0)])
            share[b] = f
            for ch in ('rotation', 'position'):
                a, z = pick(first, b, ch), pick(end, b, ch)
                p.setdefault(b, {})[ch] = [x + (((y - x + 180) % 360 - 180) if ch == 'rotation' else y - x) * f for x, y in zip(a, z)]
        air = key(u, [(0, 0), (.12, 1), (.30, -.5), (.45, 0)])                               # the last breath
        droop = key(u, [(0, 0), (.16, 0), (.44, 1, 'in'), (.56, .95), (.84, 0)])             # the neck gives up before the trunk
        lies = key(u, [(0, 0), (.30, 0), (.46, 1), (1.01, 1)])                               # and from then on the head lies on the ground
        p['body']['rotation'][2] += -1.4 * air + 1.8 * ring(t, .80 * long, 1, 4, 9)
        p['neck_base']['rotation'][0] += -7 * air + 24 * droop
        p['neck_mid']['rotation'][0] += -3 * air + 12 * droop
        p['head']['rotation'][0] += 4 * air - 26 * droop
        low = rig.lowest(p, TRUNK)
        if low < 0:
            p['body']['position'][1] -= low
        if lies > 0:                                         # dragged over it while the trunk rolls, never lifted
            free = {b: list(p[b]['rotation']) for b in neck[:2]}

            def bent(d):
                for b in neck[:2]:
                    fr = rig.frames(dict(p, **{b: dict(p[b], rotation=free[b])}), [rig.parent[b], b, neck[neck.index(b) + 1]])
                    way = vsub(fr[neck[neck.index(b) + 1]][0], fr[b][0])
                    flat = math.hypot(way[0], way[2]) or 1.0
                    a, up = math.radians(d / 2), fr[rig.parent[b]][1]
                    to = [way[0] * math.cos(a) + way[1] * math.sin(a) * way[0] / flat, way[1] * math.cos(a) - flat * math.sin(a), way[2] * math.cos(a) + way[1] * math.sin(a) * way[2] / flat]
                    p[b]['rotation'] = rot(mat_mul(transpose(up), mat_mul(aim(way, to), fr[b][1])))
                return rig.lowest(p, ['neck_mid', 'head', 'jaw'])
            lo, hi = -50.0, 70.0                             # how far it bends down till it touches
            for _ in range(18):
                mid = (lo + hi) / 2
                lo, hi = (mid, hi) if bent(mid) > .1 else (lo, mid)
            down = (lo + hi) / 2 * lies
            bent(down)
        body = rig.frames(p, ['body'])['body'][1]
        for tag in TAGS:                                     # its legs lie on the ground and swing over it, whatever the trunk does
            chain, up = rig.leg[tag]['chain'], body
            a, z = rig.frames(first, chain), rig.frames(end, chain)
            for n, b in enumerate(chain):
                m = between(a[b][1], z[b][1], share[b])
                if b == chain[0] and tag in ('fl', 'bl'):    # the upper ones drop after it
                    m = mat_mul(euler([0, 0, ring(t, legs[tag][1] * long, 5, 3, 9)]), m)
                if n + 1 < len(chain):                       # it slides over the ground, never through it
                    c = chain[n + 1]
                    p[b]['rotation'] = rot(mat_mul(transpose(up), m))
                    here = rig.frames(p, [b])[b][0]
                    way = mat_vec(m, vadd(vsub(rig.piv[c], rig.piv[b]), p[c].get('position', [0.0, 0.0, 0.0])))
                    least = min(clear, a[c][0][1], z[c][0][1])
                    size = math.sqrt(sum(v * v for v in way))
                    if here[1] + way[1] < least and size > 1e-6:
                        y = max(-.98, min(.98, (least - here[1]) / size))
                        flat = math.hypot(way[0], way[2]) or 1.0
                        k = math.sqrt(1 - y * y) * size / flat
                        m = mat_mul(aim(way, [way[0] * k, y * size, way[2] * k]), m)
                p[b]['rotation'] = rot(mat_mul(transpose(up), m))
                up = m
        low = min(0.0, rig.lowest(p, [b for b in rest if b not in ('horns', 'ear_l', 'ear_r')]))
        if low < 0:
            p['body']['position'][1] -= low
        return p

    return bake(rig, long, frame, loop='hold', name=name, tail=dict(ground=1.1, weight=1.3, hold=11.0, drag=7.5, aside=CURL))


def first_of(clip):
    out = {}
    for b, chans in clip['bones'].items():
        for ch, tr in chans.items():
            out.setdefault(b, {})[ch] = list(tr[min(tr, key=float)])
    return out


def death_down(rig):
    return sink_dead(rig, first_of(held_down(rig)), 'death_grown', 2.0, 'death_down',
                     dict(neck_base=(8, 6, 0), neck_mid=(4, 4, 0), head=(-26, 2, 0), ear_l=(0, -40, 0), ear_r=(0, 60, 0)))


def calf_death_down(rig):
    return sink_dead(rig, first_of(calf_held_down(rig)), 'death', 1.7, 'calf_death_down',
                     dict(neck_base=(8, 6, 0), neck_mid=(4, 4, 0), head=(-30, 2, 0), ear_l=(0, -60, 0), ear_r=(0, 60, 0)))


# --- the watchman: mood_alert, snort_alarm ---------------------------------------------------------------------------------
# From the prey's story: a hoof lifted and not given; one ear stays with the herd, one on the thing out there. From the
# hunter's: it dips and slides its head to measure what it sees. From the weight's: the head turns, the weight follows half a
# second late; and the snort's own recoil is what lifts the hoof that then stamps. Two beats: the snort, the stamp.

WATCH = dict(front=.8, rear=-.5, x=0.0, z=.5, yaw=0.0, roll=0.0, neck=[-15, 0, 0], neck2=[-4, 0, 0], head=[16, 0, 0], ears=[35, -35])
WATCH_FEET = {'fl': dict(dz=-1.5), 'fr': dict(dz=.5), 'bl': dict(dz=1.0), 'br': dict(dz=-.8)}


def watch(rig, t, k, plans, hang=None):
    v = {n: key(t, k[n]) if n in k else WATCH.get(n, 0.0) for n in (*WATCH, 'jaw', 'lids')}
    p = rig.pose(rig.trunk(v['front'], v['rear'], v['x'], v['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'], v['ears'])
    rig.tail_way(p, *(hang or [(0, -1, .3), (0, -1, .12), (0, -1, .02)]))
    return feet(rig, p, t, plans)


def mood_alert(rig):
    long = 5.2
    w = WATCH
    k = {
        'front': [(0, .8), (.6, .8), (.8, 1.4, 'out'), (1.35, 1.3), (1.7, -.4), (2.05, -.3), (2.3, 1.2, 'out'), (2.5, 1.0), (3.5, .9), (3.8, .3), (4.2, .5), (4.6, -.1), (long, .8)],
        'rear': [(0, -.5), (.8, -.3), (1.7, .2), (2.3, -.6), (3.5, -.6), (4.6, -.5), (long, -.5)],
        'x': [(0, 0), (1.4, 0), (1.75, .5), (2.1, -.5), (2.45, -.9), (3.5, -.9), (3.95, 0), (4.6, 1.3), (long, 0)],
        'z': [(0, .5), (.8, .1), (1.35, .1), (1.7, -1.4), (2.05, -1.3), (2.3, .7, 'out'), (3.5, 1.0), (4.0, .4), (4.6, -.3), (long, .5)],
        'yaw': [(0, 0), (4.1, 0), (4.6, -2), (long, 0)],
        'roll': [(0, 0), (1.4, 0), (1.75, 1.6), (2.1, -.6), (2.5, -2.2), (3.5, -2.1), (3.95, 0), (4.6, 2.2), (long, 0)],
        'neck': [(0, w['neck']), (.6, w['neck']), (.8, [-21, 0, 0], 'out'), (1.35, [-20, 1, 0]), (1.7, [18, -5, 4]), (1.82, [19, -5, 4]), (2.02, [18, 5, -4]), (2.12, [17, 5, -4]),
                 (2.36, [-19, 1, 0], 'out'), (3.55, [-18, 1, 0]), (3.92, [-13, 0, 0]), (4.12, [-15, -13, 0], 'out'), (4.62, [-12, -14, 0]), (4.84, [-17, 1, 0], 'out'), (long, w['neck'])],
        'neck2': [(0, w['neck2']), (.62, w['neck2']), (.84, [-7, 0, 0], 'out'), (1.35, [-6, 1, 0]), (1.74, [9, -3, 2]), (2.05, [9, 3, -2]), (2.38, [-6, 0, 0], 'out'), (3.55, [-5, 0, 0]),
                  (3.92, [-3, 0, 0]), (4.12, [-6, -12, 0], 'out'), (4.62, [-4, -13, 0]), (4.84, [-6, 0, 0], 'out'), (long, w['neck2'])],
        'head': [(0, w['head']), (.6, w['head']), (.84, [23, 0, 0], 'out'), (1.35, [22, 1, 0]), (1.76, [-20, 7, -7]), (1.86, [-20, 7, -7]), (2.08, [-19, -6, 7]), (2.16, [-18, -6, 7]),
                 (2.42, [21, 1, 0], 'out'), (3.55, [20, 1, 0]), (3.94, [13, 0, 0]), (4.14, [19, -20, 0], 'out'), (4.62, [15, -20, -2]), (4.86, [19, 1, 0], 'out'), (long, w['head'])],
        'lids': [(0, 0), (3.9, 0), (4.0, 1), (4.12, 0), (4.62, 0), (4.7, .9), (4.8, 0)],
        'ears': [(0, w['ears']), (.16, w['ears']), (.24, [6, -38], 'out'), (.4, [34, -36]), (.52, w['ears']), (.6, [-42, -40], 'out'), (1.6, [-38, -44]), (2.3, [-40, -36]), (2.62, [-40, -36]), (2.7, [28, -40], 'out'), (3.02, [30, -40]), (3.12, [-36, -42], 'out'),
                 (3.9, [-34, -40]), (4.06, [-44, 8], 'out'), (4.6, [-40, 12]), (4.82, [34, -40], 'out'), (long, w['ears'])],
    }
    plans = dict(WATCH_FEET)
    plans = {tag: [spec] for tag, spec in plans.items()}
    plans['fl'] += [(2.42, 2.72, dict(dz=-1.5, lift=6, heel=60), .6, 'out'), (2.8, 3.1, dict(dz=-1.5, lift=4.6, heel=60), 0), (3.1, 3.3, dict(dz=-1.5, lift=6.2, heel=62), 0), (3.5, 3.84, WATCH_FEET['fl'], 0)]

    def frame(t):
        p_b = breath(t, 7 / long, 1.0) * (.25 if .8 < t < 1.35 or 2.7 < t < 3.45 else 1.0)       # it holds its breath to listen
        held = max(0.0, 1 - abs(t - 3.1) / .42) ** .5
        q = {n: list(v) for n, v in k.items()}
        flick = sum(a * math.sin(math.pi * min(1.0, max(0.0, (t - at) / .34))) for at, a in ((1.0, .9), (3.98, -.55)))   # two, uneven
        p = watch(rig, t, q, plans, [(flick, -1, .3), (flick, -1, .12), (flick, -1, .02)])
        p['body']['rotation'][0] -= .5 * p_b
        p['neck_base']['rotation'][0] -= .7 * p_b
        p['head']['rotation'][0] += .9 * p_b
        p['fl_lower']['rotation'][0] += 1.6 * held * math.sin(t * 9.0)                             # the held hoof is alive
        return p

    return bake(rig, long, frame, loop=True, name='mood_alert', tail=dict(hold=11.0, drag=6.6))


def snort_alarm(rig):
    """Three beats, each with its own moment: one hard blow (head and neck only), still; a hoof up and a stamp; the look."""
    long = 2.1
    w = WATCH
    k = {
        'rear': [(0, -.5), (.3, -.9), (.4, -.2, 'in'), (.6, -.5), (.82, -1.2, 'out'), (.99, 0, 'in'), (1.1, -.7, 'out'), (long, -.5)],
        'front': [(0, .8), (.3, 1.3), (.44, .1, 'in'), (.6, .4), (.84, 1.6, 'out'), (.99, -.2, 'in'), (1.1, 1.0, 'out'), (1.4, .8), (long, .8)],
        'z': [(0, .5), (.28, 1.3), (.41, -1.0, 'in'), (.58, -.8), (.82, 1.2, 'out'), (.99, -.3, 'in'), (1.14, .5, 'out'), (long, .5)],
        'x': [(0, 0), (.58, 0), (.84, -1.0), (.99, .3, 'in'), (1.15, 0), (long, 0)],
        'yaw': [(0, 0), (1.2, 0), (1.42, -2), (1.66, -2), (1.9, 0)],
        'roll': [(0, 0), (.58, 0), (.84, -2.2), (.99, 1.6, 'in'), (1.1, -.6, 'out'), (1.25, 0), (long, 0)],
        'neck': [(0, w['neck']), (.27, [-20, 0, 0]), (.31, [-20, 0, 0]), (.4, [2, 0, 0], 'in'), (.46, [4, 0, 0], 'out'), (.6, [2, 0, 0]), (.84, [-16, 0, 0], 'out'), (.99, [-14, 0, 0]),
                 (1.05, [-10, 0, 0], 'out'), (1.18, w['neck']), (1.24, w['neck']), (1.42, [-14, -28, 0], 'out'), (1.66, [-13, -28, 0]), (1.88, [-17, 1, 0], 'out'), (long, w['neck'])],
        'neck2': [(0, w['neck2']), (.28, [-7, 0, 0]), (.32, [-7, 0, 0]), (.42, [6, 0, 0], 'in'), (.6, [4, 0, 0]), (.86, [-5, 0, 0], 'out'), (1.24, w['neck2']),
                  (1.44, [-4, -22, 0], 'out'), (1.67, [-4, -22, 0]), (1.89, [-5, 0, 0], 'out'), (long, w['neck2'])],
        'head': [(0, w['head']), (.28, [13, 0, 0]), (.33, [12, 0, 0]), (.43, [2, 0, 0], 'in'), (.5, [7, 0, 0], 'out'), (.6, [6, 0, 0]), (.86, [14, 0, 0], 'out'), (1.0, [15, 0, 0]),
                 (1.06, [18, 0, 0], 'out'), (1.2, w['head']), (1.26, w['head']), (1.45, [13, -20, 0], 'out'), (1.68, [12, -20, -2]), (1.9, [18, 1, 0], 'out'), (long, w['head'])],
        'jaw': [(0, 0), (.32, 0), (.41, 8, 'out'), (.52, 1), (.6, 0)],
        'lids': [(0, 0), (.34, 0), (.41, .75, 'in'), (.55, 0), (1.26, 0), (1.32, .9), (1.4, 0)],
        'ears': [(0, w['ears']), (.24, [-42, -44]), (.33, [-44, -42]), (.42, [34, 30], 'out'), (.62, [-38, -36], 'out'), (1.26, [-42, -40]), (1.4, [-30, 16], 'out'), (1.7, [-26, 18]),
                 (1.88, [30, -40], 'out'), (long, w['ears'])],
    }
    plans = {tag: [spec] for tag, spec in WATCH_FEET.items()}
    plans['fl'] += [(.60, .84, dict(dz=-2.6, lift=8.5, heel=56), 0, 'out'), (.88, .99, WATCH_FEET['fl'], 0, 'in')]

    def frame(t):
        up = key(t, [(0, 0), (.33, 0), (.5, 1, 'out'), (.8, .8), (1.0, 0, 'in')])                # one swish, down again with the hoof
        p = watch(rig, t, k, plans, [(0, -1 + .5 * up, .3 + .5 * up), (0, -1 + .3 * up, .12 + .6 * up), (0, -1 + .1 * up, .02 + .5 * up)])
        p['neck_base']['rotation'][0] += ring(t, 1.0, 1.4, 7, 9)                                  # the stamp runs up to the horn tips
        p['head']['rotation'][0] += ring(t, 1.03, -2.4, 8, 8)
        return p

    return bake(rig, long, frame, name='snort_alarm', tail=dict(hold=11.0, drag=8.0))


# --- hit at a full gallop: stumble -----------------------------------------------------------------------------------------
# The weight's version: struck on the left haunch while both hind hooves are in the air, so nothing stops the rump; planted
# hooves keep their place on the ground while the body goes over them; the rump tipping over the braced leg nearly throws
# it, and is what lets the hind legs come under. From the prey's: the head is up before the body is. It starts and ends in
# the gallop's own poses (0.40 s, 0.21 s) and carries its own way (a 'path root' note): 89 px in 1.19 s against the gallop's 117.

CAME = [(0, 0), (.12, 12), (.25, 23), (.38, 33), (.49, 41), (.66, 50), (.82, 59), (1.0, 72), (1.19, 89)]


def smooth(t, keys):
    """Through the keys with no corners (a body that keeps going)."""
    n = len(keys)
    slope = []
    for i in range(n):
        a, b = keys[max(0, i - 1)], keys[min(n - 1, i + 1)]
        slope.append((b[1] - a[1]) / (b[0] - a[0]))
    for i in range(n - 1):
        (t0, a), (t1, b) = keys[i], keys[i + 1]
        if t <= t1:
            h = t1 - t0
            u = (t - t0) / h
            return ((2 * u ** 3 - 3 * u * u + 1) * a + (u ** 3 - 2 * u * u + u) * h * slope[i] + (3 * u * u - 2 * u ** 3) * b
                    + (u ** 3 - u * u) * h * slope[i + 1])
    return keys[-1][1]


def clip_pose(name, t):
    import anim_lab as lab
    clip = lab.Clip(PRE + name, read(CLIPS)['animations'][PRE + name])
    return {b: {'rotation': list(c[0]), 'position': list(c[1])} for b, c in clip.pose(t).items()}


def stumble(rig):
    long = 1.19
    k = {
        'front': [(0, -.5), (.1, 1.0, 'out'), (.25, -2.2), (.4, -7.4, 'in'), (.47, -8.2, 'out'), (.62, -7.9), (.74, -5.8, 'out'), (.82, -6.2), (1.01, 3.0, 'out'), (long, 1.5)],
        'rear': [(0, 1), (.05, .6), (.22, -4.6, 'in'), (.29, -4.2), (.46, -.8), (.53, -1.2), (.74, -6.6, 'in'), (.84, -6.4), (1.03, -1.2, 'out'), (long, -1)],
        'x': [(0, 0), (.08, -.8, 'out'), (.25, -2.6), (.38, -2), (.5, -.5), (.725, 0)],
        'yaw': [(0, 0), (.09, -9, 'out'), (.25, -18), (.38, -13), (.49, -7), (.725, -2), (.995, 3), (long, 0)],
        'roll': [(0, 0), (.08, -9, 'out'), (.24, -17), (.38, -6), (.5, 7.5), (.725, 3), (.995, -2), (long, 0)],
        'neck': [(0, [4.6, 0, 0]), (.12, [-10, 8, 0], 'out'), (.3, [0, 12, 0]), (.45, [15, 5, 0], 'in'), (.54, [18, 2, 0], 'out'), (.72, [-2, 0, 0], 'out'), (.89, [-4, 0, 0]), (1.07, [6, 0, 0]), (long, [9, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.13, [-5, 5, 0], 'out'), (.32, [1, 8, 0]), (.47, [8, 3, 0], 'in'), (.56, [7, 1, 0]), (.75, [-4, 0, 0], 'out'), (1.04, [-1, 0, 0]), (long, [0, 0, 0])],
        'head': [(0, [-5, 0, 0]), (.14, [-10, 6, 6], 'out'), (.33, [-4, 5, 10]), (.49, [-8, 2, 5], 'in'), (.58, [-14, 0, -4], 'out'), (.78, [-10, 0, 0], 'out'), (1.04, [-6, 0, 0]), (long, [-2, 0, 0])],
        'jaw': [(0, 0), (.1, 12, 'out'), (.25, 18), (.4, 10), (.5, 5), (.74, 15), (1.025, 6), (long, 0)],
        'lids': [(0, 0), (.38, .3), (.47, .85, 'in'), (.62, 0, 'out')],
        'ears': [(0, [20, 20]), (.1, [42, 26], 'out'), (.27, [46, 45]), (.46, [-5, 5]), (.74, [46, 38], 'out'), (long, [44, 30])],
    }
    plans = {
        'fl': [dict(spot=13, heel=10), (.02, .13, dict(spot=13, heel=26), 0), (.13, .275, dict(dz=1, lift=4.5, heel=62), 0), (.275, .37, dict(dz=0, lift=3.5, heel=75), 0),
               (.36, .47, {'knee': dict(ahead=3, down=1.55)}, 0, 'in'), (.61, .77, dict(dz=-5, lift=3, heel=20), 1), (.74, .995, dict(dz=-3, lift=7, heel=45), 0)],
        'fr': [dict(dz=6, lift=2, heel=60), (0, .11, dict(dz=8, lift=5, heel=70), 0), (.11, .25, dict(dx=-4, dz=-10, lift=2, heel=-12), 2), (.25, .33, dict(spot=50, dx=-4), 0, 'in'),
               (.53, .74, dict(spot=50, dx=-3, heel=45), 0), (.74, .98, dict(dz=-10, lift=6, heel=10), 2)],
        'bl': [dict(dz=-3, lift=5, heel=20), (0, .09, dict(dx=-4, dz=-4, lift=5, heel=20), 0), (.09, .24, dict(dx=-5, dz=9, lift=.6, heel=75), 0), (.25, .38, dict(dx=-4, dz=2, lift=3.5, heel=55), 0),
               (.38, .53, dict(dx=-1, dz=-8, lift=4, heel=15), .5), (.53, .68, dict(spot=58, out=1), 0, 'in'), (.8, 1.01, dict(spot=58, heel=38, out=.5), 0)],
        'br': [dict(dz=-7, lift=5, heel=20), (0, .09, dict(dx=-5, dz=-8, lift=3), 0), (.09, .18, dict(spot=19, dx=-9), 0, 'in'), (.24, .39, dict(spot=19, dx=-8, heel=48), 0),
               (.39, .5, dict(dx=-3, dz=-2, lift=6, heel=40), .5), (.5, .665, dict(spot=54, out=1.5), 0, 'in'), (.77, 1.01, dict(spot=54, heel=50, out=.6), 0)],
    }

    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        p = rig.pose(rig.trunk(v['front'], v['rear'], v['x'], 0, v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'], v['ears'])
        up = key(t, [(0, .35), (.12, .5, 'out'), (.3, 1.0), (.5, 1.0, 'out'), (.74, .6), (long, .1)])
        side = key(t, [(0, 0), (.12, .8, 'out'), (.3, .6), (.5, 0), (long, 0)])
        rig.tail_way(p, (side, up - .3, 1), (side, up - .25, 1), (side * .8, up - .4, 1))
        above(rig, p)
        came = smooth(t, CAME)
        w = min(1.0, t / .09) if t < .5 else min(1.0, (long - t) / .19)
        w = w * w * (3 - 2 * w)
        own = places(rig, p, t, plans, came)
        if w < 1:                                             # in from the gallop, and out into it
            g = clip_pose('gallop', .40 + t if t < .5 else .21 - (long - t))
            for b, chans in g.items():
                for ch, z in chans.items():
                    have = p.get(b, {}).get(ch, [0.0, 0.0, 0.0])
                    p.setdefault(b, {})[ch] = [z_ + (h - z_) * w for z_, h in zip(z, have)]
            own = {tag: mix_place(rig.place_of(g, tag), own[tag], w) for tag in TAGS}
        return rig.legs(p, own)

    clip = bake(rig, long, frame, rate=40, name='stumble', tail=dict(hold=12.0, drag=7.0, ground=1.0))
    clip['timeline'] = {'0.05': 'path root ' + ' '.join(f'{min(long, i / 20):.4f} 0.000 {-smooth(min(long, i / 20), CAME):.3f}' for i in range(25))}
    return clip


# --- one block up, one block down (walking; the grown one) ------------------------------------------------------------------
# All three rivals had it: up is work and the head does half of it (it bows to look, is thrown back so the chest comes up,
# thrown forward so the rump comes up, and stands tall because it is up). Down is not the same backwards: the head is not
# allowed to know. It rides level while the front is let go and caught on one leg, and nods once, when the rump lands.
# Never without a leg under it. A hoof's way: [(from, to, [(share, place along the way, height, heel), ...]), ...], in the
# world's px from where the middle stood; the hooves end where they stand, so nothing slides in the blend to the walk.

STEP_AHEAD = {'up': 19.0, 'down': 11.0}       # the block's face or edge before its middle where a step starts, px
TOE = {'fl': 9.8, 'fr': 9.8, 'bl': -8.9, 'br': -8.9}


def hoof_way(t, tag, ways):
    at = (TOE[tag], 0.0, 0.0)
    for t0, t1, way in ways:
        if t <= t0:
            break
        if t >= t1:
            at = tuple(way[-1][1:])
            continue
        f = (t - t0) / (t1 - t0)
        f = f * f * (3 - 2 * f) * .5 + f * .5
        full = [(0.0, *at), *way]
        at = tuple(smooth(f, [(w[0], w[i]) for w in full]) for i in (1, 2, 3))
        break
    return at


def a_step(rig, name, long, ahead, height, came, front, rear, face, ways, tail_keys):
    def travel(t):
        return smooth(t, came), (smooth(t, front) + smooth(t, rear)) / 2

    def frame(t):
        along, up = travel(t)
        f, b = smooth(t, front) - up, smooth(t, rear) - up
        v = {n: key(t, k) for n, k in face.items()}
        p = rig.pose(rig.trunk(f, b, v.get('x', 0), 0, 0, v.get('roll', 0)), v['neck'], v['neck2'], v['head'], v.get('jaw', 0), v.get('lids', 0), v['ears'])
        rig.tail_way(p, *[tuple(key(t, k)) for k in tail_keys])
        spots = {}
        for tag in TAGS:
            spot, h, heel = hoof_way(t, tag, ways[tag])
            spots[tag] = place(rig, p, tag, dict(spot=spot, lift=h - up, heel=max(0.0, heel)), along)
        return rig.legs(p, spots)

    clip = bake(rig, long, frame, rate=30, name=name, loop='hold', tail=dict(hold=11.0 if height > 0 else 16.0, drag=6.0 if height > 0 else 9.0, high=.8))
    n = round(long * 20)
    rows = [(i / 20, *travel(i / 20)) for i in range(n + 1)]
    clip['timeline'] = {'0.0': f'step {-ahead:.2f} {height:.2f}',
                        '0.05': 'path root ' + ' '.join(f'{t:.4f} {up:.3f} {-along:.3f}' for t, along, up in rows)}
    return clip


def step_up(rig):
    def front_up(spot, high=19):
        return [(.32, 9.6, 8.5, 62), (.62, spot - 8.5, high - 1.5, 55), (.82, spot - 2.6, high, 25), (1, spot, 16, 0)]

    def hind_up(start, spot):
        return [(.18, start + .3, 2, 45), (.45, start + 1.5, 12, 72), (.75, 17.5, 20.5, 55), (1, spot, 16, 0)]

    def on(spot, up=16, lift=2.6):
        return lambda a: [(.5, (a + spot) / 2, up + lift, 30), (1, spot, up, 0)]
    ways = {
        'fl': [(.06, .44, front_up(24)), (1.10, 1.38, on(40.8)(24))],
        'fr': [(.46, .82, front_up(34, 20.5)), (1.44, 1.64, on(40.8, lift=1.6)(34))],
        'bl': [(.20, .44, on(4, 0)(-8.9)), (.78, 1.08, hind_up(4, 22.1))],
        'br': [(.50, .74, on(11, 0)(-8.9)), (1.0, 1.36, hind_up(11, 22.1))],
    }
    return a_step(rig, 'step_up_1000', 1.7, STEP_AHEAD['up'], 16,
                  [(0, 0), (.25, 3.2), (.44, 7.8), (.66, 12.8), (.86, 16), (1.0, 18.2), (1.2, 23.6), (1.36, 27), (1.55, 29.6), (1.7, 31)],
                  [(0, 0), (.12, -.9), (.24, 2.4), (.46, 4.2), (.66, 8.0), (.86, 10.4), (1.02, 11.8), (1.2, 14.6), (1.38, 16.7), (1.55, 16.5), (1.7, 16)],
                  [(0, 0), (.16, -1.6), (.44, -1.4), (.66, 0), (.86, 1.8), (1.0, 4.6), (1.18, 11.6), (1.38, 15.8), (1.52, 16.3), (1.7, 16)],
                  dict(neck=[(0, [-4, 0, 0]), (.17, [21, 0, 0]), (.28, [20, 0, 0]), (.56, [12, 0, 0], 'out'), (.7, [13, 0, 0]), (1.0, [27, 0, 0]), (1.12, [24, 0, 0]), (1.46, [-8, 0, 0], 'out'), (1.7, [-6, 0, 0])],
                       neck2=[(0, [-1, 0, 0]), (.19, [9, 0, 0]), (.3, [9, 0, 0]), (.6, [0, 0, 0], 'out'), (.72, [1, 0, 0]), (1.02, [10, 0, 0]), (1.12, [9, 0, 0]), (1.51, [-3, 0, 0], 'out'), (1.7, [-2, 0, 0])],
                       head=[(0, [4, 0, 0]), (.21, [13, 0, 0]), (.32, [10, 0, 0]), (.63, [2, 0, 0], 'out'), (.75, [1, 0, 0]), (1.05, [-6, 0, 0]), (1.18, [-3, 0, 0]), (1.55, [10, 0, 0], 'out'), (1.7, [7, 0, 0])],
                       ears=[(0, [-10, 10]), (.12, [-38, -30], 'out'), (.4, [-34, -32]), (.62, [22, 30], 'out'), (1.1, [26, 12]), (1.46, [-32, 5], 'out'), (1.7, [-30, 20])],
                       roll=[(0, 0), (.26, -2.4), (.46, 0), (.64, 2.4), (.84, 0), (.95, -2), (1.1, 0), (1.26, 2.6), (1.46, 0), (1.7, 0)],
                       x=[(0, 0), (.26, -.7), (.64, .7), (.95, -.6), (1.26, .7), (1.5, 0)]),
                  ways, [[(0, [0, -1, .3]), (.9, [0, -.8, .8]), (1.12, [.05, -.75, .8], 'out'), (1.5, [0, -1, .4])],
                         [(0, [0, -1, .12]), (.9, [0, -1, .5]), (1.16, [.1, -.85, .7], 'out'), (1.55, [0, -1, .15])],
                         [(0, [0, -1, .02]), (.9, [0, -1, .2]), (1.2, [.1, -1, .4], 'out'), (1.6, [0, -1, .02])]])


def step_down(rig):
    def down(start, spot, over=1.6):
        return [(.3, max(start + 3, 14.5), over, 38), (.62, spot + .8, -5.5, 18), (1, spot, -16, 0)]

    def on(a, spot, up, lift=2.4):
        return [(.5, (a + spot) / 2, up + lift, 30), (1, spot, up, 0)]
    ways = {
        'fr': [(.12, .50, down(9.8, 21)), (1.12, 1.38, on(21, 38.8, -16))],
        'fl': [(.36, .80, [(.2, 11.5, 2, 55), (.42, 16.6, -1.5, 70), (.7, 25.5, -9.5, 38), (1, 32, -16, 0)]), (1.42, 1.60, on(32, 38.8, -16, 1.6))],
        'bl': [(.20, .44, on(-8.9, 3, 0)), (.74, 1.01, down(3, 19, 2.2)), (1.44, 1.58, on(19, 20.1, -16, 1))],
        'br': [(.52, .76, on(-8.9, 8, 0)), (.86, 1.28, down(8, 20.1, 2.2))],
    }
    level = [(0, [-6, 0, 0]), (.14, [10, 0, 0]), (.24, [9, 0, 0]), (.42, [-14, 0, 0]), (.54, [-24, 0, 0]), (.64, [-23, 0, 0]), (.86, [-18, 0, 0]), (1.05, [-10, 0, 0]), (1.16, [4, 0, 0]), (1.25, [10, 0, 0], 'out'), (1.5, [-8, 0, 0]), (1.65, [-7, 0, 0])]
    return a_step(rig, 'step_down_1000', 1.65, STEP_AHEAD['down'], -16,
                  [(0, 0), (.2, 2.4), (.38, 5.8), (.52, 10.2), (.7, 14.4), (.88, 17.8), (1.06, 22.4), (1.24, 26), (1.45, 28), (1.65, 29)],
                  [(0, 0), (.16, .5), (.28, -3.4), (.4, -8.6), (.51, -15), (.60, -17), (.74, -15.6), (.9, -16.4), (1.12, -15.2), (1.3, -16.3), (1.5, -15.9), (1.65, -16)],
                  [(0, 0), (.18, -1), (.34, -4.6), (.52, -7.2), (.7, -7.4), (.86, -9.4), (.98, -13.4), (1.1, -16), (1.22, -17.4), (1.36, -15.9), (1.5, -16.1), (1.65, -16)],
                  dict(neck=level,
                       neck2=[(0, [-2, 0, 0]), (.16, [4, 0, 0]), (.4, [-4, 0, 0]), (.54, [-8, 0, 0]), (.88, [-6, 0, 0]), (1.1, [-3, 0, 0]), (1.28, [11, 0, 0], 'out'), (1.52, [-5, 0, 0]), (1.65, [-3, 0, 0])],
                       head=[(0, [8, 0, 0]), (.22, [16, 0, 0]), (.42, [14, 0, 0]), (.56, [9, 0, 0]), (.7, [13, 0, 0]), (1.1, [14, 0, 0]), (1.31, [5, 0, 0], 'out'), (1.56, [16, 0, 0]), (1.65, [13, 0, 0])],
                       ears=[(0, [-10, 10]), (.16, [-34, -30], 'out'), (.44, [-30, -28]), (.54, [18, 26], 'out'), (.9, [-6, 24]), (1.15, [22, 18], 'out'), (1.45, [-28, 8]), (1.65, [-24, 18])],
                       lids=[(0, 0), (1.12, 0), (1.18, .7), (1.32, 0)],
                       roll=[(0, 0), (.32, 2.6), (.5, 3.2), (.7, -1.6), (.84, 0), (.97, -2.4), (1.1, 0), (1.18, 2.4), (1.4, 0)],
                       x=[(0, 0), (.32, .8), (.5, -.4), (.7, -.8), (.97, .6), (1.4, 0)]),
                  ways, [[(0, [0, -1, .3]), (.4, [0, -1, .6]), (.6, [0, -.8, .8], 'out'), (.9, [0, -.35, 1]), (1.1, [.05, -.12, 1]), (1.28, [.05, -.12, 1]), (1.5, [0, -1, .4])],
                         [(0, [0, -1, .12]), (.4, [0, -1, .4]), (.63, [0, -1, .7], 'out'), (.9, [0, -.35, 1]), (1.12, [.05, -.12, 1]), (1.3, [.05, -.12, 1]), (1.52, [0, -1, .2])],
                         [(0, [0, -1, .02]), (.4, [0, -1, .2]), (.66, [0, -1, .5], 'out'), (.9, [0, -.35, 1]), (1.14, [.05, -.1, 1]), (1.32, [.05, -.1, 1]), (1.54, [0, -1, .05])]])


# --- the calf's play: calf_play --------------------------------------------------------------------------------------------
# A burst of joy, clean and simple: a little bow, two stiff bounces, one small kick, square on its feet again, a tilt of the
# head. The first version landed with its legs in four directions and looked round, surprised: too much, the user said
# ("something more minecrafty and clean"), so the legs stay under the body the whole way.

def calf_play(rig):
    long = 3.0
    k = {
        'front': [(0, 0), (.26, -5.6), (.52, -5.2), (.62, -3.2), (.68, 0, 'in'), (.86, 8, 'out'), (1.05, 0, 'in'), (1.11, -2.6, 'out'), (1.19, 0, 'in'), (1.34, 5.4, 'out'), (1.50, 0, 'in'), (1.57, -2.4, 'out'),
                  (1.76, -1.2), (1.92, -.4), (2.0, -1.4), (2.16, .5, 'out'), (2.7, .4), (long, 0)],
        'rear': [(0, 0), (.24, .5, 'out'), (.52, .5), (.63, -3.4), (.69, 0, 'in'), (.87, 7.4, 'out'), (1.07, 0, 'in'), (1.13, -2.8, 'out'), (1.2, 0, 'in'), (1.35, 5, 'out'), (1.48, 0, 'in'), (1.54, -2.6, 'out'),
                 (1.72, 6, 'out'), (1.90, 0, 'in'), (1.97, -2.2, 'out'), (2.12, .2), (2.3, 0), (long, 0)],
        'yaw': [(0, 0), (.62, 0), (.87, 8), (1.07, 6), (1.35, -9), (1.5, -8), (1.75, -3), (1.95, 0), (long, 0)],
        'roll': [(0, 0), (.62, 0), (.87, -5), (1.07, 0), (1.35, 5), (1.5, 0), (1.74, -4), (1.92, 0), (long, 0)],
        'neck': [(0, [0, 0, 0]), (.28, [-4, 0, 0], 'out'), (.52, [-5, 0, 0]), (.64, [6, 0, 0]), (.8, [-10, 0, 0], 'out'), (1.08, [6, 0, 0], 'in'), (1.3, [-8, 0, 0], 'out'), (1.52, [8, 0, 0], 'in'), (1.74, [16, 0, 0], 'out'),
                 (1.98, [8, 0, 0]), (2.16, [-9, 0, 0], 'out'), (2.68, [-8, 0, 0]), (long, [0, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.3, [-4, 0, 0], 'out'), (.52, [-4, 0, 0]), (.66, [3, 0, 0]), (.84, [-4, 0, 0], 'out'), (1.1, [3, 0, 0], 'in'), (1.33, [-3, 0, 0], 'out'), (1.54, [4, 0, 0], 'in'), (1.76, [6, 0, 0], 'out'),
                  (2.0, [3, 0, 0]), (2.2, [-4, 0, 0], 'out'), (2.68, [-4, 0, 0]), (long, [0, 0, 0])],
        'head': [(0, [0, 0, 0]), (.32, [-2, 0, 0], 'out'), (.52, [-2, 0, 0]), (.68, [-4, 0, 0]), (.88, [10, 0, 0], 'out'), (1.13, [-6, 0, 0], 'in'), (1.37, [8, 0, 0], 'out'), (1.57, [-6, 0, 0], 'in'), (1.8, [-10, 0, 0], 'out'),
                 (2.03, [-2, 0, 0]), (2.24, [12, 0, 0], 'out'), (2.34, [12, 0, 0]), (2.46, [11, 0, 15], 'out'), (2.66, [11, 0, 15]), (2.82, [3, 0, 0]), (long, [0, 0, 0])],
        'lids': [(0, 0), (.4, 0), (.44, 1), (.5, 0), (1.04, 0), (1.1, .6), (1.18, 0), (2.4, 0), (2.46, 1), (2.54, 0)],
        'ears': [(0, [-10, 15]), (.12, [-36, -36], 'out'), (.6, [-32, -34]), (.72, [34, 38], 'out'), (.9, [6, 8]), (1.1, [-20, -22]), (1.22, [32, 28], 'out'), (1.4, [4, 6]), (1.6, [30, 30], 'out'), (1.95, [20, 22]),
                 (2.16, [-36, -34], 'out'), (2.42, [-34, -34]), (2.5, [-34, 12], 'out'), (2.66, [-32, 14]), (long, [-10, 15])],
    }

    def hop(a, top, b, lift, dz, heel, back):
        return [(a, top, dict(dz=dz, lift=lift, heel=heel), 0, 'out'), (top, b, back, 0, 'in')]
    plans = {
        'fl': [STAND, (.05, .2, dict(dz=-3.4, out=.8), 1.2), *hop(.675, .86, 1.04, 8.4, -1, 14, dict(dz=.3)), *hop(1.185, 1.34, 1.50, 5.9, -1.2, 12, STAND)],
        'fr': [STAND, (.09, .24, dict(dz=-2.6, out=.8), 1.2), *hop(.70, .87, 1.07, 8.8, -.2, 20, dict(dz=-.5)), *hop(1.20, 1.35, 1.47, 6.3, -.4, 18, STAND)],
        'bl': [STAND, *hop(.69, .87, 1.06, 7.8, 1, 22, dict(dz=.4)), *hop(1.20, 1.35, 1.49, 5.6, .6, 18, STAND), (1.55, 1.71, dict(dz=5.5, lift=10, heel=58), .5, 'out'), (1.71, 1.89, STAND, 0, 'in')],
        'br': [STAND, *hop(.70, .88, 1.08, 8.0, .4, 16, dict(dz=-.4)), *hop(1.19, 1.34, 1.47, 5.8, 1, 22, STAND), (1.58, 1.75, dict(dz=4.5, lift=8.5, heel=50), .5, 'out'), (1.75, 1.92, STAND, 0, 'in')],
    }

    def frame(t):
        v = {n: key(t, q) for n, q in k.items()}
        p = rig.pose(rig.trunk(v['front'], v['rear'], 0, 0, v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], 0, v['lids'], v['ears'])
        up = key(t, [(0, 0), (.06, 0), (.26, 1, 'out'), (2.0, .95), (2.4, .85), (2.62, 0, 'in')])
        wag = .28 * up * math.sin(t * 2 * math.pi * 4.2) * (1.0 if .26 < t < .6 or 2.2 < t < 2.6 else .25)
        rig.tail_way(p, (wag, -1 + 2.0 * up, .3 + .3 * up), (wag, -1 + 2.0 * up, .12 + .4 * up), (wag, -1 + 1.9 * up, .02 + .5 * up))
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, name='calf_play', tail=dict(hold=30.0, drag=34.0, high=.95))


MAKERS = {'step_up_1000': ('gemsbok', step_up), 'step_down_1000': ('gemsbok', step_down), 'calf_play': ('gemsbok_baby', calf_play),
          'mood_alert': ('gemsbok', mood_alert), 'snort_alarm': ('gemsbok', snort_alarm), 'stumble': ('gemsbok', stumble),
          'held_sink': ('gemsbok', held_sink), 'held_down': ('gemsbok', held_down), 'death_down': ('gemsbok', death_down),
          'calf_held_sink': ('gemsbok_baby', calf_held_sink), 'calf_held_down': ('gemsbok_baby', calf_held_down),
          'calf_death_down': ('gemsbok_baby', calf_death_down), **gemsbok_idle.MAKERS, **gemsbok_meet.MAKERS}


def made(names=()):
    """{name: clip} for every clip this makes (or those named)."""
    out = {}
    for name in names or MAKERS:
        model, make = MAKERS[name]
        out[name] = make(Rig(model))
    return out


def step_file(clips):
    """Its block moves for the game (assets/.../block_moves/gemsbok.json), as the impala's: nothing plays them until its
    code asks for them."""
    from model_parts import block_moves, write_block_moves
    flat = {k: v for k, v in clips.items() if '.step_' in k}
    moves = [{'name': n, 'clip': lambda s, n=n: f'{PRE}step_{n}_1000', 'ahead_px': far, 'starts_afloat': False, 'ends_afloat': False,
              'goes_down': n == 'down', 'end_level': 1 if n == 'up' else -1, 'wades': False} for n, far in STEP_AHEAD.items()]
    write_block_moves('gemsbok', block_moves(flat, [1.0], lambda s: 16.0 / s, moves, lead=5, rest=2), 'tools/gemsbok_anims.py write')


def main(argv):
    if not argv or argv[0] not in ('write', 'check'):
        print(__doc__)
        return 1
    data = read(CLIPS)
    clips = data['animations']
    wrong = unchanged(clips)
    if wrong:
        raise SystemExit('not as they were, nothing written: ' + ', '.join(wrong))
    new = made(argv[1:])
    if argv[0] == 'check':
        behind = [k for k, v in new.items() if clips.get(PRE + k) != json.loads(json.dumps(v))]
        print(f'{len(OLD["clips"])} old clips and {len(OLD["models"])} models as they were; {len(new)} made clips'
              + (f', behind this maker: {", ".join(behind)}' if behind else ' as this makes them'))
        return 1 if behind else 0
    for k, v in new.items():
        clips[PRE + k] = v
    if unchanged(clips):
        raise SystemExit('a made clip would replace an old one; nothing written')
    text = json.dumps(data, indent=1, ensure_ascii=False) + '\n'
    with open(CLIPS, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)
    if any('step_' in k for k in new):
        step_file(clips)
    print(f'wrote {len(new)} clips: ' + ', '.join(f'{k} {v["animation_length"]:g} s' for k, v in new.items()))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
