"""The cub that copies her: a duet of a lying lioness and a cub (2026-12-23, the user: the family watches her hunt).

The story: far off a lioness creeps up on her prey. The cub sees how she does it and creeps too, belly low, rump far too high, and
freezes with a paw in the air as she does. Its rump begins to wag: now! A big paw comes down on its back. The one who lies there
does not take her eyes off the hunt. She draws the cub in, it wriggles, gives up, sighs. She lifts the paw; the rump comes up; down
comes the paw again, and there it stays. Only then does she look at it, once. Real: cubs on a hunt give it away by running ahead (Schaller 1972), and learn by watching.

A is the cub, B the lioness. Seconds; the stage as in hunt_kit (she lies at 0, 0 looking along -z; the cub at her left).

    python tools/lion_cub_copies_duet.py sheet A B N OUT [views] [black] [zoom=N]
    python tools/lion_cub_copies_duet.py film OUT [front,three2] [how many times slower the second showing is]
    python tools/lion_cub_copies_duet.py deep
    python tools/lion_cub_copies_duet.py bake       both clips and the duet into the game (then: python tools/duets.py write lion_cub)
"""
import math
import sys
from functools import lru_cache
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import hunt_kit as hk  # noqa: E402

LEN = 14.0
C, L = hk.Actor("lion_cub"), hk.Actor("lioness")
CP = {k: hk.clip_pose(C.anims, k, t) for k, t in (("sit", 0.0), ("stalk", 0.3), ("rest", 0.0), ("idle", 0.0))}
X0, Z0 = 15.5, -12.0                 # where the cub sits
GO = 8.0                           # how far it creeps
BACK, IN = 3.5, 0.2                 # how far she draws it back, and in to her
LP = (0.0, 0.0, 0.0)


def rots(p, **kw):
    for b, r in kw.items():
        p.setdefault(b, {})["rotation"] = [float(v) for v in r]


def tail(p, *rows):
    for i, r in enumerate(rows):
        p[f"tail_{i + 1}"] = {"rotation": [float(v) for v in r]}


def face(p, left=0.0, right=None, jaw=0.0, lid=0.0):
    """ears: 0 up and forward, 1 pinned back, -1 out to the side and down."""
    right = left if right is None else right
    for s, e, k in (("left", left, 1), ("right", right, -1)):
        r = (-30 * e, -18 * e * k, 18 * e * k) if e >= 0 else (6 * e, 10 * e * k, 52 * e * k)
        rots(p, **{f"ear_{s}": r})
        p[f"ulid_{s}"] = {"position": [0.0, -lid, 0.0]}
    rots(p, jaw=(jaw, 0, 0))


def body(p, up, nose=0.0, roll=0.0, yaw=0.0, fwd=0.0, side=0.0):
    """The cub's trunk: how high over its standing height (px), nose - up + down."""
    p["body"] = {"rotation": [nose, yaw, roll], "position": [side, up, -fwd]}


def legs(clip):
    """The legs as that clip bends them (a leg put on the ground keeps the bend it starts from)."""
    return {b: hk.copy_pose(CP[clip]).get(b, {"rotation": [0.0] * 3}) for t in C.seg for b in C.seg[t]}


# --- the cub's key poses (its legs are put on the ground after) -----------------------------------------------------------
def c_sit(neck=0.0, head=0.0, ears=0.0, look=0.0, lid=0.0):
    p = hk.copy_pose(CP["sit"])
    hk.add(p, "neck", rotation=[neck, -look * 0.4, 0])
    hk.add(p, "head", rotation=[head, -look * 0.6, 0])
    face(p, ears, lid=lid)
    return p


def c_creep(up=-4.2, nose=9.0, hips=-10.0, neck=20.0, head=-30.0, look=0.0, wag=0.0, tails=(34, 6, -14, -22, -22), ears=0.15, fwd=0.0, jaw=0.0):
    """Belly low, chin low, rump far too high."""
    p = legs("stalk")
    body(p, up, nose, fwd=fwd)
    rots(p, chest=(4, 0, 0), waist=(-2, -wag * 0.5, 0), hips=(hips, wag, 0), neck=(neck, -look * 0.4, 0), head=(head, -look * 0.6, 0))
    tail(p, *[(v, wag * -0.7 + 0.0, 0) for v in tails])
    face(p, ears, jaw=jaw)
    return p


