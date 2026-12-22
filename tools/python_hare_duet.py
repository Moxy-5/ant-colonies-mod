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
  8.50  the head comes over from above: ears, face, shoulders; it stands up out of its own ring with two long feet to the sky
 10.10  gulps of different sizes; 11.05 gone (consume_b). The lump runs down the standing neck
 11.30  it lies down on its old line; the lump stops where the hare stood: the same place, one floor lower. Tongue. A log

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
from python_hare_kit import Hare, Snake, board, clip_board, facing, film, through  # noqa: E402

LEN, GONE = 12.6, 11.05
RATE = 40
S, H = Snake(), Hare()
O = (0.0, 0.0, 0.0)
REST = S.moved(S.idle, 29)
LINE = [[p[0], p[2]] for p in S.joints(S.idle)]


def tail_from(k):
    """The idle's own line from joint k back: that part never moves."""
    return LINE[k:]


# --- the python: layings, and how it goes from one to the next ----------------------------------------------------------
def lay(front, k, lift):
    return S.moved(S.along(through([*front, *tail_from(k)]), lift=lift), 29)


def ring(c, r, a0, a1, step=30):
    n = max(2, round(abs(a1 - a0) / step))
    return [[c[0] + r * math.cos(math.radians(a0 + (a1 - a0) * i / n)), c[1] + r * math.sin(math.radians(a0 + (a1 - a0) * i / n))]
            for i in range(n + 1)]


RING = (-2.6, -4.0)
BEHIND = lay([[-7, -20], [-9.5, -26], [-6, -33], [0, -32], [3.4, -25]], 9, [(0, 12), (10, 12.5), (20, 8.5), (32, 1.5), (42, 0), (128, 0)])
NOSE = lay([[1.6, -18.5], [-2.2, -24.5], [-5.6, -30.5], [-3.5, -36], [1.5, -34], [3.4, -27]], 9,
           [(0, 18.5), (11, 18.5), (24, 11.5), (38, 2.5), (48, 0), (128, 0)])
WOUND = lay([[0.6, -22.5], [-3.6, -28], [-8.2, -32.5], [-6, -39], [1.0, -36.5], [3.8, -28]], 9,
            [(0, 17), (11, 17), (24, 11.5), (38, 2.5), (48, 0), (128, 0)])
MISS = lay([[2, 2], [-5, -4], [-10, -14], [-7, -24], [0, -26], [4.5, -19]], 11, [(0, 13), (12, 12), (23, 6.5), (35, 1.5), (45, 0), (128, 0)])
WIDE = lay([[2.0, 7.5], [-1.0, 14], [-7, 15.5], [-11.8, 9.5], *ring(RING, 9.4, 172, 350)], 17,
           [(0, 12), (11, 12.5), (20, 9), (32, 2.6), (42, 0), (128, 0)])
HOLD = lay([[-1.5, 4], [-1, 11], [-5, 15], [-9.6, 11], [-10.6, 4], *ring(RING, 7.2, 170, 350)], 17,
           [(0, 14), (11, 14.5), (20, 10), (32, 3), (42, 0), (128, 0)])
OVER = lay([[-2.6, -1.5], [-2.4, 6.5], [-4.4, 12.5], [-9.4, 10.5], [-10.4, 4], *ring(RING, 7.3, 170, 350)], 17,
           [(0, 21), (10.5, 27), (19, 21), (27, 11), (36, 3), (45, 0), (128, 0)])
TAKE = lay([[-2.6, -3.2], [-2.5, 0.5], [-3.6, 8.5], [-8.8, 10.0], [-10.4, 4], *ring(RING, 7.3, 170, 350)], 17,
           [(0, 11), (10.5, 20.5), (17, 21), (26, 11.5), (36, 3), (45, 0), (128, 0)])
STAND = lay([[-4, -10], [-7, -14], [-9, -19], [-6, -25], [1, -25], [5.2, -18]], 11, [(0, 27), (12, 16), (22, 8), (32, 2.5), (42, 0), (128, 0)])

