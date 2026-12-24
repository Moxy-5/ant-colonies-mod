"""Trunk wrestling, "Bet you can't!" (2026-12-23): two that shove for fun, body first (tools/elephant_play.py).

    python tools/elephant_wrestle.py <folder> [bulls|calves] [--check|--strip]        (else: the two films)

The bulls: a cocky one (A, left in the side view) shakes his head at a stubborn one (B) and flicks his trunk; B thinks about it, then comes. They lock
trunks and shove: B drives him back, A digs in and drives B back, B stops dead and heaves; A flies off, shakes himself and storms in again. Even.
They let go, blow out, stand beside each other, and A cannot leave it: one last flick. (Real ones spar with heads up and loose,
trunks twined, brows pressing lightly, with pauses: ElephantVoices; Poole and Granli 2011.)

GRIPS: how the two trunks lie round each other from catching hold to slipping loose, [(seconds, A's trunk, B's)] for each lock: searched for with
both heads where they are at that moment, so that the trunks wind, touch and do not cut. If the heads move otherwise, they must be searched for again.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from elephant_act import Act  # noqa: E402
from elephant_play import Play, check, film, smooth, strip  # noqa: E402
from elephant_trunk_scenes import bump  # noqa: E402

CHEEK = ('head', (-15, 58, -46))
GRIPS = {
    'bulls': [
        [
            (3.65, [-10.42, 10.92, -7.95, -138.91, 0.84, -0.27, -1.07, -0.69, 1.24, 0.49], [7.82, 3.89, -2.3, -9.38, 0.62, 0.15, 0.29, -0.71, 0.98, 0.65]),
            (3.8, [-3.24, 9.53, -19.55, -171.32, 0.3, 0.08, -1.16, -0.7, 1.23, 0.43], [11.79, 6.35, -4.81, -13.03, 0.19, 0.55, 0.77, -0.77, 0.95, 0.65]),
            (3.95, [-9.08, 15.39, -4.05, -194.4, 0.59, 0.47, -0.79, -0.73, 1.23, 0.44], [16, -4.59, -9.28, -10.14, 0.43, 0.17, 0.1, -0.71, 0.95, 0.57]),
            (4.1, [-12.64, 13.06, -16.42, -156.23, 0.9, 0.64, -1.06, -0.72, 1.28, 0.45], [15.31, -5.85, -1.59, -21.54, 0.21, 0.16, -0.29, -0.52, 0.95, 0.61]),
            (4.32, [-9.35, 14.99, -12.16, -172.69, 1.02, 0.36, -0.75, -0.65, 1.26, 0.51], [16, -1, -5.68, -14.15, 0.07, 0.31, 0, -0.73, 1.02, 0.65]),
            (4.53, [-8.26, 16, -12.39, -170.67, 0.94, 0.46, -1.15, -0.69, 1.21, 0.48], [15.12, -1.56, -8.95, -34.15, 0.37, 0.11, 0.09, -0.7, 0.97, 0.57]),
            (4.75, [-10.56, 16, -8.85, -176.86, 0.65, 0.44, -1.03, -0.65, 1.18, 0.46], [15.59, -6.28, -10.69, -17.27, 0.02, 0.24, 0.04, -0.67, 0.99, 0.58]),
            (4.96, [-8.08, 14.57, -9.14, -156.6, 1.11, 0.38, -1.02, -0.7, 1.19, 0.41], [16, -3.97, -9.24, -3.23, 0.13, 0.2, 0.15, -0.62, 0.98, 0.53]),
            (5.18, [-11.01, 16, -11.38, -166.87, 0.92, 0.56, -0.85, -0.66, 1.2, 0.48], [15.35, -5.35, -8.63, -11.48, 0.23, 0.27, 0.07, -0.7, 0.98, 0.55]),
            (5.4, [-9.7, 14.64, -10.18, -179.15, 1.31, 0.06, -0.74, -0.64, 1.18, 0.41], [14.41, -1.68, -8.55, -8.53, -0.37, 0.29, 0.19, -0.71, 1, 0.49]),
            (5.61, [-12.65, 15.13, -11.05, -191.34, 1.06, 0.4, -0.55, -0.64, 1.18, 0.5], [9.4, -1.23, -7.26, -20.51, -0.45, 0.1, 0.33, -0.69, 0.99, 0.6]),
            (5.83, [-8.37, 15.91, -11.83, -168.17, 0.79, 0.44, -0.57, -0.69, 1.16, 0.46], [15.08, -3.12, -10.07, -16.76, 0.28, 0.25, 0.3, -0.66, 0.98, 0.58]),
            (6.04, [-9.68, 16, -13.57, -167.49, 0.74, 0.38, -0.53, -0.73, 1.15, 0.4], [16, -2.52, -9.06, -37.69, 0.31, 0.17, 0.29, -0.67, 0.98, 0.6]),
            (6.26, [-8.63, 15.97, -11.4, -167.85, 0.73, 0.4, -0.42, -0.67, 1.15, 0.45], [14.35, -1.53, -11.1, -33.8, 0.33, 0.07, 0.37, -0.64, 0.97, 0.58]),
            (6.48, [-8.57, 15.95, -10.87, -170.12, 0.66, 0.49, -0.41, -0.71, 1.15, 0.43], [15.08, -0.34, -10.71, -36.09, 0.43, -0.01, 0.41, -0.64, 0.98, 0.58]),
            (6.69, [-10.82, 15.14, -11.75, -200, 0.7, 0.47, -0.33, -0.66, 1.24, 0.46], [15.5, 1.46, -8.03, -26.27, 0.34, 0.15, 0.58, -0.64, 0.95, 0.54]),
            (6.91, [-12.26, 13.88, -10.86, -171.43, 0.75, 0.42, -0.48, -0.72, 1.18, 0.43], [14.6, -2.06, -12.34, -49.85, 0.31, -0.12, 0.5, -0.56, 0.98, 0.59]),
            (7.12, [-9.4, 15.89, -8.09, -181.77, 0.71, 0.41, -0.37, -0.73, 1.16, 0.43], [15.28, -3.38, -13.69, -27.14, 0.35, -0.12, 0.45, -0.62, 0.98, 0.58]),
            (7.34, [-9.57, 15.3, -8.49, -183.86, 1.17, 0.69, -0.45, -0.74, 1.18, 0.42], [14.8, -3.92, -11.62, -8.57, 0.08, -0.1, 0.6, -0.6, 0.99, 0.6]),
            (7.56, [-10.73, 16, -1.74, -183.32, 1.16, 0.41, -0.5, -0.66, 1.24, 0.43], [13.45, -2.98, -11.35, -43.71, 0.64, 0.25, 0.36, -0.68, 0.98, 0.6]),
            (7.77, [-10.66, 16, -3.04, -180.03, 1.02, 0.52, -0.33, -0.74, 1.21, 0.47], [14.38, -1.46, -11.91, -18.92, 0.82, 0.26, 0.16, -0.57, 0.98, 0.56]),
            (7.99, [-12.97, 16, 1.81, -200, 0.7, 0.8, -0.24, -0.8, 1.26, 0.49], [10.02, -2.57, -14.36, -28.88, 0.09, -0.17, 0.44, -0.72, 0.96, 0.58]),
            (8.2, [-12.19, 15.78, 6.85, -200, 0.84, 0.65, -0.44, -0.77, 1.19, 0.44], [13.39, -2.32, -13.25, -13.33, 0.45, 0.23, 0.38, -0.6, 0.97, 0.6]),
            (8.42, [-14.15, 15.05, 5.79, -193.55, 1.01, 0.39, -0.47, -0.72, 1.2, 0.47], [13.81, -1.98, -11.75, -5.58, 0.56, 0.26, 0.33, -0.58, 0.96, 0.58]),
            (8.64, [-16, 14.46, 0.85, -194.85, 0.84, 0.5, -0.67, -0.79, 1.17, 0.45], [14.77, 3.8, -9.67, -28.31, 0.54, 0.14, 0.39, -0.61, 0.97, 0.57]),
            (8.85, [-12.9, 14.62, 4.49, -198.09, 0.97, 0.44, -0.52, -0.82, 1.17, 0.45], [16, -0.17, -10.6, -35.84, 0.41, 0.18, 0.4, -0.58, 0.99, 0.56]),
            (9.07, [-15.75, 15.96, 4.01, -186.69, 0.74, 0.44, -0.54, -0.82, 1.16, 0.46], [14.86, 0.15, -11.09, -30.07, 0.43, 0.14, 0.34, -0.57, 0.99, 0.58]),
            (9.28, [-13.91, 10.85, 4.19, -164.96, 0.56, 0.72, -0.77, -0.82, 1.14, 0.41], [13.59, 4.79, -15.27, -29.2, 0.55, 0.15, 0.49, -0.56, 1.02, 0.56]),
            (9.5, [-16, 15.91, 6.57, -176.51, 0.4, 0.54, -0.8, -0.82, 1.18, 0.44], [14.12, 3.49, -14.04, -28.37, 0.38, 0.15, 0.4, -0.6, 0.98, 0.56]),
            (9.62, [-15.72, 14.97, 2.97, -197.35, 0.33, 0.72, -0.7, -0.76, 1.16, 0.42], [13.68, 5.78, -16.15, -12.93, 0.8, 0.12, 0.52, -0.61, 1, 0.58]),
            (9.73, [-16, 12.19, -4.3, -200, -0.04, 0.87, -0.62, -0.92, 1.18, 0.47], [16, 11.09, -12.36, 39.23, 0.58, 0.67, 0.39, -0.59, 1.02, 0.6]),
            (9.85, [-12.38, 14.64, 3.38, -150.32, 0.06, 0.46, -0.55, -0.75, 1.16, 0.4], [8.9, 16, -14.25, -34.39, 0.43, 0.11, 0.45, -0.57, 1.02, 0.56]),
        ],
        [
            (12.25, [1.54, 12.16, -7.01, -58.77, -1.2, 0.91, 0.16, -0.84, 1.04, 0.42], [-4.14, 15.39, -7.47, -40.23, -1.12, 1.36, -0.72, -0.88, 1.14, 0.51]),
            (12.4, [0.52, 13.19, -9.22, -56.26, -1.14, 0.78, 0.15, -0.83, 1.03, 0.4], [-6.27, 15.15, -10.03, -51.47, -1.25, 1.43, -0.77, -0.88, 1.13, 0.49]),
            (12.55, [-1.82, 16, -9.95, -92.6, -1.21, 1.03, 0.04, -0.86, 0.99, 0.37], [-7.04, 13.29, -9.68, -50.7, -1.41, 1.23, -0.83, -1, 1.13, 0.5]),
            (12.7, [-4.96, 12.87, -13.75, -20.1, -1.17, 0.59, -0.01, -0.84, 1.03, 0.32], [-15, 15.89, -10.48, 27.64, -1.11, 1.38, -0.48, -0.8, 1.09, 0.47]),
            (12.95, [-6.02, 14.4, -19.76, -35.51, -1.23, 1.16, -0.01, -0.86, 1.07, 0.46], [-5.84, 16, -11.81, -27.25, -1.6, 0.66, -0.34, -0.9, 1.22, 0.44]),
            (13.2, [-6.43, 12.65, -13.43, -33.28, -0.87, 0.75, -0.53, -0.81, 0.95, 0.44], [-9.08, 13.52, -10.35, -8.54, -1.05, 1.12, -0.56, -0.96, 1.14, 0.45]),
            (13.45, [-14.43, 14.49, -12.96, -16.9, -1.55, 0.5, -0.33, -0.85, 0.99, 0.31], [-6.76, 12.77, -9.69, -30.26, -1.17, 0.97, -0.57, -0.92, 1.15, 0.37]),
            (13.57, [-2.59, 15.48, -9.33, -36.64, -1.29, 0.78, -0.17, -0.86, 0.97, 0.37], [-4.87, 15.8, -11.95, -25.99, -1.6, 0.69, -0.52, -0.89, 1.13, 0.41]),
            (13.68, [1.54, 9.82, -4.13, -67.14, -1.26, 1.15, -0.44, -0.88, 0.97, 0.41], [-6.91, 13.76, -10.08, -3.36, -1.6, 0.99, -0.3, -1, 1.09, 0.48]),
            (13.8, [-7.06, 7.83, -11.36, -24.83, -1.59, 1.6, -0.6, -0.83, 0.98, 0.31], [-13.41, 16, -13.99, -68.53, -1.16, 1.58, -0.66, -0.85, 1.15, 0.39]),
        ],
    ],
}


def env(t, a, b, c, d):
    """0 before a, 1 from b to c, 0 after d."""
    return smooth((t - a) / (b - a)) * (1 - smooth((t - c) / (d - c)))


def wave(t, pace, late=0.0):
    return math.sin(2 * math.pi * pace * t - late)


def add(*parts):
    out = {}
    for part in parts:
        for n, v in part.items():
            v = v if isinstance(v, tuple) else (v,)
            old = out.get(n, (0,) * len(v))
            out[n] = tuple(a + b for a, b in zip(old, v))
    return out


def shake(t, a, b, pace=2.2, size=1.0):
    """The head thrown from side to side, the neck before it, the trunk after it."""
    e = size * env(t, a, a + .25, b - .3, b)
    return {'neck': (0, 7 * e * wave(t, pace), 0), 'head': (0, 15 * e * wave(t, pace, .7), 11 * e * wave(t, pace, 1.2)), 'chest': (0, 3 * e * wave(t, pace, -.5), 0),
            'swing': (0, 9 * e * wave(t, pace, 1.9)), 'ears': (9 * e * wave(t, pace, .7), 0, 0, -9 * e * wave(t, pace, .7), 0, 0)}


def strain(t, *spans):
    """All its might and nothing moves: a fast tremble, and slow heaves that come from the hips."""
    e = max(env(t, a, a + .25, b - .2, b) for a, b in spans)
    return {'head': (.7 * e * wave(t, 6.3), .5 * e * wave(t, 5.1), 1.2 * e * wave(t, 1.6)), 'chest': (.5 * e * wave(t, 6.3, 1), 0, 0),
            'forward': 1.2 * e * wave(t, 1.6, .4), 'tail': (5 * e * wave(t, 3.1), 7 * e * wave(t, 2.3), 0)}


def level(t, *spans):
    """The idle clip sways the head to and fro (4.8 s): not while two heads are locked, or the tusks cross."""
    e = max(env(t, a, a + .4, b - .4, b) for a, b in spans) * math.sin(2 * math.pi * t / 4.8)
    return {'neck': (0, -1.5 * e, 0), 'head': (0, -3.8 * e, 0)}


def flaps(t, a, b, pace=2.0, size=12):
    e = size * env(t, a, a + .2, b - .25, b) * wave(t, pace)
    return {'ears': (e, .3 * e, 0, e, .3 * e, 0)}


def breath(t, deep=1.0, every=3.2, late=0.0):
    x = deep * wave(t, 1 / every, late)
    return {'chest': (-.8 * x, 0, 0), 'neck': (.7 * x, 0, 0)}


class Wrestler(Play):
    """A Play whose feet can slide: slips [(leg, from, to, how far back, of its own way)]; the next step takes it up again.
    grips: the locks of GRIPS that it has a part in, and which of the two it is; between a lock's ends only these lead its trunk."""
    def __init__(self, *args, slips=(), grips=((), 0), **more):
        self.slips = slips
        super().__init__(*args, **more)
        for lock in grips[0]:
            self.aim = [k for k in self.aim if not lock[0][0] - .08 < k[0] < lock[-1][0] + .08] + [(t, [*two[grips[1]], 1, 0, 'between']) for t, *two in lock]
        self.aim.sort(key=lambda k: k[0])

    def feet(self, t):
        out = super().feet(t)
        for leg, a, b, far in self.slips:
            lift = next(((up, land) for up, land, *_ in self.moves[leg] if up >= b - .01), (self.length, self.length + 1))
            f = smooth((t - a) / (b - a)) * (1 - smooth((t - lift[0]) / (lift[1] - lift[0])))
            if f:
                back, *rest = out[leg]
                out[leg] = (back + far * f * self.size, *rest)
        return out


