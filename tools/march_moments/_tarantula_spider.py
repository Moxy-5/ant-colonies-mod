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
        return [-(d[0] * self.r[0] + d[1] * self.r[2]) / U, q[1] / U + .45, -(d[0] * self.f[0] + d[1] * self.f[2]) / U]

    def world(self, p):
        x, z = p[0], p[2]
        return (self.at[0] + U * (-x * self.r[0] - z * self.f[0]), (p[1] - .45) * U, self.at[1] + U * (-x * self.r[2] - z * self.f[2]))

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

    def stand(self, leg, q, knee=None, bend=0.0):
        """knee: (out, up, forward) added to the way its knee goes: trembling, a jerk."""
        self.feet[leg] = q
        if bend:
            self.ankles[leg] = -bend
        if knee:
            w = 1 if leg[0] == 'l' else -1
            v = self._pole(leg, self.own(q))
            self._knee(leg, [v[0] + w * knee[0], v[1] + knee[1], v[2] - knee[2]])
        return self

    def angles(self, leg, q):
        """The angles of a leg that stands at q."""
        w, hip, goal = 1 if leg[0] == 'l' else -1, self.hip(leg), self.own(q)
        la, lb = self.long(leg)
        knee, tip, _ = da.mk.two_bone(hip, la, lb, goal, self._pole(leg, goal), reach=.997)
        return (*_ang(w, da.sub(knee, hip)), *_ang(w, da.sub(tip, knee)), 0.0)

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
        self.ankles[leg] = -bend                    # (the kit's own word bends it outwards when it is positive)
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
        return self.s.pose(at=self.at, h=self.h, feet=self.feet, poles=self.poles, ankles=self.ankles, **self.w)


# --- where its feet stand ---------------------------------------------------------------------------------------------------
def homes(s, h=H):
    return {l: s.stand_at(l, (0, 0), h) for l in T.LEGS}


# out and forward (model units) of the feet that move over to fill the gap while others are held up
FILL = {'l4': (13.0, -12.2), 'r3': (17.2, -2.2)}
FILL2 = {'l4': (14.4, -10.0)}


def spread(s, h, n):
    """The feet as they stand when n legs are left (8, 7: as at home; 6: l4 and r3 have moved over; 5: l4 once more). The places of the raised legs are their homes: there the ants wait."""
    f = homes(s, h)
    for k, L in ((6, FILL), (5, FILL2)):
        if n <= k:
            f.update({l: s.reach(l, *v, h=h) for l, v in L.items()})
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


# the raised legs, held up for good: like three fingers
UP = {'l1': (36, 54, 34, 45, 8), 'l2': (4, 62, 4, 53, 8), 'l3': (-40, 68, -40, 58, 8)}


def held(leg, t, seed=0.0, amp=1.0):
    """The leg held up: it is never quite still."""
    a = UP[leg]
    n, m = T.noise(1.6 * t, seed), T.noise(1.6 * (t - .12), seed)
    return (a[0] + 1.5 * n * amp, a[1] + 1.6 * n * amp, a[2] + 2.2 * m * amp, a[3] + 2.6 * m * amp, a[4] + 4 * m * amp)


def leaned(k, t=0.0, tired=0.0):
    """The body over the legs that stand: k 0 to 1 as in the board's stance; tired: it hangs lower."""
    b = breath(t, 1.5 - .3 * tired)
    return dict(up=.6 + 1.0 * k - 1.1 * tired + .16 * b, roll=20 * k, slide=(-3.7 * k, 0.0), pitch=4 + 4 * k - 2 * tired, belly=(-2.0 * b - 3 * tired, 0.0), palps=TUCK, jaws=6.0, fangs=.2 + .05 * b)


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
    # nothing at all moves; 6.30 to 6.75 its left palp feels twice, by a hair
    k = pulse(t, 6.30, .06, .16) + .7 * pulse(t, 6.52, .05, .18)
    r = Rig(s, H, palps=((4 + 13 * k, 0, -16 * k), (0, 4, 0)))
    for l, q in homes(s).items():
        r.stand(l, q)
    return r.pose()


# --- 3 rear ----------------------------------------------------------------------------------------------------------------
FRONT = {'l1': (30, 62, 26, 50, 6), 'r1': (24, 58, 20, 44, 6)}


