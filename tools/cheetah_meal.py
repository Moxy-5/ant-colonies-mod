"""The cheetah's meal: eat_down, eat (a 24 s loop), eat_up (2026-12-22; docs/plans/hunt-animations.md, docs/plans/cheetah.md
"The meal"). It lies behind the rump of the impala's body (tools/cheetah_table.py has the place) and tells one story a loop:

    too tired to hold itself up, too small to lie down. It shears with one cheek, the piece will not come, it hauls, the piece
    gives and the head flies; too big a mouthful, and in the middle of it a noise behind: dead still, mouth full; it gulps, goes
    down on the other elbow and eats fast till its strength runs out with its cheek on the meat; one ear hears something, and
    it pushes itself up for one long look over the plain, decides to stay, and chews.

The four paws keep their marks through the loop: the body pours over them, one elbow carrying at a time.
The numbers are this file's own; change them here, then run  python tools/cheetah_anims.py game  and
python tools/cheetah_impala_duet.py game  (docs/plans/cheetah.md).
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from cheetah_low import LIE, STAND, Low, mix  # noqa: E402
from cheetah_score import Score, bump, span  # noqa: E402
from motion_kit import ease  # noqa: E402

LENGTH = 24.0
BITES = [1.55, 2.85, 5.55, 12.9, 14.5]      # when a mouthful comes off the body in the loop (s): for the game's bites

# --- the poses ----------------------------------------------------------------------------------------------------------
# the four marks the paws keep; roll + : the left shoulder is the low one, the left elbow carries
GROUND = {**{k: v for k, v in LIE.items() if k not in ('neck', 'neck2')},
          'bl': (1.7, 0, -5.9), 'br': (-1.7, 0, -5.0), 'knee_l': (1.0, 0.2, -1), 'knee_r': (-1.0, 0.2, -1),
          'fl': (2.0, 0, -8.6), 'fr': (-1.4, 0, -6.4), 'fl_r': (0, -6, 0), 'fr_r': (0, 8, 0), 'waist': (-2, 0, 0)}
CHEW = {**GROUND, 'body': (0.2, -7.7, -1.8), 'body_r': (-13, 2, 4), 'chest': (-3, 4, 3), 'hips': (11, 0, -3),
        'elbow_l': (0.5, -0.5, 1), 'elbow_r': (-0.7, -0.2, 1), 'mouth': (-2.4, 10.7, -13.7), 'head': (27, 18, 25), 'jaw': 3,
        'ear_l': (6, 4), 'ear_r': (0, 0), 'look': (0.1, 0.1), 'tail': (18, 10, 0)}
SHEAR = {**GROUND, 'body': (0.6, -8.3, -2.4), 'body_r': (-7, 2, 8), 'chest': (0, 4, 7), 'hips': (6, 0, -8),
         'elbow_l': (0.15, -1, 0.6), 'elbow_r': (-1, 0.3, 0.8), 'mouth': (-2.8, 8.2, -14.8), 'head': (42, 20, 46), 'jaw': 5,
         'blink': 0.25, 'ear_l': (14, 10), 'ear_r': (18, 14), 'tail': (10, 13, 0)}
HAUL = {**GROUND, 'body': (0.17, -6.75, -0.1), 'body_r': (-13, 0, 0), 'chest': (9, 3, 4), 'hips': (6, 0, 0),
        'elbow_l': (0.9, 0.5, 1), 'elbow_r': (-0.9, 0.5, 1), 'mouth': (-2.6, 8.6, -14.3), 'head': (24, 14, 40), 'jaw': 5,
        'blink': 0.45, 'ear_l': (25, 20), 'ear_r': (25, 20), 'tail': (10, 3, 14), 'claws': 1.0, 'brow': 0.08}
GIVES = {**GROUND, 'body': (0.4, -7.05, 1.0), 'body_r': (-15, 2, 2), 'chest': (-7, 0, 2), 'hips': (9, 0, 0), 'knee_l': (1.0, -0.4, -1), 'knee_r': (-1.0, -0.4, -1),
         'elbow_l': (0.8, 0.2, 1), 'elbow_r': (-0.8, 0.2, 1), 'mouth': (-1.2, 14.8, -11.0), 'head': (-10, -6, 18), 'jaw': 9,
         'ear_l': (10, 16), 'ear_r': (16, 20), 'tail': (6, 3, 10), 'claws': 0.6}
FULL = {**CHEW, 'mouth': (-1.5, 11.6, -13.2), 'head': (20, 10, -22), 'jaw': 7, 'blink': 0.2, 'ear_l': (12, 14), 'ear_r': (6, 6)}
BACK = {**GROUND, 'body': (-0.9, -8.1, -1.8), 'body_r': (-10, -6, -8), 'chest': (-5, -14, -5), 'hips': (8, 4, 8),
        'elbow_r': (-0.15, -1, 0.6), 'elbow_l': (0.8, 0, 1), 'mouth': (5.77, 11.69, -6.75), 'head': (-2, -116, 0),
        'jaw': 1.5, 'ear_l': (0, 0), 'ear_r': (0, 0), 'look': (0.12, 0), 'tail': (18, 10, 0)}
TOSS = {**CHEW, 'body': (0, -7.2, -0.8), 'body_r': (-15, 2, 0), 'mouth': (-0.9, 15.6, -12.0), 'head': (-38, 6, 10), 'jaw': 28,
        'tongue': 6, 'blink': 0.7, 'ear_l': (22, 18), 'ear_r': (22, 18), 'look': (0, 0)}
CHEEK = {**GROUND, 'body': (-0.6, -8.7, -1.2), 'body_r': (-5, 0, -6), 'chest': (-1, -2, -6), 'hips': (4, 0, 9),
         'elbow_r': (-0.15, -1, 0.6), 'elbow_l': (1, 0, 0.8), 'mouth': (-1.0, 7.5, -13.4), 'head': (18, 12, -50), 'jaw': 0.5,
         'blink': 0.3, 'ear_l': (24, 20), 'ear_r': (10, 6), 'tail': (20, 12, 0)}
# the second pull: a wrench to the side, low, with the shoulder
WRENCH = {**CHEEK, 'body': (0.1, -7.9, -0.3), 'body_r': (-9, -3, -9), 'chest': (3, -5, -7), 'elbow_r': (-0.5, -0.4, 0.8), 'mouth': (-0.7, 8.0, -13.1),
          'head': (14, 2, -42), 'jaw': 0, 'blink': 0.7, 'ear_l': (28, 24), 'ear_r': (26, 22), 'brow': 0.08, 'claws': 0.8, 'tail': (13, 8, 6)}
# and a new grip: nose straight down into it, on both elbows
GRIP = {**GROUND, 'body': (0.0, -8.4, -2.2), 'body_r': (-6, 2, 0), 'chest': (0, 3, 0), 'hips': (5, 0, 2), 'elbow_l': (0.5, -0.5, 1),
        'elbow_r': (-0.5, -0.5, 1), 'mouth': (-2.7, 9.0, -14.3), 'head': (50, 14, 8), 'jaw': 0.5, 'blink': 0.35, 'ear_l': (18, 14),
        'ear_r': (12, 8), 'tail': (19, 11, 0)}
HEARD = {**FULL, 'body': (0.0, -8.6, -2.1), 'body_r': (-11, 1, 0), 'mouth': (-1.4, 10.7, -13.4), 'head': (14, 6, -12), 'blink': 0.0,
         'ear_l': (24, 40), 'ear_r': (24, 40), 'jaw': 2}
# the long look: up on its left arm, its right paw on what is its own, eyes on the plain
TALL = {**GROUND, 'body': (0, -4.9, -3.3), 'body_r': (-15, 0, -3), 'chest': (-7, -2, -3), 'hips': (13, 0, 0), 'waist': (-1, 0, 0),
        'elbow_l': (0.6, -0.1, 1), 'elbow_r': (-0.65, -0.75, 0.4), 'mouth': (-1.6, 18.0, -15.0), 'head': (-2, 14, 0), 'jaw': 1, 'tail': (16, 9, 0)}
LEFTWARD = {**TALL, 'chest': (-6, -10, -3), 'mouth': (4.9, 17.0, -14.0), 'head': (-2, -72, 0), 'look': (0.12, 0)}

WEIGHT_FIRST = -0.8           # a key's lag: the weight has gone there before the head does


# --- the small movements ------------------------------------------------------------------------------------------------
def cuts(t, c, times, open_to=17.0, jerk=0.5, side=1.0):
    """The cheek teeth: at each time the jaw snaps shut and the head gives a short jerk back; the shoulder answers after it."""
    for i, (t0, wide) in enumerate(times):
        u = t - t0
        if -0.24 < u < 0.0:
            c['jaw'] += open_to * wide * math.sin(math.pi * min(1.0, (u + 0.24) / 0.19) * 0.5) * (1.0 if u < -0.05 else -u / 0.05)
            bump(c, 'mouth', 0, 0.16 * wide * math.sin(math.pi * (u + 0.24) / 0.24), 0)
        if -0.03 < u < 0.22:
            k = jerk * wide * _hit((u + 0.03) / 0.25)
            bump(c, 'mouth', 0.25 * side * k, 0.35 * k, 0.9 * k)
            bump(c, 'head', -4.0 * k, 0, 7.0 * side * k)
        if 0.03 < u < 0.34:
            k = jerk * wide * _hit((u - 0.03) / 0.31)
            bump(c, 'body', 0, 0.12 * k, 0.45 * k)
            bump(c, 'chest', -1.6 * k, 0, 1.6 * side * k)
        if wide > 1.05 and 0.06 < u < 0.7:
            k = wide * _hit((u - 0.06) / 0.64)
            bump(c, 'body', 0.18 * side * k, 0.22 * k, 0.4 * k)
            bump(c, 'body_r', -1.0 * k, 0, 1.6 * side * k)
            bump(c, 'tail', 3.2 * side * k, -1.2 * side * k, 0)


def _hit(u):
    """0 to 1 fast (the first quarter), back slowly."""
    return ease(u / 0.25) if u < 0.25 else 1.0 - ease((u - 0.25) / 0.75) if u < 1 else 0.0


def chews(t, c, a, times, open_to=11.0, side=1.0):
    """Slower, rounder: the jaw drops, the head rocks a little toward the side it chews on."""
    for t0, wide in times:
        u = (t - t0) / a
        if 0 < u < 1:
            k = wide * (math.sin(math.pi * min(1, u / 0.62)) if u < 0.62 else 0.0)
            c['jaw'] += open_to * k
            r = wide * math.sin(math.pi * u) ** 2
            bump(c, 'head', -3.0 * r, 0, 3.4 * side * r)
            bump(c, 'mouth', -0.22 * side * r, 0.22 * r, 0.12 * r)


def run(t0, gap, wides, drift=0.0):
    """Moments for cuts or chews: from t0, a gap apart (drift: each gap that much longer), each this wide."""
    out, t, g = [], t0, gap
    for w in wides:
        out.append((t, w))
        t += g
        g += drift
    return out


def flick(t, c, name, t0, back, out, long=0.34):
    u = (t - t0) / long
    if 0 < u < 1:
        k = _hit(u)
        bump(c, name, back * k, out * k)


def tip(t, c, t0, up, long=0.7, pieces=(0, 0, 0, 0.35, 0.8, 1.0)):
    """The tail's tip lifts and falls, each piece a little after the one before."""
    v = list(c['tail_up'])
    for i, p in enumerate(pieces):
        u = (t - t0 - 0.05 * i) / long
        if 0 < u < 1:
            v[i] += up * p * _hit(u)
    c['tail_up'] = tuple(v)