# --- the two bulls ---------------------------------------------------------------------------------------------------------
STEPPING = {'fl': (-11, 0, 0), 'fr': (-8, 0, 0), 'bl': (-7, 0, 0), 'br': (-11, 0, 0)}      # (driving ahead in a walk, whose feet reach out under a lean: a strut all the same)


def low(**new):
    """Shoving: the whole body one slanting strut behind the brow."""
    return Act(**{**dict(forward=13, chest=(4, 0, 0), hips=(-3, 0, 0), neck=(-7, 0, 0), head=(-3, 0, 0), ears=(14, 6, 0), gaze=(1, 0), tail=(22, 0, 5),
                         feet={'fl': (-5, 0, 0), 'fr': (-1, 0, 0), 'bl': (1, 0, 0), 'br': (-5, 0, 0)}), **new})


def back(**new):
    """Being shoved: it hangs back on its heels, its front feet braced before it, its head pushed up, its chin in (tusks low)."""
    return Act(**{**dict(forward=-7, chest=(-4, 0, 0), hips=(4, 0, 0), neck=(-12, 0, 0), head=(1, 0, 0), jaw=12, ears=(28, 12, 0), gaze=(1, .3), tail=(40, 0, 10),
                         feet={'fl': (9, 0, 0), 'fr': (6, 0, 0), 'bl': (10, 0, 0), 'br': (6, 0, 0)}), **new})


