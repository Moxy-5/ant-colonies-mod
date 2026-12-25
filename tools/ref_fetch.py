"""Fetches pictures and videos of a real animal to animate from, with who made each and its licence.

    python tools/ref_fetch.py "spotted hyena"                       photos and videos into references/footage/spotted_hyena/
    python tools/ref_fetch.py "cheetah running" --videos 4 --photos 0
    python tools/ref_fetch.py "lion" --get "Lions (Panthera leo) on the move ....webm"      one more video from its list
    python tools/ref_fetch.py "buffalo" --get Flickr-31534284443    the same, from the Internet Archive's part of the list
    python tools/ref_fetch.py --drive "<search, link or file id>"   from Google Drive (needs the `gdrive` program)
    python tools/ref_fetch.py --veo "<motion prompt>"               an AI clip (needs GEMINI_API_KEY); not a real animal
    python tools/ref_fetch.py --self-test                           checks itself without the internet

Photos come from iNaturalist and Wikimedia Commons, videos from Commons and the Internet Archive (its copies of
Flickr's holiday clips: short, sharp and at real speed). Then look at a video's real frames with tools/ref_sheet.py, and
how long a real stride takes with tools/real_strides.py.

Good to know:
- It prints which animal iNaturalist's name search was taken to mean. Wrong animal: use the scientific name.
- BUSY is not "nothing there": the site refused for now. Try again in a few minutes, one search at a time.
- The files are for looking at only (many are "all rights reserved"). references/footage/ stays out of git.
- Requests go out under a plain name: never put the mod's name, a person's name or an address in them.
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

ROOT = Path(__file__).resolve().parent.parent
FOOTAGE = ROOT / 'references' / 'footage'

USER_AGENT = 'WildlifeReferenceFetcher/1.0 (python-urllib)'

MAX_VIDEO_BYTES = 60 * 1024 * 1024   # never fetch more than this for one video
GOOD_VIDEO_BYTES = 25 * 1024 * 1024  # the sharpest copy under this is taken
CLEAR_HEIGHT = 480                   # picture lines a video needs for its feet to be read
PHOTO_WIDTH = 1280                   # one of the widths Commons keeps ready; originals get refused quickly
MIN_PHOTO_W = 500
MIN_PHOTO_H = 350

GAP = 1.5          # seconds between two requests to one site
RETRY_WAITS = (5, 10, 20)
LONGEST_WAIT = 30  # a site that asks for a longer wait than this is reported as busy instead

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


class Busy(Exception):
    """The site refused for now. Not the same as having nothing."""


_last_request: dict[str, float] = {}


def _site(url: str) -> str:
    return '.'.join((urllib.parse.urlparse(url).hostname or '').split('.')[-2:])


def _wait_turn(url: str) -> None:
    site = _site(url)
    wait = _last_request.get(site, -1e9) + GAP - time.monotonic()
    if wait > 0:
        time.sleep(wait)
    _last_request[site] = time.monotonic()


def _wait_or_give_up(url: str, attempt: int, why: str, asked: str | None = None) -> None:
    """Sleeps before the next try, or raises Busy when the tries are used up or the site asks for a long wait."""
    if attempt >= len(RETRY_WAITS):
        raise Busy(f'{_site(url)} is busy ({why})')
    wait = max(int(asked), 1) if asked and asked.isdigit() else RETRY_WAITS[attempt]
    if wait > LONGEST_WAIT:
        raise Busy(f'{_site(url)} is busy ({why}; it asks to wait {wait} s)')
    print(f'  {_site(url)} is busy ({why}), trying again in {wait} s', file=sys.stderr, flush=True)
    time.sleep(wait)


def _open(url: str, headers: dict[str, str] | None = None, timeout: int = 20):
    """Opens a page politely: one request at a time to a site, and a wait when it says it is busy."""
    req = urllib.request.Request(url, headers={'User-Agent': USER_AGENT, **(headers or {})})
    attempt = 0
    while True:
        _wait_turn(url)
        try:
            return urllib.request.urlopen(req, timeout=timeout)
        except urllib.error.HTTPError as exc:
            if exc.code not in (429, 503):
                raise
            _wait_or_give_up(url, attempt, f'error {exc.code}', exc.headers.get('Retry-After'))
            attempt += 1


def _http_get_json(url: str, headers: dict[str, str] | None = None, timeout: int = 20) -> dict[str, Any]:
    with _open(url, {'Accept': 'application/json', **(headers or {})}, timeout) as resp:
        return json.loads(resp.read().decode('utf-8', errors='replace'))


def _http_post_json(url: str, payload: dict[str, Any], headers: dict[str, str] | None = None,
                    timeout: int = 30) -> dict[str, Any]:
    req_headers = {'User-Agent': USER_AGENT, 'Content-Type': 'application/json', 'Accept': 'application/json',
                   **(headers or {})}
    req = urllib.request.Request(url, data=json.dumps(payload).encode('utf-8'), headers=req_headers, method='POST')
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode('utf-8', errors='replace'))


def _download_file(url: str, dest_path: Path, headers: dict[str, str] | None = None, timeout: int = 45,
                   max_bytes: int | None = None) -> Path:
    dest_path.parent.mkdir(parents=True, exist_ok=True)
    total = 0
    tmp_path = dest_path.with_suffix(dest_path.suffix + '.part')
    try:
        with _open(url, headers, timeout) as resp, open(tmp_path, 'wb') as fh:
            while chunk := resp.read(65536):
                total += len(chunk)
                if max_bytes is not None and total > max_bytes:
                    raise ValueError(f'bigger than {max_bytes // 1048576} MB')
                fh.write(chunk)
        tmp_path.replace(dest_path)
    except Exception:
        tmp_path.unlink(missing_ok=True)
        raise
    return dest_path


# ---------------------------------------------------------------------------
# 1. iNaturalist: which animal is meant, and its photos
# ---------------------------------------------------------------------------

EXACT = 70  # a name that says just what was asked


def _plain(name: str) -> list[str]:
    """A name as bare words: no case, marks or plurals ("Lion's Ears" -> lion ear)."""
    words = re.sub(r"['’]s?\b", '', (name or '').casefold())
    out = []
    for w in re.findall(r'\w+', words):
        if len(w) > 4 and w.endswith('ies'):
            w = w[:-3] + 'y'
        elif len(w) > 3 and w.endswith('s'):
            w = w[:-1]
        out.append(w)
    return out[:-2] if out[-2:] == ['and', 'ally'] else out


def match_strength(taxon: dict[str, Any], query: str) -> int:
    """How surely this iNaturalist entry is what was asked: 0 is not at all, EXACT and up is by name."""
    want = _plain(query)
    if not want:
        return 0
    common = _plain(taxon.get('preferred_common_name') or '')
    if want in (_plain(taxon.get('name') or ''), common):
        return 100
    if want == _plain(taxon.get('matched_term') or ''):
        return EXACT
    # "savanna elephant" is an African Savanna Elephant, "hyena" is not a Hyena Cone: the last word is the animal
    if common and common[-1] == want[-1] and set(want) <= set(common):
        return 40
    return 0


def choose_taxon(results: list[dict[str, Any]], query: str, at_least: int = 1) -> dict[str, Any] | None:
    """The entry that fits the name best; of equal fits the one people see most."""
    fits = [(match_strength(t, query), t.get('observations_count') or 0, i, t) for i, t in enumerate(results)]
    fits = [f for f in fits if f[0] >= at_least]
    if not fits:
        return None
    best = max(fits, key=lambda f: (f[0], f[1], -f[2]))
    # "warthog" names a genus, but nearly every one is a common warthog: take the species, whose name finds more
    inside = [f for f in fits if f[3].get('rank') == 'species' and best[3].get('id') in (f[3].get('ancestor_ids') or [])
              and f[0] >= EXACT and f[1] >= 0.8 * best[1]]
    return max(inside, key=lambda f: f[1])[3] if inside else best[3]


def _shorter(query: str) -> list[str]:
    """"cheetah running fast" -> cheetah running, cheetah, running fast, fast: the animal without what it does."""
    w = query.split()
    return [' '.join(w[:n]) for n in range(len(w) - 1, 0, -1)] + [' '.join(w[n:]) for n in range(1, len(w))]


def find_taxon(query: str) -> dict[str, Any] | None:
    """The animal a search means, or None. Asks both of iNaturalist's name searches: each misses some animals."""
    for n, phrase in enumerate([query] + _shorter(query)[:5]):
        found: dict[int, dict[str, Any]] = {}
        for page in ('taxa/autocomplete', 'taxa'):
            payload = _http_get_json(f'https://api.inaturalist.org/v1/{page}?'
                                     + urllib.parse.urlencode({'q': phrase, 'per_page': 30}))
            for t in payload.get('results') or []:
                # the same entry can come with two names: keep the one that fits better
                old = found.get(t.get('id'))
                if old is None or match_strength(t, phrase) > match_strength(old, phrase):
                    found[t.get('id')] = t
        taxon = choose_taxon(list(found.values()), phrase, at_least=1 if n == 0 else EXACT)
        if taxon:
            return taxon
    return None


