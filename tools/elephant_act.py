"""Acting for elephants: a pose written in body language, and key poses as pictures (2026-12-23).

The user on the first family films: "its rigid ... the nose does all the work they dont really move or express emotion". So here a
pose starts with the body (weight, feet, chest, hips), then the face (head, ears, eyes, tail); the trunk comes last.

    from elephant_act import Act, sheet
    beats = [('it sees her', [('', (0, 0), 0, Act(...)), ('cow', (0, -150), 180, Act(...))]), ...]
    sheet(beats, 'x.png')                        # each beat from the side and three quarters; black=True: only the shapes

One on the stage: (form '', 'cow', 'tusker', 'calf'; where it stands (x, z) in pixels; how far it is turned; its Act).
16 pixels are a block. Each one's own frame: -z ahead, +x its left. The pictures are mirrored as in the game: a camera at +x sees the -x side. Turned 0 looks to -z, 180 to +z, 90 to -x.
All lengths are the bull's pixels and are fitted to the smaller ones. Angles are degrees.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import ear_kit  # noqa: E402
import elephant_scenes_family as fam  # noqa: E402
import elephant_trunk_scenes as ets  # noqa: E402
import hunt_film as hf  # noqa: E402
from model_parts import cross, turn_y, vadd, vsub  # noqa: E402
from trunk_kit import mat_vec  # noqa: E402

LEGS = ('fl', 'fr', 'bl', 'br')
HANG = [0, 14, -50, 17, 0, 0, -1, -.45, 1.0, .5]


class Act(fam.OfPair):
    """One moment of one elephant. Everything is on top of how it stands at ease.

    forward, side, down   where its weight is: the whole body shifted over its feet (pixels; forward to -z, side to its left)
    pitch, roll, yaw      the whole body: + nose down, + leaning to its left... look at the picture; yaw: + turned towards its -x, as a cast's `turned` is
    chest, hips           (pitch, yaw, roll) of its front and of its hindquarters: what makes the back bend
    neck, head            (pitch, yaw, roll): + pitch is down, + yaw to its left
    ears                  (spread, lift, tips): degrees out from the neck, raised, and the outer half's own turn;
                          one tuple for both ears or (left, right)
    shut                  0 eyes open, 1 shut (or (left, right)); gaze (ahead, up) of the pupils, -1 to 1
    jaw                   degrees open
    tail                  (up, to its left, the tuft's own curl)
    feet                  {'fl': (ahead, to its left, up)}: where a foot stands beside its usual place; the leg bends to it.
                          A foot not named stays where it is, whatever the body does.
    trunk                 [x, y, z of the tip, curl, side, leaving the face x y z, stretch, belly] (curl: 0 the tip hangs down, -90
                          points ahead, 90 back, 180 up); stretch .8 to 1.25. on: 'mouth', 'brow', 'back', 'between': x y z are
                          then counted from that place on the OTHER one of the beat. None: it hangs at ease.
    swing                 degrees added to each trunk joint (pitch, yaw), for a loose trunk that lags behind; only without `trunk`
    """
    length, still = 1.0, True

    def __init__(self, forward=0, side=0, down=0, pitch=0, roll=0, yaw=0, chest=(0, 0, 0), hips=(0, 0, 0), neck=(0, 0, 0), head=(0, 0, 0),
                 ears=(0, 0, 0), shut=0, gaze=(0, 0), jaw=0, tail=(0, 0, 0), feet=None, trunk=None, on=None, swing=(0, 0)):
        self.v = dict(forward=forward, side=side, down=down, pitch=pitch, roll=roll, yaw=yaw, chest=chest, hips=hips, neck=neck, head=head,
                      ears=ears, shut=shut, gaze=gaze, jaw=jaw, tail=tail, swing=swing)
        self.steps, self.size, self.low = feet or {}, 1.0, down
        key = [*(trunk or HANG), 1 if trunk else 0, 0] + ([on] if on else [])
        self.aim = [(0.0, key), (1.0, key)]

    def head(self, t):
        v, s = self.v, self.size
        both = lambda x: x if isinstance(x[0], (list, tuple)) else (x, x)                         # noqa: E731
        (la, lb, lc), (ra, rb, rc) = both(v['ears'])
        sl, sr = v['shut'] if isinstance(v['shut'], (list, tuple)) else (v['shut'],) * 2
        lid = 3.1 if s > .6 else 1.7
        ahead, up = v['gaze']
        out = {'root': ((0, 0, 0), (v['side'] * s, -v['down'] * s, -v['forward'] * s)), 'body': ((v['pitch'], v['yaw'], v['roll']),),
               'chest': (v['chest'],), 'hips': (v['hips'],), 'neck': (v['neck'],), 'head': (v['head'],), 'jaw': ((v['jaw'], 0, 0),),
               'tongue': ((v['jaw'] * .3, 0, 0),),
               **{b: (r,) for side, a in (('l', (la, lb, lc)), ('r', (ra, rb, rc))) for b, r in ear_kit.turns(side, a[0], a[1], a[2] * .6, a[2] * .6, 0).items()},
               'lid_l': ((0, 0, 0), (0, -lid * sl, 0)), 'lid_r': ((0, 0, 0), (0, -lid * sr, 0)),
               'pupil_l': ((0, 0, 0), (0, .7 * up * s, -.8 * ahead * s)), 'pupil_r': ((0, 0, 0), (0, .7 * up * s, -.8 * ahead * s)),
               'tail_1': ((v['tail'][0], v['tail'][1], 0),), 'tail_2': ((v['tail'][2], v['tail'][1] * .5, 0),), 'tail_3': ((v['tail'][2], 0, 0),)}
        if v['swing'] != (0, 0):
            for i in range(1, 8):
                out[f'trunk_{i}'] = ((v['swing'][0], v['swing'][1], 0),)
        return out

    def feet(self, t):
        return {leg: (-a * self.size, up * self.size, side * self.size) for leg, (a, side, up) in self.steps.items()}


_known = {}


def elephant(form):
    if form not in _known:
        _known[form] = ets.Elephant('african_elephant' + ('_' + form if form else ''))
    return _known[form]


def posed(cast):
    """The boxes of one beat's elephants on the stage: [(form, boxes)]."""
    two = []
    for form, at, turned, act in cast:
        el = elephant(form)
        act.size = fam.REST[el.form]
        two.append((el, act, at, turned))
    for i, (el, act, (x, z), turned) in enumerate(two):
        if len(two) > 1:
            o, s, (ox, oz), oturned = two[1 - i if i < 2 else 0]
            way = mat_vec(turn_y(-turned), [ox - x, 0, oz - z])
            act.other = (o, s, (way[0], way[2]), oturned - turned)
    for el, act, at, turned in two:                            # (a leg that cannot reach lets its foot hang: the body comes down till it can)
        while max(off(el, act).values()) > .8 and act.v['down'] < act.low + 9:
            act.v['down'] += .5
            for known in (el.bodies, el.known):
                for k in [k for k in known if k[0] is act]:
                    del known[k]
    return [(el.form, fam.posed(el, act, at, turned, .5)) for el, act, at, turned in two]


def off(el, act):
    """How far each foot is from where the act puts it (pixels)."""
    pose, idle = el.body(act, .5), el.idle.pose(.5)
    out = {}
    for leg in LEGS:
        f = f'leg_{leg}_foot'
        (R, T), (R0, T0) = el.frame(pose, f), el.frame(idle, f)
        back, up, side = act.feet(.5).get(leg, (0, 0, 0))
        out[leg] = math.dist(vadd(mat_vec(R, el.piv[f]), T), vadd(vadd(mat_vec(R0, el.piv[f]), T0), [side, up, back]))
    return out


def report(beats, least=1.0):
    """For each beat: what of one is inside the other (pixels), the feet that miss their place, how far the bodies were let down."""
    for name, cast in beats:
        (_, a), (_, b) = posed(cast)
        cut = {}
        A, B = ([(n, cs, _axes(cs)) for n, cs, *_ in boxes] for boxes in (a, b))
        for n, c, x in A:
            for m, d, y in B:
                if all(min(p[i] for p in c) < max(p[i] for p in d) and min(p[i] for p in d) < max(p[i] for p in c) for i in range(3)):
                    k = _depth(c, d, x + y + [cross(p, q) for p in x for q in y])
                    if k > least:
                        cut[n, m] = max(cut.get((n, m), 0), round(k, 1))
        feet = [{leg: round(v, 1) for leg, v in off(elephant(f), act).items() if v > .8} for f, _, _, act in cast]
        print(f'{name}: cuts {dict(sorted(cut.items(), key=lambda kv: -kv[1])[:8])}, feet off {feet}, let down {[act.v["down"] - act.low for *_, act in cast]}')


def _axes(c):
    out = []
    for v in sorted((vsub(q, c[0]) for q in c[1:]), key=lambda v: math.dist(v, (0, 0, 0))):
        n = math.dist(v, (0, 0, 0))
        u = [x / n for x in v] if n > .01 else None
        if u and all(abs(sum(p * q for p, q in zip(u, o))) < .02 for o in out):
            out.append(u)
    return out[:3]


def _depth(a, b, ways):
    best = 1e9
    for x in ways:
        n = math.dist(x, (0, 0, 0))
        if n < .05:
            continue
        p, q = ([sum(i * j for i, j in zip(v, x)) / n for v in c] for c in (a, b))
        best = min(best, min(max(p), max(q)) - max(min(p), min(q)))
        if best <= 0:
            return 0
    return best


def sheet(beats, path, cams=((1, .1, -.05), (.75, .4, -.65)), black=False, w=720, h=440, cols=3, see=None):
    """The key poses, captions on them: one row of pictures for each camera and `cols` beats. The camera goes with each beat's own middle and
    is as near as that beat allows; see: half the height it takes in (pixels), to come nearer."""
    from PIL import Image, ImageDraw
    import io
    import json
    import re
    all_, mids = [posed(cast) for _, cast in beats], []
    for beat in all_:
        ps = [p for _, boxes in beat for _, cs, _ in boxes for p in cs]
        mids.append([(min(p[i] for p in ps) + max(p[i] for p in ps)) / 2 for i in range(3)])
    n = max(len(b) for b in all_)
    actors = []
    for k in range(n):
        form = next(b[k][0] for b in all_ if len(b) > k)
        actors.append(hf.Actor(form, lambda t, k=k: all_[int(t)][k][1], form))
    rows = (len(beats) + cols - 1) // cols
    out = Image.new('RGB', (w * cols, h * rows * len(cams)))
    real, page = hf._page, hf.PAGE

    halves = [[max(abs(p[i] - m[i]) for _, bx in b for _, cs, _ in bx for p in cs) for i in range(3)] for b, m in zip(all_, mids)]
    if see:
        halves = [[see * .7, see, see * 1.6]] * len(beats)
    most = [max(x[i] for x in halves) for i in range(3)]
    near = [1.0 * max(hf._zoom(x, c, w / h) for c in cams) / max(hf._zoom(most, c, w / h) for c in cams) for x in halves]

    def centred(*args):
        html = real(*args)[0]
        html = re.sub(r'"at": \[\[.*?\]\]', lambda _: f'"near": {json.dumps(near)}, "at": ' + json.dumps(mids), html, count=1)
        return html, most

    def take(k, cam, jpg):
        im = Image.open(io.BytesIO(jpg)).convert('RGB')
        ImageDraw.Draw(im).text((10, 8), f'{k + 1}. {beats[k][0]}', fill=(20, 20, 20), font_size=19)
        out.paste(im, (w * (k % cols), h * (k // cols + rows * list(cams).index(cam))))
    hf._page = centred
    hf.PAGE = clear(page)
    try:
        hf._shots(actors, [float(k) for k in range(len(beats))], cams, w, h, black, False, take)
    finally:
        hf._page, hf.PAGE = real, page
    Path(path).parent.mkdir(parents=True, exist_ok=True)
    out.save(path)
    print('wrote', path)


def clear(page):
    """Less haze and a wider shadow than the films of small animals have."""
    return page.replace("'#a9c4d6',220,700", "'#a9c4d6',900,3000").replace('sc.right=sc.top=70;sc.far=400', 'sc.right=sc.top=260;sc.far=900') \
        .replace('sc.left=sc.bottom=-70', 'sc.left=sc.bottom=-260').replace('T.x+55,110,T.z-70', 'T.x+165,330,T.z-210') \
        .replace('r/Math.tan', 'r*(D.near?D.near[f]:1)/Math.tan')


if __name__ == '__main__':                                     # each control by itself, to see which way it goes
    one = lambda name, **k: (name, [('', (0, 0), 0, Act(**k))])                                    # noqa: E731
    sheet([one('at ease'), one('forward 14', forward=14), one('down 6', down=6), one('pitch 6', pitch=6), one('roll 6', roll=6), one('yaw 10', yaw=10),
           one('chest pitch 8', chest=(8, 0, 0)), one('chest yaw 12', chest=(0, 12, 0)), one('hips pitch 8', hips=(8, 0, 0)), one('hips yaw 12', hips=(0, 12, 0)),
           one('neck+head pitch -15', neck=(-15, 0, 0), head=(-15, 0, 0)), one('head pitch 20', head=(20, 0, 0)), one('head yaw 25', head=(0, 25, 0)),
           one('head roll 15', head=(0, 0, 15)), one('ears spread 45', ears=(45, 0, 0)), one('ears lift 20', ears=(0, 20, 0)), one('ears tips 40', ears=(30, 0, 40)),
           one('ears spread -10', ears=(-10, 0, 0)), one('shut .6', shut=.6), one('gaze ahead', gaze=(1, 0)), one('tail up 70', tail=(70, 0, 15)),
           one('fl foot ahead 14 up 8', feet={'fl': (14, 0, 8)}), one('bl foot back 12', feet={'bl': (-12, 0, 0)}), one('swing 12', swing=(12, 0))],
          sys.argv[1], cols=6, w=400, h=300)
