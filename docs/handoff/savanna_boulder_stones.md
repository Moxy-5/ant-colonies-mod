# Savanna Boulders & Rocks — Dual Stone Texture Redesign (`savanna_stone` + `bushveld_tuff`)

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-13
- **Status:** **Approved by user** (`boulder_texture_variants.html` 5-variant live 3D studio — user approved **Warm Vanilla Stone** + **Deep Bushveld Tuff**, both shipped together!).
- **Exporter & Verifier:** `node tools/deadwood_flats_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`32` PNGs, `31` custom models [`247` legal MC elements], `24` blockstates).

---

## 1. Biome Split (Approved by User)

| Stone Family | Block Prefix | Texture Style | Target Biomes |
|---|---|---|---|
| **Warm Vanilla Stone** | `savanna_stone` / `savanna_boulder` / `savanna_stone_slab` / `savanna_cobbles` | Exact MC 1.21.1 `stone.png` 4-tone pixel map warmed to `#787269`–`#A49D91` (clean 1-Tile Uniform — replaces old diagonal-stripe, lichen-blob, vertical-bar, and tan-foot textures) | **Golden Grass Plains** (`dry_savanna`), **Savanna Woodland & Open Woodland** (and optional **Red-Earth Thornveld**) |
| **Deep Bushveld Tuff** | `bushveld_tuff` / `bushveld_tuff_boulder` / `bushveld_tuff_slab` / `bushveld_tuff_cobbles` | Exact MC 1.21.1 `tuff.png` 5-tone pixel map warmed to calm charcoal-taupe `#57544E`–`#A09B90` (clean 1-Tile Uniform) | **Bleached Deadwood & Boulder Flats** (`deadwood_flats`), **Rocky Boulder Steppe** (`rocky_steppe`), **Floodplains & Riverbanks** (`savanna_floodplain`, `savanna_river`), and **future Giant Kopjes** |

---

## 2. Exported Assets (`savanna/src/main/resources/assets/antcolonies/`)

### A. Warm Vanilla Stone (100% Drop-In Replacement)
- `textures/block/savanna_stone.png` (+ `_lichen.png`, `_streaked.png`, `_dusty.png` all synced to clean Warm Vanilla Stone so existing `savanna_boulder`, `savanna_stone_slab`, and `savanna_cobbles_0..2` models drop in cleanly with zero broken texture references or mismatched ground dust).
- `models/block/savanna_boulder.json` & `blockstates/savanna_boulder.json` (synced with `antcolonies:boulder` loader).

### B. Deep Bushveld Tuff (New Parallel Rock Kit)
- **Texture (`1` PNG):** `textures/block/bushveld_tuff.png` (`16×16` opaque RGBA, 5 clean tones).
- **Block Models (`7` JSONs):**
  - `models/block/bushveld_tuff.json` (`cube_all` solid core & underground bedrock)
  - `models/block/bushveld_tuff_boulder.json` (pre-wired to `"loader": "antcolonies:boulder"` with `particle`, `core`, `lichen`, `streaked`, `dusty` → `antcolonies:block/bushveld_tuff`)
  - `models/block/bushveld_tuff_slab.json` & `bushveld_tuff_slab_top.json`
  - `models/block/bushveld_tuff_cobbles_0.json`, `_1.json`, `_2.json` (exact 3 cobble geometries w/ world-locked 1:1 UVs)
- **Blockstates (`4` JSONs):** `bushveld_tuff.json`, `bushveld_tuff_boulder.json`, `bushveld_tuff_slab.json`, `bushveld_tuff_cobbles.json`
- **Item Models (`3` JSONs):** `bushveld_tuff.json`, `bushveld_tuff_slab.json`, `bushveld_tuff_cobbles.json`

### C. Java Wiring Notes for Claude (`StoneBlocks.java` / `BoulderFeature.java`)
- **Warm Vanilla Stone:** No code change required — pulling the 4 updated `savanna_stone*.png` files updates every existing boulder, slab, and cobble immediately.
- **Deep Bushveld Tuff:** Register parallel `BUSHVELD_TUFF`, `BUSHVELD_TUFF_SLAB`, `BUSHVELD_TUFF_BOULDER` (`BoulderBlock`), and `BUSHVELD_TUFF_COBBLES` (`CobblesBlock`) in `StoneBlocks.java` (same `BoulderModel` `"antcolonies:boulder"` loader — zero new client loader code needed!), and select `bushveld_tuff*` in `BoulderFeature` for `deadwood_flats`, `rocky_steppe`, `savanna_floodplain`, and `savanna_river`.
