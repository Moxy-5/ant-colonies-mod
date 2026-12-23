"""The cheetah catches a scrub hare: a duet (2026-12-22, docs/plans/cheetah.md; the way of working docs/ANIMATION-GUIDE.md).

The story. The hare is slower and knows it, so it waits: only when her claws hang over its tail does it double back under her
chin. She sits down into the turn and slides past. She comes again; it has no room to turn, so it goes straight UP, and she
ploughs through beneath it. She stands and looks for it everywhere but where it is: flat on the ground right behind her own
tail. Her tail finds it. One ear springs up. They look at each other for one long beat. Then it plays the trick that saved it a second
time, and this time she does not run: she has turned round, sat down, and waits for it to come down. One paw. She folds her
whole length down to something so small, holds it till it is still, stands up tall with it in her mouth (no other prey of hers can be
carried), looks round for thieves, lays it down, and keeps a paw on it: this time you stay.

Three rival versions were drawn. The ground is the prey's (the hiding place, the tail, the ear); from the hunter's come the
trick that works once, the carrying and the paw that stays.

    python tools/cheetah_hare_duet.py keys c|h [t0 t1]        the key poses alone, each with the other as it is at that moment
    python tools/cheetah_hare_duet.py sheet A B N [black] [cams=side,three] [half=24] [out=x.png]
    python tools/cheetah_hare_duet.py film out.mp4 [A B] [slow=3] [cams=side,three] [half=26]
    python tools/cheetah_hare_duet.py watch out [A B] [cams=side,three] [half=24]     a file for each camera to look at
    python tools/cheetah_hare_duet.py deep | feet             how deep they are in each other and the ground; feet out of reach
    python tools/cheetah_hare_duet.py bake                    both clips and the duet into the game's files (then: duets.py write cheetah)
"""
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import cheetah_hare_kit as ck  # noqa: E402
import cheetah_hare_motion as cm  # noqa: E402
import hunt_kit as hk  # noqa: E402
from cheetah_hare_kit import UP, lean_up, way  # noqa: E402
from hunt_kit import ss  # noqa: E402
from model_parts import vadd, vsub  # noqa: E402

C, H = ck.Cat(), ck.Hare()
LEN = 14.2
NAPE = [0.0, 7.2, -2.8]                                       # on the hare's chest: where she holds it
GRIP = [0.0, 15.5, -13.9]                                     # in her head: between her jaws, a little behind her lips
C.MOUTH = GRIP
LIMP = {"chest": (46, 0, 0), "neck": (50, 0, 8), "head": (28, 0, 6), "front_upper_left": (46, 0, 4),
        "front_lower_left": (-10, 0, 0), "front_paw_left": (24, 0, 0), "front_upper_right": (32, 0, -4), "front_lower_right": (-16, 0, 0), "front_paw_right": (30, 0, 0),
        "thigh_left": (70, 0, 4), "shin_left": (24, 0, 0), "foot_left": (34, 0, 0), "thigh_right": (84, 0, -4), "shin_right": (34, 0, 0), "foot_right": (40, 0, 0)}


def spot(pl):
    """f(ahead, left[, up]): the stage point there from a place."""
    d, l = ck.mk.stage_vectors(pl[2])

    def f(a, b=0.0, y=None):
        x, z = pl[0] + d[0] * a + l[0] * b, pl[1] + d[1] * a + l[1] * b
        return (x, z) if y is None else (x, y, z)
    return f


# === when =================================================================================================================
T = dict(sit=1.14, slide=1.42, dig=1.64, under=2.32, sunk0=2.44, plough=2.60, brake=2.92, stop=3.18, sniff=3.42, sniff2=3.78, tall=4.10, tall2=4.42,
         other=4.72, touch=5.02, ear=5.10, back=5.52, low=6.30, stare=6.58, dip=6.73, whirl=6.94, waits=7.14, sink=7.23, waits2=7.33, draw=7.39, hook=7.46, pull=7.58, after=7.80,
         fold=8.26, sunk=8.52, held=9.36, rise=9.84, carry=10.16, carry2=11.02, lower=11.54, laid=11.78, drawn=12.02, paw=12.22, dips=12.38, unsure=12.54, down=12.70, paw2=13.38, off=13.60, end=LEN)
HT = dict(load=1.96, off=2.07, apex=2.42, twist=2.64, land=2.82, squash=2.92, flat=3.08, ear=5.10, press=6.52, load2=6.60, off2=6.70, apex2=7.09, hook=7.46,
          pull=7.58, over=7.69, back=7.82, roll=7.98, lies=8.14, held=8.26)
STAND = (0.0, 40.0, -180.0)                                   # where she stops and looks for it
HID = (-4.0, 8.0, 0.0)                                       # where it lies hidden
WAIT = (0.0, 22.0, 0.0)                                       # where she sits and waits for it to come down
DOWN = (0.0, 7.5, 0.0)                                        # where she folds down on it


# === the cheetah's key poses ==================================================================================================
def c_sit():
    """The jink: she sits her rump down and digs in, her head already turned after it."""
    c = (9.0, -24.0, -8.0)
    f, y = spot(c), -10
    return C.pose(c, way(y, 17), lean_up(y, -26), at=f(0, 0, 7.8), bend={"waist": (8, 10, 0), "chest": (-4, 14, 0), "hips": (-20, -8, 0)},
                  legs={"fl": f(15, 5), "fr": f(13, -1), "bl": f(1, 7), "br": f(-2, -2)}, face=way(-52, -22), ears=0.5, claws=1, jaw=8), c


def c_slide():
    """Still sliding on: down behind, propped on her forelegs, looking back after it over her shoulder."""
    c = (7.6, -36.0, -50.0)
    f, y = spot(c), -52
    return C.pose(c, way(y, 24), lean_up(y, -22), at=f(0, 0, 7.8), bend={"waist": (2, 14, 0), "chest": (-2, 18, 0), "hips": (-22, -10, 0)},
                  legs={"fr": f(12.0, -3), "fl": f(9.5, 4.0), "br": f(1, -5), "bl": f(-2, 5)}, face=way(-138, -10), ears=0.4, claws=1, jaw=6), c


def c_dig():
    """Out of the turn: all of her over the hind feet, the front already thrown round."""
    c = (4.0, -37.5, -128.0)
    f, y = spot(c), -128
    return C.pose(c, way(y, 24), lean_up(y, -24), at=f(0, 0, 9.4), bend={"waist": (-2, 10, 0), "chest": (-4, 14, 0), "hips": (-14, -8, 0)},
                  legs={"fr": {"fk": (-30, -46, 40)}, "fl": {"fk": (-52, -14, 24)}, "br": f(-5, -3), "bl": f(-2, 5)}, face=way(-176, -4), ears=0.5, claws=1, jaw=4), c


def c_under():
    """She ploughs through beneath it, chest down, both paws clapping on empty ground."""
    c = (-1.0, 2.0, -180.0)
    f = spot(c)
    return C.pose(c, way(180, -20), at=f(0, 0, 9.2), bend={"chest": (10, 0, 0), "hips": (-4, 0, 0)},
                  legs={"fl": f(16, 3), "fr": f(17.5, -3), "bl": {"to": f(-9, 3, 0.9), "toe": 35}, "br": {"to": f(-13, -3, 2.5), "toe": 50}},
                  face=way(180, -38), ears=0.6, claws=1, jaw=12), c


def c_sunk0():
    """The ground takes her: chest and elbows go down, the hips ride on after them."""
    c = (-0.8, 13.0, -180.0)
    f = spot(c)
    return C.pose(c, way(180, -25), at=f(0, 0, 8.7), bend={"chest": (15, 0, 0), "hips": (-10, 0, 0)},
                  legs={"fl": f(14.5, 3.6), "fr": f(15, -3.8), "bl": {"to": f(-7, 3, 0.4), "toe": 20}, "br": {"to": f(-9, -3, 1.2), "toe": 40}},
                  face=way(180, -48), ears=0.7, claws=1, jaw=12), c


def c_plough():
    c = (-0.6, 23.0, -180.0)
    f = spot(c)
    return C.pose(c, way(180, -23), at=f(0, 0, 9.4), bend={"chest": (12, 0, 0), "hips": (-16, 0, 0)},
                  legs={"fl": f(15, 3), "fr": f(12.5, -3.4), "bl": f(-3, 4), "br": {"to": f(-7, -4, 0.3), "toe": 16}},
                  face=way(180, -44), ears=0.4, ear_l=(34, 52), claws=1, jaw=8), c


