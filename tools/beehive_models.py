"""East African Honeybee — Phase 2 Additive Beehive Stages (Type A Hanging + Type B Cavity) & Curtain Slots.

Builds strictly additive Minecraft-scale (16 px = 1 block, 1x2 vertical footprint) voxel geometry,
crisp 16x16 pixel-art honeycomb/propolis/bark/wax textures, and exact surface-normal bee curtain
anchor slots for our approved unified 26-cube East African Honeybee (honey_bee_models.py).

Type A (Flagship) — Exposed Hanging Open Parallel Combs (beneath horizontal acacia/fig limbs):
  - stage_0   : Founding Swarm Bivouac (propolis dab + ~95-bee hanging teardrop cluster, 0 wax yet)
  - stage_1   : Starter Wax Tongues (2 small pale-ivory crescent plates, ~105 bees)
  - stage_2   : Young 3-Comb Brood Start (3 parallel plates, first warm brood core, ~125 bees)
  - stage_3   : Growing 5-Comb Colony (5 plates, first honey arch & pollen arc, ~155 bees)
  - stage_4   : Thriving 5-Comb Nest (deeper 5 plates + burr-comb wax bridges, ~180 bees)
  - stage_5   : Expanding 7-Comb Nest (outer plates 1 & 7 bud out -> all 7 plates!, ~205 bees)
  - stage_6   : Mature 7-Plate Savanna Fortress (full 1x2 teardrop + honey crown drips, ~230 bees)
  - stage_7   : Swarming Prep (Stage 6 + 3 peanut-shaped hanging Queen Swarm Cups + ~265-bee beard!)
  - raided    : Clawed gash into outer 3 plates + glistening dripping golden honey (~90 agitated bees)
  - abandoned : Dry weathered khaki-grey empty cracked combs (0 bees — safe wax harvest)

Type B — Hollow Tree Cavity Hive (Baobab & Camel Thorn trunks, 1x2 hollow interior + exterior bark):
  - Exterior bark block w/ dark-mahogany propolis knot, dark entrance slit & golden-wax landing apron
  - Interior 1x2 hollowed heartwood cavern packed w/ 5 strictly additive parallel cavity combs (stages 1..7,
    raided, abandoned) + inner Queen brood perch!

Run:
    python tools/beehive_models.py
"""
import json
import math
import random
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
if str(ROOT / "tools") not in sys.path:
    sys.path.insert(0, str(ROOT / "tools"))

from model_parts import hash3, mix, smooth, png  # noqa: E402

# Coordinate space: 1.0 unit = 1 Minecraft block (16 px).
# Hanging Type A hive occupies 1x2 vertical blocks: X in [-0.5..+0.5], Z in [-0.5..+0.5], Y in [-1.0..+1.0].
# Overhead limb sits at Y = +0.96..+1.34; propolis collar welds at Y = +0.80..+0.98.
PX = 1.0 / 16.0

HANGING_STAGES = [
    ("stage_0",   "Stage 0 · Founding Bivouac",   "Swarm teardrop clinging under limb — scouts choosing site, 0 wax yet", 95),
    ("stage_1",   "Stage 1 · Starter Tongues",    "2 pale-ivory fresh wax tongues welded to fresh propolis collar",       108),
    ("stage_2",   "Stage 2 · 3-Comb Start",       "3 parallel plates with first warm amber brood core at center",           128),
    ("stage_3",   "Stage 3 · 5-Comb Colony",      "5 parallel plates — golden honey arch & pollen band emerge",             155),
    ("stage_4",   "Stage 4 · Thriving 5-Comb",    "Deeper 5-plate teardrop with inter-comb wax burr bridges",               180),
    ("stage_5",   "Stage 5 · Expanding 7-Comb",   "Outer plates 1 & 7 bud cleanly — all 7 parallel plates present",         205),
    ("stage_6",   "Stage 6 · Mature Fortress ★",  "Full 1x2 7-plate comb w/ puffed honey crown & golden drips",             230),
    ("stage_7",   "Stage 7 · Swarming Prep",      "Mature fortress + 3 hanging peanut Queen Cups & festoon beard",          265),
    ("raided",    "Raided · Honey Badger Gash",   "Clawed tear exposing rich glistening honeycombs & dripping amber",        90),
    ("abandoned", "Abandoned · Empty Wax",        "Dry weathered pale khaki-grey empty combs (0 bees, safe beeswax)",         0),
]

CAVITY_STAGES = [
    ("stage_1",   "Cavity 1 · Starter Cavern",    "2 small pale-ivory wax tongues hanging from upper heartwood roof",        42),
    ("stage_3",   "Cavity 3 · Growing 3-Comb",    "3 parallel cavity combs filling upper hollow with brood & pollen",        68),
    ("stage_5",   "Cavity 5 · Packed 5-Comb",     "5 tight cavity combs expanding down the dark hollowed trunk",             96),
    ("stage_6",   "Cavity 6 · Mature Hollow ★",   "Full 1x2 5-plate honey fortress — Queen safely brooding inside!",        122),
    ("stage_7",   "Cavity 7 · Swarming Hollow",   "Mature cavity combs + peanut Queen Cups & dense entrance bearding",      150),
    ("raided",    "Cavity Raided · Clawed Open",  "Smashed outer combs & dripping honey inside torn heartwood cavern",       48),
    ("abandoned", "Cavity Abandoned · Dry Wax",   "Weathered empty grey-khaki combs inside silent hollow trunk (0 bees)",     0),
]


