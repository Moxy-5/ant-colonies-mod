"""The lion cubs' three games, made anew (2026-12-24, the user: "fix the cubs playing together so its more smooth and natural").

The old ones put five or six beats into 3.5 s, went over stiff as a plank and all three ended in the same tap of a paw. Now each has one story, time to read
it, and an end of its own. Same names in the game, so who plays what and when is as it was.

    cub_pounce_tumble   A leaps on B, who goes over on its back; they wrestle; a kick sets A down on its bottom, amazed
    cub_box_flip        A pats B, B jumps round; both stand up and box, paws on shoulders, till one leans too hard and both flop down
    play_wrestle        one cub before another: come and play! A bow, a hop, a bow, a hop, and a look
    cub_tail_stalk      A cannot take its eyes off the tuft of B's tail, misses it, has it; B looks round; A was never there

A is the one who starts. Seconds; the stage as in tools/hunt_kit.py. B stands facing away from A as the game's ambush needs it.

    python tools/lion_cub_play.py sheet NAME A B N OUT [cams] [black] [zoom=N]
    python tools/lion_cub_play.py film NAME OUT [cams]
    python tools/lion_cub_play.py deep NAME
    python tools/lion_cub_play.py bake [NAME ...]        into the game (then: python tools/duets.py write lion_cub)
"""
import json
import math
import sys
from functools import lru_cache
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import hunt_kit as hk  # noqa: E402
from lion_idle import bump, many  # noqa: E402

C = hk.Actor("lion_cub")
ss, track, sin, pi = hk.ss, hk.track, math.sin, math.pi
CP = {k: hk.clip_pose(C.anims, k, t) for k, t in (("sit", 0.0), ("stalk", 0.3), ("rest", 0.0), ("idle", 0.0))}
TRUNK = ("chest", "waist", "hips")
HEAD = ("neck", "head", "jaw", "nose")
LEGS = {b for t in C.seg for b in C.seg[t]}
PAWS = LEGS | {f"toe_{t}_{i}" for t in C.seg for i in range(4)}
LAG = {"tail_2": 0.03, "tail_3": 0.06, "tail_4": 0.09, "tail_5": 0.12, "ear": 0.03, "head": 0.02}


# --- the words -------------------------------------------------------------------------------------------------------------
def pose(base="idle", up=0.0, nose=0.0, roll=0.0, yaw=0.0, fwd=0.0, side=0.0, chest=(0, 0, 0), waist=(0, 0, 0), hips=(0, 0, 0), neck=(0, 0, 0), head=(0, 0, 0),
         ears=0.0, earr=None, jaw=0.0, lid=0.0, squint=0.0, tail=((0, 0),) * 5, legs=None, wide=0.0):
    """A key pose: that clip's, and what is added. nose - up + down; roll + onto its left; ears -1 pricked, 1 flat back; legs {tag: joints' x or (x, y, z)}."""
    p = hk.copy_pose(CP[base])
    hk.add(p, "body", rotation=[nose, yaw, roll], position=[side, up, -fwd])
    for b, r in (("chest", chest), ("waist", waist), ("hips", hips), ("neck", neck), ("head", head)):
        hk.add(p, b, rotation=r)
    for s, e, m in (("left", ears, 1), ("right", ears if earr is None else earr, -1)):
        hk.add(p, f"ear_{s}", rotation=(-28 * e, -16 * e * m, 14 * e * m) if e >= 0 else (-10 * e, -8 * e * m, -10 * e * m))
    p["jaw"] = {"rotation": [jaw, 0, 0]}
    C.rig.set_eyes(p, blink=lid, squint=squint, wide=wide)
    for i, v in enumerate(tail):
        hk.add(p, f"tail_{i + 1}", rotation=[v[0], v[1], 0.0])
    for tag, js in (legs or {}).items():
        for b, j in zip(C.seg[tag], js):
            p[b] = {"rotation": [float(v) for v in (j if isinstance(j, (tuple, list)) else (j, 0, 0))]}
    return p


FOLD = {t: (-34, -84, 74) for t in ("fl", "fr")}                       # paws folded in the air
LOOSE = {"bl": ((-52, 0, 26), 46, -30, 50), "br": ((-52, 0, -26), 46, -30, 50)}
AIR = {**FOLD, **LOOSE}
LEAP = {"fl": ((-78, 0, -4), -14, 20), "fr": ((-72, 0, 4), -18, 22), "bl": (48, 14, -18, 26), "br": (44, 16, -18, 26)}
UPTAIL = ((26, 0), (10, 0), (-8, 0), (-14, 0), (-12, 0))


def g(at, **o):
    return "ground", at, o


def on(bone, q, sole, **o):
    return "hide", bone, q, {"sole": sole, "level": 0.0, **o}


class Part:
    """One cub's whole part: key poses, where the game has it, what its feet stand on, what trembles, and where it is off its feet."""

    def __init__(self, keys, path, feet, extra=None, off=None, look=None, head_down=None):
        self.path = path
        self.raw = track(path)
        self.score = hk.Score(C, {t: (p, self.at(t)) for t, p in keys.items()}, path, lag=LAG)
        self.feet, self.extra, self.off, self.look, self.head_down = hk.Feet(C, feet), extra, off, look, head_down

    def at(self, t):
        return tuple(hk.stage_line(self.raw, t))

    def play(self, t, other=None):
        pl = self.at(t)
        breath = 0.7 * sin(2 * pi * t / 1.7)
        ex = {"chest": [-breath, 0, 0], "neck": [breath, 0, 0], "tail_4": [0, 7 * sin(2 * pi * t / 1.5), 0], "tail_5": [0, 10 * sin(2 * pi * t / 1.5 - 0.8), 0]}
        end = min(1.0, t / 0.3, (self.raw.t[-1] - t) / 0.4)
        ex = {b: [v * max(0.0, end) for v in r] for b, r in ex.items()}
        for b, r in (self.extra(t) if self.extra else {}).items():
            ex[b] = [a + c for a, c in zip(ex.get(b, [0.0] * 3), r)]
        p = self.score.pose(t, pl, ex)
        w = self.off(t) if self.off else 0.0
        if w > 0.0:                                                    # off its feet it lies on its body
            d = min(C.low(p, pl, only=TRUNK)[0] + 0.35, C.low(p, pl, only=PAWS)[0] + 1.4)
            hk.add(p, "body", position=[0, -d * (w if d > 0 else min(1.0, 4.0 * w)), 0])
        over, h = self.head_down(t) if self.head_down else (0.0, 0.0)
        if h > 0.0:
            lay_head(p, pl, over, h)
        if self.look and other:
            self.look(t, p, pl, other)
        if other or not any(x[2] == "hide" for rows in self.feet.s.values() for x in rows):    # (first look at B: no A there yet)
            self.feet.put(t, p, pl, other)
        return p, pl


def lay_head(p, pl, over, w):
    """Lying over (degrees) on its side or back, the head laid on the ground."""
    c, n = math.cos(math.radians(over)), math.sin(math.radians(over))
    for _ in range(4):
        d = C.low(p, pl, only=HEAD)[0] + 0.3
        v = hk.clamp(math.degrees(d / 7.0), -12.0, 12.0) * w
        hk.add(p, "neck", rotation=[0.8 * v * c, -0.8 * v * n, 0])
        hk.add(p, "head", rotation=[0.2 * v * c, -0.2 * v * n, 0])


def spot(place, tag, dx=0.0, dz=0.0):
    """Where a foot stands under a cub standing at a place (dx to its left, dz toward its tail)."""
    h = C.home[tag]
    q = C.to_stage(place, [h[0] + dx, h[1], h[2] + dz])
    return (q[0], 0.0, q[2])


def of_pose(p, place, tag):
    q = C.point(p, place, C.seg[tag][-1])
    return (q[0], max(0.0, q[1] - C.home[tag][1]), q[2])


def shake(t, a, b, hz=6.0, much=1.0):
    """A wet dog's shake from a to b: {bone: turn}, nose first."""
    w = bump(t, a, a + 0.1, b - 0.25, b) * much
    r = lambda late: w * sin(2 * pi * hz * (t - a - late))  # noqa: E731
    return {"head": [0, 6 * r(0), 22 * r(0)], "neck": [0, 0, 8 * r(0.02)], "chest": [0, 0, 8 * r(0.04)], "hips": [0, 0, -9 * r(0.08)],
            "tail_1": [0, 9 * r(0.1), 0], "tail_3": [0, 10 * r(0.13), 0], "ear_left": [0, 0, 26 * r(0.05)], "ear_right": [0, 0, 26 * r(0.05)]}


