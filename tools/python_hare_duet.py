"""The Lookout: the African rock python takes a scrub hare (2026-12-22, one duet, two clips; docs/plans/python-hunt.md).

A careful hare hears something far off and hops up on a log to look out for it. It checks everything but what it stands on.

  0.00  the python lies in its idle; the hare sits beside its thick middle in its own
  0.55  a sound, far off: both ears; a look at the log; 1.25 the hop up
  1.95  it stands as tall as a hare can: a long look left, a look right. From 2.45 the log's head lifts and rolls back
        along its own neck behind it, slow as a clock hand
  3.60  nothing out there. It softens, licks a paw; 4.02 the back under it swells with a breath, and the paw stops
  4.30  one ear turns back alone; the tongue touches it; 4.85 the head turns: nose to nose. Nothing moves but the tongue
  5.80  straight up. The strike goes through where it stood, and lays the neck round in a loop
  6.42  straight up comes straight down: into the loop, and the loop shuts. No bite: the coil is the one hold
  6.60  one squeeze; one ear falls; the other turns once more to that far sound, and then it falls too
  9.02  the mouth comes over from above and takes it by the face; it is lifted out of the ring, hanging
 9.72  the neck winds up; 10.2 tossed clear, 10.55 caught head first; three gulps, the two long feet last; 11.56 gone (consume_b)
 12.40  the lump runs down and the snake lies down along the ground on its old line; the lump stops where the hare stood: the
        same place, one floor lower. One breath out, the tongue. A log

Stage: the python's model root in the middle (it lies as in its idle and never leaves its line behind its middle), the hare's
place moves with it. The python's laying is written as target layings its pieces reach each in its own time (LAY); the hare
stands on solved feet until it leaps, then its whole body is flown, held in the ring and at last held in the mouth.

python tools/python_hare_duet.py export            the clips, the body plan's duet, the duet table
python tools/python_hare_duet.py board out.png t,t,t [cams] [black] [wide] [x,y,z]      moments, from the maker (no files)
python tools/python_hare_duet.py film out.mp4 [cam,cam] [slow] [from] [to]
python tools/python_hare_duet.py check             bodies in each other and in the ground, by the maker's own sums
"""
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import hunt_film as hf  # noqa: E402
import hunt_kit as hk  # noqa: E402
import motion_kit as mk  # noqa: E402
import scrub_hare_models as hm  # noqa: E402
from hunt_kit import clamp, mixv, ss, track, turns  # noqa: E402
from model_parts import euler, mat_mul, mat_vec, rot, transpose, vadd, vsub  # noqa: E402
from motion_kit import pulse  # noqa: E402
from python_hare_kit import Hare, Snake, clip_board, facing, film, through  # noqa: E402
from python_hare_kit import keys as S_keys  # noqa: E402

LEN, GONE = 14.9, 11.56
RATE = 40
S, H = Snake(), Hare()
O = (0.0, 0.0, 0.0)
REST = S.moved(S.idle, 29)
LINE = [[p[0], p[2]] for p in S.joints(S.idle)]


def tail_from(k):
    """The idle's own line from joint k back: that part never moves."""
    return LINE[k:]


# --- the python: layings, and how it goes from one to the next ----------------------------------------------------------
def lay(front, k, lift, base=None):
    """A laying whose joints from k back are base's own (the idle's), its front on a line through these points [x, z] (from the
    head's end to joint k's side): laid from the body forward, so what lies still lies still; the snout comes to stand where the
    body's length brings it, at or before the first point (or straight on past it)."""
    P = S.joints(base or S.idle)
    h, line = S_keys(lift), through([[P[k + 1][0], P[k + 1][2]], [P[k][0], P[k][2]], *reversed(front)])
    s = math.dist((P[k][0], P[k][2]), (P[k + 1][0], P[k + 1][2]))
    base = base or S.idle
    y = [h(v) if j < k else base["y"][j] for j, v in enumerate(S.s)]
    pts = [[P[k][0], P[k][2]]]
    for j in range(k - 1, -1, -1):
        L, d0 = S.L[j], S.J[j + 1][1] - S.J[j][1]
        dy = y[j + 1] - y[j] + d0
        r = math.sqrt(max(0.06 * L * L, L * L + d0 * d0 - dy * dy))
        lo, hi = s, s + r
        while math.dist(line(hi), pts[-1]) < r:
            hi += 0.3 * r
        for _ in range(24):
            m = (lo + hi) / 2
            lo, hi = (m, hi) if math.dist(line(m), pts[-1]) < r else (lo, m)
        s = (lo + hi) / 2
        pts.append(line(s))
    pts.reverse()
    yaw = list(base["yaw"])
    last = yaw[k]
    for j in range(k - 1, -1, -1):
        p, q = pts[j], pts[j + 1]
        v = math.degrees(math.atan2(p[0] - q[0], -(p[1] - q[1])))
        last = v + 360.0 * round((last - v) / 360.0)
        yaw[j] = last
    return S.moved({"yaw": yaw, "y": y, "at": (k, *pts[k])}, 29)


def ring(c, r, a0, a1, step=30):
    n = max(2, round(abs(a1 - a0) / step))
    return [[c[0] + r * math.cos(math.radians(a0 + (a1 - a0) * i / n)), c[1] + r * math.sin(math.radians(a0 + (a1 - a0) * i / n))]
            for i in range(n + 1)]


