#!/usr/bin/env python3
"""The run before the lioness catches a gemsbok, as a duet of its own (docs/plans/lioness-hunts.md): `lioness_gemsbok_chase`.

It ends exactly where tools/lioness_gemsbok_duet.py begins, so the two play as one; where the ground has no room for it, the game
can run them both itself (`gallop_hunt`, `duet_lioness_b_flee`: the gallops with the faces of it, loops) and go straight to the catch.
Both run in their own gallops, as fast as the ground goes by under them: made here are the way they take, the lean, the faces, the paw.

    python tools/lioness_gemsbok_chase.py bake          (then: python tools/duets.py write lioness)
"""
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

import hunt_kit as hk  # noqa: E402
import lioness_gemsbok_duet as d  # noqa: E402
from lioness_warthog_duet import env, face_l, hit, wave  # noqa: E402

L, G, S = d.L, d.G, d.S
LEN = 3.2
NAME = "lioness_gemsbok_chase"
STEP = 0.0025
# its way: where it heads (degrees, + left) and how fast (px a second); it breaks off to the right under her paw
HEAD = hk.track({0.0: 30, 1.08: 30, 1.40: -40, 1.98: -40, 2.42: 4, 2.62: 0, LEN: 0})
FAST = hk.track({0.0: 132, 1.0: 138, 1.28: 112, 1.6: 122, 2.2: 138, LEN: d.RUN})
# how far she is behind it on its way (seconds): she gains, she is there, she has shot past, she cuts the corner
GAP = hk.track({0.0: 0.72, 1.12: 0.362, 1.45: 0.436, 1.85: 0.546, 2.35: 0.576, LEN: 47.0 / d.RUN, LEN + 0.5: 47.0 / d.RUN - 0.17})   # (searched for: no pace she could not run)
WIDE = hk.track({0.0: -5, 0.9: 1, 1.30: 9.5, 1.65: 9.7, 2.05: 6.9, 2.5: 2.2, 2.85: 1, LEN: 0})  # and how far out to the left of it (px)
HIT = 1.16                                                           # her paw goes by, a hand behind its tail


def _way():
    """Its place every STEP, worked out backwards from where the catch begins."""
    n = round(LEN / STEP)
    s, m = -0.30 * d.RUN - 42.0, 0.0
    got = {n: (s, m)}
    for k in range(n - 1, -round(1.0 / STEP) - 1, -1):
        t = max(0.0, (k + 0.5) * STEP)
        w = d.way(HEAD(t))
        s, m = s - w[0] * FAST(t) * STEP, m - w[2] * FAST(t) * STEP
        got[k] = (s, m)
    return got


WAY = _way()


