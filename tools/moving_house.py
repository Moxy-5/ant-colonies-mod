"""The film of a driver ant colony that moves house, and the march's test reel (docs/plans/marching.md).

    python tools/moving_house.py film [OUT.mp4]            the film (every shot in its own browser, some at a time)
    python tools/moving_house.py test [OUT.mp4]            the test reel: the same march at other speeds, sizes and grounds
    python tools/moving_house.py cricket [OUT.mp4]         a raid catches a field cricket and marches home with the pieces
    python tools/moving_house.py moments [OUT.mp4]         little scenes that did not fit into the film
    python tools/moving_house.py NAME [OUT.mp4]            a film whose shots are in tools/fights/NAME.js (locust: the hunt of the savanna locust)
    python tools/moving_house.py film OUT.mp4 shot,shot    only these shots
    python tools/moving_house.py stills OUT.jpg film|test|cricket|moments [shot,shot] [n] [width]     n pictures of every shot on one sheet

The land is moving_house_world.js, the march march.js, the bodies march_play.js, who comes when and the shots moving_house_story.js."""
import importlib
import io
import json
import os
import subprocess
import sys
import tempfile
import shutil
import time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

TOOLS = Path(__file__).resolve().parent
FILMS = TOOLS.parent / 'Blockbench' / 'Driver-ant-films' / 'films'
FPS = 60
MORE = ['march_play.js', 'moving_house_story.js']
FIGHTS = {p.stem: p for p in sorted((TOOLS / 'fights').glob('*.js'))}        # films with a file of their own
AT_ONCE = int(os.environ.get('AT_ONCE', 5))         # browsers at the same time


def kit(name):
    """The file of what is hunted: march_moments/_cricket.py for cricket_cut or cricket_hind_l."""
    return TOOLS / 'march_moments' / f"_{name.split('_')[0]}.py"


def room(kind):
    """How many of a kind there can be at once, where its kit says so (ROOM = {'armored_drop': 150})."""
    if not kit(kind).exists():
        return None
    import march_moments  # noqa: F401  (it knows the way there)
    return getattr(importlib.import_module(kit(kind).stem), 'ROOM', {}).get(kind)


def moments(names):
    """These little scenes made by hand (march_moments.py NAME data), worked out once and kept beside this machine's other temporary files."""
    keep = Path(tempfile.gettempdir()) / 'march_moments_data'
    keep.mkdir(exist_ok=True)
    out, work = {}, []
    for n in sorted({n.rstrip('~') for n in names}):
        src, f = TOOLS / 'march_moments' / f'{n}.py', keep / f'{n}.json'
        if not f.exists() or f.stat().st_mtime < max(p.stat().st_mtime for p in (src, *src.parent.glob(kit(n).stem + '*.py'))):
            t = f.with_suffix('.' + str(os.getpid()))
            work.append((n, t, f, subprocess.Popen([sys.executable, str(TOOLS / 'march_moments.py'), n, 'data', str(t)], stdout=subprocess.DEVNULL)))
        out[n] = f
    for n, t, f, w in work:
        if w.wait():
            raise SystemExit('no data for ' + n)
        t.replace(f)
    return out


def bodies():
    """Models and clips as the stage takes them, worked out once (they take a while) and kept until a tool or a model changes."""
    import driver_ants_curtain_film as cu
    from moving_house_stage_test import CLIPS, KINDS, clips, model
    src = [*(TOOLS.parent / 'Blockbench/Driver-ant-films/models').glob('*.bbmodel'), *cu.CLIPS.glob('driver_ant_*.json'), TOOLS / 'driver_ants.py', TOOLS / 'moving_house_stage_test.py']
    f = Path(tempfile.gettempdir()) / 'march_moments_data' / f'bodies_{max(p.stat().st_mtime_ns for p in src)}.json'
    if not f.exists():
        f.parent.mkdir(exist_ok=True)
        d = {'models': {n: model(n) for n in KINDS}, 'poses': {n: clips(n, CLIPS) for n in KINDS}}
        t = f.with_suffix('.' + str(os.getpid()))
        t.write_text(json.dumps(d, separators=(',', ':')), encoding='utf-8')
        t.replace(f)
    return json.loads(f.read_text(encoding='utf-8'))


