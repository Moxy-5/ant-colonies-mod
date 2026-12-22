"""The lioness and the warthog: a duet (2026-12-22, docs/plans/lioness-hunts.md; the way of working docs/plans/hunt-animations.md).

The story, joined from three rival versions. She thinks she is catching a pig by the rump. It does not stop: it tows her, sitting,
over the grass. Then it does what no other prey here does: it turns round, gets its snout in under her chest and lifts her off
her feet. She has to jump back, and there it stands on its own ground, tail up, between her and her supper. It could run. It
charges. She does not meet it: she stands up out of its way, lets it run by under her, and comes down on the right end of it.
Now she has learned: whoever is lower wins. She takes the scruff and SITS. It sits too, and will not lie down; it has one great
heave left and walks her round with it; then one foreleg slides away. Its tail is the flag of its will: up at the first fright,
up all through the fight, and the last thing to come down.

    python tools/lioness_warthog_duet.py keys                             the key poses alone
    python tools/lioness_warthog_duet.py sheet A B N [views] [black] ...  (hunt_kit.maker_main says what else)
    then: ease 3 / bake / python tools/duets.py write lioness
Stage: s along the way it first faces, n to that line's left (the side pictures look from there), y up.
"""
import math
import sys
from functools import lru_cache
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import hunt_kit as hk  # noqa: E402
from model_parts import mat_vec  # noqa: E402

LEN = 11.4
SIZE = 0.97
L, W = hk.Actor("lioness", SIZE), hk.Actor("warthog")
A, B = L, W
S = hk.Line(0.0)
MOUTH = [0.0, 20.0, -31.0]                                          # between her front teeth
SCRUFF = [0.4, 14.3, -4.4]                                          # the thick skin where neck and shoulders meet, under the mane
FAR = -15.0                                                          # how much further back along the line its charge carries the second half


# === small tools ========================================================================================================
def way(yaw, pitch=0.0):
    a, b = math.radians(yaw), math.radians(pitch)
    return (math.cos(a) * math.cos(b), math.sin(b), math.sin(a) * math.cos(b))


def upv(yaw, pitch=0.0, roll=0.0):
    """The way a back faces for that nose; roll + onto its left side."""
    u = way(yaw, pitch + 90.0)
    lf = (-math.sin(math.radians(yaw)), 0.0, math.cos(math.radians(yaw)))
    r = math.radians(roll)
    return tuple(math.cos(r) * a + math.sin(r) * b for a, b in zip(u, lf))


def rots(p, **kw):
    for b, r in kw.items():
        p.setdefault(b, {})["rotation"] = [float(v) for v in r]


def body(act, p, pl, yaw, pitch=0.0, roll=0.0):
    act.turn_to(p, pl, act.trunk_bone, S.matrix(way(yaw, pitch), upv(yaw, pitch, roll)))


def base(act, clip="idle", t=0.0):
    p = hk.clip_pose(act.anims, clip, t)
    p.pop("root", None)
    p[act.trunk_bone] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
    return p


def tail(p, *rows):
    for i, r in enumerate(rows):
        p[f"tail_{i + 1}"] = {"rotation": [float(v) for v in r]}


def flag(p, up, side=0.0):
    """Its tail: 1 a stiff aerial, 0 hanging."""
    rots(p, tail_1=(-15 + 65 * up, 0, side), tail_2=(-9 + 35 * up, 0, 0.3 * side), tail_3=(-9 + 45 * up, 0, 0.3 * side))


def mane(p, up):
    rots(p, mane_neck=(20 * up, 0, 0), mane_back=(14 * up, 0, 0))


def face_l(p, jaw=0.0, ears=0.0, squint=0.0, brow=0.0, eye=1.0):
    """ears 0 up, 1 pinned back; brow + angry, - startled; eye: how big the pupil is."""
    rots(p, jaw=(jaw, 0, 0), ear_left=(-32 * ears, -22 * ears, 20 * ears), ear_right=(-32 * ears, 22 * ears, -20 * ears),
         brow_left=(0, 0, -15 * brow), brow_right=(0, 0, 15 * brow))
    for s in ("left", "right"):
        p[f"lid_{s}"] = {"position": [0.0, -squint, 0.0]}
        p[f"brow_{s}"]["position"] = [0.0, -0.3 * brow, 0.0]
        p[f"pupil_{s}"] = {"scale": [eye, 0.5 + 0.5 * eye, 1.0]}


def face_w(p, ears=1.0, jaw=0.0, lid=0.0, brow=1.0, split=0.0):
    """ears 1 pinned back, 0 up; brow + fury, - fright; split: how much less the left ear lies back."""
    a, b = ears - split, ears
    rots(p, ear_l=(-32 * a, -14 * a, 12 * a), ear_r=(-32 * b, 14 * b, -12 * b), jaw=(jaw, 0, 0),
         brow_l=(8 * brow, 0, -9 * brow), brow_r=(8 * brow, 0, 9 * brow))
    for s in "lr":
        p[f"lid_{s}"] = {"position": [0.0, -lid, 0.0]}


BENT = {("L", "f"): (8, -14, 6), ("L", "b"): (-22, 34, -14, 0), ("W", "f"): (0, -14, 24, -10), ("W", "h"): (-14, 22, -10, 0)}
SAT = (-64, 78, -52, 0)                                               # a hind leg folded under a low rump


def limb(act, p, tag, *v):
    rots(p, **{b: r if isinstance(r, tuple) else (r, 0, 0) for b, r in zip(act.seg[tag], v)})


def foot(act, p, pl, tag, s, n, up=0.0, toe=0.0, yaw=0.0, bent=None, level=1.0):
    limb(act, p, tag, *(bent or BENT[("L" if act is L else "W", tag[0])]))
    return act.steer(p, pl, tag, S(s, act.home[tag][1] * act.size + up, n), level, toe, yaw, rounds=30)


def palm(p, pl, tag, other, bone, q, sole, bent=(-50, -20, 10)):
    """A paw laid pads down on the warthog's hide."""
    limb(L, p, tag, *bent)
    f, st = hk.Feet(L, {}), (0, 0, "hide", bone, q, {"sole": sole})
    for _ in range(3):
        L.steer(p, pl, tag, W.point(*other, bone, q), rounds=20)
        f.palm(p, pl, tag, st, (W, *other), 1.0)


def come(p, pl, w, bone, q, fwd, up, y):
    """Sets her hips (y high) where, with the neck as posed, her teeth meet the hide: she stands where the hold needs her."""
    at = S.of(W.point(*w, bone, q))
    L.turn_to(p, pl, "head", S.matrix(fwd, up))
    h = [at[0], at[2]]
    for _ in range(3):
        L.put(p, pl, "hips", None, S(h[0], y, h[1]))
        m = S.of(L.point(p, pl, "head", MOUTH))
        h = [h[0] + at[0] - m[0], h[1] + at[2] - m[2]]
    L.put(p, pl, "hips", None, S(h[0], y, h[1]))
    return h


def bite(p, pl, other, fwd, up, most=(60, 50, 30, 16)):
    """Her teeth in the scruff, her head pointing along fwd with its crown toward up (s, y, n)."""
    at = W.point(*other, "chest", SCRUFF)
    a, b, c, d = most
    dofs = [("neck", "rotation", 0, 1.0, a), ("neck", "rotation", 1, 1.0, b), ("neck", "rotation", 2, 0.3, c), ("chest", "rotation", 0, 0.3, d), ("chest", "rotation", 1, 0.3, d)]
    m = S.matrix(fwd, up)
    for _ in range(5):
        L.turn_to(p, pl, "head", m)
        L.reach(p, pl, "head", MOUTH, at, dofs, rounds=6)
    L.turn_to(p, pl, "head", m)


def stand(p, pl, tag, h, yaw, f, n, **kw):
    """A foot of hers f px before her hips and n to her left, as she faces."""
    a, b = way(yaw), way(yaw + 90)
    foot(L, p, pl, tag, h[0] + a[0] * f + b[0] * n, h[1] + a[2] * f + b[2] * n, **kw)


def moved(got, ds, dn=0.0, dy=0.0):
    """The same moment, ds further along the line (its place with it)."""
    p, pl = got
    d = S.way((ds, 0.0, dn))
    act = L if "body" in p else W
    p = hk.copy_pose(p)
    if dy:
        hk.add(p, act.trunk_bone, position=[0.0, dy / act.size, 0.0])
    return p, (pl[0] + d[0], pl[1] + d[2], pl[2])


