"""The red thornveld's sounds, cut from real recordings (docs/plans/red-thornveld.md, step 5; the user, 2026-12-14: "you can also use sounds you find online").

    python tools/thornveld_sounds.py <folder for the recordings> [--wind] [--look picture.png]
    (--wind: only the wind's three files)

Downloads the recordings of SOURCES into that folder (about 8 MB, kept out of the repository), cuts, cleans and levels them, and writes the .ogg files of
savanna/src/main/resources/assets/antcolonies/sounds/ambient/thornveld/. Every sound with a place in the world is one channel: Minecraft places only such a one. The wind round the player (wind_air, wind_leaves) is two, one for each ear, as two microphones heard it.
Who recorded what, and under which licence, is in SOURCES and, for whoever gets the mod, in credits.txt beside the files (written by this tool): only recordings anyone may use
(CC0) or anyone may use who names the recorder (CC BY). Needs ffmpeg. Claude cannot hear: it chose and cut them by their pictures (--look), the user's ear has the last word.

A loop has no seam: its last moments are faded into what came just before its first, where the two fit each other best.
"""
import array, math, os, subprocess, sys, urllib.request

RATE = 44100
OUT = "savanna/src/main/resources/assets/antcolonies/sounds/ambient/thornveld"
FREESOUND, INATURALIST = "https://cdn.freesound.org/previews/", "https://static.inaturalist.org/sounds/"
CC0, BY = "CC0 1.0 (public domain)", "CC BY 4.0"
# name: (file in the folder, where it is, what, who, licence)
SOURCES = {
    "steps": ("fs_419312.ogg", FREESOUND + "419/419312_2497716-hq.ogg", "walking in dry leaves, freesound.org/s/419312", "James.Keeble", CC0),
    "zambia": ("in_2179151.wav", INATURALIST + "2179151.wav", "a cicada singing, Zambia, iNaturalist sound 2179151", "Daniel Linzbauer", BY),
    "zimbabwe": ("in_2183945.m4a", INATURALIST + "2183945.m4a", "a cicada singing, Great Dyke, Zimbabwe, iNaturalist sound 2183945", "i_c_riddell", BY),
    "chirps": ("fs_568820.ogg", FREESOUND + "568/568820_97550-hq.ogg", "a field cricket, freesound.org/s/568820", "TRP", CC0),
    "trill": ("in_773914.m4a", INATURALIST + "773914.m4a", "a cricket at dusk, Ngamiland, Botswana, iNaturalist sound 773914", "Kobus Meyer", BY),
    "quick": ("in_358817.m4a", INATURALIST + "358817.m4a", "a cricket, iNaturalist sound 358817", "an iNaturalist observer", CC0),
    "gusts": ("fs_717552.ogg", FREESOUND + "717/717552_97550-hq.ogg", "wind in trees with dry leaves, freesound.org/s/717552", "TRP", CC0),
    "tree": ("fs_714265.ogg", FREESOUND + "714/714265_11519060-hq.ogg", "gusts in a tree, freesound.org/s/714265", "bruno.auzet", CC0),
}


