"""
The king baboon spider's burrow (the hunt plan's part A, docs/plans/spider-hunt.md; 2026-12-03): its textures, painted
here so the preview (tools/spider_burrow_preview.py) and the game's blocks draw the same pixels.

  silk_side     the silk round the mouth on a block beside it: threads running out from the mouth's rim (the hole
                beyond the texture's top edge), thick by the rim, thinning out and fading by half a block
  silk_corner   the same on a block at the mouth's corner (the hole beyond the texture's top left corner)
  silk_rim      the ring of earth round the opening in the mouth's own block, matted with silk
  silk_wall     the shaft's top block's walls: earth under a silk lining, heavy at the rim, thinning down the wall

and the blocks' models and block states (the hunt plan's part A1, 2026-12-03, after the user approved the page: "yes it
looks great"), drawn as the page draws them:

  spider_burrow_mouth   the grass layer's block with the opening through it: the ring of earth round it, its top the
                        grass's own (tinted) under the silk rim, its walls into the opening the grass block's side
                        (tinted overlay) under the silk lining
  spider_burrow_shaft   the block under it: the same ring of plain earth, open on one side into the chamber (east in the
                        model; its block state turns it the chamber's way)
  spider_silk           the threads on a block beside the mouth (spider_silk_side) or at its corner (spider_silk_corner),
                        flat on the ground, turned so the rim's edge faces the mouth
  spider_burrow_guard   the invisible guard over the opening (no shape: only a particle texture)

The ring is made of boxes, one per run of solid pixels along a row (rows with the same run merged), each face drawn only
where it looks into the opening or out of the block (culled against a solid neighbour); the overlays (the grass's tinted
side, the silk) are flat boxes a hair in front of the face they lie on, so nothing draws in the same plane. The pixels'
places in the textures are the page's: a top face's texture as Minecraft lays it (its top row north), an inner wall's
texture column the wall's own coordinate along it (as the page's walls), an outer face Minecraft's own way. The game's
collision shapes are made from the same rule (SpiderBurrowRing in the mod; its test reads these models back).

Real king baboons line their burrow's mouth with silk and lay a few threads out round it (my picks, the sizes and the
look: animals are fun first). The mouth's opening is 8 pixels across with its corners stepped in a pixel (a real
burrow's mouth is a little wider than the spider's body, its legs bracing on the walls; 12 pixels read as a pit wider
than the spider), so the silk anchors on that ring.

    python tools/spider_burrow_blocks.py          writes the textures, models and block states into the savanna mod
"""
from __future__ import annotations

import json
import math
import random
from pathlib import Path

from PIL import Image

import mod_paths

ASSETS = Path(mod_paths.assets('savanna'))
TEX = ASSETS / 'textures/block'

SILK = (233, 229, 218)          # fresh silk, a dusty white
SILK_DIRTY = (196, 184, 160)    # silk with dust stuck in it
GRIT = (138, 106, 74)           # specks of earth caught in the silk
OPEN = 4                        # the ring of earth round the opening (pixels): the opening is 16 - 2 x OPEN across
STEP = 1                        # the opening's corner steps (pixels)


def _put(img, x, y, rgb, a):
    """Lays silk over a pixel: the stronger of what is there and this."""
    if not (0 <= x < 16 and 0 <= y < 16) or a <= 0:
        return
    r, g, b, a0 = img.getpixel((x, y))
    a = min(255, int(a))
    if a > a0:
        img.putpixel((x, y), (*rgb, a))


def _thread(img, x0, y0, ang, length, a0, rnd):
    """A thread from (x0, y0) out at an angle (radians), fading to nothing over its length, a pixel at a time."""
    x, y = x0 + 0.5, y0 + 0.5
    dx, dy = math.cos(ang), math.sin(ang)
    n = int(length * 2)
    for i in range(n + 1):
        u = i / max(1, n)
        px, py = int(x + dx * i / 2), int(y + dy * i / 2)
        a = a0 * (1.0 - u) ** 1.3
        rgb = SILK if rnd.random() > 0.25 else SILK_DIRTY
        _put(img, px, py, rgb, a)


