"""Water blown out of a trunk at speed, for the films (2026-12-23). The look is wild elephants throwing water in slow motion:
it bursts from the two nostrils as a cone; thick ropes lead, tear into drops and spread; a white veil of mist hangs behind;
a swinging trunk leaves a curtain that falls apart; where it lands it splashes. WaterJet does the same in the game.

    python tools/water_spray.py shower <folder> [--stills]
    python tools/water_spray.py bake             # what the game plays: the drink, the shower and every tools/elephant_scenes_*.py's

A scene file of its own, tools/elephant_scenes_<name>.py, says GAME = {'clip name': SceneClass}: a class as Drink or Shower, with
length, aim and head(t), and if it wants them hard, swell, speed, tight, MOUTH. FORM = 'african_elephant_calf': a calf's scene.
A key of aim may end in a mark's name (a 13th thing after its time): its place is then counted from that live place, in this one's own frame
(client/trunk/TrunkMarks.java: another elephant's mouth, a player's hand...); the film says where it is with mark(el, name, t).
"""
import base64
import io
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import elephant_trunk_scenes as ets  # noqa: E402
import hunt_film as hf  # noqa: E402
from elephant_trunk_scenes import AWAY, box, bump, keyed, smooth  # noqa: E402
from model_parts import cross, mat_vec, unit, vadd, vlen, vsub  # noqa: E402

STEP, PULL = 1 / 120, 215.0                                # seconds; pixels a second, each second
TONES = [('ffffff', 'eaf6ff', 'c4e2f5'), ('f2fbff', 'd2ecfb', 'a3d0ec'), ('dff3ff', 'b4dcf3', '86bfe2')]

_shape_before = hf._shape


def _shape(model, look):
    """water:<how many boxes>:<see-through, 1 = solid>. Each box lit from above, in one of three tones."""
    if not model.startswith('water:'):
        return _shape_before(model, look)
    from PIL import Image
    n, clear = int(model.split(':')[1]), float(model.split(':')[2])
    im = Image.new('RGB', (3, 3))
    for i, tones in enumerate(TONES):
        for j, c in enumerate(tones):
            im.putpixel((i, j), tuple(int(c[k:k + 2], 16) for k in (0, 2, 4)))
    buf = io.BytesIO()
    im.save(buf, 'PNG')
    faces = [((0, 1, 3, 2), 1), ((4, 6, 7, 5), 1), ((0, 4, 5, 1), 2), ((2, 3, 7, 6), 0), ((0, 2, 6, 4), 1), ((1, 5, 7, 3), 0)]
    return {'glow': 1, 'clear': clear, 'tex': 'data:image/png;base64,' + base64.b64encode(buf.getvalue()).decode(),
            'cubes': [[[[c, (i * 7 % 3 + .5) / 3, (row + .5) / 3] for c in f] for f, row in faces] for i in range(n)]}


hf._shape = _shape
hf.PAGE = hf.PAGE.replace("({map:t,side:2,alphaTest:.5})", "({map:t,side:2,alphaTest:a.clear<1?0:.5,transparent:a.clear<1,opacity:a.clear||1,depthWrite:!(a.clear<1)})", 1)
hf.PAGE = hf.PAGE.replace("m.castShadow=m.receiveShadow=!D.black;", "m.castShadow=!D.black&&!a.glow;m.receiveShadow=!D.black;", 1)


hf.PAGE = hf.PAGE.replace("new THREE.Fog('#a9c4d6',220,700)", "new THREE.Fog('#8fb6d3',520,1500)").replace("'#a9c4d6')", "'#7fabcf')", 1)


