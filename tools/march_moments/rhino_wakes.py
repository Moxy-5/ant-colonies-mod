"""Quiet. One feeler comes out and listens. The other. The head. One leg; the others. It gets up, and with it the one who never let go. It shakes itself, and walks."""
import math

import _rhino as rk
import _rhino_ants as ra

REASON = 'nothing has touched its face or feet for a while'
TRUE = ('True of beetles that feign death: the feelers move first, then the head a little to left and right, then the legs, and it goes (Saxena 1961; dung beetles of Japan, Aphodius). A beetle that got away dragged three '
        'army ants along who were still holding (Rettenmeyer 1961). Shortened: it can lie for minutes. Invented: the shaking.')
PLACE = 'stream'
IN, OUT = {}, {'rhino': .16}
SECONDS = 8.2
FEEL, FEEL2, HEAD, LEG, LEGS_, RISE, SHAKE, WALK = 1.0, 2.25, 2.7, 3.55, 4.25, 4.55, 5.75, 7.0
marks = {'one feeler': FEEL, 'head': HEAD, 'a leg': LEG, 'gets up': RISE, 'shakes': SHAKE, 'walks': WALK}
track, ease, pulse, Y = ra.track, ra.ease, ra.pulse, rk.TURNED
GRIP = (-1.7, 1.30 - rk.SIT, 10.3)                  # what she holds, on the beetle as it stands


class Waker:
    def __init__(self):
        self.b = rk.Rhino()
        self.w = rk.Trundle(self.b, [(-2, 0, Y), (WALK, 0, Y), (WALK + .5, 9.2, Y + 2), (99, 9.2, Y + 12)], SECONDS, (0, 0), 0)
        self.memo = {}

    def pose(self, t):
        b = self.b
        x, z, yaw = self.w.place(t)
        b.at, b.yaw = (x, z), yaw
        o, q = self.w.body(t), 2 * math.pi * t
        legs = {'r1': (LEG, .32), 'l1': (LEGS_, .22), 'r3': (LEGS_ + .06, .22), 'l3': (LEGS_ + .12, .22), 'r2': (LEGS_ + .17, .22), 'l2': (LEGS_ + .22, .22)}
        tuck = {k: 1 - ease(t, a, a + d) for k, (a, d) in legs.items()}
        rise = track(t, [(RISE, 1.0), (RISE + .22, .62), (RISE + .36, .60), (RISE + .78, -.06), (RISE + .95, 0.0)])
        tuck.update(feel_r=1 - ease(t, FEEL, FEEL + .30) + .45 * pulse(t, FEEL + .52, .08, .30), feel_l=1 - ease(t, FEEL2, FEEL2 + .22), head=1 - ease(t, HEAD, HEAD + .3), body=rise)
        tuck['feel_r'] = min(1, max(0, tuck['feel_r']))
        # the eyes stay shut until the head comes up: half open, wide open, and one blink as it turns to look the other way
        tuck['eyes'] = track(t, [(HEAD + .04, 1), (HEAD + .14, .5), (HEAD + .28, .45), (HEAD + .38, 0), (HEAD + .66, 0), (HEAD + .73, 1), (HEAD + .78, 1), (HEAD + .87, 0)])
        look = track(t, [(HEAD + .2, 0), (HEAD + .40, 1), (HEAD + .62, 1), (HEAD + .85, -1), (LEG + .1, -1), (LEG + .4, 0)])
        peek = track(t, [(FEEL + .9, 0), (FEEL + 1.02, 1), (FEEL + 1.12, 0), (FEEL + 1.22, 1), (FEEL2 + .1, 0)])
        sh = ease(t, SHAKE, SHAKE + .15) * (1 - ease(t, SHAKE + .62, SHAKE + .85))
        wag = math.sin(2 * math.pi * 5.2 * (t - SHAKE))
        dip = pulse(t, SHAKE - .28, .20, .12)       # a breath before it
        after = pulse(t, SHAKE + .82, .12, .30)
        go = ease(t, LEGS_, RISE + .5)
        f = [go * 12 * math.sin(q * 1.1), go * 12 * math.sin(q * 1.1 + 1.8)]
        return b.pose(up=o['up'] - 1.0 * dip * S5 - .5 * after * S5, roll=o['roll'] + 6.5 * sh * wag, yaw=o['yaw'] + 5.0 * sh * math.sin(2 * math.pi * 5.2 * (t - SHAKE) - .7), pitch=o['pitch'] + 1.5 * dip + 3 * pulse(t, RISE + .1, .2, .5),
                      neck=(o['neck'][0] - 1.5 * dip, o['neck'][1] + 4 * look, 0), head=(o['head'][0] + 5 * ease(t, HEAD, HEAD + .3) * (1 - ease(t, WALK, WALK + .3)) - 4 * dip, o['head'][1] + 9 * look + 5 * sh * wag, 0),
                      feelers=((f[0] + 26 * rise, 8 + 10 * sh * wag), (f[1] + 26 * rise + 20 * peek, 8 + 10 * rise - 10 * sh * wag)), shell=3.0 * sh * (.5 + .5 * math.sin(2 * math.pi * 10.4 * t)), spots=self.w.spots(t), tuck=tuck)

    def grip(self, t):
        i, k = math.floor(t * 100), t * 100 % 1
        for j in (i, i + 1):
            if j not in self.memo:
                p = self.pose(j / 100)
                self.memo[j] = tuple(self.b.on(GRIP, p, 'body'))
        return ra.mix(self.memo[i], self.memo[i + 1], k)


S5 = rk.S


def holds_on(t):
    q = 2 * math.pi * t
    tug = max(ease(t, .15, .3) * (1 - ease(t, .75, .95)), .8 * ease(t, 1.7, 1.85) * (1 - ease(t, 2.1, 2.3)), .8 * ease(t, 3.0, 3.15) * (1 - ease(t, 3.5, 3.7)))
    shake = tug * math.sin(q * 11.5)
    oh = ease(t, LEGS_ + .1, RISE + .1)             # something is happening
    air = ease(t, RISE + .1, RISE + .6)
    fl = tuple((28 - 14 * tug + 22 * oh + 6 * math.sin(q * 1.2 + a) + 8 * air * math.sin(q * 2.3 + a), 28, 14 + 14 * oh + 4 * shake, 20) for a in (0, 2.2))
    return dict(round=28, strong=.5 * (1 - ease(t, WALK, WALK + .4)), plant=1.0 * (t < RISE + .15 or SHAKE - .35 < t < SHAKE or t > SHAKE + .9), trot=float(t > WALK + .1), tug=tug, up=.12 * shake,
                paddle=pulse(t, RISE + .2, .15, .8) + ease(t, SHAKE, SHAKE + .1) * (1 - ease(t, SHAKE + .7, SHAKE + .95)), feelers=fl, belly=(6 * math.sin(q * .8), 0, 0))


def scene():
    w = Waker()
    c = ra.Clinger(w.grip, lambda t: w.w.place(t)[2], SECONDS, holds_on)
    scene.cast = w, c
    return [w.b, c], lambda t: {'rhino': w.pose(t), 'stubborn': c.pose(t)}, SECONDS


def eye(t):
    return [{'from': [36, 13, 12], 'to': [0, 4, 1], 'fov': 40}, {'from': [22, 9, -26], 'to': [2, 3, -7], 'fov': 34}]
