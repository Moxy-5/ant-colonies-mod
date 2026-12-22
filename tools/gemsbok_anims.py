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
from gemsbok_rig import HOW, TAGS, Rig, bake, geo_file, key, mix_place, ring  # noqa: E402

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
        'neck': [(0, w['neck']), (.6, w['neck']), (.8, [-21, 0, 0], 'out'), (1.35, [-20, 1, 0]), (1.7, [12, -8, 8]), (1.8, [13, -8, 8]), (2.02, [11, 7, -6]), (2.12, [10, 7, -6]),
                 (2.36, [-19, 1, 0], 'out'), (3.55, [-18, 1, 0]), (3.92, [-13, 0, 0]), (4.12, [-15, -13, 0], 'out'), (4.62, [-12, -14, 0]), (4.84, [-17, 1, 0], 'out'), (long, w['neck'])],
        'neck2': [(0, w['neck2']), (.62, w['neck2']), (.84, [-7, 0, 0], 'out'), (1.35, [-6, 1, 0]), (1.74, [6, -4, 4]), (2.05, [6, 3, -3]), (2.38, [-6, 0, 0], 'out'), (3.55, [-5, 0, 0]),
                  (3.92, [-3, 0, 0]), (4.12, [-6, -12, 0], 'out'), (4.62, [-4, -13, 0]), (4.84, [-6, 0, 0], 'out'), (long, w['neck2'])],
        'head': [(0, w['head']), (.6, w['head']), (.84, [23, 0, 0], 'out'), (1.35, [22, 1, 0]), (1.76, [-10, 11, -16]), (1.84, [-10, 11, -16]), (2.08, [-9, -8, 12]), (2.16, [-8, -8, 12]),
                 (2.42, [21, 1, 0], 'out'), (3.55, [20, 1, 0]), (3.94, [13, 0, 0]), (4.14, [19, -20, 0], 'out'), (4.62, [15, -20, -2]), (4.86, [19, 1, 0], 'out'), (long, w['head'])],
        'lids': [(0, 0), (3.9, 0), (4.0, 1), (4.12, 0), (4.62, 0), (4.7, .9), (4.8, 0)],
        'ears': [(0, w['ears']), (.44, w['ears']), (.54, [-42, -40], 'out'), (1.6, [-38, -44]), (2.3, [-40, -36]), (2.62, [-40, -36]), (2.7, [28, -40], 'out'), (3.02, [30, -40]), (3.12, [-36, -42], 'out'),
                 (3.9, [-34, -40]), (4.06, [-44, 8], 'out'), (4.6, [-40, 12]), (4.82, [34, -40], 'out'), (long, w['ears'])],
    }
    plans = dict(WATCH_FEET)
    plans = {tag: [spec] for tag, spec in plans.items()}
    plans['fl'] += [(2.42, 2.72, dict(dz=-1.5, lift=6, heel=60), .6, 'out'), (3.46, 3.88, WATCH_FEET['fl'], 0)]

    def frame(t):
        p_b = breath(t, 7 / long, 1.0) * (.25 if .8 < t < 1.35 or 2.7 < t < 3.45 else 1.0)       # it holds its breath to listen
        held = max(0.0, 1 - abs(t - 3.1) / .42) ** .5
        q = {n: list(v) for n, v in k.items()}
        p = watch(rig, t, q, plans)
        p['body']['rotation'][0] -= .5 * p_b
        p['neck_base']['rotation'][0] -= .7 * p_b
        p['head']['rotation'][0] += .9 * p_b
        p['fl_lower']['rotation'][0] += 1.6 * held * math.sin(t * 9.0)                             # the held hoof is alive
        return p

    return bake(rig, long, frame, loop=True, name='mood_alert', tail=dict(hold=6.0, drag=2.6))


