"""Three hyenas hunt a gemsbok: one scene for four animals (2026-12-22, docs/plans/hunt-animations.md).

The story. They run it; it looks back. It stops, whirls round and there are its horns: whoever is in front of it now is in
danger. But whichever way it faces, one of them is behind it. While it hooks at the grey one the second has it by the rump;
it spins so hard that she flies, and when it stops it is facing the third, with the grey one behind it. Then they pull, all at the
same moment, three times, and it sits, and it goes down.

Everything is worked out from the gemsbok outward: it is posed first, the hyenas' teeth ride on its hide, and their bodies hang
from their teeth, so whatever it does is done to them, and their heaves are written into its own way.

    python tools/hyena_pack_hunt.py stills OUT.png t,t,... [cam,cam] [cols]     pictures in the real coats
    python tools/hyena_pack_hunt.py check                                       feet in the air, bodies in each other, in numbers
    python tools/hyena_pack_hunt.py film OUT.mp4 [cam,cam] [slow]               the film

The stage: s px along the chase, n px to its left (the stage's -z and +x); headings in degrees, + to the left, 0 along the chase.
"""
import base64
import io
import json
import math
import os
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from functools import lru_cache
from multiprocessing import Pool
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import anim_lab as lab  # noqa: E402
import gemsbok_rig as gr  # noqa: E402
import spotted_hyena_anims as sa  # noqa: E402
import spotted_hyena_hunt as sh  # noqa: E402
from motion_kit import spline, stage_to_world, world_to_stage  # noqa: E402

LEN = 11.6
ASSETS = HERE.parent / 'savanna/src/main/resources/assets/antcolonies'
G = gr.Rig('gemsbok')
H = sa.HyenaRig(json.loads((ASSETS / 'geo/entity/spotted_hyena.geo.json').read_text(encoding='utf-8'))['minecraft:geometry'][0]['bones'])
CLIPS = json.loads((ASSETS / 'animations/entity/gemsbok.animation.json').read_text(encoding='utf-8'))['animations']


def clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else hi if v > hi else v


def ss(a, b, t):
    u = clamp((t - a) / (b - a))
    return u * u * (3 - 2 * u)


def mixv(a, b, w):
    return [x + (y - x) * w for x, y in zip(a, b)]


def way(a):
    r = math.radians(a)
    return math.cos(r), math.sin(r)


def hit(t, t0, up=0.07, down=0.25):
    """A burst: up at once, dying away."""
    if t <= t0:
        return 0.0
    return ss(t0, t0 + up, t) if t < t0 + up else math.exp(-(t - t0 - up) / down * 1.6) * clamp(1.0 - (t - t0 - up) / (3.2 * down))


class Words:
    """The words of a part, each through the moments that name it: smooth, never past a key."""

    def __init__(self, keys, late=None):
        self.tr, self.late = {}, late or {}
        for t, kw in keys:
            for w, v in kw.items():
                self.tr.setdefault(w, []).append((t, v))
        for ks in self.tr.values():
            ks.sort(key=lambda k: k[0])

    def __call__(self, w, t, rest=0.0):
        ks = self.tr.get(w)
        if not ks:
            return rest
        t -= self.late.get(w, 0.0)
        if isinstance(ks[0][1], (list, tuple)):
            return [spline(t, [(k, v[i]) for k, v in ks]) for i in range(len(ks[0][1]))]
        return spline(t, ks)


class Steps:
    """Where each foot stands: it stays there while the body moves on, and steps when it has been left behind, two at most
    in the air. homes(tag, t): where the body would like the foot; air(tag, t) > 0.5: it is off the ground and nobody asks;
    drag(tag, t) 0..1: ploughed along with the body, on purpose."""
    DT = 1 / 120

    def __init__(self, tags, homes, air, drag, length, reach=4.0):
        self.tags, self.rows = tags, {f: [] for f in tags}
        dt, pair = self.DT, {'fl': 'br', 'fr': 'bl', 'bl': 'fr', 'br': 'fl'}
        at = {f: list(homes(f, 0.0)) for f in tags}
        going, landed = {f: None for f in tags}, {f: -1.0 for f in tags}
        for k in range(round(length / dt) + 2):
            t = k * dt
            home = {f: homes(f, t) for f in tags}
            far = {}
            for f in tags:
                nxt = homes(f, t + 0.05)
                sp = math.dist(nxt[:2], home[f][:2]) / 0.05
                off = air(f, t)
                if off > 0 and going[f] is None:                     # taken up from where it stood; put down where the body is by then
                    if off > .98 or off < air(f, t - dt):
                        at[f], landed[f] = list(home[f]), t
                    continue
                if going[f] is None:
                    d = drag(f, t)
                    if d > 0:
                        was = homes(f, t - dt)
                        at[f] = [a + d * (b - c) for a, b, c in zip(at[f], home[f], was)]
                    miss = math.dist(nxt[:2], at[f][:2]) + abs(nxt[2] - at[f][2]) * 0.10
                    if miss > reach and t - landed[f] > 0.05:
                        far[f] = (miss, sp)
            up = [f for f in tags if going[f]]
            for f, (miss, sp) in sorted(far.items(), key=lambda q: -q[1][0]):
                if up and not (len(up) == 1 and (pair[f] == up[0] and (sp > 22 or miss > 8) or miss > 16)):
                    continue
                T = clamp(0.25 - sp * 0.0017, 0.13, 0.24)
                a, b = homes(f, t + T), homes(f, t + T + 0.07)
                lead = [clamp(y - x, -5, 5) for x, y in zip(a[:2], b[:2])]
                to = [a[0] + lead[0], a[1] + lead[1], a[2]]
                going[f] = (t, t + T, list(at[f]), to, 1.2 + min(4.0, 0.22 * math.dist(to[:2], at[f][:2])))
                up.append(f)
            for f in tags:
                lift = toe = 0.0
                if going[f]:
                    t0, t1, a, b, high = going[f]
                    u = (t - t0) / (t1 - t0)
                    if u >= 1.0:
                        at[f], going[f], landed[f] = b, None, t
                    else:
                        e = u * u * (3 - 2 * u)
                        at_now = [x + (y - x) * e for x, y in zip(a, b)]
                        lift, toe = high * math.sin(math.pi * u ** 0.85), 26.0 * math.sin(math.pi * u) * min(1.0, high / 3.0)
                        self.rows[f].append((*at_now, lift, toe))
                        continue
                self.rows[f].append((*at[f], lift, toe))

    def __call__(self, f, t):
        k = clamp(t / self.DT, 0, len(self.rows[f]) - 1.001)
        i = int(k)
        return mixv(self.rows[f][i], self.rows[f][i + 1], k - i)


# === the gemsbok ==========================================================================================================
def clip_pose(name, t):
    c = CLIPS['animation.gemsbok.' + name]
    L = float(c['animation_length'])
    t = t % L if c.get('loop') is True else min(t, L)
    out = {b: {'rotation': [0.0] * 3, 'position': [0.0] * 3} for b in G.names if b != 'root'}
    out.update({b: {'rotation': list(v[0]), 'position': list(v[1])} for b, v in lab.Clip(name, c).pose(t).items() if b != 'root'})
    return out