def taxon_label(taxon: dict[str, Any]) -> str:
    common = taxon.get('preferred_common_name')
    return f'{common + ", " if common else ""}{taxon.get("name")} ({taxon.get("rank")})'


def parse_inaturalist_observations(payload: dict[str, Any], limit: int = 6) -> list[dict[str, Any]]:
    """One large photo from each observation, so the pictures differ."""
    items: list[dict[str, Any]] = []
    for obs in payload.get('results') or []:
        if len(items) >= limit:
            break
        taxon = obs.get('taxon') or {}
        user = obs.get('user') or {}
        for photo in obs.get('photos') or []:
            dims = photo.get('original_dimensions') or {}
            w, h = int(dims.get('width') or 0), int(dims.get('height') or 0)
            if not photo.get('url') or (w and h and (w < MIN_PHOTO_W or h < MIN_PHOTO_H)):
                continue
            url = _upgrade_inat_photo_url(photo['url'])
            ext = os.path.splitext(urllib.parse.urlparse(url).path)[1].lower()
            items.append({
                'source': 'inaturalist',
                'kind': 'photo',
                'url': url,
                'title': f'{taxon.get("preferred_common_name") or taxon.get("name") or "iNaturalist"} {obs.get("id")}',
                'species': taxon.get('name') or '',
                'attribution': photo.get('attribution') or user.get('name') or user.get('login') or '',
                'license': photo.get('license_code') or 'all rights reserved',
                'page_url': obs.get('uri') or f'https://www.inaturalist.org/observations/{obs.get("id")}',
                'width': w,
                'height': h,
                'ext': ext if ext in ('.jpg', '.jpeg', '.png') else '.jpg',
            })
            break
    return items