def c_flat(up=-6.6, neck=10.0, head=-6.0, look=0.0, ears=-1.0, hips=4.0, wag=0.0, lid=0.0, tails=(24, 0, 6, 0, -8), jaw=0.0, roll=0.0, nose=0.0):
    """Squashed under the paw."""
    p = legs("stalk")
    body(p, up, nose, roll=roll)
    rots(p, chest=(0, 0, 0), waist=(0, wag * 0.6, 0), hips=(hips, wag, 0), neck=(neck, -look * 0.4, 0), head=(head, -look * 0.6, 0))
    tail(p, *[(v, -wag, 0) for v in tails])
    face(p, ears, jaw=jaw, lid=lid)
    return p


def c_rest(neck=0.0, head=0.0, look=0.0, ears=0.0, lid=0.0, up=0.0, hips=0.0, nose=0.0):
    p = hk.copy_pose(CP["rest"])
    hk.add(p, "neck", rotation=[neck, -look * 0.4, 0])
    hk.add(p, "head", rotation=[head, -look * 0.6, 0])
    hk.add(p, "body", position=[0, up, 0], rotation=[nose, 0, 0])
    hk.add(p, "tail_1", rotation=[1.6 * nose, 0, 0])
    hk.add(p, "hips", rotation=[hips, 0, 0])
    face(p, ears, lid=lid)
    return p


PATH = {0: (X0, Z0, 0), 1.35: (X0, Z0, 0), 2.0: (X0, Z0 - 0.5 * GO, 0), 2.45: (X0, Z0 - 0.5 * GO, 0), 3.05: (X0, Z0 - GO, 0),
        5.45: (X0, Z0 - GO, 0), 6.0: (X0 - IN, Z0 - GO + BACK, 0), LEN: (X0 - IN, Z0 - GO + BACK, 0)}
_path = hk.track(PATH)


def cpl(t):
    return tuple(hk.stage_line(_path, t))                              # (as the game plays it: straight from tick to tick)


def home(tag, t, dx=0.0, dz=0.0):
    """Where a foot stands under the cub as it is placed at t."""
    h = C.home[tag]
    q = C.to_stage(cpl(t), [h[0] + dx, h[1], h[2] + dz])
    return (q[0], 0.0, q[2])


def rest_foot(tag, t, clip="rest"):
    q = C.point(CP[clip], cpl(t), C.seg[tag][-1])
    return (q[0], q[1] - C.home[tag][1], q[2])


C_KEYS = {
    0.0: c_sit(), 0.45: c_sit(-6, 4, 0.0), 0.8: c_sit(4, -10, -0.05), 1.1: c_sit(16, -20, 0.1),
    1.5: c_creep(-4.4, 10, -8, 14, -26), 2.0: c_creep(-3.9, 15, -14, 16, -34), 2.1: c_creep(-4.0, 15, -14, 17, -35), 2.42: c_creep(-4.0, 15, -14, 17, -35),
    2.8: c_creep(-3.8, 14, -13, 16, -33), 3.1: c_creep(-3.2, 16, -18, 17, -36, tails=(44, 6, -16, -26, -26)),
    3.9: c_creep(-3.1, 17, -20, 17, -38, ears=0.35, tails=(48, 4, -16, -26, -26)), 4.06: c_creep(-4.8, 14, -14, 14, -32, ears=0.4, fwd=1.2),
    4.15: c_flat(-5.9, 24, 2, ears=-0.6, lid=1.0, hips=10, tails=(40, -30, -30, 0, 0)), 4.3: c_flat(-5.7, 20, -4, ears=-1.0, lid=1.0, hips=2, tails=(20, 10, 10, 0, 0)),
    4.65: c_flat(-5.8, 18, -4, ears=-1.0, lid=0.7), 4.9: c_flat(-5.7, 4, -10, 0, ears=-0.4), 5.2: c_flat(-5.7, -8, -16, -40, ears=0.2, jaw=0),
    5.45: c_flat(-5.7, -6, -13, -36, ears=0.0), 5.7: c_flat(-5.7, 14, -8, 0, ears=-0.8), 6.05: c_rest(0, 4, 0, -0.6),
    6.5: c_rest(18, 6, 0, -1.0, lid=0.5), 6.95: c_rest(20, 8, 0, -1.0, lid=0.9), 7.25: c_rest(12, -4, 0, -0.2), 7.45: c_rest(2, -4, 0, 0.0),
    7.72: c_rest(6, -20, 0, 0.1, up=1.2, hips=-6, nose=13), 7.98: c_rest(6, -26, 0, 0.1, up=1.8, hips=-8, nose=20), 8.13: c_rest(6, -8, 0, -0.9, lid=0.4), 8.5: c_rest(12, 2, 0, -0.8, lid=0.3),
    9.0: c_rest(12, 0, 0, -0.2), 9.4: c_rest(12, 0, 0, -0.3), 9.55: c_rest(14, 3, 0, -0.9, lid=1.0), 9.75: c_rest(14, 2, 0, -0.8, lid=0.8), 10.0: c_rest(11, -1, 0, -0.1),
    11.2: c_rest(9, -2, 0, 0.0), 11.35: c_rest(9, -2, 0, 0.0, lid=1.0), 11.5: c_rest(9, -2, 0, 0.0), 12.6: c_rest(9, -3, 0, 0.0), 13.3: c_rest(3, -2, 0, 0.0), LEN: hk.copy_pose(CP["rest"]),
}


