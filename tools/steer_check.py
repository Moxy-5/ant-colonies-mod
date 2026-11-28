"""The steering check (the Motion Studio phase 3, part C step 5 part 3, 2026-11-28; framework Turns.steer): an animal's
gentle turns walked offline as the game steers them, its planted feet judged in the world, before any film.

  python tools/steer_check.py <animal> [--angles 22.5,45,60,90,120] [--gait walk] [--quiet]
  python tools/steer_check.py <animal> --clips      its turn clips' planted feet as the game turns and draws them

How the game steers (the Java this is the twin of; the self-test holds the two to the same numbers): a walk on its gait
is aimed at the point of its route `reach` on and turned along the curve that reaches it (pure pursuit: 2 sin(off) /
chord radians a block walked), `reach` read from its turn clip so the curve at its tightest (the point straight to one
side) is exactly as tight as the clip ever turns (Turns.steerReach); where the curve to the point would be tighter (at a
route's end, a route doubling back) the move control turns it as before. Before this, the move control pivoted the walk
toward its route's next point up to MAX_TURN degrees a tick (HeavyTurn): the tool walks that too, for comparison.

The review's R12-89 to R12-91 (2026-11-28): the route is kept up with where the walker is (Turns.keepUp: a point it has
passed dropped once a later stretch is nearer, so it never loops back round one), and a bend of the plan's turns.from
or more is a turn clip, the corner's own angle (at most the controller's TURN_MOST), started the tick its curve would
come out on the route's way on (Turns.bendOf; its heading handed till whole, then steered on).

For each corner angle: a route straight on 3 reaches, a left corner of that angle, straight on 4 reaches, its points a
block apart; the walker walks it a game tick at a time at its gait's own speed (checks.walks), as the game walks it and
as the old pivot did (its next point taken within 2 blocks). The walk clip plays at its own speed with the walked curve
added to its root (as clip_check.py adds a turn clip's arc), and on the game's walk its neck, head and tail are bowed as
the game draws them (the plan's turns.bow on the pieces no leg hangs from, eased over Turns.Bowed's 0.25 s, at most the
clip's tightest). Measured over the bend (from the first tick its heading turns to the last; a turn clip's own turn left
out, its feet being the clip's: --clips): each planted foot's slide in the world as clip_check.py measures a turn's (px a
tick: its middle, over the feet rule's recording.SLIDE_PX said; its worst game tick, the mean over a tick, over VISIBLE
flagged: one tick catches a pivot's pop, where a middle over the bend drowned it), the bend's length, its top rate, how
far the walk strays from the route, how deep the bowed tail goes into the trunk against the straight walk's own, and
each turn clip's angle and where it started. Then two routes the review found looping, flagged if walked LOOPS times
their length. The model is drawn its drawn_ahead from the box the game turns (the lioness 2.85 px behind it).

--clips: each turn clip's planted feet three ways: on its own arc note (as clip_check.py places it), handed to the box
tick by tick (the game's turn) with the model's origin on the box, and drawn its drawn_ahead from the box (the game's
drawing). The last is the game's own.

Said plainly: the route is the exact polyline, not the game's block grid (the grid's zigzags are smoothed by the same
reach in the game) and flat (a step down's few ticks in the air, which keep a turn, LionEntity.AIR_HOLD, are not
walked); Minecraft's own taking of a point (within half the body's width) is left out, Turns.keepUp taking it as
soon or sooner; the game's own steering, its feet and its look are proved only by a film of the turning bench.
"""
import math
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import anim_lab as lab  # noqa: E402
import clip_check as cc  # noqa: E402
from recording import SLIDE_PX  # noqa: E402

TICK = 20                 # game ticks a second
MOMENTS = 80              # moments a second the feet are judged at (clip_check.py's)
BOW_EASE = 0.25           # s: Turns.Bowed.EASE
STILL_PX = 0.05           # px a tick: Turns.Bowed.STILL_PX
ADVANCE_BLOCKS = 2.0      # the old pivot's route follower: its next point taken once within 2 blocks of it
TURNING = 0.1             # degrees a tick: a tick turning this much or more is in the bend
VISIBLE = 0.5             # px a tick: a planted foot's slide over one game tick the eye catches at real speed
LOOPS = 1.3               # a walk this many times its route's length (or more) has looped (the review's R12-91)
TURNS_JAVA = 'framework/src/main/java/com/antcolonies/entity/body/Turns.java'


