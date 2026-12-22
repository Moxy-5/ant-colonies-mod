"""The gemsbok's skeleton for its clip maker (tools/gemsbok_anims.py): poses the game's own model (bull, cow or calf; one
33-bone rig) and bakes a clip from a pose a moment. Ways of posing only; the moves and their numbers are in the maker.

Frame: the model's own pixels, y up from the ground, forward is -z, the animal's left +x. Turns are the game's file
degrees: x + tips the front down (a neck lowers), y + turns to its right, z - rolls it onto its right side.

A pose is {bone: {'rotation': [x, y, z], 'position': [x, y, z]}}, as in the clip file. The trunk is a barrel (body) with the shoulders
(chest) and the rump (hips) jointed to it (tools/gemsbok_trunk.py).
  rig.stand(tag, dx, dz, lift, heel, yaw)   a hoof's place: its spot at rest moved by dx, dz, lifted, rolled over its toe
  rig.legs(pose, {tag: place})              solves all four legs to their places after the trunk is posed; a place may
                                            carry 'fk' (the leg's own turns) and 'free' (0 planted, 1 all fk)
  rig.settle(pose, bones)                   lowers or lifts the trunk so the lowest of those bones' boxes lies on the ground
  bake(rig, length, frame, ...)             the clip; the tail hangs and swings by itself (a small weight on a chain),
                                            pulled by the trunk's own movement, toward the way the pose holds it
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mod_paths  # noqa: E402
from model_parts import aim, cross, euler, from_axes, mat_mul, mat_vec, rot, transpose, unit, vadd, vlen, vsub  # noqa: E402
from motion_kit import clip_now, ease, two_bone  # noqa: E402

EYE = [[1.0, 0.0, 0.0], [0.0, 1.0, 0.0], [0.0, 0.0, 1.0]]
TAGS = ('fl', 'fr', 'bl', 'br')
TAIL = ('tail_base', 'tail_mid', 'tail_tip')
TRUNK = ('body', 'chest', 'hips')


def clamp(v, lo, hi):
    return lo if v < lo else hi if v > hi else v


def geo_file(model):
    return os.path.join(mod_paths.assets('savanna'), 'geo', 'entity', f'{model}.geo.json')


class Rig:
    def __init__(self, model='gemsbok'):
        self.model = model
        with open(geo_file(model), encoding='utf-8') as f:
            bones = json.load(f)['minecraft:geometry'][0]['bones']
        self.names = [b['name'] for b in bones]
        self.piv = {b['name']: list(b['pivot']) for b in bones}
        self.parent = {b['name']: b.get('parent') for b in bones}
        self.size = self.piv['body'][1] / 19.4             # against the bull's (the cow 0.96, the calf 0.63)
        self.boxes = {}                                    # bone -> its boxes' corners at rest
        for b in bones:
            for c in b.get('cubes', []):
                o, s, inf = c['origin'], c['size'], c.get('inflate', 0)
                lo, hi = [v - inf for v in o], [v + n + inf for v, n in zip(o, s)]
                pts = [[(lo, hi)[k >> 2 & 1][0], (lo, hi)[k >> 1 & 1][1], (lo, hi)[k & 1][2]] for k in range(8)]
                if 'rotation' in c:
                    m, p = euler(c['rotation']), c.get('pivot', [0, 0, 0])
                    pts = [vadd(p, mat_vec(m, vsub(q, p))) for q in pts]
                self.boxes.setdefault(b['name'], []).extend(pts)
        self.leg = {}
        for tag in TAGS:
            chain = ([f'{tag}_upper', f'{tag}_lower', f'{tag}_hoof'] if tag[0] == 'f' else
                     [f'{tag}_thigh', f'{tag}_gaskin', f'{tag}_shin', f'{tag}_hoof'])
            p = [self.piv[b] for b in chain]
            seg = [[0.0, b[1] - a[1], b[2] - a[2]] for a, b in zip(p, p[1:])]
            hoof = self.boxes[chain[-1]]
            self.leg[tag] = {'chain': chain, 'root': p[0], 'end': p[-1], 'seg': seg, 'side': 1 if tag[1] == 'l' else -1,
                             'far': vlen(vsub(p[-1], p[0])),
                             'toe': [p[-1][0], 0.0, min(q[2] for q in hoof)]}
        tip = self.boxes['tail_tip']
        self.tail_end = [0.0, min(q[1] for q in tip), sum(q[2] for q in tip) / len(tip) + 0.4]

    # --- where things are -----------------------------------------------------------------------------------------------
    def frames(self, pose, bones=None):
        """{bone: (place of its pivot, its turn matrix)} in the world."""
        out = {}

        def get(b):
            if b in out:
                return out[b]
            up = self.parent.get(b)
            at, m = get(up) if up else ([0.0, 0.0, 0.0], EYE)
            base = self.piv[up] if up else [0.0, 0.0, 0.0]
            tf = pose.get(b, {})
            here = vadd(at, mat_vec(m, vadd(vsub(self.piv[b], base), tf.get('position', (0.0, 0.0, 0.0)))))
            r = tf.get('rotation')
            out[b] = (here, mat_mul(m, euler(r)) if r and any(r) else m)
            return out[b]

        for b in bones or self.names:
            get(b)
        return out

    def world(self, pose, bone, point):
        at, m = self.frames(pose, [bone])[bone]
        return vadd(at, mat_vec(m, vsub(point, self.piv[bone])))

    def corners(self, pose, bones):
        fr = self.frames(pose, bones)
        return [(b, vadd(fr[b][0], mat_vec(fr[b][1], vsub(q, self.piv[b])))) for b in bones for q in self.boxes.get(b, ())]

    def lowest(self, pose, bones):
        return min(q[1] for _, q in self.corners(pose, bones))

    def settle(self, pose, bones=TRUNK, ground=0.0, down_only=False):
        """Moves the trunk up or down so the lowest of these bones lies on the ground; returns how far."""
        d = ground - self.lowest(pose, bones)
        if down_only and d > 0:
            return 0.0
        at = pose.setdefault('body', {}).setdefault('position', [0.0, 0.0, 0.0])
        at[1] += d
        return d

    # --- the trunk and the face -----------------------------------------------------------------------------------------
    def trunk(self, front=0.0, rear=0.0, x=0.0, z=0.0, yaw=0.0, roll=0.0):
        """The body bone for a trunk whose shoulders have moved up by front and whose hips by rear (px of the bull, - down),
        moved x to its left and z back, turned yaw to its right and rolled (-: onto its right side)."""
        k = self.size
        a, b = self.leg['fl']['root'], self.leg['bl']['root']
        c = self.piv['body']
        a, b = [a[1] - c[1], a[2] - c[2]], [b[1] - c[1], b[2] - c[2]]
        rise = clamp((rear - front) * k / (b[1] - a[1]), -0.99, 0.99)
        rx = math.degrees(math.asin(rise))                    # + tips the front down
        for _ in range(12):                                   # the legs' roots are not at one height: settle on the angle
            m = euler([rx, 0.0, 0.0])
            ya, yb = mat_vec(m, [0.0, *a])[1] - a[0], mat_vec(m, [0.0, *b])[1] - b[0]
            rx += math.degrees(((rear - front) * k - (yb - ya)) / (b[1] - a[1]))
            rx = clamp(rx, -80.0, 80.0)
        m = euler([rx, 0.0, 0.0])
        dy = front * k - (mat_vec(m, [0.0, *a])[1] - a[0])
        return {'rotation': [rx, yaw, roll], 'position': [x * k, dy, z * k]}

    def hung(self, front=0.0, rear=0.0, x=0.0, z=0.0, yaw=0.0, roll=0.0):
        """trunk(), placed by its hips instead of its middle: x and z say where the hips have gone, and the yaw and roll swing
        the chest round them (an animal held by the haunch)."""
        b, k = self.trunk(front, rear, 0.0, 0.0, yaw, roll), self.size
        at, m = self.frames({'body': b}, ['body'])['body']
        mid = [(p + q) / 2 for p, q in zip(self.leg['bl']['root'], self.leg['br']['root'])]
        now = vadd(at, mat_vec(m, vsub(mid, self.piv['body'])))
        b['position'][0] += x * k - now[0]
        b['position'][2] += mid[2] + z * k - now[2]
        return b

    def pose(self, trunk=None, neck=(0, 0, 0), neck2=(0, 0, 0), head=(0, 0, 0), jaw=0.0, lids=0.0, ears=(0, 0), droop=(0, 0),
             tail=None, tongue=0.0, chest=(0, 0, 0), hips=(0, 0, 0)):
        """A pose without its legs. neck, neck2, head: turns [down +, to its right +, tilt - to its right]; jaw: open (deg);
        lids: 0 open .. 1 shut; ears (left, right): turned back (+) or forward (-); droop (left, right): sagging down;
        tail: {tail bone: turn} for the way it is held (else it hangs); chest, hips: the shoulders' and the rump's own turns on
        the barrel (body)."""
        p = {'body': trunk or self.trunk(), 'neck_base': {'rotation': list(neck)}, 'neck_mid': {'rotation': list(neck2)},
             'head': {'rotation': list(head)}, 'jaw': {'rotation': [jaw, 0.0, 0.0]}, 'tongue': {'rotation': [tongue, 0.0, 0.0]},
             'ear_l': {'rotation': [0.0, -ears[0], -droop[0]]}, 'ear_r': {'rotation': [0.0, ears[1], droop[1]]}}
        for lid in ('lid_l', 'lid_r'):
            p[lid] = {'position': [0.0, -0.58 * self.size * lids, 0.0]}
        for b, r in (('chest', chest), ('hips', hips)):
            if any(r):
                p[b] = {'rotation': list(r)}
        for b, r in (tail or {}).items():
            p[b] = {'rotation': list(r)}
        return p

    def tail_way(self, pose, *ways):
        """The way the tail is held: each piece's direction in the world (to its left, up, back); the last holds for the rest."""
        pts = [self.piv[b] for b in TAIL] + [self.tail_end]
        on = self.parent[TAIL[0]]
        up = self.frames(pose, [on])[on][1]
        for j, b in enumerate(TAIL):
            turn = aim(unit(vsub(pts[j + 1], pts[j])), mat_vec(transpose(up), unit(list(ways[min(j, len(ways) - 1)]))))
            pose[b] = {'rotation': rot(turn)}
            up = mat_mul(up, turn)
        return pose

    def knee(self, pose, tag, ahead=0.0, down=1.1, back=5.4, out=0.0):
        """A front leg's place when it kneels or lies folded: its knee on the ground (ahead: how far before its shoulder),
        the cannon folded back under it, the hoof's sole up behind. For rig.legs."""
        lg, k = self.leg[tag], self.size
        root = self.world(pose, self.parent[lg['chain'][0]], lg['root'])
        x = root[0] + out * lg['side'] * k
        return {'pos': [x, down * k + 0.5 * k, root[2] + (back - ahead) * k], 'turn': [80.0, 0.0, 0.0], 'pole': [0.0, -1.0, -1.0]}

    def place_of(self, pose, tag):
        """The place (for legs) that puts a leg where a pose has it by the leg's own turns: a folded leg from an old clip,
        to blend to and from by its hoof's path instead of by its turns."""
        chain = self.leg[tag]['chain']
        fr = self.frames(pose, chain)
        m = fr[self.parent[chain[0]]][1]
        root, end = fr[chain[0]][0], fr[chain[-1]][0]
        out = {'pos': list(end), 'turn': rot(fr[chain[-1]][1]), 'give': 0.0,
               'at': [c / self.size for c in pose.get(chain[0], {}).get('position', (0.0, 0.0, 0.0))]}
        if len(chain) == 4:
            out['hock'] = rot(mat_mul(transpose(fr[chain[0]][1]), fr[chain[2]][1]))[0]
            # the solver's middle joint: the thigh, and with it the turned cannon
            seg = self.leg[tag]['seg']
            mid = vadd(root, mat_vec(fr[chain[0]][1], vadd(seg[0], mat_vec(euler([out['hock'], 0.0, 0.0]), seg[2]))))
        else:
            mid = fr[chain[1]][0]
        line = unit(vsub(end, root))
        off = vsub(mid, root)
        off = vsub(off, [c * sum(a * b for a, b in zip(off, line)) for c in line])
        out['pole'] = mat_vec(transpose(m), unit(off)) if vlen(off) > 1e-3 else [0.0, 0.0, -1.0]
        return out

    # --- the legs -------------------------------------------------------------------------------------------------------
    def stand(self, tag, dx=0.0, dz=0.0, lift=0.0, heel=0.0, yaw=0.0, out=0.0):
        """A hoof's place (its fetlock's): from its spot at rest, dx to the animal's left, dz back, out away from the
        middle, lifted; heel (degrees) rolls it over its toe, the toe staying where it was. Distances are the bull's: a
        smaller model's steps are as much smaller."""
        lg, k = self.leg[tag], self.size
        shift = [(dx + out * lg['side']) * k, lift * k, dz * k]
        m = euler([heel, yaw, 0.0])
        foot = vadd(lg['toe'], mat_vec(m, vsub(lg['end'], lg['toe']))) if heel else list(lg['end'])
        return {'pos': vadd(foot, shift), 'turn': [heel, yaw, 0.0]}

    def legs(self, pose, places, give=1.1):
        """Solves each leg from the posed trunk to its place. give: how far (bull px) the shoulder blade or hip slides up
        along the leg before the leg itself bends, as a real one's does (a straight leg that must bend at once pops)."""
        for tag in TAGS:
            place = places.get(tag)
            if place is None:
                continue
            lg = self.leg[tag]
            chain, seg = lg['chain'], lg['seg']
            on = self.parent[chain[0]]                      # the shoulders or the rump
            at, m = self.frames(pose, [on])[on]
            fk = place.get('fk')
            free = place.get('free', 1.0 if 'pos' not in place else 0.0)
            solved = {}
            if 'pos' in place and free < 1.0:
                own = [c * self.size for c in place.get('at', (0.0, 0.0, 0.0))]   # the blade or hip moved by itself
                root = vadd(at, mat_vec(m, vadd(vsub(lg['root'], self.piv[on]), own)))
                hock = place.get('hock', 0.0)              # the hock folded more (+) than the stifle leads it to
                if len(seg) == 3:                          # thigh and cannon turn together, as a hoofed animal's do
                    a0 = vadd(seg[0], mat_vec(euler([hock, 0.0, 0.0]), seg[2]))
                    b0 = seg[1]
                else:
                    a0, b0 = seg
                la, lb = vlen(a0), vlen(b0)
                reach = 0.9995 * (la + lb)
                line = vsub(place['pos'], root)
                far = vlen(line)
                g = place.get('give', give) * self.size
                near = far - lg['far']
                if far > reach:                            # short of its place: the shoulder reaches down to it
                    slide = far - reach
                elif near < 0 and g > 1e-6:
                    slide = -g * (1.0 - math.exp(near / g))
                else:
                    slide = 0.0
                shift = [c / far * slide for c in line]
                root = vadd(root, shift)
                pole = place.get('pole') or [0.0, 0.0, -1.0]
                pole = mat_vec(m, pole)
                knee, end, _ = two_bone(root, la, lb, place['pos'], pole, reach=0.9999)
                da, db = unit(vsub(knee, root)), unit(vsub(end, knee))
                n = cross(da, db)
                side = [m[i][0] for i in range(3)]
                n = unit(n) if vlen(n) > 1e-5 else unit(vsub(side, [c * sum(p * q for p, q in zip(side, da)) for c in da]))
                if sum(p * q for p, q in zip(n, side)) < 0:
                    n = [-c for c in n]

                def turned(rest, now):
                    a, b = rest[1] / vlen(rest), rest[2] / vlen(rest)
                    q = cross(n, now)
                    return from_axes(n, [a * x - b * y for x, y in zip(now, q)], [b * x + a * y for x, y in zip(now, q)])

                r_a, r_b = turned(a0, da), turned(b0, db)
                turns = [r_a, r_b] + ([mat_mul(r_a, euler([hock, 0.0, 0.0]))] if len(seg) == 3 else [])
                turns.append(euler(place.get('turn', [0.0, 0.0, 0.0])))
                up = m
                for bone, r in zip(chain, turns):
                    solved[bone] = {'rotation': rot(mat_mul(transpose(up), r))}
                    up = r
                if 'curl' in place:                        # a lifted hoof hangs from its cannon instead of lying flat
                    k, c = place['curl']
                    h = solved[chain[-1]]['rotation']
                    solved[chain[-1]]['rotation'] = [h[0] + (c - h[0]) * k, h[1] * (1 - k), h[2] * (1 - k)]
                solved[chain[0]]['position'] = vadd(mat_vec(transpose(m), shift), own)
            if fk is not None:
                for i, bone in enumerate(chain):
                    want = list(fk[i]) if i < len(fk) else [0.0, 0.0, 0.0]
                    have = solved.get(bone, {}).get('rotation')
                    solved.setdefault(bone, {})['rotation'] = want if have is None else [
                        a + wrap(b - a) * free for a, b in zip(have, want)]
                p = solved[chain[0]].get('position')
                solved[chain[0]]['position'] = [c * (1.0 - free) for c in p] if p else [0.0, 0.0, 0.0]
                if 'at' in place:
                    solved[chain[0]]['position'] = vadd(solved[chain[0]]['position'], [c * free * self.size for c in place['at']])
            pose.update(solved)
        return pose


