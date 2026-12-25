"""Self-contained interactive 3D HTML review viewer generator (zero external CDNs).

Generates offline interactive 3D viewers powered by the exact same Three.js rendering math and
scene data format as tools/clip_look.py (GeckoLib mirroring, box UVs, soft joints, hidden bones,
sun + soft shadows + procedural savanna ground + underside fill light). Works in any browser
and as an Antigravity user-facing sidebar HTML artifact (responsive from ~420px to widescreen).

Director features:
  - 3D Fault X-Ray (glowing crimson bone highlight + red timeline warning pins + status pill)
  - 3D Ground Foot Trails (emerald green planted vs crimson sliding polylines & markers)
  - Compact topbar summary metric badges
  - Collapsible live "Pose Tweak" art-direction drawer with hierarchical parent->child FK propagation
    and one-click Copy Pose Note output.

Public API:
    chapter_from_scene(name, scene_data, beats=None, close_targets=None, label=None, *,
                       times=None, length=None, compare=None,
                       faults=None, foot_trails=None, summary=None) -> dict
    beats_from_duet(duet_obj, actors, radius=None, zoom=1.0) -> list[dict]
    build_review_html(chapters, title='Animation Studio Review', compare=None, default_view='hero') -> str
    write_review_html(out_path, chapters, title='Animation Studio Review', compare=None, default_view='hero') -> Path
"""
import base64
import html as _html
import json
import math
import os
import re
import struct
import sys
import tempfile
import zlib
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import clip_look as cl  # noqa: E402

THREE_PATH = cl.ROOT / 'tools/vendor/three.min.js'

PRESET_ORDER = ['hero', 'side', 'other', 'front', 'back', 'above', 'low', 'under']

_SKELETON_CACHE = {}


def _lookup_rig_skeleton(name):
    """Lightweight JSON-only lookup of (role_map, raw_map) mapping bone_name -> (parent, [px, py, pz])."""
    if not name or not isinstance(name, str):
        return None
    if name in _SKELETON_CACHE:
        return _SKELETON_CACHE[name]
    try:
        geo = cl._load_geo(name)
    except Exception:
        _SKELETON_CACHE[name] = None
        return None
    raw_bones = geo.get('bones') or []
    raw_map = {
        b['name']: (b.get('parent'), [round(float(v), 4) for v in (b.get('pivot') or (0.0, 0.0, 0.0))[:3]])
        for b in raw_bones if isinstance(b, dict) and b.get('name')
    }
    role_map = raw_map
    try:
        plan = cl.lab.body_plan.load(name)
        if plan:
            role_bones = plan.model_to_roles(raw_bones)
            role_map = {
                b['name']: (b.get('parent'), [round(float(v), 4) for v in (b.get('pivot') or (0.0, 0.0, 0.0))[:3]])
                for b in role_bones if isinstance(b, dict) and b.get('name')
            }
    except Exception:
        pass
    res = (role_map, raw_map)
    _SKELETON_CACHE[name] = res
    return res


def _enrich_rig_actor(actor):
    """Ensure every bone of a rig actor includes 'parent' (name or None) and rest 'pivot' [px, py, pz]."""
    if not isinstance(actor, dict) or actor.get('kind') != 'rig':
        return actor
    bones = actor.get('bones') or []
    if not bones:
        return actor

    needs_lookup = any(('parent' not in b or 'pivot' not in b) for b in bones)
    bone_names = {b.get('name') for b in bones if isinstance(b, dict) and b.get('name')}

    best_map = None
    best_hits = 0
    if needs_lookup:
        cands = []
        for key in ('model', 'model_name', 'name', 'label'):
            val = actor.get(key)
            if isinstance(val, str) and val.strip():
                v = val.strip()
                cands.append(v)
                low = re.sub(r'[\s\-]+', '_', v.lower())
                if low != v:
                    cands.append(low)
                stripped = re.sub(r'_[ab0-9]+$', '', low)
                if stripped and stripped != low:
                    cands.append(stripped)
        seen = set()
        for cand in cands:
            if cand in seen:
                continue
            seen.add(cand)
            skel = _lookup_rig_skeleton(cand)
            if not skel:
                continue
            for mp_cand in skel:
                hits = sum(1 for bn in bone_names if bn in mp_cand)
                if hits > best_hits:
                    best_hits = hits
                    best_map = mp_cand
            if best_hits == len(bone_names):
                break

    out_bones = []
    for b in bones:
        if not isinstance(b, dict):
            continue
        b2 = dict(b)
        bname = b2.get('name')
        info = best_map.get(bname) if (best_map and bname) else None

        if 'parent' not in b2:
            par = info[0] if info else None
            b2['parent'] = par if (par and par in bone_names and par != bname) else None
        elif b2['parent'] is not None and (b2['parent'] not in bone_names or b2['parent'] == bname):
            b2['parent'] = None

        if 'pivot' not in b2 or not isinstance(b2.get('pivot'), (list, tuple)) or len(b2['pivot']) < 3:
            if info:
                b2['pivot'] = info[1]
            else:
                cubes = b2.get('cubes') or []
                if cubes and isinstance(cubes[0], dict) and 'origin' in cubes[0] and 'size' in cubes[0]:
                    o, s = cubes[0]['origin'], cubes[0]['size']
                    b2['pivot'] = [round(float(o[i]) + float(s[i]) * 0.5, 4) for i in range(3)]
                else:
                    b2['pivot'] = [0.0, 0.0, 0.0]
        else:
            b2['pivot'] = [round(float(b2['pivot'][i]), 4) for i in range(3)]

        out_bones.append(b2)

    out = dict(actor)
    out['bones'] = out_bones
    return out


def _unwrap_scene(scene_data, times=None, length=None):
    """Normalize a clip_look.build_scene_data(...) output (dict or (dict, every_pts) tuple)."""
    if isinstance(scene_data, tuple) and len(scene_data) == 2 and isinstance(scene_data[0], dict):
        scene_data = scene_data[0]
    if not isinstance(scene_data, dict):
        raise TypeError(f'Expected scene dict from clip_look.build_scene_data, got {type(scene_data).__name__}')

    scene = dict(scene_data)
    frames = scene.get('frames') or []
    n = len(frames)

    raw_times = times if times is not None else scene.get('times')
    if raw_times is not None:
        ts = [round(float(v), 5) for v in raw_times]
        if n > 0 and len(ts) != n:
            if len(ts) > n:
                ts = ts[:n]
            else:
                last = ts[-1] if ts else 0.0
                dt = (ts[-1] - ts[-2]) if len(ts) >= 2 else (1.0 / 24.0)
                while len(ts) < n:
                    last += dt
                    ts.append(round(last, 5))
    else:
        raw_len = length if length is not None else scene.get('length')
        if raw_len is not None:
            L = max(0.0, float(raw_len))
            ts = [round(L * i / (n - 1), 5) for i in range(n)] if n > 1 else [0.0]
        else:
            fps = float(scene.get('fps', 24.0)) or 24.0
            ts = [round(i / fps, 5) for i in range(n)] if n > 1 else [0.0]

    if length is not None:
        L = max(0.0, float(length))
    elif scene.get('length') is not None:
        L = max(0.0, float(scene['length']))
    else:
        L = float(ts[-1]) if ts else 0.0

    scene['times'] = ts
    scene['length'] = round(L, 5)
    scene.setdefault('fit', {'x': 0.0, 'y': 0.5, 'z': 0.0, 'h': 1.5, 'r': 1.5})
    scene.setdefault('actors', [])
    scene.setdefault('frames', frames)
    scene.setdefault('black', False)
    scene.setdefault('bg', None)
    scene.setdefault('step', None)
    return scene


def _normalize_close(close_spec):
    """Normalize a close-up target dict ({at, radius, yaw} or clip_look close_specs dict)."""
    if not close_spec or not isinstance(close_spec, dict):
        return None
    at = close_spec.get('at') if close_spec.get('at') is not None else close_spec.get('target')
    if at is None or len(at) < 3:
        return None
    radius = float(close_spec.get('radius', 7.0))
    if 'yaw' in close_spec and close_spec['yaw'] is not None:
        yaw = float(close_spec['yaw'])
    elif 'yawOffset' in close_spec and close_spec['yawOffset'] is not None:
        yaw = -float(close_spec['yawOffset'])
    else:
        yaw = 0.0
    space = 'blocks' if close_spec.get('space') == 'blocks' else 'px'
    return {
        'at': [round(float(at[0]), 4), round(float(at[1]), 4), round(float(at[2]), 4)],
        'radius': round(max(0.05, radius), 4),
        'yaw': round(yaw, 3),
        'space': space,
    }


def _normalize_beats(beats):
    out = []
    for idx, b in enumerate(beats or ()):
        if not isinstance(b, dict):
            continue
        t = round(float(b.get('t', 0.0)), 5)
        name = str(b.get('name') or f'Beat {idx + 1}')
        close = _normalize_close(b.get('close'))
        kind = str(b.get('kind') or ('contact' if close is not None else 'event'))
        out.append({'t': t, 'name': name, 'kind': kind, 'close': close})
    out.sort(key=lambda item: item['t'])
    return out


def _normalize_close_targets(close_targets):
    out = []
    for idx, ct in enumerate(close_targets or ()):
        if not isinstance(ct, dict):
            continue
        norm = _normalize_close(ct.get('close') if isinstance(ct.get('close'), dict) else ct)
        if norm is None:
            continue
        out.append({
            'name': str(ct.get('name') or ct.get('label') or f'Target {idx + 1}'),
            't': round(float(ct['t']), 5) if ct.get('t') is not None else None,
            **norm,
        })
    return out


def _normalize_compare(compare):
    """Normalize compare spec: (scene_a, scene_b), (label_a, scene_a, label_b, scene_b), or dict."""
    if isinstance(compare, dict):
        if 'scene_a' not in compare or 'scene_b' not in compare:
            raise ValueError('compare dict must contain scene_a and scene_b')
        return {
            'label_a': str(compare.get('label_a') or 'Take A'),
            'scene_a': _unwrap_scene(compare['scene_a']),
            'label_b': str(compare.get('label_b') or 'Take B'),
            'scene_b': _unwrap_scene(compare['scene_b']),
        }
    if isinstance(compare, (tuple, list)):
        if len(compare) == 2:
            return {
                'label_a': 'Take A',
                'scene_a': _unwrap_scene(compare[0]),
                'label_b': 'Take B',
                'scene_b': _unwrap_scene(compare[1]),
            }
        if len(compare) == 4:
            return {
                'label_a': str(compare[0]),
                'scene_a': _unwrap_scene(compare[1]),
                'label_b': str(compare[2]),
                'scene_b': _unwrap_scene(compare[3]),
            }
    raise ValueError('compare must be (scene_a, scene_b), (label_a, scene_a, label_b, scene_b), or a dict')


def _normalize_faults(faults):
    """Normalize optional fault markers for 3D bone X-Ray & crimson timeline warning pins."""
    out = []
    for idx, f in enumerate(faults or ()):
        if not isinstance(f, dict):
            continue
        t = round(float(f.get('t', 0.0)), 5)
        kind = str(f.get('kind') or 'fault')
        label = str(f.get('label') or f.get('name') or f.get('msg') or f'{kind} @ {t:.2f}s')
        raw_bones = f.get('bones')
        if raw_bones is None and f.get('bone'):
            raw_bones = [f['bone']]
        if isinstance(raw_bones, str):
            bones = [raw_bones] if raw_bones.strip() else []
        else:
            bones = [str(b) for b in (raw_bones or ()) if b]
        actor = int(f.get('actor', 0) if f.get('actor') is not None else 0)
        window = round(max(0.01, float(f.get('window', 0.08) if f.get('window') is not None else 0.08)), 5)
        out.append({
            't': t,
            'kind': kind,
            'label': label,
            'bones': bones,
            'actor': actor,
            'window': window,
        })
    out.sort(key=lambda item: item['t'])
    return out


def _normalize_foot_trails(foot_trails):
    """Normalize optional ground foot trails: [{'label': str, 'pts': [[x, y, z, sliding_bool], ...]}]."""
    out = []
    for idx, tr in enumerate(foot_trails or ()):
        if not isinstance(tr, dict):
            continue
        label = str(tr.get('label') or tr.get('name') or f'Trail {idx + 1}')
        pts = []
        for p in (tr.get('pts') or ()):
            if not isinstance(p, (list, tuple)) or len(p) < 3:
                continue
            sliding = 1 if (len(p) > 3 and bool(p[3])) else 0
            pts.append([round(float(p[0]), 3), round(float(p[1]), 3), round(float(p[2]), 3), sliding])
        if pts:
            out.append({'label': label, 'pts': pts})
    return out


def _infer_badge_tone(text, key=None, val=None):
    low_k = str(key or '').lower()
    low_t = str(text or '').lower()
    if low_k in ('flags', 'faults', 'errors', 'issues', 'warnings'):
        if isinstance(val, (int, float)) and not isinstance(val, bool):
            return 'ok' if val == 0 else ('warn' if low_k == 'warnings' else 'bad')
    if re.search(r'\b0\s+(flag|fault|error|issue)s?\b', low_t) or low_t in ('ok', 'pass', 'clean'):
        return 'ok'
    m = re.search(r'\b(\d+)\s+(flag|fault|error|issue)s?\b', low_t)
    if m and int(m.group(1)) > 0:
        return 'bad'
    if any(w in low_t for w in ('fail', 'error', 'slide', 'sink')):
        return 'bad'
    return 'neutral'


def _normalize_summary(summary):
    """Normalize optional topbar summary (dict or list of short strings) into [{'text', 'tone'}]."""
    if not summary:
        return []
    out = []
    if isinstance(summary, dict):
        for k, v in summary.items():
            if v is None:
                continue
            k_str = str(k)
            if isinstance(v, bool):
                txt = f'{k_str}: {"yes" if v else "no"}'
            elif isinstance(v, int):
                txt = f'{v} {k_str}' if k_str.lower() in ('flags', 'faults', 'errors', 'issues', 'warnings') else f'{k_str} {v}'
            elif isinstance(v, float):
                txt = f'{k_str} {v:.2f}'
            else:
                txt = f'{k_str} {v}'
            out.append({'text': txt, 'tone': _infer_badge_tone(txt, k_str, v)})
    elif isinstance(summary, str):
        s = summary.strip()
        if s:
            out.append({'text': s, 'tone': _infer_badge_tone(s)})
    elif isinstance(summary, (list, tuple)):
        for item in summary:
            if isinstance(item, dict) and (item.get('text') or item.get('label')):
                txt = str(item.get('text') or item.get('label'))
                tone = str(item.get('tone') or _infer_badge_tone(txt))
                out.append({'text': txt, 'tone': tone})
            elif item is not None and str(item).strip():
                txt = str(item).strip()
                out.append({'text': txt, 'tone': _infer_badge_tone(txt)})
    return out


def chapter_from_scene(name, scene_data, beats=None, close_targets=None, label=None, *,
                       times=None, length=None, compare=None,
                       faults=None, foot_trails=None, summary=None):
    """Build a normalized chapter dict for build_review_html."""
    chapter = {
        'name': str(name),
        'label': str(label or name),
        'beats': _normalize_beats(beats),
        'close_targets': _normalize_close_targets(close_targets),
        'faults': _normalize_faults(faults),
        'foot_trails': _normalize_foot_trails(foot_trails),
        'summary': _normalize_summary(summary),
    }
    if compare is not None:
        chapter['compare'] = _normalize_compare(compare)
    elif scene_data is not None:
        chapter['scene'] = _unwrap_scene(scene_data, times=times, length=length)
    else:
        raise ValueError('chapter_from_scene requires either scene_data or compare')
    return chapter


