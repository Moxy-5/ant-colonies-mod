"""A look at tunnels half a block wide and half a block tall, cut open like an ant farm (the user's idea, 2026-12-23): the game's own termites and
Matabele ants at their real sizes (InsectSizes: 30 mm a block). Upper tunnel: Matabele ants as they are; lower: made smaller, so that two can pass.
Nothing in the game uses this.     python tools/half_tunnels.py OUT [look|holes|film A B|measure]"""
import io
import json
import random
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import base64  # noqa: E402
import coat_film as cf  # noqa: E402

U = 57.29 / 16                                      # stage units a pixel of a block
SMALL = .7                                          # the resized Matabele: 70 percent, so a big one walks 4 pixels wide
MM = {'termite_worker': 4.5, 'termite_minor_soldier': 7, 'termite_major_soldier': 12, 'termite_king': 14, 'matabele_minor': 7.5, 'matabele_major': 15}
LEN = {}                                            # each model's own length without its feelers


def length(a):
    lo, hi = 1e9, -1e9
    for m, b in zip(a.matrices({}), a.data()['bones']):
        if 'anten' in b['name']:
            continue
        for q in b['cubes']:
            for p in q['c']:
                v = p[0] * m[2] + p[1] * m[5] + p[2] * m[8] + m[11]
                lo, hi = min(lo, v), max(hi, v)
    return hi - lo


