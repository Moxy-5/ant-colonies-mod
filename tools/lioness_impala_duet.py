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
import math
import sys
from functools import lru_cache
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import hunt_kit as hk  # noqa: E402

LEN = 9.4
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


def foot(act, p, place, tag, s, n, up=0.0, toe=0.0, yaw=0.0, **kw):
    return act.leg(p, place, tag, S(s, act.home[tag][1] * act.size + up, n), level=1.0, toe=toe, yaw=yaw, **kw)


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
    foot(I, q, pl, "hl", -3.5, 2.2, toe=-40, upper=24, up=-0.7)
    foot(I, q, pl, "hr", -7, -2.6, toe=-52, upper=30, up=0.6)
    fk_i(q, pl, fl=(-34, -62, 112, 30), fr=(-4, -58, 80, 34))
    return q, pl


def i_catch():
    """An arrow on nothing: it hangs on her arms, the hind legs still flying."""
    pl = S.place(0, 0, 0)
    q = base_i()
    body(I, q, pl, deg(-20, 1), (0, 1, 0.1))
    rots(q, chest=(-6, 0, 0), hips=(10, 0, 0), neck_base=(-4, -10, 4), neck_mid=(-10, -10, 4), head=(10, -12, 0), tail_base=(60, 0, 0), tail_tip=(10, 0, 0))
    face_i(q, jaw=14)
    lp, lpl = l_catch()
    I.put(q, pl, "chest", [0, 15.5, -8], S.at(L.point(lp, lpl, "chest", [0, 11.0, -18]), -1.0, 2.5, -2.5))
    fk_i(q, pl, fl=(-36, -46, 95, 30), fr=(20, -40, 60, 30), hl=(62, 26, -8, 30), hr=(38, 30, 6, 26))
    return q, pl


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
    I.put(q, pl, "chest", None, S(97, 8, -4))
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
    I.put(q, pl, "chest", None, S(99, 8, -3))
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
    foot(I, q, pl, "fl", 91, -4, up=-1.2, toe=-60)
    foot(I, q, pl, "fr", 94, 3, up=-1.0, toe=-60)
    foot(I, q, pl, "hl", 101, -5.5, up=-0.6)
    foot(I, q, pl, "hr", 104, 4.5, up=-0.4)
    return q, pl


def i_rump():
    """Up behind first, as its kind gets up: the knees are still on the ground and her arm is on its neck."""
    pl = S.place(94, -1, 186)
    q = base_i()
    body(I, q, pl, (-0.93, -0.40, 0.0), (-0.4, 0.93, -0.10))
    rots(q, chest=(4, 0, 0), hips=(-14, 0, 0), tail_base=(50, 0, 0), tail_tip=(14, 0, 0), neck_base=(34, 0, 0), neck_mid=(12, -6, 0), head=(-40, -10, 0))
    face_i(q, jaw=16)
    I.put(q, pl, "hips", [0, 16, 6], S(106, 16.0, -1))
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
    rots(q, waist=(-12 - neck, 0, 0), chest=(-4, 0, 0), hips=(-12, 0, 0), neck_base=(48 + neck, 0, 0), neck_mid=(18, -6, 0), head=(-48, -14, 0),
         tail_base=(60, 0, 0), tail_tip=(20, 0, 0))
    face_i(q, jaw=16)
    q["waist"]["position"] = [0, -2.2, 6.0]
    foot(I, q, pl, "fl", 91, 4)
    foot(I, q, pl, "fr", 91.5, -3, toe=10)
    foot(I, q, pl, "hl", 104.5, 5)
    foot(I, q, pl, "hr", 107.5, -5)
    return q, pl


def i_buckle():
    """Her weight is on its neck: the near knee has gone, the far leg is still straight."""
    pl = S.place(97, 0, 188)
    q = base_i()
    body(I, q, pl, (-0.90, -0.40, -0.12), (-0.38, 0.86, -0.36))
    rots(q, chest=(4, 0, 0), hips=(-10, 0, 0), tail_base=(60, 0, 0), tail_tip=(20, 0, 0), neck_base=(56, -8, 0), neck_mid=(10, -14, 0), head=(-24, -10, 0))
    face_i(q, jaw=18, lid=0.2)
    I.put(q, pl, "hips", [0, 16, 6], S(107, 14.6, -1.0))
    foot(I, q, pl, "hl", 104.5, 5)
    foot(I, q, pl, "hr", 107.5, -5)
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


