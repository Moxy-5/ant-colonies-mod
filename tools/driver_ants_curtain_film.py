"""Films and pictures of the living curtain (tools/driver_ants_curtain.py; docs/plans/driver-ants-game/curtain.md): it draws curtain.json as the
game can draw it: the chosen models in their own colours, Minecraft's own light on them, in a room dug out under a tree.

    python tools/driver_ants_curtain_film.py still OUT.jpg [n]             the curtain from four places
    python tools/driver_ants_curtain_film.py day|thickness|close|dusk|drop   one film into Blockbench/Driver-ant-films/films/
"""
import os
import base64
import io
import json
import math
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
                     'slots': data.get('slots', []), 'roots': data.get('roots', []), 'motion': data.get('motion', {}), 'walks': data.get('walks', {}), 'counts': data.get('counts', [100, 250, 500, 1000]), 'room': data.get('room'), **more}

    def __enter__(self):
        self.tmp = tempfile.mkdtemp(prefix='curtain_')
        html = (TOOLS / 'driver_ants_curtain_page.html').read_text(encoding='utf-8')
        parts = {'/*THREE*/': (TOOLS / 'vendor/three.min.js').read_text(encoding='utf-8'), '/*DATA*/0': json.dumps(self.data, separators=(',', ':'))}
        for tag, name in (('/*ROOM*/', 'driver_ants_curtain_room.js'), ('/*ACTS*/', 'driver_ants_curtain_acts.js'), ('/*DROP*/', 'driver_ants_curtain_drop.js'), ('/*DUSK*/', 'driver_ants_curtain_dusk.js')):
            parts[tag] = '' if os.environ.get('CURTAIN_PLAIN') and tag in ('/*DROP*/', '/*DUSK*/') else (TOOLS / name).read_text(encoding='utf-8')     # (plain: without the two scenes)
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
        try:
            self.b.close()
        except subprocess.TimeoutExpired:               # (it can hang when several run side by side: our own one, so it may be ended)
            subprocess.run(['taskkill', '/T', '/F', '/PID', str(self.b.proc.pid)], capture_output=True)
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
                           '-c:v', 'libx264', '-crf', '23', '-preset', 'medium',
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


DAY = [(0, [.9, 1.45, 5.9], [0, 1.0, 0], 34), (2.0, [.9, 1.45, 5.75], [0, 1.0, 0], 34), (8.5, [-.35, 1.25, 2.6], [0, 1.02, 0], 42), (13.0, [-.25, 1.10, 1.62], [0, 1.00, 0], 46),
       (16.5, [-.08, 1.05, 1.48], [.03, .95, 0], 46)]


def data_():
    return json.loads(DATA.read_text(encoding='utf-8'))


def turned(q, v):
    x, y, z, w = q
    m = [[1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)], [2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)],
         [2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)]]
    return [sum(a * b for a, b in zip(r, v)) for r in m]


def middle(d, s):
    u = d['unit'][s['size']]
    return [a + b for a, b in zip(s['at'], turned(s['turn'], [0, 3 * u, u]))]


def worth_a_look(d):
    """For the close film, whatever the curtain has grown to be: the end of the most lonely thin chain, a stretch of chain in front, and a soldier in front, with a grub near her if there is one."""
    sl = d['slots']
    mid, held = [middle(d, s) for s in sl], {h for s in sl for h in s['holds']}

    def alone(i):                                       # how few there are round the lowest three of a chain
        few, k = 0, i
        for _ in range(3):
            few += sum(math.dist(mid[k], m) < .16 for m in mid)
            up = [h for h in sl[k]['holds'] if mid[h][1] > mid[k][1] + .06 and math.dist(mid[h], mid[k]) < .26]
            if not up:
                return 99
            k = max(up, key=lambda h: mid[h][1] - 2 * abs(mid[h][0] - mid[k][0]))
        lower = sum(m[1] < mid[i][1] + .03 and math.hypot(m[0] - mid[i][0], (m[2] - mid[i][2]) * .5) < .16 for m in mid) - 1     # (she herself)
        return few + 6 * lower + 10 * max(0, -mid[i][2] - .05)
    bars = [[(a + b) / 2 for a, b in zip(q['from'], q['to'])] for q in d['roots']]

    def barred(p, up=.25, wide=.09):                    # a root between her and us
        return sum(b[2] > p[2] - .04 and abs(b[0] - p[0]) < wide and -.12 < b[1] - p[1] < up for b in bars)
    ends = [i for i, s in enumerate(sl) if i not in held and s['size'] == 'medium' and s['pose'] not in ('roof', 'roof_b') and mid[i][1] < 1.35 and mid[i][2] > -.15]
    lone = min(ends, key=lambda i: alone(i) + 6 * barred(mid[i], .3))                           # the end of the loneliest long chain

    def free(i):                                        # nobody lower beside her, nobody before her
        lower = sum(m[1] < mid[i][1] + .03 and math.hypot(m[0] - mid[i][0], (m[2] - mid[i][2]) * .5) < .12 for m in mid) - 1
        before = sum(m[2] > mid[i][2] + .03 and math.hypot(m[0] - mid[i][0], m[1] - mid[i][1]) < .1 for m in mid)
        return 3 * lower + 2 * before + .2 * sum(math.dist(mid[i], m) < .15 for m in mid) + 6 * barred(mid[i], .3)
    end = min((i for i in ends if math.dist(mid[i], mid[lone]) > .3), key=free)

    def front(i):
        return turned(sl[i]['turn'], [0, 1, 0])[2]
    grubs = [m for m, s in zip(mid, sl) if s['size'] == 'grub']

    def shown(i):                                       # a soldier: out in front, her head clear, a grub not far
        head = turned(sl[i]['turn'], [0, 0, -1])
        nose = [a + b * .16 for a, b in zip(mid[i], head)]
        hidden = sum(m[2] > nose[2] and math.hypot(m[0] - nose[0], m[1] - nose[1]) < .10 for m in mid)
        return hidden * .6 + 2 * barred(nose, .12, .12) - front(i) * 1.5 - sl[i]['open'][d['counts'].index(1000)] + .8 * min([math.dist(g, mid[i]) for g in grubs] + [1]) + (0 if .8 < mid[i][1] < 1.6 else 2)
    soldier = min((i for i, s in enumerate(sl) if s['size'] == 'soldier'), key=shown)
    return end, mid[end], mid[lone], [a + .10 * b for a, b in zip(mid[soldier], turned(sl[soldier]['turn'], [0, 0, -1]))]


