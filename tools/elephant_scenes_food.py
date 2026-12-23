"""You, food and the elephant's trunk (2026-12-23): 'sniff' (it smells a player who stands still), 'flinch' (the player moves all
at once), 'pick' (a fig from over its head). The hand-feeding is Apple in elephant_trunk_scenes.py. Look: an elephant that holds its
open nostrils to a car window, and one that throws its head right back so its trunk stands straight up into a tree.

    python tools/elephant_scenes_food.py sniff|flinch|pick <folder> [--stills] [cow|tusker]
    python tools/elephant_scenes_food.py check                 # the tip on its mark, the trunk clear of jaw, tusks and player
"""
import json
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import elephant_trunk_scenes as ets  # noqa: E402
import hunt_film as hf  # noqa: E402
import water_spray  # noqa: E402,F401  (its see-through boxes, for the breath)
from elephant_trunk_scenes import AWAY, box, bump, keyed, smooth  # noqa: E402
from model_parts import euler, mat_mul, mat_vec, transpose, vadd, vsub  # noqa: E402

IDLE = [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0]
PLAYER = 'c69076,c69076,2aa7a7,c69076,4a2f1b,3a3f8f,3a3f8f'


def face(shut, ear, neck, head, jaw=0.0, more=None):
    """The head's own part of a scene, in the words the scenes share."""
    out = {'neck': ((neck, 0, 0),), 'head': ((head, 0, 0),), 'jaw': ((jaw, 0, 0),), 'ear_l': ((0, ear, 0),), 'ear_r': ((0, -ear, 0),),
           'lid_l': ((0, 0, 0), (0, -3.1 * shut, 0)), 'lid_r': ((0, 0, 0), (0, -3.1 * shut, 0))}
    out.update(more or {})
    return out


def player(z=-99.0, hop=0.0, arms=0.0):
    """Minecraft's player (1.8 blocks) facing the elephant, his arms down; arms: thrown up this far (degrees)."""
    R, out = euler((arms, 0, 0)), []
    for x in (-5.4, 5.4):
        sh = [x, 20.5 + hop, z]
        out.append(box(vadd(sh, mat_vec(R, [0, -4.3, 0])), (1.8, 5.4, 1.8), R))
    return out + [box([0, 16.2 + hop, z], (3.6, 5.4, 1.8)), box([0, 25.2 + hop, z], 3.6), box([0, 28.0 + hop, z], (3.75, 1.0, 3.75)),
                  box([-1.8, 5.4 + hop, z], (1.75, 5.4, 1.8)), box([1.8, 5.4 + hop, z], (1.75, 5.4, 1.8))]