def extra(name, kind):
    """The model of an actor that is no ant: a blade of grass, a cricket or a piece of it."""
    import driver_ants as da
    import march_moments as mm
    m = mm.load(name)
    if kit(kind).exists():
        return importlib.import_module(kit(kind).stem).stage_model(kind)
    a = next(a for a in m.scene()[0] if a.name == kind)
    d = a.data()
    for out, src in zip(d['bones'], a.bones):
        out['pivot'], out['parent'], out['rotation'] = src['pivot'], src.get('parent'), src.get('rotation')
    d['unit'] = a.size / da.SIZE.get(kind, 1.0) / da.PER_BLOCK
    return d


def stage(size, ss, names=()):
    from moving_house_stage_test import Stage
    if any('cricket' in n for n in names):
        names = [*names, *sorted({'cricket_cut', 'cricket_leg'} - set(names))]                         # (all the pieces are in that scene)
    s = Stage(size, ss, more=[*MORE, *map(str, FIGHTS.values())], room_for={'small': 460, 'medium': 460, 'soldier': 170, 'grub': 260, 'egg': 160}, kinds=())
    s.data.update(bodies())
    if names:
        have, scenes = moments(names), {}
        for n in names:
            d = json.loads(have[n.rstrip('~')].read_text(encoding='utf-8'))
            if n.endswith('~'):                                                 # only the round of steps in it that can be repeated for ever
                i, j = (round(d['marks'][k] * d['fps']) for k in ('loop0', 'loop1'))
                d['seconds'] = (j - i) / d['fps']
                for a in d['actors'].values():
                    a['at'] = a['at'][i:j + 1]
                    a['bones'] = {b: (l + [[0] * 6] * (j + 1))[i:j + 1] for b, l in a['bones'].items()}
            for label, a in d['actors'].items():
                if a['kind'] not in s.data['models']:
                    from moving_house_stage_test import model
                    s.data['models'][a['kind']] = model(a['kind']) if a['kind'].startswith('callow') else extra(n.rstrip('~'), a['kind'])
                    s.data['room_for'][a['kind']] = room(a['kind']) or (60 if kit(a['kind']).exists() and '_' in a['kind'] else 12)
                if a['kind'].startswith('callow') and a['size'] < .8:          # told in soldiers' units
                    a['size'] /= {'callow_small': .45, 'callow_medium': .62}.get(a['kind'], 1)
                if a['kind'] == 'egg':                                          # its own size is in its unit already
                    a['size'] /= .42
                k = max(len(l) for l in a['bones'].values()) if a['bones'] else 1
                fs = [{b: l[i] for b, l in a['bones'].items() if any(l[i])} for i in range(k)]
                s.data['poses'].setdefault(a['kind'], {})[f'{n}.{label}'] = {'seconds': d['seconds'], 'loop': False, 'frames': fs}
                del a['bones']
            scenes[n] = d
        s.data['scenes'] = scenes
    return s


def shots(what):
    """[{name, seconds, moments}], as the story has them."""
    more = ''.join(f'require({json.dumps(str(p))});' for p in FIGHTS.values())
    js = f"const m=global.STORY=require({json.dumps(str(TOOLS / 'moving_house_story.js'))});{more}console.log(JSON.stringify(m.list({json.dumps(what)})))"
    return json.loads(subprocess.run(['node', '-e', js], capture_output=True, text=True, check=True).stdout)


