"""Driver ants, animation 10 of 10: hurt and falling (docs/plans/driver-ants-ten/hurt.md). She is hit while she walks and flinches, limps on
with one front leg held up, and falls: the legs give way one after another, she tips on to her side, the legs fold in, and one feeler is
the last thing to go still.   python tools/driver_ants_hurt.py OUT [keys|check|sheet|film|slow|sizes|join]

    flinch(t)                  what a blow adds to any pose, t seconds after it (half a second); it lies over a walk or a stand
    Limp(ant, path, start, t0, t1)     five legs carry the walk, l1 is held up
    Fall(ant, state)           the fall from any stand; fall.long(t) for the film, fall.short(t) lasts Minecraft's one second

The blow comes from her left and she falls to her right. A 'state' is the pose kit's words as numbers, so that two can be mixed.
"""
import bisect
import math
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import driver_ants_walk as dw  # noqa: E402
import motion_kit as mk  # noqa: E402

LEGS, SIDE = da.LEGS, da.SIDE
smooth = dw.smooth
TRUNK = ('thorax', 'head', 'petiole', 'gaster_front', 'gaster_back', 'mandible_l', 'mandible_r')


# --- numbers over time -------------------------------------------------------------------------------------------------
class Track:
    """Values with their times, a smooth line through them that never swings past a value (monotone cubic)."""

    def __init__(self, *keys):
        self.t = [k[0] for k in keys]
        self.v = [k[1] if isinstance(k[1], tuple) else (k[1],) for k in keys]
        self.one = not isinstance(keys[0][1], tuple)
        n, m = len(keys), len(self.v[0])
        self.m = [[0.0] * m for _ in range(n)]
        for c in range(m):
            d = [(self.v[i + 1][c] - self.v[i][c]) / (self.t[i + 1] - self.t[i]) for i in range(n - 1)]
            for i in range(1, n - 1):
                if d[i - 1] * d[i] > 0:
                    self.m[i][c] = 2 * d[i - 1] * d[i] / (d[i - 1] + d[i])

    def __call__(self, t):
        if t <= self.t[0] or len(self.t) == 1:
            r = self.v[0]
        elif t >= self.t[-1]:
            r = self.v[-1]
        else:
            i = bisect.bisect_right(self.t, t) - 1
            h = self.t[i + 1] - self.t[i]
            s = (t - self.t[i]) / h
            a, b, c, d = (1 + 2 * s) * (1 - s) ** 2, s * (1 - s) ** 2, s * s * (3 - 2 * s), s * s * (s - 1)
            r = tuple(a * p + b * h * m + c * q + d * h * n for p, m, q, n in zip(self.v[i], self.m[i], self.v[i + 1], self.m[i + 1]))
        return r[0] if self.one else r


# --- a state: the pose kit's words as numbers ----------------------------------------------------------------------------
# fl, fr: a feeler as (up, outwards, the tip's up, the tip's outwards)
STAND = dict(up=(-.1,), slide=(0, 0), turn=(0, 0, 0), chest=(-3, 0, 0), head=(-7, 0, 0), waist=(0, 0, 0), belly=(0, 0, 0), jaws=(0,),
             fl=(-14, 2, -26, 0), fr=(-14, 2, -26, 0))


def mix(a, b, k):
    return {n: tuple(x + (y - x) * k for x, y in zip(a[n], b[n])) for n in a}


def add(a, b, k=1.0):
    return {n: tuple(x + y * k for x, y in zip(a[n], b.get(n, (0,) * len(a[n])))) for n in a}


def unit(v):
    return mk.unit(list(v))


