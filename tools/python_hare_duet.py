"""The Freeze: the African rock python takes a scrub hare (2026-12-22, one duet, two clips; docs/plans/python-hunt.md).

What normally happens, and nothing else (the user on the first story, a hare that climbed the snake: "unrealistic and rare").
The snake lies beside the way the hare comes. Holding still is the hare's one answer to fear, and the snake is better at it.

  0.00  the python lies in its idle; the hare hops in and feeds just off its snout, its back to it
  1.45  the hare's head is down, and the snake's neck draws back a little; 2.4 the hare looks up: the snake is a log
  3.25  down again, and it draws back all the way
  4.05  one ear turns. The hare looks up, drops flat, ears back, and freezes. Nobody moves for almost a second
  5.50  nothing. The ears come up, one more bite; the snake draws back the last bit
  6.06  the strike: teeth in the nape at 6.16, and in the same movement it is dragged back and the coil is round it
  6.80  it kicks, less each time; each time it stops, the coil shuts: 7.1, 7.6, 8.2. One ear falls, the other, the legs
  9.10  the coil loosens, the teeth let go, it slumps to the ground; the head goes round to its nose, the tongue first
 10.86  head first, flat on the ground, in eight pulls, two of them big, the long feet last; 13.55 gone (consume_b)
 13.70  the head turns out and the body follows; it lies straight with the lump in it. One breath, the tongue. A log

python tools/python_hare_duet.py export            the clips, the body plan's duet, the duet table
python tools/python_hare_duet.py board out.png t,t,t [cams] [black] [wide] [x,y,z]      moments, from the maker (no files)
python tools/python_hare_duet.py film out.mp4 [cam,cam] [slow] [from] [to]
python tools/python_hare_duet.py check             bodies in each other and in the ground, by the maker's own sums
"""
import json
import math
import sys
from functools import lru_cache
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

LEN, GONE = 16.2, 13.55
RATE = 40
S, H = Snake(), Hare()
O = (0.0, 0.0, 0.0)
REST = S.moved(S.idle, 29)
LINE = [[p[0], p[2]] for p in S.joints(S.idle)]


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


BITE, T_LET = 6.16, 9.26                                               # the teeth in; the teeth out
C = (-5.0, -40.0)                                                     # where it is held
AX = -8.4                                                             # the line the hare lies on to be eaten


def ahead(sp, dx, dz):
    j, x, z = sp["at"]
    return {**sp, "at": (j, x + dx, z + dz)}


def path(pts, lift, start=0.0):
    return S.moved(S.along(through(pts), lift, start), 29)


GROUND = [(20, 1.2), (34, 0), (128, 0)]
READY = lay([[-6.4, -60], [-6.4, -47], [-9.8, -42], [-11.5, -36], [-6, -32], [0.5, -33], [4.5, -28]], 10, [(0, 3.4), (11, 3.8), (22, 2.0), (34, 0), (128, 0)])
HALF = S.blend(REST, READY, 0.5)
HALF["y"] = [0.62 * v for v in READY["y"]]
READY2 = S.blend(HALF, READY, 1.22)
STRIKE = ahead(lay([[-6.2, -90], [-6.3, -60], [-6.2, -45], [-5.2, -36]], 9, [(0, 6.4), (11, 5.8), (24, 3.0), (38, 0), (128, 0)]), 0.0, -14.5)
back = [[1.5, -8], [4.0, -2], [2.0, 6], [-3, 14], [-5, 22], [-3, 31], [1, 40], [4, 50], [5, 62], [4, 80]]


def held(r, up):
    """The one coil round it, r px from its middle to the body's own; the head over it, up px lower than in the first hold."""
    g = r - 7.6
    return path([[C[0] + 1.2, C[1] - 4], [C[0] + 1.4, C[1] + 6], [C[0] + 0.4, C[1] + 11.5 + 0.6 * g], [C[0] - 3.4 - 0.4 * g, C[1] + 13 + g], [C[0] - 7.0 - g, C[1] + 9.5 + 0.6 * g],
                 *ring(C, r, 180, 380, 25)[1:], *back], [(0, 11.0 - up), (10.5, 11.4 - up), (18, 9.8 - 0.7 * up), (27, 5.4), (37, 1.4), (44, 0), (128, 0)])


