"""The honey badger's raid on the comb as ready-made clips, offline (docs/plans/honey-badger-hive-raid.md, step 3).

Two raids, each made once on a plain standard shape (tools/badger_raid_shape.py) from step 1's approved key poses:

  raid A   from the limb the comb hangs beside: he smells it, steps round, hangs over the limb's side by his hind claws,
           hooks the comb with his right paw, pulls twice and tears a chunk off, lies down along the limb with it, eats it in
           bites, licks one paw and then the other, and gets up where he began. At three heights (the comb's top level with
           his feet, a quarter and half a block under them: A0, A4, A8).
  raid B   from the bark beside the comb: he hooks it with his left paw and rips, takes the chunk in his jaws, climbs down with it
           (the climb's own clips, tools/badger_clips.py), turns away from the tree, lies down and has the same meal.

How a raid is made: a few keys by hand (Act.set, Act.hold), each then fitted (fit: his body and the paw nudged till every
check on that tick passes), the ticks between looked over and a key put in wherever one fails (mend), and last the life of
the climb put in from his own paws (enliven). What an act is, and its checks: tools/badger_act.py. The finished keys are
kept in tools/badger_raid_keys.json, so nothing is fitted again unless asked.

    python tools/badger_raid.py                 every raid from its kept keys, checked, and the page (references/badger_raid.html)
    python tools/badger_raid.py A4 B --fresh    these made anew (A: about 15 minutes, B: 15) and kept, then the page
"""
import base64
import copy
import hashlib
import json
import math
import random
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))
import badger_act as A  # noqa: E402
import badger_clips as K  # noqa: E402
import badger_honey as H  # noqa: E402
import badger_life as L  # noqa: E402
import badger_raid_shape as R  # noqa: E402
from badger_act import Act, Chunk, bump  # noqa: E402
from badger_clips import LEGS, P, PX, TAGS, euler, mat_mul, mat_vec, sc, smoothstep, transpose, unit, vadd, vlen, vsub  # noqa: E402

OUT = ROOT / "references" / "badger_raid.html"
KEYS_FILE = HERE / "badger_raid_keys.json"
FITS = ROOT / "build" / "badger_raid"
SIDE = {0: 0.0, 4: 0.0, 8: -4.2}       # raid A: and he stands this much nearer its side (px)
FL_HANG = {0: [-4.3, 0, -4.9], 4: [-4.3, 0, -4.9], 8: [-5.0, 0, -4.6]}   # and his left front paw braced here
AHEAD = {0: -1.0, 4: 1.5, 8: 3.5}      # raid A: the comb's near corner this far up the limb from his middle (px, level)


# --- fitting a key --------------------------------------------------------------------------------------------------------
STEP = {"at": 0.35, "turn": 3.0}


SPINE = ("at", "turn", "waist", "chest", "hips", "neck", "head")


def fit(act, t, bones=SPINE, paws=(), also=(), evals=260, seed=3, scale=1.0, drift=1.0, swings=(), say=None):
    """Act's body at tick t (and the spots of these paw entries) nudged a little at a time, keeping what lowers the faults
    on tick t (and the ticks also), with a small pull back to the picture asked for. Returns the faults left."""
    chans = []
    for b in SPINE + ("tail_1", "tail_2", "tail_3"):   # his whole back is held here, so what comes later moves none of it
        act.set(t, **{b: [A.pchip(act.body[(b, i)], t) if (b, i) in act.body else 0.0 for i in range(3)]})
        chans += [(b, i) for i in range(3)] if b in bones else []
    for e in swings:
        e.setdefault("out", 0.0)
        e.setdefault("lift", K.LIFT)

    def key(c):
        return next(k for k in act.body[c] if abs(k[0] - t) < 1e-6)
    for e in paws:
        e.setdefault("turned", [0.0, 0.0, 0.0])
        e["R0"] = e.get("R")
    ask = asked(act, t, also, chans, paws, evals, seed, scale, drift, swings)
    got = KEPT.get(ask)
    if got:
        for c, v in zip(chans, got["body"]):
            key(c)[1] = v
        for e, g in zip(paws, got["paws"]):
            e.update(at=list(g["at"]), flex=g["flex"], turned=g["turned"], R=g["R"])
        for e, g in zip(swings, got["swings"]):
            e.update(out=g[0], lift=g[1])
        return got["bad"]
    rng = random.Random(seed)
    first = {c: key(c)[1] for c in chans}
    first_p = [(list(e["at"]), list(e.get("flex") or [0, 0, 0])) for e in paws]

    first_s = [(e["out"], e["lift"]) for e in swings]
    act.tight = True

    def judge():
        s = 0.0
        bad = []
        for x in (t,) + tuple(also):
            rows = [r for r in act.one(x)["rows"] if not r["ok"]]
            s += sum(A.excess(r) for r in rows) + len(rows)
            bad += [(x, r["what"], r.get("paw"), r["value"]) for r in rows]
        d = sum(((key(c)[1] - first[c]) / (STEP.get(c[0], 4.0) * 6)) ** 2 for c in chans)
        for e, (a, f) in zip(paws, first_p):
            d += sum(((x - y) / 2.0) ** 2 for x, y in zip(e["at"], a)) + sum((x / 25.0) ** 2 for x in e["turned"])
            if e.get("flex"):
                d += sum(((x - y) / 30.0) ** 2 for x, y in zip(e["flex"], f))
        for e, (o, l) in zip(swings, first_s):
            d += ((e["out"] - o) / 3.0) ** 2 + ((e["lift"] - l) / 2.0) ** 2
        return s + 0.04 * drift * d, s, bad
    best, score, bad = judge()
    size = scale
    tries = 0
    for i in range(evals):
        if score == 0 and tries > evals // 3:
            break
        tries += score == 0
        undo = []
        n = 1 if rng.random() < 0.6 else 2
        for _ in range(n):
            if swings and rng.random() < (0.3 if chans else 1.0):
                e = rng.choice(list(swings))
                k = rng.choice(("out", "lift"))
                undo.append((e, k, e[k]))
                e[k] = max(0.3 if k == "lift" else -6.0, e[k] + rng.gauss(0, 0.8 * size))
            elif paws and (not chans or rng.random() < 0.35):
                e = rng.choice(list(paws))
                part = rng.random()
                if part < 0.5 or (e.get("flex") is None and e.get("R0") is None):
                    old = list(e["at"])
                    undo.append((e, "at", old))
                    e["at"] = [v + rng.gauss(0, 0.35 * size) for v in old]
                elif e.get("flex") is not None:
                    old = list(e["flex"])
                    undo.append((e, "flex", old))
                    k = rng.randrange(3)
                    e["flex"] = [v + (rng.gauss(0, 7 * size) if j == k else 0.0) for j, v in enumerate(old)]
                else:
                    undo += [(e, "turned", list(e["turned"])), (e, "R", e["R"])]
                    k = rng.randrange(3)
                    e["turned"] = [v + (rng.gauss(0, 6 * size) if j == k else 0.0) for j, v in enumerate(e["turned"])]
                    e["R"] = mat_mul(e["R0"], euler(e["turned"]))
            else:
                c = rng.choice(chans)
                k = key(c)
                undo.append((k, 1, k[1]))
                k[1] += rng.gauss(0, STEP.get(c[0], 4.0) * size)
        b2, s2, bad2 = judge()
        if b2 < best - 1e-9:
            best, score, bad = b2, s2, bad2
        else:
            for o, k, v in reversed(undo):
                o[k] = v
        if i % 70 == 69:
            size *= 0.75
    act.tight = False
    if say:
        say("   fit %s tick %d: %s" % (act.name, t, "clean" if not bad else bad))
    KEPT.keep(ask, {"body": [key(c)[1] for c in chans], "bad": [list(b) for b in bad],
                    "paws": [{"at": e["at"], "flex": e.get("flex"), "turned": e["turned"], "R": e.get("R")} for e in paws],
                    "swings": [[e["out"], e["lift"]] for e in swings]})
    for c, v in zip(chans, KEPT.new[ask]["body"]):       # as kept (rounded), so what is fitted after it asks the same next time
        key(c)[1] = v
    for e, g in zip(paws, copy.deepcopy(KEPT.new[ask]["paws"])):
        e.update(at=g["at"], flex=g["flex"], turned=g["turned"], R=g["R"])
    for e, g in zip(swings, KEPT.new[ask]["swings"]):
        e.update(out=g[0], lift=g[1])
    return bad


def asked(act, t, also, chans, paws, evals, seed, scale, drift, swings=()):
    """What a fit was asked: everything that its ticks are made from, as one short name."""
    def at(x):
        ch = act.read(x)
        fr, pose = act.frame(ch), act.bones(ch)
        poles = {g: [A.pchip([(k[0], k[1][i]) for k in act.poles[g]], x) for i in range(3)] for g in TAGS}
        return {"body": ch, "poles": poles, "paws": {g: act.paw(g, x, fr, pose, poles[g]) for g in TAGS},
                "spans": [act.within(s, x) is not None for s in (act.claws, act.licks, act.tooth, act.sits, act.both)],
                "chunk": [c for c in act.chunk if c[0] <= x][-1:], "eaten": act.eaten(x), "comb": act.comb_stage(x)}
    v = {"shape": [act.shape.t["kind"], act.shape.boxes, act.shape.stages], "ticks": [at(x) for x in (t,) + tuple(also)], "chans": chans,
         "paws": [{k: e.get(k) for k in ("at", "flex", "R", "on")} for e in paws], "how": [evals, seed, scale, drift, len(swings)]}
    return hashlib.sha1(json.dumps(K.plain(v), sort_keys=True).encode()).hexdigest()[:16]


JOBS = 6          # fits at once (a mend's are each on their own ticks)
ROUNDS = 9        # mending rounds at most (0: a quick look at the keys alone)
POOL = None


def pool():
    global POOL
    if POOL is None:
        from concurrent.futures import ProcessPoolExecutor
        POOL = ProcessPoolExecutor(JOBS, initializer=A.worker)
    return POOL


