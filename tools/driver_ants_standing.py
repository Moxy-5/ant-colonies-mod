"""Driver ants, essential 2 of 10: Standing around (2026-12-22; docs/plans/driver-ants-ten/standing.md).
She walks in, stops, feels about, cleans a feeler, tries it on the ground, stops, and cleans it once more; then she rests.

    python tools/driver_ants_standing.py OUT [check|checkrest [small|medium|soldier]|sheet|black|film|slow|rest|join]      film, slow and rest one at a time, then join; check and checkrest side by side

Pieces that can be used by themselves: Rest(ant).words(t), a resting stand that loops (small, medium, soldier); feel(t); clean(t).
A real ant cleans a feeler with the front leg of the same side: a comb and a spur where shin meets foot shut round it, and it is drawn
through from base to tip, mostly twice (Hackmann and others 2015). The kit's "foot" joint is that very spot, so the comb is where she is held.
"""
import math
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import driver_ants_walk as dw  # noqa: E402
import motion_kit as mk  # noqa: E402

smooth = dw.smooth


def mix(a, b, k):
    if isinstance(a, dict):
        return {n: mix(a.get(n, b.get(n)), b.get(n, a.get(n)), k) for n in {**a, **b}}
    if isinstance(a, (tuple, list)):
        return tuple(mix(x, y, k) for x, y in zip(a, b))
    return a + (b - a) * k


