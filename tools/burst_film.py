"""Join the film kit's pictures into one mp4 to watch in a chat or on a phone.

    python tools/burst_film.py out.mp4 "folder/name | caption | options" ...

A part is a burst (name_00.png, name_01.png ... one picture per game tick) or a
single shot (name.png). Options, separated by spaces:
  slow=5           show each picture 5 times longer
  hold=2.5         seconds to show a single shot (default 2.5)
  crop=x,y,w,h     keep this part of the picture (fractions 0..1), scaled back up
  bright=1.3       brighten, for dark tunnels
  from=10 to=60    only these picture numbers
  fps=20           pictures a second, for a burst taken with a gap
"""
import os
import re
import subprocess
import sys

from PIL import Image, ImageDraw, ImageEnhance, ImageFont

WIDTH, HEIGHT, FPS = 1280, 720, 40


def font(size=24):
    for name in ("segoeui.ttf", "arial.ttf", "DejaVuSans.ttf"):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


def read_part(text):
    """Return (picture paths, seconds each, caption, options) for one part."""
    path, caption, extra = ([p.strip() for p in text.split("|", 2)] + ["", ""])[:3]
    opts = {}
    for word in extra.split():
        key, _, value = word.partition("=")
        if key not in ("slow", "hold", "crop", "bright", "from", "to", "fps"):
            sys.exit(f"Part '{path}': unknown option '{word}'")
        try:
            opts[key] = [float(v) for v in value.split(",")] if key == "crop" else float(value)
        except ValueError:
            sys.exit(f"Part '{path}': bad number in '{word}'")
    if len(opts.get("crop", [0] * 4)) != 4:
        sys.exit(f"Part '{path}': crop needs x,y,w,h")

    folder, name = os.path.split(path)
    match = re.compile(re.escape(name) + r"_(\d+)\.png$", re.IGNORECASE)
    files = os.listdir(folder or ".") if os.path.isdir(folder or ".") else []
    burst = sorted((int(m.group(1)), f) for f in files if (m := match.match(f)))
    slow = opts.get("slow", 1)
    if burst:
        frames = [os.path.join(folder, f) for n, f in burst
                  if opts.get("from", 0) <= n <= opts.get("to", n)]
        seconds = slow / opts.get("fps", 20)
    else:
        single = path if path.lower().endswith(".png") else path + ".png"
        frames = [single] if os.path.isfile(single) else []
        seconds = opts.get("hold", 2.5) * slow
    if not frames:
        sys.exit(f"Part '{path}': no pictures found")
    if slow > 1:
        caption = f"{caption} ({slow:g} times slower)".strip()
    return frames, seconds, caption, opts


def draw(file, caption, opts, face):
    pic = Image.open(file).convert("RGB")
    if "crop" in opts:
        x, y, w, h = opts["crop"]
        pic = pic.crop((round(x * pic.width), round(y * pic.height),
                        round((x + w) * pic.width), round((y + h) * pic.height)))
    # Fit inside 1280x720 without stretching; black bars if the shape differs.
    scale = min(WIDTH / pic.width, HEIGHT / pic.height)
    pic = pic.resize((round(pic.width * scale), round(pic.height * scale)), Image.NEAREST)
    if "bright" in opts:
        pic = ImageEnhance.Brightness(pic).enhance(opts["bright"])
    out = Image.new("RGB", (WIDTH, HEIGHT))
    out.paste(pic, ((WIDTH - pic.width) // 2, (HEIGHT - pic.height) // 2))
    if caption:
        pen = ImageDraw.Draw(out, "RGBA")
        right = pen.textlength(caption, font=face)
        pen.rectangle((16, HEIGHT - 56, 40 + right, HEIGHT - 16), fill=(0, 0, 0, 128))
        pen.text((28, HEIGHT - 36), caption, font=face, fill="white", anchor="lm")
    return out.tobytes()


def main():
    if len(sys.argv) < 3:
        sys.exit(__doc__)
    target = sys.argv[1]
    parts = [read_part(p) for p in sys.argv[2:]]  # check every part before encoding
    ffmpeg = subprocess.Popen(
        ["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24",
         "-s", f"{WIDTH}x{HEIGHT}", "-r", str(FPS), "-i", "-", "-an", "-c:v", "libx264",
         "-crf", "18", "-pix_fmt", "yuv420p", "-movflags", "+faststart", target],
        stdin=subprocess.PIPE)
    face, clock, written = font(), 0.0, 0
    try:
        for frames, seconds, caption, opts in parts:
            for file in frames:
                raw = draw(file, caption, opts, face)
                clock += seconds  # running total, so rounding never adds up
                while written < round(clock * FPS):
                    ffmpeg.stdin.write(raw)
                    written += 1
        ffmpeg.stdin.close()
    except OSError as error:
        ffmpeg.kill()
        sys.exit(f"Could not make the film: {error}")
    if ffmpeg.wait():
        sys.exit("ffmpeg failed, see its message above")
    print(f"{target}: {written / FPS:.2f} seconds")


if __name__ == "__main__":
    main()
