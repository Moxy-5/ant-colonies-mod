# Savanna Acacias Remake — Zero-Lag, Termite-Safe Hybrid (1-Block Trunks + 4 px Stepped Chiseled Limbs)

- **Branch:** `neon/studio` (ready for Claude to review & merge)
- **Status:** User-approved across all 4 forms × all 9 life stages (2026-12-01)
- **Supersedes:** Old 2026-11-30 `V1`/`V3` whole-tree micro-voxel spec (~26,000 faces/tree)
- **Generator Tool:** `tools/acacia_art_export.js` (`node tools/acacia_art_export.js`)
- **Exported Blueprint Snapshot:** `savanna/src/test/resources/acacia_shapes_viewer.json.gz` (12 blueprints: `umbrella|camel` × forms `A|B` × seeds `1..3`)
- **Exported Textures:** `28` crisp 16×16 PNGs in `savanna/src/main/resources/assets/antcolonies/textures/block/`

---

## 1. What Changed From 2026-11-30 (and Why)
The earlier 2026-11-30 `V1`/`V3` remake used micro-voxels across the entire tree (`~14,600` wood faces + `0.5b` half-leaves = **`~26,000` faces/tree**), which risked chunk-mesh lag across loaded savannas and broke 1-block termite/tree-lifecycle mechanics (`DeadTreeWoodBlock` eating stages, `MudCrustBlock` flat-face attachment, `DeadWoodCall` flood-fill, `TreeShapes.hollowOut`, `HeartRot` brackets/`RotMarks`, and `TreeFall` `BlockDisplay`).

This approved **2026-12-01** remake keeps the dramatic **"Ant-Eye Cathedral"** look from ground level while cutting geometry by **~78–82%** (`~4,544–5,625` total faces at Grown peak!) and preserving **100% of existing termite & tree gameplay**:
- **Replaces:** `UmbrellaShape.java` & `AcaciaShape.java`
- **Untouched:** Baobab, Sycamore Fig, Doum Palm, and all existing gameplay systems (`Forest`, `TreeLife`, `TreePlacer`, `DeadWood`, `HeartRot`, `TreeFire`, `TreeLands`, `GiantTreeStructure`, `EagleHomes`, `TreeFall`).

---

## 2. Core 3-Layer Architecture

### Layer A — Trunk, Roots, Hollows & Fallen Logs (`100%` Solid `1`-Block Wood)
- **Trunk core:** Standard `1`-block `RotatedPillarBlock` (living) / `DeadTreeWoodBlock` (dead/hollow). Preserves chopping, `MudCrustBlock`, termite eating stages, `DeadWoodCall`, `TreeShapes.hollowOut`, and `HeartRot` with zero gameplay hacks.
- **Clawed surface roots:** Stepped `1`-block / `FigRootBlock`-style buttresses radiating at `5` asymmetric angles (Umbrella) or `6` massive buttresses (Camel).
- **Bark furrow relief:** Thin cardinal bark furrow ribs (`*_bark_rib.png`, back-face culled) hugging the 1-block trunk silhouette to break up the flat vertical column without breaking flat-face attachment.
- **`TreeFall` synergy:** Acacias already shed their crown limbs in Stage 8 (`SHED`) *before* toppling in Stage 9 (`FALLEN`). Therefore `TreeFall` only swings the solid 1-block trunk + short stubs, and `FALLEN` is **100% pure 1-block wood** (`576–761` faces).

### Layer B — Limbs Only (`4 px` / `1/4`-Block "Stepped Chiseled Taper")
- **Why micro-voxels only on limbs:** The user rejected flat/rotated beam meshes (`V2`/`V7`) because rotated flat planes look un-Minecrafty, and loved **`L1 · Stepped Chiseled Taper`** on a crisp `4 px` (`1/4`-block) voxel grid with **1:1 pixel-locked bark UVs**.
- **Muscular base-to-tip taper:** Primary boughs leave the 1-block trunk thick and muscular (**`~15–16 px`** on Umbrella, `r_start = 0.54–0.59`; **`~17–18 px`** on Camel, `r_start = 0.64–0.68`) with `4 px` stepped fork collars, tapering smoothly (`16 → 12 → 8 → 4 px`) out into crisp `4 px` branchlets (`r_end = 0.12–0.13`).
- **Square-chiseled cross-sections + Per-block greedy 2D face merging:** Inside each `1×1×1` block, coplanar `4 px` faces sharing texture & normal merge into minimal quads, cutting limb face count by ~50–55% (`~1,871–2,970` limb faces total).