# === cub_pounce_tumble ===================================================================================================
# B stands with its nose in the grass. A creeps low, its rump begins to wag. The leap: both paws on B's shoulder, and B goes over on its far side and on its
# back, A on top. B is delighted: all four paws at A's face, A tries for its throat, gets a paw on the nose, tries again. B brings its hind feet up and
# kicks: A goes back and sits down, bump, amazed. B rolls up, shakes, and bows: again!
def tumble():
    X = 5.0
    A0, A1, A2 = (X, 28.0, 0.0), (X, 12.6, 0.0), (X, 21.5, 0.0)
    B0, B1, B2 = (0.0, 0.0, 90.0), (0.5, -4.5, 90.0), (3.5, -12.5, 180.0)
    T_LEAP, T_HIT, KICK = 1.42, 1.74, 5.10
    L = 9.0
    pa = {0: A0, 1.32: A0, 1.45: (X, 25.8, 0), 1.72: A1, 1.9: A1, KICK: A1, KICK + 0.42: A2, L: A2}
    crouch = dict(base="stalk", nose=8, hips=(-10, 0, 0), neck=(6, 0, 0), head=(-14, 0, 0), ears=-0.6, tail=((22, 0), (6, 0), (-10, 0), (-16, 0), (-16, 0)))
    over = dict(base="idle", ears=0.25, tail=UPTAIL, squint=0.3)
    ka = {
        0.0: pose(), 0.35: pose(up=-1.2, neck=(8, 0, 0), ears=-0.8), 0.75: pose(up=-0.1, **crouch), 1.18: pose(up=-0.3, **crouch), 1.34: pose(up=-0.8, fwd=-1.5, **crouch),
        1.55: pose(up=3.6, nose=-24, chest=(-4, 0, 0), hips=(8, 0, 0), neck=(6, 0, 0), head=(8, 0, 0), ears=-0.5, jaw=16, legs=LEAP, tail=UPTAIL, wide=0.6),
        1.74: pose(up=3.4, nose=-13, neck=(10, 0, 0), head=(4, 0, 0), jaw=20, ears=0.2, legs=LEAP, tail=UPTAIL),
        2.05: pose(up=0.3, nose=4, neck=(12, 0, 0), head=(4, 0, 0), jaw=8, **over),
        2.45: pose(up=-0.8, nose=9, chest=(4, 0, 0), neck=(22, -8, 0), head=(12, -6, 6), jaw=18, **over),
        2.85: pose(up=-1.0, nose=10, chest=(4, 0, 0), neck=(26, 6, 0), head=(14, 6, -8), jaw=6, **over),
        3.10: pose(up=0.1, nose=3, chest=(0, 0, 0), neck=(-4, 4, 0), head=(-10, 4, -6), jaw=0, lid=1.0, base="idle", ears=1.0, tail=UPTAIL),
        3.50: pose(up=0.2, nose=2, neck=(-2, -8, 0), head=(6, -8, 14), base="idle", ears=-0.7, tail=UPTAIL, wide=0.4),
        3.95: pose(up=-1.1, nose=10, chest=(5, 0, 0), neck=(26, -6, 0), head=(14, -8, 8), jaw=18, **over),
        4.35: pose(up=-1.3, nose=11, chest=(5, 0, 0), neck=(28, 5, 0), head=(14, 6, -8), jaw=5, **over),
        4.80: pose(up=-0.9, nose=8, chest=(3, 0, 0), neck=(22, 0, 0), head=(10, 0, 4), jaw=12, **over),
        KICK + 0.04: pose(up=0.4, nose=-3, neck=(4, 0, 0), head=(-6, 0, 0), jaw=14, ears=0.6, tail=UPTAIL, wide=0.8),
        KICK + 0.24: pose(up=1.6, nose=-26, chest=(-6, 0, 0), hips=(-6, 0, 0), neck=(6, 0, 0), head=(4, 0, 0), jaw=12, ears=0.8, wide=1.0, tail=UPTAIL,
                          legs={"fl": ((-58, 0, 12), -40, 40), "fr": ((-50, 0, -12), -46, 44)}),
        KICK + 0.46: pose("sit", up=-0.7, nose=-4, neck=(10, 0, 0), head=(8, 0, 0), ears=0.9, lid=0.8),
        KICK + 0.62: pose("sit", up=0.3, neck=(-4, 0, 0), head=(-2, 0, 0), ears=0.2, wide=0.8),
        6.35: pose("sit", neck=(-2, 0, 0), head=(2, 0, 10), ears=-0.8, wide=0.7), 6.95: pose("sit", neck=(0, 0, 0), head=(2, 0, -10), ears=-0.8, wide=0.4),
        7.35: pose("sit", neck=(4, 0, 0), head=(0, 0, 0), ears=-0.6), 7.95: pose(up=-0.5, neck=(4, 0, 0), ears=-0.6, tail=UPTAIL), 8.5: pose(ears=-0.4), L: pose(),
    }
    sitf = {t: of_pose(CP["sit"], A2, t) for t in C.seg}
    fa = {}
    for tag, m in (("bl", 1), ("br", -1)):
        n = 0.0 if tag == "bl" else 0.09
        fa[tag] = [(0.0, 1.46, *g(spot(A0, tag))), (1.52, 1.62, "free"), (1.78 + n, 2.7 + 2 * n, *g(spot(A1, tag, dx=0.8 * m, dz=-0.6), lift=1.0)),
                   (2.95 + 2 * n, KICK, *g(spot(A1, tag, dx=1.0 * m, dz=1.2), lift=1.2)), (KICK + 0.30 + n, 7.45 + n, *g(sitf[tag], lift=1.2)), (7.75 + n, L, *g(spot(A2, tag), lift=1.0))]
    fa["fl"] = [(0.0, 1.33, *g(spot(A0, "fl"))), (1.53, 1.58, "free"), (T_HIT + 0.02, 1.98, *on("chest", [-1.6, 13.6, -3.2], [0, 1, 0])), (2.22, KICK, *g(spot(A1, "fl", dx=1.4, dz=0.6), lift=1.4)),
                (KICK + 0.14, KICK + 0.26, "free"), (KICK + 0.50, 7.55, *g(sitf["fl"])), (7.8, L, *g(spot(A2, "fl"), lift=0.8))]
    fa["fr"] = [(0.0, 1.30, *g(spot(A0, "fr"))), (1.51, 1.58, "free"), (T_HIT + 0.02, 1.98, *on("chest", [-1.0, 13.6, -7.0], [0, 1, 0])), (2.30, KICK, *g(spot(A1, "fr", dx=-1.0, dz=-0.8), lift=1.6)),
                (KICK + 0.12, KICK + 0.26, "free"), (KICK + 0.46, 7.65, *g(sitf["fr"])), (7.9, L, *g(spot(A2, "fr"), lift=0.8))]

    def xa(t):
        w = 12 * bump(t, 0.72, 0.9, 1.26, 1.36) * sin(2 * pi * 3.4 * (t - 0.72))
        m = 9 * (bump(t, 2.3, 2.45, 2.8, 3.0) + bump(t, 3.85, 4.0, 4.7, 4.95)) * sin(2 * pi * 2.6 * t)          # it worries at the fur
        return {"hips": [0, w, 0.3 * w], "waist": [0, -0.4 * w, 0], "tail_1": [0, -w, 0], "tail_3": [0, -w, 0], "head": [0, 0.7 * m, m], "neck": [0, 0.5 * m, 0]}

    # B
    pb = {0: B0, T_HIT: B0, 2.3: B1, 5.55: B1, 6.45: B2, L: B2}
    turn = -152.0
    lie = dict(base="rest", side=-1.5, chest=(6, 0, 0), waist=(4, 0, 0), hips=(6, 0, 0), legs=AIR)

    def back(roll=turn, look=0.0, nod=0.0, jaw=14.0, ears=0.0, **kw):
        return pose(roll=roll, neck=(2 + nod, look, 0), head=(2 + nod, look, 0), jaw=jaw, ears=ears, **{**lie, **kw})
    kb = {
        0.0: pose(), 0.4: pose(neck=(24, 0, 0), head=(14, 0, 0), up=-0.3), 0.8: pose(neck=(27, -6, 0), head=(16, -8, 0), up=-0.4), 1.15: pose(neck=(24, 4, 0), head=(12, 6, 0), up=-0.4, ears=-0.6),
        1.45: pose(neck=(0, 10, 0), head=(-2, 14, 0), ears=-1.0), 1.68: pose(up=-0.4, neck=(-4, 24, 0), head=(0, 26, 0), ears=-1.0, wide=1.0),
        1.84: pose(up=-1.8, roll=-16, side=-1.6, neck=(8, 8, -8), head=(4, 10, -10), ears=0.8, lid=0.8, wide=0.0, chest=(4, 0, -6)),
        2.02: pose(up=-4.0, roll=-58, side=-2.0, neck=(6, 4, 0), head=(4, 4, 0), ears=1.0, lid=1.0, legs={"fl": (-30, -40, 40), "fr": (-20, -60, 50), "bl": (-20, 20, -14, 20), "br": (-30, 30, -20, 30)}),
        2.24: back(-112, jaw=8, ears=0.8, lid=0.6), 2.48: back(-158, jaw=16), 2.9: back(-148, look=8, jaw=18), 3.4: back(-156, look=-6, jaw=12), 3.9: back(-146, look=8, nod=6, jaw=20),
        4.5: back(-156, look=-4, nod=4, jaw=16),
        4.92: back(-160, nod=14, jaw=10, legs={**AIR, "bl": ((-88, 0, 8), 86, -56, 60), "br": ((-88, 0, -8), 86, -56, 60)}),
        5.08: back(-158, nod=10, jaw=20, legs={**AIR, "bl": ((-46, 0, 14), 6, -8, 14), "br": ((-42, 0, 0), 4, -8, 14)}), 5.3: back(-150, nod=0, jaw=12),
        5.62: back(-92, ears=0.2, jaw=0), 5.85: pose(up=-4.2, roll=-34, side=-1.0, neck=(-6, 0, 0), ears=0.4, legs={"fl": (-34, -30, 40), "fr": (-30, -40, 40), "bl": (-40, 40, -20, 30), "br": (-40, 40, -20, 30)}),
        6.15: pose(up=-1.6, roll=-4, neck=(-2, 14, 0), head=(0, 16, 0)), 6.5: pose(neck=(6, 0, 0), ears=0.4), 7.15: pose(neck=(4, 0, 0), ears=0.2),
        7.5: pose(up=-2.4, nose=17, fwd=-1.2, hips=(-4, 0, 0), neck=(-10, 0, 0), head=(-10, 0, 0), ears=-0.9, jaw=14, tail=((34, 0), (14, 0), (-10, 0), (-16, 0), (-14, 0)), wide=0.5),
        8.05: pose(up=-2.4, nose=17, fwd=-1.2, hips=(-4, 0, 0), neck=(-12, 0, 0), head=(-8, 0, 8), ears=-0.9, jaw=16, tail=((34, 0), (14, 0), (-10, 0), (-16, 0), (-14, 0)), wide=0.5),
        8.5: pose(ears=-0.5), L: pose(),
    }
    fb = {}
    for tag, n in (("br", 0.0), ("fr", 0.08), ("fl", 0.16), ("bl", 0.22)):
        half = tuple((a + b) / 2 for a, b in zip(B1, B2))
        hop = 0.5 if tag in ("fr", "br") else 0.0
        fb[tag] = [(0.0, 1.78, *g(spot(B0, tag))), (1.92 + hop * 0.1, 5.72, "free"), (5.98 + 0.5 * n, 6.12 + 0.6 * n, *g(spot(half, tag), lift=0.6)), (6.32 + 0.6 * n, L, *g(spot(B2, tag), lift=1.4))]
        if tag[0] == "f":                                              # the bow: the forefeet slide out ahead
            fb[tag][-1] = (6.32 + 0.6 * n, 7.22, *g(spot(B2, tag), lift=1.4))
            fb[tag] += [(7.44, 8.15, *g(spot(B2, tag, dz=-4.0), lift=0.3)), (8.4, L, *g(spot(B2, tag), lift=0.8))]

    def xb(t):
        w = bump(t, 2.4, 2.7, 4.7, 4.95)
        a, b = w * sin(2 * pi * 2.1 * t), w * sin(2 * pi * 2.1 * t + 2.2)     # paddling, no two paws together
        c, d = w * sin(2 * pi * 1.6 * t + 1.0), w * sin(2 * pi * 1.6 * t + 4.0)
        out = {"leg_fl_1": [-14 + 20 * a, 0, 0], "leg_fl_2": [24 + 26 * a, 0, 0], "leg_fl_paw": [-20 - 20 * a, 0, 0], "leg_fr_1": [-10 + 20 * b, 0, 0], "leg_fr_2": [20 + 26 * b, 0, 0],
               "leg_fr_paw": [-16 - 20 * b, 0, 0], "leg_bl_1": [18 * c, 0, 0], "leg_bl_2": [-16 * c, 0, 0], "leg_br_1": [18 * d, 0, 0], "leg_br_2": [-16 * d, 0, 0],
               "chest": [0, 6 * c, 0], "hips": [0, -7 * d, 0]}
        k = w if t < 2.7 else 1.0 if t < 4.7 else w
        out = {b_: [v * (k if i else 1) for i, v in enumerate(r)] for b_, r in out.items()}
        for f in ("fl", "fr"):                                         # (the paddle's own middle comes and goes with it)
            for s, m in ((f"leg_{f}_1", -14 if f == "fl" else -10), (f"leg_{f}_2", 24 if f == "fl" else 20), (f"leg_{f}_paw", -20 if f == "fl" else -16)):
                out[s][0] += m * (w - 1.0)
        wag = 9 * bump(t, 7.45, 7.6, 8.05, 8.2) * sin(2 * pi * 3.2 * (t - 7.45))
        out["hips"] = [0, out["hips"][1] + wag, 0]
        out["tail_1"] = [0, -wag * 1.4, 0]
        for b_, r in shake(t, 6.52, 7.2).items():
            out[b_] = [x + y for x, y in zip(out.get(b_, [0.0] * 3), r)]
        return out
    A = Part(ka, pa, fa, xa)
    rolls = track({0: 0.0, 1.84: -16.0, 2.02: -58.0, 2.24: -112.0, 2.48: -158.0, 4.92: -158.0, 5.3: -150.0, 5.62: -92.0, 5.85: -34.0, 6.15: 0.0, L: 0.0})
    B = Part(kb, pb, fb, xb, off=lambda t: bump(t, 1.9, 2.15, 5.55, 5.95), head_down=lambda t: (rolls(t), bump(t, 2.05, 2.35, 5.45, 5.75)))
    return L, A, B


