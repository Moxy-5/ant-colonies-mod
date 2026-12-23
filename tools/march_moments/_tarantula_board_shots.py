"""The storyboard's shot list: 18 shots, and the sheet of pictures.

    python tools/march_moments/_tarantula_board_shots.py [OUT.jpg]                                   the sheet: Blockbench/Driver-ant-films/boards/fight_tarantula_board.jpg
    python tools/march_moments/_tarantula_board_shots.py try OUT.jpg [shot,shot] [width]             only these, large, without captions
    FIGHT_SHOTS=_tarantula_board_shots python tools/fight_tarantula.py film OUT.mp4 all 640 20       the board with its real times, cuts and cameras (nobody moves)

Every shot: seconds, cam (where it moves, from where to where), light (.5 dusk, 1 night) with moon, moonsize, sun (where the light comes from), beam, fill; panels: [(from which second, picture)] of _tarantula_board.py;
words: what happens; feel: what the watcher should feel; eye: what the eye should be on; cut: how it goes to the next one.

THE SIDE: the spider sits before its burrow on the left and looks to the right and to the camera; the ants come from the right. The camera stays on the near side (z > 0) through the whole fight.
Fighting goes to the LEFT, going home goes to the RIGHT. Its right front foot, r1, next to the camera, is the young one's foot: found in 2, on her in 5 and 6, she is on it in the whole count, it is the one that slips in 13."""
import os
import sys
from pathlib import Path

sys.path[:0] = [str(Path(__file__).resolve().parent.parent), str(Path(__file__).resolve().parent)]
import _tarantula as T  # noqa: E402
import _tarantula_board as B  # noqa: E402
from _tarantula_shots import SITE  # noqa: E402,F401

BACK = (-.45, .6, -.75)                             # the moon's light from behind on the left: a pale edge on everybody, shadows towards us
AGAINST = (-.5, .5, -1.2)                           # straight from behind: black against the moon


def still(frm, to, fov):
    return lambda t, a: {'from': frm, 'to': to, 'fov': fov}


def move(t0, t1, frm, to, fov, frm2, to2, fov2):
    """The camera stands, goes softly from the one to the other between t0 and t1, and stands."""
    def cam(t, a):
        k = T.ease(t, t0, t1)
        return {'from': T.mix(frm, frm2, k), 'to': T.mix(to, to2, k), 'fov': fov + (fov2 - fov) * k}
    return cam


COUNT = still((.05, 1.0, 1.62), (.04, .10, .06), 32)               # the one camera of the whole count: 32 degrees from above, and it never moves
COUNT_LIGHT = dict(light=.85, sun=BACK, beam=2.7, expo=1.16)

