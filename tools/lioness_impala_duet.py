"""The lioness catches an impala: a duet (2026-12-22, docs/plans/lioness-hunts.md; the way of working docs/plans/hunt-animations.md).

The story, joined from three rival versions: the impala feels something is wrong and looks the WRONG way (the prey's story);
it leaps away from what it imagines, straight at what is real. She has one bound, then stands up under the leap and takes it
out of the air. She is a post on two feet, it is an arrow, and the arrow wins: she goes over backward with it and it lands
beyond her, on its neck (the weight's). She never lets go: on her side, one paw hooked over its nape, she is the rope it
nearly breaks (the hunter's). Then she climbs up her own arm, puts her weight on its neck, and there is the long hold and
the quiet after.

    python tools/lioness_impala_duet.py              the two clips and the duet into the game's files (then: duets.py write lioness)
    python tools/lioness_impala_duet.py sheet A B N [views] [black] [zoom=N]   N pictures from A to B seconds
    python tools/lioness_impala_duet.py deep         how deep the bodies are in each other and in the ground, all through
"""
import json
import math
import sys
from functools import lru_cache
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import hunt_kit as hk  # noqa: E402
from model_parts import euler, rot  # noqa: E402

LEN = 10.0
SIZE = 0.97
L, I = hk.Actor("lioness", SIZE), hk.Actor("impala")
LC = {k: hk.clip_pose(L.anims, k, 0.0) for k in ("ambush_freeze", "idle", "rest", "pant")}
IC = {k: hk.clip_pose(I.anims, k, 99.0 if k == "dead" else 0.0) for k in ("idle", "dead")}
# The impala shies 22 degrees to its own right as it goes: everything runs along that line. s along it, n to its left.
PSI = -22.0
S = hk.Line(PSI)


def deg(e, a):
    """The way e degrees over the level, a = 1 along the line or -1 back."""
    return (a * math.cos(math.radians(e)), math.sin(math.radians(e)), 0.0)


def rots(p, **kw):
    for b, r in kw.items():
        p.setdefault(b, {})["rotation"] = [float(v) for v in r]


def tail(p, *rows):
    for i, r in enumerate(rows):
        p[f"tail_{i + 1}"] = {"rotation": [float(v) for v in r]}


def face_l(p, jaw=0.0, ears=0.0, squint=0.0):
    """ears: 0 up and forward, 1 pinned back."""
    rots(p, jaw=(jaw, 0, 0), ear_left=(-30 * ears, -18 * ears, 18 * ears), ear_right=(-30 * ears, 18 * ears, -18 * ears),
         brow_left=(0, 0, -10 * ears), brow_right=(0, 0, 10 * ears))
    for s in ("left", "right"):
        p[f"lid_{s}"] = {"position": [0.0, -squint, 0.0]}


def face_i(p, l=(-28, -18, 20), r=(-28, 18, -20), jaw=0.0, lid=0.0):
    rots(p, ear_l=l, ear_r=r, jaw=(jaw, 0, 0))
    for s in ("l", "r"):
        p[f"lid_{s}"] = {"position": [0.0, -lid, 0.0]}


