"""Driver ants, animation 9 of 10: Bite and hold (2026-12-22; docs/plans/driver-ants-ten/bite.md). A soldier meets a blade of grass that
sways over the trail, lunges, grips, tugs, is nearly lifted when it springs back, braces her feet again one after another without ever
opening her jaws, and lets go in peace. A worker's bite is the short form of the same.

    python tools/driver_ants_bite.py OUT [poses|check|sheet|film|slow|worker|join] [soldier|medium|small]   (film, slow and worker first, then join)

A score is a list of moments (when, what the pose becomes, how quick, how settled); every part runs after its moment on a spring of its
own, so the body starts and the rest follows. The feet have a list of steps; a foot that is not stepping stays on its spot. While she
holds, the blade is bent, not she: its shape is the least bend that still puts the gripped spot between her jaws.
"""
import io
import math
import random
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import anim_lab as lab  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_walk as wk  # noqa: E402

smooth, ONE, HZ = wk.smooth, (1, 1, 1), 240
FILMS = da.cf.ROOT / 'Blockbench/Driver-ant-films/films'


# --- the blade of grass: a chain of blocks that bends and springs -------------------------------------------------------
class Blade(da.Body):
    """Flat blocks on end, rooted at (0, 0, 0) of its own frame. A shape is a list of bends (towards her) and a list of side bends."""
    N, LONG = 11, 1.75
    REST = [14, 6, 7, 8, 9, 10, 11, 11, 11, 10, 9]    # how it grows, degrees at each joint, from the ground up

    def __init__(self, size=1.0, label='blade', wide=1.0, grip=10.0):
        self.grip = grip                            # how many blocks up the gripped spot is
        self.name, self.label, self.size = 'blade', label, size
        self.at, self.yaw, self.lift, self.hidden = (0.0, 0.0), 0.0, 0.0, set()
        self.bones, self.tw, self.th = [], 32, 32
        for i in range(self.N):
            k = i / (self.N - 1)
            w, d = wide * (2.3 - 1.5 * k ** 1.3), .75 - .2 * k
            self._block(f'b{i}', w, self.LONG + .22, d, i)
        for i, (x, z, h) in enumerate(((-1.7, .8, 3.4), (-2.1, 1.0, 2.6), (1.9, -.7, 2.7), (2.3, -.8, 2.0))):   # two short ones beside it
            self._block(f's{i}', 1.3 - .35 * (i % 2), h, .55, 2 + i, (x, 0 if i % 2 == 0 else 3.2 if i == 1 else 2.5, z), (14 * (1 if i > 1 else -1) * (1 + i % 2), 10 * (1 + i % 2)))
        self.png = self._coat()
        self.model = lab.Model('driver_ant_blade', bones=self.bones)
        self.pivot = {b['name']: list(b['pivot']) for b in self.bones}
        soft = [1 / (2.6 - 1.9 * i / (self.N - 1)) for i in range(self.N)]         # the thin end gives more than the foot
        self.soft = soft + [q / 1.4 for q in soft]

    def _block(self, name, w, h, d, row, at=(0, 0, 0), lean=None):
        u, v = (row * 5) % 25, (row * 3) % 12
        face = {f: {'uv': [u, v], 'uv_size': [5, 6]} for f in ('north', 'south')}
        face.update({f: {'uv': [u, v], 'uv_size': [1, 6]} for f in ('east', 'west')})
        face.update({f: {'uv': [u, v], 'uv_size': [5, 1]} for f in ('up', 'down')})
        b = {'name': name, 'pivot': list(at), 'cubes': [{'origin': [at[0] - w / 2, at[1], at[2] - d / 2], 'size': [w, h, d], 'uv': face}]}
        if lean:
            b['rotation'] = [lean[1], 0, lean[0]]
        self.bones.append(b)

    @staticmethod
    def _coat():
        im, r = Image.new('RGBA', (32, 32)), random.Random(4)
        for y in range(32):
            for x in range(32):
                base = ((104, 142, 58), (126, 164, 70), (150, 184, 88), (122, 160, 68), (98, 134, 54))[x % 5]   # the pale rib in the middle
                k = r.randint(-7, 7)
                im.putpixel((x, y), tuple(int(c + k) for c in base) + (255,))
        buf = io.BytesIO()
        im.save(buf, 'PNG')
        return buf.getvalue()

    @staticmethod
    def ways(v):
        """Which way each block points."""
        n, a, b, out = len(v) // 2, 0.0, 0.0, []
        for i in range(n):
            a, b = a + math.radians(v[i]), b + math.radians(v[n + i])
            out.append((math.sin(b), math.cos(b) * math.cos(a), math.cos(b) * math.sin(a)))
        return out

    def spot(self, v, k=None):
        k = k or self.grip
        w, i = self.ways(v), min(int(k), self.N - 1)
        return [self.LONG * (sum(q[c] for q in w[:i]) + w[i][c] * (k - i)) for c in range(3)]

    def lean(self, v, k):
        """How the spot k moves as each joint bends by a degree."""
        n, a, b, up, side = self.N, 0.0, 0.0, [], []
        for i in range(n):
            a, b = a + math.radians(v[i]), b + math.radians(v[n + i])
            u = self.LONG * math.radians(1) * max(0.0, min(1.0, k - i))
            up.append([0.0, -u * math.cos(b) * math.sin(a), u * math.cos(b) * math.cos(a)])
            side.append([u * math.cos(b), -u * math.sin(b) * math.cos(a), -u * math.sin(b) * math.sin(a)])
        for r in (up, side):                        # a joint takes everything above it along
            for i in range(n - 2, -1, -1):
                r[i] = [p + q for p, q in zip(r[i], r[i + 1])]
        return up + side

    def through(self, rest, goal, k=None):
        """The least bend from its own shape that brings the spot k to the goal (its own frame)."""
        v, m = list(rest), 2 * self.N
        for _ in range(80):
            q, J = self.spot(v, k), self.lean(v, k or self.grip)
            want = [goal[c] - q[c] + sum(J[i][c] * (v[i] - rest[i]) for i in range(m)) for c in range(3)]
            M = [[sum(J[i][c] * J[i][d] * self.soft[i] for i in range(m)) + (1e-7 if c == d else 0) for d in range(3)] for c in range(3)]
            x, y = da.cross(M[1], M[2]), sum(p * r for p, r in zip(M[0], da.cross(M[1], M[2])))
            inv = [x, da.cross(M[2], M[0]), da.cross(M[0], M[1])]                 # M is its own mirror, so rows will do
            f = [sum(inv[c][d] * want[d] for d in range(3)) / y for c in range(3)]
            step = [rest[i] + self.soft[i] * sum(J[i][c] * f[c] for c in range(3)) - v[i] for i in range(m)]
            big = max(map(abs, step))
            v = [p + r * min(.6, 8 / max(1e-9, big)) for p, r in zip(v, step)]
            if big < 1e-3:
                break
        return v

    def shape(self, v):
        out, p, a, b, n = {}, [0.0] * 3, 0.0, 0.0, self.N
        for i, w in enumerate(self.ways(v)):
            a, b = a + math.radians(v[i]), b + math.radians(v[n + i])
            x = [math.cos(b), -math.sin(b) * math.cos(a), -math.sin(b) * math.sin(a)]
            out[f'b{i}'] = (da.euler(da.tr([x, list(w), da.cross(x, w)])), tuple(p), ONE)
            p = [q + r * self.LONG for q, r in zip(p, w)]
        return out


