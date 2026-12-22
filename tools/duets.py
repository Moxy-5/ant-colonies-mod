"""Duets: synchronized two-animal interactions (play-wrestling, grooming, greeting) authored in one shared stage frame
(the Animal Maker Engine, 2026-11-28; twin of tools/spots.py).

Unlike spots (one stationary/walking prey + holders pinned by a jaw ray), a duet choreographs Partner A and Partner B
together in one shared Stage Frame (units: sixteenths of a block, 16 px = 1 block; +x stage left, +y up, -z stage
forward). Each actor's clip keeps its local root at [0, 0, 0] and carries a "stage root t x z yaw ..." timeline note
(written by motion_kit.stage_note). This tool reads each body plan's "duets" section and bakes the game's duet table:

    assets/<mod>/duets/<animal>.json          written here, never by hand

    python tools/duets.py write [animal ...]  every plan with "duets" (or the named): writes its table
    python tools/duets.py --check             fails when any duet table is behind its plan, models or clips
    python tools/duets.py report <animal> [duet ...]
                                              prints spacing, arena radius, blend lengths, duration and beats

A plan's "duets" section:
  duets:
    <name>:
      about         plain-English description
      partner       partner model name (often the same animal, e.g. "lion_cub" or "otter")
      clip_a        this animal's clip name (must carry a "stage <root> ..." timeline note)
      clip_b        partner's clip name (must carry a "stage <root> ..." timeline note)
      size_a        drawn scale of A for which the duet is authored (default 1.0)
      size_b        drawn scale of B for which the duet is authored (default 1.0)
      arena_radius  flat ground pad radius needed around stage origin (sixteenths of a block, default 24.0 = 1.5 blocks)
      ground        optional "bodies": only the ground the two bodies cover over the whole clip must be flat and open, not
                    the whole pad (a long thin body winding: the python's swallows cover about a third of theirs, 2026-12-21)
      water_ok      whether 1-deep shallow water is allowed (e.g. otters; default false)
      entry_clip    clip both actors blend from on entry (default "idle")
      exit_clip     clip both actors blend to on exit (default "idle")
      entry_clip_a, entry_clip_b, exit_clip_a, exit_clip_b
                    one partner's own entry or exit clip, over the shared one (the eagle enters from its stoop_dive and
                    leaves into its mantle, the hare from its graze into dead; 2026-11-28)
      entry_lift_a, entry_lift_b
                    a flier's height when it starts the duet (its model px over the stage): its duet clip holds the
                    height in its root (the stage track has none), so the seam check plays its entry clip that high;
                    the game must ease it down onto the stage as the clip's root takes the height over (default 0)
      soft_bones    role names of paws/muzzle allowed gentle skin-graze contact (default [])
      constrict_window  optional [t0, t1] seconds of tight body-hugging constriction wrap
      constrict_bones   optional list of Partner A bones allowed tight wrap contact during constrict_window
      engulf_window     optional [t0, t1] seconds when Partner B is actively engulfed inside Partner A
      engulf_bones      optional list of Partner A bones (jaws/throat/anterior body) engulfing Partner B
      consume_b         optional bool: Partner B is swallowed whole & consumed at consume_t (no exit seam for B!)
      consume_t         optional seconds when Partner B vanishes inside Partner A (baked as consume_tick)
      beats         optional list of timed moments:
                      {"t": 1.45, "name": "pin_land", "kind": "contact", "bone_a": "leg_fl_paw", "bone_b": "chest",
                       "max_gap": 2.5}
                      {"t": 0.95, "name": "pounce_launch", "kind": "event"}

The baked table (all distances in sixteenths of a block at the authored sizes, yaws in degrees + left):
  format, animal, fingerprint
  duets:
    <name>:
      partner, clip_a, clip_b, size_a, size_b, ticks, blend_a, blend_b, arena_radius, water_ok,
      start_gap, end_gap,
      lift_a, lift_b, drop_a, drop_b   (only for a partner that flies in, entry_lift_a / _b, 2026-11-29): its height over
                                the stage when the clips start (its entry_lift times its size), and how far its clip's
                                root comes down over the clips' first tick; the game eases it from the air onto its
                                first spot over the lead, its height down as its clip player blends its root up
      a: [[x, z, yaw], ...]     one row per game tick (0..ticks), Partner A in the stage frame
      b: [[x, z, yaw], ...]     one row per game tick (0..ticks), Partner B in the stage frame
      beats: [{"tick": k, "name": "..."}]
      ground: [i, j, i, j, ...]   (only with "ground": "bodies"): the squares of GROUND_CELL px the bodies cover, square
                                i, j from i, j times GROUND_CELL in the stage frame
"""
import hashlib
import json
import math
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import body_plan  # noqa: E402
import clip_check as cc  # noqa: E402
import motion_kit as mk  # noqa: E402

