"""The drylands' look, part 4: the scenes (looks only, nothing in the game yet).

Four pieces of dry savanna as a player would walk into them, laid by hand from Astra's brief
(docs/projects/termites-2/Drylands.md on codex/astra-colonies: the gold plain, red thorn country, a rock foot, the
last shade at the woodland's edge), and a small pad for each new block and plant on its own.

A scene is a grid of ground kinds and heights and a list of things standing on it. Positions are in blocks; a
thing's y is the top of the ground under it.
"""
import math

from . import look_paint as P
from .look_trees import h3

KINDS = ["turf", "straw", "grass", "ochre", "red", "redearth", "damp", "stony", "rock", "gravel", "coarse_dirt",
         "red_sand", "dirt", "gold", "wood"]


def vn(x, z, scale, seed):
    """Smooth noise, 0 to 1."""
    fx, fz = x / scale, z / scale
    x0, z0 = math.floor(fx), math.floor(fz)
    tx, tz = fx - x0, fz - z0
    tx, tz = tx * tx * (3 - 2 * tx), tz * tz * (3 - 2 * tz)
    a = h3(x0, 0, z0, seed) * (1 - tx) + h3(x0 + 1, 0, z0, seed) * tx
    b = h3(x0, 0, z0 + 1, seed) * (1 - tx) + h3(x0 + 1, 0, z0 + 1, seed) * tx
    return a * (1 - tz) + b * tz


class Scene:
    def __init__(self, key, label, group, w, d, seed, base="turf", far=True, soft=True):
        self.key, self.label, self.group, self.w, self.d, self.seed = key, label, group, w, d, seed
        self.far, self.soft = far, soft
        self.kind = [[base] * d for _ in range(w)]
        self.h = [[0] * d for _ in range(w)]
        self.things, self.used, self.cams, self.notes = [], set(), [], []
        self.r = P.rng(seed)

    def cells(self):
        return ((x, z) for x in range(self.w) for z in range(self.d))

    def patch(self, cx, cz, rx, rz, kind, rim=None, rim_w=1.5, ragged=0.5, only=None):
        """A ragged patch of one ground, with a broken rim of another where it meets the turf."""
        for x, z in self.cells():
            d = math.hypot((x + 0.5 - cx) / rx, (z + 0.5 - cz) / rz) + ragged * (vn(x, z, 3.0, self.seed) - 0.5)
            if d < 1:
                if only is None or self.kind[x][z] in only:
                    self.kind[x][z] = kind
            elif rim and d < 1 + rim_w / min(rx, rz) and self.kind[x][z] == "turf" and h3(x, 1, z, self.seed) > 0.22:
                self.kind[x][z] = rim

    def fill(self, x0, z0, x1, z1, kind):
        for x in range(x0, x1 + 1):
            for z in range(z0, z1 + 1):
                self.kind[x][z] = kind

    def lift(self, cx, cz, rx, rz, by=1, kind=None, ragged=0.3):
        for x, z in self.cells():
            d = math.hypot((x + 0.5 - cx) / rx, (z + 0.5 - cz) / rz) + ragged * (vn(x, z, 2.5, self.seed + 4) - 0.5)
            if d < 1:
                self.h[x][z] += by
                if kind:
                    self.kind[x][z] = kind

    def put(self, name, form, x, z, look="", rot=None, tag=None, **more):
        """A plant on the block (x, z); x and z may carry a fraction to shift it off the block's middle."""
        cx, cz = int(math.floor(x)), int(math.floor(z))
        if rot is None:
            rot = self.r.choice((0, 90, 180, 270)) + self.r.uniform(-20, 20)
        t = {"k": "p", "n": name, "f": form, "l": look, "x": round(x + (0.5 if x == cx else 0), 3),
             "y": self.h[cx][cz], "z": round(z + (0.5 if z == cz else 0), 3), "r": round(rot, 1)}
        if tag:
            t["tag"] = tag
        t.update(more)
        self.things.append(t)
        self.used.add((cx, cz))
        return t

    def tree(self, name, x, z, rot=0, tag=None, th=8):
        t = {"k": "t", "n": name, "x": x, "y": self.h[min(self.w - 1, x)][min(self.d - 1, z)], "z": z, "r": rot}
        if tag:
            t["tag"], t["th"] = tag, th
        self.things.append(t)
        for dx in range(-2, 2):
            for dz in range(-2, 2):
                self.used.add((x + dx, z + dz))

    def player(self, x, z):
        self.things.append({"k": "player", "x": x + 0.5, "y": self.h[x][z], "z": z + 0.5})
        self.used.add((x, z))

    def grass(self, look="dry", dense=0.55, tall=0.22, where=("turf",), field=None):
        """The gold grass in loose islands on the turf (the page's Grass switch shows today's dry grass in its place)."""
        for x, z in self.cells():
            if self.kind[x][z] not in where or (x, z) in self.used:
                continue
            isle = vn(x, z, 8.0, self.seed + 11)
            if field and not field(x, z):
                continue
            if h3(x, 2, z, self.seed) < dense * max(0.0, min(1.0, (isle - 0.38) * 3.5)):
                lk = look(x, z) if callable(look) else look
                if h3(x, 3, z, self.seed) < tall:
                    form = ("tall_a", "tall_b", "tall_c")[int(h3(x, 4, z, self.seed) * 3)]
                else:
                    form = ("low_a", "low_b", "low_c", "low_d", "short_a", "short_b", "short_c", "short_d", "short_e",
                            "short_a", "mid_a", "mid_b", "mid_c", "mid_d", "mid_e", "mid_a")[int(h3(x, 7, z, self.seed) * 16)]
                # the light is painted on the blades, so a tuft is never turned; it stands a little off its block's
                # middle, as Minecraft's own grass does
                self.put("gold_grass", form, x + 0.5 + 0.4 * (h3(x, 8, z, self.seed) - 0.5),
                         z + 0.5 + 0.4 * (h3(x, 9, z, self.seed) - 0.5), lk, rot=0)

    def scatter(self, name, forms, n, where, look="", **more):
        tries = 0
        while n > 0 and tries < 4000:
            tries += 1
            x, z = self.r.randrange(self.w), self.r.randrange(self.d)
            if self.kind[x][z] in where and (x, z) not in self.used:
                self.put(name, self.r.choice(forms), x, z, look, **more)
                n -= 1

    def cam(self, key, label, pos, target, fov=55):
        self.cams.append({"key": key, "label": label, "pos": pos, "target": target, "fov": fov})

    def note(self, title, text):
        self.notes.append([title, text])

    def data(self):
        return {"key": self.key, "label": self.label, "group": self.group, "w": self.w, "d": self.d,
                "far": self.far, "soft": self.soft,
                "kind": [KINDS.index(self.kind[x][z]) for x in range(self.w) for z in range(self.d)],
                "h": [self.h[x][z] for x in range(self.w) for z in range(self.d)],
                "things": self.things, "cams": self.cams, "notes": self.notes}


