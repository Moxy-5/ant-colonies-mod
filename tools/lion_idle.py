"""The lions' small moments lying down (2026-12-24, docs/plans/idle-moments.md): the paw lick, the flies, the yawn, the roll on the back.

Each starts and ends in `rest` at 0.00 s. Made for all three bodies (lion, lioness, cub) from one story: places are given on the animal's own body, lengths
as a share of the lioness's.

    python tools/lion_idle.py sheet groom lioness OUT.png [n] [side2,front]     pictures over the whole clip
    python tools/lion_idle.py film groom lioness OUT.mp4 [side2,front]
    python tools/lion_idle.py deep groom lioness                                what misses, sinks or jerks
    python tools/lion_idle.py bake                                              all of them into the game's clip files
"""
import json
import math
import sys
from functools import lru_cache
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import hunt_kit as hk  # noqa: E402

AT = (0.0, 0.0, 0.0)
FORMS = ("lioness", "lion", "lion_cub")
ss, track = hk.ss, hk.track


def bump(t, a, b, c, d):
    """0, up from a to b, held, down from c to d."""
    return ss(a, b, t) * (1.0 - ss(c, d, t))


def frame(d, f):
    """The turn whose first way is d and whose second lies nearest f, as columns."""
    d = hk.unit(d)
    k = sum(x * y for x, y in zip(d, f))
    f = hk.unit([b - k * a for a, b in zip(d, f)])
    c = hk.cross(d, f)
    return [[d[i], f[i], c[i]] for i in range(3)]


def arm(A, p, tag, at, pole, toes, up, w=1.0, wrist=120.0, then=None):
    """A foreleg by the triangle of its two bones: the wrist at `at`, the elbow on the side of pole, the paw's toes and its back the ways given, as far as
    a wrist turns (then: (toes, up, how far) another way it goes over to, by the wrist, never the long way round); w: how much of it, against the leg as the pose has it. Returns how far the wrist falls short."""
    ub, fore, hand = A.seg[tag]
    old = {b: p.get(b, {}).get("rotation", [0.0] * 3) for b in A.seg[tag]}
    S = A.point(p, AT, ub)
    r1, r2 = hk.vsub(A.piv[fore], A.piv[ub]), hk.vsub(A.piv[hand], A.piv[fore])
    a, b = hk.vlen(r1), hk.vlen(r2)
    to = hk.vsub(at, S)
    n = hk.clamp(hk.vlen(to), abs(a - b) + 0.2, 0.995 * (a + b))
    to = hk.unit(to)
    x = (a * a - b * b + n * n) / (2 * n)
    k = sum(i * j for i, j in zip(pole, to))
    pole = hk.unit([v - k * u for v, u in zip(pole, to)])
    h = math.sqrt(max(0.0, a * a - x * x))
    E = [s + x * d + h * o for s, d, o in zip(S, to, pole)]
    T = [s + n * d for s, d in zip(S, to)]
    for bone, r, d in ((ub, r1, hk.vsub(E, S)), (fore, r2, hk.vsub(T, E))):
        want = hk.mat_mul(frame(d, [-c for c in pole]), hk.transpose(frame(r, [0, 0, -1])))
        p[bone] = {"rotation": list(hk.rot(hk.mat_mul(hk.transpose(A.turned(p, AT, A.parent[bone])), want)))}

    def turned(toes, up):
        """The wrist's turn as a vector (its axis, as long as half its angle)."""
        want = hk.mat_mul(frame(up, toes), hk.transpose(frame([0, 1, 0], [0, 0, -1])))
        v = hk.qlog(hk.quat(hk.mat_mul(hk.transpose(A.turned(p, AT, fore)), want)))
        n = hk.vlen(v)
        if v[2] < 0.0 and n > 0.25 * math.pi:                          # near half way round the short way changes sides: always this one
            v = [c * (1.0 - math.pi / n) for c in v]
        return [c * min(1.0, 0.5 * math.radians(wrist) / max(1e-6, hk.vlen(v))) for c in v]
    v = turned(toes, up)
    if then and then[2] > 0.0:
        v = hk.mixv(v, turned(*then[:2]), then[2])
    half = hk.vlen(v)
    q = (math.cos(half), *(c / max(1e-9, half) * math.sin(half) for c in v))
    p[hand] = {"rotation": list(hk.rot(hk.qmat(q)))}
    for b_ in A.seg[tag]:
        q = hk.slerp(hk.quat(hk.euler(old[b_])), hk.quat(hk.euler(p[b_]["rotation"])), w)
        p[b_] = {"rotation": hk.nearest_turn(list(hk.rot(hk.qmat(q))), old[b_])}
    return hk.vlen(hk.vsub(at, T))