def track(keys, t):
    """keys: (time, value) in order; she eases from each to the next and stands still between two that are the same."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (t0, a), (t1, b) in zip(keys, keys[1:]):
        if t < t1:
            return mix(a, b, smooth((t - t0) / (t1 - t0)))
    return keys[-1][1]


class Stander(da.Ant):
    """The kit's ant, with a feeler's four angles in one word, a belly that breathes, and a front leg that can hold a feeler."""
    BASE = dict(up=0.0, slide=(0.0, 0.0), pitch=0.0, yaw=0.0, roll=0.0, chest=(0, 0, 0), head=(0, 0, 0), waist=(0, 0, 0), belly=(0, 0, 0),
                fl=(-14, 2, -26, 0), fr=(-14, 2, -26, 0), breath=0.0, lift=0.0, comb=0.0, along=0.0)

    def __init__(self, name, **kw):
        super().__init__(name, **kw)
        self.k = dw.Walk(self, lambda t: (0, 0, 0))
        c = max(self.model.by['leg_%s1_foot' % da.SIDE['l']]['cubes'], key=lambda q: q['size'][2])
        mid = [c['origin'][i] + c['size'][i] / 2 for i in range(3)]
        half = da.app(da.rot(c.get('rotation', (0, 0, 0))), (0, 0, -c['size'][2] / 2))
        ahead = sum(h * (m - j) for h, m, j in zip(half, mid, self.pivot[f'leg_{da.SIDE["l"]}1_foot'])) > 0
        self.toe0 = mk.unit(half if ahead else [-h for h in half])    # the way the left front foot points as the model stands

    def feeler(self, p, s, v):
        w = 1 if s == 'l' else -1
        for i in (0, 1):
            p[f'antenna_{da.SIDE[s]}_{i + 1}'] = ((-v[2 * i], -w * v[2 * i + 1], 0), (0, 0, 0), (1, 1, 1))

    def feeler_of(self, p, s):
        w = 1 if s == 'l' else -1
        a, b = (p[f'antenna_{da.SIDE[s]}_{i}'][0] for i in (1, 2))
        return (-a[0], -w * a[1], -b[0], -w * b[1])

    def on_feeler(self, p, along, s='l'):
        """A place on the outer half of a feeler, 0 its bend to 1 its tip, in her own model's units."""
        b = f'antenna_{da.SIDE[s]}_2'
        cs = [[c['origin'][i] + c['size'][i] / 2 for i in range(3)] for c in self.model.by[b]['cubes']]
        pts = [self.pivot[b], *sorted(cs, key=lambda q: math.dist(q, self.pivot[b]))]
        k = min(max(along, 0), .9999) * (len(pts) - 1)
        i = int(k)
        return list(self.model.world(b, tuple(mix(pts[i], pts[i + 1], k - i)), p))

    def floor(self, p, s, much=1.0):
        """Lifts a feeler until no corner of its last piece is under the ground."""
        n = f'antenna_{da.SIDE[s]}_2'
        c = max(self.model.by[n]['cubes'], key=lambda q: math.dist([q['origin'][i] + q['size'][i] / 2 for i in range(3)], self.pivot[n]))
        if not hasattr(self, 'ends'):
            self.ends = {}
        if n not in self.ends:
            o, z = c['origin'], c['size']
            cs = [[o[0] + (k >> 2 & 1) * z[0], o[1] + (k >> 1 & 1) * z[1], o[2] + (k & 1) * z[2]] for k in range(8)]
            if 'rotation' in c:
                cs = [[q + v for q, v in zip(c['pivot'], da.lab.turn(tuple(da.sub(x, c['pivot'])), c['rotation']))] for x in cs]
            self.ends[n] = cs
        v = list(self.feeler_of(p, s))
        low = lambda: min(self.model.world(n, tuple(x), p)[1] for x in self.ends[n]) - .03  # noqa: E731
        for _ in range(6):
            y = low()
            if y >= -.004:
                break
            self.feeler(p, s, (v[0] + .5, v[1], v[2] + 1, v[3]))
            gain = max(.01, low() - y)
            step = min(12, -y / gain)
            v[0] += .5 * step * much
            v[2] += step * much
            self.feeler(p, s, v)
            if much < 1:
                break

    def stand(self, touch=None, feet=None, floor=1.0, **w):
        """The pose of her words; touch: {side: (how much, (left, up, forward))} puts a feeler's tip on a spot, in her own units."""
        w = {**self.BASE, **w}
        feet = dict(feet or {})
        p = self.pose(feet=feet, **{n: w[n] for n in ('up', 'slide', 'pitch', 'yaw', 'roll', 'chest', 'head', 'waist', 'belly')})
        missed = {k: v for k, v in self.missed.items() if not (k == 'l1' and w['lift'] > 0)}
        for s in 'lr':
            v = w['f' + s]
            k, spot = (touch or {}).get(s, (0, None))
            if k > 0:
                self.k._reach(p, s, (spot[0], spot[1], -spot[2]), 0.0)
                v = mix(v, self.feeler_of(p, s), k)
            self.feeler(p, s, v)
            if floor > 0:
                self.floor(p, s, floor)
        r, _, o = p['gaster_back']
        p['gaster_back'] = (r, (0, 0, .2 * w['breath']), o)          # the plates of the belly slide a little out of each other
        self.arm_miss = 0.0
        if w['lift'] > 0:
            self._arm(p, w['lift'], w['comb'], w['along'], feet.get('l1', (0, 0, 0)))
        self.missed = missed
        return p

    POLE, TOE, WAIT = (.95, .55, .1), (-.75, .35, -.55), (5.7, 2.7, -4.9)

    def _arm(self, p, lift, k, along, foot):
        """The left front leg. lift: from its spot on the ground (0) to waiting in the air beside her jaws (1);
        k: from there to holding the feeler in the crook of its foot (1); along: where on the feeler."""
        n = f'leg_{da.SIDE["l"]}1'
        hip0, knee0, foot0 = self.pivot[n], self.knee['l1'], self.tip['l1']
        hip = list(self.model.world('thorax', tuple(hip0), p))
        a0, b0 = da.sub(knee0, hip0), da.sub(foot0, knee0)
        ground = [foot0[0] + foot[0], foot0[1] + foot[1], foot0[2] - foot[2]]
        hold = self.on_feeler(p, along)
        run = mk.unit(da.sub(self.on_feeler(p, min(1, along + .2)), self.on_feeler(p, max(0, along - .2))))
        across = lambda v: mk.unit([a - b * sum(x * y for x, y in zip(v, run)) for a, b in zip(v, run)])  # noqa: E731
        toe = mk.unit(mix(self.TOE, across(self.TOE), smooth(1.05 * k)))                                        # the foot lies square across the feeler
        goal = list(hold)
        for _ in range(3):                                            # the feeler lies in the bend, not in the bone
            knee, _, _ = mk.two_bone(hip, mk.vlen(a0), mk.vlen(b0), goal, self.POLE, reach=.995)
            bend = across([a + b for a, b in zip(mk.unit(da.sub(knee, goal)), toe)])
            room = min(.6, .21 / max(.1, math.sqrt(max(0, 1 - sum(x * y for x, y in zip(bend, toe)) ** 2))))     # beside the bones, not in them
            goal = [h - (room + .7 * math.sin(math.pi * k)) * b for h, b in zip(hold, bend)]     # it goes in through the open side
        over = [ground[0] + .3, 2.3, ground[2] - .2]                  # the way up: outside her head, then in
        q = lift
        wait = [(1 - q) ** 2 * g + 2 * q * (1 - q) * o + q * q * e for g, o, e in zip(ground, over, self.WAIT)]
        goal = mix(wait, goal, k)
        k = lift * (.6 + .4 * k)
        out = mk.unit([goal[0] - hip[0], 0, goal[2] - hip[2]])
        pole = mix((out[0] * .15, 1.0, out[2] * .15), self.POLE, smooth(k * 1.4))
        knee, foot_, miss = mk.two_bone(hip, mk.vlen(a0), mk.vlen(b0), goal, pole, reach=.995)
        self.arm_miss = miss
        n0, n1 = da.cross(a0, b0), da.cross(da.sub(knee, hip), da.sub(foot_, knee))
        r1 = da.mul(da.frame(da.sub(knee, hip), n1), da.tr(da.frame(a0, n0)))
        r2 = da.mul(da.frame(da.sub(foot_, knee), n1), da.tr(da.frame(b0, n0)))
        swing = math.degrees(math.atan2(foot_[0] - hip[0], foot_[2] - hip[2]) - math.atan2(foot0[0] - hip0[0], foot0[2] - hip0[2]))
        flat = da.rot((0, swing, 0))
        way = mk.unit(mix(da.app(flat, self.toe0), toe, smooth(k * 1.2)))
        up = mix((0, 1, 0), mk.unit(da.sub(knee, foot_)), smooth(k * 1.2))
        r3 = da.mul(da.frame(way, up), da.tr(da.frame(self.toe0, (0, 1, 0))))
        rp, one = self._turn('thorax', p), (1, 1, 1)
        p[n] = (da.euler(da.mul(da.tr(rp), r1)), (0, 0, 0), one)
        p[n + '_lower'] = (da.euler(da.mul(da.tr(r1), r2)), (0, 0, 0), one)
        p[n + '_foot'] = (da.euler(da.mul(da.tr(r2), r3)), (0, 0, 0), one)


