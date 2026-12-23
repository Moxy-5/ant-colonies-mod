"""Waiting for a gap. A small worker leaves the stream because one feeler is full of dust, cleans it in a hurry at the edge of the way, and then cannot get
back in: each time she starts, somebody rushes by. She watches them go past like a tennis match, makes herself small, and darts in.

Where (stage units; the stream goes to -z and lies on her RIGHT hand, at smaller x). The first actor's place at t = 0 is in the stream, NOT at (0, 0):
    t = 0            she runs in the stream at (-8.2, 9.7), yaw 0 (python tools/march_moments/waiting_for_a_gap.py prints her place at every mark)
    1.0 to 6.9       she stands beside the way, within 2 units of (0, 0); from 3.6 on she faces the stream (-x), her jaws at about x = -4
    7.88, the end    she runs in the stream again at (-8.3, -7.1), yaw 0
The passers are the march's own ants and are not in here. They go along x = LANE (-8.25) or further out, from +z to -z, that is from her right to her left.
A mark 'passN' is the second when the MIDDLE of a passer is at z = 0, straight before her; made for a medium one at the hurry (17.8 units a second).
    pass1, pass2     must be there: her nose, .2 to .3 earlier, is what makes her jerk back. Medium ones; tried so with stand-ins, nobody touches
    pass3, pass4     she stands and only turns her head after them; any kind, pass3 better a small one or further out (it follows pass2 closely)
    dart             from here to the end the lane must be free from z = 4 to z = -14: at 6.9 she runs across it and turns into it
Between 0 and 3.6, and in lanes further out, anybody may go by.
"""
import math

import driver_ants as da
import driver_ants_standing as st
import driver_ants_walk as dw
import driver_ants_walks as ws

REASON = 'One feeler is full of dust: she smells nothing with it and steps out to clean it; then the stream is too dense to get back in.'
TRUE = ('Seen on ants: a feeler is drawn through the comb of the front foot of the same side, base to tip, mostly twice (Hackmann and others 2015, as tools/driver_ants_standing.py has it), '
        'then the foot goes through the mouth; the column of driver ants is so dense that they run over one another. Invented, not looked up: that she waits for a gap at all (a real one would '
        'sooner push in), that her feelers and head go along with each one that passes, and the wiggle before she darts.')
PLACE = 'edge'
IN = OUT = {'small': .28}

smooth, mix, track = dw.smooth, st.mix, st.track
LANE = -8.25
RUN = .28 * da.PER_BLOCK
STOP, TURNED, DART, SECONDS = 1.0, 3.6, 6.9, 7.88
P1, P2 = 4.0, 4.7                               # she jerks back: the nose of the one who goes past is there, the middle of her follows .2 later
P3, P4 = 5.42, 5.94                             # she stands and only watches
marks = {'stop': STOP, 'clean': 1.52, 'better': 2.85, 'start1': 3.72, 'pass1': P1 + .2, 'start2': 4.42, 'pass2': P2 + .2, 'pass3': P3, 'pass4': P4, 'dart': DART}

# her way: (from, to, how far ahead, strides, feet first: seconds they are ahead of the body); between them she stands on six feet
HOPS = [(3.14, TURNED, .5, 2, 0), (3.72, P1 - .12, 2.3, 1, .05), (P1 - .07, P1 + .11, -2.8, 1, .05), (4.42, P2 - .13, 2.0, 1, .05), (P2 - .08, P2 + .11, -2.6, 1, .05), (6.17, 6.37, .9, 1, 0)]
YAW = [(.08, 0), (.36, -62), (.60, -62), (STOP, 4), (3.16, 4), (TURNED, 84), (4.00, 84), (4.10, 80), (4.70, 80), (5.0, 86), (DART + .36, 88), (DART + .86, 0)]