def i_held(hl=None, hr=None, fl=None, fr=None, lift=0.0, lid=0.0, jaw=16.0):
    """THE HOLD: on its side, the neck bent back over to her, her jaws on the throat. lift: how far it still raises its neck."""
    q, pl = lying()
    rots(q, chest=(8, -10, 0), hips=(-22, 10, 0), tail_base=(50, 0, -14), tongue=(0, 0, 0))
    face_i(q, jaw=jaw, lid=lid)
    body(I, q, pl, (-0.90, -0.22, -0.37), (0.40, 0.05, -0.92))
    I.drop(q, pl)
    neck_i(q, pl, ((-0.75, 0.10 + lift, -0.65), (-0.65, -0.2, 0.7)), ((-0.8, 0.2 + lift, -0.55), (-0.55, -0.1, 0.8)), ((-0.3, 0.75, -0.6), (-0.9, -0.3, 0.1)))
    fk_i(q, pl, fl=fl or ((50, 0, -8), -14, 42, 18), fr=fr or ((44, 0, 14), -40, 40, 30), hr=hr or ((64, 0, 36), 4, 6, 30), hl=hl or ((30, 0, 0), 10, 6, 30))
    return q, pl


def i_dead():
    return lying()


# === the lioness's key poses ============================================================================================
S0 = 84.0                       # where she lies when it begins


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
    L.put(p, pl, "hips", None, S(76, 12.6, 5))
    foot(L, p, pl, "bl", 92, 0, toe=-55, up=1.4)
    foot(L, p, pl, "br", 95, 9.5, toe=-40, up=1.0)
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
    L.put(p, pl, "hips", None, S(47.5, 9.6, 6))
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
    L.leg(p, pl, "bl", S(36, 9, -8))
    L.leg(p, pl, "br", S(38, 18, 8))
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
    L.put(p, pl, "hips", None, S(62, 8, 4))
    L.drop(p, pl, only=("chest", "waist", "hips", "neck", "head"))
    tail(p, (34, 8, 0), (12, 14, 0), (-6, 14, 0), (-14, 12, 0), (-20, 10, 0))
    L.leg(p, pl, "bl", S(52, 37, -5))
    L.leg(p, pl, "br", S(42, 28, 9))
    return p, pl


def l_slid():
    """It has dragged her on a little; her legs come down out of the air."""
    pl = S.place(60, 0, 120)
    p = base_l()
    body(L, p, pl, (0.97, -0.10, 0), (0.05, -0.80, -0.62))
    rots(p, chest=(8, 0, 0), waist=(4, 0, 2), hips=(6, 0, 4), neck=(38, 6, -8), head=(18, 14, 6))
    face_l(p, 18, 1)
    L.put(p, pl, "hips", None, S(64, 8, 3))
    L.drop(p, pl, only=("chest", "waist", "hips", "neck", "head"))
    tail(p, (20, 8, 0), (0, 14, 0), (-6, 14, 0), (-10, 12, 0), (-10, 10, 0))
    L.leg(p, pl, "bl", S(58, 26, 4))
    L.leg(p, pl, "br", S(52, 18, 12))
    return p, pl


def l_side():
    """Rolling over toward it on her right side, the hind legs drawn up to find the ground."""
    pl = S.place(64, 0, 30)
    p = base_l()
    body(L, p, pl, (0.98, 0.02, 0.05), (0, -0.25, -0.97))
    rots(p, chest=(-2, -6, 8), waist=(10, 0, 0), hips=(12, 4, 10), neck=(24, -4, 6), head=(0, 4, 26))
    face_l(p, 22, 1)
    L.put(p, pl, "body", None, S(71, 7, -3))
    L.drop(p, pl, only=("chest", "waist", "hips", "neck", "head"))
    tail(p, (0, 0, 0), (4, 10, 0), (6, 16, 0), (4, 24, 0), (4, 24, 0))
    L.leg(p, pl, "bl", S(60, 17, 11))
    L.leg(p, pl, "br", S(66, 4.5, 14))
    return p, pl


def l_rope(back=0.0):
    """THE ROPE: it is up, she is down, and one paw over its nape is all she has."""
    pl = S.place(44 + back, -2, 0)
    p = base_l()
    rots(p, body=(-8, 0, -84), chest=(-10, -8, 10), waist=(4, 0, 0), hips=(-4, 4, 20), neck=(36, -8, 14), head=(-10, 0, 36))
    face_l(p, 26, 1)
    L.put(p, pl, "body", None, S(71.8 + back, 6.7, 0))
    q, ipl = i_rope()
    foot(L, p, pl, "fr", 84.5 + back, -12)
    L.leg(p, pl, "bl", S(54 + back, 19.5, 11))
    foot(L, p, pl, "br", 69 + back, 13)
    tail(p, (-14, 0, 0), (6, 10, 0), (10, 20, 0), (5, 30, 0), (5, 30, 0))
    return p, pl


