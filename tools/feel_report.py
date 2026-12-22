"""The feel report: does a clip have weight and life, or is it stiff? (2026-12-22, the hunting animations)

clip_check.py finds faults (a sliding foot, a part inside another). A clip can pass all of it and still look dead. This
tool measures what usually makes it look so, and prints the same numbers for clips the user has approved, to compare.
It is a pointer to the moment to look at, never a verdict: a clip is judged by its pictures and its video, and by the user.

    python tools/feel_report.py <animal> <clip> [clip ...]          one animal's clips
    python tools/feel_report.py <animal> --duet <name> [name ...]   two animals in one clip, each and together
    python tools/feel_report.py --approved                          the clips the user has approved: the bar
    python tools/feel_report.py --self-test                         the tool on approved clips against stiffened copies
         --sheet 0,0.4,0.9 | --sheet every=0.2   also a picture sheet at those seconds
         --rhythm      the rhythm picture (below)
         --black       the sheet in plain black shapes with no names or times on it, for a critic who must not be told
                       what it shows
         --views side,three,front    --out <file.png>

What is measured (each part's middle, 60 times a second, in sixteenths of a block; "body" is all parts by their size):
  fall      the longest drops of the body: how high, how long, and WHEN in the drop it is fastest (0 the start, 1 the
            end). A falling weight is fastest near its end; an eased, floating one in the middle (0.5). Not for a flier
            coming down on its wings or a cat stepping down on purpose.
  unison    how much every part speeds up and slows down on one beat (1: all together). A living body is a loose crowd, a
            stiff one a drum. It depends on the animal and the move: compare versions of ONE clip, never two animals.
  frozen    the longest time nothing moves at all (a fact, not a fault: dead prey lies still).

How far to trust it (--self-test, 2026-12-22): approved duets against copies of themselves kept to 6 and to 14 of their
poses. Unison told them apart 7 of 8 times both ways; fall 4 of 5 against 6 poses, but only 2 of 6 against 14. Tried and
taken out, as they often liked the stiff copy better: parts stopping at once, movement after a landing, the order head,
chest, hips and tail set off in. So the numbers are the small half of this tool; the sheets and the rhythm picture, looked
at by someone, are the large half.

The rhythm picture (--rhythm): a lane for each main part of each animal, its speed over the clip from left to right, a line
every half second. Look for: humps all at the same place in every lane (a puppet); a prey's jolt with nothing under it in the
hunter's lanes (they are not joined); every hump the same shape and size (no accents); gaps where all lanes are empty.
"""
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import anim_lab as lab  # noqa: E402
import clip_check as cc  # noqa: E402

RATE = 60
STILL = 0.05        # a part slower than this (the animal's own lengths a second) stands still to the eye
MOVING = 0.25       # a part has to have gone this fast to count as stopping
BLACK, PAPER = (12, 12, 12), (246, 243, 236)
# the bar: clips the user has approved in words or by taking them into the game after looking (animal, duet)
APPROVED = [('martial_eagle', 'eagle_snatch'), ('king_baboon_spider', 'spider_take_cricket'),
            ('cheetah', 'cheetah_hunt_sprint'), ('impala', 'impala_spar_1')]


