"""How the king baboon spider moves in the fight, shot by shot: MOVES = {shot: maker(s, t) -> pose} (_tarantula_act.py calls them; t is the shot's own clock).

Every maker is a pure function of t. Beats are written as seconds in the code of each shot.
    r = Rig(s, h, up=.., roll=.., ...)      the body first (the words of T.Spider.pose)
    r.stand('r1', place)                    a foot on the ground (or anywhere else in the world)
    r.lift('l1', place, A, k, ks)           a leg between standing at `place` (k 0) and held up as A says (k 1), its shin behind its thigh by ks
    return r.pose()
A leg in the air is told by angles, not by its tip: A = (az, el, saz, sel, bend). az: the way the thigh goes, seen from above, 0 straight out to its side, + to its front; el: how steep up;
saz, sel: the same for the line from the knee to the tip; bend: how far the last piece is hooked in. So a thigh can lead and its shin can follow, as a whip does. (sel stays under el, else the knee turns over.)

Places both sides must know (spread, WIDE) are the same functions in all shots, so the cuts agree."""
import math

import _tarantula as T
import _tarantula_board as B
import driver_ants as da
from _tarantula import clamp, ease, flow, mix, pulse, smooth, track

MOVES = {}
H, REAR, COUNT, TUCK = B.H, B.REAR, B.COUNT, B.TUCK
U = T.UNIT
FOOT = 34.0                                         # a foot that stands: its last piece bends in so far that its flat end, not a corner, is on the ground
SOLE = .32                                          # ... and so much lower (model units) it is put then
STANDING = ('l2', 'r2', 'l3', 'r3', 'l4', 'r4')


def shot(f):
    MOVES[f.__name__] = f
    return f


# --- small things over time ---------------------------------------------------------------------------------------------
def fall(t, a, b):
    """0 to 1 between a and b, faster and faster (what falls)."""
    return clamp((t - a) / (b - a)) ** 2


def dash(t, a, b):
    """0 to 1 between a and b, fast at once and softly out (a jerk)."""
    return 1 - (1 - clamp((t - a) / (b - a))) ** 3


def ring_out(t, a, freq=3.0, fade=6.0):
    """After a stop at a: swings round 0, from 0, dying away (about 1 high at first)."""
    return 0.0 if t <= a else math.sin(2 * math.pi * freq * (t - a)) * math.exp(-fade * (t - a))


def wave(t, a, b, freq, soft=.12, phase=0.0):
    """A swing between a and b that comes and goes softly."""
    return ease(t, a, a + soft) * (1 - ease(t, b - soft, b)) * math.sin(2 * math.pi * freq * (t - a) + phase)


def shiver(t, seed=0.0):
    """The quick small trembling of a leg that can no more (about -1 to 1)."""
    return .55 * math.sin(2 * math.pi * 8.3 * t + 3 * seed) + .3 * math.sin(2 * math.pi * 11.9 * t + 7 * seed + 1) + .15 * math.sin(2 * math.pi * 5.1 * t + 5 * seed)


def breath(t, period=1.7, phase=0.0):
    """In quicker than out."""
    k = ((t / period + phase) % 1.0)
    return smooth(k / .4) if k < .4 else 1 - smooth((k - .4) / .6)


def step(t, a, b, frm, to, high=.05):
    """A foot from place to place between a and b, in an arc: off the ground first, then over, then down."""
    if t <= a:
        return frm
    if t >= b:
        return to
    u = (t - a) / (b - a)
    k = smooth((u - .14) / .74)
    p = mix(frm, to, k)
    return (p[0], p[1] + high * math.sin(math.pi * u ** .8) ** .8, p[2])


def steps(t, start, L):
    """L: [(a, b, to, high)], one after another."""
    p = start
    for a, b, to, high in L:
        if t < a:
            break
        p = step(t, a, b, p, to, high)
    return p


# --- the body and its legs -----------------------------------------------------------------------------------------------
def _dir(w, az, el):
    a, e = math.radians(az), math.radians(el)
    return [w * math.cos(e) * math.cos(a), math.sin(e), -math.cos(e) * math.sin(a)]


def _ang(w, v):
    return math.degrees(math.atan2(-v[2], w * v[0])), math.degrees(math.asin(clamp(v[1] / max(1e-9, math.hypot(*v)), -1, 1)))


class Rig:
    """The body as told; then its legs. Inside: the model's own numbers as it stands and looks (x to its left, y up, z back)."""

    def __init__(self, s, h=H, at=(0.0, 0.0), **w):
        self.s, self.h, self.at, self.w = s, h, at, w
        sl = w.get('slide', (0, 0))
        p = {'body': ((-w.get('pitch', 0), -w.get('yaw', 0), w.get('roll', 0)), (sl[0], w.get('up', 0), -sl[1]), T.ONE)}
        self.o = s.model.world('body', (0, 0, 0), p)
        self.rp = da.tr([da.sub(s.model.world('body', e, p), self.o) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])
        self.rt = da.tr(self.rp)
        self.feet, self.poles, self.ankles = {}, {}, {}
        self.f, self.r = T.ahead(h), T.right(h)

    def own(self, q):
        d = (q[0] - self.at[0], q[2] - self.at[1])
        return [-(d[0] * self.r[0] + d[1] * self.r[2]) / U, q[1] / U + .45 - SOLE, -(d[0] * self.f[0] + d[1] * self.f[2]) / U]

    def world(self, p):
        x, z = p[0], p[2]
        return (self.at[0] + U * (-x * self.r[0] - z * self.f[0]), (p[1] - .45 + SOLE) * U, self.at[1] + U * (-x * self.r[2] - z * self.f[2]))

    def hip(self, leg):
        return [a + b for a, b in zip(da.app(self.rp, self.s.pivot[f'leg_{leg}_femur']), self.o)]

    def long(self, leg, bend=0.0):
        s, n, w = self.s, f'leg_{leg}_', 1 if leg[0] == 'l' else -1
        c, k = s.pivot[n + 'tarsus'], s.pivot[n + 'tibia']
        q = da.app(da.rot((0, 0, s.rest[n + 'tarsus'][2] + w * bend)), da.sub(s.toe[leg], c))
        return abs(k[0] - s.pivot[n + 'femur'][0]), math.dist([a + b for a, b in zip(c, q)], k)

    def _pole(self, leg, goal):
        d = da.sub(goal, self.hip(leg))
        f = da.mk.unit([d[0], 0, d[2]])
        return [f[0] * .25, 1.0, f[2] * .25]

    def _knee(self, leg, v):
        """The way the knee goes (in the model's numbers) as the kit wants it."""
        q = da.app(self.rt, v)
        self.poles[leg] = (q[0], q[1], -q[2])

    def sole(self, leg, q):
        """How far the last piece bends in when the foot stands at q: FOOT, less only when the leg must reach far."""
        d, lo, hi = math.dist(self.hip(leg), self.own(q)), -10.0, FOOT
        if sum(self.long(leg, hi)) * .997 >= d:
            return hi
        for _ in range(16):
            m = (lo + hi) / 2
            lo, hi = (m, hi) if sum(self.long(leg, m)) * .997 >= d else (lo, m)
        return lo

    def stand(self, leg, q, knee=None):
        """knee: (out, up, forward) added to the way its knee goes: trembling, a jerk."""
        self.feet[leg], bend = q, self.sole(leg, q)
        self.ankles[leg] = -bend                    # (the kit's own word bends it outwards when it is positive)
        if knee:
            w = 1 if leg[0] == 'l' else -1
            v = self._pole(leg, self.own(q))
            self._knee(leg, [v[0] + w * knee[0], v[1] + knee[1], v[2] - knee[2]])
        return self

    def angles(self, leg, q):
        """The angles of a leg that stands at q."""
        w, hip, goal = 1 if leg[0] == 'l' else -1, self.hip(leg), self.own(q)
        bend = self.sole(leg, q)
        la, lb = self.long(leg, bend)
        knee, tip, _ = da.mk.two_bone(hip, la, lb, goal, self._pole(leg, goal), reach=.997)
        return (*_ang(w, da.sub(knee, hip)), *_ang(w, da.sub(tip, knee)), bend)

    def air(self, leg, A, floor=0.0):
        w, hip = 1 if leg[0] == 'l' else -1, self.hip(leg)
        az, el, saz, sel, bend = A
        la, lb = self.long(leg, bend)
        u = _dir(w, az, el)
        tip = [h + la * a + lb * b for h, a, b in zip(hip, u, _dir(w, saz, sel))]
        q = self.world(tip)
        self.feet[leg] = (q[0], max(q[1], floor), q[2])
        d = da.mk.unit(da.sub(tip, hip))
        c = sum(a * b for a, b in zip(u, d))
        k = [la * (a - c * b) for a, b in zip(u, d)]
        k[1] += 2.6                                 # (a leg that is nearly straight must not roll round its own line)
        self._knee(leg, k)
        self.ankles[leg] = -bend
        return self

    def lift(self, leg, q, A, k, ks=None):
        """k, ks: 0 to 1 (more than 1 shoots over) for the thigh and for the shin."""
        ks = k if ks is None else ks
        if k == 0 and ks == 0:
            return self.stand(leg, q)
        a = self.angles(leg, q)
        A = [A[0], A[1], A[2], A[3], A[4]]
        A[2] = T.turn_to(a[2], A[2])
        return self.air(leg, (mix(a[0], A[0], k), mix(a[1], A[1], k), mix(a[2], A[2], ks), mix(a[3], A[3], ks), mix(a[4], A[4], ks)))

    def pose(self):
        return self.s.pose(at=self.at, h=self.h, feet={l: (q[0], q[1] - SOLE * U, q[2]) for l, q in self.feet.items()}, poles=self.poles, ankles=self.ankles, **self.w)