HOLD, HOLD2, HOLD3, HOLD4 = held(9.6, 0.0), held(8.8, 0.9), held(8.4, 1.5), held(8.2, 1.8)
SET = path([[-4.0, -39.5], [-4.0, -32], [-5.5, -26], [-10, -22.6], [-15.2, -26], [-17, -36], [-14.4, -45.5], [-6.5, -51.5], [1, -48.5], [4.8, -41], [4.6, -30], [3.4, -18], *back],
           [(0, 7.4), (10.5, 7.8), (18, 7.6), (26, 4.6), (36, 0), (128, 0)])
OPEN_PTS = [[AX, C[1] - 8], [AX, C[1] - 17.5], [AX + 3.0, C[1] - 23.5], [AX + 9, C[1] - 25.5], [AX + 15.6, C[1] - 22], [AX + 17.6, C[1] - 14], [AX + 16.4, C[1] - 4],
            [C[0] + 9.2, C[1] + 8], [C[0] + 4, C[1] + 17], [C[0] + 1, C[1] + 27], [-1.5, 0], [0, 12], [2, 26], [3, 60]]
NEAR = 43.6                                                            # where along that line the snout waits: just off its nose
LOW = [(0, 1.6), (10.5, 1.6), (20, 0.6), (30, 0), (128, 0)]
OPEN = path([[AX, C[1] + 40], *OPEN_PTS], LOW, start=NEAR)


def eaten(d, g=0.0):
    """Over the hare by d px: the whole snake slides along its own line; its head up by g, the lower jaw under the hare."""
    return path([[AX, C[1] + 40], *OPEN_PTS], [(0, 1.6 + g), (10.5, 1.6 + 0.9 * g), (19, 0.6 + 0.4 * g), (30, 0), (128, 0)], start=NEAR - d)


# how far the lips have gone over it, from its nose: slow pulls, no two alike
PULLS = [(10.86, 0.24, 2.4), (11.18, 0.18, 0.9), (11.42, 0.32, 4.3), (11.98, 0.18, 0.7), (12.2, 0.2, 1.4), (12.44, 0.32, 3.7), (12.98, 0.18, 1.0), (13.2, 0.32, 2.2)]


def over(t):
    return sum(px * mk.ease(clamp((t - t0) / dt)) for t0, dt, px in PULLS)


DONE = eaten(over(LEN))
TIP = S.joints(DONE)[29]
END = (0.0, TIP[2] - S.joints(S.idle)[29][2] + 5.0, 0.0)               # where its root is when it lies straight again
LAST = ahead(REST, END[0], END[1])

# (from, to, laying, how much of the time the wave takes from the head back (0 all at once; - from the body forward), over px)
LAY = [
    (1.45, 2.2, HALF, 0.1, 60), (3.25, 3.95, READY, 0.1, 60), (5.84, 6.04, READY2, 0.0, 60), (6.06, 6.19, STRIKE, -0.15, 60), (6.2, 6.68, HOLD, 0.45, 80),
    (7.1, 7.26, HOLD2, 0.2, 60), (7.6, 7.78, HOLD3, 0.2, 60), (8.22, 8.46, HOLD4, 0.2, 60), (9.1, 9.56, SET, -0.2, 50), (9.52, 10.76, OPEN, 0.05, 60),
]
T_EAT, T_OUT, OUT = 10.8, 13.7, 1.95
LIFTS = [(6.14, 6.6, 8.0, 0.0, 17.0), (9.6, 10.5, 4.0, 0.0, 20.0), (6.62, 6.84, -1.3, 4.0, 24.0)]                                 # (from, to, px, about s, wide): carried over what lies there


def ease_long(u, a=0.18):
    """Starts and stops softly, and goes at one speed between: a heavy thing on a long way."""
    v = 1.0 / (1.0 - a)
    return v * u * u / (2 * a) if u < a else 1.0 - v * (1 - u) ** 2 / (2 * a) if u > 1 - a else v * (u - a / 2)


def go(out, sp, w):
    n = 360.0 * round((out["yaw"][28] - sp["yaw"][28]) / 360.0)
    f = w(128.0)
    return {"yaw": [a + (b + n - a) * w(S.s[k]) for k, (a, b) in enumerate(zip(out["yaw"], sp["yaw"]))],
            "y": [a + (b - a) * w(S.s[j]) for j, (a, b) in enumerate(zip(out["y"], sp["y"]))],
            "at": (29, *[out["at"][i] + (sp["at"][i] - out["at"][i]) * f for i in (1, 2)])}