### Layer C — Canopy & Zero-Poking Hard-Clip Rule
- **Build canopy `leafMap` FIRST**, then build living `4 px` limbs against it:
  1. **Zero-poking hard clip:** Never emit a living `4 px` limb voxel above `colTopY - 0.10` (Umbrella) or `colTopY - 0.55` (Camel), or outside columns that have real overhead foliage. (Disabled on leafless dead `Snag` / `Shed` stages so dead branches show starkly against the sky.)
  2. **Buried-limb cull:** Cull any `4 px` limb block completely buried inside solid interior leaves so hidden wood inside the foliage roof wastes zero faces.
- **Canopy blocks:** Standard `1`-block neighbor-culled 3-tone leaves (mellowed 3D noise blend between `*_leaves_{top,mid,shade}.png` — no harsh checkerboard jumps).
  - **Umbrella Thorn:** Continuous flat Serengeti tabletop (`2–2.5b` thin) + **single-ring `8 px` feathered rim plates** (`umbrella_thorn_leaves_fringe.png`, side-culled) + occasional dappled pinholes + subtle underside cross-plane wisps (`umbrella_thorn_wisp.png`) & paired white thorns (`acacia_thorn.png`).
  - **Camel Thorn:** `100%` neighbor-culled `1b` blue-green / dusty-sage pillows (no half-block canopy!) + subtle underside wisps (`camel_thorn_wisp.png`) + velvety grey half-moon seed pods (`camel_thorn_pod_velvet.png`).

---

## 3. Approved Species & Forms (2 Clean Single-Trunk Forms Each)
The user approved **2 clean single-trunk forms per species** and dropped Form C on both species (felt clunky) and the multi-stem Umbrella B.

| Species | Form | Name | Spawn Weight | Height | Crown Dia. | Fork Height | Trunk Profile (`base / waist / fork`) | Scaffold Limbs | Visual Signature |
| :--- | :---: | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| **Umbrella Thorn** (*Vachellia tortilis*) | **A** | Classic Serengeti Flat-Top | **70%** | `16.6–17.5b` | `~35–37b` | `42%` | `1.38 / 0.92 / 1.12` | `5` asymmetric | Gentle wind lean, lean twisting dark grey-brown trunk, iconic razor-flat olive tabletop + feathered `8 px` rim |
| **Umbrella Thorn** (*Vachellia tortilis*) | **B** | Tall High-Fork Umbrella | **30%** | `19.2–20.2b` | `~33–35b` | `52%` | `1.44 / 0.96 / 1.14` | `5` asymmetric | Prouder straighter single trunk, taller open cathedral archway beneath the same clean flat olive roof |
| **Camel Thorn** (*Vachellia erioloba*) | **A** | Kalahari Broad Monarch | **65%** | `16.0–17.0b` | `~27–30b` | `34%` | `1.95 / 1.38 / 1.54` | `6` asymmetric | Wider than tall, chunky deeply fissured charcoal-black trunk, warm reddish-brown zig-zag outer twigs, clustered blue-green pillows + velvet pods |
| **Camel Thorn** (*Vachellia erioloba*) | **B** | Dry-Riverbed Cathedral Giant | **35%** | `19.6–20.8b` | `~25–28b` | `42%` | `2.02 / 1.36 / 1.52` | `5` asymmetric | Taller proud Kalahari river-channel monarch with steeply vaulted `4 px` hardwood arches & multi-lobed blue-green crown |

---

## 4. All 9 Monotonic Life Stages (Same Skeleton Grows In-Place)
Every tree keeps its deterministic skeleton (`seed`, `wind_az`, `trunk_bezier`, `primary_limbs`) across all 9 stages:

1. **Seedling:** Crisp crossed-plane sprout (`umbrella_thorn_seedling.png` / `camel_thorn_seedling.png`, `2` faces).
2. **Sapling (Rethought!):** Replaced the awkward "lollipop stick" with a real bushy thorny mini-acacia:
   - *Umbrella:* Sturdy `8 px` crooked base stem (`y = 0..1.9b`) V-forking into `4` spreading `4 px` twigs supporting a miniature flat olive umbrella (`~5.5b` wide) + `8 px` feathered rim + white thorns.
   - *Camel:* Stout crooked `8 px` base stem (`y = 0..1.4b`) splitting into `4` zig-zag reddish-brown `4 px` shoots holding a compact thorny blue-green shrub dome (`~4.5b` wide).
