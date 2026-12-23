"""A small one falls off the last bit of the wall, lies on her back, and is put on her feet in passing.

The wall is z = WALL and stands towards +z; it is not one of the actors. Both come down it head first, at the hurry walk.
How it is made: the walk is the kit's Mover on flat ground, folded up the wall (`folded`: the ground behind WALL stands upright, the body cuts the
corner, the feet stay on their spots). What the small one does between losing her hold and standing again is a state of its own: where her
middle is, how she is turned, and where each foot is in her own frame, so that legs in the air belong to her and not to the ground.
"""
import math

import driver_ants as da
import driver_ants_walks as ws
import motion_kit as mk
from driver_ants_hurt import Track

REASON = 'she is on the last bit of a wall in a hurry, and her hind feet lose their hold; the other one finds a sister on her back in her way'
TRUE = ('Seen on real driver ants: the column goes over every step, all sizes in it, and they are blind, so the feeler finds her. Seen on ants in general: they fall '
        'off things and take no harm, and one on her back treads the air and rocks until a foot finds something. Borrowed: ants help sisters that are in trouble '
        '(rescue is written up for other ants, of Matabele and desert ants). Invented: putting her head under her and tipping her over, and the shake after it.')
PLACE = 'edge'
IN = OUT = {'small': .28, 'medium': .31}

WALL = 4.0                                          # the face of the wall, stage z
UP = 16.5                                           # how high her middle is as it begins
SLIP, LET_GO, LAND = .40, .70, .97                  # hind feet slip; the last front foot; her back on the ground
HOP, HOP2 = 1.17, 1.27                              # the bounce ends; the little one after it
TOUCH, PUSH, OVER = 3.56, 4.00, 4.28                # the feeler on her belly; the head lifts; her feet are down
SHAKE, WIPE, TURN = 4.70, 5.18, 5.62
SECONDS = 7.0
marks = {'slip': SLIP, 'land': LAND, 'tread': 2.1, 'touch': TOUCH, 'push': PUSH, 'shake': SHAKE, 'wipe': WIPE, 'run': TURN}

LIE, HEAD_ON = -112.0, -74.0                        # which way her nose is as she lies, and as she is put on her feet
smooth, mul, tr, app, sub = ws.smooth, da.mul, da.tr, da.app, da.sub
ONE, NO = (1, 1, 1), (0, 0, 0)
TRUNK = ('thorax', 'head', 'petiole', 'gaster_front', 'gaster_back')


# --- turns ---------------------------------------------------------------------------------------------------------------
def turned(a):
    """The stage's own turn to the right (Actor.yaw)."""
    c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
    return [[c, 0, s], [0, 1, 0], [-s, 0, c]]


def down(d):
    """Nose down by d degrees, about the stage's x."""
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    return [[1, 0, 0], [0, c, s], [0, -s, c]]


def about(axis, d):
    c, s = math.cos(math.radians(d)), math.sin(math.radians(d))
    x, y, z = mk.unit(list(axis))
    k = 1 - c
    return [[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s], [z * x * k - y * s, z * y * k + x * s, c + z * z * k]]


def between(A, B, k):
    """The shortest way from one turn to another."""
    D = mul(B, tr(A))
    c = max(-1.0, min(1.0, (D[0][0] + D[1][1] + D[2][2] - 1) / 2))
    w = math.degrees(math.acos(c))
    if w < .01:
        return B
    return mul(about((D[2][1] - D[1][2], D[0][2] - D[2][0], D[1][0] - D[0][1]), w * k), A)


def lerp(a, b, k):
    return [x + (y - x) * k for x, y in zip(a, b)]


# --- a state: P, T: her middle on the stage and how she is turned; trunk: the other bones; feet, pole, slack: each foot in her own frame ----------
def put(a, s, at_z=0.0):
    """The state as a pose; the actor stands under her middle (at_z: so much before it)."""
    k = a.size
    a.yaw = s['yaw']
    a.at, a.lift = (s['P'][0], s['P'][2] - at_z), s['P'][1] - a.pivot['body'][1] * k
    back = tr(turned(a.yaw))
    d = app(back, [0, 0, at_z])
    p = dict(s['trunk'])
    p['body'] = (da.euler(mul(back, s['T'])), tuple(v / k for v in d), ONE)
    legs(a, p, s)
    return p


def own(a, s, q):
    """A place on the stage in her own frame."""
    return [c + v / a.size for c, v in zip(a.pivot['body'], app(tr(s['T']), sub(q, s['P'])))]