def mirrored(p):
    """The same pose on the animal's other side."""
    out = {}
    for b, c in p.items():
        o = {'fl': 'fr', 'fr': 'fl', 'bl': 'br', 'br': 'bl'}.get(b[:2])
        n = o + b[2:] if o and b[2:3] == '_' else b[:-2] + {'_l': '_r', '_r': '_l'}[b[-2:]] if b[-2:] in ('_l', '_r') else b
        r, q = c.get('rotation', [0, 0, 0]), c.get('position', [0, 0, 0])
        out[n] = {'rotation': [r[0], -r[1], -r[2]], 'position': [-q[0], q[1], q[2]]}
    return out


DEAD = clip_pose('death_grown', 9.0)
if G.frames(DEAD, ['body'])['body'][1][1][0] > 0:                    # it is to lie on its left side: its own left points down
    DEAD = mirrored(DEAD)

SPEED = 95.0
FORE = 8.2                                                          # its forefeet stand that far before its middle: it turns over them
HORNS = dict(neck=[34, 0, 0], neck2=[22, 0, 0], head=[26, 0, 0], ears=[45, 45], lids=.30, jaw=0)
LOOK = dict(neck=[-6, 34, 0], neck2=[-2, 30, 0], head=[12, 28, 0], ears=[30, 46], lids=-.7, jaw=9)
GK = [
    (0.00, dict(front=0, rear=0, roll=0, chest=[0, 0, 0], hips=[0, 0, 0], neck=[2, 0, 0], neck2=[0, 0, 0], head=[4, 0, 0], ears=[30, 30], lids=0, jaw=3,
                run=1, dead=0, dragF=0, dragB=0, stF=[0, 0], stB=[0, 0], tail=[0, .1, 1])),
    (0.28, dict(neck=[2, 0, 0], neck2=[0, 0, 0], head=[4, 0, 0], ears=[10, 40], lids=0, chest=[0, 0, 0])),
    (0.50, dict(LOOK, chest=[0, 5, 0])),                             # who is that
    (0.92, dict(LOOK, chest=[0, 5, 0], ears=[46, 30])),
    (1.18, dict(neck=[-16, 4, 0], neck2=[-6, 4, 0], head=[16, 0, 0], ears=[-20, -20], lids=-.5, jaw=6, chest=[0, 0, 0])),    # enough
    (1.30, dict(run=1, front=0, rear=0, roll=0, dragF=0, dragB=0, stF=[0, 0], tail=[0, .1, 1])),
    (1.48, dict(run=0, front=-1.5, rear=-5.5, roll=4, stF=[1.5, -7], stB=[1.5, -5], dragF=.75, dragB=.75, chest=[-6, -6, 0], hips=[8, 4, 0], neck=[-22, -16, 0], neck2=[-8, -8, 0],
                head=[20, -8, 0], jaw=8, tail=[0, .5, 1])),            # everything stops but its weight
    (1.72, dict(front=-2.5, rear=-3.5, roll=9, stF=[1.5, -3], dragF=.2, dragB=.5, chest=[2, -13, 0], hips=[2, 10, 0], neck=[6, -34, 0], neck2=[6, -20, 0], head=[14, -14, 0], ears=[40, 40], lids=0)),
    (1.96, dict(front=-2.5, rear=0, roll=4, stF=[1.5, -1], stB=[1, 0], dragF=0, dragB=0, chest=[5, -6, 0], hips=[-3, 5, 0], neck=[34, -20, 0], neck2=[22, -8, 0], head=[26, -4, 0], jaw=0)),
    (2.12, dict(HORNS, front=-2.8, rear=.5, roll=-2, chest=[6, 5, 0], hips=[-4, -3, 0], neck=[36, 14, 0], neck2=[22, 8, 0], tail=[-.5, 0, 1])),
    (2.42, dict(HORNS, front=-1.8, rear=0, roll=0, chest=[5, 0, 0], hips=[-3, 0, 0], tail=[0, -.6, 1])),
    (2.95, dict(neck=[32, -7, 0], neck2=[20, -3, 0], head=[26, -4, 0], ears=[45, 45], front=-1.6)),     # after her, left and right
    (3.30, dict(neck=[32, 5, 0], neck2=[20, 3, 0], head=[26, 4, 0], ears=[45, 45], front=-1.6, rear=0, chest=[5, 0, 0], hips=[-3, 0, 0], lids=.3)),
    (3.42, dict(ears=[45, 88])),                                       # something behind it
    (3.56, dict(neck=[24, 0, 0], neck2=[18, 0, 0], head=[24, 0, 0], ears=[45, 60], front=-.8, rear=-2.5, chest=[0, 0, 0], hips=[4, 0, 0])),
    (3.74, dict(neck=[46, 0, 0], neck2=[24, 0, 0], head=[30, 0, 0], ears=[50, 50], front=-4.6, rear=1.0, chest=[9, 0, 0], hips=[-8, 0, 0], jaw=0)),   # the hook, all of it
    (3.90, dict(neck=[4, 10, 0], neck2=[2, 8, 0], head=[2, 8, -10], front=.6, rear=-.8, chest=[-8, 5, 0], hips=[4, 0, 0])),
    (4.08, dict(neck=[14, 2, 0], neck2=[8, 0, 0], head=[14, 0, 0], ears=[10, 60], lids=-.2, front=-.5, rear=0, roll=0, chest=[0, 0, 0], hips=[0, 0, 0], tail=[0, -.6, 1])),
    (4.24, dict(neck=[-34, -6, 0], neck2=[-14, 0, 0], head=[4, -6, 0], ears=[-10, -10], lids=-1, jaw=22, front=2.5, rear=-3.4, chest=[-10, 0, 0], hips=[-12, 0, 0], tail=[-1, .3, .3])),   # teeth
    (4.46, dict(neck=[-6, -30, 0], neck2=[0, -22, 0], head=[16, -18, 0], ears=[30, 30], jaw=14, front=-1, rear=2.2, roll=9, chest=[0, -14, 0], hips=[-6, 12, 0])),
    (4.80, dict(neck=[4, -34, 0], neck2=[6, -24, 0], head=[18, -20, 0], jaw=10, front=-1.5, rear=1.8, roll=11, chest=[2, -15, 0], hips=[-4, 13, 0])),
    (5.12, dict(neck=[6, -22, 0], neck2=[6, -12, 0], head=[18, -10, 0], lids=-.8, front=-1.8, rear=.4, roll=5, chest=[2, -8, 0], hips=[0, 8, 0])),
    (5.34, dict(neck=[26, 6, 0], neck2=[18, 4, 0], head=[22, 2, 0], ears=[40, 40], lids=-.2, jaw=6, front=-2.6, rear=-1.5, roll=-3, chest=[5, 4, 0], hips=[-2, -3, 0])),   # and there is the third
    (5.62, dict(neck=[30, 0, 0], neck2=[20, 0, 0], head=[24, 0, 0], ears=[45, 20], front=-1.8, rear=-1, roll=0, chest=[4, 0, 0], hips=[0, 0, 0], tail=[-1, -.5, .2])),
    (5.82, dict(neck=[-22, 10, 0], neck2=[-8, 6, 0], head=[8, 6, 0], ears=[-10, -10], lids=-1, jaw=20, front=1.4, rear=-3.4, roll=5, chest=[-6, 0, 0], hips=[6, 0, 0])),
    (6.00, dict(neck=[24, 0, 0], neck2=[6, 0, 0], head=[-4, 0, 0], ears=[40, 40], jaw=8, front=-3.2, rear=-2.0, roll=2, chest=[6, 0, 0], hips=[-6, 0, 0])),      # away, forward
    (6.20, dict(neck=[-18, 4, 0], neck2=[-6, 0, 0], head=[8, 0, 0], jaw=16, front=1.4, rear=-4.4, roll=4, chest=[-7, 0, 0], hips=[8, 0, 0], dragF=.8, dragB=.5)),    # one
    (6.50, dict(neck=[28, 0, 0], neck2=[8, 0, 0], head=[-6, 0, 0], jaw=8, front=-3.0, rear=-3.4, roll=2, chest=[6, 0, 0], hips=[-5, 0, 0], dragF=0, dragB=0)),
    (6.74, dict(neck=[-24, 6, 0], neck2=[-8, 0, 0], head=[6, 0, 0], jaw=20, front=1.8, rear=-6.6, roll=5, chest=[-9, 0, 0], hips=[9, 0, 0], dragF=.8, dragB=.5)),    # two
    (6.98, dict(neck=[10, 0, 0], neck2=[2, 0, 0], head=[-4, 0, 0], jaw=12, front=-1.4, rear=-5.6, roll=3, chest=[3, 0, 0], hips=[-2, 0, 0], dragF=0, dragB=0, lids=-.7)),
    (7.22, dict(neck=[-12, -4, 0], neck2=[-8, 0, 0], head=[-14, 0, 0], jaw=22, front=1.6, rear=-9.4, roll=5, chest=[-9, 0, 0], hips=[10, 0, 0], dragF=.8, dragB=.4, stB=[1.5, -3])),  # three: and its throat is bare
    (7.46, dict(neck=[44, 4, 0], neck2=[18, 0, 0], head=[-36, 0, 0], jaw=18, front=-1.6, rear=-11.4, roll=4, chest=[0, 3, 0], hips=[8, 0, 0], stF=[1.5, -4], stB=[2.5, -7])),
    (7.70, dict(neck=[36, 6, 0], neck2=[14, 0, 0], head=[-30, 0, 0], jaw=14, front=-1.6, rear=-12.6, roll=5, hips=[10, 0, 0], dragF=0, dragB=0, ears=[10, 10])),   # it sits
    (8.05, dict(neck=[46, 8, 0], neck2=[20, 2, 0], head=[-36, 0, 0], jaw=18, front=-2.6, rear=-12.6, roll=8, chest=[2, 4, 0], hips=[9, 0, 0], ears=[20, 20], lids=-.4, dead=0)),
    (8.32, dict(front=-4.5, roll=15, dead=.05)),
    (8.52, dict(dead=.42)), (8.68, dict(dead=1.0)),
    (8.60, dict(jaw=14)), (9.10, dict(jaw=8, lids=.0)), (9.55, dict(lids=.45, jaw=6)), (9.95, dict(lids=1.0, jaw=4)),
]
# where its forefeet are (s, n) and which way it faces
GF = [(0.0, -117.0, 0.0), (1.32, -117.0 + 1.32 * SPEED, 0.0), (1.50, 20.0, .5), (1.70, 24.5, 1.0), (1.95, 25.0, 1.0), (3.56, 26.0, 1.0), (3.76, 15.5, 1.0), (3.95, 17.0, 1.0),
      (4.10, 20.0, 1.0), (4.24, 18.5, 1.0), (4.60, 21.0, 3.0), (5.20, 26.0, 6.0), (5.60, 26.5, 6.5), (LEN, 26.5, 6.5)]
