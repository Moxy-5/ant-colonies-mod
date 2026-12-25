"""Reusable audio mixing and wildlife reference video post-processing for clip_look.py.

Two self-contained capabilities (Python stdlib + ffmpeg/ffprobe, zero external packages):

1. Beat-synced audio mixing (`mix_sound`, `resolve_sound`, `synth_foley`, `parse_sound_cues`, `cues_from_beats`):
   - Resolves mod `.ogg`/`.wav` assets under `savanna/src/main/resources/assets/antcolonies/sounds/`
     (including `sounds.json` event stems and numbered variants like `spotted_hyena_laugh_1.ogg`),
     direct file paths, or built-in procedural foley keywords (`step`, `thud`, `snap`, `whoosh`, `click`, `drum`).
   - Places cues at their exact timestamps in the normal-speed pass AND automatically mirrors them
     into the slow-motion pass at `normal_dur + slow_gap + t * slow`.

2. Cycle-matched side-by-side real wildlife reference video (`probe_video`, `side_by_side_ref`):
   - Trims `[start_s, end_s]` from a reference video, stretches it by `ratio = clip_length / (end_s - start_s)`
     so every frame matches our animation's exact stride/strike phase across both normal-speed (optionally
     looped) and slow-motion passes, scales to match the clip's height (even width), labels the panel,
     and `hstack`s side-by-side while preserving any audio track.
"""
from __future__ import annotations

import json
import math
import os
import random
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import wave
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOUNDS_DIR = ROOT / 'savanna' / 'src' / 'main' / 'resources' / 'assets' / 'antcolonies' / 'sounds'
SOUNDS_JSON = ROOT / 'savanna' / 'src' / 'main' / 'resources' / 'assets' / 'antcolonies' / 'sounds.json'

FOLEY_KINDS = ('step', 'thud', 'snap', 'whoosh', 'click', 'drum')
AUDIO_EXTS = ('.ogg', '.wav', '.mp3', '.flac')

_SOUNDS_JSON_CACHE: dict | None = None
_HAS_DRAWTEXT_CACHE: bool | None = None


# --- Tool & path helpers ----------------------------------------------------------------------------------------------

def _require_tool(name: str) -> str:
    exe = shutil.which(name)
    if not exe:
        raise RuntimeError(f'{name} was not found on PATH')
    return exe


def _sound_roots() -> list[Path]:
    """Candidate mod sound directories (savanna first, plus any drafts or other mods)."""
    roots: list[Path] = []
    if SOUNDS_DIR.is_dir():
        roots.append(SOUNDS_DIR)
    for rel in (
        Path('drafts') / 'savanna' / 'sounds',
        Path('framework') / 'src' / 'main' / 'resources' / 'assets' / 'colonyframework' / 'sounds',
    ):
        p = ROOT / rel
        if p.is_dir() and p not in roots:
            roots.append(p)
    return roots


def _load_sounds_json() -> dict:
    global _SOUNDS_JSON_CACHE
    if _SOUNDS_JSON_CACHE is not None:
        return _SOUNDS_JSON_CACHE
    if SOUNDS_JSON.is_file():
        try:
            _SOUNDS_JSON_CACHE = json.loads(SOUNDS_JSON.read_text(encoding='utf-8'))
            return _SOUNDS_JSON_CACHE
        except (OSError, json.JSONDecodeError):
            pass
    _SOUNDS_JSON_CACHE = {}
    return _SOUNDS_JSON_CACHE


def _body_plan_path(animal: str) -> Path | None:
    """Locate body_plans/<animal>.json across mod assets and drafts."""
    candidates = [
        ROOT / 'savanna' / 'src' / 'main' / 'resources' / 'assets' / 'antcolonies' / 'body_plans' / f'{animal}.json',
        ROOT / 'drafts' / 'savanna' / 'body_plans' / f'{animal}.json',
        ROOT / 'framework' / 'src' / 'main' / 'resources' / 'assets' / 'colonyframework' / 'body_plans' / f'{animal}.json',
    ]
    for p in candidates:
        if p.is_file():
            return p
    return None


def _run_ffmpeg(cmd: list[str], label: str = 'ffmpeg') -> subprocess.CompletedProcess:
    proc = subprocess.run(cmd, capture_output=True, text=True)
    if proc.returncode != 0:
        tail = (proc.stderr or proc.stdout or '').strip()[-600:]
        raise RuntimeError(f'{label} failed (exit {proc.returncode}): {tail}')
    return proc


# --- Procedural foley synthesis (pure stdlib: wave + math + struct) ---------------------------------------------------

def _write_mono_wav(samples: list[float], out_wav: Path, sample_rate: int = 44100, peak: float = 0.80) -> Path:
    out_wav = Path(out_wav)
    out_wav.parent.mkdir(parents=True, exist_ok=True)
    max_abs = max((abs(s) for s in samples), default=0.0)
    scale = (peak / max_abs) if max_abs > 1e-9 else 0.0
    frames = bytearray(len(samples) * 2)
    for i, s in enumerate(samples):
        val = math.tanh(s * scale * 1.15) / math.tanh(1.15) if scale > 0.0 else 0.0
        ival = max(-32767, min(32767, int(round(val * 32767.0))))
        struct.pack_into('<h', frames, i * 2, ival)
    with wave.open(str(out_wav), 'wb') as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sample_rate)
        wf.writeframes(bytes(frames))
    return out_wav


