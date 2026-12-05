"""The king baboon spider's moves in its burrow (the hunt plan's part A2, docs/plans/spider-hunt.md, "The burrow life";
2026-12-03, the user: "let me see in an artifact of the spider walking around in its burrow coming out of it and coming
in"). Made on Neon's leg solver (king_baboon_spider_anims.py), the burrow's own walls the ground its feet find.

    python tools/spider_burrow_clips.py check [--why]   every clip's parts against the burrow's blocks, its feet on their holds
    python tools/spider_burrow_clips.py page     the page, references/spider_burrow_life.html
    python tools/spider_burrow_clips.py game     the clips into the game's clip file, in the burrow's own frame

The burrow is the one built in A1 (tools/spider_burrow_blocks.py, SpiderBurrowRing): the mouth's opening 8 game px across
with its corners stepped in, the shaft 2 blocks down, the chamber a block east of the shaft's foot. Everything here is in
the spider's model px (a game px is 1/0.35 of one, a block 45.7) about the hole's middle at the ground: x east, y up,
z south.

How it moves (my picks; animals are fun first, inspired by the real thing: burrowing tarantulas go in and come up head
first, sit just inside the mouth with the front legs out on the silk, and back down to rest):
  shaft_up         from the chamber (facing the shaft, west) along the floor to the shaft's far wall, up it head first,
                   its belly to the wall and its legs braced out on the side walls, into the sit
  mouth_sit        the sit (a loop): the head and eyes at the rim, the body tilted steeply up in the hole, its legs
                   fanned round the mouth (spread into it one at a time at the end of shaft_up): I out on the silk, II
                   and III on the ground beside the hole, IV braced on the wall behind; the palps on the rim; it
                   breathes, a front leg lifts and settles
  mouth_climb_out  from the sit up over the rim and out, to stand on the silk facing away from the hole: its feet on
                   the real ground round the mouth (the ring beside the hole, the ground ahead), each leg kept in its
                   own lane, the legs of a side stepping one at a time front to back, the back legs out last
  shaft_down       from the silk facing the hole: in head first, down the far wall, along the floor into the chamber
  turn_round       half a turn on the spot, stepping round (in the chamber after coming down; outside too)
  shaft_back_down  the sit to the chamber rear first (shaft_up played backwards, a little quicker)

The body rides the burrow's surfaces like a car on a track: the pedicel (the waist) on a line kept a body's height off
the floor, wall and rim (rounded into the inside corner, round the lip), the head's way the line a little ahead, the
abdomen bending at the waist to follow the line behind. Each leg steps along the same surfaces in the walk's alternating
fours, its feet held still where they stand; below the rim each foot braces on the shaft's side wall beside the far
wall (a tarantula in its tube), and a step goes straight from hold to hold, lifted away from the walls (never in toward
the body), at the walk's own pace and step timing. Coming out of the mouth the feet leave that line (plan_steps):
each step lands anywhere on the burrow's ground where its leg keeps its own heading round its hip, clear of its
neighbours' (check_lanes measures it). Every foothold is tried with
the leg posed through its whole stance against the burrow's blocks, and moved a little along the surface or in toward
the body till the leg is clear of the earth and reaches it; every swing is lifted, then tucked in, till it clears; a palp
is raised till it is clear (a palp feels the ground, it does not push into it). `check --why` prints the holds and
swings the planner could not clear. Every number is my pick.
"""
import json
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import anim_lab as lab  # noqa: E402
import king_baboon_spider_anims as sa  # noqa: E402
import spider_burrow_blocks as sbb  # noqa: E402
from model_parts import clip as build_clip, euler, mat_vec, transpose, vsub  # noqa: E402
from motion_kit import ease, pulse, spline  # noqa: E402

RIG = sa.RIG
LEGS = sa.LEG_KEYS
SCALE = 0.35                    # the spider's drawn size: a model px is 0.35 of a game px
GP = 1.0 / SCALE                # model px a game px
BLK = 16.0 * GP                 # model px a block (45.71)
H = 2.0 * BLK                   # the shaft's depth: the ground's top to the chamber's floor
HALF = 4.0 * GP                 # the opening's half width (11.43)
STEPPED = HALF - GP             # where the stepped corners begin across the opening (8.57)
CHAMBER_X = BLK                 # the chamber's middle (x), its floor at -H
RIM_X = -30.0
KEYS = 30                               # keyframes a second: the game draws straight between keys, and a foot swinging
                                        # past a wall dips into it between keys at 20 (measured: up to 1.4 px)                   # where it stands on the silk outside, west of the hole (its root)

BODY_PIV = RIG["body_piv"]                  # [0, 4.65, -2.2]
PEDICEL = [0.0, 4.9, 2.0]                   # the waist (the abdomen's pivot): the point that rides the track
HEIGHT = 4.9                                # the waist's height off the ground standing (its rest)
AHEAD, BEHIND = 9.0, 12.0                   # where along the track the head's way and the abdomen's are read
STRIDE = 11.0                               # how far the body goes in one of a leg's steps (the walk's 11.2)
PACE = 14.0                                 # its pace along the floor and up and down the wall: the walk's own (model
                                            # px a second; 2026-12-04: at 18 to 24 its legs turned 3 to 4 times as fast
                                            # as in the walk, the jerk the user saw)
SWING_SHARE, SWING_MAX = 0.45, 0.40         # a step's swing: its share of the body's way in the step, its longest (s)
WALL_ROOM = 7.6                             # a foot's reach across the far wall (inside the corners' steps)
SHAFT_ROOM = 10.2                           # across the shaft and the way into the chamber
INSIDE_CLEAR, LIP_CLEAR = 4.0, 3.6          # feet keep this far from the inside corner and the lip (along the surface)
# In the shaft the feet brace on its side walls, as a tarantula in its tube does (2026-12-04, after the user found the
# moves in and out jerky): on the far wall alone every foot stood almost under its hip, so each step swung the leg
# round its hip like a wiper (up to 110 degrees in a thirtieth of a second). my picks:
SIDE_X = HALF - 0.1                         # a foot on a side wall: its pad on the wall (across, model px)
SIDE_IN = 5.5                               # how far off the far wall it stands (past the corners' steps, 2.9)
SIDE_OFF = 1.0                              # how far a foot on a side wall comes off it in a step


# --- the burrow's blocks ---------------------------------------------------------------------------------------------
def solid(x, y, z):
    """Whether the burrow's ground is at this point (model px about the hole's middle): the earth under the grass
    with the mouth's and the shaft's openings and the chamber taken out (the silk and plants hold nothing)."""
    gx, gy, gz = x * SCALE, y * SCALE, z * SCALE
    if gy >= 0.0:
        return False
    if gy >= -32.0:
        if -8.0 <= gx < 8.0 and -8.0 <= gz < 8.0:
            return not sbb.opening(int(math.floor(gx + 8.0)), int(math.floor(gz + 8.0)), lower=gy < -16.0)
        if 8.0 <= gx < 24.0 and -8.0 <= gz < 8.0 and gy < -16.0:
            return False
    return True


def depth_in(p, cap=4.0):
    """How deep a point is in the ground (0 if in the air): the shortest way out along the six axes, to cap px."""
    if not solid(*p):
        return 0.0
    best = cap
    for ax in range(3):
        for sgn in (1.0, -1.0):
            d = 0.2
            while d < best:
                q = list(p)
                q[ax] += sgn * d
                if not solid(*q):
                    best = d
                    break
                d += 0.2
    return best


# --- turning about the hole's middle (the sit's twists, below) --------------------------------------------------------
AXIS_Z = -CHAMBER_X                     # the hole's middle in UP's frame (x 0)


def about_hole(v, yaw):
    """A point in UP's frame turned by yaw (degrees, GeckoLib's way: negative to the left) about the hole's middle."""
    r = mat_vec(euler([0.0, yaw, 0.0]), [v[0], 0.0, v[2] - AXIS_Z])
    return [r[0], v[1], r[2] + AXIS_Z]


def side_x(move, pt, t):
    """How far a point is to the spider's left at t (its own x): the frame's x, turned back by the move's turn."""
    yaw = move.yaw_at(t) if hasattr(move, "yaw_at") else 0.0
    return about_hole(pt, -yaw)[0] if yaw else pt[0]


def turned_hold(h, deg):
    """A foothold (point, normal) turned by deg about the hole's middle (a sit's holds a quarter turn on)."""
    return (about_hole(h[0], deg), mat_vec(euler([0.0, deg, 0.0]), list(h[1])))


# --- the track over the burrow's surfaces ----------------------------------------------------------------------------
class Frame:
    """A clip's start place: the root's spot (x, y about the hole's middle) and its heading (west or east), the model's
    -z its way ahead. to_world() takes the model's coordinates (x left, y up, z back) into the burrow's."""

    def __init__(self, x, y, facing):
        self.x, self.y, self.facing = x, y, facing

    def to_world(self, p):
        if self.facing == "west":
            return (self.x + p[2], self.y + p[1], -p[0])
        return (self.x - p[2], self.y + p[1], p[0])


class Profile:
    """The surfaces a move goes over: a line of three pieces in the move's frame (y up, z back; the travel toward -z),
    s its length along it from the first corner (negative before it). The normals point out of the ground."""

    def __init__(self, frame, pts, normals):
        self.frame, self.pts, self.normals = frame, pts, normals
        self.len = [math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(pts, pts[1:])]
        self.corner_s = [0.0, self.len[1]]
        # an inside corner turns toward its piece's normal, the lip away from it
        self.inside = []
        for i in (0, 1):
            a, b, c = pts[i], pts[i + 1], pts[i + 2]
            nxt = ((c[0] - b[0]) / self.len[i + 1], (c[1] - b[1]) / self.len[i + 1])
            self.inside.append(nxt[0] * normals[i][0] + nxt[1] * normals[i][1] > 0)

    def piece(self, s):
        if s <= 0.0:
            return 0, s + self.len[0]
        if s <= self.len[1]:
            return 1, s
        return 2, s - self.len[1]

    def surf(self, s):
        """(y, z) of the surface at s and its normal (ny, nz)."""
        i, u = self.piece(s)
        a, b = self.pts[i], self.pts[i + 1]
        f = u / self.len[i]
        return (a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f), self.normals[i]

    def smooth_normal(self, s, reach=4.0):
        """The normal turned smoothly through each corner (a swinging foot arcs round it, not into it)."""
        for k, cs in enumerate(self.corner_s):
            if abs(s - cs) < reach:
                n0, n1 = self.normals[k], self.normals[k + 1]
                f = ease((s - cs + reach) / (2.0 * reach))
                v = (n0[0] * (1 - f) + n1[0] * f, n0[1] * (1 - f) + n1[1] * f)
                ln = math.hypot(*v) or 1.0
                return (v[0] / ln, v[1] / ln)
        return self.surf(s)[1]

    def distance(self, p):
        """The distance of a point (y, z) from the surfaces."""
        best = 1e9
        for a, b in zip(self.pts, self.pts[1:]):
            dy, dz = b[0] - a[0], b[1] - a[1]
            ln2 = dy * dy + dz * dz
            f = max(0.0, min(1.0, ((p[0] - a[0]) * dy + (p[1] - a[1]) * dz) / ln2))
            best = min(best, math.hypot(p[0] - a[0] - f * dy, p[1] - a[1] - f * dz))
        return best

    def nearest(self, p):
        """The s of the surface point nearest to p (y, z)."""
        best, start = (1e9, 0.0), -self.len[0]
        for i, (a, b) in enumerate(zip(self.pts, self.pts[1:])):
            dy, dz = b[0] - a[0], b[1] - a[1]
            ln = self.len[i]
            f = max(0.0, min(1.0, ((p[0] - a[0]) * dy + (p[1] - a[1]) * dz) / (ln * ln)))
            d = math.hypot(p[0] - a[0] - f * dy, p[1] - a[1] - f * dz)
            if d < best[0] - 1e-9:
                best = (d, start + f * ln)
            start += ln
        return best[1]

    def nudge(self, s):
        """A foothold kept off the inside corner and the lip."""
        for k, cs in enumerate(self.corner_s):
            lo, hi = (cs - INSIDE_CLEAR, cs + INSIDE_CLEAR) if self.inside[k] else (cs - LIP_CLEAR, cs + LIP_CLEAR)
            if lo < s < hi:
                return lo if s < 0.5 * (lo + hi) else hi
        return s

    def room(self, s):
        """How far across a foot may reach at s: drawn in below the rim (the shaft's width, less by the far wall)."""
        (y, z), _ = self.surf(s)
        wx, wy, _ = self.frame.to_world((0.0, y, z))
        if wy > -0.5:
            return 99.0
        if wx < -STEPPED + 0.5:
            return WALL_ROOM
        if wx < BLK / 2.0:
            return SHAFT_ROOM
        return 99.0


class Track:
    """The line the waist rides: the surfaces' offset by the body's height (higher by the lip), the inside corner
    rounded, the lip gone round in an arc; sigma its length. Each point remembers the surface s it stands over."""

    def __init__(self, prof, s0, s1, lip_lift=2.4, ds=0.2, height=HEIGHT, rounded=3.0):
        self.prof = prof
        self.height = height                     # the waist's height off the surfaces (higher carrying prey)
        lip_s = [cs for k, cs in enumerate(prof.corner_s) if not prof.inside[k]][0]

        def h(s):
            return height + lip_lift * max(0.0, 1.0 - abs(s - lip_s) / 14.0) ** 2

        raw = []
        prev_n = None
        n_steps = int((s1 - s0) / ds)
        for k in range(n_steps + 1):
            s = s0 + k * ds
            (y, z), n = prof.surf(s)
            if prev_n is not None and n != prev_n:
                ci = min(range(2), key=lambda i: abs(prof.corner_s[i] - s))
                if not prof.inside[ci]:
                    (cy, cz), _ = prof.surf(prof.corner_s[ci])
                    a0, a1 = math.atan2(prev_n[0], prev_n[1]), math.atan2(n[0], n[1])
                    while a1 - a0 > math.pi:
                        a1 -= 2 * math.pi
                    while a1 - a0 < -math.pi:
                        a1 += 2 * math.pi
                    hh = h(prof.corner_s[ci])
                    for j in range(1, 24):
                        a = a0 + (a1 - a0) * j / 24.0
                        raw.append((cy + math.sin(a) * hh, cz + math.cos(a) * hh, prof.corner_s[ci]))
            hh = h(s)
            raw.append((y + n[0] * hh, z + n[1] * hh, s))
            prev_n = n
        # the inside corner: drop the points nearer the other surface than the height, then round the corner off
        pts = [p for p in raw if prof.distance(p[:2]) >= h(p[2]) * 0.985]
        r = int(round(rounded / ds))             # rounded over about 3 px either side (straight pieces stay straight)
        for _ in range(3):
            n = len(pts)
            pts = [tuple(sum(pts[min(n - 1, max(0, i + k))][j] for k in range(-r, r + 1)) / (2 * r + 1) for j in range(3))
                   for i in range(n)]
        self.pts = pts
        self.sig = [0.0]
        for a, b in zip(pts, pts[1:]):
            self.sig.append(self.sig[-1] + math.hypot(b[0] - a[0], b[1] - a[1]))

    def at(self, sigma):
        """(y, z, s) at sigma along the track (held at its ends)."""
        sg = self.sig
        if sigma <= sg[0]:
            return self.pts[0]
        if sigma >= sg[-1]:
            return self.pts[-1]
        lo, hi = 0, len(sg) - 1
        while hi - lo > 1:
            mid = (lo + hi) // 2
            if sg[mid] <= sigma:
                lo = mid
            else:
                hi = mid
        f = (sigma - sg[lo]) / ((sg[hi] - sg[lo]) or 1.0)
        a, b = self.pts[lo], self.pts[hi]
        return tuple(a[j] + (b[j] - a[j]) * f for j in range(3))

    def find(self, fn, lo=None, hi=None):
        """The first sigma where fn(y, z) turns true (the track searched in fine steps)."""
        lo = self.sig[0] if lo is None else lo
        hi = self.sig[-1] if hi is None else hi
        s = lo
        while s <= hi:
            y, z, _ = self.at(s)
            if fn(y, z):
                return s
            s += 0.05
        raise ValueError("not on the track")


def body_on(track, sigma):
    """The waist's place (y, z), the body's pitch (degrees, negative nose up) and the abdomen's bend at sigma."""
    qy, qz, qs = track.at(sigma)
    fy, fz, _ = track.at(sigma + AHEAD)
    ay, az, _ = track.at(sigma - BEHIND)
    if sigma + AHEAD > track.sig[-1]:          # past the track's end: keep its last way
        py, pz, _ = track.at(track.sig[-1] - AHEAD)
        fy, fz = qy + (qy - py), qz + (qz - pz)
    pitch = math.degrees(math.atan2(-(fy - qy), -(fz - qz)))
    m = euler([pitch, 0.0, 0.0])
    b = mat_vec(transpose(m), [0.0, ay - qy, az - qz])
    bend = math.degrees(math.atan2(b[1], b[2]))
    return (qy, qz), pitch, bend, qs


# --- the legs' steps -------------------------------------------------------------------------------------------------
def leg_ahead(key):
    """How far ahead of the waist a leg's foot stands (along the travel)."""
    return PEDICEL[2] - RIG["legs"][key]["foot0"][2]


TUBE_REACH = {"1": 3.0, "2": 4.5, "3": -5.0, "4": -3.0}   # in the shaft the legs reach more along the body (up and down
                                                          # the tube) than out to the sides, as a spider in a burrow does


def ideal_s(prof, track, key, sigma, tube=False):
    """The surface s where a leg's foot would stand under the body at sigma: its rest place beside the waist turned
    with the body's pitch, dropped onto the nearest surface (in the shaft reaching further along the body)."""
    (qy, qz), pitch, _, _ = body_on(track, sigma)
    ahead = leg_ahead(key) + (TUBE_REACH[key[1]] if tube else 0.0)
    m = euler([pitch, 0.0, 0.0])
    v = mat_vec(m, [0.0, -track.height, -ahead])
    return prof.nearest((qy + v[1], qz + v[2]))


def lateral(key, room, spread=1.0):
    f0 = RIG["legs"][key]["foot0"][0]
    return math.copysign(min(abs(f0) * spread, room), f0)


# --- the model, for checking legs against the earth -------------------------------------------------------------------
MODEL = lab.Model("king_baboon_spider")


def lab_pose(p):
    return {b: (tuple(c.get("rotation", (0, 0, 0))), tuple(c.get("position", (0, 0, 0))), (1, 1, 1)) for b, c in p.items()}


def sample_points(corners):
    """A box's corners, its edges' middles and its faces' middles (26 points)."""
    pts = list(corners)
    for i in range(8):
        for j in range(i + 1, 8):
            if bin(i ^ j).count("1") == 1:
                pts.append(tuple((a + b) / 2.0 for a, b in zip(corners[i], corners[j])))
    for ax in range(3):
        for bit in (0, 1):
            group = [corners[k] for k in range(8) if (k >> (2 - ax)) & 1 == bit]
            pts.append(tuple(sum(c[j] for c in group) / 4.0 for j in range(3)))
    return pts


class LegPlan:
    """One leg's holds along a profile (s, across) and its swings between them (lift time, land time, lift height, how
    far the foot is drawn in toward the body at the swing's middle)."""

    def __init__(self, holds, swings):
        self.holds, self.swings = holds, swings

    def at(self, t):
        """(s, across, lift share 0..1 or None in stance, the hold before, the hold after, the swing's lift height)."""
        for i, (tl, td, lift, tuck) in enumerate(self.swings):
            if t < tl:
                return self.holds[i][0], self.holds[i][1], None, self.holds[i], self.holds[i], 0.0
            if t <= td:
                u = (t - tl) / max(1e-6, td - tl)
                a, b = self.holds[i], self.holds[i + 1]
                e = ease(u)
                across = a[1] + (b[1] - a[1]) * e
                across = math.copysign(max(1.0, abs(across) - tuck * math.sin(math.pi * u)), across)
                return a[0] + (b[0] - a[0]) * e, across, u, a, b, lift
        h = self.holds[-1]
        return h[0], h[1], None, h, h, 0.0

    def tuck_at(self, t):
        """How far the foot is drawn in toward the body in the swing at t (0 planted)."""
        for tl, td, _, tuck in self.swings:
            if tl <= t <= td:
                return tuck
        return 0.0


def stance_target(prof, s, across):
    """Where a planted foot stands (x, y, z), the normal of what it stands on (x, y, z) and the profile's normal there
    (y, z): on the surface at s, or (the far wall's piece, in the shaft) braced on the side wall beside it, SIDE_IN off
    the far wall, as a tarantula in its tube does."""
    (y, z), n = prof.surf(s)
    if prof.piece(s)[0] == 1:
        sgn = 1.0 if across >= 0.0 else -1.0
        return [sgn * SIDE_X, y + n[0] * SIDE_IN, z + n[1] * SIDE_IN], [-sgn, 0.0, 0.0], n
    return [across, y, z], [0.0, n[0], n[1]], n


def foot_target(prof, s, across, u=None, lift=0.0, key=None, a=None, b=None, tuck=0.0):
    """Where a foot is put in the move's frame (x, y, z), its normal (x, y, z) and its toe's bias: planted on its hold
    (s, across; stance_target), or in a swing (u its share) going straight from hold a to hold b, lifted away from the
    surfaces they stand on in the profile's plane (never in toward the body), its way out to a wider hold taken once it
    is up and its way in to a narrower one before it comes down; tuck draws it in toward the body (the planner's last
    resort)."""
    if u is None or a is None:
        tgt, n3, _ = stance_target(prof, s, across)
        return tgt, n3, 0.0
    A, nA, pA = stance_target(prof, a[0], a[1])
    B, nB, pB = stance_target(prof, b[0], b[1])
    e = ease(u)
    if abs(B[0]) > abs(A[0]) + 0.5:                 # out to a wider hold: once it is up
        ex = ease(max(0.0, min(1.0, (u - 0.35) / 0.65)))
    elif abs(B[0]) < abs(A[0]) - 0.5:               # in to a narrower one: before it comes down
        ex = ease(max(0.0, min(1.0, u / 0.65)))
    else:
        ex = e
    p = [A[0] + (B[0] - A[0]) * ex, A[1] + (B[1] - A[1]) * e, A[2] + (B[2] - A[2]) * e]
    dy, dz = pA[0] + pB[0], pA[1] + pB[1]
    ln = math.hypot(dy, dz)
    if ln < 1e-6:
        dy, dz = prof.smooth_normal(s)
        ln = 1.0
    arc = lift * math.sin(math.pi * u)
    p[1] += dy / ln * arc
    p[2] += dz / ln * arc
    sgn = 1.0 if p[0] >= 0.0 else -1.0
    off = SIDE_OFF * (abs(nA[0]) + abs(nB[0])) / 2.0 + tuck      # off the side wall a little, and the planner's tuck
    p[0] = sgn * max(1.0, abs(p[0]) - off * math.sin(math.pi * u))
    n3 = [nA[i] + (nB[i] - nA[i]) * e for i in range(3)]
    ln = math.sqrt(sum(c * c for c in n3)) or 1.0
    return p, [c / ln for c in n3], 10.0 * math.sin(math.pi * u)


PARTS = [c.get("_part") for b in RIG["bones"] for c in b.get("cubes", [])]
DEBUG = "--why" in sys.argv          # the planner says which holds and swings it could not clear
HAIR_DEPTH = 1.5                         # the legs' hairs may brush the earth this deep (they are thin spikes)


def foot_tip(p, key, xf=None):
    """The middle of the foot's pad's underside, where it stands, in the move's frame."""
    leg = RIG["legs"][key]
    b = RIG["by"][leg["names"][2]]
    pad = next(c for c in b["cubes"] if c.get("_part") == "leg_tarsus_pad")
    o, sz = pad["origin"], pad["size"]
    x = o[0] + sz[0] if leg["s"] > 0 else o[0]
    return MODEL.world(leg["names"][2], (x, o[1], o[2] + sz[2] / 2.0), lab_pose(p), xf)


def leg_fit(move, key, t, target, normal, a3):
    """How one leg fits with the body at t and its foot sent to target (the leg alone posed): how deep it goes into the
    earth, and how far its foot's pad falls short of the target (a hold it cannot reach)."""
    p = body_pose(move, t)[0]
    sa._solve_leg_ik_climb(p, key, target, normal_w=tuple(normal), a3_bias=a3)
    lp = lab_pose(p)
    xf = MODEL.transforms(lp)
    names = RIG["legs"][key]["names"]
    worst = 0.0
    for i, (bone, corners, _) in enumerate(MODEL.cubes):
        if bone not in names:
            continue
        steps = MODEL._steps(bone, xf)
        allow = HAIR_DEPTH if PARTS[i] == "hair_leg" else 0.35
        for q in sample_points([lab.place(steps, c) for c in corners]):
            d = depth_in(move.prof.frame.to_world(q))
            if d > allow:
                worst = max(worst, d - allow + 0.01)
    tip = foot_tip(p, key, xf)
    miss = math.sqrt(sum((a_ - b_) ** 2 for a_, b_ in zip(tip, target)))
    return worst, miss


def leg_depth(move, key, t, target, normal, a3):
    return leg_fit(move, key, t, target, normal, a3)[0]


REACH_SLACK = 1.0                        # a planted foot may fall this short of its hold (model px) without a fault


