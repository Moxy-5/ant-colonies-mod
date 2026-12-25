"""How long a real animal's stride takes and which foot lands when, and how ours looks beside it in the game.

    python tools/real_strides.py                                    every animal measured
    python tools/real_strides.py buffalo                            one animal: seconds, feet, sources
    python tools/real_strides.py buffalo --pace 1.0 [--size 0.9]    and our clip at that pace (blocks a second)
    python tools/real_strides.py --kg 200                           an animal nobody measured, from its weight
    python tools/real_strides.py --order [animal]                   which foot our walks set down after which
    python tools/real_strides.py --self-test

A video never says it is slowed down, so the seconds come from here and the poses from the video (tools/ref_sheet.py).
The game plays a gait clip faster or slower to keep its feet from sliding, so a clip's own length says nothing: --pace
gives the seconds a player sees.

Feet: share of the stride each foot lands at, counted from the left hind foot's landing. "down" is the share of the
stride a foot is on the ground. Everything here is typed in from the papers named in SOURCES (read 2026-12-24).
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PLANS = ROOT / 'savanna' / 'src' / 'main' / 'resources' / 'assets' / 'antcolonies' / 'body_plans'
CLIPS = ROOT / 'savanna' / 'src' / 'main' / 'resources' / 'assets' / 'antcolonies' / 'animations' / 'entity'

SOURCES = {
    'Lees': 'Lees et al. 2016, Scientific Reports 6:28825, table S1 (CC BY 4.0): walks timed from videos, a row a video',
    'Usherwood': 'Usherwood & Self Davies 2017, eLife 6:e29495, table 1: when the fore foot lands in a walk',
    'Spoor': 'Spoor & Belterman 1986, Bijdragen tot de Dierkunde 56: hyenas filmed at 64 pictures a second',
    'Biancardi': 'Biancardi & Minetti 2012, J Exp Biol 215:4144, and the thesis behind it: gallops (few strides each)',
    'Hudson': 'Hudson, Corr & Wilson 2012, J Exp Biol 215:2425: cheetahs at 9 to 18 m/s',
    'Basu': 'Basu et al. 2019, PeerJ 7:e6312 (CC BY 4.0): wild giraffes running, 3.4 to 6.9 m/s',
    'Hutchinson': 'Hutchinson et al. 2006, J Exp Biol 209:3812: elephants from slow walk to fastest',
    'Hutchinson 2024': 'Hutchinson & Pringle 2024, PeerJ 12:e17675 (CC BY 4.0): hippos on land, 32 animals',
    'Heglund': 'Heglund & Taylor 1988, J Exp Biol 138:301: trot and gallop from weight (no cat, hyena or pig in it)',
}

# (strides a second, share of the stride a foot is down) of each filmed walk, from Lees
WALKS: dict[str, list[tuple[float, float]]] = {
    'lion': [(.70, .68), (.82, .65), (.75, .68), (.71, .71), (.91, .71)],
    'leopard': [(1.01, .67), (1.07, .64), (.90, .68)],
    'cheetah': [(.81, .64), (.90, .68), (.97, .63)],
    'serval': [(.88, .69)],
    'caracal': [(1.10, .66), (1.11, .60)],
    'spotted hyena': [(1.14, .64), (1.15, .60), (1.03, .61)],
    'striped hyena': [(1.35, .62), (.97, .67)],
    'brown hyena': [(1.07, .66)],
    'african wild dog': [(1.01, .68), (.88, .64), (.88, .64)],
    'golden jackal': [(.95, .66), (1.33, .61)],
    'bat-eared fox': [(1.16, .61)],
    'african civet': [(1.59, .65)],
    'meerkat': [(1.49, .63)],
    'african elephant': [(.25, .79), (.39, .71)],
    'white rhinoceros': [(.64, .69), (.54, .72), (.67, .71)],
    'black rhinoceros': [(.58, .71), (.54, .70), (.58, .67)],
    'hippo': [(.50, .74), (.65, .73), (.60, .73)],
    'giraffe': [(.41, .65), (.51, .60), (.41, .70), (.49, .67)],
    'plains zebra': [(.86, .66), (.79, .65), (.73, .66), (.78, .67)],
    'buffalo': [(.64, .68), (.79, .66), (.69, .66), (.77, .64)],
    'blue wildebeest': [(.71, .69)],
    'greater kudu': [(.62, .68), (.63, .63), (.56, .69), (.69, .63)],
    'eland': [(.59, .65), (.58, .67), (.60, .67), (.53, .71)],
    'roan antelope': [(.67, .61)],
    'red hartebeest': [(.71, .68), (.77, .64)],
    'topi': [(.83, .63)],
    'impala': [(.86, .62)],
    "grant's gazelle": [(.99, .63)],
    "thomson's gazelle": [(1.04, .66)],
    'gerenuk': [(.79, .66)],
    'warthog': [(1.43, .64), (.96, .71)],
    'olive baboon': [(1.01, .58)],
    'vervet monkey': [(1.21, .62)],
    'ostrich': [(.43, .81)],
    'helmeted guineafowl': [(.94, .68), (1.17, .69)],
}

# a walk: how long after the hind foot the fore foot of the same side lands (share of the stride), and from whom
FORE_AFTER_HIND = {
    'lion': (.15, 'Usherwood'), 'cheetah': (.18, 'Usherwood'), 'impala': (.19, 'Usherwood'),
    'spotted hyena': (.15, 'Spoor, 15 walks: 0.13 to 0.18'), 'plains zebra': (.24, 'Usherwood'),
    'giraffe': (.14, 'Usherwood'), 'african elephant': (.17, 'Usherwood'), 'blue wildebeest': (.18, 'Usherwood'),
    'buffalo': (.23, 'two bulls read off film: 1.6 s a stride, a fore foot down 75% of it; footage syncerus_caffer'),
    'warthog': (.26, 'a pig\'s: no warthog was measured'),
    'hippo': (.46, 'Hutchinson 2024, 169 strides: it trots at every pace, the slowest too'),
}

# a gallop: which kind, then when the second hind, first fore and second fore foot land, and the share a foot is down
ROTARY, TRANSVERSE = 'rotary', 'transverse'
MEAN_GALLOP = {ROTARY: (.13, .43, .60, .23), TRANSVERSE: (.16, .26, .48, .29)}
GALLOPS: dict[str, tuple[str, tuple[float, float, float, float] | None]] = {
    'lion': (ROTARY, (.09, .49, .67, .18)), 'cheetah': (ROTARY, (.15, .47, .60, .16)),
    'giraffe': (ROTARY, (.14, .32, .59, .34)), 'spotted hyena': (TRANSVERSE, (.22, .35, .59, .33)),
    'plains zebra': (TRANSVERSE, (.13, .22, .38, .21)),
    'leopard': (ROTARY, None), 'impala': (ROTARY, None), 'gemsbok': (TRANSVERSE, None), 'warthog': (TRANSVERSE, None),
}

NOTES = {
    'lion': ['no gallop was timed; from its weight an easy one takes about 0.5 s, and a chase must be quicker'],
    'cheetah': ['gallop: 0.42 s at 9 m/s, 0.31 s at 17 m/s, quickest 0.26 s (Hudson)'],
    'spotted hyena': ['easy gallop: 0.53 to 0.42 s at 9 to 15 km/h, back and neck nearly in one line, off the ground '
                      'only 5 to 6% of the stride (Spoor)', 'a trot was never seen: it goes from walk to gallop (Spoor)'],
    'giraffe': ['run: 0.95 s at 3.4 m/s, 0.88 s at 5, 0.82 s at 6.9; it never trots (Basu)'],
    'african elephant': ['the same foot order at every speed, never wholly off the ground (Hutchinson)',
                         'grown, hips 2.5 m up: about 2.9 s at 1 m/s, 2.2 s at 1.5, 1.9 s at 2, 1.0 s at 5 (Hutchinson); '
                         'calves step quicker'],
}

SMALL = """Low and small animals (poorer sources, some far relatives):
  savannah monitor   slow walk 1.5 to 1.85 s a stride (Cieri 2020); hind foot down 69%, the fore 40% after the hind;
                     running: down 41%, diagonal feet together (McElroy 2008). The Nile monitor: nobody measured it.
  tortoise           the fore foot 0.39 after the hind, close before the other hind; a foot down 80%; a giant one 3.1 to
                     5.0 s a stride (Zani 2005, J Exp Biol 208:1489); Hermann's in the same order (Schmidt 2016)
  wood ant           0.086 s a stride at about 11 cm/s; three feet at a time: left front, right middle, left hind, then the
                     others half a stride later; the middle foot lands a little before its two (Reinhardt & Blickhan 2014)
  big-headed workers step slower and longer than small ones: 0.056 s against 0.040 s at full run (Tross 2022, Camponotus)
  field cricket      0.33 to 0.20 s a stride; left and right leg of a pair always half a stride apart (Owaki)
  scorpion           about 0.22 s; two groups of four half a stride apart, L1 R2 L3 R4 and R1 L2 R3 L4, in each group the
                     rear leg first, 10% of the stride between them, loosely kept (Bowerman 1975; Porto 2021)
  driver ants, termites, beetles, honey badger, hedgehog: nothing found. A screen shows 60 pictures a second, so an ant's
  legs must be drawn slower than life anyway."""

# our names (the body plans') for the animals above
OURS = {'lioness': 'lion', 'spotted_hyena': 'spotted hyena', 'african_elephant': 'african elephant',
        'elephant': 'african elephant', 'hyena': 'spotted hyena', 'zebra': 'plains zebra', 'cape buffalo': 'buffalo',
        'african buffalo': 'buffalo', 'wildebeest': 'blue wildebeest', 'kudu': 'greater kudu'}


def walk_seconds(name: str) -> tuple[float, float]:
    """The quickest and the slowest walking stride filmed, in seconds."""
    hz = [f for f, _ in WALKS[name]]
    return 1 / max(hz), 1 / min(hz)


def by_weight(kg: float) -> dict[str, float]:
    """Seconds a stride for a mammal of this weight: a walk (Lees), a trot and an easy gallop (Heglund)."""
    return {'walk': 1 / (1.62 * kg ** -0.15), 'trot': 1 / (3.35 * kg ** -0.130), 'easy gallop': 1 / (4.44 * kg ** -0.156)}


def seen(model: str, pace: float, size: float = 1.0) -> tuple[str, float, float, float]:
    """(gait, clip seconds, play speed, seconds a player sees) of our animal at this pace, by the game's own rule
    (framework entity/body/Gaits): the fastest gait whose start it is past, played so its feet keep up with the ground."""
    plan = json.loads((PLANS / f'{model}.json').read_text(encoding='utf-8'))
    walks, gaits = plan['checks']['walks'], plan['gaits']
    speed = pace * 16 / max(0.3, size)
    gait = gaits['order'][0]
    for name in gaits['order'][1:]:
        if speed > gaits[name]['from']:
            gait = name
    g, clip = gaits[gait], gait
    young = g.get('young')
    if young and size < young['below']:
        clip, g = young['clip'], {**g, **young}
    rate = min(max(speed / walks[clip], g['min']), g['max'])
    clips = json.loads((CLIPS / f'{model}.animation.json').read_text(encoding='utf-8'))['animations']
    length = clips[clip]['animation_length']
    return clip, length, rate, length / rate


def landings(model: str, clip: str = 'walk', steps: int = 120) -> dict[str, float]:
    """When each foot of a walk's loop comes down (share of the stride, the left hind foot 0): the moment it is furthest
    forward, since a planted foot only goes back. Read off the finished clip as the game poses it, never its recipe:
    every maker's `phases` put a foot down at 1 minus its number, and so nearly every walk was made backwards
    (2026-12-24: left hind, then right fore, which is how a monkey walks and no other animal here)."""
    sys.path.insert(0, str(Path(__file__).resolve().parent))
    import clip_check
    animal = clip_check.Animal(model)
    played = clip_check.Played(animal, clip)
    down = {}
    for key, bone in animal.feet.items():
        middle = animal.model.by[bone]['pivot']
        z = [played.world(bone, middle, played.length * k / steps)[2] for k in range(steps)]
        down[key] = min(range(steps), key=z.__getitem__) / steps
    names = {'l1': 'left fore', 'r1': 'right fore', 'l2': 'left hind', 'r2': 'right hind'}
    down = {names[k]: v for k, v in down.items()} if set(down) == set(names) else {}
    return {k: round((v - down['left hind']) % 1.0, 2) for k, v in down.items()} if down else {}


def tell_order(models: list[str]) -> None:
    """Ours beside the real order: the fore foot 0.1 to 0.3 of a stride after the hind foot of its own side (a tortoise's 0.39,
    a hippo's 0.46: it trots)."""
    for model in models:
        plan = json.loads((PLANS / f'{model}.json').read_text(encoding='utf-8'))
        for clip in plan.get('checks', {}).get('walks', {}):
            if clip.endswith('walk'):
                down = landings(model, clip)
                if down:
                    after = down['left fore']
                    print(f'{model:18} {clip:16} ' + ', '.join(f'{k} {v:.2f}' for k, v in sorted(down.items(), key=lambda i: i[1]))
                          + ('' if .08 <= after <= .48 else '   <- not how a four-legged animal walks'))


def tell(asked: str, pace: float | None, size: float) -> None:
    name = OURS.get(asked.lower(), asked.lower().replace('_', ' '))
    if name not in WALKS and name not in GALLOPS:
        print(f'"{asked}" was never measured in what we have. A relative, or --kg <weight>, gives a guess.')
    if name in WALKS:
        low, high = walk_seconds(name)
        downs = [d for _, d in WALKS[name]]
        n = len(downs)
        print(f'{name}, walk: {low:.2f} to {high:.2f} s a stride, a foot down {min(downs):.0%} to {max(downs):.0%} of it '
              f'({n} filmed walk{"s" if n > 1 else ""}; Lees)')
        fore, who = FORE_AFTER_HIND.get(name, (None, ''))
        if fore:
            print(f'  feet: left hind 0, left fore {fore:.2f}, right hind 0.50, right fore {0.5 + fore:.2f} ({who})')
        else:
            print('  feet: left hind, left fore, right hind, right fore; most land the fore 0.15 to 0.25 after the hind')
    if name in GALLOPS:
        kind, feet = GALLOPS[name]
        a, b, c, down = feet or MEAN_GALLOP[kind]
        side = 'on the side of the second hind foot' if kind == ROTARY else 'on the side of the first hind foot'
        print(f'  gallop: {kind}. First hind 0, second hind {a:.2f}, first fore {b:.2f} ({side}), second fore {c:.2f}; '
              f'a foot down {down:.0%} (Biancardi{"" if feet else ", the mean of that kind, not this animal"})')
    for note in NOTES.get(name, []):
        print('  ' + note)
    if pace is None:
        return
    clip, length, rate, seconds = seen(asked.lower().replace(' ', '_'), pace, size)
    print(f'ours at {pace:g} blocks a second, size {size:g}: "{clip}" ({length:g} s) plays at {rate:.2f}, so a stride '
          f'takes {seconds:.2f} s on screen')
    if name in WALKS and 'walk' in clip and not clip.startswith('calf'):
        low, high = walk_seconds(name)
        verdict = ('inside what was filmed' if low <= seconds <= high else
                   f'{low / seconds:.1f} times as quick as the quickest filmed' if seconds < low else
                   f'{seconds / high:.1f} times as slow as the slowest filmed')
        print(f'  {verdict}')


def _self_test() -> int:
    low, high = walk_seconds('buffalo')
    assert (round(low, 2), round(high, 2)) == (1.27, 1.56), (low, high)
    assert round(by_weight(200)['walk'], 2) == 1.37 and round(by_weight(60)['easy gallop'], 2) == 0.43
    for name in list(FORE_AFTER_HIND):
        assert name in WALKS, name
    for name, rows in WALKS.items():
        assert all(.2 < f < 2 and .5 < d < .9 for f, d in rows), name
    for name, (kind, feet) in GALLOPS.items():
        a, b, c, down = feet or MEAN_GALLOP[kind]
        assert 0 < a < b < c < 1 and 0 < down < .5, name
    # the game's rule: a buffalo plodding plays its walk, one running its charge, a calf its own walk
    assert seen('buffalo', 0.6)[0] == 'walk' and seen('buffalo', 4.9)[0] == 'charge', 'gait by speed'
    assert seen('buffalo', 0.4, 0.4)[0] == 'calf_walk', 'a calf has its own walk'
    clip, length, rate, seconds = seen('buffalo', 1.0)
    assert abs(length / rate - seconds) < 1e-9 and seconds > 0
    print('real_strides self-test: PASSED')
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument('animal', nargs='?')
    ap.add_argument('--pace', type=float, help='blocks a second our animal goes')
    ap.add_argument('--size', type=float, default=1.0, help='the size it is drawn at')
    ap.add_argument('--kg', type=float, help='a guess from the weight')
    ap.add_argument('--order', action='store_true', help='which foot our walks set down after which')
    ap.add_argument('--self-test', action='store_true')
    a = ap.parse_args()
    if a.self_test:
        return _self_test()
    if a.order:
        tell_order([a.animal] if a.animal else sorted(f.stem for f in PLANS.glob('*.json')))
    elif a.kg:
        print(f'{a.kg:g} kg, a guess from weight (Lees, Heglund): '
              + ', '.join(f'{gait} {s:.2f} s' for gait, s in by_weight(a.kg).items()) + ' a stride. A chase is quicker.')
    elif a.animal:
        tell(a.animal, a.pace, a.size)
    else:
        for name in WALKS:
            low, high = walk_seconds(name)
            print(f'{name:20} walk {low:.2f} to {high:.2f} s' + (f'   {GALLOPS[name][0]} gallop' if name in GALLOPS else ''))
        print('\n' + SMALL + '\n\nSources:')
        for name, what in SOURCES.items():
            print(f'  {name:10} {what}')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
