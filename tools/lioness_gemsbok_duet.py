"""The lioness and the gemsbok: a duet (2026-12-22, docs/plans/lioness-hunts.md; the way of working docs/plans/hunt-animations.md).

The story, joined from three rival versions. A gemsbok is a table: tall, narrow, a leg at each corner, and it carries two swords. It has
seen her in the grass, and it looks away again: she is not worth turning round for. So she goes, and hangs all of herself on its rump. It
sits a little, and stands. Then it stabs back over its own shoulder and she falls off it. It does not run, not once in the whole piece: it
turns round, without any hurry, and brings the swords to her. She backs away on her belly. It thrusts, and both horns go into the ground,
one on each side of her nose. Nobody moves. And then it cannot get them out. Its swords made it safe, and now they hold it still; and a
table that is nailed at one end can be tipped the narrow way. She understands that before it does. She does the same thing as the first
time, both paws over its back and all her weight, only from the side: it leans, and leans, and goes over like a tree. When its head comes
up once more the swords come up with it; she puts one paw on them.

    python tools/lioness_gemsbok_duet.py keys [from to] [views]           the key poses alone
    python tools/lioness_gemsbok_duet.py sheet A B N [views] [black] ...  (hunt_kit.maker_main says what else)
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
from lioness_warthog_duet import env, face_l, hit, hop, rots, tail, upv, wave, way  # noqa: E402  (small tools, no story)

LEN = 12.8
SIZE = 0.97
L, G = hk.Actor("lioness", SIZE), hk.Actor("gemsbok")
A, B = L, G
S = hk.Line(0.0)
MOUTH = [0.0, 20.0, -31.0]                                          # between her front teeth
TIPS = [0.0, 48.6, -5.5]                                             # between the two horn tips (they stand 4.6 to either side)
P = (-34.0, 0.0)                                                     # where the horns go into the ground (s, n)
DEEP = 1.8                                                           # how deep
YG = 118.0                                                           # the way it faces once its rump has swung round them


# === small tools ========================================================================================================
def turn(yaw, pitch=0.0, roll=0.0):
    """roll +: onto its left side."""
    return S.matrix(way(yaw, pitch), upv(yaw, pitch, roll))


def body(act, p, pl, yaw, pitch=0.0, roll=0.0):
    act.turn_to(p, pl, "body", turn(yaw, pitch, roll))


def base(act):
    p = hk.clip_pose(act.anims, "idle" if act is L else "animation.gemsbok.idle", 0.0)
    p.pop("root", None)
    p["body"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
    if act is G:
        for s in act.seg.values():
            for b in s:
                p[b] = {"rotation": [0.0] * 3}
    return p


BENT = {("L", "f"): (8, -14, 6), ("L", "b"): (-22, 34, -14, 0), ("G", "f"): (0, 4, 0), ("G", "b"): (-6, 14, -8, 0)}
SAT = (-64, 78, -52, 0)                                               # a hind leg folded under a low rump


def limb(act, p, tag, *v):
    rots(p, **{b: r if isinstance(r, tuple) else (r, 0, 0) for b, r in zip(act.seg[tag], v)})


def foot(act, p, pl, tag, s, n, up=0.0, toe=0.0, yaw=0.0, bent=None, level=1.0):
    limb(act, p, tag, *(bent or BENT[("L" if act is L else "G", tag[0])]))
    return act.steer(p, pl, tag, S(s, act.home[tag][1] * act.size + up, n), level, toe, yaw, rounds=30)


def stand(act, p, pl, tag, h, yaw, f, n, **kw):
    """A foot f px before the point h (s, n) and n to its left, as it faces."""
    a, b = way(yaw), way(yaw + 90)
    foot(act, p, pl, tag, h[0] + a[0] * f + b[0] * n, h[1] + a[2] * f + b[2] * n, **kw)


def palm(p, pl, tag, other, bone, q, sole, bent=(-50, -20, 10)):
    """A paw laid pads down on its hide."""
    limb(L, p, tag, *bent)
    f, st = hk.Feet(L, {}), (0, 0, "hide", bone, q, {"sole": sole})
    for _ in range(3):
        L.steer(p, pl, tag, G.point(*other, bone, q), rounds=20)
        f.palm(p, pl, tag, st, (G, *other), 1.0)


def spot(act, got, bone, q=None):
    return S.of(act.point(*got, bone, q))


def moved(got, ds, dn=0.0, dy=0.0):
    p, pl = got
    d = S.way((ds, 0.0, dn))
    p = hk.copy_pose(p)
    if dy:
        hk.add(p, "body", position=[0.0, dy / (SIZE if "tail_1" in p else 1.0), 0.0])
    return p, (pl[0] + d[0], pl[1] + d[2], pl[2])


def tail_g(p, lift=0.0, side=0.0, curl=0.0):
    """Its tail: lift 0 hanging .. 90 straight out behind."""
    rots(p, tail_base=(lift, 0, side), tail_mid=(curl, 0, side * 0.4), tail_tip=(curl, 0, side * 0.3))


def face_g(p, ears=(0, 0), droop=(0, 0), jaw=0.0, lid=0.0, eye=1.0):
    """ears (left, right): turned back (+) or forward (-); droop: hanging down; lid 1 shut; eye: the pupil's size."""
    rots(p, ear_l=(0, -ears[0], -droop[0]), ear_r=(0, ears[1], droop[1]), jaw=(jaw, 0, 0))
    for s in "lr":
        p[f"lid_{s}"] = {"position": [0.0, -0.58 * lid, 0.0]}
        p[f"pupil_{s}"] = {"scale": [1.0, eye, eye]}


def hooves(p, pl, yaw, rows, c=None):
    """rows {tag: (f, n, kw)}: hooves f before and n left of the point under its trunk's middle, as it faces."""
    c = c or spot(G, (p, pl), "body")
    for tag, (f, n, kw) in rows.items():
        stand(G, p, pl, tag, (c[0], c[2]), yaw, f, n, **kw)


FOUR = {"fl": (8.6, 3.2, {}), "fr": (7.0, -3.2, {}), "bl": (-9.6, 3.3, {}), "br": (-12.0, -3.3, {})}


def horns(p, pl, yaw, down, roll=0.0):
    """Turns its head so the horns point along yaw, that many degrees down (they stand 120 degrees over the way it faces)."""
    G.turn_to(p, pl, "head", turn(yaw, -down - 120.0, roll))


def nailed(p, pl, yaw, down, roll=0.0, high=17.4):
    """The horns in the ground at the same place, whatever the body does: the neck gives until the trunk is so high."""
    def pin(q):
        horns(q, pl, yaw, down, roll)
        G.put(q, pl, "head", TIPS, S(P[0], -DEEP, P[1]))
        return spot(G, (q, pl), "body")[1]
    n0, best = p["neck_base"]["rotation"][0], None
    for d in range(-40, 41, 2):
        p["neck_base"]["rotation"][0] = n0 + d
        e = abs(pin(p) - high) + 0.02 * abs(d)
        if best is None or e < best[0]:
            best = (e, n0 + d)
    p["neck_base"]["rotation"][0] = best[1]
    pin(p)


# === the gemsbok's key poses =============================================================================================
def g_idle(t=0.0):
    return hk.clip_pose(G.anims, "animation.gemsbok.idle", t), S.place(0, 0, 0)


def g_look(k=1.0):
    """Its head comes round over its left shoulder. Not one hoof."""
    p, pl = g_idle()
    rots(p, chest=(-2 * k, 7 * k, 0), neck_base=(-6 * k, 34 * k, 0), neck_mid=(-6 * k, 38 * k, 0), head=(6 * k, 44 * k, 0))
    face_g(p, (-22 * k, -22 * k))
    tail_g(p, 4, 12 * k)
    return p, pl


def g_away():
    """And away again, the chin a little higher than before. One ear stays on her."""
    p, pl = g_idle()
    rots(p, chest=(-3, 0, 0), neck_base=(-12, -8, 0), neck_mid=(-8, -6, 0), head=(-6, -6, 0))
    face_g(p, (74, 6), lid=0.35)
    tail_g(p, 10, -22, 8)
    return p, pl


def g_hang(low=1.0):
    """All her weight hangs on one end. The hind legs fold; the front stands. low: how far it sinks."""
    pl = S.place(0, 0, 0)
    p = base(G)
    body(G, p, pl, 0, 3 + 15 * low)
    rots(p, chest=(12 * low, 0, 0), hips=(-17 * low, 0, 0), neck_base=(-10, 6, 0), neck_mid=(-6, 8, 0), head=(-10, 12, 0))
    G.put(p, pl, "body", None, S(2 * low, 19.0 - 2.0 * low, 0))
    foot(G, p, pl, "bl", -5, 3.4, bent=(-30, 50, -40, 0))
    foot(G, p, pl, "br", -9, -3.6, bent=(-20, 45, -40, 0))
    foot(G, p, pl, "fl", 14.0, 3.4)
    foot(G, p, pl, "fr", 11.0, -3.6)
    face_g(p, (60, 74), jaw=6, eye=1.2)
    tail_g(p, 6, 60, 10)
    return p, pl


