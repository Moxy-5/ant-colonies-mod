"""The driver ants' clips for the game, made from the ten films and the swipe (docs/plans/driver-ants-game/README.md, part 2;
who stands where and why each clip plays: docs/plans/driver-ants-game/clips.md).

    python tools/driver_ant_clips.py [small|medium|soldier|queen|grub ...] [clip or pattern ...]     makes and writes the clips, all of them or these
    python tools/driver_ant_clips.py draft FOLDER       the ants' model files from another copy of the project, to check the clips with (never committed)
    python tools/driver_ant_clips.py checks [medium ...]     the "checks" part for her body plan

A film moves real points in space: every moment the feet are told where to stand and the legs are solved. A clip only turns bones. So a clip
here is a film's own pose function, read 60 times a second, and nothing is drawn anew:
  - what moves her whole body over the stage goes into the turn and the offset of her root bone, `body` (`Take`, its anchor is where the
    game must stand her), so her feet stay where the film has them;
  - turns are kept from jumping by a whole round, and keys that a straight line gives anyway are left out (TOL);
  - then the clip is played back as the game plays it and held against the film: feet, feeler tips and jaws (`fidelity`).

Sides: a clip's NAME says her own true side (turn_l, walk_lost_l1); the BONES in it have the names of the model files, where leg_l1 is her
right front leg (driver_ants.SIDE), as Ant.pose gives them. The body plans know it too. Lengths are each model's own units, so strides are too.
A walk's notes (stride, swap, speeds) and a turn's (turn, swap, reach) are read by the framework's AntAnimationController.
"""
import fnmatch
import json
import math
import multiprocessing
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
import driver_ants_baby as bb  # noqa: E402
import driver_ants_bite as bt  # noqa: E402
import driver_ants_digging as dg  # noqa: E402
import driver_ants_feeding as fd  # noqa: E402
import driver_ants_greeting as gr  # noqa: E402
import driver_ants_guard as gd  # noqa: E402
import driver_ants_hurt as hurt  # noqa: E402
import driver_ants_queen as dq  # noqa: E402
import driver_ants_standing as st  # noqa: E402
import driver_ants_swipe as sw  # noqa: E402
import driver_ants_walk as dw  # noqa: E402
import driver_ants_walks as ws  # noqa: E402

lab, smooth = da.lab, dw.smooth
ASSETS = da.cf.ROOT / 'savanna/src/main/resources/assets/antcolonies'
ANTS = ('small', 'medium', 'soldier')
TOL = {'rotation': .16, 'position': .006, 'scale': .0015}   # how far a left-out key may be from the line (degrees, units, times)
MAKERS = {}                                                  # clip name -> (for whom, how): filled by @clip


def clip(name, *who):
    def keep(f):
        MAKERS.update({(w, name): f for w in who or ANTS})
        return f
    return keep


# --- from a pose to a clip ----------------------------------------------------------------------------------------------
def near(e, last):
    """The same turn written so that it is nearest to the one before it."""
    x, y, z = e
    best = None
    for q in ((x, y, z), (x + 180, 180 - y, z + 180)):
        q = tuple(v + 360 * round((w - v) / 360) for v, w in zip(q, last))
        d = sum((v - w) ** 2 for v, w in zip(q, last))
        if best is None or d < best[0]:
            best = (d, q)
    return best[1]


