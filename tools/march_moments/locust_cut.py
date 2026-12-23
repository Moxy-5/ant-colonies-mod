"""The locust is cut up. The one it kicked still has the very leg that did it; a soldier shears it off at the hip, and she sits back with it, looks at it, and gives it a
good shaking: that is for the kick. A second soldier snips the yellow wing off at its root while a small one pulls at its edge: it comes loose, flips over and falls
on her, and nothing is left of her but a wing. A moment later the wing gets up and walks home.

Built on cricket_cut.py (its Hand: feet that stand, jaws pinned to what they hold). The right wings are gone already: others were quicker."""
import math

import _cricket as ck
import _locust as lo
import driver_ants as da
import driver_ants_baby as bb
from cricket_cut import FOLD, Hand, bump, facing, jerk, tugs, unit
from dropped_grub import words

REASON = 'the prey is still, and far too big to be carried whole'
TRUE = ('Seen on driver ants: prey insects are cut into pieces that can be carried (Gotwald 1974); big prey is held by many who pull at its legs; the largest open the large prey (Kronauer 2020). '
        'Borrowed from ants in general: pulling a limb out straight until it gives. Invented: who cuts what, that she keeps the leg that kicked her and shakes it, the wing that falls on the small one and walks off, every timing.')
PLACE = 'edge'
IN = {}
OUT = {'rider': .28, 'locust_fan_l': .28}
SECONDS = 6.8
BITE, OFF = .52, 1.16                               # the first bite is not enough; the leg is off
SHAKE = 1.98                                        # that is for the kick
HOLD, SNIP = 2.62, 3.04                             # the second soldier has the wing's root; it is off
OVER = SNIP + .46                                   # it lies on her
UP, GO = 4.20, 5.00                                 # it moves; it walks
marks = {'first bite': BITE, 'leg off': OFF, 'shakes it': SHAKE, 'wing off': SNIP, 'falls on her': OVER, 'gets up': UP, 'walks': GO}

tr, smooth, S = bb.track, bb.smooth, lo.S
GONE = ['fan_r', 'cover_r']