SHOTS = [
    dict(name='stream', seconds=4.0, panels=[(0, 'stream')], light=(.50, .54), cam=move(0, 4, (1.86, .20, 1.78), (2.04, .05, .7), 32, (1.70, .19, 1.78), (1.88, .05, .7), 32),
         words='Dusk. The raid flows to the left over bare ground; the young one, small and red, runs ahead of it; the soldier with the broken feeler walks at its side.',
         feel='a living river, warm, busy; we choose one of them', eye='the young one, alone on empty ground before the dark stream', cut='she runs out of the picture on the left; we are close to her at once'),
    dict(name='stick', seconds=7.0, panels=[(0, 'stick'), (3.4, 'whole')], light=(.60, .66), cam=move(2.6, 4.6, (.42, .05, .66), (-.02, .045, .40), 24, (.29, .028, .88), (.035, .135, 0), 42),
         words='Her feelers find a stick. And another one. She looks up, the camera backs away and rises with her look: legs, knees, eyes. Then two seconds in which nothing at all moves.',
         feel='curious, then a cold stomach: how big it is', eye='the feeler tips on the black foot; then up the leg to the eyes', cut='from the stillness, hard, on the first jerk of its front legs'),
    dict(name='rear', seconds=5.0, panels=[(0, 'rear')], light=.95, moon=(-.42, .39, -1.5), moonsize=2.6, sun=AGAINST, beam=1.8, fill=1.3, cam=move(.6, 5, (.50, .03, 1.50), (.05, .31, 0), 39, (.47, .03, 1.42), (.05, .335, 0), 37),
         words='THE POSTER. Up in 0.4 s: front legs in the sky, fangs out, black against the low moon. It hisses: feelers rub on the roots of its legs, bursts of about a second. The ants below lie flat.',
         feel='the boss has stood up', eye='head and fangs in the moon, then the tiny ones under it', cut='on the first inch of its fall'),
    dict(name='strike', seconds=2.0, panels=[(0, 'strike')], light=.9, sun=BACK, beam=2, cam=still((.62, .06, 1.38), (.16, .22, .25), 38),
         words='It comes down like a hammer in 0.15 s, front feet first. Crumbs jump, ants fly in high, slow curves. One foot has come down on the young one.',
         feel='a bang; a gasp', eye='the fangs in the ground, then the ants in the sky', cut='when the last flying ant comes down: down to the foot on the left'),
    dict(name='pinned', seconds=4.5, panels=[(0, 'pinned'), (3.0, 'loose')], light=.88, sun=BACK, beam=2, fill=1.4, cam=still((.30, .06, .80), (.055, .038, .44), 20),
         words='The young one under the foot: her legs row, she gets nowhere, she stops, looks up. The foot is lifted for the next step. Away she runs, to the right.',
         feel='she is lost; then we breathe again', eye='her head and front legs against the pale ground', cut='she runs off to the right, straight into the next picture: everybody runs'),
    dict(name='ring', seconds=4.0, panels=[(0, 'empty_ring')], light=.9, sun=BACK, beam=2.4, expo=1.12, cam=move(0, 4, (.30, 1.95, 2.15), (.05, 0, .05), 42, (.35, 2.15, 2.35), (.05, 0, .05), 42),
         words='From above: the wave has broken. A wide empty ring; at its edge hundreds, all heads in, nobody dares. In the middle it turns slowly, half up, from one side to the other.',
         feel='respect; a wrestling ring', eye='the empty ground round it', cut='to the edge of the ring on the right, down among them'),
    dict(name='dare', seconds=3.5, panels=[(0, 'dare')], light=.9, sun=BACK, beam=2, cam=still((.80, .10, 1.55), (.42, .12, .35), 36),
         words='The front row. Nobody. Then the young one puts her head down and goes in, flat on the ground, towards THAT foot. The broken feeler looks after her, and takes a step too.',
         feel='the smallest one dares; it is a little funny', eye='the small one alone on the empty ground, the big head behind her', cut='on her step; the next picture sees the whole ring close'),
    dict(name='count_a', seconds=5.5, panels=[(0, 'eight'), (3.4, 'seven')], cam=COUNT, **COUNT_LIGHT,
         words='EIGHT legs stand. They come in low from all sides and take the feet. It lifts the first leg (left front), shakes it: and keeps it up, because they wait under it with open jaws. SEVEN.',
         feel='wait, that works', eye='the leg that goes up on the right, against the bare ground', cut='on the first shake, to the leg itself'),
    dict(name='rider', seconds=2.0, panels=[(0, 'shaken')], light=.9, sun=BACK, beam=2, cam=still((.70, .06, .95), (.50, .34, .15), 34),
         words='Close: the leg whips, ants fly off one by one. The rider does not. She hangs by her jaws alone, legs in the air, and goes round with it.',
         feel='a laugh in the middle of the fight', eye='the rider against the sky', cut='back at the end of a whip, the same movement seen from the old place'),
    dict(name='count_b', seconds=4.5, panels=[(0, 'six')], cam=COUNT, **COUNT_LIGHT,
         words='The same place, the same light. More of them; the sleeves on the standing legs grow. The third leg on that side goes up and stays up. SIX. It leans over to the other side.',
         feel='we start counting', eye='the second raised leg; the lean of the body', cut='when it tries to put the first one down again'),
    dict(name='under', seconds=2.0, panels=[(0, 'under')], light=.9, sun=BACK, beam=2, cam=still((.56, .035, .62), (.42, .09, .2), 42),
         words='From the ground: the foot comes down, slowly, to feel. Under it a ring of open jaws, standing up on their hind legs. It snatches the foot away.',
         feel='now it is the one that is afraid', eye='the gap between the foot and the jaws', cut='on the snatch upwards'),
    dict(name='count_c', seconds=5.0, panels=[(0, 'five')], cam=COUNT, **COUNT_LIGHT,
         words='The one between them goes up too. FIVE. Three legs in the air like three fingers, five on the ground, black with ants to the knee. It leans far over, it trembles. A long second.',
         feel='it cannot get out of this; we nearly pity it', eye='the three raised legs, then the trembling front foot next to us', cut='down to that foot, on the first slip'),
    dict(name='slip', seconds=4.0, panels=[(0, 'slip')], light=.9, sun=BACK, beam=2.2, cam=move(0, 3, (.42, .40, 1.30), (.05, .08, .22), 36, (.46, .30, 1.22), (.05, .06, .24), 36),
         words='The young one is on her foot again and pulls. It slides: a little, a little, away. The raised legs come down everywhere at once, too late, and the body sinks onto the ground.',
         feel='the smallest one tipped it over', eye='the young one and the sliding foot in front, then the body coming down behind', cut='a beat of quiet; something big comes in at the edge of the picture'),
    dict(name='over', seconds=4.5, panels=[(0, 'over')], light=.95, moon=(-.40, .36, -1.35), moonsize=2.4, sun=AGAINST, beam=2, cam=still((.40, .08, 1.35), (0, .24, 0), 36),
         words='Now the soldiers. The broken feeler goes first, up over its back, and stands on top of it, black in the moon where its legs stood before.',
         feel='the turn: the throne has changed hands (the same picture as 3)', eye='her head and jaws in the moon', cut='she lowers her head: straight on, from close by'),
    dict(name='last', seconds=2.5, panels=[(0, 'last')], light=.95, sun=BACK, beam=2, cam=still((.36, .46, .80), (-.04, .19, -.05), 26),
         words='She feels for the soft place behind its front body, sets her jaws and closes them, once. Its fangs open and slowly shut.',
         feel='it is over; clean, no cruelty', eye='the closing jaws', cut='slowly, on the shutting fangs, to the wide quiet picture'),
    dict(name='fold', seconds=5.5, panels=[(0, 'fold')], light=.95, sun=(-.85, .62, .30), beam=3, expo=1.1, cam=move(.5, 5.5, (.24, .44, 1.12), (.03, .055, .08), 32, (.30, .56, 1.36), (.04, .05, .06), 32),
         words='It draws its legs in under itself, all together, slower and slower, right side up. The ants step back and stand still. The young one goes up to THE foot and feels it, as she did at the start.',
         feel='quiet, respect; it was a great one', eye='the closing legs, then the one small ant that moves', cut='long; the next picture already moves to the right'),
    dict(name='legs_home', seconds=5.0, panels=[(0, 'legs_home')], light=.97, moon=(-.30, .29, -1.5), moonsize=2.2, sun=(-.3, .5, -1.2), beam=2, cam=move(0, 5, (.36, .13, 1.32), (.28, .105, .45), 36, (.66, .13, 1.32), (.58, .105, .45), 36),
         words='Home, to the right, by moonlight. Its legs go by like long poles, a big one at the thick end, a small one at the thin end. On one of them stands the rider; she still has not let go.',
         feel='pride, and the second laugh', eye='the poles one after another, the rider on the middle one', cut='after the last pole an empty bit of ground; then:'),
    dict(name='fang', seconds=6.0, panels=[(0, 'fang')], light=1, moon=(.0, .25, -1), moonsize=2.2, sun=(0, .5, -1.2), beam=2, cam=move(0, 6, (.92, .022, 1.00), (.94, .085, .55), 36, (1.02, .022, .97), (1.02, .085, .55), 36),
         words='The young one, all alone, with a fang nearly as long as she is, held up like a sword before the moon. The broken feeler lowers her big head and lets her go first. The young one walks on, out of the picture.',
         feel='we love her', eye='the fang in the moon', cut='the end: the moon and the empty ground stay for a second'),
]
for _i, _s in enumerate(SHOTS):
    _s.update(act='_tarantula_board_shots', t0=1000.0 * (_i + 1))
