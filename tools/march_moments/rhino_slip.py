"""There is nothing to hold. One bites at the shield: her jaws shut and slide up off it; she takes a run-up and gets her whole face against it. Meanwhile a small one
on top of the wing cases bites at the shell under her own feet, loses her footing, hangs on the edge with everything she has, a hair above the ground, and lets go."""
import functools
import math

import _rhino as rk
import _rhino_ants as ra
import _rhino_climb as rc
import driver_ants as da
import rhino_sits as rs

REASON = 'it has moved and smells wrong, so they bite where they are; their jaws find no edge on a round smooth shell'
TRUE = ('Seen on army ants of America: broad smooth surfaces such as wing cases are not held, and they give up on such beetles (Rettenmeyer 1961); ants bit at the smooth top of a beetle, could not grasp it and '
        'soon quit (Akre and Torgerson, Vatesus). Borrowed for Dorylus. Invented: the run-up, the face, the slide and the hanging on.')
PLACE = 'stream'
IN, OUT = {}, {}
SECONDS = 9.0
BITE, CROUCH, BONK, PEEL = .62, 1.72, 2.32, 2.95        # the first one: jaws shut, she winds up, face, she comes off it
NIP, NIP2, SLIDE, EDGE, DROP, UP = 3.45, 4.0, 4.55, 5.55, 6.45, 7.35     # the small one: two bites, she goes, the edge, she lets go, down on six feet
marks = {'jaws slide off': BITE, 'face': BONK, 'bites the shell': NIP2, 'slides': SLIDE, 'hangs': EDGE, 'plop': DROP}
track, ease, pulse, mix, LOC, YAW = ra.track, ra.ease, ra.pulse, ra.mix, rk.LOC, rk.YAW
LANE, S = 2.45, da.SIZE['small']                    # her way down lies on the camera's side of its back


def ground(q):
    """From the beetle's own terms (n to the camera, up, f ahead) to the stage."""
    return LOC(q[0], q[2], q[1])


class Shell:
    def __init__(self, b):
        self.b = b
        raw = [self._raw(LANE, -.125 * i) for i in range(-24, 92)]
        self.line = [sum(raw[max(0, i - 5):i + 6]) / len(raw[max(0, i - 5):i + 6]) for i in range(len(raw))]

    @functools.cache
    def _raw(self, n, f):
        n = max(n, .9) if n > 0 else min(n, -.9)
        h, _ = self.b.top(-n, -f)
        return h + rk.SIT

    def back(self, f):
        """How high the middle of her lane is at f."""
        x = min(max((-f + 3) / .125, 0), len(self.line) - 1.01)
        i = int(x)
        return self.line[i] + (self.line[i + 1] - self.line[i]) * (x - i)

    def foot(self, n, f):
        e = .3
        pts = [self._raw(round(n + a, 2), round(f + c, 2)) for a in (-e, 0, e) for c in (-e, 0, e)]
        pts = [v for v in pts if v > 0] or [0.0]
        return sum(pts) / len(pts)