def synth_foley(kind: str, out_wav: str | Path, sample_rate: int = 44100) -> Path:
    """Synthesize a crisp, subtle short foley WAV using pure Python (wave + math).

    Supported kinds:
      - 'step':   soft earth scuff / paw footfall
      - 'thud':   heavy body landing / pin impact
      - 'snap':   crisp jaw / mandible click
      - 'whoosh': air swipe / leap rush
      - 'drum':   hollow alarm tap / resonant knock
      - 'click':  subtle beat tick
    """
    k = kind.strip().lower()
    if k.startswith('foley:'):
        k = k[6:]
    if k not in FOLEY_KINDS:
        raise ValueError(f'Unknown foley kind {kind!r}; expected one of {", ".join(FOLEY_KINDS)}')

    sr = int(sample_rate)
    rng = random.Random(hash(('antcolonies_foley_v1', k)) & 0xFFFFFFFF)
    out_path = Path(out_wav)

    if k == 'step':
        # Soft earth scuff: brief low thump + softly band-shaped sandy brush
        dur = 0.115
        n = int(sr * dur)
        samples = [0.0] * n
        lp1 = lp2 = 0.0
        phase = 0.0
        for i in range(n):
            t = i / sr
            noise = rng.uniform(-1.0, 1.0)
            lp1 += 0.22 * (noise - lp1)
            lp2 += 0.06 * (noise - lp2)
            scuff = lp1 - lp2
            env_scuff = (1.0 - math.exp(-t / 0.008)) * math.exp(-t / 0.032)
            freq = 52.0 + 48.0 * math.exp(-t / 0.025)
            phase += 2.0 * math.pi * freq / sr
            thump = math.sin(phase) * math.exp(-t / 0.022)
            samples[i] = 0.55 * thump + 0.85 * scuff * env_scuff
        return _write_mono_wav(samples, out_path, sr, peak=0.68)

    if k == 'thud':
        # Heavy body landing / pin: deep pitch-dropping sub + warm body boom + muffled dirt impact
        dur = 0.25
        n = int(sr * dur)
        samples = [0.0] * n
        lp = 0.0
        ph1 = ph2 = 0.0
        for i in range(n):
            t = i / sr
            atk = 1.0 - math.exp(-t / 0.003)
            f1 = 38.0 + 105.0 * math.exp(-t / 0.038)
            f2 = 78.0 + 135.0 * math.exp(-t / 0.024)
            ph1 += 2.0 * math.pi * f1 / sr
            ph2 += 2.0 * math.pi * f2 / sr
            sub = math.sin(ph1) * math.exp(-t / 0.075)
            body = math.sin(ph2) * math.exp(-t / 0.036)
            noise = rng.uniform(-1.0, 1.0)
            lp += 0.10 * (noise - lp)
            dirt = lp * math.exp(-t / 0.022)
            samples[i] = atk * (0.85 * sub + 0.35 * body + 0.60 * dirt)
        return _write_mono_wav(samples, out_path, sr, peak=0.86)

    if k == 'snap':
        # Crisp jaw / mandible click: sharp transient crack + brief tooth/chitin resonance
        dur = 0.085
        n = int(sr * dur)
        samples = [0.0] * n
        lp_hi = lp_lo = 0.0
        for i in range(n):
            t = i / sr
            atk = 1.0 - math.exp(-t / 0.0006)
            noise = rng.uniform(-1.0, 1.0)
            lp_hi += 0.58 * (noise - lp_hi)
            lp_lo += 0.14 * (noise - lp_lo)
            crack = (lp_hi - lp_lo) * math.exp(-t / 0.009)
            ping = (
                0.55 * math.sin(2.0 * math.pi * 1750.0 * t) * math.exp(-t / 0.008)
                + 0.30 * math.sin(2.0 * math.pi * 3150.0 * t) * math.exp(-t / 0.005)
                + 0.45 * math.sin(2.0 * math.pi * 640.0 * t) * math.exp(-t / 0.018)
            )
            samples[i] = atk * (1.25 * crack + 0.65 * ping)
        return _write_mono_wav(samples, out_path, sr, peak=0.82)

    if k == 'whoosh':
        # Air swipe / lunge: bell-enveloped sweeping band-passed noise
        dur = 0.26
        n = int(sr * dur)
        samples = [0.0] * n
        lp_hi = lp_lo = 0.0
        for i in range(n):
            u = i / max(1, n - 1)
            # Asymmetric bell peaking around 34% of duration
            env = (u ** 1.35) * ((1.0 - u) ** 2.4) * 14.0
            sweep = math.sin(math.pi * min(1.0, u * 1.15))
            a_hi = 0.06 + 0.28 * sweep
            a_lo = 0.015 + 0.06 * sweep
            noise = rng.uniform(-1.0, 1.0)
            lp_hi += a_hi * (noise - lp_hi)
            lp_lo += a_lo * (noise - lp_lo)
            band = lp_hi - lp_lo
            samples[i] = band * env
        return _write_mono_wav(samples, out_path, sr, peak=0.72)

    if k == 'drum':
        # Hollow alarm tap: woody fundamental + hollow overtones + crisp mallet hit
        dur = 0.22
        n = int(sr * dur)
        samples = [0.0] * n
        lp = 0.0
        ph = 0.0
        for i in range(n):
            t = i / sr
            atk = 1.0 - math.exp(-t / 0.0015)
            f0 = 172.0 + 58.0 * math.exp(-t / 0.015)
            ph += 2.0 * math.pi * f0 / sr
            tone = (
                0.80 * math.sin(ph) * math.exp(-t / 0.062)
                + 0.32 * math.sin(2.0 * math.pi * 274.0 * t) * math.exp(-t / 0.038)
                + 0.16 * math.sin(2.0 * math.pi * 430.0 * t) * math.exp(-t / 0.022)
            )
            noise = rng.uniform(-1.0, 1.0)
            lp += 0.35 * (noise - lp)
            tap = lp * math.exp(-t / 0.006)
            samples[i] = atk * (tone + 0.50 * tap)
        return _write_mono_wav(samples, out_path, sr, peak=0.78)

    # 'click': subtle clean beat tick
    dur = 0.048
    n = int(sr * dur)
    samples = [0.0] * n
    for i in range(n):
        t = i / sr
        atk = 1.0 - math.exp(-t / 0.0008)
        tick = (
            0.75 * math.sin(2.0 * math.pi * 1180.0 * t) * math.exp(-t / 0.0085)
            + 0.35 * math.sin(2.0 * math.pi * 2360.0 * t) * math.exp(-t / 0.0045)
        )
        samples[i] = atk * tick
    return _write_mono_wav(samples, out_path, sr, peak=0.62)


# --- Sound resolution & cue parsing -----------------------------------------------------------------------------------

