# Handoff Card: Rocky Steppe Remake — Imperceptible Highland Plateau, Stepped Granite Rivers & 5 Zoned River Grove Trees

- **Date:** 2026-12-17 · **Branch:** `neon/studio` · **Owner Decisions:** All Approved
- **Exporter & Verifier:** `node tools/river_groves_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** across **`88` PNGs (`71` block, `1` item, `16` particle), `168` JSONs (`76` block models, `44` item models, `43` blockstates, `5` particles), and `6` canonical specs**.
- **Approved Reference Studios (exact block-for-block / curve-for-curve geometry & visuals):**
  1. `references/rocky_steppe/rocky_steppe_river_studio.html` — Stepped highland granite river, 2-block waterfall cascades, 6-frame pillowy foam, spray, splashes & basking rocks
  2. `references/rocky_steppe/river_groves_stage1_studio.html` — All 5 River Grove tree contestants approved on the river
  3. `references/rocky_steppe/rocky_steppe_worldgen_sim.html` — Full `900×900` imperceptible `1-in-32` wavy climb + Hybrid river endings + Kopje buffers + 5-tree zoning simulation
  4. `references/rocky_steppe/river_groves_pass2_studio.html` — All **30 sculpted trees** (`5 species × 6 stages`: `sapling`, `young`, `form_a`, `form_b`, `ancient`, `dead_snag` + fallen branches, planks, seedlings, willow drapes & waterberry item)

---

## 1. Approved Terrain & Worldgen Remake Choices (Replacing Old Flat Rocky Steppe)

We are remaking `antcolonies:rocky_steppe` **in place** (same inland biome slot `continentalness >= 0.40`, ~500 blocks across, 40-block ragged fade from Golden Grass Plains, no termite mounds) + adding **`1` water-tint river sub-biome (`antcolonies:steppe_river`)**. Canonical machine-readable spec: `savanna/src/main/resources/data/antcolonies/rocky_steppe/river_remake_worldgen_spec.json`.

### A. Imperceptible `1-in-32` Wavy Highland Climb (Zero Staircase Look!)
- **Owner goal:** Surrounding biomes slowly rise block by block into the Rocky Steppe plateau so the player never notices a steep ramp or stadium staircase.
- **Exact Math & Implementation (`tools/flat_savannas/flat_offset.py`):**
  - Add a gentle **inland plateau lift spline on `continentalness`** placed **inside the existing `river_lift` multiplier** (so every lowland savanna river & floodplain stays cleanly locked at `Y 63 / 64` with zero floating water!).
  - **Ramp range:** `continentalness 0.18` (out inside surrounding Golden Grass Plains / Thornveld / Deadwood Flats / Open Woodland) → `0.40` (Rocky Steppe border, `~Y 76`) → `0.58+` (plateau peak, `~Y 82`).
  - **Total lift:** **`+12 blocks`** (`offset` delta `~+0.094`, `Y 70 → Y 82`) spread across **`~350–450 blocks`** of real walking distance (**`~1 block up every 30–35 blocks`**).
  - **Keep `flat_lumps.py` `KEEP = 0.40` organic `base_3d_noise` swells:** Essential! Those gentle `±1.5–2 b` rolling savanna swells curve and break up every 1-block step so zero parallel contour rings ever appear.
  - **Safety verified against codebase:** `savannaGroundIsGentle` sees only `~0.25 b` extra climb over an 8-block span; termite mounds, raids, Kopjes, caverns, and dried pans read live surface height (`1-in-32` is flat across any 8–12 b pan); extra stone overhead makes surface cave holes (`BUGS 660`) even rarer.
- **Clean Surface Rule:** **Drop `granite_lichen` / lichen pavement speckles** on the plateau. Keep clean sunlit architectural granite (`bedrock_pavement`, `andesite`, `dripstone_block`, `tuff`) + warm `steppe_grit`, Quiver Aloes, Spear Torches, cushions, and burgundy/gold grass.

### B. Deterministic Continuous Stepped Highland Rivers (`antcolonies:steppe_river`)
- **Sub-biome tint:** `antcolonies:steppe_river` — crystal-clear highland turquoise water **`#329AA6`** (fog **`#143D44`**), cleanly distinct from murky olive lowland `savanna_river`.
- **Centerline trick (100% chunk-order deterministic):** Read Minecraft's **raw unmoved `weirdness == 0` line** inside `continentalness >= 0.40` (before `Drylands.RiversEnd` suppresses it). Any chunk can evaluate exact channel distance & stepped water elevation deterministically with zero chunk-border seams!
- **Stepped 2-Block Waterfall Staircase:**
  - Quantize water surface down the plateau slope in clean **2-block drops** (`waterY = 2 * floor((plateauY - 1) / 2)`, monotonically non-increasing downstream):
    - Typical calm pool length: **`40–60 blocks`** (room for River Willows, basking rocks, terrapins & Bushwillow bends).
    - Optional scenic **double-cascade rock sill** (two 2-block drops `16–20 b` apart) where the stream crosses a granite rib.
  - **Channel geometry:** `9–13 b` wide, `1–2 b` deep (`2 b` plunge pool under every drop), bed paved in `antcolonies:steppe_riverbed` & `minecraft:cobblestone`, waterfall lips & splash walls lined in `antcolonies:wet_granite`.
  - **Walkable banks & basking rocks:** Flush `1 b` walkable `bedrock_pavement` apron (`~2 b` wide) on both sides stepping down `1 b/block` alongside every 2-block drop; cohesive dry-center `andesite`/`bedrock_pavement` basking islands every `~30–45 b` on calm pools.
  - **Hillside feeder streams:** Narrow `1–2 b` granite-grooved trickles flowing off upper plateau shelves into the main channel.
