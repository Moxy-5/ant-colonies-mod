"""A stone on the savanna with a crack under it for the armored ground cricket to spend the day in, as the game would draw
it, for the user's look before any rock is built (docs/plans/stones-and-boulders.md; 2026-12-05, the user: "measure the
cricket and see how seamless we can make a small crack for it to fit under the rock").

    python tools/stone_crack_preview.py        writes references/stone_crack_preview.html

The cricket is measured here from the game's own model and clips (tools/anim_lab.py: every part of it, at every 0.05 s
of each clip, at the game's drawn scale), so the page's numbers are the model's, not a guess. The page shows a patch
of Minecraft's own grass (the savanna's grass colour) with a stone on it (1 px voxels, Minecraft's granite or andesite
texture), the crack either scooped into the soil under the stone's edge (the plan's pick) or cut into the stone's own
underside, at 2.5, 3 or 4 px, with the game's cricket inside it at its smallest, usual or biggest size, its box (what
Minecraft's physics sees) on request, cut open, the stone lifted.
"""
import base64
import json
import math
import sys
import zipfile
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))

import anim_lab as lab  # noqa: E402
import burrow_viewer  # noqa: E402
import viewer_page  # noqa: E402

ROOT = TOOLS.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
VANILLA = ["grass_block_top", "grass_block_side", "grass_block_side_overlay", "dirt", "coarse_dirt", "granite",
           "andesite"]
CRICKET = "armored_ground_cricket"
PX = 0.160 / 16          # blocks per model unit: ArmoredGroundCricketEntity.MODEL_SCALE / 16
BOX = (0.32, 0.20)       # its box at size 1, SavannaEntities (wide, tall)
SIZES = (0.9, 1.0, 1.1)  # data/antcolonies/animal_life/armored_ground_cricket.json "size"


def _uri(data):
    return "data:image/png;base64," + base64.b64encode(data).decode()


def measure():
    """The cricket's reach at size 1 (blocks): its whole model at rest, the highest any part gets in each clip it plays
    in the open, its back (body and abdomen only), across its legs and its length with its antennae."""
    m = lab.Model(CRICKET)
    clips = lab.load_clips(CRICKET, m)

    def top_of(posed, body_only=False):
        return max(p[1] for bone, cs, _ in posed for p in cs
                   if not body_only or (m.leg_of(bone) is None and not m.is_antenna(bone)))

    rest = m.posed({})
    xs = [p[0] for _, cs, _ in rest for p in cs]
    zs = [p[2] for _, cs, _ in rest for p in cs]
    out = {"rest": top_of(rest) * PX, "back": top_of(rest, True) * PX,
           "wide": (max(xs) - min(xs)) * PX, "long": (max(zs) - min(zs)) * PX, "clips": {}}
    for name in ("idle", "walk", "walk_fast", "graze_chomp", "threat_hunker"):
        c = clips[name]
        n = int(c.length / 0.05) + 1
        out["clips"][name] = max(top_of(m.posed(c.pose(i * 0.05))) for i in range(n)) * PX
    return {k: (round(v, 4) if isinstance(v, float) else {a: round(b, 4) for a, b in v.items()}) for k, v in out.items()}


def stone():
    """The stone's columns [x, z, top] in pixels of its block (bottom at the ground): a flattish, rounded, lumpy stone
    about 15 by 13 px and 6 tall, a little higher at the back, its +z edge (the crack's side) at z 13 (its last row 12)."""
    cols = []
    cx, cz, rx, rz, h = 8.0, 6.6, 7.4, 6.5, 6.0
    for x in range(16):
        for z in range(16):
            dx, dz = (x + 0.5 - cx) / rx, (z + 0.5 - cz) / rz
            a = math.atan2(dz, dx)
            r = 1 + 0.06 * math.sin(3 * a + 0.7) + 0.04 * math.sin(5 * a + 2.1)
            e = (dx * dx + dz * dz) / (r * r)
            if e >= 1 or z > 12:
                continue
            top = h * (1 - e) ** 0.30 * (1 + 0.04 * math.sin(x * 1.7 + z * 0.9)) * (1 + 0.12 * (cz - z - 0.5) / rz)
            cols.append([x, z, max(1, round(top))])
    return cols


def look(name):
    geo = json.loads((ASSETS / f"geo/entity/{name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    d = geo["description"]
    return {"bones": geo["bones"], "texture": _uri((ASSETS / f"textures/entity/{name}.png").read_bytes()),
            "w": d["texture_width"], "h": d["texture_height"]}


def main():
    tex = {}
    with zipfile.ZipFile(burrow_viewer.game_jar()) as jar:
        for name in VANILLA:
            tex[name] = _uri(jar.read(f"assets/minecraft/textures/block/{name}.png"))
    raw = json.loads((ASSETS / f"animations/entity/{CRICKET}.animation.json").read_text(encoding="utf-8"))
    size = measure()
    print("cricket at size 1 (blocks):", json.dumps(size))
    data = {
        "tex": tex,
        "cricket": {"look": look(CRICKET), "scale": 0.160, "clips": {k: raw["animations"][k] for k in ("idle",)}},
        "size": size, "box": BOX, "sizes": SIZES,
        "stone": stone(),
    }
    viewer_page.build("stone_crack.template.html", data, ROOT / "references/stone_crack_preview.html")


if __name__ == "__main__":
    main()
