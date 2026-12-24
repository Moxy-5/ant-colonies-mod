"""The elephant's ears as heavy sheets of skin (2026-12-23; the user: "they clip a lot, they can be much more physical and lively").

A clip or scene only says how far the elephant itself holds each ear out (the turn of `ear_l` / `ear_r`: its muscle). This kit then
lets the ear follow the way a real one does: the front edge is pulled, the wide half comes after, the thin hind edge last, the lobe swings
under it; they overshoot and settle; they fall forward when the head goes down, hop with each step, trail when the head is thrown round;
and they slap against the neck and the shoulder and stop there, never inside.

    live(el, poses, dt, loop)        # poses: one {bone: (turn, shift, size)} for each moment, dt seconds apart; gives them back with live ears
    clips(name, made)                # the same for finished clips {name: clip} of african_elephant_anims (before they are written)

Angles here are degrees and "out" (away from the neck) is + for both ears.
"""
import functools
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_parts import cross, vsub  # noqa: E402
from trunk_kit import euler, mat_mul, mat_vec  # noqa: E402

FLAT = math.radians(44)            # how far back the ear lies at rest (african_elephant_models.py, eyaw_mag)
STEP = 1 / 120                     # the sums' own step (seconds)
#         how fast it swings by itself (a second), how soon it comes to rest, how hard the piece before drags it, the most it bends
WIDE = (1.6, .32, .88, 38)
EDGE = (2.1, .30, .50, 38)
LOBE = (1.5, .26, .60, 38)
LIFT = (2.2, .28, 11)
GIVES = .3                         # a degree the ear opens lets the lobe hang this much straighter
AIR = 9.0                          # how hard the air holds a moving ear back
STILL = ('death', 'death_down')    # clips that lay the ears by hand


def _axes(c):
    out = []
    for v in sorted((vsub(q, c[0]) for q in c[1:]), key=lambda v: math.dist(v, (0, 0, 0))):
        n = math.dist(v, (0, 0, 0))
        if n > .01:
            u = [x / n for x in v]
            if all(abs(sum(p * q for p, q in zip(u, o))) < .02 for o in out):
                out.append(u)
    return out[:3]


def _depth(a, b, ax, bx, enough):
    """How deep box a is in box b (pixels); 0 as soon as it is clear that it is less than `enough`."""
    if any(min(p[i] for p in a) > max(p[i] for p in b) - enough or min(p[i] for p in b) > max(p[i] for p in a) - enough for i in range(3)):
        return 0.0
    best = 1e9
    for x in ax + bx + [cross(p, q) for p in ax for q in bx]:
        n = math.dist(x, (0, 0, 0))
        if n < .05:
            continue
        p, q = ([sum(i * j for i, j in zip(v, x)) / n for v in c] for c in (a, b))
        best = min(best, min(max(p), max(q)) - max(min(p), min(q)))
        if best < enough:
            return 0.0
    return best


def _body(n):
    return n in ('neck', 'chest', 'body') or n in ('leg_fl_1', 'leg_fr_1', 'leg_fl_2', 'leg_fr_2')


def turns(side, out, lift, wide, edge, lobe):
    """The bones' turns of one ear (side 'l' or 'r') from its angles."""
    s = 1 if side == 'l' else -1
    c, n = math.cos(FLAT), math.sin(FLAT)
    fx, fz = -lobe * c, -s * lobe * n                          # (about the ear's own length)
    return {f'ear_{side}': (0.0, s * out, -s * lift), f'ear_{side}_outer': (fx * .35, s * wide, fz * .35),
            f'ear_{side}_edge': (0.0, s * edge, 0.0), f'ear_{side}_low': (fx, 0.0, fz)}


def put(pose, side, *angles):
    for bone, turn in turns(side, *angles).items():
        _, p, z = pose.get(bone, ((0, 0, 0), (0, 0, 0), (1, 1, 1)))
        pose[bone] = (turn, p, z)
    return pose


def _skin(el):
    """Each ear's boxes at rest {side: [(bone, corners)]}, but for its root, which is grown into the head."""
    if not hasattr(el, 'ear_skin'):
        rest = [(n, cs) for n, cs, *_ in el.animal.model.posed({})]
        el.ear_skin = {s: [b for i, b in enumerate(x) if i] for s in 'lr' for x in [[b for b in rest if b[0].startswith(f'ear_{s}')]]}
    return el.ear_skin