def _faults(args):
    """(a worker's) the ticks of these with a fault: {tick: (how bad, the failing rows, the paws)}."""
    act, ticks = args
    out = {}
    for t in ticks:
        tk = act.one(t)
        bad = [x for x in tk["rows"] if not x["ok"]]
        if bad:
            out[t] = (sum(A.excess(x) + 0.2 for x in bad), [(x["what"], x.get("paw"), x["value"]) for x in bad],
                      {g: (tk["frame"].model(p["wrist"]), mat_mul(tk["frame"].mt, p["R"])) for g, p in tk["paws"].items()})
    return out


def _fitted(args):
    """(a worker's) one fit: the keys it ended on."""
    act, t, paws, swings, kw = args
    fit(act, t, paws=[act.paws[g][i] for g, i in paws], swings=[act.paws[g][i] for g, i in swings], **kw)
    return (t, {c: next(k[1] for k in ks if abs(k[0] - t) < 1e-6) for c, ks in act.body.items()
                if any(abs(k[0] - t) < 1e-6 for k in ks)},
            [(g, i, act.paws[g][i]) for g, i in paws + swings])


def faulty(act, lo, hi):
    ts = list(range(lo, hi + 1))
    out = {}
    for part in pool().map(_faults, [(act, ts[i::JOBS * 2]) for i in range(JOBS * 2)]):
        out.update(part)
    return out


def mend(act, lo, hi, rounds=8, say=None, evals=150):
    """The ticks from lo to hi looked over, and where some have a fault between the keys, a key put in at the worst of
    them and fitted (with the paws in the air there), till none is left or the rounds are used up."""
    left, stuck = None, 0
    for r in range(min(rounds, ROUNDS)):
        ticks = faulty(act, lo, hi)
        runs = []
        for t in sorted(ticks):
            if runs and t - runs[-1][-1] <= 2 and t - runs[-1][0] < 12:
                runs[-1].append(t)
            else:
                runs.append([t])
        n = len(ticks)
        if say:
            say("   mend %s %d to %d, round %d: %d faulty ticks" % (act.name, lo, hi, r + 1, n))
        stuck = stuck + 1 if left is not None and n >= left else 0
        if not n or stuck > 2:
            break
        left = n if left is None else min(left, n)
        jobs = []
        for run in runs:
            t = max(run, key=lambda x: ticks[x][0])
            _, bad, at = ticks[t]
            paws, swings = [], []
            for g in TAGS:
                es = act.paws[g]
                i = max([j for j, e in enumerate(es) if e["t"] <= t] or [0])
                if any(x[1] == g for x in bad) and es[i]["to"] < t and i + 1 < len(es):
                    if "wood" in es[i] and "wood" in es[i + 1]:
                        swings.append((g, es[i + 1]))
                    elif min(abs(t - es[i]["to"]), abs(es[i + 1]["t"] - t)) >= 2:
                        e = {"t": t, "to": t, "on": "me", "at": at[g][0], "R": at[g][1], "flex": None}
                        es.insert(i + 1, e)
                        paws.append((g, e))
                    else:                                 # a way's spot a tick off: that one
                        near = min((es[i], es[i + 1]), key=lambda e: min(abs(t - e["t"]), abs(t - e["to"])))
                        if "wood" not in near:
                            paws.append((g, near))
                elif any(x[1] == g for x in bad) and "wood" not in es[i]:     # held still off the wood: that key itself
                    paws.append((g, es[i]))
            also = [x for x in (t - 2, t + 2, run[0], run[-1]) if x != t and lo <= x <= hi]
            jobs.append((t, paws, swings, dict(also=tuple(sorted(set(also)))[:3], evals=evals, scale=0.6, drift=2.5, seed=r + 5)))
        where = lambda pairs: [(g, next(i for i, x in enumerate(act.paws[g]) if x is e)) for g, e in pairs]
        for t, body, paws in pool().map(_fitted, [(act, t, where(a), where(b), kw) for t, a, b, kw in jobs]):
            for (b, i), v in body.items():
                act.set(t, **{b: [v if k == i else None for k in range(3 if b != "tongue_out" else 1)]})
            for g, i, e in paws:
                act.paws[g][i].update(e)
    return left


def _rows(args):
    """(a worker's) these ticks' failing checks: {tick: {(check, paw): how far past}}."""
    act, ticks = args
    return {t: {(x["what"], x.get("paw")): A.excess(x) for x in act.one(t)["rows"] if not x["ok"]} for t in ticks}


def enliven(act, unit, say=None):
    """The life of the climb (tools/badger_life.py) in an act: his shoulders and hips go with the paw that reaches or steps,
    his tail follows his hips, his head stays quite still. Read from his own paws; brought in from nothing and out to
    nothing at the act's ends; eased off round any tick where it would break a check that passes without it. (His back does
    not round for a push here: he is not climbing.) unit: how big a limb step's signal is."""
    act.life = {}
    n = act.length + 1
    ticks = [act.tick(t) for t in range(n)]
    sig = L.signals([{"at": tk["frame"].at, "m": tk["frame"].m, "paws": tk["paws"]} for tk in ticks], [[0.0, 1.0, 0.0]] * n)
    ms = L.curve(sig, unit)
    for m in ms:
        m.update({k: 0.0 for k in ("round", "lift", "r1", "r2", "r3")})

    def rows(ts):
        out = {}
        for part in pool().map(_rows, [(act, ts[i::JOBS * 2]) for i in range(JOBS * 2) if ts[i::JOBS * 2]]):
            out.update(part)
        return out
    was = rows(list(range(n)))
    gain = [A.smoothstep(0.0, 6.0, min(i, n - 1 - i)) for i in range(n)]
    todo = list(range(n))
    for turn in range(30):
        act.life = {t: (ms[t], gain[t]) for t in range(n)}
        got = rows(todo)
        bad = [t for t in todo if any(k not in was[t] or v > was[t][k] + 0.02 for k, v in got[t].items())]
        if say and turn == 0:
            say("   life in %s: %d of %d ticks would fail a check they pass" % (act.name, len(bad), n))
        if not bad:
            break
        old = list(gain)
        for t in bad:
            for d in range(-6, 7):
                if 0 <= t + d < n:
                    gain[t + d] = min(gain[t + d], old[t + d] * (1.0 - 0.2 * math.exp(-0.5 * (d / 2.5) ** 2)))
        todo = [t for t in range(n) if gain[t] < old[t]]
    else:
        for t in bad:
            gain[t] = 0.0
        act.life = {t: (ms[t], gain[t]) for t in range(n)}
    if say:
        say("   life in %s: %.0f in 100 of it kept on average" % (act.name, 100 * sum(gain) / n))
    return act


class Nod:
    """A bone's turn added in hills: how much at the top of each, and from when to when."""

    def __init__(self, bone, way, spans):
        self.bone, self.way, self.spans = bone, way, spans

    def kept(self):
        return ["Nod", self.bone, self.way, self.spans]

    def __call__(self, t):
        w = sum(bump(t, a, b) for a, b in self.spans)
        return {self.bone: sc(self.way, w)} if w else {}


class Chew:
    """His jaws working (a bite every 6 ticks) in these spans, his head rolling a little with them."""

    def __init__(self, spans):
        self.spans = spans

    def kept(self):
        return ["Chew", self.spans]

    def __call__(self, t):
        for lo, hi in self.spans:
            if lo < t < hi:
                w = smoothstep(lo, lo + 4, t) * (1.0 - smoothstep(hi - 4, hi, t))
                a = 2 * math.pi * (t - lo)
                return {"jaw": [w * 3.2 * (1 - math.cos(a / 6.0)), 0, 0],
                        "head": [0, w * 1.6 * math.sin(a / 12.0), w * 2.0 * math.sin(a / 12.0 + 0.8)]}
        return {}


# the meal's poses, found by trying and looking (2026-12-12): his chin tucked, the thing before him between his paws
BITE = {"neck": [-19.5, 0.0, 0.0], "head": [61.0, 0.0, 0.0]}
PULL = {"neck": [-6.0, 0.0, 0.0], "head": [-24.0, -8.0, 8.0]}
CHEW = {"neck": [-14.0, 5.0, 0.0], "head": [38.0, 8.0, 9.0]}
HELD = {"fr": ([-2.5, 4.4, -7.6], [30.0, 20.0, 0.0]), "fl": ([2.3, 4.0, -7.6], ([0.85, 0.4, 0.1], [-0.35, -0.2, -1.0]))}


TURN = 115.0                                             # how far he turns from the trunk (degrees, to his right)
JAWS = ([0.0, 4.6, -12.2], [0.0, 20.0, 0.0])              # the chunk in his jaws, as the approved pose has it (px)
CARRY = {"neck": [-4.0, 0.0, 0.0], "head": [-4.0, 0.0, 0.0]}   # his head up with it as he climbs down


def side_of(v):
    """A turn made for one side, for the other."""
    return [v[0], -v[1], -v[2]]


class Kept:
    """Fitted numbers kept between runs in build/badger_raid, by what was asked (the finished keys are in KEYS_FILE)."""

    def __init__(self):
        self.new = {}

    def get(self, ask):
        f = FITS / (ask + ".json")
        v = self.new.get(ask) or (json.loads(f.read_text(encoding="utf-8")) if f.exists() else None)
        if v:
            self.new[ask] = v
        return copy.deepcopy(v)

    def keep(self, ask, v):
        self.new[ask] = K.plain(v)
        FITS.mkdir(parents=True, exist_ok=True)          # (at once, for the next run, whichever process made it)
        (FITS / (ask + ".json")).write_text(json.dumps(self.new[ask]), encoding="utf-8")


KEPT = Kept()