def plan_legs(move, t0, t1, starts=None, spread=None, fixed_end=None, stride=STRIDE):
    """Each leg's steps while the waist goes from move.sigma(t0) to move.sigma(t1): the walk's alternating fours,
    stepped by the way the body has come (slow going makes slow steps), each foot put where the body will be half a
    step on, kept off the corners and drawn in to the room there; every foot down again by t1. Each hold is tried with
    the leg posed through its stance and moved a little (along the surface, in toward the body) till the leg is clear
    of the earth; each swing lifted higher till it clears. starts: the holds the feet have at t0 (else where they
    stand at rest)."""
    sig0, sig1 = move.sigma(t0), move.sigma(t1)
    times = [t0 + (t1 - t0) * k / 400.0 for k in range(401)]
    sigs = [move.sigma(t) for t in times]

    def t_of(sg):
        if sg <= sigs[0]:
            return times[0]
        for k in range(1, len(sigs)):
            if sigs[k] >= sg:
                f = (sg - sigs[k - 1]) / ((sigs[k] - sigs[k - 1]) or 1.0)
                return times[k - 1] + (times[k] - times[k - 1]) * f
        return times[-1]

    spread = spread or {}
    prof, track = move.prof, move.track

    def width(key, s):
        """The foot's way out from the body's middle at s: drawn in to the room there, spread only out on the silk."""
        (y, z), _ = prof.surf(s)
        out = prof.frame.to_world((0.0, y, z))[1] > -0.5
        return lateral(key, prof.room(s), spread.get(key, 1.0) if out else 1.0)

    def hold_at(key, sg):
        s = ideal_s(prof, track, key, sg)
        if prof.room(s) < 99.0:
            s = ideal_s(prof, track, key, sg, tube=True)
        s = prof.nudge(s)
        return (s, width(key, s))

    def stance_times(ta, tb):
        k = max(2, int(math.ceil((tb - ta) / 0.08)))
        return [ta + (tb - ta) * i / k for i in range(k + 1)]

    def stance_depth(key, hold, ta, tb):
        """The worst fault of a leg standing on hold from ta to tb: how deep it goes in, plus how far it falls short."""
        tgt, n, _ = foot_target(prof, hold[0], hold[1])
        worst = 0.0
        for t in stance_times(ta, tb):
            d, miss = leg_fit(move, key, t, tgt, n, 0.0)
            worst = max(worst, d + max(0.0, miss - REACH_SLACK))
        return worst

    def clear_until(key, hold, ta, tb):
        """The last moment the leg on this hold is still clear of the earth and can still reach it (tb if all through)."""
        tgt, n, _ = foot_target(prof, hold[0], hold[1])
        last = ta
        for t in stance_times(ta, tb):
            d, miss = leg_fit(move, key, t, tgt, n, 0.0)
            if d > 0.0 or miss > REACH_SLACK:
                return last
            last = t
        return tb

    def clear_hold(key, base, prev_s, ta, tb):
        best = None
        for ds in (0.0, -2.0, 2.0, -4.0, 4.0, -6.0, 6.0, -9.0, 9.0):
            s = prof.nudge(base[0] + ds)
            if s < prev_s:
                continue
            for pull in (0.0, 1.2, 2.4):
                w0 = width(key, s)
                w = math.copysign(max(1.0, abs(w0) - pull), w0)
                d = stance_depth(key, (s, w), ta, tb)
                if best is None or d < best[0] - 1e-6:
                    best = (d, (s, w))
                if d <= 0.0:
                    return (s, w)
        return best[1] if best else None          # no hold on from the last (its ideal fell behind): it stays there

    plans = {}
    dist = sig1 - sig0
    n = max(1, int(math.ceil(dist / stride - 0.25))) if dist > 1.0 else 0
    dd = dist / n if n else 0.0
    for key in LEGS:
        off = 0.08 + 0.8 * sa.TETRA_PHASE[key]
        swings, aims = [], []
        for i in range(n):
            d_lift = (i + off) * dd
            tl = t_of(sig0 + d_lift)
            td = t_of(sig0 + d_lift + SWING_SHARE * dd)
            td = min(max(td, tl + 0.12), tl + SWING_MAX, t1 - 0.02)
            swings.append([tl, td, 2.6])
            aims.append(sig1 if i == n - 1 else min(sig1, sig0 + d_lift + 0.88 * dd))
        holds = [starts[key] if starts else hold_at(key, sig0)]
        if starts and swings:
            # a foot carried over from the clip before: it steps off before its leg would go into the earth or could
            # no longer reach it
            ok = clear_until(key, holds[0], t0, swings[0][0])
            if ok < swings[0][0]:
                dt = swings[0][0] - max(t0 + 0.02, ok - 0.04)
                swings[0][0] -= dt
                swings[0][1] -= dt
        for i in range(n):
            ta = swings[i][1]
            tb = swings[i + 1][0] if i + 1 < n else t1
            last = i == n - 1
            base = fixed_end[key] if (last and fixed_end and key in fixed_end) else hold_at(key, aims[i])
            nxt = clear_hold(key, base, holds[-1][0], ta, tb) or holds[-1]
            if DEBUG:
                d = stance_depth(key, nxt, ta, tb)
                if d > 0:
                    print(f"  {key} hold {i + 1} at s {nxt[0]:.1f} ({ta:.2f}-{tb:.2f} s) still {d:.2f} px in")
            holds.append(nxt)
        # each swing lifted, then drawn in toward the body, till it clears the earth (over the lip it starts higher)
        for i, sw in enumerate(swings):
            a, b = holds[i], holds[i + 1]
            over = any(not prof.inside[k] and min(a[0], b[0]) < cs < max(a[0], b[0])
                       for k, cs in enumerate(prof.corner_s))
            best = None
            # higher first, drawn in toward the body only if no height clears: a foot drawn in passes by its hip and
            # the leg swings round it (the jerk the user saw, 2026-12-04)
            for tuck in (0.0, 2.0, 4.0):
                for lift in ((4.2, 6.0, 8.0, 10.0) if over else (2.6, 4.0, 5.5, 7.0)):
                    plan = LegPlan([a, b], [(sw[0], sw[1], lift, tuck)])
                    worst = 0.0
                    for u in (0.15, 0.3, 0.45, 0.6, 0.75, 0.9):
                        t = sw[0] + (sw[1] - sw[0]) * u
                        s_, w_, uu, ha, hb, lf = plan.at(t)
                        tgt, nn, a3 = foot_target(prof, s_, w_, uu, lf, key, ha, hb, plan.tuck_at(t))
                        worst = max(worst, leg_depth(move, key, t, tgt, nn, a3))
                    if best is None or worst < best[0] - 1e-6:
                        best = (worst, lift, tuck)
                    if worst <= 0.0:
                        break
                if best[0] <= 0.0:
                    break
            sw[2] = best[1]
            sw.append(best[2])
            if DEBUG and best[0] > 0:
                print(f"  {key} swing {i} ({sw[0]:.2f}-{sw[1]:.2f} s) still {best[0]:.2f} px in (lift {sw[2]}, tuck {sw[3]})")
        plans[key] = LegPlan(holds, [tuple(sw) for sw in swings])
    return plans


# --- a move over the profile -----------------------------------------------------------------------------------------
class Move:
    """A body going along a track: sigma(t) from its keys, the legs' plans, the start's waist (for the root's path)."""

    def __init__(self, prof, track, keys):
        self.prof, self.track, self.keys = prof, track, keys
        self.legs = {}
        self.q0 = track.at(keys[0][1])[:2]
        self.pitch_add = self.bend_add = 0.0     # the body's own set on the track (degrees): carrying, front up

    def sigma(self, t):
        return spline(t, self.keys)


def body_pose(move, t):
    """The pose's root, body and abdomen at t (the legs left at rest): the root carried along with the waist, the body
    pitched and the abdomen bent to the track (and by the move's own set: carrying, its front up), a little sway while
    going."""
    sg = move.sigma(t)
    (qy, qz), pitch, bend, _ = body_on(move.track, sg)
    pitch += move.pitch_add + (move.pitch_at(t) if hasattr(move, "pitch_at") else 0.0)
    bend += move.bend_add
    p = sa._empty_pose()
    p["root"]["position"] = [0.0, qy - move.q0[0], qz - move.q0[1]]
    m = euler([pitch, 0.0, 0.0])
    rel = vsub(PEDICEL, BODY_PIV)
    turned = mat_vec(m, rel)
    p["body"]["position"] = [0.0, rel[1] - turned[1], rel[2] - turned[2]]
    w = math.sin(2.0 * math.pi * 1.6 * t)
    going = min(1.0, abs(move.sigma(t + 0.05) - move.sigma(t - 0.05)) / 1.5) if getattr(move, "sway", True) else 0.0
    p["body"]["rotation"] = [pitch, 1.2 * w * going, 1.4 * w * going]
    p["abdomen"]["rotation"] = [bend, -1.6 * w * going, -0.8 * w * going]
    yaw = move.yaw_at(t) if hasattr(move, "yaw_at") else 0.0
    if yaw:                                   # turned in the mouth: the whole spider about the hole's middle (SitTurn)
        p["root"]["position"] = about_hole(p["root"]["position"], yaw)
        p["root"]["rotation"] = [0.0, yaw, 0.0]
    if getattr(move, "body_from", None):      # a move starting from another clip's pose (the dive from the display)
        move.body_from(p, t)
    return p, w, going


def leg_target(move, key, t):
    """Where a leg's foot is put at t (the move's frame), its normal and its toe's bias, from either kind of plan."""
    leg = move.legs[key]
    if hasattr(leg, "target"):
        return leg.target(t)
    s, across, u, a, b, lift = leg.at(t)
    return foot_target(move.prof, s, across, u, lift, key, a, b, leg.tuck_at(t))


def leg_planted(move, key, t):
    leg = move.legs[key]
    return leg.planted(t) if hasattr(leg, "planted") else leg.at(t)[2] is None


def pose_on(move, t, extra=None):
    """The spider's pose on its move at t: the body as body_pose, the legs on their holds (lifted along the smoothed
    normal in a swing), the palps and jaws (each palp raised till it is clear of the earth); extra(p, t, palps) adds a
    clip's own touches before the legs are solved."""
    prof = move.prof
    p, w, going = body_pose(move, t)
    p["spinneret_left"]["rotation"] = [2.0, 2.5 * w * going, 0.0]
    p["spinneret_right"]["rotation"] = [2.0, -2.5 * w * going, 0.0]
    p["chelicera_left"]["rotation"] = [-2.0, 0.0, 0.0]
    p["chelicera_right"]["rotation"] = [-2.0, 0.0, 0.0]
    palps = {"l": [3.0 + 4.0 * w * going, 14.0 + 6.0 * w * going, -8.0],
             "r": [3.0 - 4.0 * w * going, 14.0 - 6.0 * w * going, -8.0]}
    lifts = {}
    if extra:
        lifts = extra(p, t, palps) or {}
    for side, (yaw, lift_d, bend) in palps.items():
        clear_palp(p, prof, side, yaw, lift_d, bend)
    for key in LEGS:
        tgt, n, a3 = leg_target(move, key, t)
        if key in lifts:                      # a clip's own lift of a planted foot (a feel, a settle)
            dy_, dz_, a3_ = lifts[key]
            yaw = move.yaw_at(t) if hasattr(move, "yaw_at") else 0.0
            dx_, _, dz_ = mat_vec(euler([0.0, yaw, 0.0]), [0.0, 0.0, dz_]) if yaw else (0.0, 0.0, dz_)
            tgt = [tgt[0] + dx_, tgt[1] + dy_, tgt[2] + dz_]
            a3 += a3_
        sa._solve_leg_ik_climb(p, key, tgt, normal_w=tuple(n), a3_bias=a3)
    return p


PALP_CUBES = {side: [i for i, (bone, _, _) in enumerate(MODEL.cubes) if bone.startswith(f"pedipalp_{side}")]
              for side in "lr"}


def clear_palp(p, prof, side, yaw, lift, bend):
    """Puts a palp as asked, raised (and its tip curled less) a few degrees at a time till it is clear of the earth: a
    palp feels the ground, it does not push into it."""
    chain = MODEL._chain(f"pedipalp_{side}2")
    for up in range(0, 64, 4):
        sa._set_palp_fk(p, side, yaw, lift + up, bend - 0.5 * up)
        xf = MODEL.transforms(lab_pose(p), chain)
        deep = 0.0
        for i in PALP_CUBES[side]:
            bone, corners, _ = MODEL.cubes[i]
            steps = MODEL._steps(bone, xf)
            for q in sample_points([lab.place(steps, c) for c in corners]):
                deep = max(deep, depth_in(prof.frame.to_world(q)))
        if deep <= 0.35:
            return


def up_profile():
    """Up from the chamber: its floor, the shaft's far (west) wall, the ground west of the hole. Its frame: the root at
    the chamber's middle facing west."""
    fr = Frame(CHAMBER_X, -H, "west")
    face = -HALF - CHAMBER_X              # the far wall's z in the frame (-57.1)
    return Profile(fr, [(0.0, 30.0), (0.0, face), (H, face), (H, face - 80.0)], [(1.0, 0.0), (0.0, 1.0), (1.0, 0.0)])


def down_profile():
    """Down from the silk: the ground west of the hole, the shaft's far wall, the floor into the chamber. Its frame:
    the root on the silk west of the hole facing east."""
    fr = Frame(RIM_X, 0.0, "east")
    lip = -(-HALF - RIM_X)                 # the lip's z in the frame (-18.6)
    far = -(CHAMBER_X + BLK / 2.0 - RIM_X)  # the chamber's east wall (-98.6)
    return Profile(fr, [(0.0, 30.0), (0.0, lip), (-H, lip), (-H, far + 6.0)], [(1.0, 0.0), (0.0, -1.0), (1.0, 0.0)])


UP = up_profile()
UP_TRACK = Track(UP, -70.0, H + 70.0)
DOWN = down_profile()
DOWN_TRACK = Track(DOWN, -40.0, H + 90.0)

# where the waist starts and stops on each track
UP_START = UP_TRACK.find(lambda y, z: z <= PEDICEL[2])                          # the chamber's middle
FACE = UP.pts[1][1]
OUT_Z = PEDICEL[2] - (CHAMBER_X - RIM_X)                                        # the root at RIM_X, facing west


def _sit_sigma():
    """Where the waist sits: the head's front (AHEAD on) a hair over the lip, its eyes looking out over the rim."""
    lo = UP_TRACK.find(lambda y, z: y > H * 0.6)
    s = lo
    while s < UP_TRACK.sig[-1]:
        fy, fz, _ = UP_TRACK.at(s + AHEAD)
        if fz <= FACE - 1.2 and fy >= H:
            return s
        s += 0.05
    raise ValueError("no sit")


UP_SIT = _sit_sigma()
UP_OUT = UP_TRACK.find(lambda y, z: y > H and z <= OUT_Z)
DOWN_START = DOWN_TRACK.find(lambda y, z: z <= PEDICEL[2])
DOWN_END = DOWN_TRACK.find(lambda y, z: y < -H + HEIGHT + 0.01 and z <= PEDICEL[2] - (CHAMBER_X - RIM_X))

SIT_SPREAD = {"l1": 1.15, "r1": 1.15, "l2": 1.12, "r2": 1.12}   # legs I and II spread on the silk in the sit


def timed(start, legs):
    """Keys for sigma(t) from a start and legs of (distance, speed px/s): the time each leg takes from its speed."""
    keys, t, sg = [(0.0, start)], 0.0, start
    for dist, speed in legs:
        t += dist / speed
        sg += dist
        keys.append((round(t, 4), sg))
    return tuple(keys)


# --- coming out of the mouth: footholds anywhere on the burrow's ground (2026-12-04, the user's pick, "Real rim
# footholds", after two tries on the track's line left legs III and IV crossed on one spot past the lip) ---------------
LANE_GAP = 20.0          # neighbouring legs of a side keep their headings this far apart (degrees; at rest 35 to 41)
FEET_APART = 5.0         # and their feet this far apart (model px)
OFF_N = 0.45             # the pad's middle off the surface (the solver's own offset, about)


def to_frame(fr, w):
    """A point about the hole's middle in a frame's coordinates (to_world's way back)."""
    if fr.facing == "west":
        return [-w[2], w[1] - fr.y, w[0] - fr.x]
    return [w[2], w[1] - fr.y, fr.x - w[0]]


def turn_to_frame(fr, n):
    return [-n[2], n[1], n[0]] if fr.facing == "west" else [n[2], n[1], -n[0]]


class FreeLeg:
    """One leg's footholds anywhere on the burrow's ground (a point in the move's frame and the normal of what it
    stands on) and its swings between them (lift time, land time, lift height)."""

    def __init__(self, holds, swings):
        self.holds, self.swings = holds, swings

    def target(self, t):
        """Where the foot is at t in the move's frame, the normal it stands on (or swings with) and its toe's bias."""
        for i, (tl, td, lift) in enumerate(self.swings):
            if t < tl:
                return self.holds[i][0], self.holds[i][1], 0.0
            if t <= td:
                return swing_point(self.holds[i], self.holds[i + 1], (t - tl) / max(1e-6, td - tl), lift)
        return self.holds[-1][0], self.holds[-1][1], 0.0

    def planted(self, t):
        return not any(tl <= t <= td for tl, td, _ in self.swings)


def swing_point(a, b, u, lift):
    """A foot's way from hold a to hold b, u its share of the swing: off a's surface, over and down onto b's (a cubic
    curve through points lifted off each, off a side wall only a little, as a foot drawn in toward the body passes by
    its hip and the leg whips round it); up out of the shaft onto the ground it first rises past the rim."""
    (A, nA), (B, nB) = a, b

    def off(n):
        return [c * (lift if n[1] > 0.7 else min(lift, 2.0)) for c in n]
    P1 = [A[i] + off(nA)[i] for i in range(3)]
    if nB[1] > 0.7 and nA[1] < 0.7:
        P1[1] = max(P1[1], B[1] + 0.6 * lift)
    P2 = [B[i] + off(nB)[i] for i in range(3)]
    e = ease(u)
    w = ((1 - e) ** 3, 3 * (1 - e) ** 2 * e, 3 * (1 - e) * e * e, e ** 3)
    p = [w[0] * A[i] + w[1] * P1[i] + w[2] * P2[i] + w[3] * B[i] for i in range(3)]
    n = [nA[i] + (nB[i] - nA[i]) * e for i in range(3)]
    ln = math.sqrt(sum(c * c for c in n)) or 1.0
    return p, [c / ln for c in n], 10.0 * math.sin(math.pi * u)


def ground_holds(fr):
    """Every foothold round the mouth in a frame (a point and its normal), a pixel apart: the ground's top with ground
    under the whole pad, and the shaft's side walls below the rim."""
    out = []
    for xw in range(-52, 17):
        for zw in range(-26, 27):
            if abs(zw) < 3 or not all(solid(xw + dx, -0.3, zw + dz) for dx in (-1.5, 0, 1.5) for dz in (-1.5, 0, 1.5)):
                continue
            out.append((to_frame(fr, (xw, 0.0, zw)), turn_to_frame(fr, (0.0, 1.0, 0.0))))
    for xw in range(-9, 10):
        for y in range(-16, -1):
            for sg in (1.0, -1.0):
                inside, wall = sg * (HALF - 0.6), sg * (HALF + 0.6)
                if solid(xw, y, inside) or not all(solid(xw + d, y + e, wall) for d in (-1.5, 1.5) for e in (-1.5, 1.5)):
                    continue
                out.append((to_frame(fr, (xw, float(y), sg * SIDE_X)), turn_to_frame(fr, (0.0, 0.0, -sg))))
    return out


def _rest_lanes():
    """Each leg's heading (degrees, round its hip in the body's own frame) and reach out from its hip at rest."""
    p = sa._empty_pose()
    bw, m = sa._body_world(p)
    out = {}
    for k in LEGS:
        out[k] = leg_geometry(bw, transpose(m), k, RIG["legs"][k]["foot0"], (0.0, 1.0, 0.0))[:2]
    return out


def leg_geometry(bw, mt, key, pos, n):
    """A foot at pos (normal n) seen from its hip in the body's frame: its heading (degrees), its reach out from the
    hip (along the body's floor) and whether the leg's three parts reach it (the solver's own sums)."""
    leg = RIG["legs"][key]
    tip = [pos[i] + n[i] * OFF_N for i in range(3)]
    rel = mat_vec(mt, vsub(tip, bw))
    h = leg["hip_rel"]
    dx, dy, dz = rel[0] - h[0], rel[1] - h[1], rel[2] - h[2]
    R = math.hypot(dx, dz)
    L1, L2, L3 = leg["L"]
    a3 = math.radians(leg["a0"][2])
    d = math.hypot(R - L3 * math.cos(a3), dy - L3 * math.sin(a3))
    ok = abs(L1 - L2) + 0.6 <= d <= 0.96 * (L1 + L2) and R >= 4.0
    return math.degrees(math.atan2(-dz, leg["s"] * dx)), R, ok


REST_LANES = _rest_lanes()


def plan_steps(move, order, starts, finals, t0, slot, swing, length, cands=None, sched=None):
    """Each leg's footholds as the body comes out: the legs of a side step one at a time in the order given (the right
    side half a step after the left), each foot put where its leg stays in its own lane through the time it stands
    there (its heading kept nearest its rest heading, its reach nearest its rest reach, LANE_GAP from its neighbours'
    headings and FEET_APART from their feet), the leg clear of the earth and reaching; a leg's last step onto its place
    in finals, when it has one. cands: the footholds to choose from (else ground_holds); sched: each leg's swings
    (lift, land) given outright (else from order, slot and swing)."""
    cands = cands if cands is not None else ground_holds(move.prof.frame)
    if sched is None:
        sched = {k: [] for k in LEGS}
        for side, keys in order.items():
            for i, k in enumerate(keys):
                tl = t0 + (0.5 * slot if side == "r" else 0.0) + i * slot
                sched[k].append((tl, tl + swing))
    known = {k: [(0.0, sched[k][0][0] if sched[k] else length, starts[k])] for k in LEGS}
    frames = {}

    def body_at(t):
        tt = round(t, 3)
        if tt not in frames:
            bw, m = sa._body_world(body_pose(move, tt)[0])
            frames[tt] = (bw, transpose(m))
        return frames[tt]

    def hold_of(k, t):
        for a, b, h in known[k]:
            if a <= t <= b:
                return h
        return None

    def stance_fault(k, hold, ta, tb):
        worst = 0.0
        n = max(2, int(math.ceil((tb - ta) / 0.08)))
        for i in range(n + 1):
            d, miss = leg_fit(move, k, ta + (tb - ta) * i / n, hold[0], hold[1], 0.0)
            worst = max(worst, d + max(0.0, miss - REACH_SLACK))
        return worst

    def score(k, hold, ta, tb):
        side, i = k[0], int(k[1])
        psi0, r0 = REST_LANES[k]
        n = max(2, int(math.ceil((tb - ta) / 0.08)))
        lane = reach = short = close = 0.0
        for j in range(n + 1):
            t = ta + (tb - ta) * j / n
            bw, mt = body_at(t)
            psi, R, ok = leg_geometry(bw, mt, k, hold[0], hold[1])
            if not ok:
                return None
            lane, reach = max(lane, abs(psi - psi0)), max(reach, abs(R - r0))
            for nb in (i - 1, i + 1):
                if not 1 <= nb <= 4:
                    continue
                other = hold_of(f"{side}{nb}", t)
                if other is None:
                    continue
                po = leg_geometry(bw, mt, f"{side}{nb}", other[0], other[1])[0]
                gap = (po - psi) if nb < i else (psi - po)
                short = max(short, LANE_GAP - gap + 3.0 * max(0.0, -gap))
                close = max(close, FEET_APART - math.dist(hold[0], other[0]))
        return lane + 0.6 * reach + 3.0 * max(0.0, short) + 4.0 * max(0.0, close)

    holds = {k: [starts[k]] for k in LEGS}
    if DEBUG:
        for k in LEGS:
            f = stance_fault(k, starts[k], t0, sched[k][0][0])
            if f > 0:
                print(f"  {k} start hold ({t0:.2f}-{sched[k][0][0]:.2f} s) {f:.2f} px off")
    swings = sorted(((td, tl, k, i) for k in LEGS for i, (tl, td) in enumerate(sched[k])))
    for td, tl, k, i in swings:
        last = i == len(sched[k]) - 1
        tb = length if last else sched[k][i + 1][0]
        if last and k in finals:
            hold = finals[k]
            if DEBUG and (f := stance_fault(k, hold, td, tb)) > 0:
                print(f"  {k} last hold ({td:.2f}-{tb:.2f} s) {f:.2f} px off")
        else:
            ranked = sorted((s, c) for c in cands
                            if (s := score(k, c, td, tb)) is not None
                            and (side_x(move, c[0], td) > 0) == (RIG["legs"][k]["s"] > 0))
            hold, best = None, None
            for s, c in ranked[:40]:
                f = stance_fault(k, c, td, tb)
                if f <= 0.0:
                    hold = c
                    break
                if best is None or f < best[0]:
                    best = (f, c)
            if hold is None:
                hold = best[1]
                if DEBUG:
                    print(f"  {k} hold {i + 1} ({td:.2f}-{tb:.2f} s) still {best[0]:.2f} px off")
        holds[k].append(hold)
        known[k][-1] = (known[k][-1][0], tl, known[k][-1][2])
        known[k].append((td, tb, hold))
    plans = {}
    for k in LEGS:
        sw = []
        for i, (tl, td) in enumerate(sched[k]):
            best = None
            for lift in (2.5, 4.0, 5.5, 7.0, 9.0):
                leg = FreeLeg(holds[k][i:i + 2], [(tl, td, lift)])
                worst = 0.0
                for u in (0.1, 0.2, 0.3, 0.4, 0.5, 0.6, 0.7, 0.8, 0.9):
                    tgt, nn, a3 = leg.target(tl + (td - tl) * u)
                    worst = max(worst, leg_depth(move, k, tl + (td - tl) * u, tgt, nn, a3))
                if best is None or worst < best[0] - 1e-6:
                    best = (worst, lift)
                if worst <= 0.0:
                    break
            if DEBUG and best[0] > 0:
                print(f"  {k} swing {i} ({tl:.2f}-{td:.2f} s) still {best[0]:.2f} px in (lift {best[1]})")
            sw.append((tl, td, best[1]))
        plans[k] = FreeLeg(holds[k], sw)
    return plans


