"""The elephant calf's funny early trunk, and the mud bath (2026-12-23). The looks: ElephantVoices' "Silly-Trunk" (a newborn
flops its trunk about, not knowing what to make of it), 11 of 12 calves step on their own (Kowalski 2010), a calf goes down
in front and drinks with its mouth, its trunk held aside; a grown one kicks mud loose, scoops it and throws it over its back.

    python tools/elephant_scenes_calf_mud.py puzzle|kneel|mud <folder> [--stills [t,t,...]] [--black] [cow|tusker]
    python tools/elephant_scenes_calf_mud.py measure          the fault hunter's numbers
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import elephant_trunk_scenes as ets  # noqa: E402
import hunt_film as hf  # noqa: E402
import water_spray as ws  # noqa: E402
from african_elephant_anims import ElephantRig  # noqa: E402
from elephant_trunk_scenes import AWAY, BONES, box, bump, keyed, smooth  # noqa: E402
from model_parts import mat_vec, transpose, unit, vadd, vlen, vsub  # noqa: E402

CALF = 'african_elephant_calf'
_made = {}


def elephant(form):
    if form not in _made:
        _made[form] = Puppet(form)
    return _made[form]


def bull(p, on_head=False):
    """A place on the calf (its own pixels) as the scene keys write it, for the bull (Elephant.fit undoes it)."""
    el = elephant(CALF)
    a = el.piv['trunk_1']
    return [p[0] / el.big, 54.2 + (p[1] - a[1]) / el.big if on_head else p[1] / el.high, (p[2] - a[2]) / el.big - 52.2]


class Puppet(ets.Elephant):
    """An elephant whose whole body plays: its feet stand where a scene says, and its trunk may hang as a rope."""

    def __init__(self, form):
        super().__init__(form)
        self.rig = ElephantRig(self.raw)

    def pose(self, scene, t):
        if not hasattr(scene, 'rope'):
            return super().pose(scene, t)
        pose = self.body(scene, t)
        R, T = self.frame(pose, 'head')
        inv = transpose(R)
        laid = self.trunk.lay(through([mat_vec(inv, vsub(p, T)) for p in scene.rope(self, t)]))
        for b in BONES:
            pose[b] = (tuple(laid[b]['rotation']), tuple(laid[b]['position']), (1, 1, 1))
        return pose


def through(ps, n=6):
    """A smooth line of fine points through a rope's joints."""
    out = [list(ps[0])]
    for i in range(len(ps) - 1):
        a, b, c, d = ps[max(0, i - 1)], ps[i], ps[i + 1], ps[min(len(ps) - 1, i + 2)]
        for k in range(1, n + 1):
            u = k / n
            out.append([.5 * (2 * b[j] + (c[j] - a[j]) * u + (2 * a[j] - 5 * b[j] + 4 * c[j] - d[j]) * u * u
                              + (3 * b[j] - a[j] - 3 * c[j] + d[j]) * u ** 3) for j in range(3)])
    return out


def unrolled(pose, scene, t):
    """The pose with every trunk angle within half a turn of the moment before (a clip goes from angle to angle, never the short way round)."""
    out, was = pose(scene, t), scene.__dict__.get('_was')
    if was and t > was[0]:
        for b in BONES:
            x, y, z = out[b][0]
            ways = [(x, y, z), (x + 180, 180 - y, z + 180)]          # (the same turn, said two ways)
            ways = [tuple(a + 360 * round((o - a) / 360) for a, o in zip(w, was[1][b][0])) for w in ways]
            out[b] = (min(ways, key=lambda w: sum(abs(a - o) for a, o in zip(w, was[1][b][0]))), *out[b][1:])
    scene._was = (t, out)
    return out


class Whole:
    """A scene of the whole body. moves(t): what is added to the idle, bone by bone; feet(t): {leg: (dx, dy, dz, toe down)}
    off where it stands; hips(t): how far the hind end goes down and back (the body is hung from it)."""
    FORM = CALF

    def hips(self, t):
        return 0.0, 0.0

    def feet(self, t):
        return {}

    def head(self, t):
        t = round(t, 6)
        seen = self.__dict__.setdefault('_heads', {})
        if t in seen:
            return seen[t]
        el = elephant(self.FORM)
        rig, idle = el.rig, el.idle.pose(t % el.idle.length)
        p = {b: {'rotation': list(v[0]), 'position': list(v[1])} for b, v in idle.items()}
        for b, chans in self.moves(t).items():
            q = p.setdefault(b, {'rotation': [0, 0, 0], 'position': [0, 0, 0]})
            for c, v in zip(('rotation', 'position'), chans):
                q[c] = [a + d for a, d in zip(q[c], v)]
        down, back = self.hips(t)
        turn = p['body']['rotation'][0]
        if abs(turn) > 1e-6:                               # pitched, the body turns about its hind legs' tops, not its middle
            hip, pv = rig.legs['bl']['p0'], rig.piv['body']
            y, z, a = hip[1] - pv[1], hip[2] - pv[2], math.radians(turn)
            m = mat_vec(ets.euler([turn, 0, 0]), [0, y, z])
            p['body']['position'] = [p['body']['position'][0], p['body']['position'][1] + y - m[1], p['body']['position'][2] + z - m[2]]
        p['body']['position'][1] -= down
        p['body']['position'][2] += back
        mats, feet = rig.body_world(p), self.feet(t)
        for tag in ('fl', 'fr', 'bl', 'br'):
            f = feet.get(tag, (0, 0, 0, 0))
            rig.solve_leg(p, tag, vadd(rig.legs[tag]['p2'], f[:3]), f[3], mats)
        out = {}
        for b, q in p.items():
            was = idle.get(b, ((0, 0, 0), (0, 0, 0)))
            d = [[a - c for a, c in zip(q.get(ch, (0, 0, 0)), was[i])] for i, ch in enumerate(('rotation', 'position'))]
            if any(abs(v) > 1e-9 for ch in d for v in ch):
                out[b] = tuple(tuple(ch) for ch in d)
        seen[t] = out
        return out


