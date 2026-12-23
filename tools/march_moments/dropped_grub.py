"""The dropped grub: it wriggles out of a medium worker's jaws, her own hind foot sends it rolling, a small one finds it and takes it along;
the first one looks for it on the empty ground until her feeler finds it, already on its way.

Built on Baby on board's porter (tools/driver_ants_baby.py: counted steps that end on six feet, jaws pinned to what they hold), with the hurry
of tools/driver_ants_walks.py. The laden medium one's way of going (LADEN) is what a march with loads can use too.
"""
import math

import driver_ants as da
import driver_ants_baby as bb
import driver_ants_walks as ws

REASON = 'the grub she carries wriggles, and her jaws lose it'
TRUE = ('Seen on driver ants (the plans\' notes): brood slung lengthwise under the body, all sizes carry it, blind, so feelers find and tell everything. '
        'Borrowed from ants in general, not looked up for this: who finds brood lying about feels it over and picks it up; a lost load is looked for on the spot. '
        'Invented: the wriggle that frees it, the hind foot that sends it rolling, that the two meet again, the one stroke, and every timing.')
PLACE = 'stream'
IN = {'medium': .31, 'small': .28, 'grub': .31}
OUT = {'medium': .31, 'small': .28, 'grub': .28}

G = .42                                             # the grub: about half the size it has in the nest (da.SIZE), as loads under a medium one are drawn
SECONDS = 7.0
SLIP, KICK, LIES = .62, 1.06, 1.72                  # it leaves her jaws; her hind foot meets it; it has stopped rolling
TOUCH, GRIP, OFF = 1.95, 3.22, 4.02                 # the small one: feelers on it; jaws shut on its neck; off she goes
FOUND, ON = 4.62, 5.08                              # the first one's feeler meets it; the small one goes on
HOME = 5.15                                         # the first one turns to run after
LANE = 5.0                                          # the small one's way, and where the grub comes to lie
marks = {'slips': SLIP, 'kicked': KICK, 'found': TOUCH, 'taken': GRIP, 'touched': FOUND, 'on': ON}

tr, smooth, glide = bb.track, bb.smooth, bb.glide


def bump(t, a, b):
    return math.sin(math.pi * min(1.0, max(0.0, (t - a) / (b - a))))


class Carrier(bb.Porter):
    """moves: [(from, to, strides, (x, z, yaw she gains), seconds to get going, seconds to stop[, (from, to) of the turn])], strides in halves."""

    def __init__(self, name, start, moves, words, shuffles=()):
        g = dict(ws.HURRY[name])
        self.spread = g.pop('spread')
        g['touch'] = (g['touch'][0], g['touch'][1] - self.spread)
        super().__init__(da.Ant(name), None, [(m[0], m[1], m[2], 0, m[4], m[5]) for m in moves], 0, words=words, shuffles=shuffles, **g)
        self.moves, self.start = moves, start

    def _path(self, t):
        x, z, yaw = self.start
        for m in self.moves:
            k = glide(t, m[0], m[1], m[4], m[5])
            x, z = x + m[3][0] * k, z + m[3][1] * k
            yaw += m[3][2] * (glide(t, *m[6], .2, .2) if len(m) > 6 else k)
        return x, z, yaw

    def out(self, state, p):
        return super().out(state, (p[0], p[1] + self.spread))

    def spot(self, t, side, y, f):
        """A place in her frame (stage units: to her left, up, ahead) on the stage."""
        x, z = super().out(self.path(t), (side / self.a.size, f / self.a.size))
        return [x, y, z]

    def _feel(self, t, p, w, now, lead):
        for b, r in (('head', (0, 0, w.get('tilt', 0))), ('petiole', (0, w.get('wag', 0), 0)), ('gaster_front', (0, .6 * w.get('wag', 0), 0))):
            q = p[b]
            p[b] = ((q[0][0], q[0][1] - r[1], q[0][2] + r[2]), *q[1:])
        super()._feel(t, p, w, now, lead)


def base(name):
    g = ws.HURRY[name]
    return dict(up=g['up'], pitch=0, slide=0, chest=g['chest'], head=g['head'], jaws=0, waist=0, belly=0, step=g['lift'])


LADEN = {'medium': dict(up=1.35, pitch=8, head=-34, chest=0, jaws=24, waist=-9, belly=0, f=4.3, y=1.58, lift=.24, tuck=.24),
         'small': dict(up=1.85, pitch=9, head=-30, chest=0, jaws=16, waist=-12, belly=0, f=2.95, y=1.79, lift=.16)}