def blink(t, c, t0, long=0.22, to=1.0):
    u = (t - t0) / long
    if 0 < u < 1:
        c['blink'] = max(c['blink'], to * math.sin(math.pi * u))


class Breath:
    """Breathing on its own count: rate (breaths a second) and depth between keys [(t, rate, depth, held)], whole breaths a loop."""

    def __init__(self, keys, length, loop=True, steps=120):
        self.keys, self.length = keys, length
        n = round(length * steps)
        self.dt, ph = length / n, [0.0]
        for k in range(n):
            ph.append(ph[-1] + self._at((k + 0.5) * self.dt)[0] * self.dt)
        whole = max(1, round(ph[-1])) if loop else ph[-1]
        self.phase = [p * whole / ph[-1] for p in ph]

    def _at(self, t):
        ks = self.keys
        for (a, r0, d0, h0), (b, r1, d1, h1) in zip(ks, ks[1:]):
            if a <= t <= b:
                k = ease((t - a) / (b - a)) if b > a else 1.0
                return r0 + (r1 - r0) * k, d0 + (d1 - d0) * k, h0 + (h1 - h0) * k
        return ks[-1][1:] if t > ks[-1][0] else ks[0][1:]

    def __call__(self, t, c):
        t = max(0.0, min(self.length, t))
        ph = self.phase[min(len(self.phase) - 1, round(t / self.dt))]
        _, deep, held = self._at(t)
        u = ph % 1.0                                             # in quicker than out
        v = -math.cos(math.pi * u / 0.42) if u < 0.42 else math.cos(math.pi * (u - 0.42) / 0.58)
        k = held + deep * v
        c['breath'] += k
        bump(c, 'body', 0, 0.17 * k, 0)
        bump(c, 'chest', -1.0 * k, 0, 0)