def c_brake():
    """The rump comes down again and everything in front has stopped."""
    c = (0.0, 36.0, -180.0)
    f = spot(c)
    return C.pose(c, way(180, 9), at=f(0, 0, 9.6), bend={"waist": (6, 0, 0), "chest": (4, 0, 0), "hips": (-20, 0, 0)},
                  legs={"fl": f(10.6, 2.6), "fr": f(12.8, -2.6), "bl": f(-4.5, 2.6), "br": f(-2, -2.8)}, face=way(180, -34), ears=0.3, claws=1, jaw=6), c


FEET_STOP = dict(fl=(6.6, 2.4), fr=(9.0, -2.4), bl=(-8.5, 2.6), br=(-6.0, -2.8))


def c_stand(face, pitch=4.0, h=11.2, lift=None, bend=None, feet=None, neck=0.4, **kw):
    f = spot(STAND)
    legs = {g: f(*v) for g, v in {**FEET_STOP, **(feet or {})}.items()}
    if lift:
        legs["fl"] = {"to": f(11.0, 2.2, lift), "flat": 0}
    kw = {"ears": 0.0, **kw}
    return C.pose(STAND, way(180, pitch), at=f(0, 0, h), bend=bend or {"chest": (-4, 0, 0)}, legs=legs, face=face, share=neck, **kw), STAND


def c_stop():
    return c_stand(way(180, -30), pitch=-4, h=11.2, ears=0.1, jaw=4)


def c_sniff(more=0.0):
    """Nose at the ground where it ought to be."""
    f = spot(STAND)
    legs = {g: f(*v) for g, v in FEET_STOP.items()}
    return C.pose(STAND, way(180, -17), at=f(0, 0, 10.8), bend={"chest": (8, 0, 0), "hips": (-8, 0, 0)}, legs=legs,
                  mouth=f(17.5 + more, -1.5 * more, 2.0), face=way(180 + 6 * more, -58), ears=0.0), STAND


def c_tall():
    """Up she comes: tall, one paw forgotten in the air, looking far ahead. It is not there."""
    return c_stand(way(168, 8), pitch=7, h=11.2, lift=5.0, neck=0.2)


def c_tall2():
    return c_stand(way(128, 4), pitch=6, h=11.2, lift=4.4, neck=0.5, bend={"chest": (-4, 8, 0)})


def c_other():
    """The other way. Not there either."""
    return c_stand(way(208, 6), pitch=6, h=11.2, lift=3.4, neck=0.4, bend={"chest": (-3, -6, 0)})


def c_touch():
    """Her tail has touched something."""
    return c_stand(way(204, 4), pitch=4, h=11.1, neck=0.4, bend={"chest": (-3, -5, 0)}, ear_l=(34, 52), ears=0.0)


def c_back(low=0.0):
    """She looks round over her shoulder. Nobody moves."""
    f = spot(STAND)
    p, pl = c_stand(way(230, 0), pitch=-2.5 * low, h=10.9 - 0.7 * low, bend={"waist": (-3, -14, 0), "chest": (-7, -26, 0)}, brow=0.7)
    C.aim_head(p, pl, vsub((HID[0] - 6, 5, HID[1]), C.point(p, pl, "head")), share=0.5, most=100.0)
    return p, pl


def c_whirl():
    """Round on her hind feet, the front thrown over: she is under it before it is at the top."""
    c = (-5.0, 32.0, -92.0)
    f, y = spot(c), -92
    return C.pose(c, way(y + 12, 24), lean_up(y, 24), at=f(0, 0, 9.6), bend={"waist": (0, -14, 0), "chest": (-2, -18, 0), "hips": (-16, 10, 0)},
                  legs={"fl": {"fk": (-20, -58, 40)}, "fr": {"fk": (-54, -20, 28)}, "bl": (-1.0, 34.0), "br": (2.0, 28.5)}, face=way(-20, 22), ears=0.2, claws=1), c


def c_dip():
    """It is up. She drops her front and her hips together: all of her gathers for the turn."""
    f = spot(STAND)
    p, pl = c_stand(way(230, 0), pitch=3, h=8.9, bend={"waist": (4, -12, 0), "chest": (2, -24, 0), "hips": (-12, 4, 0)}, brow=0.6)
    C.aim_head(p, pl, vsub((HID[0], 17, HID[1]), C.point(p, pl, "head")), share=0.5, most=100.0)
    return p, pl


def c_waits(up=0.0, sink=0.0, draw=0.0):
    """The same trick again. This time she has sat down and looks up. sink: her shoulders as she lands; draw: the paw drawn back."""
    f = spot(WAIT)
    fr = {"to": f(5.0, -2.8, 2.2 + 2.0 * draw), "toe": 35, "flat": 0.4} if draw else f(5.6, -2.6)
    return C.pose(WAIT, way(-3 * draw, 43 + up - 17 * sink - 4 * draw), lean_up(0, 7 * draw), at=f(0, 0, 8.9 - 1.0 * sink), bend={"waist": (6, 0, 0), "chest": (8 + 8 * sink, 0, 0), "hips": (-14, 8 * sink, 0)},
                  legs={"fl": f(6.8, 2.6), "fr": fr, "bl": f(0.5, 4), "br": f(-0.5, -4)}, face=way(-3, 44 - 1.4 * up - 8 * draw), ears=0), WAIT


def ankle(q, h):
    """Where her paw lies on the hare's right hind foot: over the ankle, from outside."""
    return H.point(q, h, "foot_right", [-1.7, 1.1, 0.8])


def c_hook():
    """One paw from above and outside, its toes round the foot."""
    c = (WAIT[0], WAIT[1] - 1.0, 0.0)
    f = spot(c)
    t = ankle(*h_hook())
    return C.pose(c, way(0, 25), at=f(0, 0, 10.0), bend={"waist": (2, 0, 0), "chest": (6, 0, 0), "hips": (-18, 0, 0)},
                  legs={"fr": {"to": t, "toe": 40, "flat": 0.8}, "fl": f(7.8, 2.8), "br": (-0.5, 22.5), "bl": (4.0, 21.5)}, face=way(-6, 4), ears=0.3, claws=(0, 1, 0, 0), jaw=5), c


def c_pull():
    """Down and toward her: the foot goes with the paw."""
    c = (WAIT[0], WAIT[1] - 2.5, 0.0)
    f = spot(c)
    t = ankle(*h_pull())
    return C.pose(c, way(0, 14), at=f(0, 0, 9.6), bend={"waist": (2, 0, 0), "chest": (8, 0, 0), "hips": (-14, 0, 0)},
                  legs={"fr": {"to": t, "toe": 40, "flat": 0.8}, "fl": f(9, 3), "br": (-0.5, 22.5), "bl": (4.0, 21.5)}, face=way(-6, -14), ears=0.4, claws=(0, 1, 0, 0), jaw=8), c


def c_after():
    """The paw goes on down with it, and she after the paw."""
    c = (0.0, 14.5, 0.0)
    f = spot(c)
    return C.pose(c, way(0, -8), at=f(0, 0, 9.8), bend={"chest": (6, 0, 0), "hips": (-8, 0, 0)},
                  legs={"fr": f(17.0, -4.2), "fl": f(9.0, 4.0), "br": f(-6, -3.4), "bl": f(-8.5, 3.6)}, face=way(-4, -38), ears=0.4, claws=(1, 1, 0, 0), jaw=8), c


FEET_DOWN = dict(fl=(14.0, 5.4), fr=(9.0, -5.0), bl=(-6.0, 3.4), br=(-8.0, -3.4))


def c_fold(sink=0.0):
    """The tall cat folds herself: elbows down, her mouth over its neck; then her rump comes down too."""
    f = spot(DOWN)
    q, h = h_held()
    n = H.point(q, h, "chest", NAPE)
    return C.pose(DOWN, way(0, -25 + 10 * sink), at=f(0, 0, 9.0 - 1.3 * sink), bend={"waist": (3, 0, 0), "chest": (6, 0, 0), "hips": (-20 - 4 * sink, 0, 0)},
                  legs={g: f(*v) for g, v in FEET_DOWN.items()}, mouth=vadd(n, [0.0, 0.4, 0.0]), face=way(0, -44),
                  ears=0.25, claws=(1, 1, 0, 0), jaw=19, blink=0.35), DOWN


