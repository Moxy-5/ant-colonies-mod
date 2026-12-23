"""Driver ants, animation 6 of 10: Feeding Button (2026-12-22; docs/plans/driver-ants-ten/feeding.md).
Button, the grub with the orange head, begs; a small nurse finds her by touch and holds out a crumb; she eats, a swallow runs down
her folds; then she closes on the nurse's feeler. The nurse pulls once, stops pulling, waits, and it slides free by itself.

    python tools/driver_ants_feeding.py OUT [check|keys|black|sheet|film|slow ...]

    actors, pose_at, seconds = scene()          pose_at(t) -> {label: pose}; also puts the nurse in her place

A moment is worked out in this order: Button (she is the one who wants something), then the nurse's body, which leans so that what is
between them stays between them, then the crumb, then the feelers, solved to where their tips have to be.
"""
import base64
import io
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image  # noqa: E402

import anim_lab as lab  # noqa: E402
import driver_ants as da  # noqa: E402
import driver_ants_walk as wk  # noqa: E402

BEGIN, END = -.6, 11.4                             # the scene's own clock: nought is when the nurse is on her way
SECONDS = END - BEGIN
ONE = (1, 1, 1)
smooth = wk.smooth


def track(t, *keys):
    """A value over time through (time, value) keys, flowing: it only stops where the value turns round or stays."""
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    i = next(i for i in range(len(keys) - 1) if t < keys[i + 1][0])
    d = [(b[1] - a[1]) / (b[0] - a[0]) for a, b in zip(keys, keys[1:])]

    def m(j):
        if j in (0, len(keys) - 1) or d[j - 1] * d[j] <= 0:
            return 0.0
        return 2 * d[j - 1] * d[j] / (d[j - 1] + d[j])
    (t0, a), (t1, b) = keys[i], keys[i + 1]
    h, u = t1 - t0, (t - t0) / (t1 - t0)
    return (a * (1 + 2 * u) * (1 - u) ** 2 + m(i) * h * u * (1 - u) ** 2 + b * u * u * (3 - 2 * u) + m(i + 1) * h * u * u * (u - 1))


def turn3(yaw, pitch, roll):
    """yaw + to her left, pitch + nose up, roll + her belly towards her left; as a matrix (rows)."""
    a, b, c = (math.radians(v) for v in (-yaw, pitch, roll))
    y = [[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]]
    x = [[1, 0, 0], [0, math.cos(b), -math.sin(b)], [0, math.sin(b), math.cos(b)]]
    z = [[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]]
    return da.mul(da.mul(y, x), z)


# --- Button ------------------------------------------------------------------------------------------------------------
class Button(da.Grub):
    """Lying on her side: the back folds rest on the ground, each by its own thickness, and the front ones bend up from there."""
    CHAIN = ('fold_3', 'fold_2', 'fold_1', 'fold_0', 'head')
    SHARE = (0.0, .22, .52, .84, 1.0)               # how much of a bend each has done
    MOUTH = (0.0, 1.62, -3.62)                      # between her two jaws

    def __init__(self, **kw):
        super().__init__('grub', **{'size': .56, 'label': 'button', **kw})
        self.corners = {b['name']: [c for q in b['cubes'] for c in q['c']] for b in self.data()['bones']}

    def low(self, bone, m, k=1.0):
        """How high its middle has to be for this fold to rest on the ground."""
        return max(-k * sum(m[1][i] * (c[i] - self.pivot[bone][i]) for i in range(3)) for c in self.corners[bone])

    def lie(self, bend=20.0, lift=0.0, side=74.0, face=74.0, tail=20.0, head=(0, 0, 0), swell=None, creep=0.0):
        """bend: the front half curled belly-in; lift: raised; side, face: how far the back end and the head are rolled over;
        tail: the last fold tucked in; head: (up, belly-in, roll) more; swell: how thick each fold is, 1 as it is made."""
        swell = swell or {}
        out = {'body': ((0, 0, 0), (0, 0, 0), ONE)}

        def put(bone, m, place):
            k = swell.get(bone, 1.0)
            out[bone] = (da.euler(m), tuple(da.sub(place, self.pivot[bone])), (k, k, 1 + (k - 1) * .3))
        m0 = turn3(0, 0, side)
        spot = [0.0, self.low('fold_3', m0, swell.get('fold_3', 1.0)), 2.0 - creep]
        put('fold_3', m0, spot)
        mt = turn3(-tail, 0, side)
        ahead = [a + b for a, b in zip(da.app(m0, (0, 0, .5)), da.app(mt, (0, 0, .5)))]
        put('fold_4', mt, [spot[0] + ahead[0], self.low('fold_4', mt, swell.get('fold_4', 1.0)), spot[2] + ahead[2]])
        last, lm, up = spot, m0, 0.0
        for (a, b), s in zip(zip(self.CHAIN, self.CHAIN[1:]), self.SHARE[1:]):
            more = head if b == 'head' else (0, 0, 0)
            m = turn3(bend * s + more[1], lift * s ** 1.15 + more[0], side + (face - side) * s ** 1.3 + more[2])
            long = abs(self.pivot[a][2] - self.pivot[b][2]) / 2
            step = [p + q for p, q in zip(da.app(lm, (0, 0, -long)), da.app(m, (0, 0, -long)))]
            up += step[1]
            floor = self.low(b, m, swell.get(b, 1.0))
            free = spot[1] + up
            y = floor + .5 * (free - floor + math.sqrt((free - floor) ** 2 + .04)) if up > .02 else floor     # a soft landing
            last = [last[0] + step[0], y, last[2] + step[2]]
            put(b, m, last)
            lm = m
        return out

    def mouth(self, pose, deep=0.0):
        return self.world('head', (self.MOUTH[0], self.MOUTH[1], self.MOUTH[2] + deep), pose)


