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
LEN = 13.5
NAPE = [0.0, 7.6, -2.2]                                       # on the hare's chest: where she holds it
LIMP = {"fl": {"fk": (72, -16, 40)}, "fr": {"fk": (56, -10, 40)}, "hl": {"fk": (62, 34, 40)}, "hr": {"fk": (74, 40, 40)}}


def spot(pl):
    """f(ahead, left[, up]): the stage point there from a place."""
    d, l = ck.mk.stage_vectors(pl[2])

    def f(a, b=0.0, y=None):
        x, z = pl[0] + d[0] * a + l[0] * b, pl[1] + d[1] * a + l[1] * b
        return (x, z) if y is None else (x, y, z)
    return f


# === when =================================================================================================================
T = dict(sit=1.12, slide=1.36, dig=1.56, under=2.32, plough=2.60, brake=2.92, stop=3.18, sniff=3.42, sniff2=3.78, tall=4.10, tall2=4.42,
         other=4.72, touch=5.02, ear=5.10, back=5.52, stare=6.08, whirl=6.36, waits=6.60, waits2=6.74, hook=6.93, after=7.18, fold=7.72,
         held=8.72, rise=9.10, carry=9.50, carry2=10.36, lower=10.86, laid=11.10, paw=11.50, unsure=11.86, down=12.02, paw2=12.80, end=LEN)
HT = dict(load=1.96, off=2.07, apex=2.42, twist=2.64, land=2.82, squash=2.92, flat=3.08, ear=5.10, load2=6.12, off2=6.21, apex2=6.59, hook=6.93,
          over=7.04, back=7.17, lies=7.36, held=7.72, drag=10.72)
STAND = (0.0, 40.0, -180.0)                                   # where she stops and looks for it
HID = (-1.0, 8.0, 0.0)                                       # where it lies hidden
WAIT = (0.0, 22.0, 0.0)                                       # where she sits and waits for it to come down
DOWN = (0.0, 7.5, 0.0)                                        # where she folds down on it


# === the cheetah's key poses ==================================================================================================
def c_sit():
    """The jink: she sits her rump down and digs in, her head already turned after it."""
    c = (9.0, -20.0, -10.0)
    f, y = spot(c), -10
    return C.pose(c, way(y, 17), lean_up(y, -26), at=f(0, 0, 8.4), bend={"waist": (8, 10, 0), "chest": (-4, 14, 0), "hips": (-20, -8, 0)},
                  legs={"fl": f(15, 5), "fr": f(13, -1), "bl": f(1, 7), "br": f(-2, -2)}, face=way(-52, -22), ears=0.5, claws=1, jaw=8), c


def c_slide():
    """Still sliding on: down behind, propped on her forelegs, looking back after it over her shoulder."""
    c = (7.0, -29.0, -52.0)
    f, y = spot(c), -52
    return C.pose(c, way(y, 24), lean_up(y, -22), at=f(0, 0, 8.4), bend={"waist": (2, 14, 0), "chest": (-2, 18, 0), "hips": (-22, -10, 0)},
                  legs={"fr": f(12.0, -3), "fl": f(9.5, 4.0), "br": f(1, -5), "bl": f(-2, 5)}, face=way(-138, -10), ears=0.4, claws=1, jaw=6), c


def c_dig():
    """Out of the turn: all of her over the hind feet, the front already thrown round."""
    c = (3.0, -29.0, -128.0)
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


def c_plough():
    c = (-0.6, 23.0, -180.0)
    f = spot(c)
    return C.pose(c, way(180, -23), at=f(0, 0, 9.4), bend={"chest": (12, 0, 0), "hips": (-16, 0, 0)},
                  legs={"fl": f(15, 3), "fr": f(12.5, -3.4), "bl": {"to": f(-3, 4, 2.0), "toe": 25}, "br": {"to": f(-6, -4, 3.5), "toe": 40}},
                  face=way(180, -50), ears=0.5, claws=1, jaw=8), c


