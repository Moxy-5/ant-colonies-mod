"""Elephants acting together in time (2026-12-23): key poses of elephant_act.py played as one flowing scene, and filmed.

    from elephant_act import Act
    from elephant_play import Play, film, strip, check

    def cast():                                    # a plain function of the module: the helpers' processes call it again
        return [Play('', [(0.0, (0, 0), 0, Act(...)), (1.2, (0, -40), 0, Act(...)), ...], more=breathe),
                Play('cow', [...])]
    film(cast, 'x.mp4', shots=[(0, 4, (1, .15, -.3), 'both', 75), (4, 9, (.7, .2, -.8), 'heads', 38)])
    strip(cast, 'x.png', [0, .4, .8], ...)         # pictures at those moments; as a quick draft: the ears without their weight
    check(cast)                                    # feet that miss, what goes through what (quick too; the last time with quick=False)

A key is (seconds, (x, z) where it stands, how far it is turned, its Act). 16 pixels are a block; turned 0 looks to -z, 180 to +z, 90 to -x;
write turns so that they run on (166 to 186, never 350 to 10). Between keys everything flows and rests only where two keys are the same: for a
hold, write the key twice. Nothing arrives at the same time: eyes first, then the weight, chest, neck, head, jaw, tail (LAG).

Feet look after themselves. A planted foot stays on its spot of ground however the body moves; it takes a real step when its place at the
next key is elsewhere (another place or turn, or the Act's `feet`). Far ways become a walk, back foot then front foot of a side; `walk`
[(from, to, strides)] sets one by hand (fewer strides: longer steps). The legs are pillars: the body rides as high as they allow, a foot that must
reach tips onto its toes or heel. Only an Act's `down` folds the knees, and fast: 2 pixels are 20 degrees, 4 are 35; a
`roll` or `pitch` of the body folds one side or end too: lean with `side` or `forward`, let chest, hips, neck and head do the tilting. check() names bent knees.

more(t): numbers added to any of Act's own, for breath, sway, nods, sobs: {'roll': 2, 'head': (3, 0, 0), 'ears': (5, 0, 0)}.
trunks: [(seconds, trunk, on)] more places for the trunk's tip between the keys. on: 'mouth', 'brow', 'between', 'back', 'rump', 'crown',
'cheek' of the OTHER one, or (bone, (x, y, z)) with a point of the bull's model: the tip follows it however the other one moves.
"""
import hashlib
import io
import json
import math
import os
import pickle
import re
import subprocess
import sys
import tempfile
import time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import ear_kit  # noqa: E402
import elephant_act as ea  # noqa: E402
import elephant_scenes_family as fam  # noqa: E402
import elephant_trunk_scenes as ets  # noqa: E402
import hunt_film as hf  # noqa: E402
from elephant_trunk_scenes import flowing, smooth  # noqa: E402
from model_parts import cross, turn_y, vadd, vsub  # noqa: E402
from trunk_kit import mat_vec  # noqa: E402

LAG = {'gaze': -.08, 'chest': .05, 'neck': .09, 'head': .13, 'jaw': .10, 'ears': .03, 'tail': .18, 'swing': .20}
GAIT = {'bl': 0.0, 'fl': .25, 'br': .5, 'fr': .75}                   # an elephant's walk; each foot is off the ground for SWING of a stride
SWING = .38
PLACES = {'back': ('body', (0, 74, -8)), 'rump': ('hips', (0, 72, 30)), 'crown': ('head', (0, 88, -40)), 'cheek': ('head', (14, 56, -48))}
WORKERS = 3                                                        # (several of us share this PC)


def _wide(name, v):
    """An Act's value as a flat list."""
    if name == 'ears':
        l, r = v if isinstance(v[0], (list, tuple)) else (v, v)
        return [*l, *r]
    if name == 'shut':
        return list(v) if isinstance(v, (list, tuple)) else [v, v]
    return list(v) if isinstance(v, (list, tuple)) else [v]


