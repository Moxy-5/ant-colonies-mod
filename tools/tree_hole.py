"""The tree hole: a hole in a living tree's trunk, as a block of its own (the user, 2026-12-09: "what if we designed a
block for the tree hole so it looks good rather than just block broken?", then "Yes, make the page"). For the honey
bees' hollows (most wild hives should live in tree holes) and the death's-head hawk moth's day roost; later other
animals. Fun first, inspired by real tree holes; every number here is my pick.

    python tools/tree_hole.py        writes references/tree_hole_look.html (the look, for the user's OK)
    python tools/tree_hole.py game   writes the game's files: the two models, the block states and every look's paint

The block models are in the game's own format (two blocks, the lower and the upper, facing south); the page and the
game draw the same ones. In the game (the tree holes' plan, step 1) the bark and the paint are the trunk's: the models
carry the umbrella thorn's, and the hole's drawing code (client/TreeHoleModel, through client/TrunkLook) swaps in the
bark of the trunk block over or under it and the paint of its look (umbrella thorn, camel thorn, baobab, dead, charred),
each paint a folder of its own (textures/block/tree_hole/<look>/<part>.png) so a look swaps as one.

The hole, from real ones:
  - an almond-shaped opening, taller than wide (a rot hole where a branch broke off follows the grain), two blocks tall
    in all (the bee hollow's two blocks, so a swarm can move into it and the hole becomes Neon's bee hollow);
  - a rolled lip of new bark round it (the tree's healing wood, smoother and paler than the bark), standing out from the
    bark, thicker at the sides than at the top and bottom (healing wood grows fastest at a wound's sides);
  - real depth: the bark is 2.5 px thick, the tunnel through it lined with rotten heartwood, then a dark chamber the
    size of the bee hollow's (the paint darkens from the mouth to the back, as the game lights a block's inside evenly);
  - a streak down the bark under it with beads on it: amber gum on an acacia (acacias ooze gum from a wound), dark
    wet sap on a baobab;
  - a few crumbs of rotten wood on the sill.
The page shows it in the game's own trees (umbrella and camel thorns as the tree book grows them, a baobab as the game
shapes it), empty or with a hive in it: Neon's combs at three stages hanging inside the same hole (the user's OK of the
hole, 2026-12-09: "that looks perfect", and the bees leave it open: "it will look really good with just the hive in the
hole"), a few worker bees placed by hand on the sill, the lip and the combs. Beside the open door, two looks with the
bees' glue across it, as real honey bees narrow a wide door (2026-12-10, for the user's call; page only so far): a rim
that leaves a door a third the size at the foot, or a wall with four holes one bee wide (GLUE_DOORS).
"""
import base64
import io
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import trunk_rings_viewer as trv  # noqa: E402  (the acacias' bark tiles and the game's grass)
import viewer_page  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
TEX = ASSETS / "textures/block"
ACACIAS = ROOT / "references/trunk_rings/acacia_trunks.json"
BAOBABS = ROOT / "references/tree_hole/baobabs.json"
OUT = ROOT / "references/tree_hole_look.html"

# --- the hole's shape, in a two-block face 16 px wide and 32 tall (y 0 the lower block's foot), facing south ---------
# The opening's half width (px) on each row, centred on x 8: rounded at the foot, pointed at the top.
PROFILE = {8: 2, 9: 3, 10: 3, 11: 4, 12: 4, 13: 4, 14: 4, 15: 4, 16: 4, 17: 4, 18: 4, 19: 3, 20: 3, 21: 3, 22: 2,
           23: 2, 24: 1, 25: 1}
BARK_T = 2.5            # the bark's thickness (px): the tunnel through it, and the chamber's walls
FRONT = 16.0            # the bark's face
CHAMBER_FOOT, CHAMBER_TOP = 2.0, 30.0   # the chamber's floor and ceiling (px from the lower block's foot)
LIP, ROLL, BARK, OPEN = "lip", "roll", "bark", "open"
PROUD = {LIP: 1.5, ROLL: 0.75, BARK: 0.0}   # how far each stands out of the bark (px)
STAIN = (5, 0, 11, 7)   # the streak under the lip: x0, y0, x1, y1 (px, in the lower block)
CRUMBS = [((6.4, 8, 16.3), (7.2, 8.5, 17.0)), ((8.1, 8, 15.2), (8.7, 8.4, 15.8)), ((8.9, 8, 16.6), (9.5, 8.35, 17.2))]
# beads down the streak, hanging on the bark under the sill: an acacia's amber gum (acacias ooze gum from a wound),
# a baobab's dark wet sap (the paint says which)
GUM = [((7.1, 6.0, 16.0), (8.7, 7.0, 16.8)), ((7.5, 4.3, 16.0), (8.5, 5.2, 16.55)), ((7.8, 2.4, 16.0), (8.4, 3.0, 16.35))]


def opened(x, y):
    hw = PROFILE.get(y, 0)
    return 8 - hw <= x < 8 + hw


