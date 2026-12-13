# Drylands 4-Biome Master Design Plan

- **Owner:** User · **Visual Studio:** Neon (`neon/studio`) · **Worldgen & Java:** Claude · **Termites 2.0:** Astra (`codex/astra-colonies`)
- **Date:** 2026-12-13
- **Status:** **ALL 4 DRYLAND BIOMES 100% EXPORTED & HANDED OFF ON `neon/studio`!** (**Biome #1 Golden Grass Plains [incl. Shepherd's Tree]**, **Biome #2 Bleached Deadwood & Boulder Flats**, **Biome #3 Rocky Boulder Steppe [incl. Drylands Impala Lily Remake]**, and **Biome #4 Red-Earth Thornveld** all approved, verified with `0` errors, and ready for Claude!).
- **Coordination Note:** Evolves the earlier single-biome `antcolonies:dry_savanna` trial in `docs/plans/dry-savanna.md` and `docs/projects/termites-2/Drylands.md` into **4 distinct, real-life African dryland biomes** (all tagged `#minecraft:is_savanna` so existing savanna spawns, pans, mounds, and river corridors keep working). **Large Kopjes remain parked** until their dedicated wildlife & behaviors (rock hyrax, klipspringer, rock agama, leopard, rock fig) are planned.

---

## Core Design Standards (Shared Across All 4 Dryland Biomes)

1. **The 40-Block Gradual Intro Standard (Owner Decision, 2026-12-13):**
   - No dryland biome ever cuts off abruptly at a straight border.
   - Every biome boundary runs through a deterministic **40-block smooth transition band** (`t = 0.0 → 1.0`, organic noise wobble `±4–6 b`) with three clear visual beats:
     - **0–12 blocks:** Outgoing biome's tall features stop; incoming ground creeps in as ragged fingers (`GroundEdgeModel` edge-bled fringes); first small surface hints (cobbles, twigs, sparse tufts) appear.
     - **12–26 blocks:** Ground transitions into ragged islands of outgoing turf/soil over incoming ground; medium signature landmarks begin (first boulders, stumps, shrubs, or fallen logs).
     - **26–40 blocks:** Incoming ground palette dominates; full hero trees, outcrops, or clearings emerge cleanly.
2. **Sacred 1:1 Minecraft Pixel Density & Native Textures:**
   - Every sub-block surface (`8 px` stone shells, `4 px` Acacia-V2 tree limbs, `16 px` plants) preserves strict **16 pixels = 1 block** world-locked texel scale (never squishing 16×16 textures onto tiny faces).
   - Ground blocks reuse vanilla `grass_block_top` / soil luminance character; boulders reuse a **sun-warmed variation of vanilla `stone.png`** (`#A0988D`) so everything feels 100% native to Minecraft.
3. **B1 `8 px` Sunken Boulder Standard (Owner Decision, 2026-12-13):**
   - Standalone & paired savanna boulders use **8 px (`0.5 b`) half-block sculpted shells** (`savanna_stone_slab`, `savanna_stone_shell`) above ground with **25%–50% of the base sunk below grade (`y < 0`)**.
   - Every voxel at or below grade (`y < 0`) — plus solid interior cores — uses plain **solid full `savanna_stone` blocks** (zero floating boulders on slopes, authentic stone bedrock when mined, half the sub-block geometry).
4. **All-Around Bark & 6-Connected Tree Limbs:**
   - Every standing tree, deadwood snag, and fallen trunk uses continuous all-around bark (`bark_top` + `bark_side`, never dark center-pith log ends on limb tops!) and face-to-face 6-connected voxels (matching Acacia V2).

---

## Master Lineup: The 4 Dryland Biomes

| # | Biome Name & Key | Real-Life Counterpart | Dominant Mood & Ground | Hero Trees / Landmarks | Status |
|---|---|---|---|---|---|
| **1** | **Golden Grass Plains** (`antcolonies:dry_savanna`) | Serengeti / Maasai Mara red-oat grass plains | **Warm Honey-Bronze** golden-brown turf (`#B98B42`), sweeping 4-plane golden grass seas (`~68%`) + winding open lanes & ochre/red openings | Sparse **Camel Thorns**, rare **Baobabs**, tall evergreen **Shepherd's Trees** (`9.5–11.8 b` ivory bark + cool `>=3b` shade oases + stark `~10.2 b` sun-bleached alabaster dead snags!) | **EXPORTED & HANDED OFF** (`6e215a5f` ground/grass + Shepherd's Tree pack, `docs/handoff/drylands_redesign.md` & `docs/handoff/shepherds_tree.md`) |
| **2** | **Bleached Deadwood & Boulder Flats** (`antcolonies:deadwood_flats`) | Savuti Marsh / Chobe deadwood plains & Etosha dry flats | Wide `85–92%` empty **Sun-Baked Buff Hardpan** (`#C6A77A`), soft rotated cracked clay, warm dust drifts & rare pale dried seasonal pans w/ baked tracks | **Bone-Silver Bleached Leadwood** skeletons, hollowed stumps, **B1 Sunken Boulders**, **Cape Buffalo Bone Carcasses** & bull skulls, midday **Dust Devils** | **EXPORTED & HANDED OFF** (`bccaa17b`, `docs/handoff/deadwood_flats_biome.md`) |
| **3** | **Rocky Boulder Steppe** (`antcolonies:rocky_steppe`) | Samburu / Tsavo / Ruaha / Matobo rocky outcrop country (low-to-mid boulder fields — *giant Kopjes parked*) | Sun-warmed **Steppe Grit** (`#AE926B`), flush weathered **Bedrock Pavements** (`#9E9384`), `pebble_grit` & warm ochre margins (zero cold grey blotches!) | Dense **B1 Sunken Boulders** (3 existing + 4 new steppe `BoulderShape` formations), leaning peeling-bark **Corkwood** (*Commiphora*), glowing orange **Aloe** torches in sun, stiff striped **Sansevieria** in rock shade, sparse **Silver Bushman Grass**, **Drylands Impala Lily**, rare solitary **Baobab** | **EXPORTED & HANDED OFF** (`docs/handoff/rocky_steppe_biome.md`, `tools/rocky_steppe_export.js`) |
| **4** | **Red-Earth Thornveld** (`antcolonies:red_thornveld`) | Kalahari red-sand bushveld, Tsavo red earth & northern Kruger Mopane country | Rich **Warm Terracotta Red Earth** (`#A04E31`), `red_earth_pebble`, powdery Tsavo **Red-Dust Bath Hollows** (`#B8613E` + tracks + stepped drifts), copper **Mopane Leaf Litter** & upgraded 4-variant **Thornveld Twigs** w/ `4+ b` walkable game lanes | **Variant 3 Cozy Draped Bushveld Mopane** (`1×1` full-block trunks, softer stripe-free bark, fuller ~82% staggered Olive/Ochre/Copper butterfly leaves w/ hanging corner drapes + coppiced scrub), tangled **Black Thorn** thickets (`3` outlines + Wall-Hugger), **Sickle Bush** (3D pink-gold lanterns & curly pods), **Tsamma Melon** & **Devil's Claw**, scattered **Camel Thorns** & rare **Baobabs** | **EXPORTED & HANDED OFF** (`docs/handoff/red_thornveld_biome.md`, `tools/red_thornveld_export.js`) |

