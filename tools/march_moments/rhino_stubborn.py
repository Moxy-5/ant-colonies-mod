"""It strolls off, with one stubborn ant still hanging on by her jaws, and does not care. It stops to feel the air: she gets her feet under her. One of the
column comes back for her, taps her twice: are you coming? A pause. No! (Her jaws are shut on it, so she shakes all of herself.) The other goes home. She looks after her as far as her jaws let her, and does not let go. It walks on."""
import math

import _rhino as rk
import _rhino_ants as ra
import driver_ants as da

REASON = 'what she has in her jaws moves: so she holds'
TRUE = ('A beetle that got away dragged three army ants along, still holding (Rettenmeyer 1961); ants that bite do not let go easily. Invented: the one who comes back for her, and that she cannot bring herself to open her jaws.')
PLACE = 'edge'
IN, OUT = {'rhino': .16, 'friend': .28}, {'rhino': .16, 'friend': .28}
SECONDS = 9.4
STOP, COME, ASK, HOME, GO = 2.35, 2.95, 3.12, 4.55, 5.75
marks = {'it stops': STOP, 'coming?': ASK, 'the other goes home': HOME, 'it walks on': GO}
track, ease, pulse, Y = ra.track, ra.ease, ra.pulse, 184
GRIP = (-1.7, 1.30 - rk.SIT, 10.3)


class Stroller:
    def __init__(self):
        self.b = rk.Rhino()
        x, y, z = self.b.toe['l3']                  # its far hind foot a little further ahead: behind her back it looked like a plank stuck to her
        self.b.toe['l3'] = (x, y, z - 5.0)
        self.w = rk.Trundle(self.b, [(-2, 9.2, Y - 6), (1.0, 9.6, Y), (STOP - .5, 9.2, Y), (STOP, 0, Y), (GO, 0, Y), (GO + .45, 9.6, Y + 1), (99, 9.6, Y + 14)], SECONDS, (0, 0), STOP)
        self.memo = {}

    def pose(self, t):
        b = self.b
        x, z, yaw = self.w.place(t)
        b.at, b.yaw = (x, z), yaw
        o, q = self.w.body(t), 2 * math.pi * t
        rest = ease(t, STOP, STOP + .3) * (1 - ease(t, GO - .2, GO))
        look = track(t, [(STOP + .3, 0), (STOP + .6, 1), (3.4, 1), (3.9, -1), (4.7, -1), (5.2, 0)])
        f = [10 * math.sin(q * .9), 10 * math.sin(q * .9 + 1.6)]
        return b.pose(up=o['up'] - .12 * rest + .05 * rest * math.sin(q * .5), roll=o['roll'], yaw=o['yaw'], pitch=o['pitch'] + .8 * rest, neck=(o['neck'][0], o['neck'][1] + 3 * look, 0), head=(o['head'][0] + 4 * rest, o['head'][1] + 6 * look, 0),
                      feelers=((f[0], 6), (f[1], 6)), spots=self.w.spots(t))

    def grip(self, t):
        i, k = math.floor(t * 100), t * 100 % 1
        for j in (i, i + 1):
            if j not in self.memo:
                p = self.pose(j / 100)
                self.memo[j] = tuple(self.b.on(GRIP, p, 'body'))
        return ra.mix(self.memo[i], self.memo[i + 1], k)