def silk_side(seed=7):
    """A few threads out from the rim along the top edge (the mouth beyond it), fading out by about half a block."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for k in range(5):
        x0 = 2 + k * 3 + rnd.uniform(-0.8, 0.8)
        fan = (x0 - 8.0) / 8.0 * 0.6
        ang = math.pi / 2 - fan + rnd.uniform(-0.2, 0.2)
        _thread(img, int(x0), 0, ang, rnd.uniform(4.0, 8.0), rnd.uniform(110, 150), rnd)
    for _ in range(2):
        _put(img, rnd.randint(2, 13), rnd.randint(0, 3), GRIT, 160)
    return img


def silk_corner(seed=11):
    """Two or three threads out from the mouth's corner beyond the top left."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for k in range(3):
        ang = math.pi / 4 + (k - 1) * 0.35 + rnd.uniform(-0.1, 0.1)
        _thread(img, 0, 0, ang, rnd.uniform(4.0, 7.0), rnd.uniform(100, 140), rnd)
    return img


def opening(x, y, lower=False):
    """Whether a pixel of a shaft block is in its opening (8 across, its corners stepped in a pixel); the shaft's lower
    block is open too from its middle to its east side, into the chamber."""
    lo, hi = OPEN, 15 - OPEN
    if lower and x >= 8 and lo <= y <= hi:
        return True
    if not (lo <= x <= hi and lo <= y <= hi):
        return False
    cx = min(x - lo, hi - x)
    cy = min(y - lo, hi - y)
    return not (cx < STEP and cy < STEP)


def silk_rim(seed=3):
    """The ring of earth round the opening: silk matted over its inner edge (thinning out over 2 pixels), threads from
    there out across the ring, grit caught in it; the opening itself left clear."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for x in range(16):
        for y in range(16):
            if opening(x, y):
                continue
            # how far from the opening (pixels, 0 at its edge)
            d = min(abs(x - i) + abs(y - j) for i in range(16) for j in range(16) if opening(i, j)) - 1
            if d < 2 and rnd.random() > 0.15 * d:
                _put(img, x, y, SILK if rnd.random() > 0.35 else SILK_DIRTY, (190 - 60 * d) * (0.8 + 0.2 * rnd.random()))
    for k in range(10):
        ang = k * 2 * math.pi / 10 + rnd.uniform(-0.2, 0.2)
        x0, y0 = 7.5 + 4.6 * math.cos(ang), 7.5 + 4.6 * math.sin(ang)
        _thread(img, int(x0), int(y0), ang, rnd.uniform(3.0, 5.5), rnd.uniform(110, 150), rnd)
    for _ in range(4):
        x, y = rnd.randint(0, 15), rnd.randint(0, 15)
        if not opening(x, y):
            _put(img, x, y, GRIT, 200)
    return img


def silk_wall(seed=5):
    """A wall of the shaft's top block: the silk lining over the earth, heavy at the rim (top), thinning down it."""
    rnd = random.Random(seed)
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        base = 235 * (1.0 - y / 18.0) ** 1.6
        for x in range(16):
            if rnd.random() < 0.12 + y * 0.03:
                continue
            _put(img, x, y, SILK if rnd.random() > 0.35 else SILK_DIRTY, base * (0.75 + 0.25 * rnd.random()))
    # long threads down the wall
    for k in range(4):
        x = 2 + k * 4 + rnd.randint(-1, 1)
        for y in range(rnd.randint(9, 15)):
            _put(img, x, y, SILK, 190 - 10 * y)
    for _ in range(6):
        _put(img, rnd.randint(0, 15), rnd.randint(0, 11), GRIT, 220)
    return img


# --- the blocks' models (part A1) -------------------------------------------------------------------------------------

MODELS = ASSETS / 'models/block'
STATES = ASSETS / 'blockstates'
LIFT = 0.025          # a grass overlay's lift off its face (pixels)
SILK_LIFT = 0.05      # the silk's lift off its face (pixels)


def _state(x, z, lower):
    """What a pixel's neighbour is: 'out' past the block's side, 'open' in the opening, 'solid' in the ring."""
    if not (0 <= x < 16 and 0 <= z < 16):
        return 'out'
    return 'open' if opening(x, z, lower) else 'solid'


