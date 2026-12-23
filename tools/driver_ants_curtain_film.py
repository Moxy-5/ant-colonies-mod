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
                     'slots': data.get('slots', []), 'roots': data.get('roots', []), 'motion': data.get('motion', {}), 'walks': data.get('walks', []), 'room': data.get('room'), **more}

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


def film(show, out, seconds, moment, words=None, fps=30):
    """moment(t) -> (act, arg, [camera]); words(t) -> a line at the lower edge."""
    out = Path(out)
    out.parent.mkdir(parents=True, exist_ok=True)
    ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', str(fps), '-i', '-', '-c:v', 'libx264', '-crf', '19', '-preset', 'medium',
                           '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(out)], stdin=subprocess.PIPE)
    f = cf.font(22)
    for i in range(round(seconds * fps)):
        t = i / fps
        j = show.jpegs(*moment(t))[0]
        w = words(t) if words else None
        if w:
            im = Image.open(io.BytesIO(j)).convert('RGB')
            if im.size != tuple(show.size):
                im = im.resize(show.size, Image.LANCZOS)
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


def still(out, n=None, views=VIEWS, t=1.0, size=(960, 640), **more):
    data = json.loads(DATA.read_text(encoding='utf-8'))
    with Show(data, size, ss=2, **more) as s:
        lamp = {'lamp': [.6, 1.9, 3.2, 8]}
        ims = [s.pictures('day', {'t': t, 'n': n or len(data['slots'])}, [dict(v, **lamp)])[0].resize(size, Image.LANCZOS) for v in views.values()]
    sheet(ims, out)


if __name__ == '__main__':
    what = sys.argv[1]
    if what == 'still':
        still(sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else None)
