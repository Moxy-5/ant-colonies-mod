"""The driver ants' clips for the nurses (2026-12-23; docs/plans/driver-ants-game/nest-plan.md, clips.md): feeding a grub from mouth to mouth, carrying an egg,
turning an egg over. No film stands behind them; they are made as driver_ants_nest_moves.py makes its own, and driver_ant_clips.py takes them in with sign_up.

    python tools/driver_ants_care.py OUT.png who clip [n [from to]] [black] [cams=top,front]       a sheet of key poses, with the grub or the egg on the stage
    python tools/driver_ants_care.py check                                        feet, floor, start and end, mouths, what the feelers touch

Places are (to her left, up, ahead of her middle). Seen on real ants: a grub is fed from mouth to mouth or with bits of prey, and bends its head to the nurse who
touches it; nurses lick eggs and carry them about in the tips of their jaws. All timings, and the second look at the egg, are picks.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import driver_ants_feeding as fd  # noqa: E402
import driver_ants_nest_moves as nm  # noqa: E402
import driver_ants_swipe as sw  # noqa: E402

smooth, track, B = sw.smooth, fd.track, da.PER_BLOCK
STAND = nm.STAND
dc = None                                           # driver_ant_clips, given by sign_up
MOUTH = {'small': (0, 2.15, -5.85), 'medium': (0, 2.45, -5.95)}         # between the roots of her jaws, in the head's bone


class Carer(nm.Mover):
    """A mover whose feelers touch things: touch = {'l': [(from, to, where, where at the end)], 'r': ...}; on_it(t, where, off) gives the place, off that far above the skin."""
    touch, on_it, lift = {}, None, 1.0

    def laid(self, s, t):
        """(how much of the feeler is laid on it, the place)."""
        q = self.touch.get(s, ())
        if not q:
            return 0.0, None
        mix = lambda a, b, k: tuple(u + (v - u) * k for u, v in zip(a, b))  # noqa: E731
        for i, (a, b, d0, d1) in enumerate(q):
            if a <= t <= b:
                return 1.0, self.on_it(t, mix(d0, d1, smooth((t - a) / (b - a))), .06)
            if t < a:
                if i == 0:
                    k = smooth((t - a + .13) / .13)
                    return k, self.on_it(t, d0, .06 + self.lift * math.sin(math.pi * k)) if k else None
                p, e = q[i - 1][1], q[i - 1][3]
                if a - p > .36:                     # so long between two touches that she holds it free again
                    k = max(1 - smooth((t - p) / .15), smooth((t - a + .15) / .15))
                    return k, self.on_it(t, e if t < (a + p) / 2 else d0, .06 + self.lift * math.sin(math.pi * k)) if k else None
                u = (t - p) / (a - p)
                return 1.0, self.on_it(t, mix(e, d0, smooth(u)), .06 + self.lift * math.sin(math.pi * u))
        k = 1 - smooth((t - q[-1][1]) / .2)
        return k, self.on_it(t, q[-1][3], .06 + self.lift * math.sin(math.pi * k)) if k else None

    def pose(self, t):
        self.now = t
        return super().pose(t)

    def _reach(self, p, s, goal, lead):
        k, q = self.laid(s, self.now)
        if k > 0:
            goal = tuple(u + (v - u) * k for u, v in zip(goal, (q[0], q[1], -q[2])))
        super()._reach(p, s, goal, lead)


def carer(name, *a, **kw):
    w = nm.mover(name, *a, **kw)
    w.__class__ = Carer
    return w


# --- a meal from mouth to mouth ---------------------------------------------------------------------------------------------------
MEAL = 3.8
# where the sleeping grub lies, from the nurse's middle: (blocks ahead of her, blocks to her left, degrees it faces to her right of where she faces)
GRUB = {'small': (.100, 0.0, 196.0), 'medium': (.131, 0.0, 196.0)}
TUGS = ((1.62, .24, 1.0), (2.02, .19, .7), (2.33, .27, 1.2))            # it drinks: small pulls, no two alike
GULPS = (1.80, 2.42)                                # and a swallow runs down it, twice


def grub_words(t, calm=False):
    """The grub: asleep on its side; a twitch at the touch, up and round to her; it drinks; when she goes it reaches after her for a moment, then sinks back."""
    tug = 0 if calm else sum(k * math.sin(math.pi * min(1, max(0, (t - a) / d))) ** 2 for a, d, k in TUGS)
    lift = track(t, (.40, 0), (.62, 10), (1.02, 19), (1.16, 16), (2.86, 16), (2.98, 23), (3.10, 22), (3.52, 2), (3.62, 0))
    face = track(t, (.16, 88), (.24, 83), (.36, 85), (1.0, 14), (1.15, 18), (2.86, 18), (3.05, 14), (3.50, 80), (3.62, 90), (3.76, 88))
    side = track(t, (.28, 88), (1.08, 36), (2.9, 34), (3.12, 36), (3.58, 90), (3.76, 88))
    bend = track(t, (.16, 46), (.24, 52), (.36, 47), (1.0, 12), (1.16, 16), (2.86, 16), (3.0, 9), (3.12, 10), (3.62, 48), (3.78, 46))
    nod = track(t, (.30, -8), (.95, 8), (1.15, 3), (2.86, 3), (3.0, 10), (3.14, 7), (3.6, -10), (3.78, -8))
    tail = track(t, (.2, 22), (.3, 30), (.5, 24), (1.1, 14), (2.9, 14), (3.3, 16), (3.62, 27), (3.78, 22))
    swell = {}
    for i, f in enumerate(('fold_0', 'fold_1', 'fold_2', 'fold_3', 'fold_4')):
        swell[f] = 1 + .008 * math.sin(2 * math.pi * 2 * t / MEAL - .5 * i)
        for g in GULPS:
            u = (t - g - .13 * i) / .36
            swell[f] += .075 * math.sin(math.pi * u) ** 2 if 0 < u < 1 else 0
    return dict(bend=bend, lift=lift + 1.5 * tug, face=face, side=side, tail=tail, head=(nod - 5 * tug, 0, 0), swell=swell)


def grub_by(name):
    """The grub, lying where it must lie for this nurse, who stands in the middle of the stage and faces -z."""
    ahead, left, turn = GRUB[name]
    return fd.Button(at=(left * B, -ahead * B), yaw=turn)


def feed_mouth_grub(name):
    b = fd.Button(at=(0, 0), yaw=0)
    return dc.Take(b, lambda t: b.lie(**grub_words(t)), MEAL, fps=40)


def skin(b, pose, d):
    """The place on the grub's head that lies this way (left, up, ahead, as the nurse sees it) from its middle; and the way, one long."""
    d = da.mk.unit([d[0], d[1], -d[2]])
    R, mid = fd.basis(b, 'head', pose), (0, 2.2, -2.45)
    v, far = da.app(da.tr(R), d), 0.0
    for c in b.model.by['head']['cubes'][:3]:
        lo, hi = c['origin'], [o + s for o, s in zip(c['origin'], c['size'])]
        out = min(((hi[i] if v[i] > 0 else lo[i]) - mid[i]) / v[i] for i in range(3) if abs(v[i]) > 1e-6)
        far = max(far, out)
    return b.world('head', tuple(m + x * far for m, x in zip(mid, v)), pose), d