- **Hybrid River Endings (Owner Pick):**
  1. **Dry Plains Exit (Golden Grass Plains):** River finishes at `Y = 70` in a wide **crystal-turquoise Plunge-Pool Oasis (`~36–48 b` across)** ringed by tall **African Fever Trees**, **River Bushwillows**, and **River Willows**.
  2. **Wet Woodland / Floodplain Exit:** When the raw `weirdness == 0` path enters Open Woodland or Floodplain, it keeps stepping down in 2-block drops all the way to **`Y = 63`** and **merges seamlessly into murky olive `antcolonies:savanna_river`**.
- **Zero-Lag Client Cascade FX (`SteppeAir.java`):** Client detects 2-block falling water cells in `antcolonies:steppe_river` and spawns our exported pixel-art particles:
  - `antcolonies:cascade_foam` (6-frame pillowy boiling cascade clouds at plunge base)
  - `antcolonies:cascade_spray` (4-frame rising mist puffs)
  - `antcolonies:cascade_surface` (4-frame lacy downstream froth drifting `0.5 → 3.0 b`)
  - `antcolonies:cascade_ring` (expanding plunge ripples) & `antcolonies:cascade_caustic` (sunlit riverbed shimmer)

### C. Existing Rocky Steppe Landmarks & Keep/Adjust Rules
- **Kopjes (`KopjeStructure`, far-apart `176 b` grid):** Keep! Ride automatically atop the elevated plateau. Enforce **`>= 28 b` river corridor buffer** so Kopjes frame the skyline and never clip the stream.
- **Kopje Caverns (`KopjeCavernStructure`):** Keep! Enforce **`>= 28 b` river corridor buffer**.
- **Red-Leaved Rock Fig (`rock_fig_*`):** Keep perched on Kopje cliffs & terraces with pale draping roots.
- **Corkwood v2 (`corkwood_*`):** **Keep sparse** (Owner Pick) — place only sparsely around Kopje dry rocky skirts (`>= 16 b` off river), keeping the open granite shelves bold & architectural.

---

## 2. All 5 Approved River Grove Trees (Shared `16 → 12 → 8 px` Craft)

