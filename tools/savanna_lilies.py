"""Savanna Lilies V2.1 — From-scratch 3D sculpted Impala Lily (Lush Desert-Rose Jewel Shrub)
and Scarlet River Lily / Crimson Flag (Hesperantha coccinea) model & texture generator.

Built 100% from scratch in neon-studio for drop-in compatibility with Minecraft 1.21.1
NeoForge composite block models (`neoforge:composite`, `cutout_mipped`), `LilyShape`,
`ImpalaLilyBlock`, `RiverLilyBlock`, and `LilyModelsTest`.

V2.1 Upgrades (User feedback: River Lily = perfect, fix small clips; Impala flower = great,
remove clunky baobab wood, eliminate all flower-to-flower clipping, make it POP in the savanna!):
  - Impala Lily redesigned as a Lush Desert-Rose Jewel Shrub (0.76-1.15b tall):
    sleek curved warm olive-bronze stems rising from a neat, subtle root crown (zero boxy
    baobab wood!), rich glossy dark-emerald 3D spoon-leaf collars framing EVERY bloom cluster
    like a jeweler's cushion, and mathematically zero-clipping spaced 3D white-and-crimson stars!
  - Hard 3D Spatial Clearance Guard on BOTH species:
      * Impala Lily: every bloom center separated by >= 5.10 px (zero petal-to-petal slicing!)
        and lifted cleanly above its emerald leaf collar (zero leaf-to-petal piercing!).
      * River Lily: every bloom center separated by >= 4.15 px across all spikes AND sword
        blades cleanly clearing every open scarlet chalice!
  - Automated zero-clip audit built directly into `counts`!

Usage:
    python tools/savanna_lilies.py counts        # verify sizes, faces, legality & ZERO clips
    python tools/savanna_lilies.py pack <json>   # export packed viewer data + base64 PNGs
    python tools/savanna_lilies.py game          # export all Minecraft block/item/data files
"""
from __future__ import annotations

import base64
import io
import json
import math
import random
import shutil
import sys
from pathlib import Path
from typing import Dict, List, Optional, Tuple

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "savanna/src/main/resources/assets/antcolonies"
DATA = ROOT / "savanna/src/main/resources/data/antcolonies"

PART_STEP = 6.0
GRID = 4
SS = 4
NEED = 7
LEGAL_ANGLES = (-45.0, -22.5, 0.0, 22.5, 45.0)
FACES = ("north", "south", "east", "west", "up", "down")

CORNERS = {
    "north": ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)),
    "south": ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)),
    "west":  ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)),
    "east":  ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)),
    "up":    ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)),
    "down":  ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)),
}
FACE_OF = {
    (1, 0, 0): "east", (-1, 0, 0): "west",
    (0, 1, 0): "up", (0, -1, 0): "down",
    (0, 0, 1): "south", (0, 0, -1): "north",
}

STAGES = {
    "river": ["leafy", "buds", "early", "full", "late", "seed"],
    "impala": ["leafy", "buds", "flowering", "pods"],
}
SIZES = {
    "river": ["grown", "young", "sprout"],
    "impala": ["grown", "young", "seedling"],
}
BUDGET = {"river": 320, "impala": 600}

# 5 Lush Desert-Rose Jewel Shrub forms (sleek curving stems, rich emerald collars, zero boxy baobab wood!)
IMPALA_FORMS = [
    dict(name="Jewel Crown",    seed=101, style="crown"),
    dict(name="Twin Bouquet",   seed=202, style="twin"),
    dict(name="Low Cushion",    seed=303, style="cushion"),
    dict(name="Sculpted Arch",  seed=404, style="arch"),
    dict(name="Sun-Leaning",    seed=505, style="leaning"),
]
# 5 Scarlet River Lily forms (kept identical to user-approved V2 silhouette, tuned for 0 clipping!)
RIVER_FORMS = [
    dict(name="Fountain",     seed=17, tufts=[0.0],       blades=12, spikes=3, tall=(15.5, 18.2), lean=0.45, side=0.0),
    dict(name="Tall Upright", seed=29, tufts=[0.0],       blades=11, spikes=3, tall=(17.5, 20.0), lean=0.15, side=0.0),
    dict(name="Spreading",    seed=43, tufts=[0.0],       blades=13, spikes=3, tall=(15.0, 16.8), lean=0.85, side=0.0),
    dict(name="Bank-Leaning", seed=61, tufts=[-1.8],      blades=12, spikes=3, tall=(15.5, 18.0), lean=0.90, side=58.0),
    dict(name="Twin Rhizome", seed=79, tufts=[-2.4, 2.4], blades=7,  spikes=3, tall=(15.2, 17.8), lean=0.45, side=0.0),
]
FORMS = {"impala": IMPALA_FORMS, "river": RIVER_FORMS}


# ---- Math helpers ----
def clamp(v: float, a: float = 0.0, b: float = 1.0) -> float:
    return a if v < a else b if v > b else v


def smooth(e0: float, e1: float, x: float) -> float:
    t = clamp((x - e0) / (e1 - e0))
    return t * t * (3.0 - 2.0 * t)


def rgb(h: str) -> Tuple[int, int, int]:
    return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16))


def mix(c1, c2, t: float):
    t = clamp(t)
    return (c1[0] + (c2[0] - c1[0]) * t, c1[1] + (c2[1] - c1[1]) * t, c1[2] + (c2[2] - c1[2]) * t)


def dim(c, k: float):
    return (clamp(c[0] * k, 0, 255), clamp(c[1] * k, 0, 255), clamp(c[2] * k, 0, 255))


def add(a, b):
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])


def sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def mul(a, k: float):
    return (a[0] * k, a[1] * k, a[2] * k)


def dot(a, b) -> float:
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def neg(a):
    return (-a[0], -a[1], -a[2])


def norm(a) -> float:
    return math.sqrt(dot(a, a))


def dist3(a, b) -> float:
    return norm(sub(a, b))


def unit(a):
    n = norm(a)
    return (a[0] / n, a[1] / n, a[2] / n) if n > 1e-9 else (0.0, 1.0, 0.0)


def heading_vec(deg: float):
    r = math.radians(deg)
    return (math.cos(r), 0.0, math.sin(r))


def turn_vec(v, axis: str, deg: float):
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    x, y, z = v
    if axis == "x":
        return (x, y * c - z * s, y * s + z * c)
    if axis == "y":
        return (x * c + z * s, y, -x * s + z * c)
    return (x * c - y * s, x * s + y * c, z)


def turned(p, rot):
    if not rot:
        return p
    axis, deg, o = rot
    return add(o, turn_vec(sub(p, o), axis, deg))


def in_part(p, part_deg: float):
    return turn_vec(p, "y", part_deg) if abs(part_deg) > 1e-6 else p


def quant_part(deg: float) -> float:
    q = round((deg % 360.0) / PART_STEP) * PART_STEP
    return 0.0 if abs(q - 360.0) < 1e-6 else round(q, 4)


def snap_angle(deg: float) -> float:
    return min(LEGAL_ANGLES, key=lambda a: abs(a - deg))


def r3(v):
    return [round(float(x), 3) for x in v]


def r4(x: float) -> float:
    return round(float(x), 4)


# ---- Palette (Rich Dark-Emerald Cushion + Blazing Snow-White & Electric Crimson!) ----
PAL = {k: rgb(v) for k, v in {
    # Impala Lily (Lush Desert-Rose Jewel Shrub)
    "a_white":      "#ffffff",
    "a_snow":       "#fff8fb",
    "a_pearl":      "#ffe8f0",
    "a_blush":      "#ffbfd4",
    "a_magenta":    "#e8125c",
    "a_crimson":    "#c90042",
    "a_ruby":       "#96002f",
    "a_throat":     "#4d0720",
    "a_stripe":     "#b80a3d",
    "a_cream_back": "#fff2f6",
    "a_rib_back":   "#d42258",
    "a_tube_base":  "#a81c48",
    "a_tube_mid":   "#dc3568",
    "a_tube_lip":   "#f57a9e",
    "a_calyx":      "#5a7042",
    "a_calyx_dark": "#3f532e",
    "a_bud_tip":    "#e00a48",
    "a_bud_dark":   "#780526",
    "a_bud_mid":    "#b00839",
    # Drylands Option A (2026-12-13): sun-baked arid sage-olive leaves (replacing woodland emerald!)
    "a_leaf_dark":  "#3f532e",
    "a_leaf_mid":   "#5a7042",
    "a_leaf_hi":    "#7b935e",
    "a_leaf_rib":   "#b0c48b",
    "a_leaf_under": "#4e6138",
    "a_fade":       "#d99aa8",
    "a_fade_edge":  "#9e2444",
    "a_fade_brown": "#8c5c4a",

    # River Lily (Hesperantha coccinea — User-Approved!)
    "r_glow":       "#ff732e",
    "r_vermilion":  "#ff3e1a",
    "r_scarlet":    "#eb1e1a",
    "r_crimson":    "#bd0e17",
    "r_deep":       "#850710",
    "r_vein":       "#a10b14",
    "r_back":       "#c4161c",
    "r_back_hi":    "#e33624",
    "r_eye_gold":   "#ffd238",
    "r_eye_amber":  "#ff981a",
    "r_anther":     "#ffe859",
    "r_style":      "#fff7eb",
    "r_filament":   "#ff7b47",
    "r_spathe":     "#4c822a",
    "r_spathe_tip": "#82582c",
    "r_spathe_dk":  "#2f571b",
    "r_dead":       "#63111c",
    "r_dead_br":    "#6e4026",
    "r_cap_hi":     "#8ec44d",
    "r_cap_mid":    "#629934",
    "r_cap_dk":     "#3e6b21",
    "l_sheath":     "#dce8a7",
    "l_bright":     "#7ec244",
    "l_mid":        "#468f2c",
    "l_deep":       "#2b611d",
    "l_rib":        "#a6de66",
    "l_dry_hi":     "#d4ba77",
    "l_dry_dk":     "#96783f",
}.items()}

TILES = {
    # Drylands Option A (2026-12-13): sleek silver-taupe desert-rose succulent stems & bottle caudex
    "bark":   ("#b5aca0", "#cfc7bc", "#877e73", "#ded7ce"),
    "caudex": ("#a69d91", "#c4bcb0", "#7d7469", "#d4ccc0"),
    # Smooth burgundy-plum twin horn pods
    "pod":    ("#852f35", "#9c3e42", "#692128", "#b35552"),
    # Impala trumpet tube texture
    "a_tube": ("#d42c5e", "#e84a78", "#a81842", "#f57298"),
    # River lily emerald spike stem
    "r_stem": ("#468529", "#599935", "#34691e", "#6eb045"),
    # River lily short scarlet tube
    "r_tube": ("#cf191c", "#eb3223", "#9c0d14", "#598a2e"),
}


# ---- Supersampled Crisp Pixel-Art Canvas ----
class Canvas:
    def __init__(self, w: int, h: int):
        self.w, self.h = w, h
        self.px = [[None] * (w * SS) for _ in range(h * SS)]

    def paint(self, fn, box=None):
        x0, y0, x1, y1 = box or (0, 0, self.w, self.h)
        i0, i1 = max(0, int(x0 * SS)), min(self.w * SS, int(math.ceil(x1 * SS)))
        j0, j1 = max(0, int(y0 * SS)), min(self.h * SS, int(math.ceil(y1 * SS)))
        for j in range(j0, j1):
            y = (j + 0.5) / SS
            row = self.px[j]
            for i in range(i0, i1):
                c = fn((i + 0.5) / SS, y)
                if c is not None:
                    row[i] = c

    def image(self) -> Image.Image:
        img = Image.new("RGBA", (self.w, self.h), (0, 0, 0, 0))
        out = img.load()
        for ty in range(self.h):
            for tx in range(self.w):
                got = [self.px[ty * SS + j][tx * SS + i] for j in range(SS) for i in range(SS)]
                got = [c for c in got if c is not None]
                if len(got) >= NEED:
                    out[tx, ty] = (
                        int(round(sum(c[0] for c in got) / len(got))),
                        int(round(sum(c[1] for c in got) / len(got))),
                        int(round(sum(c[2] for c in got) / len(got))),
                        255,
                    )
        return img


