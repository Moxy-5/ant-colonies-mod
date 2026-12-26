"""The driver ants' home on paper (docs/plans/driver-ants-game/home.md): the nest as cubes, how many cubes each part is, and how long the
digging takes.  Nothing in the game uses this; the pictures are made by driver_ants_home_pictures.py from the same nest.

    python tools/driver_ants_home.py            the parts and their cubes
    python tools/driver_ants_home.py check      can everybody get everywhere, how thick are the roofs, does the queen fit (a second or two)
    python tools/driver_ants_home.py grow       from 20 ants to a grown colony, day by day
    python tools/driver_ants_home.py time       the digging, second by second, for 20 and for 100 ants and some what-ifs

Places are blocks (x, d, z): the trunk stands over x -2 to 1, z -2 to 1; x grows toward the door, d is how deep (1 = the top block of soil),
z is sideways. A cube is 4 pixels, 64 to a block.
"""
import math
import sys

BLOCK = 64


# ---- the shapes, as sets of cubes (cx, cy, cz); cy is below 0 in the ground, -1 the top cube -------------------------------------------

def box(x0, y0, z0, x1, y1, z1):
    return {(x, y, z) for x in range(x0, x1) for y in range(y0, y1) for z in range(z0, z1)}


def whole(x, d, z):
    return box(4 * x, -4 * d, 4 * z, 4 * x + 4, -4 * d + 4, 4 * z + 4)


def ramp(x, d, z, up):
    """A whole block wide, 1 up for 1 along, in steps of a cube: 40 cubes go, 24 stay. up: +1 rises toward +x, -1 toward -x.
    The last touch smooths the steps into the soil ramp the game has."""
    out = set()
    for i in range(4):                              # i cubes along from the low side
        cx = 4 * x + (i if up > 0 else 3 - i)
        out |= box(cx, -4 * d + i, 4 * z, cx + 1, -4 * d + 4, 4 * z + 4)
    return out


def tunnel(x, d, z, axis):
    """8 by 8 pixels, floor at the block's floor (CubeShape.straight, floor 0): 16 cubes."""
    if axis == 'x':
        return box(4 * x, -4 * d, 4 * z + 1, 4 * x + 4, -4 * d + 2, 4 * z + 3)
    return box(4 * x + 1, -4 * d, 4 * z, 4 * x + 3, -4 * d + 2, 4 * z + 4)


def bend(x, d, z):
    """From its -z... any side to any other at a right angle: here from +x to +z (CubeShape.bend): 16 cubes."""
    return box(4 * x + 1, -4 * d, 4 * z + 1, 4 * x + 4, -4 * d + 2, 4 * z + 3) | box(4 * x + 1, -4 * d, 4 * z + 1, 4 * x + 3, -4 * d + 2, 4 * z + 4)


def slope(x, d, z, way, blocks):
    """The usual slope, 1 up for 2 along (CubeShape.slope): 20 cubes a block. way: '+x', '-x', '+z', '-z', where it climbs to."""
    out = set()
    for i in range(4 * blocks):
        h = 3 if i % 2 else 2
        y = -4 * d + i // 2
        a = i if way[0] == '+' else 3 - i
        if way[1] == 'x':
            out |= box(4 * x + a, y, 4 * z + 1, 4 * x + a + 1, y + h, 4 * z + 3)
        else:
            out |= box(4 * x + 1, y, 4 * z + a, 4 * x + 3, y + h, 4 * z + a + 1)
    return out


def room(xs, d, zs):
    out = set()
    for x in range(xs[0], xs[1] + 1):
        for z in range(zs[0], zs[1] + 1):
            out |= whole(x, d, z)
    return out


# ---- the nest, in the order it is dug: name, its cubes, how many diggers find room at once, blocks from its middle to the heap ----------

