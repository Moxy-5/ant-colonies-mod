"""The end of the move, at the old nest: the last small one comes out with the last egg, feels for the others and finds nobody, looks back at the
dark hole, runs the wrong way, into the leg of the one soldier who has stayed; the soldier asks her, shuts her jaws, and they go together.

Everything is placed from the little one: her way is walked first, and the soldier is put where the egg's tip meets her left shin at BUMP. The soldier
stands on the -x side of the way. Both walk on ws.Mover's planted feet; what they do on top of the walk is in the tracks below."""
import math

import driver_ants as da
import driver_ants_care as care
import driver_ants_guard as gd
import driver_ants_walk as dw
import driver_ants_walks as ws

REASON = 'Her feelers find nobody where the stream was, and the only way she still knows is back to the hole; there a leg stands in the way.'
TRUE = ('Seen on driver ants: big ones stand beside the way with open jaws, outwards; all sizes carry; eggs go in the jaws; all are blind and know each other by '
        'touch. Borrowed from the American Eciton: the last ones run back a few centimetres, turn and run after the rest. Invented: that it is one '
        'worker with the last egg, how long she stands at the hole, that the soldier feels the egg too, shuts her jaws at it and goes at her side.')
PLACE = 'hole'
IN = {'small': .28, 'soldier': 0}
OUT = {'small': .25, 'soldier': .25}                # side by side, so the small one goes at the big one's speed, with three strides to each of hers

STOP, LEFT, RIGHT, NOBODY = 1.62, 1.95, 2.37, 2.70  # she brakes; feels to her left, to her right; nobody
TURN = 2.86                                         # round to the hole
STILL = 3.85                                        # and stands
RUN = 4.85
BUMP = 5.55
HEAD, EGG = 6.35, 6.78                              # the two touches
SHUT = 7.08                                         # the soldier's jaws begin to shut
DOWN = 7.46                                         # and she comes down
ROUND = 7.5                                         # the little one turns to the way
OFF, TROT, HURRY = 8.2, 8.87, 9.3                   # the soldier sets off; the little one falls in at her shoulder; both quicker
SECONDS = 10.4
marks = {'nobody': NOBODY, 'home': STILL, 'bump': BUMP, 'touch': HEAD, 'egg': EGG, 'shut': SHUT, 'off': OFF}

YAW = 24                                            # how far outwards the soldier faces at her post (her right)
SKEW = -49                                          # how far off the straight way back to the hole the little one runs
smooth, track = dw.smooth, gd.track


def ease(t, a, b):
    return smooth((t - a) / (b - a))


def pulse(t, a, up, down):
    """0, quickly to 1 at a + up, softly back to 0."""
    return ease(t, a, a + up) * (1 - ease(t, a + up, a + up + down))


class Acting(da.Ant):
    """An ant whose walk is changed on its way to the pose."""
    act = None

    def pose(self, **kw):
        return super().pose(**(self.act(kw) if self.act else kw))


class Mover(ws.Mover):
    """The shared mover with a hurry of its own."""
    quick = {}

    def _score(self, *a):
        self.fast.update(self.quick)
        super()._score(*a)


class Beside(Mover):
    quick = dict(period=.43 / 3, travel=6.2 / .45 / 3)  # three strides to each of the soldier's, at her speed


def feelers(p, angles):
    """angles: (left, right), each (up, outwards) of the inner half and (up, outwards) of the outer half."""
    for s, w, v in (('l', 1, angles[0]), ('r', -1, angles[1])):
        for n, (u, o) in ((1, v[:2]), (2, v[2:])):
            p[f'antenna_{da.SIDE[s]}_{n}'] = ((-u, -w * o, 0), (0, 0, 0), (1, 1, 1))


