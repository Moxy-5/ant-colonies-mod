"""Driver ants, animation 1 of 10: everyone's walk. The small worker's scurry, the medium worker's walk and the soldier's plod, each with
a hurry, a clean stop, a start and a turn on the spot; and the film, On the road (docs/plans/driver-ants-ten/walks.md).

    python tools/driver_ants_walks.py OUT [check|pieces|keys|black|sheet|film|slow|join]

On top of driver_ants_walk.Walk, which stays as it is: a foot that is down is a spot of the ground, found from the path and the beat. Here
the path, the beat and the heading each have a line of their own, written from marks, so the beat can go on for a last small step after she
has stopped (all feet end under her), or run while she stands and turns.

    m = Mover(Ant('soldier'), (0, 40, 0), [(0, 'walk'), (3, 'stop'), (5, 'turn', 90), (8, 'hurry')], bend=lambda t: 0)
    pose = m.pose(t)        marks: (seconds, what); 'stop' is when she begins to brake; a turn is in degrees, + to her right
"""
import math
import random
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import driver_ants as da  # noqa: E402
from driver_ants_walk import DOWN, TAP, TRIPOD, GAITS, Walk, smooth  # noqa: E402

# wide: how far out her feet stand from where the model has them; spread: all feet further forward
# sway, bob: the body's own roll and dip; brake: strides to a stand; spin: degrees a stride on the spot; idle: feeler taps a second, standing
# clear, less: in a turn on the spot her feet stand that much wider and her head and belly bend that much less, or her legs brush them
# rest, tall: how much higher the head (degrees) and the body are when she stands
# dip, slow, ring, late: the head when she brakes: how far it goes down (degrees), how slow it swings (radians a second), how soon it is still
# (1: at once), how many seconds after the body it starts
EXTRA = dict(wide=0.0, spread=0.0, sway=1.0, bob=.09, brake=1.0, spin=34, idle=1.5, dip=2.5, slow=14.0, ring=.7, lean=.25, rest=0.0, tall=0.0, clear=1.0, less=.4, late=.03)
WALKS = {'medium': dict(GAITS['medium']),                                            # approved: the walk itself is not touched
         'small': dict(GAITS['small'], period=.24, travel=5.6, lift=1.15, up=-.15, head=-6, heavy=.5, sway=.8, bob=.07, spin=34, clear=.8, idle=2.6, dip=3.0, slow=18.0,
                       brake=1.3, lean=.2),
         'soldier': dict(GAITS['soldier'], period=.66, travel=6.2, lift=1.7, up=.4, head=-5, heavy=1.8, wide=.4, sway=1.9, bob=.17, spin=27, idle=.8,
                         dip=5.0, slow=4.8, ring=.38, late=.13, lean=.4, brake=.8, rest=6.0, tall=.5)}
HURRY = {'medium': dict(period=.27, travel=7.7, lift=1.35, up=-.6, head=-3, chest=-1, touch=(2.3, 8.6), heavy=.8, spread=.5),
         'small': dict(period=.185, travel=6.5, lift=1.1, up=-.5, head=-3, chest=-1, touch=(1.9, 8.4), heavy=.4, spread=.15),
         'soldier': dict(period=.43, travel=6.2, wide=.1, lift=1.6, up=-.4, head=-3, chest=-1, touch=(2.9, 8.6), heavy=1.5, spread=.15)}