def shoots(s, n=40):
    """The first green shoots after rain: small tufts of the grass in its green look."""
    s.scatter("gold_grass", ["low_a", "low_b", "low_c", "short_b"], n, ("turf", "ochre", "red"), "green", on="rain", rot=0)


def gold_plain():
    s = Scene("gold_plain", "The gold plain", "scene", 64, 64, 101)
    for cx, cz, rx, rz in ((18, 40, 3.2, 2.2), (30, 30, 2.0, 2.6), (41, 47, 2.6, 1.8), (51, 27, 3.4, 2.4),
                           (12, 20, 2.2, 2.0), (36, 14, 1.8, 2.4)):
        s.patch(cx, cz, rx, rz, "red", "ochre", 1.3)
    s.tree("camel_thorn", 15, 30)
    s.tree("shepherd_fork", 44, 37)
    s.tree("baobab", 30, 3)
    s.put("black_thorn", "fan", 49, 29, "leafy", rl="flower")
    s.put("black_thorn", "dead", 53, 25, "leafy", rl="flower")
    s.put("twigs", "grey", 52, 27)
    s.put("stones", "a", 30, 31)
    s.put("stones", "c", 18, 41)
    s.put("stones", "b", 41, 47)
    for x, z in s.cells():                                 # a drift of silver grass across the front
        d = math.hypot((x - 29) / 10.0, (z - 49) / 4.0)
        if s.kind[x][z] == "turf" and d < 1 and h3(x, 5, z, 7) < 0.6 * (1.1 - d):
            s.put("silver_grass", "tall" if h3(x, 6, z, 7) < 0.7 else "short", x, z, "dry", rot=0)
    s.player(41, 51)
    s.grass(dense=0.85)
    shoots(s, 60)
    s.cam("walk", "Walking in", [36, 1.75, 62], [34, 3.0, 30], 52)
    s.cam("rise", "From a rise", [30, 9, 66], [34, 1.5, 34], 50)
    s.cam("shade", "Under the shepherd's tree", [52.5, 1.7, 44.5], [43, 3.6, 36], 62)
    s.cam("above", "From above", [32, 46, 78], [32, 0, 30], 40)
    s.note("What you are looking at", "Open dry savanna far from water: gold turf to the horizon, the grass the same gold in loose islands with bare turf between, about as thick as the game places dry grass today. The Grass and Turf switches put today's dry grass and my first pale turf back, to compare.")
    s.note("Small bare openings", "Now and then the turf opens on a patch of red earth 3 to 7 blocks across, with a worn ochre rim. These are small on the gold plain; the big ones are in thorn country.")
    s.note("The silver drift", "A drift of silver Bushman grass crosses the front: cream plumes all leaning one way over a tawny base. It only looks different; as food it is the same dry grass.")
    s.note("The reward", "The plain's landmarks are a lone camel thorn, the shepherd's tree with its pale trunk and dark shade, and a baobab far off. The camel thorn and baobab are the game's own trees, as they are today.")
    return s


