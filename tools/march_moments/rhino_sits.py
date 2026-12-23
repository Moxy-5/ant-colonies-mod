"""A rhinoceros beetle trundles up the column, against the stream. The first small one runs into its face, everybody rushes it with open jaws, and it simply
sits down: plop, six legs in, feelers in. The jaws shut on nothing. A long look at a shiny box. The small one at its hind leg does not look long: she climbs it.

All places are thought in the beetle's own frame as it sits (rk.LOC: towards the camera, ahead) at the middle of the stage."""
import math

import _rhino as rk
import _rhino_ants as ra
import _rhino_climb as rc
import driver_ants as da

REASON = 'a feeler finds something big that walks and does not smell of home; what moves is attacked'
TRUE = ('Seen on army ants of America (Eciton, Labidus; Rettenmeyer 1961): they attack almost anything that moves; scarab beetles draw in their legs and stay motionless. True of beetles: legs and feelers are pressed '
        'to the body at a touch, in a moment (Saxena 1961). Borrowed: all of it, nobody has written this down for Dorylus. Invented: that it lasts just until the jaws are there, the flinch, the look.')
PLACE = 'stream'
IN = {'first': .28, 'left': .31, 'far': .31, 'hind': .28, 'back': .28, 'soldier': .25}
OUT = {}
SECONDS = 8.6
MEET, STOP = 1.95, 2.10                             # her feeler is on its face; it stands
RUSH, PLOP = 2.75, 3.72                             # her jaws open: everybody comes; it lets go of the ground
SNAP = 3.92                                         # the jaws that wanted a leg shut
marks = {'met': MEET, 'rush': RUSH, 'plop': PLOP, 'snap': SNAP}
track, ease, pulse, LOC, YAW = ra.track, ra.ease, ra.pulse, rk.LOC, rk.YAW


def sat(t, t0, order=('r1', 'l3', 'l1', 'r3', 'r2', 'l2')):
    """Sitting down at t0: first the feelers, then it drops, then the legs, one straight after the other."""
    k = {n: ease(t, t0 + .10 + .045 * i, t0 + .24 + .045 * i) for i, n in enumerate(order)}
    drop = min(1.0, max(0.0, (t - t0) / .13)) ** 2
    return {**k, 'feel_l': ease(t, t0 - .12, t0), 'feel_r': ease(t, t0 - .10, t0 + .02), 'head': ease(t, t0 + .02, t0 + .16), 'eyes': ease(t, t0 + .10, t0 + .22), 'body': drop}


class Beetle:
    def __init__(self):
        b = self.b = rk.Rhino()
        self.w = rk.Trundle(b, [(-2, 9.6, YAW + 6), (.9, 9.6, YAW - 3), (STOP - .55, 9.2, YAW), (STOP, 0, YAW), (99, 0, YAW)], SECONDS, (0, 0), STOP + .2)

    def pose(self, t):
        b = self.b
        x, z, yaw = self.w.place(t)
        b.at, b.yaw = (x, z), yaw
        o = self.w.body(t)
        look = pulse(t, STOP - .02, .10, .30)       # it runs into her: a nod, then it stands and thinks
        wait = ease(t, STOP + .1, STOP + .3) * (1 - ease(t, PLOP - .2, PLOP))
        think = track(t, [(2.3, 0.0), (2.5, 1.0), (2.72, 1.0), (2.9, -1.0), (3.2, -1.0), (3.4, 0.0)])
        settle = pulse(t, PLOP + .12, .03, .12)
        q = 2 * math.pi * t
        f = [10 * math.sin(q * .9), 12 * math.sin(q * .9 + 1.2)] if t < STOP else [16 * wait * math.sin(q * 1.5), 16 * wait * math.sin(q * 1.5 + 2)]
        return b.pose(up=o['up'] + .22 * settle, roll=o['roll'] + .8 * settle, yaw=o['yaw'], pitch=o['pitch'] - 1.6 * look, neck=(o['neck'][0] - 2 * look, o['neck'][1] + 3 * think, 0),
                      head=(o['head'][0] - 6 * look, o['head'][1] + 4 * think, 0), feelers=((f[0], 6), (f[1], 6)), spots=self.w.spots(t), tuck=sat(t, PLOP))


def flinch(t, at=PLOP + .13, much=1.0):
    return much * pulse(t, at + .02, .06, .34)


class Climber:
    """The small one at the hind leg: she walks up to its side and climbs (rhino_slip.py goes on with it)."""

    def __init__(self, goer):
        self.w, self.a, self.c = goer, goer.a, rc.Climb(ra.Loose('small', 'hind'))

    def pose(self, t):
        k = ease(t, rc.FROM, rc.FROM + .15)
        if k <= 0:
            return self.w.pose(t)
        p, a = self.w.pose(t), rc.stands(self.a)
        q = self.c.pose(t)
        p, self.a.at, self.a.yaw, self.a.lift = rc.blend(a, p, rc.stands(self.c.a), q, k)
        return p