def threat(t):
    """The body and front legs at the top of the threat, t as in `rear`: (words, {leg: angles})."""
    burst = sum(ease(t, a, a + .12) * (1 - ease(t, b - .22, b)) for a, b in ((.80, 1.85), (2.15, 3.35), (3.80, 4.55)))
    buzz = burst * math.sin(2 * math.pi * 11 * t)
    b = breath(t, 1.35, .2)
    swell = track(t, [(.5, 0.0), (1.4, .35), (1.9, .25), (2.8, .7), (3.5, .55), (4.3, 1.0), (4.8, 1.1)])        # it makes itself bigger with every hiss

    def rub(x):                                     # in slowly (.4 s), out quickly (.2 s)
        k = (x / .6) % 1
        return smooth(k / .667) if k < .667 else 1 - smooth((k - .667) / .333)
    pl, pr = rub(t) * burst, rub(t + .27) * burst
    w = dict(pitch=70 + 2.5 * swell + .9 * b + .5 * buzz, up=7 + .5 * swell + .16 * b + .06 * buzz, slide=(.25 * T.noise(1.1 * t, 3), -2.5), yaw=2.5 * T.noise(.9 * t, 1),
             belly=(-68 - 3 * b + 3.0 * burst, 0), jaws=30 + 6 * swell + 1.5 * buzz, spread=13 + 5 * swell, fangs=1.0 + .26 * swell,
             palps=tuple((82 + 4 * m - 36 * p + 2.5 * z, 14 + 32 * p, 22 + 6 * m - 56 * p + 3 * z) for p, z, m in ((pl, buzz, T.noise(1.3 * t, 11)), (pr, -buzz, T.noise(1.3 * t, 12)))))      # held high beside the open fangs; they rub down along the roots of legs 1
    A = {}
    for i, l in enumerate(('l1', 'r1')):
        a, n, m = FRONT[l], T.noise(1.5 * t, 4 + i), T.noise(1.5 * (t - .14), 4 + i)
        A[l] = [a[0] + 4 * n, a[1] + 3 * n + .5 * swell + .6 * buzz, a[2] + 6 * m, a[3] + 5 * m + .5 * swell + 1.2 * buzz, a[4] + 5 * m]
    return w, A


def topple(t):
    """The fall, one clock for `rear` and `strike`: 0 where it begins to fall, .30 where it hits (0 to 1, the front legs a little behind)."""
    return clamp(t / .30) ** 2.2, clamp((t - .05) / .25) ** 1.8


@shot
def rear(s, t):
    # 0 front legs off the ground, .30 up, .40 over the top, .75 stands; hisses .80-1.85, 2.15-3.35, 3.80-4.55; 4.60 leans back for the blow; 4.85 begins to fall
    w, A = threat(t)
    k = track(t, [(-.1, 0.0), (.03, -.05)]) if t < .03 else mix(-.05, 1.0, dash(t, .03, .40)) + .09 * ring_out(t, .30, 1.6, 5)
    back = ease(t, 4.58, 4.82)
    f, _ = topple(t - 4.85)
    s0 = dict(pitch=0, up=0, slide=(0, 0), yaw=0, belly=(0, 0), jaws=0, spread=0, fangs=0, palps=((4, 0, 0), (0, 4, 0)))
    late = ease(t, .10, .42)
    b = {}
    for n in s0:
        q = {'fangs': late, 'jaws': late, 'spread': late, 'palps': late}.get(n, k)
        b[n] = tuple(tuple(mix(x, y, q) for x, y in zip(u, v)) for u, v in zip(s0[n], w[n])) if n == 'palps' else mix(s0[n], w[n], q)
    b = plus(b, pitch=4 * back - 95 * f, up=.7 * back - 2 * f, slide=(0.0, -1.0 * back + 5 * f), belly=(-4 * back + 60 * f, 0))
    h = mix(H, REAR, dash(t, .04, .38))
    r = Rig(s, h, **b)
    a, z = homes(s, H), homes(s, REAR)
    for l, t0, t1 in (('l2', .10, .30), ('r2', .16, .38), ('l3', .52, .72), ('r3', .62, .82), ('r4', .92, 1.14), ('l4', 1.06, 1.28)):
        r.stand(l, step(t, t0, t1, a[l], z[l], .03))
    for l, d in (('l1', 0.0), ('r1', .05)):
        q = A[l]
        q[1] += 5 * back
        q[3] += 3 * back
        r.lift(l, a[l], q, dash(t, d, d + .26) + .16 * ring_out(t, d + .20, 1.9, 5.5), dash(t, d + .06, d + .36) + .22 * ring_out(t, d + .28, 1.9, 5))
    return r.pose()


