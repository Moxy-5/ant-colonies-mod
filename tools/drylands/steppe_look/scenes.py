"""The artifact "The rocky steppe's own look" (2026-12-17, the user: "its own grass its rock like look to neons model viewers"):
one real spot of the user's world as it is today and as it would be, for tools/drylands/steppe_look/build.js.

    python tools/drylands/steppe_look/scenes.py <world folder> <assets folder> <out folder>

<assets folder>: Minecraft's own models taken out of its jar (assets/minecraft/models, blockstates, textures); the two new looks
(the pale turf, the wine-red grass) are painted into it beside them. Looks only: nothing here is in the game.
"""
import json
import math
import os
import pathlib
import random
import sys

world, assets, out = sys.argv[1], pathlib.Path(sys.argv[2]), pathlib.Path(sys.argv[3])
os.environ["BLOCK_SHOT_ASSETS"] = str(assets)
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[2]))
import land_shot as L  # noqa: E402
from PIL import Image  # noqa: E402

X0, Z0, X1, Z1 = 1200, -200, 1299, -101  # a hero kopje over the steppe's river, New World (32)
KOPJE, KOPJE_R = (1269, -151), 18
OURS = L.ROOT / "savanna/src/main/resources/assets/antcolonies/textures/block"


# ---------------------------------------------------------------- the noises
def hash2(x, z, salt):
    n = (x * 374761393 + z * 668265263 + salt * 1442695041) & 0xFFFFFFFF
    n = ((n ^ n >> 13) * 1274126177) & 0xFFFFFFFF
    return (n ^ n >> 16) / 4294967295


def noise(x, z, salt):
    i, j = math.floor(x), math.floor(z)
    f, g = x - i, z - j
    u, v = f * f * (3 - 2 * f), g * g * (3 - 2 * g)
    a, b, c, d = hash2(i, j, salt), hash2(i + 1, j, salt), hash2(i, j + 1, salt), hash2(i + 1, j + 1, salt)
    return (a + (b - a) * u) * (1 - v) + (c + (d - c) * u) * v


def fbm(x, z, salt):
    return noise(x, z, salt) * .6 + noise(x * 2.1, z * 2.1, salt + 1) * .4


# ---------------------------------------------------------------- the two new looks, painted
def paint():
    tex, models = assets / "antcolonies/textures/block", assets / "antcolonies/models/block"
    tex.mkdir(parents=True, exist_ok=True)
    models.mkdir(parents=True, exist_ok=True)
    for side in ("top", "side"):  # the gold turf's own weave in a pale silver straw
        im = Image.open(OURS / ("straw_turf_%s.png" % side)).convert("RGBA")
        px = im.load()
        for y in range(im.height):
            for x in range(im.width):
                r, g, b, a = px[x, y]
                if r - b > 70 or side == "top":  # (the straw, not the soil under it)
                    t = (r * .5 + g * .5 - 161) * .9
                    px[x, y] = tuple(max(0, min(255, round(c + t))) for c in (196, 186, 152)) + (a,)
                else:  # (its soil the steppe's own gravelly tan, so no dark lines run along the slopes)
                    t = (r + g + b) / 3 - 80
                    px[x, y] = tuple(max(0, min(255, round(c + t * .8))) for c in (158, 133, 100)) + (a,)
        im.save(tex / ("steppe_turf_%s.png" % side))
    turf = json.loads((L.ROOT / "savanna/src/main/resources/assets/antcolonies/models/block/straw_turf.json").read_text())
    (models / "steppe_turf.json").write_text(json.dumps(turf).replace("straw_turf", "steppe_turf"))
    for n in range(4):  # red oat grass: the plains' own blades, gold at the foot and wine red above, each blade its own red
        im = Image.open(OURS / ("dry_grass_dry%s.png" % ("_%d" % n if n else ""))).convert("RGBA")
        px = im.load()
        for x in range(16):
            for y in range(16):
                r, g, b, a = px[x, y]
                if a:
                    t, tone = (15 - y) / 15, ((r + g + b) / 3 - 125) * .46 + (hash2(x, n, 3) - .5) * 26
                    mix = min(1, max(0, (t - .08) / .42))
                    tip = (160, 84, 64) if t > .72 and hash2(x, y, n) > .62 else (112, 42, 48)
                    px[x, y] = tuple(max(0, min(255, round(p + (q - p) * mix + tone))) for p, q in zip((178, 138, 78), tip)) + (a,)
        im.save(tex / ("wine_grass_%d.png" % n))
        (models / ("wine_grass_%d.json" % n)).write_text(json.dumps({"parent": "antcolonies:block/silver_bushman_grass_star", "textures": {"cross": "antcolonies:block/wine_grass_%d" % n}}))


