"""What the idle duets share (2026-12-23, docs/plans/idle-moments.md): real steps, and one animal's part touching the other's.

A part is a Role (tools/spotted_hyena_hunt.py): keys, a path on the stage, steps. Feet stand on the stage until a step takes them.
"""
import math

from model_parts import vsub
from motion_kit import stage_to_world, world_to_stage

ORDER = ("bl", "fl", "br", "fr")      # a walk: hind foot, then the forefoot of that side


def walk(t0, t1, rounds=1, lift=1.4, first="bl", swing=.36, feet=ORDER):
    """The steps of a walk from t0 to t1, every foot `rounds` times. Each foot comes down so far ahead that it is under the animal halfway through the
    time it stands (the path's own place then); the last ones where it will stand still."""
    i = feet.index(first)
    order = feet[i:] + feet[:i]
    n = len(order)
    long = (t1 - t0) / (rounds - 1 + (n - 1) / n + swing)
    out = []
    for k in range(rounds):
        for j, f in enumerate(order):
            a = t0 + (k + j / n) * long
            b = a + swing * long
            out.append((f, a, b, 0, 0, lift, t1 if k == rounds - 1 else (b + a + long) / 2))
    return out


def carried(steps, t, much=1.0):
    """What the trunk does about its steps (hyena words, + added): weight off the foot that lifts, a nod as each forefoot lands."""
    x = y = roll = hips = nod = 0.0
    for f, a, b, *rest in steps:
        if len(rest) < 3 or rest[2] <= 0 or not a - .06 < t < b + .06:
            continue
        s = math.sin(math.pi * (t - a + .06) / (b - a + .12)) ** 2 * much * min(1.0, rest[2] / 1.4)
        side = 1 if f[1] == "l" else -1
        x -= .45 * side * s
        y += .18 * s
        if f[0] == "f":
            roll += .9 * side * s
            nod += 1.6 * s
        else:
            hips += 2.2 * side * s
    return dict(at=[x, y, 0], body=[0, 0, roll], hips=[0, 0, hips], neck=[nod, 0, 0])


def solved(value, knobs, want, rounds=10, tie=2e-3):
    """Turns knobs (a list of numbers, changed in place) until value(knobs) is `want` (three numbers), each no more than it must."""
    for _ in range(rounds):
        now = value(knobs)
        miss = vsub(want, now)
        if max(map(abs, miss)) < .01:
            break
        cols = []
        for i in range(len(knobs)):
            knobs[i] += .5
            cols.append([(a - b) * 2 for a, b in zip(value(knobs), now)])
            knobs[i] -= .5
        m = [[sum(c[i] * c[j] for c in cols) + (tie if i == j else 0.0) for j in range(3)] for i in range(3)]
        y = _solve3(m, miss)
        for i, c in enumerate(cols):
            knobs[i] += max(-15.0, min(15.0, sum(p * q for p, q in zip(c, y))))
    return knobs


def _solve3(m, v):
    def det(a):
        return (a[0][0] * (a[1][1] * a[2][2] - a[1][2] * a[2][1]) - a[0][1] * (a[1][0] * a[2][2] - a[1][2] * a[2][0])
                + a[0][2] * (a[1][0] * a[2][1] - a[1][1] * a[2][0]))
    d = det(m)
    return [det([[v[r] if c == k else m[r][c] for c in range(3)] for r in range(3)]) / d for k in range(3)]


def on_stage(place, p, size=1.0):
    """A point of an animal (its own px) on the stage; place: (x, z, yaw), stage px."""
    return stage_to_world(place[:2], place[2], p, size)


def off_stage(place, q, size=1.0):
    return world_to_stage(place[:2], place[2], q, size)