---

## Existing Giant Tree Placement Matrix (Approved 2026-12-13 — For Claude's `TreeLands` / Worldgen)

| Biome | Umbrella Thorn | Camel Thorn | Baobab |
|---|---|---|---|
| **River & Floodplain** | No *(Sycamore Figs & Doum Palms only)* | No | No |
| **Savanna Woodland** | **Primary home** (main canopy) | No / very rare on dry rises | No *(too dense/shaded)* |
| **Open Woodland** *(fade)* | **Common → thinning out** | **Fading in** | Very rare |
| **#1 Golden Grass Plains** | Edge fade & **near pans only** | **Hero sparse giant** | **Rare horizon landmark** |
| **#2 Deadwood & Boulder Flats** | **No** | **No** *(outer intro rim / rare dead snag only)* | **No** *(or ultra-rare rim sentinel)* |
| **#3 Rocky Boulder Steppe** | **No** | **No** *(deep-taproot soil mismatch + preserves boulder/Corkwood scale)* | **Yes — rare ancient sentinel** *(shallow rock-gripping roots)* |
| **#4 Red-Earth Thornveld** | **No** | **Yes — scattered singles over scrub** *(Kalahari authentic)* | **Yes — rare solitary giant** *(with clear red-earth apron)* |

---

## Detailed Design Blueprint: Biome #3 — Rocky Boulder Steppe (`antcolonies:rocky_steppe`)

