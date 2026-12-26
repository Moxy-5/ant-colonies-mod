"""The films of the driver ants' nest clips (docs/plans/driver-ants-game/clips.md, "Life in the nest"), played from the clip files as the game plays them.

    python tools/driver_ants_nest_films.py clips OUT.mp4        every new clip in turn, normal speed, then slow
    python tools/driver_ants_nest_films.py life OUT.mp4         a little scene in the room
    python tools/driver_ants_nest_films.py sheet PART OUT.png [n [from to]]      one part as a sheet of pictures
"""
import json
import math
import multiprocessing
import random
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ant_clips as dc  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_care as care  # noqa: E402
import driver_ants_digging as dg  # noqa: E402
import driver_ants_feeding as fd  # noqa: E402
import driver_ants_queen as dq  # noqa: E402

nm = dc.nm
B, smooth, ONE, NIL, BLEND = da.PER_BLOCK, dc.smooth, (1, 1, 1), (.001, .001, .001), .15
SIZE = {'grub_mature': .5, 'grub': .56, 'grub_hatchling': .5}
_files = {}


def data(who, name):
    if who not in _files:
        _files[who] = json.loads((dc.ASSETS / f'animations/entity/driver_ant_{who}.animation.json').read_text(encoding='utf-8'))['animations']
    return _files[who][name]


def long(who, name):
    return data(who, name)['animation_length']


def at_queen(back):
    """So many blocks behind the queen's middle in the game: the stage's z."""
    return (back - dc.QUEEN_BACK) * B


class Way:
    """A walk along points [(x, z)], round the corners in an arc, at her own walking speed. (place, yaw, how far) at so many seconds from its beginning."""

    def __init__(self, who, points, speed=1.0):
        d = data(who, 'walk')
        stride = next(float(v.split()[1]) for v in d['timeline'].values() if v.startswith('stride'))
        self.step, self.pace = stride * da.SIZE[who], stride * da.SIZE[who] / d['animation_length'] * speed
        dense = []
        P = [points[0]] + list(points) + [points[-1]]
        for a, b, c, e in zip(P, P[1:], P[2:], P[3:]):
            for i in range(60):
                u = i / 60
                dense.append(tuple(.5 * (2 * b[k] + (c[k] - a[k]) * u + (2 * a[k] - 5 * b[k] + 4 * c[k] - e[k]) * u * u + (3 * b[k] - a[k] - 3 * c[k] + e[k]) * u ** 3) for k in (0, 1)))
        self.p = dense + [points[-1]]
        self.s = [0.0]
        for a, b in zip(self.p, self.p[1:]):
            self.s.append(self.s[-1] + math.dist(a, b))
        self.seconds = self.s[-1] / self.pace

    def spot(self, s):
        s = min(max(s, 0), self.s[-1] - 1e-6)
        i = next(j for j, v in enumerate(self.s) if v > s) - 1
        u = (s - self.s[i]) / max(1e-9, self.s[i + 1] - self.s[i])
        return tuple(a + (b - a) * u for a, b in zip(self.p[i], self.p[i + 1]))

    def __call__(self, t):
        s = t * self.pace
        a, b = self.spot(s - 1.5), self.spot(s + 1.5)
        return self.spot(s), math.degrees(math.atan2(-(b[0] - a[0]), -(b[1] - a[1]))), s / self.step


class Actor:
    """plays: [(from, clip, (x, z), yaw)] or [(from, Way[, clip over the walk])]; over: [(from, to, head clip)]."""

    def __init__(self, who, plays, label=None, over=(), shift=0.0):
        self.who, self.plays, self.over, self.shift = who, plays, over, shift
        self.a = da.Body(who, label=label or who, size=SIZE.get(who))
        self.clips, self.turning = {}, .5

    def clip(self, n):
        if n not in self.clips:
            self.clips[n] = da.lab.Clip(n, data(self.who, n))
        return self.clips[n]

    def one(self, q, t):
        u = max(0.0, t - q[0])
        if isinstance(q[1], Way):
            c = self.clip('walk')
            at, yaw, n = q[1](u)
            p = c.pose((n % 1) * c.length)
            if len(q) > 2:
                h = self.clip(q[2])
                p = {**p, **h.pose(u % h.length)}
        else:
            c = self.clip(q[1])
            at, yaw = q[2], q[3]
            p = c.pose((u + (self.shift if c.loop else 0)) % c.length if c.loop else min(u, c.length))
        for a, b, n in self.over:
            if a <= t < b + BLEND:
                c = self.clip(n)
                h = c.pose((t - a) % c.length if c.loop else min(t - a, c.length))
                k = min(1, (t - a) / BLEND, (b + BLEND - t) / BLEND)
                p = {**p, **{x: v for x, v in dc.between({x: p.get(x, ((0, 0, 0), (0, 0, 0), ONE)) for x in h}, h, k).items()}}
        return p, at, yaw

    def pose(self, t):
        i = max([k for k, q in enumerate(self.plays) if q[0] <= t] or [0])
        p, at, yaw = self.one(self.plays[i], t)
        u = t - self.plays[i][0]
        if i and u < BLEND:
            old, _, _ = self.one(self.plays[i - 1], self.plays[i][0])
            p = dc.between(old, p, u / BLEND)
        if i and u < self.turning:                  # she comes round while she sets off
            _, _, was = self.one(self.plays[i - 1], self.plays[i][0])
            d = (yaw - was + 180) % 360 - 180
            yaw = was + d * smooth(u / self.turning)
        self.a.at, self.a.yaw = at, yaw
        return p