# --- raid A ---------------------------------------------------------------------------------------------------------------
class Raid:
    def __init__(self, say=print):
        self.say = say
        self.m = K.Maker(say)
        self.badger = self.m.badger
        self.clips = self.m.make_clips()
        limb = self.clips["limb_up"]
        sig = L.signals(limb["ticks"] * 5, [mat_vec(limb["S"].mt, [0.0, 1.0, 0.0])] * (5 * len(limb["ticks"])))
        n = len(limb["ticks"])
        self.unit = max(abs(L.smoothed([s["front"] for s in sig], i)) for i in range(2 * n, 3 * n))     # a limb step's size
        A.quicker()

    def raid_a(self, low, upto=999, side=None, hung8=None):
        """Raid A with the comb's top low px under his feet."""
        say = self.say
        sh, S = R.limb_shape(low, ahead=AHEAD[low])
        start = self.clips["limb_up"]["ticks"][0]
        a = Act("A%d" % low, self.badger, sh, S, start)
        comb = lambda along, down, near: S.model([sh.hull[0] + along * PX, sh.hull[4] - down * PX, sh.hull[5] - near * PX])
        way = lambda v: mat_vec(S.mt, v)          # a way in the world, in the shape's terms
        right = [-0.77, 0.0, -0.64]
        side = SIDE[low] if side is None else side       # (he stands this much nearer the comb's side, px)
        a.says += [(0, "The honey: he smells it"), (14, "He steps round to the comb's side"), (45, "He leans over and feels for it"),
                   (57, "He draws back"), (61, "Claws into the comb"), (66, "He pulls"), (79, "A chunk torn off"),
                   (90, "He lies down along the limb with it")]
        # he smells it: his head turns to it and bobs
        a.set(8, at=[0.0, 3.6, 6.0], neck=[6, 24, 0], head=[14, 24, 4], chest=[-2, 4, 0])
        a.set(20, neck=[8, 22, 0], head=[18, 20, 4])
        a.over.append(Nod("head", [2.5, 0, 0], [(3, 8), (8, 13)]))
        # he steps round, one paw at a time
        a.paws["fr"][-1]["to"] = 14
        a.hold("fr", 20, 44, [-4.4, 0, -0.6], toe=right, splay=0)
        a.paws["fl"][-1]["to"] = 21
        a.hold("fl", 28, 93, FL_HANG[low], toe=right, splay=0, hook=24)
        a.paws["hl"][-1]["to"] = 28
        a.hold("hl", 35, 106, [3.0 + side, 0, 1.2], toe=[-0.5, 0, -0.86], splay=10, hook=22)
        a.paws["hr"][-1]["to"] = 35
        a.hold("hr", 42, 100, [0.3 + side, 0, 5.6], toe=[-0.5, 0, -0.86], splay=10, hook=22)
        a.set(28, at=[0.5, 3.7, 5.3], turn=[1, 16, -1], chest=[0, 8, 0])
        a.set(44, at=[1.6 + side, 3.7, 3.4], turn=[3, 50, -4], waist=[0, 4, 0], chest=[2, 8, 0], hips=[0, -4, 0], neck=[6, 8, 0],
              head=[20, 4, 0], tail_1=[14, -6, 0], tail_2=[4, -4, 0], tail_3=[2, 0, 0], jaw=[0, 0, 0])
        fit(a, 28, bones=("at", "turn", "chest", "hips"), say=say)
        fit(a, 44, say=say)
        # he hangs over the side: claws into the near corner
        hang = dict(at=[1.0, 3.0, 3.0], turn=[9, 58, -12], waist=[4, 6, 0], chest=[10, 14, 0], hips=[-6, -6, 0], neck=[4, 10, 0],
                    head=[16, 4, 6], tail_1=[24, 6, 0], tail_2=[6, 4, 0], tail_3=[2, 2, 0])
        if low == 0:                              # the comb level with him: his head up off the limb's edge
            hang.update(neck=[-8, 10, 0], head=[2, 6, 6])
        if low == 8:                              # half a block under him: he hangs further over
            hang.update(at=[0.8 + side, 2.0, 2.3], turn=[30, 48, -18], waist=[8, 3, -12], chest=[34, 8, -5], neck=[0, 10, 0], head=[0, 4, 6])
            hang.update(hung8 or {})
        a.set(63, **hang)
        aim = {0: comb(3.0, 4.5, 2.6), 4: comb(3.0, 2.0, 1.4), 8: comb(3.0, 0.2, 2.2)}[low]
        toe = {0: way([0.0, -0.9, -0.5]), 4: way([0.0, -0.75, -0.7]), 8: way([0.0, -0.75, -0.7])}[low]
        back = {0: way([0.0, 0.5, 0.9]), 4: way([0.0, 0.8, 0.7]), 8: way([0.0, 0.8, 0.7])}[low]
        Rc = P.paw_turn(back, toe, hook=30)
        tip = mat_vec(Rc, [0.0, -0.95, -2.9])     # the claws' tips from the wrist
        claw = {"t": 63, "to": 79, "on": "shape", "at": vsub(aim, tip), "R": Rc, "flex": None, "stop": True}
        a.paws["fr"].append(claw)
        a.claws.append((63, 79, "fr"))
        a.pole("fr", 44, [-0.5, 0.3, 1.0])
        a.pole("fr", 63, [-0.8, 0.6, 0.8])
        a.length = 79
        # (level with him his wrist stops short of the turn asked at first: a wider search for one it can make)
        fit(a, 63, paws=[claw], say=say, **(dict(evals=1400, scale=1.6, drift=0.3) if low == 0 else dict(evals=700)))
        if upto <= 63:
            return a
        hung = {b: v for b, v in a.read(63).items() if b in hang}
        plus = lambda d, **more: {b: [x + y for x, y in zip(d[b], more.get(b, [0, 0, 0]))] for b in d}
        out_of = mat_vec(claw["R"], [0.0, 1.0, 0.0])                          # the way his paw's back faces
        # (the deepest reach has the furthest to go: at the comb a tick later, and two ticks more for the lunge)
        out, at, back = (48, 52, 57) if low == 8 else (48, 51, 59)
        above = {"t": at, "to": 54, "on": "shape", "at": vadd(claw["at"], vadd(sc(out_of, 1.3), [0.6, 1.6, 0.6])), "R": claw["R"],
                 "flex": None, "stop": True}
        wound = {"t": back, "to": back, "on": "chest", "at": [-4.6, 4.6, -6.6], "R": euler([-30, 10, 10]), "flex": None, "stop": True}
        over = {"t": out, "to": out, "on": "shape", "at": [-7.2, 4.0, -0.6], "R": mat_mul(euler([0, 50, 0]), euler([-10, 0, 0])),
                "flex": None}
        if low < 8:                # (forward under his chin and out over the edge, not up through his own chest)
            over = {"t": out, "to": out, "on": "me", "at": [-2.3, 2.9, -3.2], "R": euler([8, 12, 0]), "flex": None}
        a.paws["fr"][-1:-1] = [over, above, wound]
        a.set(52, **plus(hung, at=[0.2, 0.2, 0.2], chest=[-2, -2, 0], head=[4, 2, 0]))
        a.set(back, **plus(hung, at=[0.5, 0.5, 0.3], turn=[-3, -5, 4], chest=[-8, -7, 4], neck=[-4, 0, 0], head=[2, 4, 0]))
        a.set(back, jaw=[4, 0, 0])
        fit(a, 52, paws=[above], say=say)
        fit(a, back, paws=[wound], say=say)
        # he pulls twice, and it tears
        for t, k in ((67, 1.0), (70, 0.15), (75, 1.25), (79, 0.6)):
            a.set(t, **plus(hung, at=[0.4 * k, 0.35 * k, 0.1 * k], turn=[-2.0 * k, -2.5 * k, 2.0 * k], chest=[-4.0 * k, -3.0 * k, 1.0 * k],
                            neck=[-3.0 * k, 0, 0], head=[4.0 * k, 0, -3.0 * k], tail_1=[5.0 * k, 0, 0]))
            a.set(t, jaw=[4 + 5 * min(k, 1.0), 0, 0], brow_l=[3, 0, -3], brow_r=[3, 0, 3])
        fit(a, 63, bones=(), paws=[claw], also=(67, 70, 75, 79), evals=160, say=say)
        for t in (67, 70, 75, 79):
            fit(a, t, bones=("at", "turn", "chest"), evals=140, say=say)
        a.marks[63], a.marks[79] = "hit", "tear"
        a.honey.append((79, "fr", 1.0))
        a.chunk.append([79, "leg_fr_paw", ([-2.4, -1.1, -5.4], [0, 10, 0]), 0])
        # it comes away: he jolts back with it, up over the edge
        a.length = 90
        a.set(83, **plus(hung, at=[0.9, 0.9, 0.5], turn=[-10, -8, 9], waist=[-2, -3, 2], chest=[-16, -10, 4], neck=[-10, -4, 0],
                         head=[-4, -2, -6], tail_1=[-8, -14, 0], tail_2=[0, -10, 0], tail_3=[0, -8, 0]))
        a.set(83, jaw=[8, 0, 0])
        jolt = {"t": 83, "to": 84, "on": "chest", "at": [-3.9, 3.6, -6.9], "R": euler([8, 6, 0]), "flex": None, "stop": True}
        a.paws["fr"].append(jolt)
        fit(a, 83, paws=[jolt], say=say)
        if upto < 90:
            return a
        # he lies down along the limb, his weight on it, and steps round (the chunk held clear)
        a.sits.append((90, 332))
        a.set(91, at=[1.1, 2.6, 4.2], turn=[-8, 34, 0], waist=[0, 4, 0], chest=[-4, 6, 0], hips=[0, -4, 0], neck=[-2, 0, 0],
              head=[10, 4, 0], tail_1=[6, 8, 0], tail_2=[2, 6, 0], tail_3=[0, 4, 0], jaw=[3, 0, 0], brow_l=[1, 0, -1], brow_r=[1, 0, 1])
        kept = {"t": 91, "to": 91, "on": "chest", "at": [-3.6, 3.9, -7.0], "R": euler([14, 10, 0]), "flex": None}
        a.paws["fr"].append(kept)
        a.hold("fl", 100, 111, [1.2, 0, -6.4], toe=[-0.2, 0, -1], splay=6)
        a.hold("hr", 106, 332, [-3.4, 0, 6.8], toe=[0, 0, -1], splay=20)
        a.hold("hl", 112, 326, [3.4, 0, 7.2], toe=[0, 0, -1], splay=20)
        a.hold("fl", 117, 134, [3.5, 0, -6.0], toe=[-0.1, 0, -1], splay=10)
        a.set(101, at=[0.7, 2.6, 5.4], turn=[-8, 18, 0], waist=[0, 3, 0], chest=[-4, 4, 0], hips=[2, -3, 0], neck=[2, 0, 0],
              head=[12, 0, 0])
        a.set(109, at=[0.2, 2.1, 6.0], turn=[-9, 5, 0], waist=[1, 1, 0], chest=[-3, 1, 0], hips=[3, -1, 0], neck=[5, 0, 0],
              head=[16, -2, -2])
        lie = dict(at=[0.0, 0.7, 6.2], turn=[-12, 0, 0], waist=[2, 0, 0], chest=[-2, 0, 0], hips=[4, 0, 0], neck=[8, 0, 0],
                   head=[20, -4, -4], tail_1=[14, 4, 0], tail_2=[4, 2, 0], tail_3=[2, 0, 0])
        a.set(118, **lie)
        low1 = {"t": 118, "to": 118, "on": "me", "at": [-3.0, 4.6, -7.2], "R": None, "flex": [20.0, 10.0, 0.0]}
        a.paws["fr"].append(low1)
        a.length = 118
        a.pole("fl", 93, [0.28, 0.0, 1.0])
        a.pole("fl", 117, [1.0, 0.2, 1.0])
        a.pole("fr", 84, [-1.0, 0.2, 1.0])
        for g, s in (("hl", 1.0), ("hr", -1.0)):
            a.pole(g, 92, [s * 0.6, 0.0, 1.0])
            a.pole(g, 116, [s * 1.0, 0.3, 0.6])
        fit(a, 118, paws=[low1], evals=400, say=say)
        fit(a, 91, paws=[kept], say=say)
        fit(a, 101, say=say)
        fit(a, 109, say=say)
        mend(a, 1, 118, say=say)
        if upto > 118:
            self.meal(a, 118, {b: v for b, v in a.read(118).items() if b in lie}, start, upto=upto)
        return a

    def meal(self, a, t0, lie, start, first=True, upto=999, holds=None, rise=None):
        """Lying with the chunk (his body as lie): he eats it, licks both paws and his lips, and gets up onto start's holds
        (rise: the tick, from t0, he starts to). Ticks count from t0. first: he starts with it in his right paw's claws and
        takes the first bite from that one paw (raid A); else he has laid it between both front paws (raid B)."""
        say = self.say
        T = lambda t: t0 + t
        holds = holds or {"fl": [3.5, 0, -6.0], "fr": [-3.5, 0, -6.0]}
        toes = {"fl": [-0.1, 0, -1], "fr": [0.1, 0, -1]}
        plus = lambda d, **more: {b: [x + y for x, y in zip(d[b], more.get(b, [0, 0, 0]))] for b in d}
        pose = lambda **more: {b: list(more.get(b, v)) for b, v in lie.items()}
        now = lambda t: {b: v for b, v in a.read(t).items() if b in lie}

        def face(t, jaw=None, blink=0.0, look=(0.0, 0.0), tongue=None):
            a.set(t, lid_l=[0, -0.54 * blink, 0], lid_r=[0, -0.54 * blink, 0], pupil_l=[0.13 * look[0], 0.065 * look[1], 0],
                  pupil_r=[0.13 * look[0], 0.065 * look[1], 0])
            if jaw is not None:
                a.set(t, jaw=[jaw, 0, 0])
            if tongue is not None:
                a.set(t, tongue_out=[tongue[0]], tongue=[tongue[1], tongue[2] if len(tongue) > 2 else 0, 0])
        me = lambda t, to, at, flex=None, R=None, stop=True: {"t": T(t), "to": T(to), "on": "me", "at": list(at), "R": R, "flex": flex,
                                                              "stop": stop}
        fr, fl = a.paws["fr"], a.paws["fl"]
        chewing = []                                # (from, to): his jaws at work
        a.says += [(T(4), "A bite"), (T(14), "He chews"), (T(29), "Another, both paws to it" if first else "Another"),
                   (T(49), "The rest into his jaws"), (T(93), "He licks his right paw clean"), (T(146), "And his left"),
                   (T(189), "And his lips"), (T(206), "Up again")]
        if first:
            # the first bite, from the one paw
            a.length = T(6)
            a.set(T(6), **pose(**BITE))
            face(T(2), jaw=3, look=(0, -0.6))
            face(T(6), jaw=16, look=(0, -0.9))
            up = me(5, 9, *HELD["fr"])
            fr.append(up)
            a.tooth.append((T(5), T(9)))
            fit(a, T(6), bones=("chest", "neck", "head"), paws=[up], evals=400, say=say)
            eats = now(T(6))
            a.set(T(8), **eats)
            face(T(9), jaw=4, blink=0.5, look=(0, -0.9))
            a.bites.append(T(9))
            a.marks[T(9)] = "bite"
            a.honey += [(T(9), "face", 0.5)]
            # he pulls his mouthful off and chews it, the chunk let down a little
            a.set(T(13), **plus(eats, **PULL))
            face(T(13), jaw=3, blink=0.2)
            held = me(15, 22, vadd(up["at"], [-0.2, -0.6, 0.3]), flex=list(up["flex"]))
            fr.append(held)
            a.set(T(18), **pose(**CHEW))
            a.length = T(24)
            fit(a, T(13), bones=("neck", "head"), say=say)
            fit(a, T(18), bones=("neck", "head", "chest"), paws=[held], say=say)
            chewing.append((T(13), T(26)))
            a.set(T(24), **now(T(18)))
            fl[-1]["to"] = T(17)
        else:
            # he lies with it in his jaws, between his front paws: they take hold of it and the first bite is theirs
            a.length = T(6)
            a.set(T(6), **pose(**BITE))
            face(T(6), jaw=14, look=(0, -0.9))
            hug = [me(5, 10, *HELD["fr"]), me(5, 10, HELD["fl"][0], R=P.paw_turn(*HELD["fl"][1], hook=12))]
            fr.append(hug[0])
            fl.append(hug[1])
            a.chunk.append([T(6), "leg_fr_paw", ([-2.4, -1.1, -5.4], [0, 10, 0]), 4])
            a.honey += [(T(5), "fr", 0.8), (T(5), "fl", 1.0)]
            a.tooth.append((T(6), T(10)))
            a.both.append((T(6), T(35), "fl"))
            fit(a, T(6), bones=("chest", "neck", "head"), paws=hug, evals=600, say=say)
            eats = now(T(6))
            a.set(T(8), **eats)
            face(T(10), jaw=4, blink=0.5, look=(0, -0.9))
            a.bites.append(T(10))
            a.marks[T(10)] = "bite"
            a.set(T(13), **plus(eats, **PULL))
            face(T(13), jaw=3, blink=0.2)
            lower = [dict(copy.deepcopy(e), t=T(15), to=T(22)) for e in hug]
            for e, k in zip(lower, ("fr", "fl")):
                e["at"] = vadd(e["at"], [0.0, -0.4, 0.3])
                a.paws[k].append(e)
            a.set(T(18), **pose(**CHEW))
            a.length = T(24)
            fit(a, T(13), bones=("neck", "head"), say=say)
            fit(a, T(18), bones=("neck", "head", "chest"), paws=lower, say=say)
            chewing.append((T(13), T(26)))
            a.set(T(24), **now(T(18)))
        # the second bite, both paws to it
        a.length = T(33)
        if first:
            two = me(26, 35, *HELD["fr"])
            join = me(25, 35, HELD["fl"][0], R=P.paw_turn(*HELD["fl"][1], hook=12))
            a.both.append((T(26), T(36), "fl"))
            a.honey += [(T(26), "fl", 0.75)]
        else:
            two, join = [dict(copy.deepcopy(e), t=T(26), to=T(35)) for e in hug]
        fr.append(two)
        fl.append(join)
        a.pole("fl", T(16), [1.0, 0.2, 1.0])
        a.tooth.append((T(29), T(33)))
        a.set(T(30), **pose(**BITE))
        face(T(24), jaw=3, look=(0, -0.6))
        face(T(29), jaw=16, look=(0, -0.9))
        fit(a, T(30), bones=("chest", "neck", "head"), paws=[two, join], evals=500, say=say)
        eats = now(T(30))
        a.set(T(32), **eats)
        face(T(33), jaw=4, blink=0.6, look=(0, -0.9))
        a.bites.append(T(33))
        a.marks[T(33)] = "bite"
        a.honey += [(T(33), "face", 0.75)]
        low = [dict(copy.deepcopy(e), t=T(40), to=T(50)) for e in (two, join)]     # held on lower while he chews
        for e, k in zip(low, ("fr", "fl")):
            e["at"] = vadd(e["at"], [0.0, -0.4, 0.3])
            a.paws[k].append(e)
        a.both.append((T(40), T(50), "fl"))
        a.length = T(50)
        a.set(T(37), **plus(eats, **{b: side_of(v) for b, v in PULL.items()}))
        a.set(T(42), **pose(**{b: side_of(v) for b, v in CHEW.items()}))
        a.set(T(50), **pose(neck=[-10, -2, 0], head=[34, -4, -4]))
        fit(a, T(42), bones=("neck", "head", "chest"), paws=low, say=say)
        fit(a, T(37), bones=("neck", "head"), say=say)
        chewing.append((T(37), T(52)))
        # the rest into his jaws
        a.length = T(58)
        last = [dict(copy.deepcopy(e), t=T(54), to=T(58)) for e in (two, join)]
        for e, k in zip(last, ("fr", "fl")):
            a.paws[k].append(e)
        a.both.append((T(54), T(57), "fl"))
        a.set(T(55), **eats)
        a.set(T(58), **eats)
        face(T(51), jaw=3)
        face(T(55), jaw=17, look=(0, -0.9))
        face(T(59), jaw=9, blink=0.4)
        a.tooth.append((T(54), T(57)))
        a.chunk.append([T(58), "jaw", JAWS, 5])
        a.honey += [(T(58), "face", 1.0)]
        for k, t in (("fl", 68), ("fr", 74)):
            a.hold(k, T(t), T(94) if k == "fr" else T(150), holds[k], toe=toes[k], splay=10)
        a.length = T(94)
        a.set(T(66), **pose(neck=[-4, 6, 0], head=[2, 17, 12]))
        a.set(T(76), **pose(neck=[-6, 6, 0], head=[0, 19, 14]))
        a.set(T(86), **pose(neck=[-4, -5, 0], head=[2, -15, -11]))
        a.set(T(90), **pose(neck=[-11, -1, 0], head=[-9, -3, 0]))     # he tosses it back and swallows
        a.set(T(94), **pose(neck=[0, 0, 0], head=[10, 0, 0]))
        face(T(80), jaw=7, blink=0.5)
        face(T(88), jaw=9, blink=0.2)
        face(T(91), jaw=2, blink=0.8)
        face(T(94), jaw=0, blink=0.0)
        a.bites += [T(76), T(90)]
        a.marks[T(76)] = "bite"
        a.marks[T(90)] = "swallow"
        for t in (66, 76, 86, 90, 94):
            fit(a, T(t), bones=("neck", "head"), evals=160, say=say)
        chewing.append((T(62), T(88)))
        # his paws, one and then the other: the pads turned up, his head round to them, the tongue drawn along to the claws
        t = 102
        for k, s, strokes in (("fr", -1.0, 4), ("fl", 1.0, 3)):
            side = lambda v: [v[0], -s * v[1], -s * v[2]]
            a.length = T(t + 12 * strokes)
            lick = pose(neck=side([-20.0, 13.8, 8.6]), head=side([78.7, 8.0, 6.0]))
            spot = me(t - 1, t + 12 * strokes - 5, [s * 2.0, 3.0, -7.4], flex=side([5.0, 26.0, -19.0]))
            a.paws[k].append(spot)
            a.pole(k, T(t - 7), [s * 1.0, 0.2, 1.0])
            a.licks.append((T(t), T(t + 6), k))
            a.set(T(t), **lick)
            face(T(t), jaw=12, blink=0.5, look=(-0.2 * s, -0.8), tongue=(1.3, -4))
            fit(a, T(t), bones=("chest", "neck", "head"), paws=[spot], evals=600, say=say)
            l0 = now(T(t))
            a.set(T(t + 6), **plus(l0, neck=[-6.0, 0, 0], head=[-7.0, 0, 0]))
            face(T(t + 6), jaw=11, blink=0.6, look=(-0.2 * s, -0.8), tongue=(1.3, -8))
            fit(a, T(t + 6), bones=("neck", "head"), also=(T(t + 2), T(t + 4)), say=say)
            l1 = now(T(t + 6))
            a.set(T(t + 9), **plus(l1, neck=[-4, 0, 0], head=[-12, 0, 3 * s]))
            face(T(t + 9), jaw=3, blink=0.2, look=(-0.1 * s, -0.5), tongue=(0.0, 0))
            fit(a, T(t + 9), bones=("neck", "head"), say=say)
            up9 = now(T(t + 9))
            face(T(t - 4), jaw=2, tongue=(0.0, 0))
            for n in range(1, strokes):
                c = t + 12 * n
                a.set(T(c), **l0)
                a.set(T(c + 6), **l1)
                a.set(T(c + 9), **up9)
                face(T(c), jaw=12, blink=0.5, look=(-0.2 * s, -0.8), tongue=(1.3, -4))
                face(T(c + 6), jaw=11, blink=0.6, look=(-0.2 * s, -0.8), tongue=(1.3, -8))
                face(T(c + 9), jaw=3, blink=0.2, look=(-0.1 * s, -0.5), tongue=(0.0, 0))
                a.licks.append((T(c), T(c + 6), k))
            had = a.honeyed(T(t))[k]
            for n in range(strokes):
                a.honey.append((T(t + 12 * n + 5), k, had * (1 - (n + 1) / strokes)))
                a.marks[T(t + 12 * n)] = "lick"
            end = t + 12 * strokes
            if k == "fr":
                a.hold("fr", T(end + 3), T(999), holds["fr"], toe=toes["fr"], splay=10)
                t = end + 6
                fl[-1]["to"] = T(t - 7)
            else:
                a.hold("fl", T(end + 3), T(999), holds["fl"], toe=toes["fl"], splay=10)
        # his lips, twice round
        e = end + 4
        a.length = T(e + 18)
        a.set(T(e), **pose(neck=[0, 0, 0], head=[4, 2, 0]))
        a.set(T(e + 16), **pose(neck=[-2, 4, 0], head=[2, 6, 0]))
        fit(a, T(e), bones=("neck", "head"), evals=160, say=say)
        fit(a, T(e + 16), bones=("neck", "head"), evals=160, say=say)
        face(T(e), jaw=2, tongue=(0.0, 0))
        for n, s in ((0, 1.0), (1, -1.0)):
            c = e + 2 + 7 * n
            face(T(c + 2), jaw=8, blink=0.5, tongue=(1.6, -22, 18 * s))
            face(T(c + 4), jaw=6, blink=0.4, tongue=(1.8, -30, -14 * s))
            face(T(c + 6), jaw=1, blink=0.0, tongue=(0.0, 0, 0))
            a.honey.append((T(c + 4), "face", 0.5 - 0.5 * n))
            a.marks[T(c + 2)] = "lips"
        a.over.append(Chew(chewing))
        # up again, onto the holds he came with
        r = e + 18
        a.sits = [(x, min(y, T(r + 8))) for x, y in a.sits]
        end = r + 28
        a.set(T(r + 8), at=vadd(lie["at"], [0, 2.4, 0]), turn=[-3, 0, 0], waist=[0, 0, 0], chest=[-2, 0, 0], hips=[0, 0, 0],
              neck=[0, 4, 0], head=[4, 4, 0])
        a.finish(T(end), start, rise or {"fl": (T(r + 8), T(r + 14)), "hr": (T(r + 13), T(r + 18)), "fr": (T(r + 18), T(r + 23)),
                                         "hl": (T(r + 22), T(r + 27))})
        fit(a, T(r + 8), say=say)
        a.said_rise = T(r)
        mend(a, T(1), T(end) - 1, say=say)
        return a

    # raid B ---------------------------------------------------------------------------------------------------------------
    def raid_b(self, upto=999):
        """Raid B on the bark: clinging beside the comb (on his left) he hooks his left claws into it, heaves
        twice and rips a chunk off, takes it in his jaws and has all four paws back on the bark, ready to climb down."""
        say = self.say
        _, lift = self.m.hitches(self.clips, self.m.H)
        sh, S = R.trunk_shape(self.m.H + lift)
        start = self.clips["haul"]["ticks"][0]
        a = Act("B", self.badger, sh, S, start)
        here = a.read(0)
        plus = lambda d, **more: {b: [x + y for x, y in zip(d[b], more.get(b, [0, 0, 0]))] for b in d}
        pose = {b: here[b] for b in SPINE + ("tail_1", "tail_2", "tail_3")}
        a.says += [(0, "The honey: he smells it"), (16, "He feels for the comb"), (28, "He draws back"), (34, "Claws into the comb"), (38, "He heaves at it"),
                   (52, "A chunk torn off"), (60, "Into his jaws"), (74, "A new grip, to climb down")]
        # he smells it, his head turned to it
        a.set(9, **plus(pose, neck=[10, -26, 0], head=[8, -26, -4], chest=[0, -4, 0]))
        a.over.append(Nod("head", [2.5, 0, 0], [(4, 9), (9, 14)]))
        a.set(18, **plus(pose, neck=[12, -20, 0], head=[8, -18, -4], chest=[-2, -5, 0]))
        # his left paw to the comb's near edge: the plates' own edges, from out beside him
        spot = lambda down, out, deep: S.model([-1.0 - out * PX, sh.hull[4] - down * PX, sh.hull[2] + deep * PX])
        # his claws go in once and stay where they went in (a rake down the comb's steps had them now out of the wax, now too
        # deep: two tries, 2026-12-12)
        claw = self.hooked(sh, S, "fl", lambda down, out, deep: spot(down, 5.6 + out, deep), 11.6)
        lean = plus(pose, at=[-0.4, 0.6, -0.6], turn=[0, 0, 3], chest=[-5, -8, 0], neck=[10, -8, 0], head=[8, -14, -6], tail_1=[4, 4, 0])
        a.paws["fl"][-1]["to"] = 14
        a.paws["fl"].append(claw)
        a.claws.append((34, 52, "fl"))
        a.pole("fl", 14, [1.0, 0.5, 0.4])
        a.pole("fl", 34, [0.7, 0.8, 0.6])
        a.length = 52
        a.set(34, **lean)
        fit(a, 34, paws=[claw], evals=1400, scale=1.6, drift=0.3, say=say)      # (a turn his wrist can make: it stops short of flat to a wall)
        hit = {b: v for b, v in a.read(34).items() if b in pose}
        out_of = mat_vec(claw["R"], [0.0, 1.0, 0.0])
        above = {"t": 22, "to": 25, "on": "shape", "at": vadd(claw["at"], vadd(sc(out_of, 1.4), [-0.9, 0.8, 0.2])), "R": claw["R"], "flex": None, "stop": True}
        wound = {"t": 30, "to": 30, "on": "chest", "at": [5.0, 6.4, -6.0], "R": euler([-30, -10, -10]), "flex": None, "stop": True}
        k = next(i for i, e in enumerate(a.paws["fl"]) if e is claw)
        a.paws["fl"][k:k] = [above, wound]
        a.set(23, **plus(hit, at=[0.1, -0.2, 0.2], chest=[1, 2, 0], head=[2, 0, 0]))
        a.set(30, **plus(hit, at=[-0.3, 0.2, 0.2], turn=[0, 0, 2], chest=[-4, 7, -3], neck=[0, 4, 0], head=[0, 4, 0]))
        fit(a, 23, paws=[above], say=say)
        fit(a, 30, paws=[wound], say=say)
        # two heaves, his weight back and down on it, his eyes shut and his face turned from the bees; the second rips it off
        a.marks[34], a.marks[52] = "hit", "tear"
        a.chunk.append([52, "leg_fl_paw", ([2.4, -1.1, -5.4], [0, -10, 0]), 0])
        a.set(40, **plus(hit, at=[-0.3, 0.4, 0.9], turn=[-2, 1, 3], chest=[-4, 4, 0], neck=[-4, 14, 0], head=[-6, 14, 4], tail_1=[4, 0, 0]))
        fit(a, 40, say=say)
        a.set(44, **plus(hit, at=[-0.1, 0.1, 0.2], turn=[0, 0, 1], chest=[-1, 2, 0], neck=[-3, 13, 0], head=[-4, 14, 4]))
        fit(a, 44, say=say)
        a.set(50, **plus(hit, at=[-0.4, 0.5, 1.1], turn=[-2, 1, 3], chest=[-5, 4, 0], neck=[-6, 16, 0], head=[-8, 16, 4], tail_1=[7, 0, 0]))
        fit(a, 50, also=(52,), evals=500, say=say)
        raked = {b: v for b, v in a.read(50).items() if b in pose}
        for t, v in ((26, 0.2), (34, 0.7), (40, 0.9), (54, 0.9), (60, 0.2)):
            a.set(t, lid_l=[0, -0.54 * v, 0], lid_r=[0, -0.54 * v, 0], brow_l=[3, 0, -3], brow_r=[3, 0, 3])
        for t, v in ((28, 0), (34, 6), (52, 8), (56, 4)):
            a.set(t, jaw=[v, 0, 0])
        a.honey += [(52, "fl", 1.0)]
        # it comes away: he jolts back with it, then brings it round to his mouth
        a.length = 58
        a.set(56, **plus(raked, at=[-0.8, 0.8, 0.4], turn=[-4, 3, 4], chest=[-8, 6, 2], neck=[-2, -10, 0], head=[4, -14, 0], tail_1=[-6, 10, 0], tail_2=[0, 8, 0]))
        jolt = {"t": 56, "to": 57, "on": "chest", "at": [4.4, 4.8, -6.6], "R": euler([8, -6, 0]), "flex": None, "stop": True}
        a.paws["fl"].append(jolt)
        fit(a, 56, paws=[jolt], say=say)
        a.length = 66
        a.set(64, **plus(pose, at=[0.0, 0.8, 0.0], turn=[-4, 0, 0], chest=[-8, 0, 0], neck=[6, 0, 0], head=[50, 0, 0]))
        a.set(64, jaw=[17, 0, 0], brow_l=[2, 0, -2], brow_r=[2, 0, 2], lid_l=[0, -0.1, 0], lid_r=[0, -0.1, 0])
        mouth = {"t": 63, "to": 67, "on": "me", "at": [2.5, 5.0, -7.6], "R": None, "flex": side_of(HELD["fr"][1]), "stop": True}
        a.paws["fl"].append(mouth)
        a.pole("fl", 57, [1.0, 0.4, 0.8])
        a.pole("fl", 68, [1.0, 0.4, 0.8])
        a.tooth.append((63, 66))
        fit(a, 64, paws=[mouth], evals=700, say=say)
        takes = {b: v for b, v in a.read(64).items() if b in pose}
        a.set(66, **takes)
        a.set(68, jaw=[9, 0, 0])
        a.chunk.append([67, "jaw", JAWS, 5])
        a.honey += [(67, "face", 0.5)]
        a.marks[67] = "bite"
        # his paw back on the bark, the chunk in his jaws: as the climb down begins, his head up from the bark with it
        carry = plus(pose, **CARRY)
        a.length = 90
        a.set(74, **plus(carry, at=[0, 0.4, 0], neck=[-4, 4, 0], head=[0, 6, 4]))
        for k in ("fl",):
            a.paws[k].append(dict(copy.deepcopy(a.paws[k][0]), t=78, to=90))
            a.pole(k, 78, list(start["poles"][k]))
        a.pole("fl", 90, list(start["poles"]["fl"]))
        a.set(90, **carry)
        a.set(90, jaw=[9, 0, 0], brow_l=here["brow_l"], brow_r=here["brow_r"], lid_l=[0, 0, 0], lid_r=[0, 0, 0])
        for t in TAGS:
            a.paws[t][-1]["to"] = 90
        fit(a, 74, say=say)
        mend(a, 1, 89, say=say)
        return a

    def hooked(self, sh, S, tag, spot, down):
        """A paw's entry (Act.paws, tick 34 to 52) with its claws hooked in the comb's near edges this far down: of the turns
        and depths near the approved pose's, the one with its claws about 0.7 px in the wax and its pads out of it."""
        piv = self.badger.bones[LEGS[tag][2]]["pivot"]
        pts = [(vsub(q, piv), k) for q, k in self.badger.pts[LEGS[tag][2]]]
        best = None
        for hook in (25, 35, 45, 55):
            for yaw in (-12, 0, 12):
                Rc = mat_mul(euler([0, 0, yaw]), P.paw_turn([-0.1, 0.8, -0.6], [0.86, -0.15, -0.5], hook=hook))
                tip = mat_vec(Rc, [0.0, -0.95, -2.9])
                for o in (-0.8, -0.4, 0.0, 0.4, 0.8):
                    for j in range(16):
                        at = vsub(spot(down, o, 0.4 + 0.2 * j), tip)
                        d = {"claw": 0.0, "pad": 0.0}
                        for q, k in pts:
                            w = S.world(vadd(at, mat_vec(Rc, q)))
                            if k in d and sh.near_comb(w):
                                d[k] = max(d[k], sh.depth(w, comb=True))
                        c = abs(d["claw"] - 0.7) + 8 * max(0.0, d["pad"] - 0.02) + 0.02 * abs(o) + 0.004 * abs(hook - 30) + 0.004 * abs(yaw)
                        if best is None or c < best[0]:
                            best = (c, at, Rc, d)
        self.say("   hooked %.1f px down: claws %.2f px in, pads %.2f" % (down, best[3]["claw"], best[3]["pad"]))
        return {"t": 34, "to": 52, "on": "shape", "at": best[1], "R": best[2], "flex": None, "stop": True}

    def carried_down(self, a):
        """From raid B's last tick to the ground: the climb's own clips (the turn, the hitches down, the hop off) with the
        chunk in his jaws and his head held up with it, laid on raid B's trunk: the ticks, checked."""
        c, S = self.clips, a.S
        dH = S.at[1] - self.m.H
        S_dn = K.shifted(c["trunk_turn"]["down_from"], [0.0, dH, 0.0])
        S_b = c["hop_off"]["S"]
        adv_at, adv_m = c["trunk_down"]["advance"]
        drop = K.frame_after(S_dn, (adv_at, adv_m)).at[1] - S_dn.at[1]
        n = max(1, round((S_b.at[1] - S_dn.at[1]) / drop))
        k = (S_b.at[1] - S_dn.at[1]) / (n * drop)
        ticks = K.lay(c["trunk_turn"], S)[1:]
        for _ in range(n):
            ticks += K.lay(c["trunk_down"], S_dn, scale=k)
            S_dn = K.frame_after(S_dn, (sc(adv_at, k), adv_m))
        ticks += K.lay(c["hop_off"], S_b)
        return self.with_chunk(a.shape, ticks, a.eaten(a.length), a.honeyed(a.length))

    def with_chunk(self, shape, ticks, bites, honey):
        """The climb's laid ticks with the chunk in his jaws and the carrying head, each checked."""
        shape.stage(R.RAIDED if shape.stages else None)
        out, last = [], {}
        helper = Act.__new__(Act)
        helper.badger, helper.rig, helper.shape, helper.tight = self.badger, self.badger.rig, shape, False
        helper.claws = helper.licks = helper.tooth = helper.sits = helper.both = []
        helper.marks = {}
        for tk in ticks:
            pose = copy.deepcopy(tk["pose"])
            for b, d in CARRY.items():
                if b in ("neck", "head"):
                    pose[b] = dict(pose.get(b, {}), rotation=vadd(pose.get(b, {}).get("rotation", [0, 0, 0]), d))
            pose["jaw"] = dict(pose.get("jaw", {}), rotation=[9.0, 0.0, 0.0])
            tk = dict(tk, pose=pose, honey=dict(honey), mark=None, comb=1)
            B, Rb = self.badger.rig.bone_world(pose, "jaw")
            at, turn = JAWS
            tk["chunk"] = {"at": tk["frame"].world(vadd(B, mat_vec(Rb, vsub(at, self.badger.bones["jaw"]["pivot"])))),
                           "m": mat_mul(tk["frame"].m, mat_mul(Rb, euler(turn))), "bites": bites, "by": "jaw"}
            tk["rows"] = A.check(helper, 0, tk, last)
            out.append(tk)
        return out

    def stand(self, S, at=None):
        """He stands as the hop off leaves him, in frame at (S itself if none given), as a baked tick in S's terms."""
        c = self.clips["hop_off"]
        _, foot = R.foot_shape()
        clip = K.bake("stand", K.lay(c, c["S"])[-1:], foot)
        return K.bake("stand", K.lay(clip, at or S), S)["ticks"][0]

    def with_it(self, a):
        """The act begins as the climb down left him: the chunk in his jaws, his head up with it, honey on him."""
        here = a.read(0)
        a.chunk.append([0, "jaw", JAWS, 0])
        a.honey += [(0, "fl", 1.0), (0, "face", 0.5)]
        a.set(0, jaw=[9, 0, 0], neck=vadd(here["neck"], CARRY["neck"]), head=vadd(here["head"], CARRY["head"]))

    def turn_b(self):
        """Landed with his nose to the trunk and the chunk in his jaws, he turns away from it on the spot, his head first,
        two rounds of steps: (the act, the frame he ends standing in)."""
        say = self.say
        sh, S = R.foot_shape()
        a = Act("Bturn", self.badger, sh, S, self.stand(S))
        self.with_it(a)
        a.says += [(0, "Down, with the chunk in his jaws"), (6, "He turns away from the tree with it")]
        first = {b: v for b, v in a.read(0).items() if b in SPINE}
        turned = lambda w: P.Frame(S.at, *[list(c) for c in zip(*mat_mul(S.m, A.body_turn([0.0, TURN * w, 0.0])))])
        n = 44
        for t in range(4, n, 4):
            w = A.smoothstep(0.0, n, t) * 0.5 + 0.5 * t / n
            lead = math.sin(math.pi * t / n)
            a.set(t, at=mat_vec(A.body_turn([0.0, TURN * w, 0.0]), first["at"]), turn=vadd(first["turn"], [0.0, TURN * w, 0.0]))
            a.set(t, chest=vadd(first["chest"], [0, 9 * lead, 0]), hips=vadd(first["hips"], [0, -6 * lead, 0]),
                  neck=vadd(first["neck"], [0, 16 * lead, 0]), head=vadd(first["head"], [-2 * lead, 12 * lead, 3 * lead]))
        mid = self.stand(S, turned(0.5))
        for k, t in (("fr", 5), ("hl", 9), ("fl", 13), ("hr", 17)):
            p = mid["paws"][k]
            a.paws[k][-1]["to"] = t
            a.paws[k].append({"t": t + 5, "to": t + 19, "wood": {"wrist": K.to_world(S, p["wrist"]), "R": mat_mul(S.m, p["R"]),
                                                                  "n": mat_vec(S.m, p["n"])}})
        S2 = turned(1.0)
        a.finish(n, self.stand(S, S2), {"fr": (23, 28), "hl": (27, 32), "fl": (31, 36), "hr": (35, 40)})
        end = a.read(n)
        a.set(n, jaw=[9, 0, 0], neck=vadd(end["neck"], CARRY["neck"]), head=vadd(end["head"], CARRY["head"]))
        mend(a, 1, n - 1, say=say)
        return a, S2

    def meal_b(self, S=None, upto=999):
        """Raid B's meal: standing with the chunk in his jaws (in frame S; any flat ground will do), he lies down, eats it
        between his front paws, licks them and gets up, standing as he did."""
        say = self.say
        sh, foot = R.foot_shape()
        S = S or foot
        start = self.stand(S)
        a = Act("Bmeal", self.badger, sh, S, start)
        self.with_it(a)
        a.says += [(0, "He lies down with it")]
        for k, t0, t1, at in (("hl", 2, 7, [3.4, 0, 7.0]), ("hr", 6, 11, [-3.4, 0, 7.0]), ("fl", 10, 15, [3.4, 0, -5.4]),
                              ("fr", 14, 19, [-3.4, 0, -5.4])):
            a.paws[k][-1]["to"] = t0
            a.hold(k, t1, 999, at, toe=[0, 0, -1], splay=20 if k[0] == "h" else 10)
        a.set(8, at=[0, 3.5, 6.3], neck=[-6, 0, 0], head=[4, 0, 0], jaw=[9, 0, 0])
        lie = dict(at=[0.0, 0.8, 6.2], turn=[-10, 0, 0], waist=[2, 0, 0], chest=[-2, 0, 0], hips=[4, 0, 0], neck=[-8, 0, 0],
                   head=[16, 0, 0], tail_1=[12, 4, 0], tail_2=[4, 2, 0], tail_3=[2, 0, 0])
        a.set(24, **lie)
        a.sits.append((12, 999))
        for g, s in (("hl", 1.0), ("hr", -1.0)):
            a.pole(g, 7, a.poles[g][0][1])
            a.pole(g, 22, [s * 1.0, 0.3, 0.6])
        for g, s in (("fl", 1.0), ("fr", -1.0)):
            a.pole(g, 12, a.poles[g][0][1])
            a.pole(g, 24, [s * 1.0, 0.2, 1.0])
        a.length = 24
        fit(a, 24, evals=400, say=say)
        mend(a, 1, 24, say=say)
        for k in ("fl", "fr"):
            a.paws[k][-1]["to"] = 26
        self.meal(a, 26, {b: v for b, v in a.read(24).items() if b in lie}, start, first=False,
                  holds={"fl": [3.4, 0, -5.4], "fr": [-3.4, 0, -5.4]})
        return a


