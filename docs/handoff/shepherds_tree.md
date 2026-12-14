# Handoff: Shepherd's Tree (*Boscia albitrunca*) — Biome #1 Shade Tree Pack

- **Status:** Ready for Claude (Approved by user 2026-12-13, `shepherds_tree_studio.html` v2 + `shepherds_tree_trunk_studio.html` v3 Unified `16 px + 8 px` Trunk & Planar Y-Arch Branches!)
- **Branch:** `neon/studio`
- **Primary Biome:** Biome #1 · Golden Grass Plains (`antcolonies:dry_savanna`)
- **Generator & Verifier:** `tools/shepherds_tree_export.js` (`node tools/shepherds_tree_export.js game` → **`VERIFY PASS: 0 errors`**, `16` PNGs, `28` block models, `9` item models, `9` blockstates, plus canonical specs at `assets/antcolonies/trees/shepherds_tree_specs.json`)

## 1. Approved Visual Look (Option A Locked)
- **Living Bark (Option A · Kalahari Warm Ivory):** Smooth fluted pale chalk-ivory (`#E2D8C6` base, `#EFE8D9` highlight, `#C8BCA8` shadow, subtle `#B3A691` warm-taupe weathering scars) — **zero black birch dashes** and **all-around continuous bark** (`shepherds_tree_bark` + `shepherds_tree_bark_top`, **zero dark pith holes** on living trunks, limbs, or dead snags!). Only player-placed cut `shepherds_tree_log` uses `shepherds_tree_log_top`.
- **Evergreen Canopy (Option A · Drought-Hardy Deep Olive):** Dense small leathery evergreen olive leaves (`#364A1E` → `#728B3F`, RGB edge-bled for halo-free `minecraft:cutout_mipped` mipmaps) with subtle sunlit first-flush tips (`shepherds_tree_leaves_flush`, `#92A852`) on exposed upper sunlit canopy pillows and darker `shepherds_tree_leaves_shade` on the browsed underside. Stays vividly green during drought to create iconic shade oases against the Warm Honey-Bronze (`#B98B42`) Golden Grass Plains!
- **Showstopper Dead Snag (Sun-Bleached Alabaster Ivory):** Explicitly designed to **stick out dramatically in a dry golden grass field** — high-contrast sun-bleached alabaster wood (`#FAF7F0` sunlit ridges, `#EDE7DC` base, crisp `#8D8375` longitudinal weathering cracks) towering **~9.5–10.5 blocks tall** with forked antler limbs, a lightning-split crown spire, and **2–4** scattered `shepherds_tree_fallen_branch` pieces lying in the golden grass around the base.

## 2. Unified Vanilla-Friendly `16 px + 8 px` Architecture & All 6 Lifecycle Stages
Canonical shape parameters and exact `0.5 b` (`8 px`) half-block trunk/branch waypoints live in `savanna/src/main/resources/assets/antcolonies/trees/shepherds_tree_specs.json`:

- **Unified `16 px + 8 px` Scale (v3 Owner Refinement, 2026-12-13):**
  - **Trunk:** Sturdy `1×1` solid ivory wood core stepping cleanly in **monotonic `8 px` (`0.5 b`) half-block leans** — **zero `4 px` (`0.25 b`) micro-stairs and zero mid-trunk S-kinks!**
  - **Branches (`Sculpted Planar Y-Arches`):** Built strictly on the matching **`8 px` (`0.5 b`) half-block grid** (zero `4 px` scale mismatch, zero 3-axis diagonal "tetris blobs"!). Each primary arm sweeps cleanly in a **single vertical plane** (`X-Y` or `Z-Y`, 6-connected face-to-face) and turns outward only at deliberate 2-stage Y-splits.
  - **Drop-In `acacia_limb` Loader Compatibility:** Every `8 px` half-block emits cleanly as a `2×2×2` quarter-block cluster inside `shepherds_tree_limb` (`antcolonies:acacia_limb`) — zero new loader code needed!

