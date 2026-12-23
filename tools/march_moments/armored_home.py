"""Home with the pieces: the spiky shield walks along on six little legs, with two feelers before it; behind it goes the one who was sprayed, still wiping herself as
she walks. There, she is clean. But the shield slips down over its bearer's eyes; she stops, throws it back in its place and trots on; and the last drop, which hung
on the hindmost spine all the time, flies off. It lands where one would expect.

The carrying and the counted steps are the dropped grub's (Carrier), the wiping is the game's own clip on her head, her feelers and one front leg."""
import math

import _armored as ar
import _cricket as ck
import driver_ants as da
import driver_ants_baby as bb
from _armored_ants import Spray, clip, ease, mix, over, pulse
from dropped_grub import LADEN, Carrier, words

REASON = 'the pieces of the armored cricket go home; there is one drop left on the shield'
TRUE = ('Seen on driver ants: large prey goes home in pieces that one or two can carry (Gotwald 1974; Franks and others 1999), slung under the body. Ants wipe their feelers with the front '
        'legs, one after the other. Invented: a piece worn like a hat instead of slung under her, that she wipes as she walks, the shield that slips, the last drop, every timing.')
PLACE = 'stream'
IN = {k: .24 for k in ('small', 'armored_shield', 'wiper', 'medium', 'armored_hind_l')}
OUT = {k: .24 for k in ('small', 'armored_shield', 'medium', 'armored_hind_l')}
SECONDS = 10.6
V, RATE = .24 * da.PER_BLOCK, 4.9774
SLIPS, STOP = 2.55, 3.55                            # the shield begins to slide; she stops, she sees nothing
NEAR = 3.72                                         # the one behind stops short
FEEL, DUCK, TOSS, SPLASH = 4.02, 4.36, 4.56, 4.98   # her feelers on the spines; the other ducks; throws it back; the drop is there
ON, KNOWS, WIPES = 5.20, 6.25, 7.05                 # the shield trots on; a feeler finds the drop; and all over again
marks = {'slips': SLIPS, 'stops': STOP, 'feels the spines': FEEL, 'throws it back': TOSS, 'splash': SPLASH, 'feels it': KNOWS, 'wipes again': WIPES}
tr, smooth = bb.track, bb.smooth
W2 = 2 * math.pi
GAP = 11.4                                          # the wiper's middle behind the other's
SPINE = (2.79 + .31, 5.23 + 1.32, 4.54 + .31)       # the tip of the hindmost spine to its left, in the shield's own units


def steady(t0, set_=.3):
    T = SECONDS + 2 - t0
    k = T - set_ / 2 - .005
    return (t0, t0 + T, RATE * k, (0, -V * k, 0), set_, .01)


def till(t1, stop=.25):
    """She has been walking for ever and stops at t1: whole strides."""
    n = 22
    T = n / RATE + (.01 + stop) / 2
    return (t1 - T, t1, n, (0, -n / RATE * V, 0), .01, stop)