# --- the key poses, to look at first ----------------------------------------------------------------------------------
KEYS = [
    ('she rests', dict(head=(-7, 3, 0), chest=(-3, 0, 0), fl=(-8, 8, -22, 0), fr=(-20, 2, -26, 0))),
    ('she feels about', dict(up=-.35, chest=(-7, 5, 0), head=(-14, 13, 4), yaw=2, waist=(0, -6, 0), touch={'l': (1, (3.2, .2, 8.7))}, fr=(16, 14, 12, 0))),
    ('a foot hooks the feeler', dict(up=.15, slide=(-.35, -.3), roll=-3, chest=(5, -2, 0), head=(-15, 13, 8), lift=1, comb=1, along=.15, fl=(4, 6, 26, 40), fr=(4, 12, -10, 0))),
    ('and draws it through', dict(up=.25, slide=(-.45, -.5), roll=-4, chest=(8, -4, 0), head=(-12, -5, 6), lift=1, comb=1, along=.95, fl=(-6, 16, 16, 44), fr=(8, 14, -8, 0))),
    ('is it clean? she tries it', dict(up=-.2, slide=(-.4, -.1), roll=-2, chest=(-7, 2, 0), head=(-14, 9, 2), lift=1, touch={'l': (1, (3.4, .2, 7.6))}, fr=(4, 10, -10, 0))),
]


AIM = (.5, 1.6, -2.2)                                # what the cameras look at, from where she stands: her front half


def eyes(at=(0.0, 0.0), near=1.0, aim=AIM):
    """The film's two cameras: before her at an ant's height and a bit, and over her shoulder from above."""
    to = [at[0] + aim[0], aim[1], at[1] + aim[2]]
    return [{'from': [to[0] + 18 * near, to[1] + 14 * near, to[2] - 21 * near], 'to': to, 'fov': 20},
            {'from': [to[0] + 8 * near, to[1] + 28 * near, to[2] - 9 * near], 'to': to, 'fov': 20}]


def keys(out, black=False):
    a = Stander('medium')
    with da.stage([a], [{**c, 'fixed': True} for c in eyes(near=.85)], size=(520, 440), black=black) as s:
        s.sheet([{a.label: a.stand(**w)} for _, w in KEYS], Path(out) / f'keys{"-black" if black else ""}.png', cols=len(KEYS),
                titles=None if black else [n for n, _ in KEYS])


# --- the pieces: each gives (words, touches, feet) at a time of its own -------------------------------------------------
def taps(t, spots, rise=.13):
    """Touches of the ground: (from, to, (left, forward)). Between them the feeler goes where its angles say."""
    assert all(p[1] + 2 * rise <= q[0] + 1e-9 for p, q in zip(spots, spots[1:])), spots
    for a, b, (x, f) in spots:
        if a - rise < t < b + rise:
            return smooth((t - a + rise) / rise) * smooth((b + rise - t) / rise), (x, .2, f)
    return 0, None


def retake(t, at, a, b, took=.42, high=1.05):
    """A foot takes its weight again: up, a feel for the spot, down. Gives (where the foot is, how much of its weight is off)."""
    u = (t - at) / took
    if u <= 0 or u >= 1:
        k = float(u >= 1)
        return (*[p + (q - p) * k for p, q in zip(a, b)][:1], 0.0, a[1] + (b[1] - a[1]) * k), smooth((u + .5) / .5) * smooth((1.6 - u) / .6)
    k = smooth((u - .15) / .6)
    return (a[0] + (b[0] - a[0]) * k, high * math.sin(math.pi * u) ** 1.2, a[1] + (b[1] - a[1]) * k), 1.0


