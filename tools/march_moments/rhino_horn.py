"""The soldier and the horn. The rhinoceros beetle has sat down and is a shiny box with a handle on it. The soldier takes the handle and pulls, twice;
the box does not move; her jaws slide off the end, and she lands on her own rear.

She is thought in her own terms: L to her left (towards the camera), F ahead of her, 0 at the horn. She stands square to the camera all the time.
While she holds (T_BITE to OFF) her jaws are pinned to the horn, and the body hangs from them; each foot stands where it was put (STEPS); from OFF on
the body has a way of its own, and the feet that have lost the ground go along with it."""
import math

import _rhino as rk
import _rhino_ants as ra
import driver_ants as da
from driver_ants_walk import smooth

REASON = 'what does not give way and has something to hold is held and pulled: the horn is all her jaws can find on it'
TRUE = ('Soldiers of driver ants have long shearing jaws, and what the workers cannot hold is left to them. Broad smooth beetles cannot be held: the jaws slide off (Rettenmeyer 1961, seen on American army ants, '
        'borrowed for Dorylus). True of beetles: a scarab that is touched draws in its legs and sits. Invented: that she takes the horn, the two heaves, the tipping over, that she looks at it afterwards.')
PLACE = 'stream'
IN = {'soldier': 0}
OUT = {}
SECONDS = 8.9
BITE = 1.20                                         # her jaws are shut on the horn
HEAVE, REST, AGAIN = 1.62, 2.78, 3.42               # she pulls; she stops and breathes; everything she has
SLIDE, OFF = 4.83, 4.95                             # the jaws run up the horn; they are off its end
SIT, THUMP = 5.24, 6.38                             # she sits on her own rear; her front feet are down again
SHUT = 7.30                                         # the jaws close, slowly
marks = {'bite': BITE, 'heave': HEAVE, 'rest': REST, 'again': AGAIN, 'off': OFF, 'sits': SIT, 'thump': THUMP, 'shut': SHUT}
track, ease, pulse, mix, angles = ra.track, ra.ease, ra.pulse, ra.mix, ra.angles

HOLD, END = (-.25, 7.1), (0.0, 11.3)                # on the horn's shaft (ahead of its middle there, how high), and just over its tip


# --- the box -----------------------------------------------------------------------------------------------------------
class Box:
    """It sits. All she gets out of it is a degree and a half of its head, and that goes back with a knock when she is gone."""

    def __init__(self):
        b = self.b = rk.Rhino()
        b.at, b.yaw = (0, 0), rk.YAW
        self.zero = b.pose(tuck=1)

    def tip(self, t):
        k = 1.7 * track(t, [(3.95, 0.0), (4.35, 1.0), (OFF, 1.0)])
        if t > OFF:
            u = t - OFF
            k = 1.7 * (1 - min(1, u / .06) ** 2) if u < .06 else .28 * math.sin(math.pi * min(1, (u - .06) / .08))
        return k

    def pose(self, t):
        return self.b.pose(tuck=1, head=(self.tip(t), 0, 0))


# the horn's place on the stage, and her frame
HX, HZ = rk.LOC(0, 11.75)
put = lambda L, F, y: (HX + L, y, HZ - F)  # noqa: E731


# --- the soldier -------------------------------------------------------------------------------------------------------
A, B = ('l1', 'r2', 'l3'), ('r1', 'l2', 'r3')       # the two tripods
START, NEAR = -16.6, -10.9                          # where she stands at first; where she takes hold


