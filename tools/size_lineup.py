"""The size line-up: the impala beside the lions (and the warthog and a player), each with its own size slider, for
the user's look at how big the impala should be drawn (2026-12-04, docs/plans/impala-game.md, "The size"; the user:
"make an artifact with a size slider for each of the models and put the lions in it to").

    python tools/size_lineup.py            writes references/size_lineup.html

Each model is the game's own geo and texture at its first idle frame, standing in a row on a block grid, heads left.
The impala's files are read from Neon's branch (`neon/studio`, the approved commit) until step 1 takes them into the
game; the others from the game's assets. Each slider starts at the model's game size (the scale the game draws it at:
the lions 1.0, the warthog 1.7, the impala Neon's 1.0, my pick in the plan). Nothing here changes the game.
"""
import base64
import json
import subprocess
from pathlib import Path

import viewer_page

ROOT = Path(__file__).resolve().parent.parent
ASSETS = "savanna/src/main/resources/assets/antcolonies"

# key, label, geo and texture name, where from, the game's drawn scale, bones whose whole branch is left out of the
# back's height (neck, head, tail, mane), a short note
MODELS = [
    ("lion", "Lion", "lion", "game", 1.0, ["neck", "tail_1", "mane_shoulders", "mane_chest"], "in the game"),
    ("lioness", "Lioness", "lioness", "game", 1.0, ["neck", "tail_1"], "in the game"),
    ("ram", "Impala ram", "impala", "neon", 1.0, ["neck_base", "tail_base"], "Neon's size"),
    ("ewe", "Impala ewe", "impala_female", "neon", 1.0, ["neck_base", "tail_base"], "Neon's size"),
    ("fawn", "Impala fawn", "impala_fawn", "neon", 1.0, ["neck_base", "tail_base"], "newborn, Neon's size"),
    ("warthog", "Warthog boar", "warthog", "game", 1.7, ["neck", "mane_back", "tail_1"], "in the game"),
]


def read(src, path):
    if src == "neon":
        out = subprocess.run(["git", "show", f"neon/studio:{path}"], cwd=ROOT, capture_output=True, check=True)
        return out.stdout
    return (ROOT / path).read_bytes()


def rounded(v):
    if isinstance(v, float):
        return round(v, 3)
    if isinstance(v, list):
        return [rounded(x) for x in v]
    if isinstance(v, dict):
        return {k: rounded(x) for k, x in v.items()}
    return v


def look(name, src):
    geo = json.loads(read(src, f"{ASSETS}/geo/entity/{name}.geo.json"))["minecraft:geometry"][0]
    png = read(src, f"{ASSETS}/textures/entity/{name}.png")
    d = geo["description"]
    keep = ("name", "parent", "pivot", "rotation", "cubes")
    bones = [rounded({k: b[k] for k in keep if k in b}) for b in geo["bones"]]
    for b in bones:
        b["cubes"] = [{k: c[k] for k in ("origin", "size", "uv", "rotation", "pivot") if k in c} for c in b.get("cubes", [])]
    return {"bones": bones, "texture": "data:image/png;base64," + base64.b64encode(png).decode(),
            "w": d["texture_width"], "h": d["texture_height"]}


def first_frame(name, src, clip="idle"):
    """The clip's first key of every channel only: the pose it stands in at its start."""
    anim = name if src == "game" else "impala"
    raw = json.loads(read(src, f"{ASSETS}/animations/entity/{anim}.animation.json"))["animations"]
    c = raw.get(clip)
    if not c:
        return {}
    bones = {}
    for bone, chans in c["bones"].items():
        bones[bone] = {}
        for ch, keys in chans.items():
            if isinstance(keys, list):
                keys = {"0": keys}
            first = sorted(keys.items(), key=lambda kv: float(kv[0]))[0]
            v = first[1]
            if isinstance(v, dict):
                v = v.get("post", v.get("vector", v.get("pre")))
            bones[bone][ch] = {"0": rounded(v)}
    return {clip: {"animation_length": 0.05, "loop": True, "bones": bones}}


def main():
    data = {"models": []}
    for key, label, name, src, scale, skip, note in MODELS:
        data["models"].append({"key": key, "label": label, "look": look(name, src), "game": scale, "skip": skip,
                               "note": note, "clips": first_frame(name, src)})
    viewer_page.build("size_lineup.template.html", data, ROOT / "references/size_lineup.html")


if __name__ == "__main__":
    main()