# --- the scores ---------------------------------------------------------------------------------------------------------
# Words: up, fwd, left: where the body goes. nose, turn, roll: the body. chest, head, look, tilt, waist, wag (to the side), belly, bwag.
# lu, lo, ru, ro: left and right feeler (up, outwards), lt, rt: their outer halves (up).
START = dict(up=0, fwd=0, left=0, nose=0, turn=0, roll=0, chest=0, head=-4, look=0, tilt=0, waist=0, wag=0, belly=4, bwag=0,
             lu=4, lo=14, ru=-4, ro=8, lt=2, rt=-6)
# how quick each part is beside the body, and how loose
PART = {**{k: (1.0, 0) for k in ('up', 'fwd', 'left', 'nose', 'turn', 'roll', 'chest')}, **{k: (.85, -.08) for k in ('head', 'look', 'tilt')},
        **{k: (.75, -.12) for k in ('waist', 'wag')}, **{k: (.6, -.2) for k in ('belly', 'bwag')}, **{k: (.9, -.15) for k in ('lu', 'lo', 'ru', 'ro', 'lt', 'rt')}}
BACK = dict(lu=30, lo=62, ru=30, ro=62, lt=16, rt=16)     # the feelers folded back out of harm's way

SOLDIER = dict(
    who='soldier', seconds=11.4, snap=1.90, free=9.05, wide=50, reach=.85, dip=1.3,      # reach: from the grass's foot to the gripped spot, straight, against the way along it, when nothing pulls
   
    moments=[
        (0.00, dict(), 2, 1),
        (0.45, dict(look=7, turn=1.5, lu=16, lo=2, lt=10, ru=2, ro=16), 1.6, .9),
        (0.80, dict(look=2, turn=.5, head=0, lu=30, lo=-4, lt=22, ru=12, ro=10, rt=4), 2.2, .9),
        (1.12, dict(look=0, turn=0, head=2, ru=28, ro=4, rt=16), 5, .9),                               # it touched her: both stop
        (1.40, dict(up=-1.0, fwd=-1.3, nose=-3, chest=0, head=16, waist=-3, belly=12, **BACK), 3.6, .95),       # she gathers
        (1.74, dict(up=1.3, fwd=1.7, nose=22, chest=10, head=8, waist=-14, belly=0, lu=44, ru=44), 7.5, .8),        # the lunge
        (1.96, dict(up=.5, fwd=1.0, nose=15, chest=5, head=2, waist=-9, belly=6), 4.2, .5),
        (2.25, dict(up=-.4, fwd=-.3, nose=7, chest=0, head=2, waist=-7, belly=3, lu=26, ru=22, lo=44, ro=50, lt=6, rt=0), 2.4, .6),      # and holds
        (3.95, dict(up=-.7, fwd=-1.2, nose=7, head=4, waist=-8, belly=4), 2.4, .8),                  # leans back
        (4.55, dict(up=-.9, fwd=-3.6, nose=14, chest=3, head=9, waist=-17, belly=4, lu=34, ru=34), 1.9, .8),       # all her weight
        (5.42, dict(up=1.9, fwd=.35, nose=35, chest=4, head=3, roll=6, waist=-21, belly=6, lu=44, ru=30, lo=24, ro=66), 2.8, .55),        # it springs back
        (6.35, dict(up=1.9, fwd=.2, nose=33, roll=-5, turn=-4, lu=26, ru=26), 1.9, .7),
        (6.85, dict(up=1.5, fwd=-.6, nose=25, chest=3, roll=3, turn=2, waist=-17, belly=6), 2.2, .75),
        (7.35, dict(up=.4, fwd=-1.9, nose=17, chest=1, head=5, roll=0, turn=0, waist=-14, belly=4, lu=22, ru=22, lo=44, ro=44), 1.9, .8),
        (7.80, dict(up=-1.0, fwd=-2.6, nose=11, chest=1, head=7, waist=-14, belly=2), 2.0, .8),
        (8.40, dict(up=.4, fwd=-.2, nose=13, chest=4, head=5, waist=-9, belly=4, lu=14, lo=26, ru=16, ro=30), 1.15, 1),        # she gives it back
        (9.05, dict(up=.4, fwd=-.1, nose=12, chest=4, head=4), 1.2, 1),
        (9.45, dict(up=-.1, fwd=-.6, nose=1, chest=0, head=-6, waist=-1, belly=4, lu=8, lo=14, ru=-2, ro=12, lt=2, rt=-4), 1.0, .95),
        (10.0, dict(look=8, turn=2, wag=-3, bwag=-5, head=-5, lu=-8, lo=14, lt=-14, ru=2, ro=6, rt=-6), 1.1, .95)],
    # when the foot leaves, when it lands, where (left, forward of its home; hers: the left side is +), how high
    steps={'l1': [(1.70, 1.93, (1.4, .5), 1.5), (4.08, 4.30, (1.6, -1.0), .9), (4.62, 4.82, (1.7, -2.6), .8), (5.44, 7.30, (1.7, -1.9), 'air'), (9.6, 9.86, (.6, -.6), .8)],
           'r1': [(1.72, 1.99, (-1.5, .2), 1.7), (4.26, 4.48, (-1.6, -1.9), .9), (4.78, 4.96, (-1.8, -2.8), .8), (5.41, 7.62, (-1.9, -2.2), 'air'), (9.86, 10.12, (-.9, -.9), .8)],
           'l2': [(2.12, 2.32, (.7, -.2), .8), (3.24, 3.44, (1.0, .5), .9), (4.40, 4.60, (.9, -1.4), .8), (5.50, 6.72, (1.1, -.6), 'air'), (9.98, 10.2, (0, 0), .7)],
           'r2': [(2.02, 2.22, (-.7, .2), .8), (4.54, 4.74, (-.9, -1.2), .8), (5.24, 7.00, (-1.3, -.8), 'air'), (9.72, 9.94, (0, 0), .7)],
           'l3': [(4.02, 4.24, (.7, .15), .8), (10.2, 10.42, (0, 0), .7)],
           'r3': [(3.80, 4.02, (-.7, 0), .8), (9.5, 9.72, (0, 0), .7)]},
    hold=[(2.35, 3.95, 1.0), (7.95, 8.45, .55)], strain=[(4.8, 5.4)], swing=[(5.65, 7.0)],
    touch=[(.86, 1.02, 'l')])