# === the warthog's key poses =============================================================================================
def w_graze(t=0.0, up=0.0):
    p = hk.clip_pose(W.anims, "kneel_graze", t)
    hk.add(p, "neck", rotation=[up, 0, 0])
    return p, S.place(0, 0, 0)


def w_listen():
    """The chewing stops. One ear."""
    p, pl = w_graze(0.62)
    hk.add(p, "neck", rotation=[-9, 0, 0])
    hk.add(p, "head", rotation=[-4, 0, 0])
    rots(p, jaw=(0, 0, 0))
    hk.add(p, "ear_l", rotation=[-30, 30, 0])
    return p, pl


def w_fright():
    """The head is up before anything else knows; one knee is still in the dirt."""
    pl = S.place(0, 0, 0)
    p = base(W)
    body(W, p, pl, 0, -12)
    rots(p, chest=(-4, 4, 0), hips=(-14, 0, 0), neck=(-24, 22, 0), head=(-8, 26, -6))
    W.put(p, pl, "hips", None, S(-3, 9.3, 0))
    foot(W, p, pl, "hl", -8.5, 2.6)
    foot(W, p, pl, "hr", -4.0, -2.6)
    foot(W, p, pl, "fl", 8.5, 3.2)
    limb(W, p, "fr", -20, 10, 118, 28)
    flag(p, 1.0)
    mane(p, 0.7)
    face_w(p, 0.1, 10, 0, -1.0, -0.4)
    return p, pl


def w_caught():
    """All of it wants forward, and its rump goes down under her paw."""
    pl = S.place(4, 0, 0)
    p = base(W)
    body(W, p, pl, 0, 18)
    rots(p, chest=(-4, 0, 0), hips=(8, 0, 0), neck=(-4, -6, 0), head=(-12, -8, 0))
    W.put(p, pl, "hips", None, S(1, 7.4, 0))
    foot(W, p, pl, "hl", 4, 2.8)
    foot(W, p, pl, "hr", -2, -2.8, toe=-14, up=0.3)
    foot(W, p, pl, "fl", 11, 2.8)
    limb(W, p, "fr", -56, -10, 60, 20)
    flag(p, 0.8, -50)
    mane(p, 0.9)
    face_w(p, 0.8, 18, 0, -1.0)
    return p, pl


def w_plough(low=0.0):
    """It does not fall. It goes on."""
    pl = S.place(16, 0, -4)
    p = base(W)
    body(W, p, pl, -4, -12 - 5 * low)
    rots(p, chest=(2, 0, 0), hips=(-6, 0, 0), neck=(2 + 6 * low, 0, 0), head=(-4, 6 - 10 * low, 0))
    flag(p, 0.8, -58)
    mane(p, 0.4)
    face_w(p, 1.0, 16, 0, 1.0)
    W.put(p, pl, "hips", None, S(13, 8.8, 0))
    foot(W, p, pl, "hl", 7.0, 2.6, toe=-14, bent=(30, 6, -4, 0))
    foot(W, p, pl, "hr", 11, -2.8)
    foot(W, p, pl, "fl", 18.0, 2.8, bent=(14, -40, 50, -20))
    foot(W, p, pl, "fr", 23.6, -2.6)
    return p, pl


def w_whirl():
    """Its forehand is already coming round, low, on its hind feet: the paw slides off."""
    pl = S.place(16, 0, 90)
    p = base(W)
    body(W, p, pl, 92, -4, 10)
    rots(p, chest=(0, 12, 0), hips=(0, -14, 0), neck=(4, 26, 0), head=(-8, 22, -8))
    flag(p, 1.0, -40)
    mane(p, 1.0)
    face_w(p, 0.9, 20, 0, 1.0)
    W.put(p, pl, "hips", None, S(15.5, 8.6, 0))
    foot(W, p, pl, "hl", 12.2, -1.6)
    foot(W, p, pl, "hr", 17.6, 0.4)
    foot(W, p, pl, "fl", 12.4, 9, up=1.5)
    foot(W, p, pl, "fr", 18.4, 10, up=2.5)
    return p, pl


def w_wedge(up=1.0):
    """The snout goes in under her chest, and the small one lifts the big one."""
    pl = S.place(-7, 0, 180)
    p = base(W)
    body(W, p, pl, 180, 12.5 * up - 6 * (1 - up))
    rots(p, chest=(-6 * up, 0, 0), hips=(4, 0, 0), neck=(-22 * up + 14 * (1 - up), 0, 0), head=(-26 * up, 6, 6))
    flag(p, 1.0)
    mane(p, 1.0)
    face_w(p, 0.8, 26, 0, 1.0)
    W.put(p, pl, "hips", None, S(-5, 8.0, 0))
    foot(W, p, pl, "hl", 2.5, -3.0, toe=-14, bent=(30, 6, -4, 0))
    foot(W, p, pl, "hr", -1.5, 2.8)
    foot(W, p, pl, "fl", -14.0, -2.8, bent=(-6, -6, 10, 0))
    foot(W, p, pl, "fr", -11, 3.2)
    return p, pl


def w_stand(low=0.0):
    """On its own ground again, and now it faces her. low: the head going down before the charge."""
    pl = S.place(0, 0, 180)
    p = base(W)
    body(W, p, pl, 180, -6 - 5 * low)
    rots(p, chest=(2, 0, 0), hips=(-2, 0, 0), neck=(12 + 16 * low, 0, 0), head=(-2 + 4 * low, 5, -7))
    hk.add(p, "waist", position=[0, -1.6 - 0.7 * low, 1.6 * low])
    foot(W, p, pl, "fl", -7.6, -4.4)
    foot(W, p, pl, "fr", -4.4, 3.8)
    foot(W, p, pl, "hl", 5, -3.4)
    foot(W, p, pl, "hr", 8.5, 3.2)
    flag(p, 1.05)
    mane(p, 1.1)
    face_w(p, 0.35 + 0.5 * low, 10 + 6 * low, 0, 1.2)
    return p, pl


def w_charge(s, n=0.0, up=0.0, yaw=180):
    """Head down, everything behind the tusks."""
    pl = S.place(s, n, yaw)
    p = base(W)
    body(W, p, pl, yaw, -7 + 14 * up)
    rots(p, chest=(3 - 6 * up, 0, 0), hips=(-8 * up, 0, 0), neck=(18 - 8 * up, 0, 0), head=(-8, 0, 0))
    W.put(p, pl, "hips", None, S(s + 5.5, 8.9 + 1.2 * up, n))
    limb(W, p, "fl", -30, -20, 50, 16)
    limb(W, p, "fr", -10, -40, 70, 16)
    limb(W, p, "hl", 26, 14, -10, 10)
    limb(W, p, "hr", 4, 34, -20, 10)
    flag(p, 1.05)
    mane(p, 0.7)
    face_w(p, 1.0, 14, 0, 1.2)
    return p, pl


def w_land():
    """Her weight comes down on its rump, and the hind legs fold."""
    pl = S.place(-56, 0, 174)
    p = base(W)
    body(W, p, pl, 174, 16)
    rots(p, chest=(-4, 0, 0), hips=(-4, 0, 0), neck=(-6, 0, 0), head=(-8, 0, 0))
    flag(p, 0.6, -30)
    mane(p, 0.5)
    face_w(p, 0.5, 16, 0, -0.9, 0.5)
    W.put(p, pl, "hips", None, S(-55, 6.8, 0))
    foot(W, p, pl, "hl", -58.5, -3.4, bent=(-50, 50, -40, 0))
    foot(W, p, pl, "hr", -54, 3.2, bent=(-40, 50, -40, 0))
    foot(W, p, pl, "fl", -65.5, -3.4)
    foot(W, p, pl, "fr", -62, 3.2)
    return p, pl


def w_sit(up=0.0, tired=0.0, fw=0.0):
    """It sits, propped on stiff forelegs, and will not lie down. up: a heave; tired: how much of the fight has gone out of it."""
    pl = S.place(-58, 0, 172)
    p = base(W)
    body(W, p, pl, 172, 38 - 9 * up - 4 * tired, 5 + 4 * tired)
    rots(p, chest=(-4, 0, 0), hips=(-8, 0, 0), neck=(-14 + 10 * up + 8 * tired, 14 - 12 * up, 0), head=(-20 + 6 * up + 6 * tired, 8 - 14 * up, 6))
    flag(p, 0.95 - 0.35 * tired, -42)
    mane(p, 0.5 + 0.4 * up)
    face_w(p, 1.0 - 0.5 * tired, 24 - 8 * tired, 0.3 * tired, 1.0 - 1.4 * tired)
    W.put(p, pl, "hips", None, S(-55 - 1.0 * up + fw, 5.0 + 1.3 * up, 0))
    foot(W, p, pl, "hl", -60.5, -3.6, bent=(-80, 60, -60, 0))
    foot(W, p, pl, "hr", -58.5, 4.0, bent=(-80, 60, -60, 0))
    foot(W, p, pl, "fl", -62.0, -4.2, bent=(-10, -6, 8, 0))
    foot(W, p, pl, "fr", -62.6, 3.8, bent=(-10, -6, 8, 0))
    return p, pl


