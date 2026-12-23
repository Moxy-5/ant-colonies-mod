"""Those who fight the armored cricket: one kind of actor for all of them (Fighter), told what she does as lists of moments. She runs and steps as the ants of
cricket_caught.py do (Raider: her feet stand where they are put, Biter: her jaws are exactly where they hold); new are the game's own clips laid over her (wiping
her feelers), blood that sticks to her, and feet set down on a thing that moves (Climb)."""
import json
import math

import _armored as ar
import coat_film as cf
import cricket_caught as cc
import driver_ants as da
import driver_ants_guard as gd
import driver_ants_walks as ws

cc.SECONDS = 26.0                                   # how long a Raider's score is worked out for (its own scene is 6 s long)
LOC, AT, towards = cc.LOC, cc.AT, cc.towards
ease, track, pulse, mix = gd.ease, gd.track, cc.pulse, gd.mix
_clips = {}


def clip(kind, name, t):
    """A pose of the game's own clip."""
    if (kind, name) not in _clips:
        c = json.loads((cf.ASSETS / f'animations/entity/driver_ant_{kind}.animation.json').read_text(encoding='utf-8'))['animations'][name]
        _clips[kind, name] = cf.lab.Clip(name, c), c['animation_length']
    c, long = _clips[kind, name]
    return c.pose(min(t, long))


def looks(a, b):
    """The heading of one at a who looks at b, both (left, ahead) in the cricket's terms."""
    p, q = LOC(*a), LOC(*b)
    return towards((q[0] - p[0], q[1] - p[1]))


def over(p, q, k, bones=None):
    """Pose p on the way to pose q; bones: only these (words their names begin with)."""
    out = dict(p)
    for b in {*p, *q}:
        if bones and not b.startswith(bones):
            continue
        a, c = (v.get(b, ((0, 0, 0), (0, 0, 0), ar.ONE)) for v in (p, q))
        out[b] = (tuple(u + ((v - u + 180) % 360 - 180) * k for u, v in zip(a[0], c[0])), mix(a[1], c[1], k), ar.ONE)
    return out