RING = (-2.6, -4.0)
BEHIND = lay([[-7.5, -20], [-10.5, -27], [-6.5, -35], [0.5, -34], [3.6, -25.5]], 9, [(0, 12), (10, 12.5), (20, 8.5), (32, 1.5), (42, 0), (128, 0)])
RISE = [(24, 12.6), (31, 8.4), (37, 4.8), (43, 2.0), (49, 0.3), (52, 0), (128, 0)]      # it leaves the ground in a curve, not at a corner
NOSE = lay([[1.6, -18.5], [-2.2, -24.5], [-5.6, -30.5], [-3.5, -36], [1.5, -34], [3.4, -27], LINE[9], LINE[10]], 11, [(0, 18.5), (11, 18.5), *RISE])
WOUND = lay([[0.6, -22.5], [-3.6, -28], [-8.2, -32.5], [-6, -39], [1.0, -36.5], [3.8, -28], LINE[9], LINE[10]], 11, [(0, 17), (11, 17), *RISE])
MISS = lay([[2, 2], [-5, -4], [-10, -14], [-7, -24], [0, -26], [4.5, -19]], 11, [(0, 13), (12, 12), (23, 6.5), (35, 1.5), (45, 0), (128, 0)])
WIDE = lay([[2.0, 7.5], [-1.0, 14], [-7, 15.5], [-11.8, 9.5], *ring(RING, 9.4, 172, 350)], 17,
           [(0, 12), (11, 12.5), (20, 9), (32, 2.6), (42, 0), (128, 0)])
HOLD = lay([[-1.5, 4], [-1, 11], [-5, 15], [-9.6, 11], [-10.6, 4], *ring(RING, 7.2, 170, 350)], 17,
           [(0, 14), (11, 14.5), (20, 10), (32, 3), (42, 0), (128, 0)])
FRONT = [(33, 5), (43.6, 0), (128, 0)]
FACE = lay([[-2.5, 0], [-2.5, 10], [-2.8, 15], [-6, 18.5], [-9.8, 14], [-10.6, 5]], 9, [(0, 12), (10.5, 13.5), (17, 13), (25, 8.5), *FRONT], HOLD)
TAKEN = lay([[-2.5, -8], [-2.5, 2], [-2.9, 8], [-6, 12.5], [-9.8, 10], [-10.6, 3]], 9, [(0, 10.0), (10.5, 12.2), (17, 12.6), (25, 8.6), *FRONT], HOLD)
STAND = [(31, 9.2), (35.2, 5.2), (39.4, 2.0), (43.6, 0), (128, 0)]
UPWARD = [[-2.8, -18], [-3.0, -8], [-3.6, -1.8], [-5.8, 2.0], [-8.8, 1.6], [-9.7, -1.2]]
LIFT = lay([[-2.6, -18], [-2.8, -8], [-3.4, -1.5], [-5.8, 2.6], [-8.8, 1.8], [-9.7, -1.2]], 9, [(0, 24.5), (10.5, 25.5), (16, 24.5), (24, 17), *STAND], HOLD)
DIP = lay([[-2.6, -18], [-2.8, -8], [-3.2, 0], [-5.8, 4.0], [-9.0, 2.8], [-9.9, -1.0]], 9, [(0, 20.5), (10.5, 23), (16, 22.2), (24, 15.6), *STAND], HOLD)
TOSS = lay(UPWARD, 9, [(0, 37), (10.5, 27.5), (15, 23.5), (24, 15.8), *STAND], HOLD)
CATCH = lay(UPWARD, 9, [(0, 33), (10.5, 24.6), (15, 21.2), (24, 14.6), *STAND], HOLD)
SINK = lay([[-1.5, 4], [-1, 10], [-5, 14], [-9.2, 10.5], [-10.4, 4]], 9, [(0, 11), (11, 11.5), (20, 9), (30, 4.5), (43.6, 0), (128, 0)], HOLD)


# (from, to, laying, how much of the time the wave takes from the head back (0 all at once; - from the body forward), over px)
LAY = [
    (2.45, 4.55, BEHIND, 0.45, 60), (3.9, 5.1, NOSE, 0.2, 60), (5.1, 5.72, WOUND, -0.3, 60),
    (5.80, 5.96, MISS, -0.2, 60), (5.97, 6.32, WIDE, 0.25, 90), (6.29, 6.52, HOLD, 0.2, 90),
    (8.1, 8.62, FACE, 0.1, 60), (8.72, 9.0, TAKEN, 0.0, 60), (9.04, 9.62, LIFT, 0.2, 60), (9.72, 9.96, DIP, 0.2, 60),
    (9.95, 10.24, TOSS, -0.3, 60), (10.52, 10.68, CATCH, 0.2, 60), (10.82, 10.98, TOSS, 0.2, 60), (11.0, 11.2, CATCH, 0.2, 60),
    (11.42, 11.58, TOSS, 0.2, 60), (11.85, 12.6, SINK, 0.2, 60), (12.4, 14.1, REST, 0.0, 80),
]