CARRY = (0.0, 6.0, 0.0)


FEET_CARRY = dict(fl=(6.4, 2.6), fr=(3.8, -2.6), bl=(-6.5, 2.4), br=(-9.0, -2.4))


def c_carry(yaw=0.0, pitch=2.0, h=11.7, jaw=19.0):
    """Tall, her neck out in front of her so what hangs there swings clear of her legs."""
    f = spot(CARRY)
    return C.pose(CARRY, way(0, 4), at=f(0, 0, h), bend={"chest": (-4, 0, 0)}, legs={g: f(*v) for g, v in FEET_CARRY.items()},
                  neck={"neck_base": (8, 0, 0), "neck_upper": (-4, 0, 0)}, face=way(yaw, pitch), share=0.3, ears=0, jaw=jaw), CARRY


def c_rise():
    """Her forefeet under her again, and up: neck, shoulders, head."""
    f = spot(CARRY)
    return C.pose(CARRY, way(0, -8), at=f(0, 0, 10.4), bend={"chest": (4, 0, 0), "hips": (-10, 0, 0)}, legs={g: f(*v) for g, v in FEET_CARRY.items()},
                  neck={"neck_base": (20, 0, 0), "neck_upper": (6, 0, 0)}, face=way(0, -30), share=0.3, ears=0.1, jaw=19), CARRY


def c_lower(jaw=19.0):
    """Down again with it, gently."""
    f = spot(CARRY)
    q, h = h_dead()
    n = H.point(q, h, "chest", NAPE)
    return C.pose(CARRY, way(0, -16), at=f(0, 0, 9.8), bend={"waist": (2, 0, 0), "chest": (6, 0, 0), "hips": (-12, 0, 0)},
                  legs={g: f(*v) for g, v in FEET_CARRY.items()}, mouth=vadd(n, [0.0, 0.4, 0.0]), face=way(4, -44),
                  ears=0.1, jaw=jaw), CARRY


def on_it():
    return H.point(*h_dead(), "chest", ON)


def c_paw(over=0.0, back=0.0, face=(-10, -30), open_=4.0, h=10.9, pitch=-2):
    """The paw comes out over it and hangs there from the wrist: is it going to go up again? Then it comes down: this time you stay."""
    f = spot(CARRY)
    t = on_it()
    fr = {"to": (t[0], t[1] + over, t[2] + back), "toe": 62, "flat": 0.9} if over else {"to": t, "flat": 1.0}
    return C.pose(CARRY, way(0, pitch), lean_up(0, 5), at=f(0.4, 0.5, h), bend={"chest": (4, 0, 0)}, legs={**{g: f(*v) for g, v in FEET_CARRY.items()}, "fr": fr},
                  face=way(*face), share=0.4, ears=0.1, jaw=open_, tongue=0.6 if open_ > 10 else 0.0), CARRY


def c_drawn(x=5.0, z=2.6, toe=50, face=(-6, -36), jaw=6):
    """The paw comes up low under her own chest first, then out in front of her: never so near that the elbow has to go over her back."""
    f = spot(CARRY)
    legs = {**{g: f(*v) for g, v in FEET_CARRY.items()}, "fr": {"to": f(x, -3.4, z), "toe": toe, "flat": 0.8}}
    return C.pose(CARRY, way(0, -4), lean_up(0, 4), at=f(0.2, 0.4, 10.6), bend={"chest": (4, 0, 0)}, legs=legs, face=way(*face), share=0.4, ears=0.1, jaw=jaw, tongue=0.4 if jaw > 10 else 0.0), CARRY


def c_off():
    """Lifted clear of it, and back."""
    f = spot(CARRY)
    legs = {**{g: f(*v) for g, v in FEET_CARRY.items()}, "fr": {"to": f(10.2, -3.4, 5.8), "toe": 50, "flat": 0.8}}
    return C.pose(CARRY, way(0, 0), lean_up(0, 4), at=f(0.2, 0.4, 11.0), legs=legs, face=way(-22, 2), share=0.4, ears=0.05, jaw=14, tongue=0.4), CARRY


def c_end():
    return C.clip("idle", 0.0), CARRY


def cat_keys():
    return {T["sit"]: c_sit(), T["slide"]: c_slide(), T["dig"]: c_dig(), T["under"]: c_under(), T["sunk0"]: c_sunk0(), T["plough"]: c_plough(), T["brake"]: c_brake(), T["stop"]: c_stop(),
            T["sniff"]: c_sniff(), T["sniff2"]: c_sniff(1.0), T["tall"]: c_tall(), T["tall2"]: c_tall2(), T["other"]: c_other(), T["touch"]: c_touch(),
            T["back"]: c_back(), T["low"] - 0.25: c_back(), T["low"]: c_back(1.0), T["stare"]: c_back(1.2), T["dip"]: c_dip(), T["whirl"]: c_whirl(), T["waits"]: c_waits(0, 0.6), T["sink"]: c_waits(0, 1.0), T["waits2"]: c_waits(2.0),
            T["draw"]: c_waits(0.0, 0.0, 1.0), T["hook"]: c_hook(), T["pull"]: c_pull(),
            T["after"]: c_after(), T["fold"]: c_fold(), T["sunk"]: c_fold(1.0), T["held"]: c_fold(1.0), T["rise"]: c_rise(), T["carry"]: c_carry(-4), T["carry2"]: c_carry(-32),
            T["lower"]: c_lower(), T["laid"]: c_lower(), T["laid"] + 0.10: c_lower(26.0), T["drawn"] - 0.03: c_drawn(), T["drawn"] + 0.07: c_drawn(9.4, 6.0, 60), T["paw"]: c_paw(3.2, 1.6), T["dips"]: c_paw(1.5, 0.8, (-6, -36)), T["unsure"]: c_paw(3.0, 1.2, (-6, -34)),
            T["down"]: c_paw(0.0, 0.0, (-6, -34)), T["down"] + 0.24: c_paw(0.0, 0.0, (-16, -8), 14.0), T["paw2"]: c_paw(0.0, 0.0, (-34, 4), 20.0), T["off"] - 0.02: c_off(), T["off"] + 0.13: c_drawn(6.0, 2.2, 30, (-14, 2), 13), LEN: c_end()}


# === the hare's key poses =====================================================================================================
def h_load():
    """No room left: down it goes, to go up."""
    h = (-3.0, 11.0, -180.0)
    f = spot(h)
    return H.pose(h, way(180, 14), at=f(0, 0, 4.7), bend={"chest": (6, 0, 0)}, legs={"fl": f(4, 0.9), "fr": f(3.6, -0.9), "hl": f(0.6, 1.8), "hr": f(0.2, -1.8)},
                  face=way(180, 10), ears=0.7), h


def h_off():
    h = (-3.0, 11.5, -180.0)
    f = spot(h)
    return H.pose(h, way(180, 66), at=f(0.5, 0, 9.0), bend={"chest": (-10, 0, 0)}, legs={"fl": "tuck", "fr": "loose", "hl": {"fk": (62, 36, 30)}, "hr": {"fk": (58, 34, 34)}},
                  face=way(180, 40), ears=0.8, jaw=4), h


def h_apex():
    """Upright on nothing, its white belly out, twisting; she is going by underneath."""
    h = (-4.0, 11.5, -150.0)
    f = (h[0], h[1])
    return H.pose(h, way(180, 82), way(35, 0), at=(f[0], 23.5, f[1]), bend={"chest": (-10, -20, 0)},
                  legs={"fl": "reach", "fr": "loose", "hl": "fold", "hr": {"fk": (14, 12, 28)}}, face=way(215, 10), ears=0.12, spread=0.8), h


def h_twist():
    """Round it comes in the air, the feet reaching for the ground."""
    h = (-5.2, 8.4, -60.0)
    return H.pose(h, way(-40, 34), at=(h[0], 15.5, h[1]), bend={"chest": (4, 10, 0)},
                  legs={"fl": {"fk": (-20, -20, 20)}, "fr": {"fk": (-34, -10, 20)}, "hl": {"fk": (10, 10, 20)}, "hr": {"fk": (20, 14, 26)}}, face=way(-20, -10), ears=0.35, spread=0.6), h