class Way(ws.Mover):
    """The walk's own legs on a way that also goes backwards: only the score is ours."""
    T0 = -1.0

    def _score(self, start, marks_, seconds):
        n, f = self.N, self.fast
        m = round((seconds - self.T0) * n) + 1
        ts = [self.T0 + i / n for i in range(m)]
        full = f['travel'] * self.a.size / f['period']
        go = lambda t: RUN * (1 - smooth((t - .72) / (STOP - .72))) if t < STOP else RUN * smooth((t - DART) / .3)  # noqa: E731
        bump = lambda t, a, b: 6 * (t - a) * (b - t) / (b - a) ** 3 if a < t < b else 0.0  # noqa: E731     a hop's speed, for a way of 1
        v = [go(t) + sum(d * bump(t, a, b) for a, b, d, *_ in HOPS) for t in ts]
        rate = []
        for t in ts:
            r = 1 / f['period'] * (.8 + .2 * go(t) / RUN) if t < STOP else 1 / f['period'] * smooth((t - DART + .04) / .1)
            for a, b, _, k, e in HOPS:
                r += k / (b - a) if a - e <= t < b - e else 0
            rate.append(r)
        done = [0.0]
        for r in rate[:-1]:
            done.append(done[-1] + r / n)
        at = done[round((STOP - self.T0) * n)]
        done = [x - at + 20.54 for x in done]                          # she stands with one three of her feet about to lift
        yaw = [track(YAW, t) for t in ts]
        self.stands = []
        last = STOP
        for a, b, _, _, e in sorted(HOPS) + [(DART - .04, 99, 0, 0, 0)]:
            self.stands.append((last, a - e))
            last = b - e
        moving = [0.0 if any(a <= t <= b for a, b in self.stands) else 1.0 for t in ts]
        w, cum = round(.05 * n), [0.0]
        for c in moving:
            cum.append(cum[-1] + c)
        amp = [smooth((cum[min(m, i + w + 1)] - cum[max(0, i - w)]) / (min(m, i + w + 1) - max(0, i - w))) for i in range(m)]
        self.L = dict(v=v, h=[min(1.0, abs(x) / full) for x in v], beat=moving, turned=yaw, done=done, amp=amp, feel=[d + 2.6 * max(0, t - STOP) for d, t in zip(done, ts)],
                      spin=[.45 * smooth((t - 3.16) / .1) * smooth((DART - t) / .1) for t in ts])
        xs, zs, x, z = [], [], 0.0, 0.0
        for i in range(m):
            xs.append(x)
            zs.append(z)
            a = math.radians(yaw[i])
            x, z = x - math.sin(a) * v[i] / n, z - math.cos(a) * v[i] / n
        i0 = round((STOP - self.T0) * n)
        ox, oz = xs[i0] - start[0], zs[i0] - start[1]
        self.L['x'], self.L['z'] = [q - ox for q in xs], [q - oz for q in zs]
        self.done, self.t0, self.n = done, self.T0, n
        self.pace = lambda t: 1.0
        self.path = lambda t: (self.at('x', t), self.at('z', t), self.at('turned', t))
        self.L['nod'] = [0.0] * m                                      # her head's own swing is in the score below
        self.L['lean'] = [0.0] * m

    def stepped(self, t, off, down, spot):
        """As the walk has it, but a foot that is down while she stands is set where it belongs when she stands."""
        if down != dw.DOWN:
            return super().stepped(t, off, down, spot)

        def place(n):
            a, b = self.when(n - off), self.when(n + down - off)
            for p, q in self.stands:
                if a <= p + .006 and b >= p:
                    return spot(p)
            return spot((a + b) / 2)
        phase = self.strides(t) + off
        n = math.floor(phase)
        u = phase - n
        if u <= down:
            return place(n), 0.0
        v = (u - down) / (1 - down)
        k = smooth(v)
        return tuple(p + (q - p) * k for p, q in zip(place(n), place(n + 1))), v


# --- the score --------------------------------------------------------------------------------------------------------------
STIFF = (-8, 58, -12, 45)                       # the dusty feeler: it sticks out sideways and droops, while the other one taps
S1, M1, S2, M2, OFF = 1.52, 1.82, 2.10, 2.37, 2.64     # stroke, through the mouth, stroke, through the mouth, down

