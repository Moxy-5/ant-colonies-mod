"""Films and pictures of the living curtain (tools/driver_ants_curtain.py; docs/plans/driver-ants-game/curtain.md): it draws curtain.json as the
game can draw it: the chosen models in their own colours, Minecraft's own light on them, in a room dug out under a tree.

    python tools/driver_ants_curtain_film.py still OUT.jpg [n]             the curtain from four places
    python tools/driver_ants_curtain_film.py day|thickness|close|dusk|drop   one film into Blockbench/Driver-ant-films/films/
"""
import base64
import io
import json
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402
import viewer_shot  # noqa: E402

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
FILMS = ROOT / 'Blockbench/Driver-ant-films/films'
CLIPS = ROOT / 'savanna/src/main/resources/assets/antcolonies/animations/entity'
UNIT = {k: v * da.SOLDIER_BLOCKS / da.SOLDIER_UNITS for k, v in da.SIZE.items()}


def model(name):
    b = da.Body(name, size=1.0)
    d = b.data()
    for out, src in zip(d['bones'], b.bones):
        out['pivot'], out['parent'], out['rotation'] = src['pivot'], src.get('parent'), src.get('rotation')
    d['unit'] = UNIT[name]
    return d


def clip_frames(name, wanted=('idle', 'walk'), k=40):
    """The game's own clips of an ant (tools/driver_ant_clips.py), as frames like the curtain's poses."""
    f = CLIPS / f'driver_ant_{name}.animation.json'
    out = {}
    clips = json.loads(f.read_text(encoding='utf-8'))['animations']
    for n in wanted:
        T = clips[n]['animation_length']
        fs = []
        for i in range(k):
            fs.append({b: [*r, *p] for b, (r, p, _) in cf.clip_pose(clips[n], T * i / k).items()})
        out[n] = {'seconds': T, 'loop': True, 'frames': fs}
    return out


class Show:
    """The page, open in a browser with no window."""

    def __init__(self, data, size=(1280, 720), ss=1, **more):
        self.size = size
        sizes = {}
        for s in data.get('slots', []):
            sizes[s['size']] = sizes.get(s['size'], 0) + 1
        room = {k: max(8, v * 4 + 40) for k, v in sizes.items()}
        room.update(more.pop('room_for', {}))
        room.setdefault('queen', 2)
        poses = dict(data['poses'], queen=clip_frames('queen'))
        for n in ('small', 'medium', 'soldier'):             # what they do on the ground
            poses[n] = dict(poses[n], **clip_frames(n, ('idle', 'walk', 'walk_fast'), 24))
        self.data = {'w': size[0], 'h': size[1], 'ss': ss, 'models': {n: model(n) for n in ('small', 'medium', 'soldier', 'grub', 'queen')}, 'poses': poses, 'room_for': room,
                     'slots': data.get('slots', []), 'roots': data.get('roots', []), 'motion': data.get('motion', {}), 'walks': data.get('walks', {}), 'room': data.get('room'), **more}

    def __enter__(self):
        self.tmp = tempfile.mkdtemp(prefix='curtain_')
        html = (TOOLS / 'driver_ants_curtain_page.html').read_text(encoding='utf-8')
        parts = {'/*THREE*/': (TOOLS / 'vendor/three.min.js').read_text(encoding='utf-8'), '/*DATA*/0': json.dumps(self.data, separators=(',', ':'))}
        for tag, name in (('/*ROOM*/', 'driver_ants_curtain_room.js'), ('/*ACTS*/', 'driver_ants_curtain_acts.js'), ('/*DROP*/', 'driver_ants_curtain_drop.js')):
            parts[tag] = (TOOLS / name).read_text(encoding='utf-8')
        for tag, text in parts.items():
            a, b = html.split(tag, 1)
            html = a + text + b
        page = Path(self.tmp) / 'stage.html'
        page.write_text(html, encoding='utf-8')
        self.b = viewer_shot.Browser(str(Path(self.tmp) / 'p'), f'{self.size[0]},{self.size[1]}', gpu=True)
        self.b.call('Page.navigate', url=page.as_uri())
        for _ in range(400):
            if self.b.evaluate("typeof window.shot==='function' && document.readyState==='complete'"):
                break
            time.sleep(.05)
        else:
            raise SystemExit('the page did not start: ' + str(self.b.evaluate('window.trouble||""')))
        self.b.call('Runtime.evaluate', expression='window.ready', awaitPromise=True, returnByValue=True)
        return self

    def __exit__(self, *_):
        self.b.close()
        for _ in range(20):                             # (the browser lets go of its files a moment after it has gone)
            shutil.rmtree(self.tmp, ignore_errors=True)
            if not Path(self.tmp).exists():
                break
            time.sleep(.25)

    def jpegs(self, act, arg, cams):
        return [base64.b64decode(s) for s in self.b.evaluate(f'shot({json.dumps(act)},{json.dumps(arg, separators=(",", ":"))},{json.dumps(cams)})')]

    def pictures(self, act, arg, cams):
        return [Image.open(io.BytesIO(j)).convert('RGB') for j in self.jpegs(act, arg, cams)]