def python_lay(t):
    out = {"yaw": list(REST["yaw"]), "y": list(REST["y"]), "at": REST["at"]}
    for t0, t1, sp, wave, over in LAY:
        if t <= t0:
            continue
        n = 360.0 * round((out["yaw"][28] - sp["yaw"][28]) / 360.0)

        def w(s):
            f = clamp(s / over)
            late = f * wave if wave >= 0 else (1.0 - f) * -wave
            x = clamp(((t - t0) / (t1 - t0) - late) / (1.0 - abs(wave)))
            return 0.5 * (mk.ease(x) + min(1.0, 1.12 * x)) if sp is REST else mk.ease(x)            # a full snake: slow and even
        for k in range(29):
            out["yaw"][k] += (sp["yaw"][k] + n - out["yaw"][k]) * w(S.s[k])
        fast = 1.7 if sp is REST else 1.0                              # lying down, it is on the ground well before it is straight
        for j in range(30):
            out["y"][j] += (sp["y"][j] - out["y"][j]) * mk.ease(clamp((t - t0) / (t1 - t0) * fast)) if fast > 1 else (sp["y"][j] - out["y"][j]) * w(S.s[j])
    return out


# how far in from the snout the hare's nose is
DEEP = track({9.0: 4.6, 9.05: 4.6, 9.2: 5.0, 10.16: 5.4, 10.24: 0.0, 10.31: -3.6, 10.37: -5.0, 10.44: -3.0, 10.55: 10.6, 10.84: 10.8, 11.0: 16.4, 11.07: 16.5, 11.17: 16.9, 11.42: 17.1, 11.56: 32.0, LEN: 32.0})
JAW = track({0: 0, 5.74: 0, 5.83: 44, 5.95: 46, 6.0: 0, 6.3: 0, 6.6: 0, 8.5: 0, 8.72: 52, 8.9: 56, 9.04: 30, 9.5: 27, 10.14: 28, 10.22: 62, 10.5: 66, 10.6: 38,
             10.8: 38, 10.88: 60, 11.0: 42, 11.08: 58, 11.2: 17, 11.4: 17, 11.47: 32, 11.6: 2, 11.75: 0, 14.1: 0, LEN: 0})
PITCH = track({0: 0, 2.45: 0, 3.2: 5, 4.4: 2, 5.1: 0, 5.7: 4, 5.8: -10, 6.0: 0, 6.6: 8, 8.1: 8, 8.6: 2, 8.85: -14, 9.05: 2, 9.5: 6, 9.94: 14, 10.2: -4, 10.5: -8, 10.62: 9, 10.82: 4, 10.92: -11, 11.03: 4,
               11.12: -10, 11.24: 2, 11.42: 5, 11.5: -9, 11.7: 0, LEN: 0})
SIDE = track({0: 0, 7.4: 0, 7.6: 13, 7.95: 13, 8.2: 0, 10.6: 0, 10.72: 7, 10.86: -7, 11.0: 7, 11.12: -5, 11.3: 0, LEN: 0})       # its head rolled
LUMP = track({10.5: 10.0, 10.96: 13.0, 11.42: 15.0, 11.6: 20.0, 11.74: 20.5, 11.92: 26.5, 12.06: 27.0, 12.26: 33.0, 12.45: 34.0, 12.95: 45.0, 13.1: 46.0, 13.7: 57.0, LEN: 57.0})
EYES = track({0: 0, 2.0: 0, 2.7: 0.7, 4.9: 0.7, 5.3: 1.0, 6.4: 1.0, 7.4: 0.4, 11.0: 0.3, 12.2: 0, LEN: 0})
FLICKS = [(3.3, 0.35), (4.42, 0.42), (5.02, 0.3), (5.38, 0.26), (6.98, 0.3), (8.32, 0.3), (14.08, 0.3), (14.42, 0.36)]


def python_state(t):
    sp = python_lay(t)
    grown, low = ss(10.5, 11.2, t), ss(34.0, 52.0, LUMP(t))
    fat = [(LUMP(t), (0.46 + 0.16 * low) * grown, 16.0 - 3.5 * low)] if grown > 0 else []
    swell = 0.16 * pulse(t, 3.98, 0.28, 0.12, 0.6)                    # the breath the hare feels
    swell -= 0.10 * pulse(t, T_ON, 0.07, 0.03, 0.22)                  # it gives a little as the hare lands on it
    swell += 0.10 * pulse(t, 14.1, 0.35, 0.05, 0.35)                  # one breath out, full
    settle = 7.0 * pulse(t, 13.86, 0.26, 0.02, 0.4)                   # its head slides a little past and comes back
    if settle:
        sp = {**sp, "yaw": [y + settle * math.exp(-s / 16.0) for y, s in zip(sp["yaw"], S.s)]}
    squeeze = 0.27 * pulse(t, 6.66, 0.12, 0.3, 0.35) + 0.30 * pulse(t, 7.42, 0.14, 0.34, 0.45) - 0.12 * pulse(t, 6.40, 0.06, 0.03, 0.14)
    ts = max((pulse(t, a, 0.07, max(0.02, d - 0.16), 0.09) for a, d in FLICKS), default=0.0)
    dip = 26.0 * math.sin(t * 34.0)

    def breath(s):
        return (swell + 0.02 * math.sin(2 * math.pi * t / 4.0)) * math.exp(-((s - 58.0) / 26.0) ** 2) + squeeze * math.exp(-((s - 48.0) / 18.0) ** 2)
    if fat:
        up = S.lift_fat(sp, fat)
        sp = {**sp, "y": [y + (u - y) * clamp(1.0 - (y - 3.0) / 7.0) for y, u in zip(sp["y"], up["y"])]}
    return sp, dict(jaw=JAW(t), pitch=PITCH(t), roll=SIDE(t), eyes=EYES(t), brow=7.0 * EYES(t) * ss(4.9, 5.7, t) * (1 - ss(6.3, 7.0, t)), tongue=ts, dip=dip,
                    fat=fat, breath=breath)


