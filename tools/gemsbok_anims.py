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
from gemsbok_rig import TAGS, Rig, bake, geo_file, key, mix_place, ring  # noqa: E402

PRE = 'animation.gemsbok.'
CLIPS = os.path.join(mod_paths.assets('savanna'), 'animations', 'entity', 'gemsbok.animation.json')
# what was there before this maker (2026-12-22): their contents' prints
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
           'walk': '5f55dc6546ea'},
 'models': {'gemsbok': 'de3be913ba89', 'gemsbok_baby': '550a45b25ea9', 'gemsbok_female': 'ba0ce201d890'}}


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


def place(rig, pose, tag, spec):
    """A hoof's place from the way it is written: {stand's own words}, {'knee': {...}} or 'fold' (lying)."""
    if spec == 'fold':
        folded = dict(pose)
        rig.legs(folded, {tag: FOLD[tag]})
        return rig.place_of(folded, tag)
    if 'knee' in spec:
        return dict(rig.knee(pose, tag, **{k: v for k, v in spec['knee'].items() if k != 'give'}), give=spec['knee'].get('give', 1.1))
    return dict(rig.stand(tag, **spec))


def feet(rig, pose, t, plans):
    """Solves the legs from their plans: {tag: [first spec, (from, to, spec, lift), ...]}."""
    places = {}
    for tag in TAGS:
        plan = plans.get(tag) or [STAND]
        at = plan[0]
        now = None
        for t0, t1, spec, lift in plan[1:]:
            if t >= t1:
                at = spec
            elif t > t0:
                f = (t - t0) / (t1 - t0)
                f = f * f * (3 - 2 * f)
                now = mix_place(place(rig, pose, tag, at), place(rig, pose, tag, spec), f, lift * rig.size)
                break
            else:
                break
        places[tag] = now or place(rig, pose, tag, at)
    return rig.legs(pose, places)


def above(rig, pose, bones=('body',)):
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

DOWN_AT = dict(front=-14.1, rear=-14.1, x=-1.6, z=3.6, yaw=4.0, roll=-7.0)
PLANT = dict(dz=-6.5, out=1.8)                               # the hoof that will not lie down


