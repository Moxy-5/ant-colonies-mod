"""The elephants' family scenes (2026-12-23): hello, mom's touch and trunk wrestling, each a pair on one stage.

    python tools/elephant_scenes_family.py hello|mom_touch|wrestle <folder> [--stills] [--check] [form of the first] [form of the second]

What real ones do (ElephantVoices' ethogram; Eleuteri 2024; Lee and Moss 2014): they meet with heads up and ears lifted and flapping,
rumbling, and one puts its trunk's tip to the other's mouth; a mother lays her trunk over her calf's back and round it, a moment after its
cry; two friends twine trunks slowly in a spiral, push to and fro with ears loose, and touch each other's mouths. Written for
the bull; each one's own frame: -z ahead, +x its left. A mark is a place on the OTHER (client/trunk/TrunkMarks.java).
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import elephant_trunk_scenes as ets  # noqa: E402
import hunt_film as hf  # noqa: E402
from elephant_trunk_scenes import bump, keyed, smooth  # noqa: E402
from model_parts import turn_y, vadd, vsub  # noqa: E402
from trunk_kit import mat_vec  # noqa: E402

CALM = [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0]
MARKS = {'mouth': [0, 43.5, -51], 'brow': [0, 72, -51], 'between': [0, 50, -58]}
REST = {'african_elephant': 1.0, 'african_elephant_cow': .89, 'african_elephant_tusker': 1.04, 'african_elephant_calf': .42}


class OfPair:
    """One of two on a stage. other: (its Elephant, its scene, where it stands (x, z), how far it is turned)."""
    other = None

    def mark(self, el, name, t):
        o, scene, (x, z), turned = self.other
        if name == 'back':
            p = [c * REST[o.form] for c in (0, 74, -8)]
        else:
            R, T = o.frame(o.body(scene, t), 'head')
            p = vadd(mat_vec(R, o.fit(MARKS[name], True)), T)
        p = vadd(mat_vec(turn_y(turned), p), [x, 0, z])
        if name == 'between':
            R, T = el.frame(el.body(self, t), 'head')
            p = [(a + b) / 2 for a, b in zip(p, vadd(mat_vec(R, el.fit(MARKS[name], True)), T))]
        return p


def small(pose, k=.45):
    """The same pose for a calf: its shifts are in its own, smaller pixels."""
    return {b: (ch[0], tuple(c * k for c in ch[1])) if len(ch) > 1 else ch for b, ch in pose.items()}


def face(t, neck=0.0, head=0.0, jaw=0.0, spread=0.0, shut=0.0, yaw=0.0, tilt=0.0, lift=0.0):
    """A head's pose; spread: how far the ears stand out, lift: raised."""
    return {'neck': ((neck, yaw * .4, 0),), 'head': ((head, yaw * .6, tilt),), 'jaw': ((jaw, 0, 0),), 'tongue': ((jaw * .3, 0, 0),),
            'ear_l': ((0, spread, lift),), 'ear_r': ((0, -spread, -lift),),
            'lid_l': ((0, 0, 0), (0, -3.1 * shut, 0)), 'lid_r': ((0, 0, 0), (0, -3.1 * shut, 0))}


def flaps(t, a, b, pace=1.7, size=1.0):
    """Ears flapping between a and b, eased in and out."""
    return size * smooth((t - a) / .3) * (1 - smooth((t - b + .3) / .3)) * math.sin((t - a) * pace * 2 * math.pi)


