"""Hello, "It's you!" (2026-12-23): the key poses of two grown elephants that meet again, body first (tools/elephant_act.py).

    python tools/elephant_hello.py <folder>                    # the sheet of key poses, the black shapes, and a report of cuts and feet
    python tools/elephant_hello.py <folder> --film [tusker]    # the scene in time (cast): hello.mp4 and hello_close.mp4
    python tools/elephant_hello.py <folder> --check [tusker]   # what goes through what, the feet, the knees

She waits with her back to him; he calls; she cannot believe it; he hurries in and brakes; it bursts out of her; his trunk goes to her
mouth; they press in shoulder to shoulder, swaying; one long breath out, each trunk over the other's back. (Real ones: ElephantVoices; Poole and Granli 2011; Moss;
Eleuteri 2024. They meet face to face, then turn side by side, rub and rest on each other. Pushing foreheads is sparring.)
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from elephant_act import Act, report, sheet  # noqa: E402
from elephant_play import Play, check, film, smooth  # noqa: E402

BULL, COW = '', 'cow'
BEATS = [
    ('"Hey!"  A voice behind her', [
        (BULL, (0, 0), 0, Act(forward=5, pitch=-2, chest=(-3, 0, 0), neck=(-13, 0, 0), head=(-12, 0, 0), jaw=24, ears=(30, 14, 0), gaze=(1, 0), tail=(40, 0, 10),
                              feet={'fl': (7, 0, 0), 'br': (-3, 0, 0)}, trunk=[0, 62, -100, -100, 0, 0, -.2, -1, 1.1, .4])),
        (COW, (0, -225), 14, Act(forward=2, side=3, roll=3, neck=(5, 14, 0), head=(3, 18, 8), ears=((6, 0, 0), (45, 16, 0)), gaze=(-1, 0), tail=(6, 0, 0),
                                 feet={'bl': (-10, 0, 0), 'fr': (8, 0, 0)}))]),
    ('"Is it really you?"', [
        (BULL, (0, 0), 0, Act(forward=5, pitch=2, roll=3, chest=(0, 6, 4), hips=(0, -6, -4), neck=(-18, 0, 0), head=(-9, 0, 0), jaw=16,
                              ears=(25, 14, 0), gaze=(1, 0), tail=(78, 0, 20), swing=(-9, 0),
                              feet={'fl': (9, 0, 5), 'fr': (-2, 0, 0), 'bl': (-3, 0, 0), 'br': (6, 0, 0)})),
        (COW, (0, -240), 165, Act(forward=-5, pitch=-2, chest=(-5, 0, 0), neck=(-20, 6, 0), head=(-5, 6, 0), ears=(45, 14, 6), gaze=(1, .5), tail=(14, 0, 0),
                                  feet={'fl': (5, 0, 5), 'br': (-3, 0, 0)}))]),
    ('"It\'s YOU!"', [
        (BULL, (0, 0), 0, Act(forward=-6, pitch=-3, chest=(6, 0, 0), hips=(-5, 0, 0), neck=(-4, 0, 0), head=(-4, 0, 0), jaw=16, ears=(38, 12, -10), gaze=(1, 0),
                              tail=(60, 0, 30), swing=(-15, 0), feet={'fl': (4, 0, 0), 'br': (-5, 0, 0)})),
        (COW, (0, -205), 180, Act(chest=(-4, 0, 0), neck=(-22, 0, 0), head=(-16, 0, 0), jaw=28, ears=(26, 22, 0), gaze=(1, 0),
                                  tail=(80, 0, 20), feet={'fl': (3, 0, 0)}, trunk=[0, 88, -84, -160, 0, 0, -.1, -1, 1.05, .5]))]),
    ('His weight rolls into the touch', [
        (BULL, (0, 0), 0, Act(forward=6, pitch=2, roll=3, chest=(5, 0, 0), neck=(-9, 0, 0), head=(-6, 0, 0), ears=(20, 14, 0), shut=.55, tail=(55, 0, 15),
                              feet={'fl': (8, 0, 0), 'fr': (3, 0, 0)}, trunk=[0, -4, 4, -118, 0, 0, -.6, -1, 1.1, .4], on='mouth')),
        (COW, (-4, -141), 180, Act(forward=-4, side=4, pitch=-2, roll=-4, chest=(-4, 0, 0), neck=(-14, 0, 0), head=(-10, 0, 6), jaw=24, ears=(34, 20, 0), shut=.5, tail=(75, 15, 15),
                                   feet={'fr': (5, 0, 0), 'bl': (-4, 0, 0)}, trunk=[18, 92, -70, -150, .3, .5, 0, -1, 1.05, .5]))]),
    ('Shoulder to shoulder, swaying', [
        (BULL, (0, 0), 0, Act(side=-3, chest=(-2, 0, -3), neck=(-28, -8, 0), head=(7, -14, -4), jaw=20,
                              ears=((36, 20, 0), (-6, 14, 0)), shut=.35, tail=(78, 25, 15), trunk=[2, 90, -82, -130, 0, 0, -.1, -1, 1.05, .5])),
        (COW, (-53, -80), 180, Act(side=-3, chest=(0, 0, -3), neck=(-6, 6, 0), head=(-7, 10, -4), jaw=16,
                                   ears=((8, 10, 0), (-6, 10, 0)), shut=.35, tail=(80, -25, 15), trunk=[-6, 40, -84, -50, -.1, -.1, -.5, -1, 1.05, .5]))]),
    ('One long breath out', [
        (BULL, (0, 0), 0, Act(side=-7, chest=(0, 0, -3), neck=(-25, -8, 0), head=(6, -14, -6), ears=((-10, -8, 0), (-14, -6, 0)), shut=1,
                              trunk=[2, 4, -16, -45, -.1, 0, 0, -1, 1.1, .5], on='back')),
        (COW, (-53, -80), 180, Act(side=-7, chest=(0, 0, -3), neck=(2, 5, 0), head=(3, 8, -6), ears=((4, -8, 0), (-14, -6, 0)), shut=1,
                                   trunk=[4, 12, -26, -45, -.1, .8, 1.6, -1, 1.2, .8], on='back'))]),
]


def like(beat, who, **new):
    """The key pose of one of them, some of it changed."""
    act = BEATS[beat][1][who][3]
    on = act.aim[0][1][12:]
    was = {**act.v, 'feet': act.steps, 'trunk': act.aim[0][1][:10] if act.aim[0][1][10] else None, 'on': on[0] if on else None}
    return Act(**{**was, **new})


def on(t, *spans):
    """0 to 1 to 0: (rises from, is there, leaves, is gone)."""
    return max(smooth((t - a) / (b - a)) * (1 - smooth((t - c) / (d - c))) for a, b, c, d in spans)


def breath(t, late=0.0):
    """In and out; one held before the joy; and at 14 seconds the long one: a deep breath in, and all of it out."""
    x = math.sin(2 * math.pi * (t - late) / 3.4) * on(t, (.1, .8, 4.6, 4.9), (6.3, 6.8, 13.0, 13.5), (15.8, 16.3, 16.6, 17.1))
    deep = max(on(t - late * .25, (13.6, 14.2, 14.3, 15.0)), .7 * on(t, (5.1, 5.6, 5.65, 5.85)))
    out = on(t - late * .25, (14.3, 15.0, 15.3, 16.0))
    return {'down': -.4 * x - .4 * deep + .5 * out, 'chest': (-.7 * x - 3 * deep, 0, 0), 'neck': (.6 * x - 4 * deep + 3 * out, 0, 0), 'ears': (5 * deep, 0, 0) * 2}


def add(*parts):
    out = {}
    for part in parts:
        for n, v in part.items():
            v = v if isinstance(v, tuple) else (v,)
            old = out.get(n, (0,) * len(v))
            out[n] = tuple(a + b for a, b in zip(old, v))
    return out


SWAY = 1.5                                                     # seconds, there and back


def together(t, way):
    """The two lean on each other and sway as one weight (way: 1 him, -1 her: they look opposite ways), rubbing along each other as they go."""
    x, much = 2 * math.pi * (t - 11.0) / SWAY, on(t, (10.8, 11.5, 13.0, 13.7))
    side, along = much * math.sin(x), much * math.cos(x)
    return {'side': 6.5 * way * side, 'roll': 1.5 * way * side, 'forward': 1.5 * along, 'chest': (0, 0, 3 * way * side), 'neck': (2 * side, 3 * way * along, 0), 'head': (0, 0, 3 * way * side)}


def touch(t, late=0.0):
    """The mouth touch: slow nods and chews of the one whose trunk feels, or whose mouth is felt."""
    much = on(t, (7.6, 7.9, 9.1, 9.4))
    return much * math.sin(2 * math.pi * 1.25 * (t - late)), much * math.sin(2 * math.pi * .7 * (t - late))


def flick(t, *when):
    """One quick beat of an ear at each of these moments."""
    return sum(math.sin(math.pi * (t - a) / .3) for a in when if a < t < a + .3)


def his_life(t):
    call = on(t, (1.3, 1.5, 1.9, 2.1)) * math.sin(2 * math.pi * 6 * t)
    glad = on(t, (6.2, 6.5, 7.0, 7.5))
    flap = max(glad, on(t, (10.9, 11.1, 11.7, 11.9), (12.3, 12.5, 13.0, 13.2), (16.2, 16.3, 16.6, 16.8))) * math.sin(2 * math.pi * 2.1 * t)
    wag = math.sin(2 * math.pi * .9 * t) * on(t, (6.0, 6.6, 12.9, 13.6))
    nod, slow = touch(t)
    return add(breath(t), {'ears': (13 * flap + 16 * flick(t, 8.75), 0, 0, 3 * flap + 16 * flick(t, 8.3, 9.0), 0, 0), 'jaw': 2.5 * call + 3 * nod, 'side': 1.5 * slow, 'tail': (0, 14 * wag, 0),
                           'head': (.8 * call + 2.5 * glad * math.sin(2 * math.pi * 1.6 * t) + 1.8 * nod, 0, 2.5 * slow)}, together(t, 1))


def her_life(t):
    glad = on(t, (5.95, 6.15, 7.1, 7.5))
    flap = max(glad, on(t, (11.0, 11.2, 11.8, 12.0), (12.4, 12.6, 13.0, 13.2), (16.4, 16.5, 16.8, 17.0))) * math.sin(2 * math.pi * 2.3 * t)
    wag = math.sin(2 * math.pi * 1.1 * t + 1) * on(t, (6.0, 6.3, 12.9, 13.6))
    nod, slow = touch(t, .3)
    return add(breath(t, late=.9), {'ears': (13 * flap + 18 * flick(t, 8.45, 9.05), 0, 0, 3 * flap + 18 * flick(t, 8.8), 0, 0), 'jaw': 9 * nod, 'side': 1.5 * slow, 'tail': (0, 14 * wag, 0),
                                     'head': (2.5 * glad * math.sin(2 * math.pi * 1.8 * t) + 2.8 * nod, 0, 3.5 * slow)}, together(t, -1))


def cast(his=BULL, hers=COW):
    ease, big = Act(), his == 'tusker'
    w, d = (5, 18) if big else (0, 0)                          # his great tusks: they stop further apart, pass a little wider, his head lower beside her
    his_z, her_z = (68, 156) if big else (72, 150)             # side by side, each head at the other's shoulder
    by_her = ((30, 14, 0), (-10, 4, 0))                        # their ears side by side: the outer one lively, the one between them laid flat
    held = dict(pitch=0, roll=0, chest=(-3, 0, 0), hips=(0, 0, 0), tail=(60, 0, 10), swing=(0, 0))
    stands = dict(forward=0, pitch=0, feet=None)
    beside = dict(neck=(-26, -8, 0), head=(26, -14, -3)) if big else {}
    feel = lambda x, y, z, curl=-118: [x, y - 4, z + 4, curl, 0, 0, -.6, -1, 1.25 if big else 1.1, .4]      # noqa: E731  his trunk's tip about her mouth
    stroke = lambda x, y, z, curl: [x, y, z, curl, 0, 0, .1, -1, 1.05, .4]                                  # noqa: E731  and hers on his cheek
    bowed = dict(neck=(-22, -8, 0), head=(22, -14, -6)) if big else {}                                      # (great tusks low behind her back)
    along = lambda x, y, z: [x, y, z, -45, -.1, 0, 0, -1, 1.1, .5]                                          # noqa: E731  his laid down along her back
    over_him = lambda x, y, z: [x, y, z, -45, -.1, .8, 1.6, -1, 1.2, .8]                                    # noqa: E731  hers climbs his side first
    cheek = ('head', (-5, 78, -46)) if big else ('head', (-16, 51, -45))                                    # (above the great tusks: his brow)
    over, down = [-8, 92, -84, -80, -.1, .3, -.4, -1, 1.1, .5], [2, 34, -78, -30, 0, -.1, -.5, -1, 1.0, .5]
    him = Play(his, [
        (0.0, (0, 95), 0, ease),
        (0.6, (0, 95), 0, Act(forward=3, neck=(-6, 0, 0), head=(-5, 0, 0), ears=(20, 6, 0), gaze=(1, .3), tail=(12, 0, 0))),
        (1.0, (0, 95), 0, Act(forward=-4, chest=(3, 0, 0), neck=(4, 0, 0), head=(6, 0, 0), ears=(8, 0, 0), gaze=(1, .3), tail=(5, 0, 0))),
        (1.4, (0, 95), 0, like(0, 0)),
        (1.95, (0, 95), 0, like(0, 0, forward=6, head=(-14, 0, 0))),
        (2.5, (0, 84), 0, like(1, 0, feet=None, forward=1, tail=(45, 0, 10), jaw=8)),
        (3.3, (0, 44), 0, like(1, 0, feet=None, forward=0)),
        (4.1, (0, 2), 0, like(1, 0, feet=None, forward=0, roll=0)),
        (4.7, (0, -10), 0, like(2, 0, forward=-4, pitch=0, ears=(12, 4, 0), feet=None)),                                            # he stops ...
        (5.0, (0, -10), 0, like(1, 0, **held, feet=None, forward=0, jaw=4, ears=(48, 18, 0))),       # ... his ears snap out ...
        (5.75, (0, -10), 0, like(1, 0, **held, feet=None, forward=0, jaw=4, ears=(48, 18, 0))),
        (6.4, (0, -10), 0, Act(forward=-2, chest=(-5, 0, 0), neck=(-20, 0, 0), head=(-15, 0, 0), jaw=24, ears=(30, 24, 0), gaze=(1, .5), tail=(80, 0, 20),
                               trunk=[0, 72, -98, -120, 0, 0, -.2, -1, 1.1, .4])),
        (7.05, (0, -19), 0, Act(forward=3, neck=(-14, 0, 0), head=(-9, 0, 0), jaw=12, ears=(26, 14, 0), gaze=(1, .2), tail=(70, 0, 15),
                                trunk=[0, 40, -98, -90, 0, 0, -.5, -1, 1.1, .4])),
        (7.7, (0, -43 + d), 0, like(3, 0, forward=0, pitch=0, chest=(0, 0, 0), shut=.2, trunk=feel(0, 0, 0))),
        (8.15, (0, -43 + d), 0, like(3, 0, forward=7, trunk=feel(0, 0, 0))),                                                       # his weight goes into it ...
        (8.6, (0, -43 + d), 0, like(3, 0, forward=-1, side=-2, roll=-2, chest=(1, 0, 0), trunk=feel(0, 0, 1))),                     # ... and she gives it back
        (9.3, (0, -43 + d), 0, like(3, 0, forward=4, roll=1, trunk=[0, 27, -82, -50, 0, 0, -.6, -1, 1.05, .5], on=None)),
        (9.9, (3 + w, -47 + d), -12, Act(neck=(-14, 6, 0), head=(-8, 4, 0), ears=by_her, shut=.2, tail=(60, 0, 15), jaw=6)),
        (10.45, (9 + w, -his_z + 12), -7, like(4, 0, chest=(0, 0, 0), side=0, ears=by_her, trunk=[0, 72, -92, -100, 0, 0, -.4, -1, 1.05, .5], **beside)),
        (11.1, (8, -his_z), 0, like(4, 0, **beside)),
        (11.75, (8, -his_z), 0, like(4, 0, feet={'fl': (1.6, 0, 0), 'br': (1.6, 0, 0)}, trunk=[8, 82, -86, -110, 0, 0, -.2, -1, 1.05, .5], **beside)),    # small steps under the sway
        (12.5, (8, -his_z), 0, like(4, 0, feet=None, trunk=[-4, 92, -76, -140, 0, 0, -.1, -1, 1.05, .5], **beside)),
        (13.2, (8, -his_z), 0, like(4, 0, **beside)),
        (14.0, (8, -his_z), 0, like(5, 0, **bowed)),
        (14.6, (8, -his_z), 0, like(5, 0, side=-9, chest=(3, 0, -4), trunk=along(0, 4, -26), on='back', **bowed)),     # his weight comes over her; the trunks stroke slowly on and back
        (15.4, (8, -his_z), 0, like(5, 0, trunk=along(2, 4, -14), on='back', **bowed)),
        (16.3, (8, -his_z), 0, Act(side=-4, chest=(0, 0, -2), **(bowed or dict(neck=(-14, -6, 0), head=(8, -10, -4))), ears=(8, 4, 0), shut=.45, gaze=(.5, 0), trunk=[2, 66, -84, -60, -.1, 0, -.3, -1, 1.0, .5])),
        (17.1, (8, -his_z), 0, ease),
        (17.5, (8, -his_z), 0, ease)], more=his_life, walk=[(1.95, 4.7, 3), (6.4, 7.7, 2), (9.3, 11.1, 2)],
        trunks=[(7.95, feel(1.5, -2, 1, -112), 'mouth'), (8.38, feel(-3, 1, -1, -128), 'mouth'), (8.8, feel(3, -3, 2, -105), 'mouth'),
                (9.02, feel(-2, 1, 0, -125), 'mouth'), (13.6, over, None), (15.9, along(2, 9, -14), 'back'), (16.7, down, None)])
    her = Play(hers, [
        (0.0, (0, -225), 14, ease),
        (1.6, (0, -225), 14, Act(forward=1, neck=(6, 0, 0), head=(4, 0, 0), shut=.35)),
        (1.85, (0, -225), 14, Act(forward=1, neck=(6, 0, 0), head=(4, 0, 0), ears=((0, 0, 0), (45, 16, 0)))),
        (2.3, (0, -225), 14, like(0, 1)),
        (2.7, (0, -225), 14, like(0, 1, head=(0, 21, 8), ears=(45, 16, 0))),
        (3.2, (0, -225), 46, Act(forward=-2, neck=(-8, 16, 0), head=(-3, 18, 6), ears=(40, 14, 0), gaze=(1, .3), tail=(15, 0, 5))),
        (4.5, (0, -224), 150, Act(forward=-3, neck=(-14, 12, 0), head=(-4, 12, 3), ears=(30, 10, 0), gaze=(1, .3), tail=(20, 0, 10))),
        (5.0, (0, -222), 178, like(1, 1, **stands, ears=(50, 18, 6))),                                                             # she too, on four straight legs
        (5.7, (0, -222), 178, like(1, 1, **stands, ears=(50, 18, 6), neck=(-22, 4, 0))),
        (5.95, (0, -222), 178, like(1, 1, **{**stands, 'chest': (1, 0, 0)}, neck=(-2, 0, 0), head=(7, 0, 0), ears=(20, 0, 0))),
        (6.25, (0, -222), 180, like(2, 1, feet=None)),
        (6.6, (0, -221), 180, like(2, 1, forward=1, feet=None)),
        (7.05, (1, -210), 180, like(2, 1, forward=1, feet=None)),
        (7.7, (5, -184 - d), 180, like(3, 1, forward=1, pitch=0)),
        (8.15, (5, -184 - d), 180, like(3, 1, forward=-5, pitch=0, trunk=stroke(0, 2, 4, -70), on=cheek)),
        (8.6, (5, -184 - d), 180, like(3, 1, forward=2, pitch=0, side=2, roll=1, head=(-12, 0, -3), trunk=stroke(2, 7, 0, -85), on=cheek)),
        (9.3, (5, -184 - d), 180, like(3, 1, forward=-3, pitch=0, trunk=stroke(0, 6, 10, -90), on=cheek)),
        (9.9, (-12 - w, -181 - d), 166, Act(neck=(-14, 6, 0), head=(-10, 4, 0), ears=by_her, jaw=14, shut=.2, tail=(75, 0, 15), trunk=[-2, 74, -84, -90, 0, 0, -.2, -1, 1.0, .5])),
        (10.45, (-36 - w, -her_z - 8), 172, Act(neck=(-12, 0, 0), head=(-9, 0, 0), ears=by_her, jaw=16, shut=.2, tail=(78, 0, 15), trunk=[8, 66, -88, -100, .2, .2, -.4, -1, 1.05, .5])),
        (11.1, (-45 - w, -her_z), 180, like(4, 1)),
        (11.75, (-45 - w, -her_z), 180, like(4, 1, feet={'fr': (1.6, 0, 0), 'bl': (1.6, 0, 0)}, trunk=[-6, 48, -86, -70, -.1, -.1, -.5, -1, 1.05, .5])),
        (12.5, (-45 - w, -her_z), 180, like(4, 1, trunk=[-6, 36, -80, -40, -.1, -.1, -.5, -1, 1.05, .5])),
        (13.2, (-45 - w, -her_z), 180, like(4, 1)),
        (14.0, (-45 - w, -her_z), 180, like(5, 1)),
        (14.6, (-45 - w, -her_z), 180, like(5, 1, side=-3, chest=(2, 0, -1), trunk=over_him(6, 12, -14), on='back')),              # ... she gives a little ...
        (15.4, (-45 - w, -her_z), 180, like(5, 1, side=-8, trunk=over_him(3, 12, -28), on='back')),                                 # ... and leans back into him
        (16.3, (-45 - w, -her_z), 180, Act(side=-4, chest=(0, 0, -2), neck=(-5, 0, 0), head=(-3, 0, -4), ears=(8, 4, 0), shut=.45, gaze=(.5, 0),
                                          trunk=[2, 66, -84, -60, -.1, 0, -.3, -1, 1.0, .5])),
        (17.1, (-45 - w, -her_z), 180, ease),
        (17.5, (-45 - w, -her_z), 180, ease)], more=her_life, walk=[(2.7, 5.0, 3), (6.6, 7.7, 2), (9.3, 11.1, 3)],
        trunks=[(8.9, stroke(0, -3, 3, -65), cheek), (9.6, [4, 80, -82, -110, .1, 0, 0, -1, 1.0, .5], None), (13.6, over, None), (15.9, over_him(6, 14, -14), 'back'), (16.7, down, None)])
    return [him, her]


def cast_tusker():
    return cast('tusker')


SIDE, FRONT = (1, .2, -.2), (.62, .24, -.78)                   # the sunny side, he on the left


def round_to(t0, t1, a, b, at, see):
    """The camera goes slowly round from a to b: many short shots."""
    n = round((t1 - t0) * 15)
    mix = lambda p, q, f: p + (q - p) * smooth(f)                                                           # noqa: E731
    return [(t0 + (t1 - t0) * i / n, t0 + (t1 - t0) * (i + 1) / n, tuple(mix(p, q, (i + .5) / n) for p, q in zip(a, b)), at, (mix(*see, i / n), mix(*see, (i + 1) / n)))
            for i in range(n)]


def cuts(high):
    """The two films' shots; from 11 s straight across them, so that two bodies and both faces stand beside each other (high: how far from above)."""
    across, last = (1, high, 0), (1, high + .1, .3)            # (and on a little at the end: both look out of it with open eyes)
    story = [(0, 5.0, FRONT, (0, 40, -112), (112, 108)), (5.0, 8.1, SIDE, 'both', (98, 64)), (8.1, 9.3, SIDE, 'both', 64),
             *round_to(9.3, 11.4, SIDE, across, 'both', (64, 70)), (11.4, 14, across, 'both', (70, 62)), *round_to(14, 17.5, across, last, 'both', (62, 64))]
    close = [(0, 2.05, SIDE, 'head1', 48), (2.05, 3.8, FRONT, 'head2', (66, 56)), (3.8, 5.0, SIDE, 'head1', 52), (5.0, 8.1, SIDE, 'heads', (74, 40)), (8.1, 9.3, SIDE, 'heads', 40),
             *round_to(9.3, 11.4, SIDE, across, 'heads', (40, 56)), (11.4, 14, across, 'heads', (56, 49)), *round_to(14, 17.5, across, last, 'heads', (49, 53))]
    return story, close


