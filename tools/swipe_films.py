"""Launches the swipe bench's films under the camera lock, waiting for it if somebody else films (at most ten minutes).

    python tools/swipe_films.py swipe_close[,swipe_flicker] [-PswipeFlicker ...]
"""
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import film_run  # noqa: E402

PROJECT = Path(__file__).resolve().parent.parent
films = [PROJECT / 'tools/film' / f'{n}.film' for n in sys.argv[1].split(',')]
for _ in range(120):
    if not film_run.holder():
        break
    time.sleep(5)
with open(PROJECT / 'run-film/swipe.log', 'w', encoding='utf-8') as log:
    code, _ = film_run.run(films, PROJECT, stdout=log, extra=['-PswipeBench', '-PfilmSize=1280x720', *sys.argv[2:]], what='swipe bench')
print('done', code)