class Hello(OfPair):
    """It puts its trunk's tip to the other's mouth."""
    length = 7.2
    aim = [(0.00, CALM),
           (0.80, [2, 14, -64, -30, 0, 0, -.9, -.7, .95, .45, 1, 0]),
           (1.75, [2, -15, 15, -85, 0, 0, -.7, -1, 1.05, .4, 1, 0, 'mouth']),
           (2.45, [0, -4, 4, -118, 0, 0, -.6, -1, 1.1, .4, 1, 0, 'mouth']),
           (3.00, [1.2, -2.6, 3, -126, .1, 0, -.6, -1, 1.1, .4, 1, 0, 'mouth']),
           (3.75, [-1.2, -3.4, 3.6, -114, -.1, 0, -.6, -1, 1.1, .4, 1, 0, 'mouth']),
           (4.50, [0, -4, 4, -118, 0, 0, -.6, -1, 1.1, .4, 1, 0, 'mouth']),
           (5.05, [1, -15, 15, -75, 0, 0, -.8, -.9, 1.0, .45, 1, 0, 'mouth']),
           (5.60, [0, 14, -60, -10, 0, 0, -.9, -.6, .95, .5, 1, 0]),
           (6.70, CALM)]

    def head(self, t):
        up = keyed([(0, 0), (.7, 1), (1.6, .5), (4.6, .5), (5.8, 0)], t)
        lean = keyed([(.6, 0), (2.1, 1), (4.5, 1), (5.7, 0)], t)
        ears = keyed([(0, 0), (.6, 1), (4.9, 1), (6.3, 0)], t)
        shut = max(bump(t, .9, 1.15), .55 * smooth((t - 2.5) / .4) * (1 - smooth((t - 4.4) / .4)))
        out = face(t, neck=-5 * up + 3 * lean, head=-5 * up + 3 * lean, spread=24 * ears + flaps(t, .7, 2.3, size=11) + flaps(t, 4.3, 6.2, 1.3, 9),
                   shut=shut, lift=5 * ears, tilt=1.5 * math.sin(t * 1.3) * lean)
        out |= {'root': ((0, 0, 0), (0, -.6 * lean, -5 * lean)), 'tail_1': ((14 * ears, 5 * math.sin(t * 5) * ears, 0),)}
        return out

    def feet(self, t):
        return {}


class HelloBack(OfPair):
    """It is greeted: it opens its mouth for the other's tip and lays its own trunk on the other's brow."""
    length = 7.2
    aim = [(0.00, CALM),
           (0.70, [13.5, 60, -88, -143, .4, -.3, -.4, -1, .95, .45, 1, 0]),       # (out to the side: so it rises in one open arc)
           (1.30, [4, 93, -80, -140, 0, 0, .1, -1, .95, .45, 1, 0]),
           (1.90, [5, 7, 10, -115, 0, .1, .3, -1, 1.1, .45, 1, 0, 'brow']),
           (2.50, [2, 1, 1.5, -50, 0, 0, .35, -1, 1.1, .5, 1, 0, 'brow']),
           (3.40, [-2, -5, 1.5, -40, 0, 0, .35, -1, 1.1, .5, 1, 0, 'brow']),
           (4.30, [2, 0, 1.5, -50, 0, 0, .35, -1, 1.1, .5, 1, 0, 'brow']),
           (5.00, [6, 6, 8, -115, 0, .2, .2, -1, 1.05, .45, 1, 0, 'brow']),
           (5.60, [13, 58, -86, -110, .4, -.2, -.4, -1, .95, .45, 1, 0]),
           (6.20, [2, 21, -66, -10, 0, 0, -.8, -.8, .95, .5, 1, 0]),
           (6.90, CALM)]

    def head(self, t):
        up = keyed([(.1, 0), (1.0, 1), (4.7, 1), (6.0, 0)], t)
        gape = keyed([(1.3, 0), (2.1, 1), (4.5, 1), (5.1, 0)], t)
        ears = keyed([(.2, 0), (.9, 1), (5.0, 1), (6.4, 0)], t)
        shut = max(bump(t, 1.2, 1.45), .75 * smooth((t - 2.7) / .4) * (1 - smooth((t - 4.5) / .4)))
        out = face(t, neck=-6 * up, head=-7 * up, jaw=17 * gape + 2 * math.sin(t * 6) * gape, spread=22 * ears + flaps(t, .9, 2.6, 1.9, 11) + flaps(t, 4.6, 6.3, 1.2, 9),
                   shut=shut, lift=5 * ears, tilt=-1.5 * math.sin(t * 1.3 + .8) * up)
        out |= {'root': ((0, 0, 0), (0, -.4 * up, -3 * up)), 'tail_1': ((14 * ears, 5 * math.sin(t * 5 + 1) * ears, 0),)}
        return out

    def feet(self, t):
        return {}