def flat_legs():
    f = spot(HID)
    return {"fl": f(5, 1.2), "fr": f(4.6, -1.2), "hl": f(-0.4, 2.0), "hr": f(-0.4, -2.0)}


def h_land():
    f = spot(HID)
    return H.pose(HID, way(0, 8), at=f(0, 0, 6.0), legs=flat_legs(), face=way(0, -6), ears=0.3), HID


def h_flat(ear=1.05, sink=0.0, head=0.0):
    """Flat as a stone, ears down its back. She cannot see it if it does not move."""
    f = spot(HID)
    return H.pose(HID, way(0, -4), at=f(0, 0, 3.4), low=0.05 - sink, bend={"chest": (10, 0, 0)}, legs=flat_legs(),
                  neck={"neck": (30 - 14 * head, 0, 0), "head": (-30 + 14 * head, 0, 0)}, ear_l=1.05, ear_r=ear), HID


def h_load2():
    f = spot(HID)
    return H.pose(HID, way(0, 10), at=f(0, 0, 4.4), bend={"chest": (8, 0, 0)}, legs=flat_legs(), face=way(0, 12), ears=0.7), HID


def h_off2():
    f = spot(HID)
    return H.pose(HID, way(0, 62), at=f(1.0, 0, 9.0), bend={"chest": (-10, 0, 0)}, legs={"fl": "tuck", "fr": "loose", "hl": {"fk": (62, 36, 30)}, "hr": {"fk": (58, 34, 34)}},
                  face=way(0, 34), ears=0.8, jaw=4), HID


def h_apex2():
    """The trick that saved it."""
    h = (-3.2, 5.0, 0.0)
    return H.pose(h, way(0, 74), way(200, 14), at=(h[0], 26.0, h[1]), bend={"chest": (-12, -10, 0)},
                  legs={"fl": "loose", "fr": "reach", "hl": "fold", "hr": {"fk": (22, 14, 30)}}, face=way(-28, -4), ears=0.1, spread=0.8), h


def h_hook():
    """Coming down as it did before, feet first; and one hind foot is held."""
    h = (-2.4, -0.5, 0.0)
    return H.pose(h, way(0, 34), lean_up(0, -6), at=(h[0], 13.0, h[1]), bend={"chest": (0, 0, 0)},
                  legs={"fr": "reach", "fl": "loose", "hr": {"fk": (48, 30, 40)}, "hl": {"fk": (10, 6, 24)}}, face=way(0, 4), ears=0.3, spread=0.6), h


def h_pull():
    """The foot goes back and down with the paw, the rest falls on over it, nose first."""
    h = (-2.1, -3.6, 0.0)
    return H.pose(h, way(0, -38), lean_up(0, -14), at=(h[0], 11.0, h[1]), bend={"chest": (10, 0, 0)},
                  legs={"fr": "reach", "fl": "reach", "hr": {"fk": (66, 44, 44)}, "hl": {"fk": (30, 8, 30)}}, face=way(0, -8), ears=0.1, spread=0.6, jaw=8), h


def h_over():
    """Head over heels."""
    h = (-1.8, -7.5, 0.0)
    return H.pose(h, way(0, -104), (0, 0.2, -1), at=(h[0], 9.8, h[1]), bend={"chest": (16, 0, 0)}, legs={"fr": "tuck", "fl": "tuck", "hr": {"fk": (52, 30, 40)}, "hl": "fold"},
                  neck={"neck": (30, 0, 0), "head": (26, 0, 0)}, ears=-0.55, spread=0.5, jaw=8), h


def h_back():
    h = (-1.0, -11.0, 60.0)
    return H.pose(h, way(180, -6), (0.35, -1, 0), at=(h[0], 4.8, h[1]), low=0.05, bend={"chest": (10, 0, 0)},
                  legs={"fr": "loose", "fl": "tuck", "hr": {"fk": (-20, -10, 20)}, "hl": {"fk": (20, 10, 30)}}, neck={"neck": (34, 0, 0), "head": (20, 0, 0)}, ears=-0.5, jaw=8), h


LAY = (0.0, -10.6, 178.0)


def h_roll():
    """Its own turn carries it on over its hip, on the ground."""
    h = (-0.4, -11.2, 130.0)
    return H.pose(h, way(176, 2), (0.9, -0.42, 0), at=(h[0], 4.0, h[1]), low=0.05, bend={"chest": (12, 0, 0)},
                  legs={"fr": "loose", "fl": "tuck", "hr": {"fk": (10, 6, 24)}, "hl": {"fk": (40, 20, 30)}}, neck={"neck": (22, 0, 0), "head": (12, 0, 0)}, ears=0.2, jaw=8), h


def h_lies(kick=0.0, limp=0.0, jaw=8.0):
    """On its side, its head come round to her."""
    f = spot(LAY)
    k = 1.0 - limp
    return H.pose(LAY, way(174, 4 * k), (1, 0.2, 0), at=f(0, 0, 3.0), low=0.05, bend={"chest": (22, 0, 0)},
                  legs={"fl": {"fk": (20 + 14 * limp, -30, 30)}, "fr": {"fk": (40, -30, 30)}, "hr": {"fk": (40, 22, 30)}, "hl": {"fk": (18 - 40 * kick + 30 * limp, 10 - 20 * kick + 14 * limp, 26)}},
                  neck={"neck": (42, 0, 0), "head": (24, 0, 0)}, ear_l=(40, 0, 0), ear_r=(60, 0, 20), jaw=jaw), LAY


def h_held():
    return h_lies()


DEAD = (0.0, -8.4, 178.0)
ON = [1.75, 5.6, -0.6]                                         # on the hare's side, where her paw comes down


def h_dead():
    """Where she lays it: the game's own dead hare."""
    q = H.clip("dead", 0.0)
    n = H.point(q, DEAD, "chest", NAPE)
    h = (2 * DEAD[0] - n[0] - 1.0, DEAD[1] * 2 - n[2] + 0.5, DEAD[2])
    return q, h


def h_let(done=0.0):
    """Laid down as she held it, most of its head's way done while her muzzle hides it; the rest drops when she lets go."""
    q, h = h_dead()
    held = h_lies(0, 1, 5)[0]
    m = hk.mix(held, q, done)
    return {**q, **{b: m[b] for b in ("neck", "head", "chest", "jaw") if b in m}}, h


def hare_keys():
    return {HT["load"]: h_load(), HT["off"]: h_off(), HT["apex"]: h_apex(), HT["twist"]: h_twist(), HT["land"]: h_land(), HT["squash"]: h_flat(0.5, 0.2, 1.0), HT["flat"]: h_flat(),
            HT["ear"] - 0.04: h_flat(), HT["ear"] + 0.06: h_flat(0.0, 0.0, 0.8), HT["press"]: h_flat(0.0, 0.0, 0.9), HT["load2"]: h_load2(), HT["off2"]: h_off2(),
            HT["apex2"]: h_apex2(), HT["hook"]: h_hook(), HT["pull"]: h_pull(), HT["over"]: h_over(), HT["back"]: h_back(), HT["roll"]: h_roll(), HT["lies"]: h_lies(0.3), HT["held"]: h_lies(),
            T["held"]: h_lies(0, 1, 5), T["laid"] - 0.12: h_let(0.6), T["laid"] + 0.06: h_let(0.7), T["laid"] + 0.24: h_dead(), LEN: h_dead()}


_K = {}


def hare_keys_at(t):
    if not _K:
        _K.update(hare_keys())
    return _K[t]


# === the running ==============================================================================================================
def ways():
    """Both their ways over the ground while they run."""
    # (the keys before 0 are never shown: they give both their speed at the join, so nothing starts from a standstill)
    cat1 = cm.Way({-0.4: (8, 93.5), 0.0: (8, 62), 0.55: (8, 18.6), 0.82: (8.4, -2.8), T["sit"]: c_sit()[1][:2], T["slide"]: c_slide()[1][:2]}, {0.0: 0, 0.8: 0, T["sit"]: -8, T["slide"]: -50})
    d, u = c_dig()[1], c_under()[1]
    cat2 = cm.Way({T["slide"]: c_slide()[1][:2], T["dig"]: d[:2], 1.80: (1.6, -31), 2.02: (-0.6, -15), T["under"]: u[:2], T["plough"]: (-0.6, 23)},
                  {T["slide"]: -50, T["dig"]: -128, 1.80: -166, 2.02: -180, T["plough"]: -180})
    hare = cm.Way({-0.4: (8, 52.5), 0.0: (8, 26), 0.4: (8, -0.5), 0.8: (8, -30), 0.98: (6.8, -44), 1.09: (1.0, -49.5), 1.20: (-6.5, -45), 1.37: (-9.5, -28), 1.6: (-7, -8.5), HT["load"]: (-3, 11)},
                  {0.0: 0, 0.84: 0, 0.98: -34, 1.09: -86, 1.20: -146, 1.37: -176, 1.6: -186, HT["load"]: -180})
    return cat1, cat2, hare