class Sniff:
    """Curious but careful: the trunk comes out low, waits, smells the face, goes down to a hand, comes back up, and huffs."""
    length, zoom, look = 9.4, 1.08, ([0, 34, -76], [10, 33, 42])
    FACE, HAND, HUFF = [0.0, 25.4, -95.4], [5.4, 12.6, -97.2], 7.0
    SNIFFS = (2.95, 3.27, 3.59, 5.15, 5.45)
    aim = [(0.00, IDLE),
           (0.95, [2, 11, -70, -45, 0, 0, -1, -.4, 1.0, .5, 1, 0]),
           (1.70, [3, 18, -80, -92, -.1, 0, -1, -.45, 1.0, .5, 1, 0]),
           (2.15, [2, 18, -79.5, -92, -.1, 0, -1, -.45, 1.0, .5, 1, 0]),
           (2.85, [-1.5, 25.5, -90, -108, .1, 0, -1, -.5, 1.06, .5, 1, 0]),
           (3.35, [1.5, 24, -91.2, -100, -.1, 0, -1, -.5, 1.06, .5, 1, 0]),
           (3.95, [0, 26, -90.8, -108, 0, 0, -1, -.5, 1.06, .5, 1, 0]),
           (5.00, [5.6, 13.6, -92.2, -80, .05, 0, -1, -.4, 1.04, .5, 1, 0]),
           (5.65, [5.0, 12.4, -92.6, -84, .05, 0, -1, -.4, 1.04, .5, 1, 0]),
           (6.50, [0, 24.5, -89.5, -104, 0, 0, -1, -.5, 1.04, .5, 1, 0]),
           (6.88, [0, 23.6, -87.5, -100, 0, 0, -1, -.5, 1.02, .5, 1, 0]),
           (7.08, [0, 25.0, -90.4, -106, 0, 0, -1, -.5, 1.05, .5, 1, 0]),
           (7.80, [0, 14, -76, -50, 0, 0, -1, -.5, 1.0, .5, 1, 0]),
           (8.80, IDLE)]

    def swell(self, t, i):
        """Each sniff draws the end of the trunk in a little; the huff runs down it as one bulge."""
        draw = sum(bump(t, a, a + .24) for a in self.SNIFFS)
        down = max(0.0, 1 - abs((t - (self.HUFF - .34)) / .055 - i))
        return (-.07 * draw if i > 3 else 0.0) + .13 * down

    def head(self, t):
        low = keyed([(.2, 0), (1.6, .3), (2.9, .4), (4.0, .4), (5.0, .5), (5.65, .5), (6.5, .4), (7.1, .4), (8.2, 0)], t)   # (the tusker's tusks nearly touch the ground)
        keen = keyed([(.1, 0), (.8, 1), (6.9, 1), (7.4, 0)], t)
        puff = bump(t, 6.65, 7.05) - 1.3 * bump(t, 6.98, 7.35)
        nod = sum(bump(t, a, a + .24) for a in self.SNIFFS)
        flap = bump(t, 7.3, 8.1) + bump(t, 8.1, 8.9) * .8
        shut = max(bump(t, 1.9, 2.15), bump(t, 4.3, 4.55), .75 * bump(t, 6.9, 7.5), bump(t, 8.3, 8.55))
        side = keyed([(4.0, 0), (5.0, 1), (5.65, 1), (6.5, 0)], t)
        return face(shut, 14 * keen + 16 * flap, 5 * low - 2 * puff, 6 * low - 2.5 * puff + .7 * nod, 3 * bump(t, 6.95, 7.3),
                    {'head': ((6 * low - 2.5 * puff + .7 * nod, 4 * side, 1.2 * side),)})

    def props(self, el):
        r = random.Random(5)
        bits = [([r.gauss(0, 1) for _ in range(3)], r.uniform(.5, 1), r.uniform(0, .12)) for _ in range(26)]

        def breath(t):
            pose = el.pose(self, self.HUFF)
            tip, out = el.tip(pose), []
            for way, size, late in bits:
                f = (t - self.HUFF - late) / .75
                far = 9 * (1 - (1 - f) ** 3) if 0 < f < 1 else 0
                out.append(box([tip[0] + way[0] * far * .28, tip[1] + way[1] * far * .22 + 2.5 * f, tip[2] - far * .62 - .5], size * (.5 + f) * (1 - f) ** .5)
                           if 0 < f < 1 else box(AWAY, 0))
            return out
        return [hf.Actor(f'prop:{PLAYER}', lambda t: player()), hf.Actor('water:26:0.35', breath)]


class Flinch:
    """It is smelling a face; the player jumps. The trunk is out of reach before anything else moves, then the ears are out."""
    length, zoom, look = 4.4, 1.08, Sniff.look
    AT = 1.0
    aim = [(0.00, [0, 25.5, -90.8, -106, 0, 0, -1, -.5, 1.05, .5, 1, 0]),
           (1.10, [0, 25.5, -90.8, -106, 0, 0, -1, -.5, 1.05, .5, 1, 0]),
           (1.45, [0, 21, -66, 40, 0, 0, -1, -1.0, .92, .5, 1, 0]),
           (1.85, [0, 24, -63, 75, 0, 0, -1, -1.1, .9, .5, 1, 0]),
           (2.70, [0, 23, -63, 70, 0, 0, -1, -1.1, .9, .5, 1, 0]),
           (3.80, IDLE)]

    def head(self, t):
        t -= self.AT
        low = keyed([(0, .4), (.35, 0)], t)
        back = keyed([(.05, 0), (.4, 1), (1.6, .8), (2.7, 0)], t)
        wide = keyed([(.08, 0), (.42, 1), (1.7, .9), (2.7, 0)], t)
        return face(max(bump(t, .05, .3), bump(t, 1.7, 1.95)), 14 + 26 * wide - 14 * smooth((t - 1.7) / 1.0), 5 * low - 6 * back, 6 * low - 6 * back, 0.0,
                    {'chest': ((-1.2 * back, 0, 0),)})

    def props(self, el):
        def stage(t):
            t -= self.AT
            hop = 9 * max(0.0, math.sin(math.pi * t / .5)) if 0 < t < .5 else 0.0
            return player(hop=hop, arms=-150 * keyed([(0, 0), (.16, 1), (.6, 1), (1.0, 0)], t))
        return [hf.Actor(f'prop:{PLAYER}', stage)]