OUT_ORDER = {s: [f"{s}{i}" for i in (1, 2, 3, 4) * 3] for s in "lr"}     # three waves, front to back (my pick)
OUT_SLOT, OUT_SWING, OUT_T0 = 0.25, 0.22, 0.10                        # a step every quarter second a side



class ThenLeg:
    """A leg on its track plan (LegPlan) up to its first step on a free plan (FreeLeg), then on that: shaft_up's climb,
    then its settle in the mouth."""

    def __init__(self, first, then, prof, key):
        self.first, self.then, self.prof, self.key = first, then, prof, key
        self.handover = then.swings[0][0] if then.swings else float("inf")

    def target(self, t):
        if t >= self.handover:
            return self.then.target(t)
        s, across, u, a, b, lift = self.first.at(t)
        return foot_target(self.prof, s, across, u, lift, self.key, a, b, self.first.tuck_at(t))

    def planted(self, t):
        return self.then.planted(t) if t >= self.handover else self.first.at(t)[2] is None


SETTLE_ORDER = {s: [f"{s}{i}" for i in (1, 2, 3, 4)] for s in "lr"}   # front to back, one leg of a side at a time
SETTLE_HOLD = 0.35                                                   # still in the sit after the last leg is down
SETTLE_SLOT, SETTLE_SWING = 0.34, 0.30                               # slower than its steps going (the body is still)


def _settle(mv, t0):
    """The legs spread into the sit once the head is at the rim (2026-12-04, the user: "fan out the legs"): each leg
    steps once, front to back a side at a time, to where it keeps its own lane round its hip (plan_steps with no rest
    places): legs I further out over the rim, II onto the ground beside the mouth, III onto the ground at the hole's
    sides, IV braced apart on the side wall behind (the user, seeing it beside the old sit: "the fanned out is perfect").
    Returns the free plans and the clip's new length."""
    starts = {}
    for k in LEGS:
        h = mv.legs[k].holds[-1]
        tgt, n, _ = stance_target(mv.prof, h[0], h[1])
        starts[k] = (tgt, n)
    L = t0 + (len(SETTLE_ORDER["l"]) - 1) * SETTLE_SLOT + 0.5 * SETTLE_SLOT + SETTLE_SWING + SETTLE_HOLD
    return plan_steps(mv, SETTLE_ORDER, starts, {}, t0, SETTLE_SLOT, SETTLE_SWING, L), L


def _shaft_up_move():
    to_wall = UP_TRACK.find(lambda y, z: z <= FACE + 9.0) - UP_START        # the floor to just short of the wall
    rest = UP_SIT - UP_START - to_wall
    keys = timed(UP_START, (
        (3.0, 7.0),                                    # off
        (to_wall - 7.0, PACE),                         # along the floor into the shaft's foot
        (14.0, 10.0),                                  # rearing onto the wall
        (rest - 3.0 - 7.0 - 9.0, PACE),                # up the wall head first (the legs add up to the sit exactly)
        (9.0, 7.0),                                    # its head comes up to the rim and stops
    ))
    mv = Move(UP, UP_TRACK, keys)
    L = keys[-1][0]
    mv.legs = plan_legs(mv, 0.0, L, spread=SIT_SPREAD, fixed_end=_sit_feet(mv))
    free, L = _settle(mv, L + 0.1)
    mv.legs = {k: ThenLeg(mv.legs[k], free[k], UP, k) for k in LEGS}
    return mv, L


SIT_OUT = {"l1": 6.0, "r1": 6.0, "l2": 2.0, "r2": 2.0}     # legs I and II out on the silk past the lip (px; my pick)


def _sit_feet(mv):
    """Where legs I and II end up in the sit: over the lip, on the silk round the mouth (the rest brace in the shaft)."""
    lip = next(cs for k, cs in enumerate(mv.prof.corner_s) if not mv.prof.inside[k])
    return {key: (lip + d, lateral(key, 99.0, SIT_SPREAD[key])) for key, d in SIT_OUT.items()}


SHAFT_UP, SHAFT_UP_LEN = _shaft_up_move()


def make_shaft_up():
    mv, L = SHAFT_UP, SHAFT_UP_LEN

    def at(t):
        return pose_on(mv, t, _sit_touch(min(1.0, max(0.0, (t - (L - 0.6)) / 0.6))))
    return build_clip(L, at, int(round(L * KEYS)), loop="hold")


def _sit_touch(k, t=0.0, L=3.0):
    """The sit's own touches, k its weight: the palps laid forward on the rim, the jaws resting; in the loop (t, L) the
    abdomen breathing, the palps shifting and a front leg lifting and settling."""
    def extra(p, tt, palps):
        u = (t % L) / L
        br = math.sin(2.0 * math.pi * u)
        p["abdomen"]["rotation"][0] += 1.6 * br * k
        p["body"]["rotation"][0] += -0.6 * br * k
        pl = pulse(u, 0.20, 0.10, 0.10, 0.12)
        pr = pulse(u, 0.62, 0.10, 0.10, 0.12)
        for side, pp in (("l", pl), ("r", pr)):
            yaw, lift, bend = palps[side]
            palps[side] = [yaw + (2.0 - yaw) * k, lift + (PALP_LIFT - lift) * k + 6.0 * pp * k, bend + (PALP_BEND - bend) * k]
        lifts = {}
        l1 = pulse(u, 0.30, 0.10, 0.12, 0.14)
        r1 = pulse(u, 0.72, 0.10, 0.10, 0.12)
        if l1 * k > 0:
            lifts["l1"] = (2.4 * l1 * k, -1.0 * l1 * k, 8.0 * l1 * k)
        if r1 * k > 0:
            lifts["r1"] = (1.8 * r1 * k, -0.6 * r1 * k, 6.0 * r1 * k)
        return lifts
    return extra


PALP_LIFT, PALP_BEND = -8.0, -26.0      # the palps laid forward on the rim in the sit (set by _fit_palps)


def make_mouth_sit():
    mv, L = SHAFT_UP, 3.0
    end = SHAFT_UP_LEN

    def at(t):
        return pose_on(mv, end, _sit_touch(1.0, t, L))
    return build_clip(L, at, 60, loop=True)


def OUT_KEYS(dist):
    """The body's way out: still while legs I to III come out of the sit (0.6 s), then up and out at about the walk's
    pace, slowing to a stop as the back legs come up."""
    return ((0.0, UP_SIT), (0.6, UP_SIT + 1.0), (2.6, UP_SIT + dist - 1.5), (3.0, UP_SIT + dist))


def _climb_out_move():
    """Out of the sit over the rim: the legs of a side step front to back one at a time (the right half a step after
    the left), three times, the last onto the stance it walks off in: I reaches ahead, II and III come up out of the
    shaft onto the ground beside the hole and ahead of it, IV grips higher up its side wall and comes out last; the
    body hauls out while they step."""
    dist = UP_OUT - UP_SIT
    keys = OUT_KEYS(dist)
    mv = Move(UP, UP_TRACK, keys)
    mv.q0 = SHAFT_UP.q0
    fr = mv.prof.frame
    starts = {k: tuple(leg_target(SHAFT_UP, k, SHAFT_UP_LEN)[:2]) for k in LEGS}
    L = OUT_T0 + (len(OUT_ORDER["l"]) - 1) * OUT_SLOT + 0.5 * OUT_SLOT + OUT_SWING + 0.05
    end = body_pose(mv, L)[0]["root"]["position"]
    finals = {k: ([RIG["legs"][k]["foot0"][0], end[1] + RIG["legs"][k]["foot0"][1], end[2] + RIG["legs"][k]["foot0"][2]],
                  [0.0, 1.0, 0.0]) for k in LEGS}
    mv.legs = plan_steps(mv, OUT_ORDER, starts, finals, OUT_T0, OUT_SLOT, OUT_SWING, L)
    return mv, L


def make_mouth_climb_out():
    mv, L = _climb_out_move()

    def at(t):
        return pose_on(mv, t, _sit_touch(max(0.0, 1.0 - t / 0.5)))
    made = build_clip(L, at, int(round(L * KEYS)), loop="hold")
    return made


def _shaft_down_move():
    to_lip = DOWN_TRACK.find(lambda y, z: z <= DOWN.pts[1][1] + 3.0) - DOWN_START
    to_floor = DOWN_TRACK.find(lambda y, z: y < -H + HEIGHT + 0.6) - DOWN_START
    keys = timed(DOWN_START, (
        (2.5, 7.0),                                    # off
        (to_lip - 4.5, PACE),                          # up to the rim
        (11.0, 9.0),                                   # the head and legs I in, tipping over the lip
        (to_floor - to_lip - 6.0 - 9.0, PACE),         # down the far wall head first
        (15.0, 10.0),                                  # onto the floor
        (DOWN_END - DOWN_START - to_floor - 9.0 - 3.0, PACE),   # along it into the chamber
        (3.0, 7.0),                                    # and stops
    ))
    mv = Move(DOWN, DOWN_TRACK, keys)
    L = keys[-1][0]
    mv.legs = plan_legs(mv, 0.0, L)
    return mv, L


def make_shaft_down():
    mv, L = _shaft_down_move()
    return build_clip(L, lambda t: pose_on(mv, t), int(round(L * KEYS)), loop="hold")


# --- down with its prey, and eating it (2026-12-04, the hunt plan's C2) ------------------------------------------------
# Home with a cricket in its jaws it goes down head first as in shaft_down, its body set as the carry holds it
# (tools/spider_cricket_duet.py, the approved carry: the waist higher off the ground, the front pitched up, the abdomen
# bent, the jaws and palps closed round the cricket), so the cricket under its jaws keeps clear of the walls; on the
# chamber's floor it eats it (chamber_eat, a loop: its jaws working one then the other, its palps turning the prey).
# Tarantulas carry prey home in their jaws and eat in their burrow. my picks.
CARRY_PACE = 12.0               # down the tube at its carry's walking pace (spider_cricket_duet.CARRY_SPEED; walk 14)
CARRY_PALP = (8.0, -28.0, -12.0)   # the palps holding the prey under the jaws (carry_hold_pose's, still)
CARRY_STRIDE = 8.0              # its steps carrying (model px of the body's way a step): its body higher, its legs reach
                                # less far fore and aft (at the walk's 11 its back feet fell 3.5 px short setting off)
EAT_LEN = 2.4                   # the eating loop (s)
CARRY_SIZES = (0.75, 1.0, 1.1)  # the spider's sizes the carried cricket is checked at (male 0.75 to 0.9, female 0.9 to
CRICKET_SIZES = (0.9, 1.1)      # 1.1) and the cricket's
PREY_THIN = ("antenna", "tibia", "tarsus")   # the carried prey's thin parts: its feelers and lower legs hang limp and
PREY_BRUSH = 4.5                # drag on the earth going round the corner onto the floor, as a dead insect's do, this deep
                                # at most (model px, about 1.5 world px at the biggest spider and cricket; measured 3.9);
                                # its body, head, abdomen, thighs and jaws stay clear (HAIR_DEPTH, a hair). Two tries to
                                # keep every part clear failed (the corner rounded wider, the waist lifted: the abdomen
                                # into the rim instead), the dangling legs being longer than the gap under the body.
_CARRY = []


def carry_shape():
    """The carry's hold, read from the duet tool: (its waist's height off the ground, the body's pitch, the abdomen's
    bend, the jaws' and fangs' turns)."""
    if not _CARRY:
        import spider_cricket_duet as cd
        base = cd._carry_base()
        waist = MODEL.world("body", tuple(PEDICEL), lab_pose(cd.carry_hold_pose(0.0)))[1]
        jaws = {b: list(base[b]["rotation"]) for b in ("chelicera_left", "chelicera_right", "fang_left", "fang_right")}
        _CARRY.append((waist, base["body"]["rotation"][0], base["abdomen"]["rotation"][0], jaws))
    return _CARRY[0]


_CARRY_MOVE = []


def _carry_down_move():
    """shaft_down's way on a track at the carry's waist height, the body set as the carry holds it, at the carry's pace."""
    if _CARRY_MOVE:
        return _CARRY_MOVE[0]
    waist, pitch, bend, _ = carry_shape()
    track = Track(DOWN, -40.0, H + 90.0, height=waist)
    start = track.find(lambda y, z: z <= PEDICEL[2])
    end = track.find(lambda y, z: y < -H + waist + 0.01 and z <= PEDICEL[2] - (CHAMBER_X - RIM_X))
    to_lip = track.find(lambda y, z: z <= DOWN.pts[1][1] + 3.0) - start
    to_floor = track.find(lambda y, z: y < -H + waist + 0.6) - start
    keys = timed(start, (
        (2.5, 6.0),                                    # off
        (to_lip - 4.5, CARRY_PACE),                    # up to the rim
        (11.0, 7.5),                                   # the head and legs I in, tipping over the lip
        (to_floor - to_lip - 6.0 - 9.0, CARRY_PACE),   # down the far wall head first
        (15.0, 8.5),                                   # onto the floor
        (end - start - to_floor - 9.0 - 3.0, CARRY_PACE),   # along it into the chamber
        (3.0, 6.0),                                    # and stops
    ))
    mv = Move(DOWN, track, keys)
    mv.pitch_add, mv.bend_add = pitch, bend
    L = keys[-1][0]
    mv.legs = plan_legs(mv, 0.0, L, starts=_carry_starts(mv), stride=CARRY_STRIDE)
    _CARRY_MOVE.append((mv, L))
    return mv, L


def _carry_starts(mv):
    """Its feet where the carry's standing pose has them (carry_hold, the clip it goes down from), as holds on the
    ground: the game's blend into carry_down moves no foot (its first steps leave them as they can)."""
    import spider_cricket_duet as cd
    hold = cd.carry_hold_pose(0.0)
    root = body_pose(mv, 0.0)[0]["root"]["position"]
    out = {}
    for key in LEGS:
        f = foot_tip(hold, key)
        z = root[2] + f[2]
        best = None
        for i in range(-1200, 1):
            sg = i * 0.05
            (y, zz), _ = DOWN.surf(sg)
            if abs(y) > 0.01:
                continue
            if best is None or abs(zz - z) < best[0]:
                best = (abs(zz - z), sg)
        out[key] = (best[1], root[0] + f[0])
    return out


def _carry_jaws(chew=0.0):
    """A pose_on touch: the jaws, fangs and palps as the carry holds them (chew: the jaws worked, -1 to 1)."""
    _, _, _, jaws = carry_shape()

    def extra(p, t, palps):
        for b, r in jaws.items():
            p[b]["rotation"] = list(r)
        p["chelicera_left"]["rotation"][0] += 4.0 * chew       # one jaw then the other, working the prey
        p["chelicera_right"]["rotation"][0] -= 4.0 * chew
        palps["l"] = [CARRY_PALP[0] + 2.0 * chew, CARRY_PALP[1], CARRY_PALP[2]]
        palps["r"] = [CARRY_PALP[0] - 2.0 * chew, CARRY_PALP[1], CARRY_PALP[2]]
        return {}
    return extra


def make_carry_down():
    mv, L = _carry_down_move()
    return build_clip(L, lambda t: pose_on(mv, t, _carry_jaws()), int(round(L * KEYS)), loop="hold")


def eat_pose(te):
    """Eating on the chamber floor where carry_down ends: breathing, the jaws working, the palps turning the prey."""
    mv, L = _carry_down_move()
    u = (te % EAT_LEN) / EAT_LEN
    w = math.sin(2.0 * math.pi * u)
    p = pose_on(mv, L, _carry_jaws(math.sin(4.0 * math.pi * u)))
    p["body"]["position"][1] += 0.10 * w
    p["abdomen"]["rotation"][0] += 1.4 * w
    return p


def make_chamber_eat():
    return build_clip(EAT_LEN, eat_pose, int(round(EAT_LEN * KEYS)), loop=True)



# --- pushing the bolus out (the hunt plan's C3, 2026-12-04) -----------------------------------------------------------
# Fed, it comes up the shaft with the ball of its meal's hard bits in its jaws (the game draws it at the fang tips) and,
# from the sit, pushes it out: it leans out over the rim, its waist PUSH_REACH up its track, shoving the ball over the
# silk ahead of its jaws with its palps either side (real burrowing tarantulas bulldoze debris out with jaws and palps);
# there it opens its fangs and gives the ball a last shove with its palps (the game leaves the bolus there: the clip's
# "drop" mark), and settles back into its sit. Its feet stay on the sit's holds throughout. My picks: the times, the reach.
PUSH_LEN = 3.0
PUSH_REACH = 8.0                    # the waist's way out up its track and back (model px)
PUSH_KEYS = ((0.0, 0.0), (0.35, 0.0), (1.35, 1.0), (1.8, 1.0), (2.65, 0.0), (PUSH_LEN, 0.0))
DROP_AT = 1.55                      # the fangs open (s): the ball is left here


class HeldLeg:
    """A leg kept on one hold the whole clip (the sit's)."""

    def __init__(self, target):
        self.tgt = target

    def target(self, t):
        return self.tgt

    def planted(self, t):
        return True


_PUSH_MOVE = []


def _push_move():
    if not _PUSH_MOVE:
        mv = Move(UP, UP_TRACK, tuple((t, UP_SIT + PUSH_REACH * k) for t, k in PUSH_KEYS))
        mv.q0 = SHAFT_UP.q0                       # its root's path as shaft_up's (the burrow frame's place)
        mv.legs = {k: HeldLeg(leg_target(SHAFT_UP, k, SHAFT_UP_LEN)) for k in LEGS}
        _PUSH_MOVE.append(mv)
    return _PUSH_MOVE[0]


def push_pose(t):
    """push_out at t: the sit's pose (its loop's first frame) at both ends, the reach, the fangs and the shove between."""
    mv = _push_move()
    sit = _sit_touch(1.0)
    hold = pulse(t, 0.15, 0.35, 1.0, 0.5)          # the palps down beside the ball, pushing it (0.15 to 2.0 s)
    shove = pulse(t, DROP_AT - 0.1, 0.12, 0.08, 0.35)   # the last shove as the fangs let go
    fangs = pulse(t, DROP_AT - 0.08, 0.1, 0.25, 0.45)   # the fangs open and fold back

    def extra(p, tt, palps):
        sit(p, tt, palps)
        for side, sg in (("l", 1.0), ("r", -1.0)):
            yaw, lift, bend = palps[side]
            palps[side] = [yaw + 6.0 * hold + 4.0 * shove, lift - 6.0 * hold + 10.0 * shove, bend + 8.0 * hold - 6.0 * shove]
        p["fang_left"]["rotation"] = [-30.0 * fangs, -4.0 * fangs, -5.0 * fangs]
        p["fang_right"]["rotation"] = [-30.0 * fangs, 4.0 * fangs, 5.0 * fangs]
        p["chelicera_left"]["rotation"][0] += -6.0 * fangs
        p["chelicera_right"]["rotation"][0] += -6.0 * fangs
        return {}
    return pose_on(mv, t, extra)


def make_push_out():
    return build_clip(PUSH_LEN, push_pose, int(round(PUSH_LEN * KEYS)), loop="hold")


# --- ambush burst out of the burrow onto prey on the silk (the hunt plan's part C finale, 2026-12-04) ----------------
# Hungry and sitting in the mouth, an insect walks onto the silk ring (0.5 to 1.5 blocks out); the spider turns to face
# it and explodes out of the mouth in one athletic vault-pounce, landing cleanly on all 8 feet in duet_take_cricket's
# exact opening pose (idle(0) on y = 0) at 0.6, 0.8 or 1.0 blocks ahead of the hole's middle, with mark "spot" at the
# end root. Keyed at 40 Hz so the fast ~0.4 s rim vault never sags into LIP_EDGE between keyframes.
BURST_SPECS = (
    # (name, dist_blocks, length_s, vault_y_px, brake_dip_px, leg_lift_scale) — exact 20-tps tick multiples (8, 9, 10 ticks)
    ("mouth_burst_near", 0.60, 0.40, 2.4, 0.95, 1.00),
    ("mouth_burst_mid",  0.80, 0.45, 3.8, 1.20, 1.15),
    ("mouth_burst_far",  1.00, 0.50, 5.4, 1.45, 1.30),
)
BURST_KEYS = 40
BURST_SIZES = (0.75, 1.0, 1.1)

# Per-leg launch/touchdown windows in normalized clip time u = t / L (staggered front-to-back & subtly L/R so
# Pairs I-II whip forward first while Pairs III-IV drive off the rim/wall and vault cleanly over the stepped corners).
_BURST_SWING = {
    "l1": (0.08, 0.62, 4.8), "r1": (0.10, 0.64, 4.8),
    "l2": (0.11, 0.67, 4.8), "r2": (0.13, 0.69, 4.8),
    "l3": (0.13, 0.72, 5.6), "r3": (0.15, 0.74, 5.6),
    "l4": (0.11, 0.75, 6.8), "r4": (0.125, 0.77, 6.8),
}


def _burst_clamp(v, lo=0.0, hi=1.0):
    return lo if v < lo else hi if v > hi else v


def _burst_leg_point(key, a, b, u, lift, is_hind=False):
    """Smooth 3D cubic vault arc for one bursting leg from sit hold `a` = (pos, n) to idle(0) hold `b` = (pos, n).
    For Pair IV (anchored on the vertical shaft side wall at y = -3), the first control point tucks slightly IN off
    the side wall while lifting cleanly UP past the rim (y > 0) so even at 1.1x scale the tarsus never scrapes the
    shaft wall on liftoff, then flares out over the silk onto its landing hold."""
    (A, nA), (B, nB) = a, b
    e = ease(u)
    s_lat = 1.0 if A[0] >= 0.0 else -1.0
    if is_hind:
        # Step 1: peel slightly IN off the vertical side wall as it rises past the rim (clears wall at 1.1x!)
        P1 = [s_lat * max(6.8, abs(A[0]) - 3.2), B[1] + 0.98 * lift, A[2] - 2.0]
        # Step 2: once well above y = 0, arc smoothly out over the silk onto the landing foothold
        P2 = [B[0] + s_lat * 0.6, B[1] + 0.90 * lift, B[2] + 5.0]
    else:
        P1 = [A[0] + s_lat * 0.6, A[1] + 0.95 * lift, A[2] - 3.5]
        P2 = [B[0] + s_lat * 0.4, B[1] + 0.85 * lift, B[2] + 4.0]
    w0 = (1.0 - e) ** 3
    w1 = 3.0 * (1.0 - e) ** 2 * e
    w2 = 3.0 * (1.0 - e) * e * e
    w3 = e ** 3
    pos = [w0 * A[i] + w1 * P1[i] + w2 * P2[i] + w3 * B[i] for i in range(3)]
    n = [nA[i] + (nB[i] - nA[i]) * e for i in range(3)]
    ln = math.sqrt(sum(c * c for c in n)) or 1.0
    return pos, [c / ln for c in n], 10.0 * math.sin(math.pi * u)