def c_brake():
    """The rump comes down again and everything in front has stopped."""
    c = (0.0, 36.0, -180.0)
    f = spot(c)
    return C.pose(c, way(180, 9), at=f(0, 0, 9.6), bend={"waist": (6, 0, 0), "chest": (4, 0, 0), "hips": (-20, 0, 0)},
                  legs={"fl": f(12.6, 2.8), "fr": f(11.6, -2.6), "bl": f(1, 4), "br": f(-2, -4)}, face=way(180, -34), ears=0.3, claws=1, jaw=6), c


FEET_STOP = dict(fl=(6.6, 2.4), fr=(9.0, -2.4), bl=(-9.5, 2.4), br=(-6.5, -2.4))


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


def c_back():
    """She looks round over her shoulder. Nobody moves."""
    f = spot(STAND)
    p, pl = c_stand(way(230, 0), pitch=0, h=10.9, bend={"waist": (-3, -14, 0), "chest": (-7, -26, 0)}, brow=0.7)
    C.aim_head(p, pl, vsub((HID[0] - 6, 5, HID[1]), C.point(p, pl, "head")), share=0.5, most=100.0)
    return p, pl


def c_whirl():
    """Round on her hind feet, the front thrown over: she is under it before it is at the top."""
    c = (-5.0, 32.0, -92.0)
    f, y = spot(c), -92
    return C.pose(c, way(y + 12, 24), lean_up(y, 24), at=f(0, 0, 9.6), bend={"waist": (0, -14, 0), "chest": (-2, -18, 0), "hips": (-16, 10, 0)},
                  legs={"fl": {"fk": (-20, -58, 40)}, "fr": {"fk": (-54, -20, 28)}, "bl": (-1.0, 34.0), "br": (2.0, 28.5)}, face=way(-20, 22), ears=0.2, claws=1), c


def c_waits(up=0.0):
    """The same trick again. This time she has sat down and looks up."""
    f = spot(WAIT)
    return C.pose(WAIT, way(0, 43 + up), at=f(0, 0, 8.9), bend={"waist": (6, 0, 0), "chest": (8, 0, 0), "hips": (-14, 0, 0)},
                  legs={"fl": f(6.8, 2.6), "fr": f(5.6, -2.6), "bl": f(0.5, 4), "br": f(-0.5, -4)}, face=way(-3, 44 - 1.4 * up), ears=0), WAIT


def c_hook():
    """One paw, and its hind foot is in it."""
    c = (WAIT[0], WAIT[1] - 2.0, 0.0)
    f = spot(c)
    q, h = h_hook()
    t = H.point(q, h, "foot_right", [-1.6, 0.6, 0.6])
    return C.pose(c, way(0, 23), at=f(0, 0, 10.2), bend={"waist": (2, 0, 0), "chest": (6, 0, 0), "hips": (-18, 0, 0)},
                  legs={"fr": {"to": (t[0], t[1] + 0.4, t[2] + 0.6), "toe": -10}, "fl": f(9, 3), "br": (0.4 - 0.9, 22.5), "bl": (4.0, 21.5)},
                  face=way(-6, -8), ears=0.3, claws=(0, 1, 0, 0), jaw=5), c


def c_after():
    """The paw goes on down with it, and she after the paw."""
    c = (0.0, 14.5, 0.0)
    f = spot(c)
    return C.pose(c, way(0, -8), at=f(0, 0, 9.8), bend={"chest": (6, 0, 0), "hips": (-8, 0, 0)},
                  legs={"fr": f(17.0, -4.2), "fl": f(9.0, 4.0), "br": f(-6, -3.4), "bl": f(-8.5, 3.6)}, face=way(-4, -38), ears=0.4, claws=(1, 1, 0, 0), jaw=8), c


