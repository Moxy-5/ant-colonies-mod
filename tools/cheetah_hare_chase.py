"""The cheetah runs down a scrub hare: the hunt as it normally goes (2026-12-22, docs/plans/cheetah.md; the way of working docs/ANIMATION-GUIDE.md).

The story, from real footage of cheetahs on a hare. She closes flat out. The hare waits until the paw is already over it and jinks;
the paw claps on dust and she slides past, almost on her side. She gains again, stabs, misses, and this time she stays on it: her
head hardly leaves the hare and all the rest of her is whipped round the outside of it. The third stab sweeps its hind feet away and
it goes over tail and head along the ground, she sliding after it. One bite. Then she stands over it, spent: her head hangs, the
whole of her pumps, one look round for thieves that she cannot hold. Nothing in it is luck: the thrill is the speed, the lean, how
close it gets. (Wide skid, tight whip, straight strike: each round is shorter than the last.)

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

LEN = 8.2
T = dict(reach=0.78, sit=0.94, slide=1.16, slide1=1.23, dig=1.38, stab=2.10, whip1=2.21, whip2=2.33, whip3=2.45, dig2=2.57, sweep=3.17, brake=3.42, stop=3.56, gather=3.70, fold=3.88,
         sunk=4.08, held=4.66, lower=5.00, laid=5.16, up=5.52, look=6.86, sink=7.36, end=LEN)
HIT = 3.13                                                     # her paw is on its ankle; from 3.165 on the foot flies
HT = dict(trip=3.215, over=3.36, back=3.56, roll=3.76, lies=3.84, held=3.90)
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
    c = (34.0, -44.5, 0.0)
    f = spot(c)
    return C.pose(c, way(0, -3), lean_up(0, -8), at=f(0, 0, 10.0), bend={"chest": (4, 0, 0), "hips": (-8, 0, 0)},
                  legs={"fr": {"to": f(20.5, -3, 3.2), "toe": 10, "flat": 0.6}, "fl": f(12, 3), "bl": {"to": f(-9, 3, 1.0), "toe": 35}, "br": f(-3, -3)}, face=way(-16, -24), ears=0.5, claws=1, jaw=8), c


def turned_in(c, lean, low=7.2, yaw=0.0):
    """The jink: her feet shoot out to the outside, all of her falls in after it, her head has already turned. (To her right.)"""
    f, y = spot(c), c[2] + yaw
    return C.pose(c, way(y, -1), lean_up(y, -lean), at=f(0, -2.0, low), bend={"waist": (4, 10, 0), "chest": (0, 14, 0), "hips": (-8, -8, 0)},
                  legs={"fl": f(14, 8), "fr": f(14.5, 1.5), "bl": f(-3, 9.5), "br": f(-6, 1.5)}, face=way(y - 46, -18), ears=0.5, claws=1, jaw=8)


def thrown(c, lean, low=7.5, face=-74):
    """Broadside to where she was going, her chest nearly on the ground and her rump high over it: all four feet plough the ground."""
    f, y = spot(c), c[2]
    return C.pose(c, way(y, -7), lean_up(y, -lean), at=f(0, -3.0, low), bend={"waist": (0, 14, 0), "chest": (4, 18, 0), "hips": (-4, -10, 0)},
                  legs={"fr": f(12.5, 1.5), "fl": f(11, 9.0), "br": f(-4, 1.5), "bl": f(-5, 7.5)}, face=way(y + face, -8), ears=0.4, claws=1, jaw=6)


def flung(c, lean=26):
    """Out of the turn, low: the hind feet push, one forepaw reaches along the ground, the other is folded."""
    f, y = spot(c), c[2]
    return C.pose(c, way(y, 2), lean_up(y, -lean), at=f(0, -1.0, 8.0), bend={"waist": (-2, 10, 0), "chest": (0, 12, 0), "hips": (-6, -8, 0)},
                  legs={"fr": {"to": f(15, 0.5, 2.6), "toe": 15}, "fl": {"fk": (-14, -52, 40)}, "br": f(-9, 0), "bl": f(-6, 6.5)}, face=way(y - 30, -10), ears=0.5, claws=1, jaw=4)


def c_sit():
    c = (34.0, -57.0, -16.0)
    return turned_in(c, 40), c


def c_slide(on=0.0):
    c = (33.0 - 1.2 * on, -65.0 - on, -62.0 - 12 * on)
    return thrown(c, 56), c


def c_dig():
    c = (27.0, -63.5, -122.0)
    return flung(c), c


ORIGIN = (0.0, 0.0, 0.0)


def c_stab():
    """The hare breaks; her left paw is where it was."""
    c = (-14.0, 12.5, -180.0)
    f = spot(c)
    return C.pose(c, way(180, -3), lean_up(180, 8), at=f(0, 0, 9.8), bend={"chest": (4, 0, 0), "hips": (-8, 0, 0)},
                  legs={"fl": {"to": f(20.5, 3.4, 3.2), "toe": 10, "flat": 0.6}, "fr": f(12, -3), "br": {"to": f(-9, -3, 1.0), "toe": 35}, "bl": f(-3, 3)}, face=way(196, -24), ears=0.5, claws=1, jaw=8), c


def c_whip1():
    return mirrored(turned_in(ORIGIN, 42)), (-12.5, 17.0, -166.0)


def c_whip2():
    return mirrored(thrown(ORIGIN, 58)), (-4.0, 24.5, -120.0)


def c_whip3():
    return mirrored(thrown(ORIGIN, 54, 7.8, -56)), (-2.5, 38.0, -72.0)


def c_dig2():
    return mirrored(flung(ORIGIN, 34)), (-9.5, 43.0, -36.0)


def c_sweep():
    """Stretched long and low; the right paw goes to where it will turn, and gets there first."""
    c = (-31.0, -18.0, -4.0)
    f = spot(c)
    return C.pose(c, way(-6, -6), lean_up(-4, -10), at=f(0, 0, 9.6), bend={"chest": (6, 6, 0), "hips": (-8, 0, 0)},
                  legs={"fr": {"to": f(20, -3.5, 3.0), "toe": 20, "flat": 0.5}, "fl": f(12, 3.2), "bl": {"to": f(-10, 3, 1.4), "toe": 45}, "br": {"to": f(-5, -3, 0.2), "toe": 15}},
                  face=way(-10, -22), ears=0.5, claws=1, jaw=8), c


def c_brake():
    """Everything in front is braced and her rump comes down behind it, all of her still sliding: sat down in her own dust, her eyes on it."""
    c = (-32.0, -35.5, -2.0)
    f = spot(c)
    return C.pose(c, way(-2, 21), at=f(0, 0, 7.4), bend={"waist": (10, 0, 0), "chest": (-4, 0, 0), "hips": (-10, 0, 0)},
                  legs={"fl": f(17, 4.2), "fr": f(14.5, -3.8), "bl": f(1.5, 4.6), "br": f(-1, -4.6)}, face=way(-2, -20), ears=0.4, claws=1, jaw=10), c


def c_stop():
    p, c = c_brake()
    c2 = (-32.4, -41.0, 0.0)
    f = spot(c2)
    return C.pose(c2, way(0, 15), at=f(0, 0, 7.8), bend={"waist": (10, 0, 0), "chest": (0, 0, 0), "hips": (-12, 0, 0)},
                  legs={"fl": f(15.5, 4.2), "fr": f(13, -3.8), "bl": f(1, 4.4), "br": f(-1.5, -4.4)}, face=way(0, -34), ears=0.35, claws=1, jaw=12), c2


def c_gather():
    """Up out of it and down on it in one: one paw nearly there, the other following, both elbows bent."""
    c = (-32.8, -44.5, 0.0)
    f = spot(c)
    return C.pose(c, way(0, -2), at=f(0, 0, 9.2), bend={"waist": (4, 0, 0), "chest": (8, 0, 0), "hips": (-16, 0, 0)},
                  legs={"fl": {"to": f(13, 5.0, 2.2), "toe": 20}, "fr": {"to": f(9.5, -4.6, 3.6), "toe": 30}, "bl": f(-3.0, 3.4), "br": f(-5.0, -3.4)}, face=way(0, -42), ears=0.35, claws=1, jaw=16), c


WIDE = dict(d.FEET_CARRY, fl=(6.8, 3.7), fr=(4.6, -3.7))
CATCH = dict(WIDE, fr=(6.4, -4.6))


def c_over(yaw=0.0, pitch=-24.0, h=11.0, tip=-2.0, jaw=22.0, side=0.0, hang=0.0, feet=WIDE):
    """She stands over it, forefeet apart, and blows; hang: her head sinks below her shoulders."""
    f = spot(d.CARRY)
    return moved((C.pose(d.CARRY, way(0, tip), lean_up(0, side), at=f(0, side * 0.08, h), bend={"chest": (3, 0, 0)}, legs={g: f(*v) for g, v in feet.items()},
                         neck={"neck_base": (34 * hang, 0, 0), "neck_upper": (14 * hang, 0, 0)}, face=way(yaw, pitch), share=0.45 - 0.45 * hang, ears=0.05, jaw=jaw, tongue=0.8), d.CARRY))


def cat_keys():
    return {T["reach"]: c_reach(), T["sit"]: c_sit(), T["slide"]: c_slide(), T["slide1"]: c_slide(1.0), T["dig"]: c_dig(), T["stab"]: c_stab(), T["whip1"]: c_whip1(), T["whip2"]: c_whip2(),
            T["whip3"]: c_whip3(), T["dig2"]: c_dig2(), T["sweep"]: c_sweep(), T["brake"]: c_brake(), T["stop"]: c_stop(), T["gather"]: c_gather(), T["fold"]: moved(d.c_fold()),
            T["sunk"]: moved(d.c_fold(1.0)), T["held"]: moved(d.c_fold(1.0)), T["lower"]: moved(d.c_lower()), T["laid"]: moved(d.c_lower(24.0)),
            T["up"]: c_over(3, -34, 10.6, -5, 26, 0, 1.0), 6.34: c_over(-3, -30, 10.7, -5, 24, 0, 1.0), T["look"]: c_over(-46, 0, 11.4, 1, 18, 3), T["look"] + 0.24: c_over(-49, -2, 11.3, 0, 18, 3),
            T["sink"]: c_over(-8, -34, 10.2, -6, 24, -5, 0.9, CATCH), T["sink"] + 0.28: c_over(0, -30, 10.7, -4, 22, 0, 0.9, CATCH), LEN: moved(d.c_end())}


# === the hare's key poses ===================================================================================================
def h_trip():
    """Swept from under it: the rump goes up and on, the forelegs have nothing to run on."""
    h = (-31.4, -42.0, -20.0)
    return H.pose(h, way(-16, -40), lean_up(-16, 10), at=(h[0], 7.0, h[1]), bend={"chest": (10, -6, 0)}, legs={"fr": "tuck", "fl": "reach", "hr": {"fk": (50, 22, 30)}, "hl": "fold"},
                  neck={"neck": (-8, 0, 0), "head": (6, 0, 0)}, ears=0.5, spread=0.4, jaw=6), h


def h_over():
    """Rump over ears, rolled up small: along the ground, no higher than it must."""
    h = (-32.4, -55.0, -8.0)
    return H.pose(h, way(-8, -112), (0.1, 0.2, -1), at=(h[0], 11.0, h[1]), bend={"chest": (34, 0, 0)},
                  legs={"fr": "tuck", "fl": "loose", "hr": {"fk": (28, 8, 24)}, "hl": {"fk": (-4, 4, 20)}}, neck={"neck": (36, 0, 0), "head": (28, 0, 0)}, ears=-0.5, spread=0.5, jaw=8), h


def h_back():
    p, h = d.h_back()
    for b, x in (("thigh_right", -8), ("shin_right", 4), ("foot_right", 18), ("thigh_left", 24), ("shin_left", 6), ("foot_left", 24)):
        p[b] = {"rotation": [float(x), 0.0, 0.0]}
    return p, (-33.4, -64.5, h[2])


def hare_keys():
    return {HT["trip"]: h_trip(), HT["over"]: h_over(), HT["back"]: h_back(), HT["roll"]: moved(d.h_roll()), HT["lies"]: moved(d.h_lies(0.3)), HT["held"]: moved(d.h_lies()),
            T["held"]: moved(d.h_lies(0, 1, 5)), T["laid"] - 0.12: moved(d.h_let(0.6)), T["laid"] + 0.06: moved(d.h_let(0.7)), T["laid"] + 0.24: moved(d.h_dead()), LEN: moved(d.h_dead())}


# === the running ==============================================================================================================
# (Keys before 0 and past a run's end are never shown: they give it its speed at the join, so nothing starts from a standstill.)
HARE = {-0.36: (34, 53), 0.0: (34, 16), 0.36: (34, -21), 0.76: (34, -62), 0.87: (30, -71), 0.97: (20, -73.5), 1.08: (9, -66), 1.23: (-1, -52), 1.43: (-9, -32), 1.85: (-13.5, 11), 2.08: (-14, 36),
        2.17: (-17, 45), 2.27: (-26, 49), 2.36: (-33, 43), 2.46: (-35.5, 32), 2.64: (-35, 13.5), 2.80: (-34, -2.5), 2.98: (-32.5, -20.5), HT["trip"]: (-31.4, -42), 3.36: (-31, -59)}
HARE_TURN = {0.0: 0, 0.75: 0, 0.87: -44, 0.97: -96, 1.08: -138, 1.23: -152, 1.43: -168, 1.85: -180, 2.07: -181, 2.17: -146, 2.27: -92, 2.36: -40, 2.46: -10, 2.64: 4, 2.98: 6, HT["trip"]: -20}
CAT1 = ({-0.4: (34, 101), 0.0: (34, 52), 0.40: (34, 3), 0.72: (34, -36.8), T["reach"]: (34, -44.5), T["sit"]: (34, -57), T["slide"]: (33, -65)}, {0.0: 0, 0.72: 0, T["reach"]: -2, T["sit"]: -16, T["slide"]: -62})
CAT2 = ({T["slide1"]: (31.8, -66), T["dig"]: (27, -63.5), 1.48: (19.5, -56.5), 1.62: (7, -43), 1.82: (-7, -20), 2.0: (-13, 1.5), T["stab"]: (-14, 12.5), T["whip1"]: (-12.5, 17)},
        {T["dig"]: -122, 1.62: -138, 1.82: -162, 2.0: -178, T["stab"]: -180})
CAT3 = ({T["whip3"]: (-2.5, 38), T["dig2"]: (-9.5, 43), 2.68: (-17.5, 36), 2.82: (-24.5, 20), 2.98: (-29, 1), T["sweep"]: (-31, -18), 3.29: (-31.6, -28)}, {T["dig2"]: -36, 2.68: -26, 2.82: -16, 2.98: -8, T["sweep"]: -4})


def tail_line():
    return {0.0: (0, 0, -16, 4), 0.68: (0, 0, -6, 5), T["reach"]: (10, 0, 10, 6), T["sit"]: (34, 6, 26, 8), T["slide1"]: (50, 8, 36, 8), T["dig"]: (24, 6, 26, 6), 1.66: (-6, 0, 0, 5), 1.98: (-4, 0, 4, 6),
            T["stab"]: (-14, -2, 14, 7), T["whip1"]: (-40, -7, 30, 8), T["whip2"]: (-58, -10, 40, 8), T["whip3"]: (-50, -9, 40, 8), T["dig2"]: (-24, -6, 26, 6), 2.82: (4, 0, 4, 5), 3.08: (0, 0, 4, 6),
            T["sweep"]: (8, 2, 20, 8), T["brake"]: (0, 0, 60, 4), T["stop"]: (4, 2, 56, 5), T["fold"]: (0, 8, 40, -8), T["sunk"]: (10, 4, 28, -6), 4.4: (-6, -4, 18, -4), T["held"]: (6, 4, 12, -4),
            T["laid"]: (0, 2, -8, 4), T["up"]: (4, 3, -26, 10), 6.3: (-4, -3, -34, 8), T["look"]: (-8, -4, -28, 14), T["sink"]: (10, 5, -36, 8), LEN: (0, 0, -40, 6)}


PICK = 3.0                                                     # the hare's running feet lift clear of the ground at once, in the leaning turns too
KICKS = ((4.00, 1.0), (4.16, 0.8), (4.35, 0.6), (4.58, 0.3))


def kicks(t):
    return sum(a * ck.mk.pulse(t, k, 0.05, 0.02, 0.14) for k, a in KICKS)


class Film:
    def __init__(self):
        ln1 = hk.track({0.0: 0, 0.68: 0, T["reach"]: -10, T["sit"]: -38})
        ln2 = hk.track({T["dig"]: -26, 1.58: -20, 1.82: -10, 2.0: 0, T["stab"]: 8})
        ln3 = hk.track({T["dig2"]: 32, 2.72: 24, 2.90: 10, 3.05: 0, T["sweep"]: 0})
        run = lambda t0, t1, w, ln, **k: cm.Run(C, t0, t1, cm.Way(*w), lean=ln, curve=lambda t: 0.6 * ln(t), **k)  # noqa: E731
        self.c = cm.Part(C, LEN, cat_keys(), [run(0.0, T["sit"], CAT1, ln1, fade_out=0.20), run(T["dig"], T["stab"], CAT2, ln2, fade_in=0.08, fade_out=0.10, u0=0.30),
                                              run(T["dig2"], T["sweep"], CAT3, ln3, fade_in=0.08, fade_out=0.10, u0=0.30)],
                         feet=self.cat_feet(), tail=tail_line(), lag=d.LAG_C, layers=[self.cat_life])
        self.c.rows["fr"] = self.c.woven([x for x in self.c.rows["fr"] if x[2] == "ground" and not HIT - 0.12 < x[0] < HIT + 0.1])     # (that paw is not for running any more)
        lh = hk.track({0.0: 0, 0.74: 0, 0.86: -30, 0.97: -38, 1.10: -26, 1.30: -8, 1.5: 0, 2.05: 0, 2.15: 30, 2.27: 40, 2.38: 34, 2.54: 16, 2.70: 4, 2.9: 0, 3.08: 0, HT["trip"]: -10})
        self.h = cm.Part(H, LEN, hare_keys(), [cm.Run(H, 0.0, HT["trip"], cm.Way(HARE, HARE_TURN), lean=lh, curve=lambda t: 1.3 * lh(t), fade_out=0.05)], lag=d.LAG_H, layers=[self.hare_life], pick=PICK)

    def cat_feet(self):
        def put(pl, feet):
            f = spot(moved((None, pl))[1])
            return {g: f(*v) for g, v in feet.items()}
        dn, c = put(d.DOWN, d.FEET_DOWN), put(d.CARRY, d.FEET_CARRY)
        idle, at = moved(d.c_end())
        e = {g: (lambda q: (q[0], q[2]))(C.point(idle, at, C.seg[g][-1])) for g in C.seg}
        st = {"step": True, "lift": 1.6}
        w, k = put(d.CARRY, WIDE), put(d.CARRY, CATCH)
        return {"fl": [(3.80, 4.80, dn["fl"], {"come": 0.12}), (4.96, 7.60, w["fl"], st), (7.84, 99, e["fl"], st)],
                "fr": [(3.86, 4.94, dn["fr"], {"come": 0.12}), (5.12, 7.18, w["fr"], st), (7.32, 7.74, k["fr"], {"step": True, "lift": 1.0}), (7.98, 99, e["fr"], st)],
                "bl": [(3.74, 5.02, dn["bl"], {"come": 0.12}), (5.24, 7.44, c["bl"], st), (7.68, 99, e["bl"], st)],
                "br": [(3.80, 5.18, dn["br"], {"come": 0.12}), (5.40, 7.52, c["br"], st), (7.76, 99, e["br"], st)]}

    def cat_life(self, t, p, pl):
        w = ss(0.0, 0.25, t) * (1.0 - ss(T["gather"] - 0.1, T["fold"] - 0.08, t))
        if w > 0:                                                # her head is nailed to it, whatever the rest of her does
            q = hk.copy_pose(p)
            h, hp = self.h.at(t)
            C.aim_head(q, pl, vsub(H.point(h, hp, "chest"), C.point(p, pl, "head")), share=0.5, most=95.0)
            for b in ("neck_base", "neck_upper", "head"):
                p[b] = hk.mix({b: p.get(b, {})}, {b: q[b]}, w)[b]
        breath = hk.track({0.0: 0, T["fold"]: 0, T["sunk"]: 0.6, T["held"]: 0.8, T["laid"]: 0.8, T["up"]: 1.0, 6.4: 1.05, T["look"]: 0.8, T["sink"]: 1.0, LEN - 0.35: 0.8, LEN: 0})(t)
        u = 2 * math.pi * (t * 2.9 + 0.10 * math.sin(t * 2.3))       # (never two breaths quite alike)
        b, late = breath * math.sin(u), breath * math.sin(u - 0.8)
        p["ribs"] = {"scale": [1 + 0.11 * b, 1 + 0.06 * b, 1.0]}
        p["belly"] = {"scale": [1 + 0.06 * b, 1 + 0.045 * b, 1.0]}
        g = ss(T["laid"], T["up"], t)
        if g > 0:                                                # the breath moves the whole cat: the chest up, the head after it, the hips a little
            hk.add(p, "body", position=[0.0, 0.42 * b * g, 0.0])
            hk.add(p, "chest", rotation=[2.2 * b * g, 0, 0])
            hk.add(p, "neck_base", rotation=[-4.5 * late * g, 0, 0])
            hk.add(p, "head", rotation=[2.0 * late * g, 0, 0])
            hk.add(p, "hips", rotation=[-1.2 * late * g, 0, 0])
            hk.add(p, "jaw", rotation=[-3.0 * late * g, 0, 0])
        k = kicks(t - 0.02)
        if k:
            hk.add(p, "neck_base", rotation=[-5.0 * k, 3.0 * k, 0])
            hk.add(p, "chest", rotation=[-2.0 * k, 0, 2.5 * k])

    def hare_life(self, t, p, pl):
        a, top, b = HT["trip"], HT["over"], HT["back"]
        if t < a:                                                # the inside thigh skims the ground in the hardest lean, no lower
            y = H.low(p, pl, ["thigh_left", "thigh_right", "shin_left", "shin_right"])[0]
            hk.add(p, "hips", position=[0.0, max(0.0, -0.1 - y), 0.0])
        if a < t < b:                                            # off its feet for a moment only, then it rolls over its own shoulders on the ground
            hop = 2.6 * math.sin(math.pi * hk.clamp((t - a) / 0.15))
            y0 = H.point(*hare_at(a), "hips")[1]
            y = H.point(p, pl, "hips")[1] - H.low(p, pl, [q for q in H.model.by if not q.startswith(("ear", "whisker", "foot", "shin", "front_paw", "front_lower", "tail"))])[0] + hop
            k = ss(a, a + 0.07, t)
            hk.add(p, "hips", position=[0.0, y0 + (y - y0) * k - H.point(p, pl, "hips")[1], 0.0])
        w = ss(b - 0.03, b + 0.02, t) * (1.0 - ss(HT["held"], HT["held"] + 0.05, t))
        if w > 0:
            hk.add(p, "hips", position=[0.0, (0.05 - H.low(p, pl, H.BODY)[0]) * w, 0.0])
        if a < t < HT["held"] + 0.1:
            y = H.low(p, pl, [q for q in H.model.by if not q.startswith(("ear", "whisker"))])[0]
            if y < -0.1:
                hk.add(p, "hips", position=[0.0, -0.1 - y, 0.0])
            d.Film.ears_up(p, pl)
        w = ss(HT["over"] - 0.04, HT["over"] + 0.06, t) * (1.0 - ss(HT["roll"], HT["lies"], t))
        if w > 0:                                                # on its back it is still running
            for side, o in (("right", 0.0), ("left", 2.2)):
                v = math.sin((t - HT["over"]) * 2 * math.pi * 6.5 + o)
                hk.add(p, f"thigh_{side}", rotation=[24.0 * v * w, 0, 0])
                hk.add(p, f"shin_{side}", rotation=[14.0 * v * w, 0, 0])
        k = kicks(t)
        if k:
            for q, r in (("thigh_left", -58), ("shin_left", -20), ("foot_left", 20), ("thigh_right", -20)):
                hk.add(p, q, rotation=[r * k, 0, 0])

    def at(self, t):
        c, cp = self.c.at(t)
        h, hp = self.h.at(t)
        w = ss(T["fold"] - 0.01, T["fold"] + 0.07, t) * (1.0 - ss(T["laid"], T["laid"] + 0.10, t))
        if w > 0:
            d.Film.hold(self, t, c, cp, h, hp, w)
        g = ss(HIT - 0.09, HIT, t) * (1.0 - ss(HIT + 0.03, HIT + 0.085, t))
        if g > 0:
            C.steer(c, cp, "fr", d.ankle(h, hp), blend=g, rounds=8)
        d.Film.clear(C, c, cp)
        d.Film.clear(H, h, hp)
        for side in ("left", "right") if t < HT["trip"] else ():  # a toe its leg cannot lift out of the ground is turned up instead
            for _ in range(8):
                y = H.low(h, hp, [f"foot_{side}"])[0]
                if y > -0.35:
                    break
                old = list(h.get(f"foot_{side}", {}).get("rotation", [0.0] * 3))
                tries = []
                for step in (-8.0, 8.0):
                    h.setdefault(f"foot_{side}", {})["rotation"] = [old[0] + step, *old[1:]]
                    tries.append((H.low(h, hp, [f"foot_{side}"])[0], step))
                best = max(tries)
                h[f"foot_{side}"]["rotation"] = [old[0] + (best[1] if best[0] > y else 0.0), *old[1:]]
        return (c, cp), (h, hp)


_H = {}


def hare_at(t):
    if not _H:
        _H.update(hare_keys())
    return _H[t]


NAME, CLIP_A, CLIP_B, ARENA = "cheetah_hare_chase", "duet_cheetah_hare_chase_a", "duet_cheetah_hare_chase_b", 90.0
ABOUT = (" Cheetah and scrub hare, the chase (cheetah_hare_chase, tools/cheetah_hare_chase.py, docs/plans/cheetah.md): the hunt as it normally goes, two jinks, the paw that sweeps its hind feet away, one bite, "
         "and she stands over it and blows.")
NEAR = hk.track({0.0: 23, 0.9: 22.5, 1.5: 26, 2.1: 23.5, 2.7: 23.5, 3.4: 21, 4.0: 19, LEN: 18})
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
            "beats": [ev(T["reach"], "paw_misses"), ev(T["sit"], "cat_slide"), ev(T["stab"], "paw_misses_again"), ev(T["whip1"], "cat_slide_again"), on(HIT, "paw_sweep", "leg_fr_paw", "foot_right", 1.5), ev(HT["back"], "hare_down"),
                      ev(T["brake"], "cat_stops"), on(T["fold"], "nape_bite", "jaw", "neck", 1.2), ev(T["held"], "hare_still"), ev(T["laid"], "hare_let_go"), ev(T["up"], "cat_blows")]}


def bake():
    d.bake(sys.modules[__name__], after=HT["held"])


if __name__ == "__main__":
    d.main(sys.argv[1:] or ["deep"], sys.modules[__name__])
