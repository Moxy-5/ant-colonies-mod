"""The storyboard of the fight with the king baboon spider: every shot as a still picture (or a few), nothing moves yet but the cameras.

    FIGHT_SHOTS=_tarantula_board_shots python tools/fight_tarantula.py stills OUT.jpg all 1          (or film: the stills one after another with their times and cameras)
    python tools/march_moments/_tarantula_board_shots.py                                             the sheet with captions

A picture is a function here with @panel; it puts who is in it into a Scene. The clock: picture n (its place in PANELS) stands from second n to n + 1. The shots, times and cameras: _tarantula_board_shots.py.
Useful for the animators too: the spider's poses (sit, stance, reared, folded), cling (an ant on a leg, feet on the skin), gnaw (one on the ground at a foot), crowd (many that do not stand in each other)."""
import math

import _tarantula as T

H = 150.0                                           # the way the spider looks through the whole fight: to the camera and a little to the right; the ants come from the right.
# Its right front foot (r1) is THE FOOT of the young one: in the middle, next to the camera, and it stands until the end
PANELS = []
POOL = {}                                           # {label: actor}: the same bodies in every picture


# --- who is in a picture ------------------------------------------------------------------------------------------------
class Scene:
    def __init__(self, seed=1):
        self.poses, self.n, self.r, self.spots = {}, {}, T.dice(seed), []

    def put(self, a, pose):
        POOL[a.label] = a
        self.poses[a.label] = pose
        return a

    def spider(self, f, *a, **k):
        s = POOL.get('spider') or T.Spider()
        self.put(s, s.set(f(s, *a, **k)))
        self.s = s
        return s

    def bug(self, kind, label=None):
        self.n[kind] = self.n.get(kind, 0) + 1
        label = label or f'{kind}{self.n[kind]}'
        if label in POOL:
            return POOL[label]
        b = T.Bug(kind, label)
        if label == 'young':
            b.bright = 5.0                           # (until she has her own paler coat)
        if label == 'broken':
            b.broken = 'l'
        return b

    def ant(self, kind, x, z, h, label=None, **words):
        """One who stands on the ground."""
        b = self.bug(kind, label)
        self.spots.append((x, z, T.LONG[kind]))
        return self.put(b, b.stand((x, 0, z), T.ahead(h), **{**self.mood(), **words}))

    def mood(self):
        """Nobody holds her feelers and head like the next one."""
        r = self.r
        f = lambda: (-14 + 34 * r(), 4 + 26 * r())  # noqa: E731
        return dict(head=(-6 + 16 * r(), 24 * (r() - .5), 0), feelers=(f(), f()), jaws=10 * r(), belly=(8 * r(), 16 * (r() - .5), 0))


def panel(f):
    PANELS.append(f)
    return f


class act:
    actors, now, poses = (), None, None

    def pose_at(self, t):
        i = max(0, min(len(PANELS) - 1, int(t + 1e-6)))
        if i != self.now:
            b = Scene(i + 3)
            PANELS[i](b)
            self.now, self.poses, self.actors = i, b.poses, list(POOL.values())
        return self.poses


def at(name):
    """The clock's second at which this picture stands."""
    return next(i for i, f in enumerate(PANELS) if f.__name__ == name)


# --- ants --------------------------------------------------------------------------------------------------------------
def cling(b, leg, part, k, angle, down=False, kind='small', label=None, s=None, turn=0.0, **words):
    """An ant on a leg of the spider, all six feet on its skin, her jaws in it. down: she looks towards its foot."""
    s, a = s or b.s, b.bug(kind, label)
    q, al, out = s.on_leg(leg, part, k, angle)
    fwd = T.about(T.mul(al, -1), out, turn) if not down else T.about(al, out, turn)
    far = math.dist(s.on_leg(leg, part, 0, 0)[0], s.on_leg(leg, part, 1, 0)[0])
    left = T.cross(out, fwd)
    way = 1 if T.dot(T.sub(s.on_leg(leg, part, k, angle + 50)[0], q), left) > 0 else -1
    feet = {}
    for f, (l, g) in a.home.items():
        p = T.add(q, fwd, g * a.u)
        kk = k + T.dot(T.sub(p, q), al) / far
        feet[f] = s.on_leg(leg, part, kk, angle + way * (78 if l > 0 else -78))[0]
    w = {**b.mood(), 'head': (-18, 0, 0), 'jaws': 14, **words}
    return b.put(a, a.stand(q, fwd, out, feet=feet, **w))