WORKER = dict(
    who='medium', seconds=3.6, snap=.80, free=2.45, wide=44, grip=10.35, reach=.87, dip=.8,
    moments=[
        (0.00, dict(lu=14, lo=4, lt=10), 2, 1),
        (0.42, dict(up=-.7, fwd=-1.4, nose=-3, head=9, belly=9, **BACK), 5, .95),
        (0.66, dict(up=.9, fwd=1.4, nose=16, chest=8, head=6, waist=-10, belly=0), 9, .8),
        (0.86, dict(up=-.2, fwd=0, nose=7, chest=1, head=3, waist=-4, belly=5, lu=26, ru=22, lo=44, ro=48), 4, .55),
        (1.30, dict(up=-.6, fwd=-1.4, nose=7, head=5, waist=-7, belly=5), 3.2, .7),
        (1.95, dict(up=.3, fwd=.3, nose=11, chest=4, head=4, belly=4, lu=14, lo=26, ru=14, ro=26), 1.9, 1),
        (2.50, dict(up=0, fwd=-.4, nose=0, chest=0, head=-4, waist=0, belly=4, lu=6, lo=12, ru=-2, ro=10, lt=2, rt=-4), 1.8, .95)],
    steps={'l1': [(.62, .81, (.6, .5), 1.2), (2.7, 2.86, (0, 0), .8)], 'r1': [(.64, .85, (-.7, .5), 1.3), (2.86, 3.02, (0, 0), .8)],
           'l3': [(1.12, 1.27, (.4, -1.0), .8), (2.94, 3.1, (0, 0), .7)], 'r3': [(1.24, 1.39, (-.4, -1.2), .8), (2.78, 2.94, (0, 0), .7)]},
    hold=[(.95, 1.9, .7)], strain=[], swing=[], touch=[(.2, .34, 'l')])

LOOP = 1.6                                          # the hold's loop, seconds: three tugs, no two alike
TUGS = ((.12, 1.0, 1), (.62, .55, -1), (1.02, .8, -1))      # when, how hard, to which side