def kind_at(x, y):
    """What the face is at pixel (x, y): the opening, the lip's crest, its roll at the sides, or bark."""
    if not (0 <= x < 16 and 0 <= y < 32):
        return BARK
    if opened(x, y):
        return OPEN
    if any(opened(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
        return LIP
    if PROFILE.get(y, 0) >= 3 and ((opened(x + 2, y) and not opened(x + 1, y)) or (opened(x - 2, y) and not opened(x - 1, y))):
        return ROLL
    return BARK


def proud(x, y):
    k = kind_at(x, y)
    return -99.0 if k == OPEN else PROUD[k]


def _face(texture, uv, cull=None):
    f = {"texture": "#" + texture, "uv": [round(v, 4) for v in uv]}
    if cull:
        f["cullface"] = cull
    return f


def _south_uv(x0, y0, x1, y1):
    return [x0, 16 - y1, x1, 16 - y0]


def hole_elements(crumbs=True):
    """Both blocks' elements in the 16 x 32 space (y up to 32), each wholly in one block (with bees in it, no crumbs:
    bees carry rubbish out)."""
    els = []
    z_in = FRONT - BARK_T
    for y in range(32):
        yl = y % 16
        # the bark panel, its runs split where what shows round them changes
        runs, cur = [], None
        for x in range(16):
            if kind_at(x, y) == OPEN:
                cur = None
                continue
            sig = (kind_at(x, y) == BARK, opened(x, y + 1), opened(x, y - 1))
            if cur and cur["sig"] == sig and cur["x1"] == x:
                cur["x1"] = x + 1
            else:
                cur = {"x0": x, "x1": x + 1, "sig": sig}
                runs.append(cur)
        for r in runs:
            x0, x1 = r["x0"], r["x1"]
            south, up_open, down_open = r["sig"]
            faces = {}
            if south:
                faces["south"] = _face("bark", _south_uv(x0, yl, x1, yl + 1))
            if up_open:
                faces["up"] = _face("tunnel", [x0, 16 - FRONT, x1, 16 - z_in])
            if down_open:
                faces["down"] = _face("tunnel_dark", [x0, z_in, x1, FRONT])
            if opened(x1, y):
                faces["east"] = _face("tunnel", [16 - FRONT, 16 - yl - 1, 16 - z_in, 16 - yl])
            if opened(x0 - 1, y):
                faces["west"] = _face("tunnel", [z_in, 16 - yl - 1, FRONT, 16 - yl])
            if x0 == 0:
                faces["west"] = _face("bark", [z_in, 16 - yl - 1, FRONT, 16 - yl], "west")
            if x1 == 16:
                faces["east"] = _face("bark", [16 - FRONT, 16 - yl - 1, 16 - z_in, 16 - yl], "east")
            if y == 0:
                faces["down"] = _face("bark", [x0, z_in, x1, FRONT], "down")
            if y == 31:
                faces["up"] = _face("bark", [x0, 16 - FRONT, x1, 16 - z_in], "up")
            if faces:
                els.append({"from": [x0, y, z_in], "to": [x1, y + 1, FRONT], "faces": faces})
        # the lip, standing out of the bark
        runs, cur = [], None
        for x in range(16):
            k = kind_at(x, y)
            if k not in (LIP, ROLL):
                cur = None
                continue
            p = PROUD[k]
            sig = (k, proud(x, y + 1) < p, proud(x, y - 1) < p)
            if cur and cur["sig"] == sig and cur["x1"] == x:
                cur["x1"] = x + 1
            else:
                cur = {"x0": x, "x1": x + 1, "sig": sig}
                runs.append(cur)
        for r in runs:
            x0, x1 = r["x0"], r["x1"]
            k, up, down = r["sig"]
            p = PROUD[k]
            z1 = FRONT + p
            faces = {"south": _face(k, _south_uv(x0, yl, x1, yl + 1))}
            if up:
                faces["up"] = _face("lip_side", [x0, 0, x1, p])
            if down:
                faces["down"] = _face("lip_side", [x0, 0, x1, p])
            if proud(x1, y) < p:
                faces["east"] = _face("lip_side", [0, 16 - yl - 1, p, 16 - yl])
            if proud(x0 - 1, y) < p:
                faces["west"] = _face("lip_side", [0, 16 - yl - 1, p, 16 - yl])
            els.append({"from": [x0, y, FRONT], "to": [x1, y + 1, z1], "faces": faces})
    # the chamber: walls, back, floor and ceiling, their insides dark, their outsides bark where the trunk is cut
    zi = FRONT - BARK_T
    t = BARK_T
    # both side walls painted with u = 16 - z (the mouth at u 2.5, the back at 16), so one paint darkens to the back:
    # the east-facing face's left edge is its front, the west-facing face's its back (Minecraft's corners)
    for block, (b0, b1) in enumerate(((CHAMBER_FOOT, 16.0), (16.0, CHAMBER_TOP))):
        o = 16 * block
        l0, l1 = b0 - o, b1 - o
        els.append({"from": [0, b0, 0], "to": [t, b1, zi], "faces": {
            "east": _face("wall", [16 - zi, 16 - l1, 16, 16 - l0]),
            "west": _face("bark", [0, 16 - l1, zi, 16 - l0], "west"),
            "north": _face("bark", [16 - t, 16 - l1, 16, 16 - l0], "north")}})
        els.append({"from": [16 - t, b0, 0], "to": [16, b1, zi], "faces": {
            "west": _face("wall", [16, 16 - l1, 16 - zi, 16 - l0]),
            "east": _face("bark", [16 - zi, 16 - l1, 16, 16 - l0], "east"),
            "north": _face("bark", [0, 16 - l1, t, 16 - l0], "north")}})
        els.append({"from": [t, b0, 0], "to": [16 - t, b1, t], "faces": {
            "south": _face("back", [t, 16 - l1, 16 - t, 16 - l0]),
            "north": _face("bark", [t, 16 - l1, 16 - t, 16 - l0], "north")}})
    els.append({"from": [0, 0, 0], "to": [16, CHAMBER_FOOT, zi], "faces": {
        "up": _face("floor", [0, 0, 16, zi]),
        "down": _face("bark", [0, 16 - zi, 16, 16], "down"),
        "west": _face("bark", [0, 16 - CHAMBER_FOOT, zi, 16], "west"),
        "east": _face("bark", [16 - zi, 16 - CHAMBER_FOOT, 16, 16], "east"),
        "north": _face("bark", [0, 16 - CHAMBER_FOOT, 16, 16], "north")}})
    top0 = CHAMBER_TOP - 16
    els.append({"from": [0, CHAMBER_TOP, 0], "to": [16, 32, zi], "faces": {
        "down": _face("ceiling", [0, zi, 16, 0]),          # v = z, as the floor (a down face's top edge is its front)
        "up": _face("bark", [0, 0, 16, zi], "up"),
        "west": _face("bark", [0, 0, zi, 16 - top0], "west"),
        "east": _face("bark", [16 - zi, 0, 16, 16 - top0], "east"),
        "north": _face("bark", [0, 0, 16, 16 - top0], "north")}})
    # the wet streak (a flat sheet just off the bark) and the crumbs on the sill
    x0, y0, x1, y1 = STAIN
    els.append({"from": [x0, y0, FRONT + 0.05], "to": [x1, y1, FRONT + 0.05],
                "faces": {"south": _face("stain", _south_uv(x0, y0, x1, y1))}})
    for a, b in CRUMBS if crumbs else []:
        u = [round(a[0], 2), 0, round(b[0], 2), 1]
        els.append({"from": list(a), "to": list(b), "faces": {
            f: _face("crumbs", u) for f in ("up", "north", "south", "east", "west")}})
    for a, b in GUM:          # each bead's faces show the paint's corner, where its shine is
        els.append({"from": list(a), "to": list(b), "faces": {
            f: _face("gum", [0, 0, 1.5, 1.5]) for f in ("up", "down", "south", "east", "west")}})
    return els


def split(els):
    """The lower and upper blocks' models (the upper's elements moved down a block)."""
    lower, upper = [], []
    for e in els:
        if e["to"][1] <= 16.0001:
            lower.append(e)
        else:
            if e["from"][1] < 16 - 1e-6:
                raise ValueError(f"an element across the blocks' seam: {e['from']} {e['to']}")
            upper.append(dict(e, **{"from": [e["from"][0], e["from"][1] - 16, e["from"][2]],
                                    "to": [e["to"][0], e["to"][1] - 16, e["to"][2]]}))
    tex = {k: f"antcolonies:block/tree_hole_{k}" for k in
           ("lip", "roll", "lip_side", "tunnel", "tunnel_dark", "wall", "back", "floor", "ceiling", "stain", "crumbs",
            "gum")}
    tex["bark"] = "antcolonies:block/umbrella_thorn_bark_live_0"
    tex["particle"] = "#bark"

    def model(elements):
        return {"parent": "minecraft:block/block", "render_type": "minecraft:cutout", "ambientocclusion": True,
                "textures": dict(tex), "elements": [dict(e, **{"from": [round(v, 4) for v in e["from"]],
                                                                 "to": [round(v, 4) for v in e["to"]]}) for e in elements]}

    return model(lower), model(upper)


# --- the paint: one set for each tree's bark (my picks, matched to the bark's own colours) -----------------------------
PAINT = {
    # lip: the rolled crest of healing bark; roll: its outer side; lip_side: rolling in; tunnel: rotten heartwood
    # in the bark's thickness; inside: the chamber's paint at the mouth (it darkens to the back); stain: the streak
    # under it (dried gum on an acacia, wet on a baobab); gum: its beads
    "umbrella": {"lip": "#7b6b5e", "roll": "#665749", "lip_side": "#54463b", "tunnel": "#6e412e", "tunnel_dark": "#3f2519",
                 "inside": "#5a3526", "back": "#140c08", "floor": "#4a3122", "crumbs": "#b08a64", "stain": "#7a4519", "gum": "#c27a22"},
    "camel": {"lip": "#605853", "roll": "#4e4743", "lip_side": "#3d3633", "tunnel": "#5c3024", "tunnel_dark": "#351c15",
              "inside": "#4a281e", "back": "#110908", "floor": "#3c241b", "crumbs": "#a07e5f", "stain": "#6a3a14", "gum": "#b06a1c"},
    "baobab": {"lip": "#b6a698", "roll": "#a49485", "lip_side": "#8c7c6e", "tunnel": "#86705a", "tunnel_dark": "#56483a",
               "inside": "#6c5a48", "back": "#1d1813", "floor": "#5c4c3c", "crumbs": "#cdb894", "stain": "#4a3d33", "gum": "#4f3e31"},
    # a dead tree's (the tree holes' plan, step 1): the healed lip weathered silver-grey with the dead bark (acacia_dead_silver
    # #8e8a82), the rot inside grey-brown and dry, the old gum faded to a dull trail
    "dead": {"lip": "#a39d92", "roll": "#8d877c", "lip_side": "#716b61", "tunnel": "#6e5e4f", "tunnel_dark": "#40362c",
             "inside": "#5c4e41", "back": "#15110d", "floor": "#4f4336", "crumbs": "#aa9d8a", "stain": "#665d53", "gum": "#7a6d5d"},
    # a burnt tree's: the lip and its gum charred black as the bark (umbrella_thorn_bark_charred #1a1817), the inside
    # scorched brown under a black rim, ash on the sill, a soot streak
    "charred": {"lip": "#2b2724", "roll": "#221f1d", "lip_side": "#191715", "tunnel": "#4f3627", "tunnel_dark": "#2b1d14",
                "inside": "#5a3a29", "back": "#120c08", "floor": "#4a3424", "crumbs": "#6b6661", "stain": "#121010", "gum": "#24201d"},
}
# the trees the page shows in each look (a baobab never stands dead in the game: it falls to a heap of fibre)
LOOKS = {"living": "Living", "dead": "Dead", "burnt": "Burnt"}
# the bark of each tree in each look, as the game's trunk blocks wear it (dead: the dead trunk's silver; burnt: the
# trunk's charred bark, a baobab's the charred log's)
LOOK_BARK = {("umbrella", "dead"): "acacia_dead_silver", ("camel", "dead"): "acacia_dead_silver",
             ("umbrella", "burnt"): "umbrella_thorn_bark_charred", ("camel", "burnt"): "camel_thorn_bark_charred",
             ("baobab", "burnt"): "charred_bark"}


def _rgb(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5))


def _shade(c, f):
    return tuple(max(0, min(255, round(v * f))) for v in c)


def paint(kind, seed=7):
    """The hole's textures for one tree kind (16 x 16 each), as PIL images."""
    p = {k: _rgb(v) for k, v in PAINT[kind].items()}
    rnd = random.Random(seed)
    out = {}

    def noisy(base, amount, streak=None):
        img = Image.new("RGBA", (16, 16))
        for v in range(16):
            for u in range(16):
                f = 1 + (rnd.random() - 0.5) * amount
                if streak and streak(u, v):
                    f *= 0.92
                img.putpixel((u, v), _shade(base, f) + (255,))
        return img

    # the healing bark: smooth, with faint lines along the roll (up and down at the sides)
    out["lip"] = noisy(p["lip"], 0.06, lambda u, v: u in (5, 11) and v % 5 != 0)
    out["roll"] = noisy(p["roll"], 0.07, lambda u, v: u in (3, 12))
    out["lip_side"] = noisy(p["lip_side"], 0.08)
    out["tunnel"] = noisy(p["tunnel"], 0.16)
    out["tunnel_dark"] = noisy(p["tunnel_dark"], 0.16)
    out["crumbs"] = noisy(p["crumbs"], 0.2)
    out["back"] = noisy(p["back"], 0.25)
    gum = noisy(p["gum"], 0.12)
    for u, v, f in ((0, 0, 1.45), (1, 0, 1.25), (0, 1, 1.25)):      # its shine, in the corner the beads show
        gum.putpixel((u, v), _shade(p["gum"], f) + (255,))
    out["gum"] = gum

    # the chamber: lightest at the mouth (u or v near 16 - 13.5 = 2.5 / 13.5), dark at the back
    def depth_paint(base, along_u, mouth_at_low):
        img = Image.new("RGBA", (16, 16))
        for v in range(16):
            for u in range(16):
                a = (u if along_u else v) + 0.5
                d = (a - 2.5) / 11.0 if mouth_at_low else (13.5 - a) / 11.0   # 0 at the mouth, 1 at the back
                d = max(0.0, min(1.0, d))
                f = (1.0 - 0.72 * d ** 0.8) * (1 + (rnd.random() - 0.5) * 0.18)
                img.putpixel((u, v), _shade(base, f) + (255,))
        return img

    out["wall"] = depth_paint(p["inside"], True, True)            # side walls: u = 16 - z, the mouth at u 2.5
    out["floor"] = depth_paint(p["floor"], False, False)          # floor: v = z, the mouth at v 13.5
    out["ceiling"] = depth_paint(_shade(p["inside"], 0.7), False, False)
    # crumbs of rotten wood lying on the floor
    fl = out["floor"]
    for _ in range(14):
        u, v = rnd.randrange(16), rnd.randrange(16)
        fl.putpixel((u, v), _shade(p["crumbs"], 0.55 + 0.35 * (v / 16)) + (255,))

    # the wet streak: from just under the lip down, narrowing and breaking up toward its foot (cutout: each pixel on
    # or off)
    st = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    x0, y0, x1, y1 = STAIN
    for row in range(16 - y1, 16 - y0):         # texture rows 9..15 (the face's top under the lip at 9)
        down = (row - (16 - y1)) / max(1, (y1 - y0) - 1)   # 0 at the lip, 1 at the foot
        half = 2.4 - 1.5 * down
        for u in range(x0, x1):
            off = abs(u + 0.5 - 8.0)
            if off > half:
                continue
            keep = 0.95 - 0.55 * down - (0.25 if off > half - 0.8 else 0)
            if rnd.random() < keep:
                st.putpixel((u, row), _shade(p["stain"], 0.9 + rnd.random() * 0.2) + (255,))
    out["stain"] = st
    return out


def _uri_img(img):
    buf = io.BytesIO()
    img.save(buf, "PNG", optimize=True)
    return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()


def _uri_file(path):
    return "data:image/png;base64," + base64.b64encode(Path(path).read_bytes()).decode()


# --- the trees ----------------------------------------------------------------------------------------------------------
SIDES = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}