GY = [(0.0, 0.0), (1.34, 0.0), (1.50, 14.0), (1.70, 72.0), (1.90, 146.0), (2.08, 184.0), (2.26, 180.0), (4.16, 180.0), (4.32, 192.0), (4.56, 246.0), (4.82, 318.0), (5.06, 378.0),
      (5.26, 403.0), (5.50, 398.0), (6.0, 400.0), (LEN, 400.0)]
# hauled (+ on, the way it faces; - back, the way they pull)
GH = [(5.62, 0.0), (5.80, -2.5), (6.02, 4.0), (6.22, -4.0), (6.50, 0.5), (6.76, -8.0), (7.00, -6.0), (7.26, -14.0), (7.60, -17.0), (8.4, -17.5), (8.75, -19.0), (10.72, -19.0), (10.84, -20.6), (11.02, -20.6), (11.14, -22.4), (LEN, -22.4)]
GW = Words(GK, {'neck2': .02, 'head': .035, 'ears': .03, 'hips': .03, 'tail': .06, 'jaw': .02})


@lru_cache(None)
def g_place(t):
    s, n = (spline(t, [(k[0], k[i]) for k in GF], start=SPEED if i == 1 else 0.0) for i in (1, 2))
    yaw, on = spline(t, GY), spline(t, GH)
    c, d = way(yaw)
    s, n = s + (on - FORE) * c, n + (on - FORE) * d
    return n, -s, yaw


def g_home(f, t):
    x, z, yaw = g_place(round(t, 4))
    dx, dz = GW('stF' if f[0] == 'f' else 'stB', t, [0, 0])
    e = G.leg[f]['end']
    p = stage_to_world((x, z), yaw, [e[0] + dx * G.leg[f]['side'], 0.0, e[2] + dz])
    return p[0], p[2], yaw


def g_air(f, t):
    return max(GW('run', t), 1.0 if t > 8.36 else 0.0)


KICKS = ((8.96, 'br', 1.5), (9.08, 'bl', 1.1), (9.36, 'br', .8), (9.74, 'br', .35))


def once(name, make):
    """What takes long is worked out once for these very sources and kept in the temp folder."""
    import hashlib
    import pickle
    sig = hashlib.sha1(b''.join((HERE / f).read_bytes() for f in ('hyena_pack_hunt.py', 'gemsbok_rig.py', 'spotted_hyena_hunt.py'))).hexdigest()[:16]
    f = Path(tempfile.gettempdir()) / f'pack_hunt_{name}_{sig}.pkl'
    try:
        return pickle.loads(f.read_bytes())
    except (OSError, EOFError, pickle.UnpicklingError):
        got = make()
        part = f.with_suffix(f'.{os.getpid()}')
        part.write_bytes(pickle.dumps(got))
        try:
            part.replace(f)
        except OSError:
            part.unlink(missing_ok=True)
        return got


@lru_cache(None)
def g_tail():
    """Its tail, 40 moments a second: held as the words say, hanging and swinging by its own weight."""
    def make():
        ps = [{b: {c: list(v) for c, v in e.items()} for b, e in g_body(round(k / 40, 4)).items()} for k in range(round(LEN * 40) + 2)]
        gr.swing_tail(G, ps, 1 / 40, False, hold=11.0, drag=6.0, weight=1.2, aside=-.6)
        return [[p[b]['rotation'] for b in gr.TAIL] for p in ps]
    return once('tail', make)


def g_pose(t):
    t = round(t, 4)
    p, k = dict(g_body(t)), clamp(t * 40, 0, len(g_tail()) - 1.001)
    a, b = g_tail()[int(k)], g_tail()[int(k) + 1]
    for bone, u, v in zip(gr.TAIL, a, b):
        p[bone] = {'rotation': [x + gr.wrap(y - x) * (k - int(k)) for x, y in zip(u, v)]}
    return p


@lru_cache(None)
def g_steps():
    return Steps(gr.TAGS, g_home, g_air, lambda f, t: GW('dragF' if f[0] == 'f' else 'dragB', t), LEN, reach=4.6)


def join(p, q, w):
    """Two poses joint by joint, the short way round."""
    out = {}
    for b in {**p, **q}:
        a, c = p.get(b, {}), q.get(b, {})
        out[b] = {ch: [x + (gr.wrap(y - x) if ch == 'rotation' else y - x) * w for x, y in zip(a.get(ch, [0.0] * 3), c.get(ch, [0.0] * 3))] for ch in ('rotation', 'position')}
    return out


