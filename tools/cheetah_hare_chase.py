"""The cheetah runs down a scrub hare: the hunt as it normally goes (2026-12-22, docs/plans/cheetah.md; the way of working docs/ANIMATION-GUIDE.md).

The story, from real footage of cheetahs on a hare. She closes flat out. The hare waits until the paw is already over it and jinks;
the paw claps on dust and she slides past, almost on her side. She gains again, and this time she brakes before it turns: she goes
round on one spot, her head nailed to it, the hare a hand's breadth from her nose the whole way round. It breaks a third time and
the paw is there first: its hind feet are swept away and it goes over tail and head. She stands on her brakes, is on it, one
bite. Then she stands over it and blows. Nothing in it is luck: the thrill is the speed, the lean, how close it gets.

The rare scene (the trick that works once) is tools/cheetah_hare_duet.py; its poses, its hold and its tools are used here.

    python tools/cheetah_hare_chase.py keys c|h | sheet A B N ... | watch out ... | deep | feet | bake      (see cheetah_hare_duet.py)
"""
import math
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import cheetah_hare_duet as d  # noqa: E402
import cheetah_hare_kit as ck  # noqa: E402
import cheetah_hare_motion as cm  # noqa: E402
import hunt_kit as hk  # noqa: E402
from cheetah_hare_duet import C, H, spot  # noqa: E402
from cheetah_hare_kit import lean_up, way  # noqa: E402
from hunt_kit import ss  # noqa: E402
from model_parts import vsub  # noqa: E402

LEN = 8.6
T = dict(reach=0.84, sit=0.98, slide=1.20, dig=1.40, sit2=2.24, slide2=2.52, dig2=2.88, sweep=3.48, brake=3.74, gather=4.05, fold=4.28, sunk=4.50, held=5.30,
         lower=5.70, laid=5.88, up=6.26, look=6.98, look2=7.58, end=LEN)
HT = dict(trip=3.50, over=3.67, back=3.88, roll=4.06, lies=4.20, held=4.28)
END = (-33.0, -55.0)                                          # where it ends: the rare scene's last places, moved here


def moved(k):
    p, pl = k
    return p, (pl[0] + END[0], pl[1] + END[1], pl[2])


def other(b):
    """The bone on the other side."""
    b = re.sub(r"_(f|b)(l|r)(?=_|$)", lambda m: "_" + m[1] + "rl"["lr".index(m[2])], b)
    b = re.sub(r"_(l|r)$", lambda m: "_" + "rl"["lr".index(m[1])], b)
    return b.replace("left", "@").replace("right", "left").replace("@", "right")


def mirrored(p):
    flip = {"rotation": (1, -1, -1), "position": (-1, 1, 1), "scale": (1, 1, 1)}
    return {other(b): {ch: [a * k for a, k in zip(v, flip[ch])] for ch, v in c.items()} for b, c in p.items()}


# === the cheetah's key poses ==================================================================================================
def c_reach():
    """Flat out, the paw already over it, and it is not there any more."""
    c = (34.0, -43.0, 0.0)
    f = spot(c)
    return C.pose(c, way(0, -3), lean_up(0, -8), at=f(0, 0, 10.0), bend={"chest": (4, 0, 0), "hips": (-8, 0, 0)},
                  legs={"fr": {"to": f(20.5, -3, 3.2), "toe": 10, "flat": 0.6}, "fl": f(12, 3), "bl": {"to": f(-9, 3, 1.0), "toe": 35}, "br": f(-3, -3)}, face=way(-16, -24), ears=0.5, claws=1, jaw=8), c


def turned_in(c, lean, low=7.4, yaw=0.0):
    """The jink: her rump sits down and in, her feet shoot out to the outside, her head has already turned after it. (To her right.)"""
    f, y = spot(c), c[2] + yaw
    return C.pose(c, way(y, 13), lean_up(y, -lean), at=f(0, -2.0, low), bend={"waist": (8, 10, 0), "chest": (-4, 14, 0), "hips": (-18, -8, 0)},
                  legs={"fl": f(14, 8), "fr": f(14.5, 1.5), "bl": f(2, 9.5), "br": f(-1, 1.5)}, face=way(y - 46, -20), ears=0.5, claws=1, jaw=8)


