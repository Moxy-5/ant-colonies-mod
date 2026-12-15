# Drylands Biome #3 — Rocky Steppe Remake v2 (`antcolonies:rocky_steppe`) · Pure-Vanilla Kopjes, Seamless Corkwood v2 & Red-Leaved Rock Fig

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-15 *(supersedes 2026-12-13 v1 low-boulder & stubby-corkwood pass)*
- **Status:** **Approved by user** across both remake 3D studio passes (`references/rocky_steppe/kopjes_v2_studio.html` & `references/rocky_steppe/trees_v2_studio.html`), plus existing approved ground/plant passes (`steppe_grit`, `bedrock_pavement`, `savanna_aloe`, `sansevieria`, `silver_bushman_grass`, and Drylands Impala Lily).
- **Paused by user (2026-12-15):** Unique Rocky Steppe ambience and new rocky/kopje wildlife (hyrax, klipspringer, rock agama, etc.) are intentionally paused for later (unique ambience may end up coming primarily from those future animals).
- **Exporter & Verifier:**
  - `node tools/rocky_steppe_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`52` PNGs, `94` block models [`501` legal MC 1.21.1 elements], `25` item models, `24` blockstates + `6` canonical specs, `CompositePartsTest` compliant: `ambientocclusion: false` on roots & `render_type: "minecraft:cutout"` on all composite parts).

---

## 1. Biome Identity, Atmosphere & Updated Tree Rules

Granite kopje & boulder country inspired by **Serengeti, Matobo, Samburu & Tsavo** — monumental climbable vanilla-block granite outcrops, shaded den overhangs, rainwater rock pools, perched cliff-hugging **Red-Leaved Rock Figs**, gnarled leaning **Corkwoods**, orange **Aloe** torches in sun, and striped **Sansevieria** in shade:

- **Biome Key & Tags:** `antcolonies:rocky_steppe`, included in `#minecraft:is_savanna` and `#antcolonies:drylands` (no termite mounds yet until Termites 2.0).
- **Atmosphere (`effects`):** Bright crisp dry sky (`#64A8F2`), warm dusty-sandstone horizon haze (`#EAE0CE`), dusty olive foliage (`#9E9654`).
- **Approved Tree Lineup (Updated 2026-12-15):**
  - **IN:** **Remade Corkwood v2** (*Commiphora*, soil-only beside kopje aprons & boulders), **African Red-Leaved Rock Fig** (*Ficus ingens*, perched on kopje terraces & split clefts with draping cliff roots), and **rare solitary Baobab** on wide open rock.
  - **OUT:** **No Umbrella Thorns**, **No Camel Thorns**, **No Candelabra Euphorbia** *(dropped 2026-12-15 — read too much like desert cacti in Minecraft)*.

---

## 2. Pass 1 v2 — Player-First Pure-Vanilla Kopjes (`assets/antcolonies/worldgen/rocky_steppe_kopjes.json`)

**Owner Design Rule (2026-12-15):** *Zero half-block `savanna_boulder` micro-voxels on Kopjes.* Built **100% from standard Minecraft 1.21.1 blocks** (full blocks, slabs, normal & upside-down stairs, stone walls, and real water) so walking, sprinting up whalebacks, exploring overhangs, mining, and building feel genuinely native to Minecraft!

- **Canonical Studio Reference:** `references/rocky_steppe/kopjes_v2_studio.html` (`Palette A · Pure Vanilla 1.21.1`, approved!).
- **Approved Palette A Block Mapping:**
  - **Warm dusty base skirt:** `minecraft:packed_mud`
  - **Main weathered granite body:** `minecraft:dripstone_block`
  - **Sun-bleached crowns & shoulders:** `minecraft:andesite`
  - **Cool shaded caves, overhangs & vertical rainwater streaks:** `minecraft:tuff`
  - **Fractured crown accents:** `minecraft:cobblestone`
  - **Sculpted slopes, walk ramps, overhang bellies & vertical ribs:** matching `andesite` / `tuff` / `cobblestone` slabs, stairs (normal & upside-down), and walls
  - **Carved gnamma rainwater pools:** real `minecraft:water` strictly inside walled full-block stone basins
  - **Perched crevice pockets:** `antcolonies:steppe_grit` (visual soil cue under perched Rock Figs & terrace aloes)
  - **Ground apron:** `antcolonies:bedrock_pavement` (`lichen=false|true`), `antcolonies:steppe_grit`, `pebble_grit`, `ground_fringe_steppe_*`, vanilla full/slab rubble clusters & `savanna_cobbles`.