HOLDS = (3.4, 10.2), (11.9, 14.2)                         # their heads together


def cocky_life(t):
    return add(breath(t), level(t, *HOLDS), shake(t, .5, 1.75), flaps(t, 2.2, 3.0, 1.9), strain(t, (5.85, 6.95), (8.35, 9.25), (12.6, 13.4)), flaps(t, 9.45, 10.45, 2.6, 14),
               shake(t, 10.35, 11.35, 2.6, .9), flaps(t, 13.7, 14.8, 1.6, 9), flaps(t, 15.0, 15.8, 2.2, 10),
               {'shut': (.9 * bump(t, .25, .45) + bump(t, 7.15, 7.35) + bump(t, 11.25, 11.45),) * 2, 'tail': (0, 14 * wave(t, 1.1) * env(t, .5, 1, 2.8, 3.3), 0)})


def stubborn_life(t):
    return add(breath(t, late=1.0, every=3.7), level(t, *HOLDS), strain(t, (4.45, 5.65), (5.85, 6.95), (8.35, 9.45), (12.6, 13.4)), flaps(t, 10.05, 11.25, 1.4, 10), flaps(t, 13.8, 14.9, 1.5, 9),
               {'shut': (bump(t, 1.0, 1.25) + bump(t, 2.35, 2.55),) * 2, 'tail': (0, 9 * wave(t, .7) * env(t, .2, 1, 14, 15.5), 0)})


