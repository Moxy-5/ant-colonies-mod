"""Home with the pieces: the spiky shield walks along on six little legs, with two feelers before it; behind it goes the one who was sprayed, still wiping herself as
she walks: the yellow drops come off her one after another. There, she is clean. But the shield slips down over its bearer's eyes; she stops, throws it back in its place and trots on; and the last drop, which hung
on the hindmost spine all the time, flies off. It lands where one would expect. She wipes, she is
clean, a feeler looks: it is still there. She sighs, and goes home with a little hat of her own.

The carrying and the counted steps are the dropped grub's (Carrier); her front feet go where the drops are (Wiper)."""
import math

import _armored as ar
import _cricket as ck
import driver_ants as da
import driver_ants_baby as bb
from _armored_ants import Spray, ease, mix, over
from dropped_grub import LADEN, Carrier, words

REASON = 'the pieces of the armored cricket go home; there is one drop left on the shield'
TRUE = ('Seen on driver ants: large prey goes home in pieces that one or two can carry (Gotwald 1974; Franks and others 1999), slung under the body. Ants wipe their feelers with the front '
        'legs, one after the other. Invented: a piece worn like a hat instead of slung under her, that she wipes as she walks, the shield that slips, the last drop and that she keeps it on, every timing.')
PLACE = 'stream'
IN = {k: .24 for k in ('small', 'armored_shield', 'wiper', 'medium', 'armored_hind_l')}
OUT = {k: .24 for k in ('small', 'armored_shield', 'medium', 'armored_hind_l')}
SECONDS = 10.9
V, RATE = .24 * da.PER_BLOCK, 4.9774
SLIPS, STOP = 2.55, 3.55                            # the shield begins to slide; she stops, she sees nothing
NEAR = 3.72                                         # the one behind stops short
FEEL, DUCK, TOSS, SPLASH = 4.02, 4.36, 4.56, 4.98   # her feelers on the spines; the other ducks; throws it back; the drop is there
ON, KNOWS, WIPES = 5.20, 6.25, 7.05                 # the shield trots on; a feeler finds the drop; and all over again
DONE, TAP, SIGH, TROTS = 8.30, 8.82, 9.05, 9.40    # she stops wiping: clean! a feeler taps the drop, still there; she sinks; off home with it
marks = {'slips': SLIPS, 'stops': STOP, 'feels the spines': FEEL, 'throws it back': TOSS, 'splash': SPLASH, 'feels it': KNOWS, 'wipes again': WIPES, 'clean': DONE, 'still there': TAP, 'sighs': SIGH, 'trots off': TROTS}
tr, smooth = bb.track, bb.smooth
W2 = 2 * math.pi
GAP = 11.4                                          # the wiper's middle behind the other's
SPINE = (2.79 + .31, 5.23 + 1.32, 4.54 + .31)       # the tip of the hindmost spine to its left, in the shield's own units

# What she still has on her as it begins: (bone, place in her own units, size, when it comes off). All but the last at a stroke of her left front leg.
WORN = [('head', (.98, 2.45, -4.75), .42, .50), ('head', (.68, 3.42, -5.45), .44, .86), ('head', (-.10, 2.55, -5.95), .42, 1.22), ('head', (-.75, 3.42, -4.7), .42, 1.58),
        ('head', (.45, 3.48, -3.75), .42, 1.94), ('forebody', (.25, 3.45, -1.30), .46, 2.31)]
# The last one: a big one in the middle of her head and small ones close round it (place, size, when it comes off).
HAT = (.05, 3.72, -5.0)
ROUND = [((.95, 3.45, -5.35), .30, 7.47), ((-.88, 3.48, -4.85), .28, 7.79), ((.30, 3.05, -5.95), .26, 8.09), ((.55, 3.55, -4.15), .24, 1e9), ((-.62, 3.15, -5.85), .22, 1e9)]
# Her right feeler (the file calls it the left one) with its tip on the big drop, and just off it.
ON_IT = {'antenna_l_1': ((-41, -32, 0), (0, 0, 0), ar.ONE), 'antenna_l_2': ((-40, -90, 0), (0, 0, 0), ar.ONE)}
OFF_IT = {'antenna_l_1': ((-50, -10, 0), (0, 0, 0), ar.ONE), 'antenna_l_2': ((-49, -70, 0), (0, 0, 0), ar.ONE)}