def some(job):
    """A few shots, one after the other in one browser."""
    what, L, size, ss, times = job
    out = []
    with stage(size, ss, sorted({m for _, s, _ in L for m in s['moments']})) as s:
        for i, shot, f in L:
            t0 = time.time()
            try:
                s.eval(f"STORY.open({json.dumps(what)},{json.dumps(shot['name'])});1")
            except RuntimeError as e:
                out.append((i, shot['name'], 'TROUBLE ' + str(e)[:400]))
                continue
            if times:
                out += [(i, shot['name'], round(shot['seconds'] * k, 2), s.jpeg(f"STORY.frame({shot['seconds'] * k})")) for k in times]
                continue
            ff = subprocess.Popen(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'image2pipe', '-framerate', str(FPS), '-c:v', 'mjpeg', '-i', '-', *(['-vf', f"drawtext=fontfile='C\\:/Windows/Fonts/segoeuib.ttf':text='{shot['words']}':fontsize=34:fontcolor=white:borderw=3:bordercolor=black@0.6:x=36:y=h-78"] if shot.get('words') else []), '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '14', '-pix_fmt', 'yuv420p', f], stdin=subprocess.PIPE)
            for k in range(round(shot['seconds'] * FPS)):
                ff.stdin.write(s.jpeg(f'STORY.frame({k}/{FPS})', .96))
            ff.stdin.close()
            ff.wait()
            out.append((i, shot['name'], s.eval('STORY.report()'), round(time.time() - t0, 1)))
    return out


def share(L, n, files=None):
    """The shots dealt out to n browsers, the long ones first."""
    G = [[] for _ in range(min(n, len(L)))]
    for i, s in sorted(enumerate(L), key=lambda x: -x[1]['seconds']):
        min(G, key=lambda g: sum(x[1]['seconds'] + 2 for x in g)).append((i, s, files[i] if files else None))
    return G


def pick(what, only):
    return [s for s in shots(what) if not only or s['name'] in only]


def film(what, out, only=None, size=(1280, 720), ss=1.5, at_once=AT_ONCE, crf=22):
    L = pick(what, only)
    moments(sorted({m for s in L for m in s['moments']}))
    tmp = Path(tempfile.mkdtemp(prefix='moving_house_film_'))
    try:
        bodies()
        files = [str(tmp / f'{i:02d}.mp4') for i in range(len(L))]
        with ProcessPoolExecutor(at_once) as ex:
            for r in ex.map(some, [(what, g, size, ss, None) for g in share(L, at_once, files)]):
                for x in r:
                    print(*x, flush=True)
        (tmp / 'list.txt').write_text(''.join(f"file '{Path(f).as_posix()}'\n" for f in files if Path(f).exists()), encoding='utf-8')
        Path(out).parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', str(tmp / 'list.txt'), '-c:v', 'libx264', '-preset', 'slow', '-crf', str(crf), '-maxrate', '3400k', '-bufsize', '7M',
                        '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(out)], check=True)
        print(out, round(Path(out).stat().st_size / 1e6, 1), 'MB', round(sum(s['seconds'] for s in L), 1), 's')
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


def stills(out, what, only=None, n=3, w=640):
    L = pick(what, only)
    moments(sorted({m for s in L for m in s['moments']}))
    bodies()
    with ProcessPoolExecutor(AT_ONCE) as ex:
        rows = list(ex.map(some, [(what, g, (1280, 720), 1.5, [(i + .5) / n for i in range(n)]) for g in share(L, AT_ONCE)]))
    cols = n if n <= 4 else 4
    ims = [x[1:] for x in sorted((x for r in rows for x in r), key=lambda x: x[0]) if len(x) == 4 or print(*x)]
    h = w * 9 // 16
    sheet = Image.new('RGB', (w * cols, h * -(-len(ims) // cols)))
    for i, (name, t, jpg) in enumerate(ims):
        im = Image.open(io.BytesIO(jpg)).resize((w, h), Image.LANCZOS)
        ImageDraw.Draw(im).text((6, 4), f'{name} {t}', fill=(255, 255, 255))
        sheet.paste(im, (w * (i % cols), h * (i // cols)))
    sheet.save(out, quality=88)
    print(out)


if __name__ == '__main__':
    a = sys.argv[1:]
    if a and a[0] == 'stills':
        stills(a[1], a[2], a[3].split(',') if len(a) > 3 and a[3] != 'all' else None, int(a[4]) if len(a) > 4 else 3, int(a[5]) if len(a) > 5 else 640)
    elif a and a[0] in ('film', 'test', 'moments', 'cricket', *FIGHTS):
        film(a[0], a[1] if len(a) > 1 else FILMS / {'film': 'moving_house.mp4', 'test': 'march_test.mp4', 'moments': 'march_moments.mp4', 'cricket': 'march_cricket.mp4'}.get(a[0], f'fight_{a[0]}.mp4'), a[2].split(',') if len(a) > 2 else None)
    else:
        raise SystemExit(__doc__)
