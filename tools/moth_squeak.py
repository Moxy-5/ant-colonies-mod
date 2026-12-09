"""The death's-head hawk moth's squeak (prey batch 2 step 4, 2026-12-09): writes savanna's sounds/entity/moth_squeak.ogg.

Made from nothing (animals are fun first; no recording), after what the plan says of the real moth: poked or grabbed it
squeaks, air pushed out through its throat in short shrill pulses as it flashes its yellow hind wings. Two quick rising
chirps (my pick): each 0.13 s, a thin whistle sliding up from about 2.3 to 3.7 kHz, cut into a rasp by a 260 Hz pulse
(the clicks of air through its throat), the second a touch higher and louder, 0.19 s after the first; 0.4 s in all,
played as the moth's threat_squeak starts (DeathsHeadHawkMothEntity).
Run:
    python tools/moth_squeak.py
It needs ffmpeg on the PATH (bullfrog_sounds.write turns the wave into Ogg Vorbis, the game's sound format); mono, so the
game places it.
"""
import math
import random

import bullfrog_sounds

RATE = bullfrog_sounds.RATE


def chirp(start, length, low, high, gain, seed):
    """One rising rasping chirp: (start s, length s, Hz from, Hz to, loudness)."""
    rng = random.Random(seed)
    out = []
    phase = 0.0
    n = int(RATE * length)
    for i in range(n):
        t = i / RATE
        k = t / length
        f = low + (high - low) * k ** 0.8
        phase += 2 * math.pi * f / RATE
        tone = math.sin(phase) + 0.35 * math.sin(2 * phase) + 0.12 * math.sin(3 * phase)
        pulse = 0.55 + 0.45 * math.sin(2 * math.pi * 260 * t) ** 2       # the rasp: clicks of air
        env = min(1.0, t / 0.012) * min(1.0, (length - t) / 0.04)
        out.append(gain * env * (tone * pulse + 0.08 * (rng.random() * 2 - 1)))
    return start, out


def squeak():
    total = int(RATE * 0.42)
    s = [0.0] * total
    for start, wave in (chirp(0.0, 0.13, 2300, 3600, 0.85, 3), chirp(0.19, 0.14, 2450, 3750, 1.0, 7)):
        i0 = int(RATE * start)
        for i, x in enumerate(wave):
            if i0 + i < total:
                s[i0 + i] += x
    return s


if __name__ == '__main__':
    bullfrog_sounds.write('moth_squeak', squeak())
