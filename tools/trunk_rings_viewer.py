"""Tree rings across the whole trunk (the user, 2026-12-03, after a Hytale picture: "build the preview"; every growth
stage and a termite mound in the way added the same day, "run checks on every living tree type from seedling to
ancient"): builds
references/trunk_rings_viewer.html, a 3D page to turn and zoom with today's new-acacia trunk blocks (bark on all six
sides, as the game draws them) beside the new look, where bark is only the trunk's outer skin and every face that was
inside the wood shows wood: the cut ends one set of growth rings centred on the trunk's own middle line (the pith),
the walls of a chopped notch the same rings as long stripes. Planning only: nothing in the game uses it.

The trees are the game's own (savanna/src/test/.../AcaciaTrunkDumpTest writes them; the page keeps a copy in
references/trunk_rings/acacia_trunks.json): umbrella and camel thorns, forms A and B, as the tree book grows them day
by day from seedling to ancient (every trunk block, root step and limb cube with the days it changed), and a fallen
dead umbrella thorn (stump, log, broken boughs). The page grows a tree to the day shown with the game's own rules
(TreePlacer.grow: only blocks that change are put, never into something in the way; a chopped block is put back only
when its bark changes), remembering which sides of each trunk block grew against other wood: a side shows wood only if
wood grew there and is gone (cut, chopped), so a tree grown round a termite mound keeps its bark there. Its growth
check counts, over every day, sides left bare by growth itself, sides that would show bare wood if judged by the
tree's plan alone, and chops growth fills back in. Click a trunk block to chop it out of both copies. The bark is the game's textures; the wood colours come from today's old acacia
log ends (umbrella_thorn_log_top, camel_thorn_log_top: pale sapwood, red-brown heartwood).

    python tools/trunk_rings_viewer.py                  writes references/trunk_rings_viewer.html
    python tools/trunk_rings_viewer.py --dump           first reruns the dump test (./gradlew) for fresh shapes
"""
import base64
import glob
import json
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

import viewer_page

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "savanna/src/main/resources/assets/antcolonies/textures/block"
DUMP = ROOT / "references/trunk_rings/acacia_trunks.json"

# AcaciaTiles' bark tiles to the textures the trunk blocks draw (AcaciaPlacer.trunk, the blockstates)
TILES = {0: "umbrella_thorn_bark_live_0", 1: "umbrella_thorn_bark_live_2", 2: "umbrella_thorn_twig_bark",
         3: "umbrella_thorn_bark_rib",
         4: "umbrella_thorn_bark_ancient_grey", 5: "camel_thorn_bark_live_0", 6: "camel_thorn_bark_live_2",
         7: "camel_thorn_twig_bark", 8: "camel_thorn_bark_rib", 9: "camel_thorn_bark_ancient_grey", 10: "acacia_dead_silver",
         11: "acacia_dead_peel"}
# the seedlings and the termite mound a tree may grow round
EXTRA = ["umbrella_thorn_seedling", "camel_thorn_seedling", "termite_mound_dry_side", "termite_mound_dry_top"]
# the command's stages (TreeCommands): their ages, as steps from 0.06 (seedling: below 0.06)
STAGES = [["seedling", -1], ["sapling", 10], ["young", 38], ["mature", 68], ["grown", 94], ["ancient", 119]]
CHARRED = {"umbrella": "umbrella_thorn_bark_charred", "camel": "camel_thorn_bark_charred",
           "dead_umbrella": "umbrella_thorn_bark_dead_charred", "dead_camel": "camel_thorn_bark_dead_charred"}

# The wood: today's old acacia log ends' own colours (sapwood, heartwood, each ring's dark late wood), the pith, the
# inner bark (reddish in real umbrella and camel thorns, my pick for its shade) and the heartwood's share of the radius
# (camel thorn's sapwood is the narrower, real; the numbers are my picks).
PALETTES = {
    "umbrella": {"sap": "#ab7c54", "sapLate": "#8f633e", "heart": "#824733", "heartLate": "#5e3024",
                 "pith": "#4a2a20", "inner": "#a8603f", "heartS": [0.50, 0.58]},
    "camel": {"sap": "#a06a4c", "sapLate": "#83533a", "heart": "#622f26", "heartLate": "#43201a",
              "pith": "#331813", "inner": "#93503a", "heartS": [0.56, 0.64]},
}


def uri(path):
    return "data:image/png;base64," + base64.b64encode(Path(path).read_bytes()).decode()


def game_texture(name):
    jars = glob.glob(str(ROOT / "build/moddev/artifacts/*client-extra*.jar"))
    if not jars:
        return None
    with zipfile.ZipFile(jars[0]) as jar:
        return "data:image/png;base64," + base64.b64encode(jar.read(f"assets/minecraft/textures/block/{name}.png")).decode()


def dump():
    gradle = ROOT / ("gradlew.bat" if sys.platform == "win32" else "gradlew")
    subprocess.run([str(gradle), ":savanna:test", "--tests", "*AcaciaTrunkDumpTest", "--rerun", "-q"], cwd=ROOT,
                   check=True)
    DUMP.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy(ROOT / "savanna/build/minecraft-junit/build/acacia_trunks.json", DUMP)


def main():
    if "--dump" in sys.argv:
        dump()
    shapes = json.loads(DUMP.read_text(encoding="utf-8"))
    trees = {}
    names = {"umbrella": "Umbrella thorn", "camel": "Camel thorn"}
    for g in shapes["growing"]:
        k = g["kind"]
        # a trunk block's story values are its bark (0 live_0, 1 live_2, 2 rib, 3 ancient), drawn with these textures
        barks = [f"{k}_thorn_bark_{b}" for b in ("live_0", "live_2", "rib", "ancient_grey")]
        trees[f"{k}_{g['form']}"] = {"label": f"{names[k]} {g['form']}", "kind": k, "dead": False, "barks": barks,
                                     "trunk": g["trunk"], "roots": g["roots"], "cubes": g["cubes"], "axis": g["axis"]}
    f = shapes["fallen"]
    # turned a quarter so the log lies across the view: a cell (x, z) to (-z - 1, x), a point (x, z) to (-z, x)
    turn = lambda p: [-p[2], p[1], p[0]]
    pieces = [dict(p, a=turn(p["a"]), b=turn(p["b"])) for p in f["pieces"]]
    trees["fallen"] = {"label": "Fallen dead " + names[f["kind"]].lower(), "kind": f["kind"], "dead": True,
                       "barks": ["acacia_dead_silver", "acacia_dead_peel"],
                       "trunk": [[-z - 1, y, x, 0, 1 if t == 11 else 0] for x, y, z, t in f["cells"]],
                       "roots": [[-z - 1, 0, x, 0, step] for x, z, step in f["roots"]], "cubes": [], "pieces": pieces}
    names_tex = set(TILES.values()) | set(CHARRED.values()) | set(EXTRA)
    for t in trees.values():
        names_tex |= set(t["barks"])
    tex = {name: uri(TEX / f"{name}.png") for name in sorted(names_tex)}
    grass = game_texture("grass_block_top")
    data = {"trees": trees, "tiles": TILES, "charred": CHARRED, "tex": tex, "grass": grass, "pal": PALETTES,
            "stages": STAGES}
    viewer_page.build("trunk_rings_viewer.template.html", data, ROOT / "references/trunk_rings_viewer.html")


if __name__ == "__main__":
    main()