# === cub_box_flip ========================================================================================================
# B sniffs about. A comes up on soft feet and pats its rump. B goes straight up in the air, turns round in it, lands with its back arched and its tail on end.
# Oh, it is you. Up on their hind legs, both of them, and they box, turn and turn about, a paw on a cheek, the head goes with it. Then paws on shoulders,
# and B leans in with all it has: A goes over backward onto its bottom, B falls after its own paws and sits down too. Two cubs out of breath, one look.
REARTAIL = ((52, 0), (14, 0), (4, 0), (-6, 0), (-10, 0))
LOWTAIL = ((92, 0), (16, 0), (6, 0), (-6, 0), (-10, 0))


def rear(place, nose=-62.0, hy=10.2, hz=4.4, neck=(34, 0, 0), head=(24, 0, 0), fl=(22, -62, 40), fr=(14, -52, 36), **kw):
    """Up on its hind legs, the hips over the hind feet, the forepaws before its chest."""
    p = pose(nose=nose, chest=(-4, 0, 0), neck=neck, head=head, legs={"fl": fl, "fr": fr}, **kw)
    C.put(p, place, "hips", None, C.to_stage(place, [0, hy, hz]))
    return p


def box():
    L = 9.0
    A0, A1, A2, A3, A4 = (0.0, 32.0, 0.0), (0.0, 23.5, 0.0), (1.6, 14.0, 0.0), (2.4, 13.0, 0.0), (0.0, 25.0, 0.0)
    B0, B1, B2, B3, B4 = (0.0, 0.0, 60.0), (0.0, -12.0, 180.0), (-1.6, -2.0, 180.0), (-2.4, 0.0, 180.0), (0.0, -10.5, 180.0)
    PAT, HOP, LAND, UP, FALL = 1.36, 1.44, 1.84, 3.15, 5.72
    pa = {0: A0, 0.35: A0, 1.05: A1, 2.62: A1, UP: A2, 4.95: A2, 5.25: A3, FALL: A3, FALL + 0.42: A4, L: A4}
    pb = {0: B0, HOP: B0, LAND: B1, 2.66: B1, UP + 0.05: B2, 4.95: B2, 5.25: B3, FALL: B3, FALL + 0.35: (-1.6, -4.5, 180.0), 6.3: (-1.6, -4.5, 180.0), 6.75: B4, L: B4}
    low = dict(base="stalk", up=-0.4, nose=4, neck=(4, 0, 0), head=(-8, 0, 0), ears=-0.7, tail=((14, 0), (6, 0), (-6, 0), (-10, 0), (-12, 0)))
    ka = {
        0.0: pose(), 0.35: pose(**low), 0.95: pose(**low), 1.16: pose(up=-0.3, nose=-3, neck=(6, 0, 0), ears=-0.9, chest=(0, 0, 4)),
        PAT: pose(up=-0.3, nose=0, neck=(8, 0, 0), head=(4, 0, 0), ears=-0.9, chest=(0, 0, 5), wide=0.3), 1.52: pose(up=-1.0, fwd=-1.6, nose=-4, neck=(-6, 0, 0), ears=0.9, wide=1.0),
        LAND: pose(up=-1.4, fwd=-1.8, nose=-2, neck=(-2, 0, 0), ears=0.8, wide=1.0), 2.2: pose(up=-0.8, fwd=-0.8, neck=(2, 0, 0), head=(0, 0, 10), ears=-0.6, wide=0.5),
        2.55: pose(up=-1.6, nose=4, neck=(-4, 0, 0), head=(-4, 0, 0), ears=-0.9, jaw=10, tail=UPTAIL),
        UP - 0.12: rear(A2, -50, ears=0.0, tail=REARTAIL), UP + 0.15: rear(A2, -64, ears=0.0, jaw=8, tail=REARTAIL), 4.1: rear(A2, -60, ears=0.1, jaw=10, tail=REARTAIL, neck=(34, 0, 4)),
        4.9: rear(A2, -63, ears=0.1, jaw=6, tail=REARTAIL), 5.3: rear(A3, -60, neck=(30, -10, 0), head=(20, -10, 0), ears=0.5, squint=0.5, jaw=10, tail=REARTAIL),
        5.55: rear(A3, -66, neck=(34, -10, 0), head=(20, -10, 0), ears=0.6, squint=0.5, tail=REARTAIL), FALL: rear(A3, -76, hz=5.6, neck=(40, -6, 0), head=(18, 0, 0), ears=0.8, wide=1.0, jaw=14, tail=LOWTAIL),
        FALL + 0.20: rear(A4, -66, hy=7.2, hz=1.0, neck=(40, 0, 0), head=(16, 0, 0), ears=0.9, wide=1.0, jaw=10, fl=(-14, -34, 30), fr=(-24, -24, 24), tail=LOWTAIL),
        FALL + 0.42: pose("sit", up=-0.8, nose=-6, neck=(14, 0, 0), head=(8, 0, 0), ears=0.9, lid=1.0), FALL + 0.62: pose("sit", up=0.3, neck=(-2, 0, 0), ears=0.3, jaw=10),
        6.9: pose("sit", neck=(2, 0, 0), jaw=16, ears=0.0), 7.25: pose("sit", neck=(2, 0, 0), head=(0, 0, 18), jaw=12, ears=-0.6, wide=0.3), 7.9: pose("sit", neck=(2, 0, 0), head=(0, 0, 18), jaw=9, ears=-0.6, wide=0.3),
        8.2: pose("sit", ears=-0.3), 8.6: pose(up=-0.3, ears=-0.4), L: pose(),
    }
    arch = dict(chest=(12, 0, 0), waist=(-15, 0, 0), hips=(-13, 0, 0), tail=((58, 0), (24, 0), (4, 0), (-6, 0), (-6, 0)))
    kb = {
        0.0: pose(), 0.35: pose(neck=(24, 0, 0), head=(12, 0, 0), up=-0.3), 0.8: pose(neck=(26, 10, 0), head=(16, 8, 0), up=-0.4), 1.2: pose(neck=(26, -6, 0), head=(14, -8, 0), up=-0.4),
        PAT + 0.02: pose(up=-0.6, neck=(8, 0, 0), head=(0, 0, 0), ears=1.0, wide=1.0),
        HOP + 0.02: pose(up=-2.0, neck=(-4, 0, 0), ears=1.0, wide=1.0), 1.64: pose(up=6.5, nose=-6, neck=(6, 0, 0), head=(4, 0, 0), ears=0.9, wide=1.0, jaw=18, **arch,
                                                                                legs={"fl": ((-20, 0, 14), -30, 40), "fr": ((-20, 0, -14), -30, 40), "bl": ((-16, 0, 14), 20, -20, 20), "br": ((-16, 0, -14), 20, -20, 20)}),
        LAND: pose(up=-0.8, neck=(4, 0, 0), head=(6, 0, 0), ears=1.0, wide=1.0, jaw=14, **arch), LAND + 0.14: pose(up=-1.4, neck=(6, 0, 0), head=(4, 0, 0), ears=1.0, wide=1.0, jaw=8, **arch),
        2.15: pose(up=0.6, neck=(8, 0, 0), head=(4, 0, 0), ears=0.9, wide=0.9, **arch), 2.45: pose(up=0.2, neck=(2, 0, 0), ears=-0.4, wide=0.4),
        2.68: pose(up=-1.6, nose=4, neck=(-4, 0, 0), head=(-4, 0, 0), ears=-0.9, jaw=10, tail=UPTAIL),
        UP - 0.06: rear(B2, -50, ears=0.0, tail=REARTAIL), UP + 0.2: rear(B2, -62, ears=0.0, jaw=8, tail=REARTAIL), 4.0: rear(B2, -65, ears=0.1, jaw=6, tail=REARTAIL, neck=(34, 0, -4)),
        4.9: rear(B2, -60, ears=0.1, jaw=10, tail=REARTAIL), 5.3: rear(B3, -62, neck=(32, -10, 0), head=(20, -10, 0), ears=0.5, squint=0.6, tail=REARTAIL),
        FALL: rear(B3, -52, hz=2.6, neck=(22, -10, 0), head=(20, -8, 0), ears=0.2, jaw=8, tail=REARTAIL),
        FALL + 0.24: pose(up=-1.2, nose=12, neck=(-4, 0, 0), head=(-6, 0, 0), ears=0.8, wide=0.8, tail=UPTAIL), FALL + 0.40: pose(up=-2.6, nose=10, neck=(4, 0, 0), head=(2, 0, 0), ears=0.8, lid=1.0, tail=UPTAIL),
        6.45: pose(up=-0.6, neck=(0, 0, 0), ears=0.0, jaw=8), 6.85: pose("sit", up=-0.3, neck=(4, 0, 0), jaw=14, ears=0.1), 7.45: pose("sit", neck=(2, 0, 0), jaw=16, ears=-0.2),
        7.8: pose("sit", neck=(2, 0, 0), head=(0, 0, -18), jaw=10, ears=-0.6, wide=0.3), 8.05: pose("sit", neck=(2, 0, 0), head=(0, 0, -16), jaw=6, ears=-0.6), 8.3: pose("sit", ears=-0.3), 8.7: pose(up=-0.3, ears=-0.3), L: pose(),
    }
    # who pats when: (when it lands, the paw)
    HITS_A, HITS_B = ((3.52, "fr"), (4.12, "fl"), (4.62, "fr")), ((3.82, "fr"), (4.38, "fl"), (4.86, "fr"))
    cheek = {"fl": ([-3.6, 13.4, -12.4], [-1, 0, -0.3]), "fr": ([3.6, 13.4, -12.4], [1, 0, -0.3])}            # its left paw finds the other's right cheek
    grip = {"fl": ([-3.6, 10.8, -7.4], [-0.6, 0.8, 0]), "fr": ([3.6, 10.8, -7.4], [0.6, 0.8, 0])}

    def feet(place, mine, hits):
        out = {}
        a0, a1, a2, a3, a4 = place
        for tag, m in (("fl", 1), ("fr", -1), ("bl", 1), ("br", -1)):
            n = {"bl": 0.0, "fr": 0.05, "br": 0.16, "fl": 0.1}[tag]
            sit = of_pose(CP["sit"], a4, tag)
            if mine == "a":
                k = {"br": 0.0, "fr": 0.14, "bl": 0.32, "fl": 0.46}[tag]
                rows = [(0.0, 0.34 + 0.5 * k, *g(spot(a0, tag))), (0.58 + 0.5 * k, 0.60 + 0.5 * k, *g(spot(a0, tag, dz=-4.2), lift=1.8)), (0.84 + 0.4 * k, 2.66 + n, *g(spot(a1, tag), lift=1.8))]
                if tag == "fr":                                        # the pat on the rump
                    rows[-1] = (1.02, 1.10, *g(spot(a1, tag), lift=1.6))
                    rows += [(PAT - 0.02, PAT + 0.05, *on("hips", [-2.2, 11.0, 7.0], [-0.3, 0.4, 0.9])), (1.62, 2.70, *g(spot(a1, tag, dz=1.0), lift=1.0))]
            else:
                rows = [(0.0, HOP + (0.0 if tag[0] == "b" else -0.02), *g(spot(a0, tag))), (HOP + 0.12, LAND - 0.10, "free"), (LAND + (0.0 if tag[0] == "f" else 0.05), 2.68 + n, *g(spot(a1, tag, dx=0.8 * m)))]
            if tag[0] == "b":
                rows += [(2.92 + n, 5.0 + n, *g(spot(a2, tag, dx=0.8 * m), lift=1.6)), (5.2 + n, FALL + (0.02 if mine == "a" else 0.3), *g(spot(a3, tag, dx=0.8 * m), lift=1.2))]
                if mine == "a":
                    rows += [(FALL + 0.36 + 0.5 * n, 8.25 + n, *g(sit, lift=2.4)), (8.5 + n, L, *g(spot(a4, tag), lift=0.8))]
                else:
                    rows += [(FALL + 0.62 + n, 6.3 + n, *g(spot((-1.6, -4.5, 180.0), tag), lift=1.0)), (6.62 + n, 8.35 + n, *g(sit, lift=1.2)), (8.6 + n, L, *g(spot(a4, tag), lift=0.8))]
            else:
                last = 2.86 + n
                for t, paw in hits:
                    if paw == tag:
                        rows += [(last, t - 0.13, "free"), (t, t + 0.05, *on("head", *cheek[tag]))]
                        last = t + 0.22
                rows += [(last, 5.08 + n, "free"), (5.24 + n, FALL + (0.0 if mine == "a" else 0.04), *on("chest", *grip[tag]))]
                if mine == "a":
                    rows += [(FALL + 0.14, FALL + 0.24, "free"), (FALL + 0.44 + 0.4 * n, 8.3 + n, *g(sit)), (8.55 + n, L, *g(spot(a4, tag), lift=0.6))]
                else:
                    rows += [(FALL + 0.25 + 0.4 * n, 6.36 + n, *g(spot((-1.6, -4.5, 180.0), tag, dz=-1.0, dx=0.8 * m))), (6.6 + n, 8.4 + n, *g(sit, lift=1.2)), (8.62 + n, L, *g(spot(a4, tag), lift=0.6))]
            out[tag] = rows
        return out

    def hit(t, hits, sway):
        """The head goes with each pat it takes, the shoulders after it; and they sway."""
        y = 0.0
        for a, paw in hits:
            u = (t - a) / 0.42
            if 0 < u < 1:
                y += (1 if paw == "fl" else -1) * (ss(0, 0.22, u) - ss(0.3, 1.0, u))
        b = bump(t, 3.0, 3.3, 5.3, 5.7)
        w = b * sin(2 * pi * 0.8 * t + sway)
        push = bump(t, 5.2, 5.35, 5.6, 5.75) * sin(2 * pi * 3.0 * t + sway)
        return {"head": [0, 14 * y, 16 * y], "neck": [0, 8 * y, 6 * y], "chest": [3 * push, 5 * y + 3 * w, 2 * y + 4 * w], "waist": [0, 0, -2 * w], "hips": [0, 0, -2 * w], "tail_1": [0, 14 * w, 0], "tail_3": [0, 12 * w, 0]}

    def puff(t, late):
        """Out of breath, both of them, not in step."""
        w = bump(t, 6.4, 6.8, 7.7, 8.3)
        return {"chest": [-2.4 * w * sin(2 * pi * 2.3 * t + late), 0, 0], "jaw": [4 * w * sin(2 * pi * 2.3 * t + late), 0, 0]}

    def both_of(*ds):
        out = {}
        for d in ds:
            for b, v in d.items():
                out[b] = [x + y for x, y in zip(out.get(b, [0.0] * 3), v)]
        return out
    A = Part(ka, pa, feet((A0, A1, A2, A3, A4), "a", HITS_A), lambda t: both_of(hit(t, HITS_B, 0.0), puff(t, 0.0)))
    B = Part(kb, pb, feet((B0, B1, B2, B3, B4), "b", HITS_B), lambda t: both_of(hit(t, HITS_A, 0.4), puff(t, 1.9), {"tail_2": [0, 12 * bump(t, LAND, LAND + 0.1, 2.2, 2.5) * sin(40 * t), 0]}))
    return L, A, B