def red_thorn():
    s = Scene("red_thorn", "Red thorn country", "scene", 64, 64, 202)
    for cx, cz, rx, rz in ((20, 36, 8, 6), (30, 30, 7, 5), (38, 38, 6, 7), (45, 28, 7, 5), (24, 23, 5, 4),
                           (51, 48, 5, 4), (12, 51, 4, 3), (13, 18, 7, 6)):
        s.patch(cx, cz, rx, rz, "red", "ochre", 1.9)
    s.lift(46, 19, 6, 4, 1)
    for x, z in ((43, 18), (48, 21), (45, 16)):
        s.kind[x][z] = "stony"
    for name, x, z in (("mopane_copper", 10, 17), ("mopane_b_turning", 15, 20), ("mopane_c_copper", 13, 13),
                       ("mopane_coppice_copper", 7, 21), ("mopane_b_copper", 18, 16), ("mopane_coppice_turning", 11, 24)):
        s.tree(name, x, z, s.r.randrange(4))
    s.tree("corkwood", 55, 21)
    groups = (((14, 30, "fan"), (18, 34, "fork"), (13, 36, "dead"), (19, 28, "fan")),
              ((32, 23, "fork"), (36, 26, "fan"), (35, 19, "fan")),
              ((43, 42, "dead"), (47, 38, "fork"), (45, 46, "fan"), (50, 43, "fan"), (41, 36, "fork")))
    for g in groups:
        for x, z, form in g:
            s.put("black_thorn", form, x, z, "leafy", rl="flower")
            if h3(x, 9, z, 3) < 0.7:
                s.put("twigs", "grey" if form == "dead" else "brown", x + s.r.choice((-2, 2)), z + s.r.choice((-1, 1)))
    s.put("sickle_bush", "vase", 39, 31, "flower")
    s.put("sickle_bush", "vase", 53, 35, "pods", rl="flower")
    s.put("aloe", "two_torches", 45, 19, "torch")
    s.put("aloe", "big", 47.2, 20.3, "plain")
    s.put("aloe", "small", 46.4, 21.7, "plain")
    s.put("stones", "a", 44, 20)
    s.put("stones", "b", 48, 19)
    s.put("sansevieria", "two_fans", 33, 22)
    s.put("sansevieria", "one_fan", 15, 31)
    s.put("sansevieria", "three_fans", 42, 43)
    s.put("devils_claw", "mat", 24, 34, "bloom")
    s.put("devils_claw", "mat", 28, 33, "leaves", rl="bloom")
    s.put("devils_claw", "mat", 37, 35, "pod")
    s.scatter("stones", ["a", "b", "c"], 9, ("red", "ochre"))
    s.scatter("silver_grass", ["tall", "short"], 14, ("ochre",), "dry", rot=0)
    s.player(30, 36)
    s.grass(dense=0.6)
    shoots(s, 50)
    s.cam("walk", "Walking in", [30, 2.0, 51], [33, 1.6, 30], 55)
    s.cam("rise", "From a rise", [30, 9, 62], [32, 0.5, 32], 50)
    s.cam("thorns", "Among the thorns", [22, 1.7, 39], [14, 1.2, 31], 62)
    s.cam("aloes", "The aloes on the rise", [50.5, 2.6, 25], [45.5, 1.6, 19.5], 50)
    s.cam("above", "From above", [32, 46, 78], [32, 0, 32], 40)
    s.note("What you are looking at", "The driest country: big joined patches of red earth, 8 to 18 blocks across, each with a broken ochre rim and fingers of turf reaching in.")
    s.note("Black thorn", "Dark hooked bushes in groups of two to five with walking room between them, dead twigs dropped round them. Each group has a low fan, a taller crooked fork and often one that is half dead and open on one side.")
    s.note("The rewards", "A stand of mopane turning copper on the red earth, and one sickle bush in flower with its pink-over-yellow lanterns.")
    s.note("On the rise", "A clump of aloes on a one-block rise with stones: one carries orange-red torches, the others none (in a clump usually one flowers).")
    s.note("The small things", "Sansevieria tucked on a bush's side, devil's claw mats on the open red earth (one in bloom, one with its hooked pod), a corkwood at the back.")
    return s