def track(*keys):
    return lambda t: keyed(keys, t)


def lids(shut, k):
    """k: how far a whole blink goes (each form's own, as its idle's)."""
    return {'lid_l': ((0, 0, 0), (0, -k * shut, 0)), 'lid_r': ((0, 0, 0), (0, -k * shut, 0))}


CALF_LID = 1.75


# --- "what is this thing on my face?" -----------------------------------------------------------------------------------
class Puzzle(Whole):
    """It looks down at it. It rolls its head and the thing goes round and round after it, and goes on when the head stops.
    Then its own foot is on it: it wants to look up and cannot. One pull, a harder pull, the foot comes off, and it goes
    over backward half a step and shakes its head at it."""
    length, zoom, look = 10.4, 1.0, ([0, 18, -8], [12, 21, 26])
    STEP, FREE = 5.55, 7.62
    ROUND = 1.02                                           # seconds a turn
    FOOT = (3.2, 0.0, -8.9)                                # where the right forefoot comes down, off its own place
    down = staticmethod(track((.25, 0), (.95, 1), (1.45, 1), (2.0, .25), (4.1, .25), (4.55, 1.0), (5.0, .75), (5.5, .8), (5.95, .95), (6.2, .82), (6.42, .92),
                              (6.75, 1.0), (7.3, .95), (7.6, .92), (7.86, -.62), (8.35, .15), (9.1, .1), (9.7, 0)))
    whirl = staticmethod(track((1.35, 0), (2.2, 1), (3.55, 1), (4.05, 0)))
    pull = staticmethod(track((5.95, 0), (6.18, .55), (6.45, .15), (6.75, .2), (7.3, 1), (7.62, 1.05), (7.95, 1.5), (8.5, 0)))
    tilt = staticmethod(track((.5, 0), (1.0, -7), (1.5, -7), (1.9, 0), (4.1, 0), (4.5, 11), (5.2, 11), (5.6, 0), (6.4, 0), (6.6, -8), (6.85, -8), (7.1, 0)))
    ears = staticmethod(track((.3, 0), (.8, 9), (1.5, 9), (2.1, 2), (4.0, 2), (4.4, 12), (5.6, 8), (6.05, 8), (6.2, 26), (6.7, 17), (7.3, 24), (7.7, 34), (8.4, 6), (9.5, 0)))

    def moves(self, t):
        turn = 2 * math.pi * (t - 1.35) / self.ROUND
        w, d, u, tilt, e = self.whirl(t), self.down(t), self.pull(t), self.tilt(t), self.ears(t)
        side, nod = w * math.sin(turn), w * math.cos(turn)
        shake = math.sin((t - 8.65) * 2 * math.pi * 2.8) * bump(t, 8.6, 9.75)
        strain = math.sin(t * 38) * 1.1 * smooth((t - 6.95) / .3) * (1 - smooth((t - 7.55) / .08))
        shut = max(bump(t, 1.0, 1.25), bump(t, 4.7, 4.95), bump(t, 6.12, 6.4), smooth((t - 7.0) / .2) * (1 - smooth((t - 7.66) / .1)) * .75,
                   smooth((t - 8.55) / .12) * (1 - smooth((t - 9.6) / .2)) * .85)
        loose = .1 + .9 * smooth((t - self.FREE) / .12)                          # caught, it pulls low and backward; free, it goes up
        flop = 5 * math.sin(turn - .9) * w
        return {'body': ((-3.2 * u * loose, 0, -2.2 * side + 1.2 * shake), (-.9 * side, 0, 0)), 'chest': ((2.2 * d - 2 * u * loose, 1.5 * side, 0),),
                'neck': ((8 * d + 6 * nod - 5 * u, 11 * side + 7 * shake, 0),),
                'head': ((15 * d + 10 * nod - 7 * u + strain, 15 * side + 11 * shake, 9 * side + tilt + 7 * shake),),
                'jaw': ((5 * bump(t, 6.1, 6.6) + 12 * bump(t, 7.6, 8.3), 0, 0),),
                'ear_l': ((0, e + flop + 17 * shake, 0),), 'ear_r': ((0, -e + flop + 17 * shake, 0),),
                'tail_1': ((-14 * u, 9 * side, 0),), 'tail_2': ((-9 * u, 0, 8 * side),), **lids(shut, CALF_LID)}

    def hips(self, t):
        u = self.pull(t)
        return 1.5 * u + .25 * abs(self.whirl(t)), 1.7 * u

    def feet(self, t):
        out = {}
        a, b = self.STEP - .5, self.STEP
        x, _, z = self.FOOT
        if t > a:
            go, back = smooth((t - a) / (b - a)), smooth((t - self.FREE) / .42)
            f = go * (1 - back)
            up = 3.6 * math.sin(math.pi * min(1, (t - a) / (b - a))) + 2.3 * go * (1 - back) + 4.5 * math.sin(math.pi * max(0, min(1, (t - self.FREE) / .42)))
            out['fr'] = (x * f, up, z * f, 12 * math.sin(math.pi * min(1, (t - a) / (b - a))) - 5 * f)
        slip = smooth((t - 7.12) / .12) * (1 - smooth((t - 7.42) / .2))                 # it pulls so hard that a hind foot slips
        if slip:
            out['bl'] = (0, .15 * slip, -2.6 * slip, 0)
        # thrown back, its hind feet and the other forefoot catch it with half a step, and come home while it shakes itself
        for tag, s, home in (('bl', 7.72, 9.05), ('fl', 7.9, 9.3), ('br', 8.02, 9.55)):
            go, back = smooth((t - s) / .3), smooth((t - home) / .4)
            if 0 < go and back < 1:
                lift = 2.4 * (math.sin(math.pi * go) if go < 1 else math.sin(math.pi * back) * .7)
                out[tag] = (0, lift, 3.4 * go * (1 - back), 0)
        return out

    # the trunk: a rope of seven pieces, hardly a muscle in it yet, hanging from the face
    HEAVY, DT, FAST = 235.0, 1 / 240, .5                   # FAST: pixels a step

    def whole(self, t):
        """For the game's clip: its trunk and all."""
        return unrolled(elephant(self.FORM).pose, self, t)

    def rope(self, el, t):
        if not hasattr(self, '_rope'):
            self._rope = self._swing(el)
        f = min(max(0.0, t) / self.DT, len(self._rope) - 1.001)
        i = int(f)
        return [[a + (b - a) * (f - i) for a, b in zip(p, q)] for p, q in zip(self._rope[i], self._rope[i + 1])]

    def _swing(self, el):
        rest, L = el.trunk.piv + [el.trunk.end], el.trunk.len
        n = int(self.length / self.DT) + 2
        coarse = [el.body(self, k / 60) for k in range(int(self.length * 60) + 3)]
        frames = [(el.frame(p, 'head'), [el.frame(p, f'leg_{s}_foot') for s in ('fl', 'fr')]) for p in coarse]

        def seen(k, what):
            at = k * self.DT * 60
            i = min(len(frames) - 2, int(at))
            f = at - i

            def of(fr):
                (R, T), feet = fr
                return [vadd(mat_vec(R, q), T) for q in what] if what is not None else [vadd(mat_vec(FR, el.piv[f'leg_{s}_foot']), FT) for (FR, FT), s in zip(feet, ('fl', 'fr'))]
            return [[a + (b - a) * min(1, f) for a, b in zip(p, q)] for p, q in zip(of(frames[i]), of(frames[i + 1]))]
        idle = []                                          # the trunk as its idle has it, for the beginning and the end
        for p in coarse:
            pts = [vadd(mat_vec(el.frame(p, b)[0], el.piv[b]), el.frame(p, b)[1]) for b in BONES]
            idle.append(pts + [el.tip(p)])
        now = [list(p) for p in idle[0]]
        was, out = [list(p) for p in now], [[list(p) for p in now]]
        foot0 = el.rig.legs['fr']['p2']
        toes = [foot0[0] + self.FOOT[0], 0, foot0[2] + self.FOOT[2]]
        pin6, under = vadd(toes, [-1.7, 1.3, -3.0]), vadd(toes, [-3.7, 1.4, -1.6])     # its end lies under the toes and sticks out beside them
        for k in range(1, n):
            t = k * self.DT
            hang = seen(k, rest)
            ease = max(1 - smooth((t - 1.0) / .7), smooth((t - 9.2) / 1.0))     # the idle's own trunk, before and after
            held = self.STEP - .06 < t < self.FREE + .03
            come = smooth((t - 4.75) / .6) * (t < self.STEP)
            nxt = []
            for i, (p, q) in enumerate(zip(now, was)):
                v = [(a - b) * .9972 for a, b in zip(p, q)]
                v[1] -= self.HEAVY * self.DT ** 2
                nxt.append(vadd(p, v))
            was, now = now, nxt
            for i in range(2, 8):                          # what little hold it has of it: more by the face
                f = .010 / i
                now[i] = [a + (b - a) * f for a, b in zip(now[i], hang[i])]
            if come:
                f = .10 * come
                now[7] = [a + (b - a) * f for a, b in zip(now[7], under)]
                now[6] = [a + (b - a) * f * .6 for a, b in zip(now[6], pin6)]
            legs = seen(k, None)
            taut = 1 - .24 * smooth((t - 6.0) / 1.2) if held else 1.0          # caught, it pulls itself short
            if not held:
                caught = [list(now[6]), list(now[7])]
            for _ in range(14):
                now[0], now[1] = list(hang[0]), [a + (b - a) * (.03 if held else .35) for a, b in zip(now[1], hang[1])]
                if held:
                    press = smooth((t - self.STEP + .06) / .14)            # the foot presses it into its place, it does not snap there
                    now[6], now[7] = ([a + (b - a) * press for a, b in zip(c, d)] for c, d in zip(caught, (pin6, under)))
                for i in range(6 if held else 7):
                    d = vsub(now[i + 1], now[i])
                    far = vlen(d) or 1e-6
                    a, b = (0, 1) if i == 0 else (1, 0) if i == 5 and held else (.5, .5)
                    g = (far - L[i] * taut) / far
                    now[i] = vadd(now[i], [c * g * a for c in d])
                    now[i + 1] = vsub(now[i + 1], [c * g * b for c in d])
                for i in range(1, 6 if held else 7):       # it bends as a hose, never at one joint
                    m = [(a + b) / 2 for a, b in zip(now[i - 1], now[i + 1])]
                    off = vsub(now[i], m)
                    o, most = vlen(off), .24 * L[min(6, i)]
                    if o > most:
                        c = [(1 - most / o) * v for v in off]
                        now[i] = vsub(now[i], [v * .5 for v in c])
                        for j in (i - 1, i + 1):
                            if j and not (held and j > 5):
                                now[j] = vadd(now[j], [v * .25 for v in c])
                for i in range(2, 6 if held else 8):
                    now[i][1] = max(now[i][1], 1.9 if i < 7 else 1.2)
                    chin = vadd(hang[2], [0, 0, 0])
                    if now[i][1] > chin[1] - 5 and now[i][2] > chin[2] + 1.6:
                        push = min(.02, now[i][2] - chin[2] - 1.6)      # not into its own throat, eased out without a kick
                        now[i][2] -= push
                        was[i][2] -= push
                    for li, leg in enumerate(legs):
                        if li == 1 and i > 5 and t > self.STEP - .25 and t < self.FREE + .35:
                            continue
                        dx, dz = now[i][0] - leg[0], now[i][2] - leg[2]
                        r = math.hypot(dx, dz) or 1e-6
                        if r < 5.6 and now[i][1] < 14:
                            now[i][0] += dx / r * (5.6 - r) * .5
                            now[i][2] += dz / r * (5.6 - r) * .5
            for i in range(2, 8):                          # let go, it pings; it does not vanish and turn up elsewhere
                d = vsub(now[i], was[i])
                if vlen(d) > self.FAST:
                    now[i] = vadd(was[i], [c * self.FAST / vlen(d) for c in d])
            if ease > 0:
                i0 = min(len(idle) - 1, int(t * 60))
                now = [[a + (b - a) * (ease if t < 3 else ease ** 3 * .25 + (ease >= 1)) for a, b in zip(p, q)] for p, q in zip(now, idle[i0])]
            out.append([list(p) for p in now])
        return out

    def props(self, el):
        return []