def thrown(c, lean, low=7.2):
    """Still going the old way, broadside, nearly on her side: all four feet plough the ground out in front of the slide."""
    f, y = spot(c), c[2]
    return C.pose(c, way(y, 17), lean_up(y, -lean), at=f(0, -2.4, low), bend={"waist": (2, 14, 0), "chest": (-2, 18, 0), "hips": (-20, -10, 0)},
                  legs={"fr": f(12.5, 1.0), "fl": f(11, 8.0), "br": f(0, 2.0), "bl": f(-2, 9.5)}, face=way(y - 74, -8), ears=0.4, claws=1, jaw=6)


def flung(c, lean=26):
    """Out of the turn: all of her over the hind feet, the front already thrown round, low."""
    f, y = spot(c), c[2]
    return C.pose(c, way(y, 15), lean_up(y, -lean), at=f(0, -1.0, 8.6), bend={"waist": (-2, 10, 0), "chest": (-6, 12, 0), "hips": (-12, -8, 0)},
                  legs={"fr": {"fk": (-26, -46, 40)}, "fl": {"fk": (-46, -18, 24)}, "br": f(-5, 0), "bl": f(-2, 6.5)}, face=way(y - 42, -6), ears=0.5, claws=1, jaw=4)


def c_sit():
    c = (34.0, -53.0, -16.0)
    return turned_in(c, 36), c


def c_slide():
    c = (32.5, -62.5, -66.0)
    return thrown(c, 44), c


def c_dig():
    c = (26.0, -62.0, -124.0)
    return flung(c), c


def c_sit2():
    return mirrored(turned_in((0.0, 0.0, 0.0), 32)), (-14.0, 15.0, -182.0)


def c_slide2():
    return mirrored(thrown((0.0, 0.0, 0.0), 40)), (-13.5, 19.0, -134.0)


def c_dig2():
    return mirrored(flung((0.0, 0.0, 0.0), 30)), (-15.0, 15.0, -70.0)


def c_sweep():
    """Stretched long and low; the right paw goes to where it will turn, and gets there first."""
    c = (-31.0, -27.0, -4.0)
    f = spot(c)
    return C.pose(c, way(-6, -6), lean_up(-4, -10), at=f(0, 0, 9.6), bend={"chest": (6, 6, 0), "hips": (-8, 0, 0)},
                  legs={"fr": {"to": f(20, -3.5, 3.0), "toe": 20, "flat": 0.5}, "fl": f(12, 3.2), "bl": {"to": f(-10, 3, 1.4), "toe": 45}, "br": {"to": f(-5, -3, 0.2), "toe": 15}},
                  face=way(-10, -22), ears=0.5, claws=1, jaw=8), c


def c_brake():
    """Everything in front has stopped and her rump slides on under her: sat down in her own dust, her eyes on it."""
    c = (-32.0, -38.5, -2.0)
    f = spot(c)
    return C.pose(c, way(-2, 19), at=f(0, 0, 7.6), bend={"waist": (12, 0, 0), "chest": (-2, 0, 0), "hips": (-16, 0, 0)},
                  legs={"fl": f(17, 4.2), "fr": f(14.5, -3.8), "bl": f(1.5, 4.6), "br": f(-1, -4.6)}, face=way(-2, -16), ears=0.4, claws=1, jaw=10), c


def c_gather():
    """Up out of it, both forefeet off the ground and over it, all her weight behind them."""
    c = (-32.8, -46.0, 0.0)
    f = spot(c)
    return C.pose(c, way(0, 9), at=f(0, 0, 9.8), bend={"waist": (4, 0, 0), "chest": (10, 0, 0), "hips": (-20, 0, 0)},
                  legs={"fl": {"to": f(14.5, 4.6, 5.0), "toe": 25}, "fr": {"to": f(12, -4.4, 6.4), "toe": 30}, "bl": f(-3.0, 3.4), "br": f(-5.0, -3.4)}, face=way(0, -44), ears=0.35, claws=1, jaw=16), c


