"""The driver ants' clips for the game, made from the ten films and the swipe (docs/plans/driver-ants-game/README.md, part 2;
who stands where and why each clip plays: docs/plans/driver-ants-game/clips.md).

    python tools/driver_ant_clips.py [small|medium|soldier|queen|grub ...] [clip or pattern ...]     makes and writes the clips, all of them or these
    python tools/driver_ant_clips.py draft FOLDER       the ants' model files from another copy of the project, to check the clips with (never committed)
    python tools/driver_ant_clips.py stands             who stands where in the scenes for two or three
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
        self.mend, self.about = (), (0.0, 0.0)          # mend: what is put right in a pose afterwards, each f(ant, pose); about: where a turn turns

    def pose(self, t):
        p = self._pose(t)
        if self.close and t > self.length - self.close:
            self.first = self.first or self._pose(0.0)
            p = between(p, self.first, smooth((t - self.length + self.close) / self.close))
        return {b: v for b, v in p.items() if b.startswith(self.only)} if self.only else p

    def _pose(self, t):
        a, t = self.ant, self.start + t * self.rate
        p = self.film(t)
        for f in self.mend:
            p = f(a, dict(p))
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


def lowest(ant, p, bones):
    """The lowest corner of these bones, in her own units: under 0 is in the ground."""
    out = 99.0
    for n in bones:
        for c in ant.model.by[n]['cubes']:
            o, z = c['origin'], c['size']
            for k in range(8):
                q = [o[i] + (k >> i & 1) * z[i] for i in range(3)]
                if 'rotation' in c:
                    q = [u + v for u, v in zip(c['pivot'], lab.turn(tuple(da.sub(q, c['pivot'])), c['rotation']))]
                out = min(out, ant.model.world(n, tuple(q), p)[1])
    return out


def feelers_dry(ant, p):
    """No feeler goes into the ground: it is lifted from its root until it lies on it."""
    for f in 'lr':
        one, two = f'antenna_{f}_1', f'antenna_{f}_2'
        for _ in range(8):
            y = lowest(ant, p, (two,))
            if y >= 0:
                break
            r, o, c = p[one]
            p[one] = ((r[0] + max(-9.0, 14 * y - .4), r[1], r[2]), o, c)
    return p


def feelers_out(ant, p):
    """The soldier's head is so wide that a feeler laid back would go through her cheek: its first piece stays out, the second does the folding."""
    for f, w in (('l', 1), ('r', -1)):
        (r1, o1, c1), (r2, o2, c2) = p[f'antenna_{f}_1'], p[f'antenna_{f}_2']
        y = w * r1[1]
        less = max(0.0, y - 18) * .85
        p[f'antenna_{f}_1'], p[f'antenna_{f}_2'] = ((r1[0], r1[1] - w * less, r1[2]), o1, c1), ((r2[0], r2[1] + w * less, r2[2]), o2, c2)
    return p


def mended(take, *how):
    take.mend = how
    return take


def footed(ant, p, goals):
    """The same pose with these feet (by the model's names, 'l1' to 'r3') brought to these places: the kit's own way of bending a leg."""
    rp = ant._turn('thorax', p)
    for k, goal in goals.items():
        n, side = f'leg_{k}', next(s for s in 'lr' if da.SIDE[s] == k[0]) + k[1]
        hip0, knee0, foot0 = ant.pivot[n], ant.knee[side], ant.tip[side]
        hip = list(ant.model.world('thorax', tuple(hip0), p))
        a0, b0 = da.sub(knee0, hip0), da.sub(foot0, knee0)
        out = da.mk.unit([goal[0] - hip[0], 0, goal[2] - hip[2]])
        knee, foot, _ = da.mk.two_bone(hip, da.mk.vlen(a0), da.mk.vlen(b0), goal, [out[0] * .15, 1.0, out[2] * .15], reach=.995)
        n0, n1 = da.cross(a0, b0), da.cross(da.sub(knee, hip), da.sub(foot, knee))
        r1 = da.mul(da.frame(da.sub(knee, hip), n1), da.tr(da.frame(a0, n0)))
        r2 = da.mul(da.frame(da.sub(foot, knee), n1), da.tr(da.frame(b0, n0)))
        swing = math.degrees(math.atan2(foot[0] - hip[0], foot[2] - hip[2]) - math.atan2(foot0[0] - hip0[0], foot0[2] - hip0[2]))
        for b, m in ((n, da.mul(da.tr(rp), r1)), (n + '_lower', da.mul(da.tr(r1), r2)), (n + '_foot', da.mul(da.tr(r2), da.rot((0, swing, 0))))):
            p[b] = (da.euler(m), (0, 0, 0), (1, 1, 1))
    return p