def snort_alarm(rig):
    long = 1.8
    w = WATCH
    k = {
        'rear': [(0, -.5), (.25, -1.6), (.29, -1.6), (.36, .8, 'in'), (.46, .5), (.6, -1.9, 'out'), (.7, .5, 'in'), (.82, -.9, 'out'), (1.2, -.6), (long, -.5)],
        'front': [(0, .8), (.26, 1.7), (.3, 1.7), (.385, -1.9, 'in'), (.45, -1.6), (.6, 1.9, 'out'), (.7, -.6, 'in'), (.79, 1.6, 'out'), (.95, .7), (1.2, .8), (long, .8)],
        'z': [(0, .5), (.25, 2.0), (.29, 2.0), (.38, -1.8, 'in'), (.45, -1.5), (.6, 1.7, 'out'), (.7, -.9, 'in'), (.85, .4, 'out'), (long, .5)],
        'x': [(0, 0), (.3, 0), (.58, -1.2), (.7, .6, 'in'), (.85, 0), (1.05, .7), (1.35, .6), (long, 0)],
        'yaw': [(0, 0), (.85, 0), (1.12, -3), (1.35, -3), (1.6, 0)],
        'roll': [(0, 0), (.36, -1), (.58, -3.2), (.7, 3, 'in'), (.8, -2, 'out'), (1.0, 0), (1.15, 1.4), (1.4, 1), (long, 0)],
        'neck': [(0, w['neck']), (.27, [-25, 0, 0]), (.31, [-25, 0, 0]), (.4, [18, 0, 0], 'in'), (.46, [19, 0, 0], 'out'), (.62, [-21, 0, 0], 'out'), (.725, [1, 0, 0], 'in'), (.84, [-20, 0, 0], 'out'),
                 (.92, [-16, 0, 0]), (1.1, [-14, -30, 0], 'out'), (1.34, [-13, -30, 0]), (1.54, [-18, 1, 0], 'out'), (long, w['neck'])],
        'neck2': [(0, w['neck2']), (.28, [-9, 0, 0]), (.32, [-9, 0, 0]), (.42, [10, 0, 0], 'in'), (.64, [-10, 0, 0], 'out'), (.74, [3, 0, 0], 'in'), (.87, [-9, 0, 0], 'out'), (.94, [-6, 0, 0]),
                  (1.12, [-4, -24, 0], 'out'), (1.35, [-4, -24, 0]), (1.55, [-6, 0, 0], 'out'), (long, w['neck2'])],
        'head': [(0, w['head']), (.28, [4, 0, 0]), (.33, [2, 0, 0]), (.445, [14, 0, 0], 'in'), (.5, [10, 0, 0]), (.66, [-3, 0, 0], 'out'), (.76, [20, 0, 4], 'in'), (.9, [11, 0, -3], 'out'), (.95, [13, 0, 0]),
                 (1.13, [13, -21, 0], 'out'), (1.36, [12, -21, -2]), (1.57, [20, 1, 0], 'out'), (long, w['head'])],
        'jaw': [(0, 0), (.32, 0), (.4, 7, 'out'), (.5, 1), (.62, 3), (.72, 0)],
        'lids': [(0, 0), (.34, 0), (.41, .75, 'in'), (.55, 0), (.68, 0), (.72, .5), (.8, 0), (.98, 0), (1.04, .9), (1.12, 0)],
        'ears': [(0, w['ears']), (.09, [-44, -44], 'out'), (.33, [-44, -42]), (.41, [42, 34], 'out'), (.6, [20, -5]), (.72, [-40, -36], 'out'), (.95, [-42, -40]), (1.1, [-30, 16], 'out'), (1.36, [-26, 18]),
                 (1.54, [30, -40], 'out'), (long, w['ears'])],
    }
    plans = {tag: [spec] for tag, spec in WATCH_FEET.items()}
    plans['fl'] += [(.42, .6, dict(dz=-3.2, lift=8.5, heel=58), 0, 'out'), (.61, .7, dict(dz=-2.4), 0, 'in'), (1.44, 1.62, WATCH_FEET['fl'], 1.0)]
    plans['bl'] += [(.33, .39, dict(dz=1, heel=16), 0, 'in'), (.42, .56, dict(dz=1), 0)]

    def frame(t):
        up = key(t, [(0, 0), (.33, 0), (.42, 1, 'out'), (.62, .9), (1.05, .2), (1.5, 0)])       # the tail jerks up with the blow
        p = watch(rig, t, k, plans, [(0, -1 + 1.25 * up, .3 + .7 * up), (0, -1 + 1.0 * up, .12 + .9 * up), (0, -1 + .5 * up, .02 + .8 * up)])
        p['neck_base']['rotation'][0] += ring(t, .70, 3.0, 7, 9)                                  # the stamp runs up to the horn tips
        p['head']['rotation'][0] += ring(t, .74, -5.0, 8, 8)
        p['head']['rotation'][2] += ring(t, .74, 3.5, 7, 7)
        return p

    return bake(rig, long, frame, name='snort_alarm', tail=dict(hold=10.0, drag=5.5))