(STORY, CLOSE), (STORY_TUSKER, CLOSE_TUSKER) = cuts(.27), cuts(.15)      # (lower for the tusker: her back hides his tusks)


if __name__ == '__main__':
    folder = sys.argv[1]
    part, name = (cast_tusker, 'hello_tusker') if 'tusker' in sys.argv else (cast, 'hello')
    story, close = (STORY_TUSKER, CLOSE_TUSKER) if part is cast_tusker else (STORY, CLOSE)
    if '--check' in sys.argv:
        check(part, quick=False)
        sys.exit()
    if '--film' in sys.argv:                                   # the scene as a film, and close on heads and touch (tusker: him in the bull's place)
        film(part, f'{folder}/{name}.mp4', story)
        film(part, f'{folder}/{name}_close.mp4', close)
        sys.exit()
    if '--show' in sys.argv:                                   # the sheet for the user: each moment from its best side
        from PIL import Image
        sheet(BEATS, f'{folder}/a.png', cams=((1, .16, -.12),), cols=2, w=960, h=560)
        sheet(BEATS, f'{folder}/b.png', cams=((-.75, .28, -.65),), cols=2, w=960, h=560)
        page = Image.open(f'{folder}/a.png')
        page.paste(Image.open(f'{folder}/b.png').crop((960, 1120, 1920, 1680)), (960, 1120))
        page.save(f'{folder}/hello_show.png')
        sys.exit()
    report(BEATS)
    sheet(BEATS, f'{folder}/hello_poses.png', cols=3, w=720, h=420)
    sheet(BEATS, f'{folder}/hello_black.png', cams=((1, .1, -.05),), black=True, cols=3, w=720, h=360)