def mix_place(a, b, f, lift=0.0):
    """Between two places of a hoof, over an arc that high (px)."""
    f = clamp(f, 0.0, 1.0)
    up = 4.0 * f * (1.0 - f) * lift
    mid = lambda p, q: [x + (y - x) * f for x, y in zip(p, q)]  # noqa: E731
    out = {'pos': mid(a['pos'], b['pos']), 'turn': [x + wrap(y - x) * f for x, y in zip(a['turn'], b['turn'])]}
    out['pos'][1] += up
    out['give'] = a.get('give', 1.1) + (b.get('give', 1.1) - a.get('give', 1.1)) * f
    out['at'] = mid(a.get('at', (0.0, 0.0, 0.0)), b.get('at', (0.0, 0.0, 0.0)))
    out['hock'] = a.get('hock', 0.0) + (b.get('hock', 0.0) - a.get('hock', 0.0)) * f
    fore = [0.0, 0.0, -1.0]
    out['pole'] = unit(mid(a.get('pole') or fore, b.get('pole') or fore))
    return out


# --- time: a value's keys, each arriving in its own way ------------------------------------------------------------------
HOW = {'io': lambda u: u * u * (3 - 2 * u),                  # sets off and arrives softly
       'in': lambda u: u ** 2.2,                             # falls: slow at first, fastest where it lands
       'out': lambda u: 1 - (1 - u) ** 2.4,                  # flung: fast at first, dying away
       'lin': lambda u: u,
       'back': lambda u: 1 + 2.2 * (u - 1) ** 3 + 1.2 * (u - 1) ** 2}   # overshoots a little and comes back


