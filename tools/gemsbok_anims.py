"""The gemsbok's clip maker (2026-12-22, docs/plans/hunt-animations.md). It reads the game's own models (Neon's bull, cow
and calf, docs/handoff/gemsbok.md) and ADDS clips to the game's gemsbok.animation.json. The 15 clips that were there
first are Neon's (death_grown the game's own) and are never changed: their fingerprints stand below, and nothing is
written unless every one of them, and the three models, are still what they were.

    python tools/gemsbok_anims.py write [clip ...]   makes the clips (or those named) and puts them in the file
    python tools/gemsbok_anims.py check              the old clips and the models unchanged; the made clips as this makes them

After writing: python tools/spots.py write gemsbok gemsbok_baby (the build checks those tables).
Clip names are the game's: animation.gemsbok.<name>; a clip made on the calf's small model is calf_<name>.
How it poses: tools/gemsbok_rig.py.
"""
import hashlib
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import mod_paths  # noqa: E402
from gemsbok_rig import Rig, geo_file  # noqa: E402

PRE = 'animation.gemsbok.'
CLIPS = os.path.join(mod_paths.assets('savanna'), 'animations', 'entity', 'gemsbok.animation.json')
# what was there before this maker (2026-12-22): their contents' prints
OLD = {'clips': {'death': '9a3694801d44',
           'death_grown': '5c8bd4e26560',
           'drink': '004e97a05dac',
           'gallop': '1775a0c912dc',
           'graze': 'd2a7b2ff0371',
           'horn_charge': '05a6e05bf86a',
           'horn_gore': '4f3a4d4640fc',
           'horn_threat': 'd93fd397fc83',
           'idle': '5e165b06a463',
           'rest_end': 'd2c46bfbe834',
           'rest_loop': '8fedc874f186',
           'rest_start': '8016de629b66',
           'sleep_loop': 'd067fc4ebe45',
           'trot': '2aabd21d098e',
           'walk': '5f55dc6546ea'},
 'models': {'gemsbok': 'de3be913ba89', 'gemsbok_baby': '550a45b25ea9', 'gemsbok_female': 'ba0ce201d890'}}


def sign(data):
    return hashlib.sha1(json.dumps(data, sort_keys=True).encode()).hexdigest()[:12]


def read(path):
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def unchanged(clips):
    """What of the first 15 clips or the three models is not as it was (a list of words; empty: all the same)."""
    out = [f'clip {k}' for k, v in OLD['clips'].items() if sign(clips.get(PRE + k)) != v]
    return out + [f'model {k}' for k, v in OLD['models'].items() if sign(read(geo_file(k))) != v]


def made(names=()):
    """{name: clip} for every clip this makes (or those named)."""
    return {}


def main(argv):
    if not argv or argv[0] not in ('write', 'check'):
        print(__doc__)
        return 1
    data = read(CLIPS)
    clips = data['animations']
    wrong = unchanged(clips)
    if wrong:
        raise SystemExit('not as they were, nothing written: ' + ', '.join(wrong))
    new = made(argv[1:])
    if argv[0] == 'check':
        behind = [k for k, v in new.items() if clips.get(PRE + k) != json.loads(json.dumps(v))]
        print(f'{len(OLD["clips"])} old clips and {len(OLD["models"])} models as they were; {len(new)} made clips'
              + (f', behind this maker: {", ".join(behind)}' if behind else ' as this makes them'))
        return 1 if behind else 0
    for k, v in new.items():
        clips[PRE + k] = v
    if unchanged(clips):
        raise SystemExit('a made clip would replace an old one; nothing written')
    text = json.dumps(data, indent=1, ensure_ascii=False) + '\n'
    with open(CLIPS, 'w', encoding='utf-8', newline='\n') as f:
        f.write(text)
    print(f'wrote {len(new)} clips: ' + ', '.join(f'{k} {v["animation_length"]:g} s' for k, v in new.items()))
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