# --- the whole raids ------------------------------------------------------------------------------------------------------
NAMES = ("A0", "A4", "A8", "B")
LISTS = ("chunk", "bites", "honey", "says", "licks", "tooth", "claws", "sits", "both")


def kept(a):
    """A finished act's keys as plain numbers (for KEYS_FILE)."""
    trim = lambda v: round(v, 5) if isinstance(v, float) else {k: trim(x) for k, x in v.items()} if isinstance(v, dict) else [
        trim(x) for x in v] if isinstance(v, (list, tuple)) else v
    paws = {g: [{k: v for k, v in e.items() if k not in ("R0", "turned")} for e in es] for g, es in a.paws.items()}
    return trim(dict({k: getattr(a, k) for k in LISTS}, length=a.length, poles=a.poles, paws=paws, marks=[[t, v] for t, v in a.marks.items()],
                     body=[[b, i, ks] for (b, i), ks in a.body.items()], over=[f.kept() for f in a.over],
                     life=[[t, [m[k] for k in L.KEYS], g] for t, (m, g) in a.life.items()]))


def again(name, d, badger, shape, S, start):
    """The act kept as d."""
    a = Act(name, badger, shape, S, start)
    for k in LISTS:
        setattr(a, k, d[k])
    a.length, a.poles, a.paws = d["length"], d["poles"], d["paws"]
    a.marks = {t: v for t, v in d["marks"]}
    a.body = {(b, i): ks for b, i, ks in d["body"]}
    a.over = [{"Nod": Nod, "Chew": Chew}[f[0]](*f[1:]) for f in d["over"]]
    a.life = {t: (dict(zip(L.KEYS, m)), g) for t, m, g in d["life"]}
    return a