class MomTouch(OfPair):
    """She lays her trunk over her calf's back and round it, strokes it, draws it in, and sends it on with a nudge."""
    length = 7.6
    aim = [(0.00, CALM),
           (0.45, [0, 26, -60, 12, 0, 0, -.8, -.9, .9, .5, 1, 0]),
           (1.00, [0, 48, -94, -80, 0, 0, -.4, -1, .92, .45, 1, 0]),
           (1.60, [0, 12, -4, -70, 0, 0, -.35, -1, 1.1, .45, 1, 0, 'back']),
           (2.20, [3, -5, -15, 5, 0, 0, -.3, -1, 1.15, .45, 1, 0, 'back']),
           (2.90, [0, -6, -15, 12, 0, 0, -.3, -1, 1.15, .45, 1, 0, 'back']),
           (3.80, [6, -5, -15, 8, 0, 0, -.3, -1, 1.15, .45, 1, 0, 'back']),
           (4.70, [-3, -7, -15, 14, 0, 0, -.3, -1, 1.15, .45, 1, 0, 'back']),
           (5.30, [2, 11, -5, -60, 0, 0, -.2, -1, 1.1, .45, 1, 0, 'back']),
           (5.85, [0, 44, -90, -60, 0, 0, -.4, -1, .9, .45, 1, 0]),
           (6.35, [0, 24, -57, 20, 0, 0, -.8, -.8, .9, .5, 1, 0]),
           (7.10, CALM)]

    def head(self, t):
        low = keyed([(.2, 0), (1.6, 1), (4.9, 1), (6.4, 0)], t)
        draw = bump(t, 4.0, 5.2)
        ears = keyed([(0, 0), (.6, 1), (2.0, .3), (5.4, .3), (6.6, 0)], t)
        shut = max(bump(t, .5, .75), .6 * smooth((t - 2.1) / .5) * (1 - smooth((t - 5.0) / .5)))
        return face(t, neck=8 * low - 3 * draw, head=8 * low - 4 * draw, spread=20 * ears + flaps(t, 2.4, 6.2, .55, 7), shut=shut) | {
            'root': ((0, 0, 0), (0, -.5 * low, -3 * low + 2 * draw))}

    def feet(self, t):
        return {}


class CalfTouched(OfPair):
    """The calf under her trunk: it comes up tight with fright, melts, leans in on her, and looks up at the end."""
    FORM, length = 'african_elephant_calf', 7.6

    def head(self, t):
        tense = keyed([(0, 0), (.3, 1), (1.7, 1), (2.6, 0)], t)
        lean = keyed([(1.9, 0), (3.0, 1), (5.2, 1), (6.4, 0)], t)
        look = keyed([(5.3, 0), (6.0, 1), (6.6, 1), (7.3, 0)], t)
        draw = bump(t, 4.0, 5.4)
        shut = max(bump(t, 1.75, 2.0), .85 * smooth((t - 2.6) / .5) * (1 - smooth((t - 5.2) / .3)))
        ear = 17 * tense + 5 * lean + flaps(t, 5.4, 6.7, 2.2, 8)
        out = face(t, neck=5 * tense + 3 * lean - 6 * look, head=7 * tense + 3 * lean - 9 * look, spread=ear, shut=shut, tilt=4 * lean)
        out |= {'root': ((0, 0, 4.5 * lean + 2 * draw), (1.6 * lean + 1.2 * draw, -.5 * tense - .7 * lean, 0)), 'tail_1': ((30 * tense, 8 * math.sin(t * 7) * look, 0),)}
        for i in range(2, 8):
            out[f'trunk_{i}'] = ((9 * tense + 3 * lean, 0, 0),)
        lids = small({b: out[b] for b in ('lid_l', 'lid_r')}, .27 / .5)
        return out | lids


