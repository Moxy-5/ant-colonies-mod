"""The honey on the honey badger's front paws and muzzle (docs/plans/honey-badger-hive-raid.md, step 3): pictures in his
own texture's layout, drawn once more over those bones' boxes, so Neon's model and texture stay as they are.

    pictures(bones, w, h)     {part: [a PNG's bytes for each amount, least first]}, parts fr, fl (a front paw) and face

Each amount is a crisp step (no fading, as the warthog's mud coat): the soles, the toes and the lips keep theirs longest,
and what is higher up goes first, in drops and runs.
"""
import math

import model_parts
from model_parts import euler, mat_vec

STEPS = 4
BONES = {"fr": ["leg_fr_paw", "leg_fr_lower"], "fl": ["leg_fl_paw", "leg_fl_lower"], "face": ["head", "jaw"]}
INK = {"fr": (180, 380, 600, 820), "fl": (180, 380, 600, 820), "face": (26, 60, 100, 145)}    # pixels at each step
AMBER = [(232, 158, 30), (214, 134, 18), (246, 184, 58), (190, 110, 12)]


def noise(x, y, z, seed=0):
    """A smooth random number 0 to 1 at a point (px)."""
    def h(i, j, k):
        n = math.sin(i * 127.1 + j * 311.7 + k * 74.7 + seed * 17.3) * 43758.5453
        return n - math.floor(n)
    i, j, k = math.floor(x), math.floor(y), math.floor(z)
    f = [v - math.floor(v) for v in (x, y, z)]
    f = [v * v * (3 - 2 * v) for v in f]
    out = 0.0
    for a in (0, 1):
        for b in (0, 1):
            for c in (0, 1):
                out += h(i + a, j + b, k + c) * (f[0] if a else 1 - f[0]) * (f[1] if b else 1 - f[1]) * (f[2] if c else 1 - f[2])
    return out


def rank(part, p):
    """When the honey leaves a point of him: 0 stays to the last lick, 1 goes at the first, above 1 never had any."""
    x, y, z = p
    if part == "face":                      # along his lips and down his chin, a few drops on the muzzle; never his nose
        lips = max(y - 5.65, 0.0) * 1.1 if y > 5.3 else max(5.1 - y, 0.0) * 0.6
        base = 0.1 + lips + 0.2 * max(z + 13.0, 0.0) + (9.0 if z < -13.38 and y > 5.6 else 0.0)
        base += 9.0 if abs(x) > 1.5 and y > 4.9 or z > -11.0 else 0.0      # (nor his cheeks: a drop there reads as an eye)
        run = -0.55 if y > 5.5 and noise(x * 2.4 + 3, y * 2.4, z * 2.4, 11) > 0.74 else 0.0
    else:                                   # the sole and toes last, runs up the wrist first
        base = 0.16 + 0.42 * max(y - 0.25, 0.0) + (0.12 if z > -4.2 else 0.0)
        run = -0.2 if noise(x * 2.2, 0.0, z * 2.2, 5) > 0.66 else 0.0
    return base + run + 0.62 * (noise(x * 1.7, y * 1.7, z * 1.7, 3) - 0.35)


def pictures(bones, w, h):
    by = {b["name"]: b for b in bones}
    out = {}
    for part, names in BONES.items():
        ranks = {}
        for name in names:
            for c in by[name].get("cubes", []):
                r, piv = c.get("rotation"), c.get("pivot", [0, 0, 0])
                turn = euler(r) if r and any(abs(v) > 1e-6 for v in r) else None
                for face, uv in (c.get("uv") or {}).items():
                    (u0, v0), (du, dv) = uv["uv"], uv["uv_size"]
                    nu, nv = max(1, round(abs(du))), max(1, round(abs(dv)))
                    for i in range(nu):
                        for j in range(nv):
                            p = model_parts.face_point(c, face, (i + 0.5) / nu if du > 0 else 1 - (i + 0.5) / nu,
                                                       (j + 0.5) / nv if dv > 0 else 1 - (j + 0.5) / nv)
                            if turn:
                                q = mat_vec(turn, [a - b for a, b in zip(p, piv)])
                                p = [a + b for a, b in zip(q, piv)]
                            x = int(min(u0, u0 + du)) + i
                            y = int(min(v0, v0 + dv)) + j
                            ranks[(x, y)] = (rank(part, p), p)
        sheets = []
        order = sorted(k for (x, y), (k, p) in ranks.items() if 0 <= x < w and 0 <= y < h)
        for s in range(1, STEPS + 1):
            rows = [[(0, 0, 0, 0)] * w for _ in range(h)]
            for (x, y), (k, p) in ranks.items():
                if k < order[INK[part][s - 1]] and 0 <= x < w and 0 <= y < h:
                    n = noise(p[0] * 3.1, p[1] * 3.1, p[2] * 3.1, 9)
                    rows[y][x] = AMBER[2 if n > 0.68 else (3 if n < 0.26 else (1 if n < 0.45 else 0))] + (255,)
            sheets.append(model_parts.png(rows))
        out[part] = sheets
    return out


def step(amount):
    """Which picture an amount (0 to 1) shows: 0 none, up to STEPS."""
    return 0 if amount <= 0.02 else max(1, min(STEPS, math.ceil(amount * STEPS - 1e-6)))
