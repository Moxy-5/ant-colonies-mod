"""The first one at the new nest: she feels the edge of the hole, looks in, stands quite still; it is good! Back at a run to the next one, a small one with
an egg, drums on her head, and leads her in.

The hole's edge is the line z = -20, ahead. The walk with a few words laid over it (Little) is in first_out.py."""
import driver_ants as da
import driver_ants_care as care
import driver_ants_feeding as fd
import driver_ants_walks as ws
from driver_ants_greeting import track
from first_out import Little, eyes

REASON = 'her feelers meet the edge of the new hole: it is dark, damp and big enough, and the others must be told'
TRUE = ('Seen on many ants (Temnothorax, Eciton): a scout who has found a new home goes in, comes out and fetches others, and a sister is called by quick beats of the feelers on her head and '
        'then follows her in; workers carry eggs in their jaws on such a move. Of driver ants it is only known that the brood is carried in along the trail. Invented: the still moment, the small one taken by surprise.')
PLACE = 'hole'
IN = {'scout': .31, 'nurse': .28}
OUT = {'scout': .31, 'nurse': .28}
SECONDS = 6.9
EDGE = -20.0
marks = {'edge': 1.0, 'in': 1.66, 'out': 2.35, 'good': 2.62, 'meet': 3.45, 'drum': 3.78, 'come': 4.55, 'wait': 4.64, 'after': 5.7}


