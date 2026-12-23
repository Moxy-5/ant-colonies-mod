"""A clip written as a score: every control of the cheetah's pose kit (tools/cheetah_low.py) on a line of its own, so no two
parts of the body have to move on one beat (2026-12-22, the meal and the panting; docs/plans/hunt-animations.md).

    s = Score(24.0, loop=True)
    s.key(2.0, **SHEAR)                    each control reaches its value near 2.0 s: the leading parts (ears, eyes, head) a
                                           little before, the followers (chest, trunk, hips, tail) a little after: LEAD
    s.key(3.1, only=('head',), head=...)   a key of one control
    s.add(fn)                              fn(t, c) changes the controls c at t: chewing, breath, tugs, flicks, a drift
    clip = s.bake(kit, steps_a_second=30)

Between keys a value runs on a monotone curve (motion_kit.spline): it slows into every key and never swings past it, so a
snap is two keys close together, a hold two keys of one value.
"""
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from motion_kit import clip_now, ease, spline  # noqa: E402

# when each control reaches a key, in seconds after it (before it: minus), at a key's normal speed
LEAD = {'ear_l': -0.13, 'ear_r': -0.09, 'look': -0.10, 'brow': -0.08, 'blink': 0.0, 'head': 0.0, 'mouth': 0.02, 'jaw': 0.0,
        'chest': 0.09, 'waist': 0.13, 'body': 0.12, 'body_r': 0.14, 'hips': 0.19, 'tail': 0.34, 'tail_up': 0.30}


class Score:
    def __init__(self, length, loop=False):
        self.length, self.loop = length, loop
        self.keys, self.layers = {}, []

    def key(self, t, lag=1.0, **controls):
        for name, v in controls.items():
            if v is None:                                         # (the pose kit's own default)
                continue
            self.keys.setdefault(name, []).append((t + LEAD.get(name, 0.0) * lag, v))
        return self

    def add(self, fn):
        self.layers.append(fn)
        return self

    def _line(self, name):
        got = self._lines.get(name)
        if got is None:
            keys, last = [], None
            for t, v in sorted(self.keys[name], key=lambda k: k[0]):
                if last is not None and t - last < 0.03:          # (two keys on one moment: a hair apart, in their order)
                    t = last + 0.03
                keys.append((t, v))
                last = t
            if self.loop:
                L = self.length
                keys = [(t - L, v) for t, v in keys] + keys + [(t + L, v) for t, v in keys]
            v0 = keys[0][1]
            parts = len(v0) if isinstance(v0, (tuple, list)) else 0
            got = self._lines[name] = (parts, [[(t, v[i]) for t, v in keys] for i in range(parts)] if parts else keys)
        return got

    def at(self, t):
        self.__dict__.setdefault('_lines', {})
        c = {}
        for name in self.keys:
            parts, line = self._line(name)
            c[name] = tuple(spline(t, ln) for ln in line) if parts else spline(t, line)
        for fn in self.layers:
            fn(t, c)
        return c

    def frames(self, kit, rate=30):
        self._lines = {}
        n = round(self.length * rate)
        out = [kit.pose(**self.at(self.length * k / n)) for k in range(n + 1)]
        if self.loop:
            out[-1] = {b: {ch: list(v) for ch, v in chs.items()} for b, chs in out[0].items()}
        return out

    def bake(self, kit, name, rate=30, start=None, end=None, join=0.2, tail_join=None):
        """The clip. start, end: poses it has to begin and end on (another clip's), eased into and out of over join s
        (the tail over tail_join: it is long, and slow to change)."""
        clip_now(name)
        frames = self.frames(kit, rate)
        n = len(frames) - 1
        slow = join if tail_join is None else tail_join
        for pose, near in ((start, lambda k: self.length * k / n), (end, lambda k: self.length * (n - k) / n)):
            if pose is None:
                continue
            for k in range(n + 1):
                for part, over in ((False, join), (True, slow)):
                    w = 1.0 - ease(min(1.0, near(k) / over))
                    if w > 0:
                        mine = {b: v for b, v in frames[k].items() if b.startswith('tail') == part}
                        frames[k].update(blend(mine, {b: v for b, v in pose.items() if b.startswith('tail') == part}, w))
        return write(frames, self.length, self.loop)