class Thing:
    """A crumb or an egg: it lies, is taken (up), rides in her jaws as it was gripped, and lies again (go)."""

    def __init__(self, label, prop, lies, spans, bone='body', yaw=0.0, floor=None, seen=(0, 999)):
        self.label, self.prop, self.lies, self.spans, self.bone, self.yaw, self.floor, self.seen = label, prop, lies, spans, bone, yaw, floor if floor is not None else lies[1], seen
        self.keep = {}

    def grip(self, actor, t, M, c):
        p = actor.pose(t)
        R, o = fd.basis(actor.a, 'head', p), actor.a.world('head', (0, 0, 0), p)
        return da.mul(da.tr(R), M), da.app(da.tr(R), da.sub(c, o))

    def where(self, t):
        M, c = da.rot((0, self.yaw, 0)), tuple(self.lies)
        for i, (actor, up, go) in enumerate(self.spans):
            if t < up:
                break
            if i not in self.keep:
                self.keep[i] = self.grip(actor, up, M, c)
            Q, L = self.keep[i]
            u = min(t, go)
            p = actor.pose(u)
            R, o = fd.basis(actor.a, 'head', p), actor.a.world('head', (0, 0, 0), p)
            M, c = da.mul(R, Q), [x + y for x, y in zip(o, da.app(R, L))]
            actor.pose(t)
            if t >= go:
                k = min(1, (t - go) / .07)
                c = [c[0], c[1] + (self.floor - c[1]) * k, c[2]]
        return M, c

    def pose(self, t):
        M, c = self.where(t)
        big = ONE if self.seen[0] <= t < self.seen[1] else NIL
        if self.bone == 'load':
            return {'load': (da.euler(M), tuple(c), big)}
        return {'body': (*dq.set_down(self.prop, tuple(c), M)['body'][:2], big)}


def crumb(label, k=1.0, seed=4):
    r, cubes = random.Random(seed), []
    for i in range(11):
        y = 1 - 2 * (i + .5) / 11
        w, g, q = math.sqrt(1 - y * y), i * 2.39996, r.uniform(.7, 1.0) * k
        cubes.append(((.55 * k * w * math.cos(g) - q / 2, .45 * k * y - q / 2, .5 * k * w * math.sin(g) - q / 2), (q, q, q)))
    return dg.Prop(label, {'load': ((0, 0, 0), cubes)}, dg.earth(21, 0, 8), 8, per=.6)


def eye(d, at, near, fov=17):
    return {'from': [at[i] + d[i] * near for i in range(3)], 'to': list(at), 'fov': fov, 'fixed': True}


SIDE, THREE, FRONT, BACK_ = (74, 16, 8), (46, 27, -50), (12, 22, -72), (40, 34, 54)


class Part:
    def __init__(self, title, seconds, cams, actors=(), props=(), slow=2, span=None, size=(560, 440)):
        self.title, self.seconds, self.cams, self.actors, self.props, self.slow, self.span, self.size = title, seconds, cams, list(actors), list(props), slow, span, size

    def acts(self):
        return [a.a for a in self.actors] + [p.prop for p in self.props]

    def pose(self, t):
        out = {p.prop.label: p.pose(t) for p in self.props}
        out.update({a.a.label: a.pose(t) for a in self.actors})
        return out