class Rest:
    """A resting stand that loops. One pattern, read faster by the small worker and slower by the soldier."""
    PACE, LONG = {'small': .72, 'medium': 1.0, 'soldier': 1.35}, 12.0
    HEAD = [(0, (-7, 0, 0)), (1.0, (-7, 0, 0)), (1.6, (-10, 8, 2)), (4.6, (-9, 7, 2)), (5.2, (-4, -5, -2)), (8.2, (-6, -7, -2)), (9.0, (-11, -1, 0)), (10.9, (-10, 1, 0)), (12, (-7, 0, 0))]
    CHEST = [(0, (-3, 0, 0)), (1.2, (-3, 0, 0)), (2.0, (-3.6, 1.2, 0)), (4.8, (-3.4, 1, 0)), (5.7, (-2.4, -1.4, 0)), (8.4, (-2.6, -1.4, 0)), (9.6, (-4, 0, 0)), (12, (-3, 0, 0))]
    FL = [(0, (-12, 6, -22, 0)), (.55, (-12, 6, -22, 0)), (.8, (4, 18, -6, 8)), (1.9, (-9, 10, -20, 2)), (2.15, (-15, 0, -24, -2)), (3.4, (-14, 1, -22, 0)), (3.7, (12, 12, 8, 8)), (4.05, (4, 20, 0, 10)),
          (4.5, (9, 10, 4, 6)), (4.75, (-10, 14, -20, 4)), (6.6, (-13, 8, -22, 0)), (6.8, (-8, 2, -14, 0)), (8.0, (-12, 5, -20, 0)), (9.2, (-14, 6, -24, 0)), (9.45, (6, 20, 0, 10)), (10.6, (-9, 10, -18, 2)), (12, (-12, 6, -22, 0))]
    FR = [(0, (-15, 3, -26, 0)), (1.4, (-14, 4, -25, 0)), (1.65, (5, 20, -4, 9)), (2.7, (-11, 11, -20, 2)), (2.9, (-16, 5, -26, 0)), (5.0, (-13, 4, -24, 0)), (5.3, (14, 18, 8, 10)), (5.7, (18, 8, 14, 4)),
          (6.3, (10, 16, 2, 8)), (6.6, (-12, 10, -22, 0)), (8.7, (-15, 4, -25, 0)), (8.95, (4, 6, -4, 2)), (10.0, (-12, 6, -22, 0)), (11.2, (-15, 3, -26, 0)), (12, (-15, 3, -26, 0))]
    TAPS = {'l': [(2.5, 2.75, (2.7, 8.4)), (7.3, 7.5, (2.3, 8.5)), (7.84, 8.1, (3.2, 8.0))], 'r': [(4.0, 4.22, (-2.4, 8.4)), (4.56, 4.8, (-3.1, 7.9)), (9.4, 9.7, (-2.6, 8.4)), (10.4, 10.62, (-3.0, 8.1))]}
    STEPS = {'r2': (3.05, 8.55, (-.35, .55)), 'l3': (5.95, 10.85, (.3, -.5))}        # a step out and later back, (left, forward)
    DEEP = (1.0, .75, 1.1, .85)

    def __init__(self, name='medium'):
        self.pace, self.seconds, self.calm = self.PACE[name], self.PACE[name] * self.LONG, {'small': 1.1, 'medium': 1.0, 'soldier': .5}[name]
        self.wide = 1.6 if name == 'soldier' else 1.0                 # her feelers go round the outside of her long jaws

    def round(self, v):
        return v if self.wide == 1 else (v[0], v[1] + 9, v[2], v[3] + 6)

    def __call__(self, t):
        t = t / self.pace % self.LONG
        u = t / 3
        n, u = int(u), u % 1
        b = self.DEEP[n % 4] * (smooth(u / .4) if u < .4 else 1 - smooth((u - .4) / .55))     # in quicker than out, then nothing
        feet, slide, roll = {}, [0.0, 0.0], 0.0
        for k, (out, back, d) in self.STEPS.items():
            spot, off = retake(t, out, (0, 0), d) if t < (out + back) / 2 else retake(t, back, d, (0, 0))
            side = 1 if k[0] == 'l' else -1
            feet[k] = spot
            slide[0] -= side * .3 * off
            roll -= side * 1.7 * off
        near = lambda v, c: tuple(m + (x - m) * self.calm for x, m in zip(v, c))  # noqa: E731
        w = dict(up=-.05 + .08 * b, slide=tuple(slide), roll=roll, head=near(track(self.HEAD, t), (-7, 0, 0)), chest=near(track(self.CHEST, t), (-3, 0, 0)),
                 waist=(-.5 * b, 0, 0), belly=(3.4 * b, 0, 0), breath=b, fl=self.round(track(self.FL, t)), fr=self.round(track(self.FR, t)))
        return w, {s: taps(t, [(a, z, (x * self.wide, f)) for a, z, (x, f) in self.TAPS[s]], .16) for s in 'lr'}, feet


FEEL = 3.25


