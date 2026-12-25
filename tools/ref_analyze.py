"""Wildlife motion-timing analyzer & storyboard generator (pure Python + ffmpeg/ffprobe + Pillow).

Extracts per-frame motion energy and motion-weighted centroids directly from an
ffmpeg raw grayscale pipe, detects stillness pauses, action bursts, impact/stride
peaks, and repeating gait cycles via normalized autocorrelation, then renders a
labeled `ref_storyboard.png` with a bottom motion-energy timeline chart and writes
`analysis.json` (with a ready-to-run `clip_look.py --ref ... --cycle ...` command).

CLI:
    python tools/ref_analyze.py <video.mp4|webm> [--out <dir>] [--fps 15] [--start 0] [--end <sec>]
                                [--frames 12] [--min-cycle 0.25] [--max-cycle 2.5]
    python tools/ref_analyze.py --self-test

Python API:
    probe_video, extract_motion_curve, detect_events, render_storyboard, analyze_video.
"""
from __future__ import annotations

import argparse
import io
import json
import math
import os
import subprocess
import sys
import tempfile
from pathlib import Path
from typing import Any

from PIL import Image, ImageChops, ImageDraw, ImageFont


# ---------------------------------------------------------------------------
# 1. Video Probing & Motion Curve Extraction
# ---------------------------------------------------------------------------

def _parse_rate(rate_str: str) -> float:
    if not rate_str or rate_str in ('0/0', 'N/A'):
        return 0.0
    if '/' in rate_str:
        num, den = rate_str.split('/', 1)
        try:
            d = float(den)
            return float(num) / d if d else 0.0
        except ValueError:
            return 0.0
    try:
        return float(rate_str)
    except ValueError:
        return 0.0


def probe_video(video_path: str | Path) -> dict[str, Any]:
    """Use ffprobe to read exact video width, height, fps, and duration."""
    vpath = Path(video_path)
    if not vpath.exists():
        raise FileNotFoundError(f'Video not found: {vpath}')
    cmd = [
        'ffprobe', '-v', 'error',
        '-select_streams', 'v:0',
        '-show_entries', 'stream=width,height,r_frame_rate,avg_frame_rate,duration,nb_frames',
        '-show_entries', 'format=duration',
        '-of', 'json',
        str(vpath),
    ]
    res = subprocess.run(cmd, capture_output=True, text=True, check=True)
    data = json.loads(res.stdout or '{}')
    streams = data.get('streams') or []
    st = streams[0] if streams else {}
    fmt = data.get('format') or {}

    width = int(st.get('width') or 0)
    height = int(st.get('height') or 0)
    fps = _parse_rate(st.get('avg_frame_rate', '')) or _parse_rate(st.get('r_frame_rate', '')) or 30.0
    dur = 0.0
    for cand in (st.get('duration'), fmt.get('duration')):
        if cand and cand != 'N/A':
            try:
                dur = float(cand)
                if dur > 0:
                    break
            except ValueError:
                pass
    if dur <= 0 and st.get('nb_frames') and fps > 0:
        try:
            dur = float(st['nb_frames']) / fps
        except ValueError:
            pass
    return {
        'width': width,
        'height': height,
        'fps': round(fps, 4),
        'duration': round(dur, 4),
    }


def _smooth_3tap(values: list[float]) -> list[float]:
    n = len(values)
    if n <= 2:
        return list(values)
    out = [0.0] * n
    out[0] = 0.75 * values[0] + 0.25 * values[1]
    for i in range(1, n - 1):
        out[i] = 0.25 * values[i - 1] + 0.50 * values[i] + 0.25 * values[i + 1]
    out[-1] = 0.25 * values[-2] + 0.75 * values[-1]
    return out


def _motion_centroid(diff_img: Image.Image, w: int, h: int,
                     fallback: tuple[float, float]) -> tuple[float, float]:
    # Suppress minor codec grain (< 8 gray levels) when locating the moving subject
    clean = diff_img.point(lambda v: v if v >= 8 else 0)
    raw = clean.tobytes()
    total = sum(raw)
    if total == 0:
        raw = diff_img.tobytes()
        total = sum(raw)
    if total == 0:
        return fallback

    y_acc = 0
    for y in range(h):
        y_acc += y * sum(raw[y * w:(y + 1) * w])
    x_acc = 0
    for x in range(w):
        x_acc += x * sum(raw[x::w])

    cx = (x_acc / total) / max(1, w - 1)
    cy = (y_acc / total) / max(1, h - 1)
    return (max(0.0, min(1.0, cx)), max(0.0, min(1.0, cy)))


def _resolve_scaled_height(src_w: int, src_h: int, width: int, raw_len: int) -> int:
    if src_w > 0 and src_h > 0:
        est = max(2, int(round((src_h * width / src_w) / 2.0)) * 2)
    else:
        est = max(2, int(round((width * 9 / 16) / 2.0)) * 2)
    if raw_len > 0 and raw_len % (width * est) == 0:
        return est
    for delta in (-2, 2, -4, 4):
        cand = est + delta
        if cand >= 2 and raw_len > 0 and raw_len % (width * cand) == 0:
            return cand
    return est