@lru_cache(4096)
def g_body(t):
    w = lambda k, r=0.0: GW(k, t, r)  # noqa: E731
    run, dead = w('run'), w('dead')
    p = G.pose(G.trunk(front=w('front'), rear=w('rear'), roll=w('roll')), neck=w('neck'), neck2=w('neck2'), head=w('head'), jaw=w('jaw'), lids=w('lids'), ears=w('ears'),
               chest=w('chest'), hips=w('hips'))
    legs = {}
    if run > 0:
        c = clip_pose('gallop', (t + .10) * SPEED / 98.4)
        for ch in ('rotation', 'position'):
            p['body'][ch] = mixv(p['body'][ch], c['body'][ch], run)
        for b in ('neck_base', 'neck_mid', 'head'):
            p[b]['rotation'][0] += run * .5 * (c[b]['rotation'][0] - {'neck_base': 14, 'neck_mid': 6, 'head': -6}[b])
        legs = {f: [c[b]['rotation'] for b in G.leg[f]['chain']] for f in gr.TAGS}
    x, z, yaw = g_place(t)
    places = {}
    for f in gr.TAGS:
        fx, fz, fy, lift, toe = g_steps()(f, t)
        q = world_to_stage((x, z), yaw, (fx, 0.0, fz))
        e = G.leg[f]['end']
        places[f] = G.stand(f, dx=q[0] - e[0], dz=q[2] - e[2], lift=lift, heel=toe * .8, yaw=-(fy - yaw))
        if run > 0:
            places[f].update(fk=legs[f], free=run)
    tw = w('tail', [0, -.6, 1])
    G.tail_way(p, tw, [tw[0], tw[1] - .3, tw[2]], [tw[0], tw[1] - .6, tw[2]])
    G.legs(p, places)
    if dead > 0:
        d = {b: {c: list(v) for c, v in e.items()} for b, e in DEAD.items()}
        for k in ('jaw', 'lid_l', 'lid_r'):
            d[k] = p[k]
        stood = places
        p = join(p, d, dead)
        if dead < 1:                                                 # the hooves go to where they will lie, over the ground, never through it
            lie = {b: {c: list(v) for c, v in e.items()} for b, e in DEAD.items()}
            lie['body']['position'][1] -= G.lowest(lie, gr.TRUNK)
            over = -min(0.0, G.lowest(p, gr.TRUNK))
            p['body']['position'][1] += over
            G.legs(p, {f: gr.mix_place({**stood[f], 'give': 1.1}, G.place_of(lie, f), dead, lift=2.0) for f in gr.TAGS})
        for t0, f, a in KICKS:
            k = a * hit(t, t0, .08, .2)
            if k:
                for b, v in zip(G.leg[f]['chain'], (26, -22, 18, 6)):
                    p[b]['rotation'][0] += v * k
                p['hips']['rotation'][0] -= 5 * k
                p['neck_base']['rotation'][0] -= 4 * a * hit(t, t0 + .06, .09, .2)
        low = G.lowest(p, gr.TRUNK)
        if low < 0 or dead > .6:
            p['body']['position'][1] -= low * (1.0 if low < 0 else ss(.6, 1.0, dead))
        puff = math.sin(2 * math.pi * 1.7 * t) * (1 - ss(9.2, 9.95, t)) * ss(8.7, 8.9, t)
        p['chest']['rotation'][0] += 1.0 * puff
    return p


def on_hide(t, bone, q):
    """A point of the gemsbok's hide on the stage."""
    t = round(t, 4)
    x, z, yaw = g_place(t)
    return stage_to_world((x, z), yaw, G.world(g_pose(t), bone, q))


# === the hyenas ===========================================================================================================
def joint(pose, bone):
    """Where a hyena's joint is in its own frame."""
    m, o = H.fk_world(pose, [bone])
    return H.world_pt(m, o, bone, H.piv[bone])


class Hyena:
    """keys: its words over time (spotted_hyena_hunt.stance's, and: run 1 = the gait of the clips, the faster the ground goes by
    the faster; air 1 = its feet hang where ft_* says; stF, stB: how it stands). way: [(t, s, n, heading)]. hold: where
    its teeth are: dict(t0, t1, bone, at, out=[(t, heading from the bite to its body)], far=[(t, px)])."""

    def __init__(self, name, coat, keys, path, hold, v0=0.0, more=None):
        self.name, self.coat, self.path, self.hold, self.v0, self.more = name, coat, path, hold, v0, more
        self.w = Words(keys, {'chest': .012, 'hips': .03, 'ear_back': .015, 'hackle': .05, 'tail': .05, 'sway': .06})
        self._place = lru_cache(None)(self._place)
        self.far = [0.0]                                              # how far it has run (its gait's clock)
        for k in range(round(LEN * 120) + 2):
            a, b = self.free(k / 120), self.free((k + 1) / 120)
            self.far.append(self.far[-1] + math.dist(a[:2], b[:2]))
        self.steps = Steps(sh.FEET, self.home, self.air, lambda f, t: self.w('drag', t), LEN, reach=3.6)

    def free(self, t):
        s, n = (spline(t, [(k[0], k[i]) for k in self.path], start=self.v0 if i == 1 else 0.0) for i in (1, 2))
        return n, -s, spline(t, [(k[0], k[3]) for k in self.path])

    def held(self, t):
        h = self.hold
        return ss(h['t0'] - .10, h['t0'], t) * (1 - ss(h['t1'], h['t1'] + .5, t))

    def _place(self, t):
        a, k = self.free(t), self.held(t)
        if k <= 0:
            return a
        h = self.hold
        p, out, far = on_hide(min(max(t, h['t0'] - .1), h['t1'] + .5), h['bone'], h['at']), spline(t, h['out']), spline(t, h['far'])
        c, d = way(out)
        yaw = out - 180.0
        yaw = a[2] + gr.wrap(yaw - a[2]) if k < 1 else yaw
        return tuple(mixv(a, (p[0] + d * far, p[2] - c * far, yaw), k))

    def place(self, t):
        return self._place(round(t, 4))

    def home(self, f, t):
        x, z, yaw = self.place(t)
        dx, dz = self.w('stF' if f[0] == 'f' else 'stB', t, [0, 0])
        lg = H.legs[f]
        p = stage_to_world((x, z), yaw, (lg['rest_x'] + (dx if lg['rest_x'] > 0 else -dx), 0.0, lg['rest_z'] + dz))
        return p[0], p[2], yaw

    def air(self, f, t):
        return max(self.w('run', t), self.w('air', t), self.w('airF', t) if f[0] == 'f' else 0.0)

    def stance(self, t):
        w = self.w
        st = sh.stance()
        for k in st:
            if k in w.tr:
                st[k] = w(k, t)
        if 'hackle' not in w.tr:
            st['hackle'] = 1.0
        if self.more:
            st = sh.layered(st, self.more(t))
        x, z, yaw = self.place(t)
        run, air = w('run', t), w('air', t)
        feet, toe, turn = {}, {}, {}
        for f in sh.FEET:
            lg = H.legs[f]
            fx, fz, fy, lift, to = self.steps(f, t)
            q = world_to_stage((x, z), yaw, (fx, 0.0, fz))
            feet[f] = [q[0] - lg['rest_x'], lift, q[2] - lg['rest_z']]
            up = max(air, w('airF', t)) if f[0] == 'f' else air
            if up > 0:
                feet[f] = mixv(feet[f], w('ft_' + f, t, [0, 0, 0]), up)
            toe[f], turn[f] = to, -(fy - yaw)
        if run > 0:
            sp = sa.GAIT_SPECS['sprint']
            k = clamp(t * 120, 0, len(self.far) - 2)
            d = self.far[int(k)] + (self.far[int(k) + 1] - self.far[int(k)]) * (k - int(k))
            g = sh.gait_stance(sp, (d / STRIDE + w.late.get('phase', 0.0)) * sp['length'], H.legs)
            for f in sh.FEET:
                feet[f], toe[f], turn[f] = mixv(feet[f], g['feet'][f], run), toe[f] + (g['toe'][f] - toe[f]) * run, turn[f] * (1 - run)
            for b in ('at', 'body', 'chest', 'hips', 'tail', 'sway'):
                st[b] = [a + c * run for a, c in zip(st[b], g[b])]
            st['neck'] = [a + run * c for a, c in zip(st['neck'], g['neck'])]
        st.update(feet=feet, toe=toe, turn=turn)
        return st

    def pose(self, t):
        t = round(t, 4)
        st, k = self.stance(t), self.held(t)
        if k > 0:
            h = self.hold
            x, z, yaw = self.place(t)
            q = world_to_stage((x, z), yaw, on_hide(min(max(t, h['t0'] - .1), h['t1'] + .5), h['bone'], h['at']))
            here = st['at']

            def pinned(turn):
                st['body'] = [st0[0] + turn, *st0[1:]]
                st['at'] = here
                got = sh.jaw_point(H, sh.build(H, st))
                st['at'] = [a + k * (b - c) for a, b, c in zip(here, q, got)]
                po = sh.build(H, st)
                return joint(po, 'leg_bl_1')[1]
            st0, turn = list(st['body']), 0.0
            free = 1 - self.w('air', t)
            if free > 0:                                             # (her hips ride between a crouch and what her legs can reach)
                for _ in range(5):
                    y = pinned(turn)
                    want = 7.4 + 1.2 * math.log1p(math.exp((y - 7.4) / 1.2))
                    want = 12.6 - .6 * math.log1p(math.exp((12.6 - want) / .6))
                    turn = clamp(turn + (want - y) * 2.6 * free, -45, 45)
            pinned(turn)
        for _ in range(4):
            po = sh.build(H, st)
            m, o = H.fk_world(po, ['tail_3'])
            low = min(H.world_pt(m, o, 'tail_3', [0, 3.6, 13.6])[1], joint(po, 'tail_3')[1] - 1.0) - .9
            if low >= 0:
                break
            st['tail'] = [st['tail'][0] - low * 3.2, *st['tail'][1:]]
        return sh.build(H, st)