class Scene:
    def __init__(self):
        self.shield, self.leg = ar.piece('armored_shield'), ar.piece('armored_hind_l')
        self.blood = Spray()
        self.bearer()
        self.wiper()
        self.legger()
        self.blood.add(TOSS + .02, self.spine(TOSS + .02), None, SPLASH - TOSS - .02, 3.4, .66, (type('W', (), {'a': self.w.a, 'label': 'wiper'}), 'head', (.1, 4.0, -5.4)), 1e9)
        self.last = ar.drop('last', .66)
        self.bit = ar.piece('armored_leg')              # (not seen here: how a small one of the stream holds a small leg; tools/fights/armored_cricket.js)
        self.actors = [self.h.a, self.shield, self.w.a, self.m.a, self.leg, self.last, self.bit] + [d[0] for d in self.blood.drops]

    # --- under the shield ---
    def bearer(self):
        S, G = STOP, ON
        w = words('small', dict(
            up=tr((0, 1.0), (SLIPS, 1.0), (S, .5), (S + .15, .7), (DUCK - .1, .7), (DUCK + .06, -.3), (TOSS, 2.3), (TOSS + .14, .9), (TOSS + .26, 1.2), (G, 1.1), (G + .3, 1.0)),
            pitch=tr((0, 3), (SLIPS, 3), (S, -3), (S + .15, 1), (DUCK - .1, 0), (DUCK + .06, -11), (TOSS, 15), (TOSS + .2, 3), (G + .3, 3)),
            head=tr((0, 2), (SLIPS, 2), (S, -10), (DUCK - .1, -10), (DUCK + .06, -20), (TOSS, 16), (TOSS + .25, 2), (G, 2)),
            turn=tr((S + .1, 0), (S + .25, 13), (S + .42, 13), (S + .58, -13), (S + .72, -12), (DUCK, 0)),
            chest=0, jaws=6, waist=tr((0, -4), (DUCK, 0), (TOSS, -14), (TOSS + .25, -4), (9, -4)), belly=tr((0, 0), (S, 5), (DUCK, 0), (TOSS, -10), (TOSS + .25, 0), (9, 0)), step=1.15), air=self.air1)
        self.h = Carrier('small', (0, 0, 0), [till(S), steady(G)], w)
        self.h.start = (0, -self.h.path(0)[1], 0)

    def slip(self, t):
        """How far it has slid down over her face, 0 to 1."""
        return tr((SLIPS, 0), (SLIPS + .3, .22), (SLIPS + .42, .26), (STOP - .12, .55), (STOP + .02, 1.0), (DUCK, 1.0), (DUCK + .08, 1.12), (TOSS + .03, .2), (TOSS + .12, -.18), (TOSS + .24, .05), (TOSS + .34, 0))(t)

    def air1(self, t, i, side):
        """Out before the shield, tapping by turns; under it when it has slid down, asking about."""
        q = W2 * (self.h.strides(t) + .5 * i)
        k = self.slip(t)
        ask = ease(t, STOP, STOP + .1) * (1 - ease(t, DUCK - .06, DUCK)) * math.sin(W2 * 3.1 * t + 2 * i)
        go = self.h.going(t)
        return 1.0, (side * (3.0 + .5 * ask), 2.5 + 1.3 * go * max(0.0, math.sin(q)) - 1.2 * k + .5 * ask, 8.4 - 1.2 * k)

    def hat(self, t):
        h = self.h
        x, z, yaw = h.path(t)
        go, s = h.going(t), W2 * h.strides(t)
        k = self.slip(t)
        shake = tr((STOP + .1, 0), (STOP + .27, 8), (STOP + .44, 8), (STOP + .60, -8), (STOP + .74, -8), (DUCK, 0))(t)
        up = tr((DUCK - .1, 0), (DUCK + .06, -1.1), (TOSS, .7), (TOSS + .07, 2.0), (TOSS + .17, -.3), (TOSS + .27, .1), (TOSS + .4, 0))(t)
        f = -.75 + 1.9 * k
        s_ = {'at': (x - .05 * go * math.sin(s), z - f), 'lift': 2.75 - .75 * k + up + .16 * go * math.sin(2 * s - .7),
              'turn': ck.turned(yaw + shake + 2.2 * go * math.sin(s - 1), 3 - 13 * k + 1.4 * go * math.sin(2 * s) + tr((DUCK, 0), (DUCK + .08, -7), (TOSS + .02, 15), (TOSS + .16, -4), (TOSS + .3, 0))(t), 4.5 * go * math.sin(s - .6) + .5 * shake), 'bones': {}}
        return ar.put(self.shield, s_)

    def spine(self, t):
        return self.shield.world('shield', SPINE, self.hat(t))

    # --- the one who was sprayed ---
    def wiper(self):
        n, f = NEAR, SPLASH
        w = words('small', dict(
            up=tr((0, .1), (2.4, .1), (2.8, .5), (n - .1, .4), (n + .05, .1), (FEEL, .4), (FEEL + .12, .7), (4.4, .5), (f - .02, .5), (f + .06, -.7), (f + .25, .2), (WIPES, .3), (WIPES + .3, .6)),
            pitch=tr((0, 0), (2.4, 0), (2.75, 6), (n - .1, 5), (n + .04, -4), (n + .2, 1), (FEEL + .1, 3), (f - .05, 7), (f + .06, -7), (f + .3, 0), (WIPES, 0), (WIPES + .3, 5)),
            head=tr((0, 0), (2.45, 0), (2.75, 12), (n - .1, 10), (n + .06, 2), (FEEL, 3), (FEEL + .1, 9), (TOSS, 9), (f - .06, 16), (f + .05, -9), (f + .3, 3), (KNOWS, 3), (WIPES, 0)),
            turn=tr((KNOWS + .1, 0), (KNOWS + .35, -10), (WIPES - .1, -8), (WIPES + .2, 0)), tilt=tr((KNOWS + .1, 0), (KNOWS + .35, 13), (WIPES - .1, 11), (WIPES + .2, 0)), jaws=0,
            belly=tr((n - .1, 0), (n + .02, 9), (n + .2, 0), (f, 0), (f + .06, -12), (f + .35, 0), (KNOWS, 4), (WIPES, 0)), step=1.1), air=self.air2, pat=self.pat2)
        self.w = Carrier('small', (0, 0, 0), [till(n, .22), (FEEL + .10, FEEL + .32, .5, (0, .7, 0), .05, .08)], w)
        self.w.a.label = 'wiper'
        self.w.start = (.5, self.h.path(STOP)[1] + GAP - self.w.path(NEAR)[1], 0)

    def pat2(self, t, i, side):
        """On the hindmost spines of the thing before her: she knows those. Later one of them, very slowly, on her own head."""
        k = ease(t, FEEL - .14 + .05 * i, FEEL + .04 * i) * (1 - ease(t, FEEL + .08 + .03 * i, FEEL + .16 + .03 * i))
        if k > 0:
            q = self.shield.world('shield', (side * -2.0 + .1, 3.2, 3.6), self.now['armored_shield'])
            return k, list(q)
        return None

    def air2(self, t, i, side):
        """While she wipes the clip has them; clean: both high; back from the spines; stiff when it hits her."""
        proud = ease(t, 2.45, 2.8) * (1 - ease(t, NEAR - .12, NEAR))
        back = ease(t, FEEL + .10, FEEL + .18) * (1 - ease(t, 4.5, 4.75))
        stiff = ease(t, SPLASH, SPLASH + .05) * (1 - ease(t, 5.75 + .15 * i, 6.2))
        q = W2 * (self.w.strides(t) + .5 * i)
        go = self.w.going(t)
        a = (side * 3.2, 3.2 + go * max(0, math.sin(q)), 8.2)
        for k, b in ((proud, (side * 3.6, 7.6 + .5 * math.sin(q) * go, 6.8)), (back, (side * 4.6, 7.0, 4.6)), (stiff, (side * 5.4, 6.2 + .10 * math.sin(40 * t) * (1 - ease(t, 5.1, 5.5)), 6.0))):
            a = mix(a, b, k)
        return 1.0, a

    # --- the leg goes before them ---
    def legger(self):
        L = LADEN['medium']
        w = words('medium', dict(up=L['up'] + .5, pitch=L['pitch'], head=L['head'], jaws=30, chest=0, waist=L['waist'], belly=-2, heavy=.7, tuck=.26, wide=.06, step=1.25), air=lambda t, i, side: (1.0, (side * 3.8, 3.4 + .4 * math.sin(W2 * (self.m.strides(t) + .5 * i)), 7.0)))
        k = V / (.31 * da.PER_BLOCK) * 3.4
        self.m = Carrier('medium', (-3.4, -19.5, 0), [(-2.0, SECONDS + 2, round(k * (SECONDS + 4)), (0, -V * (SECONDS + 4 - .01), 0), .01, .01)], w)
        self.m.start = (-3.4, -39.0 - self.m.path(0)[1], 0)

    def carried(self, t):
        x, z, _ = self.m.path(t)
        s = W2 * self.m.strides(t)
        at = (x + .08 * math.sin(s - 1), 1.62 + .06 * math.sin(2 * s), z - 4.75)
        k = 1.5 * math.sin(s - 1.2)
        return at, ar.lie(self.leg, ('leg_l3_femur', (7.2, 0, 0)), at, k, 3.5, {'leg_l3_tibia': ((0, 0, -78 + k), (0, 0, 0), ar.ONE), 'leg_l3_tarsus': ((0, 0, 10), (0, 0, 0), ar.ONE)}, flat=True)

    def small_leg(self, at):
        return ar.lie(self.bit, ('leg_l1_femur', (3.4, 0, 0)), at, 0, 5, {'leg_l1_tibia': ((0, 0, -52), (0, 0, 0), ar.ONE)}, flat=True)

    # --- a moment ---
    def __call__(self, t):
        n = self.now = {}
        n['armored_shield'] = self.hat(t)
        n['small'] = self.h.pose(t)
        p = self.w.pose(t)
        # she wipes: one front leg and her head, the other five walk on
        one = ease(t, .0 - .3, .0) * (1 - ease(t, 2.28, 2.5))
        if one:
            p = over(p, clip('small', 'groom_antenna_l', .55 + 1.15 * t), one, ('head', 'antenna_l', 'leg_l1', 'mandible'))
        two = ease(t, WIPES, WIPES + .3)
        if two:
            p = over(p, clip('small', 'groom_antenna_both', .1 + 1.1 * max(0, t - WIPES)), two)
        # the feeler that finds the drop
        find = ease(t, KNOWS - .45, KNOWS) * (1 - ease(t, WIPES - .1, WIPES + .15))
        if find:
            q = self.w.a.world('head', (.5, 4.6, -5.4), p)
            tap = .35 * abs(math.sin(W2 * 1.8 * (t - KNOWS))) if t > KNOWS else 0.0
            r = dict(p)
            self.w._reach(r, 'r', self.own(self.w.a, (q[0], q[1] + tap, q[2])), 0)
            p = over(p, r, find, ('antenna_r',))
        n['wiper'] = p
        n['armored_hind_l'] = self.carried(t)[1]
        n['medium'] = self.m.pose(t, (self.carried(t)[0], 1.0))
        n['armored_hind_l'] = self.carried(t)[1]
        q = self.spine(t)
        n['last'] = ar.place(self.last, (q[0], q[1] - .05, q[2]), (20, 30, 10)) if t < TOSS + .02 else ar.away(self.last)
        n['armored_shield'] = self.hat(t)
        n['armored_leg'] = self.small_leg((0, -60, 0))
        n.update(self.blood.poses(t, n))
        return dict(n)

    @staticmethod
    def own(a, q):
        return da.app(da.tr(da.rot((0, a.yaw, 0))), [(q[0] - a.at[0]) / a.size, (q[1] - a.lift) / a.size, (q[2] - a.at[1]) / a.size])


def scene():
    s = scene.cast = Scene()
    return s.actors, s, SECONDS


def eye(t):
    c = scene.cast
    z = c.h.path(min(t, ON))[1] + 4
    return [{'from': [36, 14, z - 8], 'to': [0, 1.5, z], 'fov': 34}, {'from': [22, 9, z - 6], 'to': [0, 2.4, z + 2], 'fov': 34}]
