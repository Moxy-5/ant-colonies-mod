"""One by one they give up: a last tap with the feelers, a pause, back into the stream. Only the one behind has not noticed, or does not want to."""
import math

import _rhino as rk
import _rhino_ants as ra
import driver_ants as da
import rhino_pull as rp

REASON = 'it does not move and there is nothing to bite off: what is not prey is left, and the smell of the way is stronger'
TRUE = ('Seen on army ants of America: scarab beetles that lay still were left after a few minutes, hardly hurt (Labidus praedator, Eciton burchelli; Rettenmeyer 1961), or not touched at all (Emlen 1996). '
        'Borrowed for Dorylus. Shortened: minutes to seconds. Invented: that each says goodbye in her own way, and the one who stays.')
PLACE = 'stream'
IN, OUT = {}, {'left': .31, 'soldier': .25, 'first': .28}
SECONDS = 7.0
A, B, C = 1.75, 3.45, 3.2                          # they set off: the medium one, the soldier, the small one
marks = {'the first one goes': A, 'the small one goes': C, 'the soldier goes': B, 'alone': 4.6}
track, ease, pulse, Y = ra.track, ra.ease, ra.pulse, rk.TURNED


def loc(n, f, up=None):
    return rk.LOC(n, f, up, yaw=Y)


def left():
    kind, p, h, u = rp.GRIPS['left']
    m = math.hypot(*u)
    c = loc(p[0] + u[0] / m * 4.15, p[1] + u[1] / m * 4.15)
    yaw = ra.facing(c, loc(*p))
    back = ra.ahead(c, yaw, -2.2)

    def acts(t):
        q = 2 * math.pi * t
        off = ease(t, .35, .55)
        tap = max(pulse(t, 1.00, .10, .12), pulse(t, 1.26, .09, .12))
        sigh = pulse(t, 1.42, .14, .30)
        more = dict(jaws=track(t, [(.28, -3), (.38, 24), (.75, 22), (.95, 0)]), pitch=6 * (1 - off) + 2 * pulse(t, .95, .2, .5), head=(7 * off * (1 - ease(t, A - .2, A)), 0, 14 * pulse(t, .62, .14, .22)), up=-.45 * sigh, belly=(-6 * sigh, 0, 0),
                    slide=(0, 1.6 * pulse(t, .92, .15, .55)))
        f = tuple((26 + 14 * off + 5 * math.sin(q * 1.2 + a), 28, 10 + 10 * off, 20) for a in (0, 2.2))
        return dict(more=more, goal=loc(*p, h), hold=1 - ease(t, .36, .52), feelers=f, feel=1 - ease(t, A, A + .3), pat={'l': (loc(5.9, 2.6, 3.4), tap)})
    out = [(back[0] + 7.5, back[1] - 1.0), (20.5, back[1] - 7), (20.5, -14), (16, -34), (13, -50)]
    return ra.Goer(kind, 'left', [('at', (*c, yaw)), ('step', .45, .85, (*back, yaw)), ('out', A, out)], SECONDS, acts)


def soldier():
    c = loc(1.5, 25.0)
    yaw = ra.facing(c, loc(0, 0)) - 4

    def acts(t):
        q = 2 * math.pi * t
        near = ease(t, 1.95, 2.25) * (1 - ease(t, 2.72, 2.95))
        tap = max(pulse(t, 2.25, .14, .16), pulse(t, 2.56, .12, .16))
        sigh = pulse(t, 2.95, .18, .40)
        more = dict(jaws=track(t, [(.0, 6), (1.8, 6), (2.0, 3), (2.95, 0), (3.1, 8), (3.4, 0)]), slide=(0, 1.6 * near), pitch=-2 * near - 1.5 * sigh, up=-.7 * sigh, head=(8 * near - 9 * sigh, 0, 6 * pulse(t, .9, .3, .7)), belly=(-5 * sigh, 0, 0))
        f = tuple((26 + 6 * math.sin(q * .7 + a), 26, 14, 18) for a in (0, 2.4))
        return dict(more=more, feelers=f, feel=1 - ease(t, B, B + .4), pat={'r': (loc(0, 12.6, 4.6), tap)})
    s = ra.Goer('soldier', 'soldier', [('at', (*c, yaw)), ('out', B, [(c[0] - 15, c[1] - 5), (c[0] - 19, -10), (-19, -42)])], SECONDS, acts)
    return s


def small():
    c = loc(9.6, -4.4)
    yaw = ra.facing(c, loc(4, -4))

    def acts(t):
        q = 2 * math.pi * t
        nib = pulse(t, .72, .10, .16)
        tap = max(pulse(t, 1.50, .11, .13), pulse(t, 1.80, .11, .13), pulse(t, 2.10, .11, .13))
        shrug = pulse(t, 2.6, .12, .25)
        more = dict(jaws=track(t, [(.45, 0), (.62, 28), (.80, 28), (.86, -4), (1.3, -3)]), slide=(0, 1.5 * nib + .8 * ease(t, 1.4, 1.5) * (1 - ease(t, 2.3, 2.45))), head=(14 * pulse(t, .86, .08, .3) + 8 * ease(t, 1.4, 1.6) * (1 - ease(t, C - .2, C)), 0, 16 * pulse(t, 1.1, .12, .2)), up=-.5 * shrug)
        f = tuple((26 + 6 * math.sin(q * 1.4 + a), 26, 10, 18) for a in (0, 2.4))
        return dict(more=more, feelers=f, feel=1 - ease(t, C, C + .3), pat={'l': (loc(6.1, -3.6, 3.0), tap)})
    return ra.Goer('small', 'first', [('at', (*c, yaw)), ('out', C, [(c[0] + 4.5, c[1] - 1.5), (c[0] + 5.5, c[1] - 11), (13, -32), (9, -50)])], SECONDS, acts)


def stubborn():
    kind, p, h, u = rp.GRIPS['stubborn']
    G = loc(*p, h)

    def words(t):
        q = 2 * math.pi * t
        pull = lambda a, b: ease(t, a, a + .15) * (1 - ease(t, b, b + .2))  # noqa: E731
        tug = max(pull(.2, 1.2), pull(1.6, 2.1), pull(3.3, 3.75), pull(5.55, 6.35))
        shake = tug * math.sin(q * 11.5)
        # the others go by: her feelers go with them, and come back
        see = max(pull(2.35, 3.0), pull(4.25, 5.2))
        fl = ((28 - 14 * tug + 14 * see + 6 * math.sin(q * 1.3), 26 + 30 * see, 14 + 10 * see + 4 * shake, 20 + 12 * see), (28 - 14 * tug + 14 * see + 6 * math.sin(q * 1.3 + 2), 26 + 6 * see, 14 + 10 * see + 4 * shake, 20))
        return dict(round=28, strong=.5, plant=1.0, tug=tug, up=.12 * shake, feelers=fl, belly=(6 * math.sin(q * .8) - 5 * tug, 10 * see, 0))
    return ra.Clinger(lambda t: G, lambda t: Y, SECONDS, words)


def scene():
    b = rk.Rhino()
    b.at, b.yaw = (0.0, 0.0), Y
    box = b.pose(tuck=1)
    L = {'left': left(), 'soldier': soldier(), 'first': small(), 'stubborn': stubborn()}
    scene.cast = b, L
    return [b] + [w.a for w in L.values()], lambda t: {'rhino': box, **{k: w.pose(t) for k, w in L.items()}}, SECONDS


def eye(t):
    return [{'from': [40, 18, 4], 'to': [2, 3, 2], 'fov': 44}, {'from': [16, 60, 6], 'to': [2, 0, 2], 'fov': 40}]