def parts():
    p = []

    def add(key, name, cubes, places, way, after=()):
        cubes = {c for c in cubes if c[1] < 0}      # (a slope's headroom over the ground is air)
        for q in p:
            cubes = cubes - q['cubes']
        p.append(dict(key=key, name=name, cubes=cubes, places=places, way=way, after=after))
    # 1. the first day
    add('way1', "the queen's way in", ramp(5, 1, 0, 1) | whole(4, 1, 0) | ramp(4, 2, 0, 1) | whole(3, 2, 0) | ramp(3, 3, 0, 1) | whole(2, 3, 0), 2, 5)
    add('hall', 'the first hall, 3 by 2', room((-1, 1), 3, (0, 1)), 4, 9, ('way1',))
    # 2. the larder and its door
    add('link', 'small tunnel, hall to larder', tunnel(0, 3, -1, 'z') | tunnel(0, 3, -2, 'z') | tunnel(0, 3, -3, 'z'), 1, 11, ('hall',))
    add('larder', 'the larder, 2 by 2', room((0, 1), 3, (-5, -4)), 3, 13, ('link',))
    add('door2', "the hunters' door", slope(2, 3, -5, '+x', 6), 1, 13, ('larder',))
    # 3. the queen's deep hall
    add('way2', 'the way down', whole(-2, 3, 0) | ramp(-2, 4, 0, 1) | whole(-3, 4, 0) | ramp(-3, 5, 0, 1) | whole(-4, 5, 0) | ramp(-4, 6, 0, 1), 2, 13, ('hall',))
    add('deep', "the queen's hall, 4 by 3", room((-8, -5), 6, (-1, 1)), 5, 19, ('way2',))
    # 4. growing
    add('hall3', 'the first hall grows to 3 by 3', room((-1, 1), 3, (-1, -1)), 3, 9, ('deep',))
    add('back', 'the back door', tunnel(0, 3, 2, 'z') | slope(0, 3, 3, '+z', 6), 1, 12, ('hall',))
    add('loop', "small tunnel, larder to the queen's hall", slope(-6, 6, -4, '+x', 6) | bend(-7, 6, -4) | tunnel(-7, 6, -3, 'z') | tunnel(-7, 6, -2, 'z'), 1, 16, ('larder', 'deep'))
    return p


def table():
    all_, rows = 0, []
    for q in parts():
        n = len(q['cubes'])
        all_ += n
        rows.append((q['name'], n, n / BLOCK, n * 5 / 64))
    rows.append(('all of it', all_, all_ / BLOCK, all_ * 5 / 64))
    return rows


# ---- the digging, a second at a time ----------------------------------------------------------------------------------------------------

LOAD = 64 / 5                                       # cubes a carrier takes: 64 points a pellet, 5 a cube
PILE = 2 * LOAD                                     # a loose pile holds two loads; full: the digger carries it herself
WALK = {'small': .47, 'medium': .65}                # blocks a second in the game, part 1's picks of 23 December; the films: .18 and .22
SWIPE = {'small': 1, 'medium': 2}                   # cubes a swipe
EVERY = 5.0                                         # seconds a swipe, stepping on included (the film)
AT_WORK = .75                                       # my pick: a quarter of the time goes to cleaning, greeting, waiting, finding the place
HANDLE = 10.0                                       # seconds a trip to pack a load (7, the film) and to put it down (3, my pick)