# --- where its feet stand ---------------------------------------------------------------------------------------------------
def homes(s, h=H):
    return {l: s.stand_at(l, (0, 0), h) for l in T.LEGS}


# out and forward (model units) of the feet that move over, each time one more is held up
FILL = {7: {'l2': (15.3, 9.2)}, 6: {'l4': (13.0, -12.2), 'r3': (17.2, -2.2)}, 5: {'l4': (14.8, -9.4), 'r4': (13.2, -14.4)}}


def spread(s, h, n):
    """The feet as they stand when n legs are left (8: as at home; each leg that goes makes others step over: FILL). r1, the young one's foot, never moves."""
    f = homes(s, h)
    for k in (7, 6, 5):
        if n <= k:
            f.update({l: s.reach(l, *v, h=h) for l, v in FILL[k].items()})
    return f


def wide(s, h=H):
    """The feet when it is down: the standing ones where they stood, the three raised ones thrown out wide, r1 dragged away."""
    f = spread(s, h, 5)
    f.update(l1=s.reach('l1', 15.6, 17.6, h=h), l2=s.reach('l2', 19.8, 7.6, h=h), l3=s.reach('l3', 20.0, -3.8, h=h), r1=dragged(s, 1.0))
    return f


def dragged(s, k):
    """The foot r1 on its way out from under it, 0 to 1 (in H)."""
    q = s.stand_at('r1', (0, 0), H)
    return (q[0] + .08 * k, 0.0, q[2] + .16 * k)


# the raised legs, held up for good: like three fingers, clear air between them from the cameras of the count (l1 lowest and in front, l3 steepest and at the back), the tips bent in a little
UP = {'l1': (20, 43, 16, 26, 28), 'l2': (6, 62, 2, 50, 28), 'l3': (-22, 76, -60, 66, 32)}


def held(leg, t, seed=0.0, amp=1.0, feel=0.0):
    """The leg held up: it is never quite still. feel: 0 to 1, it lets the foot down a little, to look for the ground."""
    a = UP[leg]
    n, m = T.noise(1.6 * t, seed), T.noise(1.6 * (t - .12), seed)
    return (a[0] + 1.2 * n * amp, a[1] + 1.4 * n * amp - 8 * feel, a[2] + 2.0 * m * amp, a[3] + 2.4 * m * amp - 58 * feel, a[4] + 4 * m * amp)


def feeling(t, a):
    """It lets a foot down from a on, slowly, stops half way, does not dare, and pulls it back at a + .75."""
    return (.45 * ease(t, a, a + .35) + .55 * ease(t, a + .45, a + .70)) * (1 - dash(t, a + .75, a + .92))


# (roll in this file, against the kit's own words: + its left side DOWN)
HANG = {8: (.6, 0.0, 0.0), 7: (.2, -3.0, -1.3), 6: (-.3, -6.0, -2.6), 5: (-.8, -9.0, -3.6)}          # up, roll, slide: with every leg that goes the body hangs lower and further over


def hang(n, t=0.0, tired=0.0):
    """The body on n legs (5 to 8, also between)."""
    n = clamp(n, 5, 8)
    k = min(7, math.floor(n))
    u, r, s = mix(HANG[k], HANG[k + 1], n - k)
    b = breath(t, 1.4 - .3 * tired)
    return dict(up=u + .18 * b, roll=r, slide=(s, 0.0), pitch=4.0 - 1.5 * tired, yaw=0.0, belly=(-2.5 * b - 4 * tired, 0.0), palps=TUCK, jaws=6.0 + 3 * tired * b, spread=0.0, fangs=.2 + .1 * tired + .05 * b)


def lurch(t, a, f=.26, back=1.5, fade=4.2):
    """It loses its balance at a and falls, faster and faster, for f seconds (1); a foot catches it, hard; then it swings back over the middle and comes to rest."""
    if t <= a:
        return 0.0
    x = t - a - f
    return ((t - a) / f) ** 2 if x < 0 else math.exp(-fade * x) * math.cos(2 * math.pi * back * x)


def tipped(w, k, size=1.0, front=1.0):
    """The body thrown to its left, where legs are missing, by k. front: 1 to the front too, -1 to the back."""
    k *= size
    return plus(w, up=-1.7 * abs(k), roll=15 * k, slide=(2.4 * k, .9 * front * k), pitch=-5 * front * k, yaw=3 * k)


def bow(n):
    """How far the knees of the standing legs are pressed out and up."""
    return .13 * (8 - n)


def plus(w, **k):
    """The body's words with something added to each."""
    w = dict(w)
    for n, v in k.items():
        a = w.get(n)
        w[n] = v if a is None else tuple(x + y for x, y in zip(a, v)) if isinstance(v, tuple) else a + v
    return w


# --- 2 stick: a statue ------------------------------------------------------------------------------------------------------
@shot
def stick(s, t):
    # nothing at all moves; 5.72 to 6.15 its left palp feels twice, by a hair
    k = pulse(t, 5.72, .06, .16) + .7 * pulse(t, 5.94, .05, .18)
    r = Rig(s, H, palps=((4 + 10 * k, 5 * k, -8 + 15 * k), (0, 0, -8)))
    for l, q in homes(s).items():
        r.stand(l, q)
    return r.pose()


