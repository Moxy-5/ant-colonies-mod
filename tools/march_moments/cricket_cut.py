"""The cricket is cut up. It lies still; many hold it by the legs and pull. A soldier shears through the big left hind leg (the first bite is not enough), and
the medium one who pulled at it sits back with it. One quick snip, and a small one has a leg much too long for her: she stands with it like a flagpole, looks
round, and runs. A second soldier comes, clamps the neck: now that somebody holds the cricket, the one at the right hind leg pulls hers off alone and
does not even notice. The head is the hardest: three bites, a rest between them. A medium one steps over it, lifts it under her chin and carries it home.

Who pulls has her jaws pinned to the leg (Baby on board's _hold), and the leg is where the cricket's body is; so a jerk at one side is felt at all others.
The cricket's body is worked out first, then what is cut off, then the ants.
"""
import math

import _cricket as ck
import driver_ants as da
import driver_ants_baby as bb
from dropped_grub import Carrier, words

REASON = 'the prey is still, and it is far too big to be carried whole'
TRUE = ('Seen on driver ants: big prey is pinned by many who hold and pull its legs, then cut into pieces that can be carried (Gotwald 1974); workers of all sizes have sharp cutting jaws, '
        'not blunt holding ones as other army ants do (Kronauer 2020), and the largest open the large prey; pieces are carried slung under the body; a piece goes with an ant that fits its size '
        '(Franks et al. 1999; Huber et al. 2026). Borrowed from ants in general: pulling a limb out straight until it gives. Invented: who cuts what and in which order, '
        'the puller who sits back, the leg held up like a pole, that one does not notice hers is off, the head held under the chin and not further back, every timing.')
PLACE = 'edge'
IN = {'soldier2': .25}
OUT = {'small': .28, 'cricket_leg': .28, 'medium2': .31, 'cricket_head': .31}
SECONDS = 7.4
BITE, OFF1 = .66, 1.52                              # the first soldier's first bite; the left hind leg is off
SNIP = 2.36                                         # the small leg
CLAMP, OFF2 = 3.32, 3.86                            # the second soldier has the neck; the right hind leg is pulled off
AGAIN, OFF3 = 4.44, 4.96                            # her second bite; the head is off
OVER, TURN, GO = 5.62, 5.86, 6.62                   # the head is taken up; she turns with it; she goes
marks = {'first bite': BITE, 'hind leg off': OFF1, 'small leg off': SNIP, 'neck held': CLAMP, 'other leg off': OFF2, 'head off': OFF3, 'taken up': OVER, 'home': GO}

tr, smooth = bb.track, bb.smooth
S = ck.S


def bump(t, a, b):
    return math.sin(math.pi * min(1.0, max(0.0, (t - a) / (b - a))))


def jerk(t, at, much=1.0, quick=.05, slow=.22):
    """A thing let go: there at once, back more slowly, a little too far."""
    u = t - at
    return 0.0 if u <= 0 else much * smooth(u / quick) * math.exp(-max(0, u - quick) / slow) * math.cos(max(0, u - quick) * 9)


def tugs(t, *ts):
    """Short pulls: (when, how hard, how long)."""
    return sum(k * smooth((t - a) / (.3 * d)) * (1 - smooth((t - a - .45 * d) / (.55 * d))) for a, k, d in ts)


def unit(x, z):
    r = math.hypot(x, z)
    return x / r, z / r


def facing(d):
    """The yaw of somebody who looks along (x, z)."""
    return math.degrees(math.atan2(-d[0], -d[1]))


class Hand(Carrier):
    """A Carrier who can stand with a foot elsewhere (stand), take a foot up in the air (up), and rises on her own words."""
    stand = {}                                      # {leg: (left, ahead)} her own units, while she stands
    up = {}                                         # {leg: track of how high}, own units
    calm = staticmethod(lambda t: 1.0)              # how much of `stand` holds

    def feet_at(self, t, now, wide, tuck, lift):
        feet = super().feet_at(t, now, wide, tuck, lift)
        k = self.calm(t)
        for n, (x, f) in self.stand.items():
            a, b, c = feet[n]
            feet[n] = (a + k * x, b, c + k * f)
        for n, h in self.up.items():
            a, b, c = feet[n]
            v = h(t)
            feet[n] = (a, b + v, c + .35 * v)
        return feet

    def ahead(self, t, side, y, f):
        """A place in her frame, stage units: to her left, up, ahead."""
        return self.spot(t, side, y, f)


def back(t, *keys):
    """Feelers folded back out of harm's way, keys (second, 0 or 1); else they tap the ground."""
    return tr(*keys)(t)


FOLD = {'soldier': (5.2, 7.2, 5.0), 'medium': (5.0, 6.4, 4.4), 'small': (4.4, 5.8, 4.6)}


