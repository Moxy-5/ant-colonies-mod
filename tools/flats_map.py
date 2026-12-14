"""
What really lies on the deadwood flats of a saved world, with no game running: a map from above and a count, for a before and
after of any change to the flats (made 2026-12-13, docs/plans/deadwood-flats.md, "Fuller flats").

    FLIGHT_FROM=-5200,-5152 tools/flight.sh 424242 60          new land over a flat of map seed 424242
    python tools/flats_map.py run-flight/world <out.png> [x0 z0 x1 z1]

The map: 2 pixels a block, the grounds in their own colours, dead wood black (a lying trunk's blocks and a standing one's foot;
boughs in the air left out), hollow logs dark blue, stumps dark red, bark curls and broken boughs brown, boulders grey, pan clay near white, water blue, skeletons and buried
ribs red, skulls magenta, loose bones pink, clipped tufts dark green, the other grass gold. The counts are of the flats' own chunks (half
their ground or more the flats') and of everything in them by the square kilometre.
"""
import math
import pathlib
import sys

from PIL import Image

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import land_shot  # noqa: E402

FLATS = {"dust_earth": (180, 138, 87), "hardpan_flat": (198, 167, 121), "hardpan_cracked": (187, 156, 112), "pebble_grit": (175, 150, 115)}
PAN = {"alkali_pan_clay": (240, 232, 208), "alkali_pan_tracks_hoof": (205, 182, 145), "alkali_pan_tracks_paw": (205, 150, 120)}
OTHER = {"straw_turf": (185, 139, 66), "ochre_earth": (165, 113, 59), "red_earth": (159, 77, 48), "savanna_boulder": (110, 110, 112), "savanna_stone": (110, 110, 112),
         "grass_block": (120, 130, 60), "water": (60, 110, 200), "sand": (219, 207, 163)}
OVER = {"leadwood_limb": (20, 16, 14), "leadwood_dead_stump": (120, 20, 10), "leadwood_bark_curls": (110, 70, 35), "leadwood_broken_bough": (110, 70, 35), "silver_hollow_log": (70, 80, 120),
        "buffalo_ribcage": (230, 0, 0),
        "buffalo_skull": (220, 0, 200), "savanna_bones_scatter": (255, 120, 170), "savanna_boulder": (95, 95, 98), "dust_drift": (214, 178, 128), "savanna_cobbles": (140, 138, 132)}