# --- the motion -------------------------------------------------------------------------------------------------------
class Motion:
    """One animal through one clip: each part's middle at every sixtieth of a second."""

    def __init__(self, label, animal, boxes_at, length):
        self.label, self.animal, self.boxes_at, self.length = label, animal, boxes_at, length
        self.n = max(2, round(length * RATE) + 1)
        self.at, self.size = {}, {}
        for k in range(self.n):
            sums = {}
            for bone, corners, _ in boxes_at(min(k / RATE, length)):
                c = [sum(p[i] for p in corners) / len(corners) for i in range(3)]
                w = max(1e-3, max(math.dist(corners[0], p) for p in corners) ** 3)   # (a hidden part is drawn at size 0)
                s = sums.setdefault(bone, [0.0, 0.0, 0.0, 0.0])
                for i in range(3):
                    s[i] += c[i] * w
                s[3] += w
            for bone, s in sums.items():
                self.at.setdefault(bone, []).append([s[i] / s[3] for i in range(3)])
                self.size[bone] = max(self.size.get(bone, 0.0), s[3])
        self.at = {b: rows for b, rows in self.at.items() if len(rows) == self.n}
        whole = sum(self.size[b] for b in self.at)
        self.body = [[sum(self.at[b][k][i] * self.size[b] for b in self.at) / whole for i in range(3)]
                     for k in range(self.n)]
        self.speed = {b: speeds(rows) for b, rows in self.at.items()}
        first = [p for _, cs, _ in boxes_at(0.0) for p in cs]
        self.long = max(1e-3, max(max(p[i] for p in first) - min(p[i] for p in first) for i in range(3)))
        self.still, self.moving = STILL * self.long, MOVING * self.long

    def role(self, key):
        """The part the body plan names for this place on the body, as this model calls it (None: no such part)."""
        plan = self.animal.plan_data
        chain = plan.get('chain', [])
        name = {'head': plan.get('head'), 'chest': plan.get('forebody'), 'hips': plan.get('root'),
                'tail': chain[-1] if chain else None}[key]
        if isinstance(name, dict):
            name = name.get('bone')
        if isinstance(name, list):
            name = name[0] if name else None
        return name if name in self.at else None


def speeds(rows):
    raw = [math.dist(a, b) * RATE for a, b in zip(rows, rows[1:])]
    raw.append(raw[-1])
    return [sum(raw[max(0, k - 1):k + 2]) / len(raw[max(0, k - 1):k + 2]) for k in range(len(raw))]


# --- the measures -----------------------------------------------------------------------------------------------------
def falls(m, least=2.0):
    """The body's drops of at least this height: (start, end, height, when it is fastest 0 to 1), the highest first."""
    y = [p[1] for p in m.body]
    out, k = [], 0
    while k < m.n - 1:
        if y[k + 1] >= y[k] - 0.02:
            k += 1
            continue
        a = k
        while k < m.n - 1 and y[k + 1] < y[k] - 0.005:
            k += 1
        if y[a] - y[k] >= least:
            down = [y[i] - y[i + 1] for i in range(a, k)]
            out.append((a, k, y[a] - y[k], down.index(max(down)) / max(1, len(down) - 1)))
    return sorted(out, key=lambda f: -f[2])


def unison(m):
    """How much every part speeds up and slows down on one beat (1: all together), each part's movement against the body's."""
    own = {b: speeds([[p[i] - c[i] for i in range(3)] for p, c in zip(rows, m.body)]) for b, rows in m.at.items()}
    own = {b: rows for b, rows in own.items() if max(rows) >= m.moving}
    if len(own) < 4:
        return None
    mean = [sum(rows[k] for rows in own.values()) / len(own) for k in range(m.n)]
    got = [r for r in (alike(rows, mean) for rows in own.values()) if r is not None]
    return sum(got) / len(got)


def frozen(m):
    """(seconds, from when): the longest time no part moves at all."""
    best, run = (0, 0), 0
    for k in range(m.n):
        run = run + 1 if all(rows[k] < m.still * 0.5 for rows in m.speed.values()) else 0
        if run > best[0]:
            best = (run, k - run + 1)
    return best[0] / RATE, best[1] / RATE


def alike(a, b):
    ma, mb = sum(a) / len(a), sum(b) / len(b)
    va, vb = sum((x - ma) ** 2 for x in a), sum((x - mb) ** 2 for x in b)
    return sum((x - ma) * (y - mb) for x, y in zip(a, b)) / math.sqrt(va * vb) if va > 1e-6 and vb > 1e-6 else None


# --- the report -------------------------------------------------------------------------------------------------------
def measure(m):
    f = falls(m)
    still, since = frozen(m)
    return {'falls': f[:2], 'unison': unison(m), 'frozen': still, 'frozen_at': since}


