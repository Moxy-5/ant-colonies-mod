"""The badger's raid clips tried on surveyed trees (docs/plans/honey-badger-hive-raid.md, step 3).

The raids (tools/badger_raid.py) are made once each on a plain standard shape. Here they are laid beside the real combs of
the trees the survey kept (step 0's samples), the way the game will have to: the same clip, nothing made again. Only

  - where he stands is chosen: the spot and heading, of those near the comb, where his paws find wood and the comb hangs
    nearest to where the clip has it (and for raid A which of its three heights it is),
  - each paw takes hold of the real wood under the place the clip holds it (looked for a little way round that place),
  - the claws go to the comb as it hangs there (the same place on the comb, however the limb under him slopes),
  - and a comb on his other side is raided by the clip mirrored (here the tree is mirrored instead: the same thing).

Then every tick is checked as the clips are. The comb is drawn full grown, and turned so the raided one's missing corner is
the one nearest him.

    python tools/badger_raid_real.py [--trees 0,1,8]     the kept raids (tools/badger_raid_keys.json) on these trees
"""
import copy
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import badger_act as A
import badger_clips as K
import badger_lay as Y
import badger_raid_shape as R
from badger_clips import LEGS, P, PX, TAGS, dot, mat_mul, mat_vec, sc, transpose, unit, vadd, vlen, vsub

REACH = (2.9, 2.6, 1.9)      # the wood kept round the comb (blocks: to the sides, down, up)
LOWS = (0, 4, 8)
WAYS = {(1, 0): "east", (-1, 0): "west", (0, 1): "south", (0, -1): "north"}


def merged(cells):
    """Quarter blocks as few boxes [x0, y0, z0, x1, y1, z1] (quarters)."""
    left = set(cells)
    out = []
    for c in sorted(cells):
        if c not in left:
            continue
        x, y, z = c
        x1 = x
        while (x1 + 1, y, z) in left:
            x1 += 1
        z1 = z
        while all((i, y, z1 + 1) in left for i in range(x, x1 + 1)):
            z1 += 1
        y1 = y
        while all((i, y1 + 1, k) in left for i in range(x, x1 + 1) for k in range(z, z1 + 1)):
            y1 += 1
        left -= {(i, j, k) for i in range(x, x1 + 1) for j in range(y, y1 + 1) for k in range(z, z1 + 1)}
        out.append([x, y, z, x1 + 1, y1 + 1, z1 + 1])
    return out


class Real(R.Shape):
    """A surveyed tree's wood round its comb as boxes (mirrored across the comb's middle if asked), with its comb."""

    def __init__(self, n, t, mirror=False):
        tree = P.Tree(t)
        x, y, z = t["comb"][0], t["comb"][1], t["comb"][2]
        mid = [(x + 0.5) * 4, (y + 0.5) * 4, (z + 0.5) * 4]
        near = [range(math.floor(m - lo * 4), math.ceil(m + hi * 4)) for m, lo, hi in
                zip(mid, (REACH[0], REACH[1], REACH[0]), (REACH[0], REACH[2], REACH[0]))]
        cells = [(i, j, k) for i in near[0] for j in near[1] for k in near[2] if j >= 0 and tree.wood(i, j, k)]
        if mirror:
            cells = [(8 * x + 3 - i, j, k) for i, j, k in cells]
        boxes = [([(b[a] + b[a + 3]) / 8 for a in range(3)], [[1, 0, 0], [0, 1, 0], [0, 0, 1]],
                  [(b[a + 3] - b[a]) / 8 for a in range(3)]) for b in merged(cells)]
        super().__init__(boxes, "tree %d%s" % (n, ", mirrored" if mirror else ""))
        self.comb_corner, self.mirror, self.n, self.cells_q = [x, y, z], mirror, n, set(cells)

    def hang(self, facing):
        self.stages = {st: R.comb_at(self.comb_corner, facing, st) for st in (R.FULL, R.RAIDED)}
        self.stage(R.FULL)