def extract_motion_curve(video_path: str | Path, fps: float = 15.0, start: float = 0.0,
                         end: float | None = None, width: int = 160) -> dict[str, Any]:
    """Pipe raw grayscale frames from ffmpeg and compute motion energy + centroid curves."""
    vpath = Path(video_path)
    info = probe_video(vpath)
    start = max(0.0, float(start))
    if end is not None:
        end = float(end)
        if end <= start:
            raise ValueError(f'--end ({end}) must be greater than --start ({start})')

    cmd = ['ffmpeg', '-v', 'error']
    if start > 0.0:
        cmd += ['-ss', f'{start:.6f}']
    cmd += ['-i', str(vpath)]
    if end is not None:
        cmd += ['-t', f'{end - start:.6f}']
    cmd += ['-vf', f'fps={fps},scale={width}:-2,format=gray', '-f', 'rawvideo', '-']

    res = subprocess.run(cmd, capture_output=True, check=True)
    raw = res.stdout
    out_h = _resolve_scaled_height(info['width'], info['height'], width, len(raw))
    frame_bytes = width * out_h
    n_frames = len(raw) // frame_bytes if frame_bytes > 0 else 0

    times: list[float] = []
    energy: list[float] = []
    cx: list[float] = []
    cy: list[float] = []

    prev_img: Image.Image | None = None
    last_centroid = (0.5, 0.5)

    for k in range(n_frames):
        buf = raw[k * frame_bytes:(k + 1) * frame_bytes]
        cur_img = Image.frombytes('L', (width, out_h), buf)
        times.append(start + k / float(fps))
        if prev_img is None:
            energy.append(0.0)
            cx.append(0.5)
            cy.append(0.5)
        else:
            diff_img = ImageChops.difference(cur_img, prev_img)
            diff_bytes = diff_img.tobytes()
            mean_abs = sum(diff_bytes) / frame_bytes
            e_val = min(100.0, (mean_abs / 255.0) * 100.0)
            energy.append(e_val)
            last_centroid = _motion_centroid(diff_img, width, out_h, last_centroid)
            cx.append(last_centroid[0])
            cy.append(last_centroid[1])
        prev_img = cur_img

    if n_frames >= 2:
        cx[0], cy[0] = cx[1], cy[1]

    smooth_energy = _smooth_3tap(energy)
    actual_end = times[-1] if times else start

    return {
        'video': str(vpath),
        'probe': info,
        'fps': float(fps),
        'start': round(start, 4),
        'end': round(actual_end, 4),
        'frame_width': width,
        'frame_height': out_h,
        'num_frames': n_frames,
        'times': [round(t, 4) for t in times],
        'energy': [round(e, 4) for e in energy],
        'smooth_energy': [round(e, 4) for e in smooth_energy],
        'cx': [round(v, 4) for v in cx],
        'cy': [round(v, 4) for v in cy],
    }


# ---------------------------------------------------------------------------
# 2. Event & Repeating-Cycle Detection
# ---------------------------------------------------------------------------

def _percentile(sorted_vals: list[float], p: float) -> float:
    if not sorted_vals:
        return 0.0
    pos = (len(sorted_vals) - 1) * max(0.0, min(1.0, p))
    lo = int(math.floor(pos))
    hi = min(len(sorted_vals) - 1, lo + 1)
    frac = pos - lo
    return sorted_vals[lo] * (1.0 - frac) + sorted_vals[hi] * frac


def _pearson_autocorr(seg: list[float], lag: int) -> float:
    n = len(seg) - lag
    if n < 3:
        return 0.0
    a = seg[:n]
    b = seg[lag:]
    ma = sum(a) / n
    mb = sum(b) / n
    num = 0.0
    da = 0.0
    db = 0.0
    for x, y in zip(a, b):
        xa = x - ma
        yb = y - mb
        num += xa * yb
        da += xa * xa
        db += yb * yb
    denom = math.sqrt(da * db)
    if denom <= 1e-12:
        return 0.0
    return num / denom