def feel(t):
    """The ground to her left, the air to her right, the ground before her; the feelers go first, then the head, then the front half."""
    w = dict(head=track([(0, (-7, 0, 0)), (.42, (-11, 11, 4)), (.86, (-12, 9, 4)), (1.12, (-12, 3, 1)), (1.62, (-1, -3, 1)), (2.35, (1, -1, 2)), (2.92, (-11, 3, 0)), (FEEL, (-11, 4, 0))], t),
             chest=track([(.05, (-3, 0, 0)), (.55, (-5, 8, 0)), (1.0, (-5, 7, 0)), (1.72, (9, -8, 0)), (2.40, (9, -7, 0)), (3.05, (-5, 1, 0)), (FEEL, (-5, 1, 0))], t),
             up=track([(.05, -.05), (.55, -.15), (1.05, -.15), (1.75, .3), (2.40, .3), (3.05, -.1)], t),
             slide=track([(.05, (0, 0)), (.55, (.3, .25)), (1.05, (.25, .25)), (1.75, (.2, .5)), (2.40, (.2, .5)), (3.10, (0, 0))], t),
             waist=track([(.15, (0, 0, 0)), (.75, (3, -5, 0)), (1.15, (3, -4, 0)), (1.95, (-4, 5, 0)), (2.50, (-4, 4, 0)), (3.20, (0, 0, 0))], t),
             belly=track([(.25, (0, 0, 0)), (.85, (2, -4, 0)), (1.25, (2, -4, 0)), (2.35, (4, 4, 0)), (2.60, (4, 4, 0)), (FEEL, (0, 0, 0))], t),
             fl=track([(0, (-12, 6, -22, 0)), (.18, (4, 16, -4, 6)), (.36, (-8, 12, -18, 2)), (.62, (0, 14, -10, 4)), (1.1, (-6, 6, -14, 0)), (1.4, (4, 14, -4, 8)), (1.68, (14, 10, 6, 4)),
                       (1.92, (2, 16, -8, 8)), (2.50, (6, 8, 0, 2)), (2.80, (-8, 6, -18, 0)), (FEEL, (-10, 5, -20, 0))], t),
             fr=track([(0, (-15, 3, -26, 0)), (.3, (6, 10, -6, 4)), (.62, (12, 16, 6, 6)), (.95, (2, 12, -8, 4)), (1.25, (10, 18, 6, 8)), (1.5, (26, 22, 22, 10)), (1.74, (30, 8, 28, 0)), (2.28, (22, 26, 16, 12)),
                       (2.52, (28, 14, 24, 4)), (2.90, (-6, 8, -16, 0)), (FEEL, (-12, 4, -22, 0))], t))
    touch = {'l': taps(t, [(.36, .46, (3.2, 8.7)), (.72, .82, (4.0, 8.1)), (1.08, 1.18, (2.4, 9.0)), (2.86, 2.94, (2.7, 8.8)), (3.2, 3.5, (3.2, 8.5))]),
             'r': taps(t, [(3.0, 3.12, (-2.6, 8.7))])}
    return w, touch, {}


CLEAN, STOPPED = 5.7, (2.72, 3.2)               # the second is when she stands dead still over the feeler's tip


def clean(t):
    """The front foot hooks the feeler, draws it through; she tries it on the ground, stops, and does it once more."""
    turned, off = (-15, 15, 13), (-15, 5, 12)
    w = dict(lift=track([(.2, 0), (.56, 1), (4.78, 1), (5.2, 0)], t),
             comb=track([(.42, 0), (.72, 1), (1.88, 1), (2.16, 0), (3.26, 0), (3.58, 1), (4.66, 1), (4.9, 0)], t),
             along=track([(.84, .12), (1.8, 1), (2.3, 1), (2.6, .12), (3.58, .12), (4.58, 1)], t),
             head=track([(.05, (-11, 4, 0)), (.62, turned), (.84, turned), (1.8, off), (1.9, off), (2.36, (-11, 8, 2)), (3.24, (-11, 8, 2)), (3.52, (-17, 17, 15)), (3.58, (-17, 17, 15)), (4.58, (-16, 4, 13)),
                         (4.7, (-16, 4, 13)), (5.3, (-9, 1, 0)), (CLEAN, (-7, 0, 0))], t),
             chest=track([(.1, (-5, 1, 0)), (.66, (5, -2, 0)), (.9, (5, -2, 0)), (1.85, (8, -4, 0)), (1.95, (8, -4, 0)), (2.42, (-5, 2, 0)), (3.28, (-5, 2, 0)), (3.58, (5, -1, 0)), (3.66, (5, -1, 0)),
                          (4.62, (9, -5, 0)), (4.75, (9, -5, 0)), (5.24, (-5, 0, 0)), (CLEAN, (-3, 0, 0))], t),
             slide=track([(0, (0, 0)), (.32, (-.42, -.2)), (.9, (-.35, -.3)), (1.85, (-.45, -.5)), (1.95, (-.45, -.5)), (2.42, (-.3, .3)), (3.22, (-.3, .3)), (3.6, (-.38, -.3)), (4.65, (-.48, -.55)), (4.8, (-.45, -.5)),
                          (5.25, (-.05, 0)), (CLEAN, (0, 0))], t),
             up=track([(0, -.1), (.32, .05), (.7, .15), (1.85, .25), (1.95, .25), (2.42, -.12), (3.22, -.12), (3.58, .12), (4.65, .27), (4.8, .25), (5.24, -.2), (5.55, -.05)], t),
             roll=track([(0, 0), (.32, -3), (1.85, -4), (1.95, -4), (2.42, -2), (3.22, -2), (3.58, -3), (4.65, -4), (4.8, -4), (5.26, .6), (5.6, 0)], t),
             waist=track([(.2, (0, 0, 0)), (.8, (-6, 1, 0)), (1.9, (-9, 3, 0)), (2.05, (-9, 3, 0)), (2.5, (0, -1, 0)), (3.3, (0, -1, 0)), (3.7, (-6, 1, 0)), (4.7, (-10, 4, 0)), (5.35, (0, 0, 0))], t),
             belly=track([(.3, (0, 0, 0)), (.95, (5, 1, 0)), (2.0, (8, 3, 0)), (2.65, (1, -1, 0)), (3.35, (1, -1, 0)), (3.8, (5, 1, 0)), (4.8, (9, 4, 0)), (5.5, (0, 0, 0))], t),
             fl=track([(0, (-10, 5, -20, 0)), (.5, (6, 14, 26, 42)), (.84, (6, 14, 26, 42)), (1.8, (-14, 22, 4, 46)), (1.86, (-14, 22, 4, 46)), (1.97, (4, 23, 32, 44)),
                       (2.4, (-6, 8, -14, 2)), (3.2, (-6, 8, -14, 2)), (3.4, (6, 14, 28, 44)), (3.58, (6, 14, 28, 44)), (4.58, (-15, 23, 4, 48)), (4.63, (-15, 23, 4, 48)), (4.75, (6, 24, 36, 47)),
                       (5.15, (11, 12, 18, 10)), (CLEAN, (-12, 6, -22, 0))], t),
             fr=track([(0, (-12, 4, -22, 0)), (.35, (6, 12, -8, 0)), (.95, (2, 14, -12, 2)), (1.25, (8, 16, -4, 4)), (1.75, (5, 13, -9, 0)), (2.1, (-4, 8, -16, 0)), (2.4, (4, 12, -8, 2)), (2.72, (3, 11, -9, 2)), (3.12, (3, 11, -9, 2)),
                       (3.5, (8, 14, -5, 2)), (4.0, (3, 11, -11, 0)), (4.35, (9, 16, -3, 4)), (4.9, (0, 9, -12, 0)), (5.2, (-10, 6, -20, 0)), (CLEAN, (-15, 3, -26, 0))], t))
    touch = {'l': taps(t, [(-.1, .1, (3.2, 8.5)), (2.42, 2.52, (3.0, 8.9)), (2.78, 3.2, (2.0, 9.3))]), 'r': (0, None)}
    return w, touch, {}


