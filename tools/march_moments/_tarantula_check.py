"""What eyes miss (python tools/fight_tarantula.py check [shots]): bodies in each other, feet that slide on the ground, joints that jump from one picture to the next, who is under the ground,
feet the legs cannot reach. Every shot at 10 moments a second (two pictures a sixtieth apart each time). It tells the worst of each kind; whether one sees it, eyes decide."""
import math
from concurrent.futures import ProcessPoolExecutor

import _tarantula as tk
import coat_film as cf
import driver_ants as da
import driver_ants_walks as ws

CORE = ('head', 'thorax', 'gaster_front', 'gaster_back')


def solid(a):
    """The boxes that count: [(bone, number of the bone, eight corners in the model)]"""
    if isinstance(a, tk.Thing):
        return []
    out = []
    for i, b in enumerate(a.data()['bones']):
        n = b['name']
        if isinstance(a, da.Ant) and n not in CORE:
            continue
        L = sorted(b['cubes'], key=lambda q: -math.dist(q['c'][0], q['c'][4]) * math.dist(q['c'][0], q['c'][2]) * math.dist(q['c'][0], q['c'][1]))
        out += [(n, i, q['c']) for q in L[:1 if isinstance(a, da.Ant) else 3] if min(math.dist(q['c'][0], q['c'][k]) for k in (1, 2, 4)) > .3]
    return out


def put(a, pose, S):
    M, out = a.matrices(pose), []
    for n, i, c in S:
        m = M[i]
        if not m or m[10] < -300:
            continue
        pts = [[m[j] * q[0] + m[3 + j] * q[1] + m[6 + j] * q[2] + m[9 + j] for j in range(3)] for q in c]
        out.append((n, pts, [min(p[j] for p in pts) for j in range(3)], [max(p[j] for p in pts) for j in range(3)]))
    return out


def one(job):
    name, start = job
    import fight_tarantula as ft
    s = ft.shots([name])[0]
    a = ft.act(s['act'])
    if hasattr(a, 'open'):
        a.open(name)
    a.pose_at(s['t0'])
    for i in range(round(s['seconds'] * 2) + 1):    # (some come in later)
        a.pose_at(s['t0'] + i / 2)
    S = {x.label: solid(x) for x in a.actors}
    by = {x.label: x for x in a.actors}
    deep, slide, jump, low, miss = {}, {}, {}, {}, {}
    n = round(s['seconds'] * 10)
    for i in range(start, n, 2):
        two = []
        for t in (i / 10, i / 10 + 1 / 60):
            P = a.pose_at(s['t0'] + t * s.get('rate', 1))
            feet, places = {}, {}
            for l, p in P.items():
                x = by[l]
                if isinstance(x, tk.Bug):
                    q = tk._wo((x.at[0], x.lift, x.at[1]))
                    places[l] = q
                    for k in da.LEGS:
                        f = tk._wo(x.world(f'leg_{da.SIDE[k[0]]}{k[1]}_foot', x.tip[k], p))
                        feet[l, k] = (f[0], f[1] - x.sole * x.u, f[2])
                    if x.missed and max(abs(v) for v in x.missed.values()) > .5:
                        miss[l] = (round(t, 2), dict(x.missed))
                elif type(x) is tk.Spider:
                    keep = x.now
                    x.set(p)
                    for k in tk.LEGS:
                        f = x.tip(k)
                        feet[l, k] = (f[0], f[1] - .011, f[2])
                    x.set(keep)
                    if x.missed:
                        miss[l] = (round(t, 2), dict(x.missed))
            two.append((P, feet, places))
            if len(two) == 1:
                bx = {l: put(by[l], p, S[l]) for l, p in P.items()}
                for l, L in bx.items():
                    y = min((b[2][1] for b in L), default=9) / tk.PB
                    if y < min(-.004, low.get(l, (0,))[0]):
                        low[l] = (round(y, 3), round(t, 2))
                ls = [l for l in bx if bx[l]]
                hull = {l: ([min(b[2][j] for b in bx[l]) for j in range(3)], [max(b[3][j] for b in bx[l]) for j in range(3)]) for l in ls}
                for u, l in enumerate(ls):
                    for m in ls[:u]:
                        if any(hull[l][0][j] >= hull[m][1][j] or hull[m][0][j] >= hull[l][1][j] for j in range(3)):
                            continue
                        for bn, bp, b0, b1 in bx[l]:
                            for cn, cp, c0, c1 in bx[m]:
                                if all(b0[j] < c1[j] and c0[j] < b1[j] for j in range(3)):
                                    d = ws.deep(bp, cp) / tk.PB
                                    if d > max(.006, deep.get((l, m), (0,))[0]):
                                        deep[l, m] = (round(d, 3), bn, cn, round(t, 2))
        (P, F, W), (Q, G, V) = two
        for k, f in F.items():
            g = G.get(k)
            if g and f[1] < .003 and g[1] < .003 and math.dist(f, g) > max(.0015, slide.get(k, (0,))[0]):
                slide[k] = (round(math.dist(f, g), 4), round(i / 10, 2))
        for l, p in P.items():
            if l not in Q:
                continue
            if l in W and math.dist(W[l], V[l]) > max(.09, jump.get((l, 'place'), (0,))[0]):
                jump[l, 'place'] = (round(math.dist(W[l], V[l]), 3), round(i / 10, 2))
            x, y = cf.as_lab(p), cf.as_lab(Q[l])
            for b in x:
                if b in y and b != 'body':
                    A, B = da.rot(x[b][0]), da.rot(y[b][0])
                    c = (sum(A[r][q] * B[r][q] for r in range(3) for q in range(3)) - 1) / 2
                    d = math.degrees(math.acos(max(-1, min(1, c))))
                    if d > max(32, jump.get((l, b), (0,))[0]):
                        jump[l, b] = (round(d), round(i / 10, 2))
    return name, deep, slide, jump, low, miss


def check(shots, act):
    jobs = [(s['name'], k) for s in shots for k in (0, 1)]
    got = {}
    with ProcessPoolExecutor(min(6, len(jobs))) as ex:
        for name, *R in ex.map(one, jobs):
            for d, e in zip(got.setdefault(name, [{} for _ in R]), R):
                for k, v in e.items():
                    if k not in d or isinstance(v[0], (int, float)) and abs(v[0]) > abs(d[k][0]):
                        d[k] = v
    for s in shots:
        deep, slide, jump, low, miss = got[s['name']]
        print(f"== {s['name']} (seconds since the shot began)")
        for word, d, m in (('in each other, blocks', deep, 14), ('a foot on the ground slides, blocks a picture', slide, 8), ('jumps, degrees or blocks a picture', jump, 8), ('under the ground, blocks', low, 8), ('a leg cannot reach', miss, 8)):
            L = sorted(d.items(), key=lambda kv: -abs(kv[1][0]) if isinstance(kv[1][0], (int, float)) else 0)
            print(f'  {word}:', 'none' if not L else f'{len(L)}  ' + '; '.join(f"{'/'.join(k) if isinstance(k, tuple) else k} {v}" for k, v in L[:m]))