LAG_C = {"head": -0.05, "neck": -0.02, "chest": 0.0, "hips": 0.03, "leg_": 0.0, "ear_": -0.08, "jaw": 0.0}
LAG_H = {"head": -0.01, "ear_": 0.03, "neck": 0.0}


def tail_line():
    t = T
    return {0.0: (0, 0, -16, 4), 0.8: (0, 0, -6, 5), t["sit"]: (30, 6, 24, 8), t["slide"]: (46, 8, 36, 8), t["dig"]: (24, 6, 30, 6), 1.85: (-6, 0, 4, 5),
            t["under"]: (0, 0, 52, 6), t["plough"]: (0, 0, 72, 4), t["brake"]: (6, 0, 50, 5), t["stop"]: (0, 0, 14, 6), t["sniff"]: (-10, -4, 2, 8), t["sniff2"]: (8, 4, 4, 8),
            4.0: (18, 6, -14, 7), 4.32: (-20, -7, -18, 6), 4.62: (16, 6, -22, 5), 4.84: (4, 0, -24, 4), t["touch"]: (15, 2, -24, 4), 5.12: (17, 2, -23, 4), 5.26: (0, 0, -2, 14), t["back"]: (0, 0, -6, 14),
            5.86: (2, 4, -8, 13), 5.98: (6, 11, -6, 18), 6.12: (-4, -8, -9, 13), 6.36: (1, 4, -9, 13), t["stare"]: (0, 0, -8, 13), t["dip"]: (-8, 0, 4, 10), t["whirl"]: (34, 8, 10, 6), t["waits"]: (20, 12, -10, 0), t["waits2"]: (14, 10, -12, 0), t["hook"]: (10, 6, 20, 10), t["after"]: (0, 4, 44, 4),
            t["fold"]: (0, 10, 46, -10), t["sunk"]: (10, 4, 30, -6), 8.86: (-6, -4, 24, -4), t["held"]: (6, 4, 18, -4), t["carry"]: (0, 0, -30, 14), 10.56: (12, 5, -32, 14), t["carry2"]: (-8, -4, -32, 13),
            t["laid"]: (4, 4, -8, 4), t["paw"]: (10, 4, -30, 14), t["down"]: (0, 0, -26, 14), t["paw2"]: (-8, -4, -34, 14), LEN: (0, 0, -40, 6)}


KICKS = ((8.42, 0.9), (8.72, 0.7), (9.02, 0.4), (9.22, 0.2))


def kicks(t):
    return sum(a * ck.mk.pulse(t, k, 0.06, 0.02, 0.16) for k, a in KICKS)