def lines_of(m, r):
    out = [f'{m.label}  ({m.length:.2f} s, {len(m.at)} moving parts)']
    for a, b, high, peak in r['falls']:
        out.append(f'  fall      {high / 16:.2f} blocks in {(b - a) / RATE:.2f} s from {a / RATE:.2f} s, '
                   f'fastest at {peak:.2f} of the way (a weight: over 0.6; floating: about 0.5)')
    if r['unison'] is not None:
        out.append(f'  unison    {r["unison"]:.2f}')
    out.append(f'  frozen    {r["frozen"]:.2f} s at the longest, from {r["frozen_at"]:.2f} s')
    return out


def duet_motions(animal, name, warp=None):
    spec = animal.plan_data.get('duets', {}).get(name)
    if not isinstance(spec, dict):
        raise SystemExit(f'the plan of {animal.name} lists no duet "{name}"')
    duet = cc.Duet(animal, name, spec)
    out = []
    for role, actor, clip in (('a', duet.a, duet.clip_a), ('b', duet.b, duet.clip_b)):
        def boxes_at(t, role=role):
            return duet.posed(role, t)[0]
        out.append(Motion(f'{actor.name}:{clip}', actor, stiffened(boxes_at, duet.length, warp) if warp else boxes_at,
                          duet.length))
    return out


def clip_motion(animal, name):
    pl = cc.Played(animal, name)
    to = 16 * animal.px
    return Motion(f'{animal.name}:{name}', animal,
                  lambda t: [(b, [tuple(v * to for v in p) for p in cs], c) for b, cs, c in pl.posed(t)], pl.length)


def stiffened(boxes_at, length, poses):
    """The same clip as a stiff one: only so many of its poses kept, every corner eased from one to the next at once."""
    keep = [boxes_at(length * i / (poses - 1)) for i in range(poses)]

    def at(t):
        x = min(poses - 1 - 1e-9, max(0.0, t / length * (poses - 1)))
        i, f = int(x), x - int(x)
        f = f * f * (3 - 2 * f)
        return [(b, [tuple(u + (v - u) * f for u, v in zip(p, q)) for p, q in zip(cs, ds)], c)
                for (b, cs, c), (_, ds, _) in zip(keep[i], keep[i + 1])]
    return at


def self_test():
    """Each approved duet against two stiffened copies of it (6 poses, and 14): which measures tell them apart."""
    told = {}
    for animal, name in APPROVED:
        real = duet_motions(cc.Animal(animal), name)
        for poses in (6, 14):
            for m, s in zip(real, duet_motions(cc.Animal(animal), name, warp=poses)):
                a, b = measure(m), measure(s)
                row = []
                for key, better in (('unison', -1), ('fall', 1)):
                    u, v = [(r['falls'][0][3] if r['falls'] else None) if key == 'fall' else r[key] for r in (a, b)]
                    if u is None or v is None:
                        continue
                    right = (u - v) * better > 0
                    told.setdefault((key, poses), []).append(right)
                    row.append(f'{key} {u:.2f}/{v:.2f}{"" if right else " (does not tell)"}')
                print(f'{m.label}, {poses} poses, real/stiff:  ' + '   '.join(row))
    print('\nhow often each measure told the real clip from the stiff one:')
    for (key, poses), rows in sorted(told.items()):
        print(f'  {key:9s} {poses:2d} poses  {sum(rows)} of {len(rows)}')
    return 0