def fetch_inaturalist(taxon: dict[str, Any], limit: int = 6) -> list[dict[str, Any]]:
    """The best liked checked photos of one animal."""
    payload = _http_get_json('https://api.inaturalist.org/v1/observations?' + urllib.parse.urlencode({
        'taxon_id': taxon['id'], 'quality_grade': 'research', 'photos': 'true',
        'per_page': max(limit * 2, 10), 'order_by': 'votes'}))
    return parse_inaturalist_observations(payload, limit=limit)


# ---------------------------------------------------------------------------
# 2. Wikimedia Commons: photos and videos
# ---------------------------------------------------------------------------

def _iter_wikimedia_pages(payload: dict[str, Any]) -> list[dict[str, Any]]:
    pages = (payload.get('query') or {}).get('pages') or {}
    return sorted(pages.values() if isinstance(pages, dict) else pages, key=lambda p: p.get('index', 10**9))


def _unwanted(page: dict[str, Any], info: dict[str, Any]) -> bool:
    """Maps, stamps and skulls by their title, and pictures made by AI, which Commons sorts under that name."""
    sorted_under = ((info.get('extmetadata') or {}).get('Categories') or {}).get('value') or ''
    return (_is_excluded_title(page.get('title') or '')
            or bool(re.search(r'\bAI[- ](generated|created|modified)|PD-algorithm', str(sorted_under), re.IGNORECASE)))


def _wikimedia_item(page: dict[str, Any], info: dict[str, Any], kind: str) -> dict[str, Any]:
    meta = info.get('extmetadata') or {}
    return {
        'source': 'wikimedia',
        'kind': kind,
        'title': re.sub(r'^File:', '', page.get('title') or '', flags=re.IGNORECASE),
        'attribution': _strip_html((meta.get('Artist') or {}).get('value', '')),
        'license': _strip_html((meta.get('LicenseShortName') or {}).get('value', '')) or 'unknown',
        'page_url': info.get('descriptionurl') or '',
    }


def parse_wikimedia_photos(payload: dict[str, Any]) -> list[dict[str, Any]]:
    """The photos in a Commons answer: no maps, stamps, skulls or AI pictures, and none too small."""
    items = []
    for page in _iter_wikimedia_pages(payload):
        info = (page.get('imageinfo') or [{}])[0]
        mime = (info.get('mime') or '').lower()
        w, h = int(info.get('width') or 0), int(info.get('height') or 0)
        url = info.get('thumburl') or info.get('url')
        if (not url or mime not in _PHOTO_MIMES or w < MIN_PHOTO_W or h < MIN_PHOTO_H
                or _unwanted(page, info)):
            continue
        items.append({**_wikimedia_item(page, info, 'photo'), 'url': url, 'width': w, 'height': h,
                      'ext': _PHOTO_MIMES[mime]})
    return items


def choose_copy(info: dict[str, Any]) -> dict[str, Any] | None:
    """The sharpest copy of a video that is still a small download, or None when even the smallest is too big.

    Commons keeps smaller copies of each video beside the original; their size is worked out from their data rate.
    """
    copies = [{'url': info.get('url'), 'height': int(info.get('height') or 0), 'size': int(info.get('size') or 0),
               'ext': _VIDEO_MIMES.get((info.get('mime') or '').lower(), '.webm'), 'copy': 'original'}]
    seconds = float(info.get('duration') or 0)
    for d in info.get('derivatives') or []:
        key = d.get('transcodekey') or ''
        if key.endswith('.webm') and d.get('src') and d.get('bandwidth') and seconds:
            copies.append({'url': d['src'], 'height': int(d.get('height') or 0), 'ext': '.webm', 'copy': key,
                           'size': int(float(d['bandwidth']) * seconds / 8)})
    copies = [c for c in copies if c['url'] and 0 < c['size'] <= MAX_VIDEO_BYTES]
    if not copies:
        return None
    clear = [c for c in copies if c['height'] >= CLEAR_HEIGHT] or copies  # below that, feet are a blur
    small = [c for c in clear if c['size'] <= GOOD_VIDEO_BYTES]
    if small:
        return max(small, key=lambda c: (min(c['height'], 1080), -c['size']))
    return min(clear, key=lambda c: c['size'])


def parse_wikimedia_videos(payload: dict[str, Any]) -> tuple[list[dict[str, Any]], list[str]]:
    """The videos in a Commons answer, each as its best small copy, and the names of those too big to fetch."""
    items, too_big = [], []
    for page in _iter_wikimedia_pages(payload):
        info = (page.get('videoinfo') or [{}])[0]
        # a sound file can carry a video's file type: only a video has a width
        if ((info.get('mime') or '').lower() not in _VIDEO_MIMES or not info.get('width')
                or _unwanted(page, info)):
            continue
        item = _wikimedia_item(page, info, 'video')
        copy = choose_copy(info)
        if copy is None:
            too_big.append(item['title'])
            continue
        items.append({**item, **copy, 'seconds': round(float(info.get('duration') or 0), 1)})
    return items, too_big


VIDEO_INFO = {'prop': 'videoinfo', 'viprop': 'url|mime|size|extmetadata|derivatives', 'vilimit': '50'}
PHOTO_INFO = {'prop': 'imageinfo', 'iiprop': 'url|mime|size|extmetadata', 'iiurlwidth': str(PHOTO_WIDTH)}


def _ask_commons(**params: str) -> dict[str, Any]:
    url = 'https://commons.wikimedia.org/w/api.php?' + urllib.parse.urlencode(
        {'action': 'query', 'format': 'json', **params})
    attempt = 0
    while True:
        payload = _http_get_json(url)
        # Commons says "too busy" inside an answer that otherwise looks fine: never read it as "no results"
        error = payload.get('error')
        if not error:
            return payload
        code = str(error.get('code') or '')
        if not re.search(r'busy|ratelimit|maxlag|readonly|timeout', code):
            raise RuntimeError(f'Commons refused: {code} {error.get("info", "")}')
        _wait_or_give_up(url, attempt, code)
        attempt += 1


