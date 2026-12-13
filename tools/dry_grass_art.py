"""Draws Dry Grass and Tall Dry Grass and writes their block files: textures for the three stages (green, drying,
dry), block models, blockstates, item models, loot tables, and the savanna world generation (features and the biome
modifier). Also draws a preview, references/termites/preview/dry_grass.png.

Real savanna grasses (red oat grass, Themeda triandra, and thatching grasses, Hyparrhenia) grow as tufts of thin
blades, green in the rains. As the dry season comes they cure from the tips down (the "drying" stage: tan tips over a
green base) until the whole tuft is pale straw, which is what Macrotermes harvest. Tall plants carry pale, leaning seed heads.

Needs no extra libraries (writes the PNGs itself). Run from the project folder:  python tools/dry_grass_art.py
"""
import json
import struct
import zlib
from pathlib import Path
import mod_paths  # noqa: E402  (where each mod's files are: tools/mod_paths.py)

ROOT = Path(__file__).resolve().parent.parent
ASSETS = mod_paths.assets("savanna")
DATA = mod_paths.data("savanna")
PREVIEW = ROOT / "references/termites/preview"

STAGES = ["green", "drying", "dry"]
# Hand-placed ribbons read from the soil up. Each hex digit is a column in a
# 16-pixel sprite. Long runs make reeds, short runs give a folded blade.
# The second number shifts the blade along the palette in half steps.
SHORT = [
    [("555544332", 0), ("77776666655", -1), ("999999aaaabbb", 0),
     ("aaaabbccd", -1), ("66666677", 1), ("8888899", -1), ("999987", 1)],
    [("66665554443", -1), ("888888899", 0), ("aaaabbbc", 1),
     ("555443", 1), ("777766", 0), ("9999a", -1)],
    [("55544332", -1), ("7777776666677", 1), ("9999aaabbccd", 0),
     ("666655", 1), ("8888999a", -2), ("aaabb", 1)],
    [("666554", 0), ("88888777", 1), ("999aab", -1), ("7777", -1)],
    [("66665", -1), ("99999ab", 0), ("88877", 1)],
    [("55544433", 0), ("7777667", -1), ("aaaabbccdd", 1),
     ("666655", 1), ("8888888999999a", 0), ("999aa", -2)],
]
# Tall plants have a skirt of arching leaves and isolated flowering stems.
# (column sequence, tip direction, seed head length)
TALL = [
    [("555554444333222", -1, 0), ("77777777666666666655555555", -1, 6),
     ("99999999aaaaabbbcccd", 1, 0), ("aaaaaaaabbbbbbbbbbbbbbb", 1, 4)],
    [("66666655544433322", -1, 0), ("88888888888999999999999999999", 1, 7),
     ("9999999aaabbbccc", 1, 0)],
    [("666666665555555444444", -1, 4), ("8888888777776666555", -1, 0),
     ("aaaaaaaabbbbbccccddd", 1, 0)],
    [("55555555444433332", -1, 0), ("7777777777788888888888888", -1, 5),
     ("99999999aaaaabbbbbbbccccc", 1, 0)],
]
RAMPS = {
    "green": "414325 565a25 70792a 879631 9fae40 b8c853 d5db70 e5e995",
    "drying": "594621 736327 919037 a4a03b c3a744 e0b955 f4d17a ffe6a0",
    "dry": "815328 a26e30 c08a39 da9d43 efb452 ffca66 ffdf89 fff0b3",
}
HEADS = {
    "green": "8d853a b1aa50 cccb78 e2df98",
    "drying": "b67e39 d7a757 e9c679 ffdfa1",
    "dry": "bc8243 e3af68 fbd797 fff0c4",
}


def palette(values):
    return [tuple(bytes.fromhex(c)) + (255,) for c in values.split()]