class Mover(Walk):
    N, T0 = 200, -2.0

    def __init__(self, ant, start, marks, bend=None, seconds=14.0, **gait):
        super().__init__(ant, None, None, **{**EXTRA, **WALKS[ant.name], **gait})
        self.fast = {**self.g, **HURRY[ant.name]}
        self.bend = bend or (lambda t: 0.0)
        self._score(start, sorted(marks), seconds)

    # --- the score: speed, beat, heading and hurry, a line each ------------------------------------------------------------
    def _score(self, start, marks, seconds):
        g, f, n = self.g, self.fast, self.N
        P = g['period']
        full = {'walk': g['travel'] * self.a.size / P, 'hurry': f['travel'] * self.a.size / f['period'], 'stop': 0.0, 'turn': 0.0}
        v = h = c = 0.0
        turned, went, spin = 0.0, 0.0, 0.0
        done = (self.T0 + .024 * math.sin(3.3 * self.T0)) / P       # the same foot at the same moment as in Walk
        now, since, frm, deg, dur, closing = 'stop', self.T0, (0.0, 0.0, 0.0), 0.0, 1.0, False
        if marks and marks[0][0] <= 0:                              # already on her way when the film begins
            now = marks[0][1]
            v, h, c = full[now], float(now == 'hurry'), 1.0
            frm, marks = (v, h, c), marks[1:]
        L = {k: [] for k in ('v', 'h', 'beat', 'turned', 'done', 'spin')}
        self.stands = []                                            # (from, to): every foot down, no beat
        for i in range(round((seconds - self.T0) * n) + 1):
            t = self.T0 + i / n
            for k, x in zip(L, (v, h, c, turned, done, spin)):
                L[k].append(x)
            if marks and t >= marks[0][0] - 1e-9:
                m, marks = marks[0], marks[1:]
                if m[1] == 'turn':
                    assert v == 0, f'{self.a.name}: she must stand before she turns ({t:.2f})'
                    deg, dur = m[2], max(1.0, abs(m[2]) / g['spin']) * P * 1.1 + .5 * P
                went += deg if now == 'turn' else 0.0
                deg = m[2] if m[1] == 'turn' else 0.0
                now, since, frm, closing = m[1], t, (v, h, c), False
            s = t + 1 / n - since
            pe = P + (f['period'] - P) * h
            if now in ('walk', 'hurry'):
                k = smooth(s / (1.5 * P if frm[0] == 0 else 1.6 * P))
                v = frm[0] + (full[now] - frm[0]) * k
                h = frm[1] + (float(now == 'hurry') - frm[1]) * k
                c = max(frm[2], .8) + (1 - max(frm[2], .8)) * k
            else:
                long = g['brake'] * P * (1 + .3 * frm[1]) if now == 'stop' else dur
                k = smooth(s / long)
                v, h = frm[0] * (1 - k), frm[1] * (1 - k)
                if now == 'turn':
                    turned, spin = went + deg * k, 4 * k * (1 - k)      # spin: how much she is in the middle of a turn, 0 to 1
                if (now == 'turn' or frm[2] > 0) and not (closing and c == 0):
                    c = .8 if now == 'turn' and s < P else .95 if now == 'turn' else 1 - .22 * k
                    # the beat goes on until she stands and all six have been set down where they belong
                    if s > long + (.42 if now == 'stop' else .3) * P and (closing or (done % .5) < .05):
                        closing, c = True, 0.0
                if s > long and now == 'turn':
                    turned = went + deg
            uneven = 1 + .0792 * math.cos(3.3 * (t + .5 / n)) * float(now in ('walk', 'hurry'))
            done += c * uneven / pe / n if c else 0.0
        self.L = L
        last = None
        for i, c in enumerate(L['beat']):
            if c == 0 and last is None:
                last = i
            if last is not None and (c > 0 or i == len(L['beat']) - 1):
                self.stands.append((self.T0 + last / n, self.T0 + i / n))
                last = None
        self.done, self.t0, self.n = L['done'], self.T0, n
        self.pace = lambda t: 1.0                                   # Walk then reads the beat from self.done
        # how much she is walking, softened: the body's own swing comes and goes with it
        w = round(.5 * P * n)
        cum = [0.0]
        for c in L['beat']:
            cum.append(cum[-1] + (1.0 if c else 0.0))
        m = len(L['beat'])
        self.L['amp'] = [smooth((cum[min(m, i + w + 1)] - cum[max(0, i - w)]) / (min(m, i + w + 1) - max(0, i - w))) for i in range(m)]
        # the feelers' own beat: with the feet, and slower by itself while she stands; whole taps, so they fall in with the feet again
        idle = [0.0] * m
        for a, b in self.stands:
            whole = max(1, round((b - a) * g['idle'])) if b < seconds - .01 else (b - a) * g['idle']
            for i in range(m):
                idle[i] += whole * min(1.0, max(0.0, (self.T0 + i / n - a) / (b - a)))
        self.L['feel'] = [d + x for d, x in zip(L['done'], idle)]
        # her way
        xs, zs, x, z = [], [], 0.0, 0.0
        for i in range(m):
            xs.append(x)
            zs.append(z)
            t = self.T0 + (i + .5) / n
            j = min(i + 1, m - 1)
            a = math.radians(start[2] + self.bend(t) + (L['turned'][i] + L['turned'][j]) / 2)
            hard = abs(self.bend(t + .1) - self.bend(t - .1)) * 5
            go = (L['v'][i] + L['v'][j]) / 2 * (1 - .5 * smooth(hard / 95)) / n
            x, z = x - math.sin(a) * go, z - math.cos(a) * go
        i0 = round(-self.T0 * n)
        ox, oz = xs[i0] - start[0], zs[i0] - start[1]
        self.L['x'], self.L['z'] = [q - ox for q in xs], [q - oz for q in zs]
        self.path = lambda t: (self.at('x', t), self.at('z', t), start[2] + self.bend(t) + self.at('turned', t))
        # the heavy head: hangs on a soft spring, driven by how hard she brakes or sets off. The body itself leans a little, and sooner
        hard = full['walk'] / (g['brake'] * P)
        self.L['nod'] = self._spring(g['slow'], g['ring'], g['dip'] / hard)
        self.L['lean'] = self._spring(2.2 * g['slow'], .8, g['lean'] / hard)

    def _spring(self, w, ring, k):
        out, x, u, v = [], 0.0, 0.0, self.L['v']
        for i in range(len(v)):
            out.append(x)
            pull = -(v[min(i + 1, len(v) - 1)] - v[max(i - 1, 0)]) * self.N / 2 * k
            pull *= 1 if pull > 0 else .4                           # setting off is gentler on her than braking
            u += (w * w * (pull - x) - 2 * ring * w * u) / self.N
            x += u / self.N
        return out

    def at(self, line, t):
        q = self.L[line]
        f = min(max((t - self.T0) * self.N, 0), len(q) - 1.001)
        i = int(f)
        return q[i] + (q[i + 1] - q[i]) * (f - i)

    def gait(self, t):
        """Her settings now: the walk's, on the way to the hurry's by how much she hurries."""
        h = self.at('h', t)
        if h == 0:
            return self.g

        def mix(a, b):
            return tuple(mix(p, q) for p, q in zip(a, b)) if isinstance(a, tuple) else a + (b - a) * h
        return {k: mix(self.g[k], self.fast[k]) for k in self.g}

    # --- one moment ----------------------------------------------------------------------------------------------------
    def pose(self, t):
        a, g = self.a, self.gait(t)
        P = g['period']
        now = self.path(t)
        a.at, a.yaw = (now[0], now[1]), now[2]
        amp, beats = self.at('amp', t), self.strides(t)
        going = smooth(self.at('v', t) / (.3 * g['travel'] * a.size / P))
        feet, self.down = {}, {}
        for k, off in TRIPOD.items():
            side = 1 if k[0] == 'l' else -1
            m = (a.tip[k][0], -a.tip[k][2])

            def spot(s, m=m, side=side):
                q = self.gait(s)
                return self.out(self.path(s), (m[0] + side * (q['wide'] + q['clear'] * self.at('spin', s)), m[1] + q['spread']))
            q, v = self.stepped(t, off, DOWN, spot)
            n = math.floor(beats + off)
            far = math.dist(spot(self.when(n + DOWN / 2 - off)), spot(self.when(n + 1 + DOWN / 2 - off))) / a.size if v else 0
            x, f = self.back(now, q)
            # standing or turning, a small step is a low step
            feet[k] = (x - m[0], g['lift'] * (.4 + .6 * max(going, smooth(far / (.5 * g['travel'])))) * math.sin(math.pi * v) ** 1.3, f - m[1])
            self.down[k] = v == 0
        self.feet = feet
        ahead = lambda s: self.path(t + s * P)[2]  # noqa: E731    her heading so many strides from now
        beat = lambda k, late=0.0: amp * math.sin(2 * math.pi * (k * (beats - late) - .5 * DOWN))  # noqa: E731
        bent = 1 - g['less'] * self.at('spin', t)
        look = -.62 * bent * (ahead(.75) - now[2])
        rests = 1 - amp                                             # she breathes when she stands
        breath = rests * math.sin(2 * math.pi * t / (2.2 * math.sqrt(a.size / .62)))
        trail = [bent * (now[2] - ahead(-.35)), bent * (ahead(-.35) - ahead(-.8))]
        h, sw, nod, lean = g['heavy'], g['sway'], self.at('nod', t - g['late']), self.at('lean', t)
        kw = dict(up=g['up'] + g['tall'] * rests + .05 * breath + g['bob'] * beat(2) - .12 * abs(lean), slide=(0, lean), pitch=-1.6 * lean, roll=.9 * sw * beat(1), yaw=1.1 * beat(1, .1), feet=feet,
                  chest=(g['chest'] - .25 * nod, .3 * look, 0),
                  head=(g['head'] + g['rest'] * rests + 1.1 * h * beat(2, .12) - .75 * nod, .7 * look - 1.6 * h * beat(1, .16), 0),
                  waist=(1.2 * lean, .75 * trail[0] - 1.6 * beat(1, .15), 0),
                  belly=(1.2 * beat(2, .2) + 2.5 * lean + 1.6 * breath, .8 * trail[1] - 2.4 * beat(1, .27), 0))
        p = a.pose(**kw)
        self.missed = dict(a.missed)
        lead = .5 * (ahead(1.1) - now[2])
        self.taps = {}
        true = self.done
        self.done = self.L['feel']                                  # from here on the feelers' beat
        for i, s in enumerate('lr'):
            side = 1 if s == 'l' else -1

            def spot(at, side=side, i=i):
                st, q = self.path(at), self.gait(at)
                r = math.radians(.55 * (self.path(at + 1.1 * q['period'])[2] - st[2]))
                x, f = side * q['touch'][0], q['touch'][1]
                still = 1 - self.at('amp', at)
                if still > 0:                                       # standing, no two taps are in the same place
                    rnd = random.Random(round(self.strides(at) * 2) * 7 + i)
                    x, f = x + side * still * rnd.uniform(-.5, 1.3), f + still * (rnd.uniform(-1.0, .3) - 3 * q['tall'])
                m = f - 2.9
                return self.out(st, (x * math.cos(r) - (f - m) * math.sin(r), m + (f - m) * math.cos(r) + x * math.sin(r)))
            q, v = self.stepped(t, .30 + .5 * i, TAP, spot)
            x, f = self.back(now, q)
            rise = math.sin(math.pi * v)
            self.taps[s] = v == 0
            self._reach(p, s, (x + side * .8 * rise, .2 + 1.6 * rise, -f - .6 * rise), lead)
        self.done = true
        return p