class Play(ea.Act):
    still = False

    def __init__(self, form, keys, more=None, trunks=(), walk=None, length=None):
        super().__init__()
        self.form, self.keys, self.more = form, keys, more or (lambda t: {})
        self.size = fam.REST['african_elephant' + ('_' + form if form else '')]
        self.length = length or keys[-1][0]
        self.rows = {n: [(t, _wide(n, a.v[n])) for t, _, _, a in keys] for n in self.v}
        self.way = [(t, [x, z, turned]) for t, (x, z), turned, _ in keys]
        aim = [(t, [*(a.aim[0][1])]) for t, _, _, a in keys]
        for t, trunk, *on in trunks:
            aim.append((t, [*(trunk or ea.HANG), 1 if trunk else 0, 0] + ([on[0]] if on and on[0] else [])))
        self.aim = sorted(aim, key=lambda k: k[0])
        self.falls, self.known_v = None, {}
        el = ea.elephant(form)
        idle = el.idle.pose(0)
        self.rest = {}
        for leg in ea.LEGS:
            R, T = el.frame(idle, f'leg_{leg}_foot')
            p = vadd(mat_vec(R, el.piv[f'leg_{leg}_foot']), T)
            self.rest[leg] = (p[0], p[2])
        self.plan(walk)

    # where it is, and its numbers
    def place(self, t):
        return flowing(self.way, t)

    def value(self, t):
        t = round(t * 360) / 360
        if t not in self.known_v:
            now = {n: flowing(rows, t - LAG.get(n, 0)) for n, rows in self.rows.items()}
            for extra in (self.gait(t), self.more(t)):
                for n, v in extra.items():
                    v = _wide(n, v)
                    now[n] = [a + (v[i] if i < len(v) else 0) for i, a in enumerate(now[n])]
            now['shut'] = [max(0.0, min(1.0, s)) for s in now['shut']]
            now['jaw'] = [max(0.0, now['jaw'][0])]
            if self.falls:
                now['down'] = [now['down'][0] + self.fallen(t)[0]]
            self.known_v[t] = now
        return self.known_v[t]

    def head(self, t):
        now = self.value(t)
        keep = self.v
        self.v = {n: v[0] if len(v) == 1 else (tuple(v[:3]), tuple(v[3:])) if n == 'ears' else tuple(v) for n, v in now.items()}
        try:
            return super().head(t)
        finally:
            self.v = keep

    # its feet
    def spot(self, leg, t, act=None):
        """Where on the stage a foot belongs when it stands as at t."""
        x, z, turned = self.place(t)
        a, s = act or self.offset(leg, t)
        p = mat_vec(turn_y(turned), [self.rest[leg][0] + s * self.size, 0, self.rest[leg][1] - a * self.size])
        return p[0] + x, p[2] + z

    def offset(self, leg, t):
        return flowing([(k[0], [float(c) for c in k[3].steps.get(leg, (0, 0, 0))[:2]]) for k in self.keys], t)

    def plan(self, walk):
        """Each leg's steps: [(lifts, lands, from, to)]."""
        self.walks, self.moves = [], {leg: [] for leg in ea.LEGS}
        at = {leg: self.spot(leg, self.keys[0][0]) for leg in ea.LEGS}
        spans = list(zip(self.keys, self.keys[1:]))
        far = []
        for a, b in spans:
            way, turn = math.dist(a[1], b[1]) / self.size, abs(b[2] - a[2])
            far.append(max(math.ceil(way / 38 - .15), math.ceil(turn / 38 - .15)) if way > 22 or turn > 16 else 0)
        if walk is None:                                   # neighbouring far spans are one walk
            walk, i = [], 0
            while i < len(spans):
                j = i
                while j < len(spans) and far[j]:
                    j += 1
                if j > i:
                    walk.append((spans[i][0][0], spans[j - 1][1][0], sum(far[i:j])))
                i = max(j, i + 1)
        todo = [(t0, 'walk', t1, n) for t0, t1, n in walk]
        for a, b in spans:
            if not any(t0 - 1e-6 <= a[0] and b[0] <= t1 + 1e-6 for t0, t1, _ in walk):
                todo.append((a[0], 'step', b, a))
        for t0, kind, *rest in sorted(todo, key=lambda k: k[0]):
            if kind == 'walk':
                t1, n = rest
                T = (t1 - t0) / (n - 1 + .75 + SWING)
                self.walks.append((t0, t1, T))
                for leg in ea.LEGS:
                    for k in range(n):
                        up = t0 + T * (k + GAIT[leg])
                        land = up + T * SWING
                        mid = t1 if k == n - 1 else min(t1, land + T * (1 - SWING) * .57)      # (a little ahead of it)
                        a, s, *_ = self.offset(leg, mid)
                        lean = 0 if k == n - 1 else flowing(self.rows['forward'], mid)[0]     # (who leans into the run steps out under it)
                        to = self.spot(leg, mid, (a + lean, s))
                        if math.dist(at[leg], to) > 1:
                            self.moves[leg].append((up, land, at[leg], to))
                            at[leg] = to
                continue
            b, a = rest
            go = [leg for leg in ('bl', 'fl', 'br', 'fr') if math.dist(at[leg], self.spot(leg, b[0])) > 1.2]
            gap = b[0] - a[0]
            wide = min(.6, gap / (1 + .7 * max(0, len(go) - 1)))
            start = a[0] + (gap - wide * (1 + .7 * max(0, len(go) - 1))) * .5
            for i, leg in enumerate(go):
                up, land = start + i * wide * .7, start + i * wide * .7 + wide
                if a[3].steps.get(leg, (0, 0, 0))[2] > 1:                                    # (it is in the air already)
                    up = a[0]
                if b[3].steps.get(leg, (0, 0, 0))[2] > 1:
                    land = b[0]
                to = self.spot(leg, b[0])
                self.moves[leg].append((up, land, at[leg], to))
                at[leg] = to
        self.first = {leg: self.spot(leg, self.keys[0][0]) for leg in ea.LEGS}

    def feet(self, t):
        x, z, turned = self.place(t)
        out, rolls = {}, self.fallen(t)[1:] if self.falls else (0, 0, 0, 0)
        for leg, roll in zip(ea.LEGS, rolls):
            p, high = self.first[leg], flowing([(k[0], [k[3].steps.get(leg, (0, 0, 0))[2]]) for k in self.keys], t)[0] * self.size
            for up, land, a, b in self.moves[leg]:
                if t >= land:
                    p = b
                elif t > up:
                    f = (t - up) / (land - up)
                    g = smooth(min(1.0, f * 1.22))                     # (it is out in front before it comes down: a reach, not a shuffle)
                    p = (a[0] + (b[0] - a[0]) * g, a[1] + (b[1] - a[1]) * g)
                    high = max(high, (2.5 + 4 * min(1, math.dist(a, b) / 30 / self.size)) * self.size * math.sin(math.pi * f ** .85))
                    roll += 16 * math.sin(math.pi * f) * (1 - f)       # (the toes leave the ground last)
                    break
            own = mat_vec(turn_y(-turned), [p[0] - x, 0, p[1] - z])
            _, up, along = self.tipped(roll)
            out[leg] = (own[2] - self.rest[leg][1] + along, high + up, own[0] - self.rest[leg][0], roll)
        return out

    def gait(self, t):
        """The body of a walking elephant: it rolls over the foot that carries it, its hips swing, its head nods at each front foot."""
        for t0, t1, T in self.walks:
            if t0 < t < t1:
                e = smooth((t - t0) / .4) * smooth((t1 - t) / .4) * min(1, .9 / T + .25)
                q = 2 * math.pi * (t - t0) / T
                rock = .7 + 2.6 * max(0.0, min(1.0, (.62 - T) / .3))           # (a runner rocks, fore and aft)
                return {'roll': 1.7 * e * math.sin(q - .6), 'side': 1.4 * e * math.sin(q - .6), 'down': .3 * e * math.cos(2 * q), 'pitch': rock * e * math.sin(2 * q),
                        'hips': (0, 2.6 * e * math.sin(q), 1.5 * e * math.sin(q - .6)), 'chest': (0, -2.2 * e * math.sin(q), 0),
                        'head': (2.4 * e * math.sin(2 * q - 1.2), 0, 0), 'neck': (1.4 * e * math.sin(2 * q - .8), 0, 0), 'tail': (0, 9 * e * math.sin(q - 1), 0),
                        'swing': (1.6 * e * math.sin(2 * q - 2), 1.5 * e * math.sin(q - 1))}
        return {}

    def let_down(self, el):
        """An elephant's legs are pillars (the user, 2026-12-23: "careful with the legs bending"). Fifteen times a second: how high the body can
        ride on them, and how far each foot that must reach tips onto its toes (or its heel) so that the others need not fold."""
        n, legs = math.ceil(self.length * 15) + 2, ea.LEGS
        idle = el.idle.pose(0)
        full, high, tips = {}, [], []
        for leg in legs:
            full[leg] = math.dist(self.joint(el, idle, f'leg_{leg}_1'), self.joint(el, idle, f'leg_{leg}_foot'))
        reach = lambda hip, foot: max(0.0, min(1.0, (abs(foot[2] - hip[2]) / self.size - 2) / 5))    # only ahead or behind: a lean to the side tips no foot  # noqa: E731
        for i in range(n):
            t = min(self.length, i / 15)
            pose, want, room = el.bare(self, t), self.feet(t), {}
            idle = el.idle.pose(round(t * 360) / 360 % el.idle.length)
            sunk = self.value(t)['down'][0] * self.size
            for leg in legs:
                back, up, side, _ = want[leg]
                if up < 1:
                    hip, foot = self.joint(el, pose, f'leg_{leg}_1'), vadd(self.joint(el, idle, f'leg_{leg}_foot'), [side, up, back])
                    room[leg] = (hip[0], hip[1] + sunk, hip[2]), foot, foot[1] + math.sqrt(max(0, full[leg] ** 2 - (hip[0] - foot[0]) ** 2 - (hip[2] - foot[2]) ** 2)) - hip[1] - sunk
            least = min((r[2] + 2.2 * self.size * reach(*r[:2]) for r in room.values()), default=0)
            high.append(min(least, sum(r[2] for r in room.values()) / max(1, len(room))))
            tips.append(room)
        def even(row, k=2):                                        # noqa: E306
            return [sum(row[max(0, min(n - 1, i + j))] for j in range(-k, k + 1)) / (2 * k + 1) for i in range(n)]
        high = even([min(high[max(0, i - 1):i + 2]) for i in range(n)])
        rolls = {leg: [0.0] * n for leg in legs}
        for i, room in enumerate(tips):
            sunk = self.value(min(self.length, i / 15))['down'][0] * self.size
            for leg, (hip, foot, _) in room.items():
                hip = (hip[0], hip[1] - sunk + high[i], hip[2])
                sign = 1 if foot[2] > hip[2] else -1               # behind it: onto its toes; ahead: onto its heel
                for r in range(0, 2 + round(28 * reach(hip, foot)), 2):
                    if math.dist(hip, vadd(foot, self.tipped(sign * r))) <= full[leg] + .3 * self.size:
                        break
                rolls[leg][i] = float(sign * r)
        self.falls = [(-h / self.size, *(row[i] for row in (even(rolls[leg], 1) for leg in legs))) for i, h in enumerate(high)]
        self.known_v.clear()
        for k in [k for k in el.bodies if k[0] is self]:
            del el.bodies[k]
        return self.falls

    def joint(self, el, pose, bone):
        R, T = el.frame(pose, bone)
        return vadd(mat_vec(R, el.piv[bone]), T)

    def tipped(self, roll):
        """How far the ankle moves when the foot tips about its toes (+) or its heel (-): [0, up, back]."""
        a, (far, tall) = math.radians(abs(roll)), (6.0 * self.size, 6.2 * self.size)
        up, along = tall * math.cos(a) + far * math.sin(a) - tall, far * math.cos(a) - tall * math.sin(a) - far
        return [0, up, along if roll > 0 else -along]

    def fallen(self, t):
        x = max(0.0, min(len(self.falls) - 1.001, t * 15))
        i = int(x)
        return [a + (b - a) * (x - i) for a, b in zip(self.falls[i], self.falls[i + 1])]

    # a place on the other one, in this one's own frame
    def mark(self, el, name, t):
        o, s = self.other
        near = 'between' if name == 'between' else name
        p = self.on_stage_at(t, el, near, own=True) if name == 'between' else None
        there = s.on_stage_at(t, o, near)
        if p:
            there = [(a + b) / 2 for a, b in zip(p, there)]
        x, z, turned = self.place(t)
        return mat_vec(turn_y(-turned), vsub(there, [x, 0, z]))

    def on_stage_at(self, t, el, name, own=False):
        if isinstance(name, str) and name in fam.MARKS:
            bone, p = 'head', el.fit(fam.MARKS[name], True)
        else:
            bone, p = PLACES[name] if isinstance(name, str) else name
            p = el.fit(p, True) if bone in ('head', 'jaw') else [c * self.size for c in p]
        R, T = el.frame(el.bare(self, t), bone)
        x, z, turned = self.place(t)
        return vadd(mat_vec(turn_y(turned), vadd(mat_vec(R, p), T)), [x, 0, z])