def feed_mouth(name):
    """She asks its head with short touches, puts her mouth to its mouth, licks once, and stands still with open jaws while it drinks; her feelers begin again, and she goes with a small jerk."""
    b, size = grub_by(name), da.SIZE[name]
    calm = {}

    def grub(t):
        if t not in calm:
            calm[t] = b.lie(**grub_words(t, True))
        return calm[t]
    own = lambda q: (q[0] / size, q[1] / size, -q[2] / size)  # noqa: E731
    wide = {'small': 50, 'medium': 34}[name]
    T = {'jaw': [(0, STAND['jaw']), (.22, (.35, 2.1, 8.0)), (.52, (-.3, 2.3, 8.2)), (.76, (0, 3.0, 7.8)), (1.05, (0, 2.6, 9.0)), (2.88, (0, 2.6, 9.0)), (2.97, (0, 3.1, 8.0), .6), (3.12, (0, 3.0, 7.6)), (3.40, (0, 1.9, 8.1))],
         'pitch': [(.55, 0), (.78, 3), (1.05, -2), (1.45, -1), (2.88, -1), (2.99, 5, .6), (3.2, 2), (3.5, 0)],
         'chest': [(.5, -3), (.78, 0), (1.06, -5), (1.45, -4), (2.88, -4), (3.0, 3, .6), (3.2, 0), (3.5, -3)],
         'head': [(0, STAND['head']), (.24, (-12, 5, -4)), (.50, (-13, -5, 4)), (.76, (-10, 0, 0)), (1.05, (-31, 0, 0)), (1.12, (-31, 0, 0)), (1.31, (-20, 2, 2)), (1.50, (-24, 0, 0)), (2.88, (-24, 0, 0)), (3.0, (-6, 0, 0), .6), (3.18, (-9, 3, -3)), (3.5, STAND['head'])],
         'roll': [(0, 0), (.3, .8), (.6, -.8), (.9, 0)],
         'waist': [(.6, 0), (.84, 3), (1.14, -4), (1.55, -2), (2.92, -2), (3.08, 6), (3.35, -1), (3.6, 0)],
         'belly': [(.6, 2), (.9, -2), (1.2, 6), (1.6, 4), (2.92, 4), (3.10, -4), (3.4, 5), (3.7, 2)],
         'jaws': [(.62, 2), (.96, wide), (2.90, wide), (3.06, wide * .5), (3.3, 2)],
         'feel_l': [(1.0, (3.6, 3.0, 8.4)), (2.86, (3.6, 3.4, 8.6)), (3.02, (4.4, 5.2, 6.2)), (3.25, (3.8, 3.0, 7.0))],
         'feel_r': [(1.0, (-3.6, 3.0, 8.4)), (2.86, (-3.6, 3.4, 8.6)), (3.00, (-4.3, 5.6, 6.0)), (3.32, (-3.8, 3.2, 6.9))]}
    far = {'small': 1.0, 'medium': 1.25}[name]          # she comes a step nearer to it, and goes back again
    go = lambda f, there, back, up=.8: [(there, there + .13, (0, 0, f * far), up), (back, back + .13, (0, 0, 0), up)]  # noqa: E731
    steps = {'r3': go(1.8, .74, 3.08), 'l2': go(1.2, .78, 3.01), 'r1': go(.7, .88, 2.97), 'l3': go(1.5, .92, 3.26), 'r2': go(1.2, .98, 3.22), 'l1': go(.7, 1.08, 3.16)}
    plain = nm.mover(name, STAND, T, (3.72, STAND), None, steps)

    def meet(t):
        """What must be added so that her mouth is where its mouth is: a hair off it, and up along it in the one lick."""
        k = smooth((t - .80) / .24) * (1 - smooth((t - 2.87) / .09))
        if not k:
            return {}
        p = plain.pose(t)
        q = plain.a.model.world('head', MOUTH[name], p)
        g = grub(t)
        m, out = b.mouth(g), da.sub(b.mouth(g, -1), b.mouth(g))
        up = da.tr(fd.basis(b, 'head', g))[1]
        lick = track(t, (1.04, -.42), (1.12, -.42), (1.31, .34), (1.48, 0))
        off = track(t, (.80, .9), (1.04, .14), (1.31, .14), (1.48, .20))
        goal = own([v + o / .56 * off + u * lick * .6 for v, o, u in zip(m, out, up)])
        return {'jaw': tuple(k * (v - w) for v, w in zip(goal, (q[0], q[1], -q[2])))}
    w = carer(name, STAND, T, (3.72, STAND), None, steps, meet)

    def spot(t, d, off):
        q, n = skin(b, grub(t), d)
        return own([u + off * v * size for u, v in zip(q, n)])
    near_l, near_r = {'small': ((.95, .10, -.55), (-.95, .05, -.55)), 'medium': ((.95, .55, -.1), (-.95, .48, -.15))}[name]          # beside its mouth, as near as her jaws let them
    w.on_it, w.touch = spot, {
        'l': [(.13, .22, (.5, .9, -.5), (.75, .7, -.4)), (.40, .47, (.3, 1, -.2), (.6, .9, -.2)), (.68, .78, (.4, 1, .1), (.8, .7, -.1)), (1.02, 2.50, near_l, near_l), (2.57, 2.65, (.8, .6, -.4), (1, .3, -.4)), (2.76, 2.83, (.6, .9, -.2), (.9, .5, -.2))],
        'r': [(.24, .32, (-.4, 1, -.4), (-.7, .8, -.4)), (.55, .65, (-.3, 1, 0), (-.8, .7, 0)), (.90, .96, (-.6, .8, -.3), (-.9, .5, -.3)), (1.10, 2.60, near_r, near_r), (2.67, 2.75, (-.7, .8, -.3), (-1, .4, -.3))]}
    return nm.take(w, MEAL)