def resolve_sound(spec: str | Path | None, cache_dir: str | Path | None = None) -> Path | None:
    """Resolve a sound spec to an existing audio file path, or None if not found.

    Accepts:
      - Direct file path (`C:/.../bite.ogg` or relative path)
      - Short mod sound stem (`spotted_hyena_bite`, `spotted_hyena_laugh`, `entity/spotted_hyena_bite`,
        or `antcolonies:entity/spotted_hyena_bite`) searched in mod `sounds/` and `sounds/entity/`
        (exact match, `sounds.json` event lookup, or prefix match such as `spotted_hyena_laugh` -> `spotted_hyena_laugh_1.ogg`)
      - Built-in procedural foley keyword (`step`, `thud`, `snap`, `whoosh`, `click`, `drum`, or `foley:<kind>`),
        synthesized to a WAV in `cache_dir` (or the OS temp cache directory).
    """
    if spec is None:
        return None
    raw = str(spec).strip()
    if not raw:
        return None

    # 1. Direct file path
    direct = Path(raw)
    if direct.is_file():
        return direct.resolve()

    # 2. Procedural foley keyword (exact match)
    lower = raw.lower()
    foley_key = lower[6:] if lower.startswith('foley:') else lower
    if foley_key in FOLEY_KINDS:
        target_dir = Path(cache_dir) if cache_dir is not None else (Path(tempfile.gettempdir()) / 'antcolonies_foley_cache')
        out_wav = target_dir / f'foley_{foley_key}.wav'
        if not out_wav.is_file() or out_wav.stat().st_size < 44:
            synth_foley(foley_key, out_wav)
        return out_wav

    # 3. Normalize mod sound stem
    rel = raw.replace('\\', '/').lstrip('/')
    if ':' in rel:
        ns, rest = rel.split(':', 1)
        if ns.lower() in ('antcolonies', 'colonyframework'):
            rel = rest.lstrip('/')

    roots = _sound_roots()

    # 3a. Exact relative path (with or without extension) under sounds/ or sounds/entity/
    for root in roots:
        for base in (root, root / 'entity'):
            cand = base / rel
            if cand.is_file():
                return cand.resolve()
            for ext in AUDIO_EXTS:
                cand_ext = base / f'{rel}{ext}'
                if cand_ext.is_file():
                    return cand_ext.resolve()

    # 3b. sounds.json event lookup (e.g. "spotted_hyena_laugh" -> antcolonies:entity/spotted_hyena_laugh_1)
    stem_only = Path(rel).stem
    sdata = _load_sounds_json()
    event = sdata.get(rel) or sdata.get(stem_only)
    if isinstance(event, dict):
        for entry in event.get('sounds', []):
            name = entry.get('name') if isinstance(entry, dict) else (entry if isinstance(entry, str) else '')
            if not name or name.startswith('minecraft:'):
                continue
            sub = name.split(':', 1)[1] if ':' in name else name
            for root in roots:
                for ext in AUDIO_EXTS:
                    cand = root / f'{sub}{ext}'
                    if cand.is_file():
                        return cand.resolve()

    # 3c. Prefix match in sounds/entity/ then sounds/ (preferring stem_1 / stem_* over loose prefix)
    target_stem = stem_only.lower()
    for root in roots:
        search_dirs = [d for d in (root / 'entity', root) if d.is_dir()]
        boundary_hits: list[Path] = []
        loose_hits: list[Path] = []
        for sdir in search_dirs:
            files = sorted(sdir.rglob('*')) if sdir == root else sorted(sdir.iterdir())
            for f in files:
                if not f.is_file() or f.suffix.lower() not in AUDIO_EXTS:
                    continue
                fs = f.stem.lower()
                if fs == target_stem:
                    return f.resolve()
                if fs.startswith(target_stem + '_') or fs.startswith(target_stem + '-') or re.match(
                    rf'^{re.escape(target_stem)}\d+$', fs
                ):
                    boundary_hits.append(f)
                elif fs.startswith(target_stem):
                    loose_hits.append(f)
            if boundary_hits:
                return sorted(boundary_hits)[0].resolve()
            if loose_hits:
                return sorted(loose_hits)[0].resolve()

    return None


def parse_sound_cues(spec_str: str | None) -> list[tuple[float, str, float]]:
    """Parse a CLI sound cue string into `[(time_s, sound_spec, gain), ...]`.

    Example:
        "0.35:spotted_hyena_bite,0.85:spotted_hyena_bone_crunch@0.8,1.2:thud"
        -> [(0.35, 'spotted_hyena_bite', 1.0), (0.85, 'spotted_hyena_bone_crunch', 0.8), (1.2, 'thud', 1.0)]
    """
    if not spec_str:
        return []
    cues: list[tuple[float, str, float]] = []
    for raw_item in str(spec_str).split(','):
        item = raw_item.strip()
        if not item:
            continue
        if ':' not in item:
            raise ValueError(f'Invalid sound cue {item!r}; expected "<time>:<sound>[@<gain>]"')
        t_part, sound_part = item.split(':', 1)
        t_clean = t_part.strip().rstrip('sS')
        try:
            t_sec = float(t_clean)
        except ValueError as exc:
            raise ValueError(f'Invalid cue timestamp {t_part!r} in {item!r}') from exc
        if t_sec < 0.0:
            raise ValueError(f'Cue timestamp must be >= 0, got {t_sec} in {item!r}')

        sound_part = sound_part.strip()
        gain = 1.0
        if '@' in sound_part:
            left, right = sound_part.rsplit('@', 1)
            try:
                gain = float(right.strip())
                sound_part = left.strip()
            except ValueError:
                pass
        if not sound_part:
            raise ValueError(f'Missing sound name in cue {item!r}')
        cues.append((t_sec, sound_part, gain))

    cues.sort(key=lambda c: c[0])
    return cues


def _parse_map_entry(val) -> tuple[str | None, float]:
    """Normalize a sound_map value (str, (sound, gain), or None) into (sound, gain)."""
    if val is None:
        return None, 1.0
    if isinstance(val, (tuple, list)):
        if len(val) == 0:
            return None, 1.0
        return (str(val[0]) if val[0] is not None else None, float(val[1]) if len(val) > 1 else 1.0)
    s = str(val).strip()
    if not s:
        return None, 1.0
    if '@' in s:
        left, right = s.rsplit('@', 1)
        try:
            return left.strip(), float(right.strip())
        except ValueError:
            pass
    return s, 1.0