def c_over(yaw=0.0, pitch=-24.0, h=11.0, tip=-2.0, jaw=22.0, side=0.0):
    """She stands over it and blows, her head hanging a little."""
    f = spot(d.CARRY)
    return moved((C.pose(d.CARRY, way(0, tip), lean_up(0, side), at=f(0, side * 0.08, h), bend={"chest": (3, 0, 0)}, legs={g: f(*v) for g, v in d.FEET_CARRY.items()},
                         face=way(yaw, pitch), share=0.45, ears=0.05, jaw=jaw, tongue=0.8), d.CARRY))


def cat_keys():
    return {T["reach"]: c_reach(), T["sit"]: c_sit(), T["slide"]: c_slide(), T["dig"]: c_dig(), T["sit2"]: c_sit2(), T["slide2"]: c_slide2(), T["dig2"]: c_dig2(), T["sweep"]: c_sweep(),
            T["brake"]: c_brake(), T["gather"]: c_gather(), T["fold"]: moved(d.c_fold()), T["sunk"]: moved(d.c_fold(1.0)), T["held"]: moved(d.c_fold(1.0)), T["lower"]: moved(d.c_lower()),
            T["laid"]: moved(d.c_lower(24.0)), T["up"]: c_over(3, -34, 10.4, -5), 6.62: c_over(1, -32, 10.5, -5, 24), T["look"]: c_over(-48, 2, 11.5, 2, 17, 3), T["look"] + 0.28: c_over(-50, 2, 11.5, 2, 17, 3),
            T["look2"]: c_over(40, 0, 11.4, 1, 18, -3), T["look2"] + 0.22: c_over(42, 0, 11.4, 1, 17, -3), 8.2: c_over(6, -8, 11.4, 0, 13, 0), LEN: moved(d.c_end())}


# === the hare's key poses ===================================================================================================
def h_trip():
    """Swept from under it: the rump goes up and round, the forelegs have nothing to run on."""
    h = (-31.4, -52.0, -26.0)
    return H.pose(h, way(-22, -40), lean_up(-22, 14), at=(h[0], 7.6, h[1]), bend={"chest": (10, -8, 0)}, legs={"fr": "tuck", "fl": "reach", "hr": {"fk": (70, 40, 40)}, "hl": "fold"},
                  neck={"neck": (-8, 0, 0), "head": (6, 0, 0)}, ears=0.5, spread=0.4, jaw=6), h


def h_over():
    p, h = d.h_over()
    return H.pose((-32.6, -58.0, -8.0), way(-8, -108), (0.1, 0.2, -1), at=(-32.6, 14.5, -59.0), bend={"chest": (18, 0, 0)},
                  legs={"fr": "tuck", "fl": "loose", "hr": {"fk": (64, 34, 40)}, "hl": {"fk": (20, 20, 30)}}, neck={"neck": (26, 0, 0), "head": (20, 0, 0)}, ears=-0.5, spread=0.5, jaw=8), (-32.6, -58.0, -8.0)


def h_back():
    p, h = d.h_back()
    return p, (-33.4, -64.0, h[2])


def hare_keys():
    return {HT["trip"]: h_trip(), HT["over"]: h_over(), HT["back"]: h_back(), HT["roll"]: moved(d.h_roll()), HT["lies"]: moved(d.h_lies(0.3)), HT["held"]: moved(d.h_lies()),
            T["held"]: moved(d.h_lies(0, 1, 5)), T["laid"] - 0.12: moved(d.h_let(0.6)), T["laid"] + 0.06: moved(d.h_let(0.7)), T["laid"] + 0.24: moved(d.h_dead()), LEN: moved(d.h_dead())}


# === the running ==============================================================================================================
HARE = {0.0: (34, 16), 0.36: (34, -21), 0.72: (34, -59), 0.83: (31, -68.5), 0.94: (21, -72), 1.06: (9, -65), 1.22: (-1, -48), 1.42: (-9, -28), 1.85: (-14, 14), 2.10: (-14, 37),
        2.20: (-18, 47), 2.32: (-29, 51), 2.45: (-41, 45), 2.60: (-49, 31), 2.78: (-49, 12), 3.00: (-43, -10), 3.20: (-36, -28), 3.38: (-31, -43), HT["trip"]: (-31.4, -52)}