def g(at, **o):
    return "ground", at, o


def rows(tag):
    """What each of the cub's feet stands on: sitting, two sneaking steps with a stop between, under the paw, drawn in, at rest."""
    front = tag[0] == "f"
    sit = rest_foot(tag, 0.0, "sit")
    a, b = home(tag, 1.9, dz=-0.5 if front else -1.5), home(tag, 3.05, dz=-5.0 if front else 0.5)
    flat = home(tag, 4.2, dx=(1.5 if tag[1] == "l" else -1.5), dz=-7.0 if front else 1.5)
    rest = rest_foot(tag, 6.2)
    n = {"br": 0.0, "fr": 0.2, "bl": 0.42, "fl": 0.62}[tag]
    s1, s2 = 1.2 + n * 0.75, 2.36 + n * 0.75
    r = [(0.0, s1, *g(sit)), (s1 + 0.3, s2, *g(a, lift=2.6))]
    if tag == "fl":                                                   # the paw it freezes with
        r = [(0.0, 1.66, *g(sit)), (1.98, 2.42, *g((a[0] + 0.5, 4.6, a[2] - 3.0), toe=-40, lift=1.0)), (2.62, 2.8, *g(a, lift=0.0))]
        s2 = 2.8
    r.append((s2 + 0.26, 3.98, *g(b, lift=2.2)))
    r.append((4.12, 5.45, *g(flat, lift=0.6)))
    r.append((6.05 if front else 6.25, LEN, *g(rest, lift=0.8)))
    return r


C_FEET = hk.Feet(C, {t: rows(t) for t in ("fl", "fr", "bl", "br")})
C_SCORE = hk.Score(C, {t: (p, cpl(t)) for t, p in C_KEYS.items()}, PATH, lag={"tail_2": 0.03, "tail_3": 0.06, "tail_4": 0.09, "tail_5": 0.12, "ear": 0.03})


def home_now(tag, t):
    """Where that foot stands at t, straight between its places."""
    rs, i = C_FEET.s[tag], 0
    while i + 1 < len(rs) and t >= rs[i + 1][0]:
        i += 1
    a = C_FEET.spot(tag, rs[i], None)[0]
    if t <= rs[i][1] or i + 1 >= len(rs):
        return a
    return hk.mixv(a, C_FEET.spot(tag, rs[i + 1], None)[0], hk.mk.ease(hk.clamp((t - rs[i][1]) / max(1e-6, rs[i + 1][0] - rs[i][1]))))


def wag(t):
    """The rump's wag before the leap, quicker and quicker; and its wriggle under the paw."""
    a = 13.0 * hk.ss(3.1, 3.35, t) * (1 - hk.ss(3.92, 4.06, t)) * math.sin(2 * math.pi * (3.0 * (t - 3.1) + 1.4 * (t - 3.1) ** 2))
    b = 11.0 * hk.ss(4.85, 4.95, t) * (1 - hk.ss(5.35, 5.5, t)) * math.sin(2 * math.pi * 3.6 * (t - 4.85))
    return a, b