def gnaw(b, leg, way, kind='small', label=None, high=.02, s=None, **words):
    """One who stands on the ground at a foot and bites it. way: the heading she looks."""
    s, a = s or b.s, b.bug(kind, label)
    c = T.mix(s.on_leg(leg, 'tarsus', .86, 0)[0], s.on_leg(leg, 'tarsus', .86, 180)[0], .5)
    f = T.ahead(way)
    q = (c[0] - f[0] * .013, high, c[2] - f[2] * .013)
    w = {**b.mood(), 'head': (0, 0, 0), 'jaws': 14, **words}
    a.bite(q, f, **w)
    p = T._wo((a.at[0], a.lift, a.at[1]))
    b.spots.append((p[0], p[2], T.LONG[kind]))
    return b.put(a, a.bite((q[0], q[1] - p[1], q[2]), f, **w))


def sleeve(b, leg, n=6, parts=(('tarsus', .62), ('tibia', .75), ('tibia', .2)), s=None, turns=0, sides=(0, 120, 240)):
    """The black sleeve of ants round a leg."""
    i = 0
    for j, (part, k) in enumerate(parts):
        for a in sides:
            if i < n:
                cling(b, leg, part, k + .06 * (b.r() - .5), a + turns + 45 * j + 16 * (b.r() - .5), down=b.r() < .3, s=s, turn=30 * (b.r() - .5))
                i += 1


def flower(b, leg, n=5, start=0.0, gap=None, kinds=('small',), s=None):
    """Ants on the ground all round a foot, heads in. gap: (heading, half width) that stays free."""
    for i in range(n):
        h = start + 360 * i / n + 14 * (b.r() - .5)
        if gap and abs((h - gap[0] + 180) % 360 - 180) < gap[1]:
            continue
        gnaw(b, leg, h, kinds[i % len(kinds)], s=s)


def crowd(b, n, place, look, kinds=('small', 'small', 'medium'), room=.5, tries=60, **words):
    """n ants where place(r) -> (x, z) puts them, never in each other; look(x, z) -> heading."""
    for i in range(n):
        kind = kinds[int(b.r() * len(kinds)) % len(kinds)]
        for _ in range(tries):
            x, z = place(b.r)
            if all(math.dist((x, z), q[:2]) > room * (T.LONG[kind] + q[2]) for q in b.spots):
                b.ant(kind, x, z, look(x, z) + 34 * (b.r() - .5), **{k: v() if callable(v) else v for k, v in words.items()})
                break


def to(x, z):
    """A look for `crowd`: everybody looks at this place."""
    return lambda a, c: T.heading((x - a, 0, z - c))


def ring(r0, r1, x=0.0, z=0.0, a0=0.0, a1=360.0):
    """A place for `crowd`: a ring, angles as headings."""
    def f(r):
        d, a = math.sqrt(r0 * r0 + (r1 * r1 - r0 * r0) * r()), a0 + (a1 - a0) * r()
        v = T.ahead(a)
        return x + v[0] * d, z + v[2] * d
    return f


TUCK = ((40, -70, -60), (40, -70, -60))               # its feelers held up against the face: else one counts ten legs
REAR, COUNT = 134.0, 166.0                           # how it stands for the threat, and while its legs are counted (it turns to face its enemies)
FAN = {'1': 14, '2': 2, '3': -9, '4': -18}


# --- the spider's poses ------------------------------------------------------------------------------------------------
def sit(s, at=(0, 0), h=H, up=0.0, **k):
    """Standing quietly, as it sits before its burrow."""
    return s.pose(at=at, h=h, up=up, palps=((4, 0, 0), (0, 4, 0)), **k)


