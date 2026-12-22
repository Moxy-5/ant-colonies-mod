"""The gemsbok's trunk in three parts (2026-12-22): the shoulders and the rump get a joint each, so its body can bend.

Neon's bull, cow and calf come with one stiff trunk bone, though its boxes are already shoulder, barrel and rump. This only
hands boxes, legs, neck and tail over to two new bones, "chest" and "hips" (children of "body", which keeps the barrel).
No box moves and no paint changes, and a clip that does not turn the new bones plays exactly as before.

    python tools/gemsbok_trunk.py           splits the three models (one that is split already is left alone)

Run it again if Neon exports the model anew.
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mod_paths  # noqa: E402

MODELS = ('gemsbok', 'gemsbok_female', 'gemsbok_baby')
SEAM = {'chest': (0.948, -4.2 / 19.4), 'hips': (0.948, 4.3 / 19.4)}      # each joint's y and z, as shares of the trunk's own height
PARTS = {'chest': ((0, 1, 2), ('neck_base', 'fl_upper', 'fr_upper')), 'hips': ((6, 7, 8, 9), ('bl_thigh', 'br_thigh', 'tail_base'))}


def split(data):
    bones = data['minecraft:geometry'][0]['bones']
    by = {b['name']: b for b in bones}
    if 'hips' in by:
        return False
    body = by['body']
    if len(body['cubes']) != 10:
        raise SystemExit('the trunk has not the ten boxes this knows: look at it again')
    high = body['pivot'][1]
    new = []
    for name, (cubes, kids) in PARTS.items():
        y, z = SEAM[name]
        new.append({'name': name, 'pivot': [0.0, round(y * high, 3), round(z * high, 3)], 'parent': 'body',
                    'cubes': [body['cubes'][i] for i in cubes]})
        for k in kids:
            by[k]['parent'] = name
    given = {i for cubes, _ in PARTS.values() for i in cubes}
    body['cubes'] = [c for i, c in enumerate(body['cubes']) if i not in given]
    at = bones.index(body) + 1
    bones[at:at] = new
    return True


def main():
    for m in MODELS:
        path = os.path.join(mod_paths.assets('savanna'), 'geo', 'entity', f'{m}.geo.json')
        with open(path, encoding='utf-8') as f:
            data = json.load(f)
        done = split(data)
        if done:
            with open(path, 'w', encoding='utf-8', newline='\n') as f:
                f.write(json.dumps(data, indent=1, separators=(',', ': ')) + '\n')
        print(m, 'split' if done else 'was split already')


if __name__ == '__main__':
    main()