class Body:
    """One lion lying as it rests, and the words to move it."""

    def __init__(self, name):
        self.name = name
        self.A = A = hk.Actor(name)
        self.rest = hk.clip_pose(A.anims, "rest", 0.0)
        self.k = hk.vlen(hk.vsub(A.piv["leg_fr_paw"], A.piv["leg_fr_2"])) / 8.40       # its arm against the lioness's
        self.h = (A.piv["head"][1] - A.piv["jaw"][1]) / 2.65                          # and its head
        self.feet = {t: A.point(self.rest, AT, A.seg[t][-1]) for t in A.seg}
        self.floor = {b: 0.0 for b in ()}

    def tongue_spot(self):
        """Where the tongue's tip touches what it licks: before the chin, on the head."""
        j = self.A.piv["tongue_tip"]
        return [0.0, j[1] - 1.5 * self.h, j[2] - 3.9 * self.h]

    def on_paw(self, tag, along, over=0.0):
        """A point of the paw's back, from the wrist (0) to the toes (1)."""
        p, k = self.A.piv[f"leg_{tag}_paw"], self.k
        return [p[0], p[1] + (0.3 - 1.1 * along) * k + over, p[2] - 4.2 * k * along]

    def pose(self, t, trunk=(0, 0, 0), neck=(0, 0, 0), head=(0, 0, 0), ears=(0.0, 0.0), jaw=0.0, tongue=0.0, curl=0.0, lid=0.0, squint=0.35, up=0.0,
             look=(0.0, 0.0), tail=(0, 0, 0, 0, 0), hips=(0, 0, 0), calm=1.0):
        """The body lying: what is added to each part. trunk is the chest; ears 0 as at rest, 1 flat back, -1 pricked."""
        p = hk.copy_pose(self.rest)
        breath = math.sin(2 * math.pi * t / 3.8) * calm
        hk.add(p, "body", position=[0, up * self.k, 0])
        hk.add(p, "chest", rotation=[trunk[0] - 0.6 * breath, trunk[1], trunk[2]])
        hk.add(p, "waist", rotation=[0.3 * breath - 0.3 * trunk[0], -0.3 * trunk[1], -0.4 * trunk[2]])
        hk.add(p, "hips", rotation=list(hips))
        hk.add(p, "neck", rotation=[neck[0] + 0.5 * breath, neck[1], neck[2]])
        hk.add(p, "head", rotation=list(head))
        for s, e, m in (("left", ears[0], 1), ("right", ears[1], -1)):
            hk.add(p, f"ear_{s}", rotation=(-24 * e, -14 * e * m, 12 * e * m) if e >= 0 else (-10 * e, -8 * e * m, -10 * e * m))
        p["jaw"] = {"rotation": [jaw, 0.0, 0.0]}
        p["tongue"] = {"position": [0.0, -0.10 * self.h * tongue, -2.6 * self.h * tongue], "rotation": [0.5 * jaw * tongue, 0.0, 0.0]}
        p["tongue_tip"] = {"position": [0.0, 0.0, 0.0], "rotation": [curl, 0.0, 0.0]}
        for i, v in enumerate(tail):
            hk.add(p, f"tail_{i + 1}", rotation=[0.0, v, 0.0])
        self.A.rig.set_eyes(p, blink=hk.clamp(lid), squint=squint, look_x=look[0], look_y=look[1])
        return p

    def lie_still(self, p, tags):
        """What it lies on stays where it lies when its chest goes."""
        for tag in tags:
            paw = self.A.seg[tag][-1]
            self.A.steer(p, AT, tag, self.feet[tag])
            self.A.turn_to(p, AT, paw, self.A.turned(self.rest, AT, paw))

    def meet(self, p, spot, target, w):
        """Bows its neck and head till the spot of the head is at the target; w: how much of the way."""
        if w <= 0.0:
            return 0.0
        q = hk.copy_pose(p)
        dofs = [("neck", "rotation", 0, 1.0, 60.0), ("head", "rotation", 0, 0.8, 60.0), ("neck", "rotation", 1, 0.6, 40.0), ("head", "rotation", 1, 0.6, 40.0)]
        miss = self.A.reach(q, AT, "head", spot, target, dofs, rounds=14)
        for b in ("neck", "head"):
            p[b]["rotation"] = hk.mixv(p[b]["rotation"], q[b]["rotation"], w)
        return miss * w