def l_climb():
    """She has got her belly under her and her hind feet on the ground, and pulls herself up her own arm."""
    pl = S.place(60, 1, 2)
    p = base_l()
    body(L, p, pl, (0.97, 0.10, 0.02), (-0.1, 1, -0.30))
    rots(p, chest=(-4, -4, 6), waist=(-4, 0, 0), hips=(-10, 0, 6), neck=(-6, 4, 0), head=(4, 4, 18))
    face_l(p, 26, 1)
    L.put(p, pl, "body", None, S(74, 11.6, 0))
    foot(L, p, pl, "bl", 57, 8)
    foot(L, p, pl, "br", 64, -8)
    foot(L, p, pl, "fr", 82, -8)
    tail(p, (30, 0, 0), (10, 10, 0), (0, 16, 0), (-6, 20, 0), (-6, 20, 0))
    return p, pl


def l_press():
    """On her feet: chest over its neck, all her weight going forward and down."""
    pl = S.place(64, 3, -4)
    p = base_l()
    rots(p, body=(-2, 0, 5), chest=(6, 0, 0), waist=(-6, -2, 0), hips=(-12, -2, 0), neck=(12, 0, 0), head=(16, -6, 10))
    face_l(p, 26, 1)
    L.put(p, pl, "chest", None, S(74, 18.0, 0.8))
    foot(L, p, pl, "bl", 49, 9)
    foot(L, p, pl, "br", 59, -9)
    foot(L, p, pl, "fl", 80, 9)
    tail(p, (50, 4, 0), (20, 8, 0), (6, 12, 0), (-10, 14, 0), (-20, 12, 0))
    return p, pl


def l_hold(low=0.0):
    """THE HOLD: hind feet braced wide, rump high, an arm on its shoulder, jaws on the throat."""
    pl = S.place(66, 4, -6)
    p = base_l()
    rots(p, body=(12, 0, 4), chest=(10, 0, 0), waist=(-4, -4, 0), hips=(-6, -4, 0), neck=(34, 0, 0), head=(-4, -8, 6))
    face_l(p, 22, 0.9, 0.3)
    L.put(p, pl, "chest", None, S(72, 14.2 - low, 0.5))
    foot(L, p, pl, "bl", 49, 9)
    foot(L, p, pl, "br", 59, -9)
    foot(L, p, pl, "fl", 78, 9)
    tail(p, (46, 6, 0), (30, 10, 0), (20, 14, 0), (0, 14, 0), (-20, 10, 0))
    return p, pl


def l_lain():
    """The hips have come down after the chest; the jaws have not moved."""
    pl = S.place(62, 4, -3)
    p = base_l("rest")
    p.pop("root", None)
    rots(p, body=(-6, 0, 0), chest=(4, -4, 0), waist=(2, 2, 0), hips=(4, 6, 8), neck=(30, -6, 0), head=(2, -10, 10))
    face_l(p, 21, 0.5, 0.6)
    L.put(p, pl, "hips", None, S(56, 8.6, 4))
    L.drop(p, pl)
    foot(L, p, pl, "bl", 62, 14)
    foot(L, p, pl, "br", 65, -3)
    foot(L, p, pl, "fl", 86, 10)
    tail(p, (20, 14, 0), (0, 20, 0), (-10, 24, 0), (-10, 26, 0), (0, 26, 0))
    return p, pl


def l_end():
    """She lies up at its neck, the head high, breathing."""
    pl = S.place(62, 4, 0)
    p = hk.copy_pose(LC["pant"])
    p.pop("root", None)
    return p, pl


KEYS_I = {}
KEYS_L = {}