def rock_foot():
    s = Scene("rock_foot", "A rock foot", "scene", 48, 48, 303)
    s.patch(24, 21, 14, 11, "stony", "ochre", 2.4)
    for cx, cz, rx, rz in ((21, 18, 4, 3), (29, 22, 3, 2.4), (17, 26, 2.5, 2)):
        s.patch(cx, cz, rx, rz, "gravel", only=("stony",))
    s.patch(36, 32, 4.5, 2.6, "red", "ochre", 1.4)
    for x, z in s.cells():                                 # the outcrop: an uneven hump of rock, highest off-centre
        d = math.hypot((x + 0.5 - 24) / 7.0, (z + 0.5 - 13.5) / 4.6)
        top = 3.9 * (1 - d) + 2.2 * (vn(x, z, 2.2, 77) - 0.5) + (0.8 if x > 24 else 0)
        if d < 1 and top > 0.35:
            s.h[x][z] = max(1, min(4, round(top)))
            s.kind[x][z] = "rock"
    for x, z, by in ((14, 22, 1), (15, 22, 1), (14, 23, 1), (33, 19, 1), (34, 20, 1), (34, 19, 2), (20, 27, 1)):
        s.h[x][z] += by
        s.kind[x][z] = "rock"
    s.tree("corkwood", 17, 17, 1)
    s.tree("corkwood_bare", 31, 26, 2)
    s.tree("corkwood_b", 37, 14, 0)
    lip = [(x, z) for x, z in s.cells() if s.kind[x][z] == "rock" and s.h[x][z] == 1 and z >= 15 and 19 <= x <= 29]
    lip.sort(key=lambda c: (-c[1], c[0]))
    for (x, z), (form, look) in zip(lip[::3], (("one_torch", "torch"), ("big", "plain"), ("two_torches", "torch"), ("small", "plain"), ("spent", "spent"))):
        s.put("aloe", form, x, z, look)
    s.put("aloe", "one_torch", 14, 23, "torch")
    s.put("aloe", "small", 15.3, 24.2, "plain")
    for x, z, form in ((20, 10, "two_fans"), (27, 9, "three_fans"), (23, 9, "one_fan"), (33, 18, "two_fans"), (13, 21, "one_fan")):
        s.put("sansevieria", form, x, z)
    for x, form, rot in ((34, "end", 180), (35, "run", 0), (36, "run_fruit", 0), (37, "end_fruit", 0)):
        s.put("tsamma", form, x, 32, "plain", rot=rot)
    s.put("tsamma", "end_fruit", 38, 30, "plain", rot=250)
    s.put("devils_claw", "mat", 30, 34, "bloom")
    s.scatter("stones", ["a", "b", "c"], 30, ("stony", "gravel"))
    s.scatter("stones", ["a", "c"], 6, ("ochre",))
    s.scatter("silver_grass", ["tall", "short"], 16, ("ochre",), "dry", rot=0)
    s.player(30, 28)
    s.grass(dense=0.6)
    shoots(s, 30)
    s.cam("walk", "Walking in", [26, 2.0, 36], [24, 1.6, 16], 55)
    s.cam("rise", "From a rise", [28, 8, 44], [24, 0.5, 20], 50)
    s.cam("lip", "The aloes on the stone lip", [27.5, 2.3, 24], [23, 2.0, 15.5], 50)
    s.cam("vine", "The tsamma vine", [36.5, 1.6, 37.5], [36, 0.3, 31.5], 50)
    s.cam("above", "From above", [24, 36, 60], [24, 0, 22], 40)
    s.note("What you are looking at", "A low outcrop of dusty stone with the ground changing as you walk in: turf, then worn ochre, then stony earth with gravel and loose stones, then the rock.")
    s.note("In the sun", "Aloes on the stone lip facing you, some with torches, one with last year's dark stalk.")
    s.note("In the shade", "Sansevieria, its stiff banded blades in tight fans, on the far side of the rock and at the foot of the boulders.")
    s.note("Corkwood", "Short swollen trees with peeling tan bark and blunt forks, one of them bare as it stands most of the dry season.")
    s.note("The melon vine", "A tsamma vine trails over the red sand to the right with its pale striped melons.")
    s.note("Not decided", "Big rock hills (kopjes) are left out of this build. The dusty stone here is a paint of mine only to give the plants a rock to sit on; Minecraft's own stone or granite could stand in.")
    return s


