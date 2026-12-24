"""The soft joints as the game draws them, held to the offline rule (docs/plans/soft-spine.md, step 5).

    python tools/soft_joints_game.py golden    writes the answers the game's drawing must give: savanna/src/test/resources/
                                               soft_joints/<animal>.json, for every animal whose body plan names soft
                                               joints: some poses, and where each corner its boxes can be cut at lands in
                                               each (tools/soft_joints.py's rule). SoftMeshTest (./gradlew build) draws the same
                                               poses with the game's own code and must match every corner.
    python tools/soft_joints_game.py look      after a build: the very faces the game's code made in that test (hinged
                                               and soft), the notch in the outline measured on them, and the page
                                               references/soft_joints_game.html to look at them
                                               (python tools/viewer_shot.py takes its pictures)

The poses: the most bent moment of its five most bent clips and each soft joint turned 31
degrees up, sideways and twisted.
"""

import base64
import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(HERE))

import soft_joints as SJ  # noqa: E402

ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
GOLDEN = ROOT / "savanna/src/test/resources/soft_joints"
DRAWN = ROOT / "savanna/build/soft_joints"          # what SoftMeshTest drew
PAGE = ROOT / "references/soft_joints_game.html"
SLICES = 6                                          # client/SoftMesh's cuts across a blend
SWEEP = 31.0


def load(path):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def animals():
    for f in sorted((ASSETS / "body_plans").glob("*.json")):
        plan = load(f)
        if plan.get("soft"):
            names = plan.get("bones", {})
            yield plan["model"], {names.get(k, k): v for k, v in plan["soft"].items()}, {names.get(k, k): names.get(v, v) for k, v in plan.get("rides", {}).items()}


def geo_of(animal):
    return load(ASSETS / f"geo/entity/{animal}.geo.json")["minecraft:geometry"][0]


def keyed(channel, t):
    """A clip's channel at time t, the keys taken straight from one to the next (close enough to pick a pose)."""
    if channel is None:
        return [0.0, 0.0, 0.0]

    def val(v):
        v = v.get("post", v.get("vector", v)) if isinstance(v, dict) else v
        v = v.get("vector", v) if isinstance(v, dict) else v
        v = v if isinstance(v, list) else [v, v, v]
        return [float(x) if not isinstance(x, str) else 0.0 for x in v]
    if not isinstance(channel, dict) or "vector" in channel:
        return val(channel)
    keys = sorted((float(k), val(v)) for k, v in channel.items())
    for (t0, a), (t1, b) in zip(keys, keys[1:]):
        if t0 <= t <= t1:
            s = (t - t0) / max(1e-9, t1 - t0)
            return [x + (y - x) * s for x, y in zip(a, b)]
    return keys[-1][1] if t > keys[-1][0] else keys[0][1]


def poses(animal, geo, soft):
    """[{name, bones: {bone: {rotation, position}}}] in file degrees and px."""
    out = []
    clips = load(ASSETS / f"animations/entity/{animal}.animation.json")["animations"]
    bent = []
    for clip, body in clips.items():
        n = int(round(body.get("animation_length", 0) * 20))
        best = max(range(n + 1), key=lambda i: max(abs(v) for b in soft
                                                   for v in keyed(body["bones"].get(b, {}).get("rotation"), i / 20)))
        most = max(abs(v) for b in soft for v in keyed(body["bones"].get(b, {}).get("rotation"), best / 20))
        bent.append((most, clip, best))
    for most, clip, tick in sorted(bent, reverse=True)[:5]:
        bones = clips[clip]["bones"]
        pose = {b["name"]: {k: keyed(bones[b["name"]].get(k), tick / 20) for k in ("rotation", "position")}
                for b in geo["bones"] if b["name"] in bones}
        out.append({"name": f"{clip}_{tick}", "about": f"{clip}, tick {tick}: his most bent moment ({most:.0f} degrees)", "bones": pose})
    for b in soft:
        for axis, word in enumerate(("nod", "side", "twist")):
            for sign in (1, -1):
                r = [0.0, 0.0, 0.0]
                r[axis] = SWEEP * sign
                out.append({"name": f"{b}_{word}_{'up' if sign > 0 else 'down'}", "about": f"{b} turned {sign * SWEEP:.0f} degrees ({word})",
                            "bones": {b: {"rotation": r, "position": [0.0, 0.0, 0.0]}}})
    return out