def keys():
    if KEYS_I:
        return KEYS_L, KEYS_I
    KEYS_I.update({
        0.0: i_idle(0.0), 0.56: i_idle(0.56), 0.80: i_wrong(), 1.14: i_wrong(1.0), 1.30: i_load(), 1.44: i_spring(), 1.68: i_catch(),
        1.98: i_over(), 2.26: i_slam(), 2.46: i_flat(), 3.06: i_brisket(), 3.42: i_rump(), 3.76: i_rope(), 3.98: i_rope(2.0, 6.0),
        4.42: i_buckle(), 4.78: i_held(), 5.10: i_held(), 7.30: i_held(lid=0.4), 7.75: i_dead(), 9.4: i_dead()})
    KEYS_L.update({
        0.0: l_start(), 0.45: l_start(), 1.12: l_coil(), 1.27: l_launch(), 1.44: l_spring(), 1.68: l_catch(), 1.98: l_over(), 2.26: l_slam(),
        2.52: l_slid(), 3.10: l_side(), 3.76: l_rope(), 3.98: l_rope(2.0), 4.30: l_climb(), 4.66: l_press(), 5.06: l_hold(), 6.70: l_hold(0.4),
        7.50: l_lain(), 8.15: l_lain(), 8.75: l_end(), 9.4: l_end()})
    return KEYS_L, KEYS_I


PATH_L = {0.0: (*S.place(S0, 4, 180)[:2], S.yaw + 180), 1.12: S.place(S0, 4, 180), 1.44: S.place(50, 4, 182), 1.68: S.place(46, 2, 184),
          2.26: S.place(58, 0, 180), 2.55: S.place(62, 0, 140), 3.10: S.place(62, 0, 30), 3.45: S.place(56, 0, 0), 4.30: S.place(58, 1, 0),
          5.06: S.place(66, 4, -6), 6.70: S.place(66, 4, -6), 7.50: S.place(62, 4, -2), 8.75: S.place(62, 4, 0), 9.4: S.place(62, 4, 0)}
_end = lying()[1]
PATH_I = {0.0: (0.0, 0.0, 0.0), 1.14: (0.0, 0.0, 0.0), 1.44: S.place(2, 0, 4), 1.68: S.place(24, 0, 0), 1.98: S.place(64, 0, 0), 2.26: S.place(88, 0, 40),
          2.60: S.place(94, 0, 130), 3.06: S.place(96, 0, 184), 3.76: S.place(96, 0, 186), 4.42: S.place(97, 0, 188), 4.90: _end, 9.4: _end}

ST = lambda s, n, up=0.0: S(s, up, n)  # noqa: E731
sf = {t: _ds(S.place(S0, 4, 180), t, 0, 0) for t in L.seg}
FEET_L = {
    "bl": [(0.0, 0.62, "ground", ST(*sf["bl"])), (0.78, 1.24, "ground", ST(sf["bl"][0] - 3.5, sf["bl"][1]), {"lift": 1.2, "toe": 0}),
           (1.25, 1.29, "ground", ST(92, 0, 1.4), {"toe": -55}), (1.43, 1.84, "ground", ST(45, -5), {"lift": 3.0}), (1.93, 3.9, "free"),
           (4.16, 4.44, "ground", ST(57, 8), {"lift": 3}), (4.62, 6.9, "ground", ST(49, 9), {"lift": 2.5}), (7.3, 9.4, "ground", ST(62, 14), {"lift": 1.5})],
    "br": [(0.0, 0.84, "ground", ST(*sf["br"])), (1.0, 1.24, "ground", ST(sf["br"][0] - 1.0, sf["br"][1]), {"lift": 1.0}),
           (1.25, 1.27, "ground", ST(95, 9.5, 1.0), {"toe": -40}), (1.40, 1.88, "ground", ST(54, 8), {"lift": 3.0}), (1.96, 3.5, "free"),
           (3.70, 4.0, "ground", ST(69, 13), {"lift": 1}), (4.24, 6.8, "ground", ST(59, -9), {"lift": 3}), (7.2, 9.4, "ground", ST(65, -3), {"lift": 1.0})],
    "fl": [(0.0, 1.13, "ground", ST(*sf["fl"])), (1.22, 1.50, "free"), (1.64, 2.6, "hide", "chest", [-6, 17, -2]), (2.95, 4.5, "hide", "neck_mid", [-1.7, 23.0, -5.4]),
           (4.72, 7.0, "ground", ST(78, 9), {"lift": 3}), (7.4, 9.4, "ground", ST(86, 10), {"lift": 1.5})],
    "fr": [(0.0, 1.16, "ground", ST(*sf["fr"])), (1.24, 1.46, "free"), (1.60, 2.7, "hide", "chest", [4.6, 19.5, 1]), (3.2, 3.6, "ground", ST(84.5, -12), {"lift": 2}),
           (3.8, 4.2, "ground", ST(84.5, -10), {"lift": 1}), (4.40, 7.9, "hide", "chest", [-5.2, 17.5, -6]), (8.3, 9.4, "ground", ST(80, -4), {"lift": 3})],
}
i0 = {t: (I.home[t][0], I.home[t][2]) for t in I.seg}
FEET_I = {
    "fl": [(0.0, 1.16, "ground", [i0["fl"][0], 0.0, i0["fl"][1]]), (1.27, 3.55, "free"), (3.70, 4.26, "ground", ST(91, 4), {"lift": 1}), (4.40, 9.4, "free")],
    "fr": [(0.0, 0.62, "ground", [i0["fr"][0], 0.0, i0["fr"][1]]), (0.76, 3.50, "free"), (3.62, 4.42, "ground", ST(91.5, -3), {"lift": 1}), (4.55, 9.4, "free")],
    "hl": [(0.0, 1.17, "ground", [i0["hl"][0], 0.0, i0["hl"][1]]), (1.25, 1.42, "ground", ST(-8, 2.6), {"lift": 1}), (1.48, 2.95, "free"), (3.20, 3.52, "ground", ST(106, 5), {"lift": 2}),
           (3.64, 4.50, "ground", ST(104.5, 5), {"lift": 1}), (4.68, 9.4, "free")],
    "hr": [(0.0, 1.19, "ground", [i0["hr"][0], 0.0, i0["hr"][1]]), (1.27, 1.43, "ground", ST(-11, -3.4), {"lift": 1}), (1.49, 3.02, "free"), (3.28, 3.58, "ground", ST(110, -4), {"lift": 2}),
           (3.72, 4.44, "ground", ST(107.5, -5), {"lift": 1}), (4.62, 9.4, "free")],
}
LAG_L = {"waist": 0.02, "hips": 0.04, "tail_1": 0.05, "tail_2": 0.08, "tail_3": 0.11, "tail_4": 0.15, "tail_5": 0.19}
LAG_I = {"hips": 0.03, "neck_mid": 0.02, "head": 0.04, "tail": 0.05, "ear": 0.04}