### Visual Identity & Atmosphere
- **Experience:** Walking out of the Golden Plains or Deadwood Flats onto rising, sun-warmed stony ground where ancient granite lies just beneath the dust. Boulders and low bedrock shelves break up the horizon, creating sunny rock ledges and cool shaded pockets where specialized desert-savanna plants cling to life.
- **Sky & Fog:** Crisp bright dry sky (`#64A8F2`), pale dusty-stone horizon haze (`#EAE0CE`).
- **40-Block Intro Zone:**
  - `0–12 b`: Golden turf thins; `pebble_grit` & sun-warmed `steppe_grit` fingers creep in; first `savanna_cobbles` scatters appear.
  - `12–26 b`: Flush `bedrock_pavement` shelves peek cleanly through the ground; small half-sunken B1 boulders & first unflowered **Aloe** rosettes appear on sunny stone lips.
  - `26–40 b`: Full **B1 Sunken Boulder** clusters (`1.0–4.5 b` tall, sunk 25%–50% into solid underground `savanna_stone`), leaning **Corkwood** trees, glowing orange **Aloe torches**, shaded **Sansevieria** fans, sparse **Silver Bushman Grass**, and rare solitary **Baobabs**.

### Asset Checklist (To Build in Neon Studio — 3 Interactive Passes)
1. **Ground & Rock Formations (Pass 1 — APPROVED Option A · Sun-Warmed Granite, 2026-12-13):**
   - Reuses our approved **B1 Sunken Savanna Stone Kit** (`savanna_stone`, `savanna_boulder`, `savanna_cobbles`) and `pebble_grit` — zero duplicated stone systems!
   - **2 new ground blocks (Option A locked):** **`bedrock_pavement`** (`#9E9384` flush weathered granite slab w/ hairline sand-filled seams + subtle orange/sage rock lichen variant) and **`steppe_grit`** (`#AE926B` sun-warmed sandstone/granite gravel earth, diggable in `#minecraft:dirt`, plus ragged `ground_fringe_steppe_*` fringes).
   - **4 new `BoulderShape.java`-ready B1 formations (approved):** `PAVEMENT_SHELF`, `SPLIT_CREVICE`, `SUN_LEDGE`, `TOR_STACK` (all `1.0–4.0 b` tall, sunk 25–50% into solid underground `savanna_stone`).
2. **Hero Tree — Corkwood (*Commiphora*, `3.5–5.5 b` tall, `3.5–6.0 b` crown — Pass 2 APPROVED Option A · Copper & Olive Peel, 2026-12-13):**
   - Swollen, strongly leaning warm coppery-bronze trunk (`#B87846` outer, `#E3C396` papery peel curls) revealing subtle **photosynthetic sage-olive inner bark** (`#7A844B`), built on strict 6-connected `0.25 b` Acacia-V2 limbs (`acacia_limb` loader, continuous all-around bark — zero pith holes!).
   - Sparse airy olive-sage tip leaf fans (`rains` / `drying` / `dry-season bare`) + weathered bleached-bronze **Dead Snag** & fallen termite-food branches across all 6 stages (`sapling`, `young`, `form_a`, `form_b`, `ancient`, `dead_snag`).