# --- the parts of nest_clips -------------------------------------------------------------------------------------------------
class Slope:
    """The ground she digs, cut open beside her so that the hole is seen: the block before her feet breaks at tb, and what is loose is raked back."""
    C = B / 4

    def __init__(self, edge, tb, throws, size, seed=3):
        C, r = self.C, random.Random(seed)
        d = C * .62
        bones = {'near': ((0, 0, 0), [((-1.5 * C, 0, -edge), (2 * C, d, 1.6 * C))]), 'far': ((0, 0, 0), [((-1.5 * C, 0, -edge - 1.8 * C), (2 * C, d, .8 * C))]),
                 'beside': ((0, 0, 0), [((-1.5 * C, 0, -edge - C), (C, d, C))]), 'gone': ((0, 0, 0), [((-.5 * C, .02, -edge - C), (C, d - .02, C - .02))])}
        self.tb, self.d, self.bits = tb, d, []
        for i in range(34):
            k = r.uniform(.8, 1.8)
            a = [r.uniform(-.45, .45) * C, r.uniform(.2, .9) * d, -edge - r.uniform(.08, .9) * C]
            b = [a[0] * .9, k / 2 + r.random() ** 2 * 2.2, a[2]]
            th = None
            if i % 3:
                j = i % len(throws)
                side = 1 if j % 2 else -1
                th = (throws[j] + r.uniform(0, .05), [side * r.uniform(2.5, 7.0) * size, d + k / 2, r.uniform(9, 17) * size])
            self.bits.append((k, a, b, th, r.uniform(-60, 60)))
            bones[f'k{i}'] = ((0, 0, 0), [((-k / 2, -k / 2, -k / 2), (k, k, k))])
        self.prop = dg.Prop('slope', bones, dg.earth(5, 6, 16), 16, per=B / 64)

    def pose(self, t):
        out = {'gone': ((0, 0, 0), (0, 0, 0), NIL if t >= self.tb else ONE)}
        for i, (k, a, b, th, turn) in enumerate(self.bits):
            u = t - self.tb
            if u < 0:
                out[f'k{i}'] = ((0, 0, 0), (0, 0, 0), NIL)
                continue
            v = min(1, u / .2)
            pos = [a[0] + (b[0] - a[0]) * v, a[1] + (b[1] - a[1]) * v * v, a[2] + (b[2] - a[2]) * v]
            if th and t > th[0]:
                w = min(1, (t - th[0]) / .3)
                pos = [p + (q - p) * w for p, q in zip(pos, th[1])]
                pos[1] += 6 * w * (1 - w)
            out[f'k{i}'] = ((3 * turn * v, turn, 0), tuple(pos), ONE)
        return out


def part_dig(who='medium'):
    L, k, s = long(who, 'dig_down'), dc.FIT[who][0], da.SIZE[who]
    mark = nm_mark(who, 'dig_down', 'break')
    t0 = .5
    a = Actor(who, [(0, 'idle', (0, 0), 0), (t0, 'dig_down', (0, 0), 0), (t0 + L, 'idle', (0, 0), 0)])
    g = Slope(nm.EDGE * k * s, t0 + mark, [t0 + mark + .06 + .145 * j for j in range(7)], s)
    a.a.lift = g.d
    at = (0, g.d + 1.6, -4)
    return Part(f'digging a slope, {who}', t0 + L + .4, [eye(SIDE, at, .62), eye(THREE, at, .62)], [a], [g])


def nm_mark(who, clip, mark):
    for t, w in data(who, clip).get('timeline', {}).items():
        for v in (w if isinstance(w, list) else [w]):
            if v.startswith(f'mark {mark} '):
                return float(t)
    raise KeyError((who, clip, mark))


def ahead(who, z):
    k, on = dc.FIT[who]
    return -(z * k + on) * da.SIZE[who]


def part_crumb(who='medium'):
    s, k = da.SIZE[who], dc.FIT[who][0]
    t0, L = .4, long(who, 'pick_up')
    w = Way(who, [(0, 0), (0, -30)])
    a = Actor(who, [(0, 'idle', (0, 0), 0), (t0, 'pick_up', (0, 0), 0), (t0 + L, w, 'carry')])
    g = 1.75 if who == 'soldier' else 1.0           # her jaws stand wide in `carry`: only a big piece fills them
    c = Thing('crumb', crumb('crumb', 2.0 * s * k * g), (0, .95 * s * k * g, ahead(who, 9.7 if g == 1 else 10.6)), [(a, t0 + nm_mark(who, 'pick_up', 'up'), 99)], 'load')
    at, n = ((0, 1.8, -5), .55) if who != 'soldier' else ((0, 2.4, -11), .8)
    return Part(f'a crumb of food, {who}: feel, take, lift, and away', 2.6, [eye(SIDE, at, n), eye(THREE, at, n)], [a], [c])