def over(ant, p, q, k):
    """From one pose to another (k 0 to 1) with the feet on the ground: one that must go somewhere else steps there, one three after the other."""
    if k <= 0 or k >= 1:
        return p if k <= 0 else q
    out, goals = between(p, q, smooth(k)), {}
    for side in da.LEGS:
        n = f'{da.SIDE[side[0]]}{side[1]}'
        a, b = (ant.model.world(f'leg_{n}_foot', tuple(ant.tip[side]), x) for x in (p, q))
        first = side in ('l1', 'r2', 'l3')
        u = smooth(min(1, max(0, (k - (.05 if first else .5)) / .45)))
        far = math.dist(a, b)
        goals[n] = [v + (w - v) * u for v, w in zip(a, b)]
        goals[n][1] += min(.9, far) * math.sin(math.pi * u) if far > .15 else 0
    return footed(ant, out, goals)


class Joined(Take):
    """A piece of film with a way in from the pose it follows, or a way out to the one that comes after it: so that clips which are played one
    after another meet in the same pose. pose_: that pose; into, out: how many seconds each way takes."""

    def __init__(self, take, pose_, into=0.0, out=0.0):
        super().__init__(take.ant, take.film, into + take.length + out, take.loop, take.start - into, take.anchor, take.notes, take.fps, take.root, take.soft)
        self.inner, self.meet, self.into, self.out = take, pose_, into, out

    def pose(self, t):
        u = t - self.into
        if u < 0:
            return over(self.ant, self.meet, self.inner.pose(0.0), t / self.into)
        if self.out and u > self.inner.length:
            return over(self.ant, self.inner.pose(self.inner.length), self.meet, min(1.0, (u - self.inner.length) / self.out))
        return self.inner.pose(min(u, self.inner.length))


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
    note = {w.split()[0]: float(w.split()[1]) for w in made.get('timeline', {}).values() if not w.startswith('mark')}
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
            x, z = x - take.about[0], z - take.about[1]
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
GAME = {'small': 83.0, 'medium': 83.0, 'soldier': 43.0}     # how fast each goes in the game when nothing hurries her (part 1's picks)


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
    return mended(Take(a, pose, P, True, fps=round(60 / P), notes=(f'stride {travel:.4f}', f'swap {lost_swap(m, g, duty):.4f}')), feelers_dry)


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
    return Take(a, f.long if long else f.short, 4.4 if long else 1.0, fps=60 if long or name == 'small' else 90, soft=0 if long else 2 if name == 'small' else 3)


clip('death_long')(lambda name: death(name, True))


# --- the queen ---------------------------------------------------------------------------------------------------------
BACK = 7.185                                        # the game's queen model lies this much further back than the films' (part 1 put her feet round the middle)