def bleed(img: Image.Image, passes: int = GRID):
    w, h = img.size
    px = img.load()
    known = {(x, y) for y in range(h) for x in range(w) if px[x, y][3] > 0}
    for _ in range(passes):
        nxt = {}
        for y in range(h):
            for x in range(w):
                if (x, y) in known:
                    continue
                near = [px[x + dx, y + dy] for dx in (-1, 0, 1) for dy in (-1, 0, 1)
                        if (dx or dy) and (x + dx, y + dy) in known]
                if near:
                    nxt[(x, y)] = (
                        int(sum(c[0] for c in near) / len(near)),
                        int(sum(c[1] for c in near) / len(near)),
                        int(sum(c[2] for c in near) / len(near)),
                        0,
                    )
        for xy, c in nxt.items():
            px[xy] = c
        known |= set(nxt)


# ---- Texture Painters ----
def paint_tile(name: str, seed: int) -> Image.Image:
    rng = random.Random(seed)
    c0, c1, c2, c3 = [rgb(h) for h in TILES[name]]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 255))
    px = img.load()
    for y in range(16):
        for x in range(16):
            if name == "bark":
                # Smooth warm olive-walnut shrub stem with subtle vertical bark grain & soft nodes
                c = mix(c0, c1, 0.35 + 0.35 * math.sin(x * 0.55) + rng.uniform(-0.10, 0.10))
                if x % 4 == 0:
                    c = mix(c, c2, 0.35)
                elif y in (5, 12) and x % 3 != 0:
                    c = mix(c, c3, 0.30)
            elif name == "caudex":
                # Deep earthy woody root crown blending organically into savanna grass
                c = mix(c0, c2, 0.30 + 0.35 * abs(math.cos(x * 0.45)) + rng.uniform(-0.10, 0.10))
                if rng.random() < 0.20:
                    c = mix(c, c1, 0.45)
            elif name == "pod":
                c = mix(c0, c2, 0.3 + 0.3 * abs(math.sin(x * 0.6)))
                if x in (7, 8):
                    c = mix(c, c3, 0.65)
                elif rng.random() < 0.2:
                    c = mix(c, c1, 0.5)
            elif name == "a_tube":
                t = 1.0 - y / 15.0
                c = mix(c2, c0, smooth(0.0, 0.45, t))
                c = mix(c, c1, smooth(0.4, 0.8, t))
                c = mix(c, c3, smooth(0.75, 1.0, t) * 0.55)
                if x % 4 == 0:
                    c = mix(c, c2, 0.22)
            elif name == "r_stem":
                c = mix(c0, c1 if x % 3 == 1 else c2, 0.38 + rng.uniform(-0.12, 0.12))
                if y in (6, 13):
                    c = mix(c, c3, 0.35)
            elif name == "r_tube":
                t = 1.0 - y / 15.0
                if t < 0.28:
                    c = mix(c3, c2, t / 0.28 * 0.4)
                else:
                    c = mix(c2, c1, (t - 0.28) / 0.72)
            else:
                c = c0
            px[x, y] = (int(clamp(c[0], 0, 255)), int(clamp(c[1], 0, 255)), int(clamp(c[2], 0, 255)), 255)
    return img


def paint_impala_petal(w: int, h: int, side: str = "front", variant: int = 0) -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0
    rng_shift = variant * 1.37

    def col(x: float, y: float):
        t = (h - 0.4 - y) / (h - 0.9)
        if t <= 0.0 or t >= 1.0:
            return None
        base_half = (w * 0.46) * (t ** 0.36) * ((1.0 - t) ** 0.92) / (0.281 ** 0.36 * 0.719 ** 0.92)
        ruffle = 0.28 * math.sin(t * 15.0 + rng_shift) * smooth(0.22, 0.40, t) * (1.0 - smooth(0.76, 0.95, t))
        dx = x - cx
        asym = 1.04 if dx > 0 else 0.96
        half = max(0.32, base_half * asym + ruffle)
        if abs(dx) >= half:
            return None
        q = abs(dx) / half
        dist_edge = half - abs(dx)

        if side == "front":
            rim_thickness = 1.65 + 0.55 * smooth(0.45, 0.92, t) + 0.30 * math.sin(t * 14.0 + rng_shift)
            tip_rim = smooth(0.76, 0.93, t)
            rim_k = max(smooth(rim_thickness + 0.55, rim_thickness - 0.45, dist_edge), tip_rim)

            c = mix(PAL["a_white"], PAL["a_snow"], 0.25 + 0.25 * q)
            edge_col = mix(PAL["a_magenta"], PAL["a_crimson"], smooth(0.45, 0.95, rim_k))
            if dist_edge < 0.85 or t > 0.88:
                edge_col = mix(edge_col, PAL["a_ruby"], 0.55)
            c = mix(c, edge_col, smooth(0.18, 0.68, rim_k))

            if t < 0.38:
                throat_k = 1.0 - smooth(0.05, 0.17, t)
                c = mix(c, PAL["a_throat"], throat_k * 0.92)
                s0 = abs(dx) < 0.62 and t < 0.34
                s1 = abs(abs(dx) - (0.65 + t * 4.2)) < 0.48 and 0.06 < t < 0.30
                if s0 or s1:
                    stripe_fade = 1.0 - smooth(0.20, 0.34, t)
                    c = mix(c, PAL["a_stripe"], 0.85 * stripe_fade)
            if dx < 0 and q < 0.55 and 0.28 < t < 0.72:
                c = mix(c, PAL["a_white"], 0.35)
            return c
        else:
            c = mix(PAL["a_cream_back"], PAL["a_blush"], 0.22 + 0.28 * q)
            rim_k = max(smooth(2.1, 0.9, dist_edge), smooth(0.75, 0.94, t))
            c = mix(c, PAL["a_crimson"], rim_k * 0.85)
            if abs(dx) < 0.75 * (1.0 - 0.4 * t):
                c = mix(c, PAL["a_rib_back"], 0.65)
            if t < 0.18:
                c = mix(c, PAL["a_tube_mid"], 1.0 - t / 0.18)
            return c

    cv.paint(col)
    return cv.image()


def paint_impala_throat(w: int, h: int) -> Image.Image:
    cv = Canvas(w, h)
    cx, cy = w / 2.0, h / 2.0
    R = min(w, h) * 0.46

    def col(x: float, y: float):
        dx, dy = x - cx, y - cy
        r = math.hypot(dx, dy)
        if r > R:
            return None
        ang = math.atan2(dy, dx)
        f = r / R
        c = mix(PAL["a_throat"], PAL["a_ruby"], smooth(0.2, 0.85, f))
        ray = 0.5 + 0.5 * math.cos(5.0 * ang)
        if f > 0.35 and ray > 0.62:
            c = mix(c, PAL["a_pearl"], (f - 0.35) * 1.1)
        if f < 0.24:
            c = mix(c, PAL["a_blush"], 0.35)
        return c

    cv.paint(col)
    return cv.image()


def paint_impala_bud(w: int, h: int) -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0

    def col(x: float, y: float):
        t = (h - 0.3 - y) / (h - 0.6)
        if t < 0.0 or t > 1.0:
            return None
        dx = x - cx
        if t < 0.24:
            half = w * (0.20 + 0.16 * (t / 0.24))
            if abs(dx) > half:
                return None
            return mix(PAL["a_calyx_dark"], PAL["a_calyx"], 0.4 + 0.5 * (dx < 0))
        u = (t - 0.22) / 0.78
        half = w * 0.44 * (u ** 0.35) * ((1.0 - u) ** 0.75) / (0.318 ** 0.35 * 0.682 ** 0.75)
        if abs(dx) > max(0.35, half):
            return None
        spiral = math.sin(u * 9.0 + dx * 0.9)
        c = mix(PAL["a_bud_dark"], PAL["a_bud_mid"], 0.45 + 0.4 * (dx < 0))
        if spiral > 0.25:
            c = mix(c, PAL["a_bud_tip"], 0.75)
        if u > 0.72:
            c = mix(c, PAL["a_crimson"], 0.5)
        return c

    cv.paint(col)
    return cv.image()


def paint_impala_leaf(w: int, h: int) -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0

    def col(x: float, y: float):
        t = (h - 0.3 - y) / (h - 0.7)
        if t <= 0.0 or t >= 1.0:
            return None
        half = (w * 0.46) * (t ** 0.62) * ((1.0 - t) ** 0.42) / (0.596 ** 0.62 * 0.404 ** 0.42)
        dx = x - cx
        if abs(dx) >= max(0.35, half):
            return None
        q = abs(dx) / half
        c = mix(PAL["a_leaf_dark"], PAL["a_leaf_mid"], 0.42 + 0.38 * smooth(0.2, 0.85, t))
        if dx < 0 and q < 0.75:
            c = mix(c, PAL["a_leaf_hi"], 0.42 * smooth(0.3, 0.85, t))
        if abs(dx) < 0.68 * (1.0 - 0.35 * t):
            c = mix(c, PAL["a_leaf_rib"], 0.82)
        if q > 0.82:
            c = dim(c, 0.75)
        return c

    cv.paint(col)
    return cv.image()


def paint_impala_fallen(w: int, h: int) -> Image.Image:
    cv = Canvas(w, h)
    cx, cy = w / 2.0, h / 2.0

    def col(x: float, y: float):
        dx, dy = x - cx, y - cy
        r = math.hypot(dx, dy)
        ang = math.atan2(dy, dx)
        lobe = (0.5 + 0.5 * math.cos(5.0 * ang)) ** 0.52
        lim = (min(w, h) * 0.49) * (0.46 + 0.54 * lobe)
        if r > lim:
            return None
        f = r / lim
        c = mix(PAL["a_white"], PAL["a_fade"], 0.24)
        if f > 0.64:
            c = mix(c, PAL["a_crimson"], smooth(0.64, 0.90, f) * 0.85)
        if r < min(w, h) * 0.14:
            c = PAL["a_throat"]
        return c

    cv.paint(col)
    return cv.image()


def paint_river_petal(w: int, h: int, layer: str = "outer") -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0

    def col(x: float, y: float):
        t = (h - 0.4 - y) / (h - 0.8)
        if t <= 0.0 or t >= 1.0:
            return None
        half = (w * 0.47) * (t ** 0.46) * ((1.0 - t) ** 0.54) / (0.46 ** 0.46 * 0.54 ** 0.54)
        dx = x - cx
        if abs(dx) >= max(0.35, half):
            return None
        q = abs(dx) / half

        if layer == "outer":
            c = mix(PAL["r_scarlet"], PAL["r_vermilion"], 0.45 + 0.45 * smooth(0.25, 0.85, t))
            if dx < 0 and q < 0.72:
                c = mix(c, PAL["r_glow"], 0.42 * smooth(0.3, 0.85, t))
            if q > 0.76:
                c = mix(c, PAL["r_crimson"], 0.55)
            if abs(dx) < 0.52 and 0.16 < t < 0.86:
                c = mix(c, PAL["r_vein"], 0.42)
            if t < 0.24:
                eye = 1.0 - smooth(0.06, 0.24, t)
                c = mix(c, PAL["r_eye_amber"], eye * 0.85)
                if t < 0.12 and q < 0.6:
                    c = mix(c, PAL["r_eye_gold"], 0.75)
            return c
        elif layer == "inner":
            c = mix(PAL["r_crimson"], PAL["r_scarlet"], 0.35 + 0.55 * smooth(0.3, 0.9, t))
            if dx < 0 and t > 0.45:
                c = mix(c, PAL["r_vermilion"], 0.45)
            if abs(dx) < 0.52 and 0.15 < t < 0.84:
                c = mix(c, PAL["r_deep"], 0.38)
            if t < 0.25:
                eye = 1.0 - smooth(0.05, 0.25, t)
                c = mix(c, PAL["r_eye_gold"], eye * 0.90)
            return c
        else:
            c = mix(PAL["r_back"], PAL["r_back_hi"], 0.35 + 0.35 * (dx < 0))
            if t < 0.16:
                c = mix(c, PAL["r_spathe"], 1.0 - t / 0.16)
            return c

    cv.paint(col)
    return cv.image()