def words(name, tracks, **more):
    b = base(name)

    def at(t):
        out = {k: (v(t) if callable(v) else v) for k, v in {**b, **tracks}.items()}
        wide, tuck = tracks.get('wide', 0), tracks.get('tuck', 0)
        out['wide'], out['tuck'] = (wide if callable(wide) else lambda s: wide), (tuck if callable(tuck) else lambda s: tuck)
        out.update({k: (lambda i, side, v=v: v(t, i, side)) for k, v in more.items()})
        return out
    return at


class Scene:
    def __init__(self):
        self.g = bb.Load(da.Grub('grub', size=G), ('fold_0', (0, 3.35, -2.0), 1.3), ('fold_4', (0, 1.0, 4.0), .8))
        self.g2 = bb.Load(self.g.a, ('fold_0', (0, 3.92, -1.75), .6), self.g.back)      # the small one's jaws do not reach round it: she has it by the skin of its back
        self.first()
        self.second()
        self.free()

    # --- the first one --------------------------------------------------------------------------------------------------
    def first(self):
        L, b = LADEN['medium'], base('medium')
        v = .31 * da.PER_BLOCK
        T = 40.5 / v + .26
        self.stop = T - 1.0
        s = self.stop
        moves = [(-1.0, s, 8.5, (0, -40.5, 0), .1, .42),
                 (1.92, 2.98, 4, (-.7, .3, 180), .15, .2),                     # round to her right, the side it fell from
                 (3.02, 3.42, 1, (-1.0, 1.9, -8), .1, .15),
                 (4.02, 4.44, 1, (.3, .2, 46), .12, .15),                      # wider: her feet have to come round too
                 (HOME, HOME + .82, 3, (.3, -1.2, 142), .12, .12),
                 (HOME + .82, HOME + .82 + 7.5 * .27 + .15, 7.5, (0, -7.5 * 4.774, 0), .3, .01)]
        e = HOME
        w = words('medium', dict(
            up=tr((SLIP, L['up']), (SLIP + .09, L['up'] + .7), (KICK, .9), (KICK + .1, 1.6), (KICK + .2, 1.3), (s - .05, -.2), (s + .1, .1), (1.95, .2), (3.0, .1), (3.4, -.1), (4.4, -.2), (FOUND, .1), (e, .4), (e + .8, b['up'])),
            pitch=tr((SLIP, L['pitch']), (KICK, 4), (KICK + .09, -5), (s - .05, -3), (s + .12, 2), (3.0, 0), (3.4, -3), (4.4, -3), (FOUND, 1), (e, 4), (e + .5, 3), (e + .9, 0)),
            slide=tr((KICK, 0), (s, .35), (s + .2, 0), (4.2, 0), (4.6, .9), (e, .9), (e + .3, 0)),
            chest=tr((SLIP, L['chest']), (s, -1), (3.3, -3), (4.5, -3), (FOUND, 0), (e + .5, 2), (e + 1, b['chest'])),
            head=tr((SLIP - .1, L['head']), (SLIP, L['head'] + 6), (SLIP + .09, -2), (.85, -12), (KICK, -16), (KICK + .1, -26), (s, -14), (s + .06, -14), (s + .14, -26), (1.84, -26), (1.98, 4), (2.9, -4), (3.3, -9), (4.45, -8),
                    (FOUND, 0), (e - .1, 2), (e + .3, 6), (e + 1, b['head'])),
            turn=tr((1.86, 0), (1.98, -14), (2.7, -16), (3.05, 0), (3.32, 14), (3.42, 15), (3.66, -24), (3.78, -26), (4.0, 26), (4.1, 26), (4.44, -30), (e, -34), (e + .25, -26), (e + .7, 0)),
            yaw=tr((3.05, 0), (3.36, 5), (3.46, 5), (3.72, -9), (3.82, -9), (4.04, 9), (4.14, 8), (4.46, 0)),
            tilt=tr((FOUND, 0), (FOUND + .12, 9), (e - .06, 9), (e + .15, 0)),
            wag=tr((1.9, 0), (2.1, 10), (2.7, 12), (3.05, 0), (3.42, -7), (3.76, 11), (4.08, -12), (4.44, 14), (FOUND, 10), (e, 6), (e + .3, 14), (e + .8, 0)),
            jaws=tr((SLIP - .08, L['jaws']), (SLIP, 32), (.86, 30), (.93, -2), (1.0, -2), (1.08, 26), (1.3, 22), (1.38, -4), (1.6, -4), (2.0, 4), (3.4, 9), (4.5, 9), (FOUND + .05, 0), (e, 0)),
            waist=tr((SLIP, L['waist']), (KICK, -6), (KICK + .1, 6), (s, 3), (s + .2, 0)),
            belly=tr((KICK, 0), (KICK + .1, -16), (KICK + .2, -12), (s - .02, 9), (s + .16, 0), (3.4, 4), (FOUND, 4), (FOUND + .1, 9), (e, 5), (e + .5, 0)),
            heavy=tr((SLIP, .8), (.9, 0)), wide=tr((1.85, 0), (2.1, .14), (2.9, .14), (3.1, .04), (e + .1, .1), (e + .75, 0)),
            tuck=tr((SLIP, L['tuck']), (KICK + .15, .2), (s, 0)), step=tr((0, 1.2), (s, 1.35), (2, 1.1), (3, .9), (e, 1.2), (e + 1, 1.35))), pat=self.pat1, air=self.air1)
        self.m = Carrier('medium', (0, 17.8 * .95 - .1, 0), moves, w)
        x, z, _ = self.m.path(0)
        self.m.start = (0, self.m.start[1] - z, 0)                             # she is at 0, 0 as it begins

    def air1(self, t, i, side):
        """Clear of the grub while she has it; up and stiff when she notices; one more look round as she sets off after it."""
        k = max(1 - smooth((t - 1.0 - .05 * i) / .16), smooth((t - 1.18) / .1) * (1 - smooth((t - 1.46 - .05 * i) / .12)), smooth((t - HOME) / .12) * (1 - smooth((t - HOME - .7 - .1 * i) / .3)))
        q = 2 * math.pi * (self.m.strides(t) + .5 * i)
        up = 3.6 if t < 1.1 else 5.6 if t < 2 else 4.6
        return k, (side * (3.9 if t < 2 else 3.0), up + .3 * math.sin(q), 7.2)

    def pat1(self, t, i, side):
        """First under her own chin, where it ought to be. Then the ground, wider and wider. Then it: a still touch, and one stroke along its back."""
        m = self.m
        chin = smooth((t - 1.42 - .05 * i) / .2) * (1 - smooth((t - 1.86) / .1))
        if chin > 0:
            u = 5.5 * t + .5 * i
            q = m.spot(t, side * (.7 + .5 * bump(u % 1, 0, 1)), .4 + .5 * bump(u % 1, 0, 1), 4.5 + .35 * math.sin(2.1 * u))
            return chin, q
        look = smooth((t - 3.0 - .06 * i) / .15) * (1 - (0 if i else smooth((t - FOUND + .16) / .14)))
        goal = (0, 0, 0)
        if look > 0:
            u = 4.6 * (min(t, FOUND) - 3.0) + .5 * i                           # taps: each further out than the one before
            n, part = math.floor(u), u % 1
            r = .5 + .55 * smooth((t - 3.0) / 1.5)
            one = lambda n: (side * (.8 + 2.0 * r * abs(math.sin(2.4 * n + i))), 5.4 - .6 * abs(math.cos(1.7 * n + 2 * i)))  # noqa: E731
            p, q, k, w = one(n), one(n + 1), smooth((part - .35) / .65), m.words(t)
            head = math.radians(w['turn'] + w['yaw'])
            x, f = p[0] + (q[0] - p[0]) * k, p[1] + (q[1] - p[1]) * k - 1.6
            x, f = x * math.cos(head) + f * math.sin(head), f * math.cos(head) - x * math.sin(head) + 1.6 + .62 * w['slide']
            goal = m.spot(t, x, .3 + .55 * math.sin(math.pi * k), f)
        near = smooth((t - FOUND + .18) / .18)
        if i == 1 and near > 0:                                                # the right one finds it
            u = tr((FOUND, .05), (FOUND + .15, .05), (ON - .02, .92), (9, .92))(t)
            it = self.back_of(u, .12 + .5 * smooth((t - ON) / .1))
            return 1 - smooth((t - ON - .02) / .16), [a + (b - a) * near + (.5 * math.sin(math.pi * near) if j == 1 else 0) for j, (a, b) in enumerate(zip(goal, it))]
        return look, goal

    def back_of(self, u, over=0.0):
        """A place on the grub's side towards the first one, from its head (0) to its tail (1)."""
        a = self.g.a
        b = ['head', 'fold_0', 'fold_1', 'fold_2', 'fold_3', 'fold_4']
        pts = [(-1.0, 2.9, -2.6), (-1.55, 2.6, -1.3), (-1.5, 2.5, 0), (-1.4, 2.4, 1.5), (-1.2, 2.1, 2.8), (-.8, 1.6, 3.8)]
        f = min(max(u, 0), .999) * 5
        i = int(f)
        p, q = a.world(b[i], pts[i], self.now['grub']), a.world(b[i + 1], pts[i + 1], self.now['grub'])
        r = [x + (y - x) * (f - i) for x, y in zip(p, q)]
        return [r[0] - over * .6, r[1] + over, r[2]]

    # --- the second one -------------------------------------------------------------------------------------------------
    def second(self):
        L, b = LADEN['small'], base('small')
        v, st = .28 * da.PER_BLOCK, 6.5 * .45
        n = 15
        T = n * st / v + .05 + .09
        arrive = TOUCH + .18
        self.meet = -12.62                                                     # her middle when she has stopped before it
        self.over = -14.45                                                     # and when she stands over it
        go = 9
        moves = [(arrive - T, arrive, n, (0, -n * st, 0), .1, .18),
                 (2.52, 3.06, 1.5, (0, self.over - self.meet, 0), .15, .15),
                 (OFF, FOUND - .02, 1.5, (0, -2.2, 0), .15, .12),
                 (ON, ON + .1 + (go + .0) * st / v + .2, go, (.6, -go * st, 0), .4, .01)]
        sway = [('r2', 3.60, 3.70, -.5, .2), ('l2', 3.80, 3.90, .5, .1)]
        w = words('small', dict(
            up=tr((TOUCH, b['up']), (arrive, -.1), (2.1, 0), (2.5, .1), (2.75, 1.8), (2.98, 2.1), (3.08, 2.1), (GRIP - .04, 1.65), (GRIP + .06, 1.2), (3.46, 2.1), (3.62, 1.45), (3.8, 1.85), (OFF, 1.85), (FOUND, 1.85), (FOUND + .1, 1.45), (ON, 1.55), (ON + .3, L['up'] - .15)),
            pitch=tr((TOUCH, 0), (arrive - .06, -4), (arrive + .08, 3), (2.5, 2), (2.8, 6), (GRIP, 3), (3.46, 13), (3.7, 8), (OFF, L['pitch'])),
            slide=tr((TOUCH, 0), (arrive, .5), (arrive + .12, -.35), (2.5, 0)),
            chest=tr((TOUCH, b['chest']), (2.6, 2), (GRIP, -2), (3.5, 0)),
            head=tr((TOUCH, b['head']), (arrive, 14), (2.5, 14), (2.85, 0), (3.1, -26), (GRIP, -30), (3.6, L['head'])),
            turn=tr((2.12, 0), (2.18, 0), (2.5, 0)),
            tilt=tr((2.18, 0), (2.28, 12), (2.46, 12), (2.6, 0)),
            jaws=tr((2.9, 0), (3.1, 46), (GRIP - .06, 46), (GRIP + .02, L['jaws'])),
            waist=tr((TOUCH, 0), (arrive, 5), (arrive + .15, 0), (2.7, -5), (3.3, 2), (3.46, -16), (3.7, L['waist'])),
            belly=tr((TOUCH, 0), (arrive, 10), (arrive + .16, 0), (GRIP, 8), (3.46, -4), (3.7, 0), (FOUND, 0), (FOUND + .1, 7), (ON, 4), (ON + .3, 0)),
            roll=tr((3.44, 0), (3.64, -13), (3.86, 10), (OFF + .04, -3), (4.2, 6), (4.4, -5), (FOUND, 0)),
            wag=tr((3.44, 0), (3.66, 17), (3.88, -14), (OFF + .06, 2), (4.25, -6), (4.45, 5), (FOUND, 0)),
            heavy=tr((GRIP, 0), (3.5, 1), (ON, 1), (6, .8)),
            tuck=tr((2.5, 0), (2.8, .2), (3.4, .3), (ON, .3), (ON + .2, .38), (9, .38)),
            step=tr((TOUCH, b['step']), (2.6, 1.5), (OFF, 1.3), (6, 1.1))), pat=self.pat2, air=self.air2)
        self.s = Carrier('small', (LANE, self.meet + n * st, 0), moves, w, sway)

    def pat2(self, t, i, side):
        """Her feelers run into it and stay there, dead still. Then all along it, by turns, tail to head."""
        k = smooth((t - TOUCH + .03) / .06) * (1 - smooth((t - 3.06 - .05 * i) / .12))
        if k <= 0:
            return None
        along = tr((TOUCH, .93), (2.44, .93), (2.62, .72), (2.95, .22), (3.1, .12), (9, .12))(t)
        beat = smooth((t - 2.42) / .1) * max(0.0, math.sin(2 * math.pi * (6.0 * (t - 2.42) + .5 * i)))
        q = self.top_of(along, -side)
        return k, [q[0], q[1] + .06 + .5 * beat, q[2]]

    def top_of(self, u, side):
        a = self.g.a
        b = ['head', 'fold_0', 'fold_1', 'fold_2', 'fold_3', 'fold_4']
        pts = [(.6, 3.3, -2.4), (.8, 3.8, -1.3), (.8, 3.5, 0), (.75, 3.4, 1.5), (.7, 2.9, 2.8), (.6, 2.1, 3.9)]
        f = min(max(u, 0), .999) * 5
        i = int(f)
        P = [a.world(b[j], (-side * pts[j][0], *pts[j][1:]), self.now['grub']) for j in (i, i + 1)]
        return [x + (y - x) * (f - i) for x, y in zip(*P)]

    def air2(self, t, i, side):
        k = smooth((t - 3.08 - .05 * i) / .15)
        go = self.s.going(t)
        tap = go * max(0.0, math.sin(2 * math.pi * (self.s.strides(t) + .5 * i)))
        still = bump(t, FOUND, ON + .1)
        return k, (side * (3.4 + .5 * still), 3.0 + .8 * tap + 1.9 * still + .12 * math.sin(6 * t + 2 * i), 6.4)

    # --- the grub -------------------------------------------------------------------------------------------------------
    def free(self):
        """Its way over the ground by itself: x and z of its middle, tr by tr, and rolling as it goes."""
        self.x = tr((SLIP, 0), (SLIP + .16, -1.0), (SLIP + .32, -1.55), (KICK - .02, -1.7), (KICK + .03, -1.5), (KICK + .18, 1.0), (KICK + .34, 3.2), (KICK + .5, 4.7), (LIES - .06, LANE + .22), (LIES + .08, LANE), (9, LANE))
        L, z0 = LADEN['medium'], self.m.path(SLIP)[1] - 2.7
        self.zz = tr((SLIP, z0), (SLIP + .1, z0 - 1.35), (SLIP + .22, z0 - 2.1), (KICK, z0 - 2.4), (KICK + .3, z0 - 2.9), (LIES, z0 - 3.1), (TOUCH + .04, z0 - 3.1), (TOUCH + .18, z0 - 3.5), (9, z0 - 3.5))
        self.hop = tr((SLIP, .15), (SLIP + .07, 0), (SLIP + .17, .12), (SLIP + .25, 0), (KICK, 0), (KICK + .08, .45), (KICK + .18, .02), (KICK + .25, .14), (KICK + .32, 0), (9, 0))
        self.spin = lambda t: 360 * self.x(t) / LANE
        self.veer = tr((SLIP, 0), (KICK, 10), (KICK + .3, -16), (LIES, 9), (9, 9))

    def grub(self, t):
        a, m, s = self.g.a, self.m, self.s
        wild = tr((-1, .1), (.28, .1), (.42, 1), (SLIP, 1.15), (SLIP + .3, .35), (KICK, .3), (LIES, .1), (1.86, .7), (2.0, .2), (2.2, .5), (3.1, .4), (GRIP, .15), (9, .1))(t)
        wag = math.sin(2 * math.pi * 5.2 * t)
        acts = dict(sway=24 * wild * wag, curl=tr((SLIP, 0), (SLIP + .15, 25), (KICK, 20), (KICK + .2, 48), (LIES, 26), (LIES + .2, 0), (TOUCH, 0), (TOUCH + .1, 26), (2.35, 6), (2.6, 0), (GRIP, 0), (3.46, -12), (3.7, -7), (9, -7))(t),
                    head=(tr((SLIP, 0), (LIES, 0), (1.86, 24), (TOUCH, 20), (TOUCH + .1, -12), (2.5, 0), (2.7, 8), (GRIP, 0))(t), 26 * wild * math.sin(2 * math.pi * 5.2 * t - 1.3) + tr((LIES, 0), (1.8, 20), (1.93, -20), (2.05, 0))(t), 0))
        if t < SLIP + .1:
            L = LADEN['medium']
            go = 2 * math.pi * m.strides(t)
            q = m.spot(t, .1 * math.sin(go - 1) + .16 * wild * wag, L['y'] + .05 * math.sin(2 * go), L['f'])
            held = self.g.hang(q, m.path(t)[2], L['lift'], **{**acts, 'curl': acts['curl'] - 6})
            if t <= SLIP:
                self.neck = q
                return held
            was = (a.at, a.lift, a.yaw)
        elif t > GRIP:
            L, own = LADEN['small'], s.path(t)
            lying = self.lying
            go = 2 * math.pi * s.strides(t)
            sw = s.going(t)
            q = s.spot(t, tr((GRIP, lying[0]), (3.46, .1), (3.64, -.52), (3.86, .38), (OFF + .05, -.1), (4.25, .2), (4.45, -.12), (FOUND, 0), (9, 0))(t) + .1 * sw * math.sin(go - 1),
                       tr((GRIP, lying[1]), (GRIP + .05, lying[1]), (3.46, L['y'] + .22), (3.62, L['y'] - .1), (3.8, L['y'] + .08), (OFF, L['y']), (9, L['y']))(t) + .04 * sw * math.sin(2 * go),
                       tr((GRIP, lying[2]), (3.46, L['f'] + .1), (3.62, L['f']), (9, L['f']))(t))
            self.neck = q
            lift = tr((GRIP + .06, 0), (3.5, .3), (3.66, .02), (3.84, .22), (OFF, L['lift']), (9, L['lift']))(t)
            yaw = tr((GRIP, self.veer(9)), (3.5, 0), (3.66, 9), (3.88, -7), (OFF + .06, 2), (4.25, -4), (4.45, 3), (FOUND, 0), (9, 0))(t)
            return self.g2.hang(q, yaw, lift, **{**acts, 'roll': s.words(t)['roll'] * .8 + 2 * sw * math.sin(go)})
        p = a.pose(roll=-self.spin(t), **acts)
        a.at, a.yaw, a.lift = (0.0, 0.0), 0.0, 0.0
        low = min(c[1] for c in self.g.corners(p))
        a.at, a.yaw, a.lift = (self.x(t), self.zz(t)), self.veer(t), .02 - low + self.hop(t)
        if t < SLIP + .1:                                                      # slipping: from her jaws to its own way
            k = smooth((t - SLIP) / .1)
            a.at = tuple(x + (y - x) * k for x, y in zip(was[0], a.at))
            a.lift = was[1] + (a.lift - was[1]) * k
            h, p = held['body'][0], dict(p)
            p['body'] = (tuple(x + (y - x) * k for x, y in zip(h, p['body'][0])), *p['body'][1:])
        self.neck = a.world(*(self.g if t < TOUCH else self.g2).front[:2], p)
        return p

    @property
    def lying(self):
        """Its neck in the small one's frame as she shuts her jaws on it: to her left, up, ahead."""
        if not hasattr(self, '_lying'):
            self.grub(GRIP)
            x, z, _ = self.s.path(GRIP)
            self._lying = (self.neck[0] - x, self.neck[1], z - self.neck[2])
        return self._lying

    def pose_at(self, t):
        self.now = {'grub': self.grub(t)}
        place = (self.g.a.at, self.g.a.yaw, self.g.a.lift)
        neck = self.neck
        self.now['medium'] = self.m.pose(t, (neck, 1 - smooth((t - SLIP + .01) / .05)))
        self.now['small'] = self.s.pose(t, (neck, smooth((t - GRIP + .2) / .19)))
        self.g.a.at, self.g.a.yaw, self.g.a.lift = place
        return dict(self.now)


def scene():
    s = Scene()
    scene.now = s
    return [s.m.a, s.s.a, s.g.a], s.pose_at, SECONDS


def eye(t):
    """The film's own two: beside them, near the ground; and from behind, high."""
    x, z = tr((0, 1), (1.6, 2.5), (9, 2.5))(t), tr((0, 4), (1.5, -15.5), (2.2, -18), (5.2, -19), (7, -36))(t)
    r = tr((0, 27), (1.5, 19), (2.2, 15.5), (5, 15.5), (7, 27))(t)
    return [{'from': [x + 1.7 * r, .75 * r, z - 1.15 * r], 'to': [x, .8, z], 'fov': 28}, {'from': [x - .3 * r, 2.1 * r, z + .9 * r], 'to': [x, 0, z], 'fov': 28}]