def w_heave(a=1.0):
    """The one great heave: up on all four in one jerk, the front swung round. a: how far round."""
    pl = S.place(-66, 0, 172)
    yaw = 172 - 56 * a
    p = base(W)
    body(W, p, pl, yaw, 10, -4)
    rots(p, chest=(-4, 6, 0), hips=(4, 6, 0), neck=(-10, 14, 0), head=(-14, 16, 14))
    flag(p, 1.0, -48)
    mane(p, 0.9)
    face_w(p, 0.9, 28, 0, 1.2)
    h = (-59 - 4 * a, -5 * a)
    W.put(p, pl, "hips", None, S(h[0], 7.8, h[1]))
    f, lf = way(yaw), way(yaw + 90)
    for tag, x, z, kw in (("hl", 2.8, -2.6, {"toe": -14, "bent": (30, 6, -4, 0)}), ("hr", -4.0, -2.4, {}), ("fl", 5.0, 8.4, {}), ("fr", -3.4, 9.0, {})):
        foot(W, p, pl, tag, h[0] + f[0] * z + lf[0] * x, h[1] + f[2] * z + lf[2] * x, **kw)
    return p, pl


def w_tip(roll=62, y=5.2, pitch=15):
    """One foreleg has slid away, and it goes."""
    pl = S.place(-56, 0, 176)
    p = base(W)
    body(W, p, pl, 180, pitch, roll)
    rots(p, chest=(-4, 6, 0), hips=(-8, -4, 0), neck=(-14, 16, 8), head=(-16, 8, 10))
    flag(p, 0.7, 10)
    mane(p, 0.2)
    face_w(p, 0.2, 18, 0, -1.0, -0.4)
    W.put(p, pl, "hips", None, S(-55, y, -1))
    limb(W, p, "fl", -64, -10, 20, 10)
    limb(W, p, "fr", -62, -10, 30, 20)
    limb(W, p, "hl", -56, 50, -40, 0)
    limb(W, p, "hr", -30, 40, -30, 0)
    return p, pl


def w_slip():
    """Still sitting; the left foreleg has begun to go, so slowly that you see it before it knows."""
    p, pl = w_sit(0.0, 0.8)
    pl2 = pl
    body(W, p, pl, 175, 28, 24)
    W.put(p, pl, "hips", None, S(-55, 5.0, -0.5))
    foot(W, p, pl, "fr", -63.5, 3.4, bent=(-10, -6, 8, 0))
    foot(W, p, pl, "fl", -70, -8.5, bent=(-40, -6, 8, 0))
    face_w(p, 0.2, 14, 0, -1.0)
    return p, pl2


def w_down(limp=0.0):
    """On its left side, its back to her."""
    pl = S.place(-60, 2, 180)
    p = base(W)
    body(W, p, pl, 186, 0, 86)
    k = 1.0 - limp
    rots(p, chest=(2 - 4 * k, 4 * k, 0), hips=(-4, 0, 0), neck=(8 - 14 * k, 4, 0), head=(6 - 12 * k, 4, 0), tongue=(6 * limp, 0, 0))
    flag(p, 0.75 * k - 0.08, 6)
    mane(p, 0.0)
    face_w(p, 0.4 + 0.3 * k, 8 + 6 * k, 0.15 + 0.8 * limp, -0.4 * k)
    W.put(p, pl, "hips", None, S(-57, 5, 1))
    W.drop(p, pl, sink=0.2)
    limb(W, p, "fl", -14 - 14 * k, 4, 20 + 14 * k, 14)
    limb(W, p, "fr", -30 - 10 * k, -10, 46, 14)
    limb(W, p, "hl", 6 - 24 * k, 10 + 18 * k, -10 - 10 * k, 6)
    limb(W, p, "hr", -12 - 16 * k, 26 + 12 * k, -20 - 8 * k, 6)
    return p, pl


# === the lioness's key poses =============================================================================================
def l_flat():
    return hk.clip_pose(L.anims, "ambush_freeze", 0.0), S.place(-50, -4, 3)


def _flat_foot(tag, fwd=0.0, side=0.0):
    p, pl = l_flat()
    v = L.local(p, L.seg[tag][-1])
    a = S.of(L.to_stage(pl, [v[0] + side, v[1], v[2] - fwd]))
    return a[0], a[2]


def l_coil():
    p, pl = l_flat()
    p.pop("root", None)
    hk.add(p, "body", rotation=[4, 0, 0], position=[0, -1.4, 2.4])
    rots(p, chest=(13, 0, -2), waist=(-3, 0, 0), hips=(-12, 0, 3), neck=(12, 0, 0), head=(-28, 0, 0))
    face_l(p, 0, 0.3, 0.25, 0.6, 1.25)
    tail(p, (30, 6, 0), (0, 6, 0), (-8, 8, 0), (-14, 8, 0), (-20, 8, 0))
    for tag, f, sd in (("fl", -1.0, 0.5), ("fr", 1.5, -0.5), ("bl", 2.0, 0.0), ("br", -1.0, 0.0)):
        foot(L, p, pl, tag, *_flat_foot(tag, f, sd))
    return p, pl


def l_rush():
    """Low and flat out: only one paw knows where it is going."""
    pl = S.place(-37, -4, 0)
    p = base(L)
    body(L, p, pl, 2, -3)
    rots(p, chest=(2, 0, 0), waist=(-4, 0, 0), hips=(-4, 0, 0), neck=(16, 0, 0), head=(-14, 0, 0))
    L.put(p, pl, "body", None, S(-38, 11.8, -4))
    foot(L, p, pl, "bl", -62, 1, toe=-34, up=1.0, bent=(30, 10, -8, 0))
    foot(L, p, pl, "br", -56, -9, toe=-30, up=1.0, bent=(30, 10, -8, 0))
    foot(L, p, pl, "fl", -30, 1, up=3.0)
    L.leg(p, pl, "fr", S(-13, 11.5, -5))
    face_l(p, 6, 0.9, 0.35, 1, 1.2)
    tail(p, (40, 0, 0), (20, 4, 0), (4, 6, 0), (-6, 8, 0), (-10, 8, 0))
    return p, pl


RUMP = ("hips", [-1.4, 12.5, 4.6], [-0.1, 1, 0.1])


def l_grab():
    """One paw over its rump."""
    w = w_caught()
    pl = S.place(-24, -3, 0)
    p = base(L)
    body(L, p, pl, 1, 4)
    rots(p, chest=(-2, 0, 0), waist=(2, 0, 0), hips=(0, 0, 0), neck=(-2, 4, 0), head=(4, 2, 0))
    L.put(p, pl, "body", None, S(-25, 13.0, -3))
    foot(L, p, pl, "bl", -36, 3)
    foot(L, p, pl, "br", -44, -8, toe=-22, up=0.8)
    foot(L, p, pl, "fl", -14, 4)
    palm(p, pl, "fr", w, *RUMP, bent=(-60, -10, 40))
    face_l(p, 14, 0.9, 0.2, 1)
    tail(p, (50, 0, 0), (20, -6, 0), (0, -10, 0), (-10, -12, 0), (-14, -12, 0))
    return p, pl


def l_plough(back=0.0):
    """It pulls her along sitting, both heels dug in. back: how far she leans away on the pull."""
    w = w_plough()
    pl = S.place(-10, -1, 0)
    p = base(L)
    body(L, p, pl, 2, 20 + 5 * back)
    rots(p, chest=(4, 0, -4), waist=(-8, 0, 0), hips=(-14, 0, 0), neck=(-16, 6, 0), head=(8, 4 - 8 * back, 6 * back))
    face_l(p, 20 - 6 * back, 0.75 - 0.6 * back, 0.0, 0.3 - 1.2 * back, 1.1 + 0.3 * back)
    L.put(p, pl, "hips", None, S(-18.5 - 1.5 * back, 8.6, -1))
    foot(L, p, pl, "bl", -4, 6, bent=SAT, toe=12)
    foot(L, p, pl, "br", -9, -7, bent=SAT, toe=12)
    foot(L, p, pl, "fl", 4, 9, bent=(-20, -6, 6), toe=8)
    palm(p, pl, "fr", w, *RUMP, bent=(-60, -10, 40))
    tail(p, (30, -8, 0), (4, -12, 0), (-6, -14, 0), (-14, -10, 0), (-20, -8, 0))
    return p, pl