def key(t, keys):
    """The value at t of [(time, value[, how it gets there])]; a value is a number or a list of them."""
    if t <= keys[0][0]:
        return keys[0][1]
    for a, b in zip(keys, keys[1:]):
        if t <= b[0]:
            f = HOW[b[2] if len(b) > 2 else 'io']((t - a[0]) / max(1e-9, b[0] - a[0]))
            if isinstance(a[1], (int, float)):
                return a[1] + (b[1] - a[1]) * f
            return [x + (y - x) * f for x, y in zip(a[1], b[1])]
    return keys[-1][1]


def ring(t, t0, amp, freq=4.0, fade=6.0):
    """A shock at t0 that rings away (0 before it)."""
    return 0.0 if t < t0 else amp * math.exp(-fade * (t - t0)) * math.sin(2 * math.pi * freq * (t - t0))


def wrap(d):
    return (d + 180.0) % 360.0 - 180.0


# --- the tail: a chain with a tuft's weight, hanging and swinging by itself ----------------------------------------------
def swing_tail(rig, poses, dt, loop, hold=9.0, drag=2.2, weight=1.0, ground=0.35, aside=0.35, high=0.55):
    """Writes the tail's turns into the poses. The pose's own tail turns ({bone: {'rotation'}}, else its rest) are the way
    the animal holds it; the chain is pulled toward that (hold: how firmly, a second) while its weight and the trunk's
    movement swing it. aside: which way it lies when it meets the ground (+ to its left);
    one for each piece lays it in a curl.
    drag: what stops its swinging (about 0.6 of hold: one swing past and still). high: how far it may stand up (1 straight up). A loop is run round until it closes."""
    pts0 = [rig.piv[b] for b in TAIL] + [rig.tail_end]
    lens = [vlen(vsub(b, a)) for a, b in zip(pts0, pts0[1:])]
    k = rig.size
    g = 520.0 * k * weight                                  # px a second squared (a real fall, 32 blocks, looks hurried on it)
    held, bases = [], []
    for p in poses:
        fr = rig.frames(p, TAIL)
        held.append([fr[b][0] for b in TAIL] + [rig.world(p, 'tail_tip', rig.tail_end)])
        bases.append(fr[rig.parent[TAIL[0]]])
    x = [list(q) for q in held[0]]
    v = [[0.0, 0.0, 0.0] for _ in x]
    sub = max(4, int(math.ceil(dt / 0.004)))
    h = dt / sub
    out = [None] * len(poses)
    rounds = 4 if loop else 1
    if not loop:                                            # it has hung there a while before the clip starts
        order = [0] * int(1.0 / dt) + list(range(len(poses)))
    else:
        order = [i for _ in range(rounds) for i in range(len(poses) - 1)] + [0]
    last = order[0]
    for i in order:
        for s in range(sub):
            f = (s + 1) / sub
            goal = [[a + (b - a) * f for a, b in zip(p, q)] for p, q in zip(held[last], held[i])]
            body = bases[i]
            old = [list(q) for q in x]
            x[0] = goal[0]
            for j in range(1, 4):
                pull = hold * hold * (1.0, 0.6, 0.35)[j - 1]
                # toward the way it is held, seen from the piece in front of it; where the ground is in the way, along it
                way = [x[j - 1][c] + goal[j][c] - goal[j - 1][c] for c in range(3)]
                if way[1] < ground * k:
                    drop = clamp((x[j - 1][1] - ground * k) / lens[j - 1], -0.5, 0.98)
                    to = aside if isinstance(aside, (int, float)) else aside[j - 1]
                    back_way = unit([body[1][0][2] + to * body[1][0][0], 0.0, body[1][2][2] + to * body[1][2][0]])
                    flat = lens[j - 1] * math.sqrt(1 - drop * drop)
                    way = [x[j - 1][0] + back_way[0] * flat, x[j - 1][1] - drop * lens[j - 1], x[j - 1][2] + back_way[2] * flat]
                for c in range(3):
                    want = way[c]
                    acc = pull * (want - x[j][c]) - drag * v[j][c] - (0.18 * g if c == 1 else 0.0)
                    v[j][c] += acc * h
                    x[j][c] += v[j][c] * h
            for j in range(1, 4):
                d = vsub(x[j], x[j - 1])
                n = vlen(d) or 1.0
                way = mat_vec(transpose(body[1]), [c / n for c in d])        # it never whips up over the rump, nor in under it
                way = unit([way[0], min(way[1], high), max(way[2], -0.15)])
                if j > 1:                                     # nor folds sharply between its pieces
                    c = sum(a * b for a, b in zip(way, before))
                    if c < 0.35:
                        off = unit(vsub(way, [q * c for q in before]))
                        way = [0.35 * a + 0.937 * b for a, b in zip(before, off)]
                before = way
                d = mat_vec(body[1], way)
                was = unit(vsub(old[j], old[j - 1]))          # a tail is a rope with a tuft, not a whip: it turns only so fast
                c = sum(a * b for a, b in zip(d, was))
                if c < math.cos(most := math.radians(700.0) * h):
                    off = unit(vsub(d, [q * c for q in was]))
                    d = [math.cos(most) * a + math.sin(most) * b for a, b in zip(was, off)]
                x[j] = [a + b * lens[j - 1] for a, b in zip(x[j - 1], d)]
                if x[j][1] < ground * k:
                    x[j][1] = ground * k
            for j in range(1, 4):
                v[j] = [(a - b) / h for a, b in zip(x[j], old[j])]
                if x[j][1] <= ground * k + 0.02:              # lying on the ground it drags instead of swinging
                    v[j] = [c * math.exp(-14.0 * h) for c in v[j]]
        last = i
        out[i] = [list(q) for q in x]
    if loop:
        out[-1] = out[0]
    for p, pts, base in zip(poses, out, bases):
        up = base[1]
        for j, b in enumerate(TAIL):
            rest = unit(vsub(pts0[j + 1], pts0[j]))
            now = mat_vec(transpose(up), unit(vsub(pts[j + 1], pts[j])))
            turn = aim(rest, now)
            p[b] = {'rotation': rot(turn)}
            up = mat_mul(up, turn)