class Film:
    """Both of them at any moment."""

    def __init__(self):
        cat1, cat2, hare = ways()
        lean1 = hk.track({0.0: 0, 0.8: 0, T["sit"]: -24, T["slide"]: -22})
        lean2 = hk.track({T["slide"]: -22, T["dig"]: -24, 1.84: -16, 2.08: -4, T["under"]: 0})
        self.c = cm.Part(C, LEN, cat_keys(),
                         [cm.Run(C, 0.0, T["sit"], cat1, lean=lean1, curve=lambda t: 0.6 * lean1(t), fade_out=0.20),
                          cm.Run(C, T["dig"], T["under"], cat2, phase=hk.track({T["dig"]: 0.30, 1.74: 0.47, 1.95: 0.84, 2.14: 1.08, T["under"]: 1.34}), lean=lean2, curve=lambda t: 0.7 * lean2(t), fade_in=0.10, fade_out=0.12)],
                         path={**{t: k[1] for t, k in cat_keys().items()}, 2.45: (-0.8, 14.0, -180.0), 2.75: (-0.3, 30.5, -180.0)}, feet=self.cat_feet(), tail=tail_line(), lag=LAG_C, layers=[self.cat_life])
        lean = hk.track({0.0: 0, 0.82: 0, 0.98: -26, 1.10: -34, 1.24: -26, 1.42: -8, 1.7: 0, HT["load"]: 0})
        self.h = cm.Part(H, LEN, hare_keys(), [cm.Run(H, 0.0, HT["load"], hare, rate=1.0, lean=lean, curve=lambda t: 1.3 * lean(t), low=hk.track({0.0: 0, 1.0: 0, 1.2: -0.7, 1.4: 0, HT["load"]: 0}), fade_out=0.10)],
                         feet=self.hare_feet(), lag=LAG_H, layers=[self.hare_life])

    def cat_feet(self):
        def put(pl, d):
            f = spot(pl)
            return {g: f(*v) for g, v in d.items()}
        s = put(STAND, FEET_STOP)
        w = put(WAIT, dict(fl=(6.8, 2.6), fr=(5.6, -2.6), bl=(0.5, 4), br=(-0.5, -4)))
        d, c = put(DOWN, FEET_DOWN), put(CARRY, FEET_CARRY)
        idle, at = c_end()
        e = {g: (lambda q: (q[0], q[2]))(C.point(idle, at, C.seg[g][-1])) for g in C.seg}
        o = on_it()
        st = {"step": True, "lift": 1.6}
        return {
            "fl": [(T["sunk0"] + 0.40, 3.88, s["fl"]), (4.96, T["dip"], s["fl"], {"come": 0.12}), (T["waits"] - 0.04, 7.60, w["fl"]), (8.06, 9.58, d["fl"], st),
                   (9.76, 13.6, c["fl"], st), (13.9, 99, e["fl"], st)],
            "fr": [(T["brake"], T["dip"] + 0.02, s["fr"]), (T["waits"] - 0.08, T["waits2"] - 0.02, w["fr"]), (8.02, 9.42, d["fr"], {"come": 0.16}), (9.58, 11.88, c["fr"], st),
                   (T["down"], 13.42, (o[0], o[2], o[1]), {"come": 0.12}), (13.82, 99, e["fr"], {"come": 0.12})],
            "bl": [(T["brake"] - 0.02, T["whirl"] - 0.04, s["bl"], {"yaw": 0}), (7.08, 7.62, w["bl"], st), (7.98, 9.66, d["bl"], st), (9.92, 13.2, c["bl"], st), (13.6, 99, e["bl"], st)],
            "br": [(T["brake"] - 0.08, T["whirl"] - 0.10, s["br"], {"yaw": 0}), (7.04, 7.80, w["br"], st), (8.14, 9.80, d["br"], st), (10.06, 13.0, c["br"], st), (13.4, 99, e["br"], st)],
        }

    def hare_feet(self):
        g = flat_legs()
        return {t: [(HT["land"] - 0.01, HT["load2"] + (0.0 if t[0] == "f" else 0.07), v)] for t, v in g.items()}

    def cat_life(self, t, p, pl):
        """Her breath, and what the hare's kicks do to her."""
        breath = hk.track({0.0: 0, T["stop"]: 0, 3.5: 0.7, 5.0: 0.7, 5.25: 0.15, T["back"]: 0.3, T["stare"]: 0.45, T["dip"]: 0, T["fold"]: 0, T["sunk"]: 0.5, T["held"]: 0.6, T["carry"]: 0.8,
                           T["laid"]: 0.6, T["paw"]: 0.12, T["down"]: 0.12, T["down"] + 0.3: 0.95, LEN - 0.4: 0.7, LEN: 0})
        b = breath(t) * math.sin(t * 11.0)
        p["ribs"] = {"scale": [1 + 0.075 * b, 1 + 0.045 * b, 1.0]}
        p["belly"] = {"scale": [1 + 0.05 * b, 1 + 0.04 * b, 1.0]}
        k = kicks(t - 0.02)
        if k:
            hk.add(p, "neck_base", rotation=[-5.0 * k, 3.0 * k, 0])
            hk.add(p, "chest", rotation=[-2.0 * k, 0, 2.5 * k])
        k = ck.mk.pulse(t, 8.90, 0.10, 0.08, 0.24)                    # she presses once more
        if k:
            hk.add(p, "chest", rotation=[2.5 * k, 0, 0])
            hk.add(p, "neck_base", rotation=[-2.5 * k, 0, 0])

    def hop(self, t, p, pl):
        """In the air nothing holds it: up and down as a thrown stone goes."""
        for a, top, b, last in ((HT["off"], HT["apex"], HT["land"], 1.0), (HT["off2"], HT["apex2"], HT["hook"], 1.0)):
            if a < t < b:
                y0, y1, y2 = (H.point(*hare_keys_at(k), "hips")[1] for k in (a, top, b))
                y = y1 - ((y1 - y0) * ((t - top) / (a - top)) ** 2 if t < top else (y1 - y2) * ((t - top) / (b - top)) ** 2)
                hk.add(p, "hips", position=[0.0, y - H.point(p, pl, "hips")[1], 0.0])

    def hare_life(self, t, p, pl):
        self.hop(t, p, pl)
        w = ss(HT["back"] - 0.03, HT["back"] + 0.02, t) * (1.0 - ss(HT["held"], HT["held"] + 0.05, t))
        if w > 0:                                                # rolling, it rolls on the ground
            hk.add(p, "hips", position=[0.0, (0.05 - H.low(p, pl, H.BODY)[0]) * w, 0.0])
        if HT["over"] < t < HT["held"] + 0.1:                        # and its ears lie on it, not in it
            self.ears_up(p, pl)
        k = kicks(t)
        if k:
            hk.add(p, "thigh_left", rotation=[-58 * k, 0, 0])
            hk.add(p, "shin_left", rotation=[-20 * k, 0, 0])
            hk.add(p, "foot_left", rotation=[20 * k, 0, 0])
            hk.add(p, "thigh_right", rotation=[-20 * k, 0, 0])
        if HT["ear"] + 0.2 < t < HT["press"]:
            hk.add(p, "ear_right", rotation=[2.5 * math.sin(t * 38.0) * max(0.0, math.sin(t * 5.2)), 0, 0])
        g = ck.mk.pulse(t, T["down"], 0.05, 0.02, 0.2)                # her paw comes down: it gives, and does nothing else
        if g:
            hk.add(p, "neck", rotation=[-7.0 * g, 0, 0])
            hk.add(p, "thigh_left", rotation=[6.0 * g, 0, 0])
        if HT["flat"] < t < HT["load2"]:
            b = math.sin(t * 24.0) * 0.7
            hk.add(p, "nose", position=[0.0, 0.12 * max(0.0, math.sin(t * 31.0)) * max(0.0, math.sin(t * 4.1)), 0.0])
            hk.add(p, "chest", rotation=[b, 0, 0])

    @staticmethod
    def ears_up(p, pl):
        for b in ("ear_left", "ear_right"):
            for _ in range(12):
                if H.low(p, pl, [b, b + "_tip"])[0] > -0.25:
                    break
                e = ck.unit(H.way(p, pl, b, [0.0, 1.0, 0.0]))
                H.aim(p, pl, b, [0.0, 1.0, 0.0], ck.unit([e[0], e[1] + 0.14, e[2]]), 1.0)

    def at(self, t):
        c, cp = self.c.at(t)
        h, hp = self.h.at(t)
        w = ss(T["fold"] - 0.06, T["fold"] + 0.04, t) * (1.0 - ss(T["laid"], T["laid"] + 0.10, t))
        if w > 0:
            self.hold(t, c, cp, h, hp, w)
        g = ss(HT["hook"] - 0.03, HT["hook"], t) * (1.0 - ss(HT["back"] - 0.08, HT["back"], t))
        go = HT["back"] - 0.08
        if HT["hook"] < t < go + 0.26:                           # and where her leg ends the hare stays: it hangs by that foot till its head is down
            u = min(t, go)
            (c2, cp2), (h2, hp2) = self.c.at(u), self.h.at(u)
            C.steer(c2, cp2, "fr", ankle(h2, hp2), blend=1.0, rounds=8)
            gap = [a - b for a, b in zip(C.point(c2, cp2, "leg_fr_paw"), ankle(h2, hp2))]
            on = ss(HT["hook"], HT["hook"] + 0.06, t)
            f, fy = on * (1.0 - ss(go, go + 0.26, t)), on * (1.0 - ss(go - 0.03, go + 0.06, t))
            H.put(h, hp, "hips", [0.0, 0.0, 0.0], [a + b * k for a, b, k in zip(H.point(h, hp, "hips", [0.0, 0.0, 0.0]), gap, (f, fy, f))])
            y = H.low(h, hp, [b for b in H.model.by if not b.startswith(("ear", "whisker"))])[0]
            H.put(h, hp, "hips", [0.0, 0.0, 0.0], [a + b for a, b in zip(H.point(h, hp, "hips", [0.0, 0.0, 0.0]), (0.0, max(0.0, -0.1 - y), 0.0))])
            self.ears_up(h, hp)
        if g > 0:                                                # her paw stays round its foot as long as it pulls
            C.steer(c, cp, "fr", ankle(h, hp), blend=g, rounds=8)
        self.clear(C, c, cp)
        self.clear(H, h, hp)
        return (c, cp), (h, hp)

    def hold(self, t, c, cp, h, hp, w):
        """What is held hangs over her jaw: the neck is kept where her teeth are, and the rest swings down from there about one
        line across her mouth, so the rump leaves the ground last and comes to it first and the hare never turns in the grip."""
        m = C.point(c, cp, "head", GRIP)
        an = max(0.0, math.degrees(math.asin(min(0.985, m[1] / 9.27))) - 13.7)     # as steep as the rump, still on the ground, lets it
        an += 16.0 * ss(8.6, 11.5, m[1])
        hang = ss(0.0, 1.0, an / 70.0)
        def sway(t):
            u = t - T["carry"] + 0.03
            return 22.0 * math.exp(-3.0 * u) * math.sin(u * 7.6) if u > 0 else 0.0
        swing, late_swing = sway(t) * hang, sway(t - 0.09) * hang
        d = C.way(c, cp, "head", [0.0, 0.0, -1.0])
        late = self.c.at(max(0.0, t - 0.09))
        d2 = C.way(*late, "head", [0.0, 0.0, -1.0])
        turn = (ck.heading(d) * 0.35 + ck.heading(d2) * 0.65) * hang
        for b, v in LIMP.items():
            o = h.get(b, {}).get("rotation", [0.0] * 3)
            h.setdefault(b, {})["rotation"] = list(ck.rot(hk.qmat(hk.slerp(hk.quat(ck.euler(o)), hk.quat(ck.euler(list(map(float, v)))), hang * w))))
        for b in ("thigh_left", "thigh_right", "front_upper_left", "front_upper_right"):
            hk.add(h, b, rotation=[0.9 * (late_swing - swing) * w, 0.0, 0.0])
        R = ck.mat_mul(ck.euler([0.0, turn * w, 0.0]), ck.euler([(an + swing) * w, 0.0, 0.0]))
        H.turn_to(h, hp, "hips", ck.mat_mul(R, H.turned(h, hp, "hips")))
        n = H.point(h, hp, "chest", NAPE)
        H.put(h, hp, "chest", NAPE, [a + (b - a) * w for a, b in zip(n, m)])
        if w > 0.99:                                                   # its rump rests on the ground, not in it
            for _ in range(8):
                if H.low(h, hp, H.BODY)[0] > -0.2:
                    break
                H.turn_to(h, hp, "hips", ck.mat_mul(ck.euler([-1.5, 0.0, 0.0]), H.turned(h, hp, "hips")))
                H.put(h, hp, "chest", NAPE, m)
        left = H.way(h, hp, "head", [1.0, 0.0, 0.0])
        for b, k in (("ear_left", 1.0), ("ear_right", -1.0)):         # limp ears hang, each to its own side
            a0, e = hang * w, ck.unit(H.way(h, hp, b, [0.0, 1.0, 0.0]))
            g = ck.unit([k * left[0] * 0.4 - 0.2, k * left[1] * 0.2 - 1.0, k * left[2] * 0.4])
            under = [0.0, -1.6 * 4.0 * a0 * (1.0 - a0), 0.0]           # on its way there it falls underneath, never over her nose
            up = ck.unit([x * (1.0 - a0) + y * a0 + z for x, y, z in zip(e, g, under)])
            side = [x * (1.0 - a0) + y * a0 for x, y in zip(H.way(h, hp, b, [1.0, 0.0, 0.0]), left)]      # its flat side keeps to the head's own side
            k2 = sum(x * y for x, y in zip(side, up))
            side = ck.unit([x - k2 * y for x, y in zip(side, up)])
            z = [side[1] * up[2] - side[2] * up[1], side[2] * up[0] - side[0] * up[2], side[0] * up[1] - side[1] * up[0]]
            H.turn_to(h, hp, b, [[side[i], up[i], z[i]] for i in range(3)])

    @staticmethod
    def clear(a, p, pl, most=0.35):
        """No foot under the ground: a foot that passes too low is lifted by its own leg."""
        toes = {g: [b for b in a.model.by if b == s[-1] or b.startswith("claws_" + g)] for g, s in a.seg.items()}
        for g, only in toes.items():
            for _ in range(5):
                y = a.low(p, pl, only)[0]
                if y > -most:
                    break
                at = a.point(p, pl, a.seg[g][-1])
                a.steer(p, pl, g, [at[0], at[1] - y - most + 0.05, at[2]], rounds=8)