def cues_from_beats(
    animal: str,
    duet_name: str,
    sound_map: dict | None = None,
) -> list[tuple[float, str, float]]:
    """Read contact/event beats from `body_plans/<animal>.json` duets and map them to sound cues.

    Heuristic defaults (overridable per beat name or substring via `sound_map`):
      - bite / clamp / throat / crunch / jaw / fang / grip -> `<animal>_bite` (or `<animal>_bone_crunch`) if present, else `snap`
      - growl / roar / bark / call / laugh / squeak        -> `<animal>_<word>` if present, else `drum`
      - pin / land / slam / down / push / crash / tumble   -> `thud`
      - trip / swipe / swat / leap / launch / pounce / spin -> `whoosh`
      - step / trot / walk / scuff                         -> `step`
      - boop / pat / tap / drum                            -> `drum`
      - fallback                                           -> `click`
    """
    plan_path = _body_plan_path(animal)
    if plan_path is None:
        raise FileNotFoundError(f'No body plan found for animal {animal!r}')
    plan = json.loads(plan_path.read_text(encoding='utf-8'))
    duets = plan.get('duets', {})
    if not isinstance(duets, dict) or duet_name not in duets or not isinstance(duets[duet_name], dict):
        avail = [k for k, v in duets.items() if isinstance(v, dict)] if isinstance(duets, dict) else []
        raise KeyError(f'Duet {duet_name!r} not found in {plan_path.name} (available: {", ".join(avail) or "none"})')

    beats = duets[duet_name].get('beats', [])
    smap = sound_map or {}
    smap_lower = {str(k).lower(): v for k, v in smap.items()}
    cues: list[tuple[float, str, float]] = []

    for beat in beats:
        if not isinstance(beat, dict) or 't' not in beat:
            continue
        t = float(beat['t'])
        raw_name = str(beat.get('name', ''))
        name = raw_name.lower()

        # 1. Explicit sound_map override (exact key, then substring key)
        mapped = None
        if raw_name in smap:
            mapped = _parse_map_entry(smap[raw_name])
        elif name in smap_lower:
            mapped = _parse_map_entry(smap_lower[name])
        else:
            for k_low, val in smap_lower.items():
                if k_low and k_low in name:
                    mapped = _parse_map_entry(val)
                    break

        if mapped is not None:
            snd, gain = mapped
            if snd is not None:
                cues.append((t, snd, gain))
            continue

        # 2. Heuristic mapping
        snd: str
        gain: float
        if any(w in name for w in ('crunch', 'bone')):
            cand = f'{animal}_bone_crunch'
            snd = cand if resolve_sound(cand) is not None else 'snap'
            gain = 0.95
        elif any(w in name for w in ('bite', 'clamp', 'throat', 'jaw', 'chomp', 'fang', 'nip', 'grip', 'lock')):
            cand = f'{animal}_bite'
            snd = cand if resolve_sound(cand) is not None else 'snap'
            gain = 0.95
        elif any(w in name for w in ('growl', 'roar', 'bark', 'call', 'laugh', 'squeak')):
            matched = next(w for w in ('growl', 'roar', 'bark', 'call', 'laugh', 'squeak') if w in name)
            cand = f'{animal}_{matched}'
            snd = cand if resolve_sound(cand) is not None else 'drum'
            gain = 0.85
        elif any(w in name for w in ('pin', 'land', 'slam', 'down', 'push', 'tumble', 'crash', 'impact', 'drop', 'stomp', 'hit')):
            snd, gain = 'thud', 0.95
        elif any(w in name for w in ('trip', 'swipe', 'swat', 'leap', 'launch', 'pounce', 'lunge', 'boing', 'buck', 'pivot', 'spin', 'slash', 'whip')):
            snd, gain = 'whoosh', 0.85
        elif any(w in name for w in ('step', 'trot', 'walk', 'gallop', 'scuff', 'run')):
            snd, gain = 'step', 0.75
        elif any(w in name for w in ('boop', 'pat', 'tap', 'drum')):
            snd, gain = 'drum', 0.72
        else:
            snd, gain = 'click', 0.60

        cues.append((t, snd, gain))

    cues.sort(key=lambda c: c[0])
    return cues


# --- Video probing ----------------------------------------------------------------------------------------------------

def _parse_fraction(text: str | None) -> float:
    if not text or text in ('0/0', 'N/A'):
        return 0.0
    if '/' in text:
        num, den = text.split('/', 1)
        try:
            d = float(den)
            return float(num) / d if d > 0 else 0.0
        except ValueError:
            return 0.0
    try:
        return float(text)
    except ValueError:
        return 0.0


def probe_video(path: str | Path) -> dict:
    """Inspect a video file via ffprobe.

    Returns dict with keys: `width`, `height`, `fps`, `duration`, `has_audio`, `video_codec`, `audio_codec`.
    """
    _require_tool('ffprobe')
    p = Path(path)
    if not p.is_file():
        raise FileNotFoundError(f'Video file not found: {p}')
    proc = _run_ffmpeg(
        [
            'ffprobe', '-v', 'error',
            '-print_format', 'json',
            '-show_format', '-show_streams',
            str(p),
        ],
        label=f'ffprobe ({p.name})',
    )
    info = json.loads(proc.stdout)
    streams = info.get('streams', [])
    fmt = info.get('format', {})
    vstream = next((s for s in streams if s.get('codec_type') == 'video'), None)
    astream = next((s for s in streams if s.get('codec_type') == 'audio'), None)
    if vstream is None:
        raise RuntimeError(f'No video stream found in {p}')

    width = int(vstream['width'])
    height = int(vstream['height'])
    fps = _parse_fraction(vstream.get('avg_frame_rate')) or _parse_fraction(vstream.get('r_frame_rate')) or 30.0

    dur = 0.0
    for cand in (fmt.get('duration'), vstream.get('duration')):
        if cand is not None and str(cand) not in ('', 'N/A'):
            try:
                dur = float(cand)
                if dur > 0:
                    break
            except ValueError:
                pass
    if dur <= 0.0 and vstream.get('nb_frames') and fps > 0:
        try:
            dur = int(vstream['nb_frames']) / fps
        except ValueError:
            pass

    return {
        'width': width,
        'height': height,
        'fps': fps,
        'duration': dur,
        'has_audio': astream is not None,
        'video_codec': vstream.get('codec_name', ''),
        'audio_codec': astream.get('codec_name', '') if astream else None,
    }


