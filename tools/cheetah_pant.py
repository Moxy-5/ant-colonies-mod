"""The cheetah after its sprint (2026-12-22; docs/plans/hunt-animations.md, docs/plans/cheetah.md "The panting").

    pant        lying, 15 s, played once: from its `rest` clip's pose and back to it
    pant_stand  standing, 9.5 s, played once: from its `idle` pose and back to it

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

LYING, UP = 15.0, 9.5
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
        w_body = w * (1.0 - 0.62 * ground)                       # (lying, the elbows stay down: the ribs do it, not the arms)
        c['breath'] = 1.25 * ribs
        c['gut'] = gut * 1.25
        rise = back * (0.13 + 0.10 * ground) + 0.36 * ground     # (on the ground: from the empty chest up)
        bump(c, 'body', 0, rise + 0.15 * w * back * (1 - ground), -0.30 * w_body * back)
        bump(c, 'chest', -(0.7 + 2.6 * w_body) * back, 0, 0)
        bump(c, 'waist', -4.2 * w_body * back - 0.5 * back, 0, 0)
        loin = self._get(self.air, t - 0.11 * slow)               # (and it runs on into the loin, the rump and the tail's root)
        bump(c, 'hips', (0.8 + 1.6 * w) * loin, 0, 0.7 * loin)
        bump(c, 'tail', 0.5 * loin, 0, 0)
        free = 1.0 - chin
        bump(c, 'mouth', 0, free * (rise + 0.12 * neck + 1.75 * w_body * neck), -free * 0.45 * w * neck)
        bump(c, 'head', -(1.3 + 5.5 * w_body) * free * head - 2.0 * chin * head, 0, 0.8 * free * head)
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
# (it lies on that hip: the belly rests, the upper hind leg lies on the lower one)
SIDE = {'bl': (5.6, 0.5, -3.4), 'br': (7.0, 0, -6.6), 'bl_r': (0, -34, 0), 'br_r': (0, -40, 0), 'knee_l': (1, 0.4, -1), 'knee_r': (0.3, 0.2, -1),
        'hock_l': 82, 'hock_r': 82}
HIP = {**CHEST, **SIDE, 'body': (-1.0, -9.5, 0.3), 'body_r': (-8, 0, -8), 'waist': (2, -2, -17), 'hips': (-7, 13, -60), 'chest': (6, -5, 22),
       'neck': (24, 6, 0), 'neck2': (14, 8, 0), 'head': (18, 14, -14), 'jaw': 24, 'tongue_out': 0.7, 'blink': 0.7, 'ear_l': (16, 26), 'ear_r': (10, 20),
       'tail': (17, 13, 0)}
# nothing left: the chin on its own left wrist
FLOOR = {**HIP, 'body': (-1.2, -9.5, 0.2), 'body_r': (-9, 0, -8), 'waist': (2, -5, -18), 'chest': (6, -9, 22), 'mouth': (3.2, 3.5, -15.6), 'head': (4, -10, 12),
         'fl': (0.8, 0, -7.4), 'fr': (-3.0, 0, -2.6), 'jaw': 17, 'tongue_out': 1.0, 'blink': 0.6, 'ear_l': (30, 34), 'ear_r': (14, 24)}
# a sound: a head on full alert on top of a body that has been thrown away
ALERT = {**FLOOR, 'body': (-1.2, -9.4, 0.0), 'body_r': (-10, 0, -8), 'mouth': None, 'neck': (4, -6, 0), 'neck2': (-2, -10, 0), 'head': (4, -32, 0),
         'jaw': 0, 'tongue_out': 0.0, 'blink': 0.0, 'look': (0.1, 0), 'ear_l': (0, 0), 'ear_r': (0, 0)}
# the breath wins: the head is thrown down, between its paws this time
THROWN = {**FLOOR, 'body': (-1.1, -9.4, 0.3), 'mouth': None, 'neck': (28, 0, 0), 'neck2': (11, 2, 0), 'head': (18, 6, -10), 'jaw': 28, 'tongue_out': 1.0,
          'blink': 0.45, 'look': (0, 0), 'ear_l': (14, 30), 'ear_r': (12, 22)}
# won back, the front first: the elbows are under it again, the hip still lies where it fell
FRONT = {**FLOOR, 'elbow_l': (0.4, -0.2, 1), 'elbow_r': (-0.4, -0.2, 1), 'body': (-0.9, -8.8, 0.4), 'body_r': (-11, 0, -6), 'waist': (-2, -4, -15), 'chest': (1, -4, 15),
         'hips': (0, 13, -58), 'mouth': None, 'fl': (0.5, 0, -5.2), 'fr': (-0.8, 0, -4.6), 'neck': (16, 4, 0), 'neck2': (8, 4, 0), 'head': (10, 6, 4), 'jaw': 15,
         'tongue_out': 0.5, 'blink': 0.35, 'ear_l': (8, 12), 'ear_r': (2, 6)}
LOOK = {**FRONT, 'body': (-0.8, -8.6, 0.4), 'body_r': (-12, 0, -5), 'neck': (6, 6, 0), 'neck2': (-2, 8, 0), 'head': (1, 18, 0), 'jaw': 2, 'tongue_out': 0.0, 'blink': 0.0,
        'ear_l': (4, 4), 'ear_r': (0, 0)}

BREATHS = ([('in', 0.34, 1.5, -0.9, 0.2), ('hold', 0.06, -0.9), ('in', 0.32, 1.4, -0.5, 0.0), ('in', 0.27, 1.0, -0.9, 0.0), ('hold', 0.12, -0.9)]
           + pants((0.33, 0.31, 0.38, 0.32, 0.36, 0.30, 0.41, 0.34, 0.32, 0.38), 1.65, -0.55)
           + [('hold', 0.42, 0.45), ('in', 0.52, 1.9, -0.8, 0.3)] + pants((0.35, 0.40, 0.37, 0.45, 0.38), 1.5, -0.5)
           + [('hold', 1.98, 0.85), ('hold', 0.16, -1.0), ('in', 0.70, 1.9, -1.0, 1.0), ('in', 1.05, 1.7, -0.9, 0.7), ('in', 0.36, 1.0, 0.1, 0.25),
              ('in', 0.52, 1.35, -0.6, 0.35), ('in', 0.46, 1.2, -0.45, 0.1), ('in', 0.52, 1.15, -0.45, 0.2), ('in', 0.60, 1.15, -0.4, 0.3), ('in', 0.68, 1.0, -0.35, 0.15),
              ('in', 0.74, 0.9, -0.3, 0.1), ('in', 0.80, 0.75, -0.25, 0.1), ('in', 0.86, 0.6, -0.15, 0.05), ('in', 0.60, 0.3, 0.0, 0.0)])


def pant_score(kit=None):
    kit = kit or Low()
    s = Score(LYING)
    key = _poser(s, kit)
    key(0.0, 0, **REST)
    s.key(0.12, 0, jaw=20, tongue_out=0.4, ear_l=(10, 12), ear_r=(7, 9))
    # the chest goes at once; the head is left behind for a moment, and nods after it
    key(0.14, 0, only=TRUNK + ('tail', 'mouth', 'head'), **REST)
    key(0.38, 0, only=TRUNK, **{**CHEST, 'body': (0, -8.3, 0.2)})
    key(0.56, 0, only=TRUNK, **CHEST)
    key(0.36, 0, only=HEAD, **{**CHEST, 'neck': (22, 2, 0), 'neck2': (0, 2, 0), 'head': (-4, 4, 5)})
    key(0.58, 0, only=HEAD, **{**CHEST, 'neck': (36, 2, 0), 'neck2': (14, 2, 0), 'head': (24, 4, 4), 'blink': 0.5})
    key(0.72, 0, only=HEAD, **{**CHEST, 'neck': (31, 2, 0), 'neck2': (9, 2, 0), 'head': (17, 4, 4), 'blink': 0.4})
    # the hind feet slip away, the right hip drops; the thud runs forward and swings the head
    key(0.70, 0, only=tuple(n for n in TRUNK if 'knee' not in n) + ('tail',), **CHEST)
    s.key(0.64, 0, knee_l=CHEST['knee_l'], knee_r=CHEST['knee_r'])
    s.key(0.78, 0, knee_l=HIP['knee_l'], knee_r=HIP['knee_r'])                      # (the knees go with the feet, before the hip drops)
    key(0.98, 0, only=TRUNK, **{**HIP, 'body': (-1.1, -9.65, 0.3), 'hips': (-7, 13, -64)})
    key(1.18, 0, only=TRUNK, **{**HIP, 'body': (-1.0, -9.4, 0.3)})
    key(1.36, 0, only=TRUNK, **HIP)
    key(1.24, 0, only=('tail',), **HIP)
    key(0.94, 0, only=HEAD, **{**CHEST, 'neck': (26, 2, 0), 'neck2': (4, 2, 0), 'head': (8, 6, -2), 'blink': 0.3})
    key(1.12, 0, only=HEAD, **{**HIP, 'neck': (32, 7, 0), 'neck2': (18, 8, 0), 'head': (26, 14, -14)})
    # the head loses: it sinks and is caught, twice, each time lower
    key(1.32, 0, only=HEAD, **{**HIP, 'neck': (22, 5, 0), 'neck2': (10, 7, 0), 'head': (13, 13, -12), 'blink': 0.45})
    key(1.66, 0, only=HEAD, **{**HIP, 'neck': (32, 3, 0), 'neck2': (20, 3, 0), 'head': (25, 6, -6), 'blink': 0.85})
    key(1.84, 0, only=HEAD, **{**HIP, 'neck': (26, 0, 0), 'neck2': (13, 0, 0), 'head': (14, 1, 0), 'blink': 0.5})
    key(2.20, 0, only=HEAD, **{**HIP, 'neck': (34, -4, 0), 'neck2': (23, -5, 0), 'head': (23, -5, 7), 'blink': 0.9})
    key(2.34, 0, only=HEAD, **{**HIP, 'neck': (31, -5, 0), 'neck2': (18, -6, 0), 'head': (16, -8, 10), 'blink': 0.6})
    key(2.36, 0, only=TRUNK, **HIP)
    key(2.68, 0, only=TRUNK, **FLOOR)
    key(2.66, 0, only=HEAD, **FLOOR)
    key(2.76, 0, only=HEAD, **{**FLOOR, 'mouth': (3.2, 3.95, -15.6), 'head': (1, -10, 12), 'blink': 0.85})
    key(2.90, 0, only=HEAD, **{**FLOOR, 'blink': 0.8})
    sunk = {**FLOOR, 'body': (-1.2, -9.55, 0.2), 'blink': 0.92, 'head': (5, -10, 14), 'ear_l': (30, 38)}
    key(4.22, 0, **sunk)
    # it swallows: the mouth shuts, the chin comes up a little, and is put down a little beside where it lay
    key(4.42, 0, only=HEAD, **{**sunk, 'mouth': (3.0, 4.7, -15.4), 'head': (13, -9, 10), 'jaw': 0, 'tongue_out': 0.0, 'blink': 0.96, 'ear_l': (26, 30)})
    key(4.60, 0, only=HEAD, **{**sunk, 'mouth': (3.0, 5.0, -15.3), 'head': (6, -8, 10), 'jaw': 0, 'tongue_out': 0.0, 'blink': 0.9})
    low = {**sunk, 'mouth': (3.7, 3.55, -15.5), 'head': (5, -13, 17), 'jaw': 17, 'tongue_out': 0.9, 'blink': 0.7}
    s.key(4.72, 0, jaw=20, tongue_out=0.5)
    key(4.92, 0, only=HEAD, **low)
    key(6.24, 0, **{**low, 'blink': 0.9})
    # a sound: one ear, the other, the eyes, the mouth shuts; then the head is heaved up; and it holds its breath
    s.key(6.22, 0, ear_r=(14, 24))
    s.key(6.32, 0, ear_r=(0, 2), blink=0.88)
    s.key(6.36, 0, ear_l=(30, 38))
    s.key(6.48, 0, ear_l=(4, 6), blink=0.0, jaw=3, tongue_out=0.0, look=(0.12, 0))
    key(6.46, 0, only=('mouth', 'head') + TRUNK, **{**low, 'blink': 0})
    key(6.80, 0, only=TRUNK, **{**ALERT, 'body': (-1.2, -9.3, -0.1)})
    key(6.76, 0, only=('mouth', 'head'), **{**ALERT, 'neck': (16, -7, 0), 'neck2': (6, -11, 0), 'head': (-4, -28, 4)})
    key(7.02, 0, only=HEAD, **{**ALERT, 'neck': (1, -6, 0), 'head': (0, -36, 0)})
    key(7.24, 0, **ALERT)
    key(7.80, 0, **{**ALERT, 'neck': (6, -6, 0), 'head': (4, -30, 1)})
    key(8.24, 0, **{**ALERT, 'neck': (9, -6, 0), 'neck2': (0, -10, 0), 'head': (7, -29, 3), 'blink': 0.2})
    # it cannot: the mouth bursts open first, the ribs fall in, the head is thrown down
    s.key(8.32, 0, jaw=26, tongue_out=0.5)
    key(8.60, 0, **{**THROWN, 'neck': (36, 0, 0), 'neck2': (18, 2, 0), 'head': (28, 6, -12)})
    key(8.82, 0, **THROWN)
    key(10.10, 0, **{**THROWN, 'blink': 0.6})
    key(11.10, 0, **{**THROWN, 'neck': (26, 1, 0), 'neck2': (12, 3, 0), 'head': (17, 5, -6), 'jaw': 23, 'tongue_out': 0.75, 'blink': 0.5})
    # won back, the front first: a push, a stop, a push; the head last
    flat = {**THROWN, 'neck': O, 'neck2': O}
    key(11.30, 0, only=TRUNK, **THROWN)
    key(11.74, 0, only=TRUNK, **mix(flat, FRONT, 0.58))
    key(11.98, 0, only=TRUNK, **mix(flat, FRONT, 0.55))
    key(12.40, 0, only=TRUNK, **FRONT)
    key(11.80, 0, only=HEAD, **{**FRONT, 'neck': (26, 2, 0), 'neck2': (14, 3, 0), 'head': (19, 4, 2), 'jaw': 20, 'tongue_out': 0.6, 'blink': 0.45})
    key(12.52, 0, only=HEAD, **{**FRONT, 'jaw': 17})
    # it looks out, still panting
    key(13.00, 0.4, **{**LOOK, 'jaw': 13, 'tongue_out': 0.35, 'blink': 0.1})
    # the hip last: the weight goes onto the forepaws, one hind foot comes under it, a rest, then the other pushes
    lean = {**LOOK, 'body': (-0.6, -8.7, -0.5), 'body_r': (-9, 0, -5), 'hips': (-3, 10, -50), 'neck': (18, 5, 0), 'neck2': (6, 6, 0), 'head': (14, 12, 2), 'jaw': 11, 'tongue_out': 0.2, 'blink': 0.35}
    key(13.26, 0, **{**lean, 'tail': LOOK['tail']})
    half = {**mix({**lean, 'neck': O, 'neck2': O}, {**REST, 'neck': O, 'neck2': O}, 0.55), 'body': (-0.4, -6.75, -0.2), 'hips': (-3, 3, -9), 'knee_r': (-0.5, 0.9, -1), 'neck': (14, 5, 0), 'neck2': (5, 5, 0), 'head': (9, 12, 1), 'jaw': 9, 'tongue_out': 0.0, 'blink': 0.3}
    key(13.62, 0, only=TRUNK + HEAD, **half)
    key(13.78, 0, only=TRUNK, **{**half, 'body': (-0.4, -6.95, -0.2), 'hips': (-3, 3, -10)})
    key(14.16, 0, only=TRUNK, **{**REST, 'body': (0, -6.75, 0.3)})
    key(14.40, 0, only=TRUNK, **{**REST, 'body': (0, -7.4, 0.4)})
    key(13.90, 0, only=('tail',), **{**LOOK, 'tail': (14, 9, 0)})
    key(14.22, 0, only=HEAD, **{**REST, 'head': (3, 14, 0), 'jaw': 5, 'blink': 0.0})
    key(14.70, 0, **REST)
    key(15.0, 0, **REST)

    r, c1, f, fr = REST, CHEST, FLOOR, FRONT
    for tag in PAWS[:4]:
        s.key(0.0, 0, **{tag: r[tag]})
    s.key(0.0, 0, fl_r=O, fr_r=O, bl_r=O, br_r=O)
    step(s, 'fl', 0.16, 0.36, r['fl'], c1['fl'], 0.35, 6)
    step(s, 'fr', 0.26, 0.46, r['fr'], c1['fr'], 0.3, 5)
    step(s, 'bl', 0.60, 0.82, r['bl'], (4.4, 0, -4.2), 0.5, 0, O, SIDE['bl_r'])
    step(s, 'br', 0.68, 0.94, r['br'], SIDE['br'], 0.4, 0, O, SIDE['br_r'])
    step(s, 'bl', 1.04, 1.24, (4.4, 0, -4.2), SIDE['bl'], 0.2, 0, SIDE['bl_r'], SIDE['bl_r'])        # (it slides on, over the other one)
    step(s, 'fr', 1.86, 2.10, c1['fr'], f['fr'], 0.5, 8)
    step(s, 'fl', 2.34, 2.54, c1['fl'], f['fl'], 0.5, 8)
    step(s, 'fr', 11.02, 11.26, f['fr'], fr['fr'], 0.9, 14)
    step(s, 'fl', 11.36, 11.58, f['fl'], fr['fl'], 0.9, 14)
    step(s, 'br', 13.20, 13.60, SIDE['br'], r['br'], 1.0, 0, SIDE['br_r'], O)
    step(s, 'bl', 13.78, 14.08, SIDE['bl'], r['bl'], 0.9, 0, SIDE['bl_r'], O)
    step(s, 'fr', 14.14, 14.32, fr['fr'], r['fr'], 0.5, 8)
    step(s, 'fl', 14.36, 14.54, fr['fl'], r['fl'], 0.5, 8)

    lungs = Lungs(BREATHS, LYING)

    def breath(t, c):
        ground = ease(max(0.0, min(1.0, (t - 0.3) / 0.5))) * (1.0 - ease(max(0.0, min(1.0, (t - 11.4) / 0.9))))
        chin = span(t, 2.60, 4.36, 0.06, 0.08) + span(t, 4.86, 6.52, 0.06, 0.08)
        lungs(t, c, ground, chin)

    def small(t, c):
        for t0, k in ((7.30, 0.35), (7.58, 0.55), (7.82, 0.75), (8.02, 1.0)):          # the belly kicks under the held breath
            if t0 < t < t0 + 0.2:
                h = k * math.sin(math.pi * (t - t0) / 0.2)
                c['gut'] = (c['gut'] or 0.0) + 1.6 * h
                bump(c, 'waist', 1.6 * h, 0, 0)
                bump(c, 'body', 0, 0.20 * h, 0)
                bump(c, 'hips', -1.2 * h, 0, 0)
        w = span(t, 7.7, 8.28, 0.4, 0.05)                         # and the neck begins to shake
        bump(c, 'head', 0.9 * w * math.sin(t * 74), 0, 1.0 * w * math.sin(t * 61 + 1))
        flick(t, c, 'ear_r', 3.55, -6, 20, 0.32)
        flick(t, c, 'ear_r', 5.62, -6, 22, 0.3)
        k = span(t, 7.42, 7.86, 0.09, 0.14)                       # one ear searches alone
        bump(c, 'ear_r', 6 * k, 34 * k)
        flick(t, c, 'ear_r', 10.05, 8, 18, 0.3)
        flick(t, c, 'ear_l', 12.72, 10, 22, 0.3)
        tip(t, c, 5.10, 16, 0.8, (0, 0, 0, 0.3, 0.8, 1.0))
        tip(t, c, 6.70, 7, 1.7, (0, 0, 0, 0.4, 0.8, 1.0))
        k = span(t, 8.55, 9.3, 0.18, 0.5)                         # (thrown down, the shock runs out at the tail)
        bump(c, 'tail', -3.0 * k, 1.6 * k, 0)
        blink(t, c, 13.05, 0.24)
        k = span(t, 2.64, 3.02, 0.05, 0.25)                       # the toes spread when the chin lands on them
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
RISE = {**BRAKED, 'body': (-1.0, -0.9, 0.6), 'body_r': (0, 0, -4), 'waist': (3, 0, 0), 'chest': (0, 0, 0), 'hips': (-7, 0, 3), 'neck': (14, 5, 0), 'neck2': (2, 4, 0),
        'head': (14, 10, 5), 'jaw': 15, 'tongue_out': 0.5, 'blink': 0.35, 'ear_l': (10, 14), 'ear_r': (2, 4), 'tail': (4, 2, 10)}

LEFT_HIP = {'hips': (-17, 0, 5), 'hock_l': 30.0, 'knee_l': (0.3, 0, -1)}          # it hangs on one hind leg, then on the other
RIGHT_HIP = {'hips': (-15, 0, -5), 'hock_r': 30.0, 'knee_r': (-0.3, 0, -1)}
SPENT = {**HANG, **RIGHT_HIP, 'body': (-1.0, -2.3, 0.9), 'body_r': (0, 0, -5), 'waist': (9, 0, 0), 'chest': (4, -2, 0), 'neck': (42, -4, 0), 'neck2': (14, -5, 0),
         'head': (22, -10, 4), 'jaw': 24, 'tongue_out': 0.9, 'blink': 0.25, 'ear_l': (12, 18), 'ear_r': (6, 14)}

BREATHS_UP = ([('in', 0.42, 1.6, -0.4, 0.3)] + pants((0.33, 0.34, 0.40, 0.32, 0.36), 1.6, -0.6, 0.02)
              + [('in', 0.72, 1.8, -1.0, 0.7), ('in', 0.86, 1.8, -1.2, 0.9), ('hold', 0.10, -1.2), ('in', 0.36, 1.6, -0.9, 0.15)]
              + pants((0.33, 0.36, 0.34, 0.40, 0.38, 0.44), 1.65, -0.6, 0.06)
              + [('hold', 0.36, 0.3), ('in', 0.56, 1.5, -0.5, 0.3), ('in', 0.50, 1.1, -0.45, 0.1), ('in', 0.95, 1.3, -0.5, 0.35), ('in', 0.62, 0.85, -0.3, 0.1),
                 ('in', 0.70, 0.7, -0.1, 0.05)])


def pant_stand_score(kit=None):
    kit = kit or Low()
    s = Score(UP)
    key = _poser(s, kit)
    key(0.0, 0, **STANDING)
    s.key(0.12, 0, jaw=18, tongue_out=0.4)
    # two paws stamp, the body stops, the head goes on
    key(0.20, 0, only=TRUNK + ('mouth', 'head', 'tail'), **mix(STANDING, BRAKED, 0.35))
    key(0.46, 0, only=TRUNK, **{**BRAKED, 'body': (0, -2.2, 1.3)})
    key(0.58, 0, only=HEAD, **{**BRAKED, 'neck': (38, 0, 0), 'neck2': (13, 0, 0), 'head': (28, 0, 6)})
    key(0.76, 0, only=TRUNK, **BRAKED)
    key(0.88, 0, only=HEAD + ('tail',), **BRAKED)
    # it hangs, now on one leg, now on the other
    key(1.50, 0.7, **{**HANG, **LEFT_HIP, 'body': (0.5, -2.2, 0.8), 'body_r': (-1, 0, 3), 'tail': (-2, -1, 0)})
    key(2.25, 0.7, **{**HANG, **RIGHT_HIP, 'body': (-0.7, -2.3, 0.8), 'body_r': (-1, 0, -4), 'head': (33, 4, 12), 'blink': 0.7, 'ear_l': (18, 34), 'tail': (2, 1, 0)})
    key(2.90, 0.7, **{**HANG, 'body': (-0.2, -2.3, 0.8), 'head': (34, 2, 8), 'blink': 0.8})
    key(3.42, 0.5, **{**HANG, **LEFT_HIP, 'body': (0.6, -2.5, 0.7), 'body_r': (0, 0, 4), 'head': (36, 0, 10), 'blink': 0.92})
    # empty: the left foreleg gives way, and it stays down there for a breath; the jolt opens its eyes
    key(3.74, 0, only=TRUNK, **{**KNEE, 'hips': (-19, 0, -9), 'body': (1.4, -4.1, 0.0)})
    key(3.82, 0, only=HEAD, **KNEE)
    key(4.06, 0, only=TRUNK, **{**KNEE, 'hips': (-19, 0, -9), 'body': (1.5, -4.45, -0.1)})
    key(4.06, 0, only=HEAD, **{**KNEE, 'neck': (36, -4, 4), 'neck2': (12, -4, 4), 'blink': 0.35})
    # it pushes: half way, slips back, and the rest; the head comes last, and no higher than before
    up1 = mix({**KNEE, 'neck': O, 'neck2': O}, {**SPENT, 'neck': O, 'neck2': O}, 0.55)
    key(4.42, 0, only=TRUNK, **{**up1, 'body': (0.4, -3.1, 0.4)})
    key(4.60, 0, only=TRUNK, **{**up1, 'body': (0.5, -3.45, 0.4)})
    key(5.02, 0, only=TRUNK, **SPENT)
    key(4.56, 0, only=HEAD, **{**KNEE, 'neck': (40, -4, 2), 'neck2': (16, -4, 2), 'head': (30, -8, 12), 'jaw': 24, 'tongue_out': 0.9, 'blink': 0.1})
    key(5.18, 0, only=HEAD, **{**SPENT, 'neck': (36, -5, 0), 'neck2': (6, -7, 0), 'head': (11, -14, 3)})
    # it wants to look up; the head sinks again, twice, each time a little less
    key(5.66, 0, only=HEAD, **{**SPENT, 'neck': (44, -3, 0), 'neck2': (18, -3, 0), 'head': (29, -6, 7), 'blink': 0.6})
    key(5.95, 0, **{**SPENT, 'body': (-0.8, -2.1, 0.8), 'neck': (32, -4, 0), 'neck2': (8, -5, 0), 'head': (14, -9, 3), 'blink': 0.3})
    key(6.35, 0, **{**SPENT, 'body': (-0.4, -2.0, 0.8), 'neck': (36, -2, 0), 'neck2': (14, -2, 0), 'head': (22, -4, 4), 'tongue_out': 0.7, 'blink': 0.5})
    # a swallow
    gulp = {**SPENT, 'body': (-0.4, -1.9, 0.7), 'neck': (32, -2, 0), 'neck2': (18, -2, 0), 'head': (24, -4, 2), 'jaw': 0, 'tongue_out': 0.0, 'blink': 0.92}
    key(6.62, 0, only=HEAD, **gulp)
    key(6.80, 0, only=HEAD, **{**gulp, 'head': (17, -3, 1)})
    key(6.90, 0, only=TRUNK, **{**mix({**SPENT, 'neck': O, 'neck2': O}, {**RISE, 'neck': O, 'neck2': O}, 0.55), 'body': (-1.0, -1.5, 0.7)})
    # the forepaws come home, each when the weight has left it
    key(7.04, 0, only=HEAD, **{**RISE, 'neck': (22, 2, 0), 'neck2': (8, 2, 0), 'head': (17, 4, 4), 'jaw': 17, 'tongue_out': 0.4})
    key(7.12, 0, only=TRUNK, **{**RISE, 'body': (-1.2, -1.2, 0.5), 'body_r': (0, 0, -5)})
    key(7.52, 0, only=TRUNK, **{**RISE, 'body': (0.8, -1.0, 0.3), 'body_r': (0, 0, 3), 'hips': (-7, 0, -2)})
    key(7.62, 0, only=HEAD + ('tail',), **RISE)
    # one long breath
    calm = mix({**RISE, 'neck': O, 'neck2': O}, {**STANDING, 'neck': O, 'neck2': O}, 0.6)
    key(8.00, 0, only=TRUNK, **{**calm, 'body': (0.1, -0.5, 0.2), 'body_r': O, 'hips': (-4, 0, 0)})
    key(8.05, 0, only=HEAD, **{**STANDING, 'neck': (4, 3, 0), 'head': (4, 7, 1), 'jaw': 12, 'tongue_out': 0.2, 'blink': 0.1, 'ear_l': (10, 14), 'ear_r': (0, 0)})
    key(8.42, 0, only=TRUNK, **{**calm, 'body': (-0.6, -0.8, 0.2), 'body_r': (0, 0, -2), 'hips': (-3, 0, 3)})
    key(8.45, 0, only=HEAD, **{**STANDING, 'neck': (10, 2, 0), 'neck2': (3, 2, 0), 'head': (10, 4, 0), 'jaw': 10, 'blink': 0.6, 'ear_l': (8, 10), 'ear_r': (2, 2)})
    key(8.74, 0, only=TRUNK, **{**STANDING, 'body': (0.5, -0.5, 0.1), 'body_r': (0, 0, 1.5), 'hips': (-1, 0, -2)})
    key(8.86, 0, only=HEAD, **{**STANDING, 'neck': (3, -2, 0), 'head': (3, -5, 0), 'jaw': 4, 'blink': 0.0, 'ear_l': (2, 2)})
    key(9.24, 0, **STANDING)
    key(UP, 0, **STANDING)

    for tag in PAWS[:4]:
        s.key(0.0, 0, **{tag: O})
    s.key(0.0, 0, fl_r=O, fr_r=O, bl_r=O, br_r=O)
    step(s, 'fl', 0.06, 0.24, O, LEGS['fl'], 1.2, 12)
    step(s, 'fr', 0.28, 0.46, O, LEGS['fr'], 1.0, 12)
    step(s, 'bl', 0.52, 0.72, O, LEGS['bl'], 0.9)
    step(s, 'br', 0.80, 0.96, O, LEGS['br'], 0.5)
    step(s, 'fl', 5.04, 5.22, LEGS['fl'], LEFT_WIDE, 0.8, 16)
    step(s, 'fl', 7.10, 7.36, LEFT_WIDE, O, 1.4, 18)
    step(s, 'fr', 7.52, 7.74, LEGS['fr'], O, 1.1, 18)
    step(s, 'bl', 8.42, 8.62, LEGS['bl'], O, 1.0)
    step(s, 'br', 8.74, 8.92, LEGS['br'], O, 0.7)

    lungs = Lungs(BREATHS_UP, UP)

    def small(t, c):
        lungs(t, c)
        k = 0.6 * span(t, 3.18, 3.56, 0.2, 0.06) + span(t, 4.10, 5.05, 0.12, 0.3)      # the leg shakes before it gives, and as it pushes
        bump(c, 'body', 0.10 * k * math.sin(t * 70), 0.08 * k * math.sin(t * 83), 0)
        k = span(t, 3.86, 5.0, 0.22, 0.7)                         # the jolt runs out at the tail
        bump(c, 'tail', 6.0 * k, 2.0 * k, 2.0 * k)
        flick(t, c, 'ear_r', 1.95, -4, 18, 0.32)
        flick(t, c, 'ear_r', 6.02, 4, 20, 0.3)
        flick(t, c, 'ear_l', 7.75, 10, 22, 0.3)
        tip(t, c, 2.7, 10, 0.9, (0, 0, 0.2, 0.5, 0.9, 1.0))
        tip(t, c, 8.0, 16, 0.8, (0, 0, 0.2, 0.5, 0.9, 1.0))
        blink(t, c, 5.32, 0.2)
        blink(t, c, 9.0, 0.22)
    s.add(small)
    return s


def clips(rest=None, idle=None, kit=None):
    """Both clips; rest, idle: the first poses of those clips, {bone: {rotation, position}}, which these leave and meet again."""
    kit = kit or Low()
    return {'pant': pant_score(kit).bake(kit, 'pant', start=rest, end=rest, join=0.12, tail_join=1.0),
            'pant_stand': pant_stand_score(kit).bake(kit, 'pant_stand', start=idle, end=idle, join=0.12, tail_join=0.5)}