def boxes(lower):
    """The ring as boxes: (x0, z0, x1, z1) in pixels, each with what lies past its four sides
    ({'north': ..., 'south': ..., 'west': ..., 'east': ...}: 'out', 'open', or None where a side looks at the ring
    itself or at mixed neighbours, which never happens: rows are split where their neighbours change)."""
    rows = []
    for z in range(16):
        x = 0
        while x < 16:
            if opening(x, z, lower):
                x += 1
                continue
            x0 = x
            key = (_state(x, z - 1, lower), _state(x, z + 1, lower))
            while x + 1 < 16 and not opening(x + 1, z, lower) and \
                    (_state(x + 1, z - 1, lower), _state(x + 1, z + 1, lower)) == key:
                x += 1
            rows.append([x0, z, x, z, key[0], key[1], _state(x0 - 1, z, lower), _state(x + 1, z, lower)])
            x += 1
    # merge each row's run into the one above it where it has the same span and the same ends
    merged = []
    for r in rows:
        for m in merged:
            if m[0] == r[0] and m[2] == r[2] and m[3] == r[1] - 1 and m[5] == 'solid' and r[4] == 'solid' \
                    and m[6] == r[6] and m[7] == r[7]:
                m[3] = r[3]
                m[5] = r[5]
                break
        else:
            merged.append(list(r))
    out = []
    for x0, z0, x1, z1, north, south, west, east in merged:
        sides = {'north': north, 'south': south, 'west': west, 'east': east}
        out.append(((x0, z0, x1 + 1, z1 + 1), {k: (v if v != 'solid' else None) for k, v in sides.items()}))
    return out


def _side_uv(face, a, b, inner):
    """A side face's uv over its span a..b (pixels along it): an inner wall shows its own coordinate's column (the page's
    way), an outer face Minecraft's (seen from outside, u rising left to right)."""
    if inner:
        return [b, 0, a, 16] if face in ('east', 'north') else [a, 0, b, 16]
    return {'north': [16 - b, 0, 16 - a, 16], 'south': [a, 0, b, 16],
            'west': [a, 0, b, 16], 'east': [16 - b, 0, 16 - a, 16]}[face]


NORMAL = {'north': (0, -1), 'south': (0, 1), 'west': (-1, 0), 'east': (1, 0)}


def _flat(face, box, lift, y0=0.0, y1=16.0):
    """A flat box on one side of a box, lifted off it outward by lift pixels."""
    x0, z0, x1, z1 = box
    dx, dz = NORMAL[face]
    if dx:
        x = (x1 if dx > 0 else x0) + dx * lift
        return [x, y0, z0], [x, y1, z1]
    z = (z1 if dz > 0 else z0) + dz * lift
    return [x0, y0, z], [x1, y1, z]


def _face(texture, uv, cull=None, tint=False):
    f = {'uv': [round(v, 4) for v in uv], 'texture': texture}
    if cull:
        f['cullface'] = cull
    if tint:
        f['tintindex'] = 0
    return f


def shaft_model(lower):
    """The mouth's model (lower False) or the shaft's (lower True: plain earth, open east into the chamber)."""
    return ring_model(slot=lower, grass=not lower, silk=not lower)


# --- the dig (docs/plans/spider-dig.md, step 1, 2026-12-05) ----------------------------------------------------------
# The earth being dug, a quarter block a trip. Its walls are the finished blocks' own (the grass block's side on the
# mouth's, plain earth below), so nothing changes colour when a part is finished; only the face it is digging (the pit's
# floor, the chamber's end wall) is fresh: the warthog bank's dug earth (tools/warthog_burrow_blocks.py, 'spoil'), the
# mod's one look of freshly turned soil, the same as the balls of soil it flicks out.
FRESH = 'antcolonies:block/spoil'
DIG_STEP = 4          # pixels dug a trip
# The opening's pixels as boxes under it (rows with the same run merged): the pit's floor, from its stepped corners.
FLOOR_BOXES = [(5, 4, 11, 5), (4, 5, 12, 11), (5, 11, 11, 12)]