# --- hit at a full gallop: stumble -----------------------------------------------------------------------------------------
# The weight's version: struck on the left haunch while both hind hooves are in the air, so nothing stops the rump; planted
# hooves keep their place on the ground while the body goes over them; the rump tipping over the braced leg nearly throws
# it, and is what lets the hind legs come under. From the prey's: the head is up before the body is. It starts and ends in
# the gallop's own poses (0.40 s, 0.21 s) and carries its own way (a 'path root' note): 83 px in 0.96 s against the gallop's 94.

CAME = [(0, 0), (.12, 12), (.25, 23), (.38, 33), (.49, 41), (.65, 54), (.83, 71), (.96, 83)]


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
    long = .96
    k = {
        'front': [(0, -.5), (.1, 1.2, 'out'), (.25, -2.5), (.38, -6.5, 'in'), (.49, -8.6, 'out'), (.56, -8.0), (.65, -4.8), (.83, 4.0, 'out'), (long, 1.5)],
        'rear': [(0, 1), (.05, .6), (.25, -9.2, 'in'), (.31, -8.8), (.47, -1.2), (.52, -1.6), (.65, -8.2, 'in'), (.71, -8.0), (.85, -1.2, 'out'), (long, -1)],
        'x': [(0, 0), (.08, -.8, 'out'), (.25, -2.6), (.38, -2), (.5, -.5), (.65, 0)],
        'yaw': [(0, 0), (.09, -9, 'out'), (.25, -18), (.38, -13), (.49, -7), (.65, -2), (.83, 3), (long, 0)],
        'roll': [(0, 0), (.08, -9, 'out'), (.24, -17), (.38, -6), (.5, 7.5), (.65, 3), (.83, -2), (long, 0)],
        'neck': [(0, [4.6, 0, 0]), (.12, [-14, 10, 0], 'out'), (.27, [4, 16, 0]), (.4, [25, 6, 0], 'in'), (.5, [28, 2, 0], 'out'), (.66, [-4, 0, 0], 'out'), (.76, [-6, 0, 0]), (.88, [6, 0, 0]), (long, [9, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.13, [-7, 6, 0], 'out'), (.28, [4, 10, 0]), (.41, [22, 4, 0], 'in'), (.52, [14, 2, 0]), (.67, [-5, 0, 0], 'out'), (.86, [-1, 0, 0]), (long, [0, 0, 0])],
        'head': [(0, [-5, 0, 0]), (.14, [-17, 6, 7], 'out'), (.29, [4, 6, 14]), (.43, [4, 2, 6], 'in'), (.54, [-12, 0, -6], 'out'), (.69, [-27, 0, 0], 'out'), (.86, [-8, 0, 0]), (long, [-2, 0, 0])],
        'jaw': [(0, 0), (.1, 12, 'out'), (.25, 18), (.4, 10), (.5, 5), (.66, 15), (.85, 6), (long, 0)],
        'lids': [(0, 0), (.38, .3), (.47, .85, 'in'), (.58, 0, 'out')],
        'ears': [(0, [20, 20]), (.1, [42, 26], 'out'), (.27, [46, 45]), (.46, [-5, 5]), (.66, [46, 38], 'out'), (long, [44, 30])],
    }
    plans = {
        'fl': [dict(spot=13, heel=10), (.02, .13, dict(spot=13, heel=26), 0), (.13, .275, dict(dz=1, lift=4.5, heel=62), 0), (.275, .37, dict(dz=0, lift=3.5, heel=75), 0),
               (.36, .47, {'knee': dict(ahead=3, down=1.55)}, 0, 'in'), (.53, .66, dict(dz=-5, lift=3, heel=20), 1), (.66, .83, dict(dz=-3, lift=7, heel=45), 0)],
        'fr': [dict(dz=6, lift=2, heel=60), (0, .11, dict(dz=8, lift=5, heel=70), 0), (.11, .25, dict(dx=-4, dz=-10, lift=2, heel=-12), 2), (.25, .33, dict(spot=50, dx=-4), 0, 'in'),
               (.52, .66, dict(spot=50, dx=-3, heel=45), 0), (.66, .82, dict(dz=-10, lift=6, heel=10), 2)],
        'bl': [dict(dz=-3, lift=5, heel=20), (0, .09, dict(dx=-4, dz=-4, lift=5, heel=20), 0), (.09, .24, dict(dx=-5, dz=9, lift=.6, heel=75), 0), (.25, .38, dict(dx=-4, dz=2, lift=3.5, heel=55), 0),
               (.38, .52, dict(dx=-1, dz=-8, lift=4, heel=15), .5), (.52, .62, dict(spot=58, out=1), 0, 'in'), (.7, .84, dict(spot=58, heel=38, out=.5), 0)],
        'br': [dict(dz=-7, lift=5, heel=20), (0, .09, dict(dx=-5, dz=-8, lift=3), 0), (.09, .18, dict(spot=19, dx=-9), 0, 'in'), (.24, .39, dict(spot=19, dx=-8, heel=48), 0),
               (.39, .5, dict(dx=-3, dz=-2, lift=6, heel=40), .5), (.5, .61, dict(spot=54, out=1.5), 0, 'in'), (.68, .84, dict(spot=54, heel=50, out=.6), 0)],
    }

    def frame(t):
        v = {n: key(t, k[n]) for n in k}
        p = rig.pose(rig.trunk(v['front'], v['rear'], v['x'], 0, v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'], v['ears'])
        up = key(t, [(0, .35), (.12, .5, 'out'), (.3, 1.0), (.5, 1.8, 'out'), (.66, .7), (long, .1)])
        side = key(t, [(0, 0), (.12, .8, 'out'), (.3, .6), (.5, 0), (long, 0)])
        rig.tail_way(p, (side, up - .3, 1), (side, up - .25, 1), (side * .8, up - .4, 1))
        above(rig, p)
        came = smooth(t, CAME)
        w = min(1.0, t / .09) if t < .5 else min(1.0, (long - t) / .13)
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
    clip['timeline'] = {'0.05': 'path root ' + ' '.join(f'{min(long, i / 20):.4f} 0.000 {-smooth(min(long, i / 20), CAME):.3f}' for i in range(21))}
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
        'br': [(.50, .74, on(9.5, 0)(-8.9)), (1.09, 1.42, hind_up(9.5, 22.1))],
    }
    return a_step(rig, 'step_up_1000', 1.7, STEP_AHEAD['up'], 16,
                  [(0, 0), (.25, 3.2), (.44, 7.8), (.66, 12.8), (.84, 16), (1.08, 21), (1.34, 26.8), (1.55, 29.6), (1.7, 31)],
                  [(0, 0), (.12, -.9), (.24, 2.4), (.46, 4.4), (.66, 9.2), (.84, 12.2), (1.08, 14.6), (1.36, 16.9), (1.55, 16.5), (1.7, 16)],
                  [(0, 0), (.16, -1.6), (.44, -1.4), (.66, -.6), (.82, 1.4), (1.02, 5.6), (1.16, 10.4), (1.40, 15.6), (1.52, 16.3), (1.7, 16)],
                  dict(neck=[(0, [-4, 0, 0]), (.17, [21, 0, 0]), (.28, [20, 0, 0]), (.56, [-8, 0, 0], 'out'), (.7, [-5, 0, 0]), (.98, [36, 0, 0]), (1.1, [33, 0, 0]), (1.44, [-15, 0, 0], 'out'), (1.7, [-12, 0, 0])],
                       neck2=[(0, [-1, 0, 0]), (.19, [9, 0, 0]), (.3, [9, 0, 0]), (.6, [-7, 0, 0], 'out'), (.72, [-5, 0, 0]), (1.02, [12, 0, 0]), (1.12, [11, 0, 0]), (1.49, [-6, 0, 0], 'out'), (1.7, [-4, 0, 0])],
                       head=[(0, [4, 0, 0]), (.21, [13, 0, 0]), (.32, [10, 0, 0]), (.63, [-15, 0, 0], 'out'), (.75, [-13, 0, 0]), (1.05, [-8, 0, 0]), (1.18, [-4, 0, 0]), (1.53, [19, 0, 0], 'out'), (1.7, [15, 0, 0])],
                       ears=[(0, [-10, 10]), (.12, [-38, -30], 'out'), (.4, [-34, -32]), (.62, [22, 30], 'out'), (1.1, [26, 12]), (1.46, [-32, 5], 'out'), (1.7, [-30, 20])],
                       roll=[(0, 0), (.26, -2.4), (.46, 0), (.64, 2.4), (.84, 0), (.95, -2), (1.1, 0), (1.26, 2.6), (1.46, 0), (1.7, 0)],
                       x=[(0, 0), (.26, -.7), (.64, .7), (.95, -.6), (1.26, .7), (1.5, 0)]),
                  ways, [[(0, [0, -1, .3]), (.9, [0, -.8, .8]), (1.12, [.1, -.3, 1], 'out'), (1.5, [0, -1, .4])],
                         [(0, [0, -1, .12]), (.9, [0, -1, .5]), (1.16, [.2, -.5, 1], 'out'), (1.55, [0, -1, .15])],
                         [(0, [0, -1, .02]), (.9, [0, -1, .2]), (1.2, [.2, -.9, .8], 'out'), (1.6, [0, -1, .02])]])


def step_down(rig):
    def down(start, spot, over=1.6):
        return [(.3, max(start + 3, 14.5), over, 38), (.62, spot + .8, -5.5, 18), (1, spot, -16, 0)]

    def on(a, spot, up, lift=2.4):
        return [(.5, (a + spot) / 2, up + lift, 30), (1, spot, up, 0)]
    ways = {
        'fr': [(.12, .50, down(9.8, 21)), (1.12, 1.38, on(21, 38.8, -16))],
        'fl': [(.36, .80, [(.2, 11.5, 2, 55), (.42, 16.6, -1.5, 70), (.7, 25.5, -9.5, 38), (1, 32, -16, 0)]), (1.42, 1.60, on(32, 38.8, -16, 1.6))],
        'bl': [(.20, .44, on(-8.9, 3, 0)), (.84, 1.09, down(3, 20.1, 3.2))],
        'br': [(.60, .82, on(-8.9, 8, 0)), (.93, 1.22, down(8, 20.1, 3.2))],
    }
    level = [(0, [-6, 0, 0]), (.22, [-14, 0, 0]), (.4, [-22, 0, 0]), (.52, [-37, 0, 0]), (.62, [-34, 0, 0]), (.86, [-28, 0, 0]), (1.05, [-14, 0, 0]), (1.16, [8, 0, 0]), (1.25, [17, 0, 0], 'out'), (1.5, [-10, 0, 0]), (1.65, [-7, 0, 0])]
    return a_step(rig, 'step_down_1000', 1.65, STEP_AHEAD['down'], -16,
                  [(0, 0), (.2, 2.4), (.38, 5.8), (.52, 10.2), (.7, 14.4), (.88, 17.8), (1.09, 22.4), (1.3, 26), (1.5, 28), (1.65, 29)],
                  [(0, 0), (.16, .5), (.3, -2.4), (.4, -6.6), (.51, -14.6), (.60, -17.2), (.74, -15.6), (.9, -16.4), (1.12, -15.2), (1.3, -16.3), (1.5, -15.9), (1.65, -16)],
                  [(0, 0), (.18, -1), (.36, -4), (.52, -4.6), (.7, -5.6), (.88, -7.2), (.99, -9.4), (1.12, -15.6), (1.21, -18.2), (1.36, -15.9), (1.5, -16.1), (1.65, -16)],
                  dict(neck=level,
                       neck2=[(0, [-2, 0, 0]), (.4, [-7, 0, 0]), (.54, [-13, 0, 0]), (.88, [-9, 0, 0]), (1.1, [-3, 0, 0]), (1.28, [11, 0, 0], 'out'), (1.52, [-5, 0, 0]), (1.65, [-3, 0, 0])],
                       head=[(0, [8, 0, 0]), (.22, [16, 0, 0]), (.42, [14, 0, 0]), (.56, [9, 0, 0]), (.7, [13, 0, 0]), (1.1, [14, 0, 0]), (1.31, [5, 0, 0], 'out'), (1.56, [16, 0, 0]), (1.65, [13, 0, 0])],
                       ears=[(0, [-10, 10]), (.16, [-34, -30], 'out'), (.44, [-30, -28]), (.54, [18, 26], 'out'), (.9, [-6, 24]), (1.15, [22, 18], 'out'), (1.45, [-28, 8]), (1.65, [-24, 18])],
                       lids=[(0, 0), (1.12, 0), (1.18, .7), (1.32, 0)],
                       roll=[(0, 0), (.32, 2.6), (.5, 3.2), (.7, -1.6), (.84, 0), (.97, -2.4), (1.1, 0), (1.18, 2.4), (1.4, 0)],
                       x=[(0, 0), (.32, .8), (.5, -.4), (.7, -.8), (.97, .6), (1.4, 0)]),
                  ways, [[(0, [0, -1, .3]), (.4, [0, -.9, .8]), (.6, [0, .1, 1], 'out'), (.9, [0, .45, 1]), (1.2, [.1, 1, 1], 'out'), (1.4, [0, .7, 1]), (1.6, [0, 0, 1])],
                         [(0, [0, -1, .12]), (.4, [0, -1, .5]), (.63, [0, -.2, 1], 'out'), (.9, [0, .4, 1]), (1.24, [.1, .9, 1], 'out'), (1.42, [0, .5, 1]), (1.62, [0, -.1, 1])],
                         [(0, [0, -1, .02]), (.4, [0, -1, .3]), (.66, [0, -.5, 1], 'out'), (.9, [0, .3, 1]), (1.28, [.1, .8, 1], 'out'), (1.44, [0, .3, 1]), (1.65, [0, -.3, 1])]])


# --- the calf's play: calf_play --------------------------------------------------------------------------------------------
# A burst of joy, all legs and no plan. It dares the world (a bow, dead still), goes off like a spring, comes down on the
# wrong foot, bucks, and stops with its legs in four directions. Did anyone see? It shakes it off and stands like a grown
# bull (the hunter's joke), with one hind leg still out and its tail still up (the prey's): both go home when it is sure
# nobody looks. The joke is the two dead stops round the rush, the second one longer (the weight's).

def calf_play(rig):
    long = 4.6
    k = {
        'front': [(0, 0), (.08, .8), (.30, -8.9, 'out'), (.38, -8.4), (.80, -8.6), (.92, -5), (.975, 0, 'in'), (1.21, 9.5, 'out'), (1.46, 0, 'in'), (1.54, -3.6, 'out'), (1.66, -1.6), (1.84, -1.4), (1.97, -8.8, 'in'),
                  (2.06, -7.2, 'out'), (2.5, -7.6), (3.16, -6.6), (3.42, -1), (3.66, -.8), (3.86, 1.1, 'out'), (4.3, .7), (long, 0)],
        'rear': [(0, 0), (.32, .9, 'out'), (.8, 1.1), (.93, -7.6), (.985, 0, 'in'), (1.21, 8.6, 'out'), (1.48, .4, 'in'), (1.53, -.4, 'out'), (1.72, 11.5, 'out'), (1.94, -6, 'in'), (2.02, -7.4, 'out'), (2.12, -6.4), (2.5, -6.6),
                 (3.16, -5.8), (3.42, -1.2), (3.86, -.8), (4.2, -.6), (4.42, .2), (long, 0)],
        'x': [(0, 0), (.95, 0), (1.21, -1), (1.5, 2.6, 'in'), (1.72, 1.5), (1.97, -.6), (3.2, -.6), (3.5, 0)],
        'z': [(0, 0), (.3, 2), (.8, 1.8), (.93, 1), (1.21, 0), (long, 0)],
        'yaw': [(0, 0), (.3, 4), (.9, 3), (1.21, 9), (1.48, 5), (1.72, 17, 'out'), (1.97, 8), (3.2, 7), (3.46, 0)],
        'roll': [(0, 0), (.3, 3), (.9, 2), (1.21, -7), (1.48, 9, 'in'), (1.72, -16, 'out'), (1.95, 5, 'in'), (2.08, 2), (2.6, 3), (3.2, 2), (3.4, 0)],
        'neck': [(0, [0, 0, 0]), (.12, [-8, 0, 0]), (.34, [-6, -6, 0], 'out'), (.82, [-8, -6, 0]), (.95, [16, 0, 0]), (1.1, [-12, 4, 0], 'out'), (1.3, [-10, -2, 0]), (1.52, [22, -10, 0], 'in'), (1.74, [12, 26, 0], 'out'), (1.99, [24, 4, 0], 'in'),
                 (2.12, [-14, 0, 0], 'out'), (2.52, [-14, 0, 0]), (2.68, [-14, -34, 0], 'out'), (3.1, [-13, -36, 0]), (3.26, [6, -6, 0]), (3.68, [8, 0, 0]), (3.88, [-20, 0, 0], 'out'), (4.35, [-18, 0, 0]), (long, [0, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.36, [-6, -5, 0], 'out'), (.83, [-6, -5, 0]), (.97, [5, 0, 0]), (1.13, [-5, 3, 0], 'out'), (1.54, [8, -6, 0], 'in'), (1.76, [6, 16, 0], 'out'), (2.02, [8, 0, 0], 'in'), (2.15, [-7, 0, 0], 'out'), (2.54, [-7, 0, 0]),
                  (2.70, [-4, -24, 0], 'out'), (3.1, [-4, -25, 0]), (3.28, [5, 0, 0]), (3.68, [4, 0, 0]), (3.92, [-7, 0, 0], 'out'), (4.35, [-6, 0, 0]), (long, [0, 0, 0])],
        'head': [(0, [0, 0, 0]), (.38, [-8, -4, -12], 'out'), (.83, [-9, -4, -13]), (.99, [-10, 0, 0]), (1.16, [12, 4, 8], 'out'), (1.56, [-14, -6, -10], 'in'), (1.78, [-10, 10, 20], 'out'), (2.05, [-20, 0, 4], 'in'), (2.18, [20, 0, -4], 'out'),
                 (2.56, [21, 0, -4]), (2.73, [9, -22, 0], 'out'), (3.1, [9, -23, -3]), (3.3, [2, 0, 0]), (3.68, [2, 0, 0]), (3.95, [25, 0, 0], 'out'), (4.35, [22, 0, 0]), (long, [0, 0, 0])],
        'jaw': [(0, 0), (1.42, 0), (1.52, 9, 'out'), (1.95, 6), (2.15, 0)],
        'lids': [(0, 0), (1.46, 0), (1.52, .8), (1.62, 0), (2.34, 0), (2.39, 1), (2.46, 0), (3.22, 0), (3.28, 1), (3.62, 1), (3.7, 0), (4.1, 0), (4.16, 1), (4.24, 0)],
        'ears': [(0, [-10, 15]), (.1, [-40, -40], 'out'), (.5, [-38, -40]), (.56, [25, -40], 'out'), (.7, [-36, -40], 'out'), (.9, [-30, -30]), (1.05, [40, 45], 'out'), (1.21, [10, 5]), (1.46, [-25, -30]), (1.6, [40, 44], 'out'), (1.78, [44, 12]),
                 (1.98, [-15, 30], 'in'), (2.12, [40, 46], 'out'), (2.4, [-8, 40]), (2.72, [-40, -38], 'out'), (3.1, [-38, -40]), (3.3, [30, 30]), (3.68, [30, 30]), (3.9, [-36, -34], 'out'), (4.12, [-34, -34]), (4.2, [-34, 35], 'out'), (long, [-10, 15])],
    }
    plans = {
        'fl': [STAND, (.08, .27, dict(dz=-8, out=3), 1.5), (.82, .93, dict(dz=-2, out=1), .8), (.975, 1.21, dict(dz=-4, lift=10.5, heel=15, out=1.5), 0, 'out'), (1.21, 1.46, dict(dz=-1, dx=1.5), 0, 'in'),
               (1.80, 1.95, dict(dz=-9, out=7), 2.5), (3.18, 3.36, dict(dz=-.5), 2), (4.25, 4.45, STAND, .5)],
        'fr': [STAND, (.13, .33, dict(dz=-5, out=4), 1.5), (.85, .95, dict(dz=-1, out=1), .8), (.99, 1.21, dict(dz=1, lift=11.5, heel=30, out=2), 0, 'out'), (1.21, 1.52, dict(dx=5.5, dz=-4), 0, 'in'),
               (1.83, 1.99, dict(dz=1, out=8.5), 2), (2.2, 2.46, dict(dz=1, out=12), 0), (3.30, 3.48, STAND, 2)],
        'bl': [STAND, (.82, .92, dict(dz=-2), .6), (.985, 1.21, dict(dz=4, lift=9.5, heel=30, out=1), 0, 'out'), (1.21, 1.48, dict(dz=2, out=1), 0, 'in'), (1.53, 1.71, dict(dx=7, dz=14, lift=19, heel=75), 1, 'out'),
               (1.71, 1.94, dict(dz=8, out=7, heel=22), 0, 'in'), (4.18, 4.42, STAND, .8)],
        'br': [STAND, (.84, .94, dict(dz=-1), .6), (.98, 1.21, dict(dz=-2, lift=9.5, heel=20, out=2), 0, 'out'), (1.21, 1.45, dict(dz=1, out=1), 0, 'in'), (1.55, 1.74, dict(dx=6, dz=11, lift=14, heel=88), 1, 'out'),
               (1.74, 1.91, dict(dz=-7, out=6), 0, 'in'), (3.40, 3.58, STAND, 1.6)],
    }

    def frame(t):
        v = {n: key(t, q) for n, q in k.items()}
        shake = math.sin(math.pi * max(0.0, min(1.0, (t - 3.26) / .46)))                     # the shake runs from the ears back
        wob = math.sin((t - 3.26) * 2 * math.pi * 6.5)
        late = math.sin((t - 3.32) * 2 * math.pi * 6.5)
        v['head'][2] += 30 * shake * wob
        v['neck2'][2] += 7 * shake * late
        v['roll'] += -4.5 * shake * late
        v['ears'] = [v['ears'][0] + 34 * shake * wob, v['ears'][1] - 34 * shake * wob]
        still = 1.0 if .38 < t < .8 or 2.15 < t < 3.1 else 0.0
        v['front'] += .22 * still * math.sin(t * 2 * math.pi * 2.3)                          # out of breath already
        p = rig.pose(rig.trunk(v['front'], v['rear'], v['x'], v['z'], v['yaw'], v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'], v['ears'],
                     droop=(20 * shake * late, -20 * shake * late))
        up = key(t, [(0, 0), (.1, 0), (.32, 1, 'out'), (4.12, .96), (4.36, 0, 'in')])
        side = key(t, [(0, 0), (.4, .1), (1.2, 0), (1.72, -.7, 'out'), (2.0, 0), (3.2, 0), (4.0, 0)]) + (.10 * math.sin(t * 2 * math.pi * 3.2) if t < 3.2 else 0.0) * up + .5 * shake * late
        rig.tail_way(p, (side, -1 + 2.2 * up, .3 + .25 * up), (side, -1 + 2.2 * up, .12 + .3 * up), (side, -1 + 2.0 * up, .02 + .35 * up))
        return feet(rig, p, t, plans)

    return bake(rig, long, frame, name='calf_play', tail=dict(hold=17.0, drag=9.0, high=.97))


MAKERS = {'step_up_1000': ('gemsbok', step_up), 'step_down_1000': ('gemsbok', step_down), 'calf_play': ('gemsbok_baby', calf_play),
          'mood_alert': ('gemsbok', mood_alert), 'snort_alarm': ('gemsbok', snort_alarm), 'stumble': ('gemsbok', stumble),
          'held_sink': ('gemsbok', held_sink), 'held_down': ('gemsbok', held_down), 'death_down': ('gemsbok', death_down),
          'calf_held_sink': ('gemsbok_baby', calf_held_sink), 'calf_held_down': ('gemsbok_baby', calf_held_down),
          'calf_death_down': ('gemsbok_baby', calf_death_down)}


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
