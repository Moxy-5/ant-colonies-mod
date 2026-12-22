"""The cheetah after its sprint (2026-12-22; docs/plans/hunt-animations.md, docs/plans/cheetah.md "The panting").

    pant        lying, 15 s, played once: from its `rest` clip's pose and back to it
    pant_stand  standing, 8 s, played once: from its `idle` pose and back to it

Joined from three rival versions: the body falls in pieces and is won back in pieces (the collapse); every breath is written by
itself and travels from the ribs to the tongue's tip (the bellows); a sound makes it hold a breath it cannot hold (the watcher).
tools/cheetah_anims.py bakes them with the rest of its clips.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from cheetah_low import LIE, STAND, Low, mix  # noqa: E402
from cheetah_meal import PAWS, STANDING, blink, flick, step, tip  # noqa: E402
from cheetah_score import Score, bump, span  # noqa: E402
from motion_kit import ease  # noqa: E402

LYING, UP = 15.0, 8.0
O = (0, 0, 0)

# --- the breath ---------------------------------------------------------------------------------------------------------


class Lungs:
    """Breaths one by one: ('in', seconds, top, bottom, whole): up in two fifths of its time, down in the rest; whole: how much
    of the body goes with it (0 the ribs alone, 1 all of it). ('hold', seconds, at): no breath."""

    def __init__(self, parts, length, start=0.0, steps=120):
        total = sum(p[1] for p in parts)
        self.k, self.dt = length / total, 1.0 / steps
        self.air, self.deep, self.slow = [], [], []
        air, t0, i = start, 0.0, 0
        n = round(length * steps)
        for j in range(n + 1):
            t = j * self.dt / self.k
            while i < len(parts) - 1 and t > t0 + parts[i][1] + 1e-9:
                t0 += parts[i][1]
                air = parts[i][3] if parts[i][0] == 'in' else parts[i][2]
                i += 1
            p, u = parts[i], min(1.0, (t - t0) / parts[i][1])
            if p[0] == 'in':
                v = air + (p[2] - air) * ease(u / 0.4) if u < 0.4 else p[2] + (p[3] - p[2]) * ease((u - 0.4) / 0.6)
                w, s = p[4], p[1]
            else:
                v, w, s = air + (p[2] - air) * ease(min(1.0, u * p[1] / 0.15)), 0.0, 0.4
            self.air.append(v)
            self.deep.append(w)
            self.slow.append(min(2.0, max(1.0, s / 0.36)))
        self.deep, self.slow = (self._soft(v, round(0.14 * steps)) for v in (self.deep, self.slow))

    @staticmethod
    def _soft(v, r):
        for _ in range(2):
            v = [sum(v[max(0, i - r):i + r + 1]) / len(v[max(0, i - r):i + r + 1]) for i in range(len(v))]
        return v

    def _get(self, line, t):
        x = max(0.0, min(len(line) - 1.0, t / self.dt))
        i = min(len(line) - 2, int(x))
        return line[i] + (line[i + 1] - line[i]) * (x - i)

    def __call__(self, t, c, ground=0.0, chin=0.0):
        """The breath at t on the controls c. ground: its chest lies on the ground, so the back must rise; chin: the chin lies
        on a paw, so the skull must rise."""
        slow = self._get(self.slow, t)
        ribs, gut, back, neck, head, jaw, tongue = (self._get(self.air, t - d * slow) for d in (0, 0.06, 0.07, 0.09, 0.12, 0.14, 0.17))
        w = 0.13 + 0.87 * self._get(self.deep, t - 0.08)
        c['breath'] = ribs
        c['gut'] = gut * (0.75 if gut > 0 else 1.2)
        rise = back * (0.17 + 0.16 * ground) + 0.34 * ground    # (on the ground: from the empty chest up)
        bump(c, 'body', 0, rise + 0.15 * w * back * (1 - ground), -0.30 * w * back)
        bump(c, 'chest', -(0.9 + 2.6 * w) * back, 0, 0)
        bump(c, 'waist', -4.2 * w * back, 0, 0)
        free = 1.0 - chin
        bump(c, 'mouth', 0, free * (rise + 0.12 * neck + 1.75 * w * neck), -free * 0.45 * w * neck)
        bump(c, 'head', -(1.3 + 5.5 * w) * free * head - 2.0 * chin * head, 0, 0.8 * free * head)
        mouth_open = min(1.0, c['jaw'] / 14.0)                    # (a shut mouth stays shut)
        c['jaw'] += mouth_open * ((2.0 * chin - 1.6 * free) * jaw - 3.0 * w * free * jaw)
        c['tongue_out'] = max(0.0, min(1.0, c['tongue_out'] - mouth_open * 0.10 * tongue))
        c['tongue'] -= mouth_open * 2.5 * tongue
        c['blink'] = max(0.0, min(1.0, c['blink'] - (0.05 * head if 0.05 < c['blink'] < 0.97 else 0)))
        bump(c, 'ear_l', 0.8 * head, 2.4 * head)                 # (the loose ear shakes with it; the other one listens and does not)


def pants(gaps, top, bottom, whole=0.0):
    """Quick breaths, never two alike: each gap its length, every fourth deeper."""
    return [('in', g, top + (0.22 if i % 4 == 2 else -0.14 if i % 4 == 0 else 0.0), bottom - (0.25 if i % 4 == 2 else 0.0), whole)
            for i, g in enumerate(gaps)]


def _poser(s, kit):
    def key(t, lag=1.0, only=None, **c):
        """A pose at t, the neck written as the mouth's place, the paws left to their own lines."""
        c['mouth'] = kit.mouth_of(**c)
        s.key(t, lag, **{k: v for k, v in c.items() if k not in PAWS + ('bl_r', 'br_r', 'neck', 'neck2', 'breath', 'gut')
                         and (only is None or k in only)})
    return key


