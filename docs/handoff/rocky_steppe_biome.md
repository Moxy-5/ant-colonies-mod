# Drylands Biome #3 — Rocky Boulder Steppe (`antcolonies:rocky_steppe`) + Drylands Impala Lily Remake

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-13
- **Status:** **Approved by user** across all 3 live 3D studio passes (`rocky_steppe_studio.html`, `corkwood_tree_studio.html`, `rocky_steppe_plants_studio.html`).
- **Exporters & Verifiers:**
  - `node tools/rocky_steppe_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`35` PNGs, `65` block models [`484` elements], `14` item models, `14` blockstates + `4` canonical specs)
  - `python tools/savanna_lilies.py counts` & `game` → **`OVERALL LEGALITY + ZERO-CLIP CHECK: PASS`** (Drylands Option A Impala Lily updated; Scarlet River Lily untouched)

---

## 1. Biome Identity, Atmosphere & Tree Rules

Inspired by **Samburu, Tsavo, Ruaha & Matobo** granite boulder country (low-to-mid boulder fields — **giant Kopjes remain parked** for later with rock wildlife):

- **Biome Key & Tags:** `antcolonies:rocky_steppe`, included in `#minecraft:is_savanna`.
- **Atmosphere (`effects`):** Bright crisp dry sky (`#64A8F2`), warm dusty-sandstone horizon haze (`#EAE0CE`), dusty olive foliage (`#9E9654`).
- **Existing Giant Tree Rules (Approved 2026-12-13, full matrix in `docs/plans/drylands-four-biomes.md`):**
  - **IN:** **Corkwood** (*Commiphora*, singles & pairs beside boulders) + **rare solitary Baobab** (shallow rock-gripping roots, wide negative space).
  - **OUT:** **No Umbrella Thorns**, **No Camel Thorns** (preserves boulder/Corkwood scale and deep-sand vs. shallow-granite ecology).
- **40-Block Gradual Intro Standard (`t = 0.0 → 1.0`, wobble `±4–6 b`):**
  1. **0–12 blocks:** Golden Grass Plains turf thins; `pebble_grit` & `steppe_grit` fingers creep in via ragged fringes (`ground_fringe_steppe_*`); scattered `savanna_cobbles`.
  2. **12–26 blocks:** Flush `bedrock_pavement` shelves peek cleanly through the grit; first small sunken B1 boulders & unflowered **Savanna Aloe** rosettes appear on sunny stone lips.
  3. **26–40 blocks:** Full **Rocky Boulder Steppe** — clustered B1 boulders (`1.0–4.0 b`), leaning **Corkwood** trees, blooming **Savanna Aloe** torches in full sun, shaded **Sansevieria** fans, sparse **Silver Bushman Grass**, remade **Drylands Impala Lilies** on sunny grit aprons, and rare solitary **Baobabs**.

---

## 2. Exported Asset Pack (`savanna/src/main/resources/`)

### A. Option A · Sun-Warmed Granite Ground & 4 New `BoulderShape.java` Formations
- **Reuses from Biomes #1 & #2:** `savanna_stone`, `savanna_boulder`, `savanna_cobbles`, `pebble_grit`, `ochre_earth`, `straw_turf`.
- **New Ground Blocks (`textures/block/` + `blockstates/` + `models/`):**
  - `steppe_grit` (`#AE926B` sun-warmed sandstone/granite gravelly earth — keep in `#minecraft:dirt` / `colonyframework:diggable` for Termites 2.0; zero cold grey blotches!).
  - `bedrock_pavement` (`lichen=false|true`, `#9E9384` flush weathered granite slab w/ hairline sand-filled seams + subtle orange/sage African rock lichen — solid non-diggable stone!).
  - `ground_fringe_steppe_{0,1,2,c}.png` (4 RGBA edge-bled ragged overlays for `GroundEdgeModel`).
- **4 New Drop-In `BoulderShape.java` Formations (`assets/antcolonies/worldgen/rocky_steppe_boulders.json`):**
  Exact `Lump(x, y, z, rx, ry, rz, square, undercut)` + `sink` parameters matching Claude's `savanna_boulder` octant & solid-underground `savanna_stone` engine:
  - `PAVEMENT_SHELF` (`sink: 0.54`, `~6×5×1.1 b` broad low basking granite apron)
  - `SPLIT_CREVICE` (`sink: 0.44`, `~5×4×2.1 b` twin fractured slabs w/ `1–1.5 b` shaded cleft for Sansevieria)
  - `SUN_LEDGE` (`sink: 0.40`, `~5×4×2.6 b` asymmetric sunny top slab w/ cool shaded undercut)
  - `TOR_STACK` (`sink: 0.36`, `~5×4×3.8 b` compact 3-tier weathered granite mini-tor)

