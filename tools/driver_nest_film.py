"""One film of the driver ants' nest in the game, from the pictures of the scenes driver_nest_wild, _start, _life and _night.

    python tools/driver_nest_film.py                          run-film/screenshots -> Blockbench/Driver-ant-films/films/nest_in_game.mp4
    python tools/driver_nest_film.py <screenshots> <out.mp4>  other places

Film the scenes first, one launch each (driver_nest_wild with -PfilmLand, see there), and move each one's pictures into one
folder before the next: a launch deletes the last one's. Then name that folder here. A scene that was not filmed is left out.
Needs ffmpeg and Pillow, as tools/coat_film.py, whose way of drawing words and piping pictures this is.
"""
import io
import re
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
FPS = 20        # the game's ticks: a "moving" burst plays at real speed

# In the order of the film: the scene, its pictures' names, seconds for each picture (0: a moving part), the words under it.
PARTS = [
    ('driver_nest_wild', r'march_near_\d+', 0, 'In the wild savanna: a queen and twenty workers on the way to a tree'),
    ('driver_nest_wild', r'wild_nest_\d+', 0, 'Their nest under it, from outside: a ring of soil round the trunk'),
    ('driver_nest_start', r'arrive_near_\d+', 0, 'The same behind glass: they have come to their tree'),
    ('driver_nest_start', r'dig_\d+', 0, 'They dig, at real speed'),
    ('driver_nest_start', r'go_down_near_\d+', 0, 'The first room is dug (hurried). The queen goes in, twice as fast'),
    ('driver_nest_start', r'go_in_\d+', 0, 'Down the slope to her place, twice as fast'),
    ('driver_nest_start', r'fill_\d+', 0, 'The curtain of ants grows over her, twenty times as fast'),
    ('driver_nest_life', r'day_far_\d+', 0, 'A nest of 150, by day'),
    ('driver_nest_life', r'day_window_\d+', 0, 'At the window'),
    ('driver_nest_life', r'day_queen_\d+', 0, 'The queen, and those who press to her'),
    ('driver_nest_life', r'dusk_hole_\d+', 0, 'Dusk: they set out'),
    ('driver_nest_life', r'dusk_trail_\d+', 0, 'The trail'),
    ('driver_nest_life', r'dusk_window_\d+', 0, 'The curtain thins while they hunt'),
    ('driver_nest_night', r'young_[1-3]\d\d', 0, 'Night: food comes home and is laid down by the grubs, five times as fast'),
    ('driver_nest_life', r'night_window_\d+', 0, 'Night at the window'),
]


def font(size):
    for name in ('arial.ttf', 'segoeui.ttf'):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


def number_order(path):
    """..._99 before ..._100."""
    return [int(s) if s.isdigit() else s for s in re.split(r'(\d+)', path.stem)]


def main():
    shots = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / 'run-film/screenshots'
    out = Path(sys.argv[2]) if len(sys.argv) > 2 else ROOT / 'Blockbench/Driver-ant-films/films/nest_in_game.mp4'
    pictures = {scene: sorted((shots / scene).glob('*.png'), key=number_order) for scene in dict.fromkeys(p[0] for p in PARTS)}
    for scene, found in pictures.items():
        if not found:
            print(f'no pictures of {scene} in {shots / scene}: left out')
    frames, used = [], set()   # (picture, how many frames it stands, its words)
    for scene, name, seconds, words in PARTS:
        mine = [p for p in pictures[scene] if re.fullmatch(name, p.stem)]
        if pictures[scene] and not mine:
            print(f'{scene}: no picture for "{words}" ({name})')
        used.update(mine)
        frames += [(p, max(1, round(seconds * FPS)), words) for p in mine]
    for p in (p for found in pictures.values() for p in found if p not in used):
        print('not in the film:', p.name)
    if not frames:
        raise SystemExit('nothing to make a film of')
    size = Image.open(frames[0][0]).size
    size = (size[0] // 2 * 2, size[1] // 2 * 2)   # (the video format wants even sides)
    f, high = font(max(14, size[1] // 26)), max(26, size[1] // 16)
    out.parent.mkdir(parents=True, exist_ok=True)
    ff = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'image2pipe', '-c:v', 'mjpeg', '-r', str(FPS), '-i', '-',
                           '-c:v', 'libx264', '-crf', '20', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', str(out)], stdin=subprocess.PIPE)
    for path, times, words in frames:
        im = Image.open(path).convert('RGB')
        if im.size != size:
            im = im.resize(size, Image.LANCZOS)
        d = ImageDraw.Draw(im)
        d.rectangle([0, size[1] - high, 24 + d.textlength(words, font=f), size[1]], fill=(28, 26, 24))
        d.text((12, size[1] - high / 2), words, font=f, fill=(240, 236, 228), anchor='lm')
        buf = io.BytesIO()
        im.save(buf, 'JPEG', quality=93)
        for _ in range(times):
            ff.stdin.write(buf.getvalue())
    ff.stdin.close()
    if ff.wait():
        raise SystemExit('ffmpeg could not make the film')
    print(out, f'{sum(t for _, t, _ in frames) / FPS:.0f} seconds, {out.stat().st_size // 1024} KB')


if __name__ == '__main__':
    main()