# --- the loop -----------------------------------------------------------------------------------------------------------
PAWS = ('fl', 'fr', 'bl', 'br', 'fl_r', 'fr_r')


def _poser(s, kit):
    def key(t, lag=1.0, **c):
        """A pose at t: its mouth where the neck really reaches, its paws left to their own lines."""
        if 'mouth' in c and 'body' in c:
            c['mouth'] = kit.mouth_of(**c)
        s.key(t, lag, **{k: v for k, v in c.items() if k not in PAWS})
    return key


def step(s, tag, t0, t1, a, b, lift=1.6, turn=20, ra=(0, 0, 0), rb=(0, 0, 0)):
    """One paw's step from a to b between t0 and t1."""
    m, half = (t0 + t1) / 2, [(x + y) / 2 for x, y in zip(a, b)]
    s.key(t0, 0, **{tag: a, tag + '_r': ra})
    s.key(m, 0, **{tag: (half[0], max(a[1], b[1]) + lift, half[2]), tag + '_r': (turn, (ra[1] + rb[1]) / 2, 0)})
    s.key(t1, 0, **{tag: b, tag + '_r': rb})


def eat_score(kit=None):
    kit = kit or Low()
    s = Score(LENGTH, loop=True)
    key = _poser(s, kit)

    key(0.0, **CHEW)
    # down on the left elbow, right cheek on the meat; the left ear eats nothing: it stays with the open ground
    key(0.30, **mix(CHEW, SHEAR, 0.12))
    key(0.95, lag=WEIGHT_FIRST, **SHEAR)
    key(2.85, **{**SHEAR, 'body': (0.6, -8.4, -2.6), 'mouth': (-2.9, 7.9, -14.95), 'head': (45, 21, 49)})
    # the teeth slip: a little way back, shut on nothing, and on again
    slip = {**SHEAR, 'mouth': (-2.4, 9.3, -13.2), 'head': (30, 16, 38), 'jaw': 0, 'blink': 0.6}
    key(3.00, lag=0.3, **slip)
    key(3.22, lag=0.3, **slip)
    key(3.50, lag=WEIGHT_FIRST * 0.4, **{**SHEAR, 'jaw': 5, 'blink': 0.5, 'ear_l': (22, 18), 'ear_r': (24, 18), 'claws': 0.7})
    # it will not come: one haul too weak, a sag, then all its weight
    key(3.95, lag=WEIGHT_FIRST, **{**mix(SHEAR, HAUL, 0.55), 'mouth': HAUL['mouth']})
    key(4.18, lag=WEIGHT_FIRST, **{**mix(SHEAR, HAUL, 0.60), 'mouth': HAUL['mouth']})
    key(4.52, lag=WEIGHT_FIRST, **{**mix(SHEAR, HAUL, 0.28), 'mouth': (-2.7, 8.4, -14.6)})
    key(5.15, lag=WEIGHT_FIRST, **HAUL)
    key(5.60, lag=0.0, **{**HAUL, 'body': (0.17, -6.65, 0.1), 'body_r': (-14, 0, 0), 'blink': 0.7, 'mouth': (-2.6, 8.75, -14.05)})
    # it gives
    # (the body goes first, back onto its haunches; the head after it, then the tail)
    key(5.76, lag=0.0, **{k: v for k, v in GIVES.items() if k not in ('mouth', 'head', 'jaw', 'ear_l', 'ear_r', 'tail', 'claws')})
    s.key(5.70, 0, mouth=(-2.3, 9.6, -13.2), head=(16, 8, 36), jaw=5)
    s.key(5.92, 0, mouth=kit.mouth_of(**GIVES), head=GIVES['head'], jaw=9)
    s.key(5.82, 0, ear_l=GIVES['ear_l'], ear_r=GIVES['ear_r'], blink=0.0)
    s.key(6.05, 0, tail=GIVES['tail'], claws=0.6)
    after = {**GIVES, 'body': (0.3, -7.2, 0.2), 'mouth': (-1.3, 14.0, -11.7), 'head': (-1, 0, 4), 'claws': 0.2}
    key(6.30, 0.5, **after)
    # too big for its mouth
    key(6.80, **FULL)
    key(7.50, **{**FULL, 'mouth': (-1.4, 11.9, -13.1), 'head': (16, 8, -18)})
    # a noise behind: ears, jaw, body, and only then the eyes and the head; mouth full, dead still
    key(7.70, lag=0.3, **HEARD)
    key(7.95, lag=0.0, **{**HEARD, 'look': (0.18, 0)})
    key(8.38, lag=WEIGHT_FIRST * 0.5, **{**BACK, 'head': (-3, -121, 0)})
    key(8.56, lag=0.0, **BACK)
    key(9.75, lag=0.0, **BACK)
    key(9.95, **{**mix(BACK, CHEW, 0.55), 'jaw': 4})
    # nothing. Back, toss it down the throat, twice, and gulp
    key(10.15, **{**CHEW, 'mouth': (-1.6, 11.6, -13.2), 'head': (18, 8, 6), 'jaw': 5, 'blink': 0.3})
    key(10.43, lag=0.6, **TOSS)
    key(10.67, lag=0.6, **{**CHEW, 'mouth': (-1.2, 12.0, -12.9), 'head': (10, 6, 4), 'jaw': 6})
    key(10.88, lag=0.6, **{**mix(CHEW, TOSS, 0.62), 'jaw': 17})
    key(11.16, lag=0.6, **{**CHEW, 'mouth': (-1.3, 10.3, -12.9), 'head': (32, 5, 2), 'jaw': 0, 'blink': 0.9, 'ear_l': (16, 12), 'ear_r': (16, 12)})
    key(11.42, **{**CHEW, 'mouth': (-1.3, 10.1, -13.1), 'head': (20, 8, -6), 'jaw': 2, 'blink': 0.0})
    # down on the other elbow: the elbow, then the chest, the cheek last. It gnaws; it wrenches at it; it takes a new grip
    key(11.85, 0.4, **{**mix(CHEW, CHEEK, 0.42), 'elbow_r': (-0.2, -1, 0.7), 'head': (18, 9, -16), 'jaw': 2})
    key(12.28, 0.5, **{**CHEEK, 'body': (-0.6, -8.7, -1.2)})
    key(13.38, 0, **{**CHEEK, 'mouth': (-1.1, 7.3, -13.5), 'head': (21, 13, -53)})
    key(13.86, WEIGHT_FIRST, **WRENCH)
    key(14.06, WEIGHT_FIRST, **{**mix(WRENCH, CHEEK, 0.6), 'mouth': WRENCH['mouth'], 'head': (17, 6, -46)})
    key(14.42, WEIGHT_FIRST, **{**WRENCH, 'body': (0.6, -7.5, 0.5), 'body_r': (-12, -6, -11), 'head': (8, -6, -46), 'blink': 0.85})
    # (the grip slips off, shut on nothing: a beat over the meat, the chest rolls level, and the nose goes down after it)
    off = {**mix(WRENCH, GRIP, 0.3), 'mouth': (-0.6, 11.2, -12.4), 'head': (16, 0, -22), 'jaw': 7, 'blink': 0.0, 'claws': 0}
    key(14.72, 0.3, **off)
    key(14.88, 0.0, **{**off, 'mouth': (-0.8, 11.3, -12.5), 'head': (19, 3, -16), 'jaw': 3})
    s.key(15.10, 0, **{n: GRIP[n] for n in ('body', 'body_r', 'chest', 'hips', 'elbow_l', 'elbow_r')})
    s.key(15.26, 0, **{n: GRIP[n] for n in ('head', 'jaw', 'blink', 'ear_l', 'ear_r', 'tail')}, mouth=kit.mouth_of(**GRIP))
    key(16.02, 0, **{**GRIP, 'mouth': (-2.7, 8.8, -14.3), 'blink': 0.55})
    # and its strength runs out, with its cheek on the meat
    spent = {**CHEEK, 'body': (-0.6, -8.35, -1.2), 'mouth': (-1.0, 7.5, -13.3), 'blink': 0.85, 'ear_l': (26, 22), 'ear_r': (2, 2), 'jaw': 0.5}
    key(16.45, 1.0, **spent)
    key(17.05, 0, **{**spent, 'blink': 0.93})
    # the one ear hears it, the eye opens, and it pushes itself up: chest first, head last
    awake = {**spent, 'blink': 0.0, 'look': (0.18, 0.1)}
    key(17.22, lag=0.0, blink=0.93)
    key(17.34, lag=0.0, **awake)
    key(17.52, lag=0.0, **{**awake, 'body': (-0.4, -9.0, -1.5)})                      # (it dips, to push)
    key(18.10, lag=WEIGHT_FIRST * 0.8, **{**TALL, 'body': (0, -4.7, -3.5), 'body_r': (-15.5, 0, 0), 'chest': (-7, -2, 0), 'head': (-6, 18, 0)})
    key(18.52, lag=0.2, **TALL)
    key(19.45, lag=0.0, **TALL)
    key(19.90, 2.2, **{k: v for k, v in LEFTWARD.items() if k not in ('head', 'mouth', 'look')})
    key(19.90, 1.0, head=LEFTWARD['head'], look=LEFTWARD['look'], mouth=kit.mouth_of(**LEFTWARD))
    key(20.55, lag=0.0, **{**LEFTWARD, 'head': (-1, -70, 0)})
    key(21.40, lag=0.0, **{**LEFTWARD, 'head': (0, -52, 0), 'mouth': (3.9, 17.0, -14.2), 'chest': (-6, -7, -3)})
    # it stays: first the paw comes off the meat and carries, then the chest comes down on both, the eyes leave last
    half = {**mix(TALL, CHEW, 0.38), 'body': (0.0, -5.3, -3.0), 'mouth': (0.6, 15.6, -13.8), 'head': (5, -18, 5), 'look': (0.16, 0.1), 'jaw': 2, 'elbow_r': (-0.6, -0.2, 1)}
    key(21.95, **half)
    key(22.68, lag=0.0, **{**half, 'body': (0.1, -5.45, -2.9), 'head': (7, -14, 6)})
    key(23.28, 0.3, **{**CHEW, 'body': (0.2, -8.1, -1.9), 'look': (0.1, 0.1), 'ear_l': (20, 16), 'ear_r': (14, 10)})
    key(23.52, 0, **{**CHEW, 'ear_l': (20, 16), 'ear_r': (10, 8)})

    paws(s)
    for sh in (cuts_right, cuts_left, mouthfuls, small):
        s.add(sh)
    s.add(Breath([(0, 2.1, 0.55, 0), (3.4, 2.0, 0.5, 0), (3.8, 0.7, 0.2, 0.5), (5.55, 0.7, 0.2, 0.7), (5.8, 1.2, 1.0, 0), (7.6, 2.0, 0.6, 0),
                  (7.75, 0.4, 0.08, 0.7), (9.6, 0.4, 0.08, 0.6), (10.1, 1.3, 1.0, 0), (12.2, 2.1, 0.55, 0), (13.4, 1.9, 0.5, 0), (13.7, 0.7, 0.2, 0.6),
                  (14.45, 0.8, 0.3, 0.6), (14.8, 1.5, 1.0, 0), (15.3, 1.9, 0.6, 0), (16.1, 1.5, 0.9, 0), (16.4, 1.1, 1.7, 0), (17.1, 1.1, 1.7, 0), (17.5, 0.5, 0.2, 0.6),
                  (19.2, 0.5, 0.15, 0.5), (19.6, 2.3, 0.32, 0.25), (21.5, 2.3, 0.32, 0.2), (22.5, 1.0, 1.2, 0), (23.3, 1.9, 0.7, 0), (24, 2.1, 0.55, 0)], LENGTH))
    return s


