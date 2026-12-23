"""The rescue of a wounded nestmate and "Still With Me?" offline, as the game draws them: the game's own models and clips,
the wounded one's point `held` at her carrier's jaws (client/HeldNestmate), the places and times of RescueGoal and
AbstractAntEntity.heldAhead.
    python tools/rescue_look.py OUT check                       how near the two come to each other and the floor, four pairs of sizes
    python tools/rescue_look.py OUT look 3 4.5 9 ... [18mm 15mm]    stills at these seconds (OUT: a folder; the sizes: carrier, wounded)
    python tools/rescue_look.py OUT film 0 16 [18mm 15mm]       a film from one second to another
Second 0 to 4: carrying; then she lays her down, steps back, walks round, asks, is answered, and goes."""
import io
import json
import math
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image  # noqa: E402

import coat_film as cf  # noqa: E402

U = 57.29 / 16                                                  # stage units a pixel of a block
UNITS = {'matabele_major': 23.79, 'matabele_minor': 23.02}      # a model's length in its own units (InsectSizes: drawnLength * 16 / its renderer's scale)
# the same numbers as in the Java (shares of a body's length)
JAWS_AHEAD, GRIP_BEHIND, HEAD_AHEAD, ASK_AHEAD, BACK, ROUND = 0.58, 0.055, 0.44, 0.82, 0.17, 0.78
FOV = 26
WALK = 4.0                                                      # seconds of carrying first
DOWN, STEP, ROUND_S, ASK, ANSWER_AT, LEAVE, UP = 0.9, 0.5, 2.2, 5.4, 2.0, 1.0, 1.4


def ease(u):
    u = max(0.0, min(1.0, u))
    return u * u * (3 - 2 * u)


class Ant(cf.Actor):
    def __init__(self, mm, label, gone=()):
        name = 'matabele_major' if mm > 10.6 else 'matabele_minor'
        super().__init__(name, label=label, hidden=[f'leg_{g}_lower' for g in gone])
        self.L = mm / 30 * 16                                   # her length in pixels of a block
        self.k = self.L / UNITS[name]
        self.size = self.k * U
        self.clips = json.loads((cf.ASSETS / f'animations/entity/{name}.animation.json').read_text(encoding='utf-8'))['animations']
        self.jaw = tuple(self.model.by['carry']['pivot'])
        self.p, self.holder = {}, None
        self.boxes = self.data()['bones']

    def clip(self, name, t):
        c = self.clips[name]
        T = c['animation_length']
        return cf.as_lab(cf.clip_pose(c, t % T if c['loop'] is True else min(max(t, 0), T)))

    def put(self, x, z, yaw):
        self.at, self.yaw = (x * U, z * U), yaw                 # pixels; yaw 0: along -z

    def matrices(self, pose, hidden=None):
        if not self.holder:
            return super().matrices(pose, hidden)
        h = self.holder                                         # in her carrier's jaws: the noted point of her at them, in the head's frame
        m = h.matrices(h.p)[next(i for i, b in enumerate(h.bones) if b['name'] == 'carry')]
        _, y, z = self.clips['carried']['timeline']['0'].split()
        q = self.k / h.k

        def place(p):
            u, b = (p[1] - float(y)) * q, (p[2] - float(z)) * q
            return tuple(sum(v * m[3 * j + i] for j, v in enumerate((p[0] * q, u + h.jaw[1], b + h.jaw[2]))) + m[9 + i] for i in range(3))
        keep, self.place = self.place, place
        try:
            return super().matrices(pose, hidden)
        finally:
            self.place = keep