NOTES = []

# --- groom ----------------------------------------------------------------------------------------------------------------
# She looks at her right paw, lifts it to her chin and licks it in slow strokes, the head nodding up with each; wipes it over her closed eye twice, from the
# ear down to the nose, the head bowing into it; licks it again. Then something: the ears come up, she looks out over the plain, the paw forgotten in the
# air and the tip of her tongue still out. Nothing. The tongue goes in, the paw goes down.
LICKS = ((1.10, 0.56), (1.70, 0.50), (2.24, 0.62), (5.92, 0.54), (6.50, 0.50))       # (start, how long)
WIPES = ((3.14, 3.56, 4.10), (4.46, 4.84, 5.46))                                     # (leaves the tongue, at the ear, down at the nose)
UP, DOWN, LOOK = (0.34, 0.98), (8.6, 9.35), (7.15, 8.35)
GROOM = 9.6


def _lick(t):
    """(how far the tongue is out, where along the paw it is: 1 at the toes, 0 at the wrist, how much it touches)."""
    for a, n in LICKS:
        u = (t - a) / n
        if 0.0 <= u <= 1.0:
            return bump(u, 0.0, 0.22, 0.74, 1.0), 1.0 - ss(0.16, 0.80, u), bump(u, 0.0, 0.2, 0.72, 0.95)
    return 0.0, 0.0, 0.0


def _wipe(t):
    """(how much the paw is at the face, where: 0 behind the ear, 1 down at the nose)."""
    for i, (a, b, c) in enumerate(WIPES):
        if a <= t <= c + 0.40:
            return ss(a, b, t) * (1.0 - ss(c, c + 0.40, t)), ss(b - 0.04, c, t)
    return 0.0, 0.0