def python_pose(t):
    sp, kw = python_state(t)
    return S.pose(sp, O, **kw)


# --- the hare on its feet (to 5.80) -------------------------------------------------------------------------------------
UP = 5.80                                                              # it leaves the log
BACK = 7.35                                                            # how high the log is under it
T_HOP, T_ON = 1.30, 1.62
SPOT = [6.0, -7.0]
FROM = [-7.6, -17.0]
PLACE = track({0: [*FROM, 127], T_HOP: [*FROM, 127], T_ON: [*SPOT, 150], 1.84: [*SPOT, 150], 2.0: [*SPOT, 180], 4.86: [*SPOT, 180], 5.0: [*SPOT, 262],
               LEN: [*SPOT, 262]})
TALL = track({0: 0, 1.9: 0, 2.22: 1.0, 3.55: 1.0, 3.75: 0.8, 4.02: 0.8, 4.3: 0.86, 4.9: 0.9, 5.6: 0.88, 5.72: 0.3, 5.76: 0.3, UP: 0.55})
CROUCH = track({0: 0, 0.55: 0, 0.62: 0.35, 0.9: 0.1, 1.1: 0.1, 1.24: 1.0, 1.30: 0.4, 1.6: 0.2, 1.68: 0.9, 1.86: 0.1, 5.58: 0.0, 5.70: 1.0, 5.76: 1.0, UP: 0.3})
AIR = track({0: 0, T_HOP: 0, 1.4: 1, 1.52: 1, T_ON: 0, LEN: 0})
YAW = track({0: 0, 0.55: 0, 0.68: 14, 0.92: 14, 1.02: -6, 1.2: 0, 2.2: 0, 2.36: 44, 2.86: 44, 3.02: -40, 3.42: -40, 3.6: 4, 4.8: 0, 4.92: 0, 5.12: 64, UP: 64})
LOOK = track({0: 0, 0.55: 0, 0.68: -10, 0.95: -8, 1.05: 12, 1.2: 0, 2.2: -4, 3.5: -4, 3.72: 22, 3.98: 22, 4.12: 4, 5.1: 4, UP: -6})
LICK = track({0: 0, 3.62: 0, 3.76: 1, 4.5: 1, 4.8: 0.35, UP: 0.2})
EAR_L = track({0: [0, 0, 0, 0], 0.55: [0, 0, 0, 0], 0.62: [-14, 26, 0, 0], 1.15: [-12, 26, 0, 0], 1.4: [40, 0, 0, 8], 1.7: [10, 0, 2, 0], 2.1: [-14, 20, 2, 0],
               3.5: [-14, 20, 2, 0], 3.75: [6, 0, 8, 0], 4.1: [-6, 10, 2, 0], 4.95: [-6, 10, 2, 0], 5.2: [14, -20, 0, 0], 5.7: [22, -30, 0, 0], UP: [40, 0, 8, 6]})
EAR_R = track({0: [0, 0, 0, 0], 0.58: [0, 0, 0, 0], 0.66: [-12, 26, 0, 0], 1.15: [-12, 26, 0, 0], 1.4: [44, 0, 0, 8], 1.74: [10, 0, 2, 0], 2.1: [-10, 20, 2, 0],
               3.5: [-10, 20, 2, 0], 3.78: [6, 0, 8, 0], 4.1: [-4, 10, 2, 0], 4.3: [-4, 10, 2, 0], 4.42: [18, -74, 6, 0], 4.95: [18, -74, 6, 0], 5.2: [6, -20, 0, 0],
               5.7: [16, -30, 0, 0], UP: [40, 0, 8, 6]})
PAWS = (78.0, -75.0, 62.0)
LICKING = (-34.0, -72.0, 40.0)


def set_ears(p, left, right):
    for side, s, (b, t, l, f) in (("left", 1, left), ("right", -1, right)):
        p[f"ear_{side}"] = {"rotation": [-float(b), float(s * t), float(s * l)]}
        p[f"ear_{side}_tip"] = {"rotation": [-float(f), 0.0, 0.0]}


