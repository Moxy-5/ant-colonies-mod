"""Lays a video's real frames out on one picture, to read how an animal moves and how long each part takes.

Three looks, from far to near:

    python tools/ref_sheet.py run.webm                      the whole video, to find the moment worth copying
    python tools/ref_sheet.py run.webm --from 38.6 --to 40  that moment frame by frame, each frame with its time
    python tools/ref_sheet.py run.webm --stride 38.6,39.97  one stride in 12 even pictures, as percent of the stride

--stride takes two times a person or Claude has READ off the frame by frame sheet: the same foot landing twice. No tool
guesses them. One that did (tools/ref_analyze.py, removed 2026-12-24) measured the whole picture, so it timed the fence
posts going past a panning camera: 0.27 s "83% sure" for a cheetah whose stride took about 1.4 s.

Slow motion: a video does not say when it is slowed down, and much wildlife footage is. So take the ORDER and the
PERCENT of the stride from the video, and its LENGTH from a source on the animal: --real 0.4 says a real stride takes
0.4 s, and prints how much the video is slowed.

    --crop 0.2,0.3,0.5,0.5   only this part of the picture (left, top, width, height, each 0 to 1), for a small animal
    --frames 24              how many pictures (default 30, for a stride 12)
    --out sheet.png          where to (default: beside the video)
    --self-test
"""
import argparse
import json
import math
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402
from ref_fetch import _load_font  # noqa: E402

SHEET_W = 1900  # wide enough to see a foot, small enough to be read whole
PAD = 6
HEAD = 40


def probe(video):
    """(frames a second, length in seconds) of a video."""
    out = subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries',
                          'stream=avg_frame_rate,r_frame_rate:format=duration', '-of', 'json', str(video)],
                         capture_output=True, text=True, check=True).stdout
    data = json.loads(out)
    if not data.get('streams'):
        raise SystemExit(f'{video} holds no pictures (a sound file?)')
    fps = 0.0
    for key in ('avg_frame_rate', 'r_frame_rate'):
        num, _, den = data['streams'][0].get(key, '0/0').partition('/')
        if float(num) and float(den or 1):
            fps = float(num) / float(den or 1)
            break
    return fps or 30.0, float(data.get('format', {}).get('duration') or 0)


def grab(video, times, fps, width, crop=None):
    """The frame showing at each of the times, scaled to a width."""
    first, last = min(times), max(times)
    chain = [f'fps={fps:.6f}:start_time=0:round=near']
    if crop:
        x, y, w, h = crop
        chain.append(f'crop=iw*{w}:ih*{h}:iw*{x}:ih*{y}')
    chain.append(f'scale={width}:-2')
    want = [round((t - first) * fps) for t in times]
    with tempfile.TemporaryDirectory(prefix='ref_sheet_') as tmp:
        if last - first <= 20:
            # a short piece: read it once and keep the frames asked for
            pick = '+'.join(f'eq(n\\,{n})' for n in sorted(set(want)))
            chain.insert(1, f'select={pick}')
            subprocess.run(['ffmpeg', '-v', 'error', '-ss', f'{first:.4f}', '-i', str(video),
                            '-t', f'{last - first + 2 / fps:.4f}', '-vf', ','.join(chain), '-fps_mode', 'passthrough',
                            f'{tmp}/%04d.png'], check=True)
            files = sorted(Path(tmp).glob('*.png'))
            order = {n: i for i, n in enumerate(sorted(set(want)))}
            picked = [files[order[n]] if order[n] < len(files) else None for n in want]
        else:
            # a long video: jump to each frame instead of reading everything between
            def jump(job):
                i, t = job
                f = Path(tmp) / f'{i:04d}.png'
                subprocess.run(['ffmpeg', '-v', 'error', '-ss', f'{t:.4f}', '-i', str(video), '-frames:v', '1',
                                '-vf', ','.join(chain[1:]), str(f)], check=True)
                return f if f.exists() else None
            with ThreadPoolExecutor(4) as pool:
                picked = list(pool.map(jump, enumerate(times)))
        frames = []
        for f in picked:
            if f is None:
                frames.append(None)
            else:
                with Image.open(f) as im:
                    frames.append(im.convert('RGB'))
    return frames


def lay_out(frames, labels, title, cols):
    """The sheet: the frames in reading order, each with its label."""
    shown = [(f, l) for f, l in zip(frames, labels) if f is not None]
    if not shown:
        raise SystemExit('no frames there: is the time inside the video?')
    w, h = shown[0][0].size
    cols = min(cols, len(shown))
    rows = math.ceil(len(shown) / cols)
    sheet = Image.new('RGB', (PAD + cols * (w + PAD), HEAD + rows * (h + PAD)), (18, 21, 27))
    draw = ImageDraw.Draw(sheet)
    draw.text((PAD + 2, 8), title, fill=(238, 242, 248), font=_load_font(18))
    font = _load_font(18)
    for i, (frame, label) in enumerate(shown):
        x, y = PAD + i % cols * (w + PAD), HEAD + i // cols * (h + PAD)
        sheet.paste(frame, (x, y))
        draw.rectangle([x, y, x + draw.textlength(label, font=font) + 10, y + 25], fill=(0, 0, 0))
        draw.text((x + 5, y + 1), label, fill=(255, 224, 90), font=font)
    return sheet


def columns(n, shape):
    """How many pictures in a row, so the sheet is about as high as it is wide or lower."""
    return max(3, min(8, math.ceil(math.sqrt(n / shape)))) if n > 3 else n


