"""Packs the driver ants for their website: Blockbench/Driver-ant-films/site/ants.json, a list with one thing a line
(models, coats, clips, scenes). The page itself is site/index.html.   python tools/driver_ants_site.py

A clip is baked: for each frame every bone's matrix (three columns and the place, as coat_film draws them). The walk is a rough
first one, for the page; the real one is made in batch 1.
"""
import base64
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import driver_ants_road as road  # noqa: E402

OUT = da.cf.ROOT / 'Blockbench/Driver-ant-films/site/ants.json'
FACES = ('west', 'east', 'north', 'south', 'up', 'down')


def r(v, n=3):
    v = round(v, n)
    return int(v) if v == int(v) else v


def model(name):
    a = da.Body(name, size=1.0)
    d = a.data()
    bones = [[*[[*[r(v) for c in q['c'] for v in c], *[r(v, 2) for f in FACES for v in q['uv'].get(f, (0, 0, 0, 0))]] for q in b['cubes']]]
             for b in d['bones']]
    return {'kind': 'model', 'name': name, 'tw': a.tw, 'th': a.th, 'png': d['png'], 'size': da.SIZE.get(name, 1.0), 'bones': bones}


def coat(name):
    return {'kind': 'coat', 'name': name, 'png': 'data:image/png;base64,' + base64.b64encode(da.Body(name).png).decode()}


def flat(actor, pose):
    out = []
    for m in actor.matrices(pose):
        out += [r(v) for v in m[:9]] + [r(v, 2) for v in m[9:]]
    return out


def clip(actor, name, seconds, frames, speed=0.0):
    return {'kind': 'clip', 'name': f'{actor.name}/{name}', 'seconds': seconds, 'speed': r(speed), 'frames': [flat(actor, p) for p in frames]}


def ant_clips(name):
    a = da.Ant(name)
    s = lambda t, k=1, off=0.0: math.sin(2 * math.pi * (k * t + off))  # noqa: E731
    reach, lift, sec, up = {'small': (3.4, 1.0, .42, .1), 'medium': (3.8, 1.3, .6, .2), 'soldier': (4.2, 1.7, .95, .5), 'queen': (2.0, .7, 1.5, .2)}[name]
    heavy = {'small': .5, 'medium': .8, 'soldier': 1.6, 'queen': .7}[name]
    n = 20
    walk = [a.pose(up=up + .12 * s(t, 2), yaw=1.2 * s(t), roll=1.0 * s(t, 1, .25), head=(1.2 * heavy * s(t, 2, -.15), -1.8 * heavy * s(t, 1, -.12), 0),
                   waist=(0, -2 * s(t, 1, -.1), 0), belly=(1.5 * s(t, 2, -.2), -3 * s(t, 1, -.2), 0),
                   feelers=((6 + 12 * s(t), 12 + 8 * s(t, 1, .3)), (6 - 12 * s(t), 12 + 8 * s(t, 1, .8))), feet=road.step(t, reach, lift)) for t in (i / n for i in range(n))]
    if a.missed:
        print(name, 'walk cannot reach', a.missed)
    out = [clip(a, 'walk', sec, walk, reach * a.size / (.55 * sec))]
    n = 28
    out.append(clip(a, 'stand', 4.2, [a.pose(up=.06 * s(t, 2), head=(1.5 * s(t, 1, .1), 3 * s(t), 0), belly=(2 * s(t, 2), 0, 0),
                                             feelers=((8 * s(t, 2) + 5 * s(t, 3), 14 + 9 * s(t)), (9 * s(t, 3, .2), 12 + 10 * s(t, 2, .4)))) for t in (i / n for i in range(n))]))
    if name != 'queen':
        n = 16
        out.append(clip(a, 'guard', 3.0, [a.pose(pitch=20, up=1.1 + .05 * s(t), chest=(7 + .6 * s(t), 0, 0), head=(4, 1.5 * s(t), 0), jaws=(38 if name != 'small' else 30) + 2 * s(t, 1, .3),
                                                 waist=(-14, 0, 0), belly=(10 + 2 * s(t, 2), 0, 0), feelers=((26 + 4 * s(t, 2), 22), (26 + 4 * s(t, 2, .3), 22)),
                                                 feet={'l1': (.6, 3.3, .6), 'r1': (-.6, 2.6, 1.2)}) for t in (i / n for i in range(n))]))
    return out


def grub_clip(name):
    g = da.Grub(name, size=1.0)
    s = lambda t, k=1, off=0.0: math.sin(2 * math.pi * (k * t + off))  # noqa: E731
    n = 24
    return clip(g, 'stand', 3.6, [g.pose(curl=5 + 6 * s(t), sway=16 * s(t, 1, .2), head=(-5 * s(t, 2), 8 * s(t, 1, .1), 0)) for t in (i / n for i in range(n))])


def scene(name, title, words):
    _, view, at, near, _ = getattr(road, name)()
    walk = road.moments_of(name)
    by = next(walk)
    out = {'kind': 'scene', 'name': name, 'title': title, 'words': words, 'look': [r(v) for v in at], 'near': near, 'cast': [[a.label, a.name] for a in by.values()], 'moments': []}
    for _, line, poses, who in walk:
        out['moments'].append({'line': line, 'at': {k: flat(by[k], poses[k]) for k in who}})
    return out


def main():
    things = [model(n) for n in ('small', 'medium', 'soldier', 'queen', 'egg', 'grub_hatchling', 'grub', 'grub_mature', 'pupa_small', 'pupa_medium', 'pupa_soldier')]
    for c in ('small', 'medium', 'soldier'):            # the pale young ones wear the grown ones' shape: only the coat differs
        a, b = da.Body(c, size=1.0), da.Body('callow_' + c, size=1.0)
        qa, qb = (sorted(json.dumps(q) for bone in x.data()['bones'] for q in bone['cubes']) for x in (a, b))
        print(c, 'pale one has the same shape:', qa == qb)
        things.append(coat('callow_' + c))
    things += [coat('pupa_soldier_' + c) for c in ('amber', 'copper', 'chestnut')]
    for n in ('small', 'medium', 'soldier', 'queen'):
        things += ant_clips(n)
    things += [grub_clip(n) for n in ('grub_hatchling', 'grub', 'grub_mature')]
    things.append(scene('hurry', 'Always in a hurry', 'Small, medium and soldier share one trail. The little one takes the short cut.'))
    things.append(scene('guard', 'On guard', 'A soldier feels something in the ground and rears up. Then somebody bumps into her.'))
    things.append(scene('baby', 'Baby on board', 'The grub is too big for one worker. Luckily she has sisters.'))
    OUT.write_text('[\n' + ',\n'.join(json.dumps(t, separators=(',', ':')) for t in things) + '\n]\n', encoding='utf-8', newline='\n')
    print(OUT.stat().st_size // 1024, 'KB', len(things), 'things')


if __name__ == '__main__':
    main()