# --- the Java's twins (framework entity/body/Turns) -------------------------------------------------------------------
def top_change(heading):
    """A turn clip's heading's top change a tick (degrees)."""
    return max((abs(b - a) for a, b in zip(heading, heading[1:])), default=0.0)


def steer_reach(heading, per_tick):
    """Turns.steerReach: how far on its route a walker steers for (the units of per_tick, what its gait goes a tick)."""
    most = top_change(heading)
    return float('nan') if most <= 0 or per_tick <= 0 else 2.0 * per_tick / math.radians(most)


def steer_turn(off, chord, reach, walked):
    """Turns.steerTurn: the turn (degrees, + left) toward a point off degrees off (+ left), chord away; NaN: too tight."""
    a = abs(off)
    sin = 1.0 if a >= 90.0 else math.sin(math.radians(a))
    if chord <= 0.0 or chord < reach * sin - 1e-9:
        return float('nan')
    turn = math.degrees(2.0 * sin / chord * max(0.0, walked))
    return math.copysign(min(turn, a), off)


def bow_gains(plan, carries_leg):
    """Turns.Bow.gains: each drawn piece's own turn a degree-a-px of curve, the pieces a leg hangs from kept straight."""
    look = {k: v for k, v in (plan.get('turns', {}).get('bow') or {}).items() if k != 'about'}
    chain, fore = plan.get('chain', []), plan.get('forebody')
    parent = {}
    if fore in chain:
        f = chain.index(fore)
        for i, c in enumerate(chain):
            if i != f:
                parent[c] = chain[i + 1] if i < f else chain[i - 1]
    out = {}
    for role, v in look.items():
        if carries_leg(role):
            continue
        up = parent.get(role)
        out[role] = v - (0.0 if up is None or carries_leg(up) else look.get(up, 0.0))
    return out


def tightest(off, reach, walked):
    """Turns.tightest: the tightest turn (degrees, + left) over walked: the turn clip's."""
    return math.copysign(min(math.degrees(2.0 / reach * max(0.0, walked)), abs(off)), off)


def wrap(a):
    return (a + 180.0) % 360.0 - 180.0


# --- the route read from where the walker is (Turns.keptUpTo, bendOf; the review's R12-90 and R12-91) -----------------
def to_stretch(x, z, a, b):
    """Turns.toStretch: how far (x, z) lies from the stretch a to b."""
    dx, dz = b[0] - a[0], b[1] - a[1]
    n = dx * dx + dz * dz
    u = 0.0 if n < 1e-12 else max(0.0, min(1.0, ((x - a[0]) * dx + (z - a[1]) * dz) / n))
    return math.hypot(x - a[0] - u * dx, z - a[1] - u * dz)


def kept_up_to(x, z, pts, nxt, look):
    """Turns.keptUpTo: the point a walker at (x, z) goes for next, from nxt: the end of the stretch of route nearest it,
    among the stretch into nxt (on a route's first point, the point itself) and those after it as far as look on."""
    if nxt < 0 or nxt >= len(pts) - 1:
        return nxt
    best = to_stretch(x, z, pts[nxt - 1], pts[nxt]) if nxt > 0 else math.hypot(x - pts[nxt][0], z - pts[nxt][1])
    at, along_ = nxt, 0.0
    j = nxt + 1
    while j < len(pts) and along_ <= look:
        along_ += math.hypot(pts[j][0] - pts[j - 1][0], pts[j][1] - pts[j - 1][1])
        d = to_stretch(x, z, pts[j - 1], pts[j])
        if d < best - 1e-6:
            best, at = d, j
        j += 1
    return at


def line_length(line):
    return sum(math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(line, line[1:]))


def point_at(line, s):
    """Turns.pointAt: the point s along a line, and whether it is the line's end."""
    left = max(0.0, s)
    for a, b in zip(line, line[1:]):
        d = math.hypot(b[0] - a[0], b[1] - a[1])
        if d >= left and d > 0.0:
            return a[0] + (b[0] - a[0]) * left / d, a[1] + (b[1] - a[1]) * left / d, False
        left -= d
    return line[-1][0], line[-1][1], True


def along(line, x, z):
    """Turns.along: how far along a line its nearest point to (x, z) lies."""
    best, at, gone = 1e18, 0.0, 0.0
    for a, b in zip(line, line[1:]):
        dx, dz = b[0] - a[0], b[1] - a[1]
        n = math.hypot(dx, dz)
        u = 0.0 if n < 1e-9 else max(0.0, min(1.0, ((x - a[0]) * dx + (z - a[1]) * dz) / (n * n)))
        d = math.hypot(x - a[0] - u * dx, z - a[1] - u * dz)
        if d < best:
            best, at = d, gone + u * n
        gone += n
    return at


