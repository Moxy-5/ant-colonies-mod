"""The martial eagle's nest as the round woven basket, made from Neon's first approved viewer (2026-11-30).

PUT ASIDE (2026-11-30 evening): the game's nest is now Neon's 32-step nest built stick by stick, written by Neon's
tools/eagle_nest_and_branches_export.js (eagle_eyrie_build_1..32.json, its stage files the milestones 6, 15, 28, 32).
This script now writes the basket to references/eagle_nest/basket_models/, never over the game's files, in case the
basket is wanted back (its pieces would then be split into 32 loads).

Neon's viewer (eagle_nest_and_branches_v2_viewer.html, "Cozy Eagle Eyrie", stages 0 to 3) builds the nest in code: a round
woven basket of short sticks laid round rings (each one a chord, at any angle), a golden dry-grass cup, down feathers and
green sprigs. The game's first block models came from a separate quick exporter that drew a solid core box and long
logs instead, so in the game the nest looked nothing like the viewer (the user, 2026-11-30: "completely broken"). This
script is the viewer's nest builder ported line for line (the same random numbers, mulberry32(4219), drawn in the same
order, so it is the same nest), then each piece turned into a Minecraft block-model element:

  * a stick (a 4-sided bar, as the viewer draws it) becomes a box along its length, turned about the upright to the
    nearest 22.5 degrees (the only turns block models allow); its small up or down slant is dropped (one turn per
    element). A turned box's unturned corners must lie within -16 to 32 px, so the turn's pivot is moved out (a turn
    about another point is the same turn plus a slide) until the unturned box fits; the drawn stick lands where the
    viewer has it.
  * a leaf card (sprigs, down feathers) becomes a flat card lying level at its height, turned the same way.
  * a box (the old nest's white streaks, the straw tuft in the cup's middle) stays a box.

Heights: the viewer's y 0 is the nest block's bottom (the top of the fork's wood). Each stage is slid up or down so
its cup's floor (the straw pad's top, or for the unlined stages 0 and 1 the floor sticks' top) is the block's FLOOR
(EagleNestBlock.FLOOR: 3, 10, 12, 16 px), where the eagle stands, the chick sits and the egg lies; the viewer's floors
are within 0.2 px of those but for stage 1 (2 px lower) and stage 3 (3.9 px higher, its cup above the block).
Stages 0 and 1 get a few floor sticks across their middle (my pick): in the viewer the fork's round wood fills their
open middle, in the game the fork is a flat block top.

    python tools/eagle_eyrie_model.py          writes references/eagle_nest/basket_models/eagle_eyrie_stage_{0..3}.json
    python tools/eagle_eyrie_model.py --check  only says how many elements and how far the nest reaches
"""
import json
import math
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "references/eagle_nest/basket_models"
FLOOR_PX = [3.0, 10.0, 12.0, 16.0]          # EagleNestBlock.FLOOR, unchanged
LO, HI = -16.0, 32.0                        # a block element's corners must lie in these (px)

# the viewer's tiles -> the game's textures (the model's texture keys)
TEX = {
    "BARK_DARK": "bark_dark", "BARK_WARM": "bark_warm", "BARK_SILVER": "silver", "BARK_PEEL": "peel",
    "WOOD_END": "end", "STRAW_WARM": "straw_warm", "STRAW_DEEP": "straw_deep", "DOWN_FEATHER": "down",
    "LEAF_FRESH": "leaf", "LEAF_MID": "leaf", "MUTE_WHITE": "down",
}
TEXTURES = {
    "particle": "antcolonies:block/eyrie_bark_warm",
    "bark_dark": "antcolonies:block/eyrie_bark_dark",
    "bark_warm": "antcolonies:block/eyrie_bark_warm",
    "silver": "antcolonies:block/fallen_branch_bark_0",
    "peel": "antcolonies:block/fallen_branch_bark_1",
    "end": "antcolonies:block/fallen_branch_end",
    "straw_warm": "antcolonies:block/eyrie_straw_warm",
    "straw_deep": "antcolonies:block/eyrie_straw_deep",
    "down": "antcolonies:block/eyrie_down_feather",
    "leaf": "antcolonies:block/eyrie_leaf_fresh",
}

M32 = 0xFFFFFFFF


def mulberry32(seed):
    """The viewer's random numbers (JavaScript's mulberry32), bit for bit."""
    a = seed & M32

    def r():
        nonlocal a
        a = (a + 0x6D2B79F5) & M32
        t = ((a ^ (a >> 15)) * (1 | a)) & M32
        t = ((t + (((t ^ (t >> 7)) * (61 | t)) & M32)) & M32) ^ t
        return ((t ^ (t >> 14)) & M32) / 4294967296.0
    return r


