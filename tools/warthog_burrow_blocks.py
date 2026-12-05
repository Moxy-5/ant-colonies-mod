"""
The warthog burrow's blocks (warthog step 2, part A; docs/plans/warthog-game.md), drawn as the approved preview
references/warthog_burrow_preview.html draws them (its palettes and shapes, 2026-12-03):

  trodden_ramp    half-block ramps of packed earth, 8 one-pixel steps a block (top half 16 to 9 px, bottom half 8 to 1)
  trodden_earth   the level floors, the same packed earth
  turf_lip        the grass block's top half over the mouth: a ragged rim of turf hanging in front, roots under it, the
                  arch's top corners rounded off in steps of 6, 4, 3, 2, 1, 1 pixels
  burrow_air      shadow air: invisible, its model only the soil trims rounding the top corners along solid sides
  spoil           the bank's dug earth, 8 layers of 2 pixels, the fresh look always

Writes the textures, models, blockstates, loot tables, tags and names into the savanna mod. Run it after changing a
look:   python tools/warthog_burrow_blocks.py
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path

from PIL import Image

import mod_paths

ASSETS = Path(mod_paths.assets('savanna'))
DATA = Path(mod_paths.data('savanna'))
RES = DATA.parent
NS = mod_paths.namespace('savanna')

DIRT = ['#866043', '#866043', '#7a573c', '#946a4b', '#5f4231', '#a07655']
GRASS = ['#bfb755', '#b2aa4c', '#c8c062', '#a69e46', '#d0c86c']
TROD = ['#9c7756', '#a27c5a', '#96714f', '#a5805d']
SPOIL = ['#6a4029', '#5e3823', '#734630', '#53321f']
ROOT = ['#b49c76', '#9c8562', '#c8b38b']
CORNER_WIDTHS = [6, 4, 3, 2, 1, 1]      # the rounded corners' steps, top row first (the preview's CW)


def rgb(h: str) -> tuple[int, int, int, int]:
    return int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), 255


def hh(a: float) -> float:              # the preview's little hash
    x = math.sin(a * 12.9898) * 43758.5453
    return x - math.floor(x)


def textures() -> None:
    r = random.Random(20261203)
    out = ASSETS / 'textures' / 'block'

    def img(w=16, h=16):
        return Image.new('RGBA', (w, h), (0, 0, 0, 0))

    t = img()
    for y in range(16):
        for x in range(16):
            t.putpixel((x, y), rgb(r.choice(TROD)))
    for _ in range(4):                  # a few scuffs
        x, y = r.randrange(13), r.randrange(15)
        t.putpixel((x, y), rgb('#76563b'))
        t.putpixel((x + 2, y), rgb('#76563b'))
    t.save(out / 'trodden_earth.png')

    s = img()
    for y in range(16):
        for x in range(16):
            s.putpixel((x, y), rgb(r.choice(SPOIL)))
    for _ in range(7):                  # clods, lit on their top left
        x, y = r.randrange(15), r.randrange(15)
        for dx, dy in ((0, 0), (1, 0), (0, 1), (1, 1)):
            s.putpixel((x + dx, y + dy), rgb('#80543a'))
        s.putpixel((x, y), rgb('#9c6c4b'))
    for y in range(16):                 # a few pebbles
        for x in range(16):
            if r.random() < 0.03:
                s.putpixel((x, y), rgb(r.choice(['#8f887c', '#77716a'])))
    s.save(out / 'spoil.png')

    rim = img()                         # 16 wide, 12 rows used: turf, soil, then a ragged fringe with root ends
    for x in range(16):
        for y in range(8):
            grass = y < 2 or (y < 3 and r.random() < 0.5)
            rim.putpixel((x, y), rgb(r.choice(GRASS if grass else DIRT)))
        fringe = math.floor(hh((x + 8) * 3.7 + 1) * 4.4)
        for y in range(8, 8 + fringe):
            rim.putpixel((x, y), rgb('#b49c76' if r.random() < 0.35 else r.choice(DIRT)))
    rim.save(out / 'turf_lip_rim.png')

    roots = img()
    for x0, length in ((3, 14), (7, 10), (11, 16), (13, 8)):
        x = x0
        for y in range(length):
            roots.putpixel((max(0, min(15, x)), y), rgb(r.choice(ROOT)))
            if r.random() < 0.25:
                x += -1 if r.random() < 0.5 else 1
    roots.save(out / 'turf_lip_roots.png')


def face(tex, uv, cull=None, tint=None):
    f = {'uv': uv, 'texture': tex}
    if cull:
        f['cullface'] = cull
    if tint is not None:
        f['tintindex'] = tint
    return f


def write(path: Path, obj) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + '\n', encoding='utf-8', newline='\n')


def ramp_model(top: bool) -> dict:
    """High side north. Step s from the low (south) side, 2 pixels deep, its surface 9 + s (top) or 1 + s (bottom)."""
    els = []
    for s in range(8):
        h = (9 if top else 1) + s
        z0, z1 = 14 - 2 * s, 16 - 2 * s
        faces = {
            'up': face('#floor', [0, z0, 16, z1]),
            'down': face('#floor', [0, 16 - z1, 16, 16 - z0], 'down'),
            'east': face('#floor', [16 - z1, 16 - h, 16 - z0, 16], 'east'),
            'west': face('#floor', [z0, 16 - h, z1, 16], 'west'),
            # the riser toward the low side: the whole step's face at the block's edge, else the pixel over the step below
            'south': face('#floor', [0, 16 - h, 16, 16], 'south') if s == 0 else face('#floor', [0, 16 - h, 16, 17 - h]),
        }
        if s == 7:
            faces['north'] = face('#floor', [0, 16 - h, 16, 16], 'north')
        els.append({'from': [0, 0, z0], 'to': [16, h, z1], 'faces': faces})
    return {'parent': 'minecraft:block/block', 'ambientocclusion': True,
            'textures': {'floor': f'{NS}:block/trodden_earth', 'particle': f'{NS}:block/trodden_earth'}, 'elements': els}


def trim_rows(top: int, side: str, length=(0, 16), cap=False) -> list:
    """The stepped soil trim rounding a top corner against a solid side ('west' or 'east' for a lip running north-south
    is not needed: the lip's trims run along x; the shadow air's along its north side, turned by the blockstate)."""
    els = []
    for row, w in enumerate(CORNER_WIDTHS):
        yb, yt = top - row - 1, top - row
        if side == 'north':
            frm, to, inner = [length[0], yb, 0], [length[1], yt, w], 'south'
        elif side == 'west':
            frm, to, inner = [0, yb, length[0]], [w, yt, length[1]], 'east'
        else:
            frm, to, inner = [16 - w, yb, length[0]], [16, yt, length[1]], 'west'
        faces = {'down': face('#soil', [0, 0, 16, 1]), inner: face('#soil', [0, 16 - yt, 16, 16 - yb])}
        if cap:
            faces['north'] = face('#soil', [0, 16 - yt, w, 16 - yb])
        els.append({'from': frm, 'to': to, 'faces': faces})
    return els


def lip_model() -> dict:
    els = [{'from': [0, 8, 0], 'to': [16, 16, 16], 'faces': {
        'up': face('#top', [0, 0, 16, 16], 'up', 0),
        'down': face('#soil', [0, 0, 16, 16]),
        'north': face('#soil', [0, 0, 16, 8]),
        'south': face('#soil', [0, 0, 16, 8], 'south'),
        'east': face('#soil', [0, 0, 16, 8], 'east'),
        'west': face('#soil', [0, 0, 16, 8], 'west')}}]
    # the ragged rim of turf in front, hanging 4 pixels under the lip
    els.append({'from': [0, 4, -0.02], 'to': [16, 16, -0.02], 'shade': True, 'faces': {
        'north': face('#rim', [0, 0, 16, 12]), 'south': face('#rim', [16, 0, 0, 12])}})
    # the arch's rounded top corners, both sides, from under the lip
    els += trim_rows(8, 'west', cap=True) + trim_rows(8, 'east', cap=True)
    # roots dangling from under the lip: (x, z, length) in blocks, two crossed cards each
    for x, z, length in ((0.22, 0.12, 0.42), (0.5, 0.34, 0.3), (0.8, 0.16, 0.5), (0.62, 0.6, 0.24)):
        h = round(length * 16)
        cx, cz = x * 16, z * 16
        for angle in (45, -45):
            els.append({'from': [cx - 3.5, 8 - h, cz], 'to': [cx + 3.5, 8, cz],
                        'rotation': {'origin': [cx, 8, cz], 'axis': 'y', 'angle': angle},
                        'faces': {'north': face('#roots', [0, 16 - h, 16, 16]), 'south': face('#roots', [16, 16 - h, 0, 16])}})
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'ambientocclusion': True,
            'textures': {'top': 'minecraft:block/grass_block_top', 'soil': 'minecraft:block/dirt',
                         'rim': f'{NS}:block/turf_lip_rim', 'roots': f'{NS}:block/turf_lip_roots',
                         'particle': 'minecraft:block/dirt'}, 'elements': els}


def blockstates_and_models() -> None:
    models = ASSETS / 'models' / 'block'
    states = ASSETS / 'blockstates'
    turn = {'north': 0, 'east': 90, 'south': 180, 'west': 270}

    write(models / 'trodden_ramp_top.json', ramp_model(True))
    write(models / 'trodden_ramp_bottom.json', ramp_model(False))
    write(states / 'trodden_ramp.json', {'variants': {
        f'facing={f},half={h}': {'model': f'{NS}:block/trodden_ramp_{h}', **({'y': y} if y else {}), 'uvlock': True}
        for f, y in turn.items() for h in ('top', 'bottom')}})

    write(models / 'trodden_earth.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/trodden_earth'}})
    write(states / 'trodden_earth.json', {'variants': {'': {'model': f'{NS}:block/trodden_earth'}}})

    write(models / 'turf_lip.json', lip_model())
    write(states / 'turf_lip.json', {'variants': {
        f'facing={f}': {'model': f'{NS}:block/turf_lip', **({'y': y} if y else {})} for f, y in turn.items()}})

    write(models / 'burrow_air_trim.json', {'parent': 'minecraft:block/block', 'ambientocclusion': True,
            'textures': {'soil': 'minecraft:block/dirt', 'particle': 'minecraft:block/dirt'},
            'elements': trim_rows(16, 'north')})
    write(states / 'burrow_air.json', {'multipart': [
        {'when': {f: 'true'}, 'apply': {'model': f'{NS}:block/burrow_air_trim', **({'y': y} if y else {})}}
        for f, y in turn.items()]})

    for n in range(1, 9):
        h = 2 * n
        if n == 8:
            write(models / 'spoil_height16.json', {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{NS}:block/spoil'}})
            continue
        write(models / f'spoil_height{h}.json', {'parent': 'minecraft:block/thin_block',
                'textures': {'particle': f'{NS}:block/spoil', 'texture': f'{NS}:block/spoil'},
                'elements': [{'from': [0, 0, 0], 'to': [16, h, 16], 'faces': {
                    'down': face('#texture', [0, 0, 16, 16], 'down'),
                    'up': face('#texture', [0, 0, 16, 16]),
                    'north': face('#texture', [0, 16 - h, 16, 16], 'north'),
                    'south': face('#texture', [0, 16 - h, 16, 16], 'south'),
                    'west': face('#texture', [0, 16 - h, 16, 16], 'west'),
                    'east': face('#texture', [0, 16 - h, 16, 16], 'east')}}]})
    write(states / 'spoil.json', {'variants': {f'layers={n}': {'model': f'{NS}:block/spoil_height{2 * n}'} for n in range(1, 9)}})


def data() -> None:
    for name in ('trodden_ramp', 'trodden_earth', 'turf_lip'):
        write(DATA / 'loot_table' / 'blocks' / f'{name}.json', {'type': 'minecraft:block', 'pools': [{
            'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': 'minecraft:dirt'}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})

    def add_tag(path: Path, names: list[str]) -> None:
        tag = json.loads(path.read_text(encoding='utf-8')) if path.exists() else {'replace': False, 'values': []}
        for n in names:
            if n not in tag['values']:
                tag['values'].append(n)
        write(path, tag)

    tags = RES
    add_tag(tags / 'minecraft' / 'tags' / 'block' / 'mineable' / 'shovel.json',
            [f'{NS}:trodden_ramp', f'{NS}:trodden_earth', f'{NS}:turf_lip', f'{NS}:spoil'])
    add_tag(tags / 'minecraft' / 'tags' / 'block' / 'prevent_mob_spawning_inside.json', [f'{NS}:burrow_air'])
    add_tag(tags / 'colonyframework' / 'tags' / 'block' / 'keeps_digging_off.json', [f'{NS}:burrow_air'])
    add_tag(tags / 'colonyframework' / 'tags' / 'block' / 'ticks_beside_spectators.json', [f'{NS}:spoil'])

    lang_path = ASSETS / 'lang' / 'en_us.json'
    lang = json.loads(lang_path.read_text(encoding='utf-8'))
    lang.update({f'block.{NS}.trodden_ramp': 'Trodden Earth Ramp', f'block.{NS}.trodden_earth': 'Trodden Earth',
                 f'block.{NS}.turf_lip': 'Turf Lip', f'block.{NS}.burrow_air': 'Burrow Shadow',
                 f'block.{NS}.spoil': 'Dug Earth'})
    lang_path.write_text(json.dumps(lang, indent=2, ensure_ascii=False) + '\n', encoding='utf-8', newline='\n')


if __name__ == '__main__':
    textures()
    blockstates_and_models()
    data()
    print('warthog burrow blocks written')