def whole_at(clip):
    """Turns.wholeAt: the first clip tick a turn clip's heading is whole (within a hundredth of a degree)."""
    end = clip[-1]
    return next((i for i, h in enumerate(clip) if abs(h - end) <= 0.01), len(clip) - 1)


def turns_over(clip, per_tick):
    """Turns.turnsOver: how far a turn clip goes while it turns (to all but a hundredth)."""
    end = clip[-1]
    return next((i * per_tick for i, h in enumerate(clip) if abs(h) >= 0.99 * abs(end)), (len(clip) - 1) * per_tick)


def curve_end(x, z, h, angle, clip, per_tick, lead):
    """Turns.curveEnd: where a walker at (x, z) facing h (degrees, + left) is once a turn clip's turn of angle is
    whole: lead clip ticks straight, then turned by the clip's share a clip tick, per_tick a clip tick."""
    end = clip[-1]
    for t in range(1 - lead, whole_at(clip) + 1):
        share = 0.0 if t <= 0 or end == 0 else clip[t] / end
        hh = math.radians(h + angle * share)
        x += math.sin(hh) * per_tick
        z -= math.cos(hh) * per_tick
    return x, z


def bend_of(line, h, clip, per_tick, lead, most, leg):
    """Turns.bendOf: (the turn wanted, degrees + left; whether a turn clip started now comes out on the route's way on),
    or None: too little route to read. The way on is read over `leg` where the clip's curve would come out (two goes:
    first as far on as the clip takes to turn)."""
    s = min(turns_over(clip, per_tick), line_length(line))
    angle, a, b, end = 0.0, None, None, None
    for go in range(2):
        a, b = point_at(line, s), point_at(line, s + leg)
        dx, dz = b[0] - a[0], b[1] - a[1]
        if dx * dx + dz * dz < leg * leg / 16.0:
            return None                                     # (a quarter of the stretch, half a block, or less: the end)
        way = wrap(heading_to(dx, dz) - h)
        angle = math.copysign(min(abs(way), most), way)
        end = curve_end(line[0][0], line[0][1], h, angle, clip, per_tick, lead)
        if go == 0:
            s = along(line, *end)
    ux, uz = b[0] - a[0], b[1] - a[1]
    mine = ux * (line[0][1] - a[1]) - uz * (line[0][0] - a[0])
    its = ux * (end[1] - a[1]) - uz * (end[0] - a[0])
    return angle, mine * its <= 0.0


def java_number(path, name, what):
    """A number read from the Java (`static final ... NAME = 2.0`), never typed twice."""
    text = open(os.path.join(cc.PROJECT, path), encoding='utf-8').read()
    m = re.search(r'\b' + name + r'\s*=\s*([\d.]+)[FD]?\b', text)
    if not m:
        raise SystemExit(f'no {name} in {path}: {what} is unknown')
    return float(m.group(1))


# --- the route and the walk -------------------------------------------------------------------------------------------
class Route:
    """A route in the model's frame (px; forward -z, its left +x): straight on `before`, a left corner of `angle` degrees,
    straight on `after`; its points `step` apart, as a path's points are (a block)."""

    def __init__(self, angle, before, after, step):
        self.angle = angle
        a = math.radians(angle)
        corner = (0.0, -before)
        self.corner = corner
        n0, n1 = max(1, round(before / step)), max(1, round(after / step))
        self.points = [(0.0, -before * k / n0) for k in range(1, n0 + 1)]
        self.points += [(corner[0] + math.sin(a) * after * k / n1, corner[1] - math.cos(a) * after * k / n1)
                        for k in range(1, n1 + 1)]
        self.segments = [((0.0, 0.0), self.points[0])] + list(zip(self.points, self.points[1:]))

    @classmethod
    def through(cls, points):
        """A route through these points (the walker starting at (0, 0))."""
        r = cls.__new__(cls)
        r.angle, r.corner, r.points = None, None, list(points)
        r.segments = [((0.0, 0.0), r.points[0])] + list(zip(r.points, r.points[1:]))
        return r

    def length(self):
        return line_length([(0.0, 0.0)] + self.points)

    def ahead(self, x, z, nxt, reach):
        """Turns.ahead's twin: the point `reach` on along the route from (x, z) through point nxt onward, and whether it
        is the route's end."""
        px, pz, left = x, z, reach
        for n in self.points[nxt:]:
            d = math.hypot(n[0] - px, n[1] - pz)
            if d >= left:
                return px + (n[0] - px) * left / d, pz + (n[1] - pz) * left / d, False
            left -= d
            px, pz = n
        return self.points[-1][0], self.points[-1][1], True

    def off_route(self, x, z):
        """How far (px) a place lies from the route's line."""
        best = 1e9
        for (ax, az), (bx, bz) in self.segments:
            dx, dz = bx - ax, bz - az
            u = max(0.0, min(1.0, ((x - ax) * dx + (z - az) * dz) / (dx * dx + dz * dz)))
            best = min(best, math.hypot(x - ax - u * dx, z - az - u * dz))
        return best