# --- the film's story --------------------------------------------------------------------------------------------------
STOP, SECONDS = 1.42, 12.0
AT_FEEL, AT_CLEAN = STOP + .1, STOP + .1 + FEEL
AT_REST = AT_CLEAN + CLEAN


class Story:
    def __init__(self):
        self.a = a = Stander('medium')
        pace = lambda t: 1 - smooth((t - STOP + .42) / .42)  # noqa: E731
        head = lambda t: 13 * smooth((STOP - .3 - t) / 1.1)  # noqa: E731     she comes in on a small bend
        path = dw.heading_path(head, dw.Walk.speed(a), pace=pace)
        ox, oz, _ = path(20.0)
        self.path = lambda t: (path(t)[0] - ox, path(t)[1] - oz, path(t)[2])
        self.w = dw.Walk(a, self.path, pace)
        said, inner = {}, a.pose

        def listen(**kw):                         # the walk's own words, to go over from them into ours
            said.clear()
            said.update(kw)
            return inner(**kw)
        self.said, self.listen, self.inner = said, listen, inner
        self.rest = Rest('medium')
        self.stood = self.walking(STOP + .3)[2]    # where her feet came down

    def walking(self, t):
        self.a.pose = self.listen
        p = self.w.pose(t)
        self.a.pose = self.inner
        w = {k: v for k, v in self.said.items() if k != 'feet'}
        return {**Stander.BASE, **w, 'fl': self.a.feeler_of(p, 'l'), 'fr': self.a.feeler_of(p, 'r')}, {}, dict(self.said['feet'])

    def standing(self, t):
        w, touch, feet = self.rest(t - AT_REST + 2.0)
        k = smooth((t - AT_REST + .25) / .5)
        feet = {n: v for n, v in feet.items()} if t > AT_REST else {}
        for start, long, piece in ((AT_FEEL, FEEL, feel), (AT_CLEAN, CLEAN, clean)):
            if start <= t < start + long or (piece is clean and t >= start + long):
                got, tap, _ = piece(min(t, start + long) - start)
                w, touch = {**w, **mix({**{n: w.get(n, Stander.BASE[n]) for n in got}}, got, 1 - k)}, tap if k < .5 else touch
        a, b = (AT_CLEAN + x for x in STOPPED)     # she holds her breath, and lets it go last of all
        w['breath'] = w.get('breath', 0.0) * (1 - smooth((t - a + .4) / .4) * smooth((b + .7 - t) / .5))
        return w, touch, feet

    def pose(self, t):
        a = self.a
        if t < STOP + .3:
            x, z, yaw = self.path(t)
            w0, _, feet = self.walking(t)
            a.at, a.yaw = (x, z), yaw
            k = smooth((t - STOP + .3) / .6)
            if k <= 0:
                return a.stand(feet=feet, floor=0, **w0)
            w1, touch, _ = self.standing(max(t, AT_FEEL))
            return a.stand(feet=feet, floor=k, **mix(w0, w1, k), touch={s: (q[0] * k, q[1]) for s, q in touch.items()})
        a.at, a.yaw = (0.0, 0.0), 0.0
        w, touch, more = self.standing(t)
        feet = {}
        for n, f in self.stood.items():
            feet[n] = tuple(p + q for p, q in zip(f, more.get(n, (0, 0, 0))))
        if t > AT_CLEAN + 3:                      # the foot that cleaned comes down on its own best spot
            feet['l1'] = (0.0, 0.0, 0.0)
        return a.stand(touch, feet, **w)