def g_swords():
    """It does not run. It stabs back over its own shoulder."""
    pl = S.place(0, 0, 0)
    p = base(G)
    body(G, p, pl, 0, 6)
    rots(p, chest=(-4, 0, 0), hips=(-6, 0, 0), neck_base=(-30, -4, 0), neck_mid=(-14, -4, 0))
    G.put(p, pl, "body", None, S(1, 18.6, 0))
    G.turn_to(p, pl, "head", turn(-5, 63))
    foot(G, p, pl, "bl", -7, 3.4)
    foot(G, p, pl, "br", -11, -3.6)
    foot(G, p, pl, "fl", 13, 3.4)
    foot(G, p, pl, "fr", 10, -3.6)
    face_g(p, (82, 82), jaw=14)
    tail_g(p, 40, -40, 10)
    return p, pl


def g_turn(yaw, head=0.0, high=1.0, s=0.0):
    """Coming round, unhurried, the swords straight up. head: how far it looks on ahead of its own turn."""
    pl = S.place(s, 0, yaw)
    p = base(G)
    body(G, p, pl, yaw, 2)
    rots(p, chest=(-2, 0.25 * head, 0), hips=(0, -0.25 * head, 0), neck_base=(-12 * high, 0.35 * head, 0), neck_mid=(-8 * high, 0.3 * head, 0), head=(16 * high, 0.35 * head, 0))
    G.put(p, pl, "body", None, S(s, 19.2, 0))
    hooves(p, pl, yaw, FOUR)
    face_g(p, (18, 18), lid=0.25)
    tail_g(p, 14, -26 if yaw < 90 else 20, 6)
    return p, pl


def g_aim(k=1.0):
    """It has her in front of it. The head goes down, and the swords come down with it."""
    pl = S.place(1, 0, 180)
    p = base(G)
    body(G, p, pl, 180, -3 * k)
    rots(p, chest=(2 * k, 0, 0), hips=(-3 * k, 0, 0), neck_base=(18 * k, 0, 0), neck_mid=(20 * k, 4 * k, 0), head=(20 * k, 4 * k, 0))
    G.put(p, pl, "body", None, S(3 + 1.5 * k, 18.8 - 0.8 * k, 0))
    foot(G, p, pl, "fl", -7.0, -3.4)
    foot(G, p, pl, "fr", -4.5, 3.4)
    foot(G, p, pl, "bl", 12, -3.4)
    foot(G, p, pl, "br", 15, 3.6)
    face_g(p, (80, 80), jaw=4)
    tail_g(p, 34, 16, 4)
    return p, pl


def g_nailed(tug=0.0, sad=0.0, twist=0.0):
    """The whole of it behind the thrust, and the horns go into the ground, one each side of her nose. tug: it pulls, and they stay."""
    pl = S.place(-4, 0, 180)
    p = base(G)
    body(G, p, pl, 180, -20 + 9 * tug)
    rots(p, chest=(8 - 16 * tug, 0, 0), hips=(-4 - 17 * tug, 0, 0), neck_base=(58 - 14 * tug, 0, 0), neck_mid=(20 - 12 * tug, 0, 0))
    nailed(p, pl, 180 + 0.5 * twist, 42 - 9 * tug, twist, high=17.4 - 1.8 * tug)
    for tag, s, n, kw in (("fl", -14.0 + 2.5 * min(1, tug), -3.8, dict(bent=(-30, 40, 0))), ("fr", -8.0 + 1.5 * min(1, tug), 3.8, dict(bent=(-20, 50, 0))), ("bl", 11.0, -3.4, {}), ("br", 14.5, 3.6, dict(toe=-16, up=0.4))):
        foot(G, p, pl, tag, s, n, **kw)
    face_g(p, (82 - 60 * sad, 82 - 100 * sad), jaw=6 + 6 * tug, eye=1.0 + 0.5 * sad)
    tail_g(p, 62 - 30 * sad, 12, -8)
    return p, pl


def g_gate(yaw, lift=0.0):
    """It hauls and the horns stay, so its rump goes round them like a gate on its hinge."""
    k = (180.0 - yaw) / (180.0 - YG)
    pl = S.place(P[0] + 30 * math.cos(math.radians(yaw - 180)), 30 * math.sin(math.radians(yaw - 180)), yaw)
    p = base(G)
    body(G, p, pl, yaw, -8, 5 * k)
    rots(p, chest=(-4, 10 * k, 0), hips=(-10, -8 * k, 0), neck_base=(50, 14 * k, 0), neck_mid=(16, 8 * k, 0))
    nailed(p, pl, 180 - 20 * k, 38, high=17.2 + lift)
    hooves(p, pl, yaw, {"fl": (13, 4.0, dict(bent=(-20, 20, 0))), "fr": (16, -4.5, dict(bent=(-20, 10, 0))),
                        "bl": (-10, 7.0, dict(bent=(-20, 34, -26, 0))), "br": (-5, -2.0, dict(toe=10, bent=(-30, 40, -30, 0)))})
    face_g(p, (30, 10), jaw=12, eye=1.4)
    tail_g(p, 22, -34, 4)
    return p, pl


def g_tree(roll=34.0, high=16.6, fright=1.0):
    """Tall and narrow, nailed at the front, and all of her on one side of it: the far hooves leave the ground."""
    k = hk.clamp(roll / 34.0)
    stood = spot(G, g_gate(YG), "body")
    pl = S.place(stood[0], stood[2], YG)
    p = base(G)
    body(G, p, pl, YG, -8, 5 + (roll - 5) if roll > 5 else roll)
    rots(p, chest=(0, 6, 0), hips=(-6, -6, 5 * k), neck_base=(50, 14, 6 * k), neck_mid=(16, 8, 6 * k))
    nailed(p, pl, 160, 38 + 2 * k, -4 * k, high=high)
    near = {"fl": (13, 4.0, dict(bent=(-20, 20, 0))), "bl": (-10, 7.0, dict(bent=(-20, 24, -16, 0)))}
    hooves(p, pl, YG, near, stood)                                   # (the near ones have not moved: they are the hinge)
    if roll > 8:
        limb(G, p, "fr", (-46, 0, -16 * k), 76, 20)
        limb(G, p, "br", (-40, 0, -20 * k), 50, -36, 20)
    else:
        hooves(p, pl, YG, {"fr": (16, -4.5, dict(bent=(-20, 10, 0))), "br": (-5, -2.0, dict(bent=(-30, 40, -30, 0)))}, stood)
    face_g(p, (10 - 30 * k, 30 - 50 * k), (12 * k, 0), jaw=16 * k, eye=1.0 + 0.5 * fright)
    tail_g(p, 30, 50 * k, 10)
    return p, pl


NOSE_YAW = 138.0                                                     # and the way its nose points then
SINK = -18.0
YD = 112.0                                                           # the way it lies


def g_timber(roll=60.0, down=16.0, turned=20.0):
    """Slowly, slowly, and then all at once. The two near hooves have not moved: the whole of it goes round them, and they are
    still where they stood when it lies. down: how far the horns still point into the ground they came out of."""
    c = spot(G, g_gate(YG), "body")
    side = way(YG + 90)
    a = math.radians(roll - 17.0)
    n, y = 5.0 + 17.0 * math.sin(a), 17.0 * math.cos(a)
    k = hk.clamp((roll - 42.0) / 45.0)
    at = (c[0] + side[0] * n, c[2] + side[2] * n)
    yaw = YG + (YD - YG) * k
    pl = S.place(*at, yaw)
    p = base(G)
    body(G, p, pl, yaw, -7 * (1 - k), roll)
    rots(p, chest=(0, 4, 0), hips=(-5, -4, 0), neck_base=(48, 12 * (1 - k), 0), neck_mid=(12, 8 * (1 - k), 0))
    G.put(p, pl, "body", None, S(at[0], y, at[1]))
    horns(p, pl, 160 + 4 * k, down, turned)
    hooves(p, pl, YG, {"fl": (13, 4.0, dict(bent=(-20, 20, 0), level=1 - k)), "bl": (-10, 7.0, dict(bent=(-20, 24, -16, 0), level=1 - k))}, c)
    limb(G, p, "fr", (-40 - 8 * k, 0, -14), 66, 28)
    limb(G, p, "br", (-30 + 34 * k, 0, -18), 44 - 22 * k, -30 + 16 * k, 20)
    face_g(p, (-20, -20), jaw=20, eye=1.5)
    tail_g(p, 40, 34, 14)
    return p, pl


