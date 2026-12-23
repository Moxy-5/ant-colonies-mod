"""From key poses to one flowing chase, for tools/cheetah_hare_duet.py (2026-12-22): it stands on tools/cheetah_hare_kit.py (poses)
and tools/hunt_kit.py (Score, Feet, stage). No story in it.

    part = Part(actor, length, keys, runs, feet, tail=..., layers=[...])
      keys   {t: (pose, place)}         acted key poses; between them the trunk flows as a body in space, each joint on its own
      runs   [(t0, t1, path, u0, {...})]   from t0 to t1 it gallops along path(t) -> (x, z, heading): the stride's phase follows the
             ground it covers, every foot stands still where it lands. {'rate': stretch of the stride, 'lean', 'curve', 'low':
             tracks, 'fade_in', 'fade_out': seconds blended with the acted poses}
      feet   {tag: [(t0, t1, (x, z)[, {toe, yaw, lift}]), ...]}   where a foot stands while it is acted (runs add their own)
      tail   {t: (yaw, curl, lift, rise)}   each piece plays it a little later than the one before it: it whips
      lag    {bone's name start: seconds}   how much later than the trunk a part plays its keys
      layers fn(t, pose, place)  added last but the feet: a breath, a shake, a gaze, a jaw
    part.at(t) -> (pose, place)
"""
import math
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import cheetah_hare_kit as ck  # noqa: E402
import hunt_kit as hk  # noqa: E402
import motion_kit as mk  # noqa: E402
from hunt_kit import clamp, ss  # noqa: E402,F401
from model_parts import vlen, vsub  # noqa: E402,F401

STRIDE = {"cheetah": 0.58 * 87.644 * 0.9, "scrub_hare": 0.6 * 64.0}      # px of ground a stride covers at the clip's own pace


class Way:
    """A track over the ground through points {t: (x, z)}: smooth, with its own heading (the way it moves), or a heading given."""

    def __init__(self, pts, turn=None):
        self.p = hk.track({t: v[:2] for t, v in pts.items()})
        self.t0, self.t1 = min(pts), max(pts)
        self.turn = hk.track(turn) if turn else None

    def __call__(self, t):
        x, z = self.p(t)
        if self.turn:
            return (x, z, self.turn(t))
        a, b = self.p(max(self.t0, t - 0.03)), self.p(min(self.t1, t + 0.03))
        return (x, z, ck.heading([b[0] - a[0], 0.0, b[1] - a[1]]))


def bezier(pts, speed):
    """A way through points along a smooth curve at a speed: pts [(x, z), ...], speed {share of the way: px a second}. Returns
    (fn(t) -> (x, z, heading), how long it takes)."""
    n = len(pts)
    fine = []
    for i in range(n - 1):
        p0, p1, p2, p3 = pts[max(0, i - 1)], pts[i], pts[i + 1], pts[min(n - 1, i + 2)]
        for k in range(40):
            u = k / 40
            fine.append(tuple(0.5 * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u ** 3)
                              for a, b, c, d in zip(p0, p1, p2, p3)))
    fine.append(tuple(pts[-1]))
    s = [0.0]
    for a, b in zip(fine, fine[1:]):
        s.append(s[-1] + math.dist(a, b))
    v = hk.track({k * s[-1]: x for k, x in speed.items()})
    t = [0.0]
    for a, b in zip(s, s[1:]):
        t.append(t[-1] + (b - a) / v((a + b) / 2))

    def at(q):
        q = clamp(q, 0.0, t[-1])
        i = min(len(t) - 2, max(0, next((k for k, x in enumerate(t) if x > q), len(t) - 1) - 1))
        f = (q - t[i]) / max(1e-9, t[i + 1] - t[i])
        x, z = (a + (b - a) * f for a, b in zip(fine[i], fine[i + 1]))
        a, b = fine[max(0, i - 2)], fine[min(len(fine) - 1, i + 3)]
        return (x, z, ck.heading([b[0] - a[0], 0.0, b[1] - a[1]]))
    return at, t[-1]


