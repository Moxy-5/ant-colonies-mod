# Martial Eagle Eyrie, Style A Eggs, Ground Sticks, Remade FallenBranchBlock & Chicks

- **Branch:** `neon/studio` (ready for Claude to merge)
- **Status:** User-approved (2026-11-30) — all block models, textures, blockstates, and GeckoLib chick entities/clips exported & validated (`25,467` checks, `0` errors).
- **Generator Tools:**
  - `tools/eagle_nest_and_branches_export.js` (`node tools/eagle_nest_and_branches_export.js`)
  - `tools/martial_eagle_chick_export.js` (`node tools/martial_eagle_chick_export.js`)

## 1. Remade `FallenBranchBlock` (Drop-In Replacement — Zero Termite Code Changes!)
- **Files replaced in-place:** `models/block/fallen_branch_{base,middle,tip}_{0,1,2,3}.json` (all 12 models) + updated `textures/block/fallen_branch_bark_{0,1,2,3}.png`, `fallen_branch_end.png`, plus new `fallen_branch_bark_warm.png`, `fallen_branch_mud_crust.png`, `fallen_branch_mud_dry.png`.
- **100% Termite-Safe:** Preserves exact `FallenBranchBlock.java` dimensions (`BASE=5px`, `MIDDLE=4px`, `TIP=3px`, shrinking to `max(2, base - eaten)`), exact `blockstates/fallen_branch.json` states (`axis=x|z`, `part=base|middle|tip`, `eaten=0..3`), and center seams locked at `z = 8` on `x = 0` & `x = 16`.
- **Visual Upgrade:** Crooked 3-segment weathered logs, splintered butt ends, gnarled ascending forks & paired white thorns (`eaten <= 1`), and progressive Macrotermes ochre mud-casing shells (`eaten = 1..3`).

## 2. Four Ground Eagle Sticks (`antcolonies:eagle_stick`) & Carried Dead-Grass Tuft (`eagle_grass_tuft`)
- **Models & Blockstate:** `blockstates/eagle_stick.json` (`variant=fork|thorn|green|scatter` × `facing=north|east|south|west`) -> `models/block/eagle_stick_{fork,thorn,green,scatter}.json`.
- **Golden Dead-Grass Tuft (`models/block/eagle_grass_tuft.json`, NEW 2026-11-30):** Splayed bundle of golden savanna dry-grass blades pinched in the center where the eagle's beak clamps it during `grass_gather` → `fly_carry_grass` → `nest_place_grass`!
- **Gameplay wiring for Claude:** Shed beneath Umbrella Thorn & Camel Thorn canopies; Martial Eagles pick sticks up for wood/green-sprig steps (`1–24`, `27–31`), and **pluck dead savanna grass** for the cup-lining steps (`25`, `26`, `32`)!

## 3. Stick-by-Stick Progressive Cozy Martial Eagle Eyrie (`antcolonies:eagle_eyrie`, `build = 1..32`!)
- **UPGRADED 2026-11-30 (User ask: "actually build the nest stick by stick" + dead grass for lining!):**
  - **32 strictly additive block models:** `models/block/eagle_eyrie_build_1.json` through `eagle_eyrie_build_32.json` (`blockstates/eagle_eyrie.json` uses `build=1..32`; `eagle_eyrie_stage_{0..3}.json` kept synced as aliases of milestones `6`, `15`, `28`, `32`). Every single delivery increments `build` by `+1` and permanently locks that exact stick or grass cushion into place!
  - **Companion AI Build Plan (`assets/antcolonies/nest/eagle_eyrie_build_plan.json`):** Lists for every step `1..32`: `phase`, `material` (`fork`/`thorn`/`scatter`/`dead_grass`/`down`/`green`), `gather_clip` + `gather_tick`, `carry_clip`, `place_clip` + `place_tick` (`38` for sticks, `24` for dead grass), `carried_prop`, `stick_center`, `perch_pos`, and `approach_yaw`!
  - **Progression:** `1–6` Foundation Fork (`stage=0`) → `7–15` Stick Platform (`stage=1`) → `16–24` Upper Braided Basket Rim → `25–26` **Dead-Grass Straw Cushion & Bolster** (gathered from dry savanna grass!) → `27` Downy Feathers → `28` Fresh Green Acacia Rim Sprigs (`stage=2`, ready for eggs!) → `29–32` Multi-Year Ancient Fortress top-up (`stage=3`, weathered silver lower courses + refreshed grass/sprigs).