@lru_cache(maxsize=None)
def cub(t):
    a, b = wag(t)
    w = a + b
    breath = math.sin(2 * math.pi * t / 1.9)
    extra = {"hips": [0, w, 0.35 * w], "waist": [0, -0.45 * w, 0], "tail_1": [0, -1.0 * w, 0], "tail_2": [0, -0.6 * w, 0], "chest": [0, -0.25 * b, 0],
             "tail_4": [0, 10 * math.sin(2 * math.pi * t / 1.3), 0], "tail_5": [0, 14 * math.sin(2 * math.pi * t / 1.3 - 0.8), 0], "neck": [0.5 * breath, 0, 0]}
    # (the sigh: all of it sinks a little more)
    extra["chest"][0] += -4.0 * hk.ss(6.3, 6.5, t) * (1 - hk.ss(6.5, 7.0, t))
    pl = cpl(t)
    p = C_SCORE.pose(t, pl, extra)
    if t > 6.02:
        d = C.low(p, pl, only=("chest", "waist", "hips", "body"))[0]
        if d < -0.4:
            hk.add(p, "body", position=[0, -d - 0.4, 0])
    for tag in ("bl", "br", "fl", "fr"):                                          # low on its legs its knees stand up beside it, never into the ground
        k = hk.ss(*((2.8, 3.1) if tag == "fl" else (1.2, 1.5)), t) * (1 - hk.ss(5.4, 5.8, t))      # (the near paw is in the air till then)
        if k > 0:
            q = hk.copy_pose(p)
            C.leg(q, pl, tag, at=home_now(tag, t))
            for b in C.seg[tag]:
                a = p.get(b, {}).get("rotation", [0.0] * 3)
                p[b] = {"rotation": hk.mixv(a, hk.nearest_turn(q[b]["rotation"], a), k)}
    C_FEET.put(t, p, pl)
    return p, pl


# --- the lioness ----------------------------------------------------------------------------------------------------------
def l_key(neck=0.0, head=0.0, look=0.0, el=0.0, er=0.0, lean=0.0, roll=0.0, up=0.0, tip=0.0, turn=0.0):
    p = hk.clip_pose(L.anims, "rest", 0.0)
    hk.add(p, "chest", rotation=[lean, turn, roll])
    hk.add(p, "neck", rotation=[neck - 0.8 * lean, -0.4 * look - 0.5 * turn, -0.6 * roll])
    hk.add(p, "head", rotation=[head, -0.6 * look - 0.5 * turn, -0.4 * roll])
    hk.add(p, "tail_5", rotation=[0, tip, 0])
    face(p, el, er)
    return p


UPN = -15.0                         # her neck lifted: she watches (LionModel.NECK_LIFT: the game adds it itself, so the baked clip leaves it out)
L_KEYS = {
    0.0: l_key(UPN), 0.7: l_key(UPN, 9), 1.6: l_key(UPN - 2, 10), 2.3: l_key(UPN, 9), 2.6: l_key(UPN, 9, el=0.9), 3.4: l_key(UPN, 9, el=1.0),
    3.8: l_key(UPN, 8, el=0.8, roll=2, lean=-4, turn=-6), 4.12: l_key(UPN, 9, el=0.5, roll=-3, lean=4, turn=-14), 4.4: l_key(UPN, 9, el=0.5, roll=-2, lean=2, turn=-13),
    5.4: l_key(UPN, 9, el=0.6, roll=-2, lean=2, turn=-13), 6.0: l_key(UPN, 9, el=0.3, roll=1, lean=0, turn=-4), 6.5: l_key(UPN, 9, el=0.3, turn=-4),
    7.3: l_key(UPN, 9, turn=-4), 7.8: l_key(UPN, 9, el=1.0, turn=-4), 8.3: l_key(UPN, 9, el=0.7, turn=-5), 8.75: l_key(UPN, 9, turn=-5), 9.1: l_key(-9, 16, 40, turn=-4), 9.7: l_key(-9, 17, 42, turn=-4), 10.05: l_key(UPN - 1, 9, turn=-4),
    11.6: l_key(UPN, 9, turn=-4), 12.0: l_key(UPN, 9, el=0.8, turn=-4), 12.5: l_key(UPN, 9, turn=-3), 13.2: l_key(UPN, 6), LEN: l_key(UPN),
}
L_SCORE = hk.Score(L, {t: (p, LP) for t, p in L_KEYS.items()}, {0: LP, LEN: LP})
CP_L = hk.clip_pose(L.anims, "rest", 0.0)
BACKSPOT = [0.0, 13.6, -3.6]        # on the cub's trunk: over its shoulders
HOME = 12.6                         # she takes her paw back
PAD = 1.9                           # her wrist over what her pads lie on