def _off(el, play, t):
    pose, idle = el.bare(play, t), el.idle.pose(round(t * 360) / 360 % el.idle.length)
    want, out = play.feet(t), {}
    for leg in ea.LEGS:
        f = f'leg_{leg}_foot'
        (R, T), (R0, T0) = el.frame(pose, f), el.frame(idle, f)
        back, up, side, _ = want[leg]
        out[leg] = math.dist(vadd(mat_vec(R, el.piv[f]), T), vadd(vadd(mat_vec(R0, el.piv[f]), T0), [side, up, back]))
    return out


def ready(cast, known=None):
    """The players with each other known, their bodies let down, their ears worked out."""
    two = cast()
    els = [ea.elephant(p.form) for p in two]
    if len(two) > 1:
        for i, p in enumerate(two):
            p.other = (els[1 - i], two[1 - i])
    for i, (el, p) in enumerate(zip(els, two)):
        if known:
            p.falls, ears = known[i]
            p.still = not ears
            if ears:
                el.ears[p] = ears
    return list(zip(els, two))


def _fall(job):
    cast, i = job
    el, p = ready(cast)[i]
    return p.let_down(el)


def _ear(job):
    cast, i, side, falls = job
    el, p = ready(cast)[i]
    p.falls = falls
    return ear_kit.track(el, p, lambda t: el.bare(p, t), side)


