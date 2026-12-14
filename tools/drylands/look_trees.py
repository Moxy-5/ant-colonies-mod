"""The drylands' look, part 3: the trees (looks only, nothing in the game yet).

The three new trees are grown the way the game's new acacias are built: wood as quarter-block cubes along a skeleton
of trunk and limbs, leaves as whole leaf blocks. So a look approved here can be built in the game with the acacias'
own limb blocks. The game's own trees in the scenes (umbrella thorn, camel thorn, baobab) are real ones, read from
shapes the game's tree makers saved (savanna/src/test/resources/climb, references/tree_hole/baobabs.json).

A tree is {"bark", "leaf": [texture keys], "full": [x, y, z, ...] whole wood blocks, "q": [...] quarter cubes in
quarter-block steps, "leaves": [x, y, z, which leaf texture, ...]}; x and z count from the trunk's middle.
"""
import gzip
import json
import math
from pathlib import Path

from . import look_paint as P

ROOT = Path(__file__).resolve().parent.parent.parent


def h3(x, y, z, s):
    n = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (s * 2654435761)
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536.0


class Tree:
    def __init__(self, seed):
        self.seed, self.r = seed, P.rng(seed)
        self.q, self.leaves = set(), {}

    def limb(self, pts, radii):
        """Wood along a bent line: pts in blocks, radii the half-thickness at each."""
        for i in range(len(pts) - 1):
            a, b = pts[i], pts[i + 1]
            n = max(1, int(math.dist(a, b) / 0.08))
            for k in range(n + 1):
                t = k / n
                c = [a[j] + (b[j] - a[j]) * t for j in range(3)]
                rad = radii[i] + (radii[i + 1] - radii[i]) * t
                self.q.add(tuple(math.floor(v * 4) for v in c))
                lo = [math.floor((v - rad) * 4) for v in c]
                hi = [math.floor((v + rad) * 4) for v in c]
                for x in range(lo[0], hi[0] + 1):
                    for y in range(max(0, lo[1]), hi[1] + 1):
                        for z in range(lo[2], hi[2] + 1):
                            if math.dist(((x + 0.5) / 4, (y + 0.5) / 4, (z + 0.5) / 4), c) <= rad:
                                self.q.add((x, y, z))

    def blob(self, c, rx, ry, rz, ragged=0.35, cut=0.5, variant=0):
        """A mass of leaf blocks: a squashed ball, ragged at its edge, its underside cut off flat."""
        for x in range(math.floor(c[0] - rx - 1), math.ceil(c[0] + rx + 1)):
            for y in range(math.floor(c[1] - ry * cut), math.ceil(c[1] + ry + 1)):
                for z in range(math.floor(c[2] - rz - 1), math.ceil(c[2] + rz + 1)):
                    d = ((x + 0.5 - c[0]) / rx) ** 2 + ((y + 0.5 - c[1]) / ry) ** 2 + ((z + 0.5 - c[2]) / rz) ** 2
                    if d < 1 - ragged * h3(x, y, z, self.seed) and y >= 1:
                        self.leaves[(x, y, z)] = variant

    def data(self, bark, leaf, pick=None):
        out = []
        for (x, y, z), v in sorted(self.leaves.items()):
            out += [x, y, z, pick(x, y, z, v) if pick else v]
        return {"bark": bark, "leaf": leaf, "full": [], "q": [n for c in sorted(self.q) for n in c], "leaves": out}


def polar(a, d, y=0.0):
    return (math.cos(math.radians(a)) * d, y, math.sin(math.radians(a)) * d)


def add(a, b):
    return tuple(a[i] + b[i] for i in range(3))