class RoyalWalk(dq.QueenWalk):
    """The queen's walk, one stride for ever: her breathing belongs to the standing clips and is left out."""

    def __init__(self, degrees=0.0):
        self.turning = degrees
        P = dq.GAIT['period']
        L = BACK * da.SIZE['queen']                             # she turns about the middle of the game's model, which is not the film's
        turned = lambda t: math.radians(degrees * t / P)  # noqa: E731
        path = (lambda t: (L * math.sin(turned(t)), L * math.cos(turned(t)) - L, degrees * t / P)) if degrees else (lambda t: (0.0, -dq.GAIT['travel'] * 2.5 * t / P, 0.0))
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
    P, reach = m.period, max(math.hypot(m.a.tip[k][0], m.a.tip[k][2] + BACK) for k in da.LEGS)
    notes = (f'turn {degrees:g}', f'swap {SWAP:.4f}', f'reach {reach:.2f}') if degrees else (f'stride {dq.GAIT["travel"]:.4f}', f'swap {SWAP:.4f}', 'speeds 0 99999')
    t = Take(m.a, lambda t: m.pose(t + 10 * P), P, True, fps=48, notes=notes)
    t.about = (0.0, -BACK) if degrees else (0.0, 0.0)
    return t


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
        for _ in range(9):                                      # her chin comes to lie on the ground, not in it
            p = a.pose(up=m.g['up'], chest=(m.g['chest'], 0, 0), head=(m.g['head'], 0, 0), waist=(0, 0, 0), belly=(0, 0, 0), feet=feet)
            y = lowest(a, p, ('head', 'mandible_l', 'mandible_r'))
            if y >= .02:
                break
            more['head'] = (more['head'][0] + min(14, 11 * (.05 - y)), *more['head'][1:])
        for s in 'lr':
            f, w = da.SIDE[s], droop[s](t)
            for i, (hi, lo) in ((1, ((0, 0, 0), (-10, 0, 0))), (2, ((0, 0, 0), (-16, 0, 0)))):
                b = f'antenna_{f}_{i}'
                p[b] = (tuple(u - v * w for u, v in zip(base[b][0], lo)), (0, 0, 0), (1, 1, 1))
        return feelers_dry(a, p)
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
    """Feel the wall, bite, strike by turns, come down. The cubes break 1.30 after the bite (at 2.25); the small one strikes less and quicker, for one cube (bite .79, break 1.73)."""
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
    """No film shows it. She has no use for the swipe: she knocks twice with her shut jaws (.15 and .45), drives her long jaws in to the hilt, works them to and fro with her whole body, each
    time further, and throws her front half up: a chunk of four cubes cracks out and comes down in crumbs."""
    W, G, b = sw.W, sw.W + 3.4, 1.25
    pry = [(b + .42, 1, .55), (b + .84, -1, .8), (b + 1.28, 1, 1.0)]            # when each wrench is at its furthest, to which side, how hard
    up = b + 1.95                                   # it cracks out
    T = {'jaw': [(0, (0, 2.9, W - .7)), (.15, (.5, 3.1, W + .06), .7), (.28, (.3, 3.1, W - .6)), (.45, (-.5, 2.7, W + .06), .7), (.58, (-.3, 2.7, W - .7)), (b - .26, (0, 2.7, W - 2.6)), (b, (0, 2.6, G), 1.6), (b + .16, (0, 2.6, G)), (up - .38, (0, 2.2, G - .15)),
                 (up - .04, (0, 2.0, G - .5)), (up + .14, (0, 6.2, W - 1.2), .6), (up + .42, (0, 5.4, W - 1.6)), (up + .95, (0, 3.2, W - 1.5)), (up + 1.75, (0, 2.9, W - .7))],
         'pitch': [(0, 1), (b - .26, 5), (b, -1, 1.6), (up - .3, -4), (up - .04, -5), (up + .14, 13, .6), (up + .42, 10), (up + .95, 1), (up + 1.75, 1)],
         'chest': [(0, 0), (b - .26, 3), (b, 0, 1.6), (up - .04, -4), (up + .14, 8, .6), (up + .42, 6), (up + .95, 0)],
         'head': [(0, (-4, 0, 0)), (.22, (1, 6, -2)), (.52, (-6, -5, 2)), (b - .26, (8, 0, 0)), (b, (-5, 0, 0), 1.6), (up - .3, (-9, 0, 0)), (up - .04, (-11, 0, 0)), (up + .14, (26, 0, 0), .6), (up + .42, (16, 0, 0)),
                  (up + .95, (-4, 0, 0)), (up + 1.75, (-4, 0, 0))],
         'roll': [(0, 0)],
         'waist': [(0, -2), (b - .26, 4), (b + .08, -8), (up - .04, 2), (up + .2, -17), (up + .5, -13), (up + 1.05, -2)],
         'belly': [(0, 4), (b, 2), (b + .1, 9), (up - .04, 12), (up + .24, -8), (up + .55, -4), (up + 1.1, 5), (up + 1.75, 4)],
         'jaws': [(0, 4), (.6, 4), (b - .24, 46), (b - .03, 44), (b + .08, 20), (up + .02, 20), (up + .16, 34, .6), (up + .5, 30), (up + 1.0, 4)],
         'feel_l': [(0, (4.4, 5.6, W - 3.4)), (.16, (4.2, 5.2, W - 3.0)), (.3, (4.7, 6.2, W - 3.8)), (.5, (4.3, 5.4, W - 3.1)), (b - .3, (5.0, 6.4, W - 5)), (b, sw.FOLD['l']), (up + .5, sw.FOLD['l']), (up + 1.0, (4.6, 5.8, W - 4)), (up + 1.75, (4.4, 5.6, W - 3.4))],
         'feel_r': [(0, (-4.6, 6.0, W - 3.8)), (.2, (-4.2, 5.3, W - 3.1)), (.34, (-4.6, 6.0, W - 3.7)), (.52, (-4.1, 5.0, W - 3.0)), (b - .24, (-5.0, 6.4, W - 5)), (b + .05, sw.FOLD['r']), (up + .56, sw.FOLD['r']), (up + 1.1, (-4.6, 5.8, W - 4)),
                    (up + 1.75, (-4.6, 6.0, W - 3.8))]}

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
    """A clod has come down on her head: a still moment, one feeler goes up to it, and she shakes it off (it goes .67 after the start, the soldier's .73)."""
    w = sw.digger()
    T = {k: [q for q in v if sw.SHAKE - .53 <= q[0] <= sw.SHAKE + .5] or [(0, K_(v, sw.SHAKE))] for k, v in w.tracks.items()}
    if name == 'soldier':                           # her jaws are as long as her feelers: they stay outside them
        u = lambda t: t - sw.SHAKE + .5  # noqa: E731                but for the one that goes up over her head to the clod
        T['feel_l'] = [(t, (1.7, 7.4, 3.6) if .15 < u(t) < .47 else (max(v[0], 3.4), *v[1:]), *r) for t, v, *r in T['feel_l']]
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
        self.wall = sw.W * FIT[ant.name][0] + FIT[ant.name][1]
        back = -JAWS[ant.name][2] + .25 - self.wall              # the wall is before her: she leans back from it, her feelers go along it
        ant.change = lambda kw: dict(kw, slide=(kw.get('slide', (0, 0))[0], kw.get('slide', (0, 0))[1] - back))

    def _reach(self, p, s, goal, lead):
        w = 1 if s == 'l' else -1
        super()._reach(p, s, (goal[0] + .5 * w, max(goal[1], 1.6 + .5 * w) + .8, max(goal[2], -self.wall + .12)), lead)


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
    """Feel the pile, five hugs with the front feet, shut the jaws under it and lift. The first hug is at .95; the load shows from 1.15 (a crumb), is whole at 2.3 and leaves the ground at 2.75."""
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
    """She lowers the load, opens her jaws (it goes at .65), lifts her head from it and feels with one feeler that it lies."""
    d = puller(name)
    if not wipe:
        for k, v in d.tracks.items():
            d.tracks[k] = [q for q in v if q[0] < dg.OPEN + .3]
        dg.WIPE = [(99.0,), (99.0,)]                # and the foot does not wipe
        O = dg.OPEN                                 # her head comes up from it, and one feeler goes down to feel that it lies
        fit = fitted({'jaw': [(O + .55, (0, 3.6, 7.7)), (O + .9, (0, 3.4, 7.8))], 'feel_l': [(O + .3, (4.0, 4.4, 8.4)), (O + .52, (2.0, .5, 9.0)), (O + .64, (2.0, .5, 9.0)), (O + .85, (2.7, 1.5, 9.2))],
                      'feel_r': [(O + .5, (-4.2, 5.2, 8.0)), (O + .85, (-3.4, 3.2, 8.8))], 'head': [(O + .55, (7, 4, 0)), (O + .9, (0, 1, 0))], 'pitch': [(O + .5, 5), (O + .9, 3)]}, name)
        for k, v in fit.items():
            d.tracks[k] = [q for q in d.tracks[k] if q[0] < v[0][0]] + v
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


