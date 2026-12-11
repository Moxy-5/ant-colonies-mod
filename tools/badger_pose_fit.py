"""Fits one of the badger's raid poses till every check passes (docs/plans/honey-badger-hive-raid.md, step 1).

    python tools/badger_pose_fit.py <pose> [tries] [step] [--spine]

Starts from the pose as tools/badger_raid_poses.py has it (my picture of it) and nudges, a little at a time, the body's
place (up to about step blocks) and turn, each paw's spot and, with --spine, the chest, neck and head (inside their
limits); it keeps whatever lowers the faults (each fault scored by how far past its line it is) and prints the best:
the numbers to copy into the pose, and any fault left. About 1.3 s a try; 150 to 250 tries settle most poses.
A pose the search cannot clear is a wrong picture: change the pose (where he lies, which paw holds), not the lines.
"""
import copy
import json
import math
import random
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import badger_raid_poses as P  # noqa: E402

samples = json.loads(P.SAMPLES.read_text(encoding="utf-8"))
trees = [P.Tree(samples[i]) for i in P.PICKED]
base = P.model_home()
geo = json.loads((base / P.GEO).read_text(encoding="utf-8"))["minecraft:geometry"][0]
badger = P.Badger(geo["bones"], P.load_rig_class()(geo["bones"]))
name = sys.argv[1]
evals = int(sys.argv[2]) if len(sys.argv) > 2 else 160
scale = float(sys.argv[3]) if len(sys.argv) > 3 else 0.06
SPINE = "--spine" in sys.argv
spec0 = [s for s in P.specs(trees) if s["name"] == name][0]
tree = trees[spec0["tree"]]


def num(v):
    m = re.findall(r"-?\d+(?:\.\d+)?", str(v))
    return [float(x) for x in m]


def excess(r):
    w, v = r["what"], r["value"]
    if r["ok"]:
        return 0.0
    if w == "reach":
        return v - 0.05
    if w in ("elbow", "knee"):
        n = num(v)[0]
        return max(0.0, n - 150) / 10 + (3.0 if "FORWARD" in v else 0.0)
    if w in ("wrist", "ankle"):
        a, b, c = num(v)
        return (max(0, abs(a) - 90) + max(0, abs(b) - 50) + max(0, abs(c) - 55)) / 10
    if w == "touching":
        return 10.0 if v == "no wood" else v - 0.5
    if w == "pads in":
        return v - 0.1
    if w == "claws in":
        return v - 0.9
    if w == "in himself":
        return 0.5 * v
    if w in ("tongue on the paw", "chunk in the jaws", "on the chunk"):
        return v - {"tongue on the paw": 0.6, "chunk in the jaws": 1.0}.get(w, 0.5)
    if w == "paws holding":
        return 3.0 * (num(r["line"])[0] - v)
    if w == "claws in the comb":
        return (0.2 - v) * 3 if v < 0.2 else v - 1.2
    if w == "chunk in the wood":
        return v - 0.3
    if w == "body in the wood":
        return v
    return 1.0


def rotate(v, axis, deg):
    a = math.radians(deg)
    k = P.unit(axis)
    c, s = math.cos(a), math.sin(a)
    return P.vadd(P.vadd(P.sc(v, c), P.sc(P.cross(k, v), s)), P.sc(k, P.dot(k, v) * (1 - c)))


def apply(moves):
    spec = copy.deepcopy(spec0)
    fr = spec["frame"]
    x, y, z = [list(c) for c in zip(*fr.m)]
    yaw, pitch, roll = moves["rot"]
    for ang, ax in ((yaw, [0, 1, 0]), (pitch, x), (roll, z)):
        if ang:
            x, y, z = rotate(x, ax, ang), rotate(y, ax, ang), rotate(z, ax, ang)
    spec["frame"] = P.Frame(P.vadd(fr.at, moves["at"]), x, y, z)
    for b, d in moves.get("spine", {}).items():
        spec.setdefault("spine", {})[b] = P.vadd(spec.get("spine", {}).get(b, [0.0, 0.0, 0.0]), d)
    for tag, d in moves["paws"].items():
        g = spec["paws"][tag]
        for k in ("at_w", "free_w"):
            if k in g:
                g[k] = P.vadd(g[k], d)
        for k in ("at", "free"):
            if k in g:
                g[k] = P.vadd(g[k], P.sc(d, 16.0))
    for tag, d in moves.get("flex", {}).items():
        fx = spec["paws"][tag]["flex"]
        spec["paws"][tag]["flex"] = P.vadd(list(fx) if isinstance(fx, (list, tuple)) else [fx, 0.0, 0.0], d)
    return spec