# ---------------------------------------------------------------- the land
def ground(s):
    return s["Name"] == "antcolonies:rock_pool" or L.full(s) and not any(w in s["Name"] for w in ("log", "wood", "guard", "gong", "rock_art", "salt", "bush", "raisin"))


def new_look(land):
    """The same land as the steppe would be: no walls of soil or banded ledges, shelves a block at a time, its own turf and grass."""
    cols = [(x, z) for x in range(X0, X1 + 1) for z in range(Z0, Z1 + 1)]
    was, wet = {}, set()
    low, high = min(y for _, y, _ in land), max(y for _, y, _ in land)
    for x, z in cols:
        tree = False
        for y in range(high, low - 1, -1):
            s = land.get((x, y, z))
            if s and s["Name"] == "minecraft:water" and (x, z) not in was:
                wet.add((x, z))
            if s and ground(s) and not any(k in s["Name"] for k in ("_limb", "leaves")):
                was[x, z] = y
                break
    rock = {(x, z) for x, z in cols if math.hypot(x - KOPJE[0], z - KOPJE[1]) < KOPJE_R}
    soils = ("straw_turf", "steppe_grit", "pebble_grit", "bedrock_pavement", "ochre_earth", "minecraft:dirt")
    rock -= {c for c in rock if (far := math.hypot(c[0] - KOPJE[0], c[1] - KOPJE[1])) > 15 or far > 11 and land[c[0], was[c], c[1]]["Name"].endswith(soils)}
    stream = {(x, z) for x, z in cols if (x, z) in wet or land[x, was[x, z], z]["Name"] in ("antcolonies:wet_granite", "antcolonies:steppe_riverbed")}
    h = {c: (max(was[c], 0) + .999 if c not in stream else was[c] + (1.0 if c in wet else 0)) for c in cols}
    for c in stream:
        h[c] = max((y for y in range(high, low, -1) if land.get((c[0], y, c[1]), {"Name": ""})["Name"] == "minecraft:water"), default=was[c]) + .5
    # never a wall: worked inward from every side, as water wears land down. Steep and gentle by turns, so the steps run
    # into one another and no ring of them shows; the land's own roll in between
    soft = {}
    for x, z in cols:
        if (x, z) not in stream and (x, z) not in rock:
            near = [h[x + a, z + b] for a in range(-3, 4) for b in range(-3, 4) if (x + a, z + b) in h and (x + a, z + b) not in stream and (x + a, z + b) not in rock]
            soft[x, z] = sum(near) / len(near) + (fbm(x * .06, z * .06, 37) - .5) * 3 + (noise(x * .12, z * .12, 47) - .5) * 2.4 + (noise(x * .33, z * .33, 39) - .5) * 1
    h.update(soft)
    lumps = {c: 2.6 * max(0, noise(c[0] * .17, c[1] * .17, 43) - .52) / .48 + 1.5 * max(0, noise(c[0] * .4, c[1] * .4, 45) - .6) / .4 for c in soft}
    for _ in range(3):
        for way in (1, -1):
            for x, z in cols[::way]:
                if (x, z) in stream or (x, z) in rock:
                    continue
                k = .24 + .62 * max(0, min(1, (noise(x * .085, z * .085, 31) - .22) / .5))
                for a, b, f in ((way, 0, 1), (0, way, 1), (-way, 0, 1), (0, -way, 1), (way, way, 1.41), (-way, way, 1.41), (way, -way, 1.41), (-way, -way, 1.41)):
                    v = h.get((x + a, z + b))
                    if v is not None and (x + a, z + b) not in rock:
                        h[x, z] = min(h[x, z], v + k * f)
    foot = [(c, was[c]) for c in rock if any((c[0] + a, c[1] + b) not in rock for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) and land[c[0], was[c], c[1]]["Name"].endswith(soils)]
    for c in cols:
        if c not in stream and c not in rock and math.hypot(c[0] - KOPJE[0], c[1] - KOPJE[1]) < KOPJE_R + 9:
            h[c] = max(h[c], max(y + .5 - .75 * math.hypot(c[0] - f[0], c[1] - f[1]) for f, y in foot) if foot else 0)
    for c in soft:  # rock bulging out of the slope, most where it is steepest
        fall = h[c] - min(h.get((c[0] + a, c[1] + b), h[c]) for a, b in ((5, 0), (-5, 0), (0, 5), (0, -5)))
        h[c] += (lumps[c] + (noise(c[0] * .2, c[1] * .2, 61) - .5) * 7 + (noise(c[0] * .45, c[1] * .45, 63) - .5) * 2.5) * max(0, min(1, (fall - 1) / 2))
    now = {c: was[c] if c in stream or c in rock else math.floor(h[c]) for c in cols}
    # whole rocks standing out of the ground, as the granite does where the soil has washed off it: a step or two high
    knobs = {}
    for n in range(60):
        a, b = X0 + 4 + int(hash2(n, 1, 71) * 92), Z0 + 4 + int(hash2(n, 2, 71) * 92)
        if (a, b) in soft and all(math.hypot(a - c, b - d) > 10 for c, d in knobs) and math.hypot(a - KOPJE[0], b - KOPJE[1]) > KOPJE_R + 6 and all((a + i, b + k) in soft for i in (-4, 0, 4) for k in (-4, 0, 4)):
            knobs[a, b] = (2 + 2.2 * hash2(n, 3, 71), 1.5 + 1.8 * hash2(n, 4, 71), 1.2 + 1.6 * hash2(n, 5, 71), hash2(n, 6, 71) * 3.1)
    more = True
    while more:  # a block at a time, wherever one walks
        more = False
        for x, z in cols:
            if (x, z) in soft:
                most = min(now[x + a, z + b] + 1 if (x + a, z + b) in soft else 999 for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                if now[x, z] > most:
                    now[x, z], more = most, True
    for c in soft:  # no pits a block wide
        near = [now[c[0] + a, c[1] + b] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (c[0] + a, c[1] + b) in now]
        if sum(v > now[c] for v in near) > 2:
            now[c] += 1
    boulder = set()
    for (a, b), (wide, deep, tall, turn) in knobs.items():
        for x, z in soft:
            u, v = (x - a) * math.cos(turn) + (z - b) * math.sin(turn), (z - b) * math.cos(turn) - (x - a) * math.sin(turn)
            d = (u / wide) ** 2 + (v / deep) ** 2 + (hash2(x, z, 73) - .5) * .35
            if d < 1:
                now[x, z] = max(now[x, z], math.floor(now[a, b] + tall * (1 - d * .6)))
                boulder.add((x, z))
    new, gone = {}, ("dry_grass", "tall_dry_grass", "savanna_cobbles", "silver_bushman_grass", "glow_lichen")
    # trees whole, each let down with the ground under its foot
    wood = {p for p, s in land.items() if any(k in s["Name"] for k in ("_limb", "_leaves", "_wood", "_log")) and "fallen" not in s["Name"]}
    drop, trees, loose = {}, [], []
    while wood:
        todo, tree = [wood.pop()], []
        while todo:
            p = todo.pop()
            tree.append(p)
            for a in (-1, 0, 1):
                for b in (-1, 0, 1):
                    for c in (-1, 0, 1):
                        q = (p[0] + a, p[1] + b, p[2] + c)
                        if q in wood:
                            wood.remove(q)
                            todo.append(q)
        foot = min(tree, key=lambda p: p[1])
        d = min((was[p[0], p[2]] - now[p[0], p[2]] for p in tree if p[1] <= foot[1] + 1), default=0)
        (trees if foot[1] <= was[foot[0], foot[2]] + 2 else loose).append((foot, d, tree))
    for foot, d, tree in trees + loose:  # (a tuft of leaves on its own goes with the tree nearest to it)
        if (foot, d, tree) in loose and trees:
            d = min(trees, key=lambda t: min(sum((a - b) ** 2 for a, b in zip(foot, p)) for p in t[2]))[1]
        for p in tree:
            drop[p] = d
    masks, dead = dict(L.CUBES), set(L.DEAD)
    for p in drop:  # (a limb's old place must not go on drawing it)
        L.CUBES.pop(p, None)
        L.DEAD.discard(p)
    for p, s in land.items():
        x, y, z = p
        if p in drop:
            q = (x, y - drop[p], z)
            new[q] = s
            if p in masks:
                L.CUBES[q] = masks[p]
            if p in dead:
                L.DEAD.add(q)
        elif y <= min(now[x, z], was[x, z]) or (x, z) in rock and y <= high:
            if not ((x, z) in rock and any(g in s["Name"] for g in gone)):
                new.setdefault(p, s)
        elif y > was[x, z] and not any(g in s["Name"] for g in gone) and "granite_lichen" not in s["Name"] and (x, z) not in boulder:
            new.setdefault((x, y - was[x, z] + now[x, z], z), s)
    def top(x, z):
        return now.get((x, z), now.get((min(max(x, X0), X1), min(max(z, Z0), Z1))))
    turf = grit = stone = silver = red = 0
    for x, z in cols:
        if (x, z) in stream:
            continue
        y = now[x, z]
        name = land[x, was[x, z], z]["Name"]
        if (x, z) in boulder:
            for down in range(0, 6):
                new[x, y - down, z] = {"Name": "minecraft:tuff" if noise(x * .3, y * .5 + z * .3, 351) < .3 else "minecraft:andesite"}
            stone += 1
            if hash2(x, z, 13) < .09:
                new[x, y + 1, z] = {"Name": "antcolonies:silver_bushman_grass", "Properties": {"form": "short"}}
            continue
        if name == "antcolonies:rock_pool" and all(top(x + a, z + b) >= y for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            new[x, y, z] = land[x, was[x, z], z]
            continue
        if (x, z) in rock:
            if name in ("antcolonies:straw_turf", "antcolonies:ochre_earth"):
                new[x, y, z] = {"Name": "antcolonies:steppe_turf"}
                here = "turf"
            else:
                continue
        else:
            edge = max(y - top(x + a, z + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            lie = fbm(x * .075, z * .075, 301)
            slope = max(abs(y - top(x + a, z + b)) for a, b in ((4, 0), (-4, 0), (0, 4), (0, -4)))
            lie -= .075 * max(0, min(3, slope) - 1)
            shelf = edge > 0 and noise(x * .16, z * .16, 317) > .62
            here = "stone" if shelf or lie < .385 else "grit" if lie < .455 or hash2(x, z, 9) < .03 else "turf"
            for down in range(0, 7):
                q = (x, y - down, z)
                if here == "stone":
                    k = noise(x * .14 + y * .5, z * .14, 331)
                    body = "minecraft:tuff" if k < .30 else "minecraft:andesite"
                    new[q] = {"Name": "antcolonies:bedrock_pavement", "Properties": {"lichen": "false"}} if down == 0 and noise(x * .2, z * .2, 333) > .38 else {"Name": body}
                elif down == 0:
                    new[q] = {"Name": "antcolonies:steppe_grit" if here == "grit" else "antcolonies:steppe_turf"}
                else:
                    new[q] = {"Name": "minecraft:andesite" if noise(x * .14, z * .14, 341) > .42 else "antcolonies:steppe_grit"}
        turf, grit, stone = turf + (here == "turf"), grit + (here == "grit"), stone + (here == "stone")
        over = (x, y + 1, z)
        if over in new:
            continue
        dice, patch = hash2(x, z, 401), fbm(x * .11, z * .11, 411)
        thick = .30 + .5 * noise(x * .07, z * .07, 421)
        if here == "turf" and patch > .66 and dice < .62:
            new[over] = {"Name": "antcolonies:wine_grass", "pick": int(hash2(x, z, 5) * 4) if patch > .7 else 2 + int(hash2(x, z, 5) * 2)}
            red += 1
        elif here == "turf" and dice < thick or here == "grit" and dice < .16:
            new[over] = {"Name": "antcolonies:silver_bushman_grass", "Properties": {"form": "tall" if hash2(x, z, 6) < .62 else "short"}}
            silver += 1
        elif here == "stone" and dice < .05:
            new[over] = {"Name": "antcolonies:silver_bushman_grass", "Properties": {"form": "short"}}
            silver += 1
        elif here != "turf" and dice > .985:
            new[over] = {"Name": "antcolonies:savanna_cobbles"}
    print("new: turf %d grit %d stone %d; silver %d red %d" % (turf, grit, stone, silver, red))
    worst = max(abs(now[x, z] - now[x + a, z + b]) for x, z in cols for a, b in ((1, 0), (0, 1)) if not {(x, z), (x + a, z + b)} & (rock | stream | boulder) and (x + a, z + b) in now)
    spots = [(sum(1 for q, s in new.items() if s["Name"].endswith("wine_grass") and abs(q[0] - x) < 6 and abs(q[2] - z) < 6), x - X0, now[x, z], z - Z0) for x in range(X0 + 8, X1 - 8, 4) for z in range(Z0 + 8, Z1 - 8, 4)]
    print("most red grass:", sorted(spots)[-4:])
    walls = [(now[x, z] - now[x + a, z + b], x - X0, z - Z0) for x, z in rock for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)) if (x + a, z + b) in soft and land[x, was[x, z], z]["Name"].endswith(soils) and now[x, z] - now[x + a, z + b] > 1]
    print("soil walls left at the kopje's foot:", len(walls), sorted(walls)[-5:])
    print("rocks standing out:", len(knobs))
    print("the highest step between two columns of open ground:", worst)
    return new


def variant(at, state):
    """The model and turn the game would roll for a block that has several."""
    name, props = state["Name"], state.get("Properties", {})
    if "pick" in state:
        return "antcolonies:block/wine_grass_%d" % state["pick"], 90 * int(hash2(at[0], at[2], 7) * 4)
    space, path = name.split(":")
    for a in L.ASSETS:
        f = a / space / "blockstates" / (path + ".json")
        if f.exists():
            for want, m in json.loads(f.read_text(encoding="utf-8")).get("variants", {}).items():
                if all(props.get(p.split("=")[0]) == p.split("=")[1] for p in want.split(",") if p):
                    m = m[int(hash2(at[0] * 3 + at[1], at[2], 8) * len(m))] if isinstance(m, list) else m
                    return m["model"], m.get("y", 0)
            break
    return None


def save(name, land):
    scene = L.scene_of(land, X0, Z0, X1, Z1)
    for b in scene["blocks"]:
        s = land.get(tuple(b[:3]))
        if s and not b[3].endswith(("_leaves", "_shade", "_flush", "_scorched")) and (v := variant(b, s)):
            b[3], b[4] = v
    scene["water"] = [[x, y, z] for (x, y, z), s in land.items() if s["Name"] == "minecraft:water" and land.get((x, y + 1, z), {"Name": ""})["Name"] != "minecraft:water"]
    scene["blocks"] = [b for b in scene["blocks"] if "water" not in b[3] and "guard" not in b[3]]
    shown = {tuple(b[:3]) for b in scene["blocks"]}
    for (x, y, z), s in land.items():  # the cut sides of the piece, so it stands as a block of land
        if (x in (X0, X1) or z in (Z0, Z1)) and (x, y, z) not in shown and L.full(s) and "water" not in s["Name"]:
            m, turn = variant((x, y, z), s) or L.look(s)
            scene["blocks"].append([x, y, z, m, turn])
            shown.add((x, y, z))
    scene["water"] += [p for p, s in land.items() if s["Name"] == "antcolonies:rock_pool"]
    scene["buried"] = [p for p, s in land.items() if p not in shown and L.full(s) and any((p[0] + a, p[1] + b, p[2] + c) in shown for a, b, c in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))]
    scene["origin"] = [X0, Z0]
    (out / (name + ".json")).write_text(json.dumps(scene))
    print(name, len(scene["blocks"]), "blocks", len(scene["boxes"]), "boxes", len(scene["water"]), "water")


paint()
land = {p: s for p, s in L.blocks(world, X0, Z0, X1, Z1).items() if p[1] > 63}
save("today", land)
save("new", new_look(land))