def paws(s):
    """Where each paw stands, and its few steps: every one is a lift, a way and a putting down, never a slide."""
    l0, r0 = GROUND['fl'], GROUND['fr']
    for t in (0.0, 17.0):
        s.key(t, 0, fl=l0, fr=r0, fl_r=GROUND['fl_r'], fr_r=GROUND['fr_r'])
    s.key(0.0, 0, bl=GROUND['bl'], br=GROUND['br'])
    # up: both push till it stands; then the right one goes onto the haunch; the left never leaves its mark
    s.key(18.12, 0, fr=r0, fr_r=(0, 8, 0), claws=0)
    s.key(18.32, 0, fr=(-1.9, 4.6, -5.6), fr_r=(40, 6, 0))        # (its toes hang from the wrist till they touch)
    s.key(18.58, 0, fr=(-1.6, 12.6, -8.4), fr_r=(50, 6, 0))
    on = (-1.35, 11.1, -11.1)                                   # (the hip bone is close under the hide there: it holds when the meat is gone)
    for t in (18.84, 21.88):
        s.key(t, 0, fr=on, fr_r=(10, 8, 0))
    s.key(19.0, 0, claws=0.45)
    s.key(21.8, 0, claws=0.45)
    # down: the right one off the meat and on the ground; only then the chest
    s.key(22.08, 0, fr=(-1.6, 12.2, -9.0), fr_r=(42, 7, 0), claws=0)
    s.key(22.27, 0, fr=(-1.8, 7.6, -5.4), fr_r=(48, 8, 0))
    s.key(22.40, 0, fr=(-1.7, 2.4, -5.6), fr_r=(26, 8, 0))
    s.key(22.52, 0, fr=r0, fr_r=(0, 8, 0))