def g_lying(lift=0.0, limp=0.0, fold=1.0):
    """On its left side with its back to her, the head thrown back so the swords lie along its own spine. lift: the head comes up once
    more, and they come up with it. fold: how far the upper legs have come down."""
    c = spot(G, g_gate(YG), "body")
    side = way(YG + 90)
    at = (c[0] + side[0] * 21, c[2] + side[2] * 21)
    pl = S.place(*at, YD)
    p = base(G)
    body(G, p, pl, YD, 0, 87)
    rots(p, chest=(0, 0, 0), hips=(-4, 0, 0), neck_base=(44, 0, 0), neck_mid=(4, 0, 0), head=(0, 0, 0))
    G.put(p, pl, "body", None, S(at[0], 6, at[1]))
    G.drop(p, pl, sink=0.3, only=("body", "chest", "hips", "bl_thigh", "fl_upper"))
    rots(p, chest=(0, 8 * lift, 0), neck_base=(44 - 4 * lift, 26 * lift, 0), neck_mid=(4, 20 * lift, 0))
    G.turn_to(p, pl, "head", turn(NOSE_YAW - 8 * lift, -3 + 16 * lift, 95 - 30 * lift))
    limb(G, p, "fl", -14 - 10 * lift, 40, 30)
    limb(G, p, "fr", (-24 - 20 * (1 - fold), 0, SINK * fold), 60 - 10 * (1 - fold), 40)
    limb(G, p, "bl", 9 + 8 * lift, 6, -10, 14)
    limb(G, p, "br", (-22 + 20 * (1 - fold), 0, SINK * fold), 40 - 20 * (1 - fold), -30 + 10 * (1 - fold), 14)
    face_g(p, (20 + 60 * lift, 10 + 60 * lift), (30 * limp, 20 * limp), jaw=6 + 6 * lift, lid=limp, eye=1.3 - 0.3 * limp)
    tail_g(p, 10 + 20 * lift, 10, 0)
    return p, pl


# === the lioness's key poses =============================================================================================
def l_flat():
    return hk.clip_pose(L.anims, "ambush_freeze", 0.0), S.place(-53, 5, -4)


def _flat_foot(tag, fwd=0.0, side=0.0):
    p, pl = l_flat()
    v = L.local(p, L.seg[tag][-1])
    a = S.of(L.to_stage(pl, [v[0] + side, v[1], v[2] - fwd]))
    return a[0], a[2]


def l_sink():
    """It is looking straight at her. She is grass."""
    p, pl = l_flat()
    p.pop("root", None)
    hk.add(p, "body", rotation=[1, 0, 0], position=[0, -1.7, 1.0])
    hk.add(p, "neck", rotation=[10, 0, 0])
    hk.add(p, "head", rotation=[-8, 0, 0])
    face_l(p, 0, 0.8, 0.0, -0.8, 1.5)
    for tag in L.seg:
        foot(L, p, pl, tag, *_flat_foot(tag))
    return p, pl


def l_coil():
    p, pl = l_flat()
    p.pop("root", None)
    hk.add(p, "body", rotation=[4, 0, 0], position=[0, -1.4, 2.4])
    rots(p, chest=(13, 0, -2), waist=(-3, 0, 0), hips=(-12, 0, 3), neck=(12, 0, 0), head=(-28, 0, 0))
    face_l(p, 0, 0.3, 0.25, 0.6, 1.25)
    for tag, f, sd in (("fl", -1.0, 0.5), ("fr", 1.5, -0.5), ("bl", 2.0, 0.0), ("br", -1.0, 0.0)):
        foot(L, p, pl, tag, *_flat_foot(tag, f, sd))
    tail(p, (30, 6, 0), (0, 6, 0), (-8, 8, 0), (-14, 8, 0), (-20, 8, 0))
    return p, pl


def l_rush():
    """One long bound, low."""
    pl = S.place(-42, 3, -2)
    p = base(L)
    body(L, p, pl, -2, 4)
    rots(p, chest=(2, 0, 0), waist=(-2, 0, 0), hips=(6, 0, 0), neck=(8, 0, 0), head=(-6, 0, 0))
    L.put(p, pl, "body", None, S(-42, 14.5, 3))
    foot(L, p, pl, "bl", -64, 8, toe=-34, up=1.0, bent=(30, 10, -8, 0))
    foot(L, p, pl, "br", -59, -2, toe=-30, up=1.0, bent=(30, 10, -8, 0))
    limb(L, p, "fl", (-64, 0, -4), -24, 30)
    limb(L, p, "fr", (-44, 0, 4), -50, 50)
    face_l(p, 8, 0.9, 0.35, 1, 1.2)
    tail(p, (40, 0, 0), (20, -4, 0), (4, -6, 0), (-6, -8, 0), (-10, -8, 0))
    return p, pl


HIDE_L = ("hips", [2.0, 25.4, 10.0], [0, 1, 0])
HIDE_R = ("hips", [-2.6, 25.6, 6.5], [0, 1, 0])


def rear_l(pl, h, yaw, pitch, chest=(0, 0, 0), waist=(0, 0, 0), hips=(0, 0, 0), neck=(0, 0, 0), head=(0, 0, 0), roll=0.0, bl=(4, 5), br=(-5, -5), kb=None, kr=None):
    """Her up on her hind legs with her hips at h (s, y, n)."""
    p = base(L)
    body(L, p, pl, yaw, pitch, roll)
    rots(p, chest=chest, waist=waist, hips=hips, neck=neck, head=head)
    L.put(p, pl, "hips", None, S(*h))
    stand(L, p, pl, "bl", (h[0], h[2]), yaw, *bl, **(kb or {}))
    stand(L, p, pl, "br", (h[0], h[2]), yaw, *br, **(kr or {}))
    return p


def l_up():
    """Both paws arrive on top of its rump."""
    g = g_hang(0.0)
    pl = S.place(-26, 1, 0)
    p = rear_l(pl, (-31, 14.5, 1), 0, 36, chest=(-6, 0, 3), waist=(-2, 0, 0), hips=(0, 0, 0), neck=(2, 0, 0), head=(26, 2, 0), bl=(-2, 6), br=(-10, -5), kr=dict(toe=-24, up=0.6))
    palm(p, pl, "fl", g, *HIDE_L, bent=(-90, -10, 20))
    palm(p, pl, "fr", g, *HIDE_R, bent=(-100, 0, 20))
    face_l(p, 18, 0.8, 0.1, 1.0, 1.2)
    tail(p, (44, 4, 0), (14, 8, 0), (0, 10, 0), (-10, 10, 0), (-16, 8, 0))
    return p, pl


def l_hang(low=1.0):
    """Long and low behind it, both arms over the top, her seat nearly on the ground."""
    g = g_hang(low)
    pl = S.place(-26, 1, 0)
    p = rear_l(pl, (-32, 9.0 + 2.5 * (1 - low), 1), 2, 34, chest=(-6, 0, 3), waist=(-4, 0, 0), hips=(-16, 0, 0), neck=(4, 0, 0), head=(26, 4, 0),
               bl=(13, 6), br=(8, -6), kb=dict(bent=SAT), kr=dict(bent=SAT))
    palm(p, pl, "fl", g, *HIDE_L, bent=(-90, -10, 20))
    palm(p, pl, "fr", g, *HIDE_R, bent=(-100, 0, 20))
    face_l(p, 16, 0.8, 0.5 * low, 1.0)
    tail(p, (30, 8, 0), (10, 12, 0), (0, 14, 0), (-10, 12, 0), (-16, 8, 0))
    return p, pl


def l_off(tip=0.0):
    """Her arms are snatched off it, her chin is up out of the way, and she tips back over her own heels."""
    pl = S.place(-28 - 4 * tip, 1, 0)
    p = rear_l(pl, (-34 - 3 * tip, 13.0 - 2.5 * tip, 2), 4, 57 - 6 * tip, chest=(-10, 6, 0), waist=(-4, 0, 0), hips=(-8, 0, 0), neck=(-2, 14, 0), head=(34, 8, 12),
               bl=(7 + 2 * tip, 6), br=(-5 + 8 * tip, -5))
    limb(L, p, "fl", (12, 0, -14), -52, 84)
    limb(L, p, "fr", (40, 0, 6), -84, 78)
    face_l(p, 20, 1, -0.15, -1, 1.5)
    tail(p, (50, 10, 0), (14, 14, 0), (0, 16, 0), (-10, 14, 0), (-16, 10, 0))
    return p, pl


def l_seat(look=0.0, back=0.0, y=8.4):
    """Sat down hard on her own tail end, one paw still up; it is turning round, and she looks up at what it brings."""
    pl = S.place(-38 - back, 1, 2)
    p = rear_l(pl, (-45 - back, y, 2), 4, 30, chest=(2, 0, 0), waist=(-4, 0, 0), hips=(-16, 0, 0), neck=(-4, 4 * look, 0), head=(18 - 10 * look, 6 * look, 6 * look),
               bl=(13, 6), br=(9, -7), kb=dict(bent=SAT), kr=dict(bent=SAT))
    foot(L, p, pl, "fr", -24.0 - back, -4, bent=(-20, -6, 6))
    limb(L, p, "fl", (-26, 0, -4), -60, 50)
    face_l(p, 8, 0.6, -0.15, -1, 1.5)
    tail(p, (62, 8, 0), (16, 12, 0), (0, 14, 0), (-10, 12, 0), (-16, 8, 0))
    return p, pl