def l_slack(under=0.0):
    """The rope has gone slack: she tips back on her own pull, and does not understand yet. under: its snout is under her chest,
    her paw is coming away from the tusks, and she has not left the ground yet."""
    pl = S.place(3, -1, 0)
    p = base(L)
    body(L, p, pl, 4, 27 + 3 * under)
    rots(p, chest=(-2, 4, 0), waist=(-4, 0, 0), hips=(-20, 0, 0), neck=(4, 14, 0), head=(20, 18, 8))
    face_l(p, 10, 0.0, -0.15, -1, 1.5)
    L.put(p, pl, "hips", None, S(-11, 8.2, -1))
    foot(L, p, pl, "bl", 1, 5, bent=SAT)
    foot(L, p, pl, "br", -4, -7, bent=SAT)
    foot(L, p, pl, "fl", 10, 8, bent=(-20, -6, 6), up=1.0)
    limb(L, p, "fr", (-20 + 10 * under, 0, -4), -46 - 20 * under, 40 + 30 * under)
    if under:
        limb(L, p, "fl", (-24, 0, -8), -40, 60)
        rots(p, neck=(-2, 8, 0), head=(34, 8, 6))
        L.put(p, pl, "hips", None, S(-12, 9.0, -1))
        foot(L, p, pl, "bl", 0, 5, bent=SAT)
        foot(L, p, pl, "br", -5, -7, bent=SAT)
    tail(p, (20, -4, 0), (2, -4, 0), (-6, -4, 0), (-14, -2, 0), (-20, 0, 0))
    return p, pl


def l_wedge():
    """Up on one hind foot, both forelegs snatched away from the tusks."""
    pl = S.place(-21, 0, 0)
    p = base(L)
    body(L, p, pl, 0, 32)
    rots(p, chest=(-12, 6, -8), waist=(-4, 0, -4), hips=(-4, 0, 0), neck=(-20, 6, 6), head=(30, 6, 8))
    face_l(p, 26, 0.15, -0.15, -1, 1.5)
    L.put(p, pl, "hips", None, S(-34, 14.0, 0))
    foot(L, p, pl, "bl", -31, 5)
    foot(L, p, pl, "br", -44, -6, toe=-34, up=4.0, bent=(20, 10, -10, 0))
    limb(L, p, "fl", (-52, 0, -14), -48, 112)
    limb(L, p, "fr", 6, -92, 118)
    tail(p, (60, 14, 0), (10, 18, 0), (-10, 20, 0), (-20, 16, 0), (-20, 12, 0))
    return p, pl


def l_back(h=(-48, 12.6, 0), pitch=14, fl=-23, fr=-26, bl=-42, br=-52, eye=1.4):
    """Leaping back from it, always facing it."""
    pl = S.place(h[0] + 10, 0, 0)
    p = base(L)
    body(L, p, pl, 0, pitch)
    rots(p, chest=(4, 0, 0), waist=(-6, 0, 0), hips=(-10, 0, 0), neck=(4, 0, 0), head=(8, 0, 0))
    L.put(p, pl, "hips", None, S(*h))
    foot(L, p, pl, "bl", bl, 5)
    foot(L, p, pl, "br", br, -6)
    foot(L, p, pl, "fl", fl, 5, up=1.0)
    foot(L, p, pl, "fr", fr, -5, up=5.0)
    face_l(p, 24, 1, 0.0, 0.2, eye)
    tail(p, (54, 8, 0), (16, 14, 0), (0, 16, 0), (-10, 14, 0), (-14, 12, 0))
    return p, pl


def l_stand(low=0.0):
    """The paw she nearly lost has not come down yet. low: she has seen the head go down, and gathers."""
    pl = S.place(-54, 0, 0)
    p = base(L)
    body(L, p, pl, 0, 4 - 4 * low)
    rots(p, chest=(0, 0, 0), waist=(-4, 0, 0), hips=(-4 - 6 * low, 0, 0), neck=(2 + 8 * low, 0, 0), head=(6 - 8 * low, 0, 0))
    L.put(p, pl, "body", None, S(-54 - 1.5 * low, 10.4 - 1.0 * low, 0))
    foot(L, p, pl, "bl", -57, 6)
    foot(L, p, pl, "br", -64, -5)
    foot(L, p, pl, "fl", -40, 4)
    if low < 0.5:
        limb(L, p, "fr", (-34, 0, 6), -58, 24)
    else:
        foot(L, p, pl, "fr", -39, -9)
    face_l(p, 14 - 8 * low, 1, 0.1 + 0.2 * low, 0.6 + 0.4 * low, 1.3)
    tail(p, (24, 14, 0), (14, 22, 0), (4, 24, 0), (-6, 24, 0), (-10, 20, 0))
    return p, pl


def l_up(h, yaw, pitch, fl, fr, head=(10, 0, 0), neck=(16, 0, 0), feet=((2, 5), (-6, -5)), toe=0):
    """Standing up out of its way on her hind feet, the forelegs out of reach, her eyes on it all the time."""
    pl = S.place(h[0] + 8, h[2], yaw)
    p = base(L)
    body(L, p, pl, yaw, pitch)
    rots(p, chest=(8, 0, 0), waist=(-4, 0, 0), hips=(-8, 0, 0), neck=neck, head=head)
    L.put(p, pl, "hips", None, S(*h))
    stand(p, pl, "bl", (h[0], h[2]), yaw, *feet[0])
    stand(p, pl, "br", (h[0], h[2]), yaw, *feet[1], toe=toe)
    limb(L, p, "fl", *fl)
    limb(L, p, "fr", *fr)
    face_l(p, 16, 1, 0.1, 1.0, 1.2)
    tail(p, (30, -14, 0), (10, -20, 0), (0, -20, 0), (-10, -16, 0), (-14, -12, 0))
    return p, pl


def l_land():
    """Down on the right end of it... nearly: the paw has the rump."""
    w = w_land()
    pl = S.place(-42, -10, 158)
    p = base(L)
    body(L, p, pl, 158, 24)
    rots(p, chest=(10, 0, 4), waist=(-4, 0, 0), hips=(-12, 0, 0), neck=(4, 0, 0), head=(12, 0, 0))
    face_l(p, 28, 0.8, 0, 1)
    h = (-29, -12)
    L.put(p, pl, "hips", None, S(h[0], 13.6, h[1]))
    stand(p, pl, "bl", h, 158, 5, 6)
    stand(p, pl, "br", h, 158, -4, -5)
    palm(p, pl, "fr", w, "hips", [1.0, 12.8, 4.6], [0.1, 1, 0], bent=(-40, -10, 10))
    limb(L, p, "fl", -34, -40, 60)
    tail(p, (40, 10, 0), (10, 14, 0), (0, 16, 0), (-10, 16, 0), (-14, 12, 0))
    return p, pl


def _hold(w, yaw, pitch, y, fwd, up, trunk, feet, tl, squint=0.5, pl=None):
    """The scruff in her jaws. feet: (forward of her hips, to her left, how it stands) each."""
    pl = pl or S.place(-40, -12, yaw)
    p = base(L)
    body(L, p, pl, yaw, pitch)
    rots(p, **trunk)
    face_l(p, 30, 1, squint, 1)
    h = come(p, pl, w, "chest", SCRUFF, way(*fwd), upv(*up), y)
    for tag, (f, n, kw) in zip(("bl", "br", "fl", "fr"), feet):
        stand(p, pl, tag, h, yaw, f, n, **kw)
    bite(p, pl, w, way(*fwd), upv(*up))
    tail(p, *tl)
    return p, pl


F = dict(bent=(-20, -6, 6))
B_ = dict(bent=SAT)