# (from, to, laying, how much of the time the wave takes from the head back (0 all at once; - from the body forward), over px)
LAY = [
    (2.45, 4.55, BEHIND, 0.45, 60), (3.9, 5.1, NOSE, 0.2, 60), (5.1, 5.72, WOUND, -0.3, 60),
    (5.80, 5.92, MISS, -0.2, 60), (5.90, 6.30, WIDE, 0.25, 90), (6.28, 6.52, HOLD, 0.2, 90),
    (8.15, 8.75, OVER, 0.2, 60), (8.75, 9.2, TAKE, 0.0, 60), (9.2, 9.95, STAND, 0.25, 70),
    (11.05, 12.25, REST, -0.35, 80),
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
            return mk.ease(clamp(((t - t0) / (t1 - t0) - late) / (1.0 - abs(wave))))
        for k in range(29):
            out["yaw"][k] += (sp["yaw"][k] + n - out["yaw"][k]) * w(S.s[k])
        for j in range(30):
            out["y"][j] += (sp["y"][j] - out["y"][j]) * w(S.s[j])
    return out


GULPS = track({9.95: 0.0, 10.12: 0.0, 10.3: 3.4, 10.42: 3.4, 10.6: 7.6, 10.86: 7.6, 11.02: 13.0, LEN: 13.0})
JAW = track({0: 0, 5.74: 0, 5.81: 62, 5.9: 60, 6.02: 14, 6.3: 2, 6.6: 0, 8.55: 0, 8.8: 46, 9.0: 58, 9.3: 54, 10.0: 52, 10.3: 60, 10.42: 52,
             10.6: 62, 10.86: 46, 10.98: 50, 11.12: 4, 11.4: 0, LEN: 0})
PITCH = track({0: 0, 2.45: 0, 3.2: 5, 4.4: 2, 5.1: 0, 5.7: 4, 5.8: -10, 6.0: 0, 6.6: 8, 8.2: 8, 8.7: 0, 9.4: -8, 10.0: -6, 11.1: -4, 11.6: 0, LEN: 0})
LUMP = track({10.0: 12.0, 10.3: 15.0, 10.6: 18.0, 11.05: 23.0, 11.32: 41.0, 11.6: 47.0, 12.15: 57.0, LEN: 57.0})
EYES = track({0: 0, 2.0: 0, 2.7: 0.7, 4.9: 0.7, 5.3: 1.0, 6.4: 1.0, 7.4: 0.4, 11.0: 0.3, 11.8: 0, LEN: 0})
FLICKS = [(3.3, 0.35), (4.42, 0.42), (5.02, 0.3), (5.38, 0.26), (8.3, 0.34), (12.02, 0.42)]


def python_state(t):
    sp = python_lay(t)
    grown = clamp((t - 9.9) / 0.7)
    fat = [(LUMP(t), 0.62 * grown, 11.0)] if grown > 0 else []
    swell = 0.16 * pulse(t, 3.98, 0.28, 0.12, 0.6)                    # the breath the hare feels
    squeeze = 0.10 * pulse(t, 6.7, 0.25, 0.7, 0.5)
    ts = max((pulse(t, a, 0.07, max(0.02, d - 0.16), 0.09) for a, d in FLICKS), default=0.0)
    dip = 26.0 * math.sin(t * 34.0)

    def breath(s):
        return (swell + 0.02 * math.sin(2 * math.pi * t / 4.0)) * math.exp(-((s - 58.0) / 26.0) ** 2) + squeeze * math.exp(-((s - 48.0) / 18.0) ** 2)
    if fat:
        sp = S.lift_fat(sp, fat)
    return sp, dict(jaw=JAW(t), pitch=PITCH(t), eyes=EYES(t), brow=7.0 * EYES(t) * ss(4.9, 5.7, t) * (1 - ss(6.3, 7.0, t)), tongue=ts, dip=dip,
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
PLACE = track({0: [*FROM, 127], T_HOP: [*FROM, 127], T_ON: [*SPOT, 150], 1.84: [*SPOT, 150], 2.0: [*SPOT, 180], 4.86: [*SPOT, 180], 5.0: [*SPOT, 222],
               LEN: [*SPOT, 222]})
TALL = track({0: 0, 1.9: 0, 2.22: 1.0, 3.55: 1.0, 3.75: 0.8, 4.02: 0.8, 4.3: 0.86, 4.9: 0.9, 5.7: 0.86, 5.76: 0.35, UP: 0.55})
CROUCH = track({0: 0, 0.55: 0, 0.62: 0.35, 0.9: 0.1, 1.1: 0.1, 1.24: 1.0, 1.30: 0.4, 1.6: 0.2, 1.68: 0.9, 1.86: 0.1, 5.68: 0.0, 5.76: 1.0, UP: 0.3})
AIR = track({0: 0, T_HOP: 0, 1.4: 1, 1.52: 1, T_ON: 0, LEN: 0})
YAW = track({0: 0, 0.55: 0, 0.68: 14, 0.92: 14, 1.02: -6, 1.2: 0, 2.2: 0, 2.36: 44, 2.86: 44, 3.02: -40, 3.42: -40, 3.6: 4, 4.8: 0, 4.92: 0, 5.12: 104, UP: 104})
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
        floor = BACK * u + 4 * 5.0 * u * (1 - u)
    else:
        floor = BACK + swell
    e = ss(0.0, 0.2, up)
    p = {}
    lean = 60.0 * up
    hm._body(p, dy=0.9 * up - 1.5 * cr - 0.05, dz=1.2 * up, pitch=-lean + 7.0 * cr - 14.0 * air, flex=4.0 * cr - 6.0 * air,
             about=hm.CENTRE[1] + (hm.z_of(9.6) - hm.CENTRE[1]) * e)
    p["neck"] = {"rotation": [18.0 * up + 6 * cr + 6.0 * LICK(t), 0.25 * YAW(t) * (1 - 0.3 * up), 0.0]}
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


UPRIGHT = [32, 0, 8, 6]
JOINTS = {
    UP: END,
    5.9: loose(back=-8, neck=(-4, 0, 0), head=(-8, 0, 0), fore=(30, -60, 50), rear=(66, -6, 62), lr=([52, 0, 6, 10], [52, 0, 6, 10])),
    6.08: loose(back=8, neck=(10, 0, 0), head=(18, 0, 0), fore=(24, -66, 50), rear=(20, -24, 30), jaw=10, lr=([10, 0, 14, 0], [6, 0, 14, 0])),
    6.30: loose(back=4, neck=(12, 0, 0), head=(16, 0, 0), fore=(-10, -50, 40), rear=(-10, 10, 20), jaw=6, lr=([-14, 0, 10, 0], [-14, 0, 10, 0])),
    6.46: loose(back=10, neck=(26, 0, 0), head=(20, 0, 0), fore=(10, -50, 50), rear=(-40, 30, 20), jaw=14, lr=([24, 0, 6, 0], [20, 0, 6, 0])),
    6.62: loose(back=4, neck=(14, 0, 0), head=(22, 0, 0), fore=(10, -50, 50), rear=(-40, 30, 20), jaw=16, lr=([-4, 0, 6, 0], [-4, 0, 6, 0])),
    7.1: loose(back=6, neck=(20, 0, 0), head=(28, 0, 0), fore=(10, -50, 50), rear=(-40, 30, 20), jaw=8, lr=([0, 0, 8, 0], [0, 20, 2, 0])),
    8.0: loose(back=8, neck=(30, 0, 0), head=(30, 0, 8), fore=(14, -44, 44), rear=(-40, 30, 20), jaw=5, lr=([0, 0, 8, 0], [0, 20, 2, 0])),
    9.0: loose(back=8, neck=(28, 0, 0), head=(26, 0, 6), fore=(14, -44, 44), rear=(-40, 30, 20), jaw=5, lr=([0, 0, 8, 0], [0, 20, 2, 0])),
    9.6: loose(back=2, neck=(6, 0, 0), head=(8, 0, 0), fore=(50, -30, 40), rear=(20, 0, 20), lr=([0, 0, 8, 0], [0, 20, 2, 0])),
    10.0: loose(back=2, neck=(4, 0, 0), head=(6, 0, 0), fore=(50, -30, 40), rear=(24, -6, 24), lr=([0, 0, 8, 0], [0, 20, 2, 0])),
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
FLY = track({UP: _at0, 5.9: [_at0[0] - 1.0, 25.0, _at0[2] + 0.4], 6.1: [2.0, 32.0, -6.4], 6.28: [-0.8, 25.5, -5.0], LAND: [-2.4, 11.6, -4.0], 6.5: [*MID[:1], 10.2, MID[2]],
             6.66: [MID[0], 11.6, MID[2]], 7.0: [MID[0], 12.2, MID[2]], 7.6: [MID[0], 11.4, MID[2]], 8.3: [MID[0], 10.6, MID[2]], LEN: [MID[0], 10.6, MID[2]]})
SPIN = turns({UP: _turn0, 5.92: facing(200, -48, 0), 6.1: facing(184, -22, 0), 6.3: facing(182, -46, 0), LAND: facing(180, -72, 0), 6.55: facing(180, -78, 0),
              8.0: facing(180, -76, 0), LEN: facing(180, -76, 0)})
T_TAKE = 9.12                                                          # from here the mouth has it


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
    p["head"]["rotation"][0] -= 10 * kick
    hm._nose(p, 0.0)
    return p, FLY(t), SPIN(t)


def _rel():
    """How the mouth has it: its middle and its turn in the head's own frame, as it stood when the mouth closed on it."""
    p, at, turn = _held(T_TAKE)
    q, m = S.mouth(python_pose(T_TAKE), O, back=4.0)
    return mat_vec(transpose(m), vsub(at, q)), mat_mul(transpose(m), turn)


_REL = []
IN_AT = [0.0, 0.4, -7.5]                                                # held feet to the sky: its middle that far out of the mouth
IN_TURN = mat_mul(euler([10, 0, 0]), euler([0, 180, 0]))


def hare_after(t):
    p, at, turn = _held(t)
    if t > T_TAKE:
        if not _REL:
            _REL.append(_rel())
        d0, m0 = _REL[0]
        q, m = S.mouth(python_pose(t), O, back=4.0)
        w = ss(T_TAKE, 9.9, t)
        g = GULPS(t)
        d = vadd(mixv(d0, IN_AT, w), [0.0, 0.0, g])
        r = hk.qmat(hk.slerp(hk.quat(m0), hk.quat(IN_TURN), w))
        at, turn = vadd(q, mat_vec(m, d)), mat_mul(m, r)
        for b, t0 in (("head", 10.12), ("neck", 10.2), ("front_upper_left", 10.3), ("front_upper_right", 10.3), ("chest", 10.55), ("hips", 10.95)):
            k = 1.0 - 0.97 * ss(t0, t0 + 0.12, t)
            p.setdefault(b, {})["scale"] = [k] * 3
    return H.set(p, tuple(PLACE(LEN)), at, turn, hold=HOLD_AT), tuple(PLACE(LEN))


def hare_state(t):
    return hare_standing(t) if t < UP else hare_after(t)


# --- looking ------------------------------------------------------------------------------------------------------------
def hare_boxes(t):
    if t >= GONE:
        return [(b, [[0.0, -40.0, 0.0]] * 8, c) for b, _, c in H.boxes(*hare_state(1.0))]
    return H.boxes(*hare_state(t))


def actors():
    return [hf.Actor(S.name, lambda t: S.boxes(python_pose(t), O)), hf.Actor(H.name, hare_boxes)]


EYE = track({0: [0, 7, -16], 1.3: [0, 8, -14], 2.6: [-1, 13, -15], 5.6: [-1, 14, -15], 6.0: [-2, 17, -10], 6.7: [-3, 10, -3], 8.2: [-3, 12, -2], 9.8: [-3, 19, -10],
             11.0: [-3, 17, -12], 12.2: [-1, 7, -24], LEN: [-1, 7, -24]})
WIDE_AT = track({0: 27, 1.4: 26, 2.6: 29, 5.6: 28, 6.1: 31, 6.8: 26, 8.4: 26, 9.8: 31, 11.0: 31, 12.2: 40, LEN: 40})
CAM = {"tail": (0.85, 0.42, 0.45), "far": (-0.8, 0.4, 0.4)}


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


def main():
    a = sys.argv[1:] or ["check"]
    if a[0] == "check":
        check()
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
