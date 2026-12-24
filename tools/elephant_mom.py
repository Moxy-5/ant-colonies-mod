"""Mom's touch, "You're safe." (2026-12-23): a frightened calf and its mother, played by tools/elephant_play.py.

    python tools/elephant_mom.py <folder> film|close|check [--quick]|look <seconds ...>

She dozes; something scares the calf and it scurries to her, looking back. She hears it, turns, takes a step (2.5); it bumps into her front leg
(3.25). Oh, you. She turns her whole front to it, her trunk goes over it and round its rump (5.4) and draws it in; her chest leans over it, a
front foot closes round it (6.8), they rock as one. It still trembles, and looks back once more (8); so she looks there too, tall, ears wide: I have
seen it (9.4). Only then all of it lets go against her leg (10.9). Two slow pats, a push from behind and a surprised hop (13), it trots off; her
trunk's tip on its back, its chin goes up (15.3).
A `yaw` here turns the way `turned` does: + to -x.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from elephant_act import Act  # noqa: E402
from elephant_play import Play, check, film, strip  # noqa: E402
from elephant_trunk_scenes import bump, smooth  # noqa: E402


def round_front(turned, x=0.0, z=-18.0):
    """Where she stands when she turns about her front feet, which stay near (x, z)."""
    a = math.radians(turned)
    return x + 18 * math.sin(a), z + 18 * math.cos(a)


# places on the calf for her trunk's tip (it stands crosswise before her legs, its left side out)
RIBS, SIDE, SHOULDER = ('body', (24, 42, 14)), ('body', (24, 42, -3)), ('chest', (24, 44, -16))
RUMP, BEHIND = ('hips', (20, 46, 34)), ('hips', (0, 46, 38))


def swell(t, a, b, c, d):
    """0 before a, 1 from b to c, 0 after d."""
    return smooth((t - a) / (b - a)) * (1 - smooth((t - c) / (d - c)))


def rocking(t):
    """They rock as one: (ahead, to her side), the same pixels of the stage for both."""
    e, q = swell(t, 6.4, 7.4, 8.4, 9.0) + 1.3 * swell(t, 10.0, 10.8, 11.8, 12.4), (t - 6.4) * 2 * math.pi / 2.7
    return 2.1 * e * math.sin(q), 1.7 * e * math.sin(q - 1.2)


def hers(t):
    ahead, side = rocking(t)
    return {'chest': (.6 * math.sin(t * 1.9) + ahead, 0, 0), 'neck': (.5 * math.sin(t * 1.9 - .6), 0, 0), 'forward': ahead / .89, 'side': side / .89, 'roll': 1.2 * side,
            'tail': (0, 7 * math.sin(t * 2.3) * math.sin(t * .7), 0)}


def its(t):
    (ahead, side), fear = rocking(t), swell(t, .4, .7, 6.2, 8.8)
    shake = fear * (.7 + .3 * math.sin(t * 5)) * math.sin(t * 2 * math.pi * 7.3)
    pant, sigh = math.sin(t * 9) * swell(t, 3.3, 3.8, 6.5, 8.5), swell(t, 9.9, 10.6, 10.8, 12.0)
    run, gallop = swell(t, 1.0, 1.4, 2.9, 3.15), (t - .95) * 2 * math.pi / .277    # (one bounce to a stride)
    trot, beat = swell(t, 12.9, 13.2, 14.3, 14.8), (t - 12.95) * math.pi * 2.6
    pats = bump(t, 11.0, 11.45) + bump(t, 11.55, 12.0)
    return {'roll': 1.3 * shake + .3 * ahead, 'side': shake - 2 * pats + .7 * ahead / .42, 'forward': -.7 * side / .42, 'down': .5 * run * (1 - math.cos(gallop)),
            'head': (.9 * shake - 3 * trot * abs(math.sin(beat)) + 5 * run * math.sin(gallop - 1), 0, 1.2 * shake), 'neck': (3 * run * math.sin(gallop - .5), 0, 0),
            'tail': (5 * shake + 8 * run * math.sin(gallop - 2), 8 * trot * math.sin(t * 9), 0), 'chest': (1.6 * pant - 2.5 * sigh + 2.5 * run * math.sin(gallop), 0, 0),
            'hips': (1.5 * trot * math.sin(beat + 1) - 2.5 * run * math.sin(gallop), 0, 0), 'pitch': 1.5 * trot * math.sin(beat) + 1.2 * run * math.sin(gallop),
            'ears': (10 * trot * math.sin((t - 12.95) * 4 * math.pi) + 6 * run * math.sin(gallop - 1.5), 0, 0) * 2}


def cast():
    p0, p1, p2 = round_front(28, -2, -12), round_front(20), round_front(-2)
    touch = lambda on, off=(-.3, -3, -4): dict(trunk=[*off, 35, -.66, .25, -1, -.1, 1.08, .51], on=on)                                               # noqa: E731
    round_it = lambda off, on=RUMP: dict(trunk=[*off, 32, .1, 0, -1, -.6, 1.03, .68], on=on)                                                         # noqa: E731
    ahead = [-3, 24, -66, 10, 0, 0, -1, -.6, 1.0, .68]    # hanging free before its tusks
    out = dict(trunk=[-22, 24, -62, 3, -.4, -.3, -1, -.6, 1, .6], on=None)                                               # swung aside: the calf comes
    aside, close = dict(trunk=[-18, 26, -63, 7, -.5, -.3, -.9, -.6, .95, .5]), dict(feet={'fl': (12, 0, 0)})
    over = dict(**close, forward=7, chest=(7, 0, 0))    # her chest leans over it, a leg on each side
    her = [
        (0.0, p0, 28, Act()),
        (0.8, p0, 28, Act(shut=.4, neck=(4, 0, 0), head=(3, 0, 0))),
        (1.15, p0, 28, Act(shut=.4, neck=(4, 0, 0), head=(3, 0, 0))),
        (1.45, p0, 28, Act(neck=(-2, -2, 0), head=(-2, -3, 0), ears=(30, 10, 0))),  # what is that patter?
        (2.0, p0, 28, Act(side=3, roll=1.5, chest=(0, -5, 0), neck=(-4, -10, 0), head=(0, -16, 0), ears=(32, 10, 0), gaze=(.6, -.5))),
        (2.5, round_front(24, -1, -15), 24, Act(forward=5, chest=(2, -3, 0), neck=(-12, 0, 0), head=(-10, 2, -4), ears=(28, 8, 0), gaze=(.6, -.5))),
        (3.05, p1, 20, Act(forward=2, neck=(-16, 6, 0), head=(-14, 10, -4), ears=(24, 8, 0), gaze=(.4, -1), **out)),
        (3.4, p1, 20, Act(side=-4, roll=-3.5, forward=-5, neck=(-16, 9, 0), head=(-14, 14, -4), ears=(38, 14, 0), gaze=(.4, -1), **out)),  # bumped
        (3.9, p1, 20, Act(side=1, neck=(-14, 14, 0), head=(-8, 26, -6), ears=(28, 8, 0), gaze=(.4, -1), **aside)),  # oh, you
        (4.3, p1, 20, Act(side=-2, roll=-1, neck=(-16, 13, 0), head=(-10, 24, -6), ears=(24, 6, 0), gaze=(.4, -1), **aside)),
        (4.95, round_front(9), 9, Act(forward=-4, chest=(-4, 0, 0), neck=(-15, -3, 0), head=(-11, -12, 4), ears=(20, 8, 0), gaze=(0, -.8), trunk=[-2, 9, -4, 10, .1, 0, -1, -.4, 1.03, .68], on='rump')),
        (5.7, p2, -2, Act(forward=-3, chest=(-2, 0, 0), neck=(-13, -6, 0), head=(-7, -8, -4), ears=(12, 4, 0), gaze=(0, -.8), **round_it((-1, 1, -3)))),
        (6.1, p2, -2, Act(forward=0, neck=(-12, 1, 0), head=(-9, 0, -3), ears=(8, 2, 0), shut=.2, **round_it((0, 1, -3)))),
        (6.8, p2, -2, Act(**over, neck=(-13, 0, 0), head=(-3, 2, -2), ears=(4, 0, 0), shut=.35, **touch(RIBS))),
        (7.7, p2, -2, Act(**over, neck=(-13, 3, 0), head=(-2, 6, -1), shut=.45, **touch(SHOULDER))),
        (8.4, p2, -2, Act(**over, neck=(-12, 2, 0), head=(-1, 5, 1), ears=(4, 0, 0), shut=.3, **touch(RIBS))),
        (9.0, p2, -2, Act(**close, forward=1, chest=(-5, 0, 0), neck=(-13, -2, 0), head=(-8, -4, 0), ears=(42, 14, 0), gaze=(1, .3), **touch(RIBS))),  # I have seen it. Go away
        (9.7, p2, -2, Act(**close, forward=1, chest=(-5, 0, 0), neck=(-13, -4, 0), head=(-8, -8, 0), ears=(42, 14, 0), gaze=(1, .3), **touch(RIBS))),
        (10.7, p2, -2, Act(**over, neck=(-14, 4, 0), head=(1, 7, -2), ears=(-6, -4, 0), shut=.7, **touch(SHOULDER))),
        (11.9, p2, -2, Act(**over, neck=(-14, 4, 0), head=(1, 8, -3), ears=(-6, -4, 0), shut=.6, **touch(SHOULDER, (4, -5, -4)))),
        (12.6, p2, -2, Act(forward=-7, neck=(-9, 2, 0), head=(-8, -2, -4), ears=(6, 2, 0), shut=.15, **round_it((5, 1, -1), BEHIND))),
        (12.95, p2, -2, Act(forward=6, chest=(4, 0, 0), neck=(-10, 2, 0), head=(-4, 5, -6), ears=(14, 4, 0), trunk=[-.5, -2, -.5, 30, -1, -.2, -1, -.6, 1.03, .55], on=BEHIND)),
        (13.5, p2, -2, Act(forward=2, neck=(-4, 8, 0), head=(-1, 10, 0), ears=(16, 6, 0), trunk=ahead)),
        (14.6, p2, -2, Act(forward=5, chest=(2, 3, 0), neck=(-9, 7, 0), head=(-6, 13, 0), ears=(12, 4, 0), shut=.2, **round_it((0, 5, 0), 'rump'))),
        (15.2, p2, -2, Act(forward=5, chest=(2, 3, 0), neck=(-9, 7, 0), head=(-6, 13, 0), ears=(8, 2, 0), shut=.35, **round_it((0, 3.5, -.5), 'rump'))),
        (16.4, p2, -2, Act()),
    ]
    more = [(2.8, out), (4.45, dict(trunk=[-.5, 51, -82.5, -34, 0, 0, -1, -.1, 1.05, .6], on=None)), (4.65, dict(trunk=[6, 50, -88, -30, 0, 0, -1, -.1, 1.05, .6], on=None)),
            (5.15, dict(trunk=[-5, 8.5, -7, 36, 0, 0, -1, -.5, 1.03, .5], on='rump')), (5.35, dict(trunk=[0, 4.5, -5.5, 36, 0, 0, -1, -.6, 1.03, .5], on='rump')),  # over it, clear of her tusks
            (7.25, touch(SIDE)), (8.05, touch(SIDE)),  # strokes
            (11.05, touch(SHOULDER, (3, -2, -9))), (11.3, touch(SHOULDER, (3, -4, -4))), (11.6, touch(SHOULDER, (5, -3, -8))),  # two slow pats
            (12.15, touch(SIDE, (0, -2, -9))), (12.4, round_it((3, 1, -7))),  # round behind it
            (14.25, round_it((3, 9, -5), 'rump')), (15.75, dict(trunk=ahead, on=None))]
    run = dict(forward=6, chest=(3, 0, 0), ears=(40, 10, 0), tail=(85, 0, 15))
    free = dict(tail=(4, -60, 0))                                                      # (its tail lies behind its own rump, clear of her leg)
    tight = dict(**free, side=-7, roll=-1, chest=(0, 0, -1))
    back = dict(**free, side=-5, roll=-1, chest=(0, -8, 0), gaze=(-.6, .3))
    melt = dict(**free, side=-10, roll=-1, chest=(0, 0, -1))
    here = (-11, -45)
    calf = [
        (0.0, (68, -124), 149, Act()),
        (0.35, (68, -124), 149, Act(neck=(3, 0, 0), head=(3, 0, 0))),
        (0.6, (67, -122), 149, Act(forward=-3, chest=(-4, 0, 0), neck=(-14, -14, 0), head=(-8, -18, 0), ears=(48, 16, 0), tail=(80, 0, 10), jaw=14, gaze=(-1, .4))),  # what was that!
        (0.95, (67, -122), 149, Act(neck=(-10, -24, 0), head=(-6, -34, 0), ears=(48, 14, 0), tail=(80, 0, 10), jaw=10, gaze=(-1, .4))),
        (1.45, (59, -109), 149, Act(**run, neck=(-9, 0, 0), head=(-6, 0, 0), gaze=(1, 0))),
        (2.0, (48.5, -90.5), 149, Act(**run, neck=(-8, -20, 0), head=(-4, -34, 0), gaze=(-1, .2))),  # still behind me?
        (2.6, (37, -70.5), 149, Act(**run, neck=(-9, 0, 0), head=(-6, 0, 0), gaze=(1, 0))),
        (3.05, (31, -59), 149, Act(**run, neck=(4, 0, 0), head=(2, 0, 0), gaze=(1, 0))),
        (3.25, (29, -56), 149, Act(forward=5, chest=(6, 0, 0), neck=(9, 0, 0), head=(-2, 0, 0), ears=(10, 0, 0), tail=(60, 0, 10), shut=1, swing=(-6, 0))),  # bump
        (3.9, (33, -63), 149, Act(forward=-3, chest=(-4, 0, 0), neck=(-12, 0, 0), head=(-10, 0, 0), ears=(44, 10, 0), tail=(25, 0, 10), gaze=(1, 1))),
        (4.25, (33, -63), 149, Act(forward=-4, chest=(-3, 0, 0), neck=(-16, 0, 0), head=(-16, 0, 0), ears=(26, 0, 0), tail=(15, 0, 10), gaze=(1, 1), jaw=14)),  # Mom!
        (4.65, (27, -63), 140, Act(forward=5, chest=(3, -8, 0), neck=(4, -9, 0), head=(4, -12, 0), ears=(8, 0, 0), swing=(-3, 0))),
        (5.1, (12, -54), 120, Act(forward=3, chest=(3, -8, 0), hips=(0, -8, 0), neck=(6, -5, 0), head=(5, -6, 0), ears=(4, 0, 0), swing=(-3, 0))),
        (5.5, (-2, -46), 102, Act(side=-2, hips=(0, -7, 0), neck=(8, 0, 0), head=(6, 0, 0), ears=(8, 0, 0))),
        (5.95, here, 88, Act(side=-5, roll=-4, neck=(10, 4, 0), head=(8, 6, 0), ears=(14, 0, 0), tail=(4, -60, 0))),
        (6.8, here, 88, Act(**tight, neck=(8, 0, -3), head=(6, 0, -4), ears=(18, 2, 0))),
        (7.4, here, 88, Act(**tight, neck=(2, -4, 0), head=(2, -4, 0), ears=(12, 0, 0))),
        (8.0, here, 88, Act(**back, neck=(-6, -22, 0), head=(-4, -28, 0), ears=(38, 10, 0))),  # is it gone?
        (8.9, here, 88, Act(**back, neck=(-6, -22, 0), head=(-4, -30, 0), ears=(32, 8, 0))),
        (9.9, here, 88, Act(**free, side=-7, roll=-1, chest=(0, 0, -1), neck=(0, -2, -3), head=(2, -2, -4), ears=(4, -2, 0), shut=.4)),
        (10.9, here, 88, Act(**melt, neck=(8, 4, -9), head=(8, 6, -10), ears=(-8, -8, 0), shut=.75)),  # all of it let go
        (12.2, here, 88, Act(**melt, neck=(9, 4, -9), head=(9, 6, -10), ears=(-8, -8, 0), shut=.75)),
        (12.6, here, 88, Act(side=-4, roll=-3, neck=(2, 0, 0), head=(2, 0, 0), ears=(6, 0, 0), shut=.2)),
        (12.75, here, 88, Act(side=-2, roll=-1, neck=(2, 0, 0), head=(2, 0, 0), ears=(6, 0, 0), tail=(10, 0, 0))),
        (13.05, (-18, -42), 86, Act(forward=7, chest=(-3, 0, 0), hips=(-6, 0, 0), neck=(-12, 0, 0), head=(-10, 0, 0), ears=(46, 16, 0), tail=(70, 0, 20), jaw=20)),  # hop!
        (13.4, (-29, -46), 74, Act(forward=4, neck=(-14, 0, 0), head=(-10, 0, 0), ears=(28, 14, 0), tail=(80, 0, 20), jaw=16)),
        (13.95, (-42, -59), 42, Act(forward=4, neck=(-16, 0, 0), head=(-12, 0, 0), ears=(30, 18, 0), tail=(85, 0, 20), jaw=22)),
        (14.6, (-44, -76), 12, Act(forward=2, neck=(-12, 0, 0), head=(-8, 0, 0), ears=(20, 10, 0), tail=(80, 0, 20), jaw=16)),
        (15.05, (-43, -80), 8, Act(neck=(-6, 6, 0), head=(-2, 8, 0), ears=(8, 4, 0), tail=(50, 0, 10), jaw=8)),
        (15.35, (-43, -80), 8, Act(forward=-2, chest=(-3, 0, 0), neck=(-18, 10, 0), head=(-16, 14, 0), ears=(46, 20, 0), tail=(60, 0, 15), jaw=20, swing=(-9, 0))),  # chin up, ears out
        (15.6, (-43, -80), 8, Act(neck=(-15, 8, 0), head=(-12, 10, 0), ears=(40, 16, 0), tail=(45, 0, 10), jaw=14, swing=(-6, 0))),
        (16.4, (-43, -80), 8, Act()),
    ]
    return [Play('cow', her, more=hers, trunks=[(t, k['trunk'], k['on']) for t, k in more], walk=[(2.0, 3.05, 1), (4.3, 5.7, 1)]),
            Play('calf', calf, more=its, walk=[(.95, 3.25, 8), (4.25, 5.95, 4), (12.75, 15.05, 6)])]


SHOTS = [(0, 3.0, (.8, .16, -.6), 'both', (64, 57)), (3.0, 5.95, (.9, .12, -.45), 'both', (59, 55)), (5.95, 13.4, (.45, .1, -.89), (-8, 34, -32), (52, 48)),
         (13.4, 16.4, (.75, .16, -.66), 'both', (54, 57))]
CLOSE = [(0, 3.0, (.8, .15, -.6), 'head2', 30), (3.0, 5.95, (.9, .12, -.45), 'heads', 40), (5.95, 13.4, (.35, .08, -.93), (-9, 34, -36), (46, 42)),
         (13.4, 16.4, (.75, .16, -.66), 'both', (50, 52))]

if __name__ == '__main__':
    folder, what, *rest = sys.argv[1:]
    if what == 'check':
        check(cast, quick='--quick' in rest)
    elif what == 'look':
        strip(cast, f'{folder}/look.png', [float(x) for x in rest], shots=SHOTS, cols=4, w=600, h=375)
    else:
        film(cast, f"{folder}/{'moms_touch' if what == 'film' else 'moms_touch_close'}.mp4", SHOTS if what == 'film' else CLOSE)
