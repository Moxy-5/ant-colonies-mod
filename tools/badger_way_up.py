"""The badger's way up: a page of real trees with their wild combs and the way a honey badger climbs to each
(docs/plans/honey-badger-hive-raid.md, step 0, 2026-12-10).

    ./gradlew :savanna:test --tests com.antcolonies.savanna.worldgen.BadgerHiveReachTest
    python tools/badger_way_up.py [out.html]

The test measures new land's trees and writes savanna/build/minecraft-junit/build/badger_hive_reach.txt (the numbers)
and badger_hive_samples.json (16 trees: every cell, the comb, the ways up). This page draws those trees with the way
coloured (walking on wood, clinging to bark), the leaves see-through, and the honey badger at the foot to scale. The
badger's model is read from the savanna mod's assets, or from Neon's folder (read only) until it is merged.
Check it with python tools/viewer_shot.py <out.html> --hash "tree=0&cam=tree".
"""
import base64
import json
import sys
from pathlib import Path

from viewer_page import build

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
A = "savanna/src/main/resources/assets/antcolonies/"
GEO = "geo/entity/honey_badger.geo.json"
TEX = "textures/entity/honey_badger.png"

samples = json.loads((ROOT / "savanna/build/minecraft-junit/build/badger_hive_samples.json").read_text(encoding="utf-8"))
NAMES = {"umbrella_thorn_v2": "Umbrella thorn", "camel_thorn_v2": "Camel thorn", "fig_mature": "Fig", "fig_grown": "Fig"}
ORDER = {"stands": 0, "clings": 1, "leaves": 2, "none": 3, "fig": 4}
SAY = {"stands": "on the limb", "clings": "clings beside", "leaves": "leaves in the way", "none": "no way", "fig": "on the trunk"}
trees = []
for t in samples:
    r, rl = t["roomy"], t["roomyLeaves"]
    if t["kind"].startswith("fig"):
        case = "fig"
    elif r and r["topNear"] <= 1.0:
        case = "stands"
    elif r and r["clingNear"] <= 0.75:
        case = "clings"
    elif rl:
        case = "leaves"
    else:
        case = "none"
    t["case"] = case
    trees.append(t)
trees.sort(key=lambda t: ORDER[t["case"]])
for i, t in enumerate(trees):
    t["label"] = f"{i + 1}. {NAMES[t['kind']]}, {SAY[t['case']]}"

home = ROOT / A if (ROOT / A / GEO).exists() else ROOT / "neon-studio" / A
if not (home / GEO).exists():
    home = Path(r"C:/Ant Mod/neon-studio") / A
geo = json.loads((home / GEO).read_text(encoding="utf-8"))["minecraft:geometry"][0]
tex = "data:image/png;base64," + base64.b64encode((home / TEX).read_bytes()).decode()
data = {
    "trees": trees,
    "badger": {"bones": geo["bones"], "w": geo["description"]["texture_width"], "h": geo["description"]["texture_height"],
               "texture": tex},
    # from badger_hive_reach.txt (2026-12-10): 481 acacia combs, 80 fig combs; leaves solid unless said
    "finds": [
        ["12 blocks up", "how high a comb hangs on average (5 to 18), about 7 blocks out from the trunk's foot"],
        ["9 in 10", "hang under an acacia limb (424 of 481); the rest under a trunk lean. On figs, always under the trunk"],
        ["56%", "he can stand on the limb right beside the comb, his feet level with its top or up to half a block over it: "
                "lean off the side and swipe"],
        ["92%", "he can cling to the bark right beside the comb (every fig comb: there he can hardly ever stand beside it)"],
        ["7 + 5 blocks", "about 7 blocks straight up the trunk, then about 5 walking up the limb, nearly always 30 to 45 "
                         "degrees steep; level limbs are rare"],
        ["8%", "leaves block every way to the comb (the leaves are solid to him in the game)"],
    ],
}
out = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "references/badger_way_up.html"
build(str(TOOLS / "badger_way_up.template.html"), data, out)