def moments(name, n):
    """What each film shows at second t: (act, what it is told, [camera]), and the words."""
    if name == 'close':                                 # one joins; how they hold on; a soldier
        n = min(n, 1000)                                # (the young nest's curtain: there one sees single ants best; the last shot is the great one, down at the queen)
        d = data_()
        d['slots'] = d['slots'][:n]
        end, e, g, f = worth_a_look(d)
        side = 1 if e[0] > 0 else -1

        def moment(t):
            if t >= 21:
                return 'day', {'t': t, 'n': 2000}, [way([(21, [-.62, .74, 1.02], [-.05, .40, .02], 40), (28, [.30, .60, .92], [.12, .36, .02], 40)], t)]
            told = {'t': t, 'n': n, 'joins': end, 't0': -.5, 'side': [side * .5, 0, .86], 'shiver': {'t': 16.4, 'at': [f[0], f[1], f[2] + .3]}}
            if t < 8:
                k = way([(0, [e[0] + side * .22, e[1] + .62, e[2] + .86], [e[0], e[1] + .55, e[2]], 40), (4.2, [e[0] + side * .16, e[1] + .12, e[2] + .62], [e[0], e[1] + .06, e[2]], 38),
                         (8, [e[0] + side * .10, e[1] - .02, e[2] + .50], [e[0], e[1] + .03, e[2]], 36)], t)
            elif t < 14:
                q = .06 if g[0] > 0 else -.06           # up along the long chain
                k = way([(8, [g[0] * .9, g[1] + .05, g[2] + .58], [g[0] - q, g[1] + .06, g[2]], 36), (14, [g[0] * .93, g[1] + .30, g[2] + .46], [g[0] - q * .5, g[1] + .28, g[2]], 36)], t)
            else:
                k = way([(14, [f[0] - .22, f[1] + .10, f[2] + .62], [f[0], f[1], f[2]], 38), (21, [f[0] + .10, f[1] + .02, f[2] + .46], [f[0], f[1] - .02, f[2]], 38)], t)
            return 'close', told, [k]
        return 28.0, moment, lambda t: ('One more joins: down over the others, and she hooks on at the end' if t < 8 else
                                        "They hold on by the claws of their feet" if t < 14 else 'Soldiers hang on the outside' if t < 16.4 else 'Somebody comes near: they tremble, and the soldiers open their jaws' if t < 21 else
                                        'The great curtain reaches down to the queen, and some lie on her back')
    if name == 'day':                                   # somebody comes close: the curtain feels it, and a shiver goes through; at the end down to the queen
        keys = DAY + [(20.5, [-.30, .80, 1.30], [.0, .62, 0], 42), (25, [-.62, .62, 1.16], [.02, .42, 0], 42)]      # and down to the queen
        return 25.0, lambda t: ('day', {'t': t, 'n': n, 'shiver': {'t': 13.2, 'at': [-.25, 1.1, .8]}}, [way(keys, t)]), lambda t: 'Somebody comes near: a shiver, and the soldiers open their jaws' if 13.0 < t < 17.5 else None
    if name == 'thickness':                             # the same curtain from 100 to 2,000 ants: each alone, far and near, then four together
        ns, each = (100, 250, 500, 1000, 2000), 5.6

        def moment(t):
            if t < each * 5:
                i = int(t / each)
                u = t - i * each
                k = ease((u - 1.2) / 3.4)
                c = way([(0, [.7, 1.25, 4.1], [0, .98, 0], 42), (2.4, [.62, 1.25, 3.9], [0, .98, 0], 42), (4.8, [.35, 1.1, 2.1], [0, 1.02, 0], 44), (5.6, [.32, 1.1, 2.0], [0, 1.02, 0], 44)], u)
                return 'day', {'t': t, 'n': ns[i]}, [c]
            c = dict(way([(0, [.75, 1.25, 3.7], [0, .98, 0], 42), (8, [-.75, 1.25, 3.7], [0, .98, 0], 42)], t - each * 5))
            return [('day', {'t': t, 'n': k}, [c], f'{k:,} ants') for k in ns[1:]]
        return each * 5 + 8, moment, lambda t: f'{ns[int(t / each)]:,} ants' if t < each * 5 else None


def make(name, n=2000, size=(1280, 720), at=None, out=None):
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