def python_lay(t):
    out = REST
    if t < T_EAT:
        for t0, t1, sp, wave, over_px in LAY:
            if t <= t0:
                continue

            def w(s, t0=t0, t1=t1, wave=wave, over_px=over_px):
                f = clamp(s / over_px)
                late = f * wave if wave >= 0 else (1.0 - f) * -wave
                u = clamp(((t - t0) / (t1 - t0) - late) / (1.0 - abs(wave)))
                return mk.ease(u) if sp is not OPEN else 0.25 * mk.ease(u) + 0.75 * ease_long(u)
            out = go(out, sp, w)
        for t0, t1, px, s0, wide in LIFTS:
            u = clamp((t - t0) / (t1 - t0))
            if 0 < u < 1:
                h = px * math.sin(math.pi * u) ** 2
                out = {**out, "y": [y + h * math.exp(-((s - s0) / wide) ** 2) for y, s in zip(out["y"], S.s)]}
        return out
    out = eaten(over(t), 0.075 * JAW(t) - 0.9 * (ss(12.6, 12.95, t) - ss(13.5, 13.7, t)))
    if t > T_OUT:
        # the head turns out and leads; the bend runs back through the body behind it
        x = (t - T_OUT) / OUT
        out = go(out, LAST, lambda s: mk.ease(clamp((x - 0.42 * clamp(s / 64.0)) / 0.58)))
    return out


def python_place(t):
    e = ss(BITE, 15.2, t)
    return (END[0] * e, END[1] * e, 0.0)


JAW = track({0: 0, 6.05: 0, 6.13: 56, 6.17: 46, 6.32: 42, 6.42: 24, 9.16: 24, 9.28: 38, 9.5: 6, 9.62: 0, 10.77: 0, LEN: 0} | {10.88: 36} |
            {t0 + f * dt: v for t0, dt, _ in PULLS[1:-1] for f, v in ((0.0, 23 - 6 * (t0 > 12.6)), (0.5, 35 - 11 * (t0 > 12.6)), (1.15, 23 - 6 * (t0 > 12.3)))} | {13.34: 22, 13.5: 12, 13.66: 0})
PITCH = track({0: 0, 1.45: 0, 2.2: 3, 6.05: 4, 6.13: -16, 6.2: 6, 6.7: 8, 9.1: 8, 9.28: 3, 9.7: 0, 10.2: 8, 10.6: 6, 10.84: -10, 11.2: -6, 13.4: -8, 13.6: 0, LEN: 0})
SIDE = track({0: 0, 10.8: 0} | {t0 + 0.6 * dt: (5 if i % 2 else -7) for i, (t0, dt, _) in enumerate(PULLS)} | {13.6: 0, LEN: 0})
LUMP = track({0: 9.0, 11.4: 9.0, 12.1: 13.0, 12.9: 17.0, 13.5: 22.0, 13.9: 29.0, 14.15: 31.0, 14.6: 42.0, 14.85: 43.5, 15.4: 57.0, LEN: 57.0})
EYES = track({0: 0, 1.4: 0, 2.0: 0.6, 5.9: 0.8, 6.3: 1.0, 8.0: 0.4, 13.5: 0.3, 15.0: 0, LEN: 0})
FLICKS = [(9.74, 0.3), (10.4, 0.3), (14.5, 0.3), (15.62, 0.36)]
SQUEEZE = [(7.12, 0.14, 0.2, 0.35, 0.16), (7.62, 0.16, 0.3, 0.4, 0.18), (8.24, 0.24, 0.4, 0.45, 0.16)]


