"""The first one out of the old nest: two feeler tips, a head, a foot; the ground has cooled, it is time; and the small one behind her cannot wait.

The opening of the hole is the line z = 0; she comes out of the dark at +z. Little, below, is the walk of tools/driver_ants_walks.py with a few words
laid over it: small shuffles, a leaning body, feelers and feet told where to go. arrived.py uses it too."""
import math

import driver_ants as da
import driver_ants_walks as ws
from driver_ants_greeting import track
from driver_ants_swipe import ramp

REASON = 'dusk: the ground before the hole has cooled enough to walk on, and somebody has to be the first'
TRUE = ('Seen on driver ants: they march at dusk and by night and keep out of the hot sun; they are blind, the feelers go first; the first ones out are workers who go a '
        'little way and turn back into the nest again and again (from the American Eciton: Schneirla). Seen on many ants: one behind pushes and drums on one who stands in the way. '
        'Invented: the foot that is drawn back, the tall stretch, the start she gives.')
PLACE = 'hole'
IN = {}
OUT = {'scout': .31, 'pusher': .28}
marks = {'tips': .62, 'freeze': 1.12, 'gone': 1.62, 'head': 2.55, 'foot': 2.84, 'tall': 4.0, 'push': 4.62, 'shove': 5.2, 'go': 5.36}
SECONDS = 6.7


# --- the walk with a few words laid over it --------------------------------------------------------------------------------------
class Said(da.Ant):
    """The kit's ant; `more` is added to whatever pose the walk gives her, `feet_more` to where her feet are."""
    more, feet_more = {}, {}

    def pose(self, **kw):
        for k, v in self.more.items():
            o = kw.get(k, (0.0,) * len(v) if isinstance(v, tuple) else 0.0)
            kw[k] = tuple(a + b for a, b in zip(o, v)) if isinstance(v, tuple) else o + v
        if self.feet_more:
            f = dict(kw.get('feet') or {})
            for k, v in self.feet_more.items():
                f[k] = tuple(a + b for a, b in zip(f.get(k, (0, 0, 0)), v))
            kw['feet'] = f
        return super().pose(**kw)


class Little(ws.Mover):
    """marks: as Mover. shuffles, while she stands: [(from, to, strides in halves, stage units ahead (- back)[, to her left])].
    words: {word of Ant.pose: [(t, v)] or a tuple of such lists}, added to the walk's. feel: {'l': [(t, (left, up, ahead) in her units, or a function
    of t that gives it, or ('head', left, up, ahead): the same but going with her head, or None: as the walk has it)]}. steps: {leg: [(from, to, (left, up, ahead) off its place, how high)]}.
    stand: (t, x, z): she is moved so that she is there at t."""

    def __init__(self, name, label, marks, shuffles=(), words=None, feel=None, steps=None, stand=(0, 0, 0), yaw=0.0, seconds=9.0, **kw):
        super().__init__(Said(name, label=label), (0, 0, yaw), marks, seconds=seconds, **kw)
        self.words = {k: tuple(track(x) for x in v) if isinstance(v, tuple) else track(v) for k, v in (words or {}).items()}
        self.feel, self.steps = feel or {}, steps or {}
        L, n = self.L, len(self.L['done'])
        for a, b, strides, far, *left in shuffles:
            r = math.radians(self.path((a + b) / 2)[2])
            fx, fz = -math.sin(r) * far, -math.cos(r) * far
            if left:
                fx, fz = fx + math.cos(r) * left[0], fz - math.sin(r) * left[0]
            for i in range(n):
                t = self.T0 + i / self.N
                k = ramp(t, a, b, .08)
                for line, v in (('done', strides), ('feel', strides), ('x', fx), ('z', fz)):
                    L[line][i] += v * k
                w = min(1.0, max(0.0, min(t - a, b - t) / .07))
                L['amp'][i] = max(L['amp'][i], .75 * w)
                L['v'][i] = max(L['v'][i], abs(far) / (b - a) * w)
        for i in range(n):                          # running round a sharp bend she sets her feet wider and does not wring her neck, as in a turn on the spot
            t = self.T0 + i / self.N
            L['spin'][i] = max(L['spin'][i], ws.smooth(abs(self.bend(t + .05) - self.bend(t - .05)) / .1 / 240))
        x, z, _ = self.path(stand[0])
        L['x'], L['z'] = [v + stand[1] - x for v in L['x']], [v + stand[2] - z for v in L['z']]

    def pose(self, t):
        self.t = t
        self.a.more = {k: tuple(f(t) for f in v) if isinstance(v, tuple) else v(t) for k, v in self.words.items()}
        self.a.feet_more = {}
        for k, steps in self.steps.items():
            at = (0.0, 0.0, 0.0)
            for a, b, to, high in steps:
                if t >= a:
                    u = min(1.0, (t - a) / (b - a))
                    at = tuple(p + (q - p) * ws.smooth(u) + (high * math.sin(math.pi * u) if i == 1 else 0) for i, (p, q) in enumerate(zip(at, to)))
            self.a.feet_more[k] = at
        p = super().pose(t)
        self.a.more, self.a.feet_more = {}, {}
        return p

    def own(self, q):
        """A place on the stage in her own units: (left, up, ahead)."""
        x, f = self.back((*self.a.at, self.a.yaw), (q[0], q[2]))
        return x, q[1] / self.a.size, f

    def _reach(self, p, s, goal, lead):
        keys, t = self.feel.get(s), self.t
        if keys and keys[0][0] < t < keys[-1][0]:
            walk = (goal[0], goal[1], -goal[2])
            i = max(j for j, k in enumerate(keys) if k[0] <= t)

            def place(v):
                if v is None or callable(v):
                    return v(t) if v else walk
                if v[0] == 'head':
                    x, y, z = self.a.model.world('head', (v[1], v[2], -v[3]), p)
                    return x, y, -z
                return v
            near = [(k[0], place(k[1])) for k in keys[max(0, i - 1):i + 3]]
            q = [track([(a, v[j]) for a, v in near])(t) for j in range(3)]
            goal = (q[0], max(.45, q[1]), -q[2])
        # what is further off than the feeler is long is brought in along the line to it
        one, (two, tip) = f'antenna_{da.SIDE[s]}_1', self.tip[s]
        a, b = self.a.pivot[one], self.a.pivot[two]
        root = self.a.model.world('head', tuple(a), p)
        far, most = math.dist(root, goal), .95 * (math.dist(a, b) + math.dist(b, tip))
        if far > most:
            goal = tuple(r + (g - r) * most / far for r, g in zip(root, goal))
        super()._reach(p, s, goal, lead)