def bump(c, name, *d):
    """Adds to a control (a tuple's parts, or one number)."""
    v = c[name]
    c[name] = tuple(a + b for a, b in zip(v, d)) if isinstance(v, (tuple, list)) else v + d[0]


def span(t, a, b, rise=0.15, fall=0.15):
    """1 between a and b, eased up over rise from a and down over fall to b, 0 outside."""
    if t <= a or t >= b:
        return 0.0
    return min(ease((t - a) / rise), ease((b - t) / fall))


REST = {'rotation': (0, 0, 0), 'position': (0, 0, 0), 'scale': (1, 1, 1)}


def near_turn(a, b):
    """The turn b written the way nearest to a (a turn has two sets of angles, and each angle its whole rounds)."""
    best = None
    for r in (b, (b[0] + 180, 180 - b[1], b[2] + 180)):
        r = [x + 360 * round((y - x) / 360) for x, y in zip(r, a)]
        d = sum(abs(x - y) for x, y in zip(r, a))
        if best is None or d < best[0] - 1e-6:
            best = (d, r)
    return best[1]


def blend(p, q, w):
    out = {}
    for b in {**p, **q}:
        out[b] = {}
        for ch in {**p.get(b, {}), **q.get(b, {})}:
            u, v = p.get(b, {}).get(ch, REST[ch]), q.get(b, {}).get(ch, REST[ch])
            if ch == 'rotation':
                v = near_turn(u, v)
            out[b][ch] = [x + (y - x) * w for x, y in zip(u, v)]
    return out


def write(frames, length, loop, slack=(0.12, 0.012, 0.002)):
    """The frames as a GeckoLib clip: turns kept the near way round, and every key left out that the straight line between
    its neighbours already passes (within slack: degrees, px, share), so 24 seconds do not weigh what 24 seconds of keys do."""
    n = len(frames) - 1
    bones = {}
    for b in frames[0]:
        for ch, tol in zip(('rotation', 'position', 'scale'), slack):
            if ch not in frames[0][b]:
                continue
            rows = [list(f[b][ch]) for f in frames]
            if ch == 'rotation':
                rows[0] = near_turn((0, 0, 0), rows[0])
                for k in range(1, n + 1):
                    rows[k] = near_turn(rows[k - 1], rows[k])
            keep = thin(rows, tol)
            if len(keep) == 2 and max(abs(x - y) for x, y in zip(rows[0], rows[n])) < tol:
                if max(abs(x - y) for x, y in zip(rows[0], REST[ch])) < 1e-3:
                    continue                                     # (at rest all through)
                keep = [0]
            bones.setdefault(b, {})[ch] = {f'{length * k / n:.4f}'.rstrip('0').rstrip('.') or '0': [round(x, 3) for x in rows[k]] for k in keep}
    out = {'animation_length': round(length, 4), 'bones': bones}
    if loop:
        out['loop'] = True
    return out


def thin(rows, tol):
    """Which rows to keep so that straight lines between them pass within tol of all the others."""
    keep, stack = {0, len(rows) - 1}, [(0, len(rows) - 1)]
    while stack:
        a, b = stack.pop()
        worst, at = tol, None
        for k in range(a + 1, b):
            f = (k - a) / (b - a)
            d = max(abs(rows[k][i] - (rows[a][i] + (rows[b][i] - rows[a][i]) * f)) for i in range(len(rows[a])))
            if d > worst:
                worst, at = d, k
        if at is not None:
            keep.add(at)
            stack += [(a, at), (at, b)]
    return sorted(keep)