class Slider:
    def __init__(self, b):
        self.a = ra.Loose('small', 'slider')
        self.shell, self.climb = Shell(b), rc.Climb(self.a)

    def frame(self, t):
        """The middle of her chest (n, up, f), nose up, roll."""
        k = max(0.0, min(1.0, (t - SLIDE) / (EDGE - SLIDE)))
        f = -2.6 - .55 * pulse(t, NIP2, .07, .10) - .35 * ease(t, NIP2 + .02, NIP2 + .2) - 8.2 * (.18 * k + .82 * k ** 2.6)
        y = self.shell.back(f)
        tilt = math.degrees(math.atan2(self.shell.back(f + 1.4) - self.shell.back(f - 1.4), 2.8)) if f > -9.4 else 32
        low = .30 * ease(t, NIP2 + .1, NIP2 + .3)
        on = [LANE, y + (3 - low / S) * S * math.cos(math.radians(tilt)), f]
        swing = pulse(t, EDGE + .10, .12, .30)
        kick = ease(t, EDGE + .3, EDGE + .4) * (1 - ease(t, EDGE + .62, EDGE + .75))
        hang = [LANE, 4.45 - .35 * swing + .10 * kick * math.sin(26 * t), -12.55]
        c, p = mix(tuple(on), tuple(hang), ease(t, EDGE - .16, EDGE + .16)), mix(tilt, 76 - 6 * swing + 3 * kick * math.sin(13 * t), ease(t, EDGE - .22, EDGE + .16))
        out = pulse(t, EDGE - .16, .13, .16)         # clear of the edge as she tips over it
        c = (c[0], c[1] + .75 * out, c[2] - .35 * out)
        g = min(1.0, max(0.0, (t - DROP) / .13))
        sit = (LANE, 3.05, -14.3)
        c, p = mix(c, sit, g * g if g < 1 else 1.0), mix(p, 56, g)
        squash = pulse(t, DROP + .12, .05, .16)
        rock = track(t, [(DROP + .15, 0), (DROP + .36, 1), (DROP + .62, -.7), (UP - .16, .55)]) if t > DROP + .15 else 0
        c, p = (c[0], c[1] - .35 * squash, c[2] - .5 * rock * (t < UP)), p + 9 * rock
        d = min(1.0, max(0.0, (t - UP + .16) / .20)) ** 1.7
        land = pulse(t, UP + .04, .05, .20)
        c, p = mix(c, (LANE, 3 * S - .30 * land, -15.6), d), mix(p, -3 * land, d)
        return c, p, 0.0

    def feet(self, t, c, pitch):
        out = {}
        a = self.a
        cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
        for i, k in enumerate(da.LEGS):
            w = -1 if k[0] == 'l' else 1            # n runs to her right
            x, z = abs(a.tip[k][0]) * S * w, -a.tip[k][2] * S
            wide = ease(t, NIP2 + .04, NIP2 + .16)
            # on the shell: planted while she bites, running for nothing while she goes
            run = ease(t, SLIDE, SLIDE + .25)
            ph = (t * 5.2 + (i % 2) * .5 + (k[0] == 'l') * .5) % 1
            stroke = (1 - ph / .6 * 2 if ph < .6 else -1 + (ph - .6) / .4 * 2) * run
            up = (math.sin(math.pi * (ph - .6) / .4) if ph > .6 else 0) * run
            f0 = -2.6 if t < NIP2 else c[2]
            f = f0 + z * (1 + .12 * wide) + .75 * stroke
            f = max(f, -10.9)
            n = LANE + x * (1 + .16 * wide)
            y = max(self.shell.foot(n, f), c[1] + (f - c[2]) * sp / cp - 1.75)
            q, nrm = (n, y + a.ANKLE * S + .7 * up, f), (0.2 * w * (abs(n) > 3), 1, 0)
            # on the edge: the front two hold, the others hang and kick
            hook = (LANE + .75 * w, self.shell.foot(LANE + .75 * w, -10.5) + .17, -10.5)
            kick = ease(t, EDGE + .28, EDGE + .4) * (1 - ease(t, EDGE + .62, EDGE + .8))
            j = {'1': 0, '2': 1, '3': 2}[k[1]]
            swing = kick * 1.5 * math.sin(2 * math.pi * 4.2 * t + (math.pi if k in ('l2', 'r3') else 0))
            hang = [(0, 0, 0), (LANE + 1.75 * w, c[1] - .1 + .5 * swing, -11.75 - .3 * swing), (LANE + 1.45 * w, c[1] - 2.45 + .45 * swing, -12.0 - .9 * swing)][j]
            slip = 0
            if j == 0:                              # one claw goes first, she looks at it, then the other
                go = DROP - .34 if k == 'r1' else DROP - .02
                slip = ease(t, go, go + .10)
                hang = mix(hook, (LANE + 1.5 * w, c[1] + 1.6, c[2] + 1.5), slip)
            e = ease(t, EDGE - (.02 if j == 0 else .22 if j == 2 else .12), EDGE + (.02 if j == 0 else .06))
            q = mix(q, hang, e)
            nrm = mix(nrm, (.25 * w, .55, -.7) if j else (.1 * w, 1, -.1 - .3 * slip), e)
            # sitting: hind feet beside her, the middle ones propped, the front ones paddle the air
            pad = math.sin(2 * math.pi * 1.5 * t + (0 if w > 0 else math.pi))
            sit = [(LANE + 1.35 * w, c[1] + 1.1 + .45 * pad, c[2] + 2.1 - .3 * pad), (LANE + 2.35 * w, .17, -13.5), (LANE + 2.2 * w, .17, -15.6)][j]
            s = ease(t, DROP + (.0 if j == 0 else .02), DROP + .15)
            q, nrm = mix(q, sit, s), mix(nrm, (0, 1, 0) if j else (0, .8, .4), s)
            stand = (LANE + x, .17, -15.6 + z)
            hop = pulse(t, UP - .10, .08, .10) * .5 if j else 0
            d = ease(t, UP - .14, UP + .02)
            q, nrm = mix(q, stand, d), mix(nrm, (0, 1, 0), d)
            out[k] = (ground((q[0], q[1] + hop, q[2])), ground(nrm))
        return out

    def pose(self, t):
        """First she is still on her way up (rhino_sits.py has the beginning), then she stands there."""
        k = ease(t + rc.CUT, rc.TOP - .28, rc.TOP)
        if k >= 1:
            return self.pose_up(t)
        p = self.climb.pose(t + rc.CUT)
        if k > 0:
            a = rc.stands(self.a)
            q = self.pose_up(t)
            p, self.a.at, self.a.yaw, self.a.lift = rc.blend(a, p, rc.stands(self.a), q, k)
        return p

    def pose_up(self, t):
        c, p, r = self.frame(t)
        jaws = track(t, [(NIP - .35, 4), (NIP - .1, 34), (NIP - .03, 34), (NIP + .02, -3), (NIP2 - .35, 0), (NIP2 - .1, 46), (NIP2 - .02, 46), (NIP2 + .03, -4), (SLIDE + .3, -3), (SLIDE + .5, 26), (EDGE + .1, 30), (DROP, 8), (DROP + .3, 14), (UP, 0)])
        down = max(ease(t, NIP - .3, NIP - .06) * (1 - ease(t, NIP + .02, NIP + .22)), 1.15 * ease(t, NIP2 - .3, NIP2 - .06) * (1 - ease(t, NIP2, NIP2 + .16)))
        toss = max(pulse(t, NIP + .02, .07, .2) * .5, pulse(t, NIP2 + .02, .07, .3))
        shake = ease(t, UP + .35, UP + .45) * (1 - ease(t, UP + .75, UP + .9)) * math.sin(2 * math.pi * 6 * t)
        look = ease(t, UP + 1.0, UP + 1.2)
        down_look = ease(t, EDGE + .16, EDGE + .28) * (1 - ease(t, EDGE + .40, EDGE + .50))
        peek = ease(t, DROP - .30, DROP - .20) * (1 - ease(t, DROP - .06, DROP))
        head = (-30 * down + 16 * toss + 12 * ease(t, EDGE, EDGE + .2) * (1 - ease(t, UP - .1, UP)) + 26 * look, 24 * shake - 26 * peek - 40 * down_look, 10 * shake)
        still = ease(t, NIP2 + .1, NIP2 + .2) * (1 - ease(t, SLIDE + .1, SLIDE + .3))
        tap = (1 - down) * (1 - still)
        q = 2 * math.pi * t
        fl = tuple((24 - 30 * tap * max(0, math.sin(q * 2.1 + a)) * (t < NIP) + 26 * still + 14 * shake, 24 + 8 * still, 8 + 20 * still - 14 * tap * max(0, math.sin(q * 2.1 + a)) * (t < NIP), 16 + 8 * math.sin(q * .8 + a)) for a in (0, 2.4))
        hung = ease(t, EDGE, EDGE + .22) * (1 - ease(t, DROP, DROP + .12))
        return self.a.pose_at(YAW, p - 7 * down + 5 * toss, r, self.feet(t, c, p), body=ground(c), feelers=fl, jaws=max(-4, jaws), head=head,
                              waist=(-16 * hung + 12 * kick(t), 9 * kick(t), 0), chest=(9 * hung - 8 * kick(t), 0, 0), belly=(-34 * hung + 8 * math.sin(q * .7) + 14 * pulse(t, DROP + .1, .06, .3) + (10 * kick(t)), 0, 0))


