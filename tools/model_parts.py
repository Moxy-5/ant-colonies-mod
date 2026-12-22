"""The parts library (docs/plans/model-workshop.md, step 4, 2026-11-19): the one shared home of what the animal makers
(tools/<animal>_models.py) build with, so the next animal starts from approved parts instead of copies.

What is in it, top to bottom:
- Basics: the box maker (cube), a box's faces and where a texture pixel lies on one, colour mixing, smooth curves, the
  one picture (PNG) writer, clip sampling. These lived in tilapia_models.py and every animal maker imported them.
- The texture: paint_faces() lays every face of every box out on one texture and colours it pixel by pixel (word for
  word the same in seven makers before); geo() and write_assets() write the game's files.
- Turns: 3x3 turn matrices in the viewer's axes (three.js; GeckoLib turns bones Z, then Y, then X) and rot(), which
  turns one into a bone's rest rotation in the file's degrees (x and z negated, as the viewer reads them).
- Approved parts, from the Nile monitor (the user's look, 2026-11-17/18), each with settings:
    rounded()     a round cross-section of three boxes (wide, tall, between): tails, necks, bodies;
    disc(), limb(), ball()   quarter-pixel round slices: a tapering round piece and a round joint;
    bent_chain()  a tail (or any long round piece) as a chain of bones, each turned so the chain follows a curve;
    round_leg()   a whole leg from three joints: round upper and lower pieces, round joints, a flat foot turned out,
                  any number of fanned toes, each with a hooked claw (its own bone, to flex).
  Not moved yet (the plan: each new animal adds what it needs): the monitor's jaw with teeth and tongue, its eyes with
  lids; the crocodile's parts.

Units are model pixels (16 a block), the head to -Z, up +Y, left +X. A part maker appends boxes to a list (or returns
bones); a box carries its paint part name in '_part' (and paint_faces adds '_bone'); keys starting with '_' never reach
the game's files.
"""
import copy
import json
import math
import os
import struct
import zlib


# --- basics ----------------------------------------------------------------------------------------------------------
def curve(points, t):
    """A value eased smoothly between points ((t, value), ...), t from 0 to 1."""
    t = max(0.0, min(1.0, t))
    for (t0, v0), (t1, v1) in zip(points, points[1:]):
        if t <= t1:
            f = (t - t0) / (t1 - t0)
            f = f * f * (3 - 2 * f)
            return v0 + (v1 - v0) * f
    return points[-1][1]


def smooth(x):
    """0 to 1 eased in and out (x clamped to 0 to 1)."""
    x = max(0.0, min(1.0, x))
    return x * x * (3 - 2 * x)


def mix(a, b, f):
    return tuple(p + (q - p) * f for p, q in zip(a, b))


def shade(c, k):
    return tuple(v * k for v in c)


def cube(lo, hi, part):
    """A box from corner lo to corner hi, painted as part."""
    return {'origin': [round(v, 3) for v in lo], 'size': [round(b - a, 3) for a, b in zip(lo, hi)], '_part': part}


def rot_cube(lo, hi, part, rotation=None, pivot=None, **extra):
    """A box with optional cube-local Bedrock/GeckoLib rotation (deg) around pivot (defaults to box centre)."""
    c = cube(lo, hi, part)
    if rotation is not None and any(abs(r) > 1e-6 for r in rotation):
        c['rotation'] = [round(v, 3) for v in rotation]
        c['pivot'] = [round(v, 3) for v in (pivot if pivot is not None else [(a + b) * 0.5 for a, b in zip(lo, hi)])]
    if extra:
        c.update(extra)
    return c


def face_clashes(bones):
    """Pairs of boxes with a face in the same plane, facing the same way and overlapping: the game draws both and
    they flicker against each other (the model workshop's shape detail stage pulls such boxes apart; 2026-11-28, the
    scrub hare). Looked for among boxes turned the same way about the same point (upright ones together), in the
    rest pose. A clash buried inside other boxes is listed too: judge each. Returns [(bone a, bone b, face, at)]."""
    groups = {}
    for b in bones:
        for c in b.get('cubes', []):
            key = (tuple(c.get('rotation', (0, 0, 0))), tuple(c.get('pivot', (0, 0, 0))) if 'rotation' in c else ())
            groups.setdefault(key, []).append((b['name'], c))
    names = (('west', 'east'), ('down', 'up'), ('north', 'south'))
    out = []
    for cubes in groups.values():
        for i, (na, a) in enumerate(cubes):
            for nb, b in cubes[i + 1:]:
                for axis in range(3):
                    u, v = [k for k in range(3) if k != axis]
                    area = 1.0
                    for k in (u, v):
                        area *= max(0.0, min(a['origin'][k] + a['size'][k], b['origin'][k] + b['size'][k])
                                    - max(a['origin'][k], b['origin'][k]))
                    if area < 1e-6:
                        continue
                    for far in (0, 1):
                        pa, pb = (c['origin'][axis] + far * c['size'][axis] for c in (a, b))
                        if abs(pa - pb) < 1e-6:
                            out.append((na, nb, names[axis][far], [round(a['origin'][k] + a['size'][k] / 2, 2)
                                                                   if k != axis else round(pa, 2) for k in range(3)]))
    return out


def faces(c):
    """Each face of a box and its size (across, down)."""
    sx, sy, sz = c['size']
    return {'north': (sx, sy), 'south': (sx, sy), 'east': (sz, sy), 'west': (sz, sy), 'up': (sx, sz), 'down': (sx, sz)}


def world_point(c, x, y, z):
    """Transforms a cube-local point (x, y, z) through the cube's pivot + rotation (GeckoLib Z, Y, X order)."""
    rot_deg = c.get('rotation')
    if rot_deg and any(abs(r) > 1e-6 for r in rot_deg):
        piv = c.get('pivot', [0.0, 0.0, 0.0])
        tr = mat_vec(euler(rot_deg), [x - piv[0], y - piv[1], z - piv[2]])
        return piv[0] + tr[0], piv[1] + tr[1], piv[2] + tr[2]
    return x, y, z


def face_point(c, face, u, v, world=False):
    """Where texture pixel (u, v) (0 to 1 across the face, v down from the top) lies on the box, in the box's own
    model space (or transformed through cube-local pivot + rotation when world=True)."""
    (ox, oy, oz), (sx, sy, sz) = c['origin'], c['size']
    if face == 'east':
        pt = (ox + sx, oy + sy * (1 - v), oz + sz * (1 - u))
    elif face == 'west':
        pt = (ox, oy + sy * (1 - v), oz + sz * u)
    elif face == 'up':
        pt = (ox + sx * u, oy + sy, oz + sz * v)
    elif face == 'down':
        pt = (ox + sx * u, oy, oz + sz * (1 - v))
    elif face == 'south':
        pt = (ox + sx * u, oy + sy * (1 - v), oz + sz)
    else:
        pt = (ox + sx * (1 - u), oy + sy * (1 - v), oz)
    return world_point(c, *pt) if world else pt


def png(rows):
    """A PNG file's bytes from rows of (r, g, b, a)."""
    height, width = len(rows), len(rows[0])
    raw = b''.join(b'\x00' + bytes(c for px in row for c in px) for row in rows)

    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xFFFFFFFF)

    header = struct.pack('>IIBBBBB', width, height, 8, 6, 0, 0, 0)
    return b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', header) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')


def clip(length, pose_at, steps, loop=True):
    """A clip from pose_at(t) -> {bone: {'rotation': [..], 'position': [..]}} sampled at steps + 1 times; loop True,
    False or 'hold' (stays on its last frame)."""
    bones = {}
    for k in range(steps + 1):
        t = length * k / steps
        for bone, chans in pose_at(t).items():
            for ch, v in chans.items():
                bones.setdefault(bone, {}).setdefault(ch, {})[f'{t:.4f}'.rstrip('0').rstrip('.') or '0'] = [round(x, 3) for x in v]
    out = {'animation_length': round(length, 4), 'bones': bones}
    if loop is True:
        out['loop'] = True
    elif loop == 'hold':
        out['loop'] = 'hold_on_last_frame'
    return out


def rot_only(pose):
    return {b: {'rotation': r} for b, r in pose.items()}


# --- the texture and the game's files --------------------------------------------------------------------------------
def _byte(v):
    return max(0, min(255, int(v)))


def paint_faces(bones, texels, colour, to_byte=_byte, world_coords=False):
    """Lays every face of every box out on one texture (texels texture pixels a model pixel; the tallest faces first,
    in shelves, on the narrowest square-ish texture they fit) and colours each pixel with colour(box, face, x, y, z),
    (x, y, z) being where the pixel lies on the model (pass world_coords=True to transform rotated cubes into model
    space automatically). colour() may return (r, g, b) or (r, g, b, a). Returns (bones with every face's place on
    the texture, rows of (r, g, b, a), width, height); the bones are a copy, without the '_' keys."""
    bones = copy.deepcopy(bones)
    patches = []
    for b in bones:
        for c in b.get('cubes', []):
            c['uv'] = {}
            c['_bone'] = b['name']
            ct = c.get('_texels', texels)
            for face, (w, h) in faces(c).items():
                patches.append((max(1, round(w * ct)), max(1, round(h * ct)), c, face))
    patches.sort(key=lambda p: (-p[1], -p[0]))
    for width in (64, 128, 256, 512, 1024):
        x = y = shelf = 0
        places = []
        for w, h, c, face in patches:
            if x + w > width:
                x, y, shelf = 0, y + shelf, 0
            places.append((x, y, w, h, c, face))
            x, shelf = x + w, max(shelf, h)
        if y + shelf <= width:
            break
    height = 16
    while height < y + shelf:
        height *= 2
    rows = [[(0, 0, 0, 0)] * width for _ in range(height)]
    for x0, y0, w, h, c, face in places:
        c['uv'][face] = {'uv': [x0, y0], 'uv_size': [w, h]}
        for j in range(h):
            for i in range(w):
                px, py, pz = face_point(c, face, (i + 0.5) / w, (j + 0.5) / h, world=world_coords)
                col = colour(c, face, px, py, pz)
                if len(col) == 4:
                    rows[y0 + j][x0 + i] = tuple(to_byte(v) for v in col)
                else:
                    rows[y0 + j][x0 + i] = tuple(to_byte(v) for v in col) + (255,)
    for b in bones:
        for c in b.get('cubes', []):
            for k in [k for k in c if k.startswith('_')]:
                c.pop(k)
    return bones, rows, width, height


def game_faces(bones):
    """The bones with every face's place on the texture as GeckoLib needs it, so the game draws each face the way the
    viewers do (2026-11-20, the bullfrog's eyes: in the game their art was on the faces inside the head).

    GeckoLib turns a model over left to right on loading (a box from x to x + w is drawn from -(x + w) to -x), and the
    viewers draw that mirror image too (tools/viewer_common.js), but it does not turn the paint over: it lays each face's
    picture out by its own rule in the turned-over model. So, read from its own code (4.9.3: BakedModelFactory,
    VertexSet, GeoQuad.build): the face named east is drawn on the box's side toward the middle line where the viewer
    draws it on the far side (east and west swap), and every face's picture comes out back to front (side faces and
    the front and back left to right, the top and bottom front to back). A box that is the same on both its sides
    never shows it; one-sided art (an eye painted round its outer corner) does. This hands each face the other side's
    picture, read the other way (a negative size reads a picture backwards; GeckoLib and Blockbench's own Bedrock files
    do the same), so the game draws the exact mirror image of the viewer's model, paint and all: for an animal whose
    two sides match, the same animal. The texture is not touched. Only for the game's files: the viewers draw the
    faces as they are."""
    out = copy.deepcopy(bones)
    for b in out:
        for c in b.get('cubes', []):
            uv = c.get('uv')
            if not isinstance(uv, dict):
                continue
            turned = {}
            for face, source in (('east', 'west'), ('west', 'east'), ('north', 'north'), ('south', 'south'),
                                 ('up', 'up'), ('down', 'down')):
                if source in uv:
                    (x, y), (w, h) = uv[source]['uv'], uv[source]['uv_size']
                    turned[face] = ({'uv': [x, y + h], 'uv_size': [w, -h]} if face in ('up', 'down')
                                    else {'uv': [x + w, y], 'uv_size': [-w, h]})
            c['uv'] = turned
        b[FACED] = True                     # turned already: write_assets leaves it (and takes the mark off)
    return out


FACED = '_game_faces'


def _game_geo(data):
    """A game model file with every bone's faces placed as GeckoLib needs them (game_faces), once: bones a maker
    already passed through game_faces by hand (the bullfrog's) are left as they are; the marks are taken off."""
    data = copy.deepcopy(data)
    for g in data.get('minecraft:geometry', []):
        bones = g.get('bones', [])
        if not all(b.get(FACED) for b in bones):
            bones = game_faces(bones)
        for b in bones:
            b.pop(FACED, None)
            if b.get('parent') is None:
                b.pop('parent', None)
        g['bones'] = bones
    return data