def _burst_pose(t, dist_blocks, L, vault_y, brake_dip, lift_scale):
    """Builds the explosive mouth_burst pose at time t in UP.frame:
    exact mouth_sit(0) at t = 0.0 -> coil -> high-clearance rim vault -> shock-absorbing touchdown -> exact idle(0)
    (duet_take_cricket's exact t = 0 frame) at root [0, H, -CHAMBER_X - dist_blocks * BLK] at t = L."""
    u = _burst_clamp(t / L)
    # Exact start pose (mouth_sit at t = 0) & exact end pose (duet_take_cricket / idle at t = 0)
    p0 = pose_on(SHAFT_UP, SHAFT_UP_LEN, _sit_touch(1.0, 0.0, 3.0))
    idle0 = sa._pose_idle(0.0)
    dist_px = dist_blocks * BLK
    r0 = p0["root"]["position"]
    r1 = [0.0, H, -CHAMBER_X - dist_px]

    if u <= 1e-6:
        return p0

    # 1. Four-beat timing envelopes (all strictly 0 at u = 0 and u = 1 so both seams match to 0.000!)
    # Real burrow physics: drive vertically UP out of the shaft first (rise), so the hanging abdomen clears y = 0
    # BEFORE the horizontal blast (fwd) pulls it past LIP_EDGE (x = -11.43), even at 1.1x adult scale!
    coil = pulse(u, 0.00, 0.10, 0.01, 0.10)                            # 0.00..0.21 tiny load inside mouth
    rise = ease(_burst_clamp((u - 0.03) / 0.27))                       # 0.03..0.30 lifts waist out of hole FIRST
    s_fwd = _burst_clamp((u - 0.15) / 0.61)                            # 0.15..0.76 explosive horizontal vault
    fwd = ease(s_fwd) ** 1.12                                          # smooth lip exit -> explosive blast -> crisp brake
    arc_u = math.sin(math.pi * _burst_clamp((u - 0.10) / 0.66))        # 0.10..0.76 high vault clearance over rim
    arc = vault_y * (arc_u ** 1.05)
    level = ease(_burst_clamp((u - 0.12) / 0.56))                      # 0.12..0.68 pitch levels out over rim
    unfurl = ease(_burst_clamp((u - 0.06) / 0.40))                     # 0.06..0.46 abdomen unfolds early clear of lip
    brake = pulse(u, 0.64, 0.11, 0.03, 0.22)                           # 0.64..1.00 shock-absorbing landing dip

    p = sa._empty_pose()
    p["root"]["position"] = [
        0.0,
        r0[1] + (r1[1] - r0[1]) * rise + arc,
        r0[2] + (r1[2] - r0[2]) * fwd + 0.55 * coil,
    ]
    p["root"]["rotation"] = [0.0, 0.0, 0.0]

    # Body position blends cleanly from sit offset -> idle0 [0, 0, 0], with coil & braking compression
    bp0 = p0["body"]["position"]
    p["body"]["position"] = [
        0.0,
        bp0[1] * (1.0 - rise) - 0.35 * coil - brake_dip * brake,
        bp0[2] * (1.0 - rise) + 0.30 * coil - 0.55 * brake,
    ]
    # Body pitch: steep sit (-37.9) -> aggressive vault chest-up -> slight nose-down braking dip -> exact idle0
    br0, br1 = p0["body"]["rotation"], idle0["body"]["rotation"]
    p["body"]["rotation"] = [
        br0[0] * (1.0 - level) + br1[0] * level - 4.5 * arc_u + 4.2 * brake,
        br0[1] * (1.0 - level) + br1[1] * level,
        0.0,
    ]
    # Abdomen: steep shaft bend (-54.3) unfolds early + lifts slightly during vault so it clears LIP_EDGE at 1.1x!
    ar0, ar1 = p0["abdomen"]["rotation"], idle0["abdomen"]["rotation"]
    p["abdomen"]["rotation"] = [
        ar0[0] * (1.0 - unfurl) + ar1[0] * unfurl + 8.0 * arc_u - 5.5 * brake,
        ar0[1] * (1.0 - unfurl) + ar1[1] * unfurl,
        0.0,
    ]

    # Spinnerets & jaws (fangs stay 100% tucked so duet_take_cricket's own wind-up reveal stays crisp!)
    sp_l0, sp_r0 = p0["spinneret_left"]["rotation"], p0["spinneret_right"]["rotation"]
    sp_l1, sp_r1 = idle0["spinneret_left"]["rotation"], idle0["spinneret_right"]["rotation"]
    p["spinneret_left"]["rotation"] = [sp_l0[0] * (1.0 - level) + sp_l1[0] * level + 3.5 * arc_u,
                                       sp_l0[1] * (1.0 - level) + sp_l1[1] * level + 3.0 * arc_u, 0.0]
    p["spinneret_right"]["rotation"] = [sp_r0[0] * (1.0 - level) + sp_r1[0] * level + 3.5 * arc_u,
                                        sp_r0[1] * (1.0 - level) + sp_r1[1] * level - 3.0 * arc_u, 0.0]

    cl0, cr0 = p0["chelicera_left"]["rotation"], p0["chelicera_right"]["rotation"]
    cl1, cr1 = idle0["chelicera_left"]["rotation"], idle0["chelicera_right"]["rotation"]
    p["chelicera_left"]["rotation"] = [cl0[i] * (1.0 - level) + cl1[i] * level + (-4.5 * arc_u if i == 0 else 0.0) for i in range(3)]
    p["chelicera_right"]["rotation"] = [cr0[i] * (1.0 - level) + cr1[i] * level + (-4.5 * arc_u if i == 0 else 0.0) for i in range(3)]
    p["fang_left"]["rotation"] = [0.0, 0.0, 0.0]
    p["fang_right"]["rotation"] = [0.0, 0.0, 0.0]

    # Pedipalps: blend from sit rim rest -> raised eager ambush reach in vault -> exact idle0 (cleared off ground!)
    k_palp = ease(u)
    palp_reach = arc_u
    for side in ("l", "r"):
        if u >= 1.0 - 1e-6:
            for bn in RIG["palps"][side]["names"]:
                p[bn]["rotation"] = list(idle0[bn]["rotation"])
        else:
            yaw = 2.0 * (1.0 - k_palp) + 4.0 * palp_reach
            lift = PALP_LIFT * (1.0 - k_palp) + 32.0 * palp_reach + 6.0 * brake
            bend = PALP_BEND * (1.0 - k_palp) - 10.0 * palp_reach
            clear_palp(p, UP, side, yaw, lift, bend)

    # All 8 legs: planted on exact sit holds -> high-clearance vault -> planted on exact idle(0) holds (0.00 px slide!)
    if u >= 1.0 - 1e-6:
        for key in LEGS:
            for bn in RIG["legs"][key]["names"]:
                p[bn]["rotation"] = list(idle0[bn]["rotation"])
        return p

    for key in LEGS:
        start_tgt, start_n, _ = leg_target(SHAFT_UP, key, SHAFT_UP_LEN)
        f0 = RIG["legs"][key]["foot0"]
        end_tgt = [f0[0], r1[1] + f0[1], r1[2] + f0[2]]
        end_n = [0.0, 1.0, 0.0]
        tl, td, base_lift = _BURST_SWING[key]
        # Scale down early stance slightly on far burst so back legs never over-stretch before lifting
        if dist_blocks > 0.70 and key[1] in ("3", "4"):
            shift = 0.03 if dist_blocks < 0.90 else 0.055
            tl = max(0.08, tl - shift)
            td = max(tl + 0.42, td - shift * 0.5)
        if u < tl:
            tgt, n, a3 = start_tgt, start_n, 0.0
        elif u >= td:
            tgt, n, a3 = end_tgt, end_n, 0.0
        else:
            su = (u - tl) / max(1e-6, td - tl)
            tgt, n, a3 = _burst_leg_point(key, (start_tgt, start_n), (end_tgt, end_n),
                                          su, base_lift * lift_scale, is_hind=(key[1] == "4"))
        sa._solve_leg_ik_climb(p, key, tgt, normal_w=tuple(n), a3_bias=a3)

    return p


def make_mouth_burst(dist_blocks, L, vault_y, brake_dip, lift_scale):
    return build_clip(L, lambda t: _burst_pose(t, dist_blocks, L, vault_y, brake_dip, lift_scale),
                      int(round(L * BURST_KEYS)), loop="hold")


# --- burrow-mouth defensive threat suite (the hunt plan's A3.1, 2026-12-04) ------------------------------------------
# The user's signature King Baboon posture: peeking out of the silk-lined burrow with rear centered over the hole,
# carapace pitched steeply up, Pairs I & II + pedipalps reared high, 1.5x fangs bared up and out at the looming threat,
# and Pairs III & IV braced solidly on the grass/silk rim round the opening.
# Five clips in UP.frame (exact 20-tps tick multiples, 30-40 Hz keying + short_way):
#   mouth_pop                 0.35 s (7 ticks,  hold)   mouth_sit(0) -> mouth_threat_hold(0)
#   mouth_threat_hold         1.40 s (28 ticks, loop)   hissing display; marks rasp_1/2/3 at ticks 4, 14, 24
#   mouth_sink                0.50 s (10 ticks, hold)   mouth_threat_hold(0) -> mouth_sit(0) (fangs fold first!)
#   mouth_threat_turn_left    0.35 s (7 ticks,  hold)   display -> display turned 30 deg left about hole center
#   mouth_threat_turn_right   0.35 s (7 ticks,  hold)   display -> display turned 30 deg right about hole center
THREAT_POP_LEN = 0.35
THREAT_HOLD_LEN = 1.40
THREAT_SINK_LEN = 0.50
THREAT_TURN_LEN = 0.35
THREAT_TURN_DEG = 30.0
THREAT_KEYS = 40
THREAT_RASPS = (0.20, 0.70, 1.20)       # ticks 4, 14, 24 of the 28-tick loop (matches ground threat_hold)

# Root centered at the hole's middle at y = 0 in UP.frame -> maps to [0, 0, 0] in burrow frame so ±30 deg turns orbit
# cleanly around the exact hole center and scaling 0.75x..1.1x keeps all rim feet flush on y = 0!
HOLE_ROOT = [0.0, H, -CHAMBER_X]

# Braced rim footholds in local coordinates about HOLE_ROOT (in UP.frame: x across, y=0 ground, z back; front is -z):
# Chosen so every foot stands on solid ground around the 8x8 stepped opening at 0 deg AND ±30 deg even at 0.75x scale!
THREAT_RIM_LOCAL = {
    "l3": [ 16.2, 0.0, -8.8], "r3": [-16.2, 0.0, -8.8],
    "l4": [ 14.6, 0.0,  8.8], "r4": [-14.6, 0.0,  8.8],
}


def _rot_y_vec(v, deg):
    """Rotates vector v = [x, y, z] about +Y by `deg` degrees (matches GeckoLib/model_parts.turn_y)."""
    return mat_vec(euler([0.0, deg, 0.0]), v)


def _threat_rim_target(key, yaw_deg=0.0):
    """World foothold in UP.frame for braced rim leg `key` rotated by `yaw_deg` around HOLE_ROOT."""
    loc = _rot_y_vec(THREAT_RIM_LOCAL[key], yaw_deg)
    return [HOLE_ROOT[0] + loc[0], HOLE_ROOT[1] + loc[1], HOLE_ROOT[2] + loc[2]]


def _threat_display_pose(hold_u=0.0, root_yaw=0.0, body_yaw_lead=0.0, bob_y=0.0,
                         foot_yaws=None, foot_lifts=None):
    """Exact burrow-mouth defensive threat pose at loop phase `hold_u` in [0, 1) and hole-center yaw `root_yaw`."""
    p = sa._empty_pose()
    s1 = math.sin(hold_u * 2.0 * math.pi)
    s2 = math.sin(hold_u * 4.0 * math.pi)
    # Three sharp stridulation hiss bursts peaking cleanly at ticks 4 (0.20s), 14 (0.70s), 24 (1.20s)
    rasp = sum(pulse(hold_u, r / THREAT_HOLD_LEN - 0.05, 0.05, 0.04, 0.08) for r in THREAT_RASPS)
    vib = math.sin(hold_u * 24.0 * math.pi) * rasp

    p["root"]["position"] = list(HOLE_ROOT)
    p["root"]["rotation"] = [0.0, root_yaw, 0.0]

    # Carapace surges up & forward over the rim (pitched steeply -52 deg), rear/abdomen centered over the open pit!
    p["body"]["position"] = [0.0, 4.35 + 0.18 * s1 + bob_y, -3.50 + 0.12 * s1]
    p["body"]["rotation"] = [-52.0 + 2.2 * s1 - 1.8 * rasp, body_yaw_lead + 1.4 * s1, 0.0]
    # Abdomen hangs steeply into the open hole center (-52 + -22 = -74 deg world -> dead-center of ±11.43 opening!)
    p["abdomen"]["rotation"] = [-22.0 - 1.8 * s1 + 1.2 * rasp, -1.6 * s1 - 0.35 * body_yaw_lead, 0.0]
    p["spinneret_left"]["rotation"] = [5.0 + 3.0 * rasp, 7.0, 0.0]
    p["spinneret_right"]["rotation"] = [5.0 + 3.0 * rasp, -7.0, 0.0]

    # Chelicerae lift & spread wide exposing fiery crimson oral fringe; 1.5x obsidian fangs point boldly UP & OUT!
    p["chelicera_left"]["rotation"] = [-24.0 + 2.5 * s2 - 3.5 * rasp, -14.0 - 2.5 * rasp, 0.0]
    p["chelicera_right"]["rotation"] = [-24.0 + 2.5 * s2 - 3.5 * rasp, 14.0 + 2.5 * rasp, 0.0]
    p["fang_left"]["rotation"] = [-56.0 - 5.0 * rasp + 4.5 * vib, -5.0, -7.0 - 2.0 * rasp]
    p["fang_right"]["rotation"] = [-56.0 - 5.0 * rasp - 4.5 * vib, 5.0, 7.0 + 2.0 * rasp]

    # Pedipalps flare wide & high framing the fangs, rubbing vigorously on each stridulation hiss!
    sa._set_palp_fk(p, "l", -15.0 + 7.5 * vib + 3.0 * rasp, 48.0 + 4.0 * s2 + 5.0 * rasp, -24.0 + 6.0 * vib)
    sa._set_palp_fk(p, "r", -15.0 - 7.5 * vib + 3.0 * rasp, 48.0 - 4.0 * s2 + 5.0 * rasp, -24.0 - 6.0 * vib)

    # Pairs I & II reared skyward in a fierce King Baboon burrow-mouth display!
    # Pair I tallest & forward-curved like striking hooks; Pair II fanned wide & slightly lower like a defensive shield.
    w1_l = 4.2 * s2 + 5.0 * vib + 2.5 * rasp
    w1_r = -4.2 * s2 - 5.0 * vib + 2.5 * rasp
    sa._set_leg_fk_radial(p, "l1", psi_delta=-14.0, a1_delta=14.0 + 0.5 * w1_l,
                          a2_delta=42.0 + w1_l, a3_delta=28.0 + 0.5 * w1_l, body_comp=False)
    sa._set_leg_fk_radial(p, "r1", psi_delta=-14.0, a1_delta=14.0 + 0.5 * w1_r,
                          a2_delta=42.0 + w1_r, a3_delta=28.0 + 0.5 * w1_r, body_comp=False)
    w2_l = -2.8 * s2 + 2.5 * rasp
    w2_r = 2.8 * s2 + 2.5 * rasp
    sa._set_leg_fk_radial(p, "l2", psi_delta=14.0, a1_delta=18.0 + 0.5 * w2_l,
                          a2_delta=34.0 + w2_l, a3_delta=22.0 + 0.5 * w2_l, body_comp=False)
    sa._set_leg_fk_radial(p, "r2", psi_delta=14.0, a1_delta=18.0 + 0.5 * w2_r,
                          a2_delta=34.0 + w2_r, a3_delta=22.0 + 0.5 * w2_r, body_comp=False)

    # Pairs III & IV braced rock-solid on y = 0 rim holds around the hole!
    for key in ("l3", "r3", "l4", "r4"):
        fyaw = foot_yaws[key] if foot_yaws else root_yaw
        flift = foot_lifts[key] if foot_lifts else 0.0
        tgt = _threat_rim_target(key, fyaw)
        tgt[1] += flift
        sa._solve_leg_ik_climb(p, key, tgt, normal_w=(0.0, 1.0, 0.0), a3_bias=8.0 * (flift / 3.2) if flift > 0 else 0.0)
    return p


def _lerp_pose_channels(a, b, w, bones=None):
    """Smooth channel interpolation for selected bones (used to blend lifted FK limbs seamlessly from sit <-> threat)."""
    out = {}
    for bn in (bones or a.keys()):
        out[bn] = {}
        for ch in a[bn]:
            va, vb = a[bn][ch], b[bn][ch]
            out[bn][ch] = [va[i] + (vb[i] - va[i]) * w for i in range(len(va))]
    return out


def _mouth_pop_pose(t, L=THREAT_POP_LEN):
    """Explosive upward surge from mouth_sit(0) into mouth_threat_hold(0) with staggered fang reveal & rim step."""
    u = _burst_clamp(t / L)
    p0 = pose_on(SHAFT_UP, SHAFT_UP_LEN, _sit_touch(1.0, 0.0, 3.0))
    p1 = _threat_display_pose(0.0)
    if u <= 1e-6:
        return p0
    if u >= 1.0 - 1e-6:
        return p1

    # Crisp 3-beat pop: tiny rear-load -> explosive upward surge with slight aggressive overshoot -> lock into hold!
    coil = pulse(u, 0.00, 0.10, 0.00, 0.12)
    surge = ease(_burst_clamp((u - 0.04) / 0.80))
    over = pulse(u, 0.56, 0.16, 0.04, 0.24)               # subtle fierce flare peak right before locking into hold
    k_fang = ease(_burst_clamp((u - 0.22) / 0.66))         # switchblade fangs snap open mid-rise!
    k_raise = ease(_burst_clamp(u / 0.80))                 # Pairs I & II lift immediately clear off silk -> skyward!

    p = sa._empty_pose()
    r0, r1 = p0["root"]["position"], p1["root"]["position"]
    p["root"]["position"] = [
        0.0,
        r0[1] + (r1[1] - r0[1]) * surge + 0.35 * over,
        r0[2] + (r1[2] - r0[2]) * surge + 0.30 * coil,
    ]
    p["root"]["rotation"] = [0.0, 0.0, 0.0]

    bp0, bp1 = p0["body"]["position"], p1["body"]["position"]
    p["body"]["position"] = [
        0.0,
        bp0[1] + (bp1[1] - bp0[1]) * surge + 0.45 * over,
        bp0[2] + (bp1[2] - bp0[2]) * surge + 0.20 * coil,
    ]
    br0, br1 = p0["body"]["rotation"], p1["body"]["rotation"]
    p["body"]["rotation"] = [br0[0] + (br1[0] - br0[0]) * surge - 4.0 * over, 0.0, 0.0]
    ar0, ar1 = p0["abdomen"]["rotation"], p1["abdomen"]["rotation"]
    p["abdomen"]["rotation"] = [ar0[0] + (ar1[0] - ar0[0]) * surge + 2.5 * over, 0.0, 0.0]

    for bn in ("spinneret_left", "spinneret_right"):
        p[bn]["rotation"] = [p0[bn]["rotation"][i] + (p1[bn]["rotation"][i] - p0[bn]["rotation"][i]) * surge for i in range(3)]
    for bn in ("chelicera_left", "chelicera_right"):
        p[bn]["rotation"] = [p0[bn]["rotation"][i] + (p1[bn]["rotation"][i] - p0[bn]["rotation"][i]) * surge for i in range(3)]
    for bn in ("fang_left", "fang_right"):
        p[bn]["rotation"] = [p1[bn]["rotation"][i] * k_fang for i in range(3)]

    # Pedipalps sweep up cleanly off the rim into wide threat frame
    for bn in ("pedipalp_l1", "pedipalp_l2", "pedipalp_r1", "pedipalp_r2"):
        p[bn]["rotation"] = [p0[bn]["rotation"][i] + (p1[bn]["rotation"][i] - p0[bn]["rotation"][i]) * k_raise for i in range(3)]

    # Pairs I & II whip off the silk skyward (smooth joint-space blend from sit -> threat display, arched cleanly UP)
    front_bones = [bn for k in ("l1", "r1", "l2", "r2") for bn in RIG["legs"][k]["names"]]
    blended = _lerp_pose_channels(p0, p1, k_raise, front_bones)
    for bn, ch in blended.items():
        p[bn]["rotation"] = ch["rotation"]

    # Pair III steps briskly onto its wider threat rim hold; Pair IV peels off shaft wall up onto its rim hold!
    step_sched = {
        "l3": (0.14, 0.62, 3.2), "r3": (0.20, 0.68, 3.2),
        "l4": (0.10, 0.66, 5.2), "r4": (0.14, 0.70, 5.2),
    }
    for key, (tl, td, lift) in step_sched.items():
        start_tgt, start_n, _ = leg_target(SHAFT_UP, key, SHAFT_UP_LEN)
        end_tgt = _threat_rim_target(key, 0.0)
        end_n = [0.0, 1.0, 0.0]
        if u < tl:
            tgt, n, a3 = start_tgt, start_n, 0.0
        elif u >= td:
            tgt, n, a3 = end_tgt, end_n, 0.0
        else:
            su = (u - tl) / max(1e-6, td - tl)
            tgt, n, a3 = _burst_leg_point(key, (start_tgt, start_n), (end_tgt, end_n),
                                          su, lift, is_hind=(key[1] == "4"))
        sa._solve_leg_ik_climb(p, key, tgt, normal_w=tuple(n), a3_bias=a3)
    return p


def _mouth_sink_pose(t, L=THREAT_SINK_LEN):
    """Deliberate de-escalation from mouth_threat_hold(0) back into mouth_sit(0):
    fangs fold safely FIRST -> Pairs I & II lower onto silk -> waist & Pair IV ease cleanly back down into the mouth."""
    u = _burst_clamp(t / L)
    p0 = _threat_display_pose(0.0)
    p1 = pose_on(SHAFT_UP, SHAFT_UP_LEN, _sit_touch(1.0, 0.0, 3.0))
    if u <= 1e-6:
        return p0
    if u >= 1.0 - 1e-6:
        return p1

    # Authentic de-escalation: fangs tuck first (0.00..0.46), front legs lower (0.10..0.84), body settles (0.24..0.96),
    # and root_y drops into mouth_sit's below-ground anchor in the final slide (0.64..1.00) -> 0 faults at 0.75x..1.1x!
    k_fang = 1.0 - ease(_burst_clamp(u / 0.46))
    k_lower = ease(_burst_clamp((u - 0.10) / 0.78))
    k_sink = ease(_burst_clamp((u - 0.24) / 0.72))
    k_root_y = ease(_burst_clamp((u - 0.64) / 0.36))

    p = sa._empty_pose()
    r0, r1 = p0["root"]["position"], p1["root"]["position"]
    p["root"]["position"] = [0.0, r0[1] + (r1[1] - r0[1]) * k_root_y, r0[2] + (r1[2] - r0[2]) * k_sink]
    p["root"]["rotation"] = [0.0, 0.0, 0.0]

    bp0, bp1 = p0["body"]["position"], p1["body"]["position"]
    # Compensate body_pos Y for (k_sink - k_root_y) so the body itself descends smoothly on k_sink!
    y_comp = (r1[1] - r0[1]) * (k_sink - k_root_y)
    p["body"]["position"] = [0.0, bp0[1] + (bp1[1] - bp0[1]) * k_sink + y_comp, bp0[2] + (bp1[2] - bp0[2]) * k_sink]
    br0, br1 = p0["body"]["rotation"], p1["body"]["rotation"]
    p["body"]["rotation"] = [br0[0] + (br1[0] - br0[0]) * k_sink, 0.0, 0.0]
    ar0, ar1 = p0["abdomen"]["rotation"], p1["abdomen"]["rotation"]
    p["abdomen"]["rotation"] = [ar0[0] + (ar1[0] - ar0[0]) * k_sink, 0.0, 0.0]

    for bn in ("spinneret_left", "spinneret_right", "chelicera_left", "chelicera_right"):
        p[bn]["rotation"] = [p0[bn]["rotation"][i] + (p1[bn]["rotation"][i] - p0[bn]["rotation"][i]) * k_lower for i in range(3)]
    for bn in ("fang_left", "fang_right"):
        p[bn]["rotation"] = [p0[bn]["rotation"][i] * k_fang for i in range(3)]
    for bn in ("pedipalp_l1", "pedipalp_l2", "pedipalp_r1", "pedipalp_r2"):
        p[bn]["rotation"] = [p0[bn]["rotation"][i] + (p1[bn]["rotation"][i] - p0[bn]["rotation"][i]) * k_lower for i in range(3)]

    front_bones = [bn for k in ("l1", "r1", "l2", "r2") for bn in RIG["legs"][k]["names"]]
    blended = _lerp_pose_channels(p0, p1, k_lower, front_bones)
    for bn, ch in blended.items():
        p[bn]["rotation"] = ch["rotation"]

    # Pair III & IV step smoothly back from rim threat holds into sit holds (Pair IV lifts cleanly over rim onto wall!)
    step_sched = {
        "l3": (0.14, 0.54, 3.6), "r3": (0.18, 0.58, 3.6),
        "l4": (0.34, 0.88, 5.8), "r4": (0.38, 0.92, 5.8),
    }
    for key, (tl, td, lift) in step_sched.items():
        start_tgt = _threat_rim_target(key, 0.0)
        start_n = [0.0, 1.0, 0.0]
        end_tgt, end_n, _ = leg_target(SHAFT_UP, key, SHAFT_UP_LEN)
        if u < tl:
            tgt, n, a3 = start_tgt, start_n, 0.0
        elif u >= td:
            tgt, n, a3 = end_tgt, end_n, 0.0
        else:
            su = (u - tl) / max(1e-6, td - tl)
            if key[1] == "4":
                # Reverse hind arc: lift over rim, tuck slightly off wall as it descends into shaft!
                tgt, n, a3 = _burst_leg_point(key, (end_tgt, end_n), (start_tgt, start_n),
                                              1.0 - su, lift, is_hind=True)
            else:
                tgt, n, a3 = _burst_leg_point(key, (start_tgt, start_n), (end_tgt, end_n),
                                              su, lift, is_hind=False)
        sa._solve_leg_ik_climb(p, key, tgt, normal_w=tuple(n), a3_bias=a3)
    return p


def _mouth_threat_turn_pose(t, direction, L=THREAT_TURN_LEN):
    """Reared rim-shuffle turn (direction='left' -> root_yaw -30 deg; 'right' -> +30 deg) about the exact hole center!
    Alternating diagonal rim steps (Group A: l3+r4, Group B: r3+l4) keep 2 opposite legs planted at 0.00 px world slide
    at every moment while the spider keeps its fangs bared and rear centered over the pit."""
    u = _burst_clamp(t / L)
    # In GeckoLib (-z forward, +x spider left): turning left is NEGATIVE Y rotation!
    target_yaw = -THREAT_TURN_DEG if direction == "left" else THREAT_TURN_DEG
    sign = -1.0 if direction == "left" else 1.0
    root_yaw = target_yaw * ease(_burst_clamp((u - 0.06) / 0.84))
    # Forebody snaps slightly ahead into the turn, with a crisp weight-shift bob between the two diagonal steps
    lead = sign * 5.0 * (math.sin(math.pi * u) ** 1.4)
    bob = -0.35 * math.sin(2.0 * math.pi * u) ** 2

    # Diagonal shuffle schedule: Group A steps first (0.06..0.52), Group B steps second (0.44..0.90)
    sched = {"l3": (0.06, 0.52), "r4": (0.06, 0.52), "r3": (0.44, 0.90), "l4": (0.44, 0.90)}
    foot_yaws, foot_lifts = {}, {}
    for key, (tl, td) in sched.items():
        if u < tl:
            foot_yaws[key], foot_lifts[key] = 0.0, 0.0
        elif u >= td:
            foot_yaws[key], foot_lifts[key] = target_yaw, 0.0
        else:
            su = (u - tl) / max(1e-6, td - tl)
            foot_yaws[key] = target_yaw * ease(su)
            foot_lifts[key] = 3.2 * (math.sin(math.pi * su) ** 1.15)

    return _threat_display_pose(
        hold_u=0.0,
        root_yaw=root_yaw,
        body_yaw_lead=lead,
        bob_y=bob,
        foot_yaws=foot_yaws,
        foot_lifts=foot_lifts,
    )