def python_state(t):
    sp = python_lay(t)
    grown, low = ss(11.4, 13.1, t), ss(30.0, 52.0, LUMP(t))
    fat = [(LUMP(t), (0.44 + 0.02 * low) * grown, 15.0 + 1.5 * low)] if grown > 0 else []
    settle = 0.0
    if settle:
        sp = {**sp, "yaw": [y + settle * math.exp(-s / 16.0) for y, s in zip(sp["yaw"], S.s)]}
    k = kick(t)
    if k > 0.01:                                                       # its kicks shake the coil and the neck that holds it
        sp = {**sp, "yaw": [y + 5.0 * k * math.sin(t * 40.0 - s / 7.0) * math.exp(-((s - 20.0) / 22.0) ** 2) for y, s in zip(sp["yaw"], S.s)]}
    squeeze = sum(k * pulse(t, a, u, h, d) for a, u, h, d, k in SQUEEZE)
    calm = 1.0 - 0.8 * (ss(4.0, 4.3, t) - ss(6.0, 6.1, t))             # it holds its breath
    ts = max((pulse(t, a, 0.07, max(0.02, d - 0.16), 0.09) for a, d in FLICKS), default=0.0)

    def breath(s):
        slow = 0.05 * math.sin(2 * math.pi * t / 3.6) * calm + 0.14 * pulse(t, 15.5, 0.3, 0.05, 0.35)
        return slow * math.exp(-((s - 58.0) / 26.0) ** 2) + squeeze * math.exp(-((s - 34.0 - 26.0 * ((t * 1.6) % 1.0)) / 9.0) ** 2)
    if fat:
        up = S.lift_fat(sp, fat)
        sp = {**sp, "y": [y + (u - y) * clamp(1.0 - (y - 3.0) / 7.0) for y, u in zip(sp["y"], up["y"])]}
    return sp, dict(jaw=JAW(t), pitch=PITCH(t), roll=SIDE(t), eyes=EYES(t), brow=7.0 * (ss(5.9, 6.1, t) - ss(6.6, 7.2, t)), tongue=ts, dip=(26.0 if t > 14.3 else 9.0) * math.sin(t * 34.0) - (0 if t > 14.3 else 7),
                    fat=fat, breath=breath)


@lru_cache(maxsize=64)
def python_pose(t):
    sp, kw = python_state(t)
    return S.pose(sp, python_place(t), **kw)


# --- the hare on its feet (to the bite) ---------------------------------------------------------------------------------
T_HOP, T_SIT = 0.3, 1.0
SPOT, FACE = [-6.4, -75.5], 24.0
FROM = [-22.2, -87.1]                                                  # one hop of its own away
_yaw0 = math.degrees(math.atan2(SPOT[0] - FROM[0], -(SPOT[1] - FROM[1])))
PLACE = track({0: [*FROM, _yaw0], T_HOP: [*FROM, _yaw0], T_SIT: [*SPOT, _yaw0], 1.12: [*SPOT, _yaw0], 1.36: [*SPOT, FACE], LEN: [*SPOT, FACE]})
DOWN = track({0: 0, 1.3: 0, 1.52: 1, 2.26: 1, 2.42: 0, 3.02: 0, 3.22: 1, 4.05: 1, 4.2: 0, 5.72: 0, 5.92: 1, LEN: 1})
LOWER = track({0: 0, 4.4: 0, 4.54: 0.9, 5.45: 1.0, 5.72: 0.1, LEN: 0.1})        # the freeze: up, a look, and flat on the ground
START = track({0: 0, 6.09: 0, 6.16: 1, LEN: 1})
YAW = track({0: 0, 2.26: 0, 2.42: 22, 2.95: 22, 3.1: 0, 4.1: 0, 4.2: 16, 5.6: 16, 5.8: 0, LEN: 0})
NIPS = [1.62, 1.86, 2.1, 3.34, 3.6, 3.86, 5.97]
EAR_L = track({0: [4, 10], 0.4: [38, 0], 0.9: [38, 0], 1.1: [0, 14], 1.5: [24, 8], 2.26: [24, 14], 2.42: [-4, 28], 3.0: [-2, 10], 3.25: [24, 6], 4.1: [24, 8], 4.2: [-10, 6],
               4.4: [-8, 6], 4.56: [78, 0], 5.45: [82, 0], 5.62: [10, 16], 5.95: [24, 8], 6.09: [24, 8], 6.16: [54, 0], LEN: [54, 0]})
EAR_R = track({0: [4, 12], 0.4: [40, 0], 0.9: [40, 0], 1.14: [0, 14], 1.5: [24, 4], 2.26: [24, 10], 2.44: [-4, 24], 3.0: [0, 30], 3.25: [24, 4], 4.0: [24, 4], 4.09: [12, -80],
               4.4: [12, -84], 4.6: [76, -20], 5.45: [82, -10], 5.66: [12, 10], 5.95: [24, 4], 6.09: [24, 4], 6.16: [54, 0], LEN: [54, 0]})


def set_ears(p, left, right):
    for side, s, (b, t, l, f) in (("left", 1, left), ("right", -1, right)):
        p[f"ear_{side}"] = {"rotation": [-float(b), float(s * t), float(s * l)]}
        p[f"ear_{side}_tip"] = {"rotation": [-float(f), 0.0, 0.0]}


