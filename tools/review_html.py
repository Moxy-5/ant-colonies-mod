"""Self-contained interactive 3D HTML review viewer generator (zero external CDNs).

Generates offline interactive 3D viewers powered by the exact same Three.js rendering math and
scene data format as tools/clip_look.py (GeckoLib mirroring, box UVs, soft joints, hidden bones,
sun + soft shadows + procedural savanna ground + underside fill light). Works in any browser
and as an Antigravity user-facing sidebar HTML artifact (responsive from ~420px to widescreen).

Public API:
    chapter_from_scene(name, scene_data, beats=None, close_targets=None, label=None) -> dict
    beats_from_duet(duet_obj, actors, radius=None, zoom=1.0) -> list[dict]
    build_review_html(chapters, title='Animation Studio Review', compare=None, default_view='hero') -> str
    write_review_html(out_path, chapters, title='Animation Studio Review', compare=None, default_view='hero') -> Path
"""
import base64
import html as _html
import json
import math
import os
import struct
import sys
import zlib
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import clip_look as cl  # noqa: E402

THREE_PATH = cl.ROOT / 'tools/vendor/three.min.js'

PRESET_ORDER = ['hero', 'side', 'other', 'front', 'back', 'above', 'low', 'under']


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


def chapter_from_scene(name, scene_data, beats=None, close_targets=None, label=None, *,
                       times=None, length=None, compare=None):
    """Build a normalized chapter dict for build_review_html."""
    chapter = {
        'name': str(name),
        'label': str(label or name),
        'beats': _normalize_beats(beats),
        'close_targets': _normalize_close_targets(close_targets),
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
            a2 = _compress_mesh_actor(a) if a.get('kind') == 'mesh' else dict(a)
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
  .btn.active {
    background: var(--accent-bg); border-color: var(--accent); color: #ffd39b;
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
  /* Stage */
  #stage {
    position: relative; flex: 1; min-height: 0; width: 100%;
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
  #hud-hint {
    position: absolute; bottom: 8px; right: 8px; pointer-events: none;
    background: rgba(16, 19, 24, 0.62); color: #b7c2d6;
    border-radius: 4px; padding: 2px 7px; font-size: 10.5px;
  }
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
  #beats {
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
  .beat-tip {
    position: absolute; bottom: 18px; left: 50%; transform: translateX(-50%);
    background: #0d1015; border: 1px solid var(--border); color: var(--text);
    padding: 2px 6px; border-radius: 4px; font-size: 10px; white-space: nowrap;
    pointer-events: none; opacity: 0; transition: opacity 0.1s; z-index: 10;
  }
  .beat-pin.contact .beat-tip { transform: translateX(-50%) rotate(-45deg); bottom: 16px; }
  .beat-pin:hover .beat-tip { opacity: 1; }
  #time-readout {
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    font-size: 11px; color: var(--text); font-variant-numeric: tabular-nums;
    white-space: nowrap; min-width: 78px; text-align: right;
  }
  @media (max-width: 540px) {
    #hud-hint { display: none; }
    #topbar { padding: 5px 8px; }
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
    <div id="compare-seg">
      <button class="btn seg active" data-cmp="split">Split A|B</button>
      <button class="btn seg" data-cmp="a">A only</button>
      <button class="btn seg" data-cmp="b">B only</button>
    </div>
  </div>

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
    <div id="hud-hint">Drag: orbit · Shift/Right-drag: pan · Wheel: zoom · Space: play</div>
  </div>

  <div id="dock">
    <div id="timeline-row">
      <div id="scrubber" title="Drag to scrub timeline">
        <div id="track">
          <div id="fill"></div>
          <div id="beats"></div>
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

  // Scratch math objects reused during bone matrix slerp (zero per-frame allocations)
  const _mA = new THREE.Matrix4(), _mB = new THREE.Matrix4();
  const _pA = new THREE.Vector3(), _pB = new THREE.Vector3();
  const _qA = new THREE.Quaternion(), _qB = new THREE.Quaternion();
  const _sA = new THREE.Vector3(), _sB = new THREE.Vector3();
  const _camRight = new THREE.Vector3(), _camUp = new THREE.Vector3();

  function setMat3x4(mat, m) {
    mat.set(m[0], m[1], m[2], m[3], m[4], m[5], m[6], m[7], m[8], m[9], m[10], m[11], 0, 0, 0, 1);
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
      this.actorGroup = new THREE.Group();
      this.scene.add(this.actorGroup);

      this.disposables = [];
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

    clearScene() {
      this.loadGen += 1;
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
        this.disposables.push(tex, texturedMat, blackMat);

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
            meshes: [mesh], texturedMat, blackMat,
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
        const meshes = [];
        root.scale.set(-1 / 16, 1 / 16, 1 / 16);
        this.actorGroup.add(root);

        a.bones.forEach(b => {
          const g = new THREE.Group();
          g.matrixAutoUpdate = false;
          groups[b.name] = g;
          root.add(g);
          (b.cubes || []).forEach(c => {
            const bg = makeBoxGeo(c, a.w, a.h);
            this.disposables.push(bg);
            const m = new THREE.Mesh(bg, texturedMat);
            m.castShadow = m.receiveShadow = true;
            meshes.push(m);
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
        return { kind: 'rig', a, groups, meshes, texturedMat, blackMat };
      });
    }

    poseAt(t) {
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
        }
      });

      const at0 = f0.at || [0, 0], at1 = f1.at || [0, 0];
      return exact ? [at0[0], at0[1]] : [at0[0] + (at1[0] - at0[0]) * u, at0[1] + (at1[1] - at0[1]) * u];
    }

    syncVisualModes(black, shadows) {
      if (this.lastBlack === black && this.lastShadows === shadows) return;
      this.lastBlack = black;
      this.lastShadows = shadows;
      const cast = !black && shadows;
      this.renderer.shadowMap.enabled = cast;
      this.sun.castShadow = cast;
      this.actors.forEach(k => {
        const mat = black ? k.blackMat : k.texturedMat;
        k.meshes.forEach(m => {
          m.material = mat;
          m.castShadow = cast;
          m.receiveShadow = cast;
        });
        mat.needsUpdate = true;
      });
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
      const frameAt = this.poseAt(t);
      this.syncVisualModes(opts.black, opts.shadows);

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
  const compareSegEl = document.getElementById('compare-seg');
  const hudTextEl = document.getElementById('hud-text');
  const scrubberEl = document.getElementById('scrubber');
  const fillEl = document.getElementById('fill');
  const thumbEl = document.getElementById('thumb');
  const beatsEl = document.getElementById('beats');
  const timeReadoutEl = document.getElementById('time-readout');
  const btnPlay = document.getElementById('btn-play');
  const btnPrev = document.getElementById('btn-prev');
  const btnNext = document.getElementById('btn-next');
  const btnLoop = document.getElementById('btn-loop');
  const btnBlack = document.getElementById('btn-black');
  const btnGround = document.getElementById('btn-ground');
  const btnShadows = document.getElementById('btn-shadows');
  const btnClose = document.getElementById('btn-close');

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
    state.closeList = buildCloseList(ch);
    state.activeBeatIdx = -1;

    if (ch.compare) {
      state.isCompare = true;
      const sa = ch.compare.scene_a, sb = ch.compare.scene_b;
      vpA.loadScene(sa);
      vpB.loadScene(sb);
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
    applyCompareLayout();
    renderBeatPins();
    applyPreset(PAYLOAD.defaultView || 'hero');
    updateTimelineUI();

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
    updateTimelineUI();
    updateHudChip();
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
    updateTimelineUI();
    updateHudChip();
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
    if (e.target && (e.target.tagName === 'INPUT' || e.target.tagName === 'TEXTAREA')) return;
    if (e.code === 'Space') {
      e.preventDefault();
      btnPlay.click();
    } else if (e.code === 'ArrowLeft') {
      e.preventDefault();
      stepFrames(e.shiftKey ? -5 : -1);
    } else if (e.code === 'ArrowRight') {
      e.preventDefault();
      stepFrames(e.shiftKey ? 5 : 1);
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
      updateTimelineUI();
      updateHudChip();
      state.dirty = true;
    }

    if (state.dirty) {
      state.dirty = false;
      const opts = { black: state.black, ground: state.ground, shadows: state.shadows };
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
    out_dir = Path(out_dir) if out_dir else Path(r'C:\Users\jfena\.gemini\antigravity\brain\76cc5637-3f14-4f5e-932b-06946bd7dba3\scratch')
    out_dir.mkdir(parents=True, exist_ok=True)

    # 1. Single-scene + beat-markers interactive viewer (cheetah_hunt_stalk duet at 24 fps)
    duet, actors = cl.duet_actors('cheetah', 'cheetah_hunt_stalk')
    fps = 24
    n_frames = int(round(duet.length * fps)) + 1
    times = [min(duet.length, i / fps) for i in range(n_frames)]
    scene_duet, _ = cl.build_scene_data(actors, times, follow=False)
    scene_duet['times'] = times
    scene_duet['length'] = duet.length
    beats = beats_from_duet(duet, actors)
    ch_duet = chapter_from_scene('Cheetah Stalk Duet', scene_duet, beats=beats)

    single_path = write_review_html(
        out_dir / 'test_review_single.html',
        [ch_duet],
        title='Cheetah Stalk Duet — Interactive Review',
    )
    print(f'wrote {single_path} ({single_path.stat().st_size / 1024:.1f} KB, {len(times)} frames, {len(beats)} beats)')

    # 2. Synchronized A/B compare viewer (cheetah:walk vs cheetah:trot at 24 fps)
    act_walk = cl.Actor('cheetah', [('walk', 2.0)])
    act_trot = cl.Actor('cheetah', [('trot', 3.0)])
    span = max(act_walk.length, act_trot.length)
    n_ab = int(round(span * fps)) + 1
    times_ab = [min(span, i / fps) for i in range(n_ab)]
    scene_walk, _ = cl.build_scene_data([act_walk], times_ab, follow=0)
    scene_walk['times'] = times_ab
    scene_walk['length'] = span
    scene_trot, _ = cl.build_scene_data([act_trot], times_ab, follow=0)
    scene_trot['times'] = times_ab
    scene_trot['length'] = span

    ab_path = write_review_html(
        out_dir / 'test_review_ab.html',
        [],
        title='Cheetah Gait Compare — Walk vs Trot',
        compare=('Cheetah Walk', scene_walk, 'Cheetah Trot', scene_trot),
    )
    print(f'wrote {ab_path} ({ab_path.stat().st_size / 1024:.1f} KB, {len(times_ab)} frames)')


if __name__ == '__main__':
    _run_self_test(sys.argv[1] if len(sys.argv) > 1 else None)