def make_mouth_pop():
    return build_clip(THREAT_POP_LEN, _mouth_pop_pose, int(round(THREAT_POP_LEN * THREAT_KEYS)), loop="hold")


def make_mouth_threat_hold():
    return build_clip(THREAT_HOLD_LEN, lambda t: _threat_display_pose((t % THREAT_HOLD_LEN) / THREAT_HOLD_LEN),
                      int(round(THREAT_HOLD_LEN * KEYS)), loop=True)


def make_mouth_sink():
    return build_clip(THREAT_SINK_LEN, _mouth_sink_pose, int(round(THREAT_SINK_LEN * THREAT_KEYS)), loop="hold")


def make_mouth_threat_turn(direction):
    return build_clip(THREAT_TURN_LEN, lambda t: _mouth_threat_turn_pose(t, direction),
                      int(round(THREAT_TURN_LEN * THREAT_KEYS)), loop="hold")


# --- turning in the mouth and the tap on the silk (the hunt plan's A2, made 2026-12-04 after Neon's sets) ------------
# The user's list: "mouth_turn_left / _right: twists in the hole to face something moving; mouth_feel: taps the silk
# toward it". The sit faced only the burrow's way (legs I to III on the silk and the ground beside the hole, legs IV
# gripping the side walls 3 px down). The mouth is the same every quarter turn (its opening square, its corners stepped
# alike), so three sits turned 0, 30 and 60 degrees to the left, turned by quarters in the game, give all twelve
# headings 30 degrees apart (the grid of Neon's display turns). The turned sits are the approved sit turned about the
# hole's middle (feet on the ground where the turn puts them, legs IV on the nearest point of the walls they reach).
# Six twists join them, each a quick ripple (the user's pick: each side's legs one after another the way its feet
# travel, paired across the body) with the body turning about the hole's middle as its feet go; every twist ends on its
# sit's own holds, so they follow on exactly. A tap (mouth_feel) at each sit. GeckoLib turns to the left are negative.
# Every number is my pick (animals are fun first).
SIT_TURN = 30.0                         # one twist (degrees)
SIT_TURN_LEN = 0.35                     # a quick, jerky twist (s; 7 ticks, as Neon's display turns)
SIT_KEYS = 40                           # keys a second for the quick clips (a foot swings in 3 ticks)
SIT_RIPPLE = (0.02, 0.065, 0.13)        # the ripple: the first pair's lift, each next pair's after it, a swing (s)
# The ripple's slots turning left (turning right, its mirror image): the left side from the back, the right side from
# the front, both waves centred on the middle of the turn (2026-12-04), so the legs whose heading moves most as the body
# turns step nearest its middle: leg I (its foot far from the hole's middle and near its hip, so its heading moves 2.7
# degrees for each degree the body turns: stepping first, the right one landed before the body had turned and crossed in
# front of the head; stepping last, the left one drifted there while it stood; past straight ahead the leg solver spun
# its femur 120 degrees in 0.05 s), then leg III (stepping first, it landed tucked in, its knee folding 109 degrees in
# 0.05 s); legs IV, on the walls by the hole's middle, at the ends.
SIT_SLOTS = (("l4",), ("l3", "l2", "r1"), ("l1", "r2", "r3"), ("r4",))
SIT_SIGMA = SHAFT_UP.sigma(SHAFT_UP_LEN)                            # where the waist sits on the track


class SitTurn(Move):
    """The body in the sit, turned about the hole's middle from yaw0 to yaw1 over length (still when they are the
    same). The turn follows the feet (2026-12-04): the share turned is the legs' steps' mean progress (sched: each
    leg's lift and landing), so no planted foot is left far behind or stepped far ahead of the body."""

    def __init__(self, yaw0, yaw1, length, sched=None):
        super().__init__(UP, UP_TRACK, ((0.0, SIT_SIGMA), (length, SIT_SIGMA)))
        self.q0 = SHAFT_UP.q0
        self.yaw0, self.yaw1, self.length, self.sched = yaw0, yaw1, length, sched

    def yaw_at(self, t):
        if self.yaw0 == self.yaw1 or not self.sched:
            return self.yaw0
        share = sum(ease(max(0.0, min(1.0, (t - sw[0][0]) / (sw[0][1] - sw[0][0])))) for sw in self.sched.values())
        return self.yaw0 + (self.yaw1 - self.yaw0) * share / len(self.sched)


_WALLS = []


def wall_holds():
    """Every foothold on the mouth's four walls below the rim (UP's frame; a point and the wall's normal)."""
    if _WALLS:
        return _WALLS
    fr = UP.frame
    for a in range(-9, 10):
        for y in range(-16, -1):
            for sg in (1.0, -1.0):
                inside, wall = sg * (HALF - 0.6), sg * (HALF + 0.6)
                if not solid(a, y, inside) and all(solid(a + d, y + e, wall) for d in (-1.5, 1.5) for e in (-1.5, 1.5)):
                    _WALLS.append((to_frame(fr, (a, float(y), sg * SIDE_X)), turn_to_frame(fr, (0.0, 0.0, -sg))))
                if not solid(inside, y, a) and all(solid(wall, y + e, a + d) for d in (-1.5, 1.5) for e in (-1.5, 1.5)):
                    _WALLS.append((to_frame(fr, (sg * SIDE_X, float(y), a)), turn_to_frame(fr, (-sg, 0.0, 0.0))))
    return _WALLS


def sit_holds(yaw, s0):
    """The fanned sit's holds turned by yaw about the hole's middle (the user's approved sit, the same at every
    heading): a foot on the ground stays where the turn puts it, or the nearest point on the ground that a smaller or
    bigger spider still stands on (_stands at SIT_SIZES: a leg III turned toward the opening's corner was drawn over the
    hole at 0.75); a foot on a wall goes to the nearest point of the mouth's walls its leg reaches clear of the earth."""
    mv = SitTurn(yaw, yaw, 3.0)
    root = body_pose(mv, 0.0)[0]["root"]["position"]
    out = {}
    for k, h in s0.items():
        pt, n = turned_hold(h, yaw)
        if n[1] > 0.7:
            if not all(_stands(pt, root, ss) for ss in SIT_SIZES):
                pt = next(c for c in _ground_near(pt) if all(_stands(c, root, ss) for ss in SIT_SIZES)
                          and (lambda f: f[0] <= 0.1 and f[1] <= REACH_SLACK)(leg_fit(mv, k, 0.0, c, n, 0.0)))
            out[k] = (pt, n)
            continue
        for c in sorted(wall_holds(), key=lambda c: math.dist(c[0], pt))[:12]:
            d, miss = leg_fit(mv, k, 0.0, c[0], c[1], 0.0)
            if d <= 0.1 and miss <= REACH_SLACK + 0.1:     # as the approved sit's own legs IV (0.91 short, 0 in)
                out[k] = c
                break
        else:
            raise ValueError(f"no wall hold for {k} turned {yaw}")
    return out


def _stands(pt, root, ss):
    """Whether a foothold on the ground stays on it (1 px clear of the hole's edge) with the spider drawn at size ss
    about its root, as the game draws it (the root 8 px ahead of the hole's middle, so a small spider's feet are drawn
    toward that point)."""
    w = UP.frame.to_world([root[j] + ss * (pt[j] - root[j]) for j in range(3)])
    return all(solid(w[0] + dx, -0.4, w[2] + dz) for dx in (-1.0, 0.0, 1.0) for dz in (-1.0, 0.0, 1.0))


def _ground_near(pt, reach=4.0, step=0.5):
    """Points on the ground round a foothold (UP's frame), nearest first."""
    n = int(reach / step)
    pts = [[pt[0] + i * step, pt[1], pt[2] + j * step] for i in range(-n, n + 1) for j in range(-n, n + 1)]
    return sorted((q for q in pts if math.dist(q, pt) <= reach), key=lambda q: math.dist(q, pt))


def _turn_touch(L):
    """A twist's own touches: the sit's, the palps lifting off the rim as it turns and down again, the abdomen trailing
    the turn a little."""
    base = _sit_touch(1.0, 0.0, 3.0)

    def extra(p, t, palps):
        lifts = base(p, t, palps)
        u = max(0.0, min(1.0, t / L))
        up = math.sin(math.pi * u) ** 2
        for side in "lr":
            yaw, lift, bend = palps[side]
            palps[side] = [yaw, lift + 12.0 * up, bend + 4.0 * up]
        p["abdomen"]["rotation"][1] += 3.0 * math.sin(math.pi * u) * (1.0 if SIT_TRAIL[0] > 0 else -1.0)
        return lifts
    return extra


SIT_TRAIL = [1.0]                       # the abdomen's way while turning (set for each twist: against the turn)


def _sit_turn_move(yaw0, yaw1, starts, finals):
    """A twist as a ripple (the user's pick, 2026-12-04, after the alternating fours brought legs II and III within 3
    degrees of each other on every twist): turned about the hole's middle, each side's feet travel the same way round
    it, so each side steps one leg after another in the way its feet travel (a leg never steps toward a neighbour that
    has not moved yet), in SIT_SLOTS' pairs (each pair's lift SIT_RIPPLE[1] after the last)."""
    left = yaw1 < yaw0                  # turning left, the left feet go back and the right feet forward
    first, apart, swing = SIT_RIPPLE
    sched = {}
    for i, pair in enumerate(SIT_SLOTS):
        tl = first + i * apart
        for k in pair:
            k = k if left else {"l": "r", "r": "l"}[k[0]] + k[1]       # turning right: the mirror image
            sched[k] = [(tl, tl + swing)]
    mv = SitTurn(yaw0, yaw1, SIT_TURN_LEN, sched)
    legs = plan_steps(mv, None, starts, finals, 0.0, 0.0, 0.0, SIT_TURN_LEN, cands=[], sched=sched)
    mv.legs = {k: TwistLeg(leg, mv) for k, leg in legs.items()}
    return mv


class TwistLeg(FreeLeg):
    """A leg of a twist: its feet swing in the body's own frame as it turns (2026-12-04), from where its old hold lies
    to the body as it lifts to where its new one lies as it lands, so its heading goes straight from one to the other.
    Swung over the ground (FreeLeg), leg I's foot crossed in front of the head while the body had hardly turned, its
    heading 43 degrees past its lane, and the leg solver spun its femur 20 degrees in 1/200 s."""

    def __init__(self, leg, move):
        super().__init__(leg.holds, leg.swings)
        self.move = move

    def target(self, t):
        for i, (tl, td, lift) in enumerate(self.swings):
            if t < tl:
                return self.holds[i][0], self.holds[i][1], 0.0
            if t <= td:
                yl, yd, yt = (self.move.yaw_at(x) for x in (tl, td, t))
                a, b = turned_hold(self.holds[i], -yl), turned_hold(self.holds[i + 1], -yd)
                q, n, a3 = swing_point(a, b, (t - tl) / max(1e-6, td - tl), lift)
                q, n = turned_hold((q, n), yt)
                return q, n, a3
        return self.holds[-1][0], self.holds[-1][1], 0.0


def twist_fault(mv, every=0.025):
    """How badly a twist goes: each planted foot's shortfall past REACH_SLACK, and each pair of neighbouring legs'
    headings nearer than LANE_GAP / 2 (below 0 they cross), summed over its moments."""
    f, t = 0.0, 0.0
    while t <= mv.length + 1e-6:
        p = pose_on(mv, t)
        bw, m = sa._body_world(p)
        mt = transpose(m)
        feet = {k: leg_target(mv, k, t) for k in LEGS}
        for k in LEGS:
            if leg_planted(mv, k, t):
                f += 4.0 * max(0.0, math.dist(foot_tip(p, k), feet[k][0]) - REACH_SLACK)
        psi = {k: leg_geometry(bw, mt, k, feet[k][0], feet[k][1])[0] for k in LEGS}
        for side in "lr":
            for i in (1, 2, 3):
                f += max(0.0, LANE_GAP / 2.0 - (psi[f"{side}{i}"] - psi[f"{side}{i + 1}"]))
        t += every
    return f


def _still_sit(yaw, holds):
    mv = SitTurn(yaw, yaw, 3.0)
    mv.legs = {k: FreeLeg([holds[k]], []) for k in LEGS}
    return mv


# name: (start yaw, end yaw)
SIT_TURNS = {"mouth_turn_left": (0.0, -30.0), "mouth_turn_left_30": (-30.0, -60.0), "mouth_turn_left_60": (-60.0, -90.0),
             "mouth_turn_right": (0.0, 30.0), "mouth_turn_right_30": (-30.0, 0.0), "mouth_turn_right_60": (-60.0, -30.0)}
_SIT_MOVES = {}


def sit_moves():
    """The six twists and the three sits (cached): the sits the fanned sit turned 30 and 60 degrees (sit_holds), each
    twist stepping every foot once from its sit's holds to the next sit's (a quarter turn on past 60 degrees)."""
    if _SIT_MOVES:
        return _SIT_MOVES
    s0 = {k: tuple(leg_target(SHAFT_UP, k, SHAFT_UP_LEN)[:2]) for k in LEGS}
    sits = {0.0: s0, -30.0: sit_holds(-30.0, s0), -60.0: sit_holds(-60.0, s0)}

    def at(yaw):                       # a sit's holds at any heading in 30-degree steps (its class turned by quarters)
        q = math.floor(yaw / 90.0 + 1e-9) * 90.0
        cls = yaw - q
        cls = -((-cls) % 90.0)
        q = yaw - cls
        return {k: turned_hold(h, q) for k, h in sits[cls].items()} if q else sits[cls]
    m = _SIT_MOVES
    for name, (y0, y1) in SIT_TURNS.items():
        m[name] = _sit_turn_move(y0, y1, at(y0), at(y1))
    for yaw in (0.0, -30.0, -60.0):
        m[f"sit_{int(-yaw)}"] = _still_sit(yaw, sits[yaw])
    return m


def make_sit_turn(name):
    mv = sit_moves()[name]
    SIT_TRAIL[0] = 1.0 if mv.yaw1 < mv.yaw0 else -1.0
    touch = _turn_touch(SIT_TURN_LEN)
    return build_clip(SIT_TURN_LEN, lambda t: pose_on(mv, t, touch), int(round(SIT_TURN_LEN * SIT_KEYS)), loop="hold")


def make_turned_sit(cls):
    mv = sit_moves()[f"sit_{cls}"]
    return build_clip(3.0, lambda t: pose_on(mv, 0.0, _sit_touch(1.0, t, 3.0)), 60, loop=True)


FEEL_LEN = 0.8
# leg I's foot off its hold (model px: up, and ahead along the spider's way): up, out and two taps on the silk 5 px on,
# back onto its hold (s, value)
FEEL_UP = ((0.0, 0.0), (0.10, 4.5), (0.22, 2.2), (0.28, 0.0), (0.36, 3.0), (0.44, 0.9), (0.50, 0.0), (0.62, 3.6),
           (0.72, 0.0))
FEEL_AHEAD = ((0.0, 0.0), (0.10, -1.6), (0.22, -4.6), (0.28, -5.0), (0.36, -4.8), (0.44, -5.0), (0.50, -5.2),
              (0.62, -2.6), (0.72, 0.0))
FEEL_PALP_TAPS = {"l": 0.33, "r": 0.56}     # each palp dips onto the rim once while the leg taps


def _feel_touch():
    """The tap's touches: the sit's, leg I lifting and tapping the silk twice ahead, the body leaning a little toward
    it, the palps raised forward and each dipping onto the rim once."""
    base = _sit_touch(1.0, 0.0, 3.0)

    def extra(p, t, palps):
        lifts = base(p, t, palps)
        u = max(0.0, min(1.0, (t - 0.04) / 0.70))
        lean = math.sin(math.pi * u) ** 2
        p["body"]["rotation"][0] += 2.5 * lean
        for side, tap in FEEL_PALP_TAPS.items():
            yaw, lift, bend = palps[side]
            dip = pulse(t, tap - 0.05, 0.03, 0.02, 0.06)
            palps[side] = [yaw - 3.0 * lean, lift + 8.0 * lean - 14.0 * dip, bend]
        dy, dz = spline(t, FEEL_UP), spline(t, FEEL_AHEAD)
        if dy > 1e-4 or dz < -1e-4:
            lifts["l1"] = (dy, dz, 10.0 * min(1.0, dy / 3.0))
        return lifts
    return extra


def make_mouth_feel(cls):
    mv = sit_moves()[f"sit_{cls}"]
    touch = _feel_touch()
    return build_clip(FEEL_LEN, lambda t: pose_on(mv, t, touch), int(round(FEEL_LEN * SIT_KEYS)), loop="hold")


SIT_CLIPS = tuple(SIT_TURNS) + ("mouth_sit_30", "mouth_sit_60", "mouth_feel", "mouth_feel_30", "mouth_feel_60")


# --- the strike and the dive (the clips plan's step 2, made 2026-12-04) -----------------------------------------------
# The user's list: "mouth_lunge: half out over the rim, the front legs slam down and the fangs strike at about tick 4";
# "mouth_bolt: it drops rear first, fangs to the mouth to the last"; "mouth_peek: it comes back up slowly, the front
# legs over the rim first, a pause, then the head, then the sit". Real: a burrowing tarantula strikes from its mouth
# with its back legs anchored in the burrow (the body thrown forward, the front legs and palps coming down over what it
# strikes, the fangs stabbing down and back) and pulls straight back in; frightened, it drops down its tube in a blink
# and comes up again later slowly, feeling ahead with its front legs. My picks: every time and distance below.
class HoleMove(Move):
    """The body on UP's track in the mouth: its waist's way from the sit along the track (keys: time, px; out over the
    rim positive, down the shaft negative), its nose down (pitch keys, degrees) and its turn about the hole's middle
    (yaw keys, GeckoLib's degrees)."""

    def __init__(self, keys, yaws=((0.0, 0.0),), pitches=None):
        super().__init__(UP, UP_TRACK, tuple((t, SIT_SIGMA + d) for t, d in keys))
        self.q0 = SHAFT_UP.q0
        self.yaws, self.pitches = yaws, pitches
        self.sway = False                         # a strike or a dive: no walking sway (it ended off the sit by it)

    def yaw_at(self, t):
        return spline(t, self.yaws) if len(self.yaws) > 1 else self.yaws[0][1]

    def pitch_at(self, t):
        return spline(t, self.pitches) if self.pitches else 0.0


def sit_class(yaw):
    """A heading's sit (0, -30 or -60, the turned sits) and the quarter turn that takes it there."""
    cls = -((-yaw) % 90.0)
    return cls, yaw - cls


def sit_holds_at(yaw):
    """The sit's holds at any heading in 30-degree steps (its class's holds turned by its quarter)."""
    cls, q = sit_class(yaw)
    holds = {k: leg.holds[0] for k, leg in sit_moves()[f"sit_{int(-cls)}"].legs.items()}
    return {k: turned_hold(h, q) for k, h in holds.items()} if q else holds


def keyed(t, keys, k=1.0):
    return k * spline(t, keys)


# the lunge from the sit: out and back along the track, the nose down at the strike
LUNGE_LEN = 0.5                                   # 10 ticks
STRIKE_AT = 0.2                                   # the fangs strike (tick 4): the game bites what is in reach of it
LUNGE_OUT = ((0.0, 0.0), (0.05, -1.0), (0.165, 10.4), (0.2, 10.0), (0.27, 9.4), (0.44, 0.3), (LUNGE_LEN, 0.0))
LUNGE_NOSE = ((0.0, 0.0), (0.05, -5.0), (0.15, 4.0), (0.2, 12.0), (0.27, 10.0), (0.44, 0.5), (LUNGE_LEN, 0.0))
LUNGE_STEPS = {"1": ((0.03, 0.16), (0.28, 0.43)), "2": ((0.045, 0.17), (0.32, 0.46))}   # out (a slam) and back
LUNGE_PIN = {"1": (-1.5, -7.0), "2": (1.0, -3.5)}     # each strike hold off its rest place about the struck body (px
                                                      # out across, ahead): legs I pinning ahead, II braced wide
# the jaws and palps (degrees, added to the sit's): the jaws up and the fangs open as it comes, the stab down and back
# at the strike, pulled out and folded going back; the palps up as it comes, down over what it strikes
FANG_X = ((0.0, 0.0), (0.07, -12.0), (0.15, -72.0), (0.18, -64.0), (0.205, -20.0), (0.27, -16.0), (0.33, -32.0),
          (0.44, -4.0), (LUNGE_LEN, 0.0))
FANG_Z = ((0.0, 0.0), (0.15, -6.0), (0.205, 2.0), (0.33, -3.0), (LUNGE_LEN, 0.0))
JAW_X = ((0.0, 0.0), (0.07, -6.0), (0.15, -26.0), (0.18, -26.0), (0.205, 8.0), (0.27, 6.0), (0.34, -8.0), (0.46, 0.0),
         (LUNGE_LEN, 0.0))
JAW_Y = ((0.0, 0.0), (0.15, -10.0), (0.205, -3.0), (0.34, -6.0), (0.46, 0.0), (LUNGE_LEN, 0.0))
PALP_UP = ((0.0, 0.0), (0.05, 12.0), (0.15, 34.0), (0.2, 38.0), (0.27, 34.0), (0.44, 0.0), (LUNGE_LEN, 0.0))
PALP_OUT = ((0.0, 0.0), (0.15, 8.0), (0.27, 10.0), (0.44, 0.0), (LUNGE_LEN, 0.0))
PALP_CURL = ((0.0, 0.0), (0.15, 14.0), (0.205, 26.0), (0.27, 22.0), (0.44, 0.0), (LUNGE_LEN, 0.0))   # reaching straight
                                                       # out over it (curled, their tips went into the earth nose down)
TAIL_LAG = ((0.0, 0.0), (0.06, 3.0), (0.19, -5.0), (0.27, 2.0), (0.44, -1.0), (LUNGE_LEN, 0.0))


def slam_point(a, b, u, lift):
    """swing_point's way from hold a to hold b, but coming down at speed (its progress 1.5u^2 - 0.5u^3: off gently,
    down hard), as a front leg slammed onto what it strikes."""
    (A, nA), (B, nB) = a, b
    P1 = [A[i] + nA[i] * lift for i in range(3)]
    P2 = [B[i] + nB[i] * lift for i in range(3)]
    e = 1.5 * u * u - 0.5 * u ** 3
    w = ((1 - e) ** 3, 3 * (1 - e) ** 2 * e, 3 * (1 - e) * e * e, e ** 3)
    p = [w[0] * A[i] + w[1] * P1[i] + w[2] * P2[i] + w[3] * B[i] for i in range(3)]
    n = [nA[i] + (nB[i] - nA[i]) * e for i in range(3)]
    ln = math.sqrt(sum(c * c for c in n)) or 1.0
    return p, [c / ln for c in n], 10.0 * math.sin(math.pi * u)


class SlamLeg(FreeLeg):
    """A front leg of the lunge: its first swing a slam (slam_point), the rest as FreeLeg's."""

    def target(self, t):
        tl, td, lift = self.swings[0]
        if tl <= t <= td:
            return slam_point(self.holds[0], self.holds[1], (t - tl) / max(1e-6, td - tl), lift)
        return super().target(t)


def lunge_holds(mv, sit, t=STRIKE_AT):
    """Where legs I and II come down at the strike: each leg's rest place about the struck body (LUNGE_PIN off it),
    turned with the spider, or the nearest ground round it that a smaller or bigger spider stands on and its leg
    reaches clear of the earth."""
    yaw = mv.yaw_at(t)
    (qy, qz), _, _, _ = body_on(mv.track, mv.sigma(t))
    root = body_pose(mv, t)[0]["root"]["position"]
    out = {}
    for k in ("l1", "r1", "l2", "r2"):
        f0 = RIG["legs"][k]["foot0"]
        sgn = 1.0 if f0[0] > 0 else -1.0
        across, ahead = LUNGE_PIN[k[1]]
        pt = about_hole([f0[0] + sgn * across, H, qz - PEDICEL[2] + f0[2] + ahead], yaw)
        n = [0.0, 1.0, 0.0]
        out[k] = next(((c, n) for c in _ground_near(pt, 6.0) if all(_stands(c, root, ss) for ss in SIT_SIZES)
                       and (lambda f: f[0] <= 0.1 and f[1] <= REACH_SLACK)(leg_fit(mv, k, t, c, n, 0.0))), None)
        if out[k] is None:
            raise ValueError(f"no strike hold for {k} at {yaw}")
    return out


def _lunge_move(yaw):
    mv = HoleMove(LUNGE_OUT, ((0.0, yaw),), LUNGE_NOSE)
    sit = sit_holds_at(yaw)
    pins = lunge_holds(mv, sit)
    legs = {}
    for k in LEGS:
        if k[1] in LUNGE_STEPS:
            (a, b), (c, d) = LUNGE_STEPS[k[1]]
            legs[k] = SlamLeg([sit[k], pins[k], sit[k]], [(a, b, 6.0), (c, d, 3.0)])
        else:
            legs[k] = BracedLeg(sit[k])     # the back legs anchored in the mouth through the strike
    mv.legs = legs
    return mv


class BracedLeg(HeldLeg):
    """A back leg braced on its hold through the strike, its foot eased a little off the wall as the body is thrown
    forward (else its last joint pressed into the earth there)."""

    def __init__(self, hold):
        super().__init__((hold[0], hold[1], 0.0))

    def target(self, t):
        pt, n, a3 = self.tgt
        off = LUNGE_EASE * pulse(t, 0.05, 0.06, 0.1, 0.08)
        return [pt[i] + n[i] * off for i in range(3)], n, a3


LUNGE_EASE = 0.5                     # px