def c_fold(press=0.0):
    """The tall cat folds herself: elbows down, rump up, her mouth on its nape."""
    f = spot(DOWN)
    q, h = h_held()
    n = H.point(q, h, "chest", NAPE)
    return C.pose(DOWN, way(0, -27), at=f(0, 0, 8.9 - press), bend={"waist": (3, 0, 0), "chest": (6, 0, 0), "hips": (-20, 0, 0)},
                  legs={"fl": f(16, 4.8), "fr": f(14.5, -5.2), "bl": f(-7, 3.4), "br": f(-9.5, -3.4)}, mouth=vadd(n, [0.0, 1.0, 0.6]), face=way(0, -46),
                  ears=0.25, claws=(1, 1, 0, 0), jaw=17, blink=0.35), DOWN


CARRY = (0.0, 6.0, 0.0)


def c_carry(yaw=0.0, pitch=4.0, h=11.8, nod=0.0, jaw=17.0):
    f = spot(CARRY)
    return C.pose(CARRY, way(0, 2), at=f(0, 0, h), bend={"chest": (-4 + nod, 0, 0)},
                  legs={"fl": f(8, 2.6), "fr": f(5, -2.6), "bl": f(-6.5, 2.4), "br": f(-9, -2.4)},
                  neck={"neck_base": (-10 + nod, 0, 0), "neck_upper": (2 + nod, 0, 0)}, face=way(yaw, pitch), share=0.35, ears=0, jaw=jaw), CARRY


def c_rise():
    f = spot(CARRY)
    return C.pose(CARRY, way(0, -9), at=f(0, 0, 10.6), bend={"chest": (4, 0, 0), "hips": (-8, 0, 0)},
                  legs={"fl": f(11, 3.6), "fr": f(8, -3.6), "bl": f(-6.5, 2.6), "br": f(-9, -2.6)}, neck={"neck_base": (14, 0, 0), "neck_upper": (8, 0, 0)},
                  face=way(0, -26), share=0.3, ears=0.1, jaw=17), CARRY


def c_lower():
    """Down again with it, gently."""
    f = spot(CARRY)
    q, h = h_dead()
    n = H.point(q, h, "chest", NAPE)
    return C.pose(CARRY, way(0, -16), at=f(0, 0, 9.8), bend={"waist": (2, 0, 0), "chest": (6, 0, 0), "hips": (-12, 0, 0)},
                  legs={"fl": f(10, 4.4), "fr": f(7, -4.4), "bl": f(-6.5, 2.6), "br": f(-9, -2.6)}, mouth=vadd(n, [0.0, 1.0, 0.8]), face=way(4, -46),
                  ears=0.1, jaw=17), CARRY


def c_paw(over=0.0, face=(-10, -30), open_=4.0, h=10.9, pitch=-2):
    """The paw comes out over it and hangs there: is it going to go up again? Then it comes down: this time you stay."""
    f = spot(CARRY)
    q, d = h_dead()
    t = H.point(q, d, "chest", ON)
    return C.pose(CARRY, way(0, pitch), at=f(0, 0, h), bend={"chest": (4, 0, 0)},
                  legs={"fr": {"to": (t[0], t[1] + over, t[2]), "flat": 1 if over < 1 else 0.3}, "fl": f(6.4, 2.6), "bl": f(-6.5, 2.4), "br": f(-9, -2.4)},
                  face=way(*face), share=0.4, ears=0.1, jaw=open_, tongue=0.6 if open_ > 10 else 0.0), CARRY


def c_end():
    return C.clip("idle", 0.0), CARRY