def lerp(a, b, t):
    return a + (b - a) * t


def clamp(v, lo, hi):
    return max(lo, min(hi, v))


def viewer_nest(stage):
    """The viewer's buildCozyNestScene part 2 (the eyrie), stage 0 to 3: its sticks, cards and boxes, in blocks."""
    r = mulberry32(4219)
    sticks, cards, boxes = [], [], []

    def stick(p0, p1, r0, r1, tile, end=None):
        sticks.append((p0, p1, r0, r1, tile, end or tile))

    nestBaseY = -0.22
    nestTopY = [0.34, 0.72, 1.04, 1.54][stage]
    outerRTop = [0.98, 1.18, 1.32, 1.48][stage]
    innerRCup = 0.60 if stage <= 1 else 0.76 if stage == 2 else 0.82
    cupFloorY = [0.14, 0.44, 0.68, 1.18][stage]
    stickLayers = [5, 11, 17, 24][stage]

    # A) the woven base rings
    if stage >= 1:
        rings = [0, 4, 7, 10][stage]
        for i in range(rings):
            f = i / max(1, rings - 1)
            y = lerp(nestBaseY + 0.06, cupFloorY + 0.04, f)
            rad = lerp(outerRTop * 0.44, outerRTop * 0.86, f ** 0.65)
            segs = 10
            for s in range(segs):
                a0 = (s / segs) * math.pi * 2 + i * 0.31
                a1 = ((s + 1.35) / segs) * math.pi * 2 + i * 0.31
                tile = "BARK_SILVER" if (stage == 3 and f < 0.5) else ("BARK_DARK" if s % 2 == 0 else "BARK_WARM")
                stick((math.cos(a0) * rad, y, math.sin(a0) * rad), (math.cos(a1) * rad, y + 0.03, math.sin(a1) * rad),
                      0.11, 0.10, tile)

    # B) the braided basket
    for layer in range(stickLayers):
        f = layer / max(1, stickLayers - 1)
        y = lerp(nestBaseY, nestTopY, f)
        lipRound = (1.0 - (f - 0.82) * 0.45) if f > 0.82 else 1.0
        ringR = lerp(outerRTop * 0.46, outerRTop * 0.96, f ** 0.58) * lipRound
        count = 6 if stage == 0 else int(math.floor(lerp(9, 16, f) + 0.5))
        for k in range(count):
            ang = (k / count) * math.pi * 2 + layer * 0.41 + (r() - 0.5) * 0.25
            chordHalf = ringR * ((0.48 + r() * 0.28) if f > 0.7 else (0.62 + r() * 0.34))
            radial = lerp(innerRCup * 0.92, ringR, (0.55 + r() * 0.45) if f > 0.72 else (0.35 + r() * 0.65))
            cx, cz = math.cos(ang) * radial, math.sin(ang) * radial
            tx, tz = -math.sin(ang), math.cos(ang)
            tiltY = (r() - 0.5) * (0.10 if f > 0.75 else 0.18)
            p0 = (cx - tx * chordHalf, y - tiltY, cz - tz * chordHalf)
            p1 = (cx + tx * chordHalf, y + tiltY, cz + tz * chordHalf)
            thick = lerp(0.072, 0.044, f) * (0.85 + r() * 0.35)
            if stage == 3 and f < 0.52:
                tile = "BARK_SILVER" if r() < 0.65 else "BARK_PEEL"
            else:
                tile = "BARK_DARK" if r() < 0.44 else ("BARK_WARM" if r() < 0.82 else "BARK_SILVER")
            r()                                                          # its shade (the game shades by face)
            stick(p0, p1, thick, thick * 0.78, tile, "WOOD_END")
            if 0.30 < f < 0.78 and r() < 0.22:                           # a twig jutting off the wall
                fs = tuple(lerp(p0[i], p1[i], 0.72) for i in range(3))
                fa = ang + (0.45 if r() < 0.5 else -0.45)
                fe = (fs[0] + math.cos(fa) * 0.30, fs[1] + 0.05 + r() * 0.08, fs[2] + math.sin(fa) * 0.30)
                stick(fs, fe, thick * 0.62, thick * 0.28, tile, "WOOD_END")

    # C) the old nest's chalky white streaks
    if stage == 3:
        for m in range(7):
            ma = r() * math.pi * 2
            mr = outerRTop * 0.92
            mx, mz = math.cos(ma) * mr, math.sin(ma) * mr
            my = nestTopY - 0.18 - r() * 0.52
            boxes.append(((mx - 0.06, my - 0.22, mz - 0.06), (mx + 0.06, my, mz + 0.06), "MUTE_WHITE"))

    # D) the lining: grass rings, the straw pad, down feathers, green sprigs
    pad_top = None
    if stage >= 2:
        for gr in range(4):
            gf = gr / 3
            rad = lerp(0.16, innerRCup * 0.96, gf)
            y = cupFloorY + gf ** 1.7 * (nestTopY - cupFloorY - 0.06)
            segs = max(8, int(math.floor(rad * 18 + 0.5)))
            for s in range(segs):
                a0 = (s / segs) * math.pi * 2 + gr * 0.4
                a1 = ((s + 1.5) / segs) * math.pi * 2 + gr * 0.4
                stick((math.cos(a0) * rad, y, math.sin(a0) * rad),
                      (math.cos(a1) * rad, y + (r() - 0.5) * 0.03, math.sin(a1) * rad),
                      0.055, 0.048, "STRAW_DEEP" if (s + gr) % 3 == 0 else "STRAW_WARM")
        for k in range(14):
            a = (k / 14) * math.pi * 2 + r() * 0.25
            rad = innerRCup * 0.62
            stick((math.cos(a) * rad, cupFloorY + 0.01, math.sin(a) * rad),
                  (math.cos(a + 2.5) * rad, cupFloorY + 0.03, math.sin(a + 2.5) * rad),
                  0.048, 0.042, "STRAW_WARM" if k % 2 == 0 else "STRAW_DEEP")
        pad_top = cupFloorY + 0.02 + half_side(0.048, 0.042)
        # my pick: a tuft of straw in the pad's very middle, where its sticks leave a hole (the viewer's fork wood shows
        # through it there; in the game it was a dark spot down to the block under the nest)
        boxes.append(((-0.16, pad_top - 0.07, -0.16), (0.16, pad_top - 0.012, 0.16), "STRAW_DEEP"))
        for df in range(9):
            da = (df / 9) * math.pi * 2 + r() * 0.4
            dr = lerp(0.22, innerRCup * 0.72, r())
            dy = cupFloorY + 0.05 + (dr / innerRCup) ** 1.8 * 0.14
            cards.append(((math.cos(da) * dr, dy, math.sin(da) * dr), (math.cos(da + 1.2), 0.15, math.sin(da + 1.2)),
                          0.13, 0.24, "DOWN_FEATHER"))
        sprigs = 34 if stage == 3 else 28
        for s in range(sprigs):
            a = (s / sprigs) * math.pi * 2 + (r() - 0.5) * 0.25
            dist = lerp(innerRCup * 0.68, innerRCup * 1.18, r())
            yOff = lerp(0.08, nestTopY - cupFloorY + 0.04, clamp((dist - innerRCup * 0.65) / (innerRCup * 0.52), 0, 1))
            pos = (math.cos(a) * dist, cupFloorY + yOff, math.sin(a) * dist)
            d = (math.cos(a + 0.55), 0.18 + r() * 0.15, math.sin(a + 0.55))
            w = 0.34 + r() * 0.16
            ln = 0.46 + r() * 0.20
            cards.append((pos, d, w, ln, "LEAF_FRESH" if r() < 0.75 else "LEAF_MID"))
    else:
        # my pick: the unlined stages' floor sticks across the open middle (the viewer's round fork wood fills it)
        f2 = mulberry32(4220)
        n = 9 if stage == 0 else 14
        rad = innerRCup * 0.62
        for k in range(n):
            a = (k / n) * math.pi * 2 + f2() * 0.25
            stick((math.cos(a) * rad, cupFloorY + 0.01, math.sin(a) * rad),
                  (math.cos(a + 2.5) * rad, cupFloorY + 0.03, math.sin(a + 2.5) * rad),
                  0.07, 0.06, "BARK_DARK" if k % 3 == 0 else "BARK_WARM", "WOOD_END")
        pad_top = cupFloorY + 0.02 + half_side(0.07, 0.06)
    return sticks, cards, boxes, pad_top