class Fighter:
    """go: [(from, to, [(left, ahead), ...], heading)] and [(from, to, (left, ahead), strides)] mixed (a step's place is one pair): runs and steps, in time's order.
    from None: she has been running. holds: [(from, to, where(t) -> stage point)]. words: {word of Ant.pose: keys}, on top of what the walk does.
    fee: [(from, to, (left, right))], each (up, outwards, and the same for the outer half). clips: [(from, name, begin, end, quickness[, bones])]."""
    side = 0

    def __init__(self, kind, label, go, holds=(), words=None, fee=(), clips=(), touch=(), start=None, tugs=()):
        runs = [(a, b, [LOC(*q) for q in p], h) for a, b, p, h in go if isinstance(p, list)]
        steps = [(a, b, LOC(*p), n) for a, b, p, n in go if not isinstance(p, list)] or ([] if runs else [(25.0, 25.3, LOC(*start[:2]), .5)])     # (who only stands steps when all is over)
        self.kind, self.label, self.size = kind, label, da.SIZE[kind]
        self.m = cc.Raider(kind, label, runs, steps, (*LOC(*start[:2]), start[2]) if start else None)
        self.a = self.m.a
        h = self.m.L['head']                        # her heading never jumps by a whole turn (she would look round for it)
        for i in range(1, len(h)):
            h[i] += 360 * round((h[i - 1] - h[i]) / 360)
        self.holds, self.words, self.fee, self.clips, self.touch, self.tugs = holds, words or {}, fee, clips, touch, tugs

    def held(self, t):
        """(how firmly, the hold that counts now)."""
        for h in self.holds:
            if h[0] - .55 < t < h[1] + .25:
                return ease(t, h[0] - .09, h[0]) * (1 - ease(t, h[1], h[1] + .04)), h
        return 0.0, None

    def pose(self, t):
        a, kind = self.a, self.kind
        a.lift, a.feet_more, a.pushed = 0.0, {}, cc.ZERO
        more = {'jaws': 0.0}
        k, h = self.held(t)
        for w, keys in self.words.items():
            more[w] = track(t, keys)
        if h:
            b, e = h[:2]
            gone = 1 - ease(t, e, e + .12)
            on = ease(t, b - .09, b) * gone
            shut = {'small': -6, 'medium': -12, 'soldier': 6}[kind]
            jaws = track(t, [(b - .42, 0), (b - .2, 30), (b - .05, 32), (b, shut)]) * gone + 26 * pulse(t, e, .05, .3)
            pull = sum(pulse(t, s - .14, .14, .2) for s in self.tugs if s > b + .05) * on
            shake = on * math.sin(2 * math.pi * 5.3 * t + len(self.label))
            add = dict(jaws=jaws, head=({'small': -9, 'medium': -15}.get(kind, 0) * on - 2 * pull, 2.2 * shake, 1.5 * shake), chest=(2 * on + 3 * pull, 0, 0), pitch=on * (-3 + 2 * pull),
                       waist=(-5 * on - 6 * pull, 0, 0), belly=(9 * on + 11 * pull, 3 * shake, 0), roll=1.2 * shake)
            for w, v in add.items():
                o = more.get(w, cc.ZERO if isinstance(v, tuple) else 0.0)
                more[w] = tuple(p + q for p, q in zip(o, v)) if isinstance(v, tuple) else o + v
        a.more, a.hold = more, k
        a.goal = h[2](t) if k else None
        self.m.tapping, self.m.lead = {}, 0.0
        p = ws.Mover.pose(self.m, t)
        if h:
            fe = (30, 26, 14, 20) if kind == 'small' else (24, 30, 6, 24)
            q = 4 * math.sin(8.7 * t + h[0])
            cc.angles(p, ((fe[0] + q, *fe[1:]), (fe[0] - q, *fe[1:])), ease(t, h[0] - .06, h[0] + .1) * (1 - ease(t, h[1] + .02, h[1] + .22)))
        for t0, t1, turns in self.fee:
            s = min(.14, (t1 - t0) / 2)
            v = ease(t, t0, t0 + s) * (1 - ease(t, t1 - s, t1))
            if v:
                q = 2.5 * math.sin(3.1 * t + t0)
                cc.angles(p, tuple((x[0] + q * w, *x[1:]) for x, w in zip(turns, (1, -1))), v)
        for at, long, s, where in self.touch:       # a feeler's tip laid on something
            v = ease(t, at - .10, at) * (1 - ease(t, at + long, at + long + .10))
            if v:
                free = {b: p[b] for b in p if b.startswith('antenna')}
                self.m._reach(p, s, self.own(where(t)), 0)
                for b in free:
                    p[b] = (mix(free[b][0], p[b][0], v), *p[b][1:])
        for t0, name, c0, c1, quick, *bones in self.clips:
            t1 = t0 + (c1 - c0) / quick
            s = .22
            v = ease(t, t0, t0 + s) * (1 - ease(t, t1 - s, t1))
            if v:
                p = over(p, clip(kind, name, c0 + (min(max(t, t0), t1) - t0) * quick), v, bones[0] if bones else None)
        return p

    def own(self, q):
        a = self.a
        return da.app(da.tr(da.rot((0, a.yaw, 0))), [(q[0] - a.at[0]) / a.size, (q[1] - a.lift) / a.size, (q[2] - a.at[1]) / a.size])