def dig(small, medium, pace=1.0, log=False, carriers_leave=None, order=None):
    """small, medium: the ants that dig or carry (guards and the queen's own are left out). pace: walking, times the game's; the films' is about a third.
    Diggers go where the plan's order has a free place; whoever is left carries. A small ant carries half a load."""
    todo = {q['key']: len(q['cubes']) for q in parts()}
    info = {q['key']: q for q in parts()}
    order = order or [q['key'] for q in parts()]
    piles, t, done, carried = dict.fromkeys(todo, 0.0), 0, {}, 0.0
    ants = [dict(kind='medium', busy=0) for _ in range(medium)] + [dict(kind='small', busy=0) for _ in range(small)]
    diggers_now, turned = 0, 0
    most = 0
    while (any(v > 0 for v in todo.values()) or any(v > .01 for v in piles.values())) and t < 40000:
        open_ = [k for k in order if todo[k] > 0 and all(todo[a] <= 0 for a in info[k]['after'])]
        free = [a for a in ants if a['busy'] <= t]
        # how many should dig: enough that the others can carry what they loosen
        want = 0
        places = []
        rate_need = 0.0
        carry_power = lambda n_m, n_s, way: sum((n_m * LOAD / (2 * way / (WALK['medium'] * pace) + HANDLE), n_s * LOAD / 2 / (2 * way / (WALK['small'] * pace) + HANDLE)))
        for k in open_:
            for _ in range(info[k]['places']):
                r = SWIPE['medium'] / EVERY
                nm, ns = medium - want - 1, small
                if nm < 0 or rate_need + r > carry_power(nm, ns, info[k]['way']) * 1.05:
                    break
                want += 1
                rate_need += r
                places.append(k)
        if not places and open_:
            places = [open_[0]]
        dig_free = [a for a in free if a['kind'] == 'medium']
        n = 0
        for k in places:
            if not dig_free:
                break
            a = dig_free.pop()
            if piles[k] >= PILE:                    # nobody came: she carries it herself
                way = info[k]['way']
                a['busy'] = t + (2 * way / (WALK['medium'] * pace) + HANDLE) / AT_WORK
                got = min(LOAD, piles[k])
                piles[k] -= got
                carried += got
                turned += 1
                continue
            got = min(todo[k], SWIPE['medium'] / EVERY * AT_WORK)
            todo[k] -= got
            piles[k] += got
            a['busy'] = t + 1
            n += 1
            if todo[k] <= 0:
                done[k] = t
        most = max(most, n)
        for a in free:
            if a['busy'] > t:
                continue
            size = LOAD * (1 if a['kind'] == 'medium' else .5)
            ks = [k for k in piles if piles[k] >= size or (todo[k] <= 0 and piles[k] > .01)]
            if not ks:
                continue
            k = max(ks, key=lambda k: piles[k])
            got = min(size, piles[k])
            piles[k] -= got
            carried += got
            a['busy'] = t + (2 * info[k]['way'] / (WALK[a['kind']] * pace) + HANDLE) / AT_WORK
        t += 1
    return dict(done=done, all=max(done.values()), swept=t, most=most, turned=turned)


STEPS = [(i, j, k) for i in (-1, 0, 1) for j in (-1, 0, 1) for k in (-1, 0, 1) if 1 <= abs(i) + abs(j) + abs(k) <= 2]