def hare_standing(t):
    place = tuple(PLACE(t))
    up, cr, air = TALL(t), CROUCH(t), AIR(t)
    swell = 0.55 * pulse(t, 3.98, 0.28, 0.12, 0.6)
    if t < T_HOP:
        floor = 0.0
    elif t < T_ON:
        u = (t - T_HOP) / (T_ON - T_HOP)
        floor = BACK * u + 4 * 6.0 * u * (1 - u)
    else:
        floor = BACK + swell - 0.4 * pulse(t, T_ON, 0.07, 0.03, 0.22) + 1.4 * pulse(t, 4.86, 0.07, 0.0, 0.07)
    e = ss(0.0, 0.2, up)
    p = {}
    lean = 60.0 * up
    hm._body(p, dy=0.9 * up - 1.5 * cr - 0.05, dz=1.2 * up, pitch=-lean + 7.0 * cr - 14.0 * air, flex=4.0 * cr - 6.0 * air,
             about=hm.CENTRE[1] + (hm.z_of(9.6) - hm.CENTRE[1]) * e)
    p["neck"] = {"rotation": [18.0 * up + 6 * cr + 6.0 * LICK(t), -0.45 * YAW(t), 0.0]}
    p["head"] = {"rotation": [0.0] * 3}
    # the head: turned on the stage as asked, whatever its neck does
    yaw, pitch = place[2] + YAW(t), LOOK(t) + 4.0 * cr
    p["head"] = {"rotation": list(rot(mat_mul(transpose(H.turned(p, place, "neck")), facing(yaw, pitch, 0.06 * YAW(t)))))}
    set_ears(p, EAR_L(t), EAR_R(t))
    busy = 1.0 - ss(4.0, 4.1, t)
    hm._nose(p, math.sin(t * 22.0) * (0.35 + 0.3 * pulse(t, 0.6, 0.1, 0.5, 0.3)) * busy)
    lick = pulse(t, 3.76, 0.06, 0.2, 0.05)
    p["jaw"] = {"rotation": [6.0 * lick * (0.5 + 0.5 * math.sin(t * 40)), 0.0, 0.0]}
    p["tail"] = {"rotation": [10.0 * up + 16.0 * air + 8.0 * pulse(t, 0.62, 0.06, 0.05, 0.25), 0.0, 0.0]}
    for leg, (_, bones, _, toe) in hm.LEGS.items():
        hind = leg.startswith("hind")
        hm._leg(p, leg, 0.0, toe, heel=0.0)
        solved = [p[b]["rotation"][0] for b in bones]
        if hind:
            free = (24.0, 6.0, 44.0)
            w = air
        else:
            k = LICK(t) * (1.0 if leg.endswith("left") else 0.35)
            hung = mixv(PAWS, LICKING, k)
            w = max(ss(0.0, 0.3, up), air)
            free = hung if up > 0.02 else (-40.0, 14.0, 30.0)
        for b, a, f in zip(bones, solved, free):
            p[b] = {"rotation": [a + (f - a) * w, 0.0, 0.0]}
    r = p["root"]["position"]
    p["root"]["position"] = [r[0], r[1] + floor, r[2]]
    return p, place


# --- the hare in the air, in the ring, in the mouth (from 5.80) -----------------------------------------------------------
HOLD_AT = ("chest", [0.0, 6.0, -0.5])
LAND = 6.42
END, END_PL = hare_standing(UP)
_at0 = H.point(END, END_PL, *HOLD_AT)
_turn0 = H.turned(END, END_PL, "root")


def loose(**kw):
    ears = kw.pop("lr", None)
    p = H.loose(**kw)
    if ears:
        set_ears(p, *ears)
    return p


def trail(p, *legs, fore=((-66, -84, -80), (-52, -78, -74))):
    """The legs by the way each piece points (degrees from the belly's own down, + to the head): let go out behind; the front
    ones along the belly, so the jaw closes round them."""
    for leg, dirs in zip(("hind_left", "hind_right", "front_left", "front_right"), (*legs, *fore)):
        for bone, r in zip(hm.LEGS[leg][1], hm._turns(leg, dirs)):
            p[bone] = {"rotation": [r, 0.0, 0.0]}
    return p


