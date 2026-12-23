"""Driver ants, batch 1, On the road: the key poses of the three scenes, as pictures and as black shapes.
The stories: docs/plans/driver-ants-animations.md.   python tools/driver_ants_road.py OUT [hurry|guard|baby ...]

A moment is {who: (at, yaw, words of the pose kit)}; stage units; she walks towards -z.
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from PIL import Image, ImageDraw  # noqa: E402

import coat_film as cf  # noqa: E402
import driver_ants as da  # noqa: E402

TRIPOD = {'l1': 0, 'r2': 0, 'l3': 0, 'r1': .5, 'l2': .5, 'r3': .5}


def step(t, reach=3.0, lift=1.4, down=.55, **more):
    """The feet at t of a stride (0 to 1), three down while three swing."""
    feet = {}
    for k, off in TRIPOD.items():
        u = (t + off) % 1
        if u < down:
            feet[k] = (0, 0, reach * (.5 - u / down))
        else:
            v = (u - down) / (1 - down)
            feet[k] = (0, lift * 4 * v * (1 - v), reach * (v - .5))
    for k, d in more.items():
        feet[k] = tuple(a + b for a, b in zip(feet[k], d))
    return feet


def jaw_point(ant, pose, back=0.0):
    """The middle between her jaws, on the stage; back: towards the mouth from the tips (0 to 1)."""
    out = []
    for s in 'lr':
        b = ant.model.by['mandible_' + s]
        root = b['pivot']
        far = min(b['cubes'], key=lambda c: c['origin'][2])
        tip = [far['origin'][i] + far['size'][i] / 2 for i in range(3)]
        p = [t + (r - t) * back for t, r in zip(tip, root)]
        out.append(ant.world('mandible_' + s, p, pose))
    return [(a + b) / 2 for a, b in zip(*out)]


def held(grub, pose, bone, spot, where):
    """Moves the grub so that this spot of it is at this place of the stage."""
    grub.at, grub.lift = (0.0, 0.0), 0.0
    p = grub.world(bone, spot, pose)
    grub.at, grub.lift = (where[0] - p[0], where[2] - p[2]), where[1] - p[1]


def feeler_tip(ant, pose, side):
    b = ant.model.by[f'antenna_{da.SIDE[side]}_2']
    far = min(b['cubes'], key=lambda c: c['origin'][2])
    return ant.world(b['name'], [far['origin'][i] + far['size'][i] / 2 for i in range(3)], pose)


# --- the scenes: (title, {who: (at, yaw, pose words)}) ------------------------------------------------------------------
def hurry():
    cast = [da.Ant('soldier'), da.Ant('small'), da.Ant('medium')]
    walk = dict(up=.5)

    def big(t, **kw):
        return {**walk, 'feet': step(t, 4.2, 1.7), **kw}

    def tiny(t, **kw):
        return dict(up=-.1, feet=step(t, 3.4, 1.0), feelers=((8, 14), (-8, 6)), **kw)

    def mid(t, **kw):
        return dict(up=.2, feet=step(t, 3.6, 1.3), feelers=((4, 10), (-6, 16)), **kw)
    return cast, 'quarter', (0, 2.4, -6.5), 1.36, [
        ('the little one catches up', {'soldier': ((0, 0), 0, big(.10, head=(-4, 5, 0), feelers=((6, 16), (-10, 4)))),
                                       'small': ((.6, 15.5), 0, tiny(.3)), 'medium': ((-5, -17), 0, mid(.6))}),
        ('and does not slow down', {'soldier': ((0, -1.5), 0, big(.42, up=.9, head=(-5, -4, 0), feelers=((-4, 26), (8, 8)))),
                                    'small': ((.4, 7.5), 0, tiny(.8)), 'medium': ((-5, -18), 0, mid(.1))}),
        ('right under her', {'soldier': ((0, -3), 0, big(.70, up=1.5, head=(3, 6, 0), feelers=((-14, 30), (-6, 12)))),
                             'small': ((.3, -1.5), 0, tiny(.2)), 'medium': ((-5, -19), 0, mid(.55))}),
        ('a feeler dips to touch her', {'soldier': ((0, -4.5), 0, big(.98, up=1.2, head=(-3, 9, 3), feelers=((-34, -16), (6, 10)), tips=((-30, -14), (0, 6)))),
                                        'small': ((2.6, -13.2), 6, tiny(.75)), 'medium': ((-5, -20.5), 0, mid(.0))}),
        ('and she is off again', {'soldier': ((0, -6), 0, big(.25, head=(-4, 2, 0), feelers=((10, 6), (-6, 10)))),
                                  'small': ((3.4, -19.5), 4, tiny(.35)), 'medium': ((-5, -22.5), 0, mid(.45))}),
    ]


def guard():
    cast = [da.Ant('soldier'), da.Ant('small'), da.Ant('small', label='b'), da.Ant('small', label='c'), da.Ant('medium')]
    wide = {'l1': (.7, 0, .5), 'r1': (-.7, 0, .5)}

    def tiny(t, **kw):
        return dict(up=-.1, feet=step(t, 3.4, 1.0), feelers=((8, 14), (-8, 6)), **kw)

    def trail(i, bump=None):                          # the traffic behind her, along the stage's x
        x = i * 7.0
        out = {'b': ((-16 + x, 12.5), -90, tiny(.1 + i * .3)), 'medium': ((2 + x * .9, 16), -90, dict(up=.2, feet=step(.4 + i * .23, 3.6, 1.3))),
               'c': ((-31 + x, 14.5), -90, tiny(.6 + i * .3)), 'small': bump or ((-26 + x, 11), -90, tiny(.3 + i * .3))}
        return out
    up4 = dict(pitch=20, up=1.1, chest=(7, 0, 0), head=(4, 0, 0), jaws=38, waist=(-14, 0, 0), belly=(10, 0, 0))
    return cast, 'face', (1, 3.8, 0), 1.12, [
        ('nothing yet, two feelers looking', {'soldier': ((0, 0), 0, dict(up=-.4, head=(-9, 4, 0), feelers=((-6, 24), (12, 4)))), **trail(0)}),
        ('something. both feelers stop', {'soldier': ((0, 0), 0, dict(up=.1, head=(3, 0, 0), feelers=((20, -4), (20, -4)), tips=((14, 0), (14, 0)))), **trail(1)}),
        ('she plants her feet and rises', {'soldier': ((0, 0), 0, dict(pitch=14, up=1.2, chest=(8, 0, 0), head=(-6, 0, 0), jaws=8, waist=(-6, 0, 0), feet=wide,
                                                                        feelers=((14, 10), (14, 10)))), **trail(2)}),
        ('and holds', {'soldier': ((0, 0), 0, dict(**up4, feet={'l1': (1.9, 3.6, -.6), 'r1': (-.6, 2.6, 1.2)}, feelers=((26, 22), (26, 22)))), **trail(3)}),
        ('bump. who is it? one feeler asks', {'soldier': ((0, 0), 0, dict(**up4, feet={'l1': (1.9, 3.6, -.6), 'r1': (-.6, 2.6, 1.2)},
                                                                           feelers=((-78, 0), (26, 22)), tips=((-22, 0), (10, 0)))),
                                               **trail(4, bump=('feeler', 168, dict(pitch=34, up=2.0, head=(14, 0, 0), feelers=((30, 0), (16, 10)), tips=((30, 0), (15, 0)), waist=(-20, 0, 0),
                                                                                    feet={'l1': (0, 1.6, .8), 'r1': (0, 2.4, 1.0)})))}),
    ]


def baby():
    cast = [da.Ant('medium'), da.Grub('grub_mature', size=.5, label='grub'), da.Ant('small')]
    return cast, 'quarter', (0, 1.7, .8), .74, [
        ('she finds the baby', {'medium': ((0, 7.6), 0, dict(up=.2, head=(-6, 0, 0), jaws=6, feelers=((-10, -8), (8, 12)))),
                                'grub': ('ground', 0, dict()), 'small': ((-9, 6), 0, dict(feet=step(.2)))}),
        ('stands over it and takes hold', {'medium': ((0, 0), 0, dict(pitch=10, up=2.2, head=(-42, 0, 0), jaws=16, waist=(-4, 0, 0), feelers=((-10, 24), (-10, 24)))),
                                           'grub': ('ground', 0, dict()), 'small': ((-7, 7), 0, dict(feet=step(.5)))}),
        ('up! but the back end drags', {'medium': ((0, 0), 0, dict(pitch=16, up=2.5, head=(-34, 0, 0), jaws=16, waist=(-10, 0, 0), feelers=((6, 20), (6, 20)),
                                                                   feet={'l1': (.4, 1.6, 1.4)})),
                                        'grub': ('jaws', 0, dict(pitch=14, curl=-6)), 'small': ((-4, 8.4), 0, dict(feet=step(.8), feelers=((20, 0), (20, 0))))}),
        ('a sister takes the back', {'medium': ((0, 0), 0, dict(pitch=14, up=2.5, head=(-34, 0, 0), jaws=16, waist=(-22, 0, 0), feelers=((6, 20), (6, 20)))),
                                     'grub': ('jaws', 0, dict(pitch=8, curl=-4)), 'small': ('tail', 0, dict(head=(4, 0, 0), jaws=24, feelers=((14, 26), (14, 26))))}),
        ('and they go, in step', {'medium': ((0, 0), 0, dict(pitch=14, up=2.6, head=(-34, 0, 0), jaws=16, waist=(-22, 0, 0), feelers=((14, 12), (2, 18)), feet=step(.3, 3.4, 1.2))),
                                  'grub': ('jaws', 0, dict(pitch=4)), 'small': ('tail', 0, dict(up=.3, head=(8, 0, 0), jaws=24, feelers=((14, 26), (14, 26)), feet=step(.3, 3.4, 1.0)))}),
    ]


def moments_of(name):
    """Each moment of a scene with everybody posed and put in place: (number, title, {label: pose}, who is in it)."""
    cast, *_, moments = globals()[name]()
    by = {a.label: a for a in cast}
    yield by
    for n, (title, who) in enumerate(moments):
        poses, late = {}, []
        for label, (place, yaw, kw) in who.items():
            a = by[label]
            a.yaw, a.lift = yaw, 0.0
            poses[label] = a.pose(**kw)
            if isinstance(a, da.Ant) and a.missed:
                print(name, n + 1, label, 'cannot reach', a.missed)
            if isinstance(place, str):
                late.append((label, place))
            else:
                a.at = place
        for label, place in late:
            if place == 'ground':                       # where she will pick it up: the same spot before and after
                m = by['medium']
                keep, m.at = m.at, (0.0, 0.0)
                j = jaw_point(m, m.pose(**moments[1][1]['medium'][2]), .25)
                m.at = keep
                held(by['grub'], poses['grub'], 'fold_0', (0, 2.6, -3.2), j)
                by['grub'].lift = 0.0
            elif place == 'feeler':
                want = feeler_tip(by['soldier'], poses['soldier'], 'l')
                by[label].at = (0, 0)
                q = feeler_tip(by[label], poses[label], 'l')
                by[label].at = (want[0] - q[0], want[2] - q[2])
                if abs(want[1] - q[1]) > .1:
                    print(name, n + 1, 'the feelers miss by', round(want[1] - q[1], 2))
            elif place == 'jaws':
                held(by['grub'], poses['grub'], 'fold_0', (0, 2.6, -3.2), jaw_point(by['medium'], poses['medium'], .25))
            else:
                g = by['grub'].world('fold_7', (0, 1.4, 6.0), poses['grub'])
                by[label].at = (0, 0)
                j = jaw_point(by[label], poses[label], .2)
                by[label].at = (g[0] - j[0], g[2] - j[2])
        yield n, title, poses, who


def shoot(name, out, size=(760, 500), cams=None, black=False, only=None, tag=''):
    _, view, at, near, _ = globals()[name]()
    walk = moments_of(name)
    cast = list(next(walk).values())
    cams = cams or [view]
    with da.stage(cast, cams, at, near, size, black) as s:
        rows = []
        for n, title, poses, who in walk:
            if only and n + 1 not in only:
                continue
            hid = {a.label: {b['name'] for b in a.bones} for a in cast if a.label not in who}
            rows.append((title, s.pictures(poses, hidden=hid)))
    w, h = size
    im = Image.new('RGB', (w * len(rows), h * len(cams)), 'white')
    d, f = ImageDraw.Draw(im), cf.font(22)
    for i, (title, pics) in enumerate(rows):
        for c, p in enumerate(pics):
            im.paste(p, (i * w, c * h))
        t = f'{i + 1}  {title}'
        d.rectangle([i * w + 6, 6, i * w + 22 + d.textlength(t, font=f), 38], fill=(28, 26, 24))
        d.text((i * w + 14, 9), t, font=f, fill=(240, 236, 228))
    path = Path(out) / f'{name}{"-black" if black else ""}{tag or ("-" + "-".join(cams) if len(cams) > 1 else "")}.png'
    im.save(path)
    return path


if __name__ == '__main__':
    if len(sys.argv) < 2:
        raise SystemExit(__doc__)
    for n in sys.argv[2:] or ['hurry', 'guard', 'baby']:
        print(shoot(n, sys.argv[1]))
        print(shoot(n, sys.argv[1], black=True))