def paw(t):
    """Her left wrist on the stage, and how much her arm does what this says (0: it lies as she rests)."""
    lie = L.point(CP_L, LP, "leg_fl_paw")

    def on(u):
        q = C.point(*cub(u), "chest", BACKSPOT)
        return [q[0] - 1.0, q[1] + PAD, q[2]]
    up1 = [X0 - 2.0, 17.0, Z0 - GO - 1.5]
    q = on(7.4)
    up2 = [q[0] - 1.0, q[1] + 5.5, q[2] + 0.5]
    if t < 3.6:
        return lie, 0.0
    if t < 3.96:
        w = hk.mk.ease((t - 3.6) / 0.36)
        q = hk.mixv(lie, up1, w)
        return [q[0], q[1] + 2.0 * math.sin(math.pi * w), q[2]], hk.ss(3.6, 3.86, t)
    if t < 4.13:
        return hk.mixv(up1, on(4.13), ((t - 3.96) / 0.17) ** 2), 1.0
    if t < 7.4:
        return on(t), 1.0
    if t < 7.66:
        return hk.mixv(on(7.4), up2, hk.mk.ease((t - 7.4) / 0.26)), 1.0
    if t < 8.0:
        return up2, 1.0
    if t < 8.13:
        return hk.mixv(up2, on(8.13), ((t - 8.0) / 0.13) ** 2), 1.0
    if t < HOME:
        return on(t), 1.0
    if t > HOME + 0.9:
        return lie, 0.0
    w = hk.mk.ease((t - HOME) / 0.9)                                   # and home: up off its back, over and down between them
    q = hk.mixv(on(HOME), lie, w)
    return [q[0], q[1] + 4.0 * math.sin(math.pi * min(1.0, 1.25 * w)) if w < 0.8 else q[1], q[2]], 1.0 - hk.ss(HOME + 0.45, HOME + 0.9, t)


def frame(d, f):
    """The turn of a thing whose first way is d and whose second lies nearest f, as columns."""
    d = hk.unit(d)
    f = hk.unit([b - hk.clamp(sum(x * y for x, y in zip(d, f)), -9e9, 9e9) * a for a, b in zip(d, f)])
    c = hk.cross(d, f)
    return [[d[i], f[i], c[i]] for i in range(3)]


def arm(p, at, pole, toes, up):
    """Her left arm by the triangle of its two bones: the wrist at at, the elbow on the side pole, the toes and the back of the paw
    as they should be, as far as a wrist gives. The front of a leg looks away from its elbow."""
    up_b, fore, hand = L.seg["fl"]
    S = L.point(p, LP, up_b)
    rest = [hk.vsub(L.piv[fore], L.piv[up_b]), hk.vsub(L.piv[hand], L.piv[fore])]
    a, b = hk.vlen(rest[0]), hk.vlen(rest[1])
    to = hk.vsub(at, S)
    n = hk.clamp(hk.vlen(to), abs(a - b) + 0.2, a + b - 0.05)
    to = hk.unit(to)
    x = (a * a - b * b + n * n) / (2 * n)
    pole = hk.unit([v - sum(i * j for i, j in zip(pole, to)) * w for v, w in zip(pole, to)])
    h = math.sqrt(max(0.0, a * a - x * x))
    E = [s + x * d + h * o for s, d, o in zip(S, to, pole)]
    T = [s + n * d for s, d in zip(S, to)]
    for bone, r, d in ((up_b, rest[0], hk.vsub(E, S)), (fore, rest[1], hk.vsub(T, E))):
        want = hk.mat_mul(frame(d, [-c for c in pole]), hk.transpose(frame(r, [0, 0, -1])))
        par = L.turned(p, LP, L.parent[bone])
        p[bone] = {"rotation": list(hk.rot(hk.mat_mul(hk.transpose(par), want)))}
    want = hk.mat_mul(frame(up, toes), hk.transpose(frame([0, 1, 0], [0, 0, -1])))
    q = hk.quat(hk.mat_mul(hk.transpose(L.turned(p, LP, fore)), want))
    an = 2.0 * hk.vlen(hk.qlog(q))
    q = hk.slerp((1.0, 0.0, 0.0, 0.0), q, min(1.0, math.radians(155.0) / max(1e-6, an)))
    p[hand] = {"rotation": list(hk.rot(hk.qmat(q)))}
    return hk.vlen(hk.vsub(at, T)), math.degrees(an)