class Hurt(da.Ant):
    """An ant whose legs can also be let go (free), and who can never lie under the ground."""

    def pose(self, up=0.0, slide=(0.0, 0.0), pitch=0.0, yaw=0.0, roll=0.0, chest=(0, 0, 0), head=(0, 0, 0), waist=(0, 0, 0), belly=(0, 0, 0), feet=None, **kw):
        """The kit's pose; what the walk asks for is kept, to go on from."""
        self.asked = dict(up=(up,), slide=tuple(slide), turn=(pitch, yaw, roll), chest=tuple(chest), head=tuple(head), waist=tuple(waist), belly=tuple(belly), jaws=(0,))
        self.asked_feet = dict(feet or {})
        return super().pose(up=up, slide=slide, pitch=pitch, yaw=yaw, roll=roll, chest=chest, head=head, waist=waist, belly=belly, feet=feet, **kw)

    def _corners(self, bone):
        if not hasattr(self, 'solid'):
            self.solid = {b['name']: [c for q in b['cubes'] for c in q['c']] for b in self.data()['bones']}
        return self.solid[bone]

    def lowest(self, p, bones=TRUNK):
        xf = self.model.transforms(p, TRUNK + ('body', 'forebody'))
        return min(self.model.world(b, q, p, xf)[1] for b in bones for q in self._corners(b))

    @staticmethod
    def trunk(st, up):
        """The kit's pose without the legs and the feelers (the same rules as da.Ant.pose), quick enough to try a few of."""
        t = lambda r: (-r[0], -r[1], r[2])  # noqa: E731
        half, no, one = t([v / 2 for v in st['belly']]), (0, 0, 0), (1, 1, 1)
        p = {'body': (t(st['turn']), (st['slide'][0], up, -st['slide'][1]), one), 'forebody': (t(st['chest']), no, one), 'head': (t(st['head']), no, one),
             'petiole': (t(st['waist']), no, one), 'gaster_front': (half, no, one), 'gaster_back': (half, no, one)}
        for f, w in ((SIDE['l'], 1), (SIDE['r'], -1)):
            p[f'mandible_{f}'] = (t((0, w * st['jaws'][0], 0)), no, one)
        return p

    def free_pose(self, st, feet=None, free=None):
        """st: a state. feet: as in the kit. free: {leg: (how free 0 to 1, thigh, shin, slack)}: a free leg's two pieces point where they are
        told in the frame of her chest, (outwards, up, forward), whatever the ground does; the ground only holds them up.
        slack: how much the foot hangs on in line with the shin."""
        up, st = st['up'][0], dict(st)
        on_feet = smooth((50 - abs(st['turn'][2])) / 35)
        for n in range(3):                                  # her jaws touch the ground first: on her feet, her head gives way to it
            jaw = .06 - self.lowest(self.trunk(st, up), TRUNK[-2:]) if on_feet else 0
            if jaw <= .005:
                break
            st['head'] = (st['head'][0] + on_feet * math.degrees(jaw / 5.4), *st['head'][1:])
        for n in range(3):                                  # and lying, it carries her
            under = .04 - self.lowest(self.trunk(st, up))
            if under <= .001:
                break
            up += under
        p = da.Ant.pose(self, up=up, slide=st['slide'], pitch=st['turn'][0], yaw=st['turn'][1], roll=st['turn'][2], chest=st['chest'], head=st['head'],
                        waist=st['waist'], belly=st['belly'], jaws=st['jaws'][0], feelers=(st['fl'][:2], st['fr'][:2]), tips=(st['fl'][2:], st['fr'][2:]), feet=feet)
        self.up = up
        self._feelers_up(p)
        rp = self._turn('thorax', p)
        for k, (w, thigh, shin, slack) in (free or {}).items():
            if w <= 0:
                continue
            self.missed.pop(k, None)
            n, s = f'leg_{SIDE[k[0]]}{k[1]}', 1 if k[0] == 'l' else -1
            hip0, knee0, foot0 = self.pivot[n], self.knee[k], self.tip[k]
            a0, b0 = da.sub(knee0, hip0), da.sub(foot0, knee0)
            la, lb = mk.vlen(a0), mk.vlen(b0)
            hip = list(self.model.world('thorax', tuple(hip0), p))
            knee, foot = (list(self.model.world(n + e, tuple(q), p)) for e, q in (('', knee0), ('_lower', foot0)))
            way = lambda d, l: [v * l for v in unit(da.app(rp, (s * d[0], d[1], -d[2])))]  # noqa: E731
            # half the way for the points, not the angles: the knee and the foot go straight where they are going
            A = [x + (y - x) * w for x, y in zip(da.sub(knee, hip), way(thigh, la))]
            B = [x + (y - x) * w for x, y in zip(da.sub(foot, knee), way(shin, lb))]
            A = self._above(A, la, hip[1], .30)
            B = self._above(B, lb, hip[1] + A[1], .42)
            n0, n1 = da.cross(a0, b0), da.cross(A, B)
            r1 = da.mul(da.frame(A, n1), da.tr(da.frame(a0, n0)))
            r2 = da.mul(da.frame(B, n1), da.tr(da.frame(b0, n0)))
            old = p[n + '_foot'][0]
            one = (1, 1, 1)
            p[n] = (da.euler(da.mul(da.tr(rp), r1)), (0, 0, 0), one)
            p[n + '_lower'] = (da.euler(da.mul(da.tr(r1), r2)), (0, 0, 0), one)
            toe = max(self._corners(n + '_foot'), key=lambda q: math.dist(q, foot0))
            flat, line = unit(da.sub(toe, foot0)), unit(b0)
            hang, side = unit([x + (y - x) * .8 * slack for x, y in zip(flat, line)]), da.cross(flat, line)
            hang = da.euler(da.mul(da.frame(hang, side), da.tr(da.frame(flat, side))))
            p[n + '_foot'] = (tuple(x * (1 - w) + y * w for x, y in zip(old, hang)), (0, 0, 0), one)
            if w > .02:
                self._turn_up(p, n + '_foot', n + '_lower', tuple(toe), .2)
        return p

    def _feelers_up(self, p):
        """A feeler lies on the ground, not in it: each half is turned up as much as the ground makes it."""
        for s in 'lr':
            one, two = f'antenna_{s}_1', f'antenna_{s}_2'
            ends = [tuple(c['origin'][i] + c['size'][i] / 2 for i in range(3)) for c in self.model.by[two]['cubes']]
            tip = max(ends, key=lambda q: math.dist(q, self.pivot[two]))
            for bone, up_, end, least in ((one, 'head', tuple(self.pivot[two]), .34), (two, one, tip, .30)):
                self._turn_up(p, bone, up_, end, least)

    def _turn_up(self, p, bone, parent, end, least):
        """Turns one piece up as much as it takes for its end to be this high."""
        root = self.model.world(bone, tuple(self.pivot[bone]), p)
        d = da.sub(self.model.world(bone, end, p), root)
        e = self._above(d, mk.vlen(d), root[1], least)
        if e[1] - d[1] < 1e-6:
            return
        now, want, side = unit(d), unit(e), da.cross(d, (0, 1, 0))
        more = da.mul(da.frame(want, side), da.tr(da.frame(now, side)))
        turn = da.mul(more, self._turn(bone, p))
        p[bone] = (da.euler(da.mul(da.tr(self._turn(parent, p)), turn)), (0, 0, 0), (1, 1, 1))

    @staticmethod
    def _above(d, length, start, least):
        """A leg piece of this length from this height, turned up only as much as the ground makes it."""
        d = [v * length for v in unit(d)]
        need = least - start
        if d[1] >= need:
            return d
        flat = math.hypot(d[0], d[2]) or 1e-6
        k = math.sqrt(max(0.0, length ** 2 - need ** 2)) / flat
        return [d[0] * k, need, d[2] * k]


