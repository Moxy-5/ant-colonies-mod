"""The drylands into the game (docs/plans/dry-savanna.md, "Step 2, into the game"): writes the game's files for the
dry savanna's blocks and lands.

    python tools/drylands_game.py ground     the ground blocks: straw turf, red earth, worn ochre earth, stony earth,
                                             the deadwood flats' hardpan, cracked hardpan, dust and grit, the red
                                             thornveld's pebbly red earth and red dust, the rocky steppe's grit and its granite
                                             (Neon's pictures, copied from neon/studio as they are); their ramps
    python tools/drylands_game.py thornveld  the red thornveld's dust with tracks in it, its dust piles' and its pink grass's
                                             loot (Neon's own files are copied from neon/studio as they are)
    python tools/drylands_game.py lush       the woodland's and the riverside's grass, our tufts in a lusher green that
                                             takes the land's colour: its pictures (from Neon's green ones), models,
                                             block states, its patches in new land
    python tools/drylands_game.py stones     the boulders' model and block state, and every stone block's loot, recipes and
                                             tags, the boulders and cobbles in new land (Neon's own files, the stone's
                                             pictures, models and block states, are copied from neon/studio as they are)
    python tools/drylands_game.py clipped    the deadwood flats' clipped tufts: the savanna's grass in one more look
    python tools/drylands_game.py leadwood   the deadwood flats' dead trees: their cubes' model, block state and bark (Neon's
                                             bark twice as fine), their blocks' loot, the wood's burning time (Neon's own
                                             block files are copied from neon/studio as they are)
    python tools/drylands_game.py shepherd   the shepherd's tree of the gold grass plains: its pictures (from the approved looks
                                             page's maker, tools/drylands/look_paint.py), models, block states, loot,
                                             recipe, its kind in the tree book and its place in new land
    python tools/drylands_game.py river_trees  the highland rivers' five trees: models, block states, loot, recipes, their kinds in the
                                             tree book, their groves in new land (Neon's pictures, branches and seedlings are
                                             copied from neon/studio as they are)
    python tools/drylands_game.py mopane     the red thornveld's mopane: its leaves' models (light on top, shaded below, as Neon's
                                             page draws them), its block states where Neon's leave some out, loot, recipe,
                                             its kind in the tree book and its groves in new land (Neon's other files are
                                             copied from neon/studio as they are)
    python tools/drylands_game.py bones      the deadwood flats' dried pans and bones: the tracks' block states (they point the
                                             way the animal went), the rib cages' arches, loot, their place in new land
                                             (Neon's other files are copied from neon/studio as they are)
    python tools/drylands_game.py dust       the flats' still dust piles: loot, their place in new land (Neon's block files are
                                             copied from neon/studio as they are)
    python tools/drylands_game.py land       the dry savanna's, the open woodland's, the deadwood flats', the red thornveld's and the rocky
                                             steppe's biome files: their colours and haze, none of Minecraft's own grass and flowers

Written: block and item models, block states and loot tables. Not written: the ground's pictures, the ragged edges'
(drawn by the game's client/GroundEdgeModel) and the grass tufts' other stages, which are Neon's
(docs/handoff/drylands_redesign.md; `node tools/drylands_redesign_export.js`, which writes the tufts' block states
afresh: run `lush` and `clipped` after it; docs/handoff/deadwood_flats_biome.md for the flats' grounds and clipped tuft); the tags and the names in lang/en_us.json (shared files, kept by hand).
Run from the project folder; the same run always writes the same files.
"""
import json
import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))

import mod_paths                                                       # noqa: E402

ASSETS = mod_paths.assets("savanna")
DATA = mod_paths.data("savanna")
NS = mod_paths.namespace("savanna")

EARTHS = ("red_earth", "ochre_earth", "stony_earth", "dust_earth", "hardpan_flat", "hardpan_cracked", "pebble_grit", "alkali_pan_clay", "red_earth_pebble", "red_dust_earth",
          "steppe_grit")
# The dried pans' clay with an animal's prints baked into it.
TRACKS = ("alkali_pan_tracks_hoof", "alkali_pan_tracks_paw")
# The biome tag of the dry lands: the dry savanna, and the deadwood flats, the red thornveld and the rocky steppe in it.
DRYLANDS = "#" + NS + ":drylands"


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
    # The steppe's flat granite: rock, so no ramp; some of it with lichen on.
    rock = NS + ":block/bedrock_pavement"
    for end in ("", "_lichen"):
        write(ASSETS / ("models/block/bedrock_pavement%s.json" % end), {
            "parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout_mipped", "textures": {"all": rock + end}})
    write(ASSETS / "blockstates/bedrock_pavement.json", {"variants": {"lichen=false": turned(rock), "lichen=true": turned(rock + "_lichen")}})
    write(ASSETS / "models/item/bedrock_pavement.json", {"parent": rock})
    write(DATA / "loot_table/blocks/bedrock_pavement.json", drops(NS + ":bedrock_pavement"))
    # A rain pool's floor: Minecraft's tuff, as the rock round it (block/ground/RockPoolBlock); broken, it gives that.
    write(ASSETS / "models/block/rock_pool.json", {"parent": "minecraft:block/cube_all", "textures": {"all": "minecraft:block/tuff"}})
    write(ASSETS / "blockstates/rock_pool.json", {"variants": {"": {"model": NS + ":block/rock_pool"}}})
    write(ASSETS / "models/item/rock_pool.json", {"parent": NS + ":block/rock_pool"})
    write(DATA / "loot_table/blocks/rock_pool.json", drops("minecraft:tuff"))
    print("ground: straw turf, %d earths and their ramps, the granite" % len(EARTHS))


# The lush grass: what Neon's green tufts come to with their own green taken out, as bright on average as Minecraft's
# short grass, so the land's grass colour (client/LushGrassClient) gives them theirs.
NEON_GREEN, MINECRAFT_GREY = (121, 143, 57), 146