def steady(t0, set_=.3):
    T = SECONDS + 2 - t0
    k = T - set_ / 2 - .005
    return (t0, t0 + T, RATE * k, (0, -V * k, 0), set_, .01)


def till(t1, stop=.25):
    """She has been walking for ever and stops at t1: whole strides."""
    n = 22
    T = n / RATE + (.01 + stop) / 2
    return (t1 - T, t1, n, (0, -n / RATE * V, 0), .01, stop)


class Wiped(Spray):
    """What she wipes off flies a little: `push` is how quick it goes sideways and along (stage units a second) until it lies."""

    def __init__(self):
        super().__init__()
        self.push = {}

    def off(self, at, push):
        self.falls(at)
        self.push[len(self.drops) - 1] = push

    def poses(self, t, poses):
        out = super().poses(t, poses)
        for i, (x, z) in self.push.items():
            d, size, gone, p = self.drops[i][0], self.drops[i][6], self.drops[i][8], self.left[i]
            if t > gone:
                e = min(t - gone, math.sqrt((p[1] + .28 * size) / 60))
                d.at = (p[0] + x * e, p[2] + z * e)
        return out


class Wiper(Carrier):
    """A carrier who can lift her front feet to her own head. paws(t): {leg: (how much, place on her head in the head's own units)}."""
    paws = staticmethod(lambda t: {})

    def pose(self, t, hold=None):
        self.up = {}
        p = super().pose(t, hold)
        for leg, (k, q) in self.paws(t).items():
            self.up[leg] = k, self.a.model.world('head', q, p)
        return super().pose(t, hold) if self.up else p

    def feet_at(self, *w):
        feet = super().feet_at(*w)
        for leg, (k, q) in self.up.items():
            r = self.a.tip[leg]
            bow = .9 * math.sin(math.pi * k) * (1 if leg[0] == 'l' else -1)
            feet[leg] = tuple(a + (b - a) * k + c for a, b, c in zip(feet[leg], (q[0] - r[0], q[1] - r[1], r[2] - q[2]), (bow, 0, 0)))
        return feet


def stroke(t, hits, begin):
    """Where a foot is that wipes: (time, place it wipes over) one after the other; it comes from above and behind, goes over the place and out."""
    side = 1 if begin[0] > 0 else -1
    keys = [(hits[0][0] - .30, begin)]
    for at, (x, y, z) in hits:
        keys += [(at - .11, (x + .25 * side, y + .75, z + .75)), (at, (x + .15 * side, y + .15, z + .1)), (at + .08, (x + 1.35 * side, y - .75, z - .35))]
    return tuple(tr(*[(k, q[i]) for k, q in keys])(t) for i in range(3))