def eyes(at, away, fov=22):
    """Two cameras from before her, one on each side: what is behind the opening is dark."""
    return [{'from': [a + b for a, b in zip(at, w)], 'to': list(at), 'fov': fov} for w in away]


# --- the score ----------------------------------------------------------------------------------------------------------------------
def scout():
    go = marks['go']
    high_l, high_r = (2.6, 11.5, 7.6), (-2.6, 11.5, 7.6)
    words = {
        'up': [(2.1, 0), (2.35, -.2), (3.2, -.2), (3.55, 0), (3.72, -.1), (3.98, 1.35), (4.9, 1.2), (go - .10, 1.3), (go - .05, 1.9), (go + .03, .2), (go + .14, -.4), (go + .4, 0)],
        'slide': ([(0, 0)], [(.2, 0), (.6, .5), (1.40, .5), (1.52, -1.3), (1.9, 0), (2.3, .2), (2.7, .5), (2.86, .6), (2.94, -.7), (3.2, -.5), (3.45, .2), (3.7, .4), (3.98, 0), (4.60, 0), (4.68, .75), (4.86, .45), (go - .17, .4),
                             (go - .11, 1.25), (go + .04, 1.0), (go + .3, 0)]),
        'pitch': [(2.1, 0), (2.4, -1.5), (3.3, -1), (3.72, -2), (4.0, 15), (4.6, 14), (4.68, 11.5), (4.9, 14), (go - .13, 14), (go - .05, 4), (go + .1, -2), (go + .4, 0)],
        'chest': ([(2.1, 0), (2.4, -2), (2.8, -4), (2.94, 3), (3.3, -2), (3.72, -2), (4.05, 15), (4.9, 14), (go - .12, 14), (go - .04, 7), (go + .15, 0)], [(2.62, 0), (2.8, 4), (3.1, 4), (3.4, 0)], [(0, 0)]),
        'head': ([(0, 0), (.6, -3), (1.6, 0), (2.1, 0), (2.36, 1), (2.6, -2), (2.80, -4), (2.95, 5), (3.12, -6), (3.4, -4), (3.74, -5), (4.1, 12), (4.85, 10), (go - .13, 10), (go - .05, 17), (go + .12, 0)],
                 [(2.2, 0), (2.42, 9), (2.6, 9), (2.82, 14), (3.0, 16), (3.28, 12), (3.5, 0), (4.05, 0), (4.3, 9), (4.55, -7), (4.85, -8), (go - .05, 0)],
                 [(2.62, 0), (2.8, -6), (3.05, -9), (3.4, 0), (4.05, 0), (4.3, 5), (4.6, -5), (go - .06, 0)]),
        'waist': ([(2.8, 0), (2.96, 6), (3.3, 0), (3.72, 3), (4.05, -1), (4.60, 0), (4.68, -9), (4.86, 0), (go - .17, 0), (go - .08, -17), (go + .1, 4), (go + .35, 0)], [(0, 0)], [(0, 0)]),
        'belly': ([(2.8, 0), (2.98, 9), (3.35, 0), (3.72, 4), (4.12, 0), (4.60, 1), (4.70, -9), (4.9, 1), (go - .16, 1), (go - .07, -20), (go + .12, 9), (go + .4, 0)], [(2.9, 0), (3.04, -5), (3.3, 0)], [(0, 0)]),
        'jaws': [(3.7, 0), (4.0, 5), (4.9, 5), (go - .08, 20), (go + .15, 0)],
    }
    # the feeler tips: out, tap left, tap right, once more left; dead still; gone. Later: down on the ground, on the foot, high in the air
    feel = {'l': [(.05, None), (.34, (1.6, 2.6, 8.6)), (.52, (1.7, 1.7, 9.7)), (.62, (2.5, .3, 9.6)), (.68, (2.5, .3, 9.6)), (.80, (2.4, 3.4, 9.0)), (.93, (2.2, 3.2, 9.1)), (1.02, (3.4, .3, 9.0)), (1.07, (3.4, .3, 9.0)), (1.13, (3.2, 1.1, 9.2)), (1.44, (3.2, 1.1, 9.2)),
                  (1.52, (2.2, 3.2, 7.4)), (2.1, (2.0, 2.4, 8.2)), (2.32, (3.2, .4, 8.9)), (2.40, (3.2, .4, 8.9)), (2.52, (2.4, 1.4, 9.4)), (2.60, (2.9, .3, 9.2)), (2.78, (3.4, 1.0, 9.0)), (2.92, (3.6, 4.6, 7.6)), (3.10, (4.4, 1.2, 7.6)), (3.24, (4.2, 1.0, 7.8)), (3.4, None), (3.66, None),
                  (3.96, (2.6, 9.6, 8.4)), (4.18, high_l), (4.36, (3.8, 10.8, 7.4)), (4.58, (1.6, 11.6, 8.0)), (4.78, (2.8, 11.0, 7.6)), (go - .16, (2.4, 11.4, 7.6)), (go - .06, (4.6, 8.4, 5.4)), (go + .06, (3.6, 4.6, 7.4)), (go + .3, None)],
            'r': [(.05, None), (.38, (-1.6, 2.4, 8.6)), (.56, (-1.8, 1.9, 9.6)), (.72, (-1.9, 3.2, 9.2)), (.83, (-2.7, .3, 9.5)), (.89, (-2.7, .3, 9.5)), (1.00, (-2.6, 2.8, 9.2)), (1.13, (-2.5, 1.4, 9.5)), (1.44, (-2.5, 1.4, 9.5)),
                  (1.50, (-2.2, 3.2, 7.4)), (2.1, (-2.0, 2.4, 8.2)), (2.26, (-2.4, 1.2, 9.3)), (2.44, (-3.0, .3, 9.0)), (2.52, (-3.0, .3, 9.0)), (2.66, (-2.6, 1.8, 9.2)), (2.84, (-2.6, 1.6, 9.2)), (2.94, (-3.4, 4.8, 7.4)), (3.14, (-3.0, 3.0, 8.4)), (3.4, None), (3.70, None),
                  (4.02, (-2.4, 10.0, 8.2)), (4.26, high_r), (4.48, (-1.5, 11.6, 8.0)), (4.68, (-3.8, 10.8, 7.2)), (go - .16, (-3.2, 11.2, 7.4)), (go - .07, (-4.6, 8.0, 5.4)), (go + .04, (-3.6, 4.6, 7.4)), (go + .3, None)]}
    # one foot out, down, back at once, a small shake in the air, and carefully down again. Then the start: all of them off the ground, not quite together
    steps = {'l1': [(2.62, 2.82, (.6, 0, 1.9), 2.4), (2.87, 2.95, (1.4, 3.7, -.6), .3), (2.97, 3.03, (2.3, 2.8, -.2), 0), (3.03, 3.09, (1.0, 3.7, -.7), 0), (3.09, 3.15, (1.9, 2.9, -.3), 0), (3.21, 3.34, (0, 0, 0), 0), (go - .11, go, (.7, 0, 1.0), 1.9), (go + .02, go + .12, (0, 0, 0), .9)],
             'r1': [(go - .13, go - .01, (-.7, 0, 1.0), 2.1), (go + .06, go + .16, (0, 0, 0), .9)], 'l2': [(go - .12, go, (.4, 0, .4), 1.3), (go + .04, go + .14, (0, 0, 0), .7)], 'r2': [(go - .11, go + .01, (-.4, 0, .4), 1.3), (go, go + .1, (0, 0, 0), .7)],
             'l3': [(3.80, 3.92, (-.2, 0, 1.0), .8), (go - .13, go - .01, (0, 0, .5), 1.2), (go, go + .1, (0, 0, 0), .7)], 'r3': [(3.88, 4.00, (.2, 0, 1.0), .8), (go - .12, go, (0, 0, .5), 1.2), (go + .05, go + .15, (0, 0, 0), .7)]}
    shuffles = [(.12, .56, 1.0, 5.2), (1.46, 1.68, 1.0, -4.0), (2.00, 2.50, 2.0, 7.4), (3.32, 3.84, 2.5, 10.3)]
    return Little('medium', 'scout', [(0, 'stop'), (go, 'hurry')], shuffles, words, feel, steps, (0, 0, 9.8))