def site(solid, extra_blocked=frozenset(), lowest=3, highest=7, prefer=("south", "west", "east", "north")):
    """Where a two-block hole fits: trunk above, below and on both sides of its two blocks, open air 3 blocks out in
    front (the wild hives' rule, WildHives.site, with a shorter front)."""
    best = None
    for (x, y, z) in sorted(solid):
        if not (lowest <= y <= highest):
            continue
        for name in prefer:
            dx, dz = SIDES[name]
            px, pz = (1, 0) if dx == 0 else (0, 1)
            ok = all((x, y + k, z) in solid for k in (-1, 0, 1, 2))
            ok = ok and all((x + px * s, y + k, z + pz * s) in solid for s in (-1, 1) for k in (0, 1))
            ok = ok and all((x + dx * f, y + k, z + dz * f) not in solid and (x + dx * f, y + k, z + dz * f)
                            not in extra_blocked for f in (1, 2, 3) for k in (0, 1))
            if ok:
                score = (prefer.index(name), abs(y - 4))
                if best is None or score < best[0]:
                    best = (score, {"x": x, "y": y, "z": z, "facing": name})
    return best[1] if best else None


def acacia(g, day):
    def at(ev):
        v = -1
        for i in range(0, len(ev), 2):
            if ev[i] <= day:
                v = ev[i + 1]
            else:
                break
        return v

    k = g["kind"]
    barks = [f"{k}_thorn_bark_{b}" for b in ("live_0", "live_2", "rib", "ancient_grey")]
    trunk = []
    for c in g["trunk"]:
        v = at(c[3:])
        if v >= 0:
            trunk.append([c[0], c[1], c[2], barks[v]])
    roots = []
    for c in g["roots"]:
        v = at(c[3:])
        if v > 0:
            roots.append([c[0], c[1], c[2], v])
    cubes = []
    for c in g["cubes"]:
        v = at(c[3:])
        if v >= 0:
            cubes.append([c[0], c[1], c[2], trv.TILES.get(v, barks[0])])
    solid = {(x, y, z) for x, y, z, _ in trunk}
    near = {(x // 4, y // 4, z // 4) for x, y, z, _ in cubes}
    s = site(solid, near)
    return {"trunk": trunk, "roots": roots, "cubes": cubes, "leaves": [], "site": s, "barkOf": barks[0]}


def baobab(cells):
    trunk, leaves = [], []
    for x, y, z, part in cells:
        if part in ("bark", "inner", "fibre", "thin"):
            trunk.append([x, y, z, "baobab_fibre" if part == "fibre" else "baobab_bark"])
        elif part == "leaves":
            leaves.append([x, y, z])
    solid = {(x, y, z) for x, y, z, _ in trunk}
    s = site(solid, lowest=3, highest=6)
    return {"trunk": trunk, "roots": [], "cubes": [], "leaves": leaves, "site": s, "barkOf": "baobab_bark"}


# Neon's bee hollow's parts that are the hive, not the tree: its combs (honey, brood, pollen, wax) and the bee glue they
# hang from; its bark, walls and cut rim stay out (the hole is the tree's)
NOT_HIVE = {"#acacia_bark", "#baobab_bark", "#hollow_heartwood", "#bark_cut_rim"}
NEON_CEILING, CEILING = 13.6, CHAMBER_TOP - 16     # its combs' bee glue reaches its ceiling; ours is a little higher


def hive(stage, wood="acacia"):
    """The hole (no crumbs) with the hive of Neon's bee hollow at this stage hanging inside it, edge on to the opening, as
    Neon made it (the user, 2026-12-09: the bees should not close the hole up, "it will look really good with just the
    hive in the hole"). Neon's chamber is the hole's (its walls 2.58 px, ours 2.5), so its combs fit as they are. The
    combs of Neon's acacia and baobab hollows are the same; only their bark differs (left out here)."""
    lower, upper = split(hole_elements(crumbs=False))
    for half, m in (("lower", lower), ("upper", upper)):
        neon = json.loads((ASSETS / f"models/block/cavity_beehive_{wood}_{stage}_{half}.json").read_text(encoding="utf-8"))
        for e in neon["elements"]:
            if {f["texture"] for f in e["faces"].values()} & NOT_HIVE:
                continue
            e = json.loads(json.dumps(e))
            if half == "upper" and abs(e["to"][1] - NEON_CEILING) < 1e-3:
                e["to"][1] = CEILING
            m["elements"].append(e)
            for f in e["faces"].values():
                v = f["texture"][1:]
                m["textures"][v] = neon["textures"][v]
    return lower, upper


# --- bee glue across the opening (the user, 2026-12-10: "do bees cover the hole to their nest if they live in an open
# tree hole", then "Yes, make the page") -----------------------------------------------------------------------------
# Real honey bees like a small door (Seeley and Morse: an entrance of 12.5 cm² chosen over 75 cm², low on the cavity)
# and narrow a wide one with propolis, bee glue: plant resin worked with a little wax, dark red-brown and glossy, built
# in from the edges until only the door is left (Caucasian bees nearly shut theirs; a Cape bee nest was found shut but
# for a few holes one bee wide). Neither covers the comb itself: only the opening. Two looks beside today's open hole,
# for the user's call, every number my pick:
#   rim:  the opening narrowed to a door a third its size, an almond at its foot (bees like the door low), so the comb
#         still shows through it; the glue slopes in from the lip like a funnel
#   wall: shut but for four holes one bee wide, as the Cape bee's (the comb hidden)
# The glue sits in the bark's tunnel, its back 2 px behind the bark's face, its front 0.3 to 1.1 px behind it: lowest
# at the door, highest against the lip.
def _cells(rows):
    return frozenset((x, y) for y, xs in rows.items() for x in xs)


GLUE_DOORS = {
    "rim": _cells({**{y: range(6, 10) for y in range(8, 16)}, 16: (7, 8), 17: (7, 8)}),          # 36 of 110 px
    "wall": _cells({8: (7, 8), 9: (7, 8), 12: (5, 6), 13: (5, 6), 15: (9, 10), 16: (9, 10), 20: (7, 8), 21: (7, 8)}),
}
GLUE_BACK, GLUE_LOW, GLUE_RISE, GLUE_STEP = 14.0, 14.9, 0.8, 0.2
SIDE_OF = {"east": (1, 0), "west": (-1, 0), "up": (0, 1), "down": (0, -1)}


def glue_fronts(door):
    """Each glued pixel's front (z, px): low next to the door, rising toward the lip, in steps of GLUE_STEP."""
    gap = GLUE_DOORS[door]
    shut = [(a, b) for a in range(-1, 17) for b in range(-1, 33) if not opened(a, b)]
    fronts = {}
    for y in PROFILE:
        for x in range(16):
            if not opened(x, y) or (x, y) in gap:
                continue
            dg = min(math.hypot(x - a, y - b) for a, b in gap)
            dl = min(math.hypot(x - a, y - b) for a, b in shut)
            rise = round(GLUE_RISE * dg / (dg + dl) / GLUE_STEP) * GLUE_STEP
            fronts[(x, y)] = round(GLUE_LOW + rise, 2)
    return fronts


def glue_elements(door):
    """The glue's elements (the 16 x 32 space): a box a glued pixel, its front painted glue, its sides showing where
    they face the door or a lower glued pixel."""
    gap, fronts = GLUE_DOORS[door], glue_fronts(door)
    els = []
    for (x, y), f in sorted(fronts.items(), key=lambda kv: (kv[0][1], kv[0][0])):
        # round the door the glue is worn smooth and glossy by the bees' feet (real: an entrance's propolis is polished)
        worn = any((x + dx, y + dy) in gap for dx, dy in SIDE_OF.values())
        faces = {"south": {"texture": "#glue_worn" if worn else "#glue"}}
        for side, (dx, dy) in SIDE_OF.items():
            n = (x + dx, y + dy)
            if n in gap or (n in fronts and fronts[n] < f):
                faces[side] = {"texture": "#glue_side"}
        els.append({"from": [x, y, GLUE_BACK], "to": [x + 1, y + 1, f], "faces": faces})
    return els


def glued(models, door):
    """A hive's two models with the bees' glue across the opening."""
    lower, upper = (json.loads(json.dumps(m)) for m in models)
    for m, g in zip((lower, upper), split(glue_elements(door))):
        m["elements"] += g["elements"]
        for part in GLUE_PARTS:
            m["textures"][part] = f"antcolonies:block/tree_hole_{part}"
    return lower, upper


def glued_slots(slots, door):
    """A stage's bee places with the glue in: a bee standing where the glue now is (the two on the mouth's walls, in the
    bark's tunnel; never a comb's bees, deeper in) is set on the glue's front there instead, head up, working the glue."""
    fronts = glue_fronts(door)
    out = []
    for s in slots:
        x, y, z = 8 + 16 * s["pos"][0], 16 + 16 * s["pos"][1], 8 + 16 * s["pos"][2]
        n = s["norm"]
        cell = (math.floor(x + 0.5 * n[0]), math.floor(y + 0.5 * n[1]))
        f = fronts.get(cell)
        if f is not None and FRONT - BARK_T - 0.5 <= z < f + 0.3:
            s = dict(s, pos=_blocks(cell[0] + 0.5, y, f), norm=list(FRONT_N))
        out.append(s)
    return out


# the glue's paint (my picks): the mahogany of Neon's own bee glue, the collar the combs hang from
# (beehive_propolis_collar, about #4e2814), smoother than wood, with a few amber glints; the ring the bees walk on
# lighter and glossier; its thin edges at the door amber, as thin resin lets the light through. On a burnt tree
# charred black with the rest.
GLUE_PARTS = ("glue", "glue_worn", "glue_side")
GLUE_PAINT = {"fresh": {"glue": "#4a240f", "glue_worn": "#6e3412", "glue_side": "#9a531c", "glint": "#c27a2c"},
              "charred": {"glue": "#1f1712", "glue_worn": "#2a1f18", "glue_side": "#3b2b21", "glint": "#4a3a2e"}}


def glue_paint(kind, seed=11):
    p = {k: _rgb(h) for k, h in GLUE_PAINT["charred" if kind == "charred" else "fresh"].items()}
    rnd = random.Random(seed)
    out = {}
    for part, glints, noise in (("glue", 0.06, 0.10), ("glue_worn", 0.16, 0.08), ("glue_side", 0.0, 0.12)):
        img = Image.new("RGBA", (16, 16))
        for v in range(16):
            for u in range(16):
                if rnd.random() < glints:
                    c = _shade(p["glint"], 0.92 + rnd.random() * 0.16)
                else:   # smeared on in strokes: a gentle wave, and a little noise
                    c = _shade(p[part], 1 + 0.07 * math.sin(u * 0.9 + v * 0.45) + (rnd.random() - 0.5) * noise)
                img.putpixel((u, v), c + (255,))
        out[part] = img
    return out


# --- the bees of a hive in a hole: where they sit (the tree holes' plan, step 3; the user: "make sure the bees guard the
# open hole") ------------------------------------------------------------------------------------------------------
CURTAIN = ASSETS / "beehive/curtain_slots.json"
HOLE_SLOTS = ASSETS / "beehive/hole_slots.json"
HIVE_STAGES = ("stage_1", "stage_3", "stage_5", "stage_6", "stage_7", "raided", "abandoned")
UP, FRONT_N, EAST, WEST = (0, 1, 0), (0, 0, 1), (1, 0, 0), (-1, 0, 0)
# The places round the open hole, in the order a hive fills them: where, x y z in the hole's pixels (x across, y up from
# the lower block's foot, z out to the bark's face at 16; the lip's crest stands at 17.5), the surface's normal, and
# the bee's turn about it from its head-up (on a wall) or head-out (on the sill) pose. Every one my pick, fun first:
# guards standing on the sill looking out, bees on the rolled lip round the opening, one climbing onto the sill, one
# just inside on the sill, two on the mouth's walls last (they hide the combs' sides).
OUTSIDE = [
    ("sill", 6.9, 8, 16.5, UP, 0.3),          # on the sill, looking out
    ("sill", 9.1, 8, 16.7, UP, -0.25),
    ("lip", 3.5, 12.5, 17.5, FRONT_N, 0.15),      # on the lip, heads up
    ("lip", 12.5, 15.0, 17.5, FRONT_N, -0.1),
    ("lip", 8.0, 7.2, 17.5, FRONT_N, 0.05),       # climbing up onto the sill
    ("mouth", 7.7, 8, 14.3, UP, 0.1),         # on the sill just inside, looking out
    ("lip", 4.5, 19.5, 17.5, FRONT_N, 2.9),       # coming down
    ("lip", 11.5, 21.0, 17.5, FRONT_N, 0.3),
    ("lip", 8.0, 26.5, 17.5, FRONT_N, 1.4),       # across the top of the opening
    ("lip", 3.5, 16.5, 17.5, FRONT_N, -0.2),
    ("mouth", 4.0, 13.5, 14.8, EAST, 0.2),    # on the mouth's walls, inside the lip
    ("mouth", 12.0, 15.5, 14.6, WEST, -0.3),
]
# How many a stage takes (my pick, by the page: a bee is about 4 px long, so Neon's apron's 12 round an opening 8 px
# wide hid the combs; the hive should show): 4, 6, 7, 8, 8 and 6 (a raided hive's bees out on guard), none abandoned.
OUTSIDE_COUNT = {"stage_1": 4, "stage_3": 6, "stage_5": 7, "stage_6": 8, "stage_7": 8, "raided": 6, "abandoned": 0}
# A hive about to swarm (stage 7) is crowded: its bees beard out on the bark under the hole (real: they hang out of the
# door in a clump before swarming), 13 more in two layers, heads up. The gum's beads
# stand 0.35 to 0.8 px off the bark at x 7.1 to 8.7, so the first layer keeps beside them and the second lies over.
BEARD = [(4.8, 6.4, 16.0, 0.2), (6.4, 5.0, 16.0, -0.3), (9.6, 5.0, 16.0, 0.25), (11.2, 6.4, 16.0, -0.15),
         (5.6, 3.2, 16.0, 0.35), (10.4, 3.2, 16.0, -0.3), (6.9, 1.6, 16.0, 0.1), (9.3, 1.4, 16.0, -0.2),
         (7.9, 6.0, 17.0, 0.0), (8.0, 3.8, 17.0, 0.3), (5.6, 5.6, 17.0, -0.25), (10.4, 5.6, 17.0, 0.2),
         (8.0, 1.0, 17.0, -0.1)]
# The bees on the combs seen through the mouth: Neon's own bees of the opened hollow at this stage (the combs are its),
# those nearest the opening and in line with it, so many a stage (few, so the combs show), at least 2 px apart.
COMB_SEEN = {"stage_1": 1, "stage_3": 2, "stage_5": 2, "stage_6": 3, "stage_7": 3, "raided": 1, "abandoned": 0}
# Where things go in and out (from the middle of the bottom of the upper block, in blocks): the opening's middle on the
# bark (where the hive's alarm is felt from), the door (on the sill just inside, where a crawler goes in) and the step
# (the front of the sill's lip, where one lands to climb in).
MOUTH = (8.0, 17.0, 16.0)
DOOR = ("door", 8.0, 8.25, 14.0, UP, 0.0)
STEP = ("step", 8.0, 7.0, 17.5, FRONT_N, 0.0)
LAUNCH = ("beard", "lip", "sill", "mouth", "comb")   # who flies off first when angry; the last stay when smoked
# The death's-head hawk moth's way into a hole and its day roost in it (the tree holes' plan, step 5; my picks, fun
# first): it lands on the front of the lip under the opening (the step, head up, as the honey raid), climbs over onto
# the sill (head in), walks in to the sill's inner edge, flutters into the dark and lands on the chamber's back wall,
# head up, its back (the skull on its thorax) to the opening, in line with it and high enough to be seen from the
# ground through it. Each: where (hole pixels), the surface's normal (the way off it), the way its head points. The
# game reads them from beehive/hole_slots.json ("moth"); a hollow's closed look is the same hole, so its honey raid goes
# in the same way.
DOWN_N, IN_N = (0, -1, 0), (0, 0, -1)
MOTH_WAY = {"step": ((8.0, 7.0, 17.5), FRONT_N, UP),
            "sill": ((8.0, 8.0, 16.6), UP, IN_N),
            "inside": ((8.0, 8.0, 13.9), UP, IN_N),
            "roost": ((8.0, 17.0, 2.5), FRONT_N, UP)}
# how much darker the game draws the moth on its roost (light levels off its sky and block light; my pick, by the page)
MOTH_DIM = 5


def _blocks(x, y, z):
    """Hole pixels to a slot's place: from the middle of the bottom of the upper block, in blocks."""
    return [round((x - 8) / 16, 4), round((y - 16) / 16, 4), round((z - 8) / 16, 4)]


def _slot(where, x, y, z, norm, turn, phase):
    return {"where": where, "pos": _blocks(x, y, z), "norm": list(norm), "yaw_j": round(turn, 3), "phase": round(phase, 3)}


def _seen(y, x, margin=0.7):
    """Whether a point at pixel row y, column x lies in line with the opening (a little in from its sides)."""
    hw = min(PROFILE.get(int(y), 0), PROFILE.get(int(y) + 1, 0), PROFILE.get(int(y) - 1, 0))
    return hw > 0 and 8 - hw + margin <= x <= 8 + hw - margin


def _seen_door(y, x, door, margin=0.7):
    """Whether a point lies in line with the door the bees' glue leaves (a little in from its sides)."""
    spans = []
    for r in (int(y) - 1, int(y), int(y) + 1):
        xs = [c for c, row in GLUE_DOORS[door] if row == r]
        if not xs:
            return False
        spans.append((min(xs), max(xs) + 1))
    return max(a for a, _ in spans) + margin <= x <= min(b for _, b in spans) - margin


def hole_slots(door=None):
    """The file the game reads (beehive/hole_slots.json): each stage's bees in launch order, and the mouth, door and
    step. Neon's own file (curtain_slots.json) stays as it is: an opened hollow still uses its apron and combs. With the
    bees' glue in the opening (door, the game's HIVE_DOOR): the mouth's wall bees on the glue, the comb bees first those
    seen through its door, then (a young hive's combs hang above it) those behind the glue, so each stage keeps its count."""
    neon = json.loads(CURTAIN.read_text(encoding="utf-8"))["cavity"]
    stages = {}
    for stage in HIVE_STAGES:
        rnd = random.Random(f"hole bees {stage}")
        chosen = [_slot(w, x, y, z, n, t, rnd.uniform(0, 6.283)) for w, x, y, z, n, t in OUTSIDE[:OUTSIDE_COUNT[stage]]]
        if door:
            chosen = glued_slots(chosen, door)
        if stage == "stage_7":
            chosen += [_slot("beard", x, y, z, FRONT_N, t, rnd.uniform(0, 6.283)) for x, y, z, t in BEARD]
        combs, taken = [], set()
        looks = ([lambda x, y: _seen_door(y, x, door)] if door else []) + [lambda x, y: 9 <= y <= 24 and _seen(y, x)]
        for seen in looks:
            for i, s in enumerate(sorted(neon[stage]["interior_slots"], key=lambda s: -s["pos"][2])):
                x, y, z = 8 + 16 * s["pos"][0], 16 + 16 * s["pos"][1], 8 + 16 * s["pos"][2]
                if i in taken or len(combs) >= COMB_SEEN[stage] or not seen(x, y):
                    continue
                if all((x - a) ** 2 + (y - b) ** 2 + (z - c) ** 2 >= 4.0 for a, b, c in combs):
                    combs.append((x, y, z))
                    taken.add(i)
                    chosen.append({"where": "comb", "pos": s["pos"], "norm": s["norm"], "yaw_j": s["yaw_j"],
                                   "phase": s.get("phase", round(rnd.uniform(0, 6.283), 3))})
        chosen.sort(key=lambda c: LAUNCH.index(c["where"]))
        stages[stage] = {"slots": chosen}
    return {"format_version": 1,
            "about": "The bees of a hive in a tree hole (tools/tree_hole.py game; the tree holes' plan, step 3). "
                     "Places from the middle of the bottom of the hive's upper block, in blocks, the hole facing south "
                     "(+z); a slot's normal and its turn about it as in curtain_slots.json. Each stage's slots in launch "
                     "order: the first fly off first when angry, the last stay when smoked.",
            "mouth": _blocks(*MOUTH),
            "door": _slot(*DOOR, 0.0), "step": _slot(*STEP, 0.0),
            "moth": {k: {"pos": _blocks(*p), "norm": list(n), "head": list(h)} for k, (p, n, h) in MOTH_WAY.items()},
            "stages": stages}


def _rotate(v, axis, angle):
    """v turned by angle about a unit axis (Rodrigues)."""
    c, s = math.cos(angle), math.sin(angle)
    k = axis
    d = sum(a * b for a, b in zip(k, v))
    cr = (k[1] * v[2] - k[2] * v[1], k[2] * v[0] - k[0] * v[2], k[0] * v[1] - k[1] * v[0])
    return tuple(v[i] * c + cr[i] * s + k[i] * d * (1 - c) for i in range(3))


def page_bees(slots):
    """A stage's slots as the page places its bees: where (hole pixels), the way off the surface, the way its head
    points (as the game's HiveSlots.cling works it out: head up a wall, out along a floor, turned about the normal)."""
    out = []
    for s in slots:
        n = s["norm"]
        ln = math.sqrt(sum(v * v for v in n))
        n = tuple(v / ln for v in n)
        u = (-n[0] * n[1], 1 - n[1] * n[1], -n[2] * n[1])
        if sum(v * v for v in u) < 1e-4:
            u = (0.0, 0.0, 1.0)
        lu = math.sqrt(sum(v * v for v in u))
        head = _rotate(tuple(v / lu for v in u), n, s["yaw_j"])
        p = s["pos"]
        out.append([[8 + 16 * p[0], 16 + 16 * p[1], 8 + 16 * p[2]], list(n), [round(v, 4) for v in head]])
    return out


def bee_look():
    """The worker bee's model and skin, for a few bees placed by hand on the page."""
    geo = json.loads((ASSETS / "geo/entity/honey_bee.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    d = geo["description"]
    return {"bones": geo["bones"], "texture": _uri_file(ASSETS / "textures/entity/honey_bee.png"),
            "w": d["texture_width"], "h": d["texture_height"], "scale": 0.142,
            "hidden": ["stinger", "pollen_l", "pollen_r"]}


def moth_look():
    """Neon's death's-head hawk moth (its classic coat) and the clips the page poses it in, at its game size, with its
    places in the hole (MOTH_WAY) and how much dimmer it is drawn on its roost."""
    geo = json.loads((ASSETS / "geo/entity/deaths_head_hawk_moth.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    d = geo["description"]
    clips = json.loads((ASSETS / "animations/entity/deaths_head_hawk_moth.animation.json").read_text(encoding="utf-8"))["animations"]
    # the game's light curve (Minecraft's lightmap: a level's brightness, 0 to 15, then its default brightness setting,
    # 0.5, half way to 1 - (1 - c)^4), for the dim factor: daylight in the hole's mouth, 14, against 14 - MOTH_DIM
    def bright(level):
        f = level / 15.0
        c = f / (4.0 - 3.0 * f)
        return c + (1.0 - (1.0 - c) ** 4 - c) * 0.5
    dim = bright(14 - MOTH_DIM) / bright(14)
    return {"bones": geo["bones"], "texture": _uri_file(ASSETS / "textures/entity/deaths_head_hawk_moth.png"),
            "w": d["texture_width"], "h": d["texture_height"], "scale": 0.150,
            "clips": {k: clips[k] for k in ("idle_perch", "walk", "threat_squeak")},
            "way": {k: [list(p), list(n), list(h)] for k, (p, n, h) in MOTH_WAY.items()},
            "cling": 0.014 * 16, "dim": round(dim, 3)}


def main():
    lower, upper = split(hole_elements())
    faces = sum(len(e["faces"]) for e in lower["elements"] + upper["elements"])
    print(f"tree hole: {len(lower['elements'])} + {len(upper['elements'])} elements, {faces} faces")
    shapes = json.loads(ACACIAS.read_text(encoding="utf-8"))
    trees = {}
    names = {"umbrella": "Umbrella thorn", "camel": "Camel thorn"}
    for g in shapes["growing"]:
        if g["form"] != "A":
            continue
        t = acacia(g, 119)
        t.update(label=f"{names[g['kind']]} (ancient)", kind=g["kind"])
        trees[g["kind"]] = t
    bb = json.loads(BAOBABS.read_text(encoding="utf-8"))["trees"]
    for seed in ("1", "2", "3", "4"):
        t = baobab(bb[seed])
        if t["site"]:
            t.update(label="Baobab", kind="baobab")
            trees["baobab"] = t
            break
    for key, t in trees.items():
        print(f"  {key}: {len(t['trunk'])} trunk blocks, hole at {t['site']}")
        if not t["site"]:
            raise SystemExit(f"no place for a hole in the {key}")
    tex = {}
    names_tex = {"baobab_bark", "baobab_fibre", "baobab_leaves"} | set(LOOK_BARK.values())
    for t in trees.values():
        names_tex |= {c[3] for c in t["trunk"]} | {c[3] for c in t["cubes"]}
    for n in sorted(names_tex):
        tex[n] = _uri_file(TEX / f"{n}.png")
    paints = {}
    for kind in PAINT:
        paints[kind] = {k: _uri_img(v) for k, v in {**paint(kind), **glue_paint(kind)}.items()}
    fills = {"empty": [lower, upper], "young": hive("stage_3"), "mature": hive("stage_6"), "swarm": hive("stage_7"),
             "old": hive("abandoned")}
    slots = hole_slots()["stages"]
    of_fill = {"young": "stage_3", "mature": "stage_6", "swarm": "stage_7"}
    bees = {k: page_bees(slots[s]["slots"]) for k, s in of_fill.items()}
    for key, b in bees.items():
        print(f"  {key}: {len(b)} bees")
    for key, (lo, up) in fills.items():
        print(f"  {key}: {len(lo['elements'])} + {len(up['elements'])} elements")
    # the same hives with the bees' glue across the opening (the rim or the wall)
    glued_fills = {door: {k: list(glued(m, door)) for k, m in fills.items() if k != "empty"} for door in GLUE_DOORS}
    glued_bees = {door: {k: page_bees(hole_slots(door)["stages"][s]["slots"]) for k, s in of_fill.items()}
                  for door in GLUE_DOORS}
    opening = sum(2 * hw for hw in PROFILE.values())
    for door, gap in GLUE_DOORS.items():
        print(f"  glue {door}: door {len(gap)} of {opening} px ({100 * len(gap) // opening}%), "
              f"{len(glue_elements(door))} glue elements")
    bee_tex = {}
    for lo, up in fills.values():
        for m in (lo, up):
            for ref in m["textures"].values():
                name = ref.split("/")[-1]
                if name.startswith("beehive_") and name not in bee_tex:
                    bee_tex[name] = _uri_file(TEX / f"{name}.png")
    looks = {k: {"label": v, "bark": {kind: LOOK_BARK[(kind, k)] for kind in trees if (kind, k) in LOOK_BARK}}
             for k, v in LOOKS.items()}
    data = {"fills": fills, "bees": bees, "glued": glued_fills, "gluedBees": glued_bees,
            "trees": trees, "tex": tex, "paints": paints, "beeTex": bee_tex, "bee": bee_look(),
            "moth": moth_look(), "grass": trv.game_texture("grass_block_top"), "looks": looks}
    viewer_page.build("tree_hole.template.html", data, OUT)


# --- the game's files (the tree holes' plan, step 1) ----------------------------------------------------------------
PARTS = ("lip", "roll", "lip_side", "tunnel", "tunnel_dark", "wall", "back", "floor", "ceiling", "stain", "crumbs", "gum")
# each paint's folder in the game, under textures/block/tree_hole/ (client/TrunkLook.Look names the same five)
GAME_LOOKS = ("umbrella", "camel", "baobab", "dead", "charred")
TURNS = {"south": 0, "west": 90, "north": 180, "east": 270}    # the model's front faces south


def game():
    """The hole's game files from the page's own geometry and paint: models/block/tree_hole_lower.json and _upper.json
    (the umbrella thorn's bark and paint, swapped for the trunk's when drawn), blockstates/tree_hole.json (facing and
    half) and textures/block/tree_hole/<look>/<part>.png for every look."""
    lower, upper = split(hole_elements())
    for m in (lower, upper):
        for part in PARTS:
            m["textures"][part] = f"antcolonies:block/tree_hole/umbrella/{part}"
    models = ASSETS / "models/block"
    written = []
    for half, m in (("lower", lower), ("upper", upper)):
        path = models / f"tree_hole_{half}.json"
        path.write_text(json.dumps(m, indent=1) + "\n", encoding="utf-8")
        written.append(path)
    variants = {}
    for facing, y in TURNS.items():
        for half in ("lower", "upper"):
            v = {"model": f"antcolonies:block/tree_hole_{half}"}
            if y:
                v["y"] = y
            variants[f"facing={facing},half={half}"] = v
    path = ASSETS / "blockstates/tree_hole.json"
    path.write_text(json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf-8")
    written.append(path)
    for look in GAME_LOOKS:
        folder = TEX / "tree_hole" / look
        folder.mkdir(parents=True, exist_ok=True)
        for part, img in {**paint(look), **glue_paint(look)}.items():
            img.save(folder / f"{part}.png", "PNG", optimize=True)
        missing = [p for p in PARTS + GLUE_PARTS if not (folder / f"{p}.png").exists()]
        if missing:
            raise SystemExit(f"{look}: no paint for {missing}")
        written.append(folder)
    faces = sum(len(e["faces"]) for e in lower["elements"] + upper["elements"])
    print(f"tree hole: {len(lower['elements'])} + {len(upper['elements'])} elements, {faces} faces; {len(GAME_LOOKS)} looks")
    written += game_hives()
    for w in written:
        print("  wrote", w.relative_to(ROOT))


# the bees' door in a hive's hole in the game: the glue rim (the user's pick on the tree hole page, 2026-12-10: "the glue
# rim"), on every stage (a swarm gathers resin from its first days; an old comb keeps it)
HIVE_DOOR = "rim"
# the bark and paint a hive in a hole's models carry for each wood (swapped for the trunk's as drawn, client/TrunkLook)
HIVE_DRESS = {"acacia": ("antcolonies:block/umbrella_thorn_bark_live_0", "umbrella"),
              "baobab": ("antcolonies:block/baobab_bark", "baobab")}


def game_hives():
    """A closed bee hollow drawn as the hole with Neon's combs inside (the tree holes' plan, step 3) and the bees' glue
    rim across its opening (HIVE_DOOR): its models (cavity_beehive_<wood>_hole_<stage>_<half>), the closed lines of
    Neon's state files (rewritten in place, so run this after tools/beehive_export.py), the item, and
    beehive/hole_slots.json."""
    models = ASSETS / "models/block"
    written = []
    for wood, (bark, look) in HIVE_DRESS.items():
        for stage in HIVE_STAGES:
            for half, m in zip(("lower", "upper"), glued(hive(stage, wood), HIVE_DOOR)):
                m["textures"]["bark"] = bark
                for part in PARTS + GLUE_PARTS:
                    m["textures"][part] = f"antcolonies:block/tree_hole/{look}/{part}"
                path = models / f"cavity_beehive_{wood}_hole_{stage}_{half}.json"
                path.write_text(json.dumps(m, indent=1) + "\n", encoding="utf-8")
        written.append(models / f"cavity_beehive_{wood}_hole_*.json")
        states = ASSETS / f"blockstates/cavity_beehive_{wood}.json"
        variants = json.loads(states.read_text(encoding="utf-8"))["variants"]
        closed = 0
        for key, v in variants.items():
            when = dict(kv.split("=") for kv in key.split(","))
            if when["opened"] == "false":
                v["model"] = f"antcolonies:block/cavity_beehive_{wood}_hole_{when['stage']}_{when['half']}"
                closed += 1
        if closed != 4 * 2 * len(HIVE_STAGES):
            raise SystemExit(f"{states.name}: {closed} closed lines, not {4 * 2 * len(HIVE_STAGES)}")
        states.write_text(json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf-8")
        written.append(states)
        item = ASSETS / f"models/item/cavity_beehive_{wood}.json"
        item.write_text(json.dumps({"parent": f"antcolonies:block/cavity_beehive_{wood}_hole_stage_6_upper"}, indent=2) + "\n",
                        encoding="utf-8")
        written.append(item)
    slots = hole_slots(HIVE_DOOR)
    HOLE_SLOTS.write_text(json.dumps(slots, indent=1) + "\n", encoding="utf-8")
    written.append(HOLE_SLOTS)
    print("hive in a hole, bees a stage:", {k: len(v["slots"]) for k, v in slots["stages"].items()})
    return written


if __name__ == "__main__":
    if sys.argv[1:] == ["game"]:
        game()
    else:
        main()
