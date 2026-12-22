"""The cheetah on its hill (2026-12-22; docs/plans/hunt-animations.md, docs/plans/cheetah.md "The lookout").

lookout (22 s, once now and then) leaves the `sit` clip's first pose and meets it again. It dozes; the wind brings something;
it draws itself up into the tall sit; a sound behind it; and turning home from that, one paw just lifted, its eyes meet
something far out and the paw is forgotten in the air.

Joined from three rival versions: "life" is the ground (the war between comfort and attention, the same sound twice, the fly,
the forgotten paw), "eyes" gave the great stare (we see the prey through the head: it walks, grazes, walks on; one last look
on the way down), "tall" gave the rule of the body: the head is nailed to the horizon, the body climbs under it.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from cheetah_low import STAND, Low, mix  # noqa: E402
from cheetah_meal import PAWS, blink, flick, step, tip  # noqa: E402
from cheetah_pant import HEAD, TRUNK, Lungs, _poser  # noqa: E402
from cheetah_score import Score, bump, span  # noqa: E402
from model_parts import euler, mat_mul, rot, transpose  # noqa: E402
from motion_kit import spline  # noqa: E402

LONG = 22.0
O = (0, 0, 0)


def carry(c, neck, neck2):
    """The neck's two pieces given in the WORLD (pitch, yaw, roll), written as the kit's own turns."""
    m = euler(c['body_r'])
    for b in ('waist', 'chest'):
        m = mat_mul(m, euler(c[b]))
    a, b = euler(neck), euler(neck2)
    return {**c, 'neck': tuple(rot(mat_mul(transpose(m), a))), 'neck2': tuple(rot(mat_mul(transpose(a), b)))}


# the `sit` clip's own first pose
SIT = {**STAND, 'body': (0, -4.35, 2.0), 'body_r': (-16, 0, 0), 'waist': (-7, 0, 0), 'chest': (-9, 0, 0), 'hips': (-6, 0, 0), 'neck': (18, 0, 0), 'neck2': (12, 0, 0),
       'head': (-2, 0, 0), 'fl': (0, 0, 2.2), 'fr': (0, 0, 2.2), 'bl': (0.45, 0, -0.9), 'br': (-0.45, 0, -0.9), 'hock_l': 74, 'hock_r': 74,
       'ear_l': (0, 3), 'ear_r': (0, 3), 'tail': (16, 10, 0)}
# the tall sit: all four paws carry, the tail round its feet; its neck and head stand up out of the back
SEAT = {**SIT, 'body': (0, -5.88, 1.54), 'body_r': (-57.8, 0, 0), 'waist': (4, 0, 0), 'chest': (2, 0, 0), 'hips': (46.8, 0, 0),
        'fl': (0, 0, 4.03), 'fr': (0, 0, 4.03), 'bl': (1, 0, -4.41), 'br': (-1, 0, -4.41), 'hock_l': 72, 'hock_r': 72, 'tail': (50, 30, 0)}
# half way up, the hind feet under it (its hind legs solved on their own: a plain half way puts the shins into the ground)
HALF = {**mix(SIT, SEAT, 0.5), 'body': (0.2, -5.22, 2.17), 'hips': (20.7, 0, 0), 'bl': (0.8, 0, -3.42), 'br': (-0.8, 0, -3.42), 'hock_l': 82.4, 'hock_r': 82.4}

DROWSE = {**SIT, 'body': (0, -4.35, 2.1), 'chest': (-3, 0, 0), 'neck': (32, 0, 0), 'neck2': (24, 0, 0), 'head': (26, 5, 6), 'blink': 0.92, 'jaw': 5, 'ear_l': (8, 18), 'ear_r': (6, 16)}
WIND = {**SIT, 'chest': (-12, 0, 0), 'neck': (10, 0, 0), 'neck2': (4, 0, 0), 'head': (-14, -8, 0), 'blink': 0.3, 'ear_l': (0, 0), 'ear_r': (0, 0)}
TRY = {**SIT, 'chest': (-11, 0, 0), 'neck': (12, 2, 0), 'neck2': (8, 2, 0), 'head': (-1, 10, 0), 'blink': 0.1, 'ear_l': (0, 0), 'ear_r': (-3, 0)}


def stare(yaw):
    return carry({**SEAT, 'head': (0, yaw, 0), 'blink': 0.35, 'brow': 0.05, 'ear_l': (0, 2), 'ear_r': (-3, 0)}, (-44, yaw * 0.25, 0), (-26, yaw * 0.55, 0))


# over its left shoulder: the shoulders go along, and the left foreleg takes the weight
BEHIND = carry({**SEAT, 'body': (0.58, -6.08, 1.59), 'body_r': (-57.8, -10, 0), 'hips': (47.2, 5.9, 8.1), 'chest': (2, -5, -6), 'head': (4, -86, 0), 'ear_l': (0, 0), 'ear_r': (0, 0)},
               (-38, -30, 0), (-20, -56, 0))
# something far out: the weight on the left foreleg, the neck long and leaning at it. The rump stays where it is
FOUND = carry({**SEAT, 'body': (0.5, -5.88, 1.54), 'chest': (5, -2, 3), 'head': (1, -34, 0), 'ear_l': (0, 2), 'ear_r': (0, 2)}, (-40, -10, 0), (-20, -20, 0))


def on(yaw):
    """It walks out there, and the head walks with it."""
    return carry({**FOUND, 'head': (2, yaw, 0), 'ear_l': (-6, 0), 'ear_r': (-6, 0), 'brow': 0.03}, (-32, yaw * 0.28, 0), (-13, yaw * 0.62, 0))


LETGO = carry({**SEAT, 'body': (0.1, -5.88, 1.6), 'chest': (12, 0, 0), 'head': (13, -12, 4), 'jaw': 13, 'tongue_out': 0.25, 'blink': 0.7, 'fr': (0, 0, 2.2),
               'ear_l': (16, 20), 'ear_r': (6, 14)}, (-8, -5, 0), (6, -8, 0))
GONE = carry({**SEAT, 'body': (0, -5.88, 1.6), 'chest': (6, 0, 0), 'fr': (0, 0, 2.2), 'head': (0, -8, 0), 'ear_l': (0, 6), 'ear_r': (-5, 0)}, (-32, -3, 0), (-16, -5, 0))
UP_PAW, PAW_TURN = (0.2, 3.4, 0.6), (50, -4, 0)

BREATHS = [('in', 2.4, 0.8, -0.4, 0), ('in', 1.2, 0.5, -0.3, 0), ('hold', 1.1, 0.8), ('in', 1.3, 0.9, -0.3, 0), ('in', 1.3, 0.8, -0.2, 0),
           ('in', 1.5, 0.8, -0.2, 0), ('in', 1.5, 0.75, -0.2, 0), ('hold', 2.1, 0.5), ('hold', 4.1, 0.65), ('in', 0.9, 0.7, -1.2, 0),
           ('in', 0.5, 1.1, -0.6, 0), ('in', 0.46, 1.0, -0.6, 0), ('hold', 0.76, 0.6), ('in', 1.1, 0.95, -1.0, 0), ('in', 1.78, 0.7, 0.0, 0)]


def lookout_score(kit=None):
    kit = kit or Low()
    s = Score(LONG)
    key = _poser(s, kit)
    seat = TRUNK + ('tail',)

    # comfort wins: the head sinks, is caught, sinks, slips, is caught again
    key(0.0, 0, **SIT)
    key(0.30, 0, **SIT)
    s.key(0.7, 0, blink=0.5)
    key(0.95, 0, **{**mix(SIT, DROWSE, 0.55), 'blink': 0.85})
    key(1.20, 0, **{**mix(SIT, DROWSE, 0.36), 'blink': 0.55})
    key(1.85, 0, **{**mix(SIT, DROWSE, 0.86), 'blink': 0.95})
    key(2.12, 0, **{**DROWSE, 'head': (33, 5, 8), 'blink': 1.0})
    key(2.34, 0, **{**mix(SIT, DROWSE, 0.72), 'blink': 0.75})
    key(2.95, 0, **{**DROWSE, 'blink': 1.0})
    key(3.42, 0, **{**DROWSE, 'head': (27, 5, 6), 'blink': 1.0})
    # the ear is on duty, the cat is not
    s.key(2.62, 0, ear_l=(8, 16))
    s.key(2.74, 0, ear_l=(40, 10))
    s.key(3.22, 0, ear_l=(38, 12))
    s.key(3.48, 0, ear_l=(8, 14))
    # the wind brings something: the mouth shuts, the nose goes up into it, the eyes open after it
    s.key(3.54, 0, jaw=0)
    key(3.94, 0, only=('mouth', 'head', 'ear_l', 'ear_r') + TRUNK, **WIND)
    s.key(3.70, 0, blink=0.95)
    s.key(4.02, 0, blink=0.3)
    s.key(4.50, 0, blink=0.12)
    key(4.66, 0, only=('mouth', 'head', 'ear_l', 'ear_r') + TRUNK, **{**WIND, 'head': (-12, -4, 0)})
    # it wants to see over the grass: first the neck alone; then the weight goes forward and off one hind foot, off the other,
    # the rump comes down onto them, and the body climbs under a head that stays on the horizon
    key(4.96, 0, **TRY)
    key(5.70, 0, only=HEAD, **{**TRY, 'head': (0, 12, 0)})
    fwd = {**TRY, 'body': (-0.75, -4.0, 1.6), 'body_r': (-14, 0, -3), 'hips': (-8, 0, -3)}
    key(5.18, 0, only=TRUNK, **fwd)
    key(5.44, 0, only=TRUNK, **{**mix(fwd, HALF, 0.30), 'body': (-0.6, -4.1, 1.75)})
    key(5.66, 0, only=TRUNK, **{**mix(fwd, HALF, 0.55), 'body': (0.7, -4.35, 1.9), 'body_r': (-24, 0, 3)})
    key(6.06, 0, only=TRUNK, **{**HALF, 'body': (0.4, -5.2, 2.15)})
    key(6.40, 0, only=TRUNK, **{**mix(HALF, SEAT, 0.30), 'body': (0.35, -5.42, 2.0)})
    key(7.12, 0, only=TRUNK, **{**SEAT, 'chest': (0, 0, 0), 'waist': (3, 0, 0)})
    key(7.42, 0, only=TRUNK, **SEAT)
    key(5.70, 0, only=('tail',), **TRY)
    key(7.62, 0, only=('tail',), **SEAT)
    key(7.05, 0, only=HEAD, **stare(12))
    # into the light; it reads the plain place by place; a fly at its ear, and the head does not care
    key(7.72, 0, only=HEAD, **stare(12))
    key(7.94, 0, only=HEAD, **stare(33))
    s.key(8.7, 0, blink=0.3, brow=0.04)
    key(9.16, 0, only=('mouth', 'head'), **stare(33))
    key(9.34, 0, only=('mouth', 'head'), **stare(20))
    s.key(9.6, 0, blink=0.0, brow=0.0)
    key(10.26, 0, only=('mouth', 'head', 'ear_r'), **stare(20))
    key(10.32, 0, only=TRUNK, **{**SEAT, 'chest': (4, 1, 0)})
    # the same sound again; this time it answers
    s.key(10.08, 0, ear_l=(0, 2))
    s.key(10.20, 0, ear_l=(40, 12), look=O[:2])
    s.key(10.30, 0, look=(0.18, 0))
    s.key(10.52, 0, ear_l=(20, 6), blink=0.0)
    s.key(10.50, 0, look=(0.18, 0))
    key(10.70, 0, only=('mouth', 'head', 'ear_r', 'ear_l'), **{**BEHIND, 'head': (4, -89, 0)})
    key(10.92, 0, only=('mouth', 'head'), **BEHIND)
    s.key(10.80, 0, look=(0.04, 0))
    key(11.02, 0, only=TRUNK, **BEHIND)
    key(12.22, 0, only=TRUNK + ('mouth', 'head', 'ear_l', 'ear_r'), **BEHIND)
    s.key(12.12, 0, look=(0.0, 0))
    s.key(12.26, 0, look=(-0.16, 0))
    # turning home its eyes meet something: the head stops short, dead. The weight is still on its way over; the tired paw comes up by itself
    key(12.60, 0, only=('mouth', 'head', 'ear_l', 'ear_r'), **FOUND)
    s.key(12.62, 0, look=(0.0, 0))
    key(12.92, 0, only=TRUNK, **FOUND)
    key(13.10, 0, only=HEAD, **FOUND)
    s.key(12.80, 0, ear_l=(0, 2), ear_r=(0, 2))
    s.key(12.88, 0, ear_l=(-6, 0), ear_r=(-6, 0))
    key(13.55, 0, only=HEAD, **on(-34))
    key(13.80, 0, only=('mouth', 'head'), **on(-34))
    key(14.65, 0, only=('mouth', 'head'), **on(-26))              # it grazes
    key(15.20, 0, only=('mouth', 'head'), **on(-26))
    key(16.20, 0, only=('mouth', 'head'), **on(-14))              # it walks on
    key(16.42, 0, only=HEAD, **on(-13))
    key(16.40, 0, only=TRUNK, **FOUND)
    # gone, or too far: the breath falls out, the paw is put down, and the weight drops onto it
    key(16.62, 0, only=TRUNK, **mix(FOUND, LETGO, 0.25))
    key(16.98, 0, only=TRUNK, **{**LETGO, 'body': (-0.1, -6.0, 1.62), 'chest': (15, 0, 0)})
    key(17.26, 0, only=TRUNK, **LETGO)
    s.key(16.62, 0, jaw=0, blink=0.1, tongue_out=0.0)
    key(17.14, 0, only=HEAD, **LETGO)
    key(18.12, 0, only=TRUNK + HEAD, **LETGO)
    # once more: where did it go? Not worth it
    key(18.42, 0, only=HEAD, **{**GONE, 'head': (0, -14, 0)})
    key(18.55, 0, only=TRUNK, **GONE)
    key(18.86, 0, only=('mouth', 'head'), **{**GONE, 'head': (0, -14, 0)})
    key(19.10, 0, only=HEAD, **{**GONE, 'blink': 0.0})
    key(19.16, 0, only=TRUNK, **GONE)
    # down again, heavier and lazier than up, the forepaws first
    key(19.44, 0, only=HEAD, **{**GONE, 'head': (7, -4, 2), 'blink': 0.6, 'ear_l': (8, 14)})
    key(19.70, 0, only=TRUNK, **{**mix(GONE, HALF, 0.7), 'body': (-0.2, -5.45, 1.95)})
    key(20.02, 0, only=TRUNK, **{**HALF, 'body': (-0.7, -4.6, 1.95), 'body_r': (-26, 0, -3), 'chest': (-4, 0, 0)})
    key(20.36, 0, only=TRUNK, **{**mix(HALF, SIT, 0.72), 'body': (0.65, -4.1, 1.9), 'body_r': (-18, 0, 3)})
    key(20.72, 0, only=TRUNK, **{**SIT, 'body': (0.1, -4.45, 2.0)})
    key(20.98, 0, only=TRUNK, **{**SIT, 'body': (0, -4.27, 2.0)})
    key(21.25, 0, only=TRUNK, **SIT)
    key(20.60, 0, only=('mouth', 'head', 'jaw', 'ear_l'), **{**SIT, 'head': (2, -2, 1), 'ear_l': (6, 12)})
    s.key(20.60, 0, blink=0.35)
    key(21.05, 0, only=('mouth', 'head', 'jaw', 'blink', 'ear_l'), **{**SIT, 'ear_l': (4, 8)})
    key(19.20, 0, only=('tail',), **SEAT)
    key(20.55, 0, only=('tail',), **SIT)
    s.key(21.38, 0, ear_r=(-5, 0))                                # (one ear stays with it; it comes home last)
    s.key(21.62, 0, ear_r=(0, 3), ear_l=(0, 3))
    key(LONG, 0, **SIT)

    for tag in PAWS[:4]:
        s.key(0.0, 0, **{tag: SIT[tag]})
    s.key(0.0, 0, fl_r=O, fr_r=O, bl_r=O, br_r=O)
    step(s, 'bl', 5.14, 5.50, SIT['bl'], SEAT['bl'], 0.9, 0)
    step(s, 'br', 5.58, 5.94, SIT['br'], SEAT['br'], 0.9, 0)
    step(s, 'fr', 6.14, 6.44, SIT['fr'], SEAT['fr'], 1.3, 26)
    step(s, 'fl', 6.58, 6.88, SIT['fl'], SEAT['fl'], 1.3, 26)
    s.key(12.76, 0, fr=SEAT['fr'], fr_r=O)
    s.key(12.92, 0, fr=(0.03, 0.9, 3.6), fr_r=(22, 0, 0))        # (the wrist first)
    s.key(13.26, 0, fr=UP_PAW, fr_r=PAW_TURN)
    s.key(13.70, 0, fr=UP_PAW, fr_r=PAW_TURN)
    s.key(15.05, 0, fr=(0.2, 1.9, 1.2), fr_r=(64, -4, 0))        # it sinks, the wrist goes limp, and is caught again
    s.key(15.28, 0, fr=(0.2, 2.9, 0.8), fr_r=(48, -4, 0))
    s.key(16.26, 0, fr=(0.2, 2.2, 1.1), fr_r=(58, -4, 0))
    s.key(16.62, 0, fr=(0, 0.25, 2.2), fr_r=(6, 0, 0))
    s.key(16.72, 0, fr=SIT['fr'], fr_r=O)
    step(s, 'fl', 19.34, 19.70, SEAT['fl'], SIT['fl'], 0.3, 6)
    step(s, 'bl', 19.92, 20.26, SEAT['bl'], SIT['bl'], 0.8, 0)
    step(s, 'br', 20.30, 20.64, SEAT['br'], SIT['br'], 0.8, 0)

    lungs = Lungs(BREATHS, LONG)

    def breath(t, c):
        ribs, gut, back, loin = (lungs._get(lungs.air, t - d) for d in (0, 0.09, 0.12, 0.18))
        c['breath'], c['gut'] = ribs, gut
        bump(c, 'chest', -0.9 * back, 0, 0)
        bump(c, 'waist', -0.6 * back, 0, 0)
        bump(c, 'hips', 0.7 * loin, 0, 0)
        doze = span(t, 1.6, 3.6, 0.4, 0.2) + span(t, 16.9, 18.2, 0.3, 0.2)      # (awake the head stays on the horizon; else it goes with the breath)
        bump(c, 'mouth', 0, 0.22 * doze * back, 0)
        c['jaw'] += min(1.0, c['jaw'] / 10.0) * 2.5 * lungs._get(lungs.air, t - 0.16)

    def alone(t, c):
        """On one foreleg, its breath held: it sways a hair, and the ribs go on without it."""
        k = span(t, 13.2, 16.4, 0.5, 0.3)
        bump(c, 'body', 0.16 * k * math.sin(2.1 * t), 0.0, 0.10 * k * math.sin(1.3 * t + 1))
        bump(c, 'chest', 0.5 * k * math.sin(1.3 * t), 0, 0.9 * k * math.sin(2.1 * t + 0.4))
        bump(c, 'fr', 0.10 * k * math.sin(2.1 * t + 0.8), 0.14 * k * math.sin(2.9 * t), 0)
        c['breath'] += 0.16 * k * math.sin(7.4 * t)
        c['gut'] += 0.22 * k * math.sin(7.4 * t - 0.7)

    def neck(t, c):
        _, line = s._line('head')
        yaw = spline(t - 0.05, line[1]) - (c['chest'][1] + c['body_r'][1])
        c['twist'] = (0.30 * yaw, 0.34 * yaw)

    def small(t, c):
        for t0 in (4.02, 4.26):                                   # two sniffs
            if t0 < t < t0 + 0.16:
                k = math.sin(math.pi * (t - t0) / 0.16)
                c['breath'] += 0.5 * k
                bump(c, 'head', -2.0 * k, 0, 0)
        flick(t, c, 'ear_r', 8.52, 30, 34, 0.26)                  # the fly
        flick(t, c, 'ear_r', 8.86, 26, 30, 0.24)
        flick(t, c, 'ear_r', 14.86, 9, 10, 0.16)                  # (again; given up half way)
        tip(t, c, 9.35, 14, 0.8)
        tip(t, c, 13.05, 7, 0.4)
        tip(t, c, 13.40, 15, 0.5, (0, 0, 0.2, 0.6, 1.0, 1.0))
        tip(t, c, 15.60, 6, 0.5)
        blink(t, c, 7.78, 0.2)
        blink(t, c, 11.62, 0.42)
        blink(t, c, 21.2, 0.24)
    s.add(breath)
    s.add(alone)
    s.add(neck)
    s.add(small)
    return s


def clips(sit=None, kit=None):
    """sit: the first pose of that clip, {bone: {rotation, position}}, which this one leaves and meets again."""
    kit = kit or Low()
    return {'lookout': lookout_score(kit).bake(kit, 'lookout', start=sit, end=sit, join=0.12, tail_join=1.3)}