# --- the flinch --------------------------------------------------------------------------------------------------------
FLINCH = .5
_hit = Track((0, 0.0), (.065, 1.0), (.15, .94), (.36, .12), (.5, 0.0))            # the body: down at once, up more slowly
_late = Track((0, 0.0), (.035, 0.0), (.11, 1.0), (.2, .8), (.42, .08), (.5, 0.0))  # the head and the back end come after it
_back = Track((0, 0.0), (.10, 1.0), (.26, 1.0), (.5, 0.0))                          # the feelers: first away, last to come back
LAID = (30, 74, 6, 30)                                                         # a feeler laid flat back


def flinch(t, k=1.0):
    """What a blow from her left adds: (to add to a state, how far the feelers are laid back)."""
    b, h, f = k * _hit(t), k * _late(t), k * _back(t)
    return dict(up=(-1.45 * b,), slide=(-.85 * b, -.48 * b), turn=(0, -4 * b, -8.5 * b), chest=(0, -4 * h, 0), head=(-13 * h, -9 * h, -5 * h),
                waist=(6 * h, 5 * h, 0), belly=(24 * h, 10 * h, 0)), f


def with_flinch(st, t, k=1.0):
    if not 0 <= t < FLINCH:
        return st
    more, f = flinch(t, k)
    st = add(st, more)
    for n in ('fl', 'fr'):
        st[n] = tuple(x + (y - x) * f for x, y in zip(st[n], LAID))
    return st


# --- the limp ----------------------------------------------------------------------------------------------------------
HELD = ((.80, .72, .16), (-.46, -.72, -.28))           # the sore front leg: the knee out and high, the shin hanging in under it, the foot off the ground


