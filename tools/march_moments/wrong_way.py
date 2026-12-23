"""Wrong way: a small one runs back for another load and meets a laden one head on. Both step to the same side, both step back, both stand; then the
small one ducks and shoots through under the big one's legs, past the grub.

Everything is a score in seconds (T below). Under it runs the shared hurry (driver_ants_walks.Mover); this file only gives it counted steps that may go
sideways, and the bodies and feelers a score of their own (driver_ants_greeting). x + is the medium one's left and the small one's right."""
import bisect
import math

import driver_ants as da
import driver_ants_baby as db
import driver_ants_greeting as gr
import driver_ants_walks as ws
from driver_ants_walk import DOWN, Walk

REASON = 'an empty-jawed small one running back to the old nest touches, with her feelers, a laden one coming straight at her'
TRUE = ('Seen on driver ants: brood slung lengthwise under the body, all sizes carry, they are blind and find each other by feeler, the column is so dense that they run over '
        'and under one another. Borrowed: that some walk back against the stream on a move is measured on the American Eciton (about one in ten). '
        'Invented: that both step to the same side twice, the still beat, the lifted leg and the hitch of the grub.')
PLACE = 'stream'
IN = OUT = {'medium': .31, 'grub': .31, 'small': .28}
SECONDS = 6.2
marks = {'meet': 1.0, 'same side': 1.62, 'and back': 2.12, 'still': 2.5, 'duck': 3.12, 'through': 3.5, 'hitch': 4.42}

smooth, glide, track = ws.smooth, db.glide, gr.track
FAST = {k: ws.HURRY[k]['travel'] * da.SIZE[k] / ws.HURRY[k]['period'] for k in ('small', 'medium')}      # stage units a second
GAP = 9.7                                           # from her middle to the other one's when they stand nose to nose
RIGHT, LEFT = 3.5, -3.1                             # how far they step aside (stage)


def steady(n, period, end, brake):
    """Counted strides at an even beat that come to rest at `end`: (from, to, strides, softness at both ends)."""
    return (end - n * period - brake / 2 - .005, end, n, .01, brake)


class Body(gr.Leaning):
    """The kit's ant with something added to the pose the walk gives her, and to single feet: {leg: three tracks (left, up, ahead)}."""
    own, now = {}, 0.0

    def pose(self, **kw):
        feet = dict(kw.get('feet') or {})
        for k, v in self.own.items():
            feet[k] = tuple(a + f(self.now) for a, f in zip(feet.get(k, (0, 0, 0)), v))
        return super().pose(**{**kw, 'feet': feet})