HEAD = [(STOP - .3, (-4, 0, 0)), (STOP - .02, (-13, 4, 0)), (STOP + .12, (-6, 10, 12)), (STOP + .30, (-6, 10, 12)), (S1 - .04, (-20, 14, 16)), (S1 + .02, (-20, 14, 16)), (S1 + .25, (-12, -8, 12)), (M1, (-14, 2, 0)), (M1 + .22, (-14, 2, 0)),
        (S2, (-20, 15, 16)), (S2 + .22, (-11, -9, 13)), (M2, (-15, 0, 0)), (M2 + .25, (-15, 0, 0)), (OFF + .22, (-9, 0, 0)), (2.94, (12, 0, 0)), (3.14, (11, -3, -4)), (3.32, (-5, -22, 0)), (TURNED, (-6, -8, 0)), (3.72, (-6, -4, 0)),
        (P1 - .12, (-10, 0, 0)), (P1 + .02, (12, -4, 0)), (P1 + .14, (4, -8, 0)), (P1 + .40, (-4, 0, 0)), (4.42, (-6, 0, 0)), (P2 - .12, (-10, 0, 0)), (P2 + .02, (15, -6, 0)), (P2 + .15, (6, -10, 0)), (P2 + .42, (-2, 0, 0)), (6.15, (-2, 0, 0)),
        (6.35, (10, 0, 0)), (DART, (10, 0, 0)), (DART + .12, (-8, 16, 0))]
CHEST = [(STOP - .35, (-1, 0, 0)), (STOP - .02, (-7, 0, 0)), (STOP + .15, (-2, 2, 0)), (STOP + .35, (-3, 2, 0)), (S1 - .05, (4, 0, 0)), (S1 + .25, (9, -5, 0)), (M1, (3, 0, 0)), (S2, (4, 1, 0)), (S2 + .24, (10, -6, 0)), (M2, (3, 0, 0)), (OFF, (3, 0, 0)),
         (OFF + .22, (-4, 0, 0)), (2.98, (5, 0, 0)), (3.16, (4, -2, 0)), (3.36, (-3, -9, 0)), (TURNED + .04, (-3, 0, 0)), (P1 - .12, (-6, 0, 0)), (P1 + .05, (13, 0, 0)), (P1 + .32, (2, 0, 0)), (4.42, (-2, 0, 0)), (P2 - .12, (-6, 0, 0)), (P2 + .05, (15, 0, 0)),
         (P2 + .34, (3, 0, 0)), (6.15, (3, 0, 0)), (6.35, (-5, 0, 0)), (DART, (-6, 0, 0)), (DART + .15, (-1, 6, 0))]
PITCH = [(STOP - .3, 0), (STOP - .02, -4), (STOP + .16, 1), (STOP + .30, -2), (S1 - .08, 38), (M1, 34), (S2, 38), (OFF - .04, 34), (OFF + .16, -3), (2.92, 8), (3.10, 8), (3.30, 0), (P1 - .16, -4), (P1 + .08, 6), (P1 + .30, 0), (P2 - .16, -4), (P2 + .08, 7),
         (P2 + .32, 0), (6.15, 1), (6.35, -9), (DART - .02, -10), (DART + .1, 5), (DART + .3, 0)]
UP = [(STOP - .3, -.3), (STOP, -.5), (STOP + .18, 0), (STOP + .32, -.35), (S1 - .06, 1.5), (OFF - .05, 1.5), (OFF + .16, -.5), (2.94, .9), (3.14, .8), (TURNED, -.1), (P1 - .14, -.45), (P1 + .06, .2), (P1 + .3, 0), (P2 - .14, -.45), (P2 + .06, .25), (P2 + .32, .1),
      (6.15, .1), (6.36, -1.0), (DART, -1.05), (DART + .16, -.2)]
SLIDE = [(STOP - .2, (0, 0)), (STOP + .02, (0, .7)), (STOP + .2, (0, -.1)), (STOP + .32, (0, .2)), (S1 - .06, (-.2, -1.5)), (OFF - .06, (-.2, -1.5)), (OFF + .16, (0, .5)), (3.00, (0, 0)), (P1 - .12, (0, .9)), (P1 + .10, (0, -.8)), (P1 + .34, (0, 0)), (P2 - .12, (0, .9)),
         (P2 + .10, (0, -.9)), (P2 + .36, (0, 0)), (6.15, (0, 0)), (6.36, (0, -1.0)), (DART, (0, -1.2)), (DART + .14, (0, .5)), (DART + .35, (0, 0))]
