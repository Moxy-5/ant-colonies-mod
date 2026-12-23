"""The armored ground cricket stands in the raid's way and does not run. Spines to the front, a snap for the first one, a prick for the one who tries the shield; the small
ones find its legs, and it squirts them full of yellow blood. They wipe their feelers, a ring of ants keeps its distance, and the cricket cleans itself as if it were all
over. Then a soldier comes, looks it over, walks round behind it and climbs up where it cannot bite. It squirts again, but upwards that falls short; her jaws close in the
seam behind the shield, the small ones are back on the legs, and it goes down.

As in cricket_caught.py everything is thought in the cricket's own place: (to its left, ahead) in stage units; ahead is where the raid comes from, its left is where the camera is."""
import math
import random

import _armored as ar
import cricket_caught as cc
import driver_ants as da
import driver_ants_guard as gd
import driver_ants_walks as ws
from _armored_ants import LOC, Climb, Fighter, Spray, ease, looks, mix, pulse, track

REASON = 'the front of a raid meets an armored cricket, which does not run'
TRUE = ('Seen on armored ground crickets (Acanthoplus discoidalis): held by the legs from the side it squirts blood from its joints in about 62 of 100 attacks, some 4 cm far, and can turn and '
        'bite; seized from above it squirts in about 86 of 100, but only about 1 cm far, and cannot turn to bite; males shriek when seized; it cleans itself carefully afterwards '
        '(Bateman and Fleming 2009). Seen on driver ants: prey is taken in a crowd and held by the legs, soldiers have the long shearing jaws (Gotwald 1974). Ants wipe their '
        'feelers with the front legs. Invented: how ants deal with it at all, the ring, that the soldier walks round it and bites the seam behind the shield, all timing.')
PLACE = 'stream'
IN, OUT = {}, {}
SECONDS = 23.0
HANDS = 5

STIFF, HUNKER, SNAP1, SNAP2, PRICK = .92, 1.22, 1.62, 2.16, 3.02
HELD_W, HELD_E, HELD_A, HELD_F = 3.55, 3.80, 3.95, 4.15
TUG1 = (4.30, 4.66, 4.98)
SQUIRT = 5.42
PROUD, DARE, WASH = 7.0, 7.75, 8.75
SEES, SNAP3 = 10.35, 11.25
ROUND, CLIMB, BUCK, SHORT = 11.75, 15.35, 16.75, 16.95
BITE = 17.75
B_B, B_E, B_D, B_A, B_F = 18.62, 18.80, 18.92, 19.02, 19.10
TUG2 = (19.40, 19.86, 20.30)
QUIET = 21.7
marks = {'hunkers': HUNKER, 'snaps': SNAP1, 'pricked': PRICK, 'first leg': HELD_W, 'squirts': SQUIRT, 'cleans itself': WASH, 'sees the soldier': SEES, 'round it': ROUND, 'climbs': CLIMB,
         'squirts short': SHORT, 'bite': BITE, 'legs again': B_B, 'down': TUG2[2], 'still': QUIET}
S = ar.S
ZERO = (0, 0, 0)
W2 = 2 * math.pi


def T(t, *keys):
    return track(t, keys)


