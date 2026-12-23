"""The armored cricket is taken apart. A medium one pulls at the big near hind leg until it gives, sits down with it, and drags it off backwards. The soldier is still
on its back: she gets her jaws under the back rim of the spiky shield and opens it like a lid. It flies off, turns over once and comes down on a small one who had
only come to look. For a moment nothing moves. Then two feelers come out at the front, and the shield walks away.

Places are the cricket's own (left, ahead), as in armored_fight.py; it lies as that scene leaves it."""
import math
import random

import _armored as ar
import _cricket as ck
import cricket_caught as cc
import driver_ants as da
import driver_ants_walks as ws
from _armored_ants import LOC, Climb, Fighter, Spray, ease, looks, mix, pulse, track
from armored_fight import REACH, Cricket as Living, Scene as Fight

REASON = 'the prey is still; its shield is a lid, and a lid can be lifted'
TRUE = ('Seen on driver ants: big prey is cut into pieces that can be carried (Gotwald 1974); the soldiers have the long shearing jaws. Invented: that the shield of an armored cricket comes off '
        'in one piece, that it is levered up from behind, where it lands, and every timing.')
PLACE = 'edge'
IN, OUT = {}, {}
SECONDS = 7.0
HANDS = 5
TUGS = (.34, .82, 1.24)
OFF1 = 1.28                                         # the hind leg gives
GRAB, CREAK, POP, LAND = 1.86, 2.20, 3.06, 3.50     # her jaws under the rim; it begins to open; it is loose; it is down, on somebody
PEEK, RISE, SHAKE, GO = 4.30, 4.62, 4.90, 5.36      # feelers; she stands up under it; settles it; walks
marks = {'leg off': OFF1, 'under the rim': GRAB, 'opens': CREAK, 'off': POP, 'lands': LAND, 'feelers': PEEK, 'walks': GO}
S = ar.S
ZERO = (0, 0, 0)
W2 = 2 * math.pi
SPOT = (13.2, 6.6)                                  # where the small one stands who will get it
HOME = (.42, .91)                                   # the way she looks then, and goes (left, ahead)


def T(t, *keys):
    return track(t, keys)


def about(ax, deg):
    a = math.radians(deg)
    x, y, z = da.mk.unit(ax)
    c, s = math.cos(a), math.sin(a)
    k = 1 - c
    return [[c + x * x * k, x * y * k - z * s, x * z * k + y * s], [y * x * k + z * s, c + y * y * k, y * z * k - x * s], [z * x * k - y * s, z * y * k + x * s, c + z * z * k]]