def check():
    ps = parts()
    air = set().union(*[q['cubes'] for q in ps])

    def free(c):                                    # a free place of 2 x 2 x 2 cubes, as walking asks for
        return all((c[0] + i, c[1] + j, c[2] + k) in air for i in (0, 1) for j in (0, 1) for k in (0, 1))
    start = (18, -4, 1)
    assert free(start)
    seen, todo = {start}, [start]
    while todo:
        x, y, z = todo.pop()
        for i, j, k in STEPS:                       # over a face or over an edge, as docs/plans/half-tunnels-walking.md has it
            n = (x + i, y + j, z + k)
            if n not in seen and free(n):
                seen.add(n)
                todo.append(n)
    reach = {(x + i, y + j, z + k) for x, y, z in seen for i in (0, 1) for j in (0, 1) for k in (0, 1)}
    for q in ps:
        roof = []
        for x, y, z in q['cubes']:
            n, up = 0, y + 1
            while up < 0 and (x, up, z) not in air:
                n, up = n + 1, up + 1
            if n and up >= 0:
                roof.append(n)
        print(f"{q['name']:44s} cubes a 2x2x2 body cannot get into: {len(q['cubes'] - reach):3d}   thinnest roof to the sky: {min(roof) if roof else 'open'} cubes")
    print('open to the sky, blocks (x, z):', sorted({(x // 4, z // 4) for x, y, z in air if y == -1}))
    # the queen as a stiff bar, 22.4 long and 4.5 tall (pixels), down the first ramp: the least room left over her back
    way = {(x, y) for x, y, z in ps[0]['cubes'] | ps[1]['cubes'] if z == 1}

    def floor(px):                                  # the smooth ramp: 45 degrees from x = 6 blocks to x = 3, then level
        return max(-48.0, min(0.0, px - 96.0))
    least = 99.0
    for tail in range(20, 110):
        a = (tail, floor(tail))
        for k in range(1, 400):                     # her head end, 22.4 pixels further down the way
            b = (tail - k * .1, floor(tail - k * .1))
            if math.dist(a, b) >= 22.4:
                break
        # lift the bar until it clears the floor under it, then look at the ceiling over it
        n = 40
        pts = [(a[0] + (b[0] - a[0]) * i / n, a[1] + (b[1] - a[1]) * i / n) for i in range(n + 1)]
        lift = max(floor(x) - y for x, y in pts)
        slant = math.hypot(b[0] - a[0], b[1] - a[1]) / abs(b[0] - a[0])
        for x, y in pts:
            top = y + lift + 4.5 * slant
            c = math.floor(x / 4)
            up = min(math.floor(floor(x) / 4 + .01), -1)
            while up < 0 and (c, up) not in way:    # out of the steps the smoothing takes
                up += 1
            while up < 0 and (c, up) in way:
                up += 1
            if up < 0:
                least = min(least, 4 * up - top)
    print(f'the queen, quite stiff, on the way in: {least:.1f} pixels left over her back at the tightest spot')


def grow(start=20, most=110, days=40, stages=2.5, life=30, lay=8, spots=((0, 6), (2, 18), (3, 21))):
    """stages: days from egg to pale ant; life: days she lives; lay: eggs a day at most; spots: (from day, places for young: one a block of floor)."""
    ages = [i * life / start for i in range(start)]
    young, out, owed = [0.0] * 5, [], 0.0           # five eggs come along
    for q in range(days * 4):                       # a quarter of a day at a time
        day = q / 4
        ages = [a + .25 for a in ages if a + .25 < life]
        young = [y + .25 for y in young]
        ages += [0.0] * sum(y >= stages for y in young)
        young = [y for y in young if y < stages]
        room_ = [n for d, n in spots if d <= day][-1]
        owed += min(lay, 1 + len(ages) / 5) / 4     # she lays as she is fed, and she is fed as there are ants
        while owed >= 1 and len(young) < room_ and len(ages) + len(young) < most:
            young.append(0.0)
            owed -= 1
        owed = min(owed, 1.0)
        if q % 4 == 3:
            out.append((q // 4 + 1, len(ages), len(young)))
    return out


def mins(s):
    return f'{s / 60:5.1f} min = {s / 1200:4.2f} days'


def main():
    if 'check' in sys.argv:
        return check()
    if 'grow' in sys.argv:
        for title, kw in (('as planned', {}), ('no limit on places', dict(spots=((0, 99),))), ('days half as long lived', dict(life=15))):
            print(title, ' '.join(f'day {d}: {a}+{y}' for d, a, y in grow(**kw) if d in (1, 3, 5, 7, 10, 14, 20, 30, 40)))
        return
    if 'time' not in sys.argv:
        for name, n, b, loads in table():
            print(f'{name:44s} {n:5d} cubes {b:6.2f} blocks {loads:6.1f} loads')
        for q in parts():
            xs, ys, zs = zip(*q['cubes'])
            print(f"  {q['key']:7s} x {min(xs) / 4:6.2f} to {(max(xs) + 1) / 4:6.2f}  deep {-(max(ys) + 1) / 4:5.2f} to {-min(ys) / 4:5.2f}  z {min(zs) / 4:6.2f} to {(max(zs) + 1) / 4:6.2f}")
        return
    names = {q['key']: q['name'] for q in parts()}
    for title, args in (('20 ants (4 small and 10 medium work)', dict(small=4, medium=10)),
                        ('20 ants, walking as slow as in the films', dict(small=4, medium=10, pace=.34)),
                        ('100 ants (20 small and 45 medium work)', dict(small=20, medium=45)),
                        ('20 ants, but only 5 medium', dict(small=9, medium=5))):
        r = dig(**args)
        print(f"\n{title}: most diggers at once {r['most']}, a digger had to carry {r['turned']} times")
        for k, s in r['done'].items():
            print(f'   {names[k]:44s} {mins(s)}')


if __name__ == '__main__':
    main()