HARE_TURN = {0.0: 0, 0.70: 0, 0.83: -36, 0.94: -92, 1.06: -138, 1.22: -156, 1.42: -168, 1.85: -180, 2.08: -182, 2.20: -148, 2.32: -96, 2.45: -58, 2.60: -20, 2.78: 8, 3.0: 18, 3.2: 18, 3.38: 6, HT["trip"]: -26}
CAT1 = ({0.0: (34, 52), 0.40: (34, 5), 0.72: (34, -30), T["reach"]: (34, -43), T["sit"]: (34, -53)}, {0.0: 0, 0.72: 0, T["reach"]: -2, T["sit"]: -14})
CAT2 = ({T["dig"]: (26, -62), 1.62: (9, -46), 1.86: (-7, -15), 2.08: (-13.5, 5), T["sit2"]: (-14, 15)}, {T["dig"]: -124, 1.62: -138, 1.86: -164, 2.08: -181, T["sit2"]: -182})
CAT3 = ({T["dig2"]: (-15, 15), 3.06: (-20, 8), 3.26: (-27.5, -5), T["sweep"]: (-31, -27)}, {T["dig2"]: -70, 3.06: -46, 3.26: -18, T["sweep"]: -4})


def tail_line():
    return {0.0: (0, 0, -16, 4), 0.72: (0, 0, -6, 5), T["reach"]: (10, 0, 10, 6), T["sit"]: (34, 6, 26, 8), T["slide"]: (50, 8, 36, 8), T["dig"]: (24, 6, 30, 6), 1.70: (-6, 0, 0, 5), 2.05: (-4, 0, 6, 6),
            T["sit2"]: (-34, -6, 24, 8), T["slide2"]: (-52, -9, 36, 8), T["dig2"]: (-26, -6, 28, 6), 3.12: (4, 0, 4, 5), 3.38: (0, 0, 4, 6), T["sweep"]: (8, 2, 24, 8), T["brake"]: (0, 0, 62, 4),
            T["gather"]: (6, 4, 34, 6), T["fold"]: (0, 8, 42, -8), T["sunk"]: (10, 4, 28, -6), 4.9: (-6, -4, 20, -4), T["held"]: (6, 4, 14, -4), T["laid"]: (0, 2, -8, 4), T["up"]: (4, 3, -26, 12),
            T["look"]: (-8, -4, -30, 14), T["look2"]: (8, 4, -32, 13), LEN: (0, 0, -40, 6)}


PICK = 3.0                                                     # the hare's running feet lift clear of the ground at once, in the leaning turns too
KICKS = ((4.46, 0.9), (4.68, 0.7), (4.92, 0.4), (5.12, 0.2))


def kicks(t):
    return sum(a * ck.mk.pulse(t, k, 0.05, 0.02, 0.14) for k, a in KICKS)