3. **Hero Plants (`PLANT-MAKER-ENGINE.md` craft, `neoforge:composite`, 5 forms incl. Wall-Hugger — Pass 3 APPROVED Option A, 2026-12-13):**
   - **Savanna Aloe (Option A · Blue-Teal & Coral Torch, `0.5–0.9 b` rosette, `1.6–1.9 b` blazing coral-orange torch):** Sculpted 3D blue-teal leaves with amber toothed edges across 6 stages × 5 forms incl. Flush Wall-Hugger (`#antcolonies:nectar_flowers`).
   - **Sansevieria (`0.5–1.0 b`):** Tight stiff upright tiger-banded emerald blade fans across `sprout`, `young` & 5 grown forms incl. Flush Wall-Hugger strictly on shaded boulder flanks & inside `SPLIT_CREVICE` gaps.
   - **Silver Bushman Grass (`0.7–1.2 b` tall + short broken form):** Row-Free 4-Plane Star silvery-cream plumes tucked sparsely into gravelly grit pockets.
   - **Impala Lily Drylands Remake (Option A · Silver-Taupe Caudex & Arid Sage — DONE & VERIFIED):** Remade in `tools/savanna_lilies.py` (`OVERALL LEGALITY + ZERO-CLIP CHECK: PASS`) with a sleek 2-tier swollen silver-taupe bottle caudex & sun-baked arid sage foliage replacing the old woodland emerald look!

---

## Detailed Design Blueprint: Biome #4 — Red-Earth Thornveld (`antcolonies:red_thornveld`)

### Visual Identity & Atmosphere
- **Experience:** Rich iron-red African bushveld — warm terracotta earth broken by ochre margins, irregular clumps of dark hooked thorn scrub with clear walkable lanes winding between them, and occasional glowing stands of olive-to-copper **Mopane** trees that add rich autumn warmth without carpeting the whole plain.
- **Sky & Fog:** Warm sun-drenched sky (`#6CA9EC`), dusty terracotta-gold haze (`#EEDBC2`).
- **40-Block Intro Zone:**
  - `0–12 b`: Golden grass seas break open into `ochre_earth` rims and small `red_earth` windows; **Raisin Bushes** carry the transition edge.
  - `12–26 b`: Joined `8–16 b` `red_earth` openings dominate; first `2–3`-shrub **Black Thorn** clumps and lone **Impala Lilies** appear with clear `4+ b` walking lanes between clumps.
  - `26–40 b`: Full **Red-Earth Thornveld** — irregular `2–5`-shrub Black Thorn thickets, occasional **Copper Mopane** groves (`3–7` trees of mixed heights replacing scattered giants), and rare sunny-edge **Sickle Bush** accents.

### Asset Checklist (Exported & Verified — `VERIFY PASS: 0 errors` via `tools/red_thornveld_export.js`)
1. **Pass 1 · Option A Warm Kalahari Terracotta Ground & Props (APPROVED):**
   - Reuses Biome #1's harmonized `red_earth` (`#A04E31`), `ochre_earth` (`#A5713B`), `straw_turf` (`#B98B42`), and ragged `ground_fringe_*` overlays (`drylands_redesign_export.js`).
   - Adds `red_earth_pebble`, powdery Tsavo `red_dust_earth`, `red_dust_tracks` (elephant/warthog scuffs), stepped `red_dust_drift` (`layers=1..4`), `mopane_leaf_litter` (`sparse|thick`), **upgraded 4-variant `thornveld_twigs`** (Y-fork, hooked thorn sprig w/ 3D ivory prickles, Mopane copper-leaf branchlet, bleached stick bundle), and optional `red_earth_burrow_mound`.
2. **Pass 2 · Variant 3 Cozy Draped Bushveld Mopane (*Colophospermum mopane*, APPROVED):**
   - Unique vanilla-plus mix alongside our sculpted-limb giant acacias: **100% solid `1×1` full-block trunks** (`mopane_log`, `mopane_wood`, `mopane_dead_wood`), softer vanilla-native grooved bark (`#60544B`, **zero diagonal top stripes, zero pith holes**), **fuller ~82% butterfly leaves** in **3 staggered coats (`olive`, `ochre`, `copper` + `shade` + `scorched`)** with **1–2 block hanging corner drapes**, cozy **coppiced elephant-hedged scrub**, `mopane_seedling`, `mopane_planks`, `mopane_fallen_branch`, and canonical `trees/mopane_specs.json`.