def l_brace(w=None, back=0.0):
    """She sits: haunches folded low, forelegs stiff, two weights leaning away from each other over one pair of jaws."""
    return _hold(w or w_sit(), 155, 14 + 4 * back, 9.0 - 0.6 * back, (155, -8), (155, -8), dict(chest=(8, 0, 0), waist=(-8, 0, 0), hips=(-18, 0, 0), neck=(-4 - 6 * back, 0, 0)),
                 ((13, 6.5, B_), (7, -6.5, B_), (25, 7.5, F), (20, -6, F)), ((40, 0, 0), (20, 0, 0), (10, 4, 0), (4, 6, 0), (0, 6, 0)), 0.5 + 0.3 * back)


def l_heave(w=None):
    """It has her weight and all: her head goes with it, then her shoulders, and her hips swing out last."""
    return _hold(w or w_heave(), 174, -12, 15.6, (182, -4), (182, -4, 12), dict(chest=(4, 10, -6), waist=(2, -10, 4), hips=(6, -14, 6), neck=(-6, 0, 0)),
                 ((2, 8, {}), (-8, -6, dict(toe=-20, up=1.0)), (20, 8, dict(bent=(-10, -20, 10))), (13, -7, dict(bent=(10, -40, 20)))),
                 ((50, 20, 0), (14, 24, 0), (4, 24, 0), (-6, 20, 0), (-10, 16, 0)), 0.8, S.place(-44, 0, 174))


def l_tip(w=None, y=8.0, down=-30):
    """Her head follows it down; the rest of her does not move."""
    return _hold(w or w_tip(), 160, 17, y, (158, down), (158, down, 10), dict(chest=(4, 0, 0), waist=(-6, 0, 0), hips=(-20, 0, 6), neck=(22, 0, 0)),
                 ((13, 8, B_), (9, -8, B_), (22, 8, F), (17, -7, F)), ((30, 10, 0), (0, 14, 0), (0, 14, 0), (4, 12, 0), (8, 10, 0)), 0.8)


def l_rest(at=None):
    """Exactly her panting clip, so the game can go straight on."""
    p = hk.clip_pose(L.anims, "pant", 0.0)
    p.pop("root", None)
    return p, at or S.place(-33, -21, 150)


KEYS_L, KEYS_W = {}, {}


@lru_cache(None)
def keys():
    if not KEYS_L:
        for mine, got in zip((KEYS_L, KEYS_W), hk.remembered(__file__, _keys)):
            mine.update(got)
    return KEYS_L, KEYS_W


def _keys():
    KEYS_L, KEYS_W = {}, {}
    far = lambda g, ds=0.0: moved(g, FAR + ds)  # noqa: E731
    KEYS_W.update({
        0.0: w_graze(0.0), 0.40: w_graze(0.40, -7), 0.62: w_listen(), 0.92: w_listen(), 1.06: w_fright(), 1.16: w_fright(), 1.36: w_caught(),
        1.62: moved(w_plough(), -6), 1.80: moved(w_plough(1.0), -2.5), 2.00: moved(w_plough(), 3), 2.14: moved(w_plough(1.0), 6), 2.32: moved(w_whirl(), 4), 2.44: moved(w_wedge(0.0), 23), 2.50: moved(w_wedge(0.4), 21), 2.60: moved(w_wedge(), 20.5), 2.76: moved(w_wedge(), 20),
        2.98: moved(w_wedge(0.2), 15), 3.26: moved(w_stand(), 8), 3.72: moved(w_stand(), 8), 3.90: moved(w_stand(1.0), 9.5), 4.10: w_charge(4, 0.5), 4.30: w_charge(-16, 2, 0.7), 4.50: w_charge(-38, 3, 0.0), 4.66: w_charge(-55, 2, 0.6),
        4.84: far(w_land()), 5.10: far(w_land(), -3), 5.46: far(w_sit()), 5.98: far(w_sit()), 6.12: far(w_sit(1.0)), 6.32: far(w_sit()), 6.78: far(w_sit()), 6.96: far(w_heave(0.45)), 7.16: far(w_heave()), 7.30: far(w_heave(0.72)), 7.44: far(w_heave(0.98)), 7.62: far(w_heave(0.25)),
        7.86: far(w_sit(0.0, 0.5)), 8.20: far(w_sit(0.0, 0.8)), 8.56: far(w_slip()), 8.72: far(w_tip()), 8.86: far(w_down()), 9.60: far(w_down()), 10.10: far(w_down(0.8)), 10.5: far(w_down(1.0)), LEN: far(w_down(1.0))})
    dn = w_down()
    KEYS_L.update({
        0.0: l_flat(), 0.45: l_flat(), 0.96: l_coil(), 1.16: l_rush(), 1.36: l_grab(), 1.62: moved(l_plough(), -6), 1.80: moved(l_plough(), -2.5), 2.00: moved(l_plough(1.0), 3), 2.14: moved(l_plough(1.0), 5), 2.30: l_slack(), 2.45: l_slack(1.0), 2.62: moved(l_wedge(), 21, 0, 0.8), 2.78: moved(l_wedge(), 19.5),
        2.92: l_back((-28, 13.5, 0), 26, -4, -6, -20, -28, 1.5), 3.08: l_back(), 3.30: moved(l_stand(), 6), 3.74: moved(l_stand(), 6), 3.96: moved(l_stand(1.0), 6),
        4.20: l_up((-54, 12.0, -7), 22, 34, ((14, 0, -8), -78, 56), ((26, 0, 8), -88, 60), head=(20, 8, 0)),
        4.40: l_up((-50, 14.0, -13), 72, 46, ((26, 0, -12), -92, 62), ((14, 0, 12), -84, 58), head=(36, 6, 0), neck=(26, 0, 0)),
        4.62: l_up((-46, 14.5, -13), 126, 40, ((16, 0, -12), -84, 56), ((-40, 0, 8), -44, 44), head=(30, 0, 0), neck=(20, 0, 0)),
        4.84: far(l_land()), 5.10: far(l_land(), -4), 5.46: far(l_brace()), 5.98: far(l_brace(None, 0.6)), 6.12: far(l_brace(w_sit(1.0))), 6.34: far(l_brace(None, 0.6)), 6.80: far(l_brace(None, 1.0)), 6.98: far(l_heave(w_heave(0.45))), 7.18: far(l_heave()),
        7.32: far(l_heave(w_heave(0.72))), 7.46: far(l_heave(w_heave(0.98))), 7.62: far(l_brace(w_heave(0.25))), 7.86: far(l_brace(w_sit(0.0, 0.5), 0.6)), 8.20: far(l_brace(w_sit(0.0, 0.8), 0.8)), 8.56: far(l_brace(w_slip(), 0.3)), 8.72: far(l_tip()), 8.88: far(l_tip(dn, 7.8, -40)),
        9.55: far(l_tip(dn, 7.8, -40)), 10.55: far(l_rest()), LEN: far(l_rest())})
    return KEYS_L, KEYS_W


PATH_W = {0.0: S.place(0, 0, 0), 1.10: S.place(0, 0, 0), 2.14: S.place(20, 0, 0), 2.50: S.place(12, 0, 180), 3.26: S.place(8, 0, 180), 3.92: S.place(8, 0, 180), 4.84: S.place(-71, 0, 180), 5.40: S.place(-74, 0, 180), LEN: S.place(-75, 2, 180)}
PATH_L = {0.0: S.place(-50, -4, 3), 1.0: S.place(-50, -4, 3), 1.40: S.place(-24, -3, 0), 2.14: S.place(-5, -1, 0), 2.76: S.place(-2, 0, 0), 3.26: S.place(-46, 0, 0), 4.0: S.place(-48, 0, 4), 4.84: S.place(-57, -10, 155), 5.40: S.place(-57, -12, 155), 9.5: S.place(-55, -13, 155), 10.5: S.place(-48, -21, 150), LEN: S.place(-48, -21, 150)}


def at_key(who, t, tag, **o):
    """Where this foot is in the key pose of time t, as a ground row's place."""
    k = (KEYS_L if who is L else KEYS_W)[t]
    s, y, n = S.of(who.point(*k, who.seg[tag][-1]))
    return ("ground", S(s, 0.0, n), o)