# --- 4 strike ----------------------------------------------------------------------------------------------------------------
def pin(s):
    """Where r1 stands on the young one: her back is under it."""
    q = s.stand_at('r1', (0, 0), H)
    return (q[0], .009, q[2])


def struck(s):
    """l1 after the two blows."""
    return s.reach('l1', 14.5, 16.0, h=H)


CALM = dict(up=.6, pitch=4, roll=0, yaw=0, slide=(0, 0), belly=(0, 0), jaws=14, spread=0, fangs=.6, palps=((25, 10, 20), (25, 10, 20)))         # as `pinned` begins


def blend(a, b, k):
    return {n: tuple(tuple(mix(x, y, k) for x, y in zip(u, v)) for u, v in zip(a[n], b[n])) if n == 'palps' else mix(a[n], b[n], k) for n in b}


@shot
def strike(s, t):
    # .15 it hits (r1 on the young one, l1 at .17); deepest .21; settled .50; fangs out .62-.85; draws back to .98; second jab hits 1.10 to its left, l1 slaps 1.12; up again 1.35-1.9
    f, g = topple(t + .15)
    top, A = threat(4.85)
    top = {**{'roll': 0}, **plus(top, pitch=4, up=.7, slide=(0.0, -1.0), belly=(-4, 0))}
    down = dict(pitch=-15, up=.3, roll=0, yaw=0, slide=(0, 4.5), belly=(26, 0), jaws=30, spread=10, fangs=1.2, palps=((30, 24, -20), (30, 24, -20)))
    w = blend(top, down, f)
    give = ring_out(t, .15, 2.6, 7.5)               # the body goes on down, the legs give, it comes up again
    w = plus(w, up=-2.3 * give, pitch=-7 * give, slide=(0.0, .9 * give), belly=(-16 * ring_out(t, .17, 2.3, 6), 0))
    if t > .5:                                      # out of the ground, back, and once more
        w = blend(w, dict(down, pitch=5, up=1.7, slide=(0, .6), yaw=6, belly=(4, 0), fangs=1.25, jaws=34), ease(t, .60, .98))
        w = blend(w, dict(down, pitch=-14, up=.3, slide=(.8, 4.6), yaw=15, belly=(22, 0)), fall(t, .98, 1.10))
        g2 = ring_out(t, 1.10, 2.8, 8)
        w = plus(w, up=-1.3 * g2, pitch=-5 * g2, belly=(-9 * g2, 0))
        w = blend(w, CALM, ease(t, 1.38, 1.98))
    r = Rig(s, mix(REAR + 4, H, ease(t, -.05, .15)), **w)
    q = homes(s)
    hit = pulse(t, .13, .07, .30) + .6 * pulse(t, 1.08, .07, .28)
    for l in STANDING:                              # the knees fly out and up: the weight goes through the legs
        r.stand(l, q[l], (1.1 * hit, 0.0, {'2': .5, '3': 0.0, '4': -.7}[l[1]] * hit))
    p = pin(s)
    r.lift('r1', (p[0], p[1] + .006 * (1 - ease(t, .15, .3)), p[2]), A['r1'], 1 - clamp((t + .10) / .25) ** 2, 1 - clamp((t + .06) / .21) ** 2)
    first = s.reach('l1', 12, 19, h=H)
    if t < .5:
        r.lift('l1', first, A['l1'], 1 - clamp((t + .08) / .25) ** 2, 1 - clamp((t + .04) / .21) ** 2)
    else:                                           # it is raised with the body, and slaps down beside
        a = (42, 48, 36, 22, 4)
        up = ease(t, .72, .96)
        if t < .98:
            r.lift('l1', first, a, up, ease(t, .76, 1.0))
        else:
            r.lift('l1', struck(s), a, 1 - clamp((t - .98) / .13) ** 2, 1 - clamp((t - 1.0) / .12) ** 2)
    return r.pose()