def _search_commons(search: str, video: bool) -> dict[str, Any]:
    return _ask_commons(generator='search', gsrnamespace='6', gsrlimit='30',
                        gsrsearch=f'{search} filetype:{"video" if video else "bitmap"}',
                        **(VIDEO_INFO if video else PHOTO_INFO))


def _add_new(items: list[dict[str, Any]], found: list[dict[str, Any]]) -> None:
    have = {i['title'] for i in items}
    items += [i for i in found if i['title'] not in have]


def fetch_wikimedia_photos(searches: list[str], want: int) -> list[dict[str, Any]]:
    """Results of the searches in order, without doubles, until there are enough."""
    items: list[dict[str, Any]] = []
    for search in searches:
        if len(items) < want:
            _add_new(items, parse_wikimedia_photos(_search_commons(search, False)))
    return items


def fetch_wikimedia_videos(searches: list[str], species: str, want: int) -> tuple[list[dict[str, Any]], list[str], str]:
    """(videos, the names of those too big to fetch, why the search failed or '').

    What the search finds comes first, as it puts the best fit first. Then the videos people sorted under the species
    ("Category:Videos of Panthera leo"): that list does not go through the search, which is often too busy to answer.
    """
    items: list[dict[str, Any]] = []
    too_big: list[str] = []
    trouble = ''
    listed: dict[str, Any] = {}
    if species:
        listed = _ask_commons(generator='categorymembers', gcmtitle=f'Category:Videos of {species}', gcmtype='file',
                              gcmlimit='50', **VIDEO_INFO)
    try:
        for search in searches:
            if len(items) < want:
                found, big = parse_wikimedia_videos(_search_commons(search, True))
                _add_new(items, found)
                too_big += big
    except Busy as exc:
        trouble = str(exc)
    found, big = parse_wikimedia_videos(listed)
    _add_new(items, found)
    return items, list(dict.fromkeys(too_big + big)), trouble


# ---------------------------------------------------------------------------
# 3. Internet Archive: videos (its copies of Flickr's; the rest of it is mostly television, without a licence)
# ---------------------------------------------------------------------------

ARCHIVE_LOOK = 6  # each video found costs one more question, for its files: ask about no more than this


def archive_query(name: str) -> str:
    """People tag as one word: "Syncerus caffer" is tagged synceruscaffer."""
    words = re.findall(r'\w+', name)
    phrase, joined = ' '.join(words), ''.join(words).lower()
    return (f'identifier:Flickr-* AND mediatype:movies AND licenseurl:* AND '
            f'(title:"{phrase}" OR subject:"{phrase}" OR subject:{joined})')


def _archive_names(query: str, taxon: dict[str, Any] | None) -> list[str]:
    """The scientific name first, then the full common one: a plain "buffalo" is also a city and a bison."""
    if not taxon:
        return [query]
    names = [taxon.get('name'), taxon.get('preferred_common_name')]
    return list(dict.fromkeys(n for n in names if n))


def _licence(url: str) -> str:
    m = re.search(r'/(licenses|publicdomain)/([a-z-]+)/([\d.]+)', url or '')
    if not m:
        return url or 'unknown'
    return f'{"CC0" if m.group(2) == "zero" else "CC " + m.group(2).upper()} {m.group(3)}'


def parse_archive_item(payload: dict[str, Any]) -> dict[str, Any] | None:
    """One Archive video as the sharpest file that is a small download, or None when it has none."""
    meta = payload.get('metadata') or {}
    ident = meta.get('identifier') or ''
    copies = []
    for f in payload.get('files') or []:
        ext = os.path.splitext(f.get('name') or '')[1].lower()
        if ext in ('.mov', '.mp4', '.avi', '.ogv', '.webm') and f.get('height'):
            copies.append({'url': f'https://archive.org/download/{ident}/' + urllib.parse.quote(f['name']),
                           'height': int(f['height']), 'size': int(f.get('size') or 0), 'ext': ext,
                           'copy': f.get('source') or '', 'seconds': round(float(f.get('length') or 0), 1)})
    copies = [c for c in copies if 0 < c['size'] <= MAX_VIDEO_BYTES]
    if not ident or not copies:
        return None
    best = max(copies, key=lambda c: (min(c['height'], 1080), -c['size']))
    who = meta.get('creator') or ''
    return {'source': 'archive', 'kind': 'video', 'title': _strip_html(meta.get('title') or ident), 'id': ident,
            'attribution': ', '.join(who) if isinstance(who, list) else who, 'license': _licence(meta.get('licenseurl')),
            'page_url': f'https://archive.org/details/{ident}', **best}


def fetch_archive_videos(names: list[str], want: int) -> tuple[list[dict[str, Any]], int]:
    """(videos, how many more there are that were not looked at)."""
    found: list[str] = []
    for name in names:
        if len(found) < max(want, ARCHIVE_LOOK):
            answer = _http_get_json('https://archive.org/advancedsearch.php?' + urllib.parse.urlencode(
                {'q': archive_query(name), 'fl[]': 'identifier', 'rows': 100, 'output': 'json'}), timeout=40)
            found += [d['identifier'] for d in answer['response']['docs'] if d['identifier'] not in found]
    look = max(want, ARCHIVE_LOOK)
    items = [parse_archive_item(_http_get_json(f'https://archive.org/metadata/{i}', timeout=40)) for i in found[:look]]
    # the sharp ones first, each kind in the order found
    items = sorted((i for i in items if i), key=lambda i: i['height'] < CLEAR_HEIGHT)
    return items, max(0, len(found) - look)


