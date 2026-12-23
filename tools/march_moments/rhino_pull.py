"""Three pull, in three directions. Nothing. They pull harder, and very slowly, like a roundabout, it turns on the spot and takes them along. It stops. They look at it:
it is exactly the same beetle, only the other way round."""
import math

import _rhino as rk
import _rhino_ants as ra
import driver_ants as da

REASON = 'the fringe of hairs under the shell is the one thing jaws can close on, and what is held is pulled, each to where she stands'
TRUE = ('Seen on army ants of America: three workers held a beetle by legs on opposite sides while others pulled at the ridges of its thorax, and it got away (a histerid; Rettenmeyer 1961); pulling a prey to all sides is how '
        'they spread it. Borrowed for Dorylus. Invented: the hairs as a handle, and that it turns.')
PLACE = 'stream'
IN, OUT = {}, {}
SECONDS = 6.4
HEAVE, REST, AGAIN, GIVE, STOP, OFF = .30, 1.20, 1.72, 2.28, 4.28, 4.95
marks = {'heave': HEAVE, 'nothing': REST, 'again': AGAIN, 'it turns': GIVE, 'it stops': STOP, 'one lets go': OFF}
track, ease, pulse = ra.track, ra.ease, ra.pulse


def turn_at(t):
    """Round it goes, slowly."""
    k = max(0.0, min(1.0, (t - GIVE) / (STOP - GIVE)))
    e = k * k * (3 - 2 * k) if k < 1 else 1.0
    return rk.YAW + (rk.TURNED - rk.YAW) * e


def yaw_at(t):
    """A small jerk and a doubt before it. The ants stand by the turn, not by the jerk: only their jaws feel that."""
    return turn_at(t) - 1.2 * ease(t, GIVE - .28, GIVE - .20) * (1 - ease(t, GIVE, GIVE + .8))


# who, where she holds it (n, f), how high, which way she pulls (n, f)
GRIPS = {'left': ('medium', (5.0, .9), 1.35, (.62, .78)), 'far': ('medium', (-4.6, 2.2), 1.35, (-.86, .50)), 'stubborn': ('small', (1.7, -10.3), 1.30, (.50, -.87))}


def puller(label, b, acts_more=lambda t, w: w, end=None):
    kind, p, h, u = GRIPS[label]
    size, m = da.SIZE[kind], math.hypot(*u)
    far = (8.2 if kind == 'medium' else 6.9) * size - (.95 if kind == 'medium' else .35)
    c = (p[0] + u[0] / m * far, p[1] + u[1] / m * far)
    side = math.degrees(math.atan2(*rk.LOC(-u[0], -u[1], yaw=0))) + 180     # her heading, told from its own

    def place(t):
        y = turn_at(t)
        return (*rk.LOC(*c, yaw=y), side + y)
    lag = {'left': 0, 'far': .10, 'stubborn': -.12}[label]
    F = ((28, 30, 14, 24), (28, 30, 14, 24)) if kind == 'medium' else ((28, 28, 14, 20),) * 2

    def acts(t):
        s = t - lag
        q = 2 * math.pi * t
        one, two = ease(s, HEAVE, HEAVE + .18) * (1 - ease(s, REST, REST + .22)), ease(s, AGAIN, AGAIN + .18) * (1 - ease(s, STOP - .45, STOP - .05))
        wind = max(pulse(s, HEAVE - .22, .16, .10), pulse(s, AGAIN - .26, .20, .10))
        k = one + 1.25 * two * (1 - .55 * ease(s, GIVE + .2, GIVE + .7))
        shake = k * (.5 + .5 * math.sin(q * .7) ** 2) * math.sin(q * 11.5 + lag * 40)
        wonder = ease(s, REST + .15, REST + .3) * (1 - ease(s, AGAIN - .28, AGAIN - .1)) + ease(s, STOP + .1, STOP + .3)
        tilt = track(s, [(STOP + .35, 0), (STOP + .55, 1), (OFF + .1, 1), (OFF + .35, 0)])
        more = dict(pitch=12.5 * k - 3 * wind, up=.10 * shake + .2 * wind, roll=1.0 * shake, chest=(-4 * k, 0, 0), waist=(-7 * k, 0, 0), belly=(-14 * k + 4 * wind + 2 * shake, 0, 0), head=(4 * k, 0, 0), jaws=-3)
        fl = tuple((26 - 14 * k + 24 * wonder + 6 * wonder * math.sin(q * 1.3 + a), 26 + 10 * k, 12 + 16 * wonder + 5 * shake, 18 + 8 * k) for a in (0, 2.2))
        y = yaw_at(t)
        dig = {}                                    # her feet dig for a hold, one after the other
        for i, n in enumerate(('l3', 'r2', 'r3', 'l2')):
            a = (t * 2.3 + i * .25 + lag) % 1
            v = (a - .72) / .28 if a > .72 else 0
            g = min(1, two) * (1 - ease(t, GIVE - .35, GIVE - .05))
            dig[n] = ((.5 if n[0] == 'l' else -.5) * g, .9 * math.sin(math.pi * v) * g, (-1.1 * (1 - a / .72) if a < .72 else -1.1 * v) * g)
        w = dict(more=more, feet_more=dig, goal=rk.LOC(*p, h, yaw=y), hold=1.0, feelers=fl, feel=1.0, tilt=tilt, wonder=wonder)
        return acts_more(t, w)
    way = [('at', place(0)), ('ride', GIVE - .05, STOP + .02, place, 4.0 if kind == 'medium' else 6.0)]
    return ra.Goer(kind, label, way + (end(place(STOP + .1)) if end else []), SECONDS, acts)