def _lunge_touch():
    """The lunge's own touches on the sit's: the jaws and fangs, the palps, the abdomen trailing the body."""
    base = _sit_touch(1.0, 0.0, 3.0)

    def extra(p, t, palps):
        lifts = base(p, t, palps)
        for side, sg in (("l", 1.0), ("r", -1.0)):
            yaw, lift, bend = palps[side]
            palps[side] = [yaw + keyed(t, PALP_OUT), lift + keyed(t, PALP_UP), bend + keyed(t, PALP_CURL)]
            jaw = p[f"chelicera_{'left' if sg > 0 else 'right'}"]["rotation"]
            jaw[0] += keyed(t, JAW_X)
            jaw[1] += keyed(t, JAW_Y, sg)
            p[f"fang_{'left' if sg > 0 else 'right'}"]["rotation"] = [keyed(t, FANG_X), 0.0, keyed(t, FANG_Z, sg)]
        p["abdomen"]["rotation"][0] += keyed(t, TAIL_LAG)
        return lifts
    return extra


LUNGES = {"mouth_lunge": 0.0, "mouth_lunge_30": -30.0, "mouth_lunge_60": -60.0}
_LUNGE_MOVES = {}


def lunge_move(name):
    if name not in _LUNGE_MOVES:
        _LUNGE_MOVES[name] = _lunge_move(LUNGES[name])
    return _LUNGE_MOVES[name]


QUICK_KEYS = 80                      # keys a second for the strikes and dives (at 40 a leg's last joint dipped 3 px into
                                     # the wall between two keys of the thrust)


def make_mouth_lunge(name):
    mv = lunge_move(name)
    touch = _lunge_touch()
    return build_clip(LUNGE_LEN, lambda t: pose_on(mv, t, touch), int(round(LUNGE_LEN * QUICK_KEYS)), loop="hold")


# the lunge from the display (Neon's warning): the reared body drops forward over the rim onto what it strikes and
# rears up again, legs III and IV on their rim holds, legs I and II slammed down from high
TLUNGE_LEN = 0.55                                 # 11 ticks
TLUNGE_DROP = ((0.0, 0.0), (0.04, -0.1), (0.16, 1.01), (0.2, 1.0), (0.28, 0.97), (0.46, 0.02), (TLUNGE_LEN, 0.0))
TLUNGE_BODY = ((0.0, 0.0, -11.0), 8.0, -72.0)     # the body's place (px) and nose (degrees) at the strike, the abdomen
                                                  # hanging on into the hole (scanned: the fangs 2.5 px over the silk
                                                  # 17.5 px ahead of the hole's middle, legs III and IV 0.4 px off)
TLUNGE_LEGS = ((0.0, 0.0), (0.03, 0.0), (0.16, 1.0), (0.3, 1.0), (0.47, 0.0), (TLUNGE_LEN, 0.0))
TFANG_X = ((0.0, 0.0), (0.12, -18.0), (0.17, -18.0), (0.205, 36.0), (0.28, 40.0), (0.36, 16.0), (0.48, 0.0),
           (TLUNGE_LEN, 0.0))
TJAW_X = ((0.0, 0.0), (0.17, -4.0), (0.205, 30.0), (0.28, 28.0), (0.4, 4.0), (0.48, 0.0), (TLUNGE_LEN, 0.0))
TPALP = ((0.0, 0.0), (0.16, 1.0), (0.3, 1.0), (0.47, 0.0), (TLUNGE_LEN, 0.0))   # from the display's to over it
TPALP_AT = (10.0, 30.0, 0.0)                     # the palps at the strike (yaw, lift, bend)


def pose_fit(p, key, target, normal):
    """lunge_holds' leg_fit for a pose not on a move: how deep the leg goes in and how far its foot falls short."""
    q = json.loads(json.dumps(p))
    sa._solve_leg_ik_climb(q, key, target, normal_w=tuple(normal), a3_bias=0.0)
    xf = MODEL.transforms(lab_pose(q))
    worst = 0.0
    for i, (bone, corners, _) in enumerate(MODEL.cubes):
        if bone not in RIG["legs"][key]["names"]:
            continue
        allow = HAIR_DEPTH if PARTS[i] == "hair_leg" else 0.35
        for pt in sample_points([lab.place(MODEL._steps(bone, xf), c) for c in corners]):
            worst = max(worst, depth_in(UP.frame.to_world(pt)) - allow)
    return max(0.0, worst), math.dist(foot_tip(q, key, xf), target)


def _threat_lunge_body(t):
    """The display's pose with its body dropped forward by the lunge's share at t (legs III and IV on their rim
    holds, legs I and II still as the display holds them)."""
    p = _threat_display_pose(0.0)
    k = spline(t, TLUNGE_DROP)
    (by, bz), pitch, bend = (TLUNGE_BODY[0][1:]), TLUNGE_BODY[1], TLUNGE_BODY[2]
    b0, r0, a0 = p["body"]["position"], p["body"]["rotation"], p["abdomen"]["rotation"]
    p["body"]["position"] = [0.0, b0[1] + (by - b0[1]) * k, b0[2] + (bz - b0[2]) * k]
    p["body"]["rotation"] = [r0[0] + (pitch - r0[0]) * k, r0[1], r0[2]]
    p["abdomen"]["rotation"] = [a0[0] + (bend - a0[0]) * k, a0[1], a0[2]]
    for key in ("l3", "r3", "l4", "r4"):
        sa._solve_leg_ik_climb(p, key, _threat_rim_target(key, 0.0), normal_w=(0.0, 1.0, 0.0))
    return p


_TPINS = []


def threat_lunge_holds():
    """Where legs I and II come down at the display's strike (as lunge_holds: each rest place about the struck body,
    LUNGE_PIN off it, or the nearest ground round it every size stands on and the leg reaches)."""
    if _TPINS:
        return _TPINS[0]
    p = _threat_lunge_body(STRIKE_AT)
    waist = MODEL.world("body", tuple(PEDICEL), lab_pose(p))
    root = p["root"]["position"]
    out = {}
    for k in ("l1", "r1", "l2", "r2"):
        f0 = RIG["legs"][k]["foot0"]
        sgn = 1.0 if f0[0] > 0 else -1.0
        across, ahead = LUNGE_PIN[k[1]]
        pt = [f0[0] + sgn * across, H, waist[2] - PEDICEL[2] + f0[2] + ahead]
        n = [0.0, 1.0, 0.0]
        out[k] = next(((c, n) for c in _ground_near(pt, 6.0) if all(_stands(c, root, ss) for ss in SIT_SIZES)
                       and (lambda f: f[0] <= 0.1 and f[1] <= REACH_SLACK)(pose_fit(p, k, c, n))), None)
        if out[k] is None:
            raise ValueError(f"no strike hold for {k} from the display")
    _TPINS.append(out)
    return out


def _threat_lunge_pose(t):
    p = _threat_lunge_body(t)
    wl = spline(t, TLUNGE_LEGS)
    pins = threat_lunge_holds()
    for k in ("l1", "r1", "l2", "r2"):
        names = RIG["legs"][k]["names"]
        before = {bn: p[bn]["rotation"][:] for bn in names}
        up = 8.0 * (1.0 - wl) if t > STRIKE_AT else 0.0     # going back up: lifted off what it struck first
        pt, n = pins[k]
        sa._solve_leg_ik_climb(p, k, [pt[i] + n[i] * up for i in range(3)], normal_w=tuple(n), a3_bias=0.0)
        for bn in names:                         # from the display's raised leg to the strike's planted one
            p[bn]["rotation"] = [before[bn][i] + (p[bn]["rotation"][i] - before[bn][i]) * wl for i in range(3)]
    for side, sg in (("left", 1.0), ("right", -1.0)):
        p[f"fang_{side}"]["rotation"][0] += keyed(t, TFANG_X)
        p[f"chelicera_{side}"]["rotation"][0] += keyed(t, TJAW_X)
    k = spline(t, TPALP)
    for side, sg in (("l", 1.0), ("r", -1.0)):
        y0, l0, b0 = -15.0, 48.0, -24.0          # the display's (its hold's first frame)
        y1, l1, b1 = TPALP_AT
        if k > 1e-6:
            clear_palp(p, UP, side, y0 + (y1 - y0) * k, l0 + (l1 - l0) * k, b0 + (b1 - b0) * k)
    return p


def make_mouth_threat_lunge():
    return build_clip(TLUNGE_LEN, _threat_lunge_pose, int(round(TLUNGE_LEN * QUICK_KEYS)), loop="hold")


# the dive (bolt): rear first down the shaft in a blink, from the sit or from the display, to hide a block down; the
# mouth repeats every quarter turn but the shaft's lower block opens on its chamber side, so it hides facing the
# burrow's way or the opposite way (its feet on the walls the lower block has there) and turns to the nearer of the
# two as it drops, at most 90 degrees, while still in the mouth's block (all four walls alike there)
BOLT_LEN = 0.35                                   # 7 ticks
BOLT_DEEP = 70.0                                  # the waist's way down from the sit (px): its head a block below the
                                                  # rim, its abdomen 6 px off the shaft's floor (my pick)
BOLT_DOWN = ((0.0, 0.0), (0.035, 0.8), (0.08, -3.0), (0.17, -32.0), (0.25, -63.0), (0.3, -70.8), (BOLT_LEN, -BOLT_DEEP))
BOLT_TWIST = (0.04, 0.15)                         # the turn, done before its abdomen reaches the lower block
BOLT_STEPS = {"4": (0.03, 0.31), "3": (0.04, 0.32), "2": (0.05, 0.33), "1": (0.06, 0.34)}   # the feet let go back to
                                                  # front and come down on the walls with it, the front legs last
BOLT_IN = 3.0                                     # how far a sliding foot comes off the wall (px)


def hide_yaw(yaw):
    """Where a dive from a heading ends: the burrow's way (0) or the opposite (-180), the nearer."""
    return 0.0 if -yaw <= 90.0 else -180.0


_HIDE = []


def hide_plan():
    """The hiding place's holds (each leg's LegPlan at the waist BOLT_DEEP down the track, facing the burrow's way)."""
    if not _HIDE:
        mv = HoleMove(((0.0, -BOLT_DEEP), (1.0, -BOLT_DEEP)))
        _HIDE.append(plan_legs(mv, 0.0, 1.0))
    return _HIDE[0]


def hide_holds(yaw=0.0):
    out = {}
    for k, plan in hide_plan().items():
        pt, n, _ = stance_target(UP, *plan.holds[0])
        out[k] = turned_hold((pt, n), yaw) if yaw else (pt, n)
    return out


class DropLeg:
    """A foot dropped down the shaft with the body: from its hold (on the silk, the ground or a wall) in over the
    opening first, then riding down with the waist (its end hold carried at the body's height still to go) onto its
    end hold, off the walls by BOLT_IN through the way."""

    def __init__(self, move, a, b, tl, td, lift=6.0):
        self.move, self.a, self.b, self.tl, self.td, self.lift = move, a, b, tl, td, lift
        self.end_y = self.waist_y(td)

    def waist_y(self, t):
        return body_on(self.move.track, self.move.sigma(t))[0][0]

    def target(self, t):
        if t <= self.tl:
            return self.a[0], self.a[1], 0.0
        if t >= self.td:
            return self.b[0], self.b[1], 0.0
        u = (t - self.tl) / (self.td - self.tl)
        (A, nA), (B, nB) = self.a, self.b
        eh = ease(min(1.0, u / 0.4))
        ev = ease(max(0.0, (u - 0.1) / 0.9))
        ride = B[1] + self.waist_y(t) - self.end_y
        x, z = A[0] + (B[0] - A[0]) * eh, A[2] + (B[2] - A[2]) * eh
        y = A[1] + (ride - A[1]) * ev
        if nA[1] > 0.7:                          # off the ground first
            y += self.lift * math.sin(math.pi * min(1.0, u / 0.4))
        dx, dz = -x, AXIS_Z - z
        ln = math.hypot(dx, dz) or 1.0
        pull = BOLT_IN * math.sin(math.pi * u)
        x, z = x + dx / ln * pull, z + dz / ln * pull
        n = [nA[i] + (nB[i] - nA[i]) * eh for i in range(3)]
        ln = math.sqrt(sum(c * c for c in n)) or 1.0
        return [x, y, z], [c / ln for c in n], 10.0 * math.sin(math.pi * u)

    def planted(self, t):
        return not self.tl < t < self.td


def _bolt_move(yaw, starts, steps=BOLT_STEPS):
    end = hide_yaw(yaw)
    t0, t1 = BOLT_TWIST
    yaws = ((0.0, yaw),) if end == yaw else ((0.0, yaw), (t0, yaw), (t1, end))
    mv = HoleMove(BOLT_DOWN, yaws)
    if end != yaw:                                # twisting: legs I and II let go as the turn starts, so the body
        steps = dict(steps, **{k: (min(tl, t0), td) for k, (tl, td) in steps.items() if k in "12"})   # never turns
    ends = hide_holds(end)                                                                             # under a foot
    mv.legs = {k: DropLeg(mv, starts[k], ends[k], *steps[k[1]]) for k in LEGS}
    return mv


def _hide_touch(k_sit=None):
    """The dive's touches: the sit's fading as it lets go, the palps drawn up against its head as it drops and raised
    toward the mouth at the bottom."""
    def extra(p, t, palps):
        k = max(0.0, 1.0 - t / 0.08) if k_sit is None else k_sit
        lifts = _sit_touch(k)(p, t, palps) if k > 0 else {}
        up = 22.0 * pulse(t, 0.03, 0.08, 0.14, 0.1) + 10.0 * ease(min(1.0, max(0.0, (t - 0.22) / 0.13)))
        for side in "lr":
            yaw, lift, bend = palps[side]
            palps[side] = [yaw, lift + up, bend - 0.3 * up]
        return lifts
    return extra


BOLTS = {f"mouth_bolt{'' if a == 0 else '_' + str(a)}": -float(a) for a in range(0, 180, 30)}


def bolt_move(name):
    if name not in _LUNGE_MOVES:
        _LUNGE_MOVES[name] = _bolt_move(BOLTS[name], sit_holds_at(BOLTS[name]))
    return _LUNGE_MOVES[name]


def make_mouth_bolt(name):
    mv = bolt_move(name)
    touch = _hide_touch()
    return build_clip(BOLT_LEN, lambda t: pose_on(mv, t, touch), int(round(BOLT_LEN * QUICK_KEYS)), loop="hold")


# the peek: back up from where it hid, slowly, facing the burrow's way: it stops with its head under the rim and its
# front legs reached up over the lip onto the silk, waits feeling there, then comes the rest of the way up and steps
# each leg into the sit
PEEK_D = 20.0                    # the waist's way under the sit at the pause (px): its jaws 8 px under the rim,
                                 # as high under it as legs I reach the lip from (measured)
PEEK_UP, PEEK_RISE = 9.0, 8.0    # its pace up to the pause and on into the sit (px a second; the walk's 14)
PEEK_WAIT = 1.9                  # the pause (s): legs I reach up onto the lip one then the other, tap, and it waits
PEEK_REACH = {"l1": (0.15, 0.5), "r1": (0.55, 0.9)}     # legs I's reach up onto the lip in the pause (s from its start)
PEEK_TAPS = {"l1": 1.05, "r1": 1.4}                     # and each one's tap on the silk there
PEEK_HIGH = 8.0                  # how far under the sit the waist is when legs I step out from the lip (px)
PEEK_OUT = 0.0                   # legs I's feet at the pause: on the lip's edge (past it the leg bends into the rim)


def _peek_move():
    up = BOLT_DEEP - PEEK_D
    k1 = timed(SIT_SIGMA - BOLT_DEEP, ((3.0, 4.0), (up - 6.0, PEEK_UP), (3.0, 4.0)))
    t_stop = k1[-1][0]
    t_go = t_stop + PEEK_WAIT
    k2 = timed(SIT_SIGMA - PEEK_D, ((3.0, 4.0), (PEEK_D - 6.0, PEEK_RISE), (3.0, 3.0)))
    keys = k1 + ((t_go, k1[-1][1]),) + tuple((t_go + t, sg) for t, sg in k2[1:])
    mv = Move(UP, UP_TRACK, keys)
    mv.q0 = SHAFT_UP.q0
    t_top = keys[-1][0]
    lip = next(cs for k, cs in enumerate(UP.corner_s) if not UP.inside[k])
    hide = hide_plan()
    a = plan_legs(mv, 0.0, t_stop, starts={k: hide[k].holds[0] for k in LEGS})
    mid = {k: a[k].holds[-1] for k in LEGS}
    reach = {}
    for k, (u0, u1) in PEEK_REACH.items():      # legs I up over the rim first, onto the lip's edge
        mid[k] = (lip + PEEK_OUT, lateral(k, 99.0, SIT_SPREAD[k]))
        reach[k] = [(t_stop + u0, t_stop + u1, 4.2, 0.0)]
    feet = _sit_feet(mv)
    b = plan_legs(mv, t_go, t_top, starts=mid, fixed_end=feet)
    for k, lag in (("l1", 0.0), ("r1", 0.15)):  # legs I stay on the lip's edge till the head is up (a hold past it
        tl = next(t for t in (t_go + 0.02 * i for i in range(400))    # bends the leg over the rim's corner) and
                  if mv.sigma(t) >= SIT_SIGMA - PEEK_HIGH) + lag      # step out onto their sit places
        b[k] = LegPlan([mid[k], feet[k]], [(tl, tl + 0.35, 4.2, 0.0)])
    climb = {k: LegPlan(a[k].holds + ([mid[k]] if k in reach else []) + b[k].holds[1:],
                        list(a[k].swings) + reach.get(k, []) + list(b[k].swings)) for k in LEGS}
    starts = {}
    for k in LEGS:
        tgt, n, _ = stance_target(UP, *climb[k].holds[-1])
        starts[k] = (tgt, n)
    t0 = t_top + 0.1
    L = t0 + (len(SETTLE_ORDER["l"]) - 1) * SETTLE_SLOT + 0.5 * SETTLE_SLOT + SETTLE_SWING + SETTLE_HOLD
    free = plan_steps(mv, SETTLE_ORDER, starts, sit_holds_at(0.0), t0, SETTLE_SLOT, SETTLE_SWING, L)
    mv.legs = {k: ThenLeg(climb[k], free[k], UP, k) for k in LEGS}
    mv.times = (t_stop, t_go, t_top)
    return mv, L


_PEEK = []


def peek_move():
    if not _PEEK:
        _PEEK.append(_peek_move())
    return _PEEK[0]


def _peek_touch(mv, L):
    """The peek's touches: the palps raised and reaching ahead as it nears the rim and through the wait, a front leg
    tapping the silk in the wait (one then the other), the sit's own fading in at the end."""
    t_stop, t_go, t_top = mv.times

    def extra(p, t, palps):
        k = min(1.0, max(0.0, (t - (L - 0.6)) / 0.6))
        lifts = _sit_touch(k)(p, t, palps) if k > 0 else {}
        up = 18.0 * pulse(t, t_stop - 1.0, 0.8, t_go - t_stop + 0.6, 1.2)
        held = 10.0 * (1.0 - ease(min(1.0, t)))      # the dive's end: its palps raised toward the mouth (_hide_touch)
        for side in "lr":
            yaw, lift, bend = palps[side]
            palps[side] = [yaw, lift + up + held, bend - 0.2 * up - 0.3 * held]
        for key, at in PEEK_TAPS.items():
            tap = pulse(t, t_stop + at, 0.12, 0.06, 0.14)
            if tap > 0:
                lifts[key] = (2.6 * tap, -0.8 * tap, 8.0 * tap)
        return lifts
    return extra


def make_mouth_peek():
    mv, L = peek_move()
    touch = _peek_touch(mv, L)
    return build_clip(L, lambda t: pose_on(mv, t, touch), int(round(L * KEYS)), loop="hold")


# the dive from the display: its body from the reared warning onto the dive's way down in its first 0.12 s, its feet
# from where the display has them (legs III and IV on the rim, I and II raised) down onto the walls, its fangs folding
THREAT_BOLT_BLEND = 0.12


def _threat_bolt_move():
    disp = _threat_display_pose(0.0)
    xf = MODEL.transforms(lab_pose(disp))
    starts = {}
    for k in LEGS:
        pt = foot_tip(disp, k, xf)
        starts[k] = (pt, [0.0, 1.0, 0.0])
    mv = _bolt_move(0.0, starts, dict(BOLT_STEPS, **{"1": (0.0, 0.34), "2": (0.0, 0.33)}))   # legs I and II, up
    keep = ("root", "body", "abdomen")                                                       # in the air, at once
    zero = [0.0, 0.0, 0.0]
    d = {bn: (list(disp[bn].get("position", zero)), list(disp[bn].get("rotation", zero))) for bn in keep}

    def body_from(p, t):
        w = ease(min(1.0, t / THREAT_BOLT_BLEND))
        for bn in keep:
            (dp, dr), q = d[bn], p[bn]
            qp, qr = q.get("position", zero), q.get("rotation", zero)
            q["position"] = [dp[i] + (qp[i] - dp[i]) * w for i in range(3)]
            q["rotation"] = [dr[i] + (qr[i] - dr[i]) * w for i in range(3)]
    mv.body_from = body_from
    mv.disp = disp
    return mv


def _threat_bolt_touch(disp):
    """The display's jaws, fangs and palps let go of in the dive's first moments, then the dive's own."""
    hide = _hide_touch(0.0)
    fangs = {bn: disp[bn]["rotation"][:] for bn in ("fang_left", "fang_right", "chelicera_left", "chelicera_right")}

    def extra(p, t, palps):
        lifts = hide(p, t, palps)
        k = 1.0 - ease(min(1.0, t / 0.1))
        for bn, r in fangs.items():
            q = p[bn]["rotation"]
            p[bn]["rotation"] = [q[i] + (r[i] - q[i]) * k for i in range(3)]
        kp = 1.0 - ease(min(1.0, t / THREAT_BOLT_BLEND))
        for side in "lr":
            yaw, lift, bend = palps[side]
            palps[side] = [yaw + (-15.0 - yaw) * kp, lift + (48.0 - lift) * kp, bend + (-24.0 - bend) * kp]
        return lifts
    return extra


def make_mouth_threat_bolt():
    mv = threat_bolt_move()
    touch = _threat_bolt_touch(mv.disp)
    disp = mv.disp

    def at(t):
        p = pose_on(mv, t, touch)
        k = 1.0 - ease(min(1.0, t / THREAT_BOLT_BLEND))   # from the warning's own joints (its legs set by hand, not
        if k > 0.0:                                       # solved: the same feet, other angles)
            for bn, ch in disp.items():
                for c in ("rotation", "position"):
                    if c in ch and c in p.get(bn, {}):
                        p[bn][c] = [p[bn][c][i] + (ch[c][i] - p[bn][c][i]) * k for i in range(3)]
        return p
    return build_clip(BOLT_LEN, at, int(round(BOLT_LEN * QUICK_KEYS)), loop="hold")


def threat_bolt_move():
    if "mouth_threat_bolt" not in _LUNGE_MOVES:
        _LUNGE_MOVES["mouth_threat_bolt"] = _threat_bolt_move()
    return _LUNGE_MOVES["mouth_threat_bolt"]


STRIKE_CLIPS = tuple(LUNGES) + ("mouth_threat_lunge",) + tuple(BOLTS) + ("mouth_threat_bolt", "mouth_peek")


def strike_at(name):
    """Where a lunge's fangs strike (their tips' middle at STRIKE_AT, the game's bite), in the burrow frame (model px)."""
    if name == "mouth_threat_lunge":
        return fang_tips(_threat_lunge_pose(STRIKE_AT))
    return fang_tips(pose_on(lunge_move(name), STRIKE_AT, _lunge_touch()))


def fang_tips(p, fr=None):
    """The two fang tips' middle (each fang's cube corner farthest from its pivot), in the burrow frame (model px: x
    across, y up, z back, at size 1), for a pose in fr (UP's frame)."""
    fr = fr or UP.frame
    tips = []
    for bone, corners, _ in MODEL.posed(lab_pose(p)):
        if bone in ("fang_left", "fang_right"):
            piv = MODEL.world(bone, tuple(MODEL.by[bone].get("pivot", (0.0, 0.0, 0.0))), lab_pose(p))
            tips.append(max(corners, key=lambda c: math.dist(c, piv)))
    m = [sum(c[j] for c in tips) / len(tips) for j in range(3)]
    w = fr.to_world(m)
    return (-w[2], w[1], w[0])


def bolus_at(t):
    """Where push_out holds the bolus at t (the fang tips' middle, as the game draws it), in the burrow frame (model px:
    x across, y up, z back, at size 1)."""
    hold = json.loads(HOLDS_FILE.read_text(encoding="utf-8"))
    w = UP.frame.to_world(MODEL.world(hold["bone"], tuple(hold["prey"]["armored_ground_cricket"]["tips"]), lab_pose(push_pose(t))))
    return (-w[2], w[1], w[0])

def make_shaft_back_down(up, speed=1.25):
    """shaft_up played backwards (rear first down the wall, backing into the chamber), a quarter quicker."""
    L = SHAFT_UP_LEN / speed
    out = {"animation_length": round(L, 4), "loop": "hold_on_last_frame", "bones": {}}
    for bone, chans in up["bones"].items():
        for ch, frames in chans.items():
            out["bones"].setdefault(bone, {})[ch] = {
                f"{(SHAFT_UP_LEN - float(k)) / speed:.4f}".rstrip("0").rstrip(".") or "0": v for k, v in frames.items()}
    return out


# --- the turn on the spot --------------------------------------------------------------------------------------------
TURN_LEN = 2.6
TURN_STEPS = 4


def _turn_yaw(t):
    return 180.0 * ease(max(0.0, min(1.0, (t - 0.15) / (TURN_LEN - 0.4))))


