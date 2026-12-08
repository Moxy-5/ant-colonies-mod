# Handoff Card: East African Lowland Honeybee & Savanna Beehives (`antcolonies:honey_bee`)

- **Status:** User-Approved across Phases 1–3 & Offline Verified (`0/12` clips & `0/21` switches flagged on **Worker, Drone, and Queen**; `body_plan.py check` `48/48 OK`; `50` block models / `1,468` elements / `304` blockstate variants / `1,982` curtain slots validated with `0` errors) | **Branch:** `neon/studio`
- **Mod & Family:** `savanna` (`antcolonies`) | **Family:** `six_legged` | **Master Plan:** `docs/plans/east-african-honey-bees.md`
- **Ecosystem Role:** East African lowland honeybee (*Apis mellifera scutellata*) living in two savanna colony forms — **Type A Exposed Hanging 7-Plate Open Parallel Combs** (suspended beneath horizontal umbrella thorn / camel thorn / sycamore fig limbs) and **Type B Hollow Tree Cavity Hives** (inside Baobab & Acacia trunks) — wrapped in a zero-lag living curtain of the exact same 26-cube Worker bees that peel off into a fierce 40–60 block pursuit swarm, physically **land on Steve/honey badgers to sting (`cling_sting`)**, and break off back to their hive once the target leaves range or dives into water.
- **Generators:**
  - `tools/honey_bee_models.py` — Unified 26-cube Worker (+2c pollen + 3c attack-only physical 3D curved obsidian fang stinger), 26-cube Drone, and 27-cube Queen (+3c royal fang) geometries + crisp `256×256` RGBA pixel-art painters
  - `tools/honey_bee_anims.py` — 12 shared verified GeckoLib clips (incl. `cling_sting`, `dive_sting`, `waggle_dance`, `entrance_fan`, `flower_forage`) + game exporter
  - `tools/beehive_models.py` — Single source of truth for all 10 strictly additive Type A Hanging stages, 7 Type B Cavity stages (Acacia & Baobab), 16-tile crisp pixel-art atlas, and area-equalized shingled bee curtain slots
  - `tools/beehive_export.py` — Minecraft resource exporter & automated validator (`textures/block/`, `models/block/`, `models/item/`, `blockstates/`, `beehive/curtain_slots.json`)

---

## 1. Unified 26-Cube Bee Castes, Scale & Renderer Notes (Phase 1)

- **Unified Model Rule (User Requirement):** Use the **exact same 26-cube Worker model & texture (`honey_bee.geo.json` + `honey_bee.png`)** on Hero GeckoLib mobs, the chunk-baked resting hive curtain (`~220–240` bees), and the batched flying angry pursuit swarm (`~100–130` bees) so there is zero close-up vs. wall mismatch at player apiaries.
- **Scale:** `MODEL_SCALE = 0.142f` (`1 model px = 0.008875 blocks`)
  - **Worker (`honey_bee.geo.json`):** `~0.23 blocks` long — `25` bones, **`26` calm cubes** (+`2` toggleable pollen basket cubes on `pollen_l`/`pollen_r`, +`3` attack-only curved obsidian fang stinger cubes on `stinger` = `31` total in file; `0` face clashes, `game_faces=True`, exact `minY = 0.000 px`).
  - **Drone (`honey_bee_drone.geo.json`):** `~0.28 blocks` long — `22` bones, **`26` cubes** (chunkier barrel thorax, oversized wrap-around compound eyes, blunt darker tail, **no pollen baskets and no stinger**).
  - **Queen (`honey_bee_queen.geo.json`):** `~0.34 blocks` long — `24` bones, **`27` calm cubes** (+`3` attack-only curved royal sabre fang cubes on `stinger` = `30` total; elongated 4-segment golden-amber abdomen extending past folded wings).