def groom(B, t):
    A, k, h = B.A, B.k, B.h
    out, along, touch = _lick(t)
    face, down = _wipe(t)
    lifted = bump(t, *UP, *DOWN)
    look = bump(t, LOOK[0], LOOK[0] + 0.22, LOOK[1], LOOK[1] + 0.45)
    busy = lifted * (1.0 - look)                                       # her head bowed over the paw
    glance = bump(t, 0.05, 0.3, 0.6, 0.95)
    blep = bump(t, LOOK[0] - 0.2, LOOK[0], 8.02, 8.12)
    lean = bump(t, 0.2, 0.95, 8.5, 9.4)                                # onto her other elbow
    tap = 22 * sum(math.exp(-((t - c) / 0.13) ** 2) * s for c, s in ((1.5, 1), (3.0, -0.8), (5.7, 1), (7.35, -1), (7.7, 0.7)))
    p = B.pose(t,
               trunk=(-8.0 * lean + 3.0 * face - 2.5 * look, -5.0 * lean - 3.0 * face, 5.0 * lean),
               neck=(-12.0 * busy - 24.0 * look + 6 * glance + 10.0 * face * down, -5.0 * busy - 6.0 * glance - 8.0 * face, -3.0 * lean - 6.0 * face),
               head=(48.0 * busy + 16.0 * look + 8 * glance + 6.0 * face * down, -7.0 * busy - 8.0 * glance - 10.0 * face + 7.0 * look, -3.0 * lean - 16.0 * face + 8 * face * down),
               ears=(0.35 * busy - 1.0 * look, 0.35 * busy + 0.9 * face - 1.0 * look),
               jaw=17.0 * out + 5.0 * blep, tongue=1.0 * out + 0.62 * blep, curl=16.0 * out * (1.0 - along) + 12.0 * blep,
               calm=1.0 - ss(GROOM - 1.0, GROOM, t),
               lid=max(face * 1.3, math.exp(-((t - 7.02) / 0.07) ** 2), math.exp(-((t - 8.1) / 0.08) ** 2)), squint=0.35 + 0.35 * busy - 0.35 * look,
               look=(0.0, 0.0), tail=(0, 0, 0.3 * tap, 0.6 * tap, tap))
    B.lie_still(p, ("fl", "bl", "br"))
    # the paw: before the chin; at the face it goes over the eye, laid on the head itself
    rest = A.point(B.rest, AT, "leg_fr_paw")
    sh = A.point(p, AT, "leg_fr_1")
    chin = [sh[0] + (1.9 - 0.4 * look) * k, 8.2 * k + 0.6 * k * out * along - 2.2 * k * look, sh[2] - 11.3 * k + 0.5 * k * look]
    at = hk.mixv(rest, chin, ss(*UP, t) * (1.0 - ss(*DOWN, t)))
    if t > DOWN[0]:                                                    # down a little out to the side and forward, not through her chest
        at[1] += 1.6 * k * math.sin(math.pi * ss(*DOWN, t)) * (1.0 if ss(*DOWN, t) < 0.6 else 0.6)
    toes, back, then = [0.62, -0.55, -0.42], [0.10, 0.62, 0.78], None
    if face > 0:
        ear, eye = A.piv["ear_right"], A.piv["ulid_right"]
        a = [eye[0] - 3.4 * h, 0.5 * (eye[1] + ear[1]) - 1.2 * h, eye[2] - 1.6 * h]
        b = [eye[0] - 1.6 * h, eye[1] - 6.4 * h, eye[2] - 4.4 * h]
        q = A.point(p, AT, "head", hk.mixv(a, b, down))
        at = hk.mixv(at, q, face)
        at[2] -= 2.0 * k * math.sin(math.pi * face) * (1.0 - down)
        at[1] = max(at[1], 4.2 * k)
        m = A.turned(p, AT, "head")
        then = hk.mat_vec(m, [0.55, 0.83, 0.1]), hk.mat_vec(m, [-0.45, 0.2, -0.87]), face
    w = bump(t, UP[0], UP[0] + 0.30, DOWN[1] - 0.34, DOWN[1])
    miss = arm(A, p, "fr", at, (-0.75, -0.8, 0.35), toes, back, w, then=then) * w
    if w <= 0.0:
        p.update({b: {"rotation": list(B.rest[b]["rotation"])} for b in A.seg["fr"]})
        B.lie_still(p, ("fr",))
    # her tongue on it
    near = max(touch, 0.0)
    m2 = 0.0
    if busy * (1.0 - face) > 0 and t < LOOK[0] + 0.2:
        spot = B.tongue_spot()
        target = A.point(p, AT, "leg_fr_paw", B.on_paw("fr", 0.12 + 0.75 * (along if near > 0 else 0.4), 0.8 * k))
        off = (1.0 - near) * 1.5 * h                                   # between two licks the head hangs just over it
        target = [target[0], target[1] + off, target[2] + 0.6 * off]
        reach = bump(t, UP[1] - 0.3, UP[1] + 0.12, LOOK[0] - 0.12, LOOK[0] + 0.1) * (1.0 - face)
        m2 = B.meet(p, spot, target, reach) * near
    NOTES.append((t, round(miss, 2), round(m2, 2)))
    return p


# --- flies ----------------------------------------------------------------------------------------------------------------
# An ear flicks; the other. The tail's tuft comes over one flank, then the other. One sits down on her nose: she looks at it cross-eyed, very still, and
# shakes her head till the ears flap. It is gone. She sighs and lets her eyes half shut again.
FLIES = 6.2


def beats(t, *rows):
    """A flick each: (when, how long, how much), up quick and back slower."""
    v = 0.0
    for a, n, m in rows:
        u = (t - a) / n
        if 0.0 < u < 1.0:
            v += m * (hk.mk.ease(u / 0.3) if u < 0.3 else 1.0 - hk.mk.ease((u - 0.3) / 0.7))
    return v


