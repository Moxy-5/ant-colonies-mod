"""
A picture of real land from a saved world with no game running: reads the blocks out of the world's region files and draws
them with tools/block_shot.js (the mod's own block models; Minecraft's blocks draw as plain grey, plants of cross pictures
are left out). Boulders, the limbs made of quarter cubes (acacias, dead leadwoods, shepherd's trees, the last with the leaves round them) and the dust at their feet,
which the game draws with code, are drawn as plain boxes.

    python tools/land_shot.py <world folder> <out.png> <x0> <z0> <x1> <z1> [--from x,y,z] [--at x,y,z] [--fov 60] [--size 1200x700]
    python tools/land_shot.py <world folder> --count <x0> <z0> <x1> <z1>      how many of each of the mod's blocks lie there

Without --from it looks from over the north-west corner. Made 2026-12-13 for the deadwood flats' dried pans: what new land
really laid, looked at while films wait for the user's word. Save the world first (save-all flush).
"""
import json
import os
import pathlib
import struct
import subprocess
import sys
import zlib

ROOT = pathlib.Path(__file__).resolve().parent.parent
ASSETS = [ROOT / m / "src/main/resources/assets" for m in ("savanna", "framework")]
if os.environ.get("BLOCK_SHOT_ASSETS"):  # Minecraft's own blocks drawn true: the assets folder taken out of its resources (models/block, blockstates, textures/block)
    ASSETS.append(pathlib.Path(os.environ["BLOCK_SHOT_ASSETS"]))