def cat_keys():
    return {T["sit"]: c_sit(), T["slide"]: c_slide(), T["dig"]: c_dig(), T["under"]: c_under(), T["plough"]: c_plough(), T["brake"]: c_brake(), T["stop"]: c_stop(),
            T["sniff"]: c_sniff(), T["sniff2"]: c_sniff(1.0), T["tall"]: c_tall(), T["tall2"]: c_tall2(), T["other"]: c_other(), T["touch"]: c_touch(),
            T["back"]: c_back(), T["stare"]: c_back(), T["whirl"]: c_whirl(), T["waits"]: c_waits(), T["waits2"]: c_waits(2.0), T["hook"]: c_hook(),
            T["after"]: c_after(), T["fold"]: c_fold(), T["held"]: c_fold(0.3), T["rise"]: c_rise(), T["carry"]: c_carry(-4), T["carry2"]: c_carry(-32),
            T["lower"]: c_lower(), T["laid"]: c_lower(), T["paw"]: c_paw(3.4), T["unsure"]: c_paw(2.7, (-6, -36)), T["down"]: c_paw(0.0, (-6, -34)), T["down"] + 0.22: c_paw(0.0, (-16, -8), 14.0),
            T["paw2"]: c_paw(0.0, (-34, 4), 20.0), LEN: c_end()}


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
    h = (-2.4, 11.5, -150.0)
    f = (h[0], h[1])
    return H.pose(h, way(180, 82), way(35, 0), at=(f[0], 23.5, f[1]), bend={"chest": (-10, -20, 0)},
                  legs={"fl": "reach", "fr": "loose", "hl": {"fk": (48, 30, 40)}, "hr": "loose_hind"}, face=way(215, 10), ears=0.12, spread=0.8), h


def h_twist():
    """Round it comes in the air, the feet reaching for the ground."""
    h = (-1.8, 8.4, -60.0)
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
    return H.pose(HID, way(0, 10), at=f(0, 0, 3.7), bend={"chest": (8, 0, 0)}, legs=flat_legs(), face=way(0, 12), ears=0.7), HID


def h_off2():
    f = spot(HID)
    return H.pose(HID, way(0, 62), at=f(1.0, 0, 9.0), bend={"chest": (-10, 0, 0)}, legs={"fl": "tuck", "fr": "loose", "hl": {"fk": (62, 36, 30)}, "hr": {"fk": (58, 34, 34)}},
                  face=way(0, 34), ears=0.8, jaw=4), HID


def h_apex2():
    """The trick that saved it."""
    h = (-1.4, 4.0, 0.0)
    return H.pose(h, way(0, 74), way(200, 14), at=(h[0], 26.0, h[1]), bend={"chest": (-12, -10, 0)},
                  legs={"fl": "loose", "fr": "reach", "hl": "loose_hind", "hr": {"fk": (54, 34, 40)}}, face=way(-28, -4), ears=0.1, spread=0.8), h


def h_hook():
    """Coming down nose first, one hind foot left behind in her paw."""
    h = (-2.0, -3.5, 0.0)
    return H.pose(h, way(0, -40), lean_up(0, -14), at=(h[0], 12.0, h[1]), bend={"chest": (8, 0, 0)},
                  legs={"fr": "reach", "fl": "loose", "hr": {"fk": (58, 40, 44)}, "hl": {"fk": (30, 8, 30)}}, face=way(0, -14), ears=0.4, spread=0.6, jaw=8), h


def h_over():
    """Head over heels."""
    h = (-1.8, -7.5, 0.0)
    return H.pose(h, way(0, -104), (0, 0.2, -1), at=(h[0], 9.8, h[1]), bend={"chest": (16, 0, 0)}, legs={"fr": "tuck", "fl": "tuck", "hr": {"fk": (52, 30, 40)}, "hl": "fold"},
                  neck={"neck": (24, 0, 0), "head": (22, 0, 0)}, ears=0.95, spread=0.5, jaw=8), h


def h_back():
    h = (-1.0, -11.0, 60.0)
    return H.pose(h, way(180, -6), (0.35, -1, 0), at=(h[0], 4.8, h[1]), low=0.0, bend={"chest": (10, 0, 0)},
                  legs={"fr": "loose", "fl": "tuck", "hr": {"fk": (-20, -10, 20)}, "hl": {"fk": (20, 10, 30)}}, neck={"neck": (14, 0, 0), "head": (10, 0, 0)}, ears=0.95, jaw=8), h


LAY = (0.0, -10.6, 178.0)


