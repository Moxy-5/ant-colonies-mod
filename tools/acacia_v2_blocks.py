"""The block files of Neon's new acacias (V2, the remake's step 4, 2026-12-01): writes the blockstates and block models
the game's new acacia blocks need (registry/AcaciaBlocks), from Neon's V2 textures. Neon's own files (the root steps,
the wisps) are used as they are; the rim's blockstate is written here, since the rim block has a tone property its ""
variant would not match, and its model (Neon's box and UVs) with a back side on each face.

Leaves have two sides, as Neon's viewer draws them (its cut-out pass has no face culling, 2026-12-01): through a gap in
a leaf's near side the inside of its far side shows, which makes the crown as thick as the viewer's. Each leaf face
gets a flat face on the same plane turned inward, the same texture pixel at the same spot (u flipped on a side, v on
the top and bottom), hidden with the outer face (the same cullface).

Usage: python tools/acacia_v2_blocks.py          (writes the files)
       python tools/acacia_v2_blocks.py --check  (says which are missing or different, writes nothing)

Tiles (the page's numbers, tree/acacia/AcaciaTiles) to textures, as Neon's exporter paints them:
  umbrella 0 bark_live_0, 1 bark_live_2, 2 twig_bark, 3 bark_rib, 4 bark_ancient_grey; camel 5 to 9 the same;
  10 acacia_dead_silver, 11 acacia_dead_peel.
"""
import json
import os
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies')
NS = 'antcolonies:block/'

BARKS = ['live_0', 'live_2', 'rib', 'ancient', 'dead_silver', 'dead_peel']
TONES = ['top', 'mid', 'shade']
LEAVES = ['none', 'top', 'mid', 'shade', 'rim']


def bark_texture(kind, bark):
    return NS + {
        'live_0': f'{kind}_bark_live_0', 'live_2': f'{kind}_bark_live_2', 'rib': f'{kind}_bark_rib',
        'ancient': f'{kind}_bark_ancient_grey', 'dead_silver': 'acacia_dead_silver', 'dead_peel': 'acacia_dead_peel',
    }[bark]


# Each side: its outward face's name, the inward face's name, the flat plane's box (from, to) for a box y0..16.
SIDES = {
    'west': ('east', lambda y0: ([0, y0, 0], [0, 16, 16])),
    'east': ('west', lambda y0: ([16, y0, 0], [16, 16, 16])),
    'north': ('south', lambda y0: ([0, y0, 0], [16, 16, 0])),
    'south': ('north', lambda y0: ([0, y0, 16], [16, 16, 16])),
    'down': ('up', lambda y0: ([0, y0, 0], [16, y0, 16])),
    'up': ('down', lambda y0: ([0, 16, 0], [16, 16, 16])),
}


def two_sided_leaf(texture, y0=0, side_uv=None, culled=('west', 'east', 'north', 'south', 'down', 'up')):
    """A leaf box from y0 to 16, each face drawn both ways (the inward face's UV mirrored so each pixel stays put)."""
    outer = {}
    for side in SIDES:
        uv = [0, 0, 16, 16] if side in ('up', 'down') or side_uv is None else side_uv
        face = {'texture': '#all', 'uv': uv}
        if side in culled:
            face['cullface'] = side
        outer[side] = face
    elements = [{'from': [0, y0, 0], 'to': [16, 16, 16], 'faces': outer}]
    for side, (inward, plane) in SIDES.items():
        u0, v0, u1, v1 = outer[side]['uv']
        uv = [u0, v1, u1, v0] if side in ('up', 'down') else [u1, v0, u0, v1]
        face = {'texture': '#all', 'uv': uv}
        if side in culled:
            face['cullface'] = side
        frm, to = plane(y0)
        elements.append({'from': frm, 'to': to, 'faces': {inward: face}})
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout_mipped', 'ambientocclusion': False,
            'textures': {'particle': texture, 'all': texture}, 'elements': elements}


def files():
    out = {}
    for kind, first in (('umbrella_thorn', 0), ('camel_thorn', 5)):
        out[f'blockstates/{kind}_trunk.json'] = {'variants': {f'bark={b}': {'model': f'{NS}{kind}_trunk_{b}'} for b in BARKS}}
        for b in BARKS:
            out[f'models/block/{kind}_trunk_{b}.json'] = {'parent': 'minecraft:block/cube_all', 'textures': {'all': bark_texture(kind, b)}}
        out[f'blockstates/{kind}_canopy.json'] = {'variants': {f'tone={t}': {'model': f'{NS}{kind}_canopy_{t}'} for t in TONES}}
        for t in TONES:
            out[f'models/block/{kind}_canopy_{t}.json'] = two_sided_leaf(f'{NS}{kind}_leaves_{t}')
        out[f'blockstates/{kind}_limb.json'] = {'variants': {f'leaf={l}': {'model': f'{NS}{kind}_limb'} for l in LEAVES}}
        textures = {'particle': f'{NS}{kind}_bark_live_0'}
        for i, name in enumerate(['live_0', 'live_2', None, 'rib', 'ancient']):
            textures[f'tile_{first + i}'] = NS + f'{kind}_twig_bark' if name is None else bark_texture(kind, name)
        textures['tile_10'] = bark_texture(kind, 'dead_silver')
        textures['tile_11'] = bark_texture(kind, 'dead_peel')
        for t in TONES:
            textures[f'leaf_{t}'] = f'{NS}{kind}_leaves_{t}'
        textures['leaf_rim'] = f'{NS}{kind}_leaves_fringe'
        out[f'models/block/{kind}_limb.json'] = {'loader': 'antcolonies:acacia_limb', 'textures': textures}
    out['blockstates/umbrella_thorn_leaves_rim.json'] = {
        'variants': {f'tone={t}': {'model': f'{NS}umbrella_thorn_leaves_rim'} for t in TONES}}
    # Neon's rim: the top half block, its sides the top half of the fringe texture, its bottom never hidden.
    out['models/block/umbrella_thorn_leaves_rim.json'] = two_sided_leaf(f'{NS}umbrella_thorn_leaves_fringe', 8, [0, 0, 16, 8],
                                                                      ('west', 'east', 'north', 'south', 'up'))
    for name in ('acacia_hanging_thorns', 'camel_thorn_hanging_pods'):
        out[f'blockstates/{name}.json'] = {'variants': {'': {'model': NS + name}}}
        out[f'models/block/{name}.json'] = {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout',
                                            'textures': {'cross': NS + name}}
    return out


def main():
    check = '--check' in sys.argv
    bad = []
    for rel, doc in files().items():
        path = os.path.join(ROOT, rel)
        text = json.dumps(doc, indent=2) + '\n'
        old = open(path, encoding='utf-8').read() if os.path.exists(path) else None
        if old is not None and json.loads(old) == doc:
            continue
        bad.append(rel)
        if not check:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(path, 'w', encoding='utf-8', newline='\n') as f:
                f.write(text)
    # Every texture named must exist.
    missing = set()
    for doc in files().values():
        for tex in doc.get('textures', {}).values():
            png = os.path.join(ROOT, 'textures', 'block', tex.split('/')[-1] + '.png')
            if not os.path.exists(png):
                missing.add(tex)
    for m in sorted(missing):
        print('missing texture:', m)
    print(('differ: ' if check else 'wrote: ') + str(len(bad)) + ' files')
    sys.exit(1 if missing or (check and bad) else 0)


if __name__ == '__main__':
    main()