def lifted(s, leg, at, h, out=13.5, fwd=None, up=17):
    """The foot of a leg that is held up, folded. Several on one side stand apart like fingers."""
    return s.reach(leg, out, FAN[leg[1]] if fwd is None else fwd, at=at, h=h, up=up)


def stance(s, up_legs=(), lean=0.0, at=(0, 0), h=H, **k):
    """Standing on the others with these legs folded up high; it leans to its right (lean 0 to 1) over the legs that stand."""
    feet = {l: lifted(s, l, at, h) for l in up_legs}
    w = dict(up=.6 + 1.0 * lean, roll=17 * lean, slide=(-3.0 * lean, 0), pitch=4 + 4 * lean, palps=((25, 10, 20), (25, 10, 20)), jaws=10, fangs=.35)
    w.update(k)
    w['feet'] = {**feet, **k.get('feet', {})}
    return s.pose(at=at, h=h, poles={l: (1.2 if l[0] == 'l' else -1.2, 1.0, 0) for l in up_legs}, **w)


def reared(s, k=1.0, at=(0, 0), h=H, front=((16, 13, 27), (15, 11, 29)), **more):
    """The threat: folded at the waist, the front body steep, the belly level and low, front legs and feelers high, fangs out. front: (out, forward, up) of the left and the right front foot."""
    w = dict(pitch=56 * k, up=6.2 * k, slide=(0, -2.5 * k), belly=(-54 * k, 0), jaws=26 * k, spread=9 * k, fangs=1.15 * k, palps=((62, 14, -20), (62, 14, -20)))
    f = {l: s.reach(l, *front[i][:2], at=at, h=h, up=front[i][2]) for i, l in enumerate(('l1', 'r1'))}
    w.update(more)
    w['feet'] = {**f, **more.get('feet', {})}
    return s.pose(at=at, h=h, **w)


def folded(s, k=1.0, at=(0, 0), h=H, down=-2.4, **more):
    """Dead: on its belly, right side up, all feet drawn in under it (k 1), knees out."""
    feet = {}
    for l in T.LEGS:
        a, z = s.stand_at(l, at, h), s.reach(l, 5.4, {'1': 9.5, '2': 3.0, '3': -2.6, '4': -8.5}[l[1]], at=at, h=h)
        feet[l] = T.mix(a, z, k)
    return s.pose(at=at, h=h, up=down, palps=((-6, -14, 10), (-6, -14, 10)), feet=feet, **more)




# --- places ------------------------------------------------------------------------------------------------------------
HOLE = (-.95, -.75)


def free(f, *more):
    """A place for `crowd` that is not in the burrow (nor in the circles (x, z, r) of more)."""
    def g(r):
        for _ in range(200):
            x, z = f(r)
            if all(math.hypot(x - a, z - c) > q for a, c, q in ((*HOLE, .56), (1.35, -1.25, .4), (1.62, -1.0, .25), *more)):
                return x, z
        return x, z
    return g


def box(x0, x1, z0, z1):
    return lambda r: (x0 + (x1 - x0) * r(), z0 + (z1 - z0) * r())


def waiting(b, s, leg, n=6, r=.115, **k):
    """They stand under a leg that is held up, all round the place where its foot was, heads and jaws up."""
    c = s.stand_at(leg, (0, 0), k.pop('h', H))
    for i in range(n):
        a = 360 * i / n + 20 * b.r()
        v = T.ahead(a)
        d = r * (.95 + .25 * b.r())
        b.ant('small', c[0] + v[0] * d, c[2] + v[2] * d, a + 180 + 16 * (b.r() - .5), pitch=16, chest=(16, 0, 0), head=(30, 0, 0), jaws=38, feelers=((36, 22), (30, 22)), up_=1.2, **k)