- **Suggested Hitbox:** `0.26 × 0.22` (Worker/Drone), `0.34 × 0.24` (Queen)
- **Renderer Note (CRITICAL):**
  1. Render with **`RenderType.entityTranslucent(texture)`** (or translucent wing pass + cutout fur pass) so the frosted milky veined wings keep their semi-transparent alpha AND the 3 golden thorax fur fins + 2 bent `L`-shaped alpha-cutout antennae render crisply double-sided (`noCull`).
  2. **Hide Conditional Bones at Rest (`GeoBone.setHidden(true)`):**
     - **`stinger` (3-cube curved obsidian fang):** **ALWAYS hidden (`setHidden(true)`) at rest, while crawling, foraging, hovering, cruising, and on EVERY resting curtain/swarm bee!** Unhide ONLY during **`dive_sting`** and **`cling_sting`** (or during `stinger` keyframes when stinging).
     - **`pollen_l` & `pollen_r` (2 golden pollen baskets):** Hidden by default; unhide ONLY on returning Hero forager workers carrying pollen back to the hive.
- **Exported Entity Files (`savanna/src/main/resources/assets/antcolonies/`):**
  - `geo/entity/honey_bee.geo.json`, `honey_bee_drone.geo.json`, `honey_bee_queen.geo.json`
  - `textures/entity/honey_bee.png`, `honey_bee_drone.png`, `honey_bee_queen.png` (`256×256` RGBA)
  - `animations/entity/honey_bee.animation.json` (shared across all 3 castes!)
  - `body_plans/honey_bee.json` (registered in `body_plans/index.json`)

---

## 2. 12 Shared Verified Animation Clips (`blend = 3` ticks, `0/12` clips & `0/21` switches flagged)

All 12 clips were verified cleanly on **Worker, Drone, and Queen** (`0` flags on all three):

| Clip | Length | Loop | Ground / Air | Behavior & Gameplay Wiring |
|---|---|---|---|---|
| `idle_crawl` | `3.00 s` | `loop` | Grounded (`y=0`) | Calm hive-wall / branch poise with gentle abdomen breathing & alternating antenna sweeps (`stinger` hidden). |
| `walk` | `0.60 s` | `loop` | Grounded (`y=0`) | Zero-slide 6-leg alternating tripod comb crawl (**`0.1065 b/s`** / `12.0 px/s`). |
| `flower_forage` | `1.50 s` | `loop` | Grounded (`y=0`) | Nose-down nectar sip on savanna flowers with rapid antenna probing & hind-leg pollen packing (unhide `pollen_l`/`pollen_r` after foraging). |
| `entrance_fan` | `0.60 s` | `loop` | Grounded (`y=0`) | Guard/climate cooling stance on hive rim/apron: abdomen lifted exposing Nasonov scent tip while wings beat rapidly. |
| `waggle_dance` | `1.80 s` | `loop` | Grounded (`y=0`) | Iconic figure-8 side-to-side waggle run + short wing buzz pulses performed by returning Hero scouts on the comb. |
| `takeoff` | `0.55 s` | `hold` | Ground → Air | Smooth launch from `idle_crawl(0)` into `hover_fly(0)` with forward-tucked legs and rapid wing acceleration. |
| `hover_fly` | `0.40 s` | `loop` | Airborne | Upright hovering flight around flowers, hive aprons, or around targets before latching on. |
| `cruise_fly` | `0.36 s` | `loop` | Airborne | Streamlined pitched-forward high-speed flight for forage commuting, angry pursuit, and returning home. |
| `land` | `0.50 s` | `hold` | Air → Ground | Cushioned 6-leg braking touchdown from `hover_fly` onto comb, flower, or target (`land -> idle_crawl` or `land -> cling_sting`). |
| `dive_sting` | `0.85 s` | `hold` | Airborne | Mid-air swoop jab (**unhide `stinger`**; **damage/sting hit tick = `10`** / `0.50 s`), seamlessly returning to `hover_fly(0)`. |
| `cling_sting` | `1.20 s` | `hold` | Target Surface | **Signature Land-on-Steve Attack!** Bee lands & grips tight onto target's body/arm/shoulder with all 6 legs (`0–0.25 s`), curls abdomen steeply downward & drives the **3-cube curved obsidian fang stinger** deep into the target (**unhide `stinger`**; **damage/sting hit tick = `9`** / `0.45 s`), holds brief recoil buzz (`0.55–0.80 s`), then **kicks off into air** cleanly ending at `hover_fly(0)` / `cruise_fly(0)`! |
| `death` | `0.65 s` | `hold` | Grounded (`y=0`) | Gentle side-curl settle cleanly above `y = 0.000`. |