ROLL = [(STOP, 0), (S1, -3), (OFF, -3), (OFF + .2, 0)]
WAIST = [(STOP, (0, 0, 0)), (STOP + .1, (-6, 0, 0)), (STOP + .3, (0, 0, 0)), (S1, (-4, 0, 0)), (OFF, (-4, 0, 0)), (OFF + .24, (2, 0, 0)), (3.02, (-3, 0, 0)), (3.22, (0, 5, 0)), (3.42, (0, 5, 0)), (3.72, (0, 0, 0)), (P1 - .08, (-7, 0, 0)), (P1 + .1, (7, 0, 0)), (P1 + .36, (0, 0, 0)),
         (P2 - .08, (-7, 0, 0)), (P2 + .1, (8, 0, 0)), (P2 + .4, (0, 0, 0)), (6.17, (0, 0, 0)), (6.38, (-9, 0, 0)), (DART + .04, (-9, 0, 0)), (DART + .22, (0, -8, 0))]
BELLY = [(STOP + .04, (0, 0, 0)), (STOP + .16, (-8, 0, 0)), (STOP + .4, (3, 0, 0)), (S1 + .05, (-6, 0, 0)), (OFF, (-6, 0, 0)), (OFF + .3, (6, 0, 0)), (3.10, (0, 0, 0)), (3.30, (0, 6, 0)), (3.52, (0, 7, 0)), (3.80, (0, 0, 0)), (P1 - .04, (-8, 0, 0)), (P1 + .14, (14, 0, 0)), (P1 + .42, (3, 0, 0)),
         (P2 - .04, (-8, 0, 0)), (P2 + .14, (16, 0, 0)), (P2 + .46, (3, 0, 0)), (6.20, (3, 0, 0)), (6.42, (-10, 0, 0)), (DART + .06, (-10, 0, 0)), (DART + .28, (0, -10, 0))]
HELD, OUTER = (8, 14, 28, 42), (-12, 22, 6, 46)
FL = [(STOP, STIFF), (S1 - .22, STIFF), (S1 - .02, HELD), (S1 + .03, HELD), (S1 + .25, OUTER), (M1 - .02, (2, 26, 10, 30)), (M1 + .22, (0, 26, 6, 28)), (S2 - .02, HELD), (S2 + .02, HELD), (S2 + .22, OUTER), (M2, (8, 26, 24, 26)), (OFF, (10, 24, 22, 20)),
      (OFF + .2, (0, 16, -10, 4)), (2.94, (42, 20, 34, 6)), (3.04, (22, 12, 2, 0)), (3.13, (38, 24, 30, 8)), (3.26, (14, -14, 0, 0)), (TURNED, (2, 2, -10, 0)), (P1 - .12, (4, -2, 4, 0)), (P1, (44, 46, 20, 26)), (P1 + .10, (34, 30, 14, 10)), (P1 + .3, (12, 6, 0, 0)), (4.42, (4, 2, -6, 0)),
      (P2 - .12, (4, -2, 4, 0)), (P2, (50, 50, 24, 30)), (P2 + .11, (38, 32, 18, 12)), (P2 + .32, (14, 6, 2, 0)), (6.14, (14, 6, 2, 0)), (6.34, (6, 2, -8, 0)), (DART, (6, 2, -8, 0)), (DART + .1, (-6, 20, -14, 4))]