class Scene:
    def __init__(self):
        c = self.c = ck.whole()
        still = c.still()
        self.tip0 = {k: tuple(v) for k, v in c.end.items()}
        self.hip = {k: c.world(f'leg_{k}_femur', c.pivot[f'leg_{k}_femur'], still) for k in ck.LEGS}
        self.neck = c.world('head', c.pivot['head'], still)
        self.way = {k: unit(self.tip0[k][0] - self.hip[k][0], self.tip0[k][2] - self.hip[k][2]) for k in ck.LEGS}
        self.pieces = {'l3': ck.piece('cricket_hind_l'), 'r3': ck.piece('cricket_hind_r'), 'l1': ck.piece('cricket_leg'), 'head': ck.piece('cricket_head')}
        self.off = {'l3': OFF1, 'r3': OFF2, 'l1': SNIP, 'head': OFF3}
        self.at_cut = {}
        self.pullers()
        self.shears()
        self.catch()

    # --- the cricket --------------------------------------------------------------------------------------------------
    def tug(self, k, t):
        """How hard this leg is pulled, 0 to about 1; past its cut 0."""
        if k == 'l3':
            v = tugs(t, (.30, .55, .22), (.86, .8, .26)) + tr((1.10, 0), (1.40, 1.0), (9, 1.0))(t)
        elif k == 'r3':
            v = tugs(t, (.12, .5, .3), (.62, .45, .2), (1.02, .9, .3), (2.02, .9, .3), (2.55, .6, .2), (2.86, .9, .3)) + tr((CLAMP, 0), (OFF2 - .06, 1.25), (9, 1.25))(t)
        else:
            v = tugs(t, (.20, .5, .16), (.42, .7, .16), (.78, .6, .14), (1.00, .8, .16), (1.22, .6, .14), (1.74, .7, .16), (1.94, .8, .16)) + tr((2.08, 0), (2.28, 1.0), (9, 1.0))(t)
        return v if t < self.off[k] else 0.0

    def tip(self, k, t):
        """Where the held end of a leg is on the stage."""
        x, y, z = self.tip0[k]
        high, far = {'l3': (1.15, 1.25), 'r3': (.95, 1.1), 'l1': (.75, .62)}[k]
        v, d = self.tug(k, t), self.way[k]
        lift = tr((0, 0), (.34, .55), (1.2, .85), (9, .85))(t)
        x0, z0, *_ = self.body(t)
        side = .28 * tr((0, 0), (.4, 1), (9, 1))(t) * math.sin(5.3 * t + (0 if k == 'l3' else 2))
        return (x + .55 * x0 + d[0] * far * v - d[1] * side, y + high * (lift + .3 * v), z + .55 * z0 + d[1] * far * v + d[0] * side)

    def body(self, t):
        """The cricket's own body: how far it is pulled about (x, z, stage units), its yaw to its left, its roll, how high."""
        x = z = yaw = roll = 0.0
        for k, much in (('l3', .55), ('r3', .5), ('l1', .22)):
            v, d = self.tug(k, t), self.way[k]
            held = 1 - .8 * smooth((t - CLAMP) / .1) * (1 - smooth((t - 5.6) / .3))       # a soldier has it by the neck: it stays where it is
            x, z = x + much * v * d[0] * held, z + much * v * d[1] * held
            yaw += {'l3': -3.0, 'r3': 3.0, 'l1': 1.2}[k] * v * held
            roll += {'l3': -4.0, 'r3': 4.5, 'l1': -1.5}[k] * v
        # each time one lets go the others have it: a jerk to their side
        a, b, d = jerk(t, OFF1), jerk(t, OFF2, .8), jerk(t, OFF3)
        x += -.95 * a + .22 * b + .3 * jerk(t, SNIP, -.5)
        z += .30 * a - .15 * b + .55 * d
        yaw += 5 * a - 3 * b + 2 * d
        roll += 9 * a - 8 * b + 2 * d
        # the bites press it down and shake it
        press = bump(t, BITE - .02, BITE + .16) + bump(t, OFF1 - .16, OFF1 + .06) + .5 * bump(t, SNIP - .04, SNIP + .1) + 1.1 * bump(t, CLAMP - .03, CLAMP + .18) + bump(t, AGAIN - .02, AGAIN + .16)
        saw = self.saw(t)
        x += .10 * saw
        yaw += 1.6 * saw
        settle = -.55 * smooth((t - OFF1) / .2) - .5 * smooth((t - OFF2) / .2)                # with the big legs gone it rolls less, and lies
        return x, z, yaw, roll + .4 * settle, -.10 * press

    def saw(self, t):
        """The second soldier's head from side to side: a few strokes, a rest, a few harder ones."""
        k = smooth((t - 3.94) / .08) * (1 - smooth((t - 4.16) / .08)) * .7 + smooth((t - AGAIN - .1) / .06) * (1 - smooth((t - OFF3 + .02) / .05))
        return k * math.sin(2 * math.pi * 6.5 * (t - 3.94))

    def stretch(self, t):
        """The neck pulled long, model units."""
        return tr((3.55, 0), (3.8, .35), (4.2, .5), (4.4, .45), (AGAIN + .1, .7), (OFF3, 1.5), (9, 1.5))(t) + .25 * tugs(t, (.55, .5, .3), (1.8, .7, .3))

    def cricket(self, t):
        c = self.c
        x, z, yaw, roll, up = self.body(t)
        s0 = ck.STILL
        held = {k: self.tip(k, t) for k in ('l3', 'r3', 'l1') if t < self.off[k]} if t > 0 else {}
        tail = 2.5 * jerk(t - .05, OFF1) + 2 * jerk(t - .05, OFF2)
        fl = s0['feelers']
        w = 5 * jerk(t - .04, OFF1) - 4 * jerk(t - .04, CLAMP, .7) + 2 * self.saw(t - .06)
        p = c.still(slide=(x / S, -z / S), yaw=yaw, roll=s0['roll'] + roll, up=s0['up'] + up / S,
                    head=(s0['head'][0] + 1.2 * self.saw(t), s0['head'][1] - .6 * yaw, s0['head'][2]), belly=(s0['belly'][0], s0['belly'][1] + tail, 0),
                    feelers=((fl[0][0], fl[0][1] + w, fl[0][2]), (fl[1][0], fl[1][1] - w, fl[1][2])), tips=held)
        r = p['head']
        p['head'] = (r[0], (0, .15 * self.stretch(t), -self.stretch(t)), (1, 1, 1))
        return p

    PART = {'l3': 'hind_l', 'r3': 'hind_r', 'l1': 'l1', 'head': 'head'}

    # --- what is off --------------------------------------------------------------------------------------------------
    def state(self, k):
        """Where the piece was, seen from the whole, at the moment it came off."""
        if k not in self.at_cut:
            t = self.off[k] - 1e-4
            self.at_cut[k] = ck.where(self.pieces[k].name, self.c, self.cricket(t), 'l1' if k == 'l1' else None)
        return self.at_cut[k]

    def end_of(self, k, pose):
        """The foot's end of a leg piece on the stage."""
        q = self.pieces[k]
        w = -1 if k == 'r3' else 1
        c = next(b for b in q.bones if b['name'] == 'leg_tarsus')['cubes'][0]
        return q.world('leg_tarsus', (c['origin'][0] + (c['size'][0] if w > 0 else 0), c['origin'][1] + .3, c['origin'][2] + c['size'][2] / 2), pose)

    def leg(self, k, point, k1, yaw, pitch, roll, knee, ankle, floor=True):
        """A cut leg held by its foot's end at a point: from how it was as it came off (k1 0) to how it is told (1). floor: its thigh does not sink in."""
        q, s0 = self.pieces[k], self.state(k)

        def lay(pitch):
            to = dict(at=(0, 0), yaw=yaw, pitch=pitch, roll=roll, bones=ck.bend(q.name, knee, ankle))
            s = dict(ck.mix(s0, to, k1), at=(0, 0), lift=0)
            p = ck.put(q, s)
            e = self.end_of(k, p)
            q.at, q.lift = (point[0] - e[0], point[2] - e[2]), point[1] - e[1]
            return p
        p = lay(pitch)
        if floor:
            low = self.low(q, p)
            for _ in range(4):
                if low > .02 or k1 < .3:
                    break
                pitch += min(8, max(.4, (.05 - low) * 6.5))
                p = lay(pitch)
                low = self.low(q, p)
            if low < 0:
                q.lift -= low
        return p

    def low(self, q, pose):
        if not hasattr(q, 'cs'):
            q.cs = [[c for u in b['cubes'] for c in u['c']] for b in q.data()['bones']]
        return min((m[1] * c[0] + m[4] * c[1] + m[7] * c[2] + m[10] for cs, m in zip(q.cs, q.matrices(pose)) for c in cs), default=0)

    @staticmethod
    def hidden():
        return {'piece': ((0, 0, 0), (0, ck.HIDE, 0), (1, 1, 1))}

    # --- those who pull -------------------------------------------------------------------------------------------------
    def stands(self, k, name, far, way=None, lean=0.0):
        """Her place and heading when her jaws are at the end of leg k and she pulls straight on."""
        d = way or self.way[k]
        x, _, z = self.tip0[k]
        return x + d[0] * far, z + d[1] * far, facing((-d[0], -d[1])) + lean

    def pullers(self):
        L = {k: (lambda t, k=k: self.tug(k, t)) for k in ('l3', 'r3', 'l1')}
        # the one who sits back
        x, z, yaw = self.stands('l3', 'medium', 4.75)
        d = self.way['l3']
        e = OFF1
        self.m1 = Hand('medium', (x, z, yaw), [(e + .02, e + .34, 1, (2.5 * d[0], 2.5 * d[1], 0), .06, .14),
                                               (2.16, 3.30, 3, (4.6, 3.0, -16), .15, .2), (3.5, 4.5, 2.5, (4.2, 1.9, -14), .2, .2), (4.9, 7.6, 5.5, (9.5, 4.0, -12), .2, .1)], words('medium', dict(
            up=lambda t: tr((0, -.9), (.5, -1.0), (e - .02, -1.35), (e + .10, .9), (e + .24, 1.0), (e + .36, .2), (e + .55, .3), (2.2, .2), (2.5, -.2), (9, -.2))(t) - (.35 * L['l3'](t)),
            pitch=lambda t: tr((0, -7), (.4, -3), (e, 5), (e + .12, 27), (e + .26, 24), (e + .40, 27), (2.02, 26), (2.24, 4), (2.6, 2), (9, 2))(t) + 5 * L['l3'](t),
            slide=tr((0, 0), (9, 0)), chest=tr((0, -5), (e, -2), (e + .15, 5), (2.02, 5), (2.3, -1), (9, -1)),
            head=tr((0, -10), (e, -8), (e + .14, 2), (e + .4, -8), (2.05, -8), (2.4, -6), (9, -6)), turn=lambda t: 4 * math.sin(11 * t) * L['l3'](t) * (t < e) + tr((1.86, 0), (1.95, -9), (2.05, -9), (2.2, 0))(t),
            jaws=tr((0, -13), (9, -13)), waist=lambda t: tr((0, 2), (e, -4), (e + .14, -24), (2.04, -24), (2.3, -2), (9, -2))(t) - 4 * L['l3'](t),
            belly=lambda t: tr((0, 6), (e, 8), (e + .12, -6), (e + .3, 14), (2.05, 12), (2.3, 4), (9, 4))(t), wag=lambda t: 5 * math.sin(11 * t - 1) * L['l3'](t) * (t < e),
            tilt=tr((1.80, 0), (1.92, 11), (2.06, 11), (2.2, 0)), roll=tr((e, 0), (e + .16, -5), (e + .4, 2), (2, 0), (9, 0)), heavy=tr((0, 0), (2.2, 0), (2.4, 1), (9, 1)),
            step=tr((0, 1.4), (9, 1.4)))), )
        self.m1.up = {n: tr((e, 0), (e + .10, h), (e + .3, h * .8), (e + .45, h), (2.02, h * .9), (2.20, 0), (9, 0)) for n, h in (('l1', 3.0), ('r1', 3.5))}
        # the one who does not notice: low, broad, one long pull after another
        x, z, yaw = self.stands('r3', 'medium', 4.75, lean=0)
        d = self.way['r3']
        e = OFF2
        self.m3 = Hand('medium', (x, z, yaw), [(e, e + .30, 1, (2.0 * d[0], 2.0 * d[1], 0), .05, .1), (e + .32, 7.9, 9.5, (22 * d[0], 22 * d[1], 10), .1, .1)], words('medium', dict(
            up=lambda t: tr((0, -1.2), (e - .02, -1.7), (e + .1, -.3), (e + .3, -.8), (9, -.8))(t) - .3 * L['r3'](t), pitch=lambda t: tr((0, -3), (e, 4), (e + .1, 12), (e + .32, 1), (9, 0))(t) + 5 * L['r3'](t), slide=tr((0, 0), (9, 0)),
            chest=-3, head=tr((0, -14), (e, -12), (e + .12, 2), (e + .35, -8), (9, -8)), turn=lambda t: -5 * math.sin(8 * t + 1) * L['r3'](t) * (t < e), jaws=-13,
            waist=lambda t: tr((0, 3), (e, 0), (e + .1, -10), (e + .4, 2), (9, 2))(t) - 3 * L['r3'](t), belly=lambda t: tr((0, 9), (e, 10), (e + .12, 0), (e + .4, 7), (9, 7))(t) - 7 * L['r3'](t) * (t < e),
            wag=lambda t: 5 * math.sin(8 * t) * L['r3'](t) * (t < e), wide=tr((0, .12), (9, .12)), step=1.2, heavy=tr((0, 0), (e, 0), (e + .4, 1), (9, 1)))))
        # the small one with the long leg
        x, z, yaw = self.stands('l1', 'small', 2.75, way=unit(.87, -.5))
        e = SNIP
        v = OUT['small'] * da.PER_BLOCK
        n, st = 9, 2.925
        self.lane = x + 3.2
        away = 3.22
        self.sgo = away
        self.s = Hand('small', (x, z, yaw), [(e + .01, e + .22, 1, (1.45, -.8, 0), .04, .1), (2.86, 3.36, 3, (1.4, -.9, -yaw), .12, .12), (away + .10, away + .10 + (n * st) / v + .15, n, (0, -n * st, 0), .30, .01),
                                             (away + .25 + n * st / v, away + .25 + 2 * n * st / v, n, (0, -n * st, 0), .01, .01), (away + .25 + 2 * n * st / v, away + .25 + 3 * n * st / v, n, (0, -n * st, 0), .01, .01)], words('small', dict(
            up=lambda t: tr((0, -.7), (e, -.9), (e + .08, .9), (e + .2, .3), (2.8, .5), (3.3, 0), (9, -.4))(t) - .3 * L['l1'](t), pitch=lambda t: tr((0, -4), (e, 2), (e + .09, 20), (e + .22, 9), (e + .34, 11), (2.86, 10), (3.3, 4), (9, 3))(t) + 7 * L['l1'](t),
            slide=0, chest=tr((0, -2), (e, 0), (e + .1, 6), (3, 5), (9, 3)), head=tr((0, -8), (e, -6), (e + .1, 6), (e + .3, 4), (3.0, 6), (9, 5)),
            turn=lambda t: 6 * math.sin(17 * t) * L['l1'](t) * (t < e) + tr((2.62, 0), (2.70, 11), (2.78, 11), (2.9, 0))(t), jaws=-4,
            waist=lambda t: tr((0, 0), (e, -4), (e + .1, -16), (2.8, -8), (3.3, -3), (9, -3))(t) - 6 * L['l1'](t), belly=lambda t: tr((0, 4), (e, 6), (e + .12, 10), (3, 6), (9, 0))(t) - 7 * L['l1'](t) * (t < e),
            wag=lambda t: 6 * math.sin(17 * t - 1) * L['l1'](t) * (t < e), roll=lambda t: tr((3, 0), (3.4, 4), (9, 4))(t), heavy=tr((0, 0), (3, 0), (3.5, .7), (9, .7)), step=tr((0, 1.1), (9, 1.3)))))
        self.s.up = {n: tr((e, 0), (e + .08, h), (e + .2, 0), (9, 0)) for n, h in (('l1', 1.8), ('r1', 1.2))}

    # --- the two who cut ------------------------------------------------------------------------------------------------
    AIM = 20.0                                      # the first one stands this far round from the cricket's side, to its tail

    def shears(self):
        d = (math.cos(math.radians(self.AIM)), math.sin(math.radians(self.AIM)))
        h = self.hip['l3']
        self.a0 = (h[0] + 11.3 * d[0], h[2] + 11.3 * d[1])
        b, e, s = BITE, OFF1, SNIP
        self.a = Hand('soldier', (*self.a0, facing((-d[0], -d[1]))), [(2.56, 3.20, 1, (5.2 * d[0], 5.2 * d[1] + .8, 0), .12, .2), (6.15, 6.85, 1, (-4.6 * d[0], -4.6 * d[1], 0), .15, .2)], words('soldier', dict(
            up=tr((0, .3), (b - .16, 1.2), (b, -.4), (b + .16, -.9), (1.0, -.7), (1.16, .2), (e - .16, -.6), (e, -1.2), (e + .10, .8), (1.86, .5), (s - .12, .9), (s, .1), (s + .2, .3), (3.0, .6), (6.1, .6), (6.9, .0), (9, 0)),
            pitch=tr((0, -4), (b - .14, 3), (b, -6), (1.0, -5), (e - .1, -7), (e, -8), (e + .1, 5), (1.9, 0), (s - .1, 0), (s, -5), (s + .25, 0), (3.1, 5), (6.1, 4), (6.9, -4), (9, -4)), slide=tr((0, 0), (9, 0)),
            chest=tr((0, -3), (b, -5), (e, -6), (e + .12, 4), (s, -4), (3.0, 3), (6.1, 3), (6.9, -4), (9, -4)), head=tr((0, -12), (b - .14, -4), (b, -14), (e, -16), (e + .10, 3), (1.86, -8), (s - .1, -5), (s, -13), (s + .2, -3), (3.0, 4), (4.9, 4), (5.05, 9), (5.4, 4), (6.1, 2), (6.9, -10), (9, -10)),
            tilt=lambda t: tr((b + .06, 0), (b + .22, 10), (1.0, 9), (1.16, 0), (e - .13, -6), (e - .02, -17), (e + .1, 0), (9, 0))(t), roll=tr((b, 0), (b + .2, 3), (1.1, 0), (e - .02, -5), (e + .15, 0), (9, 0)),
            turn=tr((1.70, 0), (1.95, 9), (s, 10), (2.7, 6), (3.1, 0), (3.7, 0), (3.95, -7), (4.6, -6), (4.95, 5), (6.0, 3), (6.6, 0), (9, 0)), yaw=tr((1.72, 0), (2.05, 10), (s + .1, 10), (2.9, 0), (9, 0)),
            jaws=tr((0, 14), (.28, 16), (b - .07, 36), (b, -4), (b + .1, -7), (1.02, -7), (1.18, 12), (1.30, 12), (1.38, -8), (e - .04, -12), (e + .02, -24), (e + .2, -24), (1.95, 0), (s - .06, 24), (s, -22), (s + .16, -22), (3.2, 4), (6.2, 6), (6.75, 34), (6.95, 34), (7.05, -2), (9, -2)),
            waist=tr((0, 0), (b, 4), (e, 5), (e + .14, -7), (2.0, 0), (s, 3), (3.0, -3), (9, 0)), belly=tr((0, 4), (b, 9), (1.0, 5), (e, 11), (e + .15, -4), (2.0, 5), (s, 8), (3, 3), (9, 5)), step=1.6),
            air=lambda t, i, side: self.air(self.a, t, i, side, ((.40, 0), (.55, 1), (1.84, 1), (1.98, 0), (2.14, 0), (2.26, 1), (2.6, 1), (3.0, .75), (9, .75)))))
        self.a.pat = None
        # the second one comes from behind, over its back
        n = self.neck
        d = unit(.27, .96)
        end = (n[0] + 10.55 * d[0], n[2] + 10.55 * d[1])
        v = .25 * da.PER_BLOCK
        there = 2.98
        run, strides = 40.0, 6.5
        T = run / v + .18
        c, a2, e = CLAMP, AGAIN, OFF3
        self.b = Hand('soldier', (end[0] + 1.2, end[1] + run, 0), [(there - T, there, strides, (-1.2, -run, 0), .01, .36), (5.36, 5.95, 1, (1.6, 3.4, 0), .12, .2)], words('soldier', dict(
            up=tr((there - .7, -.4), (there - .1, 1.0), (c - .12, 2.6), (c, 1.3), (c + .2, .7), (3.9, .9), (4.2, 1.2), (a2 - .1, 1.9), (a2, .9), (e - .05, .3), (e + .1, 1.7), (5.4, 1.5), (9, .5)),
            pitch=tr((there - .7, 0), (there - .1, 3), (c - .12, 9), (c, -3), (4.2, -1), (a2 - .1, 4), (a2, -4), (e - .04, -6), (e + .1, 6), (5.6, 3), (9, 0)), slide=0,
            yaw=tr((there - .8, 0), (there + .05, 15.6), (9, 15.6)), chest=tr((there - .4, -1), (c - .1, 3), (c, -5), (e, -7), (e + .12, 5), (9, 0)), head=tr((there - .5, -3), (c - .12, -6), (c, -20), (e, -22), (e + .12, 2), (5.6, 0), (9, -4)),
            turn=lambda t: 5.5 * self.saw(t) + tr((5.1, 0), (5.3, -8), (5.6, -8), (5.9, 0))(t), tilt=lambda t: tr((c, 0), (c + .2, -4), (4.2, -3), (a2, 0), (e - .02, 12), (e + .12, 0), (9, 0))(t) + 6 * self.saw(t - .03),
            roll=lambda t: 1.4 * self.saw(t - .05), wag=lambda t: -3.5 * self.saw(t - .09),
            jaws=tr((there - .6, 6), (c - .28, 14), (c - .07, 40), (c, 6), (c + .1, 3), (4.2, 3), (a2 - .1, 24), (a2 - .03, 24), (a2 + .04, 0), (e - .05, -6), (e + .02, -22), (e + .25, -22), (5.6, 4), (9, 4)),
            waist=tr((there - .3, 0), (c - .1, -6), (c + .1, 3), (e, 5), (e + .15, -6), (9, 0)), belly=tr((there - .3, 0), (c - .1, 1), (c + .1, 9), (4.2, 5), (e, 11), (e + .15, -2), (5.6, 5), (9, 4)), step=1.6),
            air=lambda t, i, side: self.air(self.b, t, i, side, ((there - .1, 0), (c - .2, 1), (5.3, 1), (5.5, .6), (9, .6)))))
        self.b.stand = {'r1': (.4, -2.6), 'l1': (-.4, -1.0)}
        self.b.calm = tr((there - .5, 0), (there, 1), (5.4, 1), (5.9, 0), (9, 0))

    def air(self, who, t, i, side, keys):
        x, y, f = FOLD[who.a.name]
        w = math.sin(5.1 * t + 2.2 * i) + .5 * math.sin(8.3 * t + i)
        return tr(*keys)(t), (side * (x + .25 * w), y + .4 * math.sin(6.4 * t + 1.7 * i), f + .4 * w)

    # --- the one with the head --------------------------------------------------------------------------------------------
    HOLD = (0.0, 5.2, -13.0)                        # where she has the head by its face, as the model stands
    CARRY = dict(f=4.7, y=.42)                      # its middle ahead of hers, how high it hangs

    def catch(self):
        d = unit(-.36, -.93)
        x, z = self.neck[0] - .05 + d[0] * 6.9, self.neck[2] + d[1] * 6.9
        e = OFF3
        v = OUT['medium2'] * da.PER_BLOCK
        n, st = 7, 4.774
        yaw = facing((-d[0], -d[1]))
        self.m2 = Hand('medium', (x, z, yaw), [(e + .01, e + .27, 1, (1.9 * d[0], 1.9 * d[1], 0), .05, .12), (TURN, GO, 4, (-1.4, -1.6, 360 - yaw if yaw > 0 else -yaw), .12, .12), (GO + .02, GO + .02 + n * st / v + .15, n, (0, -n * st, 0), .3, .01)], words('medium', dict(
            up=tr((0, -.9), (3.4, -.9), (4.2, -1.1), (AGAIN, -1.0), (e - .02, -1.5), (e + .1, .5), (e + .3, .1), (5.3, .6), (OVER - .1, .4), (OVER, .2), (OVER + .16, 1.9), (OVER + .28, 1.5), (9, 1.4)),
            pitch=lambda t: tr((0, -5), (3.5, -3), (4.2, 2), (AGAIN, 0), (e - .02, 5), (e + .1, 14), (e + .3, 2), (5.3, 4), (OVER, 2), (OVER + .16, 14), (OVER + .28, 10), (9, 10))(t) + 6 * tugs(t, (.55, .5, .3), (1.8, .7, .3)),
            slide=0, chest=tr((0, -4), (e, -3), (e + .12, 3), (OVER, 0), (9, 2)), head=tr((0, -14), (e, -12), (e + .1, -4), (5.3, -14), (OVER, -30), (9, -30)), turn=lambda t: 5 * math.sin(9 * t) * tr((3.7, 0), (4.0, 1), (e - .05, 1), (e, 0), (9, 0))(t),
            jaws=tr((0, 4), (5.18, 4), (5.28, 34), (OVER - .08, 34), (OVER, 20), (9, 20)), waist=tr((0, 2), (4.2, -3), (e, -5), (e + .12, -12), (e + .35, 0), (OVER + .1, -10), (OVER + .3, -6), (9, -6)),
            belly=tr((0, 7), (4.2, 4), (e, 1), (e + .14, 9), (5.2, 4), (OVER, 8), (OVER + .18, -3), (9, 1)), wag=lambda t: 4 * math.sin(9 * t - 1) * tr((3.7, 0), (4.0, 1), (e - .05, 1), (e, 0), (9, 0))(t),
            heavy=tr((0, 0), (OVER, 0), (OVER + .2, 1), (9, 1)), wide=tr((0, 0), (5.2, 0), (OVER, .12), (9, .12)), step=1.3)))
        self.m2.up = {}

    # --- a moment -----------------------------------------------------------------------------------------------------------
    def free_jaw(self, who, t, t0):
        """Her jaws' place as she held it when the thing came off, moved along in her own frame: where she still wants to hold it."""
        if not hasattr(who, 'grab'):
            who.pose(t0, (who.goal(t0), 1))
            who.grab = who.jaw_mid(who.a.pose(**who.kept))
        return None

    def puller(self, who, k, t):
        """(her pose, where her jaws are). Before the cut her jaws are where the leg's end is; after it the leg's end is where her jaws are."""
        e = self.off[k]
        if t < e:
            goal = self.tip(k, t) if t > 0 else self.tip0[k]
            goal = (goal[0], goal[1] + .28 * who.a.size / .62, goal[2])
            return who.pose(t, (goal, 1.0)), goal
        if not hasattr(who, 'kept'):
            goal = self.tip(k, e - 1e-6)
            goal = (goal[0], goal[1] + .28 * who.a.size / .62, goal[2])
            who.pose(e, None)
            q = who.own(goal)
            who.kept = q
        x, y, f = who.kept
        g = who.out(who.path(t), (x, -f - who.spread))            # (Carrier.out adds the spread again)
        goal = (g[0], y * who.a.size, g[1])
        p = who.pose(t, (goal, 1 - smooth((t - e) / .22)))
        q = who.jaw_mid(p)
        return p, who.a.place(q)

    def pose_at(self, t):
        out = {}
        whole = self.cricket(t)
        gone = [self.PART[k] for k, e in self.off.items() if t >= e]
        # the pullers and what they have
        for who, k in ((self.m1, 'l3'), (self.m3, 'r3'), (self.s, 'l1')):
            pose, jaw = self.puller(who, k, t)
            out[who.label] = pose
            q, u = self.pieces[k], t - self.off[k]
            if u < 0:
                out[q.label] = self.hidden()
                q.at, q.lift, q.yaw = (self.c.at[0], self.c.at[1]), 0.0, 0.0
                continue
            now = who.path(t)
            w = 1 if who is not self.m3 else -1
            if k == 'l1':
                # up like a pole, then down across her as she runs, and it nods with every step
                go = 2 * math.pi * who.strides(t)
                run = smooth((t - self.sgo) / .4)
                pitch = tr((0, 10), (.10, 62), (.24, 47), (.36, 53), (.5, 50), (.95, 44), (1.25, 24), (9, 22))(u) + 5 * run * math.sin(2 * go) - 3 * jerk(t, SNIP + .30, 1)
                yaw = now[2] + tr((0, 0), (.5, 0), (.75, -26), (1.05, 34), (1.3, 24), (9, 24))(u) + 4 * run * math.sin(go)
                out[q.label] = self.leg(k, jaw, smooth(u / .13), yaw, pitch, 80, -18, 0, floor=False)
            else:
                hop = tr((0, 0), (.09, 14 if k == 'l3' else 5), (.24, 2), (.33, 5), (.42, 0), (9, 0))(u)
                yaw = now[2] + w * tr((0, 0), (.12, -7), (.4, 4), (.6, 0), (9, 0))(u) + (3 * math.sin(2 * math.pi * who.strides(t) - 1) * smooth((u - .5) / .3))
                out[q.label] = self.leg(k, jaw, smooth(u / .30), yaw, -4 + hop - (12 if k == 'l3' and u < .6 else 0), 0, -30, -10)
        out['soldier'] = self.a.pose(t, self.cutter(t))
        out['soldier2'] = self.b.pose(t, self.clamp(t))
        out['medium2'], out['cricket_head'] = self.head(t, whole)
        out['cricket'] = ck.without(gone, whole) if gone else whole
        self.c.at, self.c.yaw, self.c.lift = (0.0, 0.0), 0.0, 0.0
        return out

    def cutter(self, t):
        """Where the first soldier's jaws are: at the root of the hind leg; then at that of the small leg."""
        x, z, *_ = self.body(t)
        h, l = self.hip['l3'], self.hip['l1']
        k = tr((1.72, 0), (2.10, 1), (9, 1))(t)
        high = tr((0, 1.5), (.3, 1.7), (BITE - .12, 2.6), (BITE, 1.25), (1.04, 1.2), (1.2, 1.5), (OFF1 - .05, 1.1), (OFF1 + .10, 2.9), (2.0, 2.4), (SNIP - .1, 2.2), (SNIP, .95), (SNIP + .3, 2.0), (9, 2.0))(t)
        out = tr((0, 1.4), (BITE - .12, 1.5), (BITE, .35), (OFF1, .1), (OFF1 + .1, 1.1), (SNIP - .1, 1.2), (SNIP, .3), (9, .3))(t)
        q = [h[0] + (l[0] - h[0]) * k + x + out, high, h[2] + (l[2] - h[2]) * k + z + .35 * out * (1 - 2 * k)]
        return q, 1 - smooth((t - SNIP - .06) / .3)

    def clamp(self, t):
        x, z, *_ = self.body(t)
        n = self.neck
        high = tr((0, 4.2), (CLAMP - .1, 4.0), (CLAMP, 2.1), (4.2, 2.0), (AGAIN - .08, 3.0), (AGAIN, 1.7), (OFF3 - .03, 1.2), (OFF3 + .12, 3.6), (9, 3.6))(t)
        return [n[0] + x + .25 * self.saw(t), high, n[2] + z - .12 - .25 * self.stretch(t) * S], smooth((t - CLAMP + .30) / .24) * (1 - smooth((t - OFF3 - .02) / .3))

    def head(self, t, whole):
        """The one at the head, and the head."""
        who, q, e = self.m2, self.pieces['head'], OFF3
        face = lambda p, a, bone, off: a.world(bone, tuple(v - o for v, o in zip(self.HOLD, off)), p)  # noqa: E731
        if t < e:
            g = face(whole, self.c, 'head', (0, 0, 0))
            q.at, q.lift, q.yaw = (0.0, 0.0), 0.0, 0.0
            return who.pose(t, (g, 1.0)), self.hidden()
        now = who.path(t)
        if not hasattr(self, 'head0'):
            self.head0 = self.state('head')
            p0 = who.path(e)
            self.rel = who.back(p0, self.head0['at'])               # its middle in her frame, her units
            self.rel = (self.rel[0], self.rel[1])
        # as it came off, along with her step back, down on the ground; then under her chin
        x, f = self.rel
        k = smooth((t - OVER) / .22)
        C = self.CARRY
        lift = tr((e, self.head0['lift']), (e + .09, .75), (e + .22, .0), (e + .29, .12), (e + .36, 0), (OVER, 0), (OVER + .15, C['y'] + .25), (OVER + .27, C['y']), (9, C['y']))(t)
        go = who.going(t) * smooth((t - OVER) / .3)
        s = 2 * math.pi * who.strides(t)
        size = who.a.size
        sx, sf = x * size * (1 - k) + .10 * go * math.sin(s - 1), f * size + (C['f'] - f * size) * k
        a = who.out(now, (sx / size, sf / size - who.spread))
        yaw0 = self.head0['yaw'] - who.path(e)[2]
        yaw = now[2] + yaw0 + 8 * jerk(t, e, 1) + ((-180 - yaw0 + 180) % 360 - 180) * smooth((t - e - .1) / .5) + 2 * go * math.sin(s)
        pitch = tr((e, self.head0['pitch']), (e + .1, -10), (e + .24, 6), (e + .36, 0), (OVER, 0), (OVER + .16, 12), (OVER + .3, 6), (9, 6))(t)
        st = dict(at=a, lift=lift + .05 * go * math.sin(2 * s), yaw=yaw, pitch=pitch, roll=2.5 * go * math.sin(s))
        st = ck.mix(self.head0, st, smooth((t - e) / .08))
        p = ck.put(q, dict(st, bones=self.trail(t)))
        off = ck.SHIFT['cricket_head']
        g0 = q.world('head', tuple(v - o for v, o in zip(self.HOLD, off)), p)
        g1 = q.world('head', tuple(v - o for v, o in zip((0, 8.0, -11.2), off)), p)
        m = smooth((t - 5.22) / (OVER - 5.24))
        up = 1.1 * bump(t, 5.2, OVER)
        g = tuple(a + (b - a) * m + (up if i == 1 else 0) for i, (a, b) in enumerate(zip(g0, g1)))
        at = (q.at, q.lift, q.yaw)
        pose = who.pose(t, (g, 1.0))
        q.at, q.lift, q.yaw = at
        return pose, p

    def trail(self, t):
        """Its long feelers drag behind."""
        out = {b: v for b, v in (self.head0['bones'] or {}).items()}
        return out

    def cast(self):
        for who, label in ((self.a, 'soldier'), (self.b, 'soldier2'), (self.m1, 'medium'), (self.m2, 'medium2'), (self.m3, 'medium3'), (self.s, 'small')):
            who.a.label = who.label = label
        return [self.c, *(w.a for w in (self.a, self.b, self.m1, self.m2, self.m3, self.s)), *self.pieces.values()]


def scene():
    s = Scene()
    scene.now = s
    return s.cast(), s.pose_at, SECONDS


def eye(t):
    """The film's own two: from beside and before them, low; and from the other side, high."""
    x, z = tr((0, 2), (3, 2), (5, 0), (9, -.5))(t), tr((0, -.5), (3, 0), (5, -3.5), (9, -7))(t)
    r = tr((0, 25), (2.6, 26), (4.2, 25), (5.4, 22), (9, 26))(t)
    return [{'from': [x + 1.25 * r, .85 * r, z - 1.45 * r], 'to': [x, 1, z], 'fov': 30}, {'from': [x - .25 * r, 2.1 * r, z + .55 * r], 'to': [x, 0, z], 'fov': 30}]