def out(a, s, q):
    return [c + v for c, v in zip(s['P'], app(s['T'], [(v - c) * a.size for v, c in zip(q, a.pivot['body'])]))]


def legs(a, p, s):
    """Each foot to its place in her own frame. pole: where the knee is, degrees over straight out (90: over her back). slack: the foot hangs on in line."""
    flat = {**p, 'body': (NO, NO, ONE)}
    rp = a._turn('thorax', flat)
    for k in da.LEGS:
        n, side = f'leg_{da.SIDE[k[0]]}{k[1]}', 1 if k[0] == 'l' else -1
        hip0, knee0, foot0 = a.pivot[n], a.knee[k], a.tip[k]
        hip = list(a.model.world('thorax', tuple(hip0), flat))
        a0, b0 = sub(knee0, hip0), sub(foot0, knee0)
        e, goal = math.radians(s['pole'][k]), s['feet'][k]
        o = mk.unit([side * max(.4, side * (goal[0] - hip[0])), 0, goal[2] - hip[2]])
        pole = [o[0] * math.cos(e), math.sin(e), o[2] * math.cos(e)]
        knee, foot, _ = mk.two_bone(hip, mk.vlen(a0), mk.vlen(b0), goal, pole, reach=.995)
        n0, n1 = da.cross(a0, b0), da.cross(sub(knee, hip), sub(foot, knee))
        r1 = mul(da.frame(sub(knee, hip), n1), tr(da.frame(a0, n0)))
        r2 = mul(da.frame(sub(foot, knee), n1), tr(da.frame(b0, n0)))
        swing = math.degrees(math.atan2(foot[0] - hip[0], foot[2] - hip[2]) - math.atan2(foot0[0] - hip0[0], foot0[2] - hip0[2]))
        sole = mul(tr(s['T']), s['sole'][k]) if 'sole' in s else da.rot((0, swing, 0))
        stand, w = mul(tr(r2), sole), s['slack'][k]
        hang = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
        p[n] = (da.euler(mul(tr(rp), r1)), NO, ONE)
        p[n + '_lower'] = (da.euler(mul(tr(r1), r2)), NO, ONE)
        p[n + '_foot'] = (da.euler(between(stand, hang, w) if w else stand), NO, ONE)