def _turn_plan():
    """Each leg's foot angles round the root: four steps in the walk's alternating fours."""
    plans = {}
    for key in LEGS:
        off = 0.08 + 0.8 * sa.TETRA_PHASE[key]
        angles, swings = [0.0], []
        for i in range(TURN_STEPS):
            u0 = (i + off) / TURN_STEPS
            tl = 0.15 + u0 * (TURN_LEN - 0.4)
            td = min(tl + 0.3, TURN_LEN - 0.05)
            nxt = 180.0 if i == TURN_STEPS - 1 else _turn_yaw(min(TURN_LEN, td + 0.32))
            angles.append(nxt)
            swings.append((tl, td, 2.4, 0.0))
        plans[key] = LegPlan([(a, 0.0) for a in angles], swings)
    return plans


TURN_LEGS = _turn_plan()


def make_turn_round():
    def at(t):
        yaw = _turn_yaw(t)
        p = sa._empty_pose()
        p["root"]["rotation"] = [0.0, yaw, 0.0]
        w = math.sin(2.0 * math.pi * 1.6 * t)
        going = math.sin(math.pi * max(0.0, min(1.0, (t - 0.15) / (TURN_LEN - 0.4))))
        p["body"]["rotation"] = [0.0, 1.5 * w * going, 1.2 * w * going]
        p["abdomen"]["rotation"] = [0.0, -4.0 * going, -1.0 * w * going]
        sa._set_palp_fk(p, "l", 3.0 + 4.0 * w * going, 14.0 + 5.0 * w * going, -8.0)
        sa._set_palp_fk(p, "r", 3.0 - 4.0 * w * going, 14.0 - 5.0 * w * going, -8.0)
        p["chelicera_left"]["rotation"] = [-2.0, 0.0, 0.0]
        p["chelicera_right"]["rotation"] = [-2.0, 0.0, 0.0]
        for key in LEGS:
            ang, _, u, a, b, _ = TURN_LEGS[key].at(t)
            f0 = RIG["legs"][key]["foot0"]
            m = euler([0.0, ang, 0.0])
            foot = mat_vec(m, [f0[0], 0.0, f0[2]])
            a3 = 0.0
            if u is not None:
                foot[1] += 2.4 * math.sin(math.pi * u)
                a3 = 8.0 * math.sin(math.pi * u)
            sa._solve_leg_ik(p, key, foot, a3_bias=a3)
        return p
    return build_clip(TURN_LEN, at, int(round(TURN_LEN * KEYS)), loop="hold")


# --- the palps on the rim --------------------------------------------------------------------------------------------
def palp_tip(p, side):
    """The palp's tip (the far end of its second part, underneath) in the move's frame."""
    b = RIG["by"][f"pedipalp_{side}2"]
    xs = [c["origin"][0] + (c["size"][0] if side == "l" else 0.0) for c in b["cubes"]]
    x = max(xs) if side == "l" else min(xs)
    c = b["cubes"][0]
    return MODEL.world(f"pedipalp_{side}2", (x, c["origin"][1], c["origin"][2] + c["size"][2] / 2.0), lab_pose(p))


def _fit_palps():
    """The palps' lift in the sit that lays their tips on the rim's top (a hair over it), found by trying."""
    global PALP_LIFT
    best = None
    for lift in [x * 1.0 for x in range(-40, 41)]:
        PALP_LIFT = lift
        p = pose_on(SHAFT_UP, SHAFT_UP_LEN, _sit_touch(1.0))
        tip = palp_tip(p, "l")
        world = UP.frame.to_world(tip)
        over = world[0] < -HALF - 0.5          # out over the ground, not over the hole
        score = abs(world[1] - 0.3) + (0 if over else 50)
        if best is None or score < best[0]:
            best = (score, lift)
    PALP_LIFT = best[1]
    return best


# --- the clips -------------------------------------------------------------------------------------------------------
FRAMES = {"shaft_up": UP.frame, "mouth_sit": UP.frame, "mouth_climb_out": UP.frame, "shaft_back_down": UP.frame,
          "shaft_down": DOWN.frame, "turn_round": Frame(CHAMBER_X, -H, "east"), "carry_down": DOWN.frame,
          "chamber_eat": DOWN.frame, "push_out": UP.frame,
          "mouth_burst_near": UP.frame, "mouth_burst_mid": UP.frame, "mouth_burst_far": UP.frame,
          "mouth_pop": UP.frame, "mouth_threat_hold": UP.frame, "mouth_sink": UP.frame,
          "mouth_threat_turn_left": UP.frame, "mouth_threat_turn_right": UP.frame}
FRAMES.update({name: UP.frame for name in SIT_CLIPS})
FRAMES.update({name: UP.frame for name in STRIKE_CLIPS})


REST_TURN = {nm: RIG["legs"][k]["rest"][j] for k in LEGS for j, nm in enumerate(RIG["legs"][k]["names"])}


def _turn_gap(a, b, rest):
    """The angle (degrees) between two turns of a part (rest added), as drawn."""
    ma, mb = euler([rest[i] + a[i] for i in range(3)]), euler([rest[i] + b[i] for i in range(3)])
    tr = sum(ma[i][j] * mb[i][j] for i in range(3) for j in range(3))
    return math.degrees(math.acos(max(-1.0, min(1.0, (tr - 1.0) / 2.0))))


def short_way(clip, seed=None):
    """Each part's turn keys written the way nearest the key before (2026-12-04): the game and the page blend a turn's
    three numbers straight from key to key, so a leg at 178 degrees one key and -179 the next spun a whole turn between
    them (the back legs climbing out). Each key keeps its pose: it is only written as 360 degrees more or less, or as the
    same turn's other three numbers (x and z half a turn on, y mirrored), whichever is nearest the key before. seed:
    each part's turn as the clip before it ends (keys(clip, -1)), so the first key is written nearest that and the game's
    blend from one to the other is the pose's own (the sit's twists: the same pose written 360 degrees apart spun the
    part round in the 4-tick blend)."""
    for bone, chans in clip["bones"].items():
        frames = chans.get("rotation")
        if not frames:
            continue
        rest = REST_TURN.get(bone, (0.0, 0.0, 0.0))
        prev = (seed or {}).get(bone)
        for k in sorted(frames, key=float):
            v = frames[k]
            if prev is not None:
                a = [rest[i] + v[i] for i in range(3)]
                best = None
                for c in (a, [a[0] + 180.0, 180.0 - a[1], a[2] + 180.0]):
                    c = [sa._wrap_near(c[i], rest[i] + prev[i]) - rest[i] for i in range(3)]
                    gap = sum(abs(c[i] - prev[i]) for i in range(3))
                    if best is None or gap < best[0] - 1e-6:
                        best = (gap, c)
                v = [round(x, 3) for x in best[1]]
                frames[k] = v
            prev = v
    return clip


def build_all():
    _fit_palps()
    up = make_shaft_up()
    clips = {
        "shaft_up": up,
        "mouth_sit": make_mouth_sit(),
        "mouth_climb_out": make_mouth_climb_out(),
        "shaft_down": make_shaft_down(),
        "turn_round": make_turn_round(),
        "shaft_back_down": make_shaft_back_down(up),
        "carry_down": make_carry_down(),
        "chamber_eat": make_chamber_eat(),
        "push_out": make_push_out(),
    }
    for bname, dist_b, blen, vy, bd, ls in BURST_SPECS:
        clips[bname] = make_mouth_burst(dist_b, blen, vy, bd, ls)
    clips["mouth_pop"] = make_mouth_pop()
    clips["mouth_threat_hold"] = make_mouth_threat_hold()
    clips["mouth_sink"] = make_mouth_sink()
    clips["mouth_threat_turn_left"] = make_mouth_threat_turn("left")
    clips["mouth_threat_turn_right"] = make_mouth_threat_turn("right")
    for name in SIT_TURNS:
        clips[name] = make_sit_turn(name)
    clips["mouth_sit_30"], clips["mouth_sit_60"] = make_turned_sit(30), make_turned_sit(60)
    clips["mouth_feel"], clips["mouth_feel_30"], clips["mouth_feel_60"] = (make_mouth_feel(c) for c in (0, 30, 60))
    for name in LUNGES:
        clips[name] = make_mouth_lunge(name)
    clips["mouth_threat_lunge"] = make_mouth_threat_lunge()
    for name in BOLTS:
        clips[name] = make_mouth_bolt(name)
    clips["mouth_threat_bolt"] = make_mouth_threat_bolt()
    clips["mouth_peek"] = make_mouth_peek()
    done = {}
    for name, (after, end) in SIT_SEEDS.items():          # each written on from the clip it follows, in this order
        done[name] = short_way(clips[name], keys(done.get(after) or (clips.get(after) if end == 0 else None), end))
    return {name: done.get(name) or short_way(c) for name, c in clips.items()}


# The sit's clips written each from the clip it follows (its first keys nearest that clip's first or last keys, 0 or
# -1), so every join of SIT_SEAMS is the same numbers: name: (the clip before, its first or last keys).
SIT_SEEDS = {"mouth_sit": (None, 0),
             "mouth_turn_left": ("mouth_sit", 0), "mouth_sit_30": ("mouth_turn_left", -1),
             "mouth_turn_left_30": ("mouth_sit_30", 0), "mouth_sit_60": ("mouth_turn_left_30", -1),
             "mouth_turn_left_60": ("mouth_sit_60", 0), "mouth_turn_right": ("mouth_sit", 0),
             "mouth_turn_right_30": ("mouth_sit_30", 0), "mouth_turn_right_60": ("mouth_sit_60", 0),
             "mouth_feel": ("mouth_sit", 0), "mouth_feel_30": ("mouth_sit_30", 0), "mouth_feel_60": ("mouth_sit_60", 0),
             "mouth_lunge": ("mouth_sit", 0), "mouth_lunge_30": ("mouth_sit_30", 0),
             "mouth_lunge_60": ("mouth_sit_60", 0), "mouth_threat_lunge": ("mouth_threat_hold", 0),
             "mouth_bolt": ("mouth_sit", 0), "mouth_bolt_30": ("mouth_sit_30", 0), "mouth_bolt_60": ("mouth_sit_60", 0),
             "mouth_bolt_90": ("mouth_sit", 0), "mouth_bolt_120": ("mouth_sit_30", 0),
             "mouth_bolt_150": ("mouth_sit_60", 0), "mouth_threat_bolt": ("mouth_threat_hold", 0),
             "mouth_peek": ("mouth_bolt", -1)}


def keys(clip, end):
    """Each part's turn at a clip's first (0) or last (-1) key, as written (None: no clip)."""
    if clip is None:
        return None
    out = {}
    for bone, chans in clip["bones"].items():
        frames = chans.get("rotation")
        if frames:
            out[bone] = list(frames[sorted(frames, key=float)[end]])
    return out


# --- the game's copy (2026-12-04, the hunt plan's A2 in the game) -----------------------------------------------------
# Every burrow clip is written into the spider's own clip file in one frame, the burrow's: its root's place about the
# hole's middle at the ground, facing west (away from the chamber, the way the spider sits). The game draws the spider
# with its root there whatever its box does (SpiderDen), so the clips follow on from one another as on the page, with
# no turn of the animal and no jump between them. A clip from a frame facing east (shaft_down, turn_round) has its root
# turned half round (-180 degrees, so turn_round ends at 0 and shaft_up begins there with no spin in the blend).
GAME_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/animations/entity/king_baboon_spider.animation.json"
BURROW_CLIPS = ("shaft_up", "mouth_sit", "mouth_climb_out", "shaft_down", "turn_round", "shaft_back_down", "chamber_rest",
                "carry_down", "chamber_eat", "push_out", "mouth_burst_near", "mouth_burst_mid", "mouth_burst_far",
                "mouth_pop", "mouth_threat_hold", "mouth_sink", "mouth_threat_turn_left", "mouth_threat_turn_right") + SIT_CLIPS \
    + STRIKE_CLIPS


def to_burrow(fr):
    """(position, turn) from a clip's frame into the burrow's: a root position and its y turn written in fr, as written
    in the burrow frame (the hole's middle at the ground, facing west)."""
    if fr.facing == "west":
        return (lambda p: [p[0], p[1] + fr.y, p[2] + fr.x]), 0.0
    return (lambda p: [-p[0], p[1] + fr.y, fr.x - p[2]]), -180.0


def key_time(t):
    s = f"{t:.4f}".rstrip("0").rstrip(".")
    return "0" if s in ("", "-0") else s


def sample(frames, t):
    """A channel's value at t (its keys straight from one to the next, as GeckoLib draws them; held past the ends)."""
    ks = sorted(frames, key=float)
    ts = [float(k) for k in ks]
    if t <= ts[0]:
        return list(frames[ks[0]])
    for i in range(1, len(ts)):
        if t <= ts[i]:
            f = (t - ts[i - 1]) / max(1e-9, ts[i] - ts[i - 1])
            a, b = frames[ks[i - 1]], frames[ks[i]]
            return [a[j] + (b[j] - a[j]) * f for j in range(3)]
    return list(frames[ks[-1]])


def place_note(clip):
    """The clip's own place a game tick, in the burrow frame (model px): "place t rx ry rz yaw bx by bz ...", the root's
    place and its y turn (the game draws the root there itself, never blended, so a clip change smears no path), and the
    body's middle (its pivot, where the carapace and the waist meet), where the game stands the spider's slim box so a
    player hits what they see."""
    bones = clip["bones"]
    root_p, root_r = bones["root"]["position"], bones["root"]["rotation"]
    body_p = bones["body"].get("position")
    rows = []
    for k in range(round(clip["animation_length"] * 20) + 1):
        t = k / 20.0
        rp, rr = sample(root_p, t), sample(root_r, t)
        bp = sample(body_p, t) if body_p else [0.0, 0.0, 0.0]
        local = [BODY_PIV[j] + bp[j] for j in range(3)]
        p = mat_vec(euler([0.0, rr[1], 0.0]), local)
        if abs(rr[0]) > 1e-6 or abs(rr[2]) > 1e-6:
            raise ValueError("the root turns about x or z: the game draws only its y turn")
        rows.append(f"{t:.2f} {rp[0]:.3f} {rp[1]:.3f} {rp[2]:.3f} {rr[1]:.3f} "
                    f"{rp[0] + p[0]:.3f} {rp[1] + p[1]:.3f} {rp[2] + p[2]:.3f}")
    return "place " + " ".join(rows)


def in_burrow_frame(clip, fr):
    """The clip with its root moved into the burrow frame, every channel's keys in time order, and its place note."""
    move, turn = to_burrow(fr)
    out = {"animation_length": clip["animation_length"], "loop": clip.get("loop", "hold_on_last_frame"), "bones": {}}
    for bone, chans in clip["bones"].items():
        for ch, frames in chans.items():
            keys = {}
            for k in sorted(frames, key=float):
                v = list(frames[k])
                if bone == "root" and ch == "position":
                    v = move(v)
                elif bone == "root" and ch == "rotation":
                    v = [v[0], v[1] + turn, v[2]]
                keys[key_time(float(k))] = [round(x, 3) for x in v]
            out["bones"].setdefault(bone, {})[ch] = keys
    out["timeline"] = {"0": place_note(out)}
    return out


def chamber_rest(idle):
    """By day in the chamber: Neon's idle with its root at the chamber's middle facing the shaft (shaft_up's start)."""
    clip = json.loads(json.dumps(idle))
    clip["loop"] = True
    root = clip["bones"].setdefault("root", {})
    root.setdefault("position", {"0": [0.0, 0.0, 0.0]})
    root.setdefault("rotation", {"0": [0.0, 0.0, 0.0]})
    return in_burrow_frame(clip, Frame(CHAMBER_X, -H, "west"))


def game_clips():
    clips = build_all()
    game = json.loads(GAME_FILE.read_text(encoding="utf-8"))
    out = {name: in_burrow_frame(c, FRAMES[name]) for name, c in clips.items()}
    out["chamber_rest"] = chamber_rest(game["animations"]["idle"])
    # where the bolus is let go: the game leaves it on the ground under this point (the den's frame, at size 1)
    x, y, z = bolus_at(DROP_AT)
    out["push_out"]["timeline"][key_time(DROP_AT)] = f"mark drop {x:.3f} {y:.3f} {z:.3f}"
    # where each mouth_burst lands: the end root in the burrow frame, ready for duet_take_cricket(0)
    for bname, dist_b, blen, _, _, _ in BURST_SPECS:
        out[bname]["timeline"][key_time(blen)] = f"mark spot 0.000 0.000 {-(dist_b * BLK):.3f}"
    # stridulation hiss rasp marks in mouth_threat_hold (ticks 4, 14, 24 of the 28-tick loop)
    for idx, t_rasp in enumerate(THREAT_RASPS, 1):
        out["mouth_threat_hold"]["timeline"][key_time(t_rasp)] = f"mark rasp_{idx} 0.000 11.000 -7.000"
    # where each lunge's fangs strike (tick 4): the game bites what is there
    for name in tuple(LUNGES) + ("mouth_threat_lunge",):
        x, y, z = strike_at(name)
        out[name]["timeline"][key_time(STRIKE_AT)] = f"mark strike {x:.3f} {y:.3f} {z:.3f}"
    return out


def write_game():
    """Writes the burrow clips into the spider's clip file (the other clips kept as they are)."""
    clips = game_clips()
    game = json.loads(GAME_FILE.read_text(encoding="utf-8"))
    for name in BURROW_CLIPS:
        game["animations"][name] = clips[name]
    with open(GAME_FILE, "w", encoding="utf-8", newline="\n") as f:
        json.dump(game, f, indent=1)
    for name in BURROW_CLIPS:
        c = clips[name]
        rows = c["timeline"]["0"].split()[1:]
        first, last = [float(x) for x in rows[5:8]], [float(x) for x in rows[-3:]]
        print(f"{name:16s} {c['animation_length']:7.3f} s  loop {c['loop']!s:18s} body from "
              f"({first[0]:.1f} {first[1]:.1f} {first[2]:.1f}) to ({last[0]:.1f} {last[1]:.1f} {last[2]:.1f}) px")
    print(f"wrote {len(BURROW_CLIPS)} clips into {GAME_FILE.relative_to(ROOT)} ({GAME_FILE.stat().st_size // 1024} KB)")


# --- the checks ------------------------------------------------------------------------------------------------------
LIP_EDGE =[(-HALF, 0.0, z / 2.0) for z in range(-17, 18)] + \
           [(x / 2.0, 0.0, sgn * STEPPED) for x in range(-22, -16) for sgn in (1, -1)]


def check_clip(name, clip, frame, every=0.05, quiet=False):
    """Every part's points against the burrow's ground (deeper than 0.5 px is a fault, a leg's hair spike HAIR_DEPTH),
    and the rim's edge against the
    body's boxes. Returns the faults."""
    c = lab.Clip(name, clip)
    faults = []
    t = 0.0
    while t <= c.length + 1e-6:
        posed = MODEL.posed(c.pose(t))
        worst = {}
        for i, (bone, corners, _) in enumerate(posed):
            allow = HAIR_DEPTH if PARTS[i] == "hair_leg" else 0.5
            for q in sample_points(corners):
                d = depth_in(frame.to_world(q))
                if d > allow and d > worst.get(bone, 0.0):
                    worst[bone] = d
            if bone in ("body", "abdomen"):
                box = lab.box_test([tuple(frame.to_world(q)) for q in corners], 0.3)
                for e in LIP_EDGE:
                    if lab.in_box(e, box):
                        worst[bone + " (the rim in it)"] = 1.0
        for bone, d in worst.items():
            faults.append((round(t, 2), bone, round(d, 2)))
        t += every
    if not quiet:
        print(f"{name}: {len(faults)} part-moments in the ground" + (", worst " + ", ".join(
            f"{b} {d} px at {tt}s" for tt, b, d in sorted(faults, key=lambda f: -f[2])[:6]) if faults else ""))
    return faults


HOLDS_FILE = ROOT / "savanna/src/main/resources/assets/antcolonies/holds/king_baboon_spider.json"


def carried_points(kind="armored_ground_cricket"):
    """The carried prey's box points as the game hangs it (holds/<spider>.json, written by tools/spider_cricket_duet.py
    game): each (bone, offset from the fang tips in the hold bone's rest frame per prey px at size 1), and the tips."""
    import spider_cricket_duet as cd
    hold = json.loads(HOLDS_FILE.read_text(encoding="utf-8"))
    h = hold["prey"][kind]
    tips, turn, grip = h["tips"], h["turn"], h["grip"]
    out = []
    for bone, corners, _ in lab.Model(kind).posed(cd._tuples(cd.carried_pose())):
        for q in sample_points(corners):
            v = [q[i] - grip[i] for i in range(3)]
            out.append((bone, [sum(turn[r][c] * v[c] for c in range(3)) for r in range(3)]))
    return hold["bone"], tips, out


def check_carried(name, pose_at, length, frame, every=0.05, quiet=False):
    """The carried cricket against the burrow's blocks through a clip, as the game draws it at each of the spider's and
    the cricket's sizes (the clip's path at the world's size, the spider drawn at its own about its root, the cricket
    at its own hung on the fang tips): the deepest a part goes in (a fault past HAIR_DEPTH, past PREY_BRUSH for its thin
    parts, PREY_THIN). Returns the faults."""
    import spider_cricket_duet as cd
    bone, tips, pts = carried_points()
    faults = []
    t = 0.0
    while t <= length + 1e-6:
        p = pose_at(t)
        lp = lab_pose(p)
        root = p["root"]["position"]
        at = MODEL.world(bone, tuple(tips), lp)
        o = MODEL.world(bone, (0.0, 0.0, 0.0), lp)
        axes = [vsub(MODEL.world(bone, e, lp), o) for e in ((1.0, 0.0, 0.0), (0.0, 1.0, 0.0), (0.0, 0.0, 1.0))]
        for ss in CARRY_SIZES:
            tip = [root[j] + ss * (at[j] - root[j]) for j in range(3)]
            for cs in CRICKET_SIZES:
                k = cd.CRICKET * cs / SCALE
                deep, where = 0.0, None
                for b, v in pts:
                    w = [tip[j] + k * sum(axes[c][j] * v[c] for c in range(3)) for j in range(3)]
                    d = depth_in(frame.to_world(w), cap=2.0 * PREY_BRUSH)
                    over = d - (PREY_BRUSH if any(n in b for n in PREY_THIN) else HAIR_DEPTH)
                    if over > 0.0 and (where is None or over > deep):
                        deep, where = over, b
                if where is not None:
                    faults.append((round(t, 2), ss, cs, where, round(deep, 2)))
        t += every
    if not quiet:
        print(f"{name}: the carried cricket {len(faults)} moment-sizes in the ground" + (", worst " + ", ".join(
            f"{b} {d} px past its allowance at {tt}s (spider {ss}, cricket {cs})" for tt, ss, cs, b, d in
            sorted(faults, key=lambda f: -f[4])[:5]) if faults else ""))
    return faults


def check_feet(name, move, length, every=0.05):
    """Each planted foot's pad against its hold: how far it is from where it should stand (a leg that cannot reach)."""
    worst = (0.0, None, None)
    t = 0.0
    while t <= length + 1e-6:
        p = pose_on(move, t)
        for key in LEGS:
            if not leg_planted(move, key, t):
                continue
            tgt = leg_target(move, key, t)[0]
            tip = foot_tip(p, key)
            d = math.dist(tip, tgt)
            if d > worst[0]:
                worst = (d, key, round(t, 2))
        t += every
    print(f"{name}: planted feet off their holds by at most {worst[0]:.2f} px ({worst[1]} at {worst[2]} s)")
    return worst




def check_lanes(name, move, length, every=0.05, after=0.0):
    """Each pair of neighbouring legs of a side: the smallest gap between their headings (degrees, round their hips in
    the body's frame; at rest 35 to 41, below 0 the legs cross) from `after` on, and how far apart their feet are then."""
    worst = {}
    t = after
    while t <= length + 1e-6:
        bw, m = sa._body_world(body_pose(move, t)[0])
        mt = transpose(m)
        feet = {k: leg_target(move, k, t) for k in LEGS}
        psi = {k: leg_geometry(bw, mt, k, feet[k][0], feet[k][1])[0] for k in LEGS}
        for side in "lr":
            for i in (1, 2, 3):
                a, b = f"{side}{i}", f"{side}{i + 1}"
                gap = psi[a] - psi[b]
                if a + b not in worst or gap < worst[a + b][0]:
                    worst[a + b] = (gap, round(t, 2), math.dist(feet[a][0], feet[b][0]))
        t += every
    print(f"{name}: neighbouring legs' lanes from {after} s, smallest gap " + ", ".join(
        f"{k[:2]}-{k[2:]} {g:.0f} deg at {tt} s ({d:.1f} px apart)" for k, (g, tt, d) in worst.items()))
    return worst


BOLUS_MIDDLE = 3.5               # the bolus model's middle over its feet (the cricket's model px, tools/remains_models.py)
BOLUS_HELD = ("turn_round", "chamber_rest", "shaft_up", "push_out")   # the clips it is held in (to the drop in push_out)
BOLUS_SQUASH = 1.0               # the held bolus may press this far into the earth (px): a soft wet ball squashes on it
                                 # (climbing the shaft's wall it rides against it, 0.5 to 1.0 px at sizes 1 and 1.1)