# --- the crumb: a soft piece of caterpillar, rolled up, as army ants give it -------------------------------------------
class Crumb(da.Body):
    SIZE = (.56, .50, .74)                          # across, high, long; stage units

    def __init__(self):
        self.name = self.label = 'crumb'
        self.size, self.at, self.yaw, self.lift, self.hidden = 1.0, (0.0, 0.0), 0.0, 0.0, set()
        w, h, d = self.SIZE

        def cube(o, s, u):
            return {'origin': o, 'size': s, 'inflate': 0, 'uv': {f: {'uv': [u, 0], 'uv_size': [4, 4]} for f in ('west', 'east', 'north', 'south', 'up', 'down')}}
        self.bones = [{'name': 'body', 'pivot': [0, 0, 0], 'cubes': [cube([-w / 2, -h / 2, -d / 2], [w, h, d], 0),
                                                                    cube([-w / 2 - .03, -h / 2 - .03, -d * .16], [w + .06, h + .06, d * .32], 4)]}]
        im = Image.new('RGBA', (8, 4))
        shades = [(150, 178, 84), (166, 192, 98), (136, 163, 74), (180, 203, 116)]
        for x in range(8):
            for y in range(4):
                c = shades[(x * 7 + y * 5 + x * y) % 4]
                im.putpixel((x, y), (*[max(0, v - (22 if x > 3 else 0)) for v in c], 255))
        buf = io.BytesIO()
        im.save(buf, 'PNG')
        self.png, self.tw, self.th = buf.getvalue(), 8, 4
        self.model = lab.Model('driver_ant_crumb', bones=self.bones)
        self.pivot = {'body': [0, 0, 0]}

    @staticmethod
    def put(m, place, k=1.0):
        return {'body': (da.euler(m), tuple(place), (k, k, k))}


# --- the nurse: the shared walk, and what she does when she stands -----------------------------------------------------
class Nurse(da.Ant):
    """A small worker that remembers the words of her last pose, so that standing starts from where the walk left her."""
    kw = None

    def pose(self, **kw):
        self.kw = kw
        return super().pose(**kw)


GRIP = (0.0, 1.98, -7.62)                           # where the crumb sits in her jaws: her head's own place, model units


def basis(actor, bone, pose):
    """A bone's axes on the stage (columns)."""
    o = actor.world(bone, (0, 0, 0), pose)
    return da.tr([[v / actor.size for v in da.sub(actor.world(bone, e, pose), o)] for e in ((1, 0, 0), (0, 1, 0), (0, 0, 1))])