def tug(t):
    """(how far back she is pulling, how far to the side) in the hold; the same again after LOOP."""
    back = side = 0.0
    for at, hard, way in TUGS:
        u = (t - at) % LOOP
        k = smooth(u / .1) * (1 - smooth((u - .1) / .34))
        back += hard * k
        side += hard * way * k
    return back, side


def during(t, spans, ease=.25):
    return max([k * smooth((t - a) / ease) * smooth((b - t) / ease) for a, b, k in [(*s, 1.0) if len(s) == 2 else s for s in spans]] + [0.0])


class Bite:
    """Her bite, from a score. pose(t): her pose; blade(t): the grass's."""

    def __init__(self, score):
        self.s, self.a = score, da.Ant(score['who'])
        self.b = Blade(size=self.a.size, grip=score.get('grip', 10.0))
        self.w = wk.Walk(self.a, lambda t: (0, 0, 0))              # for its feeler reach only
        self._run()
        self.known = {}
        self.shut = self._shut()
        self.calm = [float(q) for q in Blade.REST] + [0.0] * Blade.N
        # the grass is planted so that its grip spot is where her jaws are when they shut
        j = self.jaw(score['snap'])
        self.b.at = (0.0, 0.0)
        low = self.b.spot(self.calm)
        high = j[1] / self.a.size
        far = math.sqrt((score['reach'] * self.b.grip * Blade.LONG) ** 2 - high ** 2)
        self.calm = self.b.through(self.calm, [low[0], high + score['dip'], far - .5 * score['dip']])         # she takes it as it nods down to her
        self.grab = self.b.through(self.calm, [low[0], high, far])
        low = self.b.spot(self.grab)
        self.b.at = (j[0] - low[0] * self.a.size, j[2] - low[2] * self.a.size)
        self.gone = self.held(score['free'])
        t = sum(score['touch'][0][:2]) / 2                         # a breath of wind dips it as far as her raised feeler
        q = self.a.model.world(*self.w.tip[score['touch'][0][2]], self._pose(t))
        self.dip = self.b.through(self.calm, [(p - o) / self.a.size + (.3 if o == 0 else 0) for p, o in zip(self.a.place(q), (self.b.at[0] + 1e-9, 0, self.b.at[1]))], Blade.N - .15)
        self.last = {}

    # --- the parts on their springs ---
    def _run(self):
        s, n = self.s, round((self.s['seconds'] + 1) * HZ)
        x, v, goal = dict(START), dict.fromkeys(START, 0.0), dict(START)
        for k, q in s['moments'][0][1].items():
            x[k] = goal[k] = q
        soft, f, z, i = dict(goal), 2.0, 1.0, 0
        self.track = {k: [0.0] * n for k in START}
        for m in range(n):
            t = m / HZ
            while i < len(s['moments']) and s['moments'][i][0] <= t:
                _, more, f, z = s['moments'][i]
                goal.update(more)
                i += 1
            for k in START:
                pf, pz = PART[k]
                w = 2 * math.pi * f * pf
                soft[k] += (goal[k] - soft[k]) * min(1, w * 2.2 / HZ)     # so a push grows, not starts at once
                v[k] += (w * w * (soft[k] - x[k]) - 2 * max(.25, z + pz) * w * v[k]) / HZ
                x[k] += v[k] / HZ
                self.track[k][m] = x[k]
        # the back end is dragged along when the front flies up or down
        slow, late = self.track['nose'][0], [0.0] * n
        for m in range(n):
            slow += (self.track['nose'][m] - slow) * 9 / HZ
            late[m] = slow - self.track['nose'][m]
        self.track['belly'] = [q - .55 * r for q, r in zip(self.track['belly'], late)]
        self.track['waist'] = [q + .25 * r for q, r in zip(self.track['waist'], late)]

    def at(self, k, t):
        q = min(max(t * HZ, 0), len(self.track[k]) - 1.001)
        i = int(q)
        r = self.track[k]
        return r[i] + (r[i + 1] - r[i]) * (q - i)

    def words(self, t, settled=None):
        """The pose words at t; settled: the hold for the game, from the body as it is at that moment, the same again after LOOP."""
        s = self.s
        c = {k: self.at(k, settled or t) for k in START}
        breath = math.sin(2 * math.pi * t / LOOP)
        h = 1.0 if settled else during(t, s['hold'])
        back, side = tug(t - s['hold'][0][0])
        q = .045 * during(t, s['strain'], .2) * math.sin(2 * math.pi * 9 * t)           # the strain of the long pull
        c['fwd'] -= .85 * h * back
        c['up'] += -.3 * h * back + .035 * breath + q
        c['nose'] += 2.4 * h * back
        c['turn'] += 3.6 * h * side
        c['look'] -= 2.4 * h * side
        c['wag'] -= 2.5 * h * tug(t - s['hold'][0][0] - .07)[1]
        c['bwag'] -= 6 * h * tug(t - s['hold'][0][0] - .13)[1]
        c['belly'] += 1.3 * breath + 2.5 * h * tug(t - s['hold'][0][0] - .1)[0]
        w = during(t, s['swing'], .3)                       # hanging, she swings a little
        c['turn'] += 3.5 * w * math.sin(2 * math.pi * 1.25 * t)
        c['left'] += .35 * w * math.sin(2 * math.pi * 1.25 * t - .6)
        c['nose'] += 1.6 * w * math.sin(2 * math.pi * 1.7 * t)
        c['wag'] -= 5 * w * math.sin(2 * math.pi * 1.25 * t - 1.1)
        c['lu'] += 2.5 * math.sin(2 * math.pi * 2 / LOOP * t)
        c['ru'] += 2.5 * math.sin(2 * math.pi / LOOP * t + 2)
        return c

    def _pose(self, t, feet=None, jaws=0.0, settled=None):
        c = self.words(t, settled)
        return self.a.pose(up=c['up'], slide=(c['left'], c['fwd']), pitch=c['nose'], yaw=c['turn'], roll=c['roll'], chest=(c['chest'], 0, 0),
                           head=(c['head'], c['look'], c['tilt']), waist=(c['waist'], c['wag'], 0), belly=(c['belly'], c['bwag'], 0), jaws=jaws,
                           feelers=((c['lu'], c['lo']), (c['ru'], c['ro'])), tips=((c['lt'], c['lo'] * .15), (c['rt'], c['ro'] * .15)), feet=feet)

    # --- the jaws ---
    def _ends(self, pose):
        """The two jaw tips' inner sides, in her own units."""
        out = []
        for s in 'lr':
            b = self.a.model.by['mandible_' + s]
            c = min(b['cubes'], key=lambda c: c['origin'][2] + c['size'][2] / 2)
            out.append(self.a.model.world('mandible_' + s, [c['origin'][i] + c['size'][i] / 2 for i in range(3)], pose))
        return out

    def _shut(self):
        """How far the jaws stay open on the blade: its own width between the tips."""
        wide = self.b.bones[int(self.b.grip)]['cubes'][0]['size'][0]
        lo, hi = -25.0, 40.0
        p = lambda j: self.a.pose(jaws=j)  # noqa: E731
        gap = lambda j: (lambda e: abs(e[0][0] - e[1][0]) * (1 if (e[0][0] - e[1][0]) * (p40[0][0] - p40[1][0]) > 0 else -1))(self._ends(p(j)))  # noqa: E731
        p40 = self._ends(p(40))
        for _ in range(30):
            mid = (lo + hi) / 2
            lo, hi = (mid, hi) if gap(mid) < wide + .45 else (lo, mid)
        return lo

    def jaws(self, t):
        s = self.s
        rest, k = 5.0, s['snap']
        opened = smooth((t - (k - .5)) / .34)
        v = rest + (s['wide'] - rest) * opened
        if t > k - .055:
            v = s['wide'] + (self.shut - s['wide']) * min(1, (t - k + .055) / .055) ** 1.6
        if t > s['free']:
            v = self.shut + (30 - self.shut) * smooth((t - s['free']) / .42)
            v += (rest - v) * smooth((t - s['free'] - .75) / .7)
        return v

    def jaw(self, t):
        """Where the held spot is, on the stage."""
        t = round(t, 5)
        if t not in self.known:                     # the camera asks for the same moments again and again
            self.known[t] = self._jaw(t)
        return self.known[t]

    def _jaw(self, t):
        p = self._pose(t, jaws=self.shut)
        e = self._ends(p)
        return self.a.place([(x + y) / 2 for x, y in zip(*e)])

    # --- the grass ---
    def breeze(self, t):
        """Its own nodding: a little deeper just as it brushes her feeler."""
        k = math.sin(2 * math.pi * .55 * t - 2.0) + .35 * math.sin(2 * math.pi * 1.27 * t)
        n = Blade.N
        return [.55 * k * (.4 + .9 * i / n) for i in range(n)] + [.35 * math.sin(2 * math.pi * .43 * t + 1) * (.4 + .8 * i / n) for i in range(n)]

    def held(self, t):
        j = self.jaw(t)
        return self.b.through(self.calm, [(j[0] - self.b.at[0]) / self.a.size, j[1] / self.a.size, (j[2] - self.b.at[1]) / self.a.size])

    def bends(self, t):
        s = self.s
        if t < s['snap']:
            k, n = 1 - smooth((t - s['snap'] + .45) / .4), smooth((t - s['snap'] + .45) / .45)
            a, b, _ = s['touch'][0]
            d = smooth((t - a + .55) / .55) * (1 - smooth((t - b) / .42))
            return [p + k * q * (1 - d) + d * (e - p) + n * (1 - d) * (g - p) for p, q, e, g in zip(self.calm, self.breeze(t), self.dip, self.grab)]
        if t <= s['free']:
            return self.held(t)
        u = t - s['free']
        k, out = smooth((u - .5) / 1.5), []
        for i, (g, c, w) in enumerate(zip(self.gone, self.calm, self.breeze(t))):      # it swings home, the tip a little after the foot
            r = max(0.0, u - .09 * (i % Blade.N) / Blade.N)
            q = 2 * math.pi * 1.35 * r
            out.append(c + (g - c) * math.exp(-2.3 * r) * (math.cos(q) + .27 * math.sin(q)) + k * w)
        return out

    def blade(self, t):
        return self.b.shape(self.bends(t))

    # --- the feet ---
    def feet(self, t):
        """Where each foot is, and which of them stand."""
        out, stand, body = {}, {}, None
        for k in da.LEGS:
            home = self.a.tip[k]
            here, stand[k] = (0.0, 0.0, 0.0), True
            for t0, t1, (x, f), high in self.s['steps'].get(k, ()):
                if t < t0:
                    break
                to = (x, 0.0, f)
                if t >= t1:
                    here = to
                    continue
                stand[k] = False
                if high != 'air':
                    u = (t - t0) / (t1 - t0)
                    e = smooth(u)
                    here = (here[0] + (to[0] - here[0]) * e, high * math.sin(math.pi * u) ** .9, here[2] + (to[2] - here[2]) * e)
                else:                                      # off the ground: it hangs from her, treads, then feels for the ground
                    body = body or self._pose(t)
                    w = 1 if k[0] == 'l' else -1
                    beat = 2 * math.pi * (1.7 * (t - t0) + {'1': 0, '2': .4}[k[1]] + (0 if w > 0 else .5))
                    calm = 1 - .75 * smooth((t - t0 - .9) / .7)
                    q = self.a.model.world('thorax', (home[0] * (1.1 if k[1] == '1' else .8), home[1] + (-.6 if k[1] == '1' else .7) + .7 * calm * math.sin(beat),
                                                         home[2] * .32 + (0 if k[1] == '1' else 1.7) + .75 * calm * math.cos(beat)), body)
                    hang = (q[0] - home[0], max(.7, q[1] - home[1]), home[2] - q[2])
                    a, up, b = smooth((t - t0 - .05) / .4), smooth((t - t0) / .14), smooth((t - t1 + .34) / .34)     # up first, then away
                    here = tuple(p + (h - p) * q for p, h, q in zip(here, hang, (a, up, a)))
                    here = (here[0] + (to[0] - here[0]) * smooth((t - t1 + .34) / .26), here[1] * (1 - b), here[2] + (to[2] - here[2]) * smooth((t - t1 + .34) / .26))
                break
            out[k] = here
        return out, stand

    def pose(self, t):
        feet, self.stand = self.feet(t)
        self.where = feet
        p = self._pose(t, feet, self.jaws(t))
        self.missed = dict(self.a.missed)
        for a, b, s in self.s['touch']:                     # a feeler's tip on the grass
            k = smooth((t - a + .2) / .2) * smooth((b + .28 - t) / .2)
            if k > 0:
                goal = [(q - (.3 * self.a.size if i == 1 else 0)) / self.a.size for i, q in enumerate(self.b.place(self.b.spot(self.bends(t), Blade.N - .15)))]
                one, two = (f'antenna_{da.SIDE[s]}_{i}' for i in (1, 2))
                was = p[one], p[two]
                self.w._reach(p, s, tuple(goal), 0.0)
                if a <= t <= b:
                    self.gap = math.dist(self.a.model.world(*self.w.tip[s], p), goal)
                for n, o in zip((one, two), was):
                    p[n] = (tuple(x + (y - x) * k for x, y in zip(o[0], p[n][0])), (0, 0, 0), ONE)
        return p

    def loop(self, t, settled=3.6):
        """The hold as a loop of LOOP seconds, for as long as the other end holds out: hers and the grass's poses."""
        p = self._pose(t + self.s['hold'][0][0], self.feet(settled)[0], self.shut, settled=settled)
        e = self.a.place([(x + y) / 2 for x, y in zip(*self._ends(p))])
        g = [(e[0] - self.b.at[0]) / self.a.size, e[1] / self.a.size, (e[2] - self.b.at[1]) / self.a.size]
        return {self.a.label: p, 'blade': self.b.shape(self.b.through(self.calm, g))}

    def both(self, t):
        return {self.a.label: self.pose(t), 'blade': self.blade(t)}


