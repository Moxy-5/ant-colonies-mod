"""Wildlife reference fetcher & contact-board studio (zero API keys required for real wildlife).

Fetches high-resolution real wildlife photographs and video clips from iNaturalist,
Wikimedia Commons, Google Drive (via Antigravity's `gdrive` CLI), and optionally
Google Gemini Veo (only when GEMINI_API_KEY is set), then builds a labeled
contact-sheet PNG (`reference_board.png`) plus `sources.json`.

CLI:
    python tools/ref_fetch.py "<query or species>" --out <dir> [--photos 6] [--videos 2]
                              [--sources wikimedia,inat] [--board reference_board.png]
    python tools/ref_fetch.py --drive "<search query or file_id>" --out <dir>
    python tools/ref_fetch.py --veo "<motion prompt>" --out <dir>
    python tools/ref_fetch.py --self-test

Python API:
    fetch_inaturalist, fetch_wikimedia, fetch_drive, fetch_veo,
    make_reference_board, fetch_references.
"""
from __future__ import annotations

import argparse
import html
import json
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw, ImageFont, ImageOps

USER_AGENT_INAT = 'AntModReferenceStudio/1.0'
USER_AGENT_WIKI = 'AntModReferenceStudio/1.0 (Minecraft wildlife reference tool)'

MAX_VIDEO_BYTES = 60 * 1024 * 1024  # 60 MB
MIN_PHOTO_W = 500
MIN_PHOTO_H = 350

_EXCLUDED_TITLE_RE = re.compile(
    r'(?:^|[\s_\-./(,])('
    r'map|maps|distribution|range|diagram|flag|flags|'
    r'coat[\s_-]+of[\s_-]+arms|coat_of_arms|emblem|'
    r'logo|icon|icons|skull|skulls|skeleton|skeletons|'
    r'stamp|stamps|postage|cladogram|phylogeny'
    r')(?:$|[\s_\-./),])',
    re.IGNORECASE,
)

_PHOTO_MIMES = {'image/jpeg': '.jpg', 'image/png': '.png'}
_VIDEO_MIMES = {
    'video/webm': '.webm',
    'video/mp4': '.mp4',
    'application/ogg': '.ogv',
    'video/ogg': '.ogv',
}
_IMAGE_EXTS = {'.jpg', '.jpeg', '.png', '.webp', '.bmp'}
_DRIVE_FILE_URL_RE = re.compile(r'drive\.google\.com/(?:file/d/|open\?id=|uc\?(?:[^#]*&)?id=)([A-Za-z0-9_-]{10,})')
_DRIVE_FOLDER_URL_RE = re.compile(r'drive\.google\.com/drive/(?:u/\d+/)?folders/([A-Za-z0-9_-]{10,})')
_DRIVE_BARE_ID_RE = re.compile(r'^[A-Za-z0-9_-]{20,}$')


def _strip_html(text: str) -> str:
    if not text:
        return ''
    clean = re.sub(r'<[^>]+>', ' ', str(text))
    clean = html.unescape(clean)
    return re.sub(r'\s+', ' ', clean).strip()


def _is_excluded_title(title: str) -> bool:
    if not title:
        return False
    stem = re.sub(r'^File:', '', title, flags=re.IGNORECASE)
    stem = os.path.splitext(stem)[0]
    return bool(_EXCLUDED_TITLE_RE.search(stem))


def _safe_filename(name: str, default_ext: str = '.jpg', max_len: int = 72) -> str:
    base = re.sub(r'^File:', '', name or '', flags=re.IGNORECASE)
    stem, ext = os.path.splitext(base)
    stem = re.sub(r'[^A-Za-z0-9._-]+', '_', stem).strip('._-')
    if not stem:
        stem = 'ref'
    ext = ext.lower() if re.fullmatch(r'\.[A-Za-z0-9]{1,5}', ext or '') else default_ext
    if not ext:
        ext = default_ext
    return f'{stem[:max_len]}{ext}'


def _upgrade_inat_photo_url(url: str) -> str:
    if not url:
        return url
    upgraded = re.sub(r'/(square|small|medium)(\.[A-Za-z0-9]+(?:\?.*)?)$', r'/large\2', url)
    if upgraded == url and 'medium' in url and 'inaturalist' in url:
        upgraded = url.replace('medium', 'large', 1)
    return upgraded


def _http_get_json(url: str, user_agent: str = USER_AGENT_INAT, headers: dict[str, str] | None = None,
                   timeout: int = 20) -> dict[str, Any]:
    req_headers = {'User-Agent': user_agent, 'Accept': 'application/json'}
    if headers:
        req_headers.update(headers)
    req = urllib.request.Request(url, headers=req_headers)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode('utf-8', errors='replace'))


def _http_post_json(url: str, payload: dict[str, Any], user_agent: str = USER_AGENT_INAT,
                    headers: dict[str, str] | None = None, timeout: int = 30) -> dict[str, Any]:
    req_headers = {
        'User-Agent': user_agent,
        'Content-Type': 'application/json',
        'Accept': 'application/json',
    }
    if headers:
        req_headers.update(headers)
    data = json.dumps(payload).encode('utf-8')
    req = urllib.request.Request(url, data=data, headers=req_headers, method='POST')
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode('utf-8', errors='replace'))