def grubs(place, n=3, seed=2, kind='grub'):
    r, out = random.Random(seed), []
    for i in range(n):
        x, z = place[0] + (i - (n - 1) / 2) * 3.6 + r.uniform(-.3, .3), place[1] + r.uniform(-1.2, .3) - (i % 2) * 1.6
        out.append(Actor(kind, [(0, 'idle', (x, z), r.uniform(60, 120) * (1 if i % 2 else -1))], label=f'{kind}{seed}{i}', shift=r.uniform(0, 3)))
    return out


def part_lay(who='medium'):
    s, k = da.SIZE[who], dc.FIT[who][0]
    w = Way(who, [(0, 18), (0, 0)])
    t0 = w.seconds
    a = Actor(who, [(0, w, 'carry'), (t0, 'lay_down', (0, 0), 0), (t0 + long(who, 'lay_down'), 'idle', (0, 0), 0)])
    go = t0 + nm_mark(who, 'lay_down', 'go')
    c = Thing('crumb', crumb('crumb', 2.0 * s * k), (0, .95 * s * k, ahead(who, 8.7)), [], 'load')
    ride = Thing('ride', crumb('ride', 2.0 * s * k), (0, 0, 0), [], 'load')
    q = Actor(who, [(0, 'lay_down', (0, 0), 0)])
    Q = ride.grip(q, go - t0, da.rot((0, 0, 0)), c.lies)

    def where(t):
        if t >= go:
            k_ = smooth((t - go - .38) / .2)         # pushed a little nearer with shut jaws
            return da.rot((0, 0, 0)), (0, c.lies[1], c.lies[2] - .5 * k_)
        p = a.pose(t)
        R, o = fd.basis(a.a, 'head', p), a.a.world('head', (0, 0, 0), p)
        return da.mul(R, Q[0]), [x + y for x, y in zip(o, da.app(R, Q[1]))]
    c.where = where
    at = (0, 1.6, -5)
    return Part(f'back home: the crumb is laid by the grubs, {who}', t0 + long(who, 'lay_down') + .5, [eye(SIDE, at, .58), eye(THREE, at, .62)], [a, *grubs((0, ahead(who, 11.4) - 1.2), 3, 2, 'grub_hatchling' if who == 'small' else 'grub')], [c], span=(t0 - .1, t0 + long(who, 'lay_down')))


APART = 6.8                                        # their middle lines, when two pass


def part_pass():
    m, s = da.SIZE['medium'], da.SIZE['small']
    t0 = 1.0                                        # both begin the touch
    wm, ws = Way('medium', [(0, 60), (0, -60)]), Way('small', [(APART, -60), (APART, 60)])
    meet = t0 + .37
    zm, zs = 60 - wm.pace * meet, -60 + ws.pace * meet
    wm, ws = Way('medium', [(0, 60 - zm), (0, -90)]), Way('small', [(APART, -60 - 7.8 - zs), (APART, 90)])
    a = Actor('medium', [(0, wm, 'carry')], over=[(t0, t0 + .95, 'pass_loaded')])
    b = Actor('small', [(0, ws)], over=[(t0, t0 + 1.4, 'pass_smell')])
    k = dc.FIT['medium'][0]
    c = Thing('crumb', crumb('crumb', 2.0 * m * k), (0, 0, 0), [], 'load')
    q = Actor('medium', [(0, 'pick_up', (0, 0), 0)])
    Q = c.grip(q, .62, da.rot((0, 0, 0)), (0, .95 * m, ahead('medium', 9.7)))

    def where(t):
        p = a.pose(t)
        R, o = fd.basis(a.a, 'head', p), a.a.world('head', (0, 0, 0), p)
        return da.mul(R, Q[0]), [x + y for x, y in zip(o, da.app(R, Q[1]))]
    c.where = where
    at = (2.7, 1.8, -5)
    return Part('she carries, the other is empty: a touch in passing, and she looks after the food', 2.5, [eye((60, 42, -20), at, .62), eye((-46, 27, 50), at, .62)], [a, b], [c])


def queen(plays=None):
    return Actor('queen', plays or [(0, 'idle', (0, 0), 0)])


def beside(who, back, side, off=0.0):
    """The place and turn of one pressed to the queen's side; side: 1 her left (the stage's +x), -1 her right."""
    x = nm.FOOT_OF_HER * B + nm.NEAR[who] * dc.FIT[who][0] * da.SIZE[who] + off
    return (side * x, at_queen(back)), 90 * side


def presser(who, back, side, order, label, start=0.0, shift=0.0):
    """One at the queen's side: `press` with the others between. order: [(seconds of press before it, clip)]."""
    at, yaw = beside(who, back, side)
    plays, t = [(0, 'press', at, yaw)], start
    for wait, n in order:
        t += wait
        plays.append((t, n, at, yaw))
        t += long(who, n)
        plays.append((t, 'press', at, yaw))
    return Actor(who, plays, label=label, shift=shift)