def _find_suggested_cycle(times: list[float], smooth_energy: list[float], dt: float,
                          low_thresh: float, min_cycle: float, max_cycle: float) -> dict[str, Any] | None:
    n = len(smooth_energy)
    if n < 6 or dt <= 0:
        return None

    # Trim dead stillness at the very start/end so autocorrelation measures the active gait cleanly
    active_idxs = [i for i, e in enumerate(smooth_energy) if e > low_thresh]
    if len(active_idxs) >= 4:
        a0 = max(0, active_idxs[0] - 1)
        a1 = min(n - 1, active_idxs[-1] + 1)
    else:
        a0, a1 = 0, n - 1

    seg = smooth_energy[a0:a1 + 1]
    seg_times = times[a0:a1 + 1]

    lag_min = max(2, int(round(min_cycle / dt)))
    lag_max = min(len(seg) - 3, int(round(max_cycle / dt)))
    if lag_max < lag_min:
        # Fall back to full sequence if active trim was too tight
        seg = smooth_energy
        seg_times = times
        lag_max = min(len(seg) - 3, int(round(max_cycle / dt)))
    if lag_max < lag_min:
        return None

    corrs: dict[int, float] = {k: _pearson_autocorr(seg, k) for k in range(lag_min, lag_max + 1)}

    # Collect local correlation maxima
    local_peaks: list[tuple[int, float]] = []
    for k in range(lag_min, lag_max + 1):
        val = corrs[k]
        left = corrs.get(k - 1, -1.0)
        right = corrs.get(k + 1, -1.0)
        if val >= left and val >= right and val > 0.05:
            local_peaks.append((k, val))

    if local_peaks:
        best_k, best_r = max(local_peaks, key=lambda kv: kv[1])
        # Fundamental-period preference: avoid locking onto 2T or 3T harmonics when T is nearly as strong
        for mult in (4, 3, 2):
            target = best_k / float(mult)
            if target < lag_min:
                continue
            near = [
                (k, r) for k, r in local_peaks
                if abs(k - target) <= max(1.5, 0.14 * target) and r >= 0.78 * best_r
            ]
            if near:
                best_k, best_r = max(near, key=lambda kv: kv[1])
                break
    else:
        best_k, best_r = max(corrs.items(), key=lambda kv: kv[1])

    # Parabolic sub-frame refinement around best_k
    refined_k = float(best_k)
    if (best_k - 1) in corrs and (best_k + 1) in corrs:
        y1, y2, y3 = corrs[best_k - 1], corrs[best_k], corrs[best_k + 1]
        denom = (y1 - 2.0 * y2 + y3)
        if abs(denom) > 1e-9:
            delta = 0.5 * (y1 - y3) / denom
            if abs(delta) <= 0.5:
                refined_k = best_k + delta

    period = max(min_cycle, min(max_cycle, refined_k * dt))
    win_len = max(2, int(round(period / dt)))
    if win_len >= len(seg):
        t0 = seg_times[0]
        return {
            'start': round(t0, 3),
            'end': round(min(times[-1], t0 + period), 3),
            'period': round(period, 3),
            'confidence': round(max(0.0, min(1.0, best_r)), 3),
        }

    # Pick the highest-energy clean window [t0, t0 + period] inside the active segment
    best_win_i = 0
    best_score = -1.0
    max_e = max(seg) or 1.0
    for i in range(0, len(seg) - win_len + 1):
        window = seg[i:i + win_len]
        mean_e = sum(window) / win_len
        # Slight bonus for starting near a natural seam (low-energy beat) for smoother loop playback
        seam_bonus = 0.08 * max_e * (1.0 - min(1.0, window[0] / max_e))
        score = mean_e + seam_bonus
        if score > best_score:
            best_score = score
            best_win_i = i

    t0 = seg_times[best_win_i]
    t1 = min(times[-1], t0 + period)
    return {
        'start': round(t0, 3),
        'end': round(t1, 3),
        'period': round(period, 3),
        'confidence': round(max(0.0, min(1.0, best_r)), 3),
    }