def _key(p):
    """What the ears and the let-down hang on: the whole part, sampled, and the shape of the animal."""
    seen = [[(n, [round(c, 3) for c in v]) for n, v in p.value(k / 30).items()] + [round(c, 2) for f in p.feet(k / 30).values() for c in f]
            for k in range(math.ceil(p.length * 30) + 1)]
    shape = [Path(f).stat().st_mtime for f in (ear_kit.__file__, ets.GEO / 'african_elephant_tusker.geo.json')]
    return hashlib.sha1(repr((p.form, p.length, shape, seen)).encode()).hexdigest()[:20]


def prepared(cast, pool, quick=False):
    """[(let down, ears)] of each player: from the last time if nothing in its part has changed; quick: the ears without their weight."""
    two, KEPT = cast(), Path(tempfile.gettempdir()) / 'elephant_play'
    KEPT.mkdir(exist_ok=True)
    files = [KEPT / f'{_key(p)}.pickle' for p in two]
    out = [pickle.loads(f.read_bytes()) if f.exists() else None for f in files]
    todo = [i for i, x in enumerate(out) if not x]
    falls = dict(zip(todo, pool.map(_fall, [(cast, i) for i in todo])))
    if quick:
        return [x or (falls[i], None) for i, x in enumerate(out)]
    jobs = [(cast, i, s, falls[i]) for i in todo for s in 'lr']
    for (_, i, s, _), rows in zip(jobs, list(pool.map(_ear, jobs))):
        out[i] = (falls[i], [{**a, **b} for a, b in zip(out[i][1], rows)] if out[i] else rows)
    for i in todo:
        part = files[i].with_suffix(f'.{os.getpid()}')
        part.write_bytes(pickle.dumps(out[i]))
        part.replace(files[i])
    return out