def nbt(data):
    """A named binary tag read into dicts and lists (long arrays as lists of unsigned longs)."""
    at = 0

    def take(form):
        nonlocal at
        size = struct.calcsize(form)
        out = struct.unpack_from(form, data, at)
        at += size
        return out

    def text():
        nonlocal at
        n, = take(">H")
        at += n
        return data[at - n:at].decode("utf-8", "replace")

    def value(kind):
        nonlocal at
        if kind in (1, 2, 3, 4, 5, 6):
            return take({1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[kind])[0]
        if kind == 7:
            n, = take(">i")
            at += n
            return data[at - n:at]
        if kind == 8:
            return text()
        if kind == 9:
            inner, n = take(">bi")
            return [value(inner) for _ in range(n)]
        if kind == 10:
            out = {}
            while True:
                k, = take(">b")
                if k == 0:
                    return out
                name = text()
                out[name] = value(k)
        n, = take(">i")
        return list(take(">%d%s" % (n, "i" if kind == 11 else "Q")))

    kind, = take(">b")
    text()
    return value(kind)


CUBES = {}  # the quarter cubes of the limbs in the chunks read so far: a block's masks, bit ly * 16 + lz * 4 + lx
FEET = {}  # the feet of the dead forest's standing trees in the chunks read so far: (x, z) -> (which of the forms, its seed); block/AcaciaLimbBlockEntity
DEAD = set()  # the limbs of dead bark (AcaciaTiles.DEAD_SILVER)
SHEPHERD = {"top": "leaves_flush", "mid": "leaves", "shade": "leaves_shade", "dry": "leaves_scorched"}  # its leaf's picture by the limb's leaf


def chunk(world, cx, cz, kept={}):
    """The chunk's sections as {y: (palette, data)}; None if it was never made."""
    file = pathlib.Path(world) / "region" / ("r.%d.%d.mca" % (cx >> 5, cz >> 5))
    if file not in kept:
        kept[file] = file.read_bytes() if file.exists() else b""
    raw = kept[file]
    i = 4 * ((cx & 31) + 32 * (cz & 31))
    where = int.from_bytes(raw[i:i + 3], "big") * 4096 if raw else 0
    if not where:
        return None
    size, how = struct.unpack_from(">ib", raw, where)
    body = raw[where + 5:where + 4 + size]
    tag = nbt(zlib.decompress(body) if how == 2 else body)
    if tag.get("Status", "") not in ("minecraft:full", "full"):
        return None
    out = {}
    for s in tag["sections"]:
        states = s.get("block_states")
        if states:
            out[s["Y"]] = (states["palette"], states.get("data"))
    for e in tag.get("block_entities", []):
        if "cubes" in e:
            CUBES[e["x"], e["y"], e["z"]] = e["cubes"]["masks"]
            if 10 in e["cubes"]["tiles"]:
                DEAD.add((e["x"], e["y"], e["z"]))
        if e.get("tree"):
            FEET[e["x"], e["z"]] = ((e["tree"] >> 32) - 1, e["tree"])
    return out


def blocks(world, x0, z0, x1, z1):
    """{(x, y, z): block state} of everything but air."""
    out = {}
    for cx in range(x0 >> 4, (x1 >> 4) + 1):
        for cz in range(z0 >> 4, (z1 >> 4) + 1):
            made = chunk(world, cx, cz)
            for sy, (palette, data) in (made or {}).items():
                if len(palette) == 1 and palette[0]["Name"] == "minecraft:air":
                    continue
                bits = max(4, (len(palette) - 1).bit_length())
                each, mask = 64 // bits, (1 << bits) - 1
                for i in range(4096):
                    x, z = cx * 16 + (i & 15), cz * 16 + (i >> 4 & 15)
                    if not (x0 <= x <= x1 and z0 <= z <= z1):
                        continue
                    state = palette[(data[i // each] >> bits * (i % each)) & mask if data else 0]
                    if not state["Name"].endswith("air"):
                        out[x, sy * 16 + (i >> 8), z] = state
    return out


CELLS = ("low_nw", "low_ne", "low_sw", "low_se", "high_nw", "high_ne", "high_sw", "high_se")


def quarters(at, state):
    """Which of a block's 64 quarter cubes a boulder's or a limb's piece fills, as (lx, ly, lz); None for any other block."""
    if state["Name"] == "antcolonies:savanna_boulder":
        on = [state["Properties"][c] == "true" for c in CELLS]
        return {(x, y, z) for x in range(4) for y in range(4) for z in range(4) if on[x // 2 + z // 2 * 2 + y // 2 * 4]}
    if at in CUBES:
        return {(b & 3, b >> 4, b >> 2 & 3) for m in CUBES[at] for b in range(64) if m >> b & 1}
    return None


def cube_tree(state):
    """The tree of cubes a limb belongs to whose leaves are drawn round it, or ""."""
    return next((k for k in ("shepherds_tree", "corkwood", "rock_fig") if state["Name"] == "antcolonies:" + k + "_limb"), "")


def drawn_by_code(land, at, state):
    """The boxes of a boulder's or limb's piece, and of the dust that runs on to it (block/ground/DustFill)."""
    (x, y, z), fill, out = at, quarters(at, state), []
    tree = cube_tree(state)
    picture = "antcolonies:block/" + (tree + ("_dead_bark" if at in DEAD else "_bark") if tree in ("corkwood", "rock_fig") else "savanna_stone" if "boulder" in state["Name"] else "shepherds_tree_" + ("dead_bark" if at in DEAD else "bark") if "shepherd" in state["Name"] else "leadwood_dead_bark")
    for ly in range(4):
        for lz in range(4):
            run = [lx for lx in range(4) if (lx, ly, lz) in fill]
            for lx in run:
                if lx - 1 not in run:
                    to = next(e for e in range(lx + 1, 5) if e not in run)
                    out.append([x + lx / 4, y + ly / 4, z + lz / 4, x + to / 4, y + ly / 4 + .25, z + lz / 4 + .25, picture])
    deep = {}
    for dx, dz in ((0, -1), (1, 0), (0, 1), (-1, 0)):
        pile = land.get((x + dx, y, z + dz), {"Name": ""})
        if pile["Name"] != "antcolonies:dust_drift":
            continue
        layers = int(pile["Properties"]["layers"])
        for row in range(4):
            way = [((3 if dx > 0 else 0) - dx * i if dx else row, (3 if dz > 0 else 0) - dz * i if dz else row) for i in range(4)]
            run = next((i for i, (lx, lz) in enumerate(way) if (lx, int((layers * 2 - 1) / 4), lz) in fill), None)
            for c in way[:2 if run is None else run]:
                deep[c] = max(deep.get(c, 0), layers)
    for (lx, lz), layers in deep.items():
        out.append([x + lx / 4, y, z + lz / 4, x + lx / 4 + .25, y + layers / 8, z + lz / 4 + .25, "antcolonies:block/dust_earth"])
    return out


def look(state, kept={}):
    """The model and turn a block state is drawn with."""
    name, props = state["Name"], state.get("Properties", {})
    key = (name, tuple(sorted(props.items())))
    if key not in kept:
        space, path = name.split(":")
        kept[key] = (space + ":block/" + path, 0)
        for assets in ASSETS:
            file = assets / space / "blockstates" / (path + ".json")
            if file.exists():
                for want, model in json.loads(file.read_text(encoding="utf-8")).get("variants", {}).items():
                    if all(props.get(p.split("=")[0]) == p.split("=")[1] for p in want.split(",") if p):
                        model = model[0] if isinstance(model, list) else model
                        kept[key] = (model["model"], model.get("y", 0))
                        break
    return kept[key]


def scene_of(land, x0, z0, x1, z1):
    """What tools/block_shot.js draws of a piece of land: the blocks that show, and the boxes of what the game draws with code."""
    sides = [(1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1), (0, 0, -1)]
    seen, boxes, top = [], [], max(y for _, y, _ in land)
    for (x, y, z), s in land.items():
        beside = [(x + a, y + b, z + c) for a, b, c in sides]
        if any(p not in land and x0 <= p[0] <= x1 and z0 <= p[2] <= z1 or p in land and not full(land[p]) for p in beside) and y > top - 64:
            if quarters((x, y, z), s) is not None:
                boxes += drawn_by_code(land, (x, y, z), s)
                if cube_tree(s) and s["Properties"]["leaf"] != "none":
                    seen.append([x, y, z, "antcolonies:block/" + cube_tree(s) + "_" + SHEPHERD[s["Properties"]["leaf"]], 0])
                continue
            if s["Name"] == "antcolonies:granite_lichen":  # (a thin plate on each side it clings to)
                for side, plate in {"down": (0, 0, 0, 1, .02, 1), "up": (0, .98, 0, 1, 1, 1), "north": (0, 0, 0, 1, 1, .02), "south": (0, 0, .98, 1, 1, 1), "west": (0, 0, 0, .02, 1, 1), "east": (.98, 0, 0, 1, 1, 1)}.items():
                    if s["Properties"][side] == "true":
                        boxes.append([x + plate[0], y + plate[1], z + plate[2], x + plate[3], y + plate[4], z + plate[5], "antcolonies:block/granite_lichen_" + s["Properties"]["tone"]])
                continue
            model, turn = look(s)
            seen.append([x, y, z, model, turn])
    return {"blocks": seen, "boxes": boxes, "from": [x0, top + 12, z0], "at": [(x0 + x1) / 2, top - 6, (z0 + z1) / 2], "fov": 60}


def main():
    args, opt = [], {}
    rest = iter(sys.argv[1:])
    for a in rest:
        if a == "--count":
            opt["count"] = True
        elif a.startswith("--"):
            opt[a[2:]] = next(rest)
        else:
            args.append(a)
    world = args[0]
    x0, z0, x1, z1 = map(int, args[-4:])
    land = blocks(world, x0, z0, x1, z1)
    if "count" in opt:
        counts = {}
        for s in land.values():
            if not s["Name"].startswith("minecraft:"):
                counts[s["Name"]] = counts.get(s["Name"], 0) + 1
        for name, n in sorted(counts.items(), key=lambda e: -e[1]):
            print("%7d  %s" % (n, name))
        return
    scene = scene_of(land, x0, z0, x1, z1)
    file = ROOT / "savanna/build/land_shot.json"
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(json.dumps(scene))
    more = [v for k in ("from", "at", "fov", "size") if k in opt for v in ("--" + k, opt[k])]
    subprocess.run(["node", str(ROOT / "tools/block_shot.js"), args[1], str(file)] + more, check=True)


def full(state):
    """Whether it hides what is behind it (near enough: the mod's small things and Minecraft's plants do not)."""
    name = state["Name"]
    return not any(w in name for w in ("bone", "skull", "ribcage", "grass", "cobbles", "boulder", "limb", "curls", "stump", "water", "leaves", "ramp", "slab", "stairs", "_wall", "flower", "branch", "bough", "hollow_log",
                                       "bush", "fern", "stick", "snow", "carpet", "dust_drift", "litter", "twigs", "mistletoe", "seedling", "guard", "black_thorn", "lily", "lotus", "algae", "silk", "truffle", "tsamma", "devils_claw", "rose_plume", "aloe", "sansevieria", "shrub", "lichen")) or name.endswith("grass_block")


if __name__ == "__main__":
    main()