def columns(world, cx, cz):
    """The chunk's 256 columns as (ground's name, its height, what stands on it: (name, properties) or None), or None if it was never made."""
    made = land_shot.chunk(world, cx, cz)
    if made is None:
        return None
    cells = {}
    for sy, (palette, data) in made.items():
        if sy < 2 or sy > 8 or len(palette) == 1 and palette[0]["Name"] == "minecraft:air":
            continue
        bits = max(4, (len(palette) - 1).bit_length())
        each, mask = 64 // bits, (1 << bits) - 1
        cells[sy] = [palette[(data[i // each] >> bits * (i % each)) & mask if data else 0] for i in range(4096)]
    out = []
    ground = set(FLATS) | set(PAN) | set(OTHER) | {"dirt", "coarse_dirt", "stone", "gravel", "river_mud", "wet_silt", "savanna_mud", "acacia_rooted_turf"}
    for i in range(256):
        found = None
        for y in range(16 * 9 - 1, 31, -1):
            sec = cells.get(y >> 4)
            if sec is None:
                continue
            state = sec[(y & 15) << 8 | i]
            name = state["Name"].split(":")[1]
            if name in ground and name != "savanna_boulder":
                over = cells.get(y + 1 >> 4)
                on = over[(y + 1 & 15) << 8 | i] if over else None
                found = (name, y, None if on is None or on["Name"].endswith("air") else (on["Name"].split(":")[1], on.get("Properties", {})))
                break
        out.append(found)
    return out


def main():
    world, out = sys.argv[1], sys.argv[2]
    if len(sys.argv) > 6:
        x0, z0, x1, z1 = (int(v) >> 4 for v in sys.argv[3:7])
        chunks = [(cx, cz) for cx in range(x0, x1 + 1) for cz in range(z0, z1 + 1)]
    else:
        chunks = []
        for file in (pathlib.Path(world) / "region").glob("r.*.mca"):
            _, rx, rz, _ = file.name.split(".")
            chunks += [(int(rx) * 32 + i, int(rz) * 32 + j) for i in range(32) for j in range(32)]
    land = {}
    for c in chunks:
        made = columns(world, *c)
        if made and sum(1 for m in made if m and (m[0] in FLATS or m[0] in PAN)) > 0:
            land[c] = made
    flats = {c for c, made in land.items() if sum(1 for m in made if m and (m[0] in FLATS or m[0] in PAN)) >= 128}
    if not flats:
        print("no flats in this land")
        return
    at = {}
    for (cx, cz), made in land.items():
        for i, m in enumerate(made):
            if m:
                at[cx * 16 + (i & 15), cz * 16 + (i >> 4)] = m

    # trees: the standing ones by the seed their foot keeps; then the pieces of limb at the ground that no foot is in, those within 3 blocks of each other one trunk
    def patches(spots, near):
        left, out = set(spots), []
        while left:
            todo, patch = [left.pop()], []
            while todo:
                x, z = todo.pop()
                patch.append((x, z))
                for dx in range(-near, near + 1):
                    for dz in range(-near, near + 1):
                        if (x + dx, z + dz) in left:
                            left.remove((x + dx, z + dz))
                            todo.append((x + dx, z + dz))
            out.append(patch)
        return out

    inside = {p: m for p, m in at.items() if (p[0] >> 4, p[1] >> 4) in flats}
    on = lambda name: [p for p, m in inside.items() if m[2] and m[2][0] == name]
    wood = on("leadwood_limb")
    feet = {p: f for p, f in land_shot.FEET.items() if (p[0] >> 4, p[1] >> 4) in flats}
    names = ("sentinel", "stag", "trunk", "giant", "pole")
    standing = [[p] for p in feet]
    trunks = [t for t in patches(wood, 2) if len(t) >= 3 and not any(abs(x - fx) < 3 and abs(z - fz) < 3 for x, z in t for fx, fz in feet)]
    trees = standing + trunks
    pans = [p for p in patches([p for p, m in inside.items() if m[0] in PAN], 1) if len(p) > 20]
    tufts = [p for p, m in inside.items() if m[2] and m[2][0] in ("dry_grass",) and m[0] in FLATS]
    logs = sum(1 for m in inside.values() if m[2] and m[2][0] == "silver_hollow_log" and m[2][1].get("segment") == "0")
    piles = on("dust_drift")
    foot = lambda t, spots: any((x + dx, z + dz) in spots for x, z in t for dx in range(-3, 4) for dz in range(-3, 4))  # noqa: E731
    dusty, green = set(piles), set(tufts)
    round_foot = [(foot(t, dusty), foot(t, green)) for t in trees]
    cover = set(wood) | set(on("leadwood_dead_stump")) | set(on("savanna_boulder"))
    rocks = patches([p for p, m in inside.items() if m[2] and m[2][0] == "savanna_boulder"], 2)

    def by(p, reach=2):
        x, z = p
        h = at[p][1]
        for dx in range(-reach, reach + 1):
            for dz in range(-reach, reach + 1):
                q = (x + dx, z + dz)
                if q in cover:
                    return "cover"
                if q in at and at[q][1] == h + 1:
                    return "step"
        return "open"

    ribs = [m[2][1].get("part", "?") for m in inside.values() if m[2] and m[2][0] == "buffalo_ribcage"]
    in_pans = sum(1 for m in inside.values() if m[2] and m[2][0] == "buffalo_ribcage" and m[2][1].get("part") == "front" and m[0] in PAN)
    km2 = len(flats) * 256 / 1e6
    beside = {}
    for t in tufts:
        k = by(t)
        beside[k] = beside.get(k, 0) + 1
    print("%d chunks of flats, %.2f km2" % (len(flats), km2))
    each = {c: 0 for c in flats}
    for t in trees:
        each[int(sum(q[0] for q in t) / len(t)) >> 4, int(sum(q[1] for q in t) / len(t)) >> 4] = each.get((int(sum(q[0] for q in t) / len(t)) >> 4, int(sum(q[1] for q in t) / len(t)) >> 4), 0) + 1
    print("chunks by their dead trees: " + ", ".join("%d with %d" % (sum(1 for c in flats if each[c] == n), n) for n in range(max(each.values()) + 1)))
    print("standing: " + ", ".join("%d %ss" % (sum(1 for f in feet.values() if f[0] == k), names[k]) for k in range(5) if k != 2) + "; blocks of wood in a chunk: %.0f" % (
        sum(1 for x, y, z in land_shot.CUBES if (x >> 4, z >> 4) in flats) / len(flats)))
    for name, n in (("dead trees, standing and lying", len(trees)), ("  standing", len(standing)), ("  lying trunks (none by a standing one counted)", len(trunks)), ("stumps", len(on("leadwood_dead_stump"))), ("bark curls", len(on("leadwood_bark_curls"))), ("broken boughs", len(on("leadwood_broken_bough"))), ("hollow logs", logs),
                    ("boulders", len(rocks)), ("dry pans", len(pans)), ("rib cages, whole skeletons", ribs.count("front")), ("  of them in pans", in_pans),
                    ("buried ribs", ribs.count("buried")), ("skulls", len(on("buffalo_skull"))), ("loose bones", len(on("savanna_bones_scatter"))),
                    ("clipped tufts", len(tufts)), ("  within 2 blocks of wood or rock", beside.get("cover", 0)), ("  at a step", beside.get("step", 0)),
                    ("  in the open", beside.get("open", 0)), ("blocks with dust piled up", len(piles))):
        print("%7d  %-40s %8.0f a km2, one to %4.0f by %.0f" % (n, name, n / km2, math.sqrt(1e6 * km2 / max(1, n)), math.sqrt(1e6 * km2 / max(1, n))))
    print("within 3 blocks of a dead tree: " + ", ".join("%s at %.0f%%" % (what, 100 * sum(1 for r in round_foot if r == k) / max(1, len(trees))) for what, k in
          (("dust", (True, False)), ("grass", (False, True)), ("both", (True, True)), ("neither", (False, False)))))
    bones = {(x >> 4, z >> 4) for (x, z), m in inside.items() if m[2] and m[2][0] in ("buffalo_ribcage", "buffalo_skull", "savanna_bones_scatter")}
    print("bones in one chunk in %.1f" % (len(flats) / max(1, len(bones))))
    for p in sorted(pans, key=len, reverse=True):
        xs, zs = [q[0] for q in p], [q[1] for q in p]
        print("         a pan of %d blocks round %d %d" % (len(p), sum(xs) / len(p), sum(zs) / len(p)))
    # how far it is from anywhere on the flats to the nearest dead tree (looked at every 8 blocks)
    feet = [(sum(q[0] for q in t) / len(t), sum(q[1] for q in t) / len(t)) for t in trees]
    if feet:
        away = sorted(min(math.hypot(cx * 16 + dx - fx, cz * 16 + dz - fz) for fx, fz in feet) for cx, cz in flats for dx in (4, 12) for dz in (4, 12))
        print("to the nearest dead tree: middle value %.0f blocks, nine in ten under %.0f, the farthest %.0f" % (away[len(away) // 2], away[len(away) * 9 // 10], away[-1]))

    x0, z0 = min(p[0] for p in at), min(p[1] for p in at)
    image = Image.new("RGB", (2 * (max(p[0] for p in at) - x0 + 1), 2 * (max(p[1] for p in at) - z0 + 1)), (40, 44, 48))
    colours = {**OTHER, **PAN, **FLATS}
    for (x, z), (ground, h, over) in at.items():
        c = colours.get(ground, (120, 110, 90))
        if over:
            name = over[0]
            c = OVER.get(name, (40, 90, 40) if name == "dry_grass" and ground in FLATS else (228, 186, 90) if "grass" in name else c)
        for k in range(4):
            image.putpixel((2 * (x - x0) + k % 2, 2 * (z - z0) + k // 2), c)
    image.save(out)
    print("map: %s, its corner %d %d" % (out, x0, z0))


if __name__ == "__main__":
    main()