# --- the pieces, one ant at a time: for the check, and for whoever needs one ----------------------------------------------
def piece(name, what):
    P = WALKS[name]['period']
    small = name == 'small'

    def wander(t):                                                  # the scurry: never quite straight
        return 9 * math.sin(5.1 * t) + 5 * math.sin(8.3 * t + 1) if small else 0.0
    marks = {'walk': [(0, 'walk')], 'hurry': [(0, 'walk'), (1.5, 'hurry'), (4, 'walk')], 'stop': [(0, 'walk'), (1.5, 'stop'), (4, 'walk')],
             'turn': [(0, 'stop'), (.8, 'turn', 180), (.8 + 10 * P, 'walk')], 'left': [(0, 'stop'), (.8, 'turn', -90), (.8 + 8 * P, 'hurry')]}[what]
    a = da.Ant(name)
    return a, Mover(a, (0, 25, 0), marks, wander), 6.0 if what != 'turn' else .8 + 13 * P


# --- the film: On the road ---------------------------------------------------------------------------------------------
SECONDS = 9.0


def quick(t):
    """The small worker's way, never quite straight; straightest under the soldier."""
    k = 1 - .75 * smooth((t - 3.0) / .4) * smooth((5.0 - t) / .4)
    return k * (7 * math.sin(5.1 * t) + 4 * math.sin(8.3 * t + 1))