class Walker(cf.Actor):
    def __init__(self, name, label, share=1.0):
        super().__init__(name, label=label)
        LEN.setdefault(name, length(self))
        self.size = MM[name] * share / 30 * 57.29 / LEN[name]
        f = json.loads((cf.ASSETS / f'animations/entity/{name}.animation.json').read_text(encoding='utf-8'))['animations']
        self.walk, self.idle = f['walk'], f.get('idle')
        self.T = self.walk['animation_length']
        # how fast the ground goes by under her: the median of the feet that are down
        go = []
        for i, b in enumerate(self.data()['bones']):
            if not b['name'].endswith('_foot'):
                continue
            tip = min((p for q in b['cubes'] for p in q['c']), key=lambda p: p[1])
            fr = [self.matrices(cf.clip_pose(self.walk, self.T * k / 40))[i] for k in range(41)]
            pts = [[tip[0] * m[j] + tip[1] * m[3 + j] + tip[2] * m[6 + j] + m[9 + j] for j in range(3)] for m in fr]
            low = min(q[1] for q in pts) + .12 * (max(q[1] for q in pts) - min(q[1] for q in pts))
            go += [(pts[k + 1][2] - pts[k][2]) * 40 / self.T for k in range(40) if pts[k][1] <= low and pts[k + 1][1] <= low]
        go = sorted(abs(v) for v in go)
        self.speed = go[len(go) // 2]

    def pose(self, gone, t, stand=0.0):
        """gone: stage units walked; stand: 0 walking to 1 standing."""
        p = cf.clip_pose(self.walk, (gone / self.speed) % self.T)
        if stand and self.idle:
            q = cf.as_lab(cf.clip_pose(self.idle, t))
            p = cf.as_lab(p)
            zero = ((0, 0, 0), (0, 0, 0), (1, 1, 1))
            p = {b: tuple(tuple(x + (y - x) * stand for x, y in zip(u, v)) for u, v in zip(p.get(b, zero), q.get(b, zero))) for b in {*p, *q}}
        return p


class Soil(cf.Actor):
    """Blocks of soil in cubes of 4 pixels. cells: a set of (x, y, z) in cubes; grass: the cube height that is grass, or None."""

    def __init__(self, cells, grass=None, label='soil'):
        self.name = self.label = label
        self.size, self.at, self.yaw, self.lift, self.hidden = U, (0, 0), 0, 0, set()
        self.cells, self.grass = cells, grass
        self.bones = [{'name': 'soil'}]

    def data(self):
        r = random.Random(4)
        im = Image.new('RGB', (16, 48))
        for y in range(48):
            for x in range(16):
                c = r.choice([(150, 92, 58), (138, 82, 50), (160, 102, 66), (128, 76, 46), (146, 90, 58)] if y < 16 or 35 <= y + (x * 7 % 3) else [(158, 160, 74), (144, 148, 64), (172, 170, 86)])
                im.putpixel((x, y), c)
        b = io.BytesIO()
        im.save(b, 'PNG')
        cubes = []
        for x, y, z in sorted(self.cells):
            o = [x * 4, y * 4, z * 4]
            cs = [[o[0] + (k >> 2 & 1) * 4, o[1] + (k >> 1 & 1) * 4, o[2] + (k & 1) * 4] for k in range(8)]
            v, top = 12 - (y * 4) % 16, y == self.grass
            uv = {}
            for f, n, u, w in (('east', (1, 0, 0), z, None), ('west', (-1, 0, 0), z, None), ('north', (0, 0, -1), x, None), ('south', (0, 0, 1), x, None), ('up', (0, 1, 0), x, z), ('down', (0, -1, 0), x, z)):
                if (x + n[0], y + n[1], z + n[2]) in self.cells:
                    continue
                # the file's west and east are swapped by the mirror, so both are always given
                uv[f] = [u * 4 % 16, (w * 4 % 16 + (16 if top and f == 'up' else 0)) if w is not None else (32 if top else v), 4, 4]
            for a, c in (('east', 'west'), ('west', 'east')):
                if a in uv and c not in uv:
                    uv[c] = uv[a]
            cubes.append({'c': cs, 'uv': uv})
        return {'label': self.label, 'bones': [{'name': 'soil', 'cubes': cubes}], 'tw': 16, 'th': 48, 'png': 'data:image/png;base64,' + base64.b64encode(b.getvalue()).decode()}

    def matrices(self, pose, hidden=None):
        return [[U, 0, 0, 0, U, 0, 0, 0, U, 0, 0, 0]]


# --- the ant farm: along z, cut open on the +x side. In cubes: tunnels x -1..0; lower y 1..2, upper y 5..6 --------------------
LOW, HIGH, HALF = 1, 5, 14


def farm():
    c = {(x, y, z) for x in range(-3, 1) for y in range(0, 8) for z in range(-HALF, HALF)}
    return Soil({q for q in c if not (q[0] in (-1, 0) and q[1] in (LOW, LOW + 1, HIGH, HIGH + 1))}, grass=7)


FILE = [('termite_worker', 0), ('termite_worker', 5), ('termite_minor_soldier', 11), ('termite_major_soldier', 20), ('matabele_minor', 31), ('matabele_major', 42)]
MEET = 8.0                                          # the second half: two big Matabele ants meet
SECONDS = 14.0
PACE = 5.5                                         # pixels a second in the file, all alike


def scene():
    soil = farm()
    cast, plan = [soil], {}
    for row, y, share in (('up', HIGH, 1.0), ('low', LOW, SMALL)):
        for i, (n, back) in enumerate(FILE):
            a = Walker(n, f'{row}{i}', share if 'matabele' in n else 1.0)
            a.lift = y * 4 * U
            cast.append(a)
            plan[a.label] = (a, 'file', back)
        for k, way in (('a', 1), ('b', -1)):
            a = Walker('matabele_major', f'{row}{k}', share)
            a.lift, a.yaw = y * 4 * U, 0 if way == 1 else 180
            cast.append(a)
            plan[a.label] = (a, 'meet', way)

    def pose_at(t):
        out = {}
        for k, (a, what, v) in plan.items():
            if what == 'file':
                gone = PACE * t
                z = 1 + v - gone
                a.at = (0.0, z * U)
                gone_u, stand = gone * U, 0.0
            else:
                s = t - MEET
                far = 34.0
                fast = 10.0
                if k[:-1] == 'up':                  # as they are: too wide to pass, they stop head to head
                    stop = far - 6.6
                    gone = min(fast * s, stop)
                    d = fast * s - (stop - 3)
                    if d > 0:                       # slows down over the last three pixels
                        gone = stop - 3 + 3 * (1 - 2.718 ** (-d / 3))
                    stand = max(0.0, min(1.0, (d - 3) / 4))
                    lane = 0.0
                else:                               # smaller: each keeps to her side of the tunnel
                    gone, stand = fast * s, 0.0
                    lane = 2.0
                a.at = (lane * v * U, v * (far - gone) * U)
                gone_u = max(0, gone) * U
            out[k] = a.pose(gone_u, t, stand)
        return out

    def hidden(t):
        h = {}
        for k, (a, what, v) in plan.items():
            if (what == 'file') != (t < MEET) or abs(a.at[1]) > (HALF * 4 - 1) * U:       # not in the piece of ground yet, or gone out of it
                h[k] = [b['name'] for b in a.bones]
        return h
    return cast, pose_at, hidden


def cams(t):
    d = 235 if t < MEET else 190
    side = {'from': (d, 16 * U + 26, 0), 'to': (0, 16 * U + 3, 0), 'fov': 32, 'fixed': True}
    near = {'from': (105, 16 * U + 26, -105), 'to': (0, 15.5 * U, 0), 'fov': 34, 'fixed': True}
    return [side, near]


def draw(im, t, w):
    d, f = ImageDraw.Draw(im), cf.font(20)
    for text, x, y in (('Matabeles as they are now', 12, 10), ('Matabeles made smaller (70%)', 12, im.height - 36)):
        d.rectangle([x - 6, y - 4, x + 8 + d.textlength(text, font=f), y + 26], fill=(28, 26, 24))
        d.text((x, y), text, font=f, fill=(240, 236, 228))


def holes(out):
    """Face on: a wall with six holes, somebody looking out of each."""
    who = [('termite_worker', 1, 'Termite worker'), ('termite_major_soldier', 1, 'Big termite soldier'), ('termite_king', 1, 'Termite king'),
           ('matabele_major', 1.2, 'Biggest Matabele now'), ('matabele_major', 1, 'Usual big Matabele now'), ('matabele_major', SMALL, 'Same one at 70%')]
    cells = {(x, y, z) for x in range(-12, 12) for y in range(0, 4) for z in range(0, 5)}
    cast = []
    for i, (n, share, _) in enumerate(who):
        x = -11 + 4 * i
        cells -= {(x + a, 1 + b, z) for a in (0, 1) for b in (0, 1) for z in range(5)}
        a = Walker(n, f'h{i}', share)
        a.lift, a.at = 4 * U, ((-40 + 16 * i) * U, 3.2 * U)
        cast.append(a)
    w, h = 1500, 560
    cam = {'from': (0, 9.5 * U, -330), 'to': (0, 7.6 * U, 0), 'fov': 24, 'fixed': True}
    with cf.Stage([Soil(cells, grass=3), *cast], cams=[cam], size=(w, h), ground=U) as s:
        im = s.pictures({a.label: a.pose(0, 0) for a in cast})[0]
    im = im.crop((50, 130, 1450, 400))
    page = Image.new('RGB', (1400, 330), (28, 26, 24))
    page.paste(im, (0, 0))
    d, f = ImageDraw.Draw(page), cf.font(19)
    for i, (_, _, name) in enumerate(who):
        x = 130 + 228.4 * i
        d.text((x - d.textlength(name, font=f) / 2, 288), name, font=f, fill=(240, 236, 228))
    page.save(out / 'holes.png')


def main():
    out = Path(sys.argv[1])
    what = sys.argv[2] if len(sys.argv) > 2 else 'look'
    if what == 'measure':
        for n in MM:
            a = Walker(n, n)
            print(n, 'length px', round(MM[n] / 30 * 16, 1), 'pace of the clip px a second', round(a.speed / U, 1))
        return
    cast, pose_at, hidden = scene()
    if what == 'holes':
        return holes(out)
    with cf.Stage(cast, cams=cams(0), size=(760, 480), ground=U) as s:
        def picture(t):
            s.cams = [s._cam(c, (0, 0, 0), 1) for c in cams(t)]
            p = pose_at(t)
            im = Image.new('RGB', (1520, 480))
            for i, q in enumerate(s.pictures(p, hidden=hidden(t))):
                im.paste(q, (i * 760, 0))
            draw(im, t, 760)
            return im
        if what == 'look':
            ts = [1.5, 4.2, 6.0, 9.2, 10.6, 12.6]
            sheet = Image.new('RGB', (1520, 480 * len(ts)))
            for i, t in enumerate(ts):
                sheet.paste(picture(t), (0, 480 * i))
            sheet.save(out / 'look.jpg', quality=88)
        elif what == 'film':
            a, b = float(sys.argv[3]), min(SECONDS, float(sys.argv[4]))
            ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', '30', '-i', '-', '-c:v', 'libx264', '-crf', '20', '-pix_fmt', 'yuv420p',
                                   str(out / f'part_{a:g}.mp4')], stdin=subprocess.PIPE)
            for i in range(round(a * 30), round(b * 30)):
                buf = io.BytesIO()
                picture(i / 30).save(buf, 'JPEG', quality=92)
                ff.stdin.write(buf.getvalue())
            ff.stdin.close()
            ff.wait()


if __name__ == '__main__':
    main()
