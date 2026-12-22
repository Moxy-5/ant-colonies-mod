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

LONG = 24.0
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
        'fl': (0, 0, 4.03), 'fr': (0, 0, 4.03), 'bl': (1, 0, -4.41), 'br': (-1, 0, -4.41), 'hock_l': 72, 'hock_r': 72,
        'knee_l': (0.4, 0.6, -1), 'knee_r': (-0.4, 0.6, -1), 'tail': (50, 30, 0)}
# half way up, the hind feet under it (its hind legs solved on their own: a plain half way puts the shins into the ground)
HALF = {**mix(SIT, SEAT, 0.5), 'body': (0.2, -5.22, 2.17), 'hips': (20.7, 0, 0), 'bl': (0.8, 0, -3.42), 'br': (-0.8, 0, -3.42), 'hock_l': 82.4, 'hock_r': 82.4}



def over(roll, **c):
    """The trunk tipped sideways in the world by this much (+ to its left), its rump staying as it sits."""
    m = mat_mul(euler((0, 0, roll)), euler(SEAT['body_r']))
    return {**SEAT, 'body_r': tuple(rot(m)), 'hips': tuple(rot(mat_mul(transpose(m), mat_mul(euler(SEAT['body_r']), euler(SEAT['hips']))))), **c}


# slumped: the rump on the ground, the chest hanging between its forelegs, the head hanging from that (solved: every paw carries)
SLUMP_BODY = {**SEAT, 'body': (0, -6.8, 0.69), 'body_r': (-44, 0, 0), 'waist': (8, 0, 0), 'chest': (12, 0, 0), 'hips': (20.55, 0, 0),
              'fl': SIT['fl'], 'fr': SIT['fr'], 'tail': (46, 18, 0)}
SLUMP = carry({**SLUMP_BODY, 'head': (40, 5, 8), 'blink': 1.0, 'jaw': 5, 'ear_l': (8, 18), 'ear_r': (6, 16)}, (-4, 0, 0), (16, 2, 2))
NOD = carry({**SLUMP_BODY, 'head': (54, 6, 10), 'blink': 1.0, 'jaw': 6, 'ear_l': (10, 20), 'ear_r': (8, 18)}, (8, 0, 0), (28, 2, 2))
# just sat down on it, still upright
SAT_BODY = {**mix(SLUMP_BODY, SEAT, 0.55), 'fl': SIT['fl'], 'fr': SIT['fr'], 'tail': (46, 18, 0)}
SAT = carry({**SAT_BODY, 'head': (8, 2, 2), 'blink': 0.5, 'ear_l': (4, 10), 'ear_r': (4, 8)}, (-26, 0, 0), (-8, 0, 0))
WIND = carry({**SAT_BODY, 'chest': (3, 0, 0), 'head': (-14, -8, 0), 'blink': 0.3, 'ear_l': (0, 0), 'ear_r': (0, 0)}, (-40, -2, 0), (-32, -4, 0))
TRY = carry({**SAT_BODY, 'chest': (0, 0, 0), 'head': (0, 12, 0), 'blink': 0.1, 'ear_l': (0, 0), 'ear_r': (-3, 0)}, (-48, 2, 0), (-34, 5, 0))


def stare(yaw):
    return carry({**SEAT, 'head': (0, yaw, 0), 'blink': 0.35, 'brow': 0.05, 'ear_l': (0, 2), 'ear_r': (-3, 0)}, (-44, yaw * 0.25, 0), (-26, yaw * 0.55, 0))


# over its left shoulder: the shoulders go along, and the left foreleg takes the weight
BEHIND = carry({**SEAT, 'body': (0.58, -6.08, 1.59), 'body_r': (-57.8, -10, 0), 'hips': (47.2, 5.9, 8.1), 'chest': (2, -5, -6), 'head': (4, -86, 0), 'ear_l': (0, 0), 'ear_r': (0, 0)},
               (-38, -30, 0), (-20, -56, 0))
