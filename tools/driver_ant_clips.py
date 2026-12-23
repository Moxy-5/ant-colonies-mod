"""The driver ants' clips for the game, made from the ten films and the swipe (docs/plans/driver-ants-game/README.md, part 2;
who stands where and why each clip plays: docs/plans/driver-ants-game/clips.md).

    python tools/driver_ant_clips.py [small|medium|soldier|queen|grub ...] [clip or pattern ...]     makes and writes the clips, all of them or these
    python tools/driver_ant_clips.py draft       stand-in model files, only to check the clips with before the real ones are there (never committed)
    python tools/driver_ant_clips.py checks [medium ...]     the "checks" part for her body plan

A film moves real points in space: every moment the feet are told where to stand and the legs are solved. A clip only turns bones. So a clip
here is a film's own pose function, read 60 times a second, and nothing is drawn anew:
  - what moves her whole body over the stage goes into the turn and the offset of her root bone, `body` (`Take`, its anchor is where the
    game must stand her), so her feet stay where the film has them;
  - turns are kept from jumping by a whole round, and keys that a straight line gives anyway are left out (TOL);
  - then the clip is played back as the game plays it and held against the film: feet, feeler tips and jaws (`fidelity`).

Names are TRUE sides (leg_l1 is her own left front leg, at +x, as the Matabele's). Astra's files, and driver_ants.py, have them the other
way round; `named` turns them, here and nowhere else. Lengths are each model's own units, so strides are too.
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
import driver_ants_hurt as hurt  # noqa: E402
import driver_ants_queen as dq  # noqa: E402
import driver_ants_standing as st  # noqa: E402
import driver_ants_walk as dw  # noqa: E402
import driver_ants_walks as ws  # noqa: E402

lab, smooth = da.lab, dw.smooth
ASSETS = da.cf.ROOT / 'savanna/src/main/resources/assets/antcolonies'
ANTS = ('small', 'medium', 'soldier')
TOL = {'rotation': .16, 'position': .006, 'scale': .0015}   # how far a left-out key may be from the line (degrees, units, times)
MAKERS = {}                                                  # clip name -> (for whom, how): filled by @clip


def clip(name, *who):
    def keep(f):
        MAKERS[name] = (who or ANTS, f)
        return f
    return keep


# --- from a pose to a clip ----------------------------------------------------------------------------------------------
def other(bone):
    """The bone's name with its true side."""
    for a, b in (('_l_', '_r_'), ('_l1', '_r1'), ('_l2', '_r2'), ('_l3', '_r3')):
        if a in bone:
            return bone.replace(a, b)
        if b in bone:
            return bone.replace(b, a)
    return bone[:-1] + {'l': 'r', 'r': 'l'}[bone[-1]] if bone in ('mandible_l', 'mandible_r') else bone