FR = [(STOP - .1, (-10, 8, -20, 0)), (STOP + .08, (12, 18, 4, 8)), (STOP + .18, (-8, 6, -20, 0)), (STOP + .30, (-2, 14, -10, 4)), (S1, (10, 30, -14, 6)), (S1 + .28, (2, 34, -20, 4)), (S2, (12, 30, -12, 6)), (S2 + .25, (2, 34, -20, 4)), (OFF, (8, 30, -14, 4)), (OFF + .2, (-4, 12, -16, 2)),
      (2.97, (40, 18, 32, 4)), (3.07, (20, 14, 2, 0)), (3.16, (36, 26, 28, 10)), (3.26, (10, 34, -4, 8)), (TURNED, (2, 8, -10, 0)), (P1 - .12, (4, -2, 4, 0)), (P1 + .01, (44, 46, 20, 26)), (P1 + .11, (34, 34, 14, 14)), (P1 + .3, (12, 6, 0, 0)), (4.42, (4, 2, -6, 0)),
      (P2 - .12, (4, -2, 4, 0)), (P2 + .01, (50, 50, 24, 30)), (P2 + .12, (38, 36, 18, 14)), (P2 + .32, (14, 6, 2, 0)), (6.14, (14, 6, 2, 0)), (6.34, (6, 2, -8, 0)), (DART, (6, 2, -8, 0)), (DART + .1, (4, 2, -6, 0))]
# where the one who goes past is, degrees to her left: the feelers know first, then the head, then the front half
EYES = [(3.72, 0), (P1 - .02, 0), (P1 + .06, -14), (P1 + .34, 40), (P1 + .37, 40), (4.42, 0), (P2 - .02, 0), (P2 + .06, -16), (P2 + .33, 42), (P2 + .36, 42), (P3 - .19, -34), (P3 - .16, -34), (P3 + .22, 42), (P3 + .25, 42), (P4 - .16, -36), (P4 - .13, -36), (P4 + .22, 43),
        (P4 + .27, 43), (6.34, 0)]
LIFT = [(S1 - .30, 0), (S1 - .08, 1), (OFF - .04, 1), (OFF + .16, 0)]
COMB = [(S1 - .12, 0), (S1, 1), (S1 + .24, 1), (M1, 0), (S2 - .12, 0), (S2, 1), (S2 + .21, 1), (M2, 0)]
ALONG = [(S1, .1), (S1 + .25, 1), (M1, 1), (S2 - .12, .1), (S2, .1), (S2 + .22, 1)]
LICK = [(S1 + .24, 0), (M1, 1), (M1 + .17, 1), (S2 - .06, 0), (S2 + .21, 0), (M2, 1), (OFF - .06, 1), (OFF + .04, 0)]
PAW = [(S1 - .34, 0), (S1 - .1, 1), (OFF - .08, 1), (OFF + .12, 0)]
JAWS = [(M1 - .06, 0), (M1, 14), (M1 + .22, 14), (M1 + .3, 0), (M2 - .06, 0), (M2, 16), (OFF - .06, 16), (OFF + .06, 0)]
MINE = [(.62, 0), (STOP, 1), (DART + .02, 1), (DART + .34, 0)]
DULL = [(.02, 0), (.24, 1), (DART + .02, 1), (DART + .34, 0)]       # the left feeler is not the walk's from the first moment on