def _download_file(url: str, dest_path: Path, user_agent: str = USER_AGENT_WIKI,
                   headers: dict[str, str] | None = None, timeout: int = 45,
                   max_bytes: int | None = None) -> Path:
    dest_path.parent.mkdir(parents=True, exist_ok=True)
    req_headers = {'User-Agent': user_agent}
    if headers:
        req_headers.update(headers)
    req = urllib.request.Request(url, headers=req_headers)
    total = 0
    tmp_path = dest_path.with_suffix(dest_path.suffix + '.part')
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp, open(tmp_path, 'wb') as fh:
            while True:
                chunk = resp.read(65536)
                if not chunk:
                    break
                total += len(chunk)
                if max_bytes is not None and total > max_bytes:
                    raise ValueError(f'Download exceeded max_bytes ({max_bytes}) for {url}')
                fh.write(chunk)
        tmp_path.replace(dest_path)
    except Exception:
        if tmp_path.exists():
            tmp_path.unlink(missing_ok=True)
        raise
    return dest_path


# ---------------------------------------------------------------------------
# 1. iNaturalist
# ---------------------------------------------------------------------------

def parse_inaturalist_taxa(payload: dict[str, Any], query: str = '') -> tuple[int | None, str, str]:
    """Extract (taxon_id, scientific_name, common_name) from an iNaturalist /v1/taxa JSON payload."""
    results = payload.get('results') or []
    if not results:
        return None, '', ''
    q_low = query.strip().lower()
    chosen = results[0]
    if q_low:
        for cand in results:
            sci = (cand.get('name') or '').lower()
            com = (cand.get('preferred_common_name') or '').lower()
            if q_low in (sci, com):
                chosen = cand
                break
    return (
        chosen.get('id'),
        chosen.get('name') or '',
        chosen.get('preferred_common_name') or '',
    )


def parse_inaturalist_observations(payload: dict[str, Any], species_name: str = '',
                                   common_name: str = '', limit: int = 6) -> list[dict[str, Any]]:
    """Extract clean large-photo records from an iNaturalist /v1/observations JSON payload."""
    items: list[dict[str, Any]] = []
    seen_urls: set[str] = set()
    for obs in payload.get('results') or []:
        if len(items) >= limit:
            break
        obs_id = obs.get('id')
        obs_url = obs.get('uri') or (f'https://www.inaturalist.org/observations/{obs_id}' if obs_id else '')
        taxon = obs.get('taxon') or {}
        sci = taxon.get('name') or species_name
        com = taxon.get('preferred_common_name') or common_name
        user = obs.get('user') or {}
        observer = user.get('name') or user.get('login') or ''
        photos = obs.get('photos') or []
        for photo in photos:
            raw_url = photo.get('url') or ''
            if not raw_url:
                continue
            large_url = _upgrade_inat_photo_url(raw_url)
            if large_url in seen_urls:
                continue
            dims = photo.get('original_dimensions') or {}
            w = int(dims.get('width') or 0)
            h = int(dims.get('height') or 0)
            if w and h and (w < MIN_PHOTO_W or h < MIN_PHOTO_H):
                continue
            seen_urls.add(large_url)
            ext = os.path.splitext(urllib.parse.urlparse(large_url).path)[1].lower()
            if ext not in ('.jpg', '.jpeg', '.png'):
                ext = '.jpg'
            label = com or sci or 'iNaturalist'
            items.append({
                'source': 'inaturalist',
                'kind': 'photo',
                'url': large_url,
                'title': f'{label} (iNat #{obs_id})' if obs_id else label,
                'species': sci,
                'common_name': com,
                'attribution': photo.get('attribution') or observer,
                'license': photo.get('license_code') or obs.get('license_code') or 'all-rights-reserved',
                'page_url': obs_url,
                'width': w,
                'height': h,
                'ext': ext,
            })
            break  # One best photo per observation for visual diversity
    return items


def fetch_inaturalist(query: str, limit: int = 6) -> list[dict[str, Any]]:
    """Fetch research-grade wildlife photo metadata from iNaturalist (no API key required)."""
    if limit <= 0:
        return []
    taxa_url = (
        'https://api.inaturalist.org/v1/taxa?'
        + urllib.parse.urlencode({'q': query, 'per_page': 3})
    )
    taxa_payload = _http_get_json(taxa_url, user_agent=USER_AGENT_INAT)
    taxon_id, sci_name, common_name = parse_inaturalist_taxa(taxa_payload, query=query)
    if taxon_id is None:
        return []
    obs_url = (
        'https://api.inaturalist.org/v1/observations?'
        + urllib.parse.urlencode({
            'taxon_id': taxon_id,
            'quality_grade': 'research',
            'photos': 'true',
            'per_page': max(limit * 2, 10),
            'order_by': 'votes',
        })
    )
    obs_payload = _http_get_json(obs_url, user_agent=USER_AGENT_INAT)
    return parse_inaturalist_observations(
        obs_payload, species_name=sci_name, common_name=common_name, limit=limit
    )


# ---------------------------------------------------------------------------
# 2. Wikimedia Commons
# ---------------------------------------------------------------------------