def last_shade():
    s = Scene("last_shade", "The last shade", "scene", 64, 64, 404)
    for cx, cz, rx, rz in ((41, 45, 2.4, 2.0), (52, 22, 3.0, 2.2), (57, 45, 3.6, 2.6), (45, 15, 2.0, 2.2), (34, 52, 1.8, 1.6)):
        s.patch(cx, cz, rx, rz, "red", "ochre", 1.3)
    s.tree("umbrella_thorn", 10, 20)
    s.tree("umbrella_thorn_b", 15, 42, 1)
    s.tree("camel_thorn", 27, 26, 2)
    s.tree("shepherd_wind", 42, 35)
    for x, z, n in ((12, 30, "raisin_bush"), (15.4, 33.2, "raisin_bush_ripe"), (9, 34, "raisin_bush"), (22, 46, "raisin_bush")):
        s.put(n, "grown", x, z, "plain")
        cx, cz = int(x), int(z)
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                s.used.add((cx + dx, cz + dz))
    s.put("impala_lily", "grown", 21, 27, "plain")
    s.put("black_thorn", "fan", 55, 40, "leafy", rl="flower")
    s.put("black_thorn", "fork", 58, 37, "leafy", rl="flower")
    s.put("twigs", "brown", 56, 42)
    for x, z in s.cells():
        d = math.hypot((x - 46) / 8.0, (z - 51) / 3.5)
        if s.kind[x][z] == "turf" and d < 1 and h3(x, 5, z, 9) < 0.5 * (1.1 - d):
            s.put("silver_grass", "tall" if h3(x, 6, z, 9) < 0.7 else "short", x, z, "dry", rot=0)
    s.player(38, 40)
    edge = lambda x, z: x + 7 * vn(x, z, 5, 5)             # the woodland's floor ends in a ragged line
    for x, z in s.cells():
        if s.kind[x][z] == "turf" and edge(x, z) < 24:
            s.kind[x][z] = "wood"
    wet = lambda share_green, share_drying: (lambda x, z: "green" if h3(x, 12, z, 3) < share_green else
                                             ("drying" if h3(x, 12, z, 3) < share_green + share_drying else "dry"))
    s.grass(look=wet(0.2, 0.45), dense=1.0, tall=0.45, where=("wood",))
    s.grass(look=wet(0.04, 0.2), dense=0.9, tall=0.3, field=lambda x, z: edge(x, z) < 34)
    s.grass(dense=0.7, field=lambda x, z: edge(x, z) >= 34)
    shoots(s, 50)
    s.cam("walk", "Walking out of the woodland", [3, 2.2, 36], [44, 3.2, 33], 55)
    s.cam("rise", "From a rise", [-2, 10, 52], [36, 1.0, 32], 50)
    s.cam("back", "Looking back at the trees", [58, 1.75, 42], [20, 4.0, 30], 58)
    s.cam("above", "From above", [32, 46, 78], [32, 0, 32], 40)
    s.note("What you are looking at", "The edge where woodland gives way to the dry savanna. On the left the woodland as it is today: Minecraft's grass floor, the game's umbrella thorns, raisin bushes and an impala lily.")
    s.note("The woodland's grass", "The same grass, with more of it tall and more of it still green or green at the foot: the three steps the game's grass already has (green, drying, dry), only held back where the land is wetter. No second kind of grass.")
    s.note("How it thins", "Walking right, the floor turns from Minecraft's olive grass to gold turf, the green goes out of the grass, the trees stand further apart (a camel thorn), then bare soil starts to show.")
    s.note("The last shade", "The last tree before the open plain is a shepherd's tree, here in its wind-swept shape: the one patch of deep shade for a long way.")
    return s


def row(s, items, z, x0, step, tag_h=0):
    for i, (label, fn) in enumerate(items):
        t = fn(x0 + i * step, z)
        t["tag"] = label
        if tag_h:
            t["th"] = tag_h