def part_press(clip, who, title, wait=.6):
    a = presser(who, .52, 1, [(wait, clip)] if clip != 'press' else [], 'she')
    more = [presser('small' if who == 'medium' else 'medium', .74, 1, [], 'other', shift=2.1)]
    at = (a.plays[0][2][0] - 2.5, 2.4, a.plays[0][2][1])
    sec = wait + long(who, clip) + .4 if clip != 'press' else long(who, 'press')
    return Part(title, sec, [eye((50, 50, 12), at, .5), eye((44, 34, -50), at, .52)], [queen(), a, *more])


def part_touched():
    t0 = .8
    q = queen([(0, 'idle', (0, 0), 0), (t0, 'touched_l', (0, 0), 0), (t0 + long('queen', 'touched_l'), 'idle', (0, 0), 0)])
    m = Actor('small', [(0, 'idle', (8.3, -35.5), 90), (t0 - .38, 'wake_other', (8.3, -35.5), 90)], label='toucher')
    at = (2, 4, -28)
    return Part('the queen, touched: a feeler, then slowly the heavy head', t0 + 3.6, [eye(FRONT, at, .95), eye((46, 34, -46), at, 1.0)], [q, m])


def part_groom(who='medium'):
    x = (1.0 + 8.55 * dc.FIT[who][0] * da.SIZE[who])
    a = Actor('medium', [(0, 'idle', (0, 0), 0), (.5, 'groomed', (0, 0), 0), (5.75, 'idle', (0, 0), 0)], label='still')
    b = Actor(who, [(0, 'idle', (x, -2.3), 90), (.75, 'groom_sister', (x, -2.3), 90), (5.55, 'idle', (x, -2.3), 90)], label='cleaner')
    at = (2.5, 1.7, -2.5)
    return Part('one cleans her sister, who keeps quite still', 6.1, [eye(FRONT, at, .5), eye(THREE, at, .52)], [a, b])


def sleeper_side(waker, sleeper):
    half = {'small': 1.04 * .45, 'medium': 2.24 * .62, 'soldier': 2.77}[sleeper]
    return half + (9.1 if (waker, sleeper) == ('medium', 'small') else 9.75) * dc.FIT[waker][0] * da.SIZE[waker], {'small': -1.8, 'medium': -2.4, 'soldier': -4.4}[sleeper]


def part_doze(who='medium', waker='small'):
    x, z = sleeper_side(waker, who)
    t1 = 2.35 + 1.6
    t2 = t1 + nm_mark(waker, 'wake_other', 'touch')
    a = Actor(who, [(0, 'doze_down', (0, 0), 0), (2.35, 'doze', (0, 0), 0), (t2, 'wake_up', (0, 0), 0), (t2 + 2.65, 'idle', (0, 0), 0)], label='sleeper')
    r = 26
    w = Way(waker, [(x + r, z + 4), (x + 8, z + .5), (x, z)])
    b = Actor(waker, [(t1 - w.seconds, w), (t1, 'wake_other', (x, z), 90), (t1 + 2.95, 'idle', (x, z), 90)], label='waker')
    at = (3, 1.7, -2.5)
    return Part('down for a nap, asleep, and woken by a push', t2 + 3.0, [eye(FRONT, at, .56), eye(THREE, at, .6)], [a, b])


def part_notice():
    a = Actor('soldier', [(0, 'idle', (0, 0), 0), (.5, 'notice_l', (0, 0), 0), (3.35, 'idle', (0, 0), 0)])
    at = (0, 2.6, -4)
    return Part('the soldier at rest: only her head turns', 3.8, [eye(FRONT, at, .8), eye(THREE, at, .85)], [a])


def part_feed(who='small'):
    ahead_, _, turn = care.GRUB[who]
    a = Actor(who, [(0, 'idle', (0, 0), 0), (.5, 'feed_mouth', (0, 0), 0), (4.3, 'idle', (0, 0), 0)])
    b = Actor('grub', [(0, 'idle', (0, -ahead_ * B), turn), (.5, 'feed_mouth_grub', (0, -ahead_ * B), turn), (4.3, 'idle', (0, -ahead_ * B), turn)])
    at = (0, 1.2, -4)
    return Part('a grub is fed, mouth to mouth', 4.8, [eye(SIDE, at, .44), eye((-46, 27, -50), at, .46)], [a, b])


