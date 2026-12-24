"""The gemsbok's idle moments (2026-12-23, docs/plans/idle-moments.md): small things it does while you watch.

Its makers stand in tools/gemsbok_anims.py's MAKERS and are written in its way (tools/gemsbok_rig.py: every part has its own keys, a hoof has a
plan). Every clip starts and ends in `idle` at 0.00 s, at rest there; no part goes half way round from it, so it may be broken off at any moment.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from gemsbok_rig import TAGS, bake, clamp, key, ring  # noqa: E402
from model_parts import mat_vec, transpose, vadd, vsub  # noqa: E402

# idle at 0.00 s is the model's rest but for the tail
IDLE_TAIL = {'tail_base': [6.0, 0.0, 0.0], 'tail_mid': [1.69, 0.0, 4.31], 'tail_tip': [3.26, 0.0, 9.26]}
TIP_R = [-4.592, 48.468, -5.566]     # the right horn's tip at rest, on the bull (the end of the geo file's last horn box)


def ramp(t, a, b):
    u = clamp((t - a) / (b - a), 0.0, 1.0)
    return u * u * (3 - 2 * u)


def tail_from_idle(clip, begins, ends):
    """The swinging tail leaves idle's and comes back to it: begins (s) until it is all its own, ends (s) before the end."""
    long = clip['animation_length']
    for b, rest in IDLE_TAIL.items():
        track = clip['bones'][b]['rotation']
        for k, v in track.items():
            w = ramp(float(k), 0.0, begins) * (1.0 - ramp(float(k), long - ends, long))
            track[k] = [round(r + (c - r) * w, 3) + 0.0 for r, c in zip(rest, v)]
    return clip


def standing(rig, pose, w=1.0, **moved):
    """All four hooves where they stand at rest (but for those that have moved: a place each). w under 1: that much of the legs' own rest (idle's
    legs are not turned at all)."""
    return rig.legs(pose, {tag: dict(moved.get(tag) or rig.stand(tag), fk=[[0.0, 0.0, 0.0]] * len(rig.leg[tag]['chain']), free=1.0 - w) for tag in TAGS})


def slapped(rig, pose, s):
    """The tail thrown at a flank (s: 1 its left, -1 its right, 0 it hangs): out from the rump and round, so the tuft lands on the hide."""
    a = abs(s)
    rig.tail_way(pose, (s * .95, -1 + .6 * a, .35 + .15 * a), (s * 1.0, -1 + .5 * a, .1 - .25 * a), (s * .55, -1 + .4 * a, .02 - .7 * a))


def in_barrel(rig, pose, bone, point):
    """Where a point of a bone is, seen from the barrel (px of the model at rest)."""
    at, m = rig.frames(pose, ['body'])['body']
    return vadd(rig.piv['body'], mat_vec(transpose(m), vsub(rig.world(pose, bone, point), at)))


# --- scratch_horn --------------------------------------------------------------------------------------------------------
# An itch on its left flank: the skin shivers, the tail slaps, the ear goes back to it. A look that way; and then it looks AWAY, nose up to the
# sky, slowly (long horns are heavy), which lays both horns back along its left side, and the inner one's tip is on the spot; the outer one stays
# above it. Slow strokes of different lengths: the barrel leans into the horn, the rump and the tail answer. It stops, quite still, eyes shut;
# then one last long good one, and the near ear hangs and trembles. Head down, ears flapped.
# The two ends of a stroke, HIGH and LOW, were searched for: the inner tip on the hide, the shaft clear of the back, the outer tip never lower.
# Between them the keys move it; the last bit, so the tip stays on the hide, is worked out (on_hide).
SIDE = 4.488                          # the barrel's left side
HIGH = dict(chest=[2.7, -3.4, -1.0], neck=[-2.9, -6.7, .2], neck2=[-30.9, -3.7, 2.2], head=[-63.1, 39.4, 13.5], tip=[21.0, 5.6])
LOW = dict(chest=[-.5, -6.3, 3.4], neck=[-11.1, -8.0, 14.7], neck2=[-32.7, -2.4, 2.5], head=[-62.4, 40.1, .5], tip=[18.0, 7.5])
STROKE = [(1.56, 0), (1.94, .95), (2.28, -.1), (2.58, .6), (2.92, 0), (3.28, 0), (3.84, 1.12, 'out'), (4.06, .9)]     # 0 HIGH .. 1 LOW


