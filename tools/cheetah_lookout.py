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

DROWSE = {**SIT, 'body': (0, -4.4, 2.1), 'chest': (-6, 0, 0), 'neck': (28, 0, 0), 'neck2': (20, 0, 0), 'head': (17, 4, 4), 'blink': 0.86, 'jaw': 5, 'ear_l': (8, 16), 'ear_r': (6, 14)}
WIND = {**SIT, 'chest': (-12, 0, 0), 'neck': (10, 0, 0), 'neck2': (4, 0, 0), 'head': (-14, -8, 0), 'blink': 0.3, 'ear_l': (0, 0), 'ear_r': (0, 0)}
TRY = {**SIT, 'chest': (-11, 0, 0), 'neck': (12, 2, 0), 'neck2': (8, 2, 0), 'head': (-1, 10, 0), 'blink': 0.1, 'ear_l': (0, 0), 'ear_r': (-3, 0)}
STARE = carry({**SEAT, 'head': (0, 22, 0), 'blink': 0.35, 'brow': 0.05, 'ear_l': (0, 2), 'ear_r': (-3, 0)}, (-44, 5, 0), (-26, 12, 0))
BEHIND = carry({**SEAT, 'chest': (2, -4, -6), 'head': (4, -86, 0), 'ear_l': (0, 0), 'ear_r': (0, 0)}, (-38, -28, 0), (-20, -56, 0))
# something far out: the weight on the left foreleg, the neck long and leaning at it. The rump stays where it is
FOUND = carry({**SEAT, 'body': (0.5, -5.88, 1.54), 'chest': (4, -2, 2), 'head': (1, -32, 0), 'ear_l': (0, 2), 'ear_r': (0, 2)}, (-40, -10, 0), (-20, -20, 0))
LONGING = carry({**FOUND, 'chest': (6, -2, 3), 'head': (2, -32, 0), 'ear_l': (-6, 0), 'ear_r': (-6, 0), 'brow': 0.03}, (-32, -9, 0), (-13, -20, 0))
LETGO = carry({**SEAT, 'body': (0.1, -5.88, 1.6), 'chest': (16, 0, 0), 'head': (11, -14, 3), 'jaw': 13, 'tongue_out': 0.2, 'blink': 0.6, 'fr': (0, 0, 2.2),
               'ear_l': (16, 18), 'ear_r': (4, 8)}, (2, -5, 0), (10, -8, 0))
UP_PAW, PAW_TURN = (0.2, 3.4, 0.6), (50, -4, 0)

BREATHS = [('in', 2.4, 0.8, -0.4, 0), ('in', 1.2, 0.5, -0.3, 0), ('hold', 1.1, 0.8), ('in', 1.3, 0.9, -0.3, 0), ('in', 1.3, 0.8, -0.2, 0),
           ('in', 1.5, 0.8, -0.2, 0), ('in', 1.5, 0.75, -0.2, 0), ('hold', 2.1, 0.5), ('hold', 4.5, 0.65), ('in', 1.1, 0.7, -1.2, 0),
           ('in', 0.5, 1.1, -0.6, 0), ('in', 0.46, 1.0, -0.6, 0), ('in', 0.54, 1.0, -0.5, 0), ('in', 1.0, 0.9, -0.4, 0), ('in', 1.5, 0.7, 0.0, 0)]