class Limp:
    """From t0 to t1 on five legs along a path. The good front foot has to hurry, for nothing holds her up in front while it is in
    the air: her chest dips to the sore side and she catches herself. Then the other four go in two pairs, at leisure."""
    SWING = {'r1': (.0, .20), 'r2': (.27, .60), 'l3': (.30, .63), 'l2': (.64, .95), 'r3': (.68, .99)}

    def __init__(self, ant, path, feet, t0, beats):
        """feet: {leg: its place on the stage} at t0. beats: when each stride begins, and the last one ends."""
        self.a, self.path, self.beats, self.w = ant, path, beats, dw.Walk(ant, path)
        self.t0, self.t1 = t0, beats[-1]
        self.swings = {k: [] for k in LEGS}
        for k, (a, b) in self.SWING.items():
            at = feet[k]
            home = (ant.tip[k][0], -ant.tip[k][2])
            for i, (s, e) in enumerate(zip(beats, beats[1:])):
                lift, land = s + a * (e - s), s + b * (e - s)
                nxt = beats[i + 1] + a * (beats[i + 2] - e) if i + 2 < len(beats) else None
                mid = (land + nxt) / 2 if nxt else self.t1 + 1
                to = self.w.out(path(mid), home)
                self.swings[k].append((lift, land, at, to))
                at = to
        self.start = feet

    def feet(self, t):
        """The five feet at t as the kit wants them, and which are up."""
        out, up, now = {}, set(), self.path(t)
        for k in self.SWING:
            q, v = self.start[k], 0.0
            for lift, land, a, b in self.swings[k]:
                if t >= land:
                    q = b
                elif t > lift:
                    v = (t - lift) / (land - lift)
                    s = smooth(v)
                    q = (a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * s)
                    up.add(k)
            x, f = self.w.back(now, q)
            high = 1.0 if k == 'r1' else 1.25
            out[k] = (x - self.a.tip[k][0], high * math.sin(math.pi * v) ** 1.2, f + self.a.tip[k][2])
        return out, up

    def beat(self, t):
        i = min(max(bisect.bisect_right(self.beats, t) - 1, 0), len(self.beats) - 2)
        return (t - self.beats[i]) / (self.beats[i + 1] - self.beats[i]), i

    def state(self, t):
        """Her body: how far she is into the dip, and the heave after it."""
        go = smooth((t - self.t0) / .2) * smooth((self.t1 + .1 - t) / .25)
        u = self.beat(min(max(t, self.beats[0]), self.t1 - 1e-6))[0] if t >= self.beats[0] else 0.0

        def bump(at, wide, late=0.0):                  # a soft hill, once a stride
            d = (u - late - at + .5) % 1 - .5
            return math.exp(-(d / wide) ** 2)
        dip, nod, heave = bump(.13, .13), bump(.13, .14, .09), bump(.42, .17)
        sway = math.sin(2 * math.pi * (u - .47))
        tired = smooth((t - self.t0) / (self.t1 - self.t0))   # each stride costs her more: she sinks, her back end begins to drag
        k = go * (.85 + .5 * tired)
        st = dict(up=(-.30 - .50 * tired - .90 * dip * k + .42 * heave * k,), slide=(-.32 + .42 * dip * k, 0), turn=(-6 * dip * k + 2 * heave * k, .8 * sway * k, -3 + 10 * dip * k - 1.5 * heave * k),
                  chest=(-2 - 3 * dip * k, 0, 0), head=(-4 - 5 * tired - 8 * nod * k + 5 * heave * k, 2.5 * nod * k, 2 * nod * k), waist=(2, -1.5 * sway * k, 0),
                  belly=(9 + 13 * tired + 3 * nod * k, -3 * sway * k, 0), jaws=(0,), fl=(-10, 8, -16, 4), fr=(-10, 8, -16, 4))
        for n, off in (('fl', .55), ('fr', .05)):      # the feelers sweep low, by turns, one a stride each
            s = math.sin(2 * math.pi * (u + off))
            st[n] = (-10 + 7 * s * k, 8 + 8 * math.sin(2 * math.pi * (u + off + .2)) * k, -16 + 8 * s * k, 4)
        return st, 1.6 * dip * k


# --- the fall ----------------------------------------------------------------------------------------------------------
def _fold(leg, thigh, foot):
    """A dead ant's leg, in the frame of her chest (outwards, up, forward): the thighs fan out over her belly and every shin folds
    back, so that all the feet come together under her chest, like a closing hand. foot: from the middle of her chest."""
    hip, length = {'1': ((.68, -.13, 1.56), 3.65), '2': ((.62, -.28, 0), 4.1), '3': ((.68, -.23, -1.35), 4.7)}[leg[1]]
    knee = [h + length * v for h, v in zip(hip, unit(thigh))]
    return tuple(unit(thigh)), tuple(unit([f - k for f, k in zip(foot, knee)]))


FOLDED = {'l1': _fold('l1', (.42, -.70, .62), (-.1, -1.9, .3)), 'l2': _fold('l2', (.52, -.86, .10), (1.0, -2.3, -.5)), 'l3': _fold('l3', (.40, -.74, -.52), (.0, -2.2, -.2)),
          'r1': _fold('r1', (.24, -.78, .58), (.2, -2.9, .5)), 'r2': _fold('r2', (.24, -.96, -.10), (-.2, -2.1, .5)), 'r3': _fold('r3', (.34, -.74, -.58), (.4, -2.1, -.1))}
# when each leg lets go, and when it is folded
GIVES = {'r1': (.38, 1.80), 'r2': (.80, 1.42), 'r3': (1.02, 1.50), 'l1': (1.25, 2.15), 'l2': (1.24, 2.45), 'l3': (1.30, 2.80)}
LAND = 1.62
# the two she rolls over first go flat along the ground, one shin forward and one trailing, and fold when she lies: (thigh, shin) over time
FLAT = {'r2': ((1.45, (.35, .0, -.93, .15, -.25, .95)), (2.15, FOLDED['r2'][0] + FOLDED['r2'][1])),
        'r3': ((1.55, (.18, .10, -.97, .0, -.20, -.97)), (2.0, (.10, -.35, -.93, .0, -.95, -.20)), (2.5, FOLDED['r3'][0] + FOLDED['r3'][1]))}