def beats_from_duet(duet_obj, actors, radius=None, zoom=1.0):
    """Extract timeline beats with tight close-up framing from a clip_look duet + actors pair."""
    out = []
    for b in duet_obj.spec.get('beats', []):
        t = min(float(b['t']), float(duet_obj.length))
        kind = str(b.get('kind', 'event'))
        close = None
        if 'bone_a' in b and 'bone_b' in b and len(actors) >= 2:
            ca, ra, yaw_a = actors[0].bone_frame(b['bone_a'], t)
            cb, rb, _ = actors[1].bone_frame(b['bone_b'], t)
            center = [(ca[j] + cb[j]) * 0.5 for j in range(3)]
            half_sep = math.dist(ca, cb) * 0.5
            rad_px = max(5.5, min(16.0, max(half_sep + max(ra, rb) * 0.95, 6.5)))
            final_r = (float(radius) if radius is not None else rad_px) / max(0.1, float(zoom))
            close = {
                'at': [round(c, 4) for c in center],
                'radius': round(final_r, 4),
                'yaw': round(yaw_a, 3),
            }
        else:
            for bone_try in ('head', 'chest', 'body'):
                if actors and actors[0].has_bone(bone_try):
                    try:
                        c0, r0, yaw0 = actors[0].bone_frame(bone_try, t)
                        final_r = (float(radius) if radius is not None else max(r0 * 1.15, 7.5)) / max(0.1, float(zoom))
                        close = {
                            'at': [round(c, 4) for c in c0],
                            'radius': round(final_r, 4),
                            'yaw': round(yaw0, 3),
                        }
                        break
                    except KeyError:
                        pass
        out.append({
            't': round(t, 5),
            'name': str(b.get('name', f'beat_{len(out) + 1}')),
            'kind': kind,
            'close': close,
        })
    return out


def _normalize_chapter(ch, idx):
    if not isinstance(ch, dict):
        raise TypeError(f'Chapter {idx} must be a dict, got {type(ch).__name__}')
    name = str(ch.get('name') or ch.get('label') or f'Chapter {idx + 1}')
    out = {
        'name': name,
        'label': str(ch.get('label') or name),
        'beats': _normalize_beats(ch.get('beats')),
        'close_targets': _normalize_close_targets(ch.get('close_targets')),
        'faults': _normalize_faults(ch.get('faults')),
        'foot_trails': _normalize_foot_trails(ch.get('foot_trails')),
        'summary': _normalize_summary(ch.get('summary')),
    }
    if ch.get('compare') is not None:
        out['compare'] = _normalize_compare(ch['compare'])
    elif ch.get('scene') is not None:
        out['scene'] = _unwrap_scene(ch['scene'], times=ch.get('times'), length=ch.get('length'))
    else:
        raise ValueError(f'Chapter {name!r} has neither "scene" nor "compare"')
    return out


def _compress_mesh_actor(actor):
    """Compact large mesh vertex buffers via byte-split frame-delta uint16 + zlib (~6x smaller)."""
    raw_b64 = actor.get('at')
    if not raw_b64 or len(raw_b64) < 65536:
        return actor
    raw = base64.b64decode(raw_b64)
    n_floats = len(raw) // 4
    if n_floats == 0:
        return actor
    stride = len(actor.get('cubes', [])) * 24
    if stride <= 0 or n_floats % stride != 0:
        return actor
    vals = struct.unpack(f'<{n_floats}f', raw)
    lo = min(vals)
    hi = max(vals)
    sc = (hi - lo) / 65534.0 if hi > lo else 1.0
    inv_sc = 1.0 / sc
    q = [max(0, min(65535, int((v - lo) * inv_sc + 0.5))) for v in vals]
    lo_bytes = bytearray(n_floats)
    hi_bytes = bytearray(n_floats)
    for i in range(min(stride, n_floats)):
        v = q[i]
        lo_bytes[i] = v & 0xFF
        hi_bytes[i] = (v >> 8) & 0xFF
    for i in range(stride, n_floats):
        d = (q[i] - q[i - stride]) & 0xFFFF
        lo_bytes[i] = d & 0xFF
        hi_bytes[i] = (d >> 8) & 0xFF
    comp = zlib.compress(bytes(lo_bytes) + bytes(hi_bytes), 6)
    out = dict(actor)
    out.pop('at', None)
    out['atZ'] = {
        'b64': base64.b64encode(comp).decode('ascii'),
        'lo': round(float(lo), 6),
        'sc': float(sc),
        'n': n_floats,
        'stride': stride,
    }
    return out


def _dedup_textures(chapters):
    """Pool identical base64 textures across all chapters/scenes so A/B & multi-chapter HTMLs stay small."""
    pool = []
    index = {}

    def _visit_scene(scene):
        if not scene:
            return
        new_actors = []
        for a in scene.get('actors', []):
            a2 = _compress_mesh_actor(a) if a.get('kind') == 'mesh' else _enrich_rig_actor(a)
            tex = a2.get('texture')
            if isinstance(tex, str) and tex:
                tid = index.get(tex)
                if tid is None:
                    tid = len(pool)
                    index[tex] = tid
                    pool.append(tex)
                a2.pop('texture', None)
                a2['texId'] = tid
            new_actors.append(a2)
        scene['actors'] = new_actors

    for ch in chapters:
        if 'scene' in ch:
            _visit_scene(ch['scene'])
        if 'compare' in ch:
            _visit_scene(ch['compare']['scene_a'])
            _visit_scene(ch['compare']['scene_b'])
    return pool


def build_review_html(chapters, title='Animation Studio Review', compare=None, default_view='hero'):
    """Build a self-contained offline interactive 3D HTML review viewer string."""
    if chapters is None:
        raw_chapters = []
    elif isinstance(chapters, dict):
        raw_chapters = [chapters]
    else:
        raw_chapters = list(chapters)

    norm_chapters = []
    if compare is not None:
        cmp_obj = _normalize_compare(compare)
        if not raw_chapters:
            norm_chapters.append({
                'name': f"{cmp_obj['label_a']} vs {cmp_obj['label_b']}",
                'label': f"{cmp_obj['label_a']} vs {cmp_obj['label_b']}",
                'compare': cmp_obj,
                'beats': [],
                'close_targets': [],
                'faults': [],
                'foot_trails': [],
                'summary': [],
            })
        elif len(raw_chapters) == 1 and isinstance(raw_chapters[0], dict) and 'scene' not in raw_chapters[0] and 'compare' not in raw_chapters[0]:
            merged = dict(raw_chapters[0])
            merged['compare'] = cmp_obj
            norm_chapters.append(_normalize_chapter(merged, 0))
        else:
            for i, ch in enumerate(raw_chapters):
                norm_chapters.append(_normalize_chapter(ch, i))
            norm_chapters.append({
                'name': f"{cmp_obj['label_a']} vs {cmp_obj['label_b']}",
                'label': f"{cmp_obj['label_a']} vs {cmp_obj['label_b']}",
                'compare': cmp_obj,
                'beats': [],
                'close_targets': [],
                'faults': [],
                'foot_trails': [],
                'summary': [],
            })
    else:
        for i, ch in enumerate(raw_chapters):
            norm_chapters.append(_normalize_chapter(ch, i))

    if not norm_chapters:
        raise ValueError('build_review_html requires at least one chapter or a compare pair')

    three_src = THREE_PATH.read_text(encoding='utf-8')
    textures = _dedup_textures(norm_chapters)
    payload = {
        'title': str(title),
        'defaultView': str(default_view or 'hero'),
        'views': {k: list(v) for k, v in cl.VIEWS.items()},
        'presetOrder': PRESET_ORDER,
        'textures': textures,
        'chapters': norm_chapters,
    }
    data_json = json.dumps(payload, separators=(',', ':')).replace('</', '<\\/')
    safe_title = _html.escape(str(title))
    return (
        _TEMPLATE
        .replace('%TITLE%', safe_title)
        .replace('%THREE%', three_src)
        .replace('%PAYLOAD%', data_json)
    )


def write_review_html(out_path, chapters, title='Animation Studio Review', compare=None, default_view='hero'):
    """Write the self-contained interactive 3D HTML review viewer to out_path and return Path."""
    p = Path(out_path)
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(build_review_html(chapters, title=title, compare=compare, default_view=default_view), encoding='utf-8')
    return p