@lru_cache(None)
def feet_rows():
    kl, kw = keys()
    sl, sw = hk.Score(L, kl, PATH_L), hk.Score(W, kw, PATH_W)
    G = at_key
    n0 = lambda tag: ("ground", S(*[(x if i else x) for i, x in enumerate((-(W.home[tag][2]), 0.0, W.home[tag][0]))]), {})  # noqa: E731, F841
    # --- hers
    r = {t: [] for t in L.seg}
    r["fl"] = [(0.0, 1.00, *G(L, 0.0, "fl")), (1.10, 1.16, "free"), (1.26, 1.42, *G(L, 1.36, "fl", lift=1)), (1.56, 1.60, *G(L, 1.62, "fl", lift=1.5, toe=8)), (2.10, 2.18, *G(L, 2.14, "fl", lift=0, toe=8)), (2.34, 2.82, "free"),
               (2.94, 3.00, *G(L, 2.92, "fl", lift=1)), (3.12, 4.02, *G(L, 3.30, "fl", lift=1.5)), (4.14, 4.92, "free"), (5.16, 6.84, *G(L, 5.46, "fl", lift=2)), (7.02, 7.12, *G(L, 6.98, "fl", lift=1.5)), (7.22, 7.44, *G(L, 7.32, "fl", lift=1.5)), (7.60, 9.72, *G(L, 7.86, "fl", lift=1.5))]
    r["fr"] = [(0.0, 0.98, *G(L, 0.0, "fr")), (1.06, 1.20, "free"), (1.33, 2.20, "hide", RUMP[0], RUMP[1], {"sole": RUMP[2]}), (2.32, 3.80, "free"), (3.92, 4.00, *G(L, 3.96, "fr", lift=0)), (4.12, 4.66, "free"),
               (4.80, 5.12, "hide", "hips", [1.0, 12.8, 4.6], {"sole": [0.1, 1, 0]}), (5.34, 6.90, *G(L, 5.46, "fr", lift=1.5)), (7.10, 7.30, *G(L, 7.18, "fr", lift=1.5)), (7.44, 7.56, *G(L, 7.62, "fr", lift=1.5)), (7.72, 9.90, *G(L, 7.86, "fr", lift=1.5))]
    r["bl"] = [(0.0, 0.60, *G(L, 0.0, "bl")), (0.74, 1.12, *G(L, 0.96, "bl", lift=1)), (1.28, 1.40, *G(L, 1.36, "bl", lift=2)), (1.56, 1.60, *G(L, 1.62, "bl", lift=2, toe=12)), (2.12, 2.22, *G(L, 2.14, "bl", lift=0, toe=12)), (2.34, 2.46, *G(L, 2.45, "bl", lift=0.4)), (2.56, 2.84, *G(L, 2.62, "bl", lift=1)),
               (2.98, 3.02, *G(L, 2.92, "bl", lift=1.5)), (3.16, 4.06, *G(L, 3.30, "bl", lift=1.5)), (4.22, 4.46, *G(L, 4.40, "bl", lift=1.5)), (4.60, 4.98, *G(L, 4.84, "bl", lift=1.5)), (5.22, 6.88, *G(L, 5.46, "bl", lift=1.5)), (7.04, 7.30, *G(L, 7.18, "bl", lift=1.5)), (7.44, 7.54, *G(L, 7.32, "bl", lift=1.5)), (7.72, 10.0, *G(L, 7.86, "bl", lift=1.5))]
    r["br"] = [(0.0, 0.80, *G(L, 0.0, "br")), (0.92, 1.14, *G(L, 0.96, "br", lift=1)), (1.32, 1.44, *G(L, 1.62, "br", lift=2, toe=12)), (2.12, 2.26, *G(L, 2.14, "br", lift=0, toe=12)), (2.38, 2.50, *G(L, 2.45, "br", lift=0.4)), (2.60, 2.82, "free"),
               (2.92, 2.96, *G(L, 2.92, "br", lift=1.0)), (3.12, 4.00, *G(L, 3.30, "br", lift=1.5)), (4.14, 4.36, *G(L, 4.20, "br", lift=1.5)), (4.50, 4.72, *G(L, 4.62, "br", lift=1.5)), (4.84, 5.06, *G(L, 4.84, "br", lift=1)), (5.30, 6.94, *G(L, 5.46, "br", lift=1.5)), (7.14, 7.36, *G(L, 7.32, "br", lift=2.0)), (7.56, 10.1, *G(L, 7.86, "br", lift=1.5))]
    for tag, a, b in (("fl", 9.94, 10.8), ("fr", 10.10, 10.8), ("bl", 10.22, 10.8), ("br", 10.34, 10.8)):
        r[tag] += [(a, b, *G(L, LEN, tag, lift=1.2)), (11.1, LEN, "free")]
    # --- its
    q = {t: [] for t in W.seg}
    st = hk.steps(sw, 1.40, 2.20, 0.26, {"fl": 0.0, "hr": 0.05, "fr": 0.5, "hl": 0.55}, 0.52, 1.6, toe=0)
    ch = hk.steps(sw, 3.98, 4.86, 0.27, {"hl": 0.0, "hr": 0.16, "fl": 0.45, "fr": 0.62}, 0.36, 2.2)
    for tag, first in (("fl", 1.02), ("fr", 0.96), ("hl", 0.98), ("hr", 1.00)):
        q[tag] = [(0.0, first, "free")]
    q["fl"] += [(1.05, 1.22, *G(W, 1.06, "fl", lift=1))]
    q["hl"] += [(1.03, 1.20, *G(W, 1.06, "hl", lift=1)), (1.30, 1.42, *G(W, 1.36, "hl", lift=1))]
    q["hr"] += [(1.05, 1.28, *G(W, 1.06, "hr", lift=1))]
    for tag in q:
        after = q[tag][-1][1] + 0.05
        q[tag] += [x for x in st[tag] if x[0] > after]
        q[tag] += [x for x in {"hl": [(2.26, 2.34, *G(W, 2.32, "hl", lift=0.6))], "hr": [(2.22, 2.32, *G(W, 2.32, "hr", lift=0.6))], "fl": [], "fr": []}[tag]]
        t0 = {"fl": 2.42, "fr": 2.44, "hl": 2.44, "hr": 2.42}[tag]
        q[tag] += [(t0, 2.76 if tag[0] == "f" else 2.82, *G(W, 2.60, tag, lift=1.8))]
        q[tag] += [({"fl": 2.92, "fr": 3.02, "hl": 3.00, "hr": 3.12}[tag], 3.98 if tag[0] == "f" else 3.94, *G(W, 3.26, tag, lift=1.4))]
        q[tag] += [x for x in ch[tag] if x[0] > 4.02 and x[1] < 4.80]
        q[tag] += [({"fl": 4.86, "fr": 4.80, "hl": 4.80, "hr": 4.84}[tag], 5.14, *G(W, 4.84, tag, lift=1))]
        q[tag] += [({"fl": 5.30, "fr": 5.26, "hl": 5.36, "hr": 5.36}[tag], 6.82, *G(W, 5.46, tag, lift=0.8))]
        q[tag] += [(6.94, 7.02, *G(W, 6.96, tag, lift=1.2)), (7.12, 7.24, *G(W, 7.16, tag, lift=1.2)), (7.32, 7.48, *G(W, 7.30, tag, lift=1.0)), (7.57, 7.64, *G(W, 7.62, tag, lift=1.0))]
        q[tag] += [(7.78, {"fl": 8.22, "fr": 8.58, "hl": 8.56, "hr": 8.56}[tag], *G(W, 7.86, tag, lift=0.8))]
    q["fl"] += [(8.56, 8.58, *G(W, 8.56, "fl", lift=0)), (8.68, LEN, "free")]
    for tag in ("fr", "hl", "hr"):
        q[tag] += [(8.70, LEN, "free")]
    # her first and last ground is where her clips have her; its knees are its clip's own
    for rows in (*r.values(), *q.values()):
        for a, b in zip(rows, rows[1:]):
            assert a[0] <= a[1] <= b[0], (a[:3], b[:3])
    return r, q


LAG_L = {"waist": 0.02, "hips": 0.04, "tail_1": 0.05, "tail_2": 0.08, "tail_3": 0.11, "tail_4": 0.15, "tail_5": 0.19}
LAG_W = {"hips": 0.02, "head": 0.03, "tail_1": 0.03, "tail_2": 0.06, "tail_3": 0.09, "ear": 0.03, "mane": 0.05}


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


HAULS = (1.46, 1.76, 2.02)                                           # the tow goes in jerks, each a little shorter
HEAVES = ((6.02, 0.6), (6.88, 1.2), (7.94, 0.4))
KICKS = ((9.04, "hr", 1.0), (9.18, "hl", 0.8), (9.62, "hr", 0.55))