def detect_events(times: list[float], smooth_energy: list[float],
                  min_cycle: float = 0.25, max_cycle: float = 2.5) -> dict[str, Any]:
    """Detect stillness pauses, action bursts, local peaks, and strongest repeating cycle."""
    n = len(smooth_energy)
    if n == 0 or len(times) != n:
        return {
            'low_thresh': 0.0,
            'high_thresh': 0.0,
            'pauses': [],
            'bursts': [],
            'peaks': [],
            'suggested_cycle': None,
        }

    dts = [times[i + 1] - times[i] for i in range(n - 1) if times[i + 1] > times[i]]
    dt = sorted(dts)[len(dts) // 2] if dts else (1.0 / 15.0)

    s_vals = sorted(smooth_energy)
    e_min = s_vals[0]
    e_max = s_vals[-1]
    e_med = _percentile(s_vals, 0.50)

    if e_max < 1e-4:
        dur = max(0.0, (times[-1] - times[0]) + dt)
        return {
            'low_thresh': 0.05,
            'high_thresh': 0.15,
            'pauses': [{'start': round(times[0], 3), 'end': round(times[-1], 3),
                        'duration': round(dur, 3), 'mean_energy': 0.0}] if dur >= 0.20 else [],
            'bursts': [],
            'peaks': [],
            'suggested_cycle': None,
        }

    low_thresh = min(0.15, 0.08 * e_max) + e_min + 0.10 * (e_max - e_min)
    raw_high = max(low_thresh * 1.5, e_med + 0.30 * (e_max - e_med), e_min + 0.35 * (e_max - e_min))
    high_thresh = min(e_min + 0.58 * (e_max - e_min), raw_high)
    if high_thresh <= low_thresh:
        high_thresh = min(e_max * 0.85, low_thresh + 0.20 * (e_max - e_min))

    # 1. Pauses: contiguous spans <= low_thresh for >= 0.20s
    pauses: list[dict[str, Any]] = []
    i = 0
    while i < n:
        if smooth_energy[i] <= low_thresh:
            j = i
            while j + 1 < n and smooth_energy[j + 1] <= low_thresh:
                j += 1
            t0 = times[i]
            t1 = times[j + 1] if (j + 1) < n else (times[j] + dt)
            dur = t1 - t0
            if dur >= 0.20 - 1e-6:
                mean_e = sum(smooth_energy[i:j + 1]) / (j - i + 1)
                pauses.append({
                    'start': round(t0, 3),
                    'end': round(min(times[-1] + dt, t1), 3),
                    'duration': round(dur, 3),
                    'mean_energy': round(mean_e, 4),
                })
            i = j + 1
        else:
            i += 1

    # 2. Bursts: contiguous spans >= high_thresh
    bursts: list[dict[str, Any]] = []
    i = 0
    while i < n:
        if smooth_energy[i] >= high_thresh:
            j = i
            while j + 1 < n and smooth_energy[j + 1] >= high_thresh:
                j += 1
            pk_idx = max(range(i, j + 1), key=lambda k: smooth_energy[k])
            t0 = times[i]
            t1 = times[j]
            bursts.append({
                'start': round(t0, 3),
                'end': round(t1, 3),
                'duration': round(max(dt, t1 - t0), 3),
                'peak_t': round(times[pk_idx], 3),
                'peak_val': round(smooth_energy[pk_idx], 4),
            })
            i = j + 1
        else:
            i += 1

    # 3. Peaks: local maxima >= high_thresh, non-max suppressed by >= 0.20s
    raw_peaks: list[tuple[int, float]] = []
    for k in range(1, n - 1):
        val = smooth_energy[k]
        if val >= high_thresh and val >= smooth_energy[k - 1] and val >= smooth_energy[k + 1]:
            if val > smooth_energy[k - 1] or val > smooth_energy[k + 1]:
                raw_peaks.append((k, val))
    if n >= 2 and smooth_energy[-1] >= high_thresh and smooth_energy[-1] > smooth_energy[-2]:
        raw_peaks.append((n - 1, smooth_energy[-1]))

    raw_peaks.sort(key=lambda kv: kv[1], reverse=True)
    kept: list[tuple[int, float]] = []
    for idx, val in raw_peaks:
        t_cand = times[idx]
        if all(abs(t_cand - times[other_idx]) >= 0.20 - 1e-6 for other_idx, _ in kept):
            kept.append((idx, val))
        if len(kept) >= 24:
            break
    kept.sort(key=lambda kv: kv[0])
    peaks = [
        {'t': round(times[idx], 3), 'val': round(val, 4), 'frame_idx': idx}
        for idx, val in kept
    ]

    # 4. Repeating gait/motion cycle via autocorrelation
    suggested_cycle = _find_suggested_cycle(
        times, smooth_energy, dt, low_thresh, min_cycle=min_cycle, max_cycle=max_cycle
    )

    return {
        'low_thresh': round(low_thresh, 4),
        'high_thresh': round(high_thresh, 4),
        'pauses': pauses,
        'bursts': bursts,
        'peaks': peaks,
        'suggested_cycle': suggested_cycle,
    }


# ---------------------------------------------------------------------------
# 3. Storyboard & Motion-Energy Timeline Renderer
# ---------------------------------------------------------------------------

def _load_font(size: int) -> ImageFont.ImageFont:
    for path in (
        'C:/Windows/Fonts/segoeui.ttf',
        'C:/Windows/Fonts/arial.ttf',
        '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',
    ):
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, size)
            except OSError:
                pass
    return ImageFont.load_default()