def geo(name, bones, w, h, bounds):
    """A GeckoLib model file: bounds is (visible width, visible height, [offset x, y, z]) in blocks."""
    bw, bh, offset = bounds
    # GeckoLib refuses anything but a list of three for the offset, and one bad model file stops the whole mod loading
    # (BUGS 562: the impala's maker passed a number, in pixels)
    if not (isinstance(offset, (list, tuple)) and len(offset) == 3):
        raise ValueError(f"{name}: visible_bounds_offset must be [x, y, z] in blocks, not {offset!r}")
    offset = list(offset)
    return {'format_version': '1.12.0', 'minecraft:geometry': [{
        'description': {'identifier': f'geometry.{name}', 'texture_width': w, 'texture_height': h,
                        'visible_bounds_width': bw, 'visible_bounds_height': bh, 'visible_bounds_offset': offset},
        'bones': bones}]}


def animations(clips):
    return {'format_version': '1.8.0', 'animations': clips}


# Clip files written without their indenting spaces (my pick, the spider's dig, 2026-12-05, docs/plans/spider-dig.md step
# 4 part B): the king baboon spider's holds its burrow, hunt and dig clips, 4 MB smaller so. Every tool writing one goes
# through dump_json, so none swells it back.
COMPACT = {'king_baboon_spider.animation.json'}


def dump_json(path, data):
    """Writes a JSON file the tools' way: one space of indent, or none at all for the files named in COMPACT."""
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        if os.path.basename(str(path)) in COMPACT:
            json.dump(data, f, separators=(',', ':'))
        else:
            json.dump(data, f, indent=1)


def write_assets(files, mod='savanna', faces=True, draft=False):
    """Writes {path inside the mod's assets: bytes or data for a JSON file} into the mod, saying each file; draft=True
    writes them into the mod's drafts folder instead (tools/mod_paths.py: a model not in the game yet, which every tool
    reads as it would in the mod while the game never sees it).

    Every game model (a geo/ file) goes through game_faces here, so no animal can forget it (BUGS 245; the Animal Maker
    Engine step C, 2026-11-20): the game then draws each box's paint as the viewer does. faces=False keeps an animal's
    old faces until its in-game film matches its approved viewer version (tools/game_compare.py); say why beside it."""
    import mod_paths
    root = mod_paths.draft_assets(mod) if draft else mod_paths.assets(mod)
    for rel, data in files.items():
        if isinstance(data, dict) and 'minecraft:geometry' in data:
            if faces:
                data = _game_geo(data)
            elif any(b.get(FACED) for g in data['minecraft:geometry'] for b in g.get('bones', [])):
                raise ValueError(f'{rel}: faces=False, but its bones went through game_faces')
        path = root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        if isinstance(data, dict) and rel.startswith('body_plans/'):
            import body_plan
            data = body_plan.keep_sections(str(path), data)  # what others added to the plan is not the maker's to drop
        if isinstance(data, bytes):
            path.write_bytes(data)
        else:
            dump_json(path, data)
        print('wrote', path.relative_to(mod_paths.PROJECT))


# --- moves of their own (the Animal Maker Engine step B, 2026-11-20) -------------------------------------------------
# A move made once with its clip (a step up, a step down, into or out of the water): the clip poses the body, its
# 'path' note says where the body's root goes tick by tick, and the game moves the animal along that path
# (framework/.../entity/body/BlockMoves.java reads the file written here). Each animal's maker makes its own moves and
# clips (rule 5: animals never move alike); this only turns their notes into the game's move file.
#
# A move's clip carries two timeline notes: 'path body t dy dz t dy dz ...' (one row a tick, model pixels: how far up,
# and forward as -z) and, if it meets the water, 'wet t' (seconds: going in, the chest meets the water; coming out, the
# hips leave it; below 0 for none).
def move_path(made_clip):
    """A move clip's path rows (t, dy, dz) and its wet time (seconds, -1 for none), from its notes."""
    notes = made_clip.get('timeline', {}).values()
    path = next(v for v in notes if v.startswith('path '))
    v = list(map(float, path.split()[2:]))
    wet = next((float(n.split()[1]) for n in notes if n.startswith('wet ')), -1.0)
    return [v[i:i + 3] for i in range(0, len(v) - 2, 3)], wet


def block_moves(made, sizes, block_px, moves, lead=None, rest=None):
    """The game's move file for one animal (a dict): {sizes, moves: [...]}, from its made clips.

    sizes:    the animal sizes a clip is made for (any number: the monitor 5, most animals 1 to 3; the game plays the nearest)
    block_px: size -> a block's height in model pixels on an animal of that size
    moves:    in order, each {'name', 'clip': size -> clip name, 'ahead_px' (how far ahead of the move's start the step's
              face, the edge or the bank's face is), 'starts_afloat', 'ends_afloat', 'goes_down' (its box stays on the
              top it leaves until its back has passed the edge), 'end_level' (ending on land: the ground it ends on,
              blocks up from where it started, e.g. 1 up a step, -1 down one, 0 out onto a bank level with the water),
              optional 'wades' (a land move that may start or end in shallow water: walked on the bed, never cut for
              being in water; the hippo's)}
    The rise is a share of a block (below 0 going down), the forward travel model pixels, one row a tick for each size.
    lead:     optional: the ticks the animal's clip player eases each clip change over (the game's BlockMoves.lead,
              4 if not given; the hippo's 5, its clips checked clean at 5)
    rest:     optional: the game's BlockMoves.rest (its file's "rest_ticks", 8 if not given; the small insects and the
              spider 2, 2026-12-03: their moves follow each other closely)
    """
    out = []
    for m in moves:
        rises, alongs = [], []
        for size in sizes:
            rows = move_path(made[m['clip'](size)])[0]
            B = block_px(size)
            rises.append([dy / B for _, dy, _ in rows])
            alongs.append([-dz for _, _, dz in rows])
        # the wet tick read from the clip at size 1 (or the middle size): the same moment at every size
        wet = move_path(made[next((m['clip'](s) for s in sizes if s == 1.0), m['clip'](sizes[len(sizes) // 2]))])[1]
        out.append({'name': m['name'], 'clips': [m['clip'](s) for s in sizes], 'ahead_px': m['ahead_px'],
                    'starts_afloat': m['starts_afloat'], 'ends_afloat': m['ends_afloat'], 'goes_down': m['goes_down'],
                    'end_level': m.get('end_level', 0), 'wet_tick': round(wet * 20), 'ticks': len(rises[0]) - 1,
                    'rise': rises, 'along': alongs, **({'wades': True} if m.get('wades') else {})})
    data = {'sizes': list(sizes), 'block_px': [round(block_px(s), 4) for s in sizes], 'moves': out}
    if lead is not None:
        data['lead_ticks'] = lead
    if rest is not None:
        data['rest_ticks'] = rest
    return data


def _row(r):
    return '[' + ', '.join(f'{round(x, 4) + 0.0:.4f}' for x in r) + ']'


def block_moves_behind(animal, mod='savanna', data=None, clips=None):
    """What in an animal's move file (the game's copy of each move clip's path) no longer matches the clips in its
    animation file, as a list of lines; empty when the file is up to date (code review R12-72: a clip remade without
    writing the move file again played on its old path, the checker showing the new one). data and clips: the file's
    and the animation file's contents when they are already read (the self-test's broken copies)."""
    import mod_paths
    base = mod_paths.assets(mod)
    if data is None:
        data = json.loads((base / 'block_moves' / f'{animal}.json').read_text(encoding='utf-8'))
    if clips is None:
        clips = json.loads((base / 'animations' / 'entity' / f'{animal}.animation.json').read_text(encoding='utf-8'))['animations']
    out = []
    for m in data['moves']:
        for i, clip in enumerate(m['clips']):
            if clip not in clips:
                out.append(f'{animal} {m["name"]}: its clip {clip} is not in the animation file')
                continue
            notes = [v if isinstance(v, str) else ' '.join(v) for v in clips[clip].get('timeline', {}).values()]
            if not any(v.startswith('path ') for v in notes):
                out.append(f'{animal} {m["name"]}: the clip {clip} has no path note')
                continue
            rows = move_path(clips[clip])[0]
            B = data['block_px'][i]
            for key, now in (('rise', [dy / B for _, dy, _ in rows]), ('along', [-dz for _, _, dz in rows])):
                held = m[key][i]
                if len(held) != len(now):
                    out.append(f'{animal} {m["name"]} ({clip}): {len(held)} {key} rows in the move file, {len(now)} in the clip')
                elif max(abs(a - b) for a, b in zip(held, now)) > 2e-4:
                    k = max(range(len(now)), key=lambda j: abs(held[j] - now[j]))
                    out.append(f'{animal} {m["name"]} ({clip}): {key} at tick {k} is {held[k]:.4f} in the move file, '
                               f'{now[k]:.4f} in the clip')
            if m['ticks'] != len(m['rise'][0]) - 1:
                out.append(f'{animal} {m["name"]}: "ticks" {m["ticks"]} against {len(m["rise"][0]) - 1} rows')
    return out


def write_block_moves(animal, data, maker, mod='savanna'):
    """Writes an animal's move file (assets/<mod id>/block_moves/<animal>.json), one tick row a line."""
    import mod_paths
    path = mod_paths.assets(mod) / 'block_moves' / f'{animal}.json'
    path.parent.mkdir(parents=True, exist_ok=True)
    lines = ['{', f'  "_made_by": {json.dumps(maker + ": never edit by hand")},',
             f'  "sizes": {json.dumps(data["sizes"])},', f'  "block_px": {json.dumps(data["block_px"])},']
    if 'lead_ticks' in data:
        lines.append(f'  "lead_ticks": {data["lead_ticks"]},')
    if 'rest_ticks' in data:
        lines.append(f'  "rest_ticks": {data["rest_ticks"]},')
    lines.append('  "moves": [')
    for i, m in enumerate(data['moves']):
        head = ', '.join(f'{json.dumps(k)}: {json.dumps(m[k])}' for k in
                         ('name', 'clips', 'ahead_px', 'starts_afloat', 'ends_afloat', 'goes_down', 'end_level', 'wet_tick',
                          'ticks') + (('wades',) if m.get('wades') else ()))
        lines.append('    {' + head + ',')
        for key in ('rise', 'along'):
            rows = ',\n'.join('        ' + _row(r) for r in m[key])
            lines.append(f'      "{key}": [\n{rows}\n      ]' + (',' if key == 'rise' else ''))
        lines.append('    }' + (',' if i < len(data['moves']) - 1 else ''))
    lines += ['  ]', '}', '']
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        f.write('\n'.join(lines))
    print('wrote', path.relative_to(mod_paths.PROJECT))


# --- turns -----------------------------------------------------------------------------------------------------------
def mat_mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def transpose(a):
    """A turn matrix's undoing (its transpose)."""
    return [list(r) for r in zip(*a)]


def mat_vec(m, v):
    return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]


def turn_x(d):
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    return [[1, 0, 0], [0, c, -s], [0, s, c]]


def turn_y(d):
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    return [[c, 0, s], [0, 1, 0], [-s, 0, c]]


def turn_z(d):
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    return [[c, -s, 0], [s, c, 0], [0, 0, 1]]


def vadd(a, b):
    return [x + y for x, y in zip(a, b)]


def vsub(a, b):
    return [x - y for x, y in zip(a, b)]


def vlen(v):
    return math.sqrt(sum(x * x for x in v))


def unit(v):
    n = vlen(v)
    return [c / n for c in v]


def cross(a, b):
    return [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]


def from_axes(x, y, z):
    """A turn matrix from where its three axes go."""
    return [[x[i], y[i], z[i]] for i in range(3)]


def aim(a, b):
    """The smallest turn taking direction a onto direction b."""
    na, nb = math.sqrt(sum(v * v for v in a)), math.sqrt(sum(v * v for v in b))
    a, b = [v / na for v in a], [v / nb for v in b]
    v = [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]]
    c = sum(x * y for x, y in zip(a, b))
    k = [[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]]
    k2 = mat_mul(k, k)
    return [[(i == j) + k[i][j] + k2[i][j] / (1 + c) for j in range(3)] for i in range(3)]


def rot(m):
    """A turn matrix as a bone's rest rotation in degrees."""
    ay = math.asin(max(-1.0, min(1.0, -m[2][0])))
    if abs(m[2][0]) < 0.9999999:
        ax, az = math.atan2(m[2][1], m[2][2]), math.atan2(m[1][0], m[0][0])
    else:
        ax, az = 0.0, math.atan2(-m[0][1], m[1][1])
    return [round(-math.degrees(ax), 3), round(math.degrees(ay), 3), round(-math.degrees(az), 3)]


def euler(r):
    """A bone's turn in file degrees back to a matrix (the viewer's setRot: x and z negated, the order Z, Y, X)."""
    return mat_mul(mat_mul(turn_z(-r[2]), turn_y(r[1])), turn_x(-r[0]))


def blend_turn(a, b, k):
    """A turn part way (k, 0 to 1) from matrix a to matrix b: the two mixed, then squared up again."""
    m = [[a[i][j] * (1 - k) + b[i][j] * k for j in range(3)] for i in range(3)]
    c0 = unit([m[0][0], m[1][0], m[2][0]])
    c1 = [m[0][1], m[1][1], m[2][1]]
    d = sum(x * y for x, y in zip(c0, c1))
    c1 = unit([x - d * y for x, y in zip(c1, c0)])
    return from_axes(c0, c1, cross(c0, c1))


def pitch(deg):
    """A bone's rest rotation from a pitch (degrees): for a piece reaching to +Z (a tail) positive bends it down,
    for one reaching to -Z (neck, head) positive raises it (GeckoLib's x turn is the viewer's negated)."""
    return [-deg, 0.0, 0.0]


# --- clip changes: one pose written one way (BUGS 427, 2026-11-28) ---------------------------------------------------
# GeckoLib eases each of a bone's three angles straight from the number the old clip left to the new clip's first
# number. A turn has many ways to be written: any angle plus a whole turn, and (x - 180, 180 - y, z - 180) for
# (x, y, z). A maker that keeps each clip's numbers smooth from its own start can end one clip a whole turn on from
# where the next begins, and the part then spins round through the blend (the bullfrog's feet, BUGS 249 and 427).
# align_turns writes each clip's track of a bone the way that wastes least turning over the clip changes the game
# makes; the poses themselves stay exactly as made.
def _qmul(a, b):
    return (a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3], a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
            a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1], a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0])