3. **Young:** Slender 1-block trunk + short ascending `4 px` limbs (`~52%` reach) + compact youthful foliage crown (`~460–500` canopy faces on Camel, `~550` on Umbrella; ensures `globalTop >= maxNodeY + 2.4` so Young Camel canopy is never clipped).
4. **Mature:** Full skeleton silhouette at `~82%` height & `~80%` crown spread; Eagle nest goblet cradle (`eyrie_goblet`) becomes valid.
5. **Grown:** Peak `100%` iconic Serengeti / Kalahari monarch silhouette, living bark only.
6. **Ancient:** Same `100%` skeleton + weathered `*_bark_ancient_grey.png` patches (~34% noise threshold) + **1 dead silver-grey bough (`primary_id == 0`)** with bare twigs + trunk heart-rot knot (`acacia_rotten_heart.png`).
7. **Snag:** `100%` leafless silver-grey weathered skeleton (`acacia_dead_silver.png` + `acacia_dead_peel.png`), full `4 px` boughs exposed starkly against the sky, `DeadTreeWoodBlock` trunk ready for termites & woodpeckers.
8. **Shed:** Crown limbs snapped off at each limb's `shed_break_t` (`0.36–0.60`), leaving jagged weathered trunk stubs + spawned `FallenBranchBlock`s scattered beneath the canopy ring.
9. **Fallen Giant:** **100% pure 1-block wood** — toppled hollow trunk lying along `wind_az`, jagged splintered stump left rooted at origin, hollow interior lined with `acacia_rotten_heart.png` & `acacia_frass.png` for termite/mud-crust colonization.

### Verified Measured Face Budgets (Per-Block Greedy-Merged)
Measured directly from the approved 9-stage generator (`tools/acacia_art_export.js` -> `measured_face_budgets`):

| Form | Seedling | Sapling | Young | Mature | Grown | Ancient | Snag | Shed | Fallen |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Umbrella A** | `2` | `227` | `858` | `3,628` | **`5,625`** | `5,820` | `3,223` | `1,372` | `576` |
| **Umbrella B** | `2` | `243` | `895` | `3,456` | **`5,412`** | `5,600` | `3,064` | `1,400` | `656` |
| **Camel A** | `2` | `350` | `1,454` | `2,963` | **`4,760`** | `5,222` | `3,306` | `1,706` | `666` |
| **Camel B** | `2` | `348` | `1,422` | `2,697` | **`4,544`** | `4,713` | `2,826` | `1,457` | `761` |