### Land-on-Target & Water-Evade AI Behavior (User Request, 2026-12-07)
- During an angry hive defense, **4–6 real Hero Guard Bees** accompany the batched `AngryBeeSwarmEntity` vortex (`r >= 0.68 b` hollow eye around camera):
  1. A Hero Guard swoops onto an open surface point on the player/honey badger (arm, torso, or shoulder), plays `land -> cling_sting` (unhiding `stinger`, dealing sting damage at **tick `9`**), then pops off cleanly at clip end into `hover_fly` / `cruise_fly`.
  2. **Water Evade / Range Recall:** The moment the player **dives into water** (`isInWater()` / `isUnderWater()`) or moves past pursuit range (`40–60` blocks from home hive), every clinging Hero Guard immediately aborts/pops off into `cruise_fly` straight back to its home hive (and the `AngryBeeSwarmEntity` hovers briefly over the water surface before returning home and re-shingling onto the comb!).

### Verified Switch Graph (`0/21` switches flagged at `blend = 3` ticks)
- `idle_crawl <-> walk`, `idle_crawl <-> flower_forage`, `idle_crawl <-> entrance_fan`, `idle_crawl <-> waggle_dance`
- `idle_crawl -> takeoff -> hover_fly <-> cruise_fly`
- `hover_fly <-> dive_sting`, `hover_fly -> land -> idle_crawl`
- `idle_crawl -> cling_sting`, `land -> cling_sting`, `cling_sting -> hover_fly`, `cling_sting -> cruise_fly`
- `idle_crawl -> death`

---

## 3. Multi-Stage Beehive Blocks, Textures & Curtain Slots (Phases 2–3)

All block assets are exported, validated (`0` errors), and live under `savanna/src/main/resources/assets/antcolonies/`:

### A. 15 Crisp `32×32` Pixel-Art Block Textures (`textures/block/beehive_*.png`)
- **Comb anatomy:** `beehive_capped_honey.png`, `beehive_pollen_band.png`, `beehive_brood_heart.png`, `beehive_fresh_wax_rim.png`, `beehive_burr_wax.png`, `beehive_propolis_collar.png`, `beehive_honey_drip.png`, `beehive_queen_cup.png`, `beehive_raided_honey.png`, `beehive_abandoned_wax.png`
- **Cavity & bark:** `beehive_acacia_bark.png`, `beehive_baobab_bark.png`, `beehive_hollow_heartwood.png`, `beehive_entrance_slit.png`, `beehive_bark_cut_rim.png`

### B. Type A (Flagship) — Exposed Hanging Open Parallel Combs (`blockstates/hanging_beehive.json`)
- **Blockstate Properties:** `facing={north,east,south,west}`, `half={upper,lower}`, `stage={stage_0..stage_7,raided,abandoned}` (80 variants total).
- **10 Strictly Additive Stages** (`models/block/hanging_beehive_<stage>_{upper,lower}.json` + `beehive_empty.json` for early single-block lowers):
  - `stage_0` (`95` bees, upper only) — Founding Swarm Bivouac (propolis collar + hanging teardrop bee cluster, 0 wax yet)
  - `stage_1` (`108` bees, upper only) — 2 pale-ivory starter wax tongues
  - `stage_2` (`128` bees, upper only) — 3 parallel plates + first brood core
  - `stage_3` (`155` bees, `1×2`) — 5 parallel plates + honey crown & pollen band emerge
  - `stage_4` (`180` bees, `1×2`) — Deeper 5-plate teardrop + inter-plate burr-comb wax bridges
  - `stage_5` (`205` bees, `1×2`) — Outer plates 1 & 7 bud out (all 7 plates present)
  - `stage_6` (`230` bees, `1×2`) — **Mature 7-Plate Savanna Fortress** (puffed honey crown + golden honey drips)
  - `stage_7` (`265` bees, `1×2`) — **Swarming Prep** (+3 peanut-shaped hanging Queen Swarm Cups along bottom rim + festoon beard)
  - `raided` (`90` bees, `1×2`) — Honey-badger clawed gash exposing liquid honey & heavy drips
  - `abandoned` (`0` bees, `1×2`) — Weathered dry khaki-grey empty combs (safe beeswax harvest)