# --- the baby drink ------------------------------------------------------------------------------------------------------
BANK, TOP = -12.5, -1.8                                    # where the ground ends and how far under it the water lies (calf pixels)


EAR = 30                                                   # bowed, its ears swing off its forelegs


class Kneel(Whole):
    """It tries as its mother does: the tip in the water, up it comes, and all that is in it dribbles out. So it goes down in
    front, one knee and then the other, its rump in the air, throws the trunk aside and puts its whole mouth in."""
    length, zoom, look = 11.2, 1.0, ([0, 14, -12], [12, 20, 26])
    LAP = (5.0, 8.7)
    low = staticmethod(track((2.75, 0), (3.45, .45), (3.7, .5), (4.5, 1), (6.35, 1), (6.75, .84), (7.2, .84), (7.6, 1), (8.95, 1), (9.7, .42), (9.85, .38), (10.4, 0)))
    knee_l = staticmethod(track((2.8, 0), (3.5, 1), (9.3, 1), (9.95, 0)))
    knee_r = staticmethod(track((3.55, 0), (4.3, 1), (8.95, 1), (9.55, 0)))
    dip = staticmethod(track((.15, 0), (.8, 1), (1.45, 1), (2.0, -.3), (2.5, -.15), (2.9, .3), (3.5, 0)))
    mouth_in = staticmethod(track((3.9, 0), (4.95, 1), (6.35, 1), (6.75, -.05), (7.2, 0), (7.6, 1), (8.55, 1), (9.2, -.12), (9.7, 0)))
    GULPS = (5.1, 5.7, 7.65, 8.15)
    DROPS = ((6.5, 7.45, 45), (8.85, 9.7, 35), (9.95, 10.75, 90))       # it runs from its chin when it looks up, and flies as it shakes
    # while it drinks the trunk lies limp on the water, out to its left; the water moves it a little, and when the
    # head comes up its end stays lying there
    aim = [(0.00, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0]),
           (0.80, [0, -5.0, -61, -4, 0, 0, -1, -.2, .9, .35, 1, 0]),
           (1.45, [0, -5.0, -60, 3, 0, 0, -1, -.2, .9, .35, 1, 0]),
           (2.10, [3, 17, -70, -62, .1, 0, -1, -.7, 1.0, .4, 1, 0]),
           (2.70, [5, 23, -68, -30, .2, 0, -1, -.7, 1.0, .4, 1, 1]),
           (4.30, [24, -1.2, -71, -94, .7, 1, -.1, -.45, 1.0, .5, 1, 0]),
           (5.30, [25, -.6, -69, -98, .9, 1, -.1, -.45, 1.0, .5, 1, 0]),
           (6.30, [24, -1.4, -72, -92, .6, 1, -.1, -.45, 1.0, .5, 1, 0]),
           (6.95, [23, -1.0, -73, -96, .7, .7, -.5, -.7, 1.0, .5, 1, 0]),
           (7.70, [25, -.6, -70, -98, .9, 1, -.1, -.45, 1.0, .5, 1, 0]),
           (8.80, [24, -1.4, -72, -92, .6, 1, -.1, -.45, 1.0, .5, 1, 0]),
           (9.95, [8, 22, -62, -10, .1, .1, -1, -.6, 1.0, .5, 1, 1]),
           (10.8, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0])]

    WATER = TOP
    # for the game: its lip (on the head, the bull's pixels), when that is at the water and when the trunk is, and when it drips (from, to, drops a second)
    MORE = {'lip': [0, 40.8, -51.1], 'laps': [[5.0, 6.5], [7.5, 8.7]], 'floats': [4.5, 9.0], 'sucks': [.6, 1.6], 'drips': DROPS}

    def moves(self, t):
        k, d, m = self.low(t), self.dip(t), self.mouth_in(t)
        gulp = sum(bump(t, g, g + .5) for g in self.GULPS)
        look = keyed([(1.5, 0), (2.0, 1), (2.65, 1), (3.1, 0)], t)              # at the dribbling thing
        shake = math.sin((t - 9.95) * 2 * math.pi * 3.2) * bump(t, 9.8, 10.95)
        flap = bump(t, 5.3, 6.2) + bump(t, 6.5, 7.4) + bump(t, 7.8, 8.6)
        ear = 8 * d + 12 * look + 9 * flap + 4 * k
        shut = max(bump(t, .6, .85), bump(t, 2.3, 2.5), .7 * m if m > 0 else 0, .85 * bump(t, 9.9, 10.8))
        wag = math.sin(t * 5.2) * k
        rock = keyed([(3.1, 0), (3.55, 1), (4.1, -.6), (4.6, 0), (9.0, 0), (9.4, -.8), (9.95, 0)], t)
        sway = math.sin(t * 3.1) * k                                            # its rump goes from side to side all the while
        return {'body': ((34 * k + 1.4 * gulp, 0, 2.6 * rock + 1.8 * sway + 1.5 * shake), (-.8 * rock, 0, 0)), 'chest': ((6 * k, 0, 0),), 'hips': ((-14 * k, 0, 1.5 * wag),),
                'neck': ((7 * d + 4 * m + 1.5 * gulp - 12 * (k - m if k > m else 0), 7 * shake, 0),),
                'head': ((9 * d - 12 * m + 3 * gulp + 4 * look - 22 * (k - m if k > m else 0), 6 * look + 17 * shake, -8 * look - 7 * m + 11 * shake),),
                'jaw': ((13 * max(m, .0) + 9 * gulp + 5 * bump(t, 6.6, 7.3), 0, 0),), 'tongue': ((5 * m, 0, 0),),
                'ear_l': ((EAR * k, ear + 24 * shake, 0),), 'ear_r': ((EAR * k, -ear + 24 * shake, 0),),
                'tail_1': ((-18 * k, 0, 10 * wag),), 'tail_2': ((-10 * k, 0, 13 * wag),), **lids(shut, CALF_LID)}

    def hips(self, t):
        k = self.low(t)
        return 2.0 * k, -3.0 * k

    def feet(self, t):
        out = {}
        for tag, k in (('fl', self.knee_l(t)), ('fr', self.knee_r(t))):
            s = 1 if tag == 'fl' else -1
            out[tag] = (s * .6 * k, 3.0 * k + 1.2 * math.sin(math.pi * k), 4.6 * k, 64 * k)
        return out

    def hard(self, t):
        """What it got: it all dribbles out again."""
        return .09 * smooth((t - 1.5) / .1) * (1 - smooth((t - 2.6) / .5))

    def swell(self, t, i):
        return 0.0

    def props(self, el):
        nozzle = ws.trunk_nozzle(el, self, self.hard)
        water = ws.Water(self.length, nozzle, lambda x, z: TOP if z < BANK else 0.0, speed=60.0, most=(260, 10))

        def pool(t):
            out = [box([0, TOP - 1, BANK - 45], (75, 1.0, 45)), box([0, -3.0, BANK + 50.5], (75, 3.0, 50.5))]
            R, T = el.frame(el.body(self, t), 'jaw')
            at = vadd(mat_vec(R, [0, 15.6, -21]), T)
            for i in range(3):                             # rings from its lips, and from the trunk's try
                f = (t * .9 + i / 3) % 1
                if self.LAP[0] < t < self.LAP[1] and not 6.5 < t < 7.4:
                    spot = [at[0], TOP + .05, at[2]]
                elif .8 < t < 2.9:
                    spot = [0, TOP + .05, -26]
                else:
                    spot = AWAY
                out.append(box(spot, (2.2 + 7 * f, .05 + .01 * i, 2.2 + 7 * f)))
            pose = el.pose(self, t)                        # and slow ones from the trunk lying there
            F, G = el.frame(pose, 'trunk_6')
            for i, q in enumerate((el.tip(pose), vadd(mat_vec(F, el.piv['trunk_6']), G))):
                f = (t * .55 + i * .5) % 1
                wet = 4.3 < t < 9.2 and q[1] < 1.2
                out.append(box([q[0], TOP + .04, q[2]], (2.0 + 3.6 * f, .04 + .01 * i, 2.0 + 3.6 * f)) if wet else box(AWAY, 0))
            return out
        return [hf.Actor('prop:4f8fc0,b08d58,79b4da,6ba9d3,5f9fcb,6ba9d3,5f9fcb', pool)] + water.actors() + [chin_drops(el, self)]