# --- Beat-synced audio mixing -----------------------------------------------------------------------------------------

def mix_sound(
    video_mp4: str | Path,
    out_mp4: str | Path,
    cues: list[tuple[float, str, float]] | str,
    slow: float = 1,
    normal_dur: float | None = None,
    slow_gap: float = 0.0,
    slow_audio: bool = True,
) -> Path:
    """Mix beat-synced sound cues into `video_mp4` and write `out_mp4` (H.264 copy + AAC 128k).

    Each cue `(t, sound_spec, gain)` is placed at `t` seconds during the normal-speed pass, and when
    `slow > 1`, `normal_dur` is provided, and `slow_audio=True`, also placed at
    `normal_dur + slow_gap + t * slow` (slightly softened and gently weighted so slow-mo sync reads cleanly).
    """
    _require_tool('ffmpeg')
    vpath = Path(video_mp4)
    opath = Path(out_mp4)
    if not vpath.is_file():
        raise FileNotFoundError(f'Input video not found: {vpath}')

    cue_list = parse_sound_cues(cues) if isinstance(cues, str) else list(cues or [])
    info = probe_video(vpath)
    total_dur = max(0.05, float(info['duration']))
    opath.parent.mkdir(parents=True, exist_ok=True)

    same_file = vpath.resolve() == opath.resolve()

    with tempfile.TemporaryDirectory(prefix='film_media_mix_', ignore_cleanup_errors=True) as tmp:
        tmp_dir = Path(tmp)
        target_out = (opath.parent / f'.{opath.stem}_mix_tmp{opath.suffix}') if same_file else opath

        # Build scheduled placements: (delay_s, resolved_path, gain, is_slow)
        placements: list[tuple[float, Path, float, bool]] = []
        for entry in cue_list:
            if len(entry) == 2:
                t_sec, spec = float(entry[0]), entry[1]
                gain = 1.0
            else:
                t_sec, spec, gain = float(entry[0]), entry[1], float(entry[2])
            resolved = resolve_sound(spec, cache_dir=tmp_dir)
            if resolved is None:
                continue
            if 0.0 <= t_sec < total_dur:
                placements.append((t_sec, resolved, max(0.0, gain), False))
            if slow and slow > 1 and normal_dur is not None and slow_audio:
                t_slow = float(normal_dur) + float(slow_gap) + t_sec * float(slow)
                if 0.0 <= t_slow < total_dur:
                    placements.append((t_slow, resolved, max(0.0, gain) * 0.85, True))

        # Deduplicate unique audio files as ffmpeg inputs (starting at input index 1)
        unique_files: list[Path] = []
        file_index: dict[Path, int] = {}
        uses_per_file: dict[int, int] = {}
        for _, fpath, _, _ in placements:
            if fpath not in file_index:
                idx = len(unique_files) + 1
                file_index[fpath] = idx
                unique_files.append(fpath)
                uses_per_file[idx] = 0
            uses_per_file[file_index[fpath]] += 1

        # Build filter_complex script
        filters: list[str] = [
            f'anullsrc=r=44100:cl=stereo:d={total_dur + 0.25:.6f},atrim=0:{total_dur:.6f}[bed]'
        ]

        # Split any sound input reused across multiple cues
        next_split_slot: dict[int, int] = {}
        for idx, count in uses_per_file.items():
            if count > 1:
                outs = ''.join(f'[src_{idx}_{k}]' for k in range(count))
                filters.append(
                    f'[{idx}:a]aformat=sample_fmts=fltp:sample_rates=44100:channel_layouts=stereo,'
                    f'asplit={count}{outs}'
                )
                next_split_slot[idx] = 0
            else:
                filters.append(
                    f'[{idx}:a]aformat=sample_fmts=fltp:sample_rates=44100:channel_layouts=stereo[src_{idx}_0]'
                )
                next_split_slot[idx] = 0

        mix_labels = ['[bed]']
        for ci, (delay_s, fpath, gain, is_slow) in enumerate(placements):
            idx = file_index[fpath]
            slot = next_split_slot[idx]
            next_split_slot[idx] = slot + 1
            src_lbl = f'[src_{idx}_{slot}]'
            delay_ms = max(0, int(round(delay_s * 1000.0)))
            chain = []
            if is_slow:
                # Subtle weight shift on slow-mo pass while keeping exact beat attack at adelay
                chain.append('asetrate=39690,aresample=44100')
            chain.append(f'volume={gain:.4f}')
            if delay_ms > 0:
                chain.append(f'adelay={delay_ms}:all=1')
            out_lbl = f'[c{ci}]'
            filters.append(f'{src_lbl}{",".join(chain)}{out_lbl}')
            mix_labels.append(out_lbl)

        if len(mix_labels) == 1:
            filters.append(f'[bed]anull[aout]')
        else:
            filters.append(
                f'{"".join(mix_labels)}amix=inputs={len(mix_labels)}:duration=first:'
                f'dropout_transition=0:normalize=0,'
                f'alimiter=limit=0.95:attack=5:release=50,'
                f'atrim=0:{total_dur:.6f}[aout]'
            )

        filter_script = tmp_dir / 'mix_filter.txt'
        filter_script.write_text(';\n'.join(filters), encoding='utf-8')

        cmd = ['ffmpeg', '-v', 'error', '-y', '-i', str(vpath)]
        for fpath in unique_files:
            cmd += ['-i', str(fpath)]
        cmd += [
            '-filter_complex_script', str(filter_script),
            '-map', '0:v:0',
            '-map', '[aout]',
            '-c:v', 'copy',
            '-c:a', 'aac',
            '-b:a', '128k',
            '-ar', '44100',
            '-ac', '2',
            '-shortest',
            '-movflags', '+faststart',
            str(target_out),
        ]
        _run_ffmpeg(cmd, label='ffmpeg mix_sound')

        if same_file:
            target_out.replace(opath)

    return opath