class Scene:
    def __init__(self, a=15.0, b=15.0):
        self.a, self.b = Ant(a, 'carrier'), Ant(b, 'hurt', ('r2', 'l3'))
        self.end = WALK + DOWN + STEP + ROUND_S + ASK + 2.6
        A, B = self.a, self.b
        self.lie = -(JAWS_AHEAD * A.L + GRIP_BEHIND * B.L)          # the wounded one's middle, the carrier's at 0 looking along -z
        self.head = self.lie - HEAD_AHEAD * B.L
        side = ROUND * (A.L + B.L) / 2
        self.way = [(0, BACK * A.L), (side, BACK * A.L - 0.35 * A.L), (side * 1.02, self.head + 0.1 * A.L), (ASK_AHEAD * A.L, self.head)]

    def walked(self, name, d):
        """The walk clip after d pixels."""
        c = self.a.clips[name]
        stride = float(c['timeline']['0'].split()[1]) * self.a.k
        return self.a.clip(name, (d / stride % 1) * c['animation_length'])

    def pose(self, t):
        A, B = self.a, self.b
        speed = 1.7 * A.L
        B.holder = A if t < WALK + DOWN else None
        B.p = B.clip('carried', t)
        if t < WALK:
            d = (t - WALK) * speed
            A.put(0, -d, 0)
            A.p = {**self.walked('walk', d), **A.clip('carry_hurt', t)}
        elif B.holder:
            A.put(0, 0, 0)
            A.p = A.clip('hurt_down', t - WALK)
        else:
            B.put(0, self.lie, 0)
            u = t - WALK - DOWN
            w = self.way
            if u < STEP:
                A.put(0, w[0][1] * u / STEP, 0)
                A.p = self.walked('walk_slow', -w[0][1] * u / STEP)
            elif u < STEP + ROUND_S:
                seg = [math.dist(p, q) for p, q in zip(w, w[1:])]
                d = (u - STEP) / ROUND_S * sum(seg)
                s, i = d, 0
                while i < len(seg) - 1 and s > seg[i]:
                    s -= seg[i]
                    i += 1
                (x0, z0), (x1, z1) = w[i], w[i + 1]
                f = s / seg[i]
                to = [math.degrees(math.atan2(-(q[0] - p[0]), -(q[1] - p[1]))) for p, q in zip(w, w[1:])]
                yaw = to[i] + (((to[max(0, i - 1)] if i else 0) - to[i] + 180) % 360 - 180) * (1 - ease(min(1, s / 1.5)))
                A.put(x0 + (x1 - x0) * f, z0 + (z1 - z0) * f, yaw)
                A.p = self.walked('walk_slow', d)
            else:
                v = u - STEP - ROUND_S
                A.put(*w[-1], 90)
                A.p = A.clip('hurt_ask', v) if v < ASK else A.clip('idle', v)
                if v > ASK:                                     # she steps back and goes
                    d = (v - ASK) * 0.7 * A.L
                    A.put(w[-1][0] + d, w[-1][1], 90)
                    A.p = self.walked('walk_slow', -d)
                if v > ANSWER_AT:
                    B.p = B.clip('laid_answer_r', v - ANSWER_AT) if v < ASK + LEAVE else B.clip('laid_up', v - ASK - LEAVE)
                    if v > ASK + LEAVE + UP:
                        B.p = B.clip('idle', v)
        return {'carrier': A.p, 'hurt': B.p}