def chin_drops(el, scene):
    """What runs and flies from its wet chin."""
    import random
    r, born = random.Random(3), []
    lip = lambda t: (lambda f: vadd(mat_vec(f[0], [0, 15.6, -21]), f[1]))(el.frame(el.body(scene, t), 'jaw'))
    for a, b, rate in scene.DROPS:
        for i in range(int((b - a) * rate)):
            t = a + (i + r.random()) / rate
            p, q = lip(t), lip(t + 1 / 60)
            born.append((t, vadd(p, [r.uniform(-1.6, 1.6), 0, r.uniform(-1, 1.5)]), [(d - c) * 60 * .8 + r.gauss(0, 7) for c, d in zip(p, q)], r.uniform(.22, .52)))

    def at(t):
        out = []
        for t0, p, v, h in born:
            f = t - t0
            y = p[1] + v[1] * f - 118 * f * f
            out.append(box([p[0] + v[0] * f, y, p[2] + v[2] * f], (h, h * 1.3, h)) if f > 0 and y > TOP else box(AWAY, 0))
        return out
    return hf.Actor('prop:' + ','.join(('8fd0ea', '79b4da', 'b5e3f3')[i % 3] for i in range(len(born))), at)      # (a colour for every box)


# --- the mud bath ---------------------------------------------------------------------------------------------------------
class Mud(ws.Water):
    """Water's heavier brother: clods and spatter, no mist; it does not bounce, it sticks."""

    def blow(self, live, debt, t, at, way, hard, carried):
        r = self.r
        side = unit(ets.cross(way, [0, 1, 0]) if abs(way[1]) < .97 else [1, 0, 0])
        up = ets.cross(side, way)
        for kind, rate, spread, sizes, pace in ((0, 480, .15, (.7, 2.6), (.5, 1.04)), (1, 900, .26, (.25, .9), (.4, 1.12))):
            debt[kind] += rate * hard * ws.STEP
            while debt[kind] >= 1:
                debt[kind] -= 1
                d = unit([w + s * r.gauss(0, spread) + u * r.gauss(0, spread) for w, s, u in zip(way, side, up)])
                v = self.speed * (.5 + .5 * hard) * r.uniform(*pace)
                live.append({'p': vadd(at, [r.gauss(0, 1.3) for _ in range(3)]), 'v': [c * v + m * .5 for c, m in zip(d, carried)],
                             'h': sizes[0] + (sizes[1] - sizes[0]) * r.random() ** 2, 'kind': kind, 'age': 0.0, 'life': 3.0, 'tear': r.uniform(.2, .6)})