class Scene:
    # when: she wakes, the nurse stands, finds her, the crumb is between them, the nurse lets it go, it is gone, the feeler is taken,
    # the pull, she stops pulling, it slides free
    STAND, FOUND, GIVE, HAND, GONE, TAKEN, PULL, SOFT, FREE = 2.2, 2.45, 3.35, 4.35, 5.25, 6.75, 7.15, 7.85, 9.75

    def __init__(self):
        self.button, self.nurse, self.crumb = Button(at=(0, 0), yaw=-12), Nurse('small', label='nurse'), Crumb()
        head = lambda t: 180 + 16 * smooth((t - .5) / 1.3) - 10  # noqa: E731
        speed = wk.Walk.speed(self.nurse)
        end = wk.heading_path(head, speed, pace=self.pace)(6)
        want = (.2, -5.95)
        self.walk = wk.Walk(self.nurse, wk.heading_path(head, speed, (want[0] - end[0], want[1] - end[1]), pace=self.pace), self.pace)
        self.outer = {b['name']: [c['c'] for c in b['cubes']] for b in self.nurse.data()['bones'] if b['name'].startswith('antenna')}
        self.held = None
        self.actors = [self.button, self.nurse, self.crumb]
        self.hand = None

    def pace(self, t):
        return 1 - smooth((t - 1.55) / .5)

    # --- Button: what she does, whoever is there --------------------------------------------------------------------------
    def grub(self, t):
        S, sin = self, math.sin
        lift = track(t, (-.25, 0), (.0, 2), (.6, 50), (1.0, 45), (1.6, 53), (2.4, 52), (S.FOUND, 52), (S.FOUND + .15, 50), (S.GIVE - .3, 19), (S.GIVE, 16), (S.HAND, 13), (S.GONE, 22), (5.75, 20),
                     (6.3, 13), (6.55, 24), (S.TAKEN, 15), (S.PULL, 15), (7.6, 25), (S.SOFT + .1, 19), (8.6, 16), (9.3, 8), (S.FREE, 4), (10.4, 0), (11, 0))
        beg = smooth((t - .15) / .5) * smooth((S.FOUND + .05 - t) / .25)      # she searches until she is touched
        sway = beg * (15 * sin(2 * math.pi * (t - .2) / 1.4) + 4 * sin(2 * math.pi * t / .83))
        bend = track(t, (-.2, 46), (.05, 45), (.7, 18), (2.4, 10), (S.GIVE, 4), (S.GONE, 6), (S.TAKEN, 4), (7.55, -4), (S.SOFT, 0), (9.0, 8), (S.FREE, 20), (10.6, 42), (11.2, 46))
        # she rolls over to reach, all of her, the head a little ahead; and rolls back when she is full
        face = track(t, (-.3, 88), (-.1, 85), (.55, 18), (2.4, 10), (S.GIVE, 6), (6.3, 8), (S.SOFT, 8), (8.9, 15), (S.FREE, 38), (10.3, 80), (10.7, 89), (11.0, 87))
        side = track(t, (-.2, 88), (0, 87), (.8, 24), (2.4, 18), (S.GIVE, 14), (9.1, 15), (S.FREE, 22), (10.45, 72), (10.9, 89), (11.2, 87))
        # the meal: small pulls of the head, no two alike; the first while the nurse still holds
        tug = sum(k * math.sin(math.pi * min(1, max(0, (t - a) / d))) ** 2 for a, d, k in ((3.6, .32, 11), (4.0, .26, 8), (4.42, .34, 13), (4.82, .28, 9), (5.14, .22, 6)))
        nod = track(t, (-.25, -8), (0, -6), (.5, 8), (2.4, 10), (S.GIVE, -4), (S.GONE, -2), (5.55, 8), (5.9, 0), (6.5, 6), (S.TAKEN, -8), (S.PULL, -8), (7.6, 8), (S.SOFT + .1, -2), (S.FREE, -14), (10.3, -10), (11.2, -8)) + .7 * tug
        wriggle = sin(2 * math.pi * t / 1.7) * (1 - beg)
        swell = {}
        for i, f in enumerate(('fold_0', 'fold_1', 'fold_2', 'fold_3', 'fold_4')):
            u = (t - (5.32 + .15 * i)) / .42
            swell[f] = 1 + (.085 * math.sin(math.pi * u) ** 2 if 0 < u < 1 else 0) + .008 * sin(2 * math.pi * t / 2.6 - .5 * i)
        creep = track(t, (S.PULL + .16, 0), (7.66, 1.3), (8.3, 1.15), (9.0, 1.1))
        return self.button.lie(creep=creep, bend=bend + .55 * sway + 1.2 * wriggle, lift=lift + .5 * tug, face=face, side=side + .8 * wriggle, tail=22 + 5 * wriggle + 4 * beg * sin(2 * math.pi * (t - .4) / 1.4),
                               head=(nod, .65 * sway + .8 * wriggle, -.4 * sway), swell=swell)

    # --- the nurse ------------------------------------------------------------------------------------------------------
    def body(self, t):
        """Her words from the walk's last pose on."""
        S, a = self, self.nurse
        self.walk.pose(t)
        kw = dict(a.kw)
        if t < S.STAND:
            return kw
        k = lambda *keys: track(t, *keys)  # noqa: E731
        breath = math.sin(2 * math.pi * t / 1.9) * smooth((t - S.STAND) / .5)
        fwd = k((S.STAND, 0), (S.FOUND, .2), (S.GIVE - .52, -.7), (S.GIVE, .8), (S.HAND, .8), (4.8, .3), (S.GONE, .3), (5.8, -.3), (S.TAKEN, -.5), (S.PULL, -.4), (7.62, -3.2), (S.SOFT, -3.1), (8.6, -1.3), (S.FREE, -1.2), (10.3, -1.5), (11.2, -1.3))
        up = k((S.STAND, 0), (S.GIVE - .45, -.1), (S.GIVE, .35), (S.HAND, .35), (S.GONE, .1), (S.PULL, 0), (7.6, .35), (8.6, -.1), (12, -.1))
        nose = k((S.STAND, 0), (S.FOUND, 4), (S.GIVE, 4), (S.HAND, 4), (S.GONE, 1), (S.PULL, 0), (7.6, 7), (S.SOFT, 6), (8.6, -2), (S.FREE, -2), (10.6, 1))
        head = k((S.STAND, 0), (S.FOUND, 9), (S.GIVE - .5, 8), (S.GIVE, 7), (S.HAND, 8), (S.GONE, 3), (5.9, -2), (S.PULL, 0), (7.6, 14), (S.SOFT, 12), (8.7, -5), (S.FREE, -5), (10.4, 0), (11.2, -3))
        look = k((S.STAND, 0), (5.3, 0), (6.0, -7), (S.PULL, -6), (7.6, -15), (8.6, -4), (S.FREE, 2), (10.6, 9), (11.2, 8))
        belly = k((S.STAND, 0), (S.GIVE, 4), (S.GONE, 2), (S.PULL, 0), (7.65, -9), (8.7, 5), (12, 4))
        rock = .9 * math.sin(2 * math.pi * t / 3.1) * smooth((t - S.STAND) / .5)      # her weight goes from side to side
        x, y = kw['slide'] if 'slide' in kw else (0, 0)
        kw.update(slide=(x, y + fwd), up=kw['up'] + up + .09 * breath, pitch=nose, roll=kw['roll'] + rock, head=tuple(p + q for p, q in zip(kw['head'], (head + .9 * breath, look + .8 * rock, 0))),
                  belly=tuple(p + q for p, q in zip(kw['belly'], (belly + 2 * breath, .3 * look, 0))), waist=tuple(p + q for p, q in zip(kw['waist'], (-nose * .7, 0, 0))))
        kw['jaws'] = 0
        more, _ = self.stepping(t)
        kw['feet'] = {f: (v[0], v[1] + more[f][0], v[2] + more[f][1]) for f, v in kw['feet'].items()}
        return kw

    # she comes a step nearer to give, and goes back again: (leg, when, how far forward, for how long)
    STEPS = [('r1', 2.72, 1.5, .2), ('l2', 2.76, 1.5, .2), ('r3', 2.2, 1.6, .2), ('l1', 2.8, .7, .2), ('r2', 3.0, 1.5, .2), ('l3', 3.14, 1.6, .2),
             ('l1', 4.62, -1.4, .24), ('r2', 4.68, -1.5, .24), ('l3', 4.88, -1.6, .24), ('r1', 4.94, -1.5, .24), ('l2', 5.0, -1.5, .24), ('r3', 5.2, -.7, .24),
             # braced for the pull, eased after it, and one foot put down again while she waits
             ('l3', 7.2, -1.3, .2), ('r3', 7.34, -1.3, .2), ('l1', 8.15, -.9, .26), ('r1', 8.36, -.7, .26), ('r2', 9.95, -.5, .28), ('l2', 10.35, -.3, .28)]

    def stepping(self, t):
        """What the steps add to each foot, and who is in the air."""
        out, air = {}, set()
        for k, at, far, long in self.STEPS:
            u = min(1.0, max(0.0, (t - at) / long))
            o = out.setdefault(k, [0.0, 0.0])
            o[1] += far * smooth(u)
            if 0 < u < 1:
                o[0] += .9 * math.sin(math.pi * u)
                air.add(k)
        return out, air

    def grip(self, pose):
        a = self.nurse
        return a.world('head', GRIP, pose), basis(a, 'head', pose)

    def jaws(self, t):
        S = self
        hold = 15.0
        return track(t, (0, hold), (S.HAND - .02, hold), (S.HAND + .16, hold + 13), (S.GONE - .3, hold + 8), (5.8, 0))

    def moment(self, t):
        S, a, b = self, self.nurse, self.button
        gp = self.grub(t)
        kw = self.body(t)
        kw['jaws'] = self.jaws(t)
        p = da.Ant.pose(a, **kw)
        # leaning so that the crumb's front end is at her mouth
        w = smooth((t - (S.GIVE - .5)) / .42) * smooth((S.HAND + .34 - t) / .32)
        if w > 0:
            off = .3 * (1 - smooth((t - (S.GIVE - .25)) / .3)) + .5 * smooth((t - S.HAND) / .25)
            ahead = [-off * row[2] for row in basis(b, 'head', gp)]
            for _ in range(3 if w == 1 else 1):
                g, m = self.grip(p)
                front = [q - v for q, v in zip(g, [row[2] * (Crumb.SIZE[2] / 2) for row in m])]
                d = da.sub([q + v for q, v in zip(b.mouth(gp), ahead)], front)
                x, f = self.walk.back((*a.at, a.yaw), (a.at[0] + d[0], a.at[1] + d[2]))
                kw['slide'] = (kw.get('slide', (0, 0))[0] + w * x, kw.get('slide', (0, 0))[1] + w * f)
                kw['up'] += w * d[1] / a.size
                p = da.Ant.pose(a, **kw)
        self.kw, self.missed = kw, dict(a.missed)
        cp = self.morsel(t, p, gp)
        self.feelers(t, p, gp)
        hold = smooth((t - S.TAKEN + .3) / .3) * smooth((S.FREE - t) / .5)
        if hold > 0:            # she can go no further back than her feeler lets her
            for _ in range(8 if hold == 1 else 1):
                d = da.sub(self.held, a.world(*self.walk.tip['r'], p))
                if math.dist(d, (0, 0, 0)) < .0005:
                    break
                x, f = self.walk.back((*a.at, a.yaw), (a.at[0] + d[0], a.at[1] + d[2]))
                kw['slide'] = (kw['slide'][0] + hold * x, kw['slide'][1] + hold * f)
                p = da.Ant.pose(a, **kw)
                self.feelers(t, p, gp)
            self.missed = dict(a.missed)
        return {'button': gp, 'nurse': p, 'crumb': cp}

    def morsel(self, t, p, gp):
        S = self
        if t < S.HAND:
            g, m = self.grip(p)
            return Crumb.put(m, g)
        if self.hand is None:                       # how it lay against her mouth when the nurse let go
            self.hand = 0
            at, yaw = self.nurse.at, self.nurse.yaw
            q = self.moment(S.HAND - 1e-6)
            g, m = self.grip(q['nurse'])
            h = basis(self.button, 'head', q['button'])
            # (they face each other: half a turn apart, and the little that is left over)
            self.hand = (da.euler(da.mul(da.mul(da.tr(h), m), da.rot((0, 180, 0)))), da.app(da.tr(h), da.sub(g, self.button.mouth(q['button']))))
            self.nurse.at, self.nurse.yaw = at, yaw
        if not self.hand:
            return {}
        h = basis(self.button, 'head', gp)
        inn = track(t, (S.HAND, 0), (4.46, .05), (4.72, .33), (4.84, .35), (5.06, .68), (5.16, .70), (S.GONE + .06, 1.02))
        square = 1 - smooth((t - 4.4) / .5)          # it comes straight as it goes in
        rel = [self.hand[1][0] * square, self.hand[1][1] * square, self.hand[1][2] + inn]
        place = [q + v for q, v in zip(self.button.mouth(gp), da.app(h, rel))]
        return Crumb.put(da.mul(h, da.mul(da.rot([v * square for v in self.hand[0]]), da.rot((0, 180, 0)))), place, 1.0 if t < S.GONE + .1 else .01)

    def on_button(self, gp, bone, spot):
        return self.button.world(bone, spot, gp)

    def feelers(self, t, p, gp):
        """Tips last. Left and right are her own; the right one is the one that is kept."""
        S, a, b = self, self.nurse, self.button
        me = (*a.at, a.yaw)

        def tip(s):
            return a.world(*self.walk.tip[s], p)

        def own(q):
            x, f = self.walk.back(me, (q[0], q[2]))
            return (x, q[1] / a.size, -f)

        self.tips = {}
        if t < S.STAND - .35:
            # still the walk's own: laid over the pose again, because the body is posed once more here
            q = self.walk.pose(t)
            for s in 'lr':
                for n in (1, 2):
                    k = f'antenna_{da.SIDE[s]}_{n}'
                    p[k] = q[k]
            return
        q0 = self.walk.pose(t)
        go = smooth((t - (S.STAND - .35)) / .35)
        wob = lambda f, k: math.sin(2 * math.pi * f * t + k)  # noqa: E731
        for i, s in enumerate('lr'):
            w = 1 if s == 'l' else -1
            bones = [f'antenna_{da.SIDE[s]}_{n}' for n in (1, 2)]
            # nothing to touch: held out before her, each moving a little by itself
            free = [-(10 + 5 * wob(.55, 2 * i)), -w * (20 + 5 * wob(.42, 1 + 2 * i)), 4 - 6 * wob(.7, i), -w * (6 + 5 * wob(.5, 2 + i))]
            v = [a_ + (b_ - a_) * go for a_, b_ in zip([q0[b][0][k] for b in bones for k in (0, 1)], free)]
            for k, q in self.touching(t, s, gp):
                if k > 0:
                    self.reach(p, s, own(q))
                    if s == 'r' and t > S.GONE:
                        q = self.thread(p, gp, q, own, 1 - self.slip(t))
                        self.held = q
                    self.tips[s] = math.dist(own(tip(s)), own(q)) if k == 1 else 0
                    v = [x + (p[b][0][n] - x) * k for x, (b, n) in zip(v, [(b, n) for b in bones for n in (0, 1)])]
            for b, x, y in ((bones[0], v[0], v[1]), (bones[1], v[2], v[3])):
                p[b] = ((x, y, 0), (0, 0, 0), ONE)

    def reach(self, p, s, goal):
        """The walk's feeler solver is drawn a little towards how she holds them; from there, the rest of the way with small turns."""
        n, bones = self.nurse, [f'antenna_{da.SIDE[s]}_{n}' for n in (1, 2)]
        root, elbow, tip = n.pivot[bones[0]], n.pivot[bones[1]], self.walk.tip[s][1]
        far = .97 * (math.dist(root, elbow) + math.dist(elbow, tip))
        at = n.model.world(bones[0], tuple(root), p)
        d = da.sub(goal, at)
        if math.dist(d, (0, 0, 0)) > far:           # too far for her: straight towards it
            goal = [a + v * far / math.dist(d, (0, 0, 0)) for a, v in zip(at, d)]
        self.walk._reach(p, s, goal, 0)
        v = [p[b][0][i] for b in bones for i in (0, 1)]

        def put(v):
            for b, x, y in ((bones[0], v[0], v[1]), (bones[1], v[2], v[3])):
                p[b] = ((x, y, 0), (0, 0, 0), ONE)
            return self.nurse.model.world(*self.walk.tip[s], p)
        for _ in range(6):
            q = put(v)
            e = da.sub(goal, q)
            if math.dist(e, (0, 0, 0)) < .004:
                break
            J = [da.sub(put([x + (i == j) for j, x in enumerate(v)]), q) for i in range(4)]
            M = [[sum(J[i][a] * J[i][b] for i in range(4)) + (1e-4 if a == b else 0) for b in range(3)] for a in range(3)]
            c = [da.cross(M[1], M[2]), da.cross(M[2], M[0]), da.cross(M[0], M[1])]          # M is its own mirror: its inverse
            det = sum(x * y for x, y in zip(M[0], c[0]))
            y = [sum(c[k][i] * e[k] for k in range(3)) / det for i in range(3)]
            v = [x + max(-12, min(12, sum(J[i][k] * y[k] for k in range(3)))) for i, x in enumerate(v)]
        put(v)

    def thread(self, p, gp, q, own, much):
        """Moves the tip inside her mouth sideways, until the feeler goes in between her two teeth."""
        b, n = self.button, self.nurse
        bone = self.walk.tip['r'][0]
        c = max(self.outer[bone], key=lambda u: math.dist([sum(v[i] for v in u) / 8 for i in range(3)], n.pivot[bone]))
        ends = [[sum(c[j][i] for j in range(8) if j & 1 == e) / 4 for i in range(3)] for e in (0, 1)]
        o, ax = b.world('head', (0, b.MOUTH[1], -3.56), gp), da.tr(basis(b, 'head', gp))
        for _ in range(4):
            u, v = (da.app(ax, da.sub(n.world(bone, e, p), o)) for e in ends)
            if abs(u[2] - v[2]) < .02 or v[2] > 0:
                break
            k = min(1, max(0, v[2] / (v[2] - u[2])))
            miss = much * (v[0] + (u[0] - v[0]) * k)
            q = tuple(a - .8 * miss * m for a, m in zip(q, ax[0]))
            self.reach(p, 'r', own(q))
            if abs(miss) < .003:
                break
        return q

    def slip(self, t):
        """The kept feeler: 0 held in her mouth, 1 just out of it."""
        S = self
        return track(t, (S.TAKEN - .22, 1.0), (S.TAKEN, 0.0), (8.7, 0.0), (S.FREE - .35, .22), (S.FREE, 1.0))

    def touching(self, t, s, gp):
        """Where a feeler is laid on Button: [(how much, the place)]."""
        S, b = self, self.button
        pat = lambda a, d: math.sin(math.pi * min(1, max(0, (t - a) / d))) ** 2  # noqa: E731
        w = lambda a, d, z, e: smooth((t - a) / d) * smooth((z - t) / e)  # noqa: E731
        up = .35 * (pat(2.75, .22) if s == 'r' else pat(2.95, .22))
        side = -1 if s == 'l' else 1                # the ant faces her: her left is Button's right
        # found: on the two sides of the head, a tap or two
        cheek = b.world('head', (side * 1.58, 1.3 + up + 1.75 * smooth((t - S.GIVE + .4) / .4), -3.5 - up + .25 * smooth((t - S.GIVE + .4) / .4)), gp)
        out = [(w(S.FOUND - .3 + (.12 if s == 'l' else 0), .3, S.HAND + .3, .45), cheek)]
        if s == 'r':
            m = b.world('head', (0, 1.62, -3.95), gp)
            deep = b.mouth(gp, .45)
            slip = self.slip(t)
            inside = tuple(u + (v - u) * slip for u, v in zip(deep, m))
            out.append((w(5.75, .6, S.FREE + .55, .55), inside))
        return out


