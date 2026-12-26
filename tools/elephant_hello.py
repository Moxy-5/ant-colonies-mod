"""Hello, "It's you!" (2026-12-23): the key poses of two grown elephants that meet again, body first (tools/elephant_act.py).

    python tools/elephant_hello.py <folder>                    # the sheet of key poses, the black shapes, and a report of cuts and feet

She waits with her back to him; he calls; she cannot believe it; he hurries in and brakes; it bursts out of her; his trunk goes to her
mouth; they press in shoulder to shoulder, swaying; one long breath out, each trunk over the other's back. (Real ones: ElephantVoices; Poole and Granli 2011; Moss;
Eleuteri 2024. They meet face to face, then turn side by side, rub and rest on each other. Pushing foreheads is sparring.)
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from elephant_act import Act, report, sheet  # noqa: E402

BULL, COW = '', 'cow'
BEATS = [
    ('"Hey!"  A voice behind her', [
        (BULL, (0, 0), 0, Act(forward=8, pitch=-3, neck=(-14, 0, 0), head=(-12, 0, 0), jaw=24, ears=(30, 14, 0), gaze=(1, 0), tail=(40, 0, 10),
                              feet={'fl': (14, 0, 0), 'br': (-8, 0, 0)}, trunk=[0, 62, -100, -100, 0, 0, -.2, -1, 1.1, .4])),
        (COW, (0, -225), 14, Act(forward=2, side=3, roll=3, neck=(5, 14, 0), head=(3, 18, 8), ears=((6, 0, 0), (45, 16, 0)), gaze=(-1, 0), tail=(6, 0, 0),
                                 feet={'bl': (-10, 0, 0), 'fr': (8, 0, 0)}))]),
    ('"Is it really you?"', [
        (BULL, (0, 0), 0, Act(forward=13, down=3, pitch=2, roll=4, chest=(0, 6, 4), hips=(0, -6, -4), neck=(-18, 0, 0), head=(-9, 0, 0), jaw=16,
                              ears=(25, 14, 0), gaze=(1, 0), tail=(78, 0, 20), swing=(-9, 0),
                              feet={'fl': (26, 0, 8), 'fr': (-6, 0, 0), 'bl': (-10, 0, 5), 'br': (16, 0, 0)})),
        (COW, (0, -240), 165, Act(forward=-10, pitch=-5, chest=(-4, 0, 0), neck=(-20, 6, 0), head=(-5, 6, 0), ears=(45, 14, 6), gaze=(1, .5), tail=(14, 0, 0),
                                  feet={'fl': (14, 0, 10), 'br': (-4, 0, 0)}))]),
    ('"It\'s YOU!"', [
        (BULL, (0, 0), 0, Act(forward=-17, down=7, pitch=-9, chest=(8, 0, 0), neck=(-4, 0, 0), head=(-4, 0, 0), jaw=16, ears=(38, 12, -10), gaze=(1, 0),
                              tail=(60, 0, 30), swing=(-15, 0), feet={'fl': (7, 0, 0), 'fr': (2, 0, 0), 'bl': (4, 0, 0), 'br': (-6, 0, 0)})),
        (COW, (0, -205), 180, Act(forward=13, pitch=-6, chest=(-5, 0, 0), neck=(-18, 0, 0), head=(-12, 0, 0), jaw=28, ears=(26, 22, 0), gaze=(1, 0),
                                  tail=(80, 0, 20), feet={'fl': (20, 0, 15), 'fr': (4, 0, 0), 'br': (10, 0, 0)}, trunk=[0, 88, -84, -160, 0, 0, -.1, -1, 1.05, .5]))]),
    ('His weight rolls into the touch', [
        (BULL, (0, 0), 0, Act(forward=13, pitch=6, roll=3, neck=(-9, 0, 0), head=(-6, 0, 0), ears=(20, 14, 0), shut=.55, tail=(55, 0, 15),
                              feet={'fl': (18, 0, 0), 'fr': (4, 0, 0), 'br': (-6, 0, 0)}, trunk=[0, -4, 4, -118, 0, 0, -.6, -1, 1.1, .4], on='mouth')),
        (COW, (-4, -146), 180, Act(forward=-7, side=4, pitch=-6, roll=-5, neck=(-14, 0, 0), head=(-10, 0, 6), jaw=24, ears=(34, 20, 0), shut=.5, tail=(75, 15, 15),
                                   feet={'fr': (10, 0, 9), 'bl': (-6, 0, 0)}, trunk=[18, 92, -70, -150, .3, .5, 0, -1, 1.05, .5]))]),
    ('Shoulder to shoulder, swaying', [
        (BULL, (0, 0), 6, Act(forward=4, side=-4, roll=-6, chest=(0, 5, 0), hips=(0, -7, 0), neck=(-15, -8, 0), head=(-12, -10, -6), jaw=22,
                              ears=((36, 20, 0), (-6, 14, 0)), shut=.35, tail=(78, 25, 15), swing=(-7, 4), feet={'fl': (12, 0, 10), 'br': (8, 0, 0)})),
        (COW, (-56, -70), 186, Act(forward=2, side=-3, roll=-6, chest=(0, 5, 0), hips=(0, -7, 0), neck=(-17, -6, 0), head=(-14, -8, -6), jaw=26,
                                   ears=((34, 22, 0), (-6, 14, 0)), shut=.35, tail=(80, -25, 15), feet={'bl': (12, 0, 8), 'br': (-6, 0, 0)},
                                   trunk=[14, 94, -74, -150, .3, .4, 0, -1, 1.05, .5]))]),
    ('One long breath out', [
        (BULL, (0, 0), 0, Act(down=1, side=-6, roll=-5, neck=(6, -10, 0), head=(4, -12, -8), ears=((-10, -8, 0), (-14, -6, 0)), shut=1, feet={'bl': (8, 0, 0)},
                              trunk=[4, 9, -6, -14, -.5, -.6, .1, -1, 1.1, .5], on='back')),
        (COW, (-55, -66), 180, Act(down=1, side=-6, roll=-5, neck=(8, -10, 0), head=(5, -12, -8), ears=((-10, -8, 0), (-14, -6, 0)), shut=1, feet={'bl': (8, 0, 0)},
                                   trunk=[4, 9, -6, -14, -.5, -.6, .1, -1, 1.1, .5], on='back'))]),
]

if __name__ == '__main__':
    folder = sys.argv[1]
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
