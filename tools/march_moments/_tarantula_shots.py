"""The shots of the fight with the king baboon spider: how long, the camera and the light, and in words what happens, what one should feel, where the eye should be and how it cuts to the next one
(tools/fight_tarantula.py films them; who moves how: _tarantula_spider.py, _tarantula_ants.py, _tarantula_crowd.py). Taken over from the storyboard (_tarantula_board_shots.py), and then changed.

THE SIDE: the spider sits before its burrow on the left and looks to the right and to the camera; the ants come from the right. The camera stays on the near side (z > 0) through the whole fight.
Fighting goes to the LEFT, going home goes to the RIGHT. Its right front foot, r1, next to the camera, is the young one's foot: she finds it, it is on her, she is on it in the whole count, it slips."""
import _tarantula as T

SITE = {'hole': [-.95, -.75, .28], 'clear': 2.3,
        'stones': [[1.35, 0, -1.25, .5, .19, .31], [1.62, 0, -1.02, .19, .1, .19], [-1.75, 0, .55, .25, .12, .31]],
        'tufts': [[-1.9, -1.5, .6], [-1.45, -1.9, .75], [1.9, -1.7, .55], [.6, -2.1, .7], [2.3, -.6, .45], [-2.3, -.4, .5]]}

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


def fade(cam, expo, keys):
    """The camera, and its light going down or up: keys (second, how much of the light)."""
    return lambda t, a: {**cam(t, a), 'expo': expo * T.track(t, keys)}


COUNT = still((.05, 1.0, 1.62), (.02, .14, .05), 28)               # the one camera of the whole count, from above, always from the same side; each time a little lower and nearer to its face
COUNT_B = still((.12, .86, 1.66), (.03, .175, .05), 28)
COUNT_C = still((.30, .42, 1.76), (.05, .165, .05), 26)


def stick_cam(t, a):
    """She looks up and the camera with her; meanwhile the evening goes and the moon stands behind it."""
    return {**move(2.6, 4.6, (.42, .05, .66), (-.02, .045, .40), 24, (.29, .028, .88), (.035, .135, 0), 42)(t, a), 'light': .62 + .24 * T.ease(t, 2.6, 6.2)}


def strike_cam(t, a):
    """Till it hits, the last picture of `rear`; the cut is hidden in the blow."""
    if t < .25:
        return {'from': (.47, .03, 1.42), 'to': (.05, .335, 0), 'fov': 37, 'moon': (-.42, .39, -1.5), 'moonsize': 3.2, 'sun': AGAINST, 'beam': 1.8, 'fill': 1.3}
    return {'from': (.62, .06, 1.38), 'to': (.16, .22, .25), 'fov': 38, 'fill': 1.0}


def last_cam(t, a):
    """Two pictures: from the side of her whole jaw, one sees it go in; as it jolts up, from the other side, its fangs."""
    if t < 1.08:
        return {'from': (-.12, .62, .32), 'to': (-.02, .14, -.03), 'fov': 22, 'sun': (-.5, .6, .3)}
    return {'from': (.62, .27, .24), 'to': (-.02, .13, .03), 'fov': 27, 'sun': (.80, .6, -.30)}


def fang_cam(t, a):
    """It stands, then goes with her to the right, draws back a little so that the old one behind her is in the picture too; at the very end the light goes."""
    x, k = T.flow(t, [(0, .86), (2.6, .98), (4.6, 1.02), (7.5, 1.60)]), T.ease(t, 6.0, 7.7)
    return {'from': (x, .022, 1.06 + .12 * k), 'to': (x + .03, .095 + .005 * k, .55 + .08 * k), 'fov': 36, 'moon': (-.035 + .075 * T.ease(t, 4.4, 7.4), .195, -1),
            'expo': T.track(t, [(8.5, 1), (9.2, .05)])}


COUNT_LIGHT = dict(light=.85, sun=BACK, beam=2.7, expo=1.16)