class Wall:
    """The body behind one ear at one moment: how deep the ear would be in it (pixels) for given angles."""

    def __init__(self, el, pose, side):
        self.el, self.side, self.head = el, side, el.frame(pose, 'head')
        reach = [el.piv['head'][1] - 34 * el.high, 40 * el.high]
        eye = el.frame(pose, f'ear_{side}')
        at = [a + b for a, b in zip(mat_vec(eye[0], el.piv[f'ear_{side}']), eye[1])]
        self.rest = [(cs, _axes(cs)) for n, cs, *_ in el.animal.model.posed(pose)
                     if _body(n) and min(math.dist(at, p) for p in cs) < reach[1] * 1.6 and min(p[1] for p in cs) < at[1] + reach[1]]

    def inside(self, *angles, parts=None, enough=.45):
        el, frames = self.el, {'head': self.head}
        for bone, turn in turns(self.side, *angles).items():       # (the hind edge comes after the wide half it hangs on)
            R, T = frames[el.parent[bone]]
            own, pv = euler(turn), el.piv[bone]
            shift = vsub(pv, mat_vec(own, pv))
            frames[bone] = mat_mul(R, own), [a + b for a, b in zip(mat_vec(R, shift), T)]
        worst = 0.0
        for bone, cs in _skin(el)[self.side]:
            if parts and (bone[6:] == 'low') != (parts == 'lobe'):
                continue
            R, T = frames[bone]
            c = [[a + b for a, b in zip(mat_vec(R, p), T)] for p in cs]
            x = None
            for d, y in self.rest:
                if any(min(p[i] for p in c) > max(p[i] for p in d) - enough or min(p[i] for p in d) > max(p[i] for p in c) - enough for i in range(3)):
                    continue
                x = x or _axes(c)
                worst = max(worst, _depth(c, d, x, y, enough))
        return worst


@functools.lru_cache(None)
def _biggest(form):
    """The clips of the grown ones are shared: what the tusker's ears clear (the biggest for his size), the bull's and the cow's clear too."""
    import elephant_trunk_scenes as ets
    return ets.Elephant('african_elephant_tusker' if form == 'all' else form)


def _first(clear, near, low, high):
    """The least angle that is clear, looked for from `near`."""
    step, a = 2.0, near
    if clear(a):
        while a > low and clear(a - step):
            a, step = a - step, step * 1.5
        lo, hi = a - step, a
    else:
        while a < high and not clear(a + step):
            a, step = a + step, step * 1.5
        lo, hi = a, a + step
    while hi - lo > .7:
        mid = (lo + hi) / 2
        lo, hi = (lo, mid) if clear(mid) else (mid, hi)
    return min(hi, high)


def least(el, pose, side, near=(4.0, 0.0)):
    """How far out this ear must at least be to lie against the body and not in it, and how far its lobe must bend out to hang
    over the shoulder (looked for from `near`)."""
    wall = Wall(el, pose, side)
    first = a = _first(lambda x: not wall.inside(x, 0, 0, 0, 0, parts='sheet'), near[0], -14, 34)
    while True:
        lobe = _first(lambda x: not wall.inside(a, 0, 0, 0, x, parts='lobe'), near[1], -20, 60)
        if lobe <= LOBE[3] - 5:
            return a, lobe
        if a > first + 15:                                     # (the neck bent so far that the shoulder swallows it either way)
            return first, LOBE[3] - 5
        a += 3


def _soft(x, most):
    return most * math.tanh(x / most)