def ring_model(slot, grass, silk, floor=None):
    """The ring of earth round the opening, a block tall: the mouth (grass, silk), the shaft (slot: open from its middle
    out east into the chamber), or a dig's pit (no silk; floor: the pit's floor height in pixels, the opening's pixels
    solid below it and their top the fresh face)."""
    elements, overlays, linings = [], [], []
    for box, sides in boxes(slot):
        x0, z0, x1, z1 = box
        faces = {'down': _face('#soil', [x0, z0, x1, z1], 'down')}
        if grass:
            faces['up'] = _face('#top', [x0, z0, x1, z1], 'up', tint=True)
        for face, past in sides.items():
            if past is None:
                continue
            a, b = (z0, z1) if face in ('west', 'east') else (x0, x1)
            inner = past == 'open'
            uv = _side_uv(face, a, b, inner)
            cull = None if inner else face
            if not grass:
                faces[face] = _face('#soil', uv, cull)
                continue
            faces[face] = _face('#side', uv, cull)
            f, t = _flat(face, box, LIFT)
            overlays.append({'from': f, 'to': t, 'shade': True, 'faces': {face: _face('#overlay', uv, cull, tint=True)}})
            if inner and silk:
                f, t = _flat(face, box, SILK_LIFT)
                linings.append({'from': f, 'to': t, 'faces': {face: _face('#wall', uv)}})
        elements.append({'from': [x0, 0, z0], 'to': [x1, 16, z1], 'faces': faces})
        if silk:
            y = 16 + SILK_LIFT
            linings.append({'from': [x0, y, z0], 'to': [x1, y, z1], 'faces': {'up': _face('#rim', [x0, z0, x1, z1], 'up')}})
    if floor:
        for x0, z0, x1, z1 in FLOOR_BOXES:
            elements.append({'from': [x0, 0, z0], 'to': [x1, floor, z1],
                             'faces': {'up': _face('#fresh', [x0, z0, x1, z1]), 'down': _face('#soil', [x0, z0, x1, z1], 'down')}})
    model = {'parent': 'minecraft:block/block', 'ambientocclusion': True,
             'textures': {'soil': 'minecraft:block/dirt', 'particle': 'minecraft:block/dirt'}}
    if grass:
        if silk:
            model['render_type'] = 'minecraft:translucent'
        else:
            model['render_type'] = 'minecraft:cutout'
        model['textures'].update({'top': 'minecraft:block/grass_block_top', 'side': 'minecraft:block/grass_block_side',
                                  'overlay': 'minecraft:block/grass_block_side_overlay'})
        if silk:
            model['textures'].update({'rim': 'antcolonies:block/spider_silk_rim', 'wall': 'antcolonies:block/spider_silk_wall'})
    if floor:
        model['textures']['fresh'] = FRESH
    model['elements'] = elements + overlays + linings
    return model


def dig_top_model(grass, depth):
    """A pit dug down from the block's top, depth trips (1 to 4) of DIG_STEP pixels: the grass block (the mouth to be) or
    plain earth (the shaft before it opens into the chamber); at 4 it is dug through."""
    return ring_model(slot=False, grass=grass, silk=False, floor=16 - DIG_STEP * depth if depth < 4 else None)


def dig_side_model(depth):
    """The chamber's block dug in from its west side (the shaft's way; the block state turns it), depth trips (1 to 4)
    of DIG_STEP pixels: a slot the opening's 8 pixels across and the block's height, its end wall the fresh face (none
    at 4: through). Plain earth; its floor and roof are the blocks under and over it."""
    d, lo, hi = DIG_STEP * depth, OPEN, 16 - OPEN
    full = [0, 0, 16, 16]

    def el(x0, z0, x1, z1, faces):
        return {'from': [x0, 0, z0], 'to': [x1, 16, z1], 'faces': faces}

    def outer(face, a, b):
        return _face('#soil', _side_uv(face, a, b, False), face)

    elements = []
    for z0, z1, inner in ((0, lo, 'south'), (hi, 16, 'north')):
        # the strip beside the slot: its part along the slot (one inner wall into it) and, past the slot's end, the rest
        faces = {'up': _face('#soil', [0, z0, d, z1], 'up'), 'down': _face('#soil', [0, z0, d, z1], 'down'),
                 'west': outer('west', z0, z1), inner: _face('#soil', _side_uv(inner, 0, d, True))}
        faces['north' if inner == 'south' else 'south'] = outer('north' if inner == 'south' else 'south', 0, d)
        if d >= 16:
            faces['east'] = outer('east', z0, z1)
        elements.append(el(0, z0, d, z1, faces))
        if d < 16:
            rest = {'up': _face('#soil', [d, z0, 16, z1], 'up'), 'down': _face('#soil', [d, z0, 16, z1], 'down'),
                    'east': outer('east', z0, z1)}
            rest['north' if inner == 'south' else 'south'] = outer('north' if inner == 'south' else 'south', d, 16)
            elements.append(el(d, z0, 16, z1, rest))
    if d < 16:
        elements.append(el(d, lo, 16, hi, {'up': _face('#soil', [d, lo, 16, hi], 'up'),
                                            'down': _face('#soil', [d, lo, 16, hi], 'down'),
                                            'east': outer('east', lo, hi),
                                            'west': _face('#fresh', [lo, 0, hi, 16])}))
    return {'parent': 'minecraft:block/block', 'ambientocclusion': True,
            'textures': {'soil': 'minecraft:block/dirt', 'fresh': FRESH, 'particle': 'minecraft:block/dirt'},
            'elements': elements}