def check(a0=BEGIN, a1=END, fps=60):
    """Feet, ground, the grip, the feeler, bodies in each other, joints that snap. In parts of the time, so that two can run side by side."""
    s = Scene()
    n, b, c = s.nurse, s.button, s.crumb
    data = {a.label: a.data()['bones'] for a in s.actors}
    slide, last, down_min, low, miss, turn, prev = (0.0, '', 0), {}, 6, {}, {}, {}, {}
    gone = {'jaws to crumb': (0, 0), 'mouth to crumb': (0, 0), 'feeler in mouth': (0, 0), 'feeler solver': (0, 0)}
    inside, tail = {}, []

    def worst(k, v, t):
        if v > gone[k][0]:
            gone[k] = (v, t)

    def box(a, bone, i, m):
        """A cube as (centre, axes, half sizes) on the stage."""
        q = [[m[k] * v[0] + m[3 + k] * v[1] + m[6 + k] * v[2] + m[9 + k] for k in range(3)] for v in data[a.label][bone]['cubes'][i]['c']]
        mid = [sum(v[k] for v in q) / 8 for k in range(3)]
        ax = [da.sub(q[4], q[0]), da.sub(q[2], q[0]), da.sub(q[1], q[0])]
        ln = [math.dist(v, (0, 0, 0)) or 1e-9 for v in ax]
        return mid, [[x / k for x in v] for v, k in zip(ax, ln)], [k / 2 for k in ln]

    def depth(p, q):
        """How far two boxes are in each other (0: not)."""
        d, best = da.sub(q[0], p[0]), 9.0
        if math.dist(d, (0, 0, 0)) > math.dist(p[2], (0, 0, 0)) + math.dist(q[2], (0, 0, 0)):
            return 0.0
        axes = p[1] + q[1] + [da.cross(x, y) for x in p[1] for y in q[1]]
        for x in axes:
            k = math.dist(x, (0, 0, 0))
            if k < 1e-4:
                continue
            x = [v / k for v in x]
            r = sum(h * abs(sum(u * v for u, v in zip(e, x))) for o in (p, q) for e, h in zip(o[1], o[2]))
            best = min(best, r - abs(sum(u * v for u, v in zip(d, x))))
            if best <= 0:
                return 0.0
        return best
    for i in range(round(a0 * fps), round(a1 * fps) + 1):
        t = i / fps
        p = s.moment(t)
        for k, v in s.missed.items():
            if abs(v) > abs(miss.get(k, (0, 0))[0]):
                miss[k] = (v, round(t, 2))
        down = 0
        for k, off in wk.TRIPOD.items():
            q = n.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', n.tip[k], p['nurse'])
            on = k not in s.stepping(t)[1] if t > 2.05 else (s.walk.strides(t) + off) % 1 <= wk.DOWN
            down += on
            if on and last.get(k, (0, 0))[0]:
                d = math.dist(q, last[k][1])
                slide = max(slide, (d, k, round(t, 2)))
            last[k] = (on, q)
        down_min = min(down_min, down)
        ms = {a.label: a.matrices(p[a.label]) for a in s.actors}
        for a in s.actors:
            for bn, m in zip(data[a.label], ms[a.label]):
                for u in bn['cubes']:
                    for v in u['c']:
                        y = m[1] * v[0] + m[4] * v[1] + m[7] * v[2] + m[10]
                        if y < low.get(a.label, (9, 0))[0]:
                            low[a.label] = (round(y, 3), round(t, 2))
            for bn, v in p[a.label].items():
                if a.label == 'crumb':
                    continue
                r = da.rot(v[0])
                if (a.label, bn) in prev:
                    o = prev[a.label, bn]
                    ang = math.degrees(math.acos(max(-1, min(1, (sum(r[x][y] * o[x][y] for x in range(3) for y in range(3)) - 1) / 2))))
                    if ang > turn.get((a.label, bn), (0, 0))[0]:
                        turn[a.label, bn] = (round(ang, 1), round(t, 2))
                prev[a.label, bn] = r
        if t < s.HAND:
            worst('jaws to crumb', math.dist(s.grip(p['nurse'])[0], c.world('body', (0, 0, 0), p['crumb'])), t)
        if s.GIVE <= t < s.GONE:
            front = c.world('body', (0, 0, Crumb.SIZE[2] / 2), p['crumb']), c.world('body', (0, 0, -Crumb.SIZE[2] / 2), p['crumb'])
            worst('mouth to crumb', min(math.dist(v, b.mouth(p['button'])) for v in front) if t < s.HAND else 0, t)
        if s.TAKEN <= t <= 8.7:                      # how far the tip is from where it is held, and how deep in her head (0.25 is well in)
            tip = n.world(*s.walk.tip['r'], p['nurse'])
            worst('feeler in mouth', math.dist(tip, s.held), t)
            tail.append(da.app(da.tr(basis(b, 'head', p['button'])), da.sub(tip, b.mouth(p['button'])))[2])
        for v in s.tips.values():
            worst('feeler solver', v, t)
        # who is in whom: every cube of the nurse, and of the crumb, against every cube of Button
        if i % 4 == 0:
            hers = [(bn['name'], box(b, j, k, ms['button'][j])) for j, bn in enumerate(data['button']) for k in range(len(bn['cubes']))]
            for a in (n, c) if t < s.HAND else (n,):
                for j, bn in enumerate(data[a.label]):
                    for k in range(len(bn['cubes'])):
                        o = box(a, j, k, ms[a.label][j])
                        for name, h in hers:
                            d = depth(o, h)
                            key = (bn['name'] if a is n else 'crumb', name)
                            if d > inside.get(key, (.02, 0))[0]:
                                inside[key] = (round(d, 2), round(t, 2))
    print(f'fewest feet down {down_min}; most a planted foot slides {slide[0]:.3f} {slide[1:]}; legs out of reach {miss or "never"}')
    print('lowest points', low)
    print('worst, in stage units (a block is 57)', {k: (round(v, 3), round(t, 2)) for k, (v, t) in gone.items()})
    print('the held tip is in her head by', (round(min(tail), 3), round(max(tail), 3)) if tail else 'not now')
    print('in each other (how deep, when)', inside or 'nobody')
    print('fastest turns, degrees a frame at', fps, sorted(((v, k) for k, v in turn.items()), reverse=True)[:9])