def hare_standing(t):
    place = tuple(PLACE(t))
    if T_HOP < t < T_SIT:
        u = (t - T_HOP) / (T_SIT - T_HOP)
        w = min(ss(0.0, 0.12, u), 1 - ss(0.76, 1.0, u))
        p = hm._bound(u, hm.HOP)
        q = _fed(t)
        for b in set(p) | set(q):
            a, c = p.get(b, {}), q.get(b, {})
            p[b] = {k: [x + (y - x) * w for x, y in zip(c.get(k, [0.0] * 3), a.get(k, [0.0] * 3))] for k in ("rotation", "position") if k in a or k in c}
        return p, place
    p = _fed(t)
    if 1.12 < t < 1.36:                                                # it turns in one small hop
        p["root"] = {**p.get("root", {}), "position": vadd(p.get("root", {}).get("position", [0.0] * 3), [0.0, 1.6 * math.sin(math.pi * (t - 1.12) / 0.24), 0.0])}
    return p, place


def _fed(t):
    g, low, go_ = DOWN(t), LOWER(t), START(t)
    bite = sum(pulse(t, n, 0.07, 0.03, 0.08) for n in NIPS) * g
    tug = sum(pulse(t, n + 0.11, 0.06, 0.02, 0.12) for n in NIPS) * g
    still = ss(4.16, 4.26, t) - ss(5.5, 5.56, t)
    up = 1.0 - g
    p = {}
    hm._body(p, dy=-0.8 * g - 2.1 * low + 0.9 * go_, dz=-1.1 * g, pitch=28.0 * g + 7.0 * low - 13.0 * go_, flex=4.0 * g + 2.0 * low, about=hm.CENTRE[1] + (hm.z_of(10.0) - hm.CENTRE[1]) * g)
    p["neck"] = {"rotation": [-4.0 * up - 1.5 * tug + 16.0 * low * up, 0.4 * YAW(t), 0.0]}
    p["head"] = {"rotation": [24.0 * g - 4.0 * up + 5.0 * bite - 4.0 * tug - 10.0 * low * up, 0.6 * YAW(t), 0.0]}
    chew = up * (ss(2.4, 2.5, t) - ss(2.9, 3.05, t))
    p["jaw"] = {"rotation": [7.0 * bite + 3.5 * chew * (0.5 + 0.5 * math.sin(t * 38.0)) + 14.0 * go_, 0.0, 0.0]}
    l, r = EAR_L(t), EAR_R(t)
    set_ears(p, [l[0], l[1], 3, 0], [r[0], r[1], 3, 0])
    hm._nose(p, math.sin(t * 24.0) * (0.35 + 0.35 * up) * (1.0 - still))
    p["tail"] = {"rotation": [-3.0 * g + 14.0 * pulse(t, 5.56, 0.05, 0.02, 0.12), 0.0, 0.0]}
    hm._stand(p, front=-0.5 * g)
    return p


# --- the hare held, dropped and eaten (from the bite) ---------------------------------------------------------------------
NAPE = ("chest", [0.0, 7.0, 0.2])
MID = ("hips", [0.0, 4.6, 2.0])
_p1, _pl1 = hare_standing(BITE)


def loose(**kw):
    ears = kw.pop("lr", None)
    p = H.loose(**kw)
    if ears:
        set_ears(p, *ears)
    return p


def trail(p, *legs, fore=((-66, -84, -80), (-52, -78, -74))):
    """The legs by the way each piece points (degrees from the belly's own down, + to the head)."""
    for leg, dirs in zip(("hind_left", "hind_right", "front_left", "front_right"), (*legs, *fore)):
        for bone, r in zip(hm.LEGS[leg][1], hm._turns(leg, dirs)):
            p[bone] = {"rotation": [r, 0.0, 0.0]}
    return p