def shepherd(seed, wind=False):
    """(Superseded: the game's tree is Neon's, docs/handoff/shepherds_tree.md, 2026-12-14.)
    The shepherd's tree: a short thick ivory trunk forking low into a few angular limbs, under two or three
    dense dark masses of leaves. wind: the whole tree swept one way."""
    t = Tree(seed)
    r = t.r
    off = (1.5, 0.0) if wind else (r.uniform(-0.2, 0.2), r.uniform(-0.2, 0.2))
    fork = (off[0], 2.3, off[1])
    t.limb([(0, 0, 0), (off[0] * 0.45, 1.2, off[1] * 0.45), fork], [0.95, 0.8, 0.7])
    for i in range(5):                                     # the foot: roots flaring into the ground
        a = i * 72 + r.uniform(-16, 16)
        t.limb([(0, 0.8, 0), polar(a, 1.0, 0.3), polar(a, 1.75, 0.0)], [0.5, 0.36, 0.22])
    start = r.uniform(0, 360)
    arms = [(-38, 4.6), (4, 5.6), (42, 4.4), (175, 1.6)] if wind else [(start + i * 120 + r.uniform(-18, 18), r.uniform(3.0, 3.9)) for i in range(3)]
    for i, (a, reach) in enumerate(arms):
        short = wind and i == 3
        kink = a + r.uniform(-28, 28)
        p1 = add(fork, polar(a, 1.1, 1.0))
        p2 = add(fork, polar(kink, reach * 0.6, 1.7 + r.uniform(-0.2, 0.3)))
        p3 = add(fork, polar(a, reach, (1.6 if wind else 2.2) + r.uniform(-0.2, 0.2)))
        t.limb([fork, p1, p2, p3], [0.55, 0.46, 0.34, 0.2])
        side = add(p2, polar(a + r.choice((-1, 1)) * r.uniform(50, 75), 1.7, 0.9))
        t.limb([p2, side], [0.26, 0.15])
        if short:
            t.blob(add(p3, (0, 0.8, 0)), 2.0, 1.2, 2.0)
            continue
        rx, rz = (r.uniform(3.6, 4.4), r.uniform(2.6, 3.2)) if wind else (r.uniform(3.0, 3.8), r.uniform(3.0, 3.8))
        t.blob(add(p3, (0, 0.8, 0)), rx, 1.5 if wind else r.uniform(1.7, 2.1), rz)
        t.blob(add(side, (0, 0.5, 0)), 2.0, 1.2, 2.0)
        if i == 0:                                         # one side hangs lower: the closed side of the shade
            t.blob(add(p3, polar(a, 1.4, -0.6)), 2.2, 1.3, 2.2, cut=0.7)
    if not wind:
        t.blob((fork[0], fork[1] + 3.6, fork[2]), 2.8, 1.6, 2.8)
    top = lambda x, y, z, v: 1 if (x, y + 1, z) not in t.leaves else 0
    return t.data("shepherd_bark", ["shepherd_leaves", "shepherd_leaves_top"], top)