# --- the picture sheet ------------------------------------------------------------------------------------------------
def sheet(motions, times, views, path, black):
    cw, ch = 420, 300
    cols = min(5, len(times))
    rows = (len(times) + cols - 1) // cols
    cv = lab.Canvas(cw * cols, ch * rows * len(views))
    cv.rect(0, 0, cw * cols, ch * rows * len(views), PAPER)
    seq = [[c for m in motions for c in m.boxes_at(min(t, m.length))] for t in times]
    for vi, name in enumerate(views):
        view = lab.VIEWS[name]
        pr = [view.project(p) for boxes in seq for _, cs, _ in boxes for p in cs]
        bounds = ((min(p[0] for p in pr) - 4, max(p[0] for p in pr) + 4),
                  (min(p[1] for p in pr) - 4, max(p[1] for p in pr) + 4))
        for k, t in enumerate(times):
            x0, y0 = cw * (k % cols), ch * (vi * rows + k // cols)
            cv.frame(x0, y0, cw, ch)
            fr = lab.Frame(cv, (x0 + 4, y0 + 4, cw - 8, ch - 8), view, bounds)
            fr.boxes([(b, cs, dict.fromkeys(c, BLACK) if isinstance(c, dict) else BLACK) for b, cs, c in seq[k]] if black else seq[k])
            if not black:
                cv.text(x0 + 8, y0 + 8, f'{view.title} {t:.2f} S')
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    cv.save(path)
    return path


def rhythm(motions, path):
    """Each main part's speed over the clip, a lane each, the first animal's in one colour and the second's in another."""
    left, wide, lane = 230, 1300, 34
    rows = []
    for m, colour in zip(motions, ((196, 92, 28), (36, 96, 160))):
        parts = [(k, m.role(k)) for k in ('head', 'chest', 'hips', 'tail')]
        parts += [(f'foot {k}', f) for k, f in m.animal.feet.items()]
        rows += [(m, colour, f'{m.animal.name} {k}', b) for k, b in parts if b in m.at]
    length = max(m.length for m in motions)
    cv = lab.Canvas(left + wide + 20, lane * len(rows) + 40)
    cv.rect(0, 0, left + wide + 20, lane * len(rows) + 40, PAPER)
    for k in range(int(length * 2) + 1):
        x = left + int(wide * k / 2 / length)
        cv.rect(x, 0, 1, lane * len(rows), (205, 200, 190))
        if k % 2 == 0:
            cv.text(x + 3, lane * len(rows) + 10, f'{k // 2} S')
    for i, (m, colour, name, bone) in enumerate(rows):
        top = max(m.speed[bone]) or 1.0
        base = lane * (i + 1) - 3
        cv.text(6, base - 14, name.upper()[:34])
        for x in range(wide):
            t = x / wide * length
            if t <= m.length:
                h = int((lane - 6) * (m.speed[bone][min(m.n - 1, int(t * RATE))] / top) ** 0.6)
                cv.rect(left + x, base - h, 1, h + 1, colour)
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    cv.save(path)
    return path


# --- the command ------------------------------------------------------------------------------------------------------
def main(argv):
    if not argv or argv[0] in ('-h', '--help'):
        print(__doc__)
        return 0
    if argv[0] == '--self-test':
        return self_test()
    if argv[0] == '--approved':
        jobs = [(a, [d], True) for a, d in APPROVED]
        argv = argv[1:]
    else:
        jobs = [(argv[0], [], False)]
        argv = argv[1:]
    times, black, beat, views, out, i = None, False, False, ['side', 'three'], None, 0
    while i < len(argv):
        a = argv[i]
        if a == '--duet':
            jobs[0] = (jobs[0][0], jobs[0][1], True)
        elif a == '--black':
            black = True
        elif a == '--rhythm':
            beat = True
        elif a in ('--sheet', '--views', '--out'):
            i += 1
            if a == '--sheet':
                times = argv[i]
            elif a == '--views':
                views = argv[i].split(',')
            else:
                out = argv[i]
        else:
            jobs[0][1].append(a)
        i += 1
    for name, clips, duet in jobs:
        animal = cc.Animal(name)
        if not clips:
            raise SystemExit('name a clip, or --duet and its name')
        for clip in clips:
            motions = duet_motions(animal, clip) if duet else [clip_motion(animal, clip)]
            for m in motions:
                print('\n'.join(lines_of(m, measure(m))))
            folder = os.path.join(cc.PROJECT, 'references', 'anim_lab', name)
            if beat:
                print('  wrote', rhythm(motions, os.path.join(folder, f'feel_rhythm_{clip}.png')))
            if times:
                length = motions[0].length
                if times.startswith('every='):
                    step = float(times[6:])
                    at = [k * step for k in range(int(length / step) + 1)]
                else:
                    at = [float(x) for x in times.split(',')]
                kind = 'black' if black else 'sheet'
                print('  wrote', sheet(motions, at, views, out or os.path.join(folder, f'feel_{kind}_{clip}.png'), black))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