def scene():
    """For the website: (actors, pose_at(t) -> {label: pose}, seconds)."""
    s = Story()
    return [s.a], lambda t: {s.a.label: s.pose(t)}, SECONDS


def resting(who=('small', 'medium', 'soldier')):
    """The resting stand of all three, side by side; 48 seconds until all begin again together, each loops by itself long before."""
    cast, rests, x = [], [], 0.0
    for n, place in zip(who, ((12.5, -3.0), (4.0, 1.0), (-10.5, 1.0))):
        cast.append(Stander(n, at=place))
        rests.append(Rest(n))

    def pose_at(t):
        out = {}
        for i, (a, r) in enumerate(zip(cast, rests)):
            w, touch, feet = r(t + 1.7 * i)
            out[a.label] = a.stand(touch, feet, **w)
        return out
    return cast, pose_at, 12.0


# --- measuring ---------------------------------------------------------------------------------------------------------
def boxes(a, pose):
    out = {}
    for b, m in zip(a.data()['bones'] if not hasattr(a, 'kept') else a.kept, a.matrices(pose)):
        out[b['name']] = [[[m[0] * c[0] + m[3] * c[1] + m[6] * c[2] + m[9], m[1] * c[0] + m[4] * c[1] + m[7] * c[2] + m[10], m[2] * c[0] + m[5] * c[1] + m[8] * c[2] + m[11]] for c in q['c']]
                          for q in b['cubes']]
    return out


def bite(p, q):
    """How deep two boxes (their corners) are in each other; 0: apart."""
    mid = lambda c: [(x + y) / 2 for x, y in zip(c[0], c[7])]  # noqa: E731
    if math.dist(mid(p), mid(q)) > (math.dist(p[0], p[7]) + math.dist(q[0], q[7])) / 2:
        return 0.0                                    # far apart: no need to look closer
    ax = lambda c: [mk.unit(da.sub(c[i], c[0])) for i in (4, 2, 1)]  # noqa: E731
    A, B = ax(p), ax(q)
    least = 99.0
    for d in A + B + [da.cross(x, y) for x in A for y in B]:
        n = math.sqrt(sum(v * v for v in d))
        if n < 1e-3:
            continue
        u, v = [sum(x * y for x, y in zip(c, d)) / n for c in p], [sum(x * y for x, y in zip(c, d)) / n for c in q]
        least = min(least, max(u) - min(v), max(v) - min(u))
        if least <= 0:
            return 0.0
    return least


def angle(m, n):
    c = sum(m[i][j] * n[i][j] for i in range(3) for j in range(3))
    return math.degrees(math.acos(max(-1, min(1, (c - 1) / 2))))


def check(cast, pose_at, seconds, fps=60, name='film'):
    for a in cast:
        a.kept = a.data()['bones']
    slide, down_min, low, miss, spin, hits, last = {}, 6, (9.0, 0, ''), {}, {}, {}, {}
    for i in range(round(seconds * fps) + 1):
        t = i / fps
        poses = pose_at(t)
        for a in cast:
            p = poses[a.label]
            n_down = 0
            for k in da.LEGS:
                q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)
                is_down = q[1] < (a.tip[k][1] + .012) * a.size
                n_down += is_down
                was = last.get((a.label, k))
                if is_down and was and was[0]:
                    d = math.dist(q, was[1])
                    slide[a.label, k] = (slide.get((a.label, k), (0, 0))[0] + d, max(slide.get((a.label, k), (0, 0))[1], d))
                last[a.label, k] = (is_down, q)
            down_min = min(down_min, n_down)
            for k, v in {**a.missed, 'arm': a.arm_miss}.items():
                if abs(v) > .02:
                    miss[k] = max(abs(v), miss.get(k, 0))
            for b, v in p.items():
                m = da.rot(v[0])
                if (a.label, b) in last:
                    d = angle(m, last[a.label, b])
                    if d > spin.get(b, (0, 0))[0]:
                        spin[b] = (d, t)
                last[a.label, b] = m
            bx = boxes(a, p)
            for b, qs in bx.items():
                for q in qs:
                    y = min(c[1] for c in q)
                    if y < low[0]:
                        low = (y, t, b)
            if i % 3 == 0:
                front = [b for b in bx if b.startswith(('leg_l1', 'leg_r1'))]
                face = [b for b in bx if b == 'head' or b.startswith(('antenna', 'mandible'))]
                for x, y in [(x, y) for x in front for y in face] + [(x, y) for x in face for y in face if x < y and x.startswith('antenna') and y.startswith('mandible')]:
                    d = max((bite(u, v) for u in bx[x] for v in bx[y]), default=0) / a.size
                    if d > .06:
                        h = hits.setdefault((a.label, x, y), [d, t, t, t])
                        if d > h[0]:
                            h[0], h[3] = d, t
                        h[2] = t
    print(f'{name}: fewest feet down {down_min}; a planted foot slides at most {max((v[1] for v in slide.values()), default=0):.4f} a frame, {max((v[0] for v in slide.values()), default=0):.3f} in all;'
          f' lowest point {low[0]:.2f} ({low[2]}, {low[1]:.2f} s); out of reach {miss or "never"}')
    print('  fastest turns, degrees a frame at', fps, {b: (round(v[0], 1), round(v[1], 2)) for b, v in sorted(spin.items(), key=lambda x: -x[1][0])[:8]})
    for k, h in sorted(hits.items(), key=lambda x: -x[1][0]):
        print(f'  in each other: {k[1]} and {k[2]} of {k[0]}, {h[0]:.2f} deep at {h[3]:.2f} s (between {h[1]:.2f} and {h[2]:.2f})')