def _quat(r):
    """euler(r) as a unit quaternion (w, x, y, z)."""
    hx, hy, hz = (math.radians(-r[0]) / 2, math.radians(r[1]) / 2, math.radians(-r[2]) / 2)
    return _qmul(_qmul((math.cos(hz), 0.0, 0.0, math.sin(hz)), (math.cos(hy), 0.0, math.sin(hy), 0.0)),
                 (math.cos(hx), math.sin(hx), 0.0, 0.0))


def _qangle(a, b):
    return math.degrees(2.0 * math.acos(min(1.0, abs(sum(x * y for x, y in zip(a, b))))))


def blend_waste(rest, a, b, steps=12):
    """How much further a bone turns through GeckoLib's blend from clip value a to clip value b (each angle eased
    straight from number to number, the bone's rest turn added) than the real turn between the two poses, in degrees:
    about 0 when the numbers take the short way, about 360 when one pose is written a whole turn on from the other."""
    qs = [_quat([r + x + (y - x) * k / steps for r, x, y in zip(rest, a, b)]) for k in range(steps + 1)]
    return sum(_qangle(p, q) for p, q in zip(qs, qs[1:])) - _qangle(qs[0], qs[-1])


def same_turn(v, way, rest=(0.0, 0.0, 0.0)):
    """Clip value v of a bone turned rest at rest, written another way that is the same turn: way = (flip, kx, ky, kz),
    flip for the whole turn (rest + v) written (x - 180, 180 - y, z - 180), then whole turns added to each angle."""
    x, y, z = v
    if way[0]:
        x, y, z = x - 180.0, 180.0 - 2.0 * rest[1] - y, z - 180.0
    return [x + 360.0 * way[1], y + 360.0 * way[2], z + 360.0 * way[3]]


def _then(w1, w2):
    """The way w1 then the way w2, as one way (two flips undo each other but for half a turn back on x and z each)."""
    both = 1 if w1[0] and w2[0] else 0
    return (w1[0] != w2[0], w1[1] + w2[1] - both, (-w1[2] if w2[0] else w1[2]) + w2[2], w1[3] + w2[3] - both)


WAYS = [(f, kx, ky, kz) for f in (False, True) for kx in (-1, 0, 1) for ky in (-1, 0, 1) for kz in (-1, 0, 1)]
SAME = (False, 0, 0, 0)


def _keys(track):
    return sorted(track, key=float)


def _value(entry):
    return entry['vector'] if isinstance(entry, dict) else entry


def _track_at(track, t):
    if track is None:
        return [0.0, 0.0, 0.0]
    ks = _keys(track)
    ts = [float(k) for k in ks]
    if t <= ts[0]:
        return list(_value(track[ks[0]]))
    for i in range(1, len(ts)):
        if t <= ts[i]:
            f = (t - ts[i - 1]) / (ts[i] - ts[i - 1])
            return [x + (y - x) * f for x, y in zip(_value(track[ks[i - 1]]), _value(track[ks[i]]))]
    return list(_value(track[ks[-1]]))


def _left_at(c):
    """The moments the game may leave a clip at: a loop at any of four, a played clip at its end."""
    n = float(c.get('animation_length', 1.0))
    return [n * i / 4 for i in range(4)] if c.get('loop') is True else [n]


def align_turns(clips, rest, changes, anchor='idle', report=None):
    """Rewrites each clip's turn tracks the way (same_turn) that wastes least turning over the clip changes listed
    ((from, to) pairs, as a body plan's checks.switches), the poses unchanged. clips: name -> a made clip (clip()'s
    dict); rest: bone -> its rest turn; anchor: the clip kept as it is (any one would do: only how the clips stand to
    each other counts). Each bone on its own: from the clips as made, a clip, or two joined by a change together, is
    written another way while that lowers the summed waste (blend_waste, the old clip left at each moment the game may
    leave it). A clip change whose two poses truly lie far apart still turns far; only the turning past the real turn
    is taken away. report: a list to which a line is added for each bone whose tracks were rewritten."""
    out = copy.deepcopy(clips)
    bones = sorted({b for c in clips.values() for b, ch in c.get('bones', {}).items() if 'rotation' in ch})
    for bone in bones:
        tracks = {n: c.get('bones', {}).get(bone, {}).get('rotation') for n, c in clips.items()}
        free = sorted(n for n, tr in tracks.items() if tr is not None and n != anchor)
        edges = [(a, b) for a, b in changes if a in clips and b in clips and (a in free or b in free)]
        if not edges:
            continue
        r = list(rest.get(bone, [0.0, 0.0, 0.0]))
        ends = {n: [_track_at(tracks[n], t) for t in _left_at(clips[n])] for n in clips}
        first = {n: _track_at(tracks[n], 0.0) for n in clips}
        way = {n: SAME for n in clips}
        memo = {}

        def cost(e):
            a, b = e
            key = (e, way[a], way[b])
            if key not in memo:
                fb = same_turn(first[b], way[b], r)
                memo[key] = max(blend_waste(r, same_turn(v, way[a], r), fb) for v in ends[a])
            return memo[key]

        def total(names):
            return sum(cost(e) for e in edges if e[0] in names or e[1] in names)

        moves = [(n,) for n in free] + sorted({tuple(sorted(e)) for e in edges if e[0] in free and e[1] in free
                                               and e[0] != e[1]})
        better = True
        while better:
            better = False
            for group in moves:
                was = {n: way[n] for n in group}
                best, pick = total(group), SAME
                for d in WAYS:
                    if d == SAME:
                        continue
                    for n in group:
                        way[n] = _then(was[n], d)
                    s = total(group)
                    if s < best - 0.5:
                        best, pick = s, d
                    for n in group:
                        way[n] = was[n]
                if pick != SAME:
                    for n in group:
                        way[n] = _then(was[n], pick)
                    better = True
        moved = {n: w for n, w in way.items() if w != SAME}
        for n, w in moved.items():
            tr = out[n]['bones'][bone]['rotation']
            for k in tr:
                v = [round(x, 3) for x in same_turn(_value(tr[k]), w, r)]
                if isinstance(tr[k], dict):
                    tr[k]['vector'] = v
                else:
                    tr[k] = v
        if moved and report is not None:
            report.append(f'{bone}: ' + ', '.join(f'{n} {w}' for n, w in sorted(moved.items())))
    return out


# --- round parts (from the Nile monitor) -----------------------------------------------------------------------------
def rounded(cubes, cx, cy, rw, rh, z0, z1, part):
    """A round cross-section from z0 to z1, rw wide and rh tall (radii): a wide box, a tall box and one between (an
    eight-sided outline); one plain box when it is thinner than about a pixel."""
    if min(rw, rh) < 0.9:
        cubes.append(cube([cx - rw, cy - rh, z0], [cx + rw, cy + rh, z1], part))
        return
    cubes.append(cube([cx - rw, cy - rh * 0.55, z0], [cx + rw, cy + rh * 0.55, z1], part))
    cubes.append(cube([cx - rw * 0.55, cy - rh, z0], [cx + rw * 0.55, cy + rh, z1], part))
    cubes.append(cube([cx - rw * 0.85, cy - rh * 0.85, z0], [cx + rw * 0.85, cy + rh * 0.85, z1], part))


# A finer round cross-section for legs (the user, 2026-11-17: the legs needed more pixels and to be round to look
# good): four boxes at quarter-pixel sizes (wide, tall and two between), close to a circle. A piece is cut into
# half-pixel slices along its own line, each slice's radius read off its profile and rounded to a quarter pixel, and
# slices of the same size joined into one, so a taper costs boxes only where it really changes.
ROUND = ((1.0, 0.4), (0.4, 1.0), (0.93, 0.68), (0.68, 0.93))


def quarter(r):
    return round(r * 4) / 4


def disc(cubes, axis, centre, r, a0, a1, part):
    """One round slice of radius r along an axis (0 x, 1 y, 2 z) from a0 to a1, its middle at centre (a point)."""
    u, v = [i for i in range(3) if i != axis]
    lo, hi = sorted((a0, a1))
    for fu, fv in (ROUND if r >= 0.9 else ((1.0, 1.0),)):
        a, b = list(centre), list(centre)
        a[axis], b[axis] = lo, hi
        a[u], b[u] = centre[u] - quarter(r * fu), centre[u] + quarter(r * fu)
        a[v], b[v] = centre[v] - quarter(r * fv), centre[v] + quarter(r * fv)
        if a[u] < b[u] and a[v] < b[v]:
            cubes.append(cube(a, b, part))


def profile(prof, t):
    """A radius read off a profile ((fraction along, radius), ...), eased between its points."""
    for (t0, r0), (t1, r1) in zip(prof, prof[1:]):
        if t <= t1:
            return r0 + (r1 - r0) * smooth((t - t0) / (t1 - t0))
    return prof[-1][1]


def limb(cubes, axis, centre, a0, a1, prof, part, lead=0.0):
    """A round piece from a0 (fraction 0) to a1 (fraction 1) along an axis, its radius following prof; lead runs the
    first slice that far back past a0 (into the body)."""
    n = max(1, round(abs(a1 - a0) / 0.5))
    runs = []
    for i in range(n):
        r = quarter(profile(prof, (i + 0.5) / n))
        s0, s1 = a0 + (a1 - a0) * i / n, a0 + (a1 - a0) * (i + 1) / n
        if runs and runs[-1][0] == r:
            runs[-1][2] = s1
        else:
            runs.append([r, s0, s1])
    if lead:
        runs[0][1] -= lead * (1 if a1 > a0 else -1)
    for r, s0, s1 in runs:
        disc(cubes, axis, centre, r, s0, s1, part)


