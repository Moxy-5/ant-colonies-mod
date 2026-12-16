"""The kopjes' rock gongs (the rocky steppe's step 5, 2026-12-16): writes savanna's sounds/entity/kopje_gong_low.ogg, _mid and _high.

Made from nothing, after Neon's card (docs/handoff/rocky_steppe_biome.md: "196 / 293.7 / 440 Hz harmonic lithophone chime") and
the real rock gongs of the Moru kopjes in the Serengeti: a loose granite slab on two stones rings when struck with a stone, a
short dull "tonk" with a ringing note under it, not a bell. Each sound: a stone-on-stone click (a burst of noise 12 ms long),
the slab's note on Neon's three partials (1, 2.71 and 5.15 times the pitch: a plate's, not a string's), the high ones dying
first (my picks: 1.6, 0.55 and 0.22 s to fall to a tenth), a slight beat (two copies of the note 0.6 Hz apart, an uneven
stone), 2.2 s in all. Played by block/kopje/RockGongBlock.
Run:
    python tools/rock_gong_sound.py
It needs ffmpeg on the PATH (bullfrog_sounds.write turns the wave into Ogg Vorbis); mono, so the game places it.
"""
import math
import random

import bullfrog_sounds

RATE = bullfrog_sounds.RATE
PITCHES = {'low': 196.0, 'mid': 293.66, 'high': 440.0}
PARTIALS = ((1.0, 1.0, 1.6), (2.71, 0.55, 0.55), (5.15, 0.3, 0.22))   # (times the pitch, loudness, seconds to a tenth)
LENGTH = 2.2


def gong(pitch, seed):
    rng = random.Random(seed)
    n = int(RATE * LENGTH)
    out = []
    for i in range(n):
        t = i / RATE
        s = 0.0
        for times, loud, tenth in PARTIALS:
            f = pitch * times
            fall = math.exp(-t * math.log(10) / tenth)
            s += loud * fall * (math.sin(2 * math.pi * f * t) + 0.35 * math.sin(2 * math.pi * (f + 0.6) * t + 1.3))
        attack = min(1.0, t / 0.003)
        click = (rng.random() * 2 - 1) * math.exp(-t / 0.004) * 1.4 if t < 0.012 else 0.0
        out.append(attack * s * 0.6 + click)
    return out


if __name__ == '__main__':
    for i, (name, pitch) in enumerate(PITCHES.items()):
        bullfrog_sounds.write('kopje_gong_' + name, gong(pitch, 11 + i))