_TEMPLATE = r"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>%TITLE%</title>
<style>
  :root {
    --bg: #111317;
    --panel: #191d24;
    --panel-2: #222833;
    --border: #2e3645;
    --text: #e9edf5;
    --muted: #8f9bb0;
    --accent: #f0a44b;
    --accent-bg: rgba(240, 164, 75, 0.16);
    --cyan: #5bc0eb;
    --danger: #eb6a6a;
  }
  * { box-sizing: border-box; user-select: none; -webkit-user-select: none; }
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    overflow: hidden; background: var(--bg); color: var(--text);
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    font-size: 12px;
  }
  #app {
    display: flex; flex-direction: column; width: 100%; height: 100%;
    overflow: hidden;
  }
  /* Header bar */
  #topbar {
    display: flex; align-items: center; gap: 8px; flex-wrap: wrap;
    padding: 6px 10px; background: var(--panel); border-bottom: 1px solid var(--border);
    min-height: 36px; flex-shrink: 0;
  }
  #title {
    font-weight: 600; font-size: 12.5px; letter-spacing: 0.01em;
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
    max-width: 220px; color: var(--text);
  }
  #chapters {
    display: flex; align-items: center; gap: 4px; flex: 1; min-width: 0;
    overflow-x: auto; scrollbar-width: none;
  }
  #chapters::-webkit-scrollbar { display: none; }
  #chapters.hidden { display: none; }
  #summary-badges {
    display: flex; align-items: center; gap: 4px; flex-wrap: wrap;
  }
  #summary-badges.hidden { display: none; }
  .sum-badge {
    display: inline-flex; align-items: center; gap: 4px;
    padding: 2px 7px; border-radius: 999px;
    font-size: 10.5px; font-weight: 600; line-height: 1.3;
    font-variant-numeric: tabular-nums; white-space: nowrap;
    background: var(--panel-2); border: 1px solid var(--border); color: #cbd5e1;
  }
  .sum-badge.ok {
    background: rgba(34, 197, 94, 0.14); border-color: rgba(34, 197, 94, 0.55); color: #86efac;
  }
  .sum-badge.bad {
    background: rgba(239, 68, 68, 0.18); border-color: rgba(239, 68, 68, 0.65); color: #fca5a5;
  }
  .sum-badge.warn {
    background: rgba(245, 158, 11, 0.16); border-color: rgba(245, 158, 11, 0.6); color: #fcd34d;
  }
  #compare-seg {
    display: none; align-items: center; gap: 2px; margin-left: auto;
    background: var(--bg); padding: 2px; border-radius: 6px; border: 1px solid var(--border);
  }
  #compare-seg.visible { display: flex; }
  /* Buttons */
  .btn {
    appearance: none; border: 1px solid var(--border); background: var(--panel-2);
    color: var(--text); border-radius: 5px; padding: 3px 8px;
    font: inherit; font-size: 11px; font-weight: 500; line-height: 1.35;
    cursor: pointer; white-space: nowrap; transition: background 0.12s, border-color 0.12s, color 0.12s;
  }
  .btn:hover { background: #2b3240; border-color: #424e63; }
  .btn:active { transform: translateY(0.5px); }
  .btn.hidden { display: none; }
  .btn.active {
    background: var(--accent-bg); border-color: var(--accent); color: #ffd39b;
  }
  .btn.danger-active {
    background: rgba(239, 68, 68, 0.2); border-color: #ef4444; color: #fecaca;
  }
  .btn.tweak-active {
    background: rgba(91, 192, 235, 0.18); border-color: var(--cyan); color: #bae6fd;
  }
  .btn.primary {
    background: var(--accent); border-color: var(--accent); color: #16120c; font-weight: 700;
    min-width: 30px;
  }
  .btn.primary:hover { background: #f5b466; }
  .btn.seg {
    border: none; background: transparent; padding: 2px 7px; border-radius: 4px; color: var(--muted);
  }
  .btn.seg.active { background: var(--panel-2); color: var(--text); }
  .btn.tab { border-radius: 999px; padding: 2px 10px; }
  .btn.icon { padding: 3px 7px; font-size: 11.5px; }
  /* Workspace (stage + optional pose tweak drawer) */
  #workspace {
    display: flex; flex-direction: row; flex: 1; min-height: 0; width: 100%;
    overflow: hidden; background: #0c0e12;
  }
  /* Stage */
  #stage {
    position: relative; flex: 1; min-width: 0; min-height: 0; width: 100%;
    display: grid; grid-template-columns: 1fr; background: #0c0e12; overflow: hidden;
  }
  #stage.split { grid-template-columns: 1fr 1fr; gap: 2px; }
  .vp {
    position: relative; width: 100%; height: 100%; min-width: 0; min-height: 0;
    overflow: hidden; background: #101318;
  }
  .vp.hidden { display: none; }
  .vp canvas {
    display: block; width: 100%; height: 100%; cursor: grab; touch-action: none;
  }
  .vp canvas.dragging { cursor: grabbing; }
  .vp-badge {
    position: absolute; top: 8px; left: 8px; pointer-events: none;
    background: rgba(16, 19, 24, 0.76); backdrop-filter: blur(4px);
    border: 1px solid rgba(255, 255, 255, 0.12); color: var(--text);
    border-radius: 5px; padding: 3px 8px; font-size: 11px; font-weight: 600;
    display: none; align-items: center; gap: 6px;
  }
  .vp-badge.visible { display: flex; }
  .vp-badge .tag {
    background: var(--accent); color: #16120c; border-radius: 3px;
    padding: 0 4px; font-size: 10px; font-weight: 800;
  }
  .vp-badge .sub { color: var(--muted); font-weight: 500; font-variant-numeric: tabular-nums; }
  #hud-chip {
    position: absolute; top: 8px; right: 8px; pointer-events: none;
    background: rgba(16, 19, 24, 0.74); backdrop-filter: blur(4px);
    border: 1px solid rgba(255, 255, 255, 0.12); color: var(--text);
    border-radius: 5px; padding: 3px 8px; font-size: 11px;
    display: flex; align-items: center; gap: 6px; max-width: calc(100% - 20px);
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }
  #hud-chip .dot {
    width: 6px; height: 6px; border-radius: 50%; background: var(--accent); flex-shrink: 0;
  }
  #fault-pill {
    position: absolute; bottom: 8px; left: 8px; z-index: 6; pointer-events: none;
    background: rgba(42, 12, 16, 0.88); backdrop-filter: blur(4px);
    border: 1px solid rgba(239, 68, 68, 0.85); color: #fee2e2;
    border-radius: 6px; padding: 4px 9px; font-size: 11px;
    display: none; align-items: center; gap: 6px; max-width: calc(100% - 16px);
    box-shadow: 0 2px 10px rgba(0, 0, 0, 0.45);
  }
  #fault-pill.visible { display: flex; }
  #fault-pill .fdot {
    width: 7px; height: 7px; border-radius: 50%; background: #ef4444;
    box-shadow: 0 0 8px #ef4444; flex-shrink: 0;
  }
  #fault-pill .ftag {
    background: #ef4444; color: #fff; border-radius: 3px; padding: 0 4px;
    font-size: 9.5px; font-weight: 800; text-transform: uppercase; letter-spacing: 0.03em;
    flex-shrink: 0;
  }
  #fault-pill-text {
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
    font-variant-numeric: tabular-nums;
  }
  #hud-hint {
    position: absolute; bottom: 8px; right: 8px; pointer-events: none;
    background: rgba(16, 19, 24, 0.62); color: #b7c2d6;
    border-radius: 4px; padding: 2px 7px; font-size: 10.5px;
  }
  /* Collapsible Pose Tweak Drawer */
  #tweak-drawer {
    width: 268px; flex-shrink: 0; background: var(--panel);
    border-left: 1px solid var(--border);
    display: flex; flex-direction: column; gap: 7px;
    padding: 8px 10px; overflow-y: auto; z-index: 8;
  }
  #tweak-drawer.hidden { display: none; }
  .tw-head {
    display: flex; align-items: center; gap: 6px;
  }
  .tw-title {
    font-weight: 700; font-size: 11.5px; color: var(--text); letter-spacing: 0.01em;
  }
  .tw-count {
    font-size: 10px; font-weight: 700; padding: 1px 6px; border-radius: 999px;
    background: rgba(91, 192, 235, 0.16); color: #7dd3fc; border: 1px solid rgba(91, 192, 235, 0.4);
  }
  .tw-count.hidden { display: none; }
  .tw-field {
    display: flex; flex-direction: column; gap: 4px;
  }
  .tw-field.hidden { display: none; }
  .tw-label {
    font-size: 10px; font-weight: 600; color: var(--muted);
    text-transform: uppercase; letter-spacing: 0.04em;
  }
  .tw-input, .tw-select {
    width: 100%; background: var(--bg); color: var(--text);
    border: 1px solid var(--border); border-radius: 5px;
    padding: 4px 7px; font: inherit; font-size: 11px; outline: none;
    user-select: text; -webkit-user-select: text;
  }
  .tw-input:focus, .tw-select:focus { border-color: var(--cyan); }
  .tw-sliders {
    display: flex; flex-direction: column; gap: 5px;
    background: rgba(12, 14, 18, 0.45); border: 1px solid var(--border);
    border-radius: 6px; padding: 6px 8px;
  }
  .tw-axis {
    display: grid; grid-template-columns: 48px 1fr 36px; align-items: center; gap: 6px;
  }
  .tw-ax-lbl {
    font-size: 10.5px; font-weight: 600; color: #cbd5e1; cursor: pointer;
  }
  .tw-ax-lbl.ax-x { color: #fca5a5; }
  .tw-ax-lbl.ax-y { color: #86efac; }
  .tw-ax-lbl.ax-z { color: #93c5fd; }
  .tw-slider {
    width: 100%; margin: 0; accent-color: var(--cyan); cursor: pointer; height: 14px;
  }
  .tw-val {
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    font-size: 10.5px; text-align: right; color: var(--text);
    font-variant-numeric: tabular-nums;
  }
  .tw-actions {
    display: flex; align-items: center; gap: 5px; flex-wrap: wrap;
  }
  .tw-note-wrap {
    display: flex; flex-direction: column; gap: 3px;
  }
  #tweak-note {
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    font-size: 10px; color: #bae6fd; background: #0d1015;
    border: 1px solid var(--border); border-radius: 5px; padding: 4px 6px;
    width: 100%; user-select: text; -webkit-user-select: text;
  }
  #tw-toast {
    font-size: 10px; font-weight: 700; color: #86efac;
    opacity: 0; transition: opacity 0.18s; margin-left: auto;
  }
  #tw-toast.show { opacity: 1; }
  #tweak-mesh-note {
    display: none; font-size: 11px; line-height: 1.4; color: var(--muted);
    background: rgba(12, 14, 18, 0.55); border: 1px solid var(--border);
    border-radius: 6px; padding: 8px;
  }
  #tweak-mesh-note.visible { display: block; }
  #tweak-rig-body.hidden { display: none; }
  /* Bottom dock */
  #dock {
    background: var(--panel); border-top: 1px solid var(--border);
    padding: 7px 10px 8px; display: flex; flex-direction: column; gap: 6px;
    flex-shrink: 0;
  }
  .row {
    display: flex; align-items: center; gap: 5px; flex-wrap: wrap;
  }
  .sep {
    width: 1px; height: 16px; background: var(--border); margin: 0 2px; flex-shrink: 0;
  }
  .spacer { flex: 1; min-width: 4px; }
  /* Timeline scrubber */
  #timeline-row {
    display: flex; align-items: center; gap: 8px; width: 100%;
  }
  #scrubber {
    position: relative; flex: 1; height: 24px; cursor: pointer;
    display: flex; align-items: center; touch-action: none;
  }
  #track {
    position: relative; width: 100%; height: 5px; border-radius: 999px;
    background: #2b3240; overflow: visible;
  }
  #fill {
    position: absolute; left: 0; top: 0; bottom: 0; width: 0%;
    background: var(--accent); border-radius: 999px; pointer-events: none;
  }
  #thumb {
    position: absolute; top: 50%; left: 0%; width: 12px; height: 12px;
    border-radius: 50%; background: #fff; border: 2px solid var(--accent);
    transform: translate(-50%, -50%); pointer-events: none;
    box-shadow: 0 1px 4px rgba(0, 0, 0, 0.6);
  }
  #beats, #fault-pins {
    position: absolute; left: 0; right: 0; top: 0; bottom: 0; pointer-events: none;
  }
  .beat-pin {
    position: absolute; top: 50%; transform: translate(-50%, -50%);
    width: 9px; height: 9px; border-radius: 50%;
    background: var(--cyan); border: 1.5px solid #111317;
    cursor: pointer; pointer-events: auto; z-index: 3;
    transition: transform 0.1s, background 0.1s;
  }
  .beat-pin.contact {
    background: var(--accent); width: 10px; height: 10px; border-radius: 2px;
    transform: translate(-50%, -50%) rotate(45deg);
  }
  .beat-pin:hover, .beat-pin.active {
    transform: translate(-50%, -50%) scale(1.32);
    border-color: #ffffff; z-index: 5;
  }
  .beat-pin.contact:hover, .beat-pin.contact.active {
    transform: translate(-50%, -50%) rotate(45deg) scale(1.3);
  }
  .beat-tip, .fault-tip {
    position: absolute; bottom: 18px; left: 50%; transform: translateX(-50%);
    background: #0d1015; border: 1px solid var(--border); color: var(--text);
    padding: 2px 6px; border-radius: 4px; font-size: 10px; white-space: nowrap;
    pointer-events: none; opacity: 0; transition: opacity 0.1s; z-index: 12;
  }
  .beat-pin.contact .beat-tip { transform: translateX(-50%) rotate(-45deg); bottom: 16px; }
  .beat-pin:hover .beat-tip, .fault-pin:hover .fault-tip { opacity: 1; }
  .fault-pin {
    position: absolute; top: 50%; transform: translate(-50%, -50%);
    width: 5px; height: 15px; border-radius: 2px;
    background: #ef4444; border: 1px solid #fecaca;
    box-shadow: 0 0 6px rgba(239, 68, 68, 0.75);
    cursor: pointer; pointer-events: auto; z-index: 4;
    transition: transform 0.1s, background 0.1s, box-shadow 0.1s;
  }
  .fault-pin::after {
    content: ""; position: absolute; top: -4px; bottom: -4px; left: -4px; right: -4px;
  }
  .fault-pin:hover, .fault-pin.active {
    background: #ff4545; border-color: #ffffff;
    box-shadow: 0 0 10px rgba(239, 68, 68, 0.95);
    transform: translate(-50%, -50%) scale(1.22); z-index: 7;
  }
  .fault-tip {
    border-color: rgba(239, 68, 68, 0.75); border-left: 3px solid #ef4444; color: #fee2e2;
  }
  #time-readout {
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    font-size: 11px; color: var(--text); font-variant-numeric: tabular-nums;
    white-space: nowrap; min-width: 78px; text-align: right;
  }
  @media (max-width: 759px) {
    #workspace { flex-direction: column; }
    #tweak-drawer {
      width: 100%; max-height: 220px; border-left: none;
      border-top: 1px solid var(--border); padding: 6px 8px; gap: 5px;
    }
    .tw-sliders { padding: 5px 7px; gap: 4px; }
  }
  @media (max-width: 540px) {
    #hud-hint { display: none; }
    #topbar { padding: 5px 8px; gap: 5px; }
    #dock { padding: 6px 8px 7px; gap: 5px; }
    .btn { padding: 3px 6px; font-size: 10.5px; }
    .sep { display: none; }
    #title { max-width: 140px; }
  }
</style>
</head>
<body>
<div id="app">
  <div id="topbar">
    <div id="title">%TITLE%</div>
    <div id="chapters" class="hidden"></div>
    <div id="summary-badges" class="hidden"></div>
    <div id="compare-seg">
      <button class="btn seg active" data-cmp="split">Split A|B</button>
      <button class="btn seg" data-cmp="a">A only</button>
      <button class="btn seg" data-cmp="b">B only</button>
    </div>
  </div>

  <div id="workspace">
    <div id="stage">
      <div class="vp" id="vp-a">
        <canvas id="canvas-a"></canvas>
        <div class="vp-badge" id="badge-a"><span class="tag">A</span><span class="lbl"></span><span class="sub"></span></div>
      </div>
      <div class="vp hidden" id="vp-b">
        <canvas id="canvas-b"></canvas>
        <div class="vp-badge" id="badge-b"><span class="tag">B</span><span class="lbl"></span><span class="sub"></span></div>
      </div>
      <div id="hud-chip"><span class="dot"></span><span id="hud-text">Hero</span></div>
      <div id="fault-pill"><span class="fdot"></span><span class="ftag" id="fault-pill-tag">FAULT</span><span id="fault-pill-text"></span></div>
      <div id="hud-hint">Drag: orbit · Shift/Right-drag: pan · Wheel: zoom · Space: play</div>
    </div>

    <aside id="tweak-drawer" class="hidden" aria-label="Pose Tweak">
      <div class="tw-head">
        <span class="tw-title">Pose Tweak</span>
        <span class="tw-count hidden" id="tw-count">0</span>
        <span class="spacer"></span>
        <button class="btn" id="btn-tw-reset-all" title="Reset all tweaked bones">Reset All</button>
        <button class="btn icon" id="btn-tw-close" title="Close Pose Tweak (T)">&times;</button>
      </div>
      <div id="tweak-mesh-note">
        This scene uses baked mesh actors (soft-bent or duet cache). Pose Tweak requires a rig actor with bone transforms.
      </div>
      <div id="tweak-rig-body">
        <div class="tw-field hidden" id="tw-actor-row">
          <label class="tw-label" for="tweak-actor">Actor</label>
          <select class="tw-select" id="tweak-actor"></select>
        </div>
        <div class="tw-field">
          <label class="tw-label" for="tweak-bone">Bone</label>
          <input class="tw-input" id="tweak-search" type="text" placeholder="Filter bones (head, jaw, tail...)" autocomplete="off">
          <select class="tw-select" id="tweak-bone"></select>
        </div>
        <div class="tw-sliders">
          <div class="tw-axis">
            <span class="tw-ax-lbl ax-x" data-axis="0" title="Double-click to reset Pitch">Pitch X</span>
            <input class="tw-slider" id="tw-sl-x" type="range" min="-60" max="60" step="1" value="0">
            <span class="tw-val" id="tw-val-x">0&deg;</span>
          </div>
          <div class="tw-axis">
            <span class="tw-ax-lbl ax-y" data-axis="1" title="Double-click to reset Yaw">Yaw Y</span>
            <input class="tw-slider" id="tw-sl-y" type="range" min="-60" max="60" step="1" value="0">
            <span class="tw-val" id="tw-val-y">0&deg;</span>
          </div>
          <div class="tw-axis">
            <span class="tw-ax-lbl ax-z" data-axis="2" title="Double-click to reset Roll">Roll Z</span>
            <input class="tw-slider" id="tw-sl-z" type="range" min="-60" max="60" step="1" value="0">
            <span class="tw-val" id="tw-val-z">0&deg;</span>
          </div>
        </div>
        <div class="tw-actions">
          <button class="btn" id="btn-tw-reset-bone">Reset Bone</button>
          <button class="btn primary" id="btn-tw-copy">Copy Pose Note</button>
          <span id="tw-toast">Copied!</span>
        </div>
        <div class="tw-note-wrap">
          <input id="tweak-note" type="text" readonly value="" placeholder="Adjust sliders to build a pose note...">
        </div>
      </div>
    </aside>
  </div>

  <div id="dock">
    <div id="timeline-row">
      <div id="scrubber" title="Drag to scrub timeline">
        <div id="track">
          <div id="fill"></div>
          <div id="beats"></div>
          <div id="fault-pins"></div>
          <div id="thumb"></div>
        </div>
      </div>
      <div id="time-readout">0.00 / 0.00s</div>
    </div>

    <div class="row" id="play-row">
      <button class="btn icon" id="btn-prev" title="Previous frame (Left Arrow)">&#9664;|</button>
      <button class="btn primary" id="btn-play" title="Play / Pause (Space)">&#9646;&#9646;</button>
      <button class="btn icon" id="btn-next" title="Next frame (Right Arrow)">|&#9654;</button>
      <button class="btn active" id="btn-loop" title="Toggle loop (L)">Loop</button>
      <span class="sep"></span>
      <button class="btn spd" data-spd="0.25">0.25x</button>
      <button class="btn spd" data-spd="0.5">0.5x</button>
      <button class="btn spd active" data-spd="1">1x</button>
      <button class="btn spd" data-spd="2">2x</button>
      <span class="spacer"></span>
      <button class="btn hidden" id="btn-faults" title="Toggle 3D Fault X-Ray & Ground Foot Trails (F)">Faults</button>
      <button class="btn" id="btn-tweak" title="Toggle live Pose Tweak drawer (T)">Tweak</button>
      <button class="btn" id="btn-black" title="Silhouette mode on white paper (B)">Black</button>
      <button class="btn active" id="btn-ground" title="Toggle savanna ground (G)">Ground</button>
      <button class="btn active" id="btn-shadows" title="Toggle soft shadows">Shadows</button>
    </div>

    <div class="row" id="cam-row">
      <button class="btn cam active" data-cam="hero">Hero</button>
      <button class="btn cam" data-cam="side">Side</button>
      <button class="btn cam" data-cam="other">Other</button>
      <button class="btn cam" data-cam="front">Front</button>
      <button class="btn cam" data-cam="back">Back</button>
      <button class="btn cam" data-cam="above">Above</button>
      <button class="btn cam" data-cam="low">Low</button>
      <button class="btn cam" data-cam="under">Under</button>
      <button class="btn" id="btn-close" title="Zoom to contact beat / target (C to cycle)">Close</button>
    </div>
  </div>
</div>