class Scene:
    def __init__(self):
        c = self.c = lo.whole()
        still = c.still()
        self.tip0 = {k: tuple(v) for k, v in c.end.items()}
        self.hip = {k: c.world(f'leg_{k}_femur', c.pivot[f'leg_{k}_femur'], still) for k in lo.LEGS}
        self.way = {k: unit(self.tip0[k][0] - self.hip[k][0], self.tip0[k][2] - self.hip[k][2]) for k in lo.LEGS}
        self.root = c.world('hindwing_l', c.pivot['hindwing_l'], still)
        self.EDGE = ('hindwing_l_tip', (21.3, 9.4, 3.4))                            # where she has the wing
        self.edge0 = c.world(*self.EDGE, still)
        self.leg, self.fan = lo.piece('locust_hind_r'), lo.piece('locust_fan_l')
        self.cast()

    # --- the locust ---------------------------------------------------------------------------------------------------
    def tug(self, k, t):
        if k == 'r3':
            v = tugs(t, (.10, .5, .22), (.72, .8, .24)) + tr((.88, 0), (OFF - .03, 1.1), (9, 1.1))(t)
            return v if t < OFF else 0.0
        if k == 'l3':
            return tugs(t, (.28, .6, .3), (.82, .7, .26), (1.5, .9, .3), (1.92, .6, .2), (2.3, .9, .3), (2.8, .8, .3), (3.4, .9, .3), (3.75, .7, .2), (4.3, .9, .3), (4.9, .7, .3), (5.4, .9, .3), (6.0, .8, .3))
        v = tugs(t, (.2, .5, .16), (.46, .6, .16), (.9, .6, .14), (1.3, .8, .16), (1.52, .6, .14), (1.9, .7, .16), (2.2, .8, .16)) + tr((2.7, 0), (3.0, 1.0), (9, 1.0))(t)
        return v if t < SNIP else 0.0

    def body(self, t):
        x = z = yaw = roll = 0.0
        for k, much, ya, ro in (('r3', .5, 2.8, 4.0), ('l3', .45, -2.4, -3.0)):
            v, d = self.tug(k, t), self.way[k]
            x, z, yaw, roll = x + much * v * d[0], z + much * v * d[1], yaw + ya * v, roll + ro * v
        v = self.tug('wing', t)
        x, roll = x + .25 * v, roll - 3.0 * v
        a, b = jerk(t, OFF), jerk(t, SNIP, .6)
        x, z, yaw, roll = x + .9 * a - .4 * b, z - .25 * a, yaw - 4 * a + b, roll - 8 * a + 6 * b
        press = bump(t, BITE - .02, BITE + .16) + bump(t, OFF - .16, OFF + .06) + .8 * bump(t, HOLD - .03, HOLD + .15) + .7 * bump(t, SNIP - .05, SNIP + .12)
        return x, z, yaw, roll, -.12 * press

    def tip(self, k, t):
        """Where the held end of a hind leg is."""
        x, y, z = self.tip0[k]
        x0, z0, *_ = self.body(t)
        v, d = self.tug(k, t), self.way[k]
        lift = tr((0, .35), (.34, .6), (9, .8))(t)
        side = .25 * math.sin(5.3 * t + (0 if k == 'l3' else 2))
        return x + .55 * x0 + d[0] * .7 * v - d[1] * side, y + (.9 * lift + .3 * v), z + .55 * z0 + d[1] * .7 * v + d[0] * side

    def locust(self, t):
        x, z, yaw, roll, up = self.body(t)
        st = lo.STILL
        held = {k: self.tip(k, t) for k in ('l3', 'r3') if k == 'l3' or t < OFF}
        w = 5 * jerk(t - .04, OFF) - 4 * jerk(t - .04, SNIP)
        fl = st['feelers']
        v = self.tug('wing', t)
        wl = st['wings'][0]
        self.c.at, self.c.yaw, self.c.lift = (0.0, 0.0), 0.0, 0.0
        return self.c.still(slide=(x / S, -z / S), yaw=yaw, roll=st['roll'] + roll, up=st['up'] + up / S, head=(st['head'][0], st['head'][1] - .6 * yaw, st['head'][2] + .5 * w), tips=held,
                            wings=((wl[0], wl[1] + 5 * v + .6 * roll, wl[2] - 1.5 * v, *wl[3:]), st['wings'][1]),
                            feelers=((fl[0][0], fl[0][1] + w, fl[0][2]), (fl[1][0], fl[1][1] - w, fl[1][2])))

    # --- what is off --------------------------------------------------------------------------------------------------
    def state(self, kind, t):
        if not hasattr(self, kind):
            setattr(self, kind, lo.where(kind, self.c, self.locust(t - 1e-4)))
        return getattr(self, kind)

    TOE = ('leg_r3_tarsus',)

    def pole(self, point, k1, yaw, rise):
        """The leg by its foot's end at a point, out along yaw and up by `rise` degrees, its knee on top."""
        q, bones = self.leg, lo.bend('locust_hind_r', -42, 0)
        i = q.pivot
        c = next(b for b in q.bones if b['name'] == 'leg_r3_tarsus')['cubes'][0]
        toe = ('leg_r3_tarsus', tuple(o + s * k for o, s, k in zip(c['origin'], c['size'], (.45, .5, .5))))
        p = lo.put(q, dict(turn=[[1, 0, 0], [0, 1, 0], [0, 0, 1]], bones=bones))
        foot, knee, hip = q.world(*toe, p), q.world('leg_r3_tibia', i['leg_r3_tibia'], p), q.world('leg_r3_femur', i['leg_r3_femur'], p)
        along = da.sub(hip, foot)
        a, b = math.radians(yaw), math.radians(rise)
        to = [-math.sin(a) * math.cos(b), math.sin(b), -math.cos(a) * math.cos(b)]
        turn = da.mul(da.frame(to, da.cross((0, 1, 0), to)), da.tr(da.frame(along, da.cross(da.sub(knee, foot), along))))
        s0 = self.state('locust_hind_r', OFF)
        s = ck.mix(s0, dict(at=(0, 0), lift=0, turn=turn, bones=bones), k1) if k1 < 1 else dict(turn=turn, bones=bones)
        p = lo.held(q, s['bones'], s['turn'], toe, point)
        low = q.lowest(p)
        if low < .04:                               # its thick end does not go into the ground
            r = math.degrees(math.asin(min(1, (.06 - low) / 11)))
            return self.pole(point, k1, yaw, rise + max(.5, r)) if k1 >= 1 and rise < 40 else p
        return p

    ROUND = 8                                       # it comes down turned so far, so that the middle of it is on her

    def wing(self, point, t):
        """The wing by its edge at a point: as it came off, over backwards on her, and then where she goes."""
        s0 = self.state('locust_fan_l', SNIP)
        d = da.mk.unit([self.root[0] - self.edge0[0], 0, self.root[2] - self.edge0[2]])
        axis = da.cross(d, (0, 1, 0))
        w = 2 * math.pi
        go = 2 * w / 2 * self.s.strides(t)
        walk = smooth((t - GO) / .3)
        over = tr((SNIP, 0), (SNIP + .10, 34), (SNIP + .30, 116), (OVER, 147), (OVER + .10, 139), (OVER + .22, 145), (UP, 145), (UP + .08, 132), (UP + .22, 144), (UP + .34, 138), (GO, 144), (9, 145))(t) + 1.6 * walk * math.sin(2 * go)
        lean = tr((SNIP, 0), (SNIP + .2, 14), (OVER, -4), (OVER + .1, 3), (OVER + .2, 0), (9, 0))(t) + 3 * walk * math.sin(go)
        now = self.s.path(t)[2] - self.s.path(SNIP)[2] + tr((UP, 0), (UP + .12, 13), (UP + .26, -12), (UP + .40, 5), (GO, 0), (9, 0))(t) + 2.5 * walk * math.sin(go - .6) + self.ROUND * smooth((t - SNIP - .08) / .34)
        turn = da.mul(ck._about(axis, math.radians(over)), da.mul(ck._about(d, math.radians(lean)), s0['turn']))
        turn = da.mul(ck._yaw(now), turn)
        edge = (self.EDGE[0], tuple(p - v for p, v in zip(self.EDGE[1], lo.SHIFT['locust_fan_l'])))           # (a piece's numbers are its own)
        return lo.held(self.fan, s0['bones'], turn, edge, point)

    # --- the ants -------------------------------------------------------------------------------------------------------
    def cast(self):
        self.sitter()
        self.dragger()
        self.small()
        self.first()
        self.second()

    def stands(self, k, far):
        d = self.way[k]
        x, _, z = self.tip0[k]
        return x + d[0] * far, z + d[1] * far, facing((-d[0], -d[1]))

    def sitter(self):
        """The one it kicked."""
        d, e, h = self.way['r3'], OFF, SHAKE
        L = lambda t: self.tug('r3', t)  # noqa: E731
        w = 2 * math.pi
        rage = lambda t: math.sin(w * 2.7 * (t - h)) * smooth((t - h) / .06) * (1 - smooth((t - h - .72) / .16))  # noqa: E731
        self.rage = rage
        self.m1 = Hand('medium', self.stands('r3', 4.75), [(e + .02, e + .34, 1, (6.0 * d[0], 6.0 * d[1], 0), .05, .14), (3.05, 3.7, 2.5, (1.6 * d[0], 1.6 * d[1], 10), .12, .2), (4.1, 7.6, 7.0, (20 * d[0], 20 * d[1], 14), .2, .1)], words('medium', dict(
            up=lambda t: tr((0, -.9), (.5, -1.0), (e - .02, -1.35), (e + .10, 1.0), (e + .24, 1.5), (e + .34, 1.1), (e + .43, 1.3), (h - .18, 1.2), (h - .04, .2), (h + .8, .2), (3.1, .1), (9, .2))(t) - .35 * L(t),
            pitch=lambda t: tr((0, -7), (.4, -3), (e, 5), (e + .12, 24), (e + .24, 34), (e + .36, 29), (e + .46, 31), (h - .2, 30), (h - .04, 9), (h + .8, 8), (3.1, 3), (9, 3))(t) + 5 * L(t), slide=0,
            chest=tr((0, -5), (e, -2), (e + .15, 6), (h - .2, 6), (h, 3), (9, 0)), head=tr((0, -10), (e, -8), (e + .14, 2), (e + .3, -16), (h - .3, -20), (h, 4), (h + .8, 3), (3.1, -4), (9, -4)),
            turn=lambda t: 4 * math.sin(11 * t) * L(t) * (t < e) + 24 * rage(t), jaws=-13, waist=lambda t: tr((0, 2), (e, -4), (e + .2, -28), (h - .2, -28), (h, -6), (9, -2))(t) - 4 * L(t),
            belly=lambda t: tr((0, 6), (e, 8), (e + .12, -6), (e + .3, 10), (h - .2, 8), (h, 3), (9, 4))(t), wag=lambda t: 5 * math.sin(11 * t - 1) * L(t) * (t < e) - 15 * rage(t - .05),
            tilt=lambda t: tr((e + .42, 0), (e + .50, 13), (h - .24, 13), (h - .1, 0))(t) + 7 * rage(t - .02), roll=lambda t: tr((e, 0), (e + .16, 5), (e + .4, -2), (h, 0), (9, 0))(t) + 4 * rage(t - .03), heavy=tr((0, 0), (h + .8, 0), (3.2, 1), (9, 1)),
            step=1.4)))
        self.m1.up = {n: tr((e, 0), (e + .10, v), (e + .22, v * .8), (e + .38, v), (h - .2, v * .9), (h - .06, 0), (9, 0)) for n, v in (('l1', 5.2), ('r1', 4.2))}
        self.m1.a.label = 'crook'

    def dragger(self):
        """The other hind leg: she pulls, and it does not come."""
        L = lambda t: self.tug('l3', t)  # noqa: E731
        self.m2 = Hand('medium', self.stands('l3', 4.75), [(8.0, 8.4, .5, (0, 0, 0), .1, .1)], words('medium', dict(
            up=lambda t: -1.1 - .35 * L(t), pitch=lambda t: -4 + 7 * L(t), slide=0, chest=-3, head=lambda t: -13 + 2 * L(t), turn=lambda t: -5 * math.sin(8 * t + 1) * L(t), jaws=-13,
            waist=lambda t: 3 - 5 * L(t), belly=lambda t: 9 - 9 * L(t), wag=lambda t: 5 * math.sin(8 * t) * L(t), step=1.2)))
        self.m2.stand = {'l1': (0, -.8), 'r1': (0, -1.3)}
        self.m2.a.label = 'medium_b'

    def small(self):
        """The small one at the wing."""
        L = lambda t: self.tug('wing', t)  # noqa: E731
        x, _, z = self.edge0
        d = unit(x - self.root[0], z - self.root[2])
        e, st = SNIP, 2.925
        v = OUT['rider'] * da.PER_BLOCK
        yaw = facing((-d[0], -d[1]))
        n = 9
        away = GO
        self.s = Hand('small', (x + 2.7 * d[0], z + 2.7 * d[1], yaw), [(e + .01, e + .24, 1, (2.0 * d[0], 2.0 * d[1], 0), .04, .1), (UP + .16, GO + .02, 4, (6.0, -1.0, -yaw), .1, .1), (away + .02, away + .02 + n * st / v + .12, n, (3.4, -n * st, 0), .24, .01),
                                       (away + .14 + n * st / v, away + .14 + 2 * n * st / v, n, (0, -n * st, 0), .01, .01)], words('small', dict(
            up=lambda t: tr((0, -.3), (e, -.5), (e + .08, .9), (e + .2, .2), (OVER - .06, .2), (OVER + .03, -1.5), (OVER + .16, -1.0), (UP - .02, -1.1), (UP + .08, .5), (UP + .2, .0), (UP + .32, .4), (GO, .2), (9, .1))(t) - .3 * L(t),
            pitch=lambda t: tr((0, -4), (e, 2), (e + .09, 17), (e + .22, 8), (OVER, -4), (UP, -3), (UP + .1, 7), (GO, 3), (9, 3))(t) + 7 * L(t), slide=0, chest=tr((0, -2), (e, 0), (e + .1, 5), (OVER, -3), (GO, 2), (9, 2)),
            head=tr((0, -4), (e, -3), (e + .1, 8), (OVER, -4), (UP, -3), (UP + .1, 8), (GO, 5), (9, 5)), turn=lambda t: 6 * math.sin(17 * t) * L(t) * (t < e), jaws=-4,
            waist=lambda t: tr((0, 0), (e, -4), (e + .1, -14), (OVER, 5), (GO, 0), (9, 0))(t) - 6 * L(t), belly=lambda t: tr((0, 4), (e, 6), (e + .12, 10), (OVER, 5), (GO, 4), (9, 4))(t) - 7 * L(t) * (t < e),
            wag=lambda t: 6 * math.sin(17 * t - 1) * L(t) * (t < e), heavy=tr((0, 0), (GO, 0), (GO + .3, .6), (9, .6)), step=1.1)))
        self.s.a.label = 'rider'

    def air(self, who, t, i, side, keys):
        x, y, f = FOLD[who.a.name]
        w = math.sin(5.1 * t + 2.2 * i) + .5 * math.sin(8.3 * t + i)
        return tr(*keys)(t), (side * (x + .25 * w), y + .4 * math.sin(6.4 * t + 1.7 * i), f + .4 * w)

    def first(self):
        """The soldier at the hind leg."""
        a = math.radians(6)
        d = (-math.cos(a), math.sin(a))
        h, b, e = self.hip['r3'], BITE, OFF
        self.a = Hand('soldier', (h[0] + 11.0 * d[0], h[2] + 11.0 * d[1], facing((-d[0], -d[1]))), [(1.9, 2.5, 1, (2.6 * d[0], 2.6 * d[1], 0), .12, .2), (4.6, 7.4, 3, (-9, -8, 55), .2, .2)], words('soldier', dict(
            up=tr((0, .3), (b - .16, 1.2), (b, -.4), (b + .16, -.9), (.84, -.7), (.98, .2), (e - .14, -.3), (e, -.6), (e + .08, 1.4), (1.8, .6), (9, .3)),
            pitch=tr((0, -4), (b - .14, 3), (b, -6), (.84, -5), (e - .1, -7), (e, -8), (e + .1, 5), (1.9, 2), (2.6, 4), (9, 2)), slide=0, chest=tr((0, -3), (b, -5), (e, -6), (e + .12, 4), (9, 2)),
            head=tr((0, -12), (b - .14, -4), (b, -14), (e, -16), (e + .10, 3), (1.9, -3), (2.4, 4), (9, 1)), tilt=tr((b + .06, 0), (b + .20, 10), (.82, 9), (.96, 0), (e - .12, -4), (e - .02, -9), (e + .1, 0), (9, 0)),
            roll=tr((b, 0), (b + .2, 3), (.9, 0), (e - .02, -5), (e + .15, 0), (9, 0)), turn=tr((1.7, 0), (2.05, 12), (2.9, 12), (3.3, -6), (4.2, -6), (4.6, 0), (9, 0)),
            jaws=tr((0, 14), (.28, 16), (b - .07, 36), (b, -4), (b + .1, -7), (.86, -7), (1.0, 12), (1.06, 12), (e - .03, -12), (e + .02, -24), (e + .2, -24), (1.9, 2), (9, 4)),
            waist=tr((0, 0), (b, 4), (e, 5), (e + .14, -7), (2.0, 0), (9, 0)), belly=tr((0, 4), (b, 9), (.9, 5), (e, 11), (e + .15, -4), (2.0, 5), (9, 4)), step=1.6),
            air=lambda t, i, side: self.air(self.a, t, i, side, ((.40, 0), (.55, 1), (9, .9)))))
        self.a.stand = {'r1': (2.1, -.5), 'l2': (-1.5, 0), 'r3': (0, .9)}
        self.a.calm = tr((1.8, 1), (2.2, 0), (9, 0))

    U = unit(.68, -.73)

    def second(self):
        """The one who ended it: she lets go of the neck, waits, and goes for the root of the wing."""
        u, r, c, e = self.U, self.root, HOLD, SNIP
        self.b = Hand('soldier', (r[0] + 13.6 * u[0], r[2] + 13.6 * u[1], facing((-u[0], -u[1]))), [(c - .62, c - .04, 1, (-3.6 * u[0], -3.6 * u[1], 0), .14, .2), (e + .5, e + 1.1, 1, (2.6 * u[0], 2.6 * u[1], 0), .12, .2)], words('soldier', dict(
            up=tr((0, .4), (c - .5, .6), (c - .1, 2.0), (c, 1.2), (e - .05, .9), (e + .08, 2.0), (3.8, 1.0), (9, .5)), pitch=tr((0, 2), (c - .5, 3), (c - .1, 8), (c, 2), (e, 0), (e + .1, 8), (3.9, 3), (9, 2)), slide=0,
            chest=tr((0, -2), (c - .1, 4), (c, -1), (e, -3), (e + .12, 4), (9, 0)), head=tr((0, -4), (c - .5, 0), (c - .1, -4), (c, -18), (e, -21), (e + .12, 2), (3.9, 0), (9, -3)), turn=lambda t: 3 * math.sin(1.7 * t) * (1 - smooth((t - c + .5) / .3)),
            tilt=lambda t: tr((c, 0), (c + .16, -7), (e - .02, 8), (e + .12, 0), (9, 0))(t), jaws=tr((0, 4), (c - .5, 8), (c - .07, 36), (c, 3), (e - .16, 1), (e - .1, 16), (e - .04, 16), (e, -22), (e + .2, -22), (3.9, 4), (9, 4)),
            waist=tr((0, 0), (c - .1, -5), (c + .1, 3), (e, 4), (e + .15, -6), (9, 0)), belly=tr((0, 5), (c - .1, 1), (c + .1, 8), (e, 10), (e + .15, -2), (9, 4)), step=1.6),
            air=lambda t, i, side: self.air(self.b, t, i, side, ((0, .8), (c - .2, 1), (9, .8)))))
        self.b.a.label = 'soldier2'

    # --- a moment -------------------------------------------------------------------------------------------------------
    def pulls(self, who, point, off, t):
        """Before the cut her jaws are where the thing is; after it the thing is where her jaws are."""
        if t < off:
            return who.pose(t, (point(t), 1.0)), point(t)
        if not hasattr(who, 'kept'):
            who.kept = who.own(point(off - 1e-6))
        x, y, f = who.kept
        g = who.out(who.path(t), (x, -f - who.spread))
        p = who.pose(t, ((g[0], y * who.a.size, g[1]), 1 - smooth((t - off) / .22)))
        return p, who.a.place(who.jaw_mid(p))

    def pose_at(self, t):
        out = {}
        whole = self.locust(t)
        grip = lambda k: (lambda s: (lambda q: (q[0], q[1] + .25, q[2]))(self.tip(k, s)))  # noqa: E731
        p, jaw = self.pulls(self.m1, grip('r3'), OFF, t)
        out['crook'] = lo.crook(p)
        if t < OFF:
            out[self.leg.label] = lo.hidden()
            self.leg.at, self.leg.lift, self.leg.yaw = (0.0, 0.0), 0.0, 0.0
        else:
            u = t - OFF
            now = self.m1.path(t)
            rise = tr((0, 10), (.10, 42), (.26, 20), (.36, -8), (.44, -30), (.52, -18), (.60, -30), (SHAKE - OFF - .16, -30), (SHAKE - OFF, 13), (SHAKE - OFF + .72, 13), (SHAKE - OFF + .92, -20), (9, -20))(u) + 7 * abs(self.rage(t - .04))
            out[self.leg.label] = self.pole(jaw, smooth(u / .16), now[2] + tr((0, 0), (.12, 14), (.4, 5), (9, 5))(u) - 40 * self.rage(t - .03), rise)
        out['medium_b'], _ = self.pulls(self.m2, grip('l3'), 99, t)
        def edge(s):
            return self.c.world(*self.EDGE, self.locust(s))
        out['rider'], jaw = self.pulls(self.s, edge, SNIP, t)
        if t < SNIP:
            out[self.fan.label] = lo.hidden()
            self.fan.at, self.fan.lift, self.fan.yaw = (0.0, 0.0), 0.0, 0.0
        else:
            out[self.fan.label] = self.wing(jaw, t)
        x, z, *_ = self.body(t)
        h = self.hip['r3']
        high = tr((0, 1.7), (.3, 1.9), (BITE - .12, 3.0), (BITE, 1.6), (.88, 1.5), (1.02, 2.0), (OFF - .05, 1.8), (OFF + .08, 3.6), (9, 3.0))(t)
        far = tr((0, 1.4), (BITE - .12, 1.5), (BITE, .45), (OFF, .2), (OFF + .1, 1.2), (9, 1.5))(t)
        out['soldier'] = self.a.pose(t, ([h[0] + x - far, high, h[2] + z + .3 * far], 1 - smooth((t - OFF - .10) / .4)))
        r = self.root
        high = tr((0, 4.6), (HOLD - .1, 4.6), (HOLD, 2.9), (SNIP, 2.5), (SNIP + .1, 4.2), (9, 4.2))(t)
        out['soldier2'] = self.b.pose(t, ([r[0] + x + 1.0, high, r[2] + z - .2], smooth((t - HOLD + .30) / .24) * (1 - smooth((t - SNIP - .02) / .3))))
        self.c.at, self.c.yaw, self.c.lift = (0.0, 0.0), 0.0, 0.0
        out['locust'] = lo.without(GONE + (['hind_r'] if t >= OFF else []) + (['fan_l'] if t >= SNIP else []), whole)
        return out


def scene():
    s = scene.cast = Scene()
    return [s.c, s.a.a, s.m1.a, s.m2.a, s.s.a, s.b.a, s.leg, s.fan], s.pose_at, SECONDS


def eye(t):
    k = smooth((t - 4.4) / 1.2)
    a = (2 + 5 * k, 1.5, 1 - 5 * k)
    return [{'from': [a[0] + 34, a[1] + 34, a[2] + 12], 'to': list(a), 'fov': 32}, {'from': [a[0] + 6, a[1] + 46, a[2] + 26], 'to': list(a), 'fov': 32}]