def held_sink(rig):
    long = 2.9
    k = {
        'rear': [(0, 0), (.05, 0), (.27, -6.5, 'in'), (.36, -7.4, 'out'), (.56, -12.6, 'in'), (.7, -12.2, 'out'), (1.02, -13.4), (1.42, -13.7),
                 (2.1, -13.6), (2.62, -14.1)],
        'front': [(0, 0), (.1, .2), (.3, 1.2, 'out'), (.62, .6), (1.0, -5.6, 'in'), (1.22, -4.2, 'out'), (1.5, -4.3), (1.72, -3.0, 'out'), (1.9, -4.4),
                  (2.1, -4.6), (2.34, -8.4, 'in'), (2.42, -8.6), (2.62, -14.4, 'in'), (2.75, -13.7, 'out'), (2.9, -14.1)],
        'x': [(0, 0), (.3, -.8), (.6, -1.6)],
        'z': [(0, 0), (.06, 0), (.28, 2.8, 'out'), (.6, 3.6)],
        'yaw': [(0, 0), (.08, 0), (.34, -6), (.68, -10), (1.04, 8, 'in'), (1.4, 3), (2.05, 1), (2.4, 9), (2.64, 6, 'in'), (2.9, 4)],
        'roll': [(0, 0), (.04, 0), (.24, -15, 'out'), (.6, -11), (1.0, -8), (1.4, -14), (2.05, -13), (2.38, -18), (2.62, -9, 'in'), (2.9, -7)],
        'neck': [(0, [0, 0, 0]), (.12, [2, 2, 0]), (.36, [-14, -4, 6], 'out'), (.68, [6, -24, 0]), (.76, [4, -24, 0]), (1.06, [40, 12, 0], 'in'),
                 (1.2, [45, 11, 0], 'out'), (1.52, [40, -4, 4]), (1.78, [32, -9, 3]), (2.08, [38, -4, 3]), (2.36, [-2, -22, 10], 'out'), (2.6, [-8, -16, 7]),
                 (2.75, [24, -5, 0], 'in'), (2.9, [8, -4, 0], 'out')],
        'neck2': [(0, [0, 0, 0]), (.16, [0, 0, 0]), (.74, [-5, -20, 0]), (1.09, [24, 10, 0], 'in'), (1.56, [10, 0, 0]), (2.1, [9, 0, 0]),
                  (2.4, [-5, -14, 6]), (2.62, [-4, -10, 4]), (2.78, [13, 0, 0], 'in'), (2.9, [5, 0, 0])],
        'head': [(0, [0, 0, 0]), (.08, [-6, 6, 0]), (.4, [-24, -8, 6]), (.74, [-38, -12, -10]), (.82, [-36, -12, -10]), (1.13, [22, 8, 14], 'in'),
                 (1.3, [8, 4, 12], 'out'), (1.6, [2, -4, 8]), (1.85, [0, -12, 6]), (2.1, [4, -2, 6]), (2.42, [-16, -4, 24]), (2.64, [-14, -4, 16]),
                 (2.8, [8, -4, 5], 'in'), (2.9, [2, -4, 5], 'out')],
        'jaw': [(0, 0), (.14, 0), (.3, 9, 'out'), (.6, 14), (.95, 3), (1.4, 6), (2.0, 5), (2.36, 13), (2.62, 4), (2.9, 4)],
        'lids': [(0, 0), (.95, 0), (1.04, .8, 'in'), (1.25, .5), (1.4, .1), (2.55, 0), (2.62, .9, 'in'), (2.8, .3), (2.9, .15)],
        'ears': [(0, [0, 0]), (.06, [0, 40], 'out'), (.3, [25, 50]), (.7, [45, 50]), (1.04, [20, 25]), (1.4, [-12, 48]), (1.7, [-12, 40]), (1.8, [20, 50]),
                 (2.1, [-5, 46]), (2.4, [36, 48]), (2.68, [10, 20]), (2.9, [-6, 44])],
        'droop': [(0, [0, 0]), (.98, [0, 0]), (1.1, [14, 22], 'in'), (1.4, [6, 0]), (2.6, [0, 0]), (2.7, [18, 14], 'in'), (2.9, [4, 0])],
    }
    plans = {
        'fl': [STAND, (.40, .56, dict(dz=-4.5, lift=6, heel=42), 1), (.56, .72, dict(dz=-6, lift=5, heel=20), 0), (.74, .92, dict(dz=-3, out=4), 0),
               (2.18, 2.38, PLANT, 3)],
        'fr': [STAND, (.78, .96, dict(dz=0, out=2.2), 1.2), (2.08, 2.34, {'knee': dict(ahead=4.5, down=1.3)}, 1.5), (2.42, 2.66, 'fold', 0)],
        'bl': [STAND, (.10, .26, dict(dz=1.5, out=2.4), 2), (.46, .62, dict(dz=-4.6, out=4), 2.4), (2.3, 2.7, 'fold', .5)],
        'br': [STAND, (.06, .22, dict(dz=5, out=1.6), 2.4), (.34, .52, dict(dz=-3, out=2.8), 2), (2.24, 2.56, 'fold', .5)],
    }

    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        shake = 1.0 if .1 < t < 1.0 else .35                 # straining: a tremor, never even
        v['roll'] += shake * (.9 * math.sin(t * 31.0) + .5 * math.sin(t * 47.0 + 1)) * min(1.0, max(0.0, (t - .08) / .1)) * (0 if t > 2.6 else 1)
        v['front'] += ring(t, 2.62, .5, 5, 9) + (breath(t, 2.1, .35) if 1.2 < t < 2.1 else 0)
        v['head'] = [v['head'][0] + ring(t, 1.13, -7, 5, 7) + ring(t, 2.8, 5, 5, 8), v['head'][1], v['head'][2] + ring(t, 1.13, 6, 4, 6)]
        p = rig.pose(rig.hung(v['front'], v['rear'], v['x'], v['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'],
                     v['ears'], v['droop'])
        above(rig, p)
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, loop='hold', name='held_sink', tail=dict(ground=1.1, weight=1.3, hold=11.0, drag=4.0))