# --- 3 rear ----------------------------------------------------------------------------------------------------------------
FRONT = {'l1': (34, 60, 34, 50, 6), 'r1': (6, 56, -2, 44, 6)}


YAW = -12                                           # it turns its front to us


def threat(t):
    """The body and front legs at the top of the threat, t as in `rear`: (words, {leg: angles})."""
    burst = sum(ease(t, a, a + .12) * (1 - ease(t, b - .22, b)) for a, b in ((.75, 1.75), (2.05, 3.50)))
    buzz = burst * math.sin(2 * math.pi * 11 * t)
    b = breath(t, 1.35, .2)
    swell = track(t, [(.5, 0.0), (1.4, .5), (1.9, .4), (3.1, 1.0), (3.7, .9), (4.0, 1.1)])        # it makes itself bigger with every hiss

    def rub(x):                                     # in slowly (.4 s), out quickly (.2 s)
        k = (x / .6) % 1
        return smooth(k / .667) if k < .667 else 1 - smooth((k - .667) / .333)
    pl, pr = rub(t) * burst, rub(t + .27) * burst
    w = dict(pitch=70 + 2.5 * swell + .9 * b + .5 * buzz, up=7 + .5 * swell + .16 * b + .06 * buzz, slide=(.25 * T.noise(1.1 * t, 3), -2.5), yaw=YAW + 2.5 * T.noise(.9 * t, 1),
             belly=(-68 - 3 * b + 3.0 * burst, 0), jaws=26 + 5 * swell + 1.5 * buzz, spread=20 + 6 * swell, fangs=1.55 + .35 * swell,
             palps=tuple((60 + 4 * m + 16 * p + 2.5 * z, 110 - 16 * p, 6 * m - 22 * p + 3 * z) for p, z, m in ((pl, buzz, T.noise(1.3 * t, 11)), (pr, -buzz, T.noise(1.3 * t, 12)))))      # feelers held out to the sides, so that the open fangs stand alone against the sky; they rub along the roots of legs 1
    A = {}
    for i, l in enumerate(('l1', 'r1')):
        a, n, m = FRONT[l], T.noise(1.5 * t, 4 + i), T.noise(1.5 * (t - .14), 4 + i)
        A[l] = [a[0] + 4 * n, a[1] + 3 * n + .5 * swell + .6 * buzz, a[2] + 6 * m, a[3] + 5 * m + .5 * swell + 1.2 * buzz, a[4] + 5 * m]
    return w, A


FALLS, HIT = 4.05, .40                              # the second of `rear` in which it begins to fall, and how long it falls; `strike` begins .15 later
SLAM = dict(pitch=-15, up=.3, roll=0, yaw=0, slide=(0, 4.5), belly=(26, 0), jaws=30, spread=16, fangs=1.25, palps=((60, -40, -70), (60, -40, -70)))      # (feelers drawn in, out of the way: two fangs in the ground, not four feet)


def blend(a, b, k):
    return {n: tuple(tuple(mix(x, y, k) for x, y in zip(u, v)) for u, v in zip(a[n], b[n])) if n == 'palps' else mix(a[n], b[n], k) for n in b}


def falling(x):
    """From the top of the threat down into the ground, x: seconds since it began to fall (less than 0: it stands and leans back for the blow). (words, front legs, the way it looks)"""
    t = FALLS + min(x, HIT)
    w, A = threat(t)
    back = ease(t, FALLS - .30, FALLS - .03)
    w = {'roll': 0, **plus(w, pitch=4 * back, up=.8 * back, slide=(0.0, -1.2 * back), belly=(-4 * back, 0))}
    for q in A.values():
        q[1] += 4 * back
        q[3] += 3 * back
    return blend(w, SLAM, clamp(x / HIT) ** 2.2), A, mix(REAR, H, ease(x, 0, HIT))


def slam(r, x, A):
    """The front legs in that fall: they are thrown down a little behind the body; r1 comes down on the young one, l1 beside, a blink later."""
    p = pin(r.s)
    r.lift('r1', p, A['r1'], 1 - clamp((x - .12) / (HIT - .12)) ** 2, 1 - clamp((x - .17) / (HIT - .17)) ** 2)
    r.lift('l1', r.s.reach('l1', 12, 19, h=H), A['l1'], 1 - clamp((x - .14) / (HIT - .12)) ** 2, 1 - clamp((x - .20) / (HIT - .18)) ** 2)


@shot
def rear(s, t):
    # 0 front legs off the ground, .30 up, .40 over the top, .75 stands; hisses .75-1.75, 2.05-3.50; 3.75-4.02 leans back for the blow; 4.05 begins to fall
    w, A, h = falling(t - FALLS)
    k = track(t, [(-.1, 0.0), (.03, -.05)]) if t < .03 else mix(-.05, 1.0, dash(t, .03, .40)) + .09 * ring_out(t, .30, 1.6, 5)
    s0 = dict(pitch=0, up=0, roll=0, slide=(0, 0), yaw=0, belly=(0, 0), jaws=0, spread=0, fangs=0, palps=((4, 0, -8), (0, 0, -8)))
    late = ease(t, .10, .42)
    b = {}
    for n in s0:
        q = {'fangs': late, 'jaws': late, 'spread': late, 'palps': late}.get(n, k)
        b[n] = tuple(tuple(mix(x, y, q) for x, y in zip(u, v)) for u, v in zip(s0[n], w[n])) if n == 'palps' else mix(s0[n], w[n], q)
    r = Rig(s, h if t > 1 else mix(H, REAR, dash(t, .04, .38)), **b)
    a, z = homes(s, H), homes(s, REAR)
    for l, t0, t1 in (('l2', .10, .30), ('r2', .16, .38), ('l3', .52, .72), ('r3', .62, .82), ('r4', .92, 1.14), ('l4', 1.06, 1.28)):
        r.stand(l, step(t, t0, t1, a[l], z[l], .03))
    if t < 2:
        for l, d in (('l1', 0.0), ('r1', .05)):
            r.lift(l, a[l], A[l], dash(t, d, d + .26) + .16 * ring_out(t, d + .20, 1.9, 5.5), dash(t, d + .06, d + .36) + .22 * ring_out(t, d + .28, 1.9, 5))
    else:
        slam(r, t - FALLS, A)
    return r.pose()


# --- 4 strike ----------------------------------------------------------------------------------------------------------------
def pin(s):
    """Where r1 stands on the young one: it presses the back half of her belly flat. (From the foot's own place in H a little towards the camera of `pinned`, so that it is seen to stand ON her and not behind.)"""
    q = s.stand_at('r1', (0, 0), H)
    return (q[0] + PIN[0], .0065, q[2] + PIN[1])


PIN = (.018, .019)


def struck(s):
    """l1 after the two blows."""
    return s.reach('l1', 14.5, 16.0, h=H)


CALM = dict(up=.6, pitch=4, roll=-1.5, yaw=0, slide=(-1.6, 1.2), belly=(0, 0), jaws=14, spread=0, fangs=.6, palps=((25, 10, 20), (25, 10, 20)))         # as `pinned` begins