# === cub_tail_stalk ======================================================================================================
# B looks out over the plain; behind it the black tuft of its tail goes left, right, left. A's eyes, then its whole head go with it. A pat: gone. Another pat:
# gone. A thinks. Then with both paws at once, and it has it, and it goes in the mouth. B stands a moment. Something is on its tail. It looks round. A keeps
# dead still, the tuft in its mouth, eyes round. Nobody moves. The mouth opens; the tuft drops; A finds something to look at far away to the side. B turns back,
# and its tail, quite by itself, taps A on the nose.
def tail():
    L = 10.6
    A0, A1, A2, A3 = (0.0, 38.0, 0.0), (0.0, 35.0, 0.0), (0.0, 29.0, 0.0), (0.0, 34.0, 0.0)
    B0 = (0.0, 0.0, 0.0)
    LEAP_AT, HAVE, BITE, SEEN, DROP, TAP = 4.16, 4.54, 4.92, 6.0, 7.2, 8.62
    pa = {0: A0, 0.6: A0, 1.3: A1, LEAP_AT: A1, HAVE: A2, 9.75: A2, 10.35: A3, L: A3}
    sway = track({0: 0.0, 0.35: 0.0, 0.95: 1.0, 1.75: -1.0, 2.5: 0.95, 2.86: -0.9, 3.36: 0.9, 3.95: -0.25, 4.35: 0.1, 4.6: 0.0, 7.6: 0.0, 8.9: 0.0, 9.3: 0.7, 9.9: -0.3, 10.3: 0.0, L: 0.0})
    low = dict(base="stalk", nose=7, hips=(-8, 0, 0), ears=-0.8, wide=0.7, tail=((20, 0), (6, 0), (-10, 0), (-16, 0), (-16, 0)))
    pin = dict(nose=13, fwd=1.0, hips=(-4, 0, 0), chest=(4, 0, 0), tail=UPTAIL)
    ka = {
        0.0: pose(), 0.35: pose(ears=-0.8, neck=(4, 0, 0)), 0.9: pose(up=0.3, neck=(4, 0, 0), head=(-12, 0, 0), **low), 2.45: pose(up=0.2, neck=(4, 0, 0), head=(-12, 0, 0), **low),
        2.66: pose(up=0.4, nose=-6, neck=(8, 0, 0), ears=-0.8, wide=0.8, chest=(0, 0, 4)), 2.82: pose(up=-1.0, nose=5, neck=(12, -6, 0), head=(6, -4, 0), ears=-0.6, wide=0.6),
        3.14: pose(up=0.4, nose=-6, neck=(8, 0, 0), ears=-0.8, wide=0.8, chest=(0, 0, -4)), 3.32: pose(up=-1.0, nose=5, neck=(12, 6, 0), head=(6, 4, 0), ears=-0.6, wide=0.6),
        3.62: pose(up=-0.2, neck=(4, 0, 0), head=(0, 0, 16), ears=-0.8, wide=0.4), 3.85: pose(up=-0.2, neck=(4, 0, 0), head=(0, 0, 16), ears=-0.8, wide=0.4), 4.02: pose(up=-1.4, fwd=-1.2, neck=(0, 0, 0), head=(-10, 0, 0), **low),
        LEAP_AT: pose(up=-1.2, fwd=-1.0, neck=(2, 0, 0), head=(-10, 0, 0), **low), 4.36: pose(up=3.0, nose=-6, neck=(12, 0, 0), head=(6, 0, 0), ears=-0.4, wide=0.6, legs=LEAP, tail=UPTAIL),
        HAVE: pose(up=-2.0, neck=(8, 0, 0), head=(4, 0, 0), ears=-0.3, wide=0.6, **pin), 4.74: pose(up=-2.4, neck=(14, 0, 0), head=(10, 0, 0), jaw=24, ears=0.0, **pin), BITE: pose(up=-2.5, neck=(16, 0, 0), head=(8, 0, 0), jaw=9, ears=0.2, squint=0.5, **pin),
        5.2: pose(up=-2.3, nose=11, fwd=-0.6, hips=(-6, 0, 0), chest=(2, 0, 0), neck=(6, 0, 0), head=(0, 0, 0), jaw=8, ears=0.5, squint=0.6, tail=UPTAIL), 5.75: pose(up=-2.3, nose=12, fwd=-0.2, hips=(-6, 0, 0), chest=(3, 0, 0), neck=(9, 0, 0), head=(2, 0, 0), jaw=8, ears=0.4, squint=0.5, tail=UPTAIL),
        SEEN: pose(up=-2.2, nose=11, hips=(-6, 0, 0), chest=(2, 0, 0), neck=(4, 0, 0), head=(-14, 0, 0), jaw=9, ears=-0.1, wide=1.0, tail=UPTAIL), DROP - 0.1: pose(up=-2.2, nose=11, hips=(-6, 0, 0), chest=(2, 0, 0), neck=(4, 0, 0), head=(-14, 0, 0), jaw=9, ears=0.5, wide=1.0, tail=UPTAIL),
        DROP + 0.12: pose(up=-2.0, nose=10, neck=(2, 0, 0), head=(-14, 0, 0), jaw=22, ears=0.5, wide=1.0, tail=UPTAIL), DROP + 0.5: pose(up=-0.8, nose=3, neck=(-4, -8, 0), head=(-8, -10, 0), jaw=4, ears=0.2, wide=0.6),
        7.98: pose("sit", neck=(-6, -22, 0), head=(-10, -26, -6), ears=-0.5), TAP - 0.04: pose("sit", neck=(-6, -22, 0), head=(-10, -28, -6), ears=-0.5), TAP + 0.1: pose("sit", up=-0.3, neck=(2, -10, 0), head=(8, -10, 0), ears=0.9, lid=1.0),
        8.95: pose("sit", neck=(-4, 0, 0), head=(4, 0, 0), ears=0.4, wide=0.5), 9.3: pose("sit", neck=(-2, 0, 0), head=(0, 0, 12), ears=-0.5), 9.75: pose("sit", neck=(0, 0, 0), ears=-0.4), 10.15: pose(up=-0.3, ears=-0.3), L: pose(),
    }
    up2 = ((20, 0), (8, 0), (-4, 0), (-10, 0), (-10, 0))
    kb = {
        0.0: pose(), 0.6: pose(neck=(-6, 0, 0), head=(2, 0, 0), ears=-0.5, tail=up2), 1.5: pose(neck=(-6, -14, 0), head=(2, -14, 0), ears=-0.5, tail=up2), 2.9: pose(neck=(-6, 10, 0), head=(2, 12, 0), ears=-0.4, tail=up2),
        4.3: pose(neck=(-5, 0, 0), ears=-0.4), HAVE + 0.02: pose(neck=(-4, 0, 0), ears=-0.4), HAVE + 0.14: pose(up=-0.8, nose=-3, neck=(-8, 0, 0), ears=0.8, wide=0.8), 4.9: pose(up=-0.3, neck=(-6, 0, 0), ears=0.5, wide=0.5),
        5.3: pose(up=-0.2, neck=(-5, 0, 0), ears=0.6), 5.55: pose(neck=(-4, 12, 0), head=(0, 16, 0), ears=0.5), SEEN: pose(side=0.6, chest=(0, 14, 0), waist=(0, -12, 0), hips=(0, -10, 0), neck=(-2, 44, 0), head=(4, 46, 0), ears=0.3, squint=0.2),
        DROP + 0.4: pose(side=0.6, chest=(0, 14, 0), waist=(0, -12, 0), hips=(0, -10, 0), neck=(-2, 44, 0), head=(6, 46, 8), ears=0.3, squint=0.5), 8.2: pose(neck=(-5, 6, 0), head=(0, 6, 0), ears=-0.2),
        8.6: pose(neck=(-6, 0, 0), ears=-0.4), 9.6: pose(neck=(-6, 0, 0), ears=-0.4), L: pose(),
    }
    fa, fb = {}, {t: [(0.0, L, *g(spot(B0, t)))] for t in C.seg}
    HOLD = 14.6
    for tag, m in (("fl", 1), ("fr", -1), ("bl", 1), ("br", -1)):
        k = {"br": 0.0, "fr": 0.14, "bl": 0.32, "fl": 0.46}[tag]
        rows = [(0.0, 0.62 + 0.6 * k, *g(spot(A0, tag))), (0.92 + 0.6 * k, LEAP_AT + 0.02, *g(spot(A1, tag), lift=1.6))]
        sit = of_pose(CP["sit"], A2, tag)
        if tag[0] == "f":
            t0 = 2.52 if tag == "fr" else 3.0                          # the two pats, each where the tuft just was
            rows[-1] = (rows[-1][0], t0, *g(spot(A1, tag), lift=1.6))
            rows += [(t0 + 0.28, t0 + 0.42, *g((-3.4 * -m if tag == "fl" else 3.0 * m, 0.0, 19.6), lift=5.0, fold=20)), (t0 + 0.70, LEAP_AT - 0.03, *g(spot(A1, tag), lift=1.8))]
            rows += [(LEAP_AT + 0.20, LEAP_AT + 0.21, "free"), (HAVE, DROP + 0.28 + (0.0 if m > 0 else 0.16), *g((1.5 * m, 0.7, HOLD + 0.4))), (DROP + 0.62 + (0.0 if m > 0 else 0.16), 9.85, *g(sit, lift=1.2)), (10.14 + 0.1 * k, L, *g(spot(A3, tag), lift=1.0))]
        else:
            rows += [(LEAP_AT + 0.10, HAVE - 0.08, "free"), (HAVE + 0.03, 7.62 + 0.4 * k, *g(spot(A2, tag, dx=0.8 * m))), (7.84 + 0.4 * k, 9.8 + 0.3 * k, *g(sit, lift=0.8)), (10.0 + 0.3 * k, L, *g(spot(A3, tag), lift=1.0))]
        fa[tag] = rows
    TIP = [0.0, 10.8, 16.2]

    def tuft_x(t):
        return sway(t) * 7.0

    def xa(t):
        follow = bump(t, 0.4, 0.8, 3.4, 3.6) * tuft_x(t - 0.06)
        w = 11 * bump(t, 3.95, 4.05, 4.14, 4.22) * sin(2 * pi * 4.2 * (t - 3.95)) + 6 * bump(t, 1.9, 2.1, 2.4, 2.55) * sin(2 * pi * 3.0 * (t - 1.9))
        tug = bump(t, BITE + 0.1, 5.05, 5.6, SEEN - 0.15)
        q = tug * sin(2 * pi * 2.7 * t)
        s = shake(t, TAP + 0.12, TAP + 0.62, hz=6.5, much=0.7)
        out = {"neck": [0, 2.0 * follow + 5 * q, 0], "head": [0, 2.4 * follow + 9 * q, 9 * q], "chest": [0, 0.3 * follow, 0], "hips": [0, w - 3 * q, 0.3 * w], "tail_1": [0, -w + 4 * q, 0], "tail_3": [0, -w, 0]}
        for b, r_ in s.items():
            out[b] = [x + y for x, y in zip(out.get(b, [0.0] * 3), r_)]
        return out

    def xb(t):
        s, late = sway(t), sway(t - 0.10)
        tug = bump(t, BITE + 0.15, 5.1, 5.6, SEEN - 0.1) * sin(2 * pi * 2.7 * t - 0.6)
        return {"tail_1": [0, 24 * s, 0], "tail_2": [0, 20 * s, 0], "tail_3": [0, 18 * late, 0], "tail_4": [0, 14 * late, 0], "tail_5": [0, 12 * late, 0], "hips": [0, 2 * tug, 2.0 * s], "waist": [0, 1.2 * tug, 0]}

    def hold(t, p, pl, other):
        """The tuft where A has it: under its paws, in its mouth, dropped; and the tap on the nose."""
        ops = [("tail_1", "rotation", 0, 1.0, 90.0), ("tail_1", "rotation", 1, 0.6, 60.0)] + [(f"tail_{i}", "rotation", ax, e, 90.0) for i in (2, 3, 4, 5) for ax, e in ((0, 1.0), (1, 0.6))]
        w = bump(t, HAVE - 0.16, HAVE - 0.01, 7.75, 8.25)
        if w > 0.0:
            floor = [0.0, 1.1, HOLD + 1.0]
            mouth = C.point(other[1], other[2], "carry")
            mouth = [mouth[0], mouth[1] + 0.2, mouth[2]]
            at = hk.mixv(floor, mouth, bump(t, BITE - 0.1, BITE + 0.02, DROP + 0.08, DROP + 0.26))
            free = C.point(p, pl, "tail_5", TIP)
            C.reach(p, pl, "tail_5", TIP, hk.mixv(free, at, w), ops, rounds=16)
        v = bump(t, 8.3, TAP, TAP + 0.05, 8.95)
        if v > 0.0:
            nose = C.point(other[1], other[2], "nose", [0.0, 13.6, -17.2])
            free = C.point(p, pl, "tail_5", TIP)
            at = hk.mixv(free, nose, v)
            at[1] += 5.0 * sin(pi * min(1.0, v)) * (1.0 if t < TAP else 0.3)
            C.reach(p, pl, "tail_5", TIP, at, ops, rounds=16)
    A = Part(ka, pa, fa, xa)
    B = Part(kb, {0: B0, L: B0}, fb, xb, look=hold)
    return L, A, B