def scout():
    """She turns twice, each time in a small bow at a run: right about, back to the small one, and right about again."""
    M, S = marks, ws.smooth
    first, last = lambda t: 225 * S((t - M['good']) / .62), lambda t: 135 * S((t - M['come'] - .04) / .60)  # noqa: E731
    d = M['drum']
    beats = [d + v for v in (0, .15, .28, .43, .60, .72)]                # when a feeler hits: left, right, left, right ...: not quite even
    nod = [q for b in beats for q in ((b - .06, 4), (b, -4))]
    words = {
        'up': [(.5, 0), (.8, -.2), (1.55, -.2), (1.8, -.25), (2.3, -.25), (2.44, .9), (2.58, .7), (2.75, 0), (3.08, 0), (3.42, .5), (4.42, .5), (4.60, 0)],
        'slide': ([(0, 0)], [(.9, 0), (1.05, .6), (1.3, .1), (1.5, .5), (1.85, 1.2), (2.28, 1.2), (2.42, -.5), (2.62, 0), (3.5, 0), (3.7, .9), (4.40, .9), (4.54, 0)]),
        'pitch': [(.8, 0), (1.0, -2), (1.55, -2), (1.85, -5), (2.28, -5), (2.44, 7), (2.6, 5), (2.8, 0), (3.08, 0), (3.40, 5), (4.42, 5), (4.6, 0)],
        'chest': ([(.8, 0), (1.0, -3), (1.55, -3), (1.85, -4), (2.28, -4), (2.44, 7), (2.6, 5), (2.8, 0), (3.08, 0), (3.40, 5), (4.42, 5), (4.6, 0)], [(.95, 0), (1.12, 8), (1.34, -9), (1.55, 0)], [(0, 0)]),
        'head': ([(.8, 0), (1.0, 3), (1.55, 3), (1.85, 8), (2.28, 8), (2.44, 10), (2.6, 8), (2.8, 0), (3.2, 0), (3.56, 4)] + [(b, v + 1) for b, v in nod] + [(4.62, 0)],
                 [(.95, 0), (1.14, 13), (1.36, -14), (1.55, 0), (2.44, 0), (2.62, -14), (2.9, -6), (3.2, 0)], [(.95, 0), (1.14, 5), (1.36, -5), (1.55, 0)]),
        'waist': ([(1.5, 0), (1.85, -4), (2.28, -4), (2.42, 5), (2.7, 0), (3.5, 0), (3.74, -5), (4.45, -5), (4.62, 0)], [(0, 0)], [(0, 0)]),
        'belly': ([(1.5, 0), (1.88, -6), (2.28, -6), (2.46, 7), (2.72, 0), (3.5, 0), (3.78, -4)] + [(b + .04, -4 + 3 * (-1) ** i) for i, b in enumerate(beats)] + [(4.66, 0)], [(0, 0)], [(0, 0)]),
        'jaws': [(1.6, 0), (1.85, 6), (2.3, 6), (2.5, 0)],
    }
    on = lambda side, up: lambda t: scene.scout.own(scene.brow(side, up))  # noqa: E731     a place on the small one's head, up above it
    drum = {'l': [], 'r': []}
    for i, b in enumerate(beats):
        s, k = ('l', -1) if i % 2 == 0 else ('r', 1)
        drum[s] += [(b - .075, on(k, 3.2)), (b, on(k, .05)), (b + .035, on(k, .05))]
    feel = {'l': [(.66, None), (.90, (3.9, .4, 9.0)), (1.00, (2.9, .4, 9.6)), (1.12, (1.2, .4, 9.8)), (1.20, (1.6, 2.4, 9.4)), (1.30, (3.6, .4, 9.2)), (1.44, (1.0, .4, 9.8)), (1.56, (2.0, 2.2, 9.4)), (1.80, (3.6, 1.6, 9.2)), (2.10, (3.6, 1.6, 9.2)), (2.17, (3.1, 3.0, 9.2)), (2.24, (3.6, 1.6, 9.2)),
                  (2.42, (2.8, 9.0, 8.2)), (2.60, (3.0, 9.4, 7.8)), (2.80, ('head', 3.0, 4.6, 9.2)), (3.10, ('head', 2.8, 3.0, 9.3)), (3.28, None), (3.42, None), (3.62, on(-1, 1.6))] + drum['l'] + [(4.64, ('head', 3.0, 5.0, 9.0)), (5.10, ('head', 2.8, 3.0, 9.3)), (5.3, None)],
            'r': [(.70, None), (.94, (-1.4, .6, 9.6)), (1.05, (-2.0, 2.4, 9.2)), (1.15, (-3.8, .4, 9.0)), (1.30, (-1.2, .4, 9.8)), (1.38, (-1.8, 2.4, 9.4)), (1.48, (-3.6, .4, 9.2)), (1.60, (-2.4, 2.0, 9.4)), (1.84, (-3.4, 2.0, 9.2)), (2.28, (-3.4, 2.0, 9.2)),
                  (2.46, (-2.8, 8.6, 8.2)), (2.62, (-3.0, 9.6, 7.8)), (2.84, ('head', -3.0, 4.2, 9.2)), (3.12, ('head', -2.8, 2.6, 9.3)), (3.32, None), (3.46, None), (3.68, on(1, 1.6))] + drum['r'] + [(4.68, ('head', -3.0, 5.0, 9.0)), (5.12, ('head', -2.8, 2.6, 9.3)), (5.34, None)]}
    return Little('medium', 'scout', [(0, 'hurry'), (.53, 'stop'), (M['good'], 'hurry'), (3.18, 'stop'), (M['come'], 'hurry')], [(1.56, 1.84, 1.0, 2.4), (2.28, 2.50, 1.0, -2.4), (M['come'] - .18, M['come'] + .06, 1.0, -2.6)],
                  words, feel, bend=lambda t: first(t) + last(t), less=.62)


