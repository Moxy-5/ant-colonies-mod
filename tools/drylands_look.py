"""The drylands' look: every new ground block, tree and plant for the dry savanna on one viewer page, each on its
own and together in four savanna scenes (the user, 2026-12-12: "build all the new blocks and I'll look over them in
the viewer, make scenes of them together on what you would see in the savannah"). The scene includes both game grass and an optional second grass pack.

    python tools/drylands_look.py            writes references/drylands_look.html and build/Savanna-Grass-V2.zip
    python tools/drylands_look.py --sheet    also references/drylands_look/textures.png, every texture eight times its size

What to make comes from Astra's brief (docs/projects/termites-2 on codex/astra-colonies: Ground.md, Vegetation.md,
Drylands.md) and docs/plans/dry-savanna.md. The parts: tools/drylands/look_paint.py (textures), look_plants.py (the
small plants, built as game block models are), look_trees.py (the trees, built as the new acacias are),
look_scenes.py (the scenes). Check the page with
    python tools/viewer_shot.py references/drylands_look.html --hash "view=red_thorn&cam=walk"
"""
import sys
from tempfile import TemporaryDirectory
from pathlib import Path

from PIL import Image

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
sys.path.insert(0, str(TOOLS))

import viewer_page                                                    # noqa: E402
from drylands import grass_v2, look_paint as P, look_plants, look_scenes, look_trees   # noqa: E402


def main():
    pictures = {**P.ground_set(), **P.tree_set(), **look_trees.game_textures()}
    data = {"tex": {k: P.uri(v) for k, v in pictures.items()}, "plants": look_plants.all_plants(),
            "trees": look_trees.all_trees(), "scenes": look_scenes.all_scenes(), "kinds": look_scenes.KINDS}
    with TemporaryDirectory() as tmp:
        folder = Path(tmp)
        grass_v2.generate(folder)
        data["plants"]["dry_grass_v2"] = look_plants.dry_grass(folder)
        grass_v2.pack(folder)
    out = viewer_page.build("drylands_look.template.html", data, ROOT / "references/drylands_look.html")
    print("%d textures, %d plants, %d trees, %d scenes, %.1f MB" % (
        len(pictures), len(data["plants"]), len(data["trees"]), len(data["scenes"]), out.stat().st_size / 1e6))
    if "--sheet" in sys.argv:
        ours = [k for k in pictures if not k.startswith(("fringe_", "umbrella", "camel", "baobab"))]
        sheet = Image.new("RGBA", (8 * 136, (len(ours) + 7) // 8 * 136), (60, 60, 60, 255))
        for i, k in enumerate(ours):
            sheet.alpha_composite(pictures[k].resize((128, 128), Image.NEAREST), (4 + i % 8 * 136, 4 + i // 8 * 136))
        folder = ROOT / "references/drylands_look"
        folder.mkdir(exist_ok=True)
        sheet.save(folder / "textures.png")
        print("wrote", folder / "textures.png", "in the order", ", ".join(ours))


if __name__ == "__main__":
    main()