def kept_act(r, name):
    """The raid's own act (A0, A4, A8; B on the bark) as the kept keys have it."""
    had = json.loads(KEYS_FILE.read_text(encoding="utf-8"))[name]["raid"]
    if name == "B":
        return again(name, had, r.badger, *R.trunk_shape(r.m.H + r.m.hitches(r.clips, r.m.H)[1]), r.clips["haul"]["ticks"][0])
    low = int(name[1:])
    return again(name, had, r.badger, *R.limb_shape(low, ahead=AHEAD[low]), r.clips["limb_up"]["ticks"][0])


def whole(name, say=print, fresh=False):
    """One raid whole, with the life in it, every tick checked: {"name", "parts": [(part, how many ticks)], "ticks",
    "shape", "S", "act", "keys"}. name: A0, A4, A8 (the comb's top that far under his feet, px) or B. From the kept keys
    (KEYS_FILE), or made anew (fresh)."""
    r = Raid(say)
    had = None if fresh or not KEYS_FILE.exists() else json.loads(KEYS_FILE.read_text(encoding="utf-8")).get(name)
    if name[0] == "A":
        low = int(name[1:])
        if had:
            a = kept_act(r, name)
        else:
            a = enliven(r.raid_a(low), r.unit, say)
        return {"name": name, "parts": [("raid", a.length + 1)], "ticks": staged(a), "shape": a.shape, "S": a.S, "act": a,
                "keys": {"raid": kept(a)}}
    if had:
        foot, S1 = R.foot_shape()
        S2 = P.Frame(S1.at, *[list(c) for c in zip(*mat_mul(S1.m, A.body_turn([0.0, TURN, 0.0])))])
        a = kept_act(r, "B")
        b = again("Bturn", had["turn"], r.badger, foot, S1, r.stand(S1))
        c = again("Bmeal", had["meal"], r.badger, foot, S2, r.stand(S2))
    else:
        a = enliven(r.raid_b(), r.unit, say)
        b, S2 = r.turn_b()
        enliven(b, r.unit, say)
        c = enliven(r.meal_b(S2), r.unit, say)
    down = r.carried_down(a)
    for tk in down:
        tk["what"] = "Down the trunk, tail first, the chunk in his jaws"
    parts = [("raid", staged(a)), ("down", down), ("turn", staged(b)[1:]), ("meal", staged(c)[1:])]
    for part, ticks in parts[2:]:
        for tk in ticks:
            tk["comb"] = 1
    return {"name": name, "parts": [(n, len(t)) for n, t in parts], "ticks": [tk for _, t in parts for tk in t],
            "shape": a.shape, "S": a.S, "S2": S2, "act": a, "keys": {"raid": kept(a), "turn": kept(b), "meal": kept(c)}}


