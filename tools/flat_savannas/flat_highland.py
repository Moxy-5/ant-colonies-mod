import json, os, sys
# python flat_highland.py <data folder>
# The highland (2026-12-18, docs/plans/highland.md, step 2): the land climbs toward the rocky steppes. The rule itself is
# Java's (worldgen/Highland, held to tools/drylands/highland/highland.js); these files say what it is worked out from:
#   highland_rise    how many blocks the land stands higher, by how much steppe lies round a spot
#   highland_up      the same where a river still runs: brought down to nothing over its valley, so no river is left dry on a
#                    hill, and in the sea (river_lift and shore are flat_offset.py's)
#   highland_ledged  0 to 1: how far the land stands in broken ledges (from 2 blocks up, whole at 6, in a savanna only)
#   highland_raise   what is added to the land's height (offset): the rise, half a ledge more to cut them from, a gentle roll
# flat_offset.py adds highland_raise, flat_caves.py cuts the ledges, flat_lumps.py smooths the land they are cut from.
root = sys.argv[1]
def w(path, obj):
    p = os.path.join(root, path); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', newline='\n') as f: json.dump({"type": "antcolonies:shared", "argument": obj}, f, indent=2); f.write('\n')
def noise(n):
    return {"type":"minecraft:shifted_noise","noise":n,"shift_x":"minecraft:shift_x","shift_y":0.0,"shift_z":"minecraft:shift_z","xz_scale":0.25,"y_scale":0.0}
def mul(a, b):
    return {"type":"minecraft:mul","argument1":a,"argument2":b}
def flat(f):
    return {"type":"minecraft:flat_cache","argument":f}
for pre, sfx in (("overworld", ""), ("overworld_large_biomes", "_large")):
    at, ns = f"antcolonies/worldgen/density_function/{pre}/", f"antcolonies:{pre}/"
    w(at + "highland_rise.json", {"type":"antcolonies:highland_rise","continentalness":f"minecraft:{pre}/continents",
        "humidity":noise("minecraft:vegetation"+sfx),"temperature":noise("minecraft:temperature"+sfx)})
    w(at + "highland_up.json", flat(mul(ns + "highland_rise", mul(ns + "river_lift", ns + "shore"))))
    w(at + "highland_ledged.json", flat(mul(ns + "savanna_flatness", {"type":"minecraft:spline","spline":{"coordinate":ns + "highland_up",
        "points":[{"location":2.0,"value":0.0,"derivative":0.0},{"location":6.0,"value":1.0,"derivative":0.0}]}})))
    w(at + "highland_raise.json", flat({"type":"antcolonies:highland_raise","up":ns + "highland_up","ledged":ns + "highland_ledged"}))
