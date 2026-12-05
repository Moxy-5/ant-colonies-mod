"""The king baboon spider's dig as the game will draw it, for the user's look before its blocks are built (the dig plan's
step 1, docs/plans/spider-dig.md; 2026-12-05, the user: "Sounds abd looks perfect start step 1").

    python tools/spider_dig_preview.py        writes references/spider_dig_look.html

A patch of savanna grass with the burrow at any of its 16 stages: the spot, the 13 trips (the mouth 4, 8, 12 px deep and
through, the shaft the same, its side opened, the chamber 4, 8, 12 px in and hollowed), the lining and the threads; the
balls of soil fanned out on 3 blocks 2 out from the hole. The dig's key poses (step 2, tools/spider_dig_clips.py),
each held still at its stage with the ball of soil it carries. Every block is drawn from the very model file the game reads
(tools/spider_burrow_blocks.py writes them: the dig's pits and slot, the balls of soil, the mouth, shaft and silk), turned
as its block state will turn it, its faces culled as Minecraft culls them, with Minecraft's own grass and earth from the
game's resources jar. The game's spider, at its size, stands by for scale. Cut it open to see the shaft and chamber.
The whole dig (step 3): every clip of the dig played in order from the bake (python tools/spider_dig_clips.py bake), the
blocks changing at the clips' marks, the ball of soil in its jaws and in flight, then the burrow's own clips home.
"""
import base64
import json
import zipfile
from pathlib import Path

import burrow_viewer
import spider_burrow_blocks as sbb
import spider_dig_clips as dig
import viewer_page

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
VANILLA = ["grass_block_top", "grass_block_side", "grass_block_side_overlay", "dirt"]
OURS = ["spider_silk_side", "spider_silk_corner", "spider_silk_rim", "spider_silk_wall", "spoil", "dry_grass_green"]
MODELS = ["spider_burrow_mouth", "spider_burrow_shaft", "spider_silk_side", "spider_silk_corner",
          *sbb.dig_models().keys()]


def _uri(data):
    return "data:image/png;base64," + base64.b64encode(data).decode()