def lush():
    from PIL import Image
    sheets = [("dry_grass", "", 4), ("tall_dry_grass", "_bottom", 3), ("tall_dry_grass", "_top", 3)]
    for plant, half, count in sheets:
        for i in range(count):
            end = "_%d" % i if i else ""
            im = Image.open(ASSETS / ("textures/block/%s%s_green%s.png" % (plant, half, end))).convert("RGBA")
            px = im.load()
            for y in range(im.height):
                for x in range(im.width):
                    r, g, b, a = px[x, y]
                    px[x, y] = tuple(min(255, round(c * MINECRAFT_GREY / n)) for c, n in zip((r, g, b), NEON_GREEN)) + (a,)
            im.save(ASSETS / ("textures/block/%s%s_lush%s.png" % (plant, half, end)), optimize=True)
            model = json.loads((ASSETS / ("models/block/%s%s_green%s.json" % (plant, half, end))).read_text(encoding="utf-8"))
            model["parent"] += "_tinted"
            model["textures"] = {k: t.replace("_green", "_lush") for k, t in model["textures"].items()}
            write(ASSETS / ("models/block/%s%s_lush%s.json" % (plant, half, end)), model)
    tuft = json.loads((ASSETS / "models/block/dry_grass_tuft.json").read_text(encoding="utf-8"))
    for box in tuft["elements"]:
        for face in box["faces"].values():
            face["tintindex"] = 0
    write(ASSETS / "models/block/dry_grass_tuft_tinted.json", tuft)
    for plant in ("dry_grass", "tall_dry_grass"):
        path = ASSETS / ("blockstates/%s.json" % plant)
        states = json.loads(path.read_text(encoding="utf-8"))
        for key, models in list(states["variants"].items()):
            if "growth=green" in key:
                states["variants"][key.replace("green", "lush")] = [dict(m, model=m["model"].replace("_green", "_lush")) for m in models]
        write(path, states)

    # Its patches: as many as Minecraft's savannas have of their own short and tall grass, which go.
    def patch(name, block, tries, placed):
        write(DATA / ("worldgen/configured_feature/%s.json" % name), {"type": "minecraft:random_patch", "config": {
            "tries": tries, "xz_spread": 7, "y_spread": 3, "feature": {
                "feature": {"type": "minecraft:simple_block", "config": {"to_place": {
                    "type": "minecraft:simple_state_provider", "state": {"Name": "%s:%s" % (NS, block), "Properties": {"growth": "lush"}}}}},
                "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {"type": "minecraft:all_of", "predicates": [
                    {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
                    {"type": "minecraft:matching_block_tag", "offset": [0, -1, 0], "tag": "colonyframework:turf"}]}}]}}})
        write(DATA / ("worldgen/placed_feature/%s.json" % name), {"feature": "%s:%s" % (NS, name), "placement": [
            placed, {"type": "minecraft:in_square"}, {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
            {"type": "minecraft:biome"}]})
    patch("patch_lush_grass", "dry_grass", 32, {"type": "minecraft:count", "count": 20})
    patch("patch_tall_lush_grass", "tall_dry_grass", 96, {"type": "minecraft:rarity_filter", "chance": 5})
    wet = {"type": "neoforge:and", "values": ["#antcolonies:savanna_waters", {"type": "neoforge:not", "value": DRYLANDS}]}
    write(DATA / "neoforge/biome_modifier/deep_green_grass.json", {
        "_note": "The woodland's and the riverside's own grass, lush, in place of Minecraft's (no_savanna_minecraft_grass). "
                 "The modifiers go by file name: this one comes before dry_grass, so the straw tufts among it, the "
                 "termites' food, stay as few as they were among Minecraft's.",
        "type": "neoforge:add_features", "biomes": wet,
        "features": ["antcolonies:patch_lush_grass", "antcolonies:patch_tall_lush_grass"], "step": "vegetal_decoration"})
    write(DATA / "neoforge/biome_modifier/no_savanna_minecraft_grass.json", {
        "type": "neoforge:remove_features", "biomes": wet,
        "features": ["minecraft:patch_grass_savanna", "minecraft:patch_grass_normal", "minecraft:patch_grass_badlands",
                     "minecraft:patch_tall_grass"], "steps": "vegetal_decoration"})
    print("lush: %d pictures, their models, block states and patches" % sum(n for _, _, n in sheets))


def clipped():
    """The flats' last grass (Neon's clipped tuft): a look of the savanna's own grass block, so nothing needs a new plant."""
    short = NS + ":block/dry_grass_clipped"
    for plant in ("dry_grass", "tall_dry_grass"):
        path = ASSETS / ("blockstates/%s.json" % plant)
        states = json.loads(path.read_text(encoding="utf-8"))
        for key, models in list(states["variants"].items()):
            if "growth=dry," in key or key == "growth=dry":
                # (a tall plant is never clipped; its states exist only because the two blocks share the setting)
                states["variants"][key.replace("growth=dry", "growth=clipped")] = turned(short) if plant == "dry_grass" else models
        write(path, states)
    print("clipped: the clipped tuft's block states")


def rgb(c):
    return c[0] << 16 | c[1] << 8 | c[2]


# Minecraft's savanna, read from its biome file's numbers: the grass colour its temperature gives, and its fog.
SAVANNA_GRASS, SAVANNA_FOG = (191, 183, 85), (192, 216, 255)
# The dry savanna. Its turf is a block with paint of its own, so the biome's grass colour only reaches what Minecraft
# tints (the last green grass blocks where the land turns, sugar cane, the burrows' rims): the turf's own hue (Neon's
# #B98B42) as bright as a tint goes; it comes out a shade darker than the turf.
DRY_GRASS_TINT = (255, 192, 91)
DRY_LEAVES = (158, 150, 84)        # Minecraft's own leaves and vines out here: a dusty olive
HAZE = (240, 222, 186)             # the warm dust in the distance (Neon's #F0DEBA)
# What the dry savanna does not grow of Minecraft's plants: its grass, short and tall (the user, 2026-12-13: "remove
# the normal grass from spawning in the drylands only the new grass"; the savanna's own tufts are its grass,
# tools/dry_grass_art.py), flowers, mushrooms, pumpkins.
NOT_IN_DRY_LAND = ("minecraft:patch_grass_savanna", "antcolonies:patch_short_grass_drylands", "minecraft:patch_tall_grass",
                   "minecraft:flower_warm", "minecraft:brown_mushroom_normal", "minecraft:red_mushroom_normal",
                   "minecraft:patch_pumpkin")


# The deadwood flats (docs/plans/deadwood-flats.md): the dry savanna's biome under Neon's sky and haze, with no sugar cane
# either (nothing green); what the mod lays in the savannas is sorted in its biome modifiers and in the code.
FLATS_SKY, FLATS_HAZE = (0x66, 0xAB, 0xF5), (0xF0, 0xE0, 0xC2)
# The red thornveld (docs/plans/red-thornveld.md): the same under Neon's deeper sky and rosier haze.
THORN_SKY, THORN_HAZE = (0x6C, 0xA9, 0xEC), (0xEE, 0xDB, 0xC2)
# The rocky steppe (docs/plans/rocky-steppe.md): the same under Neon's clear, high sky and pale stone haze.
STEPPE_SKY, STEPPE_HAZE = (0x64, 0xA8, 0xF2), (0xEA, 0xE0, 0xCE)


def land():
    dry = DATA / "worldgen/biome/dry_savanna.json"
    b = json.loads(dry.read_text(encoding="utf-8"))
    b["effects"].update(grass_color=rgb(DRY_GRASS_TINT), foliage_color=rgb(DRY_LEAVES), fog_color=rgb(HAZE))
    plants = [f for f in b["features"][9] if f not in NOT_IN_DRY_LAND]
    b["features"][9] = plants
    write(dry, b)

    flats = json.loads(dry.read_text(encoding="utf-8"))
    flats["effects"].update(sky_color=rgb(FLATS_SKY), fog_color=rgb(FLATS_HAZE))
    flats["features"][9] = [f for f in plants if f != "minecraft:patch_sugar_cane"]
    write(DATA / "worldgen/biome/deadwood_flats.json", flats)

    thorns = json.loads(dry.read_text(encoding="utf-8"))
    thorns["effects"].update(sky_color=rgb(THORN_SKY), fog_color=rgb(THORN_HAZE))
    write(DATA / "worldgen/biome/red_thornveld.json", thorns)

    steppe = json.loads(dry.read_text(encoding="utf-8"))
    steppe["effects"].update(sky_color=rgb(STEPPE_SKY), fog_color=rgb(STEPPE_HAZE))
    write(DATA / "worldgen/biome/rocky_steppe.json", steppe)

    wood = DATA / "worldgen/biome/open_woodland.json"
    b = json.loads(wood.read_text(encoding="utf-8"))
    half = lambda a, c: tuple((a[i] + c[i]) // 2 for i in range(3))
    b["effects"].update(fog_color=rgb(half(SAVANNA_FOG, HAZE)))     # the haze begins; its grass is still the woodland's
    write(wood, b)

    for old in ("configured_feature", "placed_feature"):     # the thin short grass of the first build, gone
        (DATA / ("worldgen/%s/patch_short_grass_drylands.json" % old)).unlink(missing_ok=True)
    print("land: the dry savanna's, the open woodland's, the deadwood flats', the red thornveld's and the rocky steppe's biome files")


def stones():
    stone, slab, boulder, cobbles = (NS + ":" + n for n in ("savanna_stone", "savanna_stone_slab", "savanna_boulder", "savanna_cobbles"))
    block = NS + ":block/"
    write(ASSETS / "models/block/savanna_boulder.json", {"loader": NS + ":boulder", "parent": "minecraft:block/block", "textures": {
        "particle": block + "savanna_stone", "core": block + "savanna_stone", "lichen": block + "savanna_stone_lichen",
        "streaked": block + "savanna_stone_streaked", "dusty": block + "savanna_stone_dusty"}})
    write(ASSETS / "blockstates/savanna_boulder.json", {"variants": {"": {"model": block + "savanna_boulder"}}})
    loot = DATA / "loot_table/blocks"
    write(loot / "savanna_stone.json", drops(stone))
    write(loot / "savanna_cobbles.json", drops(cobbles))
    write(loot / "savanna_boulder.json", drops(slab))
    write(loot / "savanna_stone_slab.json", {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
        {"type": "minecraft:item", "name": slab, "functions": [
            {"function": "minecraft:set_count", "count": 2.0, "add": False, "conditions": [
                {"condition": "minecraft:block_state_property", "block": slab, "properties": {"type": "double"}}]},
            {"function": "minecraft:explosion_decay"}]}]}]})
    write(DATA / "recipe/savanna_stone_slab.json", {"type": "minecraft:crafting_shaped", "category": "building", "key": {"#": {"item": stone}},
          "pattern": ["###"], "result": {"count": 6, "id": slab}})
    write(DATA / "recipe/savanna_stone_slab_from_stonecutting.json", {"type": "minecraft:stonecutting", "ingredient": {"item": stone},
          "result": {"count": 2, "id": slab}})
    write(DATA.parent / "minecraft/tags/block/mineable/pickaxe.json", {"replace": False, "values": [stone, slab, boulder, cobbles] + [
        NS + ":" + n for n in ("buffalo_skull", "buffalo_ribcage", "savanna_bones_scatter")]})
    for kind in ("block", "item"):
        write(DATA.parent / ("minecraft/tags/%s/slabs.json" % kind), {"replace": False, "values": [slab]})
    write(DATA / "worldgen/configured_feature/boulders.json", {"type": NS + ":boulders", "config": {}})
    write(DATA / "worldgen/placed_feature/boulders.json", {
        "_note": "Once per chunk; the feature itself rolls which chunks get a boulder and cobbles (worldgen/BoulderFeature).",
        "feature": NS + ":boulders", "placement": []})
    write(DATA / "neoforge/biome_modifier/dry_ground_boulders.json", {
        "_note": "The dry lands' boulders and loose stones, straight after their ground (dry_ground.json: they go by file name) and "
                 "before every plant, so the grass grows round them.",
        "type": "neoforge:add_features", "biomes": DRYLANDS, "features": NS + ":boulders", "step": "fluid_springs"})
    print("stones: the boulders, the stone blocks' data, their place in new land")