def cast():
    ease = Act()
    a = Wrestler('', [
        (0.0, (0, 24), 0, ease),
        (0.3, (0, 24), 0, Act(forward=-2, neck=(3, 0, 0), head=(4, 0, 0), ears=(4, 0, 0), gaze=(1, 0))),
        (0.8, (0, 24), 0, Act(forward=3, neck=(-11, 0, 0), head=(-8, 0, 0), ears=(24, 14, 0), jaw=12, gaze=(1, 0), tail=(45, 0, 10), feet={'fr': (4, 0, 0)})),
        (1.35, (0, 24), 0, Act(forward=2, neck=(-9, 0, 0), head=(-6, 0, 0), ears=(24, 14, 0), jaw=14, gaze=(1, 0), tail=(45, 0, 10), feet={'fr': (4, 0, 0)})),
        (1.7, (0, 24), 0, Act(forward=-5, chest=(2, 0, 0), neck=(2, 5, 0), head=(6, 6, 6), ears=(10, 4, 0), jaw=4, gaze=(1, 0), tail=(25, 0, 0), feet={'fr': (4, 0, 0)},
                              trunk=[5, 20, -36, 62, .2, .1, -.6, -1, 1.0, .5])),
        (2.0, (0, 24), 0, Act(forward=7, chest=(-3, 0, 0), neck=(-13, 0, 0), head=(-10, 0, 0), ears=(32, 18, 0), jaw=18, gaze=(1, 0), tail=(60, 0, 15), feet={'fr': (4, 0, 0)},
                              trunk=[0, 68, -106, -135, 0, 0, -.2, -1, 1.15, .4])),
        (2.35, (0, 24), 0, Act(forward=2, neck=(-13, 0, 4), head=(-10, -5, 9), ears=(26, 14, 0), jaw=16, shut=.35, gaze=(1, .2), tail=(55, 0, 15), feet={'fr': (6, 0, 6)},
                               trunk=[3, 48, -88, -60, .1, 0, -.4, -1, 1.0, .45])),
        (2.81, (0, 24), 0, Act(forward=-2, neck=(-14, 0, 3), head=(-10, 5, -7), ears=(24, 14, 0), jaw=14, shut=.35, gaze=(1, .2), tail=(50, 0, 15))),
        (3.2, (0, 24), 0, Act(forward=-5, chest=(3, 0, 0), neck=(-6, 0, 0), head=(-2, 0, 0), ears=(30, 14, 0), gaze=(1, 0), tail=(35, 0, 5))),
        (3.6, (0, 13), 0, Act(forward=2, neck=(-10, 0, 0), head=(-6, 0, 0), jaw=10, ears=(24, 10, 0), gaze=(1, 0), tail=(40, 0, 10))),
        (3.95, (-2, 5), 0, low(forward=11)),
        (4.15, (-2, 5), 0, low(forward=8, neck=(-10, 0, 0), head=(-8, 0, 3), ears=(24, 10, 0), shut=.6)),
        (4.75, (-2, 14), 0, back()),
        (5.55, (-2, 34), 0, back(head=(-1, 0, 3), jaw=18)),
        (6.05, (-2, 38), 0, low(forward=5, neck=(-9, 0, 0), jaw=6, shut=.3)),
        (6.75, (-2, 38), 0, low(forward=9, chest=(6, 0, 0), shut=.55, head=(0, 0, -3))),
        (7.4, (-2, 20), 0, low(forward=10, feet=STEPPING)),
        (8.15, (-2, 4), 0, low(forward=11, feet=STEPPING, head=(-3, 0, 5))),
        (8.65, (-2, 4), 0, low(forward=11, neck=(-8, 0, 0), shut=.3)),
        (9.25, (-2, 5), 0, low(forward=8, neck=(-9, 0, 0), head=(-5, 0, -3), jaw=8, shut=.5)),
        (9.55, (-2, 14), 0, back(forward=-10, neck=(-12, 0, 0), head=(-12, 0, 0), jaw=24, ears=(38, 18, 0))),
        (9.95, (-2, 36), 0, Act(forward=-7, side=3, pitch=-3, roll=3, chest=(-6, 0, 0), hips=(6, -5, 0), neck=(-17, 0, 0), head=(-15, 0, 9), jaw=26, ears=(42, 24, 0), gaze=(1, .4), tail=(78, 0, 20),
                              trunk=[-4, 74, -98, -140, -.2, .3, 0, -1, 1.1, .45])),
        (10.5, (0, 62), 0, Act(forward=-6, side=-2, pitch=1, roll=-3, chest=(6, 0, 0), hips=(-3, 4, 0), neck=(4, 0, 0), head=(6, 0, -5), jaw=6, ears=(20, 4, 0), tail=(30, 0, 0))),
        (11.05, (0, 62), 0, Act(forward=0, neck=(5, 0, 0), head=(6, 0, 0), shut=.8, ears=(12, 0, 0), tail=(15, 0, 0))),
        (11.5, (0, 62), 0, Act(forward=-6, chest=(4, 0, 0), neck=(-4, 0, 0), head=(0, 0, 0), ears=(30, 12, 0), gaze=(1, 0), tail=(55, 0, 10))),
        (12.5, (2, 16), 1, low(feet=STEPPING)),
        (12.9, (7, 10), 5, low(feet=STEPPING, forward=10, neck=(-12, 0, 0), head=(-7, 0, 4), jaw=8)),
        (13.4, (10, 8), 7, low(forward=5, neck=(-11, 0, 0), head=(-7, 0, -5), jaw=8, shut=.4, ears=(8, 2, 0))),
        (13.9, (12, 8), 7, Act(forward=-2, chest=(4, 0, 0), neck=(5, 0, 0), head=(7, 0, 0), jaw=10, shut=.8, ears=(-6, -4, 0), tail=(8, 0, 0))),
        (14.95, (5, 1), 45, Act(forward=1, neck=(-3, 4, 0), head=(-2, 8, 0), ears=(8, 2, 0), gaze=(.8, 0), tail=(15, 0, 0))),
        (15.2, (5, 1), 45, Act(forward=-1, side=-1, neck=(0, 7, 0), head=(2, 12, -5), ears=(14, 6, 0), gaze=(.8, 0), tail=(35, 0, 5),
                               trunk=[-1, 20, -46, 50, 0, 0, -.6, -1, 1.0, .5])),
        (15.5, (5, 1), 45, Act(forward=4, side=3, neck=(-9, 12, 0), head=(-7, 18, 5), jaw=16, ears=(26, 14, 0), gaze=(.8, 0), tail=(60, 0, 15),
                               trunk=[-4, -1, 6, -110, .7, .4, -.2, -1, 1.1, .45], on=CHEEK)),
        (15.7, (5, 1), 45, Act(forward=5, side=4, neck=(-9, 13, 0), head=(-7, 18, 5), jaw=16, ears=(28, 14, 0), gaze=(.8, 0), tail=(60, 0, 15),
                               trunk=[-2, 0, 2, -100, .7, .4, -.2, -1, 1.15, .45], on=CHEEK)),
        (16.0, (5, 1), 45, Act(forward=0, neck=(-9, 3, 0), head=(-8, 3, 7), jaw=14, shut=.5, ears=(20, 12, 0), tail=(50, 0, 10),
                               trunk=[4, 40, -84, -70, 0, 0, -.5, -1, 1.0, .5])),
        (16.6, (5, 1), 45, ease)], more=cocky_life, walk=[(4.15, 6.05, 4), (6.75, 8.65, 5), (9.25, 10.5, 3), (11.5, 13.4, 5), (13.9, 14.95, 3)],
        grips=(GRIPS.get('bulls', ()), 0),
        trunks=[(2.62, [0, 64, -102, -130, 0, 0, -.3, -1, 1.1, .42]), (2.95, [0, 26, -72, -20, 0, 0, -.6, -.9, 1.0, .5]), (3.55, [7, 58, -88, -95, .2, .3, -.2, -1, 1.05, .45])],
        slips=[('fr', 6.0, 6.3, 3), ('bl', 8.6, 8.85, 6)])
    b = Wrestler('', [
        (0.0, (0, -206), 180, ease),
        (0.9, (0, -206), 180, Act(forward=1, neck=(3, 0, 0), head=(3, 0, 0), shut=.15)),
        (1.3, (0, -206), 180, Act(forward=1, side=2, roll=2, neck=(2, 4, 0), head=(1, 7, 5), ears=((26, 10, 0), (4, 0, 0)), gaze=(1, 0))),
        (1.85, (0, -206), 180, Act(forward=1, side=2, roll=2, neck=(1, 4, 0), head=(0, 8, 6), ears=((28, 10, 0), (6, 0, 0)), gaze=(1, .3))),
        (2.1, (0, -206), 180, Act(forward=-7, chest=(-3, 0, 0), neck=(-8, 0, 0), head=(-8, 0, 0), ears=(34, 10, 0), shut=.5, gaze=(1, .5), tail=(20, 0, 0))),
        (2.45, (0, -206), 180, Act(forward=-2, neck=(-3, 0, 0), head=(-2, 0, 0), ears=(12, 2, 0), gaze=(1, 0))),
        (2.75, (0, -206), 180, Act(forward=-6, chest=(5, 0, 0), hips=(-3, 0, 0), neck=(4, 0, 0), head=(6, 0, 0), shut=.35, ears=(20, 4, 0), gaze=(1, 0), tail=(20, 0, 0))),
        (3.2, (0, -199), 180, Act(forward=1, neck=(0, 0, 0), head=(2, 0, 0), shut=.3, ears=(16, 2, 0), gaze=(1, 0), tail=(24, 0, 0))),
        (3.7, (0, -174), 180, Act(forward=4, neck=(-4, 0, 0), head=(0, 0, 0), shut=.2, ears=(14, 4, 0), gaze=(1, 0), tail=(24, 0, 0))),
        (3.95, (4, -166), 180, low(forward=11)),
        (4.15, (4, -159), 180, low(forward=11, head=(0, 0, 0), shut=.5)),
        (4.75, (4, -137), 180, low(forward=10, feet=STEPPING, shut=.25)),
        (5.55, (4, -119), 180, low(forward=10, feet=STEPPING, chest=(6, 0, 0), shut=.35)),
        (6.05, (4, -122), 180, low(head=(0, 0, 0), shut=.45)),
        (6.75, (4, -125), 180, low(forward=9, head=(0, 0, 3), shut=.6)),
        (7.4, (4, -132), 180, back(jaw=6, shut=.3)),
        (8.15, (4, -151), 180, back(forward=-9, jaw=14, shut=0)),
        (8.65, (4, -158), 180, low(forward=6, chest=(6, 0, 0), jaw=0, shut=.5)),
        (9.25, (4, -156), 180, low(forward=8, chest=(8, 0, 0), neck=(-3, 0, 0), head=(2, 0, 0), shut=.8, ears=(6, 0, 0))),
        (9.55, (4, -146), 180, low(feet=STEPPING, forward=13, neck=(-10, 0, 0), head=(-6, 0, 0), ears=(30, 10, 0), shut=0)),
        (10.0, (4, -140), 180, Act(forward=10, chest=(3, 0, 0), neck=(2, 0, 0), head=(4, 0, 0), ears=(16, 4, 0), tail=(30, 0, 0), feet={'fl': (8, 0, 0)})),
        (10.55, (4, -140), 180, Act(forward=-1, chest=(-4, 0, 0), neck=(-13, 0, 0), head=(-6, 0, 0), ears=(22, 12, 0), gaze=(1, -.4), shut=.35, tail=(40, 0, 10))),
        (11.55, (4, -140), 180, Act(forward=-2, chest=(-4, 0, 0), neck=(-14, 0, 0), head=(-6, 0, 4), ears=(20, 10, 0), gaze=(1, -.4), shut=.4, tail=(40, 0, 10))),
        (11.95, (4, -140), 180, Act(forward=-4, chest=(4, 0, 0), neck=(-4, 0, 0), head=(0, 0, 0), ears=(30, 8, 0), gaze=(1, 0), tail=(25, 0, 0))),
        (12.5, (3, -144), 181, back(forward=-4)),
        (12.9, (1, -151), 185, low(feet=STEPPING, forward=6, neck=(-12, 0, 0), head=(-7, 0, -4), jaw=4)),
        (13.4, (0, -150), 187, low(forward=5, neck=(-11, 0, 0), head=(-7, 0, 5), jaw=6, shut=.5, ears=(8, 2, 0))),
        (14.0, (-3, -149), 187, Act(forward=-2, chest=(4, 0, 0), neck=(6, 0, 0), head=(8, 0, 0), jaw=8, shut=.95, ears=(-8, -4, 0), trunk=[2, 36, -90, -60, .1, 0, -.4, -1, 1.05, .5])),
        (15.1, (0, -138), 137, Act(forward=1, neck=(1, 0, 0), head=(2, 4, 0), shut=.3, ears=(0, 0, 0))),
        (15.5, (0, -138), 137, Act(forward=1, neck=(1, 0, 0), head=(2, 4, 0), shut=.3, ears=(0, 0, 0))),
        (15.75, (0, -138), 137, Act(forward=-1, side=3, roll=2, neck=(-3, 5, 0), head=(-4, 8, -8), shut=(.5, 1), ears=((8, 4, 0), (32, 14, 0)), tail=(20, 0, 0))),
        (16.1, (0, -138), 137, Act(forward=0, neck=(-2, -4, 0), head=(-1, -9, 4), shut=.2, gaze=(1, 0), ears=((4, 2, 0), (16, 6, 0)), tail=(10, 0, 0))),
        (16.6, (0, -138), 137, ease)], more=stubborn_life, walk=[(2.75, 3.95, 3), (3.95, 6.05, 5), (6.75, 8.65, 4), (9.25, 10.0, 2), (11.95, 13.4, 2), (14.0, 15.1, 3)],
        grips=(GRIPS.get('bulls', ()), 1),
        trunks=[(14.4, None), (3.55, [6, 24, -78, -50, .2, 0, -.6, -1, 1.0, .5])],
        slips=[('br', 6.3, 6.6, 5), ('bl', 8.75, 9.05, 6)])
    return [a, b]