# something far out: first the trunk goes over the left foreleg, then the paw is free. The rump stays where it is
LEAN = over(7.5, body=(0.35, -5.95, 1.54), chest=(5, -2, -3))
FOUND = carry({**LEAN, 'head': (1, -34, 0), 'ear_l': (0, 2), 'ear_r': (0, 2)}, (-40, -10, 0), (-20, -20, 0))


def on(yaw):
    """It walks out there, and the head walks with it."""
    return carry({**FOUND, 'head': (2, yaw, 0), 'ear_l': (-6, 0), 'ear_r': (-6, 0), 'brow': 0.03}, (-32, yaw * 0.28, 0), (-13, yaw * 0.62, 0))


# the breath falls out of it, and it goes back down into the same slump; the eyes half shut, the head only half as low
LETGO = carry({**SEAT, 'body': (0.1, -5.98, 1.45), 'body_r': (-55, 0, 0), 'hips': (43.6, 0, 0), 'chest': (8, 0, 0), 'head': (8, -8, 3), 'jaw': 13, 'tongue_out': 0.25,
               'blink': 0.35, 'fr': SIT['fr'], 'ear_l': (12, 18), 'ear_r': (-3, 0)}, (-22, -4, 0), (-6, -6, 0))
EASY = carry({**SLUMP_BODY, 'head': (22, -4, 5), 'jaw': 6, 'blink': 0.62, 'ear_l': (8, 18), 'ear_r': (-3, 2)}, (-14, 0, 0), (4, -2, 2))
UP_PAW, PAW_TURN = (0.0, 3.6, 0.2), (56, -4, 0)

BREATHS = [('in', 2.2, 0.7, -0.3, 0), ('in', 1.5, 0.9, -0.5, 0), ('in', 0.95, 0.5, -0.3, 0), ('hold', 1.05, 0.8), ('in', 1.3, 0.9, -0.3, 0), ('in', 1.3, 0.8, -0.2, 0),
           ('in', 1.5, 0.8, -0.2, 0), ('in', 1.4, 0.75, -0.2, 0), ('hold', 1.3, 0.5), ('in', 0.9, 0.55, -0.4, 0), ('hold', 4.3, 0.65),
           ('in', 1.3, 1.2, -1.3, 0), ('in', 1.5, 0.9, -0.6, 0), ('in', 1.6, 0.8, -0.5, 0), ('in', 1.9, 0.7, 0.0, 0)]