def lookout_score(kit=None):
    kit = kit or Low()
    s = Score(LONG)
    key = _poser(s, kit)
    seat = TRUNK + ('tail',)

    # comfort wins: the head sinks, is caught, sinks
    key(0.0, 0, **SIT)
    key(0.35, 0, **SIT)
    s.key(0.7, 0, blink=0.45)
    key(1.00, 0, **{**mix(SIT, DROWSE, 0.62), 'blink': 0.8})
    key(1.24, 0, **{**mix(SIT, DROWSE, 0.45), 'blink': 0.55})
    key(1.95, 0, **DROWSE)
    key(3.42, 0, **{**DROWSE, 'head': (18, 4, 5), 'blink': 0.9})
    # the ear is on duty, the cat is not
    s.key(2.52, 0, ear_l=(8, 16))
    s.key(2.64, 0, ear_l=(40, 10))
    s.key(3.20, 0, ear_l=(38, 12))
    s.key(3.50, 0, ear_l=(8, 14))
    # the wind brings something: the mouth shuts, the nose goes up into it, the eyes open after it
    s.key(3.54, 0, jaw=0)
    key(3.92, 0, only=('mouth', 'head', 'ear_l', 'ear_r') + TRUNK, **WIND)
    s.key(3.70, 0, blink=0.9)
    s.key(4.02, 0, blink=0.3)
    s.key(4.50, 0, blink=0.12)
    key(4.72, 0, only=('mouth', 'head', 'ear_l', 'ear_r') + TRUNK, **{**WIND, 'head': (-12, -4, 0)})
    # it wants to see over the grass: first the neck alone; then the body climbs under a head that stays on the horizon
    key(5.02, 0, **TRY)
    key(5.50, 0, only=HEAD, **{**TRY, 'head': (0, 12, 0)})
    key(5.36, 0, only=seat, **TRY)
    key(5.98, 0, only=seat, **HALF)
    key(6.22, 0, only=seat, **{**HALF, 'body': (0.35, -5.3, 2.12)})
    key(6.92, 0, only=TRUNK, **{**SEAT, 'chest': (0, 0, 0), 'waist': (3, 0, 0)})
    key(7.22, 0, only=TRUNK, **SEAT)
    key(7.45, 0, only=('tail',), **SEAT)
    key(6.95, 0, only=HEAD, **{**STARE, 'head': (0, 14, 0)})
    # into the light; a fly at its ear; the head does not care
    key(7.40, 0, only=HEAD, **{**STARE, 'head': (0, 14, 0)})
    key(7.62, 0, only=HEAD, **STARE)
    s.key(8.7, 0, blink=0.3, brow=0.04)
    s.key(9.6, 0, blink=0.0, brow=0.0)
    key(10.26, 0, only=TRUNK + ('mouth', 'head', 'ear_r'), **STARE)
    # the same sound again; this time it answers
    s.key(10.08, 0, ear_l=(0, 2))
    s.key(10.20, 0, ear_l=(40, 12), look=O[:2])
    s.key(10.30, 0, look=(0.18, 0))
    s.key(10.52, 0, ear_l=(20, 6), blink=0.0)
    s.key(10.50, 0, look=(0.18, 0))
    key(10.72, 0, only=('mouth', 'head', 'ear_r', 'ear_l'), **BEHIND)
    s.key(10.80, 0, look=(0.04, 0))
    key(10.92, 0, only=TRUNK, **BEHIND)
    key(12.26, 0, only=TRUNK + ('mouth', 'head', 'ear_l', 'ear_r'), **BEHIND)
    s.key(12.22, 0, look=(0.0, 0))
    # turning home it eases a tired paw; and its eyes meet something: the head stops short, dead
    s.key(12.34, 0, look=(-0.16, 0))
    key(12.70, 0, only=('mouth', 'head', 'ear_l', 'ear_r'), **FOUND)
    s.key(12.72, 0, look=(0.0, 0))
    key(12.78, 0, only=TRUNK, **FOUND)
    key(13.14, 0, only=TRUNK + HEAD, **FOUND)
    s.key(12.92, 0, ear_l=(0, 2), ear_r=(0, 2))
    s.key(13.00, 0, ear_l=(-6, 0), ear_r=(-6, 0))
    key(13.58, 0, only=TRUNK + HEAD, **LONGING)

    def on(yaw):                                                  # (it walks out there, and the head walks with it)
        return carry({**LONGING, 'head': (2, yaw, 0)}, (-32, yaw * 0.28, 0), (-13, yaw * 0.62, 0))
    key(13.95, 0, only=('mouth', 'head'), **on(-32))
    key(15.15, 0, only=('mouth', 'head'), **on(-24))              # it grazes
    key(16.05, 0, only=('mouth', 'head'), **on(-24))
    key(16.85, 0, only=('mouth', 'head'), **on(-18))              # it walks on
    key(17.36, 0, only=TRUNK, **LONGING)
    key(17.40, 0, only=HEAD, **on(-18))
    # gone, or too far: the breath falls out, and only then the paw is put down
    key(17.92, 0, only=TRUNK, **{**LETGO, 'body': (0.1, -5.95, 1.62), 'chest': (18, 0, 0)})
    key(18.24, 0, only=TRUNK, **LETGO)
    s.key(17.62, 0, jaw=0, blink=0.1, tongue_out=0.0)
    key(18.12, 0, only=HEAD, **LETGO)
    key(18.96, 0, only=TRUNK + HEAD, **{**LETGO, 'blink': 0.35, 'ear_r': (0, 4)})
    key(18.96, 0, only=('tail',), **SEAT)
    # down again, heavier and lazier than up; on the way one more look at the place
    key(19.55, 0, only=TRUNK, **{**HALF, 'chest': (0, 0, 0)})
    key(20.10, 0, only=TRUNK, **{**SIT, 'body': (0.1, -4.2, 2.0), 'chest': (-5, 0, 0)})
    low = {**SIT, 'chest': (-8, 0, 0)}
    key(19.55, 0, only=HEAD, **{**carry({**HALF, 'chest': (0, 0, 0)}, (-22, -4, 0), (-6, -6, 0)), 'head': (6, -10, 1), 'jaw': 8, 'blink': 0.3, 'ear_l': (10, 14), 'ear_r': (-2, 2)})
    s.key(19.74, 0, look=O[:2])
    s.key(19.80, 0, look=(0.12, 0.03))
    last = {**carry(low, (-20, -5, 0), (-6, -11, 0)), 'head': (0, -18, 0), 'blink': 0.0, 'ear_l': (0, 4), 'ear_r': (-6, 0)}
    key(20.06, 0, only=HEAD, **last)
    s.key(20.06, 0, look=O[:2])
    key(20.72, 0, only=HEAD, **last)
    key(20.62, 0, only=TRUNK, **{**SIT, 'body': (0, -4.42, 2.0)})
    key(20.95, 0, only=TRUNK, **{**SIT, 'body': (0, -4.25, 2.0)})
    key(21.25, 0, only=TRUNK, **SIT)
    key(20.98, 0, only=('mouth', 'head', 'jaw', 'blink', 'ear_l'), **{**SIT, 'ear_l': (4, 8)})
    key(20.90, 0, only=('tail',), **SIT)
    s.key(21.38, 0, ear_r=(-6, 0))                                # (one ear stays with it; it comes home last)
    s.key(21.62, 0, ear_r=(0, 3), ear_l=(0, 3))
    key(LONG, 0, **SIT)

    for tag in PAWS[:4]:
        s.key(0.0, 0, **{tag: SIT[tag]})
    s.key(0.0, 0, fl_r=O, fr_r=O, bl_r=O, br_r=O)
    half = {t: SEAT[t] for t in ('bl', 'br')}
    step(s, 'bl', 5.10, 5.40, SIT['bl'], half['bl'], 0.7, 0)
    step(s, 'br', 5.36, 5.66, SIT['br'], half['br'], 0.7, 0)
    step(s, 'fr', 5.96, 6.24, SIT['fr'], SEAT['fr'], 1.3, 26)
    step(s, 'fl', 6.36, 6.64, SIT['fl'], SEAT['fl'], 1.3, 26)
    s.key(12.44, 0, fr=SEAT['fr'], fr_r=O)
    s.key(12.62, 0, fr=(0.05, 1.5, 3.0), fr_r=(38, -2, 0))
    s.key(12.94, 0, fr=UP_PAW, fr_r=PAW_TURN)
    s.key(14.60, 0, fr=UP_PAW, fr_r=PAW_TURN)
    s.key(15.30, 0, fr=(0.2, 2.6, 0.8), fr_r=(42, -4, 0))        # it sinks a little, and is caught again
    s.key(15.52, 0, fr=(0.2, 3.1, 0.7), fr_r=(48, -4, 0))
    s.key(17.62, 0, fr=(0.2, 2.9, 0.7), fr_r=(46, -4, 0))
    s.key(17.90, 0, fr=(0, 0.3, 2.2), fr_r=(6, 0, 0))
    s.key(18.04, 0, fr=SIT['fr'], fr_r=O)
    step(s, 'fl', 19.14, 19.50, SEAT['fl'], SIT['fl'], 0.25, 6)
    step(s, 'bl', 19.98, 20.26, half['bl'], SIT['bl'], 0.6, 0)
    step(s, 'br', 20.20, 20.50, half['br'], SIT['br'], 0.6, 0)

    lungs = Lungs(BREATHS, LONG)

    def breath(t, c):
        ribs, gut, back, loin = (lungs._get(lungs.air, t - d) for d in (0, 0.09, 0.12, 0.18))
        c['breath'], c['gut'] = ribs, gut
        bump(c, 'chest', -0.9 * back, 0, 0)
        bump(c, 'waist', -0.6 * back, 0, 0)
        bump(c, 'hips', 0.7 * loin, 0, 0)
        doze = span(t, 1.6, 3.6, 0.4, 0.2) + span(t, 17.5, 19.4, 0.5, 0.4)      # (awake the head stays on the horizon; else it goes with the breath)
        bump(c, 'mouth', 0, 0.22 * doze * back, 0)
        c['jaw'] += min(1.0, c['jaw'] / 10.0) * 2.5 * lungs._get(lungs.air, t - 0.16)

    def alone(t, c):
        """On one foreleg, its breath held: it sways a hair, and the ribs go on without it."""
        k = span(t, 13.3, 17.5, 0.5, 0.3)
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
        flick(t, c, 'ear_r', 15.62, 9, 10, 0.16)                  # (again; given up half way)
        tip(t, c, 9.35, 14, 0.8)
        tip(t, c, 12.95, 12, 0.6)
        blink(t, c, 6.60, 0.2)
        blink(t, c, 11.62, 0.42)
        blink(t, c, 21.05, 0.24)
    s.add(breath)
    s.add(alone)
    s.add(neck)
    s.add(small)
    return s


def clips(sit=None, kit=None):
    """sit: the first pose of that clip, {bone: {rotation, position}}, which this one leaves and meets again."""
    kit = kit or Low()
    return {'lookout': lookout_score(kit).bake(kit, 'lookout', start=sit, end=sit, join=0.12, tail_join=1.4)}