HEAD = ('mouth', 'head', 'jaw', 'tongue_out', 'tongue', 'blink', 'look', 'ear_l', 'ear_r')
TRUNK = ('body', 'body_r', 'waist', 'chest', 'hips', 'elbow_l', 'elbow_r', 'knee_l', 'knee_r', 'hock_l', 'hock_r')


def trunk(p, **more):
    return {**p, **more}


# --- lying --------------------------------------------------------------------------------------------------------------
REST = {**LIE, 'body': (0, -7.25, 0.4), 'waist': (1.5, 0, 0), 'chest': (-1.5, 0, 0), 'hips': (-2, 0, 0), 'neck': (8, 4, 0), 'neck2': (4, 4, 0),
        'head': (4, 8, 0), 'fl': (0.3, 0, -4.8), 'fr': (-0.3, 0, -4.8), 'bl': (0.65, 0, -2.6), 'br': (-0.65, 0, -2.6), 'hock_l': 68, 'hock_r': 68,
        **{k: STAND[k] for k in ('elbow_l', 'elbow_r', 'knee_l', 'knee_r')}}                 # (its `rest` clip's own first pose)
# the chest goes first: the rump has not heard yet, the head is left behind
CHEST = {**REST, 'elbow_l': (0.9, 0, 1), 'elbow_r': (-0.9, 0, 1), 'body': (0, -8.0, 0.2), 'body_r': (5, 0, 0), 'waist': (3, 0, 0),
         'chest': (-2, 0, 3), 'hips': (-3, 0, 0), 'neck': (12, 2, 0), 'neck2': (-10, 2, 0), 'head': (-18, 4, 5), 'fl': (1.9, 0, -6.4), 'fr': (-1.2, 0, -5.0),
         'jaw': 20, 'tongue_out': 0.4, 'blink': 0.25, 'ear_l': (14, 14), 'ear_r': (8, 10), 'tail': (10, 4, 6)}
# the right hip lets go: both hind feet slip out to its left, the head swings the other way
SIDE = {'bl': (5.4, 0, -3.8), 'br': (6.2, 0, -6.6), 'bl_r': (0, -34, 0), 'br_r': (0, -40, 0), 'knee_l': (1, 0.6, -1), 'knee_r': (0.3, 0.2, -1),
        'hock_l': 82, 'hock_r': 82}