def on_hide(rig, pose, want, w):
    """Turns the head and the upper neck a little more, so that the inner horn's tip comes that share (w) of the way to its place."""
    if w <= 0:
        return
    knobs = [('head', 0, 1.0), ('head', 1, 1.0), ('neck_mid', 1, .8), ('neck_mid', 0, .8), ('neck_base', 1, .5), ('neck_base', 0, .5)]
    start = in_barrel(rig, pose, 'horns', TIP_R)
    goal = [a + (b - a) * w for a, b in zip(start, want)]
    for _ in range(8):
        now = in_barrel(rig, pose, 'horns', TIP_R)
        miss = vsub(goal, now)
        if max(map(abs, miss)) < .01:
            break
        cols = []
        for b, i, share in knobs:                            # (what a degree of each does to the tip)
            r = pose[b]['rotation']
            r[i] += .5
            cols.append([(a - c) * 2 * share for a, c in zip(in_barrel(rig, pose, 'horns', TIP_R), now)])
            r[i] -= .5
        m = [[sum(c[i] * c[j] for c in cols) + (1e-4 if i == j else 0) for j in range(3)] for i in range(3)]
        y = solve3(m, miss)
        for (b, i, share), c in zip(knobs, cols):
            pose[b]['rotation'][i] += share * sum(p * q for p, q in zip(c, y))


def solve3(m, v):
    def det(a):
        return (a[0][0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1]) - a[0][1] * (a[1][0] * a[2][2] - a[1][2] * a[2][0])
                + a[0][2] * (a[1][0] * a[2][1] - a[1][1] * a[2][0]))
    d = det(m)
    return [det([[v[r] if c == k else m[r][c] for c in range(3)] for r in range(3)]) / d for k in range(3)]