def half_side(r0, r1):
    """Half the side of the viewer's square stick (its corners at 1.28 r on the diagonals) for these end radii."""
    return 1.28 * math.cos(math.pi / 4) * (r0 + r1) / 2


# the eight ways a block element can lie (mod 180 degrees): heading in degrees -> (its own axis, turn about y)
# a box along x turned by t about y points to heading -t (Minecraft turns right-handed about +y); along z: 90 - t
WAYS = {0: ("x", 0.0), 22.5: ("x", -22.5), 45: ("x", -45.0), 67.5: ("z", 22.5), 90: ("z", 0.0),
        112.5: ("z", -22.5), 135: ("x", 45.0), 157.5: ("x", 22.5)}


def snap(heading_deg):
    h = heading_deg % 180.0
    best = min(WAYS, key=lambda w: min(abs(h - w), 180 - abs(h - w)))
    return WAYS[best]


def turn_xz(x, z, t_deg):
    t = math.radians(t_deg)
    return x * math.cos(t) + z * math.sin(t), -x * math.sin(t) + z * math.cos(t)


class Model:
    def __init__(self, dy_px):
        self.dy = dy_px
        self.elements = []
        self.clipped = 0
        self.lo = [1e9] * 3
        self.hi = [-1e9] * 3

    def px(self, p):
        """Viewer blocks (the nest's middle at 0, 0) -> block-model px (the block's middle at 8, 8)."""
        return (8.0 + p[0] * 16.0, p[1] * 16.0 + self.dy, 8.0 + p[2] * 16.0)

    def reach(self, pts):
        for p in pts:
            for i in range(3):
                self.lo[i] = min(self.lo[i], p[i])
                self.hi[i] = max(self.hi[i], p[i])

    def bar(self, center, length, half_w, half_h, heading_deg, faces):
        """A box `length` long round `center` (px) lying along heading_deg (0 = +x, 90 = +z), half_w across, half_h up."""
        axis, t = snap(heading_deg)
        cx, cy, cz = center
        ex, ez = (length / 2, half_w) if axis == "x" else (half_w, length / 2)
        if t == 0.0:
            # unturned: it must fit as it is; a stick too long is cut at the edge (rare: only near the rim's sides)
            x0, x1 = max(LO, cx - ex), min(HI, cx + ex)
            z0, z1 = max(LO, cz - ez), min(HI, cz + ez)
            if (x1 - x0) < (2 * ex - 1e-6) or (z1 - z0) < (2 * ez - 1e-6):
                self.clipped += 1
            el = {"from": [x0, cy - half_h, z0], "to": [x1, cy + half_h, z1]}
            corners = [(x0, z0), (x1, z0), (x0, z1), (x1, z1)]
        else:
            # where the unturned box sits: its own place if it fits, else pulled in until it does; the pivot O is the
            # point the turn about which carries the unturned middle u onto the wanted middle c: c = O + R(u - O)
            ux = clamp(cx, LO + ex, HI - ex)
            uz = clamp(cz, LO + ez, HI - ez)
            if (ux, uz) == (cx, cz):
                ox, oz = cx, cz
            else:
                # (I - R) O = c - R u  (R: the turn about y by t, on x, z)
                rux, ruz = turn_xz(ux, uz, t)
                bx, bz = cx - rux, cz - ruz
                tr = math.radians(t)
                c, s = math.cos(tr), math.sin(tr)
                # I - R = [[1 - c, -s], [s, 1 - c]]
                a11, a12, a21, a22 = 1 - c, -s, s, 1 - c
                det = a11 * a22 - a12 * a21
                ox = (bx * a22 - a12 * bz) / det
                oz = (a11 * bz - a21 * bx) / det
            x0, x1, z0, z1 = ux - ex, ux + ex, uz - ez, uz + ez
            el = {"from": [x0, cy - half_h, z0], "to": [x1, cy + half_h, z1],
                  "rotation": {"angle": t, "axis": "y", "origin": [ox, cy, oz]}}
            corners = []
            for (px_, pz_) in [(x0, z0), (x1, z0), (x0, z1), (x1, z1)]:
                rx, rz = turn_xz(px_ - ox, pz_ - oz, t)
                corners.append((ox + rx, oz + rz))
        self.reach([(x, cy - half_h, z) for x, z in corners] + [(x, cy + half_h, z) for x, z in corners])
        el["faces"] = faces(axis, el)
        self.elements.append(el)

    def stick(self, p0, p1, r0, r1, tile, end):
        a, b = self.px(p0), self.px(p1)
        dx, dz = b[0] - a[0], b[2] - a[2]
        length = math.sqrt(dx * dx + (b[1] - a[1]) ** 2 + dz * dz)
        if length < 0.05:
            return
        hs = half_side(r0, r1) * 16.0
        heading = math.degrees(math.atan2(dz, dx))
        center = ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2)
        side, cap = TEX[tile], TEX[end]

        def faces(axis, el):
            f, t = el["from"], el["to"]
            n = len(self.elements)
            ln = min(16.0, (t[0] - f[0]) if axis == "x" else (t[2] - f[2]))
            across = max(1.0, min(16.0, 2 * hs))
            u0 = round((n * 5.3) % max(0.01, 16.0 - ln), 2)        # a different bit of the bark on each stick
            v0 = round((n * 3.7) % max(0.01, 16.0 - across), 2)
            grain = [u0, v0, u0 + ln, v0 + across]                 # the bark's streaks run along u: along the stick
            ring = [2, 2, 14, 14]
            if axis == "x":
                return {"north": {"uv": grain, "texture": "#" + side}, "south": {"uv": grain, "texture": "#" + side},
                        "up": {"uv": grain, "texture": "#" + side}, "down": {"uv": grain, "texture": "#" + side},
                        "east": {"uv": ring, "texture": "#" + cap}, "west": {"uv": ring, "texture": "#" + cap}}
            # along z: the east and west faces' u runs along z already; up and down need the texture turned
            return {"east": {"uv": grain, "texture": "#" + side}, "west": {"uv": grain, "texture": "#" + side},
                    "up": {"uv": grain, "texture": "#" + side, "rotation": 90},
                    "down": {"uv": grain, "texture": "#" + side, "rotation": 90},
                    "north": {"uv": ring, "texture": "#" + cap}, "south": {"uv": ring, "texture": "#" + cap}}
        self.bar(center, length, hs, hs, heading, faces)

    def card(self, center, d, w, ln, tile):
        c = self.px(center)
        heading = math.degrees(math.atan2(d[2], d[0]))
        key = "#" + TEX[tile]

        def faces(axis, el):
            uv = [0, 0, 16, 16]
            rot = {} if axis == "x" else {"rotation": 90}
            return {"up": dict(uv=uv, texture=key, **rot), "down": dict(uv=uv, texture=key, **rot)}
        self.bar(c, ln * 16.0, w * 8.0, 0.0, heading, faces)

    def box(self, lo, hi, tile):
        a, b = self.px(lo), self.px(hi)
        key = "#" + TEX[tile]
        uv = [6, 4, 8, 8] if tile == "MUTE_WHITE" else [3, 3, 13, 13]
        el = {"from": [a[0], a[1], a[2]], "to": [b[0], b[1], b[2]],
              "faces": {f: {"uv": uv, "texture": key} for f in ("north", "south", "east", "west", "up", "down")}}
        self.reach([a, b])
        self.elements.append(el)


