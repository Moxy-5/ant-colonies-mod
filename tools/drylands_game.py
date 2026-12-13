"""The drylands into the game (docs/plans/dry-savanna.md, "Step 2, into the game"): writes the game's files for the
dry savanna's blocks from the same paint the looks page uses (tools/drylands/look_paint.py), so the game shows what
the user approved on the page.

    python tools/drylands_game.py ground     the four ground blocks: straw turf, red earth, worn ochre earth, stony
                                             earth; their ramps; the ragged-edge pictures (drawn by the game's
                                             client/GroundEdgeModel)
    python tools/drylands_game.py land       the dry savanna's and the open woodland's biome files: their colours and
                                             haze, and the dry savanna's own thin short grass

Written: textures, block and item models, block states and loot tables. Not written (shared files, kept by hand):
the tags and the names in lang/en_us.json. Run from the project folder; the same run always writes the same files.
"""
import json
import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))

import mod_paths                                                       # noqa: E402
from drylands import look_paint as P                                   # noqa: E402

ASSETS = mod_paths.assets("savanna")
DATA = mod_paths.data("savanna")
NS = mod_paths.namespace("savanna")

EARTHS = ("red_earth", "ochre_earth", "stony_earth")
# The ragged edges: a ground whose paint lies over the lower-ranked ground beside it (the page's "fringe").
FRINGES = (("turf", "straw_turf_top"), ("ochre", "ochre_earth"), ("stony", "stony_earth"))


def write(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n", encoding="utf-8", newline="\n")


def turned(model):
    """A block state entry: the model lying each of the four ways, picked by the block's place (as Minecraft's dirt)."""
    return [{"model": model}] + [{"model": model, "y": y} for y in (90, 180, 270)]


def drops(item):
    return {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0,
            "entries": [{"type": "minecraft:item", "name": item}],
            "conditions": [{"condition": "minecraft:survives_explosion"}]}]}


def ground():
    t = P.ground_set()
    tex = ASSETS / "textures/block"
    tex.mkdir(parents=True, exist_ok=True)
    names = ["straw_turf_top", "straw_turf_side", *EARTHS]
    for name in names:
        t[name].save(tex / (name + ".png"), optimize=True)
    for key, _ in FRINGES:
        for part in ("0", "1", "2", "c"):
            t["fringe_%s_%s" % (key, part)].save(tex / ("ground_fringe_%s_%s.png" % (key, part)), optimize=True)
            names.append("ground_fringe_%s_%s" % (key, part))

    # The straw turf: Minecraft's grass block with a painted top (no biome colour) and its own side.
    write(ASSETS / "models/block/straw_turf.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"particle": "minecraft:block/dirt", "bottom": "minecraft:block/dirt",
                     "top": NS + ":block/straw_turf_top", "side": NS + ":block/straw_turf_side"}})
    write(ASSETS / "models/block/straw_turf_snow.json", {
        "parent": "minecraft:block/cube_bottom_top",
        "textures": {"particle": "minecraft:block/dirt", "bottom": "minecraft:block/dirt",
                     "top": NS + ":block/straw_turf_top", "side": "minecraft:block/grass_block_snow"}})
    write(ASSETS / "blockstates/straw_turf.json", {"variants": {
        "snowy=false": turned(NS + ":block/straw_turf"), "snowy=true": {"model": NS + ":block/straw_turf_snow"}}})
    write(ASSETS / "models/item/straw_turf.json", {"parent": NS + ":block/straw_turf"})
    write(DATA / "loot_table/blocks/straw_turf.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": NS + ":straw_turf", "conditions": [{
                "condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
                    {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]},
            {"type": "minecraft:item", "name": "minecraft:dirt",
             "conditions": [{"condition": "minecraft:survives_explosion"}]}]}]}]})

    # The earths: one paint all round. Drawn in the cut-out layer, as Minecraft's grass block is, so the ragged edge
    # of a higher ground can lie on their tops (client/GroundEdgeModel).
    for name in EARTHS:
        write(ASSETS / ("models/block/%s.json" % name), {
            "parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout_mipped",
            "textures": {"all": "%s:block/%s" % (NS, name)}})
        write(ASSETS / ("blockstates/%s.json" % name), {"variants": {"": turned("%s:block/%s" % (NS, name))}})
        write(ASSETS / ("models/item/%s.json" % name), {"parent": "%s:block/%s" % (NS, name)})
        write(DATA / ("loot_table/blocks/%s.json" % name), drops("%s:%s" % (NS, name)))
        # Its ramp (the framework's carved slope, in this soil's paint); broken, it gives what its soil gives.
        ramp = name + "_ramp"
        write(ASSETS / ("models/block/%s.json" % ramp), {
            "parent": "colonyframework:block/soil_ramp", "textures": {"soil": "%s:block/%s" % (NS, name)}})
        write(ASSETS / ("blockstates/%s.json" % ramp), {"variants": {
            "facing=%s" % side: ({"model": "%s:block/%s" % (NS, ramp), "uvlock": True, **({"y": y} if y else {})})
            for side, y in (("east", 0), ("south", 90), ("west", 180), ("north", 270))}})
        write(DATA / ("loot_table/blocks/%s.json" % ramp), {"type": "minecraft:block", "pools": [{
            "rolls": 1, "entries": [{"type": "minecraft:loot_table", "value": "%s:blocks/%s" % (NS, name)}]}]})
    print("ground: %d textures, straw turf, %d earths and their ramps" % (len(names), len(EARTHS)))