def _boxes(pair, t):
    out = []
    for el, p in pair:
        x, z, turned = p.place(t)
        R = turn_y(turned)
        out.append([(b, [vadd(mat_vec(R, q), [x, 0, z]) for q in cs], c) for b, cs, *c in el.animal.model.posed(el.pose(p, t))])
    return out


SEE = {'both': (0, 1), 'first': (0,), 'second': (1,), 'heads': (0, 1), 'head1': (0,), 'head2': (1,)}


def _camera(pair, t, at):
    if not isinstance(at, str):
        return list(at)
    ps = []
    for i in SEE[at]:
        _, p = pair[min(i, len(pair) - 1)]
        ts = [max(0, min(p.length, t + d)) for d in (-.4, -.2, 0, .2, .4)]                   # (the camera glides)
        for q in ts:
            x, z, turned = p.place(q)
            w = mat_vec(turn_y(turned), [0, (56 if 'head' in at else 42) * p.size, (-46 if 'head' in at else -8) * p.size])
            ps.append([w[0] + x, w[1], w[2] + z])
    return [sum(p[i] for p in ps) / len(ps) for i in range(3)]


def _draw(job):
    """Some of the pictures, by one process: [(number, jpg)]."""
    cast, known, times, first, w, h, black = job               # times: [(seconds, camera, at, see)]
    pair = ready(cast, known)
    rows = [_boxes(pair, t) for t, *_ in times]
    mids = [_camera(pair, t, at) for t, _, at, _ in times]
    cams = [c for _, c, *_ in times]
    near = [see / hf._zoom([1, 1, 1], c, w / h) for _, c, _, see in times]
    real, page, got = hf._page, hf.PAGE, []

    def framed(*args):
        html = real(*args)[0]
        return re.sub(r'"at": \[\[.*?\]\]', lambda _: f'"near": {json.dumps(near)}, "at": ' + json.dumps(mids), html, count=1), [1, 1, 1]
    hf._page, hf.PAGE = framed, ea.clear(page)
    try:
        actors = [hf.Actor(el.form, lambda k, i=i: [(b, cs, c[0] if c else None) for b, cs, c in rows[int(k)][i]], el.form) for i, (el, _) in enumerate(pair)]
        with_cam = sorted(set(map(tuple, cams)))
        if len(with_cam) == 1:
            hf._shots(actors, [float(k) for k in range(len(times))], with_cam, w, h, black, False, lambda k, c, jpg: got.append((first + k, jpg)))
        else:                                                  # (each picture only from its own camera)
            hf._shots(actors, [float(k) for k in range(len(times))], with_cam, w, h, black, False,
                      lambda k, c, jpg: got.append((first + k, jpg)) if tuple(cams[k]) == c else None)
    finally:
        hf._page, hf.PAGE = real, page
    return got