def scene(who='soldier'):
    """(actors, pose_at, seconds) for the website."""
    s = SOLDIER if who == 'soldier' else {**WORKER, 'who': who}
    if who == 'small':                              # shorter legs: she cannot lean as far
        s['grip'] = 10.75
        s['moments'] = [(t, {k: v * (.5 if k in ('fwd', 'up') else 1) for k, v in m.items()}, f, z) for t, m, f, z in s['moments']]
    b = Bite(s)
    return [b.a, b.b], b.both, b.s['seconds']


# The pieces for the game: from, to (seconds of SOLDIER). The hold itself is Bite.loop, LOOP seconds, as often as is needed.
PIECES = {'touched': (.55, 1.35), 'lunge': (1.35, 1.86), 'snap': (1.84, 2.35), 'lean back': (3.8, 5.2), 'nearly lifted': (5.2, 6.5), 'brace again': (6.5, 7.95), 'let go': (8.3, 10.45)}


# --- the pictures -------------------------------------------------------------------------------------------------------
def cams(b, t=0.0):
    """The whole of it from the side, and close by her jaws, the camera gliding along with her head."""
    k = b.a.size
    c = [sum(b.jaw(max(0, t + d))[i] for d in (-.4, -.2, 0, .2, .4)) / 5 for i in range(3)]
    side = {'from': [70 * k, 13 * k, -4.7 * k], 'to': [0, 5.4 * k, -4.7 * k], 'fov': 24.5}
    near = {'from': [c[0] + 24 * k, c[1] * .6 + 22 * k, c[2] - 13 * k], 'to': [c[0], c[1] * .5 + 1.2 * k, c[2] + 2.6 * k], 'fov': 34}
    return [{**c, 'fixed': True} for c in (side, near)]


