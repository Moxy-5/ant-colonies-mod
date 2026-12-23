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


COUNT = still((.05, 1.0, 1.62), (.04, .10, .06), 32)               # the one camera of the whole count: 32 degrees from above, and it never moves
COUNT_LIGHT = dict(light=.85, sun=BACK, beam=2.7, expo=1.16)

SHOTS = [
    dict(name='stream', seconds=4.0, light=(.50, .54), cam=move(0, 4, (1.86, .20, 1.78), (2.04, .05, .7), 32, (1.70, .19, 1.78), (1.88, .05, .7), 32),
         words='Dusk. The raid flows to the left over bare ground; the young one, small and red, runs ahead of it; the soldier with the broken feeler walks at its side.',
         feel='a living river, warm, busy; we choose one of them', eye='the young one, alone on empty ground before the dark stream', cut='she runs out of the picture on the left; we are close to her at once'),
    dict(name='stick', seconds=7.0, light=(.60, .66), cam=move(2.6, 4.6, (.42, .05, .66), (-.02, .045, .40), 24, (.29, .028, .88), (.035, .135, 0), 42),
         words='Her feelers find a stick. And another one. She looks up, the camera backs away and rises with her look: legs, knees, eyes. Then two seconds in which nothing at all moves.',
         feel='curious, then a cold stomach: how big it is', eye='the feeler tips on the black foot; then up the leg to the eyes', cut='from the stillness, hard, on the first jerk of its front legs'),
    dict(name='rear', seconds=5.0, light=.95, moon=(-.42, .39, -1.5), moonsize=2.6, sun=AGAINST, beam=1.8, fill=1.3, cam=move(.6, 5, (.50, .03, 1.50), (.05, .31, 0), 39, (.47, .03, 1.42), (.05, .335, 0), 37),
         words='THE POSTER. Up in 0.4 s: front legs in the sky, fangs out, black against the low moon. It hisses: feelers rub on the roots of its legs, bursts of about a second. The ants below lie flat.',
         feel='the boss has stood up', eye='head and fangs in the moon, then the tiny ones under it', cut='on the first inch of its fall'),
    dict(name='strike', seconds=2.0, light=.9, sun=BACK, beam=2, cam=still((.62, .06, 1.38), (.16, .22, .25), 38),
         words='It comes down like a hammer in 0.15 s, front feet first. Crumbs jump, ants fly in high, slow curves. One foot has come down on the young one.',
         feel='a bang; a gasp', eye='the fangs in the ground, then the ants in the sky', cut='when the last flying ant comes down: down to the foot on the left'),
    dict(name='pinned', seconds=4.5, light=.88, sun=BACK, beam=2, fill=1.4, cam=still((.30, .06, .80), (.055, .038, .44), 20),
         words='The young one under the foot: her legs row, she gets nowhere, she stops, looks up. The foot is lifted for the next step. Away she runs, to the right.',
         feel='she is lost; then we breathe again', eye='her head and front legs against the pale ground', cut='she runs off to the right, straight into the next picture: everybody runs'),
    dict(name='ring', seconds=4.0, light=.9, sun=BACK, beam=2.4, expo=1.12, cam=move(0, 4, (.30, 1.95, 2.15), (.05, 0, .05), 42, (.35, 2.15, 2.35), (.05, 0, .05), 42),
         words='From above: the wave has broken. A wide empty ring; at its edge hundreds, all heads in, nobody dares. In the middle it turns slowly, half up, from one side to the other.',
         feel='respect; a wrestling ring', eye='the empty ground round it', cut='to the edge of the ring on the right, down among them'),
    dict(name='dare', seconds=3.5, light=.9, sun=BACK, beam=2, cam=still((.80, .10, 1.55), (.42, .12, .35), 36),
         words='The front row. Nobody. Then the young one puts her head down and goes in, flat on the ground, towards THAT foot. The broken feeler looks after her, and takes a step too.',
         feel='the smallest one dares; it is a little funny', eye='the small one alone on the empty ground, the big head behind her', cut='on her step; the next picture sees the whole ring close'),
    dict(name='count_a', seconds=5.5, cam=COUNT, **COUNT_LIGHT,
         words='EIGHT legs stand. They come in low from all sides and take the feet. It lifts the first leg (left front), shakes it: and keeps it up, because they wait under it with open jaws. SEVEN.',
         feel='wait, that works', eye='the leg that goes up on the right, against the bare ground', cut='on the first shake, to the leg itself'),
    dict(name='rider', seconds=2.0, light=.9, sun=BACK, beam=2, cam=still((.70, .06, .95), (.50, .34, .15), 34),
         words='Close: the leg whips, ants fly off one by one. The rider does not. She hangs by her jaws alone, legs in the air, and goes round with it.',
         feel='a laugh in the middle of the fight', eye='the rider against the sky', cut='back at the end of a whip, the same movement seen from the old place'),
    dict(name='count_b', seconds=4.5, cam=COUNT, **COUNT_LIGHT,
         words='The same place, the same light. More of them; the sleeves on the standing legs grow. The third leg on that side goes up and stays up. SIX. It leans over to the other side.',
         feel='we start counting', eye='the second raised leg; the lean of the body', cut='when it tries to put the first one down again'),
    dict(name='under', seconds=2.0, light=.9, sun=BACK, beam=2, cam=still((.56, .035, .62), (.42, .09, .2), 42),
         words='From the ground: the foot comes down, slowly, to feel. Under it a ring of open jaws, standing up on their hind legs. It snatches the foot away.',
         feel='now it is the one that is afraid', eye='the gap between the foot and the jaws', cut='on the snatch upwards'),
    dict(name='count_c', seconds=5.0, cam=COUNT, **COUNT_LIGHT,
         words='The one between them goes up too. FIVE. Three legs in the air like three fingers, five on the ground, black with ants to the knee. It leans far over, it trembles. A long second.',
         feel='it cannot get out of this; we nearly pity it', eye='the three raised legs, then the trembling front foot next to us', cut='down to that foot, on the first slip'),
    dict(name='slip', seconds=4.0, light=.9, sun=BACK, beam=2.2, cam=move(0, 3, (.42, .40, 1.30), (.05, .08, .22), 36, (.46, .30, 1.22), (.05, .06, .24), 36),
         words='The young one is on her foot again and pulls. It slides: a little, a little, away. The raised legs come down everywhere at once, too late, and the body sinks onto the ground.',
         feel='the smallest one tipped it over', eye='the young one and the sliding foot in front, then the body coming down behind', cut='a beat of quiet; something big comes in at the edge of the picture'),
    dict(name='over', seconds=4.5, light=.95, moon=(-.40, .36, -1.35), moonsize=2.4, sun=AGAINST, beam=2, cam=still((.40, .08, 1.35), (0, .24, 0), 36),
         words='Now the soldiers. The broken feeler goes first, up over its back, and stands on top of it, black in the moon where its legs stood before.',
         feel='the turn: the throne has changed hands (the same picture as 3)', eye='her head and jaws in the moon', cut='she lowers her head: straight on, from close by'),
    dict(name='last', seconds=2.5, light=.95, sun=BACK, beam=2, cam=still((.36, .46, .80), (-.04, .19, -.05), 26),
         words='She feels for the soft place behind its front body, sets her jaws and closes them, once. Its fangs open and slowly shut.',
         feel='it is over; clean, no cruelty', eye='the closing jaws', cut='slowly, on the shutting fangs, to the wide quiet picture'),
    dict(name='fold', seconds=5.5, light=.95, sun=(-.85, .62, .30), beam=3, expo=1.1, cam=move(.5, 5.5, (.24, .44, 1.12), (.03, .055, .08), 32, (.30, .56, 1.36), (.04, .05, .06), 32),
         words='It draws its legs in under itself, all together, slower and slower, right side up. The ants step back and stand still. The young one goes up to THE foot and feels it, as she did at the start.',
         feel='quiet, respect; it was a great one', eye='the closing legs, then the one small ant that moves', cut='long; the next picture already moves to the right'),
    dict(name='legs_home', seconds=5.0, light=.97, moon=(-.30, .29, -1.5), moonsize=2.2, sun=(-.3, .5, -1.2), beam=2, cam=move(0, 5, (.36, .13, 1.32), (.28, .105, .45), 36, (.66, .13, 1.32), (.58, .105, .45), 36),
         words='Home, to the right, by moonlight. Its legs go by like long poles, a big one at the thick end, a small one at the thin end. On one of them stands the rider; she still has not let go.',
         feel='pride, and the second laugh', eye='the poles one after another, the rider on the middle one', cut='after the last pole an empty bit of ground; then:'),
    dict(name='fang', seconds=6.0, light=1, moon=(.0, .25, -1), moonsize=2.2, sun=(0, .5, -1.2), beam=2, cam=move(0, 6, (.92, .022, 1.00), (.94, .085, .55), 36, (1.02, .022, .97), (1.02, .085, .55), 36),
         words='The young one, all alone, with a fang nearly as long as she is, held up like a sword before the moon. The broken feeler lowers her big head and lets her go first. The young one walks on, out of the picture.',
         feel='we love her', eye='the fang in the moon', cut='the end: the moon and the empty ground stay for a second'),
]
for _s in SHOTS:
    _s.update(act='_tarantula_act', t0=0.0)