class Climb:
    """Her feet on something else than the ground, from `t0` on. spots: {leg: [(lifted, down, where(t) -> stage point of her sole)]}; words(t): all of Ant.pose's words, up too;
    path(t) -> (x, z, heading). Where a foot was at t0 it stays until it is lifted the first time."""

    def __init__(self, who, t0, path, words, spots, high=1.5):
        self.who, self.t0, self.path, self.words, self.spots, self.high = who, t0, path, words, spots, high
        a = who.a
        p = who.pose(t0)
        self.first = {k: a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p) for k in da.LEGS}
        self.p0 = p

    def foot(self, k, t):
        q = self.first[k]
        for up, down, where in self.spots.get(k, ()):
            if t < up:
                break
            to = where(t)
            to = (to[0], to[1] + self.who.a.tip[k][1] * self.who.size, to[2])
            v = min(1.0, (t - up) / (down - up))
            s = ws.smooth(v)
            q = mix(q, to, s)
            q = (q[0], q[1] + self.high * math.sin(math.pi * v) ** 1.2, q[2])
        return q

    def pose(self, t, hold=0.0, goal=None):
        a = self.who.a
        x, z, a.yaw = self.path(t)
        a.at, a.lift = (x, z), 0.0
        feet = {}
        for k in da.LEGS:
            q = self.who.own(self.foot(k, t))
            r = a.tip[k]
            feet[k] = (q[0] - r[0], q[1] - r[1], r[2] - q[2])
        a.more, a.feet_more, a.hold, a.goal = {}, {}, hold, goal
        w = dict(self.words(t), feet=feet)
        fe = w.pop('fe')
        p = a.pose(**w)
        self.missed = dict(a.missed)
        cc.angles(p, fe, 1.0)
        k = ease(t, self.t0, self.t0 + .25)
        return over(self.p0, p, k) if k < 1 else p


# --- the blood ----------------------------------------------------------------------------------------------------------
class Spray:
    """Drops that fly from a place to a place, and what becomes of them: on the ground they lie as a flat speck, on an ant they stick (bone, point) until `gone`."""

    def __init__(self):
        self.drops, self.left = [], {}

    def lie(self, at, size):
        """One that lies on the ground from the beginning, at the stage point `at`."""
        self.add(-9.0, at, at, .1, 0, size)

    def falls(self, at):
        """The drop added last does not vanish when it is wiped off: it falls from the stage point `at` (where she had it at `gone`) and stays lying there."""
        self.left[len(self.drops) - 1] = at

    def add(self, at, start, to, fly, high, size, stuck=None, gone=1e9, speck=True):
        """start: a stage point; to: a stage point, or stuck=(who, bone, point): where it hits her at at + fly, and stays. speck: it is seen lying on the ground."""
        d = ar.drop(f'blood{len(self.drops)}', size)
        self.drops.append((d, at, start, to, fly, high, size, stuck, gone, speck))

    def poses(self, t, poses):
        out = {}
        for i, (d, at, p0, p1, fly, high, size, stuck, gone, speck) in enumerate(self.drops):
            u = (t - at) / fly
            if stuck and t > gone and i in self.left:
                p1, e = self.left[i], t - gone
                y = p1[1] - 60 * e * e
                out[d.label] = ar.place(d, (p1[0], max(-.28 * size, y), p1[2]), (300 * e if y > 0 else 0, 40 * i % 90, 0))
                continue
            if u < 0 or t > gone + .35 or (u >= 1 and not stuck and not speck):
                out[d.label] = ar.away(d)
                continue
            spin = (300 * u * fly + 40 * i, 200 * u * fly + 70 * i, 0)
            if stuck:
                who, bone, point = stuck
                p1 = who.a.world(bone, point, poses[who.label])
            if u < 1:
                q = tuple(a + (b - a) * u for a, b in zip(p0, p1))
                q = (q[0], q[1] + 4 * high * u * (1 - u), q[2])
                out[d.label] = ar.place(d, q, spin)
            elif stuck and t <= gone:
                out[d.label] = ar.place(d, p1, (0, who.a.yaw, 0))
            elif stuck:                             # wiped off: it drops
                e = t - gone
                out[d.label] = ar.place(d, (p1[0], max(.02, p1[1] - 60 * e * e), p1[2]), (300 * e, 0, 0))
            else:
                out[d.label] = ar.place(d, (p1[0], -.28 * size, p1[2]), (0, 70 * i % 90, 0))
        return out