class Take:
    """One ant through one stretch of a film: pose(t) gives her pose and may move her (at, yaw) over the stage; anchor: ((x, z), yaw)
    where the game stands her for the whole clip (None: the clip goes along with her, as a walk does; or a function of the film's time).
    rate: how much faster than the film; close: in the last so many seconds she goes back to how she began; only: the bones it may turn."""

    def __init__(self, ant, pose, length, loop=False, start=0.0, anchor=None, notes=(), fps=60, root='body', soft=0, rate=1.0, close=0.0, only=None, way=(0, 1)):
        self.ant, self.film, self.length, self.loop, self.start = ant, pose, length, loop, start
        self.anchor, self.notes, self.fps, self.root, self.soft = anchor, notes, fps, root, soft
        self.rate, self.close, self.only, self.way, self.first = rate, close, only, way, None

    def pose(self, t):
        p = self._pose(t)
        if self.close and t > self.length - self.close:
            self.first = self.first or self._pose(0.0)
            p = between(p, self.first, smooth((t - self.length + self.close) / self.close))
        return {b: v for b, v in p.items() if b.startswith(self.only)} if self.only else p

    def _pose(self, t):
        a, t = self.ant, self.start + t * self.rate
        p = self.film(t)
        if self.anchor is None:
            return p
        (x0, z0), yaw0 = self.anchor(t) if callable(self.anchor) else self.anchor
        r, pos, scl = p.get(self.root, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
        piv = a.pivot[self.root]
        back, turn = math.radians(-yaw0), da.rot((0, a.yaw - yaw0, 0))
        dx, dz = (a.at[0] - x0) / a.size, (a.at[1] - z0) / a.size
        d = (dx * math.cos(back) + dz * math.sin(back), a.lift / a.size, -dx * math.sin(back) + dz * math.cos(back))
        q = da.app(turn, [u + v for u, v in zip(piv, pos)])
        p = dict(p)
        p[self.root] = (da.euler(da.mul(turn, da.rot(r))), tuple(u + v - w for u, v, w in zip(d, q, piv)), scl)
        return p

    def clip(self):
        n = max(2, round(self.length * self.fps))
        times = [self.length * i / n for i in range(n + 1)]
        poses = [self.pose(t) for t in times]
        if self.loop:
            poses[-1] = {b: v for b, v in poses[0].items()}
        bones = {}
        for b in poses[0]:
            for c, (what, rest) in enumerate((('rotation', (0, 0, 0)), ('position', (0, 0, 0)), ('scale', (1, 1, 1)))):
                line = [tuple(p[b][c]) if b in p else rest for p in poses]
                if what == 'rotation':
                    for i in range(1, len(line)):
                        line[i] = near(line[i], line[i - 1])
                    for _ in range(self.soft):                  # very fast clips: no piece flips over within a key or two
                        line = [line[0]] + [tuple((u + 2 * v + w) / 4 for u, v, w in zip(*line[i - 1:i + 2])) for i in range(1, n)] + [line[-1]]
                    if self.loop and max(abs(u - v) for u, v in zip(line[0], line[-1])) > 1:
                        raise SystemExit(f'{self.ant.name}: {b} goes a whole round in a loop')
                tol = TOL[what]
                if all(max(abs(u - v) for u, v in zip(q, rest)) < tol / 4 for q in line):
                    continue
                kept = thin(times, line, tol)
                digits = 2 if what == 'rotation' else 4
                bones.setdefault(b, {})[what] = {f'{times[i]:.4f}'.rstrip('0').rstrip('.') or '0': {'vector': [round(v, digits) for v in line[i]]} for i in kept}
        out = {'loop': True} if self.loop else {'loop': 'hold_on_last_frame'}
        out['animation_length'] = round(self.length, 4)
        if self.notes:
            out['timeline'] = {('0' if i == 0 else f'{i / 1000:g}'): w for i, w in enumerate(self.notes)}
        out['bones'] = bones
        return out


def between(p, q, k):
    """From one pose to another, bone by bone."""
    out = {}
    for b in {**p, **q}:
        rest = ((0, 0, 0), (0, 0, 0), (1, 1, 1))
        u, v = p.get(b, rest), q.get(b, rest)
        v = (near(v[0], u[0]), *v[1:])
        out[b] = tuple(tuple(x + (y - x) * k for x, y in zip(m, n)) for m, n in zip(u, v))
    return out


def mirrored(p):
    """The same seen in a mirror: left does what right did."""
    out = {}
    for b, (r, o, c) in p.items():
        for x, y in (('_l', '_r'), ('_r', '_l')):
            if x + '_' in b or b.endswith(x) or any(b.startswith('leg' + x + n) for n in '123'):
                b = b.replace(x, y, 1)
                break
        out[b] = ((r[0], -r[1], -r[2]), (-o[0], o[1], o[2]), c)
    return out


def there(ant, film, t):
    """Where the film has her at t: an anchor."""
    film(t)
    return tuple(ant.at), ant.yaw


def thin(times, line, tol):
    """The keys a straight line between the others does not give already."""
    if all(max(abs(u - v) for u, v in zip(q, line[0])) < tol / 4 for q in line):
        return [0]
    keep, todo = {0, len(line) - 1}, [(0, len(line) - 1)]
    while todo:
        a, b = todo.pop()
        worst, at = tol, None
        for i in range(a + 1, b):
            k = (times[i] - times[a]) / (times[b] - times[a])
            d = max(abs(u + (v - u) * k - w) for u, v, w in zip(line[a], line[b], line[i]))
            if d > worst:
                worst, at = d, i
        if at is not None:
            keep.add(at)
            todo += [(a, at), (at, b)]
    return sorted(keep)


def marks(ant):
    """The points a clip must bring to the right place: feet, feeler tips, jaw tips."""
    m, out = ant.model, {}
    for b in m.bones:
        n = b['name']
        if n.endswith('_foot'):
            out[n] = tuple(b['pivot'])
        elif (n.startswith('antenna') and n.endswith('2')) or n.startswith('mandible') or n in ('terminal', 'gaster_back', 'head'):
            pts = [tuple(c['origin'][i] + c['size'][i] / 2 for i in range(3)) for c in b['cubes']] or [tuple(b['pivot'])]
            out[n] = max(pts, key=lambda q: math.dist(q, b['pivot']))
    return m, out


def fidelity(take, made):
    """How far the played clip is from the film, at the worst mark and moment (units), between the keys too."""
    m, pts = marks(take.ant)
    if take.only:
        return (0.0, 'the head only', 0.0)
    c = lab.Clip('x', made)
    worst = (0.0, '', 0.0)
    n = max(24, round(take.length * 41))
    for i in range(n):
        t = take.length * (i + .37) / n
        a, b = take.pose(t), c.pose(t)
        for k, p in pts.items():
            d = math.dist(m.world(k, p, a), m.world(k, p, b))
            if d > worst[0]:
                worst = (d, k, round(t, 3))
    return worst


def slide(take, made):
    """A walk or a turn: the most a foot that is down strays from its spot of the ground (units), and the fewest feet that are down."""
    note = {w.split()[0]: float(w.split()[1]) for w in made.get('timeline', {}).values()}
    if 'stride' not in note and 'turn' not in note:
        return None
    m, pts = marks(take.ant)
    c, n, most, few = lab.Clip('x', made), 160, 0.0, 6
    feet = {k: p for k, p in pts.items() if k.endswith('_foot')}
    where, up = {k: [] for k in feet}, {k: [] for k in feet}
    for i in range(n):
        t = made['animation_length'] * i / n
        pose, r = c.pose(t), math.radians(note.get('turn', 0) * i / n)
        for k, p in feet.items():
            x, y, z = m.world(k, p, pose)
            x, z = x + take.way[0] * note.get('stride', 0) * i / n, z - take.way[1] * note.get('stride', 0) * i / n
            where[k].append((x * math.cos(r) + z * math.sin(r), -x * math.sin(r) + z * math.cos(r)) if r else (x, z))
            up[k].append(y - p[1])
    for i in range(n):
        few = min(few, sum(up[k][i] < .06 for k in feet))
    for k in feet:
        spot = None
        for i in range(2 * n):                                  # twice round, so that a step over the loop's end is whole
            j = i % n
            if up[k][j] >= .03 or j == 0:
                spot = None
            elif spot is None:
                spot = where[k][j]
            else:
                most = max(most, math.dist(spot, where[k][j]))
    return most, few


# --- 1. walking ---------------------------------------------------------------------------------------------------------
SWAP = dw.DOWN / 2                                  # the moment one three stand in the middle of their step and the other three swing past them
SLOW = {'small': dict(period=.36, travel=3.9, lift=.85, heavy=.4), 'medium': dict(period=.56, travel=4.9, lift=1.1, heavy=.8),
        'soldier': dict(period=1.0, travel=4.4, lift=1.35, heavy=1.5)}
GAME = {'small': 84.0, 'medium': 67.0, 'soldier': 38.0}     # how fast each goes in the game when nothing hurries her (part 1's picks)


class Loop(ws.Mover):
    """The films' walk with an even beat on a straight line, so that one stride closes on itself."""
    turn_of = 0.0

    def __init__(self, ant, what='walk', **gait):
        super().__init__(ant, (0, 0, 0), [(0, what)], None, 6.0, **gait)
        self.period = (self.fast if what == 'hurry' else self.g)['period']

    def strides(self, t):
        return t / self.period

    def when(self, n):
        return n * self.period

    def at(self, line, t):
        if line in ('nod', 'lean', 'turned'):
            return 0.0
        return super().at(line, t)


class Spin(Loop):
    """Turning on the spot for ever: the film's turn at its middle."""

    def __init__(self, ant, degrees):
        self.degrees = degrees
        super().__init__(ant, 'walk')
        self.path = lambda t: (0.0, 0.0, degrees * t / self.period)

    def at(self, line, t):
        return {'spin': 1.0, 'v': 0.0, 'h': 0.0, 'amp': 1.0, 'nod': 0.0, 'lean': 0.0, 'turned': 0.0}[line] if line in ('spin', 'v', 'h', 'amp', 'nod', 'lean', 'turned') else super().at(line, t)


def speeds(name):
    """The speeds between which each walk plays (her own units a second): her usual going is `walk`, the user's "perfect" one."""
    v = GAME[name]
    return {'walk_slow': (0, .45 * v), 'walk': (.45 * v, 1.3 * v), 'walk_fast': (1.3 * v, 99999)}


def walk(name, gear):
    a = Act(name)
    m = Loop(a, 'hurry') if gear == 'walk_fast' else Loop(a, 'walk', **(SLOW[name] if gear == 'walk_slow' else {}))
    g = m.fast if gear == 'walk_fast' else m.g
    lo, hi = speeds(name)[gear]
    P = m.period
    return Take(a, lambda t: m.pose(t + 2 * P), P, True, fps=round(36 / P),
                notes=(f'stride {g["travel"]:.4f}', f'swap {SWAP:.4f}', f'speeds {lo:.2f} {hi:.2f}'))


for gear_ in ('walk_slow', 'walk', 'walk_fast'):
    clip(gear_)(lambda name, gear=gear_: walk(name, gear))


@clip('turn_r')
def turn_r(name, way=1):
    a = Act(name)
    deg = way * ws.WALKS[name].get('spin', ws.EXTRA['spin'])
    m = Spin(a, deg)
    P = m.period
    reach = max(math.hypot(a.tip[k][0], a.tip[k][2]) for k in da.LEGS) + m.g['clear']
    return Take(a, lambda t: m.pose(t + 2 * P), P, True, fps=round(36 / P), notes=(f'turn {deg:g}', f'swap {SWAP:.4f}', f'reach {reach:.2f}'))


clip('turn_l')(lambda name: turn_r(name, -1))


class Act(da.Ant):
    """The kit's ant whose walk can be changed on its way to the kit: change(kw) -> kw."""
    change = None

    def pose(self, **kw):
        return super().pose(**(self.change(kw) if self.change else kw))


# --- walking with legs gone ------------------------------------------------------------------------------------------------
def lost_combos():
    legs = ('l1', 'r1', 'l2', 'r2', 'l3', 'r3')                # the order of the game's LostLegs
    return [(a,) for a in legs] + [(a, b) for i, a in enumerate(legs) for b in legs[i + 1:]]


_GAITS = {}


def lost_gait(lost):
    if lost not in _GAITS:
        import matabele_anims as ma
        _GAITS[lost] = ma.lost_gait(lost)                       # when each leg steps, so that three (two with two gone) are always down
    return _GAITS[lost]


def lost_walk(name, lost):
    """The walk over the legs she has left: shorter steps, longer down, the stump held up, and where nobody holds her she sags a little
    towards the gap and catches herself (the film's limp, docs/plans/driver-ants-ten/hurt.md)."""
    a = Act(name)
    m = Loop(a, 'walk')
    g, P = lost_gait(lost), m.period * 1.25
    m.period = P
    duty = {k: g['middle_duty'] if k[1] == '2' else g['duty'] for k in g['phases']}
    travel = .95 * dw.DOWN * m.g['travel'] / max(duty.values())
    N = 72

    def down(k, u):
        return ((u - g['phases'][k]) % 1) < duty[k]

    def soft(f):                                                # a line over one stride, smoothed round the end
        raw = [f(i / N) for i in range(N)]
        w = [math.exp(-(j / 6.0) ** 2) for j in range(-14, 15)]
        out = [sum(raw[(i + j) % N] * v for j, v in zip(range(-14, 15), w)) / sum(w) for i in range(N)]

        def at(u):
            x = (u % 1) * N
            i = int(x) % N
            return out[i] + (out[(i + 1) % N] - out[i]) * (x - int(x))
        return at

    def lean(row):
        def f(u):
            on = [k for k in duty if down(k, u)]
            return sum(row(k) for k in on) / max(1, len(on))
        return soft(f)
    side, fore = lean(lambda k: 1 if k[0] == 'l' else -1), lean(lambda k: 2 - int(k[1]))
    few = soft(lambda u: 1 - sum(down(k, u) for k in duty) / 5)

    def change(kw):
        u = m.strides(change.t)
        feet = {}
        for k in da.LEGS:
            s = 1 if k[0] == 'l' else -1
            if k in lost:
                feet[k] = (-1.4 * s, 2.0, (.6, 0, -.6)[int(k[1]) - 1])       # what is left of it is held up
                continue
            d, q = duty[k], (u - g['phases'][k]) % 1
            if q <= d:
                f, up = travel * (d / 2 - q), 0.0
            else:
                v = (q - d) / (1 - d)
                f, up = travel * d * (smooth(v) - .5), m.g['lift'] * math.sin(math.pi * v) ** 1.3
            feet[k] = (s * m.g['wide'], up, f)
        kw = dict(kw, feet=feet)
        kw['up'] = kw.get('up', 0) - .15 - .7 * few(u)
        kw['roll'] = kw.get('roll', 0) * .5 - 4.5 * side(u)
        kw['pitch'] = kw.get('pitch', 0) + 3.2 * fore(u)
        c, h = kw['chest'], kw['head']
        kw['head'] = (h[0] + 3.0 * fore(u - .07), h[1], h[2] + 2.0 * side(u - .07))
        kw['chest'] = c
        return kw
    a.change = change

    def pose(t):
        change.t = t + 2 * P
        return m.pose(t + 2 * P)
    return Take(a, pose, P, True, fps=round(60 / P), notes=(f'stride {travel:.4f}', f'swap {lost_swap(m, g, duty):.4f}'))


def lost_swap(m, g, duty):
    """The moment of this walk whose steps look most like the healthy walk's at its own swap moment, and half a stride later."""
    def f(at, d, u):
        q = (u - at) % 1
        return .5 - q / d if q <= d else smooth((q - d) / (1 - d)) - .5
    best = min(range(200), key=lambda i: sum((f(g['phases'][k], duty[k], i / 200 + h) - f(-dw.TRIPOD[k] % 1, dw.DOWN, SWAP + h)) ** 2 for k in duty for h in (0, .5)))
    return best / 200


for lost_ in lost_combos():
    clip('walk_lost_' + '_'.join(lost_))(lambda name, lost=lost_: lost_walk(name, lost))


# --- 2. standing --------------------------------------------------------------------------------------------------------
def stand_take(name, words, length, loop=False):
    """words(t) -> (words, touches, feet), as in the film Standing around."""
    a = st.Stander(name)

    def pose(t):
        w, touch, feet = words(t)
        return a.stand(touch, feet, **w)
    return Take(a, pose, length, loop, fps=40)


@clip('idle')
def idle(name):
    r = st.Rest(name)
    return stand_take(name, r, r.seconds, True)


# --- 10. dying ---------------------------------------------------------------------------------------------------------
@clip('death')
def death(name, long=False):
    a = hurt.Hurt(name)
    f = hurt.Fall(a, dict(hurt.STAND), {}, held=0.0)
    if name == 'soldier':                                       # her long middle leg folds a little less suddenly
        f.fast = hurt.Track((0, 0.0), (.09, .48), (.17, .84), (.30, 1.20), (.47, hurt.LAND), (.64, 1.92), (.82, 2.5), (.93, 3.5), (1.0, 4.25))
    return Take(a, f.long if long else f.short, 4.4 if long else 1.0, soft=0 if long else 2)


clip('death_long')(lambda name: death(name, True))


# --- the queen ---------------------------------------------------------------------------------------------------------
class RoyalWalk(dq.QueenWalk):
    """The queen's walk, one stride for ever: her breathing belongs to the standing clips and is left out."""

    def __init__(self, degrees=0.0):
        self.turning = degrees
        P = dq.GAIT['period']
        path = (lambda t: (0.0, 0.0, degrees * t / P)) if degrees else (lambda t: (0.0, -dq.GAIT['travel'] * 2.5 * t / P, 0.0))
        super().__init__(dq.Queen('queen'), path, None, seconds=14.0)
        if degrees:
            self.lag = [.45 * v for v in self.lag]             # on the spot the belly swings after her, it does not follow a trail
            self._weigh()

    def strides(self, t):
        return t / self.period

    def when(self, n):
        return n * self.period

    def pose(self, t):
        f = min(max((t + 2) * dq.HZ, 0), len(self.springs) - 1.001)
        i, k = int(f), f - int(f)
        (s0, b0), (s1, b1) = self.springs[i], self.springs[i + 1]
        sink = dq.mix(b0, b1, k)
        self.a.more = dict(up=sink[0], slide=(0.0, sink[1]))
        self.a.spine, self.a.swell = [tuple(dq.mix(a, b, k)) for a, b in zip(s0, s1)], (1.0,) * 7
        self.t = t
        return dw.Walk.pose(self, t)


def royal(degrees=0.0):
    m = RoyalWalk(degrees)
    P, reach = m.period, max(math.hypot(m.a.tip[k][0], m.a.tip[k][2]) for k in da.LEGS)
    notes = (f'turn {degrees:g}', f'swap {SWAP:.4f}', f'reach {reach:.2f}') if degrees else (f'stride {dq.GAIT["travel"]:.4f}', f'swap {SWAP:.4f}', 'speeds 0 99999')
    return Take(m.a, lambda t: m.pose(t + 10 * P), P, True, fps=48, notes=notes)


clip('walk', 'queen')
MAKERS.update({('queen', 'walk'): lambda name: royal(), ('queen', 'turn_r'): lambda name: royal(14.0), ('queen', 'turn_l'): lambda name: royal(-14.0)})
clip('walk')(lambda name: walk(name, 'walk'))


class RoyalRest(dq.QueenWalk):
    """The queen lying at rest, ten seconds that close: four breaths, and her feelers going from spot to spot."""
    LONG, SPOTS = 10.0, 7

    def __init__(self):
        super().__init__(dq.Queen('queen'), lambda t: (0.0, 0.0, 0.0), lambda t: 0.0, seconds=14.0)
        self.end = self.springs[-1]

    def pose(self, t, more=None):
        spine, sink = [list(v) for v in self.end[0]], self.end[1]
        w = 2 * math.pi * t / 2.5
        breath = [.5 + .5 * math.sin(w - .75 * j) for j in range(7)]
        swell = [1 + .038 * b * (0 if j == 0 else .5 if j in (1, 6) else 1) for j, b in enumerate(breath)]
        self.a.more = dict(up=sink[0] + .05 * math.sin(w + .6), slide=(0.0, sink[1]), head=(1.6 * math.sin(w - .4), 3.0 * math.sin(2 * math.pi * 2 * t / self.LONG), 0))
        if more:
            self.a.more['up'] += more(t, spine, swell) or 0
        self.a.spine, self.a.swell = [tuple(s) for s in spine], swell
        self.t = t
        return dw.Walk.pose(self, 0.0)

    def _reach(self, p, s, goal, lead):
        hold, every, t = dq.about, self.LONG / self.SPOTS, self.t

        def about(_, seed, side, mid, spread, __):              # the film's feeling about, its spots coming round again
            u = t / every + .5 * seed
            n = math.floor(u)

            def spot(n):
                q = [math.sin(12.9898 * (n % self.SPOTS + 17 * seed) + 78.2 * i) * 43758.5453 % 1 for i in (1, 2)]
                return side * (mid[0] + spread[0] * (2 * q[0] - 1)), mid[1] + spread[1] * (2 * q[1] - 1)
            k = smooth((u - n - .45) / .55)
            x, f = dq.mix(spot(n), spot(n + 1), k)
            return x, .15 + 1.1 * math.sin(math.pi * k), -f
        dq.about = about
        try:
            super()._reach(p, s, goal, lead)
        finally:
            dq.about = hold


def queen_idle(name):
    m = RoyalRest()
    return Take(m.a, m.pose, m.LONG, True, fps=30)


def queen_death(name):
    """No film shows it. She lies already: the belly stops breathing and sags, her front end sinks and leans over, the legs draw in under
    her one after another, and one feeler is the last thing to go down."""
    m = RoyalRest()
    a = m.a
    T = hurt.Track
    gives = {'r1': (.10, .55), 'l2': (.20, .68), 'r3': (.28, .74), 'l1': (.38, .86), 'r2': (.45, .92), 'l3': (.50, .98)}
    up, roll, nose = T((0, 0.0), (.18, .22), (.62, -1.25), (.8, -1.15), (1.2, -1.15)), T((0, 0.0), (.25, -2.0), (.72, 11.0), (.86, 9.5), (1.2, 9.5)), T((0, 0.0), (.2, 6.0), (.66, -13.0), (.85, -11.0), (1.2, -11.0))
    droop = {'l': T((0, 0.0), (.55, 0.0), (.72, -.35), (.9, .55), (1.2, 1.0)), 'r': T((0, 0.0), (.2, -.25), (.55, 1.0), (1.2, 1.0))}

    def pose(t):
        t = min(t, 1.2)
        base = m.pose(0.0, lambda _, spine, swell: [swell.__setitem__(j, 1 + (swell[j] - 1) * (1 - smooth(t / .5))) for j in range(7)] and 0)
        more = dict(a.more)
        more['up'] += up(t)
        more['roll'] = roll(t)
        more['head'] = (more['head'][0] + nose(t), more['head'][1] + .5 * roll(t), 0)
        feet = {}
        for k, (u, v) in gives.items():
            w = smooth((t - u) / (v - u))
            s = 1 if k[0] == 'l' else -1
            home = m.feet[k]
            feet[k] = (home[0] - s * 2.3 * w, home[1] + (.35 * w + .9 * math.sin(math.pi * w)), home[2] + (-1.5, 0, 1.3)[int(k[1]) - 1] * w)
        a.more = more
        spine = [list(v) for v in a.spine]
        spine[0][2] -= .8 * roll(t)                             # the belly is too heavy to roll with her
        for j in range(1, 7):                                   # and lies on the ground, however low her front end is: the ground holds it up
            spine[j][0] += 5.0 * smooth(t / .5)
        a.spine = [tuple(v) for v in spine]
        p = a.pose(up=m.g['up'], chest=(m.g['chest'], 0, 0), head=(m.g['head'], 0, 0), waist=(0, 0, 0), belly=(0, 0, 0), feet=feet)
        for s in 'lr':
            f, w = da.SIDE[s], droop[s](t)
            for i, (hi, lo) in ((1, ((0, 0, 0), (-10, 0, 0))), (2, ((0, 0, 0), (-16, 0, 0)))):
                b = f'antenna_{f}_{i}'
                p[b] = (tuple(u - v * w for u, v in zip(base[b][0], lo)), (0, 0, 0), (1, 1, 1))
        return p
    return Take(a, pose, 1.2)


MAKERS.update({('queen', 'idle'): queen_idle, ('queen', 'death'): queen_death})


# --- the swipe dig ------------------------------------------------------------------------------------------------------
# The film is the medium worker's. A place in her frame is made to fit the others: (times this, and this much further forward).
FIT = {'small': (.82, 0.0), 'medium': (1.0, 0.0), 'soldier': (1.0, 2.6)}
JAWS = {'small': (0, 2.0, -7.39), 'medium': dg.GRIP, 'soldier': (0, 2.75, -11.35)}          # between the tips of her jaws, in the head's bone
PLACES = ('jaw', 'feel_l', 'feel_r')


def fitted(tracks, name):
    k, on = FIT[name]
    fit = lambda v: (v[0] * k, v[1] * k, v[2] * k + on)  # noqa: E731
    return {n: [(q[0], fit(q[1]), *q[2:]) if n in PLACES else q for q in keys] for n, keys in tracks.items()}


def worker(name, tracks, front=None, steps=None, extra=None):
    """A worker of the swipe film who stays on her spot, in this ant's size."""
    k = FIT[name][0]
    dg.GRIP = JAWS[name]
    front = {n: [(t, None if p is None else tuple(v * k for v in p), toe) for t, p, toe in keys] for n, keys in (front or {}).items()}
    steps = {n: [(a, b, tuple(v * k for v in to), high * k) for a, b, to, high in q] for n, q in (steps or {}).items()}
    return sw.Worker(name, (0.0, 0.0, 0.0), [], fitted(tracks, name), front, steps, extra, name)


BITE = .95                                          # as in the film: the bite comes .95 after she begins to feel the wall
QUICK = 1.2                                         # the small worker is this much quicker


@clip('dig', 'small', 'medium')
def dig(name):
    """Feel the wall, bite, strike by turns, come down. The cubes break 1.30 after the bite; the small one strikes less and quicker, for one cube."""
    sw.GIVE, sw.STROKES = (3, 8) if name == 'small' else (4, 11)
    sw.BREAK, sw.LAST = sw.contact(sw.GIVE), sw.contact(sw.STROKES - 1)
    sw.BOUTS = [(BITE, 1, 0.0)]
    tr, front, brace = sw.bout(BITE)
    end = BITE + sw.LAST + .68
    for k in tr:
        tr[k] = tr[k] + [(end, tr[k][0][1])]
    w = worker(name, tr, front, brace, sw.flurry)
    rate = QUICK if name == 'small' else 1.0
    return Take(w.a, w.pose, end / rate, True, rate=rate, close=.2, soft=1)


@clip('dig', 'soldier')
def dig_soldier(name):
    """No film shows it. She has no use for the swipe: she drives her long jaws in to the hilt, works them to and fro with her whole body, each
    time further, and throws her front half up: a chunk of four cubes cracks out and comes down in crumbs."""
    W, G, b = sw.W, sw.W + 2.3, 1.25
    pry = [(b + .42, 1, .55), (b + .84, -1, .8), (b + 1.28, 1, 1.0)]            # when each wrench is at its furthest, to which side, how hard
    up = b + 1.95                                   # it cracks out
    T = {'jaw': [(0, (0, 2.7, W - .9)), (.22, (.8, 3.2, W - .7)), (.52, (-.6, 2.6, W - .85)), (b - .26, (0, 2.7, W - 2.6)), (b, (0, 2.6, G), 1.6), (b + .16, (0, 2.6, G)), (up - .38, (0, 2.2, G - .15)),
                 (up - .04, (0, 2.0, G - .5)), (up + .14, (0, 6.2, W - 1.2), .6), (up + .42, (0, 5.4, W - 1.6)), (up + .95, (0, 3.2, W - 1.5)), (up + 1.75, (0, 2.7, W - .9))],
         'pitch': [(0, 1), (b - .26, 5), (b, -1, 1.6), (up - .3, -4), (up - .04, -5), (up + .14, 13, .6), (up + .42, 10), (up + .95, 1), (up + 1.75, 1)],
         'chest': [(0, 0), (b - .26, 3), (b, 0, 1.6), (up - .04, -4), (up + .14, 8, .6), (up + .42, 6), (up + .95, 0)],
         'head': [(0, (-4, 0, 0)), (.22, (1, 6, -2)), (.52, (-6, -5, 2)), (b - .26, (8, 0, 0)), (b, (-5, 0, 0), 1.6), (up - .3, (-9, 0, 0)), (up - .04, (-11, 0, 0)), (up + .14, (26, 0, 0), .6), (up + .42, (16, 0, 0)),
                  (up + .95, (-4, 0, 0)), (up + 1.75, (-4, 0, 0))],
         'roll': [(0, 0)],
         'waist': [(0, -2), (b - .26, 4), (b + .08, -8), (up - .04, 2), (up + .2, -17), (up + .5, -13), (up + 1.05, -2)],
         'belly': [(0, 4), (b, 2), (b + .1, 9), (up - .04, 12), (up + .24, -8), (up + .55, -4), (up + 1.1, 5), (up + 1.75, 4)],
         'jaws': [(0, 4), (.6, 4), (b - .24, 46), (b - .03, 44), (b + .08, 20), (up + .02, 20), (up + .16, 34, .6), (up + .5, 30), (up + 1.0, 4)],
         'feel_l': [(0, (3.4, 3.6, W - 2.4)), (.12, (3.4, 3.4, W - 2.2)), (.3, (3.0, 5.4, W - 3)), (.44, (3.1, 5.2, W - 2.3)), (b - .3, (5.0, 6.4, W - 5)), (b, sw.FOLD['l']), (up + .5, sw.FOLD['l']), (up + 1.0, (4.6, 5.6, W - 4)), (up + 1.75, (3.4, 3.6, W - 2.4))],
         'feel_r': [(0, (-3.2, 5.0, W - 3)), (.18, (-3.1, 4.4, W - 2.3)), (.36, (-3.6, 4.2, W - 3)), (.5, (-3.5, 3.0, W - 2.2)), (b - .24, (-5.0, 6.4, W - 5)), (b + .05, sw.FOLD['r']), (up + .56, sw.FOLD['r']), (up + 1.1, (-4.6, 5.4, W - 4)),
                    (up + 1.75, (-3.2, 5.0, W - 3))]}

    def lever(t):
        w = 0.0
        for at, side, hard in pry:
            u = (t - at) / .26
            if abs(u) < 1:
                w += side * hard * (.5 + .5 * math.cos(math.pi * u))
        strain = .06 * smooth((t - up + .36) / .2) * (t < up - .03) * math.sin(2 * math.pi * 11 * t)            # and holds her breath before it goes
        return {'head': (0, 9 * w, 17 * w), 'twist': -3.5 * w, 'roll': 6 * w, 'wag': -7 * w, 'jaw': (.5 * w, strain, -.12 * abs(w)), 'belly': 3 * abs(w)}
    steps = {'l3': [(b - .24, b - .10, (.7, 0, 1.6), .9), (up + 1.05, up + 1.2, (0, 0, 0), .9)], 'r3': [(b - .08, b + .06, (-.7, 0, 1.9), .9), (up + 1.2, up + 1.35, (0, 0, 0), .9)],
             'l2': [(b + .56, b + .70, (.6, 0, .9), .9), (up + 1.35, up + 1.5, (0, 0, 0), .9)], 'r2': [(b + .98, b + 1.12, (-.6, 0, .9), .9), (up + .9, up + 1.05, (0, 0, 0), .9)]}
    w = worker(name, T, None, steps, lever)
    return Take(w.a, w.pose, up + 1.8, True, close=.2)


@clip('dig_shake')
def dig_shake(name):
    """A clod has come down on her head: a still moment, one feeler goes up to it, and she shakes it off (it goes .67 after the start)."""
    w = sw.digger()
    T = {k: [q for q in v if sw.SHAKE - .53 <= q[0] <= sw.SHAKE + .5] or [(0, K_(v, sw.SHAKE))] for k, v in w.tracks.items()}
    if name == 'soldier':                           # her jaws are as long as her feelers: they stay outside them
        T['feel_l'] = [(t, (max(v[0], 3.4), *v[1:]), *r) for t, v, *r in T['feel_l']]
    slow = .74 if name == 'soldier' else 1.0        # her heavy head swings slower
    d = worker(name, T, None, None, lambda t: {k: tuple(slow * x for x in v) if isinstance(v, tuple) else slow * v for k, v in sw.shake(sw.SHAKE + (t - sw.SHAKE) * slow).items()})
    return Take(d.a, d.pose, 1.12 if slow == 1 else 1.3, start=sw.SHAKE - .50)


def K_(keys, t):
    return dg.K(keys, t)


class Sideways(Loop):
    """The walk to her side, her face to the wall: small steps, as the digger goes to the next column."""

    def __init__(self, ant, way):
        super().__init__(ant, 'walk')
        k = 2.9 * FIT[ant.name][0]
        self.reach_ = k
        self.path = lambda t: (way * k * ant.size * t / self.period, 0.0, 0.0)


@clip('side_l')
def side_l(name, way=1):
    m = Sideways(Act(name), way)
    P = m.period
    return Take(m.a, lambda t: m.pose(t + 2 * P), P, True, fps=round(36 / P), notes=(f'stride {m.reach_:.4f}', f'swap {SWAP:.4f}'), way=(way, 0))


clip('side_r')(lambda name: side_l(name, -1))


def carrier(name):
    """The film's carrier on her spot: what she does at the pile."""
    w = sw.carrier()
    return worker(name, w.tracks, w.front, w.steps)


@clip('load', 'small', 'medium')
def load(name):
    """Feel the pile, five hugs with the front feet, shut the jaws under it and lift. The load begins at .95 (a crumb), is whole at 2.3 and leaves the ground at 2.75."""
    w = carrier(name)
    return Take(w.a, w.pose, 3.45, start=4.0)


@clip('duck', 'small', 'medium')
def duck(name):
    """Crumbs come flying from the digger: down, feelers back, still, and one feeler comes forward first."""
    w = carrier(name)
    return Take(w.a, w.pose, 1.2, start=7.4)


HEAD = ('head', 'antenna', 'mandible')


class Laden(Loop):
    """The walk with a load: her head high, her feelers round it."""

    def _reach(self, p, s, goal, lead):
        w = 1 if s == 'l' else -1
        super()._reach(p, s, (goal[0] + 1.6 * w, goal[1] + 1.4, goal[2]), lead)


@clip('carry')
def carry(name):
    """The head's part of walking with a load: it plays over the walk, which gives the legs and the body."""
    a = Act(name)
    m = Laden(a, 'walk')
    a.change = lambda kw: dict(kw, head=(kw['head'][0] + 17.0, .6 * kw['head'][1], 0), jaws=25)
    P = m.period
    return Take(a, lambda t: m.pose(t + 2 * P), P, True, fps=round(60 / P), only=HEAD)


# --- the jaw pull: the rare dig, for hard soil ----------------------------------------------------------------------------
def puller(name):
    """The film's digger, her walls and places made to fit."""
    k, on = FIT[name]
    dg.GRIP, dg.W = JAWS[name], dg.DIST * k + on
    d = dg.Digger(da.Ant(name))
    d.tracks = fitted(dg.TRACKS, name)
    d.steps = {n: [(a, b, ('wall', to[1] * k, to[2] * k) if to[0] == 'wall' else tuple(v * k for v in to), high * k) for a, b, to, high in q] for n, q in d.steps.items()}
    if name != 'medium':
        tip = min(d.a.model.by['mandible_' + da.SIDE['l']]['cubes'], key=lambda c: c['origin'][2])
        d.end = tuple(tip['origin'][i] + tip['size'][i] / 2 for i in range(3))
    return d


@clip('pull', 'small', 'medium')
def pull(name):
    """Feel, bite (its jaws shut at 1.36), three pulls, and it gives at 3.42; she ends a step back with the crumb in her jaws."""
    d = puller(name)
    return Take(d.a, d.pose, 3.95, anchor=there(d.a, d.pose, 0.0))


@clip('drop')
def drop(name, wipe=False):
    """She lowers the load, opens her jaws (it goes at .65), looks up and feels it."""
    d = puller(name)
    if not wipe:
        for k, v in d.tracks.items():
            d.tracks[k] = [q for q in v if q[0] < 7.3]
        shut = 25 if name != 'soldier' else 20
        d.tracks['jaws'] = [(0, shut), (dg.OPEN, shut), (dg.OPEN + .13, 44, .7), (dg.OPEN + .5, 38), (dg.OPEN + .85, 2)]
    return Take(d.a, d.pose, 2.75 if wipe else 1.5, start=6.37 + dg.LATE[0], anchor=there(d.a, d.pose, 6.9))


@clip('drop_wipe', 'small', 'medium')
def drop_wipe(name):
    """The rare ending, for wet soil: the crumb sticks to her left jaw. A feeler touches it (1.1), one stroke of the foot (1.65), and the second takes it off (2.13)."""
    return drop(name, True)


# --- standing about -------------------------------------------------------------------------------------------------------
def spots(name, words):
    """A film's words with the places a feeler touches made to fit."""
    k, on = FIT[name]

    def f(t):
        w, touch, feet = words(t)
        return w, {s: (q[0], q[1] and (q[1][0] * (k if name != 'soldier' else 1.6), q[1][1], q[1][2] * k)) for s, q in touch.items()}, feet
    return f


@clip('look')
def look(name):
    """She feels about: the ground to her left, the air to her right, the ground before her."""
    t = stand_take(name, spots(name, st.feel), st.FEEL + .35, True)
    t.close = .4
    return t


@clip('groom_antenna_l')
def groom(name, side='l'):
    """The front foot of that side takes the feeler and draws it through; she tries it on the ground, stops, and does it once more."""
    t = stand_take(name, spots(name, st.clean), st.CLEAN)
    if side == 'r':
        film = t.film
        t.film = lambda u: mirrored(film(u))
    return t


clip('groom_antenna_r')(lambda name: groom(name, 'r'))


@clip('groom_antenna_both')
def groom_both(name):
    """The left one, then the right one."""
    a, b, L = groom(name), groom(name, 'r'), st.CLEAN - .15

    def pose(t):
        if t < L - .3:
            return a.film(t)
        k = smooth((t - L + .3) / .3)
        return between(a.film(min(t, st.CLEAN)), b.film(max(0.0, t - L)), k) if k < 1 else b.film(t - L)
    return Take(a.ant, pose, L + st.CLEAN, fps=40)


# --- meeting --------------------------------------------------------------------------------------------------------------
MEET = 1.5                                          # the films' second at which both have stopped and the feelers are about to find each other


@clip('greet', 'medium', 'small')
def greet(name):
    """The medium one asks with two touches, the small one answers with two, she asks once more. Both begin it at the same moment."""
    m = gr.meeting()
    a = m.w[name].a
    return Take(a, lambda t: m(t)[name], 2.45, start=MEET, anchor=there(a, m, 3.65))


@clip('greet_last', 'small')
def greet_last(name):
    """The last touch: one feeler on the tip of the other one's belly (at .3 to .7), and it stays out in the air a moment after she has gone."""
    m = gr.meeting()
    a = m.w[name].a
    return Take(a, lambda t: m(t)[name], 1.15, start=5.55, anchor=there(a, m, 6.1))


@clip('greet_pass')
def greet_pass(name):
    """The short one for a busy trail: over the walk, the head and the left feeler only. The touch is .35 to .44 after the start."""
    who = 'small' if name == 'small' else 'medium'
    m = gr.passing()
    w = m.w[who]
    if name == 'soldier':
        make, big = gr.Leaning, m.w['medium']
        w = gr.Meeter(make('soldier'), big.path, foot=big.foot)
        w.lean, w.feel, w.a.label = big.lean, {'l': [(q if q[2] != ('at', (3.3, 1.35, -4.6)) else (*q[:2], ('pose', (2, 34), (-10, 4)))) for q in big.feel['l']], 'r': []}, 'medium'
        m.w['medium'], m.actors[0] = w, w.a
    a = w.a

    def pose(t):
        p = m(t)[who]
        R = lambda bone: da.rot((0, 0, 0)) if bone is None else a._turn(bone, p)  # noqa: E731
        flat = da.rot((-w.g['chest'], 0, 0))                           # the walk's own chest: what the head will really sit on
        p = dict(p)
        p['head'] = (da.euler(da.mul(da.tr(flat), R('head'))), (0, 0, 0), (1, 1, 1))
        return p
    return Take(a, pose, .95, start=.95, only=HEAD)


# --- on guard ---------------------------------------------------------------------------------------------------------------
def guarding():
    g = gd.Guard()
    return g, there(g.a, g.pose, 0.0)


@clip('guard', 'soldier')
def guard(name):
    """She stands at her post, head low, each feeler looking about for itself."""
    a, w = da.Ant('soldier'), gd.Guard()

    def pose(t):                                    # the film before anything stirs, for ever
        f, tips = gd.feel(t)
        return a.pose(**w.kw(t % gd.LOOP if t % gd.LOOP < gd.STOP else (t % gd.LOOP) - gd.LOOP), feelers=f, tips=tips)
    return Take(a, pose, gd.LOOP, True)


@clip('guard_up', 'soldier')
def guard_up(name):
    """Both feelers stop dead, half a second of nothing, the front feet step apart, and she rears up, the jaws last (open at 2.0)."""
    g, at = guarding()
    return Take(g.a, g.pose, 2.35, start=gd.STOP - .05, anchor=at)


@clip('guard_hold', 'soldier')
def guard_hold(name):
    """Up, and quite still but for the breath in her back end."""
    g, at = guarding()
    calm = {'l2': (0, 0, 0)}

    def pose(t):
        kw = g.kw(5.4 + t)
        kw['feet'] = {**kw['feet'], **calm}
        f, tips = g.feelers(5.4 + t)
        return g.a.pose(**kw, feelers=f, tips=tips)
    return Take(g.a, pose, 1.8, True, anchor=at)


_CAST = []


def asked():
    if not _CAST:
        _CAST.extend(gd.cast()[:2])
    return _CAST


@clip('guard_ask', 'soldier')
def guard_ask(name):
    """Only her left feeler comes down, waits, and touches the little one's forehead twice (at 2.06 and 2.5); nothing else of her moves."""
    g, _ = asked()
    return Take(g.a, g.pose, 4.0, start=5.6, anchor=there(g.a, g.pose, 0.0))


@clip('guard_down', 'soldier')
def guard_down(name):
    """Jaws first, then the body, the head last with a small sink, the front feet home."""
    g, at = guarding()
    return Take(g.a, g.pose, 2.3, start=gd.DOWN - .35, anchor=at)


@clip('guard_asked', 'small')
def guard_asked(name):
    """The little one stretches up on four feet to the big feeler, is touched (at .56 and 1.0) and comes down to go on. Begun 1.5 after guard_ask."""
    _, b = asked()
    return Take(b.a, b.pose, 1.45, start=7.1, anchor=there(b.a, b.pose, 7.9))


# --- bite and hold ----------------------------------------------------------------------------------------------------------
def biter(name):
    return bt.scene(name)[1].__self__


CUTS = {'bite': ((1.12, 2.35), (.34, 1.05)), 'let_go': ((8.45, 10.45), (2.35, 3.6))}


def bite_cut(name, what):
    b = biter(name)
    t0, t1 = CUTS[what][name != 'soldier']
    return Take(b.a, b.pose, t1 - t0, start=t0, anchor=there(b.a, b.pose, 0.0))


@clip('bite')
def bite(name):
    """She gathers, lunges, and the jaws snap shut (soldier .78, the workers .46 after the start)."""
    return bite_cut(name, 'bite')


@clip('clamp_hold')
def clamp_hold(name):
    """She holds, with three uneven tugs, for as long as the other end pulls."""
    b = biter(name)
    s = {} if name == 'soldier' else {'settled': 1.6}
    return Take(b.a, lambda t: b.loop(t, **s)[b.a.label], bt.LOOP, True)


@clip('clamp_lifted', 'soldier')
def clamp_lifted(name):
    """All her weight on it, then it springs back and takes her front half off the ground; she treads the air, finds the ground foot by foot, and never opens her jaws."""
    b = biter(name)
    return Take(b.a, b.pose, 4.2, start=3.75, anchor=there(b.a, b.pose, 0.0))


@clip('let_go')
def let_go(name):
    """It pulls no more: she gives it back, opens (soldier .6, the workers .1 after the start) and turns her head away."""
    return bite_cut(name, 'let_go')


# --- hurt --------------------------------------------------------------------------------------------------------------------
@clip('flinch_l')
def flinch_l(name, mirror=False):
    """A blow from her left: down and away at once, feelers flat back, up again in half a second. Her feet stay."""
    a = hurt.Hurt(name)

    def pose(t):
        p = a.free_pose(hurt.with_flinch(dict(hurt.STAND), min(t, hurt.FLINCH - 1e-6)), {}, {})
        return mirrored(p) if mirror else p
    return Take(a, pose, hurt.FLINCH)


clip('flinch_r')(lambda name: flinch_l(name, True))


@clip('limp')
def limp(name):
    """Five legs, the left front one held up: she dips towards it each stride and catches herself."""
    a = hurt.Hurt(name)
    P, far = {'small': .56, 'medium': .70, 'soldier': 1.03}[name], 4.2 * FIT[name][0]
    path = lambda t: (0.0, -far * a.size * t / P, 0.0)  # noqa: E731
    beats = [i * P for i in range(12)]
    home = {k: (a.tip[k][0] * a.size, a.tip[k][2] * a.size) for k in da.LEGS}
    m = hurt.Limp(a, path, home, 0.0, beats)
    m.t0, m.t1 = -1e5, 1e5                          # she has limped for ever: half way between fresh and spent
    m.beats = [i * P for i in range(-2, 12)]
    thigh, shin = ((.74, .95, .16), (-.50, -.42, -.34)) if name == 'small' else hurt.HELD

    def pose(t):
        a.at, a.yaw = path(t)[:2], 0.0
        st_, swing = m.state(t)
        if name == 'small':                         # she stands lower: the sore foot must not come to the ground when she dips
            st_, swing = {**st_, 'up': (.5 * st_['up'][0],), 'turn': (.6 * st_['turn'][0], *st_['turn'][1:])}, .5 * swing
        return a.free_pose(st_, m.feet(t)[0], {'l1': (1.0, (thigh[0], thigh[1] - .05 * swing, thigh[2]), (shin[0] + .06 * swing, shin[1], shin[2] + .24 * swing), 0)})
    return Take(a, lambda t: pose(t + 5 * P), P, True, fps=round(48 / P), notes=(f'stride {far:.4f}', 'swap 0.2300'))


# --- a big load for two: grub or prey ------------------------------------------------------------------------------------------
GRUBS = ('grub', 'grub_mature', 'grub_hatchling')
TWO = {'medium': 'p1', 'small': 'p2'}


class Straight(bb.Scene):
    """The film's scene on a straight trail. alone: the leader drags it by herself, for ever."""

    def __init__(self, alone=False):
        self.load, self.alone = bb.grub(), alone
        self.trail = bb.trail_of(lambda s: 0.0)
        self.medium()
        self.sister()
        if alone:
            w = self.p1.words
            self.p1.words, self.p1.steps, self.p1.times = (lambda t: w(5.6)), [*self.p1.steps[:2], (4.30, 14.30, 24, 51.2, .3, .3)], {}
            y, f = self.neck_y(5.6), self.neck_f(5.6)
            self.neck_y, self.neck_f, self.lift = (lambda t: y), (lambda t: f), (lambda t: 0.0)

    def air1(self, t, i, side):
        return super().air1(4.6 if self.alone and t > 4.6 else t, i, side)

    def pose_at(self, t):
        if not self.alone:
            return super().pose_at(t)
        neck, g = self.grub(t)
        self.now = {'grub': g}
        self.now['medium'] = self.p1.pose(t, (neck, 1.0))
        return dict(self.now)


STRIDE2 = {False: (5.48 - .325) / 14, True: (10 - .3) / 24}
FAR2 = {False: 39.2 / 14, True: 51.2 / 24}


def two(name, a0, a1, kind=bb.Scene, stand=None):
    """A stretch of the film for the leader (medium), the sister (small) or the load (grub_mature: it rides on the leader's own place and heading)."""
    s = kind()
    lead = s.p1
    ant = s.load.a if name == 'grub_mature' else getattr(s, TWO[name]).a
    label = {'grub_mature': 'grub'}.get(name, name)
    film = lambda t: s.pose_at(t)[label]  # noqa: E731
    at = lead.path(stand or a0) if name == 'grub_mature' else getattr(s, TWO[name]).path(stand or a0)
    return Take(ant, film, a1 - a0, start=a0, anchor=(tuple(at[:2]), at[2]))


def two_walk(name, alone):
    s = Straight(alone)
    P, far = STRIDE2[alone], FAR2[alone]
    lead = s.p1
    if name == 'grub_mature':
        at = lambda t: ((lambda q: (tuple(q[:2]), q[2]))(lead.path(t)))  # noqa: E731
        return Take(s.load.a, lambda t: s.pose_at(t)['grub'], P, True, start=10.5, anchor=at, fps=round(36 / P))
    p = getattr(s, TWO[name])
    return Take(p.a, lambda t: s.pose_at(t)[name], P, True, start=10.5, fps=round(36 / P), notes=(f'stride {far / p.a.size:.4f}', f'swap {SWAP:.4f}'))


LIFTERS, PAIR = ('medium', 'grub_mature'), ('medium', 'small', 'grub_mature')
clip('lift', *LIFTERS)(lambda name: two(name, 2.35, 4.3, stand=2.6))             # she stands over it, takes it by the neck (.6), braces, and it comes up (1.1 to 1.65)
clip('walk_drag', *LIFTERS)(lambda name: two_walk(name, True))
clip('pair_start', *PAIR)(lambda name: two(name, 6.2, 8.85))                     # the sister has the end (.25) and lifts it (.55); two steps out of time (.8 and 1.75)
clip('walk_pair', *PAIR)(lambda name: two_walk(name, False))
clip('set_down', *PAIR)(lambda name: two(name, 1.0, 3.75, bb.SetDown, stand=2.0))        # the sister lets go at .75, the leader at 1.75, and feels it once


# --- the brood ----------------------------------------------------------------------------------------------------------------
_FED = []


def feeding():
    if not _FED:
        _FED.append(fd.Scene())
    return _FED[0]


def fed(who, a0, a1):
    s = feeding()
    a = s.nurse if who == 'nurse' else s.button
    s.moment(5.0)
    return Take(a, lambda t: s.moment(t)[who], a1 - a0, start=a0, anchor=(tuple(a.at), a.yaw))


clip('feed', 'small')(lambda name: fed('nurse', 2.2, 5.95))                      # finds her by touch (.25), holds the crumb out (1.15), lets go (2.15)
clip('feed_held', 'small')(lambda name: fed('nurse', 6.3, 10.6))                 # her right feeler is kept (.45), she pulls once (.85), waits, and it slides free (3.45)
clip('eat', 'grub')(lambda name: fed('button', 2.2, 6.3))
clip('hold_on', 'grub')(lambda name: fed('button', 6.3, 11.3))
clip('wake', 'grub')(lambda name: fed('button', -.3, 1.0))


def button(name, beg):
    """Lying on her side, or awake with her head up, searching: loops that close, made of the film's own words."""
    b, L = fd.Button(at=(0, 0), yaw=0), 4.2 if beg else 5.2
    w = lambda n, a=0.0: math.sin(2 * math.pi * (n * t_[0] / L) + a)  # noqa: E731
    t_ = [0.0]

    def pose(t):
        t_[0] = t
        swell = {f: 1 + .008 * w(2, -.5 * i) for i, f in enumerate(('fold_0', 'fold_1', 'fold_2', 'fold_3', 'fold_4'))}
        if beg:
            sway = 15 * w(3) + 4 * w(5)
            return b.lie(bend=13 + .55 * sway, lift=50 + 3 * w(2, 1), face=13, side=20, tail=22 + 4 * w(3, -.9), head=(9 + 2 * w(4), .65 * sway, -.4 * sway), swell=swell)
        k = w(3)
        return b.lie(bend=46 + 1.2 * k, lift=0, face=88, side=88 + .8 * k, tail=22 + 5 * k, head=(-8, .8 * k, 0), swell=swell)
    return Take(b, pose, L, True, fps=30)


def larva(name, beg):
    """The very small and the full-grown grub: on the belly, as they are made; breathing with a small wriggle, or the front end up and searching."""
    g, L = da.Grub(name), 4.2 if beg else 5.2
    k = {'grub_mature': 1.0, 'grub_hatchling': 1.3}[name]
    folds = sorted(b for b in g.pivot if b.startswith('fold_'))
    front, still = folds[:len(folds) // 2], ((0, 0, 0), (0, 0, 0), (1, 1, 1))

    def pose(t):
        w = lambda n, a=0.0: math.sin(2 * math.pi * n * t / L + a)  # noqa: E731
        if beg:
            p = g.pose(sway=k * (7 * w(3) + 2 * w(5)), head=(-(10 + 5 * w(2)), k * (9 * w(3, -.7)), 0))
            for i, f in enumerate(reversed(front)):
                up = (i + 1) ** 1.5 * .16 * (1 + .15 * w(2, 1))
                r, o, c = p.get(f, still)
                p[f] = (r, (o[0], o[1] + up, o[2]), c)
            r, o, c = p['head']
            p['head'] = (r, (o[0], o[1] + (len(front) + .6) ** 1.5 * .16 * (1 + .15 * w(2, 1)), o[2]), c)
        else:
            p = g.pose(sway=k * 2.2 * w(1) * (.6 + .4 * w(2)), head=(1.5 * w(2, .8), k * 2.5 * w(1, -.8), 0))
        for i, f in enumerate(folds):
            s = 1 + .012 * w(2, -.45 * i)
            p[f] = (*p.get(f, still)[:2], (s, s, 1.0))
        return p
    return Take(g, pose, L, True, fps=30)


for grub_ in GRUBS:
    MAKERS[grub_, 'idle'] = lambda name: button(name, False) if name == 'grub' else larva(name, False)
    MAKERS[grub_, 'beg'] = lambda name: button(name, True) if name == 'grub' else larva(name, True)


# --- the egg -------------------------------------------------------------------------------------------------------------------
LAY0, LAY1 = 3.7, 8.6                               # the film's seconds


def queen_lay(name):
    """The shiver, two waves from the waist to the tip, the tip goes down, the egg slides out along the shelf (1.8 to 2.55) and lies (2.75); she lifts her tail off it."""
    m = RoyalRest()
    dq.AWAY = 6.4                                   # nobody is waited for: the tail goes down again by itself
    return Take(m.a, lambda t: m.pose(t, lambda u, spine, swell: dq.laying(LAY0 + u, spine, swell)), LAY1 - LAY0)


MAKERS['queen', 'lay'] = queen_lay


@clip('egg_take', 'small')
def egg_take(name):
    """The nurse pats the egg, opens her jaws, does not take it, strokes it once more, and then takes it (at 2.75)."""
    _, pose_at, _ = dq.scene()
    w = pose_at.walks['nurse']
    return Take(w.a, lambda t: pose_at(t)['nurse'], 3.3, start=6.85, anchor=there(w.a, pose_at, 7.1))


# --- making them -------------------------------------------------------------------------------------------------------
def all_clips():
    return list(MAKERS)


def make(job):
    who, name = job
    take = MAKERS[job](who)
    made = take.clip()
    keys = sum(len(c) for b in made['bones'].values() for c in b.values())
    return who, name, made, fidelity(take, made), keys, slide(take, made)


def write(who, clips, fresh):
    path = ASSETS / f'animations/entity/driver_ant_{who}.animation.json'
    old = {} if fresh or not path.exists() else json.loads(path.read_text(encoding='utf-8'))['animations']
    old.update(clips)
    order = {n: i for i, (w, n) in enumerate(all_clips()) if w == who}
    rows = [f'  {json.dumps(n)}: {json.dumps(old[n], separators=(",", ":"))}' for n in sorted((n for n in old if n in order), key=order.get)]
    path.write_text('{\n "format_version": "1.8.0",\n "animations": {\n' + ',\n'.join(rows) + '\n }\n}\n', encoding='utf-8', newline='\n')
    return path


def checks(who):
    """The "checks" part of her body plan: what tools/clip_check.py must know about these clips (which feet are up on purpose)."""
    up = {} if who == 'queen' else {'walk_lost_' + '_'.join(c): list(c) for c in lost_combos()}
    return {'px': round(da.SIZE[who] / da.PER_BLOCK, 6), 'walk_clips': ['walk', 'walk_slow', 'walk_fast'], 'body_bones': ['thorax', 'head'], 'feet_parts': ['_foot'],
            'feet_free': ['death*'], 'tuck_ok': ['death*'], 'feet_up_ok': {**up, 'idle': ['r2', 'l3'], 'death*': '*', **{n: list(v) for n, v in AIR.items() if any(w == who and fnmatch.fnmatch(c, n) for w, c in all_clips())}}}


# clips in which feet leave the ground on purpose, by her true sides: a foot at a feeler, on the wall, against the load, or reared up
AIR = {'dig': ('l1', 'r1'), 'pull': ('l1', 'r1'), 'load': ('l1', 'r1'), 'drop_wipe': ('l1',), 'groom_antenna_l': ('l1',), 'groom_antenna_r': ('r1',), 'groom_antenna_both': ('l1', 'r1'),
       'guard_*': ('l1', 'r1'), 'clamp_lifted': ('l1', 'r1', 'l2', 'r2'), 'limp': ('l1',), 'egg_take': ('l1', 'r1', 'l2', 'r2', 'l3', 'r3')}


def draft(where):
    """Part 1's model files and body plans from its copy of the project, with the "checks" part put in: only to check the clips with, never committed from here."""
    for who in (*ANTS, 'queen'):
        n = f'driver_ant_{who}'
        for rel in (f'geo/entity/{n}.geo.json', f'body_plans/{n}.json', f'textures/entity/{n}.png'):
            data = (Path(where) / ASSETS.relative_to(da.cf.ROOT) / rel).read_bytes()
            if rel.startswith('body'):
                data = json.dumps({**json.loads(data), 'checks': checks(who)}, indent=1).encode('utf-8')
            (ASSETS / rel).write_bytes(data)
    print('never commit these')


def main(argv):
    if argv[:1] == ['draft']:
        return draft(argv[1])
    if argv[:1] == ['checks']:
        return print(json.dumps({w: checks(w) for w in argv[1:] or (*ANTS, 'queen')}, indent=1))
    who = [a for a in argv if a in (*ANTS, 'queen', *GRUBS)]
    pats = [a for a in argv if a not in who]
    jobs = [j for j in all_clips() if (not who or j[0] in who) and (not pats or any(fnmatch.fnmatch(j[1], p) for p in pats))]
    if not jobs:
        raise SystemExit('no such clip')
    done = {}
    with multiprocessing.Pool(min(6, len(jobs)), maxtasksperchild=1) as pool:
        for w, n, made, worst, keys, feet in pool.imap_unordered(make, jobs):
            done.setdefault(w, {})[n] = made
            print(f'{w:12}{n:22}{made["animation_length"]:6.2f} s {keys:6} keys   off the film by {worst[0]:.3f} at most ({worst[1]}, {worst[2]})'
                  + (f'   feet slide {feet[0]:.3f}, {feet[1]} down' if feet else '') + ('   LOOK' if worst[0] > .08 else ''), flush=True)
    for w, clips in done.items():
        print(write(w, clips, not pats).name)


if __name__ == '__main__':
    main(sys.argv[1:])
