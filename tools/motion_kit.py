"""The motion kit (the Animal Maker Engine step C, 2026-11-20): the shared ways of building an animal's clips, so the
first upright mammal, spider or snake does not start its leg maths over.

Ways of building only, never an animal's numbers (the engine's rule 5, memory "unique animals, shared methods"): each
animal's maker keeps its own strides, sways, timings and poses and calls these to work them out. Pulled out of the
Nile monitor's maker (_Poser.leg's reach, _bend_way, _foot_at, _spline, _ease, _pulse, _ramp) and the crocodile's
(the hatchlings' _stride), the game files proved byte for byte the same after the move. The insects' legs
(tools/ant_motion.py, a trial-and-error search) are not touched.

- limbs of 2, 3 or 4 bones reaching a foot place, solved directly with trigonometry (no search), with a pole direction
  per joint so an elbow or knee always bends the way it is told and never folds into the body: two_bone, limb;
- feet on a plan of steps (foot_at) and a stride's timing (stride);
- a chain following a path (follow_path, headings): each piece placed along the path the head took, eased as places,
  not angles (the monitor's S-curve today; later the snake, tails, the trunk, the millipede);
- easing helpers (ease, pulse, ramp, spline);
- strikes and lunges that carry themselves (the Motion Studio phase 3, step 4, 2026-11-26; first the lioness): the
  travel's speed eased in and out (travel), written as the clip's "path root" note the game reads through the animal's
  spot table (path_note), and a foot target kept planted on the ground while the body goes along the path (on_path);
- per-clip fingerprints (cached): a clip is rebuilt only when what it is made from changed (the tools review's K1);
- turns that carry themselves (the Motion Studio phase 3, part C step 5, 2026-11-28; first the lioness): a gait walked
  round a curve (TurnPath, TurnSteps), each foot set down where the body will be over it on the curve and held there
  in the world till it lifts, written as the clip's "arc root" note the game and the checks read (arc_note);
- synchronized play-wrestling duets (2026-11-28): two animals choreographed together in one shared stage frame
  (stage_vectors, stage_to_world, world_to_stage, stage_note, parse_stage_note, sample_stage, duet_foot_on_stage,
  surface_target), so paws and muzzles meet the partner's moving body cleanly with zero drift and planted feet hold
  still in the stage frame.

Units are whatever the maker uses (model pixels in every maker so far); points are [x, y, z] lists.
"""
import atexit
import hashlib
import json
import math
import sys
from pathlib import Path

from model_parts import smooth, vsub, vadd, vlen, unit

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / 'run-film' / 'clip_cache'


# --- strikes that carry themselves (the Motion Studio phase 3, step 4) ------------------------------------------------
# A strike (a leap, a lunge, a pounce) is made once with its own travel (the engine's method M1, as the block moves):
# the clip poses the body with its root kept at 0; its travel goes into a "path root" note; tools/spots.py writes the
# travel's share a tick into the animal's spot table (its plan's "strikes": the clip and its hit tick), and the game
# places the animal that share of the way from where it set off to its place on its prey (framework Strikes). How to
# make one: compute dz = -travel(t, ...) each frame, add on_path(...) to each foot's target z, set the root to dz while
# the legs are solved, set it back to 0, and put path_note(L, path) in the clip's timeline.
def travel(t, v, start, up, down_from, end):
    """How far the body has gone forward at time t (the maker's units, usually px): still until start, its speed easing
    up to v (units a second) by up, held, easing down to 0 from down_from to end (each ease a smoothstep of the speed,
    so the travel has no jolt). start == up: it sets off at v (a leap out of a run)."""
    a, b = up - start, end - down_from
    if t <= start:
        return 0.0
    if t <= up:
        u = (t - start) / a
        return v * a * (u ** 3 - u ** 4 / 2.0)
    if t <= down_from:
        return v * a / 2.0 + v * (t - up)
    u = min(1.0, (t - down_from) / b)
    return v * a / 2.0 + v * (down_from - up) + v * b * (u - u ** 3 + u ** 4 / 2.0)


def path_note(length, path):
    """A clip's travel as its note ("path root t dy dz ...", one row a game tick, forward as -z), path(t) being how far
    it has gone forward at time t; the lab and clip_check.py add it back to the root."""
    n = round(length * 20)
    return "path root " + " ".join(f"{k / 20:.4f} 0.000 {-path(k / 20):.3f}" for k in range(n + 1))


def on_path(free, landed, dz, dz_end):
    """What to add to a foot target's z (forward as -z) on a clip with travel, so a planted foot stays where it is in the
    world: 0 where it stood before the travel, dz_end where it lands, the body's own dz while the foot is free (free:
    its leg's air or FK weight, 0 to 1; landed: whether it is past the middle of the flight)."""
    return (1.0 - free) * (dz_end if landed else 0.0) + free * dz


# --- turns that carry themselves (the Motion Studio phase 3, part C step 5) ---------------------------------------------
# The turning bench (step 4) measured every turn's planted feet sliding 20 to over 100 times the straight walk's: the
# game spun the body up to 20 degrees a tick over feet the walk clip had planted straight. A turn is made here as its
# gait walked round a curve (the engine's method M1: feet first, the body follows): each foot touching down is set where
# its place under the body will be at the middle of its stance on the curve, and held there in the world till it lifts;
# the body's heading follows the curve by the distance gone, so the clip is played at its gait's own rate (the speed over
# the clip's speed) and the game hands the animal its heading from the clip's "arc root" note. Ways of building only:
# each animal's turn angle, length and its gait's numbers are its own (rule 5). Frame: the model's (forward is -z, the
# animal's left +x), headings in degrees, + to the left; a bone's own Y turn for a left turn is negative (model_parts).
class TurnPath:
    """The way a turn's root goes over the ground: straight on, turning `angle` degrees (+ left) between distances s0 and
    s1 (model units from where the clip starts), its heading eased in and out (smoothstep, so the turn's rate rises and
    falls with no jolt), then straight on. Places (x, z) are in the frame where the clip starts; before 0 it came
    straight."""

    def __init__(self, angle, s0, s1, step=0.05):
        self.angle, self.s0, self.s1 = angle, s0, s1
        n = max(1, math.ceil((s1 - s0) / step))
        self.step = (s1 - s0) / n
        x, z = 0.0, -s0
        self.table = [(x, z)]                             # its place every `step` from s0 to s1 (straight before s0)
        for k in range(n):
            a, b = s0 + k * self.step, s0 + (k + 1) * self.step
            h = math.radians(self.heading((a + b) / 2.0))  # (the heading at the middle of each piece: second order)
            x += math.sin(h) * (b - a)
            z -= math.cos(h) * (b - a)
            self.table.append((x, z))

    def heading(self, s):
        """Its heading (degrees, + left) at distance s."""
        if s <= self.s0:
            return 0.0
        if s >= self.s1:
            return self.angle
        return self.angle * ease((s - self.s0) / (self.s1 - self.s0))

    def at(self, s):
        """Its place (x, z) at distance s."""
        if s <= self.s0:
            return 0.0, -s
        if s >= self.s1:
            x, z = self.table[-1]
            h = math.radians(self.angle)
            return x + math.sin(h) * (s - self.s1), z - math.cos(h) * (s - self.s1)
        f = (s - self.s0) / self.step
        k = min(len(self.table) - 2, int(f))
        u = f - k
        (x0, z0), (x1, z1) = self.table[k], self.table[k + 1]
        return x0 + (x1 - x0) * u, z0 + (z1 - z0) * u

    def to_world(self, s, p):
        """A point (x, z) in the frame of the body at distance s, in the clip's starting frame."""
        h = math.radians(self.heading(s))
        c, n = math.cos(h), math.sin(h)
        bx, bz = self.at(s)
        return bx + p[0] * c - p[1] * n, bz + p[0] * n + p[1] * c

    def to_body(self, s, w):
        """A point (x, z) of the clip's starting frame in the frame of the body at distance s."""
        h = math.radians(self.heading(s))
        c, n = math.cos(h), math.sin(h)
        bx, bz = self.at(s)
        dx, dz = w[0] - bx, w[1] - bz
        return dx * c + dz * n, -dx * n + dz * c