def _mud_shape(model, look):
    if '+mud' in look:                                     # the coat with the game's own mud mask on it (client/MudCoatLayer)
        import base64
        import io
        from PIL import Image, ImageChops
        coat, step = look.split('+mud')
        folder = ets.GEO.parent.parent / 'textures/entity'
        im, mask = Image.open(folder / f'{coat}.png').convert('RGBA'), Image.open(folder / f'{coat}_mud_{step}.png').convert('RGBA')
        tint = ImageChops.multiply(mask, Image.new('RGBA', mask.size, MUD_TINT))
        buf = io.BytesIO()
        Image.alpha_composite(im, tint).save(buf, 'PNG')
        out = _shape_before(model, coat)
        out['tex'] = 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode()
        return out
    if not model.startswith('mud:'):
        return _shape_before(model, look)
    tones, ws.TONES = ws.TONES, [('8a6a4a', '6b4f36', '4a3524'), ('7a5b3e', '5d432d', '3f2c1d'), ('97775a', '785a41', '55402d')]
    try:
        out = _shape_before('water:' + model[4:], look)
    finally:
        ws.TONES = tones
    out['glow'] = 0
    return out


MUD_TINT = (134, 100, 70, 255)
_shape_before = hf._shape
hf._shape = _mud_shape