def h_lies(kick=0.0, limp=0.0, jaw=8.0):
    """On its side, its head come round to her."""
    f = spot(LAY)
    k = 1.0 - limp
    return H.pose(LAY, way(174, 4 * k), (1, 0.2, 0), at=f(0, 0, 3.0), low=0.05, bend={"chest": (4, 0, 0)},
                  legs={"fl": {"fk": (20 + 14 * limp, -30, 30)}, "fr": {"fk": (40, -30, 30)}, "hr": {"fk": (40, 22, 30)}, "hl": {"fk": (18 - 40 * kick + 30 * limp, 10 - 20 * kick + 14 * limp, 26)}},
                  neck={"neck": (10, 0, 0), "head": (6, 0, 0)}, ear_l=(40, 0, 0), ear_r=(60, 0, 20), jaw=jaw), LAY


def h_held():
    return h_lies()


def h_hang(sway=0.0):
    """Limp from the nape, ears fallen forward."""
    h = (0.0, -11.0, 178.0)
    q = H.pose(h, way(0, 80), way(180, 10), at=(0, 10, -12), legs=LIMP, neck={"neck": (45, 0, 0), "head": (45, 0, 0)}, ear_l=(-88, 0, 16), ear_r=(-100, 0, 22), fold=-24, jaw=6)
    return q, h


DEAD = (0.0, -8.4, 178.0)
ON = [1.75, 5.6, -0.6]                                         # on the hare's side, where her paw comes down


def h_dead():
    """Where she lays it: the game's own dead hare."""
    q = H.clip("dead", 0.0)
    n = H.point(q, DEAD, "chest", NAPE)
    h = (2 * DEAD[0] - n[0] - 1.0, DEAD[1] * 2 - n[2] + 0.5, DEAD[2])
    return q, h


def h_drag():
    """Its hind feet meet the ground first and the rest is let down after them."""
    a, b = h_hang(), h_dead()
    return hk.mix(a[0], b[0], 0.5), tuple(x + (y - x) * 0.5 for x, y in zip(a[1], b[1]))


def hare_keys():
    return {HT["load"]: h_load(), HT["off"]: h_off(), HT["apex"]: h_apex(), HT["twist"]: h_twist(), HT["land"]: h_land(), HT["squash"]: h_flat(0.5, 0.2, 1.0), HT["flat"]: h_flat(),
            HT["ear"] - 0.04: h_flat(), HT["ear"] + 0.06: h_flat(0.0, 0.0, 0.8), 6.02: h_flat(0.0, 0.0, 0.9), HT["load2"]: h_load2(), HT["off2"]: h_off2(),
            HT["apex2"]: h_apex2(), HT["hook"]: h_hook(), HT["over"]: h_over(), HT["back"]: h_back(), HT["lies"]: h_lies(0.3), HT["held"]: h_lies(),
            T["held"]: h_lies(0, 1, 5), T["carry"]: h_hang(), T["carry2"] + 0.1: h_hang(), HT["drag"]: h_drag(), T["laid"]: h_dead(), LEN: h_dead()}


_K = {}


def hare_keys_at(t):
    if not _K:
        _K.update(hare_keys())
    return _K[t]


# === the running ==============================================================================================================
def ways():
    """Both their ways over the ground while they run."""
    cat1 = cm.Way({0.0: (8, 62), 0.55: (8, 18.6), 0.82: (8.6, -2.2), T["sit"]: c_sit()[1][:2], T["slide"]: c_slide()[1][:2]}, {0.0: 0, 0.7: 0, T["sit"]: -10, T["slide"]: -52})
    d, u = c_dig()[1], c_under()[1]
    cat2 = cm.Way({T["slide"]: c_slide()[1][:2], T["dig"]: d[:2], 1.75: (0.5, -24), 2.0: (-1.0, -13), T["under"]: u[:2], T["plough"]: (-0.6, 23)},
                  {T["slide"]: -52, T["dig"]: -128, 1.78: -168, 2.0: -180, T["plough"]: -180})
    hare = cm.Way({0.0: (8, 26), 0.4: (8, -0.5), 0.8: (8, -30), 0.98: (6.5, -42), 1.09: (0.5, -46), 1.19: (-6.5, -41), 1.36: (-9.5, -25), 1.6: (-7, -7), HT["load"]: (-3, 11)},
                  {0.0: 0, 0.84: 0, 0.98: -34, 1.09: -92, 1.19: -146, 1.36: -176, 1.6: -186, HT["load"]: -180})
    return cat1, cat2, hare


