# East African Honey Bees (*Apis mellifera scutellata*) — Master Plan

**Created:** 2026-12-06 (Neon Studio + User planning session)
**Branch:** `neon/studio` (model/block/animation assets) → handoff to Claude for Java gameplay & worldgen.

---

## 1. Vision & Core Goals
- **Species:** East African lowland honey bee (*Apis mellifera scutellata*) — famous for sleek golden-banded workers, exposed parallel hanging combs in savanna trees, hollow-trunk cavity hives, aggressive long-range colony defense, swarming, and absconding.
- **Art Direction (User, 2026-12-06):** *"Realistic as inspiration, not all in on realism, and really good in Minecraft."* Crisp `16 px = 1 block` voxel craft, zero blurry noise, zero Z-fighting, readable from 30 blocks away and richly detailed up close.
- **Zero-Lag Mandate:** Must feel 10× more alive than termites while costing **<10% of a termite mound's CPU/GPU budget** (target: `~0.2 ms/tick` server, `~0.5 ms/frame` client for a bustling mature hive).

---

## 2. Approved Decisions (2026-12-06)

### Scale & Unified Model Budget (Approved 2026-12-06)
- **One Single Unified Bee Model Everywhere (Zero Hero-vs-Curtain Mismatch!):** Every worker bee — whether foraging on flowers, clinging on the living hive curtain, or chasing a player in an angry swarm — uses the **exact same `24–28`-cube model & pixel-art texture** (no low-poly wall blobs next to detailed Hero bees). Far-distance LOD (`~6` cubes) only swaps in past `>24` blocks where a bee is `2–3` pixels on screen.
- **Worker (`0.23` blocks / `3.7 px`):** **`24–26` cubes** (`28` with toggleable golden pollen baskets) — head + sculpted compound eyes + bent antennae, 2-piece fuzzy golden thorax, 3-segment tapered striped abdomen, 4 veined alpha-cutout wing plates (`RenderType.entityCutoutNoCull`), and 6 articulated 2-segment legs.
- **Drone (`~0.28` blocks):** **`~24–26` cubes** (chunkier barrel body, large wrap-around compound eyes, no pollen baskets or stinger).
- **Queen (`~0.34` blocks):** **`~28–30` cubes** (sleek elongated tapered golden-amber abdomen extending past folded wings).
- **Brood (eggs, larvae, capped pupae):** Painted/modeled directly on the comb blocks — **zero brood entities**.

### Full Mature Beehive Designs (Approved Baseline)
Both savanna hive types will be built, sharing one cohesive wax/propolis/comb art language:
1. **Type A (Flagship) — Exposed Hanging Open Parallel Combs** *(User picked Style 1: Open Parallel Combs)*:
   - Suspended beneath horizontal **umbrella thorn**, **camel thorn**, or **sycamore fig** limbs (`1×2` block vertical footprint, `~3.9 b²` exposed outer surface).
   - **7 sculpted crescent parallel wax plates** (`2 px` thick separated by crisp `1 px` shadowed bee-space channels), tapering outward into a natural rounded teardrop silhouette, welded to the branch underside with a dark-mahogany **propolis collar** and subtle wax burr-comb bridges.
   - **Concentric Biological Comb Zones:** Pale-gold **capped honey arch** (puffed top crown + subtle honey drips) → multicolored marigold/orange **savanna pollen crescent** → aged amber-mahogany **brood heart** (domed pupae + scattered open pearly larvae) → scalloped pale buttercream **fresh wax bottom rim**.
   - **Visual States (plain blockstates, zero ticking BlockEntities):** `intact`, `swarming` (peanut-shaped hanging queen cups on bottom rim), `raided` (clawed gash + dripping golden honey), `abandoned` (weathered dry pale khaki-grey empty wax).