- **6 Canonical Kopje Archetypes (deterministic math in `rocky_steppe_kopjes.json` & `kopjes_v2_studio.html`):**
  - **Tier 1 · Mid-Size Tors (`7–8 b` tall):** `BALANCING_TOR` (eroded waist + cantilevered capstone), `SPLIT_CLEFT_TOR` (walkable 2.5b shaded canyon + wedged chockstone bridge), `TERRACE_OVERHANG` (walkable slab-stair ledges + real water pool + 3b overhang).
  - **Tier 2 · Hero Kopjes (`12–15 b` tall):** `CASTLE_KOPJE` (~15b landmark w/ walk-in shaded den, split towers, balancing capstone, climbable terraces & water pool), `SENTINEL_PROMONTORY` (~14b Pride-Rock tilted prow over a deep shaded cavern), `WHALEBACK_CROWN` (~12b sweeping walkable Bornhardt dome w/ perched crown boulders & twin water pools).

---

## 3. Pass 2 v2 — Trees with Seamless `16 px → 12 px → 8 px` Architecture

**Owner Tree Philosophy (2026-12-15):** Solid vanilla `1×1×1` full wood blocks (`16 px`) for the stump & main trunk, transitioning smoothly through `12 px` (`3×3` quarter-cube) fork/root collars into `8 px` (`2×2` quarter-cube) sweeping voxel branches & cliff-draping roots (`antcolonies:acacia_limb`, 6-connected, zero abrupt `16 → 8` jump and zero noisy `4 px` stairs!).

- **Canonical Studio Reference:** `references/rocky_steppe/trees_v2_studio.html` (`TreeVoxelGrid`, `addCorkwood`, `addRockFig`).

### A. Remade Corkwood v2 (*Commiphora*, `assets/antcolonies/trees/corkwood_specs.json`)
- **Scale & Shape:** Upgraded from stubby 4b mini-umbrellas to **`6.5–9.5 b` tall** sculptural rock-clinging trees with billowing, staggered airy olive leaf domes (NOT flat pancakes!) showing off the papery copper-peel & photosynthetic sage-olive inner bark.
- **Placement:** Soil-only (`steppe_grit` / `pebble_grit` around kopje aprons & boulders — never perched on bare stone).
- **6 Stages:** `sapling`, `young` (`2` full-block trunk), `mature_form_a` Gnarled Bottle-Fork (`7.2–8.0 b`, `3` full-block trunk), `mature_form_b` Leaning Rock-Clinger (`6.5–7.2 b`, leans out off nearby rocks), `ancient` (`8.8–9.5 b`, clustered full-block stump), `dead_snag` + `corkwood_fallen_branch`.
- **Blocks & Items:** `corkwood_{log,wood,dead_wood,limb,root,leaves,seedling,planks,fallen_branch}` (`16` PNGs).

### B. African Red-Leaved Rock Fig (*Ficus ingens*, Option A Approved, `assets/antcolonies/trees/rock_fig_specs.json`)
- **Visual Craft:** Smooth pale silver-buff fig bark (`rock_fig_bark`, continuous all-around top), fluted pale cream-tan **cliff-draping roots** (`rock_fig_root`, `12 px` ledge-gripping shoulders tapering smoothly into `8 px` vertical root cables hugging the Dripstone/Tuff cliff down to the ground!), lush deep-emerald shade canopy (`rock_fig_leaves` + `rock_fig_leaves_shade` w/ tiny tucked wild figs), **warm copper-apricot sunlit flush tips** (`rock_fig_leaves_flush`), and hanging cutout leafy corner drapes (`rock_fig_drape`).
- **Player-Clarity Placement Rule (2026-12-15):**
  - Worldgen perches Rock Figs on kopje terraces/clefts over a **`1–2` block `steppe_grit` crevice soil pocket** with pale roots visually cascading down the rock face so it reads as intentional real-world granite ecology, never a worldgen glitch.
  - Let player-planted `rock_fig_seedling` grow on **BOTH `#minecraft:dirt` AND kopje stone blocks** (`dripstone_block`, `tuff`, `andesite`, `cobblestone`, `savanna_stone`, `bedrock_pavement`) so players can grow Rock Figs on cliffs & builds too!
- **Blocks & Items:** `rock_fig_{log,wood,dead_wood,limb,root,leaves,drape,seedling,planks,fallen_branch}` + edible item `rock_fig_fruit` (`17` PNGs).

---

## 4. Steppe Ground & Hero Plants (Unchanged Approved Assets, `CompositePartsTest` Fixed)
- **Ground:** `steppe_grit`, `bedrock_pavement` (`lichen=false|true`), `ground_fringe_steppe_{0,1,2,c}.png`.
- **Plants:** `savanna_aloe` (Option A Blue-Teal & Coral Torch, 6 stages × 5 forms incl. Wall-Hugger), `sansevieria` (stiff tiger-banded fans in shaded overhangs & split clefts, 5 grown forms incl. Wall-Hugger), `silver_bushman_grass` (Row-Free 4-Plane Star), plus existing remade Drylands `impala_lily`.
- **Export Fix Included:** Every `neoforge:composite` model (`savanna_aloe_*`, `sansevieria_*`) now carries `"ambientocclusion": false` at root and `"render_type": "minecraft:cutout"` on all children to pass `CompositePartsTest` cleanly.