LAG_C = {"head": -0.05, "neck": -0.02, "chest": 0.0, "hips": 0.03, "leg_": 0.0, "ear_": -0.08, "jaw": 0.0}
LAG_H = {"head": -0.01, "ear_": 0.03, "neck": 0.0}


def tail_line():
    t = T
    return {0.0: (0, 0, -16, 4), 0.8: (0, 0, -6, 5), t["sit"]: (30, 6, 24, 8), t["slide"]: (46, 8, 36, 8), t["dig"]: (24, 6, 30, 6), 1.85: (-6, 0, 4, 5),
            t["under"]: (0, 0, 52, 6), t["plough"]: (0, 0, 72, 4), t["brake"]: (6, 0, 50, 5), t["stop"]: (0, 0, 14, 6), t["sniff"]: (-10, -4, 2, 8), t["sniff2"]: (8, 4, 4, 8),
            4.0: (18, 6, -14, 7), 4.32: (-20, -7, -18, 6), 4.62: (16, 6, -22, 5), 4.86: (-8, -3, -24, 4), t["touch"]: (0, 0, -25, 4), 5.10: (0, 0, -23, 4), 5.26: (0, 0, -2, 14), t["back"]: (0, 0, -6, 14),
            t["stare"]: (0, 0, -8, 13), t["whirl"]: (34, 8, 10, 6), t["waits"]: (20, 12, -10, 0), t["waits2"]: (14, 10, -12, 0), t["hook"]: (10, 6, 20, 10), t["after"]: (0, 4, 44, 4),
            t["fold"]: (0, 10, 46, -10), 8.2: (10, 4, 40, -8), t["held"]: (-8, -4, 34, -6), t["carry"]: (0, 0, -30, 14), 9.95: (12, 5, -32, 14), t["carry2"]: (-8, -4, -32, 13),
            t["laid"]: (4, 4, -8, 4), t["paw"]: (10, 4, -30, 14), t["down"]: (0, 0, -26, 14), t["paw2"]: (-8, -4, -34, 14), LEN: (0, 0, -40, 6)}


KICKS = ((7.86, 1.0), (8.10, 0.8), (8.44, 0.4))


def kicks(t):
    return sum(a * ck.mk.pulse(t, k, 0.06, 0.02, 0.16) for k, a in KICKS)