SHOTS = [
    dict(name='stream', seconds=4.0, light=(.50, .54), cam=move(0, 4, (1.86, .20, 1.78), (2.04, .05, .7), 32, (1.70, .19, 1.78), (1.88, .05, .7), 32),
         words='Dusk. The raid flows to the left over bare ground; the young one, small and red, runs ahead of it; the soldier with the broken feeler walks at its side.',
         feel='a living river, warm, busy; we choose one of them', eye='the young one, alone on empty ground before the dark stream', cut='she runs out of the picture on the left; we are close to her at once'),
    dict(name='stick', seconds=6.4, light=.62, moon=(-.42, .39, -1.5), moonsize=3.2, cam=stick_cam,
         words='Her feelers find a stick. And another one. She looks up, the camera backs away and rises with her look: legs, knees, eyes; she is alone and tiny before it. Then a second and a half in which nothing at all moves.',
         feel='curious, then a cold stomach: how big it is', eye='the feeler tips on the black foot; then up the leg to the eyes', cut='from the stillness, hard, on the first jerk of its front legs'),
    dict(name='rear', seconds=4.2, light=.92, moon=(-.42, .39, -1.5), moonsize=3.2, sun=AGAINST, beam=1.8, fill=1.3, cam=move(.6, 4.2, (.50, .03, 1.50), (.05, .31, 0), 39, (.47, .03, 1.42), (.05, .335, 0), 37),
         words='THE POSTER. Up in 0.4 s: front legs in the sky, fangs out, black against the low moon. It hisses: feelers rub on the roots of its legs, bursts of about a second. The ants below lie flat.',
         feel='the boss has stood up', eye='head and fangs in the moon, then the tiny ones under it', cut='on the first inch of its fall'),
    dict(name='strike', seconds=2.0, light=.92, moon=(-.42, .39, -1.5), moonsize=2.4,  sun=BACK, beam=2, cam=strike_cam,
         words='It comes down like a hammer in 0.15 s, front feet first. Crumbs jump, ants fly in high, slow curves. One foot has come down on the young one.',
         feel='a bang; a gasp', eye='the fangs in the ground, then the ants in the sky', cut='when the last flying ant comes down: down to the foot on the left'),
    dict(name='pinned', seconds=4.1, light=.88, sun=BACK, beam=2, fill=1.4, cam=still((.30, .06, .80), (.055, .038, .44), 20),
         words='The young one under the foot: her legs row, she gets nowhere, she stops, looks up. The foot is lifted for the next step. Away she runs, to the right.',
         feel='she is lost; then we breathe again', eye='her head and front legs against the pale ground', cut='she runs off to the right, straight into the next picture: everybody runs'),
    dict(name='ring', seconds=3.4, light=.9, sun=BACK, beam=2.4, expo=1.12, cam=move(0, 3.4, (.30, 1.80, 1.98), (.05, 0, .10), 42, (.35, 2.05, 2.25), (.05, 0, .10), 42),
         words='From above: the wave has broken. A wide empty ring; at its edge hundreds, all heads in, nobody dares. In the middle it turns slowly, half up, from one side to the other.',
         feel='respect; a wrestling ring', eye='the empty ground round it', cut='to the edge of the ring on the right, down among them'),
    dict(name='dare', seconds=3.5, light=.92, moon=(-.42, .39, -1.5), moonsize=2.4,  sun=BACK, beam=2, cam=move(1.5, 3.5, (.80, .10, 1.52), (.42, .11, .35), 34, (.58, .075, 1.22), (.22, .10, .30), 31),
         words='The front row. Nobody. Then the young one puts her head down and goes in, flat on the ground, towards THAT foot. The broken feeler looks after her, and takes a step too.',
         feel='the smallest one dares; it is a little funny', eye='the small one alone on the empty ground, the big head behind her', cut='on her step; the next picture sees the whole ring close'),
    dict(name='count_a', seconds=3.6, cam=COUNT, **COUNT_LIGHT,
         words='EIGHT legs stand. They come in low from all sides and take the feet. It leans over, lifts the first leg (left front) and shakes it. SEVEN.',
         feel='wait, that works', eye='the leg that goes up on the right, against the bare ground', cut='on the first shake, to the leg itself'),
    dict(name='rider', seconds=2.0, light=.9, sun=BACK, beam=2, cam=still((.70, .06, .95), (.50, .34, .15), 34),
         words='Close: the leg whips, ants fly off one by one. The rider does not. She hangs by her jaws alone, legs in the air, and goes round with it.',
         feel='a laugh in the middle of the fight', eye='the rider against the sky', cut='back at the end of a whip, the same movement seen from the old place'),
    dict(name='under', seconds=2.4, light=.9, sun=BACK, beam=2.4, fill=2.0, cam=still((-.02, .048, -.03), (.315, .085, .30), 40),
         words='From under its own belly, looking out: the foot comes down to stand again. Under it a ring of open jaws, up on their hind legs. They bite, one hangs on; the foot is snatched away and she drops off. THAT is why it stays up.',
         feel='now it is the one that is afraid', eye='the gap between the foot and the jaws', cut='on the snatch upwards'),
    dict(name='count_b', seconds=3.0, cam=COUNT_B, **COUNT_LIGHT,
         words='The leg stays up: it cannot put it down. More of them; the sleeves on the standing legs grow. The third leg on that side goes up too and stays up. SIX. It lurches and leans over to the other side.',
         feel='we start counting', eye='the second raised leg; the lean of the body', cut='when it tries to put the first one down again'),
    dict(name='count_c', seconds=3.9, cam=COUNT_C, **COUNT_LIGHT,
         words='The one between them goes up too. FIVE. Three legs in the air like three fingers, five on the ground, black with ants to the knee. It leans far over, it trembles. A long second.',
         feel='it cannot get out of this; we nearly pity it', eye='the three raised legs, then the trembling front foot next to us', cut='down to that foot, on the first slip'),
    dict(name='slip', seconds=4.0, light=.92, moon=(-.42, .39, -1.5), moonsize=2.4,  sun=(-.12, .6, -.85), beam=2.2, cam=move(1.2, 2.0, (.20, .14, 1.02), (.055, .078, .37), 29, (.34, .13, 1.22), (.12, .10, .25), 36),
         words='The young one is on her foot again and pulls. It slides: a little, a little, away. The raised legs come down everywhere at once, too late, and the body sinks onto the ground.',
         feel='the smallest one tipped it over', eye='the young one and the sliding foot in front, then the body coming down behind', cut='a beat of quiet; something big comes in at the edge of the picture'),
    dict(name='over', seconds=4.0, light=.95, moon=(-.40, .33, -1.35), moonsize=2.2, sun=AGAINST, beam=2, cam=move(0, 4, (.30, .07, 1.12), (.00, .26, 0), 27, (.27, .07, 1.02), (-.01, .285, 0), 26),
         words='Now the soldiers. The broken feeler goes first, up over its back, and stands on top of it, black in the moon where its legs stood before.',
         feel='the turn: the throne has changed hands (the same picture as 3)', eye='her head and jaws in the moon', cut='she lowers her head: straight on, from close by'),
    dict(name='last', seconds=2.6, light=.92, sun=(-.5, .6, .3), beam=2.2, fill=1.25, expo=.9, cam=last_cam,
         words='From its side: the gap between its front body and its big back body. She feels for it, stands over it with her jaws wide open, sets them in and closes them, once. Its front body jolts up, its fangs open and slowly shut.',
         feel='it is over; clean, no cruelty', eye='the closing jaws', cut='slowly, on the shutting fangs, to the wide quiet picture'),
    dict(name='fold', seconds=6.0, light=.95, sun=(-.7, .6, -.35), beam=2.6, fill=1.3, cam=move(2.5, 4.8, (.27, .37, 1.30), (.03, .085, .06), 35, (.24, .20, 1.10), (.03, .10, .08), 27),
         words='The old one stands still on its back. All the others let go, climb down and step back. It draws its legs in round itself, all together, slower and slower. The young one goes up to THE foot and feels it, as she did at the start; the old one lowers her head.',
         feel='quiet, respect; it was a great one', eye='the closing legs, then the one small ant that moves', cut='long; the next picture already moves to the right'),
    dict(name='legs_home', seconds=4.3, light=.97, moon=(-.10, .275, -1.5), moonsize=2.4, sun=(-.7, .6, .15), beam=2.0, fill=1.35, expo=.92, cam=move(0, 4.3, (.36, .036, 1.30), (.28, .130, .45), 33, (.62, .036, 1.30), (.54, .130, .45), 33),
         words='Home, to the right, by moonlight. Its legs go by like long poles, a big one in front at the thin end, a small one behind at the thick end. On one of them stands the rider; she still has not let go.',
         feel='pride, and the second laugh', eye='the poles one after another, the rider on the middle one', cut='after the last pole an empty bit of ground; then:'),
    dict(name='fang', seconds=9.2, light=1, moon=(.05, .20, -1), moonsize=2.2, sun=(0, .5, -1.2), beam=2, cam=fang_cam,
         words='The young one, all alone, with a fang nearly as long as she is, held up like a sword before the moon. The broken feeler stands in her way, sees her, steps aside and lowers her big head. The young one walks past her and on; the camera goes with her: the last picture is she, the fang and the moon, and the old one behind her, looking after her.',
         feel='we love her', eye='the fang in the moon', cut='the end: the moon and the empty ground stay for a second'),
]
for _s in SHOTS:
    _s.update(act='_tarantula_act', t0=0.0)
