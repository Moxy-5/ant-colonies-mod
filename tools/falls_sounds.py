"""The highland's falls heard (docs/plans/highland.md, step 6), cut from real recordings anyone may use (CC0), as tools/thornveld_sounds.py does and with its knives.

    python tools/falls_sounds.py <folder for the recordings> [--look picture.png]

falls_rumble: the deep thunder of a fall far off, one channel, placed in the world. falls_roar: the fall itself, one channel. falls_near: the rush all round one who
stands by it, two channels, one for each ear. Claude cannot hear: it chose and cut them by their pictures, the user's ear has the last word.
"""
import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import thornveld_sounds as t

t.OUT = "savanna/src/main/resources/assets/antcolonies/sounds/ambient/falls"
t.SOURCES = {
    "fall": ("fs_321886.ogg", t.FREESOUND + "321/321886_252156-hq.ogg", "a waterfall in Estonia, freesound.org/s/321886", "nsmusic", t.CC0),
    "rush": ("fs_274259.ogg", t.FREESOUND + "274/274259_4486188-hq.ogg", "water rushing like a waterfall, freesound.org/s/274259", "kwahmah_02", t.CC0),
}

if __name__ == "__main__":
    where = sys.argv[1]
    t.write("falls_rumble", t.level(t.loop(t.steady(t.read(where, "fall", 4.0, 24.0, "highpass=f=35,lowpass=f=260,lowpass=f=260")), 1.5, 0.0), -20))
    t.write("falls_roar", t.level(t.loop(t.steady(t.read(where, "rush", 15.5, 17.0, "highpass=f=70,lowpass=f=5000")), 1.5, 0.0), -22))
    t.write("falls_near", t.both(t.around(*(t.read(where, "rush", 43.0, 23.0, "highpass=f=60,lowpass=f=11000", ear) for ear in ("left", "right"))), -24), 6, 2)
    with open(f"{t.OUT}/credits.txt", "w", encoding="utf-8", newline="\n") as f:
        f.write("The sounds in this folder are cut from these recordings (cleaned, levelled and made into loops, by tools/falls_sounds.py):\n\n")
        for _, _, what, who, licence in t.SOURCES.values():
            f.write(f"- {what[0].upper() + what[1:]}. Recorded by {who}. {licence}.\n")
        f.write("\nCC0 1.0: https://creativecommons.org/publicdomain/zero/1.0/\n")
    if "--look" in sys.argv:
        t.look(where, sys.argv[sys.argv.index("--look") + 1])