class TurnSteps:
    """Each foot of a gait walked round a TurnPath: the gait's own timing (its loop `cycle` seconds, each foot's
    `phases` offset and `duty`), its speed (model units a second), each foot's `homes` (x, z: where it is at the middle of
    its stance, the gait's dz 0; or a function (foot, distance) giving it, for a body that bows round the curve, each
    foot under its own shoulder or hip), and the gait's phase at the clip's start (`entry`). A foot set down before the clip
    started stands where the straight gait put it; one set down after, where its home will be at the middle of its stance
    on the curve; planted, it stays there in the world; swinging, it goes from its last place to its next as the gait's
    own swing goes (so with no turn it is the gait exactly), a swing begun before the clip turned toward its new place
    over what is left of it."""

    def __init__(self, path, speed, cycle, phases, duty, homes, entry):
        self.path, self.v, self.L, self.phases, self.homes, self.entry = path, speed, cycle, phases, homes, entry
        self.duty = duty if isinstance(duty, dict) else {k: duty for k in phases}

    def _late(self, key):
        """A foot coming down within the first half of its swing after the clip starts was already coming down: it is
        set where the straight gait put it (a real foot is not swung aside in its last moment), and turns on its next."""
        return 0.5 * (1.0 - self.duty[key]) * self.L

    def _times(self, key, n):
        """Stance n of a foot: its touch-down, middle and lift-off (clip seconds)."""
        d = (n - self.entry - self.phases[key]) * self.L
        return d, d + self.duty[key] * self.L / 2.0, d + self.duty[key] * self.L

    def _place(self, key, n, straight=False):
        """Where a foot stands in stance n (the clip's starting frame), and the heading it was set down at."""
        d, m, _ = self._times(key, n)
        if straight or d < self._late(key):
            hx, hz = self.homes(key, -1e9) if callable(self.homes) else self.homes[key]
            return (hx, hz - self.v * m), 0.0
        s = self.v * m
        home = self.homes(key, s) if callable(self.homes) else self.homes[key]
        return self.path.to_world(s, home), self.path.heading(self.v * d)

    def foot(self, key, t, dz):
        """The foot at clip time t, in the body's frame then: (x, z), whether it is planted, and its heading against the
        body's (degrees, + left: a planted paw keeps its heading in the world while the body turns over it). dz: the
        straight gait's own dz for this foot at this moment (its swing's shape)."""
        ph = self.entry + t / self.L + self.phases[key]
        n = math.floor(ph)
        s = self.v * t
        body = self.path.heading(s)
        if ph - n < self.duty[key]:
            w, h = self._place(key, n)
            return self.path.to_body(s, w), True, h - body
        d0, m0, u0 = self._times(key, n)
        d1 = self._times(key, n + 1)[0]
        w0, h0 = self._place(key, n)
        w1, h1 = self._place(key, n + 1)
        if d1 >= self._late(key) and u0 < 0.0:
            # a swing begun before the clip: from the straight gait's next place toward the new one over what is left
            ws, _ = self._place(key, n + 1, straight=True)
            k = ease(min(1.0, t / d1))
            w1 = (ws[0] + (w1[0] - ws[0]) * k, ws[1] + (w1[1] - ws[1]) * k)
            h1 *= k
        m = (t - m0) / self.L - dz / (self.v * self.L)    # how far along its swing it is, as the straight gait goes
        w = (w0[0] + (w1[0] - w0[0]) * m, w0[1] + (w1[1] - w0[1]) * m)
        f = min(1.0, max(0.0, (t - u0) / max(1e-9, d1 - u0)))
        return self.path.to_body(s, w), False, h0 + (h1 - h0) * ease(f) - body


def arc_note(length, path, speed):
    """A turn's root as its note ("arc root t dx dz yaw ...", one row a game tick: its place in the frame where it
    started, forward as -z, and its heading, degrees + left), the TurnPath walked at `speed`; the lab and clip_check.py
    add it back to the root, the game hands the animal the heading's share of the turn."""
    rows = []
    for k in range(round(length * 20) + 1):
        s = speed * k / 20.0
        x, z = path.at(s)
        rows.append(f"{k / 20:.4f} {x:.3f} {z:.3f} {path.heading(s):.3f}")
    return "arc root " + " ".join(rows)


# --- duets: two animals in one shared stage frame (2026-11-28) --------------------------------------------------------
# Play-wrestling duets author Partner A and Partner B together in one shared Stage Frame (units: sixteenths of a block,
# 16 px = 1 block; +x stage left, +y up, -z stage forward). Each actor's clip keeps its local root at [0, 0, 0] and
# carries a "stage root t x z yaw ..." timeline note naming where its entity box stands in the stage frame each game
# tick (degrees + left: 0 faces stage -z, 180 faces stage +z). tools/duets.py bakes both tracks into one table the game
# plays on one clock through Placement (zero client/server drift), and clip_check.py --duet checks both bodies together
# for zero cutting, real paw/muzzle contact, ground clearance, and planted feet.
def stage_vectors(yaw_deg):
    """(forward, left) 2D unit tuples (dx, dz) in the shared stage frame for heading yaw_deg (degrees, + left; 0 faces -z)."""
    r = math.radians(yaw_deg)
    return (math.sin(r), -math.cos(r)), (math.cos(r), math.sin(r))


def stage_to_world(feet, yaw_deg, p, size=1.0, drawn_ahead=0.0):
    """Transforms a 3D point p [x, y, z] in an actor's local model frame (px) into the shared 3D stage frame (sixteenths
    of a block), matching clip_check.place_point and framework Spots.world bit for bit."""
    d, left = stage_vectors(yaw_deg)
    ahead = (-p[2] + drawn_ahead) * size
    side = p[0] * size
    return [feet[0] + d[0] * ahead + left[0] * side, p[1] * size, feet[1] + d[1] * ahead + left[1] * side]


def world_to_stage(feet, yaw_deg, q, size=1.0, drawn_ahead=0.0):
    """Exact inverse of stage_to_world: converts a 3D point q [wx, wy, wz] in the shared stage frame into an actor's
    local model frame [x, y, z] (px), so IK limbs can target the partner's posed body surface directly."""
    d, left = stage_vectors(yaw_deg)
    dx, dz = q[0] - feet[0], q[2] - feet[1]
    ahead = dx * d[0] + dz * d[1]
    side = dx * left[0] + dz * left[1]
    return [side / size, q[1] / size, drawn_ahead - ahead / size]


def stage_note(length, path_fn, root='root'):
    """Writes a clip's duet stage track as its timeline note ("stage <root> t x z yaw ...", one row per 20 Hz game tick),
    where path_fn(t) returns (x, z, yaw_deg) in sixteenths of a block and degrees (+ left)."""
    rows = []
    for k in range(round(length * 20) + 1):
        t = k / 20.0
        x, z, yaw = path_fn(t)
        rows.append(f"{t:.4f} {x:.3f} {z:.3f} {yaw:.3f}")
    return f"stage {root} " + " ".join(rows)


def parse_stage_note(notes):
    """Parses a clip's timeline dict for a 'stage <root> t x z yaw ...' note. Returns (root, [(t, x, z, yaw), ...]) or None."""
    for w in (notes or {}).values():
        s = str(w)
        if s.startswith('stage '):
            words = s.split()
            if len(words) < 6:
                continue
            vals = list(map(float, words[2:]))
            return words[1], [tuple(vals[i:i + 4]) for i in range(0, len(vals) - 3, 4)]
    return None


def _wrap_deg(a):
    return ((a + 180.0) % 360.0) - 180.0


def sample_stage(keys, t):
    """Linearly samples (x, z, yaw_deg) at time t from parsed stage keys, interpolating yaw along the shortest arc."""
    if t <= keys[0][0]:
        return keys[0][1], keys[0][2], keys[0][3]
    for a, b in zip(keys, keys[1:]):
        if t <= b[0]:
            f = (t - a[0]) / (b[0] - a[0]) if b[0] > a[0] else 1.0
            dyaw = _wrap_deg(b[3] - a[3])
            return a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f, a[3] + dyaw * f
    return keys[-1][1], keys[-1][2], keys[-1][3]


def duet_foot_on_stage(path_fn, t, t_down, local_home, size=1.0, drawn_ahead=0.0):
    """Keeps a planted foot pinned in the shared stage frame while the actor shifts or turns along path_fn(t) -> (x, z, yaw):
    computes where local_home stood in stage space at t_down and returns its local model coordinates at time t."""
    x0, z0, y0 = path_fn(t_down)
    w = stage_to_world((x0, z0), y0, local_home, size=size, drawn_ahead=drawn_ahead)
    xt, zt, yt = path_fn(t)
    return world_to_stage((xt, zt), yt, w, size=size, drawn_ahead=drawn_ahead)