class Fall:
    LONG = 5.0
    SHORT = 1.0

    def __init__(self, ant, start, feet, held=1.0):
        """start: the state she stands in; feet: the kit's, where they stand; held: how far l1 is up already."""
        self.a, self.held = ant, held
        self.f0 = dict(feet)
        s = start
        T = Track
        self.t = dict(
            # she sinks to the front right, then the whole right side goes, and she rolls on to it: slow, then fast, then still
            up=T((0, s['up']), (.38, (-.45,)), (.72, (-1.15,)), (1.05, (-1.7,)), (1.4, (-1.75,)), (LAND, (-2.2,)), (2.2, (-2.4,))),
            slide=T((0, s['slide']), (.38, (-.1, 0)), (.75, (-.55, .35)), (1.05, (-.9, .3)), (LAND, (-2.6, .1)), (1.8, (-2.75, .1))),
            turn=T((0, s['turn']), (.38, (-1, 0, -2)), (.75, (-9, -4, -9)), (1.05, (-7, -5, -20)), (1.32, (-4, 0, -48)), (LAND, (0, 7, -99)), (1.76, (0, 8, -95)), (2.0, (0, 8, -96))),
            chest=T((0, s['chest']), (.75, (-6, -2, 0)), (1.2, (-4, 0, 0)), (LAND, (-3, 0, 0)), (2.6, (-8, 0, 0))),
            head=T((0, s['head']), (.38, (-14, 3, 0)), (.80, (-6, 5, 3)), (1.2, (-8, 6, 5)), (LAND + .04, (-10, 2, 2)), (1.84, (-15, 0, 0)), (2.9, (-24, 0, 0))),
            waist=T((0, s['waist']), (.8, (6, 0, 0)), (1.2, (2, 4, 0)), (LAND + .06, (4, 0, 0)), (2.8, (14, 0, 0))),
            belly=T((0, s['belly']), (.8, (6, 0, 0)), (1.2, (4, 7, 0)), (LAND + .1, (14, -2, 0)), (2.9, (42, 0, 0))),
            jaws=T((0, s['jaws']), (.8, (3,)), (2.6, (11,))),
            # the right feeler ends under her; the left one is the last of her to move
            fr=T((0, s['fr']), (.6, (-30, 10, -20, 0)), (1.1, (-20, 0, -14, 0)), (LAND, (-16, -14, -12, -6)), (2.1, (-22, -16, -16, -8))),
            fl=T((0, s['fl']), (.45, (-26, 12, -22, 4)), (.9, (-8, 22, -6, 8)), (LAND + .03, (10, 26, 6, 10)), (1.95, (-14, 6, -20, 0)), (2.35, (-16, 4, -22, 0)),
                 (2.75, (12, 22, 2, 8)), (2.95, (13, 23, 4, 8)), (3.22, (-6, 6, -20, 0)), (3.42, (-7, 5, -21, 0)), (3.72, (3, 13, -10, 4)), (4.25, (-22, -4, -30, -4))))
        self.fast = Track((0, 0.0), (.09, .48), (.17, .84), (.30, 1.20), (.46, LAND), (.62, 1.95), (.80, 2.55), (.92, 3.6), (1.0, 4.25))

    def long(self, t):
        st = {n: (tr(t) if isinstance(tr(t), tuple) else (tr(t),)) for n, tr in self.t.items()}
        free = {}
        for k, (a, b) in GIVES.items():
            w = smooth((t - a) / (b - a))
            if k == 'l1' and self.held:
                h, f = HELD, FOLDED[k]
                free[k] = (self.held + (1 - self.held) * w, *(tuple(x + (y - x) * w for x, y in zip(p, q)) for p, q in zip(h, f)), w)
            else:
                v = Track(*FLAT[k])(t) if k in FLAT else FOLDED[k][0] + FOLDED[k][1]
                free[k] = (w, v[:3], v[3:], 1)
        return self.a.free_pose(st, self.f0, free)

    def short(self, t):
        return self.long(self.fast(t))


# --- the film ----------------------------------------------------------------------------------------------------------
HIT = 1.31                                           # the blow: just as the foot comes off the ground
STOP = HIT + .16                                     # her walk is over
TRY = 2.02                                           # she tries the sore foot
GO = 2.75                                            # the first limping step
BEATS = (GO, GO + .60, GO + 1.24, GO + 1.94, GO + 2.74)
DOWN = BEATS[-1] + .30                               # the fall begins
SECONDS = DOWN + 5.0
RED = .42                                            # how long Minecraft shows a hurt creature red


def words(a, p):
    """What the walk asked of her in this pose, as a state, feelers and all."""
    st = dict(a.asked)
    for n, s in (('fl', 'l'), ('fr', 'r')):
        w = 1 if s == 'l' else -1
        q, r = (p[f'antenna_{SIDE[s]}_{i}'][0] for i in (1, 2))
        st[n] = (-q[0], -w * q[1], -r[0], -w * r[1])
    return st