def staged(a):
    ticks = a.judge(a.run())
    for t, tk in enumerate(ticks):
        tk["comb"] = int(t >= a.tear())
    return ticks


def report(w):
    """The faulty ticks of a whole raid, by what and which paw: lines to say."""
    kinds, bad = {}, 0
    for i, tk in enumerate(w["ticks"]):
        rows = [x for x in tk["rows"] if not x["ok"]]
        bad += bool(rows)
        for x in rows:
            kinds.setdefault((x["what"], x.get("paw") or ""), []).append((i, x["value"]))
    out = ["%s: %d of %d ticks faulty" % (w["name"], bad, len(w["ticks"]))]
    for k, v in sorted(kinds.items(), key=lambda kv: -len(kv[1])):
        worst = v if len(v) < 7 else v[:3] + ["..."] + v[-3:]
        out.append("   %s %s, %d: %s" % (k[0], k[1], len(v), worst))
    return out


# --- the page -------------------------------------------------------------------------------------------------------------
SHIFTS = ["lid_l", "lid_r", "pupil_l", "pupil_r", "tongue"]


def cameras(S, auto, comb, wide):
    """Cameras in the shape's px as world blocks: auto [(tick, its place, what it looks at)], comb and wide (place, at)."""
    w = lambda p: [round(v, 3) for v in S.world(p)]
    return {"auto": [[t, w(a), w(b)] for t, a, b in auto], "comb": {"eye": w(comb[0]), "at": w(comb[1])},
            "wide": {"eye": w(wide[0]), "at": w(wide[1])}}