def _iter_wikimedia_pages(payload: dict[str, Any]) -> list[dict[str, Any]]:
    pages = (payload.get('query') or {}).get('pages') or {}
    if isinstance(pages, dict):
        page_list = list(pages.values())
    elif isinstance(pages, list):
        page_list = pages
    else:
        return []
    page_list.sort(key=lambda p: p.get('index', 10**9))
    return page_list


def _extract_extmeta(info: dict[str, Any]) -> tuple[str, str]:
    meta = info.get('extmetadata') or {}
    artist = _strip_html((meta.get('Artist') or {}).get('value', ''))
    lic = _strip_html((meta.get('LicenseShortName') or {}).get('value', ''))
    return artist, lic


def parse_wikimedia_photos(payload: dict[str, Any], limit: int = 6) -> list[dict[str, Any]]:
    """Filter Wikimedia Commons API response into clean wildlife photos."""
    items: list[dict[str, Any]] = []
    seen: set[str] = set()
    for page in _iter_wikimedia_pages(payload):
        if len(items) >= limit:
            break
        title = page.get('title') or ''
        if _is_excluded_title(title):
            continue
        infos = page.get('imageinfo') or []
        if not infos:
            continue
        info = infos[0]
        mime = (info.get('mime') or '').lower()
        if mime not in _PHOTO_MIMES:
            continue
        w = int(info.get('width') or 0)
        h = int(info.get('height') or 0)
        if w < MIN_PHOTO_W or h < MIN_PHOTO_H:
            continue
        url = info.get('url') or ''
        if not url or url in seen:
            continue
        seen.add(url)
        artist, lic = _extract_extmeta(info)
        items.append({
            'source': 'wikimedia',
            'kind': 'photo',
            'url': url,
            'title': re.sub(r'^File:', '', title, flags=re.IGNORECASE),
            'attribution': artist,
            'license': lic,
            'page_url': info.get('descriptionurl') or '',
            'mime': mime,
            'width': w,
            'height': h,
            'size': int(info.get('size') or 0),
            'ext': _PHOTO_MIMES[mime],
        })
    return items


def parse_wikimedia_videos(payload: dict[str, Any], limit: int = 2,
                           max_bytes: int = MAX_VIDEO_BYTES) -> list[dict[str, Any]]:
    """Filter Wikimedia Commons API response into real wildlife video clips <= max_bytes."""
    items: list[dict[str, Any]] = []
    seen: set[str] = set()
    for page in _iter_wikimedia_pages(payload):
        if len(items) >= limit:
            break
        title = page.get('title') or ''
        if _is_excluded_title(title):
            continue
        infos = page.get('imageinfo') or []
        if not infos:
            continue
        info = infos[0]
        mime = (info.get('mime') or '').lower()
        if mime not in _VIDEO_MIMES:
            continue
        size = int(info.get('size') or 0)
        if size <= 0 or size > max_bytes:
            continue
        url = info.get('url') or ''
        if not url or url in seen:
            continue
        seen.add(url)
        artist, lic = _extract_extmeta(info)
        items.append({
            'source': 'wikimedia',
            'kind': 'video',
            'url': url,
            'title': re.sub(r'^File:', '', title, flags=re.IGNORECASE),
            'attribution': artist,
            'license': lic,
            'page_url': info.get('descriptionurl') or '',
            'mime': mime,
            'width': int(info.get('width') or 0),
            'height': int(info.get('height') or 0),
            'size': size,
            'ext': _VIDEO_MIMES[mime],
        })
    return items


def _query_wikimedia(search_term: str, gsrlimit: int = 24) -> dict[str, Any]:
    url = (
        'https://commons.wikimedia.org/w/api.php?'
        + urllib.parse.urlencode({
            'action': 'query',
            'format': 'json',
            'generator': 'search',
            'gsrnamespace': '6',
            'gsrsearch': search_term,
            'gsrlimit': str(min(50, max(10, gsrlimit))),
            'prop': 'imageinfo',
            'iiprop': 'url|mime|size|extmetadata',
        })
    )
    return _http_get_json(url, user_agent=USER_AGENT_WIKI)


def fetch_wikimedia(query: str, photos: int = 6, videos: int = 2) -> tuple[list[dict[str, Any]], list[dict[str, Any]]]:
    """Fetch filtered wildlife photo and video metadata from Wikimedia Commons."""
    photo_items: list[dict[str, Any]] = []
    video_items: list[dict[str, Any]] = []
    if photos > 0:
        photo_payload = _query_wikimedia(query, gsrlimit=max(24, photos * 4))
        photo_items = parse_wikimedia_photos(photo_payload, limit=photos)
    if videos > 0:
        video_payload = _query_wikimedia(f'{query} filetype:video', gsrlimit=max(16, videos * 6))
        video_items = parse_wikimedia_videos(video_payload, limit=videos)
    return photo_items, video_items


# ---------------------------------------------------------------------------
# 3. Google Drive (via Antigravity's `gdrive` CLI)
# ---------------------------------------------------------------------------

def parse_drive_target(query_or_id: str) -> tuple[str, str]:
    """Classify a Drive input as ('file_id', id), ('folder_id', id), or ('query', text)."""
    raw = (query_or_id or '').strip()
    m = _DRIVE_FILE_URL_RE.search(raw)
    if m:
        return 'file_id', m.group(1)
    m = _DRIVE_FOLDER_URL_RE.search(raw)
    if m:
        return 'folder_id', m.group(1)
    if _DRIVE_BARE_ID_RE.fullmatch(raw):
        return 'file_id', raw
    return 'query', raw