def on_way(t):
    x = min(max(t / STEP, min(WAY)), max(WAY) - 1e-6)
    k = int(x // 1)
    a, b = WAY[k], WAY[min(k + 1, max(WAY))]
    return [p + (q - p) * (x - k) for p, q in zip(a, b)]


def hers(t):
    u = t - GAP(t)
    r = 0.10                                                         # (a corner cut: the middle of a stretch of its way)
    a = [sum(on_way(u + r * k / 3)[i] for k in range(-3, 4)) / 7 for i in range(2)]
    w = d.way(HEAD(max(0.0, min(LEN, u))) + 90)
    out = WIDE(t)
    return a[0] + w[0] * out, a[1] + w[2] * out


def tangent(at, t):
    a, b = at(max(-0.02, t - 0.02)), at(min(LEN, t + 0.02))
    return hk.math.degrees(hk.math.atan2(b[1] - a[1], b[0] - a[0])), hk.math.dist(a, b) / (min(LEN, t + 0.02) - max(-0.02, t - 0.02))


def paces(at, own, length):
    """How far through its gallop it is, every 1/200 s: as fast as it goes, and at a whole stride at both ends."""
    ph, x = [0.0], 0.0
    for k in range(round(LEN * 200)):
        x += tangent(at, (k + 0.5) / 200)[1] / own / 200
        ph.append(x)
    whole = max(1, round(x / length)) * length
    return [p * whole / x for p in ph], whole / x


PH_G, K_G = paces(on_way, 96.0, 0.64)
PH_L, K_L = paces(hers, 95.0, 0.60)


def hunting(p, jaw=10.0):
    face_l(p, jaw, 0.9, 0.2, 1, 1.15)


def fleeing(p, beat=0.0):
    d.face_g(p, (62, 62), jaw=9 + 4 * beat, eye=1.3)


def run_l(ph):
    p = hk.clip_pose(L.anims, "gallop", ph)
    p.pop("root", None)
    hunting(p, 10 + 5 * hk.math.sin(2 * hk.math.pi * ph / 0.6))
    return p


def run_g(ph):
    p = hk.clip_pose(G.anims, "animation.gemsbok.gallop", ph)
    p.pop("root", None)
    fleeing(p, hk.math.sin(2 * hk.math.pi * ph / 0.64))
    return p


def lean(at, t, k):
    """Into the bend: degrees, + onto its left side."""
    a, b = tangent(at, max(0.0, t - 0.06))[0], tangent(at, min(LEN, t + 0.06))[0]
    return k * (b - a) / 0.12 * env(t, 0.0, 0.2, LEN - 0.25, LEN)


def at_g(t):
    p = run_g(PH_G[round(t * 200)])
    yaw = tangent(on_way, t)[0]
    r = max(-13.0, min(13.0, lean(on_way, t, 0.07)))
    hk.add(p, "body", rotation=[0, 0, r])
    back = env(t, 0.42, 0.56, 0.86, 1.0) + 0.7 * env(t, 1.92, 2.04, 2.22, 2.36)       # it looks for her, over the shoulder she is at
    hk.add(p, "neck_base", rotation=[-4 * back, 13 * back, 0])
    hk.add(p, "neck_mid", rotation=[0, 17 * back, 0])
    hk.add(p, "head", rotation=[0, 24 * back, -r])
    tuck = hit(t, HIT - 0.10, 0.07, 0.16)                            # the rump goes under and away from the paw
    hk.add(p, "hips", rotation=[-9 * tuck, -9 * tuck, 0])
    hk.add(p, "neck_base", rotation=[-9 * tuck, -12 * tuck, 0])
    hk.add(p, "tail_base", rotation=[34 * tuck, 0, -26 * tuck])
    s, n = on_way(t)
    return p, S.place(s, n, yaw)


def at_l(t):
    p = run_l(PH_L[round(t * 200)])
    yaw = tangent(hers, t)[0]
    r = max(-15.0, min(15.0, lean(hers, t, 0.085)))
    low = env(t, 0.0, 0.3, 2.9, LEN)
    hk.add(p, "body", rotation=[0, 0, r])
    g, me = on_way(t), hers(t)
    look = hk.near_deg([hk.math.degrees(hk.math.atan2(g[1] - me[1], g[0] - me[0]))], [yaw])[0] - yaw       # her eyes never leave it
    look = max(-55.0, min(55.0, look)) * low
    hk.add(p, "chest", rotation=[0, 0.15 * look, 0])
    hk.add(p, "neck", rotation=[3 * low, 0.40 * look, 0])
    hk.add(p, "head", rotation=[-3 * low, 0.35 * look, -0.8 * r])
    w = env(t, HIT - 0.24, HIT - 0.12, HIT + 0.09, HIT + 0.27)       # the paw: back beside her ear, out, and across
    k = hk.ss(HIT - 0.10, HIT + 0.03, t)
    for b, v in zip(L.seg["fl"], ((-92 - 14 * k, 0, 56 - 100 * k), (-50 + 44 * k, 0, 0), (36 - 44 * k, 0, 0))):
        had = p.setdefault(b, {}).setdefault("rotation", [0.0] * 3)
        p[b]["rotation"] = [x + w * (y - x) for x, y in zip(had, v)]
    hk.add(p, "chest", rotation=[-13 * w, (10 - 28 * hk.ss(HIT, HIT + 0.14, t)) * w, 0])
    miss = hit(t, HIT + 0.01, 0.07, 0.24)                            # nothing there: her own blow pulls her shoulder down and round
    hk.add(p, "body", rotation=[-6 * miss, 0, -13 * miss], position=[0, -1.4 * miss, 0])
    hk.add(p, "jaw", rotation=[20 * w, 0, 0])
    for i, m in enumerate((10, 12, 14, 16, 18)):                     # her tail goes the other way than she does
        late = max(0.0, t - 0.04 * i)
        hk.add(p, f"tail_{i + 1}", rotation=[0, -m / 14 * max(-16.0, min(16.0, lean(hers, late, 0.10))) * env(t, 0.0, 0.2, LEN - 0.25, LEN), 0])
    s, n = me
    return p, S.place(s, n, yaw)


def grounded(act, got):
    """Lifted till no foot is in the ground."""
    p, pl = got
    low = min(c[1] for bx in act.boxes(p, pl) for c in bx[1])
    if low < -0.35:
        hk.add(p, "body", position=[0.0, (-0.35 - low) / act.size, 0.0])
    return p, pl


def middle():
    ps = [f(k / 20) for k in range(round(LEN * 20) + 1) for f in (on_way, hers)]
    return S((min(p[0] for p in ps) + max(p[0] for p in ps)) / 2, 0, (min(p[1] for p in ps) + max(p[1] for p in ps)) / 2)


def loop(act, key, name, own, length, face):
    """The gallop as it is, with the face of the hunt."""
    f = hk.ASSETS / f"animations/entity/{act.name}.animation.json"
    raw = f.read_text(encoding="utf-8")
    data = hk.json.loads(raw)
    rate = 40
    n = round(length * rate)
    fr = [face(length * k / n) for k in range(n + 1)]
    for p in fr:
        p["root"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
    made = hk.thin(hk.bake(length, fr, lambda t: [0.0, 0.0, 0.0], n / length))
    data["animations"][name] = {"loop": True, "animation_length": length, "bones": made["bones"]}
    hk.write_as(f, raw, data)
    hk.own_pace(act, name)


def bake():
    m, rate, n = middle(), 40, round(LEN * 40)
    clips, reach = [], 0.0
    for act, f in ((L, at_l), (G, at_g)):
        fr, ways, yaw = [], [], None
        for k in range(n + 1):
            p, pl = grounded(act, f(k / rate))
            reach = max(reach, max(hk.math.hypot(c[0] - m[0], c[2] - m[2]) for bx in act.boxes(p, pl) for c in bx[1]))
            yaw = hk.near_deg([pl[2]], [pl[2] if yaw is None else yaw])[0]
            ways.append([pl[0] - m[0], pl[1] - m[2], yaw])
            p["root"] = {"rotation": [0.0] * 3, "position": [0.0] * 3}
            fr.append(p)
        clips.append(hk.thin(hk.bake(LEN, fr, lambda t: ways[min(n, round(t * rate))], rate)))
    loop(L, "gallop", "gallop_hunt", 95.0, 0.60, run_l)
    loop(G, "animation.gemsbok.gallop", "duet_lioness_b_flee", 96.0, 0.64, run_g)
    spec = {"about": "The lioness runs a gemsbok down: she gains, her paw goes by behind its tail, it breaks off to the right and she shoots past, cuts the corner and has it again. Ends where "
                     "lioness_gemsbok_pulldown begins. Made by tools/lioness_gemsbok_chase.py.",
            "partner": "gemsbok", "clip_a": "duet_gemsbok_chase_a", "clip_b": "duet_lioness_chase_b", "size_a": d.SIZE, "size_b": 1.0, "arena_radius": float(hk.math.ceil(reach + 1)),
            "ground": "bodies", "water_ok": False, "entry_clip_a": "gallop_hunt", "entry_clip_b": "duet_lioness_b_flee", "exit_clip_a": "gallop_hunt", "exit_clip_b": "duet_lioness_b_flee",
            "soft_bones": ["leg_fl_2", "leg_fr_2", "jaw", "nose", "ear_left", "ear_right", "ear_l", "ear_r", "tail_mid", "tail_tip"],
            "beats": [{"t": 0.45, "name": "it looks for her", "kind": "event"}, {"t": round(HIT * 20) / 20, "name": "her paw goes by", "kind": "event"},
                      {"t": 1.55, "name": "she shoots past", "kind": "event"}]}
    hk.write_duet(L, G, NAME, *clips, spec, "The lioness's hunts, both animals in one stage (docs/plans/lioness-hunts.md).")
    print("reach", round(reach, 1), "strides at", round(K_L, 3), round(K_G, 3), "of the ground's pace; her nearest", min((round(hk.math.dist(on_way(k / 40), hers(k / 40)), 1), k / 40) for k in range(n + 1)))


if __name__ == "__main__":
    if sys.argv[1:] == ["bake"]:
        bake()
    else:
        for k in range(0, 33, 2):
            t = k / 10
            print(t, [round(x) for x in (*on_way(t), *tangent(on_way, t), *hers(t), *tangent(hers, t))])
        print(K_L, K_G, S.of(middle()))