# --- two calves: the same game, a scene of its own -------------------------------------------------------------------------
def sit(**new):
    """Plop: on its bottom, its hind feet poking out before it, its front legs still propping it up."""
    return Act(**{**dict(forward=-12, down=4, pitch=-40, chest=(14, 0, 0), neck=(8, 0, 0), head=(4, 0, 0), ears=(30, 18, 0), gaze=(1, 0), jaw=12, tail=(50, 0, 0),
                         feet={'bl': (20, 6, 0), 'br': (20, -6, 0), 'fl': (3, 0, 0), 'fr': (3, 0, 0)}), **new})


CALF_HOLDS = (4.3, 8.2), (11.4, 13.0)


def wiggle(t, a, b, pace=2.6):
    """The whole calf wags, from the tail to the ears."""
    e = env(t, a, a + .2, b - .25, b)
    return {'hips': (0, 10 * e * wave(t, pace), 3 * e * wave(t, pace)), 'chest': (0, -6 * e * wave(t, pace, .5), 0), 'side': 2 * e * wave(t, pace), 'roll': 2.5 * e * wave(t, pace, .4),
            'tail': (0, 24 * e * wave(t, pace, .8), 0)}


def show_off_life(t):
    return add(breath(t, 1.2, 2.3), level(t, *CALF_HOLDS), wiggle(t, .45, 1.8), shake(t, .6, 1.75, 2.6, 1.1), shake(t, 4.0, 4.5, 3.2, .5), strain(t, (4.9, 6.4), (7.2, 7.8), (11.8, 12.6)),
               wiggle(t, 6.6, 7.4, 2.9), flaps(t, 8.35, 9.0, 2.6, 13), shake(t, 10.3, 11.05, 3, 1.1), wiggle(t, 10.95, 11.4, 3), flaps(t, 14.3, 15.0, 2.8, 12),
               {'shut': (bump(t, 2.65, 2.85) + bump(t, 9.0, 9.14) + bump(t, 9.2, 9.34),) * 2, 'head': (0, 14 * bump(t, 9.3, 9.8), 0)})