def extra_w(t):
    e = {}
    chew = env(t, 0.0, 0.05, 0.42, 0.56) * wave(t, 3.0)
    hk.add(e, "jaw", [5 * chew, 0, 0])
    for t0 in HAULS:
        j = hit(t, t0, 0.07, 0.12)
        hk.add(e, "neck", [7 * j, 0, 0])
        hk.add(e, "hips", [-4 * j, 0, 0])
    stamp = hit(t, 3.46, 0.06, 0.10)                                 # it tells her: a toss of the tusks
    hk.add(e, "neck", [-8 * stamp + 6 * hit(t, 3.58, 0.06, 0.12), 0, 0])
    hk.add(e, "head", [-10 * stamp, 0, 7 * stamp])
    run = env(t, 3.98, 4.10, 4.70, 4.84)
    hk.add(e, "waist", [4.5 * run * wave(t - 4.0, 1 / 0.27, 0.1), 0, 0])
    hk.add(e, "neck", [-4 * run * wave(t - 4.0, 1 / 0.27, 0.0), 0, 0])
    b = hit(t, 4.84, 0.06, 0.14)                                     # her weight
    hk.add(e, "neck", [-9 * b, 0, 0])
    hk.add(e, "hips", [5 * b, 0, 0])
    shake = env(t, 5.4, 5.7, 8.3, 8.6)                               # it pulls with all it has, and so nothing moves but this
    hk.add(e, "waist", [0.7 * shake * wave(t, 7.3), 0, 0.9 * shake * wave(t, 6.1, 0.3)])
    hk.add(e, "head", [1.6 * shake * wave(t, 6.7, 0.4), 1.2 * shake * wave(t, 5.3), 0])
    for t0, a in ((7.12, 1.0), (7.42, 0.8)):                         # two hooks at nothing
        hk.add(e, "neck", [10 * hit(t, t0 - 0.09, 0.07, 0.05) * a - 12 * a * hit(t, t0, 0.06, 0.12), 0, 0])
        hk.add(e, "head", [-12 * a * hit(t, t0 + 0.02, 0.06, 0.12), 0, 8 * a * hit(t, t0, 0.06, 0.12)])
    puff = env(t, 5.4, 5.8, 9.3, 10.2) * wave(t, 2.6)
    hk.add(e, "chest", [0.9 * puff, 0, 0])
    hk.add(e, "jaw", [3.5 * puff, 0, 0])
    for t0, tag, a in KICKS:
        s, k = W.seg[tag], a * hit(t, t0)
        hk.add(e, s[0], [38 * k, 0, 0])
        hk.add(e, s[1], [-26 * k, 0, 0])
        hk.add(e, s[2], [16 * k, 0, 0])
        hk.add(e, "hips", [-6 * a * hit(t, t0 + 0.03), 0, 0])
        hk.add(e, "head", [-6 * a * hit(t, t0 + 0.08), 0, 0])
        hk.add(e, W.seg["fr"][0], [-9 * a * hit(t, t0 + 0.05), 0, 0])
    b = hit(t, 8.86, 0.04, 0.12)                                     # the head lands after the shoulder, and jumps
    hk.add(e, "head", [0, 0, -9 * b])
    fl = env(t, 1.1, 1.2, 9.0, 10.0)                                 # the flag shivers
    hk.add(e, "tail_3", [5 * fl * wave(t, 4.1), 0, 7 * fl * wave(t, 3.3, 0.2)])
    hk.add(e, "ear_l", [0, 24 * hit(t, 0.16, 0.05, 0.08), 0])
    return e


def extra_l(t):
    e = {}
    w = env(t, 0.42, 0.56, 0.84, 0.98)                               # the haunches tread, nothing else does
    hk.add(e, "hips", [0, 2.2 * w * wave(t, 2.8), 3.4 * w * wave(t, 2.8, 0.1)])
    hk.add(e, "waist", [0, -1.2 * w * wave(t, 2.8), 0])
    hk.add(e, "tail_5", [0, 24 * hit(t, 0.18, 0.09, 0.16) - 18 * hit(t, 0.52, 0.08, 0.14), 0])
    for t0 in HAULS:                                                 # each haul comes up her arm into her shoulders, then her head
        j = hit(t, t0 + 0.04, 0.07, 0.13)
        hk.add(e, "chest", [5 * j, -5 * j, 0])
        hk.add(e, "neck", [-6 * hit(t, t0 + 0.08, 0.07, 0.13), 0, 0])
        hk.add(e, "head", [9 * hit(t, t0 + 0.10, 0.07, 0.14), 0, 4 * j])
    b = hit(t, 2.53, 0.05, 0.14)                                     # THE LIFT
    hk.add(e, "head", [13 * b, 0, 0])
    hk.add(e, "neck", [-7 * b, 0, 0])
    w = env(t, 2.50, 2.60, 2.80, 2.96)                               # paddling on nothing
    for tag, ph in (("fl", 0.0), ("fr", 0.45)):
        s = L.seg[tag]
        hk.add(e, s[0], [14 * w * wave(t, 4.2, ph), 0, 0])
        hk.add(e, s[1], [-12 * w * wave(t, 4.2, ph - 0.12), 0, 0])
    b = env(t, 3.24, 3.4, 3.8, 4.0) * wave(t, 2.4)                   # THE STAND: only breath, and the tail's end
    hk.add(e, "chest", [1.2 * b, 0, 0])
    hk.add(e, "jaw", [3.0 * b, 0, 0])
    w = env(t, 3.24, 3.4, 3.86, 4.0)
    hk.add(e, "tail_4", [0, 12 * w * wave(t, 1.5), 0])
    hk.add(e, "tail_5", [0, 18 * w * wave(t, 1.5, -0.15), 0])
    hk.add(e, "leg_fr_paw", [8 * w * wave(t, 1.2, 0.2), 0, 0])
    b = hit(t, 4.84, 0.06, 0.14)
    hk.add(e, "chest", [8 * b, 0, 0])
    hk.add(e, "head", [-8 * hit(t, 4.88, 0.06, 0.14), 0, 0])
    shake = env(t, 5.4, 5.7, 8.4, 8.7)
    hk.add(e, "body", [0.5 * shake * wave(t, 6.4, 0.2), 0, 0.6 * shake * wave(t, 5.2)])
    hk.add(e, "chest", [0.6 * shake * wave(t, 7.1), 0, 0])
    for t0, a in HEAVES:
        hk.add(e, "chest", [-3 * a * hit(t, t0 + 0.05), 4 * a * hit(t, t0 + 0.05), 0])
        hk.add(e, "hips", [0, -5 * a * hit(t, t0 + 0.12), 4 * a * hit(t, t0 + 0.12)])
        for i, m in enumerate((8, 10, 12, 16, 20)):
            hk.add(e, f"tail_{i + 1}", [0, m * a * hit(t, t0 + 0.14 + 0.05 * i, 0.12, 0.34), 0])
        for ear, sg in (("ear_left", -1), ("ear_right", 1)):
            hk.add(e, ear, [-6 * a * hit(t, t0 + 0.02), 5 * sg * a * hit(t, t0 + 0.02), 0])
    for t0, sg in ((7.12, 1), (7.42, -1)):                           # and her whole back end is thrown about by them
        hk.add(e, "chest", [-4 * hit(t, t0 + 0.04, 0.07, 0.14), 5 * sg * hit(t, t0 + 0.04, 0.07, 0.14), 0])
        hk.add(e, "waist", [0, -7 * sg * hit(t, t0 + 0.08, 0.08, 0.16), 0])
        hk.add(e, "hips", [0, -11 * sg * hit(t, t0 + 0.12, 0.09, 0.18), 7 * sg * hit(t, t0 + 0.12, 0.09, 0.18)])
        for i, m in enumerate((9, 12, 15, 19, 24)):
            hk.add(e, f"tail_{i + 1}", [0, sg * m * hit(t, t0 + 0.14 + 0.05 * i, 0.11, 0.28), 0])
    for t0, tag, a in KICKS:
        hk.add(e, "chest", [2.5 * a * hit(t, t0 + 0.08), 2 * a * hit(t, t0 + 0.08), 0])
        hk.add(e, "hips", [0, -2.5 * a * hit(t, t0 + 0.15), 0])
    slow = env(t, 5.6, 5.9, 11.0, 11.4)
    for i, m in ((3, 6), (4, 11)):
        hk.add(e, f"tail_{i + 1}", [0, m * slow * wave(t, 0.5, -0.10 * i), 0])
    b = env(t, 8.9, 9.2, 9.7, 10.0) * wave(t, 1.4)
    hk.add(e, "waist", [-1.3 * b, 0, 0])
    b = env(t, 10.0, 10.3, 20, 21) * wave(t, 2.5, 0.1)               # and then the mouth is free
    hk.add(e, "chest", [0.8 * b, 0, 0])
    hk.add(e, "waist", [-1.0 * b, 0, 0])
    hk.add(e, "jaw", [2.6 * b, 0, 0])
    look = env(t, 10.55, 10.72, 10.92, 11.10)                        # is anyone coming?
    hk.add(e, "neck", [0, -14 * look, 0])
    hk.add(e, "head", [-4 * look, -22 * look, 0])
    hk.add(e, "ear_left", [0, -20 * hit(t, 10.30, 0.05, 0.10), 0])
    return e


