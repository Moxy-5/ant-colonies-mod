# Drylands Biome #3 — Rocky Steppe Remake v2 (`antcolonies:rocky_steppe`) · Pure-Vanilla Kopjes, Seamless Corkwood v2 & Red-Leaved Rock Fig

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-15 *(supersedes 2026-12-13 v1 low-boulder & stubby-corkwood pass)*
- **Status:** **Approved by user** across all 3 remake 3D studio passes (`references/rocky_steppe/kopjes_v2_studio.html`, `trees_v2_studio.html`, `wonders_and_grotto_studio.html`), plus existing approved ground/plant passes (`steppe_grit`, `bedrock_pavement`, `savanna_aloe`, `sansevieria`, `silver_bushman_grass`, and Drylands Impala Lily).
- **Next Studio Milestone (planned by user 2026-12-15):** Dedicated **Shallow Kopje Cave Biome** sitting beneath the Rocky Steppe (reusing the Pass 3 Grotto Kit below!) + future cave/kopje wildlife later.
- **Exporters & Verifiers:**
  - `node tools/rocky_steppe_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`52` PNGs, `94` block models [`501` legal MC 1.21.1 elements], `25` item models, `24` blockstates + `6` canonical specs, `CompositePartsTest` compliant).
  - `node tools/rocky_steppe_wonders_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`27` PNGs, `22` block models [`45` legal elements], `10` item models, `9` blockstates, `5` particles + `data/antcolonies/rocky_steppe/wonders_and_ambience_spec.json`).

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

---

## 5. Pass 3 — Living Wonders, Ambience, Desert Bloom & Shallow Kopje Grotto Kit (`tools/rocky_steppe_wonders_export.js`)

Canonical studio page: `references/rocky_steppe/wonders_and_grotto_studio.html` · Full gameplay/ambience spec: `data/antcolonies/rocky_steppe/wonders_and_ambience_spec.json`.

- **New Plants & Living Rock Overlays:**
  - **Resurrection Bush (`antcolonies:resurrection_bush`, `state=dry|waking|alive`):** Curled silver-brown twigs in dry weather; unfurls within seconds into vibrant jade fan-leaves + golden catkins when rained on or hit with a water bucket / splash water bottle, staying lush for 1–2 MC days.
  - **African Granite Lichen Crusts (`antcolonies:granite_lichen`, multipart 6-face cling × `tone=orange|gold|sage`):** 1px flat plates clinging straight onto vanilla Dripstone/Andesite/Tuff/Cobblestone kopjes.
  - **Kopje Fireball Rain-Lily (`antcolonies:kopje_rain_lily`, `stage=dormant|bud|blooming` + `kopje_rain_lily_bulb`):** Dormant bulb along kopje runoff aprons until rain triggers **Desert Bloom** scarlet starburst globes (`#antcolonies:nectar_flowers`).
- **Unique Events & Rare Kopje Discoverables:**
  - **Desert Bloom Rain Awakening:** Rain over Rocky Steppe wakes Resurrection Bushes, fills dry gnamma rock pools w/ ripples, blooms Fireball Rain-Lilies for 1–2 MC days, and briefly drips exterior overhang cracks.
  - **Ancient Kopje Cave Paintings (`antcolonies:kopje_rock_art`, `motif=eland|elephant|giraffe|spiral`):** 1px red-ochre & chalk-white Matobo/Moru rock murals on dry sheltered entrance walls of ~1 in 4 Hero Kopje overhangs & grotto mouths.
  - **Interactive Serengeti Rock Gong (`antcolonies:kopje_rock_gong`, `pitch=low|mid|high`):** Balanced dimpled granite slabs (`196 / 293.7 / 440 Hz` harmonic lithophone chime + `kopje_gong_wave` acoustic pulse rings when tapped/right-clicked).
- **Ambience (`particles/kopje_*.json`):**
  - **Midday Heat Shimmer & Real Thermal Updrafts** (`kopje_heat_shimmer`, `dayTime 4000–9000` over Hero Kopjes — real gentle upward lift for Martial Eagles & Elytra!).
  - **Gnamma Pool Ripples & Dusk Midges** (`kopje_pool_ripple`, `kopje_pool_midge` at `11500–14500`).
  - **Grotto Sunbeam Dust Motes & Condensation Drips** (`kopje_sunbeam_mote` + slow ceiling drips inside shaded grottos).
- **Shallow Kopje Grotto Kit (`6–12 b` deep vaulted Tuff/Dripstone chamber inside ~1 in 2 Hero Kopjes w/ 1-block skylight sunbeams & seep-pool):**
  - `antcolonies:rock_fig_cave_root` (`part=top|mid|tip` pale dangling taproots reaching down through ceiling cracks to the seep-pool)
  - `antcolonies:grotto_fern` (Maidenhair shade fern around the cool pool)
  - `antcolonies:grotto_moss` (`2 px` lush damp seep-moss cushion)
  - `antcolonies:kopje_salt_vein` (multi-face sparkling Kitum-style mineral salt crust dropping `antcolonies:kopje_mineral_salt`)