class Film:
    def __init__(self):
        ln1 = hk.track({0.0: 0, 0.74: 0, T["reach"]: -8, T["sit"]: -34})
        ln2 = hk.track({T["dig"]: -26, 1.62: -18, 1.86: -8, 2.06: 0, T["sit2"]: 30})
        ln3 = hk.track({T["dig2"]: 26, 3.08: 20, 3.28: 8, T["sweep"]: 0})
        run = lambda t0, t1, w, ln, **k: cm.Run(C, t0, t1, cm.Way(*w), lean=ln, curve=lambda t: 0.6 * ln(t), **k)  # noqa: E731
        self.c = cm.Part(C, LEN, cat_keys(), [run(0.0, T["sit"], CAT1, ln1, fade_out=0.22), run(T["dig"], T["sit2"], CAT2, ln2, fade_in=0.10, fade_out=0.16, u0=0.30),
                                              run(T["dig2"], T["sweep"], CAT3, ln3, fade_in=0.10, fade_out=0.12, u0=0.30)],
                         feet=self.cat_feet(), tail=tail_line(), lag=d.LAG_C, layers=[self.cat_life])
        lh = hk.track({0.0: 0, 0.70: 0, 0.82: -26, 0.94: -36, 1.08: -26, 1.28: -8, 1.5: 0, 2.06: 0, 2.18: 26, 2.32: 36, 2.46: 34, 2.62: 24, 2.80: 10, 3.0: 0, 3.36: 0, HT["trip"]: -14})
        self.h = cm.Part(H, LEN, hare_keys(), [cm.Run(H, 0.0, HT["trip"], cm.Way(HARE, HARE_TURN), lean=lh, curve=lambda t: 1.3 * lh(t), fade_out=0.05)], lag=d.LAG_H, layers=[self.hare_life], pick=PICK)

    def cat_feet(self):
        def put(pl, feet):
            f = spot(moved((None, pl))[1])
            return {g: f(*v) for g, v in feet.items()}
        dn, c = put(d.DOWN, d.FEET_DOWN), put(d.CARRY, d.FEET_CARRY)
        idle, at = moved(d.c_end())
        e = {g: (lambda q: (q[0], q[2]))(C.point(idle, at, C.seg[g][-1])) for g in C.seg}
        st = {"step": True, "lift": 1.6}
        return {"fl": [(4.14, 5.46, dn["fl"], {"come": 0.12}), (5.62, 8.02, c["fl"], st), (8.26, 99, e["fl"], st)],
                "fr": [(4.20, 5.62, dn["fr"], {"come": 0.12}), (5.80, 8.20, c["fr"], st), (8.42, 99, e["fr"], st)],
                "bl": [(4.10, 5.70, dn["bl"], {"come": 0.12}), (5.92, 7.80, c["bl"], st), (8.06, 99, e["bl"], st)],
                "br": [(4.18, 5.86, dn["br"], {"come": 0.12}), (6.08, 7.90, c["br"], st), (8.14, 99, e["br"], st)]}

    def cat_life(self, t, p, pl):
        w = ss(0.0, 0.25, t) * (1.0 - ss(T["gather"] - 0.1, T["fold"] - 0.1, t))
        if w > 0:                                                # her head is nailed to it, whatever the rest of her does
            q = hk.copy_pose(p)
            h, hp = self.h.at(t)
            C.aim_head(q, pl, vsub(H.point(h, hp, "chest"), C.point(p, pl, "head")), share=0.5, most=95.0)
            for b in ("neck_base", "neck_upper", "head"):
                p[b] = hk.mix({b: p.get(b, {})}, {b: q[b]}, w)[b]
        breath = hk.track({0.0: 0, T["fold"]: 0, T["sunk"]: 0.6, T["held"]: 0.8, T["laid"]: 0.7, T["up"]: 1.0, 7.6: 0.9, 8.2: 0.6, LEN: 0})(t)
        b = breath * math.sin(t * 2 * math.pi * 2.6)
        p["ribs"] = {"scale": [1 + 0.10 * b, 1 + 0.06 * b, 1.0]}
        p["belly"] = {"scale": [1 + 0.06 * b, 1 + 0.045 * b, 1.0]}
        if t > T["laid"]:
            hk.add(p, "chest", rotation=[1.6 * b, 0, 0])
            hk.add(p, "neck_base", rotation=[-3.0 * breath * math.sin(t * 2 * math.pi * 2.6 - 0.7), 0, 0])
        k = kicks(t - 0.02)
        if k:
            hk.add(p, "neck_base", rotation=[-5.0 * k, 3.0 * k, 0])
            hk.add(p, "chest", rotation=[-2.0 * k, 0, 2.5 * k])

    def hare_life(self, t, p, pl):
        a, top, b = HT["trip"], HT["over"], HT["back"]
        if t < a:                                                # the inside thigh skims the ground in the hardest lean, no lower
            y = H.low(p, pl, ["thigh_left", "thigh_right", "shin_left", "shin_right"])[0]
            hk.add(p, "hips", position=[0.0, max(0.0, -0.1 - y), 0.0])
        if a < t < b:                                            # nothing holds it: up and down as a thrown stone goes
            y0, y1, y2 = (H.point(*hare_at(k), "hips")[1] for k in (a, top, b))
            y = y1 - ((y1 - y0) * ((t - top) / (a - top)) ** 2 if t < top else (y1 - y2) * ((t - top) / (b - top)) ** 2)
            hk.add(p, "hips", position=[0.0, y - H.point(p, pl, "hips")[1], 0.0])
        w = ss(b - 0.03, b + 0.02, t) * (1.0 - ss(HT["held"], HT["held"] + 0.05, t))
        if w > 0:
            hk.add(p, "hips", position=[0.0, (0.05 - H.low(p, pl, H.BODY)[0]) * w, 0.0])
        if a < t < HT["held"] + 0.1:
            y = H.low(p, pl, [q for q in H.model.by if not q.startswith(("ear", "whisker"))])[0]
            if y < -0.1:
                hk.add(p, "hips", position=[0.0, -0.1 - y, 0.0])
            d.Film.ears_up(p, pl)
        k = kicks(t)
        if k:
            for q, r in (("thigh_left", -58), ("shin_left", -20), ("foot_left", 20), ("thigh_right", -20)):
                hk.add(p, q, rotation=[r * k, 0, 0])

    def at(self, t):
        c, cp = self.c.at(t)
        h, hp = self.h.at(t)
        w = ss(T["fold"] - 0.06, T["fold"] + 0.04, t) * (1.0 - ss(T["laid"], T["laid"] + 0.10, t))
        if w > 0:
            d.Film.hold(self, t, c, cp, h, hp, w)
        g = ss(T["sweep"] - 0.08, T["sweep"], t) * (1.0 - ss(T["sweep"] + 0.015, T["sweep"] + 0.075, t))
        if g > 0:
            C.steer(c, cp, "fr", d.ankle(h, hp), blend=g, rounds=8)
        d.Film.clear(C, c, cp)
        d.Film.clear(H, h, hp)
        return (c, cp), (h, hp)