2. **Type B — Hollow Tree / Baobab & Camel Thorn Cavity Hive**:
   - **Exterior Bark Block:** Seamless host-tree bark (Baobab / Camel Thorn) with a sculpted dark-mahogany **propolis resin knot** framing a pitch-dark entrance slit and a worn golden-wax landing apron lip.
   - **Interior Cavity Comb Blocks (`1×2` hollow):** Exposed when a player or honey badger breaks into the trunk — dark hollow heartwood cavern packed with **5 tightly spaced parallel cavity combs** (heavy honey crown at top, pollen arc, deep brood heart where the Queen hides).

### Living Bee Curtain & Angry Pursuit Swarm (Approved 2026-12-06)
- **Measured Coverage (`0.23 b` bees on `~3.9 b²` hanging hive):**
  - **Calm Living Shield:** **`~220–240` shingled real 3D bees** (~85–92% cover, head-up roof-tile overlapping, leaving subtle honey-crown/wax-rim peeks; minimum believable wall `~155`, full 100% wild mantle `~285`).
  - **Smoked / Parted:** Curtain calms and parts down to **`~75–85` bees**, exposing the golden honey & brood combs for safe harvesting.
  - **Warning Stage:** Curtain ripples with defensive **shimmer waves** while **`~20–24` scout guards** peel off to head-butt and buzz the intruder.
  - **Angry Pursuit Eruption:** **`~100–130` bees physically peel right off the hive curtain** (visibly thinning the wall to `~100` brood nurses) and stream into a fast **hollow-eye vortex (`r >= 0.68 b` around player face)** chasing for 40–60 blocks (plus `4–6` real Hero Guard mobs that physically **land on Steve / honey badgers**, play **`cling_sting`** gripping tight with all 6 legs to drive their 3D curved obsidian fang in, then launch off into **`hover_fly` → `cruise_fly`** back to their hive once the target passes pursuit range or dives into water!), then fly back and re-shingle onto the comb when the chase ends.
- **Zero-Lag Multi-Hive Rendering (Supports 4–5 Player-Kept Hives at Home):**
  - Resting curtain bees (`~85%`) are **baked into the hive's static chunk mesh** (like Acacia V2 limbs → `~0.00 ms/frame` CPU, automatic Sodium & Iris shader shadows).
  - Active shimmering/fanning wall bees (`~15%`) and the **`~100–130` flying swarm bees** render in 1 batched pass from **2 pre-baked wing-up/wing-down poses** using the exact same `24–26`-cube unified bee model (tunable to `85–100` flying bees if vanilla non-Sodium profiling needs headroom).
- **Build Order (User, 2026-12-06):** Design & animate the unified **East African Honey Bees first** (Phase 1), then build the **additive hive growth stages + final living curtain & swarm visuals** using the approved bee models (Phase 2).

---

## 3. Zero-Lag Architecture Strategy (Fixing Every Termite Bottleneck)
Directly addressing the four bottlenecks measured in `docs/plans/far-colonies-speed.md` and `docs/research/crowds-and-performance.md`:

1. **Layer 1 — Lightweight `HiveBrain` (Data Only, `~0.01 ms/tick`):**
   - Stores colony numbers (`workers`, `nurses`, `foragers`, `guards`, `brood`, `honey`, `pollen`, `wax`, `stage`, `mood`, `alarm`, `forageSpots[3..5]`).
   - Ticks **1×/sec** when a player is nearby; **0.000 ms/tick** when unloaded (pure catch-up math on return).
   - **Zero per-bee block scanning:** Caches 3–5 nearby flower / acacia-crown / pan-water coordinates once on spawn and refreshes lazily once per in-game day.
2. **Layer 2 — Static Baked Multi-Stage Comb Blocks (`0.00 ms/tick`):**
   - No ticking BlockEntities per comb. Growth and damage are plain blockstate swaps occurring only every several in-game minutes/hours, baked straight into Minecraft's chunk mesh (like Acacia V2 & the 32-step Eagle Eyrie).