def fallen(b, n, places, kinds=('small', 'medium')):
    """Ants in the air, all legs out, each turned another way."""
    for i, (x, y, z) in enumerate(places[:n]):
        a = b.bug(kinds[i % len(kinds)])
        u = T.unit((b.r() - .5, b.r() - .35, b.r() - .5))
        f = T.unit(T.cross(u, (b.r() - .5, b.r() - .5, b.r() - .5)))
        air = {k: (2.0 * (1 if k[0] == 'l' else -1), 2.5 + 2 * b.r(), 2 * (b.r() - .5)) for k in ('l1', 'l2', 'l3', 'r1', 'r2', 'r3')}
        b.put(a, a.stand((x, y, z), f, u, air=air, jaws=25, head=(20, 0, 0), feelers=((40, 30), (30, 40)), belly=(-25, 0, 0)))


def crumbs(b, places, size=1.0):
    for i, p in enumerate(places):
        c = T.crumb(f'dust{i}')
        b.put(c, c.put(p, T.ahead(40 * i), T.unit((.3 * (i % 3 - 1), 1, .2)), size * (.5 + .7 * b.r())))


# --- the pictures ------------------------------------------------------------------------------------------------------
@panel
def stream(b):
    """The raid flows to the left over bare ground; the young one in front, the broken feeler at the side."""
    b.ant('small', 1.86, 1.08, 272, 'young', head=(4, 0, 0), feelers=((8, 14), (-22, 20)), jaws=4)
    b.ant('soldier', 2.22, .62, 272, 'broken', head=(4, 0, 0), jaws=22, feelers=((12, 30), (6, 30)))
    crowd(b, 60, free(box(1.0, 3.6, -.55, .42)), lambda x, z: 270, ('small', 'small', 'medium', 'medium'), room=.55)
    crowd(b, 3, box(1.35, 1.75, .5, .9), lambda x, z: 270, ('small',), room=.8)


@panel
def stick(b):
    s = b.spider(sit)
    p = s.tip('r1')
    b.ant('small', p[0] + .098, p[2] + .02, 272, 'young', head=(4, 0, 0), chest=(4, 0, 0), feelers=((-6, 4), (22, 2)), tips=((-14, 0), (4, -4)), jaws=3)


@panel
def whole(b):
    s = b.spider(sit)
    p = s.tip('r1')
    b.ant('small', p[0] + .13, p[2] + .06, 280, 'young', pitch=12, chest=(16, 0, 0), head=(30, 0, 0), feelers=((44, 26), (36, 26)), jaws=8, up_=.8)
    for x, z, h, k in ((.53, .52, 282, 'small'), (.60, .30, 285, 'small'), (.80, .12, 280, 'medium')):
        b.ant(k, x, z, h, head=(24, 0, 0), chest=(8, 0, 0), feelers=((40, 26), (32, 30)))


@panel
def rear(b):
    b.spider(reared, h=REAR, pitch=70, belly=(-68, 0), up=7, fangs=1.15, jaws=32, spread=17, palps=((66, 10, -30), (66, 10, -30)), front=((16, 13, 26), (15, 11, 26)))
    b.ant('small', .22, .62, 330, 'young', up_=-.8, head=(18, 0, 0), feelers=((20, 60), (10, 70)))
    for x, z, h, k in ((.44, .70, 150, 'small'), (-.10, .74, 350, 'small'), (.60, .48, 110, 'small'), (-.36, .66, 20, 'small'), (.72, .66, 118, 'small')):
        b.ant(k, x, z, h, up_=-.7, feelers=((10, 60), (0, 66)), jaws=20)


