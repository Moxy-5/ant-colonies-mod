"""The badger's climb in the game, held to the offline rule (docs/plans/honey-badger-climb-game.md, step A).

    python tools/badger_climb_game.py moves     writes the moves the game lays on a tree: savanna/src/main/resources/assets/
                                                antcolonies/climbs/honey_badger.json (his bones, the points the checks judge,
                                                his legs, the ready-made clips tick by tick, the gaits' numbers, the haul's
                                                key pose), from tools/badger_clips.py's clips
    python tools/badger_climb_game.py golden [--jobs=3]
                                                writes the answers the game's own rule must give on three of the page's trees:
                                                savanna/src/test/resources/climb/tree<n>.json.gz, stage by stage (the way, the
                                                line, the clips laid on the plain tree, each round's grips and body, the last
                                                grips, the laid climb). About half an hour.
    python tools/badger_climb_game.py look [page.html] [--old=references/badger_lay.html] [--trees=7,2]
                                                the page's eight trees climbed by the game's own code, nothing fed to it: says how
                                                long each took and how far it is from the approved page's climbs, and writes the
                                                page of the game's climbs (a minute); --combs=176,464: trees of the big
                                                survey instead, by their numbers in its list (BadgerClimbSurveyTest)

The rule lives offline (badger_climb.py's Way and Rail, badger_clips.py's whole, badger_lay.py's Layer): change it there
first, look at it on the page, run both commands, then change com.antcolonies.savanna.climb the same way; ClimbRuleTest
(./gradlew build) says whether they agree.
"""
import gzip
import json
import math
import os
import subprocess
import sys
import time
from pathlib import Path
from types import SimpleNamespace

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))
import badger_climb as C  # noqa: E402
import badger_clips as K  # noqa: E402
import badger_lay as L  # noqa: E402
import badger_raid_poses as P  # noqa: E402

MOVES = ROOT / "savanna/src/main/resources/assets/antcolonies/climbs/honey_badger.json"
GOLDEN = ROOT / "savanna/src/test/resources/climb"
TREES = [6, 1, 7]     # survey samples: the page's tree 7 (short, straight up), 2 (round a corner), 8 (over the edge, a limb)
EVERY = 5             # the body and the laid climb are kept every so many ticks
KINDS = {"body": 0, "pad": 1, "claw": 2}
FACES = ("+x", "+z", "-x", "-z", "up")


def flat(v, k=12):
    """Numbers in any nesting as one flat list."""
    if isinstance(v, (list, tuple)):
        return [x for c in v for x in flat(c, k)]
    if isinstance(v, bool):
        return [int(v)]
    v = round(float(v), k)
    return [int(v) if v == int(v) else v]