# --- the clip -----------------------------------------------------------------------------------------------------------
def bake(rig, length, frame, rate=30, loop=False, name='', tail=None):
    """frame(t) -> a pose; sampled rate times a second. loop True, False or 'hold'. tail: swing_tail's settings, or False
    for a tail the poses move themselves."""
    clip_now(f'{rig.model} {name}')
    n = max(1, round(length * rate))
    dt = length / n
    poses = [frame(length * i / n) for i in range(n + 1)]
    if tail is not False:
        swing_tail(rig, poses, dt, loop is True, **(tail or {}))
    if loop is True:
        poses[-1] = poses[0]
    bones = {}
    for i, p in enumerate(poses):
        key = f'{length * i / n:.4f}'.rstrip('0').rstrip('.') or '0'
        for b, chans in p.items():
            for ch, v in chans.items():
                bones.setdefault(b, {}).setdefault(ch, {})[key] = [round(c, 3) + 0.0 for c in v]
    keys = [f'{length * i / n:.4f}'.rstrip('0').rstrip('.') or '0' for i in range(n + 1)]
    made = {}
    for b in sorted(bones, key=rig.names.index):
        for ch in ('rotation', 'position', 'scale'):
            track = bones[b].get(ch)
            if not track:
                continue
            still = [0.0, 0.0, 0.0]
            track = {k: track.get(k, still) for k in keys}
            if ch == 'rotation':                            # never the long way round between two keys
                last = None
                for k in keys:
                    if last:
                        track[k] = [round(a + wrap(c - a), 3) for a, c in zip(last, track[k])]
                    last = track[k]
            if ch == 'position' and not any(any(v) for v in track.values()):
                continue
            made.setdefault(b, {})[ch] = track
    out = {}
    if loop:
        out['loop'] = True if loop is True else 'hold_on_last_frame'
    out['animation_length'] = round(length, 4)
    out['bones'] = made
    return out


__all__ = ['Rig', 'TAGS', 'bake', 'clamp', 'ease', 'key', 'mix_place', 'ring', 'wrap']