ALL = SHOTS

# the sheet: (shot, second, what stands under it)
SHEET = [('stream', 2, 'Dusk: the raid. The young one (red) runs ahead.'), ('stick', 1, 'Her feelers find a stick. And another.'), ('stick', 6, 'She looks up. Nothing moves.'),
         ('rear', 3, 'It rears and hisses, black in the moon.'), ('strike', .6, 'It strikes: ants fly.'), ('pinned', 1.5, 'The young one is under a foot.'),
         ('pinned', 3.4, 'The foot is lifted: away she runs.'), ('ring', 2, 'An empty ring. Nobody dares.'), ('dare', 2, 'The smallest one goes back in, to the same foot.'),
         ('count_a', 1.5, 'EIGHT legs stand. They come for the feet.'), ('count_a', 4.6, 'SEVEN. They wait under it, so it stays up.'), ('rider', 1, 'Shaken off, all but one: the rider.'),
         ('count_b', 3, 'SIX. It leans over.'), ('under', 1, 'It wants to put the foot down. It cannot.'), ('count_c', 3, 'FIVE. Three legs up, the others black with ants.'),
         ('slip', 2.5, 'The young one pulls her foot away: it sinks.'), ('over', 3, 'Now the soldiers. The broken feeler is on top.'), ('last', 1.5, 'The last bite.'),
         ('fold', 4, 'It folds its legs in. All stand still.'), ('legs_home', 2.5, 'Home. The rider still has not let go.'), ('fang', 3, 'One fang, the young one alone. Very proud.')]