class Film:
    """Both animals at any moment, worked out in order (what follows needs what came before)."""

    def __init__(self):
        kl, ki = keys()
        self.sl, self.si = hk.Score(L, kl, PATH_L, LAG_L), hk.Score(I, ki, PATH_I, LAG_I)
        self.fl, self.fi = hk.Feet(L, FEET_L), hk.Feet(I, FEET_I)
        self.notes = []

    def at(self, t):
        pl = tuple(hk.stage_line(self.sl.path, t))
        pi = tuple(hk.stage_line(self.si.path, t))
        q = self.si.pose(t, pi)
        self.fi.put(t, q, pi, notes=self.notes)
        p = self.sl.pose(t, pl)
        self.fl.put(t, p, pl, other=(I, q, pi), notes=self.notes)
        return (p, pl), (q, pi)


def rows(film, ts):
    out = []
    for t in ts:
        a, b = film.at(t)
        out.append((f"{t:.2f}", [(L, *a), (I, *b)]))
    return out


def deep(film, step=0.05, t0=0.0, t1=LEN):
    n = round((t1 - t0) / step)
    ts = [t0 + k * step for k in range(n + 1)]
    fr = []
    for t in ts:
        a, b = film.at(t)
        fr.append((round(t, 3), L.boxes(*a), I.boxes(*b)))
    return hk.depths(fr, 16)


if __name__ == "__main__":
    a = sys.argv[1:]
    film = Film()
    if a and a[0] == "sheet":
        num = [float(v) for v in a[1:] if v.replace(".", "").isdigit()]
        views = [v for v in a if v in hk.lab.VIEWS] or ["side", "three"]
        zoom = [float(v[5:]) for v in a if v.startswith("zoom=")]
        n = int(num[2])
        ts = [num[0] + (num[1] - num[0]) * k / max(1, n - 1) for k in range(n)]
        cols = next((int(v[5:]) for v in a if v.startswith("cols=")), 6)
        out = next((v[4:] for v in a if v.startswith("out=")), "duet_sheet.png")
        hk.sheet(rows(film, ts), out, views=views, cols=cols, cell=(320, 240), black="black" in a, zoom=zoom[0] if zoom else 46)
        print("short:", film.notes)
    elif a and a[0] == "deep":
        for k, (d, low) in deep(film).items():
            bad = {x: round(v, 1) for x, v in sorted(d.items(), key=lambda i: -i[1]) if v > 1.0}
            lo = [(round(v, 1), b) for v, b in low if v < -0.9]
            if bad or lo:
                print(k, "low", lo, "deep", dict(list(bad.items())[:7]))
