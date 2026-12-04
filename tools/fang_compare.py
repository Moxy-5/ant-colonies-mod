"""The king baboon spider's fangs today beside fangs made bigger, for the user's look before the hunt is built
(2026-12-03, docs/plans/spider-hunt.md; the user: "show me as an artifact what that would look like before we make the
whole animation around them").

    python tools/fang_compare.py            writes references/fang_compare_viewer.html

Two spiders side by side from the game's own model, texture and clips (fangs tucked, the threat display, the threat
bite), drawn at their game size. The game's fangs are 1.5 times Neon's since the user's pick (FANG_SCALE in
king_baboon_spider_models.py): the left one's fang bones are drawn at 1/1.5 (Neon's), the right one's by a slider (1.5
at first, the game's). A cricket at the game's
size stands where the bite's fangs come down. Cameras: close, from where a standing player sees it, crouched beside it.
Nothing here changes the model: the scale is the page's only.
"""
import base64
import json
from pathlib import Path

import viewer_page

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"


def look(name):
    geo = json.loads((ASSETS / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    png = (ASSETS / f"textures/entity/{name}.png").read_bytes()
    d = geo["description"]
    return {"bones": geo["bones"], "texture": "data:image/png;base64," + base64.b64encode(png).decode(),
            "w": d["texture_width"], "h": d["texture_height"]}


def clips(name, keep):
    raw = json.loads((ASSETS / f"animations/entity/{name}.animation.json").read_text(encoding="utf-8"))["animations"]
    return {k: raw[k] for k in keep}


def main():
    data = {
        "spider": {"look": look("king_baboon_spider"), "scale": 0.35,
                   "clips": clips("king_baboon_spider", ["idle", "threat_in", "threat_hold", "threat_bite"])},
        "cricket": {"look": look("armored_ground_cricket"), "scale": 0.160,
                    "clips": clips("armored_ground_cricket", ["idle"])},
    }
    viewer_page.build("fang_compare.template.html", data, ROOT / "references/fang_compare_viewer.html")


if __name__ == "__main__":
    main()