Every single tree follows the locked player-first craft philosophy (`references/rocky_steppe/river_groves_pass2_studio.html` is the exact geometry reference for all 30 trees, matching `SteppeTreeShape.java` / `TreeVoxelGrid`):
- **16 px (`1×1×1` solid full blocks):** `<sp>_wood` (all-around bark, zero pith holes; drops `<sp>_log`) all the way up the main trunk & buttress bases so players chop solid blocks cleanly.
- **12 px (`3×3` quarter-cubes):** Smooth fork collars & flared root shoulders (`antcolonies:acacia_limb` on `<sp>_limb`) — **never** a sudden jump from 16px trunk straight to 8px branch!
- **8 px (`2×2` quarter-cubes):** Sculpted sweeping outer boughs & granite-gripping roots (`taperPath` `splitT = 0.40–0.48`).
- **All 5 species export complete sets:** `<sp>_log`, `<sp>_wood`, `<sp>_dead_wood`, `<sp>_limb`, `<sp>_leaves`, `<sp>_seedling`, `<sp>_planks`, `<sp>_fallen_branch` + canonical `assets/antcolonies/trees/<sp>_specs.json`.
- **Dead wood note:** Keep all 5 species' dead wood & fallen branches off the Termites 2.0 food list until Astra integrates Drylands deadwood.

| Priority | Species & ID | Natural River Zone | Key Signature Features | Heights (`Sapling / Young / Form A / B / Ancient / Dead`) |
|---|---|---|---|---|
| **1** | **African Waterberry** (`waterberry`) | Right beside **2-block waterfall drops** (`nearDrop <= 6 b`, `bankDist 2.5–4.8 b`) | Granite-grey bark, flared `12→8 px` cliff-gripping roots (Form B drapes 2b down waterfall step!), blue-jade cloud canopies, `variant=fruiting` leaves + **edible `antcolonies:waterberry` item** (`2` hunger, fast berry eat; right-click fruiting leaves to harvest) | `2.3 / 5.8 / 9.8 / 9.4 / 11.6 / 8.5 b` |
| **2** | **African Fever Tree** (`fever_tree`) | **Lower plateau mouth** (`plateauT < 0.25`) & **Plunge-Pool Oasis rim** (`bankDist 3.8–7.5 b`, rare) | Luminous powdery **chartreuse-gold bark**, tall `6–7 b` `1×1` player-breakable pillars, high feathery emerald umbrella plates (Double-Tier Spire on Form B!) | `2.8 / 7.2 / 13.5 / 14.4 / 15.4 / 12.2 b` |
| **3** | **River Bushwillow** (`river_bushwillow`) | **Wide sunny inside bends** & oasis rim (`bankDist 2.8–5.8 b`) | Smooth **pale ash-silver bark** (echoes sunlit andesite & Quiver Aloes!), sunlit green core warming into `gold` & `russet` outer leaves | `2.4 / 5.8 / 9.8 / 9.2 / 11.4 / 8.5 b` |
| **4** | **African Wild Olive** (`wild_olive`) | **Drier outer granite benches** (`bankDist 4.5–8.0 b`, mid/upper plateau) | Ancient fluted ash-brown trunks (Twin-Fork Bonsai on Form B), crisp two-tone canopies (`normal` deep olive top + `silver` pale underside) | `2.3 / 5.4 / 9.0 / 9.2 / 10.8 / 8.1 b` |
| **5** | **African River Willow** (`river_willow`) | **Calm `40–60 b` turquoise pools** (away from drops, `bankDist 2.2–3.8 b`, leaning over water!) | Furrowed dark-taupe bark, sweeping water-arching `12→8 px` boughs, vaulted silver-sage canopy + **`river_willow_drape` (`tip=false\|true`)** hanging `1–3 b` curtains preserving `>= 2.8 b` walkable bank headroom! | `2.4 / 5.8 / 9.5 / 8.8 / 11.2 / 8.3 b` |