def points(a, legs=None):
    """Points over her boxes on the stage (pixels), feelers left out."""
    out = []
    for m, b in zip(a.matrices(a.p), a.boxes):
        if m is None or 'anten' in b['name'] or legs is not None and b['name'].startswith('leg_') != legs:
            continue
        for q in b['cubes']:
            c = q['c']
            for i in range(27):
                f = (i // 9 / 2, i // 3 % 3 / 2, i % 3 / 2)
                o = [c[0][d] + (c[4][d] - c[0][d]) * f[0] + (c[2][d] - c[0][d]) * f[1] + (c[1][d] - c[0][d]) * f[2] for d in range(3)]
                out.append((b['name'], tuple(sum(o[j] * m[3 * j + d] for j in range(3)) / U + m[9 + d] / U for d in range(3))))
    return out


def nearest(a, b, c=1.0):
    """The two named points of a and b nearest each other (c: that far or more)."""
    box = {}
    for n, q in b:
        box.setdefault(tuple(math.floor(v / c) for v in q), []).append((n, q))
    best = (c, '-')
    for n, q in a:
        x, y, z = (math.floor(v / c) for v in q)
        for cell in ((i, j, k) for i in (x - 1, x, x + 1) for j in (y - 1, y, y + 1) for k in (z - 1, z, z + 1)):
            for m, w in box.get(cell, ()):
                d = math.dist(q, w)
                if d < best[0]:
                    best = (d, m, n)
    return best


def check(a, b):
    s = Scene(a, b)
    worst = {}
    for i in range(round((s.end - WALK + 1.2) / 0.15)):
        t = WALK - 1.2 + i * 0.15
        s.pose(t)
        what = 'carried' if t < WALK else 'laid down' if t < WALK + DOWN else 'asked' if t < s.end - 2.6 else 'getting up'
        hurt, own = points(s.b), points(s.a)
        low = min(hurt, key=lambda q: q[1][1])
        low2 = min((q for q in own if not q[0].endswith('_foot')), key=lambda q: q[1][1])
        near = nearest(hurt, [q for q in own if not q[0].startswith('mandible')])
        for k, v in (('hurt lowest', (low[1][1], low[0])), ('carrier lowest', (low2[1][1], low2[0])), ('nearest', near)):
            if v[0] < worst.get((what, k), (9,))[0]:
                worst[what, k] = (*v, t)
    return [f'{a:g} mm carries {b:g} mm: {w}, {k} {v[0]:.2f} px {" ".join(map(str, v[1:-1]))} at {v[-1]:.1f} s' for (w, k), v in worst.items()]


def cams(s, t):
    A = s.a
    z = -(min(t, WALK) - WALK) * 1.7 * A.L if t < WALK else 0
    k = ease((t - WALK - 1) / 1.5)
    m = z + s.lie * (0.6 + 0.4 * k)
    return [{'from': ((24 - 2 * k) * U, 12 * U, (m - 13 - 5 * k) * U), 'to': (1 * U, 2 * U, m * U), 'fov': FOV, 'fixed': True},
            {'from': ((-26 + 6 * k) * U, (5 + 14 * k) * U, m * U), 'to': (k * U, 2 * U, m * U), 'fov': FOV, 'fixed': True}]


def main():
    mm = [float(v[:-2]) for v in sys.argv if v.endswith('mm')] or [15.0, 15.0]
    args = [v for v in sys.argv[1:] if not v.endswith('mm')]
    out, what = Path(args[0]), args[1]
    if what == 'check':
        from concurrent.futures import ProcessPoolExecutor
        jobs = [(15, 15), (15, 18), (18, 11), (8, 9.5)]
        with ProcessPoolExecutor(4) as pool:
            for lines in pool.map(check, *zip(*jobs)):
                print('\n'.join(lines))
        return
    s = Scene(*mm)
    w, h = 640, 480
    with cf.Stage([s.a, s.b], cams=cams(s, 0), size=(w, h), ground=U) as st:
        def picture(t):
            st.cams = [st._cam(c, (0, 0, 0), 1) for c in cams(s, t)]
            im = Image.new('RGB', (w * 2, h))
            for i, q in enumerate(st.pictures(s.pose(t))):
                im.paste(q, (i * w, 0))
            return im
        if what == 'look':
            ts = [float(v) for v in args[2:]]
            sheet = Image.new('RGB', (w * 2 * 2, h * ((len(ts) + 1) // 2)))
            for i, t in enumerate(ts):
                sheet.paste(picture(t), (i % 2 * w * 2, i // 2 * h))
            sheet.resize((sheet.width * 7 // 10, sheet.height * 7 // 10)).save(out / f'rescue_{mm[0]:g}_{mm[1]:g}.jpg', quality=90)
        else:
            a, b = float(args[2]), min(s.end, float(args[3]))
            ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', '30', '-i', '-', '-c:v', 'libx264', '-crf', '20', '-pix_fmt', 'yuv420p',
                                   str(out / f'rescue_{mm[0]:g}_{mm[1]:g}_{a:g}.mp4')], stdin=subprocess.PIPE)
            for i in range(round((b - a) * 30)):
                buf = io.BytesIO()
                picture(a + i / 30).save(buf, 'JPEG', quality=92)
                ff.stdin.write(buf.getvalue())
            ff.stdin.close()
            ff.wait()


if __name__ == '__main__':
    main()