def four(show, ms):
    """Four moments in one picture, each (act, told, cameras, words)."""
    w, h = show.size[0] // 2, show.size[1] // 2
    ims = [label(show.pictures(*m[:3])[0].resize((w, h), Image.LANCZOS), m[3]) for m in ms]
    im = Image.new('RGB', (w * 2, h * 2))
    for i, p in enumerate(ims):
        im.paste(p, (i % 2 * w, i // 2 * h))
    ImageDraw.Draw(im).line([(w, 0), (w, 2 * h)], fill=(20, 16, 13), width=4)
    ImageDraw.Draw(im).line([(0, h), (2 * w, h)], fill=(20, 16, 13), width=4)
    b = io.BytesIO()
    im.save(b, 'JPEG', quality=95)
    return b.getvalue()


def film(show, out, seconds, moment, words=None, fps=30):
    """moment(t) -> (act, arg, [camera]); words(t) -> a line at the lower edge."""
    out = Path(out)
    out.parent.mkdir(parents=True, exist_ok=True)
    ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', str(fps), '-i', '-', '-vf', f'scale={show.size[0]}:{show.size[1]}:flags=lanczos',
                           '-c:v', 'libx264', '-crf', '19', '-preset', 'medium',
                           '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(out)], stdin=subprocess.PIPE)
    f = cf.font(22)
    for i in range(round(seconds * fps)):
        t = i / fps
        m = moment(t)
        w = words(t) if words else None
        if isinstance(m, list):                         # several at once: four windows
            j = four(show, m)
            ff.stdin.write(j)
            continue
        j = show.jpegs(*m)[0]
        if w:
            im = Image.open(io.BytesIO(j)).convert('RGB')
            im = im if im.size == tuple(show.size) else im.resize(show.size, Image.LANCZOS)
            d = ImageDraw.Draw(im)
            h = show.size[1]
            d.rectangle([0, h - 36, 26 + d.textlength(w, font=f), h], fill=(20, 16, 13))
            d.text((13, h - 32), w, font=f, fill=(240, 232, 216))
            b = io.BytesIO()
            im.save(b, 'JPEG', quality=95)
            j = b.getvalue()
        ff.stdin.write(j)
    ff.stdin.close()
    if ff.wait():
        raise SystemExit('ffmpeg could not make the film')
    return out


def label(im, text):
    d, f = ImageDraw.Draw(im), cf.font(max(13, im.size[1] // 22))
    d.rectangle([3, 3, 11 + d.textlength(text, font=f), 6 + im.size[1] // 17], fill=(28, 26, 24))
    d.text((7, 3), text, font=f, fill=(240, 236, 228))
    return im


def pose_sheet(out, poses, missed, sizes=('medium', 'soldier', 'small')):
    """Every pose of every size, hanging head down: seen on her back and from her side."""
    w, h = 300, 340
    with Show({'poses': poses}, (w, h), room_for={'small': 4, 'medium': 4, 'soldier': 4, 'grub': 4}, bare=True) as s:
        rows = []
        for size in sizes:
            u = UNIT[size]
            for n, p in poses[size].items():
                ims = []
                for t in (0, p['seconds'] * .45):
                    c = [{'from': [x * 60 * u, .4 * u, z * 60 * u], 'to': [0, -.5 * u, 0], 'fov': 25, 'lamp': [1, 2, 3, 99]} for x, z in ((0, 1), (-1, 0))]
                    ims += s.pictures('one', {'size': size, 'pose': n, 't': t}, c)
                bad = {k: v for (a, b, k), v in missed.items() if a == size and b == n}
                rows.append([label(ims[0], f'{size} {n}' + (f' MISS {bad}' if bad else '')), *ims[1:]])
    cols = 3
    im = Image.new('RGB', (w * 4 * cols, h * ((len(rows) + cols - 1) // cols)))
    for i, r in enumerate(rows):
        for j, p in enumerate(r):
            im.paste(p, ((i % cols * 4 + j) * w, i // cols * h))
    im.save(out)
    print('missed:', missed or 'nothing')


DATA = ROOT / 'savanna/src/main/resources/assets/antcolonies/driver_ants/curtain.json'
VIEWS = {'far': {'from': [.9, 1.5, 6.0], 'to': [0, 1.05, 0], 'fov': 34}, 'mid': {'from': [-1.5, 1.35, 2.9], 'to': [0, 1.15, 0], 'fov': 40},
         'near': {'from': [.35, 1.15, 1.25], 'to': [.05, 1.15, 0], 'fov': 42}, 'under': {'from': [.7, .35, 1.4], 'to': [0, 1.0, 0], 'fov': 50}}


def sheet(ims, out, cols=2):
    w, h = ims[0].size
    im = Image.new('RGB', (w * cols, h * ((len(ims) + cols - 1) // cols)))
    for i, p in enumerate(ims):
        im.paste(p, (i % cols * w, i // cols * h))
    im.save(out, quality=92)


def still(out, n=None, views=None, t=1.0, size=(960, 640), **more):
    data, views = json.loads(DATA.read_text(encoding='utf-8')), views or VIEWS
    with Show(data, size, ss=2, **more) as s:
        lamp = {'lamp': LAMP}
        ims = [s.pictures('day', {'t': t, 'n': n or len(data['slots'])}, [dict(v, **lamp)])[0].resize(size, Image.LANCZOS) for v in views.values()]
    sheet(ims, out)


LAMP = [-1.2, 2.4, 3.0, 18]


def ease(x):
    x = min(1.0, max(0.0, x))
    return x * x * (3 - 2 * x)


def way(keys, t):
    """A camera on its way: keys (second, from, to, fov), a smooth curve through them (each stretch leaves as the last one came in)."""
    ks = [(k[0], [*k[1], *k[2], k[3]]) for k in keys]
    if t <= ks[0][0]:
        v = ks[0][1]
    elif t >= ks[-1][0]:
        v = ks[-1][1]
    else:
        i = max(j for j in range(len(ks) - 1) if ks[j][0] <= t)
        (a, p), (b, q) = ks[i], ks[i + 1]

        def slope(j):
            if j in (0, len(ks) - 1):
                return [0.0] * 7
            (x, u), (y, w) = ks[j - 1], ks[j + 1]
            return [(n - m) / (y - x) for m, n in zip(u, w)]
        h, m0, m1 = b - a, slope(i), slope(i + 1)
        x = (t - a) / h
        v = [(2 * x ** 3 - 3 * x * x + 1) * p[k] + (x ** 3 - 2 * x * x + x) * h * m0[k] + (3 * x * x - 2 * x ** 3) * q[k] + (x ** 3 - x * x) * h * m1[k] for k in range(7)]
    return {'from': v[:3], 'to': v[3:6], 'fov': v[6], 'lamp': LAMP}


DAY = [(0, [.9, 1.45, 5.9], [0, 1.0, 0], 34), (2.0, [.9, 1.45, 5.75], [0, 1.0, 0], 34), (8.5, [-.35, 1.30, 2.6], [0, 1.12, 0], 40), (13.0, [-.22, 1.22, 1.22], [0, 1.18, 0], 44),
       (18.5, [.36, 1.12, .86], [.06, 1.10, .05], 44), (22.0, [.40, 1.10, .80], [.10, 1.08, .05], 44)]


def data_():
    return json.loads(DATA.read_text(encoding='utf-8'))


def moments(name, n):
    """What each film shows at second t: (act, what it is told, [camera])."""
    if name == 'day':                                   # somebody comes close: at 12 s the curtain feels it, and a shiver goes through
        return 22.0, lambda t: ('day', {'t': t, 'n': n, 'shiver': {'t': 13.2, 'at': [-.25, 1.2, .7]}}, [way(DAY, t)]), None


    if name == 'thickness':                             # the same curtain with 100, 250, 500 and 1,000 ants: each alone, far and near, then all four
        ns, each = (100, 250, 500, 1000), 6.0

        def moment(t):
            if t < each * 4:
                i = int(t / each)
                u = t - i * each
                k = ease((u - 1.2) / 3.4)
                c = way([(0, [.7, 1.3, 3.9], [0, 1.02, 0], 38), (1.2, [.62, 1.3, 3.7], [0, 1.02, 0], 38), (4.8, [.3, 1.2, 1.45], [0, 1.2, 0], 42), (6, [.27, 1.2, 1.38], [0, 1.2, 0], 42)], u)
                return 'day', {'t': t, 'n': ns[i]}, [c]
            c = dict(way([(0, [.75, 1.3, 3.3], [0, 1.02, 0], 38), (8, [-.75, 1.3, 3.3], [0, 1.02, 0], 38)], t - each * 4))
            return [('day', {'t': t, 'n': k}, [c], f'{k:,} ants') for k in ns]
        return each * 4 + 8, moment, lambda t: f'{ns[int(t / each)]:,} ants' if t < each * 4 else None


def make(name, n=1000, size=(1280, 720), at=None, out=None):
    seconds, moment, words = moments(name, n)
    with Show(data_(), size, ss=1.5) as s:
        if at:                                          # only some moments, on one sheet
            def one(t):
                m = moment(t)
                p = Image.open(io.BytesIO(four(s, m))) if isinstance(m, list) else s.pictures(*m)[0]
                return label(p.convert('RGB').resize((size[0] // 2, size[1] // 2), Image.LANCZOS), f'{t:g} s')
            sheet([one(t) for t in at], out, 3)
        else:
            film(s, out or FILMS / f'curtain_{name}.mp4', seconds, moment, words)


if __name__ == '__main__':
    what = sys.argv[1]
    if what == 'still':
        still(sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else None)
    elif what == 'moments':                             # moments day OUT.jpg 0 2 4 ...
        make(sys.argv[2], at=[float(v) for v in sys.argv[4:]], out=sys.argv[3])
    else:
        make(what, out=sys.argv[2] if len(sys.argv) > 2 else None)
