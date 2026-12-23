"""The film of the driver ants' fight with the king baboon spider (docs/plans/driver-ants-fights/tarantula.md).

    python tools/fight_tarantula.py list
    python tools/fight_tarantula.py film [OUT.mp4] [shot,shot | all] [width] [fps]        1280 wide and 60 a second when not told; a quick draft: film x.mp4 all 640 20
    python tools/fight_tarantula.py stills OUT.jpg [shot,shot | all] [n] [width]          n pictures of every shot on one sheet (3 of 640)
    python tools/fight_tarantula.py at OUT.jpg SHOT second [second ...] [w=960]           these moments (seconds since the shot began)
    python tools/fight_tarantula.py near OUT.jpg SHOT second X,Y,Z X,Y,Z [fov]            another camera on that moment: from, to (world blocks); several moments: 1.2,1.3,1.4; 640 wide
    python tools/fight_tarantula.py check [shot,shot | all]                               bodies in each other, feet that slide, who is under the ground

The land and the player: fight_tarantula_site.js. The kit: march_moments/_tarantula.py. The shots, the cameras and the light: march_moments/_tarantula_shots.py.
At most two browsers at a time: the computer is shared."""
import contextlib
import importlib
import io
import json
import math
import os
import shutil
import subprocess
import sys
import tempfile
import time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
sys.path[:0] = [str(TOOLS), str(TOOLS / 'march_moments')]
from PIL import Image, ImageDraw  # noqa: E402

import _tarantula as tk  # noqa: E402

OUT = TOOLS.parent / 'Blockbench' / 'Driver-ant-films' / 'films' / 'fight_tarantula.mp4'
BROWSERS, BAKERS = 2, 5
LIST = os.environ.get('FIGHT_SHOTS', '_tarantula_shots')               # another list of shots: FIGHT_SHOTS=_tarantula_board_shots (the storyboard)
ACTS = {}


def act(name):
    """A module of march_moments with act() -> something with .actors and .pose_at(t) -> {label: pose}; a label that is not told is not there."""
    if name not in ACTS:
        ACTS[name] = importlib.import_module(name).act()
    return ACTS[name]


def shots(only=None):
    L = importlib.import_module(LIST).SHOTS
    return [s for s in L if not only or s['name'] in only]


def site():
    return importlib.import_module(LIST).SITE


def bake(job):
    """A shot (its number in the list) as numbers: every actor in every picture, and the camera."""
    name, times, fps, out, cam = job
    shot = shots([name])[0]
    a = act(shot['act'])
    if hasattr(a, 'open'):
        a.open(name)
    tracks, look, kinds = {}, [], {}
    for i, t in enumerate(times):
        T = shot['t0'] + t * shot.get('rate', 1.0)
        poses = a.pose_at(T)
        for x in a.actors:
            if x.label not in poses:
                if x.label in tracks:
                    tracks[x.label]['at'].append(None)
                    tracks[x.label]['frames'].append({})
                continue
            at, bones = tk.frame_of(x, poses[x.label])
            o = tracks.setdefault(x.label, {'kind': x.name, 'clip': x.label, 'from': i, 'bright': getattr(x, 'bright', 1), 'at': [], 'frames': []})
            o['at'].append(at)
            o['frames'].append(bones)
            kinds.setdefault(x.name, x)
        c = dict(shot['cam'](t, a))
        c.setdefault('light', shot.get('light', .9))
        for k in ('fill', 'moon', 'sun', 'beam', 'expo', 'haze', 'moonsize'):
            if k in shot:
                c.setdefault(k, shot[k])
        for k in ('light', 'fill', 'expo', 'beam'):
            if isinstance(c.get(k), (tuple, list)):
                c[k] = c[k][0] + (c[k][1] - c[k][0]) * t / shot['seconds']
        if cam:
            c.update(cam)
        look.append(c)
    n, poses, room = {}, {}, {}
    for l, o in tracks.items():
        while o['at'] and o['at'][-1] is None:
            o['at'].pop()
            o['frames'].pop()
        poses.setdefault(o['kind'], {})[l] = {'seconds': 1.0, 'loop': False, 'frames': o.pop('frames')}
        room[o['kind']] = room.get(o['kind'], 0) + 1
    d = {'models': {k: tk.stage_model(x) for k, x in kinds.items()}, 'poses': poses, 'room_for': room, 'site': site(),
         'shot': {'fps': fps, 'clock': shot['t0'], 'actors': list(tracks.values()), 'look': look}}
    Path(out).write_text(json.dumps(d, separators=(',', ':')), encoding='utf-8')
    return out, len(tracks)


@contextlib.contextmanager
def turn():
    """Waits for one of the BROWSERS places: never more browsers than that at a time, whoever films."""
    import msvcrt
    files = [open(Path(tempfile.gettempdir()) / f'fight_tarantula_browser_{i}.lock', 'a+') for i in range(BROWSERS)]
    mine = None
    while mine is None:
        for f in files:
            try:
                f.seek(0)
                msvcrt.locking(f.fileno(), msvcrt.LK_NBLCK, 1)
                mine = f
                break
            except OSError:
                pass
        else:
            time.sleep(.3)
    try:
        yield
    finally:
        mine.seek(0)
        msvcrt.locking(mine.fileno(), msvcrt.LK_UNLCK, 1)
        for f in files:
            f.close()


def stage(size, ss, data):
    from moving_house_stage_test import Stage
    s = Stage(size, ss, more=['fight_tarantula_site.js'], kinds=())
    d = json.loads(Path(data).read_text(encoding='utf-8'))
    s.data.update(models=d['models'], poses=d['poses'], room_for=d['room_for'], site=d['site'], shot=d['shot'])
    return s


