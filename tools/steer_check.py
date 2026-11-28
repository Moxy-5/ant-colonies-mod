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

For each corner angle: a route straight on 3 reaches, a left corner of that angle, straight on 4 reaches, its points a
block apart, followed as Minecraft's navigation follows one (its next point taken once within 2 blocks, once a tick);
the walker walks it a game tick at a time at its gait's own speed (checks.walks). The walk clip plays at its own speed
with the walked curve added to its root (as clip_check.py adds a turn clip's arc), and on the steered walk its neck,
head and tail are bowed as the game draws them (the plan's turns.bow on the pieces no leg hangs from, eased over
Turns.Bowed's 0.25 s, at most the clip's tightest). Measured over the bend (from the first tick its heading turns to the
last): each planted foot's slide in the world as clip_check.py measures a turn's (px a tick: a middle over the feet
rule's line for a sliding foot, recording.SLIDE_PX, is said; one over VISIBLE, the turning bench's line for a slide the
eye catches at real speed, phase 3 step 4's deciding rule, is flagged), the bend's length, its top rate, how far the walk
strays from the route, and how deep the bowed tail goes into the trunk against the straight walk's own. The model is
drawn its drawn_ahead from the box the game turns (the lioness 2.85 px behind it), as the game draws it.

--clips: each turn clip's planted feet three ways: on its own arc note (as clip_check.py places it), handed to the box
tick by tick (the game's turn) with the model's origin on the box, and drawn its drawn_ahead from the box (the game's
drawing). The last is the game's own.

Said plainly: the route is the exact polyline, not the game's block grid (the grid's zigzags are smoothed by the same
reach in the game); the game's own steering, its feet and its look are proved only by a film of the turning bench.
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
ADVANCE_BLOCKS = 2.0      # Minecraft's navigation takes its next point once within 2 blocks of it (open ground)
TURNING = 0.1             # degrees a tick: a tick turning this much or more is in the bend
VISIBLE = 0.5             # px a tick: a planted foot's middle slide the eye catches at real speed (phase 3 step 4's rule)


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


# --- the route and the walk -------------------------------------------------------------------------------------------
class Route:
    """A route in the model's frame (px; forward -z, its left +x): straight on `before`, a left corner of `angle` degrees,
    straight on `after`; its points `step` apart, as a path's points are (a block)."""

    def __init__(self, angle, before, after, step):
        self.angle = angle
        a = math.radians(angle)
        corner = (0.0, -before)
        n0, n1 = max(1, round(before / step)), max(1, round(after / step))
        self.points = [(0.0, -before * k / n0) for k in range(1, n0 + 1)]
        self.points += [(corner[0] + math.sin(a) * after * k / n1, corner[1] - math.cos(a) * after * k / n1)
                        for k in range(1, n1 + 1)]
        self.segments = [((0.0, 0.0), self.points[0])] + list(zip(self.points, self.points[1:]))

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


def walk_route(route, v, reach, mode, max_turn, advance):
    """Walks the route a tick at a time (v px a tick): 'steer' by the game's rule now, 'pivot' as the move control did.
    Rows (t, x, z, heading) a tick, as an arc note's, and the ticks the move control turned it (steer: too tight)."""
    x = z = h = 0.0
    nxt, rows, fallback = 0, [(0.0, 0.0, 0.0, 0.0)], 0
    for k in range(1, 2000):
        while nxt < len(route.points) - 1 and math.hypot(route.points[nxt][0] - x, route.points[nxt][1] - z) < advance:
            nxt += 1
            break                                       # (once a tick, as Minecraft's)
        end = route.points[-1]
        if math.hypot(end[0] - x, end[1] - z) < 2 * v:
            break
        if mode == 'steer':
            ax, az, at_end = route.ahead(x, z, nxt, reach)
            chord = math.hypot(ax - x, az - z)
            off = wrap(heading_to(ax - x, az - z) - h)
            turn = steer_turn(off, chord, reach, v)
            if math.isnan(turn) and at_end:
                fallback += 1                           # (its route's end: the move control's, as before)
                turn = max(-max_turn, min(max_turn, off))
            elif math.isnan(turn):
                turn = tightest(off, reach, v)
        else:
            n = route.points[nxt]
            off = wrap(heading_to(n[0] - x, n[1] - z) - h)
            turn = max(-max_turn, min(max_turn, off))
        h += turn
        x += math.sin(math.radians(h)) * v
        z -= math.cos(math.radians(h)) * v
        rows.append((k / TICK, x, z, h))
    return rows, fallback


def at(rows, t):
    """(x, z, heading) at time t, between the ticks' rows."""
    if t <= 0:
        return rows[0][1:]
    k = min(len(rows) - 2, int(t * TICK))
    a, b = rows[k], rows[k + 1]
    f = min(1.0, max(0.0, (t - a[0]) * TICK))
    return tuple(p + (q - p) * f for p, q in zip(a[1:], b[1:]))


# --- the walk posed as the game draws it ------------------------------------------------------------------------------
def judge(animal, gait, rows, root, gains, sharpest, v, bow_on, ahead=0.0, own_arc=False):
    """The clip posed along the rows (the place and heading of the animal's box a tick: its model drawn `ahead` px
    toward its head from there, as the game draws it, and turned about it; the bow on its pieces when bow_on): each
    foot's slide while down in the bend (px a tick), and the tail's deepest in the trunk (px) in the bend and on the
    straight. own_arc: a turn clip's own arc note kept on its root (as clip_check.py places it), the rows not used."""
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
        sl = sorted(math.hypot(b[1][0] - a[1][0], b[1][2] - a[1][2]) * MOMENTS / TICK
                    for a, b in zip(track, track[1:]) if a[2][1] < 0.1 and b[2][1] < 0.1 and t0 <= a[0] <= t1)
        slides[key] = sl
    return slides, (t0, t1), tail_in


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


def run(animal_name, angles, gait='walk', say=print):
    """Each corner walked steered and pivoted; returns {angle: {'steer': ..., 'pivot': ...}} and whether all passed."""
    animal = cc.Animal(animal_name)
    plan = animal.plan_data
    turns = plan.get('turns') or {}
    g = turns.get(gait)
    if not g:
        raise SystemExit(f'{animal_name} has no turns for its {gait} (the plan\'s turns.{gait}): nothing is steered')
    first = next(iter(g['left']))
    turn_clip = lab.Clip(first, plan_roles(animal, first))
    root, arc = turn_clip.arc[0], [r[3] for r in turn_clip.arc[1]]
    v = animal.checks['walks'][gait] / TICK              # px a tick at size 1 (its clip at play speed 1)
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
        f'a tick ({sharpest:.3f} a px), so it steers for its route {reach:.1f} px on ({reach * animal.px:.2f} blocks)')
    say(f'  the bow drawn on a steered walk (degrees of each piece\'s own turn a degree-a-px of curve): '
        + ', '.join(f'{b} {k:+g}' for b, k in gains.items()) + f'; before, the move control turned it up to {max_turn:g} a tick')
    say(f'  planted feet in the world over each bend (px a tick while down: middle/top; "slides": a middle over the feet '
        f'rule\'s {SLIDE_PX:g}; FLAGGED: over {VISIBLE:g}, a slide the eye catches), the bend, its top rate, how far the '
        f'walk strays from the route, the tail\'s deepest in the trunk')
    results, ok = {}, True
    for angle in angles:
        route = Route(angle, 3 * reach, 4 * reach, 1.0 / animal.px)
        results[angle] = {}
        for mode in ('steer', 'pivot'):
            rows, fallback = walk_route(route, v, reach, mode, max_turn, advance)
            slides, (t0, t1), tail_in = judge(animal, gait, rows, root, gains, sharpest, v, mode == 'steer', ahead)
            rate = max(abs(b[3] - a[3]) for a, b in zip(rows, rows[1:]))
            stray = max(route.off_route(r[1], r[2]) for r in rows) * animal.px
            turned = rows[-1][3]
            feet = {k: (s[len(s) // 2], s[-1]) if s else (float('nan'), float('nan')) for k, s in slides.items()}
            flagged = [k for k, (mid, _) in feet.items() if not mid <= VISIBLE] if mode == 'steer' else []
            sliding = [k for k, (mid, _) in feet.items() if mid > SLIDE_PX]
            if mode == 'steer':
                deeper = tail_in['bend'] - max(tail_in['straight'], 0.0)
                if deeper > cc.BODIES_IN:
                    flagged.append('tail')
                ok &= not flagged
            results[angle][mode] = dict(feet=feet, bend=(t0, t1), rate=rate, stray=stray, turned=turned,
                                        fallback=fallback, tail=tail_in, flagged=flagged)
            name = 'steered' if mode == 'steer' else 'pivoted'
            say(f'  {angle:6g} degrees, {name}: bend {(t1 - t0) * TICK:4.0f} ticks, turned {turned:6.1f}, top '
                f'{rate:5.2f} a tick, strays {stray:4.2f} blocks'
                + (f', the move control {fallback} ticks at the route\'s end' if fallback else '')
                + (f', tail {tail_in["bend"]:.2f} px in (straight {tail_in["straight"]:.2f})' if mode == 'steer' and gains else ''))
            say('      ' + ', '.join(f'{animal.feet[k]} {mid:.3f}/{top:.3f}' for k, (mid, top) in feet.items())
                + (f'  (slides: {", ".join(animal.feet[k] for k in sliding)})' if sliding else '')
                + ('  FLAGGED: ' + ', '.join(flagged) if flagged else ''))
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