# ---------------------------------------------------------------------------
# 4. Google Drive (via Antigravity's `gdrive` CLI)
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
# 5. Optional Gemini Veo Hook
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
# 6. Reference Contact Board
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
                # the whole picture: a cropped one hides the tail or the feet
                tile = ImageOps.pad(im, (cw, ch), method=Image.Resampling.LANCZOS, color=(14, 16, 22))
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


def _searches(query: str, taxon: dict[str, Any] | None) -> list[str]:
    """What to ask Commons. A bare animal name goes by its scientific name first ("cheetah" also finds a rollercoaster);
    a search that says what the animal does goes as it is."""
    if not taxon:
        return [query]
    sci = taxon.get('name') or query
    bare = match_strength(taxon, query) > 0
    return list(dict.fromkeys([sci, query] if bare else [query, sci]))


def fetch_references(query: str, out_dir: str | Path, photos: int = 6, videos: int = 2,
                     sources: list[str] | None = None, board_name: str = 'reference_board.png',
                     cols: int = 3) -> dict[str, Any]:
    """Finds, downloads and lists the photos and videos, and makes the board of the photos."""
    out_path = Path(out_dir)
    out_path.mkdir(parents=True, exist_ok=True)
    src = {s.strip().lower() for s in (sources or ['wikimedia', 'inat', 'archive'])}
    use_wiki = bool(src & {'wikimedia', 'wiki', 'commons'})
    use_inat = bool(src & {'inat', 'inaturalist'})

    errors: list[str] = []
    busy: list[str] = []
    taxon = None
    inat_photos: list[dict[str, Any]] = []
    wiki_photos: list[dict[str, Any]] = []
    wiki_videos: list[dict[str, Any]] = []
    too_big: list[str] = []

    def attempt(what: str, do):
        try:
            return do()
        except Busy as exc:
            busy.append(f'{what}: {exc}')
        except Exception as exc:  # one site failing must not lose what the other one has
            errors.append(f'{what}: {type(exc).__name__}: {exc}')
        return None

    taxon = attempt('the animal\'s name', lambda: find_taxon(query))
    # twice as many as asked for, so one that fails to download can be replaced
    if use_inat and photos > 0 and taxon:
        inat_photos = attempt('iNaturalist photos', lambda: fetch_inaturalist(taxon, photos * 2)) or []
    if use_wiki:
        searches = _searches(query, taxon)
        if photos > 0:
            wiki_photos = attempt('Commons photos', lambda: fetch_wikimedia_photos(searches, photos)) or []
        if videos > 0:
            species = taxon['name'] if taxon else ''
            wiki_videos, too_big, trouble = attempt(
                'Commons videos', lambda: fetch_wikimedia_videos(searches, species, videos)) or ([], [], '')
            if trouble:
                busy.append(f'Commons video search: {trouble}')

    archive_videos: list[dict[str, Any]] = []
    not_looked = 0
    if videos > 0 and 'archive' in src:
        archive_videos, not_looked = attempt(
            'Internet Archive videos', lambda: fetch_archive_videos(_archive_names(query, taxon), videos)) or ([], 0)
    all_videos: list[dict[str, Any]] = []
    for i in range(max(len(wiki_videos), len(archive_videos))):
        all_videos += wiki_videos[i:i + 1] + archive_videos[i:i + 1]

    # one from each site in turn; but only Commons can search for what the animal does ("cheetah running")
    mixed: list[dict[str, Any]] = []
    if taxon and not match_strength(taxon, query):
        mixed = wiki_photos + inat_photos
    else:
        for i in range(max(len(inat_photos), len(wiki_photos))):
            mixed += inat_photos[i:i + 1] + wiki_photos[i:i + 1]

    closed: set[str] = set()  # sites that said busy while downloading: not asked again

    def download(candidates: list[dict[str, Any]], want: int, kind: str) -> list[dict[str, Any]]:
        got: list[dict[str, Any]] = []
        for item in candidates:
            if len(got) >= want:
                break
            if item['source'] in closed:
                continue
            name = _safe_filename(f'{kind}_{len(got) + 1:02d}_{item["source"]}_{os.path.splitext(item["title"])[0]}'
                                  + item['ext'])
            try:
                _download_file(item['url'], out_path / name, timeout=90,
                               max_bytes=MAX_VIDEO_BYTES if kind == 'video' else 30 * 1024 * 1024)
                got.append({**item, 'filename': name})
            except Busy as exc:
                closed.add(item['source'])
                busy.append(f'{kind} downloads: {exc}')
            except Exception as exc:
                errors.append(f'{kind} "{item["title"]}": {type(exc).__name__}: {exc}')
        return got

    got_photos = download(mixed, photos, 'photo')
    got_videos = download(all_videos, videos, 'video')

    board_path: Path | None = None
    if got_photos and board_name:
        board_path = make_reference_board(
            [out_path / p['filename'] for p in got_photos], out_path / board_name,
            title=query, cols=cols, captions=[f'{p["title"]}  |  {p["license"]}' for p in got_photos])

    manifest = {
        'query': query,
        'animal': taxon_label(taxon) if taxon else None,
        'fetched_at': datetime.now(timezone.utc).isoformat(),
        'board': board_path.name if board_path else None,
        'photos': got_photos,
        'videos': got_videos,
        'more_videos': [{'get': v.get('id') or v['title'],
                         **{k: v[k] for k in ('title', 'seconds', 'height', 'page_url')}} for v in all_videos
                        if v['page_url'] not in {g['page_url'] for g in got_videos}],
        'archive_not_looked_at': not_looked,
        'too_big': too_big,
        'busy': busy,
        'errors': errors,
    }
    (out_path / 'sources.json').write_text(json.dumps(manifest, indent=2, ensure_ascii=False), encoding='utf-8')
    return {**manifest, 'out_dir': str(out_path), 'board': str(board_path) if board_path else None}