class Water:
    """nozzle(t) -> (place, way, how hard 0..1); top(x, z) -> the height of what is under a place; mouth: a place that drinks it."""
    SOLID, MIST = 1500, 520

    def __init__(self, seconds, nozzle, top=lambda x, z: 0.0, speed=165.0, mouth=None, tight=1.0, seed=4, most=None):
        if most:                                           # (a film's page has room for so many boxes a frame: too many and it never loads)
            self.SOLID, self.MIST = most
        self.tight = tight                                 # under 1 a narrower cone, for a mouth close by
        self.r, self.top, self.speed, self.mouth = random.Random(seed), top, speed, mouth
        self.frames, live, debt = [], [], [0.0, 0.0, 0.0]
        was = None
        for k in range(int(seconds / STEP) + 2):
            t = k * STEP
            at, way, hard = nozzle(t)
            carried = [0.0] * 3 if was is None else [(a - b) / STEP * .5 for a, b in zip(at, was)]
            was = at
            if hard > .02:
                self.blow(live, debt, t, at, unit(way), hard, carried)
            live = [p for p in live if self.fly(p, live, t)]
            solid = [p for p in live if p['kind'] < 2][-self.SOLID:]
            mist = [p for p in live if p['kind'] == 2][-self.MIST:]
            self.frames.append([[(tuple(p['p']), tuple(p['v']), p['h'] * self.fade(p), p['kind']) for p in ps] for ps in (solid, mist)])

    @staticmethod
    def fade(p):
        f = p['age'] / p['life']
        return (min(1.0, .35 + 3 * f) * (1 - f) ** .6) if p['kind'] == 2 else (1.0 if f < .8 else max(0.0, (1 - f) / .2))

    def blow(self, live, debt, t, at, way, hard, carried):
        r = self.r
        side = unit(cross(way, [0, 1, 0]) if abs(way[1]) < .97 else [1, 0, 0])
        up = cross(side, way)
        # the breath surges and the stream whips: fast water runs into slow and bunches into clumps
        surge = 1 + .13 * math.sin(t * 47) + .09 * math.sin(t * 83 + 1)
        whip = (.05 * math.sin(t * 31) + .03 * math.sin(t * 71), .05 * math.sin(t * 37 + 2) + .03 * math.sin(t * 59))
        for kind, rate, spread, sizes, pace in ((0, 520, .06, (.45, 1.15), (.88, 1.06)), (1, 1300, .18, (.14, .55), (.5, 1.08)),
                                                (2, 800, .19, (.9, 3.2), (.35, .98))):
            debt[kind] += rate * hard * STEP
            while debt[kind] >= 1:
                debt[kind] -= 1
                nostril = r.choice((-1, 1))
                a, b = whip[0] + self.tight * r.gauss(0, spread) + nostril * .035, whip[1] + self.tight * r.gauss(0, spread)
                if hard < .1 and kind == 2:                              # only dripping: no mist, and it falls rather than flies
                    continue
                v = self.speed * (.55 + .45 * hard if hard >= .1 else .05) * surge * r.uniform(*pace)
                d = unit([w + s * a + u * b for w, s, u in zip(way, side, up)])
                p = vadd(at, [s * nostril * .9 + w * v * STEP * r.random() for s, w in zip(side, d)])
                live.append({'p': p, 'v': [c * v + m for c, m in zip(d, carried)], 'h': sizes[0] + (sizes[1] - sizes[0]) * r.random() ** 2.2, 'kind': kind, 'age': 0.0,
                             'life': r.uniform(.35, .8) if kind == 2 else 3.0, 'tear': r.uniform(.07, .24)})

    def bits(self, live, p, n, small, throw, way=None):
        r = self.r
        for _ in range(n):
            v = [r.gauss(0, throw) for _ in range(3)]
            v = vadd(v, way or [0, 0, 0])
            live.append({'p': list(p['p']), 'v': v, 'h': max(.16, p['h'] * small * r.uniform(.7, 1.2)), 'kind': 1, 'age': 0.0,
                         'life': 3.0 if way is None or small > .6 else r.uniform(.3, .6), 'tear': 9, 'second': True})

    def fly(self, p, live, t):
        p['age'] += STEP
        if p['age'] >= p['life']:
            return False
        fast = vlen(p['v'])
        drag = 3.6 if p['kind'] == 2 else .25 / max(.2, p['h']) * fast / 165.0
        v = [c * max(0.0, 1 - drag * STEP) for c in p['v']]
        v[1] -= PULL * STEP * (.22 if p['kind'] == 2 else 1)
        q = vadd(p['p'], [c * STEP for c in v])
        p['p'], p['v'] = q, v
        if p['kind'] == 0 and p['age'] > p['tear']:                      # a rope tears into drops
            self.bits(live, p, 2, .62, 13.0, v)
            p['kind'], p['h'] = 1, p['h'] * .75
        if self.mouth:
            m, reach = self.mouth(t)
            if vlen(vsub(q, m)) < reach:
                if p['kind'] < 2 and self.r.random() < .3 and not p.get('second'):   # most goes down; some spatters off tongue and lips
                    self.bits(live, p, 2, .7, 24.0, [0, -8, 4])
                return False
            if q[1] > m[1] + 1.5 and not p.get('second') and vlen(vsub(q, m)) < 16:      # missed: it bursts on the lips and cheeks
                if p['kind'] < 2 and self.r.random() < .6:
                    p['p'] = [q[0], m[1], q[2]]
                    self.bits(live, p, 2, .7, 26.0, [0, -14, -6])
                return False
        ground = self.top(q[0], q[2])
        if q[1] <= ground:
            if p['kind'] == 2 or ground - q[1] > 6:
                return p['kind'] != 2 and ground - q[1] > 6 and q[1] > 0
            if not p.get('second') and p['h'] > .3 and self.r.random() < .55:
                p['p'][1] = ground + .3
                self.bits(live, p, self.r.choice((1, 2, 3)), .5, 15.0, [v[0] * .22, self.r.uniform(18, 48), v[2] * .22])
            return False
        return True

    def actors(self):
        def drawn(t, which, n):
            k = min(len(self.frames) - 1, int(t / STEP + 1e-6))
            ahead = t - k * STEP
            out = []
            for p, v, h, kind in self.frames[k][which]:
                p, fast = vadd(p, [c * ahead for c in v]), vlen(v)
                if kind == 2 or fast < 1:
                    out.append(box(p, h))
                    continue
                d = [c / fast for c in v]                                # drawn out along its flight, thinner as it is longer
                side = unit(cross(d, [0, 1, 0]) if abs(d[1]) < .97 else [1, 0, 0])
                up = cross(side, d)
                out.append(box(p, (h * .85, h * .85, h + fast * (.014 if kind == 0 else .005)), [[side[i], up[i], d[i]] for i in range(3)]))
            return out + [box(AWAY, 0)] * (n - len(out))
        return [hf.Actor(f'water:{self.SOLID}:1', lambda t: drawn(t, 0, self.SOLID)),
                hf.Actor(f'water:{self.MIST}:0.2', lambda t: drawn(t, 1, self.MIST))]