def words(t):
    q = 2 * math.pi * t
    trail = track(t, [(.0, 0), (.55, 0), (.7, 1), (1.25, 1), (1.4, 0), (GO + .55, 0), (GO + .75, 1), (GO + 1.35, 1), (GO + 1.5, 0), (GO + 2.4, 0), (GO + 2.6, 1)])      # her feet run a few steps, then she lets them trail
    stand = float(STOP - .05 < t < GO + .1)
    hear = ease(t, ASK + .16, ASK + .32) * (1 - ease(t, HOME + .3, HOME + .6))      # a tap: her feelers go back to who is there
    after = ease(t, HOME + .15, HOME + .6) * (1 - ease(t, GO - .5, GO - .25))       # and after her
    no = ease(t, ASK + .62, ASK + .72) * (1 - ease(t, ASK + 1.16, ASK + 1.30))     # her jaws are shut on it: to shake her head she shakes all of herself
    wag = no * math.sin(2 * math.pi * 3.4 * (t - ASK - .62))
    start = pulse(t, ASK + .04, .05, .22)
    tug = max(ease(t, GO - .42, GO - .28) * (1 - ease(t, GO + .05, GO + .2)), ease(t, STOP + .1, STOP + .2) * (1 - ease(t, STOP + .4, STOP + .55)))
    shake = tug * math.sin(q * 11.5)
    yank = pulse(t, GO + .15, .1, .4)
    run = 1 - ease(t, STOP, STOP + .2) + ease(t, GO, GO + .2)
    a, b = (26 + 6 * math.sin(q * 1.2) + 24 * yank - 10 * tug, 26 + 8 * run * math.sin(q * 2.2), 14 + 4 * shake, 20), (26 + 6 * math.sin(q * 1.2 + 2) + 24 * yank - 10 * tug, 26 + 8 * run * math.sin(q * 2.2 + 1), 14 + 4 * shake, 20)
    wave = math.sin(q * 1.7)
    right = ra.mix(b, (34, 104, 10 + 5 * wave, 34), hear)
    left = ra.mix(ra.mix(a, (46, 40, 18, 22), hear), (48, 96, 14 + 6 * wave, 34), after)
    return dict(round=-34 * after + 10 * hear * (1 - after) + 44 * wag, strong=.9 * stand + 2.2 * no, plant=stand, trot=float(not stand and trail < .5), paddle=.55 * trail + .8 * yank, tug=tug, up=.12 * shake - .5 * start, feelers=(left, ra.mix(right, (44, 34, 16, 22), after)),
                head=(0, 0, 14 * after - 8 * hear * (1 - after) - 12 * wag), belly=(6 * math.sin(q * .8) + 8 * start, 0, 0))


def friend():
    at, look = (5.4, -18.6), (1.0, -14.4)
    yaw = ra.facing(at, look)

    def acts(t):
        q = 2 * math.pi * t
        tap = max(pulse(t, ASK - .10, .10, .12), pulse(t, ASK + .18, .10, .13))
        wait = ease(t, ASK + .35, ASK + .5) * (1 - ease(t, HOME, HOME + .2)) + .8 * pulse(t, ASK + .70, .10, .45)
        tilt = ease(t, ASK + .5, ASK + .68) * (1 - ease(t, HOME - .2, HOME - .05))
        more = dict(slide=(0, 1.3 * tap - .4 * wait), head=(6 * wait, 0, 20 * tilt), belly=(3 * wait * math.sin(q * .9), 0, 0))
        f = tuple((30 + 12 * wait + 5 * math.sin(q * 1.1 + a), 24, 12 + 8 * wait, 16) for a in (0, 2.2))
        return dict(more=more, feelers=f, feel=ease(t, COME - .15, COME + .05) * (1 - ease(t, HOME, HOME + .3)), pat={'l': ((1.9, 2.5, -14.9), tap), 'r': ((1.8, 2.5, -14.1), pulse(t, ASK + .04, .10, .13))})
    return ra.Goer('small', 'friend', [('in', COME, [(-15, -52), (0, -38), (6.5, -26), at], yaw), ('out', HOME, [(at[0] + 2.4, at[1] - 1.6), (at[0] + 1.5, at[1] - 7), (-4, -36), (-18, -56)])], SECONDS, acts)


def scene():
    w = Stroller()
    c = ra.Clinger(w.grip, lambda t: w.w.place(t)[2], SECONDS, words)
    f = friend()
    scene.cast = w, c, f
    return [w.b, c, f.a], lambda t: {'rhino': w.pose(t), 'stubborn': c.pose(t), 'friend': f.pose(t)}, SECONDS


def eye(t):
    return [{'from': [30, 7, -20], 'to': [2, 3, -15], 'fov': 30}, {'from': [8, 34, -24], 'to': [2, 2, -14], 'fov': 34}]