class Scene:
    def __init__(self):
        self.shield, self.leg = ar.piece('armored_shield'), ar.piece('armored_hind_l')
        self.blood = Wiped()
        self.bearer()
        self.wiper()
        self.legger()
        self.spatter()
        self.last = ar.drop('last', .58)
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
        n, f, W, D, S, G = NEAR, SPLASH, WIPES, DONE, SIGH, TROTS
        dip = lambda t, x: sum(x * max(0.0, 1 - ((t - at) / .14) ** 2) ** 2 for at in [q[3] for q in WORN[:5]] + [q[2] for q in ROUND[:3]])  # noqa: E731
        head = tr((0, -3), (2.0, -3), (2.2, 2), (2.45, 0), (2.75, 12), (n - .1, 10), (n + .06, 2), (FEEL, 3), (FEEL + .1, 9), (TOSS, 9), (f - .06, 16), (f + .05, -9), (f + .3, 3), (KNOWS, 3), (W, 0), (W + .25, -10),
                  (D - .1, -10), (D + .12, 13), (S, 13), (S + .3, -14), (G + .15, -14), (G + .5, 3))
        shake = lambda t: ease(t, 2.14, 2.22) * (1 - ease(t, 2.36, 2.50)) * math.sin(W2 * 6.2 * (t - 2.14))  # noqa: E731
        tilt = tr((0, 9), (1.95, 9), (2.2, 0), (KNOWS + .1, 0), (KNOWS + .35, 13), (W - .1, 11), (W + .2, 0), (D + .28, 0), (TAP, 9), (S + .02, 9), (S + .3, 3), (G + .2, 3), (G + .5, 0))
        w = words('small', dict(
            up=tr((0, .3), (2.0, .3), (2.4, .1), (2.8, .5), (n - .1, .4), (n + .05, .1), (FEEL, .4), (FEEL + .12, .7), (4.4, .5), (f - .02, .5), (f + .06, -.7), (f + .25, .2), (W, .3), (W + .25, .7), (D, .7), (D + .14, .85), (S, .85),
                  (S + .32, -.35), (G + .1, -.3), (G + .45, .1)),
            pitch=tr((0, 3), (2.0, 3), (2.4, 0), (2.75, 6), (n - .1, 5), (n + .04, -4), (n + .2, 1), (FEEL + .1, 3), (f - .05, 7), (f + .06, -7), (f + .3, 0), (W, 0), (W + .25, 6), (D, 6), (D + .14, 6), (S, 6), (S + .32, -2), (G + .1, -2), (G + .45, 0)),
            head=lambda t: head(t) + dip(t, -7),
            turn=tr((0, 5), (1.95, 5), (2.2, 0), (KNOWS + .1, 0), (KNOWS + .35, -10), (W - .1, -8), (W + .2, 0), (D + .28, 0), (TAP, -7), (S + .02, -7), (S + .3, 0)), tilt=tilt, jaws=0,
            roll=lambda t: 9 * shake(t), wag=lambda t: -7 * shake(t),
            belly=tr((n - .1, 0), (n + .02, 9), (n + .2, 0), (f, 0), (f + .06, -12), (f + .35, 0), (KNOWS, 4), (W, 0), (D, 0), (D + .14, -5), (S, -5), (S + .32, 7), (G + .1, 7), (G + .4, 0)), step=1.1), air=self.air2, pat=self.pat2)
        self.w = Wiper('small', (0, 0, 0), [till(n, .22), (FEEL + .10, FEEL + .32, .5, (0, .7, 0), .05, .08), steady(G)], w)
        self.w.a.label = self.w.label = 'wiper'
        self.w.paws = self.paws
        self.w.start = (.5, self.h.path(STOP)[1] + GAP - self.w.path(NEAR)[1], 0)

    @staticmethod
    def paws(t):
        """As she walks the left one by itself, over one drop after the other. At the end both, by turns, as hard as she can, on both sides of the big one."""
        out = {}
        k = 1 - ease(t, 1.98, 2.16)
        if k > 0:
            out['l1'] = k, stroke(t, [(.14, (.9, 3.2, -5.6))] + [(at, q) for _, q, _, at in WORN[:5]], (2.4, 3.4, -5.2))
        k = ease(t, WIPES, WIPES + .16) * (1 - ease(t, DONE - .07, DONE + .08))
        if k > 0:
            for leg, s, late in (('l1', 1, 0.0), ('r1', -1, .16)):
                out[leg] = k, stroke(t, [(WIPES + .26 + late + .32 * n, (s * (.95 - .1 * (n % 2)), 3.35 - .25 * (n % 2), -5.4 - .2 * (n % 2))) for n in range(4)], (s * 2.4, 3.4, -5.4))
        return out

    def her(self, t):
        """Her pose, and a.at with it."""
        p = self.w.pose(t)
        # the feeler that finds the drop, and once more when she thinks she is clean
        find = max(ease(t, KNOWS - .45, KNOWS) * (1 - ease(t, WIPES - .1, WIPES + .15)), ease(t, TAP - .17, TAP) * (1 - ease(t, SIGH, SIGH + .22)))
        if find:
            off = .5 * abs(math.sin(W2 * 1.8 * (t - KNOWS))) if KNOWS < t < WIPES else abs(math.sin(math.pi * (t - TAP) / .12)) if TAP < t < TAP + .24 else 0.0
            p = over(p, over(ON_IT, OFF_IT, off), find, ('antenna_l',))
        return p

    def on_her(self, bone, q, t):
        """Where a place of her is on the stage at t."""
        self.now = {'armored_shield': self.hat(t)}
        p = self.her(t)
        return self.w.a.world(bone, q, p)

    def spatter(self):
        """What is on her as it begins and where it falls; the last drop and what becomes of it."""
        B = self.blood
        for i, (bone, q, size, at) in enumerate(WORN):
            B.add(-1, (0, 0, 0), None, .1, 0, size, (self.w, bone, q), at)
            B.off(self.on_her(bone, q, at), ((20.0, 17.0, 22.0, 20.0, 18.0, 17.0)[i], -V * (1.0, .8, 1.1, .9, .8, .7)[i]))
        hit = self.on_her('head', HAT, SPLASH)
        B.add(TOSS + .02, self.spine(TOSS + .02), hit, SPLASH - TOSS - .02, 3.4, .58, speck=False)
        B.add(SPLASH, hit, None, .01, 0, .46, (self.w, 'head', HAT))
        for i, (q, size, at) in enumerate(ROUND):
            B.add(SPLASH, hit, None, (.02, .03, .03, .04, .04)[i], 0, size, (self.w, 'head', q), at)
            if at < SECONDS:
                B.off(self.on_her('head', q, at), ((6.5, -1.5), (-6.5, -2.5), (3.0, -6.0))[i])
        for i, (x, ahead) in enumerate(((3.1, 1.6), (-2.9, 2.6), (1.5, 4.0), (-3.6, .2), (3.9, -.8))):
            B.add(SPLASH, hit, (hit[0] + x, 0, hit[2] - ahead), .22 + .03 * i, .9 + .25 * (i % 3), (.30, .24, .28, .22, .26)[i])

    def pat2(self, t, i, side):
        """On the hindmost spines of the thing before her: she knows those. Later one of them, very slowly, on her own head."""
        k = ease(t, FEEL - .14 + .05 * i, FEEL + .04 * i) * (1 - ease(t, FEEL + .08 + .03 * i, FEEL + .16 + .03 * i))
        if k > 0:
            q = self.shield.world('shield', (side * -2.0 + .1, 3.2, 3.6), self.now['armored_shield'])
            return k, list(q)
        return None

    def air2(self, t, i, side):
        """Out of the way of the leg that wipes; clean: both high; back from the spines; stiff when it hits her; clean again, high; and down with a sigh."""
        late = .04 * i
        busy = (1 - ease(t, 1.95, 2.2)) * (1.0 if side > 0 else 0.0)
        proud = ease(t, 2.45, 2.8) * (1 - ease(t, NEAR - .12, NEAR))
        back = ease(t, FEEL + .10, FEEL + .18) * (1 - ease(t, 4.5, 4.75))
        stiff = ease(t, SPLASH, SPLASH + .05) * (1 - ease(t, 5.75 + .15 * i, 6.2))
        both = ease(t, WIPES, WIPES + .2) * (1 - ease(t, DONE - .05, DONE + .15))
        clean = ease(t, DONE - .02, DONE + .14 + late)
        sinks = ease(t, SIGH - .02 + late, SIGH + .32 + late)
        trots = ease(t, TROTS + .30 + late, TROTS + .62 + late)
        q = W2 * (self.w.strides(t) + .5 * i)
        go = self.w.going(t)
        a = (side * 3.2, 3.2 + go * max(0, math.sin(q)), 8.2)
        high = (side * 3.6, 7.6 + .5 * math.sin(q) * go, 6.8)
        over_hat = (side * 3.4, 11.6 + .5 * math.sin(q) * go, 11.0)      # further ahead: the drop between them is to be seen
        for k, b in ((busy, (side * 4.2, 1.9, 7.6)), (proud, high), (back, (side * 4.6, 7.0, 4.6)), (stiff, (side * 5.4, 6.2 + .10 * math.sin(40 * t) * (1 - ease(t, 5.1, 5.5)), 6.0)),
                     (both, (side * 4.2, 1.9, 7.6)), (clean, over_hat), (sinks, (side * 2.9, 1.6, 7.4)), (trots, over_hat)):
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
        n['wiper'] = self.her(t)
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