def live(el, poses, dt, loop=False, big=None, sides='lr'):
    n = len(poses)
    if n < 2:
        return poses
    heads, muscle = [], {'l': [], 'r': []}
    for p in poses:
        R, T = el.frame(p, 'head')
        ahead, up, across = mat_vec(R, [0, 0, -1]), mat_vec(R, [0, 1, 0]), mat_vec(R, [1, 0, 0])
        at = [a + b for a, b in zip(mat_vec(R, el.piv['head']), T)]
        heads.append((math.degrees(math.atan2(-ahead[1], math.hypot(ahead[0], ahead[2]))),   # nose down
                      math.degrees(math.atan2(-ahead[0], -ahead[2])),                         # turned to its left... or right: see `swing`
                      math.degrees(math.asin(max(-1, min(1, across[1])))), at[1] / el.high))
        for s, sign in (('l', 1), ('r', -1)):
            r = p.get(f'ear_{s}', ((0, 0, 0),))[0]
            muscle[s].append((sign * r[1], -sign * r[2]))
    gap = max(1, round((.05 if (n - 1) * dt < 2 else .1) / dt))                               # the body's shape changes slowly: looked at ten times a second
    marks = sorted({*range(0, n, gap), n - 1})
    out = [dict(p) for p in poses]
    for side, sign in ((s, 1 if s == 'l' else -1) for s in sides):
        floor, last = {}, (4.0, 0.0)
        for i in marks:
            last = least(big or el, poses[i], side, last)
            floor[i] = (last[0] + .6, last[1] + 1.0)

        def now(row, t):
            """row at t seconds (round and round for a loop)."""
            x = t / dt
            x = x % (n - 1) if loop else max(0.0, min(n - 1.0, x))
            i = min(n - 2, int(x))
            f = x - i
            return [a + (b - a) * f for a, b in zip(row[i], row[i + 1])]
        walls = []
        for i in range(n):
            a = max(m for m in marks if m <= i)
            b = min(m for m in marks if m >= i)
            walls.append([p + (q - p) * ((i - a) / (b - a) if b > a else 0) for p, q in zip(floor[a], floor[b])])
        length = (n - 1) * dt

        def goal(t):
            m, h = now(muscle[side], t), now(heads, t)
            fall = max(0.0, h[0]) * .30 + sign * h[2] * -.25       # the head goes down: they fall forward; it tips: one hangs out
            w = now(walls, t)
            out_ = max(m[0] + fall, w[0])
            return out_, m[1], max(h[0] * .30, w[1] - max(0.0, out_ - w[0]) * GIVES)
        o, l_, d = goal(0.0)
        st = [o, 0.0, 0.0, 0.0, 0.0, 0.0, _soft(d, LOBE[3]), 0.0, l_, 0.0]     # out, wide, edge, lobe, lift, each with its speed
        t0 = -3 * length if loop else -.5
        if loop and length < 1.5:
            t0 = -math.ceil(4 / length) * length
        steps, kept = round((length - t0) / STEP), {}
        before = goal(t0)[0]
        speed_was = 0.0
        for k in range(steps + 1):
            t = t0 + k * STEP
            o, l_, d = goal(t)
            wall, under = now(walls, t)
            h0, h1, h2 = (now(heads, t + q * .025) for q in (-1, 0, 1))
            spin = sign * (h0[1] - 2 * h1[1] + h2[1]) / .025 ** 2       # the head thrown round: the ear stays behind
            nod = (h0[0] - 2 * h1[0] + h2[0]) / .025 ** 2
            hop = (h0[3] - 2 * h1[3] + h2[3]) / .025 ** 2
            want = (o - before) / STEP
            before = o
            # the front edge: pulled by the muscle, a little loose
            w, z = 2 * math.pi * 5.0, .72
            acc = w * w * (o - st[0]) + 2 * z * w * (want - st[1]) - .25 * spin
            st[1] += max(-9000, min(9000, acc)) * STEP
            st[0] += st[1] * STEP
            if st[0] < wall:                                       # a slap: it stops, and springs back a little
                st[0], st[1] = wall, abs(st[1]) * .22
            pull = (st[1] - speed_was) / STEP
            speed_was = st[1]
            sofar = st[0]
            drags = pull - .3 * spin
            for j, (f, z, k_, most) in ((2, WIDE), (4, EDGE)):
                w = 2 * math.pi * f
                acc = -w * w * st[j] - 2 * z * w * st[j + 1] - k_ * drags - AIR * (st[1] if j == 2 else st[1] + st[3])
                st[j + 1] += acc * STEP
                st[j] += st[j + 1] * STEP
                low = max(-most, wall - 1.5 - sofar)               # this piece too lies against the body, not in it
                if st[j] < low:
                    st[j], st[j + 1] = low, abs(st[j + 1]) * .25
                if st[j] > most:
                    st[j], st[j + 1] = most, -abs(st[j + 1]) * .2
                sofar += st[j]
                drags += acc
            f, z, k_, most = LOBE
            w = 2 * math.pi * f
            acc = w * w * (d - st[6]) - 2 * z * w * st[7] - k_ * pull + .5 * nod - AIR * .5 * st[1]
            st[7] += acc * STEP
            st[6] += st[7] * STEP
            low = max(-most, under - max(0.0, st[0] - wall) * GIVES)
            if st[6] < low:
                st[6], st[7] = low, abs(st[7]) * .25
            if st[6] > most:
                st[6], st[7] = most, -abs(st[7]) * .2
            f, z, most = LIFT
            w = 2 * math.pi * f
            st[9] += (w * w * (l_ - st[8]) - 2 * z * w * st[9] - 5.0 * hop) * STEP
            st[8] += st[9] * STEP
            if t >= -STEP / 2:
                i = t / dt
                if abs(i - round(i)) * dt <= STEP / 2 + 1e-9 and round(i) not in kept:
                    kept[round(i)] = (st[0], l_ + _soft(st[8] - l_, most), st[2], st[4], st[6])
        rows = [kept[min(kept, key=lambda q: abs(q - i))] for i in range(n)]
        if loop:                                                   # its end is its beginning
            miss = [b - a for a, b in zip(rows[0], rows[-1])]
            rows = [tuple(v - m * i / (n - 1) for v, m in zip(r, miss)) for i, r in enumerate(rows)]
        else:                                                      # it begins and ends as the clip was written, at rest
            for i in range(n):
                e = min(1.0, (n - 1 - i) * dt / .3)
                e = e * e * (3 - 2 * e)
                o, l_, d = goal(i * dt)
                rows[i] = tuple(r + (a - r) * (1 - e) for r, a in zip(rows[i], (o, l_, 0, 0, _soft(d, LOBE[3]))))
        rows = _eased(big or el, poses, side, rows, dt, loop)
        for i in range(n):
            put(out[i], side, *rows[i])
    return out