_H = {}


def hare_at(t):
    if not _H:
        _H.update(hare_keys())
    return _H[t]


NAME, CLIP_A, CLIP_B, ARENA = "cheetah_hare_chase", "duet_cheetah_hare_chase_a", "duet_cheetah_hare_chase_b", 90.0
ABOUT = (" Cheetah and scrub hare, the chase (cheetah_hare_chase, tools/cheetah_hare_chase.py, docs/plans/cheetah.md): the hunt as it normally goes, two jinks, the paw that sweeps its hind feet away, one bite, "
         "and she stands over it and blows.")
NEAR = hk.track({0.0: 23, 0.9: 23, 1.5: 26, 2.2: 24, 2.9: 24, 3.6: 21, 4.3: 19, LEN: 18})
_F = None


def film():
    global _F
    if _F is None:
        _F = Film()
    return _F


def _job(ts):
    return [(t, *film().at(t)) for t in ts]


def frames(ts, workers=10):
    from multiprocessing import Pool
    parts = [ts[i::workers] for i in range(workers) if ts[i::workers]]
    if len(ts) < 6:
        return _job(ts)
    import cheetah_hare_chase as own                               # (so the workers find it by its name)
    with Pool(len(parts)) as pool:
        return sorted((f for p in pool.map(own._job, parts) for f in p), key=lambda f: f[0])


def spec():
    s = d.spec()

    def ev(t, name):
        return {"t": round(t, 2), "name": name, "kind": "event"}

    def on(t, name, a, b, gap):
        return {"t": round(t, 2), "name": name, "kind": "contact", "bone_a": a, "bone_b": b, "max_gap": gap}
    return {**s, "about": "The hunt as it normally goes: a jink that makes her slide wide, a jink she goes round with, the paw that sweeps its hind feet away, the bite, and she stands over it and blows.",
            "clip_a": CLIP_A, "clip_b": CLIP_B, "arena_radius": ARENA,
            "beats": [ev(T["reach"], "paw_misses"), ev(T["sit"], "cat_slide"), ev(T["sit2"], "cat_slide_again"), on(T["sweep"], "paw_sweep", "leg_fr_paw", "foot_right", 1.5), ev(HT["back"], "hare_down"),
                      ev(T["brake"], "cat_stops"), on(T["fold"], "nape_bite", "jaw", "neck", 1.2), ev(T["held"], "hare_still"), ev(T["laid"], "hare_let_go"), ev(T["up"], "cat_blows")]}


def bake():
    d.bake(sys.modules[__name__], after=4.3)


if __name__ == "__main__":
    d.main(sys.argv[1:] or ["deep"], sys.modules[__name__])