# --- the little one ----------------------------------------------------------------------------------------------------
class Little:
    def __init__(self):
        self.a = a = Acting('small')
        way = lambda t: SKEW * ease(t, RUN + .02, RUN + .30)  # noqa: E731
        clear = lambda t: -11 * ease(t, .1, .4) * (1 - ease(t, 1.0, 1.5))  # noqa: E731    round the soldier's hind foot, and she never notices
        out = ws.Mover(a, (0, 5, 0), [(0, 'hurry'), (STOP, 'stop'), (TURN, 'turn', -180)], clear, spin=52)
        x, z, yaw = out.path(RUN)
        back = ws.Mover(a, (x, z, yaw), [(RUN, 'hurry'), (BUMP - .02, 'stop')], way, brake=.22)
        x, z, yaw = back.path(HEAD)
        # she waits for the big one, and goes a little away from her feet
        off = Beside(a, (x, z, yaw), [(ROUND, 'turn', -360 - yaw), (TROT, 'walk'), (HURRY, 'hurry')], lambda t: -26 * pulse(t, TROT - .05, .25, .6), period=.22, travel=6.2 / .66 * .22 / .45, spin=48)
        self.parts = [(out, STILL + .7), (back, HEAD - .3), (off, 99)]
        self.egg = care.Egg()

    def body(self, t):
        """What she does on top of her walk: (body lines to add, head to add)."""
        T = lambda *k: track(t, k)  # noqa: E731
        jolt = pulse(t, BUMP - .02, .06, .3)
        crouch = pulse(t, RUN - .17, .11, .12)
        zero = (0, 0, 0)
        add = dict(
            up=T((STOP + .1, 0), (LEFT, .55), (NOBODY, .5), (TURN, .1), (STILL, 0), (STILL + .4, .8), (RUN - .2, .8), (RUN, 0), (BUMP + .4, -.35), (HEAD - .25, -.35), (HEAD + .1, .1), (EGG, .5), (ROUND, 0)) - .7 * crouch,
            pitch=T((STOP + .1, 0), (LEFT, 5), (NOBODY, 3), (TURN, 0), (STILL, 0), (STILL + .4, 11), (RUN - .2, 11), (RUN, 0), (EGG - .15, 0), (EGG + .1, 5), (ROUND, 0)) - 3 * crouch + 7 * jolt,
            chest=T((STOP + .2, zero), (LEFT, (2, 13, 0)), (LEFT + .14, (2, 13, 0)), (RIGHT, (2, -14, 0)), (RIGHT + .14, (2, -14, 0)), (NOBODY, zero), (STILL, zero), (STILL + .4, (4, 0, 0)), (RUN - .2, (4, 0, 0)), (RUN, zero)),
            head=T((STOP + .22, zero), (LEFT + .05, (0, 24, 5)), (LEFT + .18, (0, 24, 5)), (RIGHT + .05, (0, -26, -5)), (RIGHT + .18, (0, -26, -5)), (NOBODY + .04, (-9, 0, 0)), (TURN + .1, (-7, 0, 0)),
                   (STILL, zero), (STILL + .45, (0, 5, 0)), (RUN - .2, (0, 5, 0)), (RUN, zero), (BUMP + .35, (-3, 0, 0)), (HEAD - .1, (-4, 0, 0)), (EGG, (3, 0, 0)), (ROUND, zero),
                   (ROUND + 1.0, zero), (ROUND + 1.12, (3, -10, 0)), (TROT + .1, (0, -8, 0)), (TROT + .5, zero)),
            waist=T((STOP + .1, zero), (LEFT + .08, (0, -7, 0)), (RIGHT + .08, (0, 7, 0)), (NOBODY + .1, zero), (STILL, zero), (STILL + .5, (3, 0, 0)), (RUN - .15, (3, 0, 0)), (RUN + .1, zero)),
            belly=T((STOP + .1, zero), (LEFT + .12, (3, -8, 0)), (RIGHT + .12, (3, 8, 0)), (NOBODY + .15, (6, 0, 0)), (TURN + .1, zero), (STILL, zero), (STILL + .55, (4, 0, 0)), (RUN - .12, (4, 0, 0)), (RUN + .12, zero),
                    (BUMP + .3, (7, 0, 0)), (HEAD, (7, 0, 0)), (EGG + .2, zero)))
        add['head'] = (add['head'][0] + 8 * jolt, *add['head'][1:])
        add['waist'] = (add['waist'][0] - 11 * jolt, *add['waist'][1:])
        add['slide'] = (0, -1.5 * track(t, [(BUMP - .02, 0), (BUMP + .07, 1), (BUMP + .3, .75), (HEAD - .35, .75), (HEAD, .42), (ROUND, .42), (ROUND + .5, 0)]))
        # standing before the hole she has one foot up, and forgets it there
        paw = T((STILL + .12, zero), (STILL + .32, (.1, 2.5, 1.0)), (RUN - .3, (.1, 2.2, .9)), (RUN - .14, zero))
        add['feet'] = {'r1': paw}
        return add

    def feel(self, t, beats, going):
        """Her feelers' angles. Walking they tap by turns; standing each has its own story."""
        tap = lambda k: (12 * math.sin(2 * math.pi * (beats + k)), 5 * math.cos(2 * math.pi * (beats + k)))  # noqa: E731
        w = 2 * math.pi
        idle = lambda f, a: math.sin(w * f * t + a) * (1 - going)  # noqa: E731
        lay = (-12, 14, -26, 0)
        T = lambda *k: track(t, k)  # noqa: E731
        l = T((STOP + .1, lay), (LEFT - .06, (6, 46, -22, 26)), (LEFT + .04, (-16, 52, -40, 26)), (LEFT + .16, (8, 40, -14, 20)), (RIGHT, (10, 22, 0, 4)), (NOBODY, (-26, 12, -34, 4)), (TURN + .1, (-22, 12, -30, 0)), (TURN + .5, lay),
              (STILL + .1, lay), (STILL + .5, (48, 8, 40, 2)), (RUN - .28, (48, 8, 40, 2)), (RUN - .1, lay), (BUMP - .02, lay), (BUMP + .05, (26, 40, 20, 26)), (BUMP + .5, (16, 40, 4, 22)), (HEAD - .1, (16, 40, 4, 22)),
              (HEAD + .25, (8, 30, -8, 16)), (ROUND + .3, lay))
        r = T((STOP + .1, lay), (LEFT, (10, 20, 0, 4)), (RIGHT - .06, (6, 46, -22, 26)), (RIGHT + .04, (-16, 54, -40, 26)), (RIGHT + .16, (8, 42, -14, 20)), (NOBODY + .06, (-30, 14, -34, 4)), (TURN + .1, (-26, 14, -30, 0)), (TURN + .5, lay),
              (STILL + .1, lay), (STILL + .55, (-34, 34, -30, 14)), (RUN - .24, (-34, 34, -30, 14)), (RUN - .1, lay), (BUMP - .02, lay), (BUMP + .05, (24, 42, 22, 30)), (BUMP + .5, (12, 44, 6, 26)), (HEAD, (12, 44, 6, 26)),
              (HEAD + .3, (4, 34, -10, 14)), (ROUND + .3, lay), (ROUND + .95, lay), (ROUND + 1.1, (4, 52, -16, 30)), (TROT + .1, (4, 48, -16, 26)), (TROT + .5, lay))
        out = []
        for v, k in ((l, 0), (r, .5)):
            u, o = tap(k)
            q = idle(1.9 + k, 5 * k)
            quiet = 1 - .75 * ease(t, STILL, STILL + .5) * (1 - ease(t, RUN - .2, RUN)) - ease(t, BUMP, BUMP + .02) * (1 - ease(t, HEAD, EGG))
            out.append((v[0] + going * u + 3 * q * quiet, v[1] + going * o + 2 * q * quiet, v[2] + going * .8 * u + 4 * q * quiet, v[3]))
        return out

    def pose(self, t):
        m = next(m for m, end in self.parts if t < end)
        add = self.body(t)

        def act(kw):
            kw = dict(kw)
            kw['head'] = (kw['head'][0] * .4 + 23, .7 * kw['head'][1], 0)     # held high, as egg_carry holds it
            for k, v in add.items():
                if k == 'feet':
                    kw[k] = {f: tuple(p + q for p, q in zip(d, v.get(f, (0, 0, 0)))) for f, d in kw[k].items()}
                else:
                    kw[k] = tuple(p + q for p, q in zip(kw[k], v)) if isinstance(v, tuple) else kw.get(k, 0) + v
            kw['jaws'] = care.GRASP['small']
            return kw
        self.a.act = act
        p = m.pose(t)
        self.missed = dict(self.a.missed)
        feelers(p, self.feel(t, m.strides(t), m.at('amp', t)))
        self.mover = m
        return p

    def held(self, p):
        """The egg in her jaws: (its middle, its axes) on the stage; it is put there."""
        x, y, z = care.CARRY['small']
        mid = self.a.world('head', (x, y, z - care.HELD['small']), p)
        o = self.a.world('head', (0, 0, 0), p)
        r = da.tr([da.mk.unit(da.sub(self.a.world('head', e, p), o)) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])
        e, q = self.egg, self.egg.pivot['body']     # it is turned with her, so that its own turn stays small
        e.yaw = self.a.yaw
        c, n = math.cos(math.radians(e.yaw)), math.sin(math.radians(e.yaw))
        e.at = (mid[0] - (q[0] * c + q[2] * n) * e.size, mid[2] - (q[2] * c - q[0] * n) * e.size)
        e.lift = mid[1] - q[1] * e.size
        own = da.mul([[c, 0, -n], [0, 1, 0], [n, 0, c]], r)
        return mid, r, {'body': (da.euler(own), (0, 0, 0), (1, 1, 1))}