class Film:
    """Both of them at any moment."""

    def __init__(self):
        cat1, cat2, hare = ways()
        lean1 = hk.track({0.0: 0, 0.8: 0, T["sit"]: -24, T["slide"]: -22})
        lean2 = hk.track({T["slide"]: -22, T["dig"]: -24, 1.8: -18, 2.05: -4, T["under"]: 0})
        self.c = cm.Part(C, LEN, cat_keys(),
                         [cm.Run(C, 0.0, T["sit"], cat1, lean=lean1, curve=lambda t: 0.6 * lean1(t), fade_out=0.20),
                          cm.Run(C, T["dig"], T["under"], cat2, u0=0.12, rate=0.86, lean=lean2, curve=lambda t: 0.7 * lean2(t), fade_in=0.14, fade_out=0.16)],
                         feet=self.cat_feet(), tail=tail_line(), lag=LAG_C, layers=[self.cat_life])
        lean = hk.track({0.0: 0, 0.82: 0, 0.98: -26, 1.10: -34, 1.24: -26, 1.42: -8, 1.7: 0, HT["load"]: 0})
        self.h = cm.Part(H, LEN, hare_keys(), [cm.Run(H, 0.0, HT["load"], hare, rate=1.0, lean=lean, curve=lambda t: 1.3 * lean(t), fade_out=0.10)],
                         feet=self.hare_feet(), lag=LAG_H, layers=[self.hare_life])

    def cat_feet(self):
        def put(pl, d):
            f = spot(pl)
            return {g: f(*v) for g, v in d.items()}
        s = put(STAND, FEET_STOP)
        w = put(WAIT, dict(fl=(6.8, 2.6), fr=(5.6, -2.6), bl=(0.5, 4), br=(-0.5, -4)))
        d = put(DOWN, dict(fl=(16, 4.8), fr=(14.5, -5.2), bl=(-7, 3.4), br=(-9.5, -3.4)))
        c = put(CARRY, dict(fl=(8, 2.6), fr=(5, -2.6), bl=(-6.5, 2.4), br=(-9, -2.4)))
        idle, at = c_end()
        e = {g: (lambda q: (q[0], q[2]))(C.point(idle, at, C.seg[g][-1])) for g in C.seg}
        st, y = {"step": True, "lift": 1.6}, lambda a: {"yaw": a}
        return {
            "fl": [(T["brake"] - 0.05, 3.88, s["fl"]), (4.96, T["stare"], s["fl"], {"come": 0.12}), (T["waits"] - 0.06, 7.0, w["fl"]), (7.52, 8.98, d["fl"], st),
                   (9.3, 11.2, c["fl"], st), (13.3, 99, e["fl"], st)],
            "fr": [(T["brake"], T["stare"] + 0.05, s["fr"]), (T["waits"] - 0.10, T["waits2"] + 0.04, w["fr"]), (7.44, 8.94, d["fr"], {"come": 0.16}), (9.24, 11.12, c["fr"], st),
                   (13.4, 99, e["fr"], {"come": 0.22})],
            "bl": [(T["brake"] + 0.05, 6.34, s["bl"], {"yaw": 0}), (6.52, 7.04, w["bl"], st), (7.40, 9.10, d["bl"], st), (9.36, 12.9, c["bl"], st), (13.2, 99, e["bl"], st)],
            "br": [(T["brake"] + 0.0, 6.22, s["br"], {"yaw": 0}), (6.42, 7.20, w["br"], st), (7.56, 9.24, d["br"], st), (9.5, 12.7, c["br"], st), (13.0, 99, e["br"], st)],
        }

    def hare_feet(self):
        g = flat_legs()
        return {t: [(HT["land"] - 0.01, HT["load2"] + (0.0 if t[0] == "f" else 0.07), v)] for t, v in g.items()}

    def cat_life(self, t, p, pl):
        """Her breath, and what her ears do by themselves."""
        b = 0.0
        if T["stop"] < t < T["whirl"]:
            b = 0.7 * math.sin((t - T["stop"]) * 11.0) * ss(T["stop"], 3.5, t) * (1 - ss(5.0, 5.3, t))
        if t > T["rise"]:
            b = 0.8 * math.sin((t - T["rise"]) * 13.0) * ss(T["rise"], T["carry"], t) * (1.0 - 0.85 * ss(T["laid"], T["paw"], t) + 0.85 * ss(T["down"], T["down"] + 0.2, t)) * (1 - ss(LEN - 0.4, LEN, t))
        p["ribs"] = {"scale": [1 + 0.075 * b, 1 + 0.045 * b, 1.0]}
        p["belly"] = {"scale": [1 + 0.05 * b, 1 + 0.04 * b, 1.0]}

    def hop(self, t, p, pl):
        """In the air nothing holds it: up and down as a thrown stone goes."""
        for a, top, b, last in ((HT["off"], HT["apex"], HT["land"], 1.0), (HT["off2"], HT["apex2"], HT["hook"], 1.0)):
            if a < t < b:
                y0, y1, y2 = (H.point(*hare_keys_at(k), "hips")[1] for k in (a, top, b))
                y = y1 - ((y1 - y0) * ((t - top) / (a - top)) ** 2 if t < top else (y1 - y2) * ((t - top) / (b - top)) ** 2)
                hk.add(p, "hips", position=[0.0, y - H.point(p, pl, "hips")[1], 0.0])

    def hare_life(self, t, p, pl):
        self.hop(t, p, pl)
        k = kicks(t)
        if k:
            hk.add(p, "thigh_left", rotation=[-58 * k, 0, 0])
            hk.add(p, "shin_left", rotation=[-20 * k, 0, 0])
            hk.add(p, "foot_left", rotation=[20 * k, 0, 0])
            hk.add(p, "thigh_right", rotation=[-20 * k, 0, 0])
        if HT["flat"] < t < HT["load2"]:
            b = math.sin(t * 24.0) * 0.35
            hk.add(p, "chest", rotation=[b, 0, 0])

    def at(self, t):
        c, cp = self.c.at(t)
        h, hp = self.h.at(t)
        w = ss(T["held"], T["held"] + 0.12, t) * (1.0 - ss(T["laid"] - 0.08, T["laid"], t))
        if w > 0:                                                # what is held is pinned, and the body hangs from it
            m = C.point(c, cp, "head", [0.0, 15.5, -14.9])
            n = H.point(h, hp, "chest", NAPE)
            H.put(h, hp, "chest", NAPE, [a + (b - a) * w for a, b in zip(n, m)])
        self.clear(C, c, cp)
        self.clear(H, h, hp)
        return (c, cp), (h, hp)

    @staticmethod
    def clear(a, p, pl, most=0.35):
        """No foot under the ground: a foot that passes too low is lifted by its own leg."""
        toes = {g: [b for b in a.model.by if b == s[-1] or b.startswith("claws_" + g)] for g, s in a.seg.items()}
        for g, only in toes.items():
            for _ in range(2):
                y = a.low(p, pl, only)[0]
                if y > -most:
                    break
                at = a.point(p, pl, a.seg[g][-1])
                a.steer(p, pl, g, [at[0], at[1] - y - most + 0.05, at[2]], rounds=8)