def trunk_nozzle(el, scene, hard):
    """Where the trunk's tip is and which way it blows, sampled 30 times a second."""
    n = int(scene.length * 30) + 3
    seen = []
    for i in range(n):
        pose = el.pose(scene, i / 30)
        seen.append((el.tip(pose), mat_vec(el.frame(pose, 'trunk_7')[0], unit(el.trunk.bind[6]))))

    def nozzle(t):
        i = min(n - 2, int(t * 30))
        f = min(1.0, t * 30 - i)
        (a, d), (b, e) = seen[i], seen[i + 1]
        return [p + (q - p) * f for p, q in zip(a, b)], unit([p + (q - p) * f for p, q in zip(d, e)]), hard(t)
    return nozzle


def back_height(el, cell=2.0, jaw=False):
    """The height of the elephant's own top over the ground, so water lands on its back and splashes there."""
    tops = {}
    for bone in el.animal.model.posed(el.idle.pose(0)):
        if bone[0].startswith(('trunk', 'tusk', 'ear', 'tail', 'lid', *(('jaw', 'tongue', 'head') if jaw else ()))):
            continue
        ps = bone[1]
        for i in range(0, len(ps), 8):
            c = ps[i:i + 8]
            lo, hi = [min(p[j] for p in c) for j in range(3)], [max(p[j] for p in c) for j in range(3)]
            for x in range(math.floor(lo[0] / cell), math.ceil(hi[0] / cell)):
                for z in range(math.floor(lo[2] / cell), math.ceil(hi[2] / cell)):
                    tops[x, z] = max(tops.get((x, z), 0.0), hi[1] - .8)
    return lambda x, z: tops.get((math.floor(x / cell), math.floor(z / cell)), 0.0)