class Her:
    MOUTH, ELBOW = (.3, 1.5, -7.6), (1.0, -.8, .1)      # in the head's own bone; which way the elbow goes when the foot is there

    def __init__(self):
        self.a = a = st.Stander('small')
        self.w = Way(a, (0.0, 0.0, 0.0), [], seconds=SECONDS + 1.5)
        x = self.w.at('x', 0.0)
        assert abs(x - LANE) < .2, x
        self.said, self.real = {}, a.pose
        self.nose = [(b, c) for b in ('head', 'mandible_l', 'mandible_r') for q in a.model.by[b]['cubes'] for c in corners(q)]
        self.rump = [c for q in a.model.by['gaster_back']['cubes'] for c in corners(q)]

    def walking(self, t):
        a = self.a

        def listen(**kw):
            self.said = kw
            return self.real(**kw)
        a.pose = listen
        p = self.w.pose(t)
        a.pose = self.real
        w = {k: v for k, v in self.said.items() if k != 'feet'}
        return {**st.Stander.BASE, **w, 'fl': a.feeler_of(p, 'l'), 'fr': a.feeler_of(p, 'r')}, dict(self.said['feet'])

    def words(self, t):
        w = dict(head=track(HEAD, t), chest=track(CHEST, t), pitch=track(PITCH, t), up=track(UP, t), slide=track(SLIDE, t), roll=track(ROLL, t), waist=track(WAIST, t), belly=track(BELLY, t),
                 fl=track(FL, t), fr=track(FR, t), lift=track(LIFT, t), comb=track(COMB, t), along=track(ALONG, t), yaw=0.0)
        e = [track(EYES, t - d) for d in (-.035, 0, .05, .10)]
        add = lambda k, *v: w.__setitem__(k, tuple(p + q for p, q in zip(w[k], v)))  # noqa: E731
        add('head', .07 * abs(e[1]), .48 * e[1], -.16 * e[1])
        add('chest', 0, .28 * e[2], 0)
        add('waist', 0, -.14 * e[3], 0)
        add('fl', 0, .55 * e[0], 0, .35 * e[0])
        add('fr', 0, -.55 * e[0], 0, -.35 * e[0])
        w['slide'] = (w['slide'][0] + .012 * e[2], w['slide'][1] + .016 * abs(e[2]))          # she leans after them
        # the wiggle before she goes: three to and fro, growing; the front stays still
        g = smooth((t - 6.33) / .1) * smooth((DART + .02 - t) / .06)
        s = g * math.sin(2 * math.pi * (t - 6.33) / .19)
        c = g * math.sin(2 * math.pi * (t - 6.38) / .19)
        w['yaw'] += 2.5 * s
        add('chest', 0, -2.5 * s, 0)
        add('waist', 0, 8 * s, 0)
        add('belly', 0, 16 * c, 0)
        w['slide'] = (w['slide'][0] - .25 * s, w['slide'][1])
        # she rubs the foot between her jaws; breath while she stands
        k = track(LICK, t)
        add('head', 3.5 * k * math.sin(2 * math.pi * (t - M1) / .125), 0, 0)
        w['breath'] = .5 + .5 * math.sin(2 * math.pi * t / 1.1)
        add('belly', 1.2 * math.sin(2 * math.pi * t / 1.1), 0, 0)
        return w

    def elbow(self, p, k, foot, much):
        """The kit's front leg has its knee up, that is in her head when the foot is at her mouth: here it hangs out and down."""
        a, n = self.a, f'leg_{da.SIDE[k[0]]}{k[1]}'
        hip0, knee0, foot0 = a.pivot[n], a.knee[k], a.tip[k]
        goal = [foot0[0] + foot[0], foot0[1] + foot[1], foot0[2] - foot[2]]
        hip = list(a.model.world('thorax', tuple(hip0), p))
        a0, b0 = da.sub(knee0, hip0), da.sub(foot0, knee0)
        out = da.mk.unit([goal[0] - hip[0], 0, goal[2] - hip[2]])
        side = 1 if k[0] == 'l' else -1
        pole = mix((out[0] * .15, 1.0, out[2] * .15), (side * self.ELBOW[0], *self.ELBOW[1:]), much)
        knee, tip, _ = da.mk.two_bone(hip, da.mk.vlen(a0), da.mk.vlen(b0), goal, pole, reach=.995)
        n0, n1 = da.cross(a0, b0), da.cross(da.sub(knee, hip), da.sub(tip, knee))
        r1 = da.mul(da.frame(da.sub(knee, hip), n1), da.tr(da.frame(a0, n0)))
        r2 = da.mul(da.frame(da.sub(tip, knee), n1), da.tr(da.frame(b0, n0)))
        rp, z, one = a._turn('thorax', p), (0, 0, 0), (1, 1, 1)
        p[n], p[n + '_lower'] = (da.euler(da.mul(da.tr(rp), r1)), z, one), (da.euler(da.mul(da.tr(r1), r2)), z, one)
        p[n + '_foot'] = ((-25 * much, 0, 0), z, one)

    def pose(self, t):
        a = self.a
        w0, feet = self.walking(t)
        a.at, a.yaw = self.w.path(t)[:2], self.w.path(t)[2]
        m, dull = track(MINE, t), track(DULL, t)
        w1 = self.words(t)
        # on the way out she shakes her head at it, twice
        w0['head'] = (w0['head'][0], 16 * math.tanh(w0['head'][1] / 16), w0['head'][2])       # her legs are in the way of more
        shake = smooth((t - .30) / .1) * smooth((.74 - t) / .1)
        q = shake * math.sin(2 * math.pi * (t - .30) / .2)
        w0['head'] = (w0['head'][0] + 3 * shake, w0['head'][1] + 9 * q, w0['head'][2] + 9 * q)
        stiff = tuple(x + y for x, y in zip(w1['fl'], (0, 7 * shake * math.sin(2 * math.pi * (t - .36) / .2), 0, 0)))
        w = mix(w0, w1, m)
        w['fl'] = mix(w0['fl'], stiff, dull)
        for k in ('lift', 'comb', 'along'):
            w[k] = w1[k]
        lick, paw = track(LICK, t), track(PAW, t)
        rub = lick * math.sin(2 * math.pi * (t - M1) / .125)
        for _ in range(6):
            if paw or w['lift']:                                      # her two front feet, by where her mouth is now
                p = a.stand(None, feet, floor=0, **{**w, 'lift': 0})
                mouth = a.model.world('head', self.MOUTH, p)
                a.WAIT = mix(st.Stander.WAIT, (mouth[0] + .35, mouth[1] + .25 * rub, mouth[2] - .3 * rub), lick)
                a.POLE = mix(st.Stander.POLE, self.ELBOW, lick)
                rest = a.model.world('thorax', (-1.9, 1.6, -5.2), p)
                goal = mix(rest, (mouth[0] - 1.3, mouth[1] - .5 - .35 * rub, mouth[2] + .1), lick)
                home = a.tip['r1']
                on = [f + (g - h) * s for f, g, h, s in zip((0, 0, 0), goal, home, (1, 1, -1))]
                was = feet['r1']
                hop = {**feet, 'r1': (was[0] + (on[0] - was[0]) * paw, was[1] + (on[1] - was[1]) * paw, was[2] + (on[2] - was[2]) * paw)}
            else:
                hop = feet
            p = a.stand(None, hop, floor=1.0, **w)
            if paw:
                self.elbow(p, 'r1', hop['r1'], paw)
            low = min(a.model.world('gaster_back', c, p)[1] for c in self.rump)
            nose = min(a.model.world(b, c, p)[1] for b, c in self.nose)
            if low >= .05 and nose >= .05:
                break
            if low < .05:                                             # neither end of her goes into the ground
                w['waist'] = (w['waist'][0] - (.12 - low) * 8, *w['waist'][1:])
            if nose < .05:
                w['head'] = (w['head'][0] + (.12 - nose) * 9, *w['head'][1:])
        j = track(JAWS, t) * (1 + .4 * rub)
        for s, d in (('l', 1), ('r', -1)):
            p[f'mandible_{da.SIDE[s]}'] = ((0, -d * j, 0), (0, 0, 0), (1, 1, 1))
        return p