RIGHT = run(1.22, 0.31, (0.9, 1.0, 0.8, 1.25)) + run(2.62, 0.29, (1.0, 1.2))
LEFT = run(12.52, 0.27, (1.0, 1.1, 0.9, 1.2))
DEEP = run(15.46, 0.28, (1.1, 0.9)) + run(16.06, 0.42, (0.7,))


def cuts_right(t, c):
    cuts(t, c, RIGHT)


def cuts_left(t, c):
    cuts(t, c, LEFT, open_to=16.0, jerk=0.42, side=-1.0)
    cuts(t, c, DEEP, open_to=18.0, jerk=0.5, side=0.2)


def mouthfuls(t, c):
    chews(t, c, 0.44, run(-0.30, 0.47, (0.8, 0.7)) + run(23.70, 0.47, (0.8, 0.7)), 10, 1.0)             # low, over the seam
    chews(t, c, 0.52, run(6.55, 0.50, (1.0, 1.1)), 15, -1.0)                                                 # it cannot shut on it
    chews(t, c, 0.42, run(9.12, 0.62, (0.35, 0.5)), 9, 1.0)
    chews(t, c, 0.55, run(21.36, 0.8, (0.7,)), 9, 1.0)                                                        # one, still looking
    chews(t, c, 0.40, run(23.02, 0.36, (0.7, 0.8)), 10, 1.0)
    k = span(t, 11.25, 11.72, 0.12, 0.2) + 0.9 * span(t, 23.42, 23.86, 0.12, 0.18)                            # the tongue, once over the nose
    c['tongue_out'] += k
    c['jaw'] += 9 * k
    c['tongue'] -= 16 * k
    if 5.05 < t < 5.62:                                                                                     # all its weight: it trembles
        w = span(t, 5.05, 5.62, 0.2, 0.03)
        bump(c, 'head', 0.9 * w * math.sin(t * 71), 0, 1.3 * w * math.sin(t * 83 + 1))
        bump(c, 'body', 0.05 * w * math.sin(t * 77), 0, 0)


