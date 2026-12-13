# Drylands 4-Biome Master Design Plan

- **Owner:** User · **Visual Studio:** Neon (`neon/studio`) · **Worldgen & Java:** Claude · **Termites 2.0:** Astra (`codex/astra-colonies`)
- **Date:** 2026-12-13
- **Status:** Living master plan (**Biomes #1 Golden Grass Plains [incl. Shepherd's Tree] & #2 Deadwood Flats 100% exported on `neon/studio`**; Biomes #3 & #4 planned below).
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
| **3** | **Rocky Boulder Steppe** (`antcolonies:rocky_steppe`) | Samburu / Tsavo / Matobo rocky outcrop country (low-to-mid boulder fields — *giant Kopjes parked*) | Pale gritty **Weathered Stone-Earth** (`#A8967B`), exposed flat **Bedrock Pavements**, warm ochre gravel rims & wind-swept pebble shelves | Dense **B1 Sunken Boulders** (domes, split crevices, low outcrops), leaning peeling-bark **Corkwood** (*Commiphora*), glowing orange **Aloe** torches in sun, stiff striped **Sansevieria** in rock shade | **PLANNED** (detailed below) |
| **4** | **Red-Earth Thornveld** (`antcolonies:red_thornveld`) | Kalahari red-sand bushveld, Tsavo red earth & northern Kruger Mopane country | Rich **Warm Terracotta Red Earth** (`#A04E31`) & **Worn Ochre Margins** (`#A5713B`) with broken golden turf pockets & open walkable lanes between thickets | Multi-stem **Copper Mopane** stands (`3–7` mixed heights, olive→russet→copper), tangled **Black Thorn** thickets (`2–5` offset shrubs w/ walkable gaps), **Sickle Bush** (pink-yellow lanterns), **Raisin Bush** & **Impala Lilies** | **PLANNED** (detailed below) |

---

## Detailed Design Blueprint: Biome #3 — Rocky Boulder Steppe (`antcolonies:rocky_steppe`)

### Visual Identity & Atmosphere
- **Experience:** Walking out of the Golden Plains or Deadwood Flats onto rising, sun-warmed stony ground where ancient granite lies just beneath the dust. Boulders and low bedrock shelves break up the horizon, creating sunny rock ledges and cool shaded pockets where specialized desert-savanna plants cling to life.
- **Sky & Fog:** Crisp bright dry sky (`#64A8F2`), pale dusty-stone horizon haze (`#EAE0CE`).
- **40-Block Intro Zone:**
  - `0–12 b`: Golden turf thins; `pebble_grit` & `stony_earth` fingers creep in; first `savanna_cobbles` scatters appear.
  - `12–26 b`: Flat `savanna_stone` bedrock patches peek flush through the ground; small half-sunken B1 boulders & first unflowered **Aloe** rosettes appear on sunny stone lips.
  - `26–40 b`: Full **B1 Sunken Boulder** clusters (sunk 25%–50% into solid underground stone), leaning **Corkwood** trees, glowing orange **Aloe torches**, and shaded **Sansevieria** fans.

### Asset Checklist (To Build in Neon Studio)
1. **Ground & Rock Blocks:**
   - Reuses our approved **B1 Sunken Savanna Stone Kit** (`savanna_stone`, `savanna_stone_slab`, `savanna_stone_shell`, `savanna_cobbles`) — zero duplicated stone systems!
   - New ground accent: **`bedrock_pavement`** (flush weathered stone-and-grit ground block that makes low whalesback pavements blend seamlessly into `stony_earth` & `pebble_grit` via ragged fringes).
   - `2–3` new B1 boulder formations sized for steppe (low broad **Sunken Whalesback Pavements**, **Split Crevice Pairs**, and **Sun-Ledge Outcrops** — keeping height modest `1.5–4.5 b`; giant `10–28 b` Kopjes stay parked!).
2. **Hero Tree — Corkwood (*Commiphora*, `3–5 b` tall, `3–6 b` crown):**
   - Swollen, strongly leaning warm-bronze/coppery-tan trunk with **papery peeling bark** (painted crisply into bark texture so it never looks like a sapling Shepherd's Tree!).
   - Blunt crooked forks (`6`-connected all-around bark) with sparse little olive leaf tufts at the branch tips (bare limbs in dry season, fresh olive tufts after rain).
   - Full Acacia-V2-style growth & dead/fallen stages.
3. **Hero Plants (`PLANT-MAKER-ENGINE.md` craft, `neoforge:composite`, 5 forms incl. Wall-Hugger):**
   - **Savanna Aloe (`0.5–0.9 b` rosette, `1.5–2.0 b` orange-red flower torch):** Chunky blue-green triangular leaves with amber toothed edges; clumps of `2–4` on sunny stone lips, with usually only `1` flowering torch per clump (plus dark spent stalk stage).
   - **Sansevieria / Mother-in-Law's Tongue (`0.5–1.0 b`):** Tight stiff upright fans of dark emerald blades with pale horizontal tiger bands; grows in `1–3` fans strictly on the **shaded side** of boulders & shrubs.
   - **Sparse Silver Bushman Grass drifts** tucked into gravelly pockets between boulders.

---

## Detailed Design Blueprint: Biome #4 — Red-Earth Thornveld (`antcolonies:red_thornveld`)

### Visual Identity & Atmosphere
- **Experience:** Rich iron-red African bushveld — warm terracotta earth broken by ochre margins, irregular clumps of dark hooked thorn scrub with clear walkable lanes winding between them, and occasional glowing stands of olive-to-copper **Mopane** trees that add rich autumn warmth without carpeting the whole plain.
- **Sky & Fog:** Warm sun-drenched sky (`#6CA9EC`), dusty terracotta-gold haze (`#EEDBC2`).
- **40-Block Intro Zone:**
  - `0–12 b`: Golden grass seas break open into `ochre_earth` rims and small `red_earth` windows; **Raisin Bushes** carry the transition edge.
  - `12–26 b`: Joined `8–16 b` `red_earth` openings dominate; first `2–3`-shrub **Black Thorn** clumps and lone **Impala Lilies** appear with clear `4+ b` walking lanes between clumps.
  - `26–40 b`: Full **Red-Earth Thornveld** — irregular `2–5`-shrub Black Thorn thickets, occasional **Copper Mopane** groves (`3–7` trees of mixed heights replacing scattered giants), and rare sunny-edge **Sickle Bush** accents.

### Asset Checklist (To Build in Neon Studio)
1. **Ground & Soil:**
   - Reuses our approved Warm Honey-Bronze harmonized `red_earth` (`#A04E31`), `ochre_earth` (`#A5713B`), `straw_turf` (`#B98B42`), and ragged `ground_fringe_*` overlays (`drylands_redesign_export.js`).
   - Adds optional **red-earth twig & dry leaf-litter scatter** under Mopane stands & Black Thorn thickets (rich Macrotermes termite forage!).
2. **Hero Tree — Mopane (*Colophospermum mopane*, `4–8 b` tall, `4–7 b` narrow crown):**
   - Multi-stem dark fissured bark silhouettes (plus one low coppiced scrub form!), built with Acacia-V2 6-connected limbs.
   - Iconic **paired butterfly-shaped leaf pixels** in **3 staggered seasonal/dryness foliage coats** (`olive_rain`, `ochre_turning`, `copper_russet`) mixed unevenly *within* each `3–7` tree stand so groves read rich and organic (never a uniform orange blanket!).
3. **Hero Shrubs & Small Discoveries (`PLANT-MAKER-ENGINE.md` craft):**
   - **Black Thorn (*Senegalia mellifera*, `1.3–2.2 b` tall, `~3 b` wide):** Main thicket bush — low dark crooked fork, diverging zigzag twigs, sparse gray-green leaflets, and subtle ivory hooks painted into twig cards (`3` outlines: low sprawling fan, upright crooked fork, half-dead open-sided shrub; brief cream-white post-rain flowering on part of a patch; walkable `4+ b` gaps between offset clumps; slowdown/snag optional on Claude's side).
   - **Sickle Bush (*Dichrostachys cinerea*, `1.5–2.5 b` tall):** Light airy vase-shaped flowering edge shrub with delicate hanging **two-tone pink-and-yellow lantern blossoms** & curled brown seed pods (`1–2` plants on sunny thicket fringes).
   - **Optional Floor Discoveries (after main thicket reads cleanly):** **Devil's Claw** (low `< 0.35 b` lobed mat w/ trumpet bloom & hooked pod) and **Tsamma Melon** (trailing `2–4 b` gray-green vine w/ smooth pale-striped round wild melons, distinct from woodland's spiky orange Horned Melon).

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
  3. **Shepherd's Tree (completes Biome #1)** — **IN PROGRESS NOW**.
  4. **Biome #3 Rocky Boulder Steppe** — Next (Corkwood, Aloe, Sansevieria, Bedrock Pavement).
  5. **Biome #4 Red-Earth Thornveld** — Final dryland biome (Mopane, Black Thorn, Sickle Bush, optional Devil's Claw & Tsamma).
  6. **Woodland Broadleaf Trees (Marula, Jackalberry, Leadwood)** & **Kopjes (with rock wildlife)** — Follow-up milestones!