NAME, CLIP_A, CLIP_B, RATE = "cheetah_hare_catch", "duet_cheetah_hare_a", "duet_cheetah_hare_b", 40
ABOUT = (" Cheetah and scrub hare (cheetah_hare_catch, tools/cheetah_hare_duet.py, docs/plans/cheetah.md): it doubles back under her chin, jumps over her and hides behind her "
         "tail; the second time it jumps she sits and waits for it, hooks its hind foot, holds its nape, carries it, lays it down and keeps a paw on it.")


def spec():
    def ev(t, name):
        return {"t": round(t, 2), "name": name, "kind": "event"}

    def on(t, name, a, b, gap):
        return {"t": round(t, 2), "name": name, "kind": "contact", "bone_a": a, "bone_b": b, "max_gap": gap}
    return {
        "about": "The trick that works once: jink, a spring over her, the hiding place behind her own tail, the second spring she waits for, one paw, the nape, the carrying, the paw that stays.",
        "partner": "scrub_hare", "clip_a": CLIP_A, "clip_b": CLIP_B, "size_a": 0.9, "size_b": 1.0, "arena_radius": ARENA, "ground": "bodies", "water_ok": False,
        "entry_clip_a": "sprint", "entry_clip_b": "run", "exit_clip_a": "idle", "exit_clip_b": "dead",
        "soft_bones": ["head", "jaw", "tongue", "claws_fl", "claws_fr", "leg_fl_paw", "leg_fr_paw", "ear_left", "ear_right", "ear_left_tip", "ear_right_tip"],
        "beats": [ev(0.98, "hare_jink"), ev(T["sit"], "cat_slide"), ev(HT["off"], "hare_up"), ev(HT["land"], "hare_lands"), ev(T["brake"], "cat_stops"),
                  ev(T["sniff"], "cat_sniffs"), on(T["touch"], "tail_touch", "tail_6", "hips", 1.6), ev(HT["ear"], "hare_ear"), ev(HT["off2"], "hare_up_again"),
                  on(T["hook"], "paw_hook", "leg_fr_paw", "foot_right", 1.0), ev(HT["back"], "hare_down"), on(T["fold"], "nape_bite", "jaw", "neck", 1.2),
                  ev(T["held"], "hare_still"), ev(T["carry"], "hare_carried"), ev(T["laid"], "hare_laid"), on(T["down"], "paw_on_it", "leg_fr_paw", "chest", 1.0)],
    }


ARENA = 80.0


def unwound(poses, last, rate, after):
    """The same poses with no whole turn left in a bone's numbers at the end, or the change into the next clip would spin it once round.
    Near the pole (the middle angle at 90) the other two do one thing between them, so there the turn is taken out with nothing seen to move."""
    n = len(poses)
    for b in sorted({b for q in poses for b, c in q.items() if "rotation" in c}):
        raw = [list(q.get(b, {}).get("rotation", [0.0] * 3)) for q in poses]
        fore = [raw[0]]
        for v in raw[1:]:
            fore.append(hk.nearest_turn(v, fore[-1]))
        end = hk.nearest_turn(raw[-1], last.get(b, {}).get("rotation", [0.0] * 3))
        if max(abs(x - y) for x, y in zip(end, fore[-1])) < 90:
            for pose, v in zip(poses, fore):
                pose.setdefault(b, {})["rotation"] = v
            continue
        off = [abs(abs((v[1] + 180) % 360 - 180) - 90) for v in fore]
        k = min(range(round(after * rate), n - 8), key=lambda i: off[i])
        side = -90.0 if (fore[k][1] + 180) % 360 - 180 < 0 else 90.0
        pole = [fore[k][0], fore[k][1] + side - ((fore[k][1] + 180) % 360 - 180), fore[k][2]]
        q = hk.quat(ck.euler(pole))
        reach = max(1, round(rate * min(0.3, off[k] / 90)))
        for i in range(k - reach, k + reach + 2):                       # a few pictures lean over to it and back
            w = 1.0 - ss(0, reach + 1, max(k - i, i - k - 1, 0))
            raw[i] = list(ck.rot(hk.qmat(hk.slerp(hk.quat(ck.euler(raw[i])), q, w)))) if 0 < w < 1 else raw[i]
        out = [raw[0]]
        for v in raw[1:k]:
            out.append(hk.nearest_turn(v, out[-1]))
        back = [end]
        for v in reversed(raw[k + 2:-1]):
            back.append(hk.nearest_turn(v, back[-1]))
        back.reverse()

        def at_pole(ref):                                              # the pole's numbers nearest to these: x and z share one turn
            y = side + 360 * round((ref[1] - side) / 360)
            sign = 1 if side < 0 else -1
            tot = pole[0] + sign * pole[2]
            tot += 360 * round((ref[0] + sign * ref[2] - tot) / 360)
            d = (tot - ref[0] - sign * ref[2]) / 2
            return [ref[0] + d, y, ref[2] + sign * d]
        two = [at_pole(out[-1]), at_pole(back[0])]
        for v in two + [[(x + y) / 2 for x, y in zip(*two)]]:
            m = hk.quat(ck.euler(v))
            assert abs(sum(x * y for x, y in zip(m, q))) > 0.99999, (b, v, pole)
        print(f"   {b}: a whole turn taken out at {k / rate:.2f} s, {off[k]:.0f} degrees from the pole")
        for pose, v in zip(poses, out + two + back):
            pose.setdefault(b, {})["rotation"] = v
    return poses


def me():
    return sys.modules[__name__]


def bake(s=None, after=9.5):
    """Both clips and the duet into the game's own files; nothing else in them changes."""
    import json
    s = s or me()
    n = round(s.LEN * RATE)
    got = s.frames([k / RATE for k in range(n + 1)])
    made = []
    for actor, i, first, last in ((C, 1, "sprint", "idle"), (H, 2, "run", "dead")):
        poses, path = [g[i][0] for g in got], [g[i][1] for g in got]

        def root(name):
            loop = hk.clip_length(actor.anims, name) if hasattr(hk, "clip_length") else actor.anims[name]["animation_length"]
            return lambda t: hk.clip_pose(actor.anims, name, t % loop).get("root", {})
        if any("root" in actor.anims[x]["bones"] for x in (first, last)):
            poses = cm.rooted(actor, poses, cm.root_line(root(first), root(last)(0.0), n, RATE))
        poses = unwound(poses, hk.clip_pose(actor.anims, last, 0.0), RATE, after)
        made.append(hk.thin(hk.bake(n / RATE, poses, lambda t, path=path: path[min(n, round(t * RATE))], RATE, counted=True)))
    plan = json.loads((hk.ASSETS / "body_plans/cheetah.json").read_text(encoding="utf-8"))
    old = plan["duets"]["about"]
    mark = s.ABOUT.split("(", 1)[0]
    if mark in old:                                                # its own sentence goes, the others stay
        i = old.index(mark)
        j = old.find(" Cheetah and scrub hare", i + 5)
        old = old[:i] + (old[j:] if j > 0 else "")
    hk.write_duet(C, H, s.NAME, made[0], made[1], s.spec(), old + s.ABOUT)
    print("baked", s.NAME, n / RATE, "s")