STRIDE = sa.gait_speed_px_s('sprint') * sa.GAIT_SPECS['sprint']['length'] * 1.35      # (a longer leap at full speed than the clip's own)
PULL = dict(body=[-15, 0, 0], neck=[6, 0, 0], head=[-14, 0, 0], jaw=9, ear_back=26, hackle=1.25, tail=[46, 16, 6], stF=[1, -5], stB=[1.2, 0])


def heave(t):
    """The moments they all pull."""
    return hit(t, 6.06, .14, .24) + 1.15 * hit(t, 6.60, .14, .24) + 1.3 * hit(t, 7.06, .16, .34)


def pulling(lean=1.0, seed=0.0):
    def more(t):
        k, r = heave(t) * lean, .25 * sh.rough(t, seed, 5.0) * ss(5.7, 6.0, t) * (1 - ss(8.6, 9.0, t))
        return dict(at=[0, -1.8 * k, 0], body=[-7 * k + r, 0, 0], hips=[7 * k, 0, 0], neck=[4 * k, 0, r], head=[-4 * k, 0, 0], tail=[14 * k, 8 * k, 0], ear_back=5 * k)
    return more


LOW = dict(at=[0, -3.6, 0], body=[3, 0, 0], chest=[0, 0, 0], hips=[0, 0, 0], neck=[8, 0, 0], head=[-2, 0, 0], jaw=3, ear_back=4, tail=[6, -4, -4], sway=[0, 0, 0])
CHASE = dict(run=1, air=0, drag=0, at=[0, 0, 0], body=[0, 0, 0], chest=[0, 0, 0], hips=[0, 0, 0], neck=[0, 0, 0], head=[2, 0, 0], jaw=14, ear_back=6, hackle=1.0, tail=[0, 0, 0],
             sway=[0, 0, 0], stF=[0, 0], stB=[0, 0])