def rgb(c):
    return c[0] << 16 | c[1] << 8 | c[2]


# Minecraft's savanna, read from its biome file's numbers: the grass colour its temperature gives, and its fog.
SAVANNA_GRASS, SAVANNA_FOG = (191, 183, 85), (192, 216, 255)
# The dry savanna. Its turf is a block with paint of its own, so the biome's grass colour only reaches the plants
# Minecraft tints (short grass, sugar cane, the burrows' rims); their grey paint times this comes out straw, near the
# turf's gold (the gold itself is past what a tint can do: the looks page's finding).
DRY_GRASS_TINT = (255, 220, 120)
DRY_LEAVES = (158, 150, 84)        # Minecraft's own leaves and vines out here: a dusty olive
HAZE = (231, 222, 196)             # the warm dust in the distance (the looks page's sky at the horizon)
# What the dry savanna does not grow of Minecraft's plants: its grass, short and tall (the user, 2026-12-13: "remove
# the normal grass from spawning in the drylands only the new grass"; the savanna's own tufts are its grass,
# tools/dry_grass_art.py), flowers, mushrooms, pumpkins.
NOT_IN_DRY_LAND = ("minecraft:patch_grass_savanna", "antcolonies:patch_short_grass_drylands", "minecraft:patch_tall_grass",
                   "minecraft:flower_warm", "minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal",
                   "minecraft:patch_pumpkin")


def land():
    dry = DATA / "worldgen/biome/dry_savanna.json"
    b = json.loads(dry.read_text(encoding="utf-8"))
    b["effects"].update(grass_color=rgb(DRY_GRASS_TINT), foliage_color=rgb(DRY_LEAVES), fog_color=rgb(HAZE))
    plants = [f for f in b["features"][9] if f not in NOT_IN_DRY_LAND]
    b["features"][9] = plants
    write(dry, b)

    wood = DATA / "worldgen/biome/open_woodland.json"
    b = json.loads(wood.read_text(encoding="utf-8"))
    half = lambda a, c: tuple((a[i] + c[i]) // 2 for i in range(3))
    b["effects"].update(fog_color=rgb(half(SAVANNA_FOG, HAZE)))     # the haze begins; its grass is still the woodland's
    write(wood, b)

    for old in ("configured_feature", "placed_feature"):     # the thin short grass of the first build, gone
        (DATA / ("worldgen/%s/patch_short_grass_drylands.json" % old)).unlink(missing_ok=True)
    print("land: the dry savanna's and the open woodland's biome files")


def main():
    what = sys.argv[1:] or ["ground", "land"]
    for w in what:
        {"ground": ground, "land": land}[w]()


if __name__ == "__main__":
    main()