def _figs():
    """The game's own ripe fig bunch: its boxes (middle, half size) about the block's middle at its top, and their colours."""
    from PIL import Image
    assets = ets.GEO.parent.parent
    model = json.load(open(assets / 'models/block/fig_bunch_ripe_0.json', encoding='utf-8'))
    out = []
    for e in model['elements']:
        a, b, f = e['from'], e['to'], next(iter(e['faces'].values()))
        name = model['textures'][f['texture'][1:]]
        im = Image.open(assets / f"textures/{name.split(':')[1]}.png").convert('RGBA')
        u = sorted((f['uv'][0], f['uv'][2])), sorted((f['uv'][1], f['uv'][3]))
        px = im.getpixel((min(im.width - 1, int(sum(u[0]) / 32 * im.width)), min(im.height - 1, int(sum(u[1]) / 32 * im.height))))
        out.append(([(p + q) / 2 - (8, 16, 8)[i] for i, (p, q) in enumerate(zip(a, b))], [abs(q - p) / 2 for p, q in zip(a, b)], '%02x%02x%02x' % px[:3]))
    return out


class Pick:
    """Its head goes right back and the trunk stands up into the crown, feels about, closes on a bunch, pulls till it snaps, and eats."""
    length, zoom, look = 9.8, 1.0, ([0, 68, -58], [10, 66, 62])
    FRUIT = [0.0, 111.0, -70.0]                             # the bunch's lowest figs: the fingers close round them
    TAKE, SNAP, EAT = 3.35, 4.02, 6.12
    aim = [(0.00, IDLE),
           (0.80, [0, 20, -74, -40, 0, 0, -1, -.6, 1.0, .5, 1, 0]),
           (1.55, [3, 66, -90, -128, 0, 0, -.7, -1, 1.02, .5, 1, 0]),    # one bow, forward and then up: were the face's way and
           (2.15, [6, 101, -80, -174, -.12, 0, .1, -1, 1.04, .5, 1, 0]),  # the tip's the same, its slack would fold into an elbow
           (2.62, [-6, 103, -75, 176, .12, 0, .2, -1, 1.04, .5, 1, 0]),
           (3.15, [0, 109.5, -70, 174, 0, 0, .25, -1, 1.05, .5, 1, 0]),
           (3.45, [0, 109.5, -70, 174, 0, 0, .25, -1, 1.05, .5, 1, 0]),
           (3.72, [0, 105.0, -71, 174, 0, 0, .25, -1, 1.0, .5, 1, 0]),
           (3.86, [0, 106.2, -71, 174, 0, 0, .25, -1, 1.0, .5, 1, 0]),
           (4.12, [0, 95, -80, -174, 0, 0, 0, -1, 1.0, .5, 1, 0]),
           (4.95, [0, 42, -84, -25, 0, 0, .1, -1, 1.0, .5, 1, 0]),
           (5.85, [0, 37.5, -54.0, 165, 0, 0, -1, -2.2, .92, .4, 1, 1]),
           (6.18, [0, 41.0, -52.5, 165, 0, 0, -1, -2.2, .92, .4, 1, 1]),
           (7.10, [0, 14, -56, 40, 0, 0, -1, -.4, .95, .4, 1, 0]),
           (8.10, IDLE)]
    CHEW = (6.65, 7.2, 7.75, 8.3, 8.85)

    def pull(self, t):
        """How far the branch is dragged down (pixels), and how it swings when it is let go."""
        if t < self.SNAP:
            return keyed([(3.45, 0), (3.72, 4.0), (3.86, 3.0), (self.SNAP, 7.0)], t)
        s = t - self.SNAP
        return 7.0 * math.cos(s * 17) * math.exp(-s * 3.2)

    def head(self, t):
        up = keyed([(.6, 0), (2.0, 1), (4.0, 1), (5.2, 0)], t)
        lift = keyed([(5.0, 0), (5.8, 1), (6.25, 1), (7.0, 0)], t)
        tug = bump(t, 3.5, 3.82) + 1.5 * bump(t, 3.84, 4.3)
        gape = keyed([(5.0, 0), (5.75, 1), (6.15, 1), (6.5, 0)], t)
        chew = sum(bump(t, a, a + .5) for a in self.CHEW)
        ear = 8 * up + 16 * (bump(t, 6.9, 7.8) + bump(t, 7.8, 8.7))
        shut = max(.45 * up, bump(t, self.SNAP, self.SNAP + .3), .85 * smooth((t - 6.4) / .3) * (1 - smooth((t - 9.0) / .4)))
        return face(shut, ear, -11 * up - 4 * lift + 2 * tug, -17 * up - 8 * lift + 2.5 * tug + 2.5 * chew, 29 * gape + 15 * chew + 6 * up,
                    {'jaw': ((29 * gape + 15 * chew + 6 * up, 0, 5 * math.sin(t * 5.7) * min(1, chew)),), 'tongue': ((9 * gape, 0, 0),),
                     'chest': ((-1.4 * up + .8 * tug, 0, 0),)})

    def props(self, el):
        figs, r = _figs(), random.Random(11)
        low = min(m[1] - h[1] for m, h, _ in figs)
        top = [self.FRUIT[0], self.FRUIT[1] - low - 2.5, self.FRUIT[2]]       # the block's top, where it hangs from its limb
        greens = ['586f2c', '4e6327', '637e31', '5e772e', '465a24']
        crown = []
        for x in range(-2, 3):
            for z in range(-1, 3):
                for y in range(0, 2):
                    if (x or z) and r.random() < .78 or y:
                        crown.append(([x * 16 + 0.0, y * 16 + 8.0, -z * 16 + 0.0], 7.9, r.choice(greens)))
        wood = [([0, 5, -34], (4.5, 4.5, 42), 'd0bf9c'), ([0, 5, 0], (3.2, 3.2, 10), 'c7b592')]
        fall = [([r.uniform(-14, 14), r.uniform(-2, 6), r.uniform(-12, 12)], r.uniform(0, 1.2), r.uniform(0, 6)) for _ in range(12)]
        look = ','.join([c for *_, c in wood + crown] + [c for *_, c in figs] + [r.choice(greens) for _ in fall])

        def tip_of(t):
            pose = el.pose(self, t)
            return el.tip(pose), el.frame(pose, 'trunk_7')[0]
        tip0, R0 = tip_of(self.TAKE)

        def stage(t):
            dip = self.pull(t)
            share = lambda z: max(.15, min(1.0, 1 + z / 90))                  # its far end hardly moves
            out = [box([top[0] + m[0], top[1] + m[1] - dip * share(m[2]), top[2] + m[2]], h) for m, h, _ in wood + crown]
            if t < self.TAKE:
                at, R = top, None
            else:
                tip, R = tip_of(t)
                R = mat_mul(R, transpose(R0))
                at = vadd(tip, mat_vec(R, vsub(top, tip0)))
            for m, h, _ in figs:
                if t > self.SNAP and h[0] < 1.3 and h[2] < 1.3:  # the stalk stays with the tree
                    out.append(box([top[0] + m[0], top[1] + m[1] - dip, top[2] + m[2]], h))
                elif t > self.EAT:
                    out.append(box(AWAY, 0))
                else:
                    out.append(box(vadd(at, mat_vec(R, m) if R else m), h, R))
            for m, late, turn in fall:
                s = t - self.SNAP - late * .5
                y = top[1] + m[1] - 48 * s
                out.append(box([top[0] + m[0] + 3 * math.sin(s * 5 + turn), y, top[2] + m[2] + 2 * math.cos(s * 4 + turn)], (1.1, .15, .9), euler((40 * math.sin(s * 6 + turn), s * 90, 0)))
                           if s > 0 and y > .3 else box(AWAY, 0))
            return out
        return [hf.Actor(f'prop:{look}', stage)]