def bolus_points():
    """The fresh bolus's box corners and face middles about its middle (the cricket's model px), upright, its front -z as
    the spider's: the game draws it so in the jaws."""
    import remains_models as rm
    out = []
    for c in rm.bolus_parts(1):
        lo, size = c["origin"], c["size"]
        m = euler(c.get("rotation", [0.0, 0.0, 0.0]))
        piv = c.get("pivot", [0.0, 0.0, 0.0])
        for u in (0.0, 0.5, 1.0):
            for v in (0.0, 0.5, 1.0):
                for w in (0.0, 0.5, 1.0):
                    q = [lo[0] + u * size[0] - piv[0], lo[1] + v * size[1] - piv[1], lo[2] + w * size[2] - piv[2]]
                    q = mat_vec(m, q)
                    out.append((q[0] + piv[0], q[1] + piv[1] - BOLUS_MIDDLE, q[2] + piv[2]))
    return out


def check_bolus(clips, game=None):
    """The bolus held at the fang tips (its middle there, upright, as the game draws it) against the burrow's earth
    through every clip it is held in, at each of the spider's sizes (the ball made at its jaws' size, the spider's own:
    a small spider with a big cricket's ball sank it 1.6 px into the shaft's wall): deeper than BOLUS_SQUASH is a fault.
    Then its way over the silk in push_out: how high its bottom rides and where it is left. Returns the faults."""
    import spider_cricket_duet as cd
    hold = json.loads(HOLDS_FILE.read_text(encoding="utf-8"))
    bone, tips = hold["bone"], tuple(hold["prey"]["armored_ground_cricket"]["tips"])
    pts = bolus_points()
    faults = []
    for name in BOLUS_HELD:
        clip = clips[name] if name in clips else game[name]
        fr = FRAMES.get(name) or Frame(0.0, 0.0, "west")        # (chamber_rest: already in the burrow's frame)
        c = lab.Clip(name, clip)
        end = DROP_AT if name == "push_out" else c.length
        worst, t = (0.0, None, None), 0.0
        while t <= end + 1e-6:
            lp = c.pose(t)
            at, root = MODEL.world(bone, tips, lp), lp["root"][1] if "root" in lp else (0.0, 0.0, 0.0)
            for ss in CARRY_SIZES:
                ctr = [root[j] + ss * (at[j] - root[j]) for j in range(3)]
                k = cd.CRICKET * ss / SCALE
                d = max(depth_in(fr.to_world([ctr[j] + k * q[j] for j in range(3)]), cap=8.0) for q in pts)
                if d > BOLUS_SQUASH + 1e-6:
                    faults.append((name, round(t, 2), ss, round(d, 2)))
                if d > worst[0]:
                    worst = (d, round(t, 2), ss)
            t += 0.05
        print(f"{name}: the held bolus deepest {worst[0]:.2f} px in the earth" + (
            f" at {worst[1]} s (spider {worst[2]})" if worst[1] is not None else ""))
    ry = BOLUS_MIDDLE * cd.CRICKET / SCALE
    way = [(t / 10.0, bolus_at(t / 10.0)) for t in range(0, int(DROP_AT * 10) + 1)]
    print("push_out: the bolus's bottom over the ground (px, size 1) " + " ".join(f"{t:.1f}s {b[1] - ry:+.1f}" for t, b in way))
    x, y, z = bolus_at(DROP_AT)
    print(f"push_out: left at {-z:.1f} px out from the hole's middle ({-z / BLK:.2f} blocks; the opening's edge at {HALF:.1f}),"
          f" {x:+.1f} across, its bottom {y - ry:+.1f} over the ground")
    return faults


def check_bursts(clips):
    """Checks all three mouth_burst clips at adult sizes 0.75, 1.0, and 1.1:
    (1) earth & rim-lip clearance across the full vault, (2) planted-foot hold error at start & landing,
    (3) exact seam against mouth_sit(0) at t=0 and idle(0)/duet_take_cricket(0) at t=end."""
    sit0 = lab.Clip("mouth_sit", clips["mouth_sit"]).pose(0.0)
    idle0 = lab_pose(sa._pose_idle(0.0))
    total = 0
    for bname, dist_b, blen, _, _, _ in BURST_SPECS:
        c = lab.Clip(bname, clips[bname])
        fr = FRAMES[bname]
        # 1. Multi-scale ground & rim clearance (1.0 across full clip; 0.75 & 1.1 on body/abdomen everywhere and all
        #    bones once lifted off mouth_sit's inherited below-ground root at t >= 0.08 s)
        faults_1 = []
        faults_sc = []
        t = 0.0
        while t <= c.length + 1e-6:
            lp = c.pose(t)
            root = lp["root"][1] if "root" in lp else (0.0, 0.0, 0.0)
            posed = MODEL.posed(lp)
            for ss in BURST_SIZES:
                worst = {}
                for i, (bone, corners, _) in enumerate(posed):
                    if ss != 1.0 and t < 0.08 and bone not in ("body", "abdomen"):
                        continue
                    allow = HAIR_DEPTH if PARTS[i] == "hair_leg" else 0.5
                    sc_corners = [[root[j] + ss * (q[j] - root[j]) for j in range(3)] for q in corners]
                    for q in sample_points(sc_corners):
                        d = depth_in(fr.to_world(q))
                        if d > allow and d > worst.get(bone, 0.0):
                            worst[bone] = d
                    if bone in ("body", "abdomen"):
                        box = lab.box_test([tuple(fr.to_world(q)) for q in sc_corners], 0.3)
                        for e in LIP_EDGE:
                            if lab.in_box(e, box):
                                worst[bone + " (the rim in it)"] = 1.0
                for bone, d in worst.items():
                    (faults_1 if ss == 1.0 else faults_sc).append((round(t, 3), ss, bone, round(d, 2)))
            t += 0.025
        total += len(faults_1) + len(faults_sc)
        print(f"{bname}: size 1.0 = {len(faults_1)} faults, 0.75/1.1 = {len(faults_sc)} faults" + (", worst " + ", ".join(
            f"{b} {d}px@{tt}s(x{ss})" for tt, ss, b, d in sorted(faults_1 + faults_sc, key=lambda f: -f[3])[:5]) if (faults_1 or faults_sc) else ""))
        # 2. Planted foot hold check at size 1.0 (before lift and after touchdown)
        r1 = [0.0, H, -CHAMBER_X - dist_b * BLK]
        worst_foot = (0.0, None, None)
        t = 0.0
        while t <= c.length + 1e-6:
            u = _burst_clamp(t / blen)
            lp = c.pose(t)
            xf = MODEL.transforms(lp)
            for key in LEGS:
                tl, td, _ = _BURST_SWING[key]
                if dist_b > 0.70 and key[1] in ("3", "4"):
                    shift = 0.03 if dist_b < 0.90 else 0.055
                    tl = max(0.08, tl - shift)
                    td = max(tl + 0.42, td - shift * 0.5)
                if u < tl:
                    tgt = leg_target(SHAFT_UP, key, SHAFT_UP_LEN)[0]
                elif u >= td:
                    f0 = RIG["legs"][key]["foot0"]
                    tgt = [f0[0], r1[1] + f0[1], r1[2] + f0[2]]
                else:
                    continue
                leg = RIG["legs"][key]
                b = RIG["by"][leg["names"][2]]
                pad = next(cu for cu in b["cubes"] if cu.get("_part") == "leg_tarsus_pad")
                o, sz = pad["origin"], pad["size"]
                x = o[0] + sz[0] if leg["s"] > 0 else o[0]
                tip = MODEL.world(leg["names"][2], (x, o[1], o[2] + sz[2] / 2.0), lp, xf)
                d = math.dist(tip, tgt)
                if d > worst_foot[0]:
                    worst_foot = (d, key, round(t, 3))
            t += 0.025
        # 3. Exact start & end seam error (degrees on every bone rotation + px on root/body)
        p_start, p_end = c.pose(0.0), c.pose(c.length)
        start_deg = max(abs(p_start[b][0][i] - sit0[b][0][i]) for b in sit0 if b in p_start for i in range(3))
        end_deg = max(abs(p_end[b][0][i] - idle0[b][0][i]) for b in idle0 if b in p_end and b != "root" for i in range(3))
        end_root = math.dist(p_end["root"][1], r1)
        print(f"  feet off hold max {worst_foot[0]:.2f} px ({worst_foot[1]}@{worst_foot[2]}s) | "
              f"seam start {start_deg:.3f} deg, end {end_deg:.3f} deg, end root {end_root:.3f} px")
    return total


def check_threats(clips):
    """Checks the A3.1 burrow-mouth defensive threat suite at adult sizes 0.75, 1.0, and 1.1:
    (1) earth & rim-lip clearance across all 5 clips, (2) braced rim feet on solid ground & within 1 px of holds,
    (3) exact 0.000 deg seams across sit <-> pop <-> hold <-> turn L/R <-> sink <-> sit."""
    sit0 = lab.Clip("mouth_sit", clips["mouth_sit"]).pose(0.0)
    hold0 = lab.Clip("mouth_threat_hold", clips["mouth_threat_hold"]).pose(0.0)
    names = ("mouth_pop", "mouth_threat_hold", "mouth_sink", "mouth_threat_turn_left", "mouth_threat_turn_right")
    total = 0
    for name in names:
        c = lab.Clip(name, clips[name])
        fr = FRAMES[name]
        faults_1, faults_sc = [], []
        t = 0.0
        while t <= c.length + 1e-6:
            lp = c.pose(t)
            root = lp["root"][1] if "root" in lp else (0.0, 0.0, 0.0)
            posed = MODEL.posed(lp)
            for ss in BURST_SIZES:
                worst = {}
                for i, (bone, corners, _) in enumerate(posed):
                    # Inherited mouth_sit below-ground root at very start of pop / very end of sink
                    in_sit_edge = (name == "mouth_pop" and t < 0.08) or (name == "mouth_sink" and t > c.length - 0.10)
                    if ss != 1.0 and in_sit_edge and bone not in ("body", "abdomen"):
                        continue
                    allow = HAIR_DEPTH if PARTS[i] == "hair_leg" else 0.5
                    sc_corners = [[root[j] + ss * (q[j] - root[j]) for j in range(3)] for q in corners]
                    for q in sample_points(sc_corners):
                        d = depth_in(fr.to_world(q))
                        if d > allow and d > worst.get(bone, 0.0):
                            worst[bone] = d
                    if bone in ("body", "abdomen"):
                        box = lab.box_test([tuple(fr.to_world(q)) for q in sc_corners], 0.3)
                        for e in LIP_EDGE:
                            if lab.in_box(e, box):
                                worst[bone + " (the rim in it)"] = 1.0
                for bone, d in worst.items():
                    (faults_1 if ss == 1.0 else faults_sc).append((round(t, 3), ss, bone, round(d, 2)))
            t += 0.025
        total += len(faults_1) + len(faults_sc)
        # Verify braced rim feet stand over solid earth at all 3 scales in hold and turns!
        void_feet = []
        if name in ("mouth_threat_hold", "mouth_threat_turn_left", "mouth_threat_turn_right"):
            for tt in (0.0, c.length * 0.5, c.length):
                lp = c.pose(tt)
                root = lp["root"][1]
                xf = MODEL.transforms(lp)
                for key in ("l3", "r3", "l4", "r4"):
                    leg = RIG["legs"][key]
                    b = RIG["by"][leg["names"][2]]
                    pad = next(cu for cu in b["cubes"] if cu.get("_part") == "leg_tarsus_pad")
                    o, sz = pad["origin"], pad["size"]
                    x = o[0] + sz[0] if leg["s"] > 0 else o[0]
                    tip = MODEL.world(leg["names"][2], (x, o[1], o[2] + sz[2] / 2.0), lp, xf)
                    if tip[1] > H + 0.5:
                        continue  # swinging foot
                    for ss in BURST_SIZES:
                        st = [root[j] + ss * (tip[j] - root[j]) for j in range(3)]
                        w = fr.to_world(st)
                        if not solid(w[0], -0.4, w[2]):
                            void_feet.append((round(tt, 2), ss, key, round(w[0], 1), round(w[2], 1)))
        total += len(void_feet)
        # Verify exact seams
        ps, pe = c.pose(0.0), c.pose(c.length)
        ref_s = sit0 if name == "mouth_pop" else hold0
        ref_e = sit0 if name == "mouth_sink" else hold0
        s_deg = max(abs(ps[b][0][i] - ref_s[b][0][i]) for b in ref_s if b in ps and b != "root" for i in range(3))
        e_deg = max(abs(pe[b][0][i] - ref_e[b][0][i]) for b in ref_e if b in pe and b != "root" for i in range(3))
        print(f"{name:24s}: size 1.0 = {len(faults_1)}, 0.75/1.1 = {len(faults_sc)}, void_feet = {len(void_feet)} | "
              f"seams {s_deg:.3f} / {e_deg:.3f} deg" + (", worst " + ", ".join(
                  f"{b} {d}px@{tt}s(x{ss})" for tt, ss, b, d in sorted(faults_1 + faults_sc, key=lambda f: -f[3])[:4])
              if (faults_1 or faults_sc) else "") + (f" | VOID {void_feet[:4]}" if void_feet else ""))
    return total


# each join of the sit's twists and taps: (clip, its start 0 or end 1, the sit it meets, that sit's quarter turn)
SIT_SEAMS = (("mouth_turn_left", 0, "mouth_sit", 0), ("mouth_turn_left", 1, "mouth_sit_30", 0),
             ("mouth_turn_left_30", 0, "mouth_sit_30", 0), ("mouth_turn_left_30", 1, "mouth_sit_60", 0),
             ("mouth_turn_left_60", 0, "mouth_sit_60", 0), ("mouth_turn_left_60", 1, "mouth_sit", -90),
             ("mouth_turn_right", 0, "mouth_sit", 0), ("mouth_turn_right", 1, "mouth_sit_60", 90),
             ("mouth_turn_right_30", 0, "mouth_sit_30", 0), ("mouth_turn_right_30", 1, "mouth_sit", 0),
             ("mouth_turn_right_60", 0, "mouth_sit_60", 0), ("mouth_turn_right_60", 1, "mouth_sit_30", 0),
             ("mouth_feel", 0, "mouth_sit", 0), ("mouth_feel", 1, "mouth_sit", 0),
             ("mouth_feel_30", 0, "mouth_sit_30", 0), ("mouth_feel_30", 1, "mouth_sit_30", 0),
             ("mouth_feel_60", 0, "mouth_sit_60", 0), ("mouth_feel_60", 1, "mouth_sit_60", 0))
SIT_SIZES = (0.75, 1.1)


def _pad_gap(p, key, root, ss, fr):
    """How far a planted foot's pad stands off the ground or wall when the spider is drawn at size ss about its root
    (0 touching; into it counts as touching, check_clip judges that), to 6 px."""
    tip = foot_tip(p, key)
    _, n, _ = leg_target_n(p, key)
    st = [root[j] + ss * (tip[j] - root[j]) for j in range(3)]
    d = 0.0
    while d < 6.0:
        q = fr.to_world([st[j] - n[j] * (OFF_N + d) for j in range(3)])
        if solid(*q):
            return d
        d += 0.2
    return 6.0


def leg_target_n(p, key):
    return None, _PAD_NORMAL[key], None


_PAD_NORMAL = {}


def check_sits(clips):
    """The sit's twists, turned sits and taps: the planted feet on their holds and the legs' lanes (on each move), every
    join to the number (SIT_SEAMS: the parts' turns, the root's turn and place, a quarter turn on where it goes past
    60 degrees), the parts kept in the mouth's block (the same every quarter turn: below it the shaft opens east into
    the chamber, so a quarter-turned clip must not reach there) and, at 0.75 and 1.1 of its size as the game draws it
    (about its root), parts in the earth and planted feet off the ground. mouth_sit is measured beside them, as the
    sits' baseline."""
    total = 0
    m = sit_moves()
    for name in SIT_TURNS:
        check_feet(name, m[name], SIT_TURN_LEN, every=0.025)
        check_lanes(name, m[name], SIT_TURN_LEN, every=0.025)
    for cls in (30, 60):
        check_lanes(f"mouth_sit_{cls}", m[f"sit_{cls}"], 0.0)
    worst = 0.0
    for name, end, ref, quarter in SIT_SEAMS:
        c, r = lab.Clip(name, clips[name]), lab.Clip(ref, clips[ref])
        pa, pb = c.pose(c.length if end else 0.0), r.pose(0.0)
        deg = max(abs(pa[b][0][i] - pb[b][0][i]) for b in pb if b in pa and b != "root" for i in range(3))
        yaw = abs(pa["root"][0][1] - (pb["root"][0][1] + quarter))
        px = math.dist(pa["root"][1], about_hole(list(pb["root"][1]), quarter))
        worst = max(worst, deg, yaw, px)
        if max(deg, yaw, px) > 0.01:
            print(f"  join {name} {'end' if end else 'start'} - {ref}{f' turned {quarter}' if quarter else ''}: "
                  f"parts {deg:.3f} deg, root {yaw:.3f} deg {px:.3f} px")
            total += 1
    print(f"the sit's joins ({len(SIT_SEAMS)}): worst {worst:.3f} (degrees or px)")
    for name in ("mouth_sit",) + SIT_CLIPS:
        c = lab.Clip(name, clips[name])
        fr = FRAMES[name]
        low, deep, gap = 1e9, {ss: (0.0, None) for ss in SIT_SIZES}, {ss: (0.0, None) for ss in SIT_SIZES}
        t = 0.0
        while t <= c.length + 1e-6:
            lp = c.pose(t)
            root = lp["root"][1]
            posed = MODEL.posed(lp)
            for i, (bone, corners, _) in enumerate(posed):
                for q in corners:
                    low = min(low, fr.to_world(q)[1])
                allow = HAIR_DEPTH if PARTS[i] == "hair_leg" else 0.5
                for ss in SIT_SIZES:
                    for q in sample_points([[root[j] + ss * (q[j] - root[j]) for j in range(3)] for q in corners]):
                        d = depth_in(fr.to_world(q))
                        if d > allow and d > deep[ss][0]:
                            deep[ss] = (d, f"{bone} at {t:.2f} s")
            t += 0.05
        mv = m.get(name) or m.get({"mouth_sit": "sit_0"}.get(name, name.replace("mouth_sit_", "sit_")
                                   .replace("mouth_feel_", "sit_").replace("mouth_feel", "sit_0")))
        if mv is not None:
            for tt in (0.0, c.length):
                p = pose_on(mv, min(tt, mv.length - 1e-6))
                root = p["root"]["position"]
                for key in LEGS:
                    if not leg_planted(mv, key, tt):
                        continue
                    _PAD_NORMAL[key] = leg_target(mv, key, tt)[1]
                    for ss in SIT_SIZES:
                        g = _pad_gap(p, key, root, ss, fr)
                        if g > gap[ss][0]:
                            gap[ss] = (g, f"{key} at {tt:.2f} s")
        bad = low < -BLK + 0.5
        total += int(bad)
        print(f"{name:20s} lowest part {low:6.1f} px ({'BELOW the mouth block' if bad else 'in the mouth block'})"
              + "".join(f" | x{ss}: in the earth {deep[ss][0]:.1f} px ({deep[ss][1]}), a foot off {gap[ss][0]:.1f} px "
                        f"({gap[ss][1]})" for ss in SIT_SIZES))
    return total


STRIKE_SEAMS = (("mouth_lunge", 0, "mouth_sit", 0), ("mouth_lunge", 1, "mouth_sit", 0),
                ("mouth_lunge_30", 0, "mouth_sit_30", 0), ("mouth_lunge_30", 1, "mouth_sit_30", 0),
                ("mouth_lunge_60", 0, "mouth_sit_60", 0), ("mouth_lunge_60", 1, "mouth_sit_60", 0),
                ("mouth_threat_lunge", 0, "mouth_threat_hold", 0), ("mouth_threat_lunge", 1, "mouth_threat_hold", 0),
                ("mouth_bolt", 0, "mouth_sit", 0), ("mouth_bolt_30", 0, "mouth_sit_30", 0),
                ("mouth_bolt_60", 0, "mouth_sit_60", 0), ("mouth_bolt_90", 0, "mouth_sit", -90),
                ("mouth_bolt_120", 0, "mouth_sit_30", -90), ("mouth_bolt_150", 0, "mouth_sit_60", -90),
                ("mouth_threat_bolt", 0, "mouth_threat_hold", 0),
                ("mouth_bolt", 1, "mouth_peek", 0), ("mouth_bolt_30", 1, "mouth_peek", 0, "turns"),
                ("mouth_bolt_60", 1, "mouth_peek", 0, "turns"), ("mouth_bolt_90", 1, "mouth_peek", 0, "turns"),
                ("mouth_bolt_120", 1, "mouth_peek", -180, "turns"), ("mouth_bolt_150", 1, "mouth_peek", -180, "turns"),
                ("mouth_threat_bolt", 1, "mouth_peek", 0), ("mouth_peek", 1, "mouth_sit", 0))
# "turns": a dive from a turned sit ends in the hiding place with a thigh or two written another way than the peek
# begins (the same turn: the twists that led to its sit passed a part near straight up, where its numbers drift); a
# forced switch inside the dive flicked a thigh 26 to 180 degrees for a frame, so the join is held as turns, not numbers,
# and the game hands a clip that has played to its end to the next with no blend (every such join is the same pose)


def check_joins(clips, seams, what):
    """Each join to the number: the parts' turns, the root's turn and place (a quarter turn on where asked)."""
    total, worst = 0, 0.0
    for name, end, ref, quarter, *how in seams:
        c, r = lab.Clip(name, clips[name]), lab.Clip(ref, clips[ref])
        pa, pb = c.pose(c.length if end else 0.0), r.pose(0.0)
        if how:
            deg = max(_turn_gap(pa[b][0], pb[b][0], REST_TURN.get(b, (0.0, 0.0, 0.0))) for b in pb if b in pa and b != "root")
        else:
            deg = max(abs(pa[b][0][i] - pb[b][0][i]) for b in pb if b in pa and b != "root" for i in range(3))
        dy = (pa["root"][0][1] - (pb["root"][0][1] + quarter) + 180.0) % 360.0 - 180.0
        px = math.dist(pa["root"][1], about_hole(list(pb["root"][1]), quarter))
        worst = max(worst, deg, abs(dy), px)
        if max(deg, abs(dy), px) > 0.01:
            print(f"  join {name} {'end' if end else 'start'} - {ref}{f' turned {quarter}' if quarter else ''}: "
                  f"parts {deg:.3f} deg, root {abs(dy):.3f} deg {px:.3f} px")
            total += 1
    print(f"{what} joins ({len(seams)}): worst {worst:.3f} (degrees or px)")
    return total


def check_strikes(clips):
    """The strike, the dive and the peek: planted feet on their holds, every join to the number, and (the lunges, out
    on the silk) parts in the earth at 0.75 and 1.1 of its size as the game draws it; where each lunge strikes."""
    for name in LUNGES:
        check_feet(name, lunge_move(name), LUNGE_LEN, every=0.025)
    for name in BOLTS:
        check_feet(name, bolt_move(name), BOLT_LEN, every=0.025)
    check_feet("mouth_threat_bolt", threat_bolt_move(), BOLT_LEN, every=0.025)
    mv, L = peek_move()
    check_feet("mouth_peek", mv, L)
    total = check_joins(clips, STRIKE_SEAMS, "the strike and the dive's")
    for name in tuple(LUNGES) + ("mouth_threat_lunge",):
        c, fr = lab.Clip(name, clips[name]), FRAMES[name]
        deep = {ss: (0.0, None) for ss in SIT_SIZES}
        t = 0.0
        while t <= c.length + 1e-6:
            lp = c.pose(t)
            root = lp["root"][1]
            for i, (bone, corners, _) in enumerate(MODEL.posed(lp)):
                allow = HAIR_DEPTH if PARTS[i] == "hair_leg" else 0.5
                for ss in SIT_SIZES:
                    for q in sample_points([[root[j] + ss * (q[j] - root[j]) for j in range(3)] for q in corners]):
                        d = depth_in(fr.to_world(q))
                        if d > allow and d > deep[ss][0]:
                            deep[ss] = (d, f"{bone} at {t:.2f} s")
            t += 0.025
        x, y, z = strike_at(name)
        print(f"{name:20s} strikes at ({x:.1f} {y:.1f} {z:.1f}) px" + "".join(
            f" | x{ss}: in the earth {deep[ss][0]:.1f} px ({deep[ss][1]})" for ss in SIT_SIZES))
        total += sum(1 for ss in SIT_SIZES if deep[ss][1])
    return total


def check():
    clips = build_all()
    total = 0
    for name, clip in clips.items():        # the quick clips (under a second) between their keys too
        total += len(check_clip(name, clip, FRAMES[name], every=0.0125 if clip["animation_length"] < 1.0 else 0.05))
    total += check_bursts(clips)
    total += check_threats(clips)
    total += check_sits(clips)
    total += check_strikes(clips)
    check_feet("shaft_up", SHAFT_UP, SHAFT_UP_LEN)
    mv, L = _climb_out_move()
    check_feet("mouth_climb_out", mv, L)
    check_lanes("mouth_sit", SHAFT_UP, SHAFT_UP_LEN, after=SHAFT_UP_LEN)
    check_lanes("mouth_climb_out", mv, L)
    mv, L = _shaft_down_move()
    check_feet("shaft_down", mv, L)
    mv, L = _carry_down_move()
    check_feet("carry_down", mv, L)
    total += len(check_carried("carry_down", lambda t: pose_on(mv, t, _carry_jaws()), L, DOWN.frame))
    total += len(check_carried("chamber_eat", eat_pose, EAT_LEN, DOWN.frame))
    check_feet("push_out", _push_move(), PUSH_LEN)
    game = json.loads(GAME_FILE.read_text(encoding="utf-8"))["animations"]
    total += len(check_bolus(clips, {"chamber_rest": chamber_rest(game["idle"])}))
    print("palps' lift in the sit", PALP_LIFT)
    return total


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "check"
    if cmd == "check":
        check()
    elif cmd == "page":
        import spider_burrow_life_page
        spider_burrow_life_page.main(build_all())
    elif cmd == "game":
        write_game()