def ball(cubes, axis, centre, r, part):
    """A round joint: half-pixel slices along an axis, each as wide as the ball is there."""
    n = max(2, round(2 * r / 0.5))
    runs = []
    for i in range(n):
        z0, z1 = -r + 2 * r * i / n, -r + 2 * r * (i + 1) / n
        zm = max(abs(z0), abs(z1)) if i not in (n // 2 - 1, n // 2) else 0.0
        rr = quarter(math.sqrt(max(0.0, r * r - (zm * 0.85) ** 2)))
        if runs and runs[-1][0] == rr:
            runs[-1][2] = z1
        else:
            runs.append([rr, z0, z1])
    for rr, z0, z1 in runs:
        disc(cubes, axis, centre, rr, centre[axis] + z0, centre[axis] + z1, part)


# --- a bent chain: a tail ----------------------------------------------------------------------------------------------
def bent_chain(prefix, parent, z_start, axis_y, length, segs, radius, height, part='skin', taller=0.2):
    """A long round piece reaching back (+Z) from z_start at height axis_y, as segs bones named prefix1, prefix2, ...
    each hanging from the one before (the first from parent). Each piece is a rounded() section of radius(t) (t the
    fraction along), a little taller than wide toward the tip (taller); each bone is turned down by the angle that puts
    the chain's middle line at height(t) (the monitor's tail: dropping from the body until it lies on the ground). Each
    piece reaches back into the one before far enough to close the wedge its turn opens."""
    L = length / segs
    angles = []
    for i in range(segs):
        drop = height(i / segs) - height((i + 1) / segs)
        angles.append(math.degrees(math.asin(max(-0.9, min(0.9, drop / L)))))
    out, prev = [], 0.0
    for i in range(segs):
        z0, z1 = z_start + i * L, z_start + (i + 1) * L
        t = (i + 0.5) / segs
        r = radius(t)
        c = []
        back = r * 1.2 * math.tan(math.radians(abs(angles[i] - prev))) + 0.3     # close the joint's wedge
        rounded(c, 0.0, axis_y, r, r * (1 + taller * t), z0 - back, z1, part)
        name = f'{prefix}{i + 1}'
        out.append({'name': name, 'parent': parent, 'pivot': [0.0, axis_y, z0],
                    'rotation': pitch(angles[i] - prev), 'cubes': c})
        prev, parent = angles[i], name
    return out


# --- a round leg with clawed toes ---------------------------------------------------------------------------------------
# A leg plan (the settings; the monitor's LEG_PLANS are the approved examples):
#   'joints'  shoulder or hip, elbow or knee, wrist or ankle (the left side; the right is the mirror), model pixels;
#   'upper', 'lower'  each piece's radius along it ((fraction along, radius), ...): thick at the muscle, slimmer toward
#             the next joint; 'knob', 'wrist'  the radius of the round elbow or knee and of the wrist or ankle;
#   'hinge'   True for a leg that folds a long way at the knee (thigh and shin turn about one hinge line);
#   'turn'    how far the flat foot turns out (degrees); 'palm'  its width and length;
#   'toes'    (length, fan angle outward +) for each toe, inner to outer: as many as wanted;
#   'raise'   how far every toe lifts at the knuckle (degrees).
# A claw shape: steps of a hook from the toe's tip ((from, to) along it, width, bottom and top against the toe's middle
# line, paint part), each step quarter-pixel sized; claw_drop bends the whole claw down from its toe (degrees).
def leg_frames(s, plan, S, E, W):
    """The upper and lower pieces' turns for joints S, E, W (s = 1 left, -1 right; shared by the model and the
    clips)."""
    r1 = aim((s, 0, 0), vsub(E, S))                         # the upper part's own axis is straight out
    r2 = aim((0, -1, 0), vsub(W, E))                        # the lower part's is straight down
    if plan.get('hinge'):
        # A leg folding a long way at the knee: the thigh and shin share one hinge line there (the line across both),
        # so their boxes turn about it like a real knee instead of twisting against each other (the user's report on
        # the monitor: the hind leg looked broken). The ankle block then sits in the shin's line.
        d1, d2 = unit(vsub(E, S)), unit(vsub(W, E))
        h = unit(cross(d1, d2))
        x1 = [s * c for c in d1]
        r1 = from_axes(x1, cross(h, x1), h)
        y2 = [-c for c in d2]
        r2 = from_axes(cross(y2, h), y2, h)
    return r1, r2


def round_leg(kind, plan, s, side, parent, claw_shape, claw_drop, part='leg'):
    """One leg's bones (named <kind>_upper_<side>, _lower_, _foot_, _toe1_..., _claw1_...): an upper piece and a lower
    one aimed between its joints, a foot flat on the ground turned out, and the fanned toes, each raised a little at the
    knuckle with a claw hooking down from its tip to the ground (a claw is its own little bone so it can bend down
    while the toe lifts, and so the clips can flex it). s = 1 for the left leg, -1 for the right."""
    out = []
    (sx, sy, sz), (ex, ey, ez), (wx, wy, wz) = plan['joints']
    S, E, W = (s * sx, sy, sz), (s * ex, ey, ez), (s * wx, wy, wz)
    l1, l2 = vlen(vsub(E, S)), vlen(vsub(W, E))
    r1, r2 = leg_frames(s, plan, S, E, W)
    r3 = turn_y(-s * plan['turn'])                           # the foot: flat, turned out
    e_rest = (S[0] + s * l1, S[1], S[2])                     # the joints before the turns are applied
    w_rest = (e_rest[0], e_rest[1] - l2, e_rest[2])

    # Round pieces tapering from the muscle to the next joint, and a round ball at each joint a little bigger than the
    # ends meeting there, both pieces ending at its middle, so nothing pokes out at the bend.
    ey_ = e_rest[1]
    up, low = [], []
    limb(up, 0, S, S[0], S[0] + s * l1, plan['upper'], part, lead=1.0)
    ball(up, 0, e_rest, plan['knob'], part)                                              # elbow or knee
    limb(low, 1, e_rest, ey_, ey_ - l2, plan['lower'], part)
    pw, pl = plan['palm']
    g = -W[1]                                                # the ground, below the wrist
    fx, fy, fz = w_rest
    ankle = []
    ball(ankle, 1, w_rest, plan['wrist'], part)                                          # wrist or ankle
    if plan.get('hinge'):
        low += ankle
    foot = ([] if plan.get('hinge') else ankle) + [
            cube([fx - pw / 2, fy + g, fz - pl + 1.0], [fx + pw / 2, fy + g + 1.6, fz + 1.4], part),             # palm
            cube([fx - pw / 2 + 0.5, fy + g + 1.6, fz - pl + 1.6], [fx + pw / 2 - 0.5, fy + g + 2.4, fz + 1.2], part)]

    def name(piece):
        return f'{kind}_{piece}_{side}'
    out.append({'name': name('upper'), 'parent': parent, 'pivot': list(S), 'rotation': rot(r1), 'cubes': up})
    out.append({'name': name('lower'), 'parent': name('upper'), 'pivot': list(e_rest),
                'rotation': rot(mat_mul(transpose(r1), r2)), 'cubes': low})
    out.append({'name': name('foot'), 'parent': name('lower'), 'pivot': list(w_rest),
                'rotation': rot(mat_mul(transpose(r2), r3)), 'cubes': foot})
    n = len(plan['toes'])
    for i, (tl, fan) in enumerate(plan['toes']):
        tx = fx + s * (-pw / 2 + 0.55 + i * (pw - 1.1) / (n - 1))
        ty, tz = fy + g + 0.55, fz - pl + 1.2                # the knuckle, at the palm's front edge
        toe = [cube([tx - 0.55, ty - 0.55, tz - tl * 0.55], [tx + 0.55, ty + 0.55, tz + 0.4], part),
               cube([tx - 0.42, ty - 0.45, tz - tl], [tx + 0.42, ty + 0.4, tz - tl * 0.5], part)]
        cy, cz = ty + 0.05, tz - tl + 0.1                    # the claw's root, at the toe's tip
        claw = [cube([tx - w / 2, cy + lo, cz - z1], [tx + w / 2, cy + hi, cz - z0], p)
                for z0, z1, w, lo, hi, p in claw_shape]
        out.append({'name': name(f'toe{i + 1}'), 'parent': name('foot'), 'pivot': [tx, ty, tz],
                    'rotation': rot(mat_mul(turn_y(-s * fan), turn_x(plan['raise']))), 'cubes': toe})
        out.append({'name': name(f'claw{i + 1}'), 'parent': name(f'toe{i + 1}'), 'pivot': [tx, cy, cz],
                    'rotation': rot(turn_x(-claw_drop)), 'cubes': claw})
    return out


# --- pixel-art & fur texture helpers (Animal Maker Engine upgrade, 2026-11-23) -----------------------------------------
def hash3(ix, iy, iz):
    """Deterministic integer hash -> [0.0, 1.0) for crisp nearest-neighbor pixel-art grain and spots."""
    h = (ix * 374761393 + iy * 668265263 + iz * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65536.0


def fur_grain(x, y, z, scale=1.5, stretch=3.0, flow=(0.0, 0.0, 1.0)):
    """Directional fur-strand shade offset in [-1.0, +1.0]: stretched along flow so painted boxes read as sleek fur
    or mane locks instead of random static noise. Deterministic in 3D model coordinates."""
    fx, fy, fz = unit(flow)
    along = x * fx + y * fy + z * fz
    # Project onto two axes orthogonal to flow
    up = (0.0, 1.0, 0.0) if abs(fy) < 0.9 else (1.0, 0.0, 0.0)
    u = unit(cross(up, (fx, fy, fz)))
    v = cross((fx, fy, fz), u)
    pu = x * u[0] + y * u[1] + z * u[2]
    pv = x * v[0] + y * v[1] + z * v[2]
    ia = int(math.floor(along * scale / max(stretch, 0.25)))
    iu = int(math.floor(pu * scale))
    iv = int(math.floor(pv * scale))
    strand = hash3(iu, iv, ia) * 0.72 + hash3(iu, iv, ia + 1) * 0.28
    fine = hash3(int(math.floor(x * scale * 2.0)), int(math.floor(y * scale * 2.0)), int(math.floor(z * scale * 2.0)))
    return (strand * 0.78 + fine * 0.22) * 2.0 - 1.0


def stamp_2d(grid, palette, u, v, default=None):
    """Crisp 2D pixel-art stamp lookup (u, v in [0, 1], v down from top): grid is a list of equal-length strings,
    palette maps each character to an (r, g, b) or (r, g, b, a) colour; '.' or unmapped chars return default."""
    if not grid or u < 0.0 or u >= 1.0 or v < 0.0 or v >= 1.0:
        return default
    row = grid[min(len(grid) - 1, int(v * len(grid)))]
    ch = row[min(len(row) - 1, int(u * len(row)))]
    return palette.get(ch, default)


# --- sculpted organic parts: layered mane/fur, padded feline paws, roaring mouth ---------------------------------------
def mane_layer(cubes, rings, part='mane', style='swept', flare_deg=18.0, drape_deg=8.0, jitter=0.14, seed=0):
    """Builds layered fur/mane lock clusters around contoured rings (crown, cheek ruff, chest fall, shoulder cape).

    Each ring in `rings` is a dict:
        cx, cy, cz  ring centre in model pixels (default cx=0)
        rx, ry      ellipse radii across X (width) and Y (height)
        n           number of locks around the arc
        a0, a1      arc start & end degrees (0 = top +Y, +90 = left +X, 180 = bottom -Y, -90 = right -X; default -180..180)
        w, d, l     lock width (tangential), thickness (radial), length (back toward +Z)
        layer       optional 0.0..1.0 depth tag (0 inner/crown -> 1 outer/chest) for painter colour cascades
        flare       optional override of flare_deg for this ring
        drape       optional override of drape_deg for this ring
        part        optional paint part override
        closed      True for full 360 rings (avoids duplicating lock at a0==a1+360; default auto-detected)

    style='swept'   uses exact right-handed 3D frames so locks flow backward (+Z) and flare cleanly with mirror symmetry.
    style='stepped' places pure 90-degree Minecraft cubes with tiny depth staggers to prevent Z-fighting.
    Returns the list of created lock cubes (each tagged with _layer, _ring, _lock, _angle for rich shading)."""
    created = []
    for ri, ring in enumerate(rings):
        cx = ring.get('cx', 0.0)
        cy = ring['cy']
        cz = ring['cz']
        rx = ring['rx']
        ry = ring['ry']
        n = max(1, int(ring['n']))
        a0 = ring.get('a0', -180.0)
        a1 = ring.get('a1', 180.0)
        w = ring['w']
        d = ring['d']
        l = ring['l']
        layer = ring.get('layer', ri / max(1, len(rings) - 1))
        rpart = ring.get('part', part)
        r_flare = ring.get('flare', flare_deg)
        r_drape = ring.get('drape', drape_deg)
        closed = ring.get('closed', abs((a1 - a0) - 360.0) < 1e-3)
        for k in range(n):
            frac = (k / n) if closed else (0.5 if n == 1 else k / (n - 1))
            ang_deg = a0 + (a1 - a0) * frac
            ang = math.radians(ang_deg)
            nx, ny = math.sin(ang), math.cos(ang)
            tx, ty = math.cos(ang), -math.sin(ang)
            # Symmetric jitter across the left/right midline so locks look organic yet balanced
            sym_key = int(round(abs(ang_deg) * 10))
            j = (hash3(sym_key, ri + seed * 17, 7) - 0.5) * 2.0 * jitter
            eps = ((k % 3) - 1) * 0.025  # anti-Z-fighting stagger
            px = cx + (rx + eps + j * 0.6) * nx
            py = cy + (ry + eps + j * 0.6) * ny
            pz = cz + j * 0.5
            lw = max(0.4, w * (1.0 + j * 0.25))
            ld = max(0.4, d * (1.0 + j * 0.2))
            ll = max(0.6, l * (1.0 + j * 0.35))
            meta = {'_layer': round(layer, 3), '_ring': ri, '_lock': k, '_angle': round(ang_deg, 1)}
            if style == 'stepped':
                hx = 0.5 * (abs(tx) * lw + abs(nx) * ld)
                hy = 0.5 * (abs(ty) * lw + abs(ny) * ld)
                # Step chest/lower locks slightly forward-down and crown locks cleanly back
                c = cube([px - hx, py - hy, pz - ll * 0.22], [px + hx, py + hy, pz + ll * 0.78], rpart)
                c.update(meta)
            else:
                fl = math.radians(r_flare)
                # Gentle downward drape stronger on sides/lower chest than on the very top crown
                dr = math.radians(r_drape) * (0.25 + 0.75 * max(0.0, 1.0 - max(0.0, ny)))
                lz = unit([nx * math.sin(fl), ny * math.sin(fl) - math.sin(dr), math.cos(fl)])
                dot_n = nx * lz[0] + ny * lz[1]
                ly_raw = [nx - dot_n * lz[0], ny - dot_n * lz[1], -dot_n * lz[2]]
                ly = unit(ly_raw) if vlen(ly_raw) > 1e-6 else [0.0, 1.0, 0.0]
                lx = unit(cross(ly, lz))
                R = from_axes(lx, ly, lz)
                lo = [px - lw * 0.5, py - ld * 0.5, pz - ll * 0.2]
                hi = [px + lw * 0.5, py + ld * 0.5, pz + ll * 0.8]
                c = rot_cube(lo, hi, rpart, rotation=rot(R), pivot=[px, py, pz], **meta)
            cubes.append(c)
            created.append(c)
    return created


def padded_paw(cubes, cx, ground_y, cz, width, length, height, toes=4, claws=True,
               part='paw', claw_part='claw', pad_part='paw_pad', detailed=True):
    """Builds a chunky sculpted feline/mammal paw centred at (cx, ground_y, cz) pointing toward -Z:
    wrist/heel block, arched metacarpal bridge, distinct curved toe knuckles (inner toes slightly forward),
    optional semi-retracted dark claw tips, and underside paw pads (heel pad + toe pads)."""
    created = []
    hw = width * 0.5
    pad_h = 0.35 if detailed else 0.0
    # 1. Rear heel / wrist cushion
    c_heel = cube([cx - hw * 0.80, ground_y + pad_h, cz - length * 0.10],
                  [cx + hw * 0.80, ground_y + height, cz + length * 0.42], part)
    created.append(c_heel)
    # 2. Arched metacarpal bridge
    c_arch = cube([cx - hw * 0.92, ground_y + pad_h, cz - length * 0.44],
                  [cx + hw * 0.92, ground_y + height * 0.84, cz + length * 0.06], part)
    created.append(c_arch)
    # 3. Underside central metacarpal pad (flush on ground_y)
    if detailed:
        created.append(cube([cx - hw * 0.64, ground_y, cz - length * 0.24],
                            [cx + hw * 0.64, ground_y + pad_h + 0.05, cz + length * 0.26], pad_part))
    # 4. Sculpted toe knuckles + toe pads + optional dark claws
    toe_w = (width * 0.94) / max(1, toes)
    for i in range(toes):
        frac = 0.0 if toes == 1 else (i / (toes - 1) - 0.5) * 2.0  # -1..+1 across paw
        inner = 1.0 - abs(frac)                                     # 1 for centre toes, 0 for outer toes
        tx = cx + frac * (hw - toe_w * 0.48)
        t_front = cz - length * (0.62 + 0.14 * inner)
        t_back = cz - length * 0.24
        t_h = height * (0.56 + 0.10 * inner)
        tw_half = toe_w * 0.45
        created.append(cube([tx - tw_half, ground_y + pad_h * 0.85, t_front],
                            [tx + tw_half, ground_y + t_h, t_back], part))
        if detailed:
            created.append(cube([tx - tw_half * 0.72, ground_y, t_front + 0.25],
                                [tx + tw_half * 0.72, ground_y + pad_h, t_back - 0.15], pad_part))
        if claws:
            cw = max(0.28, tw_half * 0.42)
            created.append(cube([tx - cw, ground_y + 0.18, t_front - length * 0.12],
                                [tx + cw, ground_y + t_h * 0.52, t_front + 0.22], claw_part))
    cubes.extend(created)
    return created


def feline_mouth(upper_cubes, jaw_cubes, tongue_cubes, cx=0.0, y_palate=0.0, z_hinge=0.0, z_tip=-5.0,
                 width=4.0, fang_len=1.3, upper_part='mouth_inner', jaw_part='mouth_inner',
                 tooth_part='tooth', tongue_part='tongue', tongue_tip_cubes=None, detailed=False):
    """Builds a roaring 3D feline mouth cavity (recessed upper palate, lower jaw floor, gleaming canine fangs
    + incisors + optional cheek carnassials & dark gumlines, and a fleshy 2-bone articulated tongue)
    proportioned to hide cleanly inside a closed muzzle."""
    hw = width * 0.5
    length = abs(z_hinge - z_tip)
    if not detailed:
        # Backwards-compatible lean feline mouth
        upper_cubes.append(cube([cx - hw * 0.88, y_palate, z_tip + 0.35],
                                [cx + hw * 0.88, y_palate + 0.7, z_hinge - 0.15], upper_part))
        fx = hw * 0.64
        fw = max(0.32, width * 0.11)
        fz = z_tip + max(0.45, length * 0.14)
        for s in (-1, 1):
            upper_cubes.append(cube([cx + s * fx - fw, y_palate - fang_len, fz - fw * 0.9],
                                    [cx + s * fx + fw, y_palate + 0.15, fz + fw * 0.9], tooth_part))
        upper_cubes.append(cube([cx - fx + fw, y_palate - fang_len * 0.42, fz - fw * 0.7],
                                [cx + fx - fw, y_palate + 0.1, fz + fw * 0.6], tooth_part))
        jaw_cubes.append(cube([cx - hw * 0.80, y_palate - 0.85, z_tip + 0.55],
                              [cx + hw * 0.80, y_palate - 0.25, z_hinge - 0.15], jaw_part))
        lfx = hw * 0.50
        lfz = fz + max(0.35, fw * 1.1)
        for s in (-1, 1):
            jaw_cubes.append(cube([cx + s * lfx - fw * 0.85, y_palate - 0.35, lfz - fw * 0.8],
                                  [cx + s * lfx + fw * 0.85, y_palate + fang_len * 0.72, lfz + fw * 0.8], tooth_part))
        jaw_cubes.append(cube([cx - lfx + fw * 0.85, y_palate - 0.35, lfz - fw * 0.6],
                              [cx + lfx - fw * 0.85, y_palate + fang_len * 0.28, lfz + fw * 0.55], tooth_part))
        tw = hw * 0.56
        z_mid = (z_hinge + z_tip) * 0.5
        tongue_cubes.append(cube([cx - tw, y_palate - 0.45, z_mid],
                                 [cx + tw, y_palate + 0.12, z_hinge - 0.35], tongue_part))
        tongue_cubes.append(cube([cx - tw * 0.82, y_palate - 0.42, z_tip + 0.95],
                                 [cx + tw * 0.82, y_palate + 0.05, z_mid + 0.2], tongue_part))
        return [cx, y_palate - 0.12, z_mid]

    # --- DETAILED SCULPTED BIG-CAT MOUTH (palate, dark throat, gum rims, 2-tier curved fangs, carnassials, big 2-bone tongue) ---
    # 1. Ridged upper palate + deep dark throat backdrop + dark pigmented upper gum rims
    upper_cubes.append(cube([cx - hw * 0.90, y_palate - 0.04, z_tip + 0.30],
                            [cx + hw * 0.90, y_palate + 0.65, z_hinge - 0.10], 'mouth_palate'))
    upper_cubes.append(cube([cx - hw * 0.76, y_palate - 1.15, z_hinge - 0.85],
                            [cx + hw * 0.76, y_palate + 0.52, z_hinge - 0.08], 'mouth_throat'))
    for s in (-1, 1):
        upper_cubes.append(cube([cx + s * hw * 0.68, y_palate - 0.26, z_tip + 0.42],
                                [cx + s * hw * 0.92, y_palate + 0.14, z_hinge - 0.35], 'mouth_gum'))
    upper_cubes.append(cube([cx - hw * 0.74, y_palate - 0.22, z_tip + 0.28],
                            [cx + hw * 0.74, y_palate + 0.14, z_tip + 0.76], 'mouth_gum'))

    # 2. Sculpted 2-tier recurved upper canines + 6-tooth incisor row + cheek carnassial teeth
    fx = hw * 0.66
    fw = max(0.30, width * 0.105)
    fz = z_tip + max(0.55, length * 0.14)
    for s in (-1, 1):
        # Thick ivory canine base + tapered sharp recurved tip
        upper_cubes.append(rot_cube([cx + s * fx - fw, y_palate - fang_len * 0.68, fz - fw * 0.95],
                                    [cx + s * fx + fw, y_palate + 0.10, fz + fw * 0.95], tooth_part,
                                    rotation=[7.0, 0.0, s * -4.0]))
        upper_cubes.append(rot_cube([cx + s * fx - fw * 0.62, y_palate - fang_len * 1.12, fz - fw * 0.58 + 0.08],
                                    [cx + s * fx + fw * 0.62, y_palate - fang_len * 0.50, fz + fw * 0.58 + 0.08], tooth_part,
                                    rotation=[12.0, 0.0, s * -3.0]))
        # Back cheek carnassials (visible along the open jaw side profile in roars!)
        for k_m, z_off in enumerate((length * 0.38, length * 0.62)):
            mz = z_tip + z_off
            mh = fang_len * (0.44 if k_m == 0 else 0.36)
            upper_cubes.append(cube([cx + s * (hw * 0.76) - fw * 0.52, y_palate - mh, mz - fw * 0.85],
                                    [cx + s * (hw * 0.76) + fw * 0.52, y_palate + 0.05, mz + fw * 0.85], tooth_part))
    upper_cubes.append(cube([cx - fx + fw * 0.95, y_palate - fang_len * 0.40, fz - fw * 0.65],
                            [cx + fx - fw * 0.95, y_palate + 0.06, fz + fw * 0.50], 'incisor'))

    # 3. Lower jaw dark inner floor + dark pigmented lower gum rims
    jaw_cubes.append(cube([cx - hw * 0.82, y_palate - 0.86, z_tip + 0.52],
                          [cx + hw * 0.82, y_palate - 0.30, z_hinge - 0.12], jaw_part))
    for s in (-1, 1):
        jaw_cubes.append(cube([cx + s * hw * 0.62, y_palate - 0.45, z_tip + 0.58],
                              [cx + s * hw * 0.84, y_palate - 0.12, z_hinge - 0.35], 'mouth_gum'))
    # Sculpted 2-tier lower canines + lower incisors + cheek premolars
    lfx = hw * 0.50
    lfz = fz + max(0.40, fw * 1.2)
    for s in (-1, 1):
        jaw_cubes.append(rot_cube([cx + s * lfx - fw * 0.86, y_palate - 0.36, lfz - fw * 0.82],
                                  [cx + s * lfx + fw * 0.86, y_palate + fang_len * 0.42, lfz + fw * 0.82], tooth_part,
                                  rotation=[-8.0, 0.0, s * 4.0]))
        jaw_cubes.append(rot_cube([cx + s * lfx - fw * 0.52, y_palate + fang_len * 0.28, lfz - fw * 0.48 + 0.08],
                                  [cx + s * lfx + fw * 0.52, y_palate + fang_len * 0.80, lfz + fw * 0.48 + 0.08], tooth_part,
                                  rotation=[-12.0, 0.0, s * 3.0]))
        mz = z_tip + length * 0.50
        jaw_cubes.append(cube([cx + s * (hw * 0.68) - fw * 0.46, y_palate - 0.34, mz - fw * 0.78],
                              [cx + s * (hw * 0.68) + fw * 0.46, y_palate + fang_len * 0.16, mz + fw * 0.78], tooth_part))
    jaw_cubes.append(cube([cx - lfx + fw * 0.84, y_palate - 0.36, lfz - fw * 0.58],
                          [cx + lfx - fw * 0.84, y_palate + fang_len * 0.26, lfz + fw * 0.46], 'incisor'))

    # 4. BIG fleshy 2-bone pink tongue (wide thick muscular base + broad curling front tip!)
    tw = hw * 0.72
    z_mid = z_hinge - length * 0.46
    # Base tongue (rounded thick 2-layer cross-section)
    tongue_cubes.append(cube([cx - tw, y_palate - 0.54, z_mid - 0.18],
                             [cx + tw, y_palate + 0.06, z_hinge - 0.26], tongue_part))
    tongue_cubes.append(cube([cx - tw * 0.82, y_palate - 0.20, z_mid - 0.12],
                             [cx + tw * 0.82, y_palate + 0.26, z_hinge - 0.34], tongue_part))
    # Front articulating tongue_tip (broad fleshy licking/lapping blade!)
    tip_tgt = tongue_tip_cubes if tongue_tip_cubes is not None else tongue_cubes
    tip_z0 = z_tip + max(0.75, length * 0.18)
    tip_mid = (z_mid + tip_z0) * 0.5
    tip_tgt.append(cube([cx - tw * 0.88, y_palate - 0.48, tip_mid - 0.15],
                        [cx + tw * 0.88, y_palate + 0.14, z_mid + 0.24], tongue_part))
    tip_tgt.append(cube([cx - tw * 0.68, y_palate - 0.42, tip_z0],
                        [cx + tw * 0.68, y_palate + 0.08, tip_mid + 0.18], tongue_part))
    return [cx, y_palate - 0.16, z_mid]


# --- bird plumage & raptor anatomy (Animal Maker Engine Fliers upgrade, 2026-11-25) ----------------------------------
def feather_grain(x, y, z, scale=2.0, flow=(0.0, 0.0, 1.0), bar_freq=0.0, shaft_pos=None):
    """Directional feather barbule & optional raptor barring offset in [-1.0, +1.0].
    Deterministic in 3D coordinates: creates subtle V-angled barbules along `flow`, optional transverse dark/light
    barring (`bar_freq` cycles per model pixel along flow), and an optional central rachis shaft accent."""
    fx, fy, fz = unit(flow)
    along = x * fx + y * fy + z * fz
    up = (0.0, 1.0, 0.0) if abs(fy) < 0.9 else (1.0, 0.0, 0.0)
    u = unit(cross(up, (fx, fy, fz)))
    v = cross((fx, fy, fz), u)
    pu = x * u[0] + y * u[1] + z * u[2]
    pv = x * v[0] + y * v[1] + z * v[2]
    # V-chevron slant mimics barbs angling backward off the central rachis shaft
    across = abs(pu - (shaft_pos if shaft_pos is not None else 0.0))
    chevron = along - across * 0.65
    ia = int(math.floor(chevron * scale * 0.75))
    iu = int(math.floor(pu * scale * 1.4))
    iv = int(math.floor(pv * scale))
    barb = hash3(iu, iv, ia) * 0.70 + hash3(iu, iv, ia + 1) * 0.30
    fine = hash3(int(math.floor(x * scale * 2.2)), int(math.floor(y * scale * 2.2)), int(math.floor(z * scale * 2.2)))
    val = (barb * 0.76 + fine * 0.24) * 2.0 - 1.0
    if bar_freq > 1e-6:
        bar = math.sin(along * bar_freq * 2.0 * math.pi)
        val = max(-1.0, min(1.0, val * 0.55 + bar * 0.55))
    if shaft_pos is not None and across < 0.28 / max(0.5, scale * 0.5):
        val = min(1.0, val + 0.32)
    return val


def feather_fan(cubes, origin, count, length, width, thickness=0.35, spread_deg=55.0, sweep_deg=0.0,
                camber_deg=6.0, pitch_deg=0.0, axis='tail', side=1, taper=0.22, slot_gap=0.0,
                stagger=0.03, part='feather', tip_part=None, layer=0.0):
    """Builds an overlapping fan of sculpted bird feathers with anti-Z-fighting stagger and per-feather metadata.

    axis='tail'   fans across X pointing backward (+Z): tail fans, rump coverts.
    axis='wing'   fans outward along side*X and backward (+Z): slotted eagle primaries, secondaries, wing coverts.
    axis='crest'  fans upward/backward (+Y/+Z) from crown: Martial Eagle occipital crest, Secretarybird quills.

    Every feather cube carries `_feather_idx`, `_feather_n`, `_feather_frac` (0..1), `_feather_layer`, `_feather_side`
    so the painter can render shafts, raptor barring, scalloped edges, and dark subterminal tips cleanly."""
    created = []
    ox, oy, oz = origin
    n = max(1, int(count))
    for i in range(n):
        frac = 0.5 if n == 1 else i / (n - 1)           # 0..1 across the fan
        sym_f = (frac - 0.5) * 2.0                      # -1..+1 centred
        edge_taper = 1.0 - taper * (sym_f * sym_f if axis == 'tail' else abs(frac - 0.35) / 0.65)
        fl = max(0.6, length * max(0.45, edge_taper))
        fw = max(0.35, width * (1.0 - 0.14 * abs(sym_f)))
        ft = max(0.18, thickness)
        eps = ((i % 3) - 1) * stagger + i * (stagger * 0.35)
        meta = {'_feather_idx': i, '_feather_n': n, '_feather_frac': round(frac, 3),
                '_feather_layer': round(layer, 3), '_feather_side': side}
        fpart = tip_part if (tip_part and axis == 'wing' and frac > 0.65) else part

        if axis == 'tail':
            yaw = sym_f * (spread_deg * 0.5)
            pit = pitch_deg + camber_deg * (1.0 - sym_f * sym_f)
            roll = sym_f * camber_deg * 0.35
            px = ox + sym_f * (slot_gap * max(1, n - 1) * 0.5)
            py = oy + eps
            pz = oz
            lo = [px - fw * 0.5, py - ft * 0.5, pz]
            hi = [px + fw * 0.5, py + ft * 0.5, pz + fl]
            c = rot_cube(lo, hi, fpart, rotation=[-pit, yaw, roll], pivot=[px, py, pz], **meta)
        elif axis == 'crest':
            yaw = sym_f * (spread_deg * 0.5)
            pit = pitch_deg + (1.0 - abs(sym_f)) * camber_deg
            px = ox + sym_f * (width * 0.45 * max(1, n - 1) * 0.35)
            py = oy + eps
            pz = oz + abs(sym_f) * 0.25
            lo = [px - fw * 0.5, py - ft * 0.5, pz]
            hi = [px + fw * 0.5, py + ft * 0.5, pz + fl]
            c = rot_cube(lo, hi, fpart, rotation=[pit, yaw, 0.0], pivot=[px, py, pz], **meta)
        else:  # axis == 'wing': feather extends along +Z (trailing) and fans outward toward side*X
            yaw = side * (sweep_deg + frac * spread_deg)
            pit = pitch_deg - camber_deg * (0.4 + 0.6 * frac)
            roll = side * (camber_deg * 0.45 * frac)
            px = ox + side * (i * (fw * 0.55 + slot_gap))
            py = oy + eps
            pz = oz + (1.0 - frac) * 0.25
            lo = [px - fw * 0.5, py - ft * 0.5, pz]
            hi = [px + fw * 0.5, py + ft * 0.5, pz + fl]
            c = rot_cube(lo, hi, fpart, rotation=[-pit, yaw, roll], pivot=[px, py, pz], **meta)
        cubes.append(c)
        created.append(c)
    return created


# --- Reusable Bird Beak & Eye Systems (Animal Maker Engine — Fliers, 2026-11-25) --------------------------------------
BIRD_BEAK_PRESETS = {
    # (crown_slope, hook_drop, hook_pow, keel_ratio, cere_frac, festoon, segments, tip_w_frac, jaw_drop)
    'raptor_hook':     (0.06, 0.28, 2.85, 0.52, 0.30, 0.08, 6, 0.14, 0.06),  # Eagles, hawks, falcons, vultures, owls
    'straight_spear':  (0.06, 0.02, 1.50, 0.56, 0.14, 0.00, 4, 0.10, 0.02),  # Cranes, herons, storks, kingfishers
    'curved_scimitar': (0.12, 0.44, 1.85, 0.54, 0.16, 0.00, 6, 0.12, 0.30),  # Hornbills, ibises, bee-eaters, sunbirds
    'conical_seed':    (0.18, 0.06, 1.75, 0.62, 0.12, 0.04, 4, 0.16, 0.04),  # Weavers, finches, oxpeckers, sparrows
    'bent_filter':     (0.10, 0.72, 3.00, 0.66, 0.24, 0.00, 6, 0.26, 0.54),  # Flamingos, spoonbills
}


def bird_beak(upper_cubes, jaw_cubes, tongue_cubes, cx=0.0, y_base=0.0, z_base=0.0,
              length=4.1, width=2.45, height=2.95, style='raptor_hook',
              arch=None, hook_drop=None, hook_pow=None, keel_ratio=None, cere_frac=None,
              festoon=None, segments=None, tip_w_frac=None, jaw_drop=None, hook_curl=0.18,
              cere_part='cere', beak_part='beak', tip_part='beak_tip',
              inner_part='mouth_inner', tongue_part='tongue', nostril_part='nostril'):
    """Reusable arc-length spline, keeled-cross-section bird beak builder pointing toward -Z.

    Works across bird families via `style` presets ('raptor_hook', 'straight_spear',
    'curved_scimitar', 'conical_seed', 'bent_filter') or explicit overrides:
      - True arc-length-equalized curve sampling so the curved hook bends smoothly across multiple short
        tapered segments instead of one long blunt rod (ZERO hanging 'nob' / ZERO tip overhang!).
      - Flush forehead -> sloped keeled cere -> bold high-arched culmen -> tight recurved eagle tip.
      - Keeled inverted-V cross-section (deep powerful curved tomium cutting edges + narrow dorsal culmen ridge).
      - Sleek angled recessed oval nares (nostrils) on upper cere flanks.
      - Matching tapered nested lower mandible + 100%-hidden-at-rest palate & tongue (passes hidden_at_rest).
    Returns (jaw_pivot, tongue_pivot)."""
    p = BIRD_BEAK_PRESETS.get(style, BIRD_BEAK_PRESETS['raptor_hook'])
    c_slope  = (height * p[0]) if arch is None else arch
    h_drop   = (height * p[1]) if hook_drop is None else hook_drop
    h_pow    = p[2] if hook_pow is None else hook_pow
    k_rat    = p[3] if keel_ratio is None else keel_ratio
    c_frac   = p[4] if cere_frac is None else cere_frac
    fest     = (height * p[5]) if festoon is None else festoon
    n_seg    = max(3, int(p[6] if segments is None else segments))
    tw_frac  = p[7] if tip_w_frac is None else tip_w_frac
    j_drop   = (height * p[8]) if jaw_drop is None else jaw_drop

    hw = width * 0.5
    cere_l = length * c_frac
    z_cere = z_base - cere_l

    # --- 1. Sculpted sloped cere (2-tier keeled sheath flush with culmen top — ZERO vertical cliff!) ---
    cere_y_front = y_base + height * 0.94
    # Lower broader cere cheek sheath (embeds into skull +Z and wraps cleanly onto maxilla sides)
    upper_cubes.append(rot_cube(
        [cx - hw * 1.00, y_base - height * 0.02, z_cere - 0.14],
        [cx + hw * 1.00, y_base + height * 0.64, z_base + 0.72],
        cere_part, rotation=[4.0, 0.0, 0.0], pivot=[cx, y_base + height * 0.30, z_cere],
    ))
    # Upper narrower keeled cere bridge sloping smoothly down from forehead (+Z) to exact cere_y_front (-Z)
    upper_cubes.append(rot_cube(
        [cx - hw * 0.68, y_base + height * 0.44, z_cere - 0.10],
        [cx + hw * 0.68, cere_y_front, z_base + 0.78],
        cere_part, rotation=[5.5, 0.0, 0.0], pivot=[cx, cere_y_front, z_cere],
    ))
    # Sleek crisp angled oval nostril slits (nares) recessed cleanly into upper-front cere sides
    for s in (-1, 1):
        nx0 = cx + s * hw * 0.84
        nx1 = cx + s * (hw * 1.00 + 0.04)
        nz0 = z_cere + cere_l * 0.18
        nz1 = z_cere + cere_l * 0.68
        upper_cubes.append(rot_cube(
            [min(nx0, nx1), y_base + height * 0.48, nz0],
            [max(nx0, nx1), y_base + height * 0.66, nz1],
            nostril_part, rotation=[16.0, s * -6.0, 0.0],
            pivot=[cx + s * hw * 0.92, y_base + height * 0.57, (nz0 + nz1) * 0.5],
        ))

    # --- 2. Arc-Length-Equalized Smooth Curved Aquiline Maxilla (ZERO hanging rod / ZERO tip overhang!) ---
    beak_l = length - cere_l

    def _raw_profile(u):
        uc = max(0.0, min(1.0, u))
        # Smooth forward march curving cleanly INWARD/BACKWARD at the raptor hook point!
        curl = hook_curl * (max(0.0, (uc - 0.52) / 0.48) ** 2.1) * (h_drop / max(0.5, height * 0.35))
        z = z_cere - beak_l * (u - curl)
        # Smooth continuous dorsal culmen arch starting flush at cere_y_front -> plunging cleanly into curved hook!
        y_top = cere_y_front - c_slope * uc - (height * 0.94 - c_slope + h_drop) * (uc ** h_pow)
        # Strong level cutting-edge tomium with subtle raptor festoon curve tapering cleanly into pointed tip!
        fest_bump = fest * math.sin(max(0.0, min(1.0, (uc - 0.06) / 0.56)) * math.pi)
        y_bot = y_base + height * 0.04 - fest_bump - (h_drop + height * 0.04) * (uc ** (h_pow + 0.55))
        # Taper vertical thickness crisply down to a razor eagle point at uc=1 (no blunt club tip!)
        min_thick = max(0.14, height * (0.045 + 0.52 * ((1.0 - uc) ** 1.10)))
        if y_top - y_bot < min_thick:
            y_bot = y_top - min_thick
        # Smooth lateral taper from cere width to sharp pointed blade tip
        w_half = hw * (tw_frac + (0.94 - tw_frac) * ((1.0 - uc) ** 0.88))
        return z, y_top, y_bot, w_half

    # Re-parameterize dorsal-centerline by true arc length so curved hook gets dense short segments!
    N_TAB = 64
    tab_u = [k / N_TAB for k in range(N_TAB + 1)]
    tab_s = [0.0]
    prev_z, prev_yt, prev_yb, _ = _raw_profile(0.0)
    prev_y = (prev_yt + prev_yb) * 0.5
    for k in range(1, N_TAB + 1):
        zk, ytk, ybk, _ = _raw_profile(tab_u[k])
        yk = (ytk + ybk) * 0.5
        tab_s.append(tab_s[-1] + math.hypot(zk - prev_z, yk - prev_y))
        prev_z, prev_y = zk, yk
    total_s = max(1e-4, tab_s[-1])

    def _u_at_arc(frac):
        target = max(0.0, min(1.0, frac)) * total_s
        for k in range(1, N_TAB + 1):
            if tab_s[k] >= target:
                ds = max(1e-6, tab_s[k] - tab_s[k - 1])
                t = (target - tab_s[k - 1]) / ds
                return tab_u[k - 1] + t * (tab_u[k] - tab_u[k - 1])
        return 1.0

    for i in range(n_seg):
        f0 = i / n_seg
        f1 = (i + 1) / n_seg
        u0 = -0.05 if i == 0 else _u_at_arc(f0)
        u1 = _u_at_arc(f1)
        um = _u_at_arc((f0 + f1) * 0.5)
        z0, yt0, yb0, w0 = _raw_profile(u0)
        z1, yt1, yb1, w1 = _raw_profile(u1)
        zm, ytm, ybm, wm = _raw_profile(um)
        yc0, yc1 = (yt0 + yb0) * 0.5, (yt1 + yb1) * 0.5
        dz = z0 - z1
        dy_c = yc1 - yc0
        dy_t = yt1 - yt0
        seg_len = math.hypot(dz, dy_c)
        # Allow steep downward/inward hook angles (up to ~88 deg) so the tip curves back like a real eagle!
        pitch_c = max(2.0, math.degrees(math.atan2(-dy_c, dz)))
        pitch_t = max(2.0, math.degrees(math.atan2(-dy_t, dz)))
        thick = max(0.16, ytm - ybm)
        # Overlap backward cleanly into previous segment, NEVER overhang past the final tip!
        back_olap = max(0.12, seg_len * 0.24)
        front_olap = 0.0 if i == n_seg - 1 else max(0.10, seg_len * 0.18)
        part_i = tip_part if f1 >= 0.58 else beak_part
        # Shift center slightly backward when front_olap < back_olap so front face stops EXACTLY at z1/yc1!
        shift = (back_olap - front_olap) * 0.5
        half_l = seg_len * 0.5 + (back_olap + front_olap) * 0.5
        piv = [cx, (yc0 + yc1) * 0.5, (z0 + z1) * 0.5]
        seg_meta = {'_beak_f': round((f0 + f1) * 0.5, 3)}

        # Lower wider deep cutting-edge cheeks (tomium blade)
        lo_h = thick * (0.64 if i < n_seg - 1 else 0.85)
        upper_cubes.append(rot_cube(
            [cx - wm, piv[1] - thick * 0.50, piv[2] - half_l + shift],
            [cx + wm, piv[1] - thick * 0.50 + lo_h, piv[2] + half_l + shift],
            part_i, rotation=[round(pitch_c, 2), 0.0, 0.0], pivot=piv, **seg_meta,
        ))
        # Upper narrower dorsal culmen keel aligned to exact dorsal ridge slope!
        if i < n_seg - 1:
            kw = max(0.16, wm * k_rat)
            tpiv = [cx, (yt0 + yt1) * 0.5, (z0 + z1) * 0.5]
            tseg = math.hypot(dz, dy_t)
            tback = max(0.10, tseg * 0.22)
            tfront = max(0.08, tseg * 0.16)
            tshift = (tback - tfront) * 0.5
            thalf = tseg * 0.5 + (tback + tfront) * 0.5
            upper_cubes.append(rot_cube(
                [cx - kw, tpiv[1] - thick * 0.54, tpiv[2] - thalf + tshift],
                [cx + kw, tpiv[1] + 0.02, tpiv[2] + thalf + tshift],
                part_i, rotation=[round(pitch_t, 2), 0.0, 0.0], pivot=tpiv, **seg_meta,
            ))

    # Recessed dark upper palate roof (narrowed & shortened so ZERO pink EVER pokes through closed beak!)
    upper_cubes.append(cube(
        [cx - hw * 0.40, y_base + height * 0.12, z_cere - beak_l * 0.30],
        [cx + hw * 0.40, y_base + height * 0.32, z_base + 0.05],
        inner_part,
    ))

    # --- 3. Sleek Tapered Nested Lower Mandible (seals 100% cleanly inside upper rim, slender tip when open!) ---
    jaw_piv = [cx, y_base + height * 0.04, z_base - 0.05]
    jaw_len = length * 0.65
    n_j = 2 if n_seg <= 4 else 3
    for ji in range(n_j):
        t0, t1 = ji / n_j, (ji + 1) / n_j
        tm = (t0 + t1) * 0.5
        jz0 = z_base - jaw_len * t0
        jz1 = z_base - jaw_len * t1
        jy0 = y_base - height * 0.04 - j_drop * (t0 ** 2.2)
        jy1 = y_base - height * 0.04 - j_drop * (t1 ** 2.2)
        jw = hw * (0.72 * (1.0 - 0.60 * tm))
        jh = max(0.28, height * (0.30 * (1.0 - 0.45 * tm)))
        jlen = math.hypot(jz0 - jz1, jy1 - jy0)
        jpit = math.degrees(math.atan2(-(jy1 - jy0), max(1e-4, jz0 - jz1)))
        jpv = [cx, (jy0 + jy1) * 0.5, (jz0 + jz1) * 0.5]
        jol = max(0.10, jlen * 0.14)
        jfront = 0.0 if ji == n_j - 1 else jol
        jshift = (jol - jfront) * 0.5
        jhalf = jlen * 0.5 + (jol + jfront) * 0.5
        jaw_cubes.append(rot_cube(
            [cx - jw, jpv[1] - jh * 0.60, jpv[2] - jhalf + jshift],
            [cx + jw, jpv[1] + jh * 0.40, jpv[2] + jhalf + jshift],
            beak_part if tm < 0.62 else tip_part,
            rotation=[round(jpit, 2), 0.0, 0.0], pivot=jpv,
        ))
    jaw_cubes.append(cube(
        [cx - hw * 0.36, y_base - height * 0.08, z_base - jaw_len * 0.60],
        [cx + hw * 0.36, y_base + height * 0.06, z_base - 0.08],
        inner_part,
    ))

    # --- 4. Slender Raptor Tongue (completely sealed inside closed beak!) ---
    tongue_piv = [cx, y_base - height * 0.01, z_base - 0.25]
    tongue_cubes.append(cube(
        [cx - hw * 0.26, y_base - height * 0.08, z_base - jaw_len * 0.52],
        [cx + hw * 0.26, y_base + height * 0.05, z_base - 0.28],
        tongue_part,
    ))
    return jaw_piv, tongue_piv


def raptor_beak(upper_cubes, jaw_cubes, tongue_cubes, cx=0.0, y_base=0.0, z_base=0.0, length=4.5, width=2.4,
                height=2.6, hook_drop=1.5, cere_frac=0.30, cere_part='cere', beak_part='beak',
                tip_part='beak_tip', inner_part='mouth_inner', tongue_part='tongue', nostril_part='nostril'):
    """Backwards-compatible raptor preset wrapper around the reusable bird_beak() spline system."""
    return bird_beak(
        upper_cubes, jaw_cubes, tongue_cubes, cx=cx, y_base=y_base, z_base=z_base,
        length=length, width=width, height=height, style='raptor_hook',
        hook_drop=hook_drop, cere_frac=cere_frac,
        cere_part=cere_part, beak_part=beak_part, tip_part=tip_part,
        inner_part=inner_part, tongue_part=tongue_part, nostril_part=nostril_part,
    )


def bird_eye(s, side, parent, pos, radius_y=0.80, radius_z=0.92, yaw_deg=16.0, pitch_deg=2.0,
             brow_pitch=14.0, brow_roll=-18.0, brow_overhang=0.58, ring_detail='full',
             eye_part='eye', pupil_part='pupil', lid_part='eyelid', brow_part='hood',
             ring_part='eyelid', pupil_scale=0.48):
    """Reusable sculpted avian eye & socket rig returning standard bones:
      [brow_{side}, eye_{side}, pupil_{side}, ulid_{side}, lid_{side}]
    compatible with body_plan.py, motion_kit.bird_look(), and clip_check.py.

    Features:
      - True binocular forward angle (`yaw_deg`: 14-20 deg for raptors, 6-10 for songbirds, 45+ for owls).
      - Sculpted dark orbital ring framing an almond/oval iris aperture (eliminates flat yellow square!).
      - Recessed glossy iris + tracking pupil parented directly to eye_{side} (slides cleanly in angled plane!).
      - Flush upper & lower eyelids aligned to the exact socket plane for natural avian blinks & squints.
      - Tapered 2-piece overhanging supraorbital predator brow ridge (when brow_overhang > 0).
    s = +1 left (+X), -1 right (-X)."""
    ex, ey, ez = pos
    # Socket orientation: on left (+X), positive yaw rotates +X outward normal FORWARD (-Z)!
    sock_rot = [round(pitch_deg, 3), round(s * yaw_deg, 3), 0.0]

    out = []

    # 1. Expressive overhanging supraorbital brow ridge (2-piece sculpted arch tapering smoothly toward cere!)
    if brow_overhang > 0.05:
        bx_in = ex - s * (0.48 + brow_overhang * 0.25)
        bx_out = ex + s * (0.14 + brow_overhang)
        bx0, bx1 = sorted((bx_in, bx_out))
        brow_cubes = [
            cube([bx0, ey + radius_y * 0.78, ez - radius_z * 1.48],
                 [bx1, ey + radius_y * 1.56, ez + radius_z * 1.38], brow_part),
        ]
        if ring_detail != 'clean':
            # Tapered anterior brow bevel curving down toward the loral groove & cere
            ax0, ax1 = sorted((ex - s * 0.72, ex + s * (0.06 + brow_overhang * 0.72)))
            brow_cubes.append(rot_cube(
                [ax0, ey + radius_y * 0.56, ez - radius_z * 2.18],
                [ax1, ey + radius_y * 1.28, ez - radius_z * 0.85], brow_part,
                rotation=[12.0, s * -10.0, 0.0], pivot=[ex, ey + radius_y * 0.95, ez - radius_z * 1.2],
            ))
        out.append({
            'name': f'brow_{side}', 'parent': parent,
            'pivot': [ex, ey + radius_y * 1.15, ez],
            'rotation': [round(brow_pitch, 3), round(s * (yaw_deg - 4.0), 3), round(s * brow_roll, 3)],
            'cubes': brow_cubes,
        })

    # 2. Recessed sculpted eye socket + almond/oval dark orbital bezel + golden iris
    ex0, ex1 = sorted((ex - s * 0.42, ex + s * 0.08))
    eye_cubes = [
        # Core golden iris sitting slightly recessed inside the dark orbital bezel
        cube([ex0, ey - radius_y, ez - radius_z], [ex1, ey + radius_y, ez + radius_z], eye_part),
    ]
    # Dark orbital aperture frame cropping the 4 square corners into a sharp, alive almond/oval raptor eye!
    rx0, rx1 = sorted((ex - s * 0.26, ex + s * 0.16))
    # Anterior (front/loral) & posterior (rear) corner canthus wedges
    eye_cubes.append(rot_cube(
        [rx0, ey - radius_y * 0.92, ez - radius_z * 1.18],
        [rx1, ey + radius_y * 0.92, ez - radius_z * 0.72], ring_part,
        rotation=[0.0, 0.0, 0.0], pivot=[ex, ey, ez - radius_z],
    ))
    eye_cubes.append(rot_cube(
        [rx0, ey - radius_y * 0.92, ez + radius_z * 0.72],
        [rx1, ey + radius_y * 0.92, ez + radius_z * 1.18], ring_part,
        rotation=[0.0, 0.0, 0.0], pivot=[ex, ey, ez + radius_z],
    ))
    if ring_detail == 'full':
        # 4 diagonal corner eyelid bevels turning the rectangle cleanly into a crisp octagonal almond eye!
        for sy in (-1, 1):
            for sz in (-1, 1):
                cy = ey + sy * radius_y * 0.78
                cz = ez + sz * radius_z * 0.74
                eye_cubes.append(rot_cube(
                    [rx0, cy - radius_y * 0.28, cz - radius_z * 0.34],
                    [rx1, cy + radius_y * 0.28, cz + radius_z * 0.34], ring_part,
                    rotation=[sy * sz * 36.0, 0.0, 0.0], pivot=[ex, cy, cz],
                ))
    elif ring_detail == 'bold':
        # Thick upper/lower graphic hooded rims for bold stylized readability
        eye_cubes.append(cube([rx0, ey - radius_y * 1.24, ez - radius_z * 1.12],
                              [rx1, ey - radius_y * 0.82, ez + radius_z * 1.12], ring_part))
        eye_cubes.append(cube([rx0, ey + radius_y * 0.82, ez - radius_z * 1.12],
                              [rx1, ey + radius_y * 1.24, ez + radius_z * 1.12], ring_part))

    out.append({
        'name': f'eye_{side}', 'parent': parent, 'pivot': [ex, ey, ez],
        'rotation': sock_rot, 'cubes': eye_cubes,
    })

    # 3. Crisp dark tracking pupil parented to eye_{side} (inherits binocular yaw automatically!)
    pr_y = radius_y * pupil_scale
    pr_z = radius_z * pupil_scale
    px0, px1 = sorted((ex + s * 0.06, ex + s * 0.14))
    out.append({
        'name': f'pupil_{side}', 'parent': f'eye_{side}', 'pivot': [ex + s * 0.10, ey, ez],
        'cubes': [cube([px0, ey - pr_y, ez - pr_z], [px1, ey + pr_y, ez + pr_z], pupil_part)],
    })

    # 4. Flush upper & lower blinking eyelids parented to eye_{side} (aligned cleanly with socket plane!)
    lx0, lx1 = sorted((ex - s * 0.20, ex + s * 0.19))
    out.append({
        'name': f'ulid_{side}', 'parent': f'eye_{side}', 'pivot': [ex, ey + radius_y * 1.02, ez],
        'cubes': [cube([lx0, ey + radius_y * 0.68, ez - radius_z * 1.04],
                       [lx1, ey + radius_y * 1.08, ez + radius_z * 1.04], lid_part)],
    })
    out.append({
        'name': f'lid_{side}', 'parent': f'eye_{side}', 'pivot': [ex, ey - radius_y * 1.02, ez],
        'cubes': [cube([lx0, ey - radius_y * 1.08, ez - radius_z * 1.04],
                       [lx1, ey - radius_y * 0.70, ez + radius_z * 1.04], lid_part)],
    })
    return out


def bird_talon_foot(s, side, parent, ankle, foot_y=0.0, toe_lens=(3.2, 4.2, 3.0, 2.8),
                    toe_fans=(-28.0, 0.0, 28.0), toe_r=0.44, claw_len=1.8, claw_drop=48.0,
                    part='foot', claw_part='talon', prefix='leg'):
    """Builds an anisodactyl gripping bird foot (3 forward toes + opposing rear hallux, each with its own
    articulated curved scimitar talon bone) mounted at `ankle` = (ax, ay, az), resting flat at `foot_y`.
    s = 1 left (+X), -1 right (-X). Returns a list of bones ready to append to the skeleton."""
    ax, ay, az = ankle
    out = []
    foot_name = f'{prefix}_foot_{side}'
    # Central scaly tarsometatarsus pad / knuckle hub
    pad_w = max(1.1, toe_r * 3.1)
    pad_h = max(0.85, ay - foot_y)
    foot_cubes = [
        cube([ax - pad_w * 0.5, foot_y, az - pad_w * 0.55],
             [ax + pad_w * 0.5, foot_y + min(pad_h, toe_r * 2.3), az + pad_w * 0.55], part),
    ]
    out.append({'name': foot_name, 'parent': parent, 'pivot': [ax, ay, az], 'cubes': foot_cubes})

    def _curved_talon(tx, ty, tz, direction_z, r_base, clen):
        # 2-segment tapered scimitar talon pointing toward direction_z (-1 forward, +1 rear hallux)
        z_mid = tz + direction_z * clen * 0.52
        z_end = tz + direction_z * clen
        lo1 = [tx - r_base * 0.55, ty - r_base * 0.55, min(tz, z_mid)]
        hi1 = [tx + r_base * 0.55, ty + r_base * 0.55, max(tz, z_mid)]
        lo2 = [tx - r_base * 0.34, ty - r_base * 0.45 - clen * 0.25, min(z_mid, z_end)]
        hi2 = [tx + r_base * 0.34, ty + r_base * 0.22, max(z_mid, z_end)]
        p2 = [tx, ty, z_mid]
        return [
            cube(lo1, hi1, claw_part),
            rot_cube(lo2, hi2, claw_part, rotation=[direction_z * -26.0, 0.0, 0.0], pivot=p2),
        ]

    # 3 forward toes (inner, middle, outer)
    ty = foot_y + toe_r
    for idx in range(3):
        tl = toe_lens[idx]
        fan = toe_fans[idx]
        off_x = s * (idx - 1) * (toe_r * 1.45)
        tx = ax + off_x
        tz = az - pad_w * 0.42
        toe_cubes = [
            cube([tx - toe_r, foot_y, tz - tl * 0.56], [tx + toe_r, foot_y + toe_r * 1.95, tz + 0.35], part),
            cube([tx - toe_r * 0.82, foot_y, tz - tl], [tx + toe_r * 0.82, foot_y + toe_r * 1.65, tz - tl * 0.48], part),
        ]
        tname = f'{prefix}_toe{idx + 1}_{side}'
        out.append({'name': tname, 'parent': foot_name, 'pivot': [tx, ty, tz],
                    'rotation': [0.0, round(-s * fan, 3), 0.0], 'cubes': toe_cubes})
        cz = tz - tl + 0.12
        cname = f'{prefix}_talon{idx + 1}_{side}'
        out.append({'name': cname, 'parent': tname, 'pivot': [tx, ty, cz],
                    'rotation': [round(claw_drop * 0.35, 3), 0.0, 0.0],
                    'cubes': _curved_talon(tx, ty, cz, -1.0, toe_r * 0.85, claw_len)})

    # Opposing rear hallux (the raptor's power-locking rear talon!)
    hl = toe_lens[3] if len(toe_lens) > 3 else toe_lens[0] * 0.85
    hz = az + pad_w * 0.42
    h_cubes = [
        cube([ax - toe_r * 0.92, foot_y, hz - 0.30], [ax + toe_r * 0.92, foot_y + toe_r * 1.85, hz + hl], part),
    ]
    hname = f'{prefix}_hallux_{side}'
    out.append({'name': hname, 'parent': foot_name, 'pivot': [ax, ty, hz], 'cubes': h_cubes})
    hcz = hz + hl - 0.12
    out.append({'name': f'{prefix}_hallux_talon_{side}', 'parent': hname, 'pivot': [ax, ty, hcz],
                'rotation': [round(-claw_drop * 0.35, 3), 0.0, 0.0],
                'cubes': _curved_talon(ax, ty, hcz, 1.0, toe_r * 0.95, claw_len * 1.15)})
    return out


def snake_eye(s, side, parent, pos, radius_y=0.78, radius_z=0.88, yaw_deg=8.0,
              brow_pitch=3.0, brow_roll=-6.0, brow_overhang=0.58,
              iris_texels=7.0, brow_part='brow_gold', socket_part='eye_socket',
              iris_part='eye_iris', pupil_part='pupil'):
    """Reusable lidless reptilian snake eye rig (approved 'Crisp Voxel Classic', 2026-11-29; 5 boxes/side).
    Returns standard bones: [brow_{side}, eye_{side}, pupil_{side}] with ZERO blinking eyelids,
    dedicated high-res iris UV density (_texels), and a 2-piece stepped vertical cat-slit pupil
    parented directly to eye_{side} for live dilation (scale Z) and subtle gaze tracking.
    s = +1 left (+X), -1 right (-X)."""
    ex, ey, ez = pos
    bx0, bx1 = sorted((ex - s * 0.50, ex + s * brow_overhang))
    brow_cubes = [
        cube([bx0, ey + radius_y * 0.90, ez - radius_z * 1.32],
             [bx1, ey + radius_y * 1.44, ez + radius_z * 1.24], brow_part),
    ]

    sx0, sx1 = sorted((ex - s * 0.36, ex + s * 0.14))
    ix0, ix1 = sorted((ex + s * 0.06, ex + s * 0.38))
    iris_cube = cube([ix0, ey - radius_y * 0.90, ez - radius_z * 0.90],
                     [ix1, ey + radius_y * 0.90, ez + radius_z * 0.90], iris_part)
    iris_cube.update({'_eye_center': (ex, ey, ez), '_eye_r': (radius_y, radius_z),
                      '_eye_side': s, '_texels': iris_texels})
    eye_cubes = [
        cube([sx0, ey - radius_y * 1.06, ez - radius_z * 1.08],
             [sx1, ey + radius_y * 1.02, ez + radius_z * 1.08], socket_part),
        iris_cube,
    ]

    px0, px1 = sorted((ex + s * 0.36, ex + s * 0.44))
    pxt0, pxt1 = sorted((ex + s * 0.34, ex + s * 0.42))
    pup_cubes = [
        cube([px0, ey - radius_y * 0.58, ez - 0.14],
             [px1, ey + radius_y * 0.58, ez + 0.14], pupil_part),
        cube([pxt0, ey - radius_y * 0.82, ez - 0.08],
             [pxt1, ey + radius_y * 0.82, ez + 0.08], pupil_part),
    ]

    return [
        {'name': f'brow_{side}', 'parent': parent,
         'pivot': [round(ex, 4), round(ey + radius_y * 1.12, 4), round(ez, 4)],
         'rotation': [round(brow_pitch, 3), round(s * max(0.0, yaw_deg - 2.0), 3), round(s * brow_roll, 3)],
         'cubes': brow_cubes},
        {'name': f'eye_{side}', 'parent': parent,
         'pivot': [round(ex, 4), round(ey, 4), round(ez, 4)],
         'rotation': [0.0, round(s * yaw_deg, 3), 0.0],
         'cubes': eye_cubes},
        {'name': f'pupil_{side}', 'parent': f'eye_{side}',
         'pivot': [round(ex + s * 0.40, 4), round(ey, 4), round(ez, 4)],
         'rotation': [0.0, 0.0, 0.0],
         'cubes': pup_cubes},
    ]


def paint_snake_eye(box, px, py, pz, core=(254, 226, 114), gold=(244, 194, 58),
                    amber=(198, 134, 24), limbal=(52, 32, 10), glint=(255, 252, 236)):
    """Crisp pixel-art reptile iris painter for snake_eye() cubes (rounded limbal corners,
    upper brow shadow, luminous lower golden crescent, and crisp wet-spectacle catchlight)."""
    ex, ey, ez = box['_eye_center']
    ry, rz = box['_eye_r']
    ny = (py - ey) / max(0.01, ry)
    nz = (pz - ez) / max(0.01, rz)
    r = math.hypot(ny * 1.04, nz * 0.96)
    if r > 0.88:
        return limbal
    if 0.16 <= ny <= 0.56 and -0.58 <= nz <= -0.18:
        return glint
    if ny > 0.52:
        return mix(amber, limbal, 0.42)
    if r < 0.52:
        return core if ny < 0.25 else gold
    return gold if ny < 0.30 else amber


# --- self-check: python tools/model_parts.py ---------------------------------------------------------------------------
if __name__ == '__main__':
    # 1. Rotated cube world_point & face_point consistency
    rc = rot_cube([-1, -1, -1], [1, 1, 1], 'test', rotation=[0, 90, 0], pivot=[0, 0, 0])
    wx, wy, wz = face_point(rc, 'east', 0.5, 0.5, world=True)
    assert abs(wx) < 1e-6 and abs(wy) < 1e-6 and abs(wz + 1.0) < 1e-6, (wx, wy, wz)
    # 2. Layered mane builder (swept & stepped)
    for st in ('swept', 'stepped'):
        mc = []
        mane_layer(mc, [{'cy': 14.0, 'cz': -10.0, 'rx': 6.0, 'ry': 7.0, 'n': 12, 'w': 2.5, 'd': 2.0, 'l': 4.0}], style=st)
        assert len(mc) == 12 and all('_layer' in c for c in mc)
    # 3. Padded paw & feline mouth
    pc, uc, jc, tc = [], [], [], []
    padded_paw(pc, 0.0, 0.0, 0.0, 4.4, 5.2, 2.8, toes=4, claws=True)
    feline_mouth(uc, jc, tc, y_palate=16.0, z_hinge=-14.0, z_tip=-20.0, width=4.6)
    assert len(pc) == 15 and len(uc) == 4 and len(jc) == 4 and len(tc) == 2
    # 4. Fur grain & 2D stamp
    g = fur_grain(1.2, 5.4, -8.3)
    assert -1.0 <= g <= 1.0
    st_col = stamp_2d(['.A', 'B.'], {'A': (255, 200, 0), 'B': (20, 15, 10)}, 0.75, 0.25)
    assert st_col == (255, 200, 0)
    # 5. Bird plumage & raptor anatomy (feather_grain, feather_fan, bird_beak, raptor_beak, bird_eye, bird_talon_foot)
    fg = feather_grain(0.5, 10.0, 3.2, bar_freq=0.35, shaft_pos=0.5)
    assert -1.0 <= fg <= 1.0
    for ax in ('tail', 'wing', 'crest'):
        fc = []
        feather_fan(fc, (0.0, 12.0, 4.0), count=6, length=8.0, width=1.8, axis=ax, side=1)
        assert len(fc) == 6 and all('_feather_idx' in c for c in fc)
    for st in BIRD_BEAK_PRESETS:
        bu, bj, bt = [], [], []
        jp, tp = bird_beak(bu, bj, bt, y_base=18.0, z_base=-8.0, style=st)
        assert len(bu) >= 10 and len(bj) >= 3 and len(bt) == 1 and jp[2] > tp[2]
    ebones = bird_eye(1, 'left', 'head', (2.6, 20.0, -10.0))
    assert len(ebones) == 5 and ebones[1]['name'] == 'eye_left'
    sbones = snake_eye(1, 'left', 'head', (2.86, 3.08, -3.45))
    assert len(sbones) == 3 and sum(len(b['cubes']) for b in sbones) == 5 and face_clashes(sbones) == []
    assert paint_snake_eye(sbones[1]['cubes'][1], 3.2, 3.08, -3.45) == (254, 226, 114)
    tbones = bird_talon_foot(1, 'left', 'leg_lower_left', (3.0, 1.5, 0.0))
    assert len(tbones) == 9 and tbones[0]['name'] == 'leg_foot_left'
    # 6. One pose written one way (BUGS 427): every other writing is the same turn (on a bone turned at rest too), a
    # whole turn written on wastes a whole turn, and align_turns writes it back without moving any pose
    import random
    rnd = random.Random(7)
    for _ in range(200):
        r0 = [rnd.uniform(-90, 90) for _ in range(3)]
        v0 = [rnd.uniform(-200, 200) for _ in range(3)]
        w0 = rnd.choice(WAYS)
        assert _qangle(_quat(vadd(r0, v0)), _quat(vadd(r0, same_turn(v0, w0, r0)))) < 1e-3, (r0, v0, w0)
        w1 = rnd.choice(WAYS)
        assert max(abs(x - y) for x, y in zip(same_turn(same_turn(v0, w0, r0), w1, r0),
                                               same_turn(v0, _then(w0, w1), r0))) < 1e-6
    assert blend_waste([0, 0, 0], [0, 0, 0], [0, 0, 360]) > 350 and blend_waste([0, 0, 0], [0, 0, 10], [0, 0, 190]) < 1
    two = {'idle': clip(1.0, lambda t: {'foot': {'rotation': [0, 20 * t, 3.0]}}, 4),
           'climb': clip(1.0, lambda t: {'foot': {'rotation': [0, 10.0, -360.0 + 30 * t]}}, 4, 'hold')}
    fixed = align_turns(two, {'foot': [5.0, 30.0, 0.0]}, [('idle', 'climb'), ('climb', 'idle')])
    assert all(abs(v[2] - 30 * float(k)) < 1e-6 for k, v in fixed['climb']['bones']['foot']['rotation'].items())
    print('model_parts: rot_cube, world_point, mane_layer, padded_paw, feline_mouth, fur_grain, stamp_2d, '
          'feather_grain, feather_fan, bird_beak, bird_eye, bird_talon_foot, same_turn, align_turns all check out')