def paint_river_stamen(w: int, h: int) -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0

    def col(x: float, y: float):
        t = (h - 0.3 - y) / (h - 0.6)
        if t < 0.0 or t > 1.0:
            return None
        dx = x - cx
        if t < 0.18 and abs(dx) < w * 0.18 * (1.0 - t):
            return PAL["r_eye_gold"]
        for sign, spread, top in ((-1.0, 3.2, 0.78), (1.0, 3.2, 0.78), (0.0, 0.0, 0.94)):
            if t <= top:
                fx = sign * spread * (t / top) ** 1.15
                if abs(dx - fx) < (0.52 if t > top - 0.24 else 0.40):
                    if t > top - 0.24:
                        return PAL["r_style"] if sign == 0.0 else PAL["r_anther"]
                    return PAL["r_filament"] if sign != 0.0 else PAL["r_eye_amber"]
        return None

    cv.paint(col)
    return cv.image()


def paint_river_blade(w: int, h: int, variant: int = 0) -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0

    def col(x: float, y: float):
        t = (h - 0.2 - y) / (h - 0.4)
        if t < 0.0 or t > 1.0:
            return None
        curve_x = (0.55 if variant == 1 else -0.45 if variant == 2 else 0.0) * (t * t)
        half = (w * 0.42) * (1.0 - 0.78 * (t ** 1.65))
        dx = (x - cx) - curve_x
        if abs(dx) > max(0.32, half):
            return None
        q = abs(dx) / max(0.32, half)

        if variant == 2 and t > 0.62:
            c = mix(PAL["l_mid"], PAL["l_dry_hi"], smooth(0.62, 0.88, t))
            if q > 0.65:
                c = mix(c, PAL["l_dry_dk"], 0.45)
            return c

        c = mix(PAL["l_deep"], PAL["l_mid"], 0.45 + 0.35 * (dx < 0))
        if variant == 1:
            c = mix(c, PAL["l_bright"], 0.35 * smooth(0.2, 0.9, t))
        if abs(dx) < 0.68 * (1.0 - 0.45 * t):
            c = mix(c, PAL["l_rib"], 0.72)
        if t < 0.22:
            c = mix(c, PAL["l_sheath"], (1.0 - t / 0.22) * 0.85)
        if q > 0.80:
            c = dim(c, 0.82)
        return c

    cv.paint(col)
    return cv.image()


def paint_river_bud(w: int, h: int) -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0

    def col(x: float, y: float):
        t = (h - 0.3 - y) / (h - 0.6)
        if t < 0.0 or t > 1.0:
            return None
        dx = x - cx
        half = (w * 0.42) * (0.55 + 0.45 * math.sin(math.pi * min(1.0, t * 1.05))) * (1.0 - 0.75 * smooth(0.65, 1.0, t))
        if abs(dx) > max(0.32, half):
            return None
        if t < 0.44:
            c = mix(PAL["r_spathe_dk"], PAL["r_spathe"], 0.4 + 0.45 * (dx < 0))
            if t > 0.34:
                c = mix(c, PAL["r_spathe_tip"], 0.7)
            return c
        u = (t - 0.44) / 0.56
        c = mix(PAL["r_crimson"], PAL["r_vermilion"], 0.35 + 0.55 * u)
        if dx < 0:
            c = mix(c, PAL["r_glow"], 0.35)
        return c

    cv.paint(col)
    return cv.image()


def paint_river_faded(w: int, h: int) -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0

    def col(x: float, y: float):
        t = (h - 0.3 - y) / (h - 0.6)
        if t < 0.0 or t > 1.0:
            return None
        dx = x - cx
        half = (w * 0.36) * (0.4 + 0.6 * (1.0 - t) ** 0.7)
        if abs(dx) > max(0.3, half):
            return None
        if t < 0.32:
            return PAL["r_spathe_dk"]
        return mix(PAL["r_dead"], PAL["r_dead_br"], 0.35 + 0.45 * t)

    cv.paint(col)
    return cv.image()


def paint_river_capsule(w: int, h: int) -> Image.Image:
    cv = Canvas(w, h)
    cx = w / 2.0

    def col(x: float, y: float):
        t = (h - 0.3 - y) / (h - 0.6)
        if t < 0.0 or t > 1.0:
            return None
        dx = x - cx
        if t < 0.25:
            if abs(dx) > w * 0.22:
                return None
            return PAL["r_spathe_dk"]
        u = (t - 0.22) / 0.78
        half = (w * 0.44) * math.sin(math.pi * clamp(u, 0.02, 0.98)) ** 0.65
        if abs(dx) > max(0.3, half):
            return None
        c = mix(PAL["r_cap_dk"], PAL["r_cap_mid"], 0.45 + 0.4 * (dx < 0))
        if abs(dx) < 0.55:
            c = mix(c, PAL["r_cap_hi"], 0.65)
        return c

    cv.paint(col)
    return cv.image()