class Wrestle(OfPair):
    """Trunks hooked round each other like two arms. It pushes, is pushed back, they tug, slip loose, and touch: friends."""
    length, SIDE = 10.4, 1
    GRIP = [-5.6, -8.9, -4.2, 46, -1.0, 1.0, -.2, -1, 1.13, .5, 1, 0, 'between']    # (searched for: the trunks touch and do not cut)
    aim = [(0.00, CALM),
           (0.80, [3, 30, -80, -80, 0, .2, -.4, -1, 1.0, .45, 1, 0]),
           (1.55, [10, 1, -10, -60, -.2, .9, -.1, -1, 1.05, .45, 1, 0, 'between']),
           (2.20, GRIP),
           (6.10, GRIP),
           (6.65, [10, -3, -6, -50, 0, .9, -.2, -1, 1.05, .45, 1, 0, 'between']),
           (7.20, [9, 10, 16, -100, 0, .2, -.2, -1, 1.0, .45, 1, 0, 'brow']),
           (7.65, [8, 0, 4, -90, 0, .1, -.1, -1, 1.1, .45, 1, 0, 'brow']),
           (8.10, [8, -3, 4, -85, 0, .1, -.1, -1, 1.1, .45, 1, 0, 'brow']),
           (8.50, [10, 1, 15, -80, .1, .2, 0, -1, 1.0, .45, 1, 0, 'brow']),
           (8.95, [4, 20, -72, -20, .1, .1, -.7, -.8, .95, .5, 1, 0]),
           (9.90, CALM)]

    def push(self, t):
        """+: this one is winning ground."""
        return self.SIDE * keyed([(1.9, 0), (2.7, 1), (3.3, .8), (4.3, -1), (4.8, -.85), (5.4, 0)], t)

    def head(self, t):
        on = keyed([(.4, 0), (1.6, 1), (6.2, 1), (7.0, .2), (8.4, .2), (9.2, 0)], t)
        p, tug = self.push(t), bump(t, 5.2, 6.35)
        slip = bump(t, 6.25, 6.9)
        ears = keyed([(0, 0), (.7, 1), (8.0, .6), (9.3, 0)], t)
        strain = math.sin(t * 21) * .5 * smooth((abs(p) - .5) / .3)
        shut = max(bump(t, 1.0, 1.25), .5 * max(0, -p), .7 * bump(t, 5.4, 6.3), bump(t, 7.7, 8.4) * .7)
        out = face(t, neck=-4 * on + 5 * max(0, p) - 5 * max(0, -p) - 5 * tug - 5 * slip, head=-3 * on + 5 * max(0, p) - 5 * max(0, -p) - 6 * tug - 6 * slip + strain,
                   spread=14 * ears + flaps(t, 6.6, 8.8, 1.8, 13) + 6 * max(0, p), shut=shut, yaw=3 * math.sin(t * 2.1) * on, tilt=3 * p + 6 * flaps(t, 6.7, 7.5, 3, .5))
        out |= {'root': ((0, 0, 0), (0, -1.0 * abs(p) - 1.6 * tug, -8 * p + 5 * tug + 2 * slip)), 'chest': ((1.5 * p, 0, 0),),
                'tail_1': ((12 * on, 7 * math.sin(t * 4) * on, 0),)}
        return out

    def feet(self, t):
        """The one pushed back sets a hind foot behind it to brace; the pusher brings one up."""
        out, s = {}, self.SIDE
        for leg, a, b, far in (('br', 2.2, 2.7, -s), ('fl', 2.5, 3.0, -s), ('bl', 3.7, 4.2, s), ('fr', 4.0, 4.5, s)):
            gone = keyed([(a, 0), (b, 1)], t) * (1 - keyed([(5.3 + a * .1, 0), (5.75 + a * .1, 1)], t))
            up = 2.5 * (bump(t, a, b) + bump(t, 5.3 + a * .1, 5.75 + a * .1))
            out[leg] = (6 * far * (1 if leg in ('br', 'fl') else 1) * gone * (1 if s else 1), up)
        return out


class WrestleBack(Wrestle):
    """The other one: it is touched first, and answers."""
    SIDE = -1
    aim = Wrestle.aim[:6] + [
        (7.25, [4, 18, -72, -20, .1, .2, -.7, -.8, .95, .5, 1, 0]),
        (8.00, [8, 28, -74, -60, .1, .2, -.4, -1, .95, .45, 1, 0]),
        (8.45, [9, 5, 14, -100, 0, .2, -.2, -1, 1.0, .45, 1, 0, 'brow']),
        (8.80, [8, 0, 4, -90, 0, .1, -.1, -1, 1.1, .45, 1, 0, 'brow']),
        (9.15, [8, -3, 4, -85, 0, .1, -.1, -1, 1.1, .45, 1, 0, 'brow']),
        (9.50, [4, 20, -72, -20, .1, .1, -.7, -.8, .95, .5, 1, 0]),
        (10.10, CALM)]


class CalfWrestle(Wrestle):
    FORM = 'african_elephant_calf'
    aim = [Wrestle.aim[0], (0.80, [12, *Wrestle.aim[1][1][1:]])] + Wrestle.aim[2:]

    def head(self, t):
        return small(super().head(t))

    def feet(self, t):
        return {leg: (a * .45, b * .45) for leg, (a, b) in super().feet(t).items()}


class CalfWrestleBack(CalfWrestle):
    SIDE, aim = -1, CalfWrestle.aim[:2] + WrestleBack.aim[2:]


GAME = {}                                                      # (none of these goes into the game: the user found them rigid; elephant_hello.py is the new start)
APART = {'hello': 76.0, 'wrestle': 79.0}                       # half the way between the middles of two, a bull's share
NEAR = {('wrestle', 'calf'): 75.0}                              # (a calf's trunk is shorter)
TUSKER_ROOM = [12.0, 0.0]                                       # (the old one's tusks need room: they go either side of the other's trunk)



