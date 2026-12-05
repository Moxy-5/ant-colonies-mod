"""Builds the page for looking at the rock python's new body rule (docs/plans/python-rail.md, 2026-12-02).

    python tools/snake_rail_page.py            writes references/python_rail_viewer.html

The page walks the snake over every test ground (tools/snake_rail_scenes.js) with the body rule itself
(tools/snake_rail.js, the same file the stress test runs), drawn from the game's own model and texture: pick a ground, a
size and a gait, play it, scrub it, turn the view, move the sliders. Under it, the stress test's table, if it has been
run:

    node tools/snake_rail_stress.js --random 60 --stiff 0.4,0.7,1.0 --json references/python_rail_stress.json

Check it without a window:

    python tools/viewer_shot.py references/python_rail_viewer.html --hash "scene=gap1:straight&t=90&cam=side"
"""
import base64
import json
from pathlib import Path

import viewer_page

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
OUT = ROOT / "references/python_rail_viewer.html"
STRESS = ROOT / "references/python_rail_stress.json"


def uri(path):
    return "data:image/png;base64," + base64.b64encode(path.read_bytes()).decode()


def main():
    data = {
        "geo": json.loads((ASSETS / "geo/entity/african_rock_python.geo.json").read_text(encoding="utf-8")),
        "textures": {"grown": uri(ASSETS / "textures/entity/african_rock_python.png"),
                     "giant": uri(ASSETS / "textures/entity/african_rock_python_giant.png")},
        "stress": json.loads(STRESS.read_text(encoding="utf-8")) if STRESS.exists() else None,
    }
    out = viewer_page.build("snake_rail_viewer.template.html", data, OUT)
    # the body rule and the test grounds themselves, the very files the stress test runs
    rail = "".join("<script>\n" + (TOOLS / name).read_text(encoding="utf-8").replace("</", "<\\/") + "\n</script>\n"
                   for name in ("snake_rail.js", "snake_rail_scenes.js"))
    page = out.read_text(encoding="utf-8")
    if "<!--RAIL-->" not in page:
        raise SystemExit("the template lost its <!--RAIL--> mark")
    out.write_text(page.replace("<!--RAIL-->", rail), encoding="utf-8")
    print("put in the rail and its grounds:", out.stat().st_size // 1024, "KB")


if __name__ == "__main__":
    main()