FORMAT = 1
# A duet's covered ground: its squares (sixteenths of a block; Duets.GROUND_CELL in the game), looked at every so many ticks.
GROUND_CELL = 8.0
GROUND_STEP = 3


def table_path(animal):
    return os.path.join(body_plan.assets(animal), 'duets', f'{animal}.json')


def plan_data(animal):
    return json.load(open(body_plan.plan_path(animal), encoding='utf-8'))


def duet_specs(data):
    """Named duet specs from a plan dict, skipping 'about'."""
    return {k: v for k, v in (data.get('duets') or {}).items() if isinstance(v, dict)}


def with_duets():
    """Every non-draft plan that defines at least one duet."""
    out = []
    for model, _mod in body_plan.all_plans(drafts=False):
        if duet_specs(plan_data(model)):
            out.append(model)
    return out


def _anim_path(animal):
    return cc.lab.model_file(animal.anim_stem, 'animations', 'entity', f'{animal.anim_stem}.animation.json')


def _geo_path(animal):
    return cc.lab.model_file(animal.model_name, 'geo', 'entity', f'{animal.model_name}.geo.json')


def fingerprint(animal_name, data):
    """What a duet table is made from: format, plan's duets, both actors' blends/drawn_ahead, geo and animation files."""
    a = cc.Animal(animal_name)
    specs = duet_specs(data)
    h = hashlib.sha1()
    partners = sorted({spec['partner'] for spec in specs.values()})
    actor_meta = {animal_name: (a.blend_ticks()[0], a.drawn_ahead(), a.px)}
    files = {_geo_path(a), _anim_path(a)}
    for p_name in partners:
        p = cc.Animal(p_name)
        actor_meta[p_name] = (p.blend_ticks()[0], p.drawn_ahead(), p.px)
        files.add(_geo_path(p))
        files.add(_anim_path(p))
    h.update(json.dumps([FORMAT, specs, actor_meta], sort_keys=True).encode())
    for path in sorted(files):
        with open(path, encoding='utf-8') as f:
            h.update(json.dumps(json.load(f), sort_keys=True).encode())
    return h.hexdigest()[:16]


def _stage_rows(actor, clip_name, ticks):
    """Samples the clip's 'stage <root> ...' note at ticks 0..ticks as [[x, z, yaw], ...]."""
    if clip_name not in actor.data:
        raise SystemExit(f'{actor.name}: duet clip "{clip_name}" not found in {actor.anim_stem}.animation.json')
    parsed = mk.parse_stage_note(actor.data[clip_name].get('timeline'))
    if parsed is None:
        raise SystemExit(f'{actor.name}: duet clip "{clip_name}" has no "stage <root> t x z yaw ..." timeline note')
    _, keys = parsed
    rows = []
    for k in range(ticks + 1):
        x, z, yaw = mk.sample_stage(keys, k / 20.0)
        rows.append([round(x, 3), round(z, 3), round(yaw, 2)])
    return rows


def _root_drop(actor, clip_name):
    """How far a clip's root comes down over its first tick (its model px; + down)."""
    role = actor.plan_data.get('root', 'root')
    root = actor.data[clip_name].get('bones', {}).get(actor.plan_data.get('bones', {}).get(role, role), {})
    if 'position' not in root:
        return 0.0
    frames = cc.lab.keyframes(root['position'])
    return cc.lab.sample_channel(frames, 0.0)[1] - cc.lab.sample_channel(frames, 0.05)[1]