# The balls of soil it flicks out (spider_spoil, 1 to 5 a block): where each lies in the block (its middle, pixels; the
# first in the middle, the rest spread round), each a clod of dug earth 2 pixels across with a lump on it and two crumbs
# knocked off beside it. The block state turns each count a random quarter, so the fan's blocks do not repeat.
BALL_SLOTS = [(8.0, 8.5), (12.0, 4.5), (4.0, 12.0), (12.5, 12.0), (4.0, 4.0)]
BALL_PARTS = [((-1.0, 0.0, -1.0), (1.0, 1.5, 1.0), (2, 3)), ((-0.6, 1.5, -0.7), (0.6, 2.1, 0.5), (9, 1)),
              ((1.5, 0.0, 0.5), (2.3, 0.6, 1.3), (5, 11)), ((-2.4, 0.0, -1.4), (-1.6, 0.5, -0.6), (12, 8))]


def _earth_patch(u, v, a, b):
    """The first patch of the dug earth from (u, v) on, a by b texels, with no pebble in it (a crumb 1 px across drawn
    from a pebble would look like a stone, not soil): the warthogs' texture has a few grey pebbles."""
    img = Image.open(TEX / 'spoil.png').convert('RGB')
    grey = lambda x, y: (lambda r, g, bl: r - bl < 30)(*img.getpixel((x, y)))
    for k in range(16 * 16):
        pu, pv = (u + k) % 13, (v + k // 13) % 13
        if not any(grey(x, y) for x in range(int(pu), math.ceil(pu + a)) for y in range(int(pv), math.ceil(pv + b))):
            return pu, pv
    return u, v


def spoil_model(balls):
    elements = []
    for i in range(balls):
        cx, cz = BALL_SLOTS[i]
        for (ax, ay, az), (bx, by, bz), (u, v) in BALL_PARTS:
            f = [round(cx + ax, 2), ay, round(cz + az, 2)]
            t = [round(cx + bx, 2), by, round(cz + bz, 2)]
            w, h, d = t[0] - f[0], t[1] - f[1], t[2] - f[2]
            u, v = _earth_patch((u + 3 * i) % 13, (v + 5 * i) % 13, max(w, d), max(h, d))   # each ball its own patch
            side = lambda a: [u, v, round(u + a, 2), round(v + h, 2)]
            elements.append({'from': f, 'to': t, 'faces': {
                'up': _face('#fresh', [u, v, round(u + w, 2), round(v + d, 2)]),
                'north': _face('#fresh', side(w)), 'south': _face('#fresh', side(w)),
                'west': _face('#fresh', side(d)), 'east': _face('#fresh', side(d))}})
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False,
            'textures': {'fresh': FRESH, 'particle': FRESH}, 'elements': elements}


def dig_models():
    """Every model of the dig (the blocks spider_dig and spider_spoil; their block states come with the blocks, the
    plan's step 4)."""
    out = {}
    for d in range(1, 5):
        out[f'spider_dig_top_grass_{d}'] = dig_top_model(True, d)
        out[f'spider_dig_top_{d}'] = dig_top_model(False, d)
        out[f'spider_dig_side_{d}'] = dig_side_model(d)
    for n in range(1, 6):
        out[f'spider_spoil_{n}'] = spoil_model(n)
    out['spider_soil_ball'] = ball_model()
    return out