class Goer(ws.Mover, gr.Meeter):
    """The hurry in counted steps, which may go sideways. Where she stands, every foot is under her: a foot that is down through a stand is put down for it."""

    def __init__(self, ant, start, beats, ways, aside=(), heading=lambda t: 0.0, lean=None, feel=None, feet=None):
        """beats: (from, to, strides, ease, ease); ways: the same with stage units along her heading; aside: the same along x."""
        Walk.__init__(self, ant, None, None, **{**ws.EXTRA, **ws.WALKS[ant.name]})
        self.fast, self.foot, self.feel = {**self.g, **ws.HURRY[ant.name]}, 0.0, feel or {'l': [], 'r': []}
        ant.own = {k: [track(x) for x in v] for k, v in (feet or {}).items()}
        self.lean = {k: [track(x) for x in v] if isinstance(v, tuple) else track(v) for k, v in (lean or {}).items()}
        self.end = {}
        for s in 'lr':
            bone = f'antenna_{da.SIDE[s]}_2'
            c = min(next(b for b in ant.data()['bones'] if b['name'] == bone)['cubes'], key=lambda q: sum(p[2] for p in q['c']))['c']
            self.end[s] = (bone, tuple(sum(c[k][i] for k in (0, 2, 4, 6)) / 4 for i in range(3)))
        n, m, g = self.N, round((SECONDS + 2 - self.T0) * self.N) + 1, self.g
        T = [self.T0 + i / n for i in range(m)]
        far = lambda q, t: q[2] * glide(t, q[0], q[1], *q[3:])  # noqa: E731
        done = [.04 + sum(far(q, t) for q in beats) for t in T]
        s = [sum(far(q, t) for q in ways) for t in T]
        v = [(s[min(i + 1, m - 1)] - s[max(i - 1, 0)]) * n / 2 for i in range(m)]
        xs, zs, x, z = [], [], 0.0, 0.0
        for i in range(m):
            xs.append(x + sum(far(q, T[i]) for q in aside))
            zs.append(z)
            a, d = math.radians(heading(T[i] + .5 / n)), s[min(i + 1, m - 1)] - s[i]
            x, z = x - math.sin(a) * d, z - math.cos(a) * d
        ox, oz = xs[round(-self.T0 * n)] - start[0], zs[round(-self.T0 * n)] - start[1]
        self.stands = [(a[1], b[0]) for a, b in zip(beats, beats[1:]) if a[1] < b[0]]
        on = [float(not any(a < t < b for a, b in self.stands)) for t in T]
        w = round(.5 * g['period'] * n)
        amp = [smooth(sum(on[max(0, i - w):i + w + 1]) / len(on[max(0, i - w):i + w + 1])) for i in range(m)]
        idle = [sum(max(1, round((b - a) * g['idle'])) * min(1.0, max(0.0, (t - a) / (b - a))) for a, b in self.stands) for t in T]
        quick = [smooth(abs(q) / FAST[ant.name]) for q in v]
        self.L = dict(v=v, h=quick, beat=on, turned=[0.0] * m, done=done, spin=[0.0] * m, amp=amp, feel=[d + i for d, i in zip(done, idle)],
                      x=[q - ox for q in xs], z=[q - oz for q in zs])
        self.done, self.t0, self.n, self.pace = done, self.T0, n, lambda t: 1.0
        self.path = lambda t: (self.at('x', t), self.at('z', t), heading(t))
        hard = g['travel'] * ant.size / g['period'] / (g['brake'] * g['period'])
        self.L['nod'] = self._spring(g['slow'], g['ring'], g['dip'] / hard)
        self.L['lean'] = self._spring(2.2 * g['slow'], .8, g['lean'] / hard)

    def middle(self, n, off):
        """When the foot of this step is just under her place: the middle of its time on the ground, or the stand it is down for."""
        a, b = self.when(n - off), self.when(n + DOWN - off)
        for s0, s1 in self.stands:
            if a <= s0 + .006 and b >= s1 - .006:
                return (s0 + s1) / 2
        return self.when(n + DOWN / 2 - off)

    def stepped(self, t, off, down, spot):
        if down != DOWN:
            return super().stepped(t, off, down, spot)
        n = math.floor(self.strides(t) + off)
        u, here = self.strides(t) + off - n, spot(self.middle(n, off))
        if u <= down:
            return here, 0.0
        v = (u - down) / (1 - down)
        there = spot(self.middle(n + 1, off))
        return tuple(p + (q - p) * smooth(v) for p, q in zip(here, there)), v

    def pose(self, t):
        self.a.now = t
        self.a.more = {k: tuple(f(t) for f in v) if isinstance(v, list) else v(t) for k, v in self.lean.items()}
        self.tapping, self.lead = {}, 0.0
        p = ws.Mover.pose(self, t)
        self.a.more = {}
        return p


# --- the score ---------------------------------------------------------------------------------------------------------------
UP, HOLD = 1.5, dict(jaws=22, head=-13)            # she walks tall with a grub under her: her own units, degrees
STOP = 1.18                                         # both stand
S1, S2 = (1.62, 1.92), (2.12, 2.5)                 # the two steps aside
DASH, GO = 3.42, 4.72                               # the small one shoots off; the laden one walks on