def flies(B, t):
    calm = 1.0 - ss(FLIES - 0.9, FLIES, t)
    on = bump(t, 2.75, 3.0, 3.62, 3.72)                                 # it sits on her nose
    a = bump(t, 3.62, 3.76, 4.15, 4.75)
    ph = 2 * math.pi * 3.6 * (t - 3.62)
    turn, tip = a * math.sin(ph), a * math.sin(ph - 0.9)                 # the shake: the nose leads, the ears flap after it
    flap = a * math.sin(ph - 1.6)
    sigh = bump(t, 4.75, 5.05, 5.2, 5.8)
    whip = beats(t, (1.25, 0.75, 1.0), (3.95, 0.8, 0.8)) - beats(t, (2.1, 0.8, 1.0))
    late = beats(t, (1.33, 0.8, 1.0), (4.03, 0.85, 0.8)) - beats(t, (2.18, 0.85, 1.0))
    er = beats(t, (0.35, 0.26, 1.0), (0.66, 0.24, 0.8), (1.7, 0.26, 0.9), (5.55, 0.28, 0.7))
    el = beats(t, (0.98, 0.26, 1.0), (2.45, 0.24, 0.8), (2.66, 0.24, 0.7))
    p = B.pose(t, calm=calm, trunk=(-2.0 * on + 2.5 * sigh, 3.0 * turn, 5.0 * tip),
               neck=(-5.0 * on - 4.0 * a + 7.0 * sigh, 11.0 * turn + 2.5 * whip, 7.0 * tip), head=(9.0 * on + 6.0 * a + 4.0 * sigh, 14.0 * turn, 20.0 * tip),
               ears=(0.9 * el + 0.5 * a + 0.5 * flap + 0.3 * sigh, 0.9 * er + 0.5 * a - 0.5 * flap + 0.3 * sigh),
               lid=max(1.1 * a * (1.0 if t < 4.5 else 0.6), 0.75 * sigh, 0.8 * beats(t, (0.4, 0.3, 1.0))), squint=0.35 - 0.35 * on,
               look=(0.0, -0.32 * on), jaw=5.0 * sigh,
               tail=(16 * whip, 20 * whip, 24 * late, 26 * late, 30 * late), hips=(0, 0, 2.0 * whip))
    for i, v in enumerate((14, 6, -8)):
        hk.add(p, f"tail_{i + 1}", rotation=[v * abs(whip if i < 2 else late), 0, 0])
    B.lie_still(p, ("fl", "fr", "bl", "br"))
    return p


# --- yawn -----------------------------------------------------------------------------------------------------------------
# The head comes up into a huge yawn, eyes screwed shut, tongue curled; it snaps shut. She smacks her lips. Now the head is too heavy: it sinks, catches
# itself, sinks, and the chin lies on her forepaws. A long breath. An ear turns after some sound by itself, one eye opens, nothing. Then the head comes up.
YAWN = 10.4


def yawn(B, t):
    A, k, h = B.A, B.k, B.h
    calm = 1.0 - ss(YAWN - 1.0, YAWN, t)
    y = track({0.0: 0.0, 0.35: 0.0, 0.95: 0.55, 1.45: 1.0, 1.95: 0.94, 2.2: 0.0, YAWN: 0.0})(t)
    rise = track({0.0: 0.0, 0.3: -0.12, 1.5: 1.0, 2.0: 0.9, 2.45: 0.12, 2.9: 0.0, YAWN: 0.0})(t)
    smack = beats(t, (2.45, 0.34, 1.0), (2.86, 0.32, 0.7))
    sink = track({0.0: 0.0, 3.0: 0.0, 3.7: 0.45, 3.95: 0.30, 4.1: 0.30, 4.9: 1.0, 8.6: 1.0, 9.8: 0.0, YAWN: 0.0})(t)
    deep = bump(t, 5.2, 5.9, 6.1, 7.0)                                 # the long breath
    hear = beats(t, (7.05, 0.9, 1.0), (7.75, 0.5, 0.7))
    eye = bump(t, 7.3, 7.42, 8.0, 8.2)
    shut = max(bump(t, 0.75, 1.25, 2.1, 2.3), track({0.0: 0.0, 2.6: 0.0, 3.5: 0.6, 3.92: 0.85, 4.0: 0.3, 4.7: 1.0, 8.45: 1.0, 9.0: 0.0, YAWN: 0.0})(t))
    p = B.pose(t, calm=calm, trunk=(-5.0 * rise + 3.0 * sink - 2.2 * deep, -2.0 * sink, 2.0 * sink), up=0.0,
               neck=(-24.0 * rise + 12.0 * sink, -3.0 * sink, 0.0), head=(-14.0 * rise + 3.0 * smack + 4.0 * sink, -3.0 * sink, 6.0 * rise * y + 2.0 * sink),
               ears=(0.9 * y + 0.5 * sink - 0.9 * hear, 0.9 * y + 0.5 * sink),
               jaw=50.0 * y + 9.0 * smack, tongue=0.85 * y + 0.35 * smack, curl=-34.0 * y,
               lid=shut * (1.0 - 0.75 * eye), squint=0.35, tail=(0, 0, 5 * hear, 9 * hear, 14 * hear))
    B.lie_still(p, ("fl", "fr", "bl", "br"))
    if sink > 0.0:                                                     # her chin on her right paw, wherever that is on this body
        chin = [0.0, A.piv["jaw"][1] - 1.95 * h, A.piv["jaw"][2] - 3.6 * h]
        paw = A.point(p, AT, "leg_fr_paw", B.on_paw("fr", 0.25))
        B.meet(p, chin, [paw[0] + 1.9 * k, paw[1] + 0.2 * k + 0.35 * k * deep, paw[2]], sink)
    return p


