"""
The holes in the savanna's ground in a saved world (ravines, cave mouths, pits), counted with no game running: for a before
and after of BUGS 660 (made 2026-12-15). A hole is a patch of 6 columns or more that lie 4 blocks or more under the land
within 12 blocks of them (the middle height of it), in a savanna biome; water counts as ground, so a river is none.

    FLIGHT_FROM=-4800,-1980 tools/flight.sh 20261106 75
    python tools/land_holes.py run-flight/world [least depth]
"""
import pathlib
import statistics
import struct
import sys
import zlib

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import land_shot  # noqa: E402

OURS = {"minecraft:savanna", "minecraft:savanna_plateau"}


def read(world):
    """{(x, z): (top block's height, surface biome)} of every finished chunk."""
    out, biomes = {}, {}
    for file in sorted((pathlib.Path(world) / "region").glob("r.*.mca")):
        raw = file.read_bytes()
        for i in range(1024):
            where = int.from_bytes(raw[4 * i:4 * i + 3], "big") * 4096 if len(raw) > 4096 else 0
            if not where:
                continue
            size, how = struct.unpack_from(">ib", raw, where)
            tag = land_shot.nbt(zlib.decompress(raw[where + 5:where + 4 + size]))
            if tag.get("Status") not in ("minecraft:full", "full"):
                continue
            tops = tag["Heightmaps"]["MOTION_BLOCKING_NO_LEAVES"]
            sections = {s["Y"]: s.get("biomes") for s in tag["sections"]}
            for c in range(256):
                y = (tops[c // 7] >> 9 * (c % 7) & 511) - 65
                at = sections.get(80 >> 4)  # (the savanna's plains stand at 64 to 80; a biome is the same all the way up)
                palette, data = at["palette"], at.get("data")
                q = (c >> 6) * 4 + (c & 15) // 4
                bits = max(1, (len(palette) - 1).bit_length())
                biome = palette[data[q // (64 // bits)] >> bits * (q % (64 // bits)) & (1 << bits) - 1] if data else palette[0]
                out[tag["xPos"] * 16 + (c & 15), tag["zPos"] * 16 + (c >> 4)] = (y, biome)
    return out


def main():
    least = int(sys.argv[2]) if len(sys.argv) > 2 else 4
    land = read(sys.argv[1])
    ours = {p for p, (_, b) in land.items() if b in OURS or b.startswith("antcolonies:")}
    middles = {}
    for x, z in {(x >> 2, z >> 2) for x, z in ours}:
        near = [land[p][0] for dx in range(-12, 16, 3) for dz in range(-12, 16, 3) if (p := (x * 4 + dx, z * 4 + dz)) in land]
        middles[x, z] = statistics.median(near)
    low = {p for p in ours if land[p][0] <= middles[p[0] >> 2, p[1] >> 2] - least}
    holes = []
    while low:
        at, hole = [low.pop()], []
        while at:
            x, z = at.pop()
            hole.append((x, z))
            for p in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
                if p in low:
                    low.remove(p)
                    at.append(p)
        if len(hole) >= 6:
            holes.append(hole)
    holes.sort(key=len, reverse=True)
    for h in holes:
        x, z = h[len(h) // 2]
        print("%5d columns, %3d deep, near %d %d, %s" % (len(h), max(middles[a >> 2, b >> 2] - land[a, b][0] for a, b in h), x, z, land[x, z][1]))
    side = round((len(ours) / max(1, len(holes))) ** 0.5)
    print("%d holes in %d savanna columns (%.2f square km): one to %d by %d blocks" % (len(holes), len(ours), len(ours) / 1e6, side, side))


if __name__ == "__main__":
    main()