_F = None


def _draw(job):
    """One stretch of a film, one picture a moment and a camera."""
    import hunt_film as hf
    rows, cams, at, half, w, h, out = job
    by = {t: (c, q) for t, c, q in rows}
    ac = [hf.Actor("cheetah", lambda t: by[t][0]), hf.Actor("scrub_hare", lambda t: by[t][1])]
    ts = [r[0] for r in rows]
    hf._shots(ac, ts, cams, w, h, False, lambda t: at[t], lambda k, cam, jpg: (Path(out) / f"{cam}_{round(ts[k] * 90):05d}.jpg").write_bytes(jpg), half_px=half)


def watch(path, t0, t1, cams, half, slow=3, w=960, h=600, parts=5):
    """A film for the eye, a file for each camera, 30 pictures a second: at the game's speed, then slower. Drawn in parts at once."""
    import subprocess
    import tempfile
    from concurrent.futures import ThreadPoolExecutor
    from multiprocessing import Pool
    ks = list(range(round(t0 * 90), round(t1 * 90)))
    got = [(t, C.boxes(*c), H.boxes(*q)) for t, c, q in frames([k / 90 for k in ks])]
    mid = [[(min(p[i] for b in r[1:] for _, cs, _ in b for p in cs) + max(p[i] for b in r[1:] for _, cs, _ in b for p in cs)) / 2 for i in range(3)] for r in got]
    at = {}
    for t, *_ in got:
        ws = [math.exp(-((r[0] - t) / 0.35) ** 2) for r in got]
        at[t] = [sum(a * m[i] for a, m in zip(ws, mid)) / sum(ws) for i in range(3)]
    n = math.ceil(len(got) / parts)
    with tempfile.TemporaryDirectory(ignore_cleanup_errors=True) as work:
        jobs = [(got[i:i + n], cams, at, half, w, h, work) for i in range(0, len(got), n)]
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


def _job(ts):
    return [(t, *film().at(t)) for t in ts]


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


def main(a):
    import hunt_film as hf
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
        ks = cat_keys() if a[1] == "c" else hare_keys()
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
    elif a[0] == "watch":
        t0, t1 = num if len(num) == 2 else (0.0, LEN)
        watch(a[1], t0, t1, cams, half or 24, slow=int(o.get("slow", 3)))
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