def cardinal(v):
    return WAYS[(1 if v[0] > 0 else -1, 0) if abs(v[0]) >= abs(v[2]) else (0, 1 if v[2] > 0 else -1)]


class Rigid:
    """The whole standard shape moved as one piece onto the real one: where S0 lay, S1 lies (a Layer's bend)."""

    def __init__(self, S0, S1):
        self.S0, self.S1, self.turn = S0, S1, mat_mul(S1.m, S0.mt)

    def put(self, p):
        return self.S1.world(self.S0.model(p)), self.turn


class RaidLayer(Y.Layer):
    """The climb's own laying (tools/badger_lay.py: grips on the real wood first, his body as smooth curves after, the grips
    once more last), for a raid: his claws in the comb count as a hold whose place is the real comb's, tick by tick; and a
    paw long off the wood (the chunk in it, his tongue on it) is left to the clip, eased there and back over EASE ticks."""
    EASE = 10
    LEAN = 4.0         # how hard the hook pulls his body over the edge to it (a holding paw pulls 1)

    def __init__(self, act, ticks, S, shape, badger, shift):
        self.act, self.wax = act, {}
        for a, b, g in act.claws:
            for i in range(a, min(b, len(ticks) - 1) + 1):
                p = ticks[i]["paws"][g]
                at, R = shift(act.S.model(p["wrist"]), mat_mul(act.S.mt, p["R"]))
                self.wax[(g, i)] = {"wrist": S.world(at), "R": mat_mul(S.m, R), "n": S.to_world([0.0, 1.0, 0.0])}
        ticks = [dict(tk, paws={g: dict(p, holds=bool(p["holds"]) or (g, i) in self.wax) for g, p in tk["paws"].items()})
                 for i, tk in enumerate(ticks)]
        super().__init__(ticks, Rigid(act.S, S), shape, badger)

    def waxed(self, tag, k):
        return k is not None and (tag, self.holds[tag][k][0]) in self.wax

    def held(self, tag, k, i):
        """What hold k of the paw has at tick i: {wrist, R, n}."""
        return self.wax[(tag, i)] if self.waxed(tag, k) else self.grips[tag][k]

    def grip(self, tag, a, b, whole=False):
        return dict(self.wax[(tag, (a + b) // 2)], lifted=0.0, moved=0.0) if (tag, a) in self.wax else super().grip(tag, a, b, whole)

    def last_grip(self, tag, a, b, g0):
        return None if (tag, a) in self.wax else super().last_grip(tag, a, b, g0)

    def shares(self, b0, a1, i):
        """How much of what hold k0 asked is left at tick i, and how much of what k1 will ask has come."""
        if a1 - b0 <= 2 * self.EASE:
            u = A.smoothstep(0.0, 1.0, (i - b0) / (a1 - b0))
            return 1.0 - u, u
        return 1.0 - A.smoothstep(b0, b0 + self.EASE, i), A.smoothstep(a1 - self.EASE, a1, i)

    def pull(self, tag, i, F):
        src = F[i].world(self.rel0[tag][i])
        wh, hs = self.where[tag][i], self.holds[tag]
        if wh[0] == "hold":
            return src, self.held(tag, wh[1], i)["wrist"], self.LEAN if self.waxed(tag, wh[1]) else 1.0
        _, k0, k1 = wh
        if k0 is None or k1 is None:
            return super().pull(tag, i, F)
        b0, a1 = hs[k0][1], hs[k1][0]
        res = lambda k, j: F[j].to_model(vsub(self.held(tag, k, j)["wrist"], F[j].world(self.rel0[tag][j])))
        w0, w1 = self.shares(b0, a1, i)
        e = vadd(sc(res(k0, b0), w0), sc(res(k1, a1), w1))
        long = a1 - b0 > 2 * self.EASE
        return src, vadd(src, F[i].to_world(e)), max(w0, w1) if long else 1.0 - 0.75 * math.sin(math.pi * (i - b0) / (a1 - b0))

    def sole(self, tag, i, F):
        wh, hs = self.where[tag][i], self.holds[tag]
        if wh[0] != "hold":
            a, b, w = super().sole(tag, i, F)
            near = min([abs(i - hs[k][e]) for k, e in ((wh[1], 1), (wh[2], 0)) if k is not None] or [99])
            waxed = self.waxed(tag, wh[1]) or self.waxed(tag, wh[2])
            return a, b, 0.0 if waxed else w * max(0.0, 1.0 - near / self.EASE)
        return super().sole(tag, i, F) if not self.waxed(tag, wh[1]) else (F[i].to_world(self.nrel0[tag][i]),) * 2 + (0.0,)

    def swing(self, tag, i, wide=1.0):
        _, k0, k1 = self.where[tag][i]
        if k0 is None or k1 is None:
            return super().swing(tag, i, wide)
        F, hs, rel, Rr = self.F, self.holds[tag], self.rel[tag], self.Rrel[tag]
        b0, a1 = hs[k0][1], hs[k1][0]
        w0, w1 = self.shares(b0, a1, i)
        r, Km = [0.0, 0.0, 0.0], Y.EYE
        for k, j, w in ((k0, b0, w0), (k1, a1, w1)):
            g = self.held(tag, k, j)
            r = vadd(r, sc(vsub(F[j].model(g["wrist"]), rel[j]), w))
            Km = mat_mul(A.slerp(Y.EYE, mat_mul(mat_mul(F[j].mt, g["R"]), transpose(Rr[j])), w), Km)
        at = rel[i]
        if wide != 1.0:
            x = Y.lerp(rel[b0][0], rel[a1][0], (i - b0) / (a1 - b0))
            at = [x + wide * (at[0] - x), at[1], at[2]]
        n = unit(vadd(self.held(tag, k0, b0)["n"], self.held(tag, k1, a1)["n"]))
        return F[i].world(vadd(at, r)), mat_mul(F[i].m, mat_mul(Km, Rr[i])), n

    def clear_swings(self, paws):
        """(Only a paw going from wood to wood is kept out of the wood by the climb's rule.)"""
        was = self.holds
        for t in TAGS:
            for k in range(len(was[t]) - 1):
                a, b = was[t][k][1] + 1, was[t][k + 1][0]
                if b - a > 2 * self.EASE or self.waxed(t, k) or self.waxed(t, k + 1):
                    for i in range(a, b):
                        paws[i][t]["loose"] = True
        super().clear_swings(paws)
        for row in paws:
            for p in row.values():
                p["loose"] = False

    def lay(self):
        paws, bones = super().lay()
        for (g, i), w in self.wax.items():
            paws[i][g].update(w, holds=False)
        return paws, bones

    def laid(self, rounds=None):
        """The raid's ticks on the real tree (frame, pose, paws), not yet judged."""
        for _ in range(Y.ROUNDS if rounds is None else rounds):
            self.pick_grips()
            self.fit_body()
        if rounds is None:
            self.pick_grips(whole=True)
            self.fit_body()
            self.last_grips()
        paws, bones = self.lay()
        out = []
        for i, tk in enumerate(self.ticks):
            pw = {g: dict(p, holds="wood" if p["holds"] else False, free=not p["holds"]) for g, p in paws[i].items()}
            pose = K.pose_on(self.badger, self.F[i], bones[i], pw, self.poles[i], [g for g in TAGS if not pw[g]["holds"]])
            out.append(dict(tk, frame=self.F[i], pose=pose, paws=pw, poles=self.poles[i]))
        return out


def way_out(tree, p):
    """badger_lay.way_out for a shape of boxes (the same answer, without walking out a sixteenth of a pixel at a time)."""
    if not tree.solid(p, True):
        return 0.0, None
    d, way = min((tree.leave(p, d, True) * 16.0, i) for i, d in enumerate(SIX))
    return (d, SIX[way]) if d < 4.0 else (4.0, None)


SIX = ([1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1])
Y.way_out = way_out


def try_place(args):
    """(a worker's) an act laid at one place: (ticks with a fault, {check and paw: [(tick, value)]}, how far his grips moved
    at most, grips with no wood, how far the hook is past its checks' lines on average (px), and the laid ticks if whole). whole: every tick, the laying in full; else its first ticks, quickly."""
    act, shape, S, facing, turn, to, whole = args
    badger = act.badger
    act = copy.copy(act)
    act.badger, act.rig = badger, badger.rig
    n = act.length + 1 if whole else min(act.length + 1, 150)
    ticks = [act.tick(t) for t in range(n)]
    shape.hang(facing)
    shape.stage(R.FULL)
    layer = RaidLayer(act, ticks, S, shape, badger, mover(act, S, turn, to))
    out = layer.laid(None if whole else 1)
    act.shape, act.S = shape, S
    act.judge(out, only=None if whole else set(range(0, n, 5)))
    kinds, bad, miss = {}, 0, []
    for t, tk in enumerate(out):
        rows = [r for r in tk.get("rows", []) if not r["ok"]]
        bad += bool(rows)
        c = act.within(act.claws, t)
        if c and "rows" in tk:
            miss.append(sum(A.excess(r) for r in rows if r.get("paw") == c[2] and r["what"] in ("claws in the comb", "claws off their hold", "reach", "pads in")))
        for r in rows:
            kinds.setdefault(("%s %s" % (r["what"], r.get("paw") or "")).strip(), []).append((t, r["value"]))
    gs = [g for g in TAGS for g in layer.grips[g]]
    none = sum(1 for g in gs if g.get("none"))
    return bad, kinds, max(g["moved"] for g in gs), none, sum(miss) / max(len(miss), 1), out if whole else None


def yawed(old, new):
    """The turn about the plumb line taking way old to way new (both over the ground)."""
    yaw = math.atan2(new[0], new[2]) - math.atan2(old[0], old[2])
    return [[math.cos(yaw), 0.0, math.sin(yaw)], [0.0, 1.0, 0.0], [-math.sin(yaw), 0.0, math.cos(yaw)]]


def claw_of(act):
    """Where the act's claws go into its comb: the paw's entry, and their tips' place in the world."""
    t, _, g = act.claws[0]
    e = next(e for e in act.paws[g] if e["t"] == t and "wood" not in e)
    return e, act.S.world(vadd(e["at"], mat_vec(e["R"], [0.0, -0.95, -2.9])))


def corners(h):
    return [[x, h[4], z] for x in (h[0], h[3]) for z in (h[2], h[5])]


def mover(act, S, turn, to):
    """What the act says of the comb (its claws' places and turns), said at frame S with the claws' tips going to `to`."""
    _, tip = claw_of(act)

    def shift(at, Rm):
        w = vadd(to, mat_vec(turn, vsub(act.S.world(at), tip)))
        return S.model(w), (mat_mul(S.mt, mat_mul(turn, mat_mul(act.S.m, Rm))) if Rm else None)
    return shift


def targets(act, shape, turn):
    """Where on the real comb the claws may go: [(how unlike the clip, the place)]: the same place off one of its corners as
    in the clip, and from above into its top near an edge."""
    act.shape.stage(R.FULL)
    _, tip = claw_of(act)
    c0 = min(corners(act.shape.hull), key=lambda c: vlen(vsub(c, act.S.at)))
    off = mat_vec(turn, vsub(tip, c0))
    h = shape.hull
    out = [(0.0, vadd(c, off)) for c in corners(h)]
    for i in range(5):
        for k in range(5):
            x, z = h[0] + (h[3] - h[0]) * (0.1 + 0.2 * i), h[2] + (h[5] - h[2]) * (0.1 + 0.2 * k)
            if i in (0, 4) or k in (0, 4):
                out.append((3.0, [x, h[4] - 0.7 * PX, z]))
    return out


def spots(act, shape, badger, kind):
    """Frames near the comb to try the act from: [(how unlike the standard shape, the frame, the comb's facing, the turn,
    where the claws go)], likest first."""
    S0 = act.S
    _, tip = claw_of(act)
    out = []
    if kind == "A":
        f0 = unit([-S0.m[0][2], 0.0, -S0.m[2][2]])
        rise0 = math.degrees(math.asin(-S0.m[1][2]))
        for deg in range(0, 360, 15):
            a = math.radians(deg)
            f = [math.sin(a), 0.0, math.cos(a)]
            left = [f[2], 0.0, -f[0]]
            turn = yawed(f0, f)
            shape.hang(cardinal(f))
            for like, to in targets(act, shape, turn):
                p = vadd(to, mat_vec(turn, vsub(S0.at, tip)))
                for ds, dl in ((0.0, 0.0), (0.08, 0.0), (-0.08, 0.0), (0.0, 0.12), (0.0, -0.12)):      # (a little aside, a little on)
                    q0 = vadd(p, vadd(sc(left, ds), sc(f, dl)))
                    hs = []
                    for fx, fz in ((0.2, 0.3), (-0.2, 0.3), (0.2, -0.4), (-0.2, -0.4), (0.0, 0.0)):
                        q = vadd(vadd(q0, sc(f, fz)), sc(left, fx))
                        hit = shape.cast([q[0], p[1] + 0.8, q[2]], [0.0, -1.0, 0.0], 1.8)
                        hs.append(hit["at"][1] if hit and hit["what"] == "wood" else None)
                        if hs[-1] is None:
                            break
                    if hs[-1] is None or max(hs) - min(hs) > 1.0:
                        continue
                    front, hind = (hs[0] + hs[1]) / 2, (hs[2] + hs[3]) / 2
                    rise = math.atan2(front - hind, 0.7)
                    fwd = [f[0] * math.cos(rise), math.sin(rise), f[2] * math.cos(rise)]
                    back = unit(vsub([0.0, 1.0, 0.0], sc(fwd, fwd[1])))
                    mid = front * 0.4 + hind * 0.3 + hs[4] * 0.3
                    S = P.frame([q0[0], mid, q0[2]], fwd, back)
                    off_h = abs(mid - p[1]) * 16
                    rough = sum(abs(v - (mid + (0.3 if i < 2 else -0.4 if i < 4 else 0.0) * math.tan(rise))) for i, v in enumerate(hs)) * 16
                    if off_h < 5.0:
                        out.append((like + off_h + 0.4 * rough + 0.1 * abs(math.degrees(rise) - rise0) + 8 * abs(ds) + 4 * abs(dl), S, cardinal(f), turn, to))
    else:
        out0 = [r[1] for r in S0.m]
        for way in ([1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1]):
            shape.hang(cardinal(way))
            turn = yawed(out0, way)
            c0 = min(corners(act.shape.hull), key=lambda c: vlen(vsub(c, S0.at)))
            for c in corners(shape.hull):
                for dv in (0.0, 0.1, -0.1, 0.2, -0.2, -0.35):          # he clings this much higher or lower beside it
                    to = vadd(c, mat_vec(turn, vsub(tip, c0)))
                    to[1] += dv
                    p = vadd(to, mat_vec(turn, vsub(S0.at, tip)))
                    hit = shape.cast(vadd(p, sc(way, 0.45)), sc(way, -1.0), 0.9)
                    if not hit or dot(hit["normal"], way) < 0.9:
                        continue
                    S = P.frame(hit["at"], [0.0, 1.0, 0.0], way)
                    out.append((16 * vlen(vsub(hit["at"], p)) + 14 * abs(dv), S, cardinal(way), turn, to))
    return sorted(out, key=lambda o: o[0])


def tried(acts, n, t, pool, tries=24, best=4):
    """The best way one of these acts lies beside tree n's comb, or None: {act, faulty, of, kinds, moved, places, ticks, ...}."""
    found = []
    for mirror in (False, True):
        for act in acts:
            shape = Real(n, t, mirror)
            kept = []
            for like, S, facing, turn, to in spots(act, shape, None, act.name[0]):      # (places much alike tried once)
                f = [-S.m[i][2] for i in range(3)]
                if all(vlen(vsub(S.at, k[1].at)) > 1.0 * PX or dot(f, [-k[1].m[i][2] for i in range(3)]) < 0.97 for k in kept):
                    kept.append((like, S, facing, turn, to))
                if len(kept) == tries:
                    break
            found += [(k[0], act, Real(n, t, mirror)) + k[1:] for k in kept]
    if not found:
        return None
    looks = list(pool.map(try_place, [(f[1], f[2]) + f[3:] + (False,) for f in found]))
    order = sorted(range(len(found)), key=lambda i: (looks[i][0] + 2 * looks[i][3] + 4 * looks[i][4], found[i][0]))[:best]
    full = list(pool.map(try_place, [(found[i][1], found[i][2]) + found[i][3:] + (True,) for i in order]))
    k = min(range(len(full)), key=lambda i: full[i][0])
    f, (bad, kinds, moved, none, miss, ticks) = found[order[k]], full[k]
    return {"act": f[1], "shape": f[2], "S": f[3], "facing": f[4], "faulty": bad, "of": len(ticks), "kinds": kinds, "moved": moved,
            "none": none, "miss": miss, "places": len(found), "ticks": ticks, "mirror": f[2].mirror}


ROOT = Path(__file__).resolve().parents[1]
LIMB, TRUNK = (0, 1, 2, 5), (6, 8, 12, 13, 14, 15)       # the survey's samples tried: combs beside a limb, beside a trunk
OUT = ROOT / "build" / "badger_raid" / "real_trees.json"


def main():
    import badger_raid as B
    args = sys.argv[1:]
    trees = [int(v) for v in args[args.index("--trees") + 1].split(",")] if "--trees" in args else list(LIMB + TRUNK)
    r = B.Raid(lambda *a: None)
    samples = json.loads((ROOT / "savanna/build/minecraft-junit/build/badger_hive_samples.json").read_text(encoding="utf-8"))
    OUT.parent.mkdir(parents=True, exist_ok=True)
    had = json.loads(OUT.read_text(encoding="utf-8")) if OUT.exists() else {}
    with ProcessPoolExecutor(12, initializer=A.worker) as pool:
        for n in trees:
            acts = [B.kept_act(r, "B")] if n in TRUNK else [B.kept_act(r, "A%d" % low) for low in LOWS]
            w = tried(acts, n, samples[n], pool)
            if not w:
                had[str(n)] = None
                print("tree %d: no place where all his paws hold" % n, flush=True)
            else:
                had[str(n)] = {"act": w["act"].name, "faulty": w["faulty"], "of": w["of"], "moved": w["moved"], "mirror": w["mirror"],
                               "kinds": w["kinds"]}
                print("tree %d: %s%s, %d of %d ticks faulty, paws moved %.1f px at most (%d places)" % (
                    n, w["act"].name, " mirrored" if w["mirror"] else "", w["faulty"], w["of"], w["moved"], w["places"]), flush=True)
                for k, v in sorted(w["kinds"].items(), key=lambda kv: -len(kv[1])):
                    print("     %-36s %3d ticks %d to %d, worst %s" % (k, len(v), v[0][0], v[-1][0], max((x[1] for x in v), key=lambda q: abs(q) if isinstance(q, (int, float)) else 0)), flush=True)
            OUT.write_text(json.dumps(had), encoding="utf-8")


if __name__ == "__main__":
    main()