GREY = Hyena('grey', 'spotted_hyena_ash', [
    (0.0, CHASE),
    (1.36, dict(CHASE, ear_back=-8)),
    (1.54, dict(run=0, drag=.85, at=[0, -3.4, 2], body=[-16, 0, 0], hips=[10, 0, 0], neck=[-8, 0, 0], head=[-4, 0, 0], jaw=10, ear_back=-14, tail=[60, 30, 10], stF=[1.5, -7], stB=[1.5, -6])),   # brakes
    (1.86, dict(drag=.5, at=[0, -4.6, 3], body=[-20, 0, 0], neck=[-14, 0, 0], head=[-10, 0, 0], jaw=6, stF=[1.5, -7], stB=[1.5, -7], ear_back=10)),
    (2.02, dict(drag=0, at=[0, -1.0, 3], body=[-30, 0, 0], neck=[-20, 0, 0], head=[-22, 0, 0], jaw=26, ear_back=34, stF=[1, -3], tail=[20, 0, 0])),   # the points go by her nose
    (2.30, dict(at=[0, -4.4, 1], body=[2, 0, 0], hips=[0, 0, 0], neck=[4, 0, 0], head=[-6, 0, 0], jaw=8, ear_back=24, tail=[-10, -4, 0], stF=[1.5, -3], stB=[1, 0], hackle=1.2)),
    (2.70, dict(LOW, sway=[8, 8, 8])), (3.10, dict(LOW, neck=[10, 0, 0], sway=[-8, -8, -8])),
    (3.44, dict(at=[0, -5.2, 2.5], body=[4, 0, 0], neck=[4, 0, 0], head=[-4, 0, 0], jaw=2, ear_back=-8, stF=[1, 0], stB=[1, -2])),                      # now
    (3.64, dict(at=[0, -.5, -2], body=[-8, 0, 0], neck=[-4, 0, 0], head=[0, 0, 0], jaw=32, ear_back=24, hackle=1.3, tail=[40, 20, 10], stF=[1, -3])),
    (3.82, dict(at=[0, -2.6, 4], body=[-20, 0, 0], neck=[-16, 0, 0], head=[-14, 0, 0], jaw=16, ear_back=32)),
    (4.04, dict(at=[0, -3.0, 0], body=[0, 0, 0], neck=[-2, 0, 0], head=[-4, 0, 0], jaw=6, ear_back=0, tail=[10, 0, 0], stF=[.5, 0], stB=[0, 0])),
    (4.40, dict(at=[0, -.6, 0], neck=[-12, 0, 0], head=[-4, 0, 0], jaw=6, ear_back=-14, hackle=1.2)),                                                      # ears up: look at that
    (5.10, dict(at=[0, -2.8, .5], neck=[0, 0, 0], head=[-2, 0, 0], ear_back=-12, jaw=4, stF=[0, 0], stB=[0, 0], run=0)),
    (5.30, dict(run=.8, at=[0, -1, 0], jaw=8, ear_back=4, body=[0, 0, 0])), (5.52, dict(run=.6, jaw=30, body=[-14, 0, 0], neck=[-14, 0, 0], head=[-14, 0, 0], tail=[30, 10, 0])),
    (5.70, dict(PULL, run=0, neck=[-14, 0, 0], head=[-20, 0, 0])), (6.8, dict(PULL, neck=[-8, 0, 0], head=[-16, 0, 0])), (7.8, PULL), (8.3, dict(PULL)),
    (8.76, dict(body=[10, 0, 0], at=[0, -2, 0], neck=[26, 0, 0], head=[24, 0, 0], jaw=9, ear_back=20, tail=[20, 0, 0], stF=[2, -1])),
    (9.95, dict(body=[10, 0, 0], at=[0, -2, 0], neck=[26, 0, 0], head=[24, 0, 0], jaw=9, ear_back=6, tail=[8, 0, 0], hackle=1.15, stF=[2, -1])),
    (10.12, dict(jaw=12, neck=[22, 0, 0], head=[18, 0, 0])), (10.50, dict(body=[-3, 0, 0], at=[0, 0, 0], neck=[-14, -6, 0], head=[-2, -10, 0], jaw=5, ear_back=-14, tail=[14, 0, 0], hackle=1.0, stF=[0, 0], stB=[0, 0])),
    (10.62, dict(neck=[-14, -14, 0], head=[-2, -36, -4])), (10.94, dict(neck=[-14, -14, 0], head=[-2, -36, -4])), (11.20, dict(neck=[-12, 12, 0], head=[0, 26, 4])), (LEN, dict(neck=[-12, 12, 0], head=[0, 26, 4])),
], [(0.0, -189.0, 5.0, 0.0), (1.42, -189.0 + 1.42 * 99, 5.0, 0.0), (1.62, -35.0, 5.0, 2.0), (1.86, -28.0, 4.0, 0.0), (2.00, -29.0, 4.0, -4.0), (2.28, -46.0, 5.0, -4.0), (2.75, -47.0, -4.0, 6.0),
    (3.20, -45.0, 5.0, -6.0), (3.44, -46.0, 3.0, 0.0), (3.64, -29.0, 2.0, 0.0), (3.72, -29.0, 2.0, 0.0), (3.98, -52.0, 5.0, -8.0), (4.60, -52.0, 7.0, -8.0), (5.12, -48.0, 10.0, -6.0), (5.62, -12.0, 14.0, -20.0),
    (5.8, -12.0, 14.0, -30.0), (9.6, -16.0, 2.0, -44.0), (10.3, -17.5, 4.0, -44.0), (10.7, -19.0, 5.5, -42.0), (LEN, -19.0, 5.5, -42.0)],
    dict(t0=5.72, t1=10.10, bone='hips', at=[3.7, 21.8, 6.5], out=[(5.6, 152.0), (6.6, 150.0), (8.3, 142.0), (8.9, 134.0), (LEN, 134.0)], far=[(5.6, 17.0), (8.3, 17.5), (8.9, 18.5), (LEN, 18.5)]),
    v0=99, more=pulling(1.0, 1.0))

FLY = dict(ft_fl=[1, 7, 7], ft_fr=[-1, 9, 6], ft_bl=[2, 13, 10], ft_br=[-2, 10, 13])
REAR = Hyena('rear', 'spotted_hyena', [
    (0.0, CHASE), (2.75, dict(CHASE, jaw=8)),
    (3.10, dict(LOW, run=0, ear_back=-6)), (3.72, dict(LOW, at=[0, -5, 1.5], ear_back=-10, jaw=2, stB=[0, -2])),
    (3.86, dict(at=[0, -1.5, -2], body=[-4, 0, 0], run=0, jaw=12)), (4.02, dict(at=[0, .5, 0], body=[-24, 0, 0], neck=[-14, 0, 0], head=[-18, 0, 0], jaw=36, ear_back=20, air=0, tail=[30, 10, 0], hackle=1.2)),
    (4.12, dict(PULL, body=[-24, 0, 0], neck=[-6, 0, 0], head=[-22, 0, 0], jaw=9, air=0, **FLY)),
    (4.34, dict(body=[-20, 0, 0], neck=[-2, 0, 0], head=[-18, 0, 0], air=0, sway=[0, 0, 0], chest=[0, 0, 0], hips=[0, 0, 0])),
    (4.52, dict(body=[2, 0, -8], chest=[0, 8, 0], hips=[4, 12, 0], neck=[2, 10, 0], head=[-8, 0, -10], air=1, ear_back=32, tail=[80, 20, 10], sway=[-20, -20, -10])),   # off the ground
    (4.86, dict(body=[13, 0, -12], chest=[0, 8, 0], hips=[6, 12, 0], neck=[-6, 10, 0], head=[4, 0, -14], air=1, tail=[90, 14, 6], sway=[-16, -20, -20])),
    (5.12, dict(body=[-10, 0, -4], hips=[2, 2, 0], chest=[0, 2, 0], neck=[4, 0, 0], head=[-10, 0, -4], air=1, ft_fl=[1, 5, 0], ft_fr=[-1, 6, 0], ft_bl=[2, 3, 2], ft_br=[-2, 2, 4])),
    (5.28, dict(air=0, body=[-6, 0, 3], at=[0, -5, 0], drag=.7, sway=[14, 14, 10])),
    (5.62, dict(PULL, drag=0, sway=[0, 0, 0], at=[0, 0, 0], chest=[0, 0, 0], hips=[0, 0, 0])), (8.3, PULL),
    (8.78, dict(body=[8, 0, 0], neck=[24, 0, 0], head=[20, 0, 0], stF=[1.5, -2], tail=[24, 0, 0])),
    (10.66, dict(body=[8, 0, 0], neck=[24, 0, 0], head=[20, 0, 0], ear_back=10, tail=[10, 0, 0], hackle=1.1)), (10.84, dict(body=[0, 0, 0], ear_back=26, tail=[34, 8, 0], head=[8, 0, 0])), (11.02, dict(body=[6, 0, 0], head=[16, 0, 0])), (11.16, dict(body=[-3, 0, 0], ear_back=26, tail=[40, 10, 0], head=[4, 0, 0])),
], [(0.0, -207.0, -14.0, 0.0), (1.30, -207.0 + 1.3 * 99, -15.0, -4.0), (1.70, -44.0, -27.0, -20.0), (2.20, 4.0, -46.0, -14.0), (2.65, 48.0, -43.0, 14.0), (3.00, 72.0, -26.0, 60.0), (3.30, 78.0, -9.0, 130.0),
    (3.55, 77.0, -2.0, 178.0), (3.84, 72.0, 0.0, 180.0), (4.10, 54.0, 1.0, 180.0), (LEN, 54.0, 1.0, 180.0)],
    dict(t0=4.10, t1=LEN + 1, bone='hips', at=[0, 20.6, 12.6], out=[(4.0, 360.0), (4.26, 361.0), (4.50, 380.0), (4.80, 452.0), (5.10, 536.0), (5.34, 588.0), (5.62, 578.0), (8.3, 580.0), (8.9, 574.0), (LEN, 574.0)],
         far=[(4.0, 16.0), (4.6, 18.0), (5.1, 18.0), (5.4, 16.5), (LEN, 17.5)]),
    v0=99, more=pulling(1.1, 2.0))