| Stage / Form | Height | Crown / Span | Architecture & Gameplay Notes |
| --- | --- | --- | --- |
| **Sapling (`shepherds_tree_seedling`)** | `1.5–2.2 b` | `~0.8 b` | Slender pale ivory whip + compact evergreen olive tuft. |
| **Young** | `5.5–6.5 b` | `4.5–5.5 b` | Slender ivory trunk forking at `y = 2.75 b` into 1 snug evergreen dome. |
| **Mature · Form A (`60%`)** | **`9.5–10.5 b`** | **`10.5–12.0 b`** | **Broad Kalahari Fork:** Flared `shepherds_tree_root` buttresses, sturdy `1×1` ivory trunk with a gentle single-direction `+0.5 b` lean to `y = 3.5 b` before splitting into `4` planar `8 px` Y-arch boughs + `4` billowing evergreen olive pillows. |
| **Mature · Form B (`40%`)** | **`9.2–10.2 b`** | **`10.0–11.5 b`** | **Wind-Swept Shepherd:** Monotonic `8 px` leaning ivory trunk (`0 → +0.5 → +1.0 b` up to `y = 3.5 b`), splitting into `3` cantilevered planar `8 px` Y-arch boughs + an asymmetric sheltering evergreen crown. |
| **Ancient Matriarch** | **`11.2–12.2 b`** | **`12.5–14.0 b`** | Broad `8 px`-buttressed `1.5×1.5 b` fluted `shepherds_tree_wood[ancient=true]` base tapering cleanly to a `1×1` collar + 4 flared roots + 5 planar `8 px` Y-arch boughs & 5 evergreen pillows. |
| **Dead Snag (Showstopper)** | **`9.5–10.5 b`** | **`8.0–9.5 b`** | Towering sun-bleached alabaster sculpture using the exact same bare Form A / Form B / Ancient planar `8 px` Y-arch skeletons (`shepherds_tree_dead_wood` + `shepherds_tree_limb` dead tiles `tile_10`/`tile_11` + `shepherds_tree_root[dead=true]`) with snapped outer tips, a lightning-split crown spire, and `2–4` `shepherds_tree_fallen_branch` pieces around the roots (`r = 1.5–3.8 b`). |
| **Fallen Log** | `5.5–7.5 b` long | — | Solid 6-connected sun-bleached ivory trunk resting in the golden grass with 2–3 snapped upward branches. |

## 3. Mandatory Walkable Shade & Grounding Rules
- **Walkable Browse-Line Shade:** Keep at least one open approach side beneath mature/ancient crowns with **`>= 3.0 blocks`** (`3.2–3.8 b`) of clear headroom so players, kudu, impala, and resting savanna animals can walk straight into the cool shade.
- **Root Drip-Line Grounding:** Replace a small organic `1.5–2.5 b` ring around the trunk base with `antcolonies:ochre_earth` and thin `dry_grass` to ~35% beneath the shaded canopy drip-line (classic browsed shade ring).
- **Acacia V2 Limb Loader Compatibility:** `models/block/shepherds_tree_limb.json` is wired directly to `"loader": "antcolonies:acacia_limb"` with all Shepherd's Tree living, ancient, dead alabaster (`tile_10`), bone-silver (`tile_11`), charred, and evergreen leaf textures ready for 1:1 world-locked `8 px` (`0.5 b`, emitted as `2×2×2` quarter-cubes) 6-connected trunks & planar Y-arch limbs!

## 4. Exported Asset Inventory (`savanna/src/main/resources/assets/antcolonies/`)
- **16 Textures (`textures/block/shepherds_tree_*.png`):** `bark`, `bark_top`, `log_top`, `bark_ancient`, `twig_bark`, `bark_charred`, `dead_bark`, `dead_bark_top`, `dead_silver`, `dead_charred`, `leaves`, `leaves_flush`, `leaves_shade`, `leaves_scorched`, `seedling`, `planks`.
- **9 Blockstates (`blockstates/shepherds_tree_*.json`):** `log`, `wood`, `dead_wood`, `limb`, `root`, `leaves`, `seedling`, `planks`, `fallen_branch`.
- **28 Block Models & 9 Item Models:** All verified 100% Minecraft 1.21.1 legal (`0` errors).