def l_low(s=-55.0, y=9.6, flat=0.0):
    """Backing off on her belly, her eyes on the points. s: where her trunk is."""
    pl = S.place(s + 1, 0, 0)
    p = base(L)
    body(L, p, pl, 0, -4 - 13 * flat)
    rots(p, chest=(2, 0, 0), waist=(-4, 0, 0), hips=(-8 + 2 * flat, 0, 0), neck=(4 + 2 * flat, 0, 0), head=(-4 + 8 * flat, 0, 0))
    L.put(p, pl, "body", None, S(s, y, 0))
    foot(L, p, pl, "fl", s + 11.5, 8.5, bent=(24, -96, 60))
    foot(L, p, pl, "fr", s + 7.5, -8.5, bent=(30, -96, 60))
    foot(L, p, pl, "bl", s - 11.5, 5)
    foot(L, p, pl, "br", s - 17.5, -5)
    face_l(p, 10 - 10 * flat, 1, -0.1 * flat, 0.4 - 1.4 * flat, 1.3 + 0.2 * flat)
    tail(p, (30 + 16 * flat, 8, 0), (14, 10, 0), (4, 12, 0), (-6, 12, 0), (-14, 10, 0))
    return p, pl


NEAR = P[0] - 22.5                                                   # her trunk, with her chin between the horns


def l_nailed(idea=0.0, shut=0.0, at=0.0, back=0.0, y=9.2):
    """Her chin in the dust between them, her seat still up from the braking. shut: her whole face is screwed up. at: which one she
    looks at (+ left, - right). back: her weight goes to her hind legs. idea: her ears come up. It is stuck."""
    p, pl = l_low(NEAR - back, y, 1.0)
    face_l(p, 6 * shut, 1 - idea, 0.95 * shut, -1 + 1.2 * idea + 0.6 * shut, 1.5 - 0.2 * idea)
    hk.add(p, "chest", rotation=[3 * shut, 0, 0])
    hk.add(p, "neck", rotation=[6 * shut, 5 * at, 0])
    hk.add(p, "head", rotation=[2 * idea - 4 * shut, 9 * at, 10 * idea - 3 * at])
    return p, pl


def l_out():
    """Her chin comes out from between them, backward, and the first foot already goes to the side."""
    s = NEAR - 9
    pl = S.place(s + 1, -4, 4)
    p = base(L)
    body(L, p, pl, 6, 1)
    rots(p, chest=(4, 6, 0), waist=(-4, 0, 0), hips=(-8, -6, 0), neck=(4, 4, 0), head=(0, 4, 0))
    L.put(p, pl, "body", None, S(s, 11.0, -4))
    foot(L, p, pl, "fl", s + 13, 1)
    foot(L, p, pl, "fr", s + 10, -11, up=2.0)
    foot(L, p, pl, "bl", s - 12, 2)
    foot(L, p, pl, "br", s - 17, -9)
    face_l(p, 4, 0.0, 0.0, 0.5, 1.3)
    tail(p, (30, -10, 0), (14, -14, 0), (2, -14, 0), (-8, -12, 0), (-14, -8, 0))
    return p, pl


def l_round(at, yaw, bend, y=11.0):
    """Round to its side, low and quick, her head already where she is going."""
    pl = S.place(at[0], at[1], yaw)
    p = base(L)
    body(L, p, pl, yaw, 1)
    rots(p, chest=(4, bend, 0), waist=(-4, 0.4 * bend, 0), hips=(-8, -0.6 * bend, 0), neck=(4, bend, 0), head=(0, bend, 0))
    L.put(p, pl, "body", None, S(at[0], y, at[1]))
    for tag, f, n in (("fl", 13, 4.5), ("fr", 11, -4.5), ("bl", -12, 5), ("br", -16, -5)):
        stand(L, p, pl, tag, at, yaw, f, n)
    face_l(p, 4, 0.2, 0.1, 0.6, 1.25)
    tail(p, (36, -0.8 * bend, 0), (14, -bend, 0), (2, -bend, 0), (-8, -0.8 * bend, 0), (-14, -0.4 * bend, 0))
    return p, pl


def flank(f=0.0, back=0.0):
    """Where she works from: the point under her hips, back px from its flank and f along it."""
    c = spot(G, g_gate(YG), "hips", [0, 20, 7])
    d, a = way(YG - 90), way(YG)
    return c[0] - back * d[0] + f * a[0], c[2] - back * d[2] + f * a[2]


def l_side():
    """Round to its side, where there are no swords any more; gathered to go up."""
    yaw = YG - 90 - 6
    h = flank(2, 40)
    d = way(yaw)
    pl = S.place(h[0] + 7 * d[0], h[1] + 7 * d[2], yaw)
    p = base(L)
    body(L, p, pl, yaw, 3)
    rots(p, chest=(8, 0, 0), waist=(-6, 0, 0), hips=(-14, 0, 0), neck=(4, 4, 0), head=(-4, 6, 0))
    L.put(p, pl, "hips", None, S(h[0], 9.5, h[1]))
    stand(L, p, pl, "bl", h, yaw, 3, 6)
    stand(L, p, pl, "br", h, yaw, -3, -6)
    stand(L, p, pl, "fl", h, yaw, 19, 5)
    stand(L, p, pl, "fr", h, yaw, 24, -5, up=2.4, toe=-20, bent=(-30, -40, 30))
    face_l(p, 6, 0.0, 0.0, 0.8, 1.3)
    tail(p, (40, -14, 0), (16, -18, 0), (4, -18, 0), (-8, -14, 0), (-14, -8, 0))
    return p, pl


BACK_L = ("hips", [-2.2, 25.0, 7.0], [-0.4, 1, 0])
BACK_R = ("hips", [-1.0, 25.8, 1.6], [-0.4, 1, 0])


def l_tree(g, back=25.5, y=9.6, pitch=41, squint=0.3, stood=False, pull=0.0, feet=0.0):
    """Both paws over the top of its back, and she sits down. pull: her back rounds and her chin goes in. feet: they are that far
    behind where they would be under her."""
    yaw = YG - 90
    d = way(yaw)
    h = flank(0, back)
    h = (h[0], y, h[1])
    pl = S.place(h[0] + 6 * d[0], h[2] + 6 * d[2], yaw)
    k = {} if stood else dict(bent=SAT)
    p = rear_l(pl, h, yaw, pitch, chest=(-6 + 9 * pull, 0, 0), waist=(-4 + 7 * pull, 0, 0), hips=(-14 - 6 * pull if not stood else -4, 0, 0), neck=(4 + 6 * pull, 6, 0), head=(26 + 4 * pull, 10, 0),
               bl=(12 - feet, 6) if not stood else (2, 6), br=(6 - feet, -6) if not stood else (-6, -6), kb=k, kr=k)
    palm(p, pl, "fl", g, *BACK_L, bent=(-90, -10, 20))
    palm(p, pl, "fr", g, *BACK_R, bent=(-100, 0, 20))
    face_l(p, 14, 0.7, squint, 1.0)
    tail(p, (34, 10, 0), (10, 14, 0), (0, 16, 0), (-10, 14, 0), (-16, 10, 0))
    return p, pl


def l_rest(at=None):
    """Exactly her panting clip, so the game can go straight on."""
    p = hk.clip_pose(L.anims, "pant", 0.0)
    p.pop("root", None)
    return p, at or S.place(-69, -36, 24)


PIN = ("horns", [2.6, 42.0, -9.6], [0.0, 0.0, 1.0])                  # half way up the upper sword, on its back edge


OVER = (-75.0, -39.0)                                                # her hips, when she stands behind its back


def l_over(g, paw=0.0, bite=0.0, away=0.0, y=11.8):
    """She stands behind its back, the swords between them. paw: 1 it lies on them, 0 held over them. bite: her head goes over them
    to the neck. away: she draws back from the points."""
    yaw = 24
    d = way(yaw)
    h = (OVER[0] + (6 * bite - 3 * away) * d[0], OVER[1] + (6 * bite - 3 * away) * d[2])
    pl = S.place(h[0] + 8 * d[0], h[1] + 8 * d[2], yaw)
    p = base(L)
    body(L, p, pl, yaw, 3 - 17 * bite + 12 * away)
    rots(p, chest=(4 + 2 * bite, 0, 0), waist=(-4, 0, 0), hips=(-8 - 6 * away, 0, 0), neck=(8 - 4 * bite - 20 * away, 0, 0), head=(-2 + 16 * away, 0, 0))
    L.put(p, pl, "hips", None, S(h[0], y - 0.5 * bite - 1.5 * away, h[1]))
    stand(L, p, pl, "bl", OVER, yaw, 4, 6)
    stand(L, p, pl, "br", OVER, yaw, -5, -5)
    stand(L, p, pl, "fr", OVER, yaw, 21, -7)
    if paw >= 1.0:
        palm(p, pl, "fl", g, *PIN, bent=(-40, -20, 10))
    else:
        limb(L, p, "fl", (-56, 0, -4), -36, 40)
    if bite:
        at = G.point(*g, "neck_mid", NAPE)
        face = turn(yaw + 10, -20, 12)
        for _ in range(4):
            L.turn_to(p, pl, "head", face)
            L.reach(p, pl, "head", MOUTH, at, [("neck", "rotation", 0, 1.0, 50), ("neck", "rotation", 1, 1.0, 40), ("chest", "rotation", 0, 0.4, 16), ("chest", "rotation", 1, 0.4, 16)], rounds=8)
        L.turn_to(p, pl, "head", face)
    face_l(p, 22 if bite else 12 + 10 * away, 0.8 + 0.2 * away, 0.6 * bite, 0.9)
    tail(p, (30, 10, 0), (10, 14, 0), (0, 16, 0), (-8, 14, 0), (-12, 10, 0))
    return p, pl