@panel
def strike(b):
    s = T.Spider()
    r1, l1 = s.reach('r1', 9, 19, h=H), s.reach('l1', 12, 19, h=H)
    s = b.spider(T.Spider.pose, h=H, pitch=-15, up=.6, slide=(0, 4.5), belly=(26, 0), jaws=30, spread=10, fangs=1.2, palps=((30, 24, -20), (30, 24, -20)), feet={'r1': (r1[0], .02, r1[2]), 'l1': l1})
    b.ant('small', r1[0] + .045, r1[2] + .004, 88, 'young', up_=-1.2, head=(16, 0, 0), jaws=30, feelers=((30, 40), (30, 40)), air={'l1': (1, 1, 1), 'r1': (-1, 0, 1)})
    fallen(b, 8, [(.56, .34, .40), (.44, .50, .25), (.62, .20, .30), (.72, .46, .10), (.24, .60, .05), (-.26, .44, .30), (.60, .60, .0), (-.10, .56, .30)], ('small', 'small', 'medium', 'small'))
    crumbs(b, [(.1 + .6 * b.r(), .02 + .26 * b.r(), .35 + .4 * b.r()) for _ in range(22)], .8)
    crowd(b, 9, free(box(.55, 1.2, .0, .55), (.3, .5, .25)), lambda x, z: 75, ('small', 'small', 'medium'), room=.6, up_=-.8)


@panel
def pinned(b):
    s = T.Spider()
    f = s.stand_at('r1', (0, 0), H)
    s = b.spider(stance, (), 0, feet={'r1': (f[0], .009, f[2])}, fangs=.6, jaws=14)
    b.ant('small', f[0] + .052, f[2] + .010, 100, 'young', up_=-1.2, pitch=4, chest=(16, -8, 0), head=(24, -16, 0), jaws=34, feelers=((40, 30), (30, 44)), belly=(-6, 0, 0),
          air={'l1': (.6, 2.2, 2.4), 'r1': (-1, 0, 1.6), 'l2': (.8, 0, 1.4), 'r2': (-1, 1.4, .2), 'l3': (1.4, 0, 0), 'r3': (-1.4, .6, 0)})
    b.ant('small', .50, .12, 78, up_=-.4)


@panel
def loose(b):
    """The foot is lifted for the next step: out she goes, the other way, all six legs at once."""
    s = T.Spider()
    f = s.stand_at('r1', (0, 0), H)
    s = b.spider(stance, (), 0, feet={'r1': (f[0] - .03, .075, f[2] - .02)}, fangs=.6, jaws=14)
    b.ant('small', f[0] + .135, f[2] + .05, 104, 'young', up_=.3, roll=5, head=(4, 26, 0), jaws=20, feelers=((-20, 14), (-26, 20)), belly=(12, 0, 0),
          air={'l1': (0, 1.6, 2.4), 'r1': (0, 0, -1.6), 'l2': (0, 0, -2.0), 'r2': (0, 1.6, 1.8), 'l3': (0, 1.4, 2.0), 'r3': (0, 0, -1.8)})
    crumbs(b, [(f[0] + .02 + .05 * b.r(), .01 + .03 * b.r(), f[2] + .04 * b.r()) for _ in range(6)], .35)
    b.ant('small', .50, .12, 78, up_=-.4)


@panel
def empty_ring(b):
    b.spider(reared, .72, front=((17, 12, 24), (16, 12, 21)))
    b.ant('soldier', .92, .86, 316, 'broken', head=(6, 0, 0), jaws=26, feelers=((20, 26), (20, 26)))
    b.ant('small', .58, .88, 326, 'young', head=(10, 0, 0))
    crowd(b, 95, free(ring(.88, 1.22)), to(0, 0), ('small', 'small', 'medium'), room=.42)
    crowd(b, 70, free(ring(1.22, 1.75)), to(0, 0), ('small', 'medium', 'medium'), room=.5)
    crowd(b, 7, free(ring(1.5, 1.95, a0=60, a1=200)), to(0, 0), ('soldier',), room=.5, jaws=24)


@panel
def dare(b):
    b.spider(stance, (), 0, fangs=.8, jaws=16, palps=TUCK)
    b.ant('small', .46, .80, 312, 'young', up_=-1.0, head=(12, 0, 0), feelers=((-6, 10), (-14, 12)), jaws=16)
    b.ant('soldier', .84, .72, 300, 'broken', head=(4, 10, 0), jaws=28, feelers=((30, 30), (24, 30)))
    for x, z, h, k in ((1.06, .30, 285, 'medium'), (.94, .06, 278, 'small'), (.22, 1.0, 340, 'small'), (1.10, -.04, 275, 'small'), (.90, -.22, 262, 'medium'), (.02, .98, 350, 'medium')):
        b.ant(k, x, z, h, up_=-.4)