# --- an egg --------------------------------------------------------------------------------------------------------------------------
EGG = .42                                           # its size, as the queen lays it (driver_ants_queen.EGG)
R, LONG = 1.682 * EGG, 2.7185 * EGG                 # half as thick, half as long; stage units
CARRY = {'small': (0, 1.949, -7.2255), 'medium': (0, 2.5474, -8.3724)}  # the model's bone `carry`
HELD = {'small': 1.35, 'medium': .15}               # how far before that bone the middle of the egg is (her units): she has it by the near end, clear of her face
GRASP = {'small': 24, 'medium': 5}                  # how far open her jaws are round it


def egg_skin(name, middle, a, x, off):
    """A place on an egg that lies lengthwise before her (her own units): a from its near end -1 to its far end 1, x: how far round to her left (degrees from the top), off above the skin."""
    r, half = R / da.SIZE[name], LONG / da.SIZE[name]
    ring, x = r * math.sqrt(max(0.0, 1 - a * a)) + off, math.radians(x)
    return (middle[0] + ring * math.sin(x), middle[1] + ring * math.cos(x), middle[2] + half * a)


def egg_carry(name):
    """The head's part of walking with an egg: held high, and still, whatever the body does under it; the feelers curled in round it, and now and then one tip feels that it is there."""
    a = dc.Act(name)
    m = dc.Loop(a, 'walk')
    P, L = m.period, 8 * m.period
    x, y, z = CARRY[name]
    middle = (x, y, -z + HELD[name])
    # (when, on which part of the egg): the left one asks twice, the right one once, a while later
    asks = {'l': ((.16, .25, 48), (.25, .45, 40)), 'r': ((.66, .35, -46),)}

    def pose(t):
        tilt = sum(w * 1.2 * smooth((t / L - at + .06) / .05) * smooth((at + .07 - t / L) / .05) for s, w in (('l', 1), ('r', -1)) for at, *_ in asks[s])
        a.change = lambda kw: dict(kw, head=(m.g['head'] + 24.0, .8 * kw['head'][1] + tilt, 0), jaws=GRASP[name])           # she looks a hair to the side that asks; no nod of the walk in it
        p = m.pose(t + 2 * P)
        for s, w in (('l', 1), ('r', -1)):
            free = egg_skin(name, middle, .42 + .05 * math.sin(2 * math.pi * t / L + w), w * (64 + 5 * math.sin(4 * math.pi * t / L + 2 * w)), .75)
            for at, along, x in asks[s]:
                k = smooth((t / L - at + .045) / .035) * smooth((at + .045 - t / L) / .035)
                free = tuple(u + (v - u) * k for u, v in zip(free, egg_skin(name, middle, along, x, .05)))
            q = a.model.world('head', (free[0], free[1], -free[2]), p)
            dc.dw.Walk._reach(m, p, s, q, 0)
        return p
    return dc.Take(a, pose, L, True, fps=round(24 / P), only=dc.HEAD)