KEYS_L, KEYS_G = {}, {}


@lru_cache(None)
def keys():
    if not KEYS_L:
        for mine, got in zip((KEYS_L, KEYS_G), hk.remembered(__file__, _keys)):
            mine.update(got)
    return KEYS_L, KEYS_G


def l_half():
    """On the way down: her elbows have it, the hips have not decided yet."""
    p, pl = l_rest()
    h = spot(L, (p, pl), "hips")
    hk.add(p, "body", rotation=[13, 0, 0])
    L.put(p, pl, "hips", None, S(h[0], h[1] + 3.4, h[2]))
    hk.add(p, "hips", rotation=[-6, 0, 0])
    hk.add(p, "neck", rotation=[-6, 0, 0])
    return p, pl


def _keys():
    kg = {
        0.0: g_idle(), 0.44: g_idle(0.44), 0.74: g_look(), 1.30: g_look(0.97), 1.64: g_away(), 2.12: g_away(),
        2.25: g_hang(0.05), 2.41: g_hang(1.2), 2.53: g_hang(0.9), 2.63: g_hang(1.2), 2.76: g_hang(0.75), 2.90: g_hang(1.12), 3.06: g_hang(0.8), 3.20: g_swords(), 3.42: g_swords(),
        # (its eye first, then its neck, and its hooves last; half way round it stops being a turn and is a picture, and goes on)
        3.60: g_turn(3, 78), 3.74: g_turn(10, 88), 3.96: g_turn(54, 52), 4.14: g_turn(86, 20), 4.32: g_turn(92, 14), 4.60: g_turn(146, 24), 4.84: g_turn(178, 4), 5.08: g_aim(), 5.34: g_aim(), 5.44: g_aim(0.72),
        5.57: g_nailed(), 5.94: g_nailed(-0.08), 6.03: g_nailed(1.0, 0.3), 6.13: g_nailed(0.12, 0.4), 6.36: g_nailed(0.0, 0.5), 6.44: g_nailed(0.55, 0.7, 9), 6.54: g_nailed(0.45, 0.8, -9), 6.62: g_nailed(0.1, 0.9), 6.76: g_nailed(1.25, 0.9), 6.90: g_nailed(0.7, 1.0),
        7.08: g_gate(168), 7.36: g_gate(146, 0.6), 7.62: g_gate(126), 7.80: g_gate(YG), 7.98: g_gate(YG),
        # (three pulls, no two alike: one it takes back, one it holds, one that does not stop)
        8.14: g_tree(1.0, 16.0, 0.4), 8.26: g_tree(4), 8.37: g_tree(13), 8.46: g_tree(8.5), 8.57: g_tree(22), 8.67: g_tree(19.5), 8.82: g_tree(31), 8.95: g_tree(41), 9.06: g_timber(52, 26, 2), 9.17: g_timber(66, 12, 26), 9.25: g_timber(77, 2, 52),
        9.31: g_lying(0.2, 0, -0.1), 9.39: g_lying(0, 0, -0.5), 9.52: g_lying(0.08, 0, 0.35),
        9.72: g_lying(1.0, 0, 0.1), 9.84: g_lying(1.0, 0, 0.3), 9.94: g_lying(0, 0, 0.5), 10.06: g_lying(0, 0, 0.6), 10.20: g_lying(0.32, 0, 0.5), 10.36: g_lying(0, 0, 0.8),
        11.0: g_lying(0, 0.4, 0.9), 11.5: g_lying(0, 0.9, 1.0), 11.9: g_lying(0, 1.0, 1.0), LEN: g_lying(0, 1.0, 1.0)}
    lie = g_lying()
    kl = {
        0.0: l_flat(), 0.45: l_flat(), 0.80: l_sink(), 1.42: l_sink(), 1.72: l_coil(), 1.94: l_coil(), 2.10: l_rush(), 2.25: l_up(), 2.41: l_hang(1.2), 2.53: l_hang(0.9), 2.63: l_hang(1.2), 2.76: l_hang(0.75), 2.90: l_hang(1.12), 3.06: l_hang(0.8),
        3.22: l_off(), 3.32: l_off(0.7), 3.47: l_seat(0, 0, 7.4), 3.62: l_seat(0.2), 3.78: l_seat(0.5), 3.94: l_seat(0.9, 2.5, 9.0), 4.18: l_low(-48.5, 10.6), 4.44: l_low(-49.5, 9.8), 4.80: l_low(-53.5), 5.08: l_low(NEAR + 0.5, 9.0, 0.3), 5.40: l_low(NEAR + 0.5, 9.0, 0.35),
        5.54: l_nailed(), 5.60: l_nailed(0, 1.0, 0, 2.6, 8.4), 5.80: l_nailed(0, 1.0, 0, 2.2, 8.4), 5.96: l_nailed(0, 0, 0, 1.6, 8.8), 6.08: l_nailed(0, 0, 1.0, 1.4), 6.26: l_nailed(0, 0, 1.0, 1.4), 6.38: l_nailed(0, 0, -1.0, 1.4), 6.56: l_nailed(0.1, 0, -1.0, 1.4),
        6.70: l_nailed(0.9, 0, -0.2, 2.0, 9.6), 6.92: l_nailed(1.0, 0, -0.9, 3.4, 10.2), 7.12: l_out(), 7.36: l_round((-65, -15), -34, -8), 7.60: l_round((-59, -34), -30, 14), 7.84: l_side(), 7.98: l_side(),
        8.14: l_tree(g_tree(1.0, 16.0, 0.4), 24, 13.4, 44, 0.0, True), 8.24: l_tree(g_tree(4), 25, 11.0, 42, 0.2), 8.34: l_tree(g_tree(12), 26.4, 9.0, 37, 0.8, pull=1), 8.45: l_tree(g_tree(8.5), 25.2, 10.2, 42, 0.3), 8.54: l_tree(g_tree(20), 27.2, 8.8, 36, 0.9, pull=1),
        8.66: l_tree(g_tree(19.5), 26.6, 9.4, 39, 0.5, pull=0.4), 8.80: l_tree(g_tree(30), 28.0, 8.6, 39, 1.0, pull=0.8), 8.95: l_tree(g_tree(41), 29.4, 8.4, 39, 1.0, pull=0.8), 9.06: l_tree(g_timber(52, 26, 2), 33.5, 8.6, 33, 0.5, pull=0.6, feet=1), 9.17: l_tree(g_timber(66, 12, 26), 39, 9.0, 24, 0.2, pull=0.4, feet=2),
        9.25: l_tree(g_timber(77, 2, 52), 43, 9.2, 18, 0.1, pull=0.3, feet=2), 9.35: l_tree(g_lying(0.1), 45, 8.6, 13, 0.3, pull=0.6, feet=2), 9.56: l_over(None), 9.72: l_over(None, away=1.0), 9.84: l_over(None, away=0.8), 9.94: l_over(lie, 1.0), 10.06: l_over(lie, 1.0), 10.20: l_over(g_lying(0.32), 1.0), 10.36: l_over(lie, 1.0),
        10.66: l_over(lie, 1.0, 1.0), 11.40: l_over(lie, 1.0, 1.0), 11.74: l_over(lie, 1.0), 11.90: l_over(lie, 1.0), 12.20: l_half(), 12.30: l_half(), 12.54: l_rest(), LEN: l_rest()}
    return kl, kg


# === where the game has them, and where each foot stands ==================================================================
PATH_G = {0.0: S.place(0, 0, 0), 3.5: S.place(0, 0, 0), 4.85: S.place(0, 0, 180), 6.9: S.place(0, 0, 180), 7.8: S.place(-18, -23, 118), 8.95: S.place(-18, -23, 118), 9.35: S.place(-36, -33, 112), LEN: S.place(-36, -33, 112)}
PATH_L = {0.0: S.place(-53, 5, -4), 1.95: S.place(-53, 5, -4), 2.25: S.place(-26, 1, 0), 3.15: S.place(-26, 1, 0), 3.6: S.place(-38, 1, 2), 4.25: S.place(-38, 1, 2), 5.08: S.place(-55, 0, 0), 6.9: S.place(-55, 0, 0), 7.36: S.place(-62, -16, 0), 7.84: S.place(-42, -44, 22),
          8.2: S.place(-34, -40, 28), 8.95: S.place(-34, -40, 28), 9.56: S.place(-68, -36, 24), 11.9: S.place(-68, -36, 24), 12.5: S.place(-69, -36, 24), LEN: S.place(-69, -36, 24)}


def at_key(who, t, tag, ds=0.0, dn=0.0, **o):
    """Where this foot is in the key pose of time t, as a ground row's place."""
    k = (KEYS_L if who is L else KEYS_G)[t]
    s, y, n = S.of(who.point(*k, who.seg[tag][-1]))
    return ("ground", S(s + ds, 0.0, n + dn), o)


