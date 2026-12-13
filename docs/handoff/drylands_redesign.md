# Drylands Ground & Grass Redesign — "Warm Honey-Bronze Savanna Sea"

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-13
- **Status:** **Approved by user** (live 3D comparison viewer `drylands_redesign_viewer.html` — user picked Redesign A · Warm Honey-Bronze, Row-Free 4-Plane Star grass model, Seas + Lanes ~68% drift coverage, Tall Savanna Plumes).
- **Generator & Verifier:** `node tools/drylands_redesign_export.js game` / `verify` (`PASS: 0 errors` across `47` PNGs + `33` JSONs, 100% Minecraft 1.21.1 legal).

## 1. Approved Color Palette (`Warm Honey-Bronze`)

Replaces the pale washed-out khaki `#CCB060` turf and pinched orange tufts with a warm, sunlit golden-brown ground + harmonizing ochre/red/stony earth + full-width golden savanna grass that blends seamlessly from deep amber roots into sunlit honey-gold tips:

| Surface / Stage | Approved Hex Values | Notes |
| --- | --- | --- |
| **Golden-Brown Turf (`straw_turf_top`)** | `#B98B42` | Exact vanilla `grass_block_top.png` luminance pattern recolored to rich golden-brown (zero khaki-green cast) |
| **Turf Side Dirt (`straw_turf_side`)** | `#765134` | Warm savanna dirt under ragged `#B98B42` turf overhang |
| **Worn Ochre Rim (`ochre_earth`)** | `#A5713B` | Warm cinnamon-ochre rim bridging turf cleanly into red earth |
| **Red Earth (`red_earth`)** | `#A04E31` | Sun-baked African terracotta clay |
| **Stony Earth (`stony_earth`)** | `#8C775E` | Warm weathered sandstone-gravel earth |
| **Grass `dry` ramp (base → tips)** | `#795221 → #94682A → #B48335 → #CE9F45 → #E4BA5A → #F3D278 → #FCE5A0` | Deep amber-brown roots match shaded turf (zero cutout seam!), rising to sunlit honey-cream tips |
| **Grass `drying` ramp** | `#655E26 → #7D752E → #998A39 → #B89B42 → #D2AE4F → #E8C669 → #F8DF90` | Warm olive-gold base curing to honey-gold tips |
| **Grass `green` ramp** | `#4B6123 → #5E772A → #768F33 → #8FA63E → #A8BC4D → #C2D164 → #DCE582` | Sun-warmed African savanna green |
| **Suggested Biome Effects (`dry_savanna.json`)** | `fog_color: #F0DEBA` (`15785658`), `grass_color: #E4BA5A` (`14989914`), `foliage_color: #9E9654` (`10393172`) | Optional biome polish on Claude's side so horizon haze & tinted burrow rims match `#B98B42` |

*(Note for `tools/drylands/look_paint.py` / `tools/dry_grass_art.py` on `claude/drylands-ground`: either sync `TURF/OCHRE/RED/STONY` there to match these hexes or treat `tools/drylands_redesign_export.js` as the asset source so running `drylands_game.py` / `dry_grass_art.py` later doesn't overwrite the approved textures!)*

## 2. Exported Assets Ready to Take File-by-File from `neon/studio`

All paths are under `savanna/src/main/resources/assets/antcolonies/`:

- **17 Ground & Ragged-Edge Textures (`textures/block/`):**
  - `straw_turf_top.png`, `straw_turf_side.png`, `ochre_earth.png`, `red_earth.png`, `stony_earth.png`
  - `ground_fringe_{turf,ochre,stony}_{0,1,2,c}.png` (12 RGBA edge-bled ragged overlays)
- **30 Wild Savanna Grass Textures (`textures/block/`, 16×16 RGBA w/ RGB edge-bleed for halo-free `cutout_mipped` mipmaps):**
  - `dry_grass_{green,drying,dry}{,_1,_2,_3}.png` (`4` hand-crafted full-width sweeping variants × `3` stages)
  - `tall_dry_grass_{bottom,top}_{green,drying,dry}{,_1,_2}.png` (`3` sweeping variants × `2` halves × `3` stages)
- **31 Block Models + 2 Blockstates + 2 Item Models + 1 Tall Item Icon:**
  - `models/block/dry_grass_tuft.json` — **Row-Free 4-Plane Star**: 4 double-sided full-width planes (`+45°`, `-45°`, `+22.5°`, `-22.5°`, `from/to` cleanly inside `[-2.5, 18.5]`, `shade: false`, `render_type: "minecraft:cutout_mipped"`). Same 8-quad cost as vanilla wheat, seamless golden-field fullness, **zero parallel crop rows from any angle**.
  - `models/block/dry_grass_{green,drying,dry}{,_1,_2,_3}.json` (`12` models)
  - `models/block/tall_dry_grass_{bottom,top}_{green,drying,dry}{,_1,_2}.json` (`18` models)
  - `blockstates/dry_grass.json` (`16` variants per stage: 4 models × 4 yaw rotations)
  - `blockstates/tall_dry_grass.json` (`12` variants per stage/half in identical order for `DoublePlantBlock` sync)
  - `models/item/dry_grass.json`, `models/item/tall_dry_grass.json`, `textures/item/tall_dry_grass.png`
- **Preview & Tool:** `tools/drylands_redesign_export.js`, `references/termites/preview/dry_grass.png`

*(Cleanup note if taking onto `claude/drylands-ground`: older `dry_grass_*_{4,5}.png` and `tall_dry_grass_*_3.png` from Astra V1 are unused by the new 4-short / 3-tall blockstates and can be deleted cleanly.)*

## 3. Worldgen Drift Guidance for Claude ("Sweeping Golden Seas + Open Lanes")

In the current screenshot (`patch_dry_grass_drylands` using vanilla `random_patch` with `xz_spread: 7`), tufts scatter as isolated polka-dots (~20% turf cover). The approved visual feel is **~65–72% turf coverage grouped into connected, shoulder-to-shoulder golden drifts** (so adjacent 4-plane grass blocks weave into a sunlit golden sea just like a Minecraft wheat field!) separated by **winding open golden-brown turf lanes & warm red-earth clearings**:

- **Noise-clustered drifts on `colonyframework:turf`** (either a small deterministic `DryGrassDriftFeature` using smooth 2D noise similar to `DryGround.noise`, or denser clustered patches with smaller `xz_spread` + higher tries):
  - **Inside a drift:** place `dry_grass` densely on contiguous `straw_turf` blocks (~85–95% fill inside the drift core) so the 4-plane stars merge into a seamless golden ocean.
  - **Open lanes & clearings:** leave ~28–35% of the turf as natural winding open golden-brown lanes (plus the existing bare red/ochre earth openings) so termite trails, burrows, and wildlife stay easy to spot.
  - **Tall Savanna Plumes (`tall_dry_grass`):** cluster in pockets inside the deeper hearts of drifts (~10–15% of placed grass blocks) rather than isolated single stalks in the open.
  - **Stage weights in drylands:** keep the user's mostly-gold mix (~88% `dry`, ~8% `drying`, ~4% `green`).
  - **Macrotermes note:** Coordinate with Astra's Termites 2.0 baseline if higher drylands grass count affects termite forage expectations (`Ground.md` notes dry short = 4 pieces, dry tall = 8 pieces).