TURN = 3.5
LIES = {'small': 9.9, 'medium': 10.6}               # the middle of the egg, ahead of her middle (her own units)


def egg_turn(name):
    """She feels the egg, takes it up a little, rolls it over with her head and one front foot, lays it down, turns away as if done, and comes back to feel it once more."""
    k, size = dc.FIT[name][0], da.SIZE[name]
    r = R / size
    lies = (0.0, r, LIES[name])
    wide, shut = {'small': 40, 'medium': 26}[name], GRASP[name]

    def jaw(up=0.0, back=0.0, left=0.0, nose=-14.0):
        """The jaws where the egg is when it is that much up and back from where it lies (medium units)."""
        h, n = HELD[name], math.radians(nose)
        return tuple(v / k for v in (left * k, lies[1] + up * k - h * math.sin(n), lies[2] - back * k - h * math.cos(n)))
    T = {'jaw': [(0, STAND['jaw']), (.20, (.5, 1.9, 8.0)), (.44, (-.3, 2.5, 8.7)), (.66, jaw(1.3, 1.9)), (.86, jaw(), 1.4), (.94, jaw()), (1.16, jaw(2.3, 1.2, .3), .8), (1.30, jaw(2.0, 1.2, .3)), (1.54, jaw(2.3, 1.2, .1)), (1.84, jaw()), (1.93, jaw()),
                 (2.08, (0, 3.2, 8.0)), (2.36, (-4.3, 2.9, 7.0)), (2.52, (-4.3, 2.9, 7.0)), (2.74, (-.2, 2.9, 9.0)), (3.02, (.1, 2.7, 9.1)), (3.3, (0, 1.8, 8.3))],
         'pitch': [(.44, 0), (.66, 3), (.86, -3, 1.4), (.94, -3), (1.18, 4), (1.54, 4), (1.84, -3), (1.93, -3), (2.10, 2), (2.7, -1), (3.0, -1), (3.4, 0)],
         'chest': [(.44, -3), (.66, 1), (.86, -5, 1.4), (.94, -5), (1.18, 3), (1.54, 3), (1.84, -5), (1.93, -5), (2.10, 0), (2.72, -4), (3.0, -4), (3.4, -3)],
         'head': [(0, STAND['head']), (.20, (-13, 7, -5)), (.44, (-14, -6, 5)), (.66, (-8, 0, 0)), (.86, (-14, 0, 0), 1.4), (.94, (-14, 0, 0)), (1.18, (-4, 0, 17)), (1.28, (-4, 0, 18)), (1.52, (-4, 0, -20)), (1.62, (-5, 0, -20)), (1.84, (-14, 0, -20)), (1.93, (-14, 0, -20)),
                  (2.08, (-4, -6, -4)), (2.34, (0, -36, 0)), (2.54, (0, -36, 0)), (2.76, (-13, 4, -7)), (3.02, (-14, 3, -6)), (3.32, STAND['head'])],
         'twist': [(2.04, 0), (2.38, -13), (2.56, -13), (2.80, 1), (3.1, 0)],
         'roll': [(.92, 0), (1.14, 3), (1.5, 3), (1.74, 0)],
         'wag': [(2.10, 0), (2.42, 9), (2.60, 9), (2.9, -2), (3.2, 0)],
         'waist': [(.5, 0), (.90, 4), (1.22, -5), (1.6, -5), (1.90, 4), (2.16, -2), (2.8, 2), (3.3, 0)],
         'belly': [(.5, 2), (.94, 5), (1.26, -2), (1.6, 0), (1.94, 6), (2.2, 1), (2.8, 5), (3.35, 2)],
         'jaws': [(.42, 2), (.64, wide), (.78, wide), (.88, shut), (1.88, shut), (1.97, wide * .7), (2.10, wide * .6), (2.3, 2)],
         'feel_l': [(.70, (4.4, 4.2, 7.6)), (.95, (4.6, 5.0, 7.2)), (1.3, (4.8, 6.6, 7.6)), (1.86, (4.2, 4.4, 7.8)), (2.10, (3.2, 4.8, 8.8)), (2.34, (-2.3, 3.4, 8.6)), (2.50, (-2.3, 3.2, 8.6)), (3.1, (3.6, 3.2, 9.0))],
         'feel_r': [(.74, (-4.4, 4.0, 7.6)), (.95, (-4.6, 5.0, 7.2)), (1.3, (-5.0, 5.8, 7.2)), (1.86, (-4.2, 4.6, 7.6)), (2.02, (-5.0, 5.0, 8.4)), (2.26, (-7.2, 2.2, 6.0)), (2.36, (-7.4, .8, 5.6)), (2.54, (-7.4, .8, 5.6)), (2.84, (-4.4, 3.2, 8.0))]}
    low = lambda x, y, z, toe: ((x / k, y / k, z / k), toe)  # noqa: E731
    ex, ey, ez = 0.0, lies[1] + 2.1 * k, lies[2] - 1.2 * k - .25 * LONG / size            # the egg while she has it up; its near half
    foot = [(.95, None, 0), (1.11, *low(-(r + 1.5), ey - 1.4 * r, ez - 1.0, 5)), (1.24, *low(-(r * .82 + .25), ey - .75 * r, ez, 40)), (1.40, *low(-(r + .22), ey + .1 * r, ez, 45)), (1.54, *low(-(r * .8 + .2), ey + .8 * r, ez, 50)),
            (1.66, *low(-(r + 1.3), ey + .2 * r, ez - 1.2, 15)), (1.84, None, 0)]
    steps = {'l3': [(.70, .83, (0, 0, 1.3), .8), (3.02, 3.15, (0, 0, 0), .8)], 'r3': [(.83, .96, (0, 0, 1.1), .8), (3.14, 3.27, (0, 0, 0), .8)], 'l2': [(.74, .87, (.3, 0, .8), .8), (3.12, 3.25, (0, 0, 0), .8)], 'r2': [(2.14, 2.28, (-.8, 0, -.5), .9), (3.27, 3.40, (0, 0, 0), .8)], 'l1': [(2.24, 2.36, (-.7, 0, .5), .8), (2.74, 2.87, (0, 0, .4), .8), (3.32, 3.44, (0, 0, 0), .6)]}
    w = carer(name, STAND, T, (TURN - .04, STAND), {'r1': foot}, steps)
    w.on_it = lambda t, d, off: egg_skin(name, lies, d[0], d[1], off)
    w.touch = {'l': [(.12, .20, (-.8, 20), (-.55, 35)), (.38, .54, (-.75, 10), (-.2, 50))], 'r': [(.26, .34, (-.75, -30), (-.6, -10)), (.48, .60, (-.85, -20), (-.55, -45))]}
    w.touch['l'] += [(2.64, 2.72, (-.75, 25), (-.6, 15)), (2.86, 3.00, (-.75, 5), (-.35, 25))]
    w.lies = lies
    return nm.take(w, TURN, marks={'up': .88, 'go': 1.90})