# the count: one camera, the same spider; only how many legs stand changes
STAND = {8: (), 7: ('l1',), 6: ('l1', 'l3'), 5: ('l1', 'l3', 'l2')}


def count(b, n):
    up = STAND[n]
    s = b.spider(stance, up, {8: 0, 7: .3, 6: .65, 5: 1.0}[n], h=COUNT, palps=TUCK, fangs=.2, jaws=6)
    down = [l for l in T.LEGS if l not in up]
    many = {8: 2, 7: 4, 6: 6, 5: 8}[n]
    for l in down:
        if l == 'r1':                                # the young one's foot: she is in front, where one sees her
            gnaw(b, l, 345, label='young', jaws=16)
            flower(b, l, 6, start=15, gap=(345, 40))
        else:
            flower(b, l, 6, start=30 * int(l[1]), kinds=('small', 'small', 'small', 'medium') if n < 8 else ('small',))
        sleeve(b, l, many, turns=25 * int(l[1]))
    for l in up:
        waiting(b, s, l, 6, h=COUNT)
        cling(b, l, 'tibia', .45, 60, turn=20)
    if up:
        rider(b)
    far = {8: 26, 7: 32, 6: 38, 5: 46}[n]
    crowd(b, far, free(ring(.52, 1.05), *((*(lambda p: (p[0], p[2]))(s.stand_at(l, (0, 0), COUNT)), .17) for l in T.LEGS)), to(0, 0), ('small', 'small', 'medium'), room=.5)
    return s


def rider(b, leg='l1', part='tarsus', k=.12, angle=-60, s=None, **w):
    """The medium one whose jaws never let go; the rest of her hangs in the air."""
    s, a = s or b.s, b.bug('medium', 'rider')
    q, al, out = s.on_leg(leg, part, k, angle)
    fwd = T.unit(T.add(T.mul(out, -1), al, .35))
    up = T.unit(T.add((0, 1, 0), fwd, -fwd[1]))
    air = {k: (1.6 * (1 if k[0] == 'l' else -1), 2.2 + .8 * math.sin(3 * i), 1.5 * math.cos(2 * i)) for i, k in enumerate(('l1', 'l2', 'l3', 'r1', 'r2', 'r3'))}
    return b.put(a, a.bite(q, fwd, up, air=air, **{**dict(jaws=12, belly=(-20, 14, 0), feelers=((30, 40), (20, 40))), **w}))


@panel
def eight(b):
    count(b, 8)


@panel
def seven(b):
    count(b, 7)


@panel
def six(b):
    count(b, 6)


@panel
def five(b):
    count(b, 5)


@panel
def shaken(b):
    s = b.spider(stance, ('l1',), .3, feet={'l1': T.Spider().reach('l1', 19, 15, h=H, up=17)}, palps=TUCK)
    rider(b)
    q = s.tip('l1')
    fallen(b, 6, [(q[0] + .16, q[1] - .04, q[2] + .05), (q[0] + .26, q[1] + .10, q[2] - .05), (q[0] + .10, q[1] + .16, q[2]), (q[0] + .36, q[1] - .10, q[2]), (q[0] - .10, q[1] + .22, q[2] - .05), (q[0] + .30, q[1] - .24, q[2] + .1)], ('small',))
    cling(b, 'l1', 'tarsus', .3, 180)


@panel
def under(b):
    s = b.spider(stance, ('l1', 'l3'), .65, feet={'l1': T.Spider().reach('l1', 12, 13, h=H, up=7)}, palps=TUCK)
    waiting(b, s, 'l1', 7)
    c = s.stand_at('l1', (0, 0), H)
    crowd(b, 12, ring(.27, .6, c[0], c[2], 200, 460), to(c[0], c[2]), ('small', 'small', 'medium'), chest=(12, 0, 0), head=(24, 0, 0), jaws=28)