def make_sheet(video, out=None, start=None, end=None, stride=None, real=None, count=None, crop=None):
    """Makes the sheet; gives back (its path, the lines to print)."""
    video = Path(video)
    fps, length = probe(video)
    notes = []
    if stride:
        a, b = stride
        n = count or 12
        times = [a + (b - a) * i / n for i in range(n)]
        labels = [f'{100 * i / n:.0f}%' for i in range(n)]
        what = f'one stride, {a:.2f} to {b:.2f} s'
        notes.append(f'One stride takes {b - a:.2f} s in the video, read to about {1 / fps:.2f} s at each end.')
        if real:
            slow = (b - a) / real
            notes.append(f'A real one takes {real:g} s, so the video runs '
                         + (f'{slow:.1f} times too slow.' if slow >= 1 else f'{1 / slow:.1f} times too fast.'))
            labels = [f'{l}  {real * i / n:.2f}s' for i, l in enumerate(labels)]
        else:
            notes.append('The video cannot say if it is slowed down: take the clip\'s length from a source on the animal, '
                         'and give it as --real.')
        notes.append(f'Beside a clip of ours: python tools/clip_check.py <animal> <clip> --video --ref "{video}" '
                     f'--cycle {a:.2f},{b:.2f}')
        name = f'{video.stem}_stride_{a:.2f}'
    elif start is not None or end is not None:
        a, b = start or 0.0, min(end if end is not None else length, length or 1e9)
        if b <= a:
            raise SystemExit(f'--to must be after --from, and inside the video ({length:.1f} s)')
        have = max(1, round((b - a) * fps))
        step = max(1, math.ceil(have / (count or 30)))
        times = [a + i * step / fps for i in range(math.ceil(have / step))]
        labels = [f'{t:.2f}' for t in times]
        what = f'{a:.2f} to {b:.2f} s, ' + ('every frame' if step == 1 else f'one frame in {step}')
        if step > 1:
            notes.append(f'One frame in {step} is shown; {(count or 30) / fps:.1f} s or less shows every frame.')
        name = f'{video.stem}_{a:.2f}_to_{b:.2f}'
    else:
        n = count or 30
        times = [length * (i + 0.5) / n for i in range(n)]
        labels = [f'{t:.1f}' for t in times]
        what = f'the whole video, {length:.1f} s'
        name = f'{video.stem}_whole'

    probe_frame = next((f for f in grab(video, times[:1], fps, 320, crop) if f), None)
    shape = probe_frame.width / probe_frame.height if probe_frame else 16 / 9
    cols = columns(len(times), shape)
    width = (SHEET_W - PAD * (cols + 1)) // cols // 2 * 2
    sheet = lay_out(grab(video, times, fps, width, crop), labels, f'{video.name}: {what} (seconds of the video)'
                    if not stride else f'{video.name}: {what}', cols)
    path = Path(out) if out else video.with_name(name + '.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(path)
    return path, notes


def self_test():
    """A made up video whose every frame is a known grey, so a frame out of place shows."""
    with tempfile.TemporaryDirectory(prefix='ref_sheet_test_') as tmp:
        video = Path(tmp) / 'steps.mkv'
        raw = b''.join(bytes([k * 2]) * (64 * 36) for k in range(120))
        subprocess.run(['ffmpeg', '-v', 'error', '-f', 'rawvideo', '-pix_fmt', 'gray', '-s', '64x36', '-r', '30',
                        '-i', '-', '-c:v', 'ffv1', str(video)], input=raw, check=True)
        fps, length = probe(video)
        assert abs(fps - 30) < 0.01 and abs(length - 4) < 0.05, (fps, length)
        for times in ([1.0, 1.1, 1.5, 2.0], [0.0, 1 / 30, 2 / 30], [3.9]):
            got = [f.getpixel((30, 18))[0] / 2 for f in grab(video, times, fps, 64)]
            assert all(abs(g - t * 30) <= 1 for g, t in zip(got, times)), (times, got)
        path, notes = make_sheet(video, stride=(1.0, 2.2), real=0.4)
        assert path.exists() and any('3.0 times too slow' in n for n in notes), notes
        path, _ = make_sheet(video, start=1.0, end=1.5, crop=(0.25, 0.25, 0.5, 0.5))
        with Image.open(path) as im:
            assert im.width <= SHEET_W + PAD, im.size
        assert make_sheet(video)[0].exists()
    print('ref_sheet.py --self-test PASSED')


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('video', nargs='?')
    ap.add_argument('--from', dest='start', type=float)
    ap.add_argument('--to', dest='end', type=float)
    ap.add_argument('--stride')
    ap.add_argument('--real', type=float)
    ap.add_argument('--frames', type=int)
    ap.add_argument('--crop')
    ap.add_argument('--out')
    ap.add_argument('--self-test', action='store_true')
    a = ap.parse_args()
    if a.self_test:
        self_test()
        return
    if not a.video:
        ap.error('which video?')

    def numbers(text, n, what):
        try:
            got = tuple(float(x) for x in text.split(','))
        except ValueError:
            got = ()
        if len(got) != n:
            ap.error(f'{what} takes {n} numbers with commas between')
        return got

    stride = numbers(a.stride, 2, '--stride') if a.stride else None
    if stride and stride[1] <= stride[0]:
        ap.error('the second time of --stride must be the later one')
    if a.real is not None and (not stride or a.real <= 0):
        ap.error('--real goes with --stride, and is the seconds a real stride takes')
    crop = numbers(a.crop, 4, '--crop') if a.crop else None
    if crop and not (min(crop) >= 0 and crop[2] > 0 and crop[3] > 0 and crop[0] + crop[2] <= 1 and crop[1] + crop[3] <= 1):
        ap.error('--crop is left,top,width,height as parts of the picture, each 0 to 1')
    path, notes = make_sheet(a.video, a.out, a.start, a.end, stride, a.real, a.frames, crop)
    print(f'Sheet: {path}')
    for n in notes:
        print(n)


if __name__ == '__main__':
    main()