# --- Side-by-side real wildlife reference video -----------------------------------------------------------------------

def _has_drawtext() -> bool:
    global _HAS_DRAWTEXT_CACHE
    if _HAS_DRAWTEXT_CACHE is not None:
        return _HAS_DRAWTEXT_CACHE
    try:
        proc = subprocess.run(['ffmpeg', '-hide_banner', '-filters'], capture_output=True, text=True)
        _HAS_DRAWTEXT_CACHE = bool(re.search(r'\bdrawtext\b', proc.stdout or ''))
    except OSError:
        _HAS_DRAWTEXT_CACHE = False
    return _HAS_DRAWTEXT_CACHE


def _find_font_file() -> str | None:
    candidates = [
        r'C:\Windows\Fonts\segoeui.ttf',
        r'C:\Windows\Fonts\arial.ttf',
        r'C:\Windows\Fonts\consola.ttf',
        '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',
        '/System/Library/Fonts/Helvetica.ttc',
    ]
    for c in candidates:
        if os.path.isfile(c):
            return c
    return None


def _escape_drawtext_val(text: str) -> str:
    return (
        text.replace('\\', '/')
        .replace(':', r'\:')
        .replace("'", r"\'")
        .replace('%', r'\%')
    )


def _drawtext_filter(label_text: str, clip_h: int) -> str | None:
    if not label_text or not _has_drawtext():
        return None
    font_path = _find_font_file()
    fontsize = max(14, min(28, int(round(clip_h * 0.036))))
    escaped_text = _escape_drawtext_val(label_text)
    parts = []
    if font_path:
        parts.append(f"fontfile='{_escape_drawtext_val(font_path)}'")
    parts += [
        f"text='{escaped_text}'",
        'x=12',
        'y=12',
        f'fontsize={fontsize}',
        'fontcolor=white',
        'box=1',
        'boxcolor=black@0.58',
        'boxborderw=6',
    ]
    return 'drawtext=' + ':'.join(parts)