def spot(name, *forms):
    """Where the second one stands before the first: how far ahead, how far to the side."""
    far = NEAR.get((name, forms[0][17:]), APART[name]) * sum(REST[f] for f in forms)
    return (far, 0.0) if 'african_elephant_tusker' not in forms else (far + TUSKER_ROOM[0], TUSKER_ROOM[1])


def pair(name, form='african_elephant', other='african_elephant'):
    """The two on their stage: [(Elephant, scene, (x, z), turned)], the first at the middle looking to -z."""
    if name == 'mom_touch':
        a, b = ets.Elephant('african_elephant_cow'), ets.Elephant('african_elephant_calf')
        out = [(a, MomTouch(), (0, 0), 0), (b, CalfTouched(), (0, -MOM_AT), 90)]
    else:
        a, b = ets.Elephant(form), ets.Elephant(other)
        one, two = {'hello': (Hello, HelloBack), 'wrestle': (CalfWrestle, CalfWrestleBack) if form.endswith('calf') else (Wrestle, WrestleBack)}[name]
        far, beside = spot(name, form, other)
        out = [(a, one(), (0, 0), 0), (b, two(), (beside, -far), 180)]
    for me, you in ((0, 1), (1, 0)):
        el, scene, (x, z), turned = out[me]
        o, s, (ox, oz), oturned = out[you]
        way = mat_vec(turn_y(-turned), [ox - x, 0, oz - z])
        scene.other = (o, s, (way[0], way[2]), oturned - turned)
    return out


MOM_AT = 70.0                                                  # her middle to her calf's (a grown cow's pixels)


def posed(el, scene, at, turned, t):
    pose = el.pose(scene, t) if hasattr(scene, 'aim') else el.body(scene, t)
    R = turn_y(turned)
    return [(b, [vadd(mat_vec(R, p), [at[0], 0, at[1]]) for p in cs], c) for b, cs, c in el.animal.model.posed(pose)]


def _work(job):
    which, forms, times = job
    two = pair(which, *forms)
    return [(i, t, posed(*w, t)) for t in times for i, w in enumerate(two)]


def cast(which, forms, times):
    """The two as a film needs them, their poses worked out by three processes."""
    from concurrent.futures import ProcessPoolExecutor
    with ProcessPoolExecutor(3) as pool:
        done = {(i, t): boxes for part in pool.map(_work, [(which, forms, times[k::3]) for k in range(3)]) for i, t, boxes in part}
    return [hf.Actor(el.form, lambda t, i=i: done[i, t], el.form) for i, (el, *_) in enumerate(pair(which, *forms))]