def round_her(t):
    """The medium worker walks down the trail's side; after her turn she goes round the soldier and on."""
    return 5 * math.sin(1.9 * t + .6) * smooth((2.6 - t) / .8)


def scene():
    """(actors, pose_at, seconds)."""
    s, m, w = da.Ant('soldier'), da.Ant('medium'), da.Ant('small')
    movers = {'soldier': Mover(s, (0, 27, 0), [(0, 'walk'), (2.3, 'stop'), (5.6, 'walk')], lambda t: 3 * math.sin(1.3 * t)),
              'medium': Mover(m, (-16.5, -16, 180), [(0, 'walk'), (3.05, 'stop'), (3.8, 'turn', 180), (6.12, 'hurry')], round_her),
              'small': Mover(w, (0, 65.5, 0), [(0, 'hurry')], quick)}
    scene.movers = movers
    return [s, m, w], lambda t: {k: v.pose(t) for k, v in movers.items()}, SECONDS


# --- measuring ---------------------------------------------------------------------------------------------------------
def boxes(a, pose, bones):
    out = []
    for b, m in zip(bones, a.matrices(pose)):
        for q in b['cubes']:
            pts = [tuple(m[i] * c[0] + m[3 + i] * c[1] + m[6 + i] * c[2] + m[9 + i] for i in range(3)) for c in q['c']]
            out.append((b['name'], pts, [min(p[i] for p in pts) for i in range(3)], [max(p[i] for p in pts) for i in range(3)]))
    return out