def egg_way(a, who, up, go, t0, lies):
    """An egg turned over: it lies, is held from up to go, and lies as it was put down."""
    return Thing('egg', da.Body('egg', size=care.EGG), lies, [(a, t0 + up, t0 + go)])


def part_egg(who='small'):
    a = Actor(who, [(0, 'idle', (0, 0), 0), (.5, 'egg_turn', (0, 0), 0), (4.0, 'idle', (0, 0), 0)])
    take = dc.MAKERS[who, 'egg_turn'](who)
    x, y, z = (v * da.SIZE[who] for v in take.worker.lies)
    e = egg_way(a, who, nm_mark(who, 'egg_turn', 'up'), nm_mark(who, 'egg_turn', 'go'), .5, (x, y, -z))
    at = (0, 1.2, -3.5)
    return Part('she turns an egg over, and looks a second time', 4.4, [eye(SIDE, at, .4), eye(THREE, at, .42)], [a], [e])


def part_egg_carry(who='small'):
    w = Way(who, [(0, 14), (0, -40)])
    a = Actor(who, [(0, w, 'egg_carry')])
    x, y, z = care.CARRY[who]
    e = Thing('egg', da.Body('egg', size=care.EGG), (0, 0, 0), [])

    def where(t):
        p = a.pose(t)
        return fd.basis(a.a, 'head', p), a.a.world('head', (x, y, z - care.HELD[who]), p)
    e.where = where
    at = (0, 1.4, -4)
    return Part('an egg is carried, high and close', 2.6, [eye(SIDE, at, .5), eye(THREE, at, .5)], [a], [e])


PARTS = {
    'dig_medium': part_dig, 'dig_small': lambda: part_dig('small'), 'crumb': part_crumb, 'crumb_soldier': lambda: part_crumb('soldier'), 'lay': part_lay, 'pass': part_pass,
    'press': lambda: part_press('press', 'medium', 'pressed to the queen: quite still, and she leans in'), 'press_feel': lambda: part_press('press_feel', 'small', 'a feeler on her: is it you?'),
    'press_clean': lambda: part_press('press_clean', 'medium', 'she cleans the queen'), 'press_foot': lambda: part_press('press_foot', 'medium', 'no room: a foot on the queen, it slips, it holds'),
    'feed': part_feed, 'egg': part_egg, 'egg_carry': part_egg_carry, 'touched': part_touched, 'groom': part_groom, 'doze': part_doze, 'notice': part_notice}


def shoot(job):
    name, out = job
    p = PARTS[name]() if name in PARTS else LIFE[name]()
    for left in (2, 1, 0):                          # on a busy machine the browser sometimes does not start in time
        try:
            with da.stage(p.acts(), cams=p.cams, size=p.size) as s:
                s.film(p.pose, p.seconds, out, slow=p.slow, fps=30, title=p.title, slow_span=p.span)
            return name
        except (subprocess.TimeoutExpired, OSError):
            if not left:
                raise


class Late(list):
    """The moments of a sheet, each posed only when it is drawn: an actor stands where its last pose put it."""

    def __init__(self, pose, ts):
        super().__init__(ts)
        self.f = pose

    def __iter__(self):
        return (self.f(t) for t in list.__iter__(self))


def sheet(name, out, n=12, a=None, b=None):
    p = PARTS[name]() if name in PARTS else LIFE[name]()
    a, b = a or 0.0, b or p.seconds
    ts = [a + (b - a) * i / (n - 1) for i in range(n)]
    with da.stage(p.acts(), cams=p.cams, size=(400, 300) if len(p.cams) > 1 else (640, 400)) as s:
        s.sheet(Late(p.pose, ts), out, cols=min(6 if len(p.cams) > 1 else 3, n), titles=[f'{name} {t:.2f}' for t in ts])


def film(names, out, at_once=3):
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as d:
        with multiprocessing.Pool(at_once) as pool:
            for n in pool.imap_unordered(shoot, [(n, f'{d}/{n}.mp4') for n in names]):
                print(n, flush=True)
        Path(d, 'list.txt').write_text(''.join(f"file '{n}.mp4'\n" for n in names))
        Path(out).parent.mkdir(parents=True, exist_ok=True)
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', f'{d}/list.txt', '-c:v', 'libx264', '-crf', '21', '-preset', 'medium', '-pix_fmt', 'yuv420p', '-r', '30', '-movflags', '+faststart', str(out)], check=True)
    print(out)