def _eased(el, poses, side, rows, dt, loop):
    """The last look at every moment: where the ear, bent as it now is, still touches the body, the lobe (or, if that is not enough,
    the whole ear) goes out as far as it must, and a little before and after too, so that nothing jumps."""
    n, more = len(rows), [[0.0, 0.0] for _ in rows]
    for i, (row, pose) in enumerate(zip(rows, poses)):
        wall = Wall(el, pose, side)
        o, l_, w, e, d = row
        for a in (0, 3, 6, 9, 12):
            if not wall.inside(o + a, l_, w, e, d, parts='sheet', enough=.3):
                more[i][0] = a
                break
        o += more[i][0]
        for a in range(0, 25, 3):
            if not wall.inside(o, l_, w, e, d + a, parts='lobe', enough=.3):
                more[i][1] = a
                break
    if not any(a or b for a, b in more):
        return rows
    near, m = max(1, round(.07 / dt)), n - 1

    def at(x, i):
        return x[i % m] if loop else x[max(0, min(m, i))]
    most = [[max(at(more, i + j)[c] for j in range(-near, near + 1)) for c in (0, 1)] for i in range(n)]
    soft = [[sum(at(most, i + j)[c] for j in range(-near, near + 1)) / (2 * near + 1) for c in (0, 1)] for i in range(n)]
    return [(o + a, l_, w, e, d + b) for (o, l_, w, e, d), (a, b) in zip(rows, soft)]


# --- finished clips ------------------------------------------------------------------------------------------------------
def track(el, scene, bare, sides='lr'):
    """The live ears of a whole scene, thirty a second: rows of {bone: turn}. bare(t): the scene's body with the ears it asks for."""
    n = max(8, round(scene.length * 30))
    done = live(el, [bare(scene.length * i / n) for i in range(n + 1)], scene.length / n, False, None if el.form.endswith('calf') else _biggest('all'), sides)
    return [{b: p[b][0] for s in sides for b in turns(s, 0, 0, 0, 0, 0)} for p in done]


def clips(form, made):
    """Live ears in every clip of `made`, but for those that lay them by hand. form: 'all' for the clips the grown ones share."""
    from concurrent.futures import ProcessPoolExecutor
    names = sorted((n for n in made if n not in STILL), key=lambda n: -made[n]['animation_length'])
    with ProcessPoolExecutor(5) as pool:
        for name, bones in zip(names, pool.map(_one, [form] * len(names), names, [made[n] for n in names])):
            made[name]['bones'].update(bones)
    return made


def _one(form, name, data):
    import clip_check as cc
    el, plays, length, loop = _biggest(form), cc.lab.Clip(name, data), data['animation_length'], data.get('loop') is True
    n = max(8, round(length * 30))
    write(data, live(el, [plays.pose(length * i / n) for i in range(n + 1)], length / n, loop), length)
    return {b: data['bones'][b] for s in 'lr' for b in turns(s, 0, 0, 0, 0, 0)}


def write(data, poses, length):
    """The ears' keys into a clip, only those a straight line between the others would miss."""
    n = len(poses) - 1
    for side in 'lr':
        for bone in turns(side, 0, 0, 0, 0, 0):
            rows = [[round(v, 2) + 0.0 for v in p[bone][0]] for p in poses]
            keep, last = [0], 0
            for i in range(2, n + 1):
                if any(abs(rows[last][j] + (rows[i][j] - rows[last][j]) * (m - last) / (i - last) - rows[m][j]) > .25 for m in range(last + 1, i) for j in range(3)):
                    last = i - 1
                    keep.append(last)
            data['bones'][bone] = {'rotation': {f'{length * i / n:.4f}'.rstrip('0').rstrip('.') or '0': rows[i] for i in keep + [n]}}