def held_down(rig):
    long = 4.2
    d = DOWN_AT
    k = {
        'front': [(0, -14.1), (.92, -14.1), (1.0, -14.3), (1.26, -7.0, 'out'), (1.36, -6.6), (1.44, -7.4), (1.66, -14.5, 'in'), (1.78, -13.9, 'out'), (1.92, -14.1), (3.1, -14.1),
                  (3.3, -13.2), (3.62, -14.1), (long, -14.1)],
        'rear': [(0, -14.1), (long, -14.1)],
        'yaw': [(0, 4), (.6, 5), (.95, 7), (1.32, -5, 'out'), (1.46, -4), (1.68, 10, 'in'), (2.3, 9), (3.0, 6), (long, 4)],
        'roll': [(0, -7), (.45, -7), (.72, -14), (.98, -11), (1.3, -13), (1.66, -12), (1.76, -8, 'in'), (2.2, -9), (3.2, -7), (long, -7)],
        'neck': [(0, [8, -4, 0]), (.5, [4, -6, 0]), (.8, [14, 0, 0]), (1.0, [24, 2, 0]), (1.3, [2, -20, 0], 'out'), (1.44, [4, -22, 0]), (1.7, [38, 12, 0], 'in'),
                 (1.84, [46, 15, 0], 'out'), (2.55, [46, 15, 0]), (2.95, [27, 8, 0]), (3.12, [29, 8, 0]), (3.5, [6, -5, 0]), (3.7, [6, -6, 0]), (long, [8, -4, 0])],
        'neck2': [(0, [5, 0, 0]), (.55, [2, -4, 0]), (.84, [8, 0, 0]), (1.04, [11, 2, 0]), (1.36, [-5, -18, 0], 'out'), (1.46, [-5, -18, 0]), (1.74, [12, 8, 0], 'in'),
                  (2.6, [12, 8, 0]), (3.0, [6, 4, 0]), (3.55, [1, -2, 0]), (long, [5, 0, 0])],
        'head': [(0, [2, -4, 5]), (.3, [0, -10, 5]), (.62, [0, -8, 4]), (.86, [-4, 0, 6]), (1.08, [10, 0, 4]), (1.42, [-34, -10, -10], 'out'), (1.5, [-32, -10, -9]),
                 (1.8, [-54, 2, -6], 'in'), (2.0, [-60, 2, -11]), (2.6, [-60, 2, -11]), (3.05, [-30, -8, -2]), (3.2, [-30, -8, -1]), (3.62, [-6, -10, 6]), (3.85, [4, -6, 5], 'out'),
                 (long, [2, -4, 5])],
        'jaw': [(0, 4), (.8, 5), (1.0, 2), (1.3, 15, 'out'), (1.6, 8), (1.8, 11, 'in'), (2.4, 7), (3.0, 7), (long, 4)],
        'lids': [(0, .15), (.4, .1), (.72, .45), (.95, .1), (1.6, 0), (1.72, 1, 'in'), (2.15, .85), (2.6, .7), (2.72, .1, 'out'), (3.0, .1), (3.75, .1), (3.81, 1), (3.9, .15), (long, .15)],
        'ears': [(0, [-6, 44]), (.3, [-14, 30]), (.42, [18, 48], 'out'), (.8, [10, 48]), (1.05, [30, 45]), (1.35, [48, 50]), (1.7, [8, 22]), (2.45, [8, 24]), (2.58, [-22, 26], 'out'),
                 (2.75, [4, 40]), (3.4, [20, 46]), (long, [-6, 44])],
        'droop': [(0, [4, 0]), (1.5, [0, 0]), (1.76, [26, 20], 'in'), (2.4, [24, 20]), (2.6, [4, 10]), (long, [4, 0])],
    }
    far = dict(dz=-11, out=3.4)
    plans = {'fl': [PLANT, (1.60, 1.76, far, .3), (1.78, 2.05, 'fold', .4), (2.62, 2.86, dict(dz=-13, out=2.4, lift=2.2, heel=25), 2.0), (2.88, 3.0, dict(dz=-10, out=2.2), .2),
                    (3.36, 3.56, PLANT, 1.6)],
             'fr': ['fold', (1.02, 1.24, {'knee': dict(ahead=3.6, down=1.3)}, 0), (1.46, 1.68, 'fold', 0)],
             'bl': ['fold', (1.06, 1.26, dict(dz=-5.5, out=4.4), 1.5), (1.5, 1.8, dict(dz=-6.5, out=4.8), 0), (2.0, 2.4, 'fold', .8)],
             'br': ['fold']}

    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        quick = 1.0 if t < 1.0 or t > 3.2 else 1.7 if t > 1.9 else 0.0    # it pants hardest just after it was thrown flat
        b = breath(t, 10 / long, .5 * quick)
        strain = max(0.0, 1 - abs(t - 1.38) / .22)
        v['roll'] += b * 1.1 + strain * 1.4 * math.sin(t * 43)
        v['front'] += .3 * b + ring(t, 1.66, .5, 5, 9)
        v['neck'] = [v['neck'][0] - 1.8 * b, v['neck'][1], v['neck'][2]]
        v['head'] = [v['head'][0] + 1.2 * b + ring(t, 1.79, 6, 5, 8), v['head'][1], v['head'][2]]
        p = rig.pose(rig.hung(v['front'], v['rear'], d['x'], d['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'],
                     v['ears'], v['droop'])
        above(rig, p)
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, loop=True, name='held_down', tail=dict(ground=1.1, weight=1.3, hold=11.0, drag=4.0))


