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
"""
import base64
import json
import zipfile
from pathlib import Path

import burrow_viewer
import spider_burrow_blocks as sbb
import viewer_page

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
VANILLA = ["grass_block_top", "grass_block_side", "grass_block_side_overlay", "dirt"]
OURS = ["spider_silk_side", "spider_silk_corner", "spider_silk_rim", "spider_silk_wall", "spoil"]
MODELS = ["spider_burrow_mouth", "spider_burrow_shaft", "spider_silk_side", "spider_silk_corner",
          *sbb.dig_models().keys()]


def _uri(data):
    return "data:image/png;base64," + base64.b64encode(data).decode()


def look(name):
    geo = json.loads((ASSETS / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    d = geo["description"]
    return {"bones": geo["bones"], "texture": _uri((ASSETS / f"textures/entity/{name}.png").read_bytes()),
            "w": d["texture_width"], "h": d["texture_height"]}


def main():
    tex = {}
    with zipfile.ZipFile(burrow_viewer.game_jar()) as jar:
        for name in VANILLA:
            tex[f"minecraft:block/{name}"] = _uri(jar.read(f"assets/minecraft/textures/block/{name}.png"))
    for name in OURS:
        tex[f"antcolonies:block/{name}"] = _uri((ASSETS / f"textures/block/{name}.png").read_bytes())
    models = {m: json.loads((ASSETS / f"models/block/{m}.json").read_text(encoding="utf-8")) for m in MODELS}
    raw = json.loads((ASSETS / "animations/entity/king_baboon_spider.animation.json").read_text(encoding="utf-8"))
    import spider_dig_clips as dig
    keys = dig.page_data()
    held = sbb.spoil_model(1)["elements"][:2]          # the held ball: one ball's clod and its lump, about its middle
    cx, cy, cz = sbb.BALL_SLOTS[0][0], 1.05, sbb.BALL_SLOTS[0][1]
    ball = [{"from": [e["from"][0] - cx, e["from"][1] - cy, e["from"][2] - cz],
             "to": [e["to"][0] - cx, e["to"][1] - cy, e["to"][2] - cz],
             "faces": {f: {"uv": v["uv"]} for f, v in e["faces"].items()}} for e in held]
    clips = {"idle": raw["animations"]["idle"]}
    clips.update({k["name"]: k.pop("clip") for k in keys})
    data = {
        "tex": tex, "models": models,
        "silkTurn": sbb.SILK_TURN,
        "spider": {"look": look("king_baboon_spider"), "scale": 0.35, "clips": clips},
        "keys": keys, "ball": ball,
    }
    viewer_page.build("spider_dig.template.html", data, ROOT / "references/spider_dig_look.html")


if __name__ == "__main__":
    main()