def scene():
    s = Scene()
    return s.actors, lambda t: s.moment(BEGIN + t), SECONDS


VIEWS = [{'from': [42, 9, -9], 'to': [.2, 1.35, -4.2], 'fov': 12}, {'from': [19, 10, -17], 'to': [.2, 1.2, -2.7], 'fov': 15}]
KEYS = [(-.5, 'resting'), (1.1, 'begging'), (2.7, 'found'), (3.7, 'the crumb'), (4.6, 'eating'), (5.7, 'a swallow'), (7.0, 'the feeler'), (7.6, 'she pulls'), (8.8, 'she waits'), (9.8, 'it slides free'), (11, 'asleep')]


def shoot(out, what):
    s = Scene()
    size = (640, 440)
    with da.stage(s.actors, cams=VIEWS, size=size, black=what == 'black') as st:
        if what in ('film', 'slow'):
            a, b, k = (BEGIN, END, 1) if what == 'film' else (6.2, 10.7, 3.5)
            word = 'Feeding Button   ' + ('real speed' if k == 1 else f'{k:g} times slower')
            return st.film(lambda t: s.moment(a + t / k), (b - a) * k, Path(out) / f'feeding-{what}.mp4', slow=None, fps=30, title=word)
        times = KEYS if what in ('keys', 'black') else [(BEGIN + i * .4, '') for i in range(30)]
        poses = []
        for t, _ in times:                          # the nurse walks: each moment is drawn where she is then
            m = s.moment(t)
            poses.append((s.nurse.at, s.nurse.yaw, st.pictures(m)))
        w, h = (480, 330) if what != 'sheet' else (384, 264)
        cols = 4 if what != 'sheet' else 5
        from PIL import ImageDraw
        views = 2
        im = Image.new('RGB', (w * cols, h * views * math.ceil(len(times) / cols)), 'white')
        for i, ((_, _, pics), (t, word)) in enumerate(zip(poses, times)):
            for c, q in enumerate(pics[:views]):
                q = q.resize((w, h), Image.LANCZOS)
                if c == 0 and what != 'black':
                    ImageDraw.Draw(q).text((8, 6), f'{t:.1f}  {word}', fill=(0, 0, 0), font=da.cf.font(16))
                elif c == 0:
                    ImageDraw.Draw(q).text((8, 6), str(i + 1), fill=(0, 0, 0), font=da.cf.font(16))
                im.paste(q, (w * (i % cols), h * (i // cols * views + c)))
        path = Path(out) / f'feeding-{what}.png'
        im.save(path)
        return path


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    for x in sys.argv[2:] or ['check', 'keys']:
        if x.startswith('check'):                   # check, or check:0:6 for a part
            check(*(float(v) for v in x.split(':')[1:]))
        else:
            print(shoot(sys.argv[1], x))