WHO = {'feed_mouth': (feed_mouth, 'small', 'medium'), 'feed_mouth_grub': (feed_mouth_grub, 'grub'), 'egg_carry': (egg_carry, 'small', 'medium'), 'egg_turn': (egg_turn, 'small', 'medium')}
AIR = {'egg_turn': ('r1',)}


def sign_up(clips):
    global dc
    dc = nm.dc = clips
    for n, (f, *who) in WHO.items():
        clips.clip(n, *who)(f)
    clips.AIR.update(AIR)


# --- to look at them ---------------------------------------------------------------------------------------------------------------
class Egg(da.Body):
    """The egg of the pictures: held as the head had it when the jaws closed."""

    def __init__(self):
        super().__init__('egg', size=EGG)

    def put(self, m, r):
        return {'body': (da.euler(r), tuple(v / EGG - p for v, p in zip(m, self.pivot['body'])), (1, 1, 1))}


def egg_at(name, clip, take, t):
    """(its middle, its turn) on the stage at t."""
    a, head = take.ant, lambda p: (fd.basis(take.ant, 'head', p), take.ant.world('head', (0, 0, 0), p))
    if clip == 'egg_carry':
        r, o = head(take.full(t))
        x, y, z = CARRY[name]
        return [u + v * a.size for u, v in zip(o, da.app(r, (x, y, z - HELD[name])))], r
    lies = [take.worker.lies[0] * a.size, take.worker.lies[1] * a.size, -take.worker.lies[2] * a.size]
    if t < take.marks['up']:
        return lies, da.rot((0, 0, 0))
    r0, o0 = head(take.pose(take.marks['up']))
    r, o = head(take.pose(min(t, take.marks['go'])))
    turn = da.mul(r, da.tr(r0))
    return [u + v for u, v in zip(o, da.app(turn, da.sub(lies, o0)))], turn