def sprite(stage, index, tall=False):
    height = 32 if tall else 16
    rows = [[(0, 0, 0, 0)] * 16 for _ in range(height)]
    ramp, head = palette(RAMPS[stage]), palette(HEADS[stage])

    def blade(path, shift, start=0):
        last = None
        for y, digit in enumerate(path[start:], start):
            x = int(digit, 16)
            # A darker elbow bridges each step so the blade stays connected.
            tone = min(6, max(0, (13 * y // len(path) + shift + 1) // 2))
            if y < 4 and shift > 0:
                tone += 1
            if last is not None and last != x:
                rows[-1-y][last] = ramp[max(0, tone - 1)]
            rows[-1-y][x] = ramp[7 if y == len(path)-1 and shift >= 0 else tone]
            last = x

    if tall:
        for path, side, length in TALL[index]:
            blade(path, -1 if length else 0)
            x = int(path[-1], 16)
            for i in range(length):
                y = len(path) - length + i
                if i == length - 1:
                    x += side
                rows[-1-y][x] = head[min(3, 1 + i * 3 // length)]
                if i < length - 1:
                    rows[-1-y][x + (side if i % 3 or i == length - 2 else -side)] = head[(i + 1) % 3]
    for path, shift in SHORT[index if not tall else (0, 2, 5, 1)[index]]:
        # Let short foreground leaves fork off the main stems above the soil.
        start = 0 if path[0] in "579a" else 2
        if path[0] == "6" and index in (1, 3, 4):
            start = 0
        blade(path, shift, start)
    return rows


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


# Three double-sided cutouts around a small triangular space. Each face
# carries different blades, including when seen straight down a block axis.
FORMS = {
    "dry_grass": [(0, 1, 2), (3, 4, 3), (5, 2, 1), (1, 3, 4)],
    "tall_dry_grass": [(0, 1, 2), (3, 2, 1)],
}


def tuft_model():
    elements = []
    for i, (x, z, angle) in enumerate(((8, 6.5, 0), (6.5, 8, 22.5), (9.5, 8, -22.5))):
        dx, dz = (0, 8) if angle else (8, 0)
        front, back = ("east", "west") if angle else ("south", "north")
        elements.append({
            "from": [x-dx, 0, z-dz], "to": [x+dx, 16, z+dz], "shade": False,
            "rotation": {"axis": "y", "origin": [x, 0, z], "angle": angle},
            "faces": {front: {"uv": [0, 0, 16, 16], "texture": f"#{i}"},
                      back: {"uv": [16, 0, 0, 16], "texture": f"#{i}"}},
        })
    return {"ambientocclusion": False, "render_type": "minecraft:cutout",
            "textures": {"particle": "#0"}, "elements": elements}


def write_models():
    write_json(ASSETS / "models/block/dry_grass_tuft.json", tuft_model())
    for block, forms in FORMS.items():
        variants = {}
        tall = block == "tall_dry_grass"
        for stage in STAGES:
            sprites = [sprite(stage, i, tall) for i in range(len(TALL if tall else SHORT))]
            for state, part, start in ([(",half=lower", "_bottom", 16), (",half=upper", "_top", 0)]
                                       if tall else [("", "", 0)]):
                base = f"{block}{part}_{stage}"
                names = [base if not i else f"{base}_{i}" for i in range(len(sprites))]
                for name, rows in zip(names, sprites):
                    write_png(ASSETS / f"textures/block/{name}.png", rows[start:start+16])
                choices = []
                for i, form in enumerate(forms):
                    name = names[i]
                    write_json(ASSETS / f"models/block/{name}.json", {
                        "parent": "antcolonies:block/dry_grass_tuft",
                        "textures": {str(j): f"antcolonies:block/{names[k]}" for j, k in enumerate(form)},
                    })
                    # DoublePlantBlock seeds both halves at the root. Keep order identical.
                    choices.extend({"model": f"antcolonies:block/{name}", "y": y} for y in range(0, 360, 90))
                variants[f"growth={stage}{state}"] = choices
        write_json(ASSETS / f"blockstates/{block}.json", {"variants": variants})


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
    write_models()
    previews = [(sprite(stage, 0), sprite(stage, 0, True)) for stage in STAGES]
    write_json(ASSETS / "models/item/dry_grass.json",
               {"parent": "minecraft:item/generated", "textures": {"layer0": "antcolonies:block/dry_grass_dry"}})
    # The upper block alone leaves a few stalks floating in the inventory.
    icon = sprite("dry", 0)
    stalks = sprite("dry", 0, True)
    for y in range(10):
        for x in (4, 5, 6, 7, 10, 11, 12):
            if stalks[y+5][x][3]:
                icon[y][x] = stalks[y+5][x]
    for x in (5, 6, 10, 11):
        icon[9][x] = palette(RAMPS["dry"])[5]
    write_png(ASSETS / "textures/item/tall_dry_grass.png", icon)
    write_json(ASSETS / "models/item/tall_dry_grass.json",
               {"parent": "minecraft:item/generated", "textures": {"layer0": "antcolonies:item/tall_dry_grass"}})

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
    # Every savanna but the dry savanna, which has its own mix below.
    write_json(DATA / "neoforge/biome_modifier/dry_grass.json", {
        "type": "neoforge:add_features",
        "biomes": {"type": "neoforge:and", "values": [
            "#minecraft:is_savanna", {"type": "neoforge:not", "value": "antcolonies:dry_savanna"}]},
        "features": ["antcolonies:patch_dry_grass", "antcolonies:patch_tall_dry_grass"],
        "step": "vegetal_decoration",
    })
    # The dry savanna (the drylands, step 2): this is its only grass (its biome file has none of Minecraft's; the user,
    # 2026-12-13: "remove the normal grass from spawning in the drylands only the new grass ... and more dry grass to
    # make up for getting rid of the vanilla grass tufts"), so more of it: 12 patches of tufts a chunk for the
    # woodland's 4 and 2 of tall plants for its 1 (my picks: the 7 and 1 it had plus the 5 patches of Minecraft's grass
    # that left), nearly all of it full-grown gold (the user: "less green growing grass"): 1 green and 2 drying in 25.
    drylands = {"green": 1, "drying": 2, "dry": 22}
    write_json(DATA / "worldgen/configured_feature/patch_dry_grass_drylands.json",
               patch("antcolonies:dry_grass", drylands, 32))
    write_json(DATA / "worldgen/configured_feature/patch_tall_dry_grass_drylands.json",
               patch("antcolonies:tall_dry_grass", drylands, 24))
    write_json(DATA / "worldgen/placed_feature/patch_dry_grass_drylands.json",
               placed("antcolonies:patch_dry_grass_drylands", 12))
    write_json(DATA / "worldgen/placed_feature/patch_tall_dry_grass_drylands.json",
               placed("antcolonies:patch_tall_dry_grass_drylands", 2))
    write_json(DATA / "neoforge/biome_modifier/dry_grass_drylands.json", {
        "type": "neoforge:add_features",
        "biomes": "antcolonies:dry_savanna",
        "features": ["antcolonies:patch_dry_grass_drylands", "antcolonies:patch_tall_dry_grass_drylands"],
        "step": "vegetal_decoration",
    })

    # Preview: the three stages side by side (the tall plant, the short tuft beside it), 8 times bigger, on sky blue.
    scale, cell = 8, 34
    sheet = [[(170, 205, 235, 255) for _ in range(cell * 3 * scale)] for _ in range(34 * scale)]
    for n, (short, tall) in enumerate(previews):
        for img, dx, dy in ((tall, 1, 1), (short, 18, 17)):
            for y, row in enumerate(img):
                for x, px in enumerate(row):
                    if px[3]:
                        for sy in range(scale):
                            for sx in range(scale):
                                sheet[(dy + y) * scale + sy][(n * cell + dx + x) * scale + sx] = px
    write_png(PREVIEW / "dry_grass.png", sheet)
    print("wrote the dry grass textures, models, loot tables and world generation")


if __name__ == "__main__":
    main()