def medium():
    P = .25                                         # laden she takes shorter, quicker steps at the hurry's own speed, or her legs would not reach
    v = FAST['medium']
    out = 9
    z = -v * (STOP - .06 - .17)
    a = Body('medium')
    still = ('pose', (34, 14), (30, 6))
    y = 2.0
    spot = lambda x, up=y, d=0.0: ('at', (x, up, z - 5.75 + d))  # noqa: E731
    w = Goer(a, (0, 0), [steady(12, P, STOP, .3), (*S1, 1.5, .08, .08), (*S2, 2, .08, .08), (GO, GO + out * P + .15, out, .3, .001)],
             [(STOP - .06 - 10 * P * 1.0 - .17, STOP - .06, v * 10 * P, .001, .34), (GO + .1, GO + .1 + 8 * P + .17, v * 8 * P, .34, .001)],
             [(S1[0] + .03, S1[1] - .03, RIGHT, .1, .1), (S2[0] + .03, S2[1] - .03, LEFT - RIGHT, .1, .1)],
             lean=dict(
                 up=[(0, UP + .28), (.9, UP + .28), (1.2, UP + .05), (2.5, UP - .1), (2.62, UP + .3), (3.14, UP + .2), (3.42, UP + .7), (4.2, UP + .7), (4.44, UP - .3), (4.56, UP + .6), (4.72, UP), (5.1, UP + .28), (7, UP + .28)],
                 pitch=[(0, 9), (1.0, 9), (1.16, 8), (1.35, 9), (2.5, 9), (2.6, 12), (3.2, 11), (3.45, 10), (4.2, 10), (4.42, 4), (4.56, 13), (4.8, 9)],
                 yaw=[(1.5, 0), (1.72, 11), (1.96, 0), (2.08, 0), (2.28, -13), (2.52, 0)],
                 roll=[(1.52, 0), (1.68, -4), (1.95, 3), (2.05, 0), (2.2, 5), (2.48, -3), (2.6, 0), (3.2, 0), (3.45, 8), (4.15, 8), (4.42, 0)],
                 slide=([(1.5, 0), (1.62, .35), (1.85, -.3), (2.02, 0), (2.12, -.4), (2.4, .4), (2.6, 0), (3.2, 0), (3.46, -.8), (4.15, -.8), (4.44, 0)],
                        [(0, 0), (1.0, 0), (1.2, .3), (1.4, 0), (2.5, 0), (2.62, -.6), (3.2, -.5), (4.4, 0)]),
                 jaws=[(0, HOLD['jaws'])],
                 head=([(0, HOLD['head']), (2.48, HOLD['head']), (2.6, -6), (3.2, -7), (3.5, HOLD['head']), (4.44, -10), (4.56, -1), (4.74, HOLD['head'])],
                       [(1.46, 0), (1.6, 11), (1.95, 3), (2.02, 0), (2.12, -13), (2.46, -4), (2.6, 0), (3.5, 0), (3.65, 6), (4.1, 6), (4.4, 0)], [(0, 0)]),
                 waist=([(0, -6), (3.2, -6), (3.45, -12), (4.2, -12), (4.44, -4), (4.6, -10), (4.8, -6)], [(0, 0)], [(0, 0)]),
                 belly=([(0, 0), (4.44, 0), (4.58, 8), (4.85, 0)], [(0, 0)], [(0, 0)])),
             feet=dict(l1=([(3.2, 0), (3.36, .75), (4.80, .75), (4.95, 0)], [(3.2, 0), (3.28, .8), (3.36, 0)], [(3.2, 0), (3.36, -.6), (4.8, -.6), (4.95, 0)]),
                       l2=([(3.32, 0), (3.5, .5), (4.16, .5), (4.34, 0)], [(3.32, 0), (3.5, 2.6), (4.12, 2.6), (4.34, 0)], [(0, 0)]),
                       l3=([(3.28, 0), (3.42, 1.0), (4.24, 1.0), (4.38, 0)], [(3.28, 0), (3.35, .7), (3.42, 0), (4.24, 0), (4.31, .7), (4.38, 0)], [(0, 0)])),
             feel={'l': [(.84, .84, 'walk'), (1.0, 1.12, spot(.5)), (1.26, 1.34, ('pose', (18, 18), (6, 10))), (1.42, 1.5, spot(.6)), (1.66, 1.8, ('pose', (14, 26), (0, 16))),
                         (1.94, 2.04, spot(RIGHT + .5)), (2.2, 2.34, ('pose', (18, 4), (4, 0))), (2.42, 2.5, spot(LEFT + .5)), (2.64, 3.14, still),
                         (3.4, 4.2, ('pose', (30, -6), (24, 0))), (4.5, 4.62, ('pose', (8, 14), (-10, 8))), (4.95, 9, 'walk')],
                   'r': [(.9, .9, 'walk'), (1.12, 1.24, spot(-.5)), (1.4, 1.5, ('pose', (18, 18), (6, 10))), (1.68, 1.82, ('pose', (18, 4), (4, 0))),
                         (1.98, 2.06, spot(RIGHT - .5)), (2.2, 2.34, ('pose', (14, 26), (0, 16))), (2.44, 2.52, spot(LEFT - .5)), (2.68, 3.2, still),
                         (3.45, 4.2, ('pose', (24, 26), (16, 12))), (4.5, 4.62, ('pose', (8, 14), (-10, 8))), (4.95, 9, 'walk')]})
    return w, z