NOTES = []


@lru_cache(maxsize=None)
def lioness(t):
    breath = math.sin(2 * math.pi * t / 3.2)
    tap = 26 * sum(math.exp(-((t - k) / 0.11) ** 2) for k in (1.0, 2.9, 5.6, 7.1, 9.0, 11.0, 12.2))
    p = L_SCORE.pose(t, LP, {"chest": [0.5 * breath, 0, 0], "neck": [-0.5 * breath, 0, 0], "tail_4": [0, 0.6 * tap, 0], "tail_5": [0, tap, 0]})
    for tag in ("fr", "bl", "br"):                                     # what she lies on stays where it lies when her chest goes
        L.steer(p, LP, tag, L.point(CP_L, LP, L.seg[tag][-1]), 1.0)
    at, w = paw(t)
    if w > 0:
        old = {b: p[b]["rotation"] for b in L.seg["fl"]}
        raised = hk.ss(3.6, 3.86, t) * (1 - hk.ss(3.98, 4.12, t)) + hk.ss(7.4, 7.66, t) * (1 - hk.ss(8.0, 8.12, t))      # the toes hang a little as she lifts it
        miss = arm(p, at, (0.0, -1.0, 0.3), (0.35, -0.1 - 0.15 * raised, -0.95), (0.1, 1.0, -0.1 * raised))
        NOTES.append((t, *[round(v, 1) for v in miss]))
        for b in L.seg["fl"]:                                          # out of the place it lies in and back: by the shortest turn
            q = hk.slerp(hk.quat(hk.euler(old[b])), hk.quat(hk.euler(p[b]["rotation"])), w)
            p[b] = {"rotation": list(hk.rot(hk.qmat(q)))}
    return p, LP


def pair(t):
    return [(L, *lioness(t)), (C, *cub(t))]


def _bx(t):
    return [b for a, p, q in pair(t) for b in a.boxes(p, q)]


def _one(job):
    who, t = job
    a, (p, q) = (C, cub(t)) if who == "c" else (L, lioness(t))
    return a.boxes(p, q)


MID = (4.0, -8.0)                   # the stage's own middle, between the two
SPEC = {
    "about": "The family watches her hunt: a cub creeps as she does, rump far too high; the lioness lying by it lays a paw on its back without taking her "
             "eyes off the hunt, draws it in, and puts the paw down again when the rump comes up. Made by tools/lion_cub_copies_duet.py.",
    "partner": "lioness", "clip_a": "duet_copies_a", "clip_b": "duet_copies_b", "size_a": 1.0, "size_b": 1.0, "arena_radius": 50.0, "ground": "bodies",
    "water_ok": False, "entry_clip_a": "sit", "entry_clip_b": "rest", "exit_clip": "rest",
    "soft_bones": ["leg_fl_paw", "leg_fl_2", "leg_fl_1"],
    "beats": [{"t": 4.13, "name": "her paw comes down", "kind": "contact", "bone_a": "chest", "bone_b": "leg_fl_paw", "max_gap": 2.5},
              {"t": 8.13, "name": "and again", "kind": "contact", "bone_a": "chest", "bone_b": "leg_fl_paw", "max_gap": 2.5}]}


