import json, os, sys, zipfile
root, jar, K = sys.argv[1], sys.argv[2], float(sys.argv[3])
z = zipfile.ZipFile(jar)
def w(path, obj):
    # every land part wrapped in antcolonies:shared (savanna loading round 2): the same part, wired once per wiring
    if '/density_function/' in path and obj.get("type") != "antcolonies:shared":
        obj = {"type": "antcolonies:shared", "argument": obj}
    p = os.path.join(root, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', newline='\n') as f: json.dump(obj, f, indent=2); f.write('\n')
# the cave entrances (sinkholes, pits, cave mouths) and the noodle caves (thin tunnels poking through the ground) are
# Minecraft's only noise caves that reach the surface; in the savanna's climate they are pushed solid (+K)
for part in ("entrances", "noodle"):
    v = json.loads(z.read(f'data/minecraft/worldgen/density_function/overworld/caves/{part}.json').decode())
    w(f"antcolonies/worldgen/density_function/overworld/caves/raw_{part}.json", v)
    closed = {"type":"minecraft:add","argument1":f"antcolonies:overworld/caves/raw_{part}",
       "argument2":{"type":"minecraft:mul","argument1":K,"argument2":"antcolonies:overworld/savanna_flatness"}}
    if part == "noodle":
        # HIGHLAND (2026-12-18, docs/plans/highland.md, step 2): the noodle caves are the one part of the land's shape
        # Minecraft works out for every single block (the rest is blurred between points 4 apart) and joins by "whichever
        # is less", so here the highland's ledges are cut into the raised land, a block at a time (worldgen/Highland.Cut).
        # Normal and Large Biomes worlds share this file, so it holds both sizes' parts; the running world picks.
        closed = {"type":"minecraft:min","argument1":closed,"argument2":{"type":"antcolonies:highland_cut",
            "offset":"minecraft:overworld/offset","up":"antcolonies:overworld/highland_up","ledged":"antcolonies:overworld/highland_ledged",
            "steppes":"antcolonies:overworld/steppes",
            "offset_large":"minecraft:overworld_large_biomes/offset","up_large":"antcolonies:overworld_large_biomes/highland_up",
            "ledged_large":"antcolonies:overworld_large_biomes/highland_ledged","steppes_large":"antcolonies:overworld_large_biomes/steppes"}}
    w(f"minecraft/worldgen/density_function/overworld/caves/{part}.json", closed)
    print(part, "vanilla top:", v["type"])
w("antcolonies/neoforge/biome_modifier/no_savanna_ravines_or_caves.json",
  {"type":"neoforge:remove_carvers","biomes":"#antcolonies:savanna_waters",
   "carvers":["minecraft:canyon","minecraft:cave","minecraft:cave_extra_underground"],"steps":"air"})
# BUGS 660 (2026-12-15): Minecraft's own three cave files, dug by our two diggers that keep a roof over them under a savanna
# (worldgen/CaveRoof); every number is Minecraft's
for part in ("cave", "cave_extra_underground", "canyon"):
    v = json.loads(z.read(f'data/minecraft/worldgen/configured_carver/{part}.json').decode())
    v["type"] = "antcolonies:roofed_" + ("canyon" if part == "canyon" else "cave")
    w(f"minecraft/worldgen/configured_carver/{part}.json", v)