- **Textures:** `eyrie_bark_dark.png`, `eyrie_bark_warm.png`, `eyrie_straw_warm.png`, `eyrie_straw_deep.png`, `eyrie_down_feather.png`, `eyrie_leaf_fresh.png`.
- **Placement:** Sits dead-level on each tree's locked-in **Main-Trunk Goblet Cradle** `eyrie_goblet.anchor` (see `docs/handoff/savanna_acacias.md`).

## 4. Locked-In Style A Martial Eagle Eggs (`antcolonies:eagle_egg`, 4 States)
- **User-locked choice:** **Style A · Tilted 5-Tier Crisp Minecraft Voxel Stack** (`~0.43b`, leaning `22.5°` natively in the golden straw, crisp 16×16 pixel-art chalky cream shell with rufous-chestnut speckles).
- **Models & Blockstate:** `blockstates/eagle_egg.json` (`state=single|pair|pipping|hatched`) -> `models/block/eagle_egg_{1,2,pipping,hatched}.json`.
- **Textures:** `eagle_egg_base.png`, `eagle_egg_cap.png`, `eagle_egg_crack.png`, `eagle_egg_inner.png`, `eagle_egg_beak.png`, `eagle_egg_tooth.png`.

## 5. Martial Eagle Chicks (2 GeckoLib Growth Stages — `scale = 0.50`, `32 px = 1 block`)
Matches adult `martial_eagle` exact scale (`px = 0.03125`), `-Z` forward, feet at `y = 0.0`, zero `"parent": null`:

### Stage 1 · Downy Hatchling (`antcolonies:martial_eagle_hatchling`, `~0.45b` tall)
- **Assets:** `geo/entity/martial_eagle_hatchling.geo.json` (`19` bones, `66` boxes), `textures/entity/martial_eagle_hatchling.png` (`256×256`), `animations/entity/martial_eagle_hatchling.animation.json`, `body_plans/martial_eagle_hatchling.json`.
- **5 Approved Clips:**
  - `idle` (`3.6 s` loop) — curious wobbly cotton-ball looking up & around with blinking lids.
  - `beg` (`1.2 s` loop) — stretches **~64° UP** toward Mom's beak with wide rosy-pink gaping mouth & tongue + rapid fluttering stubby wings.
  - `sleep` (`4.0 s` loop) — curled cozily down into the straw, cheek tucked sideways, eyes peacefully shut.
  - `flap` (`1.65 s` loop) — Wing-Flap Exercise with 2× deeper downstroke (`+20°` up → `-48°` down) and airborne hop feet.
  - **`hatch`** (`6.8 s` one-shot) — full 4-phase hatching from the locked-in Style A egg using built-in `egg_bottom` & `egg_top` bones (0.0–1.6s wobble & kick → 1.6–2.6s top cap pops off & tumbles into straw → 2.6–4.35s first blink open & fluffy down shake → 4.35–6.8s first wobbly step & proud open-mouth chirp UP at Mom!). In all non-hatch clips, `egg_bottom` & `egg_top` scale cleanly to `[0, 0, 0]`.

### Stage 2 · Patchy Brancher (`antcolonies:martial_eagle_brancher`, `~0.78b` tall)
- **Assets:** `geo/entity/martial_eagle_brancher.geo.json` (`19` bones, `64` boxes), `textures/entity/martial_eagle_brancher.png` (`256×256`), `animations/entity/martial_eagle_brancher.animation.json`, `body_plans/martial_eagle_brancher.json`.
- **Look:** Authentic juvenile *Polemaetus bellicosus* plumage — pure white chest, belly & fluffy white eagle trousers contrasting with erupting scalloped silver-grey & slate wing/back feathers, pale-tipped juvenile tail, and golden-amber irises.
- **4 Approved Clips:** `idle` (`3.6 s`, neatly folded zero-clipping scalloped wings), `beg` (`1.2 s`, stretching ~64° UP with connected trousers), `sleep` (`4.0 s`), and `flap` (`1.65 s`, powerful 2× deeper downstroke `+24° → -52°` with wrist flex, airborne hop legs with zero torso gap, zero wing clipping).