def read(folder, source, start, length, filters="", channels="mono"):
    """So many seconds of a recording from {start} on, as numbers from -1 to 1: both its channels made one, or only its left or right one."""
    name, url = SOURCES[source][:2]
    path = os.path.join(folder, name)
    if not os.path.exists(path):
        print("downloading", url)
        with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"}), timeout=90) as page, open(path, "wb") as f:
            f.write(page.read())
    # (the filters run over a little more than is kept, so that they have settled)
    lead = min(start, 0.5)
    chain = ",".join(x for x in ({"mono": "aformat=channel_layouts=mono", "left": "pan=mono|c0=c0", "right": "pan=mono|c0=c1"}[channels], f"aresample={RATE}", filters) if x)
    raw = subprocess.run(["ffmpeg", "-nostdin", "-loglevel", "error", "-ss", str(start - lead), "-t", str(length + lead + 0.3), "-i", path, "-af", chain,
                          "-f", "f32le", "-ac", "1", "-ar", str(RATE), "-"], capture_output=True, check=True).stdout
    a = array.array("f")
    a.frombytes(raw[:len(raw) // 4 * 4])
    got = a[int(lead * RATE):int((lead + length) * RATE)]
    assert len(got) >= (length - 0.02) * RATE, f"{source} ends before {start + length} s"
    return got


def rms(a):
    return math.sqrt(sum(x * x for x in a) / max(1, len(a)))


def loudest(a, window=0.05):
    """The loudness of its loudest moment."""
    n = int(window * RATE)
    return max(rms(a[i:i + n]) for i in range(0, max(1, len(a) - n), n // 2))


def level(a, db, of=rms, peak=-3.0):
    """Turned up or down till its loudness is {db}, its highest point no higher than {peak}."""
    by = min(10 ** (db / 20) / max(1e-9, of(a)), 10 ** (peak / 20) / max(1e-9, max(map(abs, a))))
    return array.array("f", (x * by for x in a))


def faded(a, up, down):
    n, u, d = len(a), int(up * RATE), int(down * RATE)
    return array.array("f", (x * (min(1, i / u) if u else 1) * (min(1, (n - 1 - i) / d) ** 1.5 if d else 1) for i, x in enumerate(a)))


def loop(a, seam=0.15, slack=0.08):
    """A loop with no seam: its end fades into the moments before its beginning, the end moved by up to {slack} seconds to where they fit best."""
    s = int(seam * RATE)
    head = a[:s]
    best, end = -1e9, len(a)
    for cut in range(len(a) - int(slack * RATE), len(a) + 1, 3):
        tail = a[cut - s:cut]
        fit = sum(x * y for x, y in zip(head[::7], tail[::7])) / (1e-9 + math.sqrt(sum(y * y for y in tail[::7])))
        if fit > best:
            best, end = fit, cut
    alike = best / (1e-9 + math.sqrt(sum(x * x for x in head[::7])))
    body = a[s:end]
    for i in range(s):  # (two sounds that are alike add up as they are, two that are not by their strengths)
        t = (i + 0.5) / s
        up, down = (t, 1 - t) if alike > 0.5 else (math.sin(t * math.pi / 2), math.cos(t * math.pi / 2))
        body[len(body) - s + i] = a[end - s + i] * down + head[i] * up
    return body


def around(left, right, seam=2.0):
    """The wind for both ears as one loop: as loud in one as in the other, its slow swells evened half way (the game's own gusts swell it), the same cuts for both."""
    n, s, ears = int(1.2 * RATE), int(seam * RATE), []
    marks = [math.hypot(rms(left[max(0, i - n // 2):i + n // 2]), rms(right[max(0, i - n // 2):i + n // 2])) for i in range(0, len(left) + n // 4, n // 4)]
    mean = sum(marks) / len(marks)
    gains = [(mean / max(1e-6, m)) ** 0.6 for m in marks]
    for a in (left, right):
        out = array.array("f", a)
        for i in range(len(a)):
            k, t = divmod(i, n // 4)
            out[i] *= gains[k] + (gains[min(k + 1, len(gains) - 1)] - gains[k]) * t / (n // 4)
        body = out[s:]
        for i in range(s):
            t = (i + 0.5) / s * math.pi / 2
            body[len(body) - s + i] = body[len(body) - s + i] * math.cos(t) + out[i] * math.sin(t)
        ears.append(body)
    return ears


def both(ears, db):
    """The two ears' sounds levelled alike, one number from each in turn, as a file of two channels holds them."""
    ears = [level(a, db) for a in ears]
    return array.array("f", (x for pair in zip(*ears) for x in pair))


def beat(a, gap):
    """A loop of whole chirps: from just before its first chirp to just before its last, a silence of {gap} seconds or more telling one chirp from the next, so the beat goes on over the seam."""
    n = int(0.005 * RATE)
    env = [rms(a[i:i + n]) for i in range(0, len(a) - n, n)]
    loud, quiet, starts = 0.18 * sorted(env)[int(len(env) * 0.98)], 1e9, []
    for i, e in enumerate(env):
        if e > loud:
            if quiet * 0.005 >= gap:
                starts.append(i)
            quiet = 0
        else:
            quiet += 1
    starts = [i for i in starts if i > 8]
    steps = [(b - c) * 0.005 for b, c in zip(starts[1:], starts)]
    print(f"    {len(steps)} chirps, {min(steps):.2f} to {max(steps):.2f} s apart")
    first, last = (starts[0] - 6) * n, (starts[-1] - 6) * n
    body, s = a[first:last], int(0.01 * RATE)
    for i in range(s):
        t = (i + 0.5) / s
        body[len(body) - s + i] = a[last - s + i] * (1 - t) + a[first - s + i] * t
    return body


def steady(a, over=1.2):
    """Its slow swells evened half way, so that a loop does not tell where it begins."""
    n = int(over * RATE)
    marks = [rms(a[max(0, i - n // 2):i + n // 2]) for i in range(0, len(a) + n // 4, n // 4)]
    mean = sum(marks) / len(marks)
    gains = [(mean / max(1e-6, m)) ** 0.6 for m in marks]
    out = array.array("f", a)
    for i in range(len(a)):
        k, t = divmod(i, n // 4)
        out[i] *= gains[k] + (gains[min(k + 1, len(gains) - 1)] - gains[k]) * t / (n // 4)
    return out


def write(name, a, quality=4, channels=1):
    os.makedirs(OUT, exist_ok=True)
    path = f"{OUT}/{name}.ogg"
    subprocess.run(["ffmpeg", "-nostdin", "-y", "-loglevel", "error", "-f", "f32le", "-ac", str(channels), "-ar", str(RATE), "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                    "-c:a", "libvorbis", "-q:a", str(quality), path], input=a.tobytes(), check=True)
    print(f"{name:16s} {len(a) / RATE / channels:5.2f} s  loudness {20 * math.log10(rms(a)):6.1f} dB  loudest {20 * math.log10(loudest(a)):6.1f}  peak {20 * math.log10(max(map(abs, a))):6.1f}  {os.path.getsize(path) // 1024} KB")


def steps(folder):
    """Where the steps of the walk in the leaves begin, the cleanest ones: a quiet moment before, one swell, gone soon."""
    a = read(folder, "steps", 0, 17.5, "highpass=f=180,lowpass=f=13000")
    n = int(0.01 * RATE)
    env = [rms(a[i:i + n]) for i in range(0, len(a) - n, n)]
    floor = sorted(env)[len(env) // 10]
    found = []
    i = 10
    while i < len(env) - 50:
        if env[i] > 5 * floor and max(env[i - 5:i]) < 0.5 * max(env[i:i + 12]):
            swell = max(env[i:i + 20])
            found.append((sum(env[i + 34:i + 46]) / 12 / swell + sum(env[i - 8:i]) / 8 / swell, i))
            i += 40
        else:
            i += 1
    best = sorted(i for _, i in sorted(found)[:7])
    return [faded(a[(i - 1) * n:(i - 1) * n + int(0.42 * RATE)], 0.006, 0.16) for i in best]


def make(folder):
    """Minecraft's own steps are soft: its grass peaks at -22 dB, its gravel at -10. Dry leaves crunch about as loud as gravel."""
    crunches = steps(folder)
    assert len(crunches) == 7, f"{len(crunches)} clean steps found"
    for i, a in enumerate(crunches):
        write(f"leaf_crunch{i + 1}", level(a, -23, loudest, -7))
    for name, source, start, length, song in (("cicada1", "zambia", 3.45, 5.65, "highpass=f=3800,highpass=f=3800,lowpass=f=12500"),
                                              ("cicada2", "zimbabwe", 5.95, 7.0, "highpass=f=3000,highpass=f=3000,lowpass=f=12000")):
        write(name, level(loop(steady(read(folder, source, start, length, song))), -24))
    for name, source, start, length, song, gap in (("cricket1", "chirps", 0.25, 12.4, "highpass=f=3000,highpass=f=3000,lowpass=f=11000,afftdn=nr=10:nf=-48", 0.25),
                                                   ("cricket2", "trill", 0.3, 4.9, "highpass=f=2800,highpass=f=2800,lowpass=f=5200", 0),
                                                   ("cricket3", "quick", 1.7, 4.3, "highpass=f=3200,highpass=f=3200,lowpass=f=9000", 0.06)):
        song = read(folder, source, start, length, song)
        write(name, level(beat(song, gap) if gap else loop(song, 0.06, 0.35), -22, loudest))
    wind(folder)


def wind(folder):
    # The wind in three parts (the user, 2026-12-14: it "just sounds far away and it just gets louder while still being far away"): the deep air and the leaves overhead round both ears,
    # (good quality: a lesser one folds the high hiss of both ears into one) of two lengths, so that together they do not come round for minutes, and the nearest tree in its place. In a gust the leaves swell far more than the air does: GroveAir.Wind.
    write("wind_air", both(around(*(read(folder, "gusts", 92.0, 23.0, "highpass=f=90,highpass=f=90,lowpass=f=1800", ear) for ear in ("left", "right"))), -24), 6, 2)
    write("wind_leaves", both(around(*(read(folder, "tree", 188.0, 19.0, "highpass=f=500,highpass=f=300", ear) for ear in ("left", "right"))), -24), 6, 2)
    write("canopy_rustle", level(loop(steady(read(folder, "tree", 160.0, 14.0, "highpass=f=160,highpass=f=160", "left")), 1.5, 0.0), -24))


def credits():
    """Minecraft's and the licences' wish: who recorded them, what was done to them."""
    with open(f"{OUT}/credits.txt", "w", encoding="utf-8", newline="\n") as f:
        f.write("The sounds in this folder are cut from these recordings (cleaned, levelled, some made into loops, by tools/thornveld_sounds.py):\n\n")
        for _, _, what, who, licence in SOURCES.values():
            f.write(f"- {what[0].upper() + what[1:]}. Recorded by {who}. {licence}.\n")
        f.write("\nCC BY 4.0: https://creativecommons.org/licenses/by/4.0/\nCC0 1.0: https://creativecommons.org/publicdomain/zero/1.0/\n")


def look(folder, picture):
    """Their pictures, one over the other: time across, pitch up to 16 kHz, each loop twice so that its seam shows."""
    names = sorted(n[:-4] for n in os.listdir(OUT) if n.endswith(".ogg"))
    rows = []
    for i, name in enumerate(names):
        rows.append(os.path.join(folder, f"look_{i}.png"))
        again = "1" if name[:-1] in ("cicada", "cricket") or name in ("canopy_rustle", "wind_air", "wind_leaves") else "0"
        subprocess.run(["ffmpeg", "-nostdin", "-y", "-loglevel", "error", "-stream_loop", again, "-i", f"{OUT}/{name}.ogg", "-filter_complex",
                        "aresample=32000,showspectrumpic=s=1400x110:legend=0:color=magma:drange=80:fscale=lin,pad=iw:ih+14:0:14:black,"
                        f"drawtext=fontfile=C\\\\:/Windows/Fonts/arial.ttf:text='{name}':x=4:y=0:fontsize=12:fontcolor=white", "-update", "1", rows[-1]], check=True)
    inputs = [x for r in rows for x in ("-i", r)]
    subprocess.run(["ffmpeg", "-nostdin", "-y", "-loglevel", "error", *inputs, "-filter_complex", f"vstack=inputs={len(rows)}", "-update", "1", picture], check=True)
    for r in rows:
        os.remove(r)


if __name__ == "__main__":
    where = sys.argv[1]
    wind(where) if "--wind" in sys.argv else make(where)
    credits()
    if "--look" in sys.argv:
        look(where, sys.argv[sys.argv.index("--look") + 1])