def small(t, c):
    flick(t, c, 'ear_l', 1.85, -14, 18)
    flick(t, c, 'ear_l', 2.35, -10, 12, 0.26)
    flick(t, c, 'ear_r', 7.30, 12, 22, 0.3)
    flick(t, c, 'ear_l', 8.98, 10, 20, 0.28)
    k = span(t, 13.36, 13.66, 0.08, 0.1)                     # a sound it decides to risk: the ear turns, the eye opens, it eats on
    bump(c, 'ear_r', 2 * k, 34 * k)
    c['blink'] *= 1 - k
    flick(t, c, 'ear_r', 16.62, 6, 18, 0.28)
    k = span(t, 17.08, 18.2, 0.1, 0.4)                       # the ear that is awake turns to it, alone
    bump(c, 'ear_r', -6 * k, 30 * k)
    k = span(t, 20.75, 21.35, 0.1, 0.16)                      # one ear goes back alone, to what is behind it
    bump(c, 'ear_r', 20 * k, 34 * k)
    tip(t, c, 3.06, 26)
    tip(t, c, 5.95, 34, 1.0, (0, 0.2, 0.5, 0.8, 1.0, 1.1))
    tip(t, c, 7.62, 24, 2.6, (0, 0, 0, 0, 0.5, 1.0))
    tip(t, c, 10.3, 14)
    tip(t, c, 18.0, 16, 1.2, (0, 0, 0.4, 0.7, 1.0, 1.0))
    tip(t, c, 20.6, 24)
    blink(t, c, 0.45)
    blink(t, c, 7.05, 0.26)
    blink(t, c, 21.62, 0.3)
    blink(t, c, 23.0)