BALL_MIDDLE_Y = 1.05      # the clod's middle over the ground with its lump (pixels: 2.1 tall)


def ball_model():
    """The ball of soil the spider carries in its jaws and flicks out (the dig plan's step 4 part B): the first ball of
    spider_spoil (its clod and lump, no crumbs), its middle moved to the block's middle, where the game draws it from (not a
    block: drawn by the spider's renderer, KingBaboonSpiderRenderer)."""
    cx, cz = BALL_SLOTS[0]
    dx, dy, dz = 8.0 - cx, 8.0 - BALL_MIDDLE_Y, 8.0 - cz
    elements = []
    for i, e in enumerate(spoil_model(1)['elements'][:2]):
        faces = dict(e['faces'])
        if i == 0:
            faces['down'] = faces['up']                  # (in the air its underside shows: the ground hid it)
        elements.append({**e, 'faces': faces,
                         'from': [round(e['from'][0] + dx, 2), round(e['from'][1] + dy, 2), round(e['from'][2] + dz, 2)],
                         'to': [round(e['to'][0] + dx, 2), round(e['to'][1] + dy, 2), round(e['to'][2] + dz, 2)]})
    return {'parent': 'minecraft:block/block', 'ambientocclusion': False,
            'textures': {'fresh': FRESH, 'particle': FRESH}, 'elements': elements}


def silk_model(texture):
    """A silk block: its threads flat on the ground under it, a hair above the grass."""
    y = SILK_LIFT
    return {'parent': 'minecraft:block/block', 'render_type': 'minecraft:translucent', 'ambientocclusion': False,
            'textures': {'silk': f'antcolonies:block/{texture}', 'particle': f'antcolonies:block/{texture}'},
            'elements': [{'from': [0, y, 0], 'to': [16, y, 16], 'shade': False,
                          'faces': {'up': _face('#silk', [0, 0, 16, 16])}}]}


# a block state's turn (Minecraft's y) for each way: the model's own way is east for the shaft (its open side), north for
# the silk (the mouth past its top edge, or past its top left corner: north and west)
SHAFT_TURN = {'east': 0, 'south': 90, 'west': 180, 'north': 270}
SILK_TURN = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def block_states():
    def v(model, y):
        out = {'model': f'antcolonies:block/{model}'}
        if y:
            out['y'] = y
        return out
    return {
        'spider_burrow_mouth': {'variants': {'': v('spider_burrow_mouth', 0)}},
        'spider_burrow_shaft': {'variants': {f'facing={k}': v('spider_burrow_shaft', y) for k, y in SHAFT_TURN.items()}},
        'spider_silk': {'variants': {f'corner={c},facing={k}': v('spider_silk_corner' if c == 'true' else 'spider_silk_side', y)
                                     for c in ('false', 'true') for k, y in SILK_TURN.items()}},
        'spider_burrow_guard': {'variants': {'': v('spider_burrow_guard', 0)}},
    }


def models():
    return {'spider_burrow_mouth': shaft_model(False), 'spider_burrow_shaft': shaft_model(True),
            'spider_silk_side': silk_model('spider_silk_side'), 'spider_silk_corner': silk_model('spider_silk_corner'),
            'spider_burrow_guard': {'textures': {'particle': 'minecraft:block/dirt'}}, **dig_models()}


TEXTURES = {'spider_silk_side': silk_side, 'spider_silk_corner': silk_corner, 'spider_silk_rim': silk_rim,
            'spider_silk_wall': silk_wall}


def _write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8')
    print('wrote', path)


def main():
    TEX.mkdir(parents=True, exist_ok=True)
    for name, fn in TEXTURES.items():
        fn().save(TEX / f'{name}.png')
        print('wrote', TEX / f'{name}.png')
    for name, model in models().items():
        _write(MODELS / f'{name}.json', model)
    for name, state in block_states().items():
        _write(STATES / f'{name}.json', state)


if __name__ == '__main__':
    main()