def moves(m, clips):
    badger, rig, gaits = m.badger, m.badger.rig, m.gaits
    geo = m.geo["bones"]
    names = [b["name"] for b in geo]
    at = {n: i for i, n in enumerate(names)}
    posed = sorted({b for c in clips.values() for tk in c["ticks"] for b in tk["pose"]}, key=at.get)
    shifted = sorted({b for c in clips.values() for tk in c["ticks"] for b, ch in tk["pose"].items() if "position" in ch},
                     key=at.get)
    out = {"made_by": "tools/badger_climb_game.py moves", "bones": [], "legs": [], "posed": posed, "shifted": shifted}
    for b in geo:
        n = b["name"]
        row = {"name": n, "parent": at.get(b.get("parent"), -1), "pivot": flat(b["pivot"])}
        if badger.pts[n]:
            row["points"] = flat([q for q, k in badger.pts[n]])
            row["kinds"] = "".join(str(KINDS[k]) for q, k in badger.pts[n])
        if n in badger.wts:   # between two bones: the joint's child, its share, the parent; else the one bone, 1
            row["shares"] = [[at[w[0][0]], round(w[0][1], 12), at[w[1][0]]] if len(w) == 2 else [at[w[0][0]], 1, -1]
                             for w in badger.wts[n]]
        if n in P.TORSO:
            boxes = []
            for c in b.get("cubes", []):
                r = c.get("rotation")
                turned = bool(r and any(abs(v) > 1e-6 for v in r))
                boxes.append({"from": flat(c["origin"]), "size": flat(c["size"]),
                              **({"pivot": flat(c.get("pivot", [0, 0, 0])), "turn": flat(r)} if turned else {})})
            row["boxes"] = boxes
        out["bones"].append(row)
    for t in K.TAGS:
        leg = rig.legs[t]
        out["legs"].append({"name": t, "bones": list(P.LEGS[t]), "upper": leg["l0"], "lower": leg["l1"],
                            "upper_way": flat(leg["v0u"]), "lower_way": flat(leg["v1u"]), "side": leg["side"]})
    out["middle"] = "waist"
    out["halves"] = [{"joint": L.JOINT[h], "legs": [K.TAGS.index(t) for t in L.HALVES[h]],
                      "keep": [b for b, hh in L.KEEP_BONES.items() if hh == h]} for h in ("front", "hind")]
    out["keep"] = list(L.KEEP_BONES)
    out["torso"] = list(P.TORSO)
    out["tail"] = [["tail_1", 1.0], ["tail_2", 0.4], ["tail_3", 0.2]]
    out["body"] = {"half": gaits.torso[0], "belly": gaits.torso[1], "back": gaits.torso[2],
                   "cling": gaits.g["cling"]["h"], "stand": gaits.g["stand"]["h"]}
    ov = gaits.over
    key = {"bones": flat_pose(K.spine_bones(badger, gaits.over_spine), posed), "at": flat(gaits.over_rel[0]),
           "head": flat(gaits.over_rel[1]), "back": flat(gaits.over_rel[2]), "paws": []}
    for t in K.TAGS:
        g = ov["paws"][t]
        key["paws"].append({"at": flat(g["at"]), "onto": flat(g.get("onto", [0.0, -1.0, 0.0])),
                            "toe": flat(g.get("toe", [0.0, 0.0, -1.0])), "hook": g["hook"], "splay": g["splay"],
                            "reach": g.get("reach", 1.0), "pole": flat(g["pole"])})
    out["over"] = key
    s = K.STANDARD
    out["standard"] = {"height": s["height"], "angle": s["angle"], "width": s["width"], "thick": s["thick"],
                       "up_start": m.climbs["up"][K.UP_LOOP]["frame"].at[1],
                       "limb_start": m.climbs["limb"][K.LIMB_LOOP]["s"], "haul_start": clips["haul"]["start"].frame.at[1]}
    out["clips"] = {}
    for name, c in clips.items():
        if c.get("reverse"):   # the same ticks played backward: the game does that itself
            continue
        row = {"shape": flat([c["S"].at, c["S"].m])}
        if c.get("advance"):
            row["advance"] = flat(list(c["advance"]))
        if name == "trunk_turn":
            row["down_from"] = flat([c["down_from"].at, c["down_from"].m])
        row["ticks"] = []
        for tk in c["ticks"]:
            row["ticks"].append({
                "body": flat([tk["at"], tk["m"]]), "bones": flat_pose(tk["pose"], posed),
                "shifts": flat([tk["pose"].get(b, {}).get("position", [0, 0, 0]) for b in shifted]),
                "holds": [int(tk["paws"][t]["holds"]) for t in K.TAGS],
                "paws": flat([[tk["paws"][t]["wrist"], tk["paws"][t]["R"], tk["paws"][t]["n"]] for t in K.TAGS]),
                "poles": flat([tk["poles"][t] for t in K.TAGS]),
                **({"loose": [int(tk["paws"][t]["loose"]) for t in K.TAGS]}
                   if any(tk["paws"][t]["loose"] for t in K.TAGS) else {}),
                **({"air": True} if tk["air"] else {})})
        out["clips"][name] = row
    return out


def flat_pose(pose, posed):
    """A pose's turns (degrees), the posed bones in their order."""
    return flat([pose.get(b, {}).get("rotation", [0, 0, 0]) for b in posed])