JOINTS = {
    UP: END,
    5.9: loose(back=-8, neck=(-4, 0, 0), head=(-8, 0, 0), fore=(30, -60, 50), rear=(66, -6, 62), lr=([52, 0, 6, 10], [52, 0, 6, 10])),
    6.08: loose(back=8, neck=(10, 0, 0), head=(18, 0, 0), fore=(24, -66, 50), rear=(20, -24, 30), jaw=10, lr=([10, 0, 14, 0], [6, 0, 14, 0])),
    6.30: loose(back=4, neck=(12, 0, 0), head=(16, 0, 0), fore=(-10, -50, 40), rear=(-10, 10, 20), jaw=6, lr=([-14, 0, 10, 0], [-14, 0, 10, 0])),
    6.44: loose(back=26, neck=(40, 0, 0), head=(26, 0, 0), fore=(10, -50, 50), rear=(-40, 30, 20), jaw=14, lr=([24, 0, 6, 0], [20, 0, 6, 0])),
    6.62: loose(back=4, neck=(14, 0, 0), head=(22, 0, 0), fore=(10, -50, 50), rear=(-40, 30, 20), jaw=16, lr=([-4, 0, 6, 0], [-4, 0, 6, 0])),
    7.1: loose(back=6, neck=(20, 0, 0), head=(28, 0, 0), fore=(10, -50, 50), rear=(-40, 30, 20), jaw=8, lr=([0, 0, 8, 0], [0, 20, 2, 0])),
    8.0: loose(back=8, neck=(30, 0, 0), head=(30, 0, 8), fore=(14, -44, 44), rear=(-40, 30, 20), jaw=5, lr=([0, 0, 8, 0], [0, 20, 2, 0])),
    9.0: loose(back=8, neck=(28, 0, 0), head=(26, 0, 6), fore=(14, -44, 44), rear=(-40, 30, 20), jaw=5, lr=([0, 0, 8, 0], [0, 20, 2, 0])),
    9.16: trail(loose(back=2, neck=(26, 0, 0), head=(26, 0, 3), fore=(24, -34, 36)), (30, -20, -50), (36, -14, -44)),
    9.3: trail(loose(back=-4, neck=(24, 0, 0), head=(26, 0, 0), fore=(34, -24, 30)), (-14, -72, -50), (-8, -60, -40)),
    9.92: trail(loose(back=14, neck=(24, 0, 0), head=(16, 0, 0), fore=(10, -20, 20)), (-4, -64, -20), (12, -48, -4)),
    10.14: trail(loose(back=-10, neck=(4, 0, 0), head=(6, 0, 0), fore=(40, -30, 30)), (-84, -116, -124), (-66, -100, -108)),
    10.38: trail(loose(back=16, neck=(10, 0, 0), head=(10, 0, 0), fore=(40, -30, 30), jaw=8), (-20, -84, -58), (-2, -64, -36)),
    10.6: trail(loose(back=0, neck=(0, 0, 0), head=(0, 0, 0), fore=(60, -20, 30)), (-38, -104, -100), (-22, -90, -78)),
    10.96: trail(loose(back=0, neck=(0, 0, 0), head=(0, 0, 0), fore=(60, -20, 30)), (-50, -104, -100), (-36, -94, -84)),
    11.17: trail(loose(back=0, neck=(0, 0, 0), head=(0, 0, 0), fore=(60, -20, 30)), (-84, -94, -96), (-78, -86, -86)),
}
BONES = sorted({b for p in JOINTS.values() for b in p if b != "root"})
FREE = {b: turns({t: euler(p.get(b, {}).get("rotation", [0.0] * 3)) for t, p in JOINTS.items()}) for b in BONES
        if not b.startswith(("ear_", "nose", "whisker"))}
# the ears by hand after it is caught: the left falls at 7.25, the right turns to the far sound at 7.6 and sinks at 7.85
FALL_L = track({0: 0, 7.22: 0, 7.4: 1.0, 7.46: 0.93, 7.54: 1.0, LEN: 1.0})
FALL_R = track({0: 0, 7.86: 0, 8.2: 0.75, 8.36: 1.0, LEN: 1.0})
HARK = track({0: 0, 7.56: 0, 7.64: 1, 7.84: 1, 8.1: 0, LEN: 0})
EARS_UP = {5.80: ([40, 0, 8, 6], [40, 0, 8, 6]), 5.9: ([56, 0, 6, 12], [54, 0, 6, 12]), 6.1: ([12, 0, 14, 0], [8, 0, 14, 0]), 6.3: ([-16, 0, 10, -6], [-14, 0, 10, -6]),
           6.46: ([30, 0, 6, 10], [26, 0, 6, 10]), 6.62: ([-4, 0, 6, 0], [-4, 0, 6, 0]), 7.1: ([2, 0, 6, 0], [0, 20, 2, 0]), LEN: ([2, 0, 6, 0], [0, 20, 2, 0])}
E_L, E_R = track({t: v[0] for t, v in EARS_UP.items()}), track({t: v[1] for t, v in EARS_UP.items()})
MID = [RING[0], 11.0, RING[1]]
FLY = track({UP: _at0, 5.9: [_at0[0] - 1.0, 25.0, _at0[2] + 0.4], 6.1: [2.0, 32.0, -6.4], 6.28: [-0.8, 25.5, -5.0], LAND: [-2.4, 11.0, -4.0], 6.48: [*MID[:1], 8.4, MID[2]],
             6.62: [MID[0], 10.2, MID[2]], 6.76: [MID[0], 11.0, MID[2]], 7.1: [MID[0], 9.8, MID[2]], 7.4: [MID[0], 9.5, MID[2]], 7.54: [MID[0], 10.4, MID[2]],
             8.0: [MID[0], 9.3, MID[2]], 8.4: [MID[0], 9.0, MID[2]], LEN: [MID[0], 9.0, MID[2]]})
SPIN = turns({UP: _turn0, 5.92: facing(238, -48, 0), 6.1: facing(196, -22, 0), 6.3: facing(182, -46, 0), LAND: facing(180, -72, 0), 6.55: facing(180, -78, 0), 7.1: facing(180, -88, 0), 7.45: facing(180, -88, 0),
              8.0: facing(180, -76, 0), LEN: facing(180, -76, 0)})
STARE = track({UP: [PLACE(UP)[2] + YAW(UP), LOOK(UP) + 4.0 * CROUCH(UP)], 5.9: [318, 16], 6.0: [280, 24], 6.16: [215, 10], LEN: [215, 10]})
T_TAKE = 9.02                                                          # from here the mouth has it by the head
# how it hangs: its body's pitch in the world (-90 straight down from the mouth, 0 level out of it, +90 over it)
HANG = track({T_TAKE: -76, 9.2: -72, 9.4: -88, 9.6: -74, 9.78: -80, 9.96: -92, 10.06: -46, 10.16: 26, 10.24: 70, 10.32: 86, 10.46: 74, 10.56: 62, LEN: 62})