def _all(cast, times, w, h, black=False, quick=False):
    with ProcessPoolExecutor(WORKERS) as pool:
        known = prepared(cast, pool, quick)
        size, parts, k = min(45, max(6, math.ceil(len(times) / WORKERS))), [], 0
        while k < len(times):                                  # (one camera to a part, so none draws a picture twice)
            n = k
            while n < len(times) and n - k < size and times[n][1] == times[k][1]:
                n += 1
            parts.append((cast, known, times[k:n], k, w, h, black))
            k = n
        for got in pool.map(_draw, parts):
            yield from got


def _shot(shots, t):
    for t0, t1, cam, at, see in shots:
        if t < t1 or (t0, t1) == tuple(shots[-1][:2]):
            f = max(0.0, min(1.0, (t - t0) / (t1 - t0)))
            return t, tuple(cam), at, see[0] + (see[1] - see[0]) * smooth(f) if isinstance(see, (list, tuple)) else see


def film(cast, path, shots, w=960, h=600, start=0.0, end=None, fps=30, title='not finished', slow=1, quick=False):
    """shots: [(from, to, camera's way (x, y, z), 'both' / 'first' / 'second' / 'heads' / 'head1' / 'head2' or a point, half the height it
    sees in pixels: a number, or two to come nearer)]."""
    from PIL import Image, ImageDraw
    began = time.time()
    end = end or max(p.length for p in cast())
    times = [_shot(shots, start + k / fps / slow) for k in range(round((end - start) * fps * slow))]
    path = Path(path).resolve()
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        for k, jpg in _all(cast, times, w, h, quick=quick):
            im = Image.open(io.BytesIO(jpg)).convert('RGB')
            ImageDraw.Draw(im).text((12, 9), f'{title}   {times[k][0]:.1f} s', fill=(25, 25, 25), font_size=17)
            im.save(Path(work) / f'{k:05d}.jpg', quality=92)
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-framerate', str(fps), '-i', str(Path(work) / '%05d.jpg'), '-c:v', 'libx264', '-crf', '20',
                        '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(path)], check=True)
    print(f'wrote {path} ({len(times) / fps:.1f} s, {path.stat().st_size // 1024} KB, made in {time.time() - began:.0f} s)')


