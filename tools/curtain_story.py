"""The living curtain's film from the real game (docs/plans/driver-ants-game/curtain-game.md): walk up by day, look close, dusk, night,
morning, the window broken and what comes after.

    python tools/curtain_story.py write [part...]     writes tools/film/curtain_story_<part>.film (day, night, fright, shiver, great), one game start each
    python tools/film_run.py ...  or  ./gradlew runFilm -PfilmSize=1600x900 -PfilmScene=tools/film/curtain_story_day.film
    python tools/curtain_story.py join OUT.mp4 FOLDER...   the pictures of those screenshot folders, in order, 20 a second
"""
import math
import subprocess
import sys
from pathlib import Path

FILMS = Path(__file__).resolve().parent / 'film'
START = ['cmd time set {time}', 'cmd weather clear', 'cmd gamerule doDaylightCycle false', 'view 6', 'lens 70', 'camera 0 -60 9.5 180 2', 'wait 10',
         'cmd execute positioned 0 -60 5 rotated 180 0 run antcolonies curtain room', 'wait 100']


def ease(t):
    return t * t * (3 - 2 * t)


class Reel:
    def __init__(self, time):
        self.lines = [s.format(time=time) for s in START]
        self.n = 0
        self.at = (0, -60, 9.5, 180, 2)

    def say(self, *lines):
        self.lines += lines
        return self

    def still(self, ticks):
        self.lines.append(f'burst p{self.n:03d} {ticks} 1')
        self.n += 1
        return self

    def go(self, to, ticks):
        a = self.at
        for i in range(1, ticks + 1):
            k = ease(i / ticks)
            p = [a[j] + (to[j] - a[j]) * k for j in range(5)]
            self.lines.append('camera ' + ' '.join(f'{v:.3f}' for v in p))
            self.lines.append(f'burst p{self.n:03d} 1 1')
            self.n += 1
        self.at = to
        return self

    def cut(self, to):
        self.lines.append('camera ' + ' '.join(str(v) for v in to))
        self.at = to
        return self

    def run(self, ticks):                              # the game runs on without pictures
        return self.say('cmd tick unfreeze', f'wait {ticks}', 'cmd tick freeze')

    def save(self, name):
        (FILMS / f'curtain_story_{name}.film').write_text('# written by tools/curtain_story.py\n' + '\n'.join(self.lines) + '\nquit\n', newline='\n')


def day():
    r = Reel('noon').say('cmd antcolonies curtain real 50', 'wait 20', 'cmd tick freeze')
    r.still(20).go((0, -60.35, 2.9, 180, 0), 90).go((0.25, -60.25, 0.9, 175, 2), 60).still(70)
    r.go((-1.3, -60.7, 0.2, 200, -8), 70).still(30)
    r.save('day')


def night():
    r = Reel('noon').say('cmd time set 14500', 'wait 30', 'cmd antcolonies curtain night', 'cmd tick freeze')
    r.still(25).go((0, -60.35, 1.6, 180, 0), 80).still(60).run(200)
    r.go((0.2, -60.3, 0.6, 177, 0), 50).still(60).say('cmd time set 0', 'cmd antcolonies curtain day').run(40).still(120)
    r.save('night')


def fright():
    r = Reel('noon').cut((0.2, -60.35, 1.5, 178, 6)).say('wait 5', 'cmd tick freeze')
    r.still(25).say('cmd setblock 0 -60 0 minecraft:air').still(170).run(90).still(90).run(60).still(60).run(260).still(40)
    r.save('fright')


def shiver():                                          # a player on their own feet (eye 1.62 over the floor) walks up to the window
    r = Reel('noon').cut((0, -60, 5.5, 180, 4)).say('wait 5', 'cmd gamemode creative', 'wait 5', 'cmd tick freeze')
    r.still(10).go((0, -60, 0.9, 180, 8), 45).still(100)
    r.save('shiver')


def great():                                           # two thousand: down onto the queen's back
    r = Reel('noon').say('cmd antcolonies curtain ants 2000').cut((0, -60.35, 2.9, 180, 0)).say('wait 620', 'cmd tick freeze')
    r.still(20).go((0.25, -60.25, 0.9, 175, 2), 60).still(60).go((-1.3, -60.9, 0.2, 202, -2), 70).still(60).go((0.2, -60.35, 1.2, 178, 6), 50)
    r.say('cmd setblock 0 -60 0 minecraft:air').still(130).run(90).still(40)
    r.save('great')


def join(out, folders):
    pics = [p for f in folders for p in sorted(Path(f).glob('p*.png'))]
    lst = Path(out).with_suffix('.txt')
    lst.parent.mkdir(parents=True, exist_ok=True)
    lst.write_text(''.join(f"file '{p.resolve().as_posix()}'\nduration 0.05\n" for p in pics))
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', str(lst), '-r', '20', '-c:v', 'libx264', '-pix_fmt', 'yuv420p',
                    '-crf', '20', '-movflags', '+faststart', str(out)], check=True)
    lst.unlink()
    print(out, len(pics), 'pictures', round(Path(out).stat().st_size / 1e6, 1), 'MB')


if __name__ == '__main__':
    if sys.argv[1] == 'write':
        for name in sys.argv[2:] or ['day', 'night', 'fright']:
            {'day': day, 'night': night, 'fright': fright, 'shiver': shiver, 'great': great}[name]()
    else:
        join(sys.argv[2], sys.argv[3:])