def _held(t):
    """The hare flown, or in the ring: its pose, its middle's place and its turn."""
    p = {b: {"rotation": list(rot(f(t)))} for b, f in FREE.items()}
    fl, fr = FALL_L(t), FALL_R(t)
    left = mixv(E_L(t), [128, 0, 24, 28], fl)
    right = mixv([a + b * HARK(t) for a, b in zip(E_R(t), (-8, 34, 0, 0))], [118, 0, 30, 26], fr)
    set_ears(p, left, right)
    kick = sum(pulse(t, a, 0.05, 0.03, 0.16) * k for a, k in ((6.62, 1.0), (6.86, 0.8), (7.14, 0.45)))
    for leg in ("left", "right"):
        r = p[f"front_upper_{leg}"]["rotation"]
        r[0] += 30 * kick * (1 if leg == "left" else -0.6)
        r = p[f"thigh_{leg}"]["rotation"]                              # its legs run on nothing
        r[0] += 34 * pulse(t, 5.94, 0.1, 0.24, 0.1) * math.sin(t * 42.0 + (0 if leg == "left" else math.pi))
    p["head"]["rotation"][0] -= 10 * kick
    hm._nose(p, 0.0)
    return p, FLY(t), SPIN(t)


def hare_after(t):
    p, at, turn = _held(t)
    place = tuple(PLACE(LEN))
    hold = HOLD_AT
    if t > T_TAKE:
        q, m = S.mouth(python_pose(t), O, back=0.0, up=-0.4)
        w = ss(T_TAKE, T_TAKE + 0.14, t)
        along = mat_mul(m, mat_mul(euler([0, 180, 0]), euler([-0.36 * JAW(t), 0, 0])))
        # it hangs and flies by its own weight; caught, it lies along the throat, whatever the head does
        turn = hk.qmat(hk.slerp(hk.quat(facing(180, HANG(t), 0)), hk.quat(along), ss(10.5, 10.62, t)))
        # its head lies along the mouth, whatever way its body hangs
        p["root"] = {"position": [0.0] * 3, "rotation": list(rot(mat_mul(transpose(H.facing(place)), turn)))}
        want = mat_mul(transpose(H.turned(p, place, "neck")), along)
        p["head"]["rotation"] = list(rot(hk.qmat(hk.slerp(hk.quat(euler(p["head"]["rotation"])), hk.quat(want), w))))
        p0 = _held(t)[0]
        H.set(p0, place, FLY(t), SPIN(t), hold=HOLD_AT)
        nose = ("head", [0.0, 7.4, -6.2])
        d = DEEP(t)
        dn = math.tan(math.radians(0.36 * JAW(t)))
        inn = vadd(q, mat_vec(m, [0.0, -dn * max(0.0, 9.0 - d) + 1.5 * ss(6.0, 10.6, d) + 2.3 * ss(11.0, 16.0, d) * (0.25 + 0.75 * ss(17.0, 42.0, JAW(t))), d]))
        at, hold = mixv(H.point(p0, place, *nose), inn, w), nose
        lie = {"head": -4.0, "neck": 0.0, "front_upper_left": 0.0, "front_upper_right": 0.0, "chest": -2.0, "hips": -1.0}
        for b, back in lie.items():
            k = 1.0 - 0.97 * ss(13.0, 18.0, d - back)
            p.setdefault(b, {})["scale"] = [k] * 3
        for leg in ("left", "right"):                                  # its long feet go last, at their full size
            p[f"thigh_{leg}"]["scale"] = [(1.0 - 0.97 * ss(24.0, 28.0, d)) / k] * 3
        for b in ("ear_left", "ear_right"):                            # its ears are in the mouth with its head
            p[b]["scale"] = [1.0 - 0.97 * ss(6.6, 9.4, d)] * 3
    H.set(p, place, at, turn, hold=hold)
    if t < 6.16:                                                       # going up, it keeps its eyes on the snake a moment
        want = mat_mul(transpose(H.turned(p, place, "neck")), facing(*STARE(t), 0.0))
        p["head"]["rotation"] = list(rot(hk.qmat(hk.slerp(hk.quat(want), hk.quat(euler(p["head"]["rotation"])), ss(5.94, 6.16, t)))))
    return p, place


def hare_state(t):
    return hare_standing(t) if t < UP else hare_after(t)


# --- looking ------------------------------------------------------------------------------------------------------------
def hare_boxes(t):
    if t >= GONE:
        return [(b, [[0.0, -40.0, 0.0]] * 8, c) for b, _, c in H.boxes(*hare_state(1.0))]
    return H.boxes(*hare_state(t))


def actors():
    return [hf.Actor(S.name, lambda t: S.boxes(python_pose(t), O)), hf.Actor(H.name, hare_boxes)]


EYE = track({0: [0, 7, -20], 1.3: [0, 9, -18], 2.6: [-1, 13, -21], 4.6: [-1, 14, -19], 5.6: [-1, 14, -17], 6.0: [-2, 19, -10], 6.7: [-3, 11, -1], 8.2: [-3, 13, 0],
             9.8: [-3, 22, -1], 10.2: [-3, 27, -2], 11.5: [-3, 24, -3], 12.6: [-3, 12, -8], 14.0: [-1, 7, -31], LEN: [-1, 7, -31]})