class Film:
    def __init__(self, name='medium'):
        self.a = a = Hurt(name)
        self.k = min(1.0, .36 / dw.GAITS[name]['period']) * a.size / .62
        pace = lambda t: 1 - smooth((t - HIT + .02) / (STOP - HIT))  # noqa: E731
        speed = dw.Walk.speed(a)
        head = lambda t: 7 * math.sin(1.5 * (t - .5))  # noqa: E731
        walk = dw.heading_path(head, speed, (0, 0), pace=pace)
        x, z, yaw = walk(STOP + .3)
        reach = 4.7 * a.size                           # how far a limping stride goes
        far = [0.0]
        beats = (GO - .1, *BEATS[1:-1], BEATS[-1] + .1)
        for i in range(4):
            far.append(far[-1] + reach * (.60, .95, .90, .60)[i])
        along = Track(*[(t, f) for t, f in zip(beats, far)])

        def path(t):
            if t < STOP + .3:
                return walk(t)
            s, r = along(t), math.radians(yaw)
            return (x - math.sin(r) * s, z - math.cos(r) * s, yaw)
        self.path, self.w = path, dw.Walk(a, walk, pace)
        a_ = self.w.pose(STOP + .3)
        self.halt = words(a, a_)
        feet = {k: self.w.out(walk(STOP + .3), (a.tip[k][0] + d[0], -a.tip[k][2] + d[2])) for k, d in a.asked_feet.items()}
        self.limp = Limp(a, path, feet, GO - .1, BEATS)
        st, _ = self.limp.state(DOWN)
        self.fall = Fall(a, st, self.limp.feet(DOWN)[0])
        self.up = set()

    def sore(self, t):
        """How far the sore foot is held up: it is snatched up with the blow, tried once, and stays up."""
        return Track((HIT, 0.0), (HIT + .14, 1.0), (TRY, 1.0), (TRY + .32, .12), (TRY + .37, .12), (TRY + .68, 1.0))(t)

    def pose(self, t):
        a = self.a
        x, z, yaw = self.path(t)
        a.at, a.yaw = (x, z), yaw
        self.up = set()
        if t >= DOWN:
            self.up = {k for k, (g, _) in GIVES.items() if t - DOWN >= g} | {'l1'}
            return self.fall.long(t - DOWN)
        if t < HIT:
            p = self.w.pose(t)
            self.up = {k for k, off in dw.TRIPOD.items() if (self.w.strides(t) + off) % 1 > dw.DOWN}
            return p
        if t < GO - .1:
            p = self.w.pose(min(t, STOP + .3))
            a.at, a.yaw = (x, z), yaw
            st, feet = words(a, p), dict(a.asked_feet)
            if t > HIT + .14:
                feet['l1'] = (-2.3, 0, -2.3)              # where she will try it: close in, carefully
            self.up = {k for k, off in dw.TRIPOD.items() if (self.w.strides(t) + off) % 1 > dw.DOWN} if t < STOP + .3 else set()
            st = mix(st, self.limp.state(t)[0], smooth((t - HIT - .16) / .4))
            q = smooth(1 - abs(t - TRY - .34) / .24)     # she leans on the sore foot, a little, and it does not hold
            st = add(st, dict(up=(-.25 * q,), slide=(.35 * q, .1 * q), turn=(-2 * q, 0, 3 * q), head=(-5 * q, 4 * q, 0), fl=(-6 * q, -4 * q, -8 * q, 0)))
        else:
            feet, self.up = self.limp.feet(t)
            st = self.limp.state(t)[0]
        self.up.add('l1')
        st = with_flinch(st, t - HIT)
        w = self.sore(t)
        swing = self.limp.state(t)[1] if t >= GO - .1 else 0.0
        thigh, shin = HELD
        return a.free_pose(st, feet, {'l1': (w, (thigh[0], thigh[1] - .05 * swing, thigh[2]), (shin[0] + .06 * swing, shin[1], shin[2] + .24 * swing), 0)})

    def red(self, t):
        return .34 if 0 <= t - HIT < RED else 0.0


def scene(name='medium'):
    f = Film(name)
    return [f.a], lambda t: {f.a.label: f.pose(t)}, SECONDS


class Sizes:
    """All three side by side, as the game would play it: a blow from a stand, up again; a second one, and the one-second fall."""
    HIT, LAST, SECONDS = .5, 1.6, 3.9
    LATE = (.30, .0, .16)                              # nobody moves in step with her neighbour

    def __init__(self):
        self.cast = [Hurt('small', at=(11.5, -1)), Hurt('medium', at=(1.5, 0)), Hurt('soldier', at=(-14, 1.5))]
        self.falls = [Fall(a, self.stand(i, self.LAST + self.LATE[i]), {}, held=0.0) for i, a in enumerate(self.cast)]

    @staticmethod
    def stand(i, t):
        """They stand, and feel about a little."""
        def feel(k):
            more = (5 * math.sin(4.1 * t + k + i), 6 * math.sin(2.9 * t + k + 2 * i), 6 * math.sin(4.1 * t + k + i - .5), 0)
            return tuple(a + b for a, b in zip(STAND['fl'], more))
        return {**STAND, 'fl': feel(0), 'fr': feel(2.1)}

    def pose(self, t, who=None):
        out = {}
        for i, (a, f) in enumerate(zip(self.cast, self.falls)):
            if who and a not in who:
                continue
            out[a.label] = a.free_pose(with_flinch(self.stand(i, t), t - self.HIT - self.LATE[i]), {}) if t < self.LAST + self.LATE[i] else f.short(t - self.LAST - self.LATE[i])
        return out

    def red(self, t):
        return [.34 if 0 <= t - self.HIT - d < RED or 0 <= t - self.LAST - d < 1 else 0.0 for d in self.LATE]