def steady(name, words, roll, nose):
    """The soldier's jaws reach far down: she tips her head less, and holds it a little higher while it is tipped."""
    def f(t):
        w, touch, feet = words(t)
        h = w['head']
        return dict(w, head=(h[0] + nose * min(1.0, .5 + abs(h[2]) / 6), h[1], roll * h[2])), touch, feet
    return f if name == 'soldier' else words


@clip('look')
def look(name):
    """She feels about: the ground to her left, the air to her right, the ground before her."""
    t = stand_take(name, steady(name, spots(name, st.feel), .5, 5), st.FEEL + .35, True)
    t.close = .4
    return t


def briefly(t, a, b, ease):
    """0 before a and after b, 1 between; it comes and goes in so long."""
    return smooth((t - a) / ease) * smooth((b - t) / ease)


def brief_feel(name):
    """The first touches of the long look. She lifts the feeler between two of them; the soldier's jaws stay off the ground,
    and she touches only once, farther out, or the feeler comes against her own jaw."""
    words = steady(name, spots(name, st.feel), .5, 5)

    def f(t):
        w, touch, feet = words(t)
        if name == 'soldier':
            h = w['head']
            w = dict(w, head=(h[0] + 4 * briefly(t, .1, 1.35, .3), h[1], h[2]))
            touch = dict(touch, l=touch['l'] if .59 <= t <= .95 else (0, None))
        up = max(briefly(t, .46, .72, .13), briefly(t, .82, 1.08, .13))
        w = dict(w, fl=tuple(u + (v - u) * up for u, v in zip(w['fl'], (16, 12, 6, 4))))
        return w, touch, feet
    return f


@clip('feel')
def feel(name, side='l'):
    """The short look for a busy trail: one feeler on the ground beside her, and on."""
    t = stand_take(name, brief_feel(name), 1.4)
    t.close = .35
    if side == 'r':
        film = t.film
        t.film = lambda u: mirrored(film(u))
    return t


clip('feel_r')(lambda name: feel(name, 'r'))


@clip('clean_l')
def clean(name, side='l'):
    """One quick stroke of the front foot along that feeler, and the foot is down again. From how she stands, and back to it."""
    t = groom(name)
    stands, film = feel(name).film(0.0), t.film
    t.film = lambda u: between(stands, film(u), smooth(u / .35))
    if side == 'r':
        whole = t.film
        t.film = lambda u: mirrored(whole(u))
    t.length, t.close = 2.5, .65
    return t


clip('clean_r')(lambda name: clean(name, 'r'))


@clip('groom_antenna_l')
def groom(name, side='l'):
    """The front foot of that side takes the feeler and draws it through; she tries it on the ground, stops, and does it once more."""
    t = stand_take(name, steady(name, spots(name, st.clean), .6, 5), st.CLEAN)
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
    g = still(gd.Guard())
    return g, there(g.a, g.pose, 0.0)


def still(g):
    """In the film somebody runs into her middle foot and it shifts; at her post nobody does."""
    film = g.kw

    def kw(t):
        w = film(t)
        return {**w, 'feet': {**w['feet'], 'l2': (0, 0, 0)}}
    g.kw = kw
    return g