def look(name):
    geo = json.loads((ASSETS / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    d = geo["description"]
    return {"bones": geo["bones"], "texture": _uri((ASSETS / f"textures/entity/{name}.png").read_bytes()),
            "w": d["texture_width"], "h": d["texture_height"]}


HOME = (("shaft_down", "Home: in head first, down the far wall and along the floor into the chamber (shaft_down)", None),
        ("turn_round", "Turned round in the chamber to face the shaft (turn_round)", None),
        ("shaft_up", "Up the shaft head first to the mouth (shaft_up)", None),
        ("mouth_sit", "Sitting in its new burrow's mouth, watching (mouth_sit)", 6.0))


def thin(clip, deg=0.1, px=0.02):
    """The clip with every key dropped that the keys either side draw within deg (turns) or px (moves): GeckoLib draws
    straight lines between keys, so the page draws the same moves from a fraction of the data."""
    out = {k: v for k, v in clip.items() if k != "bones"}
    out["bones"] = {}
    for bone, chans in clip["bones"].items():
        for ch, frames in chans.items():
            ks = sorted(frames, key=float)
            ts = [float(k) for k in ks]
            vs = [frames[k] for k in ks]
            tol = px if ch == "position" else deg
            keep = [0]
            a = 0
            while a < len(ks) - 1:
                b = a + 1
                while b + 1 < len(ks):
                    c = b + 1
                    ok = True
                    for i in range(a + 1, c):
                        f = (ts[i] - ts[a]) / (ts[c] - ts[a])
                        if any(abs(vs[a][j] + (vs[c][j] - vs[a][j]) * f - vs[i][j]) > tol for j in range(3)):
                            ok = False
                            break
                    if not ok:
                        break
                    b = c
                keep.append(b)
                a = b
            out["bones"].setdefault(bone, {})[ch] = {ks[i]: vs[i] for i in keep}
    return out


def trip_label(trip, what):
    n = trip + 1
    if what == "down":
        if trip == 0:
            return "Trip 1 of 13: a few steps onto the spot, its front tipped down, its jaws to the ground (dig_down_0)"
        where = ("down into the pit head first" if trip < 4 else "down the shaft head first, to its floor" if trip < 8
                 else "down the shaft and along its floor to the chamber's face")
        return f"Trip {n} of 13: {where} (dig_down_{trip})"
    if what == "bite":
        return (f"Trip {n}: biting the soil loose, one jaw then the other, the body rocking; legs I rake it back, the "
                f"palps sweep it in (dig_bite_{trip}, played {dig.bites_of(trip)} times)")
    if what == "up":
        return (f"Trip {n}: the soil gathered into a ball in its jaws, legs I curled round it; backing out rear first "
                f"(dig_up_{trip})")
    return ""


def whole_dig(clips, lengths):
    """The dig in order: [{clip, len, label, trip, s0 (the blocks at its start), ev (the marks: [t, what, ...]),
    ball}], every clip's state as its marks leave it."""
    seq = []
    state = {"S": 0, "spoil": 0, "silk": [], "tuft": 1}

    def add(clip, label, trip=None, reps=1, ev=(), ball=None, length=None):
        L = length or lengths[clip] * reps
        seq.append({"clip": clip, "len": round(L, 3), "label": label, "trip": trip, "s0": json.loads(json.dumps(state)),
                    "ev": [list(e) for e in ev], "ball": ball, "reps": reps})
        for e in ev:
            if e[1] == "S":
                state["S"] = e[2]
            elif e[1] == "spoil":
                state["spoil"] += 1
            elif e[1] == "silk":
                state["silk"].append([e[2], e[3]])
            elif e[1] == "tuft":
                state["tuft"] = 0
    marks = clips["marks"]
    for trip in range(dig.TRIPS):
        add(f"dig_down_{trip}", trip_label(trip, "down"), trip)
        if trip == 0:
            add("dig_pluck", "Trip 1: the grass tuft on the spot pulled out by its base and shaken off (dig_pluck)", 0,
                ev=[(m[0], "tuft") for m in marks["dig_pluck"]])
        add(f"dig_bite_{trip}", trip_label(trip, "bite"), trip, reps=dig.bites_of(trip))
        add(f"dig_up_{trip}", trip_label(trip, "up"), trip, ev=[(0.0, "S", trip + 1)], ball=f"dig_up_{trip}")
        kind = dig.TOSS_ORDER[trip % 3]
        turn = {"straight": "turned half round", "right": "turned half round and a little more to its right",
                "left": "turned half round and a little more to its left"}[kind]
        land = next(m for m in marks[f"dig_toss_{kind}"] if m[1] == "land")
        add(f"dig_toss_{kind}", f"Trip {trip + 1}: out on the ground, {turn}, its front thrown up: legs I and the palps "
            f"flick the ball 2 blocks out (dig_toss_{kind}); ball {trip + 1} of 13", trip,
            ev=[(land[0], "spoil")], ball=f"dig_toss_{kind}")
    lined = marks["line_mouth"][0][0]
    add("line_mouth", "The lining: down head first to the shaft's foot, then slowly up rear first, its spinnerets "
        "sweeping side to side, the silk drawn out to the walls; the mouth's lining shows as they pass it (line_mouth)",
        ev=[(lined, "S", 14)])
    add("lay_threads", "The threads: slowly once round the hole, its abdomen dipping to dab its spinnerets on the ground "
        "as they pass each of the 8 blocks round the mouth (lay_threads)",
        ev=[(m[0], "silk", m[2], m[3]) for m in marks["lay_threads"]]
        + [(lengths["lay_threads"], "S", 15)])
    for name, label, length in HOME:
        add(name, label, length=length)
    return seq


def dig_data(raw):
    """The whole dig's clips (thinned for the page), the ball's paths and the order they play in."""
    bake = dig.baked()
    clips = dict(bake["clips"])
    for name, _, _ in HOME:
        c = json.loads(json.dumps(raw["animations"][name]))
        c.pop("timeline", None)
        clips[name] = c
    lengths = {k: c["animation_length"] for k, c in clips.items()}
    import spider_burrow_life_page as life
    return {"clips": {k: life.as_drawn(thin(c)) for k, c in clips.items()},
            "balls": bake["balls"], "seq": whole_dig(bake, lengths), "yaw": life.WEST, "silk": bake.get("silk", {})}


def main():
    tex = {}
    with zipfile.ZipFile(burrow_viewer.game_jar()) as jar:
        for name in VANILLA:
            tex[f"minecraft:block/{name}"] = _uri(jar.read(f"assets/minecraft/textures/block/{name}.png"))
    for name in OURS:
        tex[f"antcolonies:block/{name}"] = _uri((ASSETS / f"textures/block/{name}.png").read_bytes())
    models = {m: json.loads((ASSETS / f"models/block/{m}.json").read_text(encoding="utf-8")) for m in MODELS}
    raw = json.loads((ASSETS / "animations/entity/king_baboon_spider.animation.json").read_text(encoding="utf-8"))
    keys = dig.page_data()
    held = sbb.spoil_model(1)["elements"][:2]          # the held ball: one ball's clod and its lump, about its middle
    cx, cy, cz = sbb.BALL_SLOTS[0][0], 1.05, sbb.BALL_SLOTS[0][1]
    ball = [{"from": [e["from"][0] - cx, e["from"][1] - cy, e["from"][2] - cz],
             "to": [e["to"][0] - cx, e["to"][1] - cy, e["to"][2] - cz],
             "faces": {f: {"uv": v["uv"]} for f, v in e["faces"].items()}} for e in held]
    clips = {"idle": raw["animations"]["idle"]}
    clips.update({k["name"]: k.pop("clip") for k in keys})
    data = {
        "tex": tex, "models": models, "dig": dig_data(raw),
        "silkTurn": sbb.SILK_TURN,
        "spider": {"look": look("king_baboon_spider"), "scale": 0.35, "clips": clips},
        "keys": keys, "ball": ball,
    }
    viewer_page.build("spider_dig.template.html", data, ROOT / "references/spider_dig_look.html")


if __name__ == "__main__":
    main()