def grump_life(t):
    return add(breath(t, 1.2, 2.6, 1.0), level(t, *CALF_HOLDS), shake(t, 4.0, 4.5, 3.0, .6), strain(t, (4.9, 6.4), (7.2, 7.9), (11.8, 12.6)), flaps(t, 8.7, 9.5, 2.4, 10),
               wiggle(t, 2.45, 2.85, 3), wiggle(t, 14.2, 15.0, 2.4),
               {'shut': (bump(t, 1.5, 1.7) + bump(t, 9.9, 10.1),) * 2, 'tail': (0, 12 * wave(t, 1.3) * env(t, .3, .8, 2.3, 2.6), 0)})


def cast_calves():
    ease, dug = Act(), {'fl': (-3, 0, 0), 'fr': (1, 0, 0), 'bl': (2, 0, 0), 'br': (-4, 0, 0)}
    a = Wrestler('calf', [
        (0.0, (0, 12), 0, ease),
        (0.35, (0, 12), 0, Act(forward=-3, chest=(3, 0, 0), neck=(4, 0, 0), head=(6, 0, 0), ears=(6, 0, 0), gaze=(1, 0), tail=(20, 0, 0))),
        (0.8, (0, 12), 0, Act(forward=2, neck=(-11, 0, 0), head=(-10, 0, 4), ears=(26, 16, 0), jaw=18, gaze=(1, 0), tail=(70, 0, 10))),
        (1.55, (0, 12), 0, Act(forward=2, neck=(-11, 0, 0), head=(-10, 0, -4), ears=(26, 16, 0), jaw=18, gaze=(1, 0), tail=(70, 0, 10))),
        (1.85, (0, 12), 0, Act(forward=-7, chest=(4, 0, 0), neck=(4, 6, 0), head=(8, 8, 8), ears=(8, 2, 0), jaw=4, gaze=(1, 0), tail=(40, 0, 0), trunk=[9, 18, -34, 70, .4, .3, -.6, -1, 1.0, .5])),
        (2.12, (0, 12), 0, Act(forward=9, chest=(-4, 0, 0), neck=(-14, 0, 0), head=(-12, 0, 0), ears=(36, 20, 0), jaw=24, gaze=(1, 0), tail=(80, 0, 15), feet={'fr': (6, 0, 0)},
                               trunk=[0, 72, -104, -150, 0, 0, -.1, -1, 1.15, .4])),
        (2.4, (0, 12), 0, Act(forward=5, side=6, roll=3, neck=(-15, 0, 0), head=(-12, 0, 10), ears=(24, 22, 0), jaw=18, shut=.6, tail=(70, 0, 15), feet={'fr': (8, -4, 8)},
                              trunk=[7, 88, -78, -165, .3, .2, 0, -1, 1.05, .5])),
        (2.75, (2, 13), 0, Act(forward=-2, side=-3, roll=-3, neck=(0, 0, 0), head=(3, 0, -6), ears=(8, 2, 0), jaw=6, tail=(40, 0, 0))),
        (3.15, (2, 13), 0, Act(forward=-3, neck=(-12, 0, 0), head=(-7, 0, 0), ears=(36, 18, 0), jaw=8, gaze=(1, 0), tail=(60, 0, 10))),
        (3.45, (1, 13), 0, Act(forward=-5, chest=(4, 0, 0), neck=(0, 0, 0), head=(5, 0, 0), ears=(28, 8, 0), gaze=(1, 0), tail=(50, 0, 0), trunk=[8, 18, -40, 60, .4, .3, -.6, -1, 1.0, .5])),
        (3.75, (-1, 8), 0, Act(forward=8, chest=(5, 0, 0), neck=(10, 0, 0), head=(16, 0, 0), shut=.8, ears=(14, 4, 0), tail=(50, 0, 0), trunk=[7, 14, -30, 80, .3, .2, -.4, -1, .95, .5])),
        (4.0, (-1, 11), 0, Act(forward=-7, chest=(-3, 0, 0), neck=(-10, 0, 0), head=(-6, 0, 6), shut=1, ears=(32, 16, 0), jaw=14, tail=(30, 0, 0))),
        (4.4, (-1, 11), 0, Act(forward=0, neck=(-8, 0, 0), head=(-4, 0, 0), ears=(22, 8, 0), jaw=8, gaze=(1, 0), tail=(45, 0, 0))),
        (4.75, (-1, 10), 0, low(forward=11, feet=dug, tail=(50, 0, 5))),
        (5.15, (-1, 16), 0, back(forward=-6, tail=(55, 0, 10))),
        (5.75, (-1, 26), 0, back(forward=-8, head=(-2, 0, 4), jaw=20, tail=(60, 0, 10))),
        (6.2, (-1, 28), 0, low(forward=7, feet=dug, shut=.5, chest=(6, 0, 0))),
        (6.85, (-1, 16), 0, low(forward=10, feet=STEPPING, neck=(-10, 0, 0), jaw=14, tail=(75, 0, 10))),
        (7.35, (-1, 6), 0, low(forward=10, feet=STEPPING, neck=(-12, 0, 0), head=(-5, 0, 4), jaw=18, tail=(80, 0, 15))),
        (7.75, (-1, 4), 0, low(forward=8, feet=dug, neck=(-10, 0, 0), jaw=8, shut=.3, tail=(60, 0, 0))),
        (8.0, (-1, 8), 0, back(forward=-10, neck=(-14, 0, 0), head=(-8, 0, 0), jaw=24, ears=(40, 22, 0), tail=(80, 0, 20))),
        (8.25, (0, 17), 0, Act(forward=-9, pitch=-10, side=2, roll=3, chest=(-3, 0, 0), neck=(-14, 0, 0), head=(-12, 0, 6), jaw=26, ears=(44, 26, 0), tail=(80, 0, 20),
                               feet={'fl': (8, 0, 6), 'bl': (6, 0, 0)}, trunk=[4, 84, -86, -165, .2, 0, 0, -1, 1.1, .5])),
        (8.5, (0, 22), 0, sit(down=8, neck=(12, 0, 0), head=(10, 0, 0), jaw=4, shut=.8, ears=(20, 0, 0))),
        (8.7, (0, 22), 0, sit(down=4, neck=(2, 0, 0), head=(-2, 0, 0), ears=(44, 26, 0), jaw=20)),
        (8.95, (0, 22), 0, sit(gaze=(1, .4))),
        (9.55, (0, 22), 0, sit(head=(2, 0, 8), ears=(36, 20, 0), gaze=(1, .4))),
        (9.8, (0, 22), 0, sit(down=8, forward=-8, neck=(14, 0, 0), head=(10, 0, 0), jaw=0, shut=.5, ears=(16, 0, 0))),
        (10.05, (0, 21), 0, Act(forward=6, down=2, pitch=6, chest=(8, 0, 0), hips=(-8, 0, 0), neck=(14, 0, 0), head=(10, 0, 0), shut=.6, ears=(10, 0, 0), tail=(60, 0, 0), feet={'bl': (8, 3, 0), 'br': (2, -3, 0)})),
        (10.35, (0, 21), 0, Act(forward=-2, neck=(-4, 0, 0), head=(0, 0, 0), ears=(20, 8, 0), tail=(40, 0, 0))),
        (11.0, (0, 21), 0, Act(forward=0, neck=(2, 0, 0), head=(4, 0, 0), ears=(16, 4, 0), shut=.3, tail=(40, 0, 0))),
        (11.25, (0, 21), 0, Act(forward=-8, chest=(6, 0, 0), neck=(4, 0, 0), head=(6, 0, 0), ears=(36, 12, 0), gaze=(1, 0), tail=(80, 0, 10))),
        (11.65, (0, 14), 0, Act(forward=4, neck=(-4, 0, 0), head=(-2, 0, 0), ears=(24, 8, 0), gaze=(1, 0), tail=(80, 0, 10))),
        (11.95, (0, 8), 1, low(feet=STEPPING, forward=10, tail=(70, 0, 10))),
        (12.35, (2, 5), 5, low(feet=STEPPING, forward=8, neck=(-11, 0, 0), jaw=12, tail=(60, 0, 10))),
        (12.7, (4, 5), 7, low(forward=5, feet=dug, neck=(-10, 0, 0), head=(-6, 0, -4), jaw=8, shut=.4, ears=(8, 2, 0))),
        (13.05, (5, 5), 7, Act(forward=-2, chest=(4, 0, 0), neck=(6, 0, 0), head=(9, 0, 0), jaw=12, shut=.8, ears=(-6, -4, 0))),
        (13.75, (2, 1), 45, Act(forward=1, neck=(-3, 0, 0), head=(-4, -4, 0), shut=.2, ears=(8, 2, 0), tail=(20, 0, 0))),
        (14.05, (2, 1), 45, Act(forward=1, neck=(-3, 0, 0), head=(-4, -4, 0), shut=.35, ears=(6, 2, 0), tail=(20, 0, 0))),
        (14.3, (2, 1), 45, Act(forward=-5, side=-3, down=3, pitch=-9, neck=(-10, -4, 0), head=(-8, -6, 6), jaw=20, ears=(44, 24, 0), gaze=(1, 0), tail=(70, 0, 20))),
        (14.7, (2, 1), 45, Act(forward=1, neck=(-10, 8, 0), head=(-8, 12, 6), jaw=18, shut=.3, ears=(22, 14, 0), gaze=(.8, 0), tail=(60, 0, 10))),
        (15.4, (2, 1), 45, ease)], more=show_off_life, grips=(GRIPS.get('calves', ()), 0),
        walk=[(4.75, 6.2, 4), (6.2, 7.75, 5), (7.75, 8.5, 2), (11.25, 12.35, 4), (13.05, 13.75, 3)],
        trunks=[(3.05, [0, 22, -66, -10, 0, 0, -.6, -.9, 1.0, .5], None), (13.4, None)])
    b = Wrestler('calf', [
        (0.0, (0, -88), 180, ease),
        (0.8, (0, -88), 180, Act(forward=1, neck=(4, 0, 0), head=(4, 0, 0), shut=.15)),
        (1.15, (0, -88), 180, Act(forward=2, side=3, neck=(-2, 5, 0), head=(-2, 6, 14), ears=((30, 14, 0), (4, 0, 0)), gaze=(1, .2))),
        (1.45, (0, -88), 180, Act(forward=2, side=3, neck=(-2, 5, 0), head=(-2, 6, 14), ears=((30, 14, 0), (4, 0, 0)), gaze=(1, .2))),
        (1.85, (0, -88), 180, Act(forward=2, side=-3, neck=(-2, -5, 0), head=(-2, -6, -14), ears=((4, 0, 0), (30, 14, 0)), gaze=(1, .2))),
        (2.2, (0, -88), 180, Act(forward=-7, chest=(-3, 0, 0), neck=(-9, 0, 0), head=(-8, 0, 0), ears=(38, 12, 0), shut=.5, gaze=(1, .5), tail=(20, 0, 0))),
        (2.5, (0, -88), 180, Act(forward=-1, neck=(0, 0, 0), head=(2, 0, 0), ears=(20, 4, 0), shut=.35, gaze=(1, 0))),
        (2.75, (0, -88), 180, Act(forward=-9, chest=(8, 0, 0), hips=(-5, 0, 0), neck=(6, 0, 0), head=(9, 0, 0), shut=.35, ears=(36, 6, 0), gaze=(1, 0), tail=(75, 0, 0))),
        (3.2, (0, -71), 180, Act(forward=3, neck=(-2, 0, 0), head=(4, 0, 0), shut=.3, ears=(30, 10, 0), gaze=(1, 0), tail=(75, 0, 0), trunk=[8, 18, -40, 60, .4, .3, -.6, -1, 1.0, .5])),
        (3.75, (1, -45.5), 180, Act(forward=8, chest=(5, 0, 0), neck=(10, 0, 0), head=(16, 0, 0), shut=.8, ears=(14, 4, 0), tail=(60, 0, 0), trunk=[7, 14, -30, 80, .3, .2, -.4, -1, .95, .5])),
        (4.0, (1, -52), 180, Act(forward=-7, chest=(-3, 0, 0), neck=(-10, 0, 0), head=(-6, 0, -6), shut=1, ears=(32, 16, 0), jaw=10, tail=(30, 0, 0))),
        (4.4, (1, -56), 180, Act(forward=0, neck=(-4, 0, 0), head=(0, 0, 0), ears=(20, 6, 0), shut=.3, gaze=(1, 0), tail=(35, 0, 0))),
        (4.75, (1, -61), 180, low(forward=11, feet=dug, shut=.3)),
        (5.15, (1, -48), 180, low(forward=10, feet=STEPPING, shut=.35)),
        (5.75, (1, -38), 180, low(forward=10, feet=STEPPING, chest=(6, 0, 0), shut=.4)),
        (6.2, (1, -41), 180, low(forward=9, feet=dug, chest=(6, 0, 0), shut=.6)),
        (6.85, (1, -47), 180, back(forward=-6, jaw=6, shut=.2)),
        (7.35, (1, -57), 180, back(forward=-8, jaw=10)),
        (7.75, (1, -65), 180, low(forward=10, feet=dug, chest=(8, 0, 0), neck=(-4, 0, 0), head=(1, 0, 0), shut=.7)),
        (8.0, (1, -58), 180, low(feet=STEPPING, forward=13, neck=(-9, 0, 0), ears=(32, 10, 0))),
        (8.3, (1, -54), 180, Act(forward=8, chest=(4, 0, 0), neck=(2, 0, 0), head=(4, 0, 0), ears=(14, 4, 0), tail=(40, 0, 0), feet={'fl': (6, 0, 0)})),
        (8.65, (1, -54), 180, Act(forward=-6, chest=(-3, 0, 0), neck=(-12, 0, 0), head=(-4, 0, 0), ears=(42, 16, 0), gaze=(1, 0), jaw=8, tail=(30, 0, 0))),
        (9.1, (1, -54), 180, Act(forward=2, neck=(-4, 0, 0), head=(0, 0, 14), ears=((34, 14, 0), (10, 2, 0)), gaze=(1, 0), tail=(30, 0, 0))),
        (9.6, (1, -54), 180, Act(forward=8, chest=(3, 0, 0), neck=(-3, 0, 0), head=(0, 0, 10), ears=((34, 14, 0), (14, 4, 0)), gaze=(1, 0), tail=(35, 0, 0), feet={'fr': (6, 0, 0)},
                                trunk=[0, 38, -98, -85, 0, 0, -.5, -1, 1.15, .45])),
        (10.05, (1, -54), 180, Act(forward=-4, neck=(-9, 0, 0), head=(-4, 0, 0), ears=(30, 10, 0), gaze=(1, 0), tail=(30, 0, 0))),
        (11.0, (1, -54), 180, Act(forward=-1, neck=(-12, 0, 0), head=(-5, 0, 3), ears=(20, 10, 0), gaze=(1, -.3), shut=.35, tail=(50, 0, 10))),
        (11.5, (1, -54), 180, Act(forward=-5, chest=(5, 0, 0), neck=(-3, 0, 0), head=(2, 0, 0), ears=(32, 8, 0), gaze=(1, 0), tail=(40, 0, 0))),
        (11.95, (1, -56), 181, back(forward=-3)),
        (12.35, (1, -61), 185, low(feet=STEPPING, forward=5, neck=(-11, 0, 0), jaw=6, shut=.3)),
        (12.7, (0, -61), 187, low(forward=5, feet=dug, neck=(-10, 0, 0), head=(-6, 0, 4), jaw=6, shut=.5, ears=(8, 2, 0))),
        (13.05, (-1, -61), 187, Act(forward=-2, chest=(4, 0, 0), neck=(6, 0, 0), head=(9, 0, 0), jaw=8, shut=.95, ears=(-8, -4, 0))),
        (13.75, (0, -56), 137, Act(forward=0, neck=(0, -4, 0), head=(1, -8, 0), shut=.3, gaze=(1, 0), ears=(6, 0, 0))),
        (13.95, (0, -56), 137, Act(forward=-2, side=1, neck=(2, -7, 0), head=(4, -12, 5), shut=.35, gaze=(1, 0), ears=(12, 4, 0), tail=(30, 0, 0), trunk=[6, 22, -52, 45, .3, .2, -.6, -1, 1.0, .5])),
        (14.2, (0, -56), 137, Act(forward=4, side=-4, neck=(-9, -13, 0), head=(-7, -18, -5), jaw=14, ears=(26, 12, 0), gaze=(1, 0), tail=(60, 0, 10),
                                  trunk=[4, 0, 5, -105, -.7, -.6, -.3, -1, 1.15, .45], on=('head', (14, 58, -44)))),
        (14.36, (0, -56), 137, Act(forward=4, side=-4, neck=(-9, -13, 0), head=(-7, -18, -5), jaw=16, ears=(28, 14, 0), gaze=(1, 0), tail=(65, 0, 10),
                                   trunk=[2, 1, 3, -100, -.7, -.6, -.3, -1, 1.15, .45], on=('head', (14, 58, -44)))),
        (14.75, (0, -56), 137, Act(forward=-1, neck=(-11, -4, 0), head=(-8, -4, -6), jaw=16, shut=.5, ears=(22, 14, 0), tail=(60, 0, 10))),
        (15.4, (0, -56), 137, ease)], more=grump_life, grips=(GRIPS.get('calves', ()), 1),
        walk=[(2.75, 3.75, 3), (3.75, 4.75, 2), (4.75, 6.2, 5), (6.2, 7.75, 4), (7.75, 8.3, 2), (11.5, 12.7, 3), (13.05, 13.75, 3)])
    return [a, b]


