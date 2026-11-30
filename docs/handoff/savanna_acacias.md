# Savanna Acacias Remake — Umbrella Thorn (`V1`) & Camel Thorn (`V3`)

- **Branch:** `neon/studio` (ready for Claude to merge)
- **Status:** User-approved (2026-11-30) — textures, 3-form × 9-stage blueprints, and Main-Trunk Goblet Cradle eyrie anchors exported & validated (`25,467` checks, `0` errors).
- **Generator Tool:** `tools/acacia_art_export.js` (`node tools/acacia_art_export.js`)
- **Test Blueprint Snapshot:** `savanna/src/test/resources/acacia_shapes_viewer.json.gz` (18 blueprints: `umbrella|camel` × forms `A|B|C` × seeds `1..3`)

## Approved Architecture (Replaces M7.5 `UmbrellaShape.java` & `AcaciaShape.java`)
Keep all existing tree gameplay (`Forest`, `TreeLife`, `TreePlacer`, `DeadWood`, `HeartRot`, `TreeFire`, `TreeLands`, `GiantTreeStructure`, `EagleHomes`). Leave Baobab, Sycamore Fig, and Doum Palm untouched.

### 1. Umbrella Thorn (*Vachellia tortilis*)
- **Scale:** Grounded heroic (`~18.2–22.0b` tall, `~38–44b` crown diameter).
- **Wood System (`V1` — Uniform `1/3`-Block Micro-Voxel):** Chunk-baked sculpted micro-voxels (`5.33 px` grid via `IDynamicBakedModel`, matching `DoumModel.java` architecture with per-chunk-section slicing & world-light sampling — eliminates 90° `PipeBlock` elbows; ~12k–14.6k wood faces, ~18–22% of 1 Doum Palm).
- **Canopy:** Normal **`1`-block** mellowed 3-tone olive leaves (`umbrella_thorn_leaves_{top,mid,shade}.png` blended via 3D noise — NO harsh bright-green-next-to-dark-green jump) + feathered rim half-plates (`umbrella_thorn_leaves_fringe.png`) + drooping cross-plane wisps (`umbrella_thorn_wisp.png`) + paired white thorns (`acacia_thorn.png`).
- **3 Distinct Realistic Forms:**
  - **Form A (Sweeping Table):** Gentle natural wind-lean (old "scoliosis hump" tamed).
  - **Form B (Upright Vase V-Fork):** Straight proud trunk splitting low (~24–30% height) into 4 tall rising V-stems holding an extra-broad flat roof.
  - **Form C (Two-Deck Tiered Acacia):** Upright trunk with 2 distinct lower lateral shelf boughs (~11–13b) + broad higher main umbrella deck (~20b).

### 2. Camel Thorn (*Vachellia erioloba*)
- **Scale:** Grounded heroic (`~18.4–22.8b` tall, `~28–36b` crown diameter).
- **Wood System (`V3` — Adaptive Taper Micro-Voxel):** Real `1`-block trunk core (preserves termite hollows, heart rot & chopping!) wrapped in `8 px` (`1/2b`) spiral trunk flutes & primary boughs → `5.33 px` (`1/3b`) mid-limbs → `3.2 px` (`1/5b`) fine twigs.
- **Canopy:** **Half-block (`0.5b`)** mellowed 3-tone dusty-sage leaves (`camel_thorn_leaves_{top,mid,shade}.png`) + drooping wisps (`camel_thorn_wisp.png`) + paired white spines + sculpted velvety grey half-moon seed pods (`camel_thorn_pod_velvet.png`).
- **3 Distinct Realistic Forms:**
  - **Form A (Gnarled Spreading Elder):** Low muscular fork (~31–37% height), wide multi-cushion crown.
  - **Form B (Upright Cathedral Dome):** Tall, straight Kalahari monarch (~20.8–22.8b) with high steeply ascending boughs.
  - **Form C (Twin-Trunk Ancient Monarch):** Massive buttress root base splitting right above ground (`y ~ 2.6–3.4b`) into 2 diverging ancient trunks.

### 3. Living Bark Rule (User-Locked!) & All 9 Life Stages
- **Living stages (`Seedling`, `Sapling`, `Young`, `Mature`, `Grown`):** Blend ONLY `*_bark_live_0.png` and `*_bark_live_2.png` (+ `*_twig_bark.png` on thin twigs). **DO NOT** mix in `*_bark_ancient_grey.png` on any stage before `Ancient`!
- **`Ancient`:** Adds weathered `*_bark_ancient_grey.png` patches (~34% noise threshold) + 1 dead silver-grey bough (`primaryId == 0`) + trunk heart-rot knot.
- **Dead stages (`Snag`, `Shedding`, `Fallen Giant`):** Uses `acacia_dead_silver.png`, `acacia_dead_peel.png`, `acacia_rotten_heart.png`, and `acacia_frass.png`.

### 4. Locked-In Eagle Nest Placement: Main-Trunk "Goblet Cradle" (`eyrie_goblet`)
Every mature/grown/ancient Umbrella Thorn and Camel Thorn exports an explicit **`eyrie_goblet`** anchor in `acacia_shapes_viewer.json.gz` so Claude's `EagleHomes` never places slanted or clipping nests:
- **Position:** Dead-level right at `fork_pt + (0, +0.25, 0)` (or the higher twin trunk fork on Camel Form C).
- **Zero-Clipping Tree Shaping:**
  1. Omit the central upward crown shoot (`omit_central_shoot: true`) so no limb pokes up through the nest center.
  2. Sculpt 4 upward-cupping cradle shoulders (`cradle_shoulders`) hugging the bottom of the eyrie bowl like fingers holding a goblet.
  3. Carve any micro-voxel wood inside the safety cylinder (`clear_wood_cylinder`: `r = 1.48b`, `y = anchor.y + 0.35 .. +3.2`) and clear any canopy leaves inside `clear_leaf_halo` (`r = 2.1b`, `y >= anchor.y + 1.2`).

## Exported Textures (`savanna/src/main/resources/assets/antcolonies/textures/block/`)
- Umbrella Thorn: `umbrella_thorn_bark_live_0.png`, `umbrella_thorn_bark_live_2.png`, `umbrella_thorn_bark_ancient_grey.png`, `umbrella_thorn_twig_bark.png`, `umbrella_thorn_leaves_top.png`, `umbrella_thorn_leaves_mid.png`, `umbrella_thorn_leaves_shade.png`, `umbrella_thorn_leaves_fringe.png`, `umbrella_thorn_wisp.png`
- Camel Thorn: `camel_thorn_bark_live_0.png`, `camel_thorn_bark_live_2.png`, `camel_thorn_bark_ancient_grey.png`, `camel_thorn_twig_bark.png`, `camel_thorn_leaves_top.png`, `camel_thorn_leaves_mid.png`, `camel_thorn_leaves_shade.png`, `camel_thorn_wisp.png`, `camel_thorn_pod_velvet.png`
- Shared: `acacia_dead_silver.png`, `acacia_dead_peel.png`, `acacia_rotten_heart.png`, `acacia_frass.png`, `acacia_thorn.png`