def build_table(animal_name):
    data = plan_data(animal_name)
    specs = duet_specs(data)
    if not specs:
        raise SystemExit(f'{animal_name}: plan has no "duets" section')
    a = cc.Animal(animal_name)
    cache = {animal_name: a}
    out = {}
    for name, spec in specs.items():
        p_name = spec['partner']
        b = cache.get(p_name) or cache.setdefault(p_name, cc.Animal(p_name))
        clip_a, clip_b = spec['clip_a'], spec['clip_b']
        if clip_a not in a.data:
            raise SystemExit(f'{animal_name}: duet {name} names missing clip_a "{clip_a}"')
        if clip_b not in b.data:
            raise SystemExit(f'{animal_name}: duet {name} names missing clip_b "{clip_b}" on partner {p_name}')
        len_a = float(a.data[clip_a].get('animation_length', 0.0))
        len_b = float(b.data[clip_b].get('animation_length', 0.0))
        if abs(len_a - len_b) > 0.005 or len_a <= 0.0:
            raise SystemExit(f'{animal_name}: duet {name} clip lengths disagree ({clip_a}={len_a}s, {clip_b}={len_b}s)')
        ticks = round(len_a * 20)
        rows_a = _stage_rows(a, clip_a, ticks)
        rows_b = _stage_rows(b, clip_b, ticks)
        start_gap = round(math.hypot(rows_a[0][0] - rows_b[0][0], rows_a[0][1] - rows_b[0][1]), 2)
        end_gap = round(math.hypot(rows_a[-1][0] - rows_b[-1][0], rows_a[-1][1] - rows_b[-1][1]), 2)
        beats = []
        for beat in spec.get('beats', []):
            tk = round(float(beat['t']) * 20)
            if not 0 <= tk <= ticks:
                raise SystemExit(f'{animal_name}: duet {name} beat "{beat.get("name")}" at t={beat["t"]} is outside 0..{len_a}s')
            beats.append({'tick': tk, 'name': beat['name']})
        out[name] = {
            'partner': p_name,
            'clip_a': clip_a,
            'clip_b': clip_b,
            'size_a': float(spec.get('size_a', 1.0)),
            'size_b': float(spec.get('size_b', 1.0)),
            'ticks': ticks,
            'blend_a': a.blend_ticks()[0],
            'blend_b': b.blend_ticks()[0],
            'arena_radius': float(spec.get('arena_radius', 24.0)),
            'water_ok': bool(spec.get('water_ok', False)),
            'start_gap': start_gap,
            'end_gap': end_gap,
            **_lifts(spec, a, b, clip_a, clip_b),
            **_consume(spec, ticks, len_a),
            **_ground(a, name, spec, ticks, len_a),
            'a': rows_a,
            'b': rows_b,
            'beats': beats,
        }
    return {
        'format': FORMAT,
        'animal': animal_name,
        'fingerprint': fingerprint(animal_name, data),
        'duets': out,
    }


def _consume(spec, ticks, len_a):
    """Predation/swallowing metadata when Partner B is consumed whole inside Partner A (none: nothing)."""
    if not spec.get('consume_b'):
        return {}
    ct = float(spec.get('consume_t', (spec.get('engulf_window') or [0.0, len_a])[1]))
    return {'consume_b': True, 'consume_tick': max(0, min(ticks, round(ct * 20)))}


def _outline(points):
    """The outline round some x, z points (their convex hull, one way round)."""
    points = sorted(set(points))
    if len(points) < 3:
        return points

    def half(run):
        out = []
        for p in run:
            while len(out) > 1 and ((out[-1][0] - out[-2][0]) * (p[1] - out[-2][1])
                                    - (out[-1][1] - out[-2][1]) * (p[0] - out[-2][0])) <= 0:
                out.pop()
            out.append(p)
        return out
    return half(points)[:-1] + half(points[::-1])[:-1]


def _covers(outline, x, z, slack):
    """Whether an outline reaches within slack of a point."""
    for a, b in zip(outline, outline[1:] + outline[:1]):
        length = math.hypot(b[0] - a[0], b[1] - a[1]) or 1.0
        if ((b[0] - a[0]) * (z - a[1]) - (b[1] - a[1]) * (x - a[0])) / length < -slack:
            return False
    return True