@shot
def strike(s, t):
    # it falls 0-.25; .25 it hits (r1 on the young one, l1 at .27); deepest .32; settled .60; fangs out .70-.95 while it sets its feet anew; draws back to 1.06; second jab hits 1.18 to its left, l1 slaps 1.20; up again 1.45-1.98
    w, A, h = falling(t + .15)
    give = ring_out(t, .25, 2.6, 7.5)               # the body goes on down, the legs give, it comes up again
    w = plus(w, up=-2.6 * give, pitch=-7 * give, slide=(0.0, .9 * give), belly=(-16 * ring_out(t, .27, 2.3, 6), 0))
    if t > .6:                                      # out of the ground, back, and once more
        w = blend(w, dict(SLAM, pitch=5, up=1.7, slide=(0, .6), yaw=6, belly=(4, 0), fangs=1.25, jaws=34), ease(t, .68, 1.06))
        w = blend(w, dict(SLAM, pitch=-14, up=.3, slide=(.8, 4.6), yaw=15, belly=(22, 0)), fall(t, 1.06, 1.18))
        g2 = ring_out(t, 1.18, 2.8, 8)
        w = plus(w, up=-1.3 * g2, pitch=-5 * g2, belly=(-9 * g2, 0))
        w = blend(w, CALM, ease(t, 1.45, 2.0))
    r = Rig(s, h, **w)
    a, z = homes(s, REAR), homes(s)
    hit = pulse(t, .23, .07, .30) + .6 * pulse(t, 1.16, .07, .28)
    for l, t0 in (('r2', .64), ('l3', .70), ('r4', .76), ('l2', .82), ('r3', .86), ('l4', .90)):                              # the knees fly out and up: the weight goes through the legs. As it draws back it sets its feet; from 1.10 on they all stay down
        r.stand(l, step(t, t0, t0 + .18, a[l], z[l], .03), (1.1 * hit, 0.0, {'2': .5, '3': 0.0, '4': -.7}[l[1]] * hit))
    slam(r, min(t, .6) + .15, A)
    if t >= .6:                                     # l1 is raised with the body, and slaps down beside
        a = (42, 48, 36, 22, 4)
        if t < 1.06:
            r.lift('l1', s.reach('l1', 12, 19, h=H), a, ease(t, .80, 1.04), ease(t, .84, 1.08))
        else:
            r.lift('l1', struck(s), a, 1 - clamp((t - 1.06) / .13) ** 2, 1 - clamp((t - 1.08) / .12) ** 2)
    return r.pose()


# --- 5 pinned -----------------------------------------------------------------------------------------------------------------
@shot
def pinned(s, t):
    # leans on r1 the whole time; shoves down on it .30-.48 and, harder, 1.15-1.36, holds that till 2.0; 2.10 stands dead still: somebody on the other side; 2.28 throws itself round to its left, l1 up 2.30, SLAPS 2.66;
    # r1 is pulled long and comes off 2.82, hangs over her 3.05, down 3.42 on the left; r2 follows 3.62-3.86
    lean = flow(t, [(0, 0.0), (.30, .25), (.48, -.75), (.80, -.3), (1.13, .1), (1.36, -1.1), (2.0, -1.0), (2.26, -1.05), (2.62, 1.75), (3.1, 1.6), (3.6, .9), (4.3, .7), (5, .7)])       # - onto r1, + away from it, to its left
    shove = ring_out(t, .48, 2.3, 7) * .7 + ring_out(t, 1.36, 2.3, 6)
    turn = flow(t, [(0, 0.0), (.75, -3.0), (1.5, 4.0), (2.26, 5.0), (2.62, 22.0), (3.2, 19.0), (4.3, 17.0), (5, 17.0)])
    slap, land = ring_out(t, 2.64, 2.6, 7), ring_out(t, 3.42, 2.4, 6)
    still = 1 - ease(t, 1.95, 2.12) * (1 - ease(t, 2.26, 2.4))
    b = breath(t, 1.2) * still
    on = clamp(-lean)
    load = clamp(on + .5 * pulse(t, .42, .08, .25) + .4 * pulse(t, 1.30, .08, .3), 0, 1.5) * (1 - ease(t, 2.3, 2.6))
    crouch = pulse(t, 2.14, .14, .16)
    lunge = ease(t, 2.30, 2.62)
    w = plus(CALM, slide=(1.2 * lean + .9 * (lean > 0) * lean + 1.6 * lunge, .9 * T.noise(1.3 * t, 2) * still + 1.8 * lunge - .8 * ease(t, 3.0, 4.0)), up=-1.2 * on - .8 * shove + .2 * b - .6 * crouch - 1.3 * slap - .8 * land, roll=4.0 * lean + 1.5 * lunge - 2 * land - 2 * shove, pitch=-6 * lunge + 1.5 * b - 4 * slap,
             yaw=turn, jaws=12 * lunge, fangs=.5 * lunge + .1 * b, spread=8 * lunge)
    r = Rig(s, H, **w)
    q = homes(s)
    p = pin(s)
    out = s.reach('r1', 13.6, 12.8, h=H)
    if t < 2.82:                                    # (it presses by its knee that gives, the foot goes down by a hair only: she is under it)
        r.stand('r1', (p[0], p[1] - .0016 * load, p[2]), (.3 * load, .2 * load, .1 * load))
    else:                                           # off her: up, a moment in the air over her, then away and down
        up, go = dash(t, 2.82, 3.05), ease(t, 3.02, 3.38)
        c = mix(mix(p, T.add(p, T.ahead(H), -.022), up), out, go)
        r.stand('r1', (c[0], mix(p[1] + .072 * up + .02 * math.sin(math.pi * go), 0.0, fall(t, 3.16, 3.42)), c[2]))
    a = (30, 60, 34, 20, 10)
    if t < 2.5:
        r.lift('l1', struck(s), a, ease(t, 2.28, 2.46), ease(t, 2.32, 2.52))
    else:
        r.lift('l1', s.reach('l1', 20.5, 14.0, h=H), a, 1 - fall(t, 2.50, 2.66), 1 - fall(t, 2.52, 2.67))
    r.stand('r2', steps(t, q['r2'], [(.42, .68, s.reach('r2', 15.6, 8.6, h=H), .035), (3.62, 3.86, s.reach('r2', 15.0, 6.0, h=H), .05)]))
    r.stand('l2', step(t, 2.44, 2.64, q['l2'], s.reach('l2', 17.0, 6.2, h=H), .04))
    for l in ('l3', 'r3', 'l4', 'r4'):
        r.stand(l, q[l])
    return r.pose()


# --- 6 ring -------------------------------------------------------------------------------------------------------------------
def facing(t):
    """The way it looks in the ring: right, slowly over to us, a lunge, and half way back."""
    return flow(t, [(-.2, 112.0), (.25, 112.0), (1.0, 138.0), (1.85, 176.0), (2.15, 180.0), (2.75, 180.0), (3.5, 152.0), (4.2, 136.0)])


def walked(s, t, leg, look, at, phase, period=.92, swing=.30, high=.055, home=None):
    """A foot of a body that turns and shifts: it stands, and once a period it goes to where it will be needed next. None is lifted that already stands right."""
    n = math.floor((t - phase) / period)
    off = home or (abs(s.tiptoe[leg][0]), -s.tiptoe[leg][2])

    def place(i):                                   # where it stands after step i: right for the middle of its stand
        m = phase + i * period + swing + (period - swing) * .5
        return s.reach(leg, *off, at=at(m), h=look(m))
    p, z = place(n - 1), place(n)
    if math.dist(p, z) < .008:                      # (not worth a step: but then it must not glide either)
        return p if t - phase - n * period < swing * .5 else z
    return step(t, phase + n * period, phase + n * period + swing, p, z, high)