def deep(p, q):
    """How far two boxes are in each other (0: not at all)."""
    def axes(b):
        return [da.mk.unit(da.sub(b[i], b[0])) for i in (4, 2, 1)]
    A, B = axes(p), axes(q)
    best = 9.0
    for ax in A + B + [da.cross(x, y) for x in A for y in B]:
        n = math.sqrt(sum(v * v for v in ax))
        if n < 1e-4:
            continue
        a, b = [sum(u * v for u, v in zip(ax, c)) / n for c in p], [sum(u * v for u, v in zip(ax, c)) / n for c in q]
        o = min(max(a), max(b)) - max(min(a), min(b))
        if o <= 0:
            return 0.0
        best = min(best, o)
    return best


def measure(movers, seconds, fps=30):
    bones = {k: v.a.data()['bones'] for k, v in movers.items()}
    R = {k: dict(slide=0.0, down=6, low=(9.0,), tap=0.0, near=9.0, missed={}, head=0.0, jerk={}) for k in movers}
    was, hit = {}, {}
    for i in range(round(seconds * fps)):
        t, all_ = i / fps, {}
        for k, m in movers.items():
            p, r, a = m.pose(t), R[k], m.a
            for q, v in m.missed.items():
                r['missed'][q] = max(abs(v), r['missed'].get(q, 0))
            tips = {q: a.world(f'leg_{da.SIDE[q[0]]}{q[1]}_foot', a.tip[q], p) for q in TRIPOD}
            r['down'] = min(r['down'], sum(m.down.values()))
            if k in was:
                d0, tips0, p0, j0 = was[k]
                # a foot down in both frames is on the same spot, unless it was up in between: then it is far away
                r['slide'] = max([r['slide']] + [math.dist(tips[q], tips0[q]) for q in tips if m.down[q] and d0[q]])
                j = {b: [x - y for x, y in zip(p[b][0], p0[b][0])] for b in p if 'leg' not in b}
                for b in j:
                    if j0:
                        r['jerk'][b] = max(r['jerk'].get(b, 0), max(abs(x - y) for x, y in zip(j[b], j0[b])))
            else:
                j = None
            was[k] = (dict(m.down), tips, p, j)
            r['near'] = min([r['near']] + [math.dist(tips[f'{s}{x}'], tips[f'{s}{x + 1}']) / a.size for s in 'lr' for x in (1, 2)])
            r['tap'] = max([r['tap']] + [a.world(*m.tip[s], p)[1] for s in 'lr' if m.taps[s]])
            all_[k] = boxes(a, p, bones[k])
            r['low'] = min(r['low'], min((round(b[2][1], 2), b[0], round(t, 2)) for b in all_[k]))
        names = list(all_)
        for x in range(len(names)):
            for y in range(x):
                for bn, bp, b0, b1 in all_[names[x]]:
                    for cn, cp, c0, c1 in all_[names[y]]:
                        if all(b0[q] < c1[q] and c0[q] < b1[q] for q in range(3)):
                            d = deep(bp, cp)
                            if d > hit.get((names[x], names[y]), (0,))[0]:
                                hit[names[x], names[y]] = (round(d, 2), bn, cn, round(t, 2))
    for k, r in R.items():
        print(f"  {k:8} slide {r['slide']:.3f}  fewest down {r['down']}  lowest {r['low']}  tap at most {r['tap']:.2f}  nearest feet {r['near']:.2f}  "
              f"out of reach {({q: round(v, 2) for q, v in r['missed'].items()}) or 'never'}  sharpest " +
              ', '.join(f'{b} {v:.1f}' for b, v in sorted(r['jerk'].items(), key=lambda q: -q[1])[:3]))
    if len(movers) > 1:
        print('  in each other:', hit or 'never')


