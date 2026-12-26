"""The clips two bugs need when driver ants have them (docs/plans/driver-ants-behaviour.md, step 5).

    python tools/driver_prey_clips.py          writes them into the bugs' own clip files; every other clip is left as it is

  savanna_locust      struggle (loop): held by its legs, it shoves with one hind leg, then the other. kick: both hind legs straight back.
  rhinoceros_beetle   tuck_in, tuck_hold (loop), tuck_out: down on its rim, legs flat between belly and ground, feelers under its chin; and
                      up again in the order real ones wake: feelers, head, legs. (The folded pose is the film's, fight_rhino_beetle.)

A leg in an ant's jaws is drawn to those jaws in the game whatever these say (client/HeldLegs).
"""
import json
import math
from pathlib import Path

from model_parts import animations, clip, dump_json, euler, mat_mul, mat_vec, rot, transpose, vadd, vsub
from prey_batch1_anims import LEG_KEYS, SixLegRig, _unwrap_clip_rotations, _wrap_near

ASSETS = Path(__file__).resolve().parent.parent / 'savanna/src/main/resources/assets/antcolonies'


def rig_of(name):
    return SixLegRig(json.loads((ASSETS / f'geo/entity/{name}.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]['bones'])


def on_idle(name, rig, pose):
    """On top of how it stands calm: in its model's own rest pose its wings are open, and its idle folds them. (Its legs are set whole.)"""
    if not hasattr(rig, 'calm'):
        idle = json.loads((ASSETS / f'animations/entity/{name}.animation.json').read_text(encoding='utf-8'))['animations']['idle']['bones']
        rig.calm = {b: {c: v['0'] for c, v in ch.items()} for b, ch in idle.items() if not b.startswith('leg_')}
    for b, channels in rig.calm.items():
        for c, v in channels.items():
            if b in pose or any(v):
                had = pose.setdefault(b, {}).get(c, [0.0, 0.0, 0.0])
                pose[b][c] = [x + y for x, y in zip(v, had)]
    return pose


def step(a, b, x):
    x = max(0.0, min(1.0, (x - a) / (b - a)))
    return x * x * (3 - 2 * x)


# --- the locust ------------------------------------------------------------------------------------------------------
def struggle(rig, t, length):
    ph = 2 * math.pi * t / length

    def shove(at):
        d = (t / length - at) % 1.0
        return step(0, .09, d) * (1 - step(.15, .38, d))
    left, right = shove(.08), shove(.58)
    both, side = left + right, left - right
    p = rig.empty_pose()
    p['body'] = {'position': [.8 * side, .9 * both, -1.5 * both], 'rotation': [-4.5 * both, 8 * side, 7 * side]}
    p['head']['rotation'] = [-5 * both, -7 * side, 0]
    p['abdomen_1']['rotation'] = [2 * both, -5 * side, 0]
    p['abdomen_2']['rotation'] = [2.5 * both, -6 * side, 0]
    p['abdomen_3']['rotation'] = [3 * both, -6 * side, 0]
    for s, n in ((1, 'l'), (-1, 'r')):
        p[f'antenna_{n}']['rotation'] = [-9 * both + 3 * math.sin(ph), s * 7 * math.sin(ph + s * .7), 0]
        p[f'antenna_{n}_tip']['rotation'] = [6 * math.sin(ph - .8), s * 6 * math.sin(ph - .6), 0]
    for i, k in enumerate(('l1', 'r2', 'r1', 'l2')):
        w = max(0.0, math.sin(ph + i * math.pi / 2))
        rig.set_leg_fk(p, k, 5 * math.sin(ph + i * 1.7), 12 * w, -8 * w, -4 * w, body_comp=True)
    for k, a in (('l3', left), ('r3', right)):
        rig.set_leg_fk(p, k, -4 * a, -10 * a, 26 * a, 8 * a, body_comp=True)
    return p


def kick(rig, t):
    """Down on its front, both hind legs drawn up, out straight behind it, and back under it."""
    draw = step(0, .12, t) * (1 - step(.12, .20, t))
    out = step(.12, .20, t) * (1 - step(.26, .55, t))
    p = rig.empty_pose()
    p['body'] = {'position': [0, -.5 * draw + .5 * out, .7 * draw - 1.5 * out], 'rotation': [2 * draw - 6 * out, 0, 0]}
    p['head']['rotation'] = [5 * out - 2 * draw, 0, 0]
    for s, n in ((1, 'l'), (-1, 'r')):
        p[f'antenna_{n}']['rotation'] = [-10 * out, s * 5 * out, 0]
    rig.pin_all_legs(p)
    for k in ('l3', 'r3'):
        if draw + out > 0:
            stand = {b: list(p[b]['rotation']) for b in rig.legs[k]['names']}
            rig.set_leg_fk(p, k, -5 * out, 12 * draw - 34 * out, -12 * draw + 78 * out, 34 * out, body_comp=True)
            a = min(1.0, (draw + out) * 1.0)
            for b in rig.legs[k]['names']:
                p[b]['rotation'] = [u + (v - u) * a for u, v in zip(stand[b], p[b]['rotation'])]
    return p


# --- the beetle ------------------------------------------------------------------------------------------------------
SIT = -5.25
# folded legs: which way thigh, shin and toes point (to its side, up, forward)
FOLD = {'1': ((.15, -.33, .90), (-.46, .0, -.89), (-.28, 0, -.96)), '2': ((.04, -.35, .90), (-.155, 0, -.99), (-.1, 0, -.99)),
        '3': ((-.03, -.27, -.92), (-.44, 0, .90), (-.2, 0, .98))}


def unit(v):
    n = math.sqrt(sum(x * x for x in v))
    return [x / n for x in v]


def cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def about(axis, a):
    x, y, z = axis
    c, s, k = math.cos(a), math.sin(a), 1 - math.cos(a)
    return [[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s],
            [z * x * k - y * s, z * y * k + x * s, c + z * z * k]]


def between(a, b, k):
    d = mat_mul(b, transpose(a))
    ax = [d[2][1] - d[1][2], d[0][2] - d[2][0], d[1][0] - d[0][1]]
    n = math.sqrt(sum(x * x for x in ax))
    return mat_mul(about([v / n for v in ax], math.atan2(n / 2, (d[0][0] + d[1][1] + d[2][2] - 1) / 2) * k), a) if n > 1e-6 else b


def lies(along, s, flat):
    """A leg part (it lies along its own x, out to its side) that points that way, its up side up."""
    x = [s * v for v in unit(along)]
    z = unit(cross(x, flat))
    y = cross(z, x)
    return [[x[i], y[i], z[i]] for i in range(3)]


def tucked(rig, legs, feelers, head, sit):
    """How far each is away (1) or out (0): legs a number or {leg: number}, feelers (left, right)."""
    p = rig.empty_pose()
    p['body']['position'] = [0, SIT * sit, 0]
    p['pronotum']['rotation'] = [3 * head, 0, 0]
    p['head']['rotation'] = [5 * head, 0, 0]
    for s, n, a in ((1, 'l', feelers[0]), (-1, 'r', feelers[1])):
        p[f'antenna_{n}1']['rotation'] = [-14 * a - 35 * sit * (1 - a) - 60 * sit * a * (1 - a), s * 118 * a, s * 24 * a]
        p[f'antenna_{n}2']['rotation'] = [0, s * 20 * a, 0]
    rig.pin_all_legs(p)
    for k in LEG_KEYS:
        a = legs[k] if isinstance(legs, dict) else legs
        if a <= 0:
            continue
        leg, s = rig.legs[k], rig.legs[k]['s']
        rest = leg['rest']
        turns = [euler([u + v for u, v in zip(rest[i], p[b]['rotation'])]) for i, b in enumerate(leg['names'])]
        way = [[s * f[0], f[1], -f[2]] for f in FOLD[k[1]]]
        w = [lies(v, s, (0, 1, 0)) for v in way]
        fold = [w[0], mat_mul(transpose(w[0]), w[1]), mat_mul(transpose(w[1]), w[2])]
        turns = [between(u, v, a) if a < 1 else v for u, v in zip(turns, fold)]
        hip = vadd(vadd(rig.body_piv, p['body']['position']), leg['hip_rel'])
        for _ in range(20):                        # on its way in no part of it goes through the ground
            at, m, low, far = hip, None, 9.0, 0.0
            for i in range(3):
                m = turns[0] if m is None else mat_mul(m, turns[i])
                at = vadd(at, mat_vec(m, [s * leg['L'][i], 0, 0]))
                over = at[1] - (1.45, 1.15, .75)[i]
                if over < low:
                    low, far, to = over, math.hypot(at[0] - hip[0], at[2] - hip[2]), at
            if low > -.01:
                break
            d = unit([to[0] - hip[0], 0, to[2] - hip[2]])
            turns[0] = mat_mul(about([-d[2], 0, d[0]], min(.2, -1.05 * low / max(far, 1.5))), turns[0])
        for i, b in enumerate(leg['names']):
            r = rot(turns[i])
            p[b]['rotation'] = [_wrap_near(r[j], rest[i][j]) - rest[i][j] for j in range(3)]
    return p


def tuck_in(rig, t):
    """All at once: feelers and head first, and it drops as its legs go in."""
    a = step(.10, .50, t)
    legs = {k: step(.012 * i, .42 + .012 * i, t) for i, k in enumerate(LEG_KEYS)}
    f = step(0, .14, t)
    return tucked(rig, legs, (f, f), step(0, .2, t), a * 1.0)


def tuck_hold(rig, t, length):
    return tucked(rig, 1.0, (1.0, 1.0), 1.0, 1.0)


def tuck_out(rig, t):
    """One feeler, the other, its head; it waits; then its legs come out and it gets up."""
    legs = {k: 1 - step(1.0 + .03 * i, 1.75 + .03 * i, t) for i, k in enumerate(('l1', 'r2', 'r1', 'l3', 'l2', 'r3'))}
    feel = .12 * math.sin(max(0.0, t - .5) * 14) * step(.5, .6, t) * (1 - step(.95, 1.15, t))
    p = tucked(rig, legs, (1 - step(.05, .35, t), 1 - step(.25, .55, t)), 1 - step(.50, .85, t), 1 - step(1.0, 1.8, t))
    for s, n in ((1, 'l'), (-1, 'r')):
        p[f'antenna_{n}1']['rotation'][0] += 60 * feel * s
    p['head']['rotation'][1] += 5 * math.sin(math.pi * step(.65, 1.15, t)) * math.sin(math.pi * 2 * step(.65, 1.15, t))
    return p


def follow(before, after):
    """The second clip's angles counted on from where the first one ends (never a whole turn apart from it)."""
    _unwrap_clip_rotations(before)
    for b, channels in after['bones'].items():
        keys, last = channels.get('rotation'), before['bones'].get(b, {}).get('rotation')
        if keys and last:
            end, first = last[max(last, key=float)], min(keys, key=float)
            keys[first] = [round(_wrap_near(v, w), 3) for v, w in zip(keys[first], end)]
    _unwrap_clip_rotations(after)


def write(name, clips):
    path = ASSETS / f'animations/entity/{name}.animation.json'
    now = json.loads(path.read_text(encoding='utf-8'))['animations']
    for n, c in clips.items():
        _unwrap_clip_rotations(c)
        now[n] = c
    dump_json(path, animations(now))
    print(name, ', '.join(f'{n} {c["animation_length"]} s' for n, c in clips.items()))


if __name__ == '__main__':
    locust, beetle = rig_of('savanna_locust'), rig_of('rhinoceros_beetle')
    write('savanna_locust', {'struggle': clip(1.1, lambda t: on_idle('savanna_locust', locust, struggle(locust, t, 1.1)), 33), 'kick': clip(.55, lambda t: on_idle('savanna_locust', locust, kick(locust, t)), 33, 'hold')})
    down = clip(.55, lambda t: on_idle('rhinoceros_beetle', beetle, tuck_in(beetle, t)), 33, 'hold')
    sits = clip(2.0, lambda t: on_idle('rhinoceros_beetle', beetle, tuck_hold(beetle, t, 2.0)), 2)
    up = clip(2.0, lambda t: on_idle('rhinoceros_beetle', beetle, tuck_out(beetle, t)), 60, 'hold')
    follow(down, sits)
    follow(sits, up)
    write('rhinoceros_beetle', {'tuck_in': down, 'tuck_hold': sits, 'tuck_out': up})