class Scene:
    def __init__(self):
        old = Living()
        self.c = ar.whole()
        self.feet = {k: old.foot(k, 22.9) for k in ar.LEGS}
        self.b0 = old.body(22.9)
        self.leg, self.shield = ar.piece('armored_hind_l'), ar.piece('armored_shield')
        self.blood = Spray()
        self.now, self.cp = None, {}
        self.pullers()
        self.lookers()
        self.soldier()
        self.s_leg = ar.where('armored_hind_l', self.c, self.at(OFF1 - 1e-4))
        self.s_lid = None
        self.drops()
        self.who = [self.L, self.A, self.F, self.H, self.W]
        self.actors = [self.c] + [w.a for w in self.who] + [self.so.a, self.leg, self.shield] + [d[0] for d in self.blood.drops]

    # --- the cricket ------------------------------------------------------------------------------------------------------
    def tug(self, t):
        return sum(k * pulse(t, s - .14, .14, .2) for s, k in zip(TUGS[:2], (.6, .85))) + ease(t, TUGS[2] - .2, TUGS[2]) if t < OFF1 else 0.0

    def back(self, t):
        """The jerk when a thing lets go: there at once, and slowly out again."""
        return pulse(t, OFF1, .05, .3), pulse(t, POP, .05, .3)

    def creak(self, t):
        """How far the lid is open, degrees: in three goes."""
        c = CREAK
        return T(t, (c, 0), (c + .10, 9), (c + .22, 6), (c + .34, 7), (c + .44, 22), (c + .54, 19), (c + .66, 21), (POP, 58))

    def pose(self, t):
        a = self.c
        l, f, turn = self.b0
        g, (j, o) = self.tug(t), self.back(t)
        strain = ease(t, CREAK, CREAK + .1) * (1 - ease(t, POP - .02, POP))
        a.at, a.yaw = LOC(l + .55 * g - .7 * j - .35 * o, f - .4 * g + .4 * j), cc.YAW - (turn - 4 * g + 5 * j - 2 * o)
        feet = dict(self.feet)
        k = self.feet['l3']
        feet['l3'] = (k[0] + 1.25 * g, k[1] + .5 + 1.3 * g, k[2] - 1.2 * g)
        for n, s in (('r1', .7), ('r2', 2.1)):      # two on the far side pull too
            q, v = feet[n], .35 + .35 * math.sin(4.7 * t + s)
            feet[n] = (q[0] - .5 * v, q[1] + .3, q[2] + (.4 * v if n == 'r1' else 0))
        tips = {n: LOC(q[0], q[2], q[1]) for n, q in feet.items()}
        return a.pose(up=-3.7 + .12 * g + .5 * strain - .2 * o - .3 * pulse(t, GRAB, .06, .2), pitch=3 + 1.5 * strain * math.sin(W2 * 9 * t) * .3 - 2 * o, roll=2 - 4 * g + 6 * j + 3 * o, head=(-4 + 4 * j + 3 * o, 6 - 3 * g, -4), jaws=9,
                      belly=(3 + 2 * o, 3 * g - 3 * j, 0), feelers=((-16 + 5 * j, 46 + 4 * o, 20), (-16 - 4 * j, 46 - 4 * o, 20)), tips=tips)

    def at(self, t):
        k = round(t, 5)
        if self.now != k:
            self.now, self.cp = k, self.pose(t)
        return self.cp

    # --- the leg -----------------------------------------------------------------------------------------------------------
    def end(self, pose=None):
        """Where on the leg she has it, near its foot: on the whole, or on the piece."""
        a = self.leg if pose is not None else self.c
        c = next(b for b in a.bones if b['name'] == 'leg_l3_tarsus')['cubes'][0]
        return (c['origin'][0] + .25 * c['size'][0], c['origin'][1] + .5 * c['size'][1], c['origin'][2] + .5 * c['size'][2])

    def held(self, t):
        """Where her jaws have the leg: at its end while it is the cricket's; then before her own face."""
        if t < OFF1:
            return self.c.world('leg_l3_tarsus', self.end(), self.at(t))
        x, z, yaw = self.L.m.path(t)
        a = math.radians(yaw)
        far = REACH['medium'] + T(t, (OFF1, 0), (OFF1 + .3, .2), (2.0, .2), (2.2, 0)) + .25 * self.L.m.at('amp', t) * math.sin(W2 * self.L.m.at('done', t))
        y = T(t, (OFF1, 2.0), (OFF1 + .14, 4.0), (OFF1 + .32, 5.0), (OFF1 + .5, 4.6), (1.95, 4.5), (2.2, 2.7), (99, 2.7))
        q = (x - math.sin(a) * far, y, z - math.cos(a) * far)
        return mix(self.c.world('leg_l3_tarsus', self.end(), self.at(OFF1 - 1e-4)), q, ease(t, OFF1, OFF1 + .12))

    def put_leg(self, t):
        """Held by its thin end, its knee up, the thick end trails on the ground before her."""
        q = self.leg
        if t < OFF1 - .07:
            return ar.put(q, {'at': (0, 0), 'lift': -90})
        if t < OFF1:                                # (there already, in the whole one: the film knows only what is between two pictures)
            return ar.put(q, ar.where('armored_hind_l', self.c, self.at(t)))
        point = self.held(t)
        bones = dict(self.s_leg['bones'])
        flat = dict(turn=[[1, 0, 0], [0, 1, 0], [0, 0, 1]], bones=bones)
        p = ar.put(q, flat)
        foot, knee, hip = q.world('leg_l3_tarsus', self.end(p), p), q.world('leg_l3_tibia', q.pivot['leg_l3_tibia'], p), q.world('leg_l3_femur', q.pivot['leg_l3_femur'], p)
        along = da.sub(hip, foot)
        base = da.tr(da.frame(along, da.cross(da.sub(knee, foot), along)))
        x, z, yaw = self.L.m.path(t)
        a = math.radians(yaw + 7 * math.sin(3.1 * t) * ease(t, 2.0, 2.4))
        far = math.dist(hip, foot)

        def lay(rise, k=1.0):
            b = math.radians(rise)
            to = [-math.sin(a) * math.cos(b), math.sin(b), -math.cos(a) * math.cos(b)]
            m = dict(turn=da.mul(da.frame(to, da.cross((0, 1, 0), to)), base), bones=bones)
            m = ck.mix(self.s_leg, m, k) if k < 1 else m
            p = ar.put(q, dict(m, at=(0, 0), lift=0))
            e = q.world('leg_l3_tarsus', self.end(p), p)
            q.at, q.lift = (point[0] - e[0], point[2] - e[2]), point[1] - e[1]
            return p
        rise = -math.degrees(math.asin(max(-1, min(1, (point[1] - .75) / far))))
        return lay(rise, ease(t, OFF1, OFF1 + .30))

    # --- the shield --------------------------------------------------------------------------------------------------------
    RIM = (0.0, 9.0, 2.75)                          # its back rim, where her jaws are, and its front rim, about which it opens; as the model stands
    FRONT = (0.0, 7.8, -8.0)

    def on_lid(self, p):
        q = ar.PIVOT['armored_shield']
        return tuple(a - b for a, b in zip(p, q))

    def lid(self, t):
        """{at, lift, turn}: on the cricket and opening; in the air; on her head."""
        s = ar.where('armored_shield', self.c, self.at(min(t, POP)))
        q = self.shield
        side = [v for v in LOC(1, 0, 0)]
        k = self.creak(min(t, POP))
        if k:
            p = ar.put(q, s)
            f0 = q.world('shield', self.on_lid(self.FRONT), p)
            s = dict(s, turn=da.mul(about(side, -k), s['turn']))
            p = ar.put(q, s)
            f1 = q.world('shield', self.on_lid(self.FRONT), p)
            s = dict(s, at=(s['at'][0] + f0[0] - f1[0], s['at'][1] + f0[2] - f1[2]), lift=s['lift'] + f0[1] - f1[1] + 1.9 * ws.smooth((k - 12) / 46))     # (and it comes up as it gives)
        if t <= POP:
            return s
        on = self.worn(t)
        u = (t - POP) / (LAND - POP)
        if u >= 1:
            return on
        end = self.worn(LAND)
        m = ck.mix(s, end, ws.smooth(u))
        ahead = LOC(0, 1, 0)
        m['turn'] = da.mul(about(ahead, -360 * (.12 * ws.smooth(u) + .88 * u)), m['turn'])                       # once over, to the side it flies to
        m['at'] = tuple(a + (b - a) * u for a, b in zip(s['at'], end['at']))
        m['lift'] = s['lift'] + (end['lift'] - s['lift']) * u + 4 * 8.5 * u * (1 - u)
        return m

    def worn(self, t):
        """On the small one: over her head and back; it goes where her back goes, a little late."""
        x, z, yaw = self.H.m.path(t)
        a = math.radians(yaw)
        go = self.H.m.at('amp', t)
        s = W2 * self.H.m.at('done', t)
        f = T(t, (RISE - .1, .25), (RISE + .15, -.75), (99, -.75))
        y = T(t, (LAND, 1.45), (LAND + .07, .75), (LAND + .2, 1.15), (LAND + .34, .85), (RISE - .15, .85), (RISE - .04, .7), (RISE + .14, 3.0), (RISE + .3, 2.75), (99, 2.75)) + .16 * go * math.sin(2 * s - .7)
        rock = math.exp(-max(0, t - LAND) / .16) * math.sin(W2 * 4.2 * (t - LAND)) if t > LAND else 0.0
        pitch = 9 * rock + T(t, (PEEK - .1, 0), (PEEK + .1, 7), (RISE - .1, 6), (RISE + .15, 3), (99, 3)) + 1.5 * go * math.sin(2 * s)
        roll = 13 * rock + self.wag(t) * .8 + 4.5 * go * math.sin(s - .6)
        turn = 9 * rock + self.wag(t - .03) * .5 + 2.5 * go * math.sin(s - 1)
        return {'at': (x - math.sin(a) * f, z - math.cos(a) * f), 'lift': y, 'turn': ck.turned(yaw + turn, pitch, roll), 'bones': {}}

    def wag(self, t):
        return 17 * math.sin(W2 * 5.2 * (t - SHAKE)) * ease(t, SHAKE, SHAKE + .05) * (1 - ease(t, SHAKE + .22, SHAKE + .36))

    # --- the ants -------------------------------------------------------------------------------------------------------------
    def pullers(self):
        n = math.hypot(.72, .69)
        way = (.72 / n, -.69 / n)
        self.way = way

        def spot(t, more=0.0):
            q = self.c.world('leg_l3_tarsus', self.end(), self.at(t))
            l, f = cc.AT(q[0], q[2])
            r = REACH['medium'] + more
            return l + way[0] * r, f + way[1] * r
        face = cc.towards(tuple(-v for v in LOC(*way)))
        p0 = spot(0, .3)
        p1, p2 = (p0[0] + 3.6, p0[1] - .9), (p0[0] + 34 * way[0], p0[1] + 34 * way[1])
        e = OFF1
        sit = lambda *v: list(zip((e, e + .12, e + .26, e + .38, e + .5, 1.92, 2.18), v))  # noqa: E731
        self.L = Fighter('medium', 'medium', [(e + .02, e + .34, p1, 1), (2.08, 6.3, p2, 13)], [(-9, 99, self.held)], start=(*p0, face), tugs=TUGS[:2],
                         words=dict(pitch=sit(0, 18, 31, 27, 28, 27, 0), up=[*sit(0, .9, 1.5, 1.1, 1.3, 1.2, 0)], waist=sit(ZERO, (-10, 0, 0), (-26, 0, 0), (-24, 0, 0), (-25, 0, 0), (-24, 0, 0), ZERO), belly=sit(ZERO, (-9, 0, 0), (4, 0, 0), (0, 0, 0), (2, 0, 0), (2, 0, 0), ZERO)))
        # two on the far side who go on pulling
        tip = lambda k: (lambda t: self.c.world(f'leg_{k}_tarsus', [v['origin'][i] + v['size'][i] * (.75, .5, .5)[i] for v in [next(b for b in self.c.bones if b['name'] == f'leg_{k}_tarsus')['cubes'][0]] for i in range(3)], self.at(t)))  # noqa: E731

        def far(k, label, w):
            q = tip(k)(0)
            l, f = cc.AT(q[0], q[2])
            m = math.hypot(*w)
            return Fighter('small', label, [], [(-9, 99, tip(k))], start=(l + w[0] / m * REACH['small'], f + w[1] / m * REACH['small'], cc.towards(tuple(-v for v in LOC(*w)))))
        self.A, self.F = far('r1', 'small_a', (-.7, .7)), far('r2', 'small_f', (-1, 0))

    def lookers(self):
        # the one who comes to look, and gets it on her head
        h = cc.towards(LOC(*HOME))
        up = cc.towards(LOC(-.30, .95))                 # on her way home she stops beside it and looks round at the creaking
        up = h + (up - h + 180) % 360 - 180
        n, g = LAND, GO
        out = [(SPOT[0] + d * HOME[0], SPOT[1] + d * HOME[1]) for d in (6, 14, 40)]
        self.H = Fighter('small', 'small', [(None, 1.62, [(60, 2), (30, 3.5), (17, 2.5), SPOT], up), (PEEK + .32, PEEK + .62, (SPOT[0] + .3, SPOT[1] + .5), 1), (g, 7.6, out, h)],
                         words=dict(head=[(1.6, ZERO), (1.9, (12, -26, 0)), (n - .30, (16, -30, 0)), (n - .10, (24, -12, 0)), (n, (4, 0, 0)), (n + .08, (-14, 0, 0)), (PEEK, (-12, 0, 0)), (RISE, (2, 0, 0)), (g, (2, 0, 0)), (g + .2, ZERO)],
                                    pitch=[(1.6, 0), (1.9, 9), (n - .02, 9), (n + .06, -3), (n + .3, 0), (RISE - .1, 0), (RISE + .12, 6), (g, 3)],
                                    up=[(1.6, 0), (1.9, .5), (n - .08, .2), (n + .07, -1.5), (n + .2, -.9), (n + .34, -1.15), (RISE - .15, -1.15), (RISE - .04, -1.5), (RISE + .14, 1.5), (RISE + .3, 1.0), (g + .3, .9)],
                                    belly=[(n, ZERO), (n + .07, (16, 0, 0)), (n + .3, (6, 0, 0)), (RISE, (4, 0, 0)), (RISE + .15, (-6, 0, 0)), (g, ZERO)]),
                         fee=[(1.66, LAND - .02, ((40, 12, 14, 6), (44, 16, 10, 8))), (LAND, PEEK, ((-18, 4, -30, -8), (-18, 4, -30, -8))), (PEEK + .04, RISE + .1, ((26, 16, 10, 8), (6, 10, -4, 4))), (RISE + .02, 9, ((8, 26, -8, 12), (12, 30, -4, 10)))])
        # the one who was sprayed: she wipes, and wipes
        w = (21.5, -2.5)
        self.W = Fighter('small', 'wiper', [], start=(*w, looks(w, (6, 3))), clips=[(-1.2, 'groom_antenna_both', 1.0, 11.0, 1.1)])

    def soldier(self):
        stand = (.1, -10.4)
        self.so = Fighter('soldier', 'soldier', [], start=(*stand, cc.YAW))
        ab = lambda x, y, z: (lambda t: self.c.world('abdomen', (x, y, z), self.at(t)))  # noqa: E731
        soil = lambda l, f: (lambda t: LOC(l, f, 0.0))  # noqa: E731
        spots = {'l1': ab(3.0, 12.0, 6.4), 'r1': ab(-3.0, 12.0, 6.4), 'l2': ab(4.0, 10.6, 12.0), 'r2': ab(-4.0, 10.6, 12.0), 'l3': soil(5.0, -16.6), 'r3': soil(-4.6, -16.6)}
        c, p, g = CREAK, POP, GRAB

        def heave(t):
            return T(t, (c, 0), (c + .10, .16), (c + .22, .10), (c + .34, .12), (c + .44, .40), (c + .54, .33), (c + .66, .37), (p, 1.0), (p + .10, 1.25), (p + .34, .7), (p + .7, .25), (5.2, .15), (9, .15))

        def path(t):
            bl, bf, turn = self.b0
            return (*LOC(stand[0], stand[1] + T(t, (1.44, 0), (1.62, -.8), (g - .08, -.9), (g, .3), (c, .3), (p, -1.4), (p + .1, -1.9), (p + .5, -.6), (9, -.6))), cc.YAW - .6 * turn)

        def words(t):
            saw = ease(t, 0, .1) * (1 - ease(t, 1.30, 1.42)) * math.sin(W2 * 2.7 * t)
            h = heave(t)
            shake = ease(t, c, c + .05) * (1 - ease(t, p - .02, p)) * math.sin(W2 * 9 * t)
            br = math.sin(W2 * t / 1.7)
            after = ease(t, p + .30, p + .55)
            see = T(t, (p + .3, 0), (p + .55, 1), (5.4, 1), (5.9, .7))         # she looks after it: down to her left
            low = T(t, (1.44, 0), (1.62, 1), (g - .1, 1), (g, 0))
            return dict(up=4.2 + .6 * low + 1.7 * h - .4 * after, pitch=10 + 5 * low + 15 * h, roll=1.2 * saw + .7 * shake - 5 * see, chest=(-9 + 4 * low + 9 * h, 1.5 * saw, 0),
                        head=(-27 + 12 * low + 30 * h + 4 * see, 4 * saw + 26 * see, 3 * saw + 1.5 * shake + 8 * see),
                        jaws=T(t, (1.40, 5), (1.56, 30), (g - .06, 34), (g, 6), (g + .1, 4), (p, 4), (p + .05, 34), (p + .5, 26), (4.2, 22), (4.4, 6), (4.6, 20), (9, 14)), waist=(-10 - 5 * h, -1.5 * saw, 0),
                        belly=(12 + 1.6 * br - 8 * h + 6 * pulse(t, g - .05, .06, .2), -2 * saw - 8 * see, 0),
                        fe=((22 + 3 * br + 22 * h, 24 + 6 * see, 10, 16), (22 - 3 * br + 22 * h, 24, 10, 16)))
        self.up = Climb(self.so, -5.0, path, words, {k: [(-4.9, -4.5, v)] for k, v in spots.items()})

    def drops(self):
        R, B = random.Random(9), self.blood
        for d, at, p0, p1, fly, high, size, stuck, gone, speck in Fight().blood.drops:      # what was spilt in the fight lies there still
            if p1 and speck:
                B.lie(p1, size)
        me = type('W', (), {'a': self.W.a, 'label': 'wiper'})                              # and the one who got most of it has some of it left
        for size, bone, p in ((.46, 'forebody', (.5, 4.2, -2.6)), (.46, 'head', (-1.2, 2.9, -6.9)), (.40, 'head', (.9, 3.4, -6.6))):
            B.add(-9.0, ZERO, None, .1, 0, size, (me, bone, p))
        q = self.c.world('chest', (3.9, 6.2, .3), self.at(OFF1 - 1e-4))
        w = LOC(*self.way, 0)
        for i in range(9):
            a, far = math.atan2(w[2], w[0]) + R.uniform(-.7, .7), R.uniform(1.5, 6)
            B.add(OFF1 + R.uniform(0, .06), q, (q[0] + far * math.cos(a), 0, q[2] + far * math.sin(a)), .2 + .02 * far, R.uniform(.8, 2.2), R.uniform(.34, .6))
        q = self.c.world('chest', (0, 9.6, 0), self.at(POP - 1e-4))
        for i in range(10):
            a, far = R.uniform(0, W2), R.uniform(5, 9.5)
            B.add(POP - .06 + R.uniform(0, .08), q, (q[0] + far * math.cos(a), 0, q[2] + far * math.sin(a)), .4 + .01 * far, R.uniform(2.5, 4.5), R.uniform(.34, .6))

    # --- a moment --------------------------------------------------------------------------------------------------------------
    def __call__(self, t):
        cp = self.at(t)
        off = [n for n, at in (('hind_l', OFF1), ('shield', CREAK)) if t >= at]
        out = {'armored': ar.without(off, cp) if off else cp}
        for w in self.who:
            out[w.label] = w.pose(t)
        out['armored_hind_l'] = self.put_leg(t)
        if t >= CREAK:
            self.at(t)
            out['armored_shield'] = ar.put(self.shield, self.lid(t))
            rim = self.shield.world('shield', self.on_lid(self.RIM), out['armored_shield'])
        else:
            out['armored_shield'] = ar.put(self.shield, ar.where('armored_shield', self.c, cp) if t > CREAK - .07 else {'at': (0, 0), 'lift': -90})
            rim = mix(self.c.world('shield', (0, 12.05, 3.0), cp), self.c.world('shield', self.RIM, cp), ease(t, 1.5, 1.7))
        hold = (1 - ease(t, 1.42, 1.5)) + ease(t, GRAB - .10, GRAB) * (1 - ease(t, POP, POP + .05))
        self.at(t)
        out['soldier'] = self.up.pose(t, hold, rim)
        self.at(t)
        if t >= CREAK:
            ar.put(self.shield, self.lid(t))
        out.update(self.blood.poses(t, out))
        return out


def scene():
    s = scene.cast = Scene()
    return s.actors, s, SECONDS


def eye(t):
    return [{'from': [-50, 26, 2], 'to': [-5, 2, -1], 'fov': 30}, {'from': [-22, 42, -34], 'to': [-4, 1, 0], 'fov': 30}]