@shot
def ring(s, t):
    # turns .2-1.8 from its left (112) to us (180); 1.72 draws back, 2.0 lunges at us, 2.4 back; then turns back to about 140. l1 sweeps .30-.80 and 2.45-2.9, r1 1.05-1.5 and 2.9-3.3
    t *= 4 / 3.4                                    # (made for 4 seconds)
    go = pulse(t, 2.26, .10, .42)
    draw = pulse(t, 2.02, .22, .10)
    at = lambda u: (.02 * math.sin(.9 * u), .02 * math.cos(1.1 * u))  # noqa: E731
    k = .74 + .10 * draw - .30 * go
    b = breath(t, 1.1)
    w = dict(pitch=56 * k + 2 * b, up=6.2 * k + .2 * b, slide=(.5 * T.noise(1.4 * t, 2), -2.5 * k - 1.5 * draw + 5.0 * go), roll=3.5 * T.noise(1.2 * t, 5), yaw=0, belly=(-54 * k - 3 * b, 8 * T.noise(t, 6)),
             jaws=24 + 8 * go, spread=9 + 5 * go, fangs=1.05 + .2 * go, palps=((80, 16, 16 - 20 * go), (80, 16, 16 - 20 * go)))
    look = facing(t)
    r = Rig(s, look, at(t), **w)
    for l, ph in (('r2', .00), ('l3', .10), ('r4', .20), ('l2', .46), ('r3', .56), ('l4', .66)):
        r.stand(l, walked(s, t, l, facing, at, ph - 5 * .92))
    for i, (l, L) in enumerate((('l1', ((.35, .95), (2.9, 3.4))), ('r1', ((1.25, 1.75), (3.4, 3.9))))):
        def swipe(x):                               # out wide, then quickly across the face
            return sum(28 * pulse(x, a, .55 * (z - a), .45 * (z - a)) - 0 for a, z in L), sum(ease(x, a + .5 * (z - a), a + .75 * (z - a)) * (1 - ease(x, a + .8 * (z - a), z + .25)) for a, z in L)
        (o, c), (o2, c2) = swipe(t), swipe(t - .07)
        n, m = T.noise(1.7 * t, 8 + i), T.noise(1.7 * (t - .12), 8 + i)
        r.air(l, (28 - o + 40 * c + 5 * n - 6 * go, 46 + 6 * n + 8 * draw - 26 * go + .3 * o, 24 - o2 + 58 * c2 + 7 * m, 30 + 8 * m + 8 * draw - 30 * go - 14 * c2, 8 + 10 * m))
    return r.pose()


# --- 7 dare -----------------------------------------------------------------------------------------------------------------
@shot
def dare(s, t):
    # r1 hangs in the air, half up; .85 it comes down slowly, 1.45 the tip is on its spot, 1.45-1.9 the weight goes onto it; a slow lean to its right till 3.2; palps tick at 2.55
    b = breath(t, 1.6)
    on = ease(t, 1.42, 2.0)
    lean = ease(t, 1.9, 3.3)
    tick = pulse(t, 2.55, .06, .2)
    w = dict(up=.5 - .5 * on - .3 * lean + .18 * b, pitch=5 - 2 * on - 2 * lean + .6 * b, roll=2.5 * (1 - on) - 3.0 * lean, slide=(1.0 * (1 - on) - .9 * lean, .3 * on + .7 * lean), yaw=-4 * lean, belly=(-2 * b, 0),
             jaws=16 + 3 * b, fangs=.8 + .06 * b, palps=((40 + 9 * tick, -70, -60 - 14 * tick), TUCK[1]))
    r = Rig(s, H, **w)
    q = homes(s)
    for l in T.LEGS:
        if l != 'r1':
            r.stand(l, q[l])
    n = T.noise(2.2 * t, 3) * (1 - on)
    k = 1 - ease(t, .75, 1.45)
    r.lift('r1', q['r1'], (26 + 3 * n, 58 + 2 * n, 22 + 4 * n, -34 + 5 * n, 16), k, 1 - ease(t, .85, 1.45))
    return r.pose()


# --- 8 the count: seven -------------------------------------------------------------------------------------------------------
def shaken(t, a, b, freq, big, lag, base):
    """A leg that shakes ants off between a and b: the thigh swings, the shin comes after it further, the last piece last."""
    def swing(x):
        return wave(x, a, b, freq, .10), wave(x, a, b, freq, .10, 1.1)
    (o, p), (o1, p1), (o2, _) = swing(t), swing(t - lag), swing(t - 2 * lag)
    return (base[0] + .9 * big * p, base[1] + .55 * big * o, base[2] + 1.3 * big * p1, min(base[3] + 1.15 * big * o1, base[1] + .55 * big * o - 6), base[4] + 1.5 * big * o2)


@shot
def count_a(s, t):
    # 0-1.55 all eight, restless; l2 stamps .70-.98; leans off l1 1.55-1.82; l1 up 1.80-2.02; it tips to that side 1.90-2.12 and l2 catches it, over by 2.22; shakes 2.02-2.90; then l1 folded in, held up
    n = flow(t, [(0, 8.0), (1.55, 8.0), (1.82, 6.75), (2.3, 7.0), (9, 7.0)])
    calm = 1 - ease(t, 1.4, 1.6)
    sh = wave(t, 2.02, 2.86, 4.3, .10)
    stamp = ring_out(t, .98, 3.2, 8)
    w = plus(hang(n, t - 3.6), slide=(1.1 * calm * T.noise(1.9 * t, 4) - .5 * sh, .6 * calm * T.noise(1.5 * t, 7)), roll=2.2 * calm * T.noise(1.9 * t, 4) - 1.8 * sh, up=-.7 * stamp - .5 * pulse(t, 1.54, .10, .2), yaw=-2.0 * sh + 3 * calm * T.noise(1.2 * t, 9))
    w = tipped(plus(w, up=.9 * pulse(t, 1.80, .10, .18)), lurch(t, 1.88, .24), 1.0)
    r = Rig(s, COUNT, **w)
    q, z = homes(s, COUNT), spread(s, COUNT, 7)
    for l in T.LEGS:
        r.stand(l, q[l], (bow(n), 0.0, 0.0))
    r.stand('l2', steps(t, q['l2'], [(.70, .98, q['l2'], .11), (2.04, 2.20, z['l2'], .04)]), (bow(n), 0.0, 0.0))
    if t > 1.79:
        A = held('l1', t - 3.6)
        if t < 3.2:
            A = tuple(mix(a, b, ease(t, 2.80, 3.15)) for a, b in zip(shaken(t, 2.02, 2.90, 4.3, 24, .055, (34, 56, 30, 27, 10)), A))
        r.lift('l1', q['l1'], A, dash(t, 1.80, 2.02) + .10 * ring_out(t, 1.98, 3, 8), dash(t, 1.84, 2.10))
    return r.pose()


# --- 9 the rider ------------------------------------------------------------------------------------------------------------
# l1 hangs folded, the thigh goes up first, the shin is torn after it and cracks out: at .42, .98 and 1.56 (the biggest)
THIGH = [(-.3, (32, 56)), (0, (36, 52)), (.20, (52, 30)), (.36, (12, 78)), (.52, (2, 84)), (.76, (54, 28)), (.92, (10, 80)), (1.08, (0, 86)), (1.34, (60, 18)), (1.40, (60, 18)), (1.53, (0, 88)), (1.68, (-10, 92)), (1.90, (24, 62)), (2.12, (36, 54)), (2.4, (36, 54))]
SHIN = [(-.3, (30, 46)), (0, (34, 40)), (.23, (58, -20)), (.33, (40, 0)), (.43, (8, 74)), (.56, (-2, 70)), (.80, (60, -24)), (.89, (44, -2)), (.99, (6, 77)), (1.12, (-4, 72)), (1.38, (68, -27)), (1.46, (56, -14)), (1.57, (-8, 84)), (1.70, (-16, 80)), (1.94, (22, 40)), (2.14, (34, 46)), (2.4, (34, 45))]
HOOK = [(-.3, 8), (.2, 10), (.34, 40), (.47, -14), (.62, 8), (.82, 14), (.92, 42), (1.03, -16), (1.18, 8), (1.38, 18), (1.49, 50), (1.61, -20), (1.8, 14), (2.1, 8)]