# The boughs broken off the dead trees: lengths of wood lying along x (from, to, in pixels; at most 16 long), each turned so many
# degrees round an upright line (its x and z). They taper from the broken end to the twigs, a fork always leaving at its bough's turning point.
BOUGHS = {
    0: (((-5, 0, 6.2), (8, 3.6, 9.8), 22.5, (8, 8)), ((8, 0, 6.6), (19, 2.8, 9.4), 22.5, (8, 8)), ((7, 0, 6.8), (17, 2.3, 9.1), -22.5, (8, 8)),
        ((15, 0, 7.1), (22, 1.7, 8.8), -22.5, (8, 8))),
    1: (((0, 0, 5.4), (12, 4.6, 10.2), -22.5, (6, 8)), ((12, 0.2, 6.3), (17, 3.4, 9.6), -22.5, (6, 8)), ((6, 2.8, 6.7), (8.6, 8, 9.2), -22.5, (6, 8))),
    2: (((-7, 0, 6.6), (6, 2.9, 9.4), 0, (6, 8)), ((5, 0, 6.8), (16, 2.4, 9.2), -22.5, (6, 8)), ((6, 0, 7), (13, 1.9, 8.9), 45, (6, 8)),
        ((16, 0, 7.2), (22, 1.7, 8.8), -22.5, (6, 8))),
    3: (((-2, 0, 3), (11, 2.6, 5.6), 22.5, (5, 4.3)), ((5, 0, 10.6), (17, 2.1, 12.7), -22.5, (11, 11.6)), ((10, 0, 10.9), (16, 1.6, 12.5), 22.5, (11, 11.6))),
}