# === the untangling: what may give, and how much is allowed =================================================================
SOFT = ("leg_fl_2", "leg_fr_2", "leg_fl_paw", "leg_fr_paw", "jaw", "nose", "tongue", "tongue_tip", "ear_left", "ear_right", "ear_l", "ear_r", "mane_neck", "mane_back",
        *(f"{k}_{t}_{i}" for k in ("toe", "claw") for t in ("fl", "fr") for i in range(4)))
FIX_FILE = HERE.parent / "run-film" / "lioness_warthog_fix.json"


def most(p, q):
    if "mane" in p or "mane" in q:
        return 3.0                                                   # (hair: it gives)
    return 0.95 if p in SOFT or q in SOFT else 0.75


def most_ground(who, bone):
    if "mane" in bone or (who == "b" and bone in ("head", "jaw", "nose", "tusks")):
        return -2.3                                                  # (its snout is in the dirt when it roots, as its own clip has it)
    return -0.85 if ("paw" if who == "a" else "hoof") in bone else -0.33


DOFS = [("a", "body", "p", 0.10), ("a", "neck", "r", 1.0), ("a", "head", "r", 1.0), ("a", "jaw", "r", 0.5), ("a", "ear_left", "r", 3.0), ("a", "ear_right", "r", 3.0),
        ("b", "waist", "p", 0.14), ("b", "neck", "r", 0.6), ("b", "head", "r", 1.0), ("b", "ear_l", "r", 4.0), ("b", "ear_r", "r", 4.0),
        ("b", "hips", "r", 0.3), ("b", "tail_1", "r", 3.0), ("b", "tail_2", "r", 3.0), ("b", "tail_3", "r", 3.0)]
LEGS = [("a", b, "r", e) for t in L.seg for b, e in zip(L.seg[t], (1.0, 1.0, 0.7, 0.7))] + [("b", b, "r", e) for t in W.seg for b, e in zip(W.seg[t], (1.0, 1.2, 1.2, 1.0))]


def story(t):
    return t


def hop(t, t0, d):
    u = (t - t0) / d
    return 4.0 * u * (1.0 - u) if 0.0 < u < 1.0 else 0.0


def jump(t, who):
    """Off the ground, and what strikes it hard comes off it again, once."""
    if who == "b":
        return 0.9 * hop(t, 8.88, 0.13) + 1.2 * hop(t, 4.22, 0.14) + 1.2 * hop(t, 4.49, 0.14)
    return 2.4 * hop(t, 2.84, 0.16) + 2.0 * hop(t, 3.00, 0.16)


def lock(p, pl, q, ipl, w):
    """Wherever the scruff goes her teeth go, by the neck."""
    if w <= 0.0:
        return
    a, b = L.point(p, pl, "head", MOUTH), W.point(q, ipl, "chest", SCRUFF)
    L.reach(p, pl, "head", MOUTH, [x + w * (y - x) for x, y in zip(a, b)],
            [("neck", "rotation", 0, 1.0, 40.0), ("neck", "rotation", 1, 1.0, 40.0), ("chest", "rotation", 0, 0.4, 16.0), ("chest", "rotation", 1, 0.4, 16.0), ("head", "rotation", 0, 0.4, 20.0)], rounds=8)


class Film:
    """Both animals at any moment."""

    def __init__(self, fix=None):
        kl, kw = keys()
        self.scores = {"a": hk.Score(L, kl, PATH_L, LAG_L), "b": hk.Score(W, kw, PATH_W, LAG_W)}
        r, q = feet_rows()
        self.feet = {"a": hk.Feet(L, r), "b": hk.Feet(W, q)}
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
        out = {}
        for who, act, ex, tb in (("b", W, extra_w, "waist"), ("a", L, extra_l, "body")):
            sc, ft = self.scores[who], self.feet[who]
            pl = tuple(hk.stage_line(sc.path, t))
            p = sc.pose(t, pl, ex(t))
            hk.add(p, tb, position=[0.0, jump(t, who) / act.size, 0.0])
            if (who, tb, "p") in c:
                hk.add(p, tb, position=c[(who, tb, "p")])
            if who == "a":
                lock(p, pl, *out["b"], env(t, 5.24, 5.44, 9.45, 9.75))
            trunk = [(b, v) for (w, b, k), v in c.items() if w == who and k == "r" and not b.startswith("leg_")]
            for b, v in trunk:
                if b == "hips":
                    hk.add(p, b, rotation=v)
            ft.put(t, p, pl, other=(W, *out["b"]) if who == "a" else None, notes=self.notes)
            for b, v in trunk:
                if b != "hips":
                    hk.add(p, b, rotation=v)
            for (w, b, k), v in c.items():
                if w == who and b.startswith("leg_") and k == "r":
                    f = 1.0 - ft.down(t, b[4:6])
                    if f > 0:
                        hk.add(p, b, rotation=[f * x for x in v])
            if who == "a":
                L.rope(p, pl)
            out[who] = (p, pl)
        return out["a"], out["b"]


NAME = "lioness_warthog_fight"
STILL = "dead_limp"
MID = S(-26, 0, -4)
SPEC = {
    "about": "A lioness takes a warthog by the wrong end: it tows her, turns on her and lifts her off her feet, stands its ground and charges; she lets it run by "
             "under her, takes the scruff and sits, and it will not lie down till a foreleg slides. Made by tools/lioness_warthog_duet.py.",
    "partner": "warthog", "clip_a": "duet_warthog_a", "clip_b": "duet_lioness_b", "size_a": SIZE, "size_b": 1.0, "arena_radius": 90.0, "ground": "bodies",
    "water_ok": False, "entry_clip_a": "ambush_freeze", "entry_clip_b": "kneel_graze", "exit_clip_a": "pant", "exit_clip_b": STILL,
    "soft_bones": ["leg_fl_2", "leg_fr_2", "jaw", "nose", "ear_left", "ear_right", "ear_l", "ear_r", "mane_neck", "mane_back"],
    "beats": [{"t": 1.0, "name": "it looks up", "kind": "event"},
              {"t": 1.8, "name": "one paw on the rump, towed", "kind": "contact", "bone_a": "leg_fr_paw", "bone_b": "hips", "max_gap": 2.5},
              {"t": 2.6, "name": "lifted off her feet", "kind": "event"}, {"t": 3.3, "name": "it stands its ground", "kind": "event"}, {"t": 4.0, "name": "it charges", "kind": "event"},
              {"t": 4.9, "name": "down on its rump, dust", "kind": "contact", "bone_a": "leg_fr_paw", "bone_b": "hips", "max_gap": 2.5},
              {"t": 5.6, "name": "the scruff", "kind": "contact", "bone_a": "jaw", "bone_b": "chest", "max_gap": 2.5}, {"t": 6.95, "name": "the great heave", "kind": "event"},
              {"t": 8.86, "name": "down, dust", "kind": "event"}, {"t": 9.6, "name": "she lets go", "kind": "event"}, {"t": 10.3, "name": "the tail comes down", "kind": "event"}]}


if __name__ == "__main__":
    a = sys.argv[1:]
    if a and a[0] == "keys":                                         # the key poses alone, hers at each time with its nearest: keys 0 8
        kl, kw = keys()
        ts = sorted(kl)[int(a[1]):int(a[2])] if len(a) > 2 and a[1].isdigit() else sorted(kl)
        rows = [(f"{t:.2f}", [(L, *kl[t]), (W, *kw[min(kw, key=lambda u: abs(u - t))])]) for t in ts]
        out = next((v[4:] for v in a if v.startswith("out=")), "duet_keys.png")
        hk.sheet(rows, out, views=[v for v in a if v in hk.lab.VIEWS] or ["side", "three"], cols=6, cell=(320, 220), zoom=46)
    elif a:
        hk.maker_main("lioness_warthog_duet", a)