def write_moves():
    m, clips = L.maker()
    data = moves(m, clips)
    MOVES.parent.mkdir(parents=True, exist_ok=True)
    lines = []   # a line a bone, leg and tick, so a change shows as the lines it changed
    for k, v in data.items():
        if k in ("bones", "legs"):
            lines.append('"%s": [\n%s]' % (k, ",\n".join(dump(r) for r in v)))
        elif k == "clips":
            lines.append('"clips": {\n%s}' % ",\n".join(
                '"%s": {%s"ticks": [\n%s]}' % (n, "".join('"%s": %s, ' % (a, dump(b)) for a, b in c.items() if a != "ticks"),
                                              ",\n".join(dump(tk) for tk in c["ticks"])) for n, c in v.items()))
        else:
            lines.append('"%s": %s' % (k, dump(v)))
    text = "{\n" + ",\n".join(lines) + "}\n"
    assert json.loads(text) == json.loads(json.dumps(data))
    MOVES.write_text(text, encoding="utf-8", newline="\n")
    print("wrote %s: %d clips, %d ticks, %.0f KB" % (MOVES, len(data["clips"]), sum(
        len(c["ticks"]) for c in data["clips"].values()), MOVES.stat().st_size / 1024))


def dump(v):
    return json.dumps(v, separators=(",", ":"))


# --- the golden answers -----------------------------------------------------------------------------------------------
def frame_flat(F):
    return flat([F.at, F.m], 10)


def grips_out(layer):
    return [[None if g is None else dict({"at": flat([g["wrist"], g["R"], g["n"]], 10), "lifted": round(g["lifted"], 9),
                                          "moved": round(g["moved"], 9)}, **({"none": True} if g.get("none") else {}))
             for g in layer.grips[t]] for t in K.TAGS]


def golden(i):
    t0 = time.time()
    m, clips = L.maker()
    posed = sorted({b for c in clips.values() for tk in c["ticks"] for b in tk["pose"]},
                   key=[b["name"] for b in m.geo["bones"]].index)
    t = json.loads(P.SAMPLES.read_text(encoding="utf-8"))[i]
    tree = P.Tree(t)
    path = t["roomy"]["path"]
    out = {"made_by": "tools/badger_climb_game.py golden", "tree": i + 1, "kind": t["kind"], "seed": t["seed"],
           "cells": t["cells"], "wax": [flat(b[:6], 9) for b in tree.combs], "start": path[0], "goal": path[-1]}
    way = C.Way(tree, path[0], path[-1], fit=lambda q, f: m.gaits.over_at(tree, q, f))
    out["way"] = [list(q) + [FACES.index(f)] for q, f in way.nodes]
    out["overs"] = [k for k, fit in way.overs]
    ticks, bend, info = L.prepare(m, clips, tree)
    for name, line in (("line", bend.real), ("plain", bend.std)):
        out[name] = {"pts": flat(line.rail.pts, 10), "backs": flat(line.rail.backs, 10), "length": line.length}
    out["marks"] = flat(bend.marks, 10)
    out["info"] = {k: info[k] for k in ("shape", "H2", "n_up", "n_dn", "n_limb", "limb")}
    out["ticks"], out["every"] = len(ticks), EVERY
    picked = range(0, len(ticks), EVERY)
    out["plain_bodies"] = [frame_flat(ticks[j]["frame"]) for j in picked]
    layer = L.Layer(ticks, bend, tree, m.badger)
    out["guide"] = [frame_flat(layer.Fb[j]) for j in picked]
    out["rounds"] = []

    def note(stage):
        if stage == "grips":
            out["rounds"].append({"grips": grips_out(layer)})
        elif stage == "body":
            out["rounds"][-1]["body"] = [{"at": frame_flat(layer.Fw[j]), "front": flat(layer.D["front"][j], 10),
                                          "hind": flat(layer.D["hind"][j], 10)} for j in picked]
        else:
            out["last"] = grips_out(layer)
        print("tree %d: %s (%.0f s)" % (i + 1, stage, time.time() - t0), flush=True)

    laid, planted = layer.run(note)
    out["laid"] = [{"at": frame_flat(laid[j]["frame"]), "bones": flat_pose(laid[j]["pose"], posed)} for j in picked]
    out["faulty"] = [j for j, tk in enumerate(laid) if K.bad_rows(tk)]
    out["faults"] = {}
    for tk in laid:
        for r in K.bad_rows(tk):
            out["faults"][r["what"]] = out["faults"].get(r["what"], 0) + 1
    GOLDEN.mkdir(parents=True, exist_ok=True)
    f = GOLDEN / ("tree%d.json.gz" % (i + 1))
    f.write_bytes(gzip.compress(dump(out).encode(), 9, mtime=0))
    return "tree %d: %d ticks, %d faulty, %.0f KB (%.0f s)" % (i + 1, len(ticks), len(out["faulty"]),
                                                              f.stat().st_size / 1024, time.time() - t0)