def bough(lengths):
    """A lying bough's boxes in the trees' bark, the grain along each."""
    out = []
    for n, (low, high, turn, (ox, oz)) in enumerate(lengths):
        (x0, y0, z0), (x1, y1, z1) = low, high
        long, wide, tall = x1 - x0, z1 - z0, y1 - y0
        at = 3.5 * n % (16 - max(wide, tall)) # (another strip of the bark each)
        # the bark's lines run down its picture: turned a quarter, they run along the wood; a stump standing up keeps them
        side = {"uv": [at, 0, at + tall, long], "texture": "#bark", "rotation": 90}
        faces = {"up": {"uv": [at, 0, at + wide, long], "texture": "#bark", "rotation": 90}, "north": side, "south": side}
        if tall > long:
            faces = {"north": {"uv": [at, 0, at + long, tall], "texture": "#bark"}, "south": {"uv": [at, 0, at + long, tall], "texture": "#bark"},
                     "up": {"uv": [0, 0, long, wide], "texture": "#end"}}
        end = {"uv": [0, 0, wide, tall], "texture": "#bark" if tall > long else "#end"}
        faces.update({"west": end, "east": end})
        box = {"from": list(low), "to": list(high), "faces": faces}
        if turn:
            box["rotation"] = {"origin": [ox, 0, oz], "axis": "y", "angle": turn}
        out.append(box)
    return out