class Soldier(ra.Loose):
    def __init__(self, box):
        super().__init__('soldier', 'soldier')
        self.box, self.bite = box, .30
        self.home = {k: (self.tip[k][0] * 1.04, -self.tip[k][2]) for k in da.LEGS}
        self.steps = {k: self._steps(k) for k in da.LEGS}
        self.free = self._mid_at(OFF)

    # --- where her feet are put: (from, to, (L, F), how high) -----------------------------------------------------------
    def _steps(self, k):
        h = self.home[k]
        w = 1 if k[0] == 'l' else -1
        at = lambda S, l=0.0, f=0.0: (h[0] + w * l, h[1] + S + f)  # noqa: E731
        late = 0.0 if k in A else .13
        out = [(-1, -.9, at(START), 0), (.44 + late, .72 + late, at(NEAR), 1.5)]
        # she digs in: one after another a little further forward and wider
        d = {'r1': 0, 'l3': .05, 'l2': .10, 'l1': .15, 'r3': .20, 'r2': .25}[k]
        out.append((1.18 + d, 1.34 + d, at(-8.1, .4, -.4 if k[1] == '1' else 0), 1.0))
        # the breath: two feet find a better place; then the four that will carry it step up under her
        e = {'r2': 2.98, 'l3': 3.10, 'l2': 3.22, 'r3': 3.32}.get(k)
        if e:
            out.append((e, e + .15, at(-7.1, .8), .9))
        # after the fall she stands where she has come down
        if k[1] == '3':                             # these two have dragged along the ground all the way
            out += [(OFF - .01, 5.27, at(-15.9, .8, 3.6), 0), (6.52, 6.72, at(-17.3), .8) if w > 0 else (6.70, 6.90, at(-17.3), .8)]
        else:
            out.append((5.0, 5.1, at(-17.3, .5 if k[1] == '1' else 0), 0))
        return out

    def ground(self, k, t):
        p, y = self.steps[k][0][2], 0.0
        for a, b, q, high in self.steps[k][1:]:
            if t >= b:
                p = q
            elif t > a:
                u = (t - a) / (b - a)
                v = smooth(u) if high else 1 - (1 - u) ** 2.2       # a skid is fastest at first
                return tuple(m + (n - m) * v for m, n in zip(p, q)), high * math.sin(math.pi * u) ** 1.2
        return p, y

    # --- the body's words -----------------------------------------------------------------------------------------------
    def words(self, t):
        T = lambda *k: track(t, k)  # noqa: E731
        w = 2 * math.pi
        one = ease(t, HEAVE, HEAVE + .16) * (1 - ease(t, REST - .14, REST + .06))
        two = ease(t, AGAIN, AGAIN + .14) * (1 - ease(t, OFF, OFF + .06))
        shake = one * (.5 + .5 * ease(t, HEAVE + .1, HEAVE + .7)) + two * (.8 + .7 * ease(t, AGAIN + .3, 4.6))
        q1, q2 = math.sin(w * 11.3 * t) + .5 * math.sin(w * 17.1 * t + 1), math.sin(w * 9.1 * t + 2) + .4 * math.sin(w * 14.7 * t)
        breath = math.sin(w * (t - REST) / .62) * ease(t, REST, REST + .12) * (1 - ease(t, 3.2, 3.36)) + .35 * math.sin(w * t / 2.4) * (1 - ease(t, BITE - .1, BITE) * (1 - ease(t, 6.9, 7.4)))
        fall = max(0.0, min(1.0, (t - 6.04) / (THUMP + .04 - 6.04))) ** 2.2     # she comes down as things fall: slowly at first
        down = lambda a, b: a + (b - a) * fall  # noqa: E731
        #            standing     looks up at it          steps in         wide, a hair back    bites            anticipation: she gives  heave                    gives way; the breath             gathers                   all of it
        pitch = T((0, 3), (.35, 8), (.8, 8), (1.0, 11), (1.12, 11), (BITE, 9), (1.45, 6), (HEAVE, 2), (HEAVE + .16, 21), (HEAVE + .32, 17), (2.5, 20), (REST - .1, 20), (REST + .1, 6), (3.2, 6), (AGAIN, 0), (AGAIN + .13, 27), (AGAIN + .3, 23), (4.5, 28), (SLIDE, 28),
                  (OFF, 29), (SIT - .06, 64), (SIT + .06, 70), (5.44, 60), (5.82, 81), (6.02, 82))
        pitch = down(pitch, T((THUMP + .05, -3), (6.62, 5), (6.85, 2), (7.3, 3)))
        chest = T((0, 2), (.35, 8), (.8, 9), (1.12, 12), (BITE, 10), (HEAVE, 10), (HEAVE + .16, 3), (REST - .1, 2), (REST + .1, 11), (AGAIN, 10), (AGAIN + .13, 6), (4.6, 5), (OFF, 18), (SIT, 12), (5.46, 2), (5.8, 8), (6.0, 8))
        chest = down(chest, T((THUMP + .06, -3), (6.62, 3), (6.9, 1)))
        head = T((0, 1), (.35, 7), (.8, 5), (1.0, 6), (1.12, 8), (BITE, 3), (HEAVE, 7), (HEAVE + .16, -2), (REST - .1, -3), (REST + .1, 5), (AGAIN, 8), (AGAIN + .13, 0), (4.6, -2), (SLIDE, -1), (OFF, 3), (OFF + .09, 14), (SIT, -14), (5.46, -30), (5.80, -14), (6.0, -16))
        head = down(head, T((THUMP + .06, -1), (6.62, 2), (6.8, 0), (7.1, 7)))
        waist = T((0, -3), (.8, -8), (HEAVE, -4), (HEAVE + .16, -3), (REST - .1, -4), (REST + .1, -5), (AGAIN, 0), (AGAIN + .13, -8), (4.6, -10), (OFF, -20), (SIT, -34), (6.0, -36))
        waist = down(waist, T((THUMP + .04, -8), (THUMP + .12, 6), (6.65, -3), (6.9, -2)))
        belly = T((0, 3), (.8, 5), (HEAVE, 2), (HEAVE + .18, 3), (REST - .1, 4), (REST + .15, 2), (AGAIN, -4), (AGAIN + .15, 2), (4.6, 3), (OFF, 4), (SIT, -26), (5.4, -20), (5.8, -30), (6.0, -30))
        belly = down(belly, T((THUMP + .04, -8), (THUMP + .14, 11), (6.7, 2), (7.0, 4)))
        jaws = T((0, 4), (.40, 30), (.8, 36), (1.0, 40), (BITE - .07, 42), (BITE, -19), (SLIDE, -19), (OFF - .02, -21), (OFF + .03, -30), (OFF + .14, -26), (SIT + .02, 24), (5.7, 24), (THUMP - .04, 26), (THUMP + .05, 14), (6.62, 34), (SHUT, 33), (SHUT + .6, -21))
        aside = T((8.12, 0.0), (8.40, 1.0))
        teeter = ease(t, SIT, SIT + .15) * (1 - ease(t, 6.05, 6.3))
        return dict(pitch=pitch + 1.1 * shake * q1 + .8 * breath, roll=.9 * shake * q2 + 5 * teeter * math.sin(w * (t - SIT) / .9), chest=(chest + 1.6 * breath, 0, 0),
                    head=(head - .9 * shake * q1, 1.1 * shake * q2 + 24 * aside + 7 * teeter * math.sin(w * (t - SIT) / .9 + 1), 8 * aside),
                    waist=(waist - .8 * breath, 1.5 * shake * q2, 0), belly=(belly + 3 * breath + 1.3 * shake * q1, 2.2 * shake * q2, 0), jaws=jaws)

    def feelers(self, t):
        T = lambda *k: track(t, k)  # noqa: E731
        w = 2 * math.pi
        look = 7 * math.sin(w * .8 * t) * (1 - ease(t, .9, 1.1)) + 4 * math.sin(w * .55 * t) * ease(t, 6.9, 7.2) * (1 - ease(t, 8.2, 8.5))
        ask = ease(t, REST + .12, REST + .3) * (1 - ease(t, 3.22, 3.4)) * math.sin(w * 2.4 * t)
        n = 5 * math.sin(w * 12 * t) * (ease(t, HEAVE, HEAVE + .2) * (1 - ease(t, REST - .1, REST)) + ease(t, AGAIN, AGAIN + .2) * (1 - ease(t, OFF, OFF + .1)))
        keys = lambda m: [(0, (22, 26, 8, 18)), (.4, (34, 28, 20, 18)), (BITE - .1, (30, 38, 16, 22)), (BITE + .06, (14, 56, 4, 30)), (HEAVE, (18, 52, 8, 26)), (HEAVE + .15, (2, 74, -8, 34)), (REST - .1, (2, 74, -8, 34)),  # noqa: E731
                          (REST + .22, (52, 34, 34, 10)), (3.25, (52, 34, 34, 10)), (AGAIN, (22, 52, 8, 26)), (AGAIN + .14, (-4, 80, -10, 38)), (OFF, (-4, 80, -10, 38)), (OFF + .12, (-34, 40, -44, 10)), (SIT, (-20, 44, -30, 10)), (SIT + .16, (46, 40, 40, 14)),
                          (5.8, (36, 44, 22, 20)), (6.1, (40, 44, 26, 18)), (THUMP, (56, 34, 50, 8)), (THUMP + .16, (-14, 36, -30, 8))]
        r = track(t, keys(1) + [(6.60, (44, 30, 32, 12)), (6.76, (24, 30, 8, 18)), (6.92, (32, 30, 18, 16))])
        # the left one hangs in her face after the thump; at the end it is put back
        l = track(t, keys(0) + [(6.60, (4, 24, -40, 0)), (6.76, (-16, 22, -62, -8)), (6.90, (-10, 22, -56, -8)), (8.24, (-10, 22, -56, -8)), (8.36, (40, 30, 26, 14)), (8.48, (32, 30, 16, 17))])
        return ((l[0] + look + 9 * ask + n, l[1] + .5 * n, l[2] + 6 * ask + n, l[3]), (r[0] - look - 9 * ask - n, r[1] + .5 * n, r[2] - 6 * ask - n, r[3]))

    # --- where her body is ----------------------------------------------------------------------------------------------
    def goal(self, t):
        """The place on the horn her jaws hold."""
        b, p = self.box.b, self.box.pose(t)
        creep = .5 * ease(t, 4.42, 4.50) + .6 * ease(t, 4.66, 4.72)     # it begins to give under them: twice a little
        k = max(0.0, min(1.0, (t - SLIDE) / (OFF - SLIDE))) ** 1.7
        y = HOLD[1] + creep
        y += (END[1] - y) * k
        a = track(y, [(6.0, -.35), (7.1, -.10), (8.2, .05), (9.4, -.05), (10.5, -.35), (11.4, -.5)])     # the horn's middle, ahead of LOC(0, 11.75)
        x, z = rk.LOC(0, 11.75 + a)
        z += .9 * k                                 # at the end only the tips of her jaws have it
        q = (x, y, z)
        # carried along by the head
        n = [q[i] for i in range(3)]
        inv = self._in('horn', n)
        return b.world('horn', inv, p)

    def _in(self, bone, q):
        """A place on the stage in a bone of the box as it sits."""
        b, z = self.box.b, self.box.zero
        o = b.world(bone, (0, 0, 0), z)
        ax = [da.sub(b.world(bone, e, z), o) for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]
        d = da.sub(q, o)
        return tuple(sum(u * v for u, v in zip(d, a)) for a in ax)

    def _mid_at(self, t):
        """Where her chest is while she hangs from her jaws."""
        p = da.Ant.pose(self, **self.words(t))
        self.at, self.yaw, self.lift = (0.0, 0.0), 0.0, 0.0
        return da.sub([a + b for a, b in zip(self.world('thorax', (0, 3, 0), p), self.goal(t))], self.jaw(p))

    def low(self, p):
        """How low her back end is, from the middle of her chest."""
        m = self.world('thorax', (0, 3, 0), p)[1]
        return min(self.world(b, c, p)[1] for b, c in self.rear) - m

    @property
    def rear(self):
        if not hasattr(self, '_rear'):
            self._rear = [(b['name'], c) for b in self.data()['bones'] if b['name'].startswith('gaster') for c in [tuple(v) for q in b['cubes'][::3] for v in q['c']]]
            inv = {}
            for n in ('gaster_front', 'gaster_back'):
                inv[n] = [c for m, c in self._rear if m == n]
            self._rear = [(n, c) for n, cs in inv.items() for c in cs if c[1] < 2.7 or c[2] > 8]
        return self._rear

    def middle(self, t, p):
        """Her chest's middle on the stage."""
        if t < BITE:
            F = track(t, [(.32, START), (.92, NEAR), (1.12, NEAR - .5)])
            y = 3.55 + .55 * ease(t, .1, .9) + .1 * math.sin(2 * math.pi * (t - .4) / .27) * pulse(t, .42, .1, .5)
            free = put(0, F, y)
            k = ease(t, BITE - .30, BITE)
            return mix(free, self._pin(t, p), k) if k else free
        if t < OFF:
            return self._pin(t, p)
        x, y, z = self.free
        F0 = HZ - z
        u = min(1, (t - OFF) / .34)
        F = F0 + (-17.6 - F0) * (1 - (1 - u) ** 2)
        F += track(t, [(SIT, 0), (5.46, .25), (5.85, -.35), (6.0, -.35), (THUMP, .1), (THUMP + .05, .3), (6.7, .1)])
        y1 = y + 1.6 * (1 - (1 - (t - OFF) / .11) ** 2) if t < OFF + .11 else track(t, [(OFF + .11, y + 1.6), (SIT, 3.6), (6.0, 3.6), (THUMP, 3.0), (THUMP + .05, 2.15), (6.62, 3.7), (6.85, 3.45), (7.3, 3.55)])
        need = -self.low(p) + .03
        return put(0, F, max(y1, need) if t < 6.6 else y1)

    def _pin(self, t, p):
        g = self.goal(t)
        return tuple(a + b - c for a, b, c in zip(self.world('thorax', (0, 3, 0), p), g, self.jaw(p)))

    # --- the legs that are in the air -----------------------------------------------------------------------------------
    def air(self, k, t):
        """(left, up, ahead of the chest's middle, in her tilted frame), and how much of it."""
        s = 1 if k[0] == 'l' else -1
        w = 2 * math.pi
        if k[1] == '1':
            hop = .8 * ease(t, AGAIN + .06, AGAIN + .22) * (1 - ease(t, OFF, OFF + .1))     # the front feet scrabble: they hardly touch
            if t < OFF:
                return None, hop
            slow = w * (t - SIT) / .62 + (0 if s > 0 else math.pi)
            up = ease(t, OFF, OFF + .12) * (1 - ease(t, 6.20, THUMP - .01))
            return (s * (4.6 + .5 * math.cos(slow)), -2.4 + 1.5 * math.sin(slow), 4.6 + 1.5 * math.cos(slow)), up
        if k[1] == '2':
            slow = w * (t - SIT) / .8 + (1 if s > 0 else 2.6)
            up = ease(t, OFF, OFF + .10) * (1 - ease(t, 6.12, THUMP - .03))
            return (s * (6.3 + .3 * math.sin(slow)), -1.9 + .8 * math.sin(slow), .2 + .5 * math.cos(slow)), up
        return None, 0.0

    def foot(self, k, t, mid, turn):
        (L, F), y = self.ground(k, t)
        q, up = put(L, F, self.ANKLE + y), (0, 1, 0)
        loc, a = self.air(k, t)
        if loc is None:
            if a:                                   # quick little steps that find no hold
                u = (t * 3.4 + (.5 if k[0] == 'r' else 0)) % 1
                q = put(L, F - a * (.8 + 2.0 * math.cos(2 * math.pi * u)), self.ANKLE + a * (1.7 + 1.5 * math.sin(2 * math.pi * u)))
            return q, up
        if a:
            r = da.app(turn, (loc[0], loc[1], -loc[2]))
            q = mix(q, tuple(m + v for m, v in zip(mid, r)), a)
            up = tuple(da.mk.unit(mix(up, da.app(turn, (0, 1, 0)), a)))
        return (q[0], max(q[1], self.ANKLE), q[2]), up

    # --- one moment ----------------------------------------------------------------------------------------------------
    def pose_t(self, t):
        words = self.words(t)
        self.yaw, self.at, self.lift = 0.0, (0.0, 0.0), 0.0
        p = da.Ant.pose(self, **words)
        mid = self.middle(t, p)
        if BITE < t < OFF + .3:                     # pulling, she comes down on her own rear: it lies on the ground, not in it
            for _ in range(3):
                deep = .04 - (mid[1] + self.low(p))
                if deep < .01:
                    break
                w = words['waist']
                words['waist'] = (w[0] - math.degrees(deep / 6.0), *w[1:])
                p = da.Ant.pose(self, **words)
                mid = self.middle(t, p)
        o = self.world('thorax', (0, 3, 0), p)
        self.at, self.lift = (mid[0] - o[0], mid[2] - o[2]), mid[1] - o[1]
        turn = da.rot((-words['pitch'], 0, words['roll']))
        feet = {k: self.foot(k, t, mid, turn) for k in da.LEGS}
        high = da.mk.unit([.5 * v + (.5 if i == 1 else 0) for i, v in enumerate(da.app(turn, (0, 1, 0)))])
        self.legs(p, feet, high, dict.fromkeys(da.LEGS, 0.0))
        angles(p, self.feelers(t), 1.0)
        return p


def scene():
    box = Box()
    s = Soldier(box)
    scene.cast = box, s
    return [box.b, s], lambda t: {'rhino': box.pose(t), 'soldier': s.pose_t(t)}, SECONDS


def eye(t):
    """Low, from the sunny side: the horn in the middle, she to the right of it; it goes along a little when she flies."""
    k = ease(t, OFF - .05, OFF + .55)
    z, d = 10.5 + 3.5 * k, 44 + 8 * k
    return [{'from': [HX + d, 15 + 2 * k, z - 5], 'to': [HX, 4.6, z], 'fov': 34}, {'from': [HX + 24, 11, HZ - 12], 'to': [HX, 5.5, HZ + 3], 'fov': 34}]