def strip(cast, path, times, cams=((1, .12, -.1),), at='both', see=80, cols=6, w=420, h=300, black=False, shots=None, quick=True):
    """Pictures of these moments, a block of rows for each camera; shots: the film's own cameras instead."""
    from PIL import Image, ImageDraw
    views = [[_shot(shots, t) for t in times]] if shots else [[(t, tuple(c), at, see) for t in times] for c in cams]
    rows = math.ceil(len(times) / cols)
    page = Image.new('RGB', (w * cols, h * rows * len(views)))
    flat = [v for view in views for v in view]
    for k, jpg in _all(cast, flat, w, h, black, quick):
        im = Image.open(io.BytesIO(jpg)).convert('RGB')
        if not black:
            ImageDraw.Draw(im).text((7, 5), f'{flat[k][0]:.2f}', fill=(20, 20, 20), font_size=15)
        i, v = k % len(times), k // len(times)
        page.paste(im, (w * (i % cols), h * (i // cols + rows * v)))
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    page.save(path)
    print('wrote', path)


def _kind(b):
    return next((k for k in ('trunk', 'tusk', 'ear', 'jaw', 'leg', 'tail') if b.startswith(k)), 'body')


def _middle(thin, box_, ways):
    """How deep the middle of a small box lies in another; 0 or less: outside."""
    at = [sum(q[i] for q in thin) / 8 for i in range(3)]
    deep = 1e9
    for way in ways:
        along = [sum(a * b for a, b in zip(q, way)) for q in box_]
        here = sum(a * b for a, b in zip(at, way))
        deep = min(deep, here - min(along), max(along) - here)
    return max(-9, deep)


def _look(job):
    cast, known, times, least = job
    pair, cuts, feet, knees = ready(cast, known), [], [], []
    for t in times:
        for i, (el, p) in enumerate(pair):
            feet += [(round(v, 1), i, leg, round(t, 2)) for leg, v in _off(el, p, t).items() if v > 1.2]
            pose, idle, want = el.bare(p, t), el.idle.pose(0), p.feet(t)
            knees += [(round(b), i, leg, round(t, 2)) for leg in ea.LEGS for b in [pose[f'leg_{leg}_2'][0][0] - idle[f'leg_{leg}_2'][0][0]] if b > 26 and want[leg][1] < 2.5 * p.size]
        sets = [[(n, cs, [min(p[i] for p in cs) for i in range(3)], [max(p[i] for p in cs) for i in range(3)]) for n, cs, _ in b] for b in _boxes(pair, t)]
        jobs = [(f'{i + 1} own', [x for x in s if x[0] in ('trunk_4', 'trunk_5', 'trunk_6', 'trunk_7')], [x for x in s if _kind(x[0]) in ('tusk', 'leg') or x[0] in ('chest', 'body')])
                for i, s in enumerate(sets)]
        if len(sets) > 1:
            jobs.append(('1 in 2', *sets))
        for who, A, B in jobs:
            worst = {}
            for n, c, lo, hi in A:
                for m, d, lo2, hi2 in B:
                    if lo[0] < hi2[0] and lo2[0] < hi[0] and lo[1] < hi2[1] and lo2[1] < hi[1] and lo[2] < hi2[2] and lo2[2] < hi[2]:
                        x, y = ea._axes(c), ea._axes(d)
                        k = ea._depth(c, d, x + y + [cross(p, q) for p in x for q in y])
                        key = (who, _kind(n), _kind(m))
                        for thin, box_, y_ in ((c, d, y), (d, c, x)):       # (a thin tusk right through something: how deep its middle is)
                            if _kind(n if thin is c else m) == 'tusk':
                                k = max(k, _middle(thin, box_, y_) + least)
                        if k > least and k > worst.get(key, 0):
                            worst[key] = k
            cuts += [(round(k, 1), *key, round(t, 2)) for key, k in worst.items()]
    return cuts, feet, knees


def check(cast, step=.1, least=1.5, start=0.0, end=None, quick=True):
    """Prints what goes through what (pixels, the worst moment, for how long) and the feet that miss their spot."""
    began = time.time()
    end = end or max(p.length for p in cast())
    times = [start + k * step for k in range(int((end - start) / step) + 1)]
    with ProcessPoolExecutor(WORKERS) as pool:
        known = prepared(cast, pool, quick)
        got = list(pool.map(_look, [(cast, known, times[k::WORKERS], least) for k in range(WORKERS)]))
    cuts, feet, knees = {}, {}, {}
    for c, f, b in got:
        for k, i, leg, t in b:
            knees.setdefault((i + 1, leg), []).append((k, t))
        for k, *key, t in c:
            cuts.setdefault(tuple(key), []).append((k, t))
        for k, i, leg, t in f:
            feet.setdefault((i + 1, leg), []).append((k, t))
    for name, rows in (('CUTS in pixels', cuts), ('FEET OFF in pixels', feet), ('BENT KNEES of standing legs (degrees more than at ease)', knees)):
        print(name if rows else name + ': none')
        for key, v in sorted(rows.items(), key=lambda kv: -max(kv[1])[0]):
            print(f'  {" / ".join(map(str, key))}: {max(v)[0]} at {max(v)[1]} s; {len(v)} of {len(times)} moments, {min(t for _, t in v)} to {max(t for _, t in v)} s')
    print('body lower than at ease by up to', [round(max(r[0] for r in f), 1) for f, _ in known], f'({time.time() - began:.0f} s)')