@lru_cache(None)
def feet_rows():
    kl, kg = keys()
    K = at_key

    def on(t):
        return ("hide", t[0], t[1], {"sole": t[2]})
    # --- hers
    r = {}
    r["fl"] = [(0.0, 1.98, *K(L, 0.0, "fl")), (2.06, 2.14, "free"), (2.24, 3.08, *on(HIDE_L)), (3.18, 3.84, "free"), (4.02, 4.28, *K(L, 4.18, "fl", lift=0)), (4.42, 4.60, *K(L, 4.44, "fl", -1.5, lift=1)), (4.72, 4.84, *K(L, 4.80, "fl", lift=1)), (4.96, 5.56, *K(L, 5.54, "fl", lift=0.8)),
               (5.63, 6.98, *K(L, 5.60, "fl", lift=0.8)), (7.09, 7.28, *K(L, 7.12, "fl", lift=1.5)), (7.48, 7.57, *K(L, 7.60, "fl", lift=1.5)), (7.70, 7.98, *K(L, 7.84, "fl", lift=1.5)), (8.12, 9.36, *on(BACK_L)), (9.46, 9.52, "free"), (9.62, 9.84, "free"), (9.93, 11.56, *on(PIN)), (11.76, 11.86, "free")]
    r["fr"] = [(0.0, 1.96, *K(L, 0.0, "fr")), (2.04, 2.12, "free"), (2.26, 3.10, *on(HIDE_R)), (3.20, 3.32, "free"), (3.44, 3.80, *K(L, 3.62, "fr", lift=0)), (3.90, 4.10, *K(L, 4.18, "fr", 3.0, lift=1)), (4.20, 4.42, *K(L, 4.18, "fr", lift=1)), (4.54, 4.72, *K(L, 4.44, "fr", -2.0, lift=1)), (4.84, 5.55, *K(L, 5.54, "fr", lift=0.8)),
               (5.61, 7.02, *K(L, 5.60, "fr", -1.5, lift=1.4)), (7.16, 7.36, *K(L, 7.36, "fr", lift=1.8)), (7.54, 7.66, *K(L, 7.60, "fr", 2, -2, lift=1.5)), (7.80, 7.96, "free"), (8.14, 9.32, *on(BACK_R)), (9.42, 9.45, "free"), (9.56, 11.84, *K(L, 9.94, "fr", lift=1.5))]
    r["bl"] = [(0.0, 1.58, *K(L, 0.0, "bl")), (1.70, 2.07, *K(L, 1.72, "bl", lift=1)), (2.22, 2.28, *K(L, 2.25, "bl", lift=2)), (2.42, 2.60, *K(L, 2.90, "bl", -2.0, lift=1.4)), (2.68, 3.12, *K(L, 2.90, "bl", lift=0.5)), (3.24, 3.30, *K(L, 3.22, "bl", lift=0.8)), (3.42, 3.84, *K(L, 3.62, "bl", lift=1)),
               (3.92, 3.97, *K(L, 3.94, "bl", -3.0, lift=1.2)), (4.15, 4.42, *K(L, 4.18, "bl", lift=1.4)), (4.56, 4.74, *K(L, 4.80, "bl", 1.5, lift=1)), (4.88, 7.00, *K(L, 5.54, "bl", lift=1)), (7.14, 7.34, *K(L, 7.12, "bl", lift=1.5)), (7.48, 7.64, *K(L, 7.60, "bl", lift=1.8)), (7.78, 8.02, *K(L, 7.84, "bl", lift=1.8)),
               (8.14, 8.18, *K(L, 8.14, "bl", lift=1.5)), (8.30, 8.36, *K(L, 8.66, "bl", -1.8, lift=1.2)), (8.44, 8.98, *K(L, 8.66, "bl", lift=0.4)), (9.10, 9.18, *K(L, 9.17, "bl", lift=1.4)), (9.29, 9.38, *K(L, 9.35, "bl", lift=1.2)), (9.58, 11.88, *K(L, 9.94, "bl", lift=1.4))]
    r["br"] = [(0.0, 1.72, *K(L, 0.0, "br")), (1.82, 2.05, *K(L, 1.72, "br", lift=1)), (2.20, 2.26, *K(L, 2.25, "br", lift=2)), (2.40, 2.84, *K(L, 2.90, "br", lift=1.4)), (2.92, 3.16, *K(L, 2.90, "br", 1.6, lift=0.5)), (3.28, 3.32, *K(L, 3.32, "br", lift=0.8)), (3.45, 4.00, *K(L, 3.62, "br", lift=1)),
               (4.22, 4.52, *K(L, 4.44, "br", lift=1.4)), (4.66, 4.84, *K(L, 4.80, "br", lift=1)), (4.98, 7.06, *K(L, 5.54, "br", lift=1)), (7.20, 7.42, *K(L, 7.36, "br", lift=1.8)), (7.53, 7.59, *K(L, 7.60, "br", lift=1.8)), (7.86, 8.06, *K(L, 7.84, "br", lift=1.2)),
               (8.18, 8.22, *K(L, 8.14, "br", lift=1.5)), (8.34, 8.56, *K(L, 8.66, "br", 1.6, lift=1.2)), (8.64, 8.98, *K(L, 8.66, "br", lift=0.4)), (9.07, 9.12, *K(L, 9.06, "br", lift=1.4)), (9.22, 9.34, *K(L, 9.25, "br", lift=1.4)), (9.48, 11.70, *K(L, 9.94, "br", lift=1.4))]
    for tag, a, b in (("br", 11.86, 12.52), ("bl", 12.04, 12.52), ("fr", 11.98, 12.52), ("fl", 12.10, 12.52)):
        r[tag] += [(a, b, *K(L, LEN, tag, lift=1.4)), (12.64, LEN, "free")]
    # --- its
    sg = hk.Score(G, kg, PATH_G)
    st = hk.steps(sg, 3.60, 4.98, 0.38, {"bl": 0.02, "fr": 0.10, "br": 0.52, "fl": 0.60}, 0.56, 1.6)
    q = {}
    for tag in G.seg:
        front = tag[0] == "f"
        q[tag] = [(0.0, 2.24 if tag != "br" else 2.22, *K(G, 0.0, tag)), ({"fl": 2.42, "fr": 2.35, "bl": 2.38, "br": 2.32}[tag], 3.12 if front else 3.10, *K(G, 2.90, tag, lift=1.0)), ({"fl": 3.24, "fr": 3.28, "bl": 3.20, "br": 3.22}[tag], 3.40, *K(G, 3.20, tag, lift=1.0))]
        q[tag] += [x for x in st[tag] if x[0] > 3.56 and x[1] < 4.96]
        q[tag] += [({"fl": 5.02, "fr": 5.10, "bl": 5.06, "br": 5.12}[tag], 5.42 if front else 5.44, *K(G, 5.08, tag, lift=1.0)), ({"fl": 5.56, "fr": 5.55, "bl": 5.60, "br": 5.58}[tag], {"fl": 5.97, "fr": 5.99, "bl": 6.90, "br": 6.99}[tag], *K(G, 5.57, tag, lift=1.6))]
        if front:                                                    # (the hooves skid back with the pull, and hold)
            q[tag] += [({"fl": 6.05, "fr": 6.07}[tag], {"fl": 6.68, "fr": 6.71}[tag], *K(G, 6.03, tag, lift=0.2)), ({"fl": 6.77, "fr": 6.80}[tag], {"fl": 6.98, "fr": 6.92}[tag], *K(G, 6.76, tag, 2.0, lift=0.2))]
        # the gate: hop, hop, hop, one across and then the other
        if tag in ("fr", "bl"):
            q[tag] += [(7.04, 7.16, *K(G, 7.08, tag, lift=1.8)), (7.32, 7.46, *K(G, 7.36, tag, lift=2.0)), (7.60, 7.68, *K(G, 7.62, tag, lift=1.6)), (7.78, 8.44, *K(G, 7.80, tag, lift=1.0))]
        else:
            q[tag] += [(7.18, 7.32, *K(G, 7.36, tag, -1.5, 2.5, lift=2.0)), (7.46, 7.58, *K(G, 7.62, tag, lift=2.0)), (7.72, 8.46, *K(G, 7.80, tag, lift=1.6))]
        if tag[1] == "r":                                            # the far ones leave the ground, the near ones are the hinge
            q[tag][-1] = (q[tag][-1][0], 8.50 if front else 8.72, *q[tag][-1][2:])
            q[tag] += [(8.62 if front else 8.84, LEN, "free")]
        else:
            q[tag][-1] = (q[tag][-1][0], 9.17 if front else 9.21, *q[tag][-1][2:])
            q[tag] += [(9.31, LEN, "free")]
    for rows in (*r.values(), *q.values()):
        for a, b in zip(rows, rows[1:]):
            assert a[0] <= a[1] <= b[0], (a[:3], b[:3])
    return r, q


LAG_L = {"waist": 0.02, "hips": 0.04, "tail_1": 0.05, "tail_2": 0.08, "tail_3": 0.11, "tail_4": 0.15, "tail_5": 0.19}
LAG_G = {"hips": 0.02, "tail_base": 0.05, "tail_mid": 0.10, "tail_tip": 0.15, "ear": 0.03}