def lookout_score(kit=None):
    kit = kit or Low()
    s = Score(LONG)
    key = _poser(s, kit)
    seat = TRUNK + ('tail',)

    # it was only half down: the weight goes forward and off one hind foot, off the other, and the rump comes down onto them
    key(0.0, 0, **SIT)
    fwd = {**SIT, 'body': (-0.75, -4.0, 1.6), 'body_r': (-14, 0, -3), 'hips': (-8, 0, -3)}
    key(0.36, 0, only=TRUNK, **fwd)
    key(0.62, 0, only=TRUNK, **{**mix(fwd, HALF, 0.30), 'body': (-0.6, -3.9, 1.75)})
    key(0.88, 0, only=TRUNK, **{**mix(fwd, HALF, 0.55), 'body': (0.7, -4.35, 1.9), 'body_r': (-24, 0, 3)})
    key(1.28, 0, only=TRUNK, **{**HALF, 'body': (0.4, -5.2, 2.15)})
    key(1.74, 0, only=TRUNK, **{**SAT_BODY, 'body': (0.1, -6.42, 1.1), 'chest': (9, 0, 0)})
    key(2.02, 0, only=TRUNK, **SAT_BODY)
    key(0.70, 0, only=HEAD, **{**SIT, 'blink': 0.3})
    key(1.84, 0, only=HEAD, **SAT)
    key(0.55, 0, only=('tail',), **SIT)
    key(2.10, 0, only=('tail',), **SLUMP)
    # comfort wins: the head goes, is caught, goes, and takes the chest down with it; and slips once more
    key(2.12, 0, only=HEAD, **SAT)
    key(2.72, 0, only=HEAD, **{**mix(SAT, SLUMP, 0.62), 'blink': 0.95})
    key(2.94, 0, only=HEAD, **{**mix(SAT, SLUMP, 0.30), 'blink': 0.6})
    key(2.60, 0, only=TRUNK, **mix(SAT, SLUMP, 0.25))
    key(3.52, 0, only=HEAD, **SLUMP)
    key(3.64, 0, only=TRUNK, **SLUMP)
    key(3.92, 0, only=('mouth', 'head', 'jaw', 'blink'), **NOD)
    key(4.10, 0, only=('mouth', 'head', 'jaw', 'blink'), **{**SLUMP, 'blink': 0.85})
    key(4.62, 0, only=('mouth', 'head', 'jaw', 'blink'), **{**NOD, 'head': (48, 6, 9)})
    # the ear is on duty, the cat is not
    s.key(3.98, 0, ear_l=(8, 18))
    s.key(4.10, 0, ear_l=(40, 10))
    s.key(4.50, 0, ear_l=(38, 12))
    s.key(4.72, 0, ear_l=(8, 14))
    s.key(4.62, 0, ear_r=(6, 16))
    # the wind brings something: the mouth shuts, the nose goes up into it, the eyes open after it, the chest follows
    s.key(4.76, 0, jaw=0)
    key(4.66, 0, only=TRUNK, **SLUMP)
    key(5.12, 0, only=('mouth', 'head', 'ear_l', 'ear_r'), **WIND)
    key(5.24, 0, only=TRUNK, **WIND)
    s.key(4.90, 0, blink=0.95)
    s.key(5.20, 0, blink=0.3)
    s.key(5.68, 0, blink=0.12)
    key(5.82, 0, only=('mouth', 'head', 'ear_l', 'ear_r') + TRUNK, **{**WIND, 'head': (-12, -4, 0)})
    # it wants to see over the grass: first the neck alone; then the forepaws come in, each when the other carries, and the back
    # climbs under a head that stays on the horizon
    key(6.16, 0, **{**TRY, 'tail': SLUMP['tail']})
    key(6.40, 0, only=TRUNK, **{**mix(TRY, SEAT, 0.10), 'body': (0.5, -6.25, 1.16)})
    key(6.66, 0, only=TRUNK, **{**mix(TRY, SEAT, 0.36), 'body': (0.4, -6.10, 1.26)})
    key(6.86, 0, only=TRUNK, **{**mix(TRY, SEAT, 0.42), 'body': (-0.2, -6.32, 1.28)})
    key(7.08, 0, only=TRUNK, **{**mix(TRY, SEAT, 0.52), 'body': (-0.5, -6.12, 1.34)})
    key(7.34, 0, only=TRUNK, **{**mix(TRY, SEAT, 0.76), 'body': (-0.35, -6.0, 1.44)})
    key(7.56, 0, only=TRUNK, **{**mix(TRY, SEAT, 0.84), 'body': (0.05, -6.12, 1.48)})
    key(8.02, 0, only=TRUNK, **{**SEAT, 'chest': (0, 0, 0), 'waist': (3, 0, 0)})
    key(8.32, 0, only=TRUNK, **SEAT)
    key(6.70, 0, only=('tail',), **SLUMP)
    key(8.50, 0, only=('tail',), **SEAT)
    key(7.90, 0, only=HEAD, **stare(12))
    # into the light; it reads the plain place by place; a fly at its ear, and the head does not care
    key(8.52, 0, only=HEAD, **stare(12))
    key(8.76, 0, only=HEAD, **stare(35))
    s.key(9.5, 0, blink=0.3, brow=0.04)
    key(10.26, 0, only=('mouth', 'head'), **stare(35))
    key(10.50, 0, only=('mouth', 'head'), **stare(8))
    s.key(10.7, 0, blink=0.0, brow=0.0)
    key(11.26, 0, only=('mouth', 'head', 'ear_r'), **stare(8))
    key(11.32, 0, only=TRUNK, **{**SEAT, 'chest': (4, 1, 0)})
    # the same sound again; this time it answers
    s.key(11.08, 0, ear_l=(0, 2))
    s.key(11.20, 0, ear_l=(40, 12), look=O[:2])
    s.key(11.30, 0, look=(0.18, 0))
    s.key(11.52, 0, ear_l=(20, 6), blink=0.0)
    s.key(11.50, 0, look=(0.18, 0))
    key(11.70, 0, only=('mouth', 'head', 'ear_r', 'ear_l'), **{**BEHIND, 'head': (4, -89, 0)})
    key(11.92, 0, only=('mouth', 'head'), **BEHIND)
    s.key(11.80, 0, look=(0.04, 0))
    key(12.02, 0, only=TRUNK, **BEHIND)
    # it listens into it: one ear searches by itself, the head puts itself right once
    s.key(12.24, 0, ear_r=(0, 0))
    s.key(12.36, 0, ear_r=(26, 14))
    s.key(12.72, 0, ear_r=(24, 12))
    s.key(12.90, 0, ear_r=(0, 0))
    key(12.52, 0, only=('mouth', 'head'), **BEHIND)
    key(12.66, 0, only=('mouth', 'head'), **{**BEHIND, 'head': (1, -80, 0)})
    key(13.44, 0, only=('mouth', 'head', 'ear_l', 'ear_r'), **{**BEHIND, 'head': (1, -80, 0)})
    key(13.38, 0, only=TRUNK, **BEHIND)
    s.key(13.34, 0, look=(0.0, 0))
    s.key(13.48, 0, look=(-0.16, 0))
    # turning home its eyes meet something: the head stops short, dead. The trunk comes home too, and goes on, over the left
    # foreleg; only then is the tired paw free, and comes up by itself
    key(13.80, 0, only=('mouth', 'head', 'ear_l', 'ear_r'), **FOUND)
    s.key(13.82, 0, look=(0.0, 0))
    key(13.76, 0, only=TRUNK, **{**mix(SEAT, LEAN, 0.12), 'chest': (3, -2, -1)})
    key(14.16, 0, only=TRUNK, **FOUND)
    key(14.36, 0, only=HEAD, **FOUND)
    s.key(14.00, 0, ear_l=(0, 2), ear_r=(0, 2))
    s.key(14.08, 0, ear_l=(-6, 0), ear_r=(-6, 0))
    key(14.80, 0, only=HEAD, **on(-34))
    key(15.60, 0, only=('mouth', 'head'), **on(-34))
    key(15.90, 0, only=('mouth', 'head'), **{**on(-25), 'head': (4, -25, 0)})      # it walks a few steps and grazes
    key(16.34, 0, only=TRUNK, **LEAN)
    key(16.46, 0, only=TRUNK, **{**LEAN, 'body': (0.35, -5.72, 1.54)})
    key(16.80, 0, only=TRUNK, **LEAN)
    key(16.92, 0, only=('mouth', 'head'), **{**on(-25), 'head': (4, -25, 0)})
    key(17.26, 0, only=('mouth', 'head'), **on(-8))                                # it walks on, away
    key(17.62, 0, only=HEAD, **on(-8))
    key(17.40, 0, only=TRUNK, **LEAN)
    key(17.72, 0, only=TRUNK, **{**mix(LEAN, SEAT, 0.8), 'chest': (4, 0, 0)})
    # gone. The breath falls out, and what held it up goes with it, in its own time: chest, back, head; the left forepaw goes out
    key(17.94, 0, only=TRUNK, **{**LETGO, 'body': (-0.25, -6.12, 1.45), 'chest': (10, 0, 0)})
    s.key(17.78, 0, jaw=0, blink=0.1, tongue_out=0.0)
    s.key(18.02, 0, ear_l=(-6, 0))
    key(18.24, 0, only=TRUNK, **LETGO)
    key(18.36, 0, only=HEAD, **LETGO)
    key(18.62, 0, only=TRUNK, **{**mix(LETGO, SLUMP, 0.34), 'body': (-0.7, -6.22, 1.25)})
    key(18.98, 0, only=TRUNK, **{**mix(LETGO, SLUMP, 0.58), 'body': (-0.45, -6.45, 1.05)})
    key(18.90, 0, only=HEAD, **{**mix(LETGO, EASY, 0.45), 'blink': 0.45})
    key(19.62, 0, only=TRUNK, **{**SLUMP, 'body': (0.05, -6.86, 0.69)})
    key(19.92, 0, only=TRUNK, **SLUMP)
    key(19.84, 0, only=HEAD, **EASY)
    # comfort has won, but for one ear, and once the eyes
    key(20.36, 0, only=HEAD, **EASY)
    s.key(20.54, 0, blink=0.25, look=(-0.16, 0))
    s.key(21.00, 0, blink=0.25, look=(-0.16, 0))
    s.key(21.24, 0, blink=0.7, look=(0, 0))
    key(21.40, 0, only=('mouth', 'head'), **{**EASY, 'head': (24, -3, 5)})
    # and up again into the easy half sit: forward onto the forelegs, one hind foot back, a beat, the other
    key(21.30, 0, only=TRUNK, **SLUMP)
    key(21.62, 0, only=TRUNK, **{**mix(SLUMP, HALF, 0.45), 'body': (-0.1, -5.95, 1.35)})
    key(21.98, 0, only=TRUNK, **{**HALF, 'body': (-0.65, -4.85, 2.0), 'body_r': (-29, 0, -3)})
    key(22.36, 0, only=TRUNK, **{**mix(HALF, SIT, 0.45), 'body': (-0.35, -4.45, 1.95), 'body_r': (-23, 0, -1)})
    key(22.62, 0, only=TRUNK, **{**mix(HALF, SIT, 0.66), 'body': (0.65, -4.2, 1.9), 'body_r': (-19, 0, 3)})
    key(23.02, 0, only=TRUNK, **{**SIT, 'body': (0.15, -4.2, 2.0)})
    key(23.26, 0, only=TRUNK, **{**SIT, 'body': (0, -4.32, 2.0)})
    key(23.56, 0, only=TRUNK, **SIT)
    key(22.02, 0, only=('mouth', 'head', 'jaw', 'ear_l'), **{**mix(SLUMP, SIT, 0.72), 'head': (12, -5, 2), 'jaw': 0, 'ear_l': (6, 12)})
    s.key(22.02, 0, blink=0.4)
    key(23.10, 0, only=('mouth', 'head', 'jaw', 'ear_l'), **{**SIT, 'head': (2, -4, 1), 'ear_l': (4, 8)})
    s.key(23.10, 0, blink=0.2)
    key(18.40, 0, only=('tail',), **SEAT)
    key(20.10, 0, only=('tail',), **SLUMP)
    key(21.80, 0, only=('tail',), **SLUMP)
    key(23.00, 0, only=('tail',), **SIT)
    s.key(23.30, 0, ear_r=(-3, 2))                                # (one ear stays with it; it comes home last)
    s.key(23.56, 0, ear_r=(0, 3), ear_l=(0, 3))
    key(23.70, 0, only=('mouth', 'head'), **SIT)
    key(LONG, 0, **SIT)

    for tag in PAWS[:4]:
        s.key(0.0, 0, **{tag: SIT[tag]})
    s.key(0.0, 0, fl_r=O, fr_r=O, bl_r=O, br_r=O)
    step(s, 'bl', 0.32, 0.72, SIT['bl'], SEAT['bl'], 0.9, 0)
    step(s, 'br', 0.82, 1.20, SIT['br'], SEAT['br'], 0.9, 0)
    step(s, 'fr', 6.44, 6.80, SIT['fr'], SEAT['fr'], 1.3, 26)
    step(s, 'fl', 7.12, 7.48, SIT['fl'], SEAT['fl'], 1.3, 26)
    s.key(14.02, 0, fr=SEAT['fr'], fr_r=O)
    s.key(14.18, 0, fr=(0.03, 0.9, 3.6), fr_r=(22, 0, 0))        # (the wrist first)
    s.key(14.56, 0, fr=UP_PAW, fr_r=PAW_TURN)
    s.key(14.95, 0, fr=UP_PAW, fr_r=PAW_TURN)
    s.key(16.24, 0, fr=(0.1, 1.5, 1.2), fr_r=(74, -4, 0))        # it sinks, the wrist goes limp, and is caught again
    s.key(16.44, 0, fr=(0.0, 2.9, 0.5), fr_r=(50, -4, 0))
    s.key(17.36, 0, fr=(0.0, 2.3, 0.8), fr_r=(60, -4, 0))
    s.key(17.70, 0, fr=(0, 0.25, 2.2), fr_r=(6, 0, 0))
    s.key(17.80, 0, fr=SIT['fr'], fr_r=O)
    step(s, 'fl', 18.66, 19.04, SEAT['fl'], SIT['fl'], 0.4, 8)
    step(s, 'bl', 21.94, 22.32, SEAT['bl'], SIT['bl'], 0.8, 0)
    step(s, 'br', 22.58, 22.96, SEAT['br'], SIT['br'], 0.8, 0)

    lungs = Lungs(BREATHS, LONG)

    def breath(t, c):
        ribs, gut, back, loin = (lungs._get(lungs.air, t - d) for d in (0, 0.09, 0.12, 0.18))
        c['breath'], c['gut'] = ribs, gut
        bump(c, 'chest', -0.9 * back, 0, 0)
        bump(c, 'waist', -0.6 * back, 0, 0)
        bump(c, 'hips', 0.7 * loin, 0, 0)
        doze = span(t, 2.0, 4.8, 0.4, 0.2) + span(t, 18.1, 21.6, 0.3, 0.3)      # (awake the head stays on the horizon; else it goes with the breath)
        bump(c, 'mouth', 0, 0.22 * doze * back, 0)
        c['jaw'] += min(1.0, c['jaw'] / 10.0) * 2.5 * lungs._get(lungs.air, t - 0.16)

    def alone(t, c):
        """On one foreleg, its breath held: it sways a hair, and the ribs go on without it."""
        k = span(t, 14.3, 17.4, 0.5, 0.3)
        bump(c, 'chest', 0.5 * k * math.sin(1.3 * t), 0, 0.9 * k * math.sin(2.1 * t + 0.4))
        bump(c, 'fr', 0.10 * k * math.sin(2.1 * t + 0.8), 0.14 * k * math.sin(2.9 * t), 0)
        c['breath'] += 0.16 * k * math.sin(7.4 * t)
        c['gut'] += 0.22 * k * math.sin(7.4 * t - 0.7)

    def neck(t, c):
        _, line = s._line('head')
        yaw = spline(t - 0.05, line[1]) - (c['chest'][1] + c['body_r'][1])
        c['twist'] = (0.30 * yaw, 0.34 * yaw)

    def small(t, c):
        for t0 in (5.20, 5.44):                                   # two sniffs
            if t0 < t < t0 + 0.16:
                k = math.sin(math.pi * (t - t0) / 0.16)
                c['breath'] += 0.5 * k
                bump(c, 'head', -2.0 * k, 0, 0)
        flick(t, c, 'ear_r', 9.42, 30, 34, 0.26)                  # the fly
        flick(t, c, 'ear_r', 9.76, 26, 30, 0.24)
        flick(t, c, 'ear_r', 16.50, 12, 14, 0.18)                 # (it caught itself)
        tip(t, c, 5.30, 16, 0.6)                                  # (awake at that end too)
        tip(t, c, 14.30, 8, 0.4)
        tip(t, c, 14.70, 12, 0.5, (0, 0, 0.2, 0.7, 1.0, 1.0))   # (it has seen it)
        tip(t, c, 15.15, 8, 0.45, (0, 0, 0.2, 0.6, 1.0, 1.0))
        blink(t, c, 8.58, 0.2)
        blink(t, c, 13.05, 0.36)
        blink(t, c, 23.3, 0.24)
    s.add(breath)
    s.add(alone)
    s.add(neck)
    s.add(small)
    return s


def clips(sit=None, kit=None):
    """sit: the first pose of that clip, {bone: {rotation, position}}, which this one leaves and meets again."""
    kit = kit or Low()
    return {'lookout': lookout_score(kit).bake(kit, 'lookout', start=sit, end=sit, join=0.12, tail_join=1.3)}