# ---- Atlas Packing ----
class Sheet:
    def __init__(self):
        self.regions: Dict[str, List[int]] = {}
        self.w = 64
        self.h = 64

    def add(self, key: str, w: int, h: int):
        self.regions[key] = [0, 0, w, h]

    def pack(self):
        def pad(v: int) -> int:
            return -(-v // GRID) * GRID + GRID

        items = sorted(self.regions.values(), key=lambda r: (-r[3], -r[2]))
        area = sum(pad(r[2]) * pad(r[3]) for r in items)
        width = 64
        while width * width < area * 1.28 or width < max(r[2] for r in items):
            width += 16
        x = y = shelf = 0
        for r in items:
            if x + r[2] > width:
                x, y, shelf = 0, y + shelf, 0
            r[0], r[1] = x, y
            x += pad(r[2])
            shelf = max(shelf, pad(r[3]))
        self.w = width
        self.h = ((y + shelf + 15) // 16) * 16

    def uv(self, key: str, u0: float, v0: float, u1: float, v1: float) -> List[float]:
        rx, ry, rw, rh = self.regions[key]
        return [
            r4((rx + u0) * 16.0 / self.w),
            r4((ry + v0) * 16.0 / self.h),
            r4((rx + u1) * 16.0 / self.w),
            r4((ry + v1) * 16.0 / self.h),
        ]


class Kit:
    def __init__(self, name: str):
        self.name = name
        self.sheet = Sheet()
        self.painters = {}
        self._img: Optional[Image.Image] = None

    def add(self, key: str, w: int, h: int, painter):
        self.sheet.add(key, w, h)
        self.painters[key] = painter

    def size(self, key: str) -> Tuple[int, int]:
        r = self.sheet.regions[key]
        return r[2], r[3]

    def image(self) -> Image.Image:
        if self._img is None:
            img = Image.new("RGBA", (self.sheet.w, self.sheet.h), (0, 0, 0, 0))
            for key, fn in self.painters.items():
                x, y, w, h = self.sheet.regions[key]
                pic = fn()
                assert pic.size == (w, h), f"{key}: expected {(w, h)} got {pic.size}"
                img.paste(pic, (x, y))
            bleed(img, GRID)
            self._img = img
        return self._img

    def data_url(self) -> str:
        buf = io.BytesIO()
        self.image().save(buf, "PNG", optimize=True)
        return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode("ascii")


def build_impala_kit() -> Kit:
    kit = Kit("impala")
    for name, seed in (("bark", 11), ("caudex", 12), ("pod", 13), ("a_tube", 14)):
        kit.add(name, 16, 16, lambda n=name, s=seed: paint_tile(n, s))
    for v in range(2):
        kit.add(f"petal{v}", 12, 20, lambda v=v: paint_impala_petal(12, 20, "front", v))
        kit.add(f"petal{v}_back", 12, 20, lambda v=v: paint_impala_petal(12, 20, "back", v))
    kit.add("throat", 12, 12, lambda: paint_impala_throat(12, 12))
    kit.add("bud", 10, 18, lambda: paint_impala_bud(10, 18))
    kit.add("leaf", 12, 20, lambda: paint_impala_leaf(12, 20))
    kit.add("fallen", 16, 16, lambda: paint_impala_fallen(16, 16))
    kit.sheet.pack()
    return kit


def build_river_kit() -> Kit:
    kit = Kit("river")
    for name, seed in (("r_stem", 21), ("r_tube", 22)):
        kit.add(name, 16, 16, lambda n=name, s=seed: paint_tile(n, s))
    kit.add("petal_out", 12, 20, lambda: paint_river_petal(12, 20, "outer"))
    kit.add("petal_in", 12, 20, lambda: paint_river_petal(12, 20, "inner"))
    kit.add("petal_back", 12, 20, lambda: paint_river_petal(12, 20, "back"))
    kit.add("stamen", 12, 14, lambda: paint_river_stamen(12, 14))
    for v in range(3):
        kit.add(f"blade{v}", 8, 24, lambda v=v: paint_river_blade(8, 24, v))
    kit.add("bud", 8, 16, lambda: paint_river_bud(8, 16))
    kit.add("faded", 8, 14, lambda: paint_river_faded(8, 14))
    kit.add("capsule", 8, 12, lambda: paint_river_capsule(8, 12))
    kit.sheet.pack()
    return kit


# ---- Minecraft-Legal Element & Composite Model Builder ----
def face_uv_turn(corners):
    for turn in range(4):
        s = [(i + turn) % 4 for i in range(4)]
        u0, v0 = corners[s.index(0)]
        u1, v1 = corners[s.index(2)]
        if all(
            abs(corners[i][0] - (u0 if s[i] in (0, 1) else u1)) < 1e-5
            and abs(corners[i][1] - (v1 if s[i] in (1, 2) else v0)) < 1e-5
            for i in range(4)
        ):
            return (u0, v0, u1, v1), turn * 90
    raise ValueError("Cannot map picture corners to a legal Minecraft UV rotation")


class Element:
    def __init__(self, lo, hi, rot, faces, tag: str, part: float):
        self.lo = tuple(float(v) for v in lo)
        self.hi = tuple(float(v) for v in hi)
        self.rot = rot
        self.faces = faces
        self.tag = tag
        self.part = quant_part(part)

    def corner(self, pick):
        return (
            self.hi[0] if pick[0] else self.lo[0],
            self.hi[1] if pick[1] else self.lo[1],
            self.hi[2] if pick[2] else self.lo[2],
        )

    def points(self):
        out = []
        for ix in (0, 1):
            for iy in (0, 1):
                for iz in (0, 1):
                    p = self.corner((ix, iy, iz))
                    out.append(in_part(turned(p, self.rot), self.part))
        return out


class Plant:
    """One plant built strictly from Minecraft-legal elements, with built-in 3D bloom clearance tracking."""

    def __init__(self, kit: Kit, seed: int):
        self.kit = kit
        self.sheet = kit.sheet
        self.rng = random.Random(seed)
        self.elements: List[Element] = []
        self.perches: List[dict] = []
        # Track every placed 3D bloom sphere (center_world, radius_px) so NO two blooms EVER clip!
        self.bloom_spheres: List[Tuple[Tuple[float, float, float], float]] = []
        self.part: float = 0.0
        self.facing: Optional[float] = None

    def set_part(self, deg: float):
        self.part = quant_part(deg)

    def where(self, p, rot=None):
        return in_part(turned(p, rot), self.part)

    def local(self, p):
        return turn_vec(p, "y", -self.part)

    def bloom_clears(self, center_world, radius: float, pad: float = 0.20) -> bool:
        for c_other, r_other in self.bloom_spheres:
            if dist3(center_world, c_other) < (radius + r_other + pad):
                return False
        return True

    def box(self, lo, hi, tile_name: str, tag: str, rot=None, skip_faces=("down",)):
        faces = {n: ("tile", tile_name) for n in FACES if n not in skip_faces}
        self.elements.append(Element(lo, hi, rot, faces, tag, self.part))

    def rod(self, start_world, heading_deg: float, lean_deg: float, length: float, thick: float,
            tile_name: str, tag: str, skip_ends=("down",)):
        self.set_part(-heading_deg)
        p0 = self.local(start_world)
        ht = thick / 2.0

        if lean_deg >= 56.25:
            tilt = snap_angle(90.0 - lean_deg)
            lo = (p0[0] - ht * 0.40, p0[1] - ht, p0[2] - ht)
            hi = (p0[0] + length, p0[1] + ht, p0[2] + ht)
            rot = ("z", tilt, p0) if abs(tilt) > 1e-6 else None
            self.box(lo, hi, tile_name, tag, rot, skip_faces=("west",) if "down" in skip_ends else ())
            end_local = (p0[0] + length, p0[1], p0[2])
            return self.where(end_local, rot)
        else:
            snapped = snap_angle(lean_deg)
            lo = (p0[0] - ht, p0[1] - ht * 0.30, p0[2] - ht)
            hi = (p0[0] + ht, p0[1] + length, p0[2] + ht)
            rot = ("z", -snapped, p0) if abs(snapped) > 1e-6 else None
            self.box(lo, hi, tile_name, tag, rot, skip_faces=skip_ends)
            end_local = (p0[0], p0[1] + length, p0[2])
            return self.where(end_local, rot)

    def pic(self, c, a, u, w: float, h: float, front: Optional[str], back: Optional[str],
            rot=None, tag: str = "flower"):
        n = cross(a, u)
        pts = [
            add(c, add(mul(a, sa * w * 0.5), mul(u, su * h * 0.5)))
            for sa in (-1.0, 1.0) for su in (-1.0, 1.0)
        ]
        lo = tuple(min(p[i] for p in pts) for i in range(3))
        hi = tuple(max(p[i] for p in pts) for i in range(3))
        el = Element(lo, hi, rot, {}, tag, self.part)
        nn = tuple(int(round(v)) for v in n)
        for face_name, key in ((FACE_OF[nn], front), (FACE_OF[neg(nn)], back)):
            if key is None:
                continue
            rw, rh = self.kit.size(key)
            corners = []
            for pick in CORNERS[face_name]:
                q = sub(el.corner(pick), c)
                corners.append(((dot(q, a) / w + 0.5) * rw, (0.5 - dot(q, u) / h) * rh))
            el.faces[face_name] = ("pic", key, corners)
        self.elements.append(el)
        return el

    def spindle_world(self, base_world, heading_deg: float, tilt_deg: float, key: str,
                      length: float, width: float, tag: str):
        self.set_part(-heading_deg)
        B = self.local(base_world)
        snapped = snap_angle(tilt_deg)
        rot = ("z", -snapped, B) if abs(snapped) > 1e-6 else None
        c = add(B, (0.0, length * 0.5, 0.0))
        self.pic(c, (1, 0, 0), (0, 1, 0), width, length, key, key, rot, tag)
        self.pic(c, (0, 0, 1), (0, 1, 0), width, length, key, key, rot, tag)

    # ---- TRUE 3D SCULPTED FLOWERS (WITH ZERO-CLIP CLEARANCE CHECK!) ----
    def impala_bloom_3d(self, base_world, heading_deg: float, tilt_mode: str = "cup_up",
                        scale: float = 1.0, petal_var: int = 0, add_perch: bool = True,
                        enforce_clear: bool = True) -> bool:
        tube_len = 2.0 * scale
        tube_w = 0.84 * scale
        petal_len = 2.55 * scale
        petal_w = 1.66 * scale
        lean = 0.0 if tilt_mode == "cup_up" else 22.5 if tilt_mode == "tilt_out" else 45.0

        # Predict exact mouth_world BEFORE placing so we guarantee zero petal clipping!
        self.set_part(-heading_deg)
        p0 = self.local(base_world)
        rot_t = ("z", -lean, p0) if abs(lean) > 1e-6 else None
        mouth_pred = self.where((p0[0], p0[1] + tube_len, p0[2]), rot_t)
        bloom_r = petal_len * 0.94  # true horizontal petal reach from mouth center
        if enforce_clear and not self.bloom_clears(mouth_pred, bloom_r, pad=0.18):
            return False

        mouth_world = self.rod(base_world, heading_deg, lean, tube_len, tube_w, "a_tube", "tube", skip_ends=("down", "up"))
        self.bloom_spheres.append((mouth_world, bloom_r))

        self.set_part(-heading_deg)
        M_loc = self.local(mouth_world)
        t_rot = ("z", -lean, M_loc) if abs(lean) > 1e-6 else None
        throat_sz = 1.42 * scale
        self.pic(add(M_loc, (0.0, 0.05, 0.0)), (1, 0, 0), (0, 0, -1), throat_sz, throat_sz,
                 "throat", None, t_rot, "flower")

        if tilt_mode == "cup_up":
            pitches = (22.5, 22.5, 22.5, 22.5, 22.5)
            az_offset = self.rng.uniform(0, 72)
            face_vec = (0.0, 1.0, 0.0)
        elif tilt_mode == "tilt_out":
            pitches = (-22.5, 0.0, 45.0, 45.0, 0.0)
            az_offset = 0.0
            r = math.radians(heading_deg)
            face_vec = unit((math.cos(r) * 0.58, 0.81, math.sin(r) * 0.58))
        else:
            pitches = (-22.5, 22.5, 45.0, 45.0, 22.5)
            az_offset = 0.0
            r = math.radians(heading_deg)
            face_vec = unit((math.cos(r) * 0.78, 0.62, math.sin(r) * 0.78))

        for k in range(5):
            az = heading_deg + az_offset + k * 72.0
            pitch = pitches[k]
            self.set_part(-az)
            M = self.local(mouth_world)
            anchor = add(M, (0.0, 0.03 * (k % 3), 0.0))
            c = add(anchor, (petal_len * 0.45, 0.0, 0.0))
            rot = ("z", pitch, anchor) if abs(pitch) > 1e-6 else None
            pv = (petal_var + k) % 2
            self.pic(c, (0, 0, 1), (1, 0, 0), petal_w, petal_len,
                     f"petal{pv}", f"petal{pv}_back", rot, "flower")

        if add_perch:
            self.perches.append({
                "at": r3(add(mouth_world, mul(face_vec, 2.8))),
                "face": r3(neg(face_vec)),
                "flower": r3(mouth_world),
            })
        return True

    def river_bloom_3d(self, base_world, heading_deg: float, half_open: bool = False,
                       sky_cup: bool = False, scale: float = 1.0, add_perch: bool = True,
                       enforce_clear: bool = True, with_pedicel: bool = True) -> bool:
        ped_len = (1.35 * scale) if (with_pedicel and not sky_cup) else 0.0
        tube_len = 1.15 * scale
        tube_w = 0.54 * scale
        petal_len = (1.68 if half_open else 2.02) * scale
        petal_w = (1.06 if half_open else 1.36) * scale
        lean = 22.5 if sky_cup else 45.0

        # Predict exact mouth_world BEFORE placing to guarantee ZERO petal-to-petal clipping!
        self.set_part(-heading_deg)
        p0 = self.local(base_world)
        if ped_len > 0.0:
            # 67.5 deg lean from vertical = +22.5 deg above +X
            rot_ped = ("z", 22.5, p0)
            ped_end_pred = self.where((p0[0] + ped_len, p0[1], p0[2]), rot_ped)
            p1 = self.local(ped_end_pred)
        else:
            ped_end_pred = base_world
            p1 = p0
        rot_t = ("z", -lean, p1) if abs(lean) > 1e-6 else None
        mouth_pred = self.where((p1[0], p1[1] + tube_len, p1[2]), rot_t)
        bloom_r = petal_len * (0.72 if half_open else 0.90)
        if enforce_clear and not self.bloom_clears(mouth_pred, bloom_r, pad=0.14):
            return False

        # Physically attached curved green pedicel from stem node -> scarlet floral tube (ZERO floating & ZERO stem cuts!)
        tube_start = self.rod(base_world, heading_deg, 67.5, ped_len, 0.42 * scale, "r_stem", "tube", skip_ends=("down",)) if ped_len > 0.0 else base_world
        mouth_world = self.rod(tube_start, heading_deg, lean, tube_len, tube_w, "r_tube", "tube", skip_ends=("down", "up"))
        self.bloom_spheres.append((mouth_world, bloom_r))

        if half_open:
            pitches = (45.0, 45.0, 45.0, 45.0, 45.0, 45.0) if sky_cup else (0.0, 22.5, 45.0, 45.0, 45.0, 22.5)
        elif sky_cup:
            pitches = (22.5, 45.0, 22.5, 45.0, 22.5, 45.0)
        else:
            pitches = (-22.5, 0.0, 22.5, 45.0, 22.5, 0.0)

        for k in range(6):
            az = heading_deg + k * 60.0
            pitch = pitches[k]
            self.set_part(-az)
            M = self.local(mouth_world)
            anchor = add(M, (0.0, 0.03 * (k % 2), 0.0))
            c = add(anchor, (petal_len * 0.46, 0.0, 0.0))
            rot = ("z", pitch, anchor) if abs(pitch) > 1e-6 else None
            tex_front = "petal_out" if (k % 2 == 0) else "petal_in"
            self.pic(c, (0, 0, 1), (1, 0, 0), petal_w, petal_len, tex_front, "petal_back", rot, "flower")

        if not half_open:
            self.set_part(-heading_deg)
            M_loc = self.local(mouth_world)
            st_rot = ("z", -lean, M_loc) if abs(lean) > 1e-6 else None
            st_h = 1.40 * scale
            st_w = 1.20 * scale
            c_st = add(M_loc, (0.0, st_h * 0.48, 0.0))
            self.pic(c_st, (1, 0, 0), (0, 1, 0), st_w, st_h, "stamen", "stamen", st_rot, "flower")
            self.pic(c_st, (0, 0, 1), (0, 1, 0), st_w, st_h, "stamen", "stamen", st_rot, "flower")

        if add_perch and not half_open:
            r = math.radians(heading_deg)
            fw = unit((math.cos(r) * (0.42 if sky_cup else 0.72), 0.90 if sky_cup else 0.69, math.sin(r) * (0.42 if sky_cup else 0.72)))
            self.perches.append({
                "at": r3(add(mouth_world, mul(fw, 2.8))),
                "face": r3(neg(fw)),
                "flower": r3(mouth_world),
            })
        return True

    def bloom_clip_report(self) -> Tuple[int, float]:
        """Count any bloom pairs closer than the sum of their petal radii, and report minimum clearance."""
        clips = 0
        min_gap = 99.0
        n = len(self.bloom_spheres)
        for i in range(n):
            c1, r1 = self.bloom_spheres[i]
            for j in range(i + 1, n):
                c2, r2 = self.bloom_spheres[j]
                gap = dist3(c1, c2) - (r1 + r2)
                if gap < min_gap:
                    min_gap = gap
                if gap < 0.0:
                    clips += 1
        return clips, round(min_gap, 2) if n >= 2 else 99.0

    # ---- UV, Stats, Outlines, Guards, Packing ----
    def uvs_of(self, el: Element):
        out = {}
        for name in FACES:
            how = el.faces.get(name)
            if how is None:
                continue
            if how[0] == "pic":
                (u0, v0, u1, v1), turn = face_uv_turn(how[2])
                out[name] = (self.sheet.uv(how[1], u0, v0, u1, v1), turn)
            else:
                key = how[1]
                rw, rh = self.kit.size(key)
                dx = max(0.5, el.hi[0] - el.lo[0])
                dy = max(0.5, el.hi[1] - el.lo[1])
                dz = max(0.5, el.hi[2] - el.lo[2])
                if name in ("north", "south"):
                    w, h = dx, dy
                elif name in ("east", "west"):
                    w, h = dz, dy
                else:
                    w, h = dx, dz
                u1 = min(rw, max(2.0, w * (rw / 16.0) * 2.0))
                v1 = min(rh, max(2.0, h * (rh / 16.0) * 2.0))
                if key in ("a_tube", "r_tube"):
                    u1, v1 = float(rw), float(rh)
                out[name] = (self.sheet.uv(key, 0.0, 0.0, u1, v1), 0)
        return out

    def sample_points(self):
        pts = []
        for e in self.elements:
            if e.tag == "fallen":
                continue
            for ix in (0, 2, 4):
                for iy in (0, 2, 4):
                    for iz in (0, 2, 4):
                        q = (
                            e.lo[0] + (e.hi[0] - e.lo[0]) * ix / 4.0,
                            e.lo[1] + (e.hi[1] - e.lo[1]) * iy / 4.0,
                            e.lo[2] + (e.hi[2] - e.lo[2]) * iz / 4.0,
                        )
                        pts.append(in_part(turned(q, e.rot), e.part))
        return pts

    def outline(self):
        pts = self.sample_points()
        if not pts:
            return [[-4.0, 0.0, -4.0, 4.0, 8.0, 4.0]]
        y_min = max(0.0, min(p[1] for p in pts))
        y_max = max(p[1] for p in pts)
        if y_max - y_min < 2.0:
            y_max = y_min + 2.0
        bands = 3 if y_max > 10.0 else 1
        out = []
        for b in range(bands):
            ya = y_min + (y_max - y_min) * b / bands
            yb = y_min + (y_max - y_min) * (b + 1) / bands
            sub_pts = [p for p in pts if ya - 1.5 <= p[1] <= yb + 1.5]
            if not sub_pts:
                sub_pts = pts
            out.append([
                round(max(-23.5, min(p[0] for p in sub_pts)), 2),
                round(ya, 2),
                round(max(-23.5, min(p[2] for p in sub_pts)), 2),
                round(min(23.5, max(p[0] for p in sub_pts)), 2),
                round(min(31.8, yb), 2),
                round(min(23.5, max(p[2] for p in sub_pts)), 2),
            ])
        return out

    def cells(self):
        out = set()
        for x, y, z in self.sample_points():
            cx = 1 if x > 8.5 else (-1 if x < -8.5 else 0)
            cy = 1 if y > 16.5 else 0
            cz = 1 if z > 8.5 else (-1 if z < -8.5 else 0)
            if (cx, cy, cz) != (0, 0, 0):
                out.add((cx, cy, cz))
        return out

    def stats(self):
        pts = [p for e in self.elements for p in e.points()]
        lo = [min(p[i] for p in pts) for i in range(3)]
        hi = [max(p[i] for p in pts) for i in range(3)]
        by = {}
        for e in self.elements:
            by[e.tag] = by.get(e.tag, 0) + len(e.faces)
        el_ok = all(
            -24.0 <= e.lo[0] <= 24.0 and -24.0 <= e.hi[0] <= 24.0
            and -16.0 <= e.lo[1] <= 32.0 and -16.0 <= e.hi[1] <= 32.0
            and -24.0 <= e.lo[2] <= 24.0 and -24.0 <= e.hi[2] <= 24.0
            and (e.rot is None or e.rot[1] in LEGAL_ANGLES)
            for e in self.elements
        )
        world_ok = all(abs(p[0]) <= 23.9 and abs(p[2]) <= 23.9 and -2.0 <= p[1] <= 31.9 for p in pts)
        clips, min_gap = self.bloom_clip_report()
        return {
            "tall": round(hi[1] / 16.0, 2),
            "wide": round((hi[0] - lo[0]) / 16.0, 2),
            "deep": round((hi[2] - lo[2]) / 16.0, 2),
            "faces": sum(by.values()),
            "by": by,
            "elements": len(self.elements),
            "parts": len({e.part for e in self.elements}),
            "perches": len(self.perches),
            "clips": clips,
            "min_gap": min_gap,
            "legal": el_ok and world_ok and clips == 0,
        }

    def element_json(self, el: Element):
        j = {
            "from": [r4(el.lo[0] + 8.0), r4(el.lo[1]), r4(el.lo[2] + 8.0)],
            "to":   [r4(el.hi[0] + 8.0), r4(el.hi[1]), r4(el.hi[2] + 8.0)],
        }
        if el.rot:
            axis, deg, o = el.rot
            j["rotation"] = {
                "origin": [r4(o[0] + 8.0), r4(o[1]), r4(o[2] + 8.0)],
                "axis": axis,
                "angle": deg,
            }
        faces = {}
        for name, (uv, turn) in self.uvs_of(el).items():
            f = {"uv": uv, "texture": "#sheet"}
            if turn:
                f["rotation"] = turn
            faces[name] = f
        j["faces"] = faces
        return j


# ==============================================================================
# IMPALA LILY — LUSH DESERT-ROSE JEWEL SHRUB (Zero Boxy Wood, Zero Clipping!)
# ==============================================================================
def _impala_root_crown(p: Plant, scale: float = 1.0):
    """Sleek 2-tier swollen silver-taupe desert-rose bottle caudex (Drylands Option A, 2026-12-13)."""
    p.set_part(0.0)
    r_bot = 2.45 * scale
    r_top = 1.80 * scale
    p.box((-r_bot, -0.35, -r_bot), (r_bot, 1.55 * scale, r_bot), "caudex", "caudex", ("y", 22.5, (0, 0, 0)))
    p.box((-r_top, 1.35 * scale, -r_top), (r_top, 2.75 * scale, r_top), "bark", "caudex", ("y", -22.5, (0, 0, 0)))
    return (0.0, 2.45 * scale, 0.0)


def _impala_emerald_collar(p: Plant, anchor_world, heading_deg: float, count: int = 5,
                           scale: float = 1.0, cup_pitch: float = 0.0):
    """Rich glossy dark-emerald 3D spoon-leaf collar sitting cleanly BELOW the bloom as a jeweler's cushion!"""
    lw = 1.95 * scale
    ll = 3.25 * scale
    for k in range(count):
        az = heading_deg + k * (360.0 / count) + (18.0 if count == 5 else 0.0)
        p.set_part(-az)
        T = p.local(anchor_world)
        anc = add(T, (0.0, 0.04 * (k % 2), 0.0))
        c = add(anc, (ll * 0.48, 0.0, 0.0))
        # Gentle flat-to-slightly-drooping emerald cushion so leaves NEVER stab upward into flower petals!
        pitch = cup_pitch if (k % 2 == 0) else max(-22.5, cup_pitch - 22.5)
        rot = ("z", pitch, anc) if abs(pitch) > 1e-6 else None
        p.pic(c, (0, 0, 1), (1, 0, 0), lw, ll, "leaf", "leaf", rot, "leaf")


def _impala_jewel_tip(p: Plant, rng: random.Random, tip_world, heading_deg: float,
                      stage: str, tilt_mode: str = "tilt_out", bloom_scale: float = 1.04,
                      add_side_bud: bool = True, tip_idx: int = 0):
    """Finish one sleek curved shrub tip with its lush emerald leaf collar + zero-clip bloom/buds/pods!"""
    if stage == "leafy":
        # Lush full emerald jewel rosette (2 gentle tiers!)
        _impala_emerald_collar(p, tip_world, heading_deg, count=5, scale=1.08, cup_pitch=22.5)
        _impala_emerald_collar(p, add(tip_world, (0.0, -0.7, 0.0)), heading_deg + 36.0, count=4, scale=0.95, cup_pitch=0.0)
        return False

    elif stage == "buds":
        # Deep emerald leaf collar framing a tight crown of dark-ruby spiral twist-buds!
        _impala_emerald_collar(p, add(tip_world, (0.0, -0.35, 0.0)), heading_deg, count=5, scale=0.96, cup_pitch=0.0)
        p.spindle_world(add(tip_world, (0.0, 0.25, 0.0)), heading_deg, 0.0, "bud", 3.3, 1.55, "bud")
        for sgn in (-1, 1):
            baz = heading_deg + sgn * 65.0
            r = math.radians(baz)
            p.spindle_world(add(tip_world, (math.cos(r) * 0.75, 0.1, math.sin(r) * 0.75)), baz, 22.5, "bud", 2.8, 1.35, "bud")
        return False

    elif stage == "flowering":
        # Lush dark-emerald leaf cushion right beneath the star (stepped -0.65 px down so ZERO leaf-to-petal clip!)
        _impala_emerald_collar(p, add(tip_world, (0.0, -0.65, 0.0)), heading_deg + 18.0, count=5, scale=1.00, cup_pitch=0.0)
        # Try preferred bloom placement; if tight, extend a real attached stem pedicel upward so ZERO blooms float!
        placed = p.impala_bloom_3d(add(tip_world, (0.0, 0.02, 0.0)), heading_deg, tilt_mode=tilt_mode,
                                   scale=bloom_scale, petal_var=tip_idx % 2, add_perch=True, enforce_clear=True)
        if not placed:
            lifted_tip = add(tip_world, (0.0, 1.35, 0.0))
            if p.impala_bloom_3d(lifted_tip, heading_deg, tilt_mode="cup_up",
                                 scale=bloom_scale * 0.94, petal_var=tip_idx % 2, add_perch=True, enforce_clear=True):
                p.rod(tip_world, heading_deg, 0.0, 1.38, 0.85, "bark", "branch")
                placed = True
        # One sleek dark-crimson bud peeking cleanly out the outer edge of the emerald collar!
        if add_side_bud and placed:
            baz = heading_deg + 135.0
            r = math.radians(baz)
            p.spindle_world(add(tip_world, (math.cos(r) * 1.45, -0.25, math.sin(r) * 1.45)), baz, 45.0, "bud", 2.55, 1.25, "bud")
        return placed

    else:  # pods
        _impala_emerald_collar(p, add(tip_world, (0.0, -0.4, 0.0)), heading_deg, count=5, scale=0.98, cup_pitch=0.0)
        if tip_idx % 2 == 0:
            for sgn in (-1.0, 1.0):
                pod_h = heading_deg + sgn * 72.0 + rng.uniform(-10, 10)
                p.rod(add(tip_world, (0.0, 0.1, 0.0)), pod_h, 67.5, rng.uniform(5.2, 6.4), 0.66, "pod", "pod")
        return False


def build_impala(form: dict, size: str, stage: str) -> Plant:
    p = Plant(KITS["impala"], form["seed"])
    rng = p.rng
    style = form["style"]
    # Lock one-sided wall-hugger Form E to exact cardinal +X (0 deg) so 90-deg blockstate turns align DEAD-PARALLEL to any wall!
    h0 = 0.0 if style == "leaning" else rng.uniform(0, 360)
    if style == "leaning":
        p.facing = 0.0

    # --- Seedling & Young (strictly inside own block [0..1]) ---
    if size == "seedling":
        base = _impala_root_crown(p, 0.45)
        tp = p.rod(base, h0, 0.0, 3.2, 0.95, "bark", "trunk")
        _impala_emerald_collar(p, tp, h0, count=4, scale=0.62, cup_pitch=22.5)
        return p

    if size == "young":
        base = _impala_root_crown(p, 0.68)
        hub = p.rod(base, h0, 0.0, 3.0, 1.25, "bark", "trunk")
        for k in range(3):
            bh = h0 + k * 120.0 + rng.uniform(-14, 14)
            bt = p.rod(hub, bh, 45.0, 3.2, 0.95, "bark", "branch")
            _impala_emerald_collar(p, bt, bh, count=4, scale=0.72, cup_pitch=22.5)
        return p

    # --- Grown: 5 Sleek, Graceful Lush Desert-Rose Jewel Shrubs (0.76 - 1.15b tall!) ---
    # Each entry: (tip_world, heading_deg, tilt_mode, bloom_scale)
    # Every stem tip is geometrically spaced >= 6.0 px apart so ALL 3D blooms have 100% breathing room!
    tips: List[Tuple[Tuple[float, float, float], float, str, float]] = []
    base = _impala_root_crown(p, 1.0)

    if style == "crown":
        # Form A: Jewel Crown — lush 6-arm emerald & crimson crown + raised centerpiece + 2 low outer accents (8-9 stars!)
        hub = p.rod(base, h0, 0.0, 3.2, 1.65, "bark", "trunk")
        for k in range(6):
            ah = h0 + k * 60.0 + rng.uniform(-5, 5)
            mid = p.rod(hub, ah, 45.0, rng.uniform(5.2, 5.8), 1.22, "bark", "branch")
            end = p.rod(mid, ah + rng.uniform(-8, 8), 22.5, rng.uniform(3.2, 4.0) + (1.6 if k % 2 else 0.0), 0.94, "bark", "branch")
            tips.append((end, ah, "tilt_out", 1.04))
        c1 = p.rod(hub, h0 + 18.0, 0.0, 5.8, 1.32, "bark", "trunk")
        c2 = p.rod(c1, h0 + 30.0, 22.5, 4.6, 1.02, "bark", "branch")
        tips.append((c2, h0 + 30.0, "cup_up", 1.12))
        c3 = p.rod(c1, h0 + 210.0, 45.0, 4.4, 0.96, "bark", "branch")
        tips.append((c3, h0 + 210.0, "tilt_out", 1.04))
        _impala_emerald_collar(p, add(hub, (0.0, 0.8, 0.0)), h0 + 30.0, count=6, scale=1.12, cup_pitch=22.5)

    elif style == "twin":
        # Form B: Twin Bouquet — two lush asymmetrical tiered stems sweeping into 8 cleanly spaced stars!
        for s_idx, (d_h, h_scale) in enumerate(((0.0, 1.04), (178.0, 0.84))):
            sh = h0 + d_h
            s_base = add(base, mul(heading_vec(sh), 1.2))
            t1 = p.rod(s_base, sh, 22.5, 4.6 * h_scale, 1.48, "bark", "trunk")
            t2 = p.rod(t1, sh + (14.0 if s_idx == 0 else -14.0), 22.5, 4.4 * h_scale, 1.18, "bark", "branch")
            for off, ln, mode, len_m in ((-76.0, 45.0, "tilt_out", 6.0), (76.0, 45.0, "tilt_out", 6.0),
                                         (0.0, 45.0, "tilt_out", 5.8), (180.0, 22.5, "cup_up", 4.8)):
                bh = sh + off
                origin_b = t1 if abs(off) > 50 and off != 180.0 else t2
                end = p.rod(origin_b, bh, ln, len_m * (0.98 if s_idx == 0 else 0.90), 0.94, "bark", "branch")
                tips.append((end, bh, mode, 1.06 if mode == "cup_up" else 1.02))
            _impala_emerald_collar(p, t1, sh + 90.0, count=5, scale=1.02, cup_pitch=0.0)

    elif style == "cushion":
        # Form C: Low Cushion — squat, wide lush emerald jewel dome (0.82b tall!) studded with 8-9 spaced stars!
        hub = p.rod(base, h0, 0.0, 2.2, 1.55, "bark", "trunk")
        for k in range(6):
            ah = h0 + k * 60.0 + rng.uniform(-5, 5)
            mid = p.rod(hub, ah, 67.5, rng.uniform(5.6, 6.4), 1.18, "bark", "branch")
            end = p.rod(mid, ah, 22.5, rng.uniform(2.8, 3.6) + (1.4 if k % 2 else 0.0), 0.94, "bark", "branch")
            tips.append((end, ah, "tilt_out", 1.04))
        for k in range(2):
            ah = h0 + 30.0 + k * 180.0
            e = p.rod(hub, ah, 22.5, 6.8 + k * 1.4, 1.08, "bark", "branch")
            tips.append((e, ah, "cup_up", 1.08))
        _impala_emerald_collar(p, add(hub, (0.0, 0.6, 0.0)), h0 + 30.0, count=6, scale=1.18, cup_pitch=0.0)

    elif style == "arch":
        # Form D: Sculpted Arch — taller graceful curving jewel shrub (~1.25b) with 8 tiered zero-clip stars!
        t1 = p.rod(base, h0, 0.0, 4.2, 1.62, "bark", "trunk")
        t2 = p.rod(t1, h0 + 20.0, 22.5, 4.6, 1.38, "bark", "trunk")
        t3 = p.rod(t2, h0 - 10.0, 0.0, 4.2, 1.12, "bark", "branch")
        for s_ang in (110.0, 200.0, 290.0):
            ah = h0 + s_ang
            m = p.rod(t1, ah, 45.0, 5.4, 1.12, "bark", "branch")
            e = p.rod(m, ah, 22.5, 3.4, 0.92, "bark", "branch")
            tips.append((e, ah, "tilt_out", 1.04))
        for s_ang in (-55.0, 55.0, 175.0):
            ah = h0 + s_ang
            e = p.rod(t2, ah, 45.0, 6.0, 1.02, "bark", "branch")
            tips.append((e, ah, "tilt_out", 1.03))
        e_hi1 = p.rod(t3, h0 + 165.0, 45.0, 4.4, 0.94, "bark", "branch")
        e_hi2 = p.rod(t3, h0 - 15.0, 22.5, 5.0, 0.98, "bark", "branch")
        tips.append((e_hi1, h0 + 165.0, "tilt_out", 1.02))
        tips.append((e_hi2, h0 - 15.0, "cup_up", 1.10))
        _impala_emerald_collar(p, t2, h0, count=5, scale=1.02, cup_pitch=0.0)

    else:
        # Form E: Sun-Leaning / Wall-Hugger — exact cardinal +X lean with FLUSH back (x >= -6.2 px) and 5-6 zero-clip stars!
        t1 = p.rod(base, h0, 22.5, 4.0, 1.58, "bark", "trunk")
        t2 = p.rod(t1, h0, 22.5, 4.6, 1.28, "bark", "trunk")
        # 3 well-spaced upper forward-fanning arms
        for off, ln, mode, lm in ((-62.0, 45.0, "tilt_out", 6.8), (0.0, 22.5, "cup_up", 6.2), (62.0, 45.0, "tilt_out", 6.8)):
            bh = h0 + off
            e = p.rod(t2, bh, ln, lm, 0.98, "bark", "branch")
            tips.append((e, bh, mode, 1.08 if mode == "cup_up" else 1.03))
        # 2 wider lower forward-flanking arms (flush back x >= -6.2 px!)
        for off in (-84.0, 84.0):
            bh = h0 + off
            m = p.rod(t1, bh, 67.5, 5.4, 1.08, "bark", "branch")
            e = p.rod(m, bh * 0.65, 22.5, 3.0, 0.92, "bark", "branch")
            tips.append((e, bh, "tilt_out", 1.02))
        # 1 low front reaching crown bloom
        front_low = p.rod(t1, h0, 67.5, 5.8, 1.02, "bark", "branch")
        tips.append((front_low, h0, "tilt_out", 1.02))
        _impala_emerald_collar(p, add(t1, (1.2, 0.0, 0.0)), h0, count=4, scale=0.96, cup_pitch=0.0)

    # Apply stage leaves / buds / zero-clip 3D star blooms / twin V-pods
    fallen_anchors = []
    for i, (T, th, mode, bsc) in enumerate(tips):
        ok = _impala_jewel_tip(p, rng, T, th, stage, tilt_mode=mode, bloom_scale=bsc,
                               add_side_bud=(i % 2 == 0), tip_idx=i)
        if ok:
            fallen_anchors.append(T)

    # Crisp fallen snow-white & crimson stars dotted cleanly on the savanna grass beneath!
    if stage == "flowering" and fallen_anchors:
        p.set_part(0.0)
        for i in range(4):
            anc = fallen_anchors[i % len(fallen_anchors)]
            ang = math.radians(i * 92.0 + rng.uniform(-18, 18))
            rad = rng.uniform(2.0, 4.2)
            cx = clamp(anc[0] * 0.7 + math.cos(ang) * rad, -13.0, 13.0)
            cz = clamp(anc[2] * 0.7 + math.sin(ang) * rad, -13.0, 13.0)
            c = (cx, 0.08 + 0.015 * i, cz)
            ry = rng.choice((-45.0, -22.5, 0.0, 22.5, 45.0))
            p.pic(c, (1, 0, 0), (0, 0, -1), 3.1, 3.1, "fallen", None, ("y", ry, c) if ry else None, "fallen")

    return p


# ==============================================================================
# SCARLET RIVER LILY (User-Approved Look + Zero-Clip Spatial Clearance Polish!)
# ==============================================================================
def _river_progress(stage: str, m: int) -> Optional[float]:
    return {
        "leafy": None,
        "buds": -0.35,
        "early": 1.45,
        "full": m + 0.15,
        "late": m + 2.15,
        "seed": m + 5.0,
    }[stage]


def _river_sword_blade(p: Plant, foot_world, heading_deg: float, lean_deg: float,
                       height: float, width: float, variant: int):
    p.set_part(-heading_deg)
    F = p.local(foot_world)
    ln1 = snap_angle(lean_deg)
    h1 = height * 0.56
    rot1 = ("z", -ln1, F) if abs(ln1) > 1e-6 else None
    c1 = add(F, (0.0, h1 * 0.5, 0.0))
    p.pic(c1, (0, 0, 1), (0, 1, 0), width, h1 + 0.25, f"blade{variant}", f"blade{variant}", rot1, "leaf")
    mid_world = p.where(add(F, (0.0, h1 - 0.15, 0.0)), rot1)
    M = p.local(mid_world)
    ln2 = snap_angle(min(45.0, ln1 + 22.5))
    h2 = height * 0.50
    rot2 = ("z", -ln2, M) if abs(ln2) > 1e-6 else None
    c2 = add(M, (0.0, h2 * 0.48, 0.0))
    p.pic(c2, (0, 0, 1), (0, 1, 0), width * 0.72, h2, f"blade{variant}", f"blade{variant}", rot2, "leaf")


def build_river(form: dict, size: str, stage: str) -> Plant:
    p = Plant(KITS["river"], form["seed"])
    rng = p.rng
    scale = {"grown": 1.0, "young": 0.64, "sprout": 0.40}[size]
    side = form["side"]
    # Lock one-sided Bank-Leaning / Wall-Hugger Form D to exact cardinal +X (0 deg) so 90-deg turns hug any wall cleanly!
    turn0 = 0.0 if side else rng.uniform(0, 360)
    if side:
        p.facing = 0.0

    centres = [mul(heading_vec(turn0), t * scale) for t in form["tufts"]]

    # --- 1. Individual 3D Arching Iris Sword-Leaf Blades (cleanly below lowest scarlet blooms!) ---
    n_blades = {"grown": form["blades"], "young": 6, "sprout": 3}[size]
    for centre in centres:
        for i in range(n_blades):
            ring = i < max(3, int(n_blades * 0.7))
            if side:
                h = turn0 + ((i / max(1, n_blades - 1)) - 0.5) * 2.0 * side + rng.uniform(-9, 9)
            else:
                h = turn0 + i * (360.0 / n_blades) + rng.uniform(-11, 11)
            rad = rng.uniform(0.35, 1.55) * scale * (1.0 if ring else 0.45)
            foot = add(centre, mul(heading_vec(h), rad))
            lean = 22.5 if (ring and rng.random() < max(0.45, form["lean"])) else 0.0
            # Keep sword blades gracefully arching below the flowering zone (7.2-9.4 px) so ZERO blades cut blooms!
            bh = rng.uniform(7.2, 9.4) * scale * (0.94 if ring else 1.04)
            bw = rng.uniform(1.62, 1.98) * scale
            var = 2 if (ring and i == n_blades - 1 and size == "grown") else (i % 2)
            _river_sword_blade(p, foot, h, lean, bh, bw, var)

    if size != "grown" or stage == "leafy":
        return p

    # --- 2. Slender Arching Emerald Flower Spikes + ZERO-FLOAT / ZERO-CUT 3D 6-Petal Scarlet Chalices! ---
    n_spikes = form["spikes"]
    for j in range(n_spikes):
        centre = centres[j % len(centres)]
        if side:
            sh = turn0 + ((j / max(1, n_spikes - 1)) - 0.5) * 1.45 * side
        elif len(centres) > 1:
            sh = turn0 + (0.0 if form["tufts"][j % len(centres)] > 0 else 180.0) + (j // 2) * 85.0 - 42.0
        else:
            sh = turn0 + 30.0 + j * (360.0 / n_spikes) + rng.uniform(-10, 10)

        off = rng.uniform(1.6, 2.35)
        foot = add(centre, mul(heading_vec(sh), off))
        L = rng.uniform(*form["tall"]) * (0.76 if stage == "buds" else 1.0)
        lean_s = 22.5 if (j > 0 or form["lean"] > 0.35 or side > 0) else 0.0
        # Lower stalk clears the sword-leaf canopy cleanly BEFORE the first bloom node!
        mid_stem = p.rod(foot, sh, 0.0, L * 0.52, 0.56, "r_stem", "stem")
        top_stem = p.rod(mid_stem, sh, lean_s, L * 0.52, 0.46, "r_stem", "stem")

        m = 4
        lag = (0.0, 0.75, 0.35)[j % 3]
        prog = _river_progress(stage, m) - lag

        for k in range(m):
            age = prog - k
            frac = 0.04 + 0.96 * (k / max(1, m - 1))
            node = add(mid_stem, mul(sub(top_stem, mid_stem), frac))
            side_sgn = 1.0 if (k + j) % 2 == 0 else -1.0
            fl_h = sh + side_sgn * 52.0
            # Anchor DIRECTLY at `node` on the green spike (ZERO floating!)
            B = node

            if age < 0.0:
                p.spindle_world(B, fl_h, 45.0 if k < m - 1 else 22.5, "bud", 2.85, 1.25, "bud")
            elif age < 4.5:
                half_open = age < 0.55
                sky_cup = (k == m - 1)
                sc_b = 1.02 - 0.05 * (k / max(1, m - 1))
                # Try primary outward heading from exact stem node; fallback rotates heading around node (NEVER detaches!)
                if not p.river_bloom_3d(B, fl_h, half_open=half_open, sky_cup=sky_cup, scale=sc_b,
                                        add_perch=(not half_open), enforce_clear=True, with_pedicel=(not sky_cup)):
                    fl_alt = sh + side_sgn * 82.0
                    if not p.river_bloom_3d(B, fl_alt, half_open=half_open, sky_cup=sky_cup, scale=sc_b * 0.94,
                                            add_perch=(not half_open), enforce_clear=True, with_pedicel=(not sky_cup)):
                        p.spindle_world(B, fl_h, 45.0, "bud", 2.7, 1.20, "bud")
            elif age < 5.7:
                p.spindle_world(B, fl_h, 45.0, "faded", 2.4, 1.15, "faded")
            else:
                p.spindle_world(B, fl_h, 45.0, "capsule", 2.1, 1.25, "seed")

    return p


# ==============================================================================
# MACRO HERO BLOOM SPECIMENS
# ==============================================================================
def build_hero_bloom(species: str) -> Plant:
    if species == "impala":
        p = Plant(KITS["impala"], 999)
        tip = p.rod((0.0, 0.0, 0.0), 0.0, 0.0, 3.0, 1.45, "bark", "branch")
        _impala_emerald_collar(p, add(tip, (0.0, -0.7, 0.0)), 25.0, count=5, scale=1.25, cup_pitch=0.0)
        p.impala_bloom_3d(add(tip, (0.0, 0.15, 0.0)), 35.0, tilt_mode="tilt_out", scale=1.50, petal_var=0, add_perch=False, enforce_clear=False)
        p.spindle_world(add(tip, (-1.8, -0.3, -1.4)), 215.0, 45.0, "bud", 3.8, 1.9, "bud")
        return p
    else:
        p = Plant(KITS["river"], 998)
        mid = p.rod((0.0, 0.0, 0.0), 0.0, 0.0, 4.5, 0.72, "r_stem", "stem")
        top = p.rod(mid, 0.0, 22.5, 4.5, 0.58, "r_stem", "stem")
        p.river_bloom_3d(mid, 25.0, half_open=False, sky_cup=False, scale=1.55, add_perch=False, enforce_clear=False, with_pedicel=True)
        p.spindle_world(top, 15.0, 22.5, "bud", 3.9, 1.65, "bud")
        return p


KITS: Dict[str, Kit] = {}
MAKE = {"impala": build_impala, "river": build_river}


def init_kits():
    if not KITS:
        KITS["impala"] = build_impala_kit()
        KITS["river"] = build_river_kit()
    return KITS


def cmd_counts():
    init_kits()
    all_ok = True
    for kind in ("impala", "river"):
        k = KITS[kind]
        print(f"=== {kind.upper()} (atlas {k.sheet.w}x{k.sheet.h}, budget <= {BUDGET[kind]} faces) ===")
        for size in SIZES[kind]:
            for idx, form in enumerate(FORMS[kind]):
                stages = STAGES[kind] if size == "grown" else ["leafy"]
                for stage in stages:
                    pl = MAKE[kind](form, size, stage)
                    st = pl.stats()
                    over = " OVER!" if st["faces"] > BUDGET[kind] else ""
                    bad = ""
                    if not st["legal"]:
                        bad += " ILLEGAL!"
                        all_ok = False
                    if st["clips"] > 0:
                        bad += f" CLIPS={st['clips']}!"
                        all_ok = False
                    if size != "grown":
                        pts = pl.sample_points()
                        xs = [q[0] for q in pts]
                        zs = [q[2] for q in pts]
                        ys = [q[1] for q in pts]
                        if min(xs) < -8.0 or max(xs) > 8.0 or min(zs) < -8.0 or max(zs) > 8.0 or max(ys) > 18.0:
                            bad += f" OUT_OF_BLOCK(x=[{min(xs):.1f},{max(xs):.1f}],y={max(ys):.1f},z=[{min(zs):.1f},{max(zs):.1f}])"
                            all_ok = False
                    gap_s = f"gap={st['min_gap']:+.2f}px" if st["perches"] >= 2 else "gap=   n/a"
                    print(
                        f"  {size:8} {'ABCDE'[idx]} {form['name']:14} {stage:9} "
                        f"h={st['tall']:.2f}b w={max(st['wide'], st['deep']):.2f}b "
                        f"faces={st['faces']:3} perches={st['perches']:2} clips={st['clips']} {gap_s}{over}{bad}"
                    )
    print(f"\nOVERALL LEGALITY + ZERO-CLIP CHECK: {'PASS' if all_ok else 'FAIL'}")
    return all_ok


def paint_item_icon(kind: str) -> Image.Image:
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    if kind == "impala_seed":
        for y in range(2, 14):
            for x in range(2, 14):
                dx, dy = x - 7.5, y - 7.5
                if abs(dx) < 1.8 and abs(dy) < 3.6:
                    px[x, y] = (*PAL["a_fade_brown"], 255) if dx > 0 else (176, 128, 92, 255)
                elif abs(dy) >= 3.4 and abs(dx) < (abs(dy) - 2.0) * 1.15 and abs(dy) < 6.4:
                    if (x + y) % 2 == 0 or abs(dx) < 2.2:
                        px[x, y] = (250, 245, 242, 255)
    else:
        for y in range(2, 15):
            for x in range(3, 13):
                dx, dy = x - 7.5, y - 10.2
                if (dx / 4.0) ** 2 + (dy / 3.4) ** 2 <= 1.0:
                    c = (158, 114, 72) if dx < 0 else (122, 84, 52)
                    if int(y) % 2 == 0:
                        c = (int(c[0] * 0.9), int(c[1] * 0.9), int(c[2] * 0.9))
                    px[x, y] = (*c, 255)
                elif y < 8 and abs(x - 7.5) < (8 - y) * 0.45 + 0.7:
                    px[x, y] = (*PAL["l_mid"], 255) if x < 8 else (*PAL["l_bright"], 255)
    return img


def cmd_game():
    init_kits()
    facings = (("north", 0), ("east", 90), ("south", 180), ("west", 270))

    for kind in ("impala", "river"):
        species = f"{kind}_lily"
        tex_dir = ASSETS / "textures/block" / species
        mod_dir = ASSETS / "models/block" / species
        data_dir = DATA / species
        tex_dir.mkdir(parents=True, exist_ok=True)
        if mod_dir.exists():
            shutil.rmtree(mod_dir)
        mod_dir.mkdir(parents=True, exist_ok=True)
        data_dir.mkdir(parents=True, exist_ok=True)

        KITS[kind].image().save(tex_dir / "sheet.png", "PNG", optimize=True)
        part_tile = paint_tile("bark" if kind == "impala" else "r_stem", 99)
        part_tile.save(tex_dir / "particle.png", "PNG", optimize=True)

        (mod_dir / "guard.json").write_text(json.dumps({"textures": {"particle": f"antcolonies:block/{species}/particle"}}, indent=2))
        (ASSETS / "blockstates" / f"{species}_guard.json").write_text(
            json.dumps({"variants": {"": {"model": f"antcolonies:block/{species}/guard"}}}, indent=2)
        )

        for idx, form in enumerate(FORMS[kind]):
            fdir = mod_dir / f"f{idx}"
            fdir.mkdir(parents=True, exist_ok=True)

            grown_outlines = {}
            grown_perches = {}
            grown_guards = set()
            grown_facing = None
            for stage in STAGES[kind]:
                pl = MAKE[kind](form, "grown", stage)
                grown_outlines[stage] = pl.outline()
                grown_perches[stage] = pl.perches
                grown_guards |= pl.cells()
                # Guarantee every open bloom's cell is guarded (LilyModelsTest invariant!)
                for pr in pl.perches:
                    fx, fy, fz = pr["flower"]
                    cell = (int(math.floor((fx + 8.0) / 16.0)), int(math.floor(fy / 16.0)), int(math.floor((fz + 8.0) / 16.0)))
                    if cell != (0, 0, 0):
                        grown_guards.add(cell)
                if pl.facing is not None:
                    grown_facing = round(pl.facing % 360.0, 1)
                _write_composite(mod_dir, fdir, species, f"grown_{idx}_{stage}", pl)
            if kind == "impala":
                grown_guards.add((0, 1, 0))
            gdata = {
                "outlines": grown_outlines,
                "perches": grown_perches,
                "guards": sorted([list(g) for g in grown_guards]),
            }
            if grown_facing is not None:
                gdata["facing"] = grown_facing
            (data_dir / f"grown_{idx}.json").write_text(json.dumps(gdata, indent=2))

            for size in SIZES[kind][1:]:
                pl = MAKE[kind](form, size, "leafy")
                _write_composite(mod_dir, fdir, species, f"{size}_{idx}", pl)
                sdata = {"outlines": {"leafy": pl.outline()}, "perches": {"leafy": []}, "guards": []}
                if pl.facing is not None:
                    sdata["facing"] = round(pl.facing % 360.0, 1)
                (data_dir / f"{size}_{idx}.json").write_text(json.dumps(sdata, indent=2))

        bs_dir = ASSETS / "blockstates"
        bs_dir.mkdir(parents=True, exist_ok=True)
        if kind == "impala":
            variants = {}
            for idx in range(len(FORMS[kind])):
                for fname, fy in facings:
                    for stage in STAGES[kind]:
                        v = {"model": f"antcolonies:block/{species}/grown_{idx}_{stage}"}
                        if fy:
                            v["y"] = fy
                        variants[f"facing={fname},shape={idx},stage={stage}"] = v
            (bs_dir / f"{species}.json").write_text(json.dumps({"variants": variants}, indent=2))
        else:
            variants = {}
            for idx in range(len(FORMS[kind])):
                for fname, fy in facings:
                    for stage in STAGES[kind]:
                        for nectar in range(4):
                            v = {"model": f"antcolonies:block/{species}/grown_{idx}_{stage}"}
                            if fy:
                                v["y"] = fy
                            variants[f"facing={fname},nectar={nectar},shape={idx},stage={stage}"] = v
            (bs_dir / f"{species}.json").write_text(json.dumps({"variants": variants}, indent=2))

        for size in SIZES[kind][1:]:
            variants = {}
            for idx in range(len(FORMS[kind])):
                for fname, fy in facings:
                    v = {"model": f"antcolonies:block/{species}/{size}_{idx}"}
                    if fy:
                        v["y"] = fy
                    variants[f"facing={fname},shape={idx}"] = v
            (bs_dir / f"{species}_{size}.json").write_text(json.dumps({"variants": variants}, indent=2))

    item_tex = ASSETS / "textures/item"
    item_mod = ASSETS / "models/item"
    item_tex.mkdir(parents=True, exist_ok=True)
    item_mod.mkdir(parents=True, exist_ok=True)
    for item_name, icon_key in (("impala_lily_seed", "impala_seed"), ("river_lily_corm", "river_corm")):
        paint_item_icon(icon_key).save(item_tex / f"{item_name}.png", "PNG", optimize=True)
        (item_mod / f"{item_name}.json").write_text(json.dumps({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"antcolonies:item/{item_name}"},
        }, indent=2))

    print("Exported all Impala Lily & River Lily game assets successfully!")


# Every part carries the see-through mark itself: a composite model draws each part with the part's own render type
# (its root's is not passed down), so a part without one is drawn solid and its cut-out pictures become flat sheets
# (2026-12-08, the user's in-game pictures). "cutout" as the raisin bush and Minecraft's own flowers.
RENDER_TYPE = "minecraft:cutout"
# The root switches Minecraft's corner shading off: a composite model is shaded as its root says (its parts' own setting
# is not read), and the shading, worked out for one block, goes nearly black on parts reaching a block or two past it
# (2026-12-08, the bushes' and lion's ear's black tops in the game). As the raisin bush's root.


def _write_composite(mod_dir: Path, fdir: Path, species: str, name: str, pl: Plant):
    buckets: Dict[float, List[Element]] = {}
    for el in pl.elements:
        buckets.setdefault(el.part, []).append(el)

    children = {}
    for b_idx, (part_deg, els) in enumerate(sorted(buckets.items())):
        part_name = f"{name}_p{b_idx}"
        part_path = fdir / f"{part_name}.json"
        part_json = {
            "render_type": RENDER_TYPE,
            "textures": {"sheet": f"antcolonies:block/{species}/sheet"},
            "elements": [pl.element_json(e) for e in els],
        }
        part_path.write_text(json.dumps(part_json, separators=(",", ":")))

        child = {
            "parent": f"antcolonies:block/{species}/{fdir.name}/{part_name}",
            "textures": {"sheet": f"antcolonies:block/{species}/sheet"},
        }
        if abs(part_deg) > 1e-6:
            child["transform"] = {"origin": "center", "rotation": {"y": part_deg}}
        children[f"p{b_idx}"] = child

    root_json = {
        "loader": "neoforge:composite",
        "render_type": RENDER_TYPE,
        "ambientocclusion": False,
        "textures": {"particle": f"antcolonies:block/{species}/particle"},
        "children": children,
    }
    (mod_dir / f"{name}.json").write_text(json.dumps(root_json, indent=2))


def cmd_verify() -> bool:
    """Exhaustive mirror of LilyModelsTest.java + zero-clip / zero-float / zero-cut / wall-hugger checks."""
    init_kits()
    angles = set(LEGAL_ANGLES)
    quarters = {"north": 0, "east": 1, "south": 2, "west": 3}

    def turn_xz(v, q):
        x, y, z = v
        for _ in range(q % 4):
            x, z = -z, x
        return (x, y, z)

    def in_block(v, q):
        tx, ty, tz = turn_xz(v, q)
        return (tx / 16.0 + 0.5, ty / 16.0, tz / 16.0 + 0.5)

    errors = []
    model_files = 0
    el_checked = 0

    bs_r = json.loads((ASSETS / "blockstates/river_lily.json").read_text())["variants"]
    if len(bs_r) != 5 * 4 * 6 * 4:
        errors.append(f"river_lily variants={len(bs_r)} != 480")
    bs_i = json.loads((ASSETS / "blockstates/impala_lily.json").read_text())["variants"]
    if len(bs_i) != 5 * 4 * 4:
        errors.append(f"impala_lily variants={len(bs_i)} != 80")

    blocks_map = {
        "river_lily": ["river_lily", "river_lily_young", "river_lily_sprout"],
        "impala_lily": ["impala_lily", "impala_lily_young", "impala_lily_seedling"],
    }
    for species, bnames in blocks_map.items():
        seen = set()
        for b in bnames:
            vs = json.loads((ASSETS / f"blockstates/{b}.json").read_text())["variants"]
            for vk, vv in vs.items():
                kv = dict(pair.split("=") for pair in vk.split(","))
                exp_y = 90 * quarters[kv["facing"]]
                got_y = vv.get("y", 0)
                if got_y != exp_y:
                    errors.append(f"{b} {vk}: y={got_y} != {exp_y}")
                seen.add(vv["model"])
        for mname in sorted(seen):
            model_files += 1
            rel = mname[len("antcolonies:block/"):]
            mj = json.loads((ASSETS / f"models/block/{rel}.json").read_text())
            if mj.get("loader") != "neoforge:composite":
                errors.append(f"{mname}: bad loader")
            if mj.get("render_type") != RENDER_TYPE:
                errors.append(f"{mname}: bad render_type")
            if mj.get("ambientocclusion") is not False:
                errors.append(f"{mname}: corner shading on (ambientocclusion)")
            part_tex = mj["textures"]["particle"][len("antcolonies:block/"):]
            if not (ASSETS / f"textures/block/{part_tex}.png").exists():
                errors.append(f"{mname}: missing particle texture")
            if not mj.get("children"):
                errors.append(f"{mname}: empty children")
            for cname, ch in mj["children"].items():
                stex = ch["textures"]["sheet"][len("antcolonies:block/"):]
                img = Image.open(ASSETS / f"textures/block/{stex}.png")
                if img.width % 16 != 0 or img.height % 16 != 0:
                    errors.append(f"{stex}: non-multiple-of-16 {img.size}")
                if "transform" in ch:
                    t = ch["transform"]
                    if t.get("origin") != "center" or list(t.get("rotation", {}).keys()) != ["y"]:
                        errors.append(f"{mname} {cname}: bad transform {t}")
                prel = ch["parent"][len("antcolonies:block/"):]
                pj = json.loads((ASSETS / f"models/block/{prel}.json").read_text())
                if not pj.get("elements"):
                    errors.append(f"{prel}: empty elements")
                if pj.get("render_type") != RENDER_TYPE:
                    errors.append(f"{prel}: part not see-through (render_type)")
                for el in pj["elements"]:
                    el_checked += 1
                    for side in ("from", "to"):
                        for v in el[side]:
                            if v < -16.0 or v > 32.0:
                                errors.append(f"{prel}: {side} {v} out of [-16,32]")
                    if "rotation" in el and el["rotation"]["angle"] not in angles:
                        errors.append(f"{prel}: illegal angle {el['rotation']['angle']}")
                    for fn, fv in el["faces"].items():
                        for u in fv["uv"]:
                            if u < -1e-6 or u > 16.0 + 1e-6:
                                errors.append(f"{prel} {fn}: bad uv {u}")
        if not (ASSETS / f"blockstates/{species}_guard.json").exists():
            errors.append(f"missing {species}_guard.json")

    for item in ("river_lily_corm", "impala_lily_seed"):
        if not (ASSETS / f"models/item/{item}.json").exists():
            errors.append(f"missing item model {item}")
        if not (ASSETS / f"textures/item/{item}.png").exists():
            errors.append(f"missing item texture {item}")

    for species in ("river_lily", "impala_lily"):
        is_r = species == "river_lily"
        stages = STAGES["river"] if is_r else STAGES["impala"]
        for n in range(5):
            gd = json.loads((DATA / f"{species}/grown_{n}.json").read_text())
            for q in range(4):
                guards = [tuple(int(round(c)) for c in turn_xz(g, q)) for g in gd["guards"]]
                for gx, gy, gz in guards:
                    if abs(gx) > 1 or abs(gz) > 1 or gy < 0 or gy > 1 or (gx, gy, gz) == (0, 0, 0):
                        errors.append(f"{species} {n} q={q}: bad guard {(gx, gy, gz)}")
                if not is_r and (0, 1, 0) not in guards:
                    errors.append(f"{species} {n}: missing (0,1,0) guard")
                for stg in stages:
                    boxes = gd["outlines"][stg]
                    lo = [min(min(in_block(b[:3], q)[a], in_block(b[3:], q)[a]) for b in boxes) for a in range(3)]
                    hi = [max(max(in_block(b[:3], q)[a], in_block(b[3:], q)[a]) for b in boxes) for a in range(3)]
                    if lo[0] < -1 or lo[1] < 0 or lo[2] < -1 or hi[0] > 2 or hi[1] > 2 or hi[2] > 2:
                        errors.append(f"{species} {n} {stg} q={q}: outline OOB {lo}..{hi}")
                    perches = gd["perches"][stg]
                    is_open = (stg in ("early", "full", "late")) if is_r else (stg == "flowering")
                    is_none = stg in ("leafy", "buds", "pods")
                    if is_open and len(perches) < 2:
                        errors.append(f"{species} {n} {stg}: too few perches ({len(perches)})")
                    if is_none and len(perches) > 0:
                        errors.append(f"{species} {n} {stg}: unexpected perches")
                    for pr in perches:
                        fl = in_block(pr["flower"], q)
                        at = in_block(pr["at"], q)
                        for nm, pt in (("flower", fl), ("at", at)):
                            if any(pt[a] < lo[a] - 0.3 or pt[a] > hi[a] + 0.3 for a in range(3)):
                                errors.append(f"{species} {n} {stg} q={q}: {nm} outside outline+0.3")
                        cell = (math.floor(fl[0]), math.floor(fl[1]), math.floor(fl[2]))
                        if cell != (0, 0, 0) and cell not in guards:
                            errors.append(f"{species} {n} {stg} q={q}: flower cell {cell} not in guards")
        for sz in (["young", "sprout"] if is_r else ["young", "seedling"]):
            for n in range(5):
                sd = json.loads((DATA / f"{species}/{sz}_{n}.json").read_text())
                boxes = sd["outlines"]["leafy"]
                lo = [min(min(in_block(b[:3], 0)[a], in_block(b[3:], 0)[a]) for b in boxes) for a in range(3)]
                hi = [max(max(in_block(b[:3], 0)[a], in_block(b[3:], 0)[a]) for b in boxes) for a in range(3)]
                if lo[0] < 0 or lo[2] < 0 or hi[0] > 1 or hi[1] > 1.125 or hi[2] > 1:
                    errors.append(f"{species} {sz} {n}: young outline OOB {lo}..{hi}")

    # Wall-hugger flush back check (wall sits at x = -8.0 px behind +X-facing leaners!)
    for kind, idx, stg in (("river", 3, "full"), ("impala", 4, "flowering")):
        pl = MAKE[kind](FORMS[kind][idx], "grown", stg)
        pts = [q for e in pl.elements if e.tag != "fallen" for q in e.points()]
        min_x = min(q[0] for q in pts)
        clips, gap = pl.bloom_clip_report()
        print(f"Wall-hugger {kind:6} form {idx}: facing={pl.facing:4.1f} deg  back_x_min={min_x:+.2f}px (wall=-8.0)  perches={len(pl.perches)}  clips={clips}")
        if min_x < -7.5:
            errors.append(f"{kind} wall-hugger back pokes past -7.5px ({min_x:.2f})")

    print(f"LilyModelsTest mirror: {model_files} root composite models, {el_checked} elements checked -> ERRORS: {len(errors)}")
    for e in errors[:20]:
        print("  ERROR:", e)
    return len(errors) == 0


if __name__ == "__main__":
    cmd = sys.argv[1] if len(sys.argv) > 1 else "counts"
    if cmd == "counts":
        ok = cmd_counts()
        sys.exit(0 if ok else 1)
    elif cmd == "game":
        cmd_game()
    elif cmd == "verify":
        ok = cmd_verify()
        sys.exit(0 if ok else 1)
    else:
        print("Usage: python tools/savanna_lilies.py [counts | game | verify]")
        sys.exit(2)