def cast():
    L = {}
    F = {'small': ((26, 24, 10, 16),) * 2, 'medium': ((26, 26, 8, 20),) * 2, 'soldier': ((30, 30, 20, 22),) * 2}

    def seeker(kind, label, leg_at, u, reach, points, arrive, snap=SNAP, gape=34, look=0.0, seen=5.2, then=()):
        """She comes to a leg (its place l, f), jaws wide, shuts them where it was, flinches, and looks at it again."""
        n = math.hypot(*u)
        c = LOC(leg_at[0] + reach * u[0] / n, leg_at[1] + reach * u[1] / n)
        yaw = ra.facing(c, LOC(*leg_at))
        back = ra.ahead(c, yaw, -1.5 * da.SIZE[kind] / .45)

        def acts(t):
            fl = flinch(t)
            tip = track(t, [(seen, 0.0), (seen + .22, 1.0), (seen + 1.1, 1.0), (seen + 1.35, 0.0)])       # her head to one side: what is that?
            j = track(t, [(arrive - .45, 0), (arrive - .15, gape), (snap - .06, gape + 4), (snap, -4), (snap + .5, -4), (snap + .62, 14), (snap + .72, -3)])
            reachy = pulse(t, snap - .02, .09, .3)
            return dict(more=dict(jaws=j, pitch=5 * fl - 3 * reachy, slide=(0, 1.3 * reachy - 1.0 * fl), up=-.3 * fl, chest=(4 * fl, 0, 0), head=(10 * ease(t, arrive - .3, arrive) * (1 - ease(t, snap + .3, seen)) + 10 * fl, look * tip, 24 * tip),
                                  belly=(6 * fl, 0, 0)),
                        feelers=F[kind], feel=ease(t, arrive - .4, arrive - .1) * (1 - ease(t, 4.9, 5.2)))
        L[label] = ra.Goer(kind, label, [('in', arrive, [*points, c], yaw), ('step', PLOP + .22, PLOP + .50, (*back, yaw)), *then], SECONDS, acts)
        return c, yaw

    # the first one: straight down the stream into its face; she feels it, once, twice, and then she knows
    c = LOC(.6, 13.7)
    y0 = ra.facing(c, LOC(0, 0))
    hop = ra.ahead(c, y0, -1.9)

    def first(t):
        fl, hit = flinch(t, much=1.4), pulse(t, MEET, .06, .22)
        nose = LOC(1.3, 9.2, 3.6)
        on = max(pulse(t, MEET - .13, .13, .14), pulse(t, 2.30, .11, .16))
        low = LOC(.8, 9.3, 2.2)
        tap = max(pulse(t, 5.62, .10, .13), pulse(t, 5.96, .08, .12), pulse(t, 6.9, .1, .2))
        jaws = track(t, [(RUSH - .05, 0), (RUSH + .1, 40), (SNAP - .3, 40), (SNAP - .2, -4)])
        lean = ease(t, 5.2, 5.5)
        return dict(more=dict(jaws=jaws, pitch=9 * pulse(t, RUSH - .1, .15, .7) + 9 * fl - 2 * lean, slide=(0, -1.2 * hit - 1.2 * fl + 1.6 * lean), head=(12 * hit + 12 * fl + 6 * lean, 0, 0), chest=(5 * fl, 0, 0), belly=(-4 * fl, 0, 0)),
                    feelers=F['small'], feel=max(ease(t, 1.5, 1.8) * (1 - ease(t, 4.9, 5.2)), lean),
                    pat={'r': (nose if t < 4 else low, max(on, tap)), 'l': (LOC(-1.0, 9.2, 3.6) if t < 4 else LOC(-.6, 9.3, 2.4), pulse(t, 2.50, .11, .16))})
    L['first'] = ra.Goer('small', 'first', [('in', MEET, [(7.5, 34.0), c], y0), ('step', PLOP + .12, PLOP + .42, (*hop, y0)), ('step', 5.1, 5.45, (*ra.ahead(c, y0, -.6), y0))], SECONDS, first)
    seeker('medium', 'left', (7.2, 6.0), (.80, .62), 5.6, [LOC(24, 30), LOC(17, 17)], SNAP - .42, look=-20)
    seeker('medium', 'far', (-7.6, 1.5), (-1, .10), 5.6, [LOC(-20, 27), LOC(-17.5, 9)], SNAP - .30, look=16, seen=5.5)
    seeker('small', 'hind', (8.0, -7.6), (.92, -.40), 3.9, [LOC(26, 16), LOC(20, -4)], SNAP - .24, look=18, seen=99, then=[('step', 4.40, 4.96, rc.Climb(ra.Loose('small', 'hind')).START)])
    L['hind'] = Climber(L['hind'])
    seeker('small', 'back', (-7.4, -8.0), (-.80, -.60), 3.9, [LOC(-24, 12), LOC(-19, -6)], SNAP - .20, seen=6.2)
    # the soldier is late: she comes with open jaws, and there is nothing to bite
    s = LOC(-6.5, 24.5)
    ys = ra.facing(s, LOC(.5, 8))

    def big(t):
        k = track(t, [(6.6, 0.0), (6.95, 1.0), (7.75, 1.0), (8.1, 0.0)])
        return dict(more=dict(jaws=track(t, [(4.4, 0), (5.1, 34), (6.5, 34), (7.1, 4)]), pitch=4 * ease(t, 4.8, 5.4) * (1 - ease(t, 6.5, 7.0)), head=(6 * ease(t, 4.8, 5.4) - 8 * k, 8 * k, 14 * k)), feelers=F['soldier'], feel=ease(t, 4.6, 5.0))
    L['soldier'] = ra.Goer('soldier', 'soldier', [('in', 5.35, [(-4.0, 74.0), LOC(-12, 42), s], ys)], SECONDS, big)
    return L


def scene():
    b, L = Beetle(), cast()
    scene.cast = b, L
    return [b.b] + [w.a for w in L.values()], lambda t: {'rhino': b.pose(t), **{k: w.pose(t) for k, w in L.items()}}, SECONDS


def eye(t):
    return [{'from': [40, 26, 8], 'to': [0, 2, 1], 'fov': 34}, {'from': [-16, 44, 40], 'to': [0, 0, 2], 'fov': 34}]