# === the small things: what jerks, what answers, what breathes ===========================================================
def extra_g(t):
    e = {}
    hk.add(e, "ear_l", [0, 34 * hit(t, 0.30, 0.05, 0.10), 0])          # one ear has her before the eyes do
    calm = env(t, 0.0, 0.2, 2.0, 2.2)
    hk.add(e, "chest", [0.5 * calm * wave(t, 0.9), 0, 0])
    b = hit(t, 2.25, 0.06, 0.16)                                     # all of her arrives on one end
    hk.add(e, "hips", [-7 * b, 0, 0])
    hk.add(e, "body", [0, 0, 0], [0, 0, -2.4 * hit(t, 2.24, 0.05, 0.14)])
    hk.add(e, "neck_base", [-13 * hit(t, 2.28, 0.06, 0.16), 0, 0])
    hk.add(e, "head", [15 * hit(t, 2.33, 0.07, 0.18), 0, 0])
    hold = env(t, 2.5, 2.65, 3.0, 3.1)
    hk.add(e, "body", [0.5 * hold * wave(t, 7.1), 0, 0.6 * hold * wave(t, 6.0, 0.3)])
    hk.add(e, "ear_r", [0, 26 * hit(t, 2.78, 0.05, 0.09), 0])
    hk.add(e, "head", [9 * hit(t, 3.01, 0.06, 0.05), 0, 0])            # (the chin goes down a little before it goes up)
    b = hit(t, 3.21, 0.04, 0.12)
    hk.add(e, "neck_base", [-6 * b, 0, 0])
    walk = env(t, 3.72, 3.84, 4.10, 4.20) + env(t, 4.32, 4.44, 4.7, 4.95)
    hk.add(e, "body", [0, 0, 0], [0, -0.8 * walk * (0.5 + 0.5 * wave(t, 5.26, 0.2)), 0])
    hk.add(e, "neck_base", [2.6 * walk * wave(t, 2.5, 0.1), 0, 0])
    hk.add(e, "body", [0.8 * walk * wave(t, 2.5, 0.35), 0, 1.4 * walk * wave(t, 1.25)])
    stamp = hit(t, 5.12, 0.06, 0.12)
    hk.add(e, "head", [0, 0, 5 * stamp])
    b = hit(t, 5.56, 0.04, 0.14)                                     # stuck: the whole of it runs up on its own horns
    hk.add(e, "body", [-2.5 * b, 0, 0])
    hk.add(e, "hips", [9 * b, 0, 0])
    hk.add(e, "tail_base", [24 * hit(t, 5.60, 0.08, 0.2), 0, 0])
    pull = env(t, 5.98, 6.03, 6.08, 6.14) + env(t, 6.70, 6.76, 6.86, 6.96) + env(t, 6.98, 7.1, 7.7, 7.9)
    hk.add(e, "body", [0.7 * pull * wave(t, 8.0), 0, 0.9 * pull * wave(t, 6.6, 0.3)])
    hk.add(e, "neck_base", [1.0 * pull * wave(t, 7.4, 0.2), 0, 0])
    hk.add(e, "ear_l", [0, -30 * hit(t, 6.30, 0.06, 0.16), 0])
    for t0, a in ((7.10, 1.0), (7.38, 1.2), (7.64, 0.8)):            # each hop: the rump goes up, and lands
        hk.add(e, "hips", [5 * a * hit(t, t0 - 0.12, 0.08, 0.10) - 4 * a * hit(t, t0 + 0.04, 0.05, 0.10), 0, 0])
        hk.add(e, "tail_base", [20 * a * hit(t, t0 - 0.08, 0.08, 0.16), 0, 0])
    b = hit(t, 8.13, 0.05, 0.14)
    hk.add(e, "body", [0, 0, 3 * b], [0, -1.7 * b, 0])
    lean = env(t, 8.2, 8.5, 8.95, 9.1)
    hk.add(e, "body", [0, 0, 0.9 * lean * wave(t, 6.2)])
    for tag, ph in (("fr", 0.0), ("br", 0.4)):                       # the far hooves look for the ground that was there
        w = env(t, 8.62, 8.75, 9.1, 9.25) * (1.0 if tag == "fr" else env(t, 8.84, 8.95, 20, 21))
        hk.add(e, G.seg[tag][0], [13 * w * wave(t, 3.6, ph), 0, 0])
        hk.add(e, G.seg[tag][1], [-15 * w * wave(t, 3.6, ph - 0.12), 0, 0])
    b = hit(t, 9.40, 0.05, 0.16)
    hk.add(e, "head", [0, 0, -7 * b])
    puff = env(t, 9.4, 9.6, 10.9, 11.4)
    hk.add(e, "chest", [1.1 * puff * wave(t, 2.4), 0, 0])
    hk.add(e, "jaw", [3 * puff * wave(t, 2.4, 0.1), 0, 0])
    for t0, tag, a in ((9.60, "br", 1.0), (9.72, "fr", 0.8), (10.18, "br", 0.7), (10.98, "br", 0.45)):
        k = a * hit(t, t0, 0.07, 0.2)
        hk.add(e, G.seg[tag][0], [(24 if tag[0] == "b" else -20) * k, 0, 0])
        hk.add(e, G.seg[tag][1], [(-20 if tag[0] == "b" else 24) * k, 0, 0])
    for t0, a, m in ((9.60, 1.0, 16), (10.4, -0.8, 14), (11.2, 0.6, 10)):   # the tail beats, less each time
        for i, b in enumerate(("tail_base", "tail_mid", "tail_tip")):
            hk.add(e, b, [0, 0, a * m * hit(t, t0 + 0.06 * i, 0.09, 0.24)])
    return e


def extra_l(t):
    e = {}
    w = env(t, 1.62, 1.72, 1.84, 1.96)                               # the haunches tread
    hk.add(e, "hips", [0, 2.4 * w * wave(t, 3.2), 3.6 * w * wave(t, 3.2, 0.1)])
    hk.add(e, "tail_5", [0, 24 * hit(t, 0.24, 0.09, 0.16) - 20 * hit(t, 1.56, 0.08, 0.14), 0])
    b = hit(t, 2.29, 0.06, 0.16)
    hk.add(e, "chest", [-5 * b, 0, 0])
    hk.add(e, "head", [9 * hit(t, 2.34, 0.07, 0.16), 0, 0])
    hold = env(t, 2.5, 2.65, 3.0, 3.1) + env(t, 8.7, 8.8, 8.95, 9.05)
    hk.add(e, "body", [0.6 * hold * wave(t, 6.4, 0.2), 0, 0.6 * hold * wave(t, 5.2)])
    hk.add(e, "chest", [0.6 * hold * wave(t, 7.1), 0, 0])
    b = hit(t, 3.22, 0.05, 0.14)                                     # the points arrive under her chin
    hk.add(e, "head", [12 * b, 0, 0])
    hk.add(e, "neck", [-8 * b, 0, 0])
    w = env(t, 3.20, 3.26, 3.36, 3.46)
    for tag, ph in (("fl", 0.0), ("fr", 0.45)):
        hk.add(e, L.seg[tag][0], [15 * w * wave(t, 4.4, ph), 0, 0])
        hk.add(e, L.seg[tag][1], [-12 * w * wave(t, 4.4, ph - 0.12), 0, 0])
    b = hit(t, 3.46, 0.06, 0.16)                                     # sat down hard
    hk.add(e, "chest", [6 * b, 0, 0])
    hk.add(e, "neck", [7 * hit(t, 3.51, 0.06, 0.16), 0, 0])
    hk.add(e, "tail_1", [-12 * hit(t, 3.50, 0.08, 0.2), 0, 0])
    w = env(t, 3.5, 3.6, 3.75, 3.9)                                 # the paw she did not put down
    hk.add(e, "leg_fl_paw", [9 * w * wave(t, 1.4), 0, 0])
    still = env(t, 5.62, 5.75, 6.5, 6.7)                             # she does not even breathe; the tail's end does as it likes
    hk.add(e, "tail_4", [0, 9 * still * wave(t, 1.1), 0])
    hk.add(e, "tail_5", [0, 16 * still * wave(t, 1.1, -0.15), 0])
    for t0, sg in ((6.03, 1), (6.44, -1)):                           # it tugs; only her eyes and one ear
        hk.add(e, "ear_left" if sg > 0 else "ear_right", [0, 16 * sg * hit(t, t0 + 0.04, 0.05, 0.10), 0])
    b = hit(t, 8.17, 0.06, 0.16)
    hk.add(e, "chest", [-5 * b, 0, 0])
    hk.add(e, "head", [8 * hit(t, 8.22, 0.07, 0.16), 0, 0])
    for t0, a in ((8.30, 0.7), (8.52, -1.0), (8.78, 1.2)):           # her tail is the other end of every pull
        for i, m in enumerate((9, 11, 13, 15, 18)):
            hk.add(e, f"tail_{i + 1}", [0, m * a * hit(t, t0 + 0.05 * i, 0.12, 0.30), 0])
    b = hit(t, 9.33, 0.05, 0.14)                                     # it lands, and it runs up both her arms
    hk.add(e, "chest", [7 * b, 0, 0])
    hk.add(e, "neck", [8 * hit(t, 9.36, 0.06, 0.16), 0, 0])
    hk.add(e, "head", [6 * hit(t, 9.39, 0.06, 0.16), 0, 0])
    b = hit(t, 9.95, 0.04, 0.14)                                     # the paw comes down on them and all her weight after it
    hk.add(e, "chest", [6 * b, 0, -4 * b])
    hk.add(e, "head", [8 * hit(t, 9.99, 0.06, 0.14), 0, 0])
    b = hit(t, 10.14, 0.08, 0.14)                                    # they lift it; it goes back down
    hk.add(e, "chest", [-4 * b, 0, 3 * b])
    slow = env(t, 10.4, 10.7, 12.4, 12.8)
    for i, m in ((3, 6), (4, 11)):
        hk.add(e, f"tail_{i + 1}", [0, m * slow * wave(t, 0.5, -0.10 * i), 0])
    b = env(t, 10.6, 10.8, 11.3, 11.6) * wave(t, 1.4)
    hk.add(e, "waist", [-1.3 * b, 0, 0])
    b = env(t, 11.7, 11.9, 20, 21) * wave(t, 2.5, 0.1)
    hk.add(e, "chest", [0.8 * b, 0, 0])
    hk.add(e, "jaw", [2.6 * b, 0, 0])
    b = hit(t, 12.50, 0.10, 0.30)
    hk.add(e, "chest", [2.4 * b, 0, 0])
    look = env(t, 11.62, 11.76, 11.92, 12.12)                       # she looks up, at whoever is watching
    hk.add(e, "neck", [-3 * look, 20 * look, 0])
    hk.add(e, "head", [-2 * look, 28 * look, 0])
    return e