def surface_target(stage_point, normal=(0.0, 1.0, 0.0), stand_off=0.8):
    """Offsets a partner surface point in stage space outward along normal by stand_off px so paws/muzzles kiss cleanly
    without cutting into the partner's boxes."""
    n = unit(normal) if vlen(normal) > 1e-9 else [0.0, 1.0, 0.0]
    return [stage_point[i] + n[i] * stand_off for i in range(3)]


# --- easing ------------------------------------------------------------------------------------------------------------
def ease(x):
    """0 to 1 eased in and out (smoothstep)."""
    return smooth(x)


def pulse(t, start, rise, hold, fall):
    """0 before start, easing up to 1 over rise, held, easing back to 0 over fall."""
    if t < start:
        return 0.0
    if t < start + rise:
        return ease((t - start) / rise)
    if t < start + rise + hold:
        return 1.0
    return 1.0 - ease((t - start - rise - hold) / fall)


def ramp(t, keys):
    """A value easing from key to key ((time, value), ...); held before the first and after the last."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t <= t1:
            return v0 + (v1 - v0) * ease((t - t0) / (t1 - t0))
    return keys[-1][1]


def spline(t, keys, start=0.0, end=0.0):
    """A value passing smoothly through its keys ((time, value), ...) with no overshoot (a monotone cubic); held
    before the first and after the last (going on at the end slope after it, when one is given)."""
    if t <= keys[0][0]:
        return keys[0][1] + start * (t - keys[0][0])
    if t >= keys[-1][0]:
        return keys[-1][1] + end * (t - keys[-1][0])
    n = len(keys)
    d = [(keys[i + 1][1] - keys[i][1]) / (keys[i + 1][0] - keys[i][0]) for i in range(n - 1)]
    m = [0.0] * n                                    # the first and last keys start and stop at rest (or at the slopes given)
    m[0], m[-1] = start, end
    for i in range(1, n - 1):
        m[i] = 0.0 if d[i - 1] * d[i] <= 0 else 2.0 / (1.0 / d[i - 1] + 1.0 / d[i])
    for i in range(n - 1):
        (t0, v0), (t1, v1) = keys[i], keys[i + 1]
        if t <= t1:
            h = t1 - t0
            u = (t - t0) / h
            return (v0 * (2 * u ** 3 - 3 * u ** 2 + 1) + m[i] * h * (u ** 3 - 2 * u ** 2 + u)
                    + v1 * (-2 * u ** 3 + 3 * u ** 2) + m[i + 1] * h * (u ** 3 - u ** 2))
    return keys[-1][1]


# --- limbs ---------------------------------------------------------------------------------------------------------------
# Review R12-27: every limb solved tells how far its end fell short, and the makers threw that away. The kit keeps the
# worst itself, under the clip the maker says it is on (clip_now; none said: one line for the whole run), and says so
# when the maker ends: a hoof left short of the ground is heard of here, not later in the clip check or a film.
MISS_SAID = 0.05                                     # units; smaller is the reach limit's rounding
_MISSES = {}                                         # clip -> [the worst miss, how many poses fell short]
_CLIP_NOW = ['']


def clip_now(name):
    """A maker says which clip it is posing now, so the misses are told by clip."""
    _CLIP_NOW[0] = name


def _missed(miss):
    if miss > MISS_SAID:
        row = _MISSES.setdefault(_CLIP_NOW[0], [0.0, 0])
        row[0], row[1] = max(row[0], miss), row[1] + 1
    return miss


def misses():
    """The worst miss and the number of poses that fell short, by clip, since the maker began."""
    return {k: tuple(v) for k, v in _MISSES.items()}


def _say_misses():
    for name, (worst, n) in sorted(_MISSES.items()):
        print(f'motion_kit: {name or "this run"}: {n} limb pose(s) fell short of their target, the worst by {worst:.2f} units '
              '(the pose asks the limb for more than it has)')


atexit.register(_say_misses)


# The share of the pole its part square to the limb's line must keep to be trusted. Built at a fifth (the bend easing
# over near the line) and switched off the same day: a fifth changes the monitor's approved death and bask clips by
# up to 80 degrees when its maker runs again. So only the exact line is caught (no division by nothing); the knee
# still changes side as the end crosses the line. For the animation rework, with the clips looked over.
NEAR_LINE = 1e-6


def bend_way(pole, dh):
    """Which way a joint between two pieces bends (a unit direction square to dh, the line from the leg's root to its
    end): pole, less its part along dh."""
    k = sum(x * y for x, y in zip(pole, dh))
    square = [x - k * y for x, y in zip(pole, dh)]
    size, whole = vlen(square), vlen(pole)
    if size >= NEAR_LINE * whole:
        return unit(square)
    # Review R12-26: the limb's line runs (nearly) along the pole: its square part is too short to trust (exactly along
    # it, a division by zero; just off it, a knee flipping sides as the end crosses the line). The way eases over to
    # a second way square to the line (from the world axis least along it), so it changes smoothly across the line.
    axis = min(([1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]), key=lambda ax: abs(sum(x * y for x, y in zip(ax, dh))))
    j = sum(x * y for x, y in zip(axis, dh))
    second = unit([x - j * y for x, y in zip(axis, dh)])
    w = size / (NEAR_LINE * whole) if whole > 1e-12 else 0.0
    mixed = [(s / size * w if size > 1e-12 else 0.0) + f * (1.0 - w) for s, f in zip(square, second)]
    return unit(mixed) if vlen(mixed) > 1e-6 else second


def two_bone(root, l1, l2, target, pole, reach=0.985, exact_fold=False):
    """A two-piece limb from root reaching target, its joint bending toward pole (any direction; only its part square
    to the root-target line counts). Solved directly (the triangle's sides are known). Returns (joint, end, miss): the
    end is target, or as far toward it as the limb goes (reach: the share of its full length it may straighten to, so
    a joint never locks straight and flips), and miss how far short it fell (0 within reach; a target nearer than the
    limb can fold to counts as a miss too, the end as near as it folds; exact_fold=True scales the too-close vector to
    that fold distance so tucked limbs keep exact segment lengths)."""
    d = vsub(target, root)
    D = vlen(d)
    most = reach * (l1 + l2)
    miss = 0.0
    if D > most:                                     # out of reach: as far as it goes
        miss = D - most
        d = [c * most / D for c in d]
        target, D = vadd(root, d), most
    least = max(abs(l1 - l2) * 1.02, 1e-6)
    if D < least:                                    # too close to fold to: the miss says so (R12-25). The shape is
        miss = least - D                             # left as it always was (the line to the target not stretched to
        if D < 1e-9:                                 # the fold distance, so the pieces come out a little short): the
            d = [0.0, -least, 0.0]                   # hippo's and the otter's approved clips are made this way, and
        elif exact_fold:                             # the right shape changes them (opt-in exact_fold=True preserves
            d = [c * least / D for c in d]           # exact segment lengths on tucked limbs)
        if exact_fold:
            target = vadd(root, d)
        D = least
    dh = [c / D for c in d]
    a = (l1 ** 2 - l2 ** 2 + D * D) / (2 * D)
    h = math.sqrt(max(0.0, l1 ** 2 - a * a))
    way = bend_way(pole, dh)
    return [root[i] + a * dh[i] + h * way[i] for i in range(3)], target, _missed(miss)


def limb(root, lengths, target, pole, ends=None, parallel=False, reach=0.985, exact_fold=False):
    """A limb of 2, 3 or 4 pieces from root reaching target, solved directly, never by a search:
    - 2 pieces: two_bone;
    - more, with ends: the last pieces point the given ways (unit directions, root to tip: a foot set flat, a hoof
      upright), so the first two reach for what is left (an upright mammal's foot and toe);
    - 3 pieces, parallel: the third piece stays parallel to the first (a pantograph, as a cat's or a dog's hind leg: the
      shin and the long foot turn together), which is two pieces of l1 + l3 and l2.
    pole is the way the first joint bends; with ends the later joints follow from the given directions. Returns (the
    joint places root first, tip last, and the miss)."""
    n = len(lengths)
    if n == 2:
        j, e, miss = two_bone(root, lengths[0], lengths[1], target, pole, reach, exact_fold=exact_fold)
        return [list(root), j, e], miss
    if parallel and n == 3 and not ends:
        l1, l2, l3 = lengths
        j, e, miss = two_bone(root, l1 + l3, l2, target, pole, reach, exact_fold=exact_fold)
        u = unit(vsub(j, root))
        j1 = vadd(root, [c * l1 for c in u])
        j2 = vadd(j1, vsub(e, j))
        return [list(root), j1, j2, e], miss
    if not ends or len(ends) != n - 2:
        raise ValueError(f'a limb of {n} pieces needs {n - 2} end directions (or parallel for 3)')
    tail = [0.0, 0.0, 0.0]
    for l, d in zip(lengths[2:], ends):
        tail = vadd(tail, [c * l for c in unit(d)])
    j, e, miss = two_bone(root, lengths[0], lengths[1], vsub(target, tail), pole, reach, exact_fold=exact_fold)
    out = [list(root), j, e]
    for l, d in zip(lengths[2:], ends):
        out.append(vadd(out[-1], [c * l for c in unit(d)]))
    return out, miss


def digitigrade_leg(root, lengths, target, pole=(0.0, 0.0, -1.0), hock_deg=22.0, side_yaw_deg=0.0, reach=0.985):
    """A 3-segment digitigrade mammal/feline hind leg (thigh, shin, metatarsal/hock -> ankle) solved directly.
    hock_deg controls how far the hock juts back (+Z) from vertical: 0 deg = straight sprint push-off, ~22 deg = alert
    feline stance, 60..75 deg = deep crouched stalk or sit. Returns (joints [hip, knee, hock, ankle], miss)."""
    l1, l2, l3 = lengths
    hr = math.radians(hock_deg)
    yr = math.radians(side_yaw_deg)
    # Direction from hock down to ankle (down -Y, forward -Z, optional slight outward yaw)
    meta_dir = unit([math.sin(hr) * math.sin(yr), -math.cos(hr), -math.sin(hr) * math.cos(yr)])
    hock_target = vsub(target, [c * l3 for c in meta_dir])
    knee, hock, miss = two_bone(root, l1, l2, hock_target, pole, reach)
    ankle = vadd(hock, [c * l3 for c in meta_dir])
    return [list(root), knee, hock, ankle], miss


# --- quadruped gaits & secondary motion (Animal Maker Engine upgrade, 2026-11-23) ---------------------------------------
def quadruped_gait(phase, phases, duty, stride_len, lift_h, bounce=0.0, suspend_h=0.0, spine_flex=0.0,
                   cycle_s=1.0):
    """Parameterized 4-legged gait evaluator (walk, stealth stalk, trot, rotary gallop / bound with airborne flight).
    Every animal passes its own timings and amplitudes (Rule 5: shared methods, unique animals).

    phases:     dict of phase offsets (0..1) for ('bl', 'fl', 'br', 'fr')
    duty:       float or dict per foot (fraction of cycle planted; < 0.5 creates airborne suspension in a gallop)
    stride_len: float or dict per foot (ground travel while planted, model px)
    lift_h:     float or dict per foot (peak paw lift height during swing, model px)
    Returns {'feet', 'body_y', 'body_pitch', 'spine_pitch', 'airborne', 'speed_px_s'}."""
    feet = {}
    planted_count = 0
    for key in ('bl', 'fl', 'br', 'fr'):
        ph = (phase + phases[key]) % 1.0
        d = duty[key] if isinstance(duty, dict) else duty
        sl = stride_len[key] if isinstance(stride_len, dict) else stride_len
        lh = lift_h[key] if isinstance(lift_h, dict) else lift_h
        sw, lf = stride(ph, d)
        planted = ph < d
        if planted:
            planted_count += 1
        feet[key] = {'swing': sw, 'dz': -sw * (sl * 0.5), 'lift': lf, 'dy': lf * lh, 'planted': planted}
    front_sw = 0.5 * (feet['fl']['swing'] + feet['fr']['swing'])
    hind_sw = 0.5 * (feet['bl']['swing'] + feet['br']['swing'])
    air_frac = max(0.0, 1.0 - planted_count / 2.0)  # 0 when 2+ feet down, 0.5 at 1 foot, 1.0 full airborne flight
    # Spine gathers (arches up) when hind feet swing forward under the belly and extends when front feet reach forward
    spine_pitch = spine_flex * 0.5 * (hind_sw - front_sw)
    body_pitch = -spine_flex * 0.35 * (front_sw + hind_sw) * 0.5
    body_y = bounce * math.sin(2.0 * math.pi * (phase * 2.0)) + suspend_h * ease(air_frac)
    avg_duty = sum(duty.values()) / len(duty) if isinstance(duty, dict) else duty
    avg_stride = sum(stride_len.values()) / len(stride_len) if isinstance(stride_len, dict) else stride_len
    return {
        'feet': feet,
        'body_y': body_y,
        'body_pitch': body_pitch,
        'spine_pitch': spine_pitch,
        'airborne': planted_count == 0,
        'speed_px_s': avg_stride / max(1e-6, avg_duty * cycle_s),
    }


def secondary_lag(samples, dt, lag_s, damping=0.82, loop=True):
    """2nd-order damped spring lag over a sequence of scalars or vectors (for living mane, tail tuft, and ear inertia).
    When loop=True, pre-settles for 2 cycles so the last frame blends seamlessly into the first with zero pop."""
    if not samples or lag_s <= 1e-6:
        return [list(s) if isinstance(s, (list, tuple)) else s for s in samples]
    is_vec = isinstance(samples[0], (list, tuple))
    vecs = [list(s) for s in samples] if is_vec else [[float(s)] for s in samples]
    dim = len(vecs[0])
    omega = 2.0 / max(lag_s, dt * 1.5)
    zeta = max(0.35, min(1.5, damping))
    y = list(vecs[0])
    v = [0.0] * dim
    n = len(vecs)
    # Sub-step for unconditional numerical stability even at coarse sample rates
    sub = max(1, int(math.ceil(dt * omega * 2.5)))
    h = dt / sub
    passes = 3 if loop else 1
    out = []
    for p in range(passes):
        cur = []
        for idx in range(n):
            tgt = vecs[idx]
            for _ in range(sub):
                for j in range(dim):
                    acc = omega * omega * (tgt[j] - y[j]) - 2.0 * zeta * omega * v[j]
                    v[j] += acc * h
                    y[j] += v[j] * h
            cur.append(list(y))
        out = cur
    return out if is_vec else [c[0] for c in out]


# --- bird flight, wingbeat & intelligent avian motion (Animal Maker Engine Fliers upgrade, 2026-11-25) ----------------
def wing_cycle(phase, flap_amp=42.0, up_fold=36.0, wrist_lead=0.14, feather_twist=22.0,
               tip_flex=18.0, body_heave=1.8, asymmetry=0.56):
    """Parameterized figure-8 avian wingbeat evaluator (Rule 5: shared method, each bird sets its own timings).
    phase:          0..1 (0 = top of stroke starting power downstroke, asymmetry = bottom turning into recovery upstroke)
    flap_amp:       shoulder up/down excursion in degrees (+/- flap_amp)
    up_fold:        elbow/wrist inward fold during recovery upstroke (spills air cleanly, avoids stiff-plank flapping)
    wrist_lead:     phase lag (0..0.3) of outer wing behind inner wing so primaries whip and trail organically
    feather_twist:  wing pitch-up feathering degrees on the upstroke to slice back up through the air
    tip_flex:       outer primary upward aero-flex under downstroke lift load (degrees)
    body_heave:     subtle opposite vertical body bob (model px; body rises slightly as wings push air down)
    asymmetry:      share of cycle spent on power downstroke (e.g. 0.56 for heavy eagles, 0.50 for agile small birds)

    Returns a dict of joint angles (degrees) and body heave (px) for the maker to map onto left/right wing bones."""
    ph = phase % 1.0

    def _stroke_wave(p):
        """Smooth asymmetric wave: +1 at top (p=0), -1 at bottom (p=asymmetry), back to +1 at p=1."""
        p %= 1.0
        if p < asymmetry:
            u = p / max(1e-6, asymmetry)
            return math.cos(math.pi * u)
        u = (p - asymmetry) / max(1e-6, 1.0 - asymmetry)
        return -math.cos(math.pi * u)

    def _recovery_bell(p):
        """0 during power downstroke, smooth 0->1->0 bell peaking mid-upstroke."""
        p %= 1.0
        if p <= asymmetry:
            return 0.0
        u = (p - asymmetry) / max(1e-6, 1.0 - asymmetry)
        return math.sin(math.pi * u) ** 1.3

    def _power_bell(p):
        """0 during upstroke, smooth 0->1->0 bell peaking mid-downstroke."""
        p %= 1.0
        if p >= asymmetry:
            return 0.0
        u = p / max(1e-6, asymmetry)
        return math.sin(math.pi * u) ** 1.2

    s_in = _stroke_wave(ph)
    s_mid = _stroke_wave(ph - wrist_lead * 0.55)
    s_out = _stroke_wave(ph - wrist_lead)
    rec = _recovery_bell(ph)
    pwr = _power_bell(ph)

    # Shoulder moves forward & down on power stroke, back & up on recovery (real avian figure-8 path)
    shoulder_roll = s_in * flap_amp
    shoulder_yaw = pwr * (flap_amp * 0.24) - rec * (flap_amp * 0.16)
    shoulder_pitch = rec * feather_twist - pwr * (feather_twist * 0.28)
    # Elbow stays extended during power stroke, tucks inward smoothly on recovery upstroke
    elbow_fold = rec * up_fold
    elbow_roll = (s_mid - s_in) * (flap_amp * 0.45) - pwr * (tip_flex * 0.25)
    # Outer hand/primaries trail the elbow and flex upward under downstroke air load
    wrist_flex = (s_out - s_mid) * (flap_amp * 0.55) + pwr * tip_flex - rec * (up_fold * 0.55)
    wrist_twist = rec * (feather_twist * 0.65) - pwr * (feather_twist * 0.22)
    primary_splay = pwr * 1.0 + (1.0 - rec) * 0.25
    # Body reacts slightly upward during downstroke push
    body_y = -s_in * body_heave * 0.6 + pwr * body_heave * 0.4
    body_pitch = pwr * 4.5 - rec * 3.0
    return {
        'stroke': s_in,
        'power': pwr,
        'recovery': rec,
        'shoulder_roll': shoulder_roll,
        'shoulder_yaw': shoulder_yaw,
        'shoulder_pitch': shoulder_pitch,
        'elbow_fold': elbow_fold,
        'elbow_roll': elbow_roll,
        'wrist_flex': wrist_flex,
        'wrist_twist': wrist_twist,
        'primary_splay': max(0.0, min(1.0, primary_splay)),
        'body_y': body_y,
        'body_pitch': body_pitch,
    }


def soar_bank(t, bank_deg=0.0, gust_amp=2.6, dihedral_deg=6.0, glide_sweep=6.0, tail_spread=0.45):
    """Live soaring / thermal-gliding pose evaluator: gentle asymmetric thermal micro-corrections in wingtips,
    subtle dihedral lift, and avian tail-fan rudder tilt matching `bank_deg` (+ = banking right)."""
    g1 = math.sin(2.0 * math.pi * t * 0.42) * 0.6 + math.sin(2.0 * math.pi * t * 1.07 + 0.8) * 0.4
    g2 = math.sin(2.0 * math.pi * t * 0.53 + 1.9) * 0.6 + math.sin(2.0 * math.pi * t * 1.31) * 0.4
    b_norm = max(-1.0, min(1.0, bank_deg / 35.0))
    return {
        'body_roll': bank_deg + g1 * (gust_amp * 0.35),
        'wing_l_roll': dihedral_deg + g1 * gust_amp - b_norm * 4.5,
        'wing_r_roll': dihedral_deg + g2 * gust_amp + b_norm * 4.5,
        'wing_l_tip_flex': 8.0 + g1 * (gust_amp * 1.2),
        'wing_r_tip_flex': 8.0 + g2 * (gust_amp * 1.2),
        'wing_sweep': glide_sweep + abs(b_norm) * 5.0,
        'tail_roll': -bank_deg * 0.48,
        'tail_yaw': b_norm * 10.0,
        'tail_pitch': -4.0 - abs(b_norm) * 5.0,
        'tail_spread': min(1.0, tail_spread + abs(b_norm) * 0.35),
    }


def head_stabilize(body_pitch, body_yaw, body_roll=0.0, neck_weights=(0.32, 0.33, 0.35), gain=0.92):
    """Distributes inertial counter-rotation across a bird's neck chain + head (e.g. neck_1, neck_2, head)
    so the eyes stay gimbal-locked on target while the body walks, heaves in flight, or sways on a branch."""
    total = sum(neck_weights) or 1.0
    out = []
    for w in neck_weights:
        f = -gain * (w / total)
        out.append([body_pitch * f, body_yaw * f, body_roll * f])
    return out


def bird_look(t, waypoints, snap_s=0.14):
    """Authentic avian saccadic gaze evaluator: crisp rapid turns between steady visual fixation holds.
    waypoints: list of (time_s, yaw_deg, pitch_deg, roll_tilt_deg, crest_01, brow_01) sorted by time_s.
    Returns (yaw, pitch, roll_tilt, crest_01, brow_01)."""
    if not waypoints:
        return (0.0, 0.0, 0.0, 0.0, 0.0)
    if t <= waypoints[0][0]:
        return tuple(waypoints[0][1:])
    for i in range(1, len(waypoints)):
        t_cur = waypoints[i][0]
        if t < t_cur:
            prev = waypoints[i - 1]
            # Stay locked on previous fixation until `snap_s` before the next waypoint, then saccade briskly!
            t_start = max(prev[0], t_cur - snap_s)
            if t <= t_start:
                return tuple(prev[1:])
            u = ease((t - t_start) / max(1e-6, t_cur - t_start))
            nxt = waypoints[i]
            return tuple(prev[k] + (nxt[k] - prev[k]) * u for k in range(1, len(prev)))
    return tuple(waypoints[-1][1:])


def biped_bird_gait(phase, duty=0.62, stride_len=10.0, lift_h=3.2, waddle_roll=6.5,
                    body_pitch_amp=4.0, head_bob_amp=2.2, cycle_s=0.9):
    """Parameterized 2-legged bird walk / raptor strut / ostrich run evaluator (Rule 5: shared method, unique numbers).
    duty < 0.5 produces real airborne sprint frames (e.g. Ostrich run); duty > 0.5 gives proud bipedal walk/strut.
    Includes natural lateral weight shift (`waddle_roll`) and classic bird head-bob (`head_dz`: hold then thrust)."""
    ph = phase % 1.0
    feet = {}
    planted_count = 0
    for key, off in (('l', 0.0), ('r', 0.5)):
        p = (ph + off) % 1.0
        sw, lf = stride(p, duty)
        planted = p < duty
        if planted:
            planted_count += 1
        feet[key] = {'swing': sw, 'dz': -sw * (stride_len * 0.5), 'lift': lf, 'dy': lf * lift_h, 'planted': planted}
    # Shift weight gently over the planted leg (left leg planted -> roll slightly toward +X left)
    l_support = 1.0 if feet['l']['planted'] else 0.0
    r_support = 1.0 if feet['r']['planted'] else 0.0
    body_roll = waddle_roll * math.sin(2.0 * math.pi * ph) * (0.65 + 0.35 * abs(l_support - r_support))
    # Two bobs per stride cycle (one per step)
    step_ph = (ph * 2.0) % 1.0
    body_y = (1.0 - math.cos(2.0 * math.pi * step_ph)) * (lift_h * 0.14)
    body_pitch = -math.sin(2.0 * math.pi * step_ph) * body_pitch_amp
    # Classic avian head-bob: holds steady backward relative to torso during stance, thrusts forward during swing
    if step_ph < 0.58:
        head_dz = (step_ph / 0.58 - 0.5) * head_bob_amp
    else:
        head_dz = (0.5 - ease((step_ph - 0.58) / 0.42)) * head_bob_amp
    return {
        'feet': feet,
        'body_y': body_y,
        'body_roll': body_roll,
        'body_pitch': body_pitch,
        'head_dz': head_dz,
        'airborne': planted_count == 0,
        'speed_px_s': stride_len / max(1e-6, duty * cycle_s),
    }


# --- feet over time ------------------------------------------------------------------------------------------------------
def stride(ph, duty):
    """One foot's step at phase ph (0 to 1): its swing (+1 forward, -1 back) and lift (0 to 1). Planted for the first
    duty share, going back evenly (so it stays put on the ground while the body goes on), then lifted and swung forward."""
    ph %= 1.0
    if ph < duty:
        return 1.0 - 2.0 * ph / duty, 0.0
    u = (ph - duty) / (1.0 - duty)
    return -1.0 + 2.0 * (0.5 - 0.5 * math.cos(math.pi * u)), math.sin(math.pi * u)


def foot_at(t, plan, lift, reach=False):
    """Where a foot's wrist or ankle is at time t on its plan (its first place, then its steps: lift time, land time,
    place), how far it is lifted (0 to 1) and how far the foot is turned toes up (degrees, a place's fourth value). A
    hind foot stepping up a face lifts first and reaches forward over it after; a forefoot reaching up (reach) goes
    forward and up together in one arc, the rise a little ahead, so it stays in front of its shoulder (rising first on
    the spot while the body went on, it ended up above and behind the shoulder, the elbow thrown up over the back).
    Places are (x, height, z) with z forward as negative (every maker's axes); a rise or drop over 2 units is a step."""
    at = list(plan[0][:3])
    pitch = plan[0][3] if len(plan[0]) > 3 else 0.0
    for t0, t1, to in plan[1:]:
        goes = to[3] if len(to) > 3 else 0.0
        if t <= t0:
            return at, 0.0, pitch
        if t < t1:
            f = (t - t0) / (t1 - t0)
            rise = to[1] - at[1]
            if rise < -2.0:                          # going down an edge: out over it first, then down (never into it)
                fy, fz = ease(max(0.0, (f - 0.3) / 0.7)), ease(min(1.0, f / 0.5))
            elif rise <= 2.0:
                fy = fz = ease(f)
            elif reach:
                fy, fz = ease(min(1.0, f / 0.65)), ease(f)
            else:
                fy, fz = ease(min(1.0, f / 0.6)), ease(max(0.0, (f - 0.35) / 0.65))
            arc = math.sin(math.pi * f)
            # toes turning up onto a face follow the reach forward (never into the face); toes coming off a face
            # flatten in the last of the rise, as the foot comes over the edge (not a hand waving above it)
            # going down, the toes turn down onto a face as the foot starts down it, and flatten as it nears the ground
            turn = ((ease(max(0.0, (fy - 0.6) / 0.4)) if goes < pitch else fz) if rise > 2.0
                    else (ease(min(1.0, 1.5 * fy)) if goes < pitch else ease(min(1.0, max(0.0, (fy - 0.2) / 0.6)))) if rise < -2.0
                    else ease(f))
            return ([at[0] + (to[0] - at[0]) * ease(f), at[1] + rise * fy + lift * arc, at[2] + (to[2] - at[2]) * fz],
                    arc, pitch + (goes - pitch) * turn)
        at, pitch = list(to[:3]), goes
    return at, 0.0, pitch


# --- chains following a path ---------------------------------------------------------------------------------------------
def follow_path(path, lengths):
    """A chain laid along a path: path is a line of points from the head back (where the head is now, then where it
    was; or any curve sampled finely), lengths the pieces from the front back. Each joint is placed ON the path exactly
    its piece's length (straight line) behind the joint before, so pieces never stretch and the body goes where its head
    went: places are eased along the path, never angles. Past the path's end the last direction carries on. Returns the
    joints, front first (len(lengths) + 1 points)."""
    pts = [list(p) for p in path]
    out = [pts[0]]
    i = 0                                            # the path's segment the last joint lies on (pts[i] to pts[i + 1])
    for L in lengths:
        c = out[-1]
        found = None
        while i < len(pts) - 1:
            a, b = pts[i], pts[i + 1]
            # where along a-b (0 to 1) the point lies L from c, past the joint's own place on it
            ab, ca = vsub(b, a), vsub(a, c)
            A = sum(x * x for x in ab)
            B = 2 * sum(x * y for x, y in zip(ab, ca))
            C = sum(x * x for x in ca) - L * L
            disc = B * B - 4 * A * C
            if A > 1e-12 and disc >= 0:
                s = (-B + math.sqrt(disc)) / (2 * A)
                if 0.0 <= s <= 1.0:
                    found = [a[k] + s * ab[k] for k in range(3)]
                    pts[i] = found                   # the next joint looks on from here
                    break
            i += 1
        if found is None:                            # off the end: straight on the last way
            a, b = pts[-2], pts[-1]
            d = unit(vsub(b, a)) if vlen(vsub(b, a)) > 1e-9 else [0.0, 0.0, 1.0]
            found = vadd(c, [x * L for x in d])
            pts.append(found)
            i = len(pts) - 2
        out.append(found)
    return out


def headings(joints):
    """Each piece's heading from front-first joints, as atan2(dx, dz) in degrees of the line from a joint to the one
    behind it (0 when the piece lies straight back along +z): for turning a chain's bones to lie along it."""
    return [math.degrees(math.atan2(b[0] - a[0], b[2] - a[2])) for a, b in zip(joints, joints[1:])]


def curve(fn, s0, s1, n=64):
    """A curve sampled finely for follow_path: fn(s) gives a point for s from s0 to s1 (front first)."""
    return [fn(s0 + (s1 - s0) * k / n) for k in range(n + 1)]


# --- serpenoid ground-track slither (legless family, 2026-11-29; first the African rock python) ----------------------
_SERP_CACHE = {}


def _serpenoid_table(alpha_deg, wavelength, samples=360):
    """Exact periodic Hirose serpenoid lookup over one full wavelength (heading theta(u) = alpha * sin(2*pi*u/lambda),
    advancing forward along -Z as arc-length u increases). Cached by (alpha_deg, wavelength, samples)."""
    key = (round(float(alpha_deg), 4), round(float(wavelength), 4), int(samples))
    if key in _SERP_CACHE:
        return _SERP_CACHE[key]
    alpha = math.radians(alpha_deg)
    du = wavelength / samples
    xs, zs = [0.0] * (samples + 1), [0.0] * (samples + 1)
    for i in range(samples):
        u_mid = (i + 0.5) * du
        th = alpha * math.sin(2.0 * math.pi * u_mid / wavelength)
        xs[i + 1] = xs[i] + math.sin(th) * du
        zs[i + 1] = zs[i] - math.cos(th) * du
    # Mean X over one full period is subtracted so the track centres symmetrically on x = 0
    x_mean = sum(xs[:-1]) / samples
    xs = [x - x_mean for x in xs]
    net_forward = -zs[-1]
    res = (xs, zs, net_forward, wavelength, samples)
    _SERP_CACHE[key] = res
    return res


def _serp_point(table, u):
    """Evaluates (x, z) on the infinite periodic serpenoid curve at any arc-length u."""
    xs, zs, net_fwd, lam, n = table
    k = math.floor(u / lam)
    f = (u - k * lam) / lam * n
    i = min(n - 1, max(0, int(f)))
    t = f - i
    return xs[i] + (xs[i + 1] - xs[i]) * t, zs[i] + (zs[i + 1] - zs[i]) * t - k * net_fwd


def serpenoid_slither(phase, chord_lengths, alpha_deg=40.0, wavelength=72.0):
    """Exact chord-matched Hirose serpenoid ground-track pose for a legless spine at gait phase in [0, 1).

    The body advances along a fixed periodic sinusoidal ground track without sideways skating: every trailing joint
    lies on the exact curve the lead joint just passed through, at its exact straight-line chord distance.

    Returns a dict:
      root_offset  [dx, 0.0, dz] lead-joint displacement in the moving treadmill frame (strictly periodic in phase)
      lead_yaw     world Y rotation (deg, GeckoLib convention: +Y turns +Z toward +X) of the first trailing segment
      local_yaws   parent-relative Y rotations [deg, ...] for segments 1..len(chord_lengths)-1
      world_yaws   world Y rotations [deg, ...] for all len(chord_lengths) trailing segments
      net_forward  exact forward progress (same units as wavelength) per full gait cycle (phase 0 -> 1)
      points       [(x, z), ...] joint positions in the treadmill frame, lead first
    """
    table = _serpenoid_table(alpha_deg, wavelength)
    net_fwd = table[2]
    u = phase * wavelength
    p0 = _serp_point(table, u)
    # Remove constant forward treadmill travel so the pose loops seamlessly around the entity box
    shift_z = net_fwd * phase
    pts = [(p0[0], p0[1] + shift_z)]
    for L in chord_lengths:
        lo, hi = u - L * 1.45, u - L * 0.995
        ax, az = pts[-1]
        for _ in range(18):
            mid = 0.5 * (lo + hi)
            mx, mz = _serp_point(table, mid)
            if math.hypot(mx - ax, (mz + shift_z) - az) > L:
                lo = mid
            else:
                hi = mid
        u = 0.5 * (lo + hi)
        px, pz = _serp_point(table, u)
        pts.append((px, pz + shift_z))
    world_yaws = [math.degrees(math.atan2(b[0] - a[0], b[1] - a[1])) for a, b in zip(pts, pts[1:])]
    local_yaws = [_wrap_deg(world_yaws[i] - world_yaws[i - 1]) for i in range(1, len(world_yaws))]
    return {
        'root_offset': [pts[0][0], 0.0, pts[0][1]],
        'lead_yaw': world_yaws[0] if world_yaws else 0.0,
        'local_yaws': local_yaws,
        'world_yaws': world_yaws,
        'net_forward': net_fwd,
        'points': pts,
    }


# --- per-clip fingerprints (K1) -------------------------------------------------------------------------------------------
def fingerprint(*parts, files=()):
    """A short fingerprint of what a clip is made from: any values (written as JSON) and the source files that make it
    (the maker and every tool of this folder it has imported, their DATA_FILES, this kit, model_parts), so a change
    to any of them makes a new one."""
    h = hashlib.sha1()
    for p in parts:
        h.update(json.dumps(p, sort_keys=True, default=repr).encode())
    # (review R12-28: every tools module loaded now counts, the maker and all it imports, not only this kit and
    # model_parts: a helper changed kept the old clips. A maker names the data files it reads in files.)
    tools = Path(__file__).resolve().parent
    loaded = sorted({Path(m.__file__).resolve() for m in list(sys.modules.values())
                     if getattr(m, '__file__', None) and Path(m.__file__).resolve().parent == tools})
    for f in sorted({Path(f).resolve() for f in files} | set(loaded) | {Path(__file__).resolve(), tools / 'model_parts.py'}):
        h.update(f.read_bytes())
    return h.hexdigest()[:16]


def cached(animal, name, key, build):
    """build() made only when its fingerprint (key, from fingerprint) is new; otherwise its last result read back
    (run-film/clip_cache/<animal>/<name>.json, never committed). The result must be plain JSON data."""
    path = CACHE / animal / f'{name}.json'
    try:
        held = json.loads(path.read_text(encoding='utf-8'))
        if held.get('key') == key:
            return held['made']
    except (OSError, ValueError):
        pass
    made = build()
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({'key': key, 'made': made}), encoding='utf-8')
    return made


# --- keyframe export helpers (Euler shortest-arc unwrap & RDP line thinning) ---------------------------------------------
def near_turn(a, b):
    """The Euler triple b written in the equivalent representation nearest to a (checking both direct +-360 deg wraps
    and the equivalent [x + 180, 180 - y, z + 180] triple, minimizing L1 angular distance)."""
    best = None
    for cand in (b, (b[0] + 180.0, 180.0 - b[1], b[2] + 180.0)):
        r = [x + 360.0 * round((y - x) / 360.0) for x, y in zip(cand, a)]
        d = sum(abs(x - y) for x, y in zip(r, a))
        if best is None or d < best[0] - 1e-6:
            best = (d, r)
    return best[1]


def unwrap_rotations(rows, start=(0.0, 0.0, 0.0)):
    """Unwrap a sequence of [rx, ry, rz] Euler triples along shortest arcs using near_turn.
    Pass start=None to keep rows[0] verbatim and unwrap subsequent frames relative to it."""
    if not rows:
        return []
    out = [list(rows[0]) if start is None else near_turn(start, rows[0])]
    for r in rows[1:]:
        out.append(near_turn(out[-1], r))
    return out


def thin_keyframes(rows, tol):
    """Ramer-Douglas-Peucker recursive line thinning over a sequence of vectors (or scalars), returning sorted kept
    indices [0, ..., n-1] so straight lines between kept keys stay within max deviation <= tol of every row."""
    n = len(rows)
    if n <= 2:
        return list(range(n))
    is_vec = isinstance(rows[0], (list, tuple))
    keep, stack = {0, n - 1}, [(0, n - 1)]
    while stack:
        a, b = stack.pop()
        worst, at = tol, None
        for k in range(a + 1, b):
            f = (k - a) / (b - a)
            if is_vec:
                d = max(abs(rows[k][i] - (rows[a][i] + (rows[b][i] - rows[a][i]) * f)) for i in range(len(rows[a])))
            else:
                d = abs(rows[k] - (rows[a] + (rows[b] - rows[a]) * f))
            if d > worst:
                worst, at = d, k
        if at is not None:
            keep.add(at)
            stack += [(a, at), (at, b)]
    return sorted(keep)


# --- a self-check: python tools/motion_kit.py (pieces keep their lengths, joints bend toward their poles) -------------------
if __name__ == '__main__':
    def near(a, b, eps=1e-6):
        return abs(a - b) < eps
    for lengths, kw in (([3.0, 4.0], {}), ([3.0, 4.0, 2.0], {'parallel': True}),
                        ([3.0, 4.0, 1.0, 1.0], {'ends': [[0, -1, 0], [0, 0, -1]]})):
        for target in ([0.0, -5.0, 0.0], [1.0, -6.0, -1.5], [0.0, -40.0, 0.0]):
            joints, miss = limb([0.0, 0.0, 0.0], lengths, target, [0.0, 0.0, -1.0], **kw)
            assert all(near(vlen(vsub(b, a)), L) for a, b, L in zip(joints, joints[1:], lengths)), (lengths, target)
            assert joints[1][2] <= 1e-9, ('the first joint bends toward its pole', lengths, target)
            assert miss > 0 or near(vlen(vsub(joints[-1], target)), 0.0), (lengths, target, miss)
    # a target nearer than the limb folds to: the pieces keep their lengths and the miss says so (R12-25)
    j, e, miss = two_bone([0.0, 0.0, 0.0], 3.0, 4.0, [0.0, -0.5, 0.0], [0.0, 0.0, -1.0])
    assert near(miss, 1.02 - 0.5), (j, e, miss)
    j, e, miss = two_bone([0.0, 0.0, 0.0], 4.0, 4.0, [0.0, 0.0, 0.0], [0.0, 0.0, -1.0])
    assert near(vlen(j), 4.0) and near(vlen(vsub(e, j)), 4.0) and miss > 0
    # a target exactly on the pole's line: no division by nothing, the pieces keep their lengths (R12-26; the joint
    # still changes side as the target crosses that line: easing it changes the monitor's approved clips)
    j, e, miss = two_bone([0.0, 0.0, 0.0], 4.0, 4.0, [0.0, 0.0, -6.0], [0.0, 0.0, -1.0])
    assert near(vlen(j), 4.0) and near(vlen(vsub(e, j)), 4.0), (j, e)
    pts = curve(lambda s: [2 * math.sin(s / 5), 0.0, s], 0.0, 40.0, 200)
    js = follow_path(pts, [4.0] * 6)
    assert all(near(vlen(vsub(b, a)), 4.0) for a, b in zip(js, js[1:]))
    assert near(stride(0.0, 0.6)[0], 1.0) and near(stride(0.6, 0.6)[1], 0.0)
    # Digitigrade 3-segment feline hind leg: exact lengths & knee bends forward (-Z), hock sits behind (+Z)
    for hock_deg in (0.0, 24.0, 62.0):
        dj, dmiss = digitigrade_leg([0.0, 14.0, 0.0], [6.5, 6.0, 4.0], [0.0, 0.5, -1.0], hock_deg=hock_deg)
        assert all(near(vlen(vsub(b, a)), L) for a, b, L in zip(dj, dj[1:], [6.5, 6.0, 4.0]))
        assert dmiss == 0.0 and dj[1][2] <= dj[2][2] + 1e-6
    # Quadruped rotary gallop has real airborne suspension frames
    gallop_phases = {'bl': 0.0, 'br': 0.12, 'fl': 0.45, 'fr': 0.58}
    air_frames = [quadruped_gait(k / 40.0, gallop_phases, 0.28, 22.0, 5.0, suspend_h=3.0, spine_flex=14.0)['airborne']
                  for k in range(40)]
    assert any(air_frames) and not all(air_frames), 'gallop must mix planted and airborne suspension frames'
    # Secondary lag smooths a wave and closes a loop cleanly
    wave = [math.sin(2.0 * math.pi * k / 24.0) * 10.0 for k in range(24)]
    lagged = secondary_lag(wave, 1 / 24.0, 0.12, loop=True)
    assert len(lagged) == len(wave) and abs(lagged[0] - lagged[-1]) < 3.0
    # Bird flight & intelligent avian motion checks
    w_down = wing_cycle(0.25)
    w_up = wing_cycle(0.78)
    assert w_down['power'] > 0.7 and w_down['elbow_fold'] == 0.0 and w_up['elbow_fold'] > 15.0
    sb = soar_bank(0.5, bank_deg=20.0)
    assert sb['tail_roll'] < 0.0 and sb['wing_r_roll'] > sb['wing_l_roll']
    hs = head_stabilize(12.0, -8.0, 4.0)
    assert abs(sum(r[0] for r in hs) + 12.0 * 0.92) < 1e-6
    bl = bird_look(0.5, [(0.0, 0.0, 0.0, 0.0, 0.0, 0.0), (1.0, 30.0, -5.0, 12.0, 0.8, 0.4)], snap_s=0.15)
    assert bl == (0.0, 0.0, 0.0, 0.0, 0.0)
    bl2 = bird_look(0.95, [(0.0, 0.0, 0.0, 0.0, 0.0, 0.0), (1.0, 30.0, -5.0, 12.0, 0.8, 0.4)], snap_s=0.15)
    assert 10.0 < bl2[0] < 30.0
    bg_walk = biped_bird_gait(0.25, duty=0.62)
    bg_run = [biped_bird_gait(k / 40.0, duty=0.38)['airborne'] for k in range(40)]
    assert not bg_walk['airborne'] and any(bg_run) and not all(bg_run)
    # Duet stage transforms: exact round-trip across yaws, sizes, drawn_ahead, and +-180 wrap
    for yaw in (0.0, 90.0, 180.0, -135.0, 37.5):
        for sz, da in ((1.0, 0.0), (0.55, -0.85), (1.0, -2.85)):
            pt = [3.2, 7.5, -11.4]
            w = stage_to_world((4.5, -12.0), yaw, pt, size=sz, drawn_ahead=da)
            back = world_to_stage((4.5, -12.0), yaw, w, size=sz, drawn_ahead=da)
            assert all(near(a, b, 1e-6) for a, b in zip(pt, back)), (yaw, sz, da, pt, back)
    note = stage_note(0.10, lambda t: (2.0 * t, -10.0 + 4.0 * t, 175.0 + 100.0 * t))
    parsed = parse_stage_note({"0": note})
    assert parsed is not None and parsed[0] == 'root' and len(parsed[1]) == 3
    sx, sz, sy = sample_stage(parsed[1], 0.075)
    assert near(sx, 0.15, 1e-3) and near(sz, -9.7, 1e-3) and near(_wrap_deg(sy - 182.5), 0.0, 1e-2)
    pinned = duet_foot_on_stage(lambda t: (0.0, -10.0 * t, 45.0 * t), 0.5, 0.0, [3.0, 0.0, -5.0])
    w_check = stage_to_world((0.0, -5.0), 22.5, pinned)
    w_orig = stage_to_world((0.0, 0.0), 0.0, [3.0, 0.0, -5.0])
    assert all(near(a, b, 1e-6) for a, b in zip(w_check, w_orig))
    assert near(surface_target([0.0, 5.0, 0.0], [0.0, 2.0, 0.0], 0.8)[1], 5.8, 1e-6)
    # Serpenoid ground-track slither: exact chord lengths & exact periodic loop seam (phase 0 == phase 1)
    chords = [4.2] * 20
    s0 = serpenoid_slither(0.0, chords, alpha_deg=42.0, wavelength=72.0)
    s1 = serpenoid_slither(1.0, chords, alpha_deg=42.0, wavelength=72.0)
    assert all(near(math.hypot(b[0] - a[0], b[1] - a[1]), 4.2, 1e-4)
               for a, b in zip(s0['points'], s0['points'][1:]))
    assert near(s0['root_offset'][0], s1['root_offset'][0], 1e-4)
    assert near(s0['root_offset'][2], s1['root_offset'][2], 1e-4)
    assert near(s0['lead_yaw'], s1['lead_yaw'], 1e-3)
    assert s0['net_forward'] > 50.0
    # Opt-in exact_fold=True: tucked limbs keep exact segment lengths while default exact_fold=False stays untouched
    for tgt, exp_miss in (([0.0, -0.5, 0.0], 1.02 - 0.5), ([0.0, 0.0, 0.0], 1.02)):
        jf, ef, mf = two_bone([0.0, 0.0, 0.0], 3.0, 4.0, tgt, [0.0, 0.0, -1.0], exact_fold=True)
        assert near(vlen(jf), 3.0) and near(vlen(vsub(ef, jf)), 4.0) and near(vlen(ef), 1.02) and near(mf, exp_miss), (tgt, jf, ef, mf)
    for lengths, tgt, kw in (([3.0, 4.0], [0.0, -0.3, 0.0], {}),
                             ([3.0, 4.0, 2.0], [0.0, -0.3, 0.0], {'parallel': True}),
                             ([3.0, 4.0, 1.0, 1.0], [0.0, -1.3, -1.0], {'ends': [[0, -1, 0], [0, 0, -1]]})):
        lj, lmiss = limb([0.0, 0.0, 0.0], lengths, tgt, [0.0, 0.0, -1.0], exact_fold=True, **kw)
        assert all(near(vlen(vsub(b, a)), L) for a, b, L in zip(lj, lj[1:], lengths)) and lmiss > 0.0, (lengths, lj, lmiss)
    # Keyframe export helpers: near_turn (+360 wrap & equivalent [x+180, 180-y, z+180]), unwrap_rotations, thin_keyframes
    assert near_turn([170.0, 0.0, 0.0], [-170.0, 0.0, 0.0]) == [190.0, 0.0, 0.0]
    assert near_turn([10.0, 80.0, 10.0], [-170.0, 100.0, -170.0]) == [10.0, 80.0, 10.0]
    unwrapped = unwrap_rotations([[170.0, 0.0, 0.0], [-170.0, 0.0, 0.0], [-150.0, 0.0, 0.0]])
    assert unwrapped == [[170.0, 0.0, 0.0], [190.0, 0.0, 0.0], [210.0, 0.0, 0.0]], unwrapped
    assert unwrap_rotations([[10.0, 80.0, 10.0], [-170.0, 100.0, -170.0]]) == [[10.0, 80.0, 10.0], [10.0, 80.0, 10.0]]
    assert unwrap_rotations([]) == []
    line_rows = [[float(k), -2.0 * k, 0.5 * k] for k in range(20)]
    assert thin_keyframes(line_rows, 1e-4) == [0, 19]
    arc_rows = [[math.sin(k / 10.0) * 30.0, math.cos(k / 10.0) * 15.0, float(k)] for k in range(41)]
    kept = thin_keyframes(arc_rows, 0.25)
    assert kept[0] == 0 and kept[-1] == 40 and len(kept) < len(arc_rows)
    for a_i, b_i in zip(kept, kept[1:]):
        for k in range(a_i + 1, b_i):
            f = (k - a_i) / (b_i - a_i)
            err = max(abs(arc_rows[k][c] - (arc_rows[a_i][c] + (arc_rows[b_i][c] - arc_rows[a_i][c]) * f)) for c in range(3))
            assert err <= 0.25 + 1e-9, (a_i, b_i, k, err)
    assert thin_keyframes([], 0.1) == [] and thin_keyframes([[1, 2, 3]], 0.1) == [0]
    print('motion_kit: limbs, exact_fold, digitigrade_leg, quadruped_gait, secondary_lag, wing_cycle, soar_bank, '
          'head_stabilize, bird_look, biped_bird_gait, duet stage, serpenoid_slither, keyframe helpers, path chain and stride all check out')