HIP = {**CHEST, **SIDE, 'body': (-0.8, -9.05, 0.4), 'body_r': (-4, 0, -7), 'waist': (1, 0, -13), 'hips': (-13, 10, -42), 'chest': (3, -4, 17),
       'neck': (24, 6, 0), 'neck2': (14, 8, 0), 'head': (18, 14, -14), 'jaw': 24, 'tongue_out': 0.7, 'blink': 0.7, 'ear_l': (16, 26), 'ear_r': (10, 20),
       'tail': (22, 7, 0)}
# nothing left: the chin on its own left wrist
FLOOR = {**HIP, 'body': (-1, -9.0, 0.2), 'body_r': (-5, 0, -6), 'waist': (1.5, -4, -10), 'chest': (3, -9, 15), 'mouth': (3.2, 3.5, -15.6), 'head': (4, -10, 12),
         'fl': (0.8, 0, -7.4), 'fr': (-3.0, 0, -2.6), 'jaw': 17, 'tongue_out': 1.0, 'blink': 0.6, 'ear_l': (30, 34), 'ear_r': (14, 24)}
# a sound: a head on full alert on top of a body that has been thrown away
ALERT = {**FLOOR, 'body': (-1, -8.95, 0.0), 'body_r': (-6.5, 0, -6), 'mouth': None, 'neck': (-6, -6, 0), 'neck2': (-6, -10, 0), 'head': (3, -32, 0),
         'jaw': 0, 'tongue_out': 0.0, 'blink': 0.0, 'look': (0.1, 0), 'ear_l': (0, 0), 'ear_r': (0, 0)}
# the breath wins: the head is thrown down, between its paws this time
THROWN = {**FLOOR, 'body': (-0.9, -8.9, 0.3), 'mouth': None, 'neck': (28, 0, 0), 'neck2': (11, 2, 0), 'head': (18, 6, -10), 'jaw': 28, 'tongue_out': 1.0,
          'blink': 0.45, 'look': (0, 0), 'ear_l': (14, 30), 'ear_r': (12, 22)}
# won back, the front first: the elbows are under it again, the hip still lies where it fell
FRONT = {**FLOOR, 'elbow_l': (0.4, -0.2, 1), 'elbow_r': (-0.4, -0.2, 1), 'body': (-0.7, -8.8, 0.4), 'body_r': (-8, 0, -5), 'waist': (-2, -3, -9), 'chest': (0, -4, 10),
         'hips': (-3, 10, -42), 'mouth': None, 'fl': (0.5, 0, -5.2), 'fr': (-0.8, 0, -4.6), 'neck': (16, 4, 0), 'neck2': (8, 4, 0), 'head': (10, 6, 4), 'jaw': 15,
         'tongue_out': 0.5, 'blink': 0.35, 'ear_l': (8, 12), 'ear_r': (2, 6)}
LOOK = {**FRONT, 'body': (-0.6, -8.5, 0.4), 'body_r': (-9, 0, -4), 'neck': (6, 6, 0), 'neck2': (-2, 8, 0), 'head': (1, 18, 0), 'jaw': 2, 'tongue_out': 0.0, 'blink': 0.0,
        'ear_l': (4, 4), 'ear_r': (0, 0)}

BREATHS = ([('in', 0.36, 1.1, -0.3, 0.1), ('in', 0.36, 1.3, -0.9, 0.2), ('hold', 0.10, -0.9), ('in', 0.34, 1.5, -0.6, 0.0), ('in', 0.36, 1.4, -0.5, 0.0),
            ('in', 0.32, 1.0, -0.9, 0.0), ('hold', 0.12, -0.9)]
           + pants((0.32, 0.34, 0.41, 0.33, 0.35, 0.33, 0.42, 0.34, 0.36, 0.39, 0.45, 0.38, 0.40), 1.65, -0.55)
           + [('hold', 1.45, 0.85), ('hold', 0.20, -1.0), ('in', 0.80, 1.8, -1.0, 1.0), ('in', 0.98, 1.7, -0.9, 0.8), ('in', 0.52, 1.3, -0.5, 0.35),
              ('hold', 0.46, 0.25), ('in', 0.56, 1.2, -0.4, 0.25), ('in', 1.05, 1.6, -0.35, 0.45), ('in', 0.70, 0.95, -0.3, 0.15), ('in', 0.80, 0.75, -0.25, 0.1),
              ('in', 0.95, 0.6, -0.2, 0.05), ('in', 0.70, 0.35, 0.0, 0.0)])