class TakeFruit(ets.Apple):
    """The apple from a hand as the game plays it: the same film, its reach counted from the live hand (the mark 'fruit')."""
    aim = [(t, [a - b for a, b in zip(k[:3], ets.Apple.HAND)] + k[3:] + ['fruit']) if 1.0 < t < 4.0 else (t, k) for t, k in ets.Apple.aim]

    def mark(self, el, name, t):
        return el.fit(self.HAND, False)

    def head(self, t):
        out = super().head(t)                              # the film's bow would put the tusker's tusks in the ground: half of it
        low = keyed([(0, 0), (1.6, 1), (3.8, 1), (5.0, 0)], t)
        out['neck'], out['head'] = ((out['neck'][0][0] - 3 * low, 0, 0),), ((out['head'][0][0] - 3.5 * low, 0, 0),)
        return out


ets.SCENES.update(sniff=Sniff, flinch=Flinch, pick=Pick, take=TakeFruit)
GAME = {'take_fruit': TakeFruit}                           # (the others once the user has said yes to their films)


def _check(job):
    name, form = job
    el, scene, worst, fast, low, was = ets.Elephant(form), ets.SCENES[name](), (0, 0), (0, 0), (99, 0), None
    for i in range(int(scene.length * 30)):
        t = i / 30
        pose = el.pose(scene, t)
        bend = max(el.trunk.bends({k: {'rotation': pose[k][0]} for k in ets.BONES}))
        tip = el.tip(pose)
        worst, low = max(worst, (bend, round(t, 2))), min(low, (round(tip[1], 1), round(t, 2)))
        if was:
            fast = max(fast, (round(math.dist(tip, was) * 30 / 16, 1), round(t, 2)))
        was = tip
    miss = [round(math.dist(el.tip(el.pose(scene, t2)), el.fit(k[:3], False)), 1) for (_, k), (t2, q) in zip(scene.aim, scene.aim[1:]) if k[10] and not k[11] and k[:3] == q[:3]]
    return f'{name:7} {form[17:] or "bull":7} sharpest joint {worst} deg, fastest tip {fast} blocks/s, lowest {low} px, off its held marks {miss} px'