FRONT = Hyena('front', 'spotted_hyena', [
    (0.0, CHASE), (2.75, dict(CHASE, jaw=8)), (3.15, dict(LOW, run=0)), (4.20, dict(LOW, ear_back=-8)),
    (4.50, dict(at=[0, -1.5, 1], body=[-8, 0, 0], neck=[-8, 0, 0], head=[-8, 0, 0], jaw=10, ear_back=-10)), (4.95, dict(at=[0, -4, 1.5], ear_back=12, body=[-4, 0, 0])),
    (5.26, dict(at=[0, -1.4, 3], body=[-22, 0, 0], neck=[-16, 0, 0], head=[-16, 0, 0], jaw=24, ear_back=32, tail=[20, 0, 0], stF=[1, -3])),                       # the horns have come round to her
    (5.56, dict(LOW, ear_back=20, hackle=1.25, jaw=14)), (6.10, dict(LOW, ear_back=6, sway=[8, 8, 8], jaw=6)), (6.80, dict(LOW, at=[0, -5, 1.5], ear_back=-10, jaw=3, sway=[-6, -6, -6], stF=[0, 0], stB=[0, -2])),
    (6.94, dict(air=0, airF=0)), (7.08, dict(at=[0, 3, -1], body=[-26, 0, 0], neck=[-16, 0, 0], head=[-20, 0, 0], jaw=36, ear_back=16, tail=[36, 10, 0], air=.8, airF=1, ft_fl=[1, 5, -5], ft_fr=[-1, 4, -6], ft_bl=[0, 3, 6], ft_br=[0, 2, 8])), (7.24, dict(air=1)),
    (7.22, dict(PULL, body=[-30, 0, 0], hips=[6, 0, 0], neck=[-10, 0, 0], head=[-24, 0, 0], airF=1, ft_fl=[1, 5, -5], ft_fr=[-1, 4, -6])), (7.40, dict(airF=1, air=0)), (7.56, dict(PULL, body=[-18, 0, 0], hips=[4, 0, 0], ft_fl=[1, 6, -2], ft_fr=[-1, 5, -1])), (7.98, dict(airF=1, ft_fl=[1, 4, 0], ft_fr=[-1, 5, 1])), (8.26, dict(airF=0)), (7.7, dict(PULL, hips=[0, 0, 0])), (8.3, dict(PULL)),
    (8.80, dict(body=[10, 0, 0], neck=[28, 0, 0], head=[24, 0, 0], tail=[20, 0, 0], stF=[1.5, -1])),
    (10.40, dict(body=[10, 0, 0], neck=[28, 0, 0], head=[24, 0, 0], jaw=9, ear_back=6, tail=[6, 0, 0], hackle=1.0, stF=[1.5, -1])),
    (10.54, dict(jaw=13, neck=[24, 0, 0], head=[18, 0, 0])), (10.90, dict(body=[-2, 0, 0], at=[0, 0, 0], neck=[-12, 10, 0], head=[-2, 26, 0], jaw=6, ear_back=-14, stF=[0, 0], stB=[0, 0], tail=[16, 0, 0])),
    (LEN, dict(neck=[-12, 12, 0], head=[-2, 30, 6], jaw=5)),
], [(0.0, -227.0, 20.0, 0.0), (1.30, -227.0 + 1.3 * 99, 23.0, 4.0), (1.70, -62.0, 33.0, 16.0), (2.20, -14.0, 52.0, 14.0), (2.65, 30.0, 58.0, 0.0), (3.00, 53.0, 55.0, -30.0), (3.30, 61.0, 49.0, -90.0),
    (3.60, 62.0, 45.0, -142.0), (4.40, 62.0, 46.0, -142.0), (4.95, 68.0, 48.0, -140.0), (5.20, 68.0, 46.0, -140.0), (5.46, 82.0, 54.0, -142.0), (6.10, 80.0, 42.0, -146.0), (6.75, 70.0, 34.0, -146.0), (7.10, 58.0, 24.0, -155.0),
    (9.6, 31.0, -8.0, -210.0), (10.6, 32.5, -9.0, -210.0), (11.0, 33.5, -9.6, -210.0), (LEN, 33.5, -9.6, -210.0)],
    dict(t0=7.20, t1=10.52, bone='neck_mid', at=[0, 26.4, -13.4], out=[(7.0, 24.0), (8.3, 22.0), (8.62, 2.0), (9.0, -30.0), (LEN, -30.0)], far=[(7.0, 18.5), (8.3, 17.5), (LEN, 18.0)]),
    v0=99, more=lambda t: pulling(.8, 3.0)(t) if t > 7.2 else {})
PACK = (GREY, REAR, FRONT)


# === pictures =============================================================================================================
def full(p):
    return {b: (tuple(c.get('rotation', (0, 0, 0))), tuple(c.get('position', (0, 0, 0))), tuple(c.get('scale', (1, 1, 1)))) for b, c in p.items()}


MODELS = {}


def boxes(model, pose, place):
    m = MODELS.get(model) or MODELS.setdefault(model, lab.Model(model))
    return [(b, [stage_to_world(place[:2], place[2], q) for q in cs], c) for b, cs, c in m.posed(full(pose))]


def moment(t):
    """Every animal at t as flat corner numbers, gemsbok first."""
    t = round(t, 4)
    out = [[v for _, cs, _ in boxes('gemsbok', g_pose(t), g_place(t)) for p in cs for v in p]]
    for h in PACK:
        out.append([v for _, cs, _ in boxes('spotted_hyena', h.pose(t), h.place(t)) for p in cs for v in p])
    return out


# what the camera looks at (s, n, height) and how wide it sees (px from the middle up)
EYE = [(0.0, -146.0, 0.0, 14, 44), (1.2, -36.0, 0.0, 14, 44), (1.8, 0.0, 0.0, 14, 42), (2.6, 12.0, 2.0, 12, 48), (3.4, 26.0, 6.0, 12, 50), (4.2, 26.0, 6.0, 13, 48), (4.8, 16.0, 6.0, 14, 46), (5.6, 16.0, 6.0, 14, 44),
       (6.6, 12.0, 0.0, 13, 38), (8.2, 8.0, -4.0, 11, 35), (9.0, 6.0, -4.0, 9, 33), (LEN, 6.0, -4.0, 9, 31)]
CAMS = {'side': (1, .16, 0), 'side2': (-1, .16, 0), 'hero': (.85, .42, -.6), 'hero2': (-.85, .42, -.6), 'back': (.7, .45, .75), 'back2': (-.7, .45, .75), 'top': (.001, 1, .02), 'front': (.1, .2, -1)}