WIDE_AT = track({0: 30, 1.4: 29, 2.6: 33, 4.6: 31, 5.6: 30, 6.1: 33, 6.8: 27, 8.4: 28, 9.7: 38, 10.2: 45, 11.5: 43, 12.6: 40, 14.0: 46, LEN: 46})
CAM = {"tail": (0.85, 0.42, 0.45), "far": (-0.8, 0.4, 0.4), "chin": (-0.4, 0.0, -0.9), "other": (0.95, 0.05, -0.2)}


def check():
    rows = [(round(k / 20, 2), S.boxes(python_pose(k / 20), O), hare_boxes(k / 20)) for k in range(int(LEN * 20) + 1)]
    worst = {}
    for t, (d, low) in hk.depths(rows).items():
        for pair, v in d.items():
            if v > 1.0:
                worst.setdefault(pair, []).append((t, round(v, 1)))
        c = S.crowding(python_lay(t))
        if c:
            print(f"{t:5.2f} the snake in itself", c[:4])
        if low[0][0] < -0.6 or (t < GONE and low[1][0] < -0.6):
            print(f"{t:5.2f} in the ground", low)
    for pair, v in sorted(worst.items(), key=lambda kv: kv[1][0]):
        print(pair, f"{v[0][0]} - {v[-1][0]}: {len(v)} ticks, most {max(v, key=lambda q: q[1])}")


# --- the game's files ---------------------------------------------------------------------------------------------------
CLIP_A, CLIP_B = "hunt_python_hare", "caught_python_hare"
MOUTH = ["head", "jaw", "tongue_base", "tongue_fork", "tongue_tip_left", "tongue_tip_right", "neck_1", "neck_2", "body_1", "body_2"]
SPEC = {
    "about": "The Lookout (tools/python_hare_duet.py): a hare hears something far off and hops up on a log to look out for it; the log is "
             "the python. Its head comes round behind the hare; nose to nose; the hare leaps straight up, the strike goes under it and "
             "lays the neck in a loop, and the hare comes down into the loop. Held, taken head first, lifted, swallowed.",
    "partner": "scrub_hare", "clip_a": CLIP_A, "clip_b": CLIP_B, "size_a": 1.0, "size_b": 1.0, "arena_radius": 72.0, "ground": "bodies",
    "water_ok": False, "entry_clip_a": "idle", "entry_clip_b": "idle", "exit_clip_a": "idle", "consume_b": True, "consume_t": GONE,
    "engulf_window": [8.9, 11.6], "engulf_bones": MOUTH, "soft_bones": [],
    "beats": [{"t": t, "name": n, "kind": "event"} for t, n in
              ((0.55, "far_sound"), (1.62, "hop_on"), (4.0, "log_breathes"), (5.0, "nose_to_nose"), (5.8, "leap"), (5.85, "strike"),
               (6.42, "loop_shuts"), (7.86, "hare_limp"), (9.02, "mouth_takes"), (10.55, "catch"), (10.9, "gulp"), (GONE, "swallow_complete"))],
}


def clips():
    n = round(LEN * RATE)
    a, b = [], []
    for k in range(n + 1):
        t = k / RATE
        a.append(python_pose(t))
        b.append(hare_state(min(t, GONE - 0.001))[0])
    path = {k: hare_state(min(k / 20, GONE - 0.001))[1] for k in range(round(LEN * 20) + 1)}
    return (hk.thin(hk.bake(LEN, a, lambda t: O, RATE), deg=0.02), hk.thin(hk.bake(LEN, b, lambda t: path[round(t * 20)], RATE)))


def export():
    ca, cb = clips()
    plan = json.loads((hk.ASSETS / f"body_plans/{S.name}.json").read_text(encoding="utf-8"))
    hk.write_duet(S, H, "python_eat_hare", ca, cb, SPEC, plan["duets"]["about"])
    f = hk.ASSETS / f"body_plans/{H.name}.json"                       # its feet are off the ground on purpose
    raw = f.read_text(encoding="utf-8")
    hare = json.loads(raw)
    hare["checks"]["feet_up_ok"][CLIP_B] = "*"
    hk.write_as(f, raw, hare)
    import duets
    duets.main(["write", S.name])


def main():
    a = sys.argv[1:] or ["check"]
    if a[0] == "check":
        check()
    elif a[0] == "export":
        export()
    elif a[0] == "board":
        ts = [float(v) for v in a[2].split(",")]
        cams = [CAM.get(c, c) for c in (a[3] if len(a) > 3 else "side,tail").split(",")]
        wide = float(a[5]) if len(a) > 5 else WIDE_AT
        eye = [float(v) for v in a[6].split(",")] if len(a) > 6 else EYE
        clip_board(actors(), ts, a[1], eye, wide, cams=cams, black=len(a) > 4 and a[4] == "black", cols=5, cell=(480, 350))
    elif a[0] == "film":
        cams = [CAM.get(c, c) for c in (a[2] if len(a) > 2 else "side").split(",")]
        film(actors(), float(a[5]) if len(a) > 5 else LEN, a[1], EYE, WIDE_AT, cam=cams, slow=float(a[3]) if len(a) > 3 else 1, start=float(a[4]) if len(a) > 4 else 0.0)


if __name__ == "__main__":
    main()