def side_by_side_ref(
    clip_mp4: str | Path,
    ref_video: str | Path,
    out_mp4: str | Path,
    cycle: tuple[float, float] | str,
    clip_length: float,
    slow: float = 1,
    normal_dur: float | None = None,
    loop: bool = True,
    label: str | None = None,
    slow_gap: float = 0.0,
) -> Path:
    """Stack a cycle-matched real wildlife reference video beside `clip_mp4`.

    - Trims `[start_s, end_s]` from `ref_video`.
    - Stretches timestamps by `ratio = clip_length / (end_s - start_s)` so every frame of the real animal
      matches the same stride/strike fraction as `clip_mp4` across both the normal-speed pass (looped if
      `normal_dur > clip_length` and `loop=True`) and the `slow`x slow-motion pass (at `ratio * slow`).
    - Scales the reference panel to match `clip_mp4`'s height (preserving aspect ratio, even width),
      adds a clean top-left label when drawtext is available (gracefully skipping if unavailable),
      and preserves any audio stream from `clip_mp4`.
    """
    _require_tool('ffmpeg')
    cpath = Path(clip_mp4)
    rpath = Path(ref_video)
    opath = Path(out_mp4)
    if not cpath.is_file():
        raise FileNotFoundError(f'Clip video not found: {cpath}')
    if not rpath.is_file():
        raise FileNotFoundError(f'Reference video not found: {rpath}')

    if isinstance(cycle, str):
        parts = [float(v.strip()) for v in cycle.split(',')]
        if len(parts) != 2:
            raise ValueError(f'Invalid cycle {cycle!r}; expected "start,end"')
        start_s, end_s = parts
    else:
        start_s, end_s = float(cycle[0]), float(cycle[1])

    clip_len = float(clip_length)
    if clip_len <= 0.0:
        raise ValueError(f'clip_length must be > 0, got {clip_len}')
    if not (0.0 <= start_s < end_s):
        raise ValueError(f'Invalid cycle ({start_s}, {end_s}): require 0 <= start < end')

    clip_info = probe_video(cpath)
    ref_info = probe_video(rpath)

    if end_s > ref_info['duration'] + 0.05:
        raise ValueError(
            f'cycle end ({end_s:.3f}s) exceeds reference video duration ({ref_info["duration"]:.3f}s)'
        )
    end_s = min(end_s, ref_info['duration'])
    ref_dur = end_s - start_s
    if ref_dur <= 1e-4:
        raise ValueError('Reference cycle duration is too short')

    clip_h = int(clip_info['height'])
    clip_fps = float(clip_info['fps']) if clip_info['fps'] > 0 else 30.0
    total_dur = max(0.05, float(clip_info['duration']))
    slow_val = float(slow) if slow else 1.0
    gap_val = max(0.0, float(slow_gap))

    # Stretch factor for PTS: 1 reference cycle (ref_dur) -> 1 clip cycle (clip_len)
    ratio = clip_len / ref_dur
    # Playback speed of the real footage relative to real time during the normal pass
    ref_speed = ref_dur / clip_len
    label_text = label if label is not None else f'Ref {ref_speed:.2f}x'

    if normal_dur is None:
        if slow_val > 1.0:
            norm_dur = max(0.05, (total_dur - gap_val) / (1.0 + slow_val))
        else:
            norm_dur = total_dur
    else:
        norm_dur = min(total_dur, max(0.05, float(normal_dur)))

    slow_dur = max(0.0, total_dur - norm_dur - gap_val) if slow_val > 1.0 else 0.0
    has_slow = slow_val > 1.0 and slow_dur > 1e-3

    # Fast input seek when cycle starts well into a long reference clip, while staying frame-accurate
    seek_s = max(0.0, start_s - 2.0) if start_s > 3.0 else 0.0
    rel_start = start_s - seek_s
    rel_end = end_s - seek_s

    def _build_filter(include_drawtext: bool) -> str:
        lines: list[str] = []
        base_chain = (
            f'[1:v]trim=start={rel_start:.6f}:end={rel_end:.6f},setpts=PTS-STARTPTS,'
            f'scale=-2:{clip_h},setsar=1'
        )
        if has_slow:
            lines.append(f'{base_chain},split=2[ref_n_src][ref_s_src]')

            # Normal-speed pass
            n_size = min(32767, max(2, int(math.ceil(clip_len * clip_fps)) + 24))
            n_parts = [f'setpts=PTS*{ratio:.8f}', f'fps={clip_fps:.6f}']
            if loop and norm_dur > clip_len + 1e-3:
                n_parts.append(f'loop=loop=-1:size={n_size}:start=0')
                n_parts.append(f'setpts=N/({clip_fps:.6f}*TB)')
            n_parts.append(f'tpad=stop_mode=clone:stop_duration={gap_val + 0.5:.6f}')
            n_parts.append(f'trim=duration={norm_dur + gap_val:.6f}')
            n_parts.append('setpts=PTS-STARTPTS')
            lines.append(f'[ref_n_src]{",".join(n_parts)}[ref_norm]')

            # Slow-motion pass
            slow_cycle = clip_len * slow_val
            s_size = min(32767, max(2, int(math.ceil(slow_cycle * clip_fps)) + 24))
            s_parts = [f'setpts=PTS*{ratio * slow_val:.8f}', f'fps={clip_fps:.6f}']
            if loop and slow_dur > slow_cycle + 1e-3:
                s_parts.append(f'loop=loop=-1:size={s_size}:start=0')
                s_parts.append(f'setpts=N/({clip_fps:.6f}*TB)')
            s_parts.append('tpad=stop_mode=clone:stop_duration=1.0')
            s_parts.append(f'trim=duration={slow_dur + 0.5:.6f}')
            s_parts.append('setpts=PTS-STARTPTS')
            lines.append(f'[ref_s_src]{",".join(s_parts)}[ref_slow]')

            lines.append('[ref_norm][ref_slow]concat=n=2:v=1:a=0[ref_cat]')
            ref_lbl = '[ref_cat]'
        else:
            lines.append(f'{base_chain}[ref_n_src]')
            n_size = min(32767, max(2, int(math.ceil(clip_len * clip_fps)) + 24))
            n_parts = [f'setpts=PTS*{ratio:.8f}', f'fps={clip_fps:.6f}']
            if loop and total_dur > clip_len + 1e-3:
                n_parts.append(f'loop=loop=-1:size={n_size}:start=0')
                n_parts.append(f'setpts=N/({clip_fps:.6f}*TB)')
            n_parts.append('tpad=stop_mode=clone:stop_duration=1.0')
            n_parts.append(f'trim=duration={total_dur + 0.5:.6f}')
            n_parts.append('setpts=PTS-STARTPTS')
            lines.append(f'[ref_n_src]{",".join(n_parts)}[ref_cat]')
            ref_lbl = '[ref_cat]'

        dt = _drawtext_filter(label_text, clip_h) if include_drawtext else None
        if dt:
            lines.append(f'{ref_lbl}{dt}[ref_final]')
        else:
            lines.append(f'{ref_lbl}null[ref_final]')

        lines.append('[0:v]setsar=1[left]')
        lines.append('[left][ref_final]hstack=inputs=2:shortest=1[vout]')
        return ';\n'.join(lines)

    opath.parent.mkdir(parents=True, exist_ok=True)
    same_file = cpath.resolve() == opath.resolve()

    with tempfile.TemporaryDirectory(prefix='film_media_ref_', ignore_cleanup_errors=True) as tmp:
        tmp_dir = Path(tmp)
        target_out = (opath.parent / f'.{opath.stem}_ref_tmp{opath.suffix}') if same_file else opath

        def _encode(include_drawtext: bool) -> subprocess.CompletedProcess:
            fscript = tmp_dir / f'ref_filter_{int(include_drawtext)}.txt'
            fscript.write_text(_build_filter(include_drawtext), encoding='utf-8')
            cmd = ['ffmpeg', '-v', 'error', '-y', '-i', str(cpath)]
            if seek_s > 0.0:
                cmd += ['-ss', f'{seek_s:.6f}']
            cmd += [
                '-i', str(rpath),
                '-filter_complex_script', str(fscript),
                '-map', '[vout]',
            ]
            if clip_info['has_audio']:
                cmd += ['-map', '0:a:0', '-c:a', 'copy']
            else:
                cmd += ['-an']
            cmd += [
                '-c:v', 'libx264',
                '-crf', '19',
                '-preset', 'veryfast',
                '-pix_fmt', 'yuv420p',
                '-movflags', '+faststart',
                str(target_out),
            ]
            return subprocess.run(cmd, capture_output=True, text=True)

        proc = _encode(include_drawtext=True)
        if proc.returncode != 0:
            # Graceful fallback without drawtext (e.g. missing fontconfig on Windows)
            proc = _encode(include_drawtext=False)
            if proc.returncode != 0:
                tail = (proc.stderr or proc.stdout or '').strip()[-600:]
                raise RuntimeError(f'ffmpeg side_by_side_ref failed (exit {proc.returncode}): {tail}')

        if same_file:
            target_out.replace(opath)

    return opath


# --- Self-test --------------------------------------------------------------------------------------------------------

def _pick_scratch_dir() -> Path:
    candidates = []
    if len(sys.argv) > 1:
        candidates.append(Path(sys.argv[1]))
    if os.environ.get('FILM_MEDIA_TEST_DIR'):
        candidates.append(Path(os.environ['FILM_MEDIA_TEST_DIR']))
    candidates += [
        Path(r'C:\Users\jfena\.gemini\antigravity\brain\76cc5637-3f14-4f5e-932b-06946bd7dba3\scratch'),
        Path(r'C:\Users\jfena\.gemini\antigravity\brain\404fa7c9-7072-473f-8e5f-83a99b9b706\scratch'),
        Path(tempfile.gettempdir()) / 'film_media_selftest',
    ]
    for cand in candidates:
        try:
            cand.mkdir(parents=True, exist_ok=True)
            probe = cand / '.write_probe'
            probe.write_text('ok', encoding='utf-8')
            probe.unlink()
            return cand
        except OSError:
            continue
    raise RuntimeError('No writable scratch directory available for self-test')