def camera(s, t):
    """The film's cameras glide in with her, then stand."""
    c = [sum(s.path(t + d)[i] for d in (-.3, -.15, 0, .15, .3)) / 5 for i in (0, 1)]
    return [{**c_, 'fixed': True} for c_ in eyes(c, .84)]


def moments(out, times, name='sheet', black=False, size=(420, 360), cols=6):
    s = Story()
    with da.stage([s.a], camera(s, 5), size=size, black=black) as st:
        poses, pics = [], []
        from PIL import Image, ImageDraw
        im = Image.new('RGB', (size[0] * cols, size[1] * 2 * ((len(times) + cols - 1) // cols)))
        for i, t in enumerate(times):
            p = s.pose(t)
            for c, pic in enumerate(st.pictures({s.a.label: p}, cams=camera(s, t))):
                ImageDraw.Draw(pic).text((6, 4), f'{t:.2f}', fill=(200, 30, 30))
                im.paste(pic, (size[0] * (i % cols), size[1] * (i // cols * 2 + c)))
        im.save(Path(out) / f'{name}.png')


FILMS = Path(__file__).resolve().parent.parent / 'Blockbench/Driver-ant-films/films'
SLOW = (AT_CLEAN + .15, AT_CLEAN + 3.65, 3.0)      # the first cleaning, the try on the ground, and going back to it


def shoot(out, what):
    if what == 'rest':
        cast, pose_at, _ = resting()
        at = [-1.5, 1.6, .5]
        cams = [{'from': [at[0] + 22, at[1] + 24, at[2] - 52], 'to': at, 'fov': 28, 'fixed': True}, {'from': [at[0] + .1, at[1] + 62, at[2] - 6], 'to': at, 'fov': 28, 'fixed': True}]
        with da.stage(cast, cams, size=(600, 500)) as st:
            return st.film(pose_at, 6.0, Path(out) / 'standing-3.mp4', slow=None, fps=30, title='the same rest: small, medium, soldier   real speed')
    s = Story()
    with da.stage([s.a], camera(s, 5), size=(600, 500)) as st:
        def at(t):
            st.cams = camera(s, t)
            return {s.a.label: s.pose(t)}
        if what == 'film':
            return st.film(at, SECONDS, Path(out) / 'standing-1.mp4', slow=None, fps=30, title='Standing around   real speed')
        a, b, k = SLOW
        return st.film(lambda t: at(a + t / k), (b - a) * k, Path(out) / 'standing-2.mp4', slow=None, fps=30, title=f'{k:g} times slower')


def join(out):
    FILMS.mkdir(parents=True, exist_ok=True)
    three = [str(Path(out) / f'standing-{i}.mp4') for i in (1, 2, 3)]
    subprocess.run(['ffmpeg', '-v', 'error', '-y', *[x for f in three for x in ('-i', f)], '-filter_complex', '[0:v][1:v][2:v]concat=n=3:v=1[v]', '-map', '[v]', '-c:v', 'libx264', '-crf', '24',
                    '-preset', 'slow', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(FILMS / 'standing.mp4')], check=True)
    print(FILMS / 'standing.mp4', round((FILMS / 'standing.mp4').stat().st_size / 1e6, 2), 'MB')


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    out = sys.argv[1]
    for x in [y for y in sys.argv[2:] if y not in Rest.PACE] or ['check', 'sheet']:
        if x == 'check':
            check(*scene())
        elif x == 'checkrest':
            for n in [y for y in sys.argv[2:] if y in Rest.PACE] or list(Rest.PACE):
                r = resting((n,))
                check(r[0], r[1], Rest(n).seconds, 30, f'rest of the {n}')
        elif x == 'keys':
            keys(out), keys(out, True)
        elif x in ('sheet', 'black'):
            moments(out, [.3, .9, 1.4, 1.7, 1.95, 2.3, 2.6, 3.2, 3.5, 3.9, 4.4, 4.8, 5.1, 5.3, 5.6, 5.9, 6.2, 6.42, 6.7, 7.0, 7.4, 7.8, 8.1, 8.6, 9.0, 9.2, 9.5, 9.7, 10.2, 11.2], x, x == 'black')
        elif x == 'join':
            join(out)
        else:
            print(shoot(out, x))