# --- the soldier -------------------------------------------------------------------------------------------------------
UP = dict(pitch=18, up=.5, chest=(6, 0, 0), head=(0, 0, 0), waist=(-15, 0, 0), belly=(9, 0, 0), yaw=0.0, roll=0.0, slide=(0, 0))      # the guard's hold
BENT = dict(pitch=8, up=0.0, chest=(-3, 17, 0), head=(-11, 24, 4), waist=(-7, -5, 0), belly=(10, -4, 0), yaw=7.0, roll=-2.0, slide=(.8, 1.0))
SHIN = (6.1, 1.7, 5.7)                              # where the egg meets her left front leg (to her left, up, ahead)


class Soldier:
    def __init__(self, tip):
        self.a = Acting('soldier')
        a = math.radians(YAW)
        at = (tip[0] - SHIN[0] * math.cos(a) + SHIN[2] * math.sin(a), tip[2] + SHIN[0] * math.sin(a) + SHIN[2] * math.cos(a))
        self.m = ws.Mover(self.a, (*at, 0), [(OFF, 'walk'), (HURRY, 'hurry')], lambda t: YAW * (1 - ease(t, OFF - .05, OFF + 2.0)), wide=0.0)
        self.touches = None

    def act(self, t):
        bend = [ease(t, BUMP + .22 + d, BUMP + .74 + d) for d in (0, .07)]
        home = [ease(t, DOWN + d, DOWN + d + long) for d, long in ((0, .8), (.12, .85))]           # the body first, the head a beat later
        breath = math.sin(2 * math.pi * t / 1.8)
        jolt = pulse(t, BUMP, .07, .34)
        jaws = track(t, [(SHUT, 38), (SHUT + .34, 27), (SHUT + .5, 26), (SHUT + 1.15, -22)])      # slowly, with a rest in it
        nod = pulse(t, DOWN + .6, .2, .35)
        zero = (0, 0, 0)
        # one front foot has come to the ground again: the evening was long
        l1 = track(t, [(.55, (1.6, 1.7, -1.8)), (.85, (1.2, 1.1, -.4)), (1.05, (.9, 0, .5)), (DOWN + .72, (.9, 0, .5)), (DOWN + .84, (.4, .8, .25)), (DOWN + .96, zero)])
        r1 = track(t, [(BUMP + .5, (-1.6, 1.7, 1.1)), (BUMP + .8, (-1.0, .8, .9)), (HEAD, (-1.0, .8, .9)), (DOWN, (-1.0, .8, .9)), (DOWN + .3, (-.9, 0, .5)), (DOWN + .5, (-.9, 0, .5)), (DOWN + .62, (-.4, .8, .25)), (DOWN + .74, zero)])

        def act(kw):
            out = dict(kw)
            for k in UP:
                late = k in ('chest', 'head')
                mix = lambda a, b, u: tuple(p + (q - p) * u for p, q in zip(a, b)) if isinstance(a, tuple) else a + (b - a) * u  # noqa: E731
                out[k] = mix(mix(UP[k], BENT[k], bend[late]), kw.get(k, 0.0), home[late])
            rest = 1 - home[0]
            draw = ease(t, HEAD + .08, EGG) * rest      # her head goes back and up a little, to make room for the feeler on the egg
            out['slide'] = (out['slide'][0] - .5 * draw, out['slide'][1] - 1.1 * draw)
            out['head'] = (out['head'][0] + 6 * draw, *out['head'][1:])
            out['roll'] += -1.6 * jolt
            out['yaw'] += -1.5 * jolt
            out['head'] = (out['head'][0] - 4 * nod, *out['head'][1:])
            out['belly'] = (out['belly'][0] + 2.4 * breath * rest, *out['belly'][1:])
            out['waist'] = (out['waist'][0] + 1.2 * breath * rest, *out['waist'][1:])
            out['jaws'] = jaws
            out['feet'] = {k: tuple(p + q for p, q in zip(v, {'l1': l1, 'r1': r1}.get(k, zero))) for k, v in kw['feet'].items()}
            return out
        return act

    def feel(self, t):
        """Free: high and still in the hold, as at her post; stopped by the bump; down again with her."""
        w = 2 * math.pi / 1.8
        s = 1 - ease(t, BUMP, BUMP + .08)
        high = (26 + 2 * s * math.sin(w * t), 22 + 2 * s * math.cos(w * t), 20, 22)
        ask = track(t, [(BUMP + .1, high), (BUMP + .5, (6, 34, -4, 20)), (EGG + .4, (6, 34, -4, 20)), (DOWN + .5, (-2, 18, -18, 6))])
        other = track(t, [(BUMP + .1, high), (BUMP + .6, (20, 30, 8, 24)), (DOWN + .1, (20, 30, 8, 24)), (DOWN + .9, (-2, 16, -18, 6))])
        return [ask, other]

    def to_her(self, q):
        a, dx, dz = math.radians(self.a.yaw), q[0] - self.a.at[0], q[2] - self.a.at[1]
        return dx * math.cos(a) - dz * math.sin(a), q[1], dx * math.sin(a) + dz * math.cos(a)

    def pose(self, t, spots):
        """spots: (on the little one's head, on the egg), as they are now."""
        self.a.act = self.act(t)
        p = self.m.pose(t)
        self.missed = dict(self.a.missed)
        walk = {k: p[k] for k in p if k.startswith('antenna')}
        feelers(p, self.feel(t))
        k = ease(t, OFF - .5, OFF - .05)
        if k:
            for b, (r, q, s) in walk.items():
                p[b] = (gd.mix(p[b][0], r, k), q, s)
        # the left one: over her, on her head, over to the egg, along it, and away
        on = ease(t, HEAD - .42, HEAD) * (1 - ease(t, EGG + .24, EGG + .6))
        if on:
            over = ease(t, HEAD + .1, EGG)
            head, egg = spots(ease(t, EGG, EGG + .2))
            q = [a + (b - a) * over for a, b in zip(head, egg)]
            q[1] += .9 * math.sin(math.pi * over) + 1.3 * (1 - on)
            free = {b: p[b] for b in walk}
            tip = self.a.model.world(*self.m.tip['l'], p)
            goal = [a + (b - a) * on for a, b in zip(tip, self.to_her(q))]
            self.m._reach(p, 'l', goal, 0)
            self.gap = math.dist(self.a.model.world(*self.m.tip['l'], p), goal)
            j = min(1.0, 3 * on)
            for b in free:
                p[b] = (gd.mix(free[b][0], p[b][0], j), *p[b][1:])
        return p