class MudBath(Whole):
    """It kicks the mud loose with a forefoot, scoops a trunkful, and throws it over one shoulder; again, over the other; then
    it stands there muddy and thoroughly pleased."""
    FORM = 'african_elephant'
    length, zoom, look = 11.4, .86, ([0, 48, -20], [12, 58, 66])
    STUFF, speed, tight = 'mud', 158.0, 1.0
    COATS = ((0, None), (4.7, 1), (4.95, 2), (5.25, 3), (7.6, 4), (7.85, 5), (8.15, 6))   # it lands and stays
    KICKS = ((.7, 1.35), (1.45, 2.1))
    MORE = {'carries': [[3.2, 4.35], [6.05, 7.25]]}        # the lump in its trunk's tip
    FLING = ((4.22, 4.52), (7.12, 7.42))
    aim = [(0.00, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0]),
           (0.90, [0, 13, -72, -20, 0, 0, -1, -.5, 1.0, .5, 1, 0]),
           (2.00, [0, 12, -73, -20, 0, 0, -1, -.5, 1.0, .5, 1, 0]),
           (2.75, [0, 2.0, -70, 12, 0, 0, -1, -.35, .95, .4, 1, 0]),
           (3.20, [0, 3.0, -58, 70, 0, 0, -1, -.3, .95, .35, 1, 0]),
           (3.50, [2, 9, -58, 118, 0, 0, -1, -.5, .95, .35, 1, 0]),
           (3.84, [1, 62, -96, -70, 0, 0, -1, .1, 1.0, .5, 1, 1]),            # up in front of the tusks, then over
           (4.20, [13, 83, -60, -226, .25, .1, -.2, -1, 1.1, .5, 1, 1]),
           (4.50, [16, 82, -55, -250, .3, .1, -.2, -1, 1.1, .5, 1, 1]),
           (5.55, [0, 2.0, -70, 12, 0, 0, -1, -.35, .95, .4, 1, 0]),
           (6.05, [0, 3.0, -58, 70, 0, 0, -1, -.3, .95, .35, 1, 0]),
           (6.38, [-2, 9, -58, 118, 0, 0, -1, -.5, .95, .35, 1, 0]),
           (6.73, [-1, 62, -96, -70, 0, 0, -1, .1, 1.0, .5, 1, 1]),
           (7.10, [-13, 83, -60, -226, -.25, -.1, -.2, -1, 1.1, .5, 1, 1]),
           (7.40, [-16, 82, -55, -250, -.3, -.1, -.2, -1, 1.1, .5, 1, 1]),
           (8.45, [0, 24, -84, -50, 0, 0, -1, -.6, 1.0, .5, 1, 1]),
           (9.40, [0, 17, -66, 55, 0, 0, -1, -.6, 1.0, .5, 1, 1]),              # a lazy curl in and out, between its tusks
           (10.2, [0, 20, -78, -40, 0, 0, -1, -.6, 1.0, .5, 1, 1]),
           (11.0, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0])]
    dip = staticmethod(track((.2, 0), (.9, .8), (2.0, .8), (2.8, 1.3), (3.45, 1.2), (4.0, 0), (4.6, 0), (5.5, 1.3), (6.3, 1.2), (6.9, 0), (7.6, 0)))
    up = staticmethod(track((3.5, 0), (4.05, 1), (4.45, 1), (5.2, 0), (6.4, 0), (6.95, 1), (7.4, 1), (8.4, 0)))
    side = staticmethod(track((3.4, 0), (4.1, 1), (4.5, 1), (5.2, 0), (6.3, 0), (7.0, -1), (7.4, -1), (8.2, 0)))
    lean = staticmethod(track((.35, 0), (.7, 1), (2.1, 1), (2.6, 0)))

    def moves(self, t):
        d, u, s, l = self.dip(t), self.up(t), self.side(t), self.lean(t)
        kick = sum(bump(t, *k) for k in self.KICKS)
        heave = bump(t, 3.55, 4.4) + bump(t, 6.45, 7.3)
        shake = math.sin((t - 8.6) * 2 * math.pi * 2.6) * bump(t, 8.5, 9.8)
        flap = bump(t, 4.3, 5.2) + bump(t, 7.2, 8.1) + bump(t, 9.0, 10.0) + bump(t, 10.1, 11.1)
        sway = math.sin((t - 8.2) * 2 * math.pi / 1.7) * smooth((t - 8.2) / .5) * (1 - smooth((t - 10.6) / .7))
        bliss = smooth((t - 7.3) / .4) * (1 - smooth((t - 10.6) / .5))
        shut = max(bump(t, 2.5, 2.8), smooth((t - 3.95) / .1) * (1 - smooth((t - 4.7) / .2)) * .85, .75 * bliss)
        ear = 14 * d + 8 * u + 15 * flap
        return {'body': ((-1.2 * heave, 0, -2.0 * l + 2.2 * sway), (1.6 * l + 1.3 * sway, 0, 0)), 'chest': ((1.2 * d - 2.2 * heave, 0, 0),),
                'neck': ((6 * d - 6 * u, 4 * s, 0),), 'head': ((7 * d - 9 * u - 1.5 * kick, 5 * s + 5 * shake - 3 * sway, 4 * s + 4 * shake - 5 * sway),),
                'jaw': ((9 * u + 6 * bliss, 0, 0),), 'ear_l': ((0, ear + 13 * shake, 0),), 'ear_r': ((0, -ear + 13 * shake, 0),),
                'tail_1': ((0, 0, 9 * math.sin(t * 4) * bliss),), 'tail_2': ((0, 0, 11 * math.sin(t * 4 - .6) * bliss),), **lids(shut, 3.7)}

    def feet(self, t):
        for a, b in self.KICKS:                            # lifted back, then swept forward through the mud
            if a < t < b:
                f = (t - a) / (b - a)
                z = keyed([(0, 0), (.38, 5.5), (.72, -9), (1, 0)], f)
                y = keyed([(0, 0), (.3, 5), (.5, .8), (.72, 4.5), (1, 0)], f)
                return {'fr': (0, y, z, keyed([(0, 0), (.35, 26), (.6, 6), (.8, -10), (1, 0)], f))}
        return {}

    def hard(self, t):
        return max(smooth((t - a) / .05) * (1 - smooth((t - b + .12) / .12)) for a, b in self.FLING)

    def swell(self, t, i):
        return 0.0

    def props(self, el):
        throw = ws.trunk_nozzle(el, self, self.hard)
        fr = el.rig.legs['fr']['p2']

        def kicked(t):
            for a, b in ((2.95, 3.3), (5.8, 6.12)):        # the trunk's tip digs in and it slops up around it
                if a < t < b:
                    return el.tip(el.pose(self, round(t * 30) / 30)), unit([0, 1, .5]), .3
            f = self.feet(t).get('fr', (0, 0, 0, 0))
            on = max(smooth((t - a - .3) / .03) * (1 - smooth((t - a - .42) / .08)) for a, _ in self.KICKS)
            return [fr[0], 1.5, fr[2] + f[2] - 7], unit([0, .62, -1]), on * .8
        top = ws.back_height(el)

        def puddle(t):
            out = [box([0, .1, -46], (34, .12, 34)), box([4, .16, -50], (24, .14, 23)), box([-7, .2, -56], (13, .16, 12))]
            tip = el.tip(el.pose(self, t))
            for a, b in ((3.12, self.FLING[0][0] + .12), (5.98, self.FLING[1][0] + .12)):
                if a < t < b:                              # the scoop it carries, in the curl of the tip
                    g = min(1, (t - a) / .3)
                    out += [box(vadd(tip, [0, .6, 0]), (3.9 * g, 3.3 * g, 3.6 * g))]
                    break
            else:
                out.append(box(AWAY, 0))
            return out
        flung = Mud(self.length, throw, top, speed=self.speed, most=(560, 1))
        kick = Mud(self.length, kicked, lambda x, z: 0.0, speed=75.0, seed=9, most=(200, 1))
        out = [hf.Actor('prop:6b4f36,5d432d,4a3524,6b4f36', puddle)]
        for m in (flung, kick):
            a = m.actors()[0]
            out.append(hf.Actor('mud' + a.model[5:], a.boxes_at))
        return out