def pant_score(kit=None):
    kit = kit or Low()
    s = Score(LYING)
    key = _poser(s, kit)
    key(0.0, 0, **REST)
    # it thinks it can sit up
    key(0.30, 0, **{**REST, 'jaw': 17, 'tongue_out': 0.3, 'head': (7, 6, 2), 'ear_l': (8, 10), 'ear_r': (6, 8)})
    key(0.44, 0, only=TRUNK + ('tail',), **REST)
    # the chest goes; the head is left behind, and nods after it
    key(0.66, 0, only=TRUNK, **{**CHEST, 'body': (0, -8.3, 0.2)})
    key(0.86, 0, only=TRUNK, **CHEST)
    key(0.72, 0, only=HEAD, **CHEST)
    key(1.02, 0, only=HEAD, **{**CHEST, 'neck': (20, 2, 0), 'neck2': (4, 2, 0), 'head': (10, 4, 4)})
    key(1.26, 0, only=HEAD, **{**CHEST, 'neck': (17, 2, 0), 'neck2': (0, 2, 0), 'head': (4, 4, 4), 'blink': 0.4})
    key(1.34, 0, only=tuple(n for n in TRUNK if 'knee' not in n) + ('tail',), **CHEST)
    s.key(1.30, 0, knee_l=CHEST['knee_l'], knee_r=CHEST['knee_r'])
    s.key(1.44, 0, knee_l=HIP['knee_l'], knee_r=HIP['knee_r'])                      # (the knees go with the feet, before the hip drops)
    # the right hip goes; the thud runs forward and swings the head
    key(1.62, 0, only=TRUNK, **{**HIP, 'body': (-0.9, -9.4, 0.4), 'hips': (-13, 10, -45)})
    key(1.80, 0, only=TRUNK, **HIP)
    key(1.92, 0, only=('tail',), **HIP)
    key(1.80, 0, only=HEAD, **HIP)
    # the head loses: it sinks and is caught, twice, each time lower
    key(2.12, 0, only=HEAD, **{**HIP, 'neck': (34, 4, 0), 'neck2': (20, 5, 0), 'head': (28, 8, -10), 'blink': 0.85})
    key(2.34, 0, only=HEAD, **{**HIP, 'neck': (24, 1, 0), 'neck2': (12, 1, 0), 'head': (12, 2, -3), 'blink': 0.45})
    key(2.74, 0, only=HEAD, **{**HIP, 'neck': (36, -3, 0), 'neck2': (24, -4, 0), 'head': (26, -4, 6), 'blink': 0.9})
    key(2.92, 0, only=HEAD, **{**HIP, 'neck': (32, -4, 0), 'neck2': (18, -5, 0), 'head': (17, -7, 9), 'blink': 0.6})
    key(2.95, 0, only=TRUNK, **HIP)
    key(3.28, 0, only=TRUNK, **FLOOR)
    key(3.26, 0, only=HEAD, **FLOOR)
    key(3.36, 0, only=HEAD, **{**FLOOR, 'mouth': (3.2, 3.95, -15.6), 'head': (1, -10, 12), 'blink': 0.85})
    key(3.50, 0, only=HEAD, **{**FLOOR, 'blink': 0.8})
    # only the breath moves
    sunk = {**FLOOR, 'body': (-1, -9.1, 0.2), 'blink': 0.92, 'head': (5, -10, 14), 'ear_l': (30, 38)}
    key(5.90, 0, **sunk)
    key(6.38, 0, **{**sunk, 'blink': 0.9})
    # a sound: eyes, jaw, and then the head shoots up; and it holds its breath
    s.key(6.46, 0, blink=0.88, ear_r=(14, 24))
    s.key(6.56, 0, blink=0.0, ear_r=(0, 0))
    s.key(6.62, 0, ear_l=(0, 0), jaw=3, tongue_out=0.0, look=(0.12, 0))
    key(6.60, 0, only=('mouth', 'head') + TRUNK, **{**sunk, 'blink': 0})
    key(6.90, 0, **{**ALERT, 'head': (0, -36, 0)})
    key(7.08, 0, **ALERT)
    key(7.70, 0, **{**ALERT, 'head': (3, -30, 1)})
    key(8.02, 0, **{**ALERT, 'head': (5, -29, 3), 'jaw': 0, 'blink': 0.2, 'neck': (-3, -6, 0)})
    # it cannot: the mouth bursts open first, the ribs fall in, the head is thrown down
    s.key(8.10, 0, jaw=26, tongue_out=0.5)
    key(8.38, 0, **{**THROWN, 'neck': (36, 0, 0), 'neck2': (18, 2, 0), 'head': (28, 6, -12)})
    key(8.58, 0, **THROWN)
    key(9.60, 0, **{**THROWN, 'blink': 0.6})
    key(10.42, 0, **{**THROWN, 'neck': (28, 1, 0), 'neck2': (12, 3, 0), 'head': (18, 5, -6), 'jaw': 22, 'tongue_out': 0.7, 'blink': 0.55})
    # it swallows
    gulp = {**THROWN, 'neck': (24, 2, 0), 'neck2': (18, 3, 0), 'head': (24, 5, -5), 'jaw': 0, 'tongue_out': 0.0, 'blink': 0.92}
    key(10.66, 0, only=HEAD, **gulp)
    key(10.84, 0, only=HEAD, **{**gulp, 'head': (19, 5, -4)})
    key(11.05, 0, only=HEAD, **{**gulp, 'neck': (26, 2, 0), 'neck2': (12, 3, 0), 'head': (16, 5, -3), 'jaw': 16, 'tongue_out': 0.5, 'blink': 0.4})
    # won back, the front first, in two pulls; the head last
    key(11.34, 0, only=TRUNK, **{**THROWN, 'body': (-0.9, -9.0, 0.3)})
    key(11.72, 0, only=TRUNK, **{**mix({**THROWN, 'neck': O, 'neck2': O}, FRONT, 0.7), 'body': (-0.8, -8.8, 0.3)})
    key(11.86, 0, only=TRUNK, **{**mix({**THROWN, 'neck': O, 'neck2': O}, FRONT, 0.5), 'body': (-0.8, -8.95, 0.3)})
    key(12.26, 0, only=TRUNK, **FRONT)
    key(11.60, 0, only=HEAD, **{**FRONT, 'neck': (28, 2, 0), 'neck2': (14, 3, 0), 'head': (20, 4, 2), 'blink': 0.45})
    key(12.34, 0, only=HEAD, **FRONT)
    # it looks out; the mouth stays shut now
    key(12.86, 0.6, **LOOK)
    key(13.28, 0, **{**LOOK, 'head': (1, 21, 0)})
    # the hip last: the belly lifts a little, the hind feet come back under it one after the other
    key(13.62, 0, only=TRUNK, **{**mix(LOOK, REST, 0.55), 'body': (-0.2, -6.8, 0.4)})
    key(14.16, 0, only=TRUNK, **{**REST, 'body': (0, -6.95, 0.4)})
    key(14.52, 0, only=TRUNK, **REST)
    key(14.05, 0, only=HEAD + ('tail',), **{**REST, 'head': (3, 14, 0), 'blink': 0.0})
    key(14.70, 0, **REST)
    key(15.0, 0, **REST)

    r, c1, f, fr = REST, CHEST, FLOOR, FRONT
    for tag in PAWS[:4]:
        s.key(0.0, 0, **{tag: r[tag]})
    s.key(0.0, 0, fl_r=O, fr_r=O, bl_r=O, br_r=O)
    step(s, 'fl', 0.44, 0.66, r['fl'], c1['fl'], 0.35, 6)
    step(s, 'fr', 0.56, 0.78, r['fr'], c1['fr'], 0.3, 5)
    step(s, 'bl', 1.26, 1.48, r['bl'], SIDE['bl'], 0.5, 0, O, SIDE['bl_r'])
    step(s, 'br', 1.32, 1.56, r['br'], SIDE['br'], 0.4, 0, O, SIDE['br_r'])
    step(s, 'fr', 2.40, 2.66, c1['fr'], f['fr'], 0.5, 8)
    step(s, 'fl', 2.96, 3.16, c1['fl'], f['fl'], 0.5, 8)
    step(s, 'fr', 10.92, 11.16, f['fr'], fr['fr'], 0.9, 14)
    step(s, 'fl', 11.20, 11.42, f['fl'], fr['fl'], 0.9, 14)
    step(s, 'br', 13.34, 13.78, SIDE['br'], r['br'], 1.0, 0, SIDE['br_r'], O)
    step(s, 'bl', 13.80, 14.12, SIDE['bl'], r['bl'], 0.9, 0, SIDE['bl_r'], O)
    step(s, 'fr', 14.12, 14.30, fr['fr'], r['fr'], 0.5, 8)
    step(s, 'fl', 14.34, 14.52, fr['fl'], r['fl'], 0.5, 8)

    lungs = Lungs(BREATHS, LYING)

    def breath(t, c):
        ground = ease(max(0.0, min(1.0, (t - 0.5) / 0.5))) * (1.0 - ease(max(0.0, min(1.0, (t - 11.4) / 0.8))))
        chin = span(t, 3.20, 6.66, 0.06, 0.08)
        lungs(t, c, ground, chin)

    def small(t, c):
        for t0, k in ((7.24, 0.35), (7.52, 0.5), (7.74, 0.7), (7.91, 0.9)):          # the belly kicks under the held breath
            if t0 < t < t0 + 0.2:
                h = k * math.sin(math.pi * (t - t0) / 0.2)
                c['gut'] = (c['gut'] or 0.0) + 1.3 * h
                bump(c, 'waist', 1.4 * h, 0, 0)
                bump(c, 'body', 0, 0.16 * h, 0)
        w = span(t, 7.5, 8.05, 0.4, 0.05)                         # and the neck begins to shake
        bump(c, 'head', 0.9 * w * math.sin(t * 74), 0, 1.0 * w * math.sin(t * 61 + 1))
        flick(t, c, 'ear_r', 4.55, -6, 20, 0.32)
        flick(t, c, 'ear_r', 9.55, 8, 18, 0.3)
        flick(t, c, 'ear_l', 12.55, 10, 22, 0.3)
        tip(t, c, 6.62, 7, 0.8, (0, 0, 0, 0, 0.6, 1.0))
        tip(t, c, 13.0, 26, 0.9, (0, 0, 0.2, 0.5, 0.9, 1.0))
        blink(t, c, 13.05, 0.24)
        k = span(t, 3.24, 3.62, 0.05, 0.25)                       # the toes spread when the chin lands on them
        c['claws'] += 0.35 * k
    s.add(breath)
    s.add(small)
    return s