def base_l(clip="idle"):
    p = hk.copy_pose(LC[clip])
    p["body"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
    return p


def base_i():
    p = hk.copy_pose(IC["idle"])
    p["waist"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
    return p


def body(act, p, place, fwd, up):
    act.turn_to(p, place, act.trunk_bone, S.matrix(fwd, up))


def turn(act, p, place, bone, up, face):
    act.turn_to(p, place, bone, S.matrix(face, up))


BENT = {("a", "b"): (-22, 34, -14, 0), ("a", "f"): (8, -14, 6), ("b", "h"): (-14, 22, -10, 0), ("b", "f"): (0, -14, 24, -10)}


def foot(act, p, place, tag, s, n, up=0.0, toe=0.0, yaw=0.0, bent=None, **_):
    """A foot flat on the ground at (s, n), the leg reaching there from an easy bend (or from bent), so it keeps its kind's own bend."""
    for b, v in zip(act.seg[tag], bent or BENT[("a" if act is L else "b", tag[0])]):
        rots(p, **{b: v if isinstance(v, tuple) else (v, 0, 0)})
    return act.steer(p, place, tag, S(s, act.home[tag][1] * act.size + up, n), 1.0, toe, yaw, rounds=30)


def folded(p, tag, hip, knee, hock, paw=10, out=0):
    """A hind leg of hers by its own joints (hip - is forward, knee + and hock - are its folds), so no knee ever bends backward."""
    rots(p, **{b: v for b, v in zip(L.seg[tag], ((hip, 0, out), (knee, 0, 0), (hock, 0, 0), (paw, 0, 0)))})


def fk_i(p, place, fl=None, fr=None, hl=None, hr=None):
    for tag, v in (("fl", fl), ("fr", fr), ("hl", hl), ("hr", hr)):
        if v:
            I.leg(p, place, tag, fk=v)


# === the impala's key poses =============================================================================================
def i_idle(t=0.0):
    return hk.clip_pose(I.anims, "idle", t), (0.0, 0.0, 0.0)


def i_wrong(more=0.0):
    """THE WRONGNESS: the head high and turned away from her; only the right ear already points at her."""
    b, pl = {}, (0.0, 0.0, 0.0)
    rots(b, waist=(-9 - more, 0, 0), chest=(-5, 4, 0), hips=(16 + more, 0, 0), neck_base=(-14, 14 + more, 0), neck_mid=(-6, 18, 0), head=(14 + more, 34, -5),
         tail_base=(38, 0, 6), tail_tip=(14, 0, 8))
    face_i(b, (4, 30, 0), (2, 62, 8))
    hk.add(b, "waist", position=[0.6, -1.0 - 0.5 * more, 2.4])
    rots(b, leg_fr_upper=(-24, 0, 0), leg_fr_fore=(-26, 0, 0), leg_fr_cannon=(82, 0, 0), leg_fr_hoof=(22, 0, 0))
    for tag, f, sd in (("fl", 1.0, 0.0), ("hl", 2.5, 0.0), ("hr", -1.5, -0.5)):
        h = I.home[tag]
        I.leg(b, pl, tag, I.to_stage(pl, [h[0] + sd, h[1], h[2] - f]), level=1.0)
    return b, pl


def i_load():
    """All of it goes down into the hocks; the forehand is already leaving."""
    pl = S.place(0, 0, 9)
    q = base_i()
    body(I, q, pl, deg(24, 1), (-0.4, 1, -0.05))
    rots(q, chest=(-6, -4, 0), hips=(22, 0, 0), neck_base=(4, 10, 0), neck_mid=(4, 12, 0), head=(12, 20, 0), tail_base=(30, 0, 0), tail_tip=(10, 0, 0))
    face_i(q, (-6, 20, 4), (-10, 40, -6))
    I.put(q, pl, "hips", [0, 15, 7.5], S(-6.5, 11.6, 0.6))
    fk_i(q, pl, fl=(-20, -50, 100, 20), fr=(-34, -40, 95, 24))
    foot(I, q, pl, "hl", -8.0, 2.6)
    foot(I, q, pl, "hr", -11.0, -3.4)
    return q, pl


def i_spring():
    """The last push off the ground."""
    pl = S.place(0, 0, 0)
    q = base_i()
    body(I, q, pl, deg(40, 1), (-1, 0.8, 0))
    rots(q, chest=(-4, 0, 0), hips=(6, 0, 0), neck_base=(16, 6, 0), neck_mid=(14, 10, 0), head=(8, 14, 0), tail_base=(70, 0, 0), tail_tip=(14, 0, 0))
    face_i(q, (-10, 14, 10), (-30, 18, -22), 6)
    I.put(q, pl, "hips", [0, 15, 7.5], S(1, 14.6, 0))
    foot(I, q, pl, "hl", -3.5, 2.2, toe=-40, up=-0.7, bent=(24, 10, 10, 15))
    foot(I, q, pl, "hr", -7, -2.6, toe=-52, up=0.6, bent=(30, 10, 10, 15))
    fk_i(q, pl, fl=(-34, -62, 112, 30), fr=(-4, -58, 80, 34))
    return q, pl


def i_catch(dip=20):
    """An arrow on nothing: it hangs on her arms, the hind legs still flying."""
    pl = S.place(0, 0, 0)
    q = base_i()
    body(I, q, pl, deg(-dip, 1), (0, 1, 0.1))
    rots(q, chest=(-6, 0, 0), hips=(10, 0, 0), neck_base=(-4, -10, 4), neck_mid=(-10, -10, 4), head=(10, -12, 0), tail_base=(60, 0, 0), tail_tip=(10, 0, 0))
    face_i(q, jaw=14)
    lp, lpl = l_catch()
    I.put(q, pl, "chest", [0, 15.5, -8], S.at(L.point(lp, lpl, "chest", [0, 11.0, -18]), -1.0, 2.5, -2.5))
    fk_i(q, pl, fl=(-36, -46, 95, 30), fr=(20, -40, 60, 30), hl=(62, 26, -8, 30), hr=(38, 30, 6, 26))
    return q, pl


def moved(got, ds, dy=0.0):
    p, pl = got
    p = hk.copy_pose(p)
    act = L if "body" in p else I
    hk.add(p, act.trunk_bone, position=[c / act.size for c in L_local(pl, S.way((ds, 0.0, 0.0)))])
    hk.add(p, act.trunk_bone, position=[0, dy / act.size, 0])
    return p, pl


def out(got):
    """a moment of after the fall, GAP further on"""
    return moved(got, GAP)


def L_local(pl, v):
    """a stage direction in the frame of a body whose root stands at pl"""
    a, b = hk.mk.world_to_stage(pl[:2], pl[2], [pl[0] + v[0], v[1], pl[1] + v[2]], 1.0, 0.0), hk.mk.world_to_stage(pl[:2], pl[2], [pl[0], 0.0, pl[1]], 1.0, 0.0)
    return [p - q for p, q in zip(a, b)]


def i_over():
    """The whole impala stands on its head in her arms."""
    pl = S.place(60, 0, 0)
    q = base_i()
    body(I, q, pl, deg(-84, 1), (1, 0.2, 0.15))
    rots(q, chest=(-4, -8, 0), hips=(12, 0, 0), neck_base=(-30, -46, 4), neck_mid=(-12, -19, -3), head=(5, -6, 0), tail_base=(80, 0, 0), tail_tip=(14, 0, 0))
    face_i(q, jaw=16)
    lp, lpl = l_over()
    I.put(q, pl, "chest", [0, 12.5, -5], S.at(L.point(lp, lpl, "chest", [0, 11.0, -15]), -1.5, 4.0, -3.0))
    fk_i(q, pl, fl=(-36, -46, 95, 30), fr=(20, -40, 60, 30), hl=(-22, 34, -24, 30), hr=(52, 30, 6, 26))
    return q, pl


def neck_i(q, pl, base, mid, head):
    """The neck and head laid by the way each points and the way its front faces."""
    for b, (up, face) in (("neck_base", base), ("neck_mid", mid), ("head", head)):
        turn(I, q, pl, b, up, face)


def i_slam():
    """The shoulder has struck; the rump has not."""
    pl = S.place(80, 0, 0)
    q = base_i()
    body(I, q, pl, deg(-126, 1), (0, -0.7, -0.6))
    rots(q, chest=(10, 0, 0), hips=(-8, 0, 0), tail_base=(80, 0, 0), tail_tip=(14, 0, 0))
    face_i(q, jaw=16, lid=0.3)
    I.put(q, pl, "chest", None, S(99, 8, -4))
    I.drop(q, pl)
    neck_i(q, pl, ((-0.8, -0.1, -0.1), (0, 0.8, 0.5)), ((-0.95, 0.3, -0.1), (0.2, 0.8, 0.5)), ((-0.6, 0.5, -0.65), (-0.5, 0.6, 0.6)))
    fk_i(q, pl, fl=(-30, -46, 70, 30), fr=(26, -60, 60, 30), hl=(40, 30, -10, 30), hr=(-14, 46, -30, 26))
    return q, pl


def i_flat():
    """The rump has come down after it: on its spine and near side, every leg going its own way."""
    pl = S.place(84, 0, 120)
    q = base_i()
    body(I, q, pl, (-0.97, -0.14, -0.1), (0.05, -0.62, -0.78))
    rots(q, chest=(6, 0, 0), hips=(-14, 0, 0), tail_base=(60, 0, 0), tail_tip=(14, 0, 0))
    face_i(q, jaw=16)
    I.put(q, pl, "chest", None, S(103, 8, -3))
    I.drop(q, pl)
    neck_i(q, pl, ((-0.8, 0.1, -0.25), (0.1, 0.8, 0.5)), ((-0.9, 0.35, -0.2), (0.2, 0.8, 0.5)), ((-0.6, 0.6, -0.5), (-0.6, 0.5, 0.6)))
    fk_i(q, pl, fl=(20, -60, 90, 30), fr=(-40, -20, 60, 30), hl=(-30, 50, -40, 30), hr=(50, 10, 6, 26))
    return q, pl


def i_brisket():
    """It has rolled up on its chest, the legs under it; the head comes up first of all."""
    pl = S.place(93, -1, 184)
    q = base_i()
    body(I, q, pl, (-1, 0.10, 0.02), (0.1, 1, -0.32))
    rots(q, chest=(-4, 0, 0), hips=(-8, 0, 0), tail_base=(40, 0, 0), tail_tip=(14, 0, 0), neck_base=(30, 0, 6), neck_mid=(10, -4, 4), head=(-34, -8, 0))
    face_i(q, jaw=10)
    I.put(q, pl, "chest", None, S(97, 8.6, -1.5))
    I.drop(q, pl, sink=-0.6)
    fk_i(q, pl, fl=(28, -92, 150, 10), fr=(10, -80, 120, 10), hl=(-60, 100, -116, 0), hr=(-50, 92, -100, 0))
    I.drop(q, pl, sink=0.2, only=(*I.seg["fl"], *I.seg["fr"], *I.seg["hl"], *I.seg["hr"], "chest", "waist", "hips"))
    return q, pl


def i_rump():
    """Up behind first, as its kind gets up: the knees are still on the ground and her arm is on its neck."""
    pl = S.place(94, -1, 186)
    q = base_i()
    body(I, q, pl, (-0.93, -0.40, 0.0), (-0.4, 0.93, -0.10))
    rots(q, chest=(4, 0, 0), hips=(-14, 0, 0), tail_base=(50, 0, 0), tail_tip=(14, 0, 0), neck_base=(34, 0, 0), neck_mid=(12, -6, 0), head=(-40, -10, 0))
    face_i(q, jaw=16)
    I.put(q, pl, "hips", [0, 16, 6], S(106, 13.0, -1))
    foot(I, q, pl, "hl", 107, -5)
    foot(I, q, pl, "hr", 111, 4)
    fk = dict(fl=(30, -84, 76, 40), fr=(-30, -70, 60, 30))
    fk_i(q, pl, **fk)
    d = I.low(q, pl)[0]
    hk.add(q, "waist", rotation=[0, 0, 0], position=[0, max(0.0, -d - 0.3), 0])
    foot(I, q, pl, "hl", 107, -5)
    foot(I, q, pl, "hr", 111, 4)
    return q, pl


def i_rope(back=0.0, neck=0.0):
    """THE ROPE: it is up, and one paw holds it by the nape. back: how far it has hauled away."""
    pl = S.place(96 + back, 0, 186)
    q = hk.clip_pose(I.anims, "mood_alert", 0.0)
    rots(q, waist=(-10 - 0.45 * neck, 0, 0), chest=(-4 - 0.2 * neck, 0, 0), hips=(-12, 0, 0), neck_base=(48 + neck, 0, 0), neck_mid=(18, -6, 0), head=(-48, -14, 0),
         tail_base=(60, 0, 0), tail_tip=(20, 0, 0))
    face_i(q, jaw=16)
    q["waist"]["position"] = [0, -2.2, 6.0]
    for _ in range(4):                                               # let down till its front hooves stand
        a = foot(I, q, pl, "fl", 91 + 0.75 * back, -4 - 0.15 * back)
        b = foot(I, q, pl, "fr", 91.5 + 0.9 * back, 3, toe=10)
        q["waist"]["position"][1] -= 0.8 * max(a, b)
    foot(I, q, pl, "hl", 104.5, -5)
    foot(I, q, pl, "hr", 107.5, 5)
    return q, pl


def i_down():
    """The shoulder is on the ground under her; the hind legs are the last to know."""
    pl = S.place(98, 0, 194)
    q = base_i()
    body(I, q, pl, (-0.90, -0.30, -0.22), (0.02, 0.55, -0.83))
    rots(q, chest=(4, -4, 0), hips=(-12, 4, 8), tail_base=(70, 0, 0), tail_tip=(20, 0, 0))
    face_i(q, jaw=18, lid=0.1)
    I.put(q, pl, "hips", [0, 16, 6], S(109, 11.0, -3.0))
    I.drop(q, pl, only=("chest", "waist", "hips"))
    neck_i(q, pl, ((-0.8, -0.05, -0.5), (-0.4, 0.3, 0.85)), ((-0.85, 0.15, -0.45), (-0.4, 0.2, 0.85)), ((-0.4, 0.6, -0.65), (-0.9, -0.2, 0.25)))
    foot(I, q, pl, "hl", 105, -4.5)
    foot(I, q, pl, "hr", 108.5, 5)
    flop(q, pl, "fl", 8, 3, 1.2, (30, -80, 80, 30))
    flop(q, pl, "fr", 11, -1, 3.0, (-10, -50, 70, 30))
    return q, pl


def flop(q, pl, tag, out, fwd, y, bent):
    """A leg of an animal on its side, lying where its weight leaves it: out from the belly, fwd toward the head, the hoof
    y over the ground, the knees a little bent."""
    m = I.turned(q, pl, "chest" if tag[0] == "f" else "hips")
    d, f = [-row[1] for row in m], [-row[2] for row in m]
    h = I.point(q, pl, I.seg[tag][0])
    un = lambda v: [c / (math.hypot(v[0], v[2]) or 1.0) for c in v]  # noqa: E731
    d, f = un(d), un(f)
    fk_i(q, pl, **{tag: bent})
    I.steer(q, pl, tag, [h[0] + out * d[0] + fwd * f[0], y, h[2] + out * d[2] + fwd * f[2]], rounds=30)


def i_bent():
    """Her arm goes over its back, and its head has to go down and out on the far side of her."""
    q, pl = i_rope(3.0, 2.0)
    rots(q, neck_base=(54, -26, 0), neck_mid=(18, -20, 0), head=(-40, -10, 14))
    return q, pl


def i_buckle():
    """Her weight is on its neck: the near knee has gone, the far leg is still straight."""
    pl = S.place(97, 0, 188)
    q = base_i()
    body(I, q, pl, (-0.90, -0.40, -0.12), (-0.38, 0.86, -0.36))
    rots(q, chest=(4, 0, 0), hips=(-10, 0, 0), tail_base=(60, 0, 0), tail_tip=(20, 0, 0), neck_base=(56, -34, 0), neck_mid=(10, -24, 0), head=(-24, -8, 20))
    face_i(q, jaw=18, lid=0.2)
    I.put(q, pl, "hips", [0, 16, 6], S(107, 12.8, -1.0))
    foot(I, q, pl, "hl", 104.5, -5)
    foot(I, q, pl, "hr", 107.5, 5)
    fk_i(q, pl, fl=(20, -96, 80, 40), fr=(-20, -44, 66, 30))
    d = I.low(q, pl)[0]
    hk.add(q, "waist", position=[0, max(0.0, -d - 0.3), 0])
    return q, pl


def lying(theta=25.0, s0=100.0, n0=0.0):
    """The game's own dead impala, its chest at (s0, n0), its head back along the line and theta to the far side."""
    q = hk.copy_pose(IC["dead"])
    off = q["root"]["position"]
    q["root"] = {"position": [0.0] * 3, "rotation": [0.0] * 3}
    hk.add(q, "waist", position=off)
    pl = S.place(0, 0, 180 + theta)
    c = S.of(I.point(q, pl, "chest"))
    return q, S.place(s0 - c[0], n0 - c[2], 180 + theta)


def i_held(lid=0.0, jaw=16.0, limp=0.0, lift=0.0):
    """THE HOLD: flat on its side, the neck bent back over to her, her jaws on the throat. limp: 1 nothing holds it any more."""
    q, pl = lying()
    k = 1.0 - limp
    rots(q, chest=(4 * k, -4 * k, 0), hips=(-12 + 8 * limp, 4 * k, 0), tail_base=(50 - 30 * limp, 0, -14), tongue=(0, 0, 0))
    face_i(q, jaw=jaw, lid=lid)
    body(I, q, pl, (-0.92, 0.0, -0.39), (0.39, 0.07 - 0.05 * limp, -0.92))
    I.drop(q, pl, only=("chest", "waist", "hips"))
    neck_i(q, pl, ((-0.75, 0.10 + lift - 0.05 * limp, -0.65), (-0.65, -0.2, 0.7)), ((-0.8, 0.2 + lift - 0.12 * limp, -0.55), (-0.55, -0.1, 0.8)),
           ((-0.72, 0.28 - 0.10 * limp, -0.66), (-0.66, -0.12, 0.74)))
    flop(q, pl, "fl", 10.5 + 1.5 * limp, 5 - 3 * limp, 1.1, (20, -40, 50, 20))
    flop(q, pl, "fr", 11.5 + 1.0 * limp, 0 - 3 * limp, 1.3 + 1.2 * k, (0, -30, 50, 20))
    flop(q, pl, "hl", 10.0 + 1.0 * limp, 1 - 3 * limp, 1.1, (-10, 40, -30, 10))
    flop(q, pl, "hr", 12.0, -4 - 2 * limp, 1.3 + 1.2 * k, (20, 20, -20, 10))
    return q, pl


def i_dead():
    """Nothing holds it any more: every leg lies where it fell. (Its own clip, dead_limp, holds this after the duet.)"""
    return i_held(lid=1.0, jaw=9.0, limp=1.0)


# === the lioness's key poses ============================================================================================
GAP = 4.5                       # it comes down an arm's length beyond her: one stretched arm is all that joins them, till she steps in
S0 = 78.0                       # where she lies when it begins


def l_start():
    return hk.copy_pose(LC["ambush_freeze"]), S.place(S0, 4, 180)


def l_coil():
    """The last of the stillness: the hind paws drawn in under her one after the other, the haunches loaded, the head not moved."""
    p, pl = l_start()
    p.pop("root", None)
    hk.add(p, "body", rotation=[4, 0, 0], position=[0, -1.4, 2.4])
    rots(p, chest=(13, 0, -2), waist=(-3, 0, 0), hips=(-12, 0, 3), neck=(12, 0, 0), head=(-28, 0, 0))
    tail(p, (30, 6, 0), (0, 6, 0), (-8, 8, 0), (-14, 8, 0), (-20, 8, 0))
    foot(L, p, pl, "fl", *_ds(pl, "fl", -1.0, 0.5))
    foot(L, p, pl, "fr", *_ds(pl, "fr", 1.5, -0.5))
    foot(L, p, pl, "bl", *_ds(pl, "bl", 1.0, 0.0))
    foot(L, p, pl, "br", *_ds(pl, "br", -1.5, 0.0))
    return p, pl


def _ds(pl, tag, fwd, side):
    """(s, n) of a foot of the crouching lioness, moved fwd and to her left."""
    q = LC["ambush_freeze"]
    v = L.local(q, L.seg[tag][-1])
    a = S.of(L.to_stage(pl, [v[0] + side, v[1], v[2] - fwd]))
    return a[0], a[2]


def l_launch():
    """The bound: a flat spear, everything behind the hind toes, the forelegs already off."""
    pl = S.place(68, 4, 184)
    p = base_l()
    body(L, p, pl, (-1, 0.10, 0), (0.1, 1, 0))
    rots(p, chest=(-2, 0, 0), waist=(-6, 0, 0), hips=(-10, 0, 0), neck=(4, 0, 0), head=(-6, 0, 0))
    face_l(p, 0, 0.6, 0.3)
    tail(p, (10, 4, 0), (6, 6, 0), (0, 6, 0), (-6, 8, 0), (-6, 8, 0))
    L.put(p, pl, "hips", None, S(73.5, 13.4, 5))
    foot(L, p, pl, "bl", 85, 0, toe=-50, up=1.4, bent=(45, 0, 0, 0))
    foot(L, p, pl, "br", 88, 9.5, toe=-36, up=1.8, bent=(45, 0, 0, 0))
    L.leg(p, pl, "fl", S(37, 9, -1))
    L.leg(p, pl, "fr", S(43, 6, 9))
    return p, pl


def l_spring():
    """Her hind feet have come in under her, the head and the chest are already going up."""
    pl = S.place(44, 6, 200)
    p = base_l()
    body(L, p, pl, (-0.74, 0.66, -0.26), (0.5, 1, 0))
    rots(p, chest=(8, 5, -3), waist=(-2, 0, 0), hips=(-14, 0, 4), neck=(2, 6, 0), head=(8, 6, 4))
    face_l(p, 6, 0.8, 0.2)
    L.put(p, pl, "hips", None, S(52.5, 9.8, 6))
    tail(p, (56, -6, 0), (10, -10, 0), (-16, -14, 0), (-22, -14, 0), (-10, -10, 0))
    foot(L, p, pl, "bl", 45, -5)
    foot(L, p, pl, "br", 54, 9)
    L.leg(p, pl, "fl", S(24, 24, -8))
    L.leg(p, pl, "fr", S(27, 11, 13))
    return p, pl


@lru_cache(None)
def _catch():
    pl = S.place(34, 0, 180)
    p = base_l()
    body(L, p, pl, deg(66, -1), (1, 0.3, 0.0))
    rots(p, chest=(-6, 0, -4), waist=(4, 0, 3), hips=(6, 0, 3), neck=(6, 0, 0), head=(26, 16, -6))
    face_l(p, 20, 1)
    tail(p, (62, 6, 0), (22, 8, 0), (8, 8, 0), (-10, 8, 0), (-18, 6, 0))
    L.put(p, pl, "hips", None, S(49, 15.6, 1))
    foot(L, p, pl, "bl", 45, -5)
    foot(L, p, pl, "br", 54, 7)
    return p, pl


def l_catch():
    """She is a post on two feet."""
    p, pl = _catch()
    return hk.copy_pose(p), pl


@lru_cache(None)
def _over():
    pl = S.place(52, 0, 190)
    p = base_l()
    body(L, p, pl, deg(38, 1), (0.6, -1, 0))
    rots(p, chest=(16, 0, 0), waist=(-8, 0, 0), hips=(-14, 0, 0), neck=(3, -18, -2), head=(20, -4, 11))
    face_l(p, 16, 1)
    L.put(p, pl, "hips", None, S(55, 12, 0))
    L.drop(p, pl)
    tail(p, (96, 10, 0), (14, 14, 0), (0, 14, 0), (-2, 12, 0), (-8, 10, 0))
    folded(p, "bl", -14, 34, -20, out=8)
    folded(p, "br", -40, 56, -30, out=-8)
    return p, pl


def l_over():
    """The post breaks backward: her rump is on the ground and she still has it."""
    p, pl = _over()
    return hk.copy_pose(p), pl


def l_slam():
    """Flat on her back under its neck; she has not let go."""
    pl = S.place(56, 0, 185)
    p = base_l()
    body(L, p, pl, deg(-24, 1), (0, -0.85, -0.45))
    rots(p, chest=(10, 0, 0), waist=(-6, 0, 4), hips=(-12, 0, 6), neck=(44, 10, -12), head=(24, 16, 0))
    face_l(p, 16, 1.2)
    L.put(p, pl, "hips", None, S(61, 8, 4))
    L.drop(p, pl, only=("chest", "waist", "hips", "neck", "head"))
    tail(p, (34, 8, 0), (12, 14, 0), (-6, 14, 0), (-14, 12, 0), (-20, 10, 0))
    folded(p, "bl", -30, 62, -34, out=10)
    folded(p, "br", -8, 44, -28, out=-12)
    L.leg(p, pl, "fr", S(88, 16, 16))
    return p, pl


def l_slid():
    """It has dragged her on a little; her legs come down out of the air."""
    pl = S.place(60, 0, 120)
    p = base_l()
    body(L, p, pl, (0.97, -0.10, 0), (0.05, -0.80, -0.62))
    rots(p, chest=(8, 0, 0), waist=(4, 0, 2), hips=(6, 0, 4), neck=(38, 6, -8), head=(18, 14, 6))
    face_l(p, 18, 1)
    L.put(p, pl, "hips", None, S(61.5, 8, 3))
    L.drop(p, pl, only=("chest", "waist", "hips", "neck", "head"))
    tail(p, (20, 8, 0), (0, 14, 0), (-6, 14, 0), (-10, 12, 0), (-10, 10, 0))
    folded(p, "bl", -48, 84, -50, out=6)
    folded(p, "br", -30, 70, -42, out=-6)
    L.leg(p, pl, "fr", S(86, 9, 17))
    return p, pl


def l_side():
    """Rolling over toward it on her right side, the hind legs drawn up to find the ground."""
    pl = S.place(64, 0, 30)
    p = base_l()
    body(L, p, pl, (0.98, 0.02, 0.05), (0, -0.25, -0.97))
    rots(p, chest=(-2, -6, 8), waist=(10, 0, 0), hips=(12, 4, 10), neck=(24, -4, 6), head=(0, 4, 26))
    face_l(p, 22, 1)
    L.put(p, pl, "body", None, S(70.5, 7, -3))
    L.drop(p, pl, only=("chest", "waist", "hips", "neck", "head"))
    tail(p, (0, 0, 0), (4, 10, 0), (6, 16, 0), (4, 24, 0), (4, 24, 0))
    folded(p, "bl", -44, 78, -46, out=2)
    folded(p, "br", -28, 60, -38)
    foot(L, p, pl, "fr", 83, 12)
    return p, pl


def l_rope(back=0.0, pull=0.0, up=0.0):
    """THE ROPE: it is up, she is down, and one paw over its nape is all she has. back: how far she has been hauled; pull: her
    shoulder dragged out ahead of the rest of her; up: and off the ground."""
    pl = S.place(44 + back, -2, 0)
    p = base_l()
    rots(p, body=(-8 - 5 * pull, 0, -84 + 8 * pull), chest=(-10 - 8 * pull, -8 - 6 * pull, 10 + 6 * pull), waist=(4 - 5 * pull, 0, 0), hips=(-4 + 8 * pull, 4, 20 - 6 * pull),
         neck=(36 - 10 * pull, -8, 14), head=(-10 - 8 * pull, 0, 36))
    face_l(p, 26 - 12 * pull, 1, 0.5 * pull)
    L.put(p, pl, "body", None, S(71.8 + back, 6.7 + up, 0))
    foot(L, p, pl, "fr", 82 + back, 11)
    foot(L, p, pl, "br", 69 + 0.6 * back, 13)
    foot(L, p, pl, "bl", 61 + 0.6 * back, 15)
    tail(p, (-14, 0, 0), (6, 10, 0), (10, 20, 0), (5, 30, 0), (5, 30, 0))
    return p, pl


def l_climb():
    """She has got her belly under her and her hind feet on the ground, and pulls herself up her own arm."""
    pl = S.place(60, 1, 2)
    p = base_l()
    body(L, p, pl, (0.97, 0.10, 0.02), (-0.1, 1, -0.30))
    rots(p, chest=(-4, -4, 6), waist=(-4, 0, 0), hips=(-10, 0, 6), neck=(-6, 4, 0), head=(4, 4, 18))
    face_l(p, 26, 1)
    L.put(p, pl, "body", None, S(74, 11.2, 5.0))
    foot(L, p, pl, "bl", 57, 8)
    foot(L, p, pl, "br", 64, -8)
    foot(L, p, pl, "fr", 82, -8)
    tail(p, (30, 0, 0), (10, 10, 0), (0, 16, 0), (-6, 20, 0), (-6, 20, 0))
    return p, pl


def l_press(y=9.6, up=0.0):
    """She comes down with it: her chest on its shoulder till it is on the ground, her hips no higher than they have to be."""
    pl = S.place(64, 3, -4)
    p = base_l()
    rots(p, body=(5 - 12 * up, 0, 5), chest=(6, 0, 0), waist=(-6, -2, 0), hips=(-14, -2, 0), neck=(14, -10, 0), head=(14, -14, 4))
    face_l(p, 26, 1)
    L.put(p, pl, "chest", None, S(74, y + 2.0, 3.4))
    foot(L, p, pl, "bl", 52, 11)
    foot(L, p, pl, "br", 59, -7)
    foot(L, p, pl, "fl", 80, 11)
    tail(p, (50, 4, 0), (20, 8, 0), (6, 12, 0), (-10, 14, 0), (-20, 12, 0))
    return p, pl


def l_hold(low=0.0):
    """THE HOLD: hind feet braced wide, rump high, an arm on its shoulder, jaws on the throat."""
    pl = S.place(66, 4, -6)
    p = base_l()
    rots(p, body=(12, 0, 4), chest=(10, -6, 0), waist=(-4, -4, 0), hips=(-6, -4, 0), neck=(34, -18, 0), head=(-4, -20, 6))
    face_l(p, 25, 0.9, 0.3)
    L.put(p, pl, "chest", None, S(70.5, 13.4 - low, 5.5))
    foot(L, p, pl, "bl", 52, 11)
    foot(L, p, pl, "br", 59, -7)
    foot(L, p, pl, "fl", 78, 9)
    tail(p, (46, 6, 0), (30, 10, 0), (20, 14, 0), (0, 14, 0), (-20, 10, 0))
    return p, pl


def l_elbows():
    """Down in front first; the hips have not decided yet."""
    p, pl = l_lain()
    q, ql = l_hold(1.0)
    pl = S.place(64, 4, -4)
    rots(p, body=(16, 0, 2), chest=(2, -2, 0), waist=(-2, 0, 0), hips=(-10, 0, 2), neck=(8, -6, 0), head=(2, -10, 8))
    L.put(p, pl, "chest", None, S(71, 9.0, 1.0))
    foot(L, p, pl, "bl", 52, 11)
    foot(L, p, pl, "br", 59, -7)
    tail(p, (44, 8, 0), (20, 12, 0), (6, 16, 0), (-6, 16, 0), (-14, 14, 0))
    return p, pl


def l_lain():
    """The hips have come down after the chest; the jaws have not moved."""
    pl = S.place(62, 4, -3)
    p = base_l("rest")
    p.pop("root", None)
    rots(p, body=(-6, 0, 0), chest=(4, -4, 0), waist=(2, 2, 0), hips=(4, 6, 8), neck=(30, -6, 0), head=(2, -10, 10))
    face_l(p, 25, 0.5, 0.6)
    L.put(p, pl, "hips", None, S(56, 8.6, 4))
    L.drop(p, pl)
    tail(p, (20, 14, 0), (0, 20, 0), (-10, 24, 0), (-10, 26, 0), (0, 26, 0))
    return p, pl


def l_end():
    """She lies up at its neck, the head high, breathing."""
    pl = S.place(62, 4, 0)
    p = hk.copy_pose(LC["pant"])
    p.pop("root", None)
    p["jaw"] = {"rotation": [0.45 * v for v in p.get("jaw", {}).get("rotation", [14, 0, 0])]}
    return p, pl


KEYS_I = {}
KEYS_L = {}


def keys():
    global KEYS_I
    if KEYS_I:
        return KEYS_L, KEYS_I
    KEYS_I.update({
        0.0: i_idle(0.0), 0.56: i_idle(0.56), 0.80: i_wrong(), 1.14: i_wrong(1.0), 1.30: i_load(), 1.44: i_spring(), 1.60: moved(i_catch(12), -2.0), 1.74: moved(i_catch(38), 2.6),
        1.98: i_over(), 2.26: moved(i_slam(), 0.1 * GAP), 2.46: out(i_flat()), 3.06: out(i_brisket()), 3.42: out(i_rump()), 3.76: out(i_rope()), 3.92: out(i_rope(5.6, 17.0)), 4.16: out(i_rope(2.0, -5.0)),
        4.36: out(i_rope(5.0, 12.0)), 4.54: out(i_bent()), 4.74: out(i_buckle()), 4.90: out(i_down()), 5.04: out(i_held()), 5.36: out(i_held()), 7.60: out(i_held(lid=0.4)), 8.10: out(i_dead()), LEN: out(i_dead())})
    KEYS_L.update({
        0.0: l_start(), 0.45: l_start(), 1.12: l_coil(), 1.26: l_launch(), 1.47: l_spring(), 1.60: moved(l_catch(), -2.0), 1.74: moved(l_catch(), 2.6), 1.98: l_over(), 2.26: l_slam(),
        2.52: l_slid(), 3.10: l_side(), 3.72: l_rope(), 3.92: l_rope(4.6, 1.0, 1.4), 4.05: l_rope(5.4, 0.3), 4.22: l_rope(4.0), 4.38: l_rope(6.0, 1.0, 3.0), 4.62: out(l_climb()),
        4.86: out(l_press(12.6, 0.4)), 5.03: out(l_press(9.6)), 5.34: out(l_hold()), 5.50: out(l_hold()),
        5.92: out(l_hold(2.0)), 6.96: out(l_hold(2.3)), 7.32: out(l_elbows()), 7.46: out(l_elbows()), 7.86: out(l_lain()), 8.45: out(l_lain()), 9.0: out(l_end()), LEN: out(l_end())})
    # rolling along her back she never leaves the ground, and it hangs on her: three moments between her rump's landing and
    # her shoulders', as the first pass has them, let down onto it
    sl, si = hk.Score(L, KEYS_L, PATH_L), hk.Score(I, KEYS_I, PATH_I)
    for t, w in ((1.90, 0.0), (2.05, 0.4), (2.12, 0.75), (2.19, 0.9)):
        pl, pi = tuple(PL(t)), tuple(PI(t))
        p, q = sl.pose(t, pl), si.pose(t, pi)
        d = L.low(p, pl, ("chest", "waist", "hips", "neck", "head", "body"))[0] + 0.4
        hk.add(p, "body", position=[0, -d / SIZE, 0])
        lo = I.low(q, pi)[0] - w * d
        hk.add(q, "waist", position=[0, -w * d - min(0.0, lo + 0.3), 0])
        KEYS_L[t], KEYS_I[t] = (p, pl), (q, pi)
    # getting up is three tries, not one: up on the chest and flat again; nothing; then the heave. (time: how far on the way
    # from flat to its chest, as the first pass has it.) All the way it lies on something
    si = hk.Score(I, KEYS_I, PATH_I)
    for t, u in ((2.68, 2.84), (2.82, 2.62), (2.96, 2.64), (3.10, 3.06)):
        pi = tuple(PI(t))
        q = si.pose(u, pi) if u != 3.06 else i_brisket()[0]
        if u != 3.06:
            I.drop(q, pi, sink=0.3, only=(*I.seg["fl"], *I.seg["fr"], *I.seg["hl"], *I.seg["hr"], "chest", "waist", "hips"))
        KEYS_I[t] = (q, pi) if u != 3.06 else out(i_brisket())
    KEYS_I.pop(3.06, None)
    KEYS_I = dict(sorted(KEYS_I.items()))
    return KEYS_L, KEYS_I


PATH_L = {0.0: S.place(S0, 4, 180), 1.12: S.place(S0, 4, 180), 1.44: S.place(50, 4, 182), 1.68: S.place(46, 2, 184),
          2.26: S.place(58, 0, 180), 2.55: S.place(62, 0, 140), 3.10: S.place(62, 0, 30), 3.45: S.place(56, 0, 0), 4.40: S.place(60, 1, 0),
          5.34: S.place(66 + GAP, 4, -6), 6.90: S.place(66 + GAP, 4, -6), 7.86: S.place(62 + GAP, 4, -2), 9.0: S.place(62 + GAP, 4, 0), LEN: S.place(62 + GAP, 4, 0)}
_end = lying(s0=100.0 + GAP)[1]
_end = (_end[0], _end[1], _end[2] - 360.0)                          # (it goes round by its right: that way its body turns back to where its clips begin)
PATH_I = {0.0: (0.0, 0.0, 0.0), 1.14: (0.0, 0.0, 0.0), 1.44: S.place(2, 0, 4), 1.68: S.place(24, 0, 0), 1.98: S.place(64, 0, 0), 2.26: S.place(88, 0, -40),
          2.60: S.place(94 + GAP, 0, -120), 3.06: S.place(96 + GAP, 0, -176), 3.76: S.place(96 + GAP, 0, -174), 4.74: S.place(97 + GAP, 0, -172), 5.20: _end, LEN: _end}

PL, PI = hk.track(PATH_L), hk.track(PATH_I)
ST = lambda s, n, up=0.0: S(s, up, n)  # noqa: E731
sf = {t: _ds(S.place(S0, 4, 180), t, 0, 0) for t in L.seg}
NAPE = [-1.2, 25.6, -5.6]                                            # just behind its horns
FEET_L = {
    "bl": [(0.0, 0.60, "ground", ST(*sf["bl"])), (0.74, 1.24, "ground", ST(sf["bl"][0] - 3.5, sf["bl"][1]), {"lift": 1.2, "toe": 0}),
           (1.25, 1.29, "ground", ST(85, 0, 2.2), {"toe": -50}), (1.45, 1.60, "ground", ST(45, -5), {"lift": 3.0}), (1.70, 1.78, "ground", ST(48, -5)), (1.92, 3.36, "free"),
           (3.60, 3.92, "ground", ST(61, 15), {"lift": 1}), (4.08, 4.18, "ground", ST(63.6, 15)),
           (4.40, 4.72, "ground", ST(57 + GAP, 8), {"lift": 3}), (4.90, 5.56, "ground", ST(52 + GAP, 11), {"lift": 2.5}), (5.72, 7.42, "ground", ST(48.5 + GAP, 12.5), {"lift": 2.5})],
    "br": [(0.0, 0.80, "ground", ST(*sf["br"])), (0.94, 1.24, "ground", ST(sf["br"][0] - 1.0, sf["br"][1]), {"lift": 1.0}),
           (1.25, 1.27, "ground", ST(88, 9.5, 1.8), {"toe": -36}), (1.42, 1.61, "ground", ST(54, 8), {"lift": 3.0}), (1.71, 1.88, "ground", ST(56.5, 8)), (2.04, 3.5, "free"),
           (3.70, 3.90, "ground", ST(69, 13), {"lift": 1}), (4.06, 4.28, "ground", ST(71.6, 13)), (4.54, 6.36, "ground", ST(59 + GAP, -7), {"lift": 3.5}), (6.54, 7.26, "ground", ST(56 + GAP, -8.5), {"lift": 2})],
    "fl": [(0.0, 1.13, "ground", ST(*sf["fl"])), (1.22, 1.50, "free"), (1.58, 2.02, "hide", "chest", [-6, 17, -2], {"sole": [-1, 0.2, 0]}), (2.26, 4.40, "hide", "neck_mid", NAPE, {"sole": [-0.35, 0, 1]}),
           (4.56, 4.94, "hide", "chest", [-4.4, 20.5, -5.5], {"sole": [-1, 0.8, 0]}), (5.12, 5.60, "ground", ST(77 + GAP, 12), {"lift": 2}), (5.80, 7.05, "ground", ST(74 + GAP, 13), {"lift": 2})],
    "fr": [(0.0, 1.16, "ground", ST(*sf["fr"])), (1.24, 1.46, "free"), (1.60, 1.98, "hide", "chest", [4.6, 19.5, 1], {"sole": [1, 0.4, 0]}), (2.20, 2.75, "free"),
           (3.15, 3.80, "ground", ST(82.5, 11), {"lift": 1}), (4.00, 4.16, "ground", ST(86.5, 11)), (4.36, 4.50, "ground", ST(83 + GAP, 5, 0.6), {"lift": 3}), (4.72, 7.10, "hide", "chest", [-6.2, 16.5, -3], {"sole": [-1, 0, 0]})],
}
_p = LC["pant"]                                                      # her feet at the end are where her panting clip has them
end_feet = {t: S.of(L.to_stage(S.place(62 + GAP, 4, 0), L.local(_p, L.seg[t][-1]))) for t in L.seg}
for _t, _a in (("bl", 7.72), ("br", 7.54), ("fl", 7.26), ("fr", 7.40)):
    FEET_L[_t] += [(_a, 8.6, "ground", ST(end_feet[_t][0], end_feet[_t][2]), {"lift": 1.5}), (9.1, LEN, "free")]
i0 = {t: (I.home[t][0], I.home[t][2]) for t in I.seg}
FEET_I = {
    "fl": [(0.0, 1.16, "ground", [i0["fl"][0], 0.0, i0["fl"][1]]), (1.27, 3.42, "free"), (3.56, 3.80, "ground", ST(91 + GAP, -4), {"lift": 1}),
           (3.95, 4.58, "ground", ST(95.5 + GAP, -5), {"lift": 1.2}), (4.70, LEN, "free")],
    "fr": [(0.0, 0.62, "ground", [i0["fr"][0], 0.0, i0["fr"][1]]), (0.76, 3.32, "free"), (3.46, 3.84, "ground", ST(91.5 + GAP, 3), {"lift": 1}),
           (4.00, 4.26, "ground", ST(97.5 + GAP, 3.5), {"lift": 1.6}), (4.37, 4.78, "ground", ST(95.5 + GAP, 4, 0.2), {"lift": 1.5}), (4.90, LEN, "free")],
    "hl": [(0.0, 1.17, "ground", [i0["hl"][0], 0.0, i0["hl"][1]]), (1.25, 1.42, "ground", ST(-8, 2.6), {"lift": 1}), (1.48, 2.98, "free"), (3.10, 3.52, "ground", ST(107 + GAP, -5), {"lift": 2}),
           (3.64, 3.80, "ground", ST(105.5 + GAP, -5), {"lift": 1}), (3.92, 4.24, "ground", ST(111 + GAP, -6, 0.2), {"lift": 2}), (4.36, 4.82, "ground", ST(106 + GAP, -5, 0.1), {"lift": 1.5}), (4.98, LEN, "free")],
    "hr": [(0.0, 1.19, "ground", [i0["hr"][0], 0.0, i0["hr"][1]]), (1.27, 1.43, "ground", ST(-11, -3.4), {"lift": 1}), (1.49, 3.02, "free"), (3.16, 3.58, "ground", ST(110 + GAP, 4), {"lift": 2}),
           (3.72, 3.96, "ground", ST(108 + GAP, 5), {"lift": 1}), (4.14, 4.34, "ground", ST(112 + GAP, 5), {"lift": 1.2}), (4.46, 4.88, "ground", ST(109 + GAP, 5), {"lift": 1.5}), (5.02, LEN, "free")],
}
LAG_L = {"waist": 0.02, "hips": 0.04, "tail_1": 0.05, "tail_2": 0.08, "tail_3": 0.11, "tail_4": 0.15, "tail_5": 0.19}
LAG_I = {"hips": 0.03, "neck_mid": 0.02, "head": 0.04, "tail": 0.05, "ear": 0.04}


# === the small things: what jerks, what answers, what breathes ===========================================================
def hit(t, t0, up=0.07, down=0.26):
    """A burst: up at once, dying away."""
    if t <= t0:
        return 0.0
    return hk.ss(t0, t0 + up, t) if t < t0 + up else math.exp(-(t - t0 - up) / down * 1.6) * hk.clamp(1.0 - (t - t0 - up) / (3.2 * down))


def env(t, a, b, c, d):
    return hk.ss(a, b, t) * (1.0 - hk.ss(c, d, t))


def wave(t, hz, ph=0.0):
    return math.sin(2 * math.pi * (hz * t + ph))


# its kicks in the hold: (when, which leg, how hard). Fewer and weaker, and longer apart, till only one leg stretches
KICKS = [(5.44, "hr", 1.35), (5.56, "hl", 1.2), (5.74, "hr", 1.1), (5.88, "hl", 0.8), (6.26, "hl", 0.95), (6.40, "hr", 0.9), (6.56, "hl", 0.5), (7.00, "hr", 0.5), (7.13, "hl", 0.3)]
BURSTS = ((5.46, 1.15), (5.76, 0.8), (6.28, 0.85), (7.02, 0.4))       # what the whole of it does with them: the back bends, the rump jumps
STRETCH = (7.62, 7.95, 8.10, 8.75)                                   # the last of it: one hind leg pushes out, holds, sinks


def extra_i(t):
    e = {}
    w = env(t, 2.20, 2.32, 2.60, 3.0)                                # on its back: every leg its own way
    if w > 0:
        for tag, hz, ph, a in (("hl", 3.3, 0.0, 34), ("hr", 2.9, 0.42, 30), ("fl", 3.7, 0.15, 24), ("fr", 3.1, 0.68, 28)):
            s = I.seg[tag]
            v = wave(t, hz, ph)
            hk.add(e, s[0], [a * w * v, 0, 6 * w * wave(t, hz * 0.7, ph)])
            hk.add(e, s[1], [-a * 0.9 * w * wave(t, hz, ph - 0.12), 0, 0])
            hk.add(e, s[2], [a * 0.8 * w * wave(t, hz, ph - 0.2), 0, 0])
        hk.add(e, "neck_base", [5 * w * wave(t, 2.6), 6 * w * wave(t, 2.1, 0.3), 0])
        hk.add(e, "head", [8 * w * wave(t, 2.6, -0.15), 0, 6 * w * wave(t, 2.1)])
    for t0, tag, a in KICKS:
        s, k = I.seg[tag], a * hit(t, t0)
        if k:
            pull = a * hit(t, t0 - 0.10, 0.09, 0.08)
            hk.add(e, s[0], [52 * k - 34 * pull, 0, 0])
            hk.add(e, s[1], [-34 * k + 40 * pull, 0, 0])
            hk.add(e, s[2], [24 * k - 40 * pull, 0, 0])
            k2 = a * hit(t, t0 + 0.03)
            hk.add(e, "hips", [-7 * k2, 4 * k2, 0])
            hk.add(e, "neck_base", [5 * a * hit(t, t0 + 0.06), 0, 0])
            hk.add(e, "head", [-9 * a * hit(t, t0 + 0.09), 0, 5 * a * hit(t, t0 + 0.07)])
            for f, m in (("fl", 10), ("fr", -8)):
                hk.add(e, I.seg[f][0], [m * a * hit(t, t0 + 0.05), 0, 0])
    for t0, a in BURSTS:
        j = a * hit(t, t0, 0.06, 0.13)
        hk.add(e, "waist", [4 * j, 5 * j, 0])
        hk.add(e, "hips", [-22 * j, 11 * j, 0])
        hk.add(e, "chest", [5 * a * hit(t, t0 + 0.05, 0.07, 0.15), -4 * a * hit(t, t0 + 0.05, 0.07, 0.15), 0])
    b = hit(t, 1.60, 0.05, 0.13)                                     # its front stops dead on her; the rest of it has not heard
    hk.add(e, "neck_base", [13 * b, 0, 0])
    hk.add(e, "head", [15 * hit(t, 1.63, 0.05, 0.12), 0, 0])
    hk.add(e, "hips", [-9 * hit(t, 1.63, 0.07, 0.2), 0, 0])
    b = hit(t, 2.46, 0.06, 0.10)                                     # the rump comes down, and jumps
    hk.add(e, "hips", [-9 * b, 0, 0])
    a, b, c, d = STRETCH
    k = env(t, a, b, c, d)
    if k:
        shiver = 1.0 + 0.10 * wave(t, 9.0) * env(t, b - 0.1, b, c, c + 0.2)
        for bone, v in zip(I.seg["hr"], (30, -22, 24, 8)):
            hk.add(e, bone, [v * k * shiver, 0, 0])
        hk.add(e, "tail_base", [14 * k, 0, 0])
    puff = env(t, 4.9, 5.3, 6.9, 8.0) * wave(t, 2.5)                 # its breath, till there is none
    hk.add(e, "chest", [0.9 * puff, 0, 0])
    hk.add(e, "jaw", [3.0 * puff, 0, 0])
    for t0, ear, sg in ((0.30, "ear_l", 1), (6.35, "ear_l", 1)):
        hk.add(e, ear, [0, 26 * sg * hit(t, t0, 0.05, 0.10), 0])
    hk.add(e, "head", [0, 0, 1.5 * wave(t, 7.0) * env(t, 0.86, 0.9, 1.05, 1.14)])      # all of it one held breath
    return e


def extra_l(t):
    e = {}
    w = env(t, 0.50, 0.66, 0.96, 1.12)                               # the haunches tread, nothing else does
    hk.add(e, "hips", [0, 2.2 * w * wave(t, 2.6), 3.4 * w * wave(t, 2.6, 0.1)])
    hk.add(e, "waist", [0, -1.2 * w * wave(t, 2.6), 0])
    hk.add(e, "tail_4", [0, 9 * w * wave(t, 2.6, -0.15), 0])
    hk.add(e, "tail_5", [0, 26 * hit(t, 0.22, 0.09, 0.16) - 20 * hit(t, 0.62, 0.08, 0.14) + 14 * w * wave(t, 2.6, -0.25), 0])
    for t0, tag, a in KICKS:                                         # each kick comes up its neck into hers, then her shoulders, her back, her tail
        sg = 1 if tag == "hl" else -1
        hk.add(e, "chest", [2.0 * a * hit(t, t0 + 0.09, 0.09), 2.2 * sg * a * hit(t, t0 + 0.09, 0.09), 0])
        hk.add(e, "hips", [-2.0 * a * hit(t, t0 + 0.15, 0.10), -2.4 * sg * a * hit(t, t0 + 0.15, 0.10), 0])
        for i, m in enumerate((5, 7, 9, 12, 14)):
            hk.add(e, f"tail_{i + 1}", [0, sg * m * a * hit(t, t0 + 0.16 + 0.05 * i, 0.12, 0.3), 0])
        for ear, sg2 in (("ear_left", -1), ("ear_right", 1)):
            hk.add(e, ear, [-8 * a * hit(t, t0 + 0.04), 6 * sg2 * a * hit(t, t0 + 0.04), 0])
    w = env(t, 2.45, 2.7, 3.20, 3.50)                                # the hind leg that is up claws at it, and finds nothing
    if w:
        for bone, a, ph in (("leg_bl_1", 7, 0.0), ("leg_bl_2", 9, -0.14), ("leg_bl_3", 6, -0.24), ("leg_bl_paw", 8, -0.32)):
            hk.add(e, bone, [a * w * wave(t, 1.9, ph), 0, 4 * w * wave(t, 0.95, ph)])
    b = env(t, 5.3, 5.8, 8.2, 8.6) * wave(t, 1.25)                   # through the nose, deep: she has only that to do
    hk.add(e, "chest", [0.9 * b, 0, 0])
    hk.add(e, "waist", [-1.3 * b, 0, 0])
    b = env(t, 8.55, 8.9, 20, 21) * wave(t, 2.5, 0.1)                # and then the mouth is free
    hk.add(e, "chest", [0.8 * b, 0, 0])
    hk.add(e, "waist", [-1.0 * b, 0, 0])
    hk.add(e, "jaw", [2.6 * b, 0, 0])
    for t0, a in BURSTS:
        sg = -1 if t0 in (5.76, 7.02) else 1                         # tugged one way, then the other
        hk.add(e, "chest", [-4 * a * hit(t, t0 + 0.09, 0.08), 6 * sg * a * hit(t, t0 + 0.09, 0.08), 3 * sg * a * hit(t, t0 + 0.09, 0.08)])
        hk.add(e, "waist", [3 * a * hit(t, t0 + 0.13, 0.10), -6 * sg * a * hit(t, t0 + 0.13, 0.10), 0])
        hk.add(e, "hips", [0, -6 * sg * a * hit(t, t0 + 0.18, 0.11), 5 * sg * a * hit(t, t0 + 0.18, 0.11)])
        for i, m in enumerate((8, 11, 14, 18, 22)):
            hk.add(e, f"tail_{i + 1}", [0, sg * m * a * hit(t, t0 + 0.18 + 0.06 * i, 0.12, 0.34), 0])
    for t0, a in ((2.64, 0.6), (3.06, 1.0)):                         # each try of its to get up comes down her arm
        hk.add(e, "chest", [-9 * a * hit(t, t0 + 0.04, 0.08, 0.2), -7 * a * hit(t, t0 + 0.04, 0.08, 0.2), 8 * a * hit(t, t0 + 0.04, 0.08, 0.2)])
        hk.add(e, "waist", [0, -5 * a * hit(t, t0 + 0.09, 0.09, 0.2), 0])
        hk.add(e, "hips", [0, 11 * a * hit(t, t0 + 0.13, 0.10, 0.22), -5 * a * hit(t, t0 + 0.13, 0.10, 0.22)])
    b = hit(t, 1.60, 0.05, 0.12)                                     # THE BLOW: her chest is stopped and driven back, her head goes on
    hk.add(e, "waist", [-6 * b, 0, 0])
    hk.add(e, "chest", [-10 * b, 3 * b, 0])
    hk.add(e, "neck", [10 * hit(t, 1.62, 0.05, 0.10) - 8 * hit(t, 1.70, 0.05, 0.12), 0, 0])
    hk.add(e, "head", [12 * hit(t, 1.63, 0.05, 0.10) - 10 * hit(t, 1.72, 0.05, 0.12), 0, 0])
    b = hit(t, 2.34, 0.10, 0.20)                                     # on her back her hips roll on past the middle, and come back
    hk.add(e, "hips", [0, 0, 13 * b])
    hk.add(e, "waist", [0, 0, 6 * b])
    w = env(t, 4.30, 4.46, 4.66, 4.84)                               # round its horns, not through them
    hk.add(e, "neck", [-8 * w, 22 * w, 0])
    hk.add(e, "head", [0, 6 * w, 8 * w])
    slow = env(t, 5.9, 6.3, 9.4, 9.9)                                # the tail's end thinks its own thoughts
    for i, m in ((3, 7), (4, 13)):
        hk.add(e, f"tail_{i + 1}", [0, m * slow * wave(t, 0.42, -0.10 * i), 0])
    look = env(t, 8.92, 9.12, 9.34, 9.50) - 0.6 * env(t, 9.44, 9.60, 9.74, 9.96)      # is anyone coming? and there?
    hk.add(e, "neck", [0, 16 * look, 0])
    hk.add(e, "head", [-4 * abs(look), 26 * look, 0])
    hk.add(e, "ear_right", [0, 20 * hit(t, 7.15, 0.05, 0.10) + 16 * hit(t, 8.98, 0.06, 0.12), 0])
    return e


# === the untangling: small turns, smooth in time, that take the two out of each other and out of the ground =================
SOFT = ("leg_fl_2", "leg_fr_2", "leg_fl_paw", "leg_fr_paw", "jaw", "nose", "tongue", "tongue_tip", "ear_left", "ear_right", "ear_l", "ear_r",
        *(f"{k}_{t}_{i}" for k in ("toe", "claw") for t in ("fl", "fr") for i in range(4)))
FIX_FILE = HERE.parent / "run-film" / "lioness_impala_fix.json"


def most(p, q):
    return 0.95 if p in SOFT or q in SOFT else 0.75


def most_ground(who, bone):
    return -0.85 if ("paw" if who == "a" else "hoof") in bone else -0.33


DOFS = [("a", "body", "p", 0.10), ("a", "neck", "r", 1.0), ("a", "head", "r", 1.0), ("a", "jaw", "r", 0.5), ("a", "ear_left", "r", 3.0), ("a", "ear_right", "r", 3.0),
        ("b", "waist", "p", 0.14), ("b", "neck_base", "r", 1.0), ("b", "neck_mid", "r", 1.0), ("b", "head", "r", 1.0), ("b", "ear_l", "r", 4.0), ("b", "ear_r", "r", 4.0),
        ("b", "hips", "r", 0.3), ("b", "tail_base", "r", 3.0), ("b", "tail_tip", "r", 3.0)]
LEGS = [("a", b, "r", e) for t in L.seg for b, e in zip(L.seg[t], (1.0, 1.0, 0.7, 0.7))] + [("b", b, "r", e) for t in I.seg for b, e in zip(I.seg[t], (1.0, 1.2, 1.2, 1.0))]


TAIL_ROUND = hk.track({1.60: 0.0, 1.78: 12.0, 1.96: 78.0, 2.16: 132.0, 2.40: 160.0})


# The clock of the fall. A pose reached at its moment is reached softly, and a weight does not land softly: so the two of them
# tip over slowly, drop faster and faster, are fastest as they strike, and the moment after is heavy and slow. One clock for
# both, so what joins them stays joined. (film time: story time; outside it the two are the same)
CLOCK = ((1.66, 1.66), (1.83, 1.80), (2.02, 2.00), (2.11, 2.14), (2.19, 2.30), (2.27, 2.45), (2.56, 2.68), (3.0, 3.0),
         (4.55, 4.55), (4.74, 4.68), (4.92, 4.88), (5.02, 5.04), (5.32, 5.32))                      # and the second time it goes down


def story(t):
    if not CLOCK[0][0] - 0.02 < t < CLOCK[-1][0] + 0.02:
        return t

    def at(v):
        for (a, p), (b, q) in zip(CLOCK, CLOCK[1:]):
            if a <= v <= b:
                return p + (q - p) * (v - a) / (b - a)
        return v
    return sum(at(t + d) for d in (-0.018, -0.009, 0.0, 0.009, 0.018)) / 5.0


def slide(t):
    """What they land with carries them on over the grass: behind where the poses have them as they strike, there when it has run out."""
    return -7.0 * hk.ss(1.95, 2.30, t) if t < 2.30 else -7.0 * hk.clamp(1.0 - (t - 2.30) / 0.42) ** 2


def jump(t, who):
    """What strikes the ground hard comes off it again, once."""
    if who == "b":
        return 1.6 * hop(t, 2.47, 0.13) + 1.3 * hop(t, 5.05, 0.12) + sum(2.2 * a * hop(t, t0 + 0.02, 0.16) for t0, a in BURSTS)
    return 1.0 * hop(t, 2.40, 0.12) - sum(0.9 * a * hit(t, t0 + 0.16, 0.10, 0.4) for t0, a in BURSTS)       # and she leans her weight on it


def hop(t, t0, d):
    u = (t - t0) / d
    return 4.0 * u * (1.0 - u) if 0.0 < u < 1.0 else 0.0


def away(pl, ds, size):
    """ds along the line, as a move of a body whose root stands at pl"""
    a, b = S.way((ds, 0.0, 0.0)), math.radians(pl[2])
    c, n = math.cos(b), math.sin(b)
    v = [a[0] * c - a[2] * n, 0.0, a[0] * n + a[2] * c]
    return [x / size for x in v]


MOUTH = [0.0, 20.2, -29.6]                                          # between her teeth


def bite(p, pl, q, ipl, w):
    """Her jaws across the throat: she comes at it from in front of the neck, one jaw over it and one under, and wherever the
    neck goes her head goes. w: how much of it."""
    if w <= 0.0:
        return
    at = I.point(q, ipl, "neck_mid", [0.0, 21.4, -8.0])
    m = I.turned(q, ipl, "neck_mid")
    throat, along = [-row[2] for row in m], [row[1] for row in m]    # the way its throat faces, and up its neck
    fwd = [-c for c in throat]
    fwd[1] = min(fwd[1], -0.15)
    up = hk.cross(along, fwd)
    up = up if up[1] > 0 else [-c for c in up]
    r_ = hk.copy_pose(p)
    dofs = [("neck", "rotation", 0, 1.0, 70.0), ("neck", "rotation", 1, 1.0, 60.0), ("neck", "rotation", 2, 0.3, 30.0), ("chest", "rotation", 0, 0.3, 16.0), ("chest", "rotation", 1, 0.3, 16.0)]
    for _ in range(4):
        L.turn_to(r_, pl, "head", S_frame(fwd, up))
        L.reach(r_, pl, "head", MOUTH, at, dofs, rounds=6)
    L.turn_to(r_, pl, "head", S_frame(fwd, up))
    for b in ("chest", "neck", "head"):
        a, c = p.get(b, {}).get("rotation", [0.0] * 3), r_[b]["rotation"]
        p.setdefault(b, {})["rotation"] = list(rot(hk.qmat(hk.slerp(hk.quat(euler(a)), hk.quat(euler(c)), w))))


def S_frame(fwd, up):
    """a turn on the stage that points a head's nose along fwd with its crown toward up"""
    b = [-c for c in hk.unit(fwd)]
    x = hk.unit(hk.cross(up, b))
    y = hk.cross(b, x)
    return [[x[i], y[i], b[i]] for i in range(3)]


def shoulder(p, pl, q, ipl, w):
    """Her arm at full stretch: the shoulder blade slides on after the paw, as a cat's does, so the paw stays on the nape."""
    if w <= 0.0:
        return
    a, b = L.point(p, pl, "leg_fl_1"), I.point(q, ipl, "neck_mid", NAPE)
    d = math.dist(a, b)
    k = w * hk.clamp(d - 13.0, 0.0, 3.0) / d
    L.reach(p, pl, "leg_fl_1", None, [x + k * (y - x) for x, y in zip(a, b)], [("leg_fl_1", "position", i, 1.0, 4.0) for i in range(3)], rounds=4)


class Film:
    """Both animals at any moment."""

    def __init__(self, fix=None):
        kl, ki = keys()
        self.sl, self.si = hk.Score(L, kl, PATH_L, LAG_L), hk.Score(I, ki, PATH_I, LAG_I)
        self.fl, self.fi = hk.Feet(L, FEET_L), hk.Feet(I, FEET_I)
        self.notes = []
        self.set_fix(fix)

    def set_fix(self, fix):
        """fix: {tick: {(who, bone, kind): [x, y, z]}}"""
        self.fix = {}
        if fix:
            for k in {k for f in fix.values() for k in f}:
                self.fix[k] = hk.track({n / 20.0: f.get(k, [0.0] * 3) for n, f in fix.items()})

    def at(self, t, more=None):
        c = {k: tr(t) for k, tr in self.fix.items()}
        for k, v in (more or {}).items():
            c[k] = [a + b for a, b in zip(c.get(k, [0.0] * 3), v)]
        out, film, t = {}, t, story(t)
        for who, act, sc, ft, ex, tb in (("b", I, self.si, self.fi, extra_i, "waist"), ("a", L, self.sl, self.fl, extra_l, "body")):
            pl = tuple(hk.stage_line(lambda v, sc=sc: sc.path(story(v)), film))
            p = sc.pose(t, pl, ex(t))
            hk.add(p, tb, position=away(pl, slide(t if who == "b" else t - 0.05), act.size))
            hk.add(p, tb, position=[0.0, jump(t, who) / act.size, 0.0])
            if (who, tb, "p") in c:
                hk.add(p, tb, position=c[(who, tb, "p")])
            trunk = [(b, v) for (w, b, k), v in c.items() if w == who and k == "r" and not b.startswith("leg_")]
            for b, v in trunk:
                if b == "hips":
                    hk.add(p, b, rotation=v)
            if who == "a":
                bite(p, pl, *out["b"], env(t, 4.98, 5.26, 8.50, 8.78))
            if who == "a":
                shoulder(p, pl, *out["b"], env(t, 2.10, 2.30, 4.40, 4.60))
            ft.put(t, p, pl, other=(I, *out["b"]) if who == "a" else None, notes=self.notes)
            for b, v in trunk:
                if b != "hips":
                    hk.add(p, b, rotation=v)
            for (w, b, k), v in c.items():
                if w == who and b.startswith("leg_") and k == "r":
                    f = 1.0 - ft.down(t, b[4:6])
                    if f > 0:
                        hk.add(p, b, rotation=[f * x for x in v])
            if who == "a":
                sweep = env(t, 1.60, 1.76, 2.14, 2.40)                  # she sits down on it, so it goes out sideways from under her
                if sweep:
                    for i in range(5):
                        h = math.radians(TAIL_ROUND(t - 0.03 * i))
                        e_ = math.radians((-34, -10, 0, 4, 8)[i])
                        L.aim(p, pl, f"tail_{i + 1}", [0.0, 0.0, 1.0], S.way((math.cos(h) * math.cos(e_), math.sin(e_), math.sin(h) * math.cos(e_))), sweep)
                L.rope(p, pl)
            out[who] = (p, pl)
        return out["a"], out["b"]


_FILM = None


def _frames(job):
    """(in a worker) the boxes of both at these times"""
    global _FILM
    fix, ts = job
    if _FILM is None:
        _FILM = Film()
    _FILM.set_fix(fix)
    out = []
    for t in ts:
        a, b = _FILM.at(t)
        out.append((t, L.boxes(*a), I.boxes(*b)))
    return out


def _ease_job(job):
    global _FILM
    k, x, rounds = job
    if _FILM is None:
        _FILM = Film()
    _FILM.fix = {}
    x = {a: list(v) for a, v in x.items()}
    left = 0.0
    for r in range(rounds + 1):
        a, b = _FILM.at(k / 20.0, x)
        hits = hk.touches(L.boxes(*a), I.boxes(*b), most, most_ground)
        left = max([h[5] for h in hits] or [0.0])
        if not hits or r == rounds:
            break
        t = story(k / 20.0)
        dofs = DOFS + [d for d in LEGS if (_FILM.fl if d[0] == "a" else _FILM.fi).down(t, d[1][4:6]) < 0.5]
        for key, v in hk.ease_apart({"a": L, "b": I}, {"a": a, "b": b}, hits, dofs).items():
            w = x.setdefault(key, [0.0] * 3)
            x[key] = [p + q for p, q in zip(w, v)]
    return k, x, left


def untangle(rounds=5, workers=16, start=None):
    from multiprocessing import Pool
    n = round(LEN * 20)
    x = {k: dict((start or {}).get(k, {})) for k in range(n + 1)}
    with Pool(workers) as pool:
        for r in range(rounds):
            left = {}
            for k, v, lf in pool.imap_unordered(_ease_job, [(k, x[k], 3) for k in range(n + 1)], chunksize=2):
                x[k], left[k] = v, lf
            print(f"  round {r + 1}: still too deep in {sum(v > 0.05 for v in left.values())} of {n + 1} ticks, worst {max(left.values()):.2f} px over the aim")
            ker = (0.06, 0.24, 0.40, 0.24, 0.06) if r < rounds - 1 else (0.0, 0.15, 0.70, 0.15, 0.0)
            names = {q for v in x.values() for q in v}
            y = {}
            for k in range(n + 1):
                y[k] = {q: [sum(w * x[min(n, max(0, k + j - 2))].get(q, [0.0] * 3)[c] for j, w in enumerate(ker)) for c in range(3)] for q in names}
            for k in (0, n):
                y[k] = {q: [0.0] * 3 for q in names}
            x = y
    FIX_FILE.parent.mkdir(exist_ok=True)
    FIX_FILE.write_text(json.dumps({k: {"|".join(q): v for q, v in f.items()} for k, f in x.items()}))
    return x


def load_fix():
    if not FIX_FILE.exists():
        return None
    return {int(k): {tuple(q.split("|")): v for q, v in f.items()} for k, f in json.loads(FIX_FILE.read_text()).items()}


def frames(ts, fix=None, workers=14):
    from multiprocessing import Pool
    parts = [ts[i::workers] for i in range(workers) if ts[i::workers]]
    if len(ts) < 4:
        return _frames((fix, ts))
    with Pool(len(parts)) as pool:
        return sorted((f for p in pool.map(_frames, [(fix, p) for p in parts]) for f in p), key=lambda f: f[0])


def _deep_job(job):
    return [hk._depth_job(f) for f in _frames(job)]


def deep(fix=None, step=0.05, workers=16):
    from multiprocessing import Pool
    ts = [round(k * step, 4) for k in range(round(LEN / step) + 1)]
    with Pool(workers) as pool:
        return {k: (d, lo) for part in pool.map(_deep_job, [(fix, ts[i::workers]) for i in range(workers)]) for k, d, lo in part}


MID = S(56, 0, 0)                                                    # the stage's middle: between where it begins and where it ends
SPEC = {
    "about": "A lioness takes an impala out of the air: it leaps the wrong way, she stands up under it and is thrown over backward with it, holds it by "
             "one paw over the nape as it gets up, climbs up her own arm and holds the throat till it is still. Made by tools/lioness_impala_duet.py.",
    "partner": "impala", "clip_a": "duet_impala_a", "clip_b": "duet_lioness_b", "size_a": SIZE, "size_b": 1.0, "arena_radius": 90.0, "ground": "bodies",
    "water_ok": False, "entry_clip_a": "ambush_freeze", "entry_clip_b": "idle", "exit_clip_a": "pant", "exit_clip_b": "dead_limp",
    "soft_bones": ["leg_fl_2", "leg_fr_2", "jaw", "nose", "ear_left", "ear_right", "ear_l", "ear_r"],
    "beats": [{"t": 1.27, "name": "she springs", "kind": "event"}, {"t": 1.44, "name": "it leaves the ground", "kind": "event"},
              {"t": 1.68, "name": "caught in the air", "kind": "contact", "bone_a": "leg_fl_paw", "bone_b": "chest", "max_gap": 2.5},
              {"t": 2.09, "name": "her back on the ground, dust", "kind": "event"}, {"t": 2.19, "name": "it lands on its neck, dust", "kind": "event"},
              {"t": 2.28, "name": "its rump lands, dust", "kind": "event"},
              {"t": 3.76, "name": "one paw over the nape", "kind": "contact", "bone_a": "leg_fl_paw", "bone_b": "neck_mid", "max_gap": 2.5},
              {"t": 5.02, "name": "down again, dust", "kind": "event"},
              {"t": 5.4, "name": "the throat", "kind": "contact", "bone_a": "jaw", "bone_b": "neck_mid", "max_gap": 2.5},
              {"t": 8.1, "name": "still", "kind": "event"}, {"t": 8.5, "name": "she lets go", "kind": "event"}]}


def _bake_job(job):
    global _FILM
    fix, ts = job
    if _FILM is None:
        _FILM = Film()
    _FILM.set_fix(fix)
    return [(t, *_FILM.at(t)) for t in ts]


def bake(fix, rate=40, workers=14):
    from multiprocessing import Pool
    ts = [k / rate for k in range(round(LEN * rate) + 1)]
    with Pool(workers) as pool:
        got = sorted((f for p in pool.map(_bake_job, [(fix, ts[i::workers]) for i in range(workers)]) for f in p), key=lambda f: f[0])
    clips = []
    for i, sc in ((1, Film().sl), (2, _film_i())):
        fr = [f[i][0] for f in got]
        for p in fr:
            p["root"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
        clips.append(hk.thin(hk.bake(LEN, fr, lambda t, sc=sc: [sc.path(story(t))[0] - MID[0], sc.path(story(t))[1] - MID[2], sc.path(story(t))[2]], rate)))
    hk.still_clip(I, "dead_limp", got[-1][2][0])
    hk.write_duet(L, I, "lioness_impala_catch", *clips, SPEC, "The lioness's hunts, both animals in one stage (docs/plans/lioness-hunts.md).")


def _film_i():
    return Film().si


if __name__ == "__main__":
    a = sys.argv[1:]
    fix = None if "raw" in a else load_fix()
    if a and a[0] == "sheet":
        num = [float(v) for v in a[1:] if v.replace(".", "").isdigit()]
        views = [v for v in a if v in hk.lab.VIEWS] or ["side", "three"]
        zoom = [float(v[5:]) for v in a if v.startswith("zoom=")]
        n = int(num[2])
        ts = [round(num[0] + (num[1] - num[0]) * k / max(1, n - 1), 4) for k in range(n)]
        cols = next((int(v[5:]) for v in a if v.startswith("cols=")), 6)
        cell = next((tuple(map(int, v[5:].split("x"))) for v in a if v.startswith("cell=")), (320, 240))
        out = next((v[4:] for v in a if v.startswith("out=")), "duet_sheet.png")
        hk.sheet([(f"{t:.2f}", pa + pb) for t, pa, pb in frames(ts, fix)], out, views=views, cols=cols, cell=cell, black="black" in a, zoom=zoom[0] if zoom else 46)
    elif a and a[0] == "deep":
        pairs, ground, worst = {}, {}, {}
        for k, (d, low) in deep(fix).items():
            for x, v in d.items():
                if v > (1.2 if x[0] in SOFT or x[1] in SOFT else 1.0):
                    p = pairs.setdefault(x, [0, 0.0, k])
                    p[0] += 1
                    if v > p[1]:
                        p[1:] = [round(v, 1), k]
            for (v, b), who in zip(low, "ab"):
                if v < (-1.0 if ("paw" if who == "a" else "hoof") in b else -0.48):
                    g = ground.setdefault((who, b), [0, 0.0, k])
                    g[0] += 1
                    if v < g[1]:
                        g[1:] = [round(v, 1), k]
        print("in each other (ticks, worst px, when):", sorted(pairs.items(), key=lambda i: -i[1][1])[:14], len(pairs))
        print("in the ground:", ground)
    elif a and a[0] == "ease":
        untangle(int(a[1]) if len(a) > 1 and a[1].isdigit() else 4, start=None if "fresh" in a else load_fix())
    elif a and a[0] == "keys":                                       # the key poses alone, hers at each time with its own nearest: keys 0 6
        kl, ki = keys()
        ts = sorted(kl)[int(a[1]):int(a[2])]
        out = next((v[4:] for v in a if v.startswith("out=")), "duet_keys.png")
        views = [v for v in a if v in hk.lab.VIEWS] or ["side", "three"]
        for t in ts:
            print(t, {tag: [round(kl[t][0].get(b, {}).get("rotation", [0] * 3)[0]) for b in L.seg[tag]] for tag in L.seg})
        hk.sheet([(f"{t:.2f}", [(L, *kl[t]), (I, *ki[min(ki, key=lambda u: abs(u - t))])]) for t in ts], out, views=views, cols=len(ts), cell=(320, 240), zoom=46)
    elif a and a[0] == "bake":
        bake(fix)
    elif a and a[0] == "reach":
        film = Film(fix)
        for k in range(round(LEN * 20) + 1):
            film.at(k / 20.0)
        by = {}
        for t, tag, m in film.notes:
            by.setdefault(tag, []).append((t, m))
        for tag, v in by.items():
            print(tag, [x for x in v if x[1] > 1.0])