3. **Layer 3 — Hero Real Mobs (`antcolonies:honey_bee`, Cap 4–8 per Active Hive):**
   - Full GeckoLib mobs spawned **only within 32 blocks** of a player (2–3 entrance guards/fanners + 3–5 flower/water foragers; **0** at night/rain or past 32 blocks).
   - Enables close-up inspection, waggle dances, flower pollination, and predation by dragonflies, mantises, chameleons, and bullfrogs.
   - Queen spawns as a real entity only when a cavity brood nest is cracked open or during a live swarming/bivouac split.
4. **Layer 4 — Batched Visual Swarm / Curtain & Single-Entity Attack Swarm:**
   - Visual look to be designed with the user **after Phase 1 (the bees)** is approved, keeping the same hard performance rule: **one batched client renderer + one dynamic 3D `TickableSoundInstance` buzz** instead of 100 individual server entities and 100 sound channels.
   - Angry pursuit uses **1 `AngryBeeSwarmEntity`** (handling target tracking, stinging damage, smoke calming, and water-dive evasion for 40–60 blocks) + **4–6 close-up Hero Guard Bees**.

---

## 4. Planned Growth Lifecycle & Savanna Ecosystem Ties
- **Additive Growth Stages (derived from the approved full hive in Phase 2):**
  - `Stage 0`: Founding Swarm Bivouac (teardrop cluster beneath a limb)
  - `Stages 1–2`: Starter Wax Tongues (2–3 small pale-ivory crescents)
  - `Stages 3–5`: Expanding Parallel Combs (5–7 golden combs with honey/pollen/brood rings)
  - `Stages 6–8`: Mature Savanna Fortress (full 7-plate hanging hive or full 5-plate cavity hive)
  - `Stage 9`: Swarming Prep (peanut queen cells on bottom rim → colony splits into a flying swarm that founds a new Stage 0 bivouac 40–120 blocks away)
  - `Absconding`: Severe raid, wildfire, or prolonged starvation causes the entire colony to abandon the hive, leaving dry weathered empty combs behind.
- **Ecosystem Hooks:**
  - **Smoke Calming:** Campfire/smoking torch beneath the hive calms guards for safe harvesting.
  - **Death's-Head Hawk Moth (*Acherontia atropos* — already built!):** Nocturnal honey raider sneaking into hives.
  - **Honey Badger & Greater Honeyguide (planned):** Honeyguide leads badgers/players to hives; badgers raid combs while tanking stings, leaving exposed wax for the honeyguide.

---

## 5. Build Roadmap (Neon Studio → Claude)

1. **Phase 1 (DONE — Neon):** Design & animate the **East African Honey Bee** (`worker` w/ toggleable pollen baskets + 3-cube attack-only curved obsidian fang stinger, `drone`, `queen`) through the full Model Workshop (`0/12` clips & `0/21` switches flagged on all 3 castes: `idle_crawl`, `walk`, `hover_fly`, `cruise_fly`, `takeoff`, `land`, `flower_forage`, `entrance_fan`, `waggle_dance`, `dive_sting`, `cling_sting`, `death`).
2. **Phase 2 (DONE — Neon):** Derived all **10 strictly additive Type A Hanging stages** (`stage_0`..`stage_7`, `raided`, `abandoned`) + **7 Type B Hollow Cavity stages** (Acacia & Baobab exterior bark + interior cutaway w/ Queen) wrapped in the approved 26-cube living bee curtain & angry swarm.
3. **Phase 3 (DONE — Neon):** Exported & validated all Minecraft `.geo.json`, `.png`, `.animation.json`, `body_plans/`, `15` block textures, `50` block models (`1,468` elements), `3` blockstates (`304` variants), `3` item models, `beehive/curtain_slots.json` (`1,982` slots), and handoff card (`docs/handoff/east_african_honey_bee.md`) on `neon/studio`.
4. **Phase 4 (NEXT — Claude):** Implement `HiveBrain`, multi-stage hive blocks, `HoneyBeeEntity`, batched curtain/swarm renderer, `AngryBeeSwarmEntity`, smoke calming, swarming/absconding, ecosystem hooks, and `/antcolonies perf` verification.