# --- standing -----------------------------------------------------------------------------------------------------------
LEGS = {'fl': (1.6, 0, -2.6), 'fr': (-1.2, 0, -1.4), 'bl': (0.4, 0, -1.6), 'br': (-0.4, 0, 0.4)}
BRAKED = {**STAND, **LEGS, 'body': (0, -1.8, 1.2), 'body_r': (4, 0, 0), 'waist': (4, 0, 0), 'chest': (2, 0, 0), 'hips': (-10, 0, 0), 'neck': (30, 0, 0), 'neck2': (8, 0, 0),
          'head': (18, 0, 5), 'jaw': 24, 'tongue_out': 0.7, 'blink': 0.3, 'ear_l': (16, 20), 'ear_r': (12, 16), 'tail': (4, 2, 4)}
HANG = {**BRAKED, 'body': (-0.6, -2.1, 0.8), 'body_r': (-1, 0, -3), 'waist': (10, 0, 0), 'chest': (5, 0, 0), 'hips': (-17, 0, 0), 'neck': (46, 0, 0), 'neck2': (20, 0, 0),
        'head': (32, 3, 9), 'jaw': 25, 'tongue_out': 1.0, 'blink': 0.55, 'ear_l': (18, 28), 'ear_r': (8, 18), 'tail': (0, 0, 0)}