def small(z):
    P, v = ws.HURRY['small']['period'], FAST['small']
    a = Body('small')
    end, n = z - GAP, 16
    out = 20
    spot = lambda x, up=2.0, d=0.0: ('at', (x, up, z - 5.75 + d))  # noqa: E731
    still = ('pose', (44, 16), (30, 4))
    flat = ('pose', (2, 34), (-12, 14))
    turn = [(3.3, 180), (3.5, 218), (3.62, 215), (3.88, 171), (4.12, 171), (4.4, 180)]
    return Goer(a, (0, end - v * (STOP - .05 - .15)), [steady(n, P, STOP + .02, .26), (*S1, 2, .06, .06), (*S2, 3, .06, .06), (DASH, DASH + out * P + .06, out, .12, .001), (DASH, DASH + .95, 1, .15, .5)],
                [(STOP - .05 - 14 * P - .15, STOP - .05, v * 14 * P, .001, .3), (DASH + .04, DASH + .04 + 19 * P + .07, v * 19 * P, .14, .001), (DASH + .04, DASH + .99, v * P, .15, .5)],
                [(S1[0] + .03, S1[1] - .03, RIGHT, .1, .1), (S2[0] + .03, S2[1] - .03, LEFT - RIGHT, .1, .1)], heading=track(turn),
                lean=dict(
                    up=[(1.0, 0), (1.2, .2), (2.5, .2), (2.62, 1.0), (3.12, .9), (3.3, -1.3), (4.2, -1.0), (4.5, 0)],
                    pitch=[(.9, 0), (1.1, -7), (1.3, 3), (1.5, 0), (2.5, 0), (2.62, 13), (3.1, 12), (3.28, 0), (4, 0)],
                    yaw=[(1.5, 0), (1.72, -14), (1.96, 0), (2.08, 0), (2.28, 16), (2.52, 0)],
                    roll=[(1.52, 0), (1.68, 5), (1.95, -4), (2.05, 0), (2.2, -6), (2.48, 4), (2.6, 0)],
                    slide=([(1.5, 0), (1.62, -.4), (1.85, .3), (2.02, 0), (2.12, .5), (2.4, -.4), (2.6, 0)],
                           [(1.0, 0), (1.14, .7), (1.4, 0), (2.5, 0), (2.62, -.9), (3.1, -.9), (3.3, -1.3), (3.4, -1.3), (3.5, .2), (3.8, 0)]),
                    head=([(1.0, 0), (1.2, 8), (2.5, 8), (2.62, 14), (3.12, 14), (3.3, 6), (4.2, 4), (4.5, 0)],
                          [(1.46, 0), (1.6, -16), (1.95, -4), (2.02, 0), (2.12, 18), (2.46, 5), (2.6, 0), (3.1, 0), (3.28, -16), (3.5, 0)], [(0, 0)]),
                    chest=([(2.5, 0), (2.62, 8), (3.12, 8), (3.3, 0)], [(3.1, 0), (3.3, -9), (3.5, 0)], [(0, 0)]),
                    belly=([(1.0, 0), (1.12, -14), (1.35, 0), (2.5, 0), (2.62, 14), (3.12, 12), (3.3, -5), (4.2, -5), (4.5, 0)], [(0, 0)], [(0, 0)]),
                    waist=([(3.1, 0), (3.3, -4), (4.2, -4), (4.5, 0)], [(0, 0)], [(0, 0)])),
                feel={'r': [(.84, .84, 'walk'), (1.0, 1.12, spot(.5)), (1.24, 1.34, ('pose', (24, 16), (6, 10))), (1.42, 1.5, spot(.6)), (1.66, 1.8, ('pose', (14, 26), (0, 16))),
                            (1.94, 2.04, spot(RIGHT + .5)), (2.2, 2.34, ('pose', (18, 4), (4, 0))), (2.42, 2.5, spot(LEFT + .5)), (2.62, 3.12, still), (3.32, 4.1, flat), (4.5, 9, 'walk')],
                      'l': [(.9, .9, 'walk'), (1.12, 1.24, spot(-.5)), (1.4, 1.5, ('pose', (24, 16), (6, 10))), (1.68, 1.82, ('pose', (18, 4), (4, 0))),
                            (1.98, 2.06, spot(RIGHT - .5)), (2.2, 2.34, ('pose', (14, 26), (0, 16))), (2.44, 2.52, spot(LEFT - .5)), (2.66, 3.14, still), (3.34, 4.1, flat), (4.5, 9, 'walk')]})