SIDE, QUARTER = (1, .1, -.05), (.95, .13, -.3)
SCENES = {      # the cast, the story's shots, and close on heads and touch
    'wrestle': (cast, [(0, 3.35, SIDE, 'both', (120, 108)), (3.35, 9.3, QUARTER, 'both', (92, 86)), (9.3, 12.2, SIDE, 'both', 112), (12.2, 16.6, SIDE, 'both', (98, 80))],
                [(0, 3.6, SIDE, 'heads', 72), (3.6, 9.4, SIDE, 'heads', 40), (9.4, 12.3, SIDE, 'heads', 74), (12.3, 13.9, SIDE, 'heads', 40), (13.9, 16.6, SIDE, 'heads', (56, 46))]),
    'calves': (cast_calves, [(0, 2.7, SIDE, 'both', (52, 48)), (2.7, 7.9, QUARTER, 'both', (46, 38)), (7.9, 11.7, SIDE, 'both', 48), (11.7, 15.4, SIDE, 'both', (44, 35))],
               [(0, 3.4, SIDE, 'heads', 36), (3.4, 7.9, SIDE, 'heads', 22), (7.9, 11.8, SIDE, 'heads', 38), (11.8, 15.4, SIDE, 'heads', (24, 26))]),
}


if __name__ == '__main__':
    folder, name = sys.argv[1], 'calves' if 'calves' in sys.argv else 'wrestle'
    who, story, close = SCENES[name]
    if '--check' in sys.argv:
        check(who, quick=False)
    elif '--strip' in sys.argv:                                # four pictures a second, as the story's cameras see them
        strip(who, f'{folder}/{name}.png', [k / 4 for k in range(round(who()[0].length * 4))], shots=story, cols=8)
    else:
        film(who, f'{folder}/{name}.mp4', story)
        film(who, f'{folder}/{name}_close.mp4', close)