def corners(c):
    o, s = c['origin'], c['size']
    cs = [[o[0] + (k >> 2 & 1) * s[0], o[1] + (k >> 1 & 1) * s[1], o[2] + (k & 1) * s[2]] for k in range(8)]
    return [[q + v for q, v in zip(c['pivot'], da.lab.turn(tuple(da.sub(x, c['pivot'])), c['rotation']))] for x in cs] if 'rotation' in c else cs


def scene():
    h = Her()
    return [h.a], lambda t: {'small': h.pose(t)}, SECONDS


def eye(t):
    """From across the way, before her and low; and from high over the way."""
    k = smooth((t - .3) / .8) * smooth((SECONDS - .1 - t) / .8)
    x, z = LANE * (1 - k) * .7 - 1.2, (0 if t < 4 else -7) * (1 - k)
    return [{'from': [x - 34, 13, z - 24], 'to': [x, 1.2, z], 'fov': 20}, {'from': [x + 16, 24, z - 30], 'to': [x, 1.2, z], 'fov': 20}]


if __name__ == '__main__':
    her = Her()
    for s in (0, STOP, TURNED, P1, P2, DART, 7.2, 7.4, 7.6, SECONDS):
        print(f'{s:.2f}', 'x %.2f  z %.2f  yaw %.1f' % her.w.path(s))