# --- roll -----------------------------------------------------------------------------------------------------------------
# She lets herself go over on her side, thinks about it, and on over to her back: paws folded in the air, belly to the sky. A lazy wriggle, the head lolls
# over to look at you upside down, one forepaw stretches up, opens, and flops. Then back over the way she came, and up on her elbows, a little rumpled.
ROLL = 12.0
HEAD = ("neck", "head", "jaw", "nose", "brow_left", "brow_right")


def roll(B, t):
    A, k = B.A, B.k
    calm = 1.0 - ss(ROLL - 1.0, ROLL, t)
    over = track({0.0: 0.0, 0.3: -4.0, 0.7: 14.0, 1.35: 80.0, 1.6: 88.0, 2.05: 90.0, 2.75: 150.0, 3.05: 166.0, 3.4: 161.0, 8.4: 161.0, 8.75: 164.0, 9.5: 92.0, 9.8: 84.0, 10.7: 6.0,
                  11.0: -2.0, 11.4: 0.0, ROLL: 0.0})(t)
    side = bump(over, 12.0, 80.0, 400.0, 401.0)                          # off her feet: 1 lying on her side or beyond
    back = bump(over, 92.0, 158.0, 400.0, 401.0)                         # and on her back
    wr = bump(t, 3.7, 4.0, 5.1, 5.5)
    ph = 2 * math.pi * 1.45 * (t - 3.7)
    w1, w2 = wr * math.sin(ph), wr * math.sin(ph - 1.3)
    loll = bump(t, 5.4, 6.0, 8.0, 8.7)
    reach = track({0.0: 0.0, 6.3: 0.0, 6.95: 1.0, 7.4: 0.94, 7.62: -0.12, 7.8: 0.05, 8.0: 0.0, ROLL: 0.0})(t)
    lying = B.pose(t, calm=calm, neck=(-6.0 * bump(t, 0.1, 0.35, 0.6, 1.0), 0, 0))
    p = hk.copy_pose(lying)
    air = B.pose(t, calm=calm, trunk=(4.0 * back - 2.0, 7.0 * w1, 0), neck=(-6.0, -8.0 * w2 - 16.0 * loll, 6.0 * w1),
                 head=(2.0 - 10.0 * back, -10.0 * w2 - 30.0 * loll, 10.0 * w1 + 8.0 * loll), ears=(0.25 - 0.4 * loll, 0.25 - 0.4 * loll),
                 lid=max(0.9 * wr, 0.95 * bump(t, 1.7, 1.9, 5.3, 5.7), math.exp(-((t - 7.66) / 0.09) ** 2)) , squint=0.5 - 0.4 * loll,
                 jaw=6.0 * back, tongue=0.0, hips=(4.0, 9.0 * w2, 0), tail=(5 * w1, 6 * w1, 7 * w2, 7 * w2, 7 * w2))
    flop = 1.0 + 0.06 * math.sin(2 * math.pi * t / 3.8)
    kick = 9.0 * w1
    for tag, m in (("fl", 1), ("fr", -1)):                             # folded paws: the elbow bent, the wrist hanging
        r = reach if tag == "fr" else 0.0
        late = 0.12 if tag == "fl" else 0.0
        a = (-34.0 + kick * m - 30.0 * r - 10 * late, -4.0 * m, (7.0 + 5.0 * back) * m)
        for b, v in zip(A.seg[tag], (a, (-88.0 * flop + 74.0 * r - 14.0 * late, 0, 0), (78.0 - 92.0 * r - kick * m, 0, 0))):
            air[b] = {"rotation": [float(x) for x in v]}
    for b in ("body", "chest", "waist", "hips"):                       # her spine straight: it lies on the ground all along
        r = B.rest[b].get("rotation", [0.0] * 3)
        hk.add(air, b, rotation=[-0.9 * v * back for v in r])
    for tag, m in (("bl", 1), ("br", -1)):                             # hind legs loose, the knees fallen out to the sides
        low = 10.0 * (1.0 - back) if tag == "br" else 0.0
        for b, v in zip(A.seg[tag], ((-52.0 + 8.0 * w2 * m, 0, (4.0 + 30.0 * back + 4.0 * loll) * m + low), (46.0 - 6.0 * w1 * m, 0, 0), (-30.0, 0, -8.0 * back * m), (52.0, 0, 0))):
            air[b] = {"rotation": [float(x) for x in v]}
    p = hk.mix(lying, air, side)
    A.rig.set_claws(p, fr=max(0.0, reach) * 0.8, hook=0.0)
    hk.add(p, "body", rotation=[0, 0, over])
    # over on her own ground: she slides back under herself as she turns, so her place in the row stays hers
    hk.add(p, "body", position=[3.6 * k * math.sin(math.radians(min(max(over, 0.0), 90.0))) + 1.6 * k * back, 0, 0])
    if over > 2.0:
        trunk = A.low(p, AT, only=("chest", "waist", "hips"))[0]
        legs = A.low(p, AT, skip=("tail", "mane", "claw", "whisk", "ear", "chest", "waist", "hips", *HEAD))[0]
        lift = -min(trunk + 0.38, legs + 1.5 + 0.7 * bump(over, 10.0, 35.0, 65.0, 85.0))                           # she lies on her body, a leg under her pressed into the grass
        p["body"]["position"][1] += lift * ss(2.0, 10.0, over)
        c, n = math.cos(math.radians(over)), math.sin(math.radians(over))
        for _ in range(5 if side > 0.02 else 0):                        # and her head laid down, whichever way down is on her now
            d = A.low(p, AT, only=HEAD)[0] + 0.3 - 5.0 * k * (1.0 - side)
            v = hk.clamp(math.degrees(d / (11.0 * k)), -12.0, 12.0) * side
            hk.add(p, "neck", rotation=[0.8 * v * c, -0.8 * v * n, 0])
            hk.add(p, "head", rotation=[0.2 * v * c, -0.2 * v * n, 0])
        A.rope(p, AT, side=(0.6, 0.0, 0.0)) if side > 0.02 else None
    else:
        B.lie_still(p, ("fl", "fr", "bl", "br"))
    return p