# Three of the same quiet stand, so that no two who guard side by side move alike: each its own length, breaths in it, the side she
# leans to and when, where she turns her head: (from which part of the loop, degrees to her left, for how long), and where each feeler goes:
# (from which part of the loop, up, outwards). My picks, all of it.
POSTS = {
    'guard': (12.0, 3, 1, .50, ((.14, 17, 2.4), (.80, -13, 1.2)), ((0, 12, 20), (.13, 3, 30), (.24, 16, 12), (.45, 9, 26), (.58, -2, 14), (.74, 18, 24), (.88, 8, 16)),
              ((0, 6, 28), (.18, 18, 16), (.36, 12, 32), (.52, 1, 20), (.66, 14, 10), (.83, 10, 24))),
    'guard_b': (13.6, 3, -1, .18, ((.03, -15, 1.0), (.60, 18, 2.8)), ((0, 4, 16), (.16, 15, 30), (.33, 19, 14), (.47, 7, 22), (.70, 13, 34), (.86, 0, 24)),
                ((0, 15, 14), (.11, 9, 26), (.28, -2, 18), (.40, 12, 30), (.61, 18, 20), (.78, 5, 12), (.90, 11, 22))),
    'guard_c': (10.8, 3, 1, .74, ((.30, -18, 2.6),), ((0, 17, 26), (.20, 7, 12), (.35, 1, 24), (.55, 14, 18), (.72, 10, 32)),
                ((0, 2, 22), (.14, 13, 12), (.31, 17, 28), (.50, 6, 34), (.64, 11, 16), (.85, 19, 24)))}


def posted(name, clip_):
    """She stands on guard and nothing is wrong: all six feet planted, legs under her, head a little up, jaws a little open. A slow breath,
    each feeler searches the air for itself, now and then the heavy head turns slowly to one side, stays, and turns back, and once in the
    loop she leans her weight over to one side, stays so, and back."""
    a = da.Ant(name)
    length, breaths, side, leans, looks, left, right = POSTS[clip_]
    turn = 2 * math.pi

    def feeler(keys, u, k):                         # it goes to a spot, tries the air there, and goes on to the next one
        u %= 1
        n = len(keys)
        i = max(j for j in range(n) if keys[j][0] <= u)
        (a0, *old), (_, *now) = keys[i], keys[(i + 1) % n]
        a1 = keys[i + 1][0] if i + 1 < n else 1.0
        w = smooth((u - a1 + .9 / length) / (.9 / length))      # (.9 s on the way, the rest of the time there)
        up, out = (p + (q - p) * w for p, q in zip(old, now))
        try_ = math.sin(math.pi * (u - a0) / (a1 - a0)) ** 2     # still as she sets off and as she comes
        return up + 2.4 * k * try_ * math.sin(turn * round(length * 1.1) * u), out + 1.5 * try_ * math.sin(turn * round(length * .7) * u + 1)

    def looking(u, late=0.0):                       # .8 s to turn it, a little longer to bring it back
        out = 0.0
        for a0, angle, stays in looks:
            v = (u - a0) % 1.0 * length - late
            out += angle * (smooth(v / .8) - smooth((v - .8 - stays) / 1.0))
        return out

    def pose(t):
        u = t / length
        breath = math.sin(turn * breaths * u)
        v = (u - leans) % 1.0 * length               # seconds since she began to lean
        lean = side * (smooth(v / 1.1) - smooth((v - 4.2) / 1.3))
        late = side * (smooth((v - .25) / 1.2) - smooth((v - 4.5) / 1.4))
        lag = .11 / length
        return a.pose(up=.25 + .12 * breath - .3 * abs(lean), slide=(.85 * lean, 0), roll=-2.2 * lean, yaw=.1 * looking(u, .2), pitch=1.5, chest=(3 + .5 * breath, .15 * looking(u, .12), 0),
                      head=(5 + .6 * math.sin(turn * breaths * u - .8), looking(u) + 2.0 * late, 1.2 * late), jaws=11 + .8 * breath,
                      waist=(-1.2 * breath, -1.0 * late, 0), belly=(2.6 * breath, 0, 0),
                      feelers=(feeler(left, u, .5), feeler(right, u, .5)), tips=tuple((up_, .35 * out_) for up_, out_ in (feeler(left, u - lag, 1), feeler(right, u - lag, 1))))
    return Take(a, pose, length, True)


for post_ in POSTS:
    MAKERS['soldier', post_] = lambda name, clip_=post_: posted(name, clip_)


@clip('guard_up', 'soldier')
def guard_up(name):
    """Both feelers stop dead, half a second of nothing, the front feet step apart, and she rears up, the jaws last (open at 2.0)."""
    g, at = guarding()
    return Take(g.a, g.pose, 2.35, start=gd.STOP - .05, anchor=at)


@clip('guard_hold', 'soldier')
def guard_hold(name):
    """Up, and quite still but for the breath in her back end."""
    g, at = guarding()

    def pose(t):
        f, tips = g.feelers(5.4 + t)
        return g.a.pose(**g.kw(5.4 + t), feelers=f, tips=tips)
    return Take(g.a, pose, 1.8, True, anchor=at)


_CAST = []


def asked():
    if not _CAST:
        g, b = gd.cast()[:2]
        _CAST.extend((still(g), b))
    return _CAST