def limb_views(S, low=4):
    d = -low / 3.0            # (looking lower where the comb hangs lower)
    return cameras(S, [(0, [-36, 22, -30], [-3, 3, -1]), (34, [-38, 20, -22], [-3, 2, -1]), (46, [-38, 12, 6], [-5, 1 + d, -1]),
                       (56, [-30, 8 + d, 30], [-6, d, -2]), (82, [-30, 8 + d, 30], [-6, d, -2]), (89, [-42, 14, 20], [-3, 3, -3]), (97, [-42, 15, 2], [-2, 3, -3]),
                       (110, [-28, 12, -26], [0, 4, -6]), (121, [-17, 9, -32], [0, 4, -8]),
                       (208, [-17, 9, -32], [0, 4, -8]), (220, [-14, 8, -30], [-1, 3.5, -8.5]), (262, [-14, 8, -30], [-1, 3.5, -8.5]),
                       (276, [10, 8, -32], [1, 3.5, -8.5]), (306, [10, 8, -32], [1, 3.5, -8.5]), (318, [-8, 12, -34], [0, 4, -7]),
                       (332, [-8, 12, -34], [0, 4, -7]), (352, [-36, 22, -30], [-3, 3, -1])],
                   ([-34, -5, 20], [-6, -1, -3]), ([-60, 34, -50], [-4, -2, 0]))