def cast(name, clip):
    """(actors, the pose of each at t)."""
    take = dc.MAKERS[name, clip](name)
    a = take.ant
    a.at, a.yaw = (0.0, 0.0), 0.0
    if clip == 'feed_mouth':
        b = grub_by(name)
        return take, [a, b], lambda t: {a.label: take.pose(t), b.label: b.lie(**grub_words(t))}
    if clip == 'egg_carry':
        walk = dc.MAKERS[name, 'walk'](name)
        still = lambda p: (setattr(a, 'at', (0.0, 0.0)), setattr(a, 'yaw', 0.0), p)[2]  # noqa: E731    she walks on the spot
        take.full = lambda t: still({**walk.pose(t % walk.length), **take.pose(t)})
    else:
        take.full = take.pose
    e = Egg()
    return take, [a, e], lambda t: {a.label: take.full(t), 'egg': e.put(*egg_at(name, clip, take, t))}


def boxes(a, pose, bones=None):
    """Her cubes on the stage: (bone, middle, axes, half sizes)."""
    out = []
    for b, m in zip(a.data()['bones'], a.matrices(pose)):
        if bones and not b['name'].startswith(bones):
            continue
        for q in b['cubes']:
            c = [[m[k] * v[0] + m[3 + k] * v[1] + m[6 + k] * v[2] + m[9 + k] for k in range(3)] for v in q['c']]
            ax = [da.sub(c[4], c[0]), da.sub(c[2], c[0]), da.sub(c[1], c[0])]
            ln = [math.dist(v, (0, 0, 0)) or 1e-9 for v in ax]
            out.append((b['name'], [sum(v[k] for v in c) / 8 for k in range(3)], [[x / n for x in v] for v, n in zip(ax, ln)], [n / 2 for n in ln]))
    return out