# === the untangling: what may give, and how much is allowed =================================================================
SOFT = ("leg_fl_2", "leg_fr_2", "leg_fl_paw", "leg_fr_paw", "jaw", "nose", "tongue", "tongue_tip", "ear_left", "ear_right", "ear_l", "ear_r", "tail_mid", "tail_tip",
        *(f"{k}_{t}_{i}" for k in ("toe", "claw") for t in ("fl", "fr") for i in range(4)))
FIX_FILE = HERE.parent / "run-film" / "lioness_gemsbok_fix.json"


def most(p, q):
    if "horns" in (p, q):
        return 0.5                                                   # (a horn never goes into her)
    return 0.95 if p in SOFT or q in SOFT else 0.75


def most_ground(who, bone):
    if who == "b" and bone == "horns":
        return -9.0                                                  # (that is the story)
    return -0.85 if ("paw" if who == "a" else "hoof") in bone else -0.33


DOFS = [("a", "body", "p", 0.12), ("a", "chest", "r", 0.2), ("a", "neck", "r", 1.0), ("a", "head", "r", 1.0), ("a", "jaw", "r", 0.5), ("a", "ear_left", "r", 3.0), ("a", "ear_right", "r", 3.0),
        ("b", "body", "p", 0.08), ("b", "neck_base", "r", 0.3), ("b", "neck_mid", "r", 0.5), ("b", "head", "r", 0.6), ("b", "ear_l", "r", 4.0), ("b", "ear_r", "r", 4.0),
        ("b", "tail_base", "r", 3.0), ("b", "tail_mid", "r", 3.0), ("b", "tail_tip", "r", 3.0)]
LEGS = [("a", b, "r", e) for t in L.seg for b, e in zip(L.seg[t], (1.0, 1.0, 0.7, 0.7))] + [("b", b, "r", e) for t in G.seg for b, e in zip(G.seg[t], (1.0, 1.2, 1.2, 1.0))]


def story(t):
    return t


def jump(t, who):
    """Off the ground, and what strikes it hard comes off it again, once."""
    if who == "b":
        return 1.5 * hop(t, 9.33, 0.14)
    return 2.2 * hop(t, 2.05, 0.18)


def lock(p, pl, q, ipl, w):
    """Her teeth stay where they are in its neck."""
    if w <= 0.0:
        return
    a, b = L.point(p, pl, "head", MOUTH), G.point(q, ipl, "neck_mid", NAPE)
    L.reach(p, pl, "head", MOUTH, [x + w * (y - x) for x, y in zip(a, b)],
            [("neck", "rotation", 0, 1.0, 40.0), ("neck", "rotation", 1, 1.0, 40.0), ("chest", "rotation", 0, 0.4, 16.0), ("chest", "rotation", 1, 0.4, 16.0), ("head", "rotation", 0, 0.4, 20.0)], rounds=8)


NAPE = [0.0, 27.0, -10.4]


class Film:
    """Both animals at any moment."""

    def __init__(self, fix=None):
        kl, kg = keys()
        self.scores = {"a": hk.Score(L, kl, PATH_L, LAG_L), "b": hk.Score(G, kg, PATH_G, LAG_G)}
        r, q = feet_rows()
        self.feet = {"a": hk.Feet(L, r), "b": hk.Feet(G, q)}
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
        for who, act, ex in (("b", G, extra_g), ("a", L, extra_l)):
            sc, ft = self.scores[who], self.feet[who]
            pl = tuple(hk.stage_line(sc.path, t))
            p = sc.pose(t, pl, ex(t))
            hk.add(p, "body", position=[0.0, jump(t, who) / act.size, 0.0])
            if (who, "body", "p") in c:
                hk.add(p, "body", position=c[(who, "body", "p")])
            if who == "a":
                lock(p, pl, *out["b"], env(t, 10.5, 10.66, 11.34, 11.5))
            if who == "b" and (w := env(t, 5.53, 5.57, 8.95, 9.06)) > 0:   # its horns are in the ground, whatever the rest of it does
                a = G.point(p, pl, "head", TIPS)
                hk.add(p, "body", position=[w * v for v in hk.vsub(G.to_local(pl, S(P[0], -DEEP, P[1])), G.to_local(pl, a))])
            for (w, b, k), v in c.items():
                if w == who and k == "r" and b not in act.leg_of:
                    hk.add(p, b, rotation=v)
            ft.put(t, p, pl, other=(G, *out["b"]) if who == "a" else None, notes=self.notes)
            for (w, b, k), v in c.items():
                if w == who and k == "r" and b in act.leg_of and (f := 1.0 - ft.down(t, act.leg_of[b])) > 0:
                    hk.add(p, b, rotation=[f * x for x in v])
            if who == "a":
                L.rope(p, pl)
            out[who] = (p, pl)
        return out["a"], out["b"]


NAME = "lioness_gemsbok_nailed"
STILL = "duet_lioness_b_dead"
MID = S(-36, 0, -16)
SPEC = {
    "about": "A lioness hangs on a gemsbok's rump and it stabs back over its shoulder; it turns round without hurry and thrusts, and its horns stick in the ground on "
             "either side of her face; so she tips it over from the side like a tree and puts a paw on the horns. Made by tools/lioness_gemsbok_duet.py.",
    "partner": "gemsbok", "clip_a": "duet_gemsbok_a", "clip_b": "duet_lioness_b", "size_a": SIZE, "size_b": 1.0, "arena_radius": 90.0, "ground": "bodies",
    "water_ok": False, "entry_clip_a": "ambush_freeze", "entry_clip_b": "animation.gemsbok.idle", "exit_clip_a": "pant", "exit_clip_b": STILL,
    "soft_bones": ["leg_fl_2", "leg_fr_2", "jaw", "nose", "ear_left", "ear_right", "ear_l", "ear_r", "tail_mid", "tail_tip"],
    "beats": [{"t": 0.75, "name": "it looks at her", "kind": "event"},
              {"t": 2.7, "name": "she hangs on its rump", "kind": "contact", "bone_a": "leg_fr_paw", "bone_b": "hips", "max_gap": 2.5},
              {"t": 3.22, "name": "the swords go back", "kind": "event"}, {"t": 4.2, "name": "it turns round to her", "kind": "event"},
              {"t": 5.56, "name": "nailed: dust from the ground", "kind": "event"},
              {"t": 8.95, "name": "the tree", "kind": "contact", "bone_a": "leg_fr_paw", "bone_b": "hips", "max_gap": 2.5}, {"t": 9.33, "name": "down, dust", "kind": "event"},
              {"t": 9.95, "name": "a paw on the swords", "kind": "contact", "bone_a": "leg_fl_paw", "bone_b": "horns", "max_gap": 2.5}, {"t": 11.5, "name": "she lets go", "kind": "event"}]}


if __name__ == "__main__":
    a = sys.argv[1:]
    if a and a[0] == "keys":
        kl, kg = keys()
        ts = sorted(kl)
        if len(a) > 2 and a[1].isdigit():
            ts = ts[int(a[1]):int(a[2])]
        o = dict(v.split("=", 1) for v in a if "=" in v)
        rows = [(f"{t:.2f}", [(L, *kl[t]), (G, *kg[min(kg, key=lambda u: abs(u - t))])]) for t in ts]
        hk.sheet(rows, o.get("out", "duet_keys.png"), views=[v for v in a if v in hk.lab.VIEWS] or ["side", "three"], cols=int(o.get("cols", 5)), cell=(400, 280), zoom=float(o.get("zoom", 48)))
    elif a:
        hk.maker_main("lioness_gemsbok_duet", a)