def parse_drive_search_output(stdout: str) -> list[dict[str, str]]:
    """Parse `gdrive readonly search/ls --json` output into [{'id', 'name', 'mimeType'}]."""
    text = (stdout or '').strip()
    if not text:
        return []
    try:
        data = json.loads(text)
    except json.JSONDecodeError:
        # Fallback for tabular text lines: "<id>  <name>"
        rows: list[dict[str, str]] = []
        for line in text.splitlines():
            parts = line.strip().split(None, 1)
            if len(parts) == 2 and _DRIVE_BARE_ID_RE.fullmatch(parts[0]):
                rows.append({'id': parts[0], 'name': parts[1].strip(), 'mimeType': ''})
        return rows

    if isinstance(data, dict):
        if 'files' in data and isinstance(data['files'], list):
            records = data['files']
        elif 'id' in data:
            records = [data]
        else:
            records = []
    elif isinstance(data, list):
        records = data
    else:
        records = []

    out: list[dict[str, str]] = []
    for rec in records:
        if not isinstance(rec, dict):
            continue
        fid = rec.get('id') or rec.get('fileId') or ''
        name = rec.get('name') or rec.get('title') or fid
        mime = rec.get('mimeType') or rec.get('mime_type') or ''
        if fid:
            out.append({'id': str(fid), 'name': str(name), 'mimeType': str(mime)})
    return out


def _run_gdrive(args: list[str]) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        ['gdrive', *args],
        capture_output=True,
        text=True,
        check=True,
    )


def fetch_drive(query_or_id: str, out_dir: str | Path, max_files: int = 5) -> list[Path]:
    """Download reference file(s) from Google Drive using bare `gdrive readonly` commands."""
    out_path = Path(out_dir)
    out_path.mkdir(parents=True, exist_ok=True)
    kind, target = parse_drive_target(query_or_id)

    files_to_get: list[dict[str, str]] = []
    if kind == 'file_id':
        name = f'{target}.bin'
        try:
            info_res = _run_gdrive(['readonly', 'info', target, '--json'])
            parsed = parse_drive_search_output(info_res.stdout)
            if parsed and parsed[0].get('name'):
                name = parsed[0]['name']
        except Exception:
            pass
        files_to_get = [{'id': target, 'name': name, 'mimeType': ''}]
    elif kind == 'folder_id':
        res = _run_gdrive(['readonly', 'ls', target, '--max', str(max_files), '--json'])
        files_to_get = [
            f for f in parse_drive_search_output(res.stdout)
            if f.get('mimeType') != 'application/vnd.google-apps.folder'
        ][:max_files]
    else:
        res = _run_gdrive(['readonly', 'search', '--name-contains', target, '--max', str(max_files), '--json'])
        files_to_get = [
            f for f in parse_drive_search_output(res.stdout)
            if f.get('mimeType') != 'application/vnd.google-apps.folder'
        ][:max_files]

    downloaded: list[Path] = []
    for idx, item in enumerate(files_to_get, 1):
        fname = _safe_filename(item['name'], default_ext='.bin')
        dest = out_path / fname
        if dest.exists():
            dest = out_path / f'{dest.stem}_{idx}{dest.suffix}'
        _run_gdrive(['readonly', 'download', item['id'], '--out', str(dest)])
        downloaded.append(dest)
    return downloaded


# ---------------------------------------------------------------------------
# 4. Optional Gemini Veo Hook
# ---------------------------------------------------------------------------

def fetch_veo(prompt: str, out_dir: str | Path, seconds: int = 6,
              model: str = 'veo-2.0-generate-001', poll_interval: float = 5.0,
              max_wait: float = 300.0) -> Path | None:
    """Optionally generate a motion reference clip via Gemini Veo if GEMINI_API_KEY is set."""
    api_key = os.environ.get('GEMINI_API_KEY', '').strip()
    if not api_key:
        print(
            'Veo motion generation skipped: GEMINI_API_KEY environment variable is not set.\n'
            'Set it first (PowerShell: $env:GEMINI_API_KEY="your-key") and re-run --veo.',
            file=sys.stderr,
        )
        return None

    out_path = Path(out_dir)
    out_path.mkdir(parents=True, exist_ok=True)
    base = 'https://generativelanguage.googleapis.com/v1beta'
    endpoint = f'{base}/models/{model}:predictLongRunning'
    headers = {'x-goog-api-key': api_key}
    payload = {
        'instances': [{'prompt': prompt}],
        'parameters': {
            'aspectRatio': '16:9',
            'durationSeconds': int(seconds),
        },
    }
    op = _http_post_json(endpoint, payload, headers=headers)
    op_name = op.get('name')
    if not op_name:
        raise RuntimeError(f'Veo did not return an operation name: {op}')

    deadline = time.monotonic() + max_wait
    status = op
    while not status.get('done'):
        if time.monotonic() >= deadline:
            raise TimeoutError(f'Veo operation timed out after {max_wait:.0f}s: {op_name}')
        time.sleep(poll_interval)
        status = _http_get_json(f'{base}/{op_name}', headers=headers)

    if 'error' in status:
        raise RuntimeError(f'Veo generation failed: {status["error"]}')

    resp = status.get('response') or {}
    samples = (
        (resp.get('generateVideoResponse') or {}).get('generatedSamples')
        or resp.get('generatedVideos')
        or []
    )
    video_uri = ''
    if samples and isinstance(samples[0], dict):
        video_uri = ((samples[0].get('video') or {}).get('uri')) or ''
    if not video_uri:
        raise RuntimeError(f'Veo completed without a downloadable video URI: {resp}')

    dest = out_path / 'veo_ref.mp4'
    return _download_file(video_uri, dest, headers=headers, timeout=120)