class Run:
    def __init__(self, actor, t0, t1, path, u0=0.0, rate=1.0, lean=0.0, curve=0.0, low=0.0, fade_in=0.0, fade_out=0.0, phase=None):
        self.given = phase                                       # (phase(t): the stride played by time, not by the ground covered)
        self.a, self.t0, self.t1, self.path = actor, t0, t1, path
        self.lean, self.curve, self.low = (v if callable(v) else (lambda t, v=v: v) for v in (lean, curve, low))
        self.fade_in, self.fade_out = fade_in, fade_out
        n = max(2, round((t1 - t0) * 240))
        self.h = (t1 - t0) / n
        s, self.u = 0.0, [u0]
        for k in range(n):
            a, b = path(t0 + k * self.h), path(t0 + (k + 1) * self.h)
            s += math.dist(a[:2], b[:2])
            self.u.append(u0 + s / (STRIDE[actor.name] * rate))

    def phase(self, t):
        if self.given:
            return self.given(clamp(t, self.t0, self.t1))
        x = clamp((t - self.t0) / self.h, 0.0, len(self.u) - 1.001)
        i = int(x)
        return self.u[i] + (self.u[i + 1] - self.u[i]) * (x - i)

    def weight(self, t):
        w = 1.0
        if self.fade_in:
            w *= ss(self.t0, self.t0 + self.fade_in, t)
        if self.fade_out:
            w *= 1.0 - ss(self.t1 - self.fade_out, self.t1, t)
        return w if self.t0 - 1e-9 <= t <= self.t1 + 1e-9 else 0.0

    def pose(self, t, place):
        return self.a.run(place, self.phase(t) % 1.0, lean=self.lean(t), curve=self.curve(t), low=self.low(t))

    def stances(self, near=0.45):
        """{tag: [(from, to, (x, z))]}: when each foot is on the ground in this run and the spot it stands on."""
        out = {t: [] for t in self.a.seg}
        ts = [self.t0 + k * 0.0125 for k in range(int((self.t1 - self.t0) / 0.0125) + 1)]
        rows = []
        for t in ts:
            pl = tuple(self.path(t))
            flat = self.a.run(pl, self.phase(t) % 1.0, low=self.low(t))
            real = self.pose(t, pl)
            rows.append({g: (self.a.point(flat, pl, self.a.seg[g][-1])[1], self.a.point(real, pl, self.a.seg[g][-1])) for g in out})
        for g in out:
            base = self.a.home[g][1] * self.a.size
            on, k = [r[g][0] < base + near for r in rows], 0
            while k < len(ts):
                if on[k]:
                    j = k
                    while j + 1 < len(ts) and on[j + 1]:
                        j += 1
                    if j - k >= 2:
                        m = rows[(k + j) // 2][g][1]
                        out[g].append((ts[k], ts[j], (m[0], m[2])))
                    k = j
                k += 1
        return out


class Part:
    def __init__(self, actor, length, keys, runs=(), feet=None, tail=None, lag=None, layers=(), path=None, tail_from=None, whip=0.035, pick=0.0):
        self.pick = pick                                          # how high a running foot is picked up as it leaves its spot and comes to the next
        self.a, self.length, self.runs, self.layers = actor, length, list(runs), list(layers)
        self.score = hk.Score(actor, keys, path or {t: k[1] for t, k in keys.items()}, lag) if keys else None
        self.tail_line, self.whip = hk.track(tail) if tail else None, whip
        self.tail_from = hk.track(tail_from) if tail_from else None
        rows = {t: [] for t in actor.seg}
        for r in self.runs:
            for tag, st in r.stances().items():
                rows[tag] += [(a, b, "ground", (x, 0.0, z), {"level": 0.0, "run": True}) for a, b, (x, z) in st
                              if r.weight((a + b) / 2) > 0.6]
        if pick:                                                  # two landings of one foot in one stride are one: the foot stays where it stood longest
            for tag, rs in rows.items():
                one = []
                for q in sorted(rs, key=lambda x: x[0]):
                    if one and q[0] - one[-1][1] < 0.06:
                        o = one[-1]
                        n, m = o[1] - o[0], q[1] - q[0]
                        at = tuple((u * n + v * m) / max(1e-6, n + m) for u, v in zip(o[3], q[3]))
                        one[-1] = (o[0], q[1], "ground", at, o[4])
                    else:
                        one.append(q)
                rows[tag] = one
        for tag, st in (feet or {}).items():
            for s in st:
                a, b, at = s[:3]
                rows[tag].append((a, b, "ground", (at[0], at[2] if len(at) > 2 else 0.0, at[1]), dict(s[3]) if len(s) > 3 else {}))
        self.rows = {t: self.woven(sorted(r, key=lambda x: x[0])) for t, r in rows.items()}
        self.notes = []

    def woven(self, rows, go=0.075):
        """The feet's spots with the free swings between them written in. A step with "step" True goes straight over to it."""
        out = [(-9.0, -8.9, "free")]
        for r in rows:
            last = out[-1]
            if last[2] == "ground" and r[4].get("step"):
                out.append(r)
                continue
            a = last[1] + (go if last[2] == "ground" else 0.0)
            b = r[0] - r[4].get("come", go)
            if last[2] == "ground":
                a = last[1] + last[4].get("go", go)
            if b < a:
                a = b = (last[1] + r[0]) / 2
            out += [(a, b, "free"), r]
        last = out[-1]
        out.append((last[1] + go, 99.0, "free"))
        return out

    def place(self, t):
        for r in self.runs:
            if r.t0 - 1e-9 <= t <= r.t1 + 1e-9:
                w = r.weight(t)
                a = tuple(r.path(t))
                if w >= 1.0 or self.score is None:
                    return a
                b = self.score.place(t)
                return tuple(x + (y - x) * w for x, y in zip(b, (a[0], a[1], b[2] + (a[2] - b[2] + 180.0) % 360.0 - 180.0)))
        return self.score.place(t)

    def at(self, t):
        pl = tuple(hk.stage_line(self.place, t)) if t < self.length - 1e-6 else tuple(self.place(self.length))
        run = next((r for r in self.runs if r.t0 - 1e-9 <= t <= r.t1 + 1e-9), None)
        w = run.weight(t) if run else 0.0
        if w >= 1.0:
            p = run.pose(t, pl)
        elif w <= 0.0:
            p = self.score.pose(t, pl)
        else:
            p = hk.mix(self.score.pose(t, pl), run.pose(t, pl), w)
        for fn in self.layers:
            fn(t, p, pl)
        if self.tail_line:
            self.lash(t, p, pl)
        if self.pick and w > 0.0:                                 # leaning into a turn, a swinging foot still clears the ground as it does upright
            flat = self.a.run(pl, run.phase(t) % 1.0, low=run.low(t))
            for tag, seg in self.a.seg.items():
                y, q = self.a.point(flat, pl, seg[-1])[1], self.a.point(p, pl, seg[-1])
                if q[1] < y - 0.05:
                    self.a.steer(p, pl, tag, [q[0], q[1] + (y - q[1]) * w, q[2]], rounds=8)
        self.stand(t, p, pl)
        if self.pick and w > 0.0:
            self.swing(t, p, pl, w * mk.ease(clamp(t / 0.2)))
        return p, pl

    def swing(self, t, p, pl, w):
        """A running foot on its way from one spot to the next is carried over the ground, not along it (the hare's own run skims)."""
        for tag, rows in self.rows.items():
            on = [r for r in rows if r[2] == "ground"]
            a = max((r[1] for r in on if r[1] <= t), default=t - 0.12)
            b = min((r[0] for r in on if r[0] >= t), default=t + 0.12)
            if any(r[0] <= t <= r[1] for r in on):
                continue
            up = 0.6 * self.pick * min(1.0, 2.2 * math.sin(math.pi * (t - a) / max(1e-6, b - a))) * w
            foot = self.a.seg[tag][-1]
            for _ in range(3):
                y = self.a.low(p, pl, [foot])[0]
                if y > up - 0.05:
                    break
                q = self.a.point(p, pl, foot)
                self.a.steer(p, pl, tag, [q[0], q[1] + up - y, q[2]], rounds=8)

    def lash(self, t, p, pl):
        a = self.a
        if not a.cat:
            a.tail(p, pl, *self.tail_line(t))
            return
        b = a.way(p, pl, "hips", [0.0, 0.0, 1.0])
        ends = [a.piv[f"tail_{i}"] for i in range(2, 7)] + [[0.0, 4.9, 29.4]]
        for i in range(6):
            q = max(0.0, t - self.whip * i)
            yaw, curl, lift, rise = self.tail_line(q)
            back = self.tail_from(q) if self.tail_from else (ck.heading(b) if math.hypot(b[0], b[2]) > 0.3 else pl[2] + 180.0)
            bone = f"tail_{i + 1}"
            o = a.point(p, pl, bone)
            n = vlen(vsub(ends[i], a.piv[bone])) * a.size
            floor = math.degrees(math.asin(clamp(((1.25 - 0.05 * i) * a.size - o[1]) / n, -1.0, 1.0)))
            e = max(floor, clamp(lift + rise * i, -85.0, 88.0))
            a.aim(p, pl, bone, ck.unit(vsub(ends[i], a.piv[bone])), ck.way(back - yaw - curl * i, e))

    def stand(self, t, p, pl):
        """Every foot that stands, on its spot."""
        for tag, rows in self.rows.items():
            i = 0
            while i + 1 < len(rows) and t >= rows[i + 1][0]:
                i += 1
            here, nxt = rows[i], rows[i + 1] if i + 1 < len(rows) else None
            home = self.a.home[tag][1] * self.a.size

            def spot(r):
                x, y, z = r[3]
                return [x, home + y, z]
            if t <= here[1] or nxt is None:
                if here[2] == "ground":
                    self.set(t, p, pl, tag, spot(here), here[4], 1.0)
                continue
            w = clamp((t - here[1]) / max(1e-6, nxt[0] - here[1]))
            e = mk.ease(w)
            if here[2] == "ground" and nxt[2] == "ground":
                o = nxt[4]
                at = [x + (y - x) * e for x, y in zip(spot(here), spot(nxt))]
                at[1] += o.get("lift", 2.0) * math.sin(math.pi * w)
                self.set(t, p, pl, tag, at, {**o, "toe": o.get("toe", 0.0) + 40.0 * math.sin(math.pi * w)}, 1.0)
            elif here[2] == "ground":
                self.set(t, p, pl, tag, spot(here), here[4], 1.0 - e)
            elif nxt[2] == "ground":
                self.set(t, p, pl, tag, spot(nxt), nxt[4], e)

    def set(self, t, p, pl, tag, at, o, w):
        a = self.a
        want = at
        free = a.point(p, pl, a.seg[tag][-1])
        if w < 1.0:
            want = [x + (y - x) * w for x, y in zip(free, at)]
            if o.get("run"):
                want[1] += self.pick * 4.0 * w * (1.0 - w)
        if o.get("run"):
            m = a.steer(p, pl, tag, want, rounds=8)
        else:
            m = a.steer(p, pl, tag, want, level=clamp(2.0 * w - 1.0) * o.get("level", 1.0), toe=-o.get("toe", 0.0), yaw=o.get("yaw", 0.0), rounds=8)
        if m > 0.6 and w >= 1.0:
            self.notes.append((round(t, 3), tag, round(m, 1)))


def rooted(actor, frames, root_at):
    """The poses with part of the trunk's turn given back to the root, as the game's own clips have it, so the joins to them are
    clean: root_at(k) -> {"rotation", "position"} of the root at frame k."""
    from model_parts import euler, mat_mul, mat_vec, rot, transpose, vadd
    piv, T, last = actor.piv[actor.TRUNK], actor.TRUNK, None
    for k, p in enumerate(frames):
        r = root_at(k)
        R, at = euler(r["rotation"]), r["position"]
        tp = p[T]
        where = vadd(piv, tp.get("position", [0.0] * 3))
        turn = list(rot(mat_mul(transpose(R), euler(tp.get("rotation", [0.0] * 3)))))
        turn = hk.nearest_turn(turn, last or [0.0] * 3)
        last = turn
        p[T] = {"rotation": turn, "position": vsub(mat_vec(transpose(R), vsub(where, at)), piv)}
        p["root"] = {"rotation": list(r["rotation"]), "position": list(at)}
    return frames


def root_line(first, last, n, rate, out=0.8, back=0.5):
    """The root of the clip it comes from, let go over `out` seconds; the root of the clip it ends in, taken on over the last `back`."""
    zero = [0.0] * 3

    def at(k):
        t, T = k / rate, n / rate
        a, b = 1.0 - ss(0.0, out, t), ss(T - back, T, t)
        f, g = first(t), last
        return {ch: [a * x + b * y for x, y in zip(f.get(ch, zero), g.get(ch, zero))] for ch in ("rotation", "position")}
    return at


if __name__ == "__main__":
    import hunt_film as hf
    C, H = ck.Cat(), ck.Hare()
    out = sys.argv[1] if len(sys.argv) > 1 else "motion.png"
    path, T = bezier([(0, 80), (0, 30), (4, -10), (30, -25), (52, 0)], {0: 79, 0.5: 60, 0.75: 40, 1: 60})
    lean = hk.track({0: 0, 0.7: 4, 1.2: 32, 1.6: 26, T: 8})
    r = Part(C, T, {}, [Run(C, 0, T, path, lean=lean, curve=lambda t: lean(t) * 0.7)], tail={0: (0, 0, -20, 4), 0.8: (0, 0, 0, 6), 1.2: (-60, -10, 15, 8), T: (0, 0, 0, 4)})
    ts = [T * k / 11 for k in range(12)]
    hf.stills([hf.Actor("cheetah", lambda t: C.boxes(*r.at(t)))], ts, out, cams=("side", "three", "top"), follow="each", half=26)
    slip = {}
    for tag, rows in r.rows.items():
        for a, b, *_ in [x for x in rows if x[2] == "ground"]:
            ps = [C.point(*r.at(a + (b - a) * k / 6), C.seg[tag][-1]) for k in range(7)]
            slip.setdefault(tag, []).append(round(max(math.dist(p[::2], ps[0][::2]) for p in ps), 2))
    print(T, slip, r.notes[:5])