def kick(t):
    return ease(t, EDGE + .3, EDGE + .4) * (1 - ease(t, EDGE + .62, EDGE + .75)) * math.sin(13 * t)


def biter():
    """The one at the shield."""
    P = (6.0, 3.7)                                  # n, f: the round side of the shield
    u = (.80, .60)
    at = lambda far: LOC(P[0] + u[0] * far, P[1] + u[1] * far)  # noqa: E731
    yaw = ra.facing(at(8), LOC(*P))
    F = ((26, 26, 8, 20),) * 2

    def acts(t):
        q = 2 * math.pi * t
        wind = ease(t, CROUCH + .05, CROUCH + .40) * (1 - ease(t, BONK - .10, BONK - .03))
        flat = ease(t, BONK - .06, BONK) * (1 - ease(t, PEEL, PEEL + .30))
        slip = pulse(t, BITE, .10, .34)
        look = ease(t, BITE + .42, BITE + .58) * (1 - ease(t, CROUCH - .25, CROUCH - .08))
        gaze = ease(t, DROP + .10, DROP + .30)
        rub = ease(t, PEEL + .55, PEEL + .7) * (1 - ease(t, PEEL + 1.0, PEEL + 1.2))
        jaws = track(t, [(.05, 3), (.36, 38), (BITE - .05, 40), (BITE + .02, -4), (CROUCH, -3), (CROUCH + .35, 44), (BONK - .03, 46), (BONK + .03, 30), (PEEL, 30), (PEEL + .3, 6), (PEEL + .5, -3)])
        lunge = pulse(t, BITE - .14, .13, .30)
        more = dict(jaws=max(-4, jaws), slide=(0, 2.0 * lunge - 2.2 * wind + 1.9 * flat), up=.55 * slip - .45 * wind + .25 * flat, pitch=9 * slip - 5 * wind + 7 * flat, chest=(6 * slip - 4 * flat, 0, 0),
                    head=(9 * lunge + 24 * slip - 5 * wind + 26 * flat, 18 * look - 34 * gaze, 22 * look + 8 * rub * math.sin(q * 3)), belly=(-8 * wind + 4 * flat + 1.5 * wind * math.sin(q * 11), 0, 0), waist=(5 * wind, 0, 0))
        f = ((26 + 16 * flat - 18 * rub * max(0, math.sin(q * 3)), 26 + 26 * flat, 8 + 26 * flat, 20 + 10 * flat), (26 + 16 * flat - 18 * rub * max(0, -math.sin(q * 3)), 26 + 26 * flat, 8 + 26 * flat, 20 + 10 * flat))
        return dict(more=more, feelers=f, feel=max(ease(t, .1, .35) * (1 - ease(t, PEEL + 1.2, PEEL + 1.6)), .7 * gaze))
    return ra.Goer('medium', 'left', [('at', (*at(6.35), yaw)), ('step', CROUCH - .28, CROUCH + .06, (*at(9.2), yaw)), ('step', BONK - .18, BONK + .04, (*at(5.95), yaw), 1), ('step', PEEL + .02, PEEL + .42, (*at(8.4), yaw)), ('step', PEEL + .46, PEEL + 1.0, (17.0, 9.5, yaw))], SECONDS, acts)


def scene():
    b = rk.Rhino()
    b.at, b.yaw = (0.0, 0.0), YAW
    s, m = Slider(b), biter()
    box = b.pose(tuck=1)
    scene.cast = b, s, m
    return [b, m.a, s.a], lambda t: {'rhino': box, 'left': m.pose(t), 'slider': s.pose(t)}, SECONDS


def eye(t):
    if t < 3.2:
        return [{'from': [34, 11, 14], 'to': [3, 5, 3], 'fov': 34}, {'from': [12, 14, 36], 'to': [3, 4, 4], 'fov': 34}]
    return [{'from': [28, 11, -20], 'to': [-3, 4, -8], 'fov': 32}, {'from': [34, 9, 0], 'to': [-2, 4, -6], 'fov': 32}]