# ---------------------------------------------------------------------------
# 5. Reference Contact Board
# ---------------------------------------------------------------------------

def _load_font(size: int) -> ImageFont.ImageFont:
    candidates = [
        'C:/Windows/Fonts/segoeui.ttf',
        'C:/Windows/Fonts/arial.ttf',
        '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',
    ]
    for path in candidates:
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, size)
            except OSError:
                pass
    return ImageFont.load_default()


def _truncate_text(draw: ImageDraw.ImageDraw, text: str, font: ImageFont.ImageFont, max_w: int) -> str:
    if not text:
        return ''
    if draw.textlength(text, font=font) <= max_w:
        return text
    ell = '...'
    lo, hi = 0, len(text)
    while lo < hi:
        mid = (lo + hi + 1) // 2
        if draw.textlength(text[:mid] + ell, font=font) <= max_w:
            lo = mid
        else:
            hi = mid - 1
    return text[:lo] + ell


def make_reference_board(image_paths: list[str | Path], out_png: str | Path, title: str = '',
                         cols: int = 3, cell: tuple[int, int] = (480, 340),
                         captions: list[str] | None = None) -> Path:
    """Compose downloaded wildlife photos into a crisp, labeled contact-sheet PNG."""
    valid_entries: list[tuple[Path, str]] = []
    for idx, p in enumerate(image_paths):
        path = Path(p)
        if not path.exists():
            continue
        cap = captions[idx] if (captions and idx < len(captions) and captions[idx]) else path.name
        valid_entries.append((path, cap))

    if not valid_entries:
        raise ValueError('make_reference_board requires at least one existing image')

    cols = max(1, min(cols, len(valid_entries)))
    rows = (len(valid_entries) + cols - 1) // cols
    cw, ch = cell
    pad = 16
    cap_h = 34
    header_h = 52 if title else 24

    total_w = pad + cols * (cw + pad)
    total_h = header_h + pad + rows * (ch + cap_h + pad)

    board = Image.new('RGB', (total_w, total_h), (22, 25, 31))
    draw = ImageDraw.Draw(board)
    title_font = _load_font(22)
    cap_font = _load_font(14)
    badge_font = _load_font(13)

    if title:
        draw.rectangle([0, 0, total_w, header_h], fill=(30, 35, 44))
        draw.line([0, header_h - 1, total_w, header_h - 1], fill=(56, 65, 82), width=1)
        hdr = f'{title}  ({len(valid_entries)} refs)'
        draw.text((pad, 13), _truncate_text(draw, hdr, title_font, total_w - 2 * pad),
                  fill=(238, 242, 248), font=title_font)

    for idx, (img_path, caption) in enumerate(valid_entries):
        r, c = divmod(idx, cols)
        x0 = pad + c * (cw + pad)
        y0 = header_h + pad + r * (ch + cap_h + pad)

        try:
            with Image.open(img_path) as im:
                im = ImageOps.exif_transpose(im).convert('RGB')
                tile = ImageOps.fit(im, (cw, ch), method=Image.Resampling.LANCZOS)
        except Exception:
            tile = Image.new('RGB', (cw, ch), (45, 32, 34))
            td = ImageDraw.Draw(tile)
            td.text((16, ch // 2 - 8), f'Unreadable: {img_path.name}', fill=(240, 140, 140), font=cap_font)

        board.paste(tile, (x0, y0))
        # Caption strip below image
        draw.rectangle([x0, y0 + ch, x0 + cw, y0 + ch + cap_h], fill=(30, 34, 42))
        cap_text = _truncate_text(draw, caption, cap_font, cw - 16)
        draw.text((x0 + 8, y0 + ch + 8), cap_text, fill=(214, 222, 234), font=cap_font)
        # Index badge in top-left
        badge = f'#{idx + 1}'
        bw = int(draw.textlength(badge, font=badge_font)) + 14
        draw.rectangle([x0 + 8, y0 + 8, x0 + 8 + bw, y0 + 28], fill=(18, 22, 28))
        draw.text((x0 + 15, y0 + 10), badge, fill=(248, 210, 110), font=badge_font)
        # Outer cell border
        draw.rectangle([x0, y0, x0 + cw, y0 + ch + cap_h], outline=(58, 67, 82), width=2)

    out_path = Path(out_png)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    board.save(out_path, format='PNG')
    return out_path


# ---------------------------------------------------------------------------
# High-level orchestration & CLI
# ---------------------------------------------------------------------------

def fetch_references(query: str, out_dir: str | Path, photos: int = 6, videos: int = 2,
                     sources: list[str] | None = None, board_name: str = 'reference_board.png',
                     cols: int = 3) -> dict[str, Any]:
    """Fetch wildlife photos/videos across selected sources, download them, and render a board."""
    out_path = Path(out_dir)
    out_path.mkdir(parents=True, exist_ok=True)
    src_list = [s.strip().lower() for s in (sources or ['wikimedia', 'inat']) if s.strip()]

    photo_candidates: list[dict[str, Any]] = []
    video_candidates: list[dict[str, Any]] = []
    errors: list[str] = []

    use_wiki = any(s in ('wikimedia', 'wiki', 'commons') for s in src_list)
    use_inat = any(s in ('inat', 'inaturalist') for s in src_list)

    wiki_photos: list[dict[str, Any]] = []
    inat_photos: list[dict[str, Any]] = []

    if use_wiki:
        try:
            wiki_photos, video_candidates = fetch_wikimedia(query, photos=photos, videos=videos)
        except Exception as exc:
            errors.append(f'wikimedia: {exc}')

    if use_inat and photos > 0:
        try:
            inat_photos = fetch_inaturalist(query, limit=photos)
        except Exception as exc:
            errors.append(f'inaturalist: {exc}')

    # Interleave sources so both contribute evenly when both succeed
    i = 0
    while len(photo_candidates) < photos and (i < len(inat_photos) or i < len(wiki_photos)):
        if i < len(inat_photos) and len(photo_candidates) < photos:
            photo_candidates.append(inat_photos[i])
        if i < len(wiki_photos) and len(photo_candidates) < photos:
            photo_candidates.append(wiki_photos[i])
        i += 1

    downloaded_photos: list[Path] = []
    photo_captions: list[str] = []
    downloaded_videos: list[Path] = []
    manifest_items: list[dict[str, Any]] = []

    for idx, item in enumerate(photo_candidates, 1):
        fname = _safe_filename(f'photo_{idx:02d}_{item["source"]}_{item["title"]}', default_ext=item.get('ext', '.jpg'))
        dest = out_path / fname
        ua = USER_AGENT_WIKI if item['source'] == 'wikimedia' else USER_AGENT_INAT
        try:
            _download_file(item['url'], dest, user_agent=ua, max_bytes=30 * 1024 * 1024)
            downloaded_photos.append(dest)
            src_tag = 'iNat' if item['source'] == 'inaturalist' else 'Wiki'
            photo_captions.append(f'[{src_tag}] {item["title"]}')
            rec = dict(item)
            rec['filename'] = fname
            manifest_items.append(rec)
        except Exception as exc:
            errors.append(f'download photo {item["url"]}: {exc}')

    for idx, item in enumerate(video_candidates[:videos], 1):
        fname = _safe_filename(f'video_{idx:02d}_{item["source"]}_{item["title"]}', default_ext=item.get('ext', '.webm'))
        dest = out_path / fname
        try:
            _download_file(item['url'], dest, user_agent=USER_AGENT_WIKI, timeout=90, max_bytes=MAX_VIDEO_BYTES)
            downloaded_videos.append(dest)
            rec = dict(item)
            rec['filename'] = fname
            manifest_items.append(rec)
        except Exception as exc:
            errors.append(f'download video {item["url"]}: {exc}')

    board_path: Path | None = None
    if downloaded_photos and board_name:
        board_path = make_reference_board(
            downloaded_photos,
            out_path / board_name,
            title=f'Wildlife Reference: {query}',
            cols=cols,
            captions=photo_captions,
        )

    manifest = {
        'query': query,
        'fetched_at': datetime.now(timezone.utc).isoformat(),
        'sources_requested': src_list,
        'board': board_path.name if board_path else None,
        'photos': [m for m in manifest_items if m['kind'] == 'photo'],
        'videos': [m for m in manifest_items if m['kind'] == 'video'],
        'errors': errors,
    }
    sources_json = out_path / 'sources.json'
    sources_json.write_text(json.dumps(manifest, indent=2), encoding='utf-8')
    return {
        'out_dir': str(out_path),
        'board': str(board_path) if board_path else None,
        'sources_json': str(sources_json),
        'photos': [str(p) for p in downloaded_photos],
        'videos': [str(p) for p in downloaded_videos],
        'errors': errors,
    }


def _self_test() -> int:
    """Offline self-test verifying parsing, filtering, board rendering, Drive parsing, and Veo fallback."""
    # 1. Test iNaturalist taxa & observations parsing + medium->large URL rewrite
    sample_taxa = {
        'results': [
            {'id': 41964, 'name': 'Panthera leo', 'preferred_common_name': 'Lion'},
            {'id': 99999, 'name': 'Panthera leo melanochaita', 'preferred_common_name': 'Southern Lion'},
        ]
    }
    tid, sci, com = parse_inaturalist_taxa(sample_taxa, query='Panthera leo')
    assert (tid, sci, com) == (41964, 'Panthera leo', 'Lion'), f'Unexpected taxa parse: {(tid, sci, com)}'

    sample_obs = {
        'results': [
            {
                'id': 101,
                'uri': 'https://www.inaturalist.org/observations/101',
                'license_code': 'cc-by',
                'user': {'login': 'savanna_watcher'},
                'taxon': {'name': 'Panthera leo', 'preferred_common_name': 'Lion'},
                'photos': [
                    {
                        'url': 'https://inaturalist-open-data.amazonaws.com/photos/12345/medium.jpeg',
                        'attribution': '(c) savanna_watcher',
                        'license_code': 'cc-by',
                        'original_dimensions': {'width': 1600, 'height': 1066},
                    }
                ],
            },
            {
                'id': 102,
                'uri': 'https://www.inaturalist.org/observations/102',
                'taxon': {'name': 'Panthera leo', 'preferred_common_name': 'Lion'},
                'photos': [
                    {
                        'url': 'https://inaturalist-open-data.amazonaws.com/photos/99999/medium.jpg',
                        'original_dimensions': {'width': 320, 'height': 240},  # Too small -> skip
                    }
                ],
            },
        ]
    }
    inat_items = parse_inaturalist_observations(sample_obs, species_name=sci, common_name=com, limit=6)
    assert len(inat_items) == 1, f'Expected 1 valid iNat item, got {len(inat_items)}'
    assert inat_items[0]['url'].endswith('/large.jpeg'), f'URL not upgraded: {inat_items[0]["url"]}'
    assert inat_items[0]['species'] == 'Panthera leo'
    assert inat_items[0]['license'] == 'cc-by'

    # 2. Test Wikimedia photo filtering (reject maps, icons, coats of arms, skulls, small images, svg)
    sample_wiki_photos = {
        'query': {
            'pages': {
                '1': {
                    'index': 1,
                    'title': 'File:Lion_distribution_map.png',
                    'imageinfo': [{'url': 'https://upload.wikimedia.org/a.png', 'mime': 'image/png',
                                   'width': 1200, 'height': 800}],
                },
                '2': {
                    'index': 2,
                    'title': 'File:Coat_of_arms_of_Kenya.png',
                    'imageinfo': [{'url': 'https://upload.wikimedia.org/b.png', 'mime': 'image/png',
                                   'width': 900, 'height': 900}],
                },
                '3': {
                    'index': 3,
                    'title': 'File:Panthera_leo_skull.jpg',
                    'imageinfo': [{'url': 'https://upload.wikimedia.org/c.jpg', 'mime': 'image/jpeg',
                                   'width': 1200, 'height': 900}],
                },
                '4': {
                    'index': 4,
                    'title': 'File:Small_lion_thumb.jpg',
                    'imageinfo': [{'url': 'https://upload.wikimedia.org/d.jpg', 'mime': 'image/jpeg',
                                   'width': 400, 'height': 300}],
                },
                '5': {
                    'index': 5,
                    'title': 'File:Orange_savanna_lion_running.jpg',
                    'imageinfo': [{
                        'url': 'https://upload.wikimedia.org/e.jpg',
                        'mime': 'image/jpeg',
                        'width': 1920,
                        'height': 1280,
                        'size': 850000,
                        'descriptionurl': 'https://commons.wikimedia.org/wiki/File:Orange_savanna_lion_running.jpg',
                        'extmetadata': {
                            'Artist': {'value': '<a href="#">Jane Doe</a>'},
                            'LicenseShortName': {'value': 'CC BY-SA 4.0'},
                        },
                    }],
                },
                '6': {
                    'index': 6,
                    'title': 'File:Lion_icon.svg',
                    'imageinfo': [{'url': 'https://upload.wikimedia.org/f.svg', 'mime': 'image/svg+xml',
                                   'width': 800, 'height': 800}],
                },
            }
        }
    }
    wiki_photos = parse_wikimedia_photos(sample_wiki_photos, limit=6)
    assert len(wiki_photos) == 1, f'Expected 1 valid Wikimedia photo, got {wiki_photos}'
    assert wiki_photos[0]['title'] == 'Orange_savanna_lion_running.jpg'
    assert wiki_photos[0]['attribution'] == 'Jane Doe'
    assert wiki_photos[0]['license'] == 'CC BY-SA 4.0'

    # 3. Test Wikimedia video filtering (mime + <= 60 MB)
    sample_wiki_videos = {
        'query': {
            'pages': {
                '10': {
                    'index': 1,
                    'title': 'File:Huge_lion_clip.webm',
                    'imageinfo': [{'url': 'https://upload.wikimedia.org/huge.webm', 'mime': 'video/webm',
                                   'width': 3840, 'height': 2160, 'size': 95 * 1024 * 1024}],
                },
                '11': {
                    'index': 2,
                    'title': 'File:Lion_stalking_savanna.webm',
                    'imageinfo': [{'url': 'https://upload.wikimedia.org/stalk.webm', 'mime': 'video/webm',
                                   'width': 1280, 'height': 720, 'size': 12 * 1024 * 1024}],
                },
            }
        }
    }
    wiki_vids = parse_wikimedia_videos(sample_wiki_videos, limit=2)
    assert len(wiki_vids) == 1 and wiki_vids[0]['title'] == 'Lion_stalking_savanna.webm'

    # 4. Test Drive target & search JSON parsing
    assert parse_drive_target('1AbCdEfGhIjKlMnOpQrStUvWxYz') == ('file_id', '1AbCdEfGhIjKlMnOpQrStUvWxYz')
    assert parse_drive_target('https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQr/view?usp=sharing') == (
        'file_id', '1AbCdEfGhIjKlMnOpQr'
    )
    assert parse_drive_target('https://drive.google.com/drive/folders/1FolderId1234567890') == (
        'folder_id', '1FolderId1234567890'
    )
    assert parse_drive_target('cheetah sprint reference') == ('query', 'cheetah sprint reference')
    parsed_drive = parse_drive_search_output(json.dumps({
        'files': [{'id': '1AbCdEfGhIjKlMnOpQrSt', 'name': 'cheetah_run.mp4', 'mimeType': 'video/mp4'}]
    }))
    assert len(parsed_drive) == 1 and parsed_drive[0]['name'] == 'cheetah_run.mp4'

    # 5. Test Veo graceful missing-key handling + make_reference_board in temp dir
    old_key = os.environ.pop('GEMINI_API_KEY', None)
    try:
        with tempfile.TemporaryDirectory(prefix='ref_fetch_test_') as td:
            tmp = Path(td)
            veo_res = fetch_veo('serval leaping in savanna grass', tmp)
            assert veo_res is None, f'Expected None without GEMINI_API_KEY, got {veo_res}'

            imgs: list[Path] = []
            caps: list[str] = []
            palette = [(186, 148, 92), (124, 152, 86), (170, 118, 76),
                       (142, 132, 108), (196, 162, 104), (110, 136, 98)]
            for idx, color in enumerate(palette, 1):
                im = Image.new('RGB', (640, 420), color)
                d = ImageDraw.Draw(im)
                d.rectangle([40, 40, 600, 380], outline=(245, 235, 210), width=6)
                d.ellipse([220, 130, 420, 290], fill=(70, 52, 36))
                p = tmp / f'synth_{idx:02d}.jpg'
                im.save(p, format='JPEG')
                imgs.append(p)
                caps.append(f'[Wiki] Synthetic Savanna Ref #{idx}')

            board = make_reference_board(imgs, tmp / 'reference_board.png',
                                         title='Self-Test Wildlife Board', cols=3, captions=caps)
            assert board.exists(), 'Board PNG was not written'
            with Image.open(board) as loaded:
                bw, bh = loaded.size
                assert bw > 1400 and bh > 750, f'Unexpected board dimensions: {loaded.size}'
    finally:
        if old_key is not None:
            os.environ['GEMINI_API_KEY'] = old_key

    print('ref_fetch.py --self-test PASSED (inat, wikimedia photo/video filters, drive parser, veo fallback, reference board)')
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description='Fetch real wildlife photos/videos (iNaturalist, Wikimedia, Google Drive, optional Veo) and build a reference board.'
    )
    parser.add_argument('query', nargs='?', help='Species or wildlife search query (e.g. "Panthera leo" or "serval hunting")')
    parser.add_argument('--out', default='.', help='Output directory for downloaded assets, sources.json, and board')
    parser.add_argument('--photos', type=int, default=6, help='Number of reference photos to fetch (default: 6)')
    parser.add_argument('--videos', type=int, default=2, help='Number of wildlife video clips to fetch (default: 2)')
    parser.add_argument('--sources', default='wikimedia,inat', help='Comma-separated sources: wikimedia,inat (default: wikimedia,inat)')
    parser.add_argument('--board', default='reference_board.png', help='Contact board PNG filename (empty string to skip)')
    parser.add_argument('--cols', type=int, default=3, help='Columns on the reference board (default: 3)')
    parser.add_argument('--drive', metavar='QUERY_OR_ID', help='Download reference file(s) from Google Drive by search query, URL, or file ID')
    parser.add_argument('--max-files', type=int, default=5, help='Max files to download with --drive (default: 5)')
    parser.add_argument('--veo', metavar='PROMPT', help='Generate a motion reference clip via Gemini Veo (requires GEMINI_API_KEY)')
    parser.add_argument('--seconds', type=int, default=6, help='Duration in seconds for --veo (default: 6)')
    parser.add_argument('--self-test', action='store_true', help='Run offline self-tests using temporary scratch files')

    args = parser.parse_args(argv)
    if args.self_test:
        return _self_test()

    if args.drive:
        files = fetch_drive(args.drive, args.out, max_files=args.max_files)
        print(f'Downloaded {len(files)} file(s) from Google Drive into {args.out}:')
        for f in files:
            print(f'  - {f}')
        imgs = [f for f in files if f.suffix.lower() in _IMAGE_EXTS]
        if imgs and args.board:
            board = make_reference_board(imgs, Path(args.out) / args.board,
                                         title=f'Drive Reference: {args.drive}', cols=args.cols)
            print(f'Board: {board}')
        return 0

    if args.veo:
        out_vid = fetch_veo(args.veo, args.out, seconds=args.seconds)
        if out_vid:
            print(f'Saved Veo motion clip: {out_vid}')
        return 0

    if not args.query:
        parser.error('Provide a search query, or use --drive, --veo, or --self-test.')

    src_list = [s.strip() for s in args.sources.split(',') if s.strip()]
    res = fetch_references(
        args.query,
        args.out,
        photos=args.photos,
        videos=args.videos,
        sources=src_list,
        board_name=args.board,
        cols=args.cols,
    )
    print(f'Fetched {len(res["photos"])} photo(s) and {len(res["videos"])} video(s) into {res["out_dir"]}')
    if res['board']:
        print(f'Board:   {res["board"]}')
    print(f'Sources: {res["sources_json"]}')
    for err in res['errors']:
        print(f'Warning: {err}', file=sys.stderr)
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
