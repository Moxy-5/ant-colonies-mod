"""A look at tunnels half a block wide and half a block tall, cut open like an ant farm (the user's idea, 2026-12-23): the game's own termites and
Matabele ants at their real sizes (InsectSizes: 30 mm a block). Upper tunnel: Matabele ants as they are; lower: made smaller, so that two can pass.
Second film (legs): full-size Matabele ants that draw their legs in underground and
fan out in a chamber (Astra's idea).  Nothing in the game uses this.     python tools/half_tunnels.py OUT [look|holes|film A B|measure|legslook|legsfilm A B|legscheck]"""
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


NEW = Path(r'C:\Users\jfena\.codex\worktrees\astra-colonies\Ant Mod\Blockbench\Phase-8C\Matabele\Coal-polish\Blend polished')


class Walker(cf.Actor):
    folder = None

    def __init__(self, name, label, share=1.0):
        super().__init__(name, label=label)
        if self.folder:
            geo = json.loads(Path(f'{self.folder}.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]
            self.bones, self.texture = geo['bones'], Path(f'{self.folder}.png')
            self.tw, self.th = geo['description']['texture_width'], geo['description']['texture_height']
            self.model = cf.lab.Model(name, bones=self.bones)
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


class Narrow(Walker):
    """A Matabele whose feet can stand closer in. stance(gone): 1 as she walks now, less: her feet that much nearer her middle line. A foot
    keeps the stance it was set down with until it is lifted, so it never slides."""
    LEGS = ('l1', 'l2', 'l3', 'r1', 'r2', 'r3')

    def __init__(self, name, label, share=1.0, new=False):
        if new:                                     # Astra's approved redesign of the big one (only read, from Astra's folder)
            self.folder = NEW
        super().__init__(name, label, share)
        self.k = self.size / U                      # her model's units as pixels
        by = {b['name']: b for b in self.data()['bones']}
        self.tips, self.down, self.home, self.pairs = {}, {}, {}, 0.0
        for g in self.LEGS:
            pts = [q for c in by[f'leg_{g}_foot']['cubes'] for q in c['c']]
            y = min(q[1] for q in pts)
            lo = [q for q in pts if q[1] < y + .3]
            self.tips[g] = tuple(sum(q[i] for q in lo) / len(lo) for i in range(3))
            hs = [self.model.world(f'leg_{g}_foot', self.tips[g], cf.as_lab(cf.clip_pose(self.walk, self.T * i / 40)))[1] for i in range(40)]
            self.home[g] = self.model.world(f'leg_{g}_foot', self.tips[g], {})[2]
            low = min(hs) + .12 * (max(hs) - min(hs))
            on = [h <= low for h in hs]
            start = next(i for i in range(40) if on[i] and not on[i - 1])
            n = next(i for i in range(1, 41) if not on[(start + i) % 40])
            self.down[g] = (start / 40, n / 40)     # where in the stride it comes down, and how long it stays

    def stood(self, gone, stance, still=0.0):
        """The walk at so many stage units, with its feet put where the stance has them."""
        P = self.speed * self.T
        ph = gone / P
        p = cf.as_lab(cf.clip_pose(self.walk, (ph % 1) * self.T))
        want = {}
        for g in self.LEGS:
            a, n = self.down[g]
            u = ph - a
            i = u // 1
            f = u - i
            lead = -self.home[g] * self.size * self.pairs      # how far ahead of her middle this foot is put
            s = stance((i + a) * P + lead)
            if f > n:
                v = (f - n) / (1 - n)
                s += (stance((i + 1 + a) * P + lead) - s) * v * v * (3 - 2 * v)
            q = self.model.world(f'leg_{g}_foot', self.tips[g], p)
            ahead = {'1': -.8, '2': 0.0, '3': .8}[g[1]] / self.k * min(1.0, (1 - s) / .45) if s < 1 else 0.0
            want[g] = (q[0] * s, q[1], q[2] + ahead)
        self.miss = max(self._leg(p, g, q) for g, q in want.items()) * self.k
        return p

    def _leg(self, p, g, goal):
        bones = (f'leg_{g}', f'leg_{g}_lower')
        zero = ((0, 0, 0), (0, 0, 0), (1, 1, 1))
        base = [p.get(b, zero) for b in bones]
        v = [0.0] * 5

        def put(v):
            for b, o, d in zip(bones, base, ((v[0], v[1], v[2]), (v[3], 0, v[4]))):
                p[b] = (tuple(x + y for x, y in zip(o[0], d)), o[1], o[2])
            return self.model.world(f'leg_{g}_foot', self.tips[g], p)
        for _ in range(16):
            q = put(v)
            e = [b - a for a, b in zip(q, goal)]
            if max(map(abs, e)) < .01:
                break
            J = []
            for i in range(5):
                w = list(v)
                w[i] += 1
                J.append([y - x for x, y in zip(q, put(w))])
            c = .002
            M = [[sum(J[i][k] * J[j][k] for k in range(3)) + (c if i == j else 0) for j in range(5)] + [sum(J[i][k] * e[k] for k in range(3)) - c * .1 * v[i]] for i in range(5)]
            for i in range(5):
                for j in range(i + 1, 5):
                    k = M[j][i] / M[i][i]
                    M[j] = [x - k * y for x, y in zip(M[j], M[i])]
            d = [0.0] * 5
            for i in range(4, -1, -1):
                d[i] = (M[i][5] - sum(M[i][j] * d[j] for j in range(i + 1, 5))) / M[i][i]
            big = max(1.0, max(map(abs, d)) / 20)
            v = [x + y / big for x, y in zip(v, d)]
        q = put(v)
        return max(abs(a - b) for a, b in zip(q, goal))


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


# --- coming out, pair by pair (Astra's idea): the front legs spread first, then the middle ones, then the hind ones ----------
OUT_END = 8.5


def out_scene():
    # opened from above: a floor, and the tunnel's two walls up to its roof
    c = {(x, y, z) for x in range(-7, 7) for y in range(0, 3) for z in range(-HALF, HALF)}
    soil = Soil(c - {q for q in c if q[1] and ((q[0] in (0, 1)) or (q[2] < MOUTH and -6 <= q[0] <= 5 and q[2] > -HALF))})
    cast, plan = [], {}
    for i, (share, tight, lane, stop, late) in enumerate(((1.2, .48, 2.0, -27.0, 0.0), (1.0, .55, -7.0, -22.0, 20.0))):
        a = Narrow('matabele_major', f'c{i}', share, new=True)
        a.lift, a.pairs = 4 * U, 1.0
        cast.append(a)
        plan[a.label] = (a, tight, lane, stop, late)
    smooth = lambda v: (lambda v: v * v * (3 - 2 * v))(max(0.0, min(1.0, v)))  # noqa: E731

    def pose_at(t):
        import math
        out = {}
        for k, (a, tight, lane, stop, late) in plan.items():
            z0, fast = 4 + late, 6.0
            far, gone = z0 - stop, fast * t
            if gone > far - 3:
                gone = far - 3 + 3 * (1 - 2.718 ** (-(gone - far + 3) / 3))
            x = lambda z: 4 + (lane - 4) * smooth((-15 - z) / 11)  # noqa: E731
            z = z0 - gone
            a.at = (x(z) * U, z * U)
            stand = smooth((fast * t - far) / 4)
            a.yaw = math.degrees(math.atan2(x(z + .5) - x(z - .5), 1.0)) * (1 - stand)
            # the edge is at -8: a foot put down a little beyond it stands wide
            p = a.stood(gone * U, lambda q: tight + (1 - tight) * smooth((-8.5 - (z0 - q / U)) / 1.5))
            if stand and a.idle:
                q, zero = cf.as_lab(cf.clip_pose(a.idle, t)), ((0, 0, 0), (0, 0, 0), (1, 1, 1))
                p = {b: tuple(tuple(m + (n - m) * stand for m, n in zip(u, w)) for u, w in zip(p.get(b, zero), q.get(b, zero))) for b in {*p, *q}}
            out[k] = p
        return out

    def hidden(t):
        return {k: [b['name'] for b in v[0].bones] for k, v in plan.items() if abs(v[0].at[1]) > (HALF * 4 - 1) * U}
    return [soil, *cast], pose_at, hidden, plan


def out_cams(t):
    return [{'from': (15 * U, 18 * U, -46 * U), 'to': (2.5 * U, 4 * U, -15 * U), 'fov': 32, 'fixed': True}, {'from': (4.1 * U, 66 * U, -14 * U), 'to': (4 * U, 4 * U, -14 * U), 'fov': 21, 'fixed': True}]


def out_check():
    """How wide each pair stands as she comes out (pixels, foot to foot), widths with the new model, and feet that slide."""
    for share, stance in ((1, 1), (1, IN), (1.2, .48)):
        print(f'new model, {15 * share:.0f} mm, feet at {stance}:', *(f'{v:.2f}' for v in widths(share, stance, True)), '(wide, tall, feet miss by)')
    _, pose_at, _, plan = out_scene()
    a = plan['c0'][0]
    prev, worst, wall = {}, 0.0, 9.0
    for i in range(round(4.2 * 60)):
        t = i / 60
        p = pose_at(t)['c0']
        w = {g: a.world(f'leg_{g}_foot', a.tips[g], p) for g in a.LEGS}
        gone = 6 * t * U / (a.speed * a.T)
        for g in a.LEGS:
            c, n = a.down[g]
            if .05 < (gone - c) % 1 < n - .05 and a.yaw == 0:
                worst = max(worst, *(abs(w[g][j] - prev[g][j]) / U for j in (0, 2))) if g in prev else worst
                prev.setdefault(g, w[g])
            else:
                prev.pop(g, None)
            if w[g][2] / U > -8:
                wall = min(wall, 4 - abs(w[g][0] / U - 4))
        if i % 20 == 0:
            print(f'{t:.2f} s, her middle at {a.at[1] / U + 8:+.1f} from the edge: front {abs(w["l1"][0] - w["r1"][0]) / U:.1f}, middle {abs(w["l2"][0] - w["r2"][0]) / U:.1f}, hind {abs(w["l3"][0] - w["r3"][0]) / U:.1f}')
    print(f'most a foot moves while down {worst:.2f}; nearest a foot in the tunnel comes to its wall {wall:.2f}')


# --- legs in: two full-size ones pass, then a file of them comes out into a chamber and fans out -------------------------------
IN, CUT, LEGS_END = .55, 5.0, 12.5
MOUTH = -2                                          # the chamber: from here on (cubes along z)


def nest():
    c = {(x, y, z) for x in range(-7, 2) for y in range(0, 8) for z in range(-HALF, HALF)}
    tunnel = {q for q in c if q[0] in (0, 1) and q[1] in (1, 2)}
    room = {q for q in c if q[0] >= -5 and 1 <= q[1] <= 5 and -HALF + 1 <= q[2] < MOUTH}
    return Soil(c - tunnel - room, grass=7)


def legs_scene():
    """The tunnel's middle is x = 4 pixels here; the chamber opens behind it."""
    soil, cast, plan = nest(), [], {}
    for k, way in (('a', 1), ('b', -1)):
        a = Narrow('matabele_major', k)
        a.lift, a.yaw = 4 * U, 0 if way == 1 else 180
        cast.append(a)
        plan[k] = (a, 'pass', way)
    for i, (n, lane, stop, late) in enumerate((('matabele_major', 2.0, -23.0, 0.0), ('matabele_major', -8.0, -20.0, 13.0), ('matabele_minor', 7.0, -14.0, 23.0))):
        a = Narrow(n, f'c{i}')
        a.lift = 4 * U
        cast.append(a)
        plan[a.label] = (a, 'file', (lane, stop, late))
    s = Walker('termite_major_soldier', 'soldier')
    s.lift, s.yaw, s.at = 4 * U, 180, (-2 * U, -39 * U)
    f = json.loads((cf.ASSETS / 'animations/entity/termite_major_soldier.animation.json').read_text(encoding='utf-8'))['animations']
    smooth = lambda v: (lambda v: v * v * (3 - 2 * v))(max(0.0, min(1.0, v)))  # noqa: E731

    def pose_at(t):
        out = {}
        for k, (a, what, v) in plan.items():
            if what == 'pass':
                gone = 8.0 * t
                a.at = ((4 + 1.95 * v) * U, (20 + v * (22 - gone)) * U)
                out[k] = a.stood(gone * U, lambda q: IN)
            else:
                lane, stop, late = v
                z0, fast, s1 = 8 + late, 8.0, t - CUT
                far = z0 - stop
                gone = fast * max(0.0, s1)
                if gone > far - 3:                  # comes to a stand
                    gone = far - 3 + 3 * (1 - 2.718 ** (-(gone - far + 3) / 3))
                stand = smooth((fast * s1 - far) / 4)
                x = lambda z: 4 + (lane - 4) * smooth((-9 - z) / 15)  # noqa: E731
                z = z0 - gone
                a.at = (x(z) * U, z * U)
                import math
                a.yaw = math.degrees(math.atan2(-(x(z - .5) - x(z + .5)), 1.0)) * (1 - stand)
                wide = lambda q: IN + (1 - IN) * smooth((-8 - (z0 - q / U)) / 9)  # noqa: E731    once her middle is out of the tunnel
                p = a.stood(gone * U, wide)
                if stand and a.idle:
                    q = cf.as_lab(cf.clip_pose(a.idle, t))
                    zero = ((0, 0, 0), (0, 0, 0), (1, 1, 1))
                    p = {b: tuple(tuple(m + (n - m) * stand for m, n in zip(u, w)) for u, w in zip(p.get(b, zero), q.get(b, zero))) for b in {*p, *q}}
                out[k] = p
        up = smooth((t - CUT - 3.0) / .5)
        p = cf.as_lab(cf.clip_pose(s.idle, t))
        for b, (rx, ry) in {'head': (10, 0), 'mandible_l': (0, -24), 'mandible_r': (0, 24)}.items():
            if b in {q['name'] for q in s.bones}:
                o = p.get(b, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
                p[b] = ((o[0][0] + rx * up, o[0][1] + ry * up, o[0][2]), o[1], o[2])
        out['soldier'] = p
        return out

    def hidden(t):
        h = {k: [b['name'] for b in a.bones] for k, (a, what, _) in plan.items() if (what == 'pass') != (t < CUT) or abs(a.at[1]) > (HALF * 4 - 1) * U}
        if t < CUT:
            h['soldier'] = [b['name'] for b in s.bones]
        return h
    return [soil, *cast, s], pose_at, hidden, plan


def legs_cams(t):
    if t < CUT:
        return [{'from': (150, 16 * U, 20 * U), 'to': (0, 9 * U, 20 * U), 'fov': 32, 'fixed': True}, {'from': (95, 17 * U, -20), 'to': (4 * U, 6 * U, 21 * U), 'fov': 32, 'fixed': True}]
    return [{'from': (195, 22 * U, -20 * U), 'to': (0, 8 * U, -20 * U), 'fov': 30, 'fixed': True}, {'from': (112, 19 * U, -46 * U), 'to': (-2 * U, 6 * U, -22 * U), 'fov': 40, 'fixed': True}]


def widths(share, stance, new=False):
    a = Narrow('matabele_major', 'x', share, new)
    lo, hi, top, miss = 9e9, -9e9, 0, 0
    data = a.data()['bones']
    for i in range(24):
        p = a.stood(a.speed * a.T * i / 24, lambda q: stance)
        miss = max(miss, a.miss)
        for m, b in zip(a.matrices(p), data):
            if 'anten' in b['name']:
                continue
            for q in b['cubes']:
                for c in q['c']:
                    x, y = ((c[0] * m[j] + c[1] * m[3 + j] + c[2] * m[6 + j] + m[9 + j]) / U for j in (0, 1))
                    lo, hi, top = min(lo, x), max(hi, x), max(top, y)
    return hi - lo, top, miss


def legs_check():
    """Width of the tunnel walk for the usual big one and the biggest, and how far a foot that is down slides, all in pixels."""
    for share, stance in ((1, 1), (1, IN), (1.2, IN), (1.2, .48)):
        w, h, miss = widths(share, stance)
        print(f'length {15 * share / 30 * 16:.1f}, feet at {stance}: {w:.2f} wide, {h:.2f} tall, feet miss their spot by {miss:.2f}')
    a = Narrow('matabele_major', 'x')                                   # straight on, her stance opening on the way
    P, prev, worst = a.speed * a.T, {}, 0.0
    for i in range(400):
        gone = 6 * P * i / 400
        a.at = (0, -gone)
        p = a.stood(gone, lambda q: IN + (1 - IN) * max(0.0, min(1.0, (q / P - 2) / 2)))
        for g in a.LEGS:
            c, n = a.down[g]
            f = (gone / P - c) % 1
            q = a.world(f'leg_{g}_foot', a.tips[g], p)
            if .05 < f < n - .05:
                if g in prev:
                    worst = max(worst, abs(q[0] - prev[g][0]) / U, abs(q[2] - prev[g][2]) / U)
                else:
                    prev[g] = q
            else:
                prev.pop(g, None)
    print(f'most a foot moves while it is down: {worst:.2f} pixels')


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
    if what == 'legscheck':
        return legs_check()
    if what == 'outcheck':
        return out_check()
    legs, coming = what.startswith('legs'), what.startswith('out')
    view, end = (legs_cams, LEGS_END) if legs else (out_cams, OUT_END) if coming else (cams, SECONDS)
    if legs:
        cast, pose_at, hidden, _ = legs_scene()
    if coming:
        cast, pose_at, hidden, _ = out_scene()
    with cf.Stage(cast, cams=view(0), size=(760, 480), ground=U) as s:
        slowly = f'{float(sys.argv[5]):g} times slower' if len(sys.argv) > 5 else ''

        def picture(t):
            s.cams = [s._cam(c, (0, 0, 0), 1) for c in view(t)]
            p = pose_at(t)
            im = Image.new('RGB', (1520, 480))
            for i, q in enumerate(s.pictures(p, hidden=hidden(t))):
                im.paste(q, (i * 760, 0))
            if coming and slowly:
                d, f = ImageDraw.Draw(im), cf.font(20)
                d.rectangle([6, 6, 20 + d.textlength(slowly, font=f), 36], fill=(28, 26, 24))
                d.text((12, 10), slowly, font=f, fill=(240, 236, 228))
            elif coming:
                pass
            elif legs:
                d, f = ImageDraw.Draw(im), cf.font(20)
                word = 'Full-size Matabeles, legs drawn in' if t < CUT else 'Out of the tunnel, legs out'
                d.rectangle([6, 6, 20 + d.textlength(word, font=f), 36], fill=(28, 26, 24))
                d.text((12, 10), word, font=f, fill=(240, 236, 228))
            else:
                draw(im, t, 760)
            return im
        if what in ('look', 'legslook', 'outlook'):
            ts = [1.2, 2.7, 4.0, 6.5, 8.0, 9.2, 10.5, 13.0] if legs else [1.0, 1.6, 2.1, 2.6, 3.2, 4.2, 6.0, 8.0] if coming else [1.5, 4.2, 6.0, 9.2, 10.6, 12.6]
            sheet = Image.new('RGB', (1520, 480 * len(ts)))
            for i, t in enumerate(ts):
                sheet.paste(picture(t), (0, 480 * i))
            sheet.save(out / f'{what}.jpg', quality=88)
        elif what in ('film', 'legsfilm', 'outfilm'):
            a, b = float(sys.argv[3]), min(end, float(sys.argv[4]))
            ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', '30', '-i', '-', '-c:v', 'libx264', '-crf', '20', '-pix_fmt', 'yuv420p',
                                   str(out / f'{what}_{a:g}{"slow" if len(sys.argv) > 5 else ""}.mp4')], stdin=subprocess.PIPE)
            slow = float(sys.argv[5]) if len(sys.argv) > 5 else 1
            for i in range(round((b - a) * slow * 30)):
                buf = io.BytesIO()
                picture(a + i / 30 / slow).save(buf, 'JPEG', quality=92)
                ff.stdin.write(buf.getvalue())
            ff.stdin.close()
            ff.wait()


if __name__ == '__main__':
    main()