def check(who=('same', 'small', 'medium', 'soldier', 'film')):
    """Each part stands alone, so they can run side by side: check small, check film ..."""
    if 'same' in who:
        same()
    for name in who:
        if name in WALKS:
            alone(name)
    if 'film' in who:
        scene()
        print('the film')
        measure(scene.movers, SECONDS)


def same():
    # the approved walk, by her own rules and by ours: the same to the last bit
    from driver_ants_walk import heading, walker
    a, w = walker('medium')
    b = da.Ant('medium')
    m = Mover(b, (-20, 42, 0), [(0, 'walk')], heading)
    worst, joints = 0.0, [(n, a.pivot[n]) for n in a.pivot] + [m.tip['l'], m.tip['r']]
    for i in range(120):
        t = .3 + i / 17
        p, q = w.pose(t), m.pose(t)
        worst = max(worst, max(math.dist(a.world(n, x, p), b.world(n, x, q)) for n, x in joints))
    print(f'the approved walk and ours: no joint is further apart than {worst:.4f} stage units')


def alone(name):
    g, f, z = WALKS[name], HURRY[name], da.SIZE[name]
    print(f"{name}: walk {g['travel'] * z / g['period'] / da.PER_BLOCK:.2f} blocks a second, hurry {f['travel'] * z / f['period'] / da.PER_BLOCK:.2f}")
    for what in ('walk', 'hurry', 'stop', 'turn', 'left'):
        _, mv, sec = piece(name, what)
        print(' ' + what, end='')
        measure({name: mv}, sec)


# --- pictures and film ---------------------------------------------------------------------------------------------------
def pieces(out, names=('small', 'medium', 'soldier')):
    """Every piece as a row of pictures."""
    from PIL import Image
    for name in names:
        rows = []
        for what in ('walk', 'hurry', 'stop', 'turn'):
            a, m, sec = piece(name, what)
            ts = {'walk': [1 + i * .12 * WALKS[name]['period'] for i in range(8)], 'hurry': [1.4 + i * .3 for i in range(8)],
                  'stop': [1.5 + i * .16 for i in range(8)], 'turn': [.7 + i * WALKS[name]['period'] * .95 for i in range(8)]}[what]
            with da.stage([a], size=(420, 300)) as s:
                pics = []
                for t in ts:
                    p = m.pose(t)
                    k = a.size
                    s.cams = [{'from': [a.at[0] + 46 * k, 20 * k, a.at[1] - 40 * k], 'to': [a.at[0], 2.2 * k, a.at[1]], 'fov': 22}]
                    pics.append(s.pictures({a.label: p})[0])
            row = Image.new('RGB', (420 * 8, 300))
            for i, q in enumerate(pics):
                row.paste(q, (420 * i, 0))
            rows.append(row)
        im = Image.new('RGB', (420 * 8, 300 * len(rows)))
        for i, r in enumerate(rows):
            im.paste(r, (0, 300 * i))
        im.resize((420 * 4, 150 * len(rows))).save(Path(out) / f'pieces-{name}.png')