def pusher():
    b1, b2, go = marks['push'], marks['shove'], marks['go'] + .24
    words = {'up': [(4.3, 0), (4.5, -.2), (b2 - .1, -.3), (b2 + .06, .1), (go, 0)],
             'slide': ([(0, 0)], [(4.4, 0), (b1 - .10, -.3), (b1 + .04, 1.0), (b1 + .14, .8), (b2 - .14, -1.3), (b2 - .08, -1.3), (b2 + .05, 1.5), (b2 + .2, 1.0), (go, 0)]),
             'pitch': [(4.4, 0), (b1, -3), (b2 - .12, -2), (b2 + .05, 3), (go, 0)],
             'chest': ([(4.4, 0), (b1 - .08, -4), (b1 + .06, -1), (b2 - .14, -5), (b2 + .05, 5), (go, 0)], [(0, 0)], [(0, 0)]),
             'head': ([(4.4, 0), (b1 - .08, -2), (b1 + .06, 0), (b2 - .14, -3), (b2 + .06, 6), (b2 + .28, 10), (go, 0)], [(0, 0)], [(b2 + .15, 0), (b2 + .25, 9), (go, 0)]),
             'waist': ([(4.4, 0), (b2 - .14, 5), (b2 + .06, -7), (go, 0)], [(0, 0)], [(0, 0)]), 'belly': ([(4.4, 0), (b1 + .08, -5), (b2 - .1, 6), (b2 + .08, -9), (go, 0)], [(0, 0)], [(0, 0)])}
    feel = {'l': [(4.30, None), (4.46, (3.8, 3.4, 6.8)), (b2 + .1, (4.4, 3.8, 5.8)), (b2 + .24, (2.4, 6.5, 8.4)), (go, (2.2, 5, 8.6)), (go + .2, None)],
            'r': [(4.34, None), (4.50, (-3.8, 3.4, 6.8)), (b2 + .1, (-4.4, 3.8, 5.8)), (b2 + .28, (-2.4, 6.2, 8.4)), (go, (-2.2, 5, 8.6)), (go + .24, None)]}
    return Little('small', 'pusher', [(2.6, 'hurry'), (4.12, 'stop'), (go, 'hurry')], (), words, feel, None, (4.5, 0, -.2))


def scene():
    s, p = scout(), pusher()
    scene.movers = {'scout': s, 'pusher': p}
    return [s.a, p.a], lambda t: {'scout': s.pose(t), 'pusher': p.pose(t)}, SECONDS


def eye(t):
    z = track([(0, -.5), (2.2, -1.5), (3.8, -6), (5.3, -7), (6.7, -20)])(t)
    return eyes((0, 1.8, z), [(30, 11, -26), (-34, 9, -9)])