@shot
def rider(s, t):
    # l1 whips: sinks folded .20, up, CRACK .43; sinks .76, CRACK .99; sinks deepest 1.34 and waits a hair, the big CRACK 1.57; swings over 1.70, stands again 2.1
    (az, el), (sz, sl) = flow(t, THIGH), flow(t, SHIN)
    w = plus(hang(7, t + 6), roll=-.09 * (el - 54), yaw=.10 * (30 - az), slide=(-.018 * (el - 54), 0.0), up=.010 * (el - 54))
    r = Rig(s, H, **w)
    for l, q in spread(s, H, 7).items():
        r.stand(l, q)
    r.air('l1', (az, el, sz, min(sl, el - 6), flow(t, HOOK)))
    return r.pose()


# --- 10 under ---------------------------------------------------------------------------------------------------------------
@shot
def under(s, t):
    # l1 comes down out of the dark 0-.46 (tip .105 up), waits, draws back a little .66 (.118), comes right down between the jaws 1.04 (.040), its body leaning onto it; stands still; 1.25 they BITE: it jerks 1.25-1.35, whips up 1.35-1.50
    c = s.stand_at('l1', (0, 0), H)
    y = flow(t, [(-.3, .36), (0, .27), (.46, .105), (.56, .102), (.68, .118), (1.04, .040), (1.12, .042), (3, .042)]) + .020 * pulse(t, 1.25, .035, .10) + .004 * wave(t, 1.25, 1.42, 16, .03)
    fwd = flow(t, [(0, .02), (.50, .012), (.68, -.010), (1.04, .0), (3, .0)]) - .012 * pulse(t, 1.25, .04, .12)
    v = T.ahead(H)
    go = ease(t, 1.35, 1.50) ** 1.5
    n = flow(t, [(0, 7.0), (.5, 7.15), (.68, 7.05), (1.06, 7.7), (1.27, 7.7), (1.52, 6.6), (1.95, 7.0), (3, 7.0)])
    fl = .5 * pulse(t, 1.28, .09, .16) + 1.3 * pulse(t, 1.38, .13, .45)                  # it flinches with the bite, then the whole body goes back and up with the leg
    w = plus(hang(n, t + 4), up=.9 + .7 * fl, pitch=5 * fl, roll=-3 * fl, slide=(-1.2 * fl, -1.0 * fl))
    r = Rig(s, H, **w)
    for l, q in spread(s, H, 7).items():
        r.stand(l, q)
    fear = ease(t, 1.08, 1.16) * (1 - ease(t, 1.22, 1.26))
    whip = wave(t, 1.50, 2.3, 3.2, .06) * (1 - ease(t, 1.7, 2.3))
    A = held('l1', t)
    A = (A[0], A[1] + 6 * whip, A[2], A[3] + 15 * whip, A[4])
    r.lift('l1', (c[0] + v[0] * fwd + .0012 * fear * shiver(t, 1), y, c[2] + v[2] * fwd), A, go + .12 * ring_out(t, 1.50, 2.6, 5), ease(t, 1.38, 1.56))
    return r.pose()


# --- 11 the count: six --------------------------------------------------------------------------------------------------------
def knock(t, k, seed):
    """The knee of a leg that trembles."""
    return (.10 * k * shiver(t, seed), 0.0, .16 * k * shiver(t, seed + .4))


def footing(r, places, t, n, tr=0.0, more=0.0, but=()):
    """The legs that stand: their knees bent out by the weight, trembling. r1 trembles most."""
    for l, q in places.items():
        if l not in but:
            k = knock(t, tr * {'r1': 1.6, 'r2': .8, 'l4': 1.0}.get(l, .6), int(l[1]) + (0 if l[0] == 'r' else 4))
            r.stand(l, q, (k[0] + bow(n) + more, 0.0, k[2] + bow(n) * {'1': 1.1, '2': .75, '3': -.5, '4': -.45}[l[1]]))


@shot
def count_b(s, t):
    # l1 feels for the ground .08-.78, pulled back .83-1.0; leans 1.0-1.35; l3 pulls at them 1.10-1.28, not yet; up 1.36-1.62, kicks 1.62-1.95, it stands up tall 1.70; it loses its balance 1.86, falls to that side, caught 2.18 by l4 (2.00-2.18)
    # and r3 (2.12-2.30), swings back over 2.55, a smaller second one 2.85, hangs lower, breathes
    n = flow(t, [(0, 7.0), (1.0, 7.0), (1.35, 6.2), (1.8, 6.3), (2.7, 5.95), (3.2, 6.0), (9, 6.0)])
    L = lurch(t, 1.86, .32, 1.35, 3.0)
    drop = max(0.0, L)
    sh = wave(t, 1.62, 2.00, 3.4, .08)
    feel = feeling(t, .08)
    tired = .3 * ease(t, .5, 3.5)
    tall = pulse(t, 1.66, .18, .22)                 # the leg comes free: for a moment it stands up tall
    w = plus(hang(n, t, tired), roll=-1.8 * sh + 3.0 * feel - 3 * tall, yaw=1.8 * sh, slide=(-.4 * sh + .5 * feel, .4 * feel), up=-.6 * pulse(t, 1.08, .10, .25) - .3 * feel + 1.4 * tall)
    w = tipped(w, L, 1.25, -.35)
    r = Rig(s, COUNT, **w)
    a, z = spread(s, COUNT, 7), spread(s, COUNT, 6)
    a['l4'] = step(t, 2.00, 2.18, a['l4'], z['l4'], .055)
    a['r3'] = step(t, 2.12, 2.30, a['r3'], z['r3'], .035)
    footing(r, a, t, n, .5 * ease(t, 2.1, 2.5), .55 * drop, ('l1', 'l3'))
    r.air('l1', held('l1', t, 0, 1, feel + .2 * drop))
    A = shaken(t, 1.62, 2.02, 3.4, 16, .07, (-24, 70, -48, 58, 28))
    k = ease(t, 1.95, 2.4)
    A = tuple(mix(x, y, k) for x, y in zip(A, held('l3', t - 3.8, 2)))
    if t < 1.08:
        r.stand('l3', a['l3'], (bow(n), 0, 0))
    else:
        r.lift('l3', a['l3'], A, .10 * pulse(t, 1.10, .12, .08) + ease(t, 1.36, 1.60), .08 * pulse(t, 1.12, .12, .08) + ease(t, 1.42, 1.68))
    return r.pose()


# --- 12 the count: five -----------------------------------------------------------------------------------------------------
def five(t, tr, sway=1.15):
    """The body on five legs. tr: how far it trembles; sway: + over to its right, - to the side where nothing stands."""
    return plus(hang(5, t, .6), up=.10 * tr * shiver(t, 1) - .25 * abs(sway), roll=.7 * tr * shiver(t, 2) - 5.5 * sway, pitch=.6 * tr * shiver(t, 3), slide=(.08 * tr * shiver(t, 4) - 1.1 * sway, 0.0), yaw=-1.5 * sway)


