"""The cicada's squawk (docs/plans/singing-insects.md step 2, 2026-12-15): writes savanna's sounds/entity/cicada_squawk.ogg.

Made from nothing (animals are fun first; no recording), after real cicadas: grabbed or startled, a male rattles his sound
plates in one harsh, uneven burst as he goes. Here (my pick) 0.55 s of clicks, about 180 a second and uneven, each a short
ring at about 5.2 and 6.9 kHz, loudest at once and breaking into three stutters as it fades; played with the squawk clip.
Run:
    python tools/cicada_squawk.py
It needs ffmpeg on the PATH (bullfrog_sounds.write); mono, so the game places it.
"""
import math
import random

import bullfrog_sounds

RATE = bullfrog_sounds.RATE


def squawk():
    rng = random.Random(11)
    length = 0.55
    s = [0.0] * int(RATE * (length + 0.03))
    t = 0.0
    while t < length:
        k = t / length
        loud = min(1.0, t / 0.015) * (1.0 - k) ** 0.8
        if k > 0.45:                                       # the stutters
            beat = math.sin((k - 0.45) / 0.55 * math.pi * 5)
            loud *= max(0.15, math.sqrt(max(0.0, beat)))
        loud *= 0.7 + 0.6 * rng.random()
        i0 = int(t * RATE)
        f1, f2 = 5200 * (0.96 + 0.08 * rng.random()), 6900 * (0.96 + 0.08 * rng.random())
        for i in range(min(int(RATE * 0.006), len(s) - i0)):
            u = i / RATE
            s[i0 + i] += loud * math.exp(-u / 0.0014) * (math.sin(2 * math.pi * f1 * u) + 0.55 * math.sin(2 * math.pi * f2 * u)
                                                         + 0.25 * (rng.random() * 2 - 1))
        t += (1 / 180) * (0.75 + 0.5 * rng.random()) * (1 + 0.35 * k)
    return s


if __name__ == '__main__':
    bullfrog_sounds.write('cicada_squawk', squawk())