_F = None


NEAR = hk.track({0.0: 23.5, 1.0: 22, 2.0: 22.5, 3.2: 21.5, 4.0: 21, 6.4: 21.5, 7.1: 23.5, 7.8: 23, 8.3: 22.5, 8.9: 20, 9.6: 19, 13.0: 18.5, LEN: 19})      # how near the camera is


def _draw(job):
    """One stretch of a film, one picture a moment and a camera."""
    import hunt_film as hf
    import importlib
    rows, cams, at, half, w, h, out, scene = job
    near = importlib.import_module(scene).NEAR
    by = {t: (c, q) for t, c, q in rows}
    ac = [hf.Actor("cheetah", lambda t: by[t][0]), hf.Actor("scrub_hare", lambda t: by[t][1])]
    ts = [r[0] for r in rows]
    hf._shots(ac, ts, cams, w, h, False, lambda t: at[t], lambda k, cam, jpg: (Path(out) / f"{cam}_{round(ts[k] * 90):05d}.jpg").write_bytes(jpg), half_px=(lambda t: half) if half else near)


def watch(path, t0, t1, cams, half, slow=3, w=960, h=600, parts=5, s=None):
    """A film for the eye, a file for each camera, 30 pictures a second: at the game's speed, then slower. Drawn in parts at once."""
    import subprocess
    import tempfile
    from concurrent.futures import ThreadPoolExecutor
    from multiprocessing import Pool
    s = s or me()
    ks = list(range(round(t0 * 90), round(t1 * 90)))
    got = [(t, C.boxes(*c), H.boxes(*q)) for t, c, q in s.frames([k / 90 for k in ks])]
    mid = [[(min(p[i] for b in r[1:] for _, cs, _ in b for p in cs) + max(p[i] for b in r[1:] for _, cs, _ in b for p in cs)) / 2 for i in range(3)] for r in got]
    at = {}
    for t, *_ in got:
        ws = [math.exp(-((r[0] - t) / 0.35) ** 2) for r in got]
        at[t] = [sum(a * m[i] for a, m in zip(ws, mid)) / sum(ws) for i in range(3)]
    n = math.ceil(len(got) / parts)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        jobs = [(got[i:i + n], cams, at, half, w, h, work, Path(s.__file__).stem) for i in range(0, len(got), n)]
        with Pool(len(jobs)) as pool:
            pool.map(_draw, jobs)

        def cut(cam):
            order = [k for k in ks if k % 3 == 0]
            order += [order[-1]] * 15 + (ks if slow == 3 else [])
            lst = Path(work) / f"{cam}.txt"
            lst.write_text("".join(f"file '{cam}_{k:05d}.jpg'\nduration 0.0333333\n" for k in order), encoding="utf-8")
            out = f"{path}_{cam}.mp4"
            subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", str(lst), "-r", "30", "-c:v", "libx264", "-crf", "21", "-pix_fmt", "yuv420p",
                            "-movflags", "+faststart", out], check=True)
            print("wrote", out, len(order) / 30, "s")
        with ThreadPoolExecutor() as ex:
            list(ex.map(cut, cams))


def film():
    global _F
    if _F is None:
        _F = Film()
    return _F


SHIFT = -14.0                                                 # the whole scene moved along so it lies round the middle: a smaller circle


def _job(ts):
    out = []
    for t in ts:
        (c, cp), (h, hp) = film().at(t)
        out.append((t, (c, (cp[0], cp[1] + SHIFT, cp[2])), (h, (hp[0], hp[1] + SHIFT, hp[2]))))
    return out


def frames(ts, workers=14):
    """[(t, (cat pose, place), (hare pose, place))], worked out over many cores."""
    from multiprocessing import Pool
    parts = [ts[i::workers] for i in range(workers) if ts[i::workers]]
    if len(ts) < 6:
        return _job(ts)
    with Pool(len(parts)) as pool:
        return sorted((f for p in pool.map(_job, parts) for f in p), key=lambda f: f[0])


def actors(got):
    import hunt_film as hf
    by = {round(t, 5): (c, h) for t, c, h in got}
    return [hf.Actor("cheetah", lambda t: C.boxes(*by[round(t, 5)][0])), hf.Actor("scrub_hare", lambda t: H.boxes(*by[round(t, 5)][1]))]


def main(a, s=None):
    import hunt_film as hf
    s = s or me()
    film, frames, LEN = s.film, s.frames, s.LEN
    o = {k: v for k, v in (x.split("=", 1) for x in a if "=" in x)}
    num = [float(x) for x in a[1:] if x.replace(".", "", 1).isdigit()]
    cams = tuple(o.get("cams", "side,three").split(","))
    half = float(o["half"]) if "half" in o else None
    if a[0] == "sheet":
        n = int(num[2])
        ts = [round(num[0] + (num[1] - num[0]) * k / max(1, n - 1), 4) for k in range(n)]
        hf.stills(actors(frames(ts)), ts, o.get("out", "sheet.png"), cams=cams, black="black" in a, follow="each", half=half or 24, cols=int(o.get("cols", 6)),
                  w=int(o.get("w", 320)), h=int(o.get("h", 240)))
    elif a[0] == "keys":
        ks = s.cat_keys() if a[1] == "c" else s.hare_keys()
        rows = []
        for t in sorted(ks):
            if num and not num[0] <= t <= num[1]:
                continue
            c, h = film().at(t)
            rows.append((f"{t:.2f}", [(C, *ks[t]), (H, *h)] if a[1] == "c" else [(C, *c), (H, *ks[t])]))
        ck.board(rows, o.get("out", "keys.png"), cams=cams, size=half or 24, cols=int(o.get("cols", 6)), w=360, h=270, black="black" in a)
    elif a[0] == "film":
        t0, t1 = num if len(num) == 2 else (0.0, LEN)
        slow = int(o.get("slow", 3))
        ts = sorted({t0 + k / 60 for k in range(round((t1 - t0) * 60))} | ({t0 + k / (30 * slow) for k in range(round((t1 - t0) * 30 * slow))} if slow > 1 else set()))
        got = [(t - t0, c, h) for t, c, h in frames(ts)]
        hf.film(actors(got), t1 - t0, a[1], cams=cams, slow=slow, follow="close", half=half or 26, title=o.get("title", ""))
    elif a[0] == "bake":
        s.bake()
    elif a[0] == "watch":
        t0, t1 = num if len(num) == 2 else (0.0, LEN)
        watch(a[1], t0, t1, cams, half, slow=int(o.get("slow", 3)), s=s)
    elif a[0] == "deep":
        ts = [round(k * 0.05, 4) for k in range(round(LEN / 0.05) + 1)]
        pairs, ground = {}, {}
        for t, (d, low) in hk.depths([(t, C.boxes(*c), H.boxes(*h)) for t, c, h in frames(ts)], workers=14).items():
            for x, v in d.items():
                if v > 1.0:
                    pairs.setdefault(x, []).append((round(v, 1), t))
            for (v, b), who in zip(low, "ch"):
                if v < (-1.0 if ("paw" in b or "foot" in b or "claws" in b) else -0.45):
                    ground.setdefault((who, b), []).append((round(v, 1), t))
        for x, v in sorted(pairs.items(), key=lambda i: -max(i[1])[0]):
            print("in each other", x, len(v), "ticks, worst", max(v), "from", min(q[1] for q in v), "to", max(q[1] for q in v))
        for x, v in ground.items():
            print("in the ground", x, len(v), "ticks, worst", min(v), "from", min(q[1] for q in v), "to", max(q[1] for q in v))
        far = max((math.hypot(q[0], q[2]), t) for t, c, h in frames(ts) for bx in (C.boxes(*c), H.boxes(*h)) for _, cs, _ in bx for q in cs)
        print("farthest from the middle", [round(v, 1) for v in far])
    elif a[0] == "feet":
        f = film()
        for k in range(round(LEN * 20) + 1):
            f.at(k / 20)
        for who, part in (("cat", f.c), ("hare", f.h)):
            by = {}
            for t, tag, m in part.notes:
                by.setdefault(tag, []).append((t, m))
            print(who, by)


if __name__ == "__main__":
    main(sys.argv[1:] or ["deep"])