def scratch_horn(rig):
    long = 5.0
    k = {
        'front': [(0, 0), (.6, 0), (.84, -.9), (1.46, .3, 'out'), (1.94, -.8), (2.28, .2), (2.58, -.5), (2.92, .1), (3.28, 0), (3.84, -1.4), (4.16, -.5), (4.54, 0)],
        'rear': [(0, 0), (.8, 0), (1.5, -.5), (2.02, -.2), (2.36, -.7), (2.68, -.3), (3.0, -.6), (3.28, -.6), (3.94, -1.3), (4.26, -.1), (4.54, 0)],
        # the barrel leans into the horn on every stroke, and away again; the rump swings after it
        'x': [(0, 0), (.6, .2), (.95, .8), (1.46, -.7), (1.64, 0), (1.94, 1.7), (2.28, -.1), (2.58, 1.2), (2.92, 0), (3.28, .1), (3.84, 2.3), (4.18, .3), (4.54, 0)],
        'roll': [(0, 0), (.6, 0), (1.46, -1.6), (1.94, 2.8), (2.28, -.8), (2.58, 1.9), (2.92, -.5), (3.28, -.2), (3.84, 3.8), (4.22, 0)],
        'hips': [(0, [0, 0, 0]), (.8, [0, 0, 0]), (1.52, [0, 6, 2]), (2.04, [0, -3, -4]), (2.38, [0, 7, 2.5]), (2.70, [0, -1, -2.5]), (3.02, [0, 5, 1.5]), (3.34, [0, 5, 1]),
                 (3.96, [0, -7, -5.5]), (4.34, [0, 0, 0])],
        # before it lays its horns back, and after: the look at the itch, the head let down
        'neck': [(0, [0, 0, 0]), (.24, [0, 0, 0]), (.54, [5, -17, 0]), (.74, [5, -16, 0]), (1.16, [0, 0, 0]), (3.98, [0, 0, 0]), (4.48, [7, 0, 0]), (long, [0, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.27, [0, 0, 0]), (.57, [4, -18, 0]), (.77, [4, -17, 0]), (1.20, [0, 0, 0]), (4.02, [0, 0, 0]), (4.52, [6, 0, 0]), (long, [0, 0, 0])],
        'head': [(0, [0, 0, 0]), (.30, [0, 0, 0]), (.61, [5, -20, 7]), (.80, [4, -18, 6]), (1.23, [0, 0, 0]), (4.06, [0, 0, 0]), (4.55, [7, 0, 0]), (long, [0, 0, 0])],
        # how far each part has gone up into it: the shoulders first, the head last; and down again
        'lay_chest': [(.74, 0), (1.42, 1), (3.86, 1), (4.34, 0)], 'lay_neck': [(.77, 0), (1.45, 1), (3.86, 1), (4.40, 0)],
        'lay_neck2': [(.80, 0), (1.49, 1), (3.88, 1), (4.44, 0)], 'lay_head': [(.80, 0), (1.54, 1), (3.88, 1), (4.48, 0)],
        'jaw': [(0, 0), (1.68, 0), (1.98, 3), (2.88, 2), (3.28, 4), (3.84, 9), (4.08, 2), (4.28, 0)],
        'lids': [(0, 0), (.12, 0), (.17, .7, 'in'), (.27, 0), (1.28, .1), (1.68, .5), (2.78, .6), (3.0, 1), (3.28, 1), (3.38, .8), (3.84, 1), (4.06, .5), (4.3, 0), (4.58, 0), (4.63, 1), (4.72, 0)],
        'ears': [(0, [0, 0]), (.06, [0, 0]), (.15, [46, 0], 'out'), (.66, [40, 4]), (1.18, [22, 8]), (1.68, [28, 6]), (3.0, [30, 6]), (3.84, [36, 8]), (4.28, [14, 8]), (4.44, [-16, 24], 'out'),
                 (4.55, [26, -14]), (4.67, [-10, 8]), (long, [0, 0])],
        'droop': [(0, [0, 0]), (.9, [0, 0]), (1.68, [10, 4]), (3.1, [22, 8]), (3.5, [40, 10]), (3.90, [44, 10]), (4.28, [6, 6]), (4.46, [12, -6]), (4.56, [-6, 12]), (4.71, [0, 0]), (long, [0, 0])],
    }

    def frame(t):
        v = {n: key(t, q) for n, q in k.items()}
        s = key(t, STROKE)
        v['chest'] = [0.0, 0.0, 0.0]
        for part in ('chest', 'neck', 'neck2', 'head'):
            by = 0.0 if part == 'head' else .03               # (in a stroke the head goes first and draws the neck after it)
            f = key(t - by, STROKE)
            v[part] = [a + v['lay_' + part] * (h + (q - h) * f) for a, h, q in zip(v[part], HIGH[part], LOW[part])]
        skin = math.sin(math.pi * clamp((t - .08) / .42, 0.0, 1.0))      # the shiver when a fly lands
        v['roll'] += 1.7 * skin * math.sin(t * 82.0)
        v['hips'] = vadd(v['hips'], [0, 0, 2.2 * skin * math.sin(t * 82.0 - 1.4)])
        v['front'] += .3 * math.sin(math.pi * clamp((t - 2.94) / .34, 0.0, 1.0))      # one deep breath while it stands still
        v['head'][2] += ring(t, 4.39, 7, 5.5, 5) * (1 - ramp(t, 4.64, long))
        good = ramp(t, 3.36, 3.5) * (1 - ramp(t, 3.86, 4.06))                         # the near ear trembles with it
        v['droop'] = [v['droop'][0] + 9 * good * math.sin(t * 58.0), v['droop'][1]]
        p = rig.pose(rig.trunk(v['front'], v['rear'], v['x'], 0, 0, v['roll']), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'], v['ears'], v['droop'],
                     chest=v['chest'], hips=v['hips'])
        off = key(t, [(1.38, 1.7), (1.56, .7), (3.84, .7), (4.04, 1.8)])
        on_hide(rig, p, [SIDE + off + .35 * math.sin(math.pi * clamp(s, 0.0, 1.0)), *(h + (q - h) * s for h, q in zip(HIGH['tip'], LOW['tip']))], ramp(t, 1.34, 1.56) * (1 - ramp(t, 3.84, 4.12)))
        slap = key(t, [(0, 0), (.1, 0), (.24, 1.0, 'out'), (.38, .5), (.54, -.35), (.9, 0), (1.62, -.1), (2.10, .42), (2.44, -.3), (2.76, .3), (3.10, 0), (3.34, 0), (3.98, .6), (4.3, -.15), (4.6, 0)])
        slapped(rig, p, slap)
        # it takes its weight off the far hind leg, sets it down a little wider to lean from, and brings it home at the end
        wide, up = ramp(t, 1.06, 1.30) - ramp(t, 4.24, 4.46), math.sin(math.pi * ramp(t, 1.06, 1.30)) + math.sin(math.pi * ramp(t, 4.24, 4.46))
        far = rig.stand('br', out=1.3 * wide, dz=-1.0 * wide, lift=.9 * up, heel=9 * up)
        return standing(rig, p, ramp(t, 0, .08) * (1 - ramp(t, 4.6, long)), br=far)

    return tail_from_idle(bake(rig, long, frame, name='scratch_horn', tail=dict(hold=26.0, drag=22.0, high=.6)), .3, .6)


# --- flies ---------------------------------------------------------------------------------------------------------------
# It stands and dozes. An ear flicks, by itself; then the other, twice; the tail lands on its left flank, then on its right. One fly will not go: it
# is on the left shoulder now. The skin shivers, a forefoot stamps, that does not help, and the head is thrown back at its side, ears flapping. Gone.
# A breath out, one more flick of an ear, to be sure.
def flies(rig):
    long = 3.8
    stamp, thrown = 2.02, 2.34                                 # (the hoof lands; the head is at its side)
    k = {
        'front': [(0, 0), (1.66, 0), (1.86, .35), (stamp, -.5, 'in'), (2.16, -.1), (2.34, -.7), (2.62, -.2), (2.96, .25), (3.4, 0)],
        'rear': [(0, 0), (.72, 0), (.92, -.25), (1.30, -.1), (1.50, -.35), (1.8, -.1), (2.34, -.3), (2.9, 0)],
        'x': [(0, 0), (.66, 0), (.9, -.35), (1.24, .1), (1.48, .4), (1.86, -.9), (stamp, -.5), (2.34, -.7), (2.8, 0)],     # off the foot it lifts
        'roll': [(0, 0), (.7, 0), (.88, .9), (1.10, 0), (1.44, -.9), (1.66, 0), (1.86, -1.0), (stamp, .9, 'in'), (2.2, 0), (2.36, 1.3), (2.7, 0)],
        'chest': [(0, [0, 0, 0]), (2.08, [0, 0, 0]), (2.32, [1, -5, 2]), (2.44, [1, -5, 2]), (2.78, [0, 0, 0])],
        'hips': [(0, [0, 0, 0]), (.68, [0, 0, 0]), (.88, [0, 2.5, 1.5]), (1.14, [0, 0, 0]), (1.44, [0, -2.5, -1.5]), (1.72, [0, 0, 0])],
        'neck': [(0, [0, 0, 0]), (.5, [1.5, 0, 0]), (1.6, [2, 0, 0]), (1.86, [-3, 0, 0]), (stamp, [3, 0, 0], 'in'), (2.10, [2, 1, 0]), (2.32, [8, -24, 0], 'out'), (2.44, [8, -23, 0]),
                 (2.78, [0, 2, 0]), (3.05, [3, 0, 0]), (long, [0, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.5, [1, 0, 0]), (1.6, [2, 0, 0]), (1.88, [-2, 0, 0]), (stamp + .02, [3, 0, 0], 'in'), (2.12, [2, 1, 0]), (2.34, [6, -28, 0], 'out'), (2.46, [6, -27, 0]),
                  (2.82, [0, 2, 0]), (3.1, [2, 0, 0]), (long, [0, 0, 0])],
        'head': [(0, [0, 0, 0]), (.5, [2, 0, 0]), (.6, [2, 0, -2]), (1.0, [2, 1, 0]), (1.6, [3, 0, 0]), (1.90, [-2, -3, 0]), (stamp + .04, [6, -2, 0], 'in'), (2.14, [2, 2, 0]), (2.36, [14, -34, 16], 'out'),
                 (2.48, [13, -32, 14]), (2.70, [2, -6, -8]), (2.88, [0, 2, 4]), (3.14, [4, 0, 0]), (long, [0, 0, 0])],
        'lids': [(0, 0), (.4, .25), (.74, .3), (.92, .1), (1.5, .3), (1.7, 0), (2.18, 0), (2.26, .9), (2.44, .9), (2.6, 0), (2.94, .1), (3.02, 1), (3.18, .2), (long, 0)],
        # the left one; the right one, twice; both, as the head goes round
        'ears': [(0, [0, 0]), (.10, [0, 0]), (.17, [42, 0], 'out'), (.25, [-8, 0]), (.36, [5, 0]), (.55, [0, 0]), (.62, [0, 38], 'out'), (.70, [0, -8]), (.79, [0, 30], 'out'), (.90, [0, -4]), (1.1, [4, 6]),
                 (1.6, [6, 4]), (1.72, [34, 4], 'out'), (stamp, [26, 8]), (2.2, [8, 8]), (2.30, [44, 18], 'out'), (2.39, [6, 44]), (2.48, [42, 6]), (2.57, [0, 36]), (2.68, [24, -8]), (2.80, [-6, 6]), (3.0, [0, 0]),
                 (3.24, [0, 0]), (3.31, [0, 34], 'out'), (3.40, [0, -6]), (3.56, [0, 0])],
        'droop': [(0, [0, 0]), (.5, [5, 5]), (1.6, [6, 6]), (2.2, [0, 0]), (2.34, [16, -10]), (2.44, [-10, 16]), (2.54, [14, -8]), (2.66, [-4, 6]), (2.9, [5, 5]), (long, [0, 0])],
    }

    def frame(t):
        v = {n: key(t, q) for n, q in k.items()}
        skin = math.sin(math.pi * clamp((t - 1.62) / .28, 0.0, 1.0))                 # that one is on the shoulder
        v['roll'] += .7 * skin * math.sin(t * 88.0)
        v['front'] += ring(t, stamp, .35, 6, 9)
        v['head'][0] += ring(t, stamp + .02, 3, 5, 7)
        p = rig.pose(rig.trunk(v['front'], v['rear'], v['x'], 0, 0, v['roll']), v['neck'], v['neck2'], v['head'], 0, v['lids'], v['ears'], v['droop'], chest=v['chest'], hips=v['hips'])
        # the tail: + lands on its left flank
        slap = key(t, [(0, 0), (.58, 0), (.70, -.35), (.86, 1.05, 'out'), (.95, .8), (1.12, 0), (1.26, .3), (1.42, -1.05, 'out'), (1.51, -.8), (1.7, 0), (2.2, 0), (2.36, .55, 'out'), (2.6, -.1), (2.8, 0)])
        slapped(rig, p, slap)
        up = key(t, [(1.68, 0), (1.88, 1), (1.92, 1), (stamp, 0, 'in')])
        fore = rig.stand('fl', lift=3.4 * up, dz=.9 * up, heel=38 * up)
        return standing(rig, p, ramp(t, 0, .3) * (1 - ramp(t, 3.4, long)), fl=fore)

    return tail_from_idle(bake(rig, long, frame, name='flies', tail=dict(hold=26.0, drag=22.0, high=.6)), .3, .6)


# --- shake ---------------------------------------------------------------------------------------------------------------
# It sets its feet a little wide, drops its head, and lets go: the shake starts at the nose, and head, neck, shoulders, barrel, rump and tail each
# take it up as the one before is at its height; the head is long still when the tail gives its last swing. It stands there a moment, a little
# dazed, one ear the wrong way round. A blink; the ear goes home, and so do the feet.
def shake(rig):
    long = 3.0
    at, rate = .48, 5.2                                        # when it starts at the nose; swings a second
    wave = {'head': (0, 23), 'neck2': (.05, 8), 'neck': (.10, 7), 'chest': (.16, 9), 'body': (.24, 9), 'hips': (.34, 12), 'tail': (.46, 1.1)}

    def swing(t, part, by=0.0):
        late, big = wave[part]
        u = (t - at - late - by) / .82
        return big * math.sin(2 * math.pi * rate * (t - at - late - by)) * math.sin(math.pi * u ** .75) if 0 < u < 1 else 0.0

    k = {
        'front': [(0, 0), (.12, 0), (.42, -1.5), (.9, -1.0), (1.4, -.8), (1.62, .3), (1.86, 0)],
        'rear': [(0, 0), (.2, 0), (.5, -.9), (1.0, -1.3), (1.5, -.9), (1.80, .2), (2.05, 0)],
        'neck': [(0, [0, 0, 0]), (.12, [0, 0, 0]), (.42, [15, 0, 0]), (1.0, [12, 0, 0]), (1.42, [-3, 0, 0]), (1.66, [3, 0, 0]), (2.2, [2, 0, 0]), (long, [0, 0, 0])],
        'neck2': [(0, [0, 0, 0]), (.14, [0, 0, 0]), (.45, [9, 0, 0]), (1.0, [8, 0, 0]), (1.46, [-3, 0, 0]), (1.70, [3, 0, 0]), (2.2, [2, 0, 0]), (long, [0, 0, 0])],
        'head': [(0, [0, 0, 0]), (.16, [0, 0, 0]), (.47, [-6, 0, 5]), (1.0, [-8, 0, 0]), (1.48, [-4, 0, 0]), (1.72, [4, 2, 5]), (2.16, [4, 2, 6]), (2.44, [1, 0, 0]), (long, [0, 0, 0])],
        'lids': [(0, 0), (.3, 0), (.46, 1), (1.3, 1), (1.46, .45), (2.02, .5), (2.08, 1), (2.17, 1), (2.27, 0), (2.36, 1), (2.45, 0), (long, 0)],
        'ears': [(0, [0, 0]), (.2, [0, 0]), (.44, [22, 22]), (1.2, [16, 16]), (1.5, [-14, 48]), (2.20, [-14, 50]), (2.30, [4, -14], 'out'), (2.42, [0, 5]), (2.6, [0, 0])],
        'droop': [(0, [0, 0]), (1.3, [0, 0]), (1.6, [16, 26]), (2.20, [16, 28]), (2.34, [0, -4]), (2.5, [0, 0])],
        'jaw': [(0, 0), (.5, 0), (.6, 4), (1.2, 3), (1.4, 0)],
    }

    def frame(t):
        v = {n: key(t, q) for n, q in k.items()}
        for part in ('head', 'neck2', 'neck'):
            v[part] = [v[part][0], v[part][1] + .35 * swing(t, part, .04), v[part][2] + swing(t, part)]
        flap = swing(t, 'head', .05) / 23
        v['ears'] = [v['ears'][0] + 30 * flap, v['ears'][1] - 30 * flap]
        v['droop'] = [v['droop'][0] + 34 * flap, v['droop'][1] - 34 * flap]
        body = swing(t, 'body')
        p = rig.pose(rig.trunk(v['front'], v['rear'], -.10 * body, 0, 0, body), v['neck'], v['neck2'], v['head'], v['jaw'], v['lids'], v['ears'], v['droop'],
                     chest=[0, 0, swing(t, 'chest') - .5 * body], hips=[0, .3 * swing(t, 'hips'), swing(t, 'hips') - .5 * body])
        side = swing(t, 'tail') + key(t, [(1.4, 0), (1.62, .5, 'out'), (1.84, -.25), (2.1, 0)])
        rig.tail_way(p, (side * .9, -1 + .5 * abs(side), .35), (side * 1.1, -1 + .5 * abs(side), .1), (side * .9, -1 + .2 * abs(side), .02))
        # the feet: one fore, one hind, set wide; home again when it is over
        places = {}
        for tag, a, b in (('fr', .10, .30), ('bl', .20, .40)):
            wide = ramp(t, a, b) - ramp(t, 2.34 + a, 2.34 + b)
            up = math.sin(math.pi * ramp(t, a, b)) + math.sin(math.pi * ramp(t, 2.34 + a, 2.34 + b))
            places[tag] = rig.stand(tag, out=1.4 * wide, dz=(-1.0 if tag == 'fr' else 1.0) * wide, lift=1.0 * up, heel=9 * up)
        return standing(rig, p, ramp(t, 0, .12) * (1 - ramp(t, 2.72, long)), **places)

    return tail_from_idle(bake(rig, long, frame, name='shake', tail=dict(hold=26.0, drag=22.0, high=.6)), .3, .5)


MAKERS = {n: ('gemsbok', f) for n, f in (('scratch_horn', scratch_horn), ('flies', flies), ('shake', shake))}