def state(a, p):
    """The kit's pose of a standing or walking ant as a state."""
    s = {'yaw': a.yaw, 'P': list(a.world('body', tuple(a.pivot['body']), p)), 'T': mul(turned(a.yaw), da.rot(p['body'][0])),
         'trunk': {b: v for b, v in p.items() if b != 'body' and 'leg' not in b}, 'pole': {k: 82.0 for k in da.LEGS}, 'slack': {k: 0.0 for k in da.LEGS}}
    s['feet'] = {k: own(a, s, foot(a, p, k)) for k in da.LEGS}
    s['sole'] = {k: mul(turned(a.yaw), a._turn(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', p)) for k in da.LEGS}      # which way a foot lies on the stage
    return s


def foot(a, p, k):
    return a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)


def mix(s, r, k):
    """From one state to another."""
    return {'yaw': s['yaw'] + (r['yaw'] - s['yaw']) * k, 'P': lerp(s['P'], r['P'], k), 'T': between(s['T'], r['T'], k),
            'trunk': {b: (tuple(lerp(s['trunk'][b][0], v[0], k)), NO, ONE) for b, v in r['trunk'].items()},
            'feet': {q: lerp(s['feet'][q], r['feet'][q], k) for q in da.LEGS}, 'pole': {q: s['pole'][q] + (r['pole'][q] - s['pole'][q]) * k for q in da.LEGS},
            'slack': {q: s['slack'][q] + (r['slack'][q] - s['slack'][q]) * k for q in da.LEGS}}


def corners(a, s, bones=TRUNK):
    if not hasattr(a, 'solid'):
        a.solid = {b['name']: [c for q in b['cubes'] for c in q['c']] for b in a.data()['bones']}
    p = {**s['trunk'], 'body': (NO, NO, ONE)}
    xf = a.model.transforms(p)
    return [out(a, s, a.model.world(b, q, p, xf)) for b in bones for q in a.solid[b]]


def lowest(a, s, bones=TRUNK):
    return min(q[1] for q in corners(a, s, bones))


def dry(a, s, least=.14, again=2):
    """No foot and no knee of hers in the ground or in the wall: the foot is held up, the knee turned up as little as it takes."""
    flat = {**s['trunk'], 'body': (NO, NO, ONE)}
    s, s0, short = dict(s, feet=dict(s['feet']), pole=dict(s['pole'])), s, 0.0
    way = 1 if s['T'][1][1] > 0 else -1
    for k in da.LEGS:
        q = out(a, s, s['feet'][k])
        if q[1] < least or q[2] > WALL - least:
            s['feet'][k] = own(a, s, [q[0], max(q[1], least), min(q[2], WALL - least)])
        n, side = f'leg_{da.SIDE[k[0]]}{k[1]}', 1 if k[0] == 'l' else -1
        hip, goal = list(a.model.world('thorax', tuple(a.pivot[n]), flat)), s['feet'][k]
        la, lb = math.dist(a.knee[k], a.pivot[n]), math.dist(a.tip[k], a.knee[k])
        o = mk.unit([side * max(.4, side * (goal[0] - hip[0])), 0, goal[2] - hip[2]])

        def knee(e):
            e = math.radians(e)
            return out(a, s, mk.two_bone(hip, la, lb, goal, [o[0] * math.cos(e), math.sin(e), o[2] * math.cos(e)], reach=.995)[0])[1]
        e = s['pole'][k]
        if knee(e) < least:
            to = math.degrees(math.atan2(goal[1] - hip[1], math.hypot(goal[0] - hip[0], goal[2] - hip[2])))
            most = max(0, e - to - 25 if way < 0 else 100 - e)      # never past the line from hip to foot, or the knee flips over
            best = max([most * i / 12 for i in range(13)], key=lambda d: min(knee(e + way * d), least) - d * 1e-4)
            lo, hi = max(0, best - most / 12), best
            for _ in range(6):
                m = (lo + hi) / 2
                lo, hi = (lo, m) if knee(e + way * m) >= least else (m, hi)
            s['pole'][k] = e + way * hi
            short = max(short, least - knee(s['pole'][k]))
    if short > .02 and again:                       # what is still too low carries her: she leans on that knee
        return dry(a, dict(s0, P=[s0['P'][0], s0['P'][1] + short, s0['P'][2]]), least, again - 1)
    return s


# --- the wall ------------------------------------------------------------------------------------------------------------
def spot(q):
    """A place on or over the flat way, where the way stands up behind WALL."""
    x, y, z = q
    return [x, max(y, 0) + 0.0, z] if z <= WALL else [x, z - WALL, WALL - y]


def folded(a, s, wide):
    """The state of one who walks on the flat way, on the real one: down the wall, round the corner (from `wide` before it to `wide` after), on."""
    x, h, z = s['P']
    u = min(1.0, max(0.0, (WALL + wide - z) / (2 * wide)))
    q = dict(s, feet=dict(s['feet']), sole=dict(s['sole']))
    # a curve that leaves the wall and meets the ground without a corner; she looks a little ahead on it
    if u <= 0:
        q['P'] = [x, z - WALL, WALL - h]
    elif u < 1:
        A, B, C = (WALL - h, wide), (WALL - h, h), (WALL - wide, h)
        zz, yy = ((1 - u) ** 2 * i + 2 * u * (1 - u) * j + u * u * k for i, j, k in zip(A, B, C))
        q['P'] = [x, yy, zz]
    ahead = min(1.0, u * 1.1)
    d = 90 - math.degrees(math.atan2(ahead, 1 - ahead)) if u > 0 else 90
    q['T'] = mul(down(d), s['T'])
    for k in da.LEGS:
        at = out(a, s, s['feet'][k])
        q['sole'][k] = mul(down(90 * smooth((at[2] - WALL + 1.3) / 1.0 if k[1] == '3' else at[2] - WALL - .1)), s['sole'][k])
        if u > 0:
            q['feet'][k] = own(a, q, spot(at))
    return q


def bent(s, by, clear):
    """Bends these bones only as much as it takes to be clear: by {bone: degrees at the most}, clear(state) -> how much room there is."""
    def at(k):
        t = dict(s['trunk'])
        for b, d in by.items():
            r = t[b][0]
            t[b] = ((r[0] + d * k, r[1], r[2]), NO, ONE)
        return dict(s, trunk=t)
    if clear(s) >= 0:
        return s
    lo, hi = 0.0, 1.0
    for _ in range(9):
        m = (lo + hi) / 2
        lo, hi = (lo, m) if clear(at(m)) >= 0 else (m, hi)
    return at(hi)


# --- an ant the walk moves, who can do something of her own on top ------------------------------------------------------------------
class Acting(da.Ant):
    more, jaw = None, None                          # what is added to the kit's words now; ((x, y, z) on the stage, how much): where her jaws' tips are to be

    def pose(self, feet=None, **kw):
        for n, v in (self.more or {}).items():
            if n == 'feet':
                continue
            old = kw.get(n, tuple(0.0 for _ in v) if isinstance(v, tuple) else 0.0)
            kw[n] = tuple(x + y for x, y in zip(old, v)) if isinstance(v, tuple) else old + v
        feet = {k: tuple(x + y for x, y in zip(v, (self.more or {}).get('feet', {}).get(k, NO))) for k, v in (feet or {}).items()}
        p = super().pose(feet=feet, **kw)
        if self.jaw and self.jaw[1] > 0:
            goal, w = self.jaw
            first = self.jaws(p)
            goal = lerp(first, goal, w)
            for _ in range(3):
                d = app(tr(turned(self.yaw)), sub(goal, self.jaws(p)))
                kw['slide'] = (kw.get('slide', (0, 0))[0] + d[0] / self.size, kw.get('slide', (0, 0))[1] - d[2] / self.size)
                kw['up'] = kw.get('up', 0) + d[1] / self.size
                p = super().pose(feet=feet, **kw)
        return p

    def jaws(self, p):
        """The middle between the tips of her jaws, on the stage."""
        q = []
        for n in 'lr':
            c = min(self.model.by[f'mandible_{n}']['cubes'], key=lambda c: c['origin'][2])
            q.append(self.world(f'mandible_{n}', [c['origin'][0] + c['size'][0] / 2, c['origin'][1], c['origin'][2]], p))
        return lerp(q[0], q[1], .5)


def feel(m, p, side, goal, w):
    """Brings the tip of a feeler from where the walk has it to a place on the stage."""
    if w <= 0:
        return
    a = m.a
    now = a.world(*m.tip[side], p)
    q = lerp(now, goal, w)
    q[1] = max(q[1], .12)
    v = app(tr(turned(a.yaw)), [q[0] - a.at[0], q[1] - a.lift, q[2] - a.at[1]])
    m._reach(p, side, tuple(c / a.size for c in v), 0.0)


def hill(t, *keys):
    return Track(*keys)(t)


# --- the small one ---------------------------------------------------------------------------------------------------------
# her feet in her own frame (outwards, over or under her, forward); 2.5 is her middle, less is before her belly: up, when she lies on her back
FOLD = {'1': (.75, -.95, 1.3), '2': (.65, -1.1, -.1), '3': (.8, -1.2, -1.5)}
SPREAD = {'1': (3.0, -1.6, 4.0), '2': (4.3, -1.7, .2), '3': (3.2, -2.2, -4.6)}
FREE = {'l3': SLIP, 'r3': SLIP + .06, 'r2': SLIP + .15, 'l2': SLIP + .19, 'r1': SLIP + .25, 'l1': LET_GO}
# (beats a second, when in the beat it starts, from when it treads)
TREAD = {'l1': (3.9, .0, 1.80), 'r2': (4.3, .3, 2.22), 'l3': (3.5, .55, 2.32), 'r1': (4.1, .5, 2.38), 'l2': (3.7, .8, 2.30), 'r3': (4.5, .1, 2.44)}
ROCK = Track((1.95, 0.0), (2.08, 3.0), (2.24, -4.0), (2.44, 12.0), (2.66, -19.0), (2.89, 28.0), (3.14, -34.0), (3.31, -36.0), (3.49, 9.0), (3.61, -5.0), (3.72, 0.0))


class Small:
    def __init__(self):
        a = self.a = Acting('small')
        self.w = ws.Mover(a, (0, WALL + UP, 0), [(0, 'hurry')])
        self.hold = self._wall(SLIP)
        self.grip = {k: out(a, self.hold, q) for k, q in self.hold['feet'].items()}
        self.rest = [.35, 0, -6.7]                   # where she lies
        self.stand = [3.0, 0, -8.8]                  # where she stands again
        self.m = ws.Mover(a, (self.stand[0], self.stand[2], HEAD_ON), [(0, 'stop'), (TURN, 'turn', -HEAD_ON), (TURN + .60, 'hurry')], spin=62)
        self.up = {}

    def _wall(self, t):
        self.a.more = self.a.jaw = None
        self.a.lift = 0
        p = self.w.pose(t)
        return folded(self.a, state(self.a, p), 1.0)

    # --- on her feet again ---
    def feet_again(self, t):
        a = self.a
        a.lift, a.jaw = 0, None
        low = hill(t, (OVER, 1.0), (OVER + .08, 1.15), (OVER + .30, .1), (OVER + .38, -.12), (OVER + .5, 0.0))
        sway = math.sin(2 * math.pi * 2.6 * (t - OVER)) * hill(t, (OVER, 0.0), (OVER + .15, 1.0), (SHAKE - .12, .35), (SHAKE, 0.0))
        # from head to tail: each part begins when the one before it is in the middle of it
        wag = lambda late: math.sin(2 * math.pi * 7.6 * (t - SHAKE - late)) * hill(t - late, (SHAKE, 0.0), (SHAKE + .07, 1.0), (SHAKE + .20, .9), (SHAKE + .36, 0.0))  # noqa: E731
        wipe = hill(t, (WIPE - .10, 0.0), (WIPE, 1.0), (WIPE + .31, 1.0), (WIPE + .42, 0.0))
        pull = hill(t, (WIPE - .02, 0.0), (WIPE + .13, 1.0), (WIPE + .18, .05), (WIPE + .30, 1.0))
        off = hill(t, (TURN - .02, 0.0), (TURN + .10, 1.0), (TURN + .5, 0.0))
        a.more = dict(up=-1.15 * low + .25 * abs(wag(.05)) + .25 * wipe, roll=5 * sway + 13 * wag(.06) + 4 * wipe, yaw=3 * wag(.05), pitch=2.0 * sway + 3 * wipe,
                      chest=(0, 4 * wag(.03) - 5 * wipe, 0), head=(-5 * low - 7 * abs(sway) - (3 + 9 * pull) * wipe, 22 * wag(0) + 5 * sway - 12 * wipe, 15 * wag(.01) + 14 * wipe),
                      waist=(-3 * low, 19 * wag(.10), 0), belly=(2 * low - 4 * off, 42 * wag(.15), 0))
        p = self.m.pose(t)
        for _ in range(3):                          # low, but not in the ground
            under = .05 - lowest(a, state(a, p), TRUNK + ('mandible_l', 'mandible_r'))
            if under <= .001:
                break
            a.more['up'] += under / a.size
            p = self.m.pose(t)
        # one feeler through the crook of a front foot, twice, very quickly
        if wipe > 0:
            q = lerp(a.world('head', (-2.7, 3.7, -6.7), p), a.world('head', (-2.0, .9, -8.3), p), pull)
            a.more['feet'] = {'r1': tuple(v * wipe for v in self._to(p, 'r1', [q[0], max(q[1], .2), q[2]]))}
            p = self.m.pose(t)
            feel(self.m, p, 'r', lerp(a.world('head', (-3.2, 1.6, -8.6), p), a.world('head', (-2.0, .1, -8.2), p), pull), wipe)
        lay = max(hill(t, (OVER, 1.0), (OVER + .25, .8), (OVER + .45, 0.0)), hill(t, (SHAKE - .05, 0.0), (SHAKE + .04, 1.0), (SHAKE + .26, 1.0), (SHAKE + .42, 0.0)))
        for i, s in enumerate('lr'):                # laid back while she shakes, and hanging at first
            w = 1 if s == 'l' else -1
            feel(self.m, p, s, a.world('head', (w * 3.6, 3.6, -6.4), p), lay)
        a.more = None
        return p

    def _to(self, p, k, q):
        """How far a foot has to go from where it stands to a place on the stage, in the kit's words."""
        d = app(tr(turned(self.a.yaw)), sub(q, foot(self.a, p, k)))
        return d[0] / self.a.size, d[1] / self.a.size, -d[2] / self.a.size

    # --- from the wall to her feet ---
    def lying(self, t):
        """On her back or on the way there: her state, her middle's height still to be found."""
        a = self.a
        roll = ROCK(t)
        # the push: from her back over the far side on to her feet
        over = hill(t, (PUSH - .10, 0.0), (PUSH, 14.0), (PUSH + .12, 80.0), (PUSH + .22, 148.0), (OVER, 176.0), (OVER + .06, 180.0))
        yaw = LIE + (HEAD_ON - LIE) * smooth((t - PUSH) / (OVER - PUSH))
        T = mul(turned(yaw), da.rot((0, 0, 180 - roll + over)))
        tight = hill(t, (LET_GO - .1, 0.0), (LAND, .35), (LAND + .06, .0), (HOP2 + .10, 1.0), (1.78, 1.0), (2.4, .45), (3.42, .5), (TOUCH + .08, 1.0), (PUSH + .06, 1.0), (OVER, .2))
        kick = hill(t, (1.78, 0.0), (1.9, .4), (2.3, .5), (2.7, 1.0), (3.20, 1.0), (3.42, .5), (TOUCH + .02, .0))
        b = lambda f, n=0.0: kick * math.sin(2 * math.pi * (f * t + n))  # noqa: E731
        jolt = hill(t, (LAND, 0.0), (LAND + .05, 1.0), (LAND + .16, -.3), (HOP, .4), (HOP2 + .1, 0.0))
        listen = hill(t, (1.62, 0.0), (1.74, 1.0), (1.95, .3), (3.2, .2), (TOUCH, 1.0), (PUSH, 0.0))
        self.a.more = None
        trunk = a.pose(chest=(-4 - 4 * tight + 5 * b(2.1), 4 * b(3.9), 0), head=(-10 - 10 * tight - 12 * jolt + 12 * listen + 6 * b(2.1, .3), 10 * b(1.9, .2), 5 * b(3.9)),
                       waist=(6 + 4 * tight + 8 * jolt, 6 * b(2.4, .1), 0), belly=(14 + 16 * tight + 20 * jolt + 8 * b(2.1, .5), 10 * b(2.4, .3), 0), jaws=2 + 8 * max(jolt, 0) + 5 * kick,
                       feelers=((-34 + 14 * listen + 10 * b(2.9) - 14 * jolt, 22 + 12 * b(2.3, .4)), (-34 + 4 * listen + 10 * b(3.1, .5) - 14 * jolt, 22 + 12 * b(2.6))),
                       tips=((-20 + 26 * listen, 4), (-22 + 10 * listen, 4)))
        s = {'yaw': yaw, 'T': T, 'P': [0, 0, 0], 'trunk': {q: v for q, v in trunk.items() if q != 'body' and 'leg' not in q}, 'feet': {}, 'pole': {}, 'slack': {}}
        for k in da.LEGS:
            w, n = (1 if k[0] == 'l' else -1), k[1]
            f = lerp(SPREAD[n], FOLD[n], tight)
            beat, start, since = TREAD[k]
            go = smooth((t - since) / .16) * (1 - smooth((t - TOUCH - .02) / .12))
            if k == 'l1':                           # the first one: out, a feel for the ground, twice, and a stop
                go = hill(t, (1.80, 0.0), (1.93, 1.0), (2.3, 1.0), (TOUCH - .02, 1.0), (TOUCH + .10, 0.0))
            u = 2 * math.pi * (beat * (t - since) + start)
            reach = .55 + .45 * math.sin(u * .23 + start * 9)      # no two strokes are as long
            f = [f[0] + go * (1.7 + .9 * math.cos(u + 1.2)), f[1] + go * (-1.0 - 1.1 * math.cos(u)), f[2] + go * (2.0 + .9 * reach) * math.sin(u) * (.8 if n == '2' else 1) + go * {'1': 1.6, '2': 0, '3': -1.6}[n]]
            f[1] += .5 * jolt
            side = max(0, -w * roll) / 28 * (t < PUSH)    # on the side she rocks to the legs are drawn up from the ground
            f = [f[0] - 1.0 * side, f[1] - 1.5 * side, f[2]]
            hip = a.pivot[f'leg_{da.SIDE[k[0]]}{n}']
            q = [f[0] - abs(hip[0]), f[1] - hip[1], f[2] + hip[2]]
            far, most = mk.vlen(q), math.dist(a.knee[k], hip) + math.dist(a.tip[k], a.knee[k])
            if far > .78 * most:                    # never quite straight
                g = (.78 + .15 * math.tanh((far / most - .78) / .15)) * most / far
                f = [abs(hip[0]) + q[0] * g, hip[1] + q[1] * g, q[2] * g - hip[2]]
            s['feet'][k] = [w * f[0], f[1], -f[2]]
            s['pole'][k], s['slack'][k] = -28.0, .75
        return s

    def ground(self, s, gap=.02):
        s['P'][1] += gap - lowest(self.a, s)
        return s

    def pose(self, t):
        a = self.a
        if t <= SLIP:
            return put(a, self._wall(t), WALL - 2.5 * a.size)
        if t >= OVER + .10:
            a.lift = 0
            return self.feet_again(t)
        s = self.lying(t)
        a_z = 0.0
        if t < LAND + .5:                            # off the wall and through the air
            h = self.hold
            k = hill(t, (SLIP, 0.0), (SLIP + .12, .07), (LET_GO, .42), (LAND, .93), (LAND + .07, 1.0))
            y0, z0 = h['P'][1], h['P'][2]
            lie = dict(s)
            s = mix(h, lie, min(1.0, k))
            loose = smooth((t - SLIP) / .22)
            s['trunk'] = {b: (tuple(lerp(h['trunk'][b][0], v[0], loose)), NO, ONE) for b, v in lie['trunk'].items()}
            # she hangs by her front feet for a moment, and goes
            hang = LET_GO - SLIP
            if t < LET_GO:
                u = t - SLIP
                y = y0 - 16 * u + (16 - 5) * u * u / (2 * hang)
                z = z0 - 2.1 * smooth(u / hang) ** 1.3
            else:
                u = t - LET_GO
                yh = y0 - 16 * hang + (16 - 5) * hang / 2
                T = LAND - LET_GO
                y1 = .62
                g = 2 * (yh - y1 - 5 * T) / T / T
                y, z = yh - 5 * u - g * u * u / 2, z0 - 2.1 - 13.5 * min(u, T)
            if t >= LAND:
                z = z0 - 2.1 - 13.5 * (LAND - LET_GO)
                z += (self.rest[2] - z) * (1 - (1 - min(1, (t - LAND) / (HOP2 + .05 - LAND))) ** 1.6)
            s['P'] = [self.rest[0] * smooth((t - SLIP) / (HOP - SLIP)), y if t < LAND else 0, z]
            for q in da.LEGS:                       # a foot on the wall stays there until it lets go
                free = smooth((t - FREE[q]) / .10)
                s['feet'][q] = lerp(own(a, s, self.grip[q]), lie['feet'][q], free)
                s['pole'][q] = 82 + (lie['pole'][q] - 82) * free
                s['slack'][q] = lie['slack'][q] * free
            low = lowest(a, s)
            if t >= LAND:
                air = 0.0
                for x, y, high in ((LAND, HOP, 1.15), (HOP, HOP2, .22)):
                    if x < t < y:
                        v = (t - x) / (y - x)
                        air = 4 * high * v * (1 - v)
                s['P'][1] += .02 + air - low
            elif low < .02:
                s['P'][1] += .02 - low
            a_z = (WALL - 2.5 * a.size) * (1 - smooth((t - SLIP) / (HOP - SLIP)))
        else:
            k = smooth((t - PUSH + .02) / (OVER - PUSH))
            r = math.radians(ROCK(t))
            dx = -.5 * a.size * 1.2 * r              # she rolls on her back, she does not turn on the spot
            L = turned(s['yaw'])
            s['P'] = lerp(self.rest, self.stand, k)
            s['P'] = [p + q for p, q in zip(s['P'], app(L, [dx, 0, 0]))]
            s['P'][1] = 0
            self.ground(s)
            s['P'][1] += .95 * math.sin(math.pi * min(1, max(0, (t - PUSH) / (OVER - PUSH))) ** 1.25)
            if t > PUSH:                             # the feet find the ground, the far ones first
                p = self.feet_again(max(t, OVER))
                r = state(a, p)
                e = smooth((t - OVER + .10) / .20)
                far = {q: out(a, r, r['feet'][q]) for q in da.LEGS}
                n = mix(s, r, e)
                for q in da.LEGS:
                    late = 0 if q[0] == 'l' else .07
                    w = smooth((t - PUSH - .13 - late) / .13)
                    n['feet'][q] = lerp(s['feet'][q], own(a, n, far[q]), w)
                    n['pole'][q], n['slack'][q] = s['pole'][q] + (82 - s['pole'][q]) * w, s['slack'][q] * (1 - w)
                s = n
        return put(a, dry(a, s), a_z)


# --- the medium one ---------------------------------------------------------------------------------------------------------
STOP = 3.20
GO = OVER - .02


class Medium:
    WIDE = 7.0

    def __init__(self, small):
        self.small = small
        self.a = a = Acting('medium')
        marks_ = [(0, 'hurry'), (STOP, 'stop'), (GO, 'hurry')]
        bend = lambda t: -34 * smooth((t - STOP + .28) / .42) * (1 - smooth((t - GO) / .34)) + 25 * smooth((t - GO - .12) / .3) * (1 - smooth((t - GO - .55) / .45))  # noqa: E731
        m = ws.Mover(a, (0, 0, 0), marks_, bend)
        x, z, _ = m.path(STOP + 1.0)
        self.m = ws.Mover(a, (-3.8 - x, -2.6 - z, 0), marks_, bend)

    def pose(self, t):
        a, m = self.a, self.m
        a.lift, a.more, a.jaw = 0, None, None
        near = hill(t, (STOP + .1, 0.0), (TOUCH - .06, 1.0), (TOUCH + .16, 1.0), (TOUCH + .30, 0.0))
        under = hill(t, (TOUCH + .14, 0.0), (PUSH - .08, 1.0), (PUSH + .16, 1.0), (GO + .12, 0.0))
        aside = hill(t, (TOUCH + .16, 0.0), (PUSH - .08, 1.0), (PUSH + .16, 1.0), (GO + .15, 0.0))
        lift = hill(t, (PUSH - .06, 0.0), (PUSH + .13, 1.0), (PUSH + .2, .9), (GO + .2, 0.0))
        a.more = dict(chest=(4 * near - 5 * under + 9 * lift, 6 * near + 8 * under, 0), head=(5 * near - 14 * under + 20 * lift, 8 * near + 10 * under, 9 * under - 6 * lift),
                      jaws=-9 * max(near, under), waist=(-4 * under, 0, 0), belly=(8 * under - 6 * lift, 0, 0), pitch=-4 * under + 6 * lift)
        if under > 0:
            a.jaw = (self._wedge(t), under)
        p = m.pose(t)
        if near > 0:                                # twice on the belly, quickly
            tap = hill(t, (TOUCH - .1, 1.0), (TOUCH, 0.0), (TOUCH + .05, 0.0), (TOUCH + .10, .7), (TOUCH + .16, 0.0), (TOUCH + .2, 0.0), (TOUCH + .3, 1.0))
            q = self._belly(t)
            feel(m, p, 'l', [q[0], q[1] + 1.0 * tap, q[2]], near)
        for i, w in (('l', 1), ('r', -1)):          # out of the way while she pushes
            feel(m, p, i, a.world('head', (w * 5.0, 4.6, -6.0), p), aside)
        a.more = a.jaw = None
        if a.world('gaster_back', a.pivot['gaster_back'], p)[2] < WALL - 6 and max(foot(a, p, k)[2] for k in da.LEGS) < WALL - 1.2:
            return p                                # clear of the wall
        tips = {i: a.world(*m.tip[i], p) for i in 'lr'}
        flat = state(a, p)
        s = folded(a, flat, self.WIDE)
        tips = {i: out(a, s, own(a, flat, q)) for i, q in tips.items()}
        # round the inner corner: the head up from the ground, the back end up along the wall
        s = bent(s, {'forebody': -16, 'head': -34}, lambda r: min(q[1] for q in corners(a, r, ('head', 'mandible_l', 'mandible_r'))) - .12)
        s = bent(s, {'petiole': 38, 'gaster_front': 26, 'gaster_back': 26}, lambda r: WALL - .06 - max(q[2] for q in corners(a, r, TRUNK[2:])))
        r = put(a, s)
        for i, q in tips.items():
            feel(m, r, i, [q[0], max(q[1], .14), min(q[2], WALL - .12)], 1.0)
        return r

    def _belly(self, t):
        w = self.small
        s = w.ground(dict(w.lying(TOUCH), P=[w.rest[0], 0, w.rest[2]]))
        return out(w.a, s, (0, 1.75, 3.2))

    def _wedge(self, t):
        """Where her jaws are: down beside the small one, then up and on with her side."""
        w = self.small
        d = app(turned(LIE), [1, 0, 0])              # from her middle to the side the medium one is on
        n = app(turned(LIE), [0, 0, -1])
        k = hill(t, (PUSH - .05, 0.0), (PUSH + .18, 1.0))
        a = [w.rest[i] + 1.05 * d[i] + 1.2 * n[i] for i in range(3)]
        return [a[0] - 1.5 * d[0] * k, .42 + 1.25 * k, a[2] - 1.5 * d[2] * k]


def scene():
    s = Small()
    m = Medium(s)

    def at(t):
        b = m.pose(t)
        return {'small': s.pose(t), 'medium': b}
    return [s.a, m.a], at, SECONDS


def eye(t):
    """From before the wall, for nothing is seen from behind it: down with her, then close, then after her."""
    k = smooth((t - .45) / .6)
    e = smooth((t - TURN - .1) / 1.2)
    to = [.2 - .4 * k, 12.5 - 11.2 * k, .5 - 6.2 * k - 6 * e]
    r = 1.0 - .22 * k + .25 * e
    return [{'from': [to[0] + 30 * r, to[1] + 17 * r, to[2] - 33 * r], 'to': to, 'fov': 24}, {'from': [to[0] - 26 * r, to[1] + 27 * r, to[2] - 27 * r], 'to': to, 'fov': 24}]