- **Flush Branch Weld:** Upper propolis collar meets `Y = 16.0` flush against the underside of the overhead acacia/fig limb (`pos.above()`).

### C. Type B — Hollow Tree Cavity Hive (`blockstates/cavity_beehive_{acacia,baobab}.json`)
- **Blockstate Properties:** `facing={north,east,south,west}`, `half={upper,lower}`, `opened={false,true}`, `stage={stage_1,stage_3,stage_5,stage_6,stage_7,raided,abandoned}` (112 variants each).
- **Flush Trunk Fit:** Outer bark shell is normalized to exact `[0..16]` so it tiles seamlessly into Acacia and Baobab tree trunks, while the dark mahogany propolis knot collar (`Z = 15.5..17.0`), dark entrance slit, and worn golden-wax landing apron (`Z = 15.5..17.6`) project proudly out from the bark face.
- **`opened=false`:** Intact hollow trunk exterior (`cavity_beehive_{acacia,baobab}_closed_{upper,lower}.json`).
- **`opened=true`:** Cracked/cutaway hollow cavern exposing dark heartwood walls + 5 tightly spaced parallel cavity combs across all 7 stages (plus `queen_perch` coordinate where `honey_bee_queen` spawns when opened!).
- **Item Models:** `models/item/hanging_beehive.json`, `cavity_beehive_acacia.json`, `cavity_beehive_baobab.json`.

### D. Living Bee Curtain & Angry Swarm Slot Data (`assets/antcolonies/beehive/curtain_slots.json`)
- **`1,982` pre-computed surface slots** across every Type A & Type B stage, anchored relative to the center-bottom of the `upper` hive block `[blockX + 0.5, blockY + 0.0, blockZ + 0.5]` (`Y ∈ [-1.0..+1.0]`):
  - Each slot stores `pos [x,y,z]`, outward unit normal `norm [nx,ny,nz]`, `yaw_j`, `phase`, and `launch_rank` (already sorted ascending so the lower belly & outer bees peel off first when the hive gets angry!).
  - **Zero-Lag Rendering Blueprint:**
    1. **Static Resting Wall (~85% of bees):** Bake directly into the hive's static chunk/section mesh (like Acacia V2 limbs → `~0.00 ms/frame` CPU, Sodium & Iris shadow-safe) by stamping the pre-baked resting 26-cube Worker geometry (excluding `stinger`, `pollen_l`, `pollen_r`) at each slot using head-up clinging basis `X = U × N`, `Y = N`, `Z = -U` with `curtain_shingle_pitch_rad = 0.16`.
    2. **Smoked / Parted:** Keep `smoked_keep_ratio = 0.34` (retreat to upper crown/back so golden combs glow cleanly).
    3. **Angry Eruption (`AngryBeeSwarmEntity`):** Peel the first `min(120, floor(slots * 0.52))` lowest-`launch_rank` bees off the wall into 1 batched dynamic pass using 2 pre-baked wing-up/wing-down 26-cube Worker poses, orbiting the target with `angry_vortex_min_radius_blocks = 0.68` so the player's camera never gets blinded, while `4–6` Hero Guard mobs run `cling_sting`.

---