# === play_wrestle: come and play! ========================================================================================
# It stands before a sibling. Down go its elbows, up goes its rump, the rump wags. Nothing? A hop to one side, all four feet off the ground, and down again,
# lower. A hop to the other side. It waits with its head on one side: well?
def invite():
    L = 5.0
    P0, PL, PR = (0.0, 0.0, 0.0), (3.6, 0.6, -14.0), (-3.4, 0.4, 14.0)
    path = {0: P0, 1.22: P0, 1.52: PL, 2.42: PL, 2.76: PR, 4.05: PR, 4.5: P0, L: P0}
    bent = ((38, 0), (14, 0), (-10, 0), (-16, 0), (-14, 0))
    bow = lambda much=1.0, **kw: pose(**{**dict(up=-2.6 * much, nose=17 * much, fwd=-1.4 * much, hips=(-4 * much, 0, 0), neck=(-12 * much, 0, 0), head=(-6 * much, 0, 0), ears=-0.9, wide=0.5, tail=bent), **kw})  # noqa: E731
    air = lambda s: pose(up=4.2, nose=-7, roll=-5 * s, neck=(2, 0, 0), head=(0, 0, 8 * s), ears=0.3, jaw=16, wide=0.7, tail=bent,  # noqa: E731
                         legs={"fl": ((-34, 0, 8), -40, 40), "fr": ((-30, 0, -8), -44, 42), "bl": ((-6, 0, 8), 22, -20, 26), "br": ((-2, 0, -8), 20, -20, 24)})
    k = {
        0.0: pose(), 0.22: pose(up=0.4, nose=-3, neck=(-2, 0, 0), ears=-0.8, wide=0.4), 0.48: bow(jaw=6), 0.9: bow(1.05, jaw=12), 1.08: bow(1.12, up=-3.4, jaw=8, ears=-0.6),
        1.22: pose(up=-1.4, nose=2, neck=(-2, 0, 0), ears=-0.3, tail=bent), 1.37: air(1), 1.52: pose(up=-1.6, nose=5, neck=(4, 0, 0), ears=0.4, tail=bent), 1.74: bow(1.12, neck=(-14, 8, 0), head=(-8, 8, 0), jaw=14),
        2.14: bow(1.1, neck=(-14, 8, 0), head=(-8, 8, 0), jaw=12), 2.30: bow(1.12, up=-3.4, jaw=8, ears=-0.6), 2.44: pose(up=-1.4, nose=2, neck=(-2, 0, 0), ears=-0.3, tail=bent), 2.60: air(-1),
        2.76: pose(up=-1.6, nose=5, neck=(4, 0, 0), ears=0.4, tail=bent), 2.98: bow(1.0, neck=(-14, -8, 0), head=(-8, -8, 0), jaw=8), 3.24: bow(1.0, neck=(-14, -8, 0), head=(-8, -8, 0), jaw=0),
        3.46: bow(0.96, neck=(-13, -8, 0), head=(-6, -8, 20), jaw=0, wide=0.8), 3.86: bow(0.96, neck=(-13, -8, 0), head=(-6, -8, 20), jaw=0, wide=0.8), 4.2: pose(up=-0.4, nose=3, ears=-0.4), 4.65: pose(ears=-0.3), L: pose(),
    }
    feet = {}
    for tag, n in (("fl", 0.0), ("fr", 0.03), ("bl", 0.05), ("br", 0.02)):
        hind = tag[0] == "b"
        out = {"dz": -4.0} if not hind else {}
        up, dn = (0.03, 0.02) if hind else (-0.02, -0.02)
        if hind:
            feet[tag] = [(0.0, 1.24 + up, *g(spot(P0, tag))), (1.36, 1.38, "free"), (1.52 + dn, 2.46 + up, *g(spot(PL, tag))), (2.59, 2.61, "free"), (2.76 + dn, 4.08 + n, *g(spot(PR, tag))), (4.34 + n, L, *g(spot(P0, tag), lift=1.0))]
        else:
            feet[tag] = [(0.0, 0.22 + n, *g(spot(P0, tag))), (0.44 + n, 1.16 + up, *g(spot(P0, tag, **out), lift=0.8)), (1.36, 1.38, "free"), (1.52 + dn, 1.56 + n, *g(spot(PL, tag))), (1.70 + n, 2.38 + up, *g(spot(PL, tag, **out), lift=0.3)),
                         (2.59, 2.61, "free"), (2.76 + dn, 2.80 + n, *g(spot(PR, tag))), (2.94 + n, 4.0 + 2 * n, *g(spot(PR, tag, **out), lift=0.3)), (4.26 + 3 * n, L, *g(spot(P0, tag), lift=1.0))]

    def extra(t):
        w = 11 * (bump(t, 0.44, 0.58, 0.98, 1.1) + bump(t, 1.68, 1.8, 2.16, 2.3) + 0.6 * bump(t, 2.92, 3.02, 3.2, 3.36)) * sin(2 * pi * 3.0 * t)
        return {"hips": [0, w, 0.3 * w], "waist": [0, -0.4 * w, 0], "tail_1": [0, -1.3 * w, 0], "tail_3": [0, -w, 0]}
    return L, Part(k, path, feet, extra)