@clip('guard_ask', 'soldier')
def guard_ask(name):
    """Only her left feeler comes down, waits, and touches the little one's forehead twice (at 3.16 and 3.6), and goes up again; nothing else of her moves."""
    g, _ = asked()
    return Joined(Take(g.a, g.pose, 5.1, start=4.5, anchor=there(g.a, g.pose, 0.0)), guard_hold(name).pose(0.0), out=.4)


@clip('guard_down', 'soldier')
def guard_down(name):
    """Jaws first, then the body, the head last with a small sink, the front feet home."""
    g, at = guarding()
    return Joined(Take(g.a, g.pose, 2.3, start=gd.DOWN - .35, anchor=at), guard_hold(name).pose(0.0), into=.25)


@clip('guard_asked', 'small')
def guard_asked(name):
    """The little one stretches up on four feet to the big feeler, is touched (at .56 and 1.0) and comes down to go on. Begun 2.6 after guard_ask."""
    _, b = asked()
    return Take(b.a, b.pose, 1.45, start=7.1, anchor=there(b.a, b.pose, 7.9))


# --- bite and hold ----------------------------------------------------------------------------------------------------------
def wide(name, take):
    return mended(take, feelers_out) if name == 'soldier' else take


def biter(name):
    return bt.scene(name)[1].__self__


CUTS = {'bite': ((1.12, 2.35), (.34, 1.05)), 'let_go': ((8.45, 10.45), (2.35, 3.6))}


def bite_cut(name, what):
    b = biter(name)
    t0, t1 = CUTS[what][name != 'soldier']
    t = wide(name, Take(b.a, b.pose, t1 - t0, start=t0, anchor=there(b.a, b.pose, 0.0)))
    way = .35
    return Joined(t, clamp_hold(name).pose(0.0), **{'out' if what == 'bite' else 'into': way})


@clip('bite')
def bite(name):
    """She gathers, lunges, and the jaws snap shut (soldier .78, the workers .46 after the start); it ends as clamp_hold begins."""
    return bite_cut(name, 'bite')


@clip('clamp_hold')
def clamp_hold(name):
    """She holds, with three uneven tugs, for as long as the other end pulls."""
    b = biter(name)
    s = {} if name == 'soldier' else {'settled': 1.6}
    return wide(name, Take(b.a, lambda t: b.loop(t, **s)[b.a.label], bt.LOOP, True))


@clip('clamp_lifted', 'soldier')
def clamp_lifted(name):
    """All her weight on it, then it springs back and takes her front half off the ground; she treads the air, finds the ground foot by foot, and never opens her jaws; it ends as clamp_hold begins."""
    b = biter(name)
    return Joined(wide(name, Take(b.a, b.pose, 4.2, start=3.75, anchor=there(b.a, b.pose, 0.0))), clamp_hold(name).pose(0.0), out=.5)


@clip('let_go')
def let_go(name):
    """It pulls no more: she gives it back, opens (soldier .95, the workers .45 after the start) and turns her head away."""
    return bite_cut(name, 'let_go')