UPL, UPR = (74, 52, 88), (62, 40, 76)                                  # its long feet up before it, out of the ring
JOINTS = {
    BITE: _p1,
    6.2: trail(loose(back=-4, neck=(-6, 0, 0), head=(-4, 0, 0), jaw=16), (62, -66, 26), (70, -58, 34)),
    6.36: trail(loose(back=-10, neck=(-10, 0, 0), head=(-6, 0, 0), jaw=16), (66, -60, 34), (74, -50, 42)),
    6.5: trail(loose(back=16, neck=(10, 0, 0), head=(12, 0, 0), jaw=12), (60, 30, 80), (40, 16, 60), fore=((30, 0, 40), (54, 20, 60))),
    6.76: trail(loose(back=20, neck=(18, 0, 0), head=(30, 0, 0), jaw=10), UPL, UPR, fore=((40, 10, 60), (54, 24, 70))),
    8.3: trail(loose(back=20, neck=(20, 0, 0), head=(34, 0, 0), jaw=6), UPL, UPR, fore=((34, 0, 40), (44, 10, 50))),
    8.55: trail(loose(back=20, neck=(20, 0, 0), head=(34, 0, 0), jaw=6), UPL, UPR, fore=((34, 0, 40), (44, 10, 50))),
    8.8: trail(loose(back=24, neck=(32, 0, 0), head=(48, 0, 10), jaw=5), (58, 32, 40), (48, 24, 32), fore=((26, 0, 14), (34, 6, 22))),
    8.88: trail(loose(back=24, neck=(30, 0, 0), head=(45, 0, 9), jaw=5), (62, 40, 54), (52, 32, 46), fore=((28, 4, 20), (36, 10, 28))),
    9.0: trail(loose(back=24, neck=(32, 0, 0), head=(48, 0, 10), jaw=5), (58, 34, 42), (48, 26, 34), fore=((26, 0, 14), (34, 6, 22))),
    9.15: trail(loose(back=24, neck=(34, 0, 0), head=(50, 0, 10), jaw=5), (64, 36, 48), (54, 28, 40), fore=((34, 0, 22), (42, 6, 30))),
    9.45: trail(loose(back=20, neck=(40, 0, 0), head=(46, 0, 8), jaw=4), (34, -88, -10), (30, -96, -30), fore=((-10, -50, -34), (0, -46, -26))),
    9.8: trail(loose(back=6, neck=(14, 0, 0), head=(14, 0, 0), jaw=3), (-46, -82, -72), (-36, -76, -62), fore=((-24, -56, -44), (-6, -40, -26))),
    10.3: trail(loose(back=2, neck=(8, 0, 0), head=(6, 0, 0), jaw=3), (-40, -76, -60), (-24, -62, -44), fore=((-24, -56, -44), (-6, -40, -26))),
    11.7: trail(loose(back=0, neck=(4, 0, 0), head=(4, 0, 0)), (-52, -84, -78), (-40, -74, -66), fore=((-30, -60, -50), (-14, -46, -34))),
    12.9: trail(loose(back=0, neck=(0, 0, 0), head=(0, 0, 0)), (-76, -92, -92), (-70, -86, -86), fore=((-70, -86, -84), (-60, -80, -76))),
}
for _t in (6.2, 6.36):                                                 # its front legs stay folded as it is snatched
    JOINTS[_t].update({b: _p1[b] for b in _p1 if b.startswith("front_")})
BONES = sorted({b for p in JOINTS.values() for b in p if b != "root"})
FREE = {b: turns({t: euler(p.get(b, {}).get("rotation", [0.0] * 3)) for t, p in JOINTS.items()}) for b in BONES
        if not b.startswith(("ear_", "nose", "whisker"))}
FALL_L = track({0: 0, 7.7: 0, 7.88: 1.0, 7.95: 0.93, 8.03: 1.0, LEN: 1.0})
FALL_R = track({0: 0, 8.36: 0, 8.7: 0.75, 8.86: 1.0, LEN: 1.0})
E_L = track({BITE: [54, 0, 3, 0], 6.3: [20, 0, 16, 14], 6.6: [44, 0, 8, 6], 6.9: [10, 0, 8, 0], 8.2: [14, 0, 8, 0], LEN: [14, 0, 8, 0]})
E_R = track({BITE: [54, 0, 3, 0], 6.3: [16, 0, 16, 14], 6.6: [40, 0, 8, 6], 6.9: [6, 10, 6, 0], 8.0: [6, 10, 6, 0], 8.12: [0, 34, 2, 0], 8.36: [4, 34, 2, 0], LEN: [4, 34, 2, 0]})
KICKS = [(6.84, 1.3), (6.98, 1.2), (7.38, 1.0), (7.5, 0.7), (8.0, 0.45)]
JOLTS = [(6.7, 0.6), (7.13, 1.0), (7.63, 0.8), (8.25, 0.45)]             # each time the coil shuts
TURN = turns({BITE: H.turned(_p1, _pl1, "root"), 6.28: facing(12, -34, 0), 6.5: facing(4, -60, 6), 6.74: facing(0, -72, 0), 8.95: facing(0, -66, 0), T_LET: facing(0, -46, 18)})
LIE = [AX, 2.75, C[1] + 6.0]                                           # its middle, lying
NOSE_AT = C[1] - 2.2                                                   # where its nose is then (z)
FALL = track({T_LET: 0, 9.84: 1, LEN: 1})