def heading_to(dx, dz):
    """The heading (degrees, + left) of a way (dx, dz) in the model's frame (forward -z, left +x)."""
    return math.degrees(math.atan2(dx, -dz))


def walk_route(route, v, reach, mode, max_turn, advance, game=None):
    """Walks the route a tick at a time (v px a tick): 'game' by the game's rule now (its route kept up with where it
    is, Turns.keepUp; a sharp bend a turn clip's heading handed, fitted to the corner, Turns.bendOf, as LionEntity's
    handedHeading; the rest steered, Turns.steer), 'steer' the same with no turn clips (every bend steered), 'pivot' as
    the move control did before (its next point taken within `advance`, turned up to max_turn a tick toward it).
    game: the turn clips' numbers (arc, from, most, lead, length, room, leg). Rows (t, x, z, heading) a tick, as an arc
    note's; the ticks the move control turned it (too tight at the route's end); the turn clips started (start and
    turned ticks, angle, place)."""
    x = z = h = 0.0
    nxt, rows, fallback, clips, move = 0, [(0.0, 0.0, 0.0, 0.0)], 0, [], None
    whole = whole_at(game['arc']) if game else 0
    for k in range(1, 3000):
        if mode == 'pivot':
            if nxt < len(route.points) - 1 and math.hypot(route.points[nxt][0] - x, route.points[nxt][1] - z) < advance:
                nxt += 1                                # (once a tick)
        else:
            nxt = kept_up_to(x, z, route.points, nxt, reach)
        end = route.points[-1]
        if math.hypot(end[0] - x, end[1] - z) < 2 * v:
            break
        turn = None
        if mode == 'game':
            if move and move['t'] >= game['length']:
                move = None                             # (played out on every screen)
            if move is None:
                line = [(x, z)] + route.points[nxt:]
                if line_length(line) >= game['room']:
                    b = bend_of(line, h, game['arc'], v, game['lead'], game['most'], game['leg'])
                    if b and b[1] and abs(b[0]) >= game['from']:
                        move = dict(h0=h, angle=b[0], t=-game['lead'])
                        clips.append(dict(start=k, angle=b[0], at=(x, z), turned=None))
            if move:
                was = move['t'] >= whole
                move['t'] += 1
                if not was:                             # (handed till its heading is whole, that tick too)
                    t = move['t']
                    share = 0.0 if t <= 0 else (1.0 if t >= whole else game['arc'][t] / game['arc'][-1])
                    turn = move['h0'] + move['angle'] * share - h
                elif clips[-1]['turned'] is None:
                    clips[-1]['turned'] = k
        if turn is None and mode in ('steer', 'game'):
            ax, az, at_end = route.ahead(x, z, nxt, reach)
            chord = math.hypot(ax - x, az - z)
            off = wrap(heading_to(ax - x, az - z) - h)
            turn = steer_turn(off, chord, reach, v)
            if math.isnan(turn) and at_end:
                fallback += 1                           # (its route's end: the move control's, as before)
                turn = max(-max_turn, min(max_turn, off))
            elif math.isnan(turn):
                turn = tightest(off, reach, v)
        elif turn is None:
            n = route.points[nxt]
            off = wrap(heading_to(n[0] - x, n[1] - z) - h)
            turn = max(-max_turn, min(max_turn, off))
        h += turn
        x += math.sin(math.radians(h)) * v
        z -= math.cos(math.radians(h)) * v
        rows.append((k / TICK, x, z, h))
    return rows, fallback, clips