def build(stage):
    sticks, cards, boxes, pad_top = viewer_nest(stage)
    dy = FLOOR_PX[stage] - pad_top * 16.0
    m = Model(dy)
    for s in sticks:
        m.stick(*s)
    for c in cards:
        m.card(*c)
    for b in boxes:
        m.box(*b)
    return m


def tidy(v):
    if isinstance(v, float):
        v = round(v, 3)
        return int(v) if v == int(v) else v
    if isinstance(v, list):
        return [tidy(x) for x in v]
    if isinstance(v, dict):
        return {k: tidy(x) for k, x in v.items()}
    return v


def write(stage, m):
    body = {"parent": "minecraft:block/block", "ambientocclusion": False, "render_type": "minecraft:cutout",
            "textures": TEXTURES}
    head = json.dumps(body, indent=2)[:-2]
    els = ",\n    ".join(json.dumps(tidy(e), separators=(",", ":")) for e in m.elements)
    text = (head + ',\n  "_comment": "Made by tools/eagle_eyrie_model.py from Neon\'s nest viewer; do not edit by hand.",\n'
            + '  "elements": [\n    ' + els + "\n  ]\n}\n")
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"eagle_eyrie_stage_{stage}.json").write_text(text, encoding="utf-8")


def main():
    check = "--check" in sys.argv
    for stage in range(4):
        m = build(stage)
        bad = [e for e in m.elements for p in (e["from"], e["to"]) if min(p) < LO - 1e-6 or max(p) > HI + 1e-6]
        print(f"stage {stage}: {len(m.elements)} elements, slid {m.dy:+.2f} px, "
              f"reach x {m.lo[0]:.1f}..{m.hi[0]:.1f} y {m.lo[1]:.1f}..{m.hi[1]:.1f} z {m.lo[2]:.1f}..{m.hi[2]:.1f} px, "
              f"{m.clipped} cut at the edge, {len(bad)} out of bounds")
        if bad:
            raise SystemExit("an element is out of a block model's bounds")
        if not check:
            write(stage, m)


if __name__ == "__main__":
    main()
