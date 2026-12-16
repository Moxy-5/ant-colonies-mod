"""Optional Ant Colonies grass pack. Rebuild with python tools/drylands_look.py.
The existing grass stays in the mod. Both versions use the same block positions,
stage names and variant order so switching packs keeps each tuft in place.
"""
import json
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

from dry_grass_art import ASSETS, ROOT, STAGES, palette, write_json, write_png

# Soil to tip. Each hex digit marks the column on the next row. A trailing
# slash folds the blade over, a dash breaks it short, + carries a seed spray.
LEAVES = [
    ("55544322", "77777666554", "999999aaabbccd", "aaabbcd/", "888877", "66655-", "999ab"),
    ("555432", "66666655443/", "888899aa", "aaaabccde", "77765", "9999-"),
    ("4443321", "666555444", "888888899999aa", "aaabbbccd/", "777776", "999aa-"),
    ("55443-", "7777654", "999aaab-", "aabc/", "6665", "888-"),
    ("66654", "88888-", "aaabc", "7776-", "999a"),
    ("4443321/", "66666555432", "7777778888999a", "aaaabbcdee", "55554-", "888899a", "999aab-"),
]
# Each pair has a third, lower fan which ends below the block boundary.
REEDS = [
    ("5555444433321/", "7777777666666655555+", "99999999aaaaabbbccde", "aaaabbbcccd/"),
    ("555554444333222", "88888888899999999aaaabbbb+", "aaaaaaabbbcccdd/"),
    ("6666666655555544444", "888888877776665543/", "aaaaaaaabbbbbccccccdd+"),
    ("5555554443332", "7777777777788888888899999+", "99999999aaaabbbcccd/"),
]
# A few older leaves stay ochre at the base as their neighbours green up.
COLORS = {
    "green": ("3c4021 566122 75862a 91a639 adbc46 c8d96a e2ea8f",
              "514525 746528 888531 9c9a38 b9ad49 d6c565 efdf95"),
    "drying": ("534522 71672b 949039 b5a944 d8b553 f3cf73 fbe59e",
               "68421f 97602b b87c34 cf933e e8ab55 f6c772 ffe399"),
    "dry": ("71502b 99642a bd8131 df9d41 f6ba57 ffd477 ffebb0",
            "62512a 857332 ac883c cb9c4f e7b967 f4d48c fff0bb"),
}
SEEDS = {"dry": "bf864d e4b877 f6da9e fff2d1", "drying": "b88041 d7a85d f0ca85 fce5aa",
         "green": "818139 a3a54d c9ce73 e9e8a9"}