class Scene:
    def __init__(self):
        big, z = medium()
        self.meet = gr.Meeting(big, small(z))
        self.big = big
        self.load = db.Load(da.Grub('grub_mature', size=.43, label='grub'), ('fold_0', (0, 3.6, -3.2), 1.0), ('fold_7', (0, 1.4, 6.25), .55))
        self.actors = [big.a, self.load.a, self.meet.w['small'].a]
        # the grub hangs from the jaws, so its tail comes after her when she steps aside, and swings on when she stops: two soft springs
        n = big.N
        x, z_ = big.L['x'], big.L['z']
        self.tail = {}
        for name, line, k in (('side', x, 1.5), ('along', z_, .16)):
            q, u, out = 0.0, 0.0, []
            for i in range(len(line)):
                out.append(q)
                j = min(max(i, 1), len(line) - 2)
                push = (line[j + 1] - 2 * line[j] + line[j - 1]) * n * n * k
                u += (-15 ** 2 * q - 2 * .35 * 15 * u - push) / n
                q += u / n
            self.tail[name] = out

    bite = .12
    jaw_mid = db.Porter.jaw_mid

    def swing(self, name, t):
        q = self.tail[name]
        return q[min(max(round((t - self.big.T0) * self.big.N), 0), len(q) - 1)]

    def grub(self, t, p):
        self.a = self.big.a
        jaw = self.a.world('body', self.a.pivot['body'], p) and [0, 0, 0]
        x, y, z = self.jaw_mid(p)
        s, r = self.a.size, math.radians(self.a.yaw)
        jaw = [self.a.at[0] + s * (x * math.cos(r) + z * math.sin(r)), y * s, self.a.at[1] + s * (-x * math.sin(r) + z * math.cos(r))]
        beat = self.big.at('amp', t) * math.sin(2 * math.pi * (self.big.strides(t) - .2))
        side, along = max(-16, min(16, self.swing('side', t))), max(-1, min(1, self.swing('along', t)))
        wake = track([(2.5, 0), (2.7, 1), (4.0, .4), (4.44, 1), (4.9, 0)])(t)
        lift = track([(0, .35), (1.0, .35), (2.5, .3), (3.2, .3), (3.45, .8), (4.2, .8), (4.42, .15), (4.55, .95), (4.72, .3), (5, .35)])(t)
        return self.load.hang(jaw, self.a.yaw + side, max(.05, lift + .3 * along + .06 * beat), sway=.6 * side + 2.5 * beat + 4 * wake * math.sin(11 * t),
                              curl=-7 + 4 * along, roll=2 * beat, head=(4 + 3 * wake * math.sin(8 * t), 6 * wake * math.sin(11 * t - 1), 0))

    def __call__(self, t):
        out = dict(self.meet(t))
        out['grub'] = self.grub(t, out['medium'])
        return out


def scene():
    s = Scene()
    return s.actors, s, SECONDS


def eye(t):
    """Two cameras that stand still while they dither, or nobody could see that they step aside: low from the side where she runs through, and high before them."""
    k = smooth((t - 4.5) / 1.4)
    z = -21 - 2 * smooth((1.1 - t) / 1.1) + 1.5 * smooth((t - 3.2) / .8) - 6 * k
    far = 1 + .35 * smooth((1.0 - t) / 1.0) + .55 * k
    a, b = (0, 1.4, z), (0, 1.0, z)
    return [{'from': [a[0] + 37 * far, a[1] + 15 * far, a[2] - 24 * far], 'to': list(a), 'fov': 24}, {'from': [b[0] + 7 * far, b[1] + 40 * far, b[2] - 25 * far], 'to': list(b), 'fov': 24}]