class Shower:
    """It fills its trunk as for a drink, swings it up over its head and blows the water over its own back, twice, side to side."""
    UP = 2.65                                              # when the shower's own part begins, its trunk full
    length, zoom, look = 6.0 + UP, 1.0, ([0, 62, -14], [10, 62, 66])
    BLOW = ((1.75, 2.7), (2.95, 3.7))
    aim = ets.Drink.aim[:4] + [
        (UP + 1.65, [-5, 84, -62, -222, -.15, 0, -.2, -1, 1.1, .5, 1, 1]),
        (UP + 2.65, [6, 85, -61, -226, .2, 0, -.2, -1, 1.1, .5, 1, 1]),
        (UP + 3.65, [-6, 84, -62, -224, -.2, 0, -.2, -1, 1.1, .5, 1, 1]),
        (UP + 4.75, [0, 24, -84, -60, 0, 0, -1, -.9, 1.0, .5, 1, 0]),
        (UP + 5.65, [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5, 0, 0])]
    speed, tight = 118.0, 1.0

    def swell(self, t, i):
        return ets.Drink.swell(self, t, i) if t < 4.0 else 0.0

    def hard(self, t):
        t -= self.UP
        return max([smooth((t - a) / .07) * (1 - smooth((t - b + .3) / .3)) for a, b in self.BLOW] + [.045 * (.5 < t < .8)])

    def head(self, t):
        fill, t = t, t - self.UP
        dip = keyed([(0, 0), (1.2, 1), (3.05, 1), (4.0, 0)], fill)
        draw = math.sin((fill - 1.5) * 1.9 * 2 * math.pi) * smooth((fill - 1.5) / .3) * (1 - smooth((fill - 2.8) / .3))
        up = keyed([(.4, 0), (1.6, 1), (3.65, 1), (4.8, 0)], t)
        sway = keyed([(1.0, 0), (1.7, -1), (2.65, 1), (3.65, -1), (4.4, 0)], t)
        shake = math.sin((t - 4.6) * 26) * bump(t, 4.55, 5.75)
        flap = bump(t, 1.6, 2.45) + bump(t, 2.75, 3.55)
        shut = max(bump(fill, .95, 1.25), smooth((t - 1.8) / .15) * (1 - smooth((t - 4.0) / .3)) * .8 + bump(t, 4.75, 5.05) * .8)
        ear = 7 * dip + 9 * up + 13 * flap
        return {'neck': ((6 * dip - 6 * up, 3 * sway, 0),), 'head': ((8 * dip + .8 * draw - 9 * up, 4 * sway + 5 * shake, 3 * sway + 4 * shake),),
                'jaw': ((11 * up, 0, 0),), 'chest': ((.7 * draw, 0, 0),), 'ear_l': ((0, ear + 14 * shake, 0),), 'ear_r': ((0, 14 * shake - ear, 0),),
                'lid_l': ((0, 0, 0), (0, -3.1 * shut, 0)), 'lid_r': ((0, 0, 0), (0, -3.1 * shut, 0))}

    def props(self, el):
        return Water(self.length, trunk_nozzle(el, self, self.hard), back_height(el), speed=self.speed, tight=self.tight).actors()


def game_scenes():
    """{form: {clip: scene}} of everybody's."""
    import importlib
    out = {'african_elephant': {'drink': ets.Drink(), 'shower': Shower()}}
    for f in sorted(Path(__file__).resolve().parent.glob('elephant_scenes_*.py')):
        for name, scene in importlib.import_module(f.stem).GAME.items():
            one = scene() if isinstance(scene, type) else scene
            mine = out.setdefault(getattr(one, 'FORM', 'african_elephant'), {})
            if any(name in s for s in out.values()):
                raise SystemExit(f'two scenes are called {name}')
            mine[name] = one
    return out


def at_water(v, down):
    return [v[0], round(v[1] - down, 3), *v[2:12], 1]