## 4. Zero-Lag Performance & Multi-Hive Optimizations (Hard Requirements)

These optimizations are mandatory so 4–5 bustling player-kept hives at home cost **<10% of a termite mound's CPU/GPU budget** (target: **`~0.2 ms/tick` server, `~0.5 ms/frame` client**, verified with `/antcolonies perf`):

1. **Layer 1 — Lightweight `HiveBrain` (Data Only, `~0.01 ms/tick`):**
   - Stores colony numbers (`workers`, `nurses`, `foragers`, `guards`, `brood`, `honey`, `pollen`, `wax`, `stage`, `mood`, `alarm`, `forageSpots[3..5]`).
   - Ticks **1×/sec** only when a player is nearby; **`0.000 ms/tick` when unloaded** (pure catch-up math on return).
   - **Zero per-bee block scanning:** Caches `3–5` nearby flower / acacia-crown / pan-water coordinates once on spawn and refreshes lazily **once per in-game day**.
2. **Layer 2 — Static Chunk-Baked Multi-Stage Comb Blocks (`0.00 ms/tick`):**
   - **Zero ticking `BlockEntity` instances** per comb block. Growth, raiding, and absconding are plain blockstate swaps baked straight into Minecraft's chunk mesh.
   - **Zero brood entities:** Eggs, larvae, and capped pupae live purely in the comb block textures.
3. **Layer 3 — Strict Hero Mob Cap (`antcolonies:honey_bee`, `4–8` per Active Hive):**
   - Spawn real GeckoLib Hero mobs **only within `32` blocks** of a player (`2–3` entrance guards/fanners + `3–5` flower/water foragers; **`0` at night, in rain, or past `32` blocks**).
   - Spawn `honey_bee_queen` as a real entity **only** when a cavity brood nest is cracked open (`opened=true`) or during a live swarming/bivouac split.
4. **Layer 4 — Zero-Lag Curtain, Far LOD & Single-Entity Swarm:**
   - **Static Chunk-Baked Resting Wall (`~85%` of curtain bees):** Baked directly into the hive's static chunk/section mesh (`~0.00 ms/frame` CPU, automatic Sodium & Iris shader shadows).
   - **1 Batched Dynamic Pass (`~15%` active shimmers + `~100–130` flying angry bees):** Drawn from **2 pre-baked wing-up/wing-down poses** of the unified 26-cube Worker model (tunable down to `85–100` flying bees if vanilla non-Sodium profiling needs headroom).
   - **Far-Distance LOD (`>24` blocks):** Swap wall/swarm bees to a lightweight **`~6`-cube LOD** past `24` blocks where each bee is only `2–3` pixels on screen.
   - **1 `AngryBeeSwarmEntity` + 1 Dynamic 3D `TickableSoundInstance` Buzz:** Never spawn 100 server bee entities or 100 individual sound channels — one `AngryBeeSwarmEntity` handles pursuit (`40–60` blocks), stinging, smoke calming, and water-dive evasion alongside `4–6` close-up Hero Guard mobs running `cling_sting`.

---

## 5. Verification Checklist
- [x] `body_plan.py check`: **`honey_bee: OK`** (`48/48 OK`)
- [x] `clip_check.py honey_bee "*" --switches --fresh` (Worker): **`0/12` clips & `0/21` switches flagged**
- [x] `clip_check.py honey_bee "*" --model honey_bee_drone --switches --fresh`: **`0/12` clips & `0/21` switches flagged**
- [x] `clip_check.py honey_bee "*" --model honey_bee_queen --switches --fresh`: **`0/12` clips & `0/21` switches flagged**
- [x] `beehive_export.py` automated validation: **`15` block textures, `50` block models (`1,468` elements), `3` blockstates (`304` variants), `3` item models, `1,982` curtain slots -> `0` errors**
- [x] User visually inspected & approved all 3 castes, 3D curved fang stinger, all 12 animations (incl. `cling_sting` on Steve's arm), and all Type A & Type B hive stages in live interactive WebGL sidebar viewers