def world_of(geo, pose):
    """world(bone) -> (its pivot posed, its turn), as soft_joints.place asks."""
    by = {b["name"]: b for b in geo["bones"]}
    done = {}

    def world(name):
        if name in done:
            return done[name]
        b = by[name]
        p = pose.get(name, {})
        rest = b.get("rotation") or [0, 0, 0]
        R = SJ._turn([a + c for a, c in zip(rest, p.get("rotation", [0, 0, 0]))])
        at = p.get("position", [0, 0, 0])
        if b.get("parent"):
            PP, PR = world(b["parent"])
            pp = by[b["parent"]]["pivot"]
            P = [a + c for a, c in zip(PP, SJ._mv(PR, [b["pivot"][i] - pp[i] + at[i] for i in range(3)]))]
            R = [[sum(PR[i][k] * R[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
        else:
            P = [b["pivot"][i] + at[i] for i in range(3)]
        done[name] = (P, R)
        return done[name]
    return world


def corners(sb, bone):
    """Every place a corner of the bone's cut boxes can be: their corners, and their edges and face diagonals' ends at each
    cutting plane (an edge crossing a plane is cut there)."""
    mine = [j for j in sb.joints if bone in (j.child, j.parent)]
    out = {}
    for c in sb.bones[bone].get("cubes", []):
        at, _, _ = sb._box(bone, c)
        eight = {(i, j, k): at([i, j, k]) for i in (0, 1) for j in (0, 1) for k in (0, 1)}
        pts = list(eight.values())
        for u, p in eight.items():
            for ax in range(3):
                if u[ax] == 0:
                    v = list(u)
                    v[ax] = 1
                    q = eight[tuple(v)]
                    for jt in mine:
                        dp, dq = (SJ._dot(SJ._sub(x, jt.pivot), jt.way) for x in (p, q))
                        for i in range(SLICES + 1):
                            d = -jt.length + 2 * jt.length * i / SLICES
                            if min(dp, dq) < d < max(dp, dq):
                                t = (d - dp) / (dq - dp)
                                pts.append([a + (b - a) * t for a, b in zip(p, q)])
        for p in pts:
            out[tuple(round(x, 4) for x in p)] = p
    return list(out.values())


def golden():
    GOLDEN.mkdir(parents=True, exist_ok=True)
    for animal, soft, rides in animals():
        geo = geo_of(animal)
        sb = SJ.SoftBody(geo["bones"], soft)
        tufts = {b: list(sb.tufts(b, host)) for b, host in rides.items()}
        ps = poses(animal, geo, soft)
        bones = sorted(sb.soft)
        rest = {b: corners(sb, b) for b in bones} | {b: [p for eight, _ in t for p in eight] for b, t in tufts.items()}
        r4 = lambda p: [round(x, 4) for x in p]   # noqa: E731
        for pose in ps:
            world = world_of(geo, pose["bones"])
            pose["placed"] = {b: [r4(sb.place(p, sb.weights(b, p), world)) for p in rest[b]] for b in bones} | {
                b: [r4(sb.place_riding(b, rides[b], p, w, world)) for eight, w in t for p in eight] for b, t in tufts.items()}
        f = GOLDEN / f"{animal}.json"
        f.write_text(json.dumps({"animal": animal, "rest": {b: [r4(p) for p in rest[b]] for b in rest}, "poses": ps},
                                separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")
        print(f"{animal}: {len(ps)} poses, {sum(map(len, rest.values()))} corners, {f.stat().st_size // 1024} KB")


def notch(rest, bent, part, pivot, turn):
    """The deepest notch a bend makes in the outline over the animal's rest, px, on the bend's two sides (badger_soft's
    measure, on any quads)."""
    import badger_soft
    tri = lambda qs: [t for q in qs for t in ((q[0], q[1], q[2]), (q[0], q[2], q[3]))]   # noqa: E731
    return badger_soft.notch_of(tri(rest), tri(bent), pivot, turn)


def look():
    import viewer_page
    shows = []
    for animal, soft, _ in animals():
        geo = geo_of(animal)
        tex = "data:image/png;base64," + base64.b64encode((ASSETS / f"textures/entity/{animal}.png").read_bytes()).decode()
        pivots = {b["name"]: b["pivot"] for b in geo["bones"]}
        gold = load(GOLDEN / f"{animal}.json")
        drawn = {w: load(DRAWN / f"{animal}_{w}.json") for w in ("hinged", "soft")}
        pts = lambda faces: [[c[:3] for c in f] for f in faces]   # noqa: E731
        for pose in gold["poses"]:
            part = pose["name"].rsplit("_", 2)[0]
            say = ""
            if part in soft and "twist" not in pose["name"]:
                turn = pose["bones"][part]["rotation"]
                got = {w: notch(pts(d["rest"]), pts(d[pose["name"]]), part, pivots[part], turn) for w, d in drawn.items()}
                side = 0 if got["hinged"][0] >= got["hinged"][1] else 1
                say = "the crack on the bend's outside: hinged %.2f px, soft %.2f px" % (
                    max(0, got["hinged"][side]), max(0, got["soft"][side]))
                print(f"{animal} {pose['name']}: {say}")
            shows.append({"animal": animal, "name": pose["name"], "about": pose["about"], "say": say,
                          "faces": {w: d[pose["name"]] for w, d in drawn.items()}})
    viewer_page.build("soft_joints_game.template.html", {"shows": shows, "texture": tex}, PAGE)


if __name__ == "__main__":
    {"golden": golden, "look": look}[sys.argv[1] if len(sys.argv) > 1 else "golden"]()