def _pick_storyboard_frames(analysis: dict[str, Any], num_frames: int) -> list[dict[str, Any]]:
    times = analysis.get('times') or []
    smooth = analysis.get('smooth_energy') or []
    if not times:
        return []
    t_start, t_end = times[0], times[-1]
    peaks = list(analysis.get('peaks') or [])
    peaks_by_height = sorted(peaks, key=lambda p: p['val'], reverse=True)

    max_peaks = min(len(peaks_by_height), max(1, num_frames // 2))
    chosen: list[dict[str, Any]] = []
    for p in peaks_by_height[:max_peaks]:
        chosen.append({'t': float(p['t']), 'is_peak': True, 'energy': float(p['val'])})

    # Add evenly spaced overview frames to cover the full clip without crowding peaks
    needed = max(0, num_frames - len(chosen))
    if needed > 0:
        span = max(0.01, t_end - t_start)
        min_gap = max(0.08, span / (num_frames * 2.4))
        grid_count = max(num_frames, needed * 2)
        for i in range(grid_count):
            if len(chosen) >= num_frames:
                break
            frac = i / max(1, grid_count - 1)
            t_cand = t_start + frac * span
            if all(abs(t_cand - c['t']) >= min_gap for c in chosen):
                # Nearest energy sample
                nearest = min(range(len(times)), key=lambda k: abs(times[k] - t_cand))
                chosen.append({
                    't': float(times[nearest]),
                    'is_peak': False,
                    'energy': float(smooth[nearest]),
                })

    # If still short (very short clip), fill evenly from times
    if len(chosen) < min(num_frames, len(times)):
        step = max(1, len(times) // num_frames)
        for idx in range(0, len(times), step):
            if len(chosen) >= num_frames:
                break
            t_val = float(times[idx])
            if all(abs(t_val - c['t']) >= 0.02 for c in chosen):
                chosen.append({'t': t_val, 'is_peak': False, 'energy': float(smooth[idx])})

    chosen.sort(key=lambda c: c['t'])
    return chosen[:num_frames]


def _extract_frame_image(video_path: Path, t_sec: float, duration: float) -> Image.Image:
    safe_t = max(0.0, min(t_sec, max(0.0, duration - 0.04))) if duration > 0.08 else max(0.0, t_sec)
    cmd = [
        'ffmpeg', '-v', 'error',
        '-ss', f'{safe_t:.4f}',
        '-i', str(video_path),
        '-frames:v', '1',
        '-f', 'image2pipe',
        '-vcodec', 'png',
        '-',
    ]
    res = subprocess.run(cmd, capture_output=True)
    if res.returncode == 0 and res.stdout:
        try:
            with Image.open(io.BytesIO(res.stdout)) as im:
                return im.convert('RGB')
        except Exception:
            pass
    return Image.new('RGB', (320, 180), (36, 38, 46))


def _fit_letterbox(im: Image.Image, target: tuple[int, int], bg: tuple[int, int, int] = (14, 16, 22)) -> Image.Image:
    tw, th = target
    iw, ih = im.size
    if iw <= 0 or ih <= 0:
        return Image.new('RGB', (tw, th), bg)
    scale = min(tw / iw, th / ih)
    nw = max(1, int(round(iw * scale)))
    nh = max(1, int(round(ih * scale)))
    resized = im.resize((nw, nh), Image.Resampling.LANCZOS)
    canvas = Image.new('RGB', (tw, th), bg)
    canvas.paste(resized, ((tw - nw) // 2, (th - nh) // 2))
    return canvas


def _draw_timeline_chart(canvas: Image.Image, box: tuple[int, int, int, int],
                         analysis: dict[str, Any], sampled_times: list[float]) -> None:
    draw = ImageDraw.Draw(canvas)
    x0, y0, x1, y1 = box
    font = _load_font(13)
    small_font = _load_font(11)

    # Chart background & frame
    draw.rectangle([x0, y0, x1, y1], fill=(20, 24, 31), outline=(56, 65, 82), width=1)

    times = analysis.get('times') or []
    smooth = analysis.get('smooth_energy') or []
    if len(times) < 2:
        draw.text((x0 + 16, y0 + 20), 'Insufficient frames for motion chart', fill=(180, 190, 205), font=font)
        return

    px0, py0 = x0 + 58, y0 + 44
    px1, py1 = x1 - 24, y1 - 34
    pw = max(1, px1 - px0)
    ph = max(1, py1 - py0)

    t_min, t_max = times[0], max(times[-1], times[0] + 0.01)
    e_max = max(max(smooth), analysis.get('high_thresh', 0.0), 0.1) * 1.22

    def tx(t: float) -> int:
        return int(round(px0 + ((t - t_min) / (t_max - t_min)) * pw))

    def ey(val: float) -> int:
        return int(round(py1 - (max(0.0, min(e_max, val)) / e_max) * ph))

    # Header & legend inside chart panel
    draw.text((x0 + 14, y0 + 8), 'Motion-Energy Timeline', fill=(232, 238, 248), font=font)
    legend = [
        ('Energy', (56, 189, 248)),
        ('Burst', (245, 158, 11)),
        ('Cycle', (52, 211, 153)),
        ('Pause', (110, 122, 145)),
        ('Peak', (239, 68, 68)),
    ]
    lx = x1 - 375
    for label, col in legend:
        draw.rectangle([lx, y0 + 11, lx + 11, y0 + 22], fill=col)
        draw.text((lx + 15, y0 + 8), label, fill=(200, 210, 224), font=small_font)
        lx += 72

    # Plot interior background
    draw.rectangle([px0, py0, px1, py1], fill=(15, 18, 24))

    # Shaded gray bands for pauses
    for p in analysis.get('pauses') or []:
        bx0 = max(px0, tx(p['start']))
        bx1 = min(px1, tx(p['end']))
        if bx1 > bx0:
            draw.rectangle([bx0, py0, bx1, py1], fill=(42, 48, 60))

    # Shaded green band for suggested_cycle
    cyc = analysis.get('suggested_cycle')
    if cyc:
        cx0 = max(px0, tx(cyc['start']))
        cx1 = min(px1, tx(cyc['end']))
        if cx1 > cx0:
            draw.rectangle([cx0, py0, cx1, py1], fill=(24, 66, 52))
            draw.line([cx0, py0, cx0, py1], fill=(52, 211, 153), width=2)
            draw.line([cx1, py0, cx1, py1], fill=(52, 211, 153), width=2)
            cyc_lbl = f'CYCLE {cyc["period"]:.2f}s (conf {cyc["confidence"]:.2f})'
            lbl_x = min(px1 - 155, max(px0, cx0))
            draw.text((lbl_x, py0 - 15), cyc_lbl, fill=(134, 239, 172), font=small_font)

    # Horizontal gridlines & y-axis labels
    for frac in (0.0, 0.25, 0.5, 0.75, 1.0):
        val = e_max * frac
        yy = ey(val)
        draw.line([px0, yy, px1, yy], fill=(34, 40, 52), width=1)
        draw.text((x0 + 10, yy - 6), f'{val:4.1f}', fill=(140, 152, 172), font=small_font)

    # Low & high threshold guide lines
    low_t = float(analysis.get('low_thresh', 0.0))
    high_t = float(analysis.get('high_thresh', 0.0))
    if low_t > 0:
        yl = ey(low_t)
        for dx in range(px0, px1, 10):
            draw.line([dx, yl, min(px1, dx + 5), yl], fill=(110, 120, 140), width=1)
    if high_t > 0:
        yh = ey(high_t)
        for dx in range(px0, px1, 10):
            draw.line([dx, yh, min(px1, dx + 5), yh], fill=(180, 125, 45), width=1)

    # Red vertical ticks for detected peaks
    for pk in analysis.get('peaks') or []:
        px = tx(pk['t'])
        py = ey(pk['val'])
        draw.line([px, py, px, py1], fill=(165, 42, 48), width=1)

    # Smoothed motion-energy curve (blue below high_thresh, amber above)
    pts = [(tx(t), ey(e), e) for t, e in zip(times, smooth)]
    for i in range(len(pts) - 1):
        ax, ay, ae = pts[i]
        bx, by, be = pts[i + 1]
        col = (245, 158, 11) if max(ae, be) >= high_t else (56, 189, 248)
        draw.line([ax, ay, bx, by], fill=col, width=3)

    # Peak markers & labels
    last_lbl_x = -999
    for pk in analysis.get('peaks') or []:
        px = tx(pk['t'])
        py = ey(pk['val'])
        draw.ellipse([px - 4, py - 4, px + 4, py + 4], fill=(239, 68, 68), outline=(255, 220, 220))
        if px - last_lbl_x >= 44:
            draw.text((max(px0, px - 14), max(py0 + 2, py - 18)), f'{pk["t"]:.2f}s',
                      fill=(252, 165, 165), font=small_font)
            last_lbl_x = px

    # Time axis ticks
    span = t_max - t_min
    step_s = 0.25 if span <= 2.5 else (0.5 if span <= 6.0 else (1.0 if span <= 15.0 else 2.0))
    t_tick = math.ceil(t_min / step_s) * step_s
    while t_tick <= t_max + 1e-6:
        xx = tx(t_tick)
        draw.line([xx, py1, xx, py1 + 5], fill=(140, 152, 172), width=1)
        draw.text((xx - 12, py1 + 8), f'{t_tick:.2f}s' if step_s < 0.5 else f'{t_tick:.1f}s',
                  fill=(165, 178, 198), font=small_font)
        t_tick += step_s

    # Sampled storyboard frame markers along bottom border
    for st in sampled_times:
        xx = tx(st)
        draw.polygon([(xx, py1), (xx - 3, py1 + 5), (xx + 3, py1 + 5)], fill=(235, 240, 250))

    draw.rectangle([px0, py0, px1, py1], outline=(72, 82, 100), width=1)


def render_storyboard(video_path: str | Path, analysis: dict[str, Any], out_png: str | Path,
                      num_frames: int = 12, cols: int = 4, cell: tuple[int, int] = (360, 220)) -> Path:
    """Render smart-sampled frames + motion-energy timeline chart into one storyboard PNG."""
    vpath = Path(video_path)
    selected = _pick_storyboard_frames(analysis, num_frames=max(1, num_frames))
    if not selected:
        raise ValueError('No frames available to render storyboard')

    cols = max(1, min(cols, len(selected)))
    rows = (len(selected) + cols - 1) // cols
    cw, ch = cell
    pad = 14
    header_h = 56
    chart_h = 225

    total_w = pad + cols * (cw + pad)
    grid_h = rows * (ch + pad)
    total_h = header_h + pad + grid_h + chart_h + pad

    canvas = Image.new('RGB', (total_w, total_h), (18, 21, 27))
    draw = ImageDraw.Draw(canvas)
    title_font = _load_font(20)
    sub_font = _load_font(13)
    badge_font = _load_font(12)

    # Header bar
    draw.rectangle([0, 0, total_w, header_h], fill=(26, 31, 40))
    draw.line([0, header_h - 1, total_w, header_h - 1], fill=(56, 65, 82), width=1)
    cyc = analysis.get('suggested_cycle')
    cyc_str = (
        f'Cycle: {cyc["period"]:.2f}s [{cyc["start"]:.2f}s-{cyc["end"]:.2f}s] (conf {cyc["confidence"]:.2f})'
        if cyc else 'Cycle: none'
    )
    dur = float((analysis.get('probe') or {}).get('duration') or analysis.get('end') or 0.0)
    draw.text((pad, 8), f'Motion Storyboard: {vpath.name}', fill=(240, 244, 250), font=title_font)
    summary = (
        f'Dur {dur:.2f}s | Analysis {analysis.get("fps", 15):.0f} fps | '
        f'{len(analysis.get("peaks") or [])} peaks | {len(analysis.get("pauses") or [])} pauses | {cyc_str}'
    )
    draw.text((pad, 34), summary, fill=(172, 186, 208), font=sub_font)

    # Render frames
    for idx, item in enumerate(selected):
        r, c = divmod(idx, cols)
        x0 = pad + c * (cw + pad)
        y0 = header_h + pad + r * (ch + pad)

        raw_frame = _extract_frame_image(vpath, item['t'], dur)
        tile = _fit_letterbox(raw_frame, (cw, ch))
        canvas.paste(tile, (x0, y0))

        # Bottom label strip inside cell
        bar_y = y0 + ch - 26
        draw.rectangle([x0, bar_y, x0 + cw, y0 + ch], fill=(14, 17, 23))
        label = f'#{idx + 1}  {item["t"]:.2f}s   E:{item["energy"]:.2f}'
        draw.text((x0 + 8, bar_y + 5), label, fill=(228, 234, 244), font=sub_font)

        # Badges
        in_cycle = bool(cyc and cyc['start'] - 1e-4 <= item['t'] <= cyc['end'] + 1e-4)
        if in_cycle:
            draw.rectangle([x0 + 8, y0 + 8, x0 + 62, y0 + 26], fill=(16, 115, 82))
            draw.text((x0 + 15, y0 + 10), 'CYCLE', fill=(236, 253, 245), font=badge_font)

        if item['is_peak']:
            draw.rectangle([x0 + cw - 58, y0 + 8, x0 + cw - 8, y0 + 26], fill=(220, 38, 38))
            draw.text((x0 + cw - 50, y0 + 10), 'PEAK', fill=(255, 245, 245), font=badge_font)
            draw.rectangle([x0, y0, x0 + cw - 1, y0 + ch - 1], outline=(239, 68, 68), width=3)
        else:
            border_col = (52, 211, 153) if in_cycle else (58, 67, 82)
            draw.rectangle([x0, y0, x0 + cw - 1, y0 + ch - 1], outline=border_col, width=2)

    # Bottom Motion-Energy Timeline Chart
    chart_y0 = header_h + pad + grid_h
    _draw_timeline_chart(
        canvas,
        (pad, chart_y0, total_w - pad, chart_y0 + chart_h),
        analysis,
        [item['t'] for item in selected],
    )

    out_path = Path(out_png)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(out_path, format='PNG')
    return out_path


# ---------------------------------------------------------------------------
# 4. High-level Orchestrator & Self-Test
# ---------------------------------------------------------------------------

def analyze_video(video_path: str | Path, out_dir: str | Path | None = None,
                  fps: float = 15.0, start: float = 0.0, end: float | None = None,
                  num_frames: int = 12, min_cycle: float = 0.25, max_cycle: float = 2.5,
                  width: int = 160, cols: int = 4, cell: tuple[int, int] = (360, 220)) -> dict[str, Any]:
    """Run full motion curve extraction, event/cycle detection, storyboard PNG, and analysis.json."""
    vpath = Path(video_path).resolve()
    target_dir = Path(out_dir) if out_dir is not None else vpath.parent
    target_dir.mkdir(parents=True, exist_ok=True)

    curve = extract_motion_curve(vpath, fps=fps, start=start, end=end, width=width)
    events = detect_events(
        curve['times'],
        curve['smooth_energy'],
        min_cycle=min_cycle,
        max_cycle=max_cycle,
    )

    analysis: dict[str, Any] = {**curve, **events}
    cyc = events.get('suggested_cycle')
    if cyc:
        analysis['clip_look_cmd'] = (
            f'python tools/clip_look.py video <animal>:<clip> '
            f'--ref "{vpath}" --cycle {cyc["start"]:.2f},{cyc["end"]:.2f}'
        )
    else:
        analysis['clip_look_cmd'] = f'python tools/clip_look.py video <animal>:<clip> --ref "{vpath}"'

    storyboard_path = render_storyboard(
        vpath,
        analysis,
        target_dir / 'ref_storyboard.png',
        num_frames=num_frames,
        cols=cols,
        cell=cell,
    )
    analysis['storyboard'] = str(storyboard_path)

    analysis_json = target_dir / 'analysis.json'
    analysis_json.write_text(json.dumps(analysis, indent=2), encoding='utf-8')
    analysis['analysis_json'] = str(analysis_json)
    return analysis


def _generate_synthetic_test_video(out_mp4: Path, duration: float = 4.0, fps: int = 30,
                                   size: tuple[int, int] = (320, 180)) -> Path:
    """Generate a 4.0s test video: 0.5s pause + 4 repeating 0.60s motion pulses + rest."""
    w, h = size
    n_frames = int(round(duration * fps))
    raw_chunks: list[bytes] = []
    for k in range(n_frames):
        t = k / float(fps)
        im = Image.new('RGB', (w, h), (26, 30, 38))
        draw = ImageDraw.Draw(im)
        # 0.5s stillness pause, then 4 repeating 0.60s pulses (0.50s .. 2.90s), then stillness
        bx = 44
        by = 62
        if 0.50 <= t < 2.90:
            u = (t - 0.50) % 0.60
            if u < 0.24:
                # Crisp lunge surge & snap back inside each 0.60s cycle
                bx = int(round(44 + 190 * math.sin(math.pi * u / 0.24)))
                by = int(round(62 - 20 * math.sin(math.pi * u / 0.24)))
        draw.rectangle([bx, by, bx + 54, by + 54], fill=(242, 224, 152), outline=(255, 255, 255), width=2)
        raw_chunks.append(im.tobytes())

    cmd = [
        'ffmpeg', '-v', 'error', '-y',
        '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{w}x{h}', '-r', str(fps),
        '-i', '-',
        '-c:v', 'libx264', '-preset', 'ultrafast', '-crf', '18', '-pix_fmt', 'yuv420p',
        str(out_mp4),
    ]
    subprocess.run(cmd, input=b''.join(raw_chunks), check=True)
    return out_mp4


def _self_test() -> int:
    """Offline self-test generating a synthetic 4s video and validating pauses, peaks, cycle, and outputs."""
    with tempfile.TemporaryDirectory(prefix='ref_analyze_test_') as td:
        tmp = Path(td)
        vid = _generate_synthetic_test_video(tmp / 'synthetic_gait.mp4')
        assert vid.exists() and vid.stat().st_size > 1000, 'Synthetic test video failed to encode'

        out_dir = tmp / 'out'
        res = analyze_video(
            vid,
            out_dir=out_dir,
            fps=15.0,
            start=0.0,
            end=None,
            num_frames=12,
            min_cycle=0.25,
            max_cycle=2.5,
        )

        # 1. Pause detected near [0.0, 0.5]
        pauses = res['pauses']
        has_initial_pause = any(p['start'] <= 0.12 and 0.35 <= p['end'] <= 0.70 for p in pauses)
        assert has_initial_pause, f'Expected initial pause near [0.0, 0.5], got pauses={pauses}'

        # 2. Peaks detected cleanly (4 pulses)
        peaks = res['peaks']
        assert len(peaks) >= 4, f'Expected >= 4 motion peaks, got {peaks}'

        # 3. Repeating cycle matches 0.60s within 0.12s with strong confidence
        cyc = res['suggested_cycle']
        assert cyc is not None, 'Expected non-null suggested_cycle'
        assert abs(cyc['period'] - 0.60) <= 0.12, f'Expected period ~0.60s, got {cyc}'
        assert cyc['confidence'] >= 0.65, f'Expected strong cycle confidence >= 0.65, got {cyc}'

        # 4. Centroids within [0, 1]
        assert all(0.0 <= v <= 1.0 for v in res['cx'])
        assert all(0.0 <= v <= 1.0 for v in res['cy'])

        # 5. Storyboard PNG and analysis.json written and valid
        sb = Path(res['storyboard'])
        aj = Path(res['analysis_json'])
        assert sb.exists(), 'ref_storyboard.png missing'
        assert aj.exists(), 'analysis.json missing'
        with Image.open(sb) as im:
            assert im.width >= 1000 and im.height >= 600, f'Unexpected storyboard size: {im.size}'
        loaded = json.loads(aj.read_text(encoding='utf-8'))
        assert '--ref' in loaded['clip_look_cmd'] and '--cycle' in loaded['clip_look_cmd']

        print(
            'ref_analyze.py --self-test PASSED '
            f'(pauses={len(pauses)}, initial_pause={pauses[0]["start"]:.2f}-{pauses[0]["end"]:.2f}s, '
            f'peaks={len(peaks)}, period={cyc["period"]:.3f}s, conf={cyc["confidence"]:.3f}, '
            f'cycle={cyc["start"]:.2f}-{cyc["end"]:.2f}s)'
        )
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description='Analyze wildlife video motion timing, detect repeating cycles, and render a storyboard PNG.'
    )
    parser.add_argument('video', nargs='?', help='Path to input video (.mp4, .webm, .ogv, etc.)')
    parser.add_argument('--out', default=None, help='Output directory for ref_storyboard.png and analysis.json')
    parser.add_argument('--fps', type=float, default=15.0, help='Sampling fps for motion analysis (default: 15)')
    parser.add_argument('--start', type=float, default=0.0, help='Start timestamp in seconds (default: 0)')
    parser.add_argument('--end', type=float, default=None, help='End timestamp in seconds (default: full video)')
    parser.add_argument('--frames', type=int, default=12, help='Number of storyboard frames to extract (default: 12)')
    parser.add_argument('--min-cycle', type=float, default=0.25, help='Minimum repeating cycle period in seconds (default: 0.25)')
    parser.add_argument('--max-cycle', type=float, default=2.5, help='Maximum repeating cycle period in seconds (default: 2.5)')
    parser.add_argument('--self-test', action='store_true', help='Run offline synthetic-video self-test')

    args = parser.parse_args(argv)
    if args.self_test:
        return _self_test()

    if not args.video:
        parser.error('Provide a video path, or use --self-test.')

    res = analyze_video(
        args.video,
        out_dir=args.out,
        fps=args.fps,
        start=args.start,
        end=args.end,
        num_frames=args.frames,
        min_cycle=args.min_cycle,
        max_cycle=args.max_cycle,
    )
    cyc = res.get('suggested_cycle')
    print(f'Analyzed:   {res["video"]} ({res["num_frames"]} frames @ {res["fps"]:.1f} fps)')
    print(f'Pauses:     {len(res["pauses"])}  |  Bursts: {len(res["bursts"])}  |  Peaks: {len(res["peaks"])}')
    if cyc:
        print(f'Cycle:      {cyc["start"]:.2f}s -> {cyc["end"]:.2f}s (period {cyc["period"]:.3f}s, conf {cyc["confidence"]:.2f})')
    else:
        print('Cycle:      none detected')
    print(f'Storyboard: {res["storyboard"]}')
    print(f'Analysis:   {res["analysis_json"]}')
    print(f'Clip-Look:  {res["clip_look_cmd"]}')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