def paint(stage, index, tall):
    rows = [[(0, 0, 0, 0)] * 16 for _ in range(32 if tall else 16)]
    ramps = [palette(s) for s in COLORS[stage]]
    seeds = palette(SEEDS[stage])

    def put(x, y, color):
        assert 0 <= x < 16 and 0 <= y < len(rows)
        rows[-1-y][x] = color

    def draw(path, n):
        end = path[-1]
        xs = [int(c, 16) for c in path.rstrip('/-+')]
        ramp = ramps[(n + index) % 3 == 1]
        for y, x in enumerate(xs):
            tone = min(5, (6*y + (n % 3)*2) // len(xs))
            if y and x != xs[y-1]:
                put(xs[y-1], y, ramp[max(0, tone-1)])
            put(x, y, ramp[tone])
        side = -1 if x < 8 else 1
        if end == '/':
            put(x+side, y, ramp[5])
            put(x+side, y-1, ramp[4])
        elif end == '-':
            put(x, y, ramp[3])
        elif end == '+':
            # Offset pairs of grains, tapering to a single awn.
            for i, grains in enumerate(((0,), (-1, 0), (0, 1), (-1, 0, 1), (0, 1), (1, 2), (1,))):
                for dx in grains:
                    tone = min(3, (i+1)//2 + (dx > 0))
                    put(x + side*dx, y+i, seeds[tone])
        else:
            put(x, y, ramp[6])

    if tall:
        for n, path in enumerate(REEDS[index]):
            draw(path, n)
    for n, path in enumerate(LEAVES[(0, 2, 5, 1)[index] if tall else index]):
        draw(path, n)
    return rows


def fan(slot, angle, axis="y", z=8):
    return {"from": [0, 0, z], "to": [16, 16, z], "shade": False,
            "rotation": {"axis": axis, "origin": [8, 0, z], "angle": angle},
            "faces": {"south": {"uv": [0, 0, 16, 16], "texture": f"#{slot}"},
                      "north": {"uv": [16, 0, 0, 16], "texture": f"#{slot}"}}}


def spine():
    # A one-pixel stalk. Its foot is buried, so there is no underside.
    faces = {face: {"uv": [u, 0, u+1, 11], "texture": "#stem"}
             for face, u in (("north", 0), ("south", 0), ("west", 1), ("east", 1))}
    faces["up"] = {"uv": [0, 0, 1, 1], "texture": "#stem"}
    return {"from": [8.5, -0.25, 9], "to": [9.5, 10.75, 10], "shade": False,
            "rotation": {"axis": "x", "origin": [9, 0, 9.5], "angle": 22.5}, "faces": faces}


def variants():
    crossed = [fan(0, 45), fan(1, -45)]
    return {
        "dry_grass": [((0, 1, 2), crossed + [fan(2, 22.5, "x", 9)]),
                      ((3, 4), crossed), ((5, 2), crossed + [spine()]), ((1, 4), crossed)],
        "tall_dry_grass_bottom": [((0, 1, 2), crossed + [fan(2, -22.5, "x", 7)]),
                                  ((3, 2, 1), crossed + [fan(2, 22.5, "x", 9)])],
        "tall_dry_grass_top": [((0, 1), crossed), ((3, 2), crossed)],
    }


def generate(folder):
    """Write only the two plant blocks and their textures. No data or runtime hooks."""
    for block in ("dry_grass", "tall_dry_grass"):
        state = Path(f"blockstates/{block}.json")
        write_json(folder / state, json.loads((ASSETS / state).read_text()))
    shapes = variants()
    for stage in STAGES:
        ramp = palette(COLORS[stage][0])
        stem = [[ramp[i], ramp[max(0, i-1)]] + [(0, 0, 0, 0)]*14
                for i in (6, 5, 5, 4, 4, 3, 3, 2, 2, 1, 0, 0, 0, 0, 0, 0)]
        write_png(folder / f"textures/block/grass_stem_{stage}.png", stem)
        for base, forms in shapes.items():
            for i, (slots, elements) in enumerate(forms):
                name = f"{base}_{stage}" + (f"_{i}" if i else "")
                textures = {}
                for slot, idx in enumerate(slots):
                    # The third card on tall grass is a separate short skirt.
                    skirt = slot == 2 and base.endswith("bottom")
                    prefix = "dry_grass" if skirt else base
                    tex = f"{prefix}_{stage}" + (f"_{idx}" if idx else "")
                    pixels = paint(stage, idx, prefix.startswith("tall"))
                    write_png(folder / f"textures/block/{tex}.png",
                              pixels[:16] if prefix.endswith("top") else pixels[-16:])
                    textures[str(slot)] = "antcolonies:block/" + tex
                if base == "dry_grass" and i == 2:
                    textures["stem"] = f"antcolonies:block/grass_stem_{stage}"
                textures["particle"] = textures["0"]
                write_json(folder / f"models/block/{name}.json", {
                    "ambientocclusion": False, "render_type": "minecraft:cutout",
                    "textures": textures, "elements": elements})


def pack(folder):
    out = ROOT / "build/Savanna-Grass-V2.zip"
    out.parent.mkdir(exist_ok=True)
    with ZipFile(out, "w", ZIP_DEFLATED) as z:
        z.writestr("pack.mcmeta", json.dumps({"pack": {"pack_format": 34,
                   "description": "Ant Colonies | Savanna grass V2"}}))
        for file in sorted(folder.rglob("*")):
            if file.is_file():
                z.write(file, "assets/antcolonies/" + file.relative_to(folder).as_posix())
    print("Wrote", out)