def sunk(b, k=1.0, **more):
    """Down on its belly: too few legs. Its knees stand higher than its back."""
    s = T.Spider()
    q = s.stand_at('r1', (0, 0), H)
    wide = {l: T.add((0, 0, 0), s.stand_at(l, (0, 0), H), 1.12) for l in T.LEGS}
    wide['r1'] = (q[0] + .08, 0, q[2] + .16)                 # the foot that is dragged out from under it
    w = dict(h=H, up=-2.3 * k, roll=9 * k, pitch=-3, slide=(-1.5, 0), palps=((8, 10, 0), (8, 10, 0)), jaws=12, fangs=.6, feet=wide)
    w.update(more)
    return b.spider(T.Spider.pose, **w)


@panel
def slip(b):
    s = sunk(b, .8)
    for i, (h, l) in enumerate(((330, 'young'), (12, None), (290, None))):
        gnaw(b, 'r1', h, label=l, jaws=16, belly=(14, 0, 0))
    cling(b, 'r1', 'tarsus', .25, -30)
    cling(b, 'r1', 'tibia', .4, 40)
    cling(b, 'r1', 'tibia', .5, 170)
    for l in ('r2', 'r3', 'r4', 'l4', 'l1', 'l2', 'l3'):
        sleeve(b, l, 6, turns=30 * int(l[1]))
        flower(b, l, 5)
    p = s.tip('r1')
    crowd(b, 40, free(ring(.5, 1.15), (p[0], p[2], .34)), to(0, 0), room=.5)


def back(b, kind, left, fwd, h, label=None, s=None, **words):
    """Standing on its back or belly: feet on the skin there. h: 0 looks the way the spider looks, + to its right."""
    s, a = s or b.s, b.bug(kind, label)
    q, al, up = s.on_back(left, fwd)
    f = T.about(al, up, -h)
    side = T.cross(up, f)
    feet = {}
    X, Z = (s.inside((1, 0, 0)), s.inside((0, 0, 1)), s.inside((0, 0, 0))), None
    ex, ez = T.sub(X[0], X[2]), T.sub(X[1], X[2])
    for leg, (l, g) in a.home.items():
        d = T.add(T.mul(side, l * a.u * .8), f, g * a.u * .85)
        u, v = T.dot(d, ex) / T.dot(ex, ex), T.dot(d, ez) / T.dot(ez, ez)
        g_ = s.on_back(left + u, fwd + v)
        if g_:
            feet[leg] = g_[0]
    return b.put(a, a.stand(q, f, up, feet=feet, **{**b.mood(), **words}))


def covered(b, s, n=5):
    for l in T.LEGS:
        sleeve(b, l, n, turns=30 * int(l[1]) + (15 if l[0] == 'l' else 0))
        flower(b, l, 4, start=40 * int(l[1]))


@panel
def over(b):
    s = sunk(b)
    back(b, 'soldier', .3, -7.5, 8, 'broken', head=(24, -10, 0), chest=(18, 0, 0), jaws=38, feelers=((50, 34), (46, 34)))
    covered(b, s)
    b.ant('soldier', .70, .16, 268, jaws=30, pitch=16, chest=(10, 0, 0), up_=1.0)
    b.ant('soldier', -.64, .30, 105, jaws=30, pitch=14, up_=.8)
    crowd(b, 34, free(ring(.5, 1.1, a0=195, a1=490), (.72, .22, .3), (-.66, .34, .3)), to(0, 0), ('small',))


@panel
def last(b):
    s = sunk(b, fangs=.9)
    back(b, 'soldier', .2, -6.6, 0, 'broken', pitch=-10, head=(-32, 0, 0), jaws=16, feelers=((56, 46), (52, 46)), tips=((30, 40), (30, 40)))
    covered(b, s)
    for l, f, h in ((3.2, -9, 40), (-3.4, -8, -60)):
        back(b, 'small', l, f, h)