def _self_test() -> int:
    scratch = _pick_scratch_dir()
    print(f'[film_media self-test] scratch dir: {scratch}')

    # 1. resolve_sound on real mod .ogg + prefix variant + procedural foley
    bite_ogg = resolve_sound('spotted_hyena_bite')
    assert bite_ogg is not None and bite_ogg.is_file() and bite_ogg.suffix == '.ogg', f'Expected real ogg, got {bite_ogg}'
    laugh_ogg = resolve_sound('spotted_hyena_laugh')
    assert laugh_ogg is not None and laugh_ogg.is_file() and 'spotted_hyena_laugh_1' in laugh_ogg.name, (
        f'Expected laugh prefix match, got {laugh_ogg}'
    )
    print(f'  resolve_sound("spotted_hyena_bite")  -> {bite_ogg}')
    print(f'  resolve_sound("spotted_hyena_laugh") -> {laugh_ogg}')

    foley_dir = scratch / 'foley_test'
    for kind in ('step', 'thud', 'snap', 'whoosh', 'click', 'drum'):
        wav = resolve_sound(kind, cache_dir=foley_dir)
        assert wav is not None and wav.is_file() and wav.stat().st_size > 1000, f'Bad foley {kind}: {wav}'
        with wave.open(str(wav), 'rb') as wf:
            dur = wf.getnframes() / wf.getframerate()
            assert dur > 0.03, f'Too short foley {kind}: {dur}'
        print(f'  resolve_sound({kind!r:8})            -> {wav.name} ({dur*1000:.0f} ms, {wav.stat().st_size} B)')

    # 2. parse_sound_cues & cues_from_beats
    parsed = parse_sound_cues('0.35:spotted_hyena_bite,0.85:spotted_hyena_bone_crunch@0.8,1.2:thud')
    assert parsed == [
        (0.35, 'spotted_hyena_bite', 1.0),
        (0.85, 'spotted_hyena_bone_crunch', 0.8),
        (1.2, 'thud', 1.0),
    ], f'Unexpected parsed cues: {parsed}'
    print(f'  parse_sound_cues -> {parsed}')

    cheetah_cues = cues_from_beats('cheetah', 'cheetah_hunt_sprint')
    assert len(cheetah_cues) >= 5, f'Expected cheetah duet beats, got {cheetah_cues}'
    print(f'  cues_from_beats("cheetah", "cheetah_hunt_sprint") -> {len(cheetah_cues)} cues: {cheetah_cues[:4]}...')

    # 3. Generate two tiny 2-second synthetic test MP4s via ffmpeg
    test_clip = scratch / 'test_clip.mp4'
    test_ref = scratch / 'test_ref.mp4'
    _run_ffmpeg([
        'ffmpeg', '-v', 'error', '-y',
        '-f', 'lavfi', '-i', 'testsrc=size=320x240:rate=30:duration=2.0',
        '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-preset', 'ultrafast',
        str(test_clip),
    ], label='gen test_clip.mp4')
    _run_ffmpeg([
        'ffmpeg', '-v', 'error', '-y',
        '-f', 'lavfi', '-i', 'smptebars=size=320x180:rate=30:duration=2.0',
        '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-preset', 'ultrafast',
        str(test_ref),
    ], label='gen test_ref.mp4')

    clip_info = probe_video(test_clip)
    ref_info = probe_video(test_ref)
    print(f'  test_clip.mp4: {clip_info}')
    print(f'  test_ref.mp4:  {ref_info}')
    assert clip_info['width'] == 320 and clip_info['height'] == 240 and not clip_info['has_audio']

    # 4. Test mix_sound with real spotted_hyena_bite.ogg + thud (normal_dur=0.5, slow=3 -> slow pass at 0.5..2.0s)
    with_sound = scratch / 'test_clip_with_sound.mp4'
    mix_cues = [(0.10, 'spotted_hyena_bite', 1.0), (0.35, 'thud', 0.9)]
    mix_sound(test_clip, with_sound, mix_cues, slow=3, normal_dur=0.5, slow_gap=0.0, slow_audio=True)
    sound_info = probe_video(with_sound)
    print(f'  With-sound output: {sound_info}')
    assert sound_info['video_codec'] == 'h264', f'Expected h264, got {sound_info}'
    assert sound_info['has_audio'] and sound_info['audio_codec'] == 'aac', f'Expected aac audio, got {sound_info}'
    assert abs(sound_info['duration'] - clip_info['duration']) < 0.08, (
        f'Duration mismatch: {sound_info["duration"]} vs {clip_info["duration"]}'
    )

    # 5. Test side_by_side_ref on the audio-mixed clip with slow=3
    # ref is 320x180 (16:9); scaled to clip height 240 -> width = round(320 * 240 / 180) = 426 (even) -> total 746x240
    sbs_out = scratch / 'test_side_by_side.mp4'
    side_by_side_ref(
        with_sound,
        test_ref,
        sbs_out,
        cycle=(0.2, 1.0),
        clip_length=0.5,
        slow=3,
        normal_dur=0.5,
        loop=True,
    )
    sbs_info = probe_video(sbs_out)
    expected_ref_w = int(round(ref_info['width'] * clip_info['height'] / ref_info['height']))
    expected_ref_w += expected_ref_w % 2  # scale=-2 rounds to nearest even
    print(f'  Side-by-side output: {sbs_info}')
    assert sbs_info['video_codec'] == 'h264', f'Expected h264, got {sbs_info}'
    assert sbs_info['height'] == clip_info['height'], f'Height mismatch: {sbs_info["height"]} vs {clip_info["height"]}'
    assert abs(sbs_info['width'] - (clip_info['width'] + expected_ref_w)) <= 2, (
        f'Width mismatch: {sbs_info["width"]} vs {clip_info["width"]} + {expected_ref_w}'
    )
    assert sbs_info['has_audio'] and sbs_info['audio_codec'] == 'aac', f'Audio not preserved: {sbs_info}'
    assert abs(sbs_info['duration'] - clip_info['duration']) < 0.08, (
        f'Duration mismatch: {sbs_info["duration"]} vs {clip_info["duration"]}'
    )

    print('[film_media self-test] ALL CHECKS PASSED!')
    return 0


if __name__ == '__main__':
    sys.exit(_self_test())
