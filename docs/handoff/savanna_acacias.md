# Savanna Acacias V2 — Complete Engine-Ready Handoff (Fixes 1–7 Done · 12/12 PASS)

- **Branch:** `neon/studio` (ready for Claude to review, merge, and port `treeShape` to Java)
- **Status:** User-approved across all 4 forms × all 9 life stages + Fixes 1–7 complete (2026-12-01)
- **Canonical Shape Source (Port This Directly):** `references/workshop/acacias/acacia_9_stages_viewer.html` (`treeShape(species, form, seedNum, age, opts)`)
- **Automated Verification:** `node tools/acacia_reference/v2/check.js references/workshop/acacias/acacia_9_stages_viewer.html --days` — **12 of 12 trees PASS on Fixes 1–5** (0 wood lost across days 3–130, 0 wood lost/gained at death across all 5 death ages, 0 floating wood/leaves on every stage and every game day, 12/12 exact eagle nest cells).
- **Asset Exporter:** `tools/acacia_art_export.js` (`node tools/acacia_art_export.js`) — exports **47** crisp 16×16 PNGs, **45** validated block/item/blockstate JSONs (`0` errors), and **12** live-measured blueprints (`savanna/src/test/resources/acacia_shapes_viewer.json.gz`).

---

## 1. User Decisions to Claude's Q1–Q4 (Implemented)
- **Q1 (Sapling's 4 low twigs):** Self-prune into `dropped` (fallen branches) between `age = 0.25..0.34` as the 1-block trunk outgrows them.
- **Q2 (Ancient dead bough):** On `old >= 0.50` (`age >= 1.125`, day 80), primary bough `#0` turns silver-grey dead bark and drops its tip beyond `0.85` plus its two end forks and tip collar into `dropped`.
- **Q3 (Eagle nest leaf clearing):** Uses the game's compact `3×3×3` leaf clearing (`|x - nx| <= 1, |z - nz| <= 1, ny <= y <= ny + 2`).
- **Q4 (Fallen log):** Returned **solid** from `treeShape` (matching the standing trunk's height & girth at `deadAt`, 100% 6-connected to `y = 0`); termites and heart rot hollow it in-game. Hollows, frass, mud crust plates, and bracket fungi are strictly preview-only behind the viewer's `Termite Cutaway` toggle.

---

## 2. Summary of Fixes 1–7

### Fixes 1–5 (`references/workshop/acacias/acacia_9_stages_viewer.html` — 12/12 PASS on `--days`)
- **Fix 1 (`treeShape(species, form, seedNum, age, opts)`):** Pure shape function separated from drawing (all `harness.js` markers & `counts: mb.counts, height: sk.height,` preserved intact). Returns `{ trunk, limbs, leaves, roots, hanging, dropped, nest }`. Buried-limb culling and termite cutaway live strictly in `buildStageMesh`.
- **Fix 2 (Monotonic day-by-day growth, days 3..130):**
  - `8 px` sapling stem follows the trunk's exact Bezier curve (`tP0..tP3`) inside centerline blocks and wraps cleanly into whole 1-block trunk blocks (`age 0.20..0.32`) with zero lost cubes.
  - Fixed sample indices (`stepsAll`, `t = i / stepsAll`) along every trunk, bough, and fork.
  - Secondary forks (`tier = 1`) and collars sprout only once their parent bough reaches `parentStep`, anchored directly on that sample.
  - One-time grown-crown `clipStep` computed once per branch in `buildSkeleton` (used at every living & dead age — zero mid-branch cuts, zero cubes returning at death, zero poking on Young/Mature/Grown).
  - Fixed `sk.height` in Umbrella canopy hole noise (`gapN`), smooth `old` grey bark threshold (`1.0 -> 0.62`), smooth canopy & root step growth.
- **Fix 3 (Dying keeps the wood):**
  - `snag` (`deadAt`) is bit-for-bit identical wood to the living tree at `deadAt` (`-0 +0` cubes across `deadAt = 0.5, 0.8, 1.0, 1.12, 1.25`).
  - `shed` (`deadAt`, `shedT: 0..1`) breaks primary boughs one by one in deterministic `shedOrder` back to `Math.min(livingStep, brkStep)` and drops removed cubes + forks + collars into `dropped` (`+0` cubes over snag).
  - `fallen` (`deadAt`) builds a solid, 6-connected splintered stump + lying log + broken shed stubs scaled directly from the standing trunk at `deadAt`.
- **Fix 4 (Zero floating wood & leaves):** Deterministic 6-connected bridges (`bridge6`) on trunk centerline, 8 px stem, sapling twigs, all primary/secondary limbs, and lying fallen logs; 6-neighbor ground flood-fill removes stray/edge-only lone leaf cells.
- **Fix 5 (Exact Eagle Nest Cell):** `nestCell` computed directly on the mature trunk's top fork layer (`y = 9` Umb A, `12` Umb B, `7` Cam A, `10` Cam B); `nest.anchor = [nx + 0.5, ny, nz + 0.5]` passes `anchorOnNest` on 12/12 trees across mature, grown, and ancient; nest wood column `(nx, ny..ny+2, nz)` cleared from day 1; compact `3×3×3` leaf clearing around `nestCell`.

### Fix 6 (Block Models, Item Models & Remaining V2 Paint)
- **6a. Root Steps (`12` block models, `14` item models, `2` blockstates):**
  - `models/block/{umbrella_thorn,camel_thorn}_root_step_{1,2,3}.json` + `*_dead.json`
  - `models/item/{umbrella_thorn,camel_thorn}_root_step_{1,2,3}.json` + `*_dead.json` + `{umbrella_thorn,camel_thorn}_root.json`
  - `blockstates/{umbrella_thorn,camel_thorn}_root.json` (`step=1..3,dead=false|true`)
  - Exact proportions: Step 1 `[1,0,1]→[15,9,15]`, Step 2 `[1,0,1]→[15,6,15]`, Step 3 `[2.5,0,2.5]→[13.5,3.2,13.5]`.
- **6b. Bark Ribs as 16×16 Paint (No External Plates):**
  - Updated `umbrella_thorn_bark_rib.png` & `camel_thorn_bark_rib.png` + added `umbrella_thorn_bark_rib_dead.png` & `camel_thorn_bark_rib_dead.png` as full 16×16 log-side textures with a deep seamless vertical furrow & sunlit ridge up the middle.
- **6c. Umbrella 8px Rim Plate (`slab8`):**
  - `models/block/umbrella_thorn_leaves_rim.json` (`from [0,8,0]` to `[16,16,16]`, `cutout_mipped`, `umbrella_thorn_leaves_fringe`, cardinal side culling), `blockstates/umbrella_thorn_leaves_rim.json`, `models/item/umbrella_thorn_leaves_rim.json`.
- **6d. Hanging Crosses Strictly Inside `[0..16]`:**
  - Viewer draws hanging crosses strictly inside `[y, y+1]`; exported `models/block/{umbrella_thorn,camel_thorn}_wisp.json`, `blockstates/{umbrella_thorn,camel_thorn}_wisp.json`, and `models/item/{umbrella_thorn,camel_thorn}_wisp.json`.
- **6e. 4px Limb Block Inventory Looks:**
  - `models/block/{umbrella_thorn,camel_thorn}_limb_inventory.json` + `*_dead_inventory.json` and `models/item/{umbrella_thorn,camel_thorn}_limb.json` + `*_dead.json` (stepped `12px → 8px → 4px` chiseled Y-fork miniatures).
- **6f. Remaining V2 Paint (`17` textures):**
  - **Termite-eaten dead wood (`6`):** `acacia_dead_silver_eaten_{1,2,3}.png`, `acacia_dead_peel_eaten_{1,2,3}.png` (progressive chewed galleries + ochre Macrotermes mud-casing).
  - **Charred bark (`4`):** `umbrella_thorn_bark_charred.png`, `umbrella_thorn_bark_dead_charred.png`, `camel_thorn_bark_charred.png`, `camel_thorn_bark_dead_charred.png`.
  - **Scorched leaves (`3`):** `umbrella_thorn_leaves_scorched.png`, `umbrella_thorn_leaves_fringe_scorched.png`, `camel_thorn_leaves_scorched.png`.
  - **Heart rot marks on V2 living bark (`4`):** `umbrella_thorn_wood_spores.png`, `umbrella_thorn_wood_wound.png`, `camel_thorn_wood_spores.png`, `camel_thorn_wood_wound.png`.

### Fix 7 (Live-Measured Exporter)
- `tools/acacia_art_export.js` now loads `references/workshop/acacias/acacia_9_stages_viewer.html` directly and measures `measured_face_budgets` live from `buildStageMesh` (seed 1, matching the page to the exact face):

| Form (Seed 1) | Seedling | Sapling | Young | Mature | Grown | Ancient | Snag | Shed | Fallen |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Umbrella A** | `2` | `253` | `1,494` | `3,707` | **`5,451`** | `5,621` | `3,074` | `1,351` | `366` |
| **Umbrella B** | `2` | `230` | `1,513` | `3,645` | **`5,284`** | `5,379` | `2,835` | `1,444` | `399` |
| **Camel A** | `2` | `353` | `1,596` | `3,351` | **`4,709`** | `5,125` | `3,166` | `1,621` | `459` |
| **Camel B** | `2` | `364` | `1,514` | `3,188` | **`4,519`** | `4,934` | `2,777` | `1,461` | `482` |

---

## 3. Exported Asset Manifest (`47` PNG Textures + `45` Block/Item/Blockstate JSONs)
- **Umbrella Thorn Textures (`18`):** `umbrella_thorn_bark_live_{0,2}.png`, `umbrella_thorn_bark_rib{,_dead}.png`, `umbrella_thorn_bark_ancient_grey.png`, `umbrella_thorn_twig_bark.png`, `umbrella_thorn_bark_{charred,dead_charred}.png`, `umbrella_thorn_wood_{spores,wound}.png`, `umbrella_thorn_leaves_{top,mid,shade,fringe,scorched,fringe_scorched}.png`, `umbrella_thorn_wisp.png`, `umbrella_thorn_seedling.png`
- **Camel Thorn Textures (`17`):** `camel_thorn_bark_live_{0,2}.png`, `camel_thorn_bark_rib{,_dead}.png`, `camel_thorn_bark_ancient_grey.png`, `camel_thorn_twig_bark.png`, `camel_thorn_bark_{charred,dead_charred}.png`, `camel_thorn_wood_{spores,wound}.png`, `camel_thorn_leaves_{top,mid,shade,fringe,scorched}.png`, `camel_thorn_wisp.png`, `camel_thorn_seedling.png`
- **Shared Dead Wood, Eaten, Thorns & Pods (`12`):** `acacia_dead_silver{,_eaten_1,_eaten_2,_eaten_3}.png`, `acacia_dead_peel{,_eaten_1,_eaten_2,_eaten_3}.png`, `acacia_rotten_heart.png`, `acacia_frass.png`, `acacia_thorn.png`, `camel_thorn_pod_velvet.png`
- **Viewer & Blueprints:** `references/workshop/acacias/acacia_9_stages_viewer.html`, `tools/acacia_art_export.js`, `savanna/src/test/resources/acacia_shapes_viewer.json.gz`
