"""The legs-in walk as the game works it out (client/LegsIn), drawn offline: the poses that the unit test LegsInWalkTest wrote to
savanna/build/minecraft-junit/build/legs_in/, beside the approved look (half_tunnels.py's Narrow, its feet drawn in to the same share). Nothing in the game uses this.
    python tools/legs_in_look.py OUT look WHO GONE...   (pictures; WHO: usual, biggest; GONE: pixels walked, the passage is 24 to 56)
    python tools/legs_in_look.py OUT film WHO A B       (a film from A to B pixels walked)
    python tools/legs_in_look.py OUT beside WHO         (game left, approved look right, inside the passage)"""
import io
import json
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw

import half_tunnels as ht
from half_tunnels import U, cf

HERE = Path(__file__).resolve().parent.parent / 'savanna/build/minecraft-junit/build/legs_in'


def pose_of(frame):
    return {b: (tuple(v[:3]), tuple(v[3:]), (1, 1, 1)) for b, v in frame['pose'].items()}


def soil(data):
    a, b = round(data['in'] / 4), round(data['out'] / 4)
    cells = {(x, 0, z) for x in range(-5, 5) for z in range(-b - 5, 5)}
    cells |= {(x, y, z) for x in (-3, -2, 1, 2) for y in (1, 2) for z in range(-b, -a)}
    return ht.Soil(cells)


def cams(z):
    return [{'from': (0, 70 * U, (z + .01) * U), 'to': (0, 4 * U, z * U), 'fov': 17, 'fixed': True},
            {'from': (7 * U, 24 * U, (z - 24) * U), 'to': (0, 5 * U, z * U), 'fov': 26, 'fixed': True},
            {'from': (0, 8 * U, (z - 30) * U), 'to': (0, 6 * U, z * U), 'fov': 20, 'fixed': True}]


def main():
    out, what, who = Path(sys.argv[1]), sys.argv[2], sys.argv[3]
    out.mkdir(parents=True, exist_ok=True)
    data = json.loads((HERE / f'{who}.json').read_text())
    a = ht.Narrow('matabele_major', 'a', data['size'] / ht.Narrow('matabele_major', 'm').k)
    a.lift, a.pairs = 4 * U, 1.0
    w, h = 460, 460
    with cf.Stage([soil(data), a], cams=cams(0), size=(w, h), ground=U) as s:
        def shot(gone, pose, word):
            a.at = (data['aside'] * U, -gone * U)
            s.cams = [s._cam(c, (0, 0, 0), 1) for c in cams(-gone)]
            im = Image.new('RGB', (w * 3, h))
            for i, q in enumerate(s.pictures({'a': pose})):
                im.paste(q, (i * w, 0))
            ImageDraw.Draw(im).text((8, 8), word, font=cf.font(20), fill=(20, 20, 20))
            return im

        def frame(gone):
            return min(data['frames'], key=lambda f: abs(f['gone'] - gone))
        if what == 'film':
            A, B = float(sys.argv[4]), float(sys.argv[5])
            ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', '30', '-i', '-', '-c:v', 'libx264', '-crf', '20',
                                   '-pix_fmt', 'yuv420p', str(out / f'legs_in_{who}.mp4')], stdin=subprocess.PIPE)
            for f in [f for f in data['frames'] if A <= f['gone'] <= B][::2]:
                buf = io.BytesIO()
                shot(f['gone'], pose_of(f), f'{f["gone"]:.0f}').save(buf, 'JPEG', quality=92)
                ff.stdin.write(buf.getvalue())
            ff.stdin.close()
            ff.wait()
            return
        if what == 'beside':
            tight = .48 if who == 'biggest' else .55
            rows = [im for i in range(5) for f in (frame(38 + i * .45),)
                    for im in (shot(f['gone'], pose_of(f), 'game'), shot(f['gone'], a.stood(f['gone'] * U, lambda q: tight), 'approved'))]
        else:
            rows = [shot(f['gone'], pose_of(f), f'{f["gone"]:.1f}') for f in (frame(float(g)) for g in sys.argv[4:])]
        sheet = Image.new('RGB', (w * 3, h * len(rows)))
        for i, im in enumerate(rows):
            sheet.paste(im, (0, h * i))
        sheet.resize((sheet.width * 2 // 3, sheet.height * 2 // 3)).save(out / f'legs_in_{what}_{who}.jpg', quality=90)


if __name__ == '__main__':
    main()