def score(moves):
    spec = apply(moves)
    made = P.pose_of(spec, tree, badger)
    rows = P.check(spec, made, tree, badger)
    bad = [r for r in rows if not r["ok"]]
    return sum(excess(r) for r in bad) + len(bad), bad


best = {"at": [0.0, 0.0, 0.0], "rot": [0.0, 0.0, 0.0], "paws": {t: [0.0, 0.0, 0.0] for t in spec0["paws"]},
        "spine": {b: [0.0, 0.0, 0.0] for b in ("chest", "neck", "head")},
        "flex": {t: [0.0, 0.0, 0.0] for t, g in spec0["paws"].items() if "flex" in g}}
WRIST = (85, 45, 50)   # a relaxed paw's turns kept inside the wrist's lines
LIMIT = {"chest": (30, 20, 20), "neck": (50, 40, 30), "head": (50, 40, 30)}


def within(moves):
    spec = apply(moves)
    return all(abs(spec["spine"][b][i]) <= LIMIT[b][i] for b in LIMIT if b in spec["spine"] for i in range(3))
s_best, bad = score(best)
print("start %.2f, %d faults" % (s_best, len(bad)))
random.seed(7)
step = scale
for i in range(evals):
    cand = copy.deepcopy(best)
    pick = random.random()
    if pick < 0.25:
        cand["at"] = [a + random.gauss(0, step) for a in cand["at"]]
    elif pick < 0.37:
        j = random.randrange(3)
        cand["rot"][j] += random.gauss(0, step * 60)
    elif pick < 0.55 and SPINE:
        b = random.choice(["chest", "neck", "head"])
        j = random.randrange(3)
        cand["spine"][b][j] += random.gauss(0, step * 120)
        if not within(cand):
            continue
    elif pick < 0.65 and cand["flex"]:
        t = random.choice(list(cand["flex"]))
        j = random.randrange(3)
        cand["flex"][t][j] += random.gauss(0, step * 200)
        fx = apply(cand)["paws"][t]["flex"]
        if any(abs(fx[i]) > WRIST[i] for i in range(3)):
            continue
    else:
        tag = random.choice(list(cand["paws"]))
        cand["paws"][tag] = [a + random.gauss(0, step) for a in cand["paws"][tag]]
    s, b = score(cand)
    if s < s_best - 1e-6:
        best, s_best, bad = cand, s, b
        print("  %3d  %.2f  %d faults" % (i, s, len(b)))
        if s_best == 0:
            break
    if i % 60 == 59:
        step *= 0.7
r = lambda v: [round(c, 3) for c in v]
print("best %.2f" % s_best)
print("frame at +", r(best["at"]), " yaw/pitch/roll", r(best["rot"]))
for tag, d in best["paws"].items():
    g = spec0["paws"][tag]
    for k in ("at_w", "free_w", "at", "free"):
        if k in g:
            print("  %s %s %s" % (tag, k, r(P.vadd(g[k], d if k.endswith("_w") else P.sc(d, 16.0)))))
spec = apply(best)
print("frame:", r(spec["frame"].at), "axes x,y,z", [r(c) for c in zip(*spec["frame"].m)])
print("spine", {b: r(v) for b, v in spec["spine"].items()})
for t in best["flex"]:
    print("  %s flex %s" % (t, r(spec["paws"][t]["flex"])))
for row in bad:
    print("   left:", row["what"], row["paw"], row["value"])