def deep(p, q):
    """How far two boxes are in each other (stage units; 0: not)."""
    d, best = da.sub(q[1], p[1]), 9.0
    if math.dist(d, (0, 0, 0)) > math.dist(p[3], (0, 0, 0)) + math.dist(q[3], (0, 0, 0)):
        return 0.0
    for x in p[2] + q[2] + [da.cross(u, v) for u in p[2] for v in q[2]]:
        n = math.dist(x, (0, 0, 0))
        if n < 1e-4:
            continue
        r = sum(h * abs(sum(u * v for u, v in zip(e, x))) for o in (p, q) for e, h in zip(o[2], o[3]))
        best = min(best, (r - abs(sum(u * v for u, v in zip(d, x)))) / n)
        if best <= 0:
            return 0.0
    return best


def check(only=(), fps=60):
    """What eyes miss: feet that stand and slide, the floor, the ends, the mouths, bodies in each other, feelers that do not reach, joints that snap."""
    px = B / 16
    for who, clip in [(w, n) for n, (_, *all_) in WHO.items() for w in all_ if w != 'grub' and (not only or n in only)]:
        take, (a, other), pose = cast(who, clip)
        w, L = getattr(take, 'worker', None), take.length
        fewest, slide, low, low2, snap, reach, legs, prev, last = (6, 0), (0, ''), (9, 0, ''), (9, 0), {}, (0, 0, ''), {}, None, {}
        mouth, inn, up = [], {}, set()
        for i in range(round(L * fps) + 1):
            t = i / fps
            ps = pose(t)
            p, q = ps[a.label], ps[other.label]
            if w:
                w.pose(t)
                for k, v in w.missed.items():
                    legs[k] = max(abs(v), legs.get(k, 0))
                for k in da.LEGS:
                    at, on = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p), not w.lifted.get(k)
                    up |= set() if on else {k}
                    if on and last.get(k):
                        slide = max(slide, (math.dist(at, last[k]) / px, f'{k} {t:.2f}'))
                    last[k] = at if on else None
                fewest = min(fewest, (sum(v is not None for v in last.values()), round(t, 2)))
                for s in 'lr':
                    k, goal = w.laid(s, t)
                    if any(q[0] <= t <= q[1] for q in w.touch.get(s, ())):
                        tip = a.model.world(*w.tip[s], p)
                        reach = max(reach, (math.dist(tip, (goal[0], goal[1], -goal[2])) * a.size / px, round(t, 2), s))
            mine, its = boxes(a, p), boxes(other, q)
            for n, m, ax, h in mine:
                y = m[1] - sum(abs(e[1]) * v for e, v in zip(ax, h))
                low = min(low, (y / px, round(t, 2), n))
            low2 = min(low2, (min(m[1] - sum(abs(e[1]) * v for e, v in zip(ax, h)) for _, m, ax, h in its) / px, round(t, 2)))
            if i % 3 == 0:
                for u in mine:
                    for v in its:
                        d = deep(u, v) / px
                        if d > inn.get(u[0], (.02, 0))[0]:
                            inn[u[0]] = (round(d, 2), round(t, 2), v[0])
            if prev:
                for b in p:
                    r0, r1 = da.rot(prev[b][0]) if b in prev else da.rot((0, 0, 0)), da.rot(p[b][0])
                    ang = math.degrees(math.acos(max(-1, min(1, (sum(r0[x][y] * r1[x][y] for x in range(3) for y in range(3)) - 1) / 2))))
                    if ang > snap.get(b, (0, 0))[0]:
                        snap[b] = (round(ang, 1), round(t, 2))
            prev = p
            if clip == 'feed_mouth' and 1.05 <= t <= 2.86:
                mouth.append((math.dist(a.world('head', MOUTH[who], p), other.mouth(q)) / px, round(t, 2)))
        print(f'--- {clip} {who} {L:.2f} s   (all in sixteenths of a block)')
        print(f'  lowest of her {low[0]:.3f} at {low[1]} {low[2]}; of the other {low2[0]:.3f} at {low2[1]}')
        if w:
            stand = nm.mover(who, STAND, {}).pose(0.0)
            nm.dc = dc
            for word, t in (('first', 0.0), ('last', L)):
                e = take.pose(t)
                print(f'  {word} pose off STAND by at most {max(math.dist(a.world(b, a.pivot[b], e), a.world(b, a.pivot[b], stand)) for b in a.pivot) / px:.3f}', end=';')
            print(f'\n  a planted foot slides {slide[0]:.4f} a frame ({slide[1]}); fewest feet down {fewest}; feet up at some time {sorted(up)}; legs too short by {({k: round(v, 2) for k, v in legs.items()})} units')
            print(f'  a feeler misses its place by {reach[0]:.3f} at {reach[1]} {reach[2]}')
        if mouth:
            print(f'  mouth to mouth: {min(mouth)[0]:.3f} to {max(mouth)[0]:.3f} (at {max(mouth)[1]})')
        print('  in each other:', dict(sorted(inn.items(), key=lambda q: -q[1][0])[:7]))
        print('  fastest turns, degrees a frame:', dict(sorted(snap.items(), key=lambda q: -q[1][0])[:6]))
        made = take.clip()
        if mouth:
            g = dc.MAKERS['grub', 'feed_mouth_grub']('grub')
            c, e, lies = da.lab.Clip('x', made), da.lab.Clip('x', g.clip()), dc.MAKERS['grub', 'idle']('grub').pose(0.0)
            off = [math.dist(a.world('head', MOUTH[who], c.pose(t)), other.mouth(e.pose(t))) / px for t in [1.05 + .0173 * i for i in range(105)]]
            print(f'  as the game plays the two clips, mouth to mouth {min(off):.3f} to {max(off):.3f}; the grub begins and ends off its `idle` by',
                  [round(max(math.dist(other.world(b, other.pivot[b], e.pose(t)), other.world(b, other.pivot[b], lies)) for b in ('head', 'fold_0', 'fold_2', 'fold_4')) / px, 4) for t in (0, MEAL)])
        print(f'  keys {sum(len(c) for b in made["bones"].values() for c in b.values())}, off by {dc.fidelity(take, made)[0]:.3f} units; bones {len(made["bones"])}')


def main(argv):
    import driver_ant_clips as clips
    sign_up(clips)
    if argv[0] == 'check':
        return check(argv[1:])
    out, who, clip, *more = argv
    black = 'black' in more
    cams = next((m[5:].split(',') for m in more if m.startswith('cams=')), ['side', 'three'])
    more = [float(m) for m in more if m[0] in '.0123456789']
    take, actors, pose = cast(who, clip)
    n = int(more[0]) if more else 12
    a, b = more[1:3] if len(more) > 2 else (0.0, take.length)
    ts = [a + (b - a) * i / (n - 1) for i in range(n)]
    s_ = da.SIZE[who]
    at, near = (0, 2.2 * s_, -5.5 * s_), {'small': .30, 'medium': .40}[who]
    with da.stage(actors, cams=cams, near=near, at=at, size=(400, 300), black=black) as s:
        s.sheet([pose(u) for u in ts], out, cols=min(6, n), titles=None if black else [f'{clip} {u:.2f}' for u in ts])
    print(out)


if __name__ == '__main__':
    main(sys.argv[1:])