def lets_go(t, w):
    """The one on the far side has had enough: jaws open, a step back, her head to one side."""
    k = ease(t, OFF, OFF + .12)
    w['hold'] = 1 - ease(t, OFF + .02, OFF + .20)
    more = w['more']
    more['jaws'] = track(t, [(OFF - .08, -3), (OFF + .06, 26), (OFF + .7, 26), (OFF + .95, 2)])
    look = ease(t, OFF + .35, OFF + .55)
    more['head'] = (more['head'][0] + 10 * k, 16 * look, 22 * look)
    return w


def nosy():
    """A small one comes to see what they have got; the next scene finds her nibbling at it."""
    c = rk.LOC(9.6, -4.4, yaw=rk.TURNED)
    yaw = ra.facing(c, rk.LOC(4, -4, yaw=rk.TURNED))
    F = ((26, 26, 10, 18),) * 2
    return ra.Goer('small', 'first', [('in', 5.0, [(c[0] + 34, c[1] - 6), (c[0] + 14, c[1] - 3), c], yaw)], SECONDS, lambda t: dict(more=dict(jaws=0), feelers=F, feel=ease(t, 4.7, 4.95)))


def onlooker():
    """The soldier has had her turn. She stands by, and the horn comes round to her."""
    c = rk.LOC(1.5, 25.0, yaw=rk.TURNED)
    yaw = ra.facing(c, (0, 0)) - 4

    def acts(t):
        q, k = 2 * math.pi * t, ease(t, GIVE + .5, STOP)
        f = tuple((26 + 6 * math.sin(q * .7 + a), 26, 14, 18) for a in (0, 2.4))
        return dict(more=dict(jaws=6, head=(4 * k, -16 * (1 - k), -9 * (1 - k) + 7 * pulse(t, STOP + .2, .25, .6)), slide=(0, -1.2 * k)), feelers=f, feel=1.0)
    return ra.Goer('soldier', 'soldier', [('at', (*c, yaw))], SECONDS, acts)


def scene():
    b = rk.Rhino()
    b.at = (0.0, 0.0)
    L = {'left': puller('left', b), 'stubborn': puller('stubborn', b),
         'far': puller('far', b, lets_go, lambda p: [('step', OFF + .10, OFF + .50, (*ra.ahead(p, p[2], -2.6), p[2]))]), 'soldier': onlooker(), 'first': nosy()}

    def beetle(t):
        b.yaw = yaw_at(t)
        jerk = pulse(t, GIVE - .28, .05, .12)
        return b.pose(tuck=1, roll=.5 * jerk)
    scene.cast = b, L
    return [b] + [w.a for w in L.values()], lambda t: {'rhino': beetle(t), **{k: w.pose(t) for k, w in L.items()}}, SECONDS


def eye(t):
    return [{'from': [36, 20, 4], 'to': [0, 3, 0], 'fov': 38}, {'from': [8, 48, 6], 'to': [0, 0, 0], 'fov': 34}]