### Complete Exported Asset Inventory (`VERIFY PASS: 0 errors`)
- **Block & Item Textures (`72` PNGs):** All 5 species (`bark`, `bark_top`, `log_top`, `dead_bark`, `dead_bark_top`, `dead_silver`, `bark_charred`, `dead_charred`, `planks`, `leaves` + variants, `seedling`, plus `river_willow_drape{,_tip}` and `item/waterberry`), plus `wet_granite` and `steppe_riverbed`.
- **Particle Textures & Definitions (`16` PNGs + `5` JSONs):** `cascade_foam_0..5`, `cascade_spray_0..3`, `cascade_surface_0..3`, `cascade_ring`, `cascade_caustic`.
- **Models & Blockstates (`76` block models, `44` item models, `43` blockstates):** 100% MC 1.21.1 legal, RGB edge-bled `cutout_mipped` leaves/drapes/seedlings, `antcolonies:acacia_limb` limbs with 20-variant blockstates.
- **Canonical Specs (`6` JSONs):** `assets/antcolonies/trees/{river_willow,waterberry,wild_olive,river_bushwillow,fever_tree}_specs.json` + `data/antcolonies/rocky_steppe/river_remake_worldgen_spec.json`.

---

## 3. Recommended Step-by-Step In-Game Plan (For Claude)

1. **Step 1 · Imperceptible Plateau Lift & Clean Granite Surface:**
   - Update `tools/flat_savannas/flat_offset.py` with the `continentalness 0.18 → 0.58` `+12 b` spline **inside `river_lift`** and regenerate Overworld / Large Biomes density functions.
   - Remove `granite_lichen` placement from Rocky Steppe surface feature; verify `savannaGroundIsGentle`, lowland rivers (`Y 63/64`), and `BUGS 660` cave roof tests all pass!
2. **Step 2 · `antcolonies:steppe_river` Sub-Biome & Deterministic Stepped River Carver:**
   - Register `wet_granite` & `steppe_riverbed` blocks and `antcolonies:steppe_river` biome (`#329AA6` water tint, carved along raw unmoved `weirdness == 0` inside `continentalness >= 0.40`).
   - Implement chunk-order-deterministic `SteppeRiverFeature`: quantized 2-block waterfall drops (`40–60 b` pools + scenic double-cascade sills), flush `1 b` walkable `bedrock_pavement` aprons, basking granite rocks, `1–2 b` hillside feeder streams, and **Hybrid River Endings** (Plunge-Pool Oasis on dry plains vs. `Y 63` Savanna River Merge on wet woodland).
   - Add `>= 28 b` river corridor exclusion check to `KopjeStructure` & `KopjeCavernStructure`, and dial Corkwood to sparse Kopje-skirt placement (`>= 16 b` off river).
3. **Step 3 · Register All 5 River Grove Tree Block/Item Kits:**
   - Register the 5 tree sets (`river_willow`, `waterberry`, `wild_olive`, `river_bushwillow`, `fever_tree`) in `SteppeTreeBlocks` (reusing `acacia_limb`, wood/log/plank recipes, loot tables, tags, creative tab, lang, `river_willow_drape` hanging curtains, and edible `waterberry` fruit harvest on `waterberry_leaves[variant=fruiting]`).
4. **Step 4 · Port All 30 Tree Shapes (`RiverGroveTreeShape.java`) & Zoned Placement:**
   - Port `buildTree(kind, stage)` from `references/rocky_steppe/river_groves_pass2_studio.html` 1:1 (preserving exact `16 → 12 → 8 px` voxel transitions, Waterberry Form B stepped cliff-roots, and River Willow `>= 2.8 b` bank headroom drapes).
   - Place zoned groves along `steppe_river` & Plunge-Pool Oases using the 5-tier priority table (`Waterberry` at drops → `Fever Tree` at lower mouth/oasis → `River Bushwillow` on inside bends → `Wild Olive` on outer benches → `River Willow` over calm pools), plus `/antcolonies land rivergrove <species> <stage>` debug command.
5. **Step 5 · Client 6-Frame Waterfall Cascade FX (`SteppeAir.java`):**
   - Register `cascade_foam`, `cascade_spray`, `cascade_surface`, `cascade_ring`, `cascade_caustic` particle types & renderers, and spawn them client-side around every 2-block falling water column in `antcolonies:steppe_river` (zero server cost!).
6. **Step 6 · Verification & In-Game Walk Test:**
   - Full `:savanna:test` + `worldgen,ground,trees` GameTests (verifying chunk-order parity on waterfalls, `0` Kopjes clipping rivers, `>= 2.8 b` willow bank headroom, Hybrid river endings on dry & wet seeds, and `savannaGroundIsGentle` passing).