def check(names):
    """Numbers for what an eye may miss: how sharply a joint bends, how fast and how low the tip goes, and how far it is off its marks."""
    from concurrent.futures import ProcessPoolExecutor
    with ProcessPoolExecutor(6) as pool:
        print(*pool.map(_check, [(n, f'african_elephant{f}') for n in names for f in ('', '_cow', '_tusker')]), sep='\n')


if __name__ == '__main__':
    if sys.argv[1] == 'check':
        check(sys.argv[2:] or ['sniff', 'flinch', 'pick'])
        sys.exit()
    which, folder = sys.argv[1], sys.argv[2]
    form = next((f'african_elephant_{f}' for f in ('cow', 'tusker') if f in sys.argv), 'african_elephant')
    el, scene, cast = ets.actors(which, form)
    out = which + form[16:]
    ets.LOOK_AT[:] = scene.look
    if '--stills' in sys.argv:
        n = 16
        hf.stills(cast, [round(scene.length * (k + .5) / n, 2) for k in range(n)], f'{folder}/{out}.png', cams=((1, .1, -.12),), cols=4, w=470, h=380)
    else:
        hf.film(cast, scene.length, f'{folder}/{out}.mp4', cams=((1, .1, -.12), (.7, .2, -.9)), slow=3, w=720, h=600, title='NOT FINISHED')