def kick(t):
    return sum(pulse(t, a, 0.05, 0.03, 0.12) * k for a, k in KICKS)


def _loose_at(t):
    p = {b: {"rotation": list(rot(f(t)))} for b, f in FREE.items()}
    left = mixv(E_L(t), [118, 0, 26, 24], FALL_L(t))
    right = mixv(E_R(t), [112, 0, 30, 22], FALL_R(t))
    set_ears(p, left, right)
    k = kick(t)
    for s, side in ((1, "left"), (-1, "right")):
        w = k * math.sin(t * 40.0 + (0 if s > 0 else 2.2))
        p[f"thigh_{side}"]["rotation"][0] += 34 * w
        p[f"shin_{side}"]["rotation"][0] -= 22 * w
        p[f"front_upper_{side}"]["rotation"][0] += 26 * w
    j = sum(pulse(t, a, 0.05, 0.0, 0.2) * v for a, v in JOLTS)
    late = sum(pulse(t, a + 0.06, 0.06, 0.0, 0.22) * v for a, v in JOLTS)
    p["head"]["rotation"][0] -= 14 * k + 16 * j
    p["jaw"]["rotation"][0] += 10 * j
    for side in ("left", "right"):
        p[f"ear_{side}"]["rotation"][0] += 20 * late
    hm._nose(p, 0.0)
    return p


def _in_teeth(p, t):
    q, m = S.mouth(python_pose(t), python_place(t), back=3.4, up=-0.6 + 1.1 * (1.0 - ss(6.3, 6.5, t)))
    H.set(p, _pl1, q, TURN(min(t, T_LET)), hold=NAPE)
    return p


def hare_after(t):
    p = _loose_at(t)
    if t < T_LET:
        w = ss(BITE, BITE + 0.05, t)
        _in_teeth(p, t)
        if w < 1:                                                      # the first moment: from where it stands into the teeth
            q = hare_standing(BITE)[0]["root"]
            p["root"]["position"] = mixv(q.get("position", [0.0] * 3), p["root"]["position"], w)
        return p, _pl1
    a = _in_teeth(_loose_at(t), T_LET)                               # where the teeth left it
    f = FALL(t)
    e = f ** 1.4                                                       # it slides down the coil as that opens
    lie = facing(0, 0, 82)
    turn = hk.qmat(hk.slerp(hk.quat(TURN(T_LET)), hk.quat(lie), ss(0.0, 0.8, f)))
    at = mixv(H.point(a, _pl1, *MID), LIE, e)
    d = over(t)
    H.set(p, _pl1, at, turn, hold=MID)
    if d > 0:
        # as the lips pass each part it narrows into the throat; what is outside keeps its size
        big = {"hips": 1.0 - 0.97 * ss(9.5, 13.2, d), "chest": 1.0 - 0.95 * ss(7.6, 11.4, d), "neck": 1.0 - 0.93 * ss(5.4, 8.8, d), "head": 1.0 - 0.9 * ss(3.4, 7.4, d)}
        up = {"hips": 1.0, "chest": big["hips"], "neck": big["chest"], "head": big["neck"]}
        for b in big:
            p.setdefault(b, {})["scale"] = [big[b] / up[b]] * 3
        for leg in ("left", "right"):
            p[f"thigh_{leg}"]["scale"] = [(1.0 - 0.97 * ss(13.6, 16.6, d)) / big["hips"]] * 3
            p[f"front_upper_{leg}"]["scale"] = [(1.0 - 0.95 * ss(9.4, 12.4, d)) / big["chest"]] * 3
            p[f"ear_{leg}"]["scale"] = [(1.0 - 0.95 * ss(4.4, 7.8, d)) / big["head"]] * 3
        p["tail"]["scale"] = [(1.0 - 0.97 * ss(10.6, 13.6, d)) / big["hips"]] * 3
        H.set(p, _pl1, vadd(at, [0.0, 0.0, -0.18 * d]), turn, hold=MID)
    return p, _pl1


