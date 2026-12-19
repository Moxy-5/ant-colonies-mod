"""The steppe's plants as the game draws them, for the page "Sculpt the highland": reads the game's own block models and
pictures and writes plants.json beside this file (one picture sheet, and each plant's faces as corners and picture spots).

    python tools/drylands/highland/plants.py
"""
import base64
import io
import json
import math
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
ASSETS = HERE.parents[2] / 'savanna/src/main/resources/assets/antcolonies'
PLANTS = (['dry_grass_dry', 'dry_grass_dry_1', 'dry_grass_dry_2', 'dry_grass_green_1', 'dry_grass_green_2']
          + [f'savanna_aloe_flowering_f{i}' for i in (0, 2, 4)] + [f'sansevieria_grown_f{i}' for i in (0, 2, 4)]
          + ['kopje_berry_shrub_fruiting', 'kopje_berry_shrub_leafy', 'resurrection_bush_dry', 'kopje_rain_lily_blooming',
             'silver_bushman_grass_short_0', 'silver_bushman_grass_tall_0', 'silver_bushman_grass_tall_1'])
CORNERS = {  # each face's corners from its picture's top left, round to its bottom left, seen from outside
    'up': lambda a, b: [(a[0], b[1], a[2]), (b[0], b[1], a[2]), (b[0], b[1], b[2]), (a[0], b[1], b[2])],
    'down': lambda a, b: [(a[0], a[1], b[2]), (b[0], a[1], b[2]), (b[0], a[1], a[2]), (a[0], a[1], a[2])],
    'north': lambda a, b: [(b[0], b[1], a[2]), (a[0], b[1], a[2]), (a[0], a[1], a[2]), (b[0], a[1], a[2])],
    'south': lambda a, b: [(a[0], b[1], b[2]), (b[0], b[1], b[2]), (b[0], a[1], b[2]), (a[0], a[1], b[2])],
    'west': lambda a, b: [(a[0], b[1], a[2]), (a[0], b[1], b[2]), (a[0], a[1], b[2]), (a[0], a[1], a[2])],
    'east': lambda a, b: [(b[0], b[1], b[2]), (b[0], b[1], a[2]), (b[0], a[1], a[2]), (b[0], a[1], b[2])]}
WHOLE = {'up': lambda a, b: [a[0], a[2], b[0], b[2]], 'down': lambda a, b: [a[0], 16 - b[2], b[0], 16 - a[2]],
         'north': lambda a, b: [16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]], 'south': lambda a, b: [a[0], 16 - b[1], b[0], 16 - a[1]],
         'west': lambda a, b: [a[2], 16 - b[1], b[2], 16 - a[1]], 'east': lambda a, b: [16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]]}
sheet = {}


def load(name):
    model = json.loads((ASSETS / f'models/block/{name}.json').read_text(encoding='utf8'))
    parent = model.get('parent', '')
    if parent.startswith('antcolonies:block/'):
        up = load(parent.split('/', 1)[1])
        textures = {**up.get('textures', {}), **model.get('textures', {})}
        model = {**up, **{k: v for k, v in model.items() if k != 'parent'}, 'textures': textures}
    elif parent in ('minecraft:block/cross', 'minecraft:block/tinted_cross'):
        model['elements'] = [{'from': [0.8, 0, 8], 'to': [15.2, 16, 8], 'faces': {'north': {'texture': '#cross', 'uv': [0, 0, 16, 16]}},
                              'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': a, 'rescale': True}} for a in (45, -45)]
    return model


def spot(textures, key):
    while key.startswith('#'):
        key = textures[key[1:]]
    return sheet.setdefault(key.split('block/', 1)[1], len(sheet))


def turned(p, r):
    if not r or not r.get('angle'):
        return p
    o, t = r['origin'], math.radians(r['angle'])
    v = [p[i] - o[i] for i in range(3)]
    i, j = {'x': (1, 2), 'y': (2, 0), 'z': (0, 1)}[r['axis']]
    v[i], v[j] = v[i] * math.cos(t) - v[j] * math.sin(t), v[i] * math.sin(t) + v[j] * math.cos(t)
    if r.get('rescale'):
        for k in (i, j):
            v[k] /= math.cos(t)
    return [v[i] + o[i] for i in range(3)]


def faces(model, out):
    for child in model.get('children', {}).values():
        if 'parent' in child and child['parent'].startswith('antcolonies:block/'):
            child = {**load(child['parent'].split('/', 1)[1]), **{k: v for k, v in child.items() if k != 'parent'}}
        faces({**child, 'textures': {**model.get('textures', {}), **child.get('textures', {})}}, out)
    for e in model.get('elements', []):
        a, b, seen = e['from'], e['to'], set()
        for way, face in e['faces'].items():
            flat = tuple(i for i in range(3) if abs(a[i] - b[i]) < 0.02)
            if flat and flat in seen:
                continue  # a card is drawn once, from both sides
            seen.add(flat)
            u = face.get('uv') or WHOLE[way](a, b)
            tile = spot(model['textures'], face['texture'])
            uv = [(u[0], u[1]), (u[2], u[1]), (u[2], u[3]), (u[0], u[3])]
            for _ in range(face.get('rotation', 0) // 90):
                uv = uv[-1:] + uv[:-1]
            out.append([tile] + [round(n, 2) for c, t in zip(CORNERS[way](a, b), uv) for n in (*turned(list(c), e.get('rotation')), *t)])
    return out


def pack(names, out, painted=None):
    """The plants' faces and their picture sheet into one file; painted: pictures of no file of the game's, by name."""
    sheet.clear()
    plants = {name: faces(load(name), []) for name in names}
    for name in painted or {}:  # (a star of cards, as the silver grass stands)
        star = load('silver_bushman_grass_star')
        star['textures'] = {k: 'antcolonies:block/' + name for k in star.get('textures', {'cross': 0})} | {'cross': 'antcolonies:block/' + name}
        plants[name] = faces(star, [])
    side = math.ceil(math.sqrt(len(sheet)))
    picture = Image.new('RGBA', (side * 16, side * 16))
    for name, at in sheet.items():
        im = (painted or {}).get(name) or Image.open(ASSETS / f'textures/block/{name}.png').convert('RGBA')
        picture.paste(im.crop((0, 0, im.width, im.width)).resize((16, 16), 0), (at % side * 16, at // side * 16))
    raw = io.BytesIO()
    picture.save(raw, 'PNG')
    out.write_text(json.dumps({'side': side, 'png': 'data:image/png;base64,' + base64.b64encode(raw.getvalue()).decode(), 'plants': plants}, separators=(',', ':')), encoding='utf8')
    print(len(sheet), 'pictures;', ', '.join(f'{k} {len(v)}' for k, v in plants.items()), ';', out.stat().st_size // 1024, 'KB')


if __name__ == '__main__':
    pack(PLANTS, HERE / 'plants.json')