def named(pose):
    return {other(b): v for b, v in pose.items()}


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
    where the game stands her for the whole clip (None: the clip goes along with her, as a walk does)."""

    def __init__(self, ant, pose, length, loop=False, start=0.0, anchor=None, notes=(), fps=60, root='body', soft=0):
        self.ant, self.film, self.length, self.loop, self.start = ant, pose, length, loop, start
        self.anchor, self.notes, self.fps, self.root, self.soft = anchor, notes, fps, root, soft

    def pose(self, t):
        a = self.ant
        p = self.film(self.start + t)
        if self.anchor is None:
            return named(p)
        (x0, z0), yaw0 = self.anchor
        r, pos, scl = p.get(self.root, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
        piv = a.pivot[self.root]
        back, turn = math.radians(-yaw0), da.rot((0, a.yaw - yaw0, 0))
        dx, dz = (a.at[0] - x0) / a.size, (a.at[1] - z0) / a.size
        d = (dx * math.cos(back) + dz * math.sin(back), a.lift / a.size, -dx * math.sin(back) + dz * math.cos(back))
        q = da.app(turn, [u + v for u, v in zip(piv, pos)])
        p = dict(p)
        p[self.root] = (da.euler(da.mul(turn, da.rot(r))), tuple(u + v - w for u, v, w in zip(d, q, piv)), scl)
        return named(p)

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


_MODELS = {}


def true_model(name):
    """The model with the true sides' names, as the game's file will have them."""
    if name not in _MODELS:
        bones = json.loads(json.dumps(da.Body(name).bones))
        for b in bones:
            b['name'] = other(b['name'])
            if 'parent' in b:
                b['parent'] = other(b['parent'])
        _MODELS[name] = lab.Model('driver_ant_' + name, bones=bones)
    return _MODELS[name]


def marks(ant):
    """The points a clip must bring to the right place: feet, feeler tips, jaw tips."""
    m, out = true_model(ant.name), {}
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
            z -= note.get('stride', 0) * i / n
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
# from where on each walk plays, in her own units a second: half way between the films' speeds (see speeds())
MIDDLE = .5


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
    """The speeds between which each walk plays (units a second)."""
    g = {'walk_slow': SLOW[name], 'walk': ws.WALKS[name], 'walk_fast': ws.HURRY[name]}
    v = [q['travel'] / q['period'] for q in g.values()]
    a, b = v[0] + (v[1] - v[0]) * MIDDLE, v[1] + (v[2] - v[1]) * MIDDLE
    return {'walk_slow': (0, a), 'walk': (a, b), 'walk_fast': (b, 99999)}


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
MAKERS['walk'] = (ANTS, lambda name: walk(name, 'walk'))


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


# --- making them -------------------------------------------------------------------------------------------------------
def all_clips():
    out = []
    for key, v in MAKERS.items():
        if isinstance(key, tuple):
            out.append(key)
        else:
            out += [(who, key) for who in v[0]]
    return out


def make(job):
    who, name = job
    f = MAKERS.get((who, name)) or MAKERS[name][1]
    take = f(who)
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
            'feet_free': ['death*'], 'tuck_ok': ['death*'], 'feet_up_ok': {**up, 'idle': ['r2', 'l3'], 'death*': '*'}}


def draft():
    """Stand-in geo, texture and body plan files for the checker, under the names the game's will have. Only where none is yet."""
    plan0 = json.loads((ASSETS / 'body_plans/matabele_minor.json').read_text(encoding='utf-8'))
    for who in (*ANTS, 'queen'):
        n, a = f'driver_ant_{who}', da.Body(who)
        bones = true_model(who).bones + [{'name': 'carry', 'parent': 'head', 'pivot': [0, 2.4, a.pivot['mandible_l'][2] - 1.5], 'cubes': []}]
        geo = {'format_version': '1.12.0', 'minecraft:geometry': [{'description': {'identifier': f'geometry.{n}', 'texture_width': a.tw, 'texture_height': a.th}, 'bones': bones}]}
        plan = {k: v for k, v in plan0.items() if k in ('bones', 'root', 'forebody', 'legs', 'head', 'head_player')}
        plan.update(about='A stand-in made by tools/driver_ant_clips.py draft', model=n, bones={b['name']: b['name'] for b in bones},
                    checks=checks(who))
        for rel, data in ((f'geo/entity/{n}.geo.json', json.dumps(geo)), (f'body_plans/{n}.json', json.dumps(plan, indent=1)), (f'textures/entity/{n}.png', a.png)):
            path = ASSETS / rel
            if path.exists() and 'geo' not in rel and 'stand-in' not in path.read_text(encoding='utf-8', errors='ignore') and not path.suffix == '.png':
                print('kept', path.name)
                continue
            path.write_bytes(data if isinstance(data, bytes) else data.encode('utf-8'))
    print('stand-in files written; never commit them')


def main(argv):
    if argv == ['draft']:
        return draft()
    if argv[:1] == ['checks']:
        return print(json.dumps({w: checks(w) for w in argv[1:] or (*ANTS, 'queen')}, indent=1))
    who = [a for a in argv if a in (*ANTS, 'queen', 'grub')]
    pats = [a for a in argv if a not in who]
    jobs = [j for j in all_clips() if (not who or j[0] in who) and (not pats or any(fnmatch.fnmatch(j[1], p) for p in pats))]
    if not jobs:
        raise SystemExit('no such clip')
    done = {}
    with multiprocessing.Pool(min(6, len(jobs))) as pool:
        for w, n, made, worst, keys, feet in pool.imap_unordered(make, jobs):
            done.setdefault(w, {})[n] = made
            print(f'{w:8}{n:22}{made["animation_length"]:6.2f} s {keys:6} keys   off the film by {worst[0]:.3f} at most ({worst[1]}, {worst[2]})'
                  + (f'   feet slide {feet[0]:.3f}, {feet[1]} down' if feet else '') + ('   LOOK' if worst[0] > .08 else ''), flush=True)
    for w, clips in done.items():
        print(write(w, clips, not pats).name)


if __name__ == '__main__':
    main(sys.argv[1:])