def _pose(job):
    who, t = job
    p = hk.copy_pose((cub if who == "c" else lioness)(t)[0])
    if who == "l":
        hk.add(p, "neck", rotation=[-UPN, 0, 0])
    p["root"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
    return p


def bake(rate=40):
    from multiprocessing import Pool
    ts = [k / rate for k in range(round(LEN * rate) + 1)]
    clips = []
    with Pool(10) as pool:
        for who, path in (("c", _path), ("l", lambda t: LP)):
            fr = pool.map(_pose, [(who, t) for t in ts], 12)
            clips.append(hk.thin(hk.bake(LEN, fr, lambda t, path=path: [path(t)[0] - MID[0], path(t)[1] - MID[1], path(t)[2]], rate)))
    import json
    about = json.loads((hk.ASSETS / "body_plans/lion_cub.json").read_text(encoding="utf-8"))["duets"]["about"]
    hk.write_duet(C, L, "cub_copies_her", *clips, SPEC, about)


def main(argv):
    if argv[0] == "sheet":
        a, b, n, out = float(argv[1]), float(argv[2]), int(argv[3]), argv[4]
        views = tuple(argv[5].split(",")) if len(argv) > 5 and "=" not in argv[5] else ("side", "three")
        zoom = next((float(x[5:]) for x in argv if x.startswith("zoom=")), None)
        ts = [round((a + (b - a) * i / max(1, n - 1)) * 40) / 40 for i in range(n)]
        hk.sheet([(f"{t:.2f}", pair(t)) for t in ts], out, views=views, black="black" in argv, zoom=zoom, cols=6)
    elif argv[0] == "film":
        import hunt_film as hf
        from multiprocessing import Pool
        fps, much = 60, 120                                          # (poses closer together than the pictures, for the slow part)
        ts = [i / much for i in range(int(LEN * much) + 1)]
        with Pool(6) as pool:
            cs, ls = pool.map(_one, [("c", t) for t in ts], 4), pool.map(_one, [("l", t) for t in ts], 4)
        at = lambda rows: lambda t: rows[min(len(rows) - 1, int(round(t * much)))]  # noqa: E731
        hf.film([hf.Actor("lioness", at(ls)), hf.Actor("lion_cub", at(cs))], LEN, argv[1], cams=tuple(argv[2].split(",")) if len(argv) > 2 else ("front", "three2"), slow=int(argv[3]) if len(argv) > 3 else 0, fps=fps, w=900, h=640)
    elif argv[0] == "bake":
        bake()
    elif argv[0] == "deep":
        ts = [i / 20 for i in range(int(LEN * 20) + 1)]
        for t in ts:
            lioness(t)
        print("arm: furthest short", max(NOTES, key=lambda n: n[1]), "wrist most turned", max(NOTES, key=lambda n: n[2]))
        print("cub lowest", min((round(C.low(*cub(t))[0], 2), t, C.low(*cub(t))[1]) for t in ts), "lioness", min((round(L.low(*lioness(t))[0], 2), t, L.low(*lioness(t))[1]) for t in ts))
        deep = {}
        for t, (d, _) in hk.depths([(t, L.boxes(*lioness(t)), C.boxes(*cub(t))) for t in ts[::3]], workers=8).items():
            for k, v in d.items():
                deep.setdefault(k, []).append((round(v, 1), t))
        for k, v in sorted(deep.items(), key=lambda kv: -max(kv[1])[0])[:12]:
            print("  in each other", k, max(v), "from", min(x[1] for x in v), "to", max(x[1] for x in v))
        jumps = []
        for act, fn in ((L, lioness), (C, cub)):
            for b in ("head", "leg_fl_paw", "leg_fr_paw", "leg_bl_paw", "leg_br_paw", "leg_fl_2", "leg_bl_2", "leg_br_3", "hips", "tail_5"):
                p = [act.point(*fn(i / 40), b) for i in range(int(LEN * 40) + 1)]
                for i in range(1, len(p) - 1):                        # a jerk: how far it is from where it was going
                    jumps.append((round(math.dist([2 * a - c for a, c in zip(p[i], p[i - 1])], p[i + 1]), 2), i / 40, act.name, b))
        print("jerks", [j for j in sorted(jumps, reverse=True) if j[0] > 1.0][:16])


if __name__ == "__main__":
    main(sys.argv[1:])