# --- the scene in the room ---------------------------------------------------------------------------------------------------------
def ride(actor, k, up, go=None, rest=None, label='food'):
    """A crumb in her jaws until `go`, then where it lies: rest."""
    c = Thing(label, crumb(label, 2.0 * da.SIZE[actor.who] * k), (0, 0, 0), [], 'load')
    q = Actor(actor.who, [(0, 'pick_up', (0, 0), 0)])
    Q = c.grip(q, nm_mark(actor.who, 'pick_up', 'up') + .02, da.rot((0, 0, 0)), (0, .95 * da.SIZE[actor.who] * k, ahead(actor.who, 9.7)))

    def held(t):
        p = actor.pose(t)
        R, o = fd.basis(actor.a, 'head', p), actor.a.world('head', (0, 0, 0), p)
        return da.mul(R, Q[0]), [x + y for x, y in zip(o, da.app(R, Q[1]))]

    def where(t):
        if go is None or t < go:
            return held(t)
        M, m = held(go)
        actor.pose(t)
        return M, [m[0], m[1] + (.95 * da.SIZE[actor.who] * k - m[1]) * min(1, (t - go) / .08), m[2]]
    c.where = where
    return c


def room():
    """Everybody in the room, from 0 to 27 s."""
    q = queen([(0, 'idle', (0, 0), 0), (20.6, 'touched_l', (0, 0), 0), (24.0, 'idle', (0, 0), 0)])
    P = lambda *a, **kw: presser(*a, **kw)  # noqa: E731
    court = [P('small', .30, 1, [(1.0, 'press_feel'), (9, 'press_foot'), (4.4, 'press_feel')], 'c1', shift=.4), P('medium', .42, 1, [(2.2, 'press_clean'), (12.2, 'press_clean')], 'c2', shift=2.0),
             P('medium', .57, 1, [(.4, 'press_foot'), (13.6, 'press_foot'), (.7, 'press_feel')], 'c3', shift=3.3), P('small', .70, 1, [(3.6, 'press_feel'), (10.5, 'press_clean')], 'c4', shift=1.2),
             P('small', .34, -1, [(.8, 'press_clean')], 'c5', shift=4.4), P('medium', .47, -1, [(3.0, 'press_feel')], 'c6', shift=1.7), P('small', .60, -1, [(1.8, 'press_foot')], 'c7', shift=.9)]
    # the one who sleeps, and the carrier who walks into her
    zc, sx = 10.0, 46.0
    bump = 9.6
    stop = sx + 1.4 + 7.9
    sleeper = Actor('medium', [(0, 'doze', (sx, zc + 2.4), 0), (bump, 'wake_up', (sx, zc + 2.4), 0), (bump + 2.65, 'groom_antenna_l', (sx, zc + 2.4), 0)], label='sleeper')
    far_ = 122                                      # she is on her way from the first picture on
    way = Way('medium', [(stop + far_, zc), (stop + 30, zc), (stop, zc)])
    start = bump - way.seconds
    on = bump + 1.75
    home = Way('medium', [(stop, zc), (stop - 1.2, zc - 1.2), (stop - 2.4, zc - 4), (stop - 4, zc - 9), (stop - 9, zc - 20), (stop - 14.5, zc - 34)])
    end, yaw, _ = home(home.seconds)
    lay = on + home.seconds
    touch = start + (far_ - 34) / way.pace                # where they pass
    carrier = Actor('medium', [(start, way, 'carry'), (bump, 'idle', (stop, zc), 90), (on, home, 'carry'), (lay, 'lay_down', end, yaw), (lay + 2.35, 'idle', end, yaw)],
                    label='carrier', over=[(touch - .37, touch + .58, 'pass_loaded'), (bump, on - BLEND, 'carry')])
    carrier.turning = 1.0
    k = dc.FIT['medium'][0]
    food = ride(carrier, k, None, lay + nm_mark('medium', 'lay_down', 'go'))
    pace = Way('small', [(0, 0), (0, -9)]).pace
    x0 = stop + 34 - 7.8 - pace * (touch - 2.0)
    sister = Actor('small', [(2.0, Way('small', [(x0, zc - APART), (x0 + 60, zc - APART), (x0 + 130, zc - 9)]))], label='sister', over=[(touch - .37, touch + 1.03, 'pass_smell')])
    # the brood before her, and a nurse at it
    f = (-math.sin(math.radians(yaw)), -math.cos(math.radians(yaw)))
    far = -ahead('medium', 11.4) + 1.9
    heart = (end[0] + f[0] * far, end[1] + f[1] * far)
    brood = [Actor('grub', [(0, 'idle', (heart[0] + x, heart[1] + z), y)], label=f'g{i}', shift=i * .7) for i, (x, z, y) in enumerate(((2.2, .4, 80), (-3.0, -1.4, 250), (3.8, -4.4, 40), (-7.0, -5.4, 300)))]
    brood += [Actor('grub_hatchling', [(0, 'idle', (heart[0] + x, heart[1] + z), y)], label=f'h{i}', shift=i * .9) for i, (x, z, y) in enumerate(((6.4, .8, 10), (-1.0, -5.0, 120), (7.4, -2.4, 200)))]
    d, _, turn = care.GRUB['small']
    n0, ny = (heart[0] - 14.5, heart[1] + 1.0), -90 + 20
    g = (n0[0] - math.sin(math.radians(ny)) * d * B, n0[1] - math.cos(math.radians(ny)) * d * B)
    nurse = Actor('small', [(0, 'idle', n0, ny), (3.2, 'feed_mouth', n0, ny), (7.0, 'idle', n0, ny), (lay - .8, 'feed_mouth', n0, ny), (lay + 3.0, 'idle', n0, ny)], label='nurse')
    fed = Actor('grub', [(0, 'idle', g, ny + turn), (3.2, 'feed_mouth_grub', g, ny + turn), (7.0, 'idle', g, ny + turn), (lay - .8, 'feed_mouth_grub', g, ny + turn), (lay + 3.0, 'idle', g, ny + turn)], label='fed')
    # two who clean each other, and a soldier at rest, who looks when the carrier comes by
    gx, gz = 74.0, -26.0
    gx2 = gx + 1.0 + 8.55 * dc.FIT['small'][0] * da.SIZE['small']
    pair = [Actor('medium', [(0, 'idle', (gx, gz), 0), (1.0, 'groomed', (gx, gz), 0), (6.25, 'idle', (gx, gz), 0), (12.0, 'groomed', (gx, gz), 0), (17.25, 'idle', (gx, gz), 0)], label='still'),
            Actor('small', [(0, 'idle', (gx2, gz - 2.3), 90), (1.25, 'groom_sister', (gx2, gz - 2.3), 90), (6.05, 'idle', (gx2, gz - 2.3), 90), (12.25, 'groom_sister', (gx2, gz - 2.3), 90), (17.05, 'idle', (gx2, gz - 2.3), 90)], label='cleaner')]
    st = touch + .9
    soldier = Actor('soldier', [(0, 'idle', (76, 30), 40), (st, 'notice_r', (76, 30), 40), (st + 2.85, 'idle', (76, 30), 40)], label='guard')
    # and one who comes to the queen's head and touches her
    come = Way('small', [(27, -12), (17.5, -26), (15, -35), (8.3, -35.5)])
    asks = Actor('small', [(0, 'idle', (27, -12), 34), (20.22 - come.seconds, come), (20.22, 'wake_other', (8.3, -35.5), 90), (23.17, 'idle', (8.3, -35.5), 90)], label='asks')
    return dict(actors=[q, *court, asks, sleeper, carrier, sister, *brood, nurse, fed, *pair, soldier], props=[food], heart=heart, stop=(stop, zc), bump=bump, lay=lay, end=end, touch=touch)


