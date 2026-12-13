# Drylands Biome #4 — Red-Earth Thornveld (`antcolonies:red_thornveld`)

- **Author:** Neon (`neon/studio`) · **Date:** 2026-12-13
- **Status:** **Approved by user** across all 3 interactive 3D studio passes (`red_thornveld_studio.html`, `mopane_minecrafty_studio.html`, `red_thornveld_plants_studio.html`). Completes the **Drylands 4-Biome Asset Suite**!
- **Exporter & Verifier:** `node tools/red_thornveld_export.js game` / `verify` → **`VERIFY PASS: 0 errors`** (`38` block PNGs, `5` item PNGs, `97` block models [`242` MC 1.21.1 legal elements], `21` item models, `18` blockstates, `1` canonical tree spec, `4` plant metadata JSONs).

---

## 1. Biome Identity, Atmosphere & Giant Tree Matrix

Inspired by **Kalahari red-sand bushveld, Tsavo red-earth country, and northern Kruger / Limpopo Mopaneveld** — the warmest, most intimate dryland biome, built around **winding `4–8` block walkable red-earth game trails ("rooms & lanes")** flanked by crooked thorn thickets and cozy staggered olive-to-copper Mopane stands:

- **Biome Key & Tags:** `antcolonies:red_thornveld`, included in `#minecraft:is_savanna`.
- **Atmosphere (`effects`):** Sun-drenched sky (`#6CA9EC` / `7121388`), warm dusty terracotta-gold horizon fog (`#EEDBC2` / `15653826`), muted olive-gold foliage (`#9E9654`).
- **Existing Giant Tree Matrix (Approved 2026-12-13, `docs/plans/drylands-four-biomes.md`):**
  - **IN:** **Mopane** (`3–7` tree staggered groves replacing scattered giants), **Camel Thorn** (scattered singles towering over scrub — Kalahari authentic), **rare solitary Baobab** (with clear red-earth apron).
  - **OUT:** **No Umbrella Thorns**.
- **Existing Shrubs & Flowers Reused:** **Raisin Bush** (carries the 40-block intro edge), remade **Drylands Impala Lily** (silver-taupe caudex pops vividly against red clay), sparse **Dry Grass** in sheltered turf pockets only (never blocking the open red-earth game lanes!).
- **40-Block Gradual Intro Standard (`t = 0.0 → 1.0`, wobble `±4–6 b`):**
  1. **0–12 blocks:** Golden Grass Plains turf opens into `ochre_earth` rims and small `red_earth` windows; **Raisin Bushes** frame the transition edge.
  2. **12–26 blocks:** Joined `8–18 b` `red_earth` openings dominate; first `2–3`-shrub **Black Thorn** clumps, upgraded `thornveld_twigs`, and lone **Impala Lilies** appear with clear `4+ b` walking lanes.
  3. **26–40 blocks:** Full **Red-Earth Thornveld** — irregular `2–5`-shrub Black Thorn thickets, staggered **Cozy Draped Mopane** groves (`3–7` trees mixing Olive/Ochre/Copper + coppiced scrub + copper leaf litter), **Tsavo Red-Dust Bath Hollows**, sunny-edge **Sickle Bushes**, and rare **Tsamma Melons** & **Devil’s Claws**.

---

## 2. Exported Asset Pack (`savanna/src/main/resources/`)

### A. Pass 1 · Option A Warm Kalahari Terracotta Ground & Bushveld Props
- **Reuses from Biome #1 (`drylands_redesign_export.js`):** `red_earth` (`#A04E31`), `ochre_earth` (`#A5713B`), `straw_turf` (`#B98B42`), and ragged `ground_fringe_*` overlays (zero seam across the 40-block intro!).
- **New Ground Blocks (4-way rotated; keep in `#minecraft:dirt` / `colonyframework:diggable` for Termites 2.0):**
  - `red_earth_pebble` — worn terracotta game-trail soil flecked with pale quartz & dark ironstone grains.
  - `red_dust_earth` (`#B8613E`) & `red_dust_tracks` — powdery Tsavo red-clay dust-bath hollow floor + baked elephant foot-pad & warthog cloven hoof scuff tracks (`4–6 b` shallow saucers).
  - `red_dust_drift` (`layers=1..4` → `2, 4, 6, 8 px`) — stepped kicked-up red clay dust rims hugging dust hollows and thicket bases.