def glide(t, keys):
    """Between the cameras of the score, softly: [(seconds, camera)]."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (a, p), (b, q) in zip(keys, keys[1:]):
        if t < b:
            k = smooth((t - a) / (b - a))
            return {'from': [x + (y - x) * k for x, y in zip(p['from'], q['from'])], 'to': [x + (y - x) * k for x, y in zip(p['to'], q['to'])],
                    'fov': p['fov'] + (q['fov'] - p['fov']) * k}
    return keys[-1][1]


def view(to, away, fov=20):
    return {'from': [a + b for a, b in zip(to, away)], 'to': list(to), 'fov': fov}


def cameras(t):
    whole = [(0, view((-4, 1, 21), (56, 34, -52))), (2.3, view((-5, 1, 2), (56, 34, -52))), (3.2, view((-5, 1, 4), (64, 26, -48))), (3.8, view((-5, 1, 4), (68, 20, -42))),
             (4.7, view((-5, 1, 1), (68, 20, -42))), (5.8, view((-7, 1, 1), (58, 36, -54))), (9.0, view((-7, 1, -30), (58, 36, -54)))]
    close = [(0, view((0, 2, 25), (54, 9, -26))), (2.3, view((0, 2, .5), (54, 9, -26))), (3.3, view((0, 2, .5), (54, 9, -26))), (4.0, view((0, 2, 2), (54, 7.5, -16))),
             (4.6, view((0, 2, -4), (54, 8, -18))), (5.2, view((-17, 1.5, 21), (-8, 22, -42))), (6.2, view((-17, 1.5, 20), (-8, 22, -42))),
             (7.6, view((-9, 1.5, -10), (12, 24, -58))), (9.0, view((-9, 1.5, -30), (14, 24, -58)))]
    return [glide(t, whole), glide(t, close)]


KEYS = [(1.2, 'plod'), (2.9, 'stop'), (4.0, 'under'), (4.9, 'out'), (5.2, 'turn'), (8.4, 'after her')]


def stills(out, name, times, black=False, cams=cameras, size=(600, 450), cols=6):
    from PIL import Image, ImageDraw
    actors, pose_at, _ = scene()
    with da.stage(actors, size=size, black=black) as s:
        im = None
        for i, t in enumerate(times):
            s.cams = cams(t)
            pics = s.pictures(pose_at(t))
            w, h = size[0] * 2 // 3, size[1] * 2 // 3
            im = im or Image.new('RGB', (w * cols, h * len(pics) * -(-len(times) // cols)))
            for c, p in enumerate(pics):
                p = p.resize((w, h))
                if not black:
                    ImageDraw.Draw(p).text((8, 6), f'{t:.2f}', fill=(0, 0, 0))
                im.paste(p, (w * (i % cols), h * (i // cols * len(pics) + c)))
    im.save(Path(out) / f'{name}.png')
    print(Path(out) / f'{name}.png')


SLOW = (2.3, 5.0)


def film(out, slow=False):
    actors, pose_at, sec = scene()
    with da.stage(actors, cams=['three', 'top'], size=(600, 500)) as s:        # two, whatever they are: ours come with every frame
        def at(t):
            t = SLOW[0] + t / 4 if slow else t
            s.cams = cameras(t)
            return pose_at(t)
        if slow:
            return s.film(at, (SLOW[1] - SLOW[0]) * 4, Path(out) / 'walks-2.mp4', slow=None, fps=30, title="Everyone's walk   4 times slower")
        return s.film(at, sec, Path(out) / 'walks-1.mp4', slow=None, fps=30, title="Everyone's walk   real speed")


def join(out):
    out = Path(out)
    (out / 'walks.txt').write_text("file 'walks-1.mp4'\nfile 'walks-2.mp4'\n")
    to = da.cf.ROOT / 'Blockbench/Driver-ant-films/films/walks.mp4'
    to.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-i', str(out / 'walks.txt'), '-c:v', 'libx264', '-crf', '23', '-preset', 'medium',
                    '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(to)], check=True)
    print(to, round(to.stat().st_size / 1e6, 2), 'MB')


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    out = sys.argv[1]
    parts = [x for x in sys.argv[2:] if x in ('same', 'film') and 'check' in sys.argv or x in WALKS]
    for x in [x for x in sys.argv[2:] if x not in parts] or ['check', 'sheet']:
        if x == 'check':
            check(*[parts] if parts else [])
        elif x == 'pieces':
            pieces(out, parts or list(WALKS))
        elif x in ('keys', 'black'):
            stills(out, 'walks-' + x, [t for t, _ in KEYS], black=x == 'black')
        elif x == 'sheet':
            stills(out, 'walks-sheet', [i * .39 for i in range(24)])
        elif x == 'join':
            join(out)
        else:
            print(film(out, slow=x == 'slow'))