<script>%THREE%</script>
<script>
(() => {
  'use strict';

  const PAYLOAD = %PAYLOAD%;
  const VIEWS = PAYLOAD.views || {
    hero: [-38, 14], side: [-90, 5], other: [90, 5], front: [0, 8],
    back: [180, 12], above: [-90, 62], low: [-52, -1], under: [0, -82]
  };
  const FACES = ['east', 'west', 'up', 'down', 'south', 'north'];
  const rad = v => v * Math.PI / 180;
  const clamp = (v, lo, hi) => Math.max(lo, Math.min(hi, v));
  const turn = (o, r) => o.rotation.set(rad(-r[0]), rad(r[1]), rad(-r[2]), 'ZYX');

  function makeBoxGeo(c, tw, th) {
    const g = new THREE.BoxGeometry(...c.size.map(v => Math.max(v, 0.02)));
    const uv = g.attributes.uv;
    FACES.forEach((f, i) => {
      const face = c.uv && c.uv[f];
      if (!face) return;
      const [u0, v0] = face.uv, [w, h] = face.uv_size;
      for (let j = i * 4; j < i * 4 + 4; j++) {
        uv.setXY(j, (u0 + uv.getX(j) * w) / tw, 1 - (v0 + (1 - uv.getY(j)) * h) / th);
      }
    });
    return g;
  }

  function makeEarthTexture(base, spread, rng) {
    const c = document.createElement('canvas');
    c.width = c.height = 128;
    const x = c.getContext('2d');
    for (let j = 0; j < 128; j++) {
      for (let i = 0; i < 128; i++) {
        const k = 1 + (rng() - 0.5) * spread;
        const d = ((i >> 4) + (j >> 4)) & 1 ? 0.965 : 1;
        x.fillStyle = `rgb(${base.map(v => Math.round(v * k * d)).join()})`;
        x.fillRect(i, j, 1, 1);
      }
    }
    const t = new THREE.CanvasTexture(c);
    t.magFilter = THREE.NearestFilter;
    t.wrapS = t.wrapT = THREE.RepeatWrapping;
    return t;
  }

  // Scratch math objects reused during bone matrix slerp & hierarchical Pose Tweak (zero per-frame allocations)
  const _mA = new THREE.Matrix4(), _mB = new THREE.Matrix4();
  const _mOrig = new THREE.Matrix4(), _mInv = new THREE.Matrix4();
  const _mLocal = new THREE.Matrix4(), _mRot = new THREE.Matrix4(), _mTmp = new THREE.Matrix4();
  const _eul = new THREE.Euler(0, 0, 0, 'ZYX');
  const _pA = new THREE.Vector3(), _pB = new THREE.Vector3();
  const _qA = new THREE.Quaternion(), _qB = new THREE.Quaternion();
  const _sA = new THREE.Vector3(), _sB = new THREE.Vector3();
  const _camRight = new THREE.Vector3(), _camUp = new THREE.Vector3();

  function setMat3x4(mat, m) {
    mat.set(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], 0, 0, 0, 1);
  }

  function invertMat4(dst, src) {
    dst.copy(src);
    if (typeof dst.invert === 'function') return dst.invert();
    return dst.getInverse(src);
  }

  function buildRigHierarchy(bones) {
    const n = bones.length;
    const nameToIdx = new Map();
    for (let i = 0; i < n; i++) nameToIdx.set(bones[i].name, i);
    const parentIdx = new Int32Array(n);
    const children = Array.from({ length: n }, () => []);
    const roots = [];
    for (let i = 0; i < n; i++) {
      const pName = bones[i].parent;
      const pi = (pName && nameToIdx.has(pName) && nameToIdx.get(pName) !== i) ? nameToIdx.get(pName) : -1;
      parentIdx[i] = pi;
      if (pi >= 0) children[pi].push(i);
      else roots.push(i);
    }
    const topoOrder = [];
    const visited = new Uint8Array(n);
    const queue = roots.slice();
    while (queue.length) {
      const idx = queue.shift();
      if (visited[idx]) continue;
      visited[idx] = 1;
      topoOrder.push(idx);
      const kids = children[idx];
      for (let k = 0; k < kids.length; k++) {
        if (!visited[kids[k]]) queue.push(kids[k]);
      }
    }
    for (let i = 0; i < n; i++) {
      if (!visited[i]) topoOrder.push(i);
    }
    return { parentIdx, topoOrder };
  }

  function bonePriority(name) {
    const s = String(name || '').toLowerCase();
    if (s === 'head') return 0;
    if (/^(jaw|mouth|snout|muzzle|beak)/.test(s)) return 1;
    if (/^neck/.test(s)) return 2;
    if (/^(ear|eye|brow|antenna|mandible|whisker|mane|crest|horn)/.test(s)) return 3;
    if (/^(chest|thorax|shoulder|withers)/.test(s)) return 4;
    if (/^(waist|spine|back|torso|body|belly)/.test(s)) return 5;
    if (/^(hip|pelvis|rump|abdomen|gaster)/.test(s)) return 6;
    if (/^tail/.test(s)) return 7;
    if (/^(leg|arm|paw|foot|feet|hoof|thigh|shin|knee|ankle|wing|claw|fl_|fr_|bl_|br_|hl_|hr_)/.test(s)) return 8;
    return 9;
  }

  function sortBonesForDirector(bones) {
    return bones.slice().sort((a, b) => {
      const pa = bonePriority(a.name), pb = bonePriority(b.name);
      if (pa !== pb) return pa - pb;
      return a.name.localeCompare(b.name, undefined, { numeric: true, sensitivity: 'base' });
    });
  }

  function findBracket(times, t) {
    const n = times.length;
    if (n <= 1) return [0, 0, 0];
    if (t <= times[0]) return [0, 0, 0];
    if (t >= times[n - 1]) return [n - 1, n - 1, 0];
    let lo = 0, hi = n - 1;
    while (lo + 1 < hi) {
      const mid = (lo + hi) >> 1;
      if (times[mid] <= t) lo = mid; else hi = mid;
    }
    const span = times[hi] - times[lo];
    const u = span > 1e-7 ? clamp((t - times[lo]) / span, 0, 1) : 0;
    return [lo, hi, u];
  }

  async function decodeCompressedVerts(atZ) {
    const bin = Uint8Array.from(atob(atZ.b64), c => c.charCodeAt(0));
    const ds = new DecompressionStream('deflate');
    const ab = await new Response(new Blob([bin]).stream().pipeThrough(ds)).arrayBuffer();
    const bytes = new Uint8Array(ab);
    const n = atZ.n, stride = atZ.stride, lo = atZ.lo, sc = atZ.sc;
    const q = new Uint16Array(n);
    const out = new Float32Array(n);
    for (let i = 0; i < Math.min(stride, n); i++) {
      const v = bytes[i] | (bytes[n + i] << 8);
      q[i] = v;
      out[i] = lo + v * sc;
    }
    for (let i = stride; i < n; i++) {
      const d = bytes[i] | (bytes[n + i] << 8);
      const v = (q[i - stride] + d) & 0xFFFF;
      q[i] = v;
      out[i] = lo + v * sc;
    }
    return out;
  }

  class StudioViewport {
    constructor(canvas) {
      this.canvas = canvas;
      this.renderer = new THREE.WebGLRenderer({ canvas, antialias: true, preserveDrawingBuffer: false });
      this.renderer.shadowMap.enabled = true;
      this.renderer.shadowMap.type = THREE.PCFSoftShadowMap;
      this.scene = new THREE.Scene();
      this.cam = new THREE.PerspectiveCamera(26, 1, 0.01, 200);

      this.hemi = new THREE.HemisphereLight('#fff6e2', '#8a7650', 0.78);
      this.scene.add(this.hemi);

      this.sun = new THREE.DirectionalLight('#fff1cf', 0.72);
      this.sun.castShadow = true;
      this.sun.shadow.mapSize.set(2048, 2048);
      this.sun.shadow.bias = -0.0006;
      Object.assign(this.sun.shadow.camera, { left: -6, right: 6, top: 6, bottom: -6, near: 0.5, far: 40 });
      this.scene.add(this.sun);
      this.scene.add(this.sun.target);

      this.underLight = new THREE.DirectionalLight('#fff6e8', 0.0);
      this.scene.add(this.underLight);
      this.scene.add(this.underLight.target);

      this.groundGroup = new THREE.Group();
      this.scene.add(this.groundGroup);
      this.trailGroup = new THREE.Group();
      this.scene.add(this.trailGroup);
      this.actorGroup = new THREE.Group();
      this.scene.add(this.actorGroup);

      this.disposables = [];
      this.trailDisposables = [];
      this.actors = [];
      this.sceneData = null;
      this.skyColor = new THREE.Color('#bcd3df');
      this.fog = new THREE.Fog(this.skyColor, 26, 60);
      this.lastBlack = null;
      this.lastShadows = null;
      this.lastW = 0;
      this.lastH = 0;
      this.loadGen = 0;
    }

    clearTrails() {
      while (this.trailGroup.children.length) this.trailGroup.remove(this.trailGroup.children[0]);
      this.trailDisposables.forEach(d => { if (d && typeof d.dispose === 'function') d.dispose(); });
      this.trailDisposables = [];
    }

    loadTrails(footTrails) {
      this.clearTrails();
      if (!footTrails || !footTrails.length) return;

      const linePos = [];
      const lineCol = [];
      const ptPos = [];
      const ptCol = [];
      // Emerald green (#22c55e) for planted, bright red (#ef4444) for sliding
      const G = [0.133, 0.773, 0.369];
      const R = [0.937, 0.267, 0.267];
      const Y_LIFT = 0.015;

      footTrails.forEach(tr => {
        const pts = tr.pts || [];
        for (let i = 0; i < pts.length; i++) {
          const p = pts[i];
          const wx = -p[0] / 16, wy = p[1] / 16 + Y_LIFT, wz = p[2] / 16;
          const colP = p[3] ? R : G;
          ptPos.push(wx, wy, wz);
          ptCol.push(colP[0], colP[1], colP[2]);
          if (i + 1 < pts.length) {
            const q = pts[i + 1];
            const qx = -q[0] / 16, qy = q[1] / 16 + Y_LIFT, qz = q[2] / 16;
            const colS = (p[3] || q[3]) ? R : G;
            linePos.push(wx, wy, wz, qx, qy, qz);
            lineCol.push(colS[0], colS[1], colS[2], colS[0], colS[1], colS[2]);
          }
        }
      });

      if (linePos.length) {
        const lg = new THREE.BufferGeometry();
        lg.setAttribute('position', new THREE.Float32BufferAttribute(linePos, 3));
        lg.setAttribute('color', new THREE.Float32BufferAttribute(lineCol, 3));
        const lm = new THREE.LineBasicMaterial({ vertexColors: true });
        const lines = new THREE.LineSegments(lg, lm);
        lines.frustumCulled = false;
        this.trailGroup.add(lines);
        this.trailDisposables.push(lg, lm);
      }
      if (ptPos.length) {
        const pg = new THREE.BufferGeometry();
        pg.setAttribute('position', new THREE.Float32BufferAttribute(ptPos, 3));
        pg.setAttribute('color', new THREE.Float32BufferAttribute(ptCol, 3));
        const pm = new THREE.PointsMaterial({ vertexColors: true, size: 4.5, sizeAttenuation: false });
        const dots = new THREE.Points(pg, pm);
        dots.frustumCulled = false;
        this.trailGroup.add(dots);
        this.trailDisposables.push(pg, pm);
      }
    }

    clearScene() {
      this.loadGen += 1;
      this.clearTrails();
      while (this.actorGroup.children.length) this.actorGroup.remove(this.actorGroup.children[0]);
      while (this.groundGroup.children.length) this.groundGroup.remove(this.groundGroup.children[0]);
      this.disposables.forEach(d => { if (d && typeof d.dispose === 'function') d.dispose(); });
      this.disposables = [];
      this.actors = [];
      this.sceneData = null;
      this.lastBlack = null;
      this.lastShadows = null;
    }

    loadScene(data) {
      this.clearScene();
      const myGen = this.loadGen;
      this.sceneData = data;
      this.skyColor = new THREE.Color(data.bg || '#bcd3df');
      this.fog = new THREE.Fog(this.skyColor, 26, 60);

      // Procedural savanna ground (exact clip_look.py seeded texture & step geometry)
      let seed = 7;
      const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
      const topTex = makeEarthTexture([150, 138, 98], 0.16, rnd);
      const sideTex = makeEarthTexture([139, 103, 70], 0.22, rnd);
      const topMat = new THREE.MeshLambertMaterial({ map: topTex });
      const sideMat = new THREE.MeshLambertMaterial({ map: sideTex });
      this.disposables.push(topTex, sideTex, topMat, sideMat);

      const addSlab = (x0, x1, y0, y1, z0, z1) => {
        const g = new THREE.BoxGeometry(x1 - x0, y1 - y0, z1 - z0);
        const uv = g.attributes.uv, p = g.attributes.position;
        for (let i = 0; i < 24; i++) {
          const f = i >> 2;
          const X = p.getX(i) + (x0 + x1) / 2;
          const Y = p.getY(i) + (y0 + y1) / 2;
          const Z = p.getZ(i) + (z0 + z1) / 2;
          uv.setXY(i, ...(f < 2 ? [Z / 8, Y / 8] : f < 4 ? [X / 8, Z / 8] : [X / 8, Y / 8]));
        }
        const m = new THREE.Mesh(g, [sideMat, sideMat, topMat, sideMat, sideMat, sideMat]);
        m.position.set((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2);
        m.receiveShadow = true;
        m.castShadow = true;
        this.groundGroup.add(m);
        this.disposables.push(g);
      };
      if (data.step) {
        const [z, h] = data.step.map(v => v / 16);
        addSlab(-40, 40, -3, 0, z, 60);
        addSlab(-40, 40, -3, h, -60, z);
      } else {
        addSlab(-120, 120, -3, 0, -120, 120);
      }

      // Build actors (rig or mesh) with both textured and silhouette materials
      const actorList = data.actors || [];
      this.actors = actorList.map((a, ai) => {
        const img = new Image();
        const tex = new THREE.Texture(img);
        tex.magFilter = tex.minFilter = THREE.NearestFilter;
        tex.generateMipmaps = false;
        img.onload = () => { tex.needsUpdate = true; requestDraw(); };
        img.src = (a.texId != null && PAYLOAD.textures) ? PAYLOAD.textures[a.texId] : a.texture;

        const bcol = a.blackColor || (actorList.length > 1 && ai > 0 ? '#8c867a' : '#000000');
        const texturedMat = new THREE.MeshLambertMaterial({ map: tex, alphaTest: 0.45, side: THREE.DoubleSide });
        const blackMat = new THREE.MeshBasicMaterial({ color: bcol, side: THREE.DoubleSide });
        const faultMat = new THREE.MeshLambertMaterial({
          color: '#ff2e2e', emissive: '#dc2626', emissiveIntensity: 0.78, side: THREE.DoubleSide,
        });
        const faultBlackMat = new THREE.MeshBasicMaterial({ color: '#ef4444', side: THREE.DoubleSide });
        this.disposables.push(tex, texturedMat, blackMat, faultMat, faultBlackMat);

        if (a.kind === 'mesh') {
          const uv = [], ix = [];
          a.cubes.forEach((fs, c) => fs.forEach(q => [0, 1, 2, 0, 2, 3].forEach(i => {
            ix.push(c * 8 + q[i][0]);
            uv.push(q[i][1], 1 - q[i][2]);
          })));
          const g = new THREE.BufferGeometry();
          const P = new Float32Array(ix.length * 3);
          g.setAttribute('position', new THREE.BufferAttribute(P, 3));
          g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
          const mesh = new THREE.Mesh(g, texturedMat);
          mesh.castShadow = mesh.receiveShadow = true;
          mesh.frustumCulled = false;
          this.actorGroup.add(mesh);
          this.disposables.push(g);

          const raw = a.at ? Uint8Array.from(atob(a.at), c => c.charCodeAt(0)) : new Uint8Array(0);
          const rec = {
            kind: 'mesh', a, g, P, ix, v: new Float32Array(raw.buffer),
            stride: a.cubes.length * 24,
            meshes: [mesh], texturedMat, blackMat, faultMat, faultBlackMat,
            lastFaultKey: '',
          };
          if (a.atZ) {
            decodeCompressedVerts(a.atZ).then(v => {
              if (this.loadGen === myGen) { rec.v = v; requestDraw(); }
            });
          }
          return rec;
        }

        const root = new THREE.Group();
        const groups = {};
        const boneMeshes = {};
        const meshes = [];
        root.scale.set(-1 / 16, 1 / 16, 1 / 16);
        this.actorGroup.add(root);

        a.bones.forEach(b => {
          const g = new THREE.Group();
          g.matrixAutoUpdate = false;
          groups[b.name] = g;
          boneMeshes[b.name] = [];
          root.add(g);
          (b.cubes || []).forEach(c => {
            const bg = makeBoxGeo(c, a.w, a.h);
            this.disposables.push(bg);
            const m = new THREE.Mesh(bg, texturedMat);
            m.castShadow = m.receiveShadow = true;
            meshes.push(m);
            boneMeshes[b.name].push(m);
            const mid = [0, 1, 2].map(i => c.origin[i] + c.size[i] / 2);
            if (c.rotation) {
              const h = new THREE.Group(), p = c.pivot || [0, 0, 0];
              h.position.set(...p);
              turn(h, c.rotation);
              m.position.set(...mid.map((v, i) => v - p[i]));
              h.add(m);
              g.add(h);
            } else {
              m.position.set(...mid);
              g.add(m);
            }
          });
        });
        const { parentIdx, topoOrder } = buildRigHierarchy(a.bones);
        const deltaWorldMats = a.bones.map(() => new THREE.Matrix4());
        const hasDelta = new Uint8Array(a.bones.length);
        return {
          kind: 'rig', a, groups, boneMeshes, meshes,
          texturedMat, blackMat, faultMat, faultBlackMat,
          parentIdx, topoOrder, deltaWorldMats, hasDelta,
          lastFaultKey: '',
        };
      });
    }

    poseAt(t, actorTweaks) {
      if (!this.sceneData || !this.sceneData.frames.length) return [0, 0];
      const frames = this.sceneData.frames;
      const times = this.sceneData.times;
      const [i0, i1, u] = findBracket(times, t);
      const exact = (i0 === i1 || u < 1e-5);
      const f0 = frames[i0], f1 = frames[i1];

      this.actors.forEach((k, n) => {
        if (k.kind === 'mesh') {
          if (!k.v.length) return;
          const o0 = i0 * k.stride;
          if (exact) {
            for (let p = 0; p < k.ix.length; p++) {
              const off = o0 + k.ix[p] * 3;
              k.P[p * 3] = -k.v[off] / 16;
              k.P[p * 3 + 1] = k.v[off + 1] / 16;
              k.P[p * 3 + 2] = k.v[off + 2] / 16;
            }
          } else {
            const o1 = i1 * k.stride;
            for (let p = 0; p < k.ix.length; p++) {
              const idx = k.ix[p] * 3;
              const a0 = o0 + idx, a1 = o1 + idx;
              k.P[p * 3] = -(k.v[a0] + (k.v[a1] - k.v[a0]) * u) / 16;
              k.P[p * 3 + 1] = (k.v[a0 + 1] + (k.v[a1 + 1] - k.v[a0 + 1]) * u) / 16;
              k.P[p * 3 + 2] = (k.v[a0 + 2] + (k.v[a1 + 2] - k.v[a0 + 2]) * u) / 16;
            }
          }
          k.g.attributes.position.needsUpdate = true;
          k.g.computeVertexNormals();
        } else {
          const names = k.a.bones;
          const r0 = f0.m[n], r1 = f1.m[n];
          if (!r0) return;
          for (let j = 0; j < names.length; j++) {
            const g = k.groups[names[j].name];
            const m0 = r0[j], m1 = r1 ? r1[j] : null;
            if (exact || !m0 || !m1) {
              const pick = (!exact && u >= 0.5) ? m1 : m0;
              if (!pick) { g.visible = false; continue; }
              g.visible = true;
              setMat3x4(g.matrix, pick);
              g.matrixWorldNeedsUpdate = true;
              continue;
            }
            g.visible = true;
            setMat3x4(_mA, m0);
            setMat3x4(_mB, m1);
            if (_mA.determinant() > 1e-7 && _mB.determinant() > 1e-7) {
              _mA.decompose(_pA, _qA, _sA);
              _mB.decompose(_pB, _qB, _sB);
              _pA.lerp(_pB, u);
              _qA.slerp(_qB, u);
              _sA.lerp(_sB, u);
              g.matrix.compose(_pA, _qA, _sA);
            } else {
              const b = new Array(12);
              for (let c = 0; c < 12; c++) b[c] = m0[c] + (m1[c] - m0[c]) * u;
              setMat3x4(g.matrix, b);
            }
            g.matrixWorldNeedsUpdate = true;
          }

          // Hierarchical Pose Tweak FK propagation: M_tweaked[b] = W_delta[parent] * M_orig[b] * localPivotDelta(b)
          const twMap = actorTweaks && actorTweaks[n];
          if (twMap) {
            let anyTw = false;
            for (const bKey in twMap) {
              const v = twMap[bKey];
              if (v && (v[0] || v[1] || v[2])) { anyTw = true; break; }
            }
            if (anyTw) {
              k.hasDelta.fill(0);
              const nBones = names.length;
              for (let oi = 0; oi < nBones; oi++) {
                const j = k.topoOrder[oi];
                const b = names[j];
                const g = k.groups[b.name];
                if (!g || !g.visible) continue;

                const pIdx = k.parentIdx[j];
                const pHas = (pIdx >= 0 && k.hasDelta[pIdx] === 1);
                const tw = twMap[b.name];
                const ownHas = !!(tw && (tw[0] || tw[1] || tw[2]));

                if (!pHas && !ownHas) continue;

                _mOrig.copy(g.matrix);
                if (pHas) {
                  g.matrix.multiplyMatrices(k.deltaWorldMats[pIdx], _mOrig);
                }
                if (ownHas) {
                  const piv = b.pivot || [0, 0, 0];
                  _eul.set(rad(-tw[0]), rad(tw[1]), rad(-tw[2]), 'ZYX');
                  _mRot.makeRotationFromEuler(_eul);
                  _mLocal.makeTranslation(piv[0], piv[1], piv[2]);
                  _mLocal.multiply(_mRot);
                  _mTmp.makeTranslation(-piv[0], -piv[1], -piv[2]);
                  _mLocal.multiply(_mTmp);
                  g.matrix.multiply(_mLocal);
                }
                g.matrixWorldNeedsUpdate = true;

                if (!ownHas) {
                  k.deltaWorldMats[j].copy(k.deltaWorldMats[pIdx]);
                  k.hasDelta[j] = 1;
                } else if (Math.abs(_mOrig.determinant()) > 1e-8) {
                  invertMat4(_mInv, _mOrig);
                  k.deltaWorldMats[j].multiplyMatrices(g.matrix, _mInv);
                  k.hasDelta[j] = 1;
                }
              }
            }
          }
        }
      });

      const at0 = f0.at || [0, 0], at1 = f1.at || [0, 0];
      return exact ? [at0[0], at0[1]] : [at0[0] + (at1[0] - at0[0]) * u, at0[1] + (at1[1] - at0[1]) * u];
    }

    syncVisualModes(black, shadows, activeFaultBones) {
      const modeChanged = (this.lastBlack !== black || this.lastShadows !== shadows);
      const cast = !black && shadows;
      if (modeChanged) {
        this.lastBlack = black;
        this.lastShadows = shadows;
        this.renderer.shadowMap.enabled = cast;
        this.sun.castShadow = cast;
        this.groundGroup.children.forEach(m => {
          m.receiveShadow = cast;
          m.castShadow = cast;
          if (Array.isArray(m.material)) m.material.forEach(mt => { mt.needsUpdate = true; });
        });
        if (black) {
          this.scene.background = new THREE.Color('#ffffff');
          this.scene.fog = null;
        } else {
          this.scene.background = this.skyColor;
          this.scene.fog = this.fog;
        }
      }

      this.actors.forEach((k, ai) => {
        const fSet = (activeFaultBones && activeFaultBones.get(ai)) || null;
        const fKey = (fSet && fSet.size) ? Array.from(fSet).sort().join('\x00') : '';
        if (!modeChanged && k.lastFaultKey === fKey) return;
        k.lastFaultKey = fKey;

        const baseMat = black ? k.blackMat : k.texturedMat;
        if (k.kind === 'rig') {
          const hiMat = black ? k.faultBlackMat : k.faultMat;
          const bNames = Object.keys(k.boneMeshes);
          for (let i = 0; i < bNames.length; i++) {
            const bn = bNames[i];
            const isHi = !!(fSet && (fSet.has(bn) || fSet.has(bn.toLowerCase())));
            const useMat = isHi ? hiMat : baseMat;
            const list = k.boneMeshes[bn];
            for (let mIdx = 0; mIdx < list.length; mIdx++) {
              const m = list[mIdx];
              m.material = useMat;
              m.castShadow = cast;
              m.receiveShadow = cast;
            }
          }
          baseMat.needsUpdate = true;
          if (fKey) hiMat.needsUpdate = true;
        } else {
          k.meshes.forEach(m => {
            m.material = baseMat;
            m.castShadow = cast;
            m.receiveShadow = cast;
          });
          baseMat.needsUpdate = true;
        }
      });
    }

    resizeIfNeeded() {
      const w = Math.max(1, this.canvas.clientWidth);
      const h = Math.max(1, this.canvas.clientHeight);
      const dpr = Math.min(window.devicePixelRatio || 1, 2);
      const pw = Math.round(w * dpr), ph = Math.round(h * dpr);
      if (pw !== this.lastW || ph !== this.lastH) {
        this.lastW = pw;
        this.lastH = ph;
        this.renderer.setSize(pw, ph, false);
      }
      return { w, h, aspect: w / h };
    }

    render(t, camState, sharedFit, opts) {
      if (!this.sceneData) return;
      const { aspect } = this.resizeIfNeeded();
      const frameAt = this.poseAt(t, opts.tweaks);
      this.syncVisualModes(opts.black, opts.shadows, opts.faultsOn ? opts.activeFaultBones : null);

      const fit = this.sceneData.fit;
      let baseAt, span;
      if (camState.closeTarget) {
        const c = camState.closeTarget.at;
        baseAt = new THREE.Vector3(c[0], c[1], c[2]);
        span = camState.closeTarget.radius;
      } else {
        const refY = sharedFit ? sharedFit.y : fit.y;
        baseAt = new THREE.Vector3(fit.x + frameAt[0], refY, fit.z + frameAt[1]);
        span = sharedFit ? Math.max(sharedFit.r, sharedFit.h / 2) : Math.max(fit.r, fit.h / 2);
      }
      const at = baseAt.clone().add(new THREE.Vector3(camState.pan[0], camState.pan[1], camState.pan[2]));

      const a = rad(camState.yaw), p = rad(camState.pitch), dist = camState.dist;
      const pos = new THREE.Vector3(
        at.x + Math.sin(a) * Math.cos(p) * dist,
        at.y + Math.sin(p) * dist,
        at.z - Math.cos(a) * Math.cos(p) * dist
      );

      const isUnder = (camState.preset === 'under') || (camState.pitch < -20) || (pos.y < 0.02);
      const hideGround = isUnder || !opts.ground || opts.black;

      this.cam.fov = camState.fov;
      this.cam.aspect = aspect;
      this.cam.near = Math.max(0.005, dist * 0.03);
      this.cam.far = Math.max(200, dist * 16);
      this.cam.position.copy(pos);
      this.cam.lookAt(at);
      this.cam.updateProjectionMatrix();
      this.cam.updateMatrixWorld();

      if (this.scene.fog) {
        this.scene.fog.near = Math.max(26, dist * 2.8);
        this.scene.fog.far = Math.max(60, dist * 6.5);
      }
      this.groundGroup.visible = !hideGround;
      this.trailGroup.visible = !!opts.faultsOn && !isUnder;

      const sc = Math.max(2.2, Math.min(22, span * 2.4));
      this.sun.position.set(at.x - Math.max(3.5, sc * 0.8), at.y + Math.max(7, sc * 1.8), at.z - Math.max(4, sc * 0.9));
      this.sun.target.position.copy(at);
      this.sun.target.updateMatrixWorld();
      Object.assign(this.sun.shadow.camera, { left: -sc, right: sc, top: sc, bottom: -sc, near: 0.2, far: Math.max(40, sc * 8) });
      this.sun.shadow.camera.updateProjectionMatrix();

      this.underLight.intensity = (!opts.black && isUnder) ? 0.52 : 0.0;
      if (isUnder) {
        this.underLight.position.set(at.x, at.y - Math.max(4, sc), at.z - 0.5);
        this.underLight.target.position.copy(at);
        this.underLight.target.updateMatrixWorld();
      }

      this.renderer.render(this.scene, this.cam);
    }
  }

  // DOM references
  const stageEl = document.getElementById('stage');
  const vpAEl = document.getElementById('vp-a');
  const vpBEl = document.getElementById('vp-b');
  const canvasA = document.getElementById('canvas-a');
  const canvasB = document.getElementById('canvas-b');
  const badgeA = document.getElementById('badge-a');
  const badgeB = document.getElementById('badge-b');
  const chaptersEl = document.getElementById('chapters');
  const summaryBadgesEl = document.getElementById('summary-badges');
  const compareSegEl = document.getElementById('compare-seg');
  const hudTextEl = document.getElementById('hud-text');
  const faultPillEl = document.getElementById('fault-pill');
  const faultPillTagEl = document.getElementById('fault-pill-tag');
  const faultPillTextEl = document.getElementById('fault-pill-text');
  const scrubberEl = document.getElementById('scrubber');
  const fillEl = document.getElementById('fill');
  const thumbEl = document.getElementById('thumb');
  const beatsEl = document.getElementById('beats');
  const faultPinsEl = document.getElementById('fault-pins');
  const timeReadoutEl = document.getElementById('time-readout');
  const btnPlay = document.getElementById('btn-play');
  const btnPrev = document.getElementById('btn-prev');
  const btnNext = document.getElementById('btn-next');
  const btnLoop = document.getElementById('btn-loop');
  const btnFaults = document.getElementById('btn-faults');
  const btnTweak = document.getElementById('btn-tweak');
  const btnBlack = document.getElementById('btn-black');
  const btnGround = document.getElementById('btn-ground');
  const btnShadows = document.getElementById('btn-shadows');
  const btnClose = document.getElementById('btn-close');

  // Pose Tweak drawer DOM references
  const tweakDrawerEl = document.getElementById('tweak-drawer');
  const twCountEl = document.getElementById('tw-count');
  const btnTwResetAll = document.getElementById('btn-tw-reset-all');
  const btnTwClose = document.getElementById('btn-tw-close');
  const tweakMeshNoteEl = document.getElementById('tweak-mesh-note');
  const tweakRigBodyEl = document.getElementById('tweak-rig-body');
  const twActorRowEl = document.getElementById('tw-actor-row');
  const tweakActorEl = document.getElementById('tweak-actor');
  const tweakSearchEl = document.getElementById('tweak-search');
  const tweakBoneEl = document.getElementById('tweak-bone');
  const twSliders = [
    document.getElementById('tw-sl-x'),
    document.getElementById('tw-sl-y'),
    document.getElementById('tw-sl-z'),
  ];
  const twVals = [
    document.getElementById('tw-val-x'),
    document.getElementById('tw-val-y'),
    document.getElementById('tw-val-z'),
  ];
  const btnTwResetBone = document.getElementById('btn-tw-reset-bone');
  const btnTwCopy = document.getElementById('btn-tw-copy');
  const twToastEl = document.getElementById('tw-toast');
  const tweakNoteEl = document.getElementById('tweak-note');

  const vpA = new StudioViewport(canvasA);
  const vpB = new StudioViewport(canvasB);

  const state = {
    chapterIdx: 0,
    isCompare: false,
    compareMode: 'split', // 'split' | 'a' | 'b'
    length: 0,
    times: [0],
    sharedFit: { x: 0, y: 0.5, z: 0, h: 1.5, r: 1.5 },
    beats: [],
    faults: [],
    footTrails: [],
    summary: [],
    hasFaultData: false,
    faultsOn: false,
    activeFaultIdx: -1,
    tweakOpen: false,
    tweakActorIdx: 0,
    tweakBone: '',
    tweaks: {}, // { [actorIdx]: { [boneName]: [dx, dy, dz] } }
    closeList: [],
    activeBeatIdx: -1,
    t: 0,
    playing: true,
    speed: 1,
    loop: true,
    black: false,
    ground: true,
    shadows: true,
    cam: {
      yaw: -38, pitch: 14, dist: 3.5, fov: 26,
      pan: [0, 0, 0], preset: 'hero',
      closeIdx: -1, closeTarget: null,
    },
    dirty: true,
  };

  function requestDraw() { state.dirty = true; }

  function activeAspect() {
    const el = (state.isCompare && state.compareMode === 'b') ? canvasB : canvasA;
    const w = Math.max(1, el.clientWidth), h = Math.max(1, el.clientHeight);
    return w / h;
  }

  function fitDist(fit, aspect, fov) {
    const half = Math.tan(rad(fov / 2));
    return Math.max(fit.h / 2 / half, fit.r / (half * Math.max(aspect, 0.35))) * 1.05 + fit.r * 0.3;
  }

  function closeDist(radiusBlocks, aspect, fov) {
    const half = Math.tan(rad(fov / 2));
    return Math.max(radiusBlocks / half, radiusBlocks / (half * Math.max(aspect, 0.35))) * 1.15;
  }

  function toBlockClose(c, name, t) {
    const isBlocks = c.space === 'blocks';
    return {
      at: isBlocks ? [c.at[0], c.at[1], c.at[2]] : [-c.at[0] / 16, c.at[1] / 16, c.at[2] / 16],
      radius: Math.max(0.08, isBlocks ? c.radius : c.radius / 16),
      yaw: c.yaw || 0,
      name: name || 'Close',
      t: t != null ? t : null,
    };
  }

  function buildCloseList(ch) {
    const list = [];
    (ch.beats || []).forEach((b, bi) => {
      if (b.close) list.push({ ...toBlockClose(b.close, b.name, b.t), beatIdx: bi, kind: b.kind });
    });
    (ch.close_targets || []).forEach(ct => {
      list.push({ ...toBlockClose(ct, ct.name, ct.t), beatIdx: -1, kind: 'target' });
    });
    return list;
  }

  function nearestCloseIdx(t) {
    if (!state.closeList.length) return -1;
    // Prefer contact beats if any exist
    const contacts = state.closeList.map((c, i) => [c, i]).filter(([c]) => c.kind === 'contact' && c.t != null);
    const pool = contacts.length ? contacts : state.closeList.map((c, i) => [c, i]);
    let bestI = pool[0][1], bestD = Infinity;
    for (const [c, i] of pool) {
      const d = c.t != null ? Math.abs(c.t - t) : 1e6;
      if (d < bestD) { bestD = d; bestI = i; }
    }
    return bestI;
  }

  function updateHudChip() {
    const presetLabel = state.cam.preset === 'custom' ? 'Orbit'
      : state.cam.preset.charAt(0).toUpperCase() + state.cam.preset.slice(1);
    let txt = presetLabel;
    if (state.cam.closeTarget) {
      const total = state.closeList.length;
      const idxStr = total > 1 && state.cam.closeIdx >= 0 ? ` (${state.cam.closeIdx + 1}/${total})` : '';
      txt = `${presetLabel} · ${state.cam.closeTarget.name}${idxStr}`;
    } else if (state.beats.length) {
      const near = state.beats.find(b => Math.abs(b.t - state.t) < 0.09);
      if (near) txt += ` · ${near.name}`;
    }
    if (state.black) txt += ' · Silhouette';
    hudTextEl.textContent = txt;
  }

  function updateCamButtons() {
    document.querySelectorAll('.btn.cam').forEach(el => {
      el.classList.toggle('active', el.dataset.cam === state.cam.preset);
    });
    btnClose.classList.toggle('active', state.cam.preset === 'close' || !!state.cam.closeTarget);
    btnClose.textContent = state.closeList.length > 1 ? `Close (${state.closeList.length})` : 'Close';
  }

  function applyPreset(name) {
    const v = VIEWS[name] || VIEWS.hero;
    if (name === 'under') {
      // If Close is already active, or playhead is parked near a contact beat, frame it tightly from underneath!
      let ct = state.cam.closeTarget;
      if (!ct && state.closeList.length) {
        const ni = nearestCloseIdx(state.t);
        const cand = ni >= 0 ? state.closeList[ni] : null;
        if (cand && cand.t != null && Math.abs(cand.t - state.t) <= 0.25) {
          ct = cand;
          state.cam.closeIdx = ni;
        }
      }
      if (ct) {
        state.cam.closeTarget = ct;
        state.cam.preset = 'under';
        state.cam.fov = 26;
        state.cam.yaw = v[0] - ct.yaw;
        state.cam.pitch = v[1];
        state.cam.dist = closeDist(ct.radius, activeAspect(), 26);
        state.cam.pan = [0, 0, 0];
        updateCamButtons();
        updateHudChip();
        requestDraw();
        return;
      }
    }

    state.cam.closeTarget = null;
    state.cam.closeIdx = -1;
    state.cam.preset = name;
    state.cam.fov = 26;
    state.cam.yaw = v[0];
    state.cam.pitch = v[1];
    state.cam.dist = fitDist(state.sharedFit, activeAspect(), 26);
    state.cam.pan = [0, 0, 0];
    updateCamButtons();
    updateHudChip();
    requestDraw();
  }

  function applyClose(cycle) {
    if (!state.closeList.length) {
      // Fallback: zoom cleanly into scene center
      state.cam.closeTarget = {
        at: [state.sharedFit.x, state.sharedFit.y, state.sharedFit.z],
        radius: Math.max(0.25, Math.min(state.sharedFit.r, state.sharedFit.h * 0.5) * 0.45),
        yaw: 0, name: 'Focus', t: null,
      };
      state.cam.closeIdx = -1;
      state.cam.preset = 'close';
      state.cam.fov = 26;
      state.cam.dist = closeDist(state.cam.closeTarget.radius, activeAspect(), 26);
      state.cam.pan = [0, 0, 0];
      updateCamButtons();
      updateHudChip();
      requestDraw();
      return;
    }

    let nextIdx;
    if (cycle && state.cam.closeTarget && state.cam.closeIdx >= 0) {
      nextIdx = (state.cam.closeIdx + 1) % state.closeList.length;
    } else if (state.activeBeatIdx >= 0) {
      const match = state.closeList.findIndex(c => c.beatIdx === state.activeBeatIdx);
      nextIdx = match >= 0 ? match : nearestCloseIdx(state.t);
    } else {
      nextIdx = nearestCloseIdx(state.t);
    }

    const ct = state.closeList[nextIdx];
    state.cam.closeIdx = nextIdx;
    state.cam.closeTarget = ct;
    state.cam.preset = 'close';
    state.cam.fov = 26;
    state.cam.yaw = (VIEWS.side ? VIEWS.side[0] : -90) - ct.yaw;
    state.cam.pitch = 8;
    state.cam.dist = closeDist(ct.radius, activeAspect(), 26);
    state.cam.pan = [0, 0, 0];
    if (ct.t != null) {
      state.t = clamp(ct.t, 0, state.length);
      state.playing = false;
      syncPlayButton();
      if (ct.beatIdx >= 0) state.activeBeatIdx = ct.beatIdx;
      updateTimelineUI();
    }
    updateCamButtons();
    updateHudChip();
    requestDraw();
  }

  function applyCompareLayout() {
    if (!state.isCompare) {
      stageEl.classList.remove('split');
      vpAEl.classList.remove('hidden');
      vpBEl.classList.add('hidden');
      compareSegEl.classList.remove('visible');
      badgeA.classList.remove('visible');
      badgeB.classList.remove('visible');
    } else {
      compareSegEl.classList.add('visible');
      badgeA.classList.add('visible');
      badgeB.classList.add('visible');
      stageEl.classList.toggle('split', state.compareMode === 'split');
      vpAEl.classList.toggle('hidden', state.compareMode === 'b');
      vpBEl.classList.toggle('hidden', state.compareMode === 'a');
      compareSegEl.querySelectorAll('.btn.seg').forEach(el => {
        el.classList.toggle('active', el.dataset.cmp === state.compareMode);
      });
    }
    requestDraw();
  }

  function renderSummaryBadges() {
    summaryBadgesEl.innerHTML = '';
    if (!state.summary.length) {
      summaryBadgesEl.classList.add('hidden');
      return;
    }
    summaryBadgesEl.classList.remove('hidden');
    state.summary.forEach(item => {
      const span = document.createElement('span');
      const tone = item.tone || 'neutral';
      span.className = 'sum-badge' + (tone !== 'neutral' ? ' ' + tone : '');
      span.textContent = item.text;
      summaryBadgesEl.appendChild(span);
    });
  }

  function activeFaultsAt(t) {
    if (!state.faultsOn || !state.faults.length) return [];
    const hits = [];
    for (let i = 0; i < state.faults.length; i++) {
      const f = state.faults[i];
      const w = f.window != null ? f.window : 0.08;
      if (Math.abs(t - f.t) <= w || (i === state.activeFaultIdx && Math.abs(t - f.t) < 0.002)) {
        hits.push({ idx: i, fault: f });
      }
    }
    return hits;
  }

  function activeFaultBonesMap(t) {
    const hits = activeFaultsAt(t);
    if (!hits.length) return null;
    const byActor = new Map();
    hits.forEach(({ fault }) => {
      const ai = fault.actor || 0;
      let set = byActor.get(ai);
      if (!set) { set = new Set(); byActor.set(ai, set); }
      (fault.bones || []).forEach(bn => {
        set.add(bn);
        set.add(String(bn).toLowerCase());
      });
    });
    return byActor;
  }

  function updateFaultPill() {
    const hits = activeFaultsAt(state.t);
    if (!hits.length) {
      faultPillEl.classList.remove('visible');
      return;
    }
    const primary = hits.find(h => h.idx === state.activeFaultIdx) || hits[0];
    const f = primary.fault;
    faultPillTagEl.textContent = (f.kind || 'fault').toUpperCase();
    const boneStr = (f.bones && f.bones.length) ? ` · [${f.bones.join(', ')}]` : '';
    const extra = hits.length > 1 ? ` (+${hits.length - 1})` : '';
    faultPillTextEl.textContent = `${f.label} @ ${f.t.toFixed(2)}s${boneStr}${extra}`;
    faultPillEl.classList.add('visible');
  }

  function syncFaultsButton() {
    btnFaults.classList.toggle('hidden', !state.hasFaultData);
    btnFaults.classList.toggle('danger-active', state.hasFaultData && state.faultsOn);
    btnFaults.textContent = state.faults.length > 0 ? `Faults (${state.faults.length})` : 'Faults';
  }

  function renderFaultPins() {
    faultPinsEl.innerHTML = '';
    if (!state.faults.length || state.length <= 0) return;
    state.faults.forEach((f, idx) => {
      const pct = clamp(f.t / state.length, 0, 1) * 100;
      const pin = document.createElement('div');
      pin.className = 'fault-pin';
      pin.style.left = pct + '%';
      pin.dataset.idx = String(idx);
      const tip = document.createElement('div');
      tip.className = 'fault-tip';
      tip.textContent = `${f.label} · ${f.t.toFixed(2)}s`;
      pin.appendChild(tip);
      pin.addEventListener('pointerdown', e => {
        e.stopPropagation();
        state.t = clamp(f.t, 0, state.length);
        state.playing = false;
        state.activeBeatIdx = -1;
        state.activeFaultIdx = idx;
        if (!state.faultsOn) {
          state.faultsOn = true;
          syncFaultsButton();
        }
        syncPlayButton();
        updateTimelineUI();
        updateHudChip();
        if (state.tweakOpen) updateTweakNote();
        requestDraw();
      });
      faultPinsEl.appendChild(pin);
    });
  }

  // --- Pose Tweak Drawer logic ---
  function getActiveViewport() {
    return (state.isCompare && state.compareMode === 'b') ? vpB : vpA;
  }

  function getActiveRigActors() {
    const vp = getActiveViewport();
    const out = [];
    (vp.actors || []).forEach((k, ai) => {
      if (k.kind === 'rig' && k.a && k.a.bones && k.a.bones.length) {
        out.push({
          actorIdx: ai,
          label: k.a.label || k.a.name || `Actor ${ai + 1}`,
          bones: sortBonesForDirector(k.a.bones),
        });
      }
    });
    return out;
  }

  function countTweakedBones() {
    let total = 0;
    for (const ai in state.tweaks) {
      const bm = state.tweaks[ai];
      for (const bn in bm) {
        const v = bm[bn];
        if (v && (v[0] || v[1] || v[2])) total += 1;
      }
    }
    return total;
  }

  function syncTweakButtonAndCount() {
    const n = countTweakedBones();
    btnTweak.classList.toggle('tweak-active', state.tweakOpen || n > 0);
    btnTweak.textContent = n > 0 ? `Tweak (${n})` : 'Tweak';
    twCountEl.textContent = `${n} mod`;
    twCountEl.classList.toggle('hidden', n === 0);
  }

  function getBoneTweak(actorIdx, boneName) {
    const am = state.tweaks[actorIdx];
    const v = am && am[boneName];
    return v ? [v[0], v[1], v[2]] : [0, 0, 0];
  }

  function setBoneTweak(actorIdx, boneName, xyz) {
    if (!boneName) return;
    if (!xyz[0] && !xyz[1] && !xyz[2]) {
      if (state.tweaks[actorIdx]) {
        delete state.tweaks[actorIdx][boneName];
        if (!Object.keys(state.tweaks[actorIdx]).length) delete state.tweaks[actorIdx];
      }
    } else {
      if (!state.tweaks[actorIdx]) state.tweaks[actorIdx] = {};
      state.tweaks[actorIdx][boneName] = [xyz[0], xyz[1], xyz[2]];
    }
  }

  function syncSlidersFromState() {
    const v = getBoneTweak(state.tweakActorIdx, state.tweakBone);
    for (let i = 0; i < 3; i++) {
      twSliders[i].value = String(v[i]);
      twVals[i].textContent = (v[i] > 0 ? `+${v[i]}` : `${v[i]}`) + '°';
    }
  }

  function formatPoseNote() {
    const rigs = getActiveRigActors();
    const labelOf = ai => {
      const hit = rigs.find(r => r.actorIdx === Number(ai));
      return hit ? hit.label : `actor_${ai}`;
    };
    const parts = [];
    const actorIds = Object.keys(state.tweaks).map(Number).sort((a, b) => a - b);
    for (const ai of actorIds) {
      const bm = state.tweaks[ai] || {};
      const entries = [];
      for (const bn of Object.keys(bm)) {
        const v = bm[bn];
        if (v && (v[0] || v[1] || v[2])) {
          entries.push(`${bn} +[${v[0]}, ${v[1]}, ${v[2]}]`);
        }
      }
      if (entries.length) {
        parts.push(`(${labelOf(ai)}): ${entries.join(', ')}`);
      }
    }
    if (!parts.length) return '';
    return `Pose tweak @ ${state.t.toFixed(2)}s ${parts.join('; ')}`;
  }

  function updateTweakNote() {
    const note = formatPoseNote();
    tweakNoteEl.value = note;
    btnTwCopy.disabled = !note;
    syncTweakButtonAndCount();
  }

  function populateBoneSelect() {
    const rigs = getActiveRigActors();
    const rig = rigs.find(r => r.actorIdx === state.tweakActorIdx) || rigs[0];
    tweakBoneEl.innerHTML = '';
    if (!rig) return;
    const q = (tweakSearchEl.value || '').trim().toLowerCase();
    const filtered = q ? rig.bones.filter(b => b.name.toLowerCase().includes(q)) : rig.bones;
    const list = filtered.length ? filtered : rig.bones;
    const am = state.tweaks[rig.actorIdx] || {};
    let foundCurrent = false;
    list.forEach(b => {
      const opt = document.createElement('option');
      opt.value = b.name;
      const v = am[b.name];
      const mod = !!(v && (v[0] || v[1] || v[2]));
      opt.textContent = mod ? `● ${b.name}` : b.name;
      if (b.name === state.tweakBone) foundCurrent = true;
      tweakBoneEl.appendChild(opt);
    });
    if (!foundCurrent && list.length) {
      state.tweakBone = list[0].name;
    }
    tweakBoneEl.value = state.tweakBone;
    syncSlidersFromState();
  }

  function refreshTweakPanel() {
    const rigs = getActiveRigActors();
    if (!rigs.length) {
      tweakMeshNoteEl.classList.add('visible');
      tweakRigBodyEl.classList.add('hidden');
      syncTweakButtonAndCount();
      return;
    }
    tweakMeshNoteEl.classList.remove('visible');
    tweakRigBodyEl.classList.remove('hidden');

    tweakActorEl.innerHTML = '';
    rigs.forEach(r => {
      const opt = document.createElement('option');
      opt.value = String(r.actorIdx);
      opt.textContent = r.label;
      tweakActorEl.appendChild(opt);
    });
    if (!rigs.some(r => r.actorIdx === state.tweakActorIdx)) {
      state.tweakActorIdx = rigs[0].actorIdx;
    }
    tweakActorEl.value = String(state.tweakActorIdx);
    twActorRowEl.classList.toggle('hidden', rigs.length <= 1);
    populateBoneSelect();
    updateTweakNote();
  }

  function setTweakOpen(open) {
    state.tweakOpen = !!open;
    tweakDrawerEl.classList.toggle('hidden', !state.tweakOpen);
    if (state.tweakOpen) refreshTweakPanel();
    syncTweakButtonAndCount();
    requestDraw();
  }

  let toastTimer = null;
  function showCopiedToast() {
    twToastEl.classList.add('show');
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(() => twToastEl.classList.remove('show'), 1500);
  }

  function renderBeatPins() {
    beatsEl.innerHTML = '';
    if (!state.beats.length || state.length <= 0) return;
    state.beats.forEach((b, idx) => {
      const pct = clamp(b.t / state.length, 0, 1) * 100;
      const pin = document.createElement('div');
      pin.className = 'beat-pin' + (b.kind === 'contact' ? ' contact' : '');
      pin.style.left = pct + '%';
      pin.dataset.idx = String(idx);
      const tip = document.createElement('div');
      tip.className = 'beat-tip';
      tip.textContent = `${b.name} · ${b.t.toFixed(2)}s`;
      pin.appendChild(tip);
      pin.addEventListener('pointerdown', e => {
        e.stopPropagation();
        state.t = clamp(b.t, 0, state.length);
        state.playing = false;
        state.activeBeatIdx = idx;
        state.activeFaultIdx = -1;
        syncPlayButton();
        if ((state.cam.preset === 'close' || state.cam.closeTarget) && b.close) {
          const ci = state.closeList.findIndex(c => c.beatIdx === idx);
          if (ci >= 0) {
            state.cam.closeIdx = ci;
            state.cam.closeTarget = state.closeList[ci];
            const baseV = state.cam.preset === 'under' ? (VIEWS.under || [0, -82]) : (VIEWS.side || [-90, 5]);
            state.cam.yaw = baseV[0] - state.cam.closeTarget.yaw;
            state.cam.pitch = state.cam.preset === 'under' ? baseV[1] : 8;
            state.cam.dist = closeDist(state.cam.closeTarget.radius, activeAspect(), 26);
            state.cam.pan = [0, 0, 0];
          }
        }
        updateTimelineUI();
        updateHudChip();
        if (state.tweakOpen) updateTweakNote();
        requestDraw();
      });
      beatsEl.appendChild(pin);
    });
  }

  function updateTimelineUI() {
    const pct = state.length > 0 ? clamp(state.t / state.length, 0, 1) * 100 : 0;
    fillEl.style.width = pct + '%';
    thumbEl.style.left = pct + '%';
    timeReadoutEl.textContent = `${state.t.toFixed(2)} / ${state.length.toFixed(2)}s`;

    // Highlight nearest beat pin
    const pins = beatsEl.querySelectorAll('.beat-pin');
    pins.forEach((pin, idx) => {
      const b = state.beats[idx];
      const active = (idx === state.activeBeatIdx) || (b && Math.abs(b.t - state.t) < 0.04);
      pin.classList.toggle('active', active);
    });

    // Highlight active crimson fault warning pins & update status pill
    const fPins = faultPinsEl.querySelectorAll('.fault-pin');
    fPins.forEach((pin, idx) => {
      const f = state.faults[idx];
      const w = f ? (f.window != null ? f.window : 0.08) : 0.08;
      const active = (idx === state.activeFaultIdx) || (f && Math.abs(f.t - state.t) <= w);
      pin.classList.toggle('active', active);
    });
    updateFaultPill();

    if (state.isCompare && vpA.sceneData && vpB.sceneData) {
      const subA = badgeA.querySelector('.sub'), subB = badgeB.querySelector('.sub');
      const lA = vpA.sceneData.length, lB = vpB.sceneData.length;
      subA.textContent = state.t > lA + 1e-4 ? `${lA.toFixed(2)}s (end)` : '';
      subB.textContent = state.t > lB + 1e-4 ? `${lB.toFixed(2)}s (end)` : '';
    }
  }

  function syncPlayButton() {
    btnPlay.innerHTML = state.playing ? '&#9646;&#9646;' : '&#9654;';
  }

  function loadChapter(idx) {
    state.chapterIdx = idx;
    const ch = PAYLOAD.chapters[idx];
    state.beats = ch.beats || [];
    state.faults = ch.faults || [];
    state.footTrails = ch.foot_trails || [];
    state.summary = ch.summary || [];
    state.hasFaultData = (state.faults.length > 0 || state.footTrails.length > 0);
    state.faultsOn = state.hasFaultData;
    state.activeFaultIdx = -1;
    state.tweaks = {};
    state.tweakActorIdx = 0;
    state.tweakBone = '';
    tweakSearchEl.value = '';
    state.closeList = buildCloseList(ch);
    state.activeBeatIdx = -1;

    if (ch.compare) {
      state.isCompare = true;
      const sa = ch.compare.scene_a, sb = ch.compare.scene_b;
      vpA.loadScene(sa);
      vpB.loadScene(sb);
      vpA.loadTrails(state.footTrails);
      vpB.loadTrails(state.footTrails);
      badgeA.querySelector('.lbl').textContent = ch.compare.label_a || 'Take A';
      badgeB.querySelector('.lbl').textContent = ch.compare.label_b || 'Take B';
      state.length = Math.max(sa.length || 0, sb.length || 0);
      state.times = (sa.times && sa.times.length >= (sb.times || []).length) ? sa.times : (sb.times || [0]);
      const fA = sa.fit, fB = sb.fit;
      state.sharedFit = {
        x: (fA.x + fB.x) * 0.5,
        y: (fA.y + fB.y) * 0.5,
        z: (fA.z + fB.z) * 0.5,
        h: Math.max(fA.h, fB.h),
        r: Math.max(fA.r, fB.r),
      };
      state.black = !!(sa.black && sb.black);
    } else {
      state.isCompare = false;
      const s = ch.scene;
      vpA.loadScene(s);
      vpA.loadTrails(state.footTrails);
      vpB.clearScene();
      state.length = s.length || 0;
      state.times = s.times || [0];
      state.sharedFit = { ...s.fit };
      state.black = !!s.black;
    }

    state.t = 0;
    state.playing = state.length > 0;
    btnBlack.classList.toggle('active', state.black);
    syncPlayButton();
    syncFaultsButton();
    renderSummaryBadges();
    applyCompareLayout();
    renderBeatPins();
    renderFaultPins();
    applyPreset(PAYLOAD.defaultView || 'hero');
    updateTimelineUI();
    refreshTweakPanel();

    chaptersEl.querySelectorAll('.btn.tab').forEach((el, i) => {
      el.classList.toggle('active', i === idx);
    });
    requestDraw();
  }

  // Chapter tabs
  if (PAYLOAD.chapters.length > 1) {
    chaptersEl.classList.remove('hidden');
    PAYLOAD.chapters.forEach((ch, idx) => {
      const b = document.createElement('button');
      b.className = 'btn tab' + (idx === 0 ? ' active' : '');
      b.textContent = ch.name;
      b.addEventListener('click', () => loadChapter(idx));
      chaptersEl.appendChild(b);
    });
  }

  // Compare mode toggle
  compareSegEl.querySelectorAll('.btn.seg').forEach(el => {
    el.addEventListener('click', () => {
      state.compareMode = el.dataset.cmp;
      applyCompareLayout();
      // Re-fit distance cleanly if on a preset
      if (state.cam.closeTarget) {
        state.cam.dist = closeDist(state.cam.closeTarget.radius, activeAspect(), state.cam.fov);
      } else if (state.cam.preset !== 'custom') {
        state.cam.dist = fitDist(state.sharedFit, activeAspect(), state.cam.fov);
      }
      if (state.tweakOpen) refreshTweakPanel();
      requestDraw();
    });
  });

  // Playback buttons
  btnPlay.addEventListener('click', () => {
    if (state.length <= 0) return;
    if (!state.playing && state.t >= state.length - 1e-4) state.t = 0;
    state.playing = !state.playing;
    syncPlayButton();
  });

  function stepFrames(delta) {
    if (!state.times.length) return;
    state.playing = false;
    syncPlayButton();
    const [i0, i1, u] = findBracket(state.times, state.t);
    const cur = u >= 0.5 ? i1 : i0;
    let nxt = cur + delta;
    if (state.loop && state.times.length > 1) {
      nxt = ((nxt % state.times.length) + state.times.length) % state.times.length;
    } else {
      nxt = clamp(nxt, 0, state.times.length - 1);
    }
    state.t = state.times[nxt];
    state.activeBeatIdx = -1;
    state.activeFaultIdx = -1;
    updateTimelineUI();
    updateHudChip();
    if (state.tweakOpen) updateTweakNote();
    requestDraw();
  }

  btnPrev.addEventListener('click', () => stepFrames(-1));
  btnNext.addEventListener('click', () => stepFrames(1));

  btnLoop.addEventListener('click', () => {
    state.loop = !state.loop;
    btnLoop.classList.toggle('active', state.loop);
  });

  document.querySelectorAll('.btn.spd').forEach(el => {
    el.addEventListener('click', () => {
      state.speed = parseFloat(el.dataset.spd) || 1;
      document.querySelectorAll('.btn.spd').forEach(x => x.classList.toggle('active', x === el));
    });
  });

  btnFaults.addEventListener('click', () => {
    if (!state.hasFaultData) return;
    state.faultsOn = !state.faultsOn;
    syncFaultsButton();
    updateFaultPill();
    requestDraw();
  });

  btnTweak.addEventListener('click', () => setTweakOpen(!state.tweakOpen));
  btnTwClose.addEventListener('click', () => setTweakOpen(false));

  tweakActorEl.addEventListener('change', () => {
    state.tweakActorIdx = parseInt(tweakActorEl.value, 10) || 0;
    state.tweakBone = '';
    populateBoneSelect();
    updateTweakNote();
  });
  tweakSearchEl.addEventListener('input', () => populateBoneSelect());
  tweakBoneEl.addEventListener('change', () => {
    state.tweakBone = tweakBoneEl.value;
    syncSlidersFromState();
  });

  twSliders.forEach((sl, axis) => {
    sl.addEventListener('input', () => {
      const v = getBoneTweak(state.tweakActorIdx, state.tweakBone);
      v[axis] = parseInt(sl.value, 10) || 0;
      setBoneTweak(state.tweakActorIdx, state.tweakBone, v);
      twVals[axis].textContent = (v[axis] > 0 ? `+${v[axis]}` : `${v[axis]}`) + '°';
      // Update modified dot in bone dropdown without rebuilding entire list
      const curOpt = tweakBoneEl.options[tweakBoneEl.selectedIndex];
      if (curOpt && curOpt.value === state.tweakBone) {
        const mod = !!(v[0] || v[1] || v[2]);
        curOpt.textContent = mod ? `● ${state.tweakBone}` : state.tweakBone;
      }
      updateTweakNote();
      requestDraw();
    });
  });

  document.querySelectorAll('.tw-ax-lbl').forEach(lbl => {
    lbl.addEventListener('dblclick', () => {
      const axis = parseInt(lbl.dataset.axis, 10);
      if (isNaN(axis)) return;
      const v = getBoneTweak(state.tweakActorIdx, state.tweakBone);
      v[axis] = 0;
      setBoneTweak(state.tweakActorIdx, state.tweakBone, v);
      syncSlidersFromState();
      populateBoneSelect();
      updateTweakNote();
      requestDraw();
    });
  });

  btnTwResetBone.addEventListener('click', () => {
    setBoneTweak(state.tweakActorIdx, state.tweakBone, [0, 0, 0]);
    syncSlidersFromState();
    populateBoneSelect();
    updateTweakNote();
    requestDraw();
  });

  btnTwResetAll.addEventListener('click', () => {
    state.tweaks = {};
    syncSlidersFromState();
    populateBoneSelect();
    updateTweakNote();
    requestDraw();
  });

  btnTwCopy.addEventListener('click', () => {
    const note = formatPoseNote();
    if (!note) return;
    tweakNoteEl.value = note;
    tweakNoteEl.focus();
    tweakNoteEl.select();
    let copied = false;
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      navigator.clipboard.writeText(note).then(() => showCopiedToast()).catch(() => {
        try { document.execCommand('copy'); } catch (_) {}
        showCopiedToast();
      });
      copied = true;
    }
    if (!copied) {
      try { document.execCommand('copy'); } catch (_) {}
      showCopiedToast();
    }
  });

  tweakNoteEl.addEventListener('click', () => {
    if (tweakNoteEl.value) tweakNoteEl.select();
  });

  btnBlack.addEventListener('click', () => {
    state.black = !state.black;
    btnBlack.classList.toggle('active', state.black);
    updateHudChip();
    requestDraw();
  });
  btnGround.addEventListener('click', () => {
    state.ground = !state.ground;
    btnGround.classList.toggle('active', state.ground);
    requestDraw();
  });
  btnShadows.addEventListener('click', () => {
    state.shadows = !state.shadows;
    btnShadows.classList.toggle('active', state.shadows);
    requestDraw();
  });

  document.querySelectorAll('.btn.cam').forEach(el => {
    el.addEventListener('click', () => applyPreset(el.dataset.cam));
  });
  btnClose.addEventListener('click', () => applyClose(true));

  // Scrubber pointer interaction
  let scrubbing = false;
  function scrubToClientX(clientX) {
    const rect = scrubberEl.getBoundingClientRect();
    const frac = clamp((clientX - rect.left) / Math.max(1, rect.width), 0, 1);
    state.t = frac * state.length;
    state.activeBeatIdx = -1;
    state.activeFaultIdx = -1;
    updateTimelineUI();
    updateHudChip();
    if (state.tweakOpen) updateTweakNote();
    requestDraw();
  }
  scrubberEl.addEventListener('pointerdown', e => {
    scrubbing = true;
    scrubberEl.setPointerCapture(e.pointerId);
    scrubToClientX(e.clientX);
  });
  scrubberEl.addEventListener('pointermove', e => {
    if (scrubbing) scrubToClientX(e.clientX);
  });
  scrubberEl.addEventListener('pointerup', e => {
    if (scrubbing) { scrubbing = false; scrubberEl.releasePointerCapture(e.pointerId); }
  });
  scrubberEl.addEventListener('pointercancel', () => { scrubbing = false; });

  // Lockstep spherical orbit / pan / zoom controller attached to both canvases
  function attachOrbit(canvas, vp) {
    const pointers = new Map();
    let mode = null; // 'orbit' | 'pan'
    let lastX = 0, lastY = 0, lastPinch = 0;

    canvas.addEventListener('contextmenu', e => e.preventDefault());
    canvas.addEventListener('dblclick', () => {
      if (state.cam.closeTarget) applyClose(false);
      else applyPreset(state.cam.preset === 'custom' ? (PAYLOAD.defaultView || 'hero') : state.cam.preset);
    });

    canvas.addEventListener('pointerdown', e => {
      canvas.setPointerCapture(e.pointerId);
      pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });
      if (pointers.size === 1) {
        mode = (e.button === 2 || e.button === 1 || e.shiftKey) ? 'pan' : 'orbit';
        lastX = e.clientX;
        lastY = e.clientY;
        canvas.classList.add('dragging');
      } else if (pointers.size === 2) {
        const pts = Array.from(pointers.values());
        lastPinch = Math.hypot(pts[0].x - pts[1].x, pts[0].y - pts[1].y);
      }
    });

    canvas.addEventListener('pointermove', e => {
      if (!pointers.has(e.pointerId)) return;
      pointers.set(e.pointerId, { x: e.clientX, y: e.clientY });

      if (pointers.size === 2) {
        const pts = Array.from(pointers.values());
        const d = Math.hypot(pts[0].x - pts[1].x, pts[0].y - pts[1].y);
        if (lastPinch > 0 && d > 0) {
          state.cam.dist = clamp(state.cam.dist * (lastPinch / d), 0.12, 80);
          requestDraw();
        }
        lastPinch = d;
        return;
      }

      const dx = e.clientX - lastX, dy = e.clientY - lastY;
      lastX = e.clientX;
      lastY = e.clientY;
      if (dx === 0 && dy === 0) return;

      if (mode === 'pan') {
        vp.cam.updateMatrixWorld();
        _camRight.setFromMatrixColumn(vp.cam.matrixWorld, 0);
        _camUp.setFromMatrixColumn(vp.cam.matrixWorld, 1);
        const scale = state.cam.dist * 0.0017;
        state.cam.pan[0] += (-dx * _camRight.x + dy * _camUp.x) * scale;
        state.cam.pan[1] += (-dx * _camRight.y + dy * _camUp.y) * scale;
        state.cam.pan[2] += (-dx * _camRight.z + dy * _camUp.z) * scale;
      } else {
        state.cam.yaw -= dx * 0.42;
        state.cam.pitch = clamp(state.cam.pitch + dy * 0.42, -88, 88);
        if (state.cam.preset !== 'custom' && !state.cam.closeTarget) {
          state.cam.preset = 'custom';
          updateCamButtons();
        }
      }
      updateHudChip();
      requestDraw();
    });

    const endPtr = e => {
      pointers.delete(e.pointerId);
      if (pointers.size < 2) lastPinch = 0;
      if (pointers.size === 0) { mode = null; canvas.classList.remove('dragging'); }
    };
    canvas.addEventListener('pointerup', endPtr);
    canvas.addEventListener('pointercancel', endPtr);

    canvas.addEventListener('wheel', e => {
      e.preventDefault();
      state.cam.dist = clamp(state.cam.dist * Math.exp(e.deltaY * 0.0012), 0.12, 80);
      requestDraw();
    }, { passive: false });
  }

  attachOrbit(canvasA, vpA);
  attachOrbit(canvasB, vpB);

  // Keyboard shortcuts
  const NUM_PRESETS = ['hero', 'side', 'other', 'front', 'back', 'above', 'low', 'under'];
  window.addEventListener('keydown', e => {
    if (e.target && (e.target.tagName === 'INPUT' || e.target.tagName === 'TEXTAREA' || e.target.tagName === 'SELECT')) return;
    if (e.code === 'Space') {
      e.preventDefault();
      btnPlay.click();
    } else if (e.code === 'ArrowLeft') {
      e.preventDefault();
      stepFrames(e.shiftKey ? -5 : -1);
    } else if (e.code === 'ArrowRight') {
      e.preventDefault();
      stepFrames(e.shiftKey ? 5 : 1);
    } else if (e.key === 'f' || e.key === 'F') {
      if (state.hasFaultData) btnFaults.click();
    } else if (e.key === 't' || e.key === 'T') {
      btnTweak.click();
    } else if (e.key === 'b' || e.key === 'B') {
      btnBlack.click();
    } else if (e.key === 'g' || e.key === 'G') {
      btnGround.click();
    } else if (e.key === 'l' || e.key === 'L') {
      btnLoop.click();
    } else if (e.key === 'c' || e.key === 'C') {
      applyClose(true);
    } else if (e.key >= '1' && e.key <= '8') {
      applyPreset(NUM_PRESETS[parseInt(e.key, 10) - 1]);
    }
  });

  // Resize observer keeps canvases sharp at any sidebar/desktop size
  if (typeof ResizeObserver !== 'undefined') {
    const ro = new ResizeObserver(() => requestDraw());
    ro.observe(stageEl);
  }
  window.addEventListener('resize', () => requestDraw());

  // Animation loop
  let prevTs = performance.now();
  function tick(now) {
    const dt = Math.min(0.1, (now - prevTs) / 1000);
    prevTs = now;

    if (state.playing && !scrubbing && state.length > 0) {
      state.t += dt * state.speed;
      if (state.t >= state.length) {
        if (state.loop) {
          state.t = state.t % state.length;
        } else {
          state.t = state.length;
          state.playing = false;
          syncPlayButton();
        }
      }
      state.activeFaultIdx = -1;
      updateTimelineUI();
      updateHudChip();
      if (state.tweakOpen) updateTweakNote();
      state.dirty = true;
    }

    if (state.dirty) {
      state.dirty = false;
      const opts = {
        black: state.black,
        ground: state.ground,
        shadows: state.shadows,
        faultsOn: state.faultsOn,
        activeFaultBones: state.faultsOn ? activeFaultBonesMap(state.t) : null,
        tweaks: state.tweaks,
      };
      if (!state.isCompare) {
        vpA.render(state.t, state.cam, null, opts);
      } else {
        if (state.compareMode !== 'b') vpA.render(state.t, state.cam, state.sharedFit, opts);
        if (state.compareMode !== 'a') vpB.render(state.t, state.cam, state.sharedFit, opts);
      }
    }
    requestAnimationFrame(tick);
  }

  loadChapter(0);
  requestAnimationFrame(tick);
})();
</script>
</body>
</html>
"""


def _run_self_test(out_dir=None):
    out_dir = Path(out_dir) if out_dir else Path(tempfile.gettempdir()) / 'review_html_selftest'
    out_dir.mkdir(parents=True, exist_ok=True)
    fps = 24

    # 1. Single-scene rig actor (cheetah:walk) with beats, faults, foot_trails, summary badge,
    #    and verified bone parent & pivot metadata for hierarchical Pose Tweak propagation.
    act_walk = cl.Actor('cheetah', [('walk', 2.0)])
    n_walk = int(round(act_walk.length * fps)) + 1
    times_walk = [min(act_walk.length, i / fps) for i in range(n_walk)]
    scene_walk, _ = cl.build_scene_data([act_walk], times_walk, follow=0)
    scene_walk['times'] = times_walk
    scene_walk['length'] = act_walk.length

    # Sample real foot trails from cheetah:walk (with a synthetic sliding segment to verify red vs green)
    walk_bones = [b['name'] for b in scene_walk['actors'][0]['bones']]
    foot_bones = [bn for bn in walk_bones if 'paw' in bn or 'foot' in bn][:2] or walk_bones[-2:]
    foot_trails = []
    for fi, fb in enumerate(foot_bones):
        pts = []
        for ti, tv in enumerate(times_walk):
            c_px, _, _ = act_walk.bone_frame(fb, tv)
            is_slide = 1 if (fi == 0 and 0.45 <= tv <= 0.72) else 0
            pts.append([c_px[0], max(0.0, c_px[1] - 1.5), c_px[2], is_slide])
        foot_trails.append({'label': fb, 'pts': pts})

    walk_beats = [
        {'t': round(act_walk.length * 0.25, 3), 'name': 'Mid-stride contact', 'kind': 'contact'},
        {'t': round(act_walk.length * 0.75, 3), 'name': 'Second cycle', 'kind': 'event'},
    ]
    walk_faults = [
        {
            't': round(min(act_walk.length * 0.4, 0.58), 3),
            'kind': 'slide',
            'label': f'{foot_bones[0]} ground slide (2.1 px)',
            'bones': [foot_bones[0]],
            'actor': 0,
            'window': 0.10,
        },
        {
            't': round(act_walk.length * 0.70, 3),
            'kind': 'snap',
            'label': 'head + jaw pitch snap',
            'bones': [bn for bn in ('head', 'jaw') if bn in walk_bones] or walk_bones[:1],
            'actor': 0,
            'window': 0.08,
        },
    ]
    walk_summary = {'flags': len(walk_faults), 'unison': 0.42, 'fall': 0.78, 'frozen': 0.15}

    ch_rig_xray = chapter_from_scene(
        'Cheetah Walk X-Ray',
        scene_walk,
        beats=walk_beats,
        faults=walk_faults,
        foot_trails=foot_trails,
        summary=walk_summary,
    )
    rig_html = build_review_html([ch_rig_xray], title='Cheetah Walk — X-Ray & Pose Tweak Self-Test')
    rig_path = out_dir / 'test_review_rig_xray.html'
    rig_path.write_text(rig_html, encoding='utf-8')

    # Verify parent & pivot enrichment was written into the rig actor payload
    m_pay = re.search(r'const PAYLOAD = (\{.*?\});\n', rig_html)
    assert m_pay, 'PAYLOAD JSON missing from generated HTML'
    pay = json.loads(m_pay.group(1).replace('<\\/', '</'))
    rig_bones = pay['chapters'][0]['scene']['actors'][0]['bones']
    assert rig_bones, 'No rig bones in payload'
    assert all('parent' in b and 'pivot' in b and len(b['pivot']) == 3 for b in rig_bones), 'Missing parent/pivot on rig bones'
    head_bone = next((b for b in rig_bones if b['name'] == 'head'), None)
    assert head_bone and head_bone['parent'], f'Expected cheetah head to have a parent, got {head_bone}'
    assert len(pay['chapters'][0]['faults']) == 2
    assert len(pay['chapters'][0]['foot_trails']) == len(foot_trails)
    assert len(pay['chapters'][0]['summary']) == 4
    print(f'wrote {rig_path} ({rig_path.stat().st_size / 1024:.1f} KB, {len(times_walk)} frames, {len(rig_bones)} bones with parent/pivot, head.parent={head_bone["parent"]})')

    # 2. Single-scene duet with beats + summary list (mesh actors — verifies compression & mesh-only Pose Tweak fallback)
    duet, actors = cl.duet_actors('cheetah', 'cheetah_hunt_stalk')
    n_frames = int(round(duet.length * fps)) + 1
    times = [min(duet.length, i / fps) for i in range(n_frames)]
    scene_duet, _ = cl.build_scene_data(actors, times, follow=False)
    scene_duet['times'] = times
    scene_duet['length'] = duet.length
    beats = beats_from_duet(duet, actors)
    ch_duet = chapter_from_scene(
        'Cheetah Stalk Duet',
        scene_duet,
        beats=beats,
        summary=['0 flags', f'{len(beats)} beats'],
    )
    single_path = write_review_html(
        out_dir / 'test_review_single.html',
        [ch_duet],
        title='Cheetah Stalk Duet — Interactive Review',
    )
    print(f'wrote {single_path} ({single_path.stat().st_size / 1024:.1f} KB, {len(times)} frames, {len(beats)} beats)')

    # 3. Synchronized A/B compare viewer (cheetah:walk vs cheetah:trot at 24 fps)
    act_trot = cl.Actor('cheetah', [('trot', 3.0)])
    span = max(act_walk.length, act_trot.length)
    n_ab = int(round(span * fps)) + 1
    times_ab = [min(span, i / fps) for i in range(n_ab)]
    scene_walk_ab, _ = cl.build_scene_data([act_walk], times_ab, follow=0)
    scene_walk_ab['times'] = times_ab
    scene_walk_ab['length'] = span
    scene_trot, _ = cl.build_scene_data([act_trot], times_ab, follow=0)
    scene_trot['times'] = times_ab
    scene_trot['length'] = span

    ab_path = write_review_html(
        out_dir / 'test_review_ab.html',
        [],
        title='Cheetah Gait Compare — Walk vs Trot',
        compare=('Cheetah Walk', scene_walk_ab, 'Cheetah Trot', scene_trot),
    )
    print(f'wrote {ab_path} ({ab_path.stat().st_size / 1024:.1f} KB, {len(times_ab)} frames)')


if __name__ == '__main__':
    _run_self_test(sys.argv[1] if len(sys.argv) > 1 else None)