### B. Option A · Copper & Olive Peel Corkwood (*Commiphora*) Tree Pack
- **Canonical Spec:** `assets/antcolonies/trees/corkwood_specs.json` (6 stages: `sapling`, `young`, `mature_form_a` Twisted Swollen Fork `55%`, `mature_form_b` Leaning Rock-Clinger `45%`, `ancient`, `dead_snag` + `fallen_log`).
- **Visual Craft:** Warm coppery-tan papery peeling bark (`#B87846`, `#E3C396` peel edges) revealing **photosynthetic sage-olive inner bark (`#7A844B`)**, continuous all-around bark (`corkwood_bark_top`, zero pith holes!), airy deciduous olive tip leaves (`normal`, `drying`, `shade`, `scorched` — drops bare in dry season while green inner bark stays alive!), and bleached bronze-silver **Dead Snag** + `corkwood_fallen_branch` termite debris.
- **16 PNGs, 9 Blockstates, 28 Block Models, 9 Item Models:** `corkwood_{log,wood,dead_wood,limb,root,leaves,seedling,planks,fallen_branch}` — `corkwood_limb` pre-wired to `"loader": "antcolonies:acacia_limb"`.

### C. Steppe Hero Plants (`PLANT-MAKER-ENGINE.md` Craft)
1. **Savanna Aloe (`antcolonies:savanna_aloe`, Option A · Blue-Teal & Coral Torch):**
   - `neoforge:composite` sculpted 3D thick toothed rosettes (`#4A7D6D` + `#D98936` amber spines) & `~1.8–1.9 b` blazing coral-orange-to-gold candelabra torches across all 6 stages (`sprout`, `young`, `rosette`, `buds`, `flowering`, `spent`) × `5` forms (`form=4` Flush Cardinal Wall-Hugger!).
   - Metadata: `data/antcolonies/savanna_aloe/metadata.json` (`#antcolonies:nectar_flowers` for honeybees, clumps of `2–4` on sunny rock lips with `0–1` flowering per clump, `tall_stalk` sway physics).
2. **Sansevieria (`antcolonies:sansevieria`):**
   - `neoforge:composite` stiff upright dark emerald blades with pale silver-sage horizontal tiger bands across `sprout`, `young`, and `5` grown forms (`0` 1-fan, `1` 2-fan, `2` 3-fan, `3` leaning cluster, `4` Flush Cardinal Wall-Hugger).
   - Metadata: `data/antcolonies/sansevieria/metadata.json` (place in `1–3` fans strictly on **shaded boulder sides** & inside `SPLIT_CREVICE` gaps).
3. **Silver Bushman Grass (`antcolonies:silver_bushman_grass`):**
   - Row-Free 4-Plane Star (`±45°`, `±22.5°`, `shade: false`, `cutout_mipped`) in `form=tall` (`0,1`) and `form=short` (`0,1`) feathery silvery-cream plumes tucked sparsely into gravelly grit pockets between boulders.

### D. Drylands Impala Lily Remake (Option A · Silver-Taupe Caudex & Arid Sage)
- **Updated via `tools/savanna_lilies.py` (`OVERALL LEGALITY + ZERO-CLIP CHECK: PASS`):**
  - Replaced woodland dark-walnut stems & wet forest-emerald leaves with a **sleek 2-tier swollen silver-taupe desert-rose bottle caudex** (`#B5ACA0` / `#CFC7BC` / `#877E73`) and **sun-baked arid sage-olive leaves** (`#3F532E` / `#5A7042` / `#7B935E`) so Impala Lilies fit seamlessly into Rocky Boulder Steppe, Red-Earth Thornveld, and Golden Grass Plains!
  - Preserves exact drop-in compatibility with `ImpalaLilyBlock`, `LilyShape`, `LilyRoom`, `LilySway`, and `LilyModelsTest` (Scarlet River Lily untouched).