def hare_state(t):
    p, pl = hare_standing(t) if t < BITE else hare_after(t)
    if T_HOP < t < 1.4 or t > 9.26:                                     # no foot of it in the ground
        low = min(q[1] for _, cs, _ in H.boxes(p, pl) for q in cs)
        if low < -0.05:
            p["root"]["position"] = vadd(p["root"].get("position", [0.0] * 3), [0.0, -low - 0.05, 0.0])
    return p, pl


# --- looking ------------------------------------------------------------------------------------------------------------
def hare_boxes(t):
    if t >= GONE:
        return [(b, [[0.0, -40.0, 0.0]] * 8, c) for b, _, c in H.boxes(*hare_state(1.0))]
    return H.boxes(*hare_state(t))


def python_boxes(t):
    return S.boxes(python_pose(t), python_place(t))


def actors():
    return [hf.Actor(S.name, python_boxes), hf.Actor(H.name, hare_boxes)]


EYE = track({0: [-9, 5, -70], 6.02: [-6, 5, -66], 6.45: [-5, 7, -44], 6.9: [-5, 7, -42], 9.2: [-5, 7, -42], 10.7: [-5, 5, -44], 13.6: [-4, 5, -44], 15.4: [-5, 4, -80], LEN: [-5, 4, -80]})
WIDE_AT = track({0: 42, 1.4: 37, 5.9: 37, 6.25: 41, 6.9: 32, 9.2: 33, 10.7: 38, 13.6: 40, 15.4: 62, LEN: 62})
CAM = {"tail": (0.85, 0.42, 0.45), "far": (-0.8, 0.4, 0.4), "chin": (-0.4, 0.0, -0.9), "other": (0.95, 0.05, -0.2), "over": (0.75, 0.55, -0.3), "player": (0.8, 0.35, -0.5)}


def check(a=0.0, b=LEN):
    rows = [(round(k / 20, 2), python_boxes(k / 20), hare_boxes(k / 20)) for k in range(round(a * 20), int(b * 20) + 1)]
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
SHIFT = 26.0                                                           # the stage's middle: the circle as small as it can be
SPEC = {
    "about": "The Freeze (tools/python_hare_duet.py): a hare feeds just off a python's snout; each time its head is down the snake's neck "
             "draws back; one ear turns and the hare freezes, and so does the snake. One more bite: the strike takes it by the nape, drags "
             "it back and lays the coil round it in one movement. Held till it is still, then swallowed head first on the ground.",
    "partner": "scrub_hare", "clip_a": CLIP_A, "clip_b": CLIP_B, "size_a": 1.0, "size_b": 1.0, "arena_radius": 84.0, "ground": "bodies",
    "water_ok": False, "entry_clip_a": "idle", "entry_clip_b": "idle", "exit_clip_a": "idle", "consume_b": True, "consume_t": GONE,
    "engulf_window": [6.1, 13.6], "engulf_bones": MOUTH, "soft_bones": [],
    "beats": [{"t": t, "name": n, "kind": "event"} for t, n in
              ((0.3, "hare_hops_in"), (4.05, "ear_turns"), (4.2, "freeze"), (6.06, "strike"), (BITE, "bite"), (6.7, "coil_shuts"), (7.12, "squeeze"), (7.62, "squeeze"), (8.24, "squeeze"),
               (8.86, "hare_limp"), (T_LET, "lets_go"), (10.86, "swallow_start"), (GONE, "swallow_complete"))],
}


def on(place):
    """A place with the stage's middle where the circle is smallest."""
    return (place[0], place[1] + SHIFT, place[2])


def clips():
    n = round(LEN * RATE)
    a, b = [], []
    for k in range(n + 1):
        t = k / RATE
        a.append(python_pose(t))
        b.append(hare_state(min(t, GONE - 0.001))[0])
    path = {k: hare_state(min(k / 20, GONE - 0.001))[1] for k in range(round(LEN * 20) + 1)}
    return (hk.thin(hk.bake(LEN, a, lambda t: on(python_place(t)), RATE), deg=0.02), hk.thin(hk.bake(LEN, b, lambda t: on(path[round(t * 20)]), RATE)))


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
        check(*map(float, a[1:3]))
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