def mopane(seed, stage, coppice=False):
    """The mopane: a few slender stems from one foot, an open upright crown; or cut low and sprouting (coppice).
    stage: green, turning or copper, how far its leaves have turned, unevenly."""
    t = Tree(seed)
    r = t.r
    n = 7 if coppice else r.choice((3, 3, 4))
    for i in range(n):
        a = i * 360 / n + r.uniform(-20, 20)
        lean = math.tan(math.radians(r.uniform(22, 38) if coppice else r.uniform(11, 22)))
        h = r.uniform(1.6, 2.5) if coppice else r.uniform(5.0, 7.4)
        base = polar(a, 0.3)
        mid = add(base, polar(a + r.uniform(-25, 25), lean * h * 0.5, h * 0.5))
        top = add(base, polar(a, lean * h, h))
        thick = (0.17, 0.14, 0.12) if coppice else (0.36, 0.25, 0.14)
        t.limb([base, mid, top], thick)
        size = (1.0, 1.25) if coppice else (1.3, 1.8)
        t.blob(add(top, (0, 0.3, 0)), r.uniform(*size), r.uniform(0.9, 1.2), r.uniform(*size), 0.55, 0.8)
        for f in ((0.6,) if coppice else (0.5, 0.68, 0.86)):
            p = tuple(base[j] + (top[j] - base[j]) * f for j in range(3))
            e = add(p, polar(a + r.uniform(-85, 85), r.uniform(0.7, 1.1) if coppice else r.uniform(1.0, 1.9), r.uniform(0.5, 1.0)))
            t.limb([p, e], [0.14, 0.12])
            t.blob(add(e, (0, 0.3, 0)), r.uniform(*size), r.uniform(0.9, 1.2), r.uniform(*size), 0.55, 0.8)
    cut = {"green": (2.0, 2.0), "turning": (0.45, 0.82), "copper": (0.12, 0.5)}[stage]

    def turned(x, y, z, v):
        nse = 0.6 * h3(x // 2, y // 2, z // 2, seed + 5) + 0.4 * h3(x, y, z, seed + 9)
        return 0 if nse < cut[0] else (1 if nse < cut[1] else 2)

    return t.data("mopane_bark", ["mopane_leaves_olive", "mopane_leaves_ochre", "mopane_leaves_copper"], turned)


def corkwood(seed, leafy=True):
    """The corkwood: a short swollen trunk bent to one side, a few blunt thick forks, small tufts of leaves at
    their tips (or bare, as it stands most of the dry season)."""
    t = Tree(seed)
    r = t.r
    bend = r.uniform(0, 360)
    trunk = [(0, 0, 0), polar(bend, 0.25, 1.0), polar(bend, 0.85, 1.9), polar(bend + 20, 0.75, 2.7)]
    t.limb(trunk, [0.8, 0.72, 0.58, 0.46])
    for i in range(4):
        a = bend + i * 90 + r.uniform(-25, 25)
        root = trunk[2] if i % 2 else trunk[3]
        mid = add(root, polar(a, r.uniform(0.8, 1.1), 0.7))
        end = add(root, polar(a + r.uniform(-20, 20), r.uniform(1.6, 2.2), r.uniform(1.1, 1.6)))
        t.limb([root, mid, end], [0.34, 0.28, 0.22])
        stub = add(mid, polar(a + r.choice((-1, 1)) * r.uniform(50, 80), 0.9, 0.6))
        t.limb([mid, stub], [0.22, 0.18])
        if leafy:
            t.blob(add(end, (0, 0.2, 0)), r.uniform(0.9, 1.15), 0.9, r.uniform(0.9, 1.15), 0.6, 0.9)
            if r.random() < 0.6:
                t.blob(add(stub, (0, 0.2, 0)), 0.9, 0.8, 0.9, 0.6, 0.9)
    return t.data("cork_bark", ["cork_leaves"])


def acacia(n, name):
    """One of the game's own new acacias, as the game's tree maker made it."""
    d = json.load(gzip.open(ROOT / "savanna/src/test/resources/climb" / ("tree%d.json.gz" % n)))
    full, q, leaves = [], [], {}
    for c in d["cells"]:
        x, y, z, k = c[:4]
        if k in (1, 5):
            full += [x, y, z]
        if k in (2, 4):
            mask = int(c[4], 16) if len(c) > 4 else 1 << 21
            for b in range(64):
                if mask >> b & 1:
                    q += [x * 4 + (b & 3), y * 4 + (b >> 4), z * 4 + ((b >> 2) & 3)]
        if k in (3, 4):
            leaves[(x, y, z)] = 0
    out = []
    for (x, y, z) in sorted(leaves):
        out += [x, y, z, 1 if (x, y + 1, z) not in leaves else 0]
    assert name in d["kind"], d["kind"]
    return {"bark": name + "_bark", "leaf": [name + "_leaves", name + "_leaves_top"], "full": full, "q": q,
            "leaves": out, "corner": True}


def baobab(which):
    cells = json.loads((ROOT / "references/tree_hole/baobabs.json").read_text(encoding="utf-8"))["trees"][which]
    full, leaves = [], []
    for x, y, z, part in cells:
        if part == "leaves":
            leaves += [x, y, z, 0]
        elif y >= 0:
            full += [x, y, z]
    return {"bark": "baobab_bark", "leaf": ["baobab_leaves"], "full": full, "q": [], "leaves": leaves, "corner": True}


def game_textures():
    from PIL import Image
    tex = ROOT / "savanna/src/main/resources/assets/antcolonies/textures/block"
    names = ("umbrella_thorn_bark", "umbrella_thorn_leaves", "umbrella_thorn_leaves_top", "camel_thorn_bark",
             "camel_thorn_leaves", "camel_thorn_leaves_top", "baobab_bark", "baobab_leaves")
    return {n: Image.open(tex / (n + ".png")).convert("RGBA") for n in names}


def all_trees():
    return {
        "shepherd_fork": shepherd(3), "shepherd_fork_b": shepherd(8), "shepherd_wind": shepherd(5, wind=True),
        "mopane_green": mopane(11, "green"), "mopane_turning": mopane(11, "turning"), "mopane_copper": mopane(11, "copper"),
        "mopane_b_turning": mopane(14, "turning"), "mopane_b_copper": mopane(14, "copper"),
        "mopane_c_copper": mopane(17, "copper"), "mopane_c_green": mopane(17, "green"),
        "mopane_coppice_turning": mopane(19, "turning", coppice=True), "mopane_coppice_copper": mopane(19, "copper", coppice=True),
        "corkwood": corkwood(21), "corkwood_b": corkwood(26), "corkwood_bare": corkwood(21, leafy=False),
        "umbrella_thorn": acacia(2, "umbrella_thorn"), "umbrella_thorn_b": acacia(8, "umbrella_thorn"),
        "camel_thorn": acacia(7, "camel_thorn"), "baobab": baobab("2"),
    }