# --- the cricket -------------------------------------------------------------------------------------------------------
class Cricket:
    """body(): where its trunk is; foot(): where each foot is (left, up, ahead); pose(). A foot stands on its spot, steps when told, or is where a jaw has it."""

    def __init__(self):
        self.a = ar.whole()
        self.rest = {k: (v[0] * S, 0.0, -v[2] * S) for k, v in self.a.tiptoe.items()}
        R = self.rest
        self.steps = {k: [] for k in ar.LEGS}
        # it plants itself wider as it hunkers, and again before the soldier; it shuffles round after her
        wide = {k: (v[0] * 1.16, 0, v[2] * 1.06 + (.5 if k[1] == '1' else 0)) for k, v in R.items()}
        for i, k in enumerate(('l1', 'r1', 'l2', 'r2')):
            self.steps[k] += [(1.02 + .05 * i, 1.20 + .05 * i, wide[k])]
        for i, k in enumerate(('r1', 'l2', 'r2', 'l1')):             # after the squirt: it shakes itself and stands up in its own good time
            self.steps[k] += [(6.55 + .16 * i, 6.75 + .16 * i, R[k])]
        for i, k in enumerate(('l1', 'r1', 'l2', 'r2')):
            self.steps[k] += [(SEES + .04 * i, SEES + .18 + .04 * i, wide[k])]
        turn = -math.radians(13)

        def round_(p, a):
            return p[0] * math.cos(a) + p[2] * math.sin(a), 0, -p[0] * math.sin(a) + p[2] * math.cos(a)
        self.turned = {k: round_(wide[k], turn) for k in R}
        for i, k in enumerate(('l1', 'r2', 'l3', 'r1', 'l2', 'r3')):
            self.steps[k] += [(12.35 + .13 * i, 12.55 + .13 * i, self.turned[k])]
        U = self.turned
        out = lambda k, l, f, y=.5: (U[k][0] + l, y, U[k][2] + f)  # noqa: E731
        z = lambda p, q, v, up=0.0: tuple(a + (b - a) * v + (up if i == 1 else 0) for i, (a, b) in enumerate(zip(p, q)))  # noqa: E731

        def first(k, on, way, far=1.0):
            """Held for the first time: three pulls, and each time the cricket takes its foot back."""
            u = lambda v, y: (wide[k][0] + way[0] * v, y, wide[k][2] + way[1] * v)  # noqa: E731
            keys = [(on, u(0, 0))]
            for s, v in zip(TUG1, (1.1, 1.5, 1.8)):
                if s > on + .1:
                    keys += [(s - .12, u(.25 * far, .15)), (s, u(v * far, .7)), (s + .15, u(.35 * v * far, .3))]
            return keys + [(SQUIRT - .06, u(.2, .1))]

        def last(k, on, end):
            a, m = U[k], 1.0
            return [(on, a), (TUG2[0] - .1, z(a, end, .06, .1)), (TUG2[0], z(a, end, .5, .8)), (TUG2[0] + .16, z(a, end, .36, .4)), (TUG2[1] - .1, z(a, end, .4, .3)), (TUG2[1], z(a, end, .85, .7)),
                    (TUG2[1] + .16, z(a, end, .7, .4)), (TUG2[2], z(a, end, m, .5)), (21.0, z(a, end, m, .45)), (QUIET, (end[0], .2, end[2]))]
        self.grips = {'l2': [(HELD_W, SQUIRT, first('l2', HELD_W, (.98, .1))), (B_B, 99, last('l2', B_B, out('l2', 3.1, .3)))],
                      'l3': [(HELD_E, SQUIRT, first('l3', HELD_E, (.75, -.66))), (B_E, 99, last('l3', B_E, out('l3', 2.9, -2.9)))],
                      'r1': [(HELD_A, SQUIRT, first('r1', HELD_A, (-.75, .66))), (B_A, 99, last('r1', B_A, out('r1', -2.3, 1.2)))],
                      'r2': [(HELD_F, SQUIRT, first('r2', HELD_F, (-1, 0))), (B_F, 99, last('r2', B_F, out('r2', -3.0, 0)))],
                      'l1': [(B_D, 99, last('l1', B_D, out('l1', 2.2, 1.6)))]}
        self.loose = {'r3': out('r3', -2.4, -2.6, 0)}

    def body(self, t):
        """(to the left, ahead, turn to its left): stage units, degrees."""
        tug1 = [pulse(t, s - .1, .1, .22) for s in TUG1]
        f = (T(t, (.7, 0), (STIFF, -.35), (HUNKER, -.2)) + 1.25 * pulse(t, SNAP1 - .09, .09, .22) + .9 * pulse(t, SNAP2 - .09, .09, .22) + 1.0 * pulse(t, DARE - .09, .09, .22)
             + 1.35 * pulse(t, SNAP3 - .09, .09, .24) + .9 * pulse(t, SNAP3 + .33, .08, .22) - .5 * pulse(t, SQUIRT, .06, .3) + T(t, (BUCK - .2, 0), (BUCK, .7), (BUCK + .3, .2), (BITE, .2), (BITE + .07, 1.0), (BITE + .5, .5), (TUG2[2], .1)))
        l = .45 * tug1[0] + .15 * tug1[1] + .5 * tug1[2] - .35 * pulse(t, TUG1[1] + .16, .08, .16) + .5 * pulse(t, SNAP2 - .09, .09, .22)
        l += .35 * pulse(t, TUG2[0] - .08, .1, .2) - .4 * pulse(t, TUG2[1] - .08, .1, .2) + .15 * pulse(t, TUG2[2] - .08, .1, .2)
        turn = (T(t, (1.95, 0), (SNAP2, 9), (2.5, 8), (3.3, 2), (4.7, 3), (4.94, 13), (5.12, 13), (SQUIRT, 4), (6.6, 0), (DARE - .15, 0), (DARE, 7), (8.1, 5), (8.5, 0), (SEES, 0), (SEES + .3, 1), (12.35, 1), (13.1, -13)) + 3 * tug1[0] - 4 * tug1[1]
                + 5 * pulse(t, BUCK - .1, .1, .2) - 6 * pulse(t, BUCK + .2, .1, .2) + 4 * pulse(t, BUCK + .5, .1, .2) + 4 * pulse(t, TUG2[0] - .08, .1, .25) - 4 * pulse(t, TUG2[1] - .08, .1, .25))
        return l, f, turn

    def put(self, t):
        l, f, turn = self.body(t)
        self.a.at, self.a.yaw = LOC(l, f), cc.YAW - turn

    def foot(self, k, t):
        q = self.rest[k]
        for t0, t1, to in self.steps[k]:
            if t > t0:
                v = min(1, (t - t0) / (t1 - t0))
                q = mix(q, to, ws.smooth(v))
                q = (q[0], q[1] + 1.1 * math.sin(math.pi * v), q[2])
        for on, off, keys in self.grips.get(k, ()):
            if on <= t:
                g = track(t, keys)
                q = g if t < off else mix(g, q, ease(t, off, off + .16))
        if k in self.loose:                         # nobody has this one: it scratches at the ground, ever weaker, and is left lying
            q = mix(q, self.loose[k], ease(t, BITE + .2, TUG2[2]))
            for i, (s, w) in enumerate(((BITE + .12, 1), (18.35, 1), (18.75, .9), (19.2, .9), (19.62, .7), (20.05, .6), (20.7, .35))):
                q = tuple(a + b for a, b in zip(q, (v * w * pulse(t, s, .09, .17) for v in (-.6, 1.3, 1.4 if i % 2 else -.8))))
        # the free ones give a start with the buck and the bite
        if k in ('l1', 'r1') and BUCK - .2 < t < B_D:
            q = (q[0], q[1] + 1.7 * pulse(t, BUCK - .02, .1, .2) + 1.3 * pulse(t, BITE + .02 + (.1 if k == 'l1' else 0), .07, .2), q[2])
        return q

    def pose(self, t):
        self.put(t)
        a = self.a
        calm = 1 - ease(t, .74, STIFF)
        breath = math.sin(W2 * .8 * t) * (calm + ease(t, 7.2, 7.9) * (1 - ease(t, SEES - .1, SEES))) + .5 * math.sin(W2 * 2.6 * t) * ease(t, 2.4, 3) * (1 - ease(t, 6.4, 7.2)) + .4 * math.sin(W2 * 2.2 * t) * ease(t, 11, 11.5) * (1 - ease(t, BUCK - .2, BUCK))
        shriek = ease(t, SQUIRT, SQUIRT + .06) * (1 - ease(t, SQUIRT + .55, SQUIRT + .75)) + ease(t, BITE, BITE + .05) * (1 - ease(t, 18.5, 19.1)) * .9
        shiver = shriek * math.sin(W2 * 15 * t)
        dead = ease(t, TUG2[2] + .1, QUIET)
        tugs = [pulse(t, s - .1, .1, .22) for s in TUG1]
        up = T(t, (.74, 0), (STIFF, .9), (1.06, .9), (HUNKER - .02, -3.0), (HUNKER + .10, -2.4), (SNAP1 - .1, -2.7), (SNAP1, -1.7), (SNAP1 + .25, -2.5), (SNAP2 - .1, -2.7), (SNAP2, -1.8), (SNAP2 + .25, -2.5), (4.2, -2.3), (5.05, -2.2), (SQUIRT - .06, -2.8), (SQUIRT + .06, -1.2),
               (SQUIRT + .5, -1.4), (6.4, -1.9), (PROUD + .25, .7), (DARE - .1, .3), (DARE, .9), (8.4, .3), (SEES - .02, .2), (SEES + .08, .7), (SEES + .3, -2.9), (SEES + .42, -2.4), (SNAP3 - .1, -2.8), (SNAP3, -1.6), (SNAP3 + .25, -2.5), (CLIMB, -2.3), (CLIMB + .5, -2.7),
               (16.4, -3.0), (BUCK - .12, -3.3), (BUCK, -1.2), (BUCK + .16, -2.6), (BUCK + .30, -1.6), (BUCK + .5, -2.8), (BITE - .02, -2.7), (BITE + .05, -3.6), (BITE + .22, -2.2), (TUG2[0] - .1, -2.4), (TUG2[0], -3.0), (TUG2[1] - .1, -2.9), (TUG2[1], -3.4), (TUG2[2] - .1, -3.3), (TUG2[2] + .04, -3.85), (TUG2[2] + .2, -3.6), (QUIET, -3.7))
        up += .16 * breath + .10 * shiver - .5 * tugs[0] - .5 * tugs[2]
        pitch = T(t, (.74, 0), (STIFF, 4), (HUNKER, -7), (SNAP1 - .1, -9), (SNAP1, -1), (SNAP1 + .25, -7), (SNAP2 - .1, -9), (SNAP2, -1), (SNAP2 + .25, -7), (4.6, -5), (SQUIRT - .06, -5), (SQUIRT + .08, 5), (6.4, -2), (PROUD + .25, 5), (8.4, 2), (SEES, 2), (SEES + .3, -7), (SNAP3 - .1, -9), (SNAP3, 0), (SNAP3 + .25, -7),
                  (CLIMB, -5), (16.3, 5), (BUCK - .12, 6), (BUCK, -13), (BUCK + .16, -4), (BUCK + .30, -11), (BUCK + .5, 1), (BITE - .02, 1), (BITE + .07, 11), (BITE + .5, 5), (TUG2[0], 2), (TUG2[1], 1), (TUG2[2], 3), (QUIET, 3))
        roll = T(t, (TUG1[0] - .1, 0), (TUG1[0], -5), (TUG1[0] + .2, 1), (TUG1[1], 4), (TUG1[1] + .2, 0), (TUG1[2], -7), (SQUIRT, 0), (CLIMB + .3, 0), (CLIMB + .5, 3), (16.1, -3), (BUCK - .1, 0), (BUCK + .08, 6), (BUCK + .28, -7), (BUCK + .5, 0), (BITE, 0), (TUG2[0], -5), (TUG2[0] + .2, 0), (TUG2[1], 6), (TUG2[1] + .2, 1), (TUG2[2], -2), (QUIET, 2))
        roll += 1.6 * shiver + 5 * math.sin(W2 * 6.5 * t) * pulse(t, 6.42, .1, .35)        # it shakes the wet off
        # where it looks: at whoever is nearest its face; round after the soldier as far as a neck will go
        head = (T(t, (.74, 2), (STIFF, 8), (HUNKER, 9), (SNAP1 - .1, 12), (SNAP1, 2), (SNAP1 + .25, 9), (4.7, 6), (4.94, 2), (SQUIRT, 4), (SQUIRT + .1, 18), (6.0, 14), (6.6, 2), (PROUD + .3, 8), (WASH - .1, 6), (WASH + .15, -6), (SEES - .05, -6), (SEES + .08, 14), (SEES + .3, 10), (SNAP3, 3), (SNAP3 + .25, 10), (15.8, 6),
                  (BUCK, -2), (BITE - .02, 4), (BITE + .06, 24), (18.6, 18), (TUG2[1], 8), (QUIET, -4)) - 5 * pulse(t, SNAP2 - .02, .05, .2),
                T(t, (1.9, 0), (SNAP2, 20), (2.55, 16), (3.4, 26), (4.5, 24), (4.94, 34), (5.2, 32), (SQUIRT, 10), (6.4, 0), (PROUD, 0), (PROUD + .3, 20), (DARE - .15, 20), (DARE, 24), (8.05, 18), (8.4, -14), (WASH, 6), (SEES - .05, 6), (SEES + .1, 0), (ROUND, 0), (12.5, -24), (13.4, -34), (14.6, -34), (15.3, -8), (15.8, 22), (16.3, -20), (BUCK, 0), (BUCK + .2, 15), (BUCK + .45, -15), (BITE, 0), (QUIET, 6)) + 5 * shiver,
                T(t, (PROUD, 0), (PROUD + .3, -6), (WASH, 0), (WASH + .2, -9), (SEES - .05, -9), (SEES + .05, 0), (QUIET, -4)))
        snap = lambda s, big=34: T(t, (s - .28, 0), (s - .10, big), (s - .02, big), (s + .03, -4), (s + .16, 0), (s + .2, 0)) if s - .3 < t < s + .2 else 0.0  # noqa: E731
        jaws = (T(t, (.9, 0), (HUNKER, 12), (6.2, 10), (6.8, 2), (SEES, 2), (SEES + .3, 14), (BUCK, 12), (BITE, 8), (QUIET, 9)) + sum(snap(s) for s in (SNAP1, SNAP2, SNAP2 + .5, 4.96, DARE, SNAP3, SNAP3 + .42, BUCK + .05, BUCK + .5)) + 26 * min(1, shriek) + 3 * shiver
                + 9 * abs(math.sin(W2 * 2.1 * t)) * ease(t, WASH + .2, WASH + .4) * (1 - ease(t, SEES - .1, SEES)))
        # feelers: slow sweeps while calm, flat back when it hunkers, whipping while it is held; they sink at last one after the other
        sweep = lambda n, b: math.sin(W2 * n * t + b)  # noqa: E731
        free = calm + ease(t, PROUD, PROUD + .4) * (1 - ease(t, SEES - .05, SEES))
        whip = ease(t, 3.7, 4.2) * (1 - ease(t, SQUIRT, 6.0)) + ease(t, 15.6, 16.0) * (1 - ease(t, BITE, BITE + .1)) + .7 * ease(t, 18.0, 18.3) * (1 - ease(t, 20.0, 20.8))
        ask = ease(t, ROUND + .4, 13.2) * (1 - ease(t, 15.8, 16.2))          # they feel backwards for her
        both = T(t, (.74, (-8, 0, 6)), (STIFF, (24, 6, -14)), (HUNKER, (40, 16, -14)), (3.4, (36, 22, -10)), (SQUIRT, (30, 30, 0)), (SQUIRT + .1, (52, 30, -24)), (6.4, (40, 26, -10)), (PROUD + .3, (12, 6, 0)), (SEES - .05, (6, 4, 2)), (SEES + .06, (30, 8, -14)), (SEES + .35, (42, 16, -16)), (15.8, (38, 26, -6)),
                 (BITE - .02, (34, 30, -4)), (BITE + .06, (56, 24, -26)), (18.6, (44, 30, -16)), (TUG2[2], (20, 40, 6)), (QUIET, (-16, 46, 20)))
        fl, fr = ((both[0] + 9 * free * sweep(n, b) + 9 * whip * sweep(2.4 + .3 * n, b), both[1] + 8 * free * sweep(n * .8, b + 1) + 8 * whip * sweep(1.9, b), both[2] + 6 * free * sweep(n, b - 1) - 8 * whip * sweep(2.4, b - .7)) for n, b in ((.55, 0.0), (.62, 2.0)))
        away = ease(t, 11.95, 12.2) * (1 - ease(t, 13.35, 13.85))            # she goes by close: it draws the feeler on her side out of her way
        fr = mix(mix(fr, (52, 74, 10), ask), (10, -14, 2), away)
        fl = mix(fl, (50, 58, 0), .6 * ask)
        fl = (fl[0] - 12 * ease(t, 20.6, 21.2) * (1 - dead), *fl[1:])
        wash = ease(t, WASH, WASH + .3) * (1 - ease(t, SEES + .02, SEES + .16))
        stroke = .5 - .5 * math.cos(W2 * 1.15 * (t - WASH - .3)) if t > WASH + .3 else 0.0
        fl = mix(fl, (-62 + 10 * stroke, -14, 34 + 30 * stroke), wash)                     # the feeler bent down through its own mouth
        belly = (T(t, (.74, 0), (STIFF, -4), (HUNKER, 4), (SQUIRT - .3, 3), (SQUIRT - .06, 13), (SQUIRT + .08, -7), (6.4, 2), (PROUD + .3, -3), (SEES, -3), (SEES + .3, 4), (16.2, 5), (BUCK - .1, 10), (BUCK, -6), (BUCK + .5, 5), (BITE + .06, -9), (18.8, 2), (QUIET, 3)) + 1.8 * breath,
                 -4 * tugs[0] + 4 * tugs[1] - 5 * tugs[2] + 7 * pulse(t, BUCK, .1, .16) - 8 * pulse(t, BUCK + .2, .1, .2) - 5 * pulse(t, TUG2[0] - .08, .1, .2) + 5 * pulse(t, TUG2[1] - .08, .1, .2), 0)
        tips = {k: LOC(q[0], q[2], q[1]) for k in ar.LEGS for q in [self.foot(k, t)]}
        kw = dict(up=up, pitch=pitch, roll=roll, head=head, jaws=jaws, belly=belly, feelers=(fl, fr), tips=tips)
        p = a.pose(**kw)
        if wash:                                    # its front foot holds the feeler down and is drawn along it
            q = a.world('antenna_l1', (1.15, 9.4, -14.2 - 2.6 * stroke), p)
            k = 'l1'
            tips[k] = mix(tips[k], (q[0], q[1] - .3, q[2]), wash)
            p = a.pose(**dict(kw, tips=tips, poles={k: (1.0, .5, .25)}))
        self.missed = dict(a.missed)
        return p