# --- pictures ----------------------------------------------------------------------------------------------------------
def paint(stage, *red):
    """Minecraft's own red for a hurt creature (one number for each ant), only in the film: the game does it by itself."""
    if getattr(stage, 'red', None) != red:
        stage.red = red
        stage.b.evaluate(f'{list(red)}.forEach((r,i)=>actors[i].forEach(m=>m&&m.material.emissive&&m.material.emissive.setRGB(r,0,0))),1')


def cams(f, t):
    """Beside and before her, and from above behind; they glide along."""
    n = [f.path(t + d) for d in (-.4, -.2, 0, .2, .4)]
    x, z = (sum(q[i] for q in n) / 5 for i in (0, 1))
    k = f.a.size / .62 * (.76 - .16 * smooth((t - DOWN - 1.9) / 1.6))
    late = smooth((t - DOWN - .6) / 1.2)               # she lies lower than she stood: the camera comes down a little with her
    at = [x, 1.7 - .6 * late, z]
    return [{'from': [x + 38 * k, (15 + 3 * late) * k, z - 27 * k], 'to': at, 'fov': 20}, {'from': [x + 9 * k, 46 * k, z - 19 * k], 'to': at, 'fov': 20}]


def keys(out):
    """The key poses, in colour and as black shapes."""
    f = Film()
    want = [('walking', 1.2), ('the blow', HIT + .09), ('three good, one held', GO + .02), ('the dip', GO + .13 * .62 + .62), ('a leg goes', DOWN + .8),
            ('she tips', DOWN + 1.34), ('on her side', DOWN + 1.75), ('folded', DOWN + 2.75), ('one feeler', DOWN + 2.95), ('still', DOWN + 4.6)]
    for black in (False, True):
        from PIL import Image, ImageDraw
        w, h = 460, 340
        im = Image.new('RGB', (w * 5, h * 4), 'white')
        with da.stage([f.a], cams=['three', 'top'], size=(w, h), black=black) as s:
            for i, (word, t) in enumerate(want):
                s.cams = cams(f, t)
                for c, pic in enumerate(s.pictures({f.a.label: f.pose(t)})):
                    im.paste(pic, (w * (i % 5), h * (i // 5 * 2 + c)))
                if not black:
                    ImageDraw.Draw(im).text((w * (i % 5) + 8, h * (i // 5 * 2) + 6), f'{i + 1} {word}', fill=(0, 0, 0))
        im.save(Path(out) / f'hurt-keys{"-black" if black else ""}.png')


def sheet(out, a, b, n=20, name='medium', tag=''):
    from PIL import Image, ImageDraw
    f = Film(name)
    w, h = 400, 300
    im = Image.new('RGB', (w * 5, h * 2 * ((n + 4) // 5)), 'white')
    with da.stage([f.a], cams=['three', 'top'], size=(w, h)) as s:
        for i in range(n):
            t = a + (b - a) * i / (n - 1)
            s.cams = cams(f, t)
            paint(s, f.red(t))
            for c, pic in enumerate(s.pictures({f.a.label: f.pose(t)})):
                im.paste(pic, (w * (i % 5), h * (i // 5 * 2 + c)))
            ImageDraw.Draw(im).text((w * (i % 5) + 8, h * (i // 5 * 2) + 6), f'{t:.2f}', fill=(0, 0, 0))
    im.save(Path(out) / f'hurt-sheet{tag}.png')


def shoot(out, what):
    if what == 'sizes':
        z = Sizes()
        with da.stage(z.cast, cams=[{'from': [44, 26, -66], 'to': [-3.5, 1.4, -.5], 'fov': 12.5}], size=(1200, 500)) as s:
            def at(t):
                paint(s, *z.red(t))
                return z.pose(t)
            return s.film(at, z.SECONDS, Path(out) / 'hurt-3.mp4', slow=None, fps=30, title='as in the game: soldier, medium worker, small worker   real speed')
    f = Film()
    with da.stage([f.a], cams=['three', 'top'], size=(600, 500)) as s:
        def at(t):
            s.cams = cams(f, t)
            paint(s, f.red(t))
            return {f.a.label: f.pose(t)}
        if what == 'film':
            return s.film(at, SECONDS, Path(out) / 'hurt-1.mp4', slow=None, fps=30, title='hurt and falling   real speed')
        a, b, slow = DOWN + .30, DOWN + 4.35, 3
        return s.film(lambda t: at(a + t / slow), (b - a) * slow, Path(out) / 'hurt-2.mp4', slow=None, fps=30, title=f'hurt and falling   {slow} times slower')


def join(out):
    here = Path(out)
    (here / 'hurt.txt').write_text(''.join(f"file 'hurt-{i}.mp4'\n" for i in (1, 2, 3)), encoding='utf-8')
    to = da.cf.ROOT / 'Blockbench/Driver-ant-films/films/hurt.mp4'
    to.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(here / 'hurt.txt'), '-c:v', 'libx264', '-crf', '25', '-preset', 'slow', '-r', '30',
                    '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(to)], check=True)
    return f'{to} {to.stat().st_size / 1e6:.1f} MB'


# --- measuring ---------------------------------------------------------------------------------------------------------
def measure(word, a, pose_at, seconds, up_at, fps=60):
    """Sliding feet, feet down, the ground, and how fast each piece turns (the true angle between two frames)."""
    last, slide, fewest, low, turn, bones, prev, missed = {}, {}, (6, 0), (9, 0, ''), {}, a.data()['bones'], None, {}
    for i in range(round(seconds * fps)):
        t = i / fps
        p = pose_at(t)
        up = up_at(t)
        for k, v in a.missed.items():
            if k not in up and abs(v) > missed.get(k, (0,))[0]:
                missed[k] = (abs(v), round(t, 2))
        for k in LEGS:
            q = a.world(f'leg_{SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)
            if k not in up and k in last:
                slide[k] = max(slide.get(k, 0), math.dist(q, last[k]))
            if k in up:
                last.pop(k, None)
            else:
                last.setdefault(k, q)
        if up_at is not None and 6 - len(up) < fewest[0]:
            fewest = (6 - len(up), round(t, 2))
        ms = a.matrices(p)
        for b, m in zip(bones, ms):
            for q in b['cubes']:
                y = min(m[1] * c[0] + m[4] * c[1] + m[7] * c[2] + m[10] for c in q['c'])
                if y < low[0]:
                    low = (y, round(t, 2), b['name'])
        if prev:
            for b, m, n in zip(bones, ms, prev):
                c = (sum(x * y for x, y in zip(m[:9], n[:9])) / a.size ** 2 - 1) / 2
                d = math.degrees(math.acos(max(-1, min(1, c))))
                if d > turn.get(b['name'], (0,))[0]:
                    turn[b['name']] = (round(d, 1), round(t, 2))
        prev = ms
    print(f'{word}: a planted foot moves at most {max(slide.values(), default=0):.3f}; fewest feet down {fewest}; lowest point {low[0]:.2f} at {low[1]} ({low[2]}); out of reach {missed or "never"}')
    print('   fastest turns, degrees in a 60th of a second:', dict(sorted(turn.items(), key=lambda x: -x[1][0])[:7]))


PARTS = ('until', 'fall', *(f'{n}-{h}' for n in ('small', 'medium', 'soldier') for h in ('stand', 'walk')))


def check(part):
    """One part of the measuring: until, fall, or a size and stand or walk (small-stand). They do not need each other, so they can run side by side."""
    if part in ('until', 'fall'):
        f = Film()
        ups = lambda t: f.up  # noqa: E731
        if part == 'until':
            measure('the film until the fall', f.a, f.pose, DOWN + .3, ups)
        else:
            measure('the long fall', f.a, lambda t: f.pose(DOWN + t), 5.0, ups)
        return
    name, how = part.split('-')
    if how == 'stand':
        z = Sizes()
        a = next(a for a in z.cast if a.name == name)
        last = z.LAST + z.LATE[z.cast.index(a)]
        measure(f'{name}, flinch and short fall', a, lambda t: z.pose(t, [a])[name], z.SECONDS,
                lambda t: set() if t < last else {k for k, (g, _) in GIVES.items() if z.falls[0].fast(t - last) >= g})
        return
    a = Hurt(name)                                     # the flinch over a walk that goes on
    w, up = dw.Walk(a, dw.heading_path(lambda t: 0.0, dw.Walk.speed(a))), {}

    def hit(t):
        p = w.pose(t)
        up['now'] = {k for k, off in dw.TRIPOD.items() if (w.strides(t) + off) % 1 > dw.DOWN}
        return p if not 0 <= t - .7 < FLINCH else a.free_pose(with_flinch(words(a, p), t - .7), dict(a.asked_feet))
    measure(f'{name}, hit in mid walk and walking on', a, hit, 1.6, lambda t: up['now'])


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    where = sys.argv[1]
    for what in sys.argv[2:] or ['check', 'keys']:
        if what.startswith('check'):                   # check, or check:part
            for part in what.split(':')[1:] or PARTS:
                check(part)
        elif what == 'keys':
            keys(where)
        elif what.startswith('sheet'):                 # sheet, or sheet:from:to
            a, b = [float(v) for v in what.split(':')[1:]] or (0, SECONDS)
            sheet(where, a, b, tag=what[5:].replace(':', '-'))
        else:
            print(join(where) if what == 'join' else shoot(where, what))