def fetch_one_video(title: str, out_dir: str | Path) -> dict[str, Any]:
    """One video by its Commons title or its Internet Archive name (Flickr-123), added to the folder's sources.json."""
    title = re.sub(r'^File:', '', title.strip(), flags=re.IGNORECASE)
    if re.fullmatch(r'Flickr-\d+', title):
        item = parse_archive_item(_http_get_json(f'https://archive.org/metadata/{title}', timeout=40))
        if not item:
            raise SystemExit(f'the Internet Archive has no video {title} of a size to fetch')
        name = f'{item["id"]}_{item["title"]}'
    else:
        found, too_big = parse_wikimedia_videos(_ask_commons(titles=f'File:{title}', **VIDEO_INFO))
        if not found:
            raise SystemExit(f'"{title}" is too big, even its smallest copy' if too_big
                             else f'Commons has no video called "{title}"')
        item = found[0]
        name = os.path.splitext(item['title'])[0]
    out_path = Path(out_dir)
    item['filename'] = _safe_filename(f'video_{name}'.replace('.', '_') + item['ext'])
    _download_file(item['url'], out_path / item['filename'], timeout=90, max_bytes=MAX_VIDEO_BYTES)
    listing = out_path / 'sources.json'
    manifest = json.loads(listing.read_text(encoding='utf-8')) if listing.exists() else {}
    manifest['videos'] = [v for v in manifest.get('videos', []) if v['page_url'] != item['page_url']] + [item]
    listing.write_text(json.dumps(manifest, indent=2, ensure_ascii=False), encoding='utf-8')
    return item