CLIPS = {"groom": (GROOM, groom), "rest_flies": (FLIES, flies), "rest_yawn": (YAWN, yawn), "rest_roll": (ROLL, roll)}


@lru_cache(maxsize=None)
def body(name):
    return Body(name)


@lru_cache(maxsize=None)
def at(clip, name, t):
    return CLIPS[clip][1](body(name), t)


def _boxes(job):
    clip, name, t = job[:3]
    p, A = at(clip, name, t), body(name).A
    boxes = A.boxes(p, AT)
    if len(job) > 3:                                                   # close: the camera looks at her head and forepaws (the rest is folded away)
        c = A.point(p, AT, "neck")
        boxes = [(b, [list(c)] * 8 if b.startswith(("hips", "waist", "tail", "leg_b", "toe_b", "claw_b")) else cs, col) for b, cs, col in boxes]
    return boxes


def _pose(job):
    p = hk.copy_pose(at(*job))
    p.setdefault("root", {"rotation": [0.0] * 3, "position": [0.0] * 3})
    return p


def many(fn, jobs, workers=5):
    from multiprocessing import Pool
    with Pool(workers) as pool:
        return pool.map(fn, jobs, max(1, len(jobs) // (workers * 3)))


def baked(clip, name, rate=30):
    n = round(CLIPS[clip][0] * rate)
    made = hk.thin(hk.bake(CLIPS[clip][0], many(_pose, [(clip, name, i / rate) for i in range(n + 1)]), lambda t: AT, rate))
    made.pop("timeline")                                               # (it stays where it lies)
    return made


def bake(names=FORMS, clips=None):
    for name in names:
        f = hk.ASSETS / f"animations/entity/{name}.animation.json"
        raw = f.read_text(encoding="utf-8")
        data = json.loads(raw)
        for clip in clips or CLIPS:
            data["animations"][clip] = baked(clip, name)
        hk.write_as(f, raw, data)
        print(name, ", ".join(clips or CLIPS))


def main(argv):
    if argv[0] == "bake":
        return bake(argv[1:] or FORMS)
    what, clip, name = argv[:3]
    n_s = CLIPS[clip][0]
    if what == "deep":
        B = body(name)
        ts = [i / 20 for i in range(int(n_s * 20) + 1)]
        ps = [at(clip, name, t) for t in ts]
        print("arm short", max(NOTES, key=lambda n: n[1], default=0), "tongue off", max(NOTES, key=lambda n: n[2], default=0))
        lows = sorted((round(B.A.low(p, AT)[0], 2), t, B.A.low(p, AT)[1]) for t, p in zip(ts, ps))
        print("lowest", lows[:3], "at rest", round(B.A.low(B.rest, AT)[0], 2))
        jumps = []
        for b in ("head", "leg_fl_paw", "leg_fr_paw", "leg_fr_2", "leg_bl_paw", "leg_br_paw", "hips", "tail_5"):
            q = [B.A.point(p, AT, b) for p in ps]
            jumps += [(round(math.dist([2 * a - c for a, c in zip(q[i], q[i - 1])], q[i + 1]), 2), ts[i], b) for i in range(1, len(q) - 1)]
        print("jerks", sorted(jumps, reverse=True)[:8])
        spin = []
        for b in (*(A_ for t_ in B.A.seg for A_ in B.A.seg[t_]), "tail_4", "tail_5"):
            q = [hk.quat(hk.euler(p.get(b, {}).get("rotation", [0.0] * 3))) for p in ps]
            spin += [(round(2 * math.degrees(math.acos(min(1.0, abs(sum(x * y for x, y in zip(q[i], q[i + 1])))))), 1), ts[i], b) for i in range(len(q) - 1)]
        print("turns in 0.05 s", sorted(spin, reverse=True)[:6])
        print("ends off rest by", max((round(abs(a - c), 2), b) for b in B.rest for a, c in zip(ps[-1].get(b, {}).get("rotation", [0] * 3), hk.nearest_turn(B.rest[b].get("rotation", [0] * 3), ps[-1].get(b, {}).get("rotation", [0] * 3)))))
        return
    import hunt_film as hf
    cams = next((tuple(a.split(",")) for a in argv[4:] if a.split(",")[0] in hf.CAMS), ("side2", "front"))
    zoom = next((float(a[5:]) for a in argv if a.startswith("zoom=")), 1.0)
    close = (True,) if "close" in argv else ()
    if what == "sheet":
        n = next((int(a) for a in argv[4:] if a.isdigit()), 24)
        span = next(([float(v) for v in a[5:].split("-")] for a in argv if a.startswith("span=")), [0.0, n_s])
        ts = [round(span[0] + i * (span[1] - span[0]) / (n - 1), 3) for i in range(n)]
        rows = dict(zip(ts, many(_boxes, [(clip, name, t, *close) for t in ts])))
        hf.stills([hf.Actor(name, lambda t: rows[min(rows, key=lambda k: abs(k - t))])], ts, argv[3], cams=cams, cols=6, w=400, h=290, zoom=zoom, black="black" in argv)
    else:
        much = 30
        rows = many(_boxes, [(clip, name, i / much, *close) for i in range(int(n_s * much) + 1)])
        hf.film([hf.Actor(name, lambda t: rows[min(len(rows) - 1, int(round(t * much)))])], n_s, argv[3], cams=cams, slow=0, fps=30, w=760, h=560, zoom=zoom)


if __name__ == "__main__":
    main(sys.argv[1:])