def nurse():
    M, d, go = marks, marks['drum'], marks['after']
    words = {
        'up': [(3.3, 0), (3.6, -.3), (4.4, -.35), (4.62, .7), (go - .1, .6), (go + .15, 0)],
        'slide': ([(0, 0)], [(3.5, 0), (3.72, -.5), (4.45, -.6), (4.64, -.9), (go - .12, -.8), (go + .1, 0)]),
        'pitch': [(3.4, 0), (3.7, 2), (4.45, 2), (4.64, 7), (go - .1, 6), (go + .1, 0)],
        'chest': ([(3.4, 0), (3.7, 0), (4.45, 0), (4.64, 6), (go - .1, 6), (go + .1, 0)], [(4.8, 0), (5.0, -7), (go - .15, -7), (go + .05, 0)], [(0, 0)]),
        'head': ([(0, 21), (3.6, 21)] + [(d + v + .02, 18 - 2 * (i % 2)) for i, v in enumerate((0, .15, .28, .43, .60, .72))] + [(4.66, 28), (go - .12, 26), (go + .1, 21)], [(3.5, 0), (3.75, 14), (4.45, 14), (4.62, 0), (4.8, 0), (5.02, -9), (go - .15, -9), (go + .05, 0)], [(4.75, 0), (4.95, 9), (go - .15, 9), (go + .05, 0)]),
        'waist': ([(4.4, 0), (4.66, -4), (go - .1, -4), (go + .1, 0)], [(0, 0)], [(0, 0)]), 'belly': ([(4.4, 0), (4.68, 9), (go - .1, 7), (go + .12, 0)], [(0, 0)], [(0, 0)]),
        'jaws': [(0, care.GRASP['small']), (1, care.GRASP['small'])]}
    # her feelers lie round the egg; while she is drummed on they are laid back; then both go straight up: what was that?
    l, r = (3.2, 4.4, 8.6), (-3.2, 4.4, 8.6)
    feel = {'l': [(-1, l), (3.5, l), (3.72, (4.8, 3.6, 6.2)), (4.44, (4.8, 3.6, 6.2)), (4.62, (2.4, 9.6, 6.6)), (5.0, (2.4, 9.6, 6.6)), (5.12, (3.6, 8.2, 7.4)), (5.26, (2.4, 9.6, 6.8)), (go - .06, (2.4, 9.4, 6.8)), (go + .2, l), (20, l)],
            'r': [(-1, r), (3.5, r), (3.72, (-4.8, 3.6, 6.2)), (4.46, (-4.8, 3.6, 6.2)), (4.66, (-2.4, 9.4, 6.6)), (go - .06, (-2.4, 9.4, 6.8)), (go + .2, r), (20, r)]}
    return Little('small', 'nurse', [(0, 'hurry'), (3.22, 'stop'), (go, 'hurry')], (), words, feel, None, (4.0, *MEET))


MEET = (6.2, -3.6)                                   # where the small one stands when she is called


class Egg(da.Body):
    """Held as the nurses hold it: in the tips of the jaws, by the near end (driver_ants_care.py)."""

    def __init__(self):
        super().__init__('egg', size=care.EGG)

    def held(self, a, p):
        x, y, z = care.CARRY['small']
        m = a.world('head', (x, y, z - care.HELD['small']), p)
        self.at, self.yaw, self.lift = (m[0], m[2]), a.yaw, 0.0
        turn = da.mul(da.rot((0, -a.yaw, 0)), fd.basis(a, 'head', p))
        return {'body': (da.euler(turn), tuple(v - q for v, q in zip((0, m[1] / self.size, 0), self.pivot['body'])), (1, 1, 1))}


def scene():
    s, n, e = scout(), nurse(), Egg()
    scene.scout, now = s, {}

    def brow(side, up):
        """On top of the small one's head, a little to one side as the scout sees it; up above it, in the small one's units."""
        q = n.a.world('head', (side * .55, 4.05, -4.2), now['p'])
        return q[0], q[1] + up * n.a.size, q[2]
    scene.brow = brow

    def pose_at(t):
        now['p'] = n.pose(t)
        return {'scout': s.pose(t), 'nurse': now['p'], 'egg': e.held(n.a, now['p'])}
    return [s.a, n.a, e], pose_at, SECONDS


def eye(t):
    z = track([(0, -7), (1.0, -15), (2.5, -14), (3.6, -3), (4.6, -3), (5.3, -7), (6.9, -15)])(t)
    return eyes((1.5, 1.8, z), [(35, 14, 15), (-34, 17, 20)])