# =============================================================================
# CRISP 16x16 MINECRAFT PIXEL-ART TEXTURE ATLAS (256x256, 16 tiles of 64x64 / crisp 16-px cells!)
# =============================================================================
# Tile index grid (4x4 tiles, each 32x32 crisp texels inside a 128x128 lossless PNG atlas!):
#   0: capped_honey       1: pollen_band        2: brood_heart        3: fresh_wax_rim
#   4: propolis_collar    5: honey_drip         6: queen_cup          7: abandoned_wax
#   8: acacia_bark        9: baobab_bark       10: hollow_heartwood  11: entrance_slit
#  12: raided_honey      13: burr_wax          14: bark_cut_rim      15: savanna_leaf
ATLAS_TILES = {
    "capped_honey":    (0, 0),
    "pollen_band":     (1, 0),
    "brood_heart":     (2, 0),
    "fresh_wax_rim":   (3, 0),
    "propolis_collar": (0, 1),
    "honey_drip":      (1, 1),
    "queen_cup":       (2, 1),
    "abandoned_wax":   (3, 1),
    "acacia_bark":     (0, 2),
    "baobab_bark":     (1, 2),
    "hollow_heartwood":(2, 2),
    "entrance_slit":   (3, 2),
    "raided_honey":    (0, 3),
    "burr_wax":        (1, 3),
    "bark_cut_rim":    (2, 3),
    "savanna_leaf":    (3, 3),
}