SLIPPED = .07                                       # as far as r1 has gone at the end of count_c (of dragged)


def sagging(leg, t, tr, seed=0.0, feel=0.0):
    """A raised leg that gets heavy and trembles."""
    a = held(leg, t, seed, 1, feel)
    return (a[0], a[1] - 2 * tr + 1.0 * tr * shiver(t, seed + 6), a[2], a[3] - 5 * tr + 2.2 * tr * shiver(t - .03, seed + 6), a[4] + 6 * tr)


@shot
def count_c(s, t):
    # l2 pulls at them .30-.52, not yet; comes up slowly .66-1.12, one weak kick; stands tall 1.05; it loses its balance 1.14, nearly lies on its left at 1.54, caught by l4 (1.34-1.54) and r4 (1.52-1.72); then it sways like a chair on two legs:
    # over to its right 2.05, to its left 2.70 (l1 feels for the ground 2.05-2.8, pulled back 2.8-2.97), to its right 3.35 and there it hangs and trembles, more and more; r1 slips by a hair 3.96-4.04
    n = flow(t, [(0, 6.0), (.3, 6.0), (.7, 5.6), (1.2, 5.4), (2.1, 5.0), (9, 5.0)])
    tr = .25 + .35 * ease(t, 1.4, 2.1) + .5 * ease(t, 2.7, 4.0)
    L = lurch(t, 1.14, .40, 1.1, 3.4)
    drop = max(0.0, L)
    sway = flow(t, [(0, 0.0), (1.6, 0.0), (2.05, .9), (2.70, -1.1), (3.35, 1.05), (4.2, 1.15), (6, 1.15)])
    slip = dash(t, 3.96, 4.04)
    feel = feeling(t, 2.05)
    a, b = hang(n, t - 4.2, .3 + .3 * ease(t, .5, 3)), five(t - 4.2, tr, sway)
    w = blend({'spread': 0.0, **a}, b, ease(t, 1.6, 2.1)) if t < 2.1 else b
    w = tipped(plus(w, up=-.5 * pulse(t, .28, .12, .25) - .35 * slip, roll=-.8 * slip), L, 1.5, .3)
    w = plus(w, up=1.3 * pulse(t, .94, .18, .26), roll=-3 * pulse(t, .94, .18, .26))
    r = Rig(s, COUNT, **w)
    a, z = spread(s, COUNT, 6), spread(s, COUNT, 5)
    v = T.unit(a['r1'])
    a['r1'] = T.add(a['r1'], v, .013 * slip)
    a['l4'] = step(t, 1.34, 1.54, a['l4'], z['l4'], .055)
    a['r4'] = step(t, 1.52, 1.72, a['r4'], z['r4'], .035)
    footing(r, a, t - 4.2, n, tr, .7 * drop + .25 * max(0.0, -sway), ('l1', 'l2', 'l3'))
    r.air('l1', sagging('l1', t - 4.2, tr, 0, feel + .2 * drop))
    r.air('l3', sagging('l3', t - 4.2, tr, 2))
    A = list(sagging('l2', t - 4.2, tr, 4, .15 * drop))
    kick = wave(t, .98, 1.4, 2.6, .12)
    A[1] += 7 * kick
    A[3] += 16 * wave(t - .08, .98, 1.4, 2.6, .12)
    if t < .3:
        r.stand('l2', a['l2'], (bow(n), 0, 0))
    else:
        r.lift('l2', a['l2'], A, .12 * pulse(t, .32, .14, .10) + ease(t, .66, 1.08), .09 * pulse(t, .35, .14, .10) + ease(t, .72, 1.16))
    return r.pose()


# --- 13 slip ----------------------------------------------------------------------------------------------------------------
DOWN = dict(up=-2.3, roll=9.0, pitch=-3.0, yaw=0.0, slide=(-1.5, 0.0), belly=(0.0, 0.0), palps=((14, -50, -58), (14, -50, -58)), jaws=12.0, spread=0.0, fangs=.6)


PULLED = T.mul(T.ahead(290), -1)                    # the way she pulls (she looks along 290)


def down(t, amp=1.0):
    """On the ground, breathing slowly; t: seconds since the start of `over` (slip ends with -0)."""
    b = breath(t, 2.0)
    return plus(DOWN, up=.16 * b * amp, belly=(-3.0 * b * amp, 0), jaws=1.5 * b * amp, fangs=.05 * b * amp)


@shot
def slip(s, t):
    # tugs .32-.44, .78-.92; 1.18-1.32 the foot goes. It hangs in the balance 1.28-1.60, up on its last legs, and tips, slowly at first: one sees that it is lost. Falls 1.58-2.05: its right front hits first (1.95), then the rest (2.05).
    # l1 lands 2.02, l2 2.08, l3 2.16, their knees go on out; the body bounces once 2.05-2.42, a little one to 2.6. Pushes up 2.95-3.30, gives up 3.32-3.55
    # r1 goes the way the young one pulls, to the right and across the picture: a little, a little more, then away; only in the fall (1.62-2.05) it is pushed out to where it stays
    gone = .028 * dash(t, .32, .44) + .036 * dash(t, .78, .92) + .066 * dash(t, 1.18, 1.36)
    tug = lambda a: pulse(t, a, .08, .36)  # noqa: E731
    tr = 1.1 - 1.1 * ease(t, 1.2, 1.5)
    up = ease(t, 1.18, 1.38) * (1 - ease(t, 1.60, 1.95))
    lost = clamp((t - 1.24) / .78) ** 1.6 * (1 - ease(t, 1.95, 2.10))                 # the tilt: slowly, then faster and faster
    w = plus(five(t, tr), up=-.3 * tug(.34) - .1 * tug(.80) + 1.2 * up + 1.6 * lost, roll=-1.5 * tug(.34) - 2.0 * tug(.80) + 2.5 * up - 26 * lost, pitch=-2.5 * tug(.34) - 4 * tug(.80) + 4 * up - 15 * lost,
             slide=(-.4 * tug(.80) - 2.2 * lost, .5 * tug(.80) + 2.0 * lost), fangs=.3 * tug(.80) + .5 * lost, jaws=8 * tug(.80) + 14 * lost)
    w = blend(w, down(t - 4.0), clamp((t - 1.58) / .47) ** 2.4)
    x = t - 2.05
    bounce = (math.sin(math.pi * x / .36) if 0 < x < .36 else .3 * math.sin(math.pi * (x - .36) / .20) if .36 <= x < .56 else 0.0)
    w = plus(w, up=1.35 * bounce, pitch=2.5 * bounce, roll=4 * bounce, belly=(-7 * bounce + 9 * pulse(t, 2.03, .04, .22), 0))
    push = ease(t, 2.92, 3.28) * (1 - fall(t, 3.32, 3.55))
    w = plus(w, up=1.7 * push + .10 * push * shiver(t, 3) - .35 * ring_out(t, 3.55, 2.2, 7), pitch=4 * push, roll=-4 * push + .8 * push * shiver(t, 5), belly=(-4 * push, 0))
    r = Rig(s, H, **w)
    a, z = spread(s, H, 5), wide(s)
    a['r1'] = mix(T.add(dragged(s, SLIPPED), PULLED, gone), dragged(s, 1.0), ease(t, 1.62, 2.05))
    splay = pulse(t, 2.05, .12, .5)
    footing(r, a, t, mix(5, 8, ease(t, 1.7, 2.3)), tr + .7 * push, .9 * splay, ('l1', 'l2', 'l3'))
    for l, t0, t1, seed in (('l1', 1.58, 2.02, 0), ('l2', 1.64, 2.08, 4), ('l3', 1.70, 2.16, 2)):
        if t >= t1:
            n = knock(t, push, int(l[1]) + 5)
            r.stand(l, z[l], (n[0] + .5 * pulse(t, t1, .08, .4), n[1], n[2]))
        else:
            A = list(sagging(l, t, tr, seed))
            A[1] += 6 * tug(.80) - 10 * up
            A[3] += 9 * tug(.84) + 8 * up + 10 * lost
            A[4] -= 24 * up
            r.lift(l, z[l], A, 1 - clamp((t - t0) / (t1 - t0)) ** 2.2, 1 - clamp((t - t0 - .04) / (t1 - t0 - .04)) ** 2.2)
    return r.pose()