def pads():
    out = []

    g = Scene("ground", "The ground", "block", 43, 15, 1, base="dirt", far=False, soft=False)
    for i, (kind, label) in enumerate((("gold", "Gold turf, from Astra's picture (new block)"), ("grass", "Minecraft's grass, tinted gold"),
                                       ("ochre", "Worn ochre earth (new)"), ("redearth", "Red earth (new)"),
                                       ("damp", "Red earth, damp after rain"), ("stony", "Stony earth (new)"),
                                       ("rock", "Dusty stone (maybe)"))):
        g.fill(1 + i * 6, 1, 5 + i * 6, 5, kind)
        g.things.append({"k": "tag", "x": 3.5 + i * 6, "y": 0, "z": 3.5, "tag": label, "th": 0.6})
    for i, (kind, label) in enumerate((("coarse_dirt", "Minecraft's coarse dirt"), ("red_sand", "Minecraft's red sand"),
                                       ("gravel", "Minecraft's gravel"))):
        g.fill(13 + i * 6, 9, 17 + i * 6, 13, kind)
        g.things.append({"k": "tag", "x": 15.5 + i * 6, "y": 0, "z": 11.5, "tag": label, "th": 0.6})
    g.player(8, 11)
    g.cam("walk", "Side by side", [21.5, 24, 40], [21.5, 0, 7.5], 40)
    g.cam("close", "Close", [12, 4.5, 11], [15.5, 0, 3.5], 40)
    g.note("Gold turf", "The first swatch is the turf of Astra's picture: every pixel its own flat colour, gold, ochre and thatch brown, with olive gold, warm orange and pale straw among them for more colour. Minecraft tints its grass block by the biome, and its grass texture is a mid grey, so even a gold biome colour comes out a dull mustard (second swatch): the gold needs a turf block of our own.")
    g.note("Red earth", "The red of Astra's picture, pixel by pixel. Minecraft's red sand (bottom row) is brighter and orange, reads as desert, and falls into termite galleries, so this is a block of our own that termites and ants can dig like dirt.")
    g.note("Worn ochre earth", "The pale rim between turf and red earth, with bits of straw chaff. Minecraft's coarse dirt (bottom row) is much darker and browner, so I painted our own.")
    g.note("Stony earth", "Ochre-red soil with grey gravel flecks, for the ground near rock.")
    g.note("Damp earth", "The same red earth darkened after rain. A look for later, when seasons come.")
    out.append(g)

    def tree_pad(key, label, names, step, cam_y, notes, base="turf", th=9):
        s = Scene(key, label, "block", 10 + step * len(names), 22, 2, base=base, far=False)
        for i, (name, tag) in enumerate(names):
            s.tree(name, 9 + i * step, 10, 0, tag, th)
        s.player(4, 15)
        w = s.w
        s.cam("walk", "All of them", [w / 2, cam_y, 14 + w * 0.62], [w / 2, cam_y * 0.55, 10], 40)
        for i, (name, tag) in enumerate(names):
            s.cam("c%d" % i, "Close: " + tag, [9 + i * step + 2.5, 2.0, 10 + th * 1.9], [9 + i * step, th * 0.42, 10], 50)
        for n in notes:
            s.note(*n)
        out.append(s)

    tree_pad("shepherd", "Shepherd's tree", (("shepherd_fork", "Broad fork"), ("shepherd_fork_b", "Broad fork, another"),
                                             ("shepherd_wind", "Wind-swept")), 17, 7,
             (("Shepherd's tree", "A short thick trunk of warm ivory with muted grey scars, forking low into a few angular limbs under two or three dense dark-olive masses of leaves. 7 to 8 blocks high, the crown 11 to 13 across. Stays green in drought."),
              ("Shade you can walk into", "The crown stands 3 to 4 blocks off the ground on its open sides and hangs lower on one side."),
              ("How it would be built", "Like the game's new acacias: whole leaf blocks and quarter-block limb cubes, so it can grow and die the same way.")))
    tree_pad("mopane", "Mopane", (("mopane_green", "Green"), ("mopane_turning", "Turning"), ("mopane_copper", "Copper"),
                                  ("mopane_coppice_turning", "Cut low, sprouting"), ("mopane_coppice_copper", "Cut low, copper")), 9, 5.5,
             (("Mopane", "A few slender dark stems from one foot and an open upright crown, 5 to 8 blocks high. Its leaves are pairs of leaflets like a butterfly's wings; you can see them in the leaf block."),
              ("Turning copper", "Through the dry season the leaves turn from olive to ochre to copper, unevenly, branch by branch."),
              ("Cut low", "Where elephants or fire break it, mopane sprouts again as a low many-stemmed bush.")), base="red", th=8)
    tree_pad("corkwood", "Corkwood", (("corkwood", "In leaf"), ("corkwood_b", "Another"), ("corkwood_bare", "Bare (dry season)")), 9, 4,
             (("Corkwood", "A short swollen trunk bent to one side, tan papery bark peeling off a yellow-green underbark, a few blunt thick forks, small tufts of leaves at their tips. 4 to 5 blocks high."),
              ("Bare most of the year", "It drops its leaves early and stands bare through most of the dry season.")), base="stony", th=6)

    def plant_pad(key, label, items, step, base, notes, cam=(3.2, 8.5), z=3, near=4.4):
        s = Scene(key, label, "block", 3 + step * len(items), 8, 3, base=base, far=False)
        row(s, [(tag, (lambda x, zz, a=args, k=kw: s.put(*a[:2], x, zz, *a[2:], rot=k.get("rot", 20), **{q: v for q, v in k.items() if q != "rot"})))
                for tag, args, kw in items], z, 2, step, 0)
        s.player(0, 5)
        w = s.w
        s.cam("walk", "All of them", [w / 2, cam[0], cam[1] + w * 0.55], [w / 2, 0.9, z + 0.5], 40)
        for i, (tag, args, kw) in enumerate(items):
            if tag:
                s.cam("c%d" % i, "Close: " + tag, [2.9 + i * step, 0.4 + near * 0.2, z + 0.5 + near], [2.5 + i * step, near * 0.19, z + 0.5], 45)
        for n in notes:
            s.note(*n)
        out.append(s)
        return s

    plant_pad("gold_grass", "The grass", (
        ("Low", ("gold_grass", "low_a", "dry"), {"keep": 1, "rot": 0}), ("Short", ("gold_grass", "short_a", "dry"), {"keep": 1, "rot": 0}),
        ("Short, amber", ("gold_grass", "short_b", "dry"), {"keep": 1, "rot": 0}), ("Mid", ("gold_grass", "mid_a", "dry"), {"keep": 1, "rot": 0}),
        ("Mid, blond", ("gold_grass", "mid_b", "dry"), {"keep": 1, "rot": 0}), ("Mid, amber", ("gold_grass", "mid_c", "dry"), {"keep": 1, "rot": 0}),
        ("Mid, rust", ("gold_grass", "mid_e", "dry"), {"keep": 1, "rot": 0}),
        ("Tall", ("gold_grass", "tall_a", "dry"), {"keep": 1, "rot": 0}),
        ("Drying (green foot)", ("gold_grass", "mid_d", "drying"), {"keep": 1, "rot": 0}),
        ("Green, regrown or after rain", ("gold_grass", "short_d", "green"), {"keep": 1, "rot": 0}),
        ("Silver Bushman grass", ("silver_grass", "tall", "dry"), {"rot": 0}),
        ("Today's dry grass", ("dry_grass", "short", "dry"), {}), ("Today's tall dry grass", ("dry_grass", "tall", "dry"), {})),
        2, "turf",
        (("The grass, from Astra's picture", "Each tuft is a handful of upright blades a pixel square, standing apart with the turf showing between them, uneven in height, most ending in a pale pixel set off to one side. The front of a blade is sunlit and its sides darker, painted on, so the tufts keep these colours in the game."),
         ("More colour", "Four colour families, mixed through a field: gold, a deeper amber, a pale blond and a rust red, every blade red-brown at the foot and pale at the tip. A tuft is mostly one family with a blade or two of another."),
         ("One block, many shapes", "Low, short and mid are all the game's short grass block, one of fourteen shapes picked at random as it is placed; tall is the tall grass block. Nothing changes for the termites or the grazers: the same blocks, the same food."),
         ("Green, drying, dry", "The game's grass already grows back green, dries from the tips and ends dry. The same three steps in the new paint. The green one is also the first shoots after rain."),
         ("What it costs", "A tuft is built from little boxes instead of two flat cards: 25 to 105 faces where today's tuft has 4, about fifteen times as many on average. That has to be measured in the game before it is built for good; if it is too heavy, the tufts get fewer blades.")),
        cam=(2.2, 1.5), near=2.6)

    plant_pad("black_thorn", "Black thorn", (
        ("Low fan", ("black_thorn", "fan", "leafy"), {}), ("Crooked fork", ("black_thorn", "fork", "leafy"), {}),
        ("Half dead", ("black_thorn", "dead", "leafy"), {}), ("Dry season, bare", ("black_thorn", "fan", "bare"), {}),
        ("In flower after rain", ("black_thorn", "fork", "flower"), {})), 5, "red",
        (("Black thorn", "Dark zigzag twigs, sparse grey-green leaflets, ivory hooks at the twig joints and olive tips. 1.5 to 2 blocks high, about 3 across."),
         ("Three outlines", "A low sprawling fan, a taller crooked fork, and a half-dead bush open on one side."),
         ("After rain", "Brief cream flower puffs. No snagging, damage or slowing: it only looks thorny (the owner's call).")))
    plant_pad("aloe", "Aloe", (
        ("Small", ("aloe", "small", "plain"), {}), ("Grown", ("aloe", "big", "plain"), {}),
        ("One torch", ("aloe", "one_torch", "torch"), {}), ("Two torches", ("aloe", "two_torches", "torch"), {}),
        ("Spent stalk", ("aloe", "spent", "spent"), {})), 3, "stony",
        (("Aloe", "A chunky blue-green rosette of tapered leaves with amber teeth along their edges, old dry leaves at its foot."),
         ("The torch", "An orange-red flower torch, red at its tip and yellow at its foot, 1.5 to 2 blocks high. Later it stands as a dark dry stalk.")), cam=(2.4, 6.5), near=2.6)
    plant_pad("grasses", "Silver grass and sansevieria", (
        ("Silver grass", ("silver_grass", "tall", "dry"), {"rot": 0}), ("Short, broken", ("silver_grass", "short", "dry"), {"rot": 0}),
        ("Sansevieria, one fan", ("sansevieria", "one_fan", "plain"), {}), ("Two fans", ("sansevieria", "two_fans", "plain"), {}),
        ("Three fans", ("sansevieria", "three_fans", "plain"), {}), ("First shoots (rain)", ("gold_grass", "low_c", "green"), {"keep": 1, "rot": 0})), 3, "ochre",
        (("Silver Bushman grass", "Cream seed plumes leaning one way over a tawny base, in a tall and a short broken form."),
         ("Sansevieria", "One to three tight fans of stiff upright blades, dark green with pale broken bands. For the shaded side of a bush or stone."),
         ("First shoots", "The small green shoots that come up through the straw after the first rain.")), cam=(2.2, 6.0), near=2.4)
    plant_pad("sickle_bush", "Sickle bush", (
        ("In leaf", ("sickle_bush", "vase", "leafy"), {}), ("In flower", ("sickle_bush", "vase", "flower"), {"rot": 60}),
        ("With pods", ("sickle_bush", "vase", "pods"), {"rot": 130})), 5, "ochre",
        (("Sickle bush", "An airy vase of thin grey stems arching out, with fine feathery leaves. About 2.3 blocks high and 2.5 across."),
         ("Lanterns", "Its flowers hang like little lanterns, pink above and yellow below."),
         ("Pods", "Later it carries knots of flat brown pods curled on themselves.")))
    plant_pad("creepers", "Devil's claw and tsamma", (
        ("Devil's claw", ("devils_claw", "mat", "leaves"), {}), ("In bloom", ("devils_claw", "mat", "bloom"), {}),
        ("With pods", ("devils_claw", "mat", "pod"), {}), ("Tsamma vine", ("tsamma", "end", "plain"), {"rot": 180}),
        ("", ("tsamma", "run_fruit", "plain"), {"rot": 0}), ("", ("tsamma", "end_fruit", "plain"), {"rot": 0})), 1, "red",
        (("Devil's claw", "A low mat of creeping stems and grey-green leaves, a magenta trumpet flower with a yellow throat, and a dark woody pod with long hooked arms."),
         ("Tsamma melon", "A vine trailing 2 to 4 blocks over sand with grey-green cut leaves and round pale striped melons. Unlike the horned melon already in the game: no spikes, pale, on dry sand.")), cam=(2.0, 5.0), near=2.4)
    c = out[-1]
    c.things = [t for t in c.things if t["k"] != "p"]
    c.used.clear()
    for i, (tag, look) in enumerate((("Devil's claw", "leaves"), ("In bloom", "bloom"), ("With its pod", "pod"))):
        c.put("devils_claw", "mat", 1 + i * 2, 2, look, rot=20 + 70 * i, tag=tag)
    for x, form, rot in ((1, "end", 180), (2, "run", 0), (3, "run_fruit", 0), (4, "end_fruit", 0)):
        t = c.put("tsamma", form, x, 5, "plain", rot=rot)
        if form == "run":
            t["tag"] = "Tsamma melon vine"
    c.cams = c.cams[:1]
    for i, tag in enumerate(("Devil's claw", "In bloom", "With its pod")):
        c.cam("c%d" % i, "Close: " + tag, [1.9 + i * 2, 0.9, 5.0], [1.5 + i * 2, 0.3, 2.5], 45)
    c.cam("vine", "Close: Tsamma melon vine", [3.4, 1.0, 8.6], [3.0, 0.3, 5.5], 45)
    plant_pad("bits", "Stones and twigs", (
        ("Stones", ("stones", "a", "plain"), {}), ("", ("stones", "b", "plain"), {}), ("", ("stones", "c", "plain"), {}),
        ("Dead twigs", ("twigs", "brown", "plain"), {}), ("Old grey twigs", ("twigs", "grey", "plain"), {})), 2, "red",
        (("Small stones", "A few loose stones lying on bare soil: surface detail only."),
         ("Dead twigs", "Dropped under the thorn bushes. Termites could eat them like the game's ground sticks.")), cam=(2.0, 5.0), near=2.2)
    return out


def all_scenes():
    return [s.data() for s in [gold_plain(), red_thorn(), rock_foot(), last_shade()] + pads()]