def shot(title, a, b, view):
    def make():
        r = room()
        d, at, near = view(r)
        p = Part(title, b - a, [eye(d, at, near)], r['actors'], r['props'], slow=None, size=(1120, 560))
        pose = p.pose
        p.pose = lambda t: pose(a + t)
        return p
    return make


LIFE = {
    'l1': shot('the room by day: the queen and those who press round her', 0, 5.2, lambda r: ((48, 34, -56), (27, 3, 2), 3.7)),
    'l2': shot('one comes home with food', 5.2, 9.0, lambda r: ((10, 40, -66), (r['stop'][0] + 18, 2, r['stop'][1] + 1.5), 1.7)),
    'l3': shot('... and somebody was asleep there', 9.0, 13.4, lambda r: ((34, 30, -62), (r['stop'][0] - 4, 2, r['stop'][1] - 2), .95)),
    'l4': shot('the crumb is for the grubs', 13.4, 18.4, lambda r: ((62, 36, -30), (r['heart'][0] - 2, 1.5, r['heart'][1] + 3), 1.05)),
    'l5': shot('the queen is cleaned, and touched', 18.4, 25.0, lambda r: ((44, 34, -56), (8, 4, -20), 1.3))}

if __name__ == '__main__':
    if sys.argv[1] == 'sheet':
        sheet(sys.argv[2], sys.argv[3], *(int(v) if i == 0 else float(v) for i, v in enumerate(sys.argv[4:])))
    elif sys.argv[1] == 'clips':
        film(list(PARTS), sys.argv[2])
    else:
        film(list(LIFE), sys.argv[2])