# --- 5 pinned -----------------------------------------------------------------------------------------------------------------
@shot
def pinned(s, t):
    # it shoves .30-.80 to its left, 1.30-1.65 leans its weight onto r1 (presses), jerks at 1.95, 2.55-2.85 takes the weight off, r1 comes off 2.88, hangs over her 3.10, down 3.46 on the left; then l1, r2 follow
    lean = flow(t, [(0, 0.0), (.30, 0.0), (.75, .8), (1.15, .5), (1.60, -1.0), (1.90, -.75), (2.05, -.95), (2.45, -.7), (2.85, 1.0), (3.2, .9), (3.55, -.5), (4.1, 0.0), (4.6, .1)])       # + away from r1
    jerk = pulse(t, 1.92, .05, .22)
    land = ring_out(t, 3.46, 2.4, 6)
    b = breath(t, 1.2)
    w = plus(CALM, slide=(2.0 * lean, .9 * T.noise(1.3 * t, 2) + 1.6 * jerk + 1.5 * ease(t, 2.9, 3.6)), up=.5 * lean + .2 * b - .9 * jerk - 1.0 * land, roll=-3.0 * lean - 2 * land, pitch=-5 * jerk + 1.5 * b,
             yaw=-5 * ease(t, .3, .8) + 9 * ease(t, 1.3, 1.95) - 4 * ease(t, 2.6, 3.4), jaws=8 * jerk, fangs=.35 * jerk + .1 * b)
    r = Rig(s, H, **w)
    q = homes(s)
    q['l1'] = struck(s)
    p = pin(s)
    press = -.004 * clamp(-lean) - .003 * jerk
    out = s.reach('r1', 15.5, 17.0, h=H)
    if t < 2.88:
        r.stand('r1', (p[0], p[1] + press, p[2]))
    else:                                           # off her: up, a moment in the air over her, then forward and down
        up, go = dash(t, 2.88, 3.12), ease(t, 3.10, 3.42)
        c = mix(mix(p, T.add(p, T.ahead(H), -.022), up), out, go)
        r.stand('r1', (c[0], mix(p[1] + .072 * up + .02 * math.sin(math.pi * go), 0.0, fall(t, 3.20, 3.46)), c[2]))
    r.stand('l1', steps(t, q['l1'], [(3.70, 3.98, s.reach('l1', 11, 16.5, h=H), .05)]))
    r.stand('r2', steps(t, q['r2'], [(.42, .68, s.reach('r2', 15.6, 8.6, h=H), .035), (3.95, 4.22, s.reach('r2', 16.4, 9.6, h=H), .05)]))
    for l in ('l2', 'l3', 'r3', 'l4', 'r4'):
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
    # turns .25-2.0 from its left (112) to us (180); 2.15 draws back, 2.30 lunges at us, 2.42 back; 2.8-4.0 turns back. l1 sweeps .35-.95 and 2.9-3.4, r1 1.25-1.75 and 3.4-3.9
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
    w = dict(up=.5 - .5 * on - .3 * lean + .18 * b, pitch=5 - 2 * on - 2 * lean + .6 * b, roll=-2.5 * (1 - on) + 3.0 * lean, slide=(1.0 * (1 - on) - .9 * lean, .3 * on + .7 * lean), yaw=-4 * lean, belly=(-2 * b, 0),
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


def seven_end(t):
    """The body at the end of count_a and the start of count_b; t: seconds after the cut."""
    return leaned(.3, t + 6.0)


@shot
def count_a(s, t):
    # 0-1.55 all eight, restless; l2 stamps .70-.98; leans off l1 1.60-1.82; l1 up 1.80-2.02; shakes 2.02-2.86; high and still to 3.25; goes down 3.25-3.95; hangs over the jaws 3.95-4.22; snatched up 4.22-4.42, for good
    lean = flow(t, [(0, 0.0), (1.58, 0.0), (1.84, .42), (2.2, .34), (2.9, .30), (3.3, .28), (3.95, .08), (4.2, .10), (4.42, .40), (4.8, .30), (9, .30)])
    w = leaned(lean, t + .5)
    calm = 1 - ease(t, 1.4, 1.6)
    sh = wave(t, 2.02, 2.86, 4.3, .10)
    stamp = ring_out(t, .98, 3.2, 8)
    rec = ring_out(t, 4.40, 2.2, 5)
    w = plus(w, slide=(1.1 * calm * T.noise(1.9 * t, 4) - .5 * sh, .6 * calm * T.noise(1.5 * t, 7) - .4 * rec), roll=2.2 * calm * T.noise(1.9 * t, 4) - 1.8 * sh + 2.5 * rec, up=-.7 * stamp - .5 * pulse(t, 1.56, .10, .2), yaw=-2.0 * sh + 3 * calm * T.noise(1.2 * t, 9))
    r = Rig(s, COUNT, **w)
    q = homes(s, COUNT)
    for l in T.LEGS:
        r.stand(l, q[l])
    r.stand('l2', steps(t, q['l2'], [(.70, .98, q['l2'], .11)]))
    A = shaken(t, 2.02, 2.90, 4.3, 24, .055, (34, 54, 30, 26, 6)) if t < 3.1 else held('l1', t)
    if t >= 2.86:
        k = ease(t, 2.86, 3.2)
        A = tuple(mix(a, b, k) for a, b in zip(shaken(t, 2.02, 2.90, 4.3, 24, .055, (34, 54, 30, 26, 6)), held('l1', t - 5.5)))
    hover = T.add(q['l1'], (0, .088 - .014 * pulse(t, 4.0, .10, .12), 0))
    if t < 1.79:
        pass
    elif t < 3.2:
        r.lift('l1', q['l1'], A, dash(t, 1.80, 2.02) + .10 * ring_out(t, 1.98, 3, 8), dash(t, 1.84, 2.10))
    else:
        up = dash(t, 4.20, 4.40) + .10 * ring_out(t, 4.36, 2.4, 5)
        k = 1 - ease(t, 3.22, 3.95) + (up if t > 4.2 else 0)
        ks = 1 - ease(t, 3.30, 3.98) + (dash(t, 4.23, 4.47) + .14 * ring_out(t, 4.42, 2.4, 5) if t > 4.23 else 0)
        r.lift('l1', hover, A, k, ks)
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
    w = plus(leaned(.3, t + 6), roll=-.09 * (el - 54), yaw=.10 * (30 - az), slide=(-.018 * (el - 54), 0.0), up=.010 * (el - 54))
    r = Rig(s, H, **w)
    for l, q in homes(s).items():
        r.stand(l, q)
    r.air('l1', (az, el, sz, min(sl, el - 6), flow(t, HOOK)))
    return r.pose()


# --- 10 the count: six --------------------------------------------------------------------------------------------------------
@shot
def count_b(s, t):
    # stands on seven; .70-1.05 leans further; l3 up 1.05-1.45 (heavy); shakes 1.55-2.50, slower; tries down 2.75-3.05, no: up 3.10-3.45; l4 steps over 3.45-3.78, r3 out 3.92-4.18
    lean = flow(t, [(0, .30), (.65, .30), (1.05, .70), (1.5, .58), (2.5, .56), (3.0, .50), (3.5, .72), (3.95, .65), (9, .65)])
    sh = wave(t, 1.55, 2.50, 3.2, .14)
    w = plus(leaned(lean, t + 6.0, .25 * ease(t, .5, 4)), roll=-1.6 * sh, yaw=1.8 * sh, slide=(-.4 * sh, 0.0), up=-.6 * pulse(t, .72, .25, .25) - .5 * ring_out(t, 3.78, 2.2, 6))
    r = Rig(s, COUNT, **w)
    a, z = homes(s, COUNT), spread(s, COUNT, 6)
    for l in ('r1', 'r2', 'l2', 'r4'):
        r.stand(l, a[l])
    r.stand('l4', step(t, 3.45, 3.78, a['l4'], z['l4'], .05))
    r.stand('r3', step(t, 3.92, 4.18, a['r3'], z['r3'], .035))
    n = list(held('l1', t))
    n[3] -= 5 * wave(t, 1.6, 2.6, 3.2, .14)                  # the other one swings along
    r.air('l1', n)
    if t < 1.05:
        r.stand('l3', a['l3'])
    else:
        A = shaken(t, 1.55, 2.54, 3.2, 20, .075, (-32, 56, -30, 28, 6))
        k = ease(t, 2.5, 2.8)
        A = tuple(mix(x, y, k) for x, y in zip(A, held('l3', t - 4.5, 2)))
        sag = pulse(t, 2.72, .33, .40)
        r.lift('l3', a['l3'], A, ease(t, 1.05, 1.42) - .42 * sag, ease(t, 1.13, 1.52) - .52 * pulse(t, 2.78, .33, .42))
    return r.pose()


# --- 11 under ---------------------------------------------------------------------------------------------------------------
@shot
def under(s, t):
    # l1 comes down 0-.50 (tip .13 up), feels .62-.78 (.095), back .90 (.115), feels lower .95-1.15 (.075), stands still over the jaws, SNATCHED 1.34-1.50
    c = s.stand_at('l1', (0, 0), H)
    y = flow(t, [(-.3, .30), (0, .235), (.48, .130), (.60, .132), (.78, .092), (.90, .114), (1.14, .066), (1.20, .070), (2.5, .070)])
    fwd = flow(t, [(0, 0.0), (.60, .0), (.78, .012), (.92, -.010), (1.14, .004), (3, .004)])
    v = T.ahead(H)
    go = dash(t, 1.34, 1.50)
    w = plus(leaned(.65 - .14 * ease(t, 0, 1.0) + .30 * go - .16 * ease(t, 1.5, 1.9), t + 4, .3), up=.8 * go * (1 - ease(t, 1.5, 1.9)), pitch=6 * go * (1 - ease(t, 1.5, 1.9)))
    r = Rig(s, H, **w)
    q = spread(s, H, 6)
    for l in ('r1', 'r2', 'r3', 'r4', 'l2', 'l4'):
        r.stand(l, q[l])
    r.air('l3', held('l3', t, 2))
    r.lift('l1', (c[0] + v[0] * fwd, y, c[2] + v[2] * fwd), held('l1', t), go + .12 * ring_out(t, 1.46, 2.6, 5), dash(t, 1.37, 1.56) + .18 * ring_out(t, 1.52, 2.6, 5))
    return r.pose()


# --- 12 the count: five -----------------------------------------------------------------------------------------------------
def five(t, k):
    """The body on five legs, k: how far it trembles."""
    return plus(leaned(1.0, t, .45), up=.10 * k * shiver(t, 1), roll=.7 * k * shiver(t, 2), pitch=.6 * k * shiver(t, 3), slide=(.08 * k * shiver(t, 4), 0.0))


def knock(t, k, seed):
    """The knee of a leg that trembles."""
    return (.10 * k * shiver(t, seed), 0.0, .16 * k * shiver(t, seed + .4))


SLIPPED = .07                                       # as far as r1 has gone at the end of count_c (of dragged)


@shot
def count_c(s, t):
    # stands on six; l4 steps over .45-.80; leans 0.8-1.5; l2 comes off 1.40, sticks 1.55-1.75, up 1.75-2.45; shakes weakly 2.60-3.30; deep lean 3.2; trembles from 3.1, more and more; r1 slips by a hair 4.78
    lean = flow(t, [(0, .65), (.80, .65), (1.55, .98), (2.5, 1.0), (9, 1.0)])
    tr = .25 * ease(t, 1.2, 1.7) * (1 - ease(t, 2.2, 2.8)) + ease(t, 3.0, 4.9)
    sh = wave(t, 2.60, 3.30, 2.6, .16)
    slip = dash(t, 4.76, 4.84)
    a = leaned(lean, t + 10.5, .25 + .20 * ease(t, .5, 3))
    w = plus(a, up=.10 * tr * shiver(t, 1) - .35 * slip, roll=.7 * tr * shiver(t, 2) - .8 * sh + .8 * slip, pitch=.6 * tr * shiver(t, 3), slide=(.08 * tr * shiver(t, 4), 0.0))
    r = Rig(s, COUNT, **w)
    a, z = spread(s, COUNT, 6), spread(s, COUNT, 5)
    v = T.unit(T.sub(a['r1'], (0, 0, 0)))
    r.stand('r1', T.add(a['r1'], v, .013 * slip), knock(t, 1.6 * tr, 1))
    for l, m in (('r2', .7), ('r3', .5), ('r4', .5)):
        r.stand(l, a[l], knock(t, m * tr, int(l[1])))
    r.stand('l4', step(t, .45, .80, a['l4'], z['l4'], .045), knock(t, .8 * tr, 5))
    r.air('l1', sagging('l1', t, tr))
    r.air('l3', sagging('l3', t, tr, 2))
    A = shaken(t, 2.60, 3.34, 2.6, 11, .09, UP['l2'])
    n = sagging('l2', t, tr, 4)
    A = tuple(x + y - u for x, y, u in zip(A, n, UP['l2']))
    k = .13 * ease(t, 1.40, 1.55) + .87 * ease(t, 1.75, 2.42)
    ks = .09 * ease(t, 1.44, 1.6) + .91 * ease(t, 1.84, 2.52)
    r.lift('l2', a['l2'], A, k, ks)
    return r.pose()


def sagging(leg, t, tr, seed=0.0):
    """A raised leg that gets heavy and trembles."""
    a = held(leg, t, seed)
    return (a[0], a[1] - 3 * tr + 1.0 * tr * shiver(t, seed + 6), a[2], a[3] - 6 * tr + 2.2 * tr * shiver(t - .03, seed + 6), a[4] + 6 * tr)


# --- 13 slip ----------------------------------------------------------------------------------------------------------------
DOWN = dict(up=-2.3, roll=9.0, pitch=-3.0, yaw=0.0, slide=(-1.5, 0.0), belly=(0.0, 0.0), palps=((14, -50, -58), (14, -50, -58)), jaws=12.0, spread=0.0, fangs=.6)


def down(t, amp=1.0):
    """On the ground, breathing slowly; t: seconds since the start of `over` (slip ends with -0)."""
    b = breath(t, 2.0)
    return plus(DOWN, up=.16 * b * amp, belly=(-3.0 * b * amp, 0), jaws=1.5 * b * amp, fangs=.05 * b * amp)


@shot
def slip(s, t):
    # tugs: .50-.62, 1.00-1.14 and 1.50-1.95 (runs away). The raised legs shoot down: l1 lands 1.89, l2 1.93, l3 2.02. The body drops 1.55-2.00, settles by 2.6. Pushes up 2.75-3.15, gives up 3.15-3.45
    pull = SLIPPED + .12 * dash(t, .50, .62) + .19 * dash(t, 1.00, 1.14) + (1 - SLIPPED - .31) * ease(t, 1.48, 1.96)
    tug = lambda a: pulse(t, a, .08, .36)  # noqa: E731
    tr = 1 - ease(t, 1.5, 1.8)
    w = plus(five(t, tr), up=-1.5 * tug(.52) - 2.3 * tug(1.02), roll=3.0 * tug(.52) + 5.0 * tug(1.02), pitch=-3.0 * tug(.52) - 5 * tug(1.02), slide=(-.4 * tug(1.02), .5 * tug(1.02)), fangs=.3 * tug(1.02), jaws=8 * tug(1.02))
    w = {**DOWN, **w}
    f = fall(t, 1.55, 1.98)
    w = {**blend({**w, 'palps': w['palps']}, down(t - 4.0), f)}
    hit = ring_out(t, 1.98, 2.0, 6)
    # it falls on its right front first, then the rest
    w = plus(w, roll=7 * pulse(t, 1.55, .40, .35) - 3 * hit, pitch=-6 * pulse(t, 1.55, .40, .40), up=.9 * hit * (hit < 0) + .45 * hit * (hit > 0), belly=(-9 * hit, 0))
    push = ease(t, 2.72, 3.12) * (1 - fall(t, 3.16, 3.40))
    w = plus(w, up=1.7 * push + .10 * push * shiver(t, 3) - .35 * ring_out(t, 3.40, 2.2, 7), pitch=4 * push, roll=-4 * push + .8 * push * shiver(t, 5), belly=(-4 * push, 0))
    r = Rig(s, H, **w)
    a, z = spread(s, H, 5), wide(s)
    r.stand('r1', dragged(s, pull), knock(t, 1.6 * tr + .8 * push, 1))
    for l in ('r2', 'r3', 'r4', 'l4'):
        r.stand(l, a[l], knock(t, .5 * tr + 1.0 * push, int(l[1])))
    for l, t0, t1, seed in (('l1', 1.62, 1.89, 0), ('l2', 1.67, 1.93, 4), ('l3', 1.74, 2.02, 2)):
        if t >= t1:
            r.stand(l, z[l], knock(t, push, int(l[1]) + 5))
        else:
            A = list(sagging(l, t + 5, tr, seed))
            A[1] += 6 * tug(1.02)
            A[3] += 9 * tug(1.06)
            r.lift(l, z[l], A, 1 - fall(t, t0, t1), 1 - fall(t, t0 + .03, t1))
    return r.pose()


# --- 14 over, 15 last --------------------------------------------------------------------------------------------------------
@shot
def over(s, t):
    # slow breaths; one weak try .95-1.45, sinks 1.45-1.75; a leg twitches (r2 2.05, l1 2.45); from 2.7 on only a small breath
    up = ease(t, .95, 1.42) * (1 - fall(t, 1.46, 1.72))
    w = plus(down(t, 1 - .55 * ease(t, 2.2, 2.8)), up=1.0 * up + .08 * up * shiver(t, 1) - .25 * ring_out(t, 1.72, 2.2, 7), roll=-3.0 * up, pitch=2.5 * up, belly=(-3 * up, 0.0))
    r = Rig(s, H, **w)
    for l, q in wide(s).items():
        j = {'r2': pulse(t, 2.05, .05, .25), 'l1': pulse(t, 2.45, .05, .25)}.get(l, 0.0)
        n = knock(t, .9 * up, int(l[1]))
        r.stand(l, q, (n[0] + .25 * j, 0.0, n[2] + .35 * j))
    return r.pose()


@shot
def last(s, t):
    # 1.00 the jaws close: a jolt (up 1.06, down 1.35); fangs wide open 1.12-1.45, then shut till 2.45; palps sink with them
    j = pulse(t, 1.00, .07, .30)
    wide_ = dash(t, 1.00, 1.14)
    shut = smooth((t - 1.40) / 1.05) if t < 2.45 else 1.0
    life = 1 - shut
    w = down(t + 4.5, .45 * life)
    w = plus(w, up=.75 * j - .35 * shut, pitch=4.0 * j - 1.0 * shut, roll=-2.5 * j, belly=(9 * j, 0.0))
    w['fangs'] = mix(mix(w['fangs'], 1.3, wide_), 0.0, shut)
    w['jaws'] = mix(mix(w['jaws'], 32.0, wide_), 0.0, shut)
    w['spread'] = 12 * wide_ * life
    o = 30 * wide_ * life
    w['palps'] = ((14 + 1.5 * o - 14 * shut, -50 + .7 * o - 2 * shut, -58 - 8 * shut), (14 + 1.4 * o - 14 * shut, -50 + .6 * o - 2 * shut, -58 - 8 * shut))
    r = Rig(s, H, **w)
    for i, (l, q) in enumerate(wide(s).items()):
        r.stand(l, q, (.30 * pulse(t, 1.01 + .008 * i, .06, .4), 0.0, (.25 if i % 2 else -.25) * pulse(t, 1.01 + .008 * i, .06, .4)))
    return r.pose()


# --- 16 fold ----------------------------------------------------------------------------------------------------------------
# where it all ends: the way the thigh goes (az, el), and out, forward of the tip: nearly touching under it, the knees out and up
IN = {'1': (46, 47, 3.3, 7.3), '2': (14, 50, 3.9, 3.9), '3': (-14, 48, 3.9, .3), '4': (-52, 46, 3.4, -3.0)}


def curl(r, leg, q, k, high):
    """A leg between standing at q (k 0) and drawn in (k 1): the thigh closes, the tip comes over the ground, the last piece bends in as far as it must."""
    w = 1 if leg[0] == 'l' else -1
    az, el, out, fwd = IN[leg[1]]
    p = mix(q, r.s.reach(leg, out, fwd, h=r.h), k)
    p = (p[0], high * math.sin(math.pi * k), p[2])
    a = r.angles(leg, q)
    la, far = r.long(leg)
    u = _dir(w, mix(a[0], az, k), mix(a[1], el, k))
    hip, tip = r.hip(leg), r.own(p)
    knee = [h + la * v for h, v in zip(hip, u)]
    need = min(math.dist(knee, tip), far - .02)
    lo, hi = 0.0, 150.0
    for _ in range(30):
        m = (lo + hi) / 2
        lo, hi = (m, hi) if r.long(leg, m)[1] > need else (lo, m)
    d = da.mk.unit(da.sub(tip, hip))
    c = sum(x * y for x, y in zip(u, d))
    r.feet[leg], r.ankles[leg] = p, -lo
    r._knee(leg, [x - c * y for x, y in zip(u, d)])


@shot
def fold(s, t):
    # nothing till .25; all legs begin .25-.50, half in at 1.8, slower and slower, in at 4.0-4.3; the body goes level; last sigh 4.10-4.60; from 4.65 on nothing moves
    keys = [(0, 0.0), (.14, .14), (.40, .52), (.70, .85), (1, 1.0)]
    k = flow((t - .30) / 3.8, keys)
    w0 = last_words()
    w1 = dict(up=-1.9, roll=0.0, pitch=0.0, yaw=0.0, slide=(0.0, 0.0), belly=(-5.0, 0.0), palps=((-8, -56, -74), (-8, -56, -74)), jaws=0.0, spread=0.0, fangs=0.0)
    w = blend(w0, w1, k)
    sigh = ease(t, 4.05, 4.25) * (1 - ease(t, 4.25, 4.62))
    w = plus(w, up=.35 * sigh, belly=(-3.0 * sigh, 0.0))
    r = Rig(s, H, **w)
    for l, q in wide(s).items():
        d = {'1': .10, '2': .0, '3': .14, '4': .24}[l[1]] + (.07 if l[0] == 'r' else 0)
        curl(r, l, q, flow((t - .25 - d) / 3.75, keys), .012)
    return r.pose()


def last_words():
    """The body as `last` leaves it."""
    return {**DOWN, 'up': -2.65, 'pitch': -4.0, 'jaws': 0.0, 'fangs': 0.0, 'palps': ((0, -52, -66), (0, -52, -66))}