GAME = {'trunk_puzzle': Puzzle, 'kneel_drink': Kneel, 'mud_bath': MudBath}
SCENES = {'puzzle': Puzzle, 'kneel': Kneel, 'mud': MudBath}


def cast(name, form=None):
    scene = SCENES[name]()
    if form:
        scene.FORM = form
    el = elephant(scene.FORM)
    coats = getattr(scene, 'COATS', ((0, None),))          # (from when, which mud mask): one body, drawn in the coat it has now

    def wearing(i):
        until = coats[i + 1][0] if i + 1 < len(coats) else 1e9

        def at(t):
            on = coats[i][0] <= t < until or i == 0 and t < 0
            return [(b, c if on else [AWAY] * 8, col) for b, c, col in el.animal.model.posed(el.pose(scene, t))]
        return at
    return el, scene, [hf.Actor(scene.FORM, wearing(i), scene.FORM + (f'+mud{m}' if m else '')) for i, (_, m) in enumerate(coats)] + scene.props(el)


def measure():
    for name, S in ((n, SCENES[n]) for n in (sys.argv[2:] or SCENES)):
        scene = S()
        el = elephant(scene.FORM)
        low = (9, '')
        bends, slides, at = (0, 0), (0, ''), {}
        for k in range(int(scene.length * 30) + 1):
            t = k / 30
            pose = el.pose(scene, t)
            for b in BONES:
                R, T = el.frame(pose, b)
                p = vadd(mat_vec(R, el.piv[b]), T)
                low = min(low, (round(p[1], 2), f'{b} {t:.2f}'))
            bends = max(bends, (max(el.trunk.bends({b: {'rotation': pose[b][0]} for b in BONES})[1:]), round(t, 2)))
            feet = scene.feet(t)
            for tag in ('fl', 'fr', 'bl', 'br'):
                n = f'leg_{tag}_foot'
                R, T = el.frame(pose, n)
                p, f = vadd(mat_vec(R, el.piv[n]), T), feet.get(tag, (0, 0, 0, 0))
                miss = vlen(vsub(p, vadd(el.piv[n], f[:3])))
                slides = max(slides, (round(miss, 2), f'{tag} {t:.2f}'))
            if name == 'kneel' and scene.LAP[0] <= t <= scene.LAP[1]:
                R, T = el.frame(pose, 'jaw')
                at[round(t, 2)] = [round(c, 1) for c in vadd(mat_vec(R, [0, 15.6, -21]), T)]
        print(name, 'lowest trunk joint', low, '| sharpest bend', bends, '| foot off its mark', slides)
        if at:
            print('   the lip while it drinks (water at', TOP, '):', list(at.values())[::20])