def check(name, forms, step=.1):
    """What goes through what, in pixels (16 a block), how far each planted foot slides and how far each tip is off its mark."""
    two = pair(name, *forms)
    grid = [(a, b, c) for a in (0, .5, 1) for b in (0, .5, 1) for c in (0, .5, 1)]

    def kind(b):
        return next((k for k in ('trunk', 'tusk', 'ear', 'jaw', 'leg', 'tail') if b.startswith(k)), 'body')

    def solid(boxes):
        out = []
        for b, cs, _ in boxes:
            if b.startswith(('lid', 'pupil', 'tongue')):
                continue
            o, edges = cs[0], [vsub(cs[i], cs[0]) for i in (4, 2, 1)]      # (a corner's number: x*4 + y*2 + z)
            size = [math.dist(e, (0, 0, 0)) for e in edges]
            if min(size) > .3:
                mid = [o[i] + sum(e[i] for e in edges) / 2 for i in range(3)]
                pts = [[o[i] + sum(e[i] * g[j] for j, e in enumerate(edges)) for i in range(3)] for g in grid]
                out.append((b, o, [[c / n for c in e] for e, n in zip(edges, size)], size, pts, mid, math.dist(size, (0, 0, 0)) / 2))
        return out

    def deepest(box, boxes):
        best = (0.0, '')
        for b, o, ax, size, _, mid, far in boxes:
            if math.dist(box[5], mid) > box[6] + far:
                continue
            for p in box[4]:
                d = vsub(p, o)
                q = [sum(x * y for x, y in zip(d, e)) for e in ax]
                deep = min(min(c, n - c) for c, n in zip(q, size))
                if deep > best[0]:
                    best = (deep, b)
        return best
    worst, feet = {}, {}
    n = int(two[0][1].length / step) + 1
    for i in range(n):
        t = i * step
        both = [solid(posed(*w, t)) for w in two]
        for me in (0, 1):
            tag = 'first' if me == 0 else 'second'
            for one in both[me]:
                b = one[0]
                k = kind(b)
                if k in ('trunk', 'tusk', 'ear', 'jaw'):
                    if k == 'ear' and name != 'mom_touch':
                        continue
                    d, on = deepest(one, both[1 - me])
                    key = f"{tag}'s {k} in the other's {kind(on)}"
                    if d > worst.get(key, (.8,))[0]:
                        worst[key] = (round(d, 1), round(t, 1), b, on)
                if k == 'trunk' and b[-1] in '34567':
                    d, on = deepest(one, [x for x in both[me] if kind(x[0]) in ('tusk', 'ear', 'jaw', 'leg', 'body')])
                    key = f"{tag}'s trunk in its own {kind(on)}"
                    if d > worst.get(key, (.8,))[0]:
                        worst[key] = (round(d, 1), round(t, 1), b, on)
            el, scene = two[me][:2]
            pose, idle = el.body(scene, t), el.idle.pose(t % el.idle.length)
            for leg in ('fl', 'fr', 'bl', 'br'):
                f = f'leg_{leg}_foot'
                (R, T), (R0, T0) = el.frame(pose, f), el.frame(idle, f)
                back, up = scene.feet(t).get(leg, (0, 0)) if hasattr(scene, 'feet') else (0, 0)
                off = vsub(vadd(mat_vec(R, el.piv[f]), T), vadd(vadd(mat_vec(R0, el.piv[f]), T0), [0, up, back]))
                key = f"{tag}'s foot off its place"
                size = sum(c * c for c in off) ** .5
                if size > feet.get(key, (.4,))[0]:
                    feet[key] = (round(size, 1), round(t, 1), leg)
            if hasattr(scene, 'aim'):
                for at, k in scene.aim:
                    if len(k) > 12 and abs(at - t) < step / 2:
                        want = vadd(scene.mark(el, k[12], at), [c * el.big for c in k[:3]])
                        gap = vsub(el.tip(el.pose(scene, at)), want)
                        miss = sum(c * c for c in gap) ** .5
                        if miss > 1.5:
                            feet[f"{tag}'s tip off its {k[12]} at {at}"] = (round(miss, 1),)
    print(name, *[f[17:] or 'bull' for f in forms] if name != 'mom_touch' else [])
    for k, v in sorted(worst.items(), key=lambda kv: -kv[1][0]) + sorted(feet.items()):
        print('   ', k, *v)


LOOKS = {'hello': ([0, 52, -73], [10, 40, 74]), 'wrestle': ([0, 48, -73], [10, 44, 84]), 'mom_touch': ([0, 34, -38], [10, 38, 60])}
CAMS = {'hello': ((1, .1, -.1), (.95, .6, .3)), 'wrestle': ((1, .1, -.1), (.75, .45, .6)), 'mom_touch': ((1, .15, -.1), (.75, .3, -.8))}

if __name__ == '__main__':
    which, folder = sys.argv[1:3]
    forms = ['african_elephant' + ('' if f == 'bull' else '_' + f) for f in sys.argv[3:] if f in ('bull', 'cow', 'tusker', 'calf')] or ['african_elephant'] * 2
    two = pair(which, *(forms * 2)[:2])
    file = f'{folder}/{which}' + ''.join(f'_{f[17:] or "bull"}' for f in forms if which != 'mom_touch')
    if '--check' in sys.argv:
        check(which, (forms * 2)[:2])
        sys.exit()
    ets.LOOK_AT[:] = LOOKS[which] if forms[0] != 'african_elephant_calf' else ([0, 21, -33], [5, 20, 38])
    if '--stills' in sys.argv:
        times = [round(two[0][1].length * (k + .3) / 12, 2) for k in range(12)]
        hf.stills(cast(which, (forms * 2)[:2], times), times, f'{file}.png', cams=CAMS[which], cols=4, w=460, h=340)
    else:
        long = two[0][1].length                                # (the very moments hf.film asks for)
        times = [k / 60 for k in range(round(long * 60))]
        hf.film(cast(which, (forms * 2)[:2], times), long, f'{file}.mp4', cams=CAMS[which], slow=2, w=720, h=560, title='NOT FINISHED')