# --- 14 over, 15 last --------------------------------------------------------------------------------------------------------
@shot
def over(s, t):
    # slow breaths; one weak try .40-.90, sinks .90-1.15; a leg twitches (r2 1.35, l1 1.60); from 1.8 on only a small breath
    up = ease(t, .40, .86) * (1 - fall(t, .90, 1.14))
    w = plus(down(t, 1 - .55 * ease(t, 1.3, 1.8)), up=1.1 * up + .08 * up * shiver(t, 1) - .25 * ring_out(t, 1.14, 2.2, 7), roll=-3.0 * up, pitch=2.5 * up, belly=(-3 * up, 0.0))
    r = Rig(s, H, **w)
    for l, q in wide(s).items():
        j = {'r2': pulse(t, 1.35, .05, .25), 'l1': pulse(t, 1.55, .05, .22)}.get(l, 0.0)
        n = knock(t, .9 * up, int(l[1]))
        r.stand(l, q, (n[0] + .25 * j, 0.0, n[2] + .35 * j))
    return r.pose()


@shot
def last(s, t):
    # 1.00 the jaws close: a jolt through everything (the front body goes up 1.00-1.19, back 1.55, a smaller one 1.6); the fangs open a little after it, 1.07-1.27, wide till 1.5; the body goes down till 2.25, the fangs shut slowest of all, 1.55-2.45;
    # the body sinks by a hair 1.8-2.35; then nothing moves (`fold` goes on from here)
    j = pulse(t, 1.00, .19, .36) + .35 * pulse(t, 1.56, .10, .26)
    wide_, out = ease(t, 1.00, 1.19), ease(t, 1.07, 1.27)
    shut, home = ease(t, 1.50, 2.25), ease(t, 1.55, 2.45)
    sink = ease(t, 1.80, 2.35)
    life = 1 - shut
    w = plus(down(t + 4.0, .45 * (1 - sink)), up=1.3 * j + 1.4 * wide_ * life - .35 * sink, pitch=5.0 * j + 9.0 * wide_ * life - 1.0 * sink, roll=-5 * j, belly=(-7 * j - 13 * wide_ * life, 0.0))
    w['fangs'] = mix(mix(w['fangs'], 1.3, out), 0.0, home)
    w['jaws'] = mix(mix(w['jaws'], 56.0, out), 0.0, home)
    w['spread'] = 14 * out * (1 - home)
    o = 30 * wide_ * life
    w['palps'] = ((14 + 1.5 * o - 14 * shut, -50 + .7 * o - 2 * shut, -58 - 8 * shut), (14 + 1.4 * o - 14 * shut, -50 + .6 * o - 2 * shut, -58 - 8 * shut))
    r = Rig(s, H, **w)
    for i, (l, q) in enumerate(wide(s).items()):
        k = pulse(t, 1.01 + .010 * i, .14, .4) + .4 * pulse(t, 1.57 + .01 * i, .09, .25)
        r.stand(l, q, (-.30 * k, 0.0, (.45 if i % 2 else -.45) * k))
    return r.pose()


# --- 16 fold ----------------------------------------------------------------------------------------------------------------
# where it all ends, like a closed hand that lies on the ground: (az, el) of the thigh, out and forward of the tip. The body lies on its belly, the knees stand evenly round it, and every foot comes back in close beside
# its own hip. Nothing goes through anything (searched for with a check of every box against every other; try others only with such a check)
IN = {'1': (55, 66, 3.92, 6.70), '2': (17, 65, 5.11, 3.84), '3': (-13, 68, 5.16, .42), '4': (-47, 68, 4.22, -2.98)}


def curl(r, leg, q, k, kt, high):
    """A leg between standing at q (0) and drawn in (1). k: its tip, that comes over the ground; kt: its thigh, that goes up first; the last piece bends in as far as it must."""
    w = 1 if leg[0] == 'l' else -1
    az, el, out, fwd = IN[leg[1]]
    p = mix(q, r.s.reach(leg, out, fwd, h=r.h), k)
    p = (p[0], high * math.sin(math.pi * k), p[2])
    a = r.angles(leg, q)
    least = mix(r.sole(leg, q), 24.0, k)
    la, far = r.long(leg, least)
    u = _dir(w, mix(a[0], az, kt), mix(a[1], el, kt))
    hip, tip = r.hip(leg), r.own(p)
    need = min(math.dist([h + la * v for h, v in zip(hip, u)], tip), far)
    lo, hi = least, 150.0
    for _ in range(30):
        m = (lo + hi) / 2
        lo, hi = (m, hi) if r.long(leg, m)[1] > need else (lo, m)
    d = da.mk.unit(da.sub(tip, hip))
    c = sum(x * y for x, y in zip(u, d))
    r.feet[leg], r.ankles[leg] = p, -lo
    r._knee(leg, [x - c * y for x, y in zip(u, d)])


@shot
def fold(s, t):
    # exactly as `last` leaves it, belly on the ground; nothing till .9 (they climb down from its legs). The knees rise first (1.0), then the feet come in over the ground, one after the other, slower and slower: all but r1 are in at 4.3-4.4,
    # r1, the young one's foot, at 4.65. The body stays down all the time and only levels out, very slowly (somebody stands on it). Last sigh: up by a hair 4.75-5.0, sinks lower than before till 5.5. Then nothing moves
    keys = [(0, 0.0), (.16, .10), (.45, .52), (.74, .87), (1, 1.0)]
    w1 = dict(up=-2.45, roll=0.0, pitch=0.0, yaw=0.0, slide=(-.4, 0.0), belly=(2.0, 0.0), palps=((34, -66, -66), (34, -66, -66)), jaws=0.0, spread=0.0, fangs=0.0)
    w = blend(last_words(), w1, ease(t, 1.5, 4.5))
    sigh = ease(t, 4.72, 5.0) * (1 - ease(t, 5.0, 5.5))
    w = plus(w, up=.22 * sigh - .16 * ease(t, 5.0, 5.5), belly=(-2.0 * sigh, 0.0))
    r = Rig(s, H, **w)
    for l, q in wide(s).items():
        a, b = {'l1': (.95, 4.3), 'l2': (1.05, 4.25), 'l3': (1.12, 4.35), 'l4': (1.25, 4.4), 'r2': (1.0, 4.3), 'r3': (1.16, 4.35), 'r4': (1.3, 4.4), 'r1': (1.7, 4.65)}[l]
        curl(r, l, q, flow((t - a - .15) / (b - a - .15), keys), flow((t - a) / (.8 * (b - a)), keys), .014)
    return r.pose()


def last_words():
    """The body as `last` leaves it."""
    return {**DOWN, 'up': -2.65, 'pitch': -4.0, 'jaws': 0.0, 'fangs': 0.0, 'palps': ((0, -52, -66), (0, -52, -66))}