# --- the way down and the way up -----------------------------------------------------------------------------------------
DOWN, UP = 3.0, 2.6
O = (0, 0, 0)
STANDING = {**STAND, 'body': (0, -0.25, 0), 'tail': (0, -2, 8), 'tail_up': (8, 0, 9, 13, 21, 0)}      # (its idle's own tail)


def eat_down_score(kit=None):
    """It has walked up. One look over its shoulder first; then its mouth is on the meat before it has lain down: the elbows
    fold while it bites, the hind feet come in one after the other, the rump drops all at once and the ribs give."""
    s = Score(DOWN)
    key = _poser(s, kit or Low())
    key(0.0, 0, **STANDING)
    key(0.10, 0, **STANDING)
    glance = {**STANDING, 'body': (0, -0.7, -0.3), 'chest': (0, -5, 0), 'neck': (4, -14, 0), 'neck2': (2, -14, 0), 'head': (3, -62, 0), 'look': (0.15, 0)}
    key(0.42, **glance)
    key(0.72, 0, **glance)
    reach = {**STANDING, 'body': (0, -2.6, -2.2), 'body_r': (9, 1, 0), 'chest': (3, 2, 0), 'hips': (-6, 0, 0), 'hock_l': 26, 'hock_r': 24,
             'elbow_l': (0.4, 0, 1), 'elbow_r': (-0.4, 0, 1), 'mouth': (-2.0, 11.4, -14.2), 'head': (36, 8, 8), 'jaw': 6, 'tail': (3, 1, 16), 'tail_up': (6, 0, 6, 9, 14, 0),
             'ear_l': (4, 4), 'ear_r': (2, 2)}
    key(1.14, **reach)
    bow = {**GROUND, 'body': (0, -4.7, -2.4), 'body_r': (13, 0, 3), 'chest': (-3, 2, 3), 'hips': (-4, 0, -6), 'elbow_l': (0.6, -0.1, 1),
           'elbow_r': (-0.7, -0.1, 1), 'hock_l': 40, 'hock_r': 34, 'mouth': (-2.2, 10.0, -14.7), 'head': (42, 10, 26), 'jaw': 5,
           'knee_l': (0.4, 0, -1), 'knee_r': (-0.4, 0, -1), 'ear_l': (12, 10), 'ear_r': (12, 10), 'tail': (8, 4, 20), 'tail_up': (0, 0, 2, 4, 6, 0)}
    key(1.52, **bow)
    key(1.92, **{**bow, 'body': (0, -5.5, -2.2), 'body_r': (9, 0, 3), 'hock_l': 52, 'hock_r': 60, 'knee_l': (0.6, 0.1, -1), 'knee_r': (-0.8, 0.1, -1)})
    down = {**CHEW, 'body': (0.2, -8.4, -1.9), 'body_r': (-7, 2, 4), 'chest': (-2, 4, 3), 'hips': (6, 0, -3), 'mouth': (-2.4, 10.0, -14.0), 'head': (34, 14, 24)}
    key(2.24, 0.3, **down)
    key(2.95, 0.6, **CHEW)
    key(3.0, 0, tail=CHEW['tail'])
    fl, fr, bl, br = (GROUND[k] for k in ('fl', 'fr', 'bl', 'br'))
    s.key(0.0, 0, fl=O, fr=O, bl=O, br=O, fl_r=O, fr_r=O)
    step(s, 'fr', 0.74, 0.98, O, fr, 1.5, 20, O, GROUND['fr_r'])
    step(s, 'fl', 1.04, 1.30, O, fl, 1.6, 20, O, GROUND['fl_r'])
    step(s, 'br', 1.58, 1.78, O, br, 1.2)
    step(s, 'bl', 1.86, 2.06, O, bl, 1.2)

    def small_things(t, c):
        cuts(t, c, run(1.62, 0.29, (1.0, 1.0)), 16, 0.45)
        chews(t, c, 0.42, run(2.46, 0.45, (1.0,)), 11, 1.0)
        k = _hit((t - 2.22) / 0.6) if 2.22 < t < 2.82 else 0.0                  # it lands: the body gives, the ribs spread
        bump(c, 'body', 0, -0.35 * k, 0)
        c['breath'] += 0.9 * k
        blink(t, c, 0.16, 0.2)
        blink(t, c, 2.24, 0.3)
        flick(t, c, 'ear_l', 0.12, 10, 24, 0.3)
        flick(t, c, 'ear_l', 2.52, -6, 18, 0.3)
    s.add(small_things)
    s.add(Breath([(0, 1.0, 0.3, 0), (1.0, 1.4, 0.4, 0), (3.0, 2.1, 0.5, 0)], DOWN, loop=False))
    return s