def at(rows, t):
    """(x, z, heading) at time t, between the ticks' rows."""
    if t <= 0:
        return rows[0][1:]
    k = min(len(rows) - 2, int(t * TICK))
    a, b = rows[k], rows[k + 1]
    f = min(1.0, max(0.0, (t - a[0]) * TICK))
    return tuple(p + (q - p) * f for p, q in zip(a[1:], b[1:]))


# --- the walk posed as the game draws it ------------------------------------------------------------------------------
def judge(animal, gait, rows, root, gains, sharpest, v, bow_on, ahead=0.0, own_arc=False, mask=(), timed=False):
    """The clip posed along the rows (the place and heading of the animal's box a tick: its model drawn `ahead` px
    toward its head from there, as the game draws it, and turned about it; the bow on its pieces when bow_on): each
    foot's slide while down in the bend (px a tick, sorted; timed: (time, slide) in time order), and the tail's deepest
    in the trunk (px) in the bend and on the straight. own_arc: a turn clip's own arc note kept on its root (as
    clip_check.py places it), the rows not used. mask: stretches of time (s) left out (a turn clip's own turn, whose
    feet are the clip's: --clips)."""
    pl = cc.Played(animal, gait)
    if not own_arc:
        pl.clip.arc = None                               # (the rows are the turn; a turn clip's own arc left out)
    foot_parts = {k: cc.lab_descendants(animal.model, f) for k, f in animal.feet.items()}
    body_bones = set(animal.checks.get('body_bones', []))
    tail_bones = [b for b in gains if b not in ('neck', 'head')]
    hs = [r[3] for r in rows]
    turning = [k for k in range(1, len(hs)) if abs(hs[k] - hs[k - 1]) >= TURNING]
    t0, t1 = ((turning[0] - 1) / TICK, (turning[-1] + 1) / TICK) if turning else (0.0, 0.0)
    tracks = {k: [] for k in animal.feet}
    curve, tail_in = 0.0, {'bend': -99.0, 'straight': -99.0}
    for m in range(round(rows[-1][0] * MOMENTS) + 1):
        t = m / MOMENTS
        x, z, h = at(rows, t)
        pose = pl.pose(t)                                # (the loop played on; its arc is ours)
        if bow_on and gains:
            # Turns.Bowed: the drawn turn a tick over the ground gone that tick, eased, at most the clip's tightest
            k = min(len(rows) - 1, max(1, int(t * TICK)))
            want = (rows[k][3] - rows[k - 1][3]) / v if v > STILL_PX else 0.0
            want = max(-sharpest, min(sharpest, want))
            curve += (want - curve) * (1.0 - math.exp(-1.0 / MOMENTS / BOW_EASE))
            for bone, gain in gains.items():
                rot, pos, scl = pose.get(bone, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
                pose[bone] = ((rot[0], rot[1] - gain * curve, rot[2]), pos, scl)   # (a left turn is - in the clip's Y)
        if not own_arc:
            # the model's origin drawn `ahead` along its heading from its box's place (forward is -z, its left +x)
            hr = math.radians(h)
            ox, oz = x + ahead * math.sin(hr), z - ahead * math.cos(hr)
            rot, pos, scl = pose.get(root, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
            pose[root] = ((rot[0], rot[1] - h, rot[2]), (pos[0] + ox, pos[1], pos[2] + oz), scl)
        posed = animal.model.posed(pose)
        now = {}
        for b, cs, _ in posed:
            now.setdefault(b, []).extend(cs)
        for key, parts in foot_parts.items():
            pts = [p for b in parts if b in now for p in now[b]]
            own = now.get(animal.feet[key], pts)
            if pts:
                low = min(pts, key=lambda p: p[1])
                tracks[key].append((t, (sum(p[0] for p in own) / len(own), low[1], sum(p[2] for p in own) / len(own)), low))
        if tail_bones and body_bones and m % 4 == 0:
            bodies = [cs[i:i + 8] for b, cs in now.items() if b in body_bones for i in range(0, len(cs), 8)]
            deep = max((cc.body_depth(p, bodies) for b in tail_bones for p in now.get(b, [])), default=-99.0)
            span = 'bend' if t0 <= t <= t1 else 'straight'
            tail_in[span] = max(tail_in[span], deep)
    slides = {}
    for key, track in tracks.items():
        sl = [(a[0], math.hypot(b[1][0] - a[1][0], b[1][2] - a[1][2]) * MOMENTS / TICK)
              for a, b in zip(track, track[1:]) if a[2][1] < 0.1 and b[2][1] < 0.1 and t0 <= a[0] <= t1
              and not any(m0 <= a[0] <= m1 for m0, m1 in mask)]
        slides[key] = sl if timed else sorted(s for _, s in sl)
    return slides, (t0, t1), tail_in


def worst_tick(timed):
    """A planted foot's worst game tick: its slide's mean over each tick it is down (px a tick), the largest (the
    review's R12-89: a middle over the whole bend drowned a pivot's few hard ticks in its straight walking, so the
    verdict passed feet sliding 6.5 px a tick; one tick's mean catches a pop, and a steady creep reads as itself)."""
    ticks = {}
    for t, s in timed:
        ticks.setdefault(int(t * TICK + 1e-9), []).append(s)
    return max((sum(v) / len(v) for v in ticks.values()), default=float('nan'))


def handed_rows(arc_rows, v, ahead):
    """The box's place and heading a tick as the game moves it through a turn clip: handed the clip's heading a tick,
    pushed on along it at its gait's speed (v px a tick), starting where its model's origin is the clip's first place
    (its box `ahead` px toward its head from the origin)."""
    h0 = arc_rows[0][3]
    x, z = arc_rows[0][1] - ahead * math.sin(math.radians(h0)), arc_rows[0][2] + ahead * math.cos(math.radians(h0))
    rows = [(0.0, x, z, h0)]
    for k in range(1, len(arc_rows)):
        h = arc_rows[k][3]
        x += math.sin(math.radians(h)) * v
        z -= math.cos(math.radians(h)) * v
        rows.append((arc_rows[k][0], x, z, h))
    return rows


def turn_clips(animal_name, gait='walk', say=print):
    """Each turn clip's planted feet in the world, three ways: on its own arc note (as clip_check.py places it), handed
    to the box tick by tick with the model's origin on the box (the game's turn, the draw-ahead left out), and as the
    game draws it (the model drawn its drawn_ahead from the box it turns about)."""
    animal = cc.Animal(animal_name)
    g = (animal.plan_data.get('turns') or {}).get(gait)
    v = animal.checks['walks'][gait] / TICK
    ahead = animal.drawn_ahead()
    say(f"{animal_name}: its turn clips' planted feet in the world (px a tick while down: middle/top), its model drawn "
        f'{ahead:+g} px ahead of the box the game turns')
    worst = {}
    for side in ('left', 'right'):
        for clip in g[side]:
            c = lab.Clip(clip, plan_roles(animal, clip))
            root, arc_rows = c.arc
            line = []
            for how, rows, d, own in (('its arc', arc_rows, 0.0, True),
                                      ('handed', handed_rows(arc_rows, v, 0.0), 0.0, False),
                                      ('drawn ahead', handed_rows(arc_rows, v, ahead), ahead, False)):
                rows = [(r[0], r[1], r[2], r[3]) for r in rows]
                slides, _, _ = judge(animal, clip, rows, root, {}, 0.0, v, False, d, own)
                mids = [s[len(s) // 2] for s in slides.values() if s]
                tops = [s[-1] for s in slides.values() if s]
                worst.setdefault(how, []).append(max(mids))
                line.append(f'{how} {min(mids):.3f} to {max(mids):.3f} (top {max(tops):.3f})')
            say(f'  {clip:22s} ' + '; '.join(line))
    return worst


def max_turn_of(animal):
    """The move control's turn a tick before (HeavyTurn's limit, the controller's MAX_TURN): read, never guessed."""
    src = animal.checks.get('controller')
    text = open(os.path.join(cc.PROJECT, src), encoding='utf-8').read() if src else ''
    m = re.search(r'\bMAX_TURN\s*=\s*([\d.]+)F?', text)
    if not m:
        raise SystemExit(f'{animal.name}: no MAX_TURN in its controller ({src}): the move control\'s turn is unknown')
    return float(m.group(1))


def game_numbers(animal, gait, v):
    """The turn clips' numbers as the game reads them: the first left clip's heading (every clip of a side turns alike),
    the plan's turns.from, and from the Java TURN_MOST and TURN_IN (the controller) and Turns.LEG; the turn's whole
    length (the longest clip of a side, its blend and two ticks, as LionEntity.startTurn); the room it needs."""
    g = animal.plan_data['turns'][gait]
    first = next(iter(g['left']))
    arc = [r[3] for r in lab.Clip(first, plan_roles(animal, first)).arc[1]]
    src = animal.checks.get('controller')
    lead = int(java_number(src, 'TURN_IN', "the blend into a turn clip"))
    longest = max(round(float(animal.data[c].get('animation_length', 0.0)) * TICK) for side in ('left', 'right')
                  for c in g[side])
    return dict(arc=arc, first=first, lead=lead, length=longest + lead + 2, room=(len(arc) - 1) * v,
                most=java_number(src, 'TURN_MOST', 'the most a turn clip turns'),
                leg=java_number(TURNS_JAVA, 'LEG', "the stretch a route's way on is read over") / animal.px,
                **{'from': float(animal.plan_data['turns']['from'])})


def run(animal_name, angles, gait='walk', say=print, walk_with=None):
    """Each corner walked as the game walks it (its route kept up, a sharp bend's turn clip fitted to the corner, the
    rest steered) and as the old pivot did; then two routes the review's R12-91 found looping (one starting beside the
    walker, a 2-block U-turn). The verdict: each planted foot's worst tick on the game's steered ticks (a turn clip's own
    turn left out: its feet are --clips') at most VISIBLE, the bowed tail no deeper in the trunk than straight, and no
    route walked LOOPS times its length. Returns {angle: {'game': ..., 'pivot': ...}} and whether all passed.
    walk_with: a stand-in for walk_route (the self-test's broken steering)."""
    walk = walk_with or walk_route
    animal = cc.Animal(animal_name)
    plan = animal.plan_data
    turns = plan.get('turns') or {}
    g = turns.get(gait)
    if not g:
        raise SystemExit(f'{animal_name} has no turns for its {gait} (the plan\'s turns.{gait}): nothing is steered')
    v = animal.checks['walks'][gait] / TICK              # px a tick at size 1 (its clip at play speed 1)
    game = game_numbers(animal, gait, v)
    arc, first = game['arc'], game['first']
    root = lab.Clip(first, plan_roles(animal, first)).arc[0]
    reach = steer_reach(arc, v)
    sharpest = top_change(arc) / v                       # degrees a px
    parents = {n: animal.model.by[n].get('parent') for n in animal.model.by}
    carriers = set()
    for chain in animal.legs.values():
        b = parents.get(chain[0])
        while b:
            carriers.add(b)
            b = parents.get(b)
    gains = bow_gains(plan, lambda role: role in carriers)
    max_turn = max_turn_of(animal)
    advance = ADVANCE_BLOCKS / animal.px
    ahead = animal.drawn_ahead()
    say(f'{animal_name}: its {gait} at {v:.3f} px a tick; its turn clip "{first}" turns at most {top_change(arc):.2f} degrees '
        f'a tick ({sharpest:.3f} a px), so it steers for its route {reach:.1f} px on ({reach * animal.px:.2f} blocks); a '
        f'bend of {game["from"]:g} degrees or more is a turn clip (at most {game["most"]:g}), started where its curve '
        f'comes out on the route')
    say(f'  the bow drawn on a steered walk (degrees of each piece\'s own turn a degree-a-px of curve): '
        + ', '.join(f'{b} {k:+g}' for b, k in gains.items()) + f'; before, the move control turned it up to {max_turn:g} a tick')
    say(f'  planted feet in the world over each bend (px a tick while down: middle/worst tick/top; "slides": a middle '
        f'over the feet rule\'s {SLIDE_PX:g}; FLAGGED: a worst tick over {VISIBLE:g}, a slide the eye catches), the bend, '
        f'its top rate, how far the walk strays from the route, the tail\'s deepest in the trunk; on the game\'s walk a '
        f'turn clip\'s own turn is left out (its feet: --clips)')
    results, ok = {}, True
    for angle in angles:
        route = Route(angle, 3 * reach, 4 * reach, 1.0 / animal.px)
        results[angle] = {}
        for mode in ('game', 'pivot'):
            rows, fallback, clips = walk(route, v, reach, mode, max_turn, advance, game)
            mask = [((c['start'] - 1) / TICK, (c['turned'] or len(rows)) / TICK) for c in clips]
            slides, (t0, t1), tail_in = judge(animal, gait, rows, root, gains, sharpest, v, mode == 'game', ahead,
                                              mask=mask, timed=True)
            rate = max(abs(b[3] - a[3]) for a, b in zip(rows, rows[1:]))
            stray = max(route.off_route(r[1], r[2]) for r in rows) * animal.px
            turned = rows[-1][3]
            feet = {}
            for k, s in slides.items():
                xs = sorted(x for _, x in s)
                feet[k] = (xs[len(xs) // 2], worst_tick(s), xs[-1]) if xs else (float('nan'),) * 3
            flagged = [k for k, (_, worst, _) in feet.items() if worst > VISIBLE] if mode == 'game' else []
            sliding = [k for k, (mid, _, _) in feet.items() if mid > SLIDE_PX]
            if mode == 'game':
                deeper = tail_in['bend'] - max(tail_in['straight'], 0.0)
                if deeper > cc.BODIES_IN:
                    flagged.append('tail')
                ok &= not flagged
            results[angle][mode] = dict(feet=feet, bend=(t0, t1), rate=rate, stray=stray, turned=turned,
                                        fallback=fallback, tail=tail_in, flagged=flagged, clips=clips)
            name = 'the game\'s' if mode == 'game' else 'pivoted'
            say(f'  {angle:6g} degrees, {name}: bend {(t1 - t0) * TICK:4.0f} ticks, turned {turned:6.1f}, top '
                f'{rate:5.2f} a tick, strays {stray:4.2f} blocks'
                + (f', the move control {fallback} ticks at the route\'s end' if fallback else '')
                + (f', tail {tail_in["bend"]:.2f} px in (straight {tail_in["straight"]:.2f})' if mode == 'game' and gains else ''))
            for c in clips:
                before = math.hypot(c['at'][0] - route.corner[0], c['at'][1] - route.corner[1]) * animal.px
                say(f'      a turn clip of {c["angle"]:.1f} degrees, started {before:.2f} blocks from the corner')
            say('      ' + ', '.join(f'{animal.feet[k]} {mid:.3f}/{worst:.3f}/{top:.3f}' for k, (mid, worst, top) in feet.items())
                + (f'  (slides: {", ".join(animal.feet[k] for k in sliding)})' if sliding else '')
                + ('  FLAGGED: ' + ', '.join(flagged) if flagged else ''))
    say('  routes the review found looping (R12-91), walked as the game walks them: the way walked against the route\'s')
    b = 1.0 / animal.px
    side = math.radians(-15.0)
    beside = [(-b, 0.0)] + [(-b + math.sin(side) * b * k, -math.cos(side) * b * k) for k in range(1, 13)]
    uturn = ([(0.0, -b * k) for k in range(1, 7)] + [(b, -6 * b), (2 * b, -6 * b)]
             + [(2 * b, -6 * b + b * k) for k in range(1, 7)])
    for name, pts in (('a new route whose first point is a block to its right', beside),
                      ('a U-turn two blocks wide', uturn)):
        route = Route.through(pts)
        rows, _, clips = walk(route, v, reach, 'game', max_turn, advance, game)
        walked = sum(math.hypot(b2[1] - a2[1], b2[2] - a2[2]) for a2, b2 in zip(rows, rows[1:]))
        ratio = walked / route.length()
        stray = max(route.off_route(r[1], r[2]) for r in rows) * animal.px
        loops = ratio >= LOOPS
        ok &= not loops
        results[name] = dict(ratio=ratio, stray=stray, clips=clips, loops=loops)
        say(f'    {name}: {ratio:.2f} times its length, strays {stray:.2f} blocks, {len(clips)} turn clip(s)'
            + (f' ({", ".join(f"{c["angle"]:.0f}" for c in clips)} degrees)' if clips else '')
            + (f'  FLAGGED: over {LOOPS:g} times, a loop' if loops else ''))
    say('  ' + ('passed' if ok else 'FLAGGED'))
    return results, ok


def plan_roles(animal, clip):
    plan = animal.model.plan
    data = animal.data[clip]
    return plan.clip_to_roles(data) if plan else data


def main(argv):
    if not argv or argv[0] in ('-h', '--help'):
        print(__doc__)
        return 0
    angles, gait, quiet = [22.5, 45.0, 60.0, 90.0, 120.0], 'walk', False
    name, i = argv[0], 1
    while i < len(argv):
        if argv[i] == '--angles':
            angles = [float(a) for a in argv[i + 1].split(',')]
            i += 2
        elif argv[i] == '--gait':
            gait = argv[i + 1]
            i += 2
        elif argv[i] == '--clips':
            turn_clips(name, gait)
            return 0
        elif argv[i] == '--quiet':
            quiet = True
            i += 1
        else:
            raise SystemExit(f'steer_check.py: what is "{argv[i]}"? (python tools/steer_check.py --help)')
    _, ok = run(name, angles, gait, (lambda *_: None) if quiet else print)
    return 0 if ok else 1


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
