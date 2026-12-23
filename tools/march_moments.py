"""The little moments of the march (docs/plans/marching.md): one file each in tools/march_moments/, all with the same few names, so that the film
of the moving house can play any of them in the middle of the stream. A moment is made on coat_film's stage as every driver ant film is.

    python tools/march_moments.py NAME check                 feet that slide, bodies in the ground or in each other, jumps from picture to picture
    python tools/march_moments.py NAME sheet OUT.jpg [t ...]  pictures, from both sides
    python tools/march_moments.py NAME black OUT.jpg [t ...]  the same as black shapes
    python tools/march_moments.py NAME film OUT.mp4 [slow]    real speed, or 3 times slower
    python tools/march_moments.py NAME data OUT.json         as the march plays it
    python tools/march_moments.py list

A file tools/march_moments/<name>.py has
    REASON    what she senses that makes it happen (one sentence)
    TRUE      what of it is seen on real ants and where that is written, what is invented
    PLACE     where on the march it can be: 'stream' (while others go round them), 'edge' (beside the way), 'post' (a guard's place), 'hole', 'riding'
    IN, OUT   {actor: speed} in blocks a second as she comes in and goes out (0: she stands; not named: 0). On the way she walks at HURRY's gait
    scene()   -> (actors, pose_at, seconds)   as in tools/driver_ants_walks.py: pose_at(t) puts every actor in her place (at, yaw, lift) and gives {label: pose}
    marks     optional {name: second}
    HANDS     optional: how many programs work it out side by side, for a long scene
Stage units, y 0 the ground, everybody marches towards -z; the first actor's place at t = 0 is where the moment is put on the way, best (0, 0).
"""
import importlib
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))
sys.path.insert(0, str(TOOLS / 'march_moments'))
from PIL import Image  # noqa: E402

import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402

FPS = 60


def load(name):
    return importlib.import_module(name)


def names():
    return sorted(p.stem for p in (TOOLS / 'march_moments').glob('*.py') if not p.stem.startswith('_'))


READY = {}                                          # a scene once built is kept: a long one is asked for in many parts


def some(job):
    """Some pictures of a scene, one after the other: [{label: (place, {bone: six numbers})}]."""
    name, first, last = job
    if name not in READY:
        READY[name] = load(name).scene()
    actors, pose_at, _ = READY[name]
    out, u = [], 1 / da.PER_BLOCK
    for i in range(first, last):
        ps = pose_at(i / FPS)
        out.append({a.label: ([round(a.at[0] * u, 5), round(a.lift * u, 5), round(a.at[1] * u, 5), round(a.yaw, 2)],
                              {b: [*(round(v, 2) for v in r), *(round(v, 3) for v in q), *(round(v, 3) for v in z if any(abs(w - 1) > 1e-3 for w in z))] for b, (r, q, z) in cf.as_lab(ps.get(a.label, {})).items()}) for a in actors})
    return out