@panel
def fold(b):
    s = b.spider(folded)
    p = s.tip('r1')
    b.ant('small', p[0] + .02, p[2] + .11, 0, 'young', head=(6, 0, 0), feelers=((4, 8), (-10, 10)))
    b.ant('soldier', .56, .20, 285, 'broken', head=(-8, 0, 0), jaws=4)
    crowd(b, 75, free(ring(.52, 1.25), (.56, .20, .3), (.22, .85, .34), (0, .42, .2)), to(0, 0), ('small', 'small', 'medium'), room=.5, head=(0, 0, 0))


def team(b, leg, x, z, front='soldier', far=True, high=.052, knee=10):
    """One leg of the spider on its way home (to the right), the hip end in front at x. The big one goes beside its thick end and holds it from the side (it is too thick to stand over), far: on the
    side away from the camera, so that one sees the pole; a small one holds the thin end up behind."""
    L = T.Leg(leg)
    b.put(L, L.carry((x, high, z), (x - .38, high - .012, z), (0, 1, 0), knee=knee, ankle=6, ka=('femur', .15), kb=('tarsus', .4)))
    side = max((90, -90), key=lambda a: L.on_leg(leg, 'femur', .3, a)[0][2] * (-1 if far else 1))
    q = L.on_leg(leg, 'femur', .2 if front == 'medium' else .35, side)[0]
    a = b.bug(front)
    f = T.ahead(90 + (26 if far else -26))
    w = dict(head=(-4, 0, 0), jaws=14, feelers=((22, 26), (14, 30)))
    a.bite(q, f, **w)
    b.put(a, a.bite((q[0], q[1] - T._wo((a.at[0], a.lift, a.at[1]))[1], q[2]), f, **w))       # (her feet on the ground)
    c = b.bug('small')
    q = L.tip(leg)
    c.bite(q, T.ahead(90))
    b.put(c, c.bite((q[0], q[1] - T._wo((c.at[0], c.lift, c.at[1]))[1], q[2]), T.ahead(90), pitch=6, chest=(10, 0, 0), jaws=16, feelers=((20, 30), (16, 30))))
    return L


@panel
def legs_home(b):
    team(b, 'l4', 1.50, .44)
    L = team(b, 'l1', .72, .52, 'medium', far=False)
    q, al, up = L.on_leg('l1', 'tibia', .62, 0)
    a = b.bug('medium', 'rider')
    ft = {}
    for k, (l, g) in a.home.items():
        d = T.length(T.sub(L.on_leg('l1', 'tibia', 1, 0)[0], L.on_leg('l1', 'tibia', 0, 0)[0]))
        ft[k] = L.on_leg('l1', 'tibia', .62 - g * a.u / d, 62 if l > 0 else -62)[0]
    p = a.stand(q, T.mul(al, -1), up, feet=ft, head=(-24, 0, 0), jaws=12, feelers=((50, 24), (40, 30)))
    b.put(a, p)
    team(b, 'r4', -.02, .44)
    crowd(b, 9, box(-.9, 1.9, -.45, -.05), lambda x, z: 90, ('small', 'medium'), room=.9)


@panel
def fang(b):
    x, z = .9, .55
    a = b.bug('small', 'young')
    w = dict(up_=.7, pitch=5, chest=(8, 0, 0), head=(14, 0, 0), jaws=20, feelers=((46, 34), (40, 34)), belly=(10, 0, 0))
    p = a.stand((x, 0, z), T.ahead(90), **w)
    b.put(a, p)
    j = a.jaw(p)
    F = T.Fang()
    d = T.unit((.62, .78, 0))
    b.put(F, F.put(T.add(j, d, -.016), d, T.unit((-.78, .62, 0))))
    b.ant('soldier', 1.30, .30, 262, 'broken', head=(-14, 6, 0), jaws=6, feelers=((6, 20), (6, 20)))
    crowd(b, 9, box(-.4, 2.0, -.7, -.2), lambda x, z: 90, ('small', 'medium'), room=.8)
