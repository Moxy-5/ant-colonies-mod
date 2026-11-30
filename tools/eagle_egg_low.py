"""The martial eagle's egg drawn down into a lined nest's cup (2026-11-30, docs/plans/eagle-nest.md).

Neon's egg models (tools/eagle_nest_and_branches_export.js: eagle_egg_1, _2, _pipping, _hatched) sit on their block's
floor. The egg block lies in the cell over the nest; an old nest's cup (stage 3) is at that cell's floor, but a lined
nest's (stage 2) is 3.8 px under it. So each egg model gets a copy drawn 3.8 px lower (`<name>_low.json`, the egg block's
`low=true`), and the egg's blockstate picks by `low` (block/EagleEggBlock). Run after Neon re-exports the egg:

    python tools/eagle_egg_low.py          (or --check: fails if the low models or the blockstate are behind)
"""
import copy
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', 'savanna', 'src', 'main', 'resources', 'assets', 'antcolonies')
SINK = 3.8
EGGS = {'single': 'eagle_egg_1', 'pair': 'eagle_egg_2', 'pipping': 'eagle_egg_pipping', 'hatched': 'eagle_egg_hatched'}


def low(model):
    out = copy.deepcopy(model)
    for e in out.get('elements', []):
        e['from'][1] = round(e['from'][1] - SINK, 4)
        e['to'][1] = round(e['to'][1] - SINK, 4)
        if 'rotation' in e:
            e['rotation']['origin'][1] = round(e['rotation']['origin'][1] - SINK, 4)
    return out


def files():
    out = {}
    for name in EGGS.values():
        with open(os.path.join(ASSETS, 'models', 'block', name + '.json'), encoding='utf-8') as f:
            out[os.path.join('models', 'block', name + '_low.json')] = low(json.load(f))
    variants = {}
    for state, name in EGGS.items():
        variants[f'low=false,state={state}'] = {'model': f'antcolonies:block/{name}'}
        variants[f'low=true,state={state}'] = {'model': f'antcolonies:block/{name}_low'}
    out[os.path.join('blockstates', 'eagle_egg.json')] = {'variants': variants}
    return out


def text(data):
    return json.dumps(data, indent=2) + '\n'


def main():
    check = '--check' in sys.argv
    behind = []
    for rel, data in files().items():
        path = os.path.join(ASSETS, rel)
        want = text(data)
        have = open(path, encoding='utf-8').read().replace('\r\n', '\n') if os.path.exists(path) else None
        if have != want:
            if check:
                behind.append(rel)
            else:
                with open(path, 'w', encoding='utf-8', newline='\n') as f:
                    f.write(want)
                print('wrote', rel)
    if behind:
        print('behind (run python tools/eagle_egg_low.py):', ', '.join(behind))
        sys.exit(1)


if __name__ == '__main__':
    main()