def scene():
    global _eye
    w = Little()
    p = w.pose(BUMP)
    mid, r, _ = w.held(p)
    s = Soldier([m - v[2] * care.LONG for m, v in zip(mid, r)])

    def pose_at(t):
        p = w.pose(t)
        mid, r, egg = w.held(p)
        brow = [gd.forehead(w.a, p, .15)[i] + (.2, .22, 0)[i] * (i == 1) for i in range(3)]

        def spots(u):
            along = .25 - .7 * u                    # from its near half out towards its tip
            ring = care.R * math.sqrt(1 - along * along) + .15
            return brow, [m + v[1] * ring - v[2] * care.LONG * -along for m, v in zip(mid, r)]
        return {'small': p, 'soldier': s.pose(t, spots), 'egg': egg}
    pose_at.little, pose_at.soldier = w, s

    def middle(t):                                  # between the two, nearer to the little one
        ks = []
        for d in (-.6, -.3, 0, .3, .6):
            u = min(SECONDS, max(0, t + d))
            (x, z, _), (X, Z, _) = next(m for m, end in w.parts if u < end).path(u), s.m.path(u)
            ks.append((.62 * x + .38 * X, .62 * z + .38 * (Z - 5)))
        return sum(k[0] for k in ks) / 5, sum(k[1] for k in ks) / 5

    def eye_(t):
        x, z = middle(t)
        return [{'from': [x + 30, 17, z - 34], 'to': [x, 1.8, z], 'fov': 27}, {'from': [x + 27, 10, z + 15], 'to': [x, 1.8, z], 'fov': 30}]
    _eye = eye_
    return [w.a, s.a, w.egg], pose_at, SECONDS


_eye = None


def eye(t):
    """Two near cameras for the picture sheets and the film: from before them, and from the side of the hole."""
    return _eye(t)