# --- the game's own climbs --------------------------------------------------------------------------------------------
def java(test, **env):
    gradle = [str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")), ":savanna:test", "--tests", test, "--rerun", "-q"]
    return subprocess.run(gradle, cwd=ROOT, env=dict(os.environ, **env), capture_output=True, text=True)


def combs_of(combs):
    """Trees of the big survey (BadgerClimbSurveyTest, its list's numbers) written out as the samples are."""
    f = ROOT / "savanna/build/minecraft-junit/build/badger_climb_combs.json"
    f.unlink(missing_ok=True)
    got = java("*BadgerClimbSurveyTest.treesToLookAt", ANTCOLONIES_CLIMB_COMBS=combs)
    if not f.exists():
        sys.exit(got.stdout + got.stderr)
    return json.loads(f.read_text(encoding="utf-8"))


def game_climbs(which, samples):
    """The trees climbed by the game's code (ClimbRuleTest.theGamesOwnClimbs): each one's answer, and the trees."""
    trees = [P.Tree(samples[i]) for i in which]
    f = ROOT / "savanna/build/climb_trees.json"
    f.write_text(dump([{"name": "tree%d" % i, "cells": t.t["cells"], "wax": [flat(b[:6], 9) for b in t.combs],
                        "start": t.t["roomy"]["path"][0], "goal": t.t["roomy"]["path"][-1]}
                       for i, t in zip(which, trees)]), encoding="utf-8")
    done = Path(str(f) + ".climbs.json")
    done.unlink(missing_ok=True)
    got = java("*ClimbRuleTest.theGamesOwnClimbs", ANTCOLONIES_CLIMB_TREES=str(f))
    if not done.exists():
        sys.exit(got.stdout + got.stderr)
    return json.loads(done.read_text(encoding="utf-8")), trees


def far(a, b, points):
    """The farthest any of the points (a bone's, about 8 px out) is apart between two page ticks, px."""
    worst = math.dist(a["at"], b["at"]) * 16
    for v in points:
        pa = [a["at"][r] + sum(a["m"][r][c] * v[c] for c in range(3)) / 16 for r in range(3)]
        pb = [b["at"][r] + sum(b["m"][r][c] * v[c] for c in range(3)) / 16 for r in range(3)]
        worst = max(worst, math.dist(pa, pb) * 16)
    return worst


def look(out, old, which, combs=None):
    samples = combs_of(combs) if combs else json.loads(P.SAMPLES.read_text(encoding="utf-8"))
    which = range(len(samples)) if combs else which
    names = ["comb " + c for c in combs.split(",")] if combs else ["tree %d" % (i + 1) for i in range(len(samples))]
    geo = json.loads((P.model_home() / P.GEO).read_text(encoding="utf-8"))["minecraft:geometry"][0]
    L._MADE.update(m=SimpleNamespace(geo=geo), clips=None)   # the page needs only his model: no clip is made here
    K.BONES_SHOWN[:] = [b["name"] for b in geo["bones"]]
    order = [b["name"] for b in json.loads(MOVES.read_text(encoding="utf-8"))["bones"]]
    climbs, trees = game_climbs(which, samples)
    page = old.read_text(encoding="utf-8") if old.exists() and not combs else ""
    i = page.find('{"badger"')
    approved = {c["name"]: c for c in json.JSONDecoder().raw_decode(page, i)[0]["clips"]} if i >= 0 else {}
    corners = [[x, y, z] for x in (-4, 4) for y in (0, 8) for z in (-12, 12)]
    items = []
    for i, t, c in zip(which, trees, climbs):
        if not c["ticks"]:
            print("%s: no climb: %s" % (names[i], c["why"]))
            continue
        ticks, marks, faults = [], [], 0
        for j, k in enumerate(c["ticks"]):
            if not marks or marks[-1][1] != k["clip"]:
                marks.append([j, k["clip"]])
            at = {b: k["bones"][n * 3:n * 3 + 3] for n, b in enumerate(order)}
            faults += bool(k["bad"])
            ticks.append({"at": [round(v, 4) for v in k["at"]], "m": [[round(v, 5) for v in k["m"][r:r + 3]] for r in (0, 3, 6)],
                          "r": [[round(v, 2) for v in at[b]] for b in K.BONES_SHOWN],
                          "paws": [{"at": [round(v, 4) for v in k["wrists"][p * 3:p * 3 + 3]], "holds": k["holds"][p],
                                    "ok": not k["bad"]} for p in range(4)],
                          "bad": ["%s (%.1f px at worst)" % (k["bad"], k["off"])] if k["bad"] else [], "what": "", "clip": k["clip"]})
        seen = sum(k["off"] > 1 for k in c["ticks"])
        said = "%s: %d ticks in %.1f s, %d with a fault, %d with something over a pixel off%s" % (
            names[i], len(ticks), c["seconds"], faults, seen,
                                                                  "; he leaves it alone: " + c["why"] if c.get("why") else "")
        was = approved.get("tree%d" % i)
        if was:
            said += "; the page's: %d ticks, %d with a fault" % (len(was["ticks"]), was["faults"])
            if len(was["ticks"]) == len(ticks):
                body = [far(a, b, corners) for a, b in zip(ticks, was["ticks"])]
                bones = [max(abs(u - v) for x, y in zip(a["r"], b["r"]) for u, v in zip(x, y)) for a, b in zip(ticks, was["ticks"])]
                off = sum(d > 0.05 for d in body)
                said += "; his body %.3f px apart at most (%d ticks over 0.05), a bone turned %.2f degrees apart at most (%d ticks "\
                        "over 1)" % (max(body), off, max(bones), sum(b > 1 for b in bones))
        print(said, flush=True)
        items.append({"name": "tree%d" % i, "label": names[i].capitalize(), "faults": faults, "title": names[i].capitalize(),
                      "note": "Worked out by the game in %.1f seconds: %.1f seconds of climb, %d of %d ticks have a fault." % (
                          c["seconds"], len(ticks) / 20, faults, len(ticks)),
                      "cells": t.t["cells"], "combs": t.combs, "ticks": ticks, "marks": marks,
                      "fixed": was["fixed"] if was else None})
    L.write_page(items, [], out)
    print("wrote %s" % out)


def main():
    what = sys.argv[1] if len(sys.argv) > 1 else ""
    if what == "moves":
        write_moves()
    elif what == "golden":
        jobs = next((int(a.split("=", 1)[1]) for a in sys.argv if a.startswith("--jobs=")), 1)
        which = next(([int(v) - 1 for v in a.split("=", 1)[1].split(",")] for a in sys.argv if a.startswith("--trees=")), TREES)
        if jobs > 1:
            from concurrent.futures import ProcessPoolExecutor
            with ProcessPoolExecutor(min(jobs, len(which))) as pool:
                for said in pool.map(golden, which):
                    print(said, flush=True)
        else:
            for i in which:
                print(golden(i), flush=True)
    elif what == "look":
        paths = [a for a in sys.argv[2:] if not a.startswith("--")]
        old = next((a.split("=", 1)[1] for a in sys.argv if a.startswith("--old=")), L.OUT)
        which = next(([int(v) - 1 for v in a.split("=", 1)[1].split(",")] for a in sys.argv if a.startswith("--trees=")), L.TREES)
        combs = next((a.split("=", 1)[1] for a in sys.argv if a.startswith("--combs=")), None)
        look(Path(paths[0]) if paths else ROOT / "references/badger_climb_game.html", Path(old), which, combs)
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main()