def eat_up_score(kit=None):
    """It has had to decide: the eyes go first, the arms push, the haunches follow one after the other, and the nose comes away
    last, with a lick. Then it stands, looks the other way, and is ready to go."""
    s = Score(UP)
    key = _poser(s, kit or Low())
    key(0.0, 0, **CHEW)
    key(0.36, **{**CHEW, 'mouth': (-1.0, 13.2, -13.2), 'head': (6, -26, 4), 'look': (0.18, 0), 'jaw': 3, 'ear_l': (0, 0)})
    key(0.58, 0, **{**CHEW, 'body': (0.1, -7.2, -1.7), 'mouth': (-1.0, 13.0, -13.2), 'head': (6, -28, 4), 'look': (0.18, 0), 'jaw': 2, 'ear_l': (0, 0)})
    push = {**CHEW, 'body': (0.2, -4.0, 0.3), 'body_r': (-15, 0, 0), 'chest': (0, 0, 0), 'hips': (12, 0, 0), 'elbow_l': (0.4, 0, 1), 'elbow_r': (-0.4, 0, 1),
            'hock_l': 64, 'hock_r': 58, 'mouth': (-1.2, 12.6, -13.4), 'head': (30, 6, 6), 'jaw': 7, 'ear_l': (8, 6), 'ear_r': (8, 6), 'tail': (12, 7, 8)}
    key(1.06, WEIGHT_FIRST * 0.6, **push)
    stand = {**STANDING, 'body': (0.3, -1.6, 0.3), 'body_r': (2, 0, 1), 'hips': (-2, 0, 0), 'hock_l': 24, 'hock_r': 30, 'neck': (22, 2, 0), 'neck2': (12, 2, 0),
             'head': (24, 6, 0), 'jaw': 6, 'tail': (4, 2, 20), 'tail_up': (6, 0, 4, 6, 8, 0)}
    key(1.52, WEIGHT_FIRST * 0.4, **stand)
    key(1.98, 0.8, **{**STANDING, 'body': (-0.2, 0.0, 0.1), 'chest': (0, 4, 0), 'neck': (-2, 10, 0), 'neck2': (0, 12, 0), 'head': (-3, 50, 0), 'look': (-0.12, 0)})
    key(2.22, 0, **{**STANDING, 'chest': (0, 3, 0), 'neck': (-1, 8, 0), 'neck2': (0, 9, 0), 'head': (-2, 42, 0)})
    key(2.56, 0, **STANDING)
    fl, fr, bl, br = (GROUND[k] for k in ('fl', 'fr', 'bl', 'br'))
    step(s, 'fl', 0.60, 0.80, fl, (0.8, 0, -3.0), 1.4, 18, GROUND['fl_r'], O)
    step(s, 'fr', 0.84, 1.04, fr, (-0.4, 0, -1.2), 1.4, 18, GROUND['fr_r'], O)
    step(s, 'br', 1.02, 1.26, br, O, 1.3)
    step(s, 'bl', 1.28, 1.52, bl, O, 1.3)
    step(s, 'fl', 1.56, 1.76, (0.8, 0, -3.0), O, 1.4)
    step(s, 'fr', 1.80, 1.98, (-0.4, 0, -1.2), O, 1.1)

    def small_things(t, c):
        chews(t, c, 0.44, run(-0.30, 0.47, (0.8, 0.7)), 10, 1.0)
        k = span(t, 1.16, 1.66, 0.12, 0.2)
        c['tongue_out'] += k
        c['jaw'] += 9 * k
        c['tongue'] -= 16 * k
        blink(t, c, 1.40, 0.3)
        blink(t, c, 2.24, 0.2)
        flick(t, c, 'ear_r', 0.40, 14, 18, 0.3)
        flick(t, c, 'ear_l', 2.12, 12, 20, 0.3)
    s.add(small_things)
    s.add(Breath([(0, 2.1, 0.55, 0), (1.0, 1.2, 0.5, 0), (UP, 0.8, 0.2, 0)], UP, loop=False))
    return s


def clips(idle=None, kit=None):
    """The three clips; idle: the standing clip's first pose {bone: {rotation, position}}, which the way down leaves and the way up meets."""
    kit = kit or Low()
    eat = eat_score(kit)
    first = eat.frames(kit)[0]
    return {'eat_down': eat_down_score(kit).bake(kit, 'eat_down', start=idle, end=first, join=0.3, tail_join=0.5),
            'eat': eat.bake(kit, 'eat'),
            'eat_up': eat_up_score(kit).bake(kit, 'eat_up', start=first, end=idle, join=0.3, tail_join=0.5)}
