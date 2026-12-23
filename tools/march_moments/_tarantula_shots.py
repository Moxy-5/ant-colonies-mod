"""The shots of the fight with the king baboon spider: which act, from when, how long, the camera and the light (tools/fight_tarantula.py films them)."""
import _tarantula as tk

SITE = {'hole': [-.95, -.75, .28], 'clear': 2.3,
        'stones': [[1.35, 0, -1.25, .5, .19, .31], [1.62, 0, -1.02, .19, .1, .19], [-1.75, 0, .55, .25, .12, .31]],
        'tufts': [[-1.9, -1.5, .6], [-1.45, -1.9, .75], [1.9, -1.7, .55], [.6, -2.1, .7], [2.3, -.6, .45], [-2.3, -.4, .5]]}


def still(frm, to, fov):
    return lambda t, a: {'from': frm, 'to': to, 'fov': fov}


SHOTS = [dict(name='test', act='_tarantula_test', t0=0, seconds=6, light=.9, cam=still((.2, .55, 2.3), (0, .12, 0), 32)),
         dict(name='moon', act='_tarantula_test', t0=0, seconds=6, light=.95, moon=(.0, .28, -1), sun=(-.3, .62, -.75), cam=still((0, .05, 1.9), (0, .32, 0), 30))]