SOLOS = {"play_wrestle": invite}
GAMES = {"cub_pounce_tumble": tumble, "cub_box_flip": box, "cub_tail_stalk": tail}
CLIPS = {"cub_pounce_tumble": "duet_pounce", "cub_box_flip": "duet_box", "cub_tail_stalk": "duet_tail"}


@lru_cache(maxsize=None)
def game(name):
    return (SOLOS.get(name) or GAMES[name])()


@lru_cache(maxsize=None)
def both(name, t):
    """A and B at t: B first (A's paws stand on it), then what of B's touches A."""
    if name in SOLOS:
        return (game(name)[1].play(t),)
    _, A, B = game(name)
    pb = B.play(t)
    pa = A.play(t, (C, *pb))
    if B.look or any(r[2] == "hide" for rows in B.feet.s.values() for r in rows):
        pb = B.play(t, (C, *pa))
    return pa, pb


def _boxes(job):
    return tuple(C.boxes(*w) for w in both(*job))


def _pose(job):
    out = []
    for p, _ in both(*job):
        p = hk.copy_pose(p)
        p["root"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
        out.append(p)
    return out


def actors(rows, ts):
    import hunt_film as hf
    pick = lambda t: rows[min(range(len(ts)), key=lambda i: abs(ts[i] - t))]  # noqa: E731
    return [hf.Actor("lion_cub", lambda t, i=i: pick(t)[i]) for i in range(len(rows[0]))]


def bake(names, rate=30):
    for name in names:
        if name in SOLOS:
            L, one = game(name)
            fr = many(_pose, [(name, i / rate) for i in range(round(L * rate) + 1)])
            f = hk.ASSETS / "animations/entity/lion_cub.animation.json"
            raw = f.read_text(encoding="utf-8")
            data = json.loads(raw)
            for i, (p,) in enumerate(fr):                              # (no stage in the game for one alone: its hops are its root's)
                x, z, yaw = one.at(i / rate)
                q = hk.copy_pose(p)
                q["root"]["rotation"] = [0.0, -yaw, 0.0]
                d = hk.vsub(C.point(p, (x, z, yaw), "head"), C.point(q, (0.0, 0.0, 0.0), "head"))
                p["root"] = {"rotation": [0.0, -yaw, 0.0], "position": [d[0], 0.0, d[2]]}
            made = hk.thin(hk.bake(L, [p for p, in fr], lambda t: [0.0, 0.0, 0.0], rate))
            made.pop("timeline")
            data["animations"][name] = made
            hk.write_as(f, raw, data)
            print("baked", name)
            continue
        L, A, B = game(name)
        fr = many(_pose, [(name, i / rate) for i in range(round(L * rate) + 1)])
        rows = [[p.at(k / 20) for k in range(round(L * 20) + 1)] for p in (A, B)]
        mx, mz = [(min(r[i] for q in rows for r in q) + max(r[i] for q in rows for r in q)) / 2 for i in (0, 1)]
        clips = [hk.thin(hk.bake(L, [f[i] for f in fr], lambda t, p=p: [p.at(t)[0] - mx, p.at(t)[1] - mz, p.at(t)[2]], rate)) for i, p in enumerate((A, B))]
        plan = json.loads((hk.ASSETS / "body_plans/lion_cub.json").read_text(encoding="utf-8"))["duets"]
        spec = {**plan[name], **SPECS[name]}
        hk.write_duet(C, C, name, *clips, spec, plan["about"])
        print("baked", name)


SPECS = {
    "cub_pounce_tumble": {
        "about": "A leaps on B, who goes over on its back; they wrestle, B's paws at A's face; a kick sets A down on its bottom, amazed; B shakes and bows. Made by tools/lion_cub_play.py.",
        "arena_radius": 41.0,
        "beats": [{"t": 1.42, "name": "leap", "kind": "event"}, {"t": 1.8, "name": "on its shoulder", "kind": "contact", "bone_a": "leg_fl_paw", "bone_b": "chest", "max_gap": 2.8},
                  {"t": 5.1, "name": "kick", "kind": "event"}]},
    "cub_box_flip": {
        "about": "A comes up behind B and pats its rump: B leaps up, turns in the air, arched; then both stand up and box, a pat each in turn, paws on shoulders, until A goes over on its bottom and B after it; two cubs out of breath. Made by tools/lion_cub_play.py.",
        "arena_radius": 41.0,
        "beats": [{"t": 1.38, "name": "a pat on the rump", "kind": "contact", "bone_a": "leg_fr_paw", "bone_b": "hips", "max_gap": 2.8}, {"t": 1.64, "name": "up in the air", "kind": "event"},
                  {"t": 3.54, "name": "a pat", "kind": "contact", "bone_a": "leg_fr_paw", "bone_b": "head", "max_gap": 2.8}, {"t": 3.84, "name": "one back", "kind": "contact", "bone_a": "head", "bone_b": "leg_fr_paw", "max_gap": 2.8},
                  {"t": 5.5, "name": "paws on shoulders", "kind": "contact", "bone_a": "leg_fl_paw", "bone_b": "chest", "max_gap": 2.8}, {"t": 6.14, "name": "down they go", "kind": "event"}]},
    "cub_tail_stalk": {
        "about": "The tuft of B's tail goes left and right; A pats at it twice and misses, leaps, has it in its mouth; B looks round; A keeps dead still, lets go, looks elsewhere; the tail taps it on the nose. Made by tools/lion_cub_play.py.",
        "arena_radius": 41.0,
        "beats": [{"t": 4.16, "name": "the leap", "kind": "event"}, {"t": 4.65, "name": "it has it", "kind": "contact", "bone_a": "leg_fl_paw", "bone_b": "tail_5", "max_gap": 2.8},
                  {"t": 6.0, "name": "B looks round", "kind": "event"}, {"t": 8.62, "name": "a tap on the nose", "kind": "contact", "bone_a": "head", "bone_b": "tail_5", "max_gap": 2.8}]},
}


def main(argv):
    if argv[0] == "bake":
        return bake(argv[1:] or [*GAMES, *SOLOS])
    import hunt_film as hf
    what, name = argv[:2]
    L = game(name)[0]
    if what == "deep":
        ts = [i / 20 for i in range(int(L * 20) + 1)]
        who = [both(name, t) for t in ts]
        for i, n in zip(range(len(who[0])), "AB"):
            print(n, "lowest", sorted((round(C.low(*w[i])[0], 2), t, C.low(*w[i])[1]) for t, w in zip(ts, who))[:3])
            jumps = []
            for b in ("body", "head", *(C.seg[t][-1] for t in C.seg), "tail_5"):
                q = [C.point(*w[i], b) for w in who]
                jumps += [(round(math.dist([2 * a - c for a, c in zip(q[k], q[k - 1])], q[k + 1]), 1), ts[k], b) for k in range(1, len(q) - 1)]
            print(n, "jerks", sorted(jumps, reverse=True)[:9])
        if name in SOLOS:
            return
        deep = {}
        for t, (d, _) in hk.depths([(t, C.boxes(*a), C.boxes(*b)) for t, (a, b) in list(zip(ts, who))[::3]], workers=5).items():
            for k, v in d.items():
                deep.setdefault(k, []).append((round(v, 1), t))
        for k, v in sorted(deep.items(), key=lambda kv: -max(kv[1])[0])[:10]:
            print("  in each other", k, max(v), "from", min(x[1] for x in v), "to", max(x[1] for x in v))
        return
    cams = next((tuple(a.split(",")) for a in argv[2:] if a.split(",")[0] in hf.CAMS), ("side", "three"))
    zoom = next((float(a[5:]) for a in argv if a.startswith("zoom=")), 1.0)
    if what == "sheet":
        a, b, n, out = float(argv[2]), float(argv[3]), int(argv[4]), argv[5]
        ts = [round(a + (b - a) * i / max(1, n - 1), 3) for i in range(n)]
        rows = many(_boxes, [(name, t) for t in ts])
        hf.stills(actors(rows, ts), ts, out, cams=cams, cols=6, w=400, h=290, zoom=zoom, black="black" in argv)
    else:
        ts = [i / 30 for i in range(int(L * 30) + 1)]
        rows = many(_boxes, [(name, t) for t in ts])
        hf.film(actors(rows, ts), L, argv[2], cams=cams, slow=0, fps=30, w=760, h=560, zoom=zoom)


if __name__ == "__main__":
    main(sys.argv[1:])