def trunk_views(w):
    """Raid B's cameras: from above his head while he hooks and heaves, down the trunk with him, then before him as he eats."""
    S, S2 = w["S"], w["S2"]
    near = lambda p, q: (S.world(p), S.world(q))
    keys = [(0,) + near([-30, 30, -18], [3, 3, -1]), (18,) + near([-17, 25, -28], [2.8, 3, -1.5]), (72,) + near([-17, 25, -28], [2.8, 3, -1.5]),
            (90,) + near([-32, 32, -10], [0, 3, 0])]
    t0 = w["parts"][0][1]
    t1 = t0 + w["parts"][1][1]
    for t in list(range(t0 + 12, t1 - 8, 16)) + [t1]:
        mid = w["ticks"][min(t, t1 - 1)]["frame"].world([0.0, 5.0, 0.0])
        keys.append((t, vadd(mid, [-2.4, 0.55, -1.6]), mid))
    t2 = t1 + w["parts"][2][1]
    own = lambda p: S2.world(p)
    keys += [(t2, own([-26, 15, -24]), own([0, 4, -3])), (t2 + 30, own([-18, 9, -32]), own([0, 4, -8])),
             (t2 + 118, own([-18, 9, -32]), own([0, 4, -8])), (t2 + 134, own([-13, 8, -31]), own([-1, 3.5, -8.5])),
             (t2 + 172, own([-13, 8, -31]), own([-1, 3.5, -8.5])), (t2 + 186, own([10, 8, -32]), own([1, 3.5, -8.5])),
             (t2 + 216, own([10, 8, -32]), own([1, 3.5, -8.5])), (t2 + 232, own([-12, 12, -34]), own([0, 4, -6])),
             (len(w["ticks"]) - 1, own([-26, 15, -24]), own([0, 4, -3]))]
    r = lambda p: [round(v, 3) for v in p]
    return {"auto": [[t, r(a), r(b)] for t, a, b in keys], "comb": {"eye": r(S.world([-6, 34, 30])), "at": r(S.world([5, 4, -4]))},
            "wide": {"eye": [-9.0, 4.5, -6.5], "at": [-1.0, 3.4, 0.2]}}


def page_clip(name, label, note, act_ticks, shape, marks=(), views=None, checks="", extra=None):
    r = lambda v, k: [round(c, k) for c in v]
    out = []
    for tk in act_ticks:
        fr, pose = tk["frame"], tk["pose"]
        bad = [x for x in tk["rows"] if not x["ok"]] if "rows" in tk else []
        ch, hy = tk.get("chunk"), tk.get("honey") or {}
        out.append({"at": r(fr.at, 4), "m": [r(row, 5) for row in fr.m],
                    "r": [r(pose.get(b, {}).get("rotation", [0, 0, 0]), 2) for b in K.BONES_SHOWN],
                    "p": [r(pose.get(b, {}).get("position", [0, 0, 0]), 3) for b in SHIFTS],
                    "c": {"at": r(ch["at"], 4), "m": [r(row, 5) for row in ch["m"]], "b": ch["bites"]} if ch else None,
                    "h": [H.step(hy.get(k, 0.0)) for k in ("fr", "fl", "face")], "k": tk.get("comb", 0),
                    "w": [r(tk["paws"][t]["wrist"], 4) for t in TAGS], "g": [int(bool(tk["paws"][t]["holds"])) for t in TAGS],
                    "s": tk.get("what", ""), "bad": ["%s %s %s" % (x["what"], K.C.SAY.get(x.get("paw"), x.get("paw") or ""), x["value"])
                                                    for x in bad]})
    d = {"name": name, "label": label, "note": note, "ticks": out, "marks": list(marks), "views": views or {}, "checks": checks,
         "boxes": shape.page_boxes(), "combs": [[[round(v, 4) for v in b[:6]] + [b[6]] for b in bs] for bs in shape.stages.values()]}
    d.update(extra or {})
    return d


def page(raid, clips, out=OUT, start=None):
    uri = lambda b: "data:image/png;base64," + base64.b64encode(b).decode()
    geo = raid.m.geo
    base = P.model_home()
    blocks = ROOT / P.A / "textures/block"
    paints = {b[6] for c in clips for bs in c["combs"] for b in bs} | {c for _, _, c, _ in Chunk.BOXES}
    data = {"badger": {"bones": geo["bones"], "w": geo["description"]["texture_width"], "h": geo["description"]["texture_height"],
                       "texture": uri((base / P.TEX).read_bytes()), "soft": P.SOFT},
            "bones": K.BONES_SHOWN, "shifts": SHIFTS, "clips": clips,
            "honey": {"bones": H.BONES, "pictures": {k: [uri(b) for b in v] for k, v in H.pictures(geo["bones"], 256, 256).items()}},
            "wax": {p: uri((blocks / ("beehive_%s.png" % p)).read_bytes()) for p in sorted(paints)
                    if (blocks / ("beehive_%s.png" % p)).exists()},
            "chunk": [[[lo, hi, c] for lo, hi, c in Chunk.boxes(n)] for n in range(Chunk.LAST)], "start": start or {}}
    P.build("badger_raid.template.html", data, out)


WORDS = {
    "A0": ("From the limb, comb level with him", "the comb's top level with his feet"),
    "A4": ("From the limb, a quarter block down", "the comb's top a quarter block under his feet"),
    "A8": ("From the limb, half a block down", "the comb's top half a block under his feet"),
    "B": ("From the trunk", ""),
}
NOTE_A = ("<b>From the limb.</b> He smells the honey, steps round, and hangs over the limb's side by his hind claws, %s. He feels "
          "for the comb, winds up and sinks his claws in, pulls twice, and a chunk tears off. He lies down along the limb and eats "
          "it, smaller at each bite, then licks one paw and then the other until the honey is gone.")
NOTE_B = ("<b>From the trunk</b>, where most combs can be reached. He clings beside the comb, hooks his left claws in, heaves twice, and "
          "rips a chunk off. He takes it in his jaws. Then down the trunk tail first with it. At the foot he turns away from the tree, lies "
          "down, and eats it held between his paws, then licks them clean.")


def clip_of(w):
    bad = sum(1 for tk in w["ticks"] if any(not x["ok"] for x in tk["rows"]))
    n = len(w["ticks"])
    label, how = WORDS[w["name"]]
    marks, last = [], None
    for i, tk in enumerate(w["ticks"]):
        if tk.get("what") and tk["what"] != last:
            marks.append([i, tk["what"]])
            last = tk["what"]
    return page_clip(w["name"], label, NOTE_B if w["name"] == "B" else NOTE_A % how, w["ticks"], w["shape"], marks,
                     trunk_views(w) if w["name"] == "B" else limb_views(w["S"], int(w["name"][1:])),
                     "%d ticks, %.0f seconds, %s. Every tick is checked: each paw in reach and holding, no joint bent wrong, no "
                     "gripping paw sliding, nothing inside the wood or himself, the chunk at his paws or mouth, his tongue on the "
                     "paw it licks." % (n, n / 20.0, "%d with a fault" % bad if bad else "none with a fault"))


def main():
    from concurrent.futures import ProcessPoolExecutor
    args = [a for a in sys.argv[1:] if not a.startswith("-")]
    names = [a for a in args if a in NAMES]
    fresh = "--fresh" in sys.argv
    jobs = [(n, fresh and (not names or n in names)) for n in NAMES]
    with ProcessPoolExecutor(2) as ex:
        made = list(ex.map(_whole, jobs))
    KEYS_FILE.write_text(json.dumps({w["name"]: w["keys"] for w in made}, separators=(",", ":")) + "\n", encoding="utf-8")
    for w in made:
        for line in report(w):
            print(line)
    r = Raid(lambda *a: None)
    K.BONES_SHOWN[:] = [b["name"] for b in r.m.geo["bones"]]
    page(r, [clip_of(w) for w in made], start={"play": 1, "clip": "A4"})


def _whole(job):
    return whole(job[0], lambda *a: print(*a, flush=True), job[1])


if __name__ == "__main__":
    main()
