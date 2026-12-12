import json, os, sys, zipfile
root = sys.argv[1]
jar = sys.argv[2]
S = 0.4            # peaks squeezed to 0.4 of their height (factor's rough drop starts at 0.45)
E_LO, E_HI = 0.2, 0.36   # erosion target, inside band 4, clear of the 0.4+ rough splines
A = (E_LO + E_HI) / 2; B = (E_HI - E_LO) / 2   # target = A + B*R
# The drylands (2026-12-12, docs/plans/dry-savanna.md, "Step 1, as built"): rivers end where the land turns dry.
# Minecraft's rivers run where its weirdness noise crosses zero, and everything reads that one noise: the land (its
# "peaks and valleys" is the weirdness folded, which cuts the channel and lays the floodplain) and the biomes (the river
# and floodplain biomes are the bands nearest zero). So the weirdness itself is moved away from zero by how dry the
# savanna is there (antcolonies:rivers_end, worldgen/Drylands.RiversEnd): the valleys' depth times (1 - dryness), so a
# river narrows, shallows and is gone, the ground where it would have run is level plain, and the water and its biome
# always agree. The dryness (antcolonies:<pre>/river_dryness) is a step on the humidity, 1 at RIVERS_END or less, 0
# from RIVERS_FULL, times the savanna's own warm band (WARM_FROM to WARM_TO, SavannaRegion.SHAPE), 0 at its two edges
# and whole EDGE inside them: nothing outside a savanna changes, and a river that comes in from the plains or the
# desert runs a little way into the dry savanna and ends there (measured 2026-12-12: masked by the land's own mask,
# which fades out over 0.1 of temperature, rivers thinned up to 350 blocks outside a savanna, a sixth as many again
# as inside), and only on land (the shore, antcolonies:<pre>/shore, written by flat_offset.py: 0 in the sea, BUGS
# 616), so the sea and its islands keep Minecraft's own weirdness. The same numbers as worldgen/Drylands and
# SavannaRegion (a build check, DrylandsTest, reads the written file against them). Minecraft's Large Biomes worlds share its weirdness with normal ones, so the
# one function holds both sizes' dryness and the running world picks (Drylands.largeWorld).
RIVERS_END, RIVERS_FULL = -0.02, 0.12
WARM_FROM, WARM_TO, EDGE = 0.05, 0.6, 0.02
def w(path, obj):
    # every land part wrapped in antcolonies:shared (savanna loading round 2): the same part, wired once per wiring
    if '/density_function/' in path and obj.get("type") != "antcolonies:shared":
        obj = {"type": "antcolonies:shared", "argument": obj}
    p = os.path.join(root, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', newline='\n') as f: json.dump(obj, f, indent=2); f.write('\n')
def noise(n):
    return {"type":"minecraft:shifted_noise","noise":n,"shift_x":"minecraft:shift_x","shift_y":0.0,"shift_z":"minecraft:shift_z","xz_scale":0.25,"y_scale":0.0}
def spline(coord, pts):
    return {"type":"minecraft:spline","spline":{"coordinate":coord,"points":[{"location":l,"value":v,"derivative":0.0} for l,v in pts]}}
z = zipfile.ZipFile(jar)
vanilla_folded = json.loads(z.read('data/minecraft/worldgen/density_function/overworld/ridges_folded.json'))
w("antcolonies/worldgen/density_function/overworld/raw_ridges.json", json.loads(z.read('data/minecraft/worldgen/density_function/overworld/ridges.json')))
w("minecraft/worldgen/density_function/overworld/ridges.json", {"type":"minecraft:flat_cache","argument":{"type":"antcolonies:rivers_end",
    "ridges":"antcolonies:overworld/raw_ridges",
    "dryness":"antcolonies:overworld/river_dryness",
    "dryness_large":"antcolonies:overworld_large_biomes/river_dryness"}})
for pre, sfx in (("overworld", ""), ("overworld_large_biomes", "_large")):
    ns = "antcolonies:" + pre + "/"
    w(f"antcolonies/worldgen/density_function/{pre}/raw_erosion.json", {"type":"minecraft:flat_cache","argument":noise("minecraft:erosion"+sfx)})
    mask = {"type":"minecraft:mul",
            "argument1": spline(noise("minecraft:temperature"+sfx), [(-0.06,0.0),(0.05,1.0),(0.6,1.0),(0.7,0.0)]),
            "argument2": spline(noise("minecraft:vegetation"+sfx), [(0.3,1.0),(0.42,0.0)])}
    w(f"antcolonies/worldgen/density_function/{pre}/savanna_flatness.json",
      {"type":"minecraft:flat_cache","argument":{"type":"antcolonies:whole_savanna","argument":mask}})
    w(f"antcolonies/worldgen/density_function/{pre}/river_dryness.json", {"type":"minecraft:mul",
        "argument1": {"type":"antcolonies:whole_savanna","argument":
            spline(noise("minecraft:temperature"+sfx), [(WARM_FROM,0.0),(WARM_FROM+EDGE,1.0),(WARM_TO-EDGE,1.0),(WARM_TO,0.0)])},
        "argument2": {"type":"minecraft:mul", "argument1": ns + "shore",
            "argument2": spline(noise("minecraft:vegetation"+sfx), [(RIVERS_END,1.0),(RIVERS_FULL,0.0)])}})
    R = ns + "raw_erosion"; M = ns + "savanna_flatness"
    # erosion' = R + M*(A + B*R - R)
    w(f"minecraft/worldgen/density_function/{pre}/erosion.json",
      {"type":"minecraft:flat_cache","argument":{"type":"minecraft:add","argument1":R,"argument2":{"type":"minecraft:mul","argument1":M,
        "argument2":{"type":"minecraft:add","argument1":A,"argument2":{"type":"minecraft:mul","argument1":B-1.0,"argument2":R}}}}})
    w(f"antcolonies/worldgen/density_function/{pre}/raw_ridges_folded.json", {"type":"minecraft:flat_cache","argument":vanilla_folded})
    F = ns + "raw_ridges_folded"
    # folded' = F - M*(1-S)*max(F,0): valleys (rivers) untouched, peaks squeezed
    folded = {"type":"minecraft:flat_cache","argument":{"type":"minecraft:add","argument1":F,"argument2":{"type":"minecraft:mul",
        "argument1":{"type":"minecraft:mul","argument1":S-1.0,"argument2":M},"argument2":{"type":"minecraft:max","argument1":F,"argument2":0.0}}}}
    if pre == "overworld":
        w("minecraft/worldgen/density_function/overworld/ridges_folded.json", folded)
    else:
        w(f"antcolonies/worldgen/density_function/{pre}/ridges_folded.json", folded)
        for part in ("factor", "offset", "jaggedness"):
            txt = z.read(f'data/minecraft/worldgen/density_function/{pre}/{part}.json').decode()
            n = txt.count('"minecraft:overworld/ridges_folded"')
            txt = txt.replace('"minecraft:overworld/ridges_folded"', '"antcolonies:overworld_large_biomes/ridges_folded"')
            w(f"minecraft/worldgen/density_function/{pre}/{part}.json", json.loads(txt))
            print(pre, part, n, "references moved")
print("A", A, "B", B)