if __name__ == '__main__':
    if sys.argv[1] == 'measure':
        measure()
        sys.exit()
    which, folder = sys.argv[1], sys.argv[2]
    form = next((f'african_elephant_{f}' for f in ('cow', 'tusker') if f in sys.argv), None)
    el, scene, all_ = cast(which, form)
    ets.LOOK_AT[:] = scene.look
    hf.PAGE = hf.PAGE.replace('G.rotation.x=-Math.PI/2;', 'G.rotation.x=-Math.PI/2;G.position.y=%s;' % ('-6' if which == 'kneel' else '0'), 1)
    which += (form or '')[16:]
    if '--stills' in sys.argv:
        i = sys.argv.index('--stills') + 1
        given = sys.argv[i] if i < len(sys.argv) and sys.argv[i][0].isdigit() else None
        times = [float(x) for x in given.split(',')] if given else [round(scene.length * (k + .5) / 12, 2) for k in range(12)]
        hf.stills(all_, times, f'{folder}/{which}.png', cams=((1, .12, -.3),) if '--front' not in sys.argv else ((.6, .15, -1),), black='--black' in sys.argv,
                  cols=4, w=480, h=400, zoom=scene.zoom)
    else:
        hf.film(all_, scene.length, f'{folder}/{which}.mp4', cams=((1, .12, -.3), (.55, .2, -1)), slow=3, w=640, h=540, zoom=scene.zoom, title='NOT FINISHED', fps=30)