class act(B.act):
    """The clock of the shots: 1000 times the shot's number and its own seconds."""

    def pose_at(self, t):
        s = ALL[max(0, min(len(ALL) - 1, int(t // 1000) - 1))] if t >= 1000 else None
        if s:
            t = B.at([n for a, n in s['panels'] if t % 1000 >= a - 1e-6][-1]) + .1
        return super().pose_at(t)


if os.environ.get('FIGHT_SHEET'):                   # all the sheet's pictures as one shot: much quicker to draw
    PICS = [(s, float(t)) for s, t in (q.split('@') for q in os.environ['FIGHT_SHEET'].split(','))]
    NUM = {s['name']: s for s in ALL}

    def _look(t, a):
        n, u = PICS[round(t - .5)]
        s = NUM[n]
        c = {k: s[k] for k in ('light', 'fill', 'moon', 'sun', 'beam', 'expo', 'haze', 'moonsize') if k in s}
        c.update(s['cam'](u, a))
        if isinstance(c['light'], tuple):
            c['light'] = c['light'][0] + (c['light'][1] - c['light'][0]) * u / s['seconds']
        return c

    class act(act):  # noqa: F811
        def pose_at(self, t):
            n, u = PICS[round(t - .5)]
            return super().pose_at(NUM[n]['t0'] + u)
    SHOTS = [dict(name='sheet', act='_tarantula_board_shots', t0=0, seconds=len(PICS), cam=_look)]


def draw(pics, w):
    """[(shot, second)] -> pictures"""
    os.environ['FIGHT_SHEET'], os.environ['FIGHT_SHOTS'] = ','.join(f'{n}@{t}' for n, t in pics), '_tarantula_board_shots'
    import fight_tarantula as ft
    t = [i + .5 for i in range(len(pics))]
    k = -(-len(t) // 2)
    return [im for _, _, im in ft.pictures([('sheet', p, None) for p in (t[:k], t[k:]) if p], w)]


def sheet(out, w=620, gap=10, foot=58):
    from PIL import Image, ImageDraw, ImageFont
    ims = draw([(n, t) for n, t, _ in SHEET], 1240)
    h = w * 9 // 16
    big, small = ImageFont.truetype('arialbd.ttf', 21), ImageFont.truetype('arial.ttf', 21)
    rows = -(-len(ims) // 3)
    im = Image.new('RGB', (3 * w + 4 * gap, rows * (h + foot) + gap), (22, 22, 28))
    d = ImageDraw.Draw(im)
    names = [s['name'] for s in SHOTS]
    for i, ((n, t, words), p) in enumerate(zip(SHEET, ims)):
        x, y = gap + (i % 3) * (w + gap), gap + (i // 3) * (h + foot)
        im.paste(p.resize((w, h), Image.LANCZOS), (x, y))
        k = names.index(n)
        parts = [q for q in SHEET if q[0] == n]
        head = f"{k + 1}{'abc'[parts.index((n, t, words))] if len(parts) > 1 else ''}  {SHOTS[k]['seconds']:g} s"
        d.text((x + 4, y + h + 5), head, font=big, fill=(255, 205, 120))
        d.text((x + 4 + d.textlength(head + '   ', font=big), y + h + 5), words, font=small, fill=(235, 235, 240))
    Path(out).parent.mkdir(parents=True, exist_ok=True)
    im.save(out, quality=91)
    print(out, im.size, len(SHOTS), 'shots', sum(s['seconds'] for s in SHOTS), 's')


if __name__ == '__main__':
    a = sys.argv[1:]
    if a and a[0] == 'try':
        import fight_tarantula as ft
        L = [(n, t) for n, t, _ in SHEET if len(a) < 3 or a[2] == 'all' or n in a[2].split(',')]
        ims = draw(L, int(a[3]) if len(a) > 3 else 960)
        ft.sheet([(n, t, im) for (n, t), im in zip(L, ims)], a[1], 2)
    else:
        sheet(a[0] if a else Path(__file__).resolve().parents[2] / 'Blockbench/Driver-ant-films/boards/fight_tarantula_board.jpg')