def build_hive_atlas():
    """Builds a crisp 128x128 (4x4 grid of 32x32 pixel-art tiles) RGBA beehive & bark texture atlas."""
    W = 128
    rows = [[(0, 0, 0, 255)] * W for _ in range(W)]

    def set_tile(name, fn):
        tx, ty = ATLAS_TILES[name]
        x0, y0 = tx * 32, ty * 32
        for j in range(32):
            for i in range(32):
                # Crisp 16x16 Minecraft voxel resolution (each logical pixel = 2x2 texels for crisp hex detail!)
                col = fn(i, j)
                r, g, b = col[:3]
                a = col[3] if len(col) > 3 else 255
                rows[y0 + j][x0 + i] = (
                    max(0, min(255, int(r))),
                    max(0, min(255, int(g))),
                    max(0, min(255, int(b))),
                    max(0, min(255, int(a))),
                )

    def hex_cell(i, j):
        """Crisp staggered Minecraft-friendly 4x4 honeycomb cell lattice returning (is_wall, cell_id, local_r)."""
        row = j // 4
        off = 2 if (row % 2) else 0
        col = (i + off) // 4
        li = (i + off) % 4
        lj = j % 4
        is_wall = (li == 0) or (lj == 0) or (li == 3 and lj == 3)
        cid = int(hash3(col, row, 17) * 997)
        return is_wall, cid, (li, lj)

    # 0: Capped Honey Crown (puffed pale-gold wax caps + warm amber cell walls)
    def t_capped_honey(i, j):
        wall, cid, (li, lj) = hex_cell(i, j)
        h = hash3(cid, 3, 9)
        if wall:
            return mix((198, 138, 32), (222, 166, 46), h)
        if li == 1 and lj == 1:
            return mix((254, 232, 128), (255, 242, 164), h)  # puffed wax cap highlight!
        return mix((238, 194, 68), (248, 212, 92), h)

    # 1: Savanna Pollen Crescent (multicolored marigold, saffron, tangerine & pale cream pollen cells!)
    def t_pollen(i, j):
        wall, cid, (li, lj) = hex_cell(i, j)
        h = hash3(cid, 11, 23)
        if wall:
            return (162, 102, 24)
        palette = [(244, 168, 28), (234, 126, 22), (250, 206, 56), (208, 104, 24), (240, 186, 64)]
        c = palette[cid % len(palette)]
        if li == 1 and lj == 1:
            return mix(c, (255, 234, 148), 0.35)
        return mix(c, (120, 62, 14), 0.15 * h)

    # 2: Brood Heart (aged amber-mahogany domed pupae caps + occasional pearly open larva cell!)
    def t_brood(i, j):
        wall, cid, (li, lj) = hex_cell(i, j)
        h = hash3(cid, 31, 7)
        if wall:
            return (92, 48, 18)
        if cid % 9 == 0:
            # Open dark cell with curled pearly cream larva!
            if (li, lj) in ((1, 2), (2, 2), (2, 1)):
                return (236, 226, 198)
            return (46, 24, 12)
        # Warm domed tan-ochre pupa cap
        base = mix((158, 92, 32), (186, 118, 44), h)
        if li == 1 and lj == 1:
            return mix(base, (218, 158, 76), 0.45)
        return base

    # 3: Fresh Ivory Buttercream Wax Bottom Rim (open clean white-gold wax cells)
    def t_fresh_wax(i, j):
        wall, cid, (li, lj) = hex_cell(i, j)
        h = hash3(cid, 5, 41)
        if wall:
            return mix((246, 230, 164), (254, 242, 192), h)
        return mix((218, 190, 108), (234, 208, 130), h)

    # 4: Propolis Collar (dark sticky mahogany tree-resin glue)
    def t_propolis(i, j):
        h = hash3(i // 2, j // 2, 53)
        return mix((58, 30, 16), (96, 50, 24), h)

    # 5: Glistening Golden Honey Drip
    def t_drip(i, j):
        h = hash3(i // 2, j // 2, 61)
        if (i % 8) in (2, 3) and j < 22:
            return (255, 224, 96)
        return mix((226, 148, 16), (248, 188, 32), h)

    # 6: Peanut-Shaped Queen Swarm Cup (dimpled pale ochre wax peanut!)
    def t_queen_cup(i, j):
        dimple = ((i // 2 + j // 2) % 2 == 0)
        h = hash3(i // 2, j // 2, 71)
        c = mix((208, 154, 62), (236, 192, 96), h)
        return mix(c, (158, 104, 34), 0.28 if dimple else 0.0)

    # 7: Abandoned Weathered Dry Khaki-Grey Wax
    def t_abandoned(i, j):
        wall, cid, _ = hex_cell(i, j)
        h = hash3(cid, 83, 19)
        if wall:
            return mix((148, 138, 114), (168, 158, 134), h)
        return mix((82, 74, 58), (104, 96, 76), h)

    # 8: Savanna Acacia / Camel Thorn Bark (deep vertical bark fissures!)
    def t_acacia_bark(i, j):
        col = i // 2
        row = j // 2
        furrow = (col % 4 == 0) or (col % 4 == 3 and hash3(col, row // 2, 12) > 0.65)
        h = hash3(col, row, 91)
        if furrow:
            return mix((56, 42, 30), (74, 56, 40), h)
        return mix((102, 78, 56), (132, 104, 76), h)

    # 9: Smooth Silver-Taupe Baobab Bark
    def t_baobab_bark(i, j):
        h = hash3(i // 2, j // 2, 97)
        wrinkle = (j // 2) % 5 == 0 and h > 0.45
        if wrinkle:
            return (94, 84, 78)
        return mix((134, 120, 108), (158, 144, 130), h)

    # 10: Dark Hollowed Heartwood Cavern Interior
    def t_hollow(i, j):
        h = hash3(i // 2, j // 2, 103)
        streak = (i // 2) % 3 == 0
        return mix((38, 24, 16), (62, 40, 24), 0.35 * h + (0.25 if streak else 0.0))

    # 11: Pitch-Dark Cavity Entrance Slit
    def t_slit(i, j):
        return (14, 10, 8)

    # 12: Raided Glowing Exposed Liquid Honey Comb
    def t_raided(i, j):
        wall, cid, (li, lj) = hex_cell(i, j)
        h = hash3(cid, 44, 77)
        if wall:
            return (186, 118, 18)
        if li == 1 and lj == 1:
            return (255, 224, 88)
        return mix((232, 146, 12), (252, 188, 28), h)

    # 13: Burr-Comb Wax Bridge
    def t_burr(i, j):
        h = hash3(i // 2, j // 2, 109)
        return mix((216, 178, 92), (242, 214, 128), h)

    # 14: Exposed Wood Rim
    def t_cut_rim(i, j):
        h = hash3(i // 2, j // 2, 113)
        return mix((116, 84, 52), (144, 108, 68), h)

    # 15: Savanna Acacia Foliage Accent
    def t_leaf(i, j):
        h = hash3(i // 2, j // 2, 127)
        return mix((92, 112, 42), (124, 144, 56), h)

    set_tile("capped_honey", t_capped_honey)
    set_tile("pollen_band", t_pollen)
    set_tile("brood_heart", t_brood)
    set_tile("fresh_wax_rim", t_fresh_wax)
    set_tile("propolis_collar", t_propolis)
    set_tile("honey_drip", t_drip)
    set_tile("queen_cup", t_queen_cup)
    set_tile("abandoned_wax", t_abandoned)
    set_tile("acacia_bark", t_acacia_bark)
    set_tile("baobab_bark", t_baobab_bark)
    set_tile("hollow_heartwood", t_hollow)
    set_tile("entrance_slit", t_slit)
    set_tile("raided_honey", t_raided)
    set_tile("burr_wax", t_burr)
    set_tile("bark_cut_rim", t_cut_rim)
    set_tile("savanna_leaf", t_leaf)

    return rows, W, W


# =============================================================================
# STRICTLY ADDITIVE TYPE A HANGING OPEN PARALLEL COMB BUILDER
# =============================================================================
def _teardrop_half_widths(y, y_top, y_bot, max_rx, max_rz):
    if y > y_top or y < y_bot:
        return 0.0, 0.0
    t = (y_top - y) / max(0.05, y_top - y_bot)
    if t < 0.34:
        prof = 0.54 + 0.46 * math.sin((t / 0.34) * math.pi * 0.5)
    else:
        prof = math.pow(max(0.0, math.cos(((t - 0.34) / 0.66) * math.pi * 0.5)), 0.72)
    return max_rx * prof, max_rz * prof


def build_hanging_stage(stage_id):
    """Returns {'boxes': [...], 'curtain_slots': [...], 'envelope': {...}} for any Type A stage.
    Every box is [cx, cy, cz, sx, sy, sz, tile_name] in block units (1.0 = 16 px).
    Growth is STRICTLY ADDITIVE from Stage 1 -> Stage 7!
    """
    boxes = []

    def add(cx, cy, cz, sx, sy, sz, tile):
        boxes.append([round(cx, 4), round(cy, 4), round(cz, 4), round(sx, 4), round(sy, 4), round(sz, 4), tile])

    # Overhead Savanna Acacia Limb (context branch above the 1x2 hive footprint)
    add(0.0,  1.10,  0.00, 2.30, 0.34, 0.38, "acacia_bark")
    add(-0.62, 1.18, 0.04, 0.85, 0.18, 0.32, "acacia_bark")
    add( 0.68, 1.05,-0.04, 0.78, 0.24, 0.30, "acacia_bark")
    add( 0.08, 1.28, 0.02, 1.10, 0.08, 0.26, "acacia_bark")

    # Stage geometry parameters (monotonically growing plate count, depth & width!)
    stage_cfg = {
        "stage_0":   {"plates": [],                 "depth": 0.00, "rx": 0.28, "rz": 0.28, "h_biv": 0.72, "collar": 0.34},
        "stage_1":   {"plates": [2, 3],             "depth": 0.48, "rx": 0.26, "rz": 0.24, "collar": 0.42},
        "stage_2":   {"plates": [2, 3, 4],          "depth": 0.78, "rx": 0.33, "rz": 0.32, "collar": 0.50},
        "stage_3":   {"plates": [1, 2, 3, 4, 5],    "depth": 1.04, "rx": 0.39, "rz": 0.40, "collar": 0.58},
        "stage_4":   {"plates": [1, 2, 3, 4, 5],    "depth": 1.28, "rx": 0.43, "rz": 0.44, "collar": 0.64},
        "stage_5":   {"plates": [0, 1, 2, 3, 4, 5, 6], "depth": 1.44, "rx": 0.45, "rz": 0.48, "collar": 0.68},
        "stage_6":   {"plates": [0, 1, 2, 3, 4, 5, 6], "depth": 1.62, "rx": 0.48, "rz": 0.52, "collar": 0.74},
        "stage_7":   {"plates": [0, 1, 2, 3, 4, 5, 6], "depth": 1.64, "rx": 0.48, "rz": 0.52, "collar": 0.74, "queen_cups": True},
        "raided":    {"plates": [0, 1, 2, 3, 4, 5, 6], "depth": 1.62, "rx": 0.48, "rz": 0.52, "collar": 0.74, "raided": True},
        "abandoned": {"plates": [0, 1, 2, 3, 4, 5, 6], "depth": 1.60, "rx": 0.48, "rz": 0.52, "collar": 0.72, "abandoned": True},
    }[stage_id]

    y_top = 0.84
    # Dark-mahogany propolis collar welding hive to branch underside
    cw = stage_cfg["collar"]
    add(0.0, 0.90, 0.0, cw, 0.12, cw * 1.06, "propolis_collar")
    if stage_id != "stage_0":
        add(0.0, 0.82, 0.0, cw * 1.12, 0.08, cw * 1.16, "propolis_collar")

    # 7 parallel crescent plates (2 px thick w/ ~0.8 px bee-space channels -> crisp 1x2 footprint!)
    plate_pitch = 2.42 * PX
    plate_thick = 1.68 * PX
    max_depth = stage_cfg["depth"]
    max_rx = stage_cfg["rx"]
    max_rz = stage_cfg["rz"]
    is_abandoned = stage_cfg.get("abandoned", False)
    is_raided = stage_cfg.get("raided", False)

    for p_idx in stage_cfg["plates"]:
        z_off = (p_idx - 3) * plate_pitch
        dist_r = abs(p_idx - 3) / 3.0  # 0 center -> 1 outer
        # Outer plates grow slightly shorter & narrower into a rounded crescent teardrop
        p_top = y_top - dist_r * dist_r * 0.12
        p_bot = (y_top - max_depth) + dist_r * dist_r * (max_depth * 0.28)
        if stage_id == "stage_1":
            # Stage 1: two small baby wax tongues centered symmetrically
            z_off = (-0.5 if p_idx == 2 else 0.5) * plate_pitch
            p_top = y_top - 0.02
            p_bot = y_top - max_depth

        slices = max(4, int(round((p_top - p_bot) / 0.145)))
        dy = (p_top - p_bot) / slices

        for s in range(slices):
            yc = p_top - (s + 0.5) * dy
            rx, rz = _teardrop_half_widths(yc, y_top, y_top - max_depth, max_rx, max_rz)
            z_norm = min(0.96, abs(z_off) / max(0.06, rz))
            chord = math.sqrt(max(0.0, 1.0 - z_norm * z_norm))
            w_x = max(0.11, rx * 2.0 * chord)
            if w_x < 0.12:
                continue

            t_vert = (p_top - yc) / max(0.08, p_top - p_bot)

            # Raided clawed gash: chew a jagged diagonal scoop out of front-right outer 3 plates!
            x_shift = 0.0
            raided_edge = False
            if is_raided and p_idx >= 4 and 0.18 < t_vert < 0.78:
                # Carve deep claw notch on +X side exposing glistening liquid honey inside!
                cut = 0.55 if p_idx >= 5 else 0.34
                old_w = w_x
                w_x = max(0.10, w_x * (1.0 - cut))
                x_shift = -(old_w - w_x) * 0.5
                raided_edge = True

            # Concentric Biological Comb Zones
            if is_abandoned:
                # Slightly tattered scalloped bottom on abandoned dry wax
                if t_vert > 0.85 and (p_idx + s) % 2 == 0:
                    w_x *= 0.72
                tile = "abandoned_wax"
            elif raided_edge:
                tile = "raided_honey"
            elif stage_id == "stage_1":
                tile = "fresh_wax_rim"
            elif stage_id == "stage_2":
                tile = "brood_heart" if (0.28 < t_vert < 0.68 and p_idx == 3) else "fresh_wax_rim"
            else:
                if t_vert < 0.25:
                    tile = "capped_honey"
                elif t_vert < 0.41:
                    tile = "pollen_band"
                elif t_vert > 0.82:
                    tile = "fresh_wax_rim"
                else:
                    tile = "brood_heart"

            add(x_shift, yc, z_off, w_x, dy * 1.03, plate_thick, tile)

            # Puffed golden capped honey crown + subtle golden honey drips on mature hives (Stage 5-7 & Raided)!
            if not is_abandoned and tile == "capped_honey" and max_depth >= 1.40 and w_x > 0.24:
                add(x_shift, yc, z_off, w_x * 0.82, dy * 0.72, plate_thick * 1.18, "capped_honey")

    # Inter-plate burr-comb wax bridges on Stage 4+ (welds parallel plates organically!)
    if max_depth >= 1.25 and not is_abandoned:
        for p_idx in range(1, 6):
            if p_idx in stage_cfg["plates"] and (p_idx + 1) in stage_cfg["plates"]:
                zm = ((p_idx - 3) + 0.5) * plate_pitch
                add(0.10 * (1 if p_idx % 2 else -1), 0.52, zm, 0.12, 0.10, plate_pitch * 0.55, "burr_wax")

    # Subtle glistening golden honey drips on Stage 6-7 & heavy drips on Raided!
    if stage_id in ("stage_6", "stage_7"):
        add( 0.24, 0.34,  plate_pitch * 1.5, 0.05, 0.14, 0.05, "honey_drip")
        add(-0.22, 0.28, -plate_pitch * 1.5, 0.05, 0.12, 0.05, "honey_drip")
    elif is_raided:
        add( 0.16, 0.18,  plate_pitch * 2.1, 0.07, 0.26, 0.07, "honey_drip")
        add( 0.06,-0.12,  plate_pitch * 2.5, 0.06, 0.28, 0.06, "honey_drip")
        add( 0.22,-0.34,  plate_pitch * 1.6, 0.06, 0.22, 0.06, "honey_drip")

    # Stage 7 Signature: 3 Peanut-Shaped Hanging Queen Swarm Cells along the bottom buttercream rim!
    if stage_cfg.get("queen_cups"):
        y_rim = y_top - max_depth
        for qx, qz in ((-0.16, 0.0), (0.14, plate_pitch), (0.02, -plate_pitch)):
            add(qx, y_rim - 0.05, qz, 0.11, 0.16, 0.11, "queen_cup")
            add(qx, y_rim - 0.14, qz, 0.08, 0.08, 0.08, "queen_cup")

    # Generate exact shingled bee curtain anchor slots around THIS stage's real outer envelope!
    bee_count = next(n for sid, _, _, n in HANGING_STAGES if sid == stage_id)
    y_bot_env = (y_top - stage_cfg["h_biv"]) if stage_id == "stage_0" else (y_top - max_depth)
    if stage_cfg.get("queen_cups"):
        y_bot_env -= 0.16  # festoon beard hangs cleanly over the swarming bottom rim!
    slots = _generate_curtain_slots(
        count=bee_count,
        y_top=y_top - 0.05,
        y_bot=y_bot_env + 0.04,
        max_rx=max_rx,
        max_rz=max_rz,
        is_bivouac=(stage_id == "stage_0"),
        raided=is_raided,
    )

    return {
        "id": stage_id,
        "type": "hanging",
        "boxes": boxes,
        "curtain_slots": slots,
        "bee_count": bee_count,
        "y_top": y_top,
        "y_bot": y_bot_env,
    }


# =============================================================================
# TYPE B — HOLLOW TREE CAVITY HIVE (EXTERIOR BARK + 1x2 INTERIOR CUTAWAY!)
# =============================================================================
def build_cavity_stage(stage_id, bark="acacia"):
    """Builds Type B Hollow Tree Cavity Hive:
      - Full 1x2 tree trunk shell with front-cutaway (+Z open) OR full exterior bark entrance face!
      - 5 tightly packed parallel cavity combs growing strictly additively inside the dark heartwood cavern.
      - Exterior propolis resin knot + pitch-dark entrance slit + golden wax landing apron!
    """
    bark_tile = "baobab_bark" if bark == "baobab" else "acacia_bark"
    boxes = []
    exterior_front_boxes = []  # toggleable front bark door so user can inspect BOTH Exterior Bark AND Interior Cutaway!

    def add(cx, cy, cz, sx, sy, sz, tile, ext_only=False):
        item = [round(cx, 4), round(cy, 4), round(cz, 4), round(sx, 4), round(sy, 4), round(sz, 4), tile]
        if ext_only:
            exterior_front_boxes.append(item)
        else:
            boxes.append(item)

    # 1x2 Hollowed Trunk Shell (X in [-0.62..+0.62], Y in [-1.0..+1.0], Z in [-0.62..+0.62])
    # Solid back wall (-Z), left wall (-X), right wall (+X), top roof (+Y), bottom floor (-Y)
    add( 0.00,  0.00, -0.52, 1.24, 2.04, 0.20, bark_tile)          # outer back bark
    add( 0.00,  0.00, -0.40, 0.92, 1.84, 0.06, "hollow_heartwood") # dark inner back wall
    add(-0.52,  0.00,  0.00, 0.20, 2.04, 1.24, bark_tile)          # outer left bark
    add(-0.40,  0.00,  0.00, 0.06, 1.84, 0.90, "hollow_heartwood") # inner left wall
    add( 0.52,  0.00,  0.00, 0.20, 2.04, 1.24, bark_tile)          # outer right bark
    add( 0.40,  0.00,  0.00, 0.06, 1.84, 0.90, "hollow_heartwood") # inner right wall
    add( 0.00,  0.96,  0.00, 1.24, 0.16, 1.24, bark_tile)          # trunk cap above cavity
    add( 0.00,  0.86,  0.00, 0.90, 0.06, 0.90, "hollow_heartwood") # dark ceiling
    add( 0.00, -0.96,  0.00, 1.24, 0.16, 1.24, bark_tile)          # trunk floor below cavity
    add( 0.00, -0.86,  0.00, 0.90, 0.06, 0.90, "hollow_heartwood") # dark cavern floor
    # Clean cutaway wood rims on the open +Z face
    add(-0.47,  0.00,  0.54, 0.12, 2.00, 0.10, "bark_cut_rim")
    add( 0.47,  0.00,  0.54, 0.12, 2.00, 0.10, "bark_cut_rim")

    # Toggleable Exterior Front Bark Face (+Z) w/ Sculpted Propolis Knot, Pitch-Dark Entrance Slit & Golden Wax Apron!
    add( 0.00,  0.52,  0.52, 1.04, 0.98, 0.20, bark_tile, ext_only=True)
    add( 0.00, -0.58,  0.52, 1.04, 0.86, 0.20, bark_tile, ext_only=True)
    add(-0.34, -0.06,  0.52, 0.36, 0.32, 0.20, bark_tile, ext_only=True)
    add( 0.34, -0.06,  0.52, 0.36, 0.32, 0.20, bark_tile, ext_only=True)
    # Dark mahogany propolis resin knot framing entrance slit
    add( 0.00,  0.08,  0.61, 0.44, 0.10, 0.08, "propolis_collar", ext_only=True)
    add(-0.19, -0.06,  0.61, 0.10, 0.28, 0.08, "propolis_collar", ext_only=True)
    add( 0.19, -0.06,  0.61, 0.10, 0.28, 0.08, "propolis_collar", ext_only=True)
    # Pitch-dark entrance slit
    add( 0.00, -0.06,  0.56, 0.28, 0.20, 0.12, "entrance_slit", ext_only=True)
    # Worn golden-wax landing apron lip!
    add( 0.00, -0.19,  0.64, 0.38, 0.08, 0.12, "burr_wax", ext_only=True)

    # Interior 5 Tightly Spaced Parallel Cavity Combs (X-stacked or Z-stacked; X-stacked lets cutaway show all 5 plates cleanly!)
    cfg = {
        "stage_1":   {"plates": [1, 2],          "depth": 0.56},
        "stage_3":   {"plates": [1, 2, 3],       "depth": 1.02},
        "stage_5":   {"plates": [0, 1, 2, 3, 4], "depth": 1.38},
        "stage_6":   {"plates": [0, 1, 2, 3, 4], "depth": 1.56},
        "stage_7":   {"plates": [0, 1, 2, 3, 4], "depth": 1.58, "queen_cups": True},
        "raided":    {"plates": [0, 1, 2, 3, 4], "depth": 1.54, "raided": True},
        "abandoned": {"plates": [0, 1, 2, 3, 4], "depth": 1.52, "abandoned": True},
    }[stage_id]

    y_top = 0.82
    add(0.0, 0.81, 0.0, 0.74, 0.08, 0.72, "propolis_collar")

    plate_pitch = 2.60 * PX
    plate_thick = 1.75 * PX
    max_depth = cfg["depth"]
    is_abandoned = cfg.get("abandoned", False)
    is_raided = cfg.get("raided", False)

    for p_idx in cfg["plates"]:
        # Arrange 5 combs side-by-side along X so looking into the front cutaway reveals all 5 parallel comb lanes!
        x_off = (p_idx - 2) * plate_pitch
        dist_r = abs(p_idx - 2) / 2.0
        p_bot = (y_top - max_depth) + dist_r * dist_r * 0.22
        slices = max(4, int(round((y_top - p_bot) / 0.16)))
        dy = (y_top - p_bot) / slices
        for s in range(slices):
            yc = y_top - (s + 0.5) * dy
            t_v = (y_top - yc) / max(0.10, y_top - p_bot)
            z_span = 0.72 * (0.94 - 0.34 * max(0.0, t_v - 0.55))
            z_shift = 0.0
            raided_edge = False
            if is_raided and p_idx >= 3 and 0.20 < t_v < 0.78:
                z_span *= 0.55
                z_shift = -0.16
                raided_edge = True
            if is_abandoned:
                tile = "abandoned_wax"
            elif raided_edge:
                tile = "raided_honey"
            elif stage_id == "stage_1":
                tile = "fresh_wax_rim"
            else:
                if t_v < 0.28:
                    tile = "capped_honey"
                elif t_v < 0.44:
                    tile = "pollen_band"
                elif t_v > 0.84:
                    tile = "fresh_wax_rim"
                else:
                    tile = "brood_heart"
            add(x_off, yc, z_shift, plate_thick, dy * 1.03, z_span, tile)

    if is_raided:
        add(0.18, 0.05, 0.14, 0.06, 0.24, 0.06, "honey_drip")
        add(0.04,-0.25, 0.18, 0.06, 0.22, 0.06, "honey_drip")
    if cfg.get("queen_cups"):
        yr = y_top - max_depth
        add(-0.14, yr - 0.04, 0.10, 0.10, 0.15, 0.10, "queen_cup")
        add( 0.14, yr - 0.05, 0.04, 0.10, 0.15, 0.10, "queen_cup")

    # Interior nurse bees clinging across the cavity combs + exterior entrance guards on the golden apron!
    bee_count = next(n for sid, _, _, n in CAVITY_STAGES if sid == stage_id)
    int_slots = []
    ext_slots = []
    if bee_count > 0:
        rng = random.Random(7700 + bee_count)
        n_ext = min(26 if stage_id == "stage_7" else 12, max(4, bee_count // 6))
        n_int = max(0, bee_count - n_ext)
        # Interior comb nurses perched on the front edges & outer faces of the 5 combs
        for i in range(n_int):
            p_idx = cfg["plates"][i % len(cfg["plates"])]
            x_off = (p_idx - 2) * plate_pitch + rng.uniform(-0.04, 0.04)
            y = rng.uniform(y_top - max_depth + 0.10, y_top - 0.10)
            z = 0.34 + rng.uniform(-0.06, 0.06)
            int_slots.append({
                "pos": [round(x_off, 4), round(y, 4), round(z, 4)],
                "norm": [round(rng.uniform(-0.2, 0.2), 3), 0.0, 1.0],
                "yaw_j": round(rng.uniform(-0.45, 0.45), 3),
                "phase": round(rng.uniform(0, 6.28), 3),
            })
        # Exterior entrance guards & warm bearding cluster right around the golden apron lip!
        for i in range(n_ext):
            if i < 4:
                # Guards right on the golden landing apron lip
                gx = -0.13 + (i / 3.0) * 0.26
                gy = -0.14
                gz = 0.68
            else:
                gx = rng.uniform(-0.24, 0.24)
                gy = rng.uniform(-0.56 if stage_id == "stage_7" else -0.34, 0.06)
                gz = 0.65 + (0.02 if i % 2 else 0.0)
            ext_slots.append({
                "pos": [round(gx, 4), round(gy, 4), round(gz, 4)],
                "norm": [0.0, 0.0, 1.0],
                "yaw_j": round(rng.uniform(-0.40, 0.40), 3),
                "phase": round(rng.uniform(0, 6.28), 3),
            })

    return {
        "id": stage_id,
        "type": "cavity",
        "bark": bark,
        "boxes": boxes,
        "exterior_front_boxes": exterior_front_boxes,
        "interior_slots": int_slots,
        "exterior_slots": ext_slots,
        "bee_count": bee_count,
        "has_queen": (not is_abandoned and stage_id != "stage_1"),
    }


def _generate_curtain_slots(count, y_top, y_bot, max_rx, max_rz, is_bivouac=False, raided=False):
    """Exact area-equalized shingled bee anchor slots wrapping a hanging teardrop envelope."""
    if count <= 0:
        return []
    rng = random.Random(20261207 + count)
    samples = 100
    cdf = [0.0] * (samples + 1)
    ys = [0.0] * (samples + 1)
    tot = 0.0
    for i in range(samples + 1):
        y = y_bot + (i / samples) * (y_top - y_bot)
        ys[i] = y
        rx, rz = _teardrop_half_widths(y, y_top + 0.06, y_bot - 0.04, max_rx, max_rz)
        circ = math.pi * (3.0 * (rx + rz) - math.sqrt(max(1e-6, (3.0 * rx + rz) * (rx + 3.0 * rz))))
        if i > 0:
            tot += circ
        cdf[i] = tot

    golden = math.pi * (3.0 - math.sqrt(5.0))
    slots = []
    for i in range(count):
        target = ((i + 0.5) / count) * tot
        lo, hi = 0, samples
        while lo < hi:
            mid = (lo + hi) >> 1
            if cdf[mid] < target:
                lo = mid + 1
            else:
                hi = mid
        idx = max(1, lo)
        span = max(1e-6, cdf[idx] - cdf[idx - 1])
        frac = (target - cdf[idx - 1]) / span
        y = max(y_bot, min(y_top, ys[idx - 1] + frac * (ys[idx] - ys[idx - 1]) + rng.uniform(-0.015, 0.015)))
        theta = i * golden + rng.uniform(-0.18, 0.18)

        # On Raided hives, keep the clawed front-right honey gash visible so players see the torn comb!
        if raided and y < 0.45 and y > -0.45:
            ang_d = math.atan2(math.sin(theta - 0.65), math.cos(theta - 0.65))
            if abs(ang_d) < 0.85:
                theta += 0.95 if ang_d >= 0 else -0.95

        rx, rz = _teardrop_half_widths(y, y_top + 0.06, y_bot - 0.04, max_rx, max_rz)
        rxU, rzU = _teardrop_half_widths(min(y_top + 0.04, y + 0.03), y_top + 0.06, y_bot - 0.04, max_rx, max_rz)
        rxD, rzD = _teardrop_half_widths(max(y_bot - 0.02, y - 0.03), y_top + 0.06, y_bot - 0.04, max_rx, max_rz)

        ct, st = math.cos(theta), math.sin(theta)
        layer = (0.018 if is_bivouac else 0.028) + (i % 2) * 0.015
        px = (rx + layer) * ct
        pz = (rz + layer) * st

        drdy = ((rxU - rxD) * ct * ct + (rzU - rzD) * st * st) / 0.06
        nx = ct / max(0.06, rx)
        ny = -drdy * 1.25
        nz = st / max(0.06, rz)
        nl = math.hypot(nx, ny, nz) or 1.0
        nx, ny, nz = nx / nl, ny / nl, nz / nl

        slots.append({
            "pos": [round(px, 4), round(y, 4), round(pz, 4)],
            "norm": [round(nx, 3), round(ny, 3), round(nz, 3)],
            "yaw_j": round(rng.uniform(-0.36, 0.36), 3),
            "phase": round(rng.uniform(0.0, 6.283), 3),
            "launch_rank": round(rng.random() * 0.7 + (0.0 if y < 0.22 else 0.3), 3),
        })
    slots.sort(key=lambda s: s["launch_rank"])
    return slots


def _summary():
    rows, w, h = build_hive_atlas()
    print(f"Hive texture atlas: {w}x{h} ({len(ATLAS_TILES)} crisp pixel-art tiles)")
    for sid, label, _, _ in HANGING_STAGES:
        st = build_hanging_stage(sid)
        print(f"  [Hanging] {sid:10s}: {len(st['boxes']):3d} boxes, {st['bee_count']:3d} shingled 26c bee slots")
    for sid, label, _, _ in CAVITY_STAGES:
        st = build_cavity_stage(sid)
        print(f"  [Cavity]  {sid:10s}: {len(st['boxes']):3d} int + {len(st['exterior_front_boxes']):2d} ext boxes, {st['bee_count']:3d} bee slots")


if __name__ == "__main__":
    _summary()