def data(name):
    """Every picture of it, small: per actor the bones that ever move, six numbers each, and her place [x, y, z in blocks, yaw in degrees].
    A scene that says HANDS = n is worked out by n programs side by side (its pose_at must need nothing but t)."""
    m = load(name)
    actors, _, seconds = m.scene()
    n, hands = round(seconds * FPS) + 1, getattr(m, 'HANDS', 1)
    if hands > 1:
        k = 6 * hands
        with ProcessPoolExecutor(hands) as ex:
            pictures_ = [p for l in ex.map(some, [(name, n * i // k, n * (i + 1) // k) for i in range(k)]) for p in l]
    else:
        pictures_ = some((name, 0, n))
    out = {a.label: {'kind': a.name, 'size': a.size / da.SIZE.get(a.name, 1.0), 'bones': {}, 'at': []} for a in actors}
    for i, ps in enumerate(pictures_):
        for label, (at, bones) in ps.items():
            o = out[label]
            o['at'].append(at)
            for b, v in bones.items():
                if b not in o['bones']:
                    o['bones'][b] = [[0] * 6 for _ in range(i)]
                o['bones'][b].append(v)
            for l in o['bones'].values():
                if len(l) <= i:
                    l.append([0] * 6)
    # The film goes in a straight line from one picture's angles to the next: 179 and then -179 would be a whole turn in between.
    # Three angles have a second way to say the same turn, too: whichever is nearer to the picture before. They are counted from how the bone stands in
    # the model, so a bone that stands askew there (the rhinoceros beetle's legs) needs that angle in the second way.
    askew = {a.label: {b['name']: (b.get('rotation') or (0, 0, 0))[1] for b in getattr(a, 'bones', [])} for a in actors}
    near = lambda a, v: v + 360 * round((a - v) / 360)  # noqa: E731
    for label, o in out.items():
        for p, q in zip(o['at'], o['at'][1:]):
            q[3] = round(near(p[3], q[3]), 2)
        for b, l in o['bones'].items():
            y = askew[label].get(b, 0)
            for p, q in zip(l, l[1:]):
                ways = [[near(a, v) for a, v in zip(p, w)] for w in (q[:3], (q[0] + 180, 180 - 2 * y - q[1], q[2] + 180))]
                q[:3] = [round(v, 2) for v in min(ways, key=lambda w: sum(abs(a - v) for a, v in zip(p, w)) + (.01 if w is ways[1] else 0))]
    for o in out.values():
        o['bones'] = {b: l for b, l in o['bones'].items() if any(any(v) for v in l)}
    return {'name': name, 'fps': FPS, 'seconds': seconds, 'actors': out, 'in': getattr(m, 'IN', {}), 'out': getattr(m, 'OUT', {}), 'marks': getattr(m, 'marks', {}), 'place': m.PLACE}


def eyes(actors, k=1.0):
    """Two cameras that take in everybody: from beside and before them, and from the other side, high."""
    xs, zs = [a.at[0] for a in actors], [a.at[1] for a in actors]
    x, z = (min(xs) + max(xs)) / 2, (min(zs) + max(zs)) / 2
    r = (max(max(xs) - min(xs), max(zs) - min(zs)) + 20 * max(a.size for a in actors)) * k
    return [{'from': [x + 2.1 * r, 1.0 * r, z - 1.5 * r], 'to': [x, 2, z], 'fov': 24}, {'from': [x - 1.4 * r, 1.9 * r, z + 1.2 * r], 'to': [x, 1, z], 'fov': 24}]


def glide(m, actors, pose_at, seconds):
    """The camera goes along softly: the middle of where they are over a second."""
    look = getattr(m, 'eye', None)

    def at(s, t):
        if look:
            pose_at(t)
            return look(t)
        ks = []
        for d in (-.5, -.25, 0, .25, .5):
            pose_at(min(seconds, max(0, t + d)))
            ks.append(eyes(actors))
        return [{'from': [sum(k[c]['from'][i] for k in ks) / 5 for i in range(3)], 'to': [sum(k[c]['to'][i] for k in ks) / 5 for i in range(3)], 'fov': 24} for c in (0, 1)]
    return at


def pictures(name, out, times=None, black=False):
    m = load(name)
    actors, pose_at, seconds = m.scene()
    times = times or [seconds * i / 11 for i in range(12)]
    pose_at(times[0])
    view = glide(m, actors, pose_at, seconds)
    ims = []
    with cf.Stage(actors, eyes(actors), (480, 330), black=black, ground=da.PER_BLOCK / 16) as s:
        for t in times:
            s.cams = view(s, t)
            for im in s.pictures(pose_at(t)):
                ims.append((t, im))
    cols = 4
    sheet = Image.new('RGB', (480 * cols, 330 * math.ceil(len(ims) / cols)))
    for i, (t, im) in enumerate(ims):
        cf.ImageDraw.Draw(im).text((8, 6), f'{t:.2f}', fill=(0, 0, 0), font=cf.font(16)) if hasattr(cf, 'ImageDraw') else None
        sheet.paste(im, (480 * (i % cols), 330 * (i // cols)))
    sheet.save(out, quality=90)
    print(out)


def film(name, out, slow=None):
    m = load(name)
    actors, pose_at, seconds = m.scene()
    pose_at(0)
    view = glide(m, actors, pose_at, seconds)
    with cf.Stage(actors, eyes(actors), (600, 440), ground=da.PER_BLOCK / 16) as s:
        def at(t):
            t = t / (slow or 1)
            s.cams = view(s, t)
            return pose_at(t)
        print(s.film(at, seconds * (slow or 1), Path(out), slow=None, title=name + (f'  {slow:g} times slower' if slow else '  real speed')))


def check(name, fps=30):
    m = load(name)
    actors, pose_at, seconds = m.scene()
    bones = {a.label: a.data()['bones'] for a in actors}
    was, slide, low, jump, deep = {}, {}, {}, {}, {}
    import driver_ants_walks as ws
    for i in range(round(seconds * fps) + 1):
        t = i / fps
        ps, bx = pose_at(t), {}
        for a in actors:
            p = ps.get(a.label, {})
            bx[a.label] = ws.boxes(a, p, bones[a.label])
            l = min(b[2][1] for b in bx[a.label])
            if l < low.get(a.label, (9,))[0]:
                low[a.label] = (round(l, 2), round(t, 2))
            if hasattr(a, 'tip'):
                for k in da.LEGS:
                    q = a.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', a.tip[k], p)
                    o = was.get((a.label, k))
                    if o and q[1] < .55 * a.size and o[1] < .55 * a.size:      # down in both pictures
                        d = math.dist(q, o) / a.size
                        if d > slide.get(a.label, (0,))[0]:
                            slide[a.label] = (round(d, 2), k, round(t, 2))
                    was[a.label, k] = q
            flat = cf.as_lab(p)
            o = was.get(a.label)
            for b, v in flat.items():
                if o and b in o and 'leg' not in b:
                    d = max(abs((x - y + 180) % 360 - 180) for x, y in zip(v[0], o[b][0]))
                    if d > jump.get(a.label, (0,))[0]:
                        jump[a.label] = (round(d, 1), b, round(t, 2))
            was[a.label] = flat
        labels = list(bx)
        for x in range(len(labels)):
            for y in range(x):
                for bn, bp, b0, b1 in bx[labels[x]]:
                    for cn, cp, c0, c1 in bx[labels[y]]:
                        if all(b0[j] < c1[j] and c0[j] < b1[j] for j in range(3)):
                            d = ws.deep(bp, cp)
                            k = (labels[x], labels[y])
                            if d > deep.get(k, (0.05,))[0]:
                                deep[k] = (round(d, 2), bn, cn, round(t, 2))
    print('most a foot on the ground moves in a picture (her own units; a swing just begun counts too):', slide)
    print('lowest point (stage units, 0 is the ground):', low)
    print('fastest turn of a joint, degrees a picture:', jump)
    print('deepest in each other (stage units):', deep or 'nowhere')


if __name__ == '__main__':
    a = sys.argv[1:]
    if not a or a[0] == 'list':
        for n in names():
            print(n, '-', load(n).REASON)
    elif a[1] == 'check':
        check(a[0])
    elif a[1] in ('sheet', 'black'):
        pictures(a[0], a[2], [float(v) for v in a[3:]] or None, a[1] == 'black')
    elif a[1] == 'film':
        film(a[0], a[2], 3.0 if 'slow' in a[3:] else None)
    elif a[1] == 'data':
        Path(a[2]).write_text(json.dumps(data(a[0]), separators=(',', ':')), encoding='utf-8')
    else:
        raise SystemExit(__doc__)