# The calf's: not a fighter. It bolts on the spot, front legs running while its hind end is already held, sits down, is
# all legs when the front gives; then it calls for its mother, and listens.

CALF_AT = dict(front=-14.1, rear=-14.1, x=-1.0, z=2.4, yaw=3.0, roll=-6.0)


def calf_held_sink(rig):
    long = 2.0
    k = {
        'rear': [(0, 0), (.05, 0), (.22, -4.5, 'in'), (.3, -3.6, 'out'), (.5, -12.8, 'in'), (.62, -12.0, 'out'), (.95, -13.6), (1.3, -14.1)],
        'front': [(0, 0), (.06, -.8), (.2, 3.4, 'out'), (.34, 0), (.46, -.6, 'out'), (.62, -3.4), (.78, -2.0, 'out'), (.95, -4.0), (1.02, -4.4), (1.24, -14.3, 'in'), (1.36, -13.3, 'out'),
                  (1.5, -14.1)],
        'x': [(0, 0), (.4, -1.0)],
        'z': [(0, 0), (.05, 0), (.16, -2.6, 'out'), (.36, 1.4, 'in'), (.6, 2.4, 'out')],
        'yaw': [(0, 0), (.2, 7, 'out'), (.42, -7), (.62, 4), (.8, -10), (1.0, -4), (1.24, 9, 'in'), (1.5, 4), (long, 3)],
        'roll': [(0, 0), (.18, 5, 'out'), (.4, -12), (.7, -4), (.95, -10), (1.24, -3, 'in'), (1.4, -8, 'out'), (long, -6)],
        'neck': [(0, [0, 0, 0]), (.06, [8, 0, 0]), (.22, [-20, 6, 0], 'out'), (.44, [-8, -14, 0]), (.62, [-16, 4, 0]), (.84, [-14, -30, 0], 'out'), (1.02, [-10, -30, 0]),
                 (1.32, [34, 4, 0], 'in'), (1.44, [38, 6, 0], 'out'), (1.72, [4, 6, 0]), (1.84, [8, 2, 0]), (long, [-4, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.28, [-8, 6, 0], 'out'), (.5, [-4, -10, 0]), (.9, [-6, -24, 0]), (1.06, [-6, -24, 0]), (1.35, [16, 0, 0], 'in'), (1.76, [2, 4, 0]), (long, [-2, 0, 0])],
        'head': [(0, [0, 0, 0]), (.08, [6, 0, 0]), (.28, [-18, 4, 8]), (.5, [-6, -10, -6]), (.7, [-16, 4, 0]), (.94, [-20, -12, -8]), (1.1, [-18, -12, -8]), (1.37, [-26, 0, 8], 'in'),
                 (1.5, [-34, 0, 10], 'out'), (1.8, [-2, 6, 4]), (long, [-4, 0, 3])],
        'jaw': [(0, 0), (.1, 0), (.2, 20, 'out'), (.36, 6), (.8, 8), (.9, 26, 'out'), (1.06, 22), (1.2, 4), (1.7, 3), (long, 3)],
        'lids': [(0, 0), (1.22, 0), (1.3, 1, 'in'), (1.5, .6), (1.66, .1), (long, .1)],
        'ears': [(0, [0, 0]), (.08, [30, 44], 'out'), (.5, [44, 30]), (.9, [10, 34]), (1.3, [30, 24]), (1.7, [12, 20]), (long, [16, 22])],
        'droop': [(0, [0, 0]), (.7, [6, 0]), (1.3, [30, 34], 'in'), (1.5, [30, 26]), (long, [22, 20])],
    }
    plans = {
        'fl': [STAND, (.10, .2, dict(dz=-7, lift=8, heel=40), 1), (.2, .32, dict(dz=-3, out=2), 0), (.36, .46, dict(dz=2, lift=6, heel=60), 1), (.46, .58, dict(dz=-7, out=4), 1),
               (.70, .80, dict(dz=-9, lift=5, out=3, heel=20), 0), (.82, .92, dict(dz=-6, out=6), 0), (1.06, 1.26, dict(dz=-13, out=8), .5), (1.5, 1.78, 'fold', 1)],
        'fr': [STAND, (.16, .28, dict(dz=2, lift=5, heel=60), 1), (.28, .4, dict(dz=-8, lift=6, heel=20), 0), (.4, .5, dict(dz=-4, out=3), 0), (.60, .70, dict(dz=2, lift=4, heel=50), 0),
               (.70, .84, dict(dz=-5, out=5), 1), (1.0, 1.22, {'knee': dict(ahead=4, down=1.3, out=1.5)}, .5), (1.24, 1.5, 'fold', 0)],
        'bl': [STAND, (.08, .18, dict(dz=-5, out=1), 2), (.24, .36, dict(dz=3, out=3), 1.5), (.42, .56, dict(dz=-6, out=5), 2), (1.1, 1.4, 'fold', .5)],
        'br': [STAND, (.13, .25, dict(dz=3, out=1), 2), (.32, .46, dict(dz=-4, out=3), 2), (1.0, 1.3, 'fold', .5)],
    }

    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        b = breath(t, 3.2, 1.0) if t > 1.45 else 0
        v['roll'] += (1.6 * math.sin(t * 37) + math.sin(t * 58 + 1)) * (1 if .1 < t < 1.1 else 0) + b
        v['neck'] = [v['neck'][0] - 2 * b, v['neck'][1], v['neck'][2]]
        v['head'] = [v['head'][0] + ring(t, 1.37, -8, 6, 8), v['head'][1], v['head'][2]]
        p = rig.pose(rig.hung(v['front'], v['rear'], v['x'], v['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'],
                     v['ears'], v['droop'])
        above(rig, p)
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, loop='hold', name='calf_held_sink', tail=dict(ground=1.0, weight=1.2, hold=12.0, drag=4.0))


def calf_held_down(rig):
    long = 3.8
    d = CALF_AT
    k = {
        'front': [(0, -14.1), (1.62, -14.1), (1.76, -11.2, 'out'), (1.9, -13.4, 'in'), (2.0, -12.2, 'out'), (2.16, -14.2, 'in'), (2.3, -14.1), (long, -14.1)],
        'yaw': [(0, 3), (.4, 2), (1.6, 5), (1.76, -3, 'out'), (1.92, 7), (2.04, 0), (2.2, 6), (3.0, 5), (long, 3)],
        'roll': [(0, -6), (1.55, -7), (1.72, -13, 'out'), (1.88, -5), (2.02, -11), (2.2, -6), (long, -6)],
        'neck': [(0, [-4, 0, 0]), (.24, [6, 0, 0]), (.46, [-20, -4, 0], 'out'), (.95, [-19, -5, 0]), (1.15, [-8, -10, 0]), (1.55, [-8, -12, 0]), (1.76, [-18, 6, 0], 'out'), (1.98, [-6, 10, 0]),
                 (2.3, [18, 6, 0]), (2.62, [36, 6, 0], 'in'), (2.7, [34, 6, 0]), (3.02, [35, 6, 0]), (3.3, [2, -8, 0]), (3.5, [0, -9, 0]), (long, [-4, 0, 0])],
        'neck2': [(0, [-2, 0, 0]), (.3, [6, 0, 0]), (.52, [-9, -4, 0], 'out'), (.98, [-8, -6, 0]), (1.2, [0, -14, 0]), (1.55, [0, -16, 0]), (1.85, [-6, 6, 0]), (2.35, [8, 2, 0]), (2.66, [16, 0, 0], 'in'),
                  (3.05, [16, 0, 0]), (3.36, [0, -8, 0]), (long, [-2, 0, 0])],
        'head': [(0, [-4, 0, 3]), (.3, [10, 0, 2]), (.56, [-26, -2, 0], 'out'), (.98, [-24, -4, 0]), (1.22, [0, -14, 6]), (1.55, [2, -18, 8]), (1.85, [-20, 6, -6]), (2.3, [-10, 4, 4]), (2.68, [-34, 2, 8], 'in'),
                 (3.06, [-34, 2, 8]), (3.4, [-2, -10, 6]), (long, [-4, 0, 3])],
        'jaw': [(0, 3), (.34, 2), (.5, 27, 'out'), (.66, 22), (.74, 26), (.98, 4), (1.7, 6), (1.8, 20, 'out'), (2.0, 6), (long, 3)],
        'lids': [(0, .1), (.5, .5), (.9, .4), (1.0, .05), (1.4, .05), (1.45, 1), (1.53, .05), (2.4, .1), (2.75, .8), (3.02, .85), (3.1, 0, 'out'), (long, .1)],
        'ears': [(0, [16, 22]), (.5, [30, 34]), (1.0, [28, 30]), (1.14, [-30, -10], 'out'), (1.5, [-26, 6]), (1.75, [40, 40], 'out'), (2.4, [24, 26]), (3.0, [22, 26]), (3.1, [-34, 18], 'out'),
                 (3.4, [-20, -16]), (long, [16, 22])],
        'droop': [(0, [22, 20]), (.5, [28, 26]), (1.12, [0, 4], 'out'), (1.5, [2, 6]), (1.8, [10, 10]), (2.5, [30, 32]), (3.0, [32, 32]), (3.12, [0, 18], 'out'), (3.5, [6, 4]), (long, [22, 20])],
    }
    plans = {'fl': ['fold', (1.60, 1.72, dict(dz=-9, out=5, lift=3, heel=20), 3), (1.72, 1.82, dict(dz=-5, out=5), 0), (1.86, 1.97, dict(dz=-12, out=6, lift=2, heel=10), 2.5),
                    (1.97, 2.08, dict(dz=-8, out=6), 0), (2.2, 2.5, 'fold', .8)],
             'fr': ['fold', (1.70, 1.82, {'knee': dict(ahead=3, down=1.4, out=1)}, .5), (1.92, 2.14, 'fold', 0)],
             'bl': ['fold', (1.64, 1.78, dict(dz=-3, out=5, lift=1.5, heel=20), 1.5), (1.78, 1.9, dict(dz=-6, out=5), 0), (2.05, 2.35, 'fold', .6)],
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

    return bake(rig, long, frame, loop=True, name='calf_held_down', tail=dict(ground=1.0, weight=1.2, hold=12.0, drag=4.0))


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


def sink_dead(rig, first, last, long, name):
    """The held animal lets go: the head sinks first, the breath leaves it, the trunk rolls over last, faster as it goes."""
    end = end_of(last)
    if 'position' in end.get('root', {}) or any(end.get('root', {}).get('rotation', [0])):
        raise SystemExit(f'{last} moves its root')
    pick = lambda p, b, ch: p.get(b, {}).get(ch, [0.0, 0.0, 0.0])  # noqa: E731
    roll = {'body': (.42, .86, 'in'), 'neck_base': (.06, .8, 'io'), 'neck_mid': (.1, .84, 'io'), 'head': (.0, .88, 'io'), 'jaw': (.3, .95, 'io'),
            'ear_l': (.05, .5, 'io'), 'ear_r': (.12, .6, 'io'), 'lid_l': (.1, .9, 'io'), 'lid_r': (.1, .9, 'io'),
            'tail_base': (.4, .86, 'in'), 'tail_mid': (.4, .9, 'in'), 'tail_tip': (.4, .95, 'in')}
    legs = {'fl': (.12, .8), 'fr': (.45, .95), 'bl': (.5, 1.0), 'br': (.4, .86)}

    def frame(t):
        u, p = t / long, {}
        for b in rig.names:
            if b == 'root' or b[:3] in ('fl_', 'fr_', 'bl_', 'br_'):
                continue
            t0, t1, how = roll.get(b, (.2, .9, 'io'))
            for ch in ('rotation', 'position'):
                a, z = pick(first, b, ch), pick(end, b, ch)
                p.setdefault(b, {})[ch] = key(u, [(0, a), (t0, a), (t1, z, how), (1.0, z)] if t1 < 1 else [(0, a), (t0, a), (1.0, z, how)])
        # a last breath, going out
        out = key(u, [(0, 0), (.1, 1), (.36, -.4), (.5, 0)])
        p['body']['rotation'][2] += -1.2 * out
        droop = key(u, [(0, 0), (.08, 0), (.44, 1, 'in'), (.58, .92), (.86, 0, 'in')])      # the head sinks before the trunk goes
        p['neck_base']['rotation'][0] += -3 * out + 26 * droop
        p['neck_mid']['rotation'][0] += 12 * droop
        p['head']['rotation'][0] -= 30 * droop
        shake = ring(t, .86 * long, 1, 5, 9)
        p['body']['rotation'][2] += 1.6 * shake
        places = {}
        for tag in TAGS:
            t0, t1 = legs[tag]
            f = min(1.0, max(0.0, (u - t0) / (t1 - t0)))
            f = f * f * (3 - 2 * f)
            a, z = rig.place_of(dict(p, **{b: first[b] for b in rig.leg[tag]['chain']}), tag), rig.place_of(dict(p, **{b: end.get(b, {}) for b in rig.leg[tag]['chain']}), tag)
            fixed = rig.place_of(first, tag)                  # planted till it goes: where it stood in the world
            a['pos'], a['turn'] = fixed['pos'], fixed['turn']
            places[tag] = mix_place(a, z, f)
        rig.legs(p, places)
        if u >= 1:
            p.update({b: {ch: list(v) for ch, v in end.get(b, {}).items()} for tag in TAGS for b in rig.leg[tag]['chain']})
        return p

    clip = bake(rig, long, frame, loop='hold', name=name, tail=False)
    return clip


def first_of(clip):
    out = {}
    for b, chans in clip['bones'].items():
        for ch, tr in chans.items():
            out.setdefault(b, {})[ch] = list(tr[min(tr, key=float)])
    return out


def death_down(rig):
    return sink_dead(rig, first_of(held_down(rig)), 'death_grown', 1.5, 'death_down')


def calf_death_down(rig):
    return sink_dead(rig, first_of(calf_held_down(rig)), 'death', 1.2, 'calf_death_down')


MAKERS = {'held_sink': ('gemsbok', held_sink), 'held_down': ('gemsbok', held_down), 'death_down': ('gemsbok', death_down),
          'calf_held_sink': ('gemsbok_baby', calf_held_sink), 'calf_held_down': ('gemsbok_baby', calf_held_down),
          'calf_death_down': ('gemsbok_baby', calf_death_down)}


def made(names=()):
    """{name: clip} for every clip this makes (or those named)."""
    out = {}
    for name in names or MAKERS:
        model, make = MAKERS[name]
        out[name] = make(Rig(model))
    return out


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
    print(f'wrote {len(new)} clips: ' + ', '.join(f'{k} {v["animation_length"]:g} s' for k, v in new.items()))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