def _self_test() -> int:
    """Checks the choices it makes, without the internet."""
    global _open
    def taxon(name, common, term, count, rank='species'):
        return {'id': name, 'name': name, 'preferred_common_name': common, 'matched_term': term,
                'observations_count': count, 'rank': rank}

    # 1. The right animal: these are iNaturalist's own answers of 2026-12-24
    lion = [taxon('Taraxacum officinale', 'common dandelion', "Lion's Tooth", 293844),
            taxon('Chrysopidae', 'Green Lacewings', 'Aphid Lions', 302186),
            taxon('Leonotis', "lion's ears", "lion's ears", 30966), taxon('Panthera leo', 'Lion', 'Lion', 26945)]
    hedgehog = [taxon('Eulipotyphla', 'Shrews, Moles, Hedgehogs, and Allies', 'Hedgehogs, Shrews and Relatives', 204279),
                taxon('Echinocereus', 'hedgehog cactuses', 'hedgehog cacti', 171323),
                taxon('Erinaceinae', 'Hedgehogs', 'Hedgehogs', 81700),
                taxon('Erinaceus europaeus', 'Common Hedgehog', 'Hedgehog', 51337)]
    hyena = [taxon('Cosmia trapezina', 'Dun-bar', 'Hyena', 11861), taxon('Hyaenidae', 'Hyaenas', 'Hyenas', 19651),
             taxon('Conus hyaena', 'Hyena Cone', 'Hyena Cone', 64)]
    ants = [taxon('Dorylus', 'Driver Ants and Allies', 'Driver Ants and Allies', 4863),
            taxon('Dorylus helvolus', 'Red Driver Ant', 'Red Driver Ant', 531)]
    for results, query, right in ((lion, 'lion', 'Panthera leo'), (hedgehog, 'hedgehog', 'Erinaceinae'),
                                  (hyena, 'hyena', 'Hyaenidae'), (ants, 'driver ant', 'Dorylus'),
                                  (lion, 'Panthera leo', 'Panthera leo')):
        got = choose_taxon(results, query)
        assert got and got['name'] == right, f'"{query}" was taken for {got}'
    cats = [taxon('Acinonyx', 'Cheetahs', 'Cheetahs', 8037, 'genus'),
            {**taxon('Acinonyx jubatus', 'Cheetah', 'Cheetah', 7972), 'ancestor_ids': ['Acinonyx']},
            taxon('Alytarchia amanda', 'Cheetah', 'Cheetah', 206)]
    assert choose_taxon(cats, 'cheetah')['name'] == 'Acinonyx jubatus', 'the species, not the genus or a moth'
    assert choose_taxon(lion[:3], 'lion') is None, 'a dandelion is no lion'
    assert _shorter('cheetah running') == ['cheetah', 'running']
    assert _searches('cheetah', taxon('Acinonyx jubatus', 'Cheetah', 'Cheetah', 1))[0] == 'Acinonyx jubatus'
    assert _searches('cheetah running', taxon('Acinonyx jubatus', 'Cheetah', 'Cheetah', 1))[0] == 'cheetah running'

    # 2. Photos: large ones, no small ones, no maps
    obs = {'results': [
        {'id': 1, 'taxon': {'name': 'Panthera leo', 'preferred_common_name': 'Lion'}, 'photos': [
            {'url': 'https://x/photos/1/medium.jpeg', 'license_code': 'cc-by',
             'original_dimensions': {'width': 1600, 'height': 1066}}]},
        {'id': 2, 'photos': [{'url': 'https://x/photos/2/medium.jpg', 'original_dimensions': {'width': 320, 'height': 240}}]}]}
    items = parse_inaturalist_observations(obs)
    assert [i['url'] for i in items] == ['https://x/photos/1/large.jpeg'], items
    def page(i, title, **info):
        return {'index': i, 'title': 'File:' + title, 'imageinfo': [info], 'videoinfo': [info]}
    big = {'mime': 'image/jpeg', 'width': 6000, 'height': 3000, 'url': 'https://x/original.jpg'}
    photos = parse_wikimedia_photos({'query': {'pages': {
        '1': page(1, 'Lion_distribution_map.png', **big), '2': page(2, 'Panthera_leo_skull.jpg', **big),
        '3': page(3, 'Lion.jpg', thumburl='https://x/1280px.jpg', **big),
        '4': page(4, 'Tiny.jpg', mime='image/jpeg', width=300, height=200, url='https://x/t.jpg'),
        '5': page(5, 'Cute.jpg', extmetadata={'Categories': {'value': 'PD-algorithm|AI-generated images of animals'}},
                  **big)}}})
    assert [p['url'] for p in photos] == ['https://x/1280px.jpg'], photos

    # 3. Videos: the small copy of a big one, sound files left out, a giant named
    mb = 1024 * 1024
    def copies(*rates):
        return [{'transcodekey': f'{h}p.vp9.webm', 'src': f'https://x/{h}.webm', 'height': h, 'bandwidth': r}
                for h, r in rates]
    video = {'mime': 'video/webm', 'width': 1920, 'height': 1080, 'url': 'https://x/original.webm'}
    vids, giants = parse_wikimedia_videos({'query': {'pages': {
        '1': page(1, 'Run.webm', size=82 * mb, duration=62.6, derivatives=copies((480, 972832), (1080, 3962824)), **video),
        '2': page(2, 'Short.webm', size=9 * mb, duration=8, derivatives=copies((480, 900000)), **video),
        '3': page(3, 'Hour.webm', size=900 * mb, duration=3600, derivatives=copies((240, 400000)), **video),
        '4': page(4, 'Call.ogg', mime='application/ogg', size=mb, url='https://x/call.ogg')}}})
    assert [v['url'] for v in vids] == ['https://x/480.webm', 'https://x/original.webm'], vids
    assert giants == ['Hour.webm'], giants
    long = choose_copy({**video, 'size': 400 * mb, 'duration': 400, 'derivatives': copies((240, 300000), (480, 900000))})
    assert long and long['height'] == 480, f'a blurred copy was taken: {long}'

    # 4. Busy is never "nothing there", in either way a site says it
    class Answer:
        def __init__(self, data): self.data = data
        def __enter__(self): return self
        def __exit__(self, *a): return False
        def read(self): return json.dumps(self.data).encode()
    real_open, real_sleep, real_urlopen, real_err = _open, time.sleep, urllib.request.urlopen, sys.stderr
    try:
        time.sleep = lambda s: None
        sys.stderr = open(os.devnull, 'w')
        _open = lambda *a, **k: Answer({'error': {'code': 'cirrussearch-too-busy-error'}})
        try:
            _search_commons('lion', True)
            raise AssertionError('a busy search was read as an empty one')
        except Busy:
            pass
        # the list of the species' videos still answers when the search does not
        sorted_list = {'query': {'pages': {'1': page(1, 'Listed.webm', size=mb, duration=9, **video)}}}
        _open = lambda url, *a, **k: Answer(sorted_list if 'categorymembers' in url
                                            else {'error': {'code': 'cirrussearch-too-busy-error'}})
        found, _, trouble = fetch_wikimedia_videos(['lion'], 'Panthera leo', 2)
        assert [v['title'] for v in found] == ['Listed.webm'] and trouble, (found, trouble)
        _open = real_open
        calls = []
        def refuse(req, timeout=0):
            calls.append(req.get_header('User-agent'))
            raise urllib.error.HTTPError(req.full_url, 429, 'Too many', {'Retry-After': '2'}, None)
        urllib.request.urlopen = refuse
        try:
            _http_get_json('https://commons.wikimedia.org/x')
            raise AssertionError('error 429 went unseen')
        except Busy:
            pass
        assert len(calls) == 1 + len(RETRY_WAITS)
        assert not re.search(r'ant|mod|colon', calls[0], re.IGNORECASE), f'the mod is named to websites: {calls[0]}'
    finally:
        sys.stderr.close()
        _open, time.sleep, urllib.request.urlopen, sys.stderr = real_open, real_sleep, real_urlopen, real_err

    # 5. The Internet Archive: tags are one word, the sharp original is taken, its licence is read
    assert 'subject:synceruscaffer' in archive_query('Syncerus caffer')
    assert _archive_names('buffalo', taxon('Syncerus caffer', 'African Buffalo', '', 1)) == ['Syncerus caffer', 'African Buffalo']
    clip = {'metadata': {'identifier': 'Flickr-1', 'title': 'Buffalo', 'creator': 'A. Person',
                         'licenseurl': 'https://creativecommons.org/licenses/by-sa/2.0/'},
            'files': [{'name': 'a b.mov', 'height': '720', 'size': str(19 * mb), 'length': '35.52', 'source': 'original'},
                      {'name': 'a b.mp4', 'height': '360', 'size': str(3 * mb), 'length': '35.55'},
                      {'name': 'huge.avi', 'height': '1080', 'size': str(900 * mb)}, {'name': 'thumb.jpg', 'height': '90'}]}
    got = parse_archive_item(clip)
    assert got and got['url'].endswith('/Flickr-1/a%20b.mov') and got['license'] == 'CC BY-SA 2.0', got
    assert parse_archive_item({'metadata': {'identifier': 'Flickr-2'}, 'files': clip['files'][2:]}) is None

    # 6. Google Drive's links, and no AI clip without a key
    assert parse_drive_target('https://drive.google.com/file/d/1AbCdEfGhIjKlMnOpQr/view') == ('file_id', '1AbCdEfGhIjKlMnOpQr')
    assert parse_drive_target('cheetah sprint') == ('query', 'cheetah sprint')

    # 7. The board shows whole pictures
    with tempfile.TemporaryDirectory(prefix='ref_fetch_test_') as td:
        tall = Path(td) / 'tall.jpg'
        Image.new('RGB', (600, 1200), (200, 160, 90)).save(tall)
        with Image.open(make_reference_board([tall] * 4, Path(td) / 'board.png', title='test')) as board:
            assert board.width > 1400 and board.height > 750, board.size

    print('ref_fetch.py --self-test PASSED')
    return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('query', nargs='?', help='the animal, or the animal and what it does; scientific names are surest')
    parser.add_argument('--out', help='folder for the files (default: references/footage/<search>)')
    parser.add_argument('--photos', type=int, default=6)
    parser.add_argument('--videos', type=int, default=2)
    parser.add_argument('--get', metavar='TITLE', help='one more video, by its name in the list of a search before')
    parser.add_argument('--sources', default='wikimedia,inat,archive', help='which sites: wikimedia, inat, archive (default: all)')
    parser.add_argument('--board', default='reference_board.png', help='name of the picture board; empty for none')
    parser.add_argument('--cols', type=int, default=3, help='pictures in a row on the board')
    parser.add_argument('--drive', metavar='SEARCH_OR_ID', help='files from Google Drive instead')
    parser.add_argument('--max-files', type=int, default=5, help='most files to take with --drive')
    parser.add_argument('--veo', metavar='PROMPT', help='an AI clip instead (needs GEMINI_API_KEY)')
    parser.add_argument('--seconds', type=int, default=6, help='length of the --veo clip')
    parser.add_argument('--self-test', action='store_true')
    args = parser.parse_args(argv)
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding='utf-8', errors='replace')

    if args.self_test:
        return _self_test()
    subject = args.query or args.drive or args.veo
    if not subject:
        parser.error('say which animal, or use --drive, --veo or --self-test')
    out = Path(args.out) if args.out else FOOTAGE / (re.sub(r'\W+', '_', subject.lower()).strip('_')[:60] or 'search')

    if args.drive:
        files = fetch_drive(args.drive, out, max_files=args.max_files)
        print(f'{len(files)} file(s) from Google Drive in {out}')
        imgs = [f for f in files if f.suffix.lower() in _IMAGE_EXTS]
        if imgs and args.board:
            print(f'Board: {make_reference_board(imgs, out / args.board, title=args.drive, cols=args.cols)}')
        return 0
    if args.veo:
        clip = fetch_veo(args.veo, out, seconds=args.seconds)
        if clip:
            print(f'AI clip, not a real animal: {clip}')
        return 0 if clip else 1

    if args.get:
        try:
            v = fetch_one_video(args.get, out)
        except Busy as exc:
            print(f'BUSY; try again in a few minutes: {exc}', file=sys.stderr)
            return 2
        print(f'Video: {out / v["filename"]}  {v["seconds"]} s, {v["height"]}p, {v["size"] / 1048576:.1f} MB, {v["license"]}')
        return 0

    res = fetch_references(args.query, out, photos=args.photos, videos=args.videos, sources=args.sources.split(','),
                           board_name=args.board, cols=args.cols)
    print(f'Animal: {res["animal"] or "no animal of that name on iNaturalist"}')
    print(f'{len(res["photos"])} of {args.photos} photos, {len(res["videos"])} of {args.videos} videos in {res["out_dir"]}')
    if res['board']:
        print(f'Board: {res["board"]}')
    for v in res['videos']:
        print(f'Video: {v["filename"]}  {v["seconds"]} s, {v["height"]}p, {v["size"] / 1048576:.1f} MB, {v["license"]}')
    if res['more_videos']:
        print(f'{len(res["more_videos"])} more videos (all in sources.json); bring one with --get "<name>":')
        for v in res['more_videos'][:25]:
            print(f'  {v["seconds"]:6.1f} s  {v["height"]}p  {v["get"]}' + (f'  ({v["title"]})' if v['get'] != v['title'] else ''))
    if res['archive_not_looked_at']:
        print(f'{res["archive_not_looked_at"]} more in the Internet Archive were not looked at (more come with --videos <n>)')
    short = len(res['photos']) < args.photos or len(res['videos']) < args.videos
    if res['too_big'] and len(res['videos']) < args.videos:
        print(f'Too big even as the smallest copy: {", ".join(res["too_big"])}')
    for b in res['busy']:
        print(f'{"BUSY, not empty; try again in a few minutes" if short else "Busy, but there was enough"}: {b}',
              file=sys.stderr)
    for e in res['errors']:
        print(f'Failed: {e}', file=sys.stderr)
    # a script calling this must be able to tell "the site was busy" from "there is nothing"
    return 2 if short and res['busy'] else 0 if res['photos'] or res['videos'] else 1


if __name__ == '__main__':
    raise SystemExit(main())