def draw(times, cams, w, h, out, zoom=1.0, near=None):
    """Every picture (k, cam, jpg) handed to out; three browsers share the work. near: look at one animal instead (its number)."""
    import hunt_film as hf
    import viewer_shot
    with Pool(min(12, max(1, len(times) // 3 + 1))) as pool:
        rows = pool.map(moment, times, chunksize=max(1, len(times) // 48))
    import struct
    packed = [base64.b64encode(b''.join(struct.pack(f'<{len(r[a])}f', *r[a]) for r in rows)).decode() for a in range(4)]
    at, wide = [], []
    for k, t in enumerate(times):
        s, n, y, r = (spline(t, [(e[0], e[i]) for e in EYE]) for i in (1, 2, 3, 4))
        c = [n, y, -s]
        if near is not None:
            v = rows[k][near]
            c = [(min(v[i::3]) + max(v[i::3])) / 2 for i in range(3)]
        at.append(c)
        wide.append(r / zoom)
    looks = [('gemsbok', 'gemsbok/gemsbok')] + [('spotted_hyena', q.coat) for q in PACK]
    data = {'black': False, 'fov': 22, 'at': at, 'actors': [{**hf._shape(m, c), 'at': p} for (m, c), p in zip(looks, packed)]}
    page = hf.PAGE % {'three': (HERE / 'vendor/three.min.js').read_text(encoding='utf-8'), 'data': json.dumps(data), 'w': w, 'h': h}
    page = page.replace('sc.left=sc.bottom=-70;sc.right=sc.top=70', 'sc.left=sc.bottom=-130;sc.right=sc.top=130')

    def part(js):
        with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
            html = Path(work) / 'film.html'
            html.write_text(page, encoding='utf-8')
            b = viewer_shot.Browser(str(Path(work) / 'profile'), f'{w},{h}', gpu=True)
            try:
                b.call('Page.navigate', url=html.as_uri())
                import time
                for _ in range(400):
                    try:
                        if b.evaluate('(window.n||0)>=4'):
                            break
                    except RuntimeError:
                        pass
                    time.sleep(.05)
                for k, cam in js:
                    d = b.evaluate(f'shot({k},{json.dumps(CAMS[cam] if isinstance(cam, str) else cam)},{wide[k]:.3f})')
                    out(k, cam, base64.b64decode(d.split(',', 1)[1]))
            finally:
                b.close()
    jobs = [(k, c) for k in range(len(times)) for c in cams]
    parts = 1 if len(jobs) < 24 else 3
    size = (len(jobs) + parts - 1) // parts
    with ThreadPoolExecutor(parts) as ex:
        list(ex.map(part, [jobs[i:i + size] for i in range(0, len(jobs), size)]))


def stills(path, times, cams, cols=4, w=560, h=380, zoom=1.0, near=None):
    from PIL import Image, ImageDraw
    rows = (len(times) + cols - 1) // cols
    sheet = Image.new('RGB', (w * cols, h * rows * len(cams)))

    def out(k, cam, jpg):
        im = Image.open(io.BytesIO(jpg)).convert('RGB')
        ImageDraw.Draw(im).text((9, 7), f'{times[k]:.2f}', fill=(20, 20, 20), font_size=18)
        sheet.paste(im, (w * (k % cols), h * (k // cols + rows * list(cams).index(cam))))
    draw(times, cams, w, h, out, zoom, near)
    sheet.save(path)
    print('wrote', path, sheet.size)


def film(path, cams=('side2', 'hero2'), slow=1, w=800, h=600, a=0.0, b=LEN, fps=30):
    """slow > 1: the slow film goes to path and the one at its own pace next to it (_normal), both from the same pictures."""
    n = round((b - a) * fps * slow)
    times = [round(a + k / (fps * slow), 4) for k in range(n)]
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        def out(k, cam, jpg):
            (Path(work) / f'{list(cams).index(cam)}_{k:05d}.jpg').write_bytes(jpg)
        draw(times, cams, w, h, out)
        def cut(to, every):
            ins = [x for i in range(len(cams)) for x in ('-framerate', str(fps * every), '-i', str(Path(work) / f'{i}_%05d.jpg'))]
            mix = f'hstack=inputs={len(cams)},fps={fps}' if len(cams) > 1 else f'fps={fps}'
            subprocess.run(['ffmpeg', '-v', 'error', '-y', *ins, '-filter_complex', mix, '-c:v', 'libx264', '-crf', '19', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(to)], check=True)
        cut(path, 1)
        if slow > 1:
            cut(Path(path).with_name(Path(path).stem + '_normal.mp4'), slow)
    print('wrote', path)


def look_over(k):
    """One moment's numbers: each animal's feet short of their places, how deep it is in the ground, how deep the pairs are."""
    import clip_check as cc
    t = round(k / 40, 4)
    out, posed = [], []
    for i, who in enumerate([None, *PACK]):
        pl = g_place(t) if i == 0 else who.place(t)
        po = g_pose(t) if i == 0 else who.pose(t)
        bx = boxes('gemsbok' if i == 0 else 'spotted_hyena', po, pl)
        posed.append(bx)
        low = min((round(min(q[1] for q in cs), 2), b) for b, cs, _ in bx)
        miss = {}
        air = g_air if i == 0 else who.air
        for f in gr.TAGS:
            if air(f, t) > .02:
                continue
            st = g_steps()(f, t) if i == 0 else who.steps(f, t)
            if i == 0:
                at, home = stage_to_world(pl[:2], pl[2], G.frames(po, [G.leg[f]['chain'][-1]])[G.leg[f]['chain'][-1]][0]), G.leg[f]['end'][1]
            else:
                b = f'leg_{f}_paw'
                at, home = stage_to_world(pl[:2], pl[2], joint(po, b)), H.piv[b][1]
            miss[f] = round(max(0.0, at[1] - home - st[3] - .8), 2)
        out.append((low, {f: v for f, v in miss.items() if v > .6}))
    deep = []
    for a in range(4):
        for b in range(a + 1, 4):
            A, B = cc.Boxes(posed[a]), cc.Boxes(posed[b])
            if not A.overlaps(B):
                continue
            got = {}
            for tag, pts, into in ((0, cc.with_edges_all(posed[a]), B.near(A)), (1, cc.with_edges_all(posed[b]), A.near(B))):
                for (bn, hit_), d in into.deepest_named(pts).items():
                    key = (bn, hit_) if tag == 0 else (hit_, bn)
                    got[key] = max(got.get(key, 0.0), d)
            deep += [(round(d, 1), a, b, *k2) for k2, d in got.items() if d > 1.0]
    return t, out, sorted(deep, reverse=True)[:6]


NAMES = ('gemsbok', *(h.name for h in PACK))


def check():
    """Where the scene is wrong in numbers: said as stretches of time with their worst moment."""
    with Pool(14) as pool:
        rows = pool.map(look_over, range(0, round(LEN * 40) + 1), chunksize=6)
    runs = {}

    def say(key, t, v):
        r = runs.setdefault(key, [])
        if r and t - r[-1][1] < .08:
            r[-1][1] = t
            if v > r[-1][2]:
                r[-1][2:] = [v, t]
        else:
            r.append([t, t, v, t])
    for t, out, deep in rows:
        for n, (low, miss) in zip(NAMES, out):
            if low[0] < -.9:
                say(f'{n}: {low[1]} in the ground', t, -low[0])
            for f, v in miss.items():
                say(f'{n}: {f} hangs over the ground', t, v)
        for d, a, b, p, q in deep:
            say(f'{NAMES[a]} {p} / {NAMES[b]} {q}', t, d)
    # jerks: a corner of the body that changes its speed too fast (px per frame per frame, at 60 a second)
    for key, rs in sorted(runs.items(), key=lambda kv: -max(r[2] for r in kv[1])):
        print(f'{key:52s}', '  '.join(f'{a:.2f}-{b:.2f} ({v:.1f} at {w:.2f})' for a, b, v, w in rs))


def main(a):
    if a and a[0] == 'check':
        check()
        return 0
    if not a or a[0] not in ('stills', 'film'):
        print(__doc__)
        return 1
    if a[0] == 'stills':
        stills(a[1], [float(v) for v in a[2].split(',')], a[3].split(',') if len(a) > 3 else ['side2', 'hero2'], int(a[4]) if len(a) > 4 else 4)
    else:
        film(a[1], a[2].split(',') if len(a) > 2 else ('side2', 'hero2'), int(a[3]) if len(a) > 3 else 1)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
