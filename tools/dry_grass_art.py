"""Dry Grass and Tall Dry Grass, the data half: writes their loot tables and the woodland's grass patches (features and
the biome modifier).

Their pictures, block models and block states are Neon's (docs/handoff/drylands_redesign.md): `node
tools/drylands_redesign_export.js` writes those, this never does. The dry savanna's grass is laid by a rule of its own
(worldgen/GrassFields in the game's code), not by patches.

Real savanna grasses (red oat grass, Themeda triandra, and thatching grasses, Hyparrhenia) grow as tufts of thin
blades, green in the rains. As the dry season comes they cure from the tips down (the "drying" stage) until the whole
tuft is pale straw, which is what Macrotermes harvest.

Run from the project folder:  python tools/dry_grass_art.py
"""
import json
import struct
import zlib
from pathlib import Path
import mod_paths  # noqa: E402  (where each mod's files are: tools/mod_paths.py)

ROOT = Path(__file__).resolve().parent.parent
ASSETS = mod_paths.assets("savanna")
DATA = mod_paths.data("savanna")


STAGES = ["green", "drying", "dry"]


def palette(values):
    return [tuple(bytes.fromhex(c)) + (255,) for c in values.split()]


def write_png(path, rows):
    height, width = len(rows), len(rows[0])
    raw = b"".join(b"\x00" + bytes(c for px in row for c in px) for row in rows)

    def chunk(kind, data):
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")


def shears_loot(block, drop, count):
    """Only shears get the grass (it keeps how dry it was); anything else breaks it to nothing."""
    entry = {
        "type": "minecraft:item",
        "name": drop,
        "conditions": [{"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}}],
        "functions": [
            {"function": "minecraft:copy_state", "block": block, "properties": ["growth"]},
            {"function": "minecraft:set_count", "count": count},
        ],
    }
    if block.endswith("tall_dry_grass"):
        entry["conditions"].append(
            {"condition": "minecraft:block_state_property", "block": block, "properties": {"half": "lower"}})
    return {"type": "minecraft:block", "pools": [{"rolls": 1.0, "bonus_rolls": 0.0, "entries": [entry]}]}


def patch(block, weights, tries):
    """A patch of grass on grass ground (any land's turf, the tag colonyframework:turf; bare earth stays bare), each
    tuft as green, drying or dry as the weights say."""
    return {
        "type": "minecraft:random_patch",
        "config": {
            "tries": tries,
            "xz_spread": 7,
            "y_spread": 3,
            "feature": {
                "feature": {
                    "type": "minecraft:simple_block",
                    "config": {"to_place": {
                        "type": "minecraft:weighted_state_provider",
                        "entries": [{"weight": w, "data": {"Name": block, "Properties": {"growth": s}}}
                                    for s, w in weights.items()],
                    }},
                },
                "placement": [{"type": "minecraft:block_predicate_filter", "predicate": {
                    "type": "minecraft:all_of", "predicates": [
                        {"type": "minecraft:matching_blocks", "blocks": "minecraft:air"},
                        {"type": "minecraft:matching_block_tag", "offset": [0, -1, 0], "tag": "colonyframework:turf"},
                    ]}}],
            },
        },
    }


def placed(feature, count):
    return {"feature": feature, "placement": [
        {"type": "minecraft:count", "count": count},
        {"type": "minecraft:in_square"},
        {"type": "minecraft:heightmap", "heightmap": "WORLD_SURFACE_WG"},
        {"type": "minecraft:biome"},
    ]}


def main():
    write_json(DATA / "loot_table/blocks/dry_grass.json", shears_loot("antcolonies:dry_grass", "antcolonies:dry_grass", 1))
    write_json(DATA / "loot_table/blocks/tall_dry_grass.json",
               shears_loot("antcolonies:tall_dry_grass", "antcolonies:dry_grass", 2))

    # Savannas: mostly dry with some green and drying tufts (my pick), short tufts much more common than tall plants.
    write_json(DATA / "worldgen/configured_feature/patch_dry_grass.json",
               patch("antcolonies:dry_grass", {"green": 2, "drying": 2, "dry": 5}, 32))
    write_json(DATA / "worldgen/configured_feature/patch_tall_dry_grass.json",
               patch("antcolonies:tall_dry_grass", {"green": 2, "drying": 2, "dry": 5}, 24))
    write_json(DATA / "worldgen/placed_feature/patch_dry_grass.json", placed("antcolonies:patch_dry_grass", 4))
    write_json(DATA / "worldgen/placed_feature/patch_tall_dry_grass.json", placed("antcolonies:patch_tall_dry_grass", 1))
    # Every savanna but the dry savanna, whose fields are laid by worldgen/GrassFields.
    write_json(DATA / "neoforge/biome_modifier/dry_grass.json", {
        "type": "neoforge:add_features",
        "biomes": {"type": "neoforge:and", "values": [
            "#minecraft:is_savanna", {"type": "neoforge:not", "value": "antcolonies:dry_savanna"}]},
        "features": ["antcolonies:patch_dry_grass", "antcolonies:patch_tall_dry_grass"],
        "step": "vegetal_decoration",
    })
    print("wrote the dry grass loot tables and the woodland's patches")


if __name__ == "__main__":
    main()
