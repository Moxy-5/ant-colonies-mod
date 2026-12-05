"""The king baboon spider's burrow as the game will draw it, for the user's look before its blocks are built (the hunt
plan's part A, docs/plans/spider-hunt.md; 2026-12-03, the user: "yes start the burrow").

    python tools/spider_burrow_preview.py        writes references/spider_burrow_preview.html

A patch of savanna grass (Minecraft's own textures from the game's resources jar, the savanna's grass colour) with the
burrow in it: the mouth (an opening 8 pixels across with stepped corners, its rim matted with silk and silk threads out
over the blocks round it, tools/spider_burrow_blocks.py's textures), the shaft 2 blocks down lined with silk at its top,
and the chamber off its foot, dark as the game's shadow air makes them (its light 12, 9 and 6). The game's spider, at its
size, sits at the mouth at dusk in its burrow_crouch, its rear over the hole. Cut it open to see the shaft and chamber.
"""
import base64
import json
import zipfile
from pathlib import Path

import burrow_viewer
import viewer_page

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
VANILLA = ["grass_block_top", "grass_block_side", "grass_block_side_overlay", "dirt"]
OURS = ["spider_silk_side", "spider_silk_corner", "spider_silk_rim", "spider_silk_wall"]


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
            tex[name] = _uri(jar.read(f"assets/minecraft/textures/block/{name}.png"))
    for name in OURS:
        tex[name] = _uri((ASSETS / f"textures/block/{name}.png").read_bytes())
    raw = json.loads((ASSETS / "animations/entity/king_baboon_spider.animation.json").read_text(encoding="utf-8"))
    data = {
        "tex": tex,
        "spider": {"look": look("king_baboon_spider"), "scale": 0.35,
                   "clips": {k: raw["animations"][k] for k in ("burrow_crouch", "idle")}},
        "open": 4, "step": 1,
    }
    viewer_page.build("spider_burrow.template.html", data, ROOT / "references/spider_burrow_preview.html")


if __name__ == "__main__":
    main()