def _ground(a, name, spec, ticks, len_a):
    """The squares of ground the two bodies cover over the clip, for a duet that asks for no more ("ground": "bodies")."""
    if spec.get('ground') != 'bodies':
        return {}
    duet = cc.Duet(a, name, spec)
    cells = set()
    for k in range(0, ticks + 1, GROUND_STEP):
        t = min(k / 20.0, len_a)
        for role in ('a', 'b'):
            if role == 'b' and duet.consume_t is not None and t >= duet.consume_t:
                continue
            for _, corners, _ in duet.posed(role, t)[0]:
                line = _outline([(round(p[0], 2), round(p[2], 2)) for p in corners])
                xs, zs = [p[0] for p in line], [p[1] for p in line]
                for i in range(math.floor(min(xs) / GROUND_CELL), math.floor(max(xs) / GROUND_CELL) + 1):
                    for j in range(math.floor(min(zs) / GROUND_CELL), math.floor(max(zs) / GROUND_CELL) + 1):
                        if (i, j) not in cells and _covers(line, (i + 0.5) * GROUND_CELL, (j + 0.5) * GROUND_CELL, GROUND_CELL * 0.71):
                            cells.add((i, j))
    return {'ground': [n for cell in sorted(cells) for n in cell]}


def _lifts(spec, a, b, clip_a, clip_b):
    """A flier's lift and its first tick's drop (stage px), for each partner that flies in (none: nothing)."""
    out = {}
    for role, actor, clip_n in (('a', a, clip_a), ('b', b, clip_b)):
        lift = float(spec.get(f'entry_lift_{role}', 0.0))
        if lift:
            size = float(spec.get(f'size_{role}', 1.0))
            out[f'lift_{role}'] = round(lift * size, 3)
            out[f'drop_{role}'] = round(_root_drop(actor, clip_n) * size, 4)
    return out


def write_tables(animals=None):
    targets = animals or with_duets()
    if not targets:
        print('duets: no body plans define a "duets" section yet')
        return 0
    for animal in targets:
        table = build_table(animal)
        path = table_path(animal)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(table, f, indent=1, ensure_ascii=False)
            f.write('\n')
        print(f'wrote {os.path.relpath(path, body_plan.PROJECT)} ({len(table["duets"])} duet(s), fp {table["fingerprint"]})')
    return 0


def check_tables(animals=None):
    targets = animals or with_duets()
    bad = 0
    for animal in targets:
        path = table_path(animal)
        if not os.path.exists(path):
            print(f'FAIL  {animal}: missing duet table {os.path.relpath(path, body_plan.PROJECT)} (run python tools/duets.py write {animal})')
            bad += 1
            continue
        held = json.load(open(path, encoding='utf-8'))
        want = fingerprint(animal, plan_data(animal))
        if held.get('format') != FORMAT or held.get('fingerprint') != want:
            print(f'FAIL  {animal}: duet table is out of date ({held.get("fingerprint")} vs {want}; run python tools/duets.py write {animal})')
            bad += 1
        else:
            print(f'OK    {animal}: {len(held.get("duets", {}))} duet(s) up to date ({want})')
    if not targets:
        print('OK    duets: no plans define duets yet')
    return 1 if bad else 0


def report(animal_name, wanted=()):
    table = build_table(animal_name)
    for name, d in table['duets'].items():
        if wanted and name not in wanted:
            continue
        beats = ', '.join(f'{b["name"]}@{b["tick"]}' for b in d['beats']) or 'none'
        print(f'  {animal_name}.{name} ({d["clip_a"]} + {d["partner"]}:{d["clip_b"]}): '
              f'{d["ticks"]} ticks ({d["ticks"] / 20:.2f}s), sizes {d["size_a"]:g}:{d["size_b"]:g}, '
              f'gap {d["start_gap"]:.1f} -> {d["end_gap"]:.1f} px, arena r={d["arena_radius"]:.1f} px '
              f'({d["arena_radius"] / 16:.2f} b), water_ok={d["water_ok"]}, beats=[{beats}]')
    return 0


def main(argv):
    if not argv or argv[0] in ('-h', '--help'):
        print(__doc__)
        return 1
    cmd = argv[0]
    if cmd == 'write':
        return write_tables(argv[1:])
    if cmd == '--check':
        return check_tables(argv[1:])
    if cmd == 'report' and len(argv) >= 2:
        return report(argv[1], argv[2:])
    print(__doc__)
    return 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