# --- hurt --------------------------------------------------------------------------------------------------------------------
@clip('flinch_l')
def flinch_l(name, mirror=False):
    """A blow from her left: down and away at once, feelers flat back, up again in half a second. Her feet stay."""
    a = hurt.Hurt(name)

    def pose(t):
        p = a.free_pose(hurt.with_flinch(dict(hurt.STAND), min(t, hurt.FLINCH - 1e-6)), {}, {})
        if name == 'soldier':                       # so big a head swings less
            r, o, c = p['head']
            p['head'] = (tuple(u + (v - u) * .75 for u, v in zip((-hurt.STAND['head'][0], 0, 0), r)), o, c)
        return mirrored(p) if mirror else p
    return wide(name, Take(a, pose, hurt.FLINCH))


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
    thigh, shin = ((.86, .86, .02), (-.08, -.72, -.46)) if name == 'small' else ((.86, .70, .02), (-.08, -.80, -.42)) if name == 'soldier' else hurt.HELD

    def pose(t):
        a.at, a.yaw = path(t)[:2], 0.0
        st_, swing = m.state(t)
        if name == 'small':                         # she stands lower: the sore foot must not come to the ground when she dips
            st_, swing = {**st_, 'up': (.5 * st_['up'][0],), 'turn': (.6 * st_['turn'][0], *st_['turn'][1:])}, .5 * swing
        return a.free_pose(st_, m.feet(t)[0], {'l1': (1.0, (thigh[0], thigh[1] - .05 * swing, thigh[2]), (shin[0] + .06 * swing, shin[1], shin[2] + .24 * swing), 0)})
    return Take(a, lambda t: pose(t + 5 * P), P, True, fps=round(48 / P), notes=(f'stride {far:.4f}',))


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
    return Take(p.a, lambda t: s.pose_at(t)[name], P, True, start=10.5, fps=round(36 / P), notes=(f'stride {far / p.a.size:.4f}',))        # no swap note: her sister and she must begin together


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
    still = ((0, 0, 0), (0, 0, 0), (1, 1, 1))

    def pose(t):
        w = lambda n, a=0.0: math.sin(2 * math.pi * n * t / L + a)  # noqa: E731
        if beg:
            p = g.pose(sway=k * (8 * w(3) + 3 * w(5)), head=(0, 0, 0))
            full = {'grub_mature': 34.0, 'grub_hatchling': 30.0}[name]        # how far up her face looks in the end: every ring a little more than the one behind it
            chain = [*reversed(folds[:len(folds) // 2 + 1]), 'head']
            turn_, place = da.rot((0, 0, 0)), list(g.pivot[chain[0]])
            for i, (last, f) in enumerate(zip(chain, chain[1:])):
                share = 2 * (i + 1) / (len(chain) * (len(chain) - 1))
                up = full * share * (1 + .16 * w(2, 1 - .5 * i))
                side = k * (9 * w(3, -.4 * i) + 3 * w(5)) * share
                old, turn_ = turn_, da.mul(turn_, da.rot((-up, side, 0)))
                step = da.sub(g.pivot[f], g.pivot[last])
                half = [v / 2 for v in step]
                place = [q + u + v for q, u, v in zip(place, da.app(old, half), da.app(turn_, half))]
                more = da.rot((-4 * w(4), k * 7 * w(3, -1.2), 0)) if f == 'head' else da.rot((0, 0, 0))
                p[f] = (da.euler(da.mul(turn_, more)), tuple(da.sub(place, g.pivot[f])), (1, 1, 1))
        else:
            once = math.exp(-((t / L - .62) / .07) ** 2) * math.sin(2 * math.pi * (t / L - .62) / .11)         # now and then a wriggle, no even sway
            p = g.pose(sway=k * (1.8 * w(1) + 5 * once), head=(1.5 * w(2, .8), k * (2 * w(1, -.8) + 8 * once), 0))
        for i, f in enumerate(folds):
            s = 1 + (.014 if beg else .024) * w(2, .55 * i)      # a breath runs from the tail to the head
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

    def pose(t):
        was, dq.AWAY = dq.AWAY, 6.4                 # nobody is waited for: the tail goes down again by itself
        try:
            return m.pose(t - LAY0, lambda u, spine, swell: dq.laying(LAY0 + u, spine, swell))
        finally:
            dq.AWAY = was
    return Take(m.a, pose, LAY1 - LAY0, start=LAY0)


MAKERS['queen', 'lay'] = queen_lay


@clip('egg_take', 'small')
def egg_take(name):
    """The nurse pats the egg, opens her jaws, does not take it, strokes it once more, and then takes it (at 2.70)."""
    _, pose_at, _ = dq.scene()
    w = pose_at.walks['nurse']
    return Take(w.a, lambda t: pose_at(t)['nurse'], 3.3, start=6.85, anchor=there(w.a, pose_at, 7.1))


# The moments the game must know, as marks in the clip's own timeline (Clips.Mark; DriverClips.java reads them): seconds of the clip. A clip made
# elsewhere (driver_ants_nest_moves.py, driver_ants_care.py) brings its own along as take.marks.
MARKS = {('medium', 'dig'): {'break': 2.25}, ('small', 'dig'): {'break': 1.73}, ('soldier', 'dig'): {'break': 3.20}, ('*', 'load'): {'up': 2.75}, ('*', 'drop'): {'go': .65}, ('*', 'drop_wipe'): {'go': 2.13},
         ('*', 'pull'): {'up': 3.42}, ('small', 'feed'): {'give': 2.15}, ('queen', 'lay'): {'out': 2.75}, ('small', 'egg_take'): {'has': 2.70}}


def marked(who, name, take, made):
    for m, at in {**MARKS.get((who, name), MARKS.get(('*', name), {})), **getattr(take, 'marks', {})}.items():
        made.setdefault('timeline', {})[f'{at:g}'] = f'mark {m} 0 0 0'
    return dict(sorted(made.items(), key=lambda q: ('loop', 'animation_length', 'timeline', 'bones').index(q[0])))


# --- life in the nest: clips made without a film, each file its own ---
import driver_ants_care as care  # noqa: E402
import driver_ants_nest_moves as nm  # noqa: E402

LATE = [nm, care]


# --- making them -------------------------------------------------------------------------------------------------------
def all_clips():
    return list(MAKERS)


def make(job):
    who, name = job
    take = MAKERS[job](who)
    made = marked(who, name, take, take.clip())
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
AIR = {'dig': ('l1', 'r1'), 'pull': ('l1', 'r1'), 'load': ('l1', 'r1'), 'drop_wipe': ('l1',), 'clean_l': ('l1',), 'clean_r': ('r1',), 'groom_antenna_l': ('l1',), 'groom_antenna_r': ('r1',), 'groom_antenna_both': ('l1', 'r1'),
       **dict.fromkeys(('guard_up', 'guard_hold', 'guard_down', 'guard_ask', 'guard_asked'), ('l1', 'r1')), 'clamp_lifted': ('l1', 'r1', 'l2', 'r2'), 'limp': ('l1',), 'egg_take': ('l1', 'r1', 'l2', 'r2', 'l3', 'r3')}


SCENES = {'greet': (('medium', 'greet'), ('small', 'greet')), 'greet_last': (('medium', 'greet'), ('small', 'greet_last')), 'guard_ask': (('soldier', 'guard_ask'), ('small', 'guard_asked')),
          'lift': (('medium', 'lift'), ('grub_mature', 'lift')), 'pair_start': (('medium', 'pair_start'), ('small', 'pair_start'), ('grub_mature', 'pair_start')),
          'walk_pair': (('medium', 'walk_pair'), ('small', 'walk_pair'), ('grub_mature', 'walk_pair')), 'set_down': (('medium', 'set_down'), ('small', 'set_down'), ('grub_mature', 'set_down')),
          'feed': (('small', 'feed'), ('grub', 'eat')), 'feed_held': (('small', 'feed_held'), ('grub', 'hold_on')), 'lay': (('queen', 'lay'), ('small', 'egg_take'))}


QUEEN_BACK = BACK * da.SIZE['queen'] / da.PER_BLOCK         # BACK in blocks


def shelf(q, pose):
    m, R = dq.egg_frame(q, pose, 1.0)
    back = (R[0][2], R[2][2])
    n = math.hypot(*back)
    return (m[0] + back[0] / n * .8, m[2] + back[1] / n * .8), math.degrees(math.atan2(back[0], back[1]))


def egg_of(take):
    """Where the egg lies when the clip has laid it, and how it is turned: on a stage where she stands in the middle."""
    p = take.pose(dq.OUT[1] - LAY0)
    take.ant.at, take.ant.yaw = (0.0, 0.0), 0.0
    return shelf(take.ant, p)


def film_egg_yaw(pose_at):
    q = pose_at.walks['queen'].a
    return shelf(q, pose_at.walks['queen'].pose(dq.OUT[1]))[1]


def stands():
    """Who stands where in a scene for two or three: from the first one's own place and heading, in blocks; and who begins when."""
    for scene, cast in SCENES.items():
        who = [(w, c, MAKERS[w, c](w)) for w, c in cast]
        spots = []
        for w, c, take in who:
            take.pose(0.0)
            if w == 'queen':                        # the film's queen lies a little bent; the clip's lies straight: her own egg is the measure
                egg = egg_of(take)
                spots.append((w, c, egg, take))
                x_, z_, yaw_ = egg[0][0] / da.PER_BLOCK, egg[0][1] / da.PER_BLOCK, egg[1]
                print(f'{scene:12}the egg lies {z_ + QUEEN_BACK:.4f} blocks behind her middle, {x_:+.4f} to her left, turned {yaw_:+.1f}')
                continue
            a = take.anchor(take.start) if callable(take.anchor) else take.anchor or (tuple(take.ant.at), take.ant.yaw)
            spots.append((w, c, a, take))
        (_, _, ((x0, z0), yaw0), first), rest = spots[0], spots[1:]
        if scene == 'greet_last':                   # she has walked on: counted from where she is when the last touch comes
            (x0, z0), yaw0 = there(first.ant, first.film, 6.05)
        if scene == 'lay':                          # from the film's egg to the clip's
            _, pose_at, _ = dq.scene()
            pose_at(dq.LAID)
            (ex, _, ez), film_yaw = pose_at.lies, film_egg_yaw(pose_at)
            k = math.radians(yaw0 - film_yaw)
            turn_ = lambda q: ((q[0] - ex) * math.cos(k) + (q[1] - ez) * math.sin(k) + x0, -(q[0] - ex) * math.sin(k) + (q[1] - ez) * math.cos(k) + z0)  # noqa: E731
            rest = [(w, c, (turn_(p), y + yaw0 - film_yaw), t) for w, c, (p, y), t in rest]
            x0, z0, yaw0 = 0.0, 0.0, 0.0
        r = math.radians(yaw0)
        for w, c, ((x, z), yaw), take in rest:
            dx, dz = (x - x0) / da.PER_BLOCK, (z - z0) / da.PER_BLOCK
            ahead, left = -dx * math.sin(r) - dz * math.cos(r), dx * math.cos(r) - dz * math.sin(r)
            turn = (yaw - yaw0 + 180) % 360 - 180
            ahead -= QUEEN_BACK if scene == 'lay' else 0
            size = f', drawn at size {take.ant.size}' if w in GRUBS else ''
            print(f'{scene:12}{w} ({c}): {ahead:+.4f} blocks ahead of the {spots[0][0]}, {left:+.4f} to her left, facing {turn:+.1f} degrees to her right{size}; '
                  f'begins {take.start - first.start:+.2f} s after')
    for name in ANTS:
        print(f'{"wall":12}{name}: her middle is {(sw.W * FIT[name][0] + FIT[name][1]) * da.SIZE[name] / da.PER_BLOCK:.4f} blocks from the face she digs')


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


for part_ in LATE:
    part_.sign_up(sys.modules[__name__])


def main(argv):
    if argv[:1] == ['draft']:
        return draft(argv[1])
    if argv[:1] == ['stands']:
        return stands()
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