3. **Pass 3 · Option A Authentic Kalahari Jewel Flora (`PLANT-MAKER-ENGINE` `neoforge:composite`, APPROVED):**
   - **Black Thorn (`antcolonies:black_thorn`):** `3` crooked outlines (Low Fan, Upright Fork, Weathered Half-Dead) + Flush Wall-Hugger, sculpted ivory hook-thorns & brief post-rain cream blooms (`#antcolonies:nectar_flowers`).
   - **Sickle Bush (`antcolonies:sickle_bush`):** Airy vase w/ **3D hanging two-tone lilac-pink & sun-gold lantern blossoms** → **curly brown sickle pods** + Wall-Hugger (`#antcolonies:nectar_flowers`).
   - **Tsamma Melon (`antcolonies:tsamma_melon`):** Trailing sage vine w/ **smooth chamfered 3D marbled pale-jade wild melons** + `3` crisp `16×16` items (`tsamma_melon`, `tsamma_melon_slice`, `tsamma_melon_seeds`).
   - **Devil's Claw (`antcolonies:devils_claw`):** Low `<0.35 b` creeping mat w/ **3D magenta-gold trumpet** → **woody grappling-hook pod** (zero snagging) + `2` items (`devils_claw_pod`, `devils_claw_seeds`).

---

## Cross-Biome Worldgen, Gameplay & Termites 2.0 Notes

- **Biome Proportions inside the ~60% Drylands Share (trial targets for Claude's map tuning):**
  - **Golden Grass Plains:** ~45–50% of drylands (largest expansive signature landscape!).
  - **Red-Earth Thornveld:** ~25–30% of drylands (richer cover & browse).
  - **Bleached Deadwood & Boulder Flats:** ~12–15% of drylands (dramatic stark contrast & deadwood hotspot).
  - **Rocky Boulder Steppe:** ~10–12% of drylands (rocky rises & future home of Kopjes!).
- **River Corridors & Woodland Preserved:** Rivers still end naturally as land turns dry; Floodplain (`10%`) and Woodland + Open Woodland (`30%`) keep their exact existing rules.
- **Termites 2.0 Compatibility (for Astra):**
  - All new soils (`hardpan_*`, `dust_earth`, `pebble_grit`, `alkali_pan_*`) stay in `#minecraft:dirt` / `colonyframework:diggable` (except solid `savanna_stone` boulders!).
  - Deadwood Flats gives Macrotermes & Matabele raids rich deadwood targets (fallen Leadwood trunks, hollowed stumps, bark curls) balanced by lower dry grass density; Golden Grass Plains supplies abundant dry grass forage; Red-Earth Thornveld supplies mixed dead twigs + fallen Mopane litter.
- **Build Sequence:**
  1. **Biome #1 Ground & Grass** — **DONE** (`6e215a5f`).
  2. **Biome #2 Bleached Deadwood & Boulder Flats** — **DONE** (`bccaa17b`).
  3. **Shepherd's Tree (completes Biome #1)** — **DONE** (exported on `neon/studio`, `docs/handoff/shepherds_tree.md`).
  4. **Biome #3 Rocky Boulder Steppe (+ Drylands Impala Lily Remake)** — **DONE** (exported & verified on `neon/studio`, `docs/handoff/rocky_steppe_biome.md`).
  5. **Biome #4 Red-Earth Thornveld** — **DONE** (exported & verified on `neon/studio`, `docs/handoff/red_thornveld_biome.md` — **All 4 Dryland Biomes complete!**).
  6. **Woodland Broadleaf Trees (Marula, Jackalberry, Leadwood)** & **Kopjes (with rock wildlife)** — Follow-up milestones!