KEYS = [(.95, 'it brushes her feeler'), (1.72, 'she gathers'), (1.90, 'snap'), (3.2, 'the hold'), (5.2, 'all her weight'), (5.75, 'it springs back'),
        (7.4, 'a foot finds the ground'), (8.3, 'braced again'), (10.9, 'and leaves it be')]


def pictures(out, times, name, black=False, who='soldier', cols=3, size=(560, 400), one=None, scale=1):
    actors, at, _ = scene(who)
    b, rows = at.__self__, []
    with da.stage(actors, cams(b), size=size, black=black) as s:
        for t, w in times:
            s.cams = cams(b, t)[:1 if black else 2]
            if one is not None:
                s.cams = s.cams[one:one + 1]
            rows.append((f'{t:.2f} {w}', s.pictures(at(t))))
    n, (w, h) = len(rows[0][1]), size
    im = Image.new('RGB', (w * cols, h * n * -(-len(rows) // cols)))
    for i, (word, pics) in enumerate(rows):
        for c, p in enumerate(pics):
            im.paste(p, (w * (i % cols), h * (i // cols * n + c)))
        ImageDraw.Draw(im).text((w * (i % cols) + 8, h * (i // cols * n) + 6), word, fill=(0, 0, 0), font=da.cf.font(16))
    im.save(Path(out) / f'{name}.png')
    print(name)


def film(out, name, title, t0, t1, slow=1, who='soldier', fps=30):
    actors, at, _ = scene(who)
    b = at.__self__
    with da.stage(actors, cams(b), size=(600, 460)) as s:
        def moment(t):
            s.cams = cams(b, t0 + t / slow)
            return at(t0 + t / slow)
        print(s.film(moment, (t1 - t0) * slow, Path(out) / name, slow=None, fps=fps, title=title))


def join(out):
    names = [Path(out) / f'bite-{i}.mp4' for i in (1, 2, 3)]
    (Path(out) / 'join.txt').write_text('\n'.join(f"file '{n.resolve().as_posix()}'" for n in names))
    FILMS.mkdir(parents=True, exist_ok=True)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(Path(out) / 'join.txt'), '-c', 'copy', str(FILMS / 'bite.mp4')], check=True)
    print(FILMS / 'bite.mp4', (FILMS / 'bite.mp4').stat().st_size // 1024, 'KB')


# --- the measuring ------------------------------------------------------------------------------------------------------
def boxes(actor, pose, names=None):
    """Every cube on the stage as (bone, middle, three half axes)."""
    if not hasattr(actor, '_cubes'):
        actor._cubes = [(b['name'], [q['c'] for q in b['cubes']]) for b in actor.data()['bones']]
    out = []
    for (n, cs), m in zip(actor._cubes, actor.matrices(pose)):
        if names and not n.startswith(names):
            continue
        for c in cs:
            q = [[m[i] * p[0] + m[3 + i] * p[1] + m[6 + i] * p[2] + m[9 + i] for i in range(3)] for p in (c[0], c[4], c[2], c[1], c[7])]
            out.append((n, [(x + y) / 2 for x, y in zip(q[0], q[4])], [[(x - y) / 2 for x, y in zip(q[j], q[0])] for j in (1, 2, 3)]))
    return out


def deep(a, b):
    """How deep two boxes are in each other (0: apart)."""
    d, best = da.sub(b[1], a[1]), 99.0
    for x in (*a[2], *b[2], *(da.cross(p, q) for p in a[2] for q in b[2])):
        n = math.hypot(*x)
        if n > 1e-6:
            dot = lambda v: abs(sum(p * q for p, q in zip(v, x))) / n  # noqa: E731
            best = min(best, sum(map(dot, a[2])) + sum(map(dot, b[2])) - dot(d))
            if best <= 0:
                return 0.0
    return best


def check(who='soldier', fps=60):
    actors, at, seconds = scene(who)
    B = at.__self__
    a, s, k = B.a, B.s, B.a.size
    slide = grip = 0.0
    low = (9.0, '', 0)
    fewest, last, prev, prev2, turn, jerk, missed, into, legs, off = 6, {}, None, None, {}, {}, {}, {}, 9.0, []
    taut, top, self_in, skid = (0, 0), 0.0, {}, {n: 0.0 for n in da.LEGS}
    was = {}
    for i in range(round(seconds * fps)):
        t = i / fps
        got = at(t)
        p, g = got[a.label], got['blade']
        for n, v in B.missed.items():
            if abs(v) > abs(missed.get(n, (0,))[0]):
                missed[n] = (v, round(t, 2))
        stand = sum(B.stand.values())
        fewest = min(fewest, stand)
        off.append((t, stand))
        spots = {n: a.world(f'leg_{da.SIDE[n[0]]}{n[1]}_foot', a.tip[n], p) for n in da.LEGS}
        for n, q in spots.items():
            if not B.stand[n] and q[1] / k < .55 and n in was:              # going somewhere while hardly off the ground
                skid[n] += math.dist(q[::2], was[n][::2]) / k
        was = spots
        for n, q in spots.items():
            if B.stand[n]:
                if n in last:
                    slide = max(slide, math.dist(q, last[n]) / k)
                last.setdefault(n, q)
            else:
                last.pop(n, None)
        for x in 'lr':
            legs = min(legs, math.dist(spots[x + '1'], spots[x + '2']) / k, math.dist(spots[x + '2'], spots[x + '3']) / k)
        if s['snap'] <= t <= s['free']:                    # the gripped spot of the grass and the middle between her jaw tips, both from the pictures' own poses
            e = B._ends(p)
            i0 = int(B.b.grip)
            mark = B.b.world(f'b{i0}', (0, (B.b.grip - i0) * Blade.LONG, 0), g)
            j = a.place([(x + y) / 2 for x, y in zip(*e)])
            c = math.dist(j, (B.b.at[0], 0, B.b.at[1])) / k / B.b.grip / Blade.LONG
            taut, top = max(taut, (round(c, 3), round(t, 2))), max(top, j[1] / k)
            grip = max(grip, math.dist(mark, a.place([(x + y) / 2 for x, y in zip(*e)])) / k)
        mine = boxes(a, p)
        low = min(low, min((round((c[1][1] - sum(abs(x[1]) for x in c[2])) / k, 2), c[0], round(t, 2)) for c in mine))
        if i % 3 == 0:
            for x in mine:
                if x[0].startswith(('leg_l1', 'leg_r1')):
                    for y in mine:
                        if y[0] == 'head' and math.dist(x[1], y[1]) < 4 * k:
                            d = deep(x, y) / k
                            if d > self_in.get(x[0], (0,))[0]:
                                self_in[x[0]] = (round(d, 2), round(t, 2))
            for x in boxes(B.b, g, 'b'):
                for y in mine:
                    if math.dist(x[1], y[1]) < 4 * k:
                        d = deep(x, y) / k
                        if d > .08 and d > into.get(y[0], (0,))[0]:
                            into[y[0]] = (round(d, 2), x[0], round(t, 2))
        if prev:
            for n in p:
                d = max(abs(x - y) for x, y in zip(p[n][0], prev[n][0]))
                d = min(d, abs(360 - d))
                if d > turn.get(n, (0,))[0]:
                    turn[n] = (round(d, 1), round(t, 2))
                if prev2:
                    d2 = max(abs(x - 2 * y + z) for x, y, z in zip(p[n][0], prev[n][0], prev2[n][0]))
                    if d2 < 180 and d2 > jerk.get(n, (0,))[0]:
                        jerk[n] = (round(d2, 1), round(t, 2))
        prev2, prev = prev, p
    print(f'{a.name}: {seconds} s; planted feet slide at most {slide:.4f}; the grip moves in her jaws at most {grip:.4f} (her units)')
    fly = [t for t, n in off if n < 3]
    print(f'fewest feet down {fewest}; fewer than three down from {min(fly):.2f} to {max(fly):.2f}' if fly else f'fewest feet down {fewest}')
    print(f'lowest point of her {low}; nearest two feet of a side {legs:.2f}; out of reach {missed or "never"}')
    print(f'the grass is stretched to {taut} of its length at most; the gripped spot goes up to {top:.1f}, at the snap {B.jaw(s["snap"])[1] / k:.1f}')
    print('front legs in her head (depth, when):', self_in, '  way gone while nearly on the ground:', {n: round(v, 2) for n, v in skid.items()})
    print('grass in her (depth, block, when):', into or 'never')
    x, y = B.loop(0), B.loop(LOOP)
    miss = max(abs(p - q) for who in x for n in x[who] for i in (0, 1) for p, q in zip(x[who][n][i], y[who][n][i]))
    print(f'the hold loop ends where it began, to {miss:.4f}')
    print(f'fastest turns, degrees in 1/{fps} s:', dict(sorted(turn.items(), key=lambda x: -x[1][0])[:7]))
    print('hardest changes of turning:', dict(sorted(jerk.items(), key=lambda x: -x[1][0])[:7]))
    if hasattr(B, 'gap'):
        print(f'the feeler misses the grass by {B.gap:.2f}')


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    out = sys.argv[1]
    Path(out).mkdir(parents=True, exist_ok=True)
    for x in [x for x in sys.argv[2:] if x not in da.SIZE] or ['check', 'poses']:
        if x == 'poses':
            pictures(out, KEYS, 'poses')
            pictures(out, [(t, '') for t, _ in KEYS], 'black', black=True)          # no words: for a judge who only sees shapes
        elif x == 'check':
            for who in [w for w in sys.argv[2:] if w in da.SIZE] or ['soldier', 'medium', 'small']:
                check(who)
        elif x == 'sheet':
            pictures(out, [(1.3 + .1 * i, '') for i in range(12)], 'sheet-1', cols=4, size=(420, 330))
            pictures(out, [(5.2 + .25 * i, '') for i in range(12)], 'sheet-2', cols=4, size=(420, 330))
        elif x == 'sheet3':
            pictures(out, [(.1 + .25 * i, '') for i in range(12)], 'sheet-3', cols=4, size=(420, 330), who='medium')
        elif x == 'film':
            film(out, 'bite-1.mp4', 'soldier, bite and hold   real speed', 0, SOLDIER['seconds'])
        elif x == 'slow':
            film(out, 'bite-3.mp4', 'nearly lifted, and braced again   3 times slower', 5.0, 8.2, 3)
        elif x == 'worker':
            film(out, 'bite-2.mp4', 'the workers\' short bite   real speed', 0, WORKER['seconds'], who='medium')
        elif x == 'join':
            join(out)