def leadwood():
    """The bark lies twice as fine on a tree's cubes as on the building block (settled by picture against Neon's page,
    2026-12-13): the same 16 pixel tile four times on a sheet that covers one block."""
    from PIL import Image
    pictures = ASSETS / "textures/block"
    for name in ("leadwood_dead_bark", "leadwood_dead_bark_top"):
        tile = Image.open(pictures / (name + ".png")).convert("RGBA")
        sheet = Image.new("RGBA", (2 * tile.width, 2 * tile.height))
        for x in (0, tile.width):
            for y in (0, tile.height):
                sheet.paste(tile, (x, y))
        sheet.save(pictures / (name + "_fine.png"))
    block = NS + ":block/"
    write(ASSETS / "models/block/leadwood_limb.json", {"loader": NS + ":acacia_limb", "textures": {
        "particle": block + "leadwood_dead_bark", "tile_0": block + "leadwood_dead_bark_fine", "top_0": block + "leadwood_dead_bark_top_fine"}})
    write(ASSETS / "blockstates/leadwood_limb.json", {"variants": {"": {"model": block + "leadwood_limb"}}})
    for n, lengths in BOUGHS.items():
        write(ASSETS / "models/block" / ("leadwood_broken_bough_%d.json" % n), {"parent": "minecraft:block/block", "textures": {
            "particle": block + "leadwood_dead_bark", "bark": block + "leadwood_dead_bark_fine", "end": block + "leadwood_dead_bark_top_fine"}, "elements": bough(lengths)})
    write(ASSETS / "blockstates/leadwood_broken_bough.json", {"variants": {"": [
        {"model": block + "leadwood_broken_bough_%d" % n, **({"y": turn} if turn else {})} for n in BOUGHS for turn in (0, 90, 180, 270)]}})
    write(ASSETS / "models/item/leadwood_broken_bough.json", {"parent": block + "leadwood_broken_bough_0"})
    for name in ("leadwood_dead_wood", "leadwood_dead_stump", "leadwood_bark_curls", "silver_hollow_log"):
        write(DATA / "loot_table/blocks" / (name + ".json"), drops(NS + ":" + name))
    # a bough breaks up into sticks, and stays whole for a silk touch
    sticks = {"type": "minecraft:item", "name": "minecraft:stick", "functions": [
        {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 3}}, {"function": "minecraft:explosion_decay"}]}
    whole = {"type": "minecraft:item", "name": NS + ":leadwood_broken_bough", "conditions": [{"condition": "minecraft:match_tool", "predicate": {
        "predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}
    write(DATA / "loot_table/blocks/leadwood_broken_bough.json", {"type": "minecraft:block", "pools": [
        {"rolls": 1, "entries": [{"type": "minecraft:alternatives", "children": [whole, sticks]}]}]})
    write(DATA.parent / "neoforge/data_maps/item/furnace_fuels.json", {
        "values": {NS + ":leadwood_dead_wood": {"burn_time": 1200}, NS + ":leadwood_dead_stump": {"burn_time": 1200},
                   NS + ":silver_hollow_log": {"burn_time": 300}, NS + ":leadwood_broken_bough": {"burn_time": 300}}})
    print("leadwood: the dead trees' cubes, loot and burning time")


def sheared(leaves):
    """The first thing leaves give: themselves, whole, to shears or Silk Touch (as Minecraft's own; review R21-60)."""
    return {"type": "minecraft:item", "name": leaves, "conditions": [{"condition": "minecraft:any_of", "terms": [
        {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}},
        {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
            {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]}]}


def cube_tree(name, form, salt, flush, dry, barks, leaves_drop, main="leaves", shade="leaves_shade"):
    """The models and data of a tree made whole of quarter cubes (tree/cube/CubeKind) from Neon's pictures of it, as they come
    from neon/studio: the models in the new acacias' way, whose leaves are drawn from both sides. flush, dry: the pictures
    of its top and its dry leaves, main, shade those of its crown and the crown's underside; barks: more tiles of its limb; leaves_drop: what its leaves give now and then."""
    block = NS + ":block/"
    of = lambda part: block + name + "_" + part                                  # noqa: E731
    write(ASSETS / "models/block" / (name + "_limb.json"), {"loader": NS + ":acacia_limb", "textures": {
        "particle": of("bark"), "tile_0": of("bark"), "top_0": of("bark_top"), **{k: of(v) for k, v in barks.items()},
        "tile_10": of("dead_bark"), "top_10": of("dead_bark_top"),
        "leaf_top": of(flush), "leaf_mid": of(main), "leaf_shade": of(shade), "leaf_dry": of(dry),
        "charred": of("bark_charred"), "dead_charred": of("dead_charred")}})
    write(ASSETS / "blockstates" / (name + "_limb.json"), {"variants": {"": {"model": of("limb")}}})
    # the leaves drawn from both sides, as the new acacias' (whose model is the pattern)
    pattern = json.loads((ASSETS / "models/block/umbrella_thorn_canopy_top.json").read_text(encoding="utf-8"))
    tones = {"top": flush, "mid": main, "shade": shade, "dry": dry}
    for part in {*tones.values(), "leaves_scorched"}:
        write(ASSETS / "models/block" / (name + "_" + part + ".json"), {**pattern, "textures": {k: of(part) for k in ("particle", "all")}})
    write(ASSETS / "blockstates" / (name + "_leaves.json"), {"variants": {
        "scorched=%s,tone=%s" % (burnt, tone): {"model": of("leaves_scorched" if burnt == "true" else part)}
        for tone, part in tones.items() for burnt in ("false", "true")}})
    # what its wood gives to build with: logs of both barks (one dead one in five silvery, Neon's share) and planks
    def column(part, end, side):
        write(ASSETS / "models/block" / (name + "_" + part + ".json"), {"parent": "minecraft:block/cube_column", "textures": {"end": of(end), "side": of(side)}})
    column("log", "log_top", "bark")
    column("dead_wood", "dead_bark_top", "dead_bark")
    column("dead_wood_silver", "dead_bark_top", "dead_silver")
    write(ASSETS / "models/block" / (name + "_planks.json"), {"parent": "minecraft:block/cube_all", "textures": {"all": of("planks")}})
    turns = {"axis=y": {}, "axis=z": {"x": 90}, "axis=x": {"x": 90, "y": 90}}
    write(ASSETS / "blockstates" / (name + "_log.json"), {"variants": {axis: {"model": of("log"), **turn} for axis, turn in turns.items()}})
    write(ASSETS / "blockstates" / (name + "_dead_wood.json"), {"variants": {
        axis: [{"model": of("dead_wood"), **turn, "weight": 4}, {"model": of("dead_wood_silver"), **turn}] for axis, turn in turns.items()}})
    write(ASSETS / "blockstates" / (name + "_planks.json"), {"variants": {"": {"model": of("planks")}}})
    for part, model in (("log", "log"), ("dead_wood", "dead_wood"), ("planks", "planks"), ("fallen_branch", "fallen_branch_0")):
        write(ASSETS / "models/item" / (name + "_" + part + ".json"), {"parent": of(model)})
        write(DATA / "loot_table/blocks" / (name + "_" + part + ".json"), drops(NS + ":" + name + "_" + part))
    write(DATA / "recipe" / (name + "_planks.json"), {
        "type": "minecraft:crafting_shapeless", "category": "building", "group": "planks",
        "ingredients": [[{"item": NS + ":" + name + "_log"}, {"item": NS + ":" + name + "_dead_wood"}]],
        "result": {"count": 4, "id": NS + ":" + name + "_planks"}})
    write(DATA / "tree_kind" / (name + ".json"), {
        "form": form, "salt": salt, "trunk": {"radius": 1.0}, "shapes": [{"name": "A"}],
        "blocks": {"log": NS + ":" + name + "_limb", "wood": NS + ":" + name + "_log", "branch": NS + ":" + name + "_limb",
                   "leaves": NS + ":" + name + "_leaves", "seedling": NS + ":" + name + "_seedling"}})
    # its seedling (Neon's files, as they come): what its leaves drop now and then, as the acacias' do
    write(DATA / "loot_table/blocks" / (name + "_seedling.json"), drops(NS + ":" + name + "_seedling"))
    now_and_then = [{"type": "minecraft:item", "name": item, "conditions": [
        {"condition": "minecraft:survives_explosion"}, {"condition": "minecraft:random_chance", "chance": chance}]} for item, chance in leaves_drop]
    write(DATA / "loot_table/blocks" / (name + "_leaves.json"), {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
        {"type": "minecraft:alternatives", "children": [sheared(NS + ":" + name + "_leaves"), *now_and_then]}]}]})


def shepherd():
    """The shepherd's tree (docs/plans/dry-savanna.md, "The shepherd's tree"; docs/handoff/shepherds_tree.md)."""
    name = "shepherds_tree"
    cube_tree(name, "shepherd", 5, "leaves_flush", "leaves_scorched", {"tile_3": "bark_ancient", "top_3": "bark_top"},
              [(NS + ":" + name + "_seedling", 0.05), ("minecraft:stick", 0.02)])
    write(DATA / "worldgen/structure" / (name + ".json"), {
        "type": NS + ":giant_tree", "size": "shepherd", "biomes": NS + ":dry_savanna", "spawn_overrides": {},
        "step": "surface_structures", "terrain_adaptation": "none"})
    # about one to 90 by 90 blocks (the user, 2026-12-14: "uncommon like once every 90 blocks"), none within three chunks
    # of where a lone giant may stand
    write(DATA / "worldgen/structure_set/shepherds_trees.json", {
        "structures": [{"structure": NS + ":" + name, "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 5, "separation": 3, "salt": 482911044,
                      "exclusion_zone": {"chunk_count": 3, "other_set": NS + ":lone_savanna_trees"}}})
    print("shepherd: the shepherd's tree's models, data and place in new land")


def steppe_trees():
    """The rocky steppe's corkwood and rock fig (docs/plans/rocky-steppe.md, step 4; Neon's docs/handoff/rocky_steppe.md): no
    structure of their own, the kopjes stand them (worldgen/kopje/KopjeTrees)."""
    seedling = lambda name: (NS + ":" + name + "_seedling", 0.05)                  # noqa: E731
    cube_tree("corkwood", "corkwood", 8, "leaves", "leaves_drying", {"tile_3": "bark_ancient", "top_3": "bark_top"},
              [seedling("corkwood"), ("minecraft:stick", 0.02)])
    cube_tree("rock_fig", "rock_fig", 9, "leaves_flush", "leaves_scorched", {"tile_2": "root", "top_2": "root"},
              [seedling("rock_fig"), (NS + ":rock_fig_fruit", 0.08), ("minecraft:stick", 0.02)])
    roots_in = ["#minecraft:dirt", "minecraft:dripstone_block", "minecraft:tuff", "minecraft:andesite", "minecraft:cobblestone", NS + ":savanna_stone", NS + ":bedrock_pavement"]
    write(DATA / "tags/block/rock_fig_roots_in.json", {"values": roots_in})
    # a baobab alone on the wide flat rock, far from any kopje (worldgen/SteppeBaobabs)
    write(DATA / "worldgen/structure/steppe_baobab.json", {"type": NS + ":giant_tree", "size": "steppe", "biomes": NS + ":rocky_steppe", "spawn_overrides": {},
        "step": "surface_structures", "terrain_adaptation": "none"})
    write(DATA / "worldgen/structure_set/steppe_baobabs.json", {"structures": [{"structure": NS + ":steppe_baobab", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 18, "separation": 9, "salt": 482911048}})
    print("steppe_trees: the corkwood's and the rock fig's models and data, the steppe's baobabs")


def river_trees():
    """The highland rivers' five trees (docs/plans/highland.md, step 5; Neon's docs/handoff/rocky_steppe_river_groves.md): Neon's
    pictures, branches and seedlings as they come; their shapes are tools/river_trees_golden.js's, their places worldgen/RiverGroves."""
    for salt, name, flush, main, shade, more in ((10, "river_willow", "leaves", "leaves", "leaves_shade", []),
                                                 (11, "waterberry", "leaves_fruiting", "leaves", "leaves_shade", [(NS + ":waterberry", 0.08)]),
                                                 (12, "wild_olive", "leaves", "leaves", "leaves_silver", []),
                                                 (13, "river_bushwillow", "leaves_russet", "leaves_gold", "leaves", []),
                                                 (14, "fever_tree", "leaves", "leaves", "leaves_shade", [])):
        cube_tree(name, name, salt, flush, "leaves_scorched", {}, [(NS + ":" + name + "_seedling", 0.05), *more, ("minecraft:stick", 0.02)], main, shade)
    # a fruiting leaf that was picked shows plain leaves till it fruits again (block/WaterberryLeavesBlock)
    path = ASSETS / "blockstates/waterberry_leaves.json"
    states = json.loads(path.read_text(encoding="utf-8"))["variants"]
    write(path, {"variants": {"picked=%s,%s" % (picked, key): states[key.replace("tone=top", "tone=mid")] if picked == "true" else model
                              for key, model in states.items() for picked in ("false", "true")}})
    write(DATA / "worldgen/structure/river_groves.json", {"type": NS + ":river_groves", "biomes": "#minecraft:is_savanna", "spawn_overrides": {},
        "step": "surface_structures", "terrain_adaptation": "none"})
    write(DATA / "worldgen/structure_set/river_groves.json", {"structures": [{"structure": NS + ":river_groves", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 1, "separation": 0, "salt": 731942617}})
    print("river_trees: the highland rivers' five trees' models and data")


def mopane():
    """The mopane of the red thornveld (docs/plans/red-thornveld.md, step 2): Neon's pictures and block models as they come from
    neon/studio (docs/handoff/red_thornveld_biome.md), but for the leaves, which the approved page draws in two tones a block:
    the top light, the underside shaded, the sides shaded where no leaf is under it."""
    block = NS + ":block/"
    coats = ("olive", "ochre", "copper")
    for coat in coats:
        light, dark = block + "mopane_leaves_" + coat, block + "mopane_leaves_" + coat + "_shade"
        for part, side in (("", light), ("_shade", dark)):
            write(ASSETS / "models/block" / ("mopane_leaves_" + coat + part + ".json"), {"parent": "minecraft:block/cube_bottom_top",
                  "render_type": "minecraft:cutout_mipped", "textures": {"top": light, "bottom": dark, "side": side, "particle": light}})
    write(ASSETS / "blockstates/mopane_leaves.json", {"variants": {
        "coat=%s,scorched=%s,shade=%s" % (coat, burnt, shade): {"model": block + ("mopane_leaves_scorched" if burnt == "true" else "mopane_leaves_" + coat + ("_shade" if shade == "true" else ""))}
        for coat in coats for burnt in ("false", "true") for shade in ("false", "true")}})
    # the mistletoe: hanging, its way round is the place's dice, whatever the block's own facing says (Neon names the north only)
    path = ASSETS / "blockstates/matchstick_mistletoe.json"
    states = json.loads(path.read_text(encoding="utf-8"))["variants"]
    for stage in ("leafy", "bloom", "berries"):
        for facing in ("east", "south", "west"):
            states["mount=hanging,stage=%s,facing=%s" % (stage, facing)] = states["mount=hanging,stage=%s,facing=north" % stage]
    write(path, {"variants": states})
    # its models are built of parts: Minecraft's corner shading would turn those black, and a part that does not say how it is drawn is drawn solid
    for path in sorted((ASSETS / "models/block/matchstick_mistletoe").glob("*.json")):
        model = json.loads(path.read_text(encoding="utf-8"))
        write(path, {**model, "ambientocclusion": False} if model.get("loader") == "neoforge:composite" else {"render_type": "minecraft:cutout_mipped", **model})
    # what it gives
    name = lambda part: NS + ":" + part                                           # noqa: E731
    for part in ("mopane_log", "mopane_wood", "mopane_dead_wood", "mopane_planks", "mopane_seedling", "mopane_fallen_branch", "matchstick_mistletoe"):
        write(DATA / "loot_table/blocks" / (part + ".json"), drops(name(part)))
    write(DATA / "loot_table/blocks/mopane_log_rubbed.json", drops(name("mopane_log")))
    now_and_then = lambda item, chance: {"type": "minecraft:item", "name": item, "conditions": [           # noqa: E731
        {"condition": "minecraft:survives_explosion"}, {"condition": "minecraft:random_chance", "chance": chance}]}
    write(DATA / "loot_table/blocks/mopane_leaves.json", {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
        {"type": "minecraft:alternatives", "children": [sheared(name("mopane_leaves")), now_and_then(name("mopane_seedling"), 0.05), now_and_then("minecraft:stick", 0.02)]}]}]})
    silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
    # a thick carpet of leaves is two of a few; twigs break into a stick or two
    write(DATA / "loot_table/blocks/mopane_leaf_litter.json", {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
        {"type": "minecraft:item", "name": name("mopane_leaf_litter"), "functions": [
            {"function": "minecraft:set_count", "count": 2, "add": False, "conditions": [
                {"condition": "minecraft:block_state_property", "block": name("mopane_leaf_litter"), "properties": {"density": "thick"}}]}]}]}]})
    write(DATA / "loot_table/blocks/thornveld_twigs.json", {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
        {"type": "minecraft:alternatives", "children": [
            {"type": "minecraft:item", "name": name("thornveld_twigs"), "conditions": [silk]},
            {"type": "minecraft:item", "name": "minecraft:stick", "functions": [
                {"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 2}, "add": False},
                {"function": "minecraft:explosion_decay"}]}]}]}]})
    write(DATA / "recipe/mopane_planks.json", {
        "type": "minecraft:crafting_shapeless", "category": "building", "group": "planks",
        "ingredients": [[{"item": name("mopane_log")}, {"item": name("mopane_wood")}, {"item": name("mopane_dead_wood")}]],
        "result": {"count": 4, "id": name("mopane_planks")}})
    write(DATA / "tree_kind/mopane.json", {
        "form": "mopane", "salt": 6, "trunk": {"radius": 0.5}, "shapes": [{"name": "A"}],
        "blocks": {"log": name("mopane_log"), "wood": name("mopane_wood"), "branch": name("mopane_wood"), "leaves": name("mopane_leaves"), "seedling": name("mopane_seedling")}})
    write(DATA / "worldgen/structure/mopane_grove.json", {
        "type": NS + ":mopane_grove", "biomes": NS + ":red_thornveld", "spawn_overrides": {}, "step": "surface_structures", "terrain_adaptation": "none"})
    write(DATA / "worldgen/structure_set/mopane_groves.json", {
        "structures": [{"structure": NS + ":mopane_grove", "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 3, "separation": 1, "salt": 482911045}})
    print("mopane: the mopane's leaves, data and groves in new land")


def facing_states(model):
    """A block that faces one of four ways: its model as drawn (looking north) and turned."""
    return {"facing=" + side: {"model": NS + ":block/" + model, **({"y": y} if y else {})}
            for side, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}


def rib(x, height, broken):
    """The upper rib at x of a buffalo lying on its side, from the spine over and down to a free end: four straight pieces,
    each beginning where the last one ends (in pixels; Neon's height, thickness and paint). Neon's own pieces leaned the
    other way, so no two of them touched (2026-12-13)."""
    import math
    t, w = 0.45, 0.35
    lean, steep = math.radians(22.5), math.radians(45)
    top = 0.88 * height
    b = 0.30 * height
    a = (top - 2.2 - b * math.cos(steep)) / math.cos(lean)
    uv = {"uv": [0, 0, 1, 8]}

    def piece(frm, to, texture, angle=0.0, origin=None, wide=w):
        box = {"from": [round(v, 3) for v in (x - wide, *frm)], "to": [round(v, 3) for v in (x + wide, *to)]}
        if angle:
            box["rotation"] = {"axis": "x", "origin": [x, *(round(v, 3) for v in origin)], "angle": angle}
        box["faces"] = {side: {**uv, "texture": texture} for side in ("up", "down", "north", "south", "east", "west")}
        return box

    y, z = 2.2, 2.9
    out = [piece((y - 0.3, z - t), (y + a + 0.15, z + t), "#bone", 22.5, (y, z))]
    y, z = y + a * math.cos(lean), z + a * math.sin(lean)
    out.append(piece((y - 0.15, z - t + 0.02), (y + b + 0.15, z + t - 0.02), "#bone", 45.0, (y, z), w - 0.02))
    y, z = y + b * math.cos(steep), z + b * math.sin(steep)
    if broken:                                          # a hyena cracked it here for its marrow
        out.append(piece((y - 0.5, z - 0.1), (y + 0.5, z + 1.0), "#marrow", 0, None, w + 0.03))
        return out
    flat = 2.2
    out.append(piece((y - t, z - 0.15), (y + t, z + flat + 0.15), "#bone"))
    z += flat
    down = (y - 2.4) / math.cos(lean)
    out.append(piece((y - down, z - t + 0.02), (y + 0.3, z + t - 0.02), "#bone_dust", -22.5, (y, z), w - 0.02))
    return out


def bones():
    import math
    # the rib cages: Neon's, the arched upper ribs made new (told from the rest by their thickness)
    for part, count, low in (("front", 6, 10.5), ("buried", 5, 7.5)):
        path = ASSETS / ("models/block/buffalo_ribcage_%s.json" % part)
        model = json.loads(path.read_text(encoding="utf-8"))
        kept = [e for e in model["elements"] if not 0.65 < e["to"][0] - e["from"][0] < 0.775]
        for e in kept:
            if e.get("rotation", {}).get("axis") == "x":        # the shoulder blade and its ridge: fallen inside, clear of the ribs
                tall = e["to"][1] - e["from"][1]
                e["from"][1] = 3.6 if tall > 1 else 3.0
                e["to"][1] = round(e["from"][1] + tall, 3)
                e["rotation"]["origin"][1] = 3.4
        ribs = [p for i in range(count) for p in rib(1.5 + 2.5 * i, low + 3.8 * math.sin(i / count * math.pi), i == 2 or part == "buried" and i == 4)]
        model["elements"] = kept + ribs
        write(path, model)
    for name in TRACKS:
        write(ASSETS / ("blockstates/%s.json" % name), {"variants": facing_states(name)})
        # prints on the top only: Neon's had them on the sides too, seen at every step of a pan's floor
        write(ASSETS / ("models/block/%s.json" % name), {"parent": "minecraft:block/cube_top", "textures": {
            "top": NS + ":block/" + name, "side": NS + ":block/alkali_pan_clay"}})
        # dug up, a print is gone: it gives the plain clay
        write(DATA / ("loot_table/blocks/%s.json" % name), drops(NS + ":alkali_pan_clay"))

    def bone_loot(name, least, most):
        """Itself to a tool with Silk Touch, else Minecraft's bones."""
        write(DATA / ("loot_table/blocks/%s.json" % name), {"type": "minecraft:block", "pools": [{
            "rolls": 1.0, "bonus_rolls": 0.0, "entries": [{"type": "minecraft:alternatives", "children": [
                {"type": "minecraft:item", "name": NS + ":" + name, "conditions": [{
                    "condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [
                        {"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}]},
                {"type": "minecraft:item", "name": "minecraft:bone", "functions": [
                    {"function": "minecraft:set_count", "add": False, "count": {"type": "minecraft:uniform", "min": least, "max": most}},
                    {"function": "minecraft:explosion_decay"}]}]}]}]})

    write(DATA / "loot_table/blocks/buffalo_skull.json", drops(NS + ":buffalo_skull"))      # a trophy, whole
    bone_loot("buffalo_ribcage", 2, 4)
    bone_loot("savanna_bones_scatter", 1, 2)
    write(DATA / "worldgen/configured_feature/bones.json", {"type": NS + ":bones", "config": {}})
    write(DATA / "worldgen/placed_feature/bones.json", {
        "_note": "Once per chunk; the feature itself says where bones lie (worldgen/BonesFeature).",
        "feature": NS + ":bones", "placement": []})
    write(DATA / "neoforge/biome_modifier/dry_ground_dead_bones.json", {
        "_note": "The deadwood flats' bones, after their ground, dried pans and boulders (they go by file name: ground, boulders, dead_bones, "
                 "dead_wood, dust), since most of them lie by a rock or a dead tree.",
        "type": "neoforge:add_features", "biomes": NS + ":deadwood_flats", "features": NS + ":bones", "step": "fluid_springs"})
    print("bones: the rib cages' arches, the tracks' block states, loot, their place in new land")


def old_wood():
    write(DATA / "worldgen/configured_feature/old_wood.json", {"type": NS + ":old_wood", "config": {}})
    write(DATA / "worldgen/placed_feature/old_wood.json", {
        "_note": "Once per chunk; the feature itself rolls which chunks get a stump or bark curls (worldgen/OldWoodFeature).",
        "feature": NS + ":old_wood", "placement": []})
    write(DATA / "neoforge/biome_modifier/dry_ground_dead_wood.json", {
        "_note": "The deadwood flats' lone stumps and bark curls, after the boulders and bones they keep off (they go by file name) and "
                 "before the last grass, which is tucked in round the stumps.",
        "type": "neoforge:add_features", "biomes": NS + ":deadwood_flats", "features": NS + ":old_wood", "step": "fluid_springs"})
    print("old wood: its place in new land")


def pile(name):
    """Swept up, a dust pile gives a piece for each layer, as it was laid down by hand."""
    layers = [{"function": "minecraft:set_count", "count": float(n), "add": False, "conditions": [
        {"condition": "minecraft:block_state_property", "block": NS + ":" + name, "properties": {"layers": str(n)}}]} for n in (2, 3, 4)]
    write(DATA / ("loot_table/blocks/%s.json" % name), {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
        {"type": "minecraft:item", "name": NS + ":" + name, "functions": layers + [{"function": "minecraft:explosion_decay"}]}]}]})


def thornveld():
    # the tracks on the top only, in the cut-out layer as every ground is (the ragged edges lie on it); dug up, they are gone
    write(ASSETS / "models/block/red_dust_tracks.json", {"parent": "minecraft:block/cube_top", "render_type": "minecraft:cutout_mipped", "textures": {
        "top": NS + ":block/red_dust_tracks", "side": NS + ":block/red_dust_earth"}})
    write(DATA / "loot_table/blocks/red_dust_tracks.json", drops(NS + ":red_dust_earth"))
    pile("red_dust_drift")
    # the pink grass comes away whole to shears, as our other grass does
    shears = {"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}}
    for name, more in (("rose_plume_grass", []), ("tall_rose_plume_grass", [{"condition": "minecraft:block_state_property",
                       "block": NS + ":tall_rose_plume_grass", "properties": {"half": "lower"}}])):
        write(DATA / ("loot_table/blocks/%s.json" % name), {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
            {"type": "minecraft:item", "name": NS + ":" + name, "conditions": [shears] + more}]}]})
    print("thornveld: the tracks' model, the dust piles' and the pink grass's loot")


def whole_steppe():
    """The rocky steppe's silver turf and wine-red grass (whole steppes, step 2), painted as the user approved them
    (tools/drylands/steppe_look/painted.py, from the straw turf's and the gold grass's own pictures)."""
    sys.path.insert(0, str(Path(__file__).resolve().parent / "drylands" / "steppe_look"))
    import painted
    tex = ASSETS / "textures/block"
    for side in ("top", "side"):
        painted.turf(side).save(tex / ("steppe_turf_%s.png" % side))
    for snow, side in (("", NS + ":block/steppe_turf_side"), ("_snow", "minecraft:block/grass_block_snow")):
        write(ASSETS / ("models/block/steppe_turf%s.json" % snow), {
            "parent": "minecraft:block/cube_bottom_top",
            "textures": {"particle": "minecraft:block/dirt", "bottom": "minecraft:block/dirt", "top": NS + ":block/steppe_turf_top", "side": side}})
    write(ASSETS / "blockstates/steppe_turf.json", {"variants": {
        "snowy=false": turned(NS + ":block/steppe_turf"), "snowy=true": {"model": NS + ":block/steppe_turf_snow"}}})
    write(ASSETS / "models/item/steppe_turf.json", {"parent": NS + ":block/steppe_turf"})
    silk = (DATA / "loot_table/blocks/straw_turf.json").read_text()
    write(DATA / "loot_table/blocks/steppe_turf.json", json.loads(silk.replace("straw_turf", "steppe_turf")))
    variants = {}
    for n in range(4):
        painted.wine(n).save(tex / ("wine_grass_%d.png" % n))
        write(ASSETS / ("models/block/wine_grass_%d.json" % n), {"parent": NS + ":block/rose_plume_star_base", "textures": {
            "cross": NS + ":block/wine_grass_%d" % n, "particle": NS + ":block/wine_grass_%d" % n}})
        variants["variant=%d" % n] = [{"model": NS + ":block/wine_grass_%d" % n, **({"y": y} if y else {})} for y in (0, 90, 180, 270)]
    write(ASSETS / "blockstates/wine_grass.json", {"variants": variants})
    write(ASSETS / "models/item/wine_grass.json", {"parent": "minecraft:item/generated", "textures": {"layer0": NS + ":block/wine_grass_0"}})
    write(DATA / "loot_table/blocks/wine_grass.json", {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [
        {"type": "minecraft:item", "name": NS + ":wine_grass",
         "conditions": [{"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}}]}]}]})
    print("whole steppe: the silver turf and the wine-red grass, their pictures, models and loot")


def dust():
    pile("dust_drift")
    write(DATA / "worldgen/configured_feature/dust_drifts.json", {"type": NS + ":dust_drifts", "config": {}})
    write(DATA / "worldgen/placed_feature/dust_drifts.json", {
        "_note": "Once per chunk; the rule itself says where dust lies (worldgen/DustDrifts).",
        "feature": NS + ":dust_drifts", "placement": []})
    write(DATA / "neoforge/biome_modifier/dry_ground_dust.json", {
        "_note": "The deadwood flats' dust piles, after the boulders they lie behind (they go by file name: ground, boulders, dead_bones, dead_wood, dust) "
                 "and before the last grass, which keeps off them.",
        "type": "neoforge:add_features", "biomes": NS + ":deadwood_flats", "features": NS + ":dust_drifts", "step": "fluid_springs"})
    print("dust: the piles' loot and their place in new land")


def main():
    what = sys.argv[1:] or ["ground", "thornveld", "lush", "clipped", "stones", "leadwood", "shepherd", "steppe_trees", "river_trees", "mopane", "bones", "old_wood", "dust", "whole_steppe", "land"]
    for w in what:
        {"ground": ground, "thornveld": thornveld, "lush": lush, "clipped": clipped, "stones": stones, "leadwood": leadwood, "shepherd": shepherd, "steppe_trees": steppe_trees, "river_trees": river_trees, "mopane": mopane, "bones": bones, "old_wood": old_wood, "dust": dust, "whole_steppe": whole_steppe, "land": land}[w]()


if __name__ == "__main__":
    main()