- **Ground Storytelling & Termite Forage Props:**
  - `mopane_leaf_litter` (`density=sparse|thick`) — `1 px` RGBA cutout carpet of paired copper/russet/ochre/olive fallen Mopane leaves under groves.
  - **`thornveld_twigs` (`variant=0..3` × 4 rotations):** Upgraded multi-variant 3D woody scatters for visual grounding & Macrotermes termite forage (`0` Crooked Tapered Y-Fork w/ splinter, `1` Zigzag Hooked Black-Thorn Sprig w/ 3D ivory prickles, `2` Mopane Branchlet w/ clinging dry copper/ochre leaves, `3` Sun-Bleached Broken Stick Bundle + bark curl).
  - `red_earth_burrow_mound` (`facing=north|east|south|west`) — optional low crescent red-dirt excavation spoil apron tucked beneath Black Thorn edges.

### B. Pass 2 · Variant 3 Cozy Draped Bushveld Mopane (*Colophospermum mopane*)
- **User Aesthetic Pick (Unique Savanna Mix):** Contrasts intentionally with the sculpted-limb giant acacias by giving Mopane groves a **cozy vanilla-plus Minecraft architecture** — **100% solid `1×1` full wood trunks**, **softer vanilla-native grooved bark (`#60544B`) with zero diagonal stripes & zero pith holes**, **fuller ~82% butterfly-leaf canopies** in **3 staggered coats (`olive`, `ochre`, `copper` + `shade` + `scorched`)**, and **1–2 block hanging corner drapes** (Azalea/Mangrove spirit) plus a chunky **coppiced elephant-hedged scrub** form!
- **Canonical Worldgen Spec:** `assets/antcolonies/trees/mopane_specs.json` (`sapling`, `coppiced_scrub` `20%`, `mature_bushveld` `50%`, `mature_cathedral` `30%`, `dead_snag` + grove coat weights `30% olive / 35% ochre / 35% copper` mixed *within* every `3–7` tree stand!).
- **Exported Blocks & Items:** `mopane_log`, `mopane_wood` (`charred=false|true`), `mopane_dead_wood`, `mopane_leaves` (`coat=olive|ochre|copper`, `shade`, `scorched`), `mopane_seedling`, `mopane_planks`, `mopane_fallen_branch`.

### C. Pass 3 · Option A Authentic Kalahari Jewel Flora (`PLANT-MAKER-ENGINE`, `neoforge:composite`)
1. **Black Thorn (`antcolonies:black_thorn`):**
   - `sprout`, `young`, `leafy`, `blooming` (brief post-rain cream puff flush on ~35% of shrubs in a patch) × `4` forms (`0` Low Sprawling Fan, `1` Upright Crooked Fork, `2` Weathered Half-Dead Open-Sided Shrub, `3` Flush Cardinal Wall-Hugger).
   - Metadata: `data/antcolonies/black_thorn/metadata.json` (`woody_shrub` sway, `hides`/`climbs`/`flower_perches`, non-damaging default per `Vegetation.md`, `4+ b` walkable gaps between `2–5`-shrub clumps).
2. **Sickle Bush (`antcolonies:sickle_bush`):**
   - Airy vase shrub with **3D hanging two-tone lilac-pink & sun-gold lantern blossoms** (`flowering`) → **twisted brown curly sickle pods** (`pods`), plus `sprout`, `young`, `leafy`, and Flush Wall-Hugger (`wall=true`).
   - Metadata: `data/antcolonies/sickle_bush/metadata.json` (`#antcolonies:nectar_flowers`, `1–2` sunny-edge accents on thicket fringes).
3. **Tsamma Melon (`antcolonies:tsamma_melon`):**
   - Sprawling dusty-sage vine (`sprout`, `vine`, `flowering`, `fruiting`) bearing **smooth chamfered 3D pale-jade wild melons marbled with jagged emerald stripes** (distinct from woodland’s spiky orange Horned Melon!).
   - **3 Crisp `16×16` Item Icons & Models:** `tsamma_melon`, `tsamma_melon_slice`, `tsamma_melon_seeds` + `data/antcolonies/tsamma_melon/metadata.json`.
4. **Devil’s Claw (`antcolonies:devils_claw`):**
   - Rare `<0.35 b` creeping desert mat (`sprout`, `leafy`, `flowering`, `pod`) with **3D magenta-violet trumpet blossoms w/ golden throats** → **woody grappling-hook claw dry pod** (visual/collectible, zero snagging!).
   - **2 Crisp `16×16` Item Icons & Models:** `devils_claw_pod`, `devils_claw_seeds` + `data/antcolonies/devils_claw/metadata.json`.