*(Compare to the old 2026-11-30 micro-voxel remake's `~26,000` faces/tree — ~78–82% reduction!)*

---

## 5. Locked Visual & Gameplay Rules

### Living Bark Rule (User-Locked)
- **`Seedling` through `Grown`:** Blend **ONLY** `*_bark_live_0.png` and `*_bark_live_2.png` (plus `*_bark_rib.png` on trunk furrow ribs and `*_twig_bark.png` on outer `4 px` twigs — notably warm reddish-brown on Camel Thorn!). **Never** mix `*_bark_ancient_grey.png` on any living stage before `Ancient`.
- **`Ancient`:** Introduces `*_bark_ancient_grey.png` patches + 1 dead silver bough (`primary_id == 0`) + trunk heart-rot knot.
- **`Snag`, `Shed`, `Fallen`:** Use `acacia_dead_silver.png`, `acacia_dead_peel.png`, `acacia_rotten_heart.png`, and `acacia_frass.png`.

### Locked-In Eagle Nest Anchor (`eyrie_goblet`)
Every blueprint in `acacia_shapes_viewer.json.gz` exports `eyrie_goblet` so `EagleHomes` places dead-level, zero-clipping nests:
- **Anchor:** `fork_pt + (0, +0.85, 0)` (dead-level right inside the main-trunk primary fork goblet).
- **`omit_central_shoot: true`** — no central limb shoots up through the nest center.
- **Cleared Wood Cylinder:** `center = anchor`, `radius = 1.32b`, `y = anchor.y + 0.15 .. +2.8`.
- **Cleared Leaf Halo:** `center = anchor`, `radius = 2.0b`, `y = anchor.y + 0.0 .. +4.0`.

---

## 6. Two Java Implementation Options for the `4 px` Limbs (For Claude's Review)
Trunks, roots, hollows, fallen logs, and canopies all use standard Minecraft / existing mod blocks. The one architectural choice for Claude is how to render the **`4 px` Stepped Chiseled Taper limbs** in-game:

### Option 1 — Reusable Static `4 px` Limb Block Kit (`0` `BlockEntity`s, Pure Baked JSON)
- Represent limbs with a compact static block kit (~28–36 pre-baked JSON block models: straight, stepped diagonal, elbow/Y-fork collar across `16/12/8/4 px` taper tiers, rotated via `FACING`/`AXIS` blockstates — similar in spirit to `FigBranchBlock` / `TaperingBranchBlock` but strictly chiseled on the `4 px` grid).
- **Pros:** Zero `IDynamicBakedModel` code, zero `BlockEntity`s, 100% native Minecraft chunk lighting/AO/frustum culling, instant world-gen & serialization.
- **Cons:** Slightly less freeform curve angle resolution than arbitrary per-block splines (quantized to the kit's stepped diagonals).
- **Neon can build the whole JSON kit:** If Claude prefers Option 1, tell Neon the exact blockstate properties you want and Neon will generate + validate all block models, blockstates, and item models directly on `neon/studio`.

### Option 2 — Limb-Only Per-Block Greedy-Merged `IDynamicBakedModel` (Bounded `[0..1]³` per Block)
- Store a compact `64-bit` bitmask (`4×4×4` sub-voxels = 1 `long`!) + bark material tag per limb block, and emit greedy-merged `4 px` quads inside that block's own `[0..1]³` bounds (like a localized, limb-only `DoumModel` — never touching trunk or canopy).
- **Pros:** **100% pixel-exact match** to the approved spline curves, stepped fork collars, and bushy `8 px → 4 px` saplings; zero `R7-33` chunk-frustum popping because every quad stays inside its own block bounds; zero `BlockEntity` ticking (`ModelData` refreshed only on stage change); exact ~4.5k–5.6k face counts verified above.
- **Cons:** Requires one `IDynamicBakedModel` + chunk-level or lightweight non-ticking `BlockEntity` (or palette/chunk attachment) for the limb bitmask.

---

## 7. Open Questions for Claude (Feel Free to Send Back!)
1. **Option 1 vs Option 2 for the `4 px` limbs:** Which fits `savanna`'s block/rendering architecture cleaner? (Note: a single `4×4×4` block is literally one `64-bit` bitmask, which makes Option 2 super compact — OR if you prefer zero dynamic models, Neon is happy to generate the full Option 1 static JSON kit!)
2. **Supporting static block models Neon can export for you:** Do you want Neon to generate static JSON block models & blockstates for:
   - Stepped root buttress blocks (`umbrella_thorn_root_*` / `camel_thorn_root_*`),
   - Cardinal bark furrow rib overlays (`*_bark_rib`),
   - Single-ring `8 px` feathered Umbrella rim plates (`umbrella_thorn_leaves_fringe` slab/plate)?
3. **Data JSONs (`tree_kind/umbrella_thorn.json`, `camel_thorn.json`):** Should spawn weights (`A: 70% / B: 30%` Umbrella; `A: 65% / B: 35%` Camel) and stage scales live in the existing `tree_kind` JSONs, or directly in `UmbrellaShape.java` / `AcaciaShape.java`?
4. **Blueprint snapshot test (`acacia_shapes_viewer.json.gz`):** Does `acacia_shapes_viewer.json.gz` have all the fields your Java shape tests / `EagleHomes` tests expect (`trunk_bezier`, `primary_limbs`, `shed_break_t`, `eyrie_goblet`, `measured_face_budgets`), or would you like any extra geometry fields exported (e.g., per-block `64-bit` limb bitmasks)?

---

## 8. Exported Asset Manifest (`28` PNG Textures + Blueprints)
All textures live in `savanna/src/main/resources/assets/antcolonies/textures/block/` (`16×16` crisp pixel art):

- **Umbrella Thorn (`11` PNGs):**
  `umbrella_thorn_bark_live_0.png`, `umbrella_thorn_bark_live_2.png`, `umbrella_thorn_bark_rib.png`, `umbrella_thorn_bark_ancient_grey.png`, `umbrella_thorn_twig_bark.png`, `umbrella_thorn_leaves_top.png`, `umbrella_thorn_leaves_mid.png`, `umbrella_thorn_leaves_shade.png`, `umbrella_thorn_leaves_fringe.png`, `umbrella_thorn_wisp.png`, `umbrella_thorn_seedling.png`
- **Camel Thorn (`11` PNGs):**
  `camel_thorn_bark_live_0.png`, `camel_thorn_bark_live_2.png`, `camel_thorn_bark_rib.png`, `camel_thorn_bark_ancient_grey.png`, `camel_thorn_twig_bark.png`, `camel_thorn_leaves_top.png`, `camel_thorn_leaves_mid.png`, `camel_thorn_leaves_shade.png`, `camel_thorn_leaves_fringe.png`, `camel_thorn_wisp.png`, `camel_thorn_seedling.png`
- **Shared Dead Wood, Thorns & Pods (`6` PNGs):**
  `acacia_dead_silver.png`, `acacia_dead_peel.png`, `acacia_rotten_heart.png`, `acacia_frass.png`, `acacia_thorn.png`, `camel_thorn_pod_velvet.png`
- **Blueprints & Exporter:**
  - `savanna/src/test/resources/acacia_shapes_viewer.json.gz` (`12` blueprints + `measured_face_budgets`)
  - `tools/acacia_art_export.js`