KNEE = {**HANG, 'body': (1.5, -4.3, 0.0), 'body_r': (4, 0, 14), 'waist': (12, 0, 4), 'chest': (4, 0, 4), 'hips': (-20, 0, -14), 'neck': (34, -4, 4), 'neck2': (10, -4, 4),
        'head': (22, -8, 20), 'elbow_l': (1.2, 0, 1), 'jaw': 18, 'tongue_out': 0.7, 'blink': 0.0, 'ear_l': (22, 24), 'ear_r': (22, 20)}
LEFT_WIDE = (2.6, 0, -2.2)
AWAKE = {**HANG, 'body': (-1.0, -1.5, 0.8), 'body_r': (-2, 0, -4), 'waist': (6, 0, 0), 'chest': (1, -3, 0), 'hips': (-11, 0, 2), 'neck': (34, -6, 0), 'neck2': (6, -8, 0),
         'head': (8, -20, 2), 'jaw': 20, 'tongue_out': 0.6, 'blink': 0.05, 'look': (0.06, 0), 'ear_l': (2, 4), 'ear_r': (4, 8), 'tail': (0, 0, 4)}
RISE = {**BRAKED, 'body': (-1.0, -0.9, 0.6), 'body_r': (0, 0, -4), 'waist': (3, 0, 0), 'chest': (0, 0, 0), 'hips': (-7, 0, 3), 'neck': (14, 5, 0), 'neck2': (2, 4, 0),
        'head': (14, 10, 5), 'jaw': 15, 'tongue_out': 0.5, 'blink': 0.35, 'ear_l': (10, 14), 'ear_r': (2, 4), 'tail': (4, 2, 10)}

