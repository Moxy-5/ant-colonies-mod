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
    w(f"minecraft/worldgen/density_function/overworld/caves/{part}.json",
      {"type":"minecraft:add","argument1":f"antcolonies:overworld/caves/raw_{part}",
       "argument2":{"type":"minecraft:mul","argument1":K,"argument2":"antcolonies:overworld/savanna_flatness"}})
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