def bake():
    """What the game plays. The clips hold the body only (their trunk idles); TrunkScene.java lays the trunk over them, live."""
    import json
    assets, out = ets.GEO.parent.parent, {}
    for form, scenes in game_scenes().items():
        el = ets.Elephant(form)
        file = assets / f'animations/entity/{form}.animation.json'
        clips = json.load(open(file, encoding='utf-8'))
        for name, scene in scenes.items():
            whole = hasattr(scene, 'whole')                # its trunk is in the clip too (a rope's swing): no trunk scene
            hz = 40 if whole else 20
            n = round(scene.length * hz)
            poses, bones = [scene.whole(i / hz) if whole else el.body(scene, i / hz) for i in range(n + 1)], {}
            for bone in clips['animations']['idle']['bones'].keys() | {b for p in poses for b in p}:
                for c, channel in ((0, 'rotation'), (1, 'position')):
                    vals = [[round(v, 3) + 0.0 for v in p.get(bone, ((0, 0, 0), (0, 0, 0)))[c]] for p in poses]
                    keep, last = [0], 0                    # only the keys a straight line between the others would miss
                    for i in range(2, n + 1):
                        if any(abs(vals[last][j] + (vals[i][j] - vals[last][j]) * (m - last) / (i - last) - vals[m][j]) > .03 for m in range(last + 1, i) for j in range(3)):
                            last = i - 1
                            keep.append(last)
                    if channel == 'rotation' or any(any(v) for v in vals):
                        bones.setdefault(bone, {})[channel] = {f'{i / hz:g}': vals[i] for i in keep + [n]}
            order = list(clips['animations']['idle']['bones'])
            bones = dict(sorted(bones.items(), key=lambda kv: (order.index(kv[0]) if kv[0] in order else 999, kv[0])))
            clips['animations'][name] = {'animation_length': n / hz, 'bones': bones}
            if whole:
                continue
            marks = sorted({v[12] for _, v in scene.aim if len(v) > 12 and v[12]})
            mud, down = getattr(scene, 'STUFF', None), getattr(scene, 'WATER', 0) / el.high     # (WATER: how high the film has it)
            out[name] = {'length': n / 20, 'speed': getattr(scene, 'speed', 112.0), 'tight': getattr(scene, 'tight', .55),
                         'mouth': getattr(scene, 'MOUTH', None),
                         'keys': [[round(t, 3), *(at_water(v, down) if hasattr(scene, 'hard') and not mud and v[1] < 10 and v[10] else [*v[:12], 0])]
                                  + ([marks.index(v[12]) + 1] if len(v) > 12 and v[12] else []) for t, v in scene.aim],
                         'hard': [round(scene.hard(i / 20), 3) if hasattr(scene, 'hard') else 0 for i in range(n + 1)],
                         'swell': [[round(scene.swell(i / 20, b), 3) if hasattr(scene, 'swell') else 0 for b in range(7)] for i in range(n + 1)]}
            if marks:
                out[name]['marks'] = marks
            if hasattr(scene, 'back'):                     # (how far back it has walked each tick, from the 8 ticks' easing in on: StageWalk.java)
                out[name]['back'] = [round(scene.back((i - 8) / 20), 2) + 0.0 for i in range(n + 9)]
            out[name].update(getattr(scene, 'MORE', {}))    # what else this one shows (TrunkScene.java)
            if mud:
                out[name]['stuff'] = mud
        file.write_text(json.dumps(clips, indent=1), encoding='utf-8', newline='\r\n')  # (as the file is kept)
        print('wrote', file.name, {k: len(json.dumps(clips['animations'][k])) // 1024 for k in scenes}, 'KB')
    (assets / 'trunk').mkdir(exist_ok=True)
    (assets / 'trunk/african_elephant.json').write_text('{' + ',\n'.join(f'"{k}": {json.dumps(v)}' for k, v in out.items()) + '}\n', encoding='utf-8', newline='\n')
    r, gold = random.Random(3), []                         # the same sums in Java are held to these (TrunkReachTest)
    for form in ('african_elephant', 'african_elephant_cow', 'african_elephant_tusker'):
        trunk = ets.Elephant(form).trunk
        for _ in range(12):
            way, a = unit([r.uniform(-1, 1) for _ in range(3)]), trunk.piv[0]
            at = vadd(a, [c * trunk.length * r.uniform(.4, 1.35) for c in unit([r.uniform(-.4, .4), r.uniform(-1, .6), r.uniform(-1, .1)])])
            ask = [at, way, [r.uniform(-.2, .2), r.uniform(-1, 0), r.uniform(-1.5, -.3)], r.uniform(.9, 1.2), r.uniform(.35, .5)]
            pose = trunk.reach(*ask)
            gold.append({'form': form, 'ask': ask, 'pose': [c for b in ets.BONES for ch in ('rotation', 'position') for c in pose[b][ch]], 'tip': trunk.tip(pose)})
    test = ets.GEO.parents[5] / 'test/resources/trunk_reach.json'
    test.write_text(json.dumps(gold), encoding='utf-8', newline='\n')
    print('wrote', test)


ets.SCENES['shower'] = Shower

if __name__ == '__main__':
    if sys.argv[1] == 'bake':
        bake()
        sys.exit()
    which, folder = sys.argv[1], sys.argv[2]
    form = next((f'african_elephant_{f}' for f in ('cow', 'tusker') if f in sys.argv), 'african_elephant')
    el, scene, cast = ets.actors(which, form)
    which += form[16:]
    ets.LOOK_AT[:] = scene.look
    if '--stills' in sys.argv:
        hf.stills(cast, [1.2, 2.4, 3.4, 3.8, 4.2, 4.6, 5.0, 5.4, 5.9, 6.3, 6.9, 7.7], f'{folder}/{which}.png', cams=((1, .1, -.12),), cols=4,
                  w=640, h=520, zoom=scene.zoom)
    else:
        hf.film(cast, scene.length, f'{folder}/{which}.mp4', cams=((1, .12, -.15), (.75, .3, -.85)), slow=3, w=720, h=600, zoom=scene.zoom, title='NOT FINISHED')