BREATHS_UP = ([('in', 0.42, 1.4, -0.4, 0.3)] + pants((0.33, 0.34, 0.40, 0.32, 0.36), 1.6, -0.6, 0.02)
              + [('in', 0.72, 1.8, -1.0, 0.75), ('in', 0.86, 1.8, -1.2, 1.0), ('hold', 0.22, -1.2)]
              + pants((0.34, 0.33, 0.38, 0.36), 1.7, -0.6, 0.05)
              + [('hold', 0.42, 0.3), ('in', 0.44, 1.2, -0.4, 0.2), ('in', 0.48, 0.9, -0.35, 0.15), ('in', 0.56, 0.7, -0.25, 0.1), ('in', 0.66, 0.5, -0.1, 0.05)])


def pant_stand_score(kit=None):
    kit = kit or Low()
    s = Score(UP)
    key = _poser(s, kit)
    key(0.0, 0, **STANDING)
    # two paws stamp, the body stops, the head goes on
    key(0.22, 0, **{**mix(STANDING, BRAKED, 0.35), 'blink': 0.0})
    key(0.50, 0, only=TRUNK, **{**BRAKED, 'body': (0, -2.2, 1.3)})
    key(0.62, 0, only=HEAD, **{**BRAKED, 'neck': (36, 0, 0), 'neck2': (12, 0, 0), 'head': (26, 0, 6)})
    key(0.80, 0, only=TRUNK, **BRAKED)
    key(0.92, 0, only=HEAD + ('tail',), **BRAKED)
    # it hangs, and sways from leg to leg
    key(1.55, 0.7, **HANG)
    key(2.20, 0.7, **{**HANG, 'body': (0.5, -2.2, 0.8), 'body_r': (-1, 0, 2), 'hips': (-17, 0, -2), 'head': (33, 1, 5), 'blink': 0.7})
    key(2.85, 0.7, **{**HANG, 'body': (-0.5, -2.2, 0.8), 'head': (34, 2, 8), 'blink': 0.8})
    key(3.42, 0.5, **{**HANG, 'body': (0.6, -2.5, 0.7), 'body_r': (0, 0, 4), 'hips': (-18, 0, -4), 'head': (36, 0, 10), 'blink': 0.92})
    # empty: the left foreleg gives way; the jolt opens its eyes and it shoves itself up again
    key(3.72, 0, only=TRUNK, **KNEE)
    key(3.80, 0, only=HEAD, **KNEE)
    key(3.80, 0, only=TRUNK, **{**KNEE, 'body': (1.5, -4.2, 0.0)})
    key(4.12, 0, only=TRUNK, **{**AWAKE, 'body': (-1.2, -1.1, 0.7), 'body_r': (-3, 0, -5)})
    key(4.24, 0, only=HEAD, **{**AWAKE, 'neck': (28, -4, 0), 'head': (2, -14, 4)})
    key(4.42, 0, **AWAKE)
    key(5.00, 0, **{**AWAKE, 'head': (10, -14, 3), 'blink': 0.2})
    # a swallow; then the head comes up a little with every breath
    gulp = {**AWAKE, 'neck': (36, -3, 0), 'neck2': (18, -3, 0), 'head': (20, -6, 1), 'jaw': 0, 'tongue_out': 0.0, 'blink': 0.92, 'look': (0, 0)}
    key(5.34, 0, only=HEAD, **gulp)
    key(5.52, 0, only=HEAD, **{**gulp, 'head': (15, -5, 1)})
    key(5.76, 0.4, **{**mix({**AWAKE, 'look': (0, 0)}, RISE, 0.6), 'jaw': 18, 'tongue_out': 0.5, 'blink': 0.35})
    key(6.22, 0.8, **RISE)
    key(6.62, 0.6, **{**mix(RISE, STANDING, 0.55), 'body': (-0.6, -0.6, 0.3), 'jaw': 11, 'tongue_out': 0.3, 'blink': 0.15})
    key(7.12, 0.6, **{**mix(RISE, STANDING, 0.85), 'body': (0.3, -0.45, 0.1), 'jaw': 7, 'tongue_out': 0.0, 'blink': 0.05})
    key(7.42, 0.4, **{**STANDING, 'body': (-0.1, -0.35, 0), 'neck': (3, -3, 0), 'head': (3, -8, 0)})
    key(7.86, 0, **STANDING)
    key(8.0, 0, **STANDING)

    for tag in PAWS[:4]:
        s.key(0.0, 0, **{tag: O})
    s.key(0.0, 0, fl_r=O, fr_r=O, bl_r=O, br_r=O)
    step(s, 'fl', 0.06, 0.26, O, LEGS['fl'], 1.2, 12)
    step(s, 'fr', 0.30, 0.50, O, LEGS['fr'], 1.0, 12)
    step(s, 'bl', 0.54, 0.74, O, LEGS['bl'], 0.9)
    step(s, 'br', 0.80, 0.96, O, LEGS['br'], 0.5)
    step(s, 'fl', 4.14, 4.30, LEGS['fl'], LEFT_WIDE, 0.8, 16)
    step(s, 'fl', 6.36, 6.58, LEFT_WIDE, O, 1.2, 16)
    step(s, 'fr', 6.76, 6.96, LEGS['fr'], O, 1.0, 16)
    step(s, 'bl', 7.02, 7.20, LEGS['bl'], O, 0.9)
    step(s, 'br', 7.26, 7.42, LEGS['br'], O, 0.6)

    lungs = Lungs(BREATHS_UP, UP)

    def small(t, c):
        lungs(t, c)
        k = span(t, 3.86, 4.40, 0.1, 0.2)                         # the leg that gave way shakes as it takes the weight
        bump(c, 'body', 0.10 * k * math.sin(t * 70), 0.08 * k * math.sin(t * 83), 0)
        flick(t, c, 'ear_r', 1.95, -4, 18, 0.32)
        flick(t, c, 'ear_l', 6.45, 10, 22, 0.3)
        tip(t, c, 6.9, 16, 0.8, (0, 0, 0.2, 0.5, 0.9, 1.0))
        blink(t, c, 4.74, 0.2)
        blink(t, c, 7.24, 0.22)
    s.add(small)
    return s


def clips(rest=None, idle=None, kit=None):
    """Both clips; rest, idle: the first poses of those clips, {bone: {rotation, position}}, which these leave and meet again."""
    kit = kit or Low()
    return {'pant': pant_score(kit).bake(kit, 'pant', start=rest, end=rest, join=0.25, tail_join=1.1),
            'pant_stand': pant_stand_score(kit).bake(kit, 'pant_stand', start=idle, end=idle, join=0.25, tail_join=0.5)}