def draw(job):
    """One baked shot: to pictures (out None: their bytes) or into a little film."""
    data, size, ss, fps, out, n = job
    t0 = time.time()
    with turn(), stage(size, ss, data) as s:
        s.eval('FIGHT.open()')
        if out is None:
            return [s.jpeg(f'FIGHT.frame({i})') for i in range(n)]
        ff = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'image2pipe', '-framerate', str(fps), '-c:v', 'mjpeg', '-i', '-', '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '14',
                               '-pix_fmt', 'yuv420p', str(out)], stdin=subprocess.PIPE)
        for i in range(n):
            ff.stdin.write(s.jpeg(f'FIGHT.frame({i})'))
        ff.stdin.close()
        ff.wait()
    return round(time.time() - t0, 1)


def pictures(jobs, w=960, ss=1.5):
    """jobs: [(shot, [seconds], another camera or None)] -> [(shot, second, picture)]"""
    tmp = Path(tempfile.mkdtemp(prefix='fight_'))
    try:
        L = [(n, ts, 60, str(tmp / f'{i}.json'), cam) for i, (n, ts, cam) in enumerate(jobs)]
        with ProcessPoolExecutor(min(BAKERS, len(L))) as ex:
            list(ex.map(bake, L))
        with ProcessPoolExecutor(min(BROWSERS, len(L))) as ex:
            out = list(ex.map(draw, [(l[3], (w, w * 9 // 16), ss, 60, None, len(l[1])) for l in L]))
        return [(l[0], t, Image.open(io.BytesIO(b)).convert('RGB')) for l, bs in zip(L, out) for t, b in zip(l[1], bs)]
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def sheet(ims, out, cols=None, quality=90, words=True):
    cols = cols or min(len(ims), 3 if len(ims) != 4 else 2)
    w, h = ims[0][2].size
    s = Image.new('RGB', (w * cols, h * -(-len(ims) // cols)))
    for i, (n, t, im) in enumerate(ims):
        if words:
            ImageDraw.Draw(im).text((6, 4), f'{n} {t:.2f}', fill=(255, 255, 255))
        s.paste(im, (w * (i % cols), h * (i // cols)))
    s.save(out, quality=quality)
    print(out)


def film(out, only=None, w=1280, fps=60, crf=21):
    L = shots(only)
    tmp = Path(tempfile.mkdtemp(prefix='fight_film_'))
    try:
        jobs = [(s['name'], [i / fps for i in range(round(s['seconds'] * fps))], fps, str(tmp / f'{i:02d}.json'), None) for i, s in enumerate(L)]
        t0 = time.time()
        order = sorted(range(len(L)), key=lambda i: -L[i]['seconds'])
        with ProcessPoolExecutor(BROWSERS) as rx, ProcessPoolExecutor(min(BAKERS, len(L))) as ex:
            drawn = []
            for i, (f, n) in zip(order, ex.map(bake, [jobs[i] for i in order])):
                print(f'{time.time() - t0:6.0f} s  {L[i]["name"]}: {n} actors baked', flush=True)
                drawn.append((L[i]['name'], rx.submit(draw, (f, (w, w * 9 // 16), 1.5 if w >= 1000 else 1.25, fps, str(tmp / f'{i:02d}.mp4'), len(jobs[i][1])))))
            for n, r in drawn:
                print(f'{time.time() - t0:6.0f} s  {n}: drawn in {r.result()} s', flush=True)
        (tmp / 'list.txt').write_text(''.join(f"file '{(tmp / f'{i:02d}.mp4').as_posix()}'\n" for i in range(len(L))), encoding='utf-8')
        Path(out).parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', str(tmp / 'list.txt'), '-c:v', 'libx264', '-preset', 'slow', '-crf', str(crf), '-maxrate', '3200k', '-bufsize', '7M',
                        '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(out)], check=True)
        print(out, round(Path(out).stat().st_size / 1e6, 1), 'MB', round(sum(s['seconds'] for s in L), 1), 's')
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def names(a):
    return None if not a or a == 'all' else a.split(',')


if __name__ == '__main__':
    a = sys.argv[1:]
    if a and a[0] == 'list':
        t = 0
        for s in shots():
            print(f"{t:6.1f}  {s['name']:14s} {s['seconds']:4.1f} s  {s['act']} from {s['t0']}   {s.get('words', '')}")
            t += s['seconds']
        print(f'{t:6.1f}  the end')
    elif a and a[0] == 'film':
        film(a[1] if len(a) > 1 else OUT, names(a[2]) if len(a) > 2 else None, int(a[3]) if len(a) > 3 else 1280, int(a[4]) if len(a) > 4 else 60)
    elif a and a[0] == 'stills':
        n = int(a[3]) if len(a) > 3 else 3
        sheet(pictures([(s['name'], [s['seconds'] * (i + .5) / n for i in range(n)], None) for s in shots(names(a[2]) if len(a) > 2 else None)], int(a[4]) if len(a) > 4 else 640), a[1], n if n < 5 else 4)
    elif a and a[0] == 'at':
        w = next((int(v[2:]) for v in a if v.startswith('w=')), 960)
        sheet(pictures([(a[2], [float(v) for v in a[3:] if '=' not in v], None)], w), a[1])
    elif a and a[0] == 'near':
        cam = {'from': [float(v) for v in a[4].split(',')], 'to': [float(v) for v in a[5].split(',')], 'fov': float(a[6]) if len(a) > 6 else 30}
        sheet(pictures([(a[2], [float(v) for v in a[3].split(',')], cam)], 640), a[1])
    elif a and a[0] == 'check':
        importlib.import_module('_tarantula_check').check([s for s in shots(names(a[1]) if len(a) > 1 else None)], act)
    else:
        raise SystemExit(__doc__)