# --- the ants ----------------------------------------------------------------------------------------------------------
REACH = {'small': 3.0, 'medium': 5.0}


class Scene:
    def __init__(self):
        c = self.c = Cricket()
        self.now = None
        self.cp = {}
        self.blood = Spray()
        H = 2 * math.pi

        def tip(k):
            """Where on a leg it is held: near the end."""
            n = f'leg_{k}_tarsus'
            q = next(b for b in c.a.bones if b['name'] == n)['cubes'][0]
            w = 1 if k[0] == 'l' else 0
            pt = (q['origin'][0] + q['size'][0] * (.25 if w else .75), q['origin'][1] + q['size'][1] * .5, q['origin'][2] + q['size'][2] * .5)
            return lambda t: c.a.world(n, pt, self.at(t))
        self.tip = tip

        def by(kind, k, t, way, lean=0.0):
            """Where she stands (left, ahead) when her jaws are at the end of leg k and she pulls along `way`."""
            n = math.hypot(*way)
            f = c.foot(k, t)
            far = REACH[kind] + lean * da.SIZE[kind]
            return f[0] + way[0] / n * far, f[2] + way[1] / n * far

        def face(way):
            return cc.towards(tuple(-v for v in LOC(*way)))
        wW, wE, wA, wF = (.98, .1), (.75, -.66), (-.75, .66), (-1, 0)
        s0 = SQUIRT + .06
        # the one who gets it full in the face
        a1 = by('small', 'l2', HELD_W, wW)
        w1 = (17.4, 2.6)
        self.W = Fighter('small', 'wiper', [(None, 2.05, [(9, 40), (13.5, 16), (14.0, 6.5)], looks((14, 6.5), (3, 1))), (2.45, HELD_W - .03, [(12.4, 2.2), a1], face(wW)),
                                            (4.32, 4.46, by('small', 'l2', TUG1[0], wW, .5), .5), (s0 + .02, s0 + .62, (15.6, 1.5), 3), (s0 + .66, s0 + 1.02, [(16.8, 2.2), w1], looks(w1, (13, 14))),
                                            (17.30, 17.86, [(20.4, -1.6)], looks((20.4, -1.6), (6, 2)))],
                         [(HELD_W, s0, tip('l2'))], tugs=TUG1,
                         words=dict(head=[(s0, ZERO), (s0 + .06, (20, 8, 10)), (s0 + .3, (-6, -16, -8)), (s0 + .42, (-4, 16, 8)), (s0 + .54, (-4, -14, -6)), (s0 + .7, (-12, 6, 0)), (s0 + 1.05, ZERO)],
                                    pitch=[(s0, 0), (s0 + .07, 15), (s0 + .3, 2), (s0 + .6, -3), (s0 + 1, 0)], roll=[(s0, 0), (s0 + .2, 9), (s0 + .45, -8), (s0 + .75, 0)], belly=[(s0, ZERO), (s0 + .08, (-10, 0, 0)), (s0 + .4, (8, 0, 0)), (s0 + 1, ZERO)]),
                         fee=[(2.05, 2.5, ((20, 14, 6, 8), (24, 18, 10, 6))), (s0, s0 + 1.1, ((-20, 40, -30, 10), (34, 48, 20, 16)))],
                         clips=[(s0 + 1.08, 'groom_antenna_both', 0, 11.25, 1.06), (18.9, 'groom_antenna_l', .3, 5.4, 1.12)])
        # the one at the hind leg on the near side
        e0 = SQUIRT + .12
        e1 = (13.6, -12.6)
        self.E = Fighter('small', 'small_e', [(None, 2.72, [(16, 44), (19, 14), (18.6, -2), (15.5, -9.2)], looks((15.5, -9.2), (6, -8))), (3.05, HELD_E - .03, [(12.6, -11.2), by('small', 'l3', HELD_E, wE)], face(wE)),
                                              (4.32, 4.46, by('small', 'l3', TUG1[0], wE, .5), .5), (e0, e0 + .5, e1, 2.5), (18.36, B_E - .03, [by('small', 'l3', B_E, (.72, -.69))], face((.72, -.69))),
                                              (TUG2[0] + .04, TUG2[0] + .2, by('small', 'l3', TUG2[0] + .1, (.72, -.69), .5), .5), (TUG2[1] + .04, TUG2[1] + .2, by('small', 'l3', TUG2[1] + .1, (.72, -.69), .5), .5), (TUG2[2] + .04, TUG2[2] + .2, by('small', 'l3', TUG2[2] + .1, (.72, -.69), .3), .5)],
                         [(HELD_E, e0, tip('l3')), (B_E, 99, tip('l3'))], tugs=TUG1 + TUG2,
                         words=dict(head=[(e0, ZERO), (e0 + .06, (14, -8, -8)), (e0 + .3, (-6, 14, 8)), (e0 + .44, (-4, -12, -8)), (e0 + .7, ZERO)], pitch=[(e0, 0), (e0 + .07, 10), (e0 + .4, 0)]),
                         fee=[(e0, e0 + .62, ((30, 44, 20, 16), (-10, 40, -20, 10)))], clips=[(e0 + .62, 'groom_antenna_r', .2, 5.5, 1.35)])
        # the first of all: straight up to its face
        a0 = SQUIRT + .16
        a2, a3 = (6.4, 16.2), (-10.6, 13.4)
        self.A = Fighter('small', 'small_a', [(None, .84, [(.8, 40), (1.2, 20), (1.0, 13.8)], looks((1.0, 13.8), (0, 0))), (SNAP1 + .01, SNAP1 + .26, (1.2, 17.6), 1.5), (2.0, HELD_A - .03, [(-6.5, 16.6), (-10.8, 11.8), by('small', 'r1', HELD_A, wA)], face(wA)),
                                              (4.32, 4.46, by('small', 'r1', TUG1[0], wA, .5), .5), (a0, a0 + .5, a3, 2.5), (a0 + .54, a0 + 1.3, [(-16, 17.4), (-23.0, 17.6)], looks((-23.0, 17.6), (-4, 4))), (18.1, B_A - .03, [(-14.5, 13.6), by('small', 'r1', B_A, (-.7, .7))], face((-.7, .7))),
                                              (TUG2[0] + .04, TUG2[0] + .2, by('small', 'r1', TUG2[0] + .1, (-.7, .7), .5), .5), (TUG2[1] + .04, TUG2[1] + .2, by('small', 'r1', TUG2[1] + .1, (-.7, .7), .5), .5)],
                         [(HELD_A, a0, tip('r1')), (B_A, 99, tip('r1'))], tugs=TUG1 + TUG2,
                         words=dict(head=[(SNAP1 - .02, ZERO), (SNAP1 + .05, (16, 0, 0)), (SNAP1 + .35, (4, 0, 0)), (2.4, ZERO), (a0, ZERO), (a0 + .06, (14, 8, 8)), (a0 + .3, (-6, -14, -8)), (a0 + .6, ZERO)],
                                    pitch=[(SNAP1 - .02, 0), (SNAP1 + .05, 14), (SNAP1 + .3, 0), (a0, 0), (a0 + .07, 10), (a0 + .4, 0)], belly=[(SNAP1 - .02, ZERO), (SNAP1 + .05, (-12, 0, 0)), (SNAP1 + .4, ZERO)]),
                         fee=[(.72, SNAP1, ((16, 8, 4, 4), (18, 12, 6, 6))), (SNAP1, 2.45, ((44, 26, 26, 20), (40, 30, 24, 22))), (a0, a0 + .62, ((-10, 40, -20, 10), (30, 44, 20, 16)))], clips=[(a0 + 1.34, 'groom_antenna_l', .2, 5.5, 1.2)])
        # the medium one who tries the shield
        b0, b1, b2 = (9.4, 10.6), (9.3, -.2), (14.2, 10.6)
        spine = lambda t: c.a.world('shield', (5.9, 11.6, -4.4), self.at(t))  # noqa: E731
        self.B = Fighter('medium', 'medium_b', [(None, 1.98, [(5, 46), (9.5, 20), b0], looks(b0, (1, 5))), (SNAP2 + .02, SNAP2 + .30, (12.0, 12.6), 1), (2.50, 2.86, [(11.6, 9.0), (9.7, 6.6)], looks((9.7, 6.6), (2.6, 2.4))),
                                                (PRICK + .02, PRICK + .32, (12.9, 9.0), 1), (3.6, 4.0, (14.0, 10.2), 1), (7.2, 7.62, [(12.6, 9.4), (10.6, 8.6)], looks((10.6, 8.6), (1, 5))), (DARE + .02, DARE + .34, b2, 1.5),
                                                (17.98, B_B - .03, [(15.2, 7.0), by('medium', 'l2', B_B, (.99, .13))], face((.99, .13))),
                                                (TUG2[0] + .04, TUG2[0] + .22, by('medium', 'l2', TUG2[0] + .1, (.99, .13), .6), .5), (TUG2[1] + .04, TUG2[1] + .22, by('medium', 'l2', TUG2[1] + .1, (.99, .13), .6), .5), (TUG2[2] + .04, TUG2[2] + .24, by('medium', 'l2', TUG2[2] + .1, (.99, .13), .5), .5)],
                         [(B_B, 99, tip('l2'))], tugs=TUG2,
                         words=dict(head=[(1.9, ZERO), (SNAP2, (4, 0, 0)), (SNAP2 + .08, (18, 0, 0)), (2.5, ZERO), (2.86, (14, 0, 0)), (PRICK - .02, (13, 0, 0)), (PRICK + .06, (26, 8, 10)), (PRICK + .26, (-4, -20, -12)), (PRICK + .38, (-4, 18, 10)), (PRICK + .5, (-4, -14, -8)), (PRICK + .75, ZERO),
                                          (DARE, ZERO), (DARE + .07, (16, 0, 0)), (DARE + .4, ZERO)],
                                    jaws=[(2.7, 0), (2.9, 30), (PRICK - .03, 30), (PRICK + .03, 6), (PRICK + .1, 30), (PRICK + .5, 0)], pitch=[(SNAP2, 0), (SNAP2 + .08, 13), (SNAP2 + .35, 0), (2.7, 0), (2.92, 9), (PRICK, 7), (PRICK + .07, 17), (PRICK + .4, 0), (DARE, 0), (DARE + .07, 12), (DARE + .4, 0)],
                                    up=[(2.7, 0), (2.92, 1.3), (PRICK, 1.0), (PRICK + .3, 0)], belly=[(PRICK, ZERO), (PRICK + .07, (-12, 0, 0)), (PRICK + .5, ZERO)], slide=[(PRICK - .18, (0, 0)), (PRICK - .01, (0, 1.3)), (PRICK + .1, (0, -.6)), (PRICK + .35, (0, 0))]),
                         fee=[(SNAP2 + .02, 2.6, ((44, 26, 26, 20), (40, 30, 24, 22))), (PRICK + .02, 3.6, ((50, 34, 30, 20), (46, 38, 28, 22))), (4.4, 7.2, ((22, 12, 4, 4), (26, 18, 8, 8))), (DARE + .02, 8.6, ((44, 26, 26, 20), (40, 30, 24, 22))), (8.8, 17.9, ((20, 10, 4, 6), (24, 16, 6, 10)))],
                         touch=[(2.72, .12, 'r', spine), (2.86, .12, 'l', spine)])
        # another medium one, who stands before it, makes room for the soldier, and takes the front leg at last
        d0, d1 = (3.6, 19.8), (8.8, 17.6)
        self.D = Fighter('medium', 'medium_d', [(None, 3.3, [(-3, 60), (0, 34), d0], looks(d0, (0, 4))), (9.02, 9.45, d1, 1.5), (18.12, B_D - .03, [(8.9, 13.6), by('medium', 'l1', B_D, (.62, .78))], face((.62, .78))),
                                                (TUG2[0] + .04, TUG2[0] + .22, by('medium', 'l1', TUG2[0] + .1, (.62, .78), .6), .5), (TUG2[1] + .04, TUG2[1] + .22, by('medium', 'l1', TUG2[1] + .1, (.62, .78), .6), .5)],
                         [(B_D, 99, tip('l1'))], tugs=TUG2, words=dict(head=[(8.8, ZERO), (9.0, (6, -12, 0)), (9.4, ZERO)]),
                         fee=[(3.0, 8.8, ((24, 12, 6, 6), (22, 16, 4, 10))), (8.85, 9.6, ((40, 30, 24, 22), (44, 26, 26, 20))), (10.3, 18.0, ((18, 10, 4, 6), (24, 16, 6, 10)))])
        f0, f1 = SQUIRT + .10, (-24.8, 3.4)
        self.F = Fighter('small', 'small_f', [(None, 3.35, [(-10, 50), (-17, 24), (-17.4, 8.0)], looks((-17.4, 8), (-6, 2))), (3.62, HELD_F - .03, [(-13.6, 3.4), by('small', 'r2', HELD_F, wF)], face(wF)), (4.70, 4.84, by('small', 'r2', TUG1[1], wF, .5), .5), (f0, f0 + .6, f1, 3),
                                              (18.4, B_F - .03, [(-14, 2.6), by('small', 'r2', B_F, wF)], face(wF)), (TUG2[0] + .04, TUG2[0] + .2, by('small', 'r2', TUG2[0] + .1, wF, .5), .5), (TUG2[1] + .04, TUG2[1] + .2, by('small', 'r2', TUG2[1] + .1, wF, .5), .5)],
                         [(HELD_F, f0, tip('r2')), (B_F, 99, tip('r2'))], tugs=TUG1 + TUG2, words=dict(head=[(f0, ZERO), (f0 + .06, (14, 8, 8)), (f0 + .3, (-6, -14, -8)), (f0 + .6, ZERO)]),
                         fee=[(f0, f0 + .7, ((30, 44, 20, 16), (-10, 40, -20, 10)))], clips=[(f0 + .72, 'groom_antenna_r', .2, 5.5, 1.1)])
        g1 = (24.0, 16.5)
        self.G = Fighter('small', 'small_g', [(None, 6.3, [(12, 50), (19, 28), g1], looks(g1, (0, 2)))], fee=[(6.4, 25, ((20, 12, 6, 8), (24, 18, 8, 6)))])
        self.soldier(H)
        self.who = [self.W, self.E, self.A, self.B, self.D, self.F, self.G]
        self.squirts()
        self.actors = [c.a] + [w.a for w in self.who] + [self.so.a] + [d[0] for d in self.blood.drops]

    def at(self, t):
        """The cricket's pose at t (and it is in its place)."""
        k = round(t, 5)
        if self.now != k:
            self.now, self.cp = k, self.c.pose(t)
        return self.cp

    # --- the soldier -----------------------------------------------------------------------------------------------------
    def soldier(self, H):
        c = self.c
        stop, back = (-1.6, 23.6), (1.2, -21.2)
        head = looks(back, (.2, 0))
        head += 360 * round((looks(stop, (0, 0)) + 200 - head) / 360)
        self.so = Fighter('soldier', 'soldier', [(None, 10.25, [(-7, 60), (-3.5, 40), stop], looks(stop, (0, 3))), (ROUND, CLIMB - .08, [(-9.5, 17.0), (-14.6, 7.0), (-14.6, -7.0), (-9.6, -18.6), (-2.6, -23.4), back], looks(back, (.6, 0)))],
                          words=dict(pitch=[(10.3, 0), (10.75, 9), (11.6, 8), (ROUND + .1, 0)], up=[(10.3, 0), (10.75, 1.0), (11.6, 1.0), (ROUND + .1, 0)], jaws=[(10.3, 0), (10.8, 26), (SNAP3 + .5, 26), (ROUND + .2, 0)],
                                     head=[(10.4, ZERO), (10.7, (6, 9, 0)), (11.05, (2, -9, 0)), (11.4, (8, 0, 0)), (ROUND, ZERO), (12.3, (4, 16, 0)), (14.6, (4, 16, 0)), (15.2, ZERO)]),
                          fee=[(10.35, ROUND + .1, ((10, 14, -12, 6), (14, 10, -8, 10))), (12.0, 15.0, ((12, 50, -6, 22), (16, 14, -4, 6)))])
        t0 = CLIMB
        ab = lambda x, y, z: (lambda t: c.a.world('abdomen', (x, y, z), self.at(t)))  # noqa: E731
        soil = lambda l, f: (lambda t: LOC(l, f, 0.0))  # noqa: E731
        e = 18.2
        spots = {'l1': [(t0 + .10, t0 + .42, ab(2.9, 10.9, 11.4)), (t0 + .84, t0 + 1.12, ab(3.0, 12.0, 6.4))], 'r1': [(t0 + .30, t0 + .62, ab(-2.9, 10.9, 11.4)), (t0 + 1.02, t0 + 1.30, ab(-3.0, 12.0, 6.4))],
                 'l2': [(t0 + .22, t0 + .44, soil(5.6, -14.8)), (t0 + .72, t0 + 1.0, ab(4.0, 10.6, 12.0))], 'r2': [(t0 + .44, t0 + .66, soil(-5.0, -14.8)), (t0 + .92, t0 + 1.20, ab(-4.0, 10.6, 12.0))],
                 'l3': [(t0 + .34, t0 + .56, soil(4.6, -21.4)), (t0 + 1.12, t0 + 1.36, soil(5.0, -16.6))], 'r3': [(t0 + .54, t0 + .78, soil(-4.2, -21.4)), (t0 + 1.30, t0 + 1.54, soil(-4.6, -16.6))]}
        a0 = self.so.m.path(t0)
        s0 = cc.AT(a0[0], a0[1])

        def path(t):
            f = T(t, (t0, s0[1]), (t0 + .40, -17.6), (t0 + .9, -14.0), (t0 + 1.35, -11.2), (BITE - .5, -11.0), (BITE - .12, -11.9), (BITE, -10.4), (99, -10.4))
            l = T(t, (t0, s0[0]), (t0 + .6, .5), (t0 + 1.3, .1))
            bl, _, turn = c.body(t)
            on = ease(t, t0 + .9, t0 + 1.4)
            k = ease(t, t0, t0 + .8)
            want = cc.YAW - .6 * on * turn
            want = a0[2] + ((want - a0[2] + 180) % 360 - 180)
            return (*LOC(l + .8 * on * bl, f), a0[2] + (want - a0[2]) * k)

        def words(t):
            ride = ease(t, t0 + .9, t0 + 1.4)
            buck = pulse(t, BUCK - .1, .1, .2) - .7 * pulse(t, BUCK + .08, .08, .14) + .8 * pulse(t, BUCK + .2, .1, .22)
            rear, bite = T(t, (BITE - .55, 0), (BITE - .16, 1), (BITE - .09, 1), (BITE, 0)), ease(t, BITE - .09, BITE)
            saw = ease(t, BITE + .15, BITE + .3) * (1 - ease(t, 20.6, 21.2)) * math.sin(W2 * 2.7 * t)
            down = T(t, (TUG2[0] - .1, 0), (TUG2[2], 1.0))
            breath = math.sin(W2 * t / 1.7)
            tall = T(t, (t0, .5), (t0 + .4, 2.0), (t0 + .75, 3.4), (t0 + 1.3, 5.3), (e, 5.1), (e + 2.2, 4.2))
            flick = 12 * pulse(t, SHORT + .22, .06, .2)
            lift = T(t, (SHORT - .30, 0), (SHORT - .12, 1), (SHORT + .34, 1), (SHORT + .60, 0))           # out of its reach; she looks down at it
            return dict(up=tall + .8 * buck + 1.2 * rear + 1.5 * lift, pitch=5 * lift + T(t, (t0, 0), (t0 + .4, 15), (t0 + .9, 19), (t0 + 1.35, 10), (99, 10)) + 5 * buck + 8 * rear - 7 * bite, roll=T(t, (BUCK - .1, 0), (BUCK + .1, -6), (BUCK + .3, 7), (BUCK + .55, 0)) + 1.2 * saw,
                        chest=(T(t, (t0, 0), (t0 + .5, -4), (t0 + 1.3, -6)) + 5 * rear - 3 * bite, 1.5 * saw, 0), head=(T(t, (t0, 4), (t0 + .4, -6), (t0 + 1.3, -12)) + 8 * rear - 15 * bite + 2 * buck + 9 * lift, 4 * saw + 10 * T(t, (t0 + 1.3, 0), (t0 + 1.5, 1), (t0 + 1.75, -1), (BUCK + .5, 0)), 3 * saw),
                        jaws=T(t, (BITE - .6, 6), (BITE - .2, 27), (BITE - .06, 27), (BITE + .02, 2), (BITE + .12, -3)), waist=(T(t, (t0, 0), (t0 + .5, -10), (t0 + 1.35, -16), (99, -14)) - 5 * rear + 4 * bite, -1.5 * saw, 0),
                        belly=(T(t, (t0, 0), (t0 + 1.3, 8), (99, 8)) + 6 * rear + 1.6 * breath * ride + 4 * bite - 3 * down, -2 * saw, 0),
                        fe=((22 + 3 * breath + 24 * rear + flick, 24, 10, 16), (22 - 3 * breath + 24 * rear + flick, 24, 10, 16)))
        self.up = Climb(self.so, t0, path, words, spots)
        self.seam = lambda t: c.a.world('shield', (0, 12.05, 3.0), self.at(t))

    # --- the blood ---------------------------------------------------------------------------------------------------------
    def squirts(self):
        """Twice out of the joints of its legs: from the side it goes four centimetres, upwards one."""
        c, B, R = self.c, self.blood, random.Random(5)
        t = SQUIRT
        cp = self.at(t)
        joints = {k: c.a.joint(k, cp) for k in ar.LEGS}
        face = {'wiper': ('l2', self.W), 'small_e': ('l3', self.E), 'small_a': ('r1', self.A), 'small_f': ('r2', self.F)}
        # what she gets on her: (bone, place in her own units, when she has wiped it off)
        spots = [('head', (.9, 3.4, -6.6)), ('head', (-.7, 3.7, -5.6)), ('head', (.2, 3.3, -7.2)), ('antenna_r_2', None), ('antenna_l_2', None), ('head', (-1.2, 2.9, -6.9)), ('forebody', (.5, 4.2, -2.6))]
        for name, (k, who) in face.items():
            p0, _ = joints[k]
            for i, (bone, pt) in enumerate(spots if name == 'wiper' else spots[:4] if name != 'small_f' else spots[:3]):
                if pt is None:
                    pt = who.m.tip['l' if bone[8] == 'r' else 'r'][1]
                off = {'wiper': (7.7, 8.4, 9.3, 12.2, 15.8, 14.4, 1e9)}.get(name, (7.0, 7.5, 8.2, 9.0))[i]
                fly = .13 + .02 * i
                B.add(t + .02 * i, p0, None, fly, .5 + .2 * i, (.52, .44, .56, .4, .4, .46, .5)[i] * (1 if name == 'wiper' else .85), (who, bone, pt), off)
        for k, (p0, d) in joints.items():
            for i in range(11 if k[0] == 'l' else 8):
                far, side = R.uniform(4, 13.5), R.uniform(-.42, .42)
                a = math.atan2(d[2], d[0]) + side
                to = (p0[0] + far * math.cos(a), 0, p0[2] + far * math.sin(a))
                B.add(t + R.uniform(0, .16), p0, to, .16 + .018 * far, .6 + .12 * far + R.uniform(0, 1.2), R.uniform(.34, .72))
        t = SHORT - .18
        cp = self.at(t)
        for k in ('l1', 'l2', 'l3', 'r1', 'r2', 'r3'):
            p0, d = c.a.joint(k, cp)
            for i in range(7 if k[0] == 'l' else 4):
                far = R.uniform(1.8, 4.6)
                a = math.atan2(d[2], d[0]) + R.uniform(-.7, .7)
                to = (p0[0] + far * math.cos(a), 0, p0[2] + far * math.sin(a))
                B.add(t + .10 + R.uniform(0, .22), p0, to, R.uniform(.30, .40), R.uniform(1.2, 2.3), R.uniform(.36, .7))

        back = type('Back', (), {'a': c.a, 'label': 'armored'})
        for i in range(14):
            x, far = R.uniform(-3.4, 3.4), R.uniform(1.5, 8.5)
            start = c.a.world('shield', (.6 * x, 11.6, 3.4), cp)
            B.add(t + .06 + R.uniform(0, .26), start, None, R.uniform(.26, .34), R.uniform(.7, 1.5), R.uniform(.34, .6), (back, 'abdomen', (x, 12.6 - .14 * x * x, 3.4 + far)), 19.6 + 2 * R.random())

    # --- a moment ------------------------------------------------------------------------------------------------------------
    def __call__(self, t):
        cp = self.at(t)
        out = {'armored': cp}
        for w in self.who:
            out[w.label] = w.pose(t)
        out['soldier'] = self.so.pose(t) if t < CLIMB else self.up.pose(t, ease(t, BITE - .10, BITE), self.seam(t))
        self.at(t)
        out.update(self.blood.poses(t, out))
        return out


def scene():
    s = scene.cast = Scene()
    return s.actors, s, SECONDS


def eye(t):
    k = ws.smooth((t - 1) / 1.5)
    f = 1.25 - .1 * k
    return [{'from': [-52 * f, 27 * f, 6 * f], 'to': [-2, 1.5, 2], 'fov': 29}, {'from': [14 * f, 52 * f, 30 * f], 'to': [0, 0, 1], 'fov': 29}]
